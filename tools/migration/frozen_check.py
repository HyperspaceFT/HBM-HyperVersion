#!/usr/bin/env python3
"""Frozen-name check of the final chain (README "批次验证链"): names a release has published must not change.

Every list in migration/frozen/ is checked by the checker its file name selects (KINDS); a list with no checker fails, and so
does a missing list of a known kind whose source exists (a data directory, the kind's export file or the Java sources), so
deleting a list does not drop its guard.
Run from the NEO root: python3 -B -X utf8 tools/migration/frozen_check.py [--root DIR] [--gametest-log PATH] [--current KIND]. Exit 0 when every list holds.

item-tags.txt: the item tags NEO publishes, read from the generated and the hand-written data directory, merged
(src/generated/resources/data and src/main/resources/data, <ns>/tags/item) of the namespaces NEO owns or adds to (NAMESPACES). Two sections:
  [names]    one tag per line (c:ingots/steel): a tag NEO itself names. Each must be generated; a generated tag in these
             namespaces that is neither listed here nor under [members] fails, so a new name is added to the list on purpose.
  [members]  "tag item" per line: an item NEO adds to a tag it does not name (a NeoForge tag such as c:ores/iron). Each
             listed member must be in the generated tag, and the tag must hold no member that is not listed.
registry-ids.txt, block-entity-types.txt, config-keys.txt: names read from the running game, not from the source. The GameTest
Goal32DGameTests.frozen_name_export writes the same three files to build/migration/frozen-export/ on every GameTest run: every
registry key in NEO's namespace by registry (built-in and data-driven; block entity types in their own file; [hbm:fluid_id] holds
HBM's numeric fluid IDs with their names, which tanks save), and the keys of the common, server and client config specs. Each
[section] of the list must equal the exported section: a listed name that is not exported was renamed or removed, an exported
name that is not listed is new and is added to the list on purpose. A section on one side only fails. NBT field names are in
nbt-keys.txt and block-entity-nbt-keys.txt below.
enum-ordinals.txt, positional-tables.txt: ordered lists, read from the same export. A line is "<number> <name>" and the number is
the key: a listed number that is not exported, or exported with another name, was changed or removed (an inserted, swapped,
renamed or deleted constant lands here); an exported number that is not listed is new and must be registered, and the message
says "appended at the end" when it lies above the highest listed number. A line that is not "<number> <name>" fails.
block-state-properties.txt: one [block] per block that has properties, a line per property, "<property>=<v1>,<v2>,...". A listed
property that is not exported, or a listed value that is no longer a possible value, fails; a new property fails, and values
beyond the listed ones fail as a grown value range that is registered on purpose. The order of the values is not compared.
machine-recipes.txt, commands.txt, nbt-keys.txt, block-entity-nbt-keys.txt: plain sets per section, read from the export like
registry-ids.txt (block-entity-nbt-keys.txt is written by the block entity round trip of Goal32DGameTests, nbt-keys.txt by
Goal33BGameTests).
data-tags.txt, data-ids.txt: read from the data directories (src/generated/resources/data and src/main/resources/data, merged).
  data-tags  [<tag type>] by the path under tags/ ([block], [damage_type], [worldgen/structure], [item], ...). A tag in the
             namespaces hbmsntm and ntm is listed by name ("ns:path"); a tag in any other namespace is pinned per member
             ("ns:path member"; "#ns:path" references stay verbatim; a member may be a string or an {"id": ...} object). Item
             tags of the namespaces c, ntm and hbmsntm are left out: item-tags.txt owns them. A tag in both directories is merged.
  data-ids   [recipe], [loot_table], [advancement]: "ns:path" of every json file under data/<ns>/<type>/ of both directories.
save-format-names.txt, item-data-keys.txt: written by hand, "<name> <path>:<line> [<literal>]" per line. The path is relative to
the NEO root and must exist inside it, the line is a positive number that is for the reader only (it is not compared), and the
file must contain "<literal>" in double quotes (the literal defaults to the name). There is no export to compare with, so a
hand-written list cannot see a new name that nobody listed. The literal is looked for in the whole file, so a comment or another
string that holds "<literal>" keeps a line passing after the key itself was renamed or removed; the line number, the tag type and
the way a key is built are not compared either.
A [section] header or a line given twice in one list (or one export) fails for every kind. A missing list fails when its source
exists: the export file for the exported kinds, either data directory for item-tags and the data kinds, src/main/java for the
hand-written kinds. With --gametest-log every exported kind needs its list whether or not its export exists.
Options:
  --current KIND       print, in list format, what the check compares the KIND list against (the export normalised and sorted,
                       or the sets read from the data; for item-tags the tags of both data directories as "[generated]" lines "tag member",
                       a tag without members as its bare name) and exit 0. A hand-written kind has no current side: exit 2.
  --diff KIND          print, section by section in the list's own format, only the current names the KIND list does not hold yet
                       (item-tags: a new tag under [names], a new member of a tag listed under [members] there; an ordered kind:
                       "<number> <name>"; block-state-properties: the current line of each new or grown property) and exit 0.
                       Names the list holds that are gone are not printed: the check reports them. A hand-written kind: exit 2.
  --append KIND        write the --diff lines into the KIND list, each at the end of its section (a new section at the end of the
                       file), then check that list. Only for the set kinds, item-tags and the two ordered kinds, whose new numbers
                       must lie above the highest listed one. Nothing is written, exit 1, when a listed name is gone or changed
                       (or an ordered kind gains a number inside the listed range); block-state-properties (a grown range changes a
                       line) and the hand-written kinds are not appended to: exit 2.
  --gametest-log PATH  every export file the run reads must be modified no earlier than PATH was created (st_birthtime); an older
                       export fails, and so does a missing log or a platform without a creation time. Only the two times are
                       compared: whether the log belongs to this run or the run succeeded, and whether sources changed after it,
                       is not read (batch.py package checks the sources).
Lines starting with # and blank lines are ignored. Python standard library only.
"""
import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
FROZEN = "migration/frozen"
GENERATED_DATA = "src/generated/resources/data"
MAIN_DATA = "src/main/resources/data"
SOURCES = "src/main/java"
EXPORT = "build/migration/frozen-export"
NAMESPACES = ("c", "ntm", "hbmsntm")
LISTED_BY_NAME = ("hbmsntm", "ntm")
ID_TYPES = ("recipe", "loot_table", "advancement")
NUMBERED = re.compile(r"(-?\d+) (\S.*)")


