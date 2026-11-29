"""Dedicated server: a satellite put into orbit with the command is still there after the server restarts, under the same frequency and class.

Expected (original 1.7.10 / NEO): the satellite registry saves each satellite under its frequency with the fixed class id of XSatelliteRegistry
(original XSatelliteRegistry.java:17,23-36; NEO XSatelliteRegistry.java:23-36 with SatelliteSavedData), so a restart brings back the same class under
the same frequency. /ntmsatellites orbit (SatellitesCommand.java:46-66, permission 2) takes the held satellite chip, here the Horizons chip (id 8)
with the frequency in its custom data; /ntmsatellites list prints "<frequency> - <class name>" for every satellite (SatellitesCommand.java:105-110).
Read over RCON before and after the restart; a frequency that is not in the list afterwards, or a different class, fails the row. The save format
with an unknown id is only a GameTest (Goal33CSaveFormatGameTests).
"""
import importlib.util
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

_spec = importlib.util.spec_from_file_location('zirnox_mp_rig', Path(__file__).resolve().parents[1] / 'zirnox-reactor' / 'mp_meltdown.py')
Z = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(Z)

SCENARIO = dict(
    id='satellite-registry.mp_satellite_restart',
    feature='satellite-registry',
    title='Dedicated server: a satellite in orbit survives a server restart',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = Z.H
FREQ = 4242
LISTED = '%d - SatelliteHorizons' % FREQ


def expectations():
    return [dict(id='satellite-registry.save-roundtrip-restart',
                 text='a Horizons satellite put into orbit on frequency 4242 by /ntmsatellites orbit is listed by /ntmsatellites list before and after a dedicated server restart, '
                      'with the same class, and the chip is used up',
                 source='NEO SatellitesCommand.java:46-66,105-110, XSatelliteRegistry.java:23-36, SatelliteSavedData')]


def listing(ctx):
    return ' '.join(ctx.rcon('ntmsatellites list'))


def run(ctx):
    eid = 'satellite-registry.save-roundtrip-restart'
    a, b = list(ctx.channels)
    Z.setup_world(ctx, a, b)
    before = listing(ctx)
    ctx.rcon('item replace entity %s weapon.mainhand with %ssat_gerald[minecraft:custom_data={freq:%d}]' % (a, H, FREQ))
    ctx.step('wait', client=a, ticks=6)
    ctx.rcon('execute as %s run ntmsatellites orbit' % a)
    ctx.step('wait', client=a, ticks=6)
    orbit = listing(ctx)
    held = Z.rcon1(ctx, 'data get entity %s SelectedItem' % a)
    _lib.server_idle(ctx, a)
    ctx.restart_server()
    after = listing(ctx)
    ctx.rcon('ntmsatellites descend %d' % FREQ)
    ok = LISTED not in before and LISTED in orbit and LISTED in after and 'sat_gerald' not in held
    ctx.check(eid, ok, 'before: "%s"; after orbit: "%s"; chip still held: %s; after the restart: "%s"' % (before, orbit, 'sat_gerald' in held, after))
