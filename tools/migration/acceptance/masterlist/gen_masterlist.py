#!/usr/bin/env python3
"""Build a unified-acceptance master list, its generation report and a per-feature summary.

How to rerun (from the NEO root /Users/ft2x/IdeaProjects/HBMCode/HBM-HyperVersion):

    python3 -B -X utf8 tools/migration/acceptance/masterlist/gen_masterlist.py \
        --label "Goal N" --gametest-log build/migration/<chain>/final/gametest.log \
        --out migration/<LIST>.md --report build/migration/<batch>/masterlist/report.md \
        --features-out build/migration/<batch>/masterlist/features.md

    # after a lane of this batch reruns a scenario file, point the file at the new run and drop
    # its pending mark (repeatable; the run is looked up under build/migration/acceptance-runs/
    # and under each `run_roots` entry of mapping.toml or --run-root, or give a full directory path):
    ... --map oil-extraction/mainline_stage5=<run> --map rbmk-console/mp_console=<run>

    # check only (exit 1 on problems, writes nothing); another inputs directory / GameTest source tree:
    ... --check      ... --inputs DIR      ... --gametest-src DIR

The label, every output path and the GameTest log come from parameters; without --out, --report and
--features-out the three files go to build/migration/masterlist/ (masterlist.md, report.md, features.md). A
list that was generated once is a historical record: give the next Goal its own --out and never regenerate the old one.

Inputs (inputs/ next to this script, or --inputs):
    inputs/mapping.toml     scenario file -> run directory, with source, lane, group, pending
    inputs/candidates.toml  hand-placed rows (candidate sections, GameTest rows, stations,
                            stability, release form), annotations and overrides
    migration/*-candidates.toml  (--batch-candidates) each batch's "主清单候选" as [[row]] tables with the fields and
                            checks of a candidates.toml [[row]]; their rows join the hand-placed ones, an id given twice
                            (in two files or in one) is a problem, and a table other than [[row]] is a problem
    inputs/budget.toml      measured stage and session times given by the task book, and a [text] table with the
                            wording that belongs to one Goal (intro, header notes, provenance regex, ...); without
                            [stages] and [stage_refs] the budget sections are left out
Lane results of this batch: a [[run]] or [[row]] may carry `filled_by` (the lane of this batch that produced it) and
`note` (appended to the result); a candidate [[row]] may carry `verdict` (pass/fail/review/not-run/record, used only
for the counts; a candidate without one is rendered as a dash and listed in the report and on stdout). [[replaced]] in candidates.toml records where a placeholder row went (old id -> new ids, lane, why);
the generator checks that every new id is a row and that the old id is gone, or still there when the entry has
`kept = true` or no new ids (the row stays, the reason is in `why`). Groups starting with "只在批次里跑" are left
out of the dedicated-server session table.
A candidate [[row]] may name a `check_log` (a path under the NEO root) and a `check_ok` regex: the row passes when the
log exists and matches, fails when it exists and does not, and is not run (and pending on the log) while it is missing.
`final_chain = true` on a candidate row marks a row that was redone on the final build (its passing counts as ran on the final code).
Passing rows are split in the counts by where their result comes from: runs whose name starts with an entry of
[text] `final_run_prefixes`, rows whose expectation id is in [text] `final_ids` (rows the user's no-rerun rule exempts
whose run also holds other rows) and GameTest or check-log rows ran on the final code; passing rows of the batch-only groups
are batch evidence; the others are waiting for the unified acceptance to rerun them. A row that is pending is counted
as pending, whatever its last verdict was. [text] `group_solo_extra` names the single-player group of the extra script
files that the stage line adds up with; budget.toml `station_minutes` (station -> minutes, checked against the station
rows), `station_walk_min`, `station_extra_min`, `two_person_min`, `opening_min`, `review_min`, `main_run_limit_min`, `mp_limit_min` (dedicated group, default 20) and `solo_limit_min` (default 45)
build the station and total lines of the budget table.
GameTest rows are checked against src/main/java/com/hbm/gametest/ (--gametest-src) and the final-chain log
(--gametest-log, required).

Feature ownership: every row has a feature. A scenario row takes the prefix of its expectation id (before the
first dot) unless its [[run]] or an [[override]] names a `feature`; a candidate [[row]] takes its `feature` field, or
its id prefix when that is a feature of --features (default migration/features.json). GameTest, station and
outside-the-game rows therefore name their feature in candidates.toml. features.md lists per feature its rows
and verdicts; a row without a feature, a feature without rows and a name that is not in --features are listed, never
dropped. The lane of a scenario row is set by its [[run]] in mapping.toml or an [[override]] in candidates.toml; the
lane of a candidate row by its [[row]].

The script reads results only; it starts nothing and changes nothing but the three output files.
"""
import argparse
import collections
import fnmatch
import json
import re
import shlex
import sys
import tomllib
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]  # .../HBM-HyperVersion
RUN_ROOTS = [ROOT / "build/migration/acceptance-runs"]  # extended by mapping.toml `run_roots` and --run-root
GT_DIR = ROOT / "src/main/java/com/hbm/gametest"
INPUTS = HERE / "inputs"
FEATURES_JSON = ROOT / "migration/features.json"
BATCH_CANDIDATES = ROOT / "migration"  # README "任务书与卡片的写法" item 9: migration/<batch>-candidates.toml
OUT_DIR = ROOT / "build/migration/masterlist"
LANES = ["只留 GameTest（规则 2）", "脚本（单人）", "脚本（专服）", "用户站点", "游戏外脚本"]
VERDICT = {"pass": "通过", "fail": "不通过", "review": "待人看", "not-run": "未执行", "record": "记录"}
VKEYS = ["通过", "不通过", "待人看", "未执行", "记录", "待重跑／待定", "—"]
VKEY_LABEL = {"—": "没有判定"}
PASS_CLASSES = ["已在最后的代码上跑过", "等统一验收重跑", "批次证据（统一验收不重跑）"]


def rel(p):
    try:
        return str(Path(p).resolve().relative_to(ROOT))
    except ValueError:
        return str(p)


def find_run(run):
    p = Path(run)
    if p.is_absolute() or "/" in run:
        p = p if p.is_absolute() else ROOT / p
        return p if (p / "results.json").is_file() else None
    for r in RUN_ROOTS:
        if (r / run / "results.json").is_file():
            return r / run
    return None


_cache = {}


def load_run(run):
    if run in _cache:
        return _cache[run]
    d = find_run(run)
    if d is None:
        _cache[run] = None
        return None
    res = json.loads((d / "results.json").read_text(encoding="utf-8"))
    jp = d / "judgments.json"
    judg = json.loads(jp.read_text(encoding="utf-8")) if jp.is_file() else {}
    _cache[run] = (d, res, judg)
    return _cache[run]


def scenario_of(run, ref):
    got = load_run(run)
    if not got:
        return None, None
    d, res, judg = got
    for s in res.get("scenarios", []):
        if s.get("ref") == ref:
            return s, (d, res, judg)
    return None, got


def verdict_of(exp, judg):
    j = judg.get(exp["id"])
    if j and j.get("verdict"):
        return VERDICT.get(j["verdict"], j["verdict"]) + "（判定）"
    return VERDICT.get(exp.get("verdict"), exp.get("verdict") or "?")


