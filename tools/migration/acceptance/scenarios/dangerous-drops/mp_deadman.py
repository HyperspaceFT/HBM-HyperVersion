"""Dedicated server: the dead man's switch on a real player of a loopback dedicated server, with a second player at the site.

Layout (flat world, feet at y = -60; SITE = (x, z), far from the world spawn so that the respawn does not land there):
- a miner's charge at (x, -60, z) with a dirt block on top (command);
- A stands 2 blocks south, links the switch to the charge by a sneaking right-click, then stands 12 blocks east (out of the blast);
- B (creative) stands 14 blocks west and watches; B keeps the site's chunks loaded while A respawns at the world spawn.

Expected (original 1.7.10 / NEO): a sneaking right-click with the switch on a block stores the block's position (original
ItemDangerousDrop / ItemDetonatorDeadman; NEO DangerousDropItem.java:200-219); when a player holding a linked switch dies, the IBomb
block at that position explodes and the switch's slot is emptied before the drops are made (original ModEventHandler.java:381-389,
onLivingDeath; NEO NtmEventHandler.java:85-105). The single-player scenario dangerous-drops/deadman checks the same rule on the
integrated server; here the death is RCON `kill` on a dedicated server, keepInventory off, and both clients read the result.
"""
import importlib.util
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import common  # noqa: E402

_spec = importlib.util.spec_from_file_location('zirnox_mp_rig', Path(__file__).resolve().parents[1] / 'zirnox-reactor' / 'mp_meltdown.py')
Z = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(Z)

