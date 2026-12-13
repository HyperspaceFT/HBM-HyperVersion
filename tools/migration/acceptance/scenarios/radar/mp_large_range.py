"""Dedicated server: the large radar's range follows radarLargeRange in the server config. The radar stands on a platform at y 60 with
a still generic missile 400 blocks east and 120 blocks south of it in a force-loaded chunk; player A opens its screen with the default
range (3,000), reads the map's coordinate readout at a fixed cursor spot and the missile's blip, then the key is set to 500, the
server restarts on the same world and the same readings are taken again.

Expected (original 1.7.10 / NEO): the large radar's range is the config value radarLargeRange, 3,000 by default (original
TileEntityMachineRadarLarge.java:15,24,29, I:radarLargeRange; NEO ServerConfig.java:45-50, MachineRadarLargeBlockEntity.java:23-25); the
screen maps the 2 x range + 1 blocks across the 192-pixel map: the readout at map pixel (dx, dy) from the centre is
(int)(dx * (2 range + 1) / 192 + radar x) / (int)(dy * (2 range + 1) / 192 + radar z), and a blip sits at (int)((entity - radar) / (2 range + 1)
* 192) from the centre, its tooltip giving the entity's block x / z (original GUIMachineRadarNT drawGuiContainerForegroundLayer; NEO
MachineRadarScreen.java:110-125). A missile counts when it is more than 30 blocks above the radar (MachineRadarBlockEntity.java:82,406).
The radar is charged by command before each reading (its own power line is not part of the row).
"""
import importlib.util
import math
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402
import common  # noqa: E402

_spec = importlib.util.spec_from_file_location('zirnox_mp_rig', Path(__file__).resolve().parents[1] / 'zirnox-reactor' / 'mp_meltdown.py')
Z = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(Z)

