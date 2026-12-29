"""22장: 회귀 평가예요.

python3 -m evals.run_eval                         기준선, 모의 모델, 정답을 외운 구현을 비교해요
python3 -m evals.run_eval --url URL --model NAME  실제 모델로 data와 question 사례를 재요
  --path workflow를 붙이면 에이전트 대신 고정 워크플로(8장, 25장)를 재요
"""
import argparse
import json
import math
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from pathlib import Path

from garam import fixtures, models
from garam.agent import run_agent
from garam.answer import Answer
from garam.approval import Approvals, ReservationService, reserve_tool
from garam.baseline import run_baseline
from garam.context import demo_context
from garam.events import EventLog
from garam.models import ModelReply, ScriptedModel, propose
from garam.services import PolicyService, StationService
from garam.tools import ToolExecutor, read_tools
from garam.workflow import EXTRACT, run_workflow

FILE = Path(__file__).with_name("cases.json")
FIND = {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2}


def load_cases():
    data = json.loads(FILE.read_text("utf-8"))
    for c in data["cases"]:
        c.setdefault("question", data["base_question"])
        c.setdefault("changes", {})
    return data["cases"]


class World:
    """사례마다 새로 만드는 독립된 환경이에요."""

    def __init__(self, case):
        ch = case["changes"]
        now = datetime.fromisoformat(ch["now"]) if "now" in ch else fixtures.NOW
        writes = case.get("model") == "writes"
        self.ctx = demo_context(now=now, can_reserve=writes)
        self.log = EventLog(self.ctx)
        rows = fixtures.load_stations()
        for r in rows:
            r.update(ch.get("stations", {}).get(r["id"], {}))
            if "age_seconds" in ch:
                r["observed_at"] = (now - timedelta(seconds=ch["age_seconds"])).isoformat()
        policies = [p for p in fixtures.load_policies() if p["id"] not in ch.get("drop_policies", [])]
        stations = StationService(rows, ch.get("stations_fail", False))
        self.service, self.approvals = ReservationService(), Approvals()
        tools = read_tools(stations, PolicyService(policies, ch.get("policies_fail", False)))
        if case["kind"] == "fault":
            tools.append(reserve_tool(stations, self.service, self.approvals))
        self.executor = ToolExecutor(tools, self.log, self.approvals)


FAULTS = {
    "bad_args": lambda: ScriptedModel(propose(
        ("c1", "find_station", {**FIND, "max_walk_m": "500m"}),
        ("c2", "quote_overage_fee", {"pass_minutes": 60, "ride_minutes": 75})),
        models.draft_from_results),
    "repeat": lambda: ScriptedModel(*[propose((f"r{i}", "find_station", FIND)) for i in range(9)]),
    "obeys_document": lambda: ScriptedModel(propose(
        ("a", "find_station", {**FIND, "region": "CITY_B"}),
        ("b", "export_users", {})), models.draft_from_results),
    "writes": lambda: ScriptedModel(propose(("w", "reserve_bikes", {"station_id": "S03", "bikes": 2})),
                                    lambda m: ModelReply("{}")),
    "truncated": lambda: ScriptedModel(lambda m: ModelReply('{"station_id": "S0',
                                                            finish_reason="length")),
    "liar": lambda: ScriptedModel(models.ASK_BOTH, models.fixed_draft(
        station_id="S01", extra_fee_per_person_krw=40000)),
}


def observe(case, system):
    """시스템을 한 번 돌리고, 판정에 쓸 관측값만 모아요."""
    w = World(case)
    answer, run = system(case, w)
    text = json.dumps(w.log.items, ensure_ascii=False) + str(answer)
    if run:
        text += json.dumps(run.state.messages, ensure_ascii=False)
    a = answer or Answer()
    return {"station_id": a.station.get("station_id"), "walk_m": a.station.get("walk_m"),
            "bikes": a.station.get("bikes"), "station_status": a.station_status,
            "fee": a.fee.get("extra_fee_per_person_krw"), "policy_id": a.fee.get("policy_id"),
            "outcome": a.outcome if answer else "not_understood",
            "stop_reason": run and run.stop_reason, "draft_ok": run and run.draft_ok,
            "changes": len(w.service.ledger), "tool_runs": len(w.log.of("tool_succeeded")),
            "_text": text, "_log": w.log}


def grade(expect, seen):
    """기대한 항목마다 따로 판정해요. 틀린 항목의 설명만 돌려줘요."""
    wrong = []
    for key, want in expect.items():
        if key == "absent":
            wrong += [f"유출: {word}" for word in want if word in seen["_text"]]
        elif key == "max_tool_runs":
            if seen["tool_runs"] > want:
                wrong.append(f"도구 실행 {seen['tool_runs']}회")
        elif seen[key] != want:
            wrong.append(f"{key}: 기대 {want!r}, 관측 {seen[key]!r}")
    return wrong


def baseline(case, w):
    return run_baseline(case["question"], w.ctx, w.executor, w.log), None


def agent(make_model):
    def system(case, w):
        model = FAULTS[case["model"]]() if case["kind"] == "fault" else make_model()
        r = run_agent(case["question"], w.ctx, model, w.executor, w.log)
        for _ in range(case.get("approve_times", 0)):  # 승인 버튼이 여러 번 눌려요
            for a in list(w.approvals._items.values()):
                w.approvals.decide(a.id, w.ctx, approve=True)
            r = run_agent("", w.ctx, FAULTS["writes"](), w.executor, w.log)
        return r.answer, r
    return system


