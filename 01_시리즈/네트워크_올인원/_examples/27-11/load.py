"""손님이 계속 물어요.  load.py 주소 횟수 간격(초)     요청마다 새 연결을 맺고, 누가 답했는지 세요."""
import collections, http.client, json, sys, time
host, times, gap = sys.argv[1], int(sys.argv[2]), float(sys.argv[3])
seen, bad, start = collections.Counter(), [], time.time()
for _ in range(times):
    c = http.client.HTTPConnection(host, 80, timeout=5)
    try:
        c.request("GET", "/", headers={"User-Agent": "load"}); r = c.getresponse(); body = r.read()
        who = json.loads(body)["answered_by"] if r.status == 200 else str(r.status)
    except OSError: who = "연결 실패"
    c.close(); seen[who] += 1
    if not who.startswith("app"): bad.append(time.time() - start)
    time.sleep(gap)
print(f"{times}번:", ", ".join(f"{k} {v}" for k, v in sorted(seen.items())) + (f" (실패는 {bad[-1] - bad[0]:.1f}초 동안)" if bad else ""))
