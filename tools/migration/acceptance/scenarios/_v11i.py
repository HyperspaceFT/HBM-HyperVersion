"""Helpers shared by the 1.1 scenarios: a multiblock placed by hand, the hotbar filled by command, pictures of hovered slots, and
the recipe selector's tooltip of one entry."""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import _lib  # noqa: E402

H = _lib.H
G = _lib.FLAT_FEET


def place_multi(ctx, block, x, z, y=G, h=6, r=6, back=4.5, yaw=None):
    """Places the multiblock item `block` by hand onto the ground cell (x, y - 1, z): the player stands `back` blocks south of it
    (or, with `yaw`, on the side that faces it that way) looking at it; returns ({pos: type} of the block's cells, core position,
    the core's block state properties)."""
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with %s' % block)
    if yaw is None:
        stand = [x + 0.5, y, z + back]
    else:
        rad = math.radians(yaw)
        stand = [x + 0.5 + math.sin(rad) * back, y, z + 0.5 - math.cos(rad) * back]
    ctx.step('view', pos=stand, look_at=[x + 0.5, y - 0.5, z + 0.5], fly=False, hide_gui=True)
    ctx.step('use', target=dict(pos=[x, y - 1, z], face='up'), after=8)
    ctx.step('cmd', command='item replace entity @s weapon.mainhand with minecraft:air')
    d = ctx.step('dump', **{'from': [x - r, y, z - r], 'to': [x + r, y + h, z + r]})
    cells = {tuple(int(c) for c in b['pos']): b['props'].get('type', 'core') for b in d['blocks'] if b['block'] == block}
    cores = [b for b in d['blocks'] if b['block'] == block and b['props'].get('type', 'core') == 'core']
    core = tuple(int(c) for c in cores[0]['pos']) if cores else None
    props = cores[0]['props'] if cores else {}
    return cells, core, props


def hotbar(ctx, items):
    """Hotbar slots 1..n hold `items` (one each), the rest are emptied."""
    for i in range(9):
        what = items[i] if i < len(items) else 'minecraft:air'
        ctx.step('cmd', command='item replace entity @s hotbar.%d with %s' % (i, what))


def shot(ctx, name, client=None):
    kw = dict(client=client) if client else {}
    return ctx.step('shot', file=ctx.shot_name(name), **kw)['image']['file']


def tooltip_texts(hud):
    return [t['text'][len('tooltip: '):] for t in hud.get('texts', []) if t['text'].startswith('tooltip: ')]


def selector_tooltip(ctx, file_name, name):
    """In an open machine screen with a recipe button (GUI 7,125): opens the recipe selector, scrolls to the entry `name` the way
    _lib.pick_recipe does and returns (the tooltip lines drawn while hovering it, a picture); the selector is left open."""
    idx, n = _lib.recipe_index(file_name, name, ctx.default)
    if idx is None:
        raise RuntimeError('%s is not in the selector list (%d entries)' % (name, n))
    hud = ctx.step('hud', frames=2)
    ctx.step('click', at=[hud['gui_left'] + 16, hud['gui_top'] + 134], after=4)
    ctx.step('screen', expect='RecipeSelectorScreen')
    hud = ctx.step('hud', frames=2)
    left, top = (hud['gui_scaled_width'] - 176) // 2, (hud['gui_scaled_height'] - 132) // 2
    size = max(0, math.ceil((n - 40) / 8.0))
    page = min(idx // 8, size)
    ctx.step('key', key='key.keyboard.enter', after=1)
    for _ in range(page // 5):
        ctx.step('key', key='key.keyboard.page.down', after=1)
    for _ in range(page % 5):
        ctx.step('key', key='key.keyboard.down', after=1)
    ind = idx - page * 8
    at = [left + 7 + 18 * (ind % 8) + 9, top + 17 + 18 * (ind // 8) + 9]
    ctx.step('hover', at=at, frames=3)
    lines = tooltip_texts(ctx.step('hud', frames=3))
    return lines, shot(ctx, 'selector-' + name.replace('.', '-'))
