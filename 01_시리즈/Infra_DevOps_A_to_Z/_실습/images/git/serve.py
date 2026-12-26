"""git http-backend를 부르는 작은 웹 서버. 저장소는 /srv에 있고, POST /new/이름 이면 빈 저장소를 만들어요."""
import os, subprocess as sp, urllib.parse as up
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class H(BaseHTTPRequestHandler):
    def body(self):
        if self.headers.get('Transfer-Encoding') != 'chunked': return self.rfile.read(int(self.headers.get('Content-Length') or 0))
        out = b''
        while n := int(self.rfile.readline().split(b';')[0], 16): out += self.rfile.read(n); self.rfile.readline()
        self.rfile.readline(); return out
    def run(self):
        path, _, query = self.path.partition('?'); data = self.body()
        if self.command == 'POST' and path.startswith('/new/'):
            d = '/srv/' + os.path.basename(path) + '.git'
            sp.run(['git', 'init', '-q', '--bare', '-b', 'main', d]); sp.run(['git', '-C', d, 'config', 'http.receivepack', 'true']); return self.answer(201, {}, b'ok\n')
        env = dict(os.environ, GIT_PROJECT_ROOT='/srv', GIT_HTTP_EXPORT_ALL='1', PATH_INFO=up.unquote(path), QUERY_STRING=query, REQUEST_METHOD=self.command, REMOTE_ADDR=self.client_address[0],
                   CONTENT_TYPE=self.headers.get('Content-Type', ''), CONTENT_LENGTH=str(len(data)), HTTP_CONTENT_ENCODING=self.headers.get('Content-Encoding', ''), GIT_PROTOCOL=self.headers.get('Git-Protocol', ''))
        out = sp.run(['git', 'http-backend'], input=data, env=env, stdout=sp.PIPE).stdout; head, _, rest = out.partition(b'\r\n\r\n')
        lines = dict(l.split(': ', 1) for l in head.decode().split('\r\n') if ': ' in l); self.answer(int(lines.pop('Status', '200').split()[0]), lines, rest)
    def answer(self, code, headers, data):
        self.send_response(code); [self.send_header(k, v) for k, v in headers.items()]; self.send_header('Content-Length', str(len(data))); self.end_headers(); self.wfile.write(data)
    do_GET = do_POST = run
    def log_message(self, *a): pass
ThreadingHTTPServer(('', 80), H).serve_forever()
