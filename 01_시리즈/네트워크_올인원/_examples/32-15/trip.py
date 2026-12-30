"""trip.py 1초의수 초 다시하는수    빌리고 반납해요. 5xx나 끊김이면 0.5~1.5초 뒤에 같은 번호로 다시 해요"""
import collections, itertools, random, sys, threading, time, uuid
sys.path.insert(0, "/ex/32-01")
from api import Phone
rate, sec, more = float(sys.argv[1]), float(sys.argv[2]), int(sys.argv[3])
bikes, got, took, lock = itertools.count(random.randint(1, 40000)), collections.Counter(), collections.defaultdict(list), threading.Lock()
lost = []; pool = [Phone("mina") for _ in range(64)]; pool[0].login()

def ask(kind, f, *a):
    t = time.monotonic()
    for turn in range(more + 1):
        if turn: time.sleep(0.5 + random.random())
        try: r = f(*a)
        except Exception: r = (0,)
        if r[0] in (200, 201): break
    with lock: got[kind, "실패" if r[0] not in (200, 201) else "다시 해서 됨" if turn else "바로 됨"] += 1; took[kind].append(time.monotonic() - t)
    return r

def one():
    with lock: p = pool.pop() if pool else Phone("mina")
    bike, key = next(bikes) % 45000 + 1, str(uuid.uuid4()); r = ask("빌리기", p.rent, bike, key)
    if r[0] not in (200, 201): lost.append((bike, key))
    else: ask("반납", p.back, r[1]["id"], random.randint(1, 3000))
    with lock: pool.append(p)

threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
for i in range(int(rate * sec)):
    time.sleep(max(0, t0 + i / rate - time.monotonic())); j = threading.Thread(target=one); j.start(); jobs.append(j)
for j in jobs: j.join()
for kind in ("빌리기", "반납"):
    v = sorted(took[kind]); print(kind, *(f"{how} {got[kind, how]}" for how in ("바로 됨", "다시 해서 됨", "실패")), f" 가운데 {v[len(v) // 2]:.2f}초, 가장 긴 {v[-1]:.2f}초", sep="  ")
if lost: time.sleep(3); print(f"실패로 본 빌리기 {len(lost)}건에 같은 번호로 물으니, 이미 빌려져 있던 것이 {sum(pool[0].rent(*x)[0] == 200 for x in lost)}건")
