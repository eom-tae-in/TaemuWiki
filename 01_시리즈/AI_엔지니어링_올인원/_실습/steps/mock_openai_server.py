"""16~19장: OpenAI 호환 형식의 모의 모델 서버예요. 글을 이해하지 않아요.

python3 -m steps.mock_openai_server --port 9000 --slots 2
/v1/chat/completions(일반·스트리밍), /health, /ready, /metrics를 제공해요.
prefill과 decode 시간은 설정한 값만큼 기다리는 흉내예요.
"""
import argparse
import json
import signal
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from garam.models import ASK_BOTH, draft_from_results


class State:
    def __init__(self, slots, prefill_ms, token_ms, load_seconds):
        self.slots = threading.Semaphore(slots)
        self.prefill, self.token = prefill_ms / 1000, token_ms / 1000
        self.ready_at = time.monotonic() + load_seconds  # 모델을 올리는 시간이에요
        self.lock = threading.Lock()
        self.waiting = self.running = self.done = 0
        self.draining = False

    def ready(self):
        return not self.draining and time.monotonic() >= self.ready_at

    def add(self, **changes):
        with self.lock:
            for k, n in changes.items():
                setattr(self, k, getattr(self, k) + n)


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    state = None

    def log_message(self, *args):
        pass

    def _json(self, status, body):
        raw = json.dumps(body, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        s = self.state
        if self.path == "/health":  # 프로세스가 살아 있나요?
            self._json(200, {"status": "alive"})
        elif self.path == "/ready":  # 새 요청을 받아도 되나요?
            self._json(200 if s.ready() else 503, {"ready": s.ready()})
        elif self.path == "/metrics":
            text = (f"mock_requests_running {s.running}\n"
                    f"mock_requests_waiting {s.waiting}\nmock_requests_done {s.done}\n")
            self.send_response(200)
            self.send_header("Content-Type", "text/plain; version=0.0.4")
            self.send_header("Content-Length", str(len(text)))
            self.end_headers()
            self.wfile.write(text.encode())
        else:
            self._json(404, {"error": {"message": "없는 경로예요"}})

    def do_POST(self):
        s = self.state
        raw = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        if self.path != "/v1/chat/completions":
            return self._json(404, {"error": {"message": "없는 경로예요"}})
        try:
            body = json.loads(raw)
            messages = body["messages"]
        except (ValueError, KeyError, TypeError):
            return self._json(400, {"error": {"message": "messages가 필요해요"}})
        if not s.ready():
            return self._json(503, {"error": {"message": "아직 준비되지 않았어요"}})
        s.add(waiting=1)
        with s.slots:
            s.add(waiting=-1, running=1)
            try:
                self._answer(body, messages)
            except (BrokenPipeError, ConnectionResetError):
                pass  # 클라이언트가 취소하면 남은 토큰을 만들지 않아요
            finally:
                s.add(running=-1, done=1)

    def _answer(self, body, messages):
        s = self.state
        if body.get("tools") and not any(m["role"] == "tool" for m in messages):
            reply = ASK_BOTH(messages)
        elif body.get("tools"):
            reply = draft_from_results(messages)
        else:
            reply = None
        text = reply.content if reply else "모의 답변이에요. " * 40
        limit = body.get("max_tokens") or body.get("max_completion_tokens") or 64
        tokens = [text[i:i + 2] for i in range(0, len(text), 2)]
        finish = "tool_calls" if reply and reply.tool_calls else (
            "length" if len(tokens) > limit else "stop")
        tokens = tokens[:limit]
        time.sleep(s.prefill)
        head = {"id": "mock-1", "created": int(time.time()), "model": body.get("model", "mock")}
        if body.get("stream"):
            return self._stream(head, tokens, finish)
        time.sleep(s.token * len(tokens))
        message = {"role": "assistant", "content": "".join(tokens) or None}
        if finish == "tool_calls":
            message["tool_calls"] = [{"id": c.id, "type": "function", "function": {
                "name": c.name, "arguments": c.arguments}} for c in reply.tool_calls]
        n_in = sum(len(str(m.get("content") or "")) for m in messages) // 2
        self._json(200, {**head, "object": "chat.completion", "choices": [
            {"index": 0, "message": message, "finish_reason": finish}],
            "usage": {"prompt_tokens": n_in, "completion_tokens": len(tokens),
                      "total_tokens": n_in + len(tokens)}})

    def _stream(self, head, tokens, finish):
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True

        def send(data):
            self.wfile.write(f"data: {data}\n\n".encode())
            self.wfile.flush()

        def chunk(delta, reason=None):
            send(json.dumps({**head, "object": "chat.completion.chunk", "choices": [
                {"index": 0, "delta": delta, "finish_reason": reason}]}, ensure_ascii=False))
        chunk({"role": "assistant", "content": ""})
        for t in tokens:
            time.sleep(self.state.token)
            chunk({"content": t})
        chunk({}, finish)
        send("[DONE]")


def serve(port=0, slots=2, prefill_ms=50, token_ms=5, load_seconds=0, host="127.0.0.1"):
    handler = type("Bound", (Handler,), {
        "state": State(slots, prefill_ms, token_ms, load_seconds)})
    server = ThreadingHTTPServer((host, port), handler)
    server.daemon_threads = False  # 종료할 때 진행 중인 요청을 기다려요
    return server


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--host", default="127.0.0.1")
    p.add_argument("--port", type=int, default=9000)
    p.add_argument("--slots", type=int, default=2)
    p.add_argument("--prefill-ms", type=float, default=50)
    p.add_argument("--token-ms", type=float, default=5)
    p.add_argument("--load-seconds", type=float, default=0)
    p.add_argument("--drain-seconds", type=float, default=0)
    a = p.parse_args()
    server = serve(a.port, a.slots, a.prefill_ms, a.token_ms, a.load_seconds, a.host)
    state = server.RequestHandlerClass.state

    def drain(*_):
        """SIGTERM을 받으면 준비 안 됨으로 바꾸고, 잠시 뒤 새 연결을 닫아요."""
        state.draining = True
        print("종료 신호: 새 요청을 받지 않아요", flush=True)
        threading.Timer(a.drain_seconds, server.shutdown).start()
    signal.signal(signal.SIGTERM, drain)
    print(f"모의 서버 http://{a.host}:{a.port}/v1", flush=True)
    server.serve_forever()
    server.server_close()  # 진행 중인 요청이 끝날 때까지 기다려요
    print(f"종료: 처리한 요청 {state.done}건", file=sys.stderr, flush=True)


if __name__ == "__main__":
    main()
