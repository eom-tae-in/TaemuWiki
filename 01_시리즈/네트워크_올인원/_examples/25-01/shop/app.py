"""대여 서비스 흉내. 누가 불렀고 누가 답했는지 알려 줘요.  HOST(기본 0.0.0.0)와 PORT(기본 8080)로 여는 곳을 바꿔요
/bikes/123  /call?url=http://...  (다른 곳을 대신 불러서 결과를 알려 줘요)"""
import json, os, socket, urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

class App(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def do_GET(self):
        u = urlparse(self.path); code = 200
        if u.path == "/call":
            url = parse_qs(u.query)["url"][0]
            try: body = {"부른 곳": url, "결과": urllib.request.urlopen(url, timeout=3).read().decode().strip()}
            except Exception as e: code, body = 502, {"부른 곳": url, "오류": str(getattr(e, "reason", e))}
        else: body = {"answered_by": socket.gethostname(), "client": self.client_address[0]}
        out = (json.dumps(body, ensure_ascii=False) + "\n").encode()
        self.send_response(code); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(out))); self.end_headers(); self.wfile.write(out)
    def address_string(self): return self.client_address[0]

ThreadingHTTPServer((os.getenv("HOST", "0.0.0.0"), int(os.getenv("PORT", "8080"))), App).serve_forever()
