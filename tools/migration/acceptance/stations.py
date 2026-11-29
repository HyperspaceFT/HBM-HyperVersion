#!/usr/bin/env python3
"""User-station world: builds the stations of station scenarios into a flat corridor world through the dev client and the
acceptance executor, saves it, packs it with a checklist, and reopens it once to check that it loads.

Run from the NEO root:
  python3 -B -X utf8 tools/migration/acceptance/stations.py build --run stations1 conveyors/stations_sample
  python3 -B -X utf8 tools/migration/acceptance/stations.py build --run stations1 --option soundCategory_master:1.0 conveyors/stations_sample

The stations are the scenario files given on the command line, in that order (S1, S2, ...); there is no other list. The build client
starts like any other (client.py start): this machine's client-options.txt may mute it, and `--option key:value` (repeatable) is passed
on to client.py start after that file, so `--option soundCategory_master:1.0` unmutes the client of a build. That is the build client only:
it stops when the world is built. The user walks the stations in their own instance, and the opening of STATIONS.md tells them how to set it
up (the jar under test with its SHA-256, JEI, Simplified Chinese, the volumes, enableMeteorStrikes off, the reset button), with the dev client
(`client.py start <name> --world <world> --lang zh_cn --option soundCategory_master:1.0`) as the fallback. The jar and its SHA-256 written there are
JAR and JAR_SHA256 below (`--jar PATH` and `--jar-sha256 HEX` replace them for another batch; only the text of STATIONS.md changes, the jar is not read).

Each station sits 16 blocks further east along z = 0 and gets: an oak sign with its number and three short lines, the
station content (built by the scenario's build(ctx, x, z) with commands and executor steps), a copy of the station kept
as high above it as the build height allows (template_dy) as the template, and a command block with a stone button that clones the template back (reset).
The world is saved (the executor leaves the world), zipped to <run>/<world>.zip, and STATIONS.md lists every station
with what to do, what to expect and an empty result column (pass / fail with what happened / skipped): a station
without a reported result counts as not run. Then the world is opened again in the dev client and every station's
sign and reset command block are read back on the server side (reload check); a station's optional probe(ctx, x, z)
checks that it works after the reload, and the station is cleared and its reset button pressed like a player, the
rebuilt blocks compared with the template. A sign S0 in front of the spawn carries a check that is no station of its own
(START_SIGN: the Chinese user interface, looked at while walking the stations); it is the first row of STATIONS.md and is read
back with the others. Sign lines must be ASCII. The zip is what goes to the user; the
world in the client's saves/ is disposable (client.py clean removes it with the client). Nothing else is written outside
the run directory and the client's own directory.
"""
import argparse
import json
import re
import sys
import time
import traceback
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common  # noqa: E402
import drive  # noqa: E402

SPACING = 16
G = -60
# The template is a copy with live block entities: a crane console in it stores the absolute centre of its crane and
# draws that crane with an infinite render box, so as long as the console is inside the renderer's view distance of a
# player (BlockEntityRendererNT.getViewDistance: 256, measured in 3D from the camera) a second crane shows up in the station.
VIEW_DISTANCE = 256
TOP_Y = 319
PLAYER_TOP = G + 7  # the stations' camera spots are G + 6; the eye is about one block higher


def station_top(station):
    return G + station.get('size', (4, 2, 4))[1] + 1


def template_dy(stations):
    """How far above its station the template is kept: the template of the tallest station ends at the build height
    limit, the other templates sit the same distance up. Stops when the template's lowest layer would be within the
    view distance of a player at the top of a station."""
    top = max(station_top(s) for s in stations)
    dy = TOP_Y - top
    if G + dy - max(top, PLAYER_TOP) <= VIEW_DISTANCE:
        raise SystemExit('the stations are too tall for a template out of the %d-block view distance: the tallest station ends at y=%d, '
                         'the build height limit is y=%d, so the template would start at y=%d' % (VIEW_DISTANCE, top, TOP_Y, G + dy))
    return dy


def visible_from_y(dy):
    """The height above which a player over a station is within the view distance of the template's lowest layer."""
    return G + dy - VIEW_DISTANCE


