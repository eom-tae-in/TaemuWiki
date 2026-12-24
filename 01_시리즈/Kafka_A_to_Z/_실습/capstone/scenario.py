#!/usr/bin/env python3
"""통합 프로젝트의 세 시나리오. 켜져 있지 않으면 켜고, 끝나면 꺼요.

  python3 capstone/scenario.py walk    한 반납을 끝까지 따라가기 (49장)
  python3 capstone/scenario.py cuts    다섯 군데를 차례로 끊기 (50장)
  python3 capstone/scenario.py away    보상 서비스만 자기 DB를 잃기 (50장)
"""
import random, sys, threading, time, uuid
from moduta import *

def say(text=''): print(text, flush=True)
def rent(tenant, user, bike, seen, request=None):
    status, r = call('POST', 'rental', '/rides', {'tenantId': tenant, 'userId': user, 'bikeId': bike, 'seenVersion': seen}, Idempotency_Key=request or str(uuid.uuid4()))
    return f"{r['rideId']}, 버전 {r['bikeVersion']}{' (이미 한 일)' if r['again'] else ''}" if status == 200 else f"{status}, 지금 버전 {r['version']}"
def back(tenant, ride):
    status, r = call('POST', 'rental', f'/rides/{tenant}/{ride}/return')
    return f"{r['eventId']}, 버전 {r['bikeVersion']}{' (이미 한 일)' if r['again'] else ''}"

def walk():
    say('[1. 손님이 한 일]')
    table([['한 일', '답'],
           ['U1이 A의 B17을 빌림 (지도에서 본 버전 7)', rent('A', 'U1', 'B17', 7, 'q1')], ['  같은 요청이 한 번 더 감', rent('A', 'U1', 'B17', 7, 'q1')],
           ['U2가 낡은 지도로 B17을 빌림 (본 버전 7)', rent('A', 'U2', 'B17', 7)],
           ['U1이 R1을 반납', back('A', 'R1')], ['  반납 단추를 한 번 더 누름', back('A', 'R1')]], [44, 30])
    settle()
    say('\n[2. A:R1이 지나간 자리]'); table([['초', '누가', '무엇을']] + trace('A', 'R1'), [10, 10, 40])
    rent('B', 'U1', 'B17', 7); back('B', 'R1'); settle()
    say('\n[3. B 지역에도 R1이 있어요]'); table([['초', '누가', '무엇을']] + trace('B', 'R1'), [10, 10, 40])
    say('\n[4. 저마다 어디까지 읽었나]')
    table([['그룹', *(f'returns-{i}' for i in range(3))]] + [[g, *(f'{at[f"returns-{i}"][0]} / {at[f"returns-{i}"][1]}' for i in range(3))] for g in ('rewards', 'stats', 'notify') if (at := positions(g))], [12, 12, 12, 12])

    say('\n[5. U2가 다시 빌린 뒤, 옛 상태와 옛 반납이 또 와요]')
    bike = one("SELECT body FROM rental.outbox WHERE event_id = 'B17-v8' AND record_key = 'A:B17'")
    say(f"U2가 B17을 빌림 (본 버전 9) → {rent('A', 'U2', 'B17', 9)}"); settle()
    before = facts()
    publish('bikes', ('A:B17', bike)); sql("UPDATE rental.outbox SET sent_at = NULL WHERE event_id = 'E1'")      # 릴레이가 표시를 못 남긴 것처럼
    arrived("(SELECT count(*) FROM maps.arrival WHERE tenant_id = 'A' AND version = 8) = 2"); settle(); caught_up()
    table([['', '지도의 버전', 'A의 반납 통계', 'A:R1 지급']] + [['오기 전', *before], ['온 뒤', *facts()]], [10, 14, 16, 12])

    say('\n[6. 같은 반납의 다른 사건 둘이 와요]')
    e1 = one("SELECT body FROM rental.outbox WHERE event_id = 'E1'"); r = json.loads(e1)
    publish('returns', ('A:R1', e1.replace('"E1"', '"E901"')), ('A:R1', e1.replace(r['returnedAt'], '2026-12-01T00:00:00Z')))
    arrived("EXISTS (SELECT FROM rewards.conflict)"); caught_up()
    table([['A:R1에 대해', ''],
           ['수신 기록', one("SELECT count(*) || '건 (' || string_agg(event_id, ', ' ORDER BY received_at) || ')' FROM rewards.inbox WHERE tenant_id = 'A' AND content LIKE 'A|R1|%'")],
           ['지급', one("SELECT count(*) || '건, ' || sum(points) || '점' FROM rewards.payout WHERE (tenant_id, ride_id) = ('A', 'R1')")],
           ['보관한 충돌', one("SELECT count(*) || '건 (' || min(reason) || ')' FROM rewards.conflict")],
           ['U1의 잔액', one("SELECT to_char(points, 'FM9,999') || '점' FROM rewards.balance WHERE (tenant_id, user_id) = ('A', 'U1')")]], [16, 50])
    say('\n[7. 맞춰 보기]'); reconcile()
    say('\n[8. 반납이 계속 들어오는 중에 맞춰 봐요]')
    load = Load(20); time.sleep(2); rows = []
    for name, first in (('결과를 먼저, 위치를 나중에', lambda: unfinished('지급 원장')), ('위치를 먼저, 결과를 나중에', lambda: positions('rewards'))):
        nap('rewards', signal.SIGSTOP); time.sleep(3); answer = first(); nap('rewards', signal.SIGCONT); time.sleep(1)      # 두 물음 사이에 앱이 밀린 것을 끝내요
        m = places(answer, positions('rewards')) if isinstance(answer, list) else places(unfinished('지급 원장'), answer); rows.append([name, f"{m['모름']}건"])
    load.stop(); settle(); caught_up(); table([['묻는 순서', '모르는 것']] + rows, [30, 10]); print(); reconcile()
    say('\n[9. 저마다 자기 DB 계정으로 남의 표를 읽어 봐요]')
    tables = ['rental.ride', 'rewards.payout', 'stats.daily', 'maps.bike_view', 'notify.message']
    table([['계정', *tables]] + [[who, *(may(who, t) for t in tables)] for who in ('rental', 'rewards', 'stats', 'maps', 'notify')], [9, 13, 16, 13, 16, 14])
    print(sql_error("SET ROLE stats; SELECT sum(points) FROM rewards.payout"))

