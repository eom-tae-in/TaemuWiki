"""size.py 주소 [이름의 앞부분]    지표 글에서 그 이름으로 시작하는 줄 수, 글 전체의 크기, 읽는 데 걸린 시간"""
import sys, time, urllib.request
host, name = sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else ""
t = time.monotonic(); body = urllib.request.urlopen(f"http://{host}/actuator/prometheus", timeout=60).read(); took = time.monotonic() - t
rows = [x for x in body.decode().splitlines() if not x.startswith("#")]
print(f"{name or '모두'} {sum(x.startswith(name) for x in rows):,}줄, 글 전체 {len(rows):,}줄 {len(body) / 1e6:.2f}MB, 읽는 데 {took * 1000:,.0f}ms")
