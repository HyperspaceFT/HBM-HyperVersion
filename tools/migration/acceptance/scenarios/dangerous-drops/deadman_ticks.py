"""The dead man's switch death watched tick by tick: where the stick the player also carried goes after the death, in one world.

Each death: the world is frozen, the player stands 12 blocks from the miner's charge in survival with keepInventory off and is
killed by /kill from the server; the stick's item entity is then read every tick for 22 ticks (`tick step 1` each, its position,
age and motion), before the world runs on and the player respawns. Eight deaths hold a switch linked to the charge (the link written
into the switch by command, 预写; the sneaking right-click that links it is dangerous-drops.deadman-link), two hold a switch linked to a
stone block (no IBomb there, nothing explodes), two hold only the stick. The charge and the dirt above it are set again before
every death.

Expected (original 1.7.10 / NEO): the death event runs at the lowest priority, sets off the IBomb at the linked position and empties the
switch's slot before the death drops are made (original ModEventHandler.java:362-393; NEO NtmEventHandler.java:79-107, and
ServerPlayer.die posts the event before dropAllDeathLoot); the miner's charge explosion does not handle entities (original
ExplosionNT NOHURT, ExplosionNT.java:132; NEO ExplosiveChargeBlock.java:34-48 sets no entity processor, ExplosionVNT.java:72-97). So
the stick drops after the blast and stays: in every death its item entity exists on each of the 22 ticks, and the switch is gone (no
switch item entity) whether or not something exploded.

While the single player is dead the integrated server stops ticking the entities around it after a tick or two, although `tick
step` still advances the game time: the stick then hangs where it was, its age stuck at 1. The probe at the end shows this is the
engine, not HBM code and not the switch: a stick summoned at the same spot ages one a tick through all 22 steps with the player
alive and stops after two steps once the player is killed with an empty hotbar (run v11i2-solo7). The ages are recorded, not judged.
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='dangerous-drops.deadman_ticks',
    feature='dangerous-drops',
    title='Dead man\'s switch deaths watched tick by tick: the stick\'s item entity over 22 ticks, 8 deaths with the switch and two controls',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 7600, 0
SWITCH = H + 'detonator_deadman'
TICKS = 22
D = 'dangerous-drops.'
KINDS = [('charge', 8), ('stone', 2), ('stick', 2)]


def expectations():
    return [dict(id=D + 'deadman-ticks-charge', text='8 deaths holding a switch linked to a miner\'s charge 12 blocks away: the charge goes off each time, and '
                 'the stick the player carried is an item entity on every one of the %d ticks after the death, and no switch item is left' % TICKS,
                 source='original ModEventHandler.java:362-393, ExplosionNT.java:132; NEO NtmEventHandler.java:79-107, ExplosiveChargeBlock.java:34-48, '
                 'ExplosionVNT.java:72-97'),
            dict(id=D + 'deadman-ticks-controls', text='2 deaths holding a switch linked to a stone block and 2 holding only a stick: nothing explodes, and '
                 'the stick is an item entity on every one of the %d ticks after the death' % TICKS,
                 source='original ModEventHandler.java:362-393; NEO NtmEventHandler.java:79-107'),
            dict(id=D + 'deadman-ticks-probe', text='record: a stick summoned 12 blocks from the site and stepped %d ticks in the frozen world, once with '
                 'the player alive and once after /kill with nothing in the hotbar: whether its age goes up by one a tick in both, which tells a '
                 'frozen stick after a death apart from anything the switch does' % TICKS,
                 source='vanilla TickRateManager.isEntityFrozen / ItemEntity.tick; no HBM code involved')]


def stick_now(ctx):
    """(position, age, motion) of the tagged stick, or None when there is no such entity."""
    r = ctx.server('data get entity @e[type=minecraft:item,tag=dmt,limit=1]', allow_error=True)
    text = ' '.join(r.get('messages') or [])
    pos = re.search(r'Pos: \[([-0-9.d, E]+)\]', text)
    age = re.search(r'Age: (-?\d+)s', text)
    mot = re.search(r'Motion: \[([-0-9.d, E]+)\]', text)
    if not pos:
        return None
    nums = lambda m: [round(float(v.strip().rstrip('d')), 3) for v in m.group(1).split(',')]
    return (nums(pos), int(age.group(1)) if age else None, nums(mot) if mot else None)


def one_death(ctx, kind):
    bomb = (X0, G, Z0)
    # a respawn puts the player back at the world spawn: fly back so the site's chunks are loaded before the setblock
    _lib.go_near(ctx, X0, G, Z0)
    ctx.step('wait', ticks=40)
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
    # clear both cells first: a control's stone and dirt survive, and setblock refuses to place the block that is already there
    ctx.server('fill %d %d %d %d %d %d minecraft:air' % (bomb[0], G, bomb[2], bomb[0], G + 1, bomb[2]), allow_error=True)
    ctx.server('setblock %d %d %d %s' % (bomb + ((H + 'det_miner') if kind == 'charge' else 'minecraft:stone',)))
    ctx.server('setblock %d %d %d minecraft:dirt' % (bomb[0], G + 1, bomb[2]))
    first = 'minecraft:air' if kind == 'stick' else '%s[minecraft:custom_data={x:%d,y:%d,z:%d}]' % ((SWITCH,) + bomb)
    _v11i.hotbar(ctx, [first, 'minecraft:stick'])
    ctx.step('key', key='key.keyboard.1', action='tap', after=2)
    ctx.step('view', pos=[X0 + 12.5, G, Z0 + 0.5], look_at=[X0 + 0.5, G, Z0 + 0.5], fly=False, hide_gui=False)
    ctx.step('cmd', command='gamemode survival')
    ctx.step('wait', ticks=5)
    ctx.server('tick freeze')
    g0 = ctx.server()['game_time']
    ctx.server('kill @p')
    ctx.server('tag @e[type=minecraft:item,nbt={Item:{id:"minecraft:stick"}}] add dmt', allow_error=True)
    sticks0 = ctx.server('execute if entity @e[type=minecraft:item,tag=dmt]', allow_error=True)['result'] or 0
    track = [stick_now(ctx)]
    for _ in range(TICKS):
        _lib.server_steps(ctx, 1)
        track.append(stick_now(ctx))
    g1 = ctx.server()['game_time']
    blown = _lib.is_block(ctx, bomb, 'minecraft:air') and _lib.is_block(ctx, (bomb[0], G + 1, bomb[2]), 'minecraft:air')
    switches = ctx.server('execute if entity @e[type=minecraft:item,nbt={Item:{id:"%s"}}]' % SWITCH, allow_error=True)['result'] or 0
    ctx.server('tick unfreeze')
    ctx.step('widget', text='重生', after=20, allow_fail=True)
    ctx.step('wait', ticks=20)
    ctx.step('cmd', command='gamemode creative', allow_fail=True)
    ctx.server('tag @e remove dmt', allow_error=True)
    missing = [i for i, t in enumerate(track) if t is None]
    ages = [t[1] for t in track if t is not None]
    ages_ok = all(b == a + 1 for a, b in zip(ages, ages[1:]))
    return dict(kind=kind, ticks=(g0, g1), tagged=sticks0, blown=blown, switch_items=switches, missing_ticks=missing, ages_step_by_one=ages_ok,
                first=track[0], last=track[-1], track=track)


def summary(d):
    if not d['missing_ticks']:
        gone = 'there on every tick'
    elif d['missing_ticks'][0] == 0:
        gone = 'not there right after the death (tick 0)'
    else:
        gone = 'gone from tick %d' % d['missing_ticks'][0]
    ages = [t[1] for t in d['track'] if t is not None]
    return '%s: stick %s; blown %s; switch items %d; ages %s..%s (recorded); first %s; last %s' % (
        d['kind'], gone, d['blown'], d['switch_items'], ages[0] if ages else None, ages[-1] if ages else None, d['first'], d['last'])


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    ctx.step('cmd', command='gamerule keepInventory false')
    ctx.server('clear @p', allow_error=True)
    _lib.go_near(ctx, X0, G, Z0)
    ctx.step('wait', ticks=40)      # the chunks around the site load before the first setblock
    deaths = [one_death(ctx, kind) for kind, n in KINDS for _ in range(n)]
    probes = [probe(ctx, dead) for dead in (False, True)]
    (Path(ctx.run.dir) / 'deadman-ticks.json').write_text(json.dumps(dict(deaths=deaths, probes=probes), indent=1), encoding='utf-8')
    charge = [d for d in deaths if d['kind'] == 'charge']
    controls = [d for d in deaths if d['kind'] != 'charge']
    ok_c = all(d['blown'] and d['tagged'] == 1 and not d['missing_ticks'] and d['switch_items'] == 0 for d in charge)
    ok_k = all(not d['blown'] and d['tagged'] == 1 and not d['missing_ticks'] for d in controls)
    ctx.check(D + 'deadman-ticks-charge', ok_c, '; '.join('%d. %s' % (i + 1, summary(d)) for i, d in enumerate(charge)))
    ctx.check(D + 'deadman-ticks-controls', ok_k, '; '.join('%d. %s' % (i + 1, summary(d)) for i, d in enumerate(controls)))
    ctx.review(D + 'deadman-ticks-probe', '; '.join('player %s: ages %s, game time %s, stick there on every tick %s'
                                                     % ('dead' if p['dead'] else 'alive', p['ages'], p['ticks'], not p['missing_ticks'])
                                                     for p in probes), [])


def probe(ctx, dead):
    """A summoned stick stepped TICKS ticks in the frozen world, the player alive or killed (empty hotbar) just before."""
    _lib.go_near(ctx, X0, G, Z0)
    ctx.step('wait', ticks=40)
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
    ctx.server('clear @p', allow_error=True)
    ctx.step('view', pos=[X0 + 12.5, G, Z0 + 0.5], look_at=[X0 + 0.5, G, Z0 + 0.5], fly=False, hide_gui=False)
    ctx.step('cmd', command='gamemode survival')
    ctx.step('wait', ticks=5)
    ctx.server('tick freeze')
    ctx.server('summon minecraft:item %.1f %d %.1f {Item:{id:"minecraft:stick",count:1},Tags:["dmt"],PickupDelay:32767,Motion:[0.1d,0.2d,0.1d]}'
               % (X0 + 12.5, G + 2, Z0 + 0.5))
    if dead:
        ctx.server('kill @p')
    g0 = ctx.server()['game_time']
    track = [stick_now(ctx)]
    for _ in range(TICKS):
        _lib.server_steps(ctx, 1)
        track.append(stick_now(ctx))
    g1 = ctx.server()['game_time']
    ctx.server('tick unfreeze')
    if dead:
        ctx.step('widget', text='重生', after=20, allow_fail=True)
        ctx.step('wait', ticks=20)
    ctx.step('cmd', command='gamemode creative', allow_fail=True)
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
    return dict(dead=dead, ticks=(g0, g1), ages=[t[1] if t else None for t in track], missing_ticks=[i for i, t in enumerate(track) if t is None],
                first=track[0], last=track[-1])