# The sign in front of the spawn (0, G, -6): a check done along the way at every station, not a station (no content, no reset).
START_SIGN = dict(id='localization-zh-cn.station-zh-ui-look', pos=(0, -3), short=['ZH UI CHECK', 'all screens', 'in Chinese'],
                  todo='走各站时顺带看（游戏语言为简体中文）：每个打开的界面、物品与方块的提示、聊天里的消息、JEI 的配方页。'
                       '只记看到的问题和在哪一站：英文的翻译键名（像 item.hbmsntm.xxx、hbmsntm.xxx 这样带点的字符串）、乱码或方框字、'
                       '文字超出按钮或界面被截断、整句没有翻译的英文。',
                  expect='各站的界面、提示与消息都显示为中文，没有翻译键名、乱码或方框字，没有超出边框或被截断的文字；'
                         '个别专有名词或单位保留英文可以接受，记下位置即可。')


# put in front of the todo of a station that needs to be heard (station key `sound`)
# The jar the stations are played with, named in STATIONS.md (the batch that is under test; --jar and --jar-sha256 replace them for a later one).
JAR = 'build/migration/releases/goal33g2/hbmsntm-1.0.0-goal33g2.jar'
JAR_SHA256 = '8bb4c4291baa9296a7c056b7bece403e48596dffba442877e9b7e4ae5349ae8b'
SOUND_NOTE = '【有声】先确认主音量不是 0，并记下 options.txt 里 soundCategory_master 的值。'


def sign_command(x, z, number, short):
    lines = ['S%d' % number] + list(short[:3])
    if not all(line.isascii() for line in lines):
        raise SystemExit('station %d: sign lines must be ASCII (a sign shows what the player\'s font has): %s' % (number, lines))
    messages = ','.join("'%s'" % json.dumps(line[:15]) for line in lines + [''] * (4 - len(lines)))
    return 'setblock %d %d %d minecraft:oak_sign[rotation=8]{front_text:{messages:[%s]}}' % (x, G, z, messages)


def build_station(ctx, number, station, dy):
    x0 = (number - 1) * SPACING
    sx, sy, sz = station.get('size', (4, 2, 4))
    content_x, content_z = x0, 4
    ctx.step('view', pos=[x0 + 0.5, G + 6, -6.5], pitch=45.0, yaw=0.0, hide_gui=False)
    ctx.step('wait', ticks=10)
    station['build'](ctx, content_x, content_z)
    lo = (content_x - 2, G, content_z - 2)
    hi = (content_x + sx + 1, G + sy + 1, content_z + sz + 1)
    # the template is a working copy: keep it still, or its extractors empty its chests before anyone presses reset. A
    # redstone block under each extractor of the bottom layer, put there before the clone, powers it from outside the
    # cloned volume.
    for x, y, z in extractors(ctx, lo, hi):
        ctx.step('cmd', command='setblock %d %d %d minecraft:redstone_block' % (x, y + dy - 1, z))
    ctx.step('cmd', command='clone %d %d %d %d %d %d %d %d %d replace' % (lo + hi + (lo[0], lo[1] + dy, lo[2])))
    reset = 'clone %d %d %d %d %d %d %d %d %d replace' % ((lo[0], lo[1] + dy, lo[2]) + (hi[0], hi[1] + dy, hi[2]) + lo)
    ctx.step('cmd', command='setblock %d %d %d minecraft:command_block{Command:%s}' % (x0 - 3, G, 0, json.dumps(reset)))
    ctx.step('cmd', command='setblock %d %d %d minecraft:stone_button[face=floor]' % (x0 - 3, G + 1, 0))
    ctx.step('cmd', command=sign_command(x0 - 1, 0, number, station['short']))
    return dict(number=number, id=station['id'], todo=station['todo'], expect=station['expect'], sound=bool(station.get('sound')), sign=[x0 - 1, G, 0],
                reset_block=[x0 - 3, G, 0], content=[list(lo), list(hi)], template=[[lo[0], lo[1] + dy, lo[2]], [hi[0], hi[1] + dy, hi[2]]])


def extractors(ctx, lo, hi):
    """positions of the extractors in a station; each must stand on its bottom layer (see build_station)"""
    ctx.step('wait', ticks=2)
    out = []
    for b in ctx.step('dump', **{'from': list(lo), 'to': list(hi)})['blocks']:
        if b['block'] == 'hbmsntm:crane_extractor':
            x, y, z = (int(v) for v in b['pos'])
            if y != lo[1]:
                raise SystemExit('an extractor above the bottom layer of a station cannot be held still: %s' % ((x, y, z),))
            out.append((x, y, z))
    return out


