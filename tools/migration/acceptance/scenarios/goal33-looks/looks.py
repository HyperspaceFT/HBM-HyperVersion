"""Goal 33 look items: pictures taken by script for a person (or an agent) to judge, and two creative-tab readings.

Each section is independent: a section that cannot be set up makes only its own rows not-run.
- hemp (33C): plant_hemp is a cross model (two crossing vertical quads, cut-out texture; original BlockNTMFlower.java:105-108 getRenderType() 1), tinted
  with the foliage colour averaged over the 3 x 3 biome cells around it (original :219-238; NEO NuclearTechModClient.java:645-650), so the same plants
  look different in two biomes; its item is tinted with the fixed grass colour ColorizerGrass.getGrassColor(0.5, 1.0) (original :208-212; NEO
  NuclearTechModClient.java:710-711), whatever the biome. The biomes are set with /fillbiome (jungle and swamp: their foliage colours differ most).
- upgrade info panel (33E): the 8 x 8 information icon at GUI 78,67 of the arc welder and the soldering station screens lists, under "Acceptable
  Upgrades", every upgrade type the machine takes with its maximum level, whatever is installed (original GuiInfoContainer.java:74-98; NEO
  InfoScreen.getUpgradeInfo): speed, power saving and overdrive, level 3 each (original TileEntityMachineArcWelder.java:370-397,
  TileEntityMachineSolderingStation.java:348-375). The panel is hovered without upgrades and again with a speed and a power upgrade installed.
- creative tabs (33E and the 33G small fix): the weapon tab hbmsntm:weapon with the two guns and the ammo_standard sub-types, titled "NTM Weapons" /
  "NTM 武器"; its place after the missile tab is set by withTabsBefore (NtmCreativeTabs.java:1316), which the tab step does not read; the two oily
  sands follow the oily dirt in the blocks tab (NtmCreativeTabs.java:874-876).
- centrifuge facing (33E record and the 33G small fix): the model turns by a table of the block's FACING in NEO (RenderCentrifuge.java:33-36), as it does by
  the metadata in the original (RenderCentrifuge.java:26-31); the two tables give the same angle for the same placement (NEO's FACING is the opposite of the
  horizontal look, and BlockDummyable.java:180-189 in the original gives the same direction for the same look), so the four facings are placed the way a
  player does and photographed from four diagonals each. The obj model (the same file in both) is one column with a skull panel on its side and a bundle of
  three thin pipes beside it; at angle 0 (FACING east) the bundle is on the north side and the skull is centred about 50 degrees from east towards south,
  and both turn counter-clockwise seen from above with the angle.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='goal33-looks.looks',
    feature='goal33-looks',
    features=['hemp-plant', 'soldering-chain', 'centrifuge', 'localization-zh-cn', 'world-generation'],
    title='Goal 33 look items: hemp cross model and tint, upgrade info panels, weapon tab and oily sands in the tabs, centrifuge facings',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = 'hbmsntm:'
Y = _lib.FLAT_FEET
HEMP_Z = 0
HEMP_SITES = (('jungle', 'minecraft:jungle', 1700), ('swamp', 'minecraft:swamp', 1740))
PANEL_Z = 40
PANEL_MACHINES = (
    # id part, block, x, upgrade slots of the machine, info icon (GUI x, y) = both screens' drawInfoPanel(78, 67)
    ('arc-welder', 'machine_arc_welder', 1700, (6, 7)),
    ('soldering-station', 'machine_soldering_station', 1720, (9, 10)),
)
INFO_ICON = (78, 67)
UPGRADES = (H + 'upgrade_speed_1', H + 'upgrade_power_1')
CENTRIFUGE_Z = 80
# facing -> (look, (x offset of the standing player, z offset), angle, side of the pipe bundle, side of the skull panel). NEO's FACING is the
# opposite of the horizontal look (DummyableBlock.java:72); the original's orientation for the same look comes from BlockDummyable.java:186-189 (look
# south = 2, west = 5, north = 3, east = 4) and its angle from the table RenderCentrifuge.java:26-31 (2: 90, 4: 180, 3: 270, 5: 0), which is the NEO table
# (RenderCentrifuge.java:33-36: NORTH 90, WEST 180, SOUTH 270, EAST 0). The model at angle 0 has its pipe bundle on the north side and its skull centred
# about 50 degrees from east towards south (centrifuge.obj: the bundle is the three thin columns at z -0.44..-0.13; the skull is the part of the column's
# texture strip at u 0.145-0.21, which the column's sixteen segments put at azimuth 52 degrees, east = 0, south = 90); turning counter-clockwise seen from
# above by the angle moves both: the bundle to north -> west -> south -> east, the skull's centre to 52 - angle degrees.
FACINGS = (
    ('north', 'south', (0.0, -4.5), 90, 'west', 'east, a little towards north'),
    ('east', 'west', (4.5, 0.0), 0, 'north', 'south, a little towards east'),
    ('south', 'north', (0.0, 4.5), 270, 'east', 'west, a little towards south'),
    ('west', 'east', (-4.5, 0.0), 180, 'south', 'north, a little towards west'),
)
WEAPON_ITEMS = (H + 'gun_maresleg', H + 'gun_spas12')


def expectations():
    E = [
        ('hemp-plant.look-cross',
         'plant_hemp planted in a 3 x 3 patch on grass: close pictures from a diagonal side and from above. Expected: a cross model, two vertical quads crossing '
         'at the middle (an X seen from above), the texture cut out (no solid background, no cube), standing on the grass block',
         'original BlockNTMFlower.java:105-108 (getRenderType 1, crossed squares); NEO models/block/plant_hemp.json (tinted_cross, cutout)'),
        ('hemp-plant.look-tint-biomes',
         'the same patch in a jungle and in a swamp (/fillbiome 25 x 25 around it): one picture each. Expected: the plants take the foliage colour of their '
         'biome, bright saturated green in the jungle and a dull olive green in the swamp, clearly different from each other and neither white nor grey',
         'original BlockNTMFlower.java:219-238 (foliage colour averaged over 3 x 3 biome cells); NEO NuclearTechModClient.java:645-650'),
        ('hemp-plant.look-held-tint',
         'plant_hemp held in the main hand, GUI shown: the hand model and the hotbar icon. Expected: a cross-shaped item tinted with the grass colour of a '
         'temperate biome (mid green), not white or grey, the same in every biome: one picture in the jungle patch and one in the swamp patch (the held item does not follow the biome)',
         'original BlockNTMFlower.java:208-212 (getRenderColor: ColorizerGrass.getGrassColor(0.5, 1.0)); NEO NuclearTechModClient.java:710-711'),
        ('soldering-chain.look-upgrade-info-arc-welder',
         'the arc welder screen, mouse on the information icon (GUI 78,67), once without and once with a speed and a power upgrade installed: pictures and '
         'the tooltip lines read. Expected in Chinese, the same four lines both times: 接受的升级： / * 速度：叠加至3级 / * 节能：叠加至3级 / * 超速传动：叠加至3级',
         'original GuiInfoContainer.java:74-98, TileEntityMachineArcWelder.java:370-397; zh_CN.lang:5632-5637; NEO InfoScreen.java:51-70'),
        ('soldering-chain.look-upgrade-info-soldering-station',
         'the soldering station screen, mouse on the information icon (GUI 78,67), once without and once with a speed and a power upgrade installed: pictures '
         'and the tooltip lines read. Expected in Chinese, the same four lines both times: 接受的升级： / * 速度：叠加至3级 / * 节能：叠加至3级 / * 超速传动：叠加至3级',
         'original GuiInfoContainer.java:74-98, TileEntityMachineSolderingStation.java:348-375; zh_CN.lang:5632-5637; NEO InfoScreen.java:51-70'),
        ('localization-zh-cn.weapon-tab',
         'the creative tab hbmsntm:weapon as the client builds it, in Chinese: title NTM 武器, items gun_maresleg and gun_spas12 first, then only ammo_standard '
         'sub-types (at least one); its place after the missile tab is NtmCreativeTabs.java:1316 (withTabsBefore), not read by the step',
         'original WeaponTab.java:9-20, MainRegistry.java:156, GunFactory.java:36; NEO NtmCreativeTabs.java:1313-1325; zh_cn.json itemGroup.weapon'),
        ('world-generation.blocks-tab-oily-sands',
         'the blocks tab as the client builds it: sand_oily and sand_oily_red directly after dirt_oily, in this order',
         'NEO NtmCreativeTabs.java:874-876; original ModBlocks.java:1688-1690,2848-2850 (sand_dirty, sand_dirty_red right after dirt_oily in blockTab)'),
    ]
    for facing, look, _, angle, pipes, skull in FACINGS:
        E.append(('centrifuge.look-facing-' + facing,
                  'machine_centrifuge placed by hand by a player looking %s, so its FACING is %s; four pictures from the four diagonals. Both tables turn the model by '
                  '%d degrees about Y for this placement (NEO RenderCentrifuge.java:33-36, original RenderCentrifuge.java:26-31), counter-clockwise seen from above. '
                  'Expected: the bundle of three thin pipes beside the column is on the %s side, the skull panel on the column faces %s (the skull is about 80 degrees '
                  'wide, so part of it shows from the neighbouring side too); the other two sides show neither. A bundle or skull on any other side, such as a quarter '
                  'turn away, is a finding to report with the pictures' % (look, facing, angle, pipes, skull),
                  'original RenderCentrifuge.java:26-31, BlockDummyable.java:180-189; NEO RenderCentrifuge.java:33-36, DummyableBlock.java:72'))
    return [dict(id=i, text=t, source=s) for i, t, s in E]


def cmd(ctx, command, **kw):
    return ctx.step('cmd', command=command, **kw)


def shot(ctx, name):
    return ctx.step('shot', file=ctx.shot_name(name))['image']['file']


def tooltip_lines(ctx):
    return [t['text'][len('tooltip: '):] for t in ctx.step('hud', frames=3)['texts'] if t['text'].startswith('tooltip: ')]


def hemp(ctx, pictures):
    for name, biome, x in HEMP_SITES:
        _lib.go_near(ctx, x, Y, HEMP_Z)
        cmd(ctx, 'fillbiome %d -64 %d %d -52 %d %s' % (x - 12, HEMP_Z - 12, x + 12, HEMP_Z + 12, biome))
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cmd(ctx, 'setblock %d %d %d %splant_hemp' % (x + dx, Y, HEMP_Z + dz, H))
        ctx.step('wait', ticks=40)
        ctx.step('view', pos=[x + 4.0, Y + 1.8, HEMP_Z + 4.0], look_at=[x + 0.5, Y + 0.3, HEMP_Z + 0.5], fly=True, hide_gui=True)
        ctx.step('wait', ticks=10)
        pictures['tint-' + name] = [shot(ctx, 'hemp-tint-' + name)]
        if name == HEMP_SITES[0][0]:
            ctx.step('view', pos=[x + 1.9, Y + 1.0, HEMP_Z + 1.9], look_at=[x + 0.5, Y + 0.4, HEMP_Z + 0.5], fly=True, hide_gui=True)
            ctx.step('wait', ticks=6)
            side = shot(ctx, 'hemp-cross-side')
            ctx.step('view', pos=[x + 0.5, Y + 3.2, HEMP_Z + 2.4], look_at=[x + 0.5, Y, HEMP_Z + 0.5], fly=True, hide_gui=True)
            ctx.step('wait', ticks=6)
            pictures['cross'] = [side, shot(ctx, 'hemp-cross-top')]
    cmd(ctx, 'item replace entity @s weapon.mainhand with %splant_hemp' % H)
    held = []
    for name, _, x in HEMP_SITES:
        ctx.step('view', pos=[x + 4.0, Y + 1.6, HEMP_Z + 4.0], look_at=[x + 0.5, Y + 0.5, HEMP_Z + 0.5], fly=True, hide_gui=False)
        ctx.step('wait', ticks=6)
        held.append(shot(ctx, 'hemp-held-' + name))
    pictures['held'] = held
    cmd(ctx, 'item replace entity @s weapon.mainhand with minecraft:air')


def place(ctx, block, x, z, stand, look_at=None):
    """By hand onto the ground at (x, z) from `stand` (feet), as screens.py does; returns the placed block's cells (pos -> state)."""
    cmd(ctx, 'item replace entity @s weapon.mainhand with %s%s' % (H, block))
    ctx.step('view', pos=list(stand), look_at=look_at or [x + 0.5, Y - 0.5, z + 0.5], fly=True, hide_gui=True)
    ctx.step('use', target=dict(pos=[x, Y - 1, z], face='up'), after=8, allow_fail=True)
    cmd(ctx, 'item replace entity @s weapon.mainhand with minecraft:air')
    _lib.placed(ctx, 4)
    d = ctx.step('dump', **{'from': [x - 6, Y, z - 8], 'to': [x + 6, Y + 8, z + 8]})
    return {tuple(int(c) for c in b['pos']): b for b in d['blocks'] if b['block'] == H + block}


