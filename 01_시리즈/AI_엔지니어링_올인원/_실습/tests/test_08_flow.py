"""8장: 한도, 반복 감지, 계획 검사예요."""
import json
import unittest

from garam import fixtures, models
from garam.agent import Limits, run_agent
from garam.app import ask, build
from garam.models import ModelReply, ScriptedModel, propose
from garam.services import PolicyService, StationService
from garam.workflow import plan_problems, run_plan, run_workflow

S = {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2}
F = {"pass_minutes": 60, "ride_minutes": 75}


def says(value):
    return lambda m: ModelReply(json.dumps(value))


def agent(model, limits=Limits(), **kw):
    ctx, log, ex = build(**kw.pop("env", {}))
    return run_agent(fixtures.QUESTION, ctx, model, ex, log, limits, **kw), log


class Stops(unittest.TestCase):
    def test_repeated_call_is_cut(self):
        # 이름과 인자가 같으면 공백이나 키 순서가 달라도 같은 호출이에요.
        a = '{"origin":"GARAM_EXIT_2","max_walk_m":500,"min_bikes":2}'
        b = '{"min_bikes": 2, "max_walk_m": 500, "origin": "GARAM_EXIT_2"}'
        loop = ScriptedModel(propose(("1", "find_station", a)), propose(("2", "find_station", b)),
                             propose(("3", "find_station", a)))
        r, log = agent(loop)
        self.assertEqual(r.stop_reason, "repeated")
        self.assertEqual(len(log.of("tool_succeeded")), 2)
        self.assertEqual(r.answer.outcome, "partial")  # 재고는 확인했고 요금은 못 했어요

    def test_model_call_limit(self):
        n = iter(range(1, 100))
        wander = ScriptedModel(lambda m: propose(
            (f"x{next(n)}", "find_station", {**S, "max_walk_m": 100 + len(m)}))(m))
        r, _ = agent(wander, Limits(max_model_calls=3))
        self.assertEqual((r.stop_reason, r.state.model_calls), ("model_calls", 3))

    def test_tool_call_limit(self):
        many = ScriptedModel(propose(*[(f"m{i}", "find_station", {**S, "max_walk_m": 100 + i})
                                       for i in range(10)]))
        r, log = agent(many, Limits(max_tool_calls=3))
        self.assertEqual((r.stop_reason, len(log.of("tool_proposed"))), ("tool_calls", 3))

    def test_timeout_cancel_truncated_error(self):
        ticks = iter([0, 0, 99])
        r, _ = agent(models.happy_model(), timer=lambda: next(ticks))
        self.assertEqual(r.stop_reason, "timeout")
        r, _ = agent(models.happy_model(), cancelled=lambda: True)
        self.assertEqual((r.stop_reason, r.state.model_calls), ("cancelled", 0))
        r, log = agent(ScriptedModel(lambda m: ModelReply(
            '{"station_id": "S0', finish_reason="length")))
        self.assertEqual((r.stop_reason, r.draft_ok), ("truncated", False))

        def broken(messages):
            raise ConnectionError
        r, _ = agent(ScriptedModel(models.ASK_BOTH, broken))
        self.assertEqual((r.stop_reason, r.answer.outcome), ("model_error", "complete"))


class Unsupported(unittest.TestCase):
    """22장에서 실제 모델을 평가하다 찾은 결함이에요."""

    def test_model_cannot_hide_evidence_by_saying_unsupported(self):
        ctx, log, ex = build(policies=PolicyService([], False))
        gives_up = ScriptedModel(models.ASK_BOTH, lambda m: ModelReply('{"unsupported": "요금"}'))
        r = run_agent(fixtures.QUESTION, ctx, gives_up, ex, log)
        self.assertEqual(("partial", "S03", False),
                         (r.answer.outcome, r.answer.station["station_id"], r.draft_ok))


class Flows(unittest.TestCase):
    def test_workflow_and_plan_reach_the_same_answer(self):
        ctx, log, ex = build()
        a = run_workflow(fixtures.QUESTION, ctx, ScriptedModel(
            says({"request": "find_station_and_fee", "station": S, "fee": F})), ex, log)
        self.assertEqual((a.station["station_id"], a.fee["extra_fee_per_person_krw"]), ("S03", 400))
        ctx, log, ex = build()
        plan = {"steps": [{"id": "p1", "tool": "find_station", "args": S, "after": []},
                          {"id": "p2", "tool": "quote_overage_fee", "args": F, "after": []}]}
        a = run_plan(fixtures.QUESTION, ctx, ScriptedModel(says(plan)), ex, log)
        self.assertEqual((a.station["station_id"], a.fee["extra_fee_per_person_krw"]), ("S03", 400))

    def test_workflow_does_not_answer_a_reservation_with_invented_conditions(self):
        ctx, log, ex = build()
        a = run_workflow("그럼 두 대 예약해 줘", ctx, ScriptedModel(
            says({"request": "reservation", "station": S, "fee": F})), ex, log)
        self.assertEqual("unsupported", a.outcome)
        self.assertEqual([], log.of("tool_proposed"))

    def test_workflow_falls_back_to_code_when_the_model_is_down(self):
        class Down:
            def complete(self, messages, tools):
                raise ConnectionError("끊김")
        a, text, log = ask(path="workflow", model=Down())
        self.assertEqual(("complete", "S03", 400), (
            a.outcome, a.station["station_id"], a.fee["extra_fee_per_person_krw"]))
        self.assertEqual("model_error", log.of("run_stopped")[0]["reason"])
        a, text, _ = ask("가람역 근처에 탈 만한 거 있어?", path="workflow", model=Down())
        self.assertIsNone(a)
        self.assertIn("양식", text)

    def test_workflow_asks_for_a_form_when_conditions_are_unreadable(self):
        a, text, log = ask(path="workflow", model=ScriptedModel(lambda m: ModelReply("{")))
        self.assertIsNone(a)
        self.assertIn("양식", text)
        self.assertEqual([], log.of("tool_proposed"))

    def test_replan_is_limited(self):
        ctx, log, ex = build(stations=StationService(fail=True))
        plan = {"steps": [{"id": "p1", "tool": "find_station", "args": S, "after": []}]}
        a = run_plan(fixtures.QUESTION, ctx, ScriptedModel(says(plan)), ex, log, max_replans=1)
        self.assertEqual(len(log.of("plan_received")), 2)
        self.assertEqual(log.of("run_stopped")[0]["reason"], "replan_limit")
        self.assertEqual(a.outcome, "failed")

    def test_bad_plans_run_nothing(self):
        step = {"id": "a", "tool": "find_station", "args": {}, "after": []}
        for bad in (None, {"steps": []}, {"steps": [step, step]},
                    {"steps": [{**step, "after": ["b"]}]}, {"steps": [{"id": "a"}]}):
            with self.subTest(bad=bad):
                self.assertTrue(plan_problems(bad))


if __name__ == "__main__":
    unittest.main()
