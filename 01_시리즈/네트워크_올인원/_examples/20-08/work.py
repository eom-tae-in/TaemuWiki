"""언제 일을 시작하고 마쳤는지 적는 서버. 7100번에서 들어요.
/slow?ms=3000   그만큼 일해요     /big?mb=4   큰 답을 보내요     POST   보낸 것을 끝까지 읽어요
"""
import re, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class Work(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def do_GET(self):
        begin, ask = time.time(), dict(re.findall(r"(\w+)=(\d+)", self.path))
        body = bytes(int(ask.get("mb", 0)) * 1_000_000) or b"ok\n"
        time.sleep(int(ask.get("ms", 0)) / 1000)
        if "Content-Length" in self.headers: self.rfile.read(int(self.headers["Content-Length"]))
        try:
            self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers()
            self.wfile.write(body); end = "답을 보냄"
        except OSError: end = "답을 받을 사람이 없음"
        print(f"앱: {self.command} {self.path.split('?')[0]}  {time.time() - begin:.1f}초 붙잡힘, {end}", flush=True)
    do_POST = do_GET
    def log_message(self, *a): pass

ThreadingHTTPServer.daemon_threads = True
ThreadingHTTPServer(("", 7100), Work).serve_forever()