# ---------------------------------------------------------------- GameTest check
class GameTestIndex:
    def __init__(self, log_path, src_dir=GT_DIR):
        self.log_path = log_path
        self.src_dir = src_dir
        self.log = log_path.read_text(encoding="utf-8", errors="replace") if log_path.is_file() else ""
        m = re.search(r"All (\d+) required tests passed", self.log)
        self.all_passed = m.group(0) if m else None
        self.sources = {}

    def methods(self, cls):
        if cls not in self.sources:
            files = list(self.src_dir.rglob(cls + ".java"))
            if not files:
                self.sources[cls] = None
            else:
                text = files[0].read_text(encoding="utf-8")
                found = {}
                for m in re.finditer(r"@GameTest\(([^)]*)\)\s*public static void (\w+)\s*\(", text):
                    bm = re.search(r'batch\s*=\s*"([^"]+)"', m.group(1))
                    line = text.count("\n", 0, m.start(2)) + 1
                    required = not re.search(r"required\s*=\s*false", m.group(1))
                    found[m.group(2)] = (bm.group(1) if bm else "defaultBatch", rel(files[0]), line, required)
                self.sources[cls] = found
        return self.sources[cls]

    def check(self, ref):
        """Return (ok, text) for 'Class.method' (method may be a glob)."""
        cls, _, pat = ref.partition(".")
        ms = self.methods(cls)
        if ms is None:
            return False, f"{ref}：类不在 {rel(self.src_dir)}/"
        names = [n for n in ms if fnmatch.fnmatchcase(n, pat)]
        if not names:
            return False, f"{ref}：方法不存在"
        bad = []
        for n in names:
            batch, path, line, required = ms[n]
            # tests without their own batch run in 'defaultBatch'; a required test is covered by the
            # "All N required tests passed" summary once its batch ran and no failure names it
            ran = (f"] {n} passed" in self.log) or f"Running test batch '{batch}:" in self.log
            failed = re.search(rf"\b{re.escape(n)}\b[^\n]*(failed|FAILED)", self.log)
            if not ran or failed or not required:
                bad.append(n + ("（失败）" if failed else "（不是必需测试）" if not required else "（日志里没有运行记录）"))
        if bad or not self.all_passed:
            return False, f"{ref}：" + ("、".join(bad) if bad else "日志没有“All N required tests passed”")
        first = ms[names[0]]
        label = f"{cls}.{pat}" + (f"（{len(names)} 项）" if len(names) > 1 or "*" in pat else "")
        return True, f"{label} `{first[1].rsplit('/', 1)[-1]}:{first[2]}`"


# ---------------------------------------------------------------- build rows
def under_root(p):
    p = Path(p)
    return p if p.is_absolute() else ROOT / p


def batch_candidate_files(args):
    """[(path, parsed)] of the batches' candidate files, sorted by name."""
    d = under_root(args.batch_candidates)
    return [(p, tomllib.loads(p.read_text(encoding="utf-8"))) for p in sorted(d.glob("*-candidates.toml"))] if d.is_dir() else []


def load_inputs(args):
    d = under_root(args.inputs)
    read = lambda name: tomllib.loads((d / name).read_text(encoding="utf-8"))
    cand = read("candidates.toml")
    batch_rows = [dict(row, _file=rel(path)) for path, data in batch_candidate_files(args) for row in data.get("row", [])]
    if batch_rows:
        cand = dict(cand, row=cand.get("row", []) + batch_rows)
    return read("mapping.toml"), cand, read("budget.toml")


def known_features(path):
    """Feature ids of migration/features.json (or --features), or None when the file is not there."""
    p = under_root(path)
    if not p.is_file():
        return None
    return {f["id"] for f in json.loads(p.read_text(encoding="utf-8")).get("features", [])}


def id_prefix(expectation_id):
    head, dot, _ = expectation_id.partition(".")
    return head if dot else None


