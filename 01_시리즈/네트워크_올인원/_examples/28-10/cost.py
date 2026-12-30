"""요청마다 확인하는 값. 앞문에 새 연결로 100번, 연결 하나로 100번 부르고 한 번의 가운데 값(밀리초)을 봐요.  cost.py 토큰 [기기]"""
import http.client, ssl, statistics, sys, time

tls = ssl.create_default_context(cafile="/run/zt/ca.crt")
if len(sys.argv) > 2: tls.load_cert_chain(f"/run/zt/{sys.argv[2]}.crt", f"/run/zt/{sys.argv[2]}.key")


def once(c): t = time.perf_counter(); c.request("GET", "/orders", headers={"Authorization": "Bearer " + sys.argv[1]}); r = c.getresponse(); r.read(); return (time.perf_counter() - t) * 1000, r.status


new = [once(http.client.HTTPSConnection("api.example.com", context=tls)) for _ in range(100)]
same = http.client.HTTPSConnection("api.example.com", context=tls); once(same); kept = [once(same) for _ in range(100)]
for name, rows in (("새 연결마다", new), ("연결 하나로", kept)): print(f"{name}: {statistics.median(ms for ms, _ in rows):.1f}ms, 답 {set(s for _, s in rows)}")
