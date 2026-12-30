"""인증서가 다른 결제사 넷. 받은 열쇠를 적어 둬요"""
import http.server, ssl, threading


def serve(port, name):
    class Pay(http.server.BaseHTTPRequestHandler):
        def do_GET(self): body = (self.headers.get("X-Api-Key", "")).encode(); self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
        def log_message(self, *a): pass

    class Server(http.server.ThreadingHTTPServer):
        def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = name, port

    t = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); t.load_cert_chain(f"/run/tls28/{name}.crt", f"/run/tls28/{name}.key"); s = Server(("0.0.0.0", port), Pay); s.socket = t.wrap_socket(s.socket, server_side=True, do_handshake_on_connect=False); s.serve_forever()


for port, name in ((4431, "real"), (4432, "self"), (4433, "other"), (4434, "late")): threading.Thread(target=serve, args=(port, name)).start()
