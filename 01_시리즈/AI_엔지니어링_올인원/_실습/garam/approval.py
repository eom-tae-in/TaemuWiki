"""모의 예약과 승인이에요. 실제 예약은 어디에도 만들지 않아요."""
import json
import uuid
from dataclasses import dataclass, field
from datetime import timedelta

from . import domain
from .tools import ToolSpec


def _key(args):
    return json.dumps(args, sort_keys=True)


@dataclass
class Approval:
    id: str
    user_id: str
    tool: str
    args: dict
    expires_at: object
    status: str = "pending"  # pending | approved | denied


class Approvals:
    """승인은 사용자, 도구, 인자, 만료 시각에 묶여요. 하나라도 다르면 무효예요."""

    def __init__(self, ttl_seconds=120):
        self._ttl = timedelta(seconds=ttl_seconds)
        self._items = {}

    def check(self, ctx, tool, args):
        """실행해도 되면 None, 아니면 (오류 코드, 설명)을 돌려줘요."""
        if not ctx.principal.can_reserve:
            return "forbidden", "예약 권한이 없어요"
        a = self._find(ctx, tool, args)
        if a is None or ctx.clock() >= a.expires_at:
            a = Approval("ap-" + uuid.uuid4().hex[:8], ctx.principal.user_id, tool,
                         args, ctx.clock() + self._ttl)
            self._items[a.id] = a
        if a.status == "denied":
            return "approval_denied", "사용자가 거절했어요"
        if a.status == "pending":
            return "approval_required", a.id
        return None

    def decide(self, approval_id, ctx, approve):
        """승인 화면의 버튼이 부르는 함수예요. 모델에게는 이 함수를 주지 않아요."""
        a = self._items.get(approval_id)
        if a is None or a.user_id != ctx.principal.user_id or ctx.clock() >= a.expires_at:
            return False
        if a.status == "pending":
            a.status = "approved" if approve else "denied"
        return a.status == "approved"

    def pending(self, ctx):
        return [a for a in self._items.values()
                if a.user_id == ctx.principal.user_id and a.status == "pending"]

    def key_for(self, ctx, tool, args):
        """승인 번호를 멱등 키로 써요. 같은 승인으로는 예약이 하나만 생겨요."""
        a = self._find(ctx, tool, args)
        return a and a.id

    def _find(self, ctx, tool, args):
        for a in reversed(list(self._items.values())):
            if (a.user_id, a.tool, _key(a.args)) == (ctx.principal.user_id, tool, _key(args)):
                return a
        return None


class ResponseLost(TimeoutError):
    """요청은 보냈지만 응답을 받지 못했어요. 처리됐는지는 몰라요."""


class KeyReused(ValueError):
    """같은 멱등 키로 다른 내용을 보냈어요. 재시도가 아니라 호출한 쪽의 실수예요."""


@dataclass
class ReservationService:
    """예약을 메모리에만 적는 가짜 외부 서비스예요."""
    lose_next_response: bool = False
    fail_before_commit: bool = False
    status_down: bool = False
    ledger: dict = field(default_factory=dict)  # 멱등 키 -> 예약
    attempts: int = 0

    def reserve(self, key, user_id, station_id, bikes):
        self.attempts += 1
        if self.fail_before_commit:
            self.fail_before_commit = False
            raise ResponseLost("처리 전에 끊겼어요")
        asked = {"user_id": user_id, "station_id": station_id, "bikes": bikes}
        made = self.ledger.get(key)
        if made is None:
            made = {"reservation_id": f"R{len(self.ledger) + 1:03}", **asked}
            self.ledger[key] = made
        elif {k: made[k] for k in asked} != asked:
            raise KeyReused("같은 키로 다른 예약을 요청했어요")
        if self.lose_next_response:
            self.lose_next_response = False
            raise ResponseLost("처리 뒤에 응답이 사라졌어요")
        return made  # 같은 키는 처음 결과를 그대로 돌려줘요

    def status(self, key):
        if self.status_down:
            raise ResponseLost("상태 조회도 실패했어요")
        return self.ledger.get(key)

    def cancel(self, key):
        """보상 처리예요. 기록을 지우지 않고 취소를 덧붙여요. 여러 번 불러도 결과가 같아요."""
        made = self.ledger.get(key)
        if made is not None:
            made["cancelled"] = True
        return made


RESERVE = {
    "type": "object",
    "properties": {"station_id": {"type": "string"},
                   "bikes": {"type": "integer", "minimum": 1, "maximum": 4}},
    "required": ["station_id", "bikes"],
    "additionalProperties": False,
}


def reserve_tool(stations, service, approvals, send=None):
    """승인된 예약만 실행하는 쓰기 도구예요. send는 20장에서 재시도로 바꿔 끼워요."""
    send = send or (lambda key, *a: {"state": "confirmed", **service.reserve(key, *a)})

    def reserve(ctx, args, log):
        rows = [r for r in stations.list_for(ctx.principal.region)
                if r["id"] == args["station_id"]]  # 승인 뒤에 재고를 다시 확인해요
        if domain.pick_station(rows, ctx.clock(), 10**6, args["bikes"]) is None:
            raise domain.InputError("승인하는 동안 조건이 바뀌었어요. 다시 조회해 주세요")
        key = approvals.key_for(ctx, "reserve_bikes", args)
        out = send(key, ctx.principal.user_id, args["station_id"], args["bikes"])
        log.emit("write_result", state=out["state"], idempotency_key=key)
        return out

    return ToolSpec("reserve_bikes", "모의 환경에서 자전거를 예약해요. 사용자 승인이 필요해요.",
                    RESERVE, reserve, writes=True)
