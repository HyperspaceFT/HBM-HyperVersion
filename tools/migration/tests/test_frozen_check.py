"""Tests of tools/migration/frozen_check.py (the final chain's frozen-name step)."""
import contextlib
import io
import json
import os
import shutil
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import batch  # noqa: E402
import frozen_check  # noqa: E402

FIXTURES = Path(__file__).resolve().parent / 'fixtures' / 'frozen_check'

LIST = """# item tags
[names]
c:ingots/steel
ntm:ingots_copper

[members]
c:ores/iron hbmsntm:ore_gneiss_iron
"""


class FrozenCheckTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        (self.root / 'migration/frozen').mkdir(parents=True)
        (self.root / 'migration/frozen/item-tags.txt').write_text(LIST, encoding='utf-8')
        (self.root / 'migration/frozen/data-tags.txt').write_text('[item]\nminecraft:logs hbmsntm:pink_log\n', encoding='utf-8')
        (self.root / 'migration/frozen/data-ids.txt').write_text('# no ids\n', encoding='utf-8')
        self.tag('c', 'ingots/steel', ['hbmsntm:ingot_steel'])
        self.tag('ntm', 'ingots_copper', ['hbmsntm:ingot_copper'])
        self.tag('c', 'ores/iron', ['hbmsntm:ore_gneiss_iron'])
        self.tag('minecraft', 'logs', ['hbmsntm:pink_log'])  # not a namespace the list covers

    def tag(self, ns, path, values):
        target = self.root / frozen_check.GENERATED_DATA / ns / 'tags/item' / (path + '.json')
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps({'values': values}), encoding='utf-8')

    def problems(self):
        return frozen_check.check(self.root)[1]

    def test_a_matching_tree_passes(self):
        self.assertEqual(self.problems(), [])
        self.assertEqual(frozen_check.main(['--root', str(self.root)]), 0)

    def test_a_renamed_or_removed_name_fails(self):
        (self.root / frozen_check.GENERATED_DATA / 'c/tags/item/ingots/steel.json').rename(
            self.root / frozen_check.GENERATED_DATA / 'c/tags/item/ingots/steel_alloy.json')
        found = self.problems()
        self.assertTrue(any('c:ingots/steel is neither generated nor hand-written' in p for p in found), found)
        self.assertTrue(any('c:ingots/steel_alloy is not in the frozen list' in p for p in found), found)

    def test_an_unlisted_new_name_fails_but_new_members_of_a_listed_name_pass(self):
        self.tag('c', 'ingots/steel', ['hbmsntm:ingot_steel', 'hbmsntm:ingot_steel_alt'])
        self.assertEqual(self.problems(), [])
        self.tag('c', 'dusts/iron', ['hbmsntm:powder_iron'])
        self.assertTrue(any('c:dusts/iron is not in the frozen list' in p for p in self.problems()))

    def test_members_of_an_existing_tag_must_match_the_list(self):
        self.tag('c', 'ores/iron', ['hbmsntm:ore_gneiss_iron', 'hbmsntm:ore_other'])
        self.assertTrue(any('does not register' in p and 'hbmsntm:ore_other' in p for p in self.problems()))
        self.tag('c', 'ores/iron', [])
        self.assertTrue(any('no longer holds' in p for p in self.problems()))

    def test_append_of_item_tags_adds_a_new_member_under_members_and_refuses_a_lost_one(self):
        self.tag('c', 'ores/iron', ['hbmsntm:ore_gneiss_iron', 'hbmsntm:ore_other'])
        self.tag('c', 'dusts/iron', ['hbmsntm:powder_iron'])
        with contextlib.redirect_stdout(io.StringIO()) as out:
            self.assertEqual(frozen_check.main(['--root', str(self.root), '--diff', 'item-tags']), 0)
        self.assertEqual(out.getvalue(), '[names]\nc:dusts/iron\n\n[members]\nc:ores/iron hbmsntm:ore_other\n')
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(frozen_check.main(['--root', str(self.root), '--append', 'item-tags']), 0)
        text = (self.root / 'migration/frozen/item-tags.txt').read_text(encoding='utf-8')
        self.assertIn('ntm:ingots_copper\nc:dusts/iron\n\n[members]', text)
        self.assertTrue(text.endswith('c:ores/iron hbmsntm:ore_gneiss_iron\nc:ores/iron hbmsntm:ore_other\n'), text)
        self.assertEqual(self.problems(), [])
        self.tag('c', 'ores/iron', ['hbmsntm:ore_other'])
        with contextlib.redirect_stdout(io.StringIO()) as out:
            self.assertEqual(frozen_check.main(['--root', str(self.root), '--append', 'item-tags']), 1)
        self.assertIn('[members] c:ores/iron hbmsntm:ore_gneiss_iron is gone or changed', out.getvalue())

    def test_a_list_without_a_checker_or_no_list_fails(self):
        (self.root / 'migration/frozen/mystery-names.txt').write_text('[ids]\nhbmsntm:x\n', encoding='utf-8')
        self.assertTrue(any('mystery-names.txt: no checker' in p for p in self.problems()))
        for path in (self.root / 'migration/frozen').iterdir():
            path.unlink()
        self.assertTrue(any('no frozen lists' in p for p in self.problems()))
        self.assertEqual(frozen_check.main(['--root', str(self.root)]), 1)

    def export(self, name, text):
        target = self.root / frozen_check.EXPORT / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text, encoding='utf-8')

    def test_exported_lists_match_section_by_section(self):
        listed = '# ids\n[minecraft:item]\nhbmsntm:a\nhbmsntm:b\n\n[hbm:fluid_id]\n0001 WATER\n'
        for name in ('registry-ids.txt', 'block-entity-types.txt', 'config-keys.txt'):
            (self.root / 'migration/frozen' / name).write_text(listed, encoding='utf-8')
            self.export(name, '[hbm:fluid_id]\n0001 WATER\n\n[minecraft:item]\nhbmsntm:b\nhbmsntm:a\n')
        self.assertEqual(self.problems(), [])

    def test_an_exported_list_reports_renames_new_names_sections_and_a_missing_export(self):
        (self.root / 'migration/frozen/registry-ids.txt').write_text('[minecraft:item]\nhbmsntm:a\nhbmsntm:a\n\n[minecraft:fluid]\nhbmsntm:f\n', encoding='utf-8')
        found = self.problems()
        self.assertTrue(any('no export' in p and 'Goal32DGameTests or Goal33BGameTests' in p for p in found), found)
        self.export('registry-ids.txt', '[minecraft:item]\nhbmsntm:a2\n\n[minecraft:sound_event]\nhbmsntm:s\n')
        found = self.problems()
        self.assertTrue(any('[minecraft:item] hbmsntm:a is listed but not exported' in p for p in found), found)
        self.assertTrue(any('[minecraft:item] hbmsntm:a2 is exported but not listed' in p for p in found), found)
        self.assertTrue(any('[minecraft:fluid] is not exported any more' in p for p in found), found)
        self.assertTrue(any('exported [minecraft:sound_event] is not in the list' in p for p in found), found)
        self.assertTrue(any("lists ['hbmsntm:a'] more than once" in p for p in found), found)
        self.assertEqual(frozen_check.main(['--root', str(self.root)]), 1)

    def test_a_deleted_list_of_a_known_kind_fails(self):
        self.export('config-keys.txt', '[common]\ngeneral.a\n')
        found = self.problems()
        self.assertTrue(any('config-keys.txt: the list is missing' in p for p in found), found)
        (self.root / 'migration/frozen/config-keys.txt').write_text('[common]\ngeneral.a\n', encoding='utf-8')
        self.assertEqual(self.problems(), [])
        (self.root / 'migration/frozen/item-tags.txt').unlink()
        (self.root / 'migration/frozen/nbt-keys.txt').write_text('', encoding='utf-8')
        found = self.problems()
        self.assertTrue(any('item-tags.txt: the list is missing' in p for p in found), found)

    def test_a_line_before_any_section_fails(self):
        (self.root / 'migration/frozen/registry-ids.txt').write_text('# ids\nhbmsntm:a\n[minecraft:item]\nhbmsntm:a\n', encoding='utf-8')
        self.export('registry-ids.txt', '[minecraft:item]\nhbmsntm:a\n')
        self.assertTrue(any('registry-ids.txt:2: a line before any [section]' in p for p in self.problems()), self.problems())

    def test_a_changed_fluid_id_fails(self):
        (self.root / 'migration/frozen/registry-ids.txt').write_text('[hbm:fluid_id]\n0001 WATER\n', encoding='utf-8')
        self.export('registry-ids.txt', '[hbm:fluid_id]\n0002 WATER\n')
        found = self.problems()
        self.assertTrue(any('0001 WATER is listed but not exported' in p for p in found), found)

    def test_a_name_or_section_given_twice_in_item_tags_fails(self):
        target = self.root / 'migration/frozen/item-tags.txt'
        target.write_text(LIST.replace('c:ingots/steel\n', 'c:ingots/steel\nc:ingots/steel\n'), encoding='utf-8')
        found = self.problems()
        self.assertTrue(any("[names] lists ['c:ingots/steel'] more than once" in p for p in found), found)
        target.write_text(LIST.replace('c:ores/iron hbmsntm:ore_gneiss_iron\n', 'c:ores/iron hbmsntm:ore_gneiss_iron\nc:ores/iron hbmsntm:ore_gneiss_iron\n'), encoding='utf-8')
        self.assertTrue(any('[members] lists' in p and 'more than once' in p for p in self.problems()))
        target.write_text(LIST + '[names]\nc:dusts/iron\n', encoding='utf-8')
        found = self.problems()
        self.assertTrue(any('the section [names] is opened twice' in p for p in found), found)

    def test_the_chain_runs_it_in_the_records_segment(self):
        class Fake:
            root = self.root
            source = self.root
            final = self.root / 'final'
            jar = self.root / 'build/libs/mod-1.jar'
            manifest = {'row_diff': []}

            def rel(self, path):
                return str(path)
        names = [name for name, _, _, kind in batch.chain_steps(Fake(), False)]
        kinds = {name: kind for name, _, _, kind in batch.chain_steps(Fake(), False)}
        self.assertEqual(names.index('frozen'), names.index('validate') + 1)
        self.assertEqual(kinds['frozen'], 'records')
        self.assertLess(names.index('gametest'), names.index('frozen'))
        command = next(command for name, _, command, _ in batch.chain_steps(Fake(), False) if name == 'frozen')
        self.assertEqual(command[command.index('--gametest-log') + 1], str(Fake.final / 'gametest.log'))
        self.assertEqual(command[command.index('--root') + 1], str(self.root))


