"""비밀번호가 틀리면 401을 답하는 작은 가게.  shop.py [인증서 개인키]   인증서를 주면 HTTPS로 열어요"""
import http.server, socketserver, ssl, sys


class Shop(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def do_GET(self):
        form = self.rfile.read(int(self.headers.get("Content-Length") or 0)).decode()
        code = 401 if self.path == "/login" and "password=right" not in form else 200
        self.send_response(code); self.send_header("Content-Length", "3"); self.end_headers(); self.wfile.write(b"ok\n" if code == 200 else b"no\n")

    do_POST = do_GET

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    request_queue_size = 128

    def server_bind(self): socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = "web", 443      # 이름을 DNS에 묻느라 늦지 않게 해요


s = Server(("0.0.0.0", 443), Shop)
if len(sys.argv) > 1:
    c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain(sys.argv[1], sys.argv[2]); s.socket = c.wrap_socket(s.socket, server_side=True)
s.serve_forever()
