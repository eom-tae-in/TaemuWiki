"""15장, 23장, 24장, 25장의 계산과 판정을 확인해요."""
import contextlib
import io
import unittest
from unittest import mock

from evals import ci
from garam import domain
from garam.release import arm, canary_decision, changed, gate
from garam.report import review
from garam.telemetry import Span, cost_per_success, critical_path, self_ms, union_ms
from steps.step23_trace import TRACE
from steps.step24_release import calls, new_model, switch
from steps.step25_drills import DRILLS, run_drill


class ReportTest(unittest.TestCase):
    REG = {"GR-1027": "CITY_A", "GR-1072": "CITY_A", "GR-5001": "CITY_B"}

    def read(self, text, score=0.98, symptom="뒷바퀴가 헛돌아요"):
        return review({"text": text, "score": score}, symptom, self.REG, "CITY_A")

    def test_lookalike_is_suggested_but_never_corrected(self):
        d = self.read("GR-1O27")
        self.assertEqual(("needs_human", "GR-1O27", ["GR-1027"]), (d.status, d.bike_id, d.candidates))

    def test_other_region_looks_like_unknown(self):
        d = self.read("GR-5001")
        self.assertEqual(self.read("GR-9999").reasons, d.reasons)
        self.assertEqual([], d.candidates)

    def test_confident_misread_of_a_real_bike_still_passes(self):
        # 실제로는 1027인 사진을 1072로 읽었어요. 대장 대조만으로는 못 잡아요.
        self.assertEqual("ready", self.read("GR-1072").status)


class TraceTest(unittest.TestCase):
    def test_critical_path_adds_up_to_the_whole(self):
        path = critical_path(TRACE)
        self.assertEqual(3400, sum(ms for _, ms in path))
        self.assertNotIn("tool quote_overage_fee", [n for n, _ in path])

    def test_overlap_is_counted_once(self):
        a, b = Span("a", "r", "a", 0, 100), Span("b", "r", "b", 50, 120)
        self.assertEqual(120, union_ms([a, b]))
        self.assertEqual(30, self_ms(Span("r", "", "r", 0, 150), [a, b]))

    def test_failed_requests_still_cost_money(self):
        runs = [{"in": 1000, "out": 0, "success": s} for s in (True, False)]
        self.assertEqual((4.0, 1, 4.0), cost_per_success(runs, 2, 8))


class ReleaseTest(unittest.TestCase):
    OLD = {"E01": {"ok": True, "security": False}, "E07": {"ok": True, "security": True}}

    def test_security_failure_cannot_be_accepted(self):
        new = {**self.OLD, "E07": {"ok": False, "security": True}}
        self.assertFalse(gate(self.OLD, new, accepted=["E07"])["pass"])

    def test_known_change_can_be_accepted(self):
        new = {**self.OLD, "E01": {"ok": False, "security": False}}
        self.assertFalse(gate(self.OLD, new)["pass"])
        self.assertTrue(gate(self.OLD, new, accepted=["E01"])["pass"])

    def test_ci_passes_now_and_blocks_a_wrong_boundary(self):
        real = domain.is_fresh
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, ci.main([]))
            with mock.patch.object(domain, "is_fresh",
                                   lambda seen, now, limit=121: real(seen, now, limit)):
                self.assertEqual(1, ci.main([]))

    def test_shadow_never_writes_and_key_survives_a_release(self):
        self.assertIn(("reserve_bikes", False), {(n, ran) for n, _, ran in calls(new_model())})
        self.assertEqual(1, switch(lambda release, approval: approval))
        self.assertEqual(2, switch(lambda release, approval: release + approval))

    def test_removing_a_case_is_not_a_way_to_pass(self):
        self.assertFalse(gate(self.OLD, {"E07": self.OLD["E07"]})["pass"])

    def test_user_stays_in_canary_when_percent_grows(self):
        for u in map(str, range(300)):
            if arm(u, 5, "r-1") == "canary":
                self.assertEqual("canary", arm(u, 20, "r-1"))

    def test_leak_rolls_back_without_waiting_for_samples(self):
        stable = {"requests": 1000, "failed": 10, "p95_ms": 1000, "leaks": 0}
        self.assertEqual("rollback", canary_decision(stable, {
            "requests": 1, "failed": 0, "p95_ms": 1, "leaks": 1}))

    def test_changed_parts_are_named(self):
        self.assertEqual(["prompt"], changed({"release": "a", "prompt": "1"},
                                             {"release": "b", "prompt": "2"}))


class DrillTest(unittest.TestCase):
    def test_each_drill_leaves_the_expected_clue(self):
        for name in DRILLS:
            with self.subTest(name):
                self.assertTrue(run_drill(name)["clue_found"])


if __name__ == "__main__":
    unittest.main()