class FrozenCheckKindTests(unittest.TestCase):
    """The kinds of the final chain beyond the four first ones, on a copy of tests/fixtures/frozen_check."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        shutil.copytree(FIXTURES, self.root, dirs_exist_ok=True)
        # The fixture keeps the exports outside a directory called build, which .gitignore leaves out of the repository.
        shutil.move(str(self.root / 'frozen-export'), str(self.root / frozen_check.EXPORT))

    def lst(self, kind):
        return self.root / frozen_check.FROZEN / f'{kind}.txt'

    def exp(self, kind):
        return self.root / frozen_check.EXPORT / f'{kind}.txt'

    def edit(self, path, old, new):
        text = path.read_text(encoding='utf-8')
        self.assertIn(old, text)
        path.write_text(text.replace(old, new, 1), encoding='utf-8')

    def put(self, rel, text):
        target = self.root / rel
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text, encoding='utf-8')

    def problems(self):
        return frozen_check.check(self.root)[1]

    def assertFound(self, needle, found):
        self.assertTrue(any(needle in p for p in found), f'{needle!r} not in {found}')

    def only(self, kind, found):
        """The problems of one list."""
        return [p for p in found if p.startswith((f'{kind}.txt', f'export {kind}.txt'))]

    def test_the_fixture_tree_passes_in_every_kind(self):
        lists, found = frozen_check.check(self.root)
        self.assertEqual(found, [])
        self.assertEqual(len(lists), 15)
        self.assertEqual(frozen_check.main(['--root', str(self.root)]), 0)

    def test_an_ordered_kind_tells_a_changed_number_from_an_appended_one(self):
        cases = (('enum-ordinals', 'com.hbm.items.ItemEnums$EnumPlantType', '1 FERN', ('1 FERN\n2 MOSS\n', '1 INSERTED\n2 FERN\n3 MOSS\n')),
                 ('positional-tables', 'satellite', '0 SCANNER', ('0 SCANNER\n1 MAPPER\n', '0 INSERTED\n1 SCANNER\n2 MAPPER\n')))
        for kind, section, first, (before, after) in cases:
            with self.subTest(kind):
                export, listed = self.exp(kind), self.lst(kind)
                original, original_list = export.read_text(encoding='utf-8'), listed.read_text(encoding='utf-8')
                number = first.split()[0]
                export.write_text(original.replace(first, f'{number} RENAMED'), encoding='utf-8')
                found = self.only(kind, self.problems())
                self.assertFound(f"[{section}] {first} was changed or removed ({number} is exported as 'RENAMED')", found)
                self.assertFalse(any('is new' in p for p in found), found)
                export.write_text(original.replace(first + '\n', ''), encoding='utf-8')
                self.assertFound(f'[{section}] {first} was changed or removed ({number} is not exported)', self.only(kind, self.problems()))
                export.write_text(original.replace(before, after), encoding='utf-8')
                found = self.only(kind, self.problems())
                self.assertFound(f'[{section}] {first} was changed or removed', found)
                export.write_text(original.replace(first + '\n', first + '\n9 TAIL\n'), encoding='utf-8')
                found = self.only(kind, self.problems())
                self.assertEqual(found, [f'{kind}.txt: [{section}] 9 TAIL is new and must be registered (appended at the end)'])
                export.write_text(original, encoding='utf-8')
                listed.write_text(original_list.replace(first + '\n', ''), encoding='utf-8')
                found = self.only(kind, self.problems())
                self.assertEqual(found, [f'{kind}.txt: [{section}] {first} is new and must be registered'])
                listed.write_text(original_list, encoding='utf-8')

    def test_an_ordered_kind_reports_sections_duplicates_and_malformed_lines(self):
        kind = 'enum-ordinals'
        section = 'com.hbm.items.ItemEnums$EnumPlantType'
        listed, exported = self.lst(kind), self.exp(kind)
        original_list, original = listed.read_text(encoding='utf-8'), exported.read_text(encoding='utf-8')
        listed.write_text(original_list.replace('[com.hbm.Other]\n0 A\n', ''), encoding='utf-8')
        self.assertFound('the exported [com.hbm.Other] is not in the list', self.problems())
        listed.write_text(original_list, encoding='utf-8')
        exported.write_text(original.replace('[com.hbm.Other]\n0 A\n', ''), encoding='utf-8')
        self.assertFound('[com.hbm.Other] is not exported any more', self.problems())
        exported.write_text(original, encoding='utf-8')
        listed.write_text(original_list.replace('1 FERN\n', '1 FERN\n1 FERN\n'), encoding='utf-8')
        self.assertFound(f"[{section}] lists ['1 FERN'] more than once", self.problems())
        listed.write_text(original_list.replace('1 FERN\n', '1 FERN\n1 BARK\n'), encoding='utf-8')
        self.assertFound('gives the number 1 twice', self.problems())
        listed.write_text(original_list.replace('1 FERN\n', '1 FERN\n01 FERN\n'), encoding='utf-8')
        self.assertFound("gives the number 1 twice ('1 FERN' and '01 FERN')", self.problems())
        listed.write_text(original_list.replace('1 FERN\n', '01 FERN\n'), encoding='utf-8')
        self.assertEqual(self.only(kind, self.problems()), [])
        listed.write_text(original_list.replace('0 NONE\n', '0 NONE\n-0 NONE\n'), encoding='utf-8')
        self.assertFound("gives the number 0 twice ('0 NONE' and '-0 NONE')", self.problems())
        exported.write_text(original.replace('2 MOSS\n', '2 MOSS\n02 MOSS\n'), encoding='utf-8')
        self.assertFound("exported gives the number 2 twice ('2 MOSS' and '02 MOSS')", self.problems())
        exported.write_text(original, encoding='utf-8')
        listed.write_text(original_list.replace('1 FERN\n', 'FERN\n'), encoding='utf-8')
        self.assertFound("malformed listed line 'FERN'", self.problems())
        listed.write_text(original_list, encoding='utf-8')
        exported.write_text(original.replace('2 MOSS', 'x MOSS'), encoding='utf-8')
        self.assertFound("malformed exported line 'x MOSS'", self.problems())
        exported.write_text(original.replace('2 MOSS\n', '2 MOSS\n2 MOSS\n'), encoding='utf-8')
        self.assertFound("holds ['2 MOSS'] more than once", self.problems())
        exported.write_text(original + f'\n[{section}]\n0 NONE\n', encoding='utf-8')
        self.assertFound(f'export enum-ordinals.txt:', self.problems())
        self.assertFound(f'the section [{section}] is opened twice', self.problems())
        exported.write_text(original, encoding='utf-8')
        listed.write_text(original_list + f'\n[{section}]\n0 NONE\n', encoding='utf-8')
        self.assertFound(f'the section [{section}] is opened twice', self.problems())
        self.assertEqual(frozen_check.main(['--root', str(self.root)]), 1)

    def test_block_state_properties_tell_a_grown_range_from_a_removed_value(self):
        kind = 'block-state-properties'
        listed = self.lst(kind)
        self.edit(self.exp(kind), 'powered=false,true', 'powered=false,true,maybe')
        found = self.only(kind, self.problems())
        self.assertFound('[hbmsntm:machine] powered takes the value maybe that is not listed: the value range grew, register it', found)
        self.assertEqual(len(found), 1, found)
        self.edit(self.exp(kind), 'powered=false,true,maybe', 'powered=false')
        found = self.only(kind, self.problems())
        self.assertFound('powered no longer takes the listed value true (removed)', found)
        self.assertEqual(len(found), 1, found)
        self.edit(self.exp(kind), 'powered=false', 'powered=false,true')
        self.edit(self.exp(kind), 'powered=false,true\n', 'powered=false,true\nwaterlogged=false,true\n')
        self.assertFound('property waterlogged is new and must be registered', self.problems())
        self.edit(self.exp(kind), 'waterlogged=false,true\n', '')
        self.edit(listed, 'powered=false,true\n', '')
        self.assertFound('property powered is new and must be registered', self.problems())
        self.edit(listed, 'facing', 'powered=false,true\nfacing')
        self.edit(self.exp(kind), 'powered=false,true\n', '')
        self.assertFound('property powered is listed but not exported (removed)', self.problems())

    def test_block_state_properties_reorder_missing_sections_duplicates_and_malformed_lines(self):
        kind = 'block-state-properties'
        listed, exported = self.lst(kind), self.exp(kind)
        original_list, original = listed.read_text(encoding='utf-8'), exported.read_text(encoding='utf-8')
        listed.write_text(original_list.replace('age=0,1,2', 'age=2,0,1'), encoding='utf-8')
        self.assertEqual(self.problems(), [])
        for broken in ('age', '=0,1', 'age=', 'age=0,,1', 'age=0,0,1'):
            with self.subTest(broken):
                listed.write_text(original_list.replace('age=0,1,2', broken), encoding='utf-8')
                self.assertFound('malformed listed line', self.only(kind, self.problems()))
        exported.write_text(original.replace('age=0,1,2', 'age'), encoding='utf-8')
        self.assertFound("malformed exported line 'age'", self.problems())
        exported.write_text(original, encoding='utf-8')
        listed.write_text(original_list.replace('age=0,1,2\n', 'age=0,1,2\nage=0,1,2\n'), encoding='utf-8')
        self.assertFound("[hbmsntm:crop] lists ['age=0,1,2'] more than once", self.problems())
        listed.write_text(original_list.replace('age=0,1,2\n', 'age=0,1,2\nage=0\n'), encoding='utf-8')
        self.assertFound('gives the property age twice', self.problems())
        listed.write_text(original_list.replace('[hbmsntm:crop]\nage=0,1,2\n', ''), encoding='utf-8')
        self.assertFound('the exported [hbmsntm:crop] is not in the list', self.problems())
        listed.write_text(original_list + '\n[hbmsntm:crop]\nage=0\n', encoding='utf-8')
        self.assertFound('the section [hbmsntm:crop] is opened twice', self.problems())
        listed.write_text(original_list.replace('[hbmsntm:crop]', '[hbmsntm:gone]'), encoding='utf-8')
        found = self.problems()
        self.assertFound('[hbmsntm:gone] is not exported any more', found)
        self.assertFound('the exported [hbmsntm:crop] is not in the list', found)

    def test_the_plain_exported_kinds_compare_sets(self):
        for kind, section, first in (('machine-recipes', 'assembler', 'recipe_a'), ('commands', 'commands', 'hbm giveall'),
                                     ('nbt-keys', 'data_component:hbmsntm:charge', 'value long'),
                                     ('block-entity-nbt-keys', 'block_entity:hbmsntm:machine', 'Energy int')):
            with self.subTest(kind):
                listed, exported = self.lst(kind), self.exp(kind)
                original = exported.read_text(encoding='utf-8')
                self.edit(exported, first, first + '_renamed')
                found = self.only(kind, self.problems())
                self.assertFound(f'[{section}] {first} is listed but not exported (renamed or removed)', found)
                self.assertFound(f'[{section}] {first}_renamed is exported but not listed', found)
                exported.write_text(original.replace(first + '\n', ''), encoding='utf-8')
                self.assertFound(f'[{section}] {first} is listed but not exported', self.only(kind, self.problems()))
                exported.write_text(original, encoding='utf-8')
                self.edit(listed, first + '\n', '')
                self.assertFound(f'[{section}] {first} is exported but not listed', self.only(kind, self.problems()))
                original_list = listed.read_text(encoding='utf-8')
                listed.write_text(original_list + f'\n[{section}]\n{first}\n', encoding='utf-8')
                self.assertFound(f'the section [{section}] is opened twice', self.only(kind, self.problems()))
                listed.write_text(original_list.replace(f'[{section}]\n', f'[{section}]\n{first}\n{first}\n'), encoding='utf-8')
                self.assertFound(f"[{section}] lists ['{first}'] more than once", self.only(kind, self.problems()))
                listed.write_text(original_list.replace(f'[{section}]\n', f'[{section}]\n{first}\n'), encoding='utf-8')
                self.assertEqual(self.only(kind, self.problems()), [])
                exported.write_text(original.replace(f'[{section}]\n', f'[{section}]\n{first}\n'), encoding='utf-8')
                self.assertFound(f"holds ['{first}'] more than once", self.only(kind, self.problems()))
                exported.write_text(original + f'\n[{section}]\n{first}\n', encoding='utf-8')
                self.assertFound(f'export {kind}.txt:', self.only(kind, self.problems()))
                exported.write_text(original, encoding='utf-8')
                listed.write_text(original_list.replace(f'[{section}]', '[stray]'), encoding='utf-8')
                found = self.only(kind, self.problems())
                self.assertFound('[stray] is not exported any more', found)
                self.assertFound(f'the exported [{section}] is not in the list', found)

    def test_data_tags_are_listed_by_name_or_pinned_per_member(self):
        self.put('src/generated/resources/data/hbmsntm/tags/block/other.json', '{"values": []}')
        self.assertFound('[block] hbmsntm:other is in the data but not listed', self.problems())
        (self.root / 'src/generated/resources/data/hbmsntm/tags/block/other.json').unlink()
        (self.root / 'src/generated/resources/data/hbmsntm/tags/block/ore.json').rename(self.root / 'src/generated/resources/data/hbmsntm/tags/block/ore_alloy.json')
        found = self.only('data-tags', self.problems())
        self.assertFound('[block] hbmsntm:ore is listed but not in the data (renamed or removed)', found)
        self.assertFound('[block] hbmsntm:ore_alloy is in the data but not listed', found)
        (self.root / 'src/generated/resources/data/hbmsntm/tags/block/ore_alloy.json').rename(self.root / 'src/generated/resources/data/hbmsntm/tags/block/ore.json')
        self.put('src/generated/resources/data/ntm/tags/block/ore.json', '{"values": ["hbmsntm:ore_a"]}')
        self.assertFound('[block] ntm:ore is in the data but not listed', self.problems())
        (self.root / 'src/generated/resources/data/ntm/tags/block/ore.json').unlink()

    def test_data_tags_pin_members_of_foreign_tags_and_merge_both_directories(self):
        iron = self.root / 'src/main/resources/data/c/tags/block/ores/iron.json'
        iron.write_text(json.dumps({'values': ['hbmsntm:ore_iron', {'id': 'hbmsntm:x', 'required': False}]}), encoding='utf-8')
        self.assertFound('[block] c:ores/iron hbmsntm:ore_iron_deep is listed but not in the data', self.problems())
        iron.write_text(json.dumps({'values': ['hbmsntm:ore_iron', 'hbmsntm:ore_iron_deep', 'hbmsntm:x', 'hbmsntm:y']}), encoding='utf-8')
        self.assertFound('[block] c:ores/iron hbmsntm:y is in the data but not listed', self.problems())
        iron.write_text(json.dumps({'values': ['hbmsntm:ore_iron', 'hbmsntm:ore_iron_deep', {'id': 'hbmsntm:x'}]}), encoding='utf-8')
        self.assertEqual(self.only('data-tags', self.problems()), [])
        iron.write_text(json.dumps({'values': [{'required': False}]}), encoding='utf-8')
        self.assertFound('a tag value without an id', self.problems())
        iron.write_text('{', encoding='utf-8')
        self.assertFound('src/main/resources/data/c/tags/block/ores/iron.json: not readable json', self.problems())

    def test_data_tags_take_the_section_from_the_path_under_tags(self):
        structure = self.root / 'src/main/resources/data/minecraft/tags/worldgen/structure/on_map.json'
        structure.write_text(json.dumps({'values': ['#minecraft:village', 'hbmsntm:ruin']}), encoding='utf-8')
        self.assertFound('[worldgen/structure] minecraft:on_map hbmsntm:ruin is in the data but not listed', self.problems())
        structure.rename(structure.with_name('on_ruin.json'))
        found = self.problems()
        self.assertFound('[worldgen/structure] minecraft:on_map #minecraft:village is listed but not in the data', found)
        self.assertFound('[worldgen/structure] minecraft:on_ruin #minecraft:village is in the data but not listed', found)

    def test_item_tags_of_the_owned_namespaces_belong_to_item_tags_but_foreign_ones_are_pinned_here(self):
        for ns in ('c', 'ntm', 'hbmsntm'):
            self.put(f'src/main/resources/data/{ns}/tags/item/extra.json', '{"values": ["hbmsntm:x"]}')
        self.assertEqual(self.only('data-tags', self.problems()), [])
        self.put('src/main/resources/data/minecraft/tags/item/logs.json', '{"values": ["hbmsntm:pink_log", "hbmsntm:blue_log"]}')
        self.assertFound('[item] minecraft:logs hbmsntm:blue_log is in the data but not listed', self.problems())
        self.put('src/main/resources/data/neoforge/tags/item/tools.json', '{"values": ["hbmsntm:wrench"]}')
        self.assertFound('[item] neoforge:tools hbmsntm:wrench is in the data but not listed', self.problems())

    def test_hand_written_item_tags_of_the_owned_namespaces_are_checked_by_item_tags(self):
        extra = self.root / 'src/main/resources/data/hbmsntm/tags/item/extra.json'
        self.put('src/main/resources/data/hbmsntm/tags/item/extra.json', '{"values": ["hbmsntm:x"]}')
        self.assertFound('item-tags.txt: item tag hbmsntm:extra is not in the frozen list', self.problems())
        self.edit(self.lst('item-tags'), '[names]\nc:ingots/steel\n', '[names]\nc:ingots/steel\nhbmsntm:extra\n')
        self.assertEqual(self.problems(), [])
        extra.unlink()
        self.assertFound('published tag hbmsntm:extra is neither generated nor hand-written', self.problems())
        self.edit(self.lst('item-tags'), 'hbmsntm:extra\n', '')
        self.assertEqual(self.problems(), [])

    def test_a_hand_written_item_tag_merges_with_the_generated_one_of_the_same_name(self):
        self.lst('item-tags').write_text('[names]\n\n[members]\nc:ingots/steel hbmsntm:ingot_steel\n', encoding='utf-8')
        self.put('src/generated/resources/data/c/tags/item/ingots/steel.json', '{"values": ["hbmsntm:ingot_steel"]}')
        self.assertEqual(self.problems(), [])
        self.put('src/main/resources/data/c/tags/item/ingots/steel.json', '{"values": ["hbmsntm:ingot_steel_alt"]}')
        self.assertFound('c:ingots/steel holds members the list does not register [\'hbmsntm:ingot_steel_alt\']', self.problems())
        self.put('src/generated/resources/data/c/tags/item/ingots/steel.json', '{"values": []}')
        self.assertFound('c:ingots/steel no longer holds the listed members [\'hbmsntm:ingot_steel\']', self.problems())

    def test_an_empty_tag_of_another_namespace_is_listed_by_its_bare_name(self):
        for text in ('{"values": []}', '{"replace": true, "values": []}', '{"replace": true}'):
            with self.subTest(text):
                self.put('src/main/resources/data/c/tags/block/empty.json', text)
                self.assertFound('[block] c:empty is in the data but not listed', self.problems())
                self.edit(self.lst('data-tags'), 'hbmsntm:ore\n', 'hbmsntm:ore\nc:empty\n')
                self.assertEqual(self.only('data-tags', self.problems()), [])
                self.assertIn('c:empty\n', self.current('data-tags')[1])
                (self.root / 'src/main/resources/data/c/tags/block/empty.json').unlink()
                self.assertFound('[block] c:empty is listed but not in the data', self.problems())
                self.edit(self.lst('data-tags'), 'c:empty\n', '')
        self.put('src/main/resources/data/c/tags/block/ores/iron.json', '{"replace": true, "values": []}')
        found = self.problems()
        self.assertFound('[block] c:ores/iron hbmsntm:x is listed but not in the data', found)
        self.assertFound('[block] c:ores/iron hbmsntm:ore_iron_deep is listed but not in the data', found)
        self.assertFalse(any('c:ores/iron is in the data but not listed' in p for p in found), found)

    def test_data_tags_sections_missing_on_either_side_and_duplicates_fail(self):
        listed = self.lst('data-tags')
        self.edit(listed, '[fluid]\nminecraft:water hbmsntm:brine\n\n', '')
        self.assertFound('the data holds a [fluid] that is not in the list (1 names)', self.problems())
        self.edit(listed, '[item]', '[fluid]\nminecraft:water hbmsntm:brine\n\n[item]')
        (self.root / 'src/main/resources/data/minecraft/tags/fluid/water.json').unlink()
        self.assertFound('[fluid] has no entries in the data any more', self.problems())
        (self.root / 'src/main/resources/data/minecraft/tags/fluid/water.json').write_text('{"values": ["hbmsntm:brine"]}', encoding='utf-8')
        self.edit(listed, 'minecraft:water hbmsntm:brine\n', 'minecraft:water hbmsntm:brine\nminecraft:water hbmsntm:brine\n')
        self.assertFound("[fluid] lists ['minecraft:water hbmsntm:brine'] more than once", self.problems())
        self.edit(listed, 'minecraft:water hbmsntm:brine\nminecraft:water hbmsntm:brine\n', 'minecraft:water hbmsntm:brine\n')
        listed.write_text(listed.read_text(encoding='utf-8') + '\n[fluid]\nminecraft:lava hbmsntm:brine\n', encoding='utf-8')
        self.assertFound('the section [fluid] is opened twice', self.problems())

    def test_data_ids_cover_both_directories_and_every_namespace(self):
        found = self.problems()
        self.assertEqual(found, [])
        self.put('src/main/resources/data/hbmsntm/recipe/new.json', '{}')
        self.assertFound('[recipe] hbmsntm:new is in the data but not listed', self.problems())
        (self.root / 'src/main/resources/data/hbmsntm/recipe/new.json').rename(self.root / 'src/generated/resources/data/hbmsntm/recipe/new.json')
        self.assertFound('[recipe] hbmsntm:new is in the data but not listed', self.problems())
        (self.root / 'src/generated/resources/data/hbmsntm/recipe/new.json').unlink()
        self.put('src/generated/resources/data/other/loot_table/x/y.json', '{}')
        self.assertFound('[loot_table] other:x/y is in the data but not listed', self.problems())
        (self.root / 'src/generated/resources/data/other/loot_table/x/y.json').unlink()
        (self.root / 'src/main/resources/data/hbmsntm/recipe/sub/bar.json').rename(self.root / 'src/main/resources/data/hbmsntm/recipe/sub/baz2.json')
        found = self.problems()
        self.assertFound('[recipe] hbmsntm:sub/bar is listed but not in the data (renamed or removed)', found)
        self.assertFound('[recipe] hbmsntm:sub/baz2 is in the data but not listed', found)
        (self.root / 'src/generated/resources/data/hbmsntm/advancement/recipes/misc/foo.json').unlink()
        self.assertFound('[advancement] has no entries in the data any more', self.problems())

    def test_data_ids_sections_missing_on_the_list_side_and_duplicates_fail(self):
        listed = self.lst('data-ids')
        self.edit(listed, '[loot_table]\nhbmsntm:blocks/foo\n\n', '')
        self.assertFound('the data holds a [loot_table] that is not in the list (1 names)', self.problems())
        self.edit(listed, '[advancement]', '[loot_table]\nhbmsntm:blocks/foo\n\n[advancement]')
        self.edit(listed, 'hbmsntm:foo\n', 'hbmsntm:foo\nhbmsntm:foo\n')
        self.assertFound("[recipe] lists ['hbmsntm:foo'] more than once", self.problems())
        self.edit(listed, 'hbmsntm:foo\nhbmsntm:foo\n', 'hbmsntm:foo\n')
        listed.write_text(listed.read_text(encoding='utf-8') + '[recipe]\n', encoding='utf-8')
        self.assertFound('the section [recipe] is opened twice', self.problems())

    def test_sourced_kinds_check_the_path_and_the_literal_but_not_the_line(self):
        found = self.problems()
        self.assertEqual(found, [])
        listed = self.lst('save-format-names')
        self.edit(listed, 'Sample.java.txt:2', 'Sample.java.txt:900')
        self.assertEqual(self.problems(), [])
        sample = self.root / 'src/main/java/com/hbm/Sample.java.txt'
        original = sample.read_text(encoding='utf-8')
        sample.write_text(original.replace('"hbmsntm_data"', '"hbmsntm_data2"'), encoding='utf-8')
        self.assertFound('src/main/java/com/hbm/Sample.java.txt no longer contains "hbmsntm_data"', self.problems())
        sample.write_text(original.replace('"charge state"', '"charge"'), encoding='utf-8')
        self.assertFound('no longer contains "charge state"', self.only('item-data-keys', self.problems()))
        sample.write_text(original.replace('"Slot"', 'Slot'), encoding='utf-8')
        found = self.problems()
        self.assertFound('no longer contains "Slot"', self.only('save-format-names', found))
        self.assertFound('no longer contains "Slot"', self.only('item-data-keys', found))
        sample.rename(sample.with_name('Moved.java.txt'))
        self.assertFound('src/main/java/com/hbm/Sample.java.txt does not exist', self.only('save-format-names', self.problems()))

    def test_sourced_kinds_reject_bad_paths_and_line_numbers(self):
        listed = self.lst('save-format-names')
        outside = self.root.parent / 'outside-frozen-check.txt'
        outside.write_text('"hbmsntm_data"\n', encoding='utf-8')
        self.addCleanup(outside.unlink, missing_ok=True)
        cases = {'a ../outside-frozen-check.txt:1': 'is not a path inside the NEO root',
                 'a src/../../outside-frozen-check.txt:1': 'is not a path inside the NEO root',
                 f'a {outside}:1': 'is not a path inside the NEO root',
                 'a src/main/java/com/hbm/Sample.java.txt:0': 'has no positive line number',
                 'a src/main/java/com/hbm/Sample.java.txt:-3': 'has no positive line number',
                 'a src/main/java/com/hbm/Sample.java.txt:two': 'has no positive line number',
                 'a src/main/java/com/hbm/Sample.java.txt:': 'has no positive line number',
                 'a src/main/java/com/hbm/Sample.java.txt': "a line is '<name> <path>:<line> [<literal>]'",
                 'a': "a line is '<name> <path>:<line> [<literal>]'"}
        for line, message in cases.items():
            with self.subTest(line):
                listed.write_text(f'[saved_data]\n{line}\n', encoding='utf-8')
                self.assertFound(message, self.only('save-format-names', self.problems()))
        listed.write_text('[saved_data]\nhbmsntm_data src/main/java/com/hbm/Sample.java.txt:2\nhbmsntm_data src/main/java/com/hbm/Sample.java.txt:2\n', encoding='utf-8')
        self.assertFound('more than once', self.problems())
        listed.write_text('[saved_data]\nhbmsntm_data src/main/java/com/hbm/Sample.java.txt:2\n[saved_data]\n', encoding='utf-8')
        self.assertFound('the section [saved_data] is opened twice', self.problems())

    def test_a_missing_list_fails_when_its_source_exists(self):
        for kind in ('enum-ordinals', 'positional-tables', 'block-state-properties', 'machine-recipes', 'commands', 'nbt-keys', 'block-entity-nbt-keys'):
            with self.subTest(kind):
                saved = self.lst(kind).read_text(encoding='utf-8')
                self.lst(kind).unlink()
                self.assertFound(f'{kind}.txt: the list is missing from migration/frozen although build/migration/frozen-export/{kind}.txt exists', self.problems())
                self.exp(kind).rename(self.exp(kind).with_suffix('.moved'))
                self.assertEqual(self.problems(), [])
                self.exp(kind).with_suffix('.moved').rename(self.exp(kind))
                self.lst(kind).write_text(saved, encoding='utf-8')
        for kind in ('data-tags', 'data-ids'):
            with self.subTest(kind):
                saved = self.lst(kind).read_text(encoding='utf-8')
                self.lst(kind).unlink()
                self.assertFound(f'{kind}.txt: the list is missing from migration/frozen although src/generated/resources/data exists', self.problems())
                self.lst(kind).write_text(saved, encoding='utf-8')
        for kind in ('save-format-names', 'item-data-keys'):
            with self.subTest(kind):
                self.lst(kind).unlink()
                self.assertFound(f'{kind}.txt: the list is missing from migration/frozen although src/main/java exists', self.problems())
        shutil.rmtree(self.root / 'src/main/java')
        self.assertEqual(self.only('save-format-names', self.problems()), [])
        shutil.rmtree(self.root / 'src/generated/resources/data')
        for kind in ('item-tags', 'data-tags', 'data-ids'):
            self.lst(kind).unlink()
        self.assertFound('data-tags.txt: the list is missing from migration/frozen although src/main/resources/data exists', self.problems())
        shutil.rmtree(self.root / 'src/main/resources/data')
        self.assertEqual([p for p in self.problems() if 'is missing' in p], [])

    def test_a_missing_data_list_fails_when_only_the_hand_written_directory_exists(self):
        shutil.rmtree(self.root / 'src/generated/resources/data')
        for kind in ('item-tags', 'data-tags', 'data-ids'):
            with self.subTest(kind):
                saved = self.lst(kind).read_text(encoding='utf-8')
                self.lst(kind).unlink()
                self.assertFound(f'{kind}.txt: the list is missing from migration/frozen although src/main/resources/data exists', self.problems())
                self.lst(kind).write_text(saved, encoding='utf-8')

    def test_with_a_gametest_log_every_exported_kind_needs_its_list_even_without_its_export(self):
        log = self.root / 'gametest.log'
        log.write_text('BUILD SUCCESSFUL\n', encoding='utf-8')
        exported = ('registry-ids', 'block-entity-types', 'config-keys', 'enum-ordinals', 'positional-tables', 'block-state-properties',
                    'machine-recipes', 'commands', 'nbt-keys', 'block-entity-nbt-keys')
        with mock.patch.object(frozen_check, 'creation_time', return_value=1000.0):
            self.stamp_exports(2000)
            self.assertEqual(frozen_check.check(self.root, log)[1], [])
            for kind in exported:
                with self.subTest(kind):
                    saved, backup = self.lst(kind).read_bytes(), self.exp(kind).read_bytes()
                    self.lst(kind).unlink()
                    self.exp(kind).unlink()
                    self.assertEqual([p for p in self.problems() if 'is missing' in p], [], 'without the log nothing is missing when the export is gone too')
                    found = frozen_check.check(self.root, log)[1]
                    self.assertFound(f'{kind}.txt: the list is missing from migration/frozen (a GameTest run is checked', found)
                    self.assertEqual(frozen_check.main(['--root', str(self.root), '--gametest-log', str(log)]), 1)
                    self.lst(kind).write_bytes(saved)
                    self.exp(kind).write_bytes(backup)
                    os.utime(self.exp(kind), (2000, 2000))
            self.assertEqual(frozen_check.check(self.root, log)[1], [])

    def current(self, kind):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = frozen_check.main(['--root', str(self.root), '--current', kind])
        return code, out.getvalue(), err.getvalue()

    def test_current_prints_the_side_the_list_is_compared_with_in_list_format(self):
        for kind in ('enum-ordinals', 'positional-tables', 'block-state-properties', 'machine-recipes', 'commands', 'nbt-keys', 'block-entity-nbt-keys', 'data-tags', 'data-ids'):
            with self.subTest(kind):
                code, out, err = self.current(kind)
                self.assertEqual((code, err), (0, ''))
                saved = self.lst(kind).read_text(encoding='utf-8')
                self.lst(kind).write_text(out, encoding='utf-8')
                self.assertEqual(self.only(kind, self.problems()), [])
                self.lst(kind).write_text(saved, encoding='utf-8')

    def test_current_normalises_and_sorts_an_export(self):
        self.exp('enum-ordinals').write_text('# noted\n[com.hbm.B]\n10 TEN\n\n2   TWO\n\n[com.hbm.A]\n3 THREE\n3 THREE\n', encoding='utf-8')
        code, out, _ = self.current('enum-ordinals')
        self.assertEqual((code, out), (0, '[com.hbm.A]\n3 THREE\n\n[com.hbm.B]\n10 TEN\n2   TWO\n'))
        # Numbers sort as numbers (not as text), negative ones first; a line that does not parse goes last.
        self.exp('enum-ordinals').write_text('[com.hbm.B]\n100 HUNDRED\n10 TEN\n2 TWO\nbroken\n-1 MINUS\n9 NINE\n-12 MINUS_TWELVE\n0 ZERO\n', encoding='utf-8')
        code, out, _ = self.current('enum-ordinals')
        self.assertEqual((code, out), (0, '[com.hbm.B]\n-12 MINUS_TWELVE\n-1 MINUS\n0 ZERO\n2 TWO\n9 NINE\n10 TEN\n100 HUNDRED\nbroken\n'))
        self.exp('commands').write_text('[commands]\nb c\n  a  \n', encoding='utf-8')
        self.assertEqual(self.current('commands'), (0, '[commands]\na\nb c\n', ''))
        self.exp('commands').write_text('[commands]\na\n[commands]\nb\n', encoding='utf-8')
        code, out, err = self.current('commands')
        self.assertEqual((code, out), (1, ''))
        self.assertIn('the section [commands] is opened twice', err)
        self.exp('commands').unlink()
        code, _, err = self.current('commands')
        self.assertEqual(code, 1)
        self.assertIn('no export build/migration/frozen-export/commands.txt', err)

    def test_current_of_the_data_kinds_and_item_tags(self):
        code, out, _ = self.current('data-ids')
        self.assertEqual(code, 0)
        self.assertEqual(out, '[advancement]\nhbmsntm:recipes/misc/foo\n\n[loot_table]\nhbmsntm:blocks/foo\n\n[recipe]\nhbmsntm:foo\nhbmsntm:sub/bar\nminecraft:baz\n')
        code, out, _ = self.current('data-tags')
        self.assertIn('[block]\nc:ores/iron hbmsntm:ore_iron\nc:ores/iron hbmsntm:ore_iron_deep\nc:ores/iron hbmsntm:x\nhbmsntm:ore\n', out)
        self.assertIn('[worldgen/structure]\nminecraft:on_map #minecraft:village\n', out)
        self.assertNotIn('ingots/steel', out)
        self.put('src/generated/resources/data/c/tags/item/empty.json', '{"values": []}')
        self.assertEqual(self.current('item-tags'), (0, '[generated]\nc:empty\nc:ingots/steel hbmsntm:ingot_steel\n', ''))

    def test_current_has_nothing_to_print_for_a_hand_written_or_unknown_kind(self):
        for kind in ('save-format-names', 'item-data-keys'):
            code, out, err = self.current(kind)
            self.assertEqual((code, out), (2, ''))
            self.assertIn('has no current side', err)
        code, out, err = self.current('nope')
        self.assertEqual((code, out), (2, ''))
        self.assertIn('no such kind', err)

    def run_main(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = frozen_check.main(['--root', str(self.root), *args])
        return code, out.getvalue(), err.getvalue()

    def test_diff_prints_only_the_names_the_list_lacks_in_list_format(self):
        for kind in ('enum-ordinals', 'commands', 'data-ids', 'block-state-properties', 'item-tags'):
            with self.subTest(kind):
                self.assertEqual(self.run_main('--diff', kind), (0, '', ''))
        self.edit(self.exp('commands'), '[commands]\n', '[commands]\nzz new\n')
        self.put(frozen_check.EXPORT + '/registry-ids.txt', self.exp('registry-ids').read_text(encoding='utf-8') + '\n[hbmsntm:brand_new]\nhbmsntm:one\n')
        self.assertEqual(self.run_main('--diff', 'commands'), (0, '[commands]\nzz new\n', ''))
        self.assertTrue(self.run_main('--diff', 'registry-ids')[1].endswith('[hbmsntm:brand_new]\nhbmsntm:one\n'))
        self.edit(self.exp('enum-ordinals'), '2 MOSS\n', '2 MOSS\n3 VINE\n')
        self.assertEqual(self.run_main('--diff', 'enum-ordinals'), (0, '[com.hbm.items.ItemEnums$EnumPlantType]\n3 VINE\n', ''))
        self.put('src/generated/resources/data/c/tags/item/dusts/iron.json', '{"values": ["hbmsntm:powder_iron"]}')
        self.assertEqual(self.run_main('--diff', 'item-tags'), (0, '[names]\nc:dusts/iron\n', ''))
        # A listed name that is gone is the check's to report; --diff only prints what is new.
        self.edit(self.exp('commands'), 'zz new\n', '')
        self.assertNotIn('zz', self.run_main('--diff', 'commands')[1])
        for kind in ('save-format-names', 'nope'):
            self.assertEqual(self.run_main('--diff', kind)[0], 2)

    def test_diff_of_block_state_properties_prints_new_and_grown_lines(self):
        listed = self.lst('block-state-properties').read_text(encoding='utf-8')
        self.edit(self.exp('block-state-properties'), 'facing=north,east,south,west', 'facing=north,east,south,west,up')
        self.edit(self.exp('block-state-properties'), 'powered=false,true', 'powered=false,true\nlit=false,true')
        code, out, _ = self.run_main('--diff', 'block-state-properties')
        self.assertEqual((code, out), (0, '[hbmsntm:machine]\nfacing=north,east,south,west,up\nlit=false,true\n'))
        self.assertEqual(self.run_main('--append', 'block-state-properties')[0], 2)
        self.assertEqual(listed, self.lst('block-state-properties').read_text(encoding='utf-8'))

    def test_append_writes_new_names_at_the_end_of_their_sections_and_the_list_passes(self):
        self.edit(self.exp('commands'), '[commands]\n', '[commands]\nzz new\n')
        before = self.lst('commands').read_text(encoding='utf-8')
        code, out, _ = self.run_main('--append', 'commands')
        self.assertEqual(code, 0, out)
        after = self.lst('commands').read_text(encoding='utf-8')
        self.assertTrue(after.startswith(before.rstrip('\n')), after)
        self.assertIn('zz new\n', after)
        self.assertEqual(self.only('commands', self.problems()), [])
        self.assertEqual(self.run_main('--diff', 'commands'), (0, '', ''))
        # A new section goes to the end of the file.
        self.put(frozen_check.EXPORT + '/registry-ids.txt', self.exp('registry-ids').read_text(encoding='utf-8') + '\n[hbmsntm:brand_new]\nhbmsntm:one\n')
        self.assertEqual(self.run_main('--append', 'registry-ids')[0], 0)
        self.assertTrue(self.lst('registry-ids').read_text(encoding='utf-8').endswith('\n\n[hbmsntm:brand_new]\nhbmsntm:one\n'))
        self.assertEqual(self.only('registry-ids', self.problems()), [])

    def test_append_refuses_a_list_whose_listed_name_is_gone_or_changed(self):
        self.edit(self.exp('commands'), '[commands]\n', '[commands]\nzz new\n')
        listed = self.lst('commands').read_text(encoding='utf-8')
        gone = next(line for line in listed.splitlines() if line and not line.startswith(('#', '[')))
        self.edit(self.exp('commands'), gone + '\n', '')
        code, out, _ = self.run_main('--append', 'commands')
        self.assertEqual(code, 1)
        self.assertIn(f'[commands] {gone} is gone or changed', out)
        self.assertEqual(listed, self.lst('commands').read_text(encoding='utf-8'))
        # Ordered kinds: a renamed number refuses; so does a new number inside the listed range.
        ordinals = self.lst('enum-ordinals').read_text(encoding='utf-8')
        self.edit(self.exp('enum-ordinals'), '1 FERN', '1 RENAMED')
        self.assertEqual(self.run_main('--append', 'enum-ordinals')[0], 1)
        self.edit(self.exp('enum-ordinals'), '1 RENAMED', '1 FERN')
        self.edit(self.lst('enum-ordinals'), '1 FERN\n', '')
        self.edit(self.exp('enum-ordinals'), '2 MOSS\n', '2 MOSS\n3 VINE\n')
        code, out, _ = self.run_main('--append', 'enum-ordinals')
        self.assertEqual(code, 1)
        self.assertIn('1 FERN is new inside the listed range', out)
        self.assertNotIn('3 VINE', self.lst('enum-ordinals').read_text(encoding='utf-8'))
        self.lst('enum-ordinals').write_text(ordinals, encoding='utf-8')
        code, out, _ = self.run_main('--append', 'enum-ordinals')
        self.assertEqual(code, 0, out)
        self.assertIn('2 MOSS\n3 VINE\n', self.lst('enum-ordinals').read_text(encoding='utf-8'))
        for kind in ('save-format-names', 'item-data-keys'):
            self.assertEqual(self.run_main('--append', kind)[0], 2)

    def test_append_of_item_tags_adds_names_and_members_and_keeps_crlf(self):
        self.put('src/generated/resources/data/c/tags/item/dusts/iron.json', '{"values": ["hbmsntm:powder_iron"]}')
        lines = self.lst('item-tags').read_text(encoding='utf-8')
        self.lst('item-tags').write_bytes(lines.replace('\n', '\r\n').encode('utf-8'))
        member_line = next((line for line in lines.splitlines() if ' ' in line and not line.startswith('#')), None)
        if member_line:
            tag = member_line.split()[0]
            path = self.root / 'src/generated/resources/data' / tag.split(':')[0] / 'tags/item' / (tag.split(':')[1] + '.json')
            values = json.loads(path.read_text(encoding='utf-8'))['values'] + ['hbmsntm:added_member']
            path.write_text(json.dumps({'values': values}), encoding='utf-8')
        code, out, _ = self.run_main('--append', 'item-tags')
        self.assertEqual(code, 0, out)
        data = self.lst('item-tags').read_bytes()
        self.assertEqual(data.count(b'\n'), data.count(b'\r\n'))
        self.assertIn(b'c:dusts/iron\r\n', data)
        if member_line:
            self.assertIn(f'{tag} hbmsntm:added_member'.encode('utf-8'), data)
        self.assertEqual(self.only('item-tags', self.problems()), [])

    def stamp_exports(self, when):
        for path in (self.root / frozen_check.EXPORT).glob('*.txt'):
            os.utime(path, (when, when))

    def test_gametest_log_dates_every_export_the_run_reads(self):
        log = self.root / 'gametest.log'
        log.write_text('BUILD SUCCESSFUL\n', encoding='utf-8')
        with mock.patch.object(frozen_check, 'creation_time', return_value=1000.0):
            self.stamp_exports(2000)
            self.assertEqual(frozen_check.check(self.root, log)[1], [])
            self.assertEqual(frozen_check.main(['--root', str(self.root), '--gametest-log', str(log)]), 0)
            os.utime(self.exp('commands'), (999, 999))
            found = frozen_check.check(self.root, log)[1]
            self.assertEqual(len(found), 1, found)
            self.assertIn('commands.txt: export older than the GameTest run', found[0])
            self.assertEqual(frozen_check.main(['--root', str(self.root), '--gametest-log', str(log)]), 1)
            self.assertEqual(frozen_check.check(self.root)[1], [])
            os.utime(self.exp('commands'), (1000, 1000))
            self.assertEqual(frozen_check.check(self.root, log)[1], [])

    def test_gametest_log_that_is_missing_or_cannot_be_dated_fails(self):
        log = self.root / 'gametest.log'
        found = frozen_check.check(self.root, log)[1]
        self.assertEqual(len(found), 1, found)
        self.assertIn('does not exist', found[0])
        log.write_text('', encoding='utf-8')
        with mock.patch.object(frozen_check, 'creation_time', return_value=None):
            found = frozen_check.check(self.root, log)[1]
        self.assertEqual(len(found), 1, found)
        self.assertIn('no creation time (st_birthtime)', found[0])
        self.assertEqual(frozen_check.main(['--root', str(self.root), '--gametest-log', str(self.root / 'absent.log')]), 1)


if __name__ == '__main__':
    unittest.main()
