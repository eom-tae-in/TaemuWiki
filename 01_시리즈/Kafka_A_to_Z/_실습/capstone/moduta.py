#!/usr/bin/env python3
"""통합 프로젝트를 내 컴퓨터에서 켜고 끄고 들여다봐요. Kafka 세 대, PostgreSQL 하나, 서비스 일곱 개예요.

  python3 capstone/moduta.py up             모두 켜기
  python3 capstone/moduta.py status         무엇이 어느 주소에 켜져 있는지
  python3 capstone/moduta.py trace A R1     반납 한 건이 지나간 자리
  python3 capstone/moduta.py reconcile      원본과 나머지를 맞춰 보기
  python3 capstone/moduta.py kill rewards   서비스 하나를 갑자기 죽이기
  python3 capstone/moduta.py start rewards  다시 켜기
  python3 capstone/moduta.py down           모두 끄고 데이터까지 지우기
"""
import json, os, secrets, signal, socket, subprocess, sys, time, urllib.error, urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent; LAB = HERE.parent
NAME = os.environ.setdefault('KF_NAME', 'moduta')
STATE = LAB / '.runtime' / f'{NAME}-app.json'
JAR = HERE / 'build/libs/moduta.jar'
ROLES = ['rental', 'rewards', 'relay', 'stats', 'maps', 'notify', 'desk']      # 토픽의 주인인 두 서비스를 먼저 켜요
GROUPS = {'지급 원장': 'rewards', '통계': 'stats', '알림': 'notify'}
KAFKA = Path(os.environ.get('KAFKA_HOME') or LAB / '.runtime/kafka_2.13-4.2.2') / 'bin'

def env(path): return dict(l.split('=', 1) for l in path.read_text().splitlines() if '=' in l)
def load(): return json.loads(STATE.read_text())
def save(s): STATE.write_text(json.dumps(s))
def brokers(): return env(LAB / '.runtime' / f'{NAME}.env')['BS']
def free():
    with socket.socket() as s: s.bind(('127.0.0.1', 0)); return s.getsockname()[1]
def wide(text, width): text = str(text); return text + ' ' * max(0, width - sum(2 if '\u1100' <= c <= '\u11ff' or '\u3000' <= c <= '\ud7a3' or '\uff00' <= c <= '\uff60' else 1 for c in text))
def table(rows, widths):
    for r in rows: print(''.join(wide(c, w) for c, w in zip(r, widths)).rstrip(), flush=True)

# ---- DB ----
def sql(text, **values):
    """postgres 계정으로 묻기. 감사와 실습에만 써요. 서비스는 저마다 자기 계정을 써요."""
    args = [x for k, v in values.items() for x in ('-v', f'{k}={v}')]
    p = subprocess.run(['docker', 'exec', '-i', f'kf-pg-{NAME}', 'psql', '-qAtX', '-F', '\t', '-v', 'ON_ERROR_STOP=1', '-U', 'postgres', *args, 'lab'], input=text, capture_output=True, text=True)
    if p.returncode: raise RuntimeError(p.stderr.strip())
    return [l.split('\t') for l in p.stdout.splitlines()]
def one(text): return sql(text)[0][0]

# ---- 서비스 ----
def alive(pid):
    try: return 'moduta.jar' in Path(f'/proc/{pid}/cmdline').read_text() if Path('/proc').exists() else 'moduta.jar' in subprocess.run(['ps', '-o', 'args=', '-p', str(pid)], capture_output=True, text=True).stdout
    except OSError: return False
def start(name, *props, wait=True):
    """이름이 rewards-2면 rewards 역할을 하나 더 켜요."""
    s = load(); port = free(); log = Path(s['dir']) / f'{name}.log'; pg = env(LAB / '.runtime' / f'{NAME}-pg.env')
    values = dict(os.environ, MODUTA_KAFKA=brokers(), MODUTA_DB_URL=f"jdbc:postgresql://127.0.0.1:{pg['PG_PORT']}/lab", MODUTA_DB_PASSWORD=s['pw'], MODUTA_PORT=str(port))
    with log.open('ab') as out:
        p = subprocess.Popen(['java', '-Xmx192m', '-XX:+UseSerialGC', '-XX:TieredStopAtLevel=1', '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', f"-Djava.io.tmpdir={s['dir']}", '-jar', JAR, f"--spring.profiles.active={name.split('-')[0]}", *props],
                             stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, env=values, start_new_session=True)
    s['app'][name] = {'pid': p.pid, 'port': port}; save(s)
    if wait: ready(name)
def ready(name):
    a = load()['app'][name]
    for _ in range(300):
        try:
            if call('GET', name, '/actuator/health')[0] == 200: return
        except OSError: pass
        if not alive(a['pid']): break
        time.sleep(0.2)
    raise SystemExit(f"{name}이 켜지지 않았어요. {load()['dir']}/{name}.log 를 봐요")