def read_sections(path: Path, label: str = "") -> dict:
    sections, current = {}, None
    name = label or path.name
    for number, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("[") and line.endswith("]"):
            if line[1:-1] in sections:
                raise ValueError(f"{name}:{number}: the section {line} is opened twice")
            current = sections[line[1:-1]] = []
            continue
        if current is None:
            raise ValueError(f"{name}:{number}: a line before any [section]")
        current.append((number, line))
    return sections


def only_lines(sections: dict) -> dict:
    return {name: [line for _, line in lines] for name, lines in sections.items()}


def repeated(path: Path, name: str, lines: list[str], side: str = "lists") -> list[str]:
    duplicates = sorted(line for line, count in Counter(lines).items() if count > 1)
    return [f"{path.name}: [{name}] {side} {duplicates} more than once"] if duplicates else []


def generated_item_tags(root: Path) -> dict:
    """{'ns:path': [values]} of the item tags in NAMESPACES, from the generated and the hand-written data directory, merged."""
    tags = {}
    for ns in NAMESPACES:
        for tree in (GENERATED_DATA, MAIN_DATA):
            base = root / tree / ns / "tags" / "item"
            for path in sorted(base.rglob("*.json")) if base.is_dir() else []:
                data = json.loads(path.read_text(encoding="utf-8"))
                values = [v["id"] if isinstance(v, dict) else v for v in data.get("values", [])]
                tags.setdefault(f"{ns}:{path.relative_to(base).with_suffix('').as_posix()}", []).extend(values)
    return tags


