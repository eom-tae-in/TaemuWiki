"""app의 관리 서비스. 앞문이 서명한 신분이 있어야만 답해요.  admin.py trust|check     trust면 확인하지 않아요"""
import http.server, sys, time
sys.path.insert(0, "/ex/28-10"); import gate


class Admin(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        who = gate.opened(gate.INNER, self.headers.get("X-Who")); fine = sys.argv[1] == "trust" or (who and who["until"] > time.time())
        body = (f"{self.path} 처리함({who['user'] if who else '누구인지 모름'})" if fine else "앞문을 거치지 않음").encode() + b"\n"
        self.send_response(200 if fine else 401); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "app", 8080


Server(("0.0.0.0", 8080), Admin).serve_forever()
