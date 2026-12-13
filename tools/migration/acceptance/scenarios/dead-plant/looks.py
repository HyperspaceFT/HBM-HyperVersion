"""Hemp, the tall hemp and the five dead plants: their sprites, which of them the client colours with the foliage colour, and a
picture of the row.

Expected (original 1.7.10 / NEO): the hemp (plant_hemp) and both halves of the tall plant (plant_tall_weed_lower / _upper) are drawn
as crossed quads coloured with the biome's foliage colour, the colour oak leaves take in the same place (original BlockHemp /
BlockTallPlant colorMultiplier; NEO models tinted_cross, NuclearTechModClient.java:653-659); the five dead plants (subtype 0-4:
generic, grass, flower, bigflower, fern) are plain crossed quads with their own textures and no colour (original BlockDeadPlant; NEO
DeadPlantBlock.java:29-45, blockstates/plant_dead.json, models cross). Random ticks are off so nothing grows while the picture is taken.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='dead-plant.looks',
    feature='dead-plant',
    features=['dead-plant', 'hemp-plant'],
    title='Hemp, tall hemp and the five dead plants: sprites, foliage tint (oak leaves as control), picture',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 4000, 0
DEAD = ['generic', 'grass', 'flower', 'bigflower', 'fern']
# (x offset, block state, expected sprites, tinted)
ROW = ([(0, H + 'plant_hemp', [H + 'block/plant_hemp'], True),
        (2, H + 'plant_tall[half=lower]', [H + 'block/plant_tall_weed_lower'], True)]
       + [(4 + 2 * i, H + 'plant_dead[subtype=%d]' % i, [H + 'block/plant_dead_' + n], False) for i, n in enumerate(DEAD)])


def expectations():
    return [dict(id='hemp-plant.tint', text='hemp, the tall plant\'s lower and upper half: crossed quads of their own sprites, every quad tinted with the same '
                 'colour as an oak leaves block beside them (the foliage colour)', source='original BlockHemp colorMultiplier; NEO NuclearTechModClient.java:653-659'),
            dict(id='dead-plant.sprites', text='the five dead plants (subtype 0-4) draw plant_dead_generic, _grass, _flower, _bigflower, _fern, with no tint',
                 source='original BlockDeadPlant; NEO DeadPlantBlock.java:29-45, blockstates/plant_dead.json'),
            dict(id='dead-plant.row-look', text='picture of the row on grass from the front: hemp, the two-block tall hemp, then the five dead plants (generic, grass, '
                 'flower, big flower, fern) in the yellow-olive of the original\'s dead plant textures, next to the green hemp; the oak leaves at the far left '
                 'are the tinted control', source='original textures/blocks/plant_dead_*.png, plant_hemp.png')]


def quads(entry):
    return [q for f in entry['faces'].values() for q in f]


def run(ctx):
    _lib.setup_world(ctx)
    ctx.step('cmd', command='gamerule randomTickSpeed 0')
    _lib.go_near(ctx, X0 + 8, G, Z0)
    ctx.server('fill %d %d %d %d %d %d minecraft:grass_block' % (X0 - 3, G - 1, Z0 - 1, X0 + 15, G - 1, Z0 + 1), allow_error=True)
    for dx, state, _, _ in ROW:
        ctx.step('cmd', command='setblock %d %d %d %s' % (X0 + dx, G, Z0, state))
    ctx.step('cmd', command='setblock %d %d %d %splant_tall[half=upper]' % (X0 + 2, G + 1, Z0, H))
    ctx.step('cmd', command='setblock %d %d %d minecraft:oak_leaves[persistent=true]' % (X0 - 2, G, Z0))
    _lib.placed(ctx)
    d = _lib.faces_by_pos(ctx.step('dump', **{'from': [X0 - 2, G, Z0], 'to': [X0 + 14, G + 1, Z0], 'faces': True}))
    leaf = sorted({q.get('tint') for q in quads(d[(X0 - 2, G, Z0)])} - {None})
    got, bad = {}, []
    cells = [(X0 + dx, G, Z0, state, sprites, tinted) for dx, state, sprites, tinted in ROW]
    cells.insert(2, (X0 + 2, G + 1, Z0, H + 'plant_tall[half=upper]', [H + 'block/plant_tall_weed_upper'], True))
    for x, y, z, state, sprites, tinted in cells:
        e = d.get((x, y, z))
        qs = quads(e) if e else []
        sp = sorted({q['sprite'] for q in qs})
        tints = sorted({q.get('tint') for q in qs}, key=str)
        got[state] = (sp, tints)
        want_t = leaf if tinted else [None]
        if not qs or sp != sprites or tints != want_t:
            bad.append(state)
    tinted_ok = [s for s in bad if 'dead' not in s]
    dead_bad = [s for s in bad if 'dead' in s]
    ctx.check('hemp-plant.tint', bool(leaf) and not tinted_ok, 'oak leaves tint %s; %s' % (leaf, {k: v for k, v in got.items() if 'dead' not in k}))
    ctx.check('dead-plant.sprites', not dead_bad, '%s' % {k: v for k, v in got.items() if 'dead' in k})
    # 8 blocks back so the whole row, oak leaves (X0-2) to the last dead plant (X0+14), is in the frame
    ctx.step('view', pos=[X0 + 6.0, G + 1.5, Z0 + 8.5], look_at=[X0 + 6.0, G + 0.6, Z0 + 0.5], fly=True, hide_gui=True)
    ctx.step('settle', **{'from': [X0 - 2, G - 1, Z0 - 1], 'to': [X0 + 15, G + 2, Z0 + 1], 'ticks': 5})
    ctx.review('dead-plant.row-look', 'the row from 8 blocks south, oak leaves at the far left', [_v11i.shot(ctx, 'plants-row')])
    ctx.step('cmd', command='gamerule randomTickSpeed 3')
