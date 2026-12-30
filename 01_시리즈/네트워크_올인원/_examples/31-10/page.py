"""알림을 받는 전화기와 책상. 받은 글을 한 줄씩 적어요"""
import http.server, json, time

class Page(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        names = [a["labels"]["alertname"] for a in body["alerts"]]
        print(f"{time.strftime('%H:%M:%S')} {'전화' if self.path == '/phone' else '책상'} {len(names)}건  {', '.join(sorted(names))}", flush=True)
        self.send_response(200); self.end_headers()
    def log_message(self, *a): pass

http.server.ThreadingHTTPServer(("", 5001), Page).serve_forever()
