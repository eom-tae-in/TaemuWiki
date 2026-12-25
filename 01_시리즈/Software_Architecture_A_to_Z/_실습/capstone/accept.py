"""통합 프로젝트의 인수 시험. 진짜 프로세스를 켜고 HTTP로만 말해요. 지시서의 열두 상황에 "죽였다 켜기"를 더했어요.
   python3 accept.py                 세 판을 모두
   python3 accept.py v2 v3           고른 판만
   python3 accept.py v2 --show       오간 말까지 보기
   python3 accept.py v3 --only=9,12  고른 상황만
PG_URL이 있으면(../box up pg) PostgreSQL에, 없으면 임시 폴더의 H2 파일에 저장해요. 클래스는 먼저 mvn process-classes로 만들어 둬요."""
import json
import os
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request
from pathlib import Path

HERE = Path(os.environ.get('CAP_DIR') or Path(__file__).resolve().parent)
OLD = Path(os.environ['CAP_OLD']).resolve() if os.environ.get('CAP_OLD') else None      # 바꾸기 전의 판
STEP = int((HERE / 'STEP').read_text()) if (HERE / 'STEP').exists() else 0                 # 몇 번째 요구 변경까지 들어갔나
PRICE = 350 if STEP >= 1 else 300
MAY = '2026-05-01T00:00:00Z'
SHOW = '--show' in sys.argv
ONLY = next((a[7:].split(',') for a in sys.argv if a.startswith('--only=')), None)
CUT, BEFORE, LATER = '2026-03-31T15:00:00Z', '2026-03-31T14:59:59.999Z', '2026-03-31T16:00:00Z'
wide = lambda s: sum(2 if ord(c) >= 0x1100 else 1 for c in s)
pad = lambda s, n: s + ' ' * (n - wide(s))


