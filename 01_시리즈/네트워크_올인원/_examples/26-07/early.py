"""early.py 이름 [초]    그 이름을 0.1초마다 찾고, 답이 바뀔 때마다 시각과 함께 적어요"""
import socket, sys, time
from datetime import datetime
end = time.time() + float(sys.argv[2] if len(sys.argv) > 2 else 10); last = None
while time.time() < end:
    t = time.time()
    try: r = socket.gethostbyname(sys.argv[1])
    except OSError as e: r = e.strerror
    if r != last: print(f"{datetime.now():%M:%S.%f}"[:7], r, f"({time.time() - t:.1f}초 걸림)", flush=True); last = r
    time.sleep(.1)