def build(args):
    mapping_toml, cand, _ = load_inputs(args)
    mapping = mapping_toml["run"]
    RUN_ROOTS[:] = [ROOT / "build/migration/acceptance-runs"] + [under_root(r) for r in mapping_toml.get("run_roots", []) + args.run_root]
    _cache.clear()
    known = known_features(args.features)
    overrides_cli = dict(m.split("=", 1) for m in args.map)
    gt = GameTestIndex(under_root(args.gametest_log), under_root(args.gametest_src))
    problems, rows, timings = [], [], []
    for path, data in batch_candidate_files(args):
        other = sorted(set(data) - {"row"})
        if other:
            problems.append(f"{rel(path)}：候选文件只收 [[row]]，多了 {other}")

    for m in mapping:
        ref = m["scenario"]
        run = overrides_cli.get(ref, m["run"])
        pending = None if ref in overrides_cli else m.get("pending")
        s, got = scenario_of(run, ref)
        if s is None:
            problems.append(f"{ref}：运行 {run} 里没有这个场景（或运行目录不存在）")
            continue
        d, res, judg = got
        timings.append({"scenario": ref, "run": run, "dir": rel(d), "duration": s.get("duration_s") or 0.0,
                        "total": res.get("total_s") or 0.0, "group": m["group"], "lane": m["lane"],
                        "pending": pending, "error": s.get("error")})
        hist = []
        for h in m.get("history", []):
            hs, hgot = scenario_of(h, ref)
            if hs:
                hist.append((h, {e["id"]: verdict_of(e, hgot[2]) for e in hs["expectations"]}))
        for e in s["expectations"]:
            if m.get("only") and e["id"] not in m["only"]:
                continue
            v = verdict_of(e, judg)
            prev = [f"此前{hv[e['id']]}（{h}）" for h, hv in hist if e["id"] in hv and hv[e["id"]] != v]
            result = f"{v}（{run}）" + ("；" + "；".join(prev) if prev else "")
            if pending:
                result = f"待重跑（{pending}）；上次 {result}"
            rows.append({"id": e["id"], "source": m["source"], "lane": m["lane"],
                         "target": ref, "result": result, "group": m["group"],
                         "timing": f"{run}：场景 {s.get('duration_s') or 0:.0f} s，整次 {res.get('total_s') or 0:.0f} s",
                         "pending": pending, "verdict": e.get("verdict"), "shown": v, "kind": "scenario",
                         "stem": ref.split("/")[-1], "note": m.get("note"), "filled_by": m.get("filled_by"),
                         "run": run, "feature": m.get("feature") or id_prefix(e["id"])})

    # duplicate ids among scenario rows: qualify every occurrence with its scenario file
    cnt = collections.Counter(r["id"] for r in rows)
    dups = sorted(i for i, c in cnt.items() if c > 1)
    for r in rows:
        if r["id"] in dups:
            r["dup_of"] = r["id"]
            r["id"] = f"{r['id']}@{r['stem']}"

    by_id = {r.get("dup_of", r["id"]): r for r in rows}
    for a in cand.get("annotate", []):
        r = by_id.get(a["id"])
        if r is None:
            problems.append(f"annotate：没有场景行 {a['id']}")
            continue
        r["source"] += "；" + a["source"]
    for o in cand.get("override", []):
        r = by_id.get(o["id"])
        if r is None:
            problems.append(f"override：没有场景行 {o['id']}")
            continue
        if "lane" in o:
            r["lane"] = o["lane"]
        if "group" in o:
            r["group"] = o["group"]
        if "pending" in o and not r["pending"]:
            r["pending"] = o["pending"]
            # an override's pending is a decision or gap the row waits for, not a rerun of its file
            r["result"] = f"待定（{o['pending']}）；现用 {r['result']}"
        if "note" in o:
            r["note"] = "；".join(n for n in (r.get("note"), o["note"]) if n)
        if "filled_by" in o:
            r["filled_by"] = o["filled_by"]
        if "feature" in o:
            r["feature"] = o["feature"]

    for c in cand.get("row", []):
        missing = [key for key in ("id", "source", "lane", "target") if not c.get(key)]
        if missing:
            problems.append(f"{c.get('_file', 'candidates.toml')}：[[row]] {c.get('id', '?')} 缺 {missing}")
            continue
        result = c.get("result", "—")
        gts = c.get("gametests", [])
        if gts:
            texts, ok_all = [], True
            for g in gts:
                ok, t = gt.check(g)
                ok_all &= ok
                texts.append(t)
            if ok_all:
                result = "存在且通过（" + rel(gt.log_path) + "，" + gt.all_passed + "）"
            else:
                result = "核对未过：" + "；".join(t for t in texts)
                problems.append(f"{c['id']}：" + "；".join(texts))
            target = "；".join(texts if ok_all else gts) + "。" + c["target"]
        else:
            target = c["target"]
        cv_ = c.get("verdict")
        pending = c.get("pending")
        if gts:
            cv_ = "pass" if ok_all else "fail"
        if c.get("check_log"):
            lp = under_root(c["check_log"])
            if lp.is_file():
                log_text = lp.read_text(encoding="utf-8", errors="replace").strip()
                last = log_text.splitlines()[-1] if log_text else ""
                if re.search(c.get("check_ok", r"\b0 problems\b"), log_text):
                    cv_, result = "pass", f"{c['check_log']}：{last}"
                else:
                    cv_, result = "fail", f"核对未过：{c['check_log']}：{last or '空文件'}"
                    problems.append(f"{c['id']}：{c['check_log']} 不符合 {c.get('check_ok', '0 problems')}")
            else:
                cv_ = "not-run"
                pending = pending or f"日志 {c['check_log']} 还不存在（最终链写它，写出之后重新生成）"
        if pending:
            result = f"待定（{pending}）" + ("" if result == "—" else f"；{result}")
        group = c.get("group") or ("最终链（打包时在最终链的 GameTest 日志里复核，不计入 2.5 小时）" if gts else "—")
        timing = c.get("timing") or ("最终链 GameTest" if gts else ("站点：未实测（stations 试跑后填）" if c["lane"] == "用户站点" else "未实测"))
        feature = c.get("feature")
        if feature is None and known and id_prefix(c["id"]) in known:
            feature = id_prefix(c["id"])
        rows.append({"id": c["id"], "source": c["source"], "lane": c["lane"], "target": target,
                     "result": result, "group": group, "timing": timing, "pending": pending,
                     "verdict": cv_, "shown": VERDICT.get(cv_, "—") if cv_ else "—", "kind": "candidate",
                     "final_chain": bool(gts) or (bool(c.get("check_log")) and cv_ == "pass") or bool(c.get("final_chain")),
                     "note": c.get("note"), "covers": c.get("covers", []), "filled_by": c.get("filled_by"),
                     "run": c.get("run"), "feature": feature})
        for cv in c.get("covers", []):
            if cv not in by_id:
                problems.append(f"{c['id']}：covers 指向的场景行 {cv} 不存在")

    all_ids = {r["id"] for r in rows} | {r["dup_of"] for r in rows if "dup_of" in r}
    for p in cand.get("replaced", []):
        # kept = true or no new rows: the old row stays (reason in `why`); otherwise it must be gone
        keep = p.get("kept") or not p.get("new")
        if keep and p["old"] not in all_ids:
            problems.append(f"replaced：留下的行 {p['old']} 不在表里")
        if not keep and p["old"] in all_ids:
            problems.append(f"replaced：占位行 {p['old']} 还在表里")
        for n in p.get("new", []):
            if n not in all_ids:
                problems.append(f"replaced：{p['old']} 的去向 {n} 不是表里的行")

    ids = collections.Counter(r["id"] for r in rows)
    files = collections.defaultdict(list)
    for c in cand.get("row", []):
        files[c.get("id")].append(c.get("_file", "candidates.toml"))
    for i, n in ids.items():
        if n > 1:
            problems.append(f"编号重复：{i} ×{n}" + (f"（{'、'.join(files[i])}）" if any(f != "candidates.toml" for f in files[i]) else ""))
    for r in rows:
        if r["lane"] not in LANES:
            problems.append(f"{r['id']}：道 {r['lane']} 不在五条道里")
    return rows, timings, problems, dups, gt, known


# ---------------------------------------------------------------- budget
def budget(timings, budget_in):
    b = budget_in
    t = {x["scenario"]: x for x in timings}

    def tot(refs, key="total"):
        return sum(t[r][key] for r in refs if r in t)
    stages = [k for k in t if "mainline_stage" in k]
    out = {"stages_latest": {k: t[k]["total"] for k in stages}}
    return out


def md_table(head, rows):
    out = ["| " + " | ".join(head) + " |", "| " + " | ".join("---" for _ in head) + " |"]
    for r in rows:
        out.append("| " + " | ".join(str(c).replace("|", "／").replace("\n", " ") for c in r) + " |")
    return "\n".join(out)


def fmt_s(s):
    return f"{s:,.0f} s（{s / 60:.1f} 分钟）"


def fill(text, **kw):
    for k, v in kw.items():
        text = text.replace("{" + k + "}", str(v))
    return text


