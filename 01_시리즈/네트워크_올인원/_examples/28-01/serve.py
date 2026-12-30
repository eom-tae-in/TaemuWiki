"""포트마다 이름을 답하는 작은 서버.  serve.py web 443 22"""
import http.server, json, socketserver, sys, threading, time

NAME, PORTS = sys.argv[1], sys.argv[2:]


class Handler(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def do_GET(self):
        self.rfile.read(int(self.headers.get("Content-Length") or 0))
        body = json.dumps({"answered_by": NAME, "client": self.client_address[0]}).encode() + b"\n"
        self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

    do_POST = do_GET

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    request_queue_size = 128

    def server_bind(self): socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = NAME, self.server_address[1]


for p in PORTS: threading.Thread(target=Server(("0.0.0.0", int(p)), Handler).serve_forever).start()
