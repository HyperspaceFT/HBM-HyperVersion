"""JEI shows the recipes of the original's rows added in 1.1 (assembler parts, trinitite ore and glass, the buckshot pellet, the
shredder and acidizer rows); the trinitite glass, the trinitite item and the buckshot pellet draw their textures and carry their Chinese
names; pictures of a JEI page and of the translucent, glowing trinitite glass.

Expected (original 1.7.10 / NEO): the assembler rows ass.explosivelenses1/2, ass.wiring and ass.buckshot (original AssemblerRecipes.java;
NEO AssemblyMachineRecipes.java), the trinitite ore crafting rows and the two smelting rows to trinitite glass (original
CraftingManager/SmeltingRecipes; NEO NtmRecipeProvider), the enchanted book in the shredder (original ShredderRecipes; NEO
ShredderRecipes.registerManualRecipes) and the schrabidium ore in the acidizer (original CrystallizerRecipes; NEO
CrystallizerRecipes.java:259-261). The glass is the original's glass_trinitite: a translucent block with light level 5
(original ModBlocks glass_trinitite setLightLevel; NEO NtmBlocks GLASS_TRINITITE); trinitite and the buckshot pellet are plain items
with the original's textures (textures/items/trinitite.png, pellet_buckshot.png).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='recipe-completion.jei_v11c',
    feature='recipe-completion',
    features=['recipe-completion', 'hazard-system', 'landmines', 'nuclear-bombs'],
    title='JEI rows of 1.1 (assembler parts, trinitite, buckshot, shredder, acidizer); trinitite glass, trinitite and buckshot pellet looks and names',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 2600, 0
# (item, role, category, at least n recipes, what it is)
LOOKUPS = [
    (H + 'early_explosive_lenses', 'output', H + 'assembly_machine', 1, 'ass.explosivelenses1'),
    (H + 'explosive_lenses', 'output', H + 'assembly_machine', 1, 'ass.explosivelenses2'),
    (H + 'gadget_wireing', 'output', H + 'assembly_machine', 1, 'ass.wiring'),
    (H + 'pellet_buckshot', 'output', H + 'assembly_machine', 1, 'ass.buckshot'),
    (H + 'waste_trinitite', 'output', 'minecraft:crafting', 1, 'trinitite ore from trinitite and sand'),
    (H + 'waste_trinitite_red', 'output', 'minecraft:crafting', 1, 'red trinitite ore from trinitite and red sand'),
    (H + 'glass_trinitite', 'output', 'minecraft:smelting', 2, 'trinitite glass smelted from both ores'),
    ('minecraft:enchanted_book', 'input', H + 'shredder', 1, 'enchanted book to magic powder'),
    (H + 'ore_schrabidium', 'input', H + 'crystallizer', 1, 'schrabidium ore acidized to the schrabidium crystal'),
]
# (item, Chinese name, sprite)
LOOKS = [(H + 'glass_trinitite', '核融玻璃', H + 'block/glass_trinitite'), (H + 'trinitite', '玻璃石', H + 'item/trinitite'),
         (H + 'pellet_buckshot', '铅弹丸', H + 'item/pellet_buckshot')]
R = 'recipe-completion.'


def expectations():
    return [dict(id=R + 'jei-v11c-rows', text='JEI finds, for each of these, at least the stated recipes in the stated category: %s' % '; '.join(
                '%s as %s: %d in %s (%s)' % (i, r, n, c, w) for i, r, c, n, w in LOOKUPS),
                source='original AssemblerRecipes.java, CraftingManager.java, SmeltingRecipes, ShredderRecipes.java, CrystallizerRecipes.java; '
                       'NEO AssemblyMachineRecipes.java, NtmRecipeProvider.java, ShredderRecipes.java, CrystallizerRecipes.java:259-261'),
            dict(id='hazard-system.trinitite-names-models', text='the tooltip names are 核融玻璃 (trinitite glass), 玻璃石 (trinitite) and 铅弹丸 '
                 '(buckshot pellet), and their item models draw glass_trinitite, trinitite and pellet_buckshot',
                 source='original textures/blocks/glass_trinitite.png, textures/items/trinitite.png, pellet_buckshot.png; NEO zh_cn.json'),
            dict(id=R + 'jei-v11c-look', text='the JEI page of the buckshot pellet (assembler tab: 6 lead nuggets to 1 pellet, 50 ticks) and of the trinitite '
                 'glass (smelting tab): drawn without empty slots', source='original AssemblerRecipes.java (buckshot); NEO JEI handlers'),
            dict(id='hazard-system.trinitite-glass-look', text='at night, a row of trinitite glass in front of a stone wall: the glass is see-through (the '
                 'wall shows through, greenish), next to plain glass for comparison; the hotbar shows the trinitite and buckshot pellet icons',
                 source='original ModBlocks glass_trinitite (translucent render pass); NEO NtmBlocks GLASS_TRINITITE'),
            dict(id='hazard-system.trinitite-glass-light', text='trinitite glass gives light 5: one block of it sealed in a stone box (no sky light) '
                 'reads light 5 in its own cell, 4 and 3 in the next two air cells; plain glass in the same kind of box reads 0',
                 source='original ModBlocks glass_trinitite setLightLevel(5F/15F); NEO NtmBlocks GLASS_TRINITITE lightLevel 5 (NtmBlocks.java:255)')]


def run(ctx):
    _lib.setup_world(ctx)
    found, bad = {}, []
    for item, role, cat, n, _ in LOOKUPS:
        r = ctx.step('jei', action='lookup', item=item, role=role)
        got = (r.get('categories') or {}).get(cat, 0)
        found['%s/%s' % (item, role)] = got
        if got < n:
            bad.append('%s as %s: %d in %s (want >= %d)' % (item, role, got, cat, n))
    ctx.check(R + 'jei-v11c-rows', not bad, 'recipes found %s; short %s' % (found, bad or 'none'))
    names = {i: ctx.step('itemtip', item=i)['tooltip'][0] for i, _, _ in LOOKS}
    models = {i: sorted(set(ctx.step('itemmodel', item=i)['sprites'])) for i, _, _ in LOOKS}
    ok = all(names[i] == zh and sprite in models[i] for i, zh, sprite in LOOKS)
    ctx.check('hazard-system.trinitite-names-models', ok, 'names %s; sprites %s' % (names, models))
    pages = []
    for item, cat in ((H + 'pellet_buckshot', H + 'assembly_machine'), (H + 'glass_trinitite', 'minecraft:smelting')):
        ctx.step('jei', action='recipes', item=item, role='output', category=cat)
        ctx.step('wait', ticks=8)
        pages.append(ctx.step('shot', file=ctx.shot_name('jei-' + item.split(':')[1]))['image']['file'])
        ctx.step('close', allow_fail=True)
    ctx.review(R + 'jei-v11c-look', 'JEI recipe screen on the assembler tab of the buckshot pellet, then on the smelting tab of the trinitite glass', pages)
    # the glass at night: stone wall behind, a row of trinitite glass and one plain glass block on the right for comparison
    ctx.step('cmd', command='time set 18000')
    _lib.go_near(ctx, X0, G, Z0)
    ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:stone' % (X0 - 3, G, Z0 - 2, X0 + 4, G + 3, Z0 - 2))
    ctx.step('cmd', command='fill %d %d %d %d %d %d %s' % (X0 - 2, G, Z0, X0 + 1, G + 1, Z0, H + 'glass_trinitite'))
    ctx.step('cmd', command='setblock %d %d %d minecraft:glass' % (X0 + 3, G, Z0))
    for i, (item, _, _) in enumerate(LOOKS):
        ctx.step('cmd', command='item replace entity @s hotbar.%d with %s 1' % (i, item))
    ctx.step('cmd', command='tick unfreeze')
    ctx.step('view', pos=[X0 + 0.5, G + 1.2, Z0 + 4.5], look_at=[X0 + 0.5, G + 0.8, Z0 + 0.5], fly=True, hide_gui=False)
    ctx.step('settle', **{'from': [X0 - 4, G - 1, Z0 - 3], 'to': [X0 + 5, G + 4, Z0 + 5], 'ticks': 20})
    pic = ctx.step('shot', file=ctx.shot_name('trinitite-glass-night'))['image']['file']
    ctx.step('cmd', command='time set 6000')
    ctx.review('hazard-system.trinitite-glass-look', 'from 4 blocks south at night: the stone wall behind four by two trinitite glass blocks, a plain '
               'glass block on the right; hotbar: trinitite glass, trinitite, buckshot pellet', [pic])
    # the light: each glass sealed at the west end of a 3-cell stone box 10 blocks up, read with a location_check light predicate
    # (raw brightness, the larger of block light and sky light; the box keeps the sky out)
    reads = {}
    for name, block, bx in (('trinitite', H + 'glass_trinitite', X0 + 10), ('plain', 'minecraft:glass', X0 + 20)):
        y = G + 10
        ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:stone hollow' % (bx - 1, y - 1, Z0 - 1, bx + 3, y + 1, Z0 + 1))
        ctx.step('cmd', command='setblock %d %d %d %s' % (bx, y, Z0, block))
        ctx.step('wait', ticks=20)
        cells = []
        for dx in range(3):
            level = next((n for n in range(16) if ctx.server('execute positioned %d %d %d if predicate {condition:"minecraft:location_check",'
                                                             'predicate:{light:{light:%d}}}' % (bx + dx, y, Z0, n), allow_error=True)['result']), None)
            cells.append(level)
        reads[name] = cells
    ctx.check('hazard-system.trinitite-glass-light', reads == dict(trinitite=[5, 4, 3], plain=[0, 0, 0]),
              'light in the glass cell and the next two air cells of each sealed box: %s (want trinitite [5, 4, 3], plain [0, 0, 0])' % reads)
