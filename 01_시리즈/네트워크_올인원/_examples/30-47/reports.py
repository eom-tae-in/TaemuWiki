"""reports.py 주소 초    그 동안 짧은 요청을 1초에 50번, 40초짜리 보고서를 1초에 하나씩 불러요. 모두 끝날 때까지 기다렸다가 세요"""
import collections, http.client, sys, threading, time
host, secs = sys.argv[1], int(sys.argv[2]); seen, cut, lock = collections.Counter(), [], threading.Lock()


def one(kind, ms):
    t = time.monotonic()
    try:
        c = http.client.HTTPConnection(host, timeout=60); c.request("GET", f"/rides/7?ms={ms}")
        out = "성공" if c.getresponse().status == 200 else "실패"
    except Exception as e: out = "실패"; cut.append((kind, type(e).__name__, time.monotonic() - t))
    with lock: seen[kind, out] += 1


threading.stack_size(256 * 1024); t0, jobs = time.monotonic(), []
for i in range(secs * 50):
    time.sleep(max(0, t0 + i / 50 - time.monotonic()))
    jobs.append(threading.Thread(target=one, args=("짧은 요청", 50))); jobs[-1].start()
    if i % 50 == 0: jobs.append(threading.Thread(target=one, args=("보고서", 40000))); jobs[-1].start()
for j in jobs: j.join()
for kind in ("짧은 요청", "보고서"): print(f"{kind:6} 성공 {seen[kind, '성공']}건  실패 {seen[kind, '실패']}건")
if cut: print("실패의 모습:", ", ".join(f"{k} {n}건" for k, n in collections.Counter(f"{k} {e}" for k, e, _ in cut).items()), f"  끊긴 보고서가 돈 시간 {min(s for *_, s in cut):.0f}~{max(s for *_, s in cut):.0f}초")
