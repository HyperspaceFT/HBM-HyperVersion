"""The login message carries the mod's version in both languages.

Expected (original 1.7.10 / NEO): the original prints "Loaded world with Hbm's Nuclear Tech Mod <version> for Minecraft 1.7.10!" on joining (ModEventHandler.java:143); NEO's
NtmEventHandler.onPlayerLogin (NtmEventHandler.java:44-46) sends message.hbmsntm.loaded with the edition (message.hbmsntm.neo) and the running version
(NuclearTechMod.version(), the mod_version of gradle.properties) when enableMOTD is on (CommonConfig.java:185-188, default true). Read from the chat of the client
joining again, in English and in Chinese: a line that holds the version and the edition name of the language.
"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='mod-version.login_message',
    feature='mod-version',
    title='The login message in English and Chinese names the version',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

# the language -> the edition text of message.hbmsntm.neo and the line's opening
LANGS = (('en_us', 'Neo Edition', 'Loaded world with'), ('zh_cn', 'NEO 版', '已加载'))


def expectations():
    return [dict(id='mod-version.login-message-chat',
                 text='joining the world in English and in Chinese each puts one chat line with the opening of the language, the edition name and the mod version',
                 source='NEO NtmEventHandler.java:44-46, en_us/zh_cn message.hbmsntm.loaded')]


def version():
    """mod_version of gradle.properties, the version NuclearTechMod.version() reports in a build of this checkout."""
    for line in (Path(__file__).resolve().parents[5] / 'gradle.properties').read_text(encoding='utf-8').splitlines():
        if line.startswith('mod_version='):
            return line.split('=', 1)[1].strip()
    return None


def join(ctx, code):
    """Switches the language, leaves and opens the world again; returns the chat lines received from the join on."""
    ctx.step('lang', code=code)
    ctx.step('leave')
    opened = ctx.step('openworld', world=ctx.run.world['name'])
    ctx.step('wait', ticks=40)
    return [m.get('text', '') for m in ctx.step('chat', count=30, since_ms=opened['started_ms']).get('messages', [])]


def run(ctx):
    eid = 'mod-version.login-message-chat'
    want = version()
    if want is None:
        raise RuntimeError('no mod_version in gradle.properties')
    rows, ok = [], True
    for code, edition, opening in LANGS:
        lines = join(ctx, code)
        hit = [t for t in lines if opening in t and edition in t and re.search(r'(?<![\d.])' + re.escape(want) + r'(?![\d.])', t)]
        ok = ok and len(hit) == 1
        rows.append('%s: %s' % (code, hit or [t for t in lines if 'Nuclear' in t or '核科技' in t] or 'no loaded line in %d chat lines' % len(lines)))
    ctx.step('lang', code=ctx.capture['lang'])
    ctx.check(eid, ok, 'version %s; ' % want + '; '.join(rows))
