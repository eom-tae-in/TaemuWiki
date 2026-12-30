"""컴퓨터 한 대에서 도는 작은 서버.  serve.py app-a 8080 80>10.0.10.87:8080
숫자만 있으면 스스로 답하고, 화살표가 있으면 그 주소로 넘겨요(여럿이면 쉼표로 잇고 번갈아 골라요)."""
import http.client, itertools, json, os, socket, socketserver, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

NAME = sys.argv[1]


def handler(targets):
    turn = itertools.cycle(targets or [None])

    class H(BaseHTTPRequestHandler):
        protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", -1, True      # 머리와 본문을 한 번에 보내요

        def do_GET(self):
            client, code = self.client_address[0], 200
            self.rfile.read(int(self.headers.get("Content-Length") or 0))
            seen = self.headers.get("X-Forwarded-For")
            if targets:
                for _ in targets:                      # 안 되면 다음 대상으로 넘겨요
                    host, port = next(turn).split(":")
                    try:
                        c = http.client.HTTPConnection(host, int(port), timeout=1)
                        c.request("GET", self.path, headers={"X-Forwarded-For": f"{seen}, {client}" if seen else client})
                        r = c.getresponse(); body, code = r.read(), r.status
                        break
                    except OSError:
                        body, code = json.dumps({"error": f"{NAME}: 넘길 곳이 답하지 않아요"}, ensure_ascii=False).encode() + b"\n", 504
            else:
                said = {"answered_by": NAME, "client": client}
                if seen: said["x_forwarded_for"] = seen
                body = json.dumps(said, ensure_ascii=False).encode() + b"\n"
                if self.path.startswith("/sleep/"): time.sleep(float(self.path[7:]))       # /sleep/3   3초 걸리는 일
                if self.path.startswith("/status/"): code = int(self.path[8:])            # /status/500   오류를 답하는 앱
                if self.path == "/health" and os.path.exists(f"/run/{NAME}.sick"): code = int(open(f"/run/{NAME}.sick").read())
                if self.path.startswith("/mb/"):                                         # /mb/10   10MB를 보내요
                    body = bytes(int(self.path[4:]) * 10**6)
                    if os.path.exists(f"/run/{NAME}.flow"):                              # 연결 하나의 속도 한도(speed 명령이 적어 둬요)
                        self.connection.setsockopt(socket.SOL_SOCKET, 47, int(open(f"/run/{NAME}.flow").read()) * 10**6)      # 47: SO_MAX_PACING_RATE
            self.send_response(code); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body); self.wfile.flush()

        do_POST = do_GET

        def log_message(self, *a): pass
    return H


class Server(ThreadingHTTPServer):
    request_queue_size, daemon_threads = 128, True

    def server_bind(self):                             # 원래는 여기서 내 이름을 DNS에 물어봐서 몇 초 늦어져요
        socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = NAME, self.server_address[1]


for spec in sys.argv[2:]:
    port, _, to = spec.partition(">")
    threading.Thread(target=Server(("0.0.0.0", int(port)), handler(to.split(",") if to else [])).serve_forever).start()
