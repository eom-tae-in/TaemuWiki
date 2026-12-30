"""Kafka의 접속 순서만 흉내 내요(진짜 Kafka의 규약은 23-05). 처음 닿은 브로커에게 주소록을 받고, 주소록의 브로커마다 직접 연결해요.
   broker.py serve 이름        브로커 하나
   broker.py use 이름:9092     앱"""
import http.client, json, socket, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


class Broker(BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def do_GET(self):
        body = open("/run/msk.list").read() if self.path == "/metadata" else sys.argv[2]
        self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body.encode())


def ask(name, path):
    c = http.client.HTTPConnection(name, 9092, timeout=2); c.request("GET", path); return c.getresponse().read().decode()


if sys.argv[1] == "serve": ThreadingHTTPServer(("0.0.0.0", 9092), Broker).serve_forever()
first = sys.argv[2].split(":")[0]
print("주소록 받기:", first.split(".")[0], end=" "); names = ask(first, "/metadata").split(); print("성공, 브로커", len(names), "대")
for n in names:
    try: ask(n, "/"); end = "연결됨"
    except OSError as e: end = f"실패 ({e})"
    print(f"  {n.split('.')[0]} {socket.gethostbyname(n):<11} {end}")
