"""앱과 Redis 사이를 지나는 글자를 엿봐요. 그냥 보낼 때와 TLS로 보낼 때예요. openssl이 필요해요."""
from session import *
import ssl, tempfile, threading, pathlib

ports = free_ports(2); PLAIN, TLS = ports; box = Box(ports); d = pathlib.Path(tempfile.mkdtemp())
def openssl(*a): subprocess.run(['openssl', *a], cwd=d, check=True, capture_output=True)
openssl('req', '-x509', '-newkey', 'ec', '-pkeyopt', 'ec_paramgen_curve:prime256v1', '-nodes', '-keyout', 'ca.key', '-out', 'ca.crt', '-days', '1', '-subj', '/CN=lab-ca', '-addext', 'keyUsage=critical,keyCertSign,cRLSign')
(d / 'san').write_text('subjectAltName=IP:127.0.0.1\nauthorityKeyIdentifier=keyid\n')
openssl('req', '-newkey', 'ec', '-pkeyopt', 'ec_paramgen_curve:prime256v1', '-nodes', '-keyout', 'redis.key', '-out', 'redis.csr', '-subj', '/CN=lab-redis')
openssl('x509', '-req', '-in', 'redis.csr', '-CA', 'ca.crt', '-CAkey', 'ca.key', '-CAcreateserial', '-days', '1', '-extfile', 'san', '-out', 'redis.crt')
box.run('mkdir -p /tls'); [sh('docker', 'cp', str(d / f), f'{box.id}:/tls/{f}') for f in ('ca.crt', 'redis.crt', 'redis.key')]; box.run('chmod 644 /tls/*')
box.start('R', PLAIN, '--save', '', '--appendonly', 'no', '--protected-mode', 'no', '--tls-port', str(TLS), '--tls-cert-file', '/tls/redis.crt', '--tls-key-file', '/tls/redis.key', '--tls-ca-cert-file', '/tls/ca.crt', '--tls-auth-clients', 'no')
key = secret(); box.ask('R', f'ACL SETUSER app on >{key} ~lab05:* resetchannels -@all +get +set')

class Peek:
    """길 가운데에서 지나가는 바이트를 그대로 넘기며 적어 둬요."""
    def __init__(self, target):
        self.seen = b''; self.door = socket.create_server(('127.0.0.1', 0)); self.port = self.door.getsockname()[1]
        threading.Thread(target=self.run, args=(target,), daemon=True).start()
    def run(self, target):
        a, _ = self.door.accept(); b = socket.create_connection(('127.0.0.1', target))
        def move(x, y):
            try:
                while data := x.recv(65536): self.seen += data; y.sendall(data)
            except OSError: pass
        threading.Thread(target=move, args=(a, b), daemon=True).start(); threading.Thread(target=move, args=(b, a), daemon=True).start()

def talk(title, target, context=None):
    peek = Peek(target); w = Wire(peek.port)
    if context: w.s = context.wrap_socket(w.s, server_hostname='127.0.0.1'); w.f = w.s.makefile('rb')
    w.ask('AUTH', 'app', key); w.ask('SET', 'lab05:{B:R7}:phone', '010-0000-0417'); time.sleep(0.1)
    text = peek.seen.replace(key.encode(), b'[' + '비밀값 그대로'.encode() + b']')
    print(f'# {title}'); print('  비밀값이 보임:', '네' if key.encode() in peek.seen else '아니요', '  전화번호가 보임:', '네' if b'010-0000-0417' in peek.seen else '아니요')
    print('  지나간 것:', text.decode(errors='replace').replace('\r\n', ' ').replace(' *3 $3 SET', '\n             *3 $3 SET').strip() if not context else peek.seen[:20].hex(' ') + ' …')
trust = ssl.create_default_context(cafile=str(d / 'ca.crt'))
talk('그냥 보내기', PLAIN); talk('TLS로 보내기', TLS, trust)
print('# 증명서를 믿을 근거가 없으면')
try: ssl.create_default_context().wrap_socket(socket.create_connection(('127.0.0.1', TLS)), server_hostname='127.0.0.1')
except ssl.SSLCertVerificationError as e: print('  연결하지 않음:', e.verify_message)
