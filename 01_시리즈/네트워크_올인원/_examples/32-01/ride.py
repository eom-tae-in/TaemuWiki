"""ride.py once 7   한 사람이 로그인하고, 대여소를 보고, 빌리고, 반납해요.   ride.py ready   모두 켜졌는지 봐요"""
import sys, time
from api import Phone
what, p = sys.argv[1], Phone()
bike = int(sys.argv[2]) if len(sys.argv) > 2 else 7

def step(name, f, *a):
    t = time.monotonic(); s, body, h = f(*a); print(f"{name:8} {1000 * (time.monotonic() - t):6.0f}ms  {s}  {body}  {h.get('X-From', '')}"); return s, body

if what == "ready":
    from urllib.request import urlopen
    for a in ("gateway", "user", "station", "rental", "after", "live"): assert b"UP" in urlopen(f"http://{a}:8080/actuator/health", timeout=2).read()
    assert p.station(1)[0] == 200; p.login(); s, r, _ = p.rent(44999); assert s in (201, 409), s
    if s == 201: p.back(r["id"])
else:
    t = time.monotonic(); p.call("GET", "/stations/1"); print(f"연결 열기  {1000 * (time.monotonic() - t):6.0f}ms")
    t = time.monotonic(); p.login(); print(f"로그인    {1000 * (time.monotonic() - t):6.0f}ms")
    step("대여소", p.station, 1 + bike % 3000); s, r = step("빌리기", p.rent, bike)
    if s == 201: step("반납", p.back, r["id"], 2)
