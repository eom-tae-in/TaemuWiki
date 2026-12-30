"""직원이 1초에 10번씩 위키를 열어요. 첫 중개소가 0.5초 안에 안 받으면 다음 중개소로 가요.   python3 work.py 초 출입증 중개소,중개소"""
import http.client, sys, threading, time
AT = {"edge-a": "192.0.2.11", "edge-b": "192.0.2.12"}
secs, pas, edges = int(sys.argv[1]), sys.argv[2], sys.argv[3].split(","); t0, rows = time.time(), []
def one():
    t = time.time()
    for e in edges:
        try:
            c = http.client.HTTPConnection(AT[e], 80, timeout=0.5); c.request("GET", "/", headers={"Host": "wiki.corp.example.com", "Authorization": pas}); ok = c.getresponse().status == 200; c.close()
            if ok: return rows.append((t - t0, time.time() - t, e))
        except OSError: pass
    rows.append((t - t0, time.time() - t, None))
ts = []
for i in range(secs * 10): time.sleep(max(0, t0 + i / 10 - time.time())); x = threading.Thread(target=one); x.start(); ts.append(x)
[x.join() for x in ts]; ms = lambda e: sorted(r[1] for r in rows if r[2] == e)
line = "".join("o" if all(r[2] for r in rows if s <= r[0] < s + 1) else "x" if not any(r[2] for r in rows if s <= r[0] < s + 1) else "/" for s in range(secs))
print(f"됨 {sum(bool(r[2]) for r in rows)}  실패 {sum(not r[2] for r in rows)}   1초마다 {line}   " + ", ".join(f"{e} {len(ms(e))}번 {ms(e)[len(ms(e)) // 2] * 1000:.0f}ms" for e in edges if ms(e)))
