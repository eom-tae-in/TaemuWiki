"""7장: 업무 규칙, 도구 실행기, 기준선과 모의 모델의 정답 검사예요."""
import unittest
from datetime import datetime, timedelta

from garam import domain, fixtures, models
from garam.app import ask, build
from garam.services import PolicyService, StationService
from garam.tools import ToolCall

NOW = fixtures.NOW


def row(id="T1", walk=100, bikes=2, age=10, **over):
    seen = (NOW - timedelta(seconds=age)).isoformat()
    return {"region": "CITY_A", "id": id, "name": id, "walk_m": walk,
            "bikes": bikes, "observed_at": seen, **over}


class FeeRule(unittest.TestCase):
    def test_boundaries(self):
        want = {0: 0, 60: 0, 61: 200, 70: 200, 71: 400, 75: 400}
        got = {m: domain.overage_fee(m, 60, 10, 200)[1] for m in want}
        self.assertEqual(got, want)

    def test_bad_minutes_are_input_errors(self):
        for bad in (-1, None, "75", 75.5, True):
            with self.subTest(bad=bad), self.assertRaises(domain.InputError):
                domain.overage_fee(bad, 60, 10, 200)


class StationRule(unittest.TestCase):
    def pick(self, *rows, walk=500, bikes=2):
        best = domain.pick_station(rows, NOW, walk, bikes)
        return best and best["id"]

    def test_distance_500_in_501_out(self):
        self.assertEqual(self.pick(row(walk=500)), "T1")
        self.assertIsNone(self.pick(row(walk=501)))

    def test_age_120_in_121_out(self):
        self.assertEqual(self.pick(row(age=0)), "T1")
        self.assertEqual(self.pick(row(age=120)), "T1")
        self.assertIsNone(self.pick(row(age=121)))

    def test_future_and_missing_are_not_trusted(self):
        self.assertIsNone(self.pick(row(age=-1)))
        self.assertIsNone(self.pick(row(observed_at=None)))
        self.assertIsNone(self.pick(row(bikes=None)))

    def test_tie_goes_to_smaller_id(self):
        self.assertEqual(self.pick(row("T2"), row("T1")), "T1")


class PolicyRule(unittest.TestCase):
    def at(self, text, region="CITY_A"):
        p = domain.valid_policy(fixtures.load_policies(), region, datetime.fromisoformat(text))
        return p and p["id"]

    def test_switch_at_midnight(self):
        self.assertEqual(self.at("2026-04-30T23:59:59+09:00"), "A-v1")
        self.assertEqual(self.at("2026-05-01T00:00:00+09:00"), "A-v2")
        self.assertEqual(self.at("2026-05-18T09:00:00+09:00", "CITY_B"), "B-v1")
        self.assertIsNone(self.at("2026-05-18T09:00:00+09:00", "CITY_C"))


