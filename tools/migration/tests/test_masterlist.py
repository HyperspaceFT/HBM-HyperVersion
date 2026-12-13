"""Tests of the master-list generator: parameters instead of a fixed Goal, feature ownership and the per-feature summary.

No game runs here: the inputs, a run directory, a GameTest source tree and a chain log are written to a temporary directory.
"""
import contextlib
import io
import json
import re
import sys
import tempfile
import tomllib
import unittest
from pathlib import Path

MASTERLIST = Path(__file__).resolve().parents[1] / "acceptance" / "masterlist"
sys.path.insert(0, str(MASTERLIST))
import gen_masterlist as gm

MAPPING = '''run_roots = ["{runs}"]

[[run]]
scenario = "alpha/one"
run = "r1"
source = "src A"
lane = "脚本（单人）"
group = "g1"

[[run]]
scenario = "beta/two"
run = "r2"
source = "src B"
lane = "脚本（专服）"
group = "g2"
feature = "gamma"
'''

CANDIDATES = '''[[row]]
id = "gametest.alpha-logic"
source = "cand 1"
lane = "只留 GameTest（规则 2）"
target = "alpha logic"
gametests = ["AlphaTests.logic"]
feature = "alpha"

[[row]]
id = "gametest.nobody"
source = "cand 2"
lane = "只留 GameTest（规则 2）"
target = "no owner"
gametests = ["AlphaTests.logic"]

[[row]]
id = "alpha.station-look"
source = "cand 3"
lane = "用户站点"
target = "station"
result = "站点试跑"

[[row]]
id = "offgame.check"
source = "cand 4"
lane = "游戏外脚本"
target = "no verdict key"
feature = "delta"

[[override]]
id = "alpha.two"
feature = "epsilon"
'''

BUDGET = '''smoke = 10
solo_start_s = 15
mp_session_overhead_s = 55
mp_final_walls = [100]
mp_scenario_only_s = 90
stations_count = 1
mp_compat = []
mp_suggest = []
mp_suggest_note = ""
solo_suggest = []
authorizations = []
known_issues = []
unplaced = []
gaps = []

[stages]
"4" = 5

[stage_refs]
"4" = "alpha/one"
'''

FEATURES = {"features": [{"id": "alpha"}, {"id": "gamma"}, {"id": "delta"}, {"id": "unused"}]}

ALPHA_JAVA = '''class AlphaTests {
    @GameTest(batch = "b")
    public static void logic(GameTestHelper helper) {
    }
}
'''


def run_results(ref, ids):
    return {"total_s": 2.0, "scenarios": [{"ref": ref, "duration_s": 1.0,
            "expectations": [{"id": i, "verdict": "pass"} for i in ids]}]}


class MasterlistTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        t = Path(self.tmp.name)
        self.t = t
        (t / "inputs").mkdir()
        (t / "inputs/mapping.toml").write_text(MAPPING.replace("{runs}", str(t / "runs")), encoding="utf-8")
        (t / "inputs/candidates.toml").write_text(CANDIDATES, encoding="utf-8")
        (t / "inputs/budget.toml").write_text(BUDGET, encoding="utf-8")
        for run, ref, ids in (("r1", "alpha/one", ["alpha.one", "alpha.two"]), ("r2", "beta/two", ["beta.one"])):
            d = t / "runs" / run
            d.mkdir(parents=True)
            (d / "results.json").write_text(json.dumps(run_results(ref, ids)), encoding="utf-8")
        (t / "gt").mkdir()
        (t / "gt/AlphaTests.java").write_text(ALPHA_JAVA, encoding="utf-8")
        (t / "gametest.log").write_text("[x] logic passed\nAll 1 required tests passed\n", encoding="utf-8")
        (t / "features.json").write_text(json.dumps(FEATURES), encoding="utf-8")

    def argv(self, *extra):
        t = self.t
        return ["--inputs", str(t / "inputs"), "--gametest-log", str(t / "gametest.log"), "--gametest-src", str(t / "gt"),
                "--features", str(t / "features.json"), "--out", str(t / "out/list.md"), "--report", str(t / "out/report.md"),
                "--features-out", str(t / "out/features.md"), "--batch-candidates", str(t / "batches"), *extra]

    def generate(self, *extra):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = gm.main(self.argv(*extra))
        return code, out.getvalue()

    def test_generator_source_names_no_goal(self):
        text = (MASTERLIST / "gen_masterlist.py").read_text(encoding="utf-8")
        self.assertIsNone(re.search(r"goal\s?\d|g32|32[A-Z]\b", text, re.IGNORECASE))

    def test_defaults_name_no_goal(self):
        args = gm.parse_args(["--gametest-log", "x.log"])
        for value in (args.out, args.report, args.features_out):
            self.assertIsNone(re.search(r"goal|\d", gm.rel(value), re.IGNORECASE), value)
        self.assertEqual(args.label, "")

    def test_gametest_log_is_required(self):
        with contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit):
            gm.parse_args([])

    def test_outputs_follow_the_parameters(self):
        code, _ = self.generate("--label", "Goal 99")
        self.assertEqual(code, 0)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        report = (self.t / "out/report.md").read_text(encoding="utf-8")
        self.assertTrue(doc.startswith("# Goal 99 统一验收主清单\n"))
        self.assertTrue(report.startswith("# Goal 99 主清单生成报告\n"))
        self.assertTrue((self.t / "out/features.md").read_text(encoding="utf-8").startswith("# Goal 99 按功能汇总\n"))
        self.assertNotIn("Goal 32", doc + report)
        self.assertIn(str(self.t / "out/report.md"), doc)
        self.assertIn("--label 'Goal 99'", report)

    def test_without_label_the_titles_carry_none(self):
        self.generate()
        self.assertTrue((self.t / "out/list.md").read_text(encoding="utf-8").startswith("# 统一验收主清单\n"))

    def test_run_roots_come_from_the_mapping_and_the_command_line(self):
        other = self.t / "other"
        (other / "r1").mkdir(parents=True)
        (other / "r1/results.json").write_text(json.dumps(run_results("alpha/one", ["alpha.one", "alpha.two", "alpha.three"])), encoding="utf-8")
        mapping = (self.t / "inputs/mapping.toml").read_text(encoding="utf-8").replace('run_roots = ["%s"]' % (self.t / "runs"), "")
        (self.t / "inputs/mapping.toml").write_text(mapping, encoding="utf-8")
        code, _ = self.generate("--check")
        self.assertEqual(code, 1)  # r1 and r2 are nowhere to be found
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = gm.main(self.argv("--check", "--run-root", str(self.t / "runs")))
        self.assertEqual(code, 0, out.getvalue())

    def test_feature_ownership(self):
        self.generate()
        args = gm.parse_args(self.argv())
        rows, *_ = gm.build(args)
        feat = {r["id"]: r.get("feature") for r in rows}
        self.assertEqual(feat["alpha.one"], "alpha")                    # id prefix
        self.assertEqual(feat["alpha.two"], "epsilon")                  # [[override]] feature
        self.assertEqual(feat["beta.one"], "gamma")                     # [[run]] feature beats the prefix
        self.assertEqual(feat["gametest.alpha-logic"], "alpha")         # explicit field
        self.assertIsNone(feat["gametest.nobody"])                      # prefix `gametest` is no feature
        self.assertEqual(feat["alpha.station-look"], "alpha")           # candidate prefix that is a feature
        self.assertEqual(feat["offgame.check"], "delta")

    def test_feature_summary_lists_every_row(self):
        self.generate()
        text = (self.t / "out/features.md").read_text(encoding="utf-8")
        total = int(re.search(r"共 (\d+) 行", text).group(1))
        table = text.split("## 各功能的行与判定")[1].split("##")[0]
        rows = {m.group(1): m.group(2) for m in re.finditer(r"^\| ([^ |]+(?: [^ |]+)*) \| (\d+) \|", table, re.M)}
        self.assertEqual(int(rows["合计"]), total)
        self.assertEqual(sum(int(v) for k, v in rows.items() if k != "合计"), total)
        self.assertEqual(int(rows["（没有功能）"]), 1)
        nofeat = text.split("## 没有功能的行")[1].split("## 明细")[0]
        self.assertIn("gametest.nobody", nofeat)
        self.assertIn("`unused`", text.split("## 功能表里没有行的功能")[1].split("##")[0])
        self.assertIn("epsilon", text.split("## 名称不在功能表里的功能")[1].split("##")[0])
        # the GameTest row with a feature counts as a passing row of that feature
        self.assertRegex(table, r"\| alpha \| 3 \| 2 \|")

    def test_a_row_waiting_for_a_rerun_is_no_pass_of_its_feature(self):
        # beta/two passed in its last run (r2) but waits for a rerun: gamma has no passing row of this list
        mapping = self.t / "inputs/mapping.toml"
        mapping.write_text(mapping.read_text(encoding="utf-8").replace('feature = "gamma"\n', 'feature = "gamma"\npending = "rerun"\n'),
                           encoding="utf-8")
        code, _ = self.generate()
        self.assertEqual(code, 0)
        text = (self.t / "out/features.md").read_text(encoding="utf-8")
        table = text.split("## 各功能的行与判定")[1].split("##")[0]
        head = next(l for l in table.splitlines() if l.startswith("| 功能"))
        cols = [c.strip() for c in head.strip("|").split("|")]
        gamma = next(l for l in table.splitlines() if l.startswith("| gamma "))
        cells = dict(zip(cols, [c.strip() for c in gamma.strip("|").split("|")]))
        self.assertEqual((cells["行数"], cells["通过"], cells["待重跑／待定"]), ("1", "0", "1"))
        self.assertIn("`gamma`", text.split("## 没有一行通过的功能")[1].split("##")[0])

    def test_candidate_without_verdict_is_reported(self):
        code, out = self.generate()
        self.assertEqual(code, 0)
        self.assertIn("notice: 2 candidate rows have no verdict key", out)  # alpha.station-look and offgame.check
        report = (self.t / "out/report.md").read_text(encoding="utf-8")
        section = report.split("## 没有判定键的候选行")[1].split("## 生成时的问题")[0]
        self.assertIn("offgame.check", section)
        self.assertIn("alpha.station-look", section)
        self.assertIn("无判定键", (self.t / "out/features.md").read_text(encoding="utf-8"))

    def test_batch_candidate_files_add_rows_and_a_repeated_id_is_a_problem(self):
        code, before = self.generate()
        self.assertEqual(code, 0)
        rows_before = int(re.search(r"rows (\d+)", before).group(1))
        (self.t / "batches").mkdir()
        (self.t / "batches/v1.2a-candidates.toml").write_text(
            '[[row]]\nid = "alpha.batch-row"\nfeature = "alpha"\nsource = "1.2A"\nlane = "游戏外脚本"\ntarget = "a check"\nverdict = "pass"\n', encoding="utf-8")
        (self.t / "batches/v1.2a-release-notes.md").write_text("not a candidate file", encoding="utf-8")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        self.assertEqual(rows_before + 1, int(re.search(r"rows (\d+)", out).group(1)))
        self.assertIn("alpha.batch-row", (self.t / "out/list.md").read_text(encoding="utf-8"))
        self.assertEqual(self.generate("--check")[0], 0)
        # The same id in a second batch file, a missing field and another table are problems.
        (self.t / "batches/v1.2b-candidates.toml").write_text(
            '[[row]]\nid = "alpha.batch-row"\nsource = "1.2B"\nlane = "游戏外脚本"\ntarget = "again"\n'
            '[[row]]\nid = "alpha.no-lane"\nsource = "1.2B"\ntarget = "x"\n[[annotate]]\nid = "alpha.one"\nsource = "y"\n', encoding="utf-8")
        code, out = self.generate("--check")
        self.assertEqual(code, 1)
        self.assertIn("编号重复：alpha.batch-row ×2", out)
        self.assertIn("v1.2b-candidates.toml", out)
        self.assertIn("alpha.no-lane 缺 ['lane']", out)
        self.assertIn("候选文件只收 [[row]]", out)

    def test_gametest_row_not_in_log_is_a_problem(self):
        (self.t / "gametest.log").write_text("All 1 required tests passed\n", encoding="utf-8")
        (self.t / "gt/AlphaTests.java").write_text(ALPHA_JAVA.replace('batch = "b"', 'batch = "other"'), encoding="utf-8")
        code, out = self.generate("--check")
        self.assertEqual(code, 1)
        self.assertIn("日志里没有运行记录", out)

    def add_budget(self, text):
        path = self.t / "inputs/budget.toml"
        path.write_text(path.read_text(encoding="utf-8") + text, encoding="utf-8")

    def add_scenario_run(self, run, ref, ids, group):
        d = self.t / "runs" / run
        d.mkdir(parents=True)
        (d / "results.json").write_text(json.dumps(run_results(ref, ids)), encoding="utf-8")
        mapping = self.t / "inputs/mapping.toml"
        mapping.write_text(mapping.read_text(encoding="utf-8") + '\n[[run]]\nscenario = "%s"\nrun = "%s"\nsource = "src C"\nlane = "脚本（单人）"\ngroup = "%s"\nfeature = "alpha"\n'
                           % (ref, run, group), encoding="utf-8")

    def add_candidates(self, text):
        path = self.t / "inputs/candidates.toml"
        path.write_text(path.read_text(encoding="utf-8") + "\n" + text, encoding="utf-8")

    def report(self):
        return (self.t / "out/report.md").read_text(encoding="utf-8")

    def test_passes_split_by_where_the_result_comes_from(self):
        # r2 is a run on the final code, r1 an older run the unified acceptance reruns, r3 batch evidence; GameTest rows ran on the final chain
        self.add_budget('\n[text]\nfinal_run_prefixes = ["r2"]\n')
        self.add_scenario_run("r3", "gamma/three", ["gamma.one"], "只在批次里跑（证据）")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        want = "通过 6 行（已在最后的代码上跑过 3，等统一验收重跑 2，批次证据（统一验收不重跑） 1）"
        self.assertIn(want, out)
        self.assertIn(want, (self.t / "out/list.md").read_text(encoding="utf-8"))
        report = self.report()
        table = report.split("### 通过的行按结果的来源分")[1].split("##")[0]
        total = next(l for l in table.splitlines() if l.startswith("| 合计"))
        self.assertEqual([c.strip() for c in total.strip("|").split("|")][1:], ["3", "2", "1", "6"])

    def test_without_final_run_prefixes_only_the_final_chain_ran_on_the_final_code(self):
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        self.assertIn("通过 5 行（已在最后的代码上跑过 2，等统一验收重跑 3，批次证据（统一验收不重跑） 0）", out)

    def test_rows_named_by_id_ran_on_the_final_code_whatever_their_run_or_group(self):
        # alpha.one sits in an older run, gamma.one in a batch-only group; alpha.two stays in the class that waits for a rerun
        self.add_budget('\n[text]\nfinal_run_prefixes = ["r2"]\nfinal_ids = ["alpha.one", "gamma.one"]\n')
        self.add_scenario_run("r3", "gamma/three", ["gamma.one"], "只在批次里跑（证据）")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        want = "通过 6 行（已在最后的代码上跑过 5，等统一验收重跑 1，批次证据（统一验收不重跑） 0）"
        self.assertIn(want, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        self.assertIn(want, doc)
        self.assertIn("，以及输入里按编号列出的 2 行（原因见上面的说明）；“等统一验收重跑”", doc)
        self.assertIn("，以及输入里按编号列出的 2 行（原因见上面的说明）；“等统一验收重跑”", self.report())

    def test_without_final_ids_the_class_text_names_no_listed_rows(self):
        self.add_budget('\n[text]\nfinal_run_prefixes = ["r2"]\n')
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        self.assertNotIn("按编号列出", (self.t / "out/list.md").read_text(encoding="utf-8"))
        self.assertNotIn("按编号列出", self.report())

    def test_the_measured_cells_of_the_budget_table_come_from_the_inputs(self):
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        self.assertIn("| 开场与收尾 | 约 10 分钟 | 未实测 | 发布形态检查另计（一次性） |", doc)
        self.assertIn("| 代理审阅与复查 | 不超过 55 分钟 | 未实测 |", doc)
        self.assertIn("（预算数，未实测）共", doc)
        self.add_budget('\n[text]\nopening_cell = "实测 3.2 分钟"\nreview_cell = "实测 19.5 分钟"\nbtab_opening = "含发布形态检查"\nbudget_label = "（预算数）"\n')
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        self.assertIn("| 开场与收尾 | 约 10 分钟 | 实测 3.2 分钟 | 含发布形态检查 |", doc)
        self.assertIn("| 代理审阅与复查 | 不超过 55 分钟 | 实测 19.5 分钟 |", doc)
        self.assertIn("分钟（预算数）共", doc)
        self.assertNotIn("未实测", next(l for l in doc.splitlines() if l.startswith("| 代理一侧合计（主运行）")))

    def test_a_pending_row_is_counted_as_pending_not_as_a_pass(self):
        self.add_budget('\n[text]\nfinal_run_prefixes = ["r2"]\n')
        mapping = self.t / "inputs/mapping.toml"
        mapping.write_text(mapping.read_text(encoding="utf-8").replace('feature = "gamma"\n', 'feature = "gamma"\npending = "rerun"\n'), encoding="utf-8")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        self.assertIn("通过 4 行（已在最后的代码上跑过 2，等统一验收重跑 2，批次证据（统一验收不重跑） 0）；", out)
        self.assertIn("待重跑／待定 1", out)
        table = self.report().split("按道与判定")[1].split("###")[0]
        total = next(l for l in table.splitlines() if l.startswith("| 合计"))
        self.assertEqual([c.strip() for c in total.strip("|").split("|")][1:], ["4", "0", "0", "0", "0", "1", "2"])

    def test_total_row_adds_the_measured_groups_and_the_budgeted_ones(self):
        self.add_budget('\n[text]\nfinal_run_prefixes = []\n')
        path = self.t / "inputs/budget.toml"
        path.write_text(path.read_text(encoding="utf-8").replace("smoke = 10\n", "smoke = 10\nopening_min = 1\nreview_min = 2\nmain_run_limit_min = 3\n"), encoding="utf-8")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        row = next(l for l in doc.splitlines() if l.startswith("| 代理一侧合计（主运行）"))
        # the only measured part is the one dedicated-server session: 1 s of scenario plus 55 s of start and stop; 56 + 60 + 120 = 236 s
        self.assertIn("不超过 3 分钟", row)
        self.assertIn("实测部分 56 s", row)
        self.assertIn("共 236 s（3.9 分钟）", row)
        self.assertIn("**超出** 0.9 分钟", row)
        self.assertIn("专服组也约 0.9 分钟，没有超出 20 分钟（余约 19.1 分钟）", doc)
        self.assertIn("共 236 s（3.9 分钟）", self.report())

    def test_a_row_marked_final_chain_ran_on_the_final_code_whatever_its_group(self):
        self.add_candidates('[[row]]\nid = "gamma.redone"\nsource = "s"\nlane = "游戏外脚本"\ntarget = "t"\nfeature = "delta"\nverdict = "pass"\n'
                            'group = "只在批次里跑（x）"\nfinal_chain = true\n\n'
                            '[[row]]\nid = "gamma.not-redone"\nsource = "s"\nlane = "游戏外脚本"\ntarget = "t"\nfeature = "delta"\nverdict = "pass"\n'
                            'group = "只在批次里跑（x）"\n')
        args = gm.parse_args(self.argv())
        rows, *_ = gm.build(args)
        classes = {r["id"]: gm.pass_class(r, []) for r in rows if r["id"].startswith("gamma.")}
        self.assertEqual(classes, {"gamma.redone": gm.PASS_CLASSES[0], "gamma.not-redone": gm.PASS_CLASSES[2]})

    def test_the_dedicated_group_and_single_player_limits_come_from_the_budget(self):
        path = self.t / "inputs/budget.toml"
        path.write_text("mp_limit_min = 0.5\nsolo_limit_min = 3\n" + path.read_text(encoding="utf-8"), encoding="utf-8")
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        # the one dedicated session is 56 s: over a 0.5 minute limit by 0.4 minutes
        self.assertIn("专服组也约 0.9 分钟，超出 0.5 分钟约 0.4 分钟", doc)
        self.assertIn("不超过 0.5 分钟", doc)
        self.assertIn("不超过 3 分钟", doc)

    def test_station_minutes_are_summed_and_checked_against_the_station_rows(self):
        path = self.t / "inputs/budget.toml"
        # top-level keys must come before the first table, so the new keys and the [station_minutes] table go in front of [stages]
        keys = ('stations_measured = "{count} 站 {per_station} 合计 {sum_min} 加 {walk_min} 加 {extra_min} 共 {total_min}，含两人 {all_min}"\n'
                'stations_measured_note = "{fit}"\n'
                'station_walk_min = 1\nstation_extra_min = 0.5\ntwo_person_min = 11\nstations_limit_min = 5\n\n'
                '[station_minutes]\nS1 = 1.5\nS2 = 2.0\n\n[stages]')
        path.write_text(path.read_text(encoding="utf-8").replace("[stages]", keys, 1), encoding="utf-8")
        self.add_candidates('[[row]]\nid = "st.one"\nsource = "s"\nlane = "用户站点"\ntarget = "t"\ngroup = "用户站点·站 S1（站点世界，单人）"\n\n'
                            '[[row]]\nid = "st.two"\nsource = "s"\nlane = "用户站点"\ntarget = "t"\ngroup = "用户站点·站 S2（站点世界，单人）"\n')
        code, out = self.generate()
        self.assertEqual(code, 0, out)
        doc = (self.t / "out/list.md").read_text(encoding="utf-8")
        row = next(l for l in doc.splitlines() if l.startswith("| 用户站点 | 不超过 25 站"))
        self.assertIn("2 站 S1 1.5、S2 2.0 合计 3.5 加 1 加 0.5 共 5.0，含两人 16.0", row)
        self.assertIn("排得进", row)
        # one more station row than the minutes table lists is a problem
        self.add_candidates('[[row]]\nid = "st.three"\nsource = "s"\nlane = "用户站点"\ntarget = "t"\ngroup = "用户站点·站 S3（站点世界，单人）"\n')
        code, out = self.generate("--check")
        self.assertEqual(code, 1)
        self.assertIn("站点分钟表", out)
        self.assertIn("S3", out)

    def test_check_log_row_passes_fails_or_waits_for_its_log(self):
        log = self.t / "frozen.log"
        self.add_candidates('[[row]]\nid = "offgame.frozen"\nsource = "s"\nlane = "游戏外脚本"\ntarget = "t"\nfeature = "delta"\n'
                            'check_log = "%s"\ncheck_ok = "frozen_check: 2 lists .*, 0 problems"\n' % log)
        args = gm.parse_args(self.argv())
        rows, _, problems, *_ = gm.build(args)
        row = next(r for r in rows if r["id"] == "offgame.frozen")
        self.assertEqual((row["verdict"], bool(row["pending"]), row["final_chain"]), ("not-run", True, False))
        self.assertEqual(problems, [])
        log.write_text("frozen_check: 2 lists (a.txt, b.txt), 0 problems\n", encoding="utf-8")
        rows, _, problems, *_ = gm.build(args)
        row = next(r for r in rows if r["id"] == "offgame.frozen")
        self.assertEqual((row["verdict"], row["pending"], row["final_chain"]), ("pass", None, True))
        self.assertIn("2 lists", row["result"])
        log.write_text("frozen_check: 1 lists (a.txt), 0 problems\n", encoding="utf-8")
        rows, _, problems, *_ = gm.build(args)
        self.assertEqual(next(r for r in rows if r["id"] == "offgame.frozen")["verdict"], "fail")
        self.assertTrue(any("offgame.frozen" in p for p in problems))

    def test_real_inputs_station_budget_and_new_rows(self):
        inputs = MASTERLIST / "inputs"
        cand = tomllib.loads((inputs / "candidates.toml").read_text(encoding="utf-8"))
        budget = tomllib.loads((inputs / "budget.toml").read_text(encoding="utf-8"))
        mapping = tomllib.loads((inputs / "mapping.toml").read_text(encoding="utf-8"))
        minutes = budget["station_minutes"]
        total = sum(minutes.values()) + budget["station_walk_min"] + budget["station_extra_min"]
        self.assertEqual(len(minutes), 12)
        self.assertLessEqual(total, budget["stations_limit_min"])
        self.assertEqual(budget["two_person_min"], 11)
        for name in ("candidates.toml", "mapping.toml", "budget.toml"):
            self.assertNotIn("约 10 分钟", (inputs / name).read_text(encoding="utf-8"))
        ids = {r["id"] for r in cand["row"]}
        # the twelve repair scenarios take their rows from their runs; a candidate row with the same id would duplicate them
        runs = {r["scenario"]: r for r in mapping["run"]}
        for scenario, lane in (("bobbleheads-plushies/plushie_squeak", "脚本（单人）"), ("materials/no_plate_fuel_jei", "脚本（单人）"),
                               ("mod-version/login_message", "脚本（单人）"), ("hemp-plant/jei_rope", "脚本（单人）"),
                               ("recipe-completion/jei_bomb_caller", "脚本（单人）"), ("satellite-registry/mp_satellite_restart", "脚本（专服）"),
                               ("sedna-bullet-configs/bullet_type_reopen", "脚本（单人）"), ("materials/beacon_base", "脚本（单人）"),
                               ("materials/edible_explosives", "脚本（单人）"), ("localization-zh-cn/tool_ability_buttons", "脚本（单人）"),
                               ("rangefinder/screen_text", "脚本（单人）"), ("hazard-system/molten_meteor_sound", "脚本（单人）")):
            self.assertEqual(runs[scenario]["lane"], lane, scenario)
            # Goal 33's repair runs, 1.1I's reruns of three of them on the 1.1 code (beacon_base, tool_ability_buttons, bullet_type_reopen),
            # or the 1.1 unified acceptance's reruns (login_message, screen_text)
            self.assertTrue(runs[scenario]["run"].startswith(("g33g2-", "v11i-", "v11acc-")), scenario)
        for gone in ("bobbleheads-plushies.plushie-squeak-volume", "materials.no-plate-fuel-in-creative-jei", "mod-version.login-message-chat",
                     "hemp-plant.rope-jei-creative", "recipe-completion.bomb-caller-jei-creative", "satellite-registry.save-roundtrip-restart",
                     "sedna-bullet-configs.bullet-type-reopen", "materials.beacon-base-blocks-beacon", "materials.edible-explosives-eat-wolf",
                     "localization-zh-cn.tool-ability-buttons-hover", "rangefinder.screen-text-hud", "hazard-system.molten-meteor-fizz"):
            self.assertNotIn(gone, ids)
        self.assertIn("conveyor-cranes.survival-materials", ids)
        by_id = {r["id"]: r for r in cand["row"]}
        for old in ("v0.29.1", "v0.30.0", "v0.31.0"):
            self.assertEqual(by_id["old-world." + old]["verdict"], "record")
        self.assertEqual(by_id["materials.station-basalt-precise-place"]["lane"], "脚本（单人）")
        multiplayer = next(r for r in mapping["run"] if r["scenario"] == "conveyor-cranes/multiplayer")
        self.assertTrue(multiplayer["group"].startswith("只在批次里跑"))

    def test_real_inputs_parse_and_name_the_three_features(self):
        inputs = MASTERLIST / "inputs"
        cand = tomllib.loads((inputs / "candidates.toml").read_text(encoding="utf-8"))
        mapping = tomllib.loads((inputs / "mapping.toml").read_text(encoding="utf-8"))
        tomllib.loads((inputs / "budget.toml").read_text(encoding="utf-8"))
        owners = {r["id"]: r.get("feature") for r in cand["row"]}
        self.assertEqual(owners["gametest.32b-launch-pads"], "launch-pads")
        self.assertEqual(owners["gametest.32b-sat-linker"], "satellite-linker")
        self.assertEqual(owners["gametest.32b-crashed-bomb"], "crashed-bomb")
        self.assertTrue(mapping["run"])


if __name__ == "__main__":
    unittest.main()
