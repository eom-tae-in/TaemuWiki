"""n명이 쉬지 않고 s초 동안 불러요(답을 받으면 바로 다시): closed.py 주소 n s → 1초당 성공, 95% 시간(ms), 실패 수"""
import sys, threading, time, urllib.request
url, n, sec = sys.argv[1], int(sys.argv[2]), float(sys.argv[3]); ok, bad = [], []; stop = time.time() + sec
def go():
    while time.time() < stop:
        t = time.time()
        try: urllib.request.urlopen(url, timeout=10).read(); ok.append(time.time() - t)
        except Exception: bad.append(1); time.sleep(0.05)
T = [threading.Thread(target=go) for _ in range(n)]; [t.start() for t in T]; [t.join() for t in T]
ok.sort(); print(f'{len(ok) / sec:.0f}', f'{ok[int(len(ok) * .95)] * 1000:.0f}' if ok else '-', len(bad), sep='\t')
