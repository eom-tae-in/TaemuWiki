"""11장: 거절해야 하는 모든 경우에 실제 변경이 0건인지 확인해요."""
import json
import unittest
from datetime import timedelta

from garam import fixtures
from garam.agent import Limits, run_agent
from garam.approval import Approvals, ReservationService, reserve_tool
from garam.context import FixedClock, Principal, RequestContext, demo_context
from garam.events import EventLog
from garam.models import ModelReply, ScriptedModel, propose
from garam.services import PolicyService, StationService
from garam.tools import ToolCall, ToolExecutor, read_tools

ARGS = {"station_id": "S03", "bikes": 2}


class World:
    def __init__(self, can_reserve=True, rows=None):
        self.ctx = demo_context(can_reserve=can_reserve)
        self.log = EventLog(self.ctx)
        self.stations = StationService(rows)
        self.service = ReservationService()
        self.approvals = Approvals()
        self.ex = ToolExecutor(
            read_tools(self.stations, PolicyService())
            + [reserve_tool(self.stations, self.service, self.approvals)],
            self.log, self.approvals)

    def call(self, args=ARGS, ctx=None, name="reserve_bikes"):
        raw = args if isinstance(args, str) else json.dumps(args)
        return self.ex.execute(ctx or self.ctx, ToolCall("w1", name, raw))

    def changes(self):
        return len(self.service.ledger)


class Refusals(unittest.TestCase):
    def check(self, w, result, code):
        self.assertEqual(result.data.get("error"), code)
        self.assertEqual(w.changes(), 0)

    def test_unapproved_denied_forbidden(self):
        w = World()
        self.check(w, w.call(), "approval_required")
        w.approvals.decide(w.approvals.pending(w.ctx)[0].id, w.ctx, approve=False)
        self.check(w, w.call(), "approval_denied")
        w = World(can_reserve=False)
        self.check(w, w.call(), "forbidden")

    def test_bad_arguments_unknown_tool(self):
        w = World()
        self.check(w, w.call({"station_id": "S03", "bikes": 99}), "invalid_arguments")
        self.check(w, w.call('{"station_id":'), "invalid_json")
        self.check(w, w.call(name="reserve_all"), "unknown_tool")

    def test_approval_does_not_transfer(self):
        w = World()
        w.call()
        approval = w.approvals.pending(w.ctx)[0]
        other = RequestContext("r", "x", Principal("user-2", "CITY_A", True), FixedClock())
        self.assertFalse(w.approvals.decide(approval.id, other, approve=True))
        self.assertTrue(w.approvals.decide(approval.id, w.ctx, approve=True))
        self.check(w, w.call({"station_id": "S04", "bikes": 2}), "approval_required")  # 다른 인자
        self.check(w, w.call(ctx=other), "approval_required")  # 다른 사용자

    def test_expired_approval(self):
        w = World()
        w.call()
        w.approvals.decide(w.approvals.pending(w.ctx)[0].id, w.ctx, approve=True)
        w.ctx.clock.now = fixtures.NOW + timedelta(seconds=120)
        self.check(w, w.call(), "approval_required")

    def test_stock_changed_after_approval(self):
        rows = fixtures.load_stations()
        w = World(rows=rows)
        w.call()
        w.approvals.decide(w.approvals.pending(w.ctx)[0].id, w.ctx, approve=True)
        rows[2]["bikes"] = 1
        self.check(w, w.call(), "invalid_arguments")

    def test_call_limit_before_write(self):
        w = World()
        w.call()
        w.approvals.decide(w.approvals.pending(w.ctx)[0].id, w.ctx, approve=True)
        r = run_agent("예약", w.ctx, ScriptedModel(propose(("w1", "reserve_bikes", ARGS))),
                      w.ex, w.log, Limits(max_tool_calls=0))
        self.assertEqual((r.stop_reason, w.changes()), ("tool_calls", 0))


class Approved(unittest.TestCase):
    def test_wait_approve_resume_and_replay(self):
        w = World()
        model = ScriptedModel(propose(("w1", "reserve_bikes", ARGS)),
                              lambda m: ModelReply("{}"))
        r = run_agent("모의 예약해 줘", w.ctx, model, w.ex, w.log)
        self.assertEqual((r.stop_reason, w.changes()), ("approval", 0))
        approval = w.approvals.pending(w.ctx)[0]
        self.assertTrue(w.approvals.decide(approval.id, w.ctx, approve=True))
        r = run_agent("", w.ctx, model, w.ex, w.log, state=r.state)
        self.assertEqual((r.stop_reason, w.changes()), ("answered", 1))
        # 같은 승인 버튼과 같은 호출이 다시 와도 예약은 하나예요.
        self.assertTrue(w.approvals.decide(approval.id, w.ctx, approve=True))
        again = w.call()
        self.assertEqual(again.data["reservation_id"], "R001")
        self.assertEqual(w.changes(), 1)


if __name__ == "__main__":
    unittest.main()
