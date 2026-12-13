"""TG-27: the hud step after a view step that hid the GUI (1.1B, HudRecorder.java:58-78).

A view step hides the GUI unless told otherwise (Steps.java:476) and a hidden GUI draws no HUD text, so a hud read after it
used to come back empty. Since 1.1B the hud step, finding no screen open and the GUI hidden and not told hide_gui: true,
shows the GUI for the frames it reads and hides it again (gui_shown_for_read). Not a gameplay check: the executor's own
behaviour, read with an action-bar text sent just before each read.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='acceptance-executor.hud-hidden-gui',
    feature='acceptance-executor',
    title='Executor: a hud read after a view that hid the GUI shows the GUI for the read and hides it again',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

G = -60
X0, Z0 = 7600, 0
E = 'acceptance-executor.hud-hidden-gui-'


def expectations():
    return [
        dict(id=E + 'shown-for-read', source='executor (HudRecorder.java:58-78)',
             text='after a view step with its default (GUI hidden) and no screen open, a hud step without hide_gui reports '
                  'gui_shown_for_read true and reads the action-bar text sent just before'),
        dict(id=E + 'hidden-again', source='executor (HudRecorder.java:58-78)',
             text='the GUI is hidden again after that read: the next hud step with hide_gui: true reports gui_shown_for_read '
                  'false, hide_gui true, and reads no action-bar text'),
        dict(id=E + 'shown-view', source='executor (Steps.java:476)',
             text='after a view step with hide_gui: false, a hud step reports gui_shown_for_read false (nothing to show) and '
                  'reads the action-bar text'),
    ]


def probe(ctx, **spec):
    ctx.step('cmd', command='title @s actionbar "%s"' % _lib.HUD_PROBE)
    hud = ctx.step('hud', frames=6, **spec)
    read = any(_lib.HUD_PROBE in t['text'] for t in hud['texts'])
    return hud, read


def summary(hud, read):
    return 'gui_shown_for_read %s, hide_gui at the end of the read %s, screen %s, probe read %s, %d texts' % (
        hud.get('gui_shown_for_read'), hud.get('hide_gui'), hud.get('screen'), read, len(hud['texts']))


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    ctx.step('view', pos=[X0 + 0.5, G, Z0 + 0.5], pitch=0.0, yaw=0.0, fly=False)
    hud, read = probe(ctx)
    ctx.check(E + 'shown-for-read', hud.get('gui_shown_for_read') is True and read, summary(hud, read))
    hud2, read2 = probe(ctx, hide_gui=True)
    ctx.check(E + 'hidden-again', hud2.get('gui_shown_for_read') is False and hud2.get('hide_gui') is True and not read2,
              summary(hud2, read2))
    ctx.step('view', pos=[X0 + 0.5, G, Z0 + 0.5], pitch=0.0, yaw=0.0, fly=False, hide_gui=False)
    hud3, read3 = probe(ctx)
    ctx.check(E + 'shown-view', hud3.get('gui_shown_for_read') is False and read3, summary(hud3, read3))
