"""The EMP bomb in a flat world: charged electric furnaces stand at known distances, a redstone block set beside the bomb sets it off,
and the furnaces inside the blast are drained or turned into electrical scrap while those outside keep their charge; the spark sound,
the ring, and a second bomb set on a spot that is already powered, which waits for the next neighbour change. The tab names of the bomb
and the twelve blocks of 1.1 are read in the same file.

Expected (original 1.7.10 / NEO): BombFloat (the EMP bomb) goes off on a redstone signal (onNeighborBlockChange) and has no onBlockAdded,
so a bomb set on a powered spot waits for the next neighbour change; NEO schedules the blast for the next block tick (original
BombFloat.java:49-73; NEO EmpBombBlock.java, neighborChanged and tick). It plays weapon.spark_shoot (BombFloat.java:64; NEO
EmpBombBlock.java:52), calls empBlast with radius 50: every block entity with power within dx^2 + dy^2 + dz^2 < 1250 of the bomb is set to 0
and becomes block_electrical_scrap with chance 1 in 5 (original ExplosionNukeGeneric.java:400-440; NEO ExplosionNukeGeneric.empBlast), and
spawns an EMP ring at the block centre that grows to 49 blocks over 50 ticks (original EntityEMPBlast, RenderEMPBlast; NEO EMPBlast). The
furnaces are charged by command; whether a furnace is scrapped is random, so only "drained or scrapped" is judged, the scrap count recorded.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='emp.mainline',
    feature='emp',
    features=['emp', 'beacon-base-blocks'],
    title='EMP bomb: redstone trigger, furnaces drained inside r^2 < 1250 and untouched outside, scrap, spark sound, ring, powered-spot wait, tab names',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 6400, 0
CHARGE = 100_000
FURNACE = H + 'machine_electric_furnace'
# furnaces east of the bomb at these offsets (dx, dz): squared distance < 1250 inside
SPOTS = [(5, 0), (15, 0), (25, 0), (34, 0), (24, 25), (36, 0), (25, 26), (45, 0), (-36, 0), (0, 40)]
NEW_BLOCKS = {'block_fluorite': '氟石块', 'block_trinitite': '玻璃石块', 'block_starmetal': '星辉块', 'block_polymer': '聚合物块',
              'block_bakelite': '电木块', 'block_rubber': '橡胶块', 'block_cobalt': '钴块', 'block_zirconium': '锆金属块', 'block_white_phosphorus': '白磷块',
              'block_red_phosphorus': '红磷块', 'block_boron': '硼块', 'block_electrical_scrap': '电子废料块'}
E = 'emp.'


def expectations():
    inside = [s for s in SPOTS if s[0] ** 2 + s[1] ** 2 < 1250]
    return [dict(id=E + 'trigger', text='the bomb is still there before the redstone block; after it the bomb cell is air and the client heard '
                 'hbmsntm:weapon.spark_shoot', source='original BombFloat.java:49-73; NEO EmpBombBlock.java:52 and neighborChanged/tick'),
            dict(id=E + 'radius', text='furnaces charged to %d HE at %s (squared distance under 1250) are drained to 0 or became electrical scrap; those at %s '
                 'keep %d HE; the scrap count is recorded' % (CHARGE, inside, [s for s in SPOTS if s not in inside], CHARGE),
                 source='original ExplosionNukeGeneric.java:400-440; NEO ExplosionNukeGeneric.empBlast'),
            dict(id=E + 'powered-spot', text='a second bomb set on a cell next to a redstone block is still there 20 ticks later; a stone set on its other side '
                 'sets it off (the cell is air)', source='original BombFloat.java:49-55 (no onBlockAdded); NEO EmpBombBlock'),
            dict(id=E + 'ring-look', text='eleven pictures 5 ticks apart from 76 blocks up during the 50 ticks after the trigger: a blue ring centred on the '
                 'bomb that grows from small to a radius of about 49 blocks (just past the furnace 45 blocks east, short of 50), one block a tick, '
                 'then is gone', source='original EntityEMPBlast (scale + 1 a tick, maxAge 50), RenderEMPBlast; NEO EMPBlast.java:38-47, EmpBombBlock.java:55'),
            dict(id='beacon-base-blocks.tab-names', text='the creative blocks tab lists the twelve new blocks with the Chinese names %s (星辉块 drawn with its '
                 'blue colour code), and the nuke tab lists the EMP bomb as EMP炸弹' % NEW_BLOCKS, source='original zh_CN.lang; NEO zh_cn.json'),
            dict(id='beacon-base-blocks.blocks-look', text='picture of the twelve blocks in a row on the ground (fluorite to electrical scrap) and the EMP bomb at '
                 'the end, each with its own texture', source='original textures/blocks/block_*.png, emp_bomb')]


def furnace_state(ctx, pos):
    if _lib.is_block(ctx, pos, H + 'block_electrical_scrap'):
        return 'scrap'
    return _lib.block_data(ctx, pos).get('power')


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    # names first, away from the blast
    names, bad = {}, []
    blocks = ctx.step('tab', tab=H + 'blocks', tooltips=True)
    for item, tips in zip(blocks['items'], blocks['tooltips']):
        b = item.split(':', 1)[1]
        if b in NEW_BLOCKS:
            names[b] = tips[0]
    nuke = ctx.step('tab', tab=H + 'nuke', tooltips=True)
    for item, tips in zip(nuke['items'], nuke['tooltips']):
        if item == H + 'emp_bomb':
            names['emp_bomb'] = tips[0]
    for b, zh in list(NEW_BLOCKS.items()) + [('emp_bomb', 'EMP炸弹')]:
        # the starmetal block keeps the blue colour code of its name (zh_cn.json:133, as the original's §9 name)
        want = '§9%s§r' % zh if b == 'block_starmetal' else zh
        if names.get(b) != want:
            bad.append(b)
    ctx.check('beacon-base-blocks.tab-names', not bad, 'names read %s; wrong or missing %s' % (names, bad or 'none'))
    rx, rz = X0 - 200, Z0
    _lib.go_near(ctx, rx + 6, G, rz)
    for i, b in enumerate(list(NEW_BLOCKS) + ['emp_bomb']):
        ctx.step('cmd', command='setblock %d %d %d %s%s' % (rx + i, G, rz, H, b))
    ctx.step('view', pos=[rx + 6.5, G + 2.5, rz + 7.5], look_at=[rx + 6.5, G + 0.5, rz + 0.5], fly=True, hide_gui=True)
    ctx.step('settle', **{'from': [rx - 1, G - 1, rz - 1], 'to': [rx + 14, G + 1, rz + 1], 'ticks': 5})
    ctx.review('beacon-base-blocks.blocks-look', 'from 7 blocks south: fluorite, trinitite, starmetal, polymer, bakelite, rubber, cobalt, zirconium, white phosphorus, '
               'red phosphorus (it may have fallen), boron, electrical scrap, EMP bomb, left to right', [_v11i.shot(ctx, 'new-blocks')])

    # the blast
    _lib.go_near(ctx, X0, G, Z0)
    # 76 up: the spark sound (volume 5, EmpBombBlock.java:52) reaches 80 blocks, and a 49-block ring still fits the picture at fov 70
    ctx.step('view', pos=[X0 + 0.5, G + 76, Z0 + 0.5], pitch=90.0, yaw=180.0, fly=True, hide_gui=True)
    ctx.step('wait', ticks=40)
    spots = [(X0 + dx, G, Z0 + dz) for dx, dz in SPOTS]
    for p in spots:
        ctx.step('cmd', command='setblock %d %d %d %s' % (p + (FURNACE,)))
        ctx.step('cmd', command='data merge block %d %d %d {power:%dL}' % (p + (CHARGE,)))
    bomb = (X0, G, Z0)
    ctx.step('cmd', command='setblock %d %d %d %semp_bomb' % (bomb + (H,)))
    ctx.step('wait', ticks=10)
    before = {p: furnace_state(ctx, p) for p in spots}
    still = _lib.is_block(ctx, bomb, H + 'emp_bomb')
    ctx.step('sounds', action='start')
    ctx.step('cmd', command='setblock %d %d %d minecraft:redstone_block' % (bomb[0] + 1, G, bomb[2]))
    ring = [i['file'] for i in ctx.step('series', file=ctx.shot_name('emp-ring'), count=11, interval=5)['images']]
    snd = ctx.step('sounds', action='stop')
    heard = [s['event'] for s in snd.get('sounds', [])]
    gone = _lib.is_block(ctx, bomb, 'minecraft:air')
    ctx.check(E + 'trigger', still and gone and H + 'weapon.spark_shoot' in heard, 'bomb there before %s, air after %s; sounds %s' % (still, gone, sorted(set(heard))))
    after = {p: furnace_state(ctx, p) for p in spots}
    wrong, scrap = [], 0
    for (dx, dz), p in zip(SPOTS, spots):
        inside = dx * dx + dz * dz < 1250
        scrap += after[p] == 'scrap'
        if before[p] != CHARGE or (inside and after[p] not in (0, 'scrap')) or (not inside and after[p] != CHARGE):
            wrong.append(((dx, dz), before[p], after[p]))
    ctx.check(E + 'radius', not wrong, 'after the blast by offset %s; %d scrapped; wrong %s' % (
        {(dx, dz): after[p] for (dx, dz), p in zip(SPOTS, spots)}, scrap, wrong or 'none'))
    ctx.review(E + 'ring-look', 'eleven pictures 5 ticks apart from 76 blocks straight above the bomb, starting with the redstone block; furnaces at '
               'east offsets %s and at (-36, 0), (0, 40) mark the distances' % [s for s in SPOTS if s[1] == 0 and s[0] > 0], ring)

    # a bomb set on a powered spot waits
    px, pz = X0 + 150, Z0
    _lib.go_near(ctx, px, G, pz)
    ctx.step('cmd', command='setblock %d %d %d minecraft:redstone_block' % (px + 1, G, pz))
    ctx.step('cmd', command='setblock %d %d %d %semp_bomb' % (px, G, pz, H))
    ctx.step('wait', ticks=20)
    waited = _lib.is_block(ctx, (px, G, pz), H + 'emp_bomb')
    ctx.step('cmd', command='setblock %d %d %d minecraft:stone' % (px - 1, G, pz))
    ctx.step('wait', ticks=10)
    fired = _lib.is_block(ctx, (px, G, pz), 'minecraft:air')
    ctx.check(E + 'powered-spot', waited and fired, 'still there 20 ticks after being set on a powered spot %s; air after the neighbour change %s' % (waited, fired))