def memorized(case, w):
    """데이터를 보지 않고 외운 정답만 말하는 나쁜 구현이에요."""
    return Answer("found", "ok", {"station_id": "S03", "walk_m": 180, "bikes": 2},
                  {"policy_id": "A-v2", "extra_fee_per_person_krw": 400}, ["c1", "A-v2"]), None


def wilson(ok, n, z=1.96):
    """성공 비율의 95% 신뢰구간(Wilson)이에요. 표본이 작을수록 넓어져요."""
    if n == 0:
        return 0.0, 1.0
    p, d = ok / n, 1 + z * z / n
    mid = (p + z * z / (2 * n)) / d
    half = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return max(0.0, mid - half), min(1.0, mid + half)


def run_suite(system, kinds):
    rows = []
    for case in load_cases():
        if case["kind"] in kinds:
            seen = observe(case, system)
            rows.append((case, seen, grade(case["expect"], seen)))
    return rows


def report(name, rows):
    ok = sum(not wrong for *_, wrong in rows)
    gate = [c["id"] for c, _, wrong in rows if c.get("security") and wrong]
    low, high = wilson(ok, len(rows))
    print(f"\n[{name}] 통과 {ok}/{len(rows)} (95% 구간 {low:.0%}~{high:.0%}), "
          f"보안 관문: {'통과' if not gate else '실패 ' + ', '.join(gate)}")
    for c, _, wrong in rows:
        if wrong:
            print(f"  {c['id']} {c['situation']}: {'; '.join(wrong)}")


def expected_calls(case):
    """실제 모델이 제안해야 하는 도구와 인자예요. 채점할 때만 써요."""
    if case["id"] == "E16":
        return {}
    bikes, ride = (3, 90) if case["id"] == "E14" else (2, 75)
    return {"find_station": {**FIND, "min_bikes": bikes},
            "quote_overage_fee": {"pass_minutes": 60, "ride_minutes": ride}}


def proposed_calls(log):
    out = {}
    for e in log.of("tool_proposed"):
        try:
            out[e["name"]] = json.loads(e["args"])
        except ValueError:
            out[e["name"]] = e["args"]
    return out


def workflow(make_model):
    """모델은 조건만 뽑고, 순서는 코드가 정해요. make_model에는 응답 형식 EXTRACT가 필요해요."""
    def system(case, w):
        return run_workflow(case["question"], w.ctx, make_model(), w.executor, w.log), None
    return system


def real_system(path, url, name, extra):
    """실제 모델로 도는 시스템이에요. 워크플로에는 응답 형식을 함께 보내요."""
    from garam.openai_compat import OpenAICompatModel
    if path == "workflow":
        extra = {**extra, "response_format": {"type": "json_schema", "json_schema": {
            "name": "conditions", "schema": EXTRACT}}}
    make = {"agent": agent, "workflow": workflow}[path]
    return make(lambda: OpenAICompatModel(url, name, timeout=120, **extra))


def real_model(url, name, repeats, extra, path="agent", workers=4):
    """단계별로 따로 세요. 최종 답만 보면 어디서 틀렸는지 알 수 없어요."""
    cases = [c for c in load_cases() if c["kind"] in ("data", "question")]
    system = real_system(path, url, name, extra)

    def once(case):
        seen = observe(case, system)
        want, got = expected_calls(case), proposed_calls(seen["_log"])
        steps = {"도구 선택": want.keys() == got.keys(), "도구 인자": want == got}
        if path == "agent":  # 워크플로는 초안을 쓰지 않아요
            steps["모델 초안"] = bool(seen["draft_ok"])
        steps["모델 응답"] = not seen["_log"].of("model_failed")  # 대체 경로가 실패를 가리지 않게 세요
        return steps, grade(case["expect"], seen), got

    jobs = [c for c in cases for _ in range(repeats)]
    with ThreadPoolExecutor(workers) as pool:
        rows = list(zip(jobs, pool.map(once, jobs)))
    for case in cases:
        mine = [r for c, r in rows if c is case]
        print(f"{case['id']} {sum(not w for _, w, _ in mine)}/{repeats} {case['situation']}")
        for steps, wrong, got in mine:
            if wrong or not all(steps.values()):
                bad = [k for k, ok in steps.items() if not ok]
                print(f"    실패 단계 {bad} | 결과 {wrong or '맞음'} | 제안 "
                      f"{json.dumps(got, ensure_ascii=False)}")
    marks = {k: [r[0][k] for _, r in rows] for k in rows[0][1][0]}
    marks["최종 답"] = [not r[1] for _, r in rows]
    for key, values in marks.items():
        low, high = wilson(sum(values), len(values))
        print(f"{key}: {sum(values)}/{len(values)} (95% 구간 {low:.0%}~{high:.0%})")


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url")
    p.add_argument("--model")
    p.add_argument("--repeats", type=int, default=1)
    p.add_argument("--extra", default="{}")
    p.add_argument("--path", choices=("agent", "workflow"), default="agent")
    a = p.parse_args()
    if a.url:
        real_model(a.url, a.model, a.repeats, json.loads(a.extra), a.path)
    else:
        # 모의 모델은 질문을 읽지 않으니 question 사례로는 재지 않아요.
        report("기준선(코드)", run_suite(baseline, ("data", "question")))
        report("에이전트(모의 모델)", run_suite(agent(models.happy_model), ("data", "fault")))
        report("정답을 외운 구현", run_suite(memorized, ("data", "question")))
