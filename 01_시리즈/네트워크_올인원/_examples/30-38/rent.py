"""1초에 한 번씩 1번 주문의 환불(12번까지)과 2번 주문의 조회를 보내요.  rent.py 앱주소 초   5초마다 조회가 됐는지, 걸린 시간, 환불이 어떻게 끝났는지 적어요"""
import collections, sys, threading, time, urllib.error, urllib.request
base, sec, t0 = sys.argv[1], int(sys.argv[2]), time.time()
look, refund = collections.defaultdict(list), []

def call(path, method, keep):
    t = time.time()
    try: code = urllib.request.urlopen(urllib.request.Request(base + path, method=method), timeout=70).status
    except urllib.error.HTTPError as e: code = e.code
    keep.append((code, time.time() - t))

jobs = []
for i in range(sec):
    time.sleep(max(0, t0 + i - time.time()))
    todo = [("/orders/2", "GET", look[i // 5])] + ([("/orders/1/refund", "POST", refund)] if i < 12 else [])
    for args in todo: jobs.append(threading.Thread(target=call, args=args)); jobs[-1].start()
for j in jobs: j.join()
for k, all in sorted(look.items()):
    print(f"{k * 5:3}초부터 연 화면  " + "  ".join(f"{code} {n}번" for code, n in sorted(collections.Counter(c for c, _ in all).items())) + f"  가장 오래 {max(t for _, t in all):.1f}초")
print("환불  " + "  ".join(f"{code} {n}번" for code, n in sorted(collections.Counter(c for c, _ in refund).items())) + f"  가장 오래 {max(t for _, t in refund):.1f}초")
