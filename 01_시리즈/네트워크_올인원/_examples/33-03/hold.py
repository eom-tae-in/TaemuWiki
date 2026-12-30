"""한 연결을 붙들고 계속 묻는 손님과, 물을 때마다 새로 잇는 손님을 함께 돌려요.  python3 hold.py 주소 초"""
import http.client, sys, threading, time
host, secs = sys.argv[1], float(sys.argv[2]); t0 = time.time(); lines = []
def ask(c): c.request("GET", "/", headers={"Host": "bikes"}); return c.getresponse().read()
def run(name, keep):
    ok = bad = cut = 0; gap = 0.0; last = time.time(); c = None
    while time.time() - t0 < secs:
        try:
            c = c or http.client.HTTPConnection(host, 80, timeout=2); ask(c); ok += 1; gap = max(gap, time.time() - last); last = time.time()
            if not keep: c.close(); c = None
        except Exception as e:
            bad += 1; cut += keep; c.close(); c = None
            if not any(l.startswith(name) for l in lines): lines.append(f"{name}  처음 끊긴 때 {time.time()-t0:.1f}초  {type(e).__name__}")
        time.sleep(0.05)
    lines.append(f"{name}  답 {ok}  실패 {bad}  가장 오래 멈춘 시간 {gap:.1f}초")
ts = [threading.Thread(target=run, args=a) for a in (("붙들고 묻기", True), ("새로 잇기  ", False))]
[t.start() for t in ts]; [t.join() for t in ts]; print("\n".join(sorted(lines)))
