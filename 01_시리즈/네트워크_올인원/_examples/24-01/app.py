"""대여 서비스 흉내(10.0.10.87:8080). /bikes/123  /slow?ms=300  /big?kb=500"""
import json, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

class App(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def do_GET(self):
        u = urlparse(self.path); q = {k: int(v[0]) for k, v in parse_qs(u.query).items() if v[0].isdigit()}
        if u.path.startswith("/bikes/"): code, kind, body = 200, "application/json", json.dumps({"id": int(u.path[7:] or 0), "status": "AVAILABLE", "station": "강남역 3번 출구"}, ensure_ascii=False).encode()
        elif u.path == "/slow": time.sleep(q.get("ms", 300) / 1000); code, kind, body = 200, "text/plain", b"slow\n"
        elif u.path == "/big": code, kind, body = 200, "application/octet-stream", b"x" * (q.get("kb", 500) * 1024)
        else: code, kind, body = 404, "text/plain", b"not found\n"
        self.send_response(code); self.send_header("Content-Type", kind); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self, f, *a): print(self.client_address[0], self.headers.get("X-Forwarded-For"), f % a, flush=True)

ThreadingHTTPServer(("10.0.10.87", 8080), App).serve_forever()
