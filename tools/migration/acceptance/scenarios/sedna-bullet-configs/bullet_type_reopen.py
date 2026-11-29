"""A 12 gauge gun's loaded ammo type survives leaving the world and opening it again, in the saved data and on the HUD.

Expected (original 1.7.10 / NEO): a single-type magazine saves its bullet config by name under "magtype" + the magazine index and its count under
"magcount" + index (original MagazineSingleTypeBase.java:21,40-54; NEO MagazineSingleTypeBase.java:KEY_MAG_TYPE, getType/setType), so the
Mareslegs (magazine index 0, capacity 6, every 12 gauge config accepted) is given the data magtype0 "g12_slug" and magcount0 3 by command; this scenario shows that the
custom data and the count are still there, and the HUD still shows "3 / 6", after a save and load of the world. It does not show that the name is resolved to the slug type
(the value read is the string the scenario wrote); the resolution and the unknown-name fallback are the GameTests' (Goal33CSaveFormatGameTests).
Read from the server's copy of the held item (custom data) and from the client's HUD before and after the reopen.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='sedna-bullet-configs.bullet_type_reopen',
    feature='sedna-bullet-configs',
    title='The Mareslegs magazine data (type name and count) is the same after leaving and opening the world',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
TYPE = 'g12_slug'
COUNT = 3
CAPACITY = 6


def expectations():
    return [dict(id='sedna-bullet-configs.bullet-type-reopen',
                 text='a Mareslegs given with the data magtype0 "g12_slug" and magcount0 3 keeps both in its custom data on the server and shows the ammo line "3 / 6" on the HUD, '
                      'and the same after leaving and opening the world (only the data and the count are shown to survive; how a name is resolved to a bullet type is the GameTest\'s)',
                 source='original MagazineSingleTypeBase.java:21,40-54; NEO MagazineSingleTypeBase.java (KEY_MAG_TYPE, getType, setType)')]


def read(ctx):
    """(magtype0, magcount0, ammo texts on the HUD) of the held gun."""
    reply = ' '.join(ctx.server('data get entity @p SelectedItem')['messages'])
    t = re.search(r'magtype0:\s*"([^"]*)"', reply)
    c = re.search(r'magcount0:\s*(\d+)', reply)
    ctx.step('wait', ticks=10)
    texts = [x['text'] for x in ctx.step('hud', frames=10)['texts']]
    return (t.group(1) if t else None, int(c.group(1)) if c else None, [x for x in texts if re.search(r'\d+\s*/\s*\d+', x)])


def run(ctx):
    eid = 'sedna-bullet-configs.bullet-type-reopen'
    _lib.setup_world(ctx, freeze=False)
    # the ammo line is part of the HUD; a view step sets F1 and the previous scenario's last view may have hidden it
    ctx.step('view', pos=[0.5, _lib.FLAT_FEET, 0.5], pitch=0.0, yaw=0.0, fly=False, hide_gui=False)
    ctx.step('cmd', command='gamemode survival')
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with %sgun_maresleg[minecraft:custom_data={magtype0:"%s",magcount0:%d}]' % (H, TYPE, COUNT))
    ctx.step('wait', ticks=10)
    first = read(ctx)
    _lib.reopen(ctx, ticks=40)
    second = read(ctx)
    line = '%d / %d' % (COUNT, CAPACITY)

    def good(r):
        return r[0] == TYPE and r[1] == COUNT and any(re.search(r'\b%d\s*/\s*%d\b' % (COUNT, CAPACITY), t) for t in r[2])
    ctx.check(eid, good(first) and good(second), 'before: type %s, count %s, HUD %s; after the reopen: type %s, count %s, HUD %s (want %s "%s")' % (
        first[0], first[1], first[2], second[0], second[1], second[2], TYPE, line))
