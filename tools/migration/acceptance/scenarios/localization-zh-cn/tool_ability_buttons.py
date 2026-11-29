"""The tool ability screen in Chinese: the seven button tips, and the chat-style messages when the ability preset changes.

Expected (original 1.7.10 / NEO): GUIScreenToolAbility.java:149-155 hard-codes the English tips in the original; NEO's ToolAbilityScreen (ToolAbilityScreen.java:143-154)
resolves tool.ability.preset.reset|delete|add|first|next|previous|close through I18nUtil, so under Chinese the tip under each of the seven small buttons
(button i at guiLeft + xSize - 86 + 11 i, guiTop + 11, 9 x 9) is the Chinese text of its key; ToolPreset.getMessage (the server's InformPlayer after the ability key)
carries tool.ability.deactivated for the empty preset and tool.ability.enabled for a set one (Goal33DGameTests.language_keys). Played with a steel pickaxe (recursion
ability): Left Alt opens the screen, each button is hovered and the HUD read; a new preset is added (button 2, which makes it the current one), closed, and the ability key (right mouse) cycles presets
so the message of the first preset shows, then the empty preset again.
The layout numbers (the area abilities are 5 wide, the window 186 + 20 wide, 76 high) are the screen's own; a changed layout fails the row with the readings.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='localization-zh-cn.tool_ability_buttons',
    feature='localization-zh-cn',
    title='Tool ability screen in Chinese: seven button tips and the preset messages',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70, hide_gui=False),
)

H = _lib.H
HAN = re.compile('[\u4e00-\u9fff]')
BUTTONS = ('reset', 'delete', 'add', 'first', 'next', 'previous', 'close')
KEYS = ['tool.ability.preset.' + b for b in BUTTONS] + ['tool.ability.deactivated', 'tool.ability.enabled']
X_SIZE, Y_SIZE = 186 + 20, 76


def expectations():
    return [dict(id='localization-zh-cn.tool-ability-buttons-hover',
                 text='in Chinese, hovering each of the seven buttons of the tool ability screen draws the Chinese text of its key, and cycling to the empty preset and back shows the deactivated '
                      'and the enabled message in Chinese',
                 source='NEO ToolAbilityScreen.java:143-154, ToolPreset.getMessage')]


def texts(ctx, frames=3):
    return [t['text'] for t in ctx.step('hud', frames=frames)['texts']]


def translated(text, key):
    """The text of a key as the client resolves it, in Chinese: it has Han characters and is not the key itself (a missing key resolves to the key)."""
    return bool(text) and text.strip() != key and bool(HAN.search(text))


def run(ctx):
    eid = 'localization-zh-cn.tool-ability-buttons-hover'
    _lib.setup_world(ctx, freeze=False)
    # the HUD (the preset messages) is drawn only with the GUI shown; a view step sets F1 and the previous scenario's last view may have hidden it
    ctx.step('view', pos=[0.5, _lib.FLAT_FEET, 0.5], pitch=0.0, yaw=0.0, fly=False, hide_gui=False)
    ctx.step('cmd', command='gamemode survival')
    i18n = ctx.step('i18n', keys=KEYS)['texts']
    _lib.give(ctx, (H + 'steel_pickaxe', 1))
    _lib.hold(ctx, H + 'steel_pickaxe')
    ctx.step('key', key='key.keyboard.left.alt', action='tap', after=4)
    screen = ctx.step('screen', expect='ToolAbilityScreen', allow_fail=True)
    if screen.get('status') != 'ok':
        ctx.check(eid, False, 'Left Alt did not open the tool ability screen: %s' % (screen.get('reason') or screen))
        return
    hud = ctx.step('hud', frames=2)
    w, h = hud['gui_scaled_width'], hud['gui_scaled_height']
    left, top = (w - X_SIZE) // 2, (h - Y_SIZE) // 2
    rows, ok = [], True
    for i, name in enumerate(BUTTONS):
        want = i18n['tool.ability.preset.' + name]
        ctx.step('hover', at=[left + X_SIZE - 86 + 11 * i + 4.5, top + 11 + 4.5], frames=3)
        seen = texts(ctx)
        good = translated(want, 'tool.ability.preset.' + name) and want in seen
        ok = ok and good
        rows.append('%s "%s" %s' % (name, want, 'drawn' if good else 'NOT drawn (HUD texts %s)' % seen[:6]))
    # add a preset (button 2), close (button 6), cycle with the ability key
    # the screen takes the hovered button from its last render, so the cursor rests on a button for a few frames before it is pressed
    for i in (2, 6):
        at = [left + X_SIZE - 86 + 11 * i + 4.5, top + 11 + 4.5]
        ctx.step('hover', at=at, frames=3)
        ctx.step('click', at=at, after=3)
    ctx.step('close', allow_fail=True)
    ctx.step('wait', ticks=6)
    messages = []
    # adding a preset makes it the current one, so the first press of the ability key goes round to the first preset and the second to the empty one
    for key, label in (('tool.ability.enabled', 'the first preset'), ('tool.ability.deactivated', 'the empty preset')):
        ctx.step('use', after=4)
        ctx.step('wait', ticks=4)
        seen = texts(ctx, frames=10)
        want = (i18n[key] or '').strip()
        good = translated(want, key) and any(want.rstrip(' ') in t for t in seen)
        ok = ok and good
        messages.append('%s: "%s" %s' % (label, want, 'drawn' if good else 'NOT drawn (HUD texts %s)' % seen[:6]))
    ctx.check(eid, ok, 'gui %dx%d; buttons: %s; messages: %s' % (w, h, '; '.join(rows), '; '.join(messages)))
