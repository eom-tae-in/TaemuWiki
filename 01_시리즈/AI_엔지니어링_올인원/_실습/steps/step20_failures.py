"""20장: 읽기 실패, 겹친 재시도, 응답이 사라진 쓰기를 가짜 시계로 되풀이해 봐요."""
import random

from garam.approval import ReservationService, ResponseLost
from garam.context import demo_context
from garam.events import EventLog
from garam.resilience import Deadline, retry, reserve_safely


class Clock:
    def __init__(self):
        self.t = 0.0

    def __call__(self):
        return self.t

    def sleep(self, seconds):
        self.t += seconds


def read_with_retry(failures, budget):
    """읽기가 failures번 실패해요. 실패 한 번에 0.8초가 걸린다고 쳐요."""
    clock, calls = Clock(), []

    def call(timeout):
        calls.append((round(clock.t, 2), round(timeout, 2)))
        if len(calls) <= failures:
            clock.t += min(0.8, timeout)
            raise ConnectionError
        clock.t += 0.1
        return "재고"

    try:
        out = retry(call, Deadline(budget, clock), lambda e: isinstance(e, ConnectionError),
                    sleep=clock.sleep, rng=random.Random(3))
    except (ConnectionError, TimeoutError) as e:
        out = type(e).__name__
    return out, calls, round(clock.t, 2)


def lost_write(title, prepare, key_per_try=False):
    """예약 요청을 보냈는데 응답이 오지 않는 세 경우예요."""
    service, log = ReservationService(), EventLog(demo_context(can_reserve=True))
    prepare(service)
    if key_per_try:  # 잘못된 방법: 시도할 때마다 새 키를 만들어요
        for n in (1, 2):
            try:
                out = {"state": "confirmed", **service.reserve(f"try-{n}", "user-1", "S03", 2)}
                break
            except ResponseLost:
                continue
    else:
        out = reserve_safely(service, log)("ap-1", "user-1", "S03", 2)
    print(f"  {out['state']:<9} | 전송 {service.attempts}회 | 예약 {len(service.ledger)}건 | {title}")


if __name__ == "__main__":
    print("[1] 읽기: (보낸 시각, 이번에 준 제한 시간)")
    for failures, budget in ((1, 5.0), (9, 5.0), (9, 1.0)):
        out, calls, took = read_with_retry(failures, budget)
        print(f"  예산 {budget}초, 실패 {failures}번: {out}, {took}초, {calls}")

    print("[2] 층마다 3번씩 부르면 맨 아래가 받는 요청")
    for layers in (1, 2, 3):
        print(f"  {layers}층: {3 ** layers}번")

    print("[3] 승인한 예약의 응답이 사라짐")
    lost_write("처리되고 응답만 유실", lambda s: setattr(s, "lose_next_response", True))
    lost_write("처리되기 전에 끊김", lambda s: setattr(s, "fail_before_commit", True))

    def both(s):
        s.lose_next_response = s.status_down = True
    lost_write("응답 유실, 조회도 실패", both)
    lost_write("잘못된 방법: 새 키로 다시", lambda s: setattr(s, "lose_next_response", True), True)
