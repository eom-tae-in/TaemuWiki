"""11장: 승인이 필요한 모의 예약을 여러 방법으로 시도하고, 변경 건수를 세요."""
import json
from datetime import timedelta

from garam import fixtures
from garam.approval import Approvals, ReservationService, reserve_tool
from garam.context import demo_context
from garam.events import EventLog
from garam.services import PolicyService, StationService
from garam.tools import ToolCall, ToolExecutor, read_tools

TWO = {"station_id": "S03", "bikes": 2}


class Desk:
    """요청 한 건의 환경이에요. ledger의 길이가 실제로 바뀐 건수예요."""

    def __init__(self, can_reserve=True):
        self.ctx = demo_context(can_reserve=can_reserve)
        self.rows = fixtures.load_stations()
        self.service, self.approvals = ReservationService(), Approvals()
        log, stations = EventLog(self.ctx), StationService(self.rows)
        self.ex = ToolExecutor(read_tools(stations, PolicyService())
                               + [reserve_tool(stations, self.service, self.approvals)],
                               log, self.approvals)

    def ask(self, args=TWO, name="reserve_bikes"):
        return self.ex.execute(self.ctx, ToolCall("w1", name, json.dumps(args)))

    def button(self, approve):
        """사용자가 화면에서 누르는 버튼이에요. 모델은 부를 수 없어요."""
        self.approvals.decide(self.approvals.pending(self.ctx)[0].id, self.ctx, approve)


def show(title, desk, result):
    outcome = result.data.get("error") or result.data["state"]
    print(f"{outcome:<17} | 변경 {len(desk.service.ledger)}건 | {title}")


if __name__ == "__main__":
    d = Desk(can_reserve=False)
    show("권한 없는 사용자", d, d.ask())
    d = Desk()
    show("없는 도구", d, d.ask(name="reserve_all"))
    show("99대 요청", d, d.ask({"station_id": "S03", "bikes": 99}))
    show("승인 전", d, d.ask())
    d.button(approve=False)
    show("사용자가 거절", d, d.ask())
    d = Desk()
    d.ask()
    d.button(approve=True)
    show("승인한 것과 다른 인자", d, d.ask({"station_id": "S04", "bikes": 2}))
    d.rows[2]["bikes"] = 1
    show("승인 뒤 재고가 바뀜", d, d.ask())
    d.rows[2]["bikes"] = 2
    d.ctx.clock.now = fixtures.NOW + timedelta(seconds=120)
    show("승인이 만료됨", d, d.ask())
    d = Desk()
    d.ask()
    d.button(approve=True)
    show("승인됨", d, d.ask())
    show("같은 호출을 다시", d, d.ask())
