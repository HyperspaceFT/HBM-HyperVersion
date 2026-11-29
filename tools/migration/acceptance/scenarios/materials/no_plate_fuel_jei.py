"""The seven plate fuels and the steel pipes bundle are gone from the item registry, the creative tabs and JEI; the steel pipe stays.

Expected (original 1.7.10 / NEO): the original has items plate_fuel_mox, _pu238be, _pu239, _ra226be, _sa326, _u233, _u235 ("... Plate Fuel") and
pipes_steel ("Steel Pipes") (en_US.lang:3928,3959-3965); NEO has no plate fuel (nothing of the PWR, Watz or plate-fuel families is ported) and
no pipes_steel, while pipe_steel ("Steel Pipe", NtmCreativeTabs.java:268, the parts tab) stays. So, read from the running client:
- the registry of the mod holds no item whose id starts with plate_fuel_ and no pipes_steel, and holds pipe_steel;
- no creative tab of the mod lists them, and the parts tab lists pipe_steel;
- JEI's ingredient list, filtered by the name text, shows no plate fuel and no pipes_steel, and shows pipe_steel for its own name. In English the
  texts are "Plate Fuel", "Steel Pipes" (nothing) and "Steel Pipe" (pipe_steel); in Chinese "板状燃料" (nothing) and "钢管" (pipe_steel only: the
  Chinese name of the pipe is the one the original gives the bundle, so only the item ids tell them apart).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import _lib  # noqa: E402

SCENARIO = dict(
    id='materials.no_plate_fuel_jei',
    feature='materials',
    title='No plate fuel and no steel pipes bundle in the registry, the creative tabs and JEI; the steel pipe is still there',
    group='solo',
    capture=dict(window=[854, 480], gui_scale=2, lang='zh_cn', fov=70),
)

H = _lib.H
PIPE = H + 'pipe_steel'
GONE = H + 'pipes_steel'
PLATE_PREFIX = H + 'plate_fuel_'
PARTS_TAB = H + 'parts'
# per language: the search for the plate fuels, the search for the bundle (None: the name is the pipe's own), the search for the pipe
TEXTS = dict(en_us=dict(plate='Plate Fuel', bundle='Steel Pipes', pipe='Steel Pipe'),
             zh_cn=dict(plate='板状燃料', bundle=None, pipe='钢管'))


def expectations():
    return [dict(id='materials.no-plate-fuel-in-creative-jei',
                 text='the mod registers no plate_fuel_* item and no pipes_steel and still has pipe_steel; no creative tab of the mod lists the removed ones and the parts '
                      'tab lists pipe_steel; searching JEI for the plate fuel name (and, in English, "Steel Pipes") finds nothing removed, searching for the pipe finds pipe_steel',
                 source='original en_US.lang:3928,3959-3965 (item.pipes_steel, item.plate_fuel_*); NEO NtmCreativeTabs.java:268 (pipe_steel in the parts tab)')]


def removed(ids):
    return sorted(i for i in ids if i.startswith(PLATE_PREFIX) or i == GONE)


def run(ctx):
    eid = 'materials.no-plate-fuel-in-creative-jei'
    t = TEXTS[ctx.capture['lang']]
    _lib.setup_world(ctx, freeze=False)
    registry = [i['item'] for i in ctx.step('items', namespace='hbmsntm')['items']]
    # the mod's creative tabs: the tab step names every tab it knows when given one that does not exist
    known = ctx.step('tab', tab=H + 'none', allow_fail=True).get('known', [])
    tabs = sorted(k for k in known if k.startswith(H)) or [PARTS_TAB]
    tab_ids = {}
    for tab in tabs:
        r = ctx.step('tab', tab=tab)
        tab_ids[tab] = [i.split('{')[0] for i in r['items']]
    in_tabs = {tab: removed(ids) for tab, ids in tab_ids.items() if removed(ids)}

    def found(text):
        return [s.get('item') for s in ctx.step('jei', action='search', text=text)['found']]

    plate = found(t['plate'])
    bundle = found(t['bundle']) if t['bundle'] else found(t['pipe'])
    pipe = found(t['pipe'])
    ctx.step('jei', action='search', text='')
    ok = (not removed(registry) and PIPE in registry and not in_tabs and PIPE in tab_ids.get(PARTS_TAB, [])
          and not removed(plate) and not removed(bundle) and PIPE in pipe and (t['bundle'] is None or not bundle))
    ctx.check(eid, ok, 'registry: %d items, removed ones %s, pipe_steel %s; tabs read %s, removed ones listed %s, pipe_steel in the parts tab %s; '
              'JEI "%s": %s; "%s": %s; "%s": %s' % (
                  len(registry), removed(registry), PIPE in registry, tabs, in_tabs, PIPE in tab_ids.get(PARTS_TAB, []),
                  t['plate'], plate[:5], t['bundle'] or t['pipe'], bundle[:5], t['pipe'], pipe[:5]))
