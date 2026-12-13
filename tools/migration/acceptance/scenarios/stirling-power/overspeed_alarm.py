"""The steel Stirling engine's overspeed alarm, heard on the client: the engine on a firebox is driven past its 1,500 TU limit and the
sounds reaching the client's sound engine are recorded window by window until its gear flies off.

Expected (original 1.7.10 / NEO): while the heat pulled in a tick exceeds maxHeat() (1,500 for the steel engine) the engine counts
overspeed up by one per tick; the cooldown counts down first in each tick, and once overspeed is above 60 with the cooldown at 0 it
sets the cooldown to 100 and plays block.warnOverspeed (NEO block.warn_overspeed) at volume 2.0, pitch 1.0, one block over the core;
above 300 (overspeedLimit) the gear is thrown (original TileEntityStirling.java:42,80-88,90; NEO MachineStirlingBlockEntity.java:30,
72-87). From a fresh engine (overspeed 0, cooldown 0) that is an alarm on the 61st, 161st and 261st overspeed tick, three in all, and
the gear leaves on the 301st, a tick with the cooldown at 60 and no alarm.

Heat: the engine pulls 10 % of the heat stored in the block below each tick (NEO MachineStirlingBlockEntity.tryPullHeat; original
TileEntityStirling.tryPullHeat). No heater holds more than 1,500 TU a tick on its own (a coal firebox adds 200 a tick, the electric
heater 1,000 at setting 10), so the firebox's stored heat is set by command (预写) before each window of at most five ticks: 30,000
gives 3,000, 2,700, 2,430, 2,187, 1,968 TU over five ticks, all above the limit; the last tick gets 16,000 (1,600 TU, as the
GameTest V11GGameTests.stirling_steel_overspeed). The world is frozen and stepped with /tick step, so each window's ticks are exact;
the alarm ticks 61, 161, 261 and the gear tick 301 are windows of one tick. The sound recording runs per window, so each recorded
alarm is attributed to its window. Without an audio device nothing is recorded and the rows are not run (a gap, not silence).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='stirling-power.overspeed_alarm',
    feature='stirling-power',
    title='Steel Stirling engine overspeed: the alarm at volume 2.0, pitch 1.0 after 60 ticks and every 100 ticks until the gear flies off',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 4400, 0
S = 'stirling-power.'
ALARM = H + 'block.warn_overspeed'
ALARM_TICKS = (61, 161, 261)
BREAK_TICK = 301
WINDOW = 5
REFILL = 30_000
LAST = 16_000


def expectations():
    return [dict(id=S + 'overspeed-alarm', text='the steel engine above 1,500 TU a tick: the client receives hbmsntm:block.warn_overspeed at volume 2.0, '
                 'pitch 1.0, exactly three times, on overspeed ticks 61, 161 and 261 (the first after 60 ticks of overspeed, then every 100), and '
                 'in no other tick from the first overspeed tick to the one that throws the gear',
                 source='original TileEntityStirling.java:80-88; NEO MachineStirlingBlockEntity.java:72-83'),
            dict(id=S + 'overspeed-gear-off', text='the same engine still has its gear after 300 ticks of overspeed (overspeed 300) and loses it on the '
                 '301st: hasCog false and a stray steel gear (meta 1) in the world',
                 source='original TileEntityStirling.java:42,90-104; NEO MachineStirlingBlockEntity.java:30,85-87,130-145')]


def windows():
    """(first tick, ticks) of each recording window from overspeed tick 1 to BREAK_TICK."""
    out = []
    t = 1
    marks = sorted(ALARM_TICKS + (BREAK_TICK,))
    for m in marks:
        while t < m:
            n = min(WINDOW, m - t)
            out.append((t, n))
            t += n
        out.append((m, 1))
        t = m + 1
    return out


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    _, fire, _ = _v11i.place_multi(ctx, H + 'heater_firebox', X0, Z0)
    if fire is None:
        raise RuntimeError('the firebox was not placed')
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with %smachine_stirling_steel' % H)
    # the player looks north, so the core lands one block north of the clicked cell (as the firebox's did): click the firebox cell
    # south of its core
    _lib.use_on(ctx, (fire[0], fire[1], fire[2] + 1), 'up', [fire[0] + 0.5, G, fire[2] + 4.5], crouch=True, after=8)
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with minecraft:air')
    d = ctx.step('dump', **{'from': [fire[0] - 3, G + 1, fire[2] - 3], 'to': [fire[0] + 3, G + 3, fire[2] + 3]})
    cores = [b for b in d['blocks'] if b['block'] == H + 'machine_stirling_steel' and b['props'].get('type', 'core') == 'core']
    engine = tuple(int(c) for c in cores[0]['pos']) if cores else None
    if engine is None or (engine[0], engine[1] - 1, engine[2]) != tuple(fire):
        raise RuntimeError('the steel engine core %s is not on the firebox core %s' % (engine, fire))
    start = _lib.block_data(ctx, engine)
    if not start.get('hasCog') or start.get('overspeed', 0) != 0:
        raise RuntimeError('the placed steel engine is not fresh: %s' % {k: start.get(k) for k in ('hasCog', 'overspeed')})
    # stand 10 blocks south, inside the 32-block range of a volume-2.0 sound, out of the gear's blast
    ctx.step('view', pos=[engine[0] + 0.5, G, engine[2] + 10.5], look_at=[engine[0] + 0.5, G + 1, engine[2] + 0.5], fly=False, hide_gui=False)
    ctx.step('cmd', command='tick freeze')
    ctx.step('wait', ticks=5)

    heard = []          # (first tick, ticks, [alarm events])
    other = set()
    engine_loaded = True
    readings = {}
    for first, n in windows():
        heat = LAST if first == BREAK_TICK else REFILL
        ctx.server('data merge block %d %d %d {heatEnergy:%d}' % (fire + (heat,)))
        rec = ctx.step('sounds', action='start')
        engine_loaded = engine_loaded and rec.get('engine_loaded', True)
        _lib.server_steps(ctx, n)
        ctx.step('wait', ticks=3)
        snd = ctx.step('sounds', action='stop').get('sounds', [])
        heard.append((first, n, [s for s in snd if s['event'] == ALARM]))
        other.update(s['event'] for s in snd if s['event'] != ALARM)
        last = first + n - 1
        if last in ALARM_TICKS or last in (BREAK_TICK - 1, BREAK_TICK):
            data = _lib.block_data(ctx, engine)
            readings[last] = dict(hasCog=data.get('hasCog'), overspeed=data.get('overspeed'))
    cogs = ctx.server('execute if entity @e[type=%sstray_cog]' % H, allow_error=True)['result'] or 0
    metas = ctx.server('data get entity @e[type=%sstray_cog,limit=1] meta' % H, allow_error=True).get('messages')
    ctx.step('cmd', command='tick unfreeze')

    alarms = [(first, n, [(round(s['volume'], 3), round(s['pitch'], 3)) for s in ev]) for first, n, ev in heard if ev]
    detail = ('alarm windows (first tick, ticks, [(volume, pitch)]): %s; windows recorded %d (ticks 1-%d); readings by tick %s; other sounds %s; '
              'engine loaded %s' % (alarms, len(heard), BREAK_TICK, readings, sorted(other)[:12], engine_loaded))
    if not engine_loaded:
        ctx.not_run(S + 'overspeed-alarm', 'the client has no sound engine (no audio device): nothing reaches the sound listeners; ' + detail)
    else:
        exact = [first for first, n, ev in heard if ev] == list(ALARM_TICKS) and all(n == 1 and len(ev) == 1 for first, n, ev in heard if ev)
        props = all(abs(s['volume'] - 2.0) < 1e-3 and abs(s['pitch'] - 1.0) < 1e-3 for _, _, ev in heard for s in ev)
        overspeed = all(readings.get(t, {}).get('overspeed') == t for t in ALARM_TICKS)
        ctx.check(S + 'overspeed-alarm', exact and props and overspeed, detail)
    before = readings.get(BREAK_TICK - 1, {})
    after = readings.get(BREAK_TICK, {})
    ctx.check(S + 'overspeed-gear-off', bool(before.get('hasCog')) and before.get('overspeed') == BREAK_TICK - 1 and not after.get('hasCog') and cogs >= 1,
              'after tick %d: %s; after tick %d: %s; stray gears in the world %d, meta %s' % (BREAK_TICK - 1, before, BREAK_TICK, after, cogs, metas))
