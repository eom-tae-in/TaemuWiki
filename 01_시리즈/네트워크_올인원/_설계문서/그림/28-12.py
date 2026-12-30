"""28-12 보안 로그와 대응 절차. 값은 _examples/28-12에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("28-12", "대표", "훔친 계정 하나를 알아챌 수 있던 때", 0, "13시부터 천천히 틀리다가 성공하고, 주문을 240개 보고, 메일 주소를 바꿨어요. 성공한 순간에 알 수 있었어요")
f.spans(88, [("공격", [(0, 11.9, "비밀번호 틀림 8번", "rest"), (11.9, 20, "주문 240개를 봄", "bad")])], end=26, x=76, w=600, h=40, unit="분", ticks=[0, 5, 10, 15, 20, 25])
def at(m): return 76 + 600 * m / 26


for m, y, t, tone, side in ((11.9, 176, "실패 뒤 새 기기", "good", -8), (13.3, 176, "평소보다 많이 봄", "main", 8)): f.line(at(m), 74, at(m), y, tone, width=2, dashed=True); f.text(at(m) + side, y, t, 14, tone, True, "end" if side < 0 else "start")
f.text(at(20.2), 108, "메일 바꿈", 13, "bad", True)
f.done()

f = Net("28-12", "규칙", "하루 2,581줄에서 난 알림", 0, "주소만 센 규칙은 회사를 공격으로 보고 진짜를 놓쳤어요. 두 신호를 이은 규칙은 진짜 하나만 알렸어요")
f.grid(78, heads=["알림", "그 가운데 진짜"], rows=[("한 주소의 실패 10번", [("1", "rest"), ("0", "bad")]), ("처음 보는 기기", [("12", "shared"), ("1", "good")]), ("실패 여러 번 뒤 새 기기", [("1", "good"), ("1", "good")]), ("평소보다 많이 봄", [("1", "good"), ("1", "good")])], x=210, w=486, h=40, size=16)
f.done()

f = Net("28-12", "떼어_놓기", "app을 떼어 놓은 순간의 연결", 0, "이어진 연결을 통과시키는 줄 뒤에 막는 규칙을 넣으면 열린 연결은 계속 돼요. 맨 앞에 넣어야 바로 끊겨요")
def row(cut): return [(k + 0.04, k + 0.5, "됨" if k < 3 or not cut else "막힘", "rest" if k < 3 else "good" if cut else "bad") for k in range(6)]


f.text(24, 88, "막는 규칙이 뒤에", 15, "bad", True); f.spans(102, [("열린 연결", row(False)), ("새 연결", row(True))], end=6, x=120, w=560, h=34, gap=10, unit="초", ticks=[])
f.text(24, 210, "막는 규칙이 맨 앞에", 15, "good", True); f.spans(224, [("열린 연결", row(True)), ("새 연결", row(True))], end=6, x=120, w=560, h=34, gap=10, unit="초", ticks=[0, 1, 2, 3, 4, 5, 6])
x = 120 + 560 * 2.6 / 6
for a, b in ((94, 184), (216, 306)): f.line(x, a, x, b, "main", width=2, dashed=True)
f.done()

f = Net("28-12", "지문", "한 줄을 지우면 다음 줄이 어긋나요", 0, "줄마다 앞줄의 지문을 섞어 두면, 가운데를 지웠을 때 그다음 줄의 지문이 맞지 않아요")
for k, (t, tone) in enumerate((("주문 보기", "main"), ("메일 바꿈", "bad"), ("로그인", "main"))): f.box(24 + k * 236, 84, 200, 56, t, sub=("지문 가", "나 = 가 + 이 줄", "다 = 나 + 이 줄")[k], tone=tone)
f.arrow(226, 112, 258, 112, ""); f.arrow(462, 112, 494, 112, "")
f.text(360, 166, "이 줄을 지우면", 14, "bad", True, "middle"); f.text(596, 166, "나가 없어 어긋남", 14, "bad", True, "middle")
f.done()
