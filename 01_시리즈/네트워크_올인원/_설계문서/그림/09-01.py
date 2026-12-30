"""09-01 TCP가 해결하는 문제. 값은 _examples/09-01을 2026-12-26에 CUBIC으로 돌린 것이에요."""
from netfig import Net

f = Net("09-01", "대표", "잃고 뒤섞여도 순서대로", 0, "1부터 5까지 보냈는데 회선에서 3이 사라지고 5가 4보다 먼저 왔어요. 3을 다시 보내고 번호로 줄을 세워 1부터 5까지 순서대로 넘겨요")
def row(y, name, cells):
    f.text(24, y + 29, name, 16, "plain", True)
    for i, (t, c) in enumerate(cells): f.box(170 + i * 88, y, 78, 46, t, tone=c, size=18)
row(72, "보낸 순서", [(str(i), "main") for i in range(1, 6)])
row(138, "도착한 순서", [("1", "main"), ("2", "main"), ("5", "shared"), ("4", "shared"), ("3 다시", "bad")])
row(204, "프로그램이 받음", [(str(i), "good") for i in range(1, 6)])
f.done()

f = Net("09-01", "범위", "ACK가 말해 주는 곳", 0, "TCP는 내 커널에서 상대 커널까지 책임지고 상대 프로그램과 상대 DB는 책임지지 않아요")
f.panel(150, 62, 302, 100, "TCP가 책임지는 구간", "good")
f.box(24, 98, 110, 50, "내 프로그램", tone="rest", size=15); f.arrow(136, 123, 164, 123, "")
f.box(168, 98, 110, 50, "내 커널", tone="good", size=16); f.arrow(282, 123, 322, 123, "", tone="good")
f.box(326, 98, 110, 50, "상대 커널", tone="good", size=16); f.arrow(440, 123, 468, 123, "")
f.box(472, 98, 118, 50, "상대 프로그램", tone="bad", size=15); f.arrow(592, 123, 612, 123, "")
f.box(616, 98, 80, 50, "상대 DB", tone="bad", size=15)
f.done()

f = Net("09-01", "스트림", "세 번 쓰고 한 번 읽기", 0, "8바이트씩 세 번 쓴 것을 24바이트로 한 번에 읽었어요")
f.spans(74, [("write", [(0, 8, "주문1;", "main"), (8, 16, "주문2;", "plan"), (16, 24, "주문3;", "good")]), ("read", [(0, 24, "주문1;주문2;주문3;", "shared")])], end=24, x=100, w=580, h=44, gap=14, ticks=(0, 8, 16, 24), unit="바이트")
f.done()

f = Net("09-01", "기록", "보낼 바이트의 줄", 0, "확인받은 바이트, 보냈지만 확인을 기다리는 바이트, 아직 안 보낸 바이트로 나뉘고 경계가 SND.UNA와 SND.NXT예요")
f.box(24, 96, 220, 52, "확인받음", tone="good", size=17); f.box(248, 96, 220, 52, "확인을 기다림", tone="shared", size=17); f.box(472, 96, 224, 52, "아직 안 보냄", tone="rest", size=17)
f.text(246, 84, "SND.UNA", 15, "plain", True, "middle"); f.text(470, 84, "SND.NXT", 15, "plain", True, "middle")
f.text(358, 172, "송신 버퍼에 남아 있음", 14, "shared", False, "middle")
f.done()

f = Net("09-01", "유실과_시간", "100만 바이트를 보낸 시간", 0, "유실이 없으면 0.1초, 1%면 0.3초, 10%면 7.8초예요")
f.bars(72, [("유실 0%", 0.1, "0.1초", "good"), ("유실 1%", 0.3, "0.3초", "shared"), ("유실 10%", 7.8, "7.8초", "bad")], 7.8, x=120, w=470, h=32)
f.done()
