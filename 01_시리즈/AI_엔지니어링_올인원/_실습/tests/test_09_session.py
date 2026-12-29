"""9장: 후속 질문, 중단 후 재개, 다른 사용자의 기억 차단이에요."""
import os
import tempfile
import unittest
from datetime import timedelta

from garam import fixtures, models
from garam.answer import render
from garam.app import ask, build
from garam.context import demo_context
from garam.services import PolicyService, StationService
from garam.session import Store, answer_followup, run_saved


class Crash(BaseException):
    """서버가 갑자기 꺼진 상황을 흉내 내요."""


class CrashingStore(Store):
    """도구 결과 하나를 저장한 직후에 꺼져요."""

    def save_run(self, ctx, question, state):
        super().save_run(ctx, question, state)
        if len(state.results) == 1:
            raise Crash


class Resume(unittest.TestCase):
    def setUp(self):
        self.path = os.path.join(tempfile.mkdtemp(), "runs.db")

    def crash_then_resume(self, later_seconds, rows=None):
        model = models.happy_model()
        ctx, log, ex = build()
        with self.assertRaises(Crash):
            run_saved(fixtures.QUESTION, ctx, model, ex, log, CrashingStore(self.path))
        # 새 프로세스라고 생각하고 모든 객체를 새로 만들어요.
        ctx = demo_context(now=fixtures.NOW + timedelta(seconds=later_seconds))
        ctx, log, ex = build(ctx, stations=StationService(rows))
        model2 = models.ScriptedModel(models.draft_from_results)
        r = run_saved("무시되는 질문", ctx, model2, ex, log, Store(self.path))
        return r, log, model2

    def test_resume_keeps_fresh_result(self):
        r, log, model2 = self.crash_then_resume(10)
        self.assertEqual(log.of("run_resumed")[0]["kept"], ["c1"])
        self.assertEqual([e["name"] for e in log.of("tool_proposed")], ["quote_overage_fee"])
        self.assertEqual((r.answer.outcome, r.state.model_calls, model2.calls), ("complete", 2, 1))

    def test_resume_refetches_stale_result(self):
        rows = fixtures.load_stations()
        rows[2].update(bikes=3, observed_at="2026-05-18T09:09:30+09:00")
        r, log, _ = self.crash_then_resume(600, rows)  # 10분 뒤에 재개해요
        self.assertEqual((log.of("run_resumed")[0]["kept"], log.of("run_resumed")[0]["dropped"]),
                         ([], ["c1"]))
        self.assertEqual(r.answer.station["bikes"], 3)

    def test_finished_run_is_removed(self):
        ctx, log, ex = build()
        store = Store(self.path)
        run_saved(fixtures.QUESTION, ctx, models.happy_model(), ex, log, store)
        self.assertIsNone(store.load_run(ctx))


class FollowUp(unittest.TestCase):
    TEXT = "거기서 한 대만 빌리면?"

    def setUp(self):
        self.store = Store()
        first, _, _ = ask()
        self.store.remember("s1", demo_context(), first)

    def ask_later(self, rows=None, ctx=None):
        ctx = ctx or demo_context(now=fixtures.NOW + timedelta(seconds=90))
        ctx, log, _ = build(ctx)
        return answer_followup(self.TEXT, "s1", ctx, self.store,
                               StationService(rows), PolicyService(), log)

    def test_memory_has_no_bike_count(self):
        self.assertEqual(set(self.store.recall("s1", demo_context())),
                         {"station_id", "station_name", "pass_minutes", "ride_minutes"})

    def test_old_observation_is_not_reused(self):
        a = self.ask_later()  # 09:01:30에는 08:59:20 관측이 130초 전이에요
        self.assertEqual((a.station_status, a.outcome), ("unavailable", "partial"))
        self.assertEqual(a.fee["extra_fee_per_person_krw"], 400)

    def test_new_observation_answers(self):
        rows = fixtures.load_stations()
        rows[2].update(bikes=1, observed_at="2026-05-18T09:01:10+09:00")
        a = self.ask_later(rows)
        self.assertEqual((a.station["station_id"], a.station["bikes"]), ("S03", 1))
        self.assertNotIn("가장 가까운", render(a, nearest=False))  # 이번에는 비교하지 않았어요

    def test_other_user_cannot_read_memory(self):
        from garam.context import FixedClock, Principal, RequestContext
        other = RequestContext("r2", "run-2", Principal("user-2", "CITY_A"), FixedClock())
        self.assertIsNone(self.ask_later(ctx=other))


if __name__ == "__main__":
    unittest.main()
