"""18-03 Netty와 이벤트 루프. 값은 _examples/18-03 실습에서 2026-12-24에 본 것이에요(Netty 4.2.22, JDK 25)."""
from netfig import Net

f = Net("18-03", "대표", "손님 넷, 이벤트 루프 둘", 270, "문을 지키는 스레드가 손님을 차례로 나눠 주면 mina와 boss는 루프 1이, jun과 guest는 루프 2가 끝까지 맡아요")
f.box(24, 120, 130, 76, "문지기", sub="새 손님 나누기", tone="rest", size=16)
for i, (loop, who, tone) in enumerate((("루프 1", ("mina", "boss"), "main"), ("루프 2", ("jun", "guest"), "shared"))):
    y = 70 + i * 96; f.arrow(158, 158, 236, y + 40, "", tone=tone); f.panel(240, y, 456, 80, "", tone)
    f.text(262, y + 46, loop, 18, tone, True); f.text(262, y + 66, "스레드 하나", 13, "rest")
    for k, w in enumerate(who): f.box(372 + k * 160, y + 18, 146, 44, w, tone=tone, size=16)
f.done()

f = Net("18-03", "파이프라인", "들어온 bike는 오른쪽으로, 답은 왼쪽으로", 262, "들어온 데이터는 줄 자르기, 글자로 바꾸기, 가게 순서로 지나고, 답은 바이트로 바꾸기, 암호화 순서로 거꾸로 지나요")
f.box(24, 112, 86, 76, "소켓", tone="rest", size=16)
for x, n in ((170, "줄 자르기"), (350, "글자로")): f.box(x, 84, 140, 48, n, tone="main", size=16)
for x, n in ((170, "암호화"), (350, "바이트로")): f.box(x, 170, 140, 48, n, tone="good", size=16)
f.box(556, 112, 140, 76, "가게", tone="shared", size=18)
f.arrow(114, 130, 166, 108, "", tone="main"); f.arrow(314, 108, 346, 108, "", tone="main"); f.arrow(494, 108, 552, 132, "", tone="main")
f.arrow(552, 168, 494, 194, "", tone="good"); f.arrow(346, 194, 314, 194, "", tone="good"); f.arrow(166, 194, 114, 170, "", tone="good")
f.done()

f = Net("18-03", "막기", "mina의 느린 일 1초를 어디서 하나", 0, "이벤트 루프에서 1초를 자면 같은 루프의 boss가 982ms를 기다리고, 다른 스레드에 맡기면 boss는 13ms 만에 답을 받아요")
f.spans(74, [("루프: mina", [(0, 1001, "1,001ms", "bad")]), ("루프: boss", [(20, 1002, "982ms 기다림", "wait")]), ("루프: jun", [(20, 42, "", "good"), ]), ("맡김: mina", [(0, 1010, "1,010ms", "shared")]), ("맡김: boss", [(20, 33, "", "good")])], 1010, x=120, w=560, h=34, ticks=(0, 250, 500, 750, 1000), unit="ms")
f.done()

f = Net("18-03", "쌓임", "안 읽는 손님에게 100MB를 보내면", 0, "isWritable을 안 보면 97MB가 앱의 메모리에 쌓이고, 보면 70KB에서 멈춰요")
f.bars(72, [("그냥 보냄", 97012, "97,012,464바이트가 쌓임", "bad"), ("확인하고 보냄", 71, "70,672바이트에서 멈춤", "good")], 97012, x=140, w=330)
f.done()