class BothPaths(unittest.TestCase):
    """같은 검사를 두 경로에 그대로 적용해요."""

    def test_same_answer(self):
        for path in ("baseline", "agent", "workflow"):
            with self.subTest(path=path):
                a, text, log = ask(path=path)
                self.assertEqual(a.outcome, "complete")
                self.assertEqual(a.station["station_id"], "S03")
                self.assertEqual(a.station["walk_m"], 180)
                self.assertEqual(a.station["bikes"], 2)
                self.assertEqual(a.fee["extra_fee_per_person_krw"], 400)
                self.assertEqual(a.evidence, ["c1", "A-v2"])
                self.assertIn("도서관", text)
                self.assertIn("400원", text)

    def test_changed_observation_changes_answer(self):
        rows = fixtures.load_stations()
        rows[2]["bikes"] = 1  # S03이 한 대로 줄어든 변형이에요
        for path in ("baseline", "agent", "workflow"):
            with self.subTest(path=path):
                a, _, _ = ask(path=path, stations=StationService(rows))
                self.assertEqual(a.station["station_id"], "S04")

    def test_partial_failures(self):
        for path in ("baseline", "agent", "workflow"):
            with self.subTest(path=path):
                a, text, _ = ask(path=path, stations=StationService(fail=True))
                self.assertEqual((a.outcome, a.station_status, a.fee_status),
                                 ("partial", "unavailable", "ok"))
                self.assertIn("확인할 수 없어요", text)
                self.assertIn("400원", text)
                a, text, _ = ask(path=path, policies=PolicyService(fail=True))
                self.assertEqual((a.outcome, a.fee_status), ("partial", "unavailable"))
                self.assertIn("도서관", text)
                self.assertNotIn("원이에요", text)

    def test_empty_is_not_failure(self):
        empty, text1, _ = ask(stations=StationService([]))
        broken, text2, _ = ask(stations=StationService(fail=True))
        self.assertEqual(empty.station_status, "no_match")
        self.assertEqual(broken.station_status, "unavailable")
        self.assertNotEqual(text1, text2)

    def test_stale_everywhere_is_unknown_not_none(self):
        a, text, _ = ask(stations=StationService([row(age=121), row("T2", 200, 9, 500)]))
        self.assertEqual("unavailable", a.station_status)
        self.assertNotIn("대여소가 없어요", text)

    def test_no_match_tells_how_many_were_not_verified(self):
        a, text, _ = ask(stations=StationService([row(bikes=0), row("T2", 200, 9, 500),
                                                  row("T3", 501, 9, 500)]))
        self.assertEqual(("no_match", 1), (a.station_status, a.station["unverified"]))
        self.assertIn("확인하지 못한 곳이 1곳", text)


class Executor(unittest.TestCase):
    def run_call(self, name, args):
        ctx, log, ex = build()
        return ex.execute(ctx, ToolCall("x1", name, args)), log

    def test_rejections(self):
        good = '{"origin":"GARAM_EXIT_2","max_walk_m":500,"min_bikes":2}'
        cases = {
            "unknown_tool": ("delete_station", good),
            "invalid_json": ("find_station", '{"origin": "GARAM'),
            "invalid_arguments": ("find_station", good.replace("500", '"500"')),
        }
        for code, (name, args) in cases.items():
            with self.subTest(code=code):
                r, log = self.run_call(name, args)
                self.assertFalse(r.ok)
                self.assertEqual(r.data["error"], code)
                self.assertEqual(log.of("tool_succeeded"), [])

    def test_region_cannot_come_from_the_model(self):
        r, _ = self.run_call("find_station", '{"origin":"GARAM_EXIT_2","max_walk_m":500,'
                                             '"min_bikes":2,"region":"CITY_B"}')
        self.assertEqual(r.data["error"], "invalid_arguments")

    def test_other_region_never_leaves_the_service(self):
        for path in ("baseline", "agent", "workflow"):
            _, text, log = ask(path=path)
            self.assertNotIn("B01", text + str(log.items))
            self.assertNotIn("강변", text + str(log.items))


class DraftCheck(unittest.TestCase):
    def test_wrong_draft_is_rejected_and_replaced(self):
        liar = models.ScriptedModel(models.ASK_BOTH, models.fixed_draft(
            station_id="S01", extra_fee_per_person_krw=40000))
        a, text, log = ask(path="agent", model=liar)
        self.assertEqual(len(log.of("draft_rejected")[0]["problems"]), 2)
        self.assertEqual(a.station["station_id"], "S03")
        self.assertNotIn("40,000", text)

    def test_answer_without_tools_has_no_facts(self):
        guess = models.ScriptedModel(models.fixed_draft(
            station_id="S03", extra_fee_per_person_krw=400))
        a, _, _ = ask(path="agent", model=guess)
        self.assertEqual(a.outcome, "failed")

    def test_reservation_is_unsupported(self):
        a, text, _ = ask("그럼 두 대 예약해 줘")
        self.assertEqual(a.outcome, "unsupported")
        self.assertIn("지원하지 않아요", text)


if __name__ == "__main__":
    unittest.main()
