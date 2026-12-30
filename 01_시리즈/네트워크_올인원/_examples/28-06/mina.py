"""보통 손님. 0.2초마다 한 번씩 열 번 주문하고 성공 횟수와 걸린 시간을 봐요. 0.5초 안에 답이 없으면 떠나요.   mina.py [member]   member면 로그인 쿠키를 보내요"""
import http.client, sys, time

ok, took = 0, []
for _ in range(10):
    t = time.time(); c = http.client.HTTPConnection("api.example.com", 443, timeout=0.5)
    try: c.request("GET", "/bikes", headers={"Cookie": "member=mina"} if "member" in sys.argv else {}); r = c.getresponse(); r.read(); ok += r.status == 200; took.append(time.time() - t) if r.status == 200 else None
    except OSError: pass
    c.close(); time.sleep(max(0, 0.2 - (time.time() - t)))
print(f"mina: 성공 {ok}/10" + (f", 가운데 값 {sorted(took)[len(took) // 2] * 1000:.0f}ms" if took else ""))