def write_doc(rows, timings, problems, dups, gt, args):
    bud = load_inputs(args)[2]
    txt = bud.get("text", {})
    report_rel = rel(args.report)
    T = {x["scenario"]: x for x in timings}
    lines = []
    lines.append("# " + (args.label + " " if args.label else "") + "统一验收主清单\n")
    lines.append(txt.get("intro", "") + "本表由脚本生成：`python3 -B -X utf8 tools/migration/acceptance/masterlist/gen_masterlist.py`（输入 `inputs/mapping.toml` 把场景文件对到运行目录，`inputs/candidates.toml` 是各批“主清单候选”与补行）；重跑之后改映射或加 `--map <场景>=<运行名>` 重新生成，不手改表格。\n")
    lines.append("- **列**：出处是来源批次与节（一行同时是某批候选的客户端一面时两处都写）；编号是场景的期望编号，GameTest、站点与游戏外的行用描述性编号，`pending.` 开头的是本批各道还没定名的行；道只有五种：只留 GameTest（规则 2）、脚本（单人）、脚本（专服）、用户站点、游戏外脚本；批次结果是被采用的那次运行的判定与运行名，“此前”是同一文件更早一次运行判定不同的记录，“（判定）”是 `judgments.json` 里人或代理补的判定；统一验收的运行组是统一验收时在哪一次会话里跑，“只在批次里跑”的行不进统一验收的预算；用时来源是该行所在场景的场景用时与整次墙钟。")
    pend_labels = sorted({r["pending"] for r in rows if r["pending"]})
    lines.append("- **待重跑／待定**：" + ("写着 " + "、".join(f"`{p}`" for p in pend_labels) + " 的行还没有本批的结果：" + ("待重跑行照录上次的结果，作为参考，不作为本批结果；" if any(r["result"].startswith("待重跑") for r in rows) else "") + "待定行的原因写在行里（场景行里“现用”之后是现有运行的结果），汇总见 `" + report_rel + "`“仍待定的行”。" if pend_labels else "无。"))
    gt_head = "- **只留 GameTest 的行**：测试名与 `文件:行` 由脚本在 `" + rel(gt.src_dir) + "/` 里找到，并在最终链 GameTest 日志里核对运行过、没有失败（现用 `" + rel(gt.log_path) + "`，“" + (gt.all_passed or "没有总结行") + "”）"
    gt_head += "；" + txt["gametest_extra"] if txt.get("gametest_extra") else "。"
    lines.append(gt_head + "带客户端一面的候选拆成两行：逻辑留 GameTest，客户端一面写成场景行或站点行（场景已覆盖的，在场景行的出处里标出候选）。")
    lines.append("- **期望编号重名**：" + ("、".join(f"`{d}`" for d in dups) if dups else "无") + "，在两个阶段文件里各有一条；表里按场景文件限定写成 `编号@文件名`。")
    lines.extend(txt.get("header_notes", []))
    lines[-1] += "\n"

    # main table
    order = {l: i for i, l in enumerate(LANES)}
    head = ["出处", "编号", "道", "场景、测试或站点", "批次结果（运行名）", "统一验收的运行组", "用时来源"]
    body = []
    for r in rows:
        res = r["result"] + (f"；{r['note']}" if r.get("note") else "")
        body.append([r["source"], r["id"], r["lane"], r["target"], res, r["group"], r["timing"]])
    lines.append(md_table(head, body) + "\n")

    # counts
    lane_c = collections.Counter(r["lane"] for r in rows)
    lines.append("**行数**：共 " + str(len(rows)) + " 行；" + "，".join(f"{l} {lane_c[l]}" for l in LANES) + "。各道与来源的明细见 `" + report_rel + "`。\n")
    prefixes, final_ids = txt.get("final_run_prefixes", []), txt.get("final_ids", [])
    lines.append("**判定数**：" + count_summary(rows, prefixes, final_ids)[2] + "。通过的行按结果的来源分：“已在最后的代码上跑过”是最终链的 GameTest 与检查日志、运行名以 "
                 + ("、".join(f"`{p}`" for p in prefixes) or "（没有）") + " 开头的运行" + final_ids_clause(rows, final_ids) + "；“等统一验收重跑”是现在的通过来自更早的运行、统一验收还要重跑的行；“批次证据”是只在批次里跑的组，统一验收不重跑。待重跑／待定的行不按上次的判定数。\n")

    # budget
    lines.append("## 预算表（实测）\n")
    st = bud["stages"]
    s_all = sum(st.values())
    s_no4 = s_all - st["4"]
    latest = []
    for k, ref in bud["stage_refs"].items():
        x = T.get(ref)
        latest.append((k, ref, st[k], x["total"] if x else 0, x["run"] if x else "—", x["pending"] if x else None))
    lat_no4 = sum(l[3] for l in latest if l[0] != "4")
    smoke = T.get("world-generation/default_terrain_smoke")
    lines.append(txt.get("budget_intro", "任务书给定的数是各阶段最终试跑的墙钟（含启动客户端）；“现用运行”是本表采用的那次运行。") + "\n")
    trows = [[f"阶段 {k}", f"`{ref}`", f"{given:.0f}", f"{now:.0f}（{run}）" + (f"，{pend} 将重跑" if pend else "")] for k, ref, given, now, run, pend in latest]
    trows.append(["十一个阶段合计", "", f"{s_all:,.0f}" + txt.get("stage_total_note", ""), f"{sum(l[3] for l in latest):,.0f}"])
    trows.append(["不含阶段 4（只在批次里跑）", "", f"{s_no4:,.0f}（{s_no4/60:.1f} 分钟）", f"{lat_no4:,.0f}（{lat_no4/60:.1f} 分钟）"])
    if smoke:
        trows.append(["默认地形冒烟", "`world-generation/default_terrain_smoke`", f"{bud['smoke']:.0f}", f"{smoke['total']:.0f}（{smoke['run']}）"])
    lines.append(md_table(["阶段", "场景", "任务书（秒）", "现用运行（秒）"], trows) + "\n")

    def grp_total(gname, key):
        return sum(x[key] for x in timings if x["group"] == gname)
    old3 = txt.get("group_old3")
    lang = txt.get("group_lang")
    old3_s = grp_total(old3, "duration")
    lang_s = grp_total(lang, "duration")
    lang_run = T.get("localization-zh-cn/items")
    lang_wall = lang_run["total"] if lang_run else 0
    scr = T.get("localization-zh-cn/screens")
    scr_s = scr["duration"] if scr else 0

    # dedicated-server sessions
    mp = [x for x in timings if x["lane"] == "脚本（专服）" and not x["group"].startswith("只在批次里跑")]
    stab_in = any("稳定性" in x["group"] for x in mp)
    sess = collections.OrderedDict()
    for x in mp:
        sess.setdefault(x["group"], []).append(x)
    overhead = bud["mp_session_overhead_s"]
    mp_rows, mp_wall, mp_scn = [], 0.0, 0.0
    for g, xs in sess.items():
        scn = sum(x["duration"] for x in xs)
        wall = scn + overhead
        mp_wall += wall
        mp_scn += scn
        mp_rows.append([g, "、".join(f"`{x['scenario']}`（{x['run']}，{x['duration']:.0f} s）" for x in xs), f"{scn:.0f}", f"{wall:.0f}"])
    mp_rows.append(["合计", "", f"{mp_scn:,.0f}", f"{mp_wall:,.0f}（{mp_wall/60:.1f} 分钟）"])

    # the single-player groups of the main run besides the stage line, the three old files and the language scan: one start each
    stage_scn = set(bud["stage_refs"].values())
    other_groups = collections.OrderedDict()
    for x in timings:
        if x["lane"] == "脚本（单人）" and x["scenario"] not in stage_scn and not x["group"].startswith("只在批次里跑") and x["group"] not in (old3, lang):
            other_groups.setdefault(x["group"], []).append(x)
    other_s = sum(sum(y["duration"] for y in v) + bud["solo_start_s"] for v in other_groups.values())
    old3_total = old3_s + bud["solo_start_s"] if old3_s else 0
    lang_total = lang_wall + scr_s + bud["solo_start_s"] if lang_wall else 0
    measured_s = lat_no4 + other_s + old3_total + lang_total + mp_wall
    opening_s, review_s = bud.get("opening_min", 0) * 60, bud.get("review_min", 0) * 60
    main_total_s = measured_s + opening_s + review_s
    limit_min = bud.get("main_run_limit_min")
    extra_g = txt.get("group_solo_extra")
    extra_x = [x for x in timings if extra_g and x["group"] == extra_g]
    extra_s = sum(x["duration"] for x in extra_x)
    solo_total_s = lat_no4 + extra_s + bud["solo_start_s"]
    solo_limit_min = bud.get("solo_limit_min", 45)
    solo_limit_s = solo_limit_min * 60
    mp_limit_min = bud.get("mp_limit_min", 20)
    mp_limit_s = mp_limit_min * 60
    fv = dict(mp_wall_s=f"{mp_wall:,.0f}", mp_wall_min=f"{mp_wall/60:.1f}", mp_over_min=f"{(mp_wall-mp_limit_s)/60:.1f}", mp_limit_min=f"{mp_limit_min:g}", solo_limit_min=f"{solo_limit_min:g}",
              mp_fit=(f"超出 {mp_limit_min:g} 分钟约 {(mp_wall-mp_limit_s)/60:.1f} 分钟" if mp_wall > mp_limit_s else f"没有超出 {mp_limit_min:g} 分钟（余约 {(mp_limit_s-mp_wall)/60:.1f} 分钟）"),
              lat_no4_s=f"{lat_no4:,.0f}", lat_no4_min=f"{lat_no4/60:.1f}", given_no4_s=f"{s_no4:,.0f}",
              extra_s=f"{extra_s:.0f}", extra_list="、".join(f"`{x['scenario']}` {x['duration']:.1f}" for x in extra_x),
              solo_total_s=f"{solo_total_s:,.0f}", solo_total_min=f"{solo_total_s/60:.1f}",
              solo_fit="排得进" if solo_total_s <= solo_limit_s else f"超出 {(solo_total_s - solo_limit_s)/60:.1f} 分钟",
              lang_min=f"{lang_total/60:.1f}", old3_min=f"{old3_total/60:.1f}")

    # the station line: minutes per station from budget.toml, checked against the station rows
    sm = bud.get("station_minutes")
    stations_text, stations_note = bud.get("stations_measured", f"{bud['stations_count']} 站，未实测"), bud.get("stations_measured_note", "stations 道建站点世界并试跑后填")
    if sm:
        walk, extra_min, two = bud.get("station_walk_min", 0), bud.get("station_extra_min", 0), bud.get("two_person_min", 0)
        st_sum = sum(sm.values())
        st_total = st_sum + walk + extra_min
        st_limit = bud.get("stations_limit_min", 30)
        sv = dict(count=len(sm), sum_min=f"{st_sum:.1f}", walk_min=f"{walk:g}", extra_min=f"{extra_min:g}", total_min=f"{st_total:.1f}",
                  two_min=f"{two:g}", all_min=f"{st_total + two:.1f}", limit_min=st_limit,
                  fit="排得进" if st_total <= st_limit else f"超出 {st_total - st_limit:.1f} 分钟",
                  per_station="、".join(f"{k} {v:.1f}" for k, v in sm.items()))
        stations_text, stations_note = fill(stations_text, **sv), fill(stations_note, **sv)
        row_stations = {m.group(1) for r in rows if r["lane"] == "用户站点" for m in [re.search(r"站 (S\d+)", r["group"])] if m}
        if row_stations != set(sm):
            problems.append(f"站点分钟表（station_minutes）与用户站点的行不一致：表里多 {sorted(set(sm) - row_stations)}，行里多 {sorted(row_stations - set(sm))}")

    btab = [
        ["十一个阶段的整条线（单人，中文）", f"不超过 {solo_limit_min:g} 分钟", f"不含阶段 4：任务书 {s_no4:,.0f} s（{s_no4/60:.1f} 分钟），现用运行 {lat_no4:,.0f} s（{lat_no4/60:.1f} 分钟）", txt.get("btab_stages", "")],
        ["默认地形冒烟", "预算表没有单列", f"任务书 {bud['smoke']:.0f} s；现用 {smoke['total']:.0f} s" if smoke else "—", (smoke["group"] + "；" if smoke and smoke["group"].startswith("只在批次里跑") else "") + "并进上一行时合计 " + (f"{lat_no4 + smoke['total']:,.0f} s（{(lat_no4 + smoke['total'])/60:.1f} 分钟）" if smoke else "—") + "，见建议"],
        ["本 Goal 改到的功能的原有场景（过滤、自动化、设定工具粘贴）", "约 8 分钟", f"场景用时合计 {old3_s:.0f} s，加一次启动约 {old3_s + bud['solo_start_s']:.0f} s（{(old3_s + bud['solo_start_s'])/60:.1f} 分钟）", txt.get("btab_old3", "")],
        ["语言两层扫描", "约 10 分钟", fill(txt.get("lang_row", "中文一遍整次 {lang_wall} s；英文界面一遍（`screens`）没有实测，按中文 {scr_s} s 加一次启动估计，合计约 {total_s} s（{total_min} 分钟）"),
             lang_wall=f"{lang_wall:.0f}", scr_s=f"{scr_s:.0f}", total_s=f"{lang_wall + scr_s + bud['solo_start_s']:.0f}", total_min=f"{(lang_wall + scr_s + bud['solo_start_s'])/60:.1f}"), "英文只跑这一项"],
        ["专服组（旧欠账各子项、重启与卸载的短版）", f"不超过 {mp_limit_min:g} 分钟", f"场景用时 {mp_scn:,.0f} s；按下面的共用会话每次另加约 {overhead:.0f} s 启停，约 {mp_wall:,.0f} s（{mp_wall/60:.1f} 分钟）" + ("，含稳定性短版" if stab_in else "，还没有算稳定性短版"), "**超出**，见下节" if mp_wall > mp_limit_s else "排得进"],
        ["用户站点", "不超过 25 站、30 分钟", stations_text, stations_note],
        ["开场与收尾", "约 10 分钟", txt.get("opening_cell", "未实测"), txt.get("btab_opening", "发布形态检查另计（一次性）")],
        ["代理审阅与复查", f"不超过 {bud.get('review_min', 55):g} 分钟", txt.get("review_cell", "未实测"), txt.get("btab_review", "")],
        ["代理一侧合计（主运行）", f"不超过 {limit_min} 分钟" if limit_min else "预算没有单列",
         f"实测部分 {measured_s:,.0f} s（{measured_s/60:.1f} 分钟）：阶段（不含阶段 4）{lat_no4:,.0f} s，其他单人脚本组 {other_s:,.0f} s（{'、'.join(other_groups) or '无'}，各加一次启动），三个旧文件 {old3_total:,.0f} s，语言两层 {lang_total:,.0f} s，专服组 {mp_wall:,.0f} s；"
         f"加开场 {opening_s/60:g} 分钟与审阅 {review_s/60:g} 分钟{txt.get('budget_label', '（预算数，未实测）')}共 {main_total_s:,.0f} s（{main_total_s/60:.1f} 分钟）",
         (("**超出** " + f"{main_total_s/60 - limit_min:.1f} 分钟" if main_total_s / 60 > limit_min else "排得进") + "；" if limit_min else "")
         + "冒烟、阶段 4、两人清单与其他“只在批次里跑”的组不在其中" + ("；" + txt["total_note"] if txt.get("total_note") else "")],
    ]
    lines.append(md_table(["环节", "预算", "实测", "说明"], btab) + "\n")
    lines.append(fill(txt.get("mp_walls", "专服组最终试跑的墙钟（任务书）：{walls} 秒，合计 {total} 秒（{total_min} 分钟）；场景本身约 {scenario_only} 秒。下表按现用运行的场景用时与每次会话约 {overhead} 秒的启停估算。"),
                      walls=", ".join(str(x) for x in bud["mp_final_walls"]), total=f"{sum(bud['mp_final_walls']):,}", total_min=f"{sum(bud['mp_final_walls'])/60:.1f}",
                      scenario_only=f"{bud['mp_scenario_only_s']:,}", overhead=f"{overhead:.0f}") + "\n")

    lines.append("## 专服组：共用会话与建议\n")
    lines.append(txt.get("mp_compat_intro", "**哪些文件能并进同一次启停**：") + "\n")
    for t_ in bud["mp_compat"]:
        lines.append(f"- {t_}")
    lines.append("")
    lines.append(md_table(["会话", "文件（现用运行，场景用时）", "场景（秒）", "估计墙钟（秒）"], mp_rows) + "\n")
    lines.append(f"即使按上表最大限度共用，专服组也约 {mp_wall/60:.1f} 分钟，{fv['mp_fit']}，" + ("稳定性短版（上表“专服·稳定性短版”）已算在内" if stab_in else "稳定性短版还没有算进去") + "。照任务书“排不进时不由本批自己舍”，下面只列建议，由用户在统一验收开卡之前定；定了之后才记进缺口账并在 LOG 记一行。\n")
    lines.append(md_table(["建议", "涉及的期望", "省下（约）", "风险"], [[a["what"], a["ids"], a["saves"], a["risk"]] for a in bud["mp_suggest"]]) + "\n")
    lines.append(fill(bud["mp_suggest_note"], **fv) + "\n")
    lines.append("**单人一侧的建议**（同样不由本批定）：\n")
    for t_ in bud["solo_suggest"]:
        lines.append(f"- {fill(t_, **fv)}")
    lines.append("")

    lines.append("## 给统一验收卡片的简表：要用户届时单独授权的事项\n")
    lines.append(md_table(["事项", "用在哪些行", "不授权时的后果"], [[a["what"], a["rows"], a["if_not"]] for a in bud["authorizations"]]) + "\n")

    lines.append("## 已知问题与未列行的事项\n")
    for t_ in bud["known_issues"]:
        lines.append(f"- {t_}")
    lines.append("")
    return "\n".join(lines), dict(mp_wall=mp_wall, mp_scn=mp_scn, lat_no4=lat_no4, old3=old3_s, lang=lang_wall,
                                  mp_rows=mp_rows, btab=btab, fv=fv, main_total_s=main_total_s, measured_s=measured_s)


