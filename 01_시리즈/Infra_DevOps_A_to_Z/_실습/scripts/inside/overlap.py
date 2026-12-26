"""A 지역에 요청을 몰고, 20초 뒤 새 버전을 올려요. 0.7초마다 Pod의 상태와 DB 연결을 세요."""
import collections, json, os, subprocess as sp, sys, threading, time, urllib.request, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2])); from table import flush
door, kcap = sys.argv[1:3]; O = urllib.request.build_opener(urllib.request.ProxyHandler({})); stop = threading.Event(); lat = []; T0 = time.time(); now = lambda: time.time() - T0
def get(path):
    t = time.time()
    try:
        with O.open(urllib.request.Request(door + path, headers={'Host': 'api.moduta.example'}), timeout=6) as r: r.read(); ok = r.status == 200
    except Exception: ok = False
    return t - T0, (time.time() - t) * 1000, ok
A = []
def crowd():
    while not stop.is_set(): A.append(get('/api/regions/A/bikes/B17')); time.sleep(CALM)
def other():
    while not stop.is_set(): lat.append(get('/api/regions/B/bikes/B17')); time.sleep(0.1)
CALM = 0.02
k = lambda *a: sp.run(['kubectl', '-n', 'moduta', *a], capture_output=True, text=True).stdout
def look():
    pods = json.loads(k('get', 'pod', '-l', 'app=api', '-o', 'json') or '{"items":[]}')['items']; c = collections.Counter()
    for p in pods:
        ready = any(x['type'] == 'Ready' and x['status'] == 'True' for x in p['status'].get('conditions', []))
        c['종료 중' if p['metadata'].get('deletionTimestamp') else '준비됨' if ready else '시작 중'] += 1
    db = int(k('exec', 'db-0', '--', 'psql', '-U', 'moduta', '-Atc', "select count(*) from pg_stat_activity where application_name like 'api-%'").strip() or 0)
    hpa = json.loads(k('get', 'hpa', 'api', '-o', 'json')); return now(), c, db, hpa['status'].get('desiredReplicas', 0)
threading.Thread(target=other, daemon=True).start(); time.sleep(8); S = [look()]; calm = len(lat)
ths = [threading.Thread(target=crowd, daemon=True) for _ in range(24)]; [t.start() for t in ths]; start = now(); push = None
while now() < start + 170:
    if push is None and (S[-1][3] > 2 or now() > start + 60): sp.run([kcap, 'set', 'RELEASE_ID=r4']); push = sp.Popen([kcap, 'push', 'r4: 몰리는 동안 배포'], stdout=sp.PIPE, text=True); at = now()
    S.append(look()); time.sleep(0.5)
    if push and push.poll() is not None and now() > at + 25: break
stop.set(); push.wait(); time.sleep(1)
rows = [['때', '준비됨', '시작 중', '종료 중', 'HPA가 원하는 수', 'API의 DB 연결']]; seen = None
for t, c, db, want in S:
    key = (c['준비됨'], c['시작 중'], c['종료 중'], want)
    if key != seen: rows.append([f'{t - start:.0f}초' if t > start else '몰리기 전', *map(str, key), f'{db}개']); seen = key
flush(rows); print('\n[셈]'); big = max(S, key=lambda s: sum(s[1].values())); most = max(s[2] for s in S); p95 = lambda xs: sorted(xs)[int(len(xs) * .95)]
print(f'새 버전을 올린 때: {at - start:.0f}초. 배포는 {"끝남" if push.returncode == 0 else "막힘"}'); print(f'Pod가 가장 많을 때 {sum(big[1].values())}개 → 연결의 천장 {sum(big[1].values())} × 12 = {sum(big[1].values()) * 12}\n실제로 가장 많았던 연결 {most}개, 예산 144개')
print(f'A 지역의 요청 {len(A):,}번 가운데 실패 {sum(not a[2] for a in A)}번'); print(f'B 지역의 95번째 백분위: 평소 {p95([x[1] for x in lat[:calm]]):.0f}ms, 겹친 동안 {p95([x[1] for x in lat[calm:]]):.0f}ms, 실패 {sum(not x[2] for x in lat)}번')
