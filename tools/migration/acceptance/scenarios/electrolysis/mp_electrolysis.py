"""Dedicated server: the electrolysis machine, one fluid-page round, the page switch, one metal-page round and the molten metal poured into molds.

A places the machine by hand (hotbar item, right-click on the ground) and the 16 port proxies are read back; the world is frozen
and the machine's power and its water are written into it by command (预写: the power and fluid chain that would feed it takes too long
for the line). One fluid-page round of the water row runs tick by tick; A opens the screen from the front (fluid page, the page
last selected), takes a picture, and uses the page button (GUI x 8..61, y 83..94) to the metal page and back. On the metal page
a crystal is shift-clicked in from the first main-inventory slot, 1,000 mB of nitric acid and the power are written into the
machine (预写), and the metal round runs 600 ticks. A foundry mold with an ingot mold in it is put under each outlet and the
heaps pour into them; pictures of the screens, the machine body and the pour stream are left to a person (待人看).

Expected (original 1.7.10 / NEO):
- water row: 2,000 mB water -> 200 mB hydrogen + 200 mB oxygen in 10 ticks at 10,000 HE a tick (original ElectrolyserFluidRecipes.java:27;
  TileEntityElectrolyser.java:174-175 usage, :177-186 one progress and one power charge each cycle, :428-445 duration and cycle count;
  NEO MachineElectrolyserBlockEntity.java:159-176,227-261,341-365).
- crystal row CRYSTAL_IRON: iron 6 ingots to the left heap, titanium 2 ingots to the right heap, 3 tiny lithium powder as the byproduct
  in slot 15, 100 mB nitric acid and the crystal used up after 600 ticks at 10,000 HE a tick (original ElectrolyserMetalRecipes.java:39-42,311;
  TileEntityElectrolyser.java:359-426,428-433; NEO MachineElectrolyserBlockEntity.java:262-310,341-353). An ingot is 72 quanta
  (original MaterialShapes.java:37,44); iron is material 2600 and titanium 2200 (original Mats.java:75,118).
- the left heap pours against the machine's facing and the right heap along it, from 5.875 blocks off the core centre, 2 blocks up,
  onto the first acceptor within 6 blocks below, at most NUGGET.q(3) = 24 quanta a tick without upgrades, whether or not there is power
  and with nothing below nothing leaves (original TileEntityElectrolyser.java:201-245, MaterialShapes.java:37; NEO
  MachineElectrolyserBlockEntity.java:188-224); a small foundry mold holds one ingot (72 quanta, original ItemMold.java:48) and casts it
  after cooling (original TileEntityFoundryCastingBase.java:44-56).
- the page button sends sgm (metal page, lastSelectedGUI 1) from the fluid page and sgf (fluid page, 0) from the metal page, and the server
  opens the selected page for the player (original TileEntityElectrolyser.java:555-562, GUIElectrolyserFluid.java:42-51,
  GUIElectrolyserMetal.java:58-67; NEO MachineElectrolyserBlockEntity.java:578-589).
- on the metal page a shift-click on the first main-inventory slot moves the crystal into the crystal slot. The original counts that slot
  as a machine slot (ContainerElectrolyserMetal.java:57-58) and cannot do it; NEO moves it on purpose (MachineElectrolyserMetalMenu.java:22,53-79).
"""
import importlib.util
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import fluidids  # noqa: E402

_spec = importlib.util.spec_from_file_location('zirnox_mp_rig', Path(__file__).resolve().parents[1] / 'zirnox-reactor' / 'mp_meltdown.py')
Z = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(Z)

