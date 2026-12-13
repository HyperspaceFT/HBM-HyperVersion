"""The centrifuge's upgrade hint the original added to its screen: a small star icon at the top right that, hovered, lists the
upgrades the machine takes.

Expected (original 1.7.10 / NEO): GUIMachineCentrifuge draws an info icon at (160, 16) and, while the cursor is on its 8 x 8 box, the
lines "Acceptable Upgrades:", " * Speed: Stacks to level 3", " * Power-Saving: Stacks to level 3", " * Overdrive: Stacks to level 3"
(original GUIMachineCentrifuge.java:31-40; NEO MachineCentrifugeScreen.java:25-33,62, the box InfoScreen.java:38-43; Chinese
container.upgrade*). The machine takes exactly these three, up to level 3 (NEO MachineCentrifugeBlockEntity.java:426-432).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='centrifuge.upgrade_tip',
    feature='centrifuge',
    title='Centrifuge screen: the upgrade hint icon and its hover lines',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3400, 0
LINES = ['可用升级：', '速度：最多叠加至 3 级', '节能：最多叠加至 3 级', '超频：最多叠加至 3 级']
C = 'centrifuge.'


def expectations():
    return [dict(id=C + 'upgrade-tip', text='hovering the icon at (160..167, 17..24) of the centrifuge screen draws the four lines %s (formatting codes aside), and '
                 'hovering 12 pixels to its left draws none of them' % LINES, source='original GUIMachineCentrifuge.java:31-40; NEO MachineCentrifugeScreen.java:25-33'),
            dict(id=C + 'upgrade-tip-look', text='picture of the hovered hint: a small blue star at the top right of the screen, the bold title line and three '
                 'lines with the upgrade names in red, blue and grey', source='original GUIMachineCentrifuge.java:31-40')]


def plain(text):
    out, skip = [], False
    for ch in text:
        if skip:
            skip = False
        elif ch == '§':
            skip = True
        else:
            out.append(ch)
    return ''.join(out)


def run(ctx):
    _lib.setup_world(ctx)
    _lib.go_near(ctx, X0, G, Z0)
    cells, core, _ = _v11i.place_multi(ctx, H + 'machine_centrifuge', X0, Z0)
    if core is None:
        raise RuntimeError('the centrifuge was not placed: %s' % cells)
    south = max(p[2] for p in cells)
    hud = _lib.open_gui(ctx, (core[0], core[1], south), 'south', [core[0] + 0.5, G, south + 2.5], 'MachineCentrifugeScreen', center=True, fly=True)
    ctx.step('hover', at=[hud['gui_left'] + 164, hud['gui_top'] + 21], frames=3)
    on = [plain(t) for t in _v11i.tooltip_texts(ctx.step('hud', frames=3))]
    pic = _v11i.shot(ctx, 'centrifuge-upgrade-tip')
    ctx.step('hover', at=[hud['gui_left'] + 152, hud['gui_top'] + 21], frames=3)
    off = [plain(t) for t in _v11i.tooltip_texts(ctx.step('hud', frames=3))]
    ctx.step('close', allow_fail=True)
    found = [any(want in t for t in on) for want in LINES]
    ctx.check(C + 'upgrade-tip', all(found) and not any(want in t for t in off for want in LINES),
              'on the icon %s; beside it %s' % (on, off), [pic])
    ctx.review(C + 'upgrade-tip-look', 'the centrifuge screen with the cursor on the icon at the top right', [pic])