def check_item_tags(path: Path, root: Path) -> list[str]:
    problems = []
    sections = read_sections(path)
    unknown = sorted(set(sections) - {"names", "members"})
    if unknown:
        problems.append(f"{path.name}: unknown sections {unknown}")
    problems += repeated(path, "names", [line for _, line in sections.get("names", [])])
    names = {line: number for number, line in sections.get("names", [])}
    members = {}
    for number, line in sections.get("members", []):
        parts = line.split()
        if len(parts) != 2:
            problems.append(f"{path.name}:{number}: a member line is 'tag item': {line!r}")
            continue
        members.setdefault(parts[0], set()).add(parts[1])
    problems += repeated(path, "members", [line for _, line in sections.get("members", [])])
    tags = generated_item_tags(root)
    for name, number in sorted(names.items()):
        if name not in tags:
            problems.append(f"{path.name}:{number}: published tag {name} is neither generated nor hand-written (renamed or removed)")
        if name in members:
            problems.append(f"{path.name}:{number}: {name} is listed both as a name and under [members]")
    for tag, items in sorted(members.items()):
        values = set(tags.get(tag, []))
        missing = sorted(items - values)
        extra = sorted(v for v in values - items)
        if missing:
            problems.append(f"{path.name}: {tag} no longer holds the listed members {missing}")
        if extra:
            problems.append(f"{path.name}: {tag} holds members the list does not register {extra}")
    for tag in sorted(set(tags) - set(names) - set(members)):
        problems.append(f"{path.name}: item tag {tag} is not in the frozen list (add it under [names] once it is meant to be published)")
    return problems


# What a section comparison says, by where the current side comes from: a section gone, a section new, a line gone, a line new.
EXPORT_WORDS = ("is not exported any more (the registry or config is gone)", "the exported [{name}] is not in the list ({count} names)",
                "is listed but not exported (renamed or removed)", "is exported but not listed (add it once it is meant to be published)")
DATA_WORDS = ("has no entries in the data any more", "the data holds a [{name}] that is not in the list ({count} names)",
              "is listed but not in the data (renamed or removed)", "is in the data but not listed (add it once it is meant to be published)")


def compare_sets(path: Path, name: str, listed: list[str], current: list[str], words: tuple) -> list[str]:
    problems = []
    have, want = set(current), set(listed)
    for line in sorted(want - have):
        problems.append(f"{path.name}: [{name}] {line} {words[2]}")
    for line in sorted(have - want):
        problems.append(f"{path.name}: [{name}] {line} {words[3]}")
    return problems


def numbered_lines(path: Path, name: str, lines: list[str], side: str) -> tuple[dict, list[str]]:
    """{number: line rest} of an ordered section, and the problems of the lines that do not parse."""
    table, written, problems = {}, {}, []
    for line in lines:
        match = NUMBERED.fullmatch(line)
        if match is None:
            problems.append(f"{path.name}: [{name}] malformed {side} line {line!r} (a line is '<number> <name>')")
            continue
        number, rest = int(match.group(1)), match.group(2)
        # The number is the key, so 01 FERN and 1 FERN are the same entry given twice; repeated() reports a line written the same way.
        if number in table and written[number] != line:
            problems.append(f"{path.name}: [{name}] {side} gives the number {number} twice ({written[number]!r} and {line!r})")
        table.setdefault(number, rest)
        written.setdefault(number, line)
    return table, problems


def compare_ordered(path: Path, name: str, listed: list[str], current: list[str], words: tuple) -> list[str]:
    want, problems = numbered_lines(path, name, listed, "listed")
    have, more = numbered_lines(path, name, current, "exported")
    problems += more
    for number in sorted(want):
        if have.get(number) != want[number]:
            now = f"is exported as {have[number]!r}" if number in have else "is not exported"
            problems.append(f"{path.name}: [{name}] {number} {want[number]} was changed or removed ({number} {now})")
    top = max(want, default=None)
    for number in sorted(set(have) - set(want)):
        tail = " (appended at the end)" if top is None or number > top else ""
        problems.append(f"{path.name}: [{name}] {number} {have[number]} is new and must be registered{tail}")
    return problems


def property_lines(path: Path, name: str, lines: list[str], side: str) -> tuple[dict, list[str]]:
    """{property: [values]} of a block's section, and the problems of the lines that do not parse."""
    table, problems = {}, []
    for line in lines:
        prop, equals, rest = line.partition("=")
        values = rest.split(",")
        if not prop or not equals or not all(values) or len(set(values)) != len(values):
            problems.append(f"{path.name}: [{name}] malformed {side} line {line!r} (a line is '<property>=<value>,<value>...' without empty or repeated values)")
            continue
        if table.setdefault(prop, values) != values:
            problems.append(f"{path.name}: [{name}] {side} gives the property {prop} twice")
    return table, problems


