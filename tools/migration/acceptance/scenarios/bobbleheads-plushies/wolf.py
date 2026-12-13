"""The WOLF bobblehead the original added (the 25th bobblehead, meta 24): placed by hand, its screen's texts, and pictures of the
screen and of the figure with its texture.

Expected (original 1.7.10 / NEO): BlockBobble.BobbleType WOLF with name "Wolf", label "WolfEclipses", contribution "Multiblock placement
overlay, QMAW pages,$and various GUI and QoL Improvements", inscription "I <3 Lappland", skin layers on (original BlockBobble.java; NEO
BobbleBlock.java:137); its texture is textures/models/trinkets/wolfeclipses.png (NEO RenderBobble.java:73,119). Right-clicking a bobblehead
opens its screen (original GUIScreenBobble; NEO BobbleScreen.java:54-90), whose texts are hard-coded English in both versions, also in a
Chinese client: the title "Nuclear Tech Commemorative Bobblehead", the name, "Has contributed", the contribution lines, "On the bottom
is the following inscription:" and the inscription.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='bobbleheads-plushies.wolf',
    feature='bobbleheads-plushies',
    title='WOLF bobblehead: placed by hand, its screen texts, pictures of the screen and of the figure',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3200, 0
WOLF = H + 'bobblehead[hbmsntm:meta=24]'
TEXTS = ['Nuclear Tech Commemorative Bobblehead', 'Wolf', 'Has contributed', 'Multiblock placement overlay, QMAW pages,',
         'and various GUI and QoL Improvements', 'On the bottom is the following inscription:', 'I <3 Lappland']
B = 'bobbleheads-plushies.'


def expectations():
    return [dict(id=B + 'wolf-screen', text='the WOLF bobblehead placed by hand keeps meta 24, and right-clicking it opens BobbleScreen, which draws %s'
                 % TEXTS, source='original BlockBobble.java (BobbleType.WOLF), GUIScreenBobble; NEO BobbleBlock.java:137, BobbleScreen.java:54-90'),
            dict(id=B + 'wolf-look', text='pictures: the WOLF screen, and the figure on the ground from the front and from a corner, wearing the '
                 'wolfeclipses texture (compare with the original\'s textures/models/trinkets/wolfeclipses.png) with its label plate',
                 source='original RenderBobble; NEO RenderBobble.java:73,119')]


def run(ctx):
    _lib.setup_world(ctx)
    _lib.go_near(ctx, X0, G, Z0)
    _v11i.hotbar(ctx, [WOLF])
    ctx.step('key', key='key.keyboard.1', action='tap', after=2)
    ctx.step('view', pos=[X0 + 0.5, G, Z0 + 3.5], look_at=[X0 + 0.5, G - 0.5, Z0 + 0.5], fly=False, hide_gui=False)
    ctx.step('use', target=dict(pos=[X0, G - 1, Z0], face='up'), after=6)
    meta = _lib.is_block(ctx, (X0, G, Z0), H + 'bobblehead[meta=24]')
    pics = []
    for name, eye in (('front', [X0 + 0.5, G + 0.6, Z0 + 1.6]), ('corner', [X0 + 1.6, G + 0.9, Z0 + 1.6])):
        ctx.step('view', pos=eye, look_at=[X0 + 0.5, G + 0.35, Z0 + 0.5], fly=True, hide_gui=True)
        ctx.step('wait', ticks=4)
        pics.append(_v11i.shot(ctx, 'wolf-' + name))
    _lib.empty_hand(ctx)
    _lib.use_center(ctx, (X0, G, Z0), 'south', [X0 + 0.5, G, Z0 + 2.0], after=6, fly=True)
    screen = ctx.step('screen', expect='BobbleScreen', allow_fail=True)
    hud = ctx.step('hud', frames=4)
    drawn = [t['text'] for t in hud.get('texts', [])]
    pics.insert(0, _v11i.shot(ctx, 'wolf-screen'))
    ctx.step('close', allow_fail=True)
    missing = [t for t in TEXTS if not any(t in d for d in drawn)]
    ctx.check(B + 'wolf-screen', meta and screen.get('status') == 'ok' and not missing,
              'placed with meta 24 %s; screen %s; texts missing %s (drawn %s)' % (meta, screen.get('screen') or screen.get('reason'), missing, drawn[:20]))
    ctx.review(B + 'wolf-look', 'the WOLF screen, then the figure from the front (1.1 blocks south) and from the south-east corner', pics)
