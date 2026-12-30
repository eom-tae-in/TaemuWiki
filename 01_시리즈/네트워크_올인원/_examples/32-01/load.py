"""load.py 1초의수 초 [빌리는 비율%] [앞에서 몇 번 자전거부터]    앞 손님을 안 기다리고 고르게 불러요. 빌리는 손님은 빌리고 바로 반납해요"""
import collections, itertools, random, sys, threading, time
from api import Phone
rate, sec, rent = float(sys.argv[1]), float(sys.argv[2]), float(sys.argv[3]) if len(sys.argv) > 3 else 50
bikes = itertools.count(int(sys.argv[4]) if len(sys.argv) > 4 else random.randint(1, 30000))
took, bad, lock = collections.defaultdict(list), collections.Counter(), threading.Lock()
pool = [Phone("mina" if i % 2 else "jun") for i in range(64)]            # 연결을 다시 쓰는 휴대폰 64대
for p in pool[:2]: p.login()

def timed(kind, f, *a):
    t, r = time.monotonic(), None
    try: r = f(*a); fail = r[0] >= 400 and str(r[0])
    except Exception as e: fail = type(e).__name__
    with lock:
        took[kind].append((time.monotonic() - t) * 1000)
        if fail: bad[kind, fail] += 1
    return None if fail else r

def one():
    with lock: p = pool.pop() if pool else Phone(random.choice(("mina", "jun")))
    if random.random() * 100 < rent:
        r = timed("빌리기", p.rent, next(bikes) % 45000 + 1)
        if r: timed("반납", p.back, r[1]["id"], random.randint(1, 3000))
    else: timed("보기", p.station, min(int(random.paretovariate(1)), 3000))      # 몇몇 대여소에 몰려요
    with lock: pool.append(p)

threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one); j.start(); jobs.append(j)
for j in jobs: j.join()
for kind in ("보기", "빌리기", "반납"):
    v = sorted(took[kind])
    if v: print(f"{kind:4} {len(v):5}건  P50 {v[len(v) // 2]:6.0f}ms  P95 {v[int(len(v) * .95)]:6.0f}ms  P99 {v[int(len(v) * .99)]:6.0f}ms  실패", {k: n for (g, k), n in bad.items() if g == kind} or "없음")
