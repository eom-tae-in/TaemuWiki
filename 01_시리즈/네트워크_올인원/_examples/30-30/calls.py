"""대여점 80곳이 같은 열쇠로 외부 API를 한 번씩 불러요.  calls.py once | retry | spread 초 | pace 번
once: 모두 동시에, 다시 안 함.  retry: 429면 Retry-After만큼 기다렸다가 다시.  spread: 정한 초 안에 흩어져 시작하고, 다시 할 때도 흩어요.  pace: 한 줄로 서서 1초에 정한 번수만"""
import random, sys, threading, time, urllib.error, urllib.request
how, n = sys.argv[1], float(sys.argv[2]) if len(sys.argv) > 2 else 0
seen, lock, t0 = [], threading.Lock(), time.time()

def call():
    """한 번 부르고 (상태 코드, 기다리라는 초)를 돌려줘요"""
    try: code, wait = urllib.request.urlopen(urllib.request.Request("http://gate/health", headers={"X-Key": "us"}), timeout=10).status, 0
    except urllib.error.HTTPError as e: code, wait = e.code, int(e.headers.get("Retry-After", 1))
    with lock: seen.append(code)
    return code, wait

def shop(i):
    if how == "spread": time.sleep(random.uniform(0, n))
    if how == "pace": time.sleep(i / n)
    while True:
        code, wait = call()
        if code == 200 or how == "once": return
        time.sleep(wait + (random.uniform(0, n) if how == "spread" else 0))      # retry는 모두 똑같이 기다려서 또 겹쳐요

shops = [threading.Thread(target=shop, args=(i,)) for i in range(80)]
[t.start() for t in shops]; [t.join() for t in shops]
print(f"{how}: 부른 횟수 {len(seen)}, 200 {seen.count(200)}, 429 {seen.count(429)}, 모두 끝날 때까지 {time.time() - t0:.0f}초")
