import hashlib
import importlib
import shutil
import socket
import struct
import sys
import tempfile
import threading
import unittest
from argparse import Namespace
from pathlib import Path
from unittest import mock


ACCEPTANCE = Path(__file__).resolve().parents[1] / "acceptance"
sys.path.insert(0, str(ACCEPTANCE))
common = importlib.import_module("common")
rcon = importlib.import_module("rcon")
server = importlib.import_module("server")
client = importlib.import_module("client")
chat = importlib.import_module("chat")


def java_offline_uuid(name):
    # UUID.nameUUIDFromBytes: MD5, then version 3 in byte 6 and the IETF variant in byte 8.
    b = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode("utf-8")).digest())
    b[6] = (b[6] & 0x0F) | 0x30
    b[8] = (b[8] & 0x3F) | 0x80
    h = b.hex()
    return "%s-%s-%s-%s-%s" % (h[:8], h[8:12], h[12:16], h[16:20], h[20:])


class FakeRcon(threading.Thread):
    """Answers like RconClient: one packet per read, replies split at 4096 bytes, unknown types echoed."""

    def __init__(self, password, reply):
        super().__init__(daemon=True)
        self.sock = socket.socket()
        self.sock.bind(("127.0.0.1", 0))
        self.sock.listen(1)
        self.port = self.sock.getsockname()[1]
        self.password, self.reply = password, reply
        self.received = []

    def send(self, conn, rid, kind, body):
        data = body.encode("utf-8")
        conn.sendall(struct.pack("<iii", len(data) + 10, rid, kind) + data + b"\x00\x00")

    def run(self):
        conn, _ = self.sock.accept()
        with conn:
            while True:
                head = conn.recv(4)
                if len(head) < 4:
                    return
                (length,) = struct.unpack("<i", head)
                body = b""
                while len(body) < length:
                    body += conn.recv(length - len(body))
                rid, kind = struct.unpack_from("<ii", body)
                text = body[8:-2].decode("utf-8")
                self.received.append((kind, text))
                if kind == 3:
                    self.send(conn, rid if text == self.password else -1, 2, "")
                elif kind == 2:
                    whole = self.reply.encode("utf-8")
                    for start in range(0, len(whole), 4096):
                        self.send(conn, rid, 0, whole[start:start + 4096].decode("utf-8"))
                else:
                    self.send(conn, rid, 0, "Unknown request %x" % kind)


class AcceptanceToolTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()

    def test_offline_uuid_matches_java(self):
        for name in ("alice", "bob", "Player123"):
            self.assertEqual(common.offline_uuid(name), java_offline_uuid(name))
        self.assertEqual(server.ops_entries(["alice"])[0]["uuid"], java_offline_uuid("alice"))

    def test_rcon_packet_round_trip_and_limit(self):
        packet = rcon.encode(7, rcon.EXEC, "list")
        self.assertEqual(rcon.decode(packet + b"rest"), (7, rcon.EXEC, "list", b"rest"))
        self.assertIsNone(rcon.decode(packet[:-1]))
        with self.assertRaises(ValueError):
            rcon.encode(1, rcon.EXEC, "x" * (rcon.MAX_BODY + 1))

    def test_rcon_joins_fragmented_reply(self):
        reply = "".join("line %05d\n" % i for i in range(1000))  # 11,000 bytes = three fragments
        fake = FakeRcon("secret", reply)
        fake.start()
        conn = rcon.Rcon(fake.port, "secret", timeout=10)
        try:
            self.assertEqual(conn.command("help"), reply)
        finally:
            conn.close()
        self.assertEqual([k for k, _ in fake.received], [3, 2, rcon.MARKER_TYPE])

    def test_rcon_bad_password(self):
        fake = FakeRcon("secret", "")
        fake.start()
        with self.assertRaises(PermissionError):
            rcon.Rcon(fake.port, "wrong", timeout=10)

    def test_rcon_command_file(self):
        f = self.root / "cmds.txt"
        f.write_text("# comment\n/list\n\n  say hi  \n", encoding="utf-8")
        args = type("A", (), {"commands": ["/seed"], "file": str(f)})()
        self.assertEqual(rcon.load_commands(args), ["seed", "list", "say hi"])

    def test_properties_rewrite_keeps_other_lines(self):
        p = self.root / "server.properties"
        p.write_text("#comment\nmotd=old\nlevel-name=world\npvp=true\n", encoding="utf-8")
        server.write_properties(p, {"level-name": "accept-x", "enable-rcon": "true"})
        self.assertEqual(p.read_text(encoding="utf-8"),
                         "#comment\nmotd=old\nlevel-name=accept-x\npvp=true\nenable-rcon=true\n")

    def test_backup_restore_round_trip(self):
        run = self.root / "run"
        (run / "config" / "sub").mkdir(parents=True)
        (run / "server.properties").write_bytes(b"a=1\r\n")
        (run / "config" / "sub" / "x.toml").write_bytes(b"x")
        dest = self.root / "backup"
        manifest = server.backup(run, dest)
        self.assertIsNone(manifest["eula.txt"])
        self.assertIn("config/sub/x.toml", manifest)
        (run / "server.properties").write_bytes(b"rcon.password=p\n")
        (run / "config" / "sub" / "x.toml").unlink()
        (run / "config" / "new.bak").write_bytes(b"n")
        (run / "usernamecache.json").write_bytes(b"{}")
        report = server.restore(run, dest)
        self.assertTrue(report["ok"])
        self.assertEqual((run / "server.properties").read_bytes(), b"a=1\r\n")
        self.assertEqual((run / "config" / "sub" / "x.toml").read_bytes(), b"x")
        self.assertFalse((run / "config" / "new.bak").exists())
        self.assertFalse((run / "usernamecache.json").exists())
        self.assertEqual(report["removed_new_config_files"], ["config/new.bak"])

    def test_delete_world_only_for_registered_worlds(self):
        saved = common.WORLDS, common.SESSION
        common.WORLDS, common.SESSION = self.root / "worlds.json", self.root / "session.json"
        self.addCleanup(lambda: setattr(common, "WORLDS", saved[0]) or setattr(common, "SESSION", saved[1]))
        (self.root / "run" / "accept-mine").mkdir(parents=True)
        (self.root / "run" / "accept-other").mkdir(parents=True)
        server.register_world(self.root / "run" / "accept-mine", "mine")
        args = type("A", (), {"root": str(self.root)})
        args.tag = "other"
        with self.assertRaises(SystemExit):
            server.cmd_delete_world(args)
        self.assertTrue((self.root / "run" / "accept-other").is_dir())
        args.tag = "mine"
        self.assertEqual(server.cmd_delete_world(args), 0)
        self.assertFalse((self.root / "run" / "accept-mine").exists())
        with self.assertRaises(SystemExit):
            server.cmd_delete_world(args)

    def _isolate_state(self):
        saved = {k: getattr(common, k) for k in ("STATE", "SESSION", "PASSWORD", "WORLDS")}
        common.STATE = self.root / "state"
        common.SESSION, common.PASSWORD, common.WORLDS = (common.STATE / n for n in ("s.json", "pw", "w.json"))
        common.STATE.mkdir()
        self.addCleanup(lambda: [setattr(common, k, v) for k, v in saved.items()])

    def test_restore_mismatch_keeps_session(self):
        self._isolate_state()
        run = self.root / "run"
        run.mkdir()
        (run / "ops.json").write_text("[]", encoding="utf-8")
        dest = self.root / "backup"
        server.backup(run, dest)
        (run / "ops.json").write_text("[{}]", encoding="utf-8")
        (dest / "files" / "ops.json").write_text("changed backup copy", encoding="utf-8")  # restore cannot match
        session = dict(run=str(run), backup=str(dest), tag="t", started="x")
        common.write_json(common.SESSION, session)
        common.PASSWORD.write_text("pw", encoding="utf-8")
        report = server.finish(session, {})
        self.assertEqual(report["mismatched"], ["ops.json"])
        self.assertTrue(common.SESSION.exists())
        self.assertTrue(common.PASSWORD.exists())

    def test_restore_leaves_symlinked_config_files(self):
        run = self.root / "run"
        (run / "config").mkdir(parents=True)
        target = self.root / "elsewhere.toml"
        target.write_text("keep", encoding="utf-8")
        dest = self.root / "backup"
        server.backup(run, dest)
        (run / "config" / "link.toml").symlink_to(target)
        report = server.restore(run, dest)
        self.assertTrue((run / "config" / "link.toml").is_symlink())
        self.assertEqual(target.read_text(encoding="utf-8"), "keep")
        self.assertEqual(report["removed_new_config_files"], [])

    def test_capture_refuses_a_session_of_another_checkout(self):
        self._isolate_state()
        common.write_json(common.SESSION, dict(run=str(self.root / "old-27d" / "run"), tag="old"))
        args = type("A", (), {"without_session": False, "timeout": 1, "wait_title": False})()
        with self.assertRaises(SystemExit) as caught:
            client.cmd_capture(args)
        self.assertIn("not with --root", str(caught.exception))

    def test_client_program_args_and_options(self):
        src = self.root / "clientRunProgramArgs.txt"
        src.write_text("# Main Class\nMain\n\n--launchTarget\nforgeclientdev\n--gameDir\n.\n", encoding="utf-8")
        text = client.program_args(src, self.root / "c" / "alice", "alice", ["--quickPlayMultiplayer", "127.0.0.1:25565"])
        lines = text.splitlines()
        self.assertEqual(lines[lines.index("--gameDir") + 1], str(self.root / "c" / "alice"))
        self.assertEqual(lines[-4:], ["--username", "alice", "--quickPlayMultiplayer", "127.0.0.1:25565"])
        opts = self.root / "options.txt"
        opts.write_text("lang:en_us\nfov:0.0\n", encoding="utf-8")
        client.write_options(opts, dict(client.BASE_OPTIONS, lang="zh_cn"))
        values = dict(l.split(":", 1) for l in opts.read_text(encoding="utf-8").splitlines())
        self.assertEqual(values["lang"], "zh_cn")
        self.assertEqual(values["fov"], "0.0")
        self.assertEqual(values["onboardAccessibility"], "false")
        self.assertEqual(values["pauseOnLostFocus"], "false")
        with self.assertRaises(SystemExit):
            client.name_ok("a b")

    def test_client_local_options_file(self):
        self._isolate_config_roots()
        self.assertEqual(client.local_options(), {})
        common.STATE.mkdir(parents=True)
        path = common.STATE / client.LOCAL_OPTIONS
        path.write_text("# every client muted\nsoundCategory_master: 0.0\n\nrenderDistance:6\n", encoding="utf-8")
        self.assertEqual(client.local_options(), {"soundCategory_master": "0.0", "renderDistance": "6"})
        path.write_text("soundCategory_master\n", encoding="utf-8")
        with self.assertRaises(SystemExit):
            client.local_options()

    def test_client_local_options_file_drops_a_trailing_comment_and_refuses_a_hash_in_the_value(self):
        self._isolate_config_roots()
        common.STATE.mkdir(parents=True)
        path = common.STATE / client.LOCAL_OPTIONS
        path.write_text("soundCategory_master:0.0  # muted\nrenderDistance:6\t#fewer chunks\nresourcePacks:[]\n", encoding="utf-8")
        self.assertEqual(client.local_options(), {"soundCategory_master": "0.0", "renderDistance": "6", "resourcePacks": "[]"})
        path.write_text("soundCategory_master:0.0#muted\n", encoding="utf-8")
        with self.assertRaises(SystemExit) as caught:
            client.local_options()
        self.assertIn("soundCategory_master", str(caught.exception))
        self.assertIn(client.LOCAL_OPTIONS, str(caught.exception))

    def test_client_local_options_file_refuses_an_empty_value_and_names_the_file(self):
        self._isolate_config_roots()
        common.STATE.mkdir(parents=True)
        path = common.STATE / client.LOCAL_OPTIONS
        for line in ("soundCategory_master:\n", "soundCategory_master:   \n", "soundCategory_master:  # muted\n"):
            path.write_text("renderDistance:6\n" + line, encoding="utf-8")
            with self.assertRaises(SystemExit) as caught:
                client.local_options()
            self.assertIn(client.LOCAL_OPTIONS, str(caught.exception))
            self.assertIn("soundCategory_master", str(caught.exception))
            self.assertIn("no value", str(caught.exception))

    def test_client_local_options_file_that_is_not_utf8_names_the_file(self):
        self._isolate_config_roots()
        common.STATE.mkdir(parents=True)
        (common.STATE / client.LOCAL_OPTIONS).write_bytes("soundCategory_master:0.0 # \u9759\u97f3\n".encode("gbk"))
        with self.assertRaises(SystemExit) as caught:
            client.local_options()
        self.assertIn(client.LOCAL_OPTIONS, str(caught.exception))
        self.assertIn("UTF-8", str(caught.exception))

    def start_args(self, local, **kw):
        """the arguments of client.cmd_start with a local options file holding `local` and a captured argv"""
        self._isolate_config_roots()
        saved = common.CLIENTS
        common.CLIENTS = self.root / "clients"
        self.addCleanup(setattr, common, "CLIENTS", saved)
        common.STATE.mkdir(parents=True)
        (common.STATE / client.LOCAL_OPTIONS).write_text(local, encoding="utf-8")
        captured = common.STATE / "argv.json"
        common.write_json(captured, dict(argv=["/x/java", client.VM_ARGS, "net.neoforged.devlaunch.Main", client.PROGRAM_ARGS]))
        args = dict(name="alice", argv=str(captured), server=None, world=None, lang="en_us", mute=False, render_distance=None, option=[],
                    size=None, xmx="2G", jvm_prop=[], wait_join=False, timeout=1)
        args.update(kw)
        return Namespace(**args)

    def start(self, **kw):
        """client.cmd_start with a fake process; returns the options.txt of the client"""
        args = self.start_args("soundCategory_master:0.0  # muted\nrenderDistance:6\n", **kw)
        with mock.patch.object(client, "jvm_of", lambda name: []), \
                mock.patch.object(client, "program_args", lambda *a: "--gameDir\n.\n"), \
                mock.patch.object(client.subprocess, "Popen", lambda *a, **k: Namespace(pid=1)):
            self.assertEqual(client.cmd_start(args), 0)
        return dict(l.split(":", 1) for l in (common.CLIENTS / "alice" / "options.txt").read_text(encoding="utf-8").splitlines())

    def test_start_applies_the_local_options_file_to_every_client(self):
        values = self.start()
        self.assertEqual(values["soundCategory_master"], "0.0")
        self.assertEqual(values["renderDistance"], "6")
        self.assertEqual(values["lang"], "en_us")

    def test_option_overrides_the_local_options_file_for_one_start(self):
        values = self.start(option=["soundCategory_master:1.0"], render_distance=12)
        self.assertEqual(values["soundCategory_master"], "1.0")
        self.assertEqual(values["renderDistance"], "12")

    def test_a_bad_local_options_file_stops_the_start_before_the_client_directory_exists(self):
        args = self.start_args("soundCategory_master:0.0#muted\n")
        with mock.patch.object(client, "jvm_of", lambda name: []), self.assertRaises(SystemExit):
            client.cmd_start(args)
        self.assertFalse((common.CLIENTS / "alice").exists())

    def _isolate_config_roots(self):
        saved = {k: getattr(common, k) for k in ("STATE", "RUN", "CONFIG_BACKUPS")}
        common.STATE, common.RUN = self.root / "state", self.root / "run"
        common.CONFIG_BACKUPS = common.STATE / "config-backups"
        self.addCleanup(lambda: [setattr(common, k, v) for k, v in saved.items()])

    COMMON = ("[general]\r\n\tenableMeteorStrikes = true\r\n[explosion]\r\n\t#Toggles the spawning of meteors.\r\n"
              "\tenableMeteorStrikes = true\r\n\t#Toggles meteor showers.\r\n\tenableMeteorShowers = true\r\n"
              "\tenableMeteorTails = true\r\n[explosion.sub]\r\n\tenableMeteorShowers = true\r\n")

    def test_meteor_switches_change_only_their_values_in_explosion(self):
        self._isolate_config_roots()
        config = common.RUN / "config" / common.COMMON_CONFIG
        config.parent.mkdir(parents=True)
        config.write_bytes(self.COMMON.encode("utf-8"))
        record = common.write_meteors_off(config)
        self.assertEqual(record["before"], {"enableMeteorStrikes": "true", "enableMeteorShowers": "true"})
        self.assertTrue(common.meteors_off(record["written"]))
        # CRLF, comments, the same key names in other tables and the other switches stay as they were
        self.assertEqual(config.read_bytes().decode("utf-8"), self.COMMON.replace(
            "[explosion]\r\n\t#Toggles the spawning of meteors.\r\n\tenableMeteorStrikes = true\r\n\t#Toggles meteor showers.\r\n\tenableMeteorShowers = true",
            "[explosion]\r\n\t#Toggles the spawning of meteors.\r\n\tenableMeteorStrikes = false\r\n\t#Toggles meteor showers.\r\n\tenableMeteorShowers = false"))
        before = config.read_bytes()
        common.write_meteors_off(config)
        self.assertEqual(config.read_bytes(), before)

    def test_meteor_config_without_a_switch_line_or_outside_the_checkout_is_refused(self):
        self._isolate_config_roots()
        config = common.RUN / "config" / common.COMMON_CONFIG
        config.parent.mkdir(parents=True)
        config.write_text("[explosion]\n\tenableMeteorStrikes = true\n", encoding="utf-8")
        with self.assertRaises(SystemExit) as caught:
            common.write_meteors_off(config)
        self.assertIn("enableMeteorShowers", str(caught.exception))
        self.assertEqual(config.read_text(encoding="utf-8"), "[explosion]\n\tenableMeteorStrikes = true\n")
        outside = self.root / "minecraft" / "config" / common.COMMON_CONFIG
        with self.assertRaises(SystemExit):
            common.write_meteors_off(outside)
        self.assertFalse(outside.exists())
        # a symlink that leads out of the allowed roots is refused as well
        (self.root / "minecraft" / "config").mkdir(parents=True)
        outside.write_text("[explosion]\n\tenableMeteorStrikes = true\n\tenableMeteorShowers = true\n", encoding="utf-8")
        link = common.STATE / "clients" / "x" / "config"
        link.parent.mkdir(parents=True)
        link.symlink_to(self.root / "minecraft" / "config")
        with self.assertRaises(SystemExit):
            common.write_meteors_off(link / common.COMMON_CONFIG)
        self.assertIn("enableMeteorStrikes = true", outside.read_text(encoding="utf-8"))

    def test_client_config_backup_restore_after_neoforge_completed_a_new_file(self):
        self._isolate_config_roots()
        config_dir = common.STATE / "clients" / "acc_a" / "config"
        config_dir.mkdir(parents=True)
        old_bak = config_dir / "hbmsntm-common-1.toml.bak"
        old_bak.write_bytes(b"older copy")
        common.backup_config("acc_a", config_dir)
        record = common.write_meteors_off(config_dir / common.COMMON_CONFIG)
        self.assertFalse(record["existed"])
        self.assertEqual((config_dir / common.COMMON_CONFIG).read_text(encoding="utf-8"),
                         "[explosion]\n\tenableMeteorStrikes = false\n\tenableMeteorShowers = false\n")
        # NeoForge's correction: the incomplete file rotated into the numbered copies, the full file written
        old_bak.rename(config_dir / "hbmsntm-common-2.toml.bak")
        (config_dir / common.COMMON_CONFIG).rename(old_bak)
        (config_dir / common.COMMON_CONFIG).write_text("[explosion]\n\tenableMeteorStrikes = false\n\tenableMeteorShowers = false\n"
                                                       "\tenableMeteorTails = true\n", encoding="utf-8")
        report = common.restore_config("acc_a")
        self.assertTrue(report["ok"])
        self.assertEqual(sorted(p.name for p in config_dir.iterdir()), ["hbmsntm-common-1.toml.bak"])
        self.assertEqual(old_bak.read_bytes(), b"older copy")
        self.assertIsNone(common.restore_config("acc_a"))

    def test_client_config_restore_mismatch_keeps_the_pending_backup(self):
        self._isolate_config_roots()
        config_dir = common.STATE / "clients" / "acc_b" / "config"
        config_dir.mkdir(parents=True)
        (config_dir / common.COMMON_CONFIG).write_bytes(self.COMMON.encode("utf-8"))
        pending = common.backup_config("acc_b", config_dir)
        common.write_meteors_off(config_dir / common.COMMON_CONFIG)
        (Path(pending["backup"]) / "files" / common.COMMON_CONFIG).write_bytes(b"damaged backup")
        report = common.restore_config("acc_b")
        self.assertEqual(report["mismatched"], [common.COMMON_CONFIG])
        self.assertTrue((common.CONFIG_BACKUPS / "acc_b.json").is_file())
        (Path(pending["backup"]) / "files" / common.COMMON_CONFIG).write_bytes(self.COMMON.encode("utf-8"))
        self.assertTrue(common.restore_config("acc_b")["ok"])
        self.assertEqual((config_dir / common.COMMON_CONFIG).read_bytes(), self.COMMON.encode("utf-8"))

    def test_a_restore_after_the_client_directory_was_removed_drops_the_marker(self):
        self._isolate_config_roots()
        client_dir = common.STATE / "clients" / "acc_c"
        config_dir = client_dir / "config"
        config_dir.mkdir(parents=True)
        (config_dir / common.COMMON_CONFIG).write_bytes(self.COMMON.encode("utf-8"))
        common.backup_config("acc_c", config_dir)
        common.write_meteors_off(config_dir / common.COMMON_CONFIG)
        # the run was killed, then client.py clean removed the client directory: the marker stays
        shutil.rmtree(client_dir)
        report = common.restore_config("acc_c")
        self.assertTrue(report["ok"])
        self.assertEqual((report["restored"], report["removed"], report["mismatched"]), ([], [], []))
        self.assertIn("acc_c", report["config_dir_gone"])
        self.assertFalse((common.CONFIG_BACKUPS / "acc_c.json").exists())
        self.assertFalse(client_dir.exists())
        self.assertIsNone(common.restore_config("acc_c"))

    def test_config_paths_under_build_of_the_checkout_are_allowed_and_nothing_outside(self):
        self._isolate_config_roots()
        saved = common.REPO
        common.REPO = self.root / "checkout"
        self.addCleanup(setattr, common, "REPO", saved)
        work = common.REPO / "build" / "migration" / "oldworld-work" / "run" / "config"
        work.mkdir(parents=True)
        self.assertEqual(common.config_path_allowed(work), work.resolve())
        self.assertEqual(common.config_path_allowed(work / common.COMMON_CONFIG), (work / common.COMMON_CONFIG).resolve())
        for outside in (self.root / "checkout" / "src" / "config", self.root / "home" / "build" / "config"):
            with self.assertRaises(SystemExit):
                common.config_path_allowed(outside)
        # a link inside build/ that leads out of the checkout is refused
        (self.root / "elsewhere").mkdir()
        (common.REPO / "build" / "link").symlink_to(self.root / "elsewhere")
        with self.assertRaises(SystemExit):
            common.config_path_allowed(common.REPO / "build" / "link" / "config")

    def test_a_base_directory_that_is_a_link_is_refused(self):
        self._isolate_config_roots()
        (self.root / "game" / "config").mkdir(parents=True)
        common.RUN.symlink_to(self.root / "game")
        with self.assertRaises(SystemExit):
            common.config_path_allowed(common.RUN / "config")
        with self.assertRaises(SystemExit):
            common.write_meteors_off(common.RUN / "config" / common.COMMON_CONFIG)
        self.assertFalse((self.root / "game" / "config" / common.COMMON_CONFIG).exists())
        # a link below the state directory that leads out is refused as before
        common.STATE.mkdir()
        (common.STATE / "clients").symlink_to(self.root / "game")
        with self.assertRaises(SystemExit):
            common.config_path_allowed(common.STATE / "clients" / "config")

    def test_restore_does_not_write_over_or_remove_a_link(self):
        self._isolate_config_roots()
        config_dir = common.STATE / "clients" / "acc_d" / "config"
        config_dir.mkdir(parents=True)
        (config_dir / common.COMMON_CONFIG).write_bytes(self.COMMON.encode("utf-8"))
        common.backup_config("acc_d", config_dir)
        outside = self.root / "outside.toml"
        outside.write_bytes(b"user file")
        (config_dir / common.COMMON_CONFIG).unlink()
        (config_dir / common.COMMON_CONFIG).symlink_to(outside)
        with self.assertRaises(SystemExit):
            common.restore_config("acc_d")
        self.assertEqual(outside.read_bytes(), b"user file")
        self.assertTrue((config_dir / common.COMMON_CONFIG).is_symlink())
        self.assertTrue((common.CONFIG_BACKUPS / "acc_d.json").is_file())
        # a file the backup found absent is not removed through a link either
        (config_dir / common.COMMON_CONFIG).unlink()
        (common.CONFIG_BACKUPS / "acc_d.json").unlink()
        common.backup_config("acc_d", config_dir)
        (config_dir / common.COMMON_CONFIG).symlink_to(outside)
        with self.assertRaises(SystemExit):
            common.restore_config("acc_d")
        self.assertEqual(outside.read_bytes(), b"user file")
        self.assertTrue((config_dir / common.COMMON_CONFIG).is_symlink())

    def test_client_names_are_checked_before_any_backup_path_is_written(self):
        self._isolate_config_roots()
        config_dir = common.STATE / "clients" / "acc_a" / "config"
        config_dir.mkdir(parents=True)
        for name in ("../../../../run", "../x", "ab", "a" * 17, "a/b"):
            with self.assertRaises(SystemExit):
                common.backup_config(name, config_dir)
            with self.assertRaises(SystemExit):
                common.restore_config(name)
        self.assertFalse(common.CONFIG_BACKUPS.exists())
        self.assertEqual([p.name for p in self.root.rglob("*.json")], [])

    def test_server_stops_and_restores_when_the_config_cannot_be_read_after_done(self):
        self._isolate_config_roots()
        self._isolate_state()
        run = self.root / "run"
        (run / "config").mkdir(parents=True)
        config = run / "config" / common.COMMON_CONFIG
        stopped = []
        saved = server.stop_and_restore
        server.stop_and_restore = lambda session, force, timeout: stopped.append(force)
        self.addCleanup(setattr, server, "stop_and_restore", saved)
        for content in (b"[explosion]\n\tenableMeteorStrikes = false\n\tenableMeteorStrikes = false\n\tenableMeteorShowers = false\n",
                        b"[explosion]\n\tenableMeteorStrikes = false\n\tenableMeteorShowers = \xff\xfe\n"):
            config.write_bytes(content)
            for allowed in (False, True):
                stopped.clear()
                session = dict(run=str(run), meteors=dict(allowed=allowed))
                self.assertEqual(server.check_meteors(session), 1)
                self.assertEqual(stopped, [True])
                self.assertIsNone(common.read_json(common.SESSION)["meteors"]["after_start"])
                self.assertIn("after_start_error", session["meteors"])

    def test_server_checks_the_meteor_switches_after_done(self):
        self._isolate_config_roots()
        self._isolate_state()
        run = self.root / "run"
        (run / "config").mkdir(parents=True)
        config = run / "config" / common.COMMON_CONFIG
        stopped = []
        saved = server.stop_and_restore
        server.stop_and_restore = lambda session, force, timeout: stopped.append(force)
        self.addCleanup(setattr, server, "stop_and_restore", saved)
        config.write_text("[explosion]\n\tenableMeteorStrikes = false\n\tenableMeteorShowers = false\n", encoding="utf-8")
        session = dict(run=str(run), meteors=dict(allowed=False))
        self.assertEqual(server.check_meteors(session), 0)
        self.assertTrue(common.meteors_off(common.read_json(common.SESSION)["meteors"]["after_start"]))
        config.write_text("[explosion]\n\tenableMeteorStrikes = true\n\tenableMeteorShowers = false\n", encoding="utf-8")
        self.assertEqual(server.check_meteors(dict(run=str(run), meteors=dict(allowed=False))), 1)
        self.assertEqual(stopped, [True])
        self.assertEqual(server.check_meteors(dict(run=str(run), meteors=dict(allowed=True))), 0)
        self.assertEqual(stopped, [True])

    def test_chat_lines(self):
        lines = ["[08Nov2026 14:18:58.575] [Render thread/INFO] [x/]: [System] [CHAT] Loaded world",
                 "[14:20:00] [Render thread/INFO] [minecraft/ChatComponent]: [CHAT] bob joined the game",
                 "[14:21:00] [Server thread/INFO] other line"]
        self.assertEqual(chat.chat_lines(lines), ["[14:18:58] Loaded world", "[14:20:00] bob joined the game"])
        self.assertEqual(chat.chat_lines(lines, since="14:19:00"), ["[14:20:00] bob joined the game"])
        self.assertEqual(chat.chat_lines(lines, grep="Loaded"), ["[14:18:58] Loaded world"])


if __name__ == "__main__":
    unittest.main()
