"""Shared paths and helpers for the acceptance tools (Mac, loopback only).

Every tool keeps its state under build/migration/accept/ of the NEO checkout that holds this file; nothing here
writes into the repository's tracked tree. Python standard library only.
"""
import datetime
import hashlib
import json
import os
import re
import shutil
import socket
import uuid
from pathlib import Path

REPO = Path(__file__).resolve().parents[3]
STATE = REPO / 'build' / 'migration' / 'accept'
RUN = REPO / 'run'
SESSION = STATE / 'server-session.json'
PASSWORD = STATE / 'rcon.password'
WORLDS = STATE / 'worlds.json'
CLIENTS = STATE / 'clients'
CONFIG_BACKUPS = STATE / 'config-backups'
WORLD_PREFIX = 'accept-'
LOOPBACK = '127.0.0.1'
BUILD_SH = REPO / 'tools' / 'migration' / 'build.sh'
GRADLE_USER_HOME = REPO / '.gradle' / 'user-home'
# The common config's meteor switches (CommonConfig.java, [explosion] enableMeteorStrikes / enableMeteorShowers, both on by default).
COMMON_CONFIG = 'hbmsntm-common.toml'
METEOR_SECTION = 'explosion'
METEOR_KEYS = ('enableMeteorStrikes', 'enableMeteorShowers')


def now_tag():
    return datetime.datetime.now().strftime('%Y%m%d-%H%M%S')


def sha256(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def read_json(path, default=None):
    path = Path(path)
    if not path.is_file():
        return default
    return json.loads(path.read_text(encoding='utf-8'))


def write_json(path, data):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def offline_uuid(name):
    """UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(UTF_8)): MD5 with the version 3 and variant bits set."""
    return str(uuid.UUID(bytes=hashlib.md5(('OfflinePlayer:' + name).encode('utf-8')).digest(), version=3))


def port_free(port):
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            s.bind((LOOPBACK, port))
        except OSError:
            return False
    return True


def pid_alive(pid):
    if not pid:
        return False
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return False
    except PermissionError:
        return True
    return True


def rel(path):
    """Repository-relative path for messages and records, absolute when outside the repository."""
    path = Path(path).resolve()
    try:
        return path.relative_to(REPO).as_posix()
    except ValueError:
        return path.as_posix()


def resolve(path):
    """Paths on the command line are relative to the repository root, not the shell's directory."""
    path = Path(path)
    return path if path.is_absolute() else REPO / path


# ---------------------------------------------------------------- meteors off in acceptance games

def config_path_allowed(path):
    """The resolved path when it lies under build/ or run/ of this checkout (build/migration/accept/ holds the clients, the
    work directories of oldworld.py are anywhere under build/); anything else (a user's game directory, a symlink leading
    out) is refused, so the config rewrite never reaches a real game instance. The resolved path is compared with the bases
    as they are spelled (REPO is resolved already), not with their resolved form: a base that is itself a link resolves to
    somewhere else and so no longer contains the path, where comparing resolved with resolved would accept whatever the link
    points at."""
    resolved = Path(path).resolve()
    for base in (STATE, REPO / 'build', RUN):
        try:
            resolved.relative_to(Path(os.path.abspath(base)))
            return resolved
        except ValueError:
            pass
    raise SystemExit('refusing to write %s: only build/ and run/ of this checkout' % path)


def toml_keys(text, section, keys):
    """{key: (line index, raw value) or None} for `keys` directly in table [section], and the lines (ends kept). NightConfig
    writes one `key = value` per line under its table header; a key found twice in the table is an error."""
    found = dict.fromkeys(keys)
    lines = text.splitlines(keepends=True)
    current = None
    for i, line in enumerate(lines):
        header = re.match(r'\s*\[([^\[\]]+)\]\s*(#.*)?$', line)
        if header:
            current = header.group(1).strip().strip('"')
            continue
        m = re.match(r'\s*([A-Za-z0-9_]+)\s*=\s*([^\s#]+)', line)
        if current == section and m and m.group(1) in found:
            if found[m.group(1)] is not None:
                raise SystemExit('%s appears twice in [%s]' % (m.group(1), section))
            found[m.group(1)] = (i, m.group(2))
    return found, lines


def read_meteors(path):
    """The meteor switches as the file holds them ('false', 'true', ...; None for a missing line or file)."""
    path = Path(path)
    if not path.is_file():
        return dict.fromkeys(METEOR_KEYS)
    found, _ = toml_keys(path.read_bytes().decode('utf-8'), METEOR_SECTION, METEOR_KEYS)
    return {k: (v[1] if v else None) for k, v in found.items()}


def meteors_off(values):
    return all(values.get(k) == 'false' for k in METEOR_KEYS)


def check_meteor_lines(path):
    """Refuses an existing common config without one of the switch lines: a renamed key must not pass as switched off."""
    path = config_path_allowed(path)
    if path.is_file():
        missing = [k for k, v in read_meteors(path).items() if v is None]
        if missing:
            raise SystemExit('%s has no %s line in [%s]; meteors cannot be switched off' % (rel(path), ', '.join(missing), METEOR_SECTION))
    return path


def write_meteors_off(path):
    """Sets both meteor switches of a common config to false before the game that reads it starts; returns the record.
    Only the value of each switch line changes (the file's bytes otherwise stay, line ends included). A missing file gets only
    the [explosion] table with the two switches: NeoForge reads common configs while loading (CommonModLoader.begin, "Config
    loading"), finds the file incomplete, keeps a copy as hbmsntm-common-1.toml.bak and writes the full file with every other
    key at its default and the two switches as given (FML ConfigTracker.loadConfig, ModConfigSpec.correct keeps a value that
    passes its spec); the caller's restore removes both files again."""
    path = check_meteor_lines(path)
    record = dict(path=rel(path), existed=path.is_file(), before=read_meteors(path) if path.is_file() else None)
    if path.is_file():
        text = path.read_bytes().decode('utf-8')
        found, lines = toml_keys(text, METEOR_SECTION, METEOR_KEYS)
        for key, (i, value) in found.items():
            if value != 'false':
                lines[i] = re.sub(r'(=\s*)[^\s#]+', r'\g<1>false', lines[i], count=1)
        new = ''.join(lines)
        if new != text:
            path.write_bytes(new.encode('utf-8'))
    else:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(('[%s]\n' % METEOR_SECTION + ''.join('\t%s = false\n' % k for k in METEOR_KEYS)).encode('utf-8'))
    record['written'] = read_meteors(path)
    if not meteors_off(record['written']):
        raise SystemExit('%s: meteor switches read back as %s' % (rel(path), record['written']))
    return record


def config_files(config_dir):
    """The common config and NeoForge's numbered copies of it (hbmsntm-common-<n>.toml.bak, written when it corrects the file)."""
    config_dir = Path(config_dir)
    names = [COMMON_CONFIG] + sorted(p.name for p in config_dir.glob('hbmsntm-common-*.toml.bak') if p.is_file() and not p.is_symlink())
    return names


def client_name_ok(name):
    """client.py's player-name rule (3-16 of [A-Za-z0-9_]); a client name becomes part of the backup paths, so it is checked
    before any of them is written."""
    import client
    return client.name_ok(name)


def backup_config(name, config_dir):
    """Backs up a client's common-config files to CONFIG_BACKUPS/<name>-<time>/ and records the pending restore in
    CONFIG_BACKUPS/<name>.json (kept until a restore matches, like server.py's session)."""
    client_name_ok(name)
    config_dir = config_path_allowed(config_dir)
    dest = CONFIG_BACKUPS / ('%s-%s' % (name, now_tag()))
    files = {}
    for f in config_files(config_dir):
        src = config_dir / f
        if src.is_file():
            (dest / 'files').mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, dest / 'files' / f)
            files[f] = sha256(src)
            if sha256(dest / 'files' / f) != files[f]:
                raise SystemExit('backup copy differs: ' + f)
        else:
            files[f] = None
    pending = dict(name=name, config_dir=str(config_dir), backup=str(dest), files=files, at=now_tag())
    write_json(dest / 'manifest.json', pending)
    write_json(CONFIG_BACKUPS / ('%s.json' % name), pending)
    return pending


