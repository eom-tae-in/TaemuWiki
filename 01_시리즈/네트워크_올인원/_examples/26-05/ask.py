"""서비스를 여러 번 불러서 어느 Pod이 몇 번 답했는지 세요.   ask.py 주소 횟수 new|keep"""
import collections, http.client, json, sys
host, n, how = sys.argv[1], int(sys.argv[2]), sys.argv[3]
count, c = collections.Counter(), None
for _ in range(n):
    if how == "new" or c is None: c = http.client.HTTPConnection(host, timeout=3)      # keep이면 처음 만든 연결 하나를 계속 써요
    c.request("GET", "/"); count[json.loads(c.getresponse().read())["answered_by"][-5:]] += 1
print("  ".join(f"{pod} {k}번" for pod, k in sorted(count.items())))
