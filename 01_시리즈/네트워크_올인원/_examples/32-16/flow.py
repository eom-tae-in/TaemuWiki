"""flow.py 초 [보기] [빌리기] [로그인]    1초에 정한 수만큼 하고, 1초마다 된 비율을 그려요. 마지막 줄은 안 된 때가 언제부터 언제까지인지예요"""
import collections, itertools, json, random, sys, threading, time, uuid
sys.path.insert(0, "/ex/32-01")
from api import Phone
sec = int(sys.argv[1]); rate = dict(zip(("보기", "빌리기", "로그인"), [float(x) for x in sys.argv[2:5]] or (60, 10, 2)))
bikes, ok, all_, took, lock = itertools.count(random.randint(1, 40000)), collections.Counter(), collections.Counter(), collections.defaultdict(list), threading.Lock()
pool = [Phone("mina") for _ in range(64)]; pool[0].login(); rented = [0]
JOB = {"보기": lambda p, key: p.station(random.randint(1, 3000)), "빌리기": lambda p, key: p.rent(next(bikes) % 45000 + 1, key),
       "로그인": lambda p, key: p.call("POST", "/login", json.dumps({"user": "mina", "password": "mina-pw"}), {"Content-Type": "application/json"})}
seen = open("/tmp/seen", "w")                                                                # '빌렸어요'를 들은 대여의 번호
def one(kind, slot):
    with lock: p = pool.pop() if pool else Phone("mina")
    key = str(uuid.uuid4())
    t = time.monotonic()
    try: good = JOB[kind](p, key)[0] in (200, 201)
    except Exception: good = False
    with lock:
        all_[kind, slot] += 1; ok[kind, slot] += good; took[kind].append((slot, time.monotonic() - t)); pool.append(p)
        if good and kind == "빌리기": rented[0] += 1; print(key, file=seen)
print(time.strftime("%T"), "시작", flush=True)
threading.stack_size(256 * 1024); jobs, t0 = [], time.monotonic()
def run(kind):
    for i in range(int(rate[kind] * sec)):
        time.sleep(max(0, t0 + i / rate[kind] - time.monotonic())); j = threading.Thread(target=one, args=(kind, int(i / rate[kind]))); j.start(); jobs.append(j)
runs = [threading.Thread(target=run, args=(k,)) for k in rate if rate[k] > 0]
for r in runs: r.start()
for r in runs: r.join()
for j in jobs: j.join()
print("1초마다 된 비율: O 모두, o 절반 넘게, . 절반까지, X 하나도")
for kind in rate:
    if not rate[kind]: continue
    share = [ok[kind, s] / max(1, all_[kind, s]) for s in range(sec)]; bad = [s for s in range(sec) if share[s] < 1]
    print(f"{kind:4}", "".join("O" if x == 1 else "o" if x > 0.5 else "." if x else "X" for x in share), f" 안 된 수 {sum(all_[kind, s] - ok[kind, s] for s in range(sec))} / {sum(all_[kind, s] for s in range(sec))},", f"{bad[0]}초부터 {bad[-1] + 1}초까지" if bad else "내내 됨")
seen.close(); print("'빌렸어요'를 본 손님", rented[0])
