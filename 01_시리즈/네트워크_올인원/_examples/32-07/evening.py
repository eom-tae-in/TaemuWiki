"""evening.py 1초의수 초    1초에 이만큼 빌리고, 같은 수만큼 반납해요. 5초에 결제 회사가 1초씩 느려져요"""
import collections, sys, threading, time, urllib.request
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec, kinds = int(sys.argv[1]), int(sys.argv[2]), ("빌리기", "반납")
knob = lambda q: urllib.request.urlopen("http://outside:9000/knob?" + q).read()
took, why, lock = collections.defaultdict(list), collections.Counter(), threading.Lock()
knob("name=pay"); boss = Phone(); Phone("jun").login()
rides = [boss.rent(30001 + i)[1]["id"] for i in range(rate * sec)]              # 미리 빌려 둔 것

def go(kind, at, f):
    t = time.monotonic()
    try: s = f(Phone(timeout=10))[0]
    except Exception as e: s = type(e).__name__
    with lock:
        took[kind, at // 5].append((time.monotonic() - t, s in (200, 201)))
        if s not in (200, 201): why[kind, s] += 1

def start(kind, at, f): jobs.append(threading.Thread(target=go, args=(kind, at, f))); jobs[-1].start()

threading.stack_size(256 * 1024); jobs, slow, t0 = [], False, time.monotonic()
for i in range(rate * sec):
    at = i / rate; time.sleep(max(0, t0 + at - time.monotonic()))
    if at >= 5 and not slow: knob("name=pay&ms=1000"); slow = True
    start("빌리기", int(at), lambda p, b=10001 + i: p.rent(b)); start("반납", int(at), lambda p, r=rides.pop(): p.back(r))
for j in jobs: j.join()
knob("name=pay"); print("된 것/모두, 가운데 시간" + "".join(f"{k:>14}" for k in kinds))
for w in range(sec // 5):
    print(f"{w * 5:3}에서 {w * 5 + 5}초         " + "".join(f"{sum(x[1] for x in v):6}/{len(v):<3} {v[len(v) // 2][0]:5.2f}s" for v in (sorted(took[k, w]) for k in kinds)))
print("안 된 까닭:", {f"{k} {s}": n for (k, s), n in why.items()} or "없음")
