"""30-21 장애 TLS Handshake 실패. 글은 _examples/30-21에서 JDK 25로 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-21", "대표", "같은 예외, 끊은 쪽이 달라요", 300, "Received가 붙으면 상대가 끊은 것이고, 없으면 우리가 상대의 인증서를 못 믿은 거예요")
f.panel(24, 66, 326, 214, "상대가 끊음: Received …", "shared")
f.panel(370, 66, 326, 214, "우리가 끊음", "bad")
for i, (a, b) in enumerate([("handshake_failure", "방식이 안 맞음"), ("protocol_version", "버전이 안 맞음")]):
    f.box(40, 110 + i * 82, 294, 66, a, sub=b, tone="shared", size=15)
for i, (a, b) in enumerate([("PKIX path building failed", "뿌리까지 못 이음"), ("No subject alternative", "이름이 다름"), ("CertificateExpired", "기간이 지남")]):
    f.box(386, 104 + i * 56, 294, 50, a, sub=b, tone="bad", size=15)
f.done()

f = Net("30-21", "겹침", "겹치는 방식이 없어졌어요", 0, "JDK 21.0.9까지는 옛 방식이 겹쳤어요. 21.0.10부터는 앱이 그것을 안 내밀어요")
f.grid(100, [("JDK 21.0.9", [("ECDHE, TLS_RSA", "main"), ("TLS_RSA", "shared"), ("연결됨", "good")]), ("JDK 21.0.10", [("ECDHE", "main"), ("TLS_RSA", "shared"), ("실패", "bad")])],
       heads=["앱이 아는 방식", "협력사가 아는 방식", "결과"], x=150, w=530, h=42, size=15)
f.done()
