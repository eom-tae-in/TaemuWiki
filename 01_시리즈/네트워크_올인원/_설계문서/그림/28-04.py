"""28-04 IDS와 IPS. 닿음과 막힘, 성공한 수는 _examples/28-04에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("28-04", "대표", "옆에서 보기와 줄 가운데서 막기", 0, "옆에서 보면 요청은 그대로 가고 알림만 남아요. 줄 가운데 서면 요청을 버릴 수 있어요")
f.panel(24, 74, 326, 190, "옆에서 봄(IDS)", "main"); f.panel(370, 74, 326, 190, "가운데 섬(IPS)", "shared")
f.box(40, 124, 84, 46, "요청", tone="rest", size=14); f.box(250, 124, 84, 46, "web", tone="main", size=14); f.arrow(126, 147, 248, 147, "", tone="main")
f.box(140, 204, 94, 44, "감시", sub="알림 1", tone="plan", size=14); f.arrow(187, 150, 187, 202, "", tone="plan", dashed=True)
f.box(386, 124, 84, 46, "요청", tone="rest", size=14); f.box(498, 124, 84, 46, "감시", tone="plan", size=14); f.box(610, 124, 72, 46, "web", tone="main", size=14)
f.arrow(472, 147, 496, 147, "", tone="main"); f.line(582, 147, 610, 147, "rest", width=2, dashed=True); f.arrow(540, 172, 540, 214, "", tone="bad"); f.text(540, 236, "버림", 15, "bad", True, "middle")
f.done()

f = Net("28-04", "암호문", "같은 요청을 HTTP와 HTTPS로 보냈을 때 감시가 본 것", 0, "주소와 이름은 둘 다 보여요. 경로와 로그인 실패는 HTTP일 때만 보여요")
S, N = ("봄", "good"), ("못 봄", "bad")
f.grid(78, heads=["IP와 포트", "가게 이름", "찾은 경로", "로그인 실패"], rows=[("HTTP", [S, S, S, S]), ("HTTPS", [S, S, N, N])], x=110, w=586, h=44, size=15)
f.done()

f = Net("28-04", "멈춤", "감시 프로그램이 죽은 뒤의 주문 5번", 0, "막는 쪽으로 두면 주문도 모두 멈춰요. 여는 쪽으로 두면 주문은 되지만 아무도 안 봐요")
f.grid(78, heads=["주문", "감시"], rows=[("막는 쪽으로", [("0/5", "bad"), ("모두 막힘", "good")]), ("여는 쪽으로", [("5/5", "good"), ("아무도 안 봄", "bad")])], x=140, w=556, h=46, size=15)
f.done()
