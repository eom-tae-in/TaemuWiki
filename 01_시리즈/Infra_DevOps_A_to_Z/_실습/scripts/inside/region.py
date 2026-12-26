"""두 지역의 요청을 함께 보내요: region.py 주소 초. A의 사진 검사가 5초부터 몰리고, B는 늘 지도와 점수를 봐요. 1초마다 한 줄씩"""
import collections, concurrent.futures as cf, json, sys, threading, time, urllib.error, urllib.request
base, sec = sys.argv[1], int(sys.argv[2]); rows, lock = [], threading.Lock()
def one(at, who, path, post=False):
    time.sleep(max(0, at - time.time())); t = time.time()
    q = urllib.request.Request(base + path, data=b'' if post else None, method='POST' if post else 'GET')
    try: r = urllib.request.urlopen(q, timeout=5); c, body = r.status, r.read()
    except urllib.error.HTTPError as e: c, body = e.code, b''
    except Exception: c, body = 0, b''
    with lock: rows.append((who, at - t0, c, time.time() - t, b'LATER' in body))
t0 = time.time() + 0.5
jobs = [(t0 + i / 20, 'B 지도', '/api/regions/B/bikes/B17') for i in range(20 * sec)] + [(t0 + i / 5, 'B 점수', '/api/users/U1/points') for i in range(5 * sec)]
jobs += [(t0 + 5 + i / 60, 'A 사진', '/api/photos/check?region=A', True) for i in range(60 * (sec - 15))]
with cf.ThreadPoolExecutor(400) as ex: list(ex.map(lambda j: one(*j), sorted(jobs)))
json.dump(rows, open('/tmp/rows.json', 'w'))
