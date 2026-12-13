"""The electrolyser beyond its whole line: JEI's two electrolysis categories (the machine's uses) with the molten output on the metal
page, the Chinese names of the machine and its screen, the body placed in all four facings and its inventory icon.

Expected (original 1.7.10 / NEO): NEI lists the electrolyser's fluid recipes and metal recipes under the machine
(original ElectrolyserFluidHandler / ElectrolyserMetalHandler; NEO ElectrolyserFluidRecipeHandler, ElectrolyserMetalRecipeHandler,
the machine a catalyst of both); the default tables have 8 fluid and 18 metal rows (original ElectrolyserFluidRecipes,
ElectrolyserMetalRecipes; NEO the same defaults); the metal page shows the molten material amounts as outputs. Names:
tile.machine_electrolyser.name and the screen title 电解机 (original zh_CN.lang). The body is RenderElectrolyser's model turned with
the block's facing (original RenderElectrolyser; NEO RenderElectrolyser), and the item draws the same model scaled down
(original ItemRenderLibrary).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='electrolysis.looks',
    feature='electrolysis',
    title='Electrolyser: JEI fluid and metal categories, Chinese names, four facings and the item icon',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3000, 0
M = H + 'machine_electrolyser'
CATS = [(H + 'electrolyser_fluid', 8), (H + 'electrolyser_metal', 18)]
NAME = '电解机'
E = 'electrolysis.'
# the player stands on this side of the target cell, so the machine faces back towards the player when placed
YAWS = [('south', 0.0), ('west', 90.0), ('north', 180.0), ('east', -90.0)]


def expectations():
    return [dict(id=E + 'jei-uses', text='JEI\'s uses of the electrolyser (catalyst focus) open the fluid category with %d recipes and the metal category '
                 'with %d, each page drawing the title %s' % (CATS[0][1], CATS[1][1], NAME),
                 source='original ElectrolyserFluidRecipes, ElectrolyserMetalRecipes, NEI handlers; NEO ElectrolyserFluidRecipeHandler, ElectrolyserMetalRecipeHandler'),
            dict(id=E + 'names-zh', text='Chinese: the machine\'s tooltip name and its screen title are %s' % NAME, source='original zh_CN.lang tile.machine_electrolyser.name'),
            dict(id=E + 'jei-look', text='pictures of the two JEI pages: the fluid page (water in, hydrogen and oxygen out) and the metal page (a crystal and '
                 'nitric acid in, the molten material amounts and the side products out)', source='original NEI electrolyser handlers'),
            dict(id=E + 'facings-look', text='four electrolysers placed facing south, west, north and east: each body is whole, sits on its footprint and is '
                 'turned with its facing (one picture per machine, the camera always 7 blocks south-east of the core, so each '
                 'facing shows a different side of the body)', source='original RenderElectrolyser; NEO RenderElectrolyser'),
            dict(id=E + 'item-look', text='hotbar slot 1 holds the electrolyser: its icon is the machine model, scaled down', source='original ItemRenderLibrary (electrolyser)')]


def has(hud, text):
    return any(text in t['text'] for t in hud.get('texts', []))


def run(ctx):
    _lib.setup_world(ctx)
    res, pics = {}, []
    for cat, n in CATS:
        r = ctx.step('jei', action='recipes', item=M, role='catalyst', category=cat, allow_fail=True)
        ctx.step('wait', ticks=8)
        hud = ctx.step('hud', frames=4)
        res[cat] = (r.get('status'), r.get('recipes'), has(hud, NAME))
        pics.append(_v11i.shot(ctx, 'jei-' + cat.split(':')[1]))
        ctx.step('close', allow_fail=True)
    ctx.check(E + 'jei-uses', all(res[c] == ('ok', n, True) for c, n in CATS), 'by category (status, recipes, title drawn): %s' % res)
    ctx.review(E + 'jei-look', 'the fluid page, then the metal page', pics)

    names = {'item': ctx.step('itemtip', item=M)['tooltip'][0]}
    _lib.go_near(ctx, X0 + 18, G, Z0)
    facing_pics, cores = [], []
    for i, (side, yaw) in enumerate(YAWS):
        x = X0 + 12 * i
        cells, core, props = _v11i.place_multi(ctx, M, x, Z0, yaw=yaw)
        cores.append((side, core, props.get('facing'), len(cells)))
        if core is None:
            continue
        ctx.step('view', pos=[core[0] + 0.5 + 7, G + 4, core[2] + 0.5 + 7], look_at=[core[0] + 0.5, G + 1.5, core[2] + 0.5], fly=True, hide_gui=True)
        ctx.step('settle', **{'from': [core[0] - 4, G, core[2] - 4], 'to': [core[0] + 4, G + 5, core[2] + 4], 'ticks': 5})
        facing_pics.append(_v11i.shot(ctx, 'body-%s' % side))
    ctx.review(E + 'facings-look', 'placed from the south, west, north and east side (cores and facings %s); each picture from 7 blocks south-east of '
               'the core, 4 up' % cores, facing_pics)
    core = cores[0][1]
    if core is not None:
        hud = _lib.open_gui(ctx, (core[0], core[1], core[2]), 'up', [core[0] + 0.5, G + 6, core[2] + 0.5], 'MachineElectrolyserFluidScreen', center=True, fly=True)
        names['screen'] = NAME if has(hud, NAME) else [t['text'] for t in hud['texts']][:6]
        ctx.step('close', allow_fail=True)
    ctx.check(E + 'names-zh', names.get('item') == NAME and names.get('screen') == NAME, 'read %s' % names)
    _v11i.hotbar(ctx, [M])
    ctx.step('key', key='key.keyboard.2', action='tap', after=2)
    ctx.step('view', pos=[X0 + 0.5, G + 40, Z0 + 0.5], pitch=-90.0, yaw=0.0, fly=True, hide_gui=False)
    ctx.step('wait', ticks=4)
    ctx.review(E + 'item-look', 'the hotbar at the bottom, against the sky: slot 1', [_v11i.shot(ctx, 'item-icon')])
