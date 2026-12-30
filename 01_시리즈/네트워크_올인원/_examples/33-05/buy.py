"""손님들. 1초에 40번씩 주문해요. 처음 문이 안 되면 다음 문으로 가요.   python3 buy.py 초 방법 문,문"""
import http.client, sys, threading, time, uuid
AT = {"aws": "198.51.100.20", "gcp": "192.0.2.20"}
secs, way, doors = float(sys.argv[1]), sys.argv[2], sys.argv[3].split(","); t0, rows, told = time.time(), [], []
def one(i):
    t = time.time(); me = f"{int(t0)}-{i}"
    for d in doors:
        try:
            c = http.client.HTTPConnection(AT[d], 80, timeout=0.7); c.request("GET", f"/buy?way={way}&id={me}"); r = c.getresponse(); r.read(); c.close()
            if r.status == 200: told.append(me); return rows.append((t - t0, time.time() - t, d))
        except OSError: pass
    rows.append((t - t0, time.time() - t, None))
ts = []
for i in range(int(secs * 40)):
    time.sleep(max(0, t0 + i / 40 - time.time())); x = threading.Thread(target=one, args=(i,)); x.start(); ts.append(x)
[x.join() for x in ts]; good = sorted(r[1] for r in rows if r[2])
line = "".join("o" if all(r[2] for r in rows if s <= r[0] < s + 1) else "x" if not any(r[2] for r in rows if s <= r[0] < s + 1) else "/" for s in range(int(secs)))
print(f"{way:6} 됨 {len(good)}  실패 {len(rows) - len(good)}  가운데 {good[len(good) // 2] * 1000 if good else 0:.0f}ms   1초마다 {line}   답한 곳 " + ", ".join(f"{d} {sum(r[2] == d for r in rows)}" for d in doors))
