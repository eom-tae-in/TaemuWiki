"""20-07 실제 클라이언트 IP 식별. 값은 _examples/20-07 실습에서 2026-12-24에 본 것이에요(nginx 1.30, HAProxy 3.4, Spring Boot 4.2.1)."""
from netfig import *

n = Net("20-07", "대표", "앱에 도착한 주소는 세 개예요", 0, "앱이 받은 요청에 주소가 세 개 있다. 1.1.1.1은 손님이 꾸며 적은 값, 172.28.78.10은 로드밸런서가 본 손님, 172.28.79.2는 지금 연결한 로드밸런서다.")
n.text(212, 82, "X-Forwarded-For", 14, "plain", True, "middle")
n.text(584, 82, "연결한 상대", 14, "plain", True, "middle")
n.box(24, 96, 180, 50, "1.1.1.1", tone="bad", size=17)
n.box(220, 96, 180, 50, "172.28.78.10", tone="good", size=17)
n.box(494, 96, 180, 50, "172.28.79.2", tone="rest", size=17)
n.text(114, 170, "손님이 꾸민 값", 14, "bad", True, "middle")
n.text(310, 170, "로드밸런서가 본 손님", 14, "good", True, "middle")
n.text(584, 170, "로드밸런서", 14, "plain", True, "middle")
n.done()

n = Net("20-07", "오른쪽부터", "오른쪽부터 읽다가, 모르는 주소에서 멈춰요", 0, "주소 네 개를 오른쪽부터 읽는다. 10.0.0.50은 우리 로드밸런서, 198.51.100.7은 우리 CDN이라 지나가고, 203.0.113.10에서 멈춰 손님으로 삼는다. 1.1.1.1은 읽지 않는다.")
cells = [("1.1.1.1", "rest", "읽지 않음"), ("203.0.113.10", "good", "멈춤, 손님"), ("198.51.100.7", "main", "우리 CDN"), ("10.0.0.50", "main", "우리 로드밸런서")]
for i, (a, c, w) in enumerate(cells):
    x = 24 + i * 170
    n.box(x, 66, 156, 48, a, tone=c, size=16)
    n.text(x + 78, 138, w, 14, {"rest": "plain", "good": "good", "main": "main"}[c], True, "middle")
n.arrow(690, 164, 200, 164, "", "main")
n.done()

n = Net("20-07", "PROXY", "잠긴 HTTPS에는 앞에 한 줄을 붙여요", 0, "잠긴 연결에는 머리말을 넣을 수 없다. PROXY 프로토콜은 잠긴 내용의 앞에 손님의 주소를 한 줄로 붙인다.")
n.text(24, 82, "그대로 넘기기", 14, "plain", True)
n.box(150, 60, 300, 40, "TLS로 잠긴 요청", tone="rest", size=15)
n.text(24, 146, "PROXY 프로토콜", 14, "plain", True)
n.box(150, 124, 236, 40, "PROXY TCP4 172.28.78.10 …", tone="good", size=15)
n.box(392, 124, 300, 40, "TLS로 잠긴 요청", tone="rest", size=15)
n.done()
