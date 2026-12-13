"""Tests of the acceptance scenario helpers and station template rules changed with the executor tool fixes: the station
template height (stations.py), the stage hand-over lists (closure.py) and the scenario reads that are decided in Python
(an inserter's dropped iron, the smoke scenario's pick-up helper).

No game runs here: the scenario functions are driven by a scripted fake of the step channel.
"""
import importlib
import importlib.util
import json
import sys
import tempfile
import unittest
from pathlib import Path


ACCEPTANCE = Path(__file__).resolve().parents[1] / "acceptance"
SCENARIOS = ACCEPTANCE / "scenarios"
sys.path.insert(0, str(ACCEPTANCE))
sys.path.insert(0, str(SCENARIOS))
drive = importlib.import_module("drive")
closure = importlib.import_module("closure")
stations = importlib.import_module("stations")


def load_scenario(ref):
    path = SCENARIOS / (ref + ".py")
    spec = importlib.util.spec_from_file_location("scenario_" + ref.replace("/", "_").replace("-", "_"), path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class FakeCtx:
    """Records the steps; `dumps` are the entity lists the successive entity dumps answer, `server_replies` the messages of
    the server commands."""

    def __init__(self, dumps=(), server_replies=()):
        self.steps = []
        self.dumps = list(dumps)
        self.server_replies = list(server_replies)
        self.checks = {}
        self.server_commands = []

    def step(self, kind, **kw):
        self.steps.append((kind, kw))
        if kind == "dump":
            if kw.get("entities"):
                return dict(entities=self.dumps.pop(0) if self.dumps else [])
            return dict(blocks=[])
        if kind == "cmd":
            return dict(messages=[])
        return dict()

    def server(self, command=None, allow_error=False, client=None):
        self.server_commands.append(command)
        return dict(messages=[self.server_replies.pop(0)] if self.server_replies else [], result=0)

    def check(self, eid, ok, detail="", evidence=()):
        self.checks[eid] = (bool(ok), detail)
        return ok


def station(size, build=None):
    return dict(id="x.s", short=["S"], todo="t", expect="e", build=build or (lambda ctx, x, z: None), size=size)


class StationTemplateTests(unittest.TestCase):
    def test_the_template_ends_at_the_build_height_and_is_out_of_view(self):
        tall, small = station((4, 12, 4)), station((4, 2, 4))
        dy = stations.template_dy([small, tall])
        # the tallest station's template ends at y 319, the lowest template layer is out of the renderer's view distance
        tall_top = stations.G + 12 + 1
        self.assertEqual(tall_top + dy, stations.TOP_Y)
        self.assertGreater(stations.G + dy - tall_top, stations.VIEW_DISTANCE)
        self.assertEqual(stations.visible_from_y(dy), stations.G + dy - stations.VIEW_DISTANCE)
        # a player flying exactly there is at the view distance of the lowest template layer, one block higher is not out of it
        self.assertEqual((stations.G + dy) - stations.visible_from_y(dy), stations.VIEW_DISTANCE)

    def test_a_station_too_tall_for_the_height_stops_the_build(self):
        with self.assertRaises(SystemExit) as stop:
            stations.template_dy([station((4, 150, 4))])
        self.assertIn("view distance", str(stop.exception))

    def test_every_station_scenario_fits_together(self):
        found = []
        for path in sorted(SCENARIOS.glob("*/stations_*.py")):
            module = load_scenario(path.parent.name + "/" + path.stem)
            if module.SCENARIO.get("station"):
                found += module.STATIONS
        self.assertTrue(found)
        dy = stations.template_dy(found)
        self.assertGreater(dy, stations.VIEW_DISTANCE)

    def test_reset_clones_the_template_back_from_the_computed_height(self):
        dy = 366
        ctx = FakeCtx()
        record = stations.build_station(ctx, 1, station((3, 2, 5)), dy)
        commands = [kw["command"] for kind, kw in ctx.steps if kind == "cmd"]
        lo, hi = record["content"]
        self.assertEqual(record["template"], [[lo[0], lo[1] + dy, lo[2]], [hi[0], hi[1] + dy, hi[2]]])
        copy = "clone %d %d %d %d %d %d %d %d %d replace" % (tuple(lo) + tuple(hi) + (lo[0], lo[1] + dy, lo[2]))
        reset = [c for c in commands if c.startswith("setblock") and "command_block" in c]
        self.assertIn(copy, commands)
        self.assertEqual(len(reset), 1)
        back = "clone %d %d %d %d %d %d %d %d %d replace" % ((lo[0], lo[1] + dy, lo[2]) + (hi[0], hi[1] + dy, hi[2]) + tuple(lo))
        self.assertIn(json.dumps(back), reset[0])
        self.assertLessEqual(hi[1] + dy, stations.TOP_Y)


class FakeData:
    def __init__(self, files, tags=None):
        self.files = files
        self._tags = tags or {}

    def under(self, folder):
        return closure.Data.under(self, folder)

    def tags(self):
        return self._tags


def crafted(result, key, meta=None):
    out = dict(id=result, count=1)
    if meta is not None:
        out["components"] = {"hbmsntm:meta": meta}
    return dict(type="minecraft:crafting_shaped", pattern=["A"], key=dict(A=key), result=out)


class HandOverTests(unittest.TestCase):
    """The stage hand-over lists (mainline.stage_start_items): what each step of the closure keeps."""

    @classmethod
    def setUpClass(cls):
        files = {"hbmsntm/recipe/c.json": (crafted("hbmsntm:ingot_c", {"item": "minecraft:iron_ingot"}), "r1"),
                 "hbmsntm/recipe/anvil.json": (crafted("hbmsntm:anvil", {"item": "minecraft:iron_ingot"}, 0), "r2"),
                 "hbmsntm/recipe/late.json": (crafted("hbmsntm:late_input", {"item": "minecraft:iron_ingot"}), "r3"),
                 "hbmsntm/recipe/early.json": (crafted("hbmsntm:early", {"item": "hbmsntm:late_input"}), "r4")}
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        anvil = Path(tmp.name) / "anvil.json"
        c = dict(id="hbmsntm:ingot_c", meta=0, count=1)
        any_c = dict(id="hbmsntm:ingot_c", meta=closure.WILDCARD, count=10)
        anvil.write_text(json.dumps({
            "construction": [
                # the alloy takes the cobalt ingot exactly as variant 0 (a stack without the meta component)
                {"inputs": [[c]], "outputs": [dict(id="hbmsntm:alloy", meta=0, count=1)], "tier_lower": 1, "tier_upper": -1},
                # the later steps of the line: made on a steel anvil (tier 2) from an item the smithing recipe makes
                {"inputs": [[dict(id="hbmsntm:ingot_d", meta=0, count=1)]], "outputs": [dict(id="hbmsntm:tooled", meta=0, count=1)],
                 "tier_lower": 2, "tier_upper": -1}],
            "smithing": [
                {"inputs": [[dict(id="hbmsntm:anvil", meta=0, count=1)], [any_c]], "outputs": [dict(id="hbmsntm:anvil", meta=2, count=1)],
                 "tier_lower": 1},
                {"inputs": [[c]], "outputs": [dict(id="hbmsntm:ingot_d", meta=0, count=1)], "tier_lower": 1}]}), encoding="utf-8")
        targets = ["hbmsntm:ingot_c", "hbmsntm:anvil", "hbmsntm:early", "hbmsntm:late_input", "hbmsntm:alloy", "hbmsntm:ingot_d",
                   "hbmsntm:tooled"]
        result = closure.closure(targets, None, anvil, data=FakeData(files), defaults={})
        stages = {"1": dict(title="one", ids=["hbmsntm:ingot_c", "hbmsntm:anvil", "hbmsntm:early"]),
                  "2": dict(title="two", ids=["hbmsntm:alloy", "hbmsntm:ingot_d"]),
                  "3": dict(title="three", ids=["hbmsntm:late_input", "hbmsntm:tooled"])}
        cls.mainline = closure.mainline(result, stages, {})
        cls.lists = {n: {e["item"]: e for e in entries} for n, entries in cls.mainline["stage_start_items"].items()}

    def test_the_fixture_has_every_item(self):
        self.assertEqual(self.mainline["counts"], {"obtainable": 7, "gap": 0, "outside": 0})

    def test_a_variant_0_dependency_is_the_item_of_the_list(self):
        # the alloy's anvil recipe names the ingot as hbmsntm:ingot_c@0; the list names the item the checkpoints name
        self.assertEqual(self.lists["2"]["hbmsntm:ingot_c"], dict(item="hbmsntm:ingot_c", from_stage=1))
        self.assertNotIn("hbmsntm:ingot_c@0", self.lists["2"])

    def test_an_item_a_later_checkpoint_names_is_handed_out_when_it_can_be_had_before(self):
        # early (stage 1) is made from late_input, a stage-3 checkpoint with a source from the start
        self.assertEqual(self.lists["1"]["hbmsntm:late_input"], dict(item="hbmsntm:late_input", from_stage=1, stage=3))
        self.assertNotIn("hbmsntm:late_input", self.lists["3"])

    def test_the_anvil_of_a_recipe_is_a_dependency_and_a_variant_stays_named(self):
        # tooled (stage 3) is made on a tier-2 anvil: the steel anvil, which only exists from its smithing on
        entry = self.lists["3"]["hbmsntm:anvil@2"]
        self.assertEqual(entry["item"], "hbmsntm:anvil@2")
        self.assertGreaterEqual(entry["from_stage"], 1)
        self.assertNotIn("stage", entry)
        # the recipes of tier 1 need no better anvil than the iron one, which is the checkpoint's own item
        self.assertEqual(self.lists["2"]["hbmsntm:anvil"], dict(item="hbmsntm:anvil", from_stage=1))
        self.assertNotIn("hbmsntm:anvil@2", self.lists["2"])

    def test_anvil_tiers_follow_the_variants_of_the_anvil_block(self):
        tiers = dict(closure.anvil_tiers())
        self.assertEqual((tiers[0], tiers[2]), (1, 2))
        self.assertGreater(max(tiers.values()), 2)

    def test_anvil_tiers_stop_when_the_variants_cannot_be_read(self):
        # an empty list would hand over no anvil for any anvil recipe, so a missing or unreadable source is an error
        with self.assertRaises(SystemExit):
            closure.anvil_tiers(Path("no-such-file.java"))
        with tempfile.TemporaryDirectory() as folder:
            java = Path(folder) / "NTMAnvilBlock.java"
            java.write_text("public class NTMAnvilBlock {}\n", encoding="utf-8")
            with self.assertRaises(SystemExit):
                closure.anvil_tiers(java)
            java.write_text('static final int TIER_IRON = 1;\nenum Variant {\n    IRON(TIER_IRON, "anvil_iron"),\n    ODD(TIER_ODD, "anvil_odd");\n}\n',
                            encoding="utf-8")
            with self.assertRaises(SystemExit):
                closure.anvil_tiers(java)
            java.write_text('static final int TIER_IRON = 1;\nenum Variant {\n    IRON(TIER_IRON, "anvil_iron"),\n    LEAD(3, "anvil_lead");\n}\n',
                            encoding="utf-8")
            self.assertEqual(closure.anvil_tiers(java), [(0, 1), (1, 3)])

    def test_a_recipe_needs_no_anvil_to_be_a_source(self):
        # the tool is no gate: with no anvil item anywhere the recipe still makes its output
        with tempfile.TemporaryDirectory() as folder:
            anvil = Path(folder) / "anvil.json"
            anvil.write_text(json.dumps({"construction": [
                {"inputs": [[dict(id="minecraft:iron_ingot", meta=closure.WILDCARD, count=1)]],
                 "outputs": [dict(id="hbmsntm:x", meta=0, count=1)], "tier_lower": 2, "tier_upper": -1}], "smithing": []}), encoding="utf-8")
            report = closure.closure(["hbmsntm:x"], None, anvil, data=FakeData({}), defaults={})
        self.assertTrue(report["targets"][0]["obtainable"])


class OilSandSourceTests(unittest.TestCase):
    def test_the_oil_sand_ore_comes_from_the_sand_oil_bubble_feature(self):
        listed = dict(closure.CODE_FEATURES["hbmsntm:sand_oil_bubble"])
        self.assertIn("SandOilBubbleFeature.java", listed["hbmsntm:ore_oil_sand"])
        self.assertNotIn("hbmsntm:ore_oil_sand", dict(closure.CODE_FEATURES["hbmsntm:oil_bubble"]))
        files = {"hbmsntm/neoforge/biome_modifier/sob.json": ({"features": "hbmsntm:sob_placed", "biomes": "#minecraft:is_overworld"}, "m"),
                 "hbmsntm/worldgen/placed_feature/sob_placed.json": ({"feature": "hbmsntm:sob"}, "p"),
                 "hbmsntm/worldgen/configured_feature/sob.json": ({"type": "hbmsntm:sand_oil_bubble", "config": {}}, "c"),
                 "hbmsntm/loot_table/blocks/ore_oil_sand.json": (
                     {"pools": [{"entries": [{"type": "minecraft:item", "name": "hbmsntm:ore_oil_sand"}]}]}, "l")}
        source = closure.worldgen_sources(FakeData(files), {})["hbmsntm:ore_oil_sand"][0]
        self.assertIn("SandOilBubbleFeature.java", source["code"])
        report = closure.closure(["hbmsntm:ore_oil_sand"], None, data=FakeData(files), defaults={})
        self.assertTrue(report["targets"][0]["obtainable"])
        self.assertEqual(report["targets"][0]["chain"]["kind"], "worldgen")


class InserterOverflowTests(unittest.TestCase):
    """crane_behaviour.overflow: the dropped iron is the item entity or the moving item a drop that rolled onto the belt became,
    never the iron that is still riding in."""

    X = 710

    def run_overflow(self, iron_by_poll):
        module = load_scenario("conveyor-cranes/crane_behaviour")
        Y = module.Y

        def entity(kind, ident, x):
            return dict(type=kind, id=ident, item="minecraft:iron_ingot", count=1, pos=[x, Y + 0.1, 0.5])
        dumps = [[entity(*e) for e in poll] for poll in iron_by_poll] + [[]]
        ctx = FakeCtx(dumps)
        module.overflow(ctx)
        return ctx.checks["conveyor-cranes.inserter-overflow"]

    def test_the_iron_riding_in_is_not_a_drop(self):
        riding = [("hbmsntm:moving_item", 5, self.X - 2.0)]
        ok, detail = self.run_overflow([riding] * 8)
        self.assertFalse(ok, detail)

    def test_a_drop_that_became_a_moving_item_on_the_belt_counts(self):
        ok, detail = self.run_overflow([[("hbmsntm:moving_item", 5, self.X - 2.0)], [("hbmsntm:moving_item", 9, self.X - 0.6)]])
        self.assertTrue(ok, detail)

    def test_a_dropped_item_entity_counts(self):
        ok, detail = self.run_overflow([[("hbmsntm:moving_item", 5, self.X - 2.0)], [("minecraft:item", 9, self.X + 0.4)]])
        self.assertTrue(ok, detail)


    def test_a_moving_iron_after_a_first_poll_that_showed_only_an_item_entity_is_the_rider(self):
        # the belt converts the summoned item entity only after 10 ticks: the first moving iron seen is the one riding in
        rider = [("hbmsntm:moving_item", 9, self.X - 2.0)]
        ok, detail = self.run_overflow([[("minecraft:item", 4, self.X - 2.5)]] + [rider] * 7)
        self.assertFalse(ok, detail)

    def test_a_drop_after_the_late_conversion_still_counts_once_the_rider_is_gone(self):
        ok, detail = self.run_overflow([[("minecraft:item", 4, self.X - 2.5)], [("hbmsntm:moving_item", 9, self.X - 2.0)],
                                        [("hbmsntm:moving_item", 12, self.X - 0.6)]])
        self.assertTrue(ok, detail)


class SorterRouteDownTests(unittest.TestCase):
    """sorter_splitter_partitioner.route_down: the fed iron is dropped below the raised sorter; a drop that rolled onto the feed
    belt rides back in and is dropped again, which is the same routing; anything else is not."""

    RX = 400

    def tracked(self, *drops):
        fed = dict(id=2759, first=[400.5, -56.75, 19.5], last=[400.5, -56.75, 19.5])
        return [fed] + [dict(id=i, first=[400.5, -57.05, 20.5], last=last) for i, last in drops]

    def route(self, tracked, iron=1):
        module = load_scenario("conveyor-cranes/sorter_splitter_partitioner")
        loose = [("minecraft:iron_ingot", [397.15, -60.0, 19.25])] * iron + [("minecraft:gold_ingot", [399.97, -59.0, 26.19])]
        return module.route_down(self.RX, tracked, loose)[0]

    def test_one_drop_is_the_routing(self):
        self.assertTrue(self.route(self.tracked((2771, [400.0, -60.0, 20.4]))))

    def test_a_redrop_of_an_item_that_rode_back_in_is_the_same_routing(self):
        self.assertTrue(self.route(self.tracked((2771, [400.33, -56.9, 19.4]), (2779, [397.15, -60.0, 19.25]))))

    def test_a_second_drop_without_a_ride_back_is_not(self):
        self.assertFalse(self.route(self.tracked((2771, [400.0, -60.0, 20.4]), (2779, [397.15, -60.0, 19.25]))))

    def test_no_drop_is_not_a_routing(self):
        self.assertFalse(self.route(self.tracked()))

    def test_more_iron_than_was_fed_is_not(self):
        self.assertFalse(self.route(self.tracked((2771, [400.0, -60.0, 20.4])), iron=2))

    def test_no_iron_left_lying_is_not(self):
        self.assertFalse(self.route(self.tracked((2771, [400.0, -60.0, 20.4])), iron=0))


class PickUpHelperTests(unittest.TestCase):
    """default_terrain_smoke.collect walks to the nearest item entity's cell whatever block is in it (snow, grass, a carpet)."""

    def test_the_helper_stands_on_a_cell_that_is_not_air(self):
        module = load_scenario("world-generation/default_terrain_smoke")
        feet = (10, 70, 20)
        ctx = FakeCtx(server_replies=["Item has the following entity data: [11.4d, 70.0d, 20.6d]"])
        module.collect(ctx, (10, 70, 21), feet)
        self.assertFalse([c for c in ctx.server_commands if c and c.startswith("execute if block")], ctx.server_commands)
        views = [kw for kind, kw in ctx.steps if kind == "view"]
        self.assertEqual(views[0]["pos"], [11.5, 70, 20.5])
        # and back to the standing cell, looking at the block
        self.assertEqual(views[-1]["pos"], [10.5, 70, 20.5])

    def test_an_item_out_of_the_standing_height_is_left_alone(self):
        module = load_scenario("world-generation/default_terrain_smoke")
        ctx = FakeCtx(server_replies=["Item has the following entity data: [11.4d, 75.0d, 20.6d]"])
        module.collect(ctx, (10, 70, 21), (10, 70, 20))
        self.assertFalse([1 for kind, _ in ctx.steps if kind == "view"])


class WrongFaceTests(unittest.TestCase):
    """crane_behaviour.wrong_face: the lifetime is bounded by the server's game time around each poll, not by counted client
    waits; the early reading is the first poll from tick 100 on, however the poll step changed."""

    class Ctx(FakeCtx):
        """The emerald rides until `drop`, lies until `drop + life` and is gone after; every wait advances the game time by its
        ticks and every entity read by `overhead` more (the server runs on while the client reads). With `recapture` = (taken,
        again) the first drop (entity 2) is taken up by the belt at `taken` (moving item 3) and dropped again at `again` as
        entity 4, which then lies for `life`."""

        def __init__(self, module, drop, life, overhead, recapture=None):
            super().__init__()
            self.module, self.drop, self.life, self.overhead, self.time = module, drop, life, overhead, 0
            self.recapture = recapture

        def seen(self):
            if self.time < self.drop:
                return [("hbmsntm:moving_item", 1)]
            if self.recapture:
                taken, again = self.recapture
                if self.time < taken:
                    return [("minecraft:item", 2)]
                if self.time < again:
                    return [("hbmsntm:moving_item", 3)]
                return [("minecraft:item", 4)] if self.time < again + self.life else []
            return [("minecraft:item", 2)] if self.time < self.drop + self.life else []

        def step(self, kind, **kw):
            if kind == "wait":
                self.time += kw["ticks"]
            if kind == "dump" and kw.get("entities"):
                self.time += self.overhead
                self.steps.append((kind, kw))
                return dict(entities=[dict(type=k, id=i, item="minecraft:emerald", count=1, pos=[1.0, self.module.Y + 0.1, 0.5])
                                      for k, i in self.seen()])
            return super().step(kind, **kw)

        def server(self, command=None, allow_error=False, client=None):
            reply = super().server(command, allow_error, client)
            return dict(reply, game_time=self.time)

    def run_wrong_face(self, drop, life=1200, overhead=3, recapture=None):
        module = load_scenario("conveyor-cranes/crane_behaviour")
        ctx = self.Ctx(module, drop, life, overhead, recapture)
        module.wrong_face(ctx)
        return ctx.checks["conveyor-cranes.wrong-face"]

    def test_a_drop_at_tick_70_passes_with_the_reads_slowing_the_polls(self):
        for overhead in (0, 3, 8):
            with self.subTest(overhead=overhead):
                ok, detail = self.run_wrong_face(70, overhead=overhead)
                self.assertTrue(ok, detail)

    def test_a_drop_at_tick_100_still_passes(self):
        ok, detail = self.run_wrong_face(100)
        self.assertTrue(ok, detail)

    def test_a_lifetime_other_than_1200_fails(self):
        for life in (1100, 1150, 1260, 1300):
            with self.subTest(life=life):
                ok, detail = self.run_wrong_face(70, life=life)
                self.assertFalse(ok, detail)

    def test_the_lifetime_is_that_of_the_last_drop_after_a_recapture(self):
        for overhead in (0, 3, 8):
            with self.subTest(overhead=overhead):
                ok, detail = self.run_wrong_face(70, overhead=overhead, recapture=(90, 115))
                self.assertTrue(ok, detail)
                self.assertIn("dropped in turn [2, 4]", detail)

    def test_a_last_drop_living_other_than_1200_fails_after_a_recapture(self):
        for life in (1150, 1260):
            with self.subTest(life=life):
                ok, detail = self.run_wrong_face(70, life=life, recapture=(90, 115))
                self.assertFalse(ok, detail)

    def test_an_item_that_never_drops_fails(self):
        ok, detail = self.run_wrong_face(5000)
        self.assertFalse(ok, detail)


class TypedFluidPickTests(unittest.TestCase):
    """_lib.pick_fluid_typed: opens the identifier screen, types the search text, checks the first result by its tooltip, clicks it
    and reads the identifier back from the server."""

    IDENT = "hbmsntm:fluid_identifier_multi"

    class Ctx(FakeCtx):
        def __init__(self, tooltip, fluid=None, slot=1, typed=None):
            super().__init__()
            self.tooltip, self.fluid, self.slot = tooltip, fluid, slot
            self.typed = typed
            self.closed = 0
            self.selected = slot

        def stack(self):
            comps = {} if self.fluid is None else {"minecraft:custom_data": {"Fluid1": self.fluid}}
            return dict(Slot=self.slot, id=TypedFluidPickTests.IDENT, count=1, components=comps)

        def step(self, kind, **kw):
            self.steps.append((kind, kw))
            if kind == "i18n":
                return dict(texts={k: {"hbmfluid.peroxide": "Hydrogen Peroxide"}[k] for k in kw["keys"]})
            if kind == "inv":
                return dict(selected=self.selected, slots=[dict(slot=self.slot, item=TypedFluidPickTests.IDENT)])
            if kind == "type":
                text = kw["text"]
                return dict(typed=len(text) if self.typed is None else self.typed)
            if kind == "hud":
                return dict(gui_scaled_width=400, gui_scaled_height=240,
                            texts=[dict(text="tooltip: " + t) for t in self.tooltip] if self.hovered() else [])
            if kind == "close":
                self.closed += 1
            return dict()

        def hovered(self):
            return any(k == "hover" for k, _ in self.steps)

        def server(self, command=None, allow_error=False, client=None):
            self.server_commands.append(command)
            return dict(messages=["Player has the following entity data: [%s]" % self.snbt()], result=1)

        def snbt(self):
            e = self.stack()
            comps = ",".join('"%s":{Fluid1:%d}' % (k, v["Fluid1"]) for k, v in e["components"].items())
            return '{Slot:%db,id:"%s",count:1,components:{%s}}' % (self.slot, e["id"], comps)

    def pick(self, ctx):
        lib = load_scenario("_lib")
        return lib.pick_fluid_typed(ctx, "hbmfluid.peroxide", 35, [3.5, -52, 3.5], slot=1, fly=True)

    def test_the_pick_types_the_key_hovers_the_first_button_and_clicks_it(self):
        ctx = self.Ctx(["Hydrogen Peroxide", "Corrosive"], fluid=35)
        entry = self.pick(ctx)
        self.assertEqual(entry["components"]["minecraft:custom_data"]["Fluid1"], 35)
        kinds = [k for k, _ in ctx.steps]
        self.assertLess(kinds.index("screen"), kinds.index("type"))
        self.assertLess(kinds.index("type"), kinds.index("hover"))
        self.assertLess(kinds.index("hover"), kinds.index("click"))
        self.assertEqual([kw["text"] for k, kw in ctx.steps if k == "type"], ["hbmfluid.peroxide"])
        # the first button: 7 + 9 px right of the screen's left edge (400 - 176) / 2, 29 + 9 below its top (240 - 54) / 2
        click = [kw for k, kw in ctx.steps if k == "click"][0]
        self.assertEqual(click["at"], [112 + 16, 93 + 38])
        self.assertEqual(ctx.closed, 1)
        # the sneak is released again
        keys = [(kw["key"], kw["action"]) for k, kw in ctx.steps if k == "key"]
        self.assertIn(("key.keyboard.left.shift", "press"), keys)
        self.assertEqual(keys[-1], ("key.keyboard.left.shift", "release"))

    def test_another_fluid_first_is_refused_before_the_click(self):
        ctx = self.Ctx(["Liquid Hydrogen"], fluid=35)
        with self.assertRaises(RuntimeError) as caught:
            self.pick(ctx)
        self.assertIn("Liquid Hydrogen", str(caught.exception))
        self.assertFalse([1 for k, _ in ctx.steps if k == "click"])
        self.assertEqual(ctx.closed, 1)
        self.assertEqual([(kw["key"], kw["action"]) for k, kw in ctx.steps if k == "key"][-1], ("key.keyboard.left.shift", "release"))

    def test_no_result_is_refused(self):
        with self.assertRaises(RuntimeError):
            self.pick(self.Ctx([], fluid=35))

    def test_an_identifier_the_server_did_not_change_is_refused(self):
        with self.assertRaises(RuntimeError) as caught:
            self.pick(self.Ctx(["Hydrogen Peroxide"], fluid=None))
        self.assertIn("Fluid1 35", str(caught.exception))

    def test_a_short_typing_is_refused(self):
        with self.assertRaises(RuntimeError):
            self.pick(self.Ctx(["Hydrogen Peroxide"], fluid=35, typed=3))


class ZirnoxMeltActTests(unittest.TestCase):
    """The two-person world's `act zirnox-melt`: the rig of mp_meltdown for the executor client alone (the user's client has no executor)."""

    class Ctx:
        """a scripted dedicated server: the reactor melts in the 37th tick step after it is switched on"""

        def __init__(self, player, directory=None):
            self.player = player
            self.steps, self.rcons, self.servers = [], [], []
            self.time, self.stepped, self.on = 1000, 0, False
            self.run = type("R", (), {"dir": Path(directory)})()

        def shot_name(self, name):
            return name

        def step(self, kind, **kw):
            self.steps.append((kind, kw))
            if kind == "dump":
                return dict(blocks=[dict(pos=[40, -60, 38], block="hbmsntm:machine_zirnox", props={"type": "core"})])
            if kind == "hud":
                return dict(gui_left=10, gui_top=10)
            if kind == "track":
                return dict(entities=[dict(id=i, last=[40, -60, 38], max_step=0.5, reversals=1) for i in range(3)])
            if kind == "shot":
                return dict(path="shot.png")
            return dict()

        def rcon(self, *commands):
            self.rcons += commands
            out = []
            for c in commands:
                if c.startswith("execute if block"):
                    out.append("Test passed" if ("zirnox_destroyed" in c) == (self.stepped > 36) else "Test failed")
                elif "nbt={debtype:" in c:
                    out.append("Test passed, count: %d" % [20, 10, 10, 10, 20, 2][int(c.split("debtype:")[1].split("}")[0])])
                elif c.startswith("execute if entity"):
                    out.append("Test passed, count: 72")
                elif c.startswith("execute as"):
                    out.append("[40.5d, -59.0d, 38.5d]")
                else:
                    out.append("")
            return out

        def server(self, command=None, allow_error=False, client=None):
            self.servers.append(command)
            if command and command.startswith("tick step"):
                self.stepped += int(command.split()[2])
                self.time += int(command.split()[2])
            if command and command.startswith("data get block"):
                items = ",".join("{Slot:%db,id:\"hbmsntm:rod_zirnox\",count:1}" % i for i in range(24))
                heat = 99000 if self.stepped == 36 else 0
                return dict(messages=["has the following block data: {Items:[%s], isOn:1b, heat:%d, pressure:0}" % (items, heat)], game_time=self.time)
            return dict(messages=[], game_time=self.time)

    def ctx(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        return self.Ctx("acc_a", tmp.name)

    def args(self, **kw):
        base = dict(player="acc_a", fly=False)
        base.update(kw)
        return type("A", (), base)()

    def module(self):
        return load_scenario("_two_person_g32")

    def test_the_act_is_registered_and_the_fly_flag_parses(self):
        module = self.module()
        self.assertIn("zirnox-melt", module.ACTS)
        seen = []
        module.cmd_act = lambda args: seen.append((args.name, args.fly)) or 0
        self.assertEqual(module.main(["act", "zirnox-melt", "--run", "r"]), 0)
        self.assertEqual(module.main(["act", "zirnox-melt", "--fly", "--run", "r"]), 0)
        self.assertEqual(seen, [("zirnox-melt", False), ("zirnox-melt", True)])

    def test_the_melt_sends_steps_to_the_executor_client_only_and_leaves_the_world_frozen(self):
        module = self.module()
        ctx = self.ctx()
        out = module.act_zirnox_melt(ctx, {}, self.args())
        clients = {kw["client"] for kind, kw in ctx.steps if "client" in kw}
        self.assertEqual(clients, {"acc_a"})
        self.assertTrue(out["ok"], out)
        self.assertEqual((out["rods"], out["debris_total"], out["heat_after_36"]), (24, 72, 99000))
        self.assertEqual(ctx.servers.count("tick freeze"), 1)
        self.assertNotIn("tick unfreeze", ctx.servers)
        steps = [c for c in ctx.servers if c and c.startswith("tick step")]
        self.assertEqual(steps, ["tick step 36", "tick step 1"])
        self.assertTrue((ctx.run.dir / "zirnox.json").is_file())

    def test_a_melt_that_did_not_happen_exits_1_and_writes_no_zirnox_json(self):
        module = self.module()
        ctx = self.ctx()
        original = ctx.rcon

        def never_melts(*commands):
            return ["Test failed" if c.startswith("execute if block") and "zirnox_destroyed" in c else r
                    for c, r in zip(commands, original(*commands))]
        ctx.rcon = never_melts
        with self.assertRaises(SystemExit) as caught:
            module.act_zirnox_melt(ctx, {}, self.args())
        self.assertIsInstance(caught.exception.code, str)
        self.assertIn("zirnox.json is not written", caught.exception.code)
        self.assertFalse((ctx.run.dir / "zirnox.json").exists())

    def test_the_fly_phase_unfreezes_records_and_freezes_again(self):
        module = self.module()
        ctx = self.ctx()
        module.act_zirnox_melt(ctx, {}, self.args())
        ctx.servers.clear()
        out = module.act_zirnox_melt(ctx, {}, self.args(fly=True))
        self.assertEqual(ctx.servers, ["tick unfreeze", "tick freeze"])
        self.assertEqual((out["flight_max_step"], out["flight_reversals"], out["server_debris"], out["client_debris_at_rest"]), (0.5, 3, 1, 3))
        self.assertEqual(out["world"], "frozen")

    def test_the_fly_phase_needs_the_melt_first(self):
        module = self.module()
        with self.assertRaises(SystemExit):
            module.act_zirnox_melt(self.ctx(), {}, self.args(fly=True))



class EmptyHand(unittest.TestCase):
    """conveyor-cranes/survival.py clears the hand with the shared _lib.empty_hand, which reads the selected slot back (it had
    its own copy without the read-back)."""

    class InvCtx(FakeCtx):
        def __init__(self, held):
            super().__init__()
            self.held = held

        def step(self, kind, **kw):
            if kind == "inv":
                self.steps.append((kind, kw))
                return dict(selected=2, slots=[dict(slot=2, item=self.held)] if self.held else [])
            return super().step(kind, **kw)

    def setUp(self):
        self.lib = importlib.import_module("_lib")
        self.survival = load_scenario("conveyor-cranes/survival")

    def test_survival_calls_the_shared_helper(self):
        import ast
        tree = ast.parse((SCENARIOS / "conveyor-cranes" / "survival.py").read_text(encoding="utf-8"))
        self.assertFalse([n.name for n in ast.walk(tree) if isinstance(n, ast.FunctionDef) and n.name == "empty_hand"])
        calls = [n.func for n in ast.walk(tree) if isinstance(n, ast.Call)
                 and getattr(n.func, "attr", getattr(n.func, "id", None)) == "empty_hand"]
        self.assertEqual(len(calls), 2)
        self.assertTrue(all(isinstance(f, ast.Attribute) and isinstance(f.value, ast.Name) and f.value.id == "_lib" for f in calls))
        self.assertIs(self.survival._lib, self.lib)

    def test_the_shared_helper_reads_the_hand_back(self):
        from unittest import mock
        with mock.patch.object(self.lib, "inventory", lambda ctx: {0: dict(id="minecraft:stone"), 1: dict(id="minecraft:dirt")}):
            ctx = self.InvCtx(None)
            self.lib.empty_hand(ctx)
            self.assertIn(("key", dict(key="key.keyboard.3", action="tap", after=2)), ctx.steps)
            self.assertEqual(ctx.steps[-1][0], "inv")
            with self.assertRaises(RuntimeError):
                self.lib.empty_hand(self.InvCtx("minecraft:stone"))


if __name__ == "__main__":
    unittest.main()
