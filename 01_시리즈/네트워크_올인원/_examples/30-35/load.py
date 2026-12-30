"""손님이 1초에 정한 수만큼 와요(앞 손님의 답을 안 기다려요).  load.py 주소 1초의 수 초 묶음이름   4초마다 살아 있는 앱의 수(가장 적을 때), 된 것, 안 된 것, 가운데 손님이 걸린 시간을 적어요"""
import collections, csv, io, sys, threading, time, urllib.request
url, rate, sec, group = sys.argv[1], float(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
ok, bad, ups, t0 = collections.defaultdict(list), collections.Counter(), collections.defaultdict(list), time.time()

def one(at):
    k, t = int(at) // 4, time.time()
    try: urllib.request.urlopen(url, timeout=3).read(); ok[k].append(time.time() - t)
    except Exception: bad[k] += 1      # 3초를 넘기거나 502, 503

def watch():
    """0.5초마다 HAProxy의 화면에서 이 묶음의 살아 있는 앱을 세요"""
    while True:
        rows = csv.DictReader(io.StringIO(urllib.request.urlopen("http://lb:90/;csv", timeout=2).read().decode()))
        n = sum(r["# pxname"] == group and r["svname"].startswith("app") and r["status"].startswith("UP") for r in rows)
        ups[int(time.time() - t0) // 4].append(n); time.sleep(0.5)

threading.Thread(target=watch, daemon=True).start(); n = 0
while (at := time.time() - t0) < sec:
    if at >= n / rate: threading.Thread(target=one, args=(at,), daemon=True).start(); n += 1
    time.sleep(0.002)
time.sleep(3.2)
for k in range(sec // 4): print(f"{k * 4:3}초부터  앱 {min(ups[k])}대  됨 {len(ok[k]):3}  안 됨 {bad[k]:3}  걸린 시간 {sorted(ok[k])[len(ok[k]) // 2] if ok[k] else 0:.1f}초")
