"""The seven drink cans whose textures the original replaced: the baked item model of each picks its own texture, and a picture of
the hotbar holding them.

Expected (original 1.7.10 / NEO): the original's textures/items/can_bepis, can_breen, can_creature, can_empty, can_luna, can_mrsugar and
can_mug were redrawn; NEO keeps one drink item with a meta value per DrinkType (DrinkItem.java:38-47) and an override model per value,
the seven cans being meta 0 (empty can), 2 (creature), 4 (Mr. Sugar), 6 (Luna), 7 (Bepis), 8 (Breen) and 9 (mug), drawn from
textures/item/drink.<name>.png (models/item/drink_<meta>.json). Whether the pixels are the redrawn ones is for the eyes.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='drinks.can_textures',
    feature='drinks',
    title='Drink cans: each of the seven redrawn cans draws its own texture; hotbar picture',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
# (meta, texture name) in DrinkType order (DrinkItem.java:38-47)
CANS = [(0, 'can_empty'), (2, 'creature'), (4, 'mrsugar'), (6, 'luna'), (7, 'bepis'), (8, 'breen'), (9, 'mug')]


def can(meta):
    return H + 'drink[hbmsntm:meta=%d]' % meta


def expectations():
    return [dict(id='drinks.can-models', text='the baked model of each of the seven cans (meta 0, 2, 4, 6, 7, 8, 9) draws exactly its own texture '
                 'hbmsntm:item/drink.<name> (empty can, creature, Mr. Sugar, Luna, Bepis, Breen, mug)',
                 source='original textures/items/can_*.png; NEO DrinkItem.java:38-47, models/item/drink_<meta>.json'),
            dict(id='drinks.can-look', text='hotbar slots 1-7 hold the seven cans in the order empty, creature, Mr. Sugar, Luna, Bepis, Breen, mug: '
                 'each shows the original\'s redrawn can (compare with the original\'s textures/items/can_*.png)',
                 source='original textures/items/can_bepis.png and the six others')]


def run(ctx):
    _lib.setup_world(ctx)
    got = {}
    for meta, name in CANS:
        got[meta] = sorted(set(ctx.step('itemmodel', item=can(meta))['sprites']))
    want = {meta: [H + 'item/drink.' + name] for meta, name in CANS}
    ctx.check('drinks.can-models', got == want, 'sprites by meta %s (want %s)' % (got, want))
    for i, (meta, _) in enumerate(CANS):
        ctx.step('cmd', command='item replace entity @s hotbar.%d with %s 1' % (i, can(meta)))
    ctx.step('cmd', command='item replace entity @s hotbar.7 with minecraft:air')
    ctx.step('cmd', command='item replace entity @s hotbar.8 with minecraft:air')
    ctx.step('view', pos=[0.5, G + 30, 0.5], pitch=-90.0, yaw=0.0, fly=True, hide_gui=False)
    ctx.step('wait', ticks=4)
    pic = ctx.step('shot', file=ctx.shot_name('cans-hotbar'))['image']['file']
    ctx.review('drinks.can-look', 'the hotbar at the bottom, against the sky: slots 1-7 empty can, creature, Mr. Sugar, Luna, Bepis, Breen, mug', [pic])