def compare_properties(path: Path, name: str, listed: list[str], current: list[str], words: tuple) -> list[str]:
    want, problems = property_lines(path, name, listed, "listed")
    have, more = property_lines(path, name, current, "exported")
    problems += more
    for prop in sorted(set(want) | set(have)):
        if prop not in have:
            problems.append(f"{path.name}: [{name}] property {prop} is listed but not exported (removed)")
        elif prop not in want:
            problems.append(f"{path.name}: [{name}] property {prop} is new and must be registered ({','.join(have[prop])})")
        else:
            for value in sorted(set(want[prop]) - set(have[prop])):
                problems.append(f"{path.name}: [{name}] {prop} no longer takes the listed value {value} (removed)")
            for value in sorted(set(have[prop]) - set(want[prop])):
                problems.append(f"{path.name}: [{name}] {prop} takes the value {value} that is not listed: the value range grew, register it")
    return problems


def compare_sections(path: Path, listed: dict, current: dict, words: tuple, compare) -> list[str]:
    problems = []
    for name in sorted(set(listed) | set(current)):
        if name not in current:
            problems.append(f"{path.name}: [{name}] {words[0]}")
            continue
        if name not in listed:
            problems.append(f"{path.name}: {words[1].format(name=name, count=len(current[name]))}")
            continue
        problems += repeated(path, name, listed[name])
        problems += repeated(path, name, current[name], "holds")
        problems += compare(path, name, listed[name], current[name], words)
    return problems


def check_exported(path: Path, root: Path, compare=compare_sets) -> list[str]:
    """A list whose sections must equal the sections of the same file in EXPORT."""
    export = root / EXPORT / path.name
    if not export.is_file():
        return [f"{path.name}: no export {EXPORT}/{path.name} (it is written by the GameTest run: Goal32DGameTests or Goal33BGameTests)"]
    listed = only_lines(read_sections(path))
    exported = only_lines(read_sections(export, f"export {path.name}"))
    return compare_sections(path, listed, exported, EXPORT_WORDS, compare)


def check_ordered(path: Path, root: Path) -> list[str]:
    return check_exported(path, root, compare_ordered)


def check_properties(path: Path, root: Path) -> list[str]:
    return check_exported(path, root, compare_properties)


def data_json(path: Path, root: Path) -> dict:
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except ValueError as error:
        raise ValueError(f"{path.relative_to(root).as_posix()}: not readable json ({error})") from error


def data_namespaces(root: Path):
    for tree in (GENERATED_DATA, MAIN_DATA):
        base = root / tree
        if base.is_dir():
            yield from sorted(path for path in base.iterdir() if path.is_dir())


def data_tags(root: Path) -> dict:
    """{tag type: sorted lines} of the tags in both data directories, merged."""
    sections, pinned = {}, {}
    for ns in data_namespaces(root):
        base = ns / "tags"
        for path in sorted(base.rglob("*.json")) if base.is_dir() else []:
            parts = path.relative_to(base).with_suffix("").parts
            depth = 2 if parts[0] == "worldgen" else 1
            kind, tag = "/".join(parts[:depth]), f"{ns.name}:{'/'.join(parts[depth:])}"
            if len(parts) <= depth or (kind == "item" and ns.name in NAMESPACES):
                continue
            lines = sections.setdefault(kind, set())
            if ns.name in LISTED_BY_NAME:
                lines.add(tag)
                continue
            members = pinned.setdefault((kind, tag), set())
            for value in data_json(path, root).get("values", []):
                if isinstance(value, dict):
                    if "id" not in value:
                        raise ValueError(f"{path.relative_to(root).as_posix()}: a tag value without an id: {value}")
                    value = value["id"]
                members.add(value)
    for (kind, tag), members in pinned.items():
        # A tag of another namespace with no member (also one that only replaces) is listed by its bare name.
        if members:
            sections[kind].update(f"{tag} {value}" for value in members)
        else:
            sections[kind].add(tag)
    return {kind: sorted(lines) for kind, lines in sections.items() if lines}


def data_ids(root: Path) -> dict:
    """{type: sorted ids} of every json file under data/<ns>/<type>/ in both data directories."""
    sections = {}
    for ns in data_namespaces(root):
        for kind in ID_TYPES:
            base = ns / kind
            for path in sorted(base.rglob("*.json")) if base.is_dir() else []:
                sections.setdefault(kind, set()).add(f"{ns.name}:{path.relative_to(base).with_suffix('').as_posix()}")
    return {kind: sorted(ids) for kind, ids in sections.items()}


DATA_READERS = {"data-tags": data_tags, "data-ids": data_ids}


def check_data(path: Path, root: Path) -> list[str]:
    return compare_sections(path, only_lines(read_sections(path)), DATA_READERS[path.stem](root), DATA_WORDS, compare_sets)


