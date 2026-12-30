"""keep.py 주소 초    연결 하나를 맺어 두고 1초마다 불러요. 새 연결도 하나씩 맺어 견줘요"""
import http.client, sys, time
host, end = sys.argv[1], time.time() + float(sys.argv[2]); old = http.client.HTTPConnection(host, 80, timeout=1); last = None
def ask(c):
    try: c.request("GET", "/"); return str(c.getresponse().read() and "됨")
    except (OSError, http.client.HTTPException) as e: return f"안 됨({getattr(e, "strerror", None) or e})"
while time.time() < end:
    now = f"하던 연결 {ask(old)}, 새 연결 {ask(http.client.HTTPConnection(host, 80, timeout=1))}"
    if now != last: print(time.strftime("%M:%S"), now, flush=True); last = now
    time.sleep(.2)