def write_report(rows, timings, problems, dups, gt, summary, args):
    bud = load_inputs(args)[2]
    txt = bud.get("text", {})
    L = []
    L.append("# " + (args.label + " " if args.label else "") + "主清单生成报告\n")
    L.append(f"生成命令（NEO 根目录）：`{args.command}`；重跑后加 `--map <场景>=<运行名>`。\n")
    lane_c = collections.Counter(r["lane"] for r in rows)
    L.append(f"## 行数\n\n共 {len(rows)} 行。\n")
    L.append(md_table(["道", "行数", "其中待重跑／待定"], [[l, lane_c[l], sum(1 for r in rows if r['lane'] == l and r['pending'])] for l in LANES]) + "\n")
    prefixes, final_ids = txt.get("final_run_prefixes", []), txt.get("final_ids", [])
    head_k = [VKEY_LABEL.get(k, k) for k in VKEYS]
    L.append("按道与判定（待重跑／待定的行单列，不按上次的判定数，也不算通过；“没有判定”是没有判定的行：站点试跑、未运行的发布形态检查、游戏外脚本的文字结果等）：\n")
    L.append(md_table(["道"] + head_k, [[l] + [sum(1 for r in rows if r["lane"] == l and verdict_col(r) == k) for k in VKEYS] for l in LANES]
                      + [["合计"] + [sum(1 for r in rows if verdict_col(r) == k) for k in VKEYS]]) + "\n")
    L.append("### 通过的行按结果的来源分\n")
    L.append(f"{count_summary(rows, prefixes, final_ids)[2]}。“已在最后的代码上跑过”：最终链的 GameTest 与检查日志，以及运行名以 " + ("、".join(f"`{p}`" for p in prefixes) or "（没有）")
             + " 开头的运行" + final_ids_clause(rows, final_ids) + "；“等统一验收重跑”：现在的通过来自更早的运行、统一验收还要重跑的行；“批次证据”：只在批次里跑的组，统一验收不重跑。待重跑／待定的行（含两人清单的两行）不在通过里。\n")
    L.append(md_table(["道"] + PASS_CLASSES + ["通过合计"],
                      [[l] + [sum(1 for r in rows if r["lane"] == l and verdict_col(r) == "通过" and pass_class(r, prefixes, final_ids) == k) for k in PASS_CLASSES]
                       + [sum(1 for r in rows if r["lane"] == l and verdict_col(r) == "通过")] for l in LANES]
                      + [["合计"] + [sum(1 for r in rows if verdict_col(r) == "通过" and pass_class(r, prefixes, final_ids) == k) for k in PASS_CLASSES]
                         + [sum(1 for r in rows if verdict_col(r) == "通过")]]) + "\n")

    def fam(s):
        s = s.split("；")[0]
        m = re.match(txt["source_family"], s) if txt.get("source_family") else None
        return m.group(1) if m else s
    fc = collections.Counter(fam(r["source"]) for r in rows)
    L.append("## 按来源\n")
    L.append(md_table(["来源", "行数"], sorted(fc.items())) + "\n")
    pend = collections.Counter(r["pending"] for r in rows if r["pending"])
    L.append("## 待重跑／待定的行（按道）\n")
    L.append(md_table(["道", "行数"], sorted(pend.items())) + "\n")
    # lane results of this batch
    fills = [r for r in rows if r.get("filled_by")]
    L.append("## 本批各道填入的行\n")
    L.append(txt.get("fills_intro", "按各场景文件最终的运行重新生成；判定取自各运行的 `results.json` 与 `judgments.json`，其余行的证据写在各行的运行名与说明里。") + "\n")
    lanes_b = sorted({r["filled_by"] for r in fills})
    vkeys = VKEYS
    vnorm = verdict_col
    tbl = []
    for lb in lanes_b:
        rs = [r for r in fills if r["filled_by"] == lb]
        c = collections.Counter(vnorm(r) for r in rs)
        tbl.append([lb, len(rs)] + [c.get(k, 0) for k in vkeys])
    tbl.append(["合计", len(fills)] + [sum(1 for r in fills if vnorm(r) == k) for k in vkeys])
    L.append(md_table(["道", "行数"] + [k if k != "—" else "站点试跑等（无判定）" for k in vkeys], tbl) + "\n")
    for lb in lanes_b:
        L.append(f"### {lb}\n")
        per = collections.OrderedDict()
        for r in fills:
            if r["filled_by"] == lb:
                per.setdefault((r["target"] if r["kind"] == "scenario" else r["id"], r.get("run") or "—"), []).append(r)
        body = []
        for (tgt, run), rs in per.items():
            c = collections.Counter(vnorm(r) for r in rs)
            odd = [f"{r['id']}（{vnorm(r)}）" for r in rs if vnorm(r) not in ("通过", "—")]
            body.append([tgt if len(tgt) < 80 else tgt[:78] + "…", run, len(rs), "，".join(f"{k} {v}" for k, v in c.most_common()), "、".join(odd) or "—"])
        L.append(md_table(["场景文件或行", "运行", "行数", "判定", "不是“通过”的行"], body) + "\n")
    still = [r for r in rows if r["pending"]]
    L.append("## 仍待定的行\n")
    L.append(f"共 {len(still)} 行。原因写在“原因”一列（行里的说明）。\n")
    L.append(md_table(["编号", "道", "待定（谁或什么）", "原因"], [[r["id"], r["lane"], r["pending"], r.get("note") or "—"] for r in still]) + "\n")
    rep = load_inputs(args)[1].get("replaced", [])
    L.append("## 占位行的去向\n")
    L.append(md_table(["占位行", "去向（表里的行）", "道", "说明"], [[p["old"] + ("（留在表里）" if p.get("kept") or not p.get("new") else ""), "、".join(p.get("new", [])) or "—（没有对应的行）", p.get("lane", "—"), p.get("why", "—")] for p in rep]) + "\n")
    L.append("## 预算（实测，与主清单同一张表）\n")
    L.append(md_table(["环节", "预算", "实测", "说明"], summary["btab"]) + "\n")
    L.append(md_table(["会话", "文件（现用运行，场景用时）", "场景（秒）", "估计墙钟（秒）"], summary["mp_rows"]) + "\n")
    L.append("### 只在批次里跑的文件（为守住预算挪出主运行的，由规划会话与用户确认）\n")
    L.append(md_table(["建议", "涉及的期望", "省下（约）", "风险"], [[a["what"], a["ids"], a["saves"], a["risk"]] for a in bud["mp_suggest"]]) + "\n")
    L.append(fill(bud["mp_suggest_note"], **summary["fv"]) + "\n")
    for t_ in bud["solo_suggest"]:
        L.append(f"- {fill(t_, **summary['fv'])}")
    L.append("")
    vc = collections.Counter(r["shown"] for r in rows if r["kind"] == "scenario")
    L.append("场景行的现用判定（含待重跑行的上次判定；“（判定）”是 judgments.json 补的）：" + "，".join(f"{k} {v}" for k, v in vc.most_common()) + "。\n")
    nonpass = [r for r in rows if r["kind"] == "scenario" and not r["shown"].startswith("通过")]
    L.append("### 现用运行里不是“通过”的场景行\n")
    L.append(md_table(["编号", "道", "结果"], [[r["id"], r["lane"], r["result"]] for r in nonpass]) + "\n")
    st = collections.defaultdict(list)
    for r in rows:
        if r["lane"] == "用户站点":
            st[r["group"]].append(r["id"])
    L.append("## 用户站点（按站）\n")
    L.append(md_table(["站", "行数", "编号"], [[g, len(v), "、".join(v)] for g, v in sorted(st.items())]) + "\n")
    nov = no_verdict(rows)
    L.append("## 没有判定键的候选行\n")
    L.append(f"共 {len(nov)} 行：候选行没有 `verdict` 键（也不是 GameTest 行），主清单里“批次结果”照写、计数里记在“—”，功能汇总里写“无判定键”。\n")
    L.append(md_table(["编号", "道", "功能"], [[r["id"], r["lane"], r.get("feature") or "（无）"] for r in nov]) + "\n")
    L.append("## 生成时的问题\n")
    L.append(("\n".join(f"- {p}" for p in problems) if problems else "无（所有映射的运行与场景都找到；GameTest 行全部在源码中找到并在日志里通过；编号唯一；道都在五种之内）。") + "\n")
    L.append("## 没能放进来的行与原因\n")
    for t_ in bud["unplaced"]:
        L.append(f"- {t_}")
    L.append("\n## 建议新增的缺口账条目（migration/ACCEPTANCE-GAPS.md，编号暂定，以本批各道加完后的最后一号为准）\n")
    L.append(md_table(["暂定编号", "条目", "类别与原因", "去向"], [[g["id"], g["item"], g["why"], g["next"]] for g in bud["gaps"]]) + "\n")
    L.append("## 用时汇总\n")
    L.append(f"- 十个阶段（不含阶段 4）现用运行墙钟合计 {summary['lat_no4']:,.0f} s；三个旧文件场景 {summary['old3']:.0f} s；语言中文一遍 {summary['lang']:.0f} s；专服组场景 {summary['mp_scn']:,.0f} s、估计墙钟 {summary['mp_wall']:,.0f} s。\n")
    L.append(f"- 代理一侧主运行：实测部分 {summary['measured_s']:,.0f} s（{summary['measured_s']/60:.1f} 分钟），加开场与审阅的预算数共 {summary['main_total_s']:,.0f} s（{summary['main_total_s']/60:.1f} 分钟），见预算表“代理一侧合计”一行。\n")
    L.append("## 映射（场景文件 → 运行）\n")
    L.append(md_table(["场景", "运行", "目录", "场景 s", "整次 s", "组", "待重跑"], [[x["scenario"], x["run"], x["dir"], f"{x['duration']:.0f}", f"{x['total']:.0f}", x["group"], x["pending"] or ""] for x in timings]) + "\n")
    return "\n".join(L)