SCENARIO = dict(
    id='electrolysis.mp_electrolysis',
    feature='electrolysis',
    title='Dedicated server: electrolysis machine, water to hydrogen and oxygen, page switch, crystal to molten metal poured into molds',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

G = Z.G
H = Z.H
SITE = (-80, 60)
N_METAL = 10                # metal page menu: battery, 2 upgrades, crystal, 6 byproducts, then the main inventory and the hotbar
BUTTON = (35, 88)           # inside the page button area, GUI x 8..61, y 83..94 (original GUIElectrolyserFluid.java:42-43)
MAT_IRON, MAT_TITANIUM = 2600, 2200     # original Mats.java:75,118
INGOT_Q = 72                # original MaterialShapes.java:37,44
POUR_Q = 24                 # NUGGET.q(3) with no upgrades (original TileEntityElectrolyser.java:208, MaterialShapes.java:37)
USAGE = 10_000              # original TileEntityElectrolyser.java:58-59
FLUIDS = fluidids.fluid_ids()
EX = 'electrolysis.'
EXPECT = [
    ('mp-electrolysis-place', '专服：A 手持电解机在地面右键放下：方块状态里朝向是水平方向，核心是 1 个；原版 16 个接口的位置（后 3、右 5、左 5、前 3，核心那一层）'
     '上都是这台机器的代理方块（类型 extra）；方块实体的默认状态：四个罐的类型依次是水、氢、氧、硝酸，上次选的页是 0（流体页），电量 0',
     'TileEntityElectrolyser.java:72,92-96,125-154, MachineElectrolyser.java:14-24; MachineElectrolyserBlockEntity.java:117-120,371-396, MachineElectrolyserBlock.java'),
    ('mp-electrolysis-fluid-timing', '专服：冻结世界，电量 1,000,000 与水 2,000 mB 用命令写进机器（预写）：走 9 刻时水一点没少、氢氧罐空、进度 9、电量少 90,000；'
     '走满第 10 刻出产物，电量一共少 100,000（每刻 10,000 HE，共 10 刻），进度回 0，存下的流体页时长 10',
     'ElectrolyserFluidRecipes.java:27, TileEntityElectrolyser.java:174-186,428-445; MachineElectrolyserBlockEntity.java:159-176,227-261,341-365'),
    ('mp-electrolysis-fluid-round', '专服：水行一轮之后水罐 0 mB，氢罐 200 mB（类型氢），氧罐 200 mB（类型氧），没有副产物',
     'ElectrolyserFluidRecipes.java:27, TileEntityElectrolyser.java:307-357; MachineElectrolyserBlockEntity.java:227-261'),
    ('mp-electrolysis-fluid-page-look', '专服：A 从机身前端右键打开界面，打开的是流体页（上次选的页是 0）；截图（待人看）：流体页的布局、水罐 0、氢罐 200、氧罐 200 与进度条、电量条',
     'TileEntityElectrolyser.java:540-545, GUIElectrolyserFluid.java:31-79; MachineElectrolyserFluidScreen.java'),
    ('mp-electrolysis-page-switch', '专服：A 从机身前端右键打开的是流体页（服务端页号 0）；点流体页的切换按钮：服务端的页号变 1，A 的界面是金属页；点金属页的切换按钮：页号回 0，界面是流体页；再点一次：页号 1，金属页；'
     '页号只由两个按钮的键（sgm、sgf）改变',
     'TileEntityElectrolyser.java:555-562, GUIElectrolyserFluid.java:42-51, GUIElectrolyserMetal.java:58-67; MachineElectrolyserBlockEntity.java:578-589'),
    ('mp-electrolysis-metal-page-look', '专服：金属页的截图（待人看）：晶体入槽前熔融显示是红色的“空”、硝酸罐在 (36,18)；一轮之后两个熔融显示有铁与钛、副产物格里有 3 个小撮锂粉；'
     '截图后的悬停提示给出熔融量的写法',
     'GUIElectrolyserMetal.java:30-109, Mats.java:279-299; MachineElectrolyserMetalScreen.java'),
    ('mp-electrolysis-shift-click-crystal', '专服：A 的背包第一格（主背包 inventory.0，金属页菜单序号 10）放 1 个铁晶体，在金属页上 Shift 点它：晶体进了机器的晶体槽（槽 14），背包里没有了'
     '（原版把这一格算成机器格，点不进去，NEO 有意改对）',
     'ContainerElectrolyserMetal.java:57-58,72; MachineElectrolyserMetalMenu.java:22,53-79'),
    ('mp-electrolysis-metal-timing', '专服：冻结世界，电量 20,000,000 与硝酸 1,000 mB 用命令写进机器（预写），晶体已入槽：走 599 刻时没有熔融堆、进度 599、电量少 5,990,000、晶体仍在；'
     '第 600 刻处理，进度回 0，存下的金属页时长 600，电量一共少 6,000,000',
     'ElectrolyserMetalRecipes.java:311, TileEntityElectrolyser.java:174-199,359-433; MachineElectrolyserBlockEntity.java:159-186,262-310,341-353'),
    ('mp-electrolysis-metal-round', '专服：铁晶体一轮之后：左堆是铁 432 量子（6 锭），右堆是钛 144 量子（2 锭），晶体槽空，硝酸罐 900 mB，副产物槽 15 是 3 个小撮锂粉；'
     '出口下面没有接受方，之后再走 5 刻两堆一点没少',
     'ElectrolyserMetalRecipes.java:39-42,311, TileEntityElectrolyser.java:201-245,359-426, Mats.java:75,118, MaterialShapes.java:37,44; '
     'MachineElectrolyserBlockEntity.java:188-224,262-310'),
    ('mp-electrolysis-pour', '专服：两个出口下（核心沿朝向反方向 6 格、沿朝向 6 格，核心那一层）各放一个铸模（锭模）：左堆（铁）往朝向的反方向那一个浇，右堆（钛）往朝向那一个浇；'
     '第一刻每个铸模进 24 量子（NUGGET.q(3)），左堆 408、右堆 120；再走 5 刻铸模满 72 量子，左堆 360、右堆 72，之后不再浇',
     'TileEntityElectrolyser.java:201-245, ItemMold.java:48, MaterialShapes.java:37,44; MachineElectrolyserBlockEntity.java:188-224, CrucibleUtil.java'),
    ('mp-electrolysis-cast', '专服：满了的铸模冷却后出锭：再走 230 刻，每个铸模的量回 0、成品格里有 1 个锭（左铁右钛），两堆还是 360 与 72（成品格占着，不再接料）',
     'TileEntityFoundryCastingBase.java:44-56, TileEntityElectrolyser.java:201-245'),
    ('mp-electrolysis-body-look', '专服：机身截图（待人看）：从机器一侧看整台电解机，模型、贴图与朝向正常，11 格长、4 格高',
     'RenderElectrolyser.java:23-61, MachineElectrolyser.java:27-33; RenderElectrolyser.java'),
    ('mp-electrolysis-stream-look', '专服：浇注时的截图（待人看，镜头先对准出口；冻结世界里一刻的粉尘下一刻才显示，左出口在第二刻后拍、右出口在第三刻后拍）：两个出口各有一股熔融金属颜色的粉尘流柱落进铸模（材料的 moltenColor：铁 0xFFA259 偏橙、钛 0xA99E79 偏灰褐，原版 Mats.java:75,118）',
     'TileEntityElectrolyser.java:208-221,231-244; MachineElectrolyserBlockEntity.java:201-224'),
]


def expectations():
    return [dict(id=EX + k, text=t, source=s) for k, t, s in EXPECT]


def at(core, d, n=0, r=None, m=0):
    """The block n steps along direction d and m steps along direction r from core, on the core's layer."""
    dv = _lib.VEC[d]
    rv = _lib.VEC[r] if r else (0, 0, 0)
    return (core[0] + dv[0] * n + rv[0] * m, core[1], core[2] + dv[2] * n + rv[2] * m)


def ports(core, d):
    """The 16 port proxies in the order of the original getPorts: three at the back, five on the right (rot = the clockwise side),
    five on the left, three at the front (original TileEntityElectrolyser.java:125-154)."""
    r = _lib.clockwise(d)
    rows = [(-5, -1), (-5, 0), (-5, 1)] + [(n, 1) for n in (-4, -2, 0, 2, 4)] + [(n, -3) for n in (-4, -2, 0, 2, 4)] + [(5, -1), (5, 0), (5, 1)]
    return [at(core, d, n, r, m) for n, m in rows]


def feet(pos, up=0.0, away=None, k=0):
    """Feet position over the block pos (centre), moved k blocks along direction `away`."""
    v = _lib.VEC[away] if away else (0, 0, 0)
    return [pos[0] + 0.5 + v[0] * k, G + up, pos[2] + 0.5 + v[2] * k]


def shot(ctx, a, name):
    return ctx.step('shot', client=a, file=ctx.shot_name(name))['image']['file']


def tooltips(ctx, a, at_xy):
    ctx.step('hover', client=a, at=list(at_xy), frames=3)
    return [t['text'] for t in ctx.step('hud', client=a, frames=3)['texts'] if t['text'].startswith('tooltip: ')]


def run(ctx):
    a = next(iter(ctx.channels))
    ctx.rcon('gamemode creative %s' % a, 'time set 6000', 'weather clear', 'gamerule doDaylightCycle false', 'gamerule doMobSpawning false',
             'gamerule doWeatherCycle false', 'clear %s' % a)
    x, z = SITE
    core = Z.place_by_hand(ctx, a, H + 'machine_electrolyser', x, z, H + 'machine_electrolyser', ((x - 12, G, z - 12), (x + 12, G + 6, z + 12)))
    ctx.server('tick freeze')
    props = ctx.step('dump', client=a, **{'from': list(core), 'to': list(core)})['blocks'][0]['props']
    d = props.get('facing')
    if d not in _lib.HORIZONTAL:
        raise RuntimeError('the placed core has no horizontal facing: %s' % props)
    r = _lib.clockwise(d)

    # place: the 16 port proxies and the default state
    px = ports(core, d)
    lo = tuple(min(p[i] for p in px) for i in range(3))
    hi = tuple(max(p[i] for p in px) for i in range(3))
    found = _lib.faces_by_pos(ctx.step('dump', client=a, **{'from': list(lo), 'to': list(hi)}))
    bad = [p for p in px if p not in found or found[p]['block'] != H + 'machine_electrolyser' or found[p]['props'].get('type') != 'extra']
    d0 = _lib.block_data(ctx, core)
    t0 = _lib.tanks(d0)
    want_types = dict(t0=FLUIDS['WATER'], t1=FLUIDS['HYDROGEN'], t2=FLUIDS['OXYGEN'], t3=FLUIDS['NITRIC_ACID'])
    types0 = {k: t0.get(k, {}).get('type') for k in want_types}
    ctx.check(EX + 'mp-electrolysis-place', len(set(px)) == 16 and not bad and types0 == want_types and d0.get('lastSelectedGUI', 0) == 0 and d0.get('power', 0) == 0,
              'core %s facing %s; the 16 port positions %s: not an "extra" electrolyser block at %s; tank types %s (want %s), lastSelectedGUI %s, power %s'
              % (core, d, px, bad, types0, want_types, d0.get('lastSelectedGUI'), d0.get('power')))

    ctx.step('view', client=a, pos=feet(at(core, r, 11), 3.0), look_at=[core[0] + 0.5, G + 1.5, core[2] + 0.5], fly=True, hide_gui=True)
    ctx.step('wait', client=a, ticks=20)
    body = shot(ctx, a, 'body')
    ctx.review(EX + 'mp-electrolysis-body-look', 'machine at %s facing %s seen from the side %s' % (core, d, r), [body])

    # fluid page: one round of the water row, tick by tick
    ctx.server('data merge block %d %d %d {power:1000000L,t0:2000,t1:0,t2:0}' % core)
    _lib.server_steps(ctx, 9)
    d9 = _lib.block_data(ctx, core)
    _lib.server_steps(ctx, 1)
    d10 = _lib.block_data(ctx, core)
    f9, f10 = _lib.tanks(d9), _lib.tanks(d10)
    ok9 = (d9.get('progressFluid') == 9 and f9['t0']['fill'] == 2000 and f9['t1']['fill'] == 0 and f9['t2']['fill'] == 0
           and d9.get('power') == 1_000_000 - 9 * USAGE)
    ok10 = d10.get('progressFluid') == 0 and d10.get('power') == 1_000_000 - 10 * USAGE and d10.get('processFluidTime') == 10
    ctx.check(EX + 'mp-electrolysis-fluid-timing', ok9 and ok10,
              'after 9 ticks: progress %s, tanks %s, power %s (want 9, 2000/0/0, %d); after 10: progress %s, power %s (want 0, %d), processFluidTime %s (want 10)'
              % (d9.get('progressFluid'), {k: v['fill'] for k, v in f9.items()}, d9.get('power'), 1_000_000 - 9 * USAGE, d10.get('progressFluid'), d10.get('power'),
                 1_000_000 - 10 * USAGE, d10.get('processFluidTime')))
    types10 = {k: f10[k]['type'] for k in ('t1', 't2')}
    ctx.check(EX + 'mp-electrolysis-fluid-round',
              f10['t0']['fill'] == 0 and f10['t1']['fill'] == 200 and f10['t2']['fill'] == 200
              and types10 == dict(t1=FLUIDS['HYDROGEN'], t2=FLUIDS['OXYGEN']) and not any(_lib.slot_count(d10, s) for s in (11, 12, 13)),
              'after the round: water %d, hydrogen %d, oxygen %d (want 0, 200, 200), output types %s (want %s), byproduct slots 11-13 %s'
              % (f10['t0']['fill'], f10['t1']['fill'], f10['t2']['fill'], types10, dict(t1=FLUIDS['HYDROGEN'], t2=FLUIDS['OXYGEN']),
                 [_lib.slot_count(d10, s) for s in (11, 12, 13)]))

    # open from the front end of the machine: the page last selected, the fluid page
    front = ports(core, d)[14]
    hud = Z.open_screen(ctx, a, front, d, feet(front, 0.0, d, 4), 'MachineElectrolyserFluidScreen')
    ctx.step('wait', client=a, ticks=10)
    page0 = _lib.block_data(ctx, core).get('lastSelectedGUI')
    fluid_shot = shot(ctx, a, 'fluid-page')
    ctx.review(EX + 'mp-electrolysis-fluid-page-look', 'fluid page after one round of the water row (tanks 0 / 200 / 200), opened from the front end %s' % (front,), [fluid_shot])

    # the page button there and back
    seen = []
    for want_screen, want_page in (('MachineElectrolyserMetalScreen', 1), ('MachineElectrolyserFluidScreen', 0), ('MachineElectrolyserMetalScreen', 1)):
        Z.click_at(ctx, a, hud, *BUTTON)
        ctx.step('wait', client=a, ticks=6)
        s = ctx.step('screen', client=a, expect=want_screen, allow_fail=True)
        seen.append((want_screen, s['status'] == 'ok', _lib.block_data(ctx, core).get('lastSelectedGUI'), want_page))
        hud = ctx.step('hud', client=a, frames=2)
    ctx.check(EX + 'mp-electrolysis-page-switch', page0 == 0 and all(ok and page == want for _, ok, page, want in seen),
              'opened from the front end with lastSelectedGUI %s (want 0, the fluid page); button clicks fluid->metal->fluid->metal: (screen, screen opened, server lastSelectedGUI, '
              'wanted page) %s' % (page0, seen))

    # metal page: the empty display, then the crystal by shift-click from the first main-inventory slot
    empty_shot = shot(ctx, a, 'metal-page-empty')
    empty_tips = {'left': tooltips(ctx, a, [hud['gui_left'] + 58 + 17, hud['gui_top'] + 18 + 21]),
                  'right': tooltips(ctx, a, [hud['gui_left'] + 96 + 17, hud['gui_top'] + 18 + 21])}
    ctx.rcon('item replace entity %s inventory.0 with %scrystal_iron 1' % (a, H))
    ctx.step('wait', client=a, ticks=6)
    Z.shift_click(ctx, a, _lib.menu_slot(N_METAL, 9))
    ctx.step('wait', client=a, ticks=6)
    dc = _lib.block_data(ctx, core)
    left_in = Z.inventory(ctx, a).get(H + 'crystal_iron', 0)
    ctx.check(EX + 'mp-electrolysis-shift-click-crystal', _lib.slot_count(dc, 14, H + 'crystal_iron') == 1 and left_in == 0,
              'crystal_iron in machine slot 14: %d (want 1), left in the inventory: %d (want 0)' % (_lib.slot_count(dc, 14, H + 'crystal_iron'), left_in))

    # metal round: 600 ticks
    ctx.server('data merge block %d %d %d {power:20000000L,t3:1000}' % core)
    g0 = ctx.server()['game_time']
    _lib.advance_to(ctx, g0, 599, 'electrolysis metal round, 599 of 600 ticks')
    d599 = _lib.block_data(ctx, core)
    _lib.server_steps(ctx, 1)
    d600 = _lib.block_data(ctx, core)
    ok599 = ('leftType' not in d599 and 'rightType' not in d599 and d599.get('progressOre') == 599 and d599.get('power') == 20_000_000 - 599 * USAGE
             and _lib.slot_count(d599, 14, H + 'crystal_iron') == 1)
    ok600 = d600.get('progressOre') == 0 and d600.get('processOreTime') == 600 and d600.get('power') == 20_000_000 - 600 * USAGE
    ctx.check(EX + 'mp-electrolysis-metal-timing', ok599 and ok600,
              'after 599 ticks: progress %s, power %s (want 599, %d), heaps %s, crystal %d; after 600: progress %s, power %s (want 0, %d), processOreTime %s (want 600)'
              % (d599.get('progressOre'), d599.get('power'), 20_000_000 - 599 * USAGE, [k for k in ('leftType', 'rightType') if k in d599],
                 _lib.slot_count(d599, 14, H + 'crystal_iron'), d600.get('progressOre'), d600.get('power'), 20_000_000 - 600 * USAGE, d600.get('processOreTime')))
    _lib.server_steps(ctx, 5)
    d605 = _lib.block_data(ctx, core)
    heaps = {k: d605.get(k) for k in ('leftType', 'leftAmount', 'rightType', 'rightAmount')}
    want_heaps = dict(leftType=MAT_IRON, leftAmount=6 * INGOT_Q, rightType=MAT_TITANIUM, rightAmount=2 * INGOT_Q)
    acid = _lib.tanks(d605)['t3']['fill']
    lith = _lib.slot_count(d605, 15, H + 'powder_lithium_tiny')
    ctx.check(EX + 'mp-electrolysis-metal-round', heaps == want_heaps and _lib.slot_count(d605, 14) == 0 and acid == 900 and lith == 3
              and {k: d600.get(k) for k in want_heaps} == want_heaps,
              'heaps 5 ticks after the process %s, in the process tick %s (want %s); crystal slot %d (want 0); nitric acid %d (want 900); slot 15 tiny lithium powder %d (want 3)'
              % (heaps, {k: d600.get(k) for k in want_heaps}, want_heaps, _lib.slot_count(d605, 14), acid, lith))

    ctx.step('wait', client=a, ticks=10)
    hud = ctx.step('hud', client=a, frames=2)
    after_shot = shot(ctx, a, 'metal-page-after')
    heap_tips = {'left': tooltips(ctx, a, [hud['gui_left'] + 58 + 17, hud['gui_top'] + 18 + 21]),
                 'right': tooltips(ctx, a, [hud['gui_left'] + 96 + 17, hud['gui_top'] + 18 + 21])}
    ctx.review(EX + 'mp-electrolysis-metal-page-look',
               'metal page before the crystal (tooltips over the empty heaps %s) and after the round (iron 432 quanta left, titanium 144 right; tooltips over the heaps %s)'
               % (empty_tips, heap_tips),
               [empty_shot, after_shot])
    ctx.step('close', client=a)

    # pour: a small foundry mold with an ingot mold under each outlet, left against the facing, right along it
    left_mold, right_mold = at(core, d, -6), at(core, d, 6)
    for p in (left_mold, right_mold):
        ctx.rcon('setblock %d %d %d %sfoundry_mold' % (p + (H,)),
                 'data merge block %d %d %d {Items:[{Slot:0b,id:"%smold_ingot",count:1}]}' % (p + (H,)))
    # the camera is on an outlet before the ticks it pours in. In the frozen world the dust of a stepped tick showed only after the
    # next stepped tick (trial run v11e-scenario-2: a picture right after the first tick had none, one after the second had it), so
    # the left picture is taken after the second tick and the right one after the third, the last that pours; the ticks add up to six
    streams = []
    first = None
    for name, pos in (('left', left_mold), ('right', right_mold)):
        ctx.step('view', client=a, pos=feet(pos, 1.0, r, 4), look_at=[pos[0] + 0.5, G + 1.2, pos[2] + 0.5], fly=True, hide_gui=True)
        ctx.step('wait', client=a, ticks=8)
        if first is None:
            _lib.server_steps(ctx, 1)
            d1 = _lib.block_data(ctx, core)
            m1 = {'left': _lib.block_data(ctx, left_mold), 'right': _lib.block_data(ctx, right_mold)}
            first = (m1['left'].get('type'), m1['left'].get('amount'), m1['right'].get('type'), m1['right'].get('amount'), d1.get('leftAmount'), d1.get('rightAmount'))
        _lib.server_steps(ctx, 1)
        streams.append(shot(ctx, a, 'stream-%s' % name))
    ctx.review(EX + 'mp-electrolysis-stream-look', 'left outlet (iron) at %s after the second pour tick, right outlet (titanium) at %s after the third'
               % (left_mold, right_mold), streams)
    _lib.server_steps(ctx, 3)
    d6 = _lib.block_data(ctx, core)
    m6 = {'left': _lib.block_data(ctx, left_mold), 'right': _lib.block_data(ctx, right_mold)}
    full = (m6['left'].get('type'), m6['left'].get('amount'), m6['right'].get('type'), m6['right'].get('amount'), d6.get('leftAmount'), d6.get('rightAmount'))
    want1 = (MAT_IRON, POUR_Q, MAT_TITANIUM, POUR_Q, 6 * INGOT_Q - POUR_Q, 2 * INGOT_Q - POUR_Q)
    want6 = (MAT_IRON, INGOT_Q, MAT_TITANIUM, INGOT_Q, 6 * INGOT_Q - INGOT_Q, 2 * INGOT_Q - INGOT_Q)
    ctx.check(EX + 'mp-electrolysis-pour', first == want1 and full == want6,
              'molds at %s (against the facing %s) and %s (along it); (left mold material, amount, right mold material, amount, left heap, right heap) after 1 pour tick %s '
              '(want %s), after 6 %s (want %s)' % (left_mold, d, right_mold, first, want1, full, want6))

    # cooling: the cast comes out, the full mold is sealed by it
    _lib.advance(ctx, 230, 'electrolysis cooling of the two molds')
    dm = {'left': _lib.block_data(ctx, left_mold), 'right': _lib.block_data(ctx, right_mold)}
    dh = _lib.block_data(ctx, core)
    cast = {k: _lib.slot_item(v, 1) for k, v in dm.items()}
    cast_ids = {k: (v or {}).get('id', '') for k, v in cast.items()}
    ok_cast = (all(v.get('amount') == 0 for v in dm.values()) and all(_lib.slot_count(v, 1) == 1 for v in dm.values())
               and 'iron' in cast_ids['left'] and 'titanium' in cast_ids['right'] and 'ingot' in cast_ids['left'] and 'ingot' in cast_ids['right']
               and (dh.get('leftAmount'), dh.get('rightAmount')) == (6 * INGOT_Q - INGOT_Q, 2 * INGOT_Q - INGOT_Q))
    ctx.check(EX + 'mp-electrolysis-cast', ok_cast, 'after 230 more ticks: mold amounts %s (want 0), cast items %s (want one iron ingot left, one titanium ingot right), heaps %s (want %d and %d)'
              % ({k: v.get('amount') for k, v in dm.items()}, cast_ids, (dh.get('leftAmount'), dh.get('rightAmount')), 6 * INGOT_Q - INGOT_Q, 2 * INGOT_Q - INGOT_Q))
    ctx.rcon('setblock %d %d %d minecraft:air' % left_mold, 'setblock %d %d %d minecraft:air' % right_mold)
    _lib.server_idle(ctx, a)
