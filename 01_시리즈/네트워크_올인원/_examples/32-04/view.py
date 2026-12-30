"""view.py 1초의수 초 [대여소번호]   대여소를 고르게 불러요. 번호를 안 적으면 몇몇에 몰리게 3,000곳을 골라요. 답이 어디서 왔는지(X-From)도 세요"""
import collections, random, sys, threading, time
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec, only = float(sys.argv[1]), float(sys.argv[2]), int(sys.argv[3]) if len(sys.argv) > 3 else 0
took, where, pool, lock = collections.defaultdict(list), collections.Counter(), [Phone() for _ in range(64)], threading.Lock()
def one():
    with lock: p = pool.pop() if pool else Phone()
    t = time.monotonic()
    try: s, _, h = p.station(only or min(int(random.paretovariate(1)), 3000)); w = h["X-From"] if s == 200 else str(s)
    except Exception as e: w = type(e).__name__
    with lock: where[w] += 1; took[w].append(1000 * (time.monotonic() - t)); pool.append(p)
threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one); j.start(); jobs.append(j)
for j in jobs: j.join()
every = sorted(x for v in took.values() for x in v)
print(f"보기 {len(every)}번  P50 {every[len(every) // 2]:.0f}ms  P95 {every[int(len(every) * .95)]:.0f}ms")
for w, n in where.most_common(): v = sorted(took[w]); print(f"  {w:8} {n:5}번 {100 * n / len(every):5.1f}%  P50 {v[len(v) // 2]:5.0f}ms")
