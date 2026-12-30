"""brain.py short|split    제어기. 스위치 셋의 상태를 모두 알고 길을 정해서 내려보내요"""
import json, socket, sys, threading, time
HOW, ME = sys.argv[1], {"s1": "10.9.0.11", "s2": "10.9.0.12", "s3": "10.9.0.13"}
VIA = {("s1", "s2"): "10.0.12.2", ("s2", "s1"): "10.0.12.1", ("s1", "s3"): "10.0.13.2", ("s3", "s1"): "10.0.13.1", ("s3", "s2"): "10.0.32.2", ("s2", "s3"): "10.0.32.1"}
WANT = [("s1", "s2", "10.2.0.10/32", 8), ("s1", "s2", "10.2.0.20/32", 8), ("s2", "s1", "10.1.0.0/24", 1)]       # 어디서 어디로, 받는 주소, Mbps
up, to, lock, t0 = {}, {}, threading.Lock(), time.monotonic()
def path(a, b, left, need):                                                     # 남은 자리가 있는 가장 짧은 길. 없으면 자리를 안 봐요
    for room in (need, 0):
        seen, line = {a}, [[a]]
        for p in line:
            if p[-1] == b: return p
            for x, y in VIA:
                if x == p[-1] and y not in seen and up.get(x, {}).get(y) and up.get(y, {}).get(x) and left[x, y] >= room: seen.add(y); line.append(p + [y])
def plan():
    left, rules = {k: 10 for k in VIA}, {s: {} for s in ME}
    for a, b, addr, mbps in WANT:
        p = path(a, b, left, mbps if HOW == "split" else 0)
        print(f"{time.monotonic() - t0:5.1f}초  {addr:13}", " → ".join(p) if p else "길 없음", flush=True)
        for x, y in zip(p or [], (p or [])[1:]): left[x, y] -= mbps; rules[x][addr] = VIA[x, y]
    for s, r in rules.items(): to[s].sendall((json.dumps({"routes": r}) + "\n").encode())
def hear(name):
    for line in to[name].makefile():
        with lock:
            up[name] = json.loads(line)["ports"]
            if len(up) == len(ME): plan()
for s, a in ME.items(): to[s] = socket.create_connection((a, 6653))
for t in [threading.Thread(target=hear, args=(s,)) for s in ME]: t.start()
