"""20장: 재시도, 시간 예산, 차단기, 역압, 응답이 사라진 쓰기예요."""
import random
import threading
import unittest

from garam.approval import KeyReused, ReservationService, ResponseLost
from garam.resilience import (Bulkhead, Busy, CircuitBreaker, CircuitOpen, Deadline,
                              DeadlineExceeded, full_jitter, reserve_safely, retry)
from tests.test_11_approval import ARGS, World


class Clock:
    def __init__(self):
        self.t = 0.0

    def __call__(self):
        return self.t

    def sleep(self, s):
        self.t += s


class Retry(unittest.TestCase):
    def setUp(self):
        self.clock, self.calls = Clock(), 0

    def flaky(self, fail_times, error=ConnectionError):
        def call(timeout):
            self.calls += 1
            if self.calls <= fail_times:
                raise error
            return "ok"
        return call

    def go(self, call, seconds=10, **kw):
        return retry(call, Deadline(seconds, self.clock), lambda e: isinstance(e, ConnectionError),
                     sleep=self.clock.sleep, rng=random.Random(7), **kw)

    def test_recovers_then_gives_up(self):
        self.assertEqual((self.go(self.flaky(2)), self.calls), ("ok", 3))
        self.calls = 0
        with self.assertRaises(ConnectionError):
            self.go(self.flaky(9))
        self.assertEqual(self.calls, 3)

    def test_permanent_error_is_not_retried(self):
        with self.assertRaises(ValueError):
            self.go(self.flaky(9, ValueError))
        self.assertEqual(self.calls, 1)

    def test_deadline_is_shared(self):
        d = Deadline(3, self.clock)
        self.clock.t = 2.5
        self.assertEqual(d.cap(1.0), 0.5)
        self.clock.t = 3
        with self.assertRaises(DeadlineExceeded):
            d.cap(1.0)

    def test_jitter_stays_in_range(self):
        rng = random.Random(1)
        for attempt in range(8):
            self.assertTrue(0 <= full_jitter(attempt, rng=rng) <= min(2.0, 0.1 * 2 ** attempt))


class Breaker(unittest.TestCase):
    def test_opens_and_probes_once(self):
        clock = Clock()
        b = CircuitBreaker(3, 10, clock)

        def bad():
            raise ConnectionError
        for _ in range(3):
            with self.assertRaises(ConnectionError):
                b.call(bad)
        with self.assertRaises(CircuitOpen):
            b.call(lambda: "도달하면 안 돼요")
        clock.t = 10
        self.assertEqual(b.state, "half_open")
        self.assertEqual(b.call(lambda: "ok"), "ok")
        self.assertEqual(b.state, "closed")

    def test_overflow_is_rejected(self):
        gate, inside = threading.Event(), threading.Event()
        b = Bulkhead(running=1, waiting=0)
        t = threading.Thread(target=lambda: b.call(lambda: (inside.set(), gate.wait(5))))
        t.start()
        inside.wait(5)
        with self.assertRaises(Busy):
            b.call(lambda: None)
        gate.set()
        t.join()
        self.assertEqual(b.call(lambda: 1), 1)


class LostWrite(unittest.TestCase):
    def approved(self):
        w = World()
        w.call()
        w.approvals.decide(w.approvals.pending(w.ctx)[0].id, w.ctx, approve=True)
        key = w.approvals.key_for(w.ctx, "reserve_bikes", ARGS)
        send = reserve_safely(w.service, w.log)
        return w, lambda: send(key, "user-1", "S03", 2)

    def test_lost_after_commit_is_reconciled(self):
        w, send = self.approved()
        w.service.lose_next_response = True
        self.assertEqual(send()["state"], "confirmed")
        self.assertEqual((w.service.attempts, w.changes()), (1, 1))

    def test_lost_before_commit_is_resent_with_same_key(self):
        w, send = self.approved()
        w.service.fail_before_commit = True
        self.assertEqual(send()["state"], "confirmed")
        self.assertEqual((w.service.attempts, w.changes()), (2, 1))

    def test_unknown_stays_unknown(self):
        w, send = self.approved()
        w.service.lose_next_response = w.service.status_down = True
        out = send()
        self.assertEqual(out["state"], "unknown")  # 됐다고도 안 됐다고도 말하지 않아요
        w.service.status_down = False  # 나중에 같은 키로 확인해요
        self.assertEqual(w.service.status(out["idempotency_key"])["reservation_id"], "R001")

    def test_naive_retry_with_new_key_duplicates(self):
        w, _ = self.approved()
        w.service.lose_next_response = True
        with self.assertRaises(ResponseLost):
            w.service.reserve("key-1", "user-1", "S03", 2)
        w.service.reserve("key-2", "user-1", "S03", 2)
        self.assertEqual(w.changes(), 2)  # 이 결과가 우리가 피하려는 사고예요

    def test_same_key_with_other_content_is_refused(self):
        service = ReservationService()
        service.reserve("k", "user-1", "S03", 2)
        with self.assertRaises(KeyReused):
            service.reserve("k", "user-1", "S03", 1)
        self.assertEqual(len(service.ledger), 1)

    def test_cancel_twice_is_same_as_once(self):
        service = ReservationService()
        service.reserve("k", "user-1", "S03", 2)
        self.assertEqual(service.cancel("k"), service.cancel("k"))
        self.assertIsNone(service.cancel("없는 키"))


if __name__ == "__main__":
    unittest.main()
