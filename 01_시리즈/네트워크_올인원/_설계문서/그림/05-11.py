"""05-11 DHCP. 값은 _examples/05-11의 캡처예요(임대 120초, T1 60초, T2 105초)."""
from netfig import Net

f = Net("05-11", "대표", "연결하기 전과 후", 0, "연결 전에는 설정이 비어 있고, DHCP 서버에서 IP 주소, 게이트웨이, DNS, 임대 시간을 받아요")
rows = (("IP 주소", "172.28.30.110"), ("게이트웨이", "172.28.30.1"), ("DNS", "172.28.30.53"), ("빌린 시간", "120초"))
f.text(180, 84, "전", 15, "rest", True, "middle"); f.text(560, 84, "후", 15, "good", True, "middle")
for i, (n, v) in enumerate(rows):
    y = 94 + i * 44; f.text(24, y + 24, n, 15, "plain", True); f.empty(116, y, 128, 36, ""); f.box(440, y, 256, 36, v, tone="good", size=16)
f.box(286, 140, 104, 70, "DHCP", "서버", tone="main", size=17); f.arrow(394, 175, 434, 175, "", tone="main")
f.done()

f = Net("05-11", "네단계", "모두에게 묻고, 한 곳에서 받아요", 0, "클라이언트가 Discover와 Request를 모두에게 보내고 서버가 Offer와 ACK로 답해요")
f.lanes("클라이언트", "DHCP 서버", 62, 292, 1, xl=130, xr=590)
f.send(0, 14, "Discover (모두에게)", tone="shared"); f.send(44, 14, "Offer: 110번 어때요?", tone="good", back=True); f.send(88, 14, "Request (모두에게)", tone="shared"); f.send(132, 14, "ACK: 확정", tone="good", back=True)
f.done()

f = Net("05-11", "임대", "120초를 빌렸을 때", 0, "0초부터 60초까지 그냥 쓰고 T1 60초부터 원래 서버에게, T2 105초부터 아무 서버에게 갱신을 요청하고 120초에 만료돼요")
f.spans(76, [("임대", [(0, 60, "그냥 써요", "good"), (60, 105, "원래 서버에게", "main"), (105, 120, "모두에게", "shared")])], end=120, x=66, w=626, h=52, gap=10, ticks=[0, 60, 105, 120], unit="초")
f.text(66 + 626 / 2, 172, "T1", 15, "main", True, "middle"); f.text(66 + 626 * 105 / 120, 172, "T2", 15, "shared", True, "middle"); f.text(692, 172, "만료", 15, "bad", True, "end")
f.done()

f = Net("05-11", "중계", "라우터가 대신 전해요 (Relay)", 0, "클라이언트가 모두에게 보낸 Discover를 라우터가 받아 giaddr에 10.0.10.1을 적고 DHCP 서버에 유니캐스트로 보내요")
f.box(24, 84, 140, 64, "클라이언트", tone="shared", size=16); f.box(290, 84, 140, 64, "라우터", "10.0.10.1", tone="main", size=17); f.box(556, 84, 140, 64, "DHCP 서버", tone="good", size=16)
f.arrow(168, 116, 286, 116, "", tone="shared"); f.text(227, 106, "모두에게", 14, "shared", True, "middle")
f.arrow(434, 116, 552, 116, "", tone="main"); f.text(493, 106, "서버에게만", 14, "main", True, "middle")
f.text(360, 178, "giaddr = 10.0.10.1", 15, "main", True, "middle")
f.done()
