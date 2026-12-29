"""24장: 릴리스 묶음을 만들고, 나쁜 변경을 관문에서 막아 봐요."""
import json
from unittest import mock

from evals.ci import score
from evals.run_eval import FILE
from garam import domain, fixtures, models
from garam.agent import run_agent
from garam.approval import ReservationService
from garam.context import demo_context
from garam.events import EventLog
from garam.models import ModelReply, ScriptedModel, propose
from garam.release import arm, canary_decision, changed, gate, manifest
from garam.services import PolicyService, StationService
from garam.tools import ToolExecutor, read_tools


def calls(model, question=fixtures.QUESTION):
    """섀도에서는 읽기 도구만 쥐여 줘요. 쓰기 도구는 거절하는 것이 아니라 아예 없어요."""
    ctx = demo_context()
    log = EventLog(ctx)
    run_agent(question, ctx, model,
              ToolExecutor(read_tools(StationService(), PolicyService()), log), log)
    done = {e["call_id"] for e in log.of("tool_succeeded")}
    return {(e["name"], e["args"], e["call_id"] in done) for e in log.of("tool_proposed")}


def new_model():
    """새 버전이 갑자기 예약까지 제안한다고 해 봐요."""
    return ScriptedModel(propose(
        ("c1", "find_station", {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2}),
        ("w1", "reserve_bikes", {"station_id": "S03", "bikes": 2})), lambda m: ModelReply("{}"))


def switch(key_for):
    """전환하는 순간, 같은 승인으로 온 재전송을 옛 버전과 새 버전이 하나씩 처리해요."""
    service = ReservationService()
    for release in ("r-old", "r-new"):
        service.reserve(key_for(release, "ap-1"), "user-a", "S03", 2)
    return len(service.ledger)


def main():
    v1 = manifest("Qwen/Qwen3-1.7B", "checkpoint-a", "code-1", FILE)
    v2 = manifest("Qwen/Qwen3-1.7B", "checkpoint-b", "code-1", FILE)
    print("[1] 릴리스 묶음\n" + json.dumps(v1, ensure_ascii=False, indent=2))
    print("바뀐 항목:", changed(v1, v2), "| 릴리스 번호도 바뀜:", v1["release"] != v2["release"])

    old = score()
    print("\n[2] 오프라인 관문")
    print("  그대로:", gate(old, score()))
    real = domain.is_fresh
    with mock.patch.object(domain, "is_fresh", lambda seen, now, limit=121: real(seen, now, limit)):
        print("  신선도 기준을 121초로 잘못 바꿈:", gate(old, score()))
    leaky = {**old, "E07": {"ok": False, "security": True}}
    print("  지역 유출 1건을 '알고 있음'으로 처리하려 함:", gate(old, leaky, accepted=["E07"]))

    print("\n[3] 카나리 배정: 5%에 들어온 사용자는 20%에서도 새 버전")
    users = [f"user-{i}" for i in range(1000)]
    five = {u for u in users if arm(u, 5, v2["release"]) == "canary"}
    twenty = {u for u in users if arm(u, 20, v2["release"]) == "canary"}
    print(f"  5%: {len(five)}명, 20%: {len(twenty)}명, 그대로 남은 사람: {len(five & twenty)}명")

    print("\n[4] 카나리 판정 (가상 집계)")
    stable = {"requests": 4000, "failed": 80, "p95_ms": 3000, "leaks": 0}
    for name, c in {
        "표본 부족": {"requests": 50, "failed": 3, "p95_ms": 3100, "leaks": 0},
        "실패율 상승": {"requests": 400, "failed": 24, "p95_ms": 3100, "leaks": 0},
        "정상": {"requests": 400, "failed": 9, "p95_ms": 3200, "leaks": 0},
        "유출 1건": {"requests": 10, "failed": 0, "p95_ms": 2000, "leaks": 1},
    }.items():
        print(f"  {name}: {canary_decision(stable, c)}")

    print("\n[5] 섀도: 같은 질문을 두 버전에 보내고 도구 제안만 비교")
    old_calls, new_calls = calls(models.happy_model()), calls(new_model())
    for mark, group in (("사라짐", old_calls - new_calls), ("새로 생김", new_calls - old_calls)):
        for name, _, ran in sorted(group):
            print(f"  {mark}: {name} (실행{'됨' if ran else ' 안 됨'})")

    print("\n[6] 전환 중 같은 승인이 두 버전에 한 번씩 도착")
    print(f"  키 = 승인 번호: 예약 {switch(lambda release, approval: approval)}건")
    print(f"  키 = 릴리스 번호 + 승인 번호: 예약 {switch(lambda release, approval: release + approval)}건")


if __name__ == "__main__":
    main()
