"""One nuclear bomb from its parts to its detonation, in its own disposable world: an assembler makes the five Little Boy parts and
the bomb block, the bomb is placed by hand, the parts go into its screen one by one, and a redstone block beside it sets it off.

Expected (original 1.7.10 / NEO):
- the assembler rows ass.boyshield (12 neutron reflectors, 4 steel plates), ass.boytarget (18 uranium-235 nuggets), ass.boybullet (9
  uranium-235 nuggets), ass.boypropellant (8 cordite, 8 iron plates, 4 aluminium plates, 4 red copper wires), ass.boyigniter (3 aluminium
  shells, 1 cast dura steel plate, 1 military grade circuit, 16 red copper wires), 200 ticks each, and ass.littleboy (2 steel shells,
  1 small steel fins, 2 control units, 4 blue dye, 300 ticks), 100 HE a tick, one item out each (original AssemblyMachineRecipes.java:
  657-659,705-714 and the rows around them; NEO AssemblyMachineRecipes.java:41-42,673-687,820-824).
- Little Boy has five slots, shielding, target, bullet, propellant and igniter, one item each; it is ready only with all five in place
  (original TileEntityNukeBoy.isReady; NEO NukeLittleBoyBlockEntity.java:37-43).
- a redstone signal next to a ready bomb detonates it: the block becomes air and the explosion entity (NEO hbmsntm:nuke_mk5,
  NukeExplosionMK5.statFac with the boy radius) starts in the same tick (original NukeBoy.onNeighborBlockChange / igniteTestBomb; NEO
  NukeBaseBlock.java:66-77,109-133, NukeLittleBoyBlock.java:23-26). The world is frozen before the redstone block is set, so the explosion
  entity is read before it ticks and then removed; the blast itself is not run.
- the explosion's radius is the configured Little Boy radius: statFac logs "[NUKE] Initialized explosion at x / y / z with strength r!"
  with r the radius it was given, before doubling it into the entity's strength (original EntityNukeExplosionMK5.java:154, BombConfig.java:9,37
  boyRadius 120; NEO NukeExplosionMK5.java:130-136, NukeLittleBoyBlock.java:24, CommonConfig.java:224-227 boyRadius 120, the log line on
  by default with enableExtendedLogging, CommonConfig.java:189-192). The entity does not save its strength (NukeExplosionMK5.java:43-51),
  so the radius is read from that line in the client's game log and compared with boyRadius in the client's common config.
The assembler's inputs are written into its slots by command and its products moved into the player's hotbar by command (the
assembling is the machine's own); the bomb is placed and filled through the real screen.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import common  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='nuclear-bombs.mainline',
    feature='nuclear-bombs',
    title='Little Boy from assembler parts to detonation: six assembler rows, the bomb filled through its screen, redstone sets it off',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 6000, 0
# (row, inputs in slot order from 4, duration, product)
ROWS = [
    ('ass.boyshield', [(H + 'neutron_reflector', 12), (H + 'plate_steel', 4)], 200, H + 'little_boy_shielding'),
    ('ass.boytarget', [(H + 'nugget_u235', 18)], 200, H + 'little_boy_target'),
    ('ass.boybullet', [(H + 'nugget_u235', 9)], 200, H + 'little_boy_bullet'),
    ('ass.boypropellant', [(H + 'cordite', 8), (H + 'plate_iron', 8), (H + 'plate_aluminium', 4), (H + 'wire_red_copper', 4)], 200,
     H + 'little_boy_propellant'),
    ('ass.boyigniter', [(H + 'shell_aluminium', 3), (H + 'plate_cast[hbmsntm:meta=12]', 1), (H + 'circuit_military_grade_board', 1),
                        (H + 'wire_red_copper', 16)], 200, H + 'little_boy_igniter'),
    ('ass.littleboy', [(H + 'shell_steel', 2), (H + 'fins_small_steel', 1), (H + 'circuit_control_unit', 2), ('minecraft:blue_dye', 4)], 300,
     H + 'nuke_little_boy'),
]
PARTS = [r[3] for r in ROWS[:5]]          # the bomb's slots 0-4 in this order
BOMB = H + 'nuke_little_boy'
POWER = 100
N_BOMB = 5                                 # NukeLittleBoyMenu: 5 bomb slots, then 27 main, then the hotbar from 32
N = 'nuclear-bombs.'


def run_ticks(duration):
    """Ticks the assembler module runs a recipe of `duration`: it adds 1 / duration to a double each tick until it reaches 1 (original
    ModuleMachineBase.java:121-124; NEO ModuleMachineBase.java:118-121), so 200 ticks take 200 and 300 ticks take 301 (1 / 300 added 300 times
    stays below 1)."""
    p, n = 0.0, 0
    while p < 1.0:
        p += 1.0 / duration
        n += 1
    return n


def expectations():
    return [dict(id=N + 'parts', text='the assembler makes each of the five parts and the bomb block from its row\'s inputs: after the row\'s duration the '
                 'output slot holds exactly 1 of the product, the inputs are used up and %d HE a tick were drawn for the ticks the module takes (1 / duration '
                 'added in doubles until it reaches 1: 200 ticks for a 200-tick row, 301 for a 300-tick row)' % POWER,
                 source='original AssemblyMachineRecipes.java:657-659,705-714, ModuleMachineBase.java:121-124; NEO AssemblyMachineRecipes.java:41-42,673-687,'
                 '820-824, ModuleMachineBase.java:118-121'),
            dict(id=N + 'fill', text='the bomb placed by hand and filled through its screen holds shielding, target, bullet, propellant and igniter in '
                 'slots 0-4, one each, and the player\'s five parts are gone', source='original TileEntityNukeBoy; NEO NukeLittleBoyBlockEntity.java:37-43'),
            dict(id=N + 'detonate', text='a redstone block set next to the filled bomb: the bomb cell is air and one hbmsntm:nuke_mk5 explosion entity '
                 'exists at the bomb\'s cell centre in the same tick (the world frozen before)',
                 source='original NukeBoy (redstone ignition); NEO NukeBaseBlock.java:66-77,109-133, NukeLittleBoyBlock.java:23-26'),
            dict(id=N + 'radius', text='the explosion set off by the redstone block was given the configured Little Boy radius: the game log line '
                 '"[NUKE] Initialized explosion at <bomb cell centre> with strength r!" written at the detonation has r equal to boyRadius in the client\'s '
                 'common config (120 by default, as the original)',
                 source='original EntityNukeExplosionMK5.java:154, BombConfig.java:9,37; NEO NukeExplosionMK5.java:130-136, NukeLittleBoyBlock.java:24, '
                 'CommonConfig.java:189-192,224-227'),
            dict(id=N + 'screen-look', text='picture of the bomb\'s screen with the five parts in their slots', source='original GUINukeBoy; NEO NukeLittleBoyScreen')]


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    cells, asm, _ = _v11i.place_multi(ctx, H + 'machine_assembly_machine', X0, Z0)
    if asm is None:
        raise RuntimeError('the assembler was not placed: %s' % cells)
    x, y, z = asm
    made, bad = {}, []
    for i, (row, inputs, ticks, product) in enumerate(ROWS):
        need = POWER * run_ticks(ticks)
        ctx.step('cmd', command='data merge block %d %d %d {power:%dL,maxPower:%dL,recipe0:"%s"}' % (x, y, z, need + 50_000, need + 50_000, row))
        for k, (item, n) in enumerate(inputs):
            ctx.step('cmd', command='item replace block %d %d %d container.%d with %s %d' % (x, y, z, 4 + k, item, n))
        ctx.sprint(ticks + 20, label=row, timeout_s=300)
        d = _lib.block_data(ctx, (x, y, z))
        out = _lib.slot_item(d, 16)
        left = [(s, _lib.slot_item(d, s)) for s in range(4, 4 + len(inputs)) if _lib.slot_item(d, s)]
        drawn = need + 50_000 - (d.get('power') or 0)
        made[row] = dict(out=(out or {}).get('id'), count=(out or {}).get('count'), left=left, drawn=drawn)
        if not out or out.get('id') != product or out.get('count') != 1 or left or drawn != need:
            bad.append(row)
        ctx.step('cmd', command='item replace entity @s hotbar.%d from block %d %d %d container.16' % (i, x, y, z))
        ctx.step('cmd', command='item replace block %d %d %d container.16 with minecraft:air' % (x, y, z))
    ctx.check(N + 'parts', not bad, 'per row %s; wrong %s' % (made, bad or 'none'))

    # the bomb by hand, 8 blocks east of the assembler
    bx, bz = X0 + 10, Z0
    ctx.step('key', key='key.keyboard.6', action='tap', after=2)
    ctx.step('view', pos=[bx + 0.5, G, bz + 3.5], look_at=[bx + 0.5, G - 0.5, bz + 0.5], fly=False, hide_gui=False)
    ctx.step('use', target=dict(pos=[bx, G - 1, bz], face='up'), after=6)
    if not _lib.is_block(ctx, (bx, G, bz), BOMB):
        raise RuntimeError('the bomb was not placed at %s' % ((bx, G, bz),))
    _lib.open_gui(ctx, (bx, G, bz), 'south', [bx + 0.5, G, bz + 2.5], 'NukeLittleBoyScreen', center=True)
    for i in range(5):
        ctx.step('click', slot=N_BOMB + 27 + i, after=2)
        ctx.step('click', slot=i, after=2)
    pic = _v11i.shot(ctx, 'boy-filled')
    ctx.step('close', allow_fail=True)
    d = _lib.block_data(ctx, (bx, G, bz))
    held = {s: (_lib.slot_item(d, s) or {}).get('id') for s in range(5)}
    counts = {s: (_lib.slot_item(d, s) or {}).get('count') for s in range(5)}
    inv = _lib.inventory(ctx)
    left = [inv[s]['id'] for s in range(5) if s in inv]
    ok = held == dict(enumerate(PARTS)) and set(counts.values()) == {1} and not left
    ctx.check(N + 'fill', ok, 'bomb slots %s, counts %s (want %s); left in hotbar 1-5 %s' % (held, counts, PARTS, left), [pic])
    ctx.review(N + 'screen-look', 'the Little Boy screen after the five clicks', [pic])

    # detonation, read before the explosion entity ticks
    client = next(iter(ctx.channels))
    log = common.CLIENTS / client / 'logs' / 'latest.log'
    log_from = log.stat().st_size if log.is_file() else 0
    ctx.step('cmd', command='tick freeze')
    ctx.step('cmd', command='setblock %d %d %d minecraft:redstone_block' % (bx + 1, G, bz))
    gone = _lib.is_block(ctx, (bx, G, bz), 'minecraft:air')
    near = ctx.server('execute if entity @e[type=hbmsntm:nuke_mk5,x=%.1f,y=%.1f,z=%.1f,distance=..0.6]' % (bx + 0.5, G + 0.5, bz + 0.5),
                      allow_error=True)['result'] or 0
    total = ctx.server('execute if entity @e[type=hbmsntm:nuke_mk5]', allow_error=True)['result'] or 0
    ctx.check(N + 'detonate', gone and near == 1 and total == 1, 'bomb cell air %s; nuke_mk5 within 0.6 blocks of the cell centre %d, in the world %d' % (
        gone, near, total))
    ctx.step('wait', ticks=10)
    with log.open('rb') as f:
        f.seek(log_from)
        logged = re.findall(r'\[NUKE\] Initialized explosion at (\S+) / (\S+) / (\S+) with strength (\d+)!', f.read().decode('utf-8', 'replace'))
    config = common.CLIENTS / client / 'config' / common.COMMON_CONFIG
    m = re.search(r'^\s*boyRadius\s*=\s*(\d+)\s*$', config.read_text(encoding='utf-8'), re.M) if config.is_file() else None
    radius = int(m.group(1)) if m else None
    at = (bx + 0.5, G + 0.5, bz + 0.5)          # statFac is given the cell centre (NukeBaseBlock.java:119)
    hits = [int(r) for x_, y_, z_, r in logged if (float(x_), float(y_), float(z_)) == at]
    ctx.check(N + 'radius', radius == 120 and hits == [radius],
              'boyRadius in %s: %s (want 120, the default); log lines after the redstone block %s; strength at the bomb cell centre %s (want [%s])'
              % (common.rel(config), radius, logged, hits, radius))
    ctx.server('kill @e[type=hbmsntm:nuke_mk5]', allow_error=True)
    ctx.step('cmd', command='tick unfreeze')
