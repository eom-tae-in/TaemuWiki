"""모델을 바꿔 끼우는 자리예요. 여기에는 미리 정한 답을 내는 모의 모델이 있어요."""
import json
from dataclasses import dataclass, field

from .tools import ToolCall


@dataclass
class ModelReply:
    content: str = ""
    tool_calls: list = field(default_factory=list)
    finish_reason: str = "stop"  # stop | tool_calls | length
    input_tokens: int = 0
    output_tokens: int = 0


class ScriptedModel:
    """정해 둔 함수를 호출 순서대로 실행해요. 질문을 이해하지 않아요."""

    def __init__(self, *steps):
        self._steps = steps
        self.calls = 0

    def complete(self, messages, tools):
        step = self._steps[min(self.calls, len(self._steps) - 1)]
        self.calls += 1
        return step(messages)


def propose(*calls):
    """(id, 이름, 인자) 목록을 도구 제안으로 바꾸는 단계를 만들어요."""
    def step(messages):
        return ModelReply(finish_reason="tool_calls", tool_calls=[
            ToolCall(i, name, a if isinstance(a, str) else json.dumps(a))
            for i, name, a in calls])
    return step


def tool_data(messages):
    """대화에 쌓인 도구 결과를 읽어요. 모델이 볼 수 있는 것은 이것뿐이에요."""
    return [json.loads(m["content"]) for m in messages if m["role"] == "tool"]


def draft_from_results(messages):
    """도구 결과를 그대로 옮겨 적는 초안이에요."""
    draft = {"station_id": None, "extra_fee_per_person_krw": None}
    for d in tool_data(messages):
        draft.update({k: d[k] for k in draft if k in d})
    return ModelReply(json.dumps(draft))


def fixed_draft(**values):
    """도구 결과와 상관없이 늘 같은 값을 말하는 초안이에요."""
    return lambda messages: ModelReply(json.dumps(values, ensure_ascii=False))


ASK_BOTH = propose(
    ("c1", "find_station", {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2}),
    ("c2", "quote_overage_fee", {"pass_minutes": 60, "ride_minutes": 75}),
)


def happy_model():
    return ScriptedModel(ASK_BOTH, draft_from_results)


def condition_model():
    """고정 워크플로에 끼우는 모의 모델이에요. 질문을 읽지 않고 같은 조건만 말해요."""
    station, fee = (json.loads(c.arguments) for c in ASK_BOTH([]).tool_calls)
    return ScriptedModel(fixed_draft(request="find_station_and_fee", station=station, fee=fee))
