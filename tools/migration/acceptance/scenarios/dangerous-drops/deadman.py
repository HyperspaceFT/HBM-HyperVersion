"""The dead man's switch on a real player: the switch is linked to a miner's charge by a sneaking right-click, the player turns to
survival and dies by /kill holding it, and the charge goes off while the switch is neither dropped nor kept; after the respawn the
inventory has no switch and the other item the player carried was dropped as usual.

Expected (original 1.7.10 / NEO): a sneaking right-click with the switch on a block stores the block's position (original
ItemDetonatorDeadman / ItemDangerousDrop; NEO DangerousDropItem.java:200-219); when a player holding a linked switch dies, the IBomb
block at that position explodes and the switch's slot is emptied before the drops are made (original ModEventHandler.java:381-389,
onLivingDeath; NEO NtmEventHandler.java:85-105). The GameTest of the same rule uses a mock player and keepInventory; here the server's
own player dies with keepInventory off.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='dangerous-drops.deadman',
    feature='dangerous-drops',
    title='Dead man\'s switch on the real player: linked by sneak-use, /kill in survival sets off the charge, no switch dropped or kept',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 7200, 0
SWITCH = H + 'detonator_deadman'
D = 'dangerous-drops.'


def expectations():
    return [dict(id=D + 'deadman-link', text='a sneaking right-click with the switch on the miner\'s charge stores its x, y, z in the switch',
                 source='original ItemDangerousDrop (deadman); NEO DangerousDropItem.java:200-219'),
            dict(id=D + 'deadman-death', text='after /kill in survival with keepInventory off: the charge cell and the dirt above it are air (it exploded), no '
                 'dead man\'s switch lies anywhere as an item, the stick the player carried lies on the ground between the charge and the death spot, and after the respawn the '
                 'inventory holds no switch', source='original ModEventHandler.java:381-389; NEO NtmEventHandler.java:85-105')]


def ground_items(ctx):
    """{item id: [positions]} of the item entities between the charge and the death spot, read with the world frozen."""
    ctx.server('tick freeze')
    box = 'type=minecraft:item,x=%d,y=%d,z=%d,dx=32,dy=24,dz=32' % (X0 - 4, G - 4, Z0 - 16)
    n = ctx.server('execute if entity @e[%s]' % box, allow_error=True)['result'] or 0
    found = {}
    for _ in range(n):
        one = '@e[%s,tag=!v11i_seen,sort=arbitrary,limit=1]' % box
        text = ' '.join(ctx.server('data get entity %s' % one, allow_error=True).get('messages') or [])
        m = re.search(r'Item: \{[^}]*id: "([^"]+)"', text)
        pos = re.search(r'Pos: \[([-0-9.d, ]+)\]', text)
        found.setdefault(m.group(1) if m else '?', []).append(pos.group(1).replace('d', '') if pos else '?')
        ctx.server('tag %s add v11i_seen' % one, allow_error=True)
    ctx.server('tick unfreeze')
    return found


def die_holding(ctx):
    """Survival, /kill from the server, 40 ticks; returns (player position before, inventory before)."""
    ctx.step('cmd', command='gamemode survival')
    ctx.step('wait', ticks=5)
    where = _lib.data_value(ctx.server('data get entity @p Pos')['messages'][-1])
    carried = sorted((k, e['id'], e['count']) for k, e in _lib.inventory(ctx).items())
    ctx.server('kill @p')
    ctx.step('wait', ticks=40)
    return where, carried


def respawn(ctx):
    ctx.step('widget', text='重生', after=20, allow_fail=True)
    ctx.step('wait', ticks=20)
    ctx.step('cmd', command='gamemode creative', allow_fail=True)


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    ctx.step('cmd', command='gamerule keepInventory false')
    _lib.go_near(ctx, X0, G, Z0)
    bomb = (X0, G, Z0)
    ctx.step('cmd', command='setblock %d %d %d %sdet_miner' % (bomb + (H,)))
    ctx.step('cmd', command='setblock %d %d %d minecraft:dirt' % (bomb[0], G + 1, bomb[2]))
    ctx.server('clear @p', allow_error=True)
    _v11i.hotbar(ctx, [SWITCH, 'minecraft:stick'])
    ctx.step('key', key='key.keyboard.1', action='tap', after=2)
    _lib.use_on(ctx, bomb, 'south', [X0 + 0.5, G, Z0 + 2.5], crouch=True)
    inv = _lib.inventory(ctx)
    data = ((inv.get(0) or {}).get('components') or {}).get('minecraft:custom_data') or {}
    linked = (data.get('x'), data.get('y'), data.get('z')) == bomb
    ctx.check(D + 'deadman-link', linked, 'switch slot 0: %s' % inv.get(0))
    # die 12 blocks away, out of the charge's blast
    ctx.step('view', pos=[X0 + 12.5, G, Z0 + 0.5], look_at=[X0 + 0.5, G, Z0 + 0.5], fly=False, hide_gui=False)
    where, carried = die_holding(ctx)
    found = ground_items(ctx)
    exploded = _lib.is_block(ctx, bomb, 'minecraft:air') and _lib.is_block(ctx, (bomb[0], G + 1, bomb[2]), 'minecraft:air')
    switches = ctx.server('execute if entity @e[type=minecraft:item,nbt={Item:{id:"%s"}}]' % SWITCH, allow_error=True)['result'] or 0
    sticks = len(found.get('minecraft:stick', []))
    screen = ctx.step('screen', allow_fail=True).get('screen')
    pic = _v11i.shot(ctx, 'death-screen')
    respawn(ctx)
    after = _lib.inventory(ctx)
    kept = [e['id'] for e in after.values() if e['id'] == SWITCH]
    # control: the same death holding only a stick, no switch, to tell a lost drop of the switch's death apart from a lost drop of any death here
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
    ctx.server('tag @e remove v11i_seen', allow_error=True)
    ctx.step('view', pos=[X0 + 12.5, G, Z0 + 0.5], look_at=[X0 + 0.5, G, Z0 + 0.5], fly=False, hide_gui=False)
    _v11i.hotbar(ctx, ['minecraft:air', 'minecraft:stick'])
    c_where, c_carried = die_holding(ctx)
    c_found = ground_items(ctx)
    respawn(ctx)
    control = 'control death holding only a stick at %s (carrying %s): sticks on the ground %d' % (c_where, c_carried, len(c_found.get('minecraft:stick', [])))
    ctx.check(D + 'deadman-death', linked and exploded and switches == 0 and sticks >= 1 and not kept,
              'player at %s before the kill carrying %s; charge and dirt air %s; switch items in the world %d; sticks around the charge and the death '
              'spot %d; item entities there by item (positions) %s; screen at death %s; switches after the respawn %s; %s' % (
                  where, carried, exploded, switches, sticks, {k: (len(v), v[:3]) for k, v in found.items()}, screen, kept, control), [pic])
