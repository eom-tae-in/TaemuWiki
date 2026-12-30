"""load.py 길 초 초당_건수 [keep]    고르게 부르고 결과, 걸린 시간, 앱마다 받은 수를 세요. keep이면 연결 32개를 다시 써요"""
import collections, http.client, json, sys, threading, time
from concurrent.futures import ThreadPoolExecutor
path, secs, rate, keep = sys.argv[1], float(sys.argv[2]), int(sys.argv[3]), len(sys.argv) > 4
seen, by, took, lock, mine = collections.Counter(), collections.Counter(), [], threading.Lock(), threading.local()
def one(due):
    c = getattr(mine, "c", None) if keep else None
    try:
        if c is None: c = http.client.HTTPConnection("fare", timeout=5)
        c.request("GET", path); r = c.getresponse(); body = r.read(); out, who = str(r.status), json.loads(body).get("by") if r.status == 200 else None
        mine.c = c if keep else c.close()
    except Exception as e:
        out, who, mine.c = type(e).__name__, None, None
    with lock:
        seen[out] += 1; took.append(time.monotonic() - due)
        if who: by[who[-5:]] += 1
t0 = time.monotonic()
with ThreadPoolExecutor(32 if keep else 400) as pool:
    for i in range(int(secs * rate)):
        due = t0 + i / rate; time.sleep(max(0, due - time.monotonic())); pool.submit(one, due)
took.sort()
print(" ".join(f"{k}:{v}건" for k, v in sorted(seen.items())), f"| 가운데 {took[len(took)//2]*1000:.0f}ms, 느린 1% {took[int(len(took)*.99)]*1000:.0f}ms |", " ".join(f"{k}={v}" for k, v in sorted(by.items())))
