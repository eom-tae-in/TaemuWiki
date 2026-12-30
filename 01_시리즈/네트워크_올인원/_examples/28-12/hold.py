"""app이 결제사에 연결 하나를 열어 두고, 1초마다 그 연결과 새 연결로 불러 봐요"""
import http.client, time


def call(c):
    try: c.request("GET", "/"); r = c.getresponse(); r.read(); return "됨"
    except OSError: return "막힘"


old, rows = http.client.HTTPConnection("192.0.2.80", 443, timeout=0.6), {"열린 연결": [], "새 연결": []}; dead = False
for k in range(6):
    t = time.time(); got = "막힘" if dead else call(old); dead = got == "막힘"
    rows["열린 연결"].append(got); rows["새 연결"].append(call(http.client.HTTPConnection("192.0.2.80", 443, timeout=0.3))); time.sleep(max(0, 1 - (time.time() - t)))
for name, got in rows.items(): print(f"{name}: {' '.join(got)}")
