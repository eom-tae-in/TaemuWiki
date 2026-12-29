"""4장: Core와 Agent를 두 프로세스로 나눈 HTTP 서버예요. 표준 라이브러리만 써요.

python3 -m garam.http_api agent --port 8081
python3 -m garam.http_api core  --port 8080 --agent-url http://127.0.0.1:8081
"""
import argparse
import hmac
import json
import os
import signal
import threading
import time
import urllib.error
import urllib.request
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from .app import ask
from .context import FixedClock, Principal, RequestContext
from .models import happy_model
from .openai_compat import OpenAICompatModel

# 시험용 로그인 표예요. 실제로는 세션이나 서명된 토큰을 검증해요.
USERS = {"demo-a": Principal("user-1", "CITY_A"), "demo-b": Principal("user-2", "CITY_B")}
MAX_BODY = 4096


class Problem(Exception):
    """호출한 쪽에 돌려줄 오류예요. 안쪽 사정은 로그에만 남겨요."""

    def __init__(self, status, code, detail):
        super().__init__(detail)
        self.status, self.code, self.detail = status, code, detail


def internal_token():
    return os.environ.get("GARAM_INTERNAL_TOKEN", "local-only")


class Core:
    """사용자를 확인하고, 허용된 범위만 정해서 Agent에 넘겨요."""

    def __init__(self, agent_url, timeout=25.0):
        self.agent_url, self.timeout = agent_url.rstrip("/"), timeout

    def handle(self, path, headers, body, request_id):
        if path != "/questions":
            raise Problem(404, "not_found", "없는 경로예요")
        token = headers.get("Authorization", "").removeprefix("Bearer ")
        user = USERS.get(token)
        if user is None:
            raise Problem(401, "unauthenticated", "로그인이 필요해요")
        question = body.get("question")
        if not isinstance(question, str) or not 1 <= len(question) <= 500:
            raise Problem(400, "invalid_question", "question은 1~500자 문자열이어야 해요")
        out = self._agent({"question": question, "user_id": user.user_id,
                           "region": user.region}, request_id)
        return {"request_id": request_id, "sentence": out["sentence"], "outcome": out["outcome"],
                "station": out["station"], "fee": out["fee"], "evidence": out["evidence"]}

    def _agent(self, payload, request_id):
        req = urllib.request.Request(self.agent_url + "/runs", json.dumps(payload).encode(), {
            "Content-Type": "application/json", "X-Request-Id": request_id,
            "X-Internal-Token": internal_token()})
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            raise Problem(502, "agent_error", "답변 서비스가 요청을 처리하지 못했어요") from e
        except TimeoutError as e:
            raise Problem(504, "agent_timeout", "제한 시간 안에 답을 받지 못했어요") from e
        except OSError as e:
            raise Problem(503, "agent_unavailable", "답변 서비스에 연결할 수 없어요") from e


class Agent:
    """Core만 부를 수 있어요. 지역은 Core가 확인한 값을 그대로 써요."""

    def __init__(self, make_model=happy_model, delay=0.0):
        self.make_model, self.delay = make_model, delay

    def handle(self, path, headers, body, request_id):
        if path != "/runs":
            raise Problem(404, "not_found", "없는 경로예요")
        if not hmac.compare_digest(headers.get("X-Internal-Token", ""), internal_token()):
            raise Problem(403, "forbidden", "Core만 부를 수 있어요")
        time.sleep(self.delay)
        ctx = RequestContext(request_id, "run-" + uuid.uuid4().hex[:8],
                             Principal(body["user_id"], body["region"]), FixedClock())
        answer, sentence, log = ask(body["question"], "agent", self.make_model(), ctx=ctx,
                                    sink=lambda line: print(line, flush=True))
        return {"run_id": ctx.run_id, "sentence": sentence, "outcome": answer.outcome,
                "station": answer.station, "fee": answer.fee, "evidence": answer.evidence}


def serve(app, port=0, host="127.0.0.1"):
    state = {"ready": True}

    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, *args):
            pass

        def _send(self, status, body, kind="application/json", request_id=None):
            raw = json.dumps(body, ensure_ascii=False).encode()
            self.send_response(status)
            self.send_header("Content-Type", kind)
            self.send_header("Content-Length", str(len(raw)))
            if request_id:
                self.send_header("X-Request-Id", request_id)
            self.end_headers()
            self.wfile.write(raw)

        def do_GET(self):
            if self.path == "/health":
                self._send(200, {"status": "alive"})
            elif self.path == "/ready":
                self._send(200 if state["ready"] else 503, {"ready": state["ready"]})
            else:
                self._send(404, {"title": "not_found", "status": 404})

        def do_POST(self):
            request_id = self.headers.get("X-Request-Id") if isinstance(app, Agent) else None
            request_id = request_id or "req-" + uuid.uuid4().hex[:8]
            try:
                size = int(self.headers.get("Content-Length") or 0)
                if size > MAX_BODY:
                    self.close_connection = True  # 읽지 않은 본문이 남아 있어요
                    raise Problem(413, "too_large", "요청이 너무 커요")
                try:
                    body = json.loads(self.rfile.read(size))
                except ValueError:
                    body = None
                if not isinstance(body, dict):
                    raise Problem(400, "invalid_json", "JSON 객체가 필요해요")
                self._send(200, app.handle(self.path, self.headers, body, request_id),
                           request_id=request_id)
            except Problem as e:
                self._send(e.status, {"type": "about:blank", "title": e.code, "status": e.status,
                                      "detail": e.detail, "request_id": request_id},
                           "application/problem+json", request_id)
            except ConnectionError:  # 답을 다 만들었는데 부른 쪽이 이미 떠났어요
                self.close_connection = True
                print(json.dumps({"request_id": request_id, "event": "caller_gone"}), flush=True)
            except Exception as e:  # 예상하지 못한 오류의 내용은 밖으로 보내지 않아요
                print(json.dumps({"request_id": request_id, "event": "unexpected",
                                  "error": type(e).__name__}), flush=True)
                self._send(500, {"type": "about:blank", "title": "internal", "status": 500,
                                 "detail": "처리 중 오류가 났어요", "request_id": request_id},
                           "application/problem+json", request_id)

    server = ThreadingHTTPServer((host, port), Handler)
    server.daemon_threads = False
    server.state = state
    return server


def main():
    p = argparse.ArgumentParser()
    p.add_argument("role", choices=["core", "agent"])
    p.add_argument("--host", default="127.0.0.1")
    p.add_argument("--port", type=int, required=True)
    p.add_argument("--agent-url", default="http://127.0.0.1:8081")
    p.add_argument("--model-url", help="없으면 프로세스 안의 모의 모델을 써요")
    p.add_argument("--model", default="mock")
    p.add_argument("--drain-seconds", type=float, default=0)
    a = p.parse_args()
    if a.role == "core":
        app = Core(a.agent_url)
    elif a.model_url:
        app = Agent(lambda: OpenAICompatModel(a.model_url, a.model, timeout=20))
    else:
        app = Agent()
    server = serve(app, a.port, a.host)

    def drain(*_):
        server.state["ready"] = False
        threading.Timer(a.drain_seconds, server.shutdown).start()
    signal.signal(signal.SIGTERM, drain)
    print(f"{a.role} http://{a.host}:{a.port}", flush=True)
    server.serve_forever()
    server.server_close()


if __name__ == "__main__":
    main()