def open_screen(ctx, cells, x):
    """Opens the machine's screen with an empty hand: the front cell from the south, then the core and the top cell from above (as screens.py);
    returns the core, or raises Missing."""
    front = min(cells, key=lambda p: (-p[2], p[1], abs(p[0] - x)))
    core = next((p for p, b in cells.items() if b['props'].get('type', 'core') == 'core'), front)
    top = max(cells, key=lambda p: (p[1], -abs(p[0] - x), p[2]))
    tries = [(front, 'south', [front[0] + 0.5, front[1] + 0.5, front[2] + 3.5])]
    for p in (core, top):
        if p != front:
            tries.append((p, 'up', [p[0] + 0.5, p[1] + 3.5, p[2] + 0.5]))
    for pos, face, eye in tries:
        ctx.step('view', pos=eye, look_at=[pos[0] + 0.5, pos[1] + (1.0 if face == 'up' else 0.5), pos[2] + (0.5 if face == 'up' else 1.0)],
                 fly=True, hide_gui=False)
        ctx.step('use', target=dict(pos=list(pos), face=face), after=6, allow_fail=True)
        ctx.step('wait', ticks=6)
        if ctx.step('screen', expect='', allow_fail=True).get('screen') not in (None, 'none'):
            return core
    raise _lib.Missing('no screen opened on any cell of the placed machine')


