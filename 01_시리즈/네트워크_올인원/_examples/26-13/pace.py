"""pace.py 횟수 이름=주소[:이름표]…    주소마다 새 연결로 번갈아 부르고, 걸린 시간의 가운데 값을 적어요"""
import http.client, statistics, sys, time
n = int(sys.argv[1]); ways = [a.split("=") for a in sys.argv[2:]]; took = {w[0]: [] for w in ways}
for _ in range(n):
    for name, addr in ways:                      # 한 가지씩 몰아서 재면 컴퓨터가 바쁜 때와 겹칠 수 있어서 번갈아 불러요
        s = time.perf_counter(); c = http.client.HTTPConnection(addr, timeout=3)
        c.request("GET", "/", headers={"Host": "api.example.com"}); r = c.getresponse(); r.read(); c.close(); assert r.status == 200, r.status
        took[name].append((time.perf_counter() - s) * 1000)
for name, t in took.items(): print(f"{statistics.median(t):.2f}ms  {name}")
