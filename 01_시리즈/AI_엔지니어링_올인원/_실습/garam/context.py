"""요청 한 건을 따라다니는 신뢰할 수 있는 정보예요. 모델이 만들지 않아요."""
from dataclasses import dataclass, field
from datetime import datetime

from .fixtures import NOW


@dataclass(frozen=True)
class Principal:
    """로그인 과정에서 서버가 확인한 사용자예요."""
    user_id: str
    region: str
    can_reserve: bool = False


@dataclass
class FixedClock:
    """시험할 때 시간을 고정하거나 앞으로 돌려요."""
    now: datetime = NOW

    def __call__(self):
        return self.now


@dataclass(frozen=True)
class RequestContext:
    request_id: str
    run_id: str
    principal: Principal
    clock: FixedClock = field(default_factory=FixedClock)


def demo_context(region="CITY_A", now=NOW, can_reserve=False):
    return RequestContext("req-0001", "run-0001",
                          Principal("user-1", region, can_reserve), FixedClock(now))