def nap(name, how): os.kill(load()['app'][name]['pid'], how)      # 프로세스를 얼리고 깨우기
def sql_error(text):
    try: sql(text); return ''
    except RuntimeError as e: return str(e).splitlines()[0]
def may(who, name): return '막힘' if 'permission denied' in sql_error(f'SET ROLE {who}; SELECT * FROM {name} LIMIT 1') else '읽음'
def facts(): return [one("SELECT version FROM maps.bike_view WHERE (tenant_id, bike_id) = ('A', 'B17')"), one("SELECT sum(returns) FROM stats.daily WHERE tenant_id = 'A'") + '건', one("SELECT count(*) FROM rewards.payout WHERE (tenant_id, ride_id) = ('A', 'R1')") + '번']
def arrived(condition, seconds=30):
    until = time.monotonic() + seconds
    while one(f'SELECT {condition}') != 't':
        if time.monotonic() > until: raise SystemExit(f'기다리다 끝남: {condition}')
        time.sleep(0.2)
def caught_up(seconds=40):
    """세 그룹이 토픽의 끝까지 읽을 때까지"""
    until = time.monotonic() + seconds
    while any(a != e for g in GROUPS.values() for a, e in positions(g).values()):
        if time.monotonic() > until: raise SystemExit('끝까지 읽지 못했어요')

