"""09-13 Backlog와 SYN Cookies. 시각은 backlog 1인 서버를 7초 멈춰 두고 잰 값(왕복 50ms)이에요."""
from netfig import Net

f = Net("09-13", "대표", "줄이 꽉 차면 새 손님은 버려져요", 0, "새 SYN은 버려지고, 악수를 마친 연결은 커널의 줄에서 accept를 기다려요")
f.box(24, 96, 110, 52, "새 SYN", tone="bad"); f.panel(220, 72, 286, 100, "꽉 찬 줄", "shared")
f.arrow(138, 122, 216, 122, "버려짐", tone="bad", dashed=True)
for i in range(3): f.box(236 + i * 88, 112, 78, 44, "연결됨", tone="shared", size=14)
f.arrow(510, 122, 592, 122, "accept", tone="good"); f.box(596, 96, 100, 52, "프로그램", tone="good")
f.done()

f = Net("09-13", "한도", "실제 한도", 0, "프로그램이 1000을 줘도 커널이 128이면 128이에요")
f.bars(70, [("프로그램 backlog", 1000, "1000", "rest"), ("커널 somaxconn", 128, "128", "rest"), ("실제 한도", 128, "128", "shared")], 1000, x=180, w=450, h=32, gap=12)
f.done()

f = Net("09-13", "늦은연결", "줄이 찬 서버에 온 손님", 0, "SYN을 0초부터 1초마다 다시 보내다가 5.1초의 SYN이 받아들여져 연결돼요")
f.lanes("손님", "서버의 커널", 66, 442, 0.055, xl=200, xr=520)
for i, t in enumerate((0, 1023, 2047, 3071, 4095, 5119)):
    f.send(t, 180, "SYN", "main" if i == 5 else "bad", dashed=i < 5)
    f.mark(t, f"{t / 1000:.1f}초", "left", "main" if i == 5 else "bad", True)
    if i < 5: f.mark(t + 180, "버림", "right", "bad", True)
f.mark(4700, "자리가 남", "right", "good", True)
f.send(5560, 180, "SYN+ACK", "good", back=True)
f.done()

f = Net("09-13", "쿠키", "SYN Cookies의 악수", 0, "서버는 계산한 번호로 답하고 기록하지 않으며, ACK가 오면 다시 계산해 맞을 때만 연결을 만들어요")
f.lanes("손님", "서버", 66, 330, 2, xl=150, xr=480, tones=("main", "shared"))
f.send(0, 26, "SYN", "main"); f.send(34, 26, "계산한 번호", "shared", back=True); f.send(68, 26, "번호 + 1", "main")
f.mark(26, "기록 안 함", "right", "shared", True); f.mark(94, "다시 계산해 맞으면", "right", "good", True); f.text(494, 326, "연결을 만듦", 14, "good", True)
f.done()

f = Net("09-13", "세손님", "연결까지 걸린 시간, backlog 1", 0, "손님 1과 손님 2는 0.05초, 손님 3은 5.17초가 걸렸어요")
f.bars(70, [("손님 1", .05, "0.05초", "good"), ("손님 2", .05, "0.05초", "good"), ("손님 3", 5.17, "5.17초", "bad")], 5.17, x=100, w=510, h=32, gap=12)
f.done()
