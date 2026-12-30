"""find.py 이름 횟수 [쉬는 초]    앱처럼 이름을 찾고, 걸린 시간을 나눠 세요"""
import socket, sys, time
from collections import Counter
name, n, rest = sys.argv[1], int(sys.argv[2]), float(sys.argv[3]) if len(sys.argv) > 3 else 0
seen = Counter()
for _ in range(n):
    t = time.time()
    try: socket.getaddrinfo(name, 80, proto=6); r = "찾음"
    except socket.gaierror as e: r = f"실패 ({e.strerror})"
    seen[(r, round(time.time() - t, 1))] += 1; time.sleep(rest)
for (r, s), c in sorted(seen.items()): print(f"{r}, {s}초: {c}번")