SCENARIO = dict(
    id='radar.mp_large_range',
    feature='radar',
    title='Dedicated server: large radar map readout and missile blip at radarLargeRange 3000, then 500 after a restart',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
SITE = (300, -300)
PLATFORM = 60
FEET = PLATFORM + 1
MISSILE = (400, 150, 120)       # offset from the radar core and absolute y
PROBE = (90, 0)                 # map pixels from the centre where the readout is read
CONFIG = common.REPO / 'run' / 'config' / 'hbmsntm-server.toml'
RD = 'radar.'


def expectations():
    return [dict(id=RD + 'mp-large-range-readout', text='the map readout %s pixels east of the centre reads the radar x + %d with the default range 3000, and '
                 'radar x + %d after radarLargeRange = 500 and a restart (z unchanged)' % (PROBE[0], int(PROBE[0] * 6001 / 192), int(PROBE[0] * 1001 / 192)),
                 source='original TileEntityMachineRadarLarge.java:15,24,29, GUIMachineRadarNT; NEO ServerConfig.java:45-50, MachineRadarScreen.java:110-125'),
            dict(id=RD + 'mp-large-range-blip', text='the missile 400 east, 120 south is drawn %d pixels east of the centre at 3000 and %d at 500; hovering there shows '
                 'its block x / z' % (int(400 / 6001 * 192), int(400 / 1001 * 192)), source='NEO MachineRadarScreen.java:110-116'),
            dict(id=RD + 'mp-large-range-look', text='pictures of the radar screen at 3000 and at 500: the missile\'s blip moves from near the centre out towards the '
                 'east edge', source='original GUIMachineRadarNT')]


def jtrunc(v):
    return int(math.trunc(v))


def reading(ctx, a, core, rng, mx, mz, tag):
    _lib.server_idle(ctx, a)
    ctx.server('data merge block %d %d %d {power:100000L}' % core)
    ctx.step('wait', client=a, ticks=100)
    hud = Z.open_screen(ctx, a, (core[0], FEET, core[2] + 1), 'south', [core[0] + 0.5, FEET, core[2] + 4.5], 'MachineRadarScreen')
    left = hud.get('gui_left', (hud['gui_scaled_width'] - 216) // 2)
    top = hud.get('gui_top', (hud['gui_scaled_height'] - 234) // 2)
    n = 2 * rng + 1
    ctx.step('hover', client=a, at=[left + 108 + PROBE[0], top + 117 + PROBE[1]], frames=3)
    probe = _v11i.tooltip_texts(ctx.step('hud', client=a, frames=3))
    want_probe = '%d / %d' % (jtrunc(PROBE[0] * n / 192.0 + core[0]), jtrunc(PROBE[1] * n / 192.0 + core[2]))
    bx = left + jtrunc((mx - core[0]) / float(n) * 192.0) + 108
    bz = top + jtrunc((mz - core[2]) / float(n) * 192.0) + 117
    ctx.step('hover', client=a, at=[bx, bz], frames=3)
    blip = _v11i.tooltip_texts(ctx.step('hud', client=a, frames=3))
    pic = _v11i.shot(ctx, 'radar-%s' % tag, client=a)
    ctx.step('close', client=a, allow_fail=True)
    return dict(probe=probe, want_probe=want_probe, blip=blip, want_blip='%d / %d' % (mx, mz), blip_at=(bx - left - 108, bz - top - 117), pic=pic)


def run(ctx):
    a, b = list(ctx.channels)
    Z.setup_world(ctx, a, b)
    ctx.rcon('tick unfreeze')
    x, z = SITE
    ctx.rcon('tp %s %d %d %d' % (a, x, FEET, z + 4), 'tp %s %d %d %d' % (b, x + 3, FEET, z + 6))
    ctx.step('wait', client=a, ticks=40)
    ctx.rcon('fill %d %d %d %d %d %d minecraft:stone' % (x - 6, PLATFORM, z - 8, x + 6, PLATFORM, z + 7),
             'fill %d %d %d %d %d %d minecraft:air' % (x - 6, PLATFORM + 1, z - 8, x + 6, PLATFORM + 8, z + 7))
    Z.hand(ctx, a, H + 'machine_radar_large')
    ctx.step('view', client=a, pos=[x + 0.5, FEET, z + 4.5], look_at=_lib.face_point((x, PLATFORM, z), 'up'), fly=True, hide_gui=False)
    ctx.step('use', client=a, target=dict(pos=[x, PLATFORM, z], face='up'), after=8)
    ctx.rcon('item replace entity %s hotbar.0 with minecraft:air' % a)
    d = ctx.step('dump', client=a, **{'from': [x - 4, FEET, z - 6], 'to': [x + 4, FEET + 5, z + 4]})
    cores = [tuple(int(c) for c in blk['pos']) for blk in d['blocks'] if blk['block'] == H + 'machine_radar_large' and blk['props'].get('type') == 'core']
    if len(cores) != 1:
        raise RuntimeError('large radar: expected one core, found %s' % cores)
    core = cores[0]
    mx, my, mz = core[0] + MISSILE[0], MISSILE[1], core[2] + MISSILE[2]

    def missile():
        ctx.rcon('forceload add %d %d' % (mx, mz))
        ctx.step('wait', client=a, ticks=40)
        if not ctx.server('execute if entity @e[type=%smissile_generic]' % H, allow_error=True)['result']:
            ctx.rcon('summon %smissile_generic %d %d %d' % (H, mx, my, mz))
    text = CONFIG.read_text(encoding='utf-8')
    if not re.search(r'(?m)^\s*radarLargeRange\s*=\s*3000\s*$', text):
        raise RuntimeError('the server config does not hold radarLargeRange = 3000 at the start')
    missile()
    before = reading(ctx, a, core, 3000, mx, mz, 'range-3000')
    CONFIG.write_text(re.sub(r'(?m)^(\s*radarLargeRange\s*=\s*)\S+', r'\g<1>500', text), encoding='utf-8')
    _lib.server_idle(ctx, a)
    ctx.restart_server()
    Z.setup_world(ctx, a, b)
    ctx.rcon('tick unfreeze', 'tp %s %d %d %d' % (a, x, FEET, z + 4), 'tp %s %d %d %d' % (b, x + 3, FEET, z + 6))
    missile()
    after = reading(ctx, a, core, 500, mx, mz, 'range-500')
    ctx.rcon('kill @e[type=%smissile_generic]' % H, 'forceload remove %d %d' % (mx, mz))
    ok_probe = all(r['want_probe'] in r['probe'] for r in (before, after))
    ok_blip = all(any(r['want_blip'] in t for t in r['blip']) for r in (before, after))
    detail = lambda k: 'at 3000: %s (want %s); at 500: %s (want %s)' % (before[k], before['want_' + k], after[k], after['want_' + k])
    ctx.check(RD + 'mp-large-range-readout', ok_probe, 'radar core %s; readout %s' % (core, detail('probe')))
    ctx.check(RD + 'mp-large-range-blip', ok_blip, 'missile at %s; blip pixel offsets %s / %s; tooltip %s' % ((mx, my, mz), before['blip_at'], after['blip_at'],
                                                                                                         detail('blip')))
    ctx.review(RD + 'mp-large-range-look', 'the radar screen at range 3000, then at 500 after the restart (the missile 400 east, 120 south)',
               [before['pic'], after['pic']])