class Load:
    """1초에 정한 수만큼 빌리고 반납해요. 멈출 때까지."""
    def __init__(self, rate, hands=4):
        self.ok, self.bad, self.slow, self.off, self.each = 0, 0, [], threading.Event(), hands / rate; self.lock = threading.Lock()
        self.seen = {b: int(v) for b, v in sql("SELECT bike_id, version FROM rental.bike WHERE tenant_id = 'A'")}
        self.threads = [threading.Thread(target=self.ride, args=(range(1 + h * 40, 41 + h * 40),), daemon=True) for h in range(hands)]
        for t in self.threads: t.start()
    def ride(self, bikes):
        seen, due = self.seen, time.monotonic()
        while not self.off.is_set():
            for b in bikes:
                if self.off.is_set(): return
                t = time.monotonic()
                try:
                    s, r = call('POST', 'rental', '/rides', {'tenantId': 'A', 'userId': f'U{b + 100}', 'bikeId': f'K{b}', 'seenVersion': seen[f'K{b}']}, Idempotency_Key=str(uuid.uuid4()))
                    s2, r2 = call('POST', 'rental', f"/rides/A/{r['rideId']}/return"); seen[f'K{b}'] = r2['bikeVersion']; good = s == s2 == 200
                except (OSError, KeyError): good = False
                with self.lock: self.ok += good; self.bad += not good; self.slow.append((time.monotonic() - t) * 1000)
                due += self.each; time.sleep(max(0, due - time.monotonic()))
    def stop(self): self.off.set(); [t.join() for t in self.threads]; return self
    def __str__(self): return f'반납 {self.ok}건 성공, {self.bad}건 실패, 걸린 시간 {sorted(self.slow)[len(self.slow) // 2]:.0f}ms(중앙값)'

def extra():
    """토픽에 있는 반납 레코드 - 편지함의 반납 = 두 번 이상 간 것"""
    return sum(e for _, e in positions('rewards').values()) - int(one("SELECT count(*) FROM rental.outbox WHERE topic = 'returns' AND sent_at IS NOT NULL"))
def waiting(owner):
    m = missing(owner); return f"{sum(m.values())}건" + (f" ({', '.join(f'{k} {v}' for k, v in m.items() if v)})" if sum(m.values()) else '')