class App:
    """자바 프로그램 하나. 죽였다가 같은 포트와 같은 DB로 다시 켤 수 있어요."""
    def __init__(self, module, main, **props):
        self.module, self.main, self.props, self.port, self.home = module, main, props, 0, HERE
        self.start()

    def start(self):
        paths = [str(self.home / m / 'target/classes') for m in ([self.module, 'v2'] if self.module == 'v3-app' else [self.module])]
        paths.append((self.home / self.module / 'target/run.path').read_text().strip())
        args = [f'--{k.replace("_", ".")}={v}' for k, v in self.props.items()] + [f'--server.port={self.port}']
        self.p = subprocess.Popen(['java', '-Xshare:auto', '-XX:TieredStopAtLevel=1', '-Dfile.encoding=UTF-8', '-cp', os.pathsep.join(paths), self.main, *args], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        for line in self.p.stdout:
            if line.startswith('PORT '): self.port = int(line.split()[1]); return
        raise SystemExit(f'{self.module}이 켜지지 않았어요')

    def kill(self):
        self.p.send_signal(signal.SIGKILL); self.p.wait()

    def swap(self, home):
        """같은 DB와 포트로 다른 판을 켜요."""
        self.kill(); self.home = home; self.start()


def pg(sql, db='postgres'):
    subprocess.run(['bash', str(Path(__file__).resolve().parent / 'pg.sh'), db], input=sql, text=True, check=True, capture_output=True)


class World:
    """한 판의 프로그램들과 이용자의 손."""
    def __init__(self, version, app={}, reward={}):
        self.v, self.last = version, ''; self.dir = tempfile.mkdtemp(prefix='cap')
        db = lambda name: self.database(f'cap{STEP}_{version}_{name}')
        if version == 'v1': self.app = App('v1', 'first.FirstApp', spring_datasource_url=db('all'))
        if version == 'v2': self.app = App('v2', 'ride.RideApp', db_rental=db('rental'), db_rewards=db('rewards'), **self.more(db))
        if version == 'v3':
            self.reward = App('v3-reward', 'reward.RewardApp', db_reward=db('service'), **reward)
            self.app = App('v3-app', 'ride.SplitApp', db_rental=db('rental'), db_rewards=db('rewards'), rewards_url=f'http://127.0.0.1:{self.reward.port}', **self.more(db), **app)

    @staticmethod
    def more(db): return {'db_wallet': db('wallet')} if STEP >= 3 else {}
    def database(self, name):
        if os.environ.get('PG_URL'):
            pg(f'DROP DATABASE IF EXISTS {name} WITH (FORCE); CREATE DATABASE {name};')
            return os.environ['PG_URL'].replace('/postgres?', f'/{name}?')
        return f'jdbc:h2:file:{self.dir}/{name};MODE=PostgreSQL;WRITE_DELAY=0;DB_CLOSE_ON_EXIT=FALSE'

    def close(self):
        self.app.kill()
        if self.v == 'v3': self.reward.kill()
        shutil.rmtree(self.dir, ignore_errors=True)

    # ---- 말하기 ----
    def call(self, method, path, body=None, who='A-U1', key=None, port=None, region=None):
        h = {'Content-Type': 'application/json'}
        if who: h['Authorization'] = 'Bearer ' + (who if who.startswith('acct-') else 'lab-' + who)
        if region: h['Region-Authorization'] = 'Bearer lab-' + region
        if key: h['Idempotency-Key'] = key
        req = urllib.request.Request(f'http://127.0.0.1:{port or self.app.port}{path}', method=method, headers=h, data=json.dumps(body).encode() if body is not None else None)
        try:
            with urllib.request.urlopen(req, timeout=10) as r: status, text = r.status, r.read().decode()
        except urllib.error.HTTPError as e: status, text = e.code, e.read().decode()
        out = json.loads(text) if text else {}
        if SHOW and not path.startswith('/lab'):
            line = f'      {method} {path} {json.dumps(body, ensure_ascii=False) if body else ""} → {status} {json.dumps(out, ensure_ascii=False)}'
            if line != self.last: print(line); self.last = line     # 기다리며 되묻는 같은 말은 한 번만
        return status, out

    def reset(self):
        self.call('POST', '/lab/reset')
        if self.v == 'v3': self.call('POST', '/lab/reset', port=self.reward.port); self.move('A', 'REMOTE'); self.move('B', 'REMOTE')
    def lab(self, what, **body): self.call('POST', '/lab/' + what, body)
    def reward_lab(self, **body): self.call('POST', '/lab/faults', body, port=self.reward.port)
    def clock(self, now): self.lab('clock', now=now)
    def rent(self, t='A', u='U1', key='K1', bike='B17'): return self.call('POST', f'/tenants/{t}/rentals', {'bike': bike}, f'{t}-{u}', key)
    def device(self, t='A', c='C1', outcome='UNLOCKED'): return self.call('POST', '/device/results', dict(tenant=t, command=c, outcome=outcome), None)
    def back(self, at, t='A', u='U1', r='R1', **more): return self.call('POST', f'/tenants/{t}/rentals/{r}/returns', dict(lockedAt=at, **more), f'{t}-{u}')
    def see(self, t='A', u='U1', r='R1'): return self.call('GET', f'/tenants/{t}/rentals/{r}', None, f'{t}-{u}')[1]
    def money(self, t='A', u='U1'): return self.call('GET', f'/tenants/{t}/me/rewards', None, f'{t}-{u}')[1]
    def cases(self, t='A'): return self.call('GET', f'/ops/tenants/{t}/cases', None, f'{t}-ops')[1]
    def region(self, state, t='A'): return self.call('POST', f'/ops/tenants/{t}/region', dict(state=state, why='시험'), f'{t}-ops')
    def move(self, t, to): return self.call('POST', f'/ops/tenants/{t}/rewards-owner', dict(to=to, why='시험'), f'{t}-ops')
    def found(self, r, station, t='A'): return self.call('POST', f'/ops/tenants/{t}/rentals/{r}/station', dict(station=station, why='카메라 기록'), f'{t}-ops')
    def tried(self): return self.until(lambda: any(p['attempts'] for p in self.cases()['pending']))
    def ride(self, at, t='A', u='U1', key='K1', bike='B17', n=1, now=None, **more):
        """빌리고, 열리고, (시각을 옮기고) 반납까지."""
        self.rent(t, u, key, bike); self.device(t, f'C{n}')
        if now: self.clock(now)
        return self.back(at, t, u, f'R{n}', **more)
    def says(self, r='R1', **who): return self.see(r=r, **who).get('reward', {}).get('status', '없음')

    def until(self, ask, seconds=8):
        """될 때까지 물어요. 끝까지 안 되면 마지막 답을 돌려줘요."""
        end = time.time() + seconds
        while True:
            got = ask()
            if got or time.time() > end: return got
            time.sleep(0.05)
    def paid(self, **who): return self.until(lambda: (r := self.see(**who).get('reward', {})).get('status') == 'PAID' and r)
    def quiet(self, t='A'): return self.until(lambda: not self.cases(t)['pending'])

    # ---- 고장 내기 ----
    def rewards_down(self):
        self.reward.kill() if self.v == 'v3' else self.lab('faults', rewards='down')
    def rewards_up(self):
        self.reward.start() if self.v == 'v3' else self.lab('faults', rewards='up')


SKIP = lambda why: (None, why)
def want(ok, seen): return bool(ok), seen


# region cases
def normal(w):
    s, r = w.rent(); look = lambda: w.call('GET', '/tenants/A/stations/S1')[1]['bikes']
    w.until(lambda: look() == ['B18']); left = look()
    return want(s == 202 and (r['rental'], r['command']) == ('R1', 'C1') and left == ['B18'], f"{r['rental']}, {r['command']}. 지도에는 {', '.join(left)}")

def lost_answer(w):
    body = b'{"bike":"B17"}'; s = socket.create_connection(('127.0.0.1', w.app.port))
    s.sendall(b'POST /tenants/A/rentals HTTP/1.1\r\nHost: x\r\nAuthorization: Bearer lab-A-U1\r\nIdempotency-Key: K1\r\nContent-Type: application/json\r\nContent-Length: %d\r\n\r\n' % len(body) + body)
    time.sleep(0.3); s.close()                                   # 답을 읽지 않고 끊어요
    _, again = w.rent(); other, why = w.rent(bike='B18')
    return want((again['rental'], again['command'], other) == ('R1', 'C1', 409), f"다시 물어도 {again['rental']}, {again['command']}. 다른 내용은 {other} {why['code']}")

def device_unknown(w):
    w.rent(); w.clock('2026-03-31T14:00:31Z'); w.until(lambda: w.see()['status'] == 'UNKNOWN'); unsure = w.see()['status']
    first, _ = w.rent(u='U2'); w.device(); late = w.see()['status']; w.device(); second, _ = w.rent(u='U2', key='K2')
    return want((unsure, first, late, second) == ('UNKNOWN', 409, 'RIDING', 409), f'{unsure} → 늦은 성공 → {late}. 그동안 U2는 {first}, {second}')

def region_stop(w):
    w.call('GET', '/tenants/A/stations/S1'); w.region('STOPPED'); before, _ = w.rent()
    w.region('OPEN'); after, _ = w.rent(key='K2'); w.region('STOPPED'); w.device(); s, r = w.back(EARLY); other, _ = w.rent('B')
    return want((before, after, s, r.get('status'), other) == (409, 202, 200, 'RETURNED', 202), f'정지 뒤 대여 {before}. 정지 전에 빌린 것의 반납 {s}. B 지역 {other}')

def midnight(w):
    for t in 'AB': w.rent(t); w.device(t)
    w.clock(LATER); w.back(BEFORE, 'A'); w.back(CUT, 'B')        # 한 시간 뒤에 처리해요
    a, b = w.paid(t='A') or {}, w.paid(t='B') or {}; s, _ = w.back(CUT, 'A')
    return want((a.get('points'), a.get('policy'), b.get('points'), b.get('policy'), s) == (200, 'v1', PRICE, 'v2', 409), f"1ms 전 {a.get('points')}점, 정각 {b.get('points')}점. 다른 시각으로 또 반납은 {s}")

def rewards_down(w):
    w.rent(); w.device(); w.rewards_down(); s, _ = w.back(EARLY); kept = w.see()['status']; w.rewards_up()
    if s != 200: w.back(EARLY)
    w.paid(); m = w.money()['balance']
    return want((s, kept, m) == (200, 'RETURNED', 1200), f'멈춘 동안 반납 {s}, 상태 {kept}. 고친 뒤 {m}점')

def lost_ack(w):
    if w.v == 'v1': return SKIP('확인할 전달이 없어요')
    w.rent(); w.device(); w.lab('faults', loseAnswer='1'); w.back(EARLY); w.quiet(); m = w.money(); n = sum(i['purpose'] == 'RETURN' for i in m['items']); left = len(w.cases()['pending'])
    return want((m['balance'], n, left) == (1200, 1, 0), f"{m['balance']}점, 지급 {n}줄, 남은 일 {left}건")

def conflict(w):
    if w.v == 'v1': return SKIP('소식이 없어요')
    w.ride(EARLY); w.paid(); w.lab('outbox', tenant='A', event='E99', rental='R1', rider='U2', bike='B17', at=EARLY)
    w.until(lambda: w.cases()['held']); held = [h['event'] for h in w.cases()['held']]
    w.ride(CUT, key='K2', bike='B18', n=2, now=LATER); w.paid(r='R2'); nxt = w.says('R2'); m = w.money()['balance'], w.money(u='U2')['balance']
    return want((held, nxt, m) == (['E99'], 'PAID', (1200 + PRICE, 1000)), f"조사함 {', '.join(held) or '비었음'}, 뒤의 R2는 {nxt}. U1 {m[0]}, U2 {m[1]}")

def same_ids(w):
    w.ride(EARLY, 'A'); w.rent('B'); w.paid(t='A'); code = lambda path, who: w.call('GET', path, None, who)[0]
    got = code('/tenants/B/rentals/R1', 'A-U1'), code('/ops/tenants/B/cases', 'A-ops'), code('/tenants/A/rentals/R1', 'A-U2')
    b = w.see('B')['status']; m = w.money('A')['balance'], w.money('B')['balance']
    return want((got, b, m) == ((403, 403, 404), 'UNLOCKING', (1200, 1000)), f'다른 지역 {got[0]}, 다른 지역 운영자 {got[1]}, 남의 대여 {got[2]}. A {m[0]}, B {m[1]}')

def gap(w):
    if w.v != 'v3': return SKIP('원장을 바로 읽어요')
    w.lab('catch-up', on=False); w.reward_lab(slowFor='R1')       # R1은 지급했는데 그 답만 계속 늦어요
    w.ride(EARLY); w.until(lambda: any(p['attempts'] for p in w.cases()['pending']))
    w.ride(CUT, key='K2', bike='B18', n=2, now=LATER); w.paid(r='R2'); during = w.money()
    w.lab('catch-up', on=True); w.until(lambda: w.money()['status'] == 'OK'); after = w.money()
    return want((during['status'], during['balance'], after['status'], after['balance']) == ('CHECKING', None, 'OK', 1200 + PRICE), f"3번이 먼저 온 동안 {during['status']}(잔액 {during['balance']}), 2번을 채운 뒤 {after['balance']}점")

def contracts(w):
    if STEP != 2 or not OLD: return SKIP('요구 변경 2에서 봐요')
    if w.v == 'v1': return SKIP('소식이 없어요')
    news = lambda r, no: w.until(lambda: (s := w.says(r)) != no and s, 12)
    w.app.swap(OLD)
    if w.v == 'v2':                                               # 옛 판이 5월에 남기고 간 줄
        w.lab('faults', rewards='down'); w.ride(MAY, now=MAY, station='S1'); w.app.swap(HERE); left = news('R1', 'PENDING')
        w.found('R1', 'S1'); done = news('R1', 'NEEDS_STATION')
        return want((left, done) == ('NEEDS_STATION', 'PAID'), f'옛 판이 남긴 소식은 {left}, 대여소를 찾으니 {done}')
    w.ride(CUT, now=LATER); april = news('R1', 'PENDING'); w.ride(MAY, key='K2', n=2, now=MAY, station='S1'); w.tried(); old_app = w.says('R2')
    w.app.swap(HERE); after = news('R2', 'PENDING'); w.found('R2', 'S1'); done = news('R2', 'NEEDS_STATION')
    w.reward.swap(OLD); w.ride(MAY, key='K3', n=3, now=MAY, station='S2'); w.tried(); old_reward = w.says('R3'); w.reward.swap(HERE); last = news('R3', 'PENDING')
    return want((april, old_app, after, done, old_reward, last) == ('PAID', 'PENDING', 'NEEDS_STATION', 'PAID', 'PENDING', 'NOT_ELIGIBLE'), f'옛 앱: 4월 {april}, 5월 {old_app} → 앱을 올리니 {after} → {done}. 옛 보상: {old_reward} → 올리니 {last}')

def handover(w):
    if w.v != 'v3': return SKIP('옮길 것이 없어요')
    w.ride(EARLY); w.paid(); w.move('A', 'LOCAL')                 # 새 쪽이 준 R1의 기록을 들고 돌아와요
    w.lab('outbox', tenant='A', event='E98', rental='R1', rider='U1', bike='B17', at=EARLY)
    w.ride(CUT, key='K2', bike='B18', n=2, now=LATER); w.paid(r='R2'); w.quiet(); m = w.money()['balance']
    lines = w.call('GET', '/lab/ledger/A', port=w.reward.port)[1]['returns']
    return want((m, lines) == (1200 + PRICE, 1), f'돌아온 뒤 R1이 또 와도 {m}점. 새 쪽이 준 것 {lines}줄, 나머지는 옛 쪽')

def killed(w):
    w.rent(); w.device(); w.rewards_down(); s, _ = w.back(EARLY); w.app.kill(); w.app.start()
    if w.v == 'v3': w.rewards_up()
    now = w.see()['status']
    if w.v == 'v1': w.back(EARLY)
    w.paid(); m = w.money()['balance']
    return want((now, m) == ('RETURNED', 1200), f'지급 전에 죽임. 다시 켜니 {now}, {m}점')
def past(w):
    """옛 단가로 준 뒤에 새 판을 켜고, 같은 지급을 다시 보내요."""
    if STEP != 1 or not OLD: return SKIP('요구 변경 1에서 봐요')
    here = w.reward if w.v == 'v3' else w.app; here.swap(OLD); w.ride(CUT, now=LATER); w.paid(); before = w.money()['balance']; here.swap(HERE)
    if w.v == 'v1': w.back(CUT)
    else: w.lab('outbox', tenant='A', event='E98', rental='R1', rider='U1', bike='B17', at=CUT); w.quiet()
    same = w.money()['balance']; w.ride(LATER, key='K2', n=2, now=LATER); w.paid(r='R2'); after = w.money()['balance']
    return want((before, same, after) == (1300, 1300, 1650), f'옛 단가 {before}점, 새 판에 또 와도 {same}점, 새 반납 뒤 {after}점')

def station(w):
    if STEP < 2: return SKIP('요구 변경 2에서 봐요')
    w.clock(MAY); got = []
    for n, where in enumerate(('S1', 'S2', None), 1):
        w.ride(MAY, key=f'K{n}', n=n, **({'station': where} if where else {})); got.append(w.until(lambda: (s := w.says(f'R{n}')) != 'PENDING' and s))
    todo = w.cases()['needStation']; w.found('R3', 'S1'); last = w.until(lambda: (s := w.says('R3')) == 'PAID' and s)
    return want((got, todo, last, w.money()['balance']) == (['PAID', 'NOT_ELIGIBLE', 'NEEDS_STATION'], ['R3'], 'PAID', 1700), f"S1 {got[0]}, S2 {got[1]}, 모름 {got[2]}. 찾은 뒤 {last}, {w.money()['balance']}점")
def wallet(w):
    if STEP < 3 or w.v == 'v1': return SKIP('요구 변경 3에서 봐요')
    link = lambda acct, who: w.call('POST', '/accounts/me/links', None, acct, region=who)
    w.ride(EARLY); w.paid(); link('acct-P1', 'A-U1'); other, _ = link('acct-P2', 'A-U1'); alone, _ = link('acct-P1', None); before = link('acct-P1', 'B-U1')[1]['balance']
    parts = w.call('POST', '/accounts/me/uses', dict(region='B', points=1500), 'acct-P1', 'K1')[1]['parts']; left = w.call('GET', '/accounts/me/rewards', None, 'acct-P1')[1]['balance']
    owe = w.call('GET', '/ops/tenants/A/settlement', None, 'A-ops')[1]
    said = ', '.join(f"{p['source']} {p['points']}" for p in parts)
    return want((other, alone, before, said, left, owe) == (409, 401, 2200, 'A 1200, B 300', 700, [{'from': 'A', 'to': 'B', 'points': 1200}]), f"남의 계정에 묶기 {other}, 증거 없이 {alone}. {before}점에서 1500점을 B에서 쓰니 {said}. A가 B에 갚을 것 {owe[0]['points'] if owe else 0}")
# endregion

EARLY = '2026-03-31T14:00:10Z'      # 대여를 시작한 바로 뒤. 200점
CASES = [('정상 대여', normal), ('승인 응답 유실', lost_answer), ('장치 결과 불명', device_unknown), ('지역 정지', region_stop), ('자정 전후', midnight), ('지급 장애', rewards_down),
         ('확인 유실', lost_ack), ('내용 충돌', conflict), ('지역 간 번호 중복', same_ids), ('누락과 역전', gap), ('구·신 계약 공존', contracts), ('이관과 복귀', handover), ('죽였다 켜기', killed), ('과거 정산', past), ('지정 대여소', station), ('통합 지갑', wallet)]

if __name__ == '__main__':
    versions = [a for a in sys.argv[1:] if not a.startswith('--')] or ['v1', 'v2', 'v3']; bad = 0
    for v in versions:
        w = World(v); print(f'[{v.upper()}]')
        try:
            for i, (name, case) in enumerate(CASES, 1):
                if ONLY and str(i) not in ONLY: continue
                w.reset(); ok, seen = case(w); bad += ok is False
                line = f'{i:2} {pad(name, 18)} {pad("해당 없음" if ok is None else "통과" if ok else "실패", 10)}'
                if wide(line + seen) > 84: line, seen = line.rstrip(), '\n   ' + seen.replace('. ', '\n   ')     # 길면 다음 줄로
                print(line + seen, flush=True)
        finally: w.close()
    sys.exit(0)
