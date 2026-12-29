"""16~19장: 모의 서버의 계약과, 교체한 모델 어댑터가 같은 정답을 내는지 봐요."""
import json
import threading
import unittest
import urllib.error
import urllib.request

from garam.agent import run_agent
from garam.app import ask, build
from garam.openai_compat import ModelServerError, OpenAICompatModel
from steps.load_test import measure, percentile
from steps.mock_openai_server import serve
from steps.step17_kv_memory import MIB, kv_bytes


class Server(unittest.TestCase):
    def start(self, **kw):
        s = serve(prefill_ms=1, token_ms=0, **kw)
        t = threading.Thread(target=s.serve_forever, daemon=True)
        t.start()
        self.addCleanup(lambda: (s.shutdown(), s.server_close(), t.join()))
        self.state = s.RequestHandlerClass.state
        self.root = f"http://127.0.0.1:{s.server_address[1]}"
        return OpenAICompatModel(self.root + "/v1", "mock", timeout=5)

    def get(self, path):
        try:
            with urllib.request.urlopen(self.root + path) as r:
                return r.status
        except urllib.error.HTTPError as e:
            e.close()
            return e.code

    def test_adapter_replaces_scripted_model(self):
        a, text, log = ask(path="agent", model=self.start())
        self.assertEqual((a.station["station_id"], a.fee["extra_fee_per_person_krw"]), ("S03", 400))
        self.assertEqual(len(log.of("model_replied")), 2)

    def test_streaming(self):
        m = self.start()
        pieces = list(m.stream_text([{"role": "user", "content": "안녕"}]))
        self.assertGreater(len(pieces), 1)
        self.assertTrue("".join(pieces).startswith("모의 답변"))

    def test_not_ready_becomes_a_partial_answer(self):
        m = self.start(load_seconds=60)
        self.assertEqual((self.get("/health"), self.get("/ready")), (200, 503))
        with self.assertRaises(ModelServerError) as e:
            m.complete([{"role": "user", "content": "x"}])
        self.assertTrue(e.exception.retryable)
        ctx, log, ex = build()
        r = run_agent("질문", ctx, m, ex, log)
        self.assertEqual((r.stop_reason, r.answer.outcome), ("model_error", "failed"))

    def test_draining_server_is_not_ready(self):
        self.start()
        self.assertEqual(self.get("/ready"), 200)
        self.state.draining = True
        self.assertEqual((self.get("/health"), self.get("/ready")), (200, 503))

    def test_load_report(self):
        self.start()
        row = measure(self.root + "/v1", "mock", 4, 8, 8)
        self.assertEqual((row["failed"], row["requests"]), (0, 8))
        self.assertLessEqual(row["ttft_p50"], row["e2e_p95"])


class Numbers(unittest.TestCase):
    def test_kv(self):
        self.assertEqual(kv_bytes(32, 8, 128, 4096), 512 * MIB)
        self.assertEqual(kv_bytes(28, 8, 128, 1), 114_688)

    def test_percentile(self):
        self.assertEqual([percentile(range(1, 101), p) for p in (50, 95, 99)], [50, 95, 99])
        self.assertEqual(percentile([7], 95), 7)


if __name__ == "__main__":
    unittest.main()
