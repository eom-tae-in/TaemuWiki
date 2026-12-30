"""09-16 메시지 경계와 HOL Blocking. 시간은 _examples/09-16/HolBlocking.java로 잰 값(왕복 50ms)이에요."""
from netfig import Net

f = Net("09-16", "대표", "세 번 보내도 한 번에 읽힐 수 있어요", 0, "주문1, 주문2, 주문3을 따로 write했지만 TCP에서 이어져 read 한 번에 모두 나왔어요")
for i, (c, t) in enumerate((("주문1;", "main"), ("주문2;", "shared"), ("주문3;", "plan"))): f.box(24, 72 + i * 50, 130, 42, c, tone=t, size=16)
f.text(89, 236, "write 세 번", 14, "rest", False, "middle"); f.arrow(162, 143, 238, 143, "")
for i, (c, t) in enumerate((("주문1;", "main"), ("주문2;", "shared"), ("주문3;", "plan"))): f.box(244 + i * 80, 118, 80, 50, c, tone=t, size=15)
f.text(364, 236, "이어진 바이트", 14, "rest", False, "middle"); f.arrow(490, 143, 540, 143, "")
f.box(546, 118, 150, 50, "24바이트", tone="good", size=17); f.text(621, 236, "read 한 번", 14, "rest", False, "middle")
f.done()

f = Net("09-16", "읽기", "A와 B를 따로 write한 뒤", 0, "read가 AB를 한 번에 주거나, A의 앞부분과 나머지로 나눠 줄 수 있어요")
f.text(24, 92, "보낸 것", 15, "plain", True); f.box(170, 70, 250, 38, "A", tone="main"); f.box(424, 70, 250, 38, "B", tone="shared")
f.text(24, 146, "붙어서 읽힘", 15, "plain", True); f.box(170, 124, 504, 38, "A와 B", tone="rest")
f.text(24, 200, "잘려서 읽힘", 15, "plain", True); f.box(170, 178, 130, 38, "A의 앞", tone="rest"); f.box(304, 178, 220, 38, "A의 뒤 + B의 앞", tone="rest"); f.box(528, 178, 146, 38, "B의 뒤", tone="rest")
f.done()

f = Net("09-16", "길이", "주문 1을 보내는 12바이트", 0, "길이 4바이트에 8이 들어 있고, 그 뒤에 주문 1의 UTF-8 8바이트가 와요")
f.spans(66, [("뜻", [(0, 4, "길이 = 8", "shared"), (4, 12, "주문 1", "main")]), ("바이트", [(0, 4, "00 00 00 08", "shared"), (4, 12, "ec a3 bc eb ac b8 20 31", "main")])], end=12, x=100, w=580, h=40, gap=8, ticks=(0, 4, 12), unit="바이트")
f.done()

f = Net("09-16", "범위", "A의 조각을 잃었을 때", 0, "TCP 연결 하나에서는 B와 C도 기다리고, QUIC의 스트림 셋에서는 A만 기다려요")
for x, name, tone, rest in ((24, "TCP 연결 하나", "bad", "기다림"), (370, "QUIC의 스트림 셋", "good", "바로 전달")):
    f.panel(x, 66, 326, 108, name, "rest")
    for i, c in enumerate("ABC"): f.box(x + 14 + i * 102, 104, 94, 54, c, "잃음" if c == "A" else rest, tone="bad" if c == "A" else ("shared" if tone == "bad" else "good"))
f.done()

f = Net("09-16", "큐", "조각 3이 빠졌을 때 받는 쪽 커널", 0, "1과 2는 프로그램이 읽을 수 있고, 3은 비어 있고, 4와 5와 6은 커널이 들고 있어요")
for i, n in enumerate("123456"):
    x = 60 + i * 100
    if n == "3": f.empty(x, 72, 92, 52, "빠짐")
    else: f.box(x, 72, 92, 52, n, tone="good" if n < "3" else "shared", size=18)
f.text(156, 152, "읽을 수 있음", 15, "good", True, "middle"); f.text(506, 152, "순서 밖의 큐에 보관", 15, "shared", True, "middle")
f.done()

f = Net("09-16", "기다림", "메시지 3을 잃었을 때", 0, "메시지 4, 5, 6은 제때 도착했지만 3이 다시 온 97ms까지 커널에서 기다려요")
rows = [("메시지 3", [(0, 70, "잃음", "bad"), (70, 97, "재전송", "main")])]
rows += [(f"메시지 {n}", [(s, s + 25, "이동", "main"), (s + 25, 97, "기다림" if n < 6 else "", "wait")]) for n, s in ((4, 20), (5, 40), (6, 60))]
f.spans(66, rows, end=100, x=110, w=560, h=36, gap=10, ticks=(0, 20, 45, 70, 97), unit="ms")
f.done()
