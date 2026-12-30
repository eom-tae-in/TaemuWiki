"""앱이 결제사를 부르며 열쇠를 보내요. 인증서를 어디까지 확인하는지 바꿔 봐요.  call.py none|chain|full"""
import http.client, socket, ssl, sys

t = ssl.create_default_context(cafile="/run/tls28/ca.crt")
if sys.argv[1] != "full": t.check_hostname = False                    # 이름을 안 봐요
if sys.argv[1] == "none": t.verify_mode = ssl.CERT_NONE               # 누가 서명했는지, 기한이 남았는지도 안 봐요
for port, label in ((4431, "진짜 결제사"), (4432, "스스로 서명한 가짜"), (4433, "같은 CA의 다른 서비스"), (4434, "기한이 끝난 결제사")):
    c = http.client.HTTPSConnection("pay.example.net", port, timeout=3, context=t)
    c.sock = None; c._create_connection = lambda addr, *a, **k: socket.create_connection(("192.0.2.80", addr[1]), 3)
    try: c.request("GET", "/pay", headers={"X-Api-Key": "lab-key"}); out = "열쇠를 보냄" if c.getresponse().read() == b"lab-key" else "?"
    except ssl.SSLCertVerificationError as e: out = f"끊음({e.verify_message})"
    print(f"{label}: {out}")