def block_set(ctx, lo, hi, dy=0):
    """(relative position, block, properties) of every non-air block from lo to hi, as the client sees them."""
    d = ctx.step('dump', **{'from': list(lo), 'to': list(hi)})
    return sorted((b['pos'][0] - lo[0], b['pos'][1] - lo[1], b['pos'][2] - lo[2], b['block'], json.dumps(b.get('props', {}), sort_keys=True))
                  for b in d['blocks'])


CONTAINERS = ('minecraft:chest', 'hbmsntm:crane_extractor', 'hbmsntm:crane_inserter', 'hbmsntm:crane_router', 'hbmsntm:fluid_duct_neo')


def contents(ctx, pos):
    """the server's block entity data of one block, without the position the reply starts with"""
    r = ctx.step('cmd', command='data get block %d %d %d' % tuple(pos), allow_error=True, wait_ticks=2)
    text = ' '.join(m.get('text', '') for m in r.get('messages', []))
    text = re.sub(r'^.*?(has the following block data|拥有以下方块数据)[:：]\s*', '', text)
    # the block entity's own x, y, z differ between the template and the station by design
    return re.sub(r'\b[xyz]: -?\d+, ', '', text)


def reset_check(ctx, r):
    """Clears the station, presses its reset button like a player and compares the station with its template."""
    lo, hi = r['content']
    tlo, thi = r['template']
    bx, by, bz = r['reset_block']
    ctx.step('view', pos=[bx + 0.5, G, bz - 2.5], look_at=[bx + 0.5, G + 1.05, bz + 0.5], fly=False, hide_gui=False)
    ctx.step('wait', ticks=10)
    template = block_set(ctx, tlo, thi)
    ctx.step('cmd', command='fill %d %d %d %d %d %d minecraft:air' % (tuple(lo) + tuple(hi)))
    # items the probe left moving on the belts are entities, which neither the clear nor the clone touches
    box = 'x=%d,y=%d,z=%d,dx=%d,dy=%d,dz=%d' % (tuple(lo) + tuple(h - l + 1 for h, l in zip(hi, lo)))
    for kind in ('minecraft:item', 'hbmsntm:moving_item', 'hbmsntm:moving_package'):
        ctx.step('cmd', command='kill @e[type=%s,%s]' % (kind, box), allow_error=True)
    ctx.step('wait', ticks=4)
    cleared = len(block_set(ctx, lo, hi))
    # the restored extractors are held still the template's way while the contents are compared (the ground under them
    # is put back afterwards)
    held = [(x - tlo[0] + lo[0], y - tlo[1] + lo[1], z - tlo[2] + lo[2]) for x, y, z in extractors(ctx, tlo, thi)]
    ground = {}
    for x, y, z in held:
        below = ctx.step('dump', **{'from': [x, y - 1, z]})['blocks']
        ground[(x, y, z)] = below[0]['block'] if below else 'minecraft:air'
        ctx.step('cmd', command='setblock %d %d %d minecraft:redstone_block' % (x, y - 1, z))
    # the ray may enter the small floor button through a side; any face of the button presses it
    press = ctx.step('use', target=dict(pos=[bx, by + 1, bz], face='up', offset=[0, -0.9, 0]), any_hit=True, after=10)
    after = block_set(ctx, lo, hi)
    hit = press.get('hit') or {}
    # the contents too (feed chests, filters, duct types), read on the server: the template against the restored station
    differ = []
    for dx, dy, dz, block, _ in template:
        if block in CONTAINERS:
            t = contents(ctx, (tlo[0] + dx, tlo[1] + dy, tlo[2] + dz))
            live = contents(ctx, (lo[0] + dx, lo[1] + dy, lo[2] + dz))
            if t != live:
                differ.append(dict(at=[dx, dy, dz], block=block, template=t[:160], restored=live[:160]))
    for (x, y, z), block in ground.items():
        ctx.step('cmd', command='setblock %d %d %d %s' % (x, y - 1, z, block))
    return dict(template_blocks=len(template), cleared_blocks=cleared, after_press_blocks=len(after), contents_differ=differ,
                same_as_template=after == template and not differ and hit.get('pos') == [bx, by + 1, bz], press_hit=hit)


def reply_has(result, text):
    return result.get('status') == 'ok' and any(text in m.get('text', '') for m in result.get('messages', []))


