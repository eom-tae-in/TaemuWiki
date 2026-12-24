#!/usr/bin/env python3
"""대본(.redis)을 진짜 redis-cli에 한 줄씩 치고, 화면에 나온 그대로 적어요. 책의 실행 기록을 만들 때 써요.

    python3 play.py cli/00-first.redis                     일회용 redis:8.2.13 컨테이너를 켜서 치고 지워요
    python3 play.py --port 7001 --container 이름 대본        이미 켜 둔 컨테이너에서 쳐요
    python3 play.py --server "--maxmemory 3mb" 대본          서버를 켤 때 옵션을 더해요

대본의 줄
    GET a              연결 하나(이름 없음)에서 쳐요
    A> WATCH a         이름이 A인 연결에서 쳐요. 이름마다 redis-cli가 하나씩 켜져요
    # 글                기록에 그대로 남는 설명이에요
    $ 명령              컨테이너 밖 셸에서 실행해요. $C는 컨테이너 이름이에요
    @sleep 0.6         잠깐 기다려요
    @listen B          B 연결에 새로 도착한 글(구독 메시지)을 적어요
    @quiet 명령         치기만 하고 적지 않아요
    @only 글|글 :: 명령   나온 줄 가운데 그 글로 시작하는 줄만 적어요
    @drop B            B의 redis-cli를 바로 끝내요
"""
import argparse, os, pty, re, select, subprocess, sys, time

PROMPT = re.compile(rb'(?:^|\n|\r)((?:127\.0\.0\.1:\d+|not connected)(?:\[\d+\])?(?:\(TX\)|\(subscribed mode\))?> ?)$')
CLEAN = re.compile(rb'\x1b\[[0-9;?]*[A-Za-z]|\x07')

class Cli:
    def __init__(self, container, port, extra=()):
        self.pid, self.fd = pty.fork()
        if self.pid == 0:
            os.environ.update(TERM='dumb', LC_ALL='C.UTF-8')
            os.execvp('docker', ['docker', 'exec', '-it', '-e', 'TERM=dumb', '-e', 'LC_ALL=C.UTF-8', container, 'redis-cli', '-p', str(port), *extra])
        self.last = b''
        self.wait()
    def read(self, limit, until_prompt=True):
        end, buf = time.time() + limit, b''
        while time.time() < end:
            r, _, _ = select.select([self.fd], [], [], 0.05)
            if r:
                try: chunk = os.read(self.fd, 65536)
                except OSError: break
                if not chunk: break
                buf += chunk
            elif until_prompt and PROMPT.search(CLEAN.sub(b'', buf)): break
        return CLEAN.sub(b'', buf).replace(b'\r', b'')
    def wait(self, limit=20):
        out = self.read(limit); m = PROMPT.search(out)
        self.last = m[1] if m else self.last
        return (out[:m.start(1)] if m else out).decode('utf-8', 'replace')
    def send(self, line, limit=20):
        shown = self.last.decode() + line
        os.write(self.fd, line.encode() + b'\n')
        out = self.wait(limit)
        if out.startswith(line): out = out[len(line):]           # 되비친 입력은 빼요
        out = re.sub(r'^(?:127\.0\.0\.1:\d+)?\(subscribed mode\)> ', '', out.lstrip('\n'))   # 구독 중에 겹쳐 나온 안내 글
        return shown, out.strip('\n')

def main():
    p = argparse.ArgumentParser(); p.add_argument('script'); p.add_argument('--container'); p.add_argument('--port', default=6379, type=int)
    p.add_argument('--server', default=''); p.add_argument('--image', default='redis:8.2.13'); p.add_argument('--cli', default='')
    a = p.parse_args()
    box = a.container
    if not box:
        opts = a.server.split() if a.server else ['--save', '', '--appendonly', 'no']
        box = subprocess.check_output(['docker', 'run', '-d', '--rm', '--network', 'none', a.image, 'redis-server', *opts], text=True).strip()
        for _ in range(100):
            if subprocess.run(['docker', 'exec', box, 'redis-cli', 'PING'], capture_output=True, text=True).stdout.strip() == 'PONG': break
            time.sleep(0.05)
        else: sys.exit('서버가 준비되지 않았어요')
    clis = {}
    cli = lambda n: clis.setdefault(n, None) or clis.__setitem__(n, Cli(box, a.port, a.cli.split())) or clis[n]
    try:
        for raw in open(a.script, encoding='utf-8'):
            line = raw.rstrip('\n')
            if not line.strip(): print(); continue
            if line.startswith('//'): continue                      # 대본에만 두는 말
            if line.startswith('#'): print(line); continue
            if line.startswith('$ '):
                r = subprocess.run(['bash', '-c', line[2:]], capture_output=True, text=True, env={**os.environ, 'C': box})
                print(line.replace('$C', '$LAB')); print((r.stdout + r.stderr).rstrip('\n')); continue
            if line.startswith('@sleep '): time.sleep(float(line.split()[1])); continue
            if line.startswith('@drop '): os.close(cli(line.split()[1]).fd); clis.pop(line.split()[1]); time.sleep(0.2); continue
            if line.startswith('@listen '):
                n = line.split()[1]; c = cli(n); out = c.read(1.2, until_prompt=False).decode('utf-8', 'replace')
                out = re.sub(r'127\.0\.0\.1:\d+\(subscribed mode\)> ?', '', out); out = re.sub(r'Reading messages\.\.\. \(press Ctrl-C to quit or any key to type command\)\n?', '', out).strip('\n')
                print('\n'.join(f'{n}│ {l}' for l in (out or '(아무것도 오지 않음)').split('\n'))); continue
            quiet = line.startswith('@quiet '); line = line[7:] if quiet else line
            only = None
            if line.startswith('@only '): only, line = line[6:].split(' :: ', 1)
            m = re.match(r'([A-Z])> (.*)', line)
            name, cmd = (m[1], m[2]) if m else ('', line)
            shown, out = cli(name).send(cmd)
            if quiet: continue
            shown = re.sub(r'^127\.0\.0\.1:\d+', name, shown) if name else re.sub(r'^127\.0\.0\.1:6379', '', shown)
            out = re.sub(r'(Reading messages\.\.\. \(press Ctrl-C to quit or any key to type command\)\s*)+$', '', out).rstrip('\n')
            print(shown)
            if only: out = '\n'.join(l for l in out.split('\n') if l.startswith(tuple(only.split('|'))))
            if out: print(out)
            sys.stdout.flush()
    finally:
        for c in clis.values():
            try: os.close(c.fd)
            except OSError: pass
        if not a.container: subprocess.run(['docker', 'stop', '-t', '1', box], capture_output=True)

if __name__ == '__main__': main()
