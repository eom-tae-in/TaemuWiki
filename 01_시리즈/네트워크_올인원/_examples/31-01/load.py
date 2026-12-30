"""load.py 1초의수 초 [빌리기의 비율%]    앞 손님의 답을 안 기다리고 고르게 불러요. 끝나면 경로마다 수, P50, P95, P99(ms), 실패"""
import collections, http.client, random, sys, threading, time
rate, sec, rent = float(sys.argv[1]), float(sys.argv[2]), float(sys.argv[3]) if len(sys.argv) > 3 else 50
took, bad, lock, t0 = collections.defaultdict(list), collections.Counter(), threading.Lock(), time.monotonic()


def one(kind, bike):
    t = time.monotonic()
    try:
        c = http.client.HTTPConnection("front", timeout=10)
        c.request("POST", f"/rentals/{bike}") if kind == "빌리기" else c.request("GET", f"/bikes/{bike}")
        r = c.getresponse(); r.read(); c.close(); fail = r.status >= 500 and str(r.status)
    except Exception as e: fail = type(e).__name__
    with lock:
        took[kind].append((time.monotonic() - t) * 1000)
        if fail: bad[kind, fail] += 1


threading.stack_size(256 * 1024); jobs = []
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic()))
    j = threading.Thread(target=one, args=("빌리기" if random.random() * 100 < rent else "보기", random.randint(1, 100))); j.start(); jobs.append(j)
for j in jobs: j.join()
for kind, v in sorted(took.items()):
    v.sort(); print(f"{kind:4} {len(v):5}건  P50 {v[len(v) // 2]:6.0f}ms  P95 {v[int(len(v) * .95)]:6.0f}ms  P99 {v[int(len(v) * .99)]:6.0f}ms  실패", {k: n for (g, k), n in bad.items() if g == kind} or "없음")