def kill(name, how=signal.SIGKILL):
    a = load()['app'][name]
    if alive(a['pid']): os.kill(a['pid'], how)
    gone(name)
def gone(name, seconds=60):
    """그 서비스의 프로세스가 끝날 때까지 기다려요."""
    pid = load()['app'][name]['pid']
    for _ in range(seconds * 10):
        try: os.waitpid(pid, os.WNOHANG)
        except (ChildProcessError, OSError): pass
        if not alive(pid): return
        time.sleep(0.1)
    raise SystemExit(f'{name}이 아직 살아 있어요')
def call(method, name, path, body=None, **headers):
    """서비스의 HTTP API 부르기. (상태 번호, 답)"""
    port = load()['app'][name]['port'] if isinstance(name, str) else name
    req = urllib.request.Request(f'http://127.0.0.1:{port}{path}', method=method, data=json.dumps(body).encode() if body is not None else (b'' if method == 'POST' else None),
                                 headers={'Content-Type': 'application/json', **{k.replace('_', '-'): v for k, v in headers.items()}})
    try:
        with urllib.request.urlopen(req, timeout=30) as r: status, text = r.status, r.read().decode()
    except urllib.error.HTTPError as e: status, text = e.code, e.read().decode()
    try: return status, json.loads(text)
    except ValueError: return status, text

# ---- Kafka ----
def positions(group):
    """그룹이 저장한 위치. {'returns-0': 12}"""
    out = subprocess.run([KAFKA / 'kafka-consumer-groups.sh', '--bootstrap-server', brokers(), '--describe', '--offsets', '--group', group], capture_output=True, text=True).stdout
    rows = [l.split() for l in out.splitlines() if l.startswith(group + ' ')]
    return {f'{r[1]}-{r[2]}': (0 if r[3] == '-' else int(r[3]), int(r[4])) for r in rows}
