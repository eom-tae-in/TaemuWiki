"""0.4초마다 불러 답한 버전을 적어요: keep.py 호스트 계속|새로 초 → 때 버전"""
import http.client, sys, time
host, how, sec = sys.argv[1], sys.argv[2], float(sys.argv[3]); c = None; end = time.time() + sec
while time.time() < end:
    try:
        if c is None or how == '새로': c = http.client.HTTPConnection(host, timeout=3)
        c.request('GET', '/who'); print(f'{time.time():.2f}', c.getresponse().read().decode().split()[0], flush=True)
    except Exception: c = None; print(f'{time.time():.2f}', '끊김', flush=True)
    time.sleep(0.4)
