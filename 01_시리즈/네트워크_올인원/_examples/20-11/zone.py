"""포트마다 서버 한 대인 척하며 받은 수를 세요.  python3 zone.py 9001 9002 …   /count 는 포트별로 센 수"""
import sys, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
got, lock = dict.fromkeys(map(int, sys.argv[1:]), 0), threading.Lock()
class One(BaseHTTPRequestHandler):
    protocol_version, wbufsize = "HTTP/1.1", 65536
    def do_GET(self):
        if self.path == "/count":
            body = " ".join(str(n) for n in got.values()) + "\n"
            with lock: got.update(dict.fromkeys(got, 0))
        else:
            with lock: got[self.server.server_port] += 1
            body = "ok\n"
        self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body.encode())
    def log_message(self, *a): pass
for p in list(got)[1:]: threading.Thread(target=ThreadingHTTPServer(("", p), One).serve_forever, daemon=True).start()
ThreadingHTTPServer(("", list(got)[0]), One).serve_forever()
