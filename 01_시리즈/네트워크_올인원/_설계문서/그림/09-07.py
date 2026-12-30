"""09-07 TIME_WAIT와 CLOSE_WAIT. 수는 _examples/09-07/CloseWaitLeak.java의 결과예요."""
from netfig import Net

f = Net("09-07", "대표", "저절로 사라지나요?", 0, "TIME_WAIT는 60초 뒤에 저절로 사라지고, CLOSE_WAIT는 내 코드가 닫을 때까지 계속 남아요")
f.text(24, 103, "TIME_WAIT", 17, "plain", True); f.box(150, 78, 250, 42, "60초", tone="good", size=17); f.text(416, 105, "저절로 사라짐", 16, "good", True)
f.text(24, 159, "CLOSE_WAIT", 17, "plain", True); f.box(150, 134, 500, 42, "내 코드가 닫을 때까지", tone="bad", size=17); f.arrow(650, 155, 696, 155, "", tone="bad")
f.done()

f = Net("09-07", "어디", "TIME_WAIT가 차지하는 포트", 0, "받는 쪽은 443번 하나로 손님 셋을 받아 새 포트를 쓰지 않고, 거는 쪽은 연결마다 다른 임시 포트가 묶여요")
f.panel(24, 66, 326, 176, "손님을 받는 쪽", "good"); f.panel(370, 66, 326, 176, "API를 부르는 쪽", "bad")
f.box(44, 138, 104, 52, "443", tone="good", size=19)
for i, n in enumerate(("손님 1", "손님 2", "손님 3")): f.box(230, 104 + i * 44, 104, 36, n, tone="rest", size=15); f.arrow(228, 122 + i * 44, 150, 152 + i * 12, "", tone="rest")
for i, n in enumerate(("40001", "40002", "40003")): f.box(390, 104 + i * 44, 104, 36, n, tone="bad", size=16); f.arrow(496, 122 + i * 44, 572, 152 + i * 12, "", tone="rest")
f.box(574, 138, 104, 52, "API 443", tone="rest", size=17)
f.done()

f = Net("09-07", "누수", "클라이언트가 연결 20개를 닫은 뒤", 0, "새는 서버에는 CLOSE_WAIT 20개, 클라이언트에는 FIN_WAIT_2 20개가 남고, 고친 서버에는 남는 것이 없고 클라이언트에 TIME_WAIT 20개가 남아요")
f.grid(66, rows=[("닫지 않음", [("CLOSE_WAIT 20", "bad"), ("FIN_WAIT_2 20", "shared")]), ("닫음", [("0", "good"), ("TIME_WAIT 20", "rest")])], heads=["서버", "클라이언트"], x=140, w=556, h=46, size=17)
f.done()

f = Net("09-07", "ACK유실", "마지막 ACK가 사라졌을 때", 0, "b가 FIN을 다시 보내면 TIME_WAIT인 a가 기록을 보고 ACK를 다시 보내고, b가 정상으로 끝나요")
f.lanes("a: 먼저 끝냄", "b", 62, 372, 1.25, tones=("main", "shared"), head=130)
f.send(0, 45, "FIN", "shared", back=True); f.send(52, 45, "ACK", "main", lost=True); f.send(104, 45, "FIN 다시", "shared", back=True); f.send(156, 45, "ACK 다시", "main")
f.mark(45, "TIME_WAIT", "left", "rest", True); f.mark(149, "60초 새로", "left", "rest", True); f.hold(8, 100, "LAST_ACK", "right", "shared"); f.mark(201, "정상 종료", "right", "good", True)
f.done()
