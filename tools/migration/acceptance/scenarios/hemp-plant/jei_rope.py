"""The rope (plant_item_rope) and its hemp recipes are findable in the running client: the parts tab lists the rope and the hemp, JEI finds the
rope by its name, and JEI's recipe lookup shows the three recipes that carry the new ids.

Expected (original 1.7.10 / NEO): CraftingManager.java:202-204 crafts rope from hemp (and string from hemp); NEO registers the item as
plant_item_rope (NtmItems.java:455), lists it and the hemp plant in the parts tab (NtmCreativeTabs.java:354-355) and has the recipes
plant_item_rope_from_plant_hemp, plant_item_rope_from_string and string_from_plant_hemp. Read from the client:
- the item registry holds plant_item_rope and the parts tab lists it and plant_hemp;
- JEI, filtered by the rope's own name, shows plant_item_rope;
- JEI's recipe lookup for the rope as the result shows plant_item_rope_from_plant_hemp and plant_item_rope_from_string, and the lookup for string as the result shows string_from_plant_hemp.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='hemp-plant.jei_rope',
    feature='hemp-plant',
    title='The rope and the hemp recipes: creative tab, JEI search and JEI recipe ids',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = _lib.H
ROPE = H + 'plant_item_rope'
HEMP = H + 'plant_hemp'
ROPE_RECIPES = (H + 'plant_item_rope_from_plant_hemp', H + 'plant_item_rope_from_string')
STRING_RECIPE = H + 'string_from_plant_hemp'


def expectations():
    return [dict(id='hemp-plant.rope-jei-creative',
                 text='the registry holds plant_item_rope, the parts tab lists the rope and the hemp, JEI finds the rope by its name, and its recipe lookup shows '
                      'plant_item_rope_from_plant_hemp and plant_item_rope_from_string for the rope and string_from_plant_hemp for string',
                 source='original CraftingManager.java:202-204; NEO NtmItems.java:455, NtmCreativeTabs.java:354-355')]


def run(ctx):
    eid = 'hemp-plant.rope-jei-creative'
    _lib.setup_world(ctx, freeze=False)
    items = {i['item']: i['name'] for i in ctx.step('items', namespace='hbmsntm')['items']}
    parts = [i.split('{')[0] for i in ctx.step('tab', tab=H + 'parts')['items']]
    name = items.get(ROPE)
    found = [s.get('item') for s in ctx.step('jei', action='search', text=name)['found']] if name else []
    ctx.step('jei', action='search', text='')
    rope = [c['id'] for c in ctx.step('jei', action='lookup', item=ROPE, role='output').get('crafting', [])]
    string = [c['id'] for c in ctx.step('jei', action='lookup', item='minecraft:string', role='output').get('crafting', [])]
    ok = (name is not None and ROPE in parts and HEMP in parts and ROPE in found and all(r in rope for r in ROPE_RECIPES) and STRING_RECIPE in string)
    ctx.check(eid, ok, 'rope registered %s (name "%s"), in the parts tab %s, hemp in it %s; JEI "%s" finds the rope %s; recipes for the rope %s; recipes for string %s' % (
        ROPE in items, name, ROPE in parts, HEMP in parts, name, ROPE in found, rope, [s for s in string if s.startswith(H)]))
