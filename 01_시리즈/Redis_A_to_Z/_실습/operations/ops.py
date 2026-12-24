"""운영 실습의 도구예요. 일회용 컨테이너 하나에 Redis를 여러 개 켜고, 친 명령과 답을 그대로 보여 줘요.

파이썬 표준 라이브러리와 docker만 있으면 돼요. 끝나면 컨테이너와 그 안의 파일이 함께 사라져요.
내 컴퓨터의 다른 Redis나 운영 서버에는 손대지 않아요.
"""
import atexit, re, shlex, signal, socket, subprocess, sys, time

IMAGE = 'redis:8.2.13'

signal.signal(signal.SIGTERM, lambda *_: sys.exit(143))       # 도중에 끊겨도 아래의 atexit이 컨테이너를 지우게 해요

def sh(*cmd, text=None):
    r = subprocess.run(cmd, input=text, capture_output=True, text=True)
    return (r.stdout + r.stderr).rstrip('\n')

def free_ports(n):
    """비어 있는 포트를 골라요. 컨테이너 안팎에서 같은 번호를 써야 Sentinel과 클러스터가 알려 주는 주소가 맞아요."""
    held = [socket.socket() for _ in range(n)]
    for s in held: s.bind(('127.0.0.1', 0))
    ports = [s.getsockname()[1] for s in held]
    for s in held: s.close()
    return ports

def cluster(box, names, replicas=0, base=7001, opts=()):
    """클러스터를 만들어요. 앞의 셋이 주 노드, 나머지가 복제본이에요. {이름: 포트}를 돌려줘요."""
    ports = {}
    for i, n in enumerate(names):
        ports[n] = base + i
        box.start(n, base + i, '--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0', '--cluster-enabled', 'yes', '--cluster-config-file', 'nodes.conf', '--cluster-node-timeout', '1000', *opts)
    out = box.run('redis-cli --cluster create ' + ' '.join(f'127.0.0.1:{p}' for p in ports.values()) + f' --cluster-replicas {replicas} --cluster-yes')
    check('All 16384 slots covered' in out, out)
    for n in names: until(lambda: 'cluster_state:ok' in box.ask(n, 'CLUSTER INFO'))
    for n in names[3:]: until(lambda: box.info(n, 'master_link_status') == 'up')
    return ports

