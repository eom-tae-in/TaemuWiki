"""27-04 NAT Gateway. 주소는 _examples/27-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-04", "대표", "나가는 문만 있어요", 0, "안에서 먼저 연 연결은 오가고, 밖에서 먼저 연 연결은 NAT Gateway에서 버려져요")
for x, name, sub, tone in ((24, "앱 서버", "공인 주소 없음", "main"), (262, "NAT Gateway", "198.51.100.30", "shared"), (500, "인터넷", "결제사, 손님", "good")): f.box(x, 74, 196, 56, name, sub=sub, tone=tone, size=15)
f.arrow(122, 162, 594, 162, tone="main"); f.text(24, 167, "나가기", 14, "main", True)
f.arrow(594, 202, 420, 202, tone="bad", dashed=True); f.text(410, 207, "여기서 버려져요", 14, "bad", True, "end"); f.text(24, 207, "들어오기", 14, "bad", True)
f.done()

f = Net("27-04", "두_번_바뀜", "보낸 곳의 주소가 두 번 바뀌어요", 0, "NAT Gateway가 한 번, 인터넷 게이트웨이가 한 번 바꿔요. 받는 곳 192.0.2.80은 그대로예요")
for x, ip, tone in ((24, "10.0.10.87", "main"), (274, "10.0.0.4", "shared"), (524, "198.51.100.30", "good")): f.box(x, 92, 172, 46, ip, tone=tone, size=16)
f.arrow(200, 115, 270, 115, tone="shared"); f.arrow(450, 115, 520, 115, tone="good")
f.text(235, 80, "NAT Gateway", 14, "shared", True, "middle"); f.text(485, 80, "인터넷 게이트웨이", 14, "good", True, "middle")
f.done()

f = Net("27-04", "놓는_방법", "AZ c의 앱은 어디로 나갈까요", 0, "하나를 같이 쓰면 AZ a가 멈출 때 AZ c도 못 나가요. 리전 단위는 아이디 하나로 두 AZ에 다 있어요")
for i, (title, nats, tone) in enumerate((("하나를 같이", ((44, 80),), "bad"), ("AZ마다 하나", ((44, 80), (132, 80)), "good"), ("리전 단위 하나", ((44, 168),), "good"))):
    x = 24 + i * 228; f.panel(x, 62, 216, 176, title, tone)
    for dx, w in nats: f.box(x - 24 + dx - 6, 104, w, 40, "NAT", tone="shared", size=15)
    for dx, az in ((38, "앱 a"), (126, "앱 c")): f.box(x - 24 + dx, 180, 80, 40, az, tone="main", size=15)
    f.arrow(x + 54, 178, x + 54, 148, tone="main"); f.arrow(x + 142, 178, x + (142 if i else 86), 148, tone="bad" if not i else "main", dashed=not i)
f.done()

f = Net("27-04", "쉬는_연결", "350초 동안 말이 없으면 잊어요", 0, "잊은 뒤에 말을 걸면 RST가 와요. keepalive가 있으면 계속 기억해요")
f.spans(82, [("그냥 둠", [(0, 350, "기억함", "main"), (350, 500, "RST", "bad")]), ("keepalive", [(0, 500, "기억함", "good")])], 500, x=130, w=540, h=36, gap=14, ticks=[0, 350, 500], unit="초")
f.done()
