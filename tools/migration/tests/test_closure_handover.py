"""Tests of the forward entries of the stage hand-over lists (closure.mainline's stage_start_items) and of earliest_stage with
the anvil an anvil recipe is done on (its `tool`): a dependency whose only recipe needs a better anvil than the stage has is
not handed out before that anvil exists, while a free source still is and obtainability does not change.

No game runs here: the closure is driven by a scripted minimal data set.
"""
import importlib
import json
import sys
import tempfile
import unittest
from pathlib import Path


ACCEPTANCE = Path(__file__).resolve().parents[1] / "acceptance"
sys.path.insert(0, str(ACCEPTANCE))
closure = importlib.import_module("closure")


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


def stack(item, meta=0, count=1):
    return dict(id=item, meta=meta, count=count)


def any_of(item):
    """An input of any variant: the checkpoint of the plain item stands for it (an exact variant-0 input is its own item)."""
    return stack(item, closure.WILDCARD)


IRON = {"item": "minecraft:iron_ingot"}


class AnvilTierHandOverTests(unittest.TestCase):
    """Stage 1: the iron ingot item and the iron anvil; stage 2: the alloy (tier 1 anvil), the steel anvil's own user and the
    consumers; stage 3: items made on the anvils, one of them on a tier-2 anvil only. The steel anvil (anvil@2) comes from
    the alloy, so it exists from stage 2 on."""

    @classmethod
    def setUpClass(cls):
        files = {"hbmsntm/recipe/ingot.json": (crafted("hbmsntm:ingot_c", IRON), "r1"),
                 "hbmsntm/recipe/anvil.json": (crafted("hbmsntm:anvil", IRON, 0), "r2"),
                 "hbmsntm/recipe/use_steel.json": (crafted("hbmsntm:uses_steel_item", {"item": "hbmsntm:steel_made"}), "r3"),
                 "hbmsntm/recipe/use_iron.json": (crafted("hbmsntm:uses_iron_item", {"item": "hbmsntm:iron_made"}), "r4"),
                 "hbmsntm/recipe/use_free.json": (crafted("hbmsntm:uses_free", {"item": "hbmsntm:fluorite"}), "r5"),
                 "hbmsntm/loot_table/chests/box.json": (
                     {"pools": [{"entries": [{"type": "minecraft:item", "name": "hbmsntm:fluorite"}]}]}, "l")}
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        anvil = Path(tmp.name) / "anvil.json"
        anvil.write_text(json.dumps({
            "construction": [
                {"inputs": [[any_of("hbmsntm:ingot_c")]], "outputs": [stack("hbmsntm:alloy")], "tier_lower": 1, "tier_upper": -1},
                # early inputs, but only a steel anvil (tier 2) can do it
                {"inputs": [[any_of("hbmsntm:ingot_c")]], "outputs": [stack("hbmsntm:steel_made")], "tier_lower": 2, "tier_upper": -1},
                # early inputs and the iron anvil does it
                {"inputs": [[any_of("hbmsntm:ingot_c")]], "outputs": [stack("hbmsntm:iron_made")], "tier_lower": 1, "tier_upper": -1}],
            "smithing": [
                {"inputs": [[any_of("hbmsntm:anvil")], [any_of("hbmsntm:alloy")]], "outputs": [stack("hbmsntm:anvil", 2)],
                 "tier_lower": 1}]}), encoding="utf-8")
        cls.targets = ["hbmsntm:ingot_c", "hbmsntm:anvil", "hbmsntm:alloy", "hbmsntm:uses_steel_item", "hbmsntm:uses_iron_item",
                       "hbmsntm:uses_free", "hbmsntm:steel_made", "hbmsntm:iron_made", "hbmsntm:fluorite"]
        cls.result = closure.closure(cls.targets, None, anvil, data=FakeData(files), defaults={})
        cls.stages = {"1": dict(title="one", ids=["hbmsntm:ingot_c", "hbmsntm:anvil"]),
                      "2": dict(title="two", ids=["hbmsntm:alloy", "hbmsntm:uses_steel_item", "hbmsntm:uses_iron_item",
                                                  "hbmsntm:uses_free"]),
                      "3": dict(title="three", ids=["hbmsntm:steel_made", "hbmsntm:iron_made", "hbmsntm:fluorite"])}
        cls.mainline = closure.mainline(cls.result, cls.stages, {})
        cls.lists = {n: {e["item"]: e for e in entries} for n, entries in cls.mainline["stage_start_items"].items()}
        cls.checkpoints = {i: int(n) for n, g in cls.stages.items() for i in g["ids"]}

    def test_the_fixture_is_fully_obtainable(self):
        self.assertEqual(self.mainline["counts"], {"obtainable": 9, "gap": 0, "outside": 0})
        self.assertTrue(all(t["obtainable"] for t in self.result["targets"]))

    def test_the_steel_anvil_is_a_tool_of_the_recipe_but_no_source_gate(self):
        tool = next(r["tool"] for r in self.result["_recipes"] if "hbmsntm:steel_made" in r["outputs"])
        self.assertIn("hbmsntm:anvil@2", tool)
        self.assertNotIn("hbmsntm:anvil@0", tool)

    def test_an_item_that_needs_a_steel_anvil_is_as_early_as_that_anvil(self):
        after = closure.earliest_stage(self.result, self.checkpoints)
        # its inputs are stage 1, the steel anvil (smithing from the stage-2 alloy) is stage 2
        self.assertEqual(after["hbmsntm:anvil@2"], 2)
        self.assertEqual(after["hbmsntm:steel_made"], 2)
        self.assertEqual(self.mainline["items"]["hbmsntm:steel_made"]["needs_stage"], 2)
        # a tier-1 recipe is done on the iron anvil, which is early
        self.assertEqual(after["hbmsntm:iron_made"], 1)

    def test_it_is_not_handed_out_from_a_stage_before_the_anvil_exists(self):
        self.assertNotIn("hbmsntm:steel_made", self.lists["2"])
        self.assertNotIn("hbmsntm:steel_made", self.lists["1"])

    def test_an_item_the_iron_anvil_makes_is_still_handed_out_early(self):
        self.assertEqual(self.lists["2"]["hbmsntm:iron_made"], dict(item="hbmsntm:iron_made", from_stage=1, stage=3))

    def test_a_free_source_is_still_handed_out_early(self):
        self.assertEqual(self.lists["2"]["hbmsntm:fluorite"], dict(item="hbmsntm:fluorite", from_stage=1, stage=3))

    def test_the_stage_of_an_unlisted_item_follows_its_anvil(self):
        stages = {"1": self.stages["1"], "2": dict(title="two", ids=["hbmsntm:alloy"]),
                  "3": dict(title="three", ids=["hbmsntm:uses_steel_item", "hbmsntm:uses_iron_item", "hbmsntm:uses_free"])}
        m = closure.mainline(self.result, stages, {})
        self.assertEqual(m["items"]["hbmsntm:steel_made"]["stage"], 2)
        self.assertEqual(m["items"]["hbmsntm:iron_made"]["stage"], 1)

    def test_no_known_anvil_leaves_the_recipe_as_early_as_its_inputs(self):
        with tempfile.TemporaryDirectory() as folder:
            anvil = Path(folder) / "anvil.json"
            anvil.write_text(json.dumps({"construction": [
                {"inputs": [[any_of("hbmsntm:ingot_c")]], "outputs": [stack("hbmsntm:x")], "tier_lower": 2, "tier_upper": -1}],
                "smithing": []}), encoding="utf-8")
            files = {"hbmsntm/recipe/ingot.json": (crafted("hbmsntm:ingot_c", IRON), "r1")}
            result = closure.closure(["hbmsntm:ingot_c", "hbmsntm:x"], None, anvil, data=FakeData(files), defaults={})
        self.assertTrue(all(t["obtainable"] for t in result["targets"]))
        self.assertEqual(closure.earliest_stage(result, {"hbmsntm:ingot_c": 1})["hbmsntm:x"], 1)


if __name__ == "__main__":
    unittest.main()
