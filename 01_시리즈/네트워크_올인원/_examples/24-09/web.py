"""80번 포트에서 자기 이름을 답하는 작은 웹 서버.  web.py c1"""
import http.server, socketserver, sys


class Hello(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        body = f"{sys.argv[1]}의 답이에요. 부른 쪽은 {self.client_address[0]}\n".encode()
        self.send_response(200)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


socketserver.TCPServer.allow_reuse_address = True
socketserver.ThreadingTCPServer(("0.0.0.0", 80), Hello).serve_forever()
