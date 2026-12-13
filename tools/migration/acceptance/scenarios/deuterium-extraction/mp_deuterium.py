"""Dedicated server: the deuterium extractor and the deuterium extraction tower, water to heavy water to deuterium to the deuterium tank.

A places four towers by hand (hotbar item, right-click on the ground, standing south, west, north and east of the spot) and the 2 x 2 x 10
footprint with its three proxies is read back from the client's view of the blocks for each facing; the extractor is set by command (a
plain block, nothing of it depends on the player). The world is frozen and the machines are fed by command (预写: the power and the water
that cables and pipes would bring, and the moves of the heavy water and the deuterium from one machine to the next, which in a world
are pipes). Each machine runs tick by tick and the server's data is read after every step: the extractor and the tower until their water
runs out and their power stops them, the tower's heavy water moved into an electrolysis machine set to heavy water, one 10-tick round
there, the deuterium (that round's 200 mB and 9,800 mB written for the other 49 rounds) into an assembly machine set to ass.mikedeut,
and its 600-tick round that makes the deuterium tank. A looks at both machines for their look overlays in Chinese and in English; the
JEI category, the anvil recipe of the tower, the four towers, the extractor's faces and the item icons are pictures for a person (待人看).

Expected (original 1.7.10 / NEO):
- extractor, every tick on the server: if power >= 500 HE (a twentieth of 10,000), water >= 100 mB and the heavy water tank is not full,
  convert = min(water, 100) / 50 (and no more than the room left), water -= 50 x convert, heavy water += convert, power -= 500; tanks
  1,000 mB water and 100 mB heavy water (original TileEntityDeuteriumExtractor.java:22-24,42-50,73,107-109; NEO
  MachineDeuteriumExtractorBlockEntity.java:59-68).
- tower: the same with 5,000 mB of water a tick, 100,000 HE and the tanks 50,000 / 5,000 mB, so 5,000 HE and 5,000 mB of water make
  100 mB of heavy water each tick (original TileEntityDeuteriumTower.java:17-18,62-65; NEO MachineDeuteriumTowerBlockEntity.java).
- tower placement: 2 x 2 x 10 with the core on the placed cell; the other three bottom cells are proxies (power and fluid), the other 36
  cells plain dummies (original DeuteriumTower.java:38-67; NEO MachineDeuteriumTowerBlock.java).
- electrolysis of heavy water: 2,000 mB -> 200 mB deuterium + 200 mB oxygen in 10 ticks (original ElectrolyserFluidRecipes.java:28;
  NEO ElectrolyserFluidRecipes.java:31).
- ass.mikedeut: 16 weapon steel plates, 16 titanium plates and 10,000 mB of deuterium make one deuterium tank in 600 ticks at 100 HE a tick
  (original AssemblyMachineRecipes.java:719-721; NEO AssemblyMachineRecipes.java).
- 8 empty cells around a deuterium tank craft 8 deuterium cells (original CraftingManager.java:130).
- look overlay of both machines: the name in yellow, "Power: <short number>HE" in red below a twentieth of the battery and in green
  otherwise, then "-> " and the water tank, "<- " and the heavy water tank as fill/capacity mB (original MachineDeuteriumExtractor.java:55-72,
  DeuteriumTower.java:69-90); NEO translates the power line, 电力：%sHE in Chinese.
- the JEI category (original NEI DeuteriumHandler.java:11-27): 1,000 mB water -> 20 mB heavy water, both machines as catalysts, titled with
  the extractor's name.
- Chinese names: 氘提取器 and 氘萃取塔 (original zh_CN.lang:5011-5012).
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
    id='deuterium-extraction.mp_deuterium',
    feature='deuterium-extraction',
    title='Dedicated server: deuterium extractor and tower, water to heavy water to deuterium to the deuterium tank, overlays, JEI and the tower body',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

G = Z.G
H = Z.H
SITE = (-160, 60)
FLUIDS = fluidids.fluid_ids()
EX = 'deuterium-extraction.'
EXTRACTOR = H + 'machine_deuterium_extractor'
TOWER = H + 'machine_deuterium_tower'

# the four bottom cells of the tower relative to the core by facing, the core first (original DeuteriumTower.java:47-67 with
# getDimensions {9, 0, 1, 0, 0, 1} and offset 0)
TOWER_CELLS = {
    'north': [(0, 0), (0, 1), (-1, 1), (-1, 0)],
    'south': [(0, 0), (0, -1), (1, -1), (1, 0)],
    'west': [(0, 0), (1, 0), (1, 1), (0, 1)],
    'east': [(0, 0), (-1, 0), (-1, -1), (0, -1)],
}
# where A stands to place each tower, as (dx, dz) from the spot; four spots in a row along x
STANDS = [(0, 1), (-1, 0), (0, -1), (1, 0)]
TOWER_SPOTS = [(SITE[0] + 8 * i, SITE[1]) for i in range(4)]
EXTRACTOR_AT = (SITE[0] - 8, G, SITE[1])
ELECTROLYSER_SPOT = (SITE[0], SITE[1] + 16)
ASSEMBLER_SPOT = (SITE[0] + 16, SITE[1] + 16)

MIKEDEUT_TICKS = 600        # original AssemblyMachineRecipes.java:719 setup(600, 100)
MIKEDEUT_POWER = 100
DEUT_IN = 10_000

# the power line's format key is checked through the overlay texts (an i18n read of a key with %s has no argument to format)
ZH_NAMES = {'block.hbmsntm.machine_deuterium_extractor': '氘提取器', 'block.hbmsntm.machine_deuterium_tower': '氘萃取塔',
            'item.hbmsntm.cell_deuterium': '氘单元'}

EXPECT = [
    ('mp-tower-place', '专服：A 手持氘萃取塔，分别站在四个空地的南、西、北、东侧在地面右键放下四座：四座的朝向各不相同；每座 2×2×10 共 40 格都是这台机器（核心 1、代理 3、普通格 36），'
     '核心在放下的那一格，3 个代理是底层另外三格（按朝向）；方块实体的默认状态：水罐 50,000 mB、重水罐 5,000 mB（类型水、重水），罐空，电量 0',
     'DeuteriumTower.java:38-67, TileEntityDeuteriumTower.java:17-18,62-65; MachineDeuteriumTowerBlock.java, MachineDeuteriumTowerBlockEntity.java'),
    ('mp-tower-body-look', '专服：四座氘萃取塔截图（待人看）：OBJ 模型在四个朝向都正好落在各自 2×2 的占地上、十格高，贴图正常；从远处看四座并排的全景，再从近处斜角看每一座',
     'RenderDeuteriumTower.java:15-35; RenderDeuteriumTower.java (NEO)'),
    ('mp-extractor-per-tick', '专服：冻结世界，提取器用命令写入电 10,000 HE、水 1,000 mB（预写）：走 1 刻电 9,500、水 900、重水 2；走满 10 刻电 5,000、水 0、重水 20'
     '（每 1,000 mB 水出 20 mB 重水，与 JEI 一行相同）；再走 1 刻水不够 100 mB，不变；写电 499、水 1,000 再走 1 刻，电不够 500，不变',
     'TileEntityDeuteriumExtractor.java:42-50; MachineDeuteriumExtractorBlockEntity.java:59-68'),
    ('mp-tower-per-tick', '专服：第一座塔用命令写入电 100,000 HE、水 50,000 mB（预写）：走 1 刻电 95,000、水 45,000、重水 100；走满 10 刻电 50,000、水 0、重水 1,000；'
     '再写水 50,000 走 10 刻：电 0、水 0、重水 2,000；再走 1 刻电不够 5,000，不变',
     'TileEntityDeuteriumTower.java:62-65, TileEntityDeuteriumExtractor.java:42-50; MachineDeuteriumTowerBlockEntity.java, MachineDeuteriumExtractorBlockEntity.java:59-68'),
    ('mp-line-electrolysis', '专服：塔里的 2,000 mB 重水用命令移进电解机（预写：管道的那一段；塔的重水罐清空，电解机输入罐写入同量的重水与电 1,000,000 HE）：走 9 刻进度 9、产物罐空；'
     '走满第 10 刻进度 0，氘罐 200 mB（类型氘），氧罐 200 mB（类型氧），重水罐 0',
     'ElectrolyserFluidRecipes.java:28, TileEntityElectrolyser.java:174-186,307-357; ElectrolyserFluidRecipes.java:31, MachineElectrolyserBlockEntity.java:227-261'),
    ('mp-line-assembler', '专服：装配机用命令设为 ass.mikedeut（预写：配方选择器的那一步），放入 16 块武器钢板与 16 块钛板、电 100,000 HE、氘 10,000 mB（电解机那一轮的 200 mB 加上其余 49 轮的 9,800 mB，预写）：'
     '走 599 刻产物格空、原料与氘都在；走满第 600 刻产物格是 1 个氘罐（ivy_mike_deut），两种板用完，氘罐 0，电 40,000 HE（每刻 100 HE，共 600 刻）',
     'AssemblyMachineRecipes.java:719-721; AssemblyMachineRecipes.java (NEO), MachineAssemblyMachineBlockEntity.java:89-125'),
    ('mp-cell-recipe', '专服：A 的 JEI 里氘单元的合成配方 hbmsntm:cell_deuterium：9 格，中间是氘罐、其余 8 格是空单元，出 8 个氘单元',
     'CraftingManager.java:130; NtmRecipeProvider.java'),
    ('mp-overlay-zh', '专服：A 的客户端是中文，看着提取器与塔：看板标题是方块名（氘提取器、氘萃取塔），电量行是“电力：…HE”，'
     '下面两行是“-> 水: 填充/容量mB”与“<- 重水: 填充/容量mB”，读数与服务端一致；看塔的上层任一格也显示同一块看板',
     'MachineDeuteriumExtractor.java:55-72, DeuteriumTower.java:69-90, zh_CN.lang:5011-5012; MachineDeuteriumExtractorBlock.java, MachineDeuteriumTowerBlock.java'),
    ('mp-overlay-en', '专服：A 切到英文：看板标题 Deuterium Extractor、Deuterium Extraction Tower，电量行 Power: …HE，两行 -> Water 与 <- Heavy Water',
     'MachineDeuteriumExtractor.java:55-72, DeuteriumTower.java:69-90, en_US.lang:5861-5862'),
    ('mp-overlay-look', '专服：看板截图（待人看）：标题黄色带暗黄阴影；电量行在电量不到容量的二十分之一时红色、否则绿色；“->”绿色、“<-”红色，流体名与读数白色',
     'MachineDeuteriumExtractor.java:55-72, ILookOverlay.java (original); ILookOverlay.java (NEO)'),
    ('mp-jei-category', '专服：A 的 JEI 里以提取器与塔为“用途”（催化剂聚焦）各打开一次氘类别 hbmsntm:deuterium 的页：各 1 行，页上画出标题“氘提取器”；'
     '两张截图附在判定里，给人看 1,000 mB 水 → 20 mB 重水与催化剂格（这两样不由机器判）',
     'DeuteriumHandler.java:11-27, NEIRegistry.java:82; DeuteriumRecipeHandler.java, NtmJeiPlugin.java'),
    ('mp-jei-anvil-look', '专服：A 的 JEI 里氘萃取塔的铁砧建造配方截图（待人看）：4 级，2 个氘过滤器、5 个钢壳、12 根钢管、8 块石棉混凝土、16 个钢脚手架、8 罐酸性气体（高硫天然气），'
     '罐那一格在通用罐与铅罐之间轮换：鼠标停在那一格上，每 25 刻读一次提示框并拍一张，共 8 次，提示框的名字与截图里的罐在两种之间换',
     'AnvilRecipes.java:452-470; AnvilRecipes.java (NEO), RecipesCommon.java FluidContainerStack'),
    ('mp-extractor-look', '专服：提取器的截图（待人看）：侧面是 deuterium_extractor_side，顶面与底面是 deuterium_extractor_top_water',
     'MachineDeuteriumExtractor.java:38-53; NtmBlockStateProvider.java'),
    ('mp-item-look', '专服：物品图标（待人看）：快捷栏里提取器（方块模型）、塔（3D 渲染：下移 5、放大 3、转 180 度、缩小一半）、氘罐与氘单元的图标',
     'ItemRenderLibrary.java:861-873; RenderDeuteriumTower.java (NEO)'),
    ('mp-names-zh', '专服：A 的客户端是中文：两台机器的名字是氘提取器、氘萃取塔，氘单元是“氘单元”（电量行“电力：…HE”由 mp-overlay-zh 读）',
     'zh_CN.lang:5011-5012'),
]


def expectations():
    return [dict(id=EX + k, text=t, source=s) for k, t, s in EXPECT]


def shot(ctx, a, name):
    return ctx.step('shot', client=a, file=ctx.shot_name(name))['image']['file']


def place_from(ctx, a, item, x, z, stand):
    """A stands 4.5 blocks off (x, G - 1, z) on the side `stand` (dx, dz), looks at its top and right-clicks with `item`; returns the core."""
    Z.hand(ctx, a, item)
    sx, sz = stand
    ctx.step('view', client=a, pos=[x + 0.5 + 4.5 * sx, G, z + 0.5 + 4.5 * sz], look_at=[x + 0.5, G - 0.5, z + 0.5], fly=True, hide_gui=False)
    ctx.step('use', client=a, target=dict(pos=[x, G - 1, z], face='up'), after=8)
    ctx.rcon('item replace entity %s hotbar.0 with minecraft:air' % a)
    d = ctx.step('dump', client=a, **{'from': [x - 3, G, z - 3], 'to': [x + 3, G + 1, z + 3]})
    cores = [tuple(int(c) for c in b['pos']) for b in d['blocks'] if b['block'] == item and b['props'].get('type', 'core') == 'core']
    if len(cores) != 1:
        raise RuntimeError('%s: expected one core near %s, found %s' % (item, (x, z), cores))
    return cores[0]


def footprint(ctx, a, core):
    """(facing, Counter of types, extra cells, cells not where the facing puts them) of the tower at core."""
    cells = [b for b in ctx.step('dump', client=a, **{'from': [core[0] - 2, G, core[2] - 2], 'to': [core[0] + 2, G + 11, core[2] + 2]})['blocks']
             if b['block'] == TOWER]
    facing = next((b['props'].get('facing') for b in cells if tuple(int(c) for c in b['pos']) == core), None)
    base = [(core[0] + dx, core[2] + dz) for dx, dz in TOWER_CELLS.get(facing, [])]
    want = {(bx, y, bz) for bx, bz in base for y in range(G, G + 10)}
    got = {tuple(int(c) for c in b['pos']) for b in cells}
    kinds = Counter(b['props'].get('type', 'core') for b in cells)
    extras = sorted(tuple(int(c) for c in b['pos']) for b in cells if b['props'].get('type') == 'extra')
    want_extras = sorted((bx, G, bz) for bx, bz in base[1:])
    return dict(facing=facing, kinds=dict(kinds), cells=len(cells), stray=sorted(got ^ want)[:6], extras=extras, want_extras=want_extras,
                ok=len(cells) == 40 and got == want and kinds == Counter(core=1, extra=3, dummy=36) and extras == want_extras)


def snap(ctx, pos):
    d = _lib.block_data(ctx, pos)
    t = _lib.tanks(d)
    return (d.get('power'), t['water']['fill'], t['heavyWater']['fill'])


def overlay(ctx, a, pos, eye):
    ctx.step('view', client=a, pos=list(eye), look_at=[pos[0] + 0.5, pos[1] + 0.5, pos[2] + 0.5], fly=True, hide_gui=False)
    ctx.step('wait', client=a, ticks=10)
    hud = ctx.step('hud', client=a, frames=6)
    # the title is drawn twice (its shadow one pixel off, then the title), so the texts are taken once each in drawing order
    return list(dict.fromkeys(_lib.crosshair_texts(hud))), hud.get('hit')


def overlay_want(title, power_fmt, power_short, water, heavy, water_name, heavy_name):
    return [title, power_fmt % power_short, '-> %s: %d/%dmB' % (water_name, water[0], water[1]), '<- %s: %d/%dmB' % (heavy_name, heavy[0], heavy[1])]


def run(ctx):
    a = next(iter(ctx.channels))
    ctx.rcon('gamemode creative %s' % a, 'time set 6000', 'weather clear', 'gamerule doDaylightCycle false', 'gamerule doMobSpawning false',
             'gamerule doWeatherCycle false', 'clear %s' % a)

    # place: four towers by hand from four sides
    towers, prints = [], []
    for (x, z), stand in zip(TOWER_SPOTS, STANDS):
        core = place_from(ctx, a, TOWER, x, z, stand)
        towers.append(core)
    ctx.server('tick freeze')
    ctx.step('wait', client=a, ticks=10)
    for core in towers:
        prints.append(footprint(ctx, a, core))
    d0 = _lib.block_data(ctx, towers[0])
    t0 = _lib.tanks(d0)
    want_tanks = dict(water=(FLUIDS['WATER'], 50_000), heavyWater=(FLUIDS['HEAVYWATER'], 5_000))
    got_tanks = {k: (t0.get(k, {}).get('type'), t0.get(k, {}).get('max')) for k in want_tanks}
    fills0 = {k: t0.get(k, {}).get('fill') for k in want_tanks}
    facings = [p['facing'] for p in prints]
    ctx.check(EX + 'mp-tower-place',
              all(p['ok'] for p in prints) and len(set(facings)) == 4 and got_tanks == want_tanks and not any(fills0.values()) and d0.get('power', 0) == 0,
              'cores %s; per tower (facing, cells, types, extras, wanted extras, cells off the footprint): %s; first tower tanks %s (want %s), fills %s, power %s'
              % (towers, [(p['facing'], p['cells'], p['kinds'], p['extras'], p['want_extras'], p['stray']) for p in prints], got_tanks, want_tanks,
                 fills0, d0.get('power')))

    # the four towers: one overview, then each from its south-east diagonal
    mid = (sum(c[0] for c in towers) / 4.0 + 0.5, sum(c[2] for c in towers) / 4.0 + 0.5)
    ctx.step('view', client=a, pos=[mid[0] + 6, G + 8.0, mid[1] + 26], look_at=[mid[0], G + 5.0, mid[1]], fly=True, hide_gui=True)
    ctx.step('wait', client=a, ticks=20)
    pics = [shot(ctx, a, 'towers-all')]
    for core, p in zip(towers, prints):
        ctx.step('view', client=a, pos=[core[0] + 6.5, G + 6.0, core[2] + 6.5], look_at=[core[0] + 0.5, G + 4.0, core[2] + 0.5], fly=True, hide_gui=True)
        ctx.step('wait', client=a, ticks=10)
        pics.append(shot(ctx, a, 'tower-%s' % p['facing']))
    ctx.review(EX + 'mp-tower-body-look', 'four towers at %s with the facings %s: the row from 26 blocks south, then each from 6 blocks off its south-east diagonal' % (towers, facings), pics)

    # the extractor, set by command, tick by tick
    e = EXTRACTOR_AT
    ctx.server('setblock %d %d %d %s' % (e + (EXTRACTOR,)))
    ctx.server('data merge block %d %d %d {power:10000L,water:1000,heavyWater:0}' % e)
    ext = {}
    _lib.server_steps(ctx, 1)
    ext[1] = snap(ctx, e)
    _lib.server_steps(ctx, 9)
    ext[10] = snap(ctx, e)
    _lib.server_steps(ctx, 1)
    ext[11] = snap(ctx, e)
    ctx.server('data merge block %d %d %d {power:499L,water:1000,heavyWater:0}' % e)
    _lib.server_steps(ctx, 1)
    ext['499'] = snap(ctx, e)
    want_ext = {1: (9_500, 900, 2), 10: (5_000, 0, 20), 11: (5_000, 0, 20), '499': (499, 1_000, 0)}
    ctx.check(EX + 'mp-extractor-per-tick', ext == want_ext,
              '(power, water, heavy water) after 1, 10 and 11 ticks from 10,000 HE and 1,000 mB, and after 1 tick from 499 HE: %s (want %s)' % (ext, want_ext))

    # the first tower, tick by tick
    tw = towers[0]
    ctx.server('data merge block %d %d %d {power:100000L,water:50000,heavyWater:0}' % tw)
    tow = {}
    _lib.server_steps(ctx, 1)
    tow[1] = snap(ctx, tw)
    _lib.server_steps(ctx, 9)
    tow[10] = snap(ctx, tw)
    ctx.server('data merge block %d %d %d {water:50000}' % tw)
    _lib.server_steps(ctx, 10)
    tow[20] = snap(ctx, tw)
    _lib.server_steps(ctx, 1)
    tow[21] = snap(ctx, tw)
    want_tow = {1: (95_000, 45_000, 100), 10: (50_000, 0, 1_000), 20: (0, 0, 2_000), 21: (0, 0, 2_000)}
    ctx.check(EX + 'mp-tower-per-tick', tow == want_tow,
              '(power, water, heavy water) after 1 and 10 ticks from 100,000 HE and 50,000 mB, after 10 more with the water written to 50,000 again, and one more: %s (want %s)'
              % (tow, want_tow))

    # the look overlays in Chinese: the extractor after one running tick (green power line) and the first tower, empty (red)
    ctx.server('data merge block %d %d %d {power:10000L,water:1000,heavyWater:0}' % e)
    _lib.server_steps(ctx, 1)
    names = ctx.step('i18n', client=a, keys=list(ZH_NAMES) + ['hbmfluid.water', 'hbmfluid.heavywater'])['texts']
    wrong = {k: (names.get(k), v) for k, v in ZH_NAMES.items() if names.get(k) != v}
    ctx.check(EX + 'mp-names-zh', not wrong, 'translations that differ (key: got, want) %s' % (wrong or 'none'))
    ex_zh, ex_hit = overlay(ctx, a, e, [e[0] + 0.5, G, e[2] + 2.5])
    ex_pic = shot(ctx, a, 'overlay-extractor-zh')
    up = (tw[0], G + 4, tw[2])
    tw_zh, tw_hit = overlay(ctx, a, up, [tw[0] + 0.5, G + 4, tw[2] + 4.5]) if prints[0]['facing'] != 'north' else overlay(ctx, a, up, [tw[0] - 3.5, G + 4, tw[2] + 0.5])
    tw_pic = shot(ctx, a, 'overlay-tower-zh')
    want_ex_zh = overlay_want('氘提取器', '电力：%sHE', '9.5k', (900, 1_000), (2, 100), '水', '重水')
    want_tw_zh = overlay_want('氘萃取塔', '电力：%sHE', '0', (0, 50_000), (2_000, 5_000), '水', '重水')
    ctx.check(EX + 'mp-overlay-zh', ex_zh[:4] == want_ex_zh and tw_zh[:4] == want_tw_zh,
              'extractor (crosshair on %s): %s (want %s); tower, a cell four blocks up (crosshair on %s): %s (want %s)'
              % (ex_hit, ex_zh, want_ex_zh, tw_hit, tw_zh, want_tw_zh))
    ctx.review(EX + 'mp-overlay-look', 'look overlays in Chinese: the extractor at 9,500 HE (power line green) and the first tower at 0 HE (power line red)', [ex_pic, tw_pic])

    # the faces of the extractor
    ctx.step('view', client=a, pos=[e[0] + 2.5, G + 1.8, e[2] + 2.5], look_at=[e[0] + 0.5, G + 0.5, e[2] + 0.5], fly=True, hide_gui=True)
    ctx.step('wait', client=a, ticks=10)
    ctx.review(EX + 'mp-extractor-look', 'extractor at %s from its south-east upper corner' % (e,), [shot(ctx, a, 'extractor-faces')])

    # English
    ctx.step('lang', client=a, code='en_us')
    try:
        ex_en, _ = overlay(ctx, a, e, [e[0] + 0.5, G, e[2] + 2.5])
        en_pic = shot(ctx, a, 'overlay-extractor-en')
        tw_en, _ = overlay(ctx, a, up, [tw[0] + 0.5, G + 4, tw[2] + 4.5]) if prints[0]['facing'] != 'north' else overlay(ctx, a, up, [tw[0] - 3.5, G + 4, tw[2] + 0.5])
    finally:
        ctx.step('lang', client=a, code='zh_cn')
    want_ex_en = overlay_want('Deuterium Extractor', 'Power: %sHE', '9.5k', (900, 1_000), (2, 100), 'Water', 'Heavy Water')
    want_tw_en = overlay_want('Deuterium Extraction Tower', 'Power: %sHE', '0', (0, 50_000), (2_000, 5_000), 'Water', 'Heavy Water')
    ctx.check(EX + 'mp-overlay-en', ex_en[:4] == want_ex_en and tw_en[:4] == want_tw_en,
              'extractor: %s (want %s); tower: %s (want %s)' % (ex_en, want_ex_en, tw_en, want_tw_en), [en_pic])

    # the line: the tower's heavy water into an electrolysis machine, one round
    x, z = ELECTROLYSER_SPOT
    el = Z.place_by_hand(ctx, a, H + 'machine_electrolyser', x, z, H + 'machine_electrolyser', ((x - 12, G, z - 12), (x + 12, G + 6, z + 12)))
    heavy = snap(ctx, tw)[2]
    ctx.server('data merge block %d %d %d {heavyWater:0}' % tw)
    ctx.server('data merge block %d %d %d {power:1000000L,t0:%d,t0_type:%d,t1:0,t2:0}' % (el + (heavy, FLUIDS['HEAVYWATER'])))
    _lib.server_steps(ctx, 9)
    d9 = _lib.block_data(ctx, el)
    _lib.server_steps(ctx, 1)
    d10 = _lib.block_data(ctx, el)
    f9, f10 = _lib.tanks(d9), _lib.tanks(d10)
    ok9 = d9.get('progressFluid') == 9 and f9['t1']['fill'] == 0 and f9['t2']['fill'] == 0
    ok10 = (d10.get('progressFluid') == 0 and f10['t0']['fill'] == 0 and f10['t1']['fill'] == 200 and f10['t1']['type'] == FLUIDS['DEUTERIUM']
            and f10['t2']['fill'] == 200 and f10['t2']['type'] == FLUIDS['OXYGEN'])
    ctx.check(EX + 'mp-line-electrolysis', heavy == 2_000 and ok9 and ok10,
              'heavy water moved from the tower %d mB (want 2,000); after 9 ticks progress %s, outputs %s / %s; after 10: progress %s, input %s, t1 %s mB type %s '
              '(want 200, %d), t2 %s mB type %s (want 200, %d)'
              % (heavy, d9.get('progressFluid'), f9['t1']['fill'], f9['t2']['fill'], d10.get('progressFluid'), f10['t0']['fill'], f10['t1']['fill'],
                 f10['t1']['type'], FLUIDS['DEUTERIUM'], f10['t2']['fill'], f10['t2']['type'], FLUIDS['OXYGEN']))

    # the deuterium into an assembly machine set to ass.mikedeut, one round
    deut = f10['t1']['fill']
    ctx.server('data merge block %d %d %d {t1:0}' % el)
    x, z = ASSEMBLER_SPOT
    asm = Z.place_by_hand(ctx, a, H + 'machine_assembly_machine', x, z, H + 'machine_assembly_machine', ((x - 12, G, z - 12), (x + 12, G + 6, z + 12)))
    ctx.server('data merge block %d %d %d {recipe0:"ass.mikedeut",power:100000L,maxPower:100000L,i:%d,i_max:20000,i_type:%d,'
               'Items:[{Slot:4b,id:"%splate_weapon_steel",count:16},{Slot:5b,id:"%splate_titanium",count:16}]}'
               % (asm + (deut + (DEUT_IN - 200), FLUIDS['DEUTERIUM'], H, H)))
    g0 = ctx.server()['game_time']
    reads = {}
    for t in (MIKEDEUT_TICKS - 1, MIKEDEUT_TICKS):
        _lib.advance_to(ctx, g0, t, 'assembler ass.mikedeut, tick %d of %d' % (t, MIKEDEUT_TICKS))
        d = _lib.block_data(ctx, asm)
        tank = _lib.tanks(d).get('i', {})
        reads[t] = dict(out=_lib.slot_count(d, 16, H + 'ivy_mike_deut'), steel=_lib.slot_count(d, 4), titanium=_lib.slot_count(d, 5),
                        deut=tank.get('fill'), power=d.get('power'))
    want_asm = {MIKEDEUT_TICKS - 1: dict(out=0, steel=16, titanium=16, deut=DEUT_IN, power=100_000 - MIKEDEUT_POWER * (MIKEDEUT_TICKS - 1)),
                MIKEDEUT_TICKS: dict(out=1, steel=0, titanium=0, deut=0, power=100_000 - MIKEDEUT_POWER * MIKEDEUT_TICKS)}
    ctx.check(EX + 'mp-line-assembler', deut == 200 and reads == want_asm,
              'deuterium from the electrolysis round %d mB (want 200) + 9,800 written; readings %s (want %s)' % (deut, reads, want_asm))

    # JEI: the crafting recipe of the deuterium cells, the deuterium category, the anvil recipe of the tower
    look = ctx.step('jei', client=a, action='lookup', item=H + 'cell_deuterium', role='output')
    cells = [c for c in look.get('crafting', []) if c.get('id') == H + 'cell_deuterium']
    ins = cells[0].get('ingredients', []) if cells else []
    res = cells[0].get('result', {}) if cells else {}
    ok_cells = (len(ins) == 9 and ins[4] == [H + 'ivy_mike_deut'] and all(ins[i] == [H + 'cell_empty'] for i in range(9) if i != 4)
                and res.get('item') == H + 'cell_deuterium' and res.get('count') == 8)
    ctx.check(EX + 'mp-cell-recipe', ok_cells, 'JEI crafting recipes for the deuterium cell: %s' % (look.get('crafting'),))

    # JEI's "uses" of each machine (a catalyst focus) opened on the deuterium tab: one recipe each, the page titled with the extractor's name
    cat, cat_shots = {}, []
    title_key = 'block.hbmsntm.machine_deuterium_extractor'
    title = ctx.step('i18n', client=a, keys=[title_key])['texts'][title_key]
    for m in (EXTRACTOR, TOWER):
        r = ctx.step('jei', client=a, action='recipes', item=m, role='catalyst', category=H + 'deuterium', allow_fail=True)
        ctx.step('wait', client=a, ticks=8)
        hud = ctx.step('hud', client=a, frames=4)
        cat[m] = dict(status=r.get('status'), recipes=r.get('recipes'), reason=r.get('reason'), categories=r.get('categories'),
                      title=any(title in t['text'] for t in hud.get('texts', [])))
        cat_shots.append(shot(ctx, a, 'jei-deuterium-' + m.split(':')[1]))
        ctx.step('close', client=a, allow_fail=True)
    ok_cat = all(v['status'] == 'ok' and v['recipes'] == 1 and v['title'] for v in cat.values())
    ctx.check(EX + 'mp-jei-category', ok_cat, 'catalyst focus on the deuterium tab (title %r): %s' % (title, cat), cat_shots)
    # the tower as an output, opened on the anvil construction tab; the mouse rests on the container slot (the sixth input, GUI 227,68 in
    # the 854x480 window at GUI scale 2, measured on the v11i-mp2 picture) and its tooltip and a picture are taken every 25 ticks, 8 times
    r = ctx.step('jei', client=a, action='recipes', item=TOWER, role='output', category=H + 'anvil_construction', allow_fail=True)
    if r.get('status') == 'ok':
        ctx.step('wait', client=a, ticks=8)
        anvil_shots, names = [], []
        for k in range(8):
            ctx.step('hover', client=a, at=[227, 68], frames=3)
            tips = [t['text'][len('tooltip: '):] for t in ctx.step('hud', client=a, frames=3)['texts'] if t['text'].startswith('tooltip: ')]
            names.append(tips[0] if tips else None)
            anvil_shots.append(shot(ctx, a, 'jei-anvil-tower-%d' % (k + 1)))
            ctx.step('wait', client=a, ticks=25)
        ctx.step('close', client=a, allow_fail=True)
        ctx.review(EX + 'mp-jei-anvil-look', 'JEI anvil construction tab of the tower (%s recipe(s) shown): tier 4, 2 deuterium filters, 5 steel shells, 12 steel '
                   'pipes, 8 asbestos concrete, 16 steel scaffolds, 8 sour gas containers; the container slot hovered, tooltip names every 25 ticks %s '
                   '(distinct: %s)' % (r.get('recipes'), names, sorted({n for n in names if n})), anvil_shots)
    else:
        ctx.not_run(EX + 'mp-jei-anvil-look', 'the anvil construction tab did not open for the tower: %s (categories %s)' % (r.get('reason'), r.get('categories')))

    # the item icons in the hotbar
    ctx.rcon(*['item replace entity %s hotbar.%d with %s 1' % (a, i + 1, n)
               for i, n in enumerate((EXTRACTOR, TOWER, H + 'ivy_mike_deut', H + 'cell_deuterium'))])
    ctx.step('view', client=a, pos=[SITE[0] + 0.5, G + 30, SITE[1] + 0.5], look_at=[SITE[0] + 0.5, G + 40, SITE[1] - 30.5], fly=True, hide_gui=False)
    ctx.step('wait', client=a, ticks=10)
    ctx.review(EX + 'mp-item-look', 'hotbar slots 2-5: extractor, tower, deuterium tank, deuterium cells', [shot(ctx, a, 'item-icons')])

    ctx.server('tick unfreeze')
    _lib.server_idle(ctx, a)
