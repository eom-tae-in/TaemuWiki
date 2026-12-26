"""00장의 반례 둘. 앞문(Nginx)만 틀린 경우와, 200인데 다른 지역의 자료가 오는 경우예요."""
import http.server, os, re, socket, subprocess as sp, sys, tempfile, threading, time, urllib.error, urllib.request
from pathlib import Path
JAR = Path(__file__).parents[1] / 'lab08/demo/target/ride-api.jar'
ENV = {k: v for k, v in os.environ.items() if k not in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS')}
http_ = urllib.request.build_opener(urllib.request.ProxyHandler({}))
def port():
    with socket.socket() as s: s.bind(('127.0.0.1', 0)); return s.getsockname()[1]
def get(p, path, **h):
    try:
        with http_.open(urllib.request.Request(f'http://127.0.0.1:{p}{path}', headers=h), timeout=5) as r: return r.status, r.read().decode().strip(), dict(r.headers)
    except urllib.error.HTTPError as e: return e.code, e.read().decode().strip().split('\n')[0][:60], dict(e.headers)
def wait(f):
    for _ in range(300):
        try:
            if f(): return
        except OSError: pass
        time.sleep(.1)
    raise TimeoutError
class Regions(http.server.BaseHTTPRequestHandler):                 # 지역마다 다른 자전거를 돌려주는 작은 앱
    def do_GET(self):
        r = self.headers.get('X-Region', '?'); body = f'{r}:B17 {"AVAILABLE v7" if r == "A" else "RENTED v3"}'.encode()
        self.send_response(200); self.send_header('Content-Length', str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self, *a): pass
def nginx(folder, edge, inside, extra=''):
    conf = Path(folder) / 'lab.conf'
    conf.write_text(f'''{"user root; " if os.geteuid() == 0 else ""}pid lab.pid; error_log error.log; events {{}}
http {{ access_log off; client_body_temp_path b; proxy_temp_path p; fastcgi_temp_path f; uwsgi_temp_path u; scgi_temp_path s; {extra}
  server {{ listen 127.0.0.1:{edge}; location /api/ {{ {inside} }} }} }}''')
    proc = sp.Popen(['nginx', '-e', 'stderr', '-p', folder + '/', '-c', str(conf), '-g', 'daemon off;'], stderr=sp.DEVNULL)
    def up():
        with socket.create_connection(('127.0.0.1', edge), 1): return True
    wait(up); return proc
with tempfile.TemporaryDirectory(prefix='if-') as t:
    kids = []
    try:
        a = port(); log = open(Path(t) / 'app.log', 'wb')
        kids.append(sp.Popen(['java', '-Xmx256m', '-jar', str(JAR), f'--server.port={a}', '--server.address=127.0.0.1'], env=ENV, stdout=log, stderr=log)); wait(lambda: get(a, '/readyz')[0] == 200)
        print('[반례 하나: 앱은 멀쩡한데 앞문의 주소가 틀림]')
        for name, inside in (('끝에 /를 하나 더 붙임', f'proxy_pass http://127.0.0.1:{a}/;'), ('포트를 하나 틀림', f'proxy_pass http://127.0.0.1:{port()};'), ('맞게 고침', f'proxy_pass http://127.0.0.1:{a};')):
            d = tempfile.mkdtemp(dir=t); e = port(); n = nginx(d, e, inside); kids.append(n)
            direct, edge = get(a, '/api/bikes/B17'), get(e, '/api/bikes/B17')
            print(f'  {name}: 직접 {direct[0]}, 앞문을 거치면 {edge[0]}')
        s = http.server.ThreadingHTTPServer(('127.0.0.1', 0), Regions); threading.Thread(target=s.serve_forever, daemon=True).start(); b = s.server_address[1]
        print('\n[반례 둘: 200인데 다른 지역의 자료]')
        for name, key in (('캐시 열쇠가 주소뿐', '$uri'), ('캐시 열쇠에 지역을 더함', '$http_x_region$uri')):
            d = tempfile.mkdtemp(dir=t); e = port()
            kids.append(nginx(d, e, f'proxy_pass http://127.0.0.1:{b}; proxy_cache c; proxy_cache_key "{key}"; proxy_cache_valid 200 60s; add_header X-Cache $upstream_cache_status;', 'proxy_cache_path cache keys_zone=c:1m;'))
            print(f'  {name}')
            for who in 'AB':
                c, body, h = get(e, '/api/bikes/B17', **{'X-Region': who}); print(f'    {who} 지역의 이용자: {c} {body}  (캐시 {h.get("X-Cache")})')
    finally:
        for k in kids[::-1]:
            k.terminate()
            try: k.wait(15)
            except sp.TimeoutExpired: k.kill()
