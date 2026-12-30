"""crowd.py people 50 7    50명이 같은 순간에 7번 자전거를 빌려요
crowd.py twice 7        한 사람이 같은 번호표(Idempotency-Key)로 두 번 눌러요. 그다음 새 번호표로 한 번 더요"""
import collections, sys, threading, uuid
sys.path.insert(0, "/ex/32-01")
from api import Phone
if sys.argv[1] == "people":
    n, bike, got, gate = int(sys.argv[2]), int(sys.argv[3]), collections.Counter(), threading.Barrier(int(sys.argv[2]))
    def go(i):
        p = Phone("mina" if i % 2 else "jun", timeout=20); p.login(); p.station(1); gate.wait()
        got[p.rent(bike)[0]] += 1
    ts = [threading.Thread(target=go, args=(i,)) for i in range(n)]
    for t in ts: t.start()
    for t in ts: t.join()
    print(f"{n}명이 동시에: 빌림(201) {got[201]}명, 이미 누가 탐(409) {got[409]}명", {k: v for k, v in got.items() if k not in (201, 409)} or "")
else:
    p, bike, key = Phone(), int(sys.argv[2]), str(uuid.uuid4())
    for when, k in (("처음", key), ("같은 번호표로 또", key), ("새 번호표로", str(uuid.uuid4()))):
        s, b, _ = p.rent(bike, k); print(f"{when:10} {s}  {b}")
