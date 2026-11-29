"""The bomb caller in the creative tab and JEI: three callers, the atomic one has its crafting recipe.

Expected (original 1.7.10 / NEO): ItemBombCaller.java:78-84 lists metas 0-4 and :88-90 gives meta 4 (the atomic bomb) the enchantment glint; NEO has no
bomber for the poison gas and agent orange callers, so its list is 0, 1 and 4 (ConsumableRecipes.java:33-36 crafts meta 4 as hbmsntm:bomb_caller_atomic,
hbmsntm:bomb_caller_carpet makes meta 0). Read from the client:
- the consumable tab lists exactly three bomb callers, each with its own meta component;
- JEI's recipe lookup for the bomb caller as the result shows hbmsntm:bomb_caller_atomic and hbmsntm:bomb_caller_carpet;
- the atomic caller's glint is not a reading of the executor: a picture of the three callers side by side in the inventory shows it (the check says so).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='recipe-completion.jei_bomb_caller',
    feature='recipe-completion',
    title='The bomb caller: three callers in the creative tab, the atomic recipe in JEI',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = _lib.H
CALLER = H + 'bomb_caller'
TAB = H + 'consumable'
# the callers are told apart by their meta component, and JEI's focus is the stack with it: the carpet caller is meta 0, the atomic one meta 4
RECIPES = ((0, H + 'bomb_caller_carpet'), (4, H + 'bomb_caller_atomic'))


def expectations():
    return [dict(id='recipe-completion.bomb-caller-jei-creative',
                 text='the consumable tab lists three bomb callers with three different metas, and JEI shows bomb_caller_atomic and bomb_caller_carpet as the recipes of the bomb caller',
                 source='original ItemBombCaller.java:78-90; NEO ConsumableRecipes.java:33-36, NtmCreativeTabs.java:1393')]


def run(ctx):
    eid = 'recipe-completion.bomb-caller-jei-creative'
    _lib.setup_world(ctx, freeze=False)
    entries = [i for i in ctx.step('tab', tab=TAB)['items'] if i.split('{')[0] == CALLER]
    ids = {meta: [c['id'] for c in ctx.step('jei', action='lookup', item='%s[%smeta=%d]' % (CALLER, H, meta), role='output').get('crafting', [])] for meta, _ in RECIPES}
    ok = len(entries) == 3 and len(set(entries)) == 3 and all(r in ids[meta] for meta, r in RECIPES)
    ctx.check(eid, ok, 'the consumable tab lists %d bomb callers %s; JEI recipes of the caller with meta 0 %s, with meta 4 %s (the glint of the atomic caller is for the eyes: the picture of the tab)' % (
        len(entries), entries, ids[0], ids[4]))
