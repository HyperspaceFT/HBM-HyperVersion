"""Language scan, layer 2: in Chinese, every mainline machine's screen and its look overlay, read as drawn.

Each machine is placed by hand (multiblocks the way a player places them), looked at from the south (the look overlay
beside the crosshair), then opened with an empty hand on its front cell; every text the screen draws (labels, buttons,
gauges, tooltips drawn without hovering are not included) is read with the hud step. Item tooltips are layer 1's. A text
that is a translation key or still holds a placeholder is a leak; a run of Latin letters in a Chinese screen is listed
for a person, since units, symbols and machine names (RBMK, ZIRNOX, HE, mB) are legitimately Latin. The complete
findings go to <run>/language-scan-screens.json. The electrolyser's second page (the metal page) is reached with its page button
and read the same way.

Three rows ride on the same pass, each under the feature that owns the screen:
- diesel-power.screen-no-title and combustion-power.screen-no-title: the diesel generator and the industrial combustion engine
  draw no title, only the player inventory label (original GUIMachineDiesel.java:63-66, GUICombustionEngine.java:113-115;
  MachineDieselScreen.java:64-66, MachineCombustionEngineScreen.java:82-84), so no drawn text equals the screen title.
- basic-assembly.selector-label-no-brackets: the title line, the item lines under the input header (GenericRecipe.java:129,137,180) and the item lines under the output header of a recipe selector tooltip read
  "<count>x <name>" without square brackets (original GenericRecipes.java:290 getDisplayName in 1.7.10, which has none;
  GenericRecipes.java:283-285 getHoverName here, since getDisplayName in 1.21 wraps the name in brackets). Read on the
  assembly machine's selector, whose outputs are item stacks.
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='localization-zh-cn.screens',
    feature='localization-zh-cn',
    features=['diesel-power', 'combustion-power', 'basic-assembly'],
    title='Language scan 2: mainline machine screens and look overlays in Chinese',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

Y = -60
OX, OZ = 3000, 3000
# Machines of the mainline stages that a player opens or looks at (single blocks and multiblocks).
MACHINES = (
    'anvil', 'machine_press', 'press_preheater', 'machine_blast_furnace', 'machine_crucible', 'furnace_combination',
    'heater_firebox', 'heater_oven', 'heater_oilburner', 'heater_heatex', 'machine_shredder', 'machine_electric_furnace',
    'machine_arc_furnace', 'machine_arc_welder', 'machine_soldering_station', 'machine_assembly_machine', 'machine_chemical_plant',
    'machine_mixer', 'machine_crystallizer', 'machine_centrifuge', 'machine_gas_centrifuge', 'machine_battery_socket',
    'machine_wood_burner', 'machine_stirling', 'machine_steam_engine', 'machine_diesel', 'machine_combustion_engine',
    'machine_rtg', 'machine_industrial_boiler', 'heat_boiler', 'machine_industrial_turbine', 'machine_chungus', 'machine_condenser',
    'machine_turbofan', 'machine_fluid_tank', 'machine_well', 'machine_pumpjack', 'machine_fracking_tower', 'pump_electric',
    'machine_compressor', 'machine_refinery', 'machine_vacuum_distill', 'machine_catalytic_cracker', 'machine_fraction_tower',
    'machine_coker', 'machine_zirnox', 'machine_waste_drum', 'machine_purex', 'rbmk_console',
    # 1.1: the cyclotron, the electrolyser (both pages), the deuterium extractor and tower (look overlays), the steel and creative Stirling engines
    'machine_cyclotron', 'machine_electrolyser', 'machine_deuterium_extractor', 'machine_deuterium_tower', 'machine_stirling_steel',
    'machine_stirling_creative',
)
ELECTROLYSER_PAGE_BUTTON = (35, 88)     # GUI x 8..61, y 83..94 (original GUIElectrolyserFluid.java:42-43, GUIElectrolyserMetal.java:58-59)
KEY = re.compile(r'(?<![\w.])(?:[a-z][a-z0-9_]*\.)+[a-z0-9_]+(?![\w.])')
PLACEHOLDER = re.compile(r'%(?:\d+\$)?[sdf]')
LATIN = re.compile(r'[A-Za-z][A-Za-z\'-]{2,}(?:\s+[A-Za-z][A-Za-z\'-]+)*')


def expectations():
    E = [
        ('screens-keys', 'Chinese: no text a mainline machine screen or look overlay draws is a translation key or holds a placeholder'),
        ('screens-latin', 'record for a person: Latin words drawn on the Chinese screens and look overlays (hard-coded English candidates)'),
        ('screens-opened', 'record: which machines were placed, which opened a screen and which have a look overlay'),
    ]
    out = [dict(id='localization-zh-cn.' + i, text=t, source='GuiGraphics text calls (hud step)') for i, t in E]
    out.append(dict(id='diesel-power.screen-no-title', text='the diesel generator screen draws no title: no drawn text equals the screen title, only the player inventory label is drawn',
                    source='original GUIMachineDiesel.java:63-66; NEO MachineDieselScreen.java:64-66'))
    out.append(dict(id='combustion-power.screen-no-title', text='the industrial combustion engine screen draws no title: no drawn text equals the screen title, only the player inventory label is drawn',
                    source='original GUICombustionEngine.java:113-115; NEO MachineCombustionEngineScreen.java:82-84'))
    out.append(dict(id='basic-assembly.selector-label-no-brackets', text='the assembly machine recipe selector: the title, the item input lines and the item output lines of an entry tooltip read "<name>" and "<count>x <name>" without square brackets around the name',
                    source='original GenericRecipes.java:290 (ChanceOutput.getLabel); NEO GenericRecipes.java:283-285'))
    return out


def leaks_of(texts):
    return [t for t in texts if KEY.fullmatch(t.strip()) or [k for k in KEY.findall(t) if '.' in k and not re.fullmatch(r'[\d.]+', k)
                                                             and re.match(r'(?:item|block|tile|desc|container|gui|info|hbmsntm|trait|tooltip|machine)\.', k)]
            or PLACEHOLDER.search(t)]


def cmd(ctx, command, **kw):
    return ctx.step('cmd', command=command, **kw)


def selector_outputs(ctx):
    """In the open assembly machine screen: the recipe button (GUI 7,125) opens the selector; the tooltip of each of the first
    eight entries is hovered and the lines under its output header are kept. The close button returns to the machine screen.
    None when the selector did not open; else (the output lines, the whole tooltip of each entry)."""
    header = ctx.step('i18n', keys=['container.recipe.output'])['texts']['container.recipe.output'] + ':'
    hud = ctx.step('hud', frames=2)
    ctx.step('click', at=[hud['gui_left'] + 16, hud['gui_top'] + 134], after=4, allow_fail=True)
    if not str(ctx.step('screen', expect='', allow_fail=True).get('screen')).endswith('RecipeSelectorScreen'):
        return None
    hud = ctx.step('hud', frames=2)
    left, top = (hud['gui_scaled_width'] - 176) // 2, (hud['gui_scaled_height'] - 132) // 2
    lines, entries = [], []
    for i in range(8):
        ctx.step('hover', at=[left + 7 + 18 * i + 9, top + 17 + 9], frames=3)
        tips = [t['text'][len('tooltip: '):] for t in ctx.step('hud', frames=3)['texts'] if t['text'].startswith('tooltip: ')]
        entries.append([t.strip() for t in tips])
        heads = [k for k, t in enumerate(tips) if t.strip() == header]
        if heads:
            lines.extend(t.strip() for t in tips[heads[0] + 1:])
    ctx.step('click', at=[left + 160, top + 98], after=4, allow_fail=True)
    return lines, entries


def place(ctx, block, x, z):
    """By hand onto the ground at (x, z), looking north; returns the cells of the placed block (pos -> state)."""
    cmd(ctx, 'item replace entity @s weapon.mainhand with hbmsntm:%s' % block)
    ctx.step('view', pos=[x + 0.5, Y, z + 4.5], look_at=[x + 0.5, Y - 0.5, z + 0.5], fly=True, hide_gui=True)
    ctx.step('use', target=dict(pos=[x, Y - 1, z], face='up'), after=8, allow_fail=True)
    cmd(ctx, 'item replace entity @s weapon.mainhand with minecraft:air')
    _lib.placed(ctx, 4)
    d = ctx.step('dump', **{'from': [x - 6, Y, z - 10], 'to': [x + 6, Y + 12, z + 3]})
    return {tuple(int(c) for c in b['pos']): b for b in d['blocks'] if b['block'] == 'hbmsntm:' + block}


def run(ctx):
    _lib.setup_world(ctx)
    _lib.go_near(ctx, OX, Y, OZ)
    # command feedback would show in the chat the hud step also reads; the next scenarios need it back
    cmd(ctx, 'gamerule sendCommandFeedback false')
    ctx.step('wait', ticks=220)  # chat lines fade after 200 ticks
    try:
        rows = scan(ctx)
    finally:
        cmd(ctx, 'gamerule sendCommandFeedback true')
    report(ctx, rows)


def scan(ctx):
    rows = []
    for i, block in enumerate(MACHINES):
        x, z = OX + (i % 10) * 14, OZ + (i // 10) * 16
        _lib.go_near(ctx, x, Y, z)
        cells = place(ctx, block, x, z)
        row = dict(block=block, placed=bool(cells))
        if cells:
            # the front cell: southmost, lowest, nearest the placement column
            front = min(cells, key=lambda p: (-p[2], p[1], abs(p[0] - x)))
            fx, fy, fz = front
            ctx.step('view', pos=[fx + 0.5, fy + 0.5, fz + 3.5], look_at=[fx + 0.5, fy + 0.5, fz + 0.5], fly=True, hide_gui=False)
            ctx.step('wait', ticks=4)
            hud = ctx.step('hud', frames=4)
            row['overlay'] = _lib.crosshair_texts(hud)
            # the front cell first, then the core and the top cell from above (some machines open only there)
            core = next((p for p, b in cells.items() if b['props'].get('type', 'core') == 'core'), front)
            top = max(cells, key=lambda p: (p[1], -abs(p[0] - x), p[2]))
            tries = [(front, 'south', [fx + 0.5, fy + 0.5, fz + 3.5])]
            for p in (core, top):
                if p != front:
                    tries.append((p, 'up', [p[0] + 0.5, p[1] + 3.5, p[2] + 0.5]))
            row['screen'] = None
            for pos, face, eye in tries:
                ctx.step('view', pos=eye, look_at=[pos[0] + 0.5, pos[1] + (1.0 if face == 'up' else 0.5), pos[2] + (0.5 if face == 'up' else 1.0)],
                         fly=True, hide_gui=False)
                ctx.step('use', target=dict(pos=list(pos), face=face), after=6, allow_fail=True)
                ctx.step('wait', ticks=6)
                screen = ctx.step('screen', expect='', allow_fail=True)  # expect '' reads whatever screen is open
                if screen.get('screen') not in (None, 'none'):
                    row['screen'], row['opened_at'] = screen['screen'], [list(pos), face]
                    break
            if row['screen']:
                hud = ctx.step('hud', frames=4)
                row['texts'] = [t['text'] for t in hud['texts'] if not t['text'].startswith('tooltip: ')]
                row['title'] = ctx.step('screen', expect='', allow_fail=True).get('title')
                if block == 'machine_assembly_machine':
                    read = selector_outputs(ctx)
                    row['selector'], row['selector_tips'] = read or (None, None)
                if block == 'machine_electrolyser':
                    ctx.step('click', at=[hud['gui_left'] + ELECTROLYSER_PAGE_BUTTON[0], hud['gui_top'] + ELECTROLYSER_PAGE_BUTTON[1]], after=6, allow_fail=True)
                    ctx.step('wait', ticks=6)
                    row['screen2'] = ctx.step('screen', expect='', allow_fail=True).get('screen')
                    page2 = ctx.step('hud', frames=4)
                    row['texts2'] = [t['text'] for t in page2['texts'] if not t['text'].startswith('tooltip: ')]
                ctx.step('close')
                ctx.step('wait', ticks=2)
        texts = row.get('texts', []) + row.get('texts2', []) + row.get('overlay', [])
        row['leaks'] = leaks_of(texts)
        row['latin'] = sorted({m.group(0) for t in texts for m in LATIN.finditer(t)})
        rows.append(row)
    return rows


def report(ctx, rows):
    (ctx.run.dir / 'language-scan-screens.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    leaking = [r for r in rows if r['leaks']]
    ctx.check('localization-zh-cn.screens-keys', not leaking,
              '%d of %d machines with a leak: %s' % (len(leaking), len(rows), '; '.join('%s: %s' % (r['block'], ' / '.join(r['leaks'][:2])) for r in leaking[:8])),
              evidence=['language-scan-screens.json'])
    latin = [r for r in rows if r['latin']]
    ctx.review('localization-zh-cn.screens-latin', '%d machines draw Latin words: %s' % (len(latin), '; '.join(
        '%s: %s' % (r['block'], ', '.join(r['latin'][:6])) for r in latin[:12])), evidence=['language-scan-screens.json'])
    ctx.review('localization-zh-cn.screens-opened', 'placed %d of %d; screens %d; look overlays %d; not opened: %s' % (
        sum(r['placed'] for r in rows), len(rows), sum(1 for r in rows if r.get('screen')), sum(1 for r in rows if r.get('overlay')),
        ', '.join(r['block'] for r in rows if r['placed'] and not r.get('screen')))
               + '; electrolyser page button -> %s' % next((r.get('screen2') for r in rows if r['block'] == 'machine_electrolyser'), None),
               evidence=['language-scan-screens.json'])
    for eid, block in (('diesel-power.screen-no-title', 'machine_diesel'), ('combustion-power.screen-no-title', 'machine_combustion_engine')):
        row = next((r for r in rows if r['block'] == block), None)
        if not row or not row.get('screen') or not row.get('title'):
            ctx.not_run(eid, '%s was not placed or its screen did not open' % block)
            continue
        same = [t for t in row['texts'] if t.strip() == row['title'].strip()]
        ctx.check(eid, not same, 'title %r; drawn texts %s' % (row['title'], row['texts'][:8]), evidence=['language-scan-screens.json'])
    row = next((r for r in rows if r['block'] == 'machine_assembly_machine'), None)
    items = [t for t in (row or {}).get('selector') or [] if re.match(r'\d+x ', t)]
    if not items:
        ctx.not_run('basic-assembly.selector-label-no-brackets', 'the assembly machine screen or its selector did not open, or no entry among the first eight lists an item output')
    else:
        # ItemStack.getDisplayName() wraps the whole name in brackets ("1x [name]"); a name whose own translation carries
        # brackets, such as 小型导弹[待装配] (zh_cn.json, same literal in the original zh_CN.lang), is not that.
        # A chance output carries a suffix after the name (" (12.5%)", GenericRecipes.java:284,338), cut off before the bracket test.
        wrapped = [t for t in items if re.match(r'\d+x \[.*\]$', re.sub(r'\s*\(\d+(?:\.\d+)?%\)$', '', t.strip()))]
        # The same names are drawn by GenericRecipe.getName (the first line of the tooltip) and GenericRecipe.input (the item lines above the
        # output header, GenericRecipe.java:129,137,180), which used getDisplayName() too: read them from the whole tooltip of each entry.
        header = ctx.step('i18n', keys=['container.recipe.output'])['texts']['container.recipe.output'] + ':'
        tips = [e for e in (row or {}).get('selector_tips') or [] if e]
        titles = [e[0] for e in tips]
        inputs = [t for e in tips for t in e[:e.index(header) if header in e else len(e)][1:] if re.match(r'\d+x ', t)]
        wrapped += [t for t in titles + inputs if re.fullmatch(r'\[.*\]', t)] + [t for t in inputs if re.match(r'\d+x \[.*\]$', t)]
        ctx.check('basic-assembly.selector-label-no-brackets', bool(titles) and bool(inputs) and not wrapped,
                  '%d item output lines: %s; %d entry titles: %s; %d item input lines: %s; wrapped in brackets: %s' % (
                      len(items), ' | '.join(items[:6]), len(titles), ' | '.join(titles[:6]), len(inputs), ' | '.join(inputs[:6]), wrapped[:4]),
                  evidence=['language-scan-screens.json'])
