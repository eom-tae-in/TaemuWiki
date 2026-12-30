"""토큰을 보고 누구인지 답하는 작은 인증 서버.  python3 auth.py 포트"""
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

WHO = {"Bearer mina-7f3a": "mina", "Bearer boss-91bc": "boss"}      # 실습용 토큰이에요

class Auth(BaseHTTPRequestHandler):
    protocol_version, wbufsize = "HTTP/1.1", 65536
    def do_GET(self):
        who = WHO.get(self.headers.get("Authorization", ""))
        self.send_response(200 if who else 401)
        if who: self.send_header("X-User", who)
        self.send_header("Content-Length", "0"); self.end_headers()
    def log_message(self, *a): pass

ThreadingHTTPServer(("", int(sys.argv[1])), Auth).serve_forever()