def cuts():
    warm = Load(10); time.sleep(4); warm.stop(); settle(); caught_up()
    say('[시작할 때]'); reconcile()

    say('\n[1. 릴레이를 끊어요]')
    kill('relay'); load = Load(10); time.sleep(8)
    say(f"릴레이가 죽은 지 8초   {load}")
    say(f"  편지함에 {one('SELECT count(*) FROM rental.outbox WHERE sent_at IS NULL')}통, 가장 오래된 것 {float(one('SELECT extract(epoch FROM now() - min(created_at)) FROM rental.outbox WHERE sent_at IS NULL')):.0f}초")
    before = extra(); start('relay', '--moduta.halt-at=relay.sent.returns', wait=False); gone('relay'); say('  다시 켠 릴레이가 보내고, 표시를 남기기 전에 또 죽음'); load.stop()
    start('relay'); say(f'  다시 켜고 {settle():.1f}초 뒤 모두 따라잡음'); caught_up()
    say(f'  두 번 간 반납 {extra() - before}건'); reconcile()

    say('\n[2. 보상 서비스를 끊어요]')
    before = extra(); replays = verdicts('REPLAY'); load = Load(10); start('rewards-2', '--moduta.halt-at=rewards.paid', wait=False); gone('rewards-2'); t = time.monotonic()
    say('두 번째 보상 서버가 한 건을 지급하고, 위치를 저장하기 전에 죽음')
    time.sleep(5); ride = one(f"SELECT ride_id FROM rental.ride r WHERE state = 'RETURNED' AND NOT {OWNERS['지급 원장']} ORDER BY returned_at LIMIT 1"); screen = call('GET', 'rewards', f'/rewards/A/{ride}')[1]['show']
    say(f"  5초 뒤 없는 것   지급 {waiting('지급 원장')}, 통계 {waiting('통계')}, 알림 {waiting('알림')}")
    say(f"  기다리는 손님의 화면   {screen}")
    load.stop(); settle(); say(f'  첫 번째 서버가 파티션을 이어받아 {time.monotonic() - t:.0f}초 만에 모두 지급'); caught_up()
    say(f"  다시 읽었지만 지급하지 않은 것 {verdicts('REPLAY') - replays}건   지급이 끝난 뒤의 화면   {call('GET', 'rewards', f'/rewards/A/{ride}')[1]['show']}"); reconcile()

    say('\n[3. 옛 상태를 뒤섞어 다시 보내요]')
    old = [tuple(r) for r in sql("SELECT record_key, body FROM rental.outbox WHERE topic = 'bikes' AND sent_at IS NOT NULL")]; random.Random(50).shuffle(old); seq = one('SELECT max(seq) FROM maps.arrival'); publish('bikes', *old)
    arrived(f'(SELECT count(*) FROM maps.arrival WHERE seq > {seq}) >= {len(old)}', 60)
    wrong = one(f"SELECT count(*) FROM (SELECT DISTINCT ON (tenant_id, bike_id) * FROM maps.arrival WHERE seq > {seq} ORDER BY tenant_id, bike_id, seq DESC) a JOIN rental.bike b USING (tenant_id, bike_id) WHERE a.version <> b.version")
    say(f"옛 상태 {len(old):,}건이 뒤섞여 옴 → 반영 {one(f'SELECT count(*) FROM maps.arrival WHERE seq > {seq} AND taken')}건, 버림 {int(one(f'SELECT count(*) FROM maps.arrival WHERE seq > {seq} AND NOT taken')):,}건")
    say(f"  마지막에 온 것으로 덮었다면 틀렸을 자전거 {wrong}대"); reconcile()

    say('\n[4. 격리마저 실패하게 해요]')
    setting('returns-dlt', 'max.message.bytes=100'); rent('C', 'U1', 'K1', 1); say(f"규칙이 없는 C 지역의 반납 {back('C', 'R1')}. 격리 토픽은 레코드를 안 받음")
    load = Load(10); time.sleep(8); load.stop(); say(f"  8초 뒤 아직 없는 지급   {waiting('지급 원장')}, 격리 장부 {one('SELECT count(*) FROM rewards.quarantine')}건")
    setting('returns-dlt', delete='max.message.bytes'); t = time.monotonic(); arrived('EXISTS (SELECT FROM rewards.quarantine)', 60); settle(); say(f'  격리 토픽을 고치고 {time.monotonic() - t:.0f}초 뒤, 한 건은 격리되고 뒤의 것은 모두 처리됨'); caught_up(); reconcile()
    say(); table([['장부', '키', '까닭', '손님의 화면']] + [[f"{d['ticket']}번", d['record_key'], d['reason'], call('GET', 'rewards', '/rewards/C/R1')[1]['show']] for d in call('GET', 'desk', '/desk')[1]], [8, 8, 34, 10])
    sql("INSERT INTO rewards.rule VALUES ('C', 'RETURN', 1, 150, '2026-01-01')"); say('담당자가 C 지역의 규칙을 넣고(150점) 다시 넣기를 누름')
    kill('desk'); start('desk', '--moduta.halt-at=desk.sent')
    try: call('POST', 'desk', '/desk/1/replay?who=kim')
    except OSError: say('  창구가 레코드를 넣고, 장부에 적기 전에 죽음')
    gone('desk'); start('desk'); arrived("EXISTS (SELECT FROM rewards.payout WHERE tenant_id = 'C')"); say(f"  창구를 다시 켜고 또 누름 → {call('POST', 'desk', '/desk/1/replay?who=kim')[1]}")
    say(f"  C:R1 지급 {one(PAID_C)}, 장부 {one('SELECT state FROM rewards.quarantine')}, 화면 {call('GET', 'rewards', '/rewards/C/R1')[1]['show']}"); caught_up(); reconcile()

    say('\n[5. 브로커 한 대를 끊어요]')
    before = extra(); load = Load(10); time.sleep(3); cluster('kill', 1); t = time.monotonic(); worst = 0.0
    while time.monotonic() - t < 12: worst = max(worst, float(one('SELECT coalesce(extract(epoch FROM now() - min(created_at)), 0) FROM rental.outbox WHERE sent_at IS NULL'))); time.sleep(0.1)
    say(f'1번 브로커가 죽고 12초   {load}'); say(f"  편지가 가장 오래 기다린 시간 {worst:.1f}초, 그 뒤 ISR {isr()}")
    cluster('boot', 1); full = time.monotonic()
    while isr() != '3대': time.sleep(0.3)
    say(f'  1번을 다시 켜고 {time.monotonic() - full:.1f}초 뒤 ISR 3대'); load.stop(); settle(); caught_up(); say(f'  두 번 간 반납 {extra() - before}건'); reconcile()
    say(f"\n모두 끝난 뒤: 지급 {one(TOTAL)}. 같은 반납에 두 번 지급한 것 {one(TWICE)}건")

