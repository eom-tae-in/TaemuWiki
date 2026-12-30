"""18-01 java.net 소켓과 BIO. 값은 _examples/18-01 실습에서 2026-12-24에 본 것이에요(JDK 25, Linux 6.18)."""
from netfig import Net

f = Net("18-01", "대표", "문은 하나, 통화는 손님마다", 250, "ServerSocket 하나가 8080에서 손님을 받고, accept를 부를 때마다 손님 한 명과 이어진 Socket이 새로 나와요. 스레드 하나가 Socket 하나를 맡아요")
f.box(24, 118, 170, 76, "ServerSocket", sub="8080에서 듣기만", tone="shared", size=17)
for i, (who, port, tone) in enumerate((("mina", 53124, "main"), ("jun", 40001, "good"))):
    y = 76 + i * 86
    f.box(290, y, 180, 66, "Socket", sub=f"{who}의 {port}", tone=tone, size=17); f.box(540, y, 156, 66, f"스레드 {i + 1}", sub="읽고 쓰기", tone=tone, size=16)
    f.arrow(196, 146 + i * 20, 286, y + 33, "", tone="shared"); f.arrow(472, y + 33, 536, y + 33, "", tone=tone)
f.text(204, 104, "accept()", 14, "shared", True)
f.done()

f = Net("18-01", "말없는_손님", "말 없는 손님 둘 다음에 온 mina", 0, "직원이 하나면 말 없는 두 손님이 2초에 떠날 때까지, 둘이면 1초에 한 명이 떠날 때까지 mina가 기다려요. 손님마다 직원을 두면 0.003초예요")
f.spans(70, [("한 스레드", [(0.24, 2.0, "1.76초 기다림", "wait"), (2.0, 2.05, "", "good")]), ("두 스레드", [(0.24, 1.03, "0.80초 기다림", "wait"), (1.03, 1.08, "", "good")]), ("손님마다", [(0.24, 0.29, "", "good")])], 2.2, x=120, w=560, ticks=(0, 1, 2), unit="초")
f.done()

f = Net("18-01", "내보내기", "write했는데 손님은 못 받았어요", 0, "BufferedOutputStream에 write만 하면 손님은 300ms를 기다리다 시간 초과이고, flush를 부르면 hello를 받아요")
f.match(68, [("쓰기", 'out.[[write]]("hello")', "Read timed out", "bad"), ("내보내기", "out.[[flush]]()", "hello", "good")], ("", "가게가 한 일", "손님이 본 것"), (90, 330, 252), True)
f.done()

f = Net("18-01", "작은_상자", "20바이트를 10바이트 상자로 받기", 0, "bike-123 is sold out 20바이트를 10바이트 상자로 받으면 앞의 bike-123 i만 남고 나머지는 오류 없이 사라져요")
f.grid(72, [("보낸 것", [("bike-123 i", "good"), ("s sold out", "bad")]), ("받은 것", [("bike-123 i", "good"), ("사라짐", "rest")])], ("앞 10바이트", "뒤 10바이트"), 100, 596, h=46)
f.done()