def check_sourced(path: Path, root: Path) -> list[str]:
    """Each line names a literal and where it is written in the sources; the line number is for the reader only."""
    problems, top = [], root.resolve()
    for name, lines in read_sections(path).items():
        problems += repeated(path, name, [line for _, line in lines])
        for number, line in lines:
            where = f"{path.name}:{number}"
            parts = line.split(None, 2)
            location, _, row = parts[1].rpartition(":") if len(parts) > 1 else ("", "", "")
            if not location:
                problems.append(f"{where}: a line is '<name> <path>:<line> [<literal>]': {line!r}")
                continue
            if not (row.isascii() and row.isdecimal() and int(row) > 0):
                problems.append(f"{where}: {location}:{row} has no positive line number")
                continue
            source = (root / location).resolve()
            if Path(location).is_absolute() or ".." in Path(location).parts or not source.is_relative_to(top):
                problems.append(f"{where}: {location} is not a path inside the NEO root")
                continue
            if not source.is_file():
                problems.append(f"{where}: {location} does not exist (the source of {parts[0]} moved or was removed)")
                continue
            literal = parts[2].strip() if len(parts) > 2 else parts[0]
            if f'"{literal}"' not in source.read_text(encoding="utf-8", errors="replace"):
                problems.append(f'{where}: {location} no longer contains "{literal}" (renamed or removed)')
    return problems


KINDS = {"item-tags": check_item_tags, "registry-ids": check_exported, "block-entity-types": check_exported, "config-keys": check_exported,
         "enum-ordinals": check_ordered, "positional-tables": check_ordered, "block-state-properties": check_properties,
         "machine-recipes": check_exported, "commands": check_exported, "nbt-keys": check_exported, "block-entity-nbt-keys": check_exported,
         "data-tags": check_data, "data-ids": check_data, "save-format-names": check_sourced, "item-data-keys": check_sourced}
# Where each kind reads its current side: the generated item tags, the GameTest export, the data directories, or nowhere.
TAGS, EXPORTED, DATA, SOURCED = "tags", "export", "data", "sourced"
FAMILIES = {check_item_tags: TAGS, check_exported: EXPORTED, check_ordered: EXPORTED, check_properties: EXPORTED, check_data: DATA, check_sourced: SOURCED}


def family(kind: str) -> str:
    return FAMILIES[KINDS[kind]]


def creation_time(path: Path):
    return getattr(path.stat(), "st_birthtime", None)


def stale_exports(root: Path, lists: list[Path], log: Path) -> list[str]:
    """The exports a run reads must have been written by the GameTest run whose log is `log`."""
    if not log.is_file():
        return [f"the GameTest log {log} does not exist"]
    created = creation_time(log)
    if created is None:
        return [f"this platform gives no creation time (st_birthtime) for the GameTest log {log}, so the exports cannot be dated"]
    exports = [path.name for path in lists if path.stem in KINDS and family(path.stem) == EXPORTED and (root / EXPORT / path.name).is_file()]
    return [f"{name}: export older than the GameTest run ({EXPORT}/{name} was written before {log.name} was created)"
            for name in exports if (root / EXPORT / name).stat().st_mtime < created]


def sources_of(kind: str, root: Path) -> list[Path]:
    """What must not exist while the list of `kind` is missing: any one of these."""
    return {TAGS: [root / GENERATED_DATA, root / MAIN_DATA], EXPORTED: [root / EXPORT / f"{kind}.txt"],
            DATA: [root / GENERATED_DATA, root / MAIN_DATA], SOURCED: [root / SOURCES]}[family(kind)]


def check(root: Path, gametest_log: Path | None = None) -> tuple[list[str], list[str]]:
    """(checked list files, problems)."""
    folder = root / FROZEN
    lists = sorted(folder.glob("*.txt")) if folder.is_dir() else []
    problems = []
    if not lists:
        problems.append(f"no frozen lists in {FROZEN}")
    present = {path.stem for path in lists}
    for kind in sorted(KINDS):
        if kind in present:
            continue
        source = next((path for path in sources_of(kind, root) if path.exists()), None)
        if source is not None:
            problems.append(f"{kind}.txt: the list is missing from {FROZEN} although {source.relative_to(root).as_posix()} exists")
        elif gametest_log is not None and family(kind) == EXPORTED:
            problems.append(f"{kind}.txt: the list is missing from {FROZEN} (a GameTest run is checked, and it writes {EXPORT}/{kind}.txt)")
    for path in lists:
        checker = KINDS.get(path.stem)
        if checker is None:
            problems.append(f"{path.name}: no checker for this kind of list (known: {sorted(KINDS)})")
            continue
        try:
            problems += checker(path, root)
        except ValueError as error:
            problems.append(str(error))
    if gametest_log is not None:
        problems += stale_exports(root, lists, gametest_log)
    return [p.name for p in lists], problems


