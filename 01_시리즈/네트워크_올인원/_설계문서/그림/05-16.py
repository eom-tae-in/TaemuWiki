"""05-16 QoS. 시간과 처리량은 _examples/05-16의 실행 결과예요."""
from netfig import Net

f = Net("05-16", "대표", "꽉 찬 회선에서 음성의 순서만 바꾸면", 0, "음성이 기다리는 시간은 99.1ms에서 0.08ms로 줄고, 전체 처리량은 9.72Mbit/s로 같아요")
f.text(24, 84, "음성이 기다린 시간", 16, "plain", True); f.bars(96, rows=[("온 순서대로", 99.1, "99.1ms", "bad"), ("음성 먼저", 0.08, "0.08ms", "good")], most=99.1, x=130, w=440, h=30)
f.text(24, 204, "전체 처리량", 16, "plain", True); f.bars(216, rows=[("온 순서대로", 9.72, "9.72Mbit/s", "rest"), ("음성 먼저", 9.72, "9.72Mbit/s", "rest")], most=9.72, x=130, w=440, h=30)
f.done()

f = Net("05-16", "비트", "ToS 바이트 = 0xb8", 0, "여덟 비트 중 앞 여섯 비트 101110이 DSCP 46, 뒤 두 비트 00이 ECN이에요")
for i, b in enumerate("10111000"): f.box(24 + i * 84, 66, 80, 44, b, tone="main" if i < 6 else "rest", size=19, code=True)
f.text(276, 138, "DSCP 46 (음성)", 16, "main", True, "middle"); f.text(610, 138, "ECN", 16, "rest", True, "middle")
f.done()

f = Net("05-16", "줄", "줄이 가득 찼을 때", 0, "1,000,000비트가 쌓인 줄이 1초에 10,000,000비트를 내보내는 회선으로 빠져나가는 데 100ms가 걸려요")
f.panel(24, 62, 420, 92, "쌓인 줄 1,000,000비트", "shared")
for i in range(9): f.box(40 + i * 43, 98, 39, 40, "", tone="shared")
f.arrow(448, 116, 506, 116, "", tone="main"); f.box(510, 82, 186, 66, "10Mbit/s", "100ms 만에 비워요", tone="main", size=18)
f.done()

f = Net("05-16", "넘침", "10Mbit/s로 정한 곳에 20Mbit/s가 1초 동안 오면", 0, "쉐이핑은 두 배 시간에 걸쳐 모두 보내고, 폴리싱은 1초 만에 끝나지만 절반을 버려요")
f.spans(66, [("온 것", [(0, 1, "20Mbit", "rest")]), ("쉐이핑", [(0, 2, "20Mbit을 천천히", "main")]), ("폴리싱", [(0, 1, "10Mbit만", "bad")])], end=2, x=100, w=580, h=40, gap=10, ticks=[0, 1, 2], unit="초")
f.text(400, 191, "나머지 10Mbit은 버림", 15, "bad", True)
f.done()

f = Net("05-16", "큐디스크", "보내는 줄이 있는 곳", 0, "소켓에서 TCP/IP를 지난 패킷이 qdisc에서 줄을 서고 랜카드로 나가요")
f.box(24, 82, 130, 64, "소켓", tone="rest", size=17); f.box(570, 82, 126, 64, "랜카드", tone="rest", size=17); f.panel(210, 62, 304, 104, "qdisc", "main")
f.box(226, 94, 60, 28, "EF", tone="good", size=15)
for i in range(4): f.box(226 + i * 66, 128, 60, 28, "보통", tone="shared", size=15)
f.arrow(158, 114, 206, 114, ""); f.arrow(518, 114, 566, 114, "")
f.done()
