"""The steel and creative Stirling engines, the steel gear that flies off, and the two large gears: names, JEI's ingredient list
holding both gears, and pictures.

Expected (original 1.7.10 / NEO): the original's machine_stirling_steel and machine_stirling_creative with their own textures
(original RenderStirling, textures/models/machines/stirling_steel.png, stirling_creative.png; NEO MachineStirlingBlock, RenderStirling);
an overspeeding steel engine throws its gear as a stray cog carrying the gear's meta (original TileEntityStirling.destroyCog,
EntityCog; NEO MachineStirlingBlockEntity.java:130-145, StrayCog); the large gear has two kinds, meta 0 "大型齿轮" and meta 1 "大型钢齿轮",
each its own icon and its own entry in the item list (original ItemGear getSubItems, item.gear_large.name / item.gear_large_steel.name;
NEO LargeGearItem.java:21-30). The stray cog here is summoned the way destroyCog launches one (meta 1, thrown up and sideways), since
driving a steel engine past 1,500 TU a tick needs a heat source the scenario does not build; the overspeed itself is a GameTest.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='stirling-power.looks',
    feature='stirling-power',
    title='Steel and creative Stirling engines, the stray steel gear, the two large gears in names, JEI and icons',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3800, 0
GEARS = [(H + 'gear_large', '大型齿轮', None), (H + 'gear_large[hbmsntm:meta=1]', '大型钢齿轮', 1)]
S = 'stirling-power.'


def expectations():
    return [dict(id=S + 'gear-names-jei', text='the two large gears are named 大型齿轮 and 大型钢齿轮, and JEI\'s item list filtered for "齿轮" holds '
                 'hbmsntm:gear_large twice: once plain and once with meta 1', source='original ItemGear getSubItems; NEO LargeGearItem.java:21-30'),
            dict(id=S + 'engines-look', text='pictures of the plain, steel and creative Stirling engines side by side, each with its gear in: the steel one in '
                 'its own darker steel texture, the creative one in its own texture', source='original RenderStirling (stirling_steel, stirling_creative)'),
            dict(id=S + 'stray-cog-look', text='twenty-six pictures 3 ticks apart, seen from 50 blocks to the side, of a stray steel gear (meta 1) thrown up and north from two '
                 'blocks over the steel engine: the steel gear model turns from picture to picture in flight, and where it strikes the ground it explodes '
                 '(a blast and a hole), as the original\'s cog does',
                 source='original TileEntityStirling.destroyCog, RenderCog; NEO MachineStirlingBlockEntity.java:130-145'),
            dict(id=S + 'gear-icons-look', text='hotbar slots 1 and 2: the plain and the steel large gear, each drawn as the turning gear model, the plain one '
                 'in the Stirling engine\'s texture and the steel one in the steel engine\'s texture (the original has no flat icon for either)',
                 source='original ItemRenderLibrary.java:1002-1016 (stirling_tex for meta 0, the steel texture for meta 1), '
                 'textures/models/machines/stirling.png, stirling_steel.png')]


def run(ctx):
    _lib.setup_world(ctx)
    names = [ctx.step('itemtip', item=i)['tooltip'][0] for i, _, _ in GEARS]
    found = ctx.step('jei', action='search', text='齿轮')['found']
    gears = sorted(bool(re.search(r'meta=>?1\b', f.get('components') or '')) for f in found if f.get('item') == H + 'gear_large')
    ctx.check(S + 'gear-names-jei', names == [n for _, n, _ in GEARS] and gears == [False, True],
              'names %s; gear_large entries in the filtered list (has meta 1): %s' % (names, gears))
    _lib.go_near(ctx, X0 + 4, G, Z0)
    placed = []
    for i, block in enumerate(('machine_stirling', 'machine_stirling_steel', 'machine_stirling_creative')):
        cells, core, _ = _v11i.place_multi(ctx, H + block, X0 + 5 * i, Z0)
        placed.append((block, core))
        if core is not None:
            ctx.server('data merge block %d %d %d {hasCog:1b}' % core, allow_error=True)
    ctx.step('cmd', command='tick unfreeze')
    ctx.step('view', pos=[X0 + 5.5, G + 3.5, Z0 + 8.5], look_at=[X0 + 5.5, G + 0.8, Z0 + 0.5], fly=True, hide_gui=True)
    ctx.step('settle', **{'from': [X0 - 3, G, Z0 - 3], 'to': [X0 + 14, G + 4, Z0 + 3], 'ticks': 20})
    engines = [_v11i.shot(ctx, 'stirling-engines')]
    steel = placed[1][1] or (X0 + 5, G, Z0)
    # two blocks over the engine and thrown north, away from the camera and the other engines: a cog this fast explodes and breaks the
    # block it strikes (NEO StrayCog.java:119-153; original EntityCog), so started inside the engine it would blow the engine up
    ctx.step('cmd', command='summon hbmsntm:stray_cog %.1f %d %.1f {meta:1,rot:2,Motion:[0.0d,1.0d,-1.0d]}' % (steel[0] + 0.5, steel[1] + 2, steel[2] + 0.5))
    # seen from 50 blocks east: the throw climbs about 16 blocks and comes down about 50 blocks north some 70 ticks later (gravity 0.03,
    # StrayCog.java:200-202), where a cog faster than 0.75 explodes and bounces (:128-152); the sounds step catches the blast
    ctx.step('view', pos=[steel[0] + 50.5, G + 10.0, steel[2] - 25.5], look_at=[steel[0] + 0.5, G + 8.0, steel[2] - 25.5], fly=True, hide_gui=True)
    ctx.step('sounds', action='start')
    cog = [i['file'] for i in ctx.step('series', file=ctx.shot_name('stray-cog'), count=26, interval=3)['images']]
    ctx.step('wait', ticks=20)
    heard = sorted({x['event'] for x in ctx.step('sounds', action='stop').get('sounds', [])})
    left = ctx.server('execute if entity @e[type=hbmsntm:stray_cog]', allow_error=True)['result']
    at = ctx.server('data get entity @e[type=hbmsntm:stray_cog,limit=1] Pos', allow_error=True).get('messages')
    ctx.step('cmd', command='tick freeze')
    ctx.review(S + 'engines-look', 'plain, steel and creative engine from left to right (placed: %s), from 8 blocks south, 3.5 up' % placed, engines)
    ctx.review(S + 'stray-cog-look', 'twenty-six pictures 3 ticks apart from 50 blocks east after a meta 1 stray cog was summoned over the steel engine with '
               'an upward and northward throw; sounds heard during the flight %s; stray cogs left in the world 20 ticks after the last picture: %s, at %s'
               % (heard, left, at), cog)
    _v11i.hotbar(ctx, [i for i, _, _ in GEARS])
    ctx.step('view', pos=[X0 + 0.5, G + 40, Z0 + 0.5], pitch=90.0, yaw=0.0, fly=True, hide_gui=False)
    ctx.step('wait', ticks=4)
    ctx.review(S + 'gear-icons-look', 'the hotbar over the grass 40 blocks below: slot 1 plain, slot 2 steel large gear', [_v11i.shot(ctx, 'gear-icons')])