def ordered_key(line: str):
    match = NUMBERED.fullmatch(line)
    return (0, int(match.group(1)), line) if match else (1, 0, line)


def current_sections(kind: str, root: Path) -> dict:
    """{section: lines} the list of `kind` is compared against."""
    if family(kind) == TAGS:
        lines = []
        for tag, values in sorted(generated_item_tags(root).items()):
            lines += [f"{tag} {value}" for value in sorted(set(values))] or [tag]
        return {"generated": lines}
    if family(kind) == DATA:
        return DATA_READERS[kind](root)
    export = root / EXPORT / f"{kind}.txt"
    if not export.is_file():
        raise ValueError(f"no export {EXPORT}/{kind}.txt (it is written by the GameTest run: Goal32DGameTests or Goal33BGameTests)")
    key = ordered_key if KINDS[kind] is check_ordered else None
    return {name: sorted(set(lines), key=key) for name, lines in only_lines(read_sections(export, f"export {kind}.txt")).items()}


def list_path(kind: str, root: Path) -> Path:
    path = root / FROZEN / f"{kind}.txt"
    if not path.is_file():
        raise ValueError(f"no list {FROZEN}/{kind}.txt")
    return path


def list_delta(kind: str, root: Path) -> tuple[dict, list[str]]:
    """({section: lines the list lacks, in list format}, [listed names that are gone or changed]) of a list and its current side."""
    path = list_path(kind, root)
    listed = only_lines(read_sections(path))
    new, gone = {}, []
    if family(kind) == TAGS:
        tags = {tag: set(values) for tag, values in generated_item_tags(root).items()}
        names = set(listed.get("names", []))
        members = {}
        for line in listed.get("members", []):
            tag, _, item = line.partition(" ")
            members.setdefault(tag, set()).add(item)
        gone += [f"[names] {name}" for name in sorted(names - set(tags))]
        gone += [f"[members] {tag} {item}" for tag, items in sorted(members.items()) for item in sorted(items - tags.get(tag, set()))]
        added_names = sorted(set(tags) - names - set(members))
        added_members = [f"{tag} {item}" for tag, items in sorted(members.items()) for item in sorted(tags.get(tag, set()) - items)]
        return {key: lines for key, lines in (("names", added_names), ("members", added_members)) if lines}, gone
    current = current_sections(kind, root)
    for name in sorted(set(listed) | set(current)):
        want, have = listed.get(name, []), current.get(name, [])
        if KINDS[kind] is check_ordered:
            want_rows, have_rows = numbered_lines(path, name, want, "listed")[0], numbered_lines(path, name, have, "exported")[0]
            gone += [f"[{name}] {number} {want_rows[number]}" for number in sorted(want_rows) if have_rows.get(number) != want_rows[number]]
            top = max(want_rows, default=None)
            fresh = sorted(set(have_rows) - set(want_rows))
            gone += [f"[{name}] {number} {have_rows[number]} is new inside the listed range (highest listed {top})" for number in fresh if top is not None and number < top]
            lines = [f"{number} {have_rows[number]}" for number in fresh]
        elif KINDS[kind] is check_properties:
            # The order of the values is not compared: a line is new when its property is new or takes a value not listed.
            want_props, have_props = property_lines(path, name, want, "listed")[0], property_lines(path, name, have, "exported")[0]
            lines = [f"{prop}={','.join(values)}" for prop, values in sorted(have_props.items())
                     if prop not in want_props or set(values) - set(want_props[prop])]
            gone += [f"[{name}] {prop}" for prop, values in sorted(want_props.items()) if prop not in have_props or set(values) - set(have_props[prop])]
        else:
            lines = sorted(set(have) - set(want))
            gone += [f"[{name}] {line}" for line in sorted(set(want) - set(have))]
        if lines:
            new[name] = lines
    return new, gone


