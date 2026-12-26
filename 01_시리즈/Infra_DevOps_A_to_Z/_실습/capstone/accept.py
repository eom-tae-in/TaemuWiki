"""인수 시나리오. 켜 둔 통합 프로젝트에 진짜 요청을 보내고, DB와 장치의 기록까지 맞춰요.
    python3 accept.py compose            모두
    python3 accept.py compose lost late  고른 것만
    python3 accept.py k8s                쿠버네티스에 켠 것(./kcap up)에
    python3 accept.py host               프로세스로 바로 켠 것(./host up)에
"""
import concurrent.futures as cf, json, os, subprocess, sys, time, urllib.error, urllib.request, uuid
HERE = os.path.dirname(os.path.abspath(__file__))

def call(method, url, body=None, headers=None, timeout=8):
    req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body is not None else (b'' if method == 'POST' else None), headers={'Content-Type': 'application/json', **getattr(X, 'headers', {}), **(headers or {})})
    try:
        with OPEN.open(req, timeout=timeout) as r: return r.status, r.read().decode()
    except urllib.error.HTTPError as e: return e.code, e.read().decode()
    except Exception as e: return 0, type(e).__name__
OPEN = urllib.request.build_opener(urllib.request.ProxyHandler({}))

class Compose:
    edge = f'http://127.0.0.1:{os.environ.get("EDGE_PORT", "18090")}'
    def run(self, *a, **k): return subprocess.run([f'{HERE}/cap', *a], capture_output=True, text=True, **k)
    def sql(self, q): return self.run('sql', q).stdout.strip()
    def inside(self, who, path, method='GET'): return self.run('dc', 'exec', '-T', 'edge', 'curl', '-s', '-X', method, f'http://{who}:8080{path}').stdout.strip()
    def faults(self):      # 일부러 죽는 기능은 이 실습의 api-r1에만 켜요
        os.environ['LAB_FAULTS'] = 'true'; self.start('api-r1')
        until(lambda: 'A:B17' in self.inside('api-r1', '/api/bikes/B17'), 60); self.run('dc', 'exec', '-T', 'edge', 'nginx', '-s', 'reload')
    def start(self, who): self.run('dc', 'up', '-d', '--no-deps', who)
    def restart(self, who): self.run('dc', 'restart', '-t', '0', who)
    def stop(self, who): self.run('dc', 'stop', '-t', '0', who)

class Host:                    # 컨테이너 없이 프로세스로 켠 것 (./host up)
    edge = 'http://127.0.0.1:19080'
    def run(self, *a): return subprocess.run([f'{HERE}/host', *a], stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True).stdout.strip()
    def sql(self, q): return self.run('sql', q)
    def inside(self, who, path, method='GET'): return call(method, f'http://127.0.0.1:{self.run("port", who)}{path}')[1].strip()
    def faults(self): pass
    def start(self, who): self.run('start', who); self.run('ready', who)
    def restart(self, who): self.run('kill', who); time.sleep(0.5); self.start(who)

def until(f, sec=20):
    end = time.time() + sec
    while time.time() < end:
        v = f()
        if v: return v
        time.sleep(0.3)
    return f()

def ride(key, user, bike, region='A', **h): return call('POST', X.edge + '/api/rides', {'userId': user, 'region': region, 'bikeId': bike}, {'Idempotency-Key': key, **h})
def status(ride_id): return X.sql(f"select r.status || ' ' || c.status from rides r join commands c on c.ride_id = r.id where r.id = '{ride_id}'")
def event(e, ride_id, spot='S1', region='A'): return call('POST', X.edge + '/api/returns', {'eventId': e, 'region': region, 'rideId': ride_id, 'spot': spot})
def opened(region, bike): return json.loads(X.inside('device', '/device/opened')).get(f'{region}:{bike}', '0')
ok = []
def check(what, got, want): ok.append(got == want); print(f'  {"✓" if got == want else "✕"} {what}: {got}' + ('' if got == want else f' (기대 {want})'))

def base():
    """정상 기준: A와 B의 B17은 다른 자전거예요"""
    check('A의 B17', call('GET', X.edge + '/api/regions/A/bikes/B17')[1].split(' ', 1)[1], 'A:B17 AVAILABLE v7')
    check('B의 B17', call('GET', X.edge + '/api/regions/B/bikes/B17')[1].split(' ', 1)[1], 'B:B17 AVAILABLE v3')
    check('U1의 포인트', call('GET', X.edge + '/api/users/U1/points')[1], '{"points":1000}')
    check('바깥에서 부른 /actuator/health', call('GET', X.edge + '/actuator/health')[0], 404)

def lost():
    """응답 유실: DB에 저장한 직후 앱이 죽고, 이용자는 같은 키로 다시 눌러요"""
    X.faults(); until(lambda: call('GET', X.edge + '/api/bikes/B17')[0] == 200)
    first = ride('K1', 'U1', 'B17', **{'X-Lab-Fault': 'die-after-commit'})
    check('이용자가 본 첫 답', '실패' if first[0] in (0, 502, 503, 504) else '성공', '실패'); print(f'    이용자가 본 것: {first[0] or first[1]}')
    X.start('api-r1')
    again = until(lambda: (lambda r: r if r[0] == 202 else None)(ride('K1', 'U1', 'B17')), 60); rid = json.loads(again[1])['id']; print(f'    다시 누르니 {again[0]}, 대여 {rid}')
    check('A:B17의 대여 수', X.sql("select count(*) from rides where region='A' and bike_id='B17'"), '1')
    check('장치에 보낼 명령 수', X.sql(f"select count(*) from commands where ride_id='{rid}'"), '1')
    check('대여와 명령의 상태', until(lambda: status(rid) == 'RIDING CONFIRMED' and status(rid)), 'RIDING CONFIRMED')
    check('자물쇠가 열린 횟수', opened('A', 'B17'), '1')
    return rid