def panel_view(ctx, name, tag):
    """Hovers the information icon of the open screen and returns (picture, tooltip lines)."""
    hud = ctx.step('hud', frames=2)
    ctx.step('hover', at=[hud['gui_left'] + INFO_ICON[0] + 4, hud['gui_top'] + INFO_ICON[1] + 4], frames=4)
    lines = tooltip_lines(ctx)
    return shot(ctx, 'panel-%s-%s' % (name, tag)), lines


def panels(ctx, pictures):
    for name, block, x, slots in PANEL_MACHINES:
        eid = 'soldering-chain.look-upgrade-info-' + name

        def body():
            _lib.go_near(ctx, x, Y, PANEL_Z)
            cells = place(ctx, block, x, PANEL_Z, [x + 0.5, Y, PANEL_Z + 4.5])
            if not cells:
                raise _lib.Missing('%s was not placed' % block)
            core = open_screen(ctx, cells, x)
            plain, plain_lines = panel_view(ctx, name, 'plain')
            ctx.step('close')
            ctx.step('wait', ticks=2)
            cmd(ctx, 'data merge block %d %d %d {Items:[{Slot:%db,id:"%s",count:1},{Slot:%db,id:"%s",count:1}]}'
                % (core + (slots[0], UPGRADES[0], slots[1], UPGRADES[1])))
            ctx.step('wait', ticks=10)
            data = _lib.block_data(ctx, core, 'Items')
            held = {i.get('Slot'): i.get('id') for i in data} if isinstance(data, list) else {}
            if [held.get(slots[0]), held.get(slots[1])] != list(UPGRADES):
                ctx.check(eid, False, 'the upgrades are not in the core after the data merge: slots %d and %d hold %s and %s, wanted %s' % (
                    slots + (held.get(slots[0]), held.get(slots[1]), list(UPGRADES))))
                return
            open_screen(ctx, cells, x)
            upgraded, upgraded_lines = panel_view(ctx, name, 'upgraded')
            ctx.step('close')
            pictures[eid] = ([plain, upgraded], plain_lines, upgraded_lines)

        _lib.section(ctx, [eid], body, 'the %s screen' % name)


