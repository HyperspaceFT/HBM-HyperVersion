"""Dedicated server: the cyclotron, one 690-tick round on three lanes, the screen, the shift-click boundary, the machine body and the Chinese names.

A places the machine by hand (hotbar item, right-click on the ground) and the 5 x 5 x 3 footprint with its 12 port proxies is read back
from the client's view of the blocks; the world is frozen and the machine is filled by command (预写: the power and the water that the
12 ports would feed it, and the draining of the spent steam, take far longer than the line has). A round draws 1,000,000 HE and
500 mB of water a tick for 690 ticks, which is 690,000,000 HE and 345,000 mB, while the machine holds 100,000,000 HE, 32,000 mB of
water and room for 32,000 mB of spent steam; so the power and the water are written to full and the spent steam to empty again every
60 ticks, and the ticks themselves run exactly (tick step and sprint from a frozen world). A opens the screen from the front end,
shift-clicks a particle box from the first main-inventory slot and a target from the fourth into the machine, and keeps the screen
open through the round; pictures of the screen at 20, 21 and 360 ticks and after the round, of the machine body from two sides and of the
item icons are left to a person (待人看).

Expected (original 1.7.10 / NEO):
- placement: a 5 x 5 base three blocks high with the core in the middle of the bottom layer, 12 port proxies (item, power and fluid) on the
  bottom layer at (+-2, 0, -1..1) and (-1..1, 0, +-2) from the core whatever the facing, the other 62 cells plain dummies; the default state
  has the tanks water 32,000, spent steam 32,000 and antimatter 8,000 mB, 12 slots, no power (original MachineCyclotron.java:82-114,
  TileEntityMachineCyclotron.java:45-63,68-86; NEO MachineCyclotronBlock.java, MachineCyclotronBlockEntity.java:204-219).
- every tick of a round, server side only: charge from slot 9, then if power >= 1,000,000, water >= 500 mB, room for 500 mB of spent steam
  and some lane has a recipe with room in its output slot, the progress rises by the speed (1 without upgrades), the power falls by
  1,000,000 HE, the water by 500 mB and the spent steam rises by 500 mB; the round runs when the progress reaches 690 and the progress
  goes back to 0 (original TileEntityMachineCyclotron.java:93-125,149-170,211-225; NEO MachineCyclotronBlockEntity.java:83-142,185-197).
  Nothing else changes before that tick: the inputs stay, the product slots stay empty and the antimatter tank stays empty.
- the round: lane i has its particle box in slot i, its target in slot i + 3 and its product in slot i + 6; every lane with a recipe takes
  one box and one target, puts one product into the empty output slot and adds that row's antimatter to the antimatter tank (original
  TileEntityMachineCyclotron.java:172-209, CyclotronRecipes.java:34 lithium box + lithium dust -> beryllium dust, 50 mB;
  :64 carbon box + boron dust -> aluminium dust, 10 mB; :79 copper box + titanium dust -> strontium dust, 15 mB; NEO
  MachineCyclotronBlockEntity.java:148-174, CyclotronRecipes.java:60-77).
- shift-click: an item in the player inventory that is one of the five boxes goes into slots 0-2, any other item that is not a battery or an
  upgrade into 3-5, both filling from the last free slot (mergeItemStack / moveItemStackTo with reverse true). The original takes menu
  slots 12-15 (the first four main-inventory slots) for machine slots because it tests index <= 15 and merges from 16, so the first main
  slots do not move into the machine there (ContainerMachineCyclotron.java:66-67,84-95); NEO moves them on purpose
  (MachineCyclotronMenu.java:52-76, the boundary is the machine's 12 slots).
- screen: three tanks at (11, 88), (11, 97) and (107, 97), the power bar at (168, 18), the progress bar at (48, 27) 34 px wide at 690 and the
  lamp at (172, 4) lit when the drawn bar is wider than 0 px, which is from a progress of 21 (original GUIMachineCyclotron.java:17-73).
- Chinese names: the title 回旋加速器 (original zh_CN.lang container.cyclotron=回旋加速器 :529, tile.machine_cyclotron.name :5009) and the five
  boxes 锂粉盒, 铍粉盒, 碳粉盒, 铜粉盒, 钚粉盒 (original zh_CN.lang :3253, :3244, :3245, :3246, :3255).
"""
import importlib.util
import sys
from collections import Counter
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import fluidids  # noqa: E402