def print_diff(kind: str, root: Path) -> int:
    if kind not in KINDS:
        print(f"frozen_check: no such kind {kind!r} (known: {sorted(KINDS)})", file=sys.stderr)
        return 2
    if family(kind) == SOURCED:
        print(f"frozen_check: {kind} is written by hand and has no current side to compare", file=sys.stderr)
        return 2
    try:
        new, _ = list_delta(kind, root)
    except ValueError as error:
        print(f"frozen_check: {error}", file=sys.stderr)
        return 1
    for index, name in enumerate(new):
        print(("\n" if index else "") + f"[{name}]")
        for line in new[name]:
            print(line)
    return 0


def append_list(kind: str, root: Path) -> int:
    if kind not in KINDS:
        print(f"frozen_check: no such kind {kind!r} (known: {sorted(KINDS)})", file=sys.stderr)
        return 2
    if family(kind) == SOURCED or KINDS[kind] is check_properties:
        print(f"frozen_check: {kind} is not appended to (a hand-written list, or a grown value range changes a line); edit it by hand", file=sys.stderr)
        return 2
    try:
        new, gone = list_delta(kind, root)
    except ValueError as error:
        print(f"frozen_check: {error}", file=sys.stderr)
        return 1
    if gone:
        for line in gone:
            print(f"frozen_check: {kind}.txt {line} is gone or changed")
        print(f"frozen_check: nothing appended to {kind}.txt; a listed name that is gone or changed is never fixed by appending")
        return 1
    path = list_path(kind, root)
    data = path.read_bytes()
    newline = "\r\n" if b"\r\n" in data else "\n"
    lines = data.decode("utf-8").splitlines()
    headers = {line.strip()[1:-1]: index for index, line in enumerate(lines) if line.strip().startswith("[") and line.strip().endswith("]")}
    for name in sorted(new, key=lambda section: headers.get(section, len(lines)), reverse=True):
        if name not in headers:
            continue
        end = min([index for index in headers.values() if index > headers[name]] + [len(lines)])
        last = end - 1
        while last > headers[name] and not lines[last].strip():
            last -= 1
        lines[last + 1:last + 1] = new[name]
    for name in [section for section in new if section not in headers]:
        if lines and lines[-1].strip():
            lines.append("")
        lines += [f"[{name}]"] + new[name]
    path.write_bytes((newline.join(lines) + newline).encode("utf-8"))
    count = sum(len(rows) for rows in new.values())
    problems = KINDS[kind](path, root)
    for problem in problems:
        print("FAIL " + problem)
    print(f"frozen_check: appended {count} lines to {kind}.txt ({', '.join(f'[{name}] {len(rows)}' for name, rows in new.items()) or 'nothing new'}); "
          f"{len(problems)} problems")
    return 1 if problems else 0


def print_current(kind: str, root: Path) -> int:
    if kind not in KINDS:
        print(f"frozen_check: no such kind {kind!r} (known: {sorted(KINDS)})", file=sys.stderr)
        return 2
    if family(kind) == SOURCED:
        print(f"frozen_check: {kind} is written by hand and has no current side to print", file=sys.stderr)
        return 2
    try:
        sections = current_sections(kind, root)
    except ValueError as error:
        print(f"frozen_check: {error}", file=sys.stderr)
        return 1
    for index, name in enumerate(sorted(sections)):
        print(("\n" if index else "") + f"[{name}]")
        for line in sections[name]:
            print(line)
    return 0


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--root", default=str(REPO), help="the NEO root (default: this checkout)")
    ap.add_argument("--current", metavar="KIND", help="print what the list of KIND is compared against, in list format")
    ap.add_argument("--diff", metavar="KIND", help="print only the current names the list of KIND does not hold yet, in list format")
    ap.add_argument("--append", metavar="KIND", help="append those names to the list of KIND (set and ordered kinds only)")
    ap.add_argument("--gametest-log", help="the GameTest log: no export read may be older than its creation")
    args = ap.parse_args(argv)
    if args.current:
        return print_current(args.current, Path(args.root))
    if args.diff:
        return print_diff(args.diff, Path(args.root))
    if args.append:
        return append_list(args.append, Path(args.root))
    lists, problems = check(Path(args.root), Path(args.gametest_log) if args.gametest_log else None)
    for problem in problems:
        print("FAIL " + problem)
    print(f"frozen_check: {len(lists)} lists ({', '.join(lists) or '-'}), {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
