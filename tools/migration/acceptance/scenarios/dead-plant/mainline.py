"""The dead plant's whole line: hemp and tall hemp set on dead dirt, on oily dirt and (as the control) on grass, a short stretch of fast
random ticks, then the dead plants broken by a bare hand in survival.

Three rows 4 blocks apart, each with three hemp and three tall hemp plants (both halves), the soil under them replaced by command
(预写). Random ticks run at 3000 for 100 ticks with the world running, then go back to 3 and the world is frozen for the readings.

Expected (original 1.7.10 / NEO):
- hemp on dead or oily dirt turns into the generic dead plant (subtype 0) when it would grow: the growth roll (air above, 33 %, then
  one in three) runs on a random tick, and on those soils it sets the dead plant instead of the tall plant (original
  BlockNTMFlower.java:121-133,150-188; NEO HempBlock.java:51-81).
- the tall hemp's lower half on dead or oily dirt turns into the dead big flower (subtype 3) on its random tick, and the upper half
  does not stay (original BlockTallPlant.java:201-216; NEO TallPlantBlock.java:136-142).
- the control on grass: no dead plant; the hemp grows into tall hemp (both halves) and the tall hemp stays tall hemp.
- a dead plant broken by a bare hand in survival drops nothing (original BlockDeadPlant.getItemDropped returns null,
  BlockDeadPlant.java:82-84; NEO DeadPlantBlock has no loot table, so it drops nothing).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='dead-plant.mainline',
    feature='dead-plant',
    features=['dead-plant', 'hemp-plant'],
    title='Dead plant line: hemp and tall hemp on dead dirt, oily dirt and grass under fast random ticks, then broken by hand',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 4400, 0
SOILS = [('dead', H + 'dirt_dead'), ('oily', H + 'dirt_oily'), ('grass', 'minecraft:grass_block')]
HEMP_X = [0, 2, 4]          # hemp at these x offsets, tall hemp at +8
TALL_X = [8, 10, 12]
TICKS = 100
D = 'dead-plant.'


def expectations():
    return [dict(id=D + 'line-hemp', text='after %d ticks of random ticks at 3000: each of the three hemp plants on dead dirt and on oily dirt is a generic dead '
                 'plant (subtype 0)' % TICKS, source='original BlockNTMFlower.java:121-133,150-188; NEO HempBlock.java:51-81'),
            dict(id=D + 'line-tall', text='each of the three tall hemp plants on dead dirt and on oily dirt is a dead big flower (subtype 3) in the lower cell, '
                 'and the upper cell no longer holds tall hemp', source='original BlockTallPlant.java:201-216; NEO TallPlantBlock.java:136-142'),
            dict(id=D + 'line-control', text='on grass: no dead plant; at least one hemp grew into tall hemp (both halves), the rest are still hemp, and the '
                 'three tall hemp plants are still tall hemp', source='original BlockNTMFlower.java:178-188; NEO HempBlock.java:72-81'),
            dict(id=D + 'line-hand', text='a generic dead plant and a dead big flower broken by a bare hand in survival: each cell is air and no item lies '
                 'within 4 blocks, and the inventory gained nothing', source='original BlockDeadPlant.java:82-84; NEO DeadPlantBlock (no loot table)')]


def cell(ctx, pos):
    d = ctx.step('dump', **{'from': list(pos), 'to': list(pos)})['blocks']
    return (d[0]['block'], d[0]['props']) if d else ('minecraft:air', {})


def run(ctx):
    _lib.setup_world(ctx)
    _lib.go_near(ctx, X0 + 6, G, Z0 + 4)
    ctx.step('wait', ticks=40)
    for i, (_, soil) in enumerate(SOILS):
        z = Z0 + 4 * i
        for dx in HEMP_X + TALL_X:
            ctx.server('setblock %d %d %d %s' % (X0 + dx, G - 1, z, soil), allow_error=True)   # grass is already grass: the command reports no change
        for dx in HEMP_X:
            ctx.server('setblock %d %d %d %splant_hemp' % (X0 + dx, G, z, H))
        for dx in TALL_X:
            ctx.server('setblock %d %d %d %splant_tall[half=lower]' % (X0 + dx, G, z, H))
            ctx.server('setblock %d %d %d %splant_tall[half=upper]' % (X0 + dx, G + 1, z, H))
    before = {(name, dx): cell(ctx, (X0 + dx, G, Z0 + 4 * i)) for i, (name, _) in enumerate(SOILS) for dx in HEMP_X + TALL_X}
    ctx.step('cmd', command='gamerule randomTickSpeed 3000')
    ctx.step('cmd', command='tick unfreeze')
    g0 = ctx.server()['game_time']
    for _ in range(200):
        ctx.step('wait', ticks=5)
        if ctx.server()['game_time'] >= g0 + TICKS:
            break
    ctx.step('cmd', command='gamerule randomTickSpeed 3')
    ctx.server('tick freeze')
    g1 = ctx.server()['game_time']
    after = {}
    for i, (name, _) in enumerate(SOILS):
        z = Z0 + 4 * i
        for dx in HEMP_X + TALL_X:
            after[(name, dx)] = (cell(ctx, (X0 + dx, G, z)), cell(ctx, (X0 + dx, G + 1, z)))

    def dead(c, sub):
        return c[0] == H + 'plant_dead' and str(c[1].get('subtype')) == str(sub)

    hemp_bad = {k: v for k, v in after.items() if k[0] != 'grass' and k[1] in HEMP_X and not dead(v[0], 0)}
    ctx.check(D + 'line-hemp', not hemp_bad, '%d ticks ran (game time %s -> %s); hemp on dead and oily dirt not a generic dead plant: %s; all of them: %s'
              % (g1 - g0, g0, g1, hemp_bad or 'none', {k: v[0] for k, v in after.items() if k[0] != 'grass' and k[1] in HEMP_X}))
    tall_bad = {k: v for k, v in after.items() if k[0] != 'grass' and k[1] in TALL_X and (not dead(v[0], 3) or v[1][0] == H + 'plant_tall')}
    ctx.check(D + 'line-tall', not tall_bad, 'tall hemp on dead and oily dirt (lower cell, upper cell) not a dead big flower with no tall hemp above: %s; '
              'all of them: %s' % (tall_bad or 'none', {k: v for k, v in after.items() if k[0] != 'grass' and k[1] in TALL_X}))
    grass = {k: v for k, v in after.items() if k[0] == 'grass'}
    grown = [k for k in grass if k[1] in HEMP_X and grass[k][0][0] == H + 'plant_tall' and grass[k][1][0] == H + 'plant_tall']
    still = [k for k in grass if k[1] in HEMP_X and grass[k][0][0] == H + 'plant_hemp']
    tall_kept = [k for k in grass if k[1] in TALL_X and grass[k][0][0] == H + 'plant_tall' and grass[k][1][0] == H + 'plant_tall']
    no_dead = not any(v[0][0] == H + 'plant_dead' for v in grass.values())
    ctx.check(D + 'line-control', no_dead and grown and len(grown) + len(still) == 3 and len(tall_kept) == 3,
              'on grass: hemp grown to tall hemp %s, still hemp %s, tall hemp kept %s, any dead plant %s; before the ticks %s'
              % (grown, still, tall_kept, not no_dead, {k: v for k, v in before.items() if k[0] == 'grass'}))

    # break one dead plant of each kind by hand, in survival, on the dead dirt row
    targets = [(X0 + HEMP_X[0], G, Z0), (X0 + TALL_X[0], G, Z0)]
    ctx.server('clear @p', allow_error=True)
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
    ctx.step('cmd', command='gamemode survival')
    ctx.step('cmd', command='tick unfreeze')
    broken = []
    for pos in targets:
        was = cell(ctx, pos)
        gained, gone, left = _lib.mine(ctx, pos, hold_ticks=10)
        broken.append(dict(pos=pos, was=was, gone=gone, items_left=left, gained=gained))
    ctx.step('cmd', command='gamemode creative')
    ok = all(b['was'][0] == H + 'plant_dead' and b['gone'] and not b['items_left'] and not any(v > 0 for v in b['gained'].values()) for b in broken)
    ctx.check(D + 'line-hand', ok, 'broken by hand in survival: %s' % broken)
