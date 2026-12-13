"""Tests of the old-world fixture tools: fixture names, unpacking a fixture into a disposable directory, the comparison over
non-empty saved data (oldworld_compare.compare and data_readings on synthetic worlds) and the plan's player-made data.

No game runs here: the worlds are written by the test (NBT, region files) under a temporary directory.
"""
import gzip
import contextlib
import importlib
import json
import os
import shutil
import struct
import sys
import tempfile
import unittest
import zipfile
import zlib
from unittest import mock
from pathlib import Path

ACCEPTANCE = Path(__file__).resolve().parents[1] / "acceptance"
sys.path.insert(0, str(ACCEPTANCE))
common = importlib.import_module("common")
oc = importlib.import_module("oldworld_compare")
oldworld = importlib.import_module("oldworld")
B, S, I, L, F, D, STR, LIST, C, IA = oc.B, oc.S, oc.I, oc.L, oc.F, oc.D, oc.STR, oc.LIST, oc.C, oc.IA

EXISTING = ("v0.29.1-goal32g-oldworld.zip", "v0.30-goal32g-oldworld.zip", "v0.31-goal31f-solo.zip",
            "v0.31-goal32g-oldworld.zip", "v0.32-goal32close-oldworld.zip")


# ---------------------------------------------------------------- writing NBT and worlds

def payload(tag):
    t, v = tag
    if t == oc.BYTE:
        return struct.pack(">b", v)
    if t == oc.SHORT:
        return struct.pack(">h", v)
    if t == oc.INT:
        return struct.pack(">i", v)
    if t == oc.LONG:
        return struct.pack(">q", v)
    if t == oc.FLOAT:
        return struct.pack(">f", v)
    if t == oc.DOUBLE:
        return struct.pack(">d", v)
    if t == oc.STRING:
        b = v.encode("utf-8")
        return struct.pack(">H", len(b)) + b
    if t == oc.LIST_T:
        et, items = v
        return bytes([et]) + struct.pack(">i", len(items)) + b"".join(payload((et, x)) for x in items)
    if t == oc.COMPOUND:
        out = b""
        for k, x in v.items():
            name = k.encode("utf-8")
            out += bytes([x[0]]) + struct.pack(">H", len(name)) + name + payload(x)
        return out + b"\x00"
    if t == oc.INT_ARRAY:
        return struct.pack(">i", len(v)) + b"".join(struct.pack(">i", x) for x in v)
    raise ValueError(t)


def root_bytes(tag):
    return bytes([oc.COMPOUND]) + struct.pack(">H", 0) + payload(tag)


def write_dat(path, tag):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(root_bytes(tag)))


def write_region(path, chunks):
    """chunks: {(cx, cz): typed root}, all in the region of path."""
    path.parent.mkdir(parents=True, exist_ok=True)
    header = bytearray(8192)
    body = b""
    sector = 2
    for (cx, cz), tag in chunks.items():
        data = zlib.compress(root_bytes(tag))
        blob = struct.pack(">I", len(data) + 1) + b"\x02" + data
        blob += b"\x00" * (-len(blob) % 4096)
        n = len(blob) // 4096
        struct.pack_into(">I", header, ((cx & 31) + (cz & 31) * 32) * 4, (sector << 8) | n)
        body += blob
        sector += n
    path.write_bytes(bytes(header) + body)


CHUNK = (32, 32)
RAD = (33, 32)
GUN_POS = (520, -60, 516)
PLAYER = "0e9b3c0a-0000-3000-8000-000000000001"


def gun_chest(magtype):
    custom = dict(magcount0=I(4))
    if magtype is not None:
        custom["magtype0"] = magtype
    return C(dict(id=STR("minecraft:chest"), x=I(GUN_POS[0]), y=I(GUN_POS[1]), z=I(GUN_POS[2]), Items=LIST([
        C(dict(Slot=B(0), id=STR("hbmsntm:gun_maresleg"), count=I(1),
               components=C({"minecraft:custom_data": C(custom)})))])))


def make_world(root, pollution=((552 >> 4, 552 >> 4, 37.5),), sats=((9, 4401), (10, 4402)), magtype=STR("g12_slug"),
               stand_rad=123.5, player_rad=77.5, chunk_rad=100.0):
    """A world with what the v1.0.0 plan leaves: pollution entries, satellites, an armor stand and a player with radiation
    attachments, chunk radiation and a gun storing its bullet configuration by name."""
    root = Path(root)
    write_dat(root / "level.dat", C(dict(Data=C(dict(LevelName=STR("t"))))))
    section = C(dict(Y=B(-4), block_states=C(dict(palette=LIST([C(dict(Name=STR("minecraft:air")))])))))
    write_region(root / "region" / "r.1.1.mca", {
        CHUNK: C(dict(xPos=I(CHUNK[0]), zPos=I(CHUNK[1]), sections=LIST([section]), block_entities=LIST([gun_chest(magtype)]))),
        RAD: C(dict(xPos=I(RAD[0]), zPos=I(RAD[1]), sections=LIST([section]), block_entities=LIST([]),
                    hfr_simple_radiation=F(chunk_rad)))})
    stand = C({"id": STR("minecraft:armor_stand"), "UUID": IA([1, 2, 3, 4]),
               "neoforge:attachments": C({"hbmsntm:ntm_living_attachments": C(dict(hfr_radiation=F(stand_rad)))})})
    write_region(root / "entities" / "r.1.1.mca", {CHUNK: C(dict(Entities=LIST([stand])))})
    write_dat(root / "playerdata" / (PLAYER + ".dat"), C({
        "neoforge:attachments": C({"hbmsntm:ntm_living_attachments": C(dict(hfr_radiation=F(player_rad)))}),
        "Inventory": LIST([C(dict(Slot=B(0), id=STR("hbmsntm:ingot_steel"), count=I(7)))])}))
    write_dat(root / "data" / "hbmpollution.dat", C(dict(Entries=LIST([
        C(dict(ChunkX=I(x), ChunkZ=I(z), soot=F(0), poison=F(0), heavymetal=F(0), fallout=F(v))) for x, z, v in pollution]))))
    data = dict(satCount=I(len(sats)))
    for i, (sid, freq) in enumerate(sats):
        data["sat_id_%d" % i] = I(sid)
        data["sat_data_%d" % i] = C(dict(targetX=I(552), targetZ=I(552), tx=STR("")))
        data["sat_freq_%d" % i] = I(freq)
    write_dat(root / "data" / "satellites.dat", C(dict(data=C(data), DataVersion=I(3955))))
    write_dat(root / "data" / "neoforge_data_attachments.dat", C(dict(data=C({}), DataVersion=I(3955))))
    return root


