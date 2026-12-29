"""모델이 정하는 범위를 줄인 두 가지 흐름이에요: 고정 워크플로와 계획 후 실행."""
import json
from concurrent.futures import ThreadPoolExecutor

from .answer import Answer, compose
from .baseline import answer_by_code
from .schema import problems
from .tools import FIND_STATION, QUOTE_FEE, ToolCall

EXTRACT = {
    "type": "object",
    "properties": {
        # 형식을 강제하면 모델은 없는 조건도 지어서 채워요. 빠져나갈 칸을 맨 앞에 둬요.
        "request": {"type": "string", "enum": ["find_station_and_fee", "reservation"]},
        "station": FIND_STATION, "fee": QUOTE_FEE},
    "required": ["request", "station", "fee"],
    "additionalProperties": False,
}

# 고를 수 있는 값은 모두 설명해요. 하나만 설명했더니 작은 모델이 늘 그 값만 골랐어요(25장).
EXTRACT_PROMPT = (
    "질문이 무엇을 원하는지 고르고 조건을 JSON 하나로 뽑아라. 답은 하지 마라. "
    "request는 둘 중 하나다. find_station_and_fee: 대여소나 요금을 묻는다. "
    "reservation: 예약을 해 달라고 시킨다."
)


def _checked(log, answer, reason, model_calls, tool_calls):
    log.emit("run_stopped", reason=reason, model_calls=model_calls, tool_calls=tool_calls)
    log.emit("answer_checked", outcome=answer.outcome, evidence=answer.evidence,
             extra_fee_per_person_krw=answer.fee.get("extra_fee_per_person_krw"))
    return answer


def run_workflow(question, ctx, model, executor, log):
    """모델은 조건만 뽑고, 순서와 병렬 실행은 코드가 정해요. 조건을 못 읽으면 None이에요."""
    log.emit("request_received", user_text=question)
    try:
        reply = model.complete([
            {"role": "system", "content": EXTRACT_PROMPT},
            {"role": "user", "content": question}], None)
    except Exception as e:  # 모델이 끊기면 코드가 읽을 수 있는 만큼만 읽어요
        log.emit("model_failed", error=type(e).__name__)
        log.emit("run_stopped", reason="model_error", model_calls=0, tool_calls=0)
        return answer_by_code(question, ctx, executor, log)
    log.emit("model_replied", model_call=1, finish_reason=reply.finish_reason, tool_calls=0)
    try:
        asked = json.loads(reply.content)
    except ValueError:
        asked = None
    if problems(asked, EXTRACT):
        log.emit("run_stopped", reason="extract_failed", model_calls=1, tool_calls=0)
        return None  # 화면이 양식을 보여 줘요
    if asked["request"] == "reservation":
        return _checked(log, Answer(unsupported="reservation"), "answered", 1, 0)
    calls = [ToolCall("c1", "find_station", json.dumps(asked["station"]), "code"),
             ToolCall("c2", "quote_overage_fee", json.dumps(asked["fee"]), "code")]
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda c: executor.execute(ctx, c), calls))
    return _checked(log, compose(results), "answered", 1, 2)


PLAN = {
    "type": "object",
    "properties": {"steps": {"type": "array"}},
    "required": ["steps"],
    "additionalProperties": False,
}
STEP = {
    "type": "object",
    "properties": {"id": {"type": "string"}, "tool": {"type": "string"},
                   "args": {"type": "object"}, "after": {"type": "array"}},
    "required": ["id", "tool", "args", "after"],
    "additionalProperties": False,
}


def plan_problems(plan, max_steps=5):
    """실행하기 전에 계획 전체를 검사해요."""
    wrong = problems(plan, PLAN)
    if wrong:
        return wrong
    steps = plan["steps"]
    if not 1 <= len(steps) <= max_steps:
        return [f"단계 수는 1~{max_steps}개여야 해요"]
    seen = set()
    for i, s in enumerate(steps):
        wrong = problems(s, STEP, f"$.steps[{i}]")
        if wrong:
            return wrong
        if s["id"] in seen or not set(s["after"]) <= seen:
            return [f"{s['id']}: 이름이 겹치거나 뒤 단계를 기다려요"]
        seen.add(s["id"])
    return []


def run_plan(question, ctx, planner, executor, log, max_replans=1):
    """계획을 먼저 받고 실행해요. 실패하면 정해 둔 횟수만 다시 계획해요."""
    log.emit("request_received", user_text=question)
    messages = [{"role": "system", "content": "필요한 도구 단계를 JSON 계획으로 만들어라."},
                {"role": "user", "content": question}]
    done = {}
    for attempt in range(max_replans + 1):
        reply = planner.complete(messages, executor.definitions())
        try:
            plan = json.loads(reply.content)
        except ValueError:
            plan = None
        wrong = plan_problems(plan)
        log.emit("plan_received", attempt=attempt + 1, problems=wrong)
        if wrong:
            return _checked(log, compose(done.values()), "bad_plan", attempt + 1, len(done))
        waiting = [s for s in plan["steps"] if s["id"] not in done or not done[s["id"]].ok]
        while waiting:  # 앞 단계가 끝난 것끼리 묶어서 동시에 실행해요
            left = {s["id"] for s in waiting}
            ready = [s for s in waiting if not left & set(s["after"])]
            with ThreadPoolExecutor(max_workers=len(ready)) as pool:
                for s, r in zip(ready, pool.map(lambda s: executor.execute(
                        ctx, ToolCall(s["id"], s["tool"], json.dumps(s["args"]))), ready)):
                    done[s["id"]] = r
            waiting = [s for s in waiting if s not in ready]
        failed = [i for i, r in done.items() if not r.ok]
        if not failed:
            return _checked(log, compose(done.values()), "answered", attempt + 1, len(done))
        messages.append({"role": "user", "content": json.dumps(
            {"failed": failed, "results": {i: r.data for i, r in done.items()}},
            ensure_ascii=False)})
    return _checked(log, compose(done.values()), "replan_limit", max_replans + 1, len(done))
