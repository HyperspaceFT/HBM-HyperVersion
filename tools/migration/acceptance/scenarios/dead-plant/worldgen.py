"""Hemp and dead plants in freshly generated chunks of a default-terrain world (run it alone with --preset normal; the seed is the
run's, 31 by default): a flying player walks a 3 x 3 grid of view areas around the spawn, the world is left, and its overworld
region files are counted with scan_region.py (hemp, the tall hemp, the dead plants and the oily and dead dirt around them).

Expected (original 1.7.10 / NEO): wild hemp is one patch per 64 chunks in any overworld biome where it can stand on grass or dirt
(original HbmWorldGen.java:83-85; NEO plant_hemp / plant_hemp_placed, rarity 64, add_plant_hemp in #minecraft:is_overworld); a
generated hemp may already have grown into the tall plant. Dead plants come with the oil bubbles' surface spots (1 per 100 chunks,
1 in 3 in hot dry biomes; the outer ring of the spill turns grass and dirt into dead dirt with a dead plant on 1 in 20 of them,
original MapGenBubble.java:93-128, NEO OilBubbleFeature.java:159-215) and the bedrock oil deposits (1 in 200, NEO
BedrockOilDepositFeature.java:47, OilSpot.java:94-96), so a dead plant stands on dead or oily dirt. The scan is a lower bound
over the generated chunks: none found is a scan-range result left for a person with the chance of finding none, not a fault.
Whether a landmine feature placed later covers a dead plant is not looked at.
"""
import json
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import common  # noqa: E402

SCENARIO = dict(
    id='dead-plant.worldgen',
    feature='dead-plant',
    features=['dead-plant', 'hemp-plant', 'world-generation'],
    title='Default terrain: hemp, tall hemp and dead plants in about 2,000 generated chunks (region scan)',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
SCAN = Path(__file__).resolve().parents[2] / 'scan_region.py'
GRID = (-224, 0, 224)        # 3 x 3 view areas 14 chunks apart around the spawn
RD = 8
ONLY = r'hbmsntm:(plant_hemp|plant_tall|plant_dead|dirt_dead|dirt_oily)$'


def expectations():
    return [dict(id='hemp-plant.worldgen-found', text='the generated overworld chunks hold at least one wild hemp (plant_hemp, or plant_tall grown from it); '
                 'with N full chunks scanned the chance of none is about (1 - 1/128)^N, so none found is left for a person', 
                 source='original HbmWorldGen.java:83-85; NEO plant_hemp_placed (rarity 64), add_plant_hemp'),
            dict(id='dead-plant.worldgen-found', text='the generated overworld chunks hold at least one dead plant (plant_dead), and dead or oily dirt is among the dead plants\' '
                 'neighbours (the spill ring); scan_region reports neighbours summed over all dead plants, so this does not show that each '
                 'one stands on the ring (the counts are in the detail); none found is left for a person with the chance of none',
                 source='original MapGenBubble.java:93-128; NEO OilBubbleFeature.java:159-215, OilSpot.java:94-96')]


def wait_loaded(ctx, x, z, radius, timeout_s=240):
    points = [(x, z)] + [(x + dx * radius * 16, z + dz * radius * 16) for dx in (-1, 1) for dz in (-1, 1)]
    started = time.time()
    pending = list(points)
    while pending and time.time() - started < timeout_s:
        pending = [p for p in pending if not ctx.server('execute if loaded %d 64 %d' % p, allow_error=True)['result']]
        if pending:
            time.sleep(1.0)
    ctx.step('wait', ticks=20)
    return not pending


def run(ctx):
    world = getattr(ctx.run, 'world', None) or {}
    if world.get('preset') != 'normal':
        raise RuntimeError('run this scenario alone with --preset normal (the world is %s)' % world.get('preset'))
    saves = common.CLIENTS / ctx.default / 'saves' / world.get('name', '')
    ctx.server('gamerule randomTickSpeed 0')
    old = ctx.step('option', name='renderDistance', value=RD)
    walked = []
    try:
        for gx in GRID:
            for gz in GRID:
                ctx.step('view', pos=[gx + 0.5, 200, gz + 0.5], pitch=0.0, yaw=0.0, fly=True, hide_gui=False)
                walked.append((gx, gz, wait_loaded(ctx, gx, gz, 5)))
    finally:
        ctx.step('option', name='renderDistance', value=int(old.get('old', RD)), allow_fail=True)
    ctx.step('leave')
    time.sleep(2)
    out = ctx.run.dir / ctx.default / 'scan-plants.json'
    out.parent.mkdir(parents=True, exist_ok=True)
    p = subprocess.run([sys.executable, '-B', '-X', 'utf8', str(SCAN), str(saves / 'region'), '--only', ONLY, '--hosts', '--chunks', '--json', str(out)],
                       capture_output=True, text=True, timeout=1800)
    ctx.step('openworld', world=world.get('name'))
    ctx.server('gamerule randomTickSpeed 3')
    if p.returncode != 0:
        raise RuntimeError('scan_region.py failed (%d): %s' % (p.returncode, (p.stderr or p.stdout)[-400:]))
    data = json.loads(out.read_text(encoding='utf-8'))
    n = data.get('scanned', 0)
    blocks = data.get('blocks', {})
    hemp = sum(blocks.get(H + b, {}).get('count', 0) for b in ('plant_hemp', 'plant_tall'))
    dead = blocks.get(H + 'plant_dead', {})
    hosts = dict((h, c) for h, c in dead.get('hosts', []))
    on_spill = any(h in hosts for h in (H + 'dirt_dead', H + 'dirt_oily'))
    summary = {b: dict(count=v.get('count'), chunks=v.get('chunks_with'), samples=v.get('samples', [])[:4]) for b, v in blocks.items()}
    detail = '%d full chunks scanned (walk %s); %s' % (n, walked, summary)
    if hemp:
        ctx.check('hemp-plant.worldgen-found', True, detail, [str(out)])
    else:
        ctx.review('hemp-plant.worldgen-found', 'no hemp in %d chunks (chance of none about %.3g): %s' % (n, (1 - 1 / 128.0) ** n, detail), [str(out)])
    if dead.get('count'):
        ctx.check('dead-plant.worldgen-found', on_spill, 'dead plant neighbours %s; %s' % (hosts, detail), [str(out)])
    else:
        ctx.review('dead-plant.worldgen-found', 'no dead plant in %d chunks (chance of none about %.3g): %s' % (n, (1 - 1 / 200.0) ** n, detail), [str(out)])