def opening(archive, world, dy, jar, sha256):
    """The lines that open STATIONS.md: one route the user can follow in their own instance, then the notes on the stations."""
    return ['# 站点：%s' % world, '',
            '## 开始之前（在你自己的实例里走，不是开发客户端）', '',
            '1. 装 NeoForge 21.1.228 或更新版本的实例。`mods` 里只放被验的模组 JAR 与 JEI（站点用到 JEI），别的模组都不要：`%s`，SHA-256 `%s`。' % (jar, sha256),
            '2. 把 `%s` 解压进实例的 `saves/`，打开世界 `%s`。载入时若出现任何警告或报错（实验性设置、缺少方块、日志里的红字），请原样记下来一起回报。' % (archive, world),
            '3. 语言选简体中文。',
            '4. 主音量与“方块”音量都不要是 0（选项里的音乐和声音，或 `options.txt` 里的 `soundCategory_master`、`soundCategory_block`）；回报要听声音的站时写明当时 `soundCategory_master` 的值。',
            '5. 把 `config/hbmsntm-common.toml`（第一次启动后才有）里的 `enableMeteorStrikes` 改成 `false`：开发客户端是工具替它关的，你自己的实例默认开着，陨石会砸坏站点。',
            '6. 沿走廊往东走，每个站点有一块写着编号的牌子，旁边命令方块上的石头按钮会把这个站点复原；站点被砸坏或你把它弄乱了，按复位按钮再做。',
            '7. 每个站点回报一项：通过、不通过（写看到了什么）或跳过。没有回报的站点算未执行；到场时已经坏了的站点也算未执行。', '',
            '备选：没有自己的实例时，用开发客户端打开同一个世界：`client.py start <名字> --world %s --lang zh_cn --option soundCategory_master:1.0`'
            '（本机的 `client-options.txt` 写着 `soundCategory_master:0.0` 时客户端是静音的，`--option` 盖过它）。' % world, '',
            '行首写着“有声”的站要听声音，开始之前先确认第 4 步。',
            '复位用的模板放在各站点正上方 %d 格处（最低一层在 y=%d）。人在站点上空飞高到约 y=%d 以上时，模板里带绝对坐标的方块实体'
            '（比如吊车控制台）进入 %d 格的渲染距离，会在站点处多画出一份（第二台吊车）；那不是游戏的毛病，飞回约 y=%d 以下就没有了。'
            % (dy, G + dy, visible_from_y(dy), VIEW_DISTANCE, visible_from_y(dy)), '']


