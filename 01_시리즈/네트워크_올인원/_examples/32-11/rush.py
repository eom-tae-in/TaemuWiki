"""rush.py 1초의수 초   앞 손님을 안 기다리고 계속 빌려요. 온 때를 5초씩 묶어, 어떻게 끝났는지 세요"""
import collections, itertools, random, sys, threading, time
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec = float(sys.argv[1]), int(sys.argv[2])
bikes, got, took, lock = itertools.count(random.randint(1, 40000)), collections.defaultdict(collections.Counter), collections.defaultdict(list), threading.Lock()
pool = [Phone("mina") for _ in range(64)]; pool[0].login()
def one(slot):
    with lock: p = pool.pop() if pool else Phone("mina")
    t = time.monotonic()
    try: s = p.rent(next(bikes) % 45000 + 1)[0]
    except Exception: s = 0
    d = time.monotonic() - t
    how = "1초 안에 빌림" if s == 201 and d <= 1 else "늦게 빌림" if s == 201 else "거절" if s == 503 else "실패"
    with lock: got[slot][how] += 1; took[slot].append(d); pool.append(p)
threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one, args=(int(i / rate) // 5 * 5,)); j.start(); jobs.append(j)
for j in jobs: j.join()
kinds = ("1초 안에 빌림", "늦게 빌림", "거절", "실패"); print("온 때  " + "  ".join(kinds) + "  가운데 걸린 시간")
for slot in sorted(got): v = sorted(took[slot]); print(f"{slot:2}초대  " + "  ".join(f"{got[slot][k]:{len(k) + 3}}" for k in kinds) + f"  {v[len(v) // 2]:6.2f}초")
