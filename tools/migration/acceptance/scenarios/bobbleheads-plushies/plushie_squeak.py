"""Plushie squeak volume: a plain right-click on a placed plushie makes the server play the squeaky toy sound at volume 0.25, and the
client's sound engine receives it with that volume.

Expected (original 1.7.10 / NEO):
- BlockPlushie.onBlockActivated on the server plays the plushie sound at volume 0.25, pitch 1.0 for every plushie but the Hundun one, which
  howls at volume 100 (original BlockPlushie.java:104-108); NEO PlushieBlock.useWithoutItem plays block.squeaky_toy at 0.25F, the Hundun howl at 100F
  (PlushieBlock.java:96-100), through level.playSound(null, ...), so the clicking client receives it like any other player.
- The executor's `sounds` step records every sound that reaches the client's sound engine with the instance's volume and pitch, so the volume the
  server sent is read there; the client's master volume does not change the instance's own volume. Without an audio device nothing is recorded
  and the row is not run (a gap, not silence).
The right-click is real (the use key through the mouse handler) with an empty hand, aimed at the plushie from three blocks away.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='bobbleheads-plushies.plushie_squeak',
    feature='bobbleheads-plushies',
    title='Plushie squeak: a right-click plays the squeaky toy sound at volume 0.25',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=True),
)

G = _lib.FLAT_FEET
H = _lib.H
X0, Z0 = 2100, 0
# subtype property -> name (PlushieBlock.PlushieType order: YOMI, NUMBERNINE, HUNDUN, DERG)
TYPES = ((0, 'yomi'), (1, 'numbernine'), (3, 'derg'))
HUNDUN = (2, 'hundun')
VOLUME = 0.25
BP = 'bobbleheads-plushies.'


def expectations():
    return [dict(id=BP + 'plushie-squeak-volume',
                 text='right-clicking a placed Yomi, Number Nine and Dragon plushie with an empty hand each makes the client receive one block.squeaky_toy sound '
                      'at volume 0.25 and pitch 1.0 (the Hundun plushie howls at 100 and is only recorded)',
                 source='original BlockPlushie.java:104-108; NEO PlushieBlock.java:96-100')]


def click(ctx, subtype, x):
    """Places the plushie of `subtype` at (x, G, Z0), right-clicks it with the sound recording on; returns (events, hit)."""
    pos = (x, G, Z0)
    ctx.step('cmd', command='setblock %d %d %d %splushie[subtype=%d,direction=0]' % (x, G, Z0, H, subtype))
    _lib.placed(ctx, 6)
    ctx.step('sounds', action='start')
    r = _lib.use_center(ctx, pos, 'south', [x + 0.5, G, Z0 + 3.0], after=4)
    ctx.step('wait', ticks=12)
    snd = ctx.step('sounds', action='stop')
    events = [s for s in snd.get('sounds', []) if 'squeaky_toy' in s['event'] or 'hunduns_magnificent_howl' in s['event']]
    return events, (r.get('hit') or {}).get('pos'), snd.get('engine_loaded', True), pos


def run(ctx):
    eid = BP + 'plushie-squeak-volume'
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    _lib.empty_hand(ctx)
    rows, loaded = [], True
    for i, (subtype, name) in enumerate(TYPES + (HUNDUN,)):
        events, hit, engine, pos = click(ctx, subtype, X0 + 3 * i)
        loaded = loaded and engine
        rows.append((name, events, hit == list(pos), subtype == HUNDUN[0]))
    if not loaded:
        ctx.not_run(eid, 'the sound engine is not loaded (no audio device): a gap, not silence')
        return
    detail = '; '.join('%s: hit the plushie %s, sounds %s' % (name, hit, [(s['event'], round(s['volume'], 3), round(s['pitch'], 2)) for s in events])
                       for name, events, hit, _ in rows)
    ok = all(hit and len(events) == 1 and 'squeaky_toy' in events[0]['event'] and abs(events[0]['volume'] - VOLUME) < 1e-3
             and abs(events[0]['pitch'] - 1.0) < 1e-3 for name, events, hit, hundun in rows if not hundun)
    ctx.check(eid, ok, detail)