def late():
    """장치 결과 모름: 자물쇠는 열렸는데 답이 늦어요. 그동안 다른 사람에게 주면 안 돼요"""
    X.inside('device', '/device/lab?delayMs=8000', 'POST'); rid = json.loads(ride('K2', 'U2', 'B18')[1])['id']
    check('답이 늦는 동안', until(lambda: (lambda s: s if 'CHECKING' in s else None)(status(rid)), 15), 'CHECKING UNKNOWN')
    check('다른 사람의 요청', ride('K3', 'V1', 'B18')[1], '{"error":"BIKE_NOT_AVAILABLE"}')
    X.inside('device', '/device/lab?delayMs=0', 'POST')
    check('물어본 뒤', until(lambda: (lambda s: s if s == 'RIDING CONFIRMED' else None)(status(rid)), 60), 'RIDING CONFIRMED')
    check('자물쇠가 열린 횟수', opened('A', 'B18'), '1')

def reward():
    """보상 소비자 재시작: 지급하고 죽고, 같은 사건이 다시 오고, 번호가 다른 같은 반납도 와요"""
    rid = X.sql("select id from rides where user_id='U1' and idem_key='K1'") or lost()
    until(lambda: status(rid) == 'RIDING CONFIRMED')
    check('E1을 받음', event('E1', rid)[0], 202); until(lambda: X.sql("select status from return_events where id='E1'") == 'DONE'); X.restart('worker')
    check('E1이 다시 옴', json.loads(event('E1', rid)[1])['result'], 'ALREADY_HAVE')
    check('번호가 다른 E2', json.loads(event('E2', rid)[1])['result'], 'ACCEPTED')
    check('번호는 같은데 내용이 다른 E1', event('E1', rid, 'S9')[0], 409)
    check('E2까지 처리', until(lambda: X.sql("select status from return_events where id='E2'") == 'DONE' and 'DONE', 40), 'DONE')
    check('지급 원장', X.sql(f"select count(*) || '건 ' || sum(points) || '점' from ledger where ride_id='{rid}'"), '1건 200점')
    check('U1의 포인트', call('GET', X.edge + '/api/users/U1/points')[1], '{"points":1200}')

def surge():
    """AI 폭주: 사진 검사 60개가 몰려도 대여는 빨라야 해요"""
    def timed(f): t = time.time(); r = f(); return r, int((time.time() - t) * 1000)
    p95 = lambda xs: sorted(xs)[max(0, int(len(xs) * .95) - 1)]
    N = uuid.uuid4().hex[:6]; bikes = iter(X.sql("select id from bikes where region='A' and status='AVAILABLE' and id like 'L%' and id not like 'L4__' order by random() limit 80").split())
    for i in range(15): ride(f'{N}w{i}', f'V{i+80}', next(bikes))                      # 막 켜진 앱을 데워요. 재지 않아요
    calm = [timed(lambda: ride(f'{N}c{i}', f'V{i+1}', next(bikes)))[1] for i in range(20)]
    with cf.ThreadPoolExecutor(30) as x:
        photos = [x.submit(call, 'POST', X.edge + '/api/photos/check?region=B') for _ in range(60)]
        busy = [timed(lambda: ride(f'{N}b{i}', f'V{i+50}', next(bikes))) for i in range(20)]; said = [json.loads(p.result()[1]) for p in photos]
    print(f'    사진 검사 60개: 바로 끝남 {sum("why" not in s for s in said)}, 자리가 없어 나중에 {sum(s.get("why") == "AI_BUSY" for s in said)}, 늦어서 나중에 {sum(s.get("why") == "AI_LATE" for s in said)}')
    print(f'    대여의 95번째 백분위: 평소 {p95(calm)}ms, 몰릴 때 {p95([b[1] for b in busy])}ms')
    check('몰릴 때 대여가 모두 받아짐', sum(b[0][0] == 202 for b in busy), 20)

def books():
    """장부 맞추기: 업무의 약속이 깨진 줄이 0이어야 해요"""
    for name, q in [l.split('|', 1) for l in open(f'{HERE}/reconcile.sql', encoding='utf-8').read().split('\n') if '|' in l and not l.startswith('--')]: check(name.strip(), X.sql(q.strip()), '0')

ALL = {f.__name__: f for f in (base, lost, late, reward, surge, books)}
if __name__ == '__main__':
    where, *names = sys.argv[1:] or ['compose']
    if where == 'compose': X = Compose()
    elif where == 'host': X = Host()
    else:
        import importlib; X = importlib.import_module('accept_k8s').K8s()
    for n in names or ALL: print(f'[{ALL[n].__doc__}]'); ALL[n](); print()
    print(f'확인 {len(ok)}개 가운데 통과 {sum(ok)}개'); sys.exit(not all(ok))