SCENARIO = dict(
    id='dangerous-drops.mp_deadman',
    feature='dangerous-drops',
    title='Dedicated server: dead man\'s switch linked by sneak-use, RCON kill in survival sets off the charge, no switch dropped or kept, B sees it',
    group='mp',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

G = _lib.FLAT_FEET
H = _lib.H
SITE = (240, 40)
SWITCH = H + 'detonator_deadman'
D = 'dangerous-drops.'
EXPECT = [
    ('mp-deadman-link', '专服：A 潜行右键把死人开关点在矿用炸药上，开关里存下炸药的 x、y、z',
     'original ItemDangerousDrop (deadman); NEO DangerousDropItem.java:200-219'),
    ('mp-deadman-death', '专服：A 拿着连好的开关、生存模式、keepInventory 关，RCON kill：炸药格与上面的泥土都成了空气（炸了）；世界里没有死人开关的掉落物；'
     'A 带的木棍照常掉在死亡点附近；A 重生后背包里没有开关',
     'original ModEventHandler.java:381-389; NEO NtmEventHandler.java:85-105'),
    ('mp-deadman-client-b', '专服：站在现场附近的 B 的客户端读到的炸药格与泥土格同服务端一样是空气，A 的客户端在重生之后回到世界',
     'NEO NtmEventHandler.java:85-105'),
]


def expectations():
    return [dict(id=D + k, text=t, source=s) for k, t, s in EXPECT]


def ground_items(ctx, center, radius):
    """{item id: [positions]} of the item entities within `radius` of center, read on the server with the world frozen."""
    ctx.rcon('tick freeze')
    sel = 'type=minecraft:item,x=%d,y=%d,z=%d,distance=..%d' % (center[0], center[1], center[2], radius)
    n = Z.entity_count(ctx, '@e[%s]' % sel)
    found = {}
    for _ in range(n):
        one = '@e[%s,tag=!mp_dm_seen,sort=arbitrary,limit=1]' % sel
        text = Z.rcon1(ctx, 'data get entity %s' % one)
        m = re.search(r'Item: \{[^}]*id: "([^"]+)"', text)
        pos = re.search(r'Pos: \[([-0-9.d, ]+)\]', text)
        found.setdefault(m.group(1) if m else '?', []).append(pos.group(1).replace('d', '') if pos else '?')
        ctx.rcon('tag %s add mp_dm_seen' % one)
    ctx.rcon('tick unfreeze')
    return found


def run(ctx):
    a, b = list(ctx.channels)
    Z.setup_world(ctx, a, b)
    x, z = SITE
    bomb = (x, G, z)
    dirt = (x, G + 1, z)
    ctx.rcon('tick unfreeze', 'gamerule keepInventory false',
             'fill %d %d %d %d %d %d minecraft:air' % (x - 16, G, z - 6, x + 16, G + 4, z + 6),
             'kill @e[type=minecraft:item,x=%d,y=%d,z=%d,distance=..60]' % (x, G, z))
    # B first, so the site stays loaded while A is away; B creative takes no harm from the charge
    ctx.step('view', client=b, pos=[x - 13.5, G, z + 0.5], look_at=[x + 0.5, G + 0.5, z + 0.5], fly=True, hide_gui=False)
    ctx.step('view', pos=[x + 0.5, G, z + 2.5], look_at=[x + 0.5, G + 0.5, z + 0.5], fly=False, hide_gui=False)
    ctx.step('wait', ticks=10)
    ctx.rcon('setblock %d %d %d %sdet_miner' % (bomb + (H,)), 'setblock %d %d %d minecraft:dirt' % dirt)
    ctx.rcon('item replace entity %s hotbar.0 with %s' % (a, SWITCH), 'item replace entity %s hotbar.1 with minecraft:stick' % a)
    ctx.step('key', key='key.keyboard.1', action='tap', after=4)
    use = _lib.use_on(ctx, bomb, 'south', [x + 0.5, G, z + 2.5], crouch=True)
    inv = _lib.inventory(ctx, a)
    data = ((inv.get(0) or {}).get('components') or {}).get('minecraft:custom_data') or {}
    linked = (data.get('x'), data.get('y'), data.get('z')) == bomb
    ctx.check(D + 'mp-deadman-link', linked, 'use hit %s; A slot 0: %s' % (use.get('hit'), inv.get(0)), ['rcon log', 'use seq %s' % use['seq']])

    # A dies 12 blocks east, out of the charge's blast, in survival
    ctx.step('view', pos=[x + 12.5, G, z + 0.5], look_at=[x + 0.5, G + 0.5, z + 0.5], fly=False, hide_gui=False)
    ctx.rcon('gamemode survival %s' % a)
    ctx.step('wait', ticks=10)
    where = Z.server_positions(ctx, a)
    carried = sorted(_lib.inventory_counts(ctx, a).items())
    mark = Z.log_mark()
    ctx.rcon('kill %s' % a)
    ctx.step('wait', client=b, ticks=40)
    exploded = Z.block_is(ctx, bomb, 'minecraft:air') and Z.block_is(ctx, dirt, 'minecraft:air')
    switches = Z.entity_count(ctx, '@e[type=minecraft:item,nbt={Item:{id:"%s"}}]' % SWITCH)
    found = ground_items(ctx, (x + 6, G, z), 20)
    sticks = len(found.get('minecraft:stick', []))
    b_blocks = {}
    for p in (bomb, dirt):
        d = ctx.step('dump', client=b, **{'from': list(p)})
        b_blocks[p] = d['blocks'][0]['block'] if d['blocks'] else None
    screen = ctx.step('screen', allow_fail=True).get('screen')
    ctx.step('widget', text='重生', after=20, allow_fail=True)
    ctx.step('wait', ticks=40)
    after = _lib.inventory_counts(ctx, a)
    kept = sorted(k for k in after if k.startswith(SWITCH))
    respawned = Z.server_positions(ctx, a)
    status = common.read_json(ctx.channels[a].dir / 'status.json') or {}
    lines, logs = Z.log_lines(mark)
    client_cls, other = Z.bad_log_lines(lines)
    ctx.check(D + 'mp-deadman-death', linked and exploded and switches == 0 and sticks >= 1 and not kept,
              'A at %s before the kill carrying %s; charge and dirt air %s; switch items in the world %d; item entities within 20 of the '
              'site (positions) %s; switches in A\'s inventory after the respawn %s (inventory %s); A respawned at %s; server log since the '
              'kill %d lines (%s), client-class %s, other %s' % (
                  where, carried, exploded, switches, {k: (len(v), v[:3]) for k, v in found.items()}, kept, dict(after), respawned,
                  len(lines), ', '.join(logs), client_cls[:3], other[:5]), ['rcon log'])
    b_ok = all(v is None for v in b_blocks.values())
    ctx.check(D + 'mp-deadman-client-b', exploded and b_ok and bool(status.get('in_world')),
              'B sees at the charge and the dirt: %s; server air %s; A death screen %s, A in world after the respawn %s' % (
                  {str(k): v for k, v in b_blocks.items()}, exploded, screen, status.get('in_world')), ['rcon log'])
    ctx.rcon('gamemode creative %s' % a, 'kill @e[type=minecraft:item]', 'tag @e remove mp_dm_seen')
