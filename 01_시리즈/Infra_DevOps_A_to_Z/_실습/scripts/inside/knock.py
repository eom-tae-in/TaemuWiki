"""이용자 흉내: 지도를 1초에 열 번, 대여를 1초에 한 번. 멈추라는 파일이 생기면 "지도 실패/요청<탭>대여 실패/요청<탭>못 쓴 시간"을 한 줄로 적어요."""
import json, os, sys, threading, time, urllib.error, urllib.request, uuid
door, stop = sys.argv[1:3]; O = urllib.request.build_opener(urllib.request.ProxyHandler({})); got = {'map': [], 'ride': []}; run = uuid.uuid4().hex[:6]
def ask(path, body=None, key=None):
    h = {'Host': 'api.moduta.example', 'Content-Type': 'application/json'} | ({'Idempotency-Key': key} if key else {})
    try:
        with O.open(urllib.request.Request(door + path, data=json.dumps(body).encode() if body else None, headers=h), timeout=6) as r: return r.status
    except urllib.error.HTTPError as e: return e.code
    except Exception: return 0
def one(kind, *a): t = time.time(); got[kind].append((t, ask(*a), time.time()))
i = 0; jobs = []
while not os.path.exists(stop):
    jobs.append(threading.Thread(target=one, args=('map', '/api/bikes/B17')))
    if i % 10 == 0: n = i // 10; jobs.append(threading.Thread(target=one, args=('ride', '/api/rides', {'userId': f'V{n % 400 + 1}', 'region': 'A', 'bikeId': f'L{(n * 7 + int(run, 16)) % 399 + 1}'}, f'{run}-{n}')))
    [j.start() for j in jobs if j.ident is None]; i += 1; time.sleep(0.1)
[j.join() for j in jobs]
bad = {k: [x for x in v if x[1] not in (200, 202, 409)] for k, v in got.items()}; when = sorted(x[0] for v in bad.values() for x in v)      # 409는 이미 나간 자전거라 실패가 아니에요
print(f"{len(bad['map'])}/{len(got['map'])}\t{len(bad['ride'])}/{len(got['ride'])}\t{f'{when[-1] - when[0]:.0f}초' if when else '없음'}")
