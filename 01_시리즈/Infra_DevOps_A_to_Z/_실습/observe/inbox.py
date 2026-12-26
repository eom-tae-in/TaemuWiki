"""경보를 받아 적는 가짜 수신기. POST /down?s=20 이면 그동안 500으로 거절해요. GET / 로 받은 것을 봐요."""
import http.server, json, time, urllib.parse
got, closed = [], 0.0
class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def say(self, code, text=''): b = text.encode(); self.send_response(code); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self): self.say(200, json.dumps(got, ensure_ascii=False))
    def do_POST(self):
        global closed
        u = urllib.parse.urlparse(self.path); body = self.rfile.read(int(self.headers.get('Content-Length') or 0)); now = time.time()
        if u.path == '/down': closed = now + float(urllib.parse.parse_qs(u.query)['s'][0]); return self.say(200)
        if u.path == '/clear': got.clear(); return self.say(200)
        no = now < closed; m = json.loads(body or '{}')
        got.append({'at': now, 'took': not no, 'status': m.get('status'), 'alerts': [{'name': a['labels'].get('alertname'), 'status': a['status'], 'labels': a['labels']} for a in m.get('alerts', [])]})
        self.say(500 if no else 200)
http.server.ThreadingHTTPServer(('', 8080), H).serve_forever()
