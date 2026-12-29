"""8장: 같은 질문을 여섯 가지 흐름으로 풀고 호출 수와 가정한 시간을 비교해요."""
import json

from garam import fixtures, models
from garam.agent import run_agent
from garam.app import build
from garam.baseline import run_baseline
from garam.models import ModelReply, ScriptedModel, draft_from_results, propose
from garam.workflow import run_plan, run_workflow

# 가정한 시간(ms)이에요. 측정값이 아니에요.
MODEL, STATION, FEE = 900, 100, 60

STATION_ARGS = {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2}
FEE_ARGS = {"pass_minutes": 60, "ride_minutes": 75}


def says(value):
    return lambda messages: ModelReply(json.dumps(value))


def total(stages):
    """한 단계 안의 일은 동시에 하므로 가장 긴 것만 더해요."""
    return sum(max(stage) for stage in stages)


def one_at_a_time(log):
    """에이전트는 제안을 하나씩 실행하니 기록의 순서가 곧 단계예요."""
    cost = {"find_station": STATION, "quote_overage_fee": FEE}
    return [[MODEL] if e["event"] == "model_replied" else [cost[e["name"]]]
            for e in log.items if e["event"] in ("model_replied", "tool_proposed")]


def run(name):
    ctx, log, ex = build()
    q = fixtures.QUESTION
    if name == "기준선(코드만)":
        answer = run_baseline(q, ctx, ex, log)
        stages = [[STATION], [FEE]]
    elif name == "모델 한 번, 도구 없음":
        guess = ScriptedModel(says({"station_id": "S01", "extra_fee_per_person_krw": 300}))
        answer = run_agent(q, ctx, guess, ex, log).answer
        stages = one_at_a_time(log)
    elif name == "고정 워크플로":
        answer = run_workflow(q, ctx, ScriptedModel(
            says({"request": "find_station_and_fee",
                  "station": STATION_ARGS, "fee": FEE_ARGS})), ex, log)
        stages = [[MODEL], [STATION, FEE]]
    elif name == "에이전트(한 번에 제안)":
        answer = run_agent(q, ctx, models.happy_model(), ex, log).answer
        stages = one_at_a_time(log)
    elif name == "에이전트(하나씩 제안)":
        one_by_one = ScriptedModel(propose(("c1", "find_station", STATION_ARGS)),
                                   propose(("c2", "quote_overage_fee", FEE_ARGS)),
                                   draft_from_results)
        answer = run_agent(q, ctx, one_by_one, ex, log).answer
        stages = one_at_a_time(log)
    else:
        plan = {"steps": [
            {"id": "c1", "tool": "find_station", "args": STATION_ARGS, "after": []},
            {"id": "c2", "tool": "quote_overage_fee", "args": FEE_ARGS, "after": []}]}
        answer = run_plan(q, ctx, ScriptedModel(says(plan)), ex, log)
        stages = [[MODEL], [STATION, FEE]]
    n_model = len(log.of("model_replied")) + len(log.of("plan_received"))
    n_tool = len(log.of("tool_proposed"))
    assert n_model == sum(s.count(MODEL) for s in stages)
    assert n_tool == sum(len(s) for s in stages) - n_model
    stopped = log.of("run_stopped")
    return n_model, n_tool, total(stages), answer.outcome, stopped[0]["reason"] if stopped else "-"


NAMES = ["기준선(코드만)", "모델 한 번, 도구 없음", "고정 워크플로",
         "에이전트(한 번에 제안)", "에이전트(하나씩 제안)", "계획 후 실행"]

if __name__ == "__main__":
    print("모델 호출 | 도구 호출 | 가정 시간(ms) | 결과     | 멈춘 이유   | 방식")
    for name in NAMES:
        m, t, ms, outcome, reason = run(name)
        print(f"{m:9} | {t:9} | {ms:13} | {outcome:8} | {reason:11} | {name}")
