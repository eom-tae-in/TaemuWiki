"""바깥의 사진 서버(pay의 443). away라는 이름으로 부르면 안쪽 주소로 가라고 답해요"""
import http.server


class Photo(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        if self.headers["Host"].startswith("away"): self.send_response(302); self.send_header("Location", "http://10.0.20.30:6379/"); self.end_headers(); return
        self.send_response(200); self.end_headers(); self.wfile.write(b"photo")

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "pay", 443


Server(("0.0.0.0", 443), Photo).serve_forever()