def publish(topic, *pairs):
    """시험용으로 레코드를 직접 넣기. 서비스가 쓰는 길이 아니에요."""
    subprocess.run([KAFKA / 'kafka-console-producer.sh', '--bootstrap-server', brokers(), '--topic', topic, '--reader-property', 'parse.key=true', '--reader-property', 'key.separator=|'],
                   input=''.join(f'{k}|{v}\n' for k, v in pairs), text=True, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
def cluster(*args): subprocess.run([sys.executable, LAB / 'replicas/cluster.py', *map(str, args)], check=True, stdout=subprocess.DEVNULL)

# ---- 대사 ----
# #region reconcile
OWNERS = {     # 반납한 대여마다: 어디에 앉았나, 결과가 있나, 격리됐나
    '지급 원장': '''EXISTS (SELECT FROM rewards.payout p
        WHERE (p.tenant_id, p.ride_id) = (r.tenant_id, r.ride_id))''',
    '통계': '''EXISTS (SELECT FROM stats.counted c
        WHERE (c.tenant_id, c.ride_id) = (r.tenant_id, r.ride_id))''',
    '알림': '''EXISTS (SELECT FROM notify.message m
        WHERE (m.tenant_id, m.ride_id) = (r.tenant_id, r.ride_id)
          AND m.state <> 'READY')''',
}
def missing(owner):
    """결과가 없는 반납을, 마지막으로 보인 곳에 따라 나눠요."""
    at = positions(GROUPS[owner])       # 위치를 먼저 찍고
    return places(unfinished(owner), at)      # 결과를 나중에 물어요

def unfinished(owner):
    return sql(f"""
        SELECT coalesce(o.sent_to, ''), q.origin IS NOT NULL
        FROM rental.ride r JOIN rental.outbox o USING (event_id)
        LEFT JOIN rewards.quarantine q ON q.record_key = o.record_key
             AND q.state IN ('OPEN', 'SENT') AND '{owner}' = '지급 원장'
        WHERE r.state = 'RETURNED' AND NOT {OWNERS[owner]}""")

def places(left, at):
    count = dict.fromkeys(['편지함', '읽을 차례', '격리', '모름'], 0)
    for sent_to, held in left:
        partition, _, offset = sent_to.partition('@')
        if not sent_to: count['편지함'] += 1
        elif held == 't': count['격리'] += 1
        elif int(offset) >= at.get(partition, (0, 0))[0]: count['읽을 차례'] += 1
        else: count['모름'] += 1
    return count
# #endregion
def reconcile(show=True):
    total = int(one("SELECT count(*) FROM rental.ride WHERE state = 'RETURNED'")); rows = [['원본과 견줌', '반납', '끝남', '편지함', '읽을 차례', '격리', '모르는 것']]; bad = 0
    for owner in OWNERS:
        m = missing(owner); rows.append([owner, total, total - sum(m.values()), *m.values()]); bad += m['모름']
    behind = one('SELECT count(*) FROM rental.bike b LEFT JOIN maps.bike_view v USING (tenant_id, bike_id) WHERE v.version IS DISTINCT FROM b.version AND EXISTS (SELECT FROM rental.outbox o WHERE o.record_key = b.tenant_id || \':\' || b.bike_id)')
    ahead = one('SELECT count(*) FROM rental.bike b JOIN maps.bike_view v USING (tenant_id, bike_id) WHERE v.version > b.version')
    money = sql("SELECT count(*) FROM rewards.balance b WHERE points <> opening + coalesce((SELECT sum(points) FROM rewards.payout p WHERE (p.tenant_id, p.user_id) = (b.tenant_id, b.user_id)), 0)")[0][0]
    counted = one('SELECT coalesce(sum(returns), 0) - (SELECT count(*) FROM stats.counted) FROM stats.daily')
    if show:
        table(rows, [14, 8, 8, 9, 12, 8, 10])
        print(f'지도: 원본보다 뒤처진 자전거 {behind}대, 앞선 자전거 {ahead}대\n잔액이 원장과 다른 손님 {money}명, 통계 합계의 차이 {counted}', flush=True)
    return {'반납': total, '모름': bad, '남음': sum(sum(r[3:6]) for r in rows[1:]), '뒤처짐': int(behind), '틀린 잔액': int(money)}
def settle(seconds=60):
    """모두 따라잡을 때까지. 걸린 초를 돌려줘요."""
    t = time.monotonic()
    while time.monotonic() - t < seconds:
        # 편지함이 비고, 반납마다 세 결과(또는 격리)가 있고, 지도의 버전이 원본과 같으면 끝
        left = one(f"""SELECT (SELECT count(*) FROM rental.outbox WHERE sent_at IS NULL)
            + (SELECT count(*) FROM rental.ride r WHERE state = 'RETURNED' AND NOT ({OWNERS['통계']} AND {OWNERS['알림']}
                 AND ({OWNERS['지급 원장']} OR EXISTS (SELECT FROM rewards.quarantine q WHERE q.record_key = r.tenant_id || ':' || r.ride_id))))
            + (SELECT count(*) FROM rental.bike b JOIN maps.bike_view v USING (tenant_id, bike_id) WHERE v.version < b.version)""")
        if left == '0': return time.monotonic() - t
        time.sleep(0.2)
    raise SystemExit(f'{seconds}초 안에 따라잡지 못했어요')
def trace(tenant, ride): return sql((HERE / 'sql/trace.sql').read_text(), tenant=tenant, ride=ride)

# ---- 모두 ----
def up():
    if not JAR.exists(): raise SystemExit('먼저 빌드해요: (cd capstone && ./gradlew bootJar)')
    cluster('up'); subprocess.run([LAB / 'db/start.sh'], check=True, stdout=subprocess.DEVNULL)
    root = env(LAB / '.runtime' / f'{NAME}.env')['RUN']; logs = Path(root) / 'app'; logs.mkdir()
    pw = secrets.token_urlsafe(12); STATE.touch(0o600); save({'app': {}, 'dir': str(logs), 'pw': pw})
    sql((HERE / 'sql/schema.sql').read_text(), pw=pw); sql((HERE / 'sql/seed.sql').read_text())
    for r in ROLES[:2]: start(r, wait=False)
    for r in ROLES[:2]: ready(r)
    for r in ROLES[2:]: start(r, wait=False)
    for r in ROLES[2:]: ready(r)
def down():
    if STATE.exists():
        for name, a in load()['app'].items():
            if alive(a['pid']): os.kill(a['pid'], signal.SIGTERM)
        for name in load()['app']: gone(name)
        STATE.unlink()
    subprocess.run([LAB / 'db/stop.sh'], stdout=subprocess.DEVNULL); cluster('down')

if __name__ == '__main__':
    os.environ.setdefault('LC_ALL', 'C.UTF-8'); what, *rest = sys.argv[1:] or ['help']
    if what == 'up': up(); what = 'status'
    if what == 'down': down()
    elif what == 'status': table([['서비스', '주소', '']] + [[n, f"127.0.0.1:{a['port']}", '켜짐' if alive(a['pid']) else '꺼짐'] for n, a in load()['app'].items()], [14, 20, 6])
    elif what == 'trace': table([['반납한 때부터(초)', '누가', '무엇을']] + trace(*rest), [20, 12, 40])
    elif what == 'reconcile': reconcile()
    elif what == 'kill': kill(*rest)
    elif what == 'start': start(*rest)
    else: print(__doc__)
