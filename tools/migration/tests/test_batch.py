import contextlib
import hashlib
import io
import json
import os
import subprocess
import sys
import tempfile
import time
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import batch
import migration

JAVA = 'src/main/java/com/hbm/'
MANIFEST = '''batch = "b1"
previous = "p0"
task_book = "migration/GOALB1.md"
source_head = "{source_head}"
start_head = "{start_head}"
snapshot = "migration/baselines/review-x.json"
records = ["migration/LOG.md", "migration/features.json"]
names_package = ["migration/LOG.md"]
gametests_new = ["src/main/java/com/hbm/gametest/NewTests.java"]
{extra}
[carried]
{carried}
[groups]
machine = ["src/main/java/com/hbm/B.java", "src/generated/resources/*model_b*"]
'''
HAS_BIRTHTIME = hasattr(os.stat_result, 'st_birthtime')


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


class BatchTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        base = Path(self.temp.name).resolve()
        self.source, self.root = base / 'source', base / 'target'
        self.write(self.source / 'src/A.java', 'class A {}\n')
        self.commit(self.source)
        self.write(self.root / '.gitignore', 'build/\nmigration/\n')
        self.write(self.root / 'gradle.properties', 'mod_id=mod\nmod_version=1\n')
        self.write(self.root / JAVA / 'A.java', 'class A {}\n')
        self.write(self.root / JAVA / 'gametest/OldTests.java', 'class OldTests {\n    @GameTest(template = "x")\n    void a() {}\n}\n')
        self.write(self.root / batch.ZH, json.dumps({'k': '甲'}, ensure_ascii=False))
        self.write(self.root / batch.EN, json.dumps({'k': 'A'}))
        self.write(self.root / batch.STAMP, '{}')
        self.commit(self.root)
        self.source_head = migration.git(self.source, 'rev-parse', 'HEAD')
        self.start_head = migration.git(self.root, 'rev-parse', 'HEAD')
        feature = {'id': 'all', 'status': 'partial-unverified', 'source_paths': ['src/A.java'], 'target_paths': [JAVA + 'A.java'],
                   'target_watch': ['src/*', 'gradle.properties'], 'dependencies': [], 'evidence': [], 'acceptance': []}
        self.write_json('migration/features.json', {'schema_version': 1, 'features': [feature]})
        self.write_json(batch.ZH_MAP, {'entries': {'k': {'kind': 'local'}}})
        self.write(self.root / 'migration/LOG.md', 'log\n')
        self.write(self.root / 'migration/GOALB1.md', '# B1\n')
        self.write_json('migration/baselines/review-x.json', {'schema_version': 1, 'kind': 'observed-snapshot-not-parity-acceptance',
                                                              'source': {'commit': self.source_head, 'dirty_status': ''}})
        # The previous package p0: built from the committed tree, with a start that is that tree.
        self.build()
        release = self.root / 'build/migration/releases/p0'
        release.mkdir(parents=True)
        jar = release / 'mod-1-p0.jar'
        jar.write_bytes((self.root / 'build/libs/mod-1.jar').read_bytes())
        self.write_json('build/migration/p0/baseline.json', {'files': batch.tree_hashes(self.root)})
        self.write_json('build/migration/releases/p0/release.json', {'sha256': sha(jar), 'actual_start': 'build/migration/p0/baseline.json',
                                                                    'changed_files': [], 'audits': {}})
        (release / 'SHA256SUMS.txt').write_bytes(f'{sha(jar)}  {jar.name}\n'.encode('ascii'))

    def write(self, path, text):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(text.encode('utf-8'))

    def write_json(self, relative, value):
        self.write(self.root / relative, json.dumps(value, ensure_ascii=False, indent=1) + '\n')

    def commit(self, repo):
        subprocess.run(['git', 'init', '-q', str(repo)], check=True)
        migration.git(repo, 'add', '.')
        migration.git(repo, '-c', 'user.name=Fixture', '-c', 'user.email=fixture@example.invalid', '-c', 'commit.gpgsign=false', 'commit', '-qm', 'fixture')

    def manifest(self, carried='', extra=''):
        self.write(self.root / 'migration/b1-batch.toml', MANIFEST.format(source_head=self.source_head, start_head=self.start_head, carried=carried, extra=extra))
        return batch.Batch(self.root, self.source, 'b1')

    def build(self):
        """What runData and build leave: the stamp, the compiled classes, the processed resources and the JAR."""
        root, old = self.root, time.time() - 30
        java = sorted((root / batch.SRC).rglob('*.java'))
        generated = sorted(p for p in (root / batch.GENERATED).rglob('*') if p.is_file() and p.name != '.migration-stamp.json')
        stamp = {'inputs': {p.relative_to(root).as_posix(): batch.stamp_sha(p) for p in java if 'gametest' not in p.parts},
                 'generated': {p.relative_to(root / batch.GENERATED).as_posix(): batch.stamp_sha(p) for p in generated}}
        self.write_json(batch.STAMP, stamp)
        for tree in ('build/classes', 'build/resources'):
            for path in sorted((root / tree).rglob('*'), reverse=True):
                path.unlink() if path.is_file() else path.rmdir()
        entries = {'META-INF/MANIFEST.MF': b'Manifest-Version: 1.0\n'}
        for path in java:
            name = path.relative_to(root / batch.SRC).with_suffix('.class').as_posix()
            entries[name] = b'CLASS:' + path.read_bytes()
            self.write(root / 'build/classes/java/main' / name, '')
            (root / 'build/classes/java/main' / name).write_bytes(entries[name])
        for tree in (batch.RES, batch.GENERATED):
            for path in sorted(p for p in (root / tree).rglob('*') if p.is_file() and p.name != '.migration-stamp.json'):
                name = path.relative_to(root / tree).as_posix()
                entries[name] = path.read_bytes()
                self.write(root / 'build/resources/main' / name, '')
                (root / 'build/resources/main' / name).write_bytes(entries[name])
        (root / 'build/libs').mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(root / 'build/libs/mod-1.jar', 'w') as jar:
            for name, data in entries.items():
                jar.writestr(name, data)
        for tree in ('src',):
            for path in (root / tree).rglob('*'):
                os.utime(path, (old, old))

    def evidence(self, item, tests):
        final = item.final
        final.mkdir(parents=True, exist_ok=True)
        names = batch.required_chain(item, False)
        (final / 'chain-exits.txt').write_text(''.join(f'{name}=0\n' for name in names), encoding='utf-8')
        (final / 'chain-done.txt').write_text('done\n', encoding='utf-8')
        for _, log, _, _ in batch.chain_steps(item, False):
            (final / log).write_text('BUILD SUCCESSFUL\n', encoding='utf-8')
        (final / 'gametest.log').unlink()
        (final / 'gametest.log').write_text(f'[hbm-b1] wires passed\nAll {tests} required tests passed\nBUILD SUCCESSFUL\n', encoding='utf-8')
        for _, _, output in batch.RECORD_STEPS:
            if output:
                (final / output).write_text(json.dumps({'findings': [], 'summary': {'error': 0, 'warning': 0}}), encoding='utf-8')
        (final / 'jar.sha256').write_text(f'{sha(item.jar)}  build/libs/mod-1.jar\n', encoding='utf-8')

    def run_step(self, function, *args):
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            code = function(*args)
        return code, output.getvalue()

    def deliver(self, item):
        """The batch's own changes: a new class, a new GameTest class, a generated model, one language key and the records."""
        self.write(self.root / JAVA / 'B.java', 'class B {}\n')
        self.write(self.root / JAVA / 'gametest/NewTests.java',
                   'class NewTests {\n    String TAG = "[hbm-b1]";\n    @GameTest(template = "x")\n    void wires() { passed("wires"); }\n}\n')
        self.write(self.root / batch.GENERATED / 'assets/hbmsntm/models/model_b.json', '{}')
        self.write(self.root / batch.ZH, json.dumps({'k': '甲', 'n': '乙'}, ensure_ascii=False))
        self.write(self.root / batch.EN, json.dumps({'k': 'A', 'n': 'B'}))
        self.write_json(batch.ZH_MAP, {'entries': {'k': {'kind': 'local'}, 'n': {'kind': 'local'}}})
        self.write(self.root / 'migration/LOG.md', f'{item.release_name} delivered\nlog\n')
        self.write(self.root / 'migration/GOALB1.md', '# B1\n\n## 交付记录\n')
        features = json.loads((self.root / 'migration/features.json').read_text(encoding='utf-8'))
        features['features'][0]['evidence'].append('migration/GOALB1.md')
        self.write_json('migration/features.json', features)

    def test_freeze_needs_every_change_since_the_previous_package_attributed(self):
        self.write(self.root / JAVA / 'A.java', 'class A { int fixed; }\n')
        code, output = self.run_step(batch.cmd_freeze, self.manifest(), False)
        self.assertEqual(1, code)
        self.assertIn(JAVA + 'A.java', json.loads(output)['delta_against_previous_delivery'])
        self.assertFalse((self.root / 'build/migration/b1/baseline.json').exists())
        item = self.manifest(carried=f'"small fix" = ["{JAVA}A.java"]')
        code, _ = self.run_step(batch.cmd_freeze, item, False)
        self.assertEqual(0, code)
        base = json.loads((item.out / 'baseline.json').read_text(encoding='utf-8'))
        self.assertEqual([JAVA + 'A.java'], sorted(base['carried']['hashes']))
        self.assertIn(JAVA + 'A.java', base['copied'])
        self.assertEqual(b'class A { int fixed; }\n', (item.start_files / JAVA / 'A.java').read_bytes())
        with self.assertRaises(migration.MigrationError):
            self.run_step(batch.cmd_freeze, item, False)

    @unittest.skipUnless(HAS_BIRTHTIME, 'the GameTest log check needs a file creation time')
    def test_package_owns_every_change_and_attributes_the_jar_delta(self):
        self.write(self.root / JAVA / 'A.java', 'class A { int fixed; }\n')
        item = self.manifest(carried=f'"small fix" = ["{JAVA}A.java"]')
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        self.deliver(item)
        self.write(self.root / JAVA / 'Stray.java', 'class Stray {}\n')
        self.build()
        self.evidence(item, 2)
        code, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertEqual(1, code)
        self.assertIn('FAILURE: paths changed since the start that the manifest does not own', output)
        self.assertIn('Stray.java', output)
        self.assertFalse(item.release.exists())
        with self.assertRaises(migration.MigrationError):
            self.run_step(batch.cmd_package, item, False, None)

        (self.root / JAVA / 'Stray.java').unlink()
        self.build()
        self.evidence(item, 2)
        code, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertEqual((0, True), (code, 'Check passed; nothing written. Pending: none. Failures: none' in output), output)
        self.assertEqual(0, self.run_step(batch.cmd_package, item, False, None)[0])
        receipt = json.loads((item.release / 'release.json').read_text(encoding='utf-8'))
        self.assertEqual(sha(item.jar), receipt['sha256'])
        self.assertEqual(f'{receipt["sha256"]}  mod-1-b1.jar\n', (item.release / 'SHA256SUMS.txt').read_text(encoding='ascii'))
        owners = {name: entry['owners'] for name, entry in receipt['jar_delta_owners'].items()}
        self.assertEqual(['b1'], owners['com/hbm/B.class'])
        self.assertEqual(['carried'], owners['com/hbm/A.class'])
        self.assertEqual(['b1'], owners['assets/hbmsntm/models/model_b.json'])
        self.assertEqual({JAVA + 'gametest/NewTests.java': 1}, receipt['gametest']['added_tests_by_file'])
        self.assertEqual(['n'], receipt['language']['delta']['en_us']['added'])
        kinds = {change['path']: change['group'] for change in receipt['changed_files']}
        self.assertEqual('production-new', kinds[JAVA + 'B.java'])
        self.assertEqual('gametest-new', kinds[JAVA + 'gametest/NewTests.java'])
        self.assertNotIn(JAVA + 'A.java', kinds)

        code, output = self.run_step(batch.cmd_verify_delivery, item)
        self.assertEqual((0, []), (code, json.loads(output.split('\nPaths changed')[0])['changed_after_the_package']))
        self.write(self.root / JAVA / 'B.java', 'class B { int later; }\n')
        _, output = self.run_step(batch.cmd_verify_delivery, item)
        self.assertEqual([JAVA + 'B.java'], json.loads(output.split('\nPaths changed')[0])['changed_after_the_package'])

        (self.root / JAVA / 'B.java').write_bytes(b'class B {}\n')
        self.write(self.root / 'gradle.properties', 'mod_id=mod\nmod_version=2\n')
        bumped = batch.Batch(self.root, self.source, 'b1')
        self.assertEqual('mod-2-b1.jar', bumped.release_name)
        code, output = self.run_step(batch.cmd_verify_delivery, bumped)
        report = json.loads(output.split('\nPaths changed')[0])
        self.assertEqual((0, [], ['gradle.properties']), (code, report['problems'], report['changed_after_the_package']))

    def test_previous_package_keeps_the_jar_name_of_its_own_version(self):
        self.write(self.root / 'gradle.properties', 'mod_id=mod\nmod_version=2\n')
        item = self.manifest()
        self.assertEqual('mod-2.jar', item.jar.name)
        self.assertEqual('mod-2-b1.jar', item.release_name)
        self.assertEqual(self.root / 'build/migration/releases/p0/mod-1-p0.jar', item.previous_jar)
        state, receipt = batch.previous_release_state(item)
        self.assertEqual('build/migration/releases/p0/mod-1-p0.jar', state['path'])
        self.assertEqual(sha(item.previous_jar), receipt['sha256'])

    def test_jar_equal_to_the_start_build_only_without_jar_input_changes(self):
        self.write(self.root / JAVA / 'A.java', 'class A { int fixed; }\n')
        self.build()
        item = self.manifest(carried=f'"small fix" = ["{JAVA}A.java", "{batch.STAMP}"]')
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        start_jar = item.jar.read_bytes()
        message = 'is still the build of the start'

        # A tooling-only batch: the rebuilt JAR is byte for byte the start's.
        self.write(self.root / 'tools/acceptance/tool.py', 'print(1)\n')
        self.build()
        item.jar.write_bytes(start_jar)
        self.evidence(item, 1)
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertNotIn(message, output)
        self.assertNotIn('is still the p0 package', output)

        # A Java source changed since the start: the start's JAR cannot be this batch's build.
        self.write(self.root / JAVA / 'B.java', 'class B {}\n')
        self.build()
        item.jar.write_bytes(start_jar)
        self.evidence(item, 1)
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertIn(message, output)
        self.assertIn(JAVA + 'B.java', output)

        # The previous package's JAR is refused when the start was not that package (here a carried small fix).
        item.jar.write_bytes((self.root / 'build/migration/releases/p0/mod-1-p0.jar').read_bytes())
        self.evidence(item, 1)
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertIn('is still the p0 package', output)

    def test_jar_equal_to_the_previous_package_only_when_the_start_was_that_package(self):
        item = self.manifest()
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        previous = (self.root / 'build/migration/releases/p0/mod-1-p0.jar').read_bytes()
        self.assertEqual(previous, item.jar.read_bytes())
        # A tooling-only batch with nothing carried rebuilds the previous package byte for byte.
        self.write(self.root / 'tools/acceptance/tool.py', 'print(1)\n')
        self.build()
        item.jar.write_bytes(previous)
        self.evidence(item, 1)
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertNotIn('is still the p0 package', output)
        # With a JAR input changed, the same bytes cannot be this batch's build.
        self.write(self.root / JAVA / 'B.java', 'class B {}\n')
        self.build()
        item.jar.write_bytes(previous)
        self.evidence(item, 1)
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertIn('is still the p0 package', output)

    def test_changed_existing_gametest_needs_a_reason_in_the_manifest(self):
        item = self.manifest()
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        self.write(self.root / JAVA / 'gametest/OldTests.java', 'class OldTests {\n    @GameTest(template = "y")\n    void a() {}\n}\n')
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertIn('gametest/OldTests.java', output.split('FAILURE: paths changed since the start')[1].splitlines()[0])
        item = self.manifest(extra=f'[gametests_changed]\n"{JAVA}gametest/OldTests.java" = "template renamed"\n')
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertNotIn('FAILURE: paths changed since the start', output)
        with self.assertRaises(migration.MigrationError):
            self.manifest(extra=f'[gametests_changed]\n"{JAVA}gametest/OldTests.java" = ""\n')

    def test_modified_file_keeps_its_line_ending_style(self):
        item = self.manifest()
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        self.write(self.root / 'migration/LOG.md', 'b1\r\nlog\n')
        _, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertIn('FAILURE: line endings differ from the start style: migration/LOG.md', output)

    def test_imported_asset_keeps_the_original_crlf(self):
        item = self.manifest()
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        source = 'src/main/resources/assets/hbm/textures/blocks/belt.png.mcmeta'
        target = 'src/main/resources/assets/hbmsntm/textures/block/belt.png.mcmeta'
        (self.source / source).parent.mkdir(parents=True, exist_ok=True)
        (self.source / source).write_bytes(b'{\r\n"animation": {}\r\n}')
        (self.root / target).parent.mkdir(parents=True, exist_ok=True)
        (self.root / target).write_bytes(b'{\r\n"animation": {}\r\n}')
        self.write(self.root / 'migration/b1-resource-ownership.json',
                   json.dumps({'imported_assets': [{'source_path': source, 'target_path': target}]}))
        self.write(self.root / 'migration/notes.mcmeta', '{\r\n}\n')
        _, output = self.run_step(batch.cmd_package, item, True, None)
        eol = [line for line in output.splitlines() if 'line endings differ' in line]
        self.assertTrue(eol and 'migration/notes.mcmeta' in eol[0], output)
        self.assertNotIn('belt.png.mcmeta', eol[0])

    def test_chain_order_tail_reruns_and_gradle_failure(self):
        item = self.manifest()
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        calls = []

        def runner(command, log, cwd):
            calls.append(log.name)
            log.write_text('', encoding='utf-8')
            return 0

        with patch.object(batch, 'run_logged', runner):
            self.assertEqual(0, self.run_step(batch.cmd_chain, item, 'runData')[0])
        suites = [f'suite-{name}.log' for name, _ in batch.EVERGREEN_SUITES]
        self.assertEqual(['rundata.log', 'gametest.log', 'build.log', 'acceptance-classes.log', 'localization.log', 'resources-audit.log', 'packaged-resources.log', 'validate.log', 'frozen-check.log'] + suites, calls)
        self.assertEqual(batch.required_chain(item, False), list(batch.read_exits(item.final / 'chain-exits.txt')))
        self.assertTrue((item.final / 'chain-done.txt').is_file())
        acceptance = [step for step in batch.chain_steps(item, False) if step[0] == 'acceptance']
        self.assertEqual([('gradle', 'acceptanceClasses')], [(kind, command[-1]) for _, _, command, kind in acceptance])
        self.assertEqual(sha(item.jar), (item.final / 'jar.sha256').read_text(encoding='utf-8').split()[0])

        calls.clear()
        with patch.object(batch, 'run_logged', runner):
            self.assertEqual(0, self.run_step(batch.cmd_chain, item, 'records')[0])
        self.assertEqual(['localization.log', 'resources-audit.log', 'packaged-resources.log', 'validate.log', 'frozen-check.log'], calls)
        self.assertEqual(batch.required_chain(item, False), list(batch.read_exits(item.final / 'chain-exits.txt')))

        calls.clear()
        with patch.object(batch, 'run_logged', lambda command, log, cwd: calls.append(log.name) or (1 if log.name == 'gametest.log' else 0)):
            self.assertEqual(1, self.run_step(batch.cmd_chain, item, 'runData')[0])
        self.assertEqual(['rundata.log', 'gametest.log'], calls)
        self.assertFalse((item.final / 'chain-done.txt').exists())
        self.assertEqual({'runData': '0', 'gametest': '1'}, batch.read_exits(item.final / 'chain-exits.txt'))

    def test_chain_and_compare_refuse_a_work_dir_migration_py_cannot_write_to(self):
        self.manifest()
        outside = batch.Batch(self.root, self.source, 'b1', work_dir=Path(self.temp.name) / 'elsewhere')
        calls = []
        with patch.object(batch, 'run_logged', lambda command, log, cwd: calls.append(log.name) or 0):
            for step in ((batch.cmd_chain, 'runData'), (batch.cmd_compare,)):
                with self.assertRaises(migration.MigrationError):
                    self.run_step(step[0], outside, *step[1:])
        self.assertEqual([], calls)
        self.assertFalse(outside.out.exists())

    def test_deleted_earlier_needs_a_path_an_earlier_manifest_removed_before_the_start(self):
        gone = 'src/generated/resources/data/hbmsntm/recipe/old_from_smelting.json'
        self.write(self.root / 'migration/p0-batch.toml', f'batch = "p0"\n[carried]\n"old fix" = ["{gone}"]\n')
        item = self.manifest(extra=f'deleted_earlier = ["{gone}"]\n')
        self.assertEqual(0, self.run_step(batch.cmd_freeze, item, False)[0])
        self.deliver(item)
        self.build()
        self.evidence(item, 2)
        code, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertEqual((0, True), (code, 'Failures: none' in output), output)

        item = self.manifest(extra=f'deleted_earlier = ["{gone}", "src/main/java/com/hbm/A.java", "src/generated/resources/never.json"]\n')
        code, output = self.run_step(batch.cmd_package, item, True, None)
        self.assertEqual(1, code, output)
        self.assertIn('deleted_earlier lists a path that exists now, existed at the start or no other batch manifest deletes or carries: '
                      'src/main/java/com/hbm/A.java', output)
        self.assertIn('carries: src/generated/resources/never.json', output)
        self.assertNotIn('carries: ' + gone, output)

    def test_example_manifest_is_valid(self):
        manifest = batch.load_manifest(Path(batch.TOOLS) / 'batch.example.toml', 'goal31a')
        self.assertEqual('goal30c', manifest['previous'])
        self.assertEqual(sorted(batch.MANIFEST_DEFAULTS), sorted(set(manifest) - set(batch.MANIFEST_REQUIRED)))

    def test_manifest_rejects_unknown_keys_and_patterns_outside_groups(self):
        with self.assertRaises(migration.MigrationError):
            self.manifest(extra='recrods = []\n')
        with self.assertRaises(migration.MigrationError):
            self.manifest(carried='"fix" = ["src/*"]')

    def test_batch_names_of_both_styles_are_accepted_and_name_every_derived_path(self):
        for name in ('b1', 'goal33f', 'goal32close', 'v1', 'v1.1a', 'v1.1', 'v1.0.1', 'v10.20.30', 'v1.0.0-close', 'sync-9889c8e', 'sync-9889c8e8ff54754c55f96a90c5f042095d130ef4'):
            with self.subTest(name=name):
                batch.check_batch_name(name)
        self.write(self.root / 'migration/v1.1a-batch.toml', MANIFEST.format(source_head=self.source_head, start_head=self.start_head, carried='', extra='')
                   .replace('batch = "b1"', 'batch = "v1.1a"'))
        item = batch.Batch(self.root, self.source, 'v1.1a')
        self.assertEqual(self.root / 'migration/v1.1a-batch.toml', item.manifest_path)
        self.assertEqual(self.root / 'build/migration/v1.1a', item.out)
        self.assertEqual(self.root / 'build/migration/releases/v1.1a', item.release)
        self.assertEqual('mod-1-v1.1a.jar', item.release_name)
        self.assertEqual('migration/v1.1a-resource-ownership.json', item.ownership_record)
        for record in ('migration/v1.1a-zh.toml', 'migration/v1.1a-features.toml', 'migration/V1.1A.md', 'migration/V1.1A-ACCEPTANCE.md'):
            self.assertTrue(item.record_pattern.fullmatch(record), record)
        # The dot is a literal, and another batch's files are not this batch's records.
        for other in ('migration/v1x1a-zh.toml', 'migration/v1.1b-zh.toml', 'migration/v1.1-zh.toml', 'migration/v1.1a/zh.toml', 'migration/v1.1a-zh/x'):
            self.assertFalse(item.record_pattern.fullmatch(other), other)

    def test_a_name_that_is_the_start_of_the_close_batch_does_not_claim_its_records(self):
        self.write(self.root / 'migration/v1.0.1-batch.toml', MANIFEST.format(source_head=self.source_head, start_head=self.start_head, carried='', extra='')
                   .replace('batch = "b1"', 'batch = "v1.0.1"'))
        patch_batch = batch.Batch(self.root, self.source, 'v1.0.1')
        self.assertTrue(patch_batch.record_pattern.fullmatch('migration/v1.0.1-zh.toml'))
        self.assertFalse(patch_batch.record_pattern.fullmatch('migration/v1.0.1-close-zh.toml'))
        self.assertFalse(patch_batch.record_pattern.fullmatch('migration/V1.0.1-CLOSE.md'))
        self.write(self.root / 'migration/v1.0.1-close-batch.toml', MANIFEST.format(source_head=self.source_head, start_head=self.start_head, carried='', extra='')
                   .replace('batch = "b1"', 'batch = "v1.0.1-close"'))
        close = batch.Batch(self.root, self.source, 'v1.0.1-close')
        self.assertEqual('mod-1-v1.0.1-close.jar', close.release_name)
        self.assertTrue(close.record_pattern.fullmatch('migration/v1.0.1-close-zh.toml'))
        self.assertTrue(close.record_pattern.fullmatch('migration/V1.0.1-CLOSE.md'))
        self.assertFalse(close.record_pattern.fullmatch('migration/v1.0.1-zh.toml'))

    def test_batch_names_that_escape_a_directory_or_collide_are_rejected(self):
        for name in ('', '.', '..', '../x', 'a/b', 'a\\b', '/abs', 'v1.1a/..', 'v1..1', 'v1.1.', 'v1.1A', 'V1.1a', 'Goal33f', '1.1a', 'v1.1ab', 'v01.1', 'v1.1-final',
                     'v1.1a-close', 'sync-', 'sync-123456', 'sync-ABCDEF1', 'sync-xyz1234', 'sync-9889c8e/..', 'goal33f ', 'goal33f\n', '-x', 'a-b',
                     'releases', 'accept', 'datagen', 'localization', 'sync', 'masterlist', 'logs', 'publication', 'retired', 'verifier',
                     # digits other than ASCII 0-9 (Arabic-Indic, fullwidth, Devanagari)
                     'v\u0661.1', 'v1.\u0662', 'v1.1.\uff13', 'v1\u0966.1', 'v1.1\u0662', 'v1.1.1\uff13', 'goal33\uff13f'):
            with self.subTest(name=name):
                with self.assertRaises(migration.MigrationError):
                    batch.check_batch_name(name)
        for previous in ('..', '../p0', 'a/b', '', '-p0', 'a\\b'):
            with self.subTest(previous=previous):
                with self.assertRaises(migration.MigrationError):
                    batch.check_release_name(previous)
        for previous in ('p0', 'goal5a-casting', 'review-g19-fixes-20261015', 'v1.1a', 'sync-9889c8e'):
            batch.check_release_name(previous)

    def test_main_reports_a_bad_batch_name_without_touching_the_disk(self):
        for name in ('../escape', 'releases'):
            stderr = io.StringIO()
            with contextlib.redirect_stderr(stderr):
                code = batch.main(['--source', str(self.source), '--target', str(self.root), 'freeze', '--batch', name])
            self.assertEqual(2, code)
            self.assertIn('Batch step failed', stderr.getvalue())
        self.assertFalse((self.root / 'build/migration/escape').exists())

    def test_previous_must_be_a_plain_release_directory_name(self):
        self.write(self.root / 'migration/b1-batch.toml', MANIFEST.format(source_head=self.source_head, start_head=self.start_head, carried='', extra='')
                   .replace('previous = "p0"', 'previous = "../p0"'))
        with self.assertRaises(migration.MigrationError):
            batch.Batch(self.root, self.source, 'b1')


if __name__ == '__main__':
    unittest.main()