def verdict_col(r):
    """Column of the verdict counts: a pending row waits for a rerun or a decision, so its last verdict is not counted."""
    if r.get("pending"):
        return "待重跑／待定"
    return (r.get("shown") or "—").replace("（判定）", "")


def final_ids_clause(rows, final_ids):
    """Text for the rows named by id in `final_ids`, appended to the description of the final-code class; empty without any."""
    n = sum(1 for r in rows if r["id"] in final_ids)
    return f"，以及输入里按编号列出的 {n} 行（原因见上面的说明）" if n else ""


def pass_class(r, prefixes, final_ids=()):
    """Where the pass of a row comes from: the final code, batch evidence the unified acceptance does not rerun, or an older run it reruns.

    A row counts as run on the final code when its run name starts with one of `prefixes` or its expectation id is in `final_ids`."""
    run = r.get("run")
    if r.get("final_chain") or r["id"] in final_ids or (run and any(run.startswith(p) for p in prefixes)):
        return PASS_CLASSES[0]
    if r["group"].startswith("只在批次里跑"):
        return PASS_CLASSES[2]
    return PASS_CLASSES[1]


def count_summary(rows, prefixes, final_ids=()):
    """(verdict counter, pass-class counter, one-line text) of a row list."""
    vc = collections.Counter(verdict_col(r) for r in rows)
    pc = collections.Counter(pass_class(r, prefixes, final_ids) for r in rows if verdict_col(r) == "通过")
    text = (f"通过 {vc['通过']} 行（" + "，".join(f"{k} {pc[k]}" for k in PASS_CLASSES) + "）；"
            + "，".join(f"{VKEY_LABEL.get(k, k)} {vc[k]}" for k in VKEYS[1:]))
    return vc, pc, text


