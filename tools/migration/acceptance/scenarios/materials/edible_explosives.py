"""Eating the plastic explosive, C4 and cement powder with a hungry player, and feeding a tamed wolf.

Expected (original 1.7.10 / NEO): ModItems.java:2145-2146 gives ingot_semtex and ingot_c4 ItemLemon(4, 5, true) (4 food, wolf food) and :2305 powder_cement
ItemLemon(2, 0.5F, false) (2 food, not wolf food), :3589 glyphid_meat ItemLemon(3, 0.5F, true); NEO's items carry the same food properties without effects
(Goal33DGameTests.edible_explosives, glyphid_meat). Played for real in survival mode: the hunger effect empties the food bar to 12 or less, each item is eaten by
holding the use key (hold 40 ticks) and the food level read on the server rises by 4, 4, 2 (a point less is accepted: exhaustion keeps running); then a tamed wolf
(no AI, health 4) is fed each item with the use key aimed at it: plastic explosive, C4 and glyphid meat heal it, cement powder does not.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='materials.edible_explosives',
    feature='materials',
    title='Eating plastic explosive, C4 and cement powder, and feeding a tamed wolf',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

G = _lib.FLAT_FEET
H = _lib.H
X0, Z0 = 2300, 0
# item, food points, wolf food
EATEN = ((H + 'ingot_semtex', 4, True), (H + 'ingot_c4', 4, True), (H + 'powder_cement', 2, False))
WOLF_ONLY = ((H + 'glyphid_meat', 3, True),)
WOLF = '@e[type=minecraft:wolf,distance=..6,limit=1]'


def expectations():
    return [dict(id='materials.edible-explosives-eat-wolf',
                 text='a hungry survival player eating plastic explosive, C4 and cement powder gains 4, 4 and 2 food, and a tamed wolf at 4 health is healed by plastic explosive, C4 '
                      'and glyphid meat and not by cement powder',
                 source='original ModItems.java:2145-2146,2305,3589; NEO NtmItems food properties, Goal33DGameTests.edible_explosives')]


def food(ctx):
    return int(_lib.data_value(ctx.server('data get entity @p foodLevel')['messages'][-1]))


def wolf_health(ctx):
    # the server step's own command source stands at the world origin, so the selector's distance is taken from the player
    return float(_lib.data_value(ctx.server('execute as @p at @s run data get entity %s Health' % WOLF)['messages'][-1]))


def hold_item(ctx, item):
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with %s 1' % item)
    ctx.step('wait', ticks=4)


DIFFICULTIES = ('peaceful', 'easy', 'normal', 'hard')


def run(ctx):
    """The scenario changes the world's difficulty (a peaceful world keeps the food bar full); the one it found is set again at the end, whatever happens."""
    start = ctx.server('difficulty')['result']   # the command's result value is the difficulty id
    try:
        play(ctx)
    finally:
        if start in range(len(DIFFICULTIES)):
            ctx.step('cmd', command='difficulty %s' % DIFFICULTIES[start], allow_fail=True)


def play(ctx):
    eid = 'materials.edible-explosives-eat-wolf'
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    # a peaceful world keeps the food bar full, whatever the hunger effect does
    ctx.step('cmd', command='difficulty normal')
    ctx.step('cmd', command='gamemode survival')
    ctx.step('cmd', command='effect give @s minecraft:hunger 60 200 true')
    level = 20
    for _ in range(12):
        ctx.step('wait', ticks=20)
        level = food(ctx)
        if level <= 12:
            break
    ctx.step('cmd', command='effect clear @s minecraft:hunger')
    rows, ok = [], level <= 12
    for item, points, _wolf in EATEN:
        hold_item(ctx, item)
        before = food(ctx)
        ctx.step('use', hold=40, after=6)
        ctx.step('wait', ticks=6)
        after = food(ctx)
        held = ' '.join(ctx.server('data get entity @p SelectedItem', allow_error=True)['messages'])   # an eaten last item leaves no SelectedItem to read
        gained = after - before
        good = gained >= points - 1 and gained <= points and item.split(':')[1] not in held
        ok = ok and good
        rows.append('%s: food %d -> %d (want +%d), item used up %s' % (item, before, after, points, item.split(':')[1] not in held))
    ctx.step('cmd', command='gamemode creative')
    ctx.step('cmd', command='difficulty peaceful')
    reply = ' '.join(ctx.server('data get entity @p UUID')['messages'][-1:])
    uuid = reply[reply.index('[I;'):reply.index(']') + 1]
    ctx.step('cmd', command='gamerule doMobSpawning false')
    wolves = []
    for item, _points, heals in EATEN + WOLF_ONLY:
        ctx.step('cmd', command='kill @e[type=minecraft:wolf]', allow_error=True)   # the first pass has no wolf to kill
        ctx.step('cmd', command='summon minecraft:wolf %f %d %f {NoAI:1b,Health:4f,Owner:%s}' % (X0 + 0.5, G, Z0 + 2.0, uuid))
        ctx.step('wait', ticks=6)
        hold_item(ctx, item)
        ctx.step('view', pos=[X0 + 0.5, G, Z0 - 0.5], look_at=[X0 + 0.5, G + 0.5, Z0 + 2.0], fly=False, hide_gui=False)
        ctx.step('use', after=6)
        ctx.step('wait', ticks=10)
        health = wolf_health(ctx)
        good = (health > 4.0) == heals
        ok = ok and good
        wolves.append('%s: wolf health 4 -> %g (heals %s)' % (item, health, heals))
    ctx.check(eid, ok, 'food before eating %d; ' % level + '; '.join(rows) + '; ' + '; '.join(wolves))
