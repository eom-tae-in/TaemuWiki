"""연결 하나를 이어 둔 채 0.5초마다 여섯 번 불러요."""
import http.client
import time

c = http.client.HTTPConnection("10.0.10.87", 8080, timeout=1)
for i in range(6):
    try:
        c.request("GET", "/bikes/123")
        r = c.getresponse()
        r.read()
        print(r.status, end=" ", flush=True)
    except OSError as e:
        print(type(e).__name__, end=" ", flush=True)
        break
    time.sleep(0.5)
print()
