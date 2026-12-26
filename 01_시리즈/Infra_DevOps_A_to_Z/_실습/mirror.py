"""이 컴퓨터 안의 작은 Maven 저장소. 받아 둔 것은 바로 내주고, 없는 것은 한 번만 받아 와요.
    python3 mirror.py 포트 [저장소 폴더]     실습 13장과 37장이 빌드 시간을 고르게 재려고 써요
"""
import http.server, os, sys, urllib.request
ROOT = os.path.expanduser(sys.argv[2] if len(sys.argv) > 2 else '~/.m2/repository')
KEEP = os.path.join(os.path.dirname(os.path.abspath(__file__)), '.runtime', 'm2-mirror')
FROM = os.environ.get('MAVEN_FROM', 'https://maven-central.storage-download.googleapis.com/maven2')
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(s, body=True):
        rel = os.path.normpath(s.path.split('?')[0]).lstrip('/')
        if rel.startswith('..'): return s.send_error(400)
        f = next((p for p in (os.path.join(ROOT, rel), os.path.join(KEEP, rel)) if os.path.isfile(p)), None)
        if not f:
            try: data = urllib.request.urlopen(f'{FROM}/{rel}', timeout=20).read()
            except Exception: return s.send_error(404)
            f = os.path.join(KEEP, rel); os.makedirs(os.path.dirname(f), exist_ok=True); tmp = f'{f}.{os.getpid()}.{id(s)}'
            open(tmp, 'wb').write(data); os.replace(tmp, f)
        data = open(f, 'rb').read(); s.send_response(200); s.send_header('Content-Length', str(len(data))); s.end_headers()
        if body: s.wfile.write(data)
    def do_HEAD(s): s.do_GET(False)
    def log_message(s, *a): pass
http.server.ThreadingHTTPServer(('0.0.0.0', int(sys.argv[1])), H).serve_forever()
