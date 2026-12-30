"""주문과 회원을 JSON으로 답하는 작은 서버.  python3 shop.py 포트
/orders/7   /orders/404 는 없는 주문   /users/mina   ?ms=300 은 그만큼 늦게 답해요.  받은 헤더는 화면(로그)에 남겨요"""
import json, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

class Shop(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", 65536, True
    def do_GET(self):
        url = urlsplit(self.path); time.sleep(int(parse_qs(url.query).get("ms", ["0"])[0]) / 1000)
        kind, name = url.path.strip("/").split("/")
        seen = [f"{k}: {v}" for k, v in self.headers.items()]
        print(self.requestline.rsplit(" ", 1)[0], *seen, sep="\n  ", flush=True)
        code = 404 if name == "404" else 200
        body = {"error": "그런 주문이 없어요"} if code == 404 else {"order": int(name), "item": "bike"} if kind == "orders" else {"user": name, "grade": "gold"}
        body = json.dumps(body, ensure_ascii=False).encode()
        self.send_response(code); self.send_header("Content-Type", "application/json"); self.send_header("X-Shop", kind)
        self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self, *a): pass

ThreadingHTTPServer.request_queue_size = 1024
ThreadingHTTPServer(("", int(sys.argv[1])), Shop).serve_forever()