def cmd_build(args):
    modules = [drive.load(ref) for ref in args.scenarios]
    stations = [s for m in modules if m.SCENARIO.get('station') for s in m.STATIONS]
    if not stations:
        raise SystemExit('no station scenarios given')
    if len(stations) > 25:
        raise SystemExit('more than 25 stations (the user budget)')
    dy = template_dy(stations)
    run = drive.Run(argparse.Namespace(out=args.out, run=args.run, argv=args.argv, option=list(args.option)))
    capture = dict(drive.DEFAULT_CAPTURE, lang=args.lang)
    saves = common.CLIENTS / args.client / 'saves' / args.world
    if saves.exists():
        raise SystemExit('world %s already exists in client %s' % (args.world, args.client))
    records, failure, channel = [], None, None
    start_sign_ok = False
    t0 = time.time()
    try:
        channel = drive.start_client(run, args.client, capture)
        channel.hello(args.timeout)
        ctx = drive.Context(run, modules[0], {args.client: channel})
        ctx.step('newworld', world=args.world)
        for command in ('gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'gamerule doMobSpawning false', 'time set 6000',
                        'weather clear', 'setworldspawn 0 -60 -6'):
            ctx.step('cmd', command=command)
        ctx.step('cmd', command=sign_command(START_SIGN['pos'][0], START_SIGN['pos'][1], 0, START_SIGN['short']))
        for number, station in enumerate(stations, 1):
            records.append(build_station(ctx, number, station, dy))
        ctx.step('view', pos=[0.5, G, -6.5], yaw=0.0, pitch=0.0, fly=False, hide_gui=False)
        ctx.step('leave')
        # pack the saved world
        archive = run.dir / ('%s.zip' % args.world)
        with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
            for path in sorted(saves.rglob('*')):
                if path.is_file() and path.name != 'session.lock':
                    z.write(path, Path(args.world) / path.relative_to(saves))
        # reload check
        ctx.step('openworld', world=args.world)
        start = ctx.step('cmd', command='data get block %d %d %d front_text' % (START_SIGN['pos'][0], G, START_SIGN['pos'][1]), allow_fail=True)
        start_sign_ok = reply_has(start, '"S0"')
        for r in records:
            # read back on the server side: the client is never sent a command block's command
            sign = ctx.step('cmd', command='data get block %d %d %d front_text' % tuple(r['sign']), allow_fail=True)
            reset = ctx.step('cmd', command='data get block %d %d %d Command' % tuple(r['reset_block']), allow_fail=True)
            r['reload_check'] = dict(sign_text_ok=reply_has(sign, '"S%d"' % r['number']), reset_command_ok=reply_has(reset, 'clone '))
        # each station works after the reload (its probe), then its reset button really restores it
        by_id = {s['id']: s for s in stations}
        for r in records:
            x0 = (r['number'] - 1) * SPACING
            probe = by_id[r['id']].get('probe')
            if probe:
                ctx.step('view', pos=[x0 + 0.5, G + 6, -6.5], pitch=45.0, yaw=0.0, fly=True, hide_gui=False)
                ok, detail = probe(ctx, x0, 4)
                r['probe'] = dict(ok=bool(ok), detail=detail)
            r['reset_check'] = reset_check(ctx, r)
    except (drive.ClientGone, drive.StepFailed) as e:
        failure = str(e)
    except Exception:
        failure = 'station build error: ' + traceback.format_exc(limit=3).strip().splitlines()[-1]
        traceback.print_exc()
    finally:
        # no channel: the start was refused (the client already runs) or failed, so there is nothing of this run to stop or restore
        if channel is not None:
            restored = drive.stop_client(args.client, channel)
            run.meteors.setdefault(args.client, {})['restored'] = restored
            if restored is not None and not restored['ok']:
                failure = (failure + '; ' if failure else '') + '%s config not restored: %s' % (args.client, restored.get('note') or restored['mismatched'])
    ok = not failure and start_sign_ok and all(r.get('reload_check', {}).get('sign_text_ok') and r['reload_check'].get('reset_command_ok')
                             and r.get('reset_check', {}).get('same_as_template') and r.get('probe', {}).get('ok', True) for r in records)
    data = dict(world=args.world, client=args.client, archive=common.rel(run.dir / ('%s.zip' % args.world)), stations=records,
                start_sign=dict(id=START_SIGN['id'], sign=[START_SIGN['pos'][0], G, START_SIGN['pos'][1]], sign_text_ok=start_sign_ok),
                template_dy=dy, meteors=run.meteors, failure=failure, reload_ok=ok, seconds=round(time.time() - t0, 1),
                needs='NeoForge 21.1.228 or later with the release jar of this mod (and JEI where a station uses it)')
    common.write_json(run.dir / 'stations.json', data)
    lines = opening(Path(data['archive']).name, args.world, dy, getattr(args, 'jar', None) or JAR, getattr(args, 'jar_sha256', None) or JAR_SHA256) + [
             '| 站点 | 怎么做 | 应该看到或听到 | 结果 |', '| --- | --- | --- | --- |',
             '| S0 `%s`（出生点前的牌子，不是单独的站） | %s | %s |  |' % (START_SIGN['id'], START_SIGN['todo'], START_SIGN['expect'])]
    for r in records:
        lines.append('| S%d `%s` | %s%s | %s |  |' % (r['number'], r['id'], SOUND_NOTE if r.get('sound') else '', r['todo'], r['expect']))
    (run.dir / 'STATIONS.md').write_text('\n'.join(lines) + '\n', encoding='utf-8')
    print(json.dumps(dict(stations=len(records), reload_ok=ok, failure=failure, seconds=data['seconds'], archive=data['archive'])))
    return 0 if ok else 1


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest='command', required=True)
    p = sub.add_parser('build')
    p.add_argument('scenarios', nargs='+')
    p.add_argument('--run', required=True)
    p.add_argument('--out')
    p.add_argument('--client', default='solo')
    p.add_argument('--option', action='append', default=[], help='extra options.txt key:value for the build client (passed to client.py start); repeatable')
    p.add_argument('--jar', help='the jar named in STATIONS.md as the one under test (default JAR)')
    p.add_argument('--jar-sha256', help='its SHA-256 written in STATIONS.md (default JAR_SHA256)')
    p.add_argument('--world', default=common.WORLD_PREFIX + 'stations')
    p.add_argument('--argv', default='build/migration/accept/client-argv.json')
    p.add_argument('--lang', default='zh_cn')
    p.add_argument('--timeout', type=int, default=600)
    p.set_defaults(func=cmd_build)
    args = ap.parse_args(argv)
    return args.func(args)


if __name__ == '__main__':
    sys.exit(main())