FEATURE_VERDICTS = ["通过", "不通过", "待人看", "未执行", "记录", "无判定键", "待重跑／待定", "其他"]


def no_verdict(rows):
    """Candidate rows without a `verdict` key that are not GameTest rows (their verdict is a dash in the list)."""
    return [r for r in rows if r["kind"] == "candidate" and not r.get("verdict")]


def feature_verdict(r):
    # a row waiting for a rerun or a decision has no result of this list yet: its last verdict is not counted
    if r.get("pending"):
        return "待重跑／待定"
    if r["kind"] == "candidate" and not r.get("verdict"):
        return "无判定键"
    v = (r.get("shown") or "—").replace("（判定）", "")
    return v if v in FEATURE_VERDICTS[:5] else "其他"


def by_feature(rows):
    out = collections.defaultdict(list)
    for r in rows:
        if r.get("feature"):
            out[r["feature"]].append(r)
    return out


def write_features(rows, known, args):
    """Per feature its rows and verdicts; rows without a feature, features without rows and names the feature table lacks are listed."""
    feats = by_feature(rows)
    names = sorted(feats)
    nofeat = [r for r in rows if not r.get("feature")]
    L = ["# " + (args.label + " " if args.label else "") + "按功能汇总\n"]
    L.append("每行的功能：场景行取期望编号的前缀（映射或覆盖里写了 `feature` 的取它），候选行取 `feature` 字段（没有时取编号前缀，前提是它是功能表里的功能）；没有功能的行单列，不丢。“待重跑／待定”的行单算一列，不按上次的判定数，也不算通过；“无判定键”是没有 `verdict` 键的候选行（站点的人那一半、游戏外检查等），不是通过。\n")
    L.append(f"共 {len(rows)} 行，{len(names)} 个功能有行，{len(nofeat)} 行没有功能。\n")
    head = ["功能", "行数"] + FEATURE_VERDICTS

    def counts(rs):
        c = collections.Counter(feature_verdict(r) for r in rs)
        return [len(rs)] + [c.get(k, 0) for k in FEATURE_VERDICTS]
    L.append("## 各功能的行与判定\n")
    L.append(md_table(head, [[n] + counts(feats[n]) for n in names] + [["（没有功能）"] + counts(nofeat), ["合计"] + counts(rows)]) + "\n")
    none_pass = [n for n in names if not any(feature_verdict(r) == "通过" for r in feats[n])]
    without = sorted(known - set(names)) if known is not None else []
    L.append("## 没有一行通过的功能\n")
    L.append("有行但没有一行是“通过”的：" + ("、".join(f"`{n}`" for n in none_pass) if none_pass else "无") + "。\n")
    L.append("## 功能表里没有行的功能\n")
    if known is None:
        L.append("没有读到功能表（`--features`），没有核对。\n")
    else:
        L.append(f"功能表（{rel(under_root(args.features))}）共 {len(known)} 个功能，没有行的有 {len(without)} 个：" + ("、".join(f"`{n}`" for n in without) if without else "无") + "。\n")
        unknown = [n for n in names if n not in known]
        L.append("## 名称不在功能表里的功能\n")
        L.append(md_table(["名称", "行数", "编号"], [[n, len(feats[n]), "、".join(r["id"] for r in feats[n][:6]) + ("…" if len(feats[n]) > 6 else "")] for n in unknown]) + "\n" if unknown else "无。\n")
    L.append("## 没有功能的行\n")
    L.append(md_table(["编号", "道", "判定", "出处"], [[r["id"], r["lane"], feature_verdict(r), r["source"]] for r in nofeat]) + "\n" if nofeat else "无。\n")
    L.append("## 明细\n")
    for n in names:
        L.append(f"### {n}\n")
        L.append(md_table(["编号", "道", "判定", "待重跑／待定", "出处"], [[r["id"], r["lane"], feature_verdict(r), r["pending"] or "", r["source"]] for r in feats[n]]) + "\n")
    return "\n".join(L)