_spec = importlib.util.spec_from_file_location('zirnox_mp_rig', Path(__file__).resolve().parents[1] / 'zirnox-reactor' / 'mp_meltdown.py')
Z = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(Z)

SCENARIO = dict(
    id='cyclotron.mp_cyclotron',
    feature='cyclotron',
    title='Dedicated server: cyclotron, one 690-tick round on three lanes, shift-click boundary, screen, body and Chinese names',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

G = Z.G
H = Z.H
SITE = (-120, 60)
N_MENU = 12                 # the machine's 12 slots come before the main inventory in the menu (original ContainerMachineCyclotron.java:25-53)
MAX_POWER = 100_000_000     # original TileEntityMachineCyclotron.java:45
USAGE = 1_000_000           # original :46,215-219
COOLANT = 500               # original :221-225 with no upgrades
DURATION = 690              # original :51
WATER_MAX = 32_000          # original :60-63
FEED = 60                   # the power and the water are written to full every 60 ticks: 60 x 500 mB is 30,000 of the 32,000 mB tanks
AMAT_MAX = 8_000
FLUIDS = fluidids.fluid_ids()
EX = 'cyclotron.'

FEED_COMMAND = 'data merge block %d %d %d {power:100000000L,t0:32000,t1:0}'
# lane 0 (slots 0, 3, 6) and lane 1 (slots 1, 4, 7) are filled by command; lane 2 (slots 2, 5, 8) by shift-click from the inventory
START_LANES = ('{Items:[{Slot:0b,id:"%spart_copper",count:2},{Slot:3b,id:"%spowder_titanium",count:2},'
               '{Slot:1b,id:"%spart_lithium",count:2},{Slot:4b,id:"%spowder_lithium",count:2}]}') % ((H,) * 4)
BEFORE = {0: (H + 'part_copper', 2), 3: (H + 'powder_titanium', 2), 1: (H + 'part_lithium', 2), 4: (H + 'powder_lithium', 2),
          2: (H + 'part_carbon', 1), 5: (H + 'powder_boron', 1)}
AFTER = {0: (H + 'part_copper', 1), 3: (H + 'powder_titanium', 1), 1: (H + 'part_lithium', 1), 4: (H + 'powder_lithium', 1),
         6: (H + 'powder_strontium', 1), 7: (H + 'powder_beryllium', 1), 8: (H + 'powder_aluminium', 1)}
ANTIMATTER = 15 + 50 + 10   # original CyclotronRecipes.java:79 + :34 + :64
TICKS = [1, 20, 21] + list(range(60, DURATION, 60)) + [DURATION - 1, DURATION]
PORTS = [(2, -1), (2, 0), (2, 1), (-2, -1), (-2, 0), (-2, 1), (-1, 2), (0, 2), (1, 2), (-1, -2), (0, -2), (1, -2)]   # original MachineCyclotron.java:94-107

ZH_TITLE = '回旋加速器'
ZH_NAMES = {'container.cyclotron': ZH_TITLE, 'block.hbmsntm.machine_cyclotron': ZH_TITLE, 'item.hbmsntm.part_lithium': '锂粉盒',
            'item.hbmsntm.part_beryllium': '铍粉盒', 'item.hbmsntm.part_carbon': '碳粉盒', 'item.hbmsntm.part_copper': '铜粉盒',
            'item.hbmsntm.part_plutonium': '钚粉盒'}

EXPECT = [
    ('mp-cyclotron-place', '专服：A 手持回旋加速器在地面右键放下：核心在底层正中，5×5×3 共 75 格都是这台机器（核心 1、接口块 12、普通格 62）；'
     '12 个接口块在底层核心的 (±2, 0, −1..1) 与 (−1..1, 0, ±2) 上，类型都是 extra；方块实体的默认状态：三个罐依次是水 32,000、废蒸汽 32,000、反物质 8,000 mB 的容量，'
     '类型水、废蒸汽、反物质，罐里没有液体，12 个槽是空的，电量 0、进度 0',
     'MachineCyclotron.java:82-114, TileEntityMachineCyclotron.java:45-63,68-86; MachineCyclotronBlock.java, MachineCyclotronBlockEntity.java:204-219'),
    ('mp-cyclotron-body-look', '专服：机身截图（待人看）：从机器的两个相对的斜角看整台回旋加速器：模型（5×5 的底、三层高）、机身贴图、四个没插的插口贴图'
     '（灰烬、书、木槌、硬币）正常，不随朝向转',
     'RenderCyclotron.java:16-64, ResourceManager.java:198,681-689; RenderCyclotron.java (NEO)'),
    ('mp-cyclotron-title-zh', '专服：A 的客户端是中文：翻译键 container.cyclotron 与方块名都是“回旋加速器”，五种粒子盒的名字是锂粉盒、铍粉盒、碳粉盒、铜粉盒、钚粉盒；'
     'A 从机身前端右键打开的界面（MachineCyclotronScreen）画出了标题“回旋加速器”',
     'zh_CN.lang:529,5009,3244-3246,3253,3255; GUIMachineCyclotron.java:17-73; MachineCyclotronScreen.java:41-44'),
    ('mp-cyclotron-shift-click', '专服：机器里先有两条槽道（命令放入）；A 的背包第一格（主背包 inventory.0，菜单序号 12）放 1 个碳粉盒、第四格（inventory.3，菜单序号 15）放 1 个硼粉，'
     '在界面上 Shift 点它们：碳粉盒进了粒子盒格 2、硼粉进了靶料格 5（后空格优先），背包里没有了（原版把菜单序号 12-15 算作机器格，点不进去，NEO 有意改对）',
     'ContainerMachineCyclotron.java:66-67,84-95; MachineCyclotronMenu.java:52-76'),
    ('mp-cyclotron-per-tick', '专服：冻结世界，电量 100,000,000 与水 32,000 mB 用命令写进机器（预写，每 60 刻写满一次、废蒸汽清零）：在第 1、20、21、60、120、…、660、689、690 刻读服务端数据，'
     '距上一次写入 n 刻时进度是已走的刻数、电量少 1,000,000 × n、水少 500 × n、废蒸汽多 500 × n；第 689 刻之前三条槽道的输入一个没少、产物格是空的、反物质罐是空的',
     'TileEntityMachineCyclotron.java:93-125,149-170,211-225; MachineCyclotronBlockEntity.java:83-142,185-197'),
    ('mp-cyclotron-round', '专服：第 690 刻处理一轮，进度回 0：槽道 0 的铜粉盒与钛粉各少 1（2 → 1）、产物格 6 是 1 个锶粉；槽道 1 的锂粉盒与锂粉各少 1（2 → 1）、产物格 7 是 1 个铍粉；'
     '槽道 2 的碳粉盒与硼粉用完、产物格 8 是 1 个铝粉；反物质罐 75 mB（15 + 50 + 10，类型反物质）；690 刻一共用水 345,000 mB、出废蒸汽 345,000 mB、耗电 690,000,000 HE（每刻 500 mB 与 1,000,000 HE）',
     'TileEntityMachineCyclotron.java:93-125,172-209, CyclotronRecipes.java:34,64,79; MachineCyclotronBlockEntity.java:83-174'),
    ('mp-cyclotron-gui-look', '专服：A 开着界面看一轮（待人看）：进度 20 刻（进度条画出 0 px，灯不亮）、21 刻（进度条 1 px，灯亮）、360 刻（进度条约 17 px、灯亮、三个罐有水 2,000 与废蒸汽 30,000）、'
     '一轮之后（进度 0、灯灭、三个产物格里各有 1 个产物、反物质罐 75 mB）；三个罐、电量条、进度条、升级说明图标、背包位置照原版',
     'GUIMachineCyclotron.java:17-73, ContainerMachineCyclotron.java:25-53; MachineCyclotronScreen.java:25-66'),
    ('mp-cyclotron-tooltips-look', '专服：360 刻时悬停（待人看）：水罐、废蒸汽罐、反物质罐、电量条与升级说明图标的提示文字（说明里写出各自的读数与速度、节能、效果三种升级的作用）',
     'GUIMachineCyclotron.java:17-73, TileEntityMachineCyclotron.java:387-400; MachineCyclotronScreen.java:25-38, MachineCyclotronBlockEntity.java:371-384'),
    ('mp-cyclotron-item-look', '专服：物品图标（待人看）：回旋加速器的物品在物品栏里的 3D 渲染（下移 1、放大 2.75）与五种粒子盒的图标，放在界面的背包格里；悬停回旋加速器格读出中文名',
     'ItemRenderLibrary.java:43-56; RenderCyclotron.java (NEO)'),
]


def expectations():
    return [dict(id=EX + k, text=t, source=s) for k, t, s in EXPECT]


def at(core, dx, dz):
    return (core[0] + dx, core[1], core[2] + dz)


def shot(ctx, a, name):
    return ctx.step('shot', client=a, file=ctx.shot_name(name))['image']['file']


def tooltips(ctx, a, at_xy):
    ctx.step('hover', client=a, at=list(at_xy), frames=3)
    return [t['text'] for t in ctx.step('hud', client=a, frames=3)['texts'] if t['text'].startswith('tooltip: ')]


def lanes(data):
    """{slot: (item id, count)} of the nine lane slots with something in them."""
    out = {}
    for s in range(9):
        n = _lib.slot_count(data, s)
        if n:
            out[s] = (_lib.slot_item(data, s).get('id'), n)
    return out


def snap(ctx, core):
    d = _lib.block_data(ctx, core)
    f = _lib.tanks(d)
    return dict(progress=d.get('progress'), power=d.get('power'), water=f['t0']['fill'], steam=f['t1']['fill'], amat=f['t2']['fill'],
                amat_type=f['t2']['type'], lanes=lanes(d))


def expected(t):
    """The reading t ticks after the first write, the power and the water having been written to full again every FEED ticks."""
    dt = t - FEED * ((t - 1) // FEED)
    return dict(progress=t % DURATION, power=MAX_POWER - USAGE * dt, water=WATER_MAX - COOLANT * dt, steam=COOLANT * dt)


def view_body(ctx, a, core, sx, sz):
    ctx.step('view', client=a, pos=[core[0] + 0.5 + 8 * sx, G + 3.0, core[2] + 0.5 + 8 * sz], look_at=[core[0] + 0.5, G + 1.2, core[2] + 0.5],
             fly=True, hide_gui=True)
    ctx.step('wait', client=a, ticks=20)


def run(ctx):
    a = next(iter(ctx.channels))
    ctx.rcon('gamemode creative %s' % a, 'time set 6000', 'weather clear', 'gamerule doDaylightCycle false', 'gamerule doMobSpawning false',
             'gamerule doWeatherCycle false', 'clear %s' % a)
    x, z = SITE
    core = Z.place_by_hand(ctx, a, H + 'machine_cyclotron', x, z, H + 'machine_cyclotron', ((x - 12, G, z - 12), (x + 12, G + 6, z + 12)))
    ctx.server('tick freeze')

    # place: the footprint, the 12 proxies and the default state
    lo, hi = at(core, -2, -2), (core[0] + 2, core[1] + 2, core[2] + 2)
    cells = [b for b in ctx.step('dump', client=a, **{'from': list(lo), 'to': list(hi)})['blocks'] if b['block'] == H + 'machine_cyclotron']
    kinds = Counter(b['props'].get('type', 'core') for b in cells)
    extras = sorted(tuple(int(c) for c in b['pos']) for b in cells if b['props'].get('type') == 'extra')
    want_ports = sorted(at(core, dx, dz) for dx, dz in PORTS)
    d0 = _lib.block_data(ctx, core)
    t0 = _lib.tanks(d0)
    want_types = dict(t0=FLUIDS['WATER'], t1=FLUIDS['SPENTSTEAM'], t2=FLUIDS['AMAT'])
    types0 = {k: t0.get(k, {}).get('type') for k in want_types}
    maxes0 = {k: t0.get(k, {}).get('max') for k in want_types}
    fills0 = {k: t0.get(k, {}).get('fill') for k in want_types}
    ctx.check(EX + 'mp-cyclotron-place',
              len(cells) == 75 and kinds == Counter(core=1, extra=12, dummy=62) and extras == want_ports
              and types0 == want_types and maxes0 == dict(t0=WATER_MAX, t1=WATER_MAX, t2=AMAT_MAX) and not any(fills0.values())
              and not lanes(d0) and not any(_lib.slot_count(d0, s) for s in range(12)) and d0.get('power', 0) == 0 and d0.get('progress', 0) == 0,
              'core %s; cells %d (want 75), types %s (want core 1, extra 12, dummy 62); extra proxies %s, want %s; tank types %s (want %s), capacities %s '
              '(want 32000, 32000, 8000), fills %s (want 0); slot contents %s; power %s, progress %s'
              % (core, len(cells), dict(kinds), extras, want_ports, types0, want_types, maxes0, fills0, lanes(d0), d0.get('power'), d0.get('progress')))

    # the machine body from two opposite diagonal corners, the screen not open, the world frozen
    view_body(ctx, a, core, 1, 1)
    body1 = shot(ctx, a, 'body-1')
    view_body(ctx, a, core, -1, -1)
    body2 = shot(ctx, a, 'body-2')
    ctx.review(EX + 'mp-cyclotron-body-look', 'machine core %s seen from 8 blocks off the south-east and the north-west diagonals, 3 blocks up' % (core,), [body1, body2])

    # the screen from the front end, its Chinese title and the Chinese names
    front = at(core, 0, 2)
    hud = Z.open_screen(ctx, a, front, 'south', [front[0] + 0.5, G, front[2] + 0.5 + 4], 'MachineCyclotronScreen')
    ctx.step('wait', client=a, ticks=10)
    hud = ctx.step('hud', client=a, frames=2)
    names = ctx.step('i18n', client=a, keys=list(ZH_NAMES))['texts']
    wrong = {k: (names.get(k), v) for k, v in ZH_NAMES.items() if names.get(k) != v}
    drawn = [t['text'] for t in hud['texts'] if ZH_TITLE in t['text']]
    ctx.check(EX + 'mp-cyclotron-title-zh', not wrong and bool(drawn),
              'translations that differ from the original Chinese (key: got, want) %s; texts the open screen drew that hold the title: %s; all drawn texts %s'
              % (wrong or 'none', drawn, [t['text'] for t in hud['texts']][:12]))

    # lanes 0 and 1 by command, lane 2 by shift-click from the first and the fourth main-inventory slot
    ctx.server('data merge block %d %d %d %s' % (core + (START_LANES,)))
    ctx.rcon('item replace entity %s inventory.0 with %spart_carbon 1' % (a, H), 'item replace entity %s inventory.3 with %spowder_boron 1' % (a, H))
    ctx.step('wait', client=a, ticks=6)
    Z.shift_click(ctx, a, _lib.menu_slot(N_MENU, 9))
    ctx.step('wait', client=a, ticks=6)
    Z.shift_click(ctx, a, _lib.menu_slot(N_MENU, 12))
    ctx.step('wait', client=a, ticks=6)
    dm = _lib.block_data(ctx, core)
    held = Z.inventory(ctx, a)
    left = {k: held.get(H + k, 0) for k in ('part_carbon', 'powder_boron')}
    in_box, in_target = _lib.slot_count(dm, 2, H + 'part_carbon'), _lib.slot_count(dm, 5, H + 'powder_boron')
    ctx.check(EX + 'mp-cyclotron-shift-click', in_box == 1 and in_target == 1 and not any(left.values()) and lanes(dm) == BEFORE,
              'menu slot 12 (inventory.0) carbon box -> slot 2: %d (want 1); menu slot 15 (inventory.3) boron dust -> slot 5: %d (want 1); left in the inventory %s (want none); '
              'machine lanes %s (want %s)' % (in_box, in_target, left, lanes(dm), BEFORE))

    # the round: 690 ticks, the power and the water written to full again every 60
    g0 = ctx.server()['game_time']
    ctx.server(FEED_COMMAND % core)
    rows, pics, tips, tip_pics = {}, {}, {}, []
    for t in TICKS:
        _lib.advance_to(ctx, g0, t, 'cyclotron round, tick %d of %d' % (t, DURATION))
        rows[t] = snap(ctx, core)
        if t in (20, 21, 360):
            ctx.step('wait', client=a, ticks=10)
            pics[t] = shot(ctx, a, 'gui-%d' % t)
        if t == 360:
            hud = ctx.step('hud', client=a, frames=2)
            gl, gt = hud['gui_left'], hud['gui_top']
            # each area hovered, its tooltip read and a picture taken while the box is drawn
            for name, at_xy in (('water', [gl + 28, gt + 84]), ('spent steam', [gl + 28, gt + 93]), ('antimatter', [gl + 124, gt + 89]),
                                ('power', [gl + 176, gt + 50]), ('upgrade info', [gl + 53, gt + 89])):
                tips[name] = tooltips(ctx, a, at_xy)
                tip_pics.append(shot(ctx, a, 'tooltip-' + name.replace(' ', '-')))
            ctx.step('hover', client=a, at=[gl + 95, gt + 125], frames=2)   # off every tooltip area, so the next pictures show none
        if t < DURATION and t % FEED == 0:
            ctx.server(FEED_COMMAND % core)

    wrong_ticks = {}
    for t, row in rows.items():
        want = expected(t)
        got = {k: row[k] for k in want}
        quiet = t >= DURATION or (row['lanes'] == BEFORE and row['amat'] == 0)
        if got != want or not quiet:
            wrong_ticks[t] = dict(got=got, want=want, lanes=row['lanes'], amat=row['amat'])
    ctx.check(EX + 'mp-cyclotron-per-tick', not wrong_ticks,
              'readings at ticks %s; those that differ from the formula (progress = ticks run, power = %d - %d n, water = %d - %d n, spent steam = %d n, n = ticks since the last write) '
              'or that moved an input, a product or the antimatter before tick %d: %s'
              % (TICKS, MAX_POWER, USAGE, WATER_MAX, COOLANT, COOLANT, DURATION, wrong_ticks or 'none'))

    end = rows[DURATION]
    windows = [t for t in TICKS if t % FEED == 0 or t == DURATION]
    drawn_power = sum(MAX_POWER - rows[t]['power'] for t in windows)
    drawn_water = sum(WATER_MAX - rows[t]['water'] for t in windows)
    made_steam = sum(rows[t]['steam'] for t in windows)
    ctx.check(EX + 'mp-cyclotron-round',
              end['progress'] == 0 and end['lanes'] == AFTER and end['amat'] == ANTIMATTER and end['amat_type'] == FLUIDS['AMAT']
              and drawn_water == DURATION * COOLANT and made_steam == DURATION * COOLANT and drawn_power == DURATION * USAGE,
              'after tick %d: progress %s (want 0); lane slots %s (want %s); antimatter %s mB, type %s (want %d, %d); over the 12 write windows the machine drew %d HE (want %d), '
              '%d mB of water (want %d) and made %d mB of spent steam (want %d)'
              % (DURATION, end['progress'], end['lanes'], AFTER, end['amat'], end['amat_type'], ANTIMATTER, FLUIDS['AMAT'], drawn_power, DURATION * USAGE,
                 drawn_water, DURATION * COOLANT, made_steam, DURATION * COOLANT))

    # the screen after the round
    ctx.step('wait', client=a, ticks=10)
    pics[DURATION] = shot(ctx, a, 'gui-%d' % DURATION)
    ctx.review(EX + 'mp-cyclotron-gui-look',
               'screen of the machine at %s open through the round: pictures at progress 20 (lamp dark), 21 (lamp lit), 360 and after the 690th tick (products in slots 6-8, antimatter 75 mB); '
               'progress readings %s' % (core, {t: rows[t]['progress'] for t in (20, 21, 360)}),
               [pics[t] for t in (20, 21, 360, DURATION)])
    ctx.review(EX + 'mp-cyclotron-tooltips-look', 'tooltips at tick 360 (water 2,000, spent steam 30,000, power 40,000,000, antimatter 0), one picture per '
               'hovered area with its box drawn: %s' % (tips,), tip_pics)

    # the item icons in the player-inventory part of the screen
    ctx.rcon('item replace entity %s inventory.5 with %smachine_cyclotron 1' % (a, H),
             *['item replace entity %s inventory.%d with %s%s 1' % (a, 6 + i, H, n)
               for i, n in enumerate(('part_lithium', 'part_beryllium', 'part_carbon', 'part_copper', 'part_plutonium'))])
    ctx.step('wait', client=a, ticks=10)
    icons = shot(ctx, a, 'item-icons')
    ctx.step('hover', client=a, slot=_lib.menu_slot(N_MENU, 9 + 5), frames=3)
    item_tip = [t['text'] for t in ctx.step('hud', client=a, frames=3)['texts'] if t['text'].startswith('tooltip: ')]
    ctx.review(EX + 'mp-cyclotron-item-look',
               'player inventory part of the open screen: the machine item (inventory.5, menu slot %d, its tooltip reads %s) and the five particle boxes after it (lithium, beryllium, '
               'carbon, copper, plutonium)' % (_lib.menu_slot(N_MENU, 9 + 5), item_tip), [icons])
    ctx.step('close', client=a)
    _lib.server_idle(ctx, a)
