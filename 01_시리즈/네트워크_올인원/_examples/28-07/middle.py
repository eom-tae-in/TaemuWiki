"""가운데에 선 사람. 가게인 척 답하고, 받은 로그인 글자 수만 기록해요.  middle.py 인증서 개인키"""
import http.server, socketserver, ssl, sys


class Fake(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        form = self.rfile.read(int(self.headers["Content-Length"])).decode()
        open("/run/middle.log", "a").write(f"비밀번호 {len(form.split('password=')[1])}글자를 받음\n"); self.send_response(200); self.end_headers(); self.wfile.write(b"ok\n")

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = "cafe", 8443


s = Server(("0.0.0.0", 8443), Fake); c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain(sys.argv[1], sys.argv[2])
s.socket = c.wrap_socket(s.socket, server_side=True, do_handshake_on_connect=False); s.serve_forever()
