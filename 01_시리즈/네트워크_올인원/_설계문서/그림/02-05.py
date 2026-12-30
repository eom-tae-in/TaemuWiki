"""02-05 계층별 주소와 장비와 프로토콜. 값은 _examples/02-04의 상자에서 본 것이에요."""
from netfig import Net

f = Net("02-05", "대표", "주소마다 통하는 범위가 달라요", 0, "이름과 공인 IP는 전 세계에서, 포트는 컴퓨터 안에서, MAC은 바로 옆까지만 통해요")
f.panel(24, 66, 672, 162, "전 세계: 이름, 공인 IP", "main"); f.text(360, 88, "api.example.com, 198.51.100.20", 14, "main")
f.panel(44, 104, 304, 104, "집의 링크: MAC", "good"); f.box(60, 138, 132, 54, "노트북", "00:…:53:10", tone="plain", size=15); f.box(200, 138, 132, 54, "공유기", "00:…:53:01", tone="plain", size=15)
f.panel(372, 104, 304, 104, "서버 안: 포트", "shared"); f.box(388, 138, 132, 54, "웹 서버", "443", tone="shared", size=15); f.box(528, 138, 132, 54, "SSH", "22", tone="rest", size=15)
f.done()

f = Net("02-05", "묶음", "IP는 256대를 한 줄로 묶어요", 0, "MAC으로 길을 찾으려면 기기마다 한 줄, IP는 네트워크마다 한 줄이면 돼요")
f.bars(66, [("MAC으로", 256, "기기마다 한 줄: 256줄", "bad"), ("IP로", 1, "198.51.100.0/24: 한 줄", "good")], 420)
f.done()

f = Net("02-05", "장비", "높이 읽을수록 할 수 있는 일이 늘어요", 0, "허브는 1, 스위치는 2, 라우터는 3, NAT와 방화벽과 L4 로드밸런서는 4, L7 로드밸런서와 WAF는 7까지 읽어요")
for i, (a, n, b, t) in enumerate((("허브", 1, "신호", "rest"), ("스위치, AP", 2, "MAC", "good"), ("라우터", 3, "IP", "plan"), ("NAT, L4 LB", 4, "포트", "shared"), ("L7 LB, WAF", 7, "HTTP", "main"))):
    x = 28 + i * 136; h = 30 + n * 24; f.box(x, 270 - h, 116, h, str(n), b, tone=t, size=20); f.text(x + 58, 292, a, 14, t, True, "middle")
f.done()

f = Net("02-05", "바꾸기", "화살표마다 바꿔 주는 방법이 달라요", 0, "이름은 DNS가 IP로, IP는 라우팅 테이블이 다음 홉으로, 다음 홉은 ARP가 MAC으로 바꿔요")
f.match(76, [("api.example.com", "DNS", "198.51.100.20", "main"), ("198.51.100.20", "라우팅 테이블", "192.168.0.1", "plan"), ("192.168.0.1", "ARP", "00:00:5e:00:53:01", "good"), ("https", "기본 포트", "443", "shared")], heads=("아는 것", "바꾸는 방법", "얻는 것"), widths=(200, 200, 220), mono=False)
f.done()

f = Net("02-05", "실습", "서버의 MAC은 라우터만 알아요", 0, "pc는 라우터의 MAC만, 라우터는 양쪽의 MAC을 알아요. TCP 연결은 양 끝에만 있어요")
for x, n, m, t in ((24, "pc", "ESTAB", "main"), (276, "router", "비어 있음", "rest"), (528, "server", "ESTAB", "main")):
    f.box(x, 66, 168, 44, n, tone="plain", size=17); f.text(x + 84, 136, "연결 (ss -tn)", 13, "rest", False, "middle"); f.box(x, 146, 168, 40, m, tone=t, size=15); f.text(x + 84, 212, "아는 MAC (ip neigh)", 13, "rest", False, "middle")
f.box(24, 222, 168, 40, "라우터", tone="good", size=15); f.box(276, 222, 80, 40, "pc", tone="good", size=15); f.box(364, 222, 80, 40, "server", tone="good", size=15); f.box(528, 222, 168, 40, "라우터", tone="good", size=15)
f.done()
