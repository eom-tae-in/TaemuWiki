"""도구의 정의, 검사, 실행이에요. 모델은 제안만 하고 실행은 여기서 해요."""
import json
from dataclasses import dataclass
from typing import Callable

from . import domain, schema


@dataclass(frozen=True)
class ToolCall:
    """모델이 제안한 호출이에요. arguments는 아직 믿을 수 없는 문자열이에요."""
    id: str
    name: str
    arguments: str
    source: str = "model"  # 제안한 쪽: model 또는 code


@dataclass(frozen=True)
class ToolResult:
    call_id: str
    name: str
    ok: bool
    data: dict

    def as_message(self):
        return {"role": "tool", "tool_call_id": self.call_id,
                "content": json.dumps(self.data, ensure_ascii=False)}


@dataclass(frozen=True)
class ToolSpec:
    name: str
    description: str
    parameters: dict
    handler: Callable  # (ctx, args, log) -> dict
    writes: bool = False

    def for_model(self):
        """모델에게 보여 줄 부분이에요. handler와 권한 규칙은 보내지 않아요."""
        return {"type": "function", "function": {
            "name": self.name, "description": self.description,
            "parameters": self.parameters}}


class ToolExecutor:
    def __init__(self, specs, log, approvals=None):
        self._specs = {s.name: s for s in specs}
        self._log = log
        self._approvals = approvals  # 11장에서 쓰는 승인 저장소예요

    def definitions(self):
        return [s.for_model() for s in self._specs.values()]

    def execute(self, ctx, call):
        """검사를 모두 통과한 호출만 실행하고, 실패도 결과로 돌려줘요."""
        self._log.emit("tool_proposed", call_id=call.id, name=call.name,
                       by=call.source, args=call.arguments)
        spec = self._specs.get(call.name)
        if spec is None:
            return self._reject(call, "unknown_tool", "허용된 도구가 아니에요")
        try:
            args = json.loads(call.arguments)
        except (TypeError, ValueError):
            return self._reject(call, "invalid_json", "인자가 JSON이 아니에요")
        wrong = schema.problems(args, spec.parameters)
        if wrong:
            return self._reject(call, "invalid_arguments", "; ".join(wrong))
        if spec.writes:
            reason = self._write_block(ctx, call, args)
            if reason:
                return self._reject(call, *reason)
        try:
            data = spec.handler(ctx, args, self._log)
        except domain.InputError as e:
            return self._reject(call, "invalid_arguments", str(e))
        except domain.Unavailable as e:
            self._log.emit("tool_failed", call_id=call.id, name=call.name,
                           error="unavailable")
            return ToolResult(call.id, call.name, False,
                              {"error": "unavailable", "message": str(e)})
        self._log.emit("tool_succeeded", call_id=call.id, name=call.name, **data)
        return ToolResult(call.id, call.name, True, data)

    def _write_block(self, ctx, call, args):
        if self._approvals is None:
            return "write_disabled", "쓰기 기능이 꺼져 있어요"
        return self._approvals.check(ctx, call.name, args)

    def _reject(self, call, code, message):
        self._log.emit("tool_rejected", call_id=call.id, name=call.name, error=code)
        return ToolResult(call.id, call.name, False, {"error": code, "message": message})


# ---- 이 프로젝트의 읽기 도구 두 개 ----

FIND_STATION = {
    "type": "object",
    "properties": {
        "origin": {"type": "string", "enum": ["GARAM_EXIT_2"],
                   "description": "출발점 코드. 가람역 2번 출구는 GARAM_EXIT_2"},
        "max_walk_m": {"type": "integer", "minimum": 1, "maximum": 2000,
                       "description": "허용하는 도보 거리(미터)"},
        "min_bikes": {"type": "integer", "minimum": 1, "maximum": 10,
                      "description": "지금 빌릴 수 있어야 하는 최소 대수"},
    },
    "required": ["origin", "max_walk_m", "min_bikes"],
    "additionalProperties": False,
}

QUOTE_FEE = {
    "type": "object",
    "properties": {
        "pass_minutes": {"type": "integer", "enum": [60],
                         "description": "이용권의 기본 시간(분)"},
        "ride_minutes": {"type": "integer", "minimum": 0, "maximum": 1440,
                         "description": "한 사람이 실제로 타는 총 시간(분)"},
    },
    "required": ["pass_minutes", "ride_minutes"],
    "additionalProperties": False,
}


def read_tools(stations, policies):
    def find_station(ctx, args, log):
        rows = stations.list_for(ctx.principal.region)  # 지역은 서버가 넣어요
        best = domain.pick_station(rows, ctx.clock(), args["max_walk_m"], args["min_bikes"])
        if best is None:
            fresh, unverified = domain.freshness(rows, ctx.clock(), args["max_walk_m"])
            if unverified and not fresh:
                raise domain.Unavailable("가까운 곳의 관측값이 모두 오래됐어요")
            return {"status": "no_match", "unverified": unverified}
        return {"status": "found", "station_id": best["id"], "station_name": best["name"],
                "walk_m": best["walk_m"], "bikes": best["bikes"],
                "observed_at": best["observed_at"]}

    def quote_overage_fee(ctx, args, log):
        policy = policies.find_valid(ctx.principal.region, ctx.clock())
        if policy is None or policy["pass_minutes"] != args["pass_minutes"]:
            raise domain.Unavailable("지금 유효한 요금 정책을 찾지 못했어요")
        log.emit("policy_resolved", policy_id=policy["id"])
        units, fee = domain.overage_fee(args["ride_minutes"], policy["pass_minutes"],
                                        policy["unit_minutes"], policy["unit_fee_krw"])
        log.emit("fee_calculated", units=units, extra_fee_per_person_krw=fee)
        return {"status": "ok", "policy_id": policy["id"],
                "ride_minutes": args["ride_minutes"], "pass_minutes": args["pass_minutes"],
                "extra_fee_per_person_krw": fee}

    return [
        ToolSpec("find_station",
                 "출발점에서 도보 거리 안에 있고 필요한 대수를 지금 빌릴 수 있는 "
                 "가장 가까운 대여소 하나를 찾아요. 예약은 하지 않아요.",
                 FIND_STATION, find_station),
        ToolSpec("quote_overage_fee",
                 "이용권으로 탄 총 이용 시간에 대한 한 사람의 예상 초과요금을 "
                 "지금 유효한 정책으로 계산해요. 이용권 가격은 포함하지 않아요.",
                 QUOTE_FEE, quote_overage_fee),
    ]