def away():
    warm = Load(10); time.sleep(4); warm.stop(); settle(); caught_up(); seen = []
    for wait in 'false', 'true':
        kill('rewards'); start('rewards', f'--moduta.wait-for-db={wait}'); load = Load(10); time.sleep(12); caught_up()
        sql('ALTER ROLE rewards NOLOGIN'); sql("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE usename = 'rewards'")
        time.sleep(40); m = missing('지급 원장')
        sql('ALTER ROLE rewards LOGIN'); load.stop(); settle(); caught_up(); held = sql("SELECT ticket FROM rewards.quarantine WHERE state = 'OPEN'")
        for (ticket,) in held: call('POST', 'desk', f'/desk/{ticket}/replay?who=kim')
        arrived("NOT EXISTS (SELECT FROM rewards.quarantine WHERE state <> 'DONE')")
        seen.append([f'{sum(m.values())}건', f"{m['모름']}건", f'{len(held)}건', f'{len(held)}번'])
    say('보상 서비스만 40초 동안 자기 DB에 못 들어감')
    names = ['없는 지급(40초째)', '  그 가운데 어느 칸에도 없는 것', '격리된 멀쩡한 반납', '사람이 다시 넣기를 누른 횟수']
    table([['', '세 번 더 하고 격리', 'DB가 없으면 기다림']] + [list(r) for r in zip(names, *seen)], [34, 21, 21])
    say(); reconcile(); say(f'지급 {one(TOTAL)}. 같은 반납에 두 번 지급한 것 {one(TWICE)}건')

PAID_C = "SELECT count(*) || '번, ' || sum(points) || '점' FROM rewards.payout WHERE tenant_id = 'C'"
TOTAL = "SELECT to_char(count(*), 'FM9,999') || '건, ' || to_char(sum(points), 'FM999,999') || '점' FROM rewards.payout"
TWICE = "SELECT count(*) FROM (SELECT FROM rewards.payout GROUP BY tenant_id, ride_id HAVING count(*) > 1) t"
def verdicts(kind):
    s, r = call('GET', 'rewards', f'/actuator/metrics/moduta.rewards?tag=verdict:{kind}'); return int(r['measurements'][0]['value']) if s == 200 else 0
def setting(topic, add=None, delete=None):
    subprocess.run([KAFKA / 'kafka-configs.sh', '--bootstrap-server', brokers(), '--alter', '--topic', topic, *(['--add-config', add] if add else ['--delete-config', delete])], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
def isr():
    out = subprocess.run([KAFKA / 'kafka-topics.sh', '--bootstrap-server', brokers(), '--describe', '--topic', 'returns'], capture_output=True, text=True).stdout
    return f"{min(len(l.split('Isr:')[1].split()[0].split(',')) for l in out.splitlines() if 'Isr:' in l)}대"

if __name__ == '__main__':
    os.environ.setdefault('LC_ALL', 'C.UTF-8'); mine = not STATE.exists()
    try:
        if mine: up()
        {'walk': walk, 'cuts': cuts, 'away': away}[sys.argv[1]]()
    finally:
        if mine: down()
