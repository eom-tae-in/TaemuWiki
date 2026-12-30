"""towns.py 1초의수 초    열 도시의 손님이 고르게 빌려요. 5초에 3번 도시의 서버가 멈춰요. 그동안 다른 손님은 1초에 두 번 반납해요"""
import collections, sys, threading, time, urllib.request
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec, kinds = int(sys.argv[1]), int(sys.argv[2]), ("3번 도시", "다른 도시", "반납")
knob = lambda q: urllib.request.urlopen("http://outside:9000/knob?" + q).read()
took, why, lock = collections.defaultdict(list), collections.Counter(), threading.Lock()
knob("name=city3"); boss = Phone(); Phone("jun").login()
rides = [boss.rent(30001 + 10 * i)[1]["id"] for i in range(2 * sec)]            # 미리 빌려 둔 것. 1초에 둘씩 반납해요

def go(kind, at, f):
    t = time.monotonic()
    try: s = f(Phone(timeout=10))[0]
    except Exception as e: s = type(e).__name__
    with lock:
        took[kind, at // 5].append((time.monotonic() - t, s in (200, 201)))
        if s not in (200, 201): why[kind, s] += 1

def start(kind, at, f): jobs.append(threading.Thread(target=go, args=(kind, at, f))); jobs[-1].start()

threading.stack_size(256 * 1024); jobs, stopped, t0 = [], False, time.monotonic()
for i in range(rate * sec):
    at, bike = i / rate, 10000 + i; time.sleep(max(0, t0 + at - time.monotonic()))
    if at >= 5 and not stopped: knob("name=city3&ms=600000"); stopped = True
    start("3번 도시" if bike % 10 == 3 else "다른 도시", int(at), lambda p, b=bike: p.rent(b))
    if i % (rate // 2) == 0 and rides: start("반납", int(at), lambda p, r=rides.pop(): p.back(r))
for j in jobs: j.join()
knob("name=city3"); print("된 것/모두, 가운데 시간" + "".join(f"{k:>14}" for k in kinds))
for w in range(sec // 5):
    row = [sorted(took[k, w]) or [(0, 0)] for k in kinds]
    print(f"{w * 5:3}에서 {w * 5 + 5}초         " + "".join(f"{sum(x[1] for x in v):6}/{len(v):<3} {v[len(v) // 2][0]:5.2f}s" for v in row))
print("안 된 까닭:", {f"{k} {s}": n for (k, s), n in why.items()} or "없음")
