"""Tooltip lines the original added to seven blocks: the bracketed tags of the four heaters, the fluid tank's five capacity and
limit lines, and the Shift description of the network separator and the flow control pump, in Chinese and English, with and without
Shift; pictures of the hovered tooltips.

Expected (original 1.7.10 / NEO):
- heaters: the original's BlockTags tags the firebox and the oil burner HEAT_SOURCE and POLLUTING, the electric and the heat exchanging
  heater HEAT_SOURCE, drawn as "[Heat Source]" in red and "[Polluting]" in grey after the block's own lines (BlockTags.java,
  EnumBlockTag). NEO keeps POLLUTING on the oil burner only: its firebox emits no soot (BlockTooltipTags.java:39-47); the oven has no tag.
  The tags do not depend on Shift.
- fluid tank: always, before any stored contents, "Capacity: 256,000mB" in aqua, then "can store hot fluids", "can store corrosive
  fluids" in green, "cannot store highly corrosive fluids", "cannot store antimatter" in yellow (MachineFluidTank.java:211-217); NEO
  uses its own keys desc.capacity, desc.canhot, desc.cancor, desc.cannothighcor, desc.cannotam ("Can contain ...").
- network separator and flow control pump: addStandardInfo, the description lines only with Shift, otherwise the hold-Shift hint
  (original ITooltipProvider.addStandardInfo; tile.network_separator.desc, tile.flow_control_pump.desc).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='heaters.tooltips_v11',
    feature='heaters',
    features=['heaters', 'basic-thermal-processing', 'fluid-burner', 'oil-refining', 'network-flow-control'],
    title='Heater tags, fluid tank limits and separator/pump Shift descriptions in the tooltips, Chinese and English',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
HEATERS = [('heater_firebox', ['heat']), ('heater_oilburner', ['heat', 'pol']), ('heater_electric', ['heat']), ('heater_heatex', ['heat']),
           ('heater_oven', [])]
TANK = 'machine_fluid_tank'
DESC = ['network_separator', 'flow_control_pump']
TEXT = dict(
    zh_cn=dict(heat='[热源]', pol='[产生污染]', tank=['容量：256,000 mB', '可容纳高温流体', '可容纳腐蚀性流体', '不可容纳强腐蚀性流体', '不可容纳反物质'],
               hint='按住 <LSHIFT> 显示更多信息',
               network_separator=['单向电力导体。', '可对电力流动进行限流', '与优先级设置。'],
               flow_control_pump=['单向流体导体。', '可对流体流动进行限流', '与优先级设置。']),
    en_us=dict(heat='[Heat Source]', pol='[Polluting]', tank=['Capacity: 256,000 mB', 'Can contain hot fluids', 'Can contain corrosive fluids',
                                                          'Cannot contain highly corrosive fluids', 'Cannot contain antimatter'],
               hint='Hold <LSHIFT> to display more info',
               network_separator=['Unidirectional power conductor.', 'Allows power flow to be throttled', 'and prioritized.'],
               flow_control_pump=['Unidirectional fluid conductor.', 'Allows flow to be throttled', 'and prioritized.']))
F = 'heaters.'


def expectations():
    src_tags = 'original BlockTags.java, EnumBlockTag; NEO BlockTooltipTags.java:39-55'
    src_tank = 'original MachineFluidTank.java:211-217; NEO MachineFluidTankBlock.appendHoverText'
    src_desc = 'original ITooltipProvider.addStandardInfo, en_US.lang tile.network_separator.desc / tile.flow_control_pump.desc; NEO ITooltipProvider.java:16-24'
    E = []
    for lang in ('zh_cn', 'en_us'):
        E += [(F + 'tags-' + lang, '%s: the four heaters end their tooltip with %s, the oil burner also with %s, with and without Shift; the oven has '
               'neither' % (lang, TEXT[lang]['heat'], TEXT[lang]['pol']), src_tags),
              ('oil-refining.tank-lines-' + lang, '%s: the fluid tank item\'s tooltip is the name and exactly the five lines %s, with and without Shift'
               % (lang, TEXT[lang]['tank']), src_tank),
              ('network-flow-control.desc-' + lang, '%s: without Shift the separator and the pump show the hold-Shift hint %r; with Shift their three '
               'description lines (separator %s, pump %s)' % (lang, TEXT[lang]['hint'], TEXT[lang]['network_separator'], TEXT[lang]['flow_control_pump']),
               src_desc)]
    E.append((F + 'tooltips-look', 'pictures of the hovered tooltips in Chinese, without and with Shift: the heat source tag red, the polluting tag grey, '
              'the tank\'s capacity line aqua, the two "can" lines green and the two "cannot" lines yellow, the description lines yellow',
              src_tags + '; ' + src_tank + '; ' + src_desc))
    return [dict(id=i, text=t, source=s) for i, t, s in E]


def tips(ctx, ids, shift):
    ctx.step('mod', shift=shift)
    try:
        return {b: ctx.step('itemtip', item=H + b)['tooltip'][1:] for b in ids}
    finally:
        ctx.step('mod', shift=False)


def judge(ctx, lang):
    T = TEXT[lang]
    ids = [b for b, _ in HEATERS] + [TANK] + DESC
    plain, full = tips(ctx, ids, False), tips(ctx, ids, True)
    bad = []
    for b, tags in HEATERS:
        want = [T[t] for t in tags]
        for state, got in (('plain', plain[b]), ('shift', full[b])):
            tail = [line for line in got if line in (T['heat'], T['pol'])]
            if tail != want or (want and got[-len(want):] != want):
                bad.append('%s %s: %s' % (b, state, got))
    ctx.check(F + 'tags-' + lang, not bad, 'mismatches %s' % (bad or 'none'), [dict(plain={b: plain[b] for b, _ in HEATERS})])
    ok_tank = plain[TANK] == T['tank'] and full[TANK] == T['tank']
    ctx.check('oil-refining.tank-lines-' + lang, ok_tank, 'plain %s; shift %s' % (plain[TANK], full[TANK]))
    ok_desc = all(plain[b] == [T['hint']] and full[b] == T[b] for b in DESC)
    ctx.check('network-flow-control.desc-' + lang, ok_desc, 'plain %s; shift %s' % ({b: plain[b] for b in DESC}, {b: full[b] for b in DESC}))


def run(ctx):
    _lib.setup_world(ctx)
    judge(ctx, 'zh_cn')
    # pictures: the seven blocks in the hotbar, hovered in the inventory screen
    shown = ['heater_firebox', 'heater_oilburner', 'heater_electric', 'heater_heatex', TANK, 'network_separator', 'flow_control_pump']
    for i, b in enumerate(shown):
        ctx.step('cmd', command='item replace entity @s hotbar.%d with %s 1' % (i, H + b))
    _lib.open_inventory(ctx)
    pics = []
    for i, b in enumerate(shown):
        for shift in ((False, True) if b in DESC else (False,)):
            ctx.step('mod', shift=shift)
            try:
                ctx.step('hover', slot=36 + i)
                ctx.step('wait', ticks=2)
                pics.append(ctx.step('shot', file=ctx.shot_name('tip-%s%s' % (b, '-shift' if shift else '')))['image']['file'])
            finally:
                ctx.step('mod', shift=False)
    ctx.step('close', allow_fail=True)
    ctx.review(F + 'tooltips-look', 'one picture per hovered block (firebox, oil burner, electric heater, heat exchanging heater, fluid tank; separator '
               'and pump without and with Shift)', pics)
    ctx.step('lang', code='en_us')
    try:
        judge(ctx, 'en_us')
    finally:
        ctx.step('lang', code='zh_cn')
