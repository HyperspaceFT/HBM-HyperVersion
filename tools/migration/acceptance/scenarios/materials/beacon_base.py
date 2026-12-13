"""A beacon over a steel block base lights up and opens its effect menu; over a non-base block (graphite) it does not.

Expected (original 1.7.10 / NEO): BlockBeaconable marks the storage blocks the original lists as beacon bases (original ModBlocks.java:1341-1432,
BlockBeaconable.java:15-17); NEO puts 65 of them in the beacon_base_blocks tag (Goal33DGameTests.beacon_base_blocks) and leaves graphite, scrap, foam
and the others out. Three one-layer pyramids (3 x 3 blocks, the beacon on top, nothing above it) stand in a flat world: steel (a base), iron (the vanilla
control, a base) and graphite (not a base). A beacon's Levels is read on the server after its base check (the 1.21.1 beacon scans its beam every tick
and checks its base every 80 ticks, BeaconBlockEntity.tick), so the read waits 100 ticks: steel 1, iron 1, graphite 0. Right-clicking the steel beacon opens BeaconScreen, the choice of powers; the beam itself is for the eyes (a picture of it
is taken from afar).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='materials.beacon_base',
    feature='materials',
    title='Beacon over a steel block base: levels 1 and the effect menu; graphite does not light it',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

G = _lib.FLAT_FEET
H = _lib.H
X0, Z0 = 2200, 0
# (name, the base block, expected Levels): the pyramids stand 6 blocks apart
BASES = (('steel', H + 'block_steel', 1), ('iron', 'minecraft:iron_block', 1), ('graphite', H + 'block_graphite', 0))


def expectations():
    return [dict(id='materials.beacon-base-blocks-beacon',
                 text='a beacon on a 3 x 3 layer of steel blocks has Levels 1 (iron the same), on graphite 0; right-clicking the steel beacon opens the beacon screen',
                 source='original ModBlocks.java:1341-1432, BlockBeaconable.java:15-17; NEO tags beacon_base_blocks'),
            dict(id='materials.beacon-base-blocks-beam-look',
                 text='the picture of the three beacons from afar: the beams over the steel and the iron base, and none over the graphite one',
                 source='original BlockBeaconable.java:15-17; NEO tags beacon_base_blocks')]


def levels(ctx, pos):
    return _lib.block_data(ctx, pos, 'Levels')


def run(ctx):
    eid = 'materials.beacon-base-blocks-beacon'
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    beacons = {}
    for i, (name, base, want) in enumerate(BASES):
        x = X0 + 6 * i
        ctx.step('cmd', command='fill %d %d %d %d %d %d %s' % (x - 1, G, Z0 - 1, x + 1, G, Z0 + 1, base))
        # clears what stands above the pyramid; a flat world's air there makes the command report "no blocks filled", which is no failure
        ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:air' % (x - 2, G + 1, Z0 - 2, x + 2, G + 40, Z0 + 2), allow_error=True)
        ctx.step('cmd', command='setblock %d %d %d minecraft:beacon' % (x, G + 1, Z0))
        beacons[name] = (x, G + 1, Z0)
    ctx.step('wait', ticks=100)
    got = {name: levels(ctx, beacons[name]) for name, _, _ in BASES}
    ctx.step('view', pos=[X0 + 6, G + 6, Z0 + 18.5], look_at=[X0 + 6, G + 8, Z0 + 0.5], fly=True, hide_gui=True)
    ctx.step('wait', ticks=10)
    beams = ctx.step('shot', file=ctx.shot_name('beacons'))['image']['file']
    ctx.step('view', pos=[X0 + 6, G + 6, Z0 + 18.5], look_at=[X0 + 6, G + 8, Z0 + 0.5], fly=True, hide_gui=False)
    _lib.empty_hand(ctx)
    pos = beacons['steel']
    _lib.use_center(ctx, pos, 'south', [pos[0] + 0.5, G + 1, pos[2] + 3.0], after=4, fly=True)
    screen = ctx.step('screen', expect='BeaconScreen', allow_fail=True)
    ctx.step('close', allow_fail=True)
    ok = all(got[name] == want for name, _, want in BASES) and screen.get('status') == 'ok'
    ctx.check(eid, ok, 'Levels after 100 ticks: %s (want %s); right-click on the steel beacon: %s (%s)' % (
        got, {n: w for n, _, w in BASES}, screen.get('status'), screen.get('screen') or screen.get('reason')))
    ctx.review('materials.beacon-base-blocks-beam-look', 'from 18.5 blocks south of the iron beacon (middle), steel on the left (west) and graphite on the right (east): '
               'a beam rises from the steel and the iron one, none from the graphite one', [beams])
