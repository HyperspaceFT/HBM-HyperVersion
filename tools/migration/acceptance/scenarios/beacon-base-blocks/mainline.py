"""A new storage block from crafting to a beacon base and back: 81 cobalt ingots crafted into 9 cobalt blocks at a crafting table, the
blocks placed by hand as a 3 x 3 layer under a beacon placed by hand, the beacon's level read after its base check, then one block
crafted back into 9 ingots; and JEI's crucible, casting and shredder pages of the new blocks.

Expected (original 1.7.10 / NEO): the storage block rows (9 ingots to a block, a block to 9 ingots; original CraftingManager
addRecipeAuto of the block_* entries; NEO NtmRecipeProvider storage rows), the cobalt block a beacon base (original ModBlocks
block_cobalt makeBeaconable; NEO beacon_base_blocks); a beacon over one full 3 x 3 layer has level 1 after its base check, which the
1.21.1 beacon runs every 80 ticks (BeaconBlockEntity.tick). JEI: the crucible melts the cobalt, boron, zirconium and starmetal blocks and
casts them in the block mold, while the fluorite, red phosphorus, polymer, bakelite and rubber blocks have no casting rows (the casting
table lists meltable materials only; original NEI casting handler; NEO MoldItem.castingRows); the shredder turns the cobalt block into 9
cobalt powder and the fluorite block into 4 fluorite (original ShredderRecipes; NEO V11H shredder rows).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='beacon-base-blocks.mainline',
    feature='beacon-base-blocks',
    features=['beacon-base-blocks', 'material-system', 'shredder'],
    title='Cobalt blocks crafted, laid as a beacon base by hand (level 1) and crafted back; JEI crucible, casting and shredder rows of the new blocks',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 6800, 0
INGOT, BLOCK = H + 'ingot_cobalt', H + 'block_cobalt'
MELT = ['block_cobalt', 'block_boron', 'block_zirconium', 'block_starmetal']
NO_CAST = ['block_fluorite', 'block_red_phosphorus', 'block_polymer', 'block_bakelite', 'block_rubber']
B = 'beacon-base-blocks.'


def expectations():
    return [dict(id=B + 'craft-cycle', text='at a crafting table 81 cobalt ingots make 9 cobalt blocks (no ingot left), and one block crafted back gives 9 ingots',
                 source='original CraftingManager (storage blocks); NEO NtmRecipeProvider storage rows'),
            dict(id=B + 'beacon-level', text='the 9 blocks placed by hand as one 3 x 3 layer and a beacon placed by hand on its middle: the beacon\'s Levels is 1 '
                 'after 100 ticks (one base check at least), with open sky above', source='original makeBeaconable; NEO beacon_base_blocks; BeaconBlockEntity.tick'),
            dict(id='material-system.jei-new-blocks', text='JEI: each of %s is an input of the crucible smelting category and an output of the casting category; '
                 'none of %s is an output of the casting category' % (MELT, NO_CAST), source='original NEI crucible/casting handlers; NEO MoldItem.castingRows'),
            dict(id='shredder.jei-new-blocks', text='JEI: the cobalt block and the fluorite block are inputs of the shredder category',
                 source='original ShredderRecipes; NEO ShredderRecipes (1.1 rows)'),
            dict(id=B + 'beacon-look', text='picture of the cobalt base and the beacon with its beam', source='original makeBeaconable')]


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    cats = {}
    bad_m, bad_s = [], []
    for b in MELT + NO_CAST:
        smelt = (ctx.step('jei', action='lookup', item=H + b, role='input').get('categories') or {})
        cast = (ctx.step('jei', action='lookup', item=H + b, role='output').get('categories') or {})
        cats[b] = dict(smelting=smelt.get(H + 'crucible_smelting', 0), casting=cast.get(H + 'crucible_casting', 0), shredder=smelt.get(H + 'shredder', 0))
        if b in MELT and (not cats[b]['smelting'] or not cats[b]['casting']):
            bad_m.append(b)
        if b in NO_CAST and cats[b]['casting']:
            bad_m.append(b)
    ctx.check('material-system.jei-new-blocks', not bad_m, 'per block (smelting inputs, casting outputs, shredder inputs) %s; wrong %s' % (cats, bad_m or 'none'))
    ctx.check('shredder.jei-new-blocks', cats['block_cobalt']['shredder'] >= 1 and cats['block_fluorite']['shredder'] >= 1,
              'shredder recipes as input: cobalt block %d, fluorite block %d' % (cats['block_cobalt']['shredder'], cats['block_fluorite']['shredder']))

    _lib.go_near(ctx, X0, G, Z0)
    ctx.server('clear @p', allow_error=True)
    ctx.step('cmd', command='give @s %s 54' % INGOT)
    table = (X0 - 4, G, Z0)
    ctx.step('cmd', command='setblock %d %d %d minecraft:crafting_table' % table)
    _lib.open_gui(ctx, table, 'south', [table[0] + 0.5, G, table[2] + 2.5], 'CraftingScreen')
    # 81 ingots in two gifts of 54 and 27, so that each round's ingots lie in one stack
    _lib.craft(ctx, ['XXX', 'XXX', 'XXX'], dict(X=INGOT), times=6)
    ctx.step('cmd', command='give @s %s 27' % INGOT)
    _lib.craft(ctx, ['XXX', 'XXX', 'XXX'], dict(X=INGOT), times=3)
    ctx.step('close', allow_fail=True)
    made = _lib.count(ctx, BLOCK)
    ingots_left = _lib.count(ctx, INGOT)
    # the base by hand: 9 blocks on the ground, then the beacon on the middle
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            _lib.place(ctx, BLOCK, (X0 + dx, G - 1, Z0 + dz), 'up', [X0 + dx + 0.5, G + 1, Z0 + dz + 2.5])
    ctx.step('cmd', command='give @s minecraft:beacon 1')
    _lib.place(ctx, 'minecraft:beacon', (X0, G, Z0), 'up', [X0 + 0.5, G + 2, Z0 + 2.5])
    base = all(_lib.is_block(ctx, (X0 + dx, G, Z0 + dz), BLOCK) for dx in (-1, 0, 1) for dz in (-1, 0, 1))
    beacon = _lib.is_block(ctx, (X0, G + 1, Z0), 'minecraft:beacon')
    ctx.step('wait', ticks=100)
    level = _lib.block_data(ctx, (X0, G + 1, Z0), 'Levels') if beacon else None
    ctx.check(B + 'beacon-level', base and beacon and level == 1, 'base of 9 cobalt blocks %s, beacon placed %s, Levels %s' % (base, beacon, level))
    ctx.step('view', pos=[X0 + 0.5, G + 4, Z0 + 9.5], look_at=[X0 + 0.5, G + 6, Z0 + 0.5], fly=True, hide_gui=True)
    ctx.step('wait', ticks=10)
    ctx.review(B + 'beacon-look', 'from 9 blocks south: the cobalt base, the beacon and its beam', [_v11i.shot(ctx, 'cobalt-beacon')])
    # one block back into ingots
    ctx.step('cmd', command='give @s %s 1' % BLOCK)
    before = _lib.count(ctx, INGOT)
    _lib.open_gui(ctx, table, 'south', [table[0] + 0.5, G, table[2] + 2.5], 'CraftingScreen')
    _lib.craft(ctx, ['X'], dict(X=BLOCK))
    ctx.step('close', allow_fail=True)
    back = _lib.count(ctx, INGOT) - before
    ctx.check(B + 'craft-cycle', made == 9 and ingots_left == 0 and back == 9, '81 ingots gave %d blocks, %d ingots left; one block gave %d ingots' % (
        made, ingots_left, back))
