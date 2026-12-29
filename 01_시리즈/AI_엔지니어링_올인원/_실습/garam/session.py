"""대화 기억과 실행 상태를 SQLite에 저장해요. 둘은 수명과 쓰임이 달라요."""
import json
import re
import sqlite3

from . import domain
from .agent import RunState, run_agent
from .answer import Answer
from .tools import ToolResult


class Store:
    def __init__(self, path=":memory:"):
        self.db = sqlite3.connect(path)
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS runs(
              run_id TEXT PRIMARY KEY, user_id TEXT NOT NULL,
              question TEXT NOT NULL, state TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS memory(
              session_id TEXT PRIMARY KEY, user_id TEXT NOT NULL, facts TEXT NOT NULL);
        """)

    # 실행 상태: 중단된 요청을 이어 가려고 저장해요.
    def save_run(self, ctx, question, state):
        body = json.dumps({"messages": state.messages, "seen": state.seen,
                           "model_calls": state.model_calls,
                           "results": [vars(r) for r in state.results]}, ensure_ascii=False)
        with self.db:
            self.db.execute("INSERT OR REPLACE INTO runs VALUES(?,?,?,?)",
                            (ctx.run_id, ctx.principal.user_id, question, body))

    def load_run(self, ctx):
        row = self.db.execute("SELECT question, state FROM runs WHERE run_id=? AND user_id=?",
                              (ctx.run_id, ctx.principal.user_id)).fetchone()
        if row is None:
            return None
        s = json.loads(row[1])
        return row[0], RunState(s["messages"], [ToolResult(**r) for r in s["results"]],
                                s["seen"], s["model_calls"])

    def delete_run(self, run_id):
        with self.db:
            self.db.execute("DELETE FROM runs WHERE run_id=?", (run_id,))

    # 대화 기억: 다음 질문의 '거기'를 풀려고 저장해요. 재고 수는 넣지 않아요.
    def remember(self, session_id, ctx, answer):
        facts = {"station_id": answer.station.get("station_id"),
                 "station_name": answer.station.get("station_name"),
                 "pass_minutes": answer.fee.get("pass_minutes"),
                 "ride_minutes": answer.fee.get("ride_minutes")}
        with self.db:
            self.db.execute("INSERT OR REPLACE INTO memory VALUES(?,?,?)",
                            (session_id, ctx.principal.user_id, json.dumps(facts)))

    def recall(self, session_id, ctx):
        row = self.db.execute("SELECT facts FROM memory WHERE session_id=? AND user_id=?",
                              (session_id, ctx.principal.user_id)).fetchone()
        return json.loads(row[0]) if row else {}


def drop_stale(state, now):
    """다시 시작할 때 오래된 재고 결과를 버려요. 그러면 같은 호출이 다시 실행돼요."""
    keep, dropped = [], []
    for r in state.results:
        seen = r.data.get("observed_at")
        (keep if seen is None or domain.is_fresh(seen, now) else dropped).append(r)
    gone = {r.call_id for r in dropped}
    state.results = keep
    state.messages = [m for m in state.messages if m.get("tool_call_id") not in gone]
    return [r.call_id for r in dropped]


def run_saved(question, ctx, model, executor, log, store, **kw):
    """저장된 실행이 있으면 이어서, 없으면 처음부터 해요."""
    state, saved = None, store.load_run(ctx)
    if saved:
        question, state = saved
        dropped = drop_stale(state, ctx.clock())
        log.emit("run_resumed", model_calls=state.model_calls,
                 kept=[r.call_id for r in state.results], dropped=dropped)
    result = run_agent(question, ctx, model, executor, log, state=state,
                       checkpoint=lambda s: store.save_run(ctx, question, s), **kw)
    if result.stop_reason != "approval":
        store.delete_run(ctx.run_id)
    return result


_COUNT = {"한": 1, "두": 2, "세": 3, "네": 4}


def answer_followup(text, session_id, ctx, store, stations, policies, log):
    """'거기서 한 대만 빌리면?'처럼 앞 답을 가리키는 질문이에요."""
    facts = store.recall(session_id, ctx)
    count = re.search(r"(\d+|한|두|세|네)\s*대(?!여)", text)
    if "거기" not in text or not facts.get("station_id") or not count:
        return None
    n = count.group(1)
    need = _COUNT.get(n) or int(n)
    log.emit("memory_used", **facts)
    a = Answer()
    try:  # 재고는 언제나 다시 조회해요
        rows = [r for r in stations.list_for(ctx.principal.region)
                if r["id"] == facts["station_id"]]
        best = domain.pick_station(rows, ctx.clock(), 10**6, need)
        fresh = rows and domain.is_fresh(rows[0]["observed_at"], ctx.clock())
        a.station_status = "found" if best else "no_match" if fresh else "unavailable"
        if best:
            a.station = {"station_id": best["id"], "station_name": best["name"],
                         "walk_m": best["walk_m"], "bikes": best["bikes"],
                         "observed_at": best["observed_at"]}
    except domain.Unavailable:
        a.station_status = "unavailable"
    try:  # 정책도 지금 유효한 것으로 다시 확인해요
        p = policies.find_valid(ctx.principal.region, ctx.clock())
        if p is None or p["pass_minutes"] != facts["pass_minutes"]:
            raise domain.Unavailable
        _, fee = domain.overage_fee(facts["ride_minutes"], p["pass_minutes"],
                                    p["unit_minutes"], p["unit_fee_krw"])
        a.fee_status = "ok"
        a.fee = {"policy_id": p["id"], "ride_minutes": facts["ride_minutes"],
                 "pass_minutes": p["pass_minutes"], "extra_fee_per_person_krw": fee}
        a.evidence.append(p["id"])
    except domain.Unavailable:
        a.fee_status = "unavailable"
    log.emit("answer_checked", outcome=a.outcome, evidence=a.evidence)
    return a
