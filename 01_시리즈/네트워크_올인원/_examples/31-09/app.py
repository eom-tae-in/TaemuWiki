"""자전거 앱. /bikes/…는 DB에 물어보고 답하고, /health는 묻지 않고 200을 줘요.   app.py app-a 10.0.20.40"""
import http.client, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

NAME, DB = sys.argv[1:3]

class App(BaseHTTPRequestHandler):
    protocol_version, wbufsize = "HTTP/1.1", -1
    def do_GET(self):
        code, why, start = 200, "", time.time()
        if self.path != "/health":
            try:
                c = http.client.HTTPConnection(DB, 3306, timeout=2)
                c.request("GET", "/"); c.getresponse().read(); c.close()
            except OSError as e: code, why = 500, f"db: {e}"
            with open(f"/run/{NAME}.app.log", "a") as f: f.write(f"{NAME} {self.path} {code} {time.time() - start:.3f} {why}\n")
        body = f"{NAME} {why}\n".encode()
        self.send_response(code); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self, *a): pass

ThreadingHTTPServer(("0.0.0.0", 8080), App).serve_forever()