def parse_args(argv=None):
    ap = argparse.ArgumentParser(description="Build a unified-acceptance master list, its report and a per-feature summary.")
    ap.add_argument("--map", action="append", default=[], help="scenario=run, overrides mapping.toml and clears pending")
    ap.add_argument("--gametest-log", required=True, help="final-chain GameTest log")
    ap.add_argument("--gametest-src", default=str(GT_DIR), help="GameTest source tree the test names and lines are read from")
    ap.add_argument("--label", default="", help="Goal or version label written into the titles, e.g. 'Goal N'")
    ap.add_argument("--inputs", default=str(INPUTS), help="directory with mapping.toml, candidates.toml and budget.toml")
    ap.add_argument("--features", default=str(FEATURES_JSON), help="feature table (features.json) the feature names are checked against")
    ap.add_argument("--batch-candidates", default=str(BATCH_CANDIDATES), help="directory whose *-candidates.toml files add [[row]] tables (default migration/)")
    ap.add_argument("--run-root", action="append", default=[], help="extra directory of runs (besides build/migration/acceptance-runs and mapping.toml run_roots)")
    ap.add_argument("--out", default=str(OUT_DIR / "masterlist.md"))
    ap.add_argument("--report", default=str(OUT_DIR / "report.md"))
    ap.add_argument("--features-out", default=str(OUT_DIR / "features.md"))
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args(argv)
    args.command = " ".join(["python3 -B -X utf8", rel(Path(__file__))] + [shlex.quote(a) for a in (sys.argv[1:] if argv is None else argv)])
    return args


def main(argv=None):
    args = parse_args(argv)
    rows, timings, problems, dups, gt, known = build(args)
    doc, summary = write_doc(rows, timings, problems, dups, gt, args)
    rep = write_report(rows, timings, problems, dups, gt, summary, args)
    feat = write_features(rows, known, args)
    nov = no_verdict(rows)
    if args.check:
        print("\n".join(problems) or "ok")
        print(f"notice: {len(nov)} candidate rows have no verdict key")
        return 1 if problems else 0
    for path, text in ((args.out, doc), (args.report, rep), (args.features_out, feat)):
        Path(path).parent.mkdir(parents=True, exist_ok=True)
        Path(path).write_text(text + "\n", encoding="utf-8")
    lane_c = collections.Counter(r["lane"] for r in rows)
    print(f"rows {len(rows)}; " + ", ".join(f"{l} {lane_c[l]}" for l in LANES) + f"; problems {len(problems)}")
    for p in problems:
        print("  problem:", p)
    final_txt = load_inputs(args)[2].get("text", {})
    print("counts: " + count_summary(rows, final_txt.get("final_run_prefixes", []), final_txt.get("final_ids", []))[2])
    print(f"notice: {len(nov)} candidate rows have no verdict key (shown as a dash in the list; ids in the report)")
    print(f"notice: {sum(1 for r in rows if not r.get('feature'))} rows have no feature (listed in the feature summary)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