def restore_config(name):
    """Puts a client's backed-up common-config files back byte for byte, removes the ones that were absent and new numbered
    copies, and checks the hashes; the pending record goes only when they match. None when nothing is pending."""
    client_name_ok(name)
    marker = CONFIG_BACKUPS / ('%s.json' % name)
    pending = read_json(marker)
    if not pending:
        return None
    config_dir = config_path_allowed(pending['config_dir'])
    dest = Path(pending['backup'])
    if not config_dir.is_dir():
        # the client directory was removed after the run died (client.py clean): nothing is left to put back
        report = dict(backup=rel(dest), restored=[], removed=[], mismatched=[], ok=True, config_dir_gone=rel(config_dir))
        marker.unlink()
        return report
    for f in pending['files']:
        if (config_dir / f).is_symlink():
            raise SystemExit('refusing to restore over or remove the link %s in %s; the backup stays pending' % (f, rel(config_dir)))
    restored, removed, mismatched = [], [], []
    for f, digest in sorted(pending['files'].items()):
        target = config_dir / f
        if digest is None:
            if target.is_file():
                target.unlink()
                removed.append(f)
        elif not target.is_file() or sha256(target) != digest:
            shutil.copy2(dest / 'files' / f, target)
            restored.append(f)
    for f in config_files(config_dir):
        if f not in pending['files'] and (config_dir / f).is_file():
            (config_dir / f).unlink()
            removed.append(f)
    for f, digest in pending['files'].items():
        target = config_dir / f
        if (digest is None and target.exists()) or (digest is not None and (not target.is_file() or sha256(target) != digest)):
            mismatched.append(f)
    report = dict(backup=rel(dest), restored=restored, removed=removed, mismatched=mismatched, ok=not mismatched)
    write_json(dest / 'restore-report.json', report)
    if not mismatched:
        marker.unlink()
    return report
