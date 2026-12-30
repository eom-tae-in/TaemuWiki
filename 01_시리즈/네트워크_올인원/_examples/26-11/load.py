"""load.py 주소 초 초당_건수 [keep]    그 동안 고르게 부르고, 실패를 까닭과 시각으로 세요. keep이면 연결을 다시 써요"""
import collections, http.client, sys, threading, time
from concurrent.futures import ThreadPoolExecutor
host, secs, rate, keep = sys.argv[1], float(sys.argv[2]), int(sys.argv[3]), len(sys.argv) > 4
seen, when, lock, mine = collections.Counter(), collections.Counter(), threading.Lock(), threading.local()
def why(e): return {"RemoteDisconnected": "답 없이 끊김", "ConnectionRefusedError": "거부됨", "ConnectionResetError": "끊김(RST)", "TimeoutError": "시간 초과"}.get(type(e).__name__, type(e).__name__)
def one(due):
    c = getattr(mine, "c", None) if keep else None
    try:
        if c is None: c = http.client.HTTPConnection(host, timeout=2)
        c.request("GET", "/rides/7"); r = c.getresponse(); r.read(); out = "성공" if r.status == 200 else str(r.status)
        if keep: mine.c = c
        else: c.close()
    except Exception as e:
        out = why(e); mine.c = None
    with lock:
        seen[out] += 1
        if out != "성공": when[int(due - t0)] += 1
t0 = time.monotonic()
with ThreadPoolExecutor(64) as pool:
    for i in range(int(secs * rate)):
        due = t0 + i / rate; time.sleep(max(0, due - time.monotonic())); pool.submit(one, due)
print("  ".join(f"{k} {v}건" for k, v in sorted(seen.items(), key=lambda x: (x[0] != "성공", x[0]))))
if when: print("실패한 때(초: 건수)", " ".join(f"{s}:{n}" for s, n in sorted(when.items())))
