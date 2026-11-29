"""Molten meteor blocks cool with a fizz sound, and the waste trinitite shows its mycelium particles.

Expected (original 1.7.10 / NEO): BlockOre.java:199-204 turns the molten meteor block into meteor cobble on every random tick and plays random.fizz; NEO's MoltenMeteorBlock
(MoltenMeteorBlock.java:20-24) plays block.fire.extinguish at volume 0.5, pitch 2.6 +/- 0.8 on the same tick. Six molten meteor blocks stand in the open; the random tick speed is raised
so they cool within a few seconds; the sound listener records the sounds the client receives, one block.fire.extinguish at volume 0.5 for each block that cooled. WasteTrinititeBlock.animateTick adds a mycelium
particle on a fifth of its client ticks (WasteTrinititeBlock.java:31-35); particles are not readable data, so four pictures of the trinitite block are taken for the eyes (a review row). Without an audio
device the sound row is not run.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='hazard-system.molten_meteor_sound',
    feature='hazard-system',
    title='Molten meteor blocks cool with a fizz at volume 0.5; the trinitite particles in a picture',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=True),
)

G = _lib.FLAT_FEET
H = _lib.H
X0, Z0 = 2500, 0
BLOCKS = 6
VOLUME = 0.5
# BlockOre.java:202: pitch 2.6 +/- 0.8 (random.nextFloat() - random.nextFloat() is in (-1, 1) times 0.8)
PITCH = (1.8, 3.4)


def expectations():
    return [dict(id='hazard-system.molten-meteor-fizz',
                 text='six molten meteor blocks cool into meteor cobble under raised random ticks, and the client receives one block.fire.extinguish at volume 0.5 and a pitch from 1.8 to 3.4 for each',
                 source='original BlockOre.java:199-204; NEO MoltenMeteorBlock.java:20-24'),
            dict(id='hazard-system.molten-meteor-particles-look',
                 text='pictures of the waste trinitite block: mycelium particles rise from its top face now and then',
                 source='NEO WasteTrinititeBlock.java:31-35')]


def run(ctx):
    eid = 'hazard-system.molten-meteor-fizz'
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0, G, Z0)
    for i in range(BLOCKS):
        ctx.step('cmd', command='setblock %d %d %d %sblock_meteor_molten' % (X0 + 2 * i, G, Z0 + 4, H))
    ctx.step('cmd', command='setblock %d %d %d %swaste_trinitite' % (X0 + 5, G, Z0 + 8, H))
    _lib.placed(ctx, 6)
    # the listener runs before the rate goes up: the blocks cool within the first tick after the command, before a later step could start it
    ctx.step('sounds', action='start')
    ctx.step('cmd', command='gamerule randomTickSpeed 3000')
    ctx.step('wait', ticks=60)
    snd = ctx.step('sounds', action='stop')
    ctx.step('cmd', command='gamerule randomTickSpeed 3')
    cooled = sum(1 for i in range(BLOCKS) if _lib.is_block(ctx, (X0 + 2 * i, G, Z0 + 4), H + 'block_meteor_cobble'))
    ctx.step('view', pos=[X0 + 5.5, G + 2.0, Z0 + 10.5], look_at=[X0 + 5.5, G + 0.5, Z0 + 8.5], fly=True, hide_gui=True)
    ctx.step('wait', ticks=40)
    # the block adds a particle on a fifth of its display ticks, so a few frames apart, not one
    particles = [i['file'] for i in ctx.step('series', file=ctx.shot_name('trinitite-particles'), count=4, interval=10)['images']]
    ctx.review('hazard-system.molten-meteor-particles-look', 'four pictures 10 ticks apart of the waste trinitite block seen from 2 blocks above and 2 south: mycelium particles '
               'rise from its top face now and then', particles)
    if not snd.get('engine_loaded', True):
        ctx.not_run(eid, 'the sound engine is not loaded (no audio device): a gap, not silence')
        return
    events = [s for s in snd.get('sounds', []) if 'fire.extinguish' in s['event']]
    ok = (cooled == BLOCKS and len(events) == BLOCKS and all(abs(s['volume'] - VOLUME) < 1e-3 and PITCH[0] <= s['pitch'] <= PITCH[1] for s in events))
    ctx.check(eid, ok, '%d of %d blocks became meteor cobble; %d fizz sounds %s' % (
        cooled, BLOCKS, len(events), [(round(s['volume'], 3), round(s['pitch'], 2)) for s in events][:8]))
