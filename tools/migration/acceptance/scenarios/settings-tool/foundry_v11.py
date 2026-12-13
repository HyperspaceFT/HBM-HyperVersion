"""The settings tool on the four foundry-side blocks 1.1 made copiable: the crucible, a foundry basin, a foundry outlet and the
electrolyser. A sneaking right-click copies with a chat line naming the block, and while the tool is held its display list of the
copied settings cycles on the screen.

Expected (original 1.7.10 / NEO): the crucible copies its recipe stack's materials then its waste stack's and shows their names
(original TileEntityCrucible.getMatsToCopy, IMetalCopiable; NEO MachineCrucibleBlockEntity.java:282-289); a foundry basin copies the
material it holds and shows nothing (original TileEntityFoundryBase.getSettings; NEO FoundryBaseBlockEntity.java:100-109); an outlet
copies its redstone and filter inversion and its filter and shows "Redstone Inverted", "Filter Inverted" and the filter's name
(original TileEntityFoundryOutlet.java:128-161; NEO FoundryOutletBlockEntity.java:100-136); the electrolyser copies its fluids and its
two molten stacks and shows the fluid names then the material names (original TileEntityElectrolyser.java:604-641; NEO
MachineElectrolyserBlockEntity.java:545-576). Each copy prints "[设定工具] 已复制<block>的设置" in chat (original ItemSettingsTool; NEO
SettingsToolItem.java:133-164); the display list is drawn as screen messages, not chat (NEO SettingsToolItem.java:57-81).
The machines' contents are written by command (recipe stack lead 100 and iron 100; basin lead 100; outlet both inversions and gold;
electrolyser heavy water in its first tank).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402
import _v11i  # noqa: E402
import fluidids  # noqa: E402

SCENARIO = dict(
    id='settings-tool.foundry_v11',
    feature='settings-tool',
    title='Settings tool on the crucible, a foundry basin, an outlet and the electrolyser: copy chat line and the display list',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
G = _lib.FLAT_FEET
X0, Z0 = 3600, 0
LEAD, IRON, GOLD = 8200, 2600, 7900   # Mats.java:64,65,111
HEAVYWATER = fluidids.fluid_ids()['HEAVYWATER']
S = 'settings-tool.'
# block name, display entries expected on the screen
WANT = dict(crucible=('坩埚', ['铅', '铁']), basin=('铸造盘', []), outlet=('浇筑出口', ['红石信号反转', '过滤器反转', '金']),
            electrolyser=('电解机', ['重水']))


def expectations():
    return [dict(id=S + 'foundry-copy-chat', text='a sneaking right-click with the settings tool on each of crucible, foundry basin, foundry outlet and '
                 'electrolyser prints the chat line "已复制<name>的设置" with the names %s' % {k: v[0] for k, v in WANT.items()},
                 source='original ItemSettingsTool; NEO SettingsToolItem.java:133-164'),
            dict(id=S + 'foundry-display', text='while the tool holding each copy is in the hand, the screen shows its display entries: crucible 铅 and 铁, '
                 'outlet 红石信号反转, 过滤器反转 and 金, electrolyser 重水 (among its fluid entries); the basin shows none of these',
                 source='original IMetalCopiable, TileEntityFoundryOutlet.java:154-161, TileEntityElectrolyser.java:620-633; NEO SettingsToolItem.java:57-81'),
            dict(id=S + 'foundry-look', text='pictures right after each copy: the chat line at the bottom left and the display entries of the copy',
                 source='original ItemSettingsTool')]


def copy(ctx, cell, face_stand):
    started = ctx.step('wait', ticks=1)['started_ms']
    ctx.step('view', pos=face_stand, look_at=[cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5], fly=True, hide_gui=False)
    ctx.step('key', key='key.keyboard.left.shift', action='press', after=3)
    try:
        ctx.step('use', target=dict(pos=list(cell), face='south'), any_hit=True, after=6)
    finally:
        ctx.step('key', key='key.keyboard.left.shift', action='release', after=3)
    # a display line stays 4 s (NEO SettingsToolItem.java:79, InformPlayer 4000 ms): wait past that so the previous copy's lines are gone
    ctx.step('wait', ticks=100)
    chat = [m if isinstance(m, str) else m.get('text', '') for m in ctx.step('chat', count=20, since_ms=started).get('messages', [])]
    hud = ctx.step('hud', frames=4)
    return chat, [t['text'] for t in hud.get('texts', [])]


def run(ctx):
    # unfrozen: the tool sends its display list on game ticks divisible by 5 (NEO SettingsToolItem.java:72), which a frozen world never reaches
    _lib.setup_world(ctx, freeze=False)
    _lib.go_near(ctx, X0 + 10, G, Z0)
    cells, cru, _ = _v11i.place_multi(ctx, H + 'machine_crucible', X0, Z0)
    _, ele, _ = _v11i.place_multi(ctx, H + 'machine_electrolyser', X0 + 20, Z0)
    if cru is None or ele is None:
        raise RuntimeError('crucible %s, electrolyser %s not placed' % (cru, ele))
    basin = (X0 + 8, G, Z0)
    outlet = (X0 + 12, G, Z0)
    ctx.step('cmd', command='setblock %d %d %d %sfoundry_basin' % (basin + (H,)))
    ctx.step('cmd', command='setblock %d %d %d %sfoundry_outlet[facing=north]' % (outlet + (H,)))
    ctx.step('cmd', command='data merge block %d %d %d {rec:[I;%d,100,%d,100]}' % (cru + (LEAD, IRON)))
    ctx.step('cmd', command='data merge block %d %d %d {type:%d,amount:100}' % (basin + (LEAD,)))
    ctx.step('cmd', command='data merge block %d %d %d {invert:1b,invertFilter:1b,filter:%ds}' % (outlet + (GOLD,)))
    ctx.step('cmd', command='data merge block %d %d %d {t0_type:%d}' % (ele + (HEAVYWATER,)))
    south_c = max(p[2] for p in cells)
    targets = dict(crucible=((cru[0], cru[1], south_c), [cru[0] + 0.5, G + 1.2, south_c + 2.5]),
                   basin=(basin, [basin[0] + 0.5, G + 1.2, basin[2] + 2.5]),
                   outlet=(outlet, [outlet[0] + 0.5, G + 1.2, outlet[2] + 2.5]),
                   electrolyser=(ele, [ele[0] + 0.5, G + 6, ele[2] + 0.5]))
    chats, shown, pics, bad_chat, bad_shown = {}, {}, [], [], []
    for name, (cell, stand) in targets.items():
        _v11i.hotbar(ctx, [H + 'settings_tool'])
        ctx.step('key', key='key.keyboard.1', action='tap', after=2)
        chat, texts = copy(ctx, cell, stand)
        pics.append(_v11i.shot(ctx, 'copy-' + name))
        block, entries = WANT[name]
        chats[name] = [m for m in chat if '已复制' in m or '复制失败' in m]
        shown[name] = [e for e in ['铅', '铁', '红石信号反转', '过滤器反转', '金', '重水'] if any(t.strip() == e or t.strip().endswith(e) and len(t.strip()) <= len(e) + 2 for t in texts)]
        if not any(('已复制%s的设置' % block) in m for m in chats[name]):
            bad_chat.append(name)
        if not set(entries) <= set(shown[name]) or (not entries and shown[name]):
            bad_shown.append(name)
    ctx.check(S + 'foundry-copy-chat', not bad_chat, 'settings tool chat lines %s; wrong %s' % (chats, bad_chat or 'none'))
    ctx.check(S + 'foundry-display', not bad_shown, 'display entries read on the screen %s (want %s); wrong %s' % (
        shown, {k: v[1] for k, v in WANT.items()}, bad_shown or 'none'))
    ctx.review(S + 'foundry-look', 'after copying the crucible, the basin, the outlet and the electrolyser', pics)