def tabs(ctx):
    r = ctx.step('tab', tab=H + 'weapon', allow_fail=True)
    eid = 'localization-zh-cn.weapon-tab'
    if r.get('status') != 'ok':
        ctx.not_run(eid, 'tab step failed: %s' % r.get('reason'))
    else:
        items = [i.split('{')[0] for i in r['items']]  # the tab step writes a stack's components after its id as {...}
        ammo = [i for i in items[2:] if i == H + 'ammo_standard']
        ok = r['title'] == 'NTM 武器' and tuple(items[:2]) == WEAPON_ITEMS and bool(ammo) and len(ammo) == len(items) - 2
        ctx.check(eid, ok, 'title %r; %d items: first two %s, %d ammo_standard entries, others %s' % (
            r['title'], len(items), items[:2], len(ammo), sorted({i for i in items[2:] if i != H + 'ammo_standard'})[:6]))
    eid = 'world-generation.blocks-tab-oily-sands'
    r = ctx.step('tab', tab=H + 'blocks', allow_fail=True)
    if r.get('status') != 'ok':
        ctx.not_run(eid, 'tab step failed: %s' % r.get('reason'))
    else:
        items = [i.split('{')[0] for i in r['items']]  # the tab step writes a stack's components after its id as {...}
        want = [H + 'dirt_oily', H + 'sand_oily', H + 'sand_oily_red']
        at = items.index(want[0]) if want[0] in items else -1
        ctx.check(eid, at >= 0 and items[at:at + 3] == want, 'dirt_oily at %d; the entries from there: %s' % (at, items[at:at + 3] if at >= 0 else 'not in the tab'))