class Box:
    """컨테이너 하나. 서버마다 폴더(/data/이름)를 따로 써요."""
    def __init__(self, ports=(), image=IMAGE, volume=None):
        cmd = ['docker', 'run', '-d', '--rm', '--init', '--entrypoint', 'sleep']
        for p in ports: cmd += ['-p', f'127.0.0.1:{p}:{p}']
        if not ports: cmd += ['--network', 'none']
        if volume: cmd += ['-v', f'{volume}:/backup']
        self.id = sh(*cmd, image, 'infinity').split('\n')[-1]; self.servers = {}
        atexit.register(lambda: sh('docker', 'rm', '-f', self.id))

    def run(self, line): return sh('docker', 'exec', self.id, 'sh', '-c', line)
    def show(self, line):
        """컨테이너 안에서 셸 명령을 치고 결과를 보여 줘요."""
        print('$ ' + line); out = self.run(line)
        if out: print(out)
        return out

    def start(self, name, port, *opts, kind='redis-server', wait=True):
        """서버를 켜요. 같은 이름으로 다시 부르면 같은 폴더와 설정으로 다시 켜요."""
        self.servers[name] = (port, opts, kind)
        d = f'/data/{name}'
        self.run(f'mkdir -p {d}')
        args = ['--port', str(port), '--dir', d, '--pidfile', f'{d}/pid', '--logfile', f'{d}/log', *opts]
        sh('docker', 'exec', '-d', '-w', d, self.id, kind, *args)
        if not wait: return self
        for _ in range(600):
            if self.ask(name, 'PING') == 'PONG': return self
            time.sleep(0.02)
        raise SystemExit(f'{name}가 준비되지 않았어요\n' + self.run(f'tail -5 {d}/log'))
    def again(self, name, wait=True):
        port, opts, kind = self.servers[name]; return self.start(name, port, *opts, kind=kind, wait=wait)
    def alive(self, name): return self.run(f'kill -0 $(cat /data/{name}/pid) 2>/dev/null && echo yes') == 'yes'
    def signal(self, name, sig):
        """KILL은 갑자기 죽이기, STOP과 CONT는 얼리고 풀기예요."""
        self.run(f'kill -{sig} $(cat /data/{name}/pid)')
        if sig in ('KILL', 'TERM'):
            while self.alive(name): time.sleep(0.02)

    def ask(self, name, line):
        """답만 돌려줘요."""
        return sh('docker', 'exec', self.id, 'redis-cli', '-p', str(self.servers[name][0]), *shlex.split(line))
    def type(self, name, *lines, prompt=None):
        """친 명령과 답을 보여 줘요."""
        for line in lines:
            print(f'{name if prompt is None else prompt}> {line}')
            out = sh('docker', 'exec', self.id, 'redis-cli', '--no-raw', '-p', str(self.servers[name][0]), *shlex.split(line))
            print(re.sub(r'\n\(\d+\.\d+s\)$', '', out))
        return out
    def same(self, name, *lines):
        """여러 명령을 한 연결에서 차례로 쳐요. 답이 한 줄인 명령만 써요."""
        out = sh('docker', 'exec', '-i', self.id, 'redis-cli', '--no-raw', '-p', str(self.servers[name][0]), text='\n'.join(lines) + '\n').split('\n')
        out = [l for l in out if not re.fullmatch(r'\(\d+\.\d+s\)', l)]              # 오래 걸리면 redis-cli가 덧붙이는 시간
        for line, answer in zip(lines, out): print(f'{name}> {line}\n{answer}')
        return out
    def info(self, name, *fields):
        """INFO에서 고른 줄만 돌려줘요."""
        rows = dict(l.split(':', 1) for l in self.ask(name, 'INFO everything').splitlines() if ':' in l)
        return [rows.get(f, '') for f in fields] if len(fields) > 1 else rows.get(fields[0], '')
    def quit(self, name, how='SHUTDOWN'):
        """정상 종료. 'SHUTDOWN NOSAVE'는 끄면서 스냅샷을 새로 만들지 않아요."""
        print(f'{name}> {how}'); self.ask(name, how)
        while self.alive(name): time.sleep(0.02)

def until(ok, limit=30.0, every=0.02):
    """될 때까지 기다리고, 걸린 초를 돌려줘요. 한도를 넘으면 멈춰요."""
    t = time.monotonic()
    while not ok():
        if time.monotonic() - t > limit: raise SystemExit('정한 시간 안에 되지 않았어요')
        time.sleep(every)
    return time.monotonic() - t

class Wire:
    """소켓 하나로 명령을 보내고 답 한 줄을 받아요. 어디까지 답을 받았는지 셀 때 써요."""
    def __init__(self, port, timeout=5.0):
        self.s = socket.create_connection(('127.0.0.1', port), timeout); self.f = self.s.makefile('rb')
    def ask(self, *words):
        self.s.sendall(b'*%d\r\n' % len(words) + b''.join(b'$%d\r\n%s\r\n' % (len(w), w) for w in (str(x).encode() for x in words)))
        return self.read()
    def read(self):
        l = self.f.readline()
        if not l: raise ConnectionError('끊겼어요')
        k, v = l[:1], l[1:-2].decode()
        if k == b'$': return None if v == '-1' else self.f.read(int(v) + 2)[:-2].decode()
        if k == b'*': return [self.read() for _ in range(int(v))]
        return int(v) if k == b':' else v
    def close(self): self.f.close(); self.s.close()

def check(ok, what):
    if not ok: raise SystemExit('기대와 달라요: ' + what)
def comma(n): return f'{int(n):,}'
def mb(n): return f'{int(n) / 1024 / 1024:,.1f}MB'
