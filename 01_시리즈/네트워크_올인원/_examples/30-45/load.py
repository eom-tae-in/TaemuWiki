"""손님이 1초에 정한 수만큼 와요(앞 손님의 답을 안 기다려요). 처음 4초는 0에서부터 늘려요.  load.py 포트 1초의수 초   2초마다 살아 있는 서버의 수(적을 때와 많을 때), 된 비율"""
import collections, csv, io, sys, threading, time, urllib.request
port, rate, sec = sys.argv[1], float(sys.argv[2]), int(sys.argv[3])
group, ok, all_, ups, t0 = {"80": "photo", "81": "photo_capped"}[port], collections.Counter(), collections.Counter(), collections.defaultdict(list), time.time()


def one(k):
    try: urllib.request.urlopen(f"http://lb:{port}/photo", timeout=3).read(); ok[k] += 1
    except Exception: pass


def watch():
    while True:
        rows = csv.DictReader(io.StringIO(urllib.request.urlopen("http://lb:90/;csv", timeout=2).read().decode()))
        ups[int(time.time() - t0) // 2].append(sum(r["# pxname"] == group and r["svname"].startswith("photo") and r["status"].startswith("UP") for r in rows)); time.sleep(0.2)


def show():
    for k in range(sec // 2):
        time.sleep(max(0, t0 + k * 2 + 5.2 - time.time())); u = ups[k] or [0]
        print(f"{k * 2:3}초부터  서버 {min(u)}~{max(u)}대  된 요청 {100 * ok[k] // max(1, all_[k]):3}%", flush=True)


threading.stack_size(256 * 1024); threading.Thread(target=watch, daemon=True).start(); s = threading.Thread(target=show); s.start(); n = 0
while (at := time.time() - t0) < sec:
    if n < rate * (at * at / 8 if at < 4 else at - 2): k = int(at) // 2; all_[k] += 1; threading.Thread(target=one, args=(k,), daemon=True).start(); n += 1
    else: time.sleep(0.001)
s.join()