PLACED = dict(area_chunks=[list(CHUNK)], injected=[],
              radiation=dict(key="hfr_simple_radiation", source_chunk=list(RAD), chunks=[list(RAD)], meaningful_min=10,
                             keep_ratio=0.5, max_window_s=30))
JOINED = dict(player_joined=True, joined_uuid=PLAYER, radiation_window_s=1.2, checks={})
KINDS = ["attachments", "chunk_radiation", "pollution", "satellites", "bullet_names"]


def placed_with_readings(root, player="p", **world):
    """A placed.json as generate leaves it: the plan's data kinds and the readings of the saved world (make_world(**world))."""
    placed = dict(PLACED, mode="current", source={}, generated="g", rcon="r", player=player, data_kinds=KINDS)
    placed["readings"] = oc.data_readings(make_world(root, **world), placed)
    return placed


class FixtureNames(unittest.TestCase):

    def test_the_five_existing_fixtures_are_recognised_as_legacy(self):
        versions = {}
        for name in EXISTING:
            info = oldworld.fixture_name(name)
            self.assertIsNotNone(info, name)
            self.assertTrue(info["legacy"], name)
            versions[name] = info["version"]
        self.assertEqual(versions["v0.29.1-goal32g-oldworld.zip"], (0, 29, 1))
        self.assertEqual(versions["v0.32-goal32close-oldworld.zip"], (0, 32, 0))
        self.assertEqual(versions["v0.31-goal31f-solo.zip"], (0, 31, 0))

    def test_every_zip_in_migration_fixtures_has_a_recognised_name(self):
        zips = sorted(p.name for p in oldworld.FIXTURES.glob("*.zip"))
        self.assertTrue(set(EXISTING) <= set(zips), zips)
        self.assertEqual([z for z in zips if not oldworld.fixture_name(z)], [])

    def test_the_rule_without_a_goal_number(self):
        self.assertEqual(oldworld.fixture_name("v1.0.0-oldworld.zip"), dict(version=(1, 0, 0), label="1.0.0", legacy=False))
        self.assertEqual(oldworld.fixture_name("v1.2.0-oldworld.zip")["version"], (1, 2, 0))
        self.assertEqual(oldworld.fixture_name("v10.21.3-oldworld.zip")["version"], (10, 21, 3))
        self.assertEqual(oldworld.fixture_name("v0.0.0-oldworld.zip")["version"], (0, 0, 0))

    def test_rejected_names(self):
        for name in ("v1.0.0-goal33f-oldworld.zip", "v0.33-goal34a-oldworld.zip", "v0.31-goal32g-solo.zip", "v1-oldworld.zip",
                     "v1.0.0.1-oldworld.zip", "V1.0.0-oldworld.zip", "1.0.0-oldworld.zip", "v1.0.0-oldworld.tar",
                     "v1.0.0-oldworld.zip.zip", "v1.0.0-solo.zip", "v1.0.0-oldworld-final.zip", "v1.0.0_oldworld.zip",
                     "../v1.0.0-oldworld.zip", "v1.0.x-oldworld.zip", "v1.0.0-rc1-oldworld.zip", "",
                     # one release, one spelling: no leading zeros, the patch always written
                     "v1.0-oldworld.zip", "v01.0.0-oldworld.zip", "v1.00.0-oldworld.zip", "v1.0.00-oldworld.zip",
                     "v1.0.01-oldworld.zip", "v1.2-oldworld.zip"):
            self.assertIsNone(oldworld.fixture_name(name), name)

    def test_fixture_writes_only_the_new_rule_with_the_tag_version(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            work = Path(tmp)
            (work / "world-v1.0.0").mkdir()
            (work / "world-v1.0.0" / "level.dat").write_bytes(b"")
            for name in ("v1.0.0-goal33f-oldworld.zip", "v0.32-goal32close-oldworld.zip", "v1.0.1-oldworld.zip", "v1.1-oldworld.zip",
                         "v1.0-oldworld.zip", "v01.0.0-oldworld.zip", "v1.0.00-oldworld.zip"):
                with self.assertRaises(SystemExit, msg=name):
                    oldworld.main(["--work", tmp, "fixture", "--tag", "v1.0.0", "--name", name])
            # A tag spelled with a leading zero gives no valid name, so nothing is written for it either.
            (work / "world-v1.0.01").mkdir()
            (work / "world-v1.0.01" / "level.dat").write_bytes(b"")
            with self.assertRaises(SystemExit) as cm:
                oldworld.main(["--work", tmp, "fixture", "--tag", "v1.0.01", "--name", "v1.0.01-oldworld.zip"])
            self.assertIn("gives no fixture name", str(cm.exception))

    def test_fixture_accepts_exactly_the_name_of_the_tag(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            work = Path(tmp) / "work"
            work.mkdir()
            target = Path(tmp) / "fixtures" / "v99.98.97-oldworld.zip"
            target.parent.mkdir()
            world = work / "world-v99.98.97"
            world.mkdir()
            (world / "level.dat").write_bytes(b"L")
            (world / "placed.json").write_text(json.dumps(placed_with_readings(Path(tmp) / "data")), encoding="utf-8")
            with mock.patch.object(oldworld, "FIXTURES", target.parent):
                self.assertEqual(oldworld.main(["--work", str(work), "fixture", "--tag", "v99.98.97", "--name", "v99.98.97-oldworld.zip"]), 0)
            self.assertTrue(target.is_file())
            with zipfile.ZipFile(target) as z:
                self.assertIn("oldworld-v99.98.97/level.dat", z.namelist())

    def fixture(self, tmp, placed):
        work = Path(tmp) / "work"
        world = work / "world-v99.98.97"
        world.mkdir(parents=True)
        (world / "level.dat").write_bytes(b"L")
        if placed is not None:
            (world / "placed.json").write_text(json.dumps(placed), encoding="utf-8")
        target = Path(tmp) / "fixtures" / "v99.98.97-oldworld.zip"
        target.parent.mkdir()
        with mock.patch.object(oldworld, "FIXTURES", target.parent):
            try:
                return oldworld.main(["--work", str(work), "fixture", "--tag", "v99.98.97", "--name", "v99.98.97-oldworld.zip"]), target
            except SystemExit as e:
                return str(e), target

    def test_fixture_is_refused_for_every_empty_data_kind(self):
        cases = {"pollution": dict(pollution=()), "satellites": dict(sats=()), "bullet_names": dict(magtype=I(3)),
                 "chunk_radiation": dict(chunk_rad=0), "attachments": dict(stand_rad=0)}
        for kind, world in cases.items():
            with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
                result, target = self.fixture(tmp, placed_with_readings(Path(tmp) / "data", **world))
                self.assertIn(kind, str(result), kind)
                self.assertNotEqual(result, 0, kind)
                self.assertFalse(target.exists(), kind)

    def test_fixture_with_a_player_needs_the_players_attachments_too(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            result, target = self.fixture(tmp, placed_with_readings(Path(tmp) / "data", player_rad=0))
            self.assertIn("attachments", str(result))
            self.assertFalse(target.exists())
        # the armor stand's attachment alone is enough for a world made without a player
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            result, target = self.fixture(tmp, placed_with_readings(Path(tmp) / "data", player=None, player_rad=0))
            self.assertEqual(result, 0)
            self.assertTrue(target.is_file())

    def test_fixture_is_refused_without_recorded_readings(self):
        for placed in (None, dict(PLACED, mode="current"), dict(PLACED, mode="current", data_kinds=KINDS),
                       dict(PLACED, mode="current", data_kinds=KINDS, readings=None), dict(PLACED, mode="current", data_kinds=KINDS, readings={})):
            with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
                result, target = self.fixture(tmp, placed)
                self.assertIn("readings", str(result))
                self.assertFalse(target.exists())

    def test_fixture_reports_the_name_it_wants(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            world = Path(tmp) / "world-v1.0.0"
            world.mkdir()
            (world / "level.dat").write_bytes(b"")
            with self.assertRaises(SystemExit) as cm:
                oldworld.main(["--work", tmp, "fixture", "--tag", "v1.0.0", "--name", "v1.0-oldworld.zip"])
            self.assertIn("v1.0.0-oldworld.zip", str(cm.exception))

    def test_current_version_reads_mod_version(self):
        self.assertEqual(oldworld.current_version("a=1\nmod_version=1.0.0\nb=2\n"), "v1.0.0")
        with self.assertRaises(SystemExit):
            oldworld.current_version("version=1.0.0\n")


class Unpack(unittest.TestCase):

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self._tmp.name)

    def tearDown(self):
        self._tmp.cleanup()

    def zip(self, members, name="v1.0.0-oldworld.zip"):
        path = self.dir / name
        with zipfile.ZipFile(path, "w") as z:
            for member, data in members:
                if isinstance(member, zipfile.ZipInfo):
                    z.writestr(member, data)
                else:
                    z.writestr(member, data)
        return path

    def test_unpacks_into_a_new_directory_and_leaves_the_zip(self):
        path = self.zip([("oldworld-v1.0.0/level.dat", b"L"), ("oldworld-v1.0.0/placed.json", b"{}"),
                         ("oldworld-v1.0.0/region/r.1.1.mca", b"R")])
        before = path.read_bytes()
        world = oldworld.unpack_fixture(path, self.dir / "open" / "fixture")
        self.assertEqual(world, (self.dir / "open" / "fixture" / "oldworld-v1.0.0").resolve())
        self.assertEqual((world / "level.dat").read_bytes(), b"L")
        self.assertEqual((world / "region" / "r.1.1.mca").read_bytes(), b"R")
        self.assertEqual(path.read_bytes(), before)
        with self.assertRaises(SystemExit):
            oldworld.unpack_fixture(path, self.dir / "open" / "fixture")

    def test_a_real_fixture_unpacks(self):
        world = oldworld.unpack_fixture(oldworld.FIXTURES / "v0.32-goal32close-oldworld.zip", self.dir / "u")
        self.assertTrue((world / "level.dat").is_file())
        self.assertEqual(json.loads((world / "placed.json").read_text(encoding="utf-8"))["tag"], "v0.31.0")

    def test_unsafe_zips_are_refused_before_anything_is_written(self):
        link = zipfile.ZipInfo("w/link")
        link.external_attr = (0o120777 << 16)
        cases = {
            "parent": [("w/level.dat", b""), ("w/../../escape", b"x")],
            "absolute": [("w/level.dat", b""), ("/etc/escape", b"x")],
            "two tops": [("w/level.dat", b""), ("v/level.dat", b"")],
            "no level.dat": [("w/placed.json", b"{}")],
            "link": [("w/level.dat", b""), (link, b"/etc")],
            "backslash": [("w/level.dat", b""), ("w\\..\\x", b"")],
        }
        for label, members in cases.items():
            path = self.zip(members, "case.zip")
            target = self.dir / ("out-" + label.replace(" ", "-"))
            with self.assertRaises(SystemExit, msg=label):
                oldworld.unpack_fixture(path, target)
            self.assertFalse(target.exists(), label)
            path.unlink()

    def test_never_into_migration_fixtures(self):
        path = self.zip([("w/level.dat", b"")])
        for dest in (oldworld.FIXTURES, oldworld.FIXTURES / "x"):
            with self.assertRaises(SystemExit):
                oldworld.unpack_fixture(path, dest)
        self.assertFalse((oldworld.FIXTURES / "x").exists())

    def test_open_works_only_under_build_migration_accept(self):
        self.assertEqual(oldworld.open_base(common.STATE / "oldworld", "v1.0.0-oldworld"),
                         common.STATE / "oldworld" / "open-v1.0.0-oldworld")
        with self.assertRaises(SystemExit):
            oldworld.open_base((common.REPO / "build" / "migration" / "goal32g").resolve(), "v1.0.0-oldworld")

    def test_open_refuses_a_name_outside_the_rule(self):
        path = self.zip([("w/level.dat", b"")], "world.zip")
        with self.assertRaises(SystemExit):
            oldworld.main(["open", "--fixture", str(path)])


class Comparison(unittest.TestCase):

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self._tmp.name)
        self.old = make_world(self.dir / "old")

    def tearDown(self):
        self._tmp.cleanup()

    def compare(self, functional=JOINED, **new):
        newdir = self.dir / "new"
        if newdir.exists():
            import shutil
            shutil.rmtree(newdir)
        make_world(newdir, **dict(dict(chunk_rad=90.0), **new))
        return oc.compare(self.old, newdir, PLACED, None, None, functional)

    def test_readings_of_the_four_kinds_and_the_new_save_shapes(self):
        r = oc.data_readings(self.old, PLACED)
        self.assertEqual(r["nonempty"], dict(pollution=True, attachments=True, satellites=True, chunk_radiation=True,
                                             bullet_names=True))
        self.assertEqual([(s["id"], s["freq"]) for s in r["satellites"]], [(9, 4401), (10, 4402)])
        self.assertEqual(r["bullet_configs"][0]["value"], "g12_slug")
        self.assertEqual(r["bullet_configs"][0]["type"], "string")
        self.assertEqual(r["pollution"][0]["fallout"], 37.5)
        self.assertEqual(r["living_attachments"][0]["radiation"], [123.5])
        self.assertEqual(r["player_attachments"][0]["radiation"], [77.5])
        self.assertEqual(r["chunk_radiation"], dict(sum=100.0, chunks=1))

    def test_an_empty_world_reads_empty(self):
        empty = make_world(self.dir / "empty", pollution=(), sats=(), magtype=I(3), stand_rad=0, player_rad=0, chunk_rad=0)
        self.assertEqual(set(oc.data_readings(empty, PLACED)["nonempty"].values()), {False})

    def test_unchanged_data_passes_and_is_compared(self):
        res = self.compare()
        for cid in ("S1", "E1", "N1", "P1", "R1"):
            self.assertEqual(res["checks"][cid]["verdict"], "pass", (cid, res["checks"][cid]))
        compared = {f["file"]: f["verdict"] for f in res["checks"]["S1"]["findings"]}
        self.assertEqual(compared["hbmpollution.dat"], "pass")
        self.assertEqual(compared["satellites.dat"], "pass")
        self.assertEqual(compared["neoforge_data_attachments.dat"], "not-run")
        self.assertTrue(res["readings"]["new"]["nonempty"]["satellites"])

    def test_a_lost_pollution_entry_fails(self):
        self.assertEqual(self.compare(pollution=())["checks"]["S1"]["verdict"], "fail")

    def test_a_changed_pollution_value_fails(self):
        self.assertEqual(self.compare(pollution=((34, 34, 37.0),))["checks"]["S1"]["verdict"], "fail")

    def test_a_lost_satellite_fails(self):
        self.assertEqual(self.compare(sats=((9, 4401),))["checks"]["S1"]["verdict"], "fail")
        self.assertEqual(self.compare(sats=())["checks"]["S1"]["verdict"], "fail")

    def test_a_satellite_read_under_another_id_fails(self):
        self.assertEqual(self.compare(sats=((8, 4401), (10, 4402)))["checks"]["S1"]["verdict"], "fail")

    def test_a_missing_saved_data_file_fails(self):
        newdir = self.dir / "new2"
        make_world(newdir, chunk_rad=90.0)
        (newdir / "data" / "satellites.dat").unlink()
        self.assertEqual(oc.compare(self.old, newdir, PLACED, None, None, JOINED)["checks"]["S1"]["verdict"], "fail")

    def test_a_lost_or_changed_bullet_name_fails(self):
        self.assertEqual(self.compare(magtype=None)["checks"]["E1"]["verdict"], "fail")
        self.assertEqual(self.compare(magtype=STR("g12_bp"))["checks"]["E1"]["verdict"], "fail")
        self.assertEqual(self.compare(magtype=I(4))["checks"]["E1"]["verdict"], "fail")

    def test_lost_attachment_radiation_fails(self):
        self.assertEqual(self.compare(stand_rad=0)["checks"]["N1"]["verdict"], "fail")
        self.assertEqual(self.compare(player_rad=1.0)["checks"]["P1"]["verdict"], "fail")

    def test_lost_chunk_radiation_fails(self):
        self.assertEqual(self.compare(chunk_rad=40.0)["checks"]["R1"]["verdict"], "fail")

    def test_player_data_is_not_run_unless_a_player_joined_the_current_build(self):
        res = self.compare(functional=dict(JOINED, player_joined=False))
        self.assertEqual(res["checks"]["P1"]["verdict"], "not-run")
        res = self.compare(functional=dict(radiation_window_s=1.2, checks={}))
        self.assertEqual(res["checks"]["P1"]["verdict"], "not-run")
        # Even a loss is not reported as a pass: without a join nothing was read.
        self.assertNotEqual(self.compare(functional=dict(JOINED, player_joined=False), player_rad=0)["checks"]["P1"]["verdict"], "pass")

    def test_another_joined_player_leaves_the_old_player_unjudged(self):
        # make_world writes the same player file into both worlds: a byte copy, as the load leaves it for a player who never joined.
        other = common.offline_uuid("someone_else")
        for new in (dict(), dict(player_rad=0)):
            res = self.compare(functional=dict(JOINED, joined_uuid=other), **new)
            p1 = res["checks"]["P1"]
            self.assertEqual(p1["verdict"], "not-run", p1)
            self.assertEqual(p1["findings"][0]["player"], PLAYER)
            self.assertIn(other, p1["findings"][0]["reason"])
        # a load record without the joined UUID (an older record) cannot show who joined
        self.assertEqual(self.compare(functional=dict(player_joined=True, radiation_window_s=1.2, checks={}))["checks"]["P1"]["verdict"],
                         "not-run")

    def test_the_matching_uuid_still_passes_and_a_change_or_loss_fails(self):
        self.assertEqual(self.compare(functional=dict(JOINED, joined_uuid=PLAYER.upper()))["checks"]["P1"]["verdict"], "pass")
        self.assertEqual(self.compare(player_rad=1.0)["checks"]["P1"]["verdict"], "fail")
        newdir = self.dir / "lost"
        make_world(newdir, chunk_rad=90.0)
        (newdir / "playerdata" / (PLAYER + ".dat")).unlink()
        p1 = oc.compare(self.old, newdir, PLACED, None, None, JOINED)["checks"]["P1"]
        self.assertEqual(p1["verdict"], "fail", p1)
        # with another player joined, the missing file is not this player's loss
        p1 = oc.compare(self.old, newdir, PLACED, None, None, dict(JOINED, joined_uuid=common.offline_uuid("x")))["checks"]["P1"]
        self.assertEqual(p1["verdict"], "not-run", p1)

    def test_a_named_player_who_did_not_join_fails_p1(self):
        for new in (dict(), dict(player_rad=0)):
            p1 = self.compare(functional=dict(JOINED, player="oldw_p", player_joined=False, joined_uuid=None), **new)["checks"]["P1"]
            self.assertEqual(p1["verdict"], "fail", p1)
            self.assertIn("oldw_p", p1["reason"])
        # without a named player the load did not ask for one: nothing was run
        p1 = self.compare(functional=dict(JOINED, player=None, player_joined=False, joined_uuid=None))["checks"]["P1"]
        self.assertEqual(p1["verdict"], "not-run", p1)

    def second_player(self, new):
        other = "0e9b3c0a-0000-3000-8000-000000000002"
        for world in (self.old, new):
            write_dat(world / "playerdata" / (other + ".dat"), C({
                "neoforge:attachments": C({"hbmsntm:ntm_living_attachments": C(dict(hfr_radiation=F(5.0)))})}))
        return other

    def test_a_joined_player_is_judged_beside_players_that_did_not_join(self):
        newdir = self.dir / "two"
        make_world(newdir, chunk_rad=90.0)
        other = self.second_player(newdir)
        p1 = oc.compare(self.old, newdir, PLACED, None, None, JOINED)["checks"]["P1"]
        self.assertEqual(p1["verdict"], "pass", p1)
        self.assertEqual([f["verdict"] for f in p1["findings"] if f["player"] == other], ["not-run"])
        self.assertNotIn("reason", p1)
        # the joined player's loss still fails, whichever order the files are read in
        make_world(newdir, chunk_rad=90.0, player_rad=1.0)
        self.second_player(newdir)
        self.assertEqual(oc.compare(self.old, newdir, PLACED, None, None, JOINED)["checks"]["P1"]["verdict"], "fail")
        (newdir / "playerdata" / (PLAYER + ".dat")).unlink()
        self.assertEqual(oc.compare(self.old, newdir, PLACED, None, None, JOINED)["checks"]["P1"]["verdict"], "fail")

    def test_p1_is_not_run_only_when_no_player_was_compared(self):
        newdir = self.dir / "none"
        make_world(newdir, chunk_rad=90.0)
        self.second_player(newdir)
        p1 = oc.compare(self.old, newdir, PLACED, None, None, dict(JOINED, joined_uuid=common.offline_uuid("x")))["checks"]["P1"]
        self.assertEqual(p1["verdict"], "not-run", p1)
        self.assertEqual({f["verdict"] for f in p1["findings"]}, {"not-run"})
        self.assertIn("was compared", p1["reason"])
        self.assertNotIn("no player of the old world joined", p1["reason"])

    def test_a_player_file_with_nothing_to_compare_is_not_run(self):
        old, new = self.dir / "bare-old", self.dir / "bare-new"
        for world in (old, new):
            make_world(world, chunk_rad=90.0)
            write_dat(world / "playerdata" / (PLAYER + ".dat"), C(dict(DataVersion=F(1.0))))
        p1 = oc.compare(old, new, PLACED, None, None, JOINED)["checks"]["P1"]
        self.assertEqual(p1["verdict"], "not-run", p1)
        self.assertIn("neither", p1["findings"][0]["reason"])

    def test_attachments_are_non_empty_only_with_the_player_when_one_was_named(self):
        with_player = dict(PLACED, player="p")
        for world, expected in ((dict(), True), (dict(player_rad=0), False), (dict(stand_rad=0), False), (dict(player_rad=0, stand_rad=0), False)):
            w = make_world(self.dir / "w", **world)
            self.assertEqual(oc.data_readings(w, with_player)["nonempty"]["attachments"], expected, world)
            shutil.rmtree(w)
        # no player named: the stand's radiation is the whole kind
        self.assertTrue(oc.data_readings(make_world(self.dir / "np", player_rad=0), PLACED)["nonempty"]["attachments"])

    def test_empty_saved_data_on_both_sides_is_not_run(self):
        empty_old = make_world(self.dir / "eo", pollution=(), sats=())
        empty_new = make_world(self.dir / "en", pollution=(), sats=(), chunk_rad=90.0)
        res = oc.compare(empty_old, empty_new, PLACED, None, None, JOINED)
        self.assertEqual(res["checks"]["S1"]["verdict"], "not-run")

    def test_markdown_lists_the_readings(self):
        text = oc.markdown(self.compare(), "t")
        self.assertIn("Saved-data readings", text)
        self.assertIn("| satellites | True | True |", text)


class Plan(unittest.TestCase):

    def test_v1_0_0_makes_the_player_data_and_the_gun(self):
        p = oldworld.plan("v1.0.0")
        self.assertIn("gun-bullet-name", [pc["name"] for pc in p["pieces"]])
        steps = p["player_steps"]
        self.assertTrue(any("ntmpollution set fallout" in s for s in steps))
        self.assertTrue(any("ntmchunkrad set" in s for s in steps))
        self.assertEqual(sum(1 for s in steps if s.endswith("ntmsatellites orbit")), 2)
        # every orbit follows the satellite put into the main hand
        for i, s in enumerate(steps):
            if s.endswith("ntmsatellites orbit"):
                self.assertIn("weapon.mainhand with hbmsntm:satellite[", steps[i - 1])
        self.assertEqual(set(p["data_kinds"]), set(oc.DATA_KINDS))
        gun = [c for pc in p["pieces"] if pc["name"] == "gun-bullet-name" for c in pc["cells"]][0]
        self.assertTrue(oldworld.in_area(gun[0]))
        self.assertIn('magtype0:"g12_slug"', oldworld.setblock(*gun))

    def test_older_plans_are_unchanged(self):
        p = oldworld.plan("v0.31.0")
        self.assertEqual(p["player_steps"], [])
        self.assertEqual(p["data_kinds"], ["attachments", "chunk_radiation"])
        with zipfile.ZipFile(oldworld.FIXTURES / "v0.31-goal32g-oldworld.zip") as z:
            placed = json.loads(z.read("g32g-oldworld-v0.31.0/placed.json"))
        self.assertEqual([pc["name"] for pc in p["pieces"]], [pc["name"] for pc in placed["pieces"]])

    def test_v1_0_0_plan_is_the_v1_0_0_fixture(self):
        p = oldworld.plan("v1.0.0")
        with zipfile.ZipFile(oldworld.FIXTURES / "v1.0.0-oldworld.zip") as z:
            placed = json.loads(z.read("oldworld-v1.0.0/placed.json"))
        self.assertEqual([pc["name"] for pc in p["pieces"]], [pc["name"] for pc in placed["pieces"]])
        self.assertEqual(sum(len(pc["cells"]) for pc in p["pieces"]), 108)

    def test_v1_1_0_adds_the_four_machines_with_the_molten_stacks(self):
        old = [pc["name"] for pc in oldworld.plan("v1.0.0")["pieces"]]
        p = oldworld.plan("v1.1.0")
        names = [pc["name"] for pc in p["pieces"]]
        new = ["cyclotron-core", "electrolyser-molten", "deuterium-extractor", "deuterium-tower-core"]
        self.assertEqual(names[:len(old)] + names[len(old) + len(new):], old)
        self.assertEqual(sorted(set(names) - set(old)), sorted(new))
        self.assertEqual(p["data_kinds"], oldworld.plan("v1.0.0")["data_kinds"])
        cells = {pc["name"]: pc["cells"] for pc in p["pieces"]}
        for name in new:
            self.assertEqual(len(cells[name]), 1, name)
            pos, state, nbt = cells[name][0]
            self.assertTrue(oldworld.in_area(pos), name)
            self.assertIsNotNone(nbt, name)
        fields = oldworld.flatten(cells["electrolyser-molten"][0][2])
        for key in ("leftType", "leftAmount", "rightType", "rightAmount"):
            self.assertIn(key, fields)
        self.assertGreater(fields["leftAmount"], 0)
        self.assertGreater(fields["rightAmount"], 0)
        self.assertNotIn("processFluidTime", fields)
        # no two cells of the whole plan share a position
        every = [tuple(pos) for pc in p["pieces"] for pos, state, nbt in pc["cells"]]
        self.assertEqual(len(every), len(set(every)))

    def test_generate_needs_a_player_for_the_player_steps(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            with self.assertRaises(SystemExit) as cm:
                oldworld.main(["--work", tmp, "generate", "--tag", oldworld.current_version(), "--mode", "current"])
            self.assertIn("--player", str(cm.exception))

    def test_generate_current_needs_the_current_version(self):
        with tempfile.TemporaryDirectory(dir=common.REPO / "build") as tmp:
            with self.assertRaises(SystemExit) as cm:
                oldworld.main(["--work", tmp, "generate", "--tag", "v0.99.0", "--mode", "current", "--player", "x"])
            self.assertIn("--tag must be", str(cm.exception))


class Recorder:
    """Stands in for oldworld.tool: records every argv and answers `code` to server.py start, 0 to the rest."""

    def __init__(self, start_code=1, client_code=0):
        self.calls, self.start_code, self.client_code = [], start_code, client_code

    def __call__(self, script, *args):
        self.calls.append((script, args))
        if script == "server.py" and args and args[0] == "start":
            return self.start_code
        if script == "client.py" and args and args[0] == "start":
            return self.client_code
        return 0

    def start_args(self):
        return [a for sc, a in self.calls if sc == "server.py" and a and a[0] == "start"][0]


class FakeRcon:
    def command(self, text):
        return ""

    def close(self):
        pass


class AllowMeteors(unittest.TestCase):
    """--allow-meteors reaches server.py start's argv from every command that starts the server; the default passes nothing."""

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(dir=common.REPO / "build")
        self.work = Path(self._tmp.name)
        patches = [mock.patch.object(oldworld, "keep_logs", lambda *a: []), mock.patch.object(oldworld, "session", lambda: None)]
        for p in patches:
            p.start()
            self.addCleanup(p.stop)

    def tearDown(self):
        self._tmp.cleanup()

    def run_main(self, *argv):
        rec = Recorder()
        with mock.patch.object(oldworld, "tool", rec):
            oldworld.main(["--work", str(self.work), *argv])
        return rec.start_args()

    def prepare_world(self, tag):
        world = self.work / ("world-" + tag)
        world.mkdir()
        common.write_json(world / "placed.json", oldworld.placed_json(oldworld.plan(tag), tag, "jar", {}))

    def test_load(self):
        self.prepare_world("v0.31.0")
        self.assertIn("--allow-meteors", self.run_main("load", "--tag", "v0.31.0", "--allow-meteors"))
        self.assertNotIn("--allow-meteors", self.run_main("load", "--tag", "v0.31.0"))

    def test_generate(self):
        tag = oldworld.current_version()
        self.assertIn("--allow-meteors", self.run_main("generate", "--tag", tag, "--mode", "current", "--player", "p", "--allow-meteors"))
        self.assertNotIn("--allow-meteors", self.run_main("generate", "--tag", tag, "--mode", "current", "--player", "p"))

    def test_trial_jar(self):
        root = self.work / "jar-v0.30.0"
        root.mkdir()
        common.write_json(root / "launch.json", dict(jar="x/old.jar"))
        self.assertIn("--allow-meteors", self.run_main("trial-jar", "--tag", "v0.30.0", "--allow-meteors"))
        (self.work / "trial-v0.30.0.json").unlink()
        self.assertNotIn("--allow-meteors", self.run_main("trial-jar", "--tag", "v0.30.0"))

    def test_control(self):
        self.assertIn("--allow-meteors", self.run_main("control", "--allow-meteors"))
        self.assertNotIn("--allow-meteors", self.run_main("control"))

    def test_open(self):
        with mock.patch.object(oldworld, "open_base", lambda w, stem: self.work / ("open-" + stem)):
            fixture = oldworld.FIXTURES / "v0.32-goal32close-oldworld.zip"
            self.assertIn("--allow-meteors", self.run_main("open", "--fixture", str(fixture), "--allow-meteors"))
            self.assertNotIn("--allow-meteors", self.run_main("open", "--fixture", str(fixture)))

    def test_the_helper(self):
        self.assertEqual(oldworld.meteor_args(True), ["--allow-meteors"])
        self.assertEqual(oldworld.meteor_args(False), [])


class FailedStartCleanup(unittest.TestCase):
    """generate and control, like load_world, delete the throwaway world a failed server start left in run/, and only one that start made."""

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(dir=common.REPO / "build")
        self.work = Path(self._tmp.name)
        self.accept = self.work / "run" / "accept-x"

    def tearDown(self):
        self._tmp.cleanup()

    def run_failing(self, existed, make, *argv):
        if self.accept.exists():
            shutil.rmtree(self.accept)
        if existed:
            self.accept.mkdir(parents=True)
        accept = self.accept
        roots = []

        class Starting(Recorder):
            def __call__(self, script, *args):
                if script == "server.py" and args[0] == "start" and make:
                    accept.mkdir(parents=True, exist_ok=True)
                return super().__call__(script, *args)

        def accept_world(tag, root=None):
            roots.append((tag, root))
            return accept
        rec = Starting(start_code=1)
        with mock.patch.object(oldworld, "tool", rec), mock.patch.object(oldworld, "keep_logs", lambda *a: []), \
                mock.patch.object(oldworld, "accept_world", accept_world):
            self.assertEqual(oldworld.main(["--work", str(self.work), *argv]), 1)
        return [c for sc, c in rec.calls if sc == "server.py" and c[0] == "delete-world"], roots

    def test_generate(self):
        tag = oldworld.current_version()
        stag = "g32g-gen-" + oldworld.key_of(tag)
        for existed, make, deleted in ((False, True, True), (True, False, False), (False, False, False), (True, True, False)):
            calls, roots = self.run_failing(existed, make, "generate", "--tag", tag, "--mode", "current", "--player", "p")
            self.assertEqual(calls, [("delete-world", "--tag", stag, "--root", str(common.REPO))] if deleted else [], (existed, make))
            self.assertTrue(roots and all(r == (stag, common.REPO) for r in roots), roots)

    def test_control(self):
        for existed, make, deleted in ((False, True, True), (True, False, False), (False, False, False), (True, True, False)):
            calls, roots = self.run_failing(existed, make, "control")
            self.assertEqual(calls, [("delete-world", "--tag", "g32g-control")] if deleted else [], (existed, make))


class OpenPlayer(unittest.TestCase):

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(dir=common.REPO / "build")
        self.work = Path(self._tmp.name)
        self.fixture = oldworld.FIXTURES / "v0.32-goal32close-oldworld.zip"

    def tearDown(self):
        self._tmp.cleanup()

    def open(self, *extra, fixture=None):
        rec = Recorder()
        with mock.patch.object(oldworld, "tool", rec), mock.patch.object(oldworld, "keep_logs", lambda *a: []), \
                mock.patch.object(oldworld, "open_base", lambda w, stem: self.work / ("open-" + stem)):
            code = oldworld.main(["--work", str(self.work), "open", "--fixture", str(fixture or self.fixture), *extra])
        return code, rec

    def test_another_player_is_refused_before_anything_starts(self):
        with self.assertRaises(SystemExit) as cm:
            self.open("--player", "someone_else")
        self.assertIn("g32close_p", str(cm.exception))
        self.assertIn("not the fixture", str(cm.exception))
        # the unpacked world is gone
        self.assertFalse((self.work / "open-v0.32-goal32close-oldworld").exists())

    def test_a_fixture_without_a_player_takes_no_player(self):
        with self.assertRaises(SystemExit) as cm:
            self.open("--player", "someone", fixture=oldworld.FIXTURES / "v0.29.1-goal32g-oldworld.zip")
        self.assertIn("none", str(cm.exception))

    def test_the_fixtures_own_player_starts_the_server(self):
        code, rec = self.open("--player", "g32close_p")
        self.assertEqual(code, 1)  # the stubbed server did not start
        self.assertTrue(rec.calls)
        self.assertEqual(rec.start_args()[0], "start")

    def test_the_recorded_players_uuids_are_their_offline_uuids(self):
        for name, uuid in (("g32g_old030", "a95b14ed-89c1-3b3d-a88d-cb68b1dd2489"), ("g32g_old031", "445d769a-5e04-3393-a9d5-6403a4c3aed4"),
                           ("g32close_p", "e11510a8-61b8-33ef-a031-fd18bd5be3d6")):
            self.assertEqual(common.offline_uuid(name), uuid)


class LoadRecord(unittest.TestCase):
    """load_world records which player joined, by the offline UUID of the name."""

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(dir=common.REPO / "build")
        self.work = Path(self._tmp.name)
        self.world = make_world(self.work / "server-world")
        self.src = make_world(self.work / "src")
        self.placed = oldworld.placed_json(oldworld.plan("v0.31.0"), "v0.31.0", "jar", {})

    def tearDown(self):
        self._tmp.cleanup()

    def load(self, client_code, player="oldw_p", rec=None):
        rec = rec or Recorder(start_code=0, client_code=client_code)
        patches = [mock.patch.object(oldworld, "tool", rec), mock.patch.object(oldworld, "session", lambda: dict(world=str(self.world), port=1)),
                   mock.patch.object(oldworld, "rcon_client", FakeRcon), mock.patch.object(oldworld, "wait_loaded", lambda *a, **k: True),
                   mock.patch.object(oldworld, "functional_checks", lambda *a: {}),
                   mock.patch.object(oldworld, "stop_server", lambda w, label: (0, [], None)),
                   mock.patch.object(oldworld.time, "sleep", lambda s: None)]
        with contextlib.ExitStack() as stack:
            for p in patches:
                stack.enter_context(p)
            result = oldworld.load_world(self.work, self.src, self.work / "loaded", self.placed, "g32g-load-t", "load-t", player)
        return result, rec

    def test_a_joined_player_is_recorded_by_offline_uuid(self):
        result, rec = self.load(0)
        self.assertTrue(result["player_joined"])
        self.assertEqual(result["joined_uuid"], common.offline_uuid("oldw_p"))

    def test_no_join_records_no_uuid(self):
        result, rec = self.load(1)
        self.assertFalse(result["player_joined"])
        self.assertIsNone(result["joined_uuid"])

    def joining(self, rewrite):
        """A Recorder whose client start runs `rewrite()` on the server world, as the joined client's save would."""
        outer = self

        class Joining(Recorder):
            def __call__(self, script, *args):
                if script == "client.py" and args and args[0] == "start":
                    rewrite(outer.world / "playerdata" / (PLAYER + ".dat"))
                return super().__call__(script, *args)
        return Joining(start_code=0, client_code=0)

    def test_playerdata_the_join_did_not_write_is_not_in_the_loaded_world(self):
        result, rec = self.load(0, rec=self.joining(lambda f: None))
        self.assertTrue(result["player_joined"])
        self.assertFalse((self.work / "loaded" / "playerdata" / (PLAYER + ".dat")).exists())
        self.assertEqual(oc.World(self.work / "loaded").players(), {})
        # the old world holds the file, the loaded one does not: the compare reaches the joined-without-a-file failure
        p1 = oc.compare(self.src, self.work / "loaded", PLACED, None, None, dict(result, player="oldw_p", joined_uuid=PLAYER))["checks"]["P1"]
        self.assertEqual(p1["verdict"], "fail", p1)

    def test_playerdata_the_join_rewrote_is_copied(self):
        def rewrite(f):
            write_dat(f, C({"neoforge:attachments": C({"hbmsntm:ntm_living_attachments": C(dict(hfr_radiation=F(1.0)))})}))
        result, rec = self.load(0, rec=self.joining(rewrite))
        self.assertEqual(oc.World(self.work / "loaded").players().keys(), {PLAYER})
        self.assertEqual(oc.data_readings(self.work / "loaded", PLACED)["player_attachments"][0]["radiation"], [1.0])

    def test_playerdata_rewritten_with_the_same_bytes_is_copied(self):
        def touch(f):
            st = f.stat()
            os.utime(f, ns=(st.st_atime_ns, st.st_mtime_ns + 5_000_000_000))
        self.load(0, rec=self.joining(touch))
        self.assertTrue((self.work / "loaded" / "playerdata" / (PLAYER + ".dat")).is_file())

    def test_without_a_player_no_old_playerdata_stays_in_the_loaded_world(self):
        result, rec = self.load(0, player=None)
        self.assertFalse(result["player_joined"])
        self.assertFalse((self.work / "loaded" / "playerdata").exists())
        self.assertEqual(oc.World(self.work / "loaded").players(), {})

    def test_of_two_old_players_only_the_rewritten_file_stays(self):
        other = "0e9b3c0a-0000-3000-8000-000000000002"
        write_dat(self.world / "playerdata" / (other + ".dat"), C(dict(Inventory=C({}))))

        def rewrite(f):
            write_dat(f, C({"neoforge:attachments": C({"hbmsntm:ntm_living_attachments": C(dict(hfr_radiation=F(1.0)))})}))
        self.load(0, rec=self.joining(rewrite))
        self.assertEqual(set(oc.World(self.work / "loaded").players()), {PLAYER})

    def test_a_failed_removal_of_the_old_playerdata_is_an_error(self):
        # left in place, the old files would be compared with themselves; a removal that may ignore its errors does
        def rmtree(path, ignore_errors=False, **kw):
            if not ignore_errors:
                raise OSError("busy")
        with mock.patch.object(oldworld.shutil, "rmtree", rmtree):
            with self.assertRaises(OSError):
                self.load(0, rec=self.joining(lambda f: None))

    def test_load_takes_only_the_player_of_the_world(self):
        world = self.work / "world-v0.31.0"
        make_world(world)
        common.write_json(world / "placed.json", dict(self.placed, player="oldw_p"))
        with mock.patch.object(oldworld, "load_world", side_effect=AssertionError("no load with another player")):
            with self.assertRaises(SystemExit) as cm:
                oldworld.main(["--work", str(self.work), "load", "--tag", "v0.31.0", "--player", "someone_else"])
        self.assertIn("oldw_p", str(cm.exception))

    def test_a_failed_start_deletes_the_world_it_made_and_only_that(self):
        accept = self.work / "run" / "accept-g32g-load-t"
        calls = []

        class Starting(Recorder):
            def __call__(self, script, *args):
                if script == "server.py" and args[0] == "start":
                    calls.append(args)
                    if make:
                        accept.mkdir(parents=True, exist_ok=True)
                return super().__call__(script, *args)

        for existed, make, deleted in ((False, True, True), (True, False, False), (False, False, False)):
            if accept.exists():
                shutil.rmtree(accept)
            if existed:
                accept.mkdir(parents=True)
            rec = Starting(start_code=1)
            with mock.patch.object(oldworld, "tool", rec), mock.patch.object(oldworld, "keep_logs", lambda *a: []), \
                    mock.patch.object(oldworld, "accept_world", lambda tag: accept):
                self.assertIsNone(oldworld.load_world(self.work, self.src, self.work / "loaded-x", self.placed, "g32g-load-t", "t"))
            self.assertEqual([c for sc, c in rec.calls if sc == "server.py" and c[0] == "delete-world"],
                             [("delete-world", "--tag", "g32g-load-t")] if deleted else [], (existed, make))

    def test_open_exits_non_zero_when_the_named_player_did_not_join(self):
        fixture = oldworld.FIXTURES / "v0.32-goal32close-oldworld.zip"

        def fake_load(work, world_dir, loaded, placed, stag, label, player=None, *a, **k):
            shutil.copytree(world_dir, loaded)
            return dict(player=player, player_joined=False, joined_uuid=None, stop_exit=0, logs=[], checks={})
        with mock.patch.object(oldworld, "load_world", fake_load), mock.patch.object(oldworld, "open_base", lambda w, stem: self.work / ("open-" + stem)):
            code = oldworld.main(["--work", str(self.work), "open", "--fixture", str(fixture), "--player", "g32close_p"])
            report = json.loads((self.work / "open-v0.32-goal32close-oldworld.json").read_text(encoding="utf-8"))
        self.assertEqual(code, 1)
        self.assertEqual(report["checks"]["P1"]["verdict"], "fail")

    def test_load_world_passes_the_meteor_flag_only_on_request(self):
        result, rec = self.load(0)
        self.assertIn("--from-world", rec.start_args())
        self.assertNotIn("--allow-meteors", rec.start_args())
        self.work.joinpath("loaded").rename(self.work / "loaded-1")
        rec = Recorder(start_code=1)
        with mock.patch.object(oldworld, "tool", rec), mock.patch.object(oldworld, "keep_logs", lambda *a: []):
            self.assertIsNone(oldworld.load_world(self.work, self.src, self.work / "loaded", self.placed, "t", "t", None, allow_meteors=True))
        self.assertIn("--allow-meteors", rec.start_args())


if __name__ == "__main__":
    unittest.main()
