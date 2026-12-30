"""연결 하나를 열어 둔 채 1초마다 여섯 번 불러요.  stay.py 토큰 기기"""
import http.client, ssl, sys, time

tls = ssl.create_default_context(cafile="/run/zt/ca.crt"); tls.load_cert_chain(f"/run/zt/{sys.argv[2]}.crt", f"/run/zt/{sys.argv[2]}.key")
c = http.client.HTTPSConnection("api.example.com", context=tls); got = []
for _ in range(6): c.request("GET", "/orders", headers={"Authorization": "Bearer " + sys.argv[1]}); r = c.getresponse(); r.read(); got.append(r.status); time.sleep(1)
print("같은 연결에서 1초마다:", *got)
