"""RDS Proxy 흉내: 앱의 연결은 그대로 쥐고, 뒤쪽만 지금의 주 서버로 바꿔요. 주 서버가 없는 동안 온 요청은 줄을 세워 기다리게 해요.   proxy.py 3306"""
import http.client, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
now = lambda: open("/run/rds.primary").read().strip()                       # 누가 주 서버인지는 DNS가 아니라 관리하는 쪽에게 바로 들어요


class Door(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", -1, True
    def log_message(self, *a): pass

    def do_GET(self):
        until = time.time() + 120
        while time.time() < until:
            try:
                c = http.client.HTTPConnection(now(), 3306, timeout=0.5); c.request("GET", self.path); r = c.getresponse(); body = r.read(); c.close(); break
            except (OSError, http.client.HTTPException): time.sleep(0.1)
        else: return self.send_error(504)
        self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)


ThreadingHTTPServer.request_queue_size = 128
ThreadingHTTPServer(("0.0.0.0", int(sys.argv[1])), Door).serve_forever()
