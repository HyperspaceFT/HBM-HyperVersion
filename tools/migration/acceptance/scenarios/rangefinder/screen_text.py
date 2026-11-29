"""The rangefinder shows the distance to the block it points at as on-screen text, and nothing when it points at the sky.

Expected (original 1.7.10 / NEO): ItemRangefinder.java:22-39 casts from the eyes along the look vector up to 300 blocks (liquids passed through, no-collision blocks ignored)
and prints the distance truncated to one decimal with "m"; NEO RangefinderItem.use sends it to the client as an InformPlayer (RangefinderItem.java:27-44), which draws it as HUD text for
5 seconds. A stone wall stands with its face 10 blocks south of the player's block centre line, so the eyes (half a block into their own block) are 9.5 blocks from the face and the text is "9.5m".
Right-clicking with the rangefinder looking horizontally at the wall draws "9.5m" (read from the HUD texts); looking straight up draws no "m" distance text.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='rangefinder.screen_text',
    feature='rangefinder',
    title='The rangefinder: the distance text on screen, none at the sky',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

G = _lib.FLAT_FEET
H = _lib.H
X0, Z0 = 2400, 0
DISTANCE = 10
DIST_TEXT = re.compile(r'^\d+(?:\.\d)?m$')


def expectations():
    return [dict(id='rangefinder.screen-text-hud',
                 text='right-clicking the rangefinder at a wall whose face is 9.5 blocks from the eyes draws "9.5m" on the HUD, and looking at the sky draws no distance text',
                 source='original ItemRangefinder.java:22-39; NEO RangefinderItem.java:27-44')]


def distance_texts(ctx):
    return [t['text'] for t in ctx.step('hud', frames=8)['texts'] if DIST_TEXT.match(t['text'].strip())]


def run(ctx):
    eid = 'rangefinder.screen-text-hud'
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:stone' % (X0 - 3, G, Z0 + DISTANCE, X0 + 3, G + 4, Z0 + DISTANCE))
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with %srangefinder' % H)
    _lib.placed(ctx, 6)
    rows = {}
    for label, pitch in (('wall', 0.0), ('sky', -90.0)):
        ctx.step('view', pos=[X0 + 0.5, G, Z0 + 0.5], yaw=0.0, pitch=pitch, fly=False, hide_gui=False)
        ctx.step('wait', ticks=4)
        ctx.step('use', after=4)
        ctx.step('wait', ticks=4)
        rows[label] = distance_texts(ctx)
        ctx.step('wait', ticks=120)
    ok = rows['wall'] == ['%.1fm' % (DISTANCE - 0.5)] and not rows['sky']
    ctx.check(eid, ok, 'at the wall the HUD draws %s (want ["%.1fm"]); at the sky %s (want none)' % (rows['wall'], DISTANCE - 0.5, rows['sky']))
