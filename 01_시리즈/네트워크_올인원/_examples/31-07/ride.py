"""ride 횟수    자전거 1~100번을 차례로 빌려요. 한꺼번에 20명씩. 1초 넘게 걸린 수를 적어요"""
import concurrent.futures, http.client, sys, time

def one(i):
    t = time.monotonic(); c = http.client.HTTPConnection("front", timeout=10)
    c.request("POST", f"/rentals/{i % 100 + 1}"); r = c.getresponse(); r.read(); c.close()
    return time.monotonic() - t, r.status

began = int(time.time()) + 1; open("/tmp/began", "w").write(str(began)); time.sleep(began - time.time())
with concurrent.futures.ThreadPoolExecutor(20) as crowd: seen = list(crowd.map(one, range(int(sys.argv[1]))))
print(f"빌리기 {len(seen):,}번, 1초 넘은 것 {sum(t > 1 for t, _ in seen)}번, 실패 {sum(s >= 500 for _, s in seen)}번")
