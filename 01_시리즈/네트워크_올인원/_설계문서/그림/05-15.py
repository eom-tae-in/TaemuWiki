"""05-15 멀티캐스트. 주소는 _examples/05-15의 값이에요."""
from netfig import Net

f = Net("05-15", "대표", "세 명에게 보낼 때", 0, "유니캐스트는 보내는 쪽이 세 번 보내고, 멀티캐스트는 한 번만 보내면 라우터가 세 벌로 복사해요")
for x0, name, tone in ((24, "유니캐스트: 세 번", "shared"), (372, "멀티캐스트: 한 번", "main")):
    f.text(x0, 82, name, 16, tone, True); f.box(x0, 134, 76, 48, "보냄", tone="rest", size=15); f.box(x0 + 138, 134, 76, 48, "라우터", tone="plan", size=15)
    for i in range(3):
        y = 98 + i * 44; f.box(x0 + 260, y, 64, 34, "받음", tone="good", size=14); f.arrow(x0 + 216, 158 + (i - 1) * 12, x0 + 257, y + 17, "", tone=tone)
    for d in ((-14, 0, 14) if x0 == 24 else (0,)): f.arrow(x0 + 78, 158 + d, x0 + 135, 158 + d, "", tone=tone)
f.done()

f = Net("05-15", "회선", "5Mbit/s 방송을 1,000명에게", 0, "보내는 쪽 회선은 유니캐스트가 5,000Mbit/s, 멀티캐스트가 5Mbit/s예요")
f.bars(66, rows=[("유니캐스트", 5000, "5,000Mbit/s", "shared"), ("멀티캐스트", 5, "5Mbit/s", "main")], most=5000, x=120, w=450, h=36)
f.done()

f = Net("05-15", "맥", "그룹 주소에서 MAC 만들기", 0, "239.1.2.3과 224.1.2.3은 앞 숫자가 달라도 뒤 23비트가 같아서 MAC이 둘 다 01:00:5e:01:02:03이에요")
def cells(y, name, head, tail, tone, sep=""):
    f.text(24, y + 26, name, 15, "plain", True); f.box(130, y, 230, 40, head, tone="rest", size=17, code=True)
    for i, t in enumerate(tail): f.box(364 + i * 112, y, 108, 40, t, tone=tone, size=17, code=True)
cells(66, "그룹 주소", "239", ("1", "2", "3"), "main"); cells(116, "다른 그룹", "224", ("1", "2", "3"), "main"); cells(176, "MAC 둘 다", "01:00:5e", ("01", "02", "03"), "shared")
f.done()

f = Net("05-15", "가입", "가입하고, 확인받고, 나가요", 0, "컴퓨터가 라우터에 받을게요를 두 번 보내고, 라우터가 125초마다 묻고, 컴퓨터가 답하고, 끝나면 그만 받을게요를 보내요")
f.lanes("컴퓨터", "라우터", 62, 300, 1, xl=130, xr=590)
f.send(0, 10, "보고: 받을게요", tone="good"); f.send(34, 10, "보고: 받을게요 (한 번 더)", tone="good"); f.send(78, 10, "질의: 아직 받나요? (125초마다)", tone="shared", back=True); f.send(112, 10, "보고: 받고 있어요", tone="good"); f.send(156, 10, "보고: 그만 받을게요", tone="rest")
f.done()

f = Net("05-15", "스누핑", "스위치가 보내는 포트", 0, "스누핑이 없으면 가입하지 않은 PC에도 보내고, 스누핑을 켜면 가입한 PC에만 보내고, 질의자가 없으면 몇 분 뒤 가입한 PC에도 안 보낼 수 있어요")
f.grid(64, rows=[("스누핑 없음", [("받아요", "good"), ("와요, 버려요", "rest")]), ("스누핑 켬", [("받아요", "good"), ("안 와요", "main")]), ("질의자 없이 켬", [("몇 분 뒤 끊겨요", "bad"), ("안 와요", "main")])], heads=["가입한 PC", "가입 안 한 PC"], x=160, w=536)
f.done()
