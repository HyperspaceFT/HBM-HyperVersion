"""The cyclotron in JEI and its names: the cyclotron category opened as the machine's uses and through the click area on its screen,
the Chinese names of the machine, its screen and the five particle boxes, and the auto switch group name the assembler's recipe
selector prints for the particle box rows.

Expected (original 1.7.10 / NEO): NEI lists the cyclotron recipes under the machine (original CyclotronRecipeHandler; NEO
CyclotronRecipeHandler, the machine a catalyst, NtmJeiPlugin.java:524) and the progress area of the screen opens the category
(NEO NtmJeiPlugin.java:578: 48, 27, 34 x 34 on MachineCyclotronScreen); the recipe table has 38 rows (original CyclotronRecipes.java;
NEO hbmCyclotron defaults). Names: tile.machine_cyclotron.name and container.cyclotron are 回旋加速器, the boxes 锂粉盒, 铍粉盒, 碳粉盒,
铜粉盒, 钚粉盒 (original zh_CN.lang:5009, :529, :3244-3255); the particle box rows ass.partlith ... ass.partplut belong to the auto
switch group autoswitch.cyclotron, 回旋加速器粉盒生产 (original AssemblyMachineRecipes.java:184-195, zh_CN.lang:6339; NEO
GenericRecipe.autoSwitch prints the group line in the recipe tooltip).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='cyclotron.jei_names',
    feature='cyclotron',
    title='Cyclotron: JEI category (uses and click area), Chinese names, auto switch group name in the assembler selector',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 2800, 0
ROWS = 38
NAMES = {'block.hbmsntm.machine_cyclotron': '回旋加速器', 'container.cyclotron': '回旋加速器', 'item.hbmsntm.part_lithium': '锂粉盒',
         'item.hbmsntm.part_beryllium': '铍粉盒', 'item.hbmsntm.part_carbon': '碳粉盒', 'item.hbmsntm.part_copper': '铜粉盒',
         'item.hbmsntm.part_plutonium': '钚粉盒', 'autoswitch.cyclotron': '回旋加速器粉盒生产'}
GROUP_LINE = '自动切换组"回旋加速器粉盒生产"的一部分。'
C = 'cyclotron.'


def expectations():
    return [dict(id=C + 'jei-uses', text='JEI\'s uses of the cyclotron (catalyst focus) open the cyclotron category hbmsntm:cyclotron with all %d recipes; '
                 'the page draws the title 回旋加速器' % ROWS, source='original CyclotronRecipeHandler, CyclotronRecipes.java; NEO NtmJeiPlugin.java:524'),
            dict(id=C + 'jei-click-area', text='a click on the progress area of the cyclotron screen (GUI 48, 27, 34 x 34) opens JEI\'s recipe screen with '
                 'the title 回旋加速器', source='NEO NtmJeiPlugin.java:578 (the original NEI transfer rect of GUIMachineCyclotron)'),
            dict(id=C + 'names-zh', text='Chinese: the machine\'s tooltip name and its screen title are 回旋加速器, the five boxes 锂粉盒, 铍粉盒, 碳粉盒, 铜粉盒, '
                 '钚粉盒 (item tooltips)', source='original zh_CN.lang:5009, :529, :3244-3255'),
            dict(id=C + 'group-name', text='the assembler\'s recipe selector, hovering ass.partlith: the tooltip has the line %s' % GROUP_LINE,
                 source='original AssemblyMachineRecipes.java:184-195, zh_CN.lang:6339; NEO GenericRecipe.autoSwitch'),
            dict(id=C + 'jei-look', text='pictures of the JEI cyclotron page (opened from the screen\'s click area): the box and the powder in, the product '
                 'out (the antimatter a recipe makes is not drawn on the page, in the original NEI handler either), the page title 回旋加速器; and of the assembler selector tooltip with the gold group line',
                 source='original CyclotronRecipeHandler; NEO CyclotronRecipeHandler')]


def has(hud, text):
    return any(text in t['text'] for t in hud.get('texts', []))


def run(ctx):
    _lib.setup_world(ctx)
    title = NAMES['container.cyclotron']
    pics = []
    r = ctx.step('jei', action='recipes', item=H + 'machine_cyclotron', role='catalyst', category=H + 'cyclotron', allow_fail=True)
    ctx.step('wait', ticks=8)
    hud = ctx.step('hud', frames=4)
    ctx.check(C + 'jei-uses', r.get('status') == 'ok' and r.get('recipes') == ROWS and has(hud, title),
              'jei step %s, %s recipes (want %d), categories %s, title drawn %s' % (r.get('status'), r.get('recipes'), ROWS, r.get('categories'), has(hud, title)))
    ctx.step('close', allow_fail=True)

    names = {'block.hbmsntm.machine_cyclotron': ctx.step('itemtip', item=H + 'machine_cyclotron')['tooltip'][0]}
    for part in ('lithium', 'beryllium', 'carbon', 'copper', 'plutonium'):
        names['item.hbmsntm.part_' + part] = ctx.step('itemtip', item=H + 'part_' + part)['tooltip'][0]
    _lib.go_near(ctx, X0, G, Z0)
    cells, core, _ = _v11i.place_multi(ctx, H + 'machine_cyclotron', X0, Z0)
    if core is None:
        raise RuntimeError('the cyclotron was not placed: %s' % cells)
    south = max(p[2] for p in cells)
    hud = _lib.open_gui(ctx, (core[0], core[1], south), 'south', [core[0] + 0.5, G, south + 2.5], 'MachineCyclotronScreen', center=True, fly=True)
    names['container.cyclotron'] = title if has(hud, title) else [t['text'] for t in hud['texts']][:6]
    ctx.check(C + 'names-zh', all(names[k] == NAMES[k] for k in names), 'read %s (want %s)' % (names, {k: NAMES[k] for k in names}))
    ctx.step('click', at=[hud['gui_left'] + 48 + 17, hud['gui_top'] + 27 + 17], after=8)
    jei = ctx.step('hud', frames=4)
    ok = 'RecipesGui' in str(jei.get('screen')) and has(jei, title)
    pics.append(_v11i.shot(ctx, 'jei-cyclotron-click'))
    ctx.check(C + 'jei-click-area', ok, 'screen after the click %s, title drawn %s' % (jei.get('screen'), has(jei, title)), pics[-1:])
    ctx.step('close', allow_fail=True)

    cells, asm, _ = _v11i.place_multi(ctx, H + 'machine_assembly_machine', X0 + 12, Z0)
    if asm is None:
        raise RuntimeError('the assembler was not placed: %s' % cells)
    south = max(p[2] for p in cells)
    _lib.open_gui(ctx, (asm[0], asm[1], south), 'south', [asm[0] + 0.5, G, south + 2.5], 'MachineAssemblyMachineScreen', center=True, fly=True)
    lines, pic = _v11i.selector_tooltip(ctx, 'hbmAssemblyMachine.json', 'ass.partlith')
    pics.append(pic)
    ctx.step('close', allow_fail=True)
    ctx.check(C + 'group-name', GROUP_LINE in lines, 'tooltip of ass.partlith %s' % lines, [pic])
    ctx.review(C + 'jei-look', 'first the JEI page opened from the cyclotron screen\'s click area, then the assembler selector with ass.partlith hovered', pics)
