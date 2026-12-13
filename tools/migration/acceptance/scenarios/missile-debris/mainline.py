"""Missiles shot down in the air drop their debris: ten tier 1 generic missiles and ten small EMP missiles hang still over a flat world,
each is damaged by 50 (its health), and the item entities that fall are counted against each missile's debris table.

Expected (original 1.7.10 / NEO): a missile's health is 50; damage that brings it to 0 kills it: a small explosion, shrapnel and its
debris (original EntityMissileBaseNT.attackEntityFrom / killMissile, :250-273; NEO MissileBase.java:225-254). The debris spawns, for each
stack of the table, between 0 and count item entities, each holding a copy of the whole stack, and the rare drop with chance 1 in 10
(original ExplosionLarge.spawnMissileDebris :134-163; NEO ExplosionLarge.java:117-147). Tier 1 generic: 4 titanium plates and 1 small
thruster, rare a small generic warhead (original EntityMissileTier1; NEO MissileTier1.java:22-40); small EMP missile: 4 aluminium wires,
4 titanium plates, 2 aluminium shells, 1 duct tape, rare the EMP bomb (original EntityMissileTier0.EntityMissileEMP; NEO
MissileTier0.java:38-46,121-134). The warhead itself does not go off. The missiles stand 12 blocks apart so one missile's blast does not
reach the next; summoned without motion they hang still (NEO MissileBase.readAdditionalSaveData, zero gravity).
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='missile-debris.mainline',
    feature='missile-debris',
    title='Missiles shot down in the air: tier 1 generic and small EMP missiles drop only their debris tables, whole stacks',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 4200, 0
N = 10
TABLES = {
    H + 'missile_generic': dict(common={H + 'plate_titanium': 4, H + 'thruster_small': 1}, rare=H + 'warhead_generic_small', z=Z0),
    H + 'missile_emp': dict(common={H + 'wire_aluminium': 4, H + 'plate_titanium': 4, H + 'shell_aluminium': 2, H + 'ducttape': 1}, rare=H + 'emp_bomb',
                            z=Z0 + 30),
}
M = 'missile-debris.'


def expectations():
    return [dict(id=M + 'shot-down', text='each of the %d generic and %d small EMP missiles, damaged by 50, is gone; no missile is left' % (N, N),
                 source='original EntityMissileBaseNT.java:250-273; NEO MissileBase.java:225-254'),
            dict(id=M + 'debris-tables', text='the item entities around each row come only from that missile\'s table (generic: titanium plate, small thruster, '
                 'rare small generic warhead; EMP: aluminium wire, titanium plate, aluminium shell, duct tape, rare EMP bomb), each entity holds the table '
                 'stack\'s whole count (4 plates, 1 thruster ...) or a multiple of it where dropped entities of the same item merged on the ground, and each '
                 'row drops at least one common debris item; the rare drops are counted, not required',
                 source='original ExplosionLarge.java:134-163, EntityMissileTier0/Tier1; NEO ExplosionLarge.java:117-147, MissileTier0.java:38-46, MissileTier1.java:22-40'),
            dict(id=M + 'debris-look', text='pictures of the debris on the ground, one close to an item of the generic missiles\' row and one of the EMP missiles\' row: '
                 'the table\'s items (titanium plates and small thrusters; aluminium wire and shells, titanium plates, duct tape) lying as dropped items', source='original ExplosionLarge.spawnMissileDebris')]


def items(ctx, x0, z, x1):
    """(item id, count) of every item entity around a row, read from the server."""
    box = 'type=minecraft:item,x=%d,y=%d,z=%d,dx=%d,dy=24,dz=16' % (x0 - 8, G - 2, z - 8, x1 - x0 + 16)
    n = ctx.server('execute if entity @e[%s]' % box, allow_error=True)['result'] or 0
    one = '@e[%s,tag=!v11i_seen,sort=arbitrary,limit=1]' % box
    out = []
    ctx.server('tick freeze')   # no merging or despawning while the entities are read one by one
    for _ in range(n):
        msg = ctx.server('data get entity %s Item' % one)
        text = ' '.join(msg.get('messages') or [])
        m = re.search(r'id: "([^"]+)"', text)
        c = re.search(r'count: (\d+)', text)
        if not m:
            raise RuntimeError('item entity not read: %s' % text[-200:])
        out.append((m.group(1), int(c.group(1)) if c else 1))
        ctx.server('tag %s add v11i_seen' % one)
    ctx.server('tick unfreeze')
    return out


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    ctx.step('view', pos=[X0 + 54.5, G + 12, Z0 + 15.5], look_at=[X0 + 54.5, G + 4, Z0 + 0.5], fly=True, hide_gui=True)
    ctx.step('wait', ticks=20)
    gone, rows, bad = {}, {}, []
    for missile, t in TABLES.items():
        xs = [X0 + 12 * i for i in range(N)]
        for x in xs:
            # 16 blocks up: a shot-down missile also sets off a power-5 explosion (NEO MissileBase.java:245-251, as the original's
            # killMissile), which from 8 blocks up sometimes broke the ground and dropped dirt among the debris
            ctx.step('cmd', command='summon %s %d %d %d' % (missile, x, G + 16, t['z']))
        ctx.step('wait', ticks=10)
        here = ctx.server('execute if entity @e[type=%s]' % missile, allow_error=True)['result'] or 0
        for x in xs:
            ctx.server('damage @e[type=%s,x=%d,y=%d,z=%d,distance=..2,limit=1] 50' % (missile, x, G + 16, t['z']), allow_error=True)
        ctx.step('wait', ticks=60)
        left = ctx.server('execute if entity @e[type=%s]' % missile, allow_error=True)['result'] or 0
        gone[missile] = dict(summoned=here, left=left)
        got = items(ctx, xs[0], t['z'], xs[-1])
        per = {item: sorted(c for i, c in got if i == item) for item in t['common']}
        rare = sorted(c for i, c in got if i == t['rare'])
        other = sorted({i for i, _ in got} - set(t['common']) - {t['rare']})
        rows[missile] = dict(entities=len(got), common=per, rare=rare, other=other)
        # dropped item entities of the same kind merge on the ground, so an entity holds a whole multiple of the table's stack
        if other or any(c % t['common'][item] for item, cs in per.items() for c in cs) or not any(per.values()):
            bad.append(missile)
    ctx.check(M + 'shot-down', all(v['summoned'] == N and v['left'] == 0 for v in gone.values()), 'per missile type %s' % gone)
    ctx.check(M + 'debris-tables', not bad, 'item entity counts per row and item %s; wrong %s' % (rows, bad or 'none'))
    # one picture per row, close to the dropped item nearest the row's middle (from 10 blocks the items were specks)
    pics = []
    for missile, t in TABLES.items():
        near = '@e[type=minecraft:item,x=%d,y=%d,z=%d,distance=..40,sort=nearest,limit=1]' % (X0 + 54, G, t['z'])
        pos = _lib.data_value(ctx.server('data get entity %s Pos' % near)['messages'][-1])
        ctx.step('view', pos=[pos[0], pos[1] + 1.6, pos[2] + 2.5], look_at=[pos[0], pos[1] + 0.2, pos[2]], fly=True, hide_gui=True)
        ctx.step('wait', ticks=4)
        pics.append(_v11i.shot(ctx, 'debris-' + missile.split(':')[1]))
    ctx.review(M + 'debris-look', 'per row (generic, then EMP), 2.5 blocks south and 1.6 up of the dropped item nearest the row\'s middle', pics)
    ctx.server('kill @e[type=minecraft:item]', allow_error=True)
