"""Tool abilities switched off in the common config: the tooltips of the Mese pickaxe and the chlorophyte pickaxe lose the lines of the
abilities turned off, and the ability screen draws their switches unavailable.

Run it in its own client whose config/hbmsntm-common.toml says, in [tools], hammerAbility, abilityVein, abilityExplosion,
abilityCentrifuge, abilityMercury and abilityCrystallizer = false before the client starts (the common config is read at start-up); the
scenario reads that file and stops when a switch is not off. Every other ability stays on (silk touch, fortune).

Expected (original 1.7.10 / NEO): an ability whose config switch is off is not available on any tool: AvailableAbilities keeps only the
allowed ones (original ToolConfig / AvailableAbilities, IToolAreaAbility / IToolHarvestAbility isAllowed; NEO AvailableAbilities.java:49-123,
CommonConfig.java:354-406), so the tooltip's "能力：" list leaves them out, and the ability screen draws each unavailable switch with the left
half of its sprite (original GUIScreenToolAbility; NEO ToolAbilityScreen.java:183). The Mese pickaxe has AoE, flat AoE, vein miner,
explosion, crystallizer, silk touch and fortune; the chlorophyte pickaxe AoE, flat AoE, vein miner, fortune, centrifuge and mercury
(NEO NtmItems.java:1184-1195). Left Alt opens the screen (NEO HbmKeybinds.java:33, ToolAbilityItem.java:318-322).
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402
import common  # noqa: E402

SCENARIO = dict(
    id='tool-abilities.config_off',
    feature='tool-abilities',
    title='Six tool abilities off in the common config: Mese and chlorophyte pickaxe tooltips without them, greyed switches in the ability screen',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
OFF = ['hammerAbility', 'abilityVein', 'abilityExplosion', 'abilityCentrifuge', 'abilityMercury', 'abilityCrystallizer']
GONE = ['范围挖掘', '平整表面', '连锁挖矿', '爆破', '自动离心', '水银提取', '自动结晶']
KEEP = {H + 'mese_pickaxe': ['精准采集', '时运'], H + 'chlorophyte_pickaxe': ['时运']}
T = 'tool-abilities.'


def expectations():
    return [dict(id=T + 'config-off-tooltips', text='with %s off: the Mese pickaxe\'s ability list holds 精准采集 and 时运 and none of %s; the chlorophyte '
                 'pickaxe\'s holds 时运 and none of them' % (OFF, GONE), source='original AvailableAbilities, ToolConfig; NEO AvailableAbilities.java:49-123'),
            dict(id=T + 'config-off-screen-look', text='pictures of the ability screen of both pickaxes: the switches of the abilities turned off drawn unavailable '
                 '(dark), silk touch and fortune available', source='original GUIScreenToolAbility; NEO ToolAbilityScreen.java:183')]


def config_off(ctx):
    path = common.CLIENTS / ctx.default / 'config' / 'hbmsntm-common.toml'
    text = path.read_text(encoding='utf-8') if path.is_file() else ''
    values = {k: (re.search(r'(?m)^\s*%s\s*=\s*(\S+)' % k, text) or [None, None])[1] for k in OFF}
    return values


def ability_lines(tip):
    return [line.strip() for line in tip[1:] if line.startswith('  ')]


def run(ctx):
    values = config_off(ctx)
    if any(v != 'false' for v in values.values()):
        raise RuntimeError('the client\'s common config does not have the six switches off: %s' % values)
    _lib.setup_world(ctx, freeze=False)
    ctx.step('view', pos=[0.5, _lib.FLAT_FEET, 0.5], pitch=0.0, yaw=0.0, fly=False, hide_gui=False)
    lines, bad = {}, []
    for tool, keep in KEEP.items():
        lines[tool] = ability_lines(ctx.step('itemtip', item=tool)['tooltip'])
        names = [re.sub(r'\s*\(.*\)$', '', l) for l in lines[tool]]
        if not all(k in names for k in keep) or any(g in names for g in GONE):
            bad.append(tool)
    ctx.check(T + 'config-off-tooltips', not bad, 'config %s; ability lines %s; wrong %s' % (values, lines, bad or 'none'))
    pics = []
    ctx.step('cmd', command='gamemode survival')
    for tool in KEEP:
        _v11i.hotbar(ctx, [tool])
        ctx.step('key', key='key.keyboard.1', action='tap', after=2)
        ctx.step('key', key='key.keyboard.left.alt', action='tap', after=4)
        screen = ctx.step('screen', expect='ToolAbilityScreen', allow_fail=True)
        pics.append(_v11i.shot(ctx, 'abilities-' + tool.split(':')[1]))
        if screen.get('status') == 'ok':
            ctx.step('close', allow_fail=True)
    ctx.step('cmd', command='gamemode creative')
    ctx.review(T + 'config-off-screen-look', 'the ability screen of the Mese pickaxe, then of the chlorophyte pickaxe (Left Alt)', pics)
