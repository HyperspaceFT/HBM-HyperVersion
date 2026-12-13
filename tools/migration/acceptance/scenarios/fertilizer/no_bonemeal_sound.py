"""Industrial fertilizer on a field: the crops grow with green particles in each fertilized cell and no bone meal sound; vanilla bone
meal beside it is the positive control that the sound listener hears the bone meal sound.

Expected (original 1.7.10 / NEO): ItemFertilizer fertilizes the 3 x 3 x 3 cells around the clicked one and calls playAuxSFX(2005) on
each, the green particles without a sound (ItemFertilizer.java:34). NEO sends level event 2011 (the particles in the block alone)
instead of 1.21.1's 1505, which also plays the bone meal sound (FertilizerItem.java:54-70). The client's sound manager is listened
to (the run's clients may be muted; the listener hears the events either way); the particles are for the eyes.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='fertilizer.no_bonemeal_sound',
    feature='fertilizer',
    title='Industrial fertilizer: crops grow, green particles, no bone meal sound (bone meal as the control)',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 2400, 40
BONEMEAL = 'minecraft:item.bone_meal.use'


def expectations():
    return [dict(id='fertilizer.no-sound', text='industrial fertilizer used on the middle of a 3 x 3 wheat field: the wheat grows and the client hears no '
                 'bone meal sound (%s) in the next 20 ticks; bone meal used the same way on a second field is heard (the listener works)' % BONEMEAL,
                 source='original ItemFertilizer.java:34 (playAuxSFX 2005); NEO FertilizerItem.java:54-70 (level event 2011)'),
            dict(id='fertilizer.particles-look', text='pictures right after the fertilizer was used: green sparkles in the fertilized wheat cells',
                 source='original ItemFertilizer.java:34')]


def field(ctx, x, z):
    ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:farmland' % (x - 1, G - 1, z - 1, x + 1, G - 1, z + 1))
    ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:wheat[age=0]' % (x - 1, G, z - 1, x + 1, G, z + 1))


def ages(ctx, x, z):
    return sum(1 for dx in (-1, 0, 1) for dz in (-1, 0, 1) if not _lib.is_block(ctx, (x + dx, G, z + dz), 'minecraft:wheat[age=0]'))


def use_item(ctx, item, x, z, pics=None):
    ctx.step('cmd', command='item replace entity @s hotbar.0 with %s 16' % item)
    ctx.step('key', key='key.keyboard.1', action='tap', after=2)
    ctx.step('sounds', action='start')
    # the age-0 wheat's outline is two pixels high: aim at the crop's middle from above and take the crop or the farmland under it
    _lib.use_center(ctx, (x, G, z), 'up', [x + 0.5, G + 2, z + 2.0], after=2, fly=True)
    if pics is not None:
        pics.extend(i['file'] for i in ctx.step('series', file=ctx.shot_name('fertilizer'), count=3, interval=4)['images'])
    ctx.step('wait', ticks=20)
    return ctx.step('sounds', action='stop')


def run(ctx):
    _lib.setup_world(ctx, freeze=False)
    ctx.step('cmd', command='gamerule randomTickSpeed 0')
    _lib.go_near(ctx, X0, G, Z0)
    field(ctx, X0, Z0)
    field(ctx, X0 + 8, Z0)
    _lib.placed(ctx)
    pics = []
    snd = use_item(ctx, H + 'powder_fertilizer', X0, Z0, pics)
    grown = ages(ctx, X0, Z0)
    heard = [s['event'] for s in snd.get('sounds', [])]
    ctl = use_item(ctx, 'minecraft:bone_meal', X0 + 8, Z0)
    ctl_heard = [s['event'] for s in ctl.get('sounds', [])]
    ctx.step('cmd', command='gamerule randomTickSpeed 3')
    ok = grown > 0 and BONEMEAL not in heard and BONEMEAL in ctl_heard and snd.get('engine_loaded', True)
    ctx.check('fertilizer.no-sound', ok, 'fertilizer: %d of 9 wheat grew, sounds %s; bone meal control sounds %s (engine loaded %s)' % (
        grown, heard, ctl_heard, snd.get('engine_loaded')))
    ctx.review('fertilizer.particles-look', 'three pictures 4 ticks apart from 3 blocks south of the fertilized field, right after the click: green '
               'sparkles over the wheat cells', pics)
