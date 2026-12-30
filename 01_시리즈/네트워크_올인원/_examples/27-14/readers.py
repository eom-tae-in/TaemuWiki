"""읽기용 이름으로 20번 물어보고 누가 답했는지 세요.   readers.py 이름:포트 [keep]     keep이면 연결 하나를 계속 써요"""
import collections, http.client, json, socket, sys
host, port = sys.argv[1].split(":"); keep = "keep" in sys.argv; seen, c = collections.Counter(), None
for _ in range(20):
    if not c or not keep: c = http.client.HTTPConnection(socket.gethostbyname(host), int(port), timeout=2)
    c.request("GET", "/"); seen[json.loads(c.getresponse().read())["answered_by"]] += 1
print("연결 하나를 계속:" if keep else "번번이 새 연결:", ", ".join(f"{k} {v}번" for k, v in sorted(seen.items())))
