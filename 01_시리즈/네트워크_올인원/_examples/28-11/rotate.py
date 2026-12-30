"""앱 세 대가 저마다 5초에 한 번 열쇠를 새로 읽으며 1초에 10번씩 결제사를 불러요. 그 사이에 열쇠를 바꿔요.  rotate.py now|overlap"""
import http.client, sys, threading, time

START, seen, FIRST = time.time() + 0.3, [], {"가": 3.0, "나": 4.5, "다": 1.5}      # 앱마다 처음 새로 읽는 때(초)


def put(name, text): open(f"/run/key/{name}.new", "w").write(text); __import__("os").replace(f"/run/key/{name}.new", f"/run/key/{name}")


def app(no):
    c, key, read = http.client.HTTPConnection("192.0.2.80", 443, timeout=3), None, START - 5 + FIRST[no]
    for k in range(120):
        time.sleep(max(0, START + k / 10 - time.time()))
        if time.time() - read >= 5: read += 5; key = open("/run/key/ours").read()
        key = key or open("/run/key/ours").read()
        c.request("GET", "/pay", headers={"X-Api-Key": key}); r = c.getresponse(); r.read(); seen.append((k / 10, no, key, r.status))


put("ours", "old"); put("accept", "old"); apps = [threading.Thread(target=app, args=(n,)) for n in FIRST]; [a.start() for a in apps]
def at(sec): time.sleep(max(0, START + sec - time.time()))


at(2.05)
if sys.argv[1] == "now": put("ours", "new"); put("accept", "new")
else: put("accept", "old new"); put("ours", "new"); at(8.05); put("accept", "new")
[a.join() for a in apps]
bad = [x for x in seen if x[3] != 200]; print(f"{sys.argv[1]}: 요청 {len(seen)}번 가운데 401이 {len(bad)}번")
for n in FIRST: print(f"  앱 {n}: 새 열쇠를 {min(t for t, a, k, _ in seen if a == n and k == 'new')}초부터 씀, 401 {sum(a == n for _, a, _, _ in bad)}번")