def centrifuges(ctx, pictures):
    for i, (facing, look, (sx, sz), angle, pipes, skull) in enumerate(FACINGS):
        eid = 'centrifuge.look-facing-' + facing
        x = 1700 + 10 * i

        def body():
            _lib.go_near(ctx, x, Y, CENTRIFUGE_Z)
            cells = place(ctx, 'machine_centrifuge', x, CENTRIFUGE_Z, [x + 0.5 + sx, Y, CENTRIFUGE_Z + 0.5 + sz])
            core = [(p, b) for p, b in cells.items() if b['props'].get('type', 'core') == 'core']
            if len(core) != 1:
                raise _lib.Missing('expected one centrifuge core, found %s' % [p for p, _ in core])
            got = core[0][1]['props'].get('facing')
            shots = []
            for tag, dx, dz in (('se', 2.6, 2.6), ('nw', -2.6, -2.6), ('ne', 2.6, -2.6), ('sw', -2.6, 2.6)):
                ctx.step('view', pos=[x + 0.5 + dx, Y + 2.6, CENTRIFUGE_Z + 0.5 + dz], look_at=[x + 0.5, Y + 1.8, CENTRIFUGE_Z + 0.5], fly=True, hide_gui=True)
                ctx.step('wait', ticks=8)
                shots.append(shot(ctx, 'centrifuge-%s-%s' % (facing, tag)))
            pictures[eid] = (shots, got)

        _lib.section(ctx, [eid], body, 'the %s centrifuge' % facing)


def run(ctx):
    _lib.setup_world(ctx)
    ids = [e['id'] for e in expectations()]
    # command feedback would show in the chat of the screens
    cmd(ctx, 'gamerule sendCommandFeedback false')
    pictures = {}
    try:
        _lib.section(ctx, [i for i in ids if i.startswith('hemp-plant.')], lambda: hemp(ctx, pictures), 'the hemp patches')
        panels(ctx, pictures)
        _lib.section(ctx, ['localization-zh-cn.weapon-tab', 'world-generation.blocks-tab-oily-sands'], lambda: tabs(ctx), 'the creative tabs')
        centrifuges(ctx, pictures)
    finally:
        cmd(ctx, 'gamerule sendCommandFeedback true')
    by_id = {e['id']: e['text'] for e in expectations()}
    for eid, key in (('hemp-plant.look-cross', 'cross'), ('hemp-plant.look-held-tint', 'held')):
        if key in pictures:
            ctx.review(eid, by_id[eid], pictures[key])
        elif eid not in ctx.verdicts:
            ctx.not_run(eid, 'no pictures were taken')
    if 'tint-jungle' in pictures and 'tint-swamp' in pictures:
        ctx.review('hemp-plant.look-tint-biomes', by_id['hemp-plant.look-tint-biomes'] + '; pictures: jungle, swamp',
                   pictures['tint-jungle'] + pictures['tint-swamp'])
    elif 'hemp-plant.look-tint-biomes' not in ctx.verdicts:
        ctx.not_run('hemp-plant.look-tint-biomes', 'no pictures were taken')
    for name, _, _, _ in PANEL_MACHINES:
        eid = 'soldering-chain.look-upgrade-info-' + name
        if eid in pictures:
            files, plain, upgraded = pictures[eid]
            ctx.review(eid, by_id[eid] + '; read without upgrades: %s; with a speed and a power upgrade: %s' % (plain, upgraded), files)
    for facing, look, _, angle, pipes, skull in FACINGS:
        eid = 'centrifuge.look-facing-' + facing
        if eid in pictures:
            files, got = pictures[eid]
            ctx.review(eid, by_id[eid] + '; the placed core reads facing=%s; pictures: from the south-east, north-west, north-east, south-west' % got, files)
