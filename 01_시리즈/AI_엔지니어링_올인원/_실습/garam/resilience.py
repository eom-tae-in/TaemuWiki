"""실패를 다루는 부품이에요. 시간, 대기, 난수를 밖에서 넣어 시험할 수 있게 했어요."""
import random
import threading
import time

from .approval import ResponseLost


class DeadlineExceeded(TimeoutError):
    pass


class Deadline:
    """요청 전체가 나눠 쓰는 남은 시간이에요. 단계마다 새로 시작하지 않아요."""

    def __init__(self, seconds, timer=time.monotonic):
        self._timer = timer
        self._end = timer() + seconds

    def left(self):
        return max(0.0, self._end - self._timer())

    def cap(self, wanted):
        """이번 호출에 줄 제한 시간이에요. 남은 시간을 넘지 않아요."""
        left = self.left()
        if left <= 0:
            raise DeadlineExceeded("요청의 시간 예산을 다 썼어요")
        return min(wanted, left)


def full_jitter(attempt, base=0.1, cap=2.0, rng=random):
    """0부터 지수적으로 커지는 상한 사이에서 무작위로 골라요."""
    return rng.uniform(0, min(cap, base * 2 ** attempt))


def retry(call, deadline, retryable, attempts=3, sleep=time.sleep, rng=random):
    """call(제한 시간)을 최대 attempts번 불러요. 읽기나 멱등한 호출에만 쓰세요."""
    for attempt in range(attempts):
        try:
            return call(deadline.cap(1.0))
        except Exception as e:
            wait = full_jitter(attempt, rng=rng)
            if attempt == attempts - 1 or not retryable(e) or wait >= deadline.left():
                raise
            sleep(wait)


class CircuitOpen(RuntimeError):
    pass


class CircuitBreaker:
    """연속 실패가 쌓이면 잠시 호출을 멈추고, 시간이 지나면 하나만 보내 봐요."""

    def __init__(self, threshold=3, reset_after=10.0, timer=time.monotonic):
        self.threshold, self.reset_after, self._timer = threshold, reset_after, timer
        self.failures, self._opened_at, self._probing = 0, None, False
        self._lock = threading.Lock()

    @property
    def state(self):
        if self._opened_at is None:
            return "closed"
        waited = self._timer() - self._opened_at
        return "half_open" if waited >= self.reset_after else "open"

    def call(self, fn):
        with self._lock:
            state = self.state
            if state == "open" or (state == "half_open" and self._probing):
                raise CircuitOpen("잠시 호출을 멈췄어요")
            self._probing = state == "half_open"
        try:
            value = fn()
        except Exception:
            with self._lock:
                self.failures += 1
                self._probing = False
                if state == "half_open" or self.failures >= self.threshold:
                    self._opened_at = self._timer()
            raise
        with self._lock:
            self.failures, self._opened_at, self._probing = 0, None, False
        return value


class Busy(RuntimeError):
    pass


class Bulkhead:
    """동시에 처리할 수와 기다릴 수를 정해요. 넘치면 바로 거절해요(역압)."""

    def __init__(self, running, waiting, wait_seconds=1.0):
        self._run = threading.Semaphore(running)
        self._all = threading.Semaphore(running + waiting)
        self._wait = wait_seconds

    def call(self, fn):
        if not self._all.acquire(blocking=False):
            raise Busy("대기 자리가 없어요")
        try:
            if not self._run.acquire(timeout=self._wait):
                raise Busy("기다리는 시간이 지났어요")
            try:
                return fn()
            finally:
                self._run.release()
        finally:
            self._all.release()


def reserve_safely(service, log, attempts=2):
    """응답이 사라진 쓰기를 확인하는 순서예요: 같은 키로 조회하고, 없을 때만 같은 키로 다시 보내요."""
    def send(key, user_id, station_id, bikes):
        for attempt in range(attempts):
            try:
                made = service.reserve(key, user_id, station_id, bikes)
                return {"state": "confirmed", **made}
            except ResponseLost:
                log.emit("write_unknown", idempotency_key=key, attempt=attempt + 1)
            try:
                made = service.status(key)
            except ResponseLost:
                return {"state": "unknown", "idempotency_key": key}
            if made:
                log.emit("write_reconciled", idempotency_key=key)
                return {"state": "confirmed", **made}
        return {"state": "not_reserved", "idempotency_key": key}
    return send
