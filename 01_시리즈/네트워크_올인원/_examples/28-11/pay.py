"""열쇠를 확인하는 결제사. 받아 주는 열쇠의 목록(/run/key/accept)을 요청마다 읽어요"""
import http.server


class Pay(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def do_GET(self): self.send_response(200 if self.headers.get("X-Api-Key") in open("/run/key/accept").read().split() else 401); self.send_header("Content-Length", "0"); self.end_headers()
    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "pay", 443


Server(("0.0.0.0", 443), Pay).serve_forever()
