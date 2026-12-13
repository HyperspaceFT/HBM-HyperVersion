"""The electrolyser saved in the middle of a round: its power and the progress of both processes come back after the world is left
and opened again.

The machine is placed by hand, the world is frozen, and 105,000 HE, 2,000 mB of water, 1,000 mB of nitric acid and an iron crystal
are written into it by command (预写). Five ticks run both rounds at once: each tick the fluid round and the metal round each take one
progress step and 10,000 HE (original TileEntityElectrolyser.java:174-199; NEO MachineElectrolyserBlockEntity.java:167-190), so after
five ticks the fluid progress is 5 of 10, the metal progress 5 of 600 and 5,000 HE are left. Below 10,000 HE neither round can take
another step and a blocked round keeps its progress (original :177-199, canProcess checks the power first; NEO :233-235,268-271), so the
three numbers stay where they are while the world is left, saved, opened again and frozen anew, even for the ticks that run before the
new freeze.

Expected (original 1.7.10 / NEO): after leaving and opening the world, power 5,000, fluid progress 5 and metal progress 5, the same as
before leaving (original writeToNBT power, progressFluid, progressOre, TileEntityElectrolyser.java:468-487; NEO saveAdditional and the
save mark on every processing tick and power change, MachineElectrolyserBlockEntity.java:151-153,177,188,542).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402

SCENARIO = dict(
    id='electrolysis.save_midround',
    feature='electrolysis',
    title='Electrolyser: power and both rounds\' progress kept across leaving and opening the world mid-round',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3200, 0
M = H + 'machine_electrolyser'
USAGE = 10_000              # original TileEntityElectrolyser.java:58-59, both rounds
TICKS = 5
POWER0 = TICKS * 2 * USAGE + USAGE // 2
E = 'electrolysis.'


def expectations():
    return [dict(id=E + 'save-midround', text='mid-round (fluid progress %d of 10, metal progress %d of 600, power %d HE: neither round can take another step) '
                 'the world is left and opened again: power, fluid progress and metal progress read the same as before leaving'
                 % (TICKS, TICKS, POWER0 - TICKS * 2 * USAGE),
                 source='original TileEntityElectrolyser.java:174-199,468-487; NEO MachineElectrolyserBlockEntity.java:151-153,167-190,233-235,268-271,542')]


def reading(data):
    return dict(power=data.get('power'), progressFluid=data.get('progressFluid'), progressOre=data.get('progressOre'))


def run(ctx):
    _lib.setup_world(ctx)
    _lib.go_near(ctx, X0, G, Z0)
    cells, core, props = _v11i.place_multi(ctx, M, X0, Z0)
    if core is None:
        raise RuntimeError('no electrolyser core after placing by hand: %s' % cells)
    ctx.server('tick freeze')
    ctx.server('data merge block %d %d %d {power:%dL,t0:2000,t3:1000,Items:[{Slot:14b,id:"%scrystal_iron",count:1}]}' % (core + (POWER0, H)))
    _lib.server_steps(ctx, TICKS + 3)
    before = reading(_lib.block_data(ctx, core))
    want = dict(power=POWER0 - TICKS * 2 * USAGE, progressFluid=TICKS, progressOre=TICKS)
    _lib.still(ctx, ticks=20)
    g0, g1 = _lib.reopen(ctx, near=(X0, G, Z0))
    after = reading(_lib.block_data(ctx, core))
    ctx.check(E + 'save-midround', before == want and after == before,
              'core %s; %d ticks after writing %d HE: %s (want %s); after leaving and opening the world (game time %s -> %s): %s'
              % (core, TICKS + 3, POWER0, before, want, g0, g1, after))
