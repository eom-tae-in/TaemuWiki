"""look.py 1초의수 초   대여소를 보고, 걸린 시간과 '30분 뒤 예상'이 붙어 온 비율을 적어요"""
import collections, json, random, sys, threading, time
from urllib.request import urlopen
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec = float(sys.argv[1]), float(sys.argv[2])
took, got, pool, lock = [], collections.Counter(), [Phone() for _ in range(64)], threading.Lock()
asked = lambda: json.load(urlopen("http://outside:9000/seen"))["ai"]
def one():
    with lock: p = pool.pop() if pool else Phone()
    t = time.monotonic()
    try: s, body, _ = p.station(random.randint(1, 3000)); w = "예상 있음" if s == 200 and "soon" in str(body) else "예상 없음" if s == 200 else str(s)
    except Exception as e: w = type(e).__name__
    with lock: got[w] += 1; took.append(1000 * (time.monotonic() - t)); pool.append(p)
threading.stack_size(256 * 1024); jobs, before, t0 = [], asked(), time.monotonic()
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one); j.start(); jobs.append(j)
for j in jobs: j.join()
took.sort(); n = len(took)
print(f"P50 {took[n // 2]:.0f}ms  P95 {took[int(n * .95)]:.0f}ms  " + "  ".join(f"{w} {100 * c / n:.0f}%" for w, c in got.most_common()) + f"  예측 서버에 {asked() - before}번")
