"""데이터를 가져오는 곳이에요. 지역 필터를 조회 안에서 먼저 적용해요."""
from . import domain, fixtures


class StationService:
    def __init__(self, rows=None, fail=False):
        self._rows = fixtures.load_stations() if rows is None else rows
        self.fail = fail
        self.calls = 0

    def list_for(self, region):
        """인증된 지역의 행만 돌려줘요. 다른 지역의 행은 여기서 끝나요."""
        self.calls += 1
        if self.fail:
            raise domain.Unavailable("재고 서버가 응답하지 않아요")
        return [r for r in self._rows if r["region"] == region]


class PolicyService:
    def __init__(self, rows=None, fail=False):
        self._rows = fixtures.load_policies() if rows is None else rows
        self.fail = fail
        self.calls = 0

    def find_valid(self, region, at):
        self.calls += 1
        if self.fail:
            raise domain.Unavailable("요금표를 읽을 수 없어요")
        return domain.valid_policy(self._rows, region, at)
