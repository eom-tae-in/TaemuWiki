"""watch.py 보기 빌리기 초   1초에 정한 수만큼 보고 빌려요. 온 때를 5초씩 묶어, 0.5초 안에 됐는지, 늦었는지, 실패했는지 세요"""
import collections, itertools, random, sys, threading, time
sys.path.insert(0, "/ex/32-01")
from api import Phone
view, rent, sec = float(sys.argv[1]), float(sys.argv[2]), int(sys.argv[3])
bikes, got, took, lock = itertools.count(random.randint(1, 40000)), collections.Counter(), collections.defaultdict(list), threading.Lock()
pool = [Phone("mina") for _ in range(64)]; pool[0].login()
def one(kind, slot):
    with lock: p = pool.pop() if pool else Phone("mina")
    t = time.monotonic()
    try: s = p.station(random.randint(1, 3000))[0] if kind == "보기" else p.rent(next(bikes) % 45000 + 1)[0]
    except Exception: s = 0
    d = time.monotonic() - t; how = "실패" if s not in (200, 201) else "됨" if d <= 0.5 else "늦음"
    with lock: got[kind, slot, how] += 1; took[kind, slot].append(d); pool.append(p)
threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
def flow(kind, rate):
    for i in range(int(rate * sec)):
        time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one, args=(kind, int(i / rate) // 5 * 5)); j.start(); jobs.append(j)
flows = [threading.Thread(target=flow, args=a) for a in (("보기", view), ("빌리기", rent)) if a[1] > 0]
for f in flows: f.start()
for f in flows: f.join()
for j in jobs: j.join()
print("온 때   보기: 됨 늦음 실패 가운데      빌리기: 됨 늦음 실패 가운데")
for slot in range(0, sec, 5):
    line = f"{slot:2}초대 "
    for kind in ("보기", "빌리기"):
        v = sorted(took[kind, slot]) or [0]; line += "  ".join(f"{got[kind, slot, h]:5}" for h in ("됨", "늦음", "실패")) + f" {v[len(v) // 2]:6.2f}초      "
    print(line)
