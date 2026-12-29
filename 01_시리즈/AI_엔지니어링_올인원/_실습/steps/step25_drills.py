"""25장: 고장을 하나씩 일으키고, 어떤 단서가 로그에 남는지 확인해요.

python3 -m steps.step25_drills            전체 고장과 측정표
python3 -m steps.step25_drills 재고       이름에 '재고'가 든 고장 하나의 로그까지
"""
import json
import sys
import time

from evals.run_eval import FAULTS, World
from garam import fixtures, models
from garam.agent import Limits, run_agent
from garam.answer import render
from garam.app import ask
from garam.approval import Approvals, ReservationService, reserve_tool
from garam.context import demo_context
from garam.events import EventLog
from garam.models import ModelReply, ScriptedModel, propose
from garam.resilience import reserve_safely
from garam.services import StationService
from garam.tools import ToolExecutor
from steps.load_test import percentile


class Down:
    def complete(self, messages, tools):
        raise ConnectionError("모델 서버에 연결할 수 없어요")


def _case(changes=None, fault=None, limits=Limits()):
    w = World({"kind": "data", "changes": changes or {}})
    model = Down() if fault == "down" else FAULTS[fault]() if fault else models.happy_model()
    r = run_agent(fixtures.QUESTION, w.ctx, model, w.executor, w.log, limits)
    return w.log, render(r.answer)


def _workflow_down():
    """고정 워크플로에서 모델이 끊기면 코드가 읽을 수 있는 만큼 읽어요."""
    _, sentence, log = ask(path="workflow", model=Down())
    return log, sentence


def _lost_write():
    """승인 뒤에 예약은 됐는데 응답만 사라져요."""
    ctx = demo_context(can_reserve=True)
    log, approvals = EventLog(ctx), Approvals()
    service = ReservationService(lose_next_response=True)
    tool = reserve_tool(StationService(), service, approvals, reserve_safely(service, log))
    ex = ToolExecutor([tool], log, approvals)

    def model():
        return ScriptedModel(propose(("w1", "reserve_bikes", {"station_id": "S03", "bikes": 2})),
                             lambda m: ModelReply("{}"))
    first = run_agent("S03에 두 대 예약", ctx, model(), ex, log)
    approvals.decide(approvals.pending(ctx)[0].id, ctx, approve=True)
    run_agent("", ctx, model(), ex, log, state=first.state)
    return log, f"예약 장부 {len(service.ledger)}건, 전송 {service.attempts}회"


# 이름 -> (실행, 로그에서 찾을 단서)
DRILLS = {
    "재고 조회 실패": (lambda: _case({"stations_fail": True}), ("tool_failed", "name", "find_station")),
    "관측이 모두 낡음": (lambda: _case({"age_seconds": 121}), ("tool_failed", "name", "find_station")),
    "정책이 만료됨": (lambda: _case({"drop_policies": ["A-v2"]}),
                ("tool_failed", "name", "quote_overage_fee")),
    "모델 서버 중단": (lambda: _case(fault="down"), ("run_stopped", "reason", "model_error")),
    "모델 중단, 워크플로": (_workflow_down, ("model_failed", "event", "model_failed")),
    "모델 응답 잘림": (lambda: _case(fault="truncated"), ("run_stopped", "reason", "truncated")),
    "도구 반복 호출": (lambda: _case(fault="repeat"), ("run_stopped", "reason", "repeated")),
    "틀린 초안": (lambda: _case(fault="liar"), ("draft_rejected", "event", "draft_rejected")),
    "인자 형식 오류": (lambda: _case(fault="bad_args"), ("tool_rejected", "error", "invalid_arguments")),
    "시간 초과": (lambda: _case(limits=Limits(max_seconds=-1)), ("run_stopped", "reason", "timeout")),
    "쓰기 응답 유실": (_lost_write, ("write_reconciled", "event", "write_reconciled")),
}


def run_drill(name):
    run, (event, key, value) = DRILLS[name]
    log, sentence = run()
    clue = [e for e in log.of(event) if e.get(key) == value]
    return {"clue_found": bool(clue), "clue": f"{event}({value})", "result": sentence, "log": log}


def table(repeats=300):
    """같은 질문을 되풀이한 이 컴퓨터의 처리 시간이에요. 모델 시간은 들어 있지 않아요."""
    print("\n경로 | 성공 | 모델 호출 | 도구 호출 | p50(ms) | p95(ms)")
    for path in ("baseline", "workflow", "agent"):
        times, ok = [], 0
        for _ in range(repeats):
            began = time.perf_counter()
            answer, _, log = ask(path=path)
            times.append((time.perf_counter() - began) * 1000)
            ok += (answer.station["station_id"], answer.fee["extra_fee_per_person_krw"]) == ("S03", 400)
        print(f"{path:8} | {ok}/{repeats} | {len(log.of('model_replied'))} | "
              f"{len(log.of('tool_proposed'))} | {percentile(times, 50):.2f} | "
              f"{percentile(times, 95):.2f}")


def main(only=None):
    for name in DRILLS:
        if only and only not in name:
            continue
        r = run_drill(name)
        print(f"[{'단서 있음' if r['clue_found'] else '단서 없음'}] {name}: {r['clue']}\n    {r['result']}")
        if only:
            for e in r["log"].items:
                print("   ", json.dumps({k: v for k, v in e.items()
                                         if k not in ("request_id", "run_id")}, ensure_ascii=False))
    if not only:
        table()


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else None)
