"""연결을 이어 쓰는 결제사"""
import http.server


class Pay(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1
    def do_GET(self): self.send_response(200); self.send_header("Content-Length", "0"); self.end_headers()
    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "pay", 443


Server(("0.0.0.0", 443), Pay).serve_forever()
