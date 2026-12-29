"""모델이 다음 행동을 제안하고, 서버가 검사하고 실행하는 반복이에요."""
import json
import time
from dataclasses import dataclass, field

from .answer import Answer, compose, draft_problems
from .tools import ToolCall

SYSTEM = (
    "너는 공공자전거 안내 도우미다. 재고와 요금은 반드시 도구로 확인한다. "
    "필요한 도구를 모두 호출한 뒤, 도구 결과의 값만 옮겨 JSON 하나로 답한다: "
    '{"station_id": 문자열 또는 null, "extra_fee_per_person_krw": 정수 또는 null}. '
    '예약처럼 도구가 없는 일을 요청하면 {"unsupported": "reservation"}으로 답한다.'
)


@dataclass(frozen=True)
class Limits:
    max_model_calls: int = 4
    max_tool_calls: int = 6
    max_same_call: int = 2
    max_seconds: float = 20.0


@dataclass
class RunState:
    """실행 한 건을 다시 시작하는 데 필요한 전부예요. 9장에서 저장해요."""
    messages: list
    results: list = field(default_factory=list)
    seen: dict = field(default_factory=dict)
    model_calls: int = 0

    def pending(self):
        """제안됐지만 아직 결과가 없는 호출이에요."""
        done = {r.call_id for r in self.results}
        for m in reversed(self.messages):
            if m["role"] == "assistant":
                return [ToolCall(c["id"], c["function"]["name"], c["function"]["arguments"])
                        for c in m.get("tool_calls") or [] if c["id"] not in done]
        return []


@dataclass
class RunResult:
    answer: Answer
    stop_reason: str
    state: RunState
    draft_ok: bool = False


def start(question):
    return RunState([{"role": "system", "content": SYSTEM},
                     {"role": "user", "content": question}])


def run_agent(question, ctx, model, executor, log, limits=Limits(), state=None,
              checkpoint=lambda state: None, cancelled=lambda: False,
              timer=time.monotonic):
    """stop_reason: answered, approval, model_calls, tool_calls, repeated,
    timeout, truncated, cancelled, model_error 중 하나로 끝나요."""
    began = timer()
    if state is None:
        state = start(question)
        log.emit("request_received", user_text=question)

    def stop(reason, draft=None):
        return _finish(log, state, reason, draft)

    while True:
        for call in state.pending():
            if len(state.results) >= limits.max_tool_calls:
                return stop("tool_calls")
            key = f"{call.name} {_canonical(call.arguments)}"
            state.seen[key] = state.seen.get(key, 0) + 1
            if state.seen[key] > limits.max_same_call:
                return stop("repeated")
            result = executor.execute(ctx, call)
            if result.data.get("error") == "approval_required":
                state.seen[key] -= 1  # 사람을 기다린 것은 반복으로 세지 않아요
                checkpoint(state)
                return stop("approval")
            state.results.append(result)
            state.messages.append(result.as_message())
            checkpoint(state)

        if cancelled():
            return stop("cancelled")
        if timer() - began > limits.max_seconds:
            return stop("timeout")
        if state.model_calls >= limits.max_model_calls:
            return stop("model_calls")
        try:
            reply = model.complete(state.messages, executor.definitions())
        except Exception as e:  # 모델 서버 오류도 끝나는 이유 중 하나로 바꿔요
            log.emit("model_failed", error=type(e).__name__)
            return stop("model_error")
        state.model_calls += 1
        log.emit("model_replied", model_call=state.model_calls,
                 finish_reason=reply.finish_reason, tool_calls=len(reply.tool_calls))
        if reply.finish_reason == "length":
            return stop("truncated")  # 잘린 출력은 실행하지도 믿지도 않아요
        if not reply.tool_calls:
            return stop("answered", reply.content)
        state.messages.append({
            "role": "assistant", "content": reply.content or None,
            "tool_calls": [{"id": c.id, "type": "function", "function": {
                "name": c.name, "arguments": c.arguments}} for c in reply.tool_calls]})
        checkpoint(state)


def _canonical(arguments):
    """공백과 키 순서만 다른 인자를 같은 호출로 봐요."""
    try:
        return json.dumps(json.loads(arguments), sort_keys=True)
    except (TypeError, ValueError):
        return str(arguments)


def _finish(log, state, reason, content):
    draft = _parse(content)
    if isinstance(draft, dict) and draft.get("unsupported") and not state.results:
        # 도구 결과가 하나라도 있으면 "못 한다"는 모델의 말보다 결과를 믿어요
        answer, wrong = Answer(unsupported=str(draft["unsupported"])), []
    else:
        answer = compose(state.results)  # 답은 언제나 근거에서 다시 만들어요
        wrong = draft_problems(draft, answer) if reason == "answered" else []
    log.emit("run_stopped", reason=reason, model_calls=state.model_calls,
             tool_calls=len(state.results))
    if wrong:
        log.emit("draft_rejected", problems=wrong)
    log.emit("answer_checked", outcome=answer.outcome, evidence=answer.evidence,
             extra_fee_per_person_krw=answer.fee.get("extra_fee_per_person_krw"))
    return RunResult(answer, reason, state, draft_ok=reason == "answered" and not wrong)


def _parse(content):
    try:
        return json.loads(content)
    except (TypeError, ValueError):
        return None
