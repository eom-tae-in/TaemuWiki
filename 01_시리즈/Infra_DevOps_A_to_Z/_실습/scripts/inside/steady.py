"""주소 하나를 1초에 n번, s초 동안 불러요. 부른 때, 코드, 걸린 시간을 한 줄씩 남겨요: steady.py 주소 n s [기다릴 초]"""
import concurrent.futures as cf, sys, threading, time, urllib.error, urllib.request
url, rate, sec = sys.argv[1], int(sys.argv[2]), float(sys.argv[3]); op = urllib.request.build_opener(urllib.request.ProxyHandler({})); lock = threading.Lock(); wait = float((sys.argv + [10])[4])
def one(at):
    time.sleep(max(0, at - time.time())); t = time.time()
    try: c = op.open(url, timeout=wait).status
    except urllib.error.HTTPError as e: c = e.code
    except Exception as e: c = '끊김'
    with lock: print(f'{t:.3f} {c} {time.time() - t:.3f}', flush=True)
s = time.time() + 0.2
with cf.ThreadPoolExecutor(64) as ex: list(ex.map(one, [s + i / rate for i in range(int(rate * sec))]))
