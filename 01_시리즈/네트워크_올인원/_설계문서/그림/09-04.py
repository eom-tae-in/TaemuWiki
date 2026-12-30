"""09-04 데이터 전송과 순서 번호. 번호는 _examples/09-01 실습망의 캡처예요."""
from netfig import Net

f = Net("09-04", "대표", "글자마다 번호가 있어요", 0, "hello와 줄바꿈 6바이트가 1번부터 6번을 쓰고, 받은 쪽은 7번부터 달라고 답해요")
for i, c in enumerate(["h", "e", "l", "l", "o", "\\n"]):
    f.box(24 + i * 74, 76, 68, 56, c, tone="main", size=20); f.text(58 + i * 74, 152, str(i + 1), 15, "rest", False, "middle")
f.empty(24 + 6 * 74, 76, 68, 56, ""); f.text(58 + 6 * 74, 152, "7", 15, "bad", True, "middle")
f.text(554, 110, "ack 7", 20, "good", True)
f.done()

f = Net("09-04", "누적", "확인이 사라져도 다음 확인이 대신해요", 0, "세 조각을 받았고 ack 2897이 사라졌지만 ack 4345가 앞의 전부를 확인해요")
f.text(24, 99, "받은 조각", 15, "plain", True); f.text(24, 151, "확인", 15, "plain", True)
for i, (a, b) in enumerate(((1, 1449), (1449, 2897), (2897, 4345))): f.box(130 + i * 190, 74, 184, 40, f"{a}:{b}", tone="main", size=16)
f.box(130, 126, 184, 40, "ack 1449", tone="good", size=16); f.empty(320, 126, 184, 40, "ack 2897"); f.box(510, 126, 184, 40, "ack 4345", tone="good", size=16)
f.box(130, 178, 564, 30, "ack 4345가 확인한 범위", tone="good", size=15)
f.done()

f = Net("09-04", "도착", "1001번을 기다릴 때 온 조각", 0, "1001부터 온 조각은 받고, 1501부터 온 조각은 보관하고, 501부터 온 조각은 버리고, 901부터 온 조각은 겹친 100바이트를 빼고 받아요")
f.text(628, 66, "보내는 답", 14, "rest", False, "middle")
k = 330 / 1500; X = lambda n: 130 + (n - 501) * k
for i, (n, a, b, t, say, ack, at) in enumerate((("다음 차례", 1001, 1501, "good", "받음", "ack 1501", "good"), ("앞이 빔", 1501, 2001, "shared", "보관", "ack 1001", "bad"), ("이미 받음", 501, 1001, "rest", "버림", "ack 1001", "rest"), ("일부 겹침", 901, 1201, "good", "200 받음", "ack 1201", "good"))):
    y = 74 + i * 48; f.text(24, y + 25, n, 15, "plain", True)
    if a == 901: f.box(X(901), y, 100 * k, 38, "", tone="rest"); a = 1001; f.box(X(a), y, 200 * k + 26, 38, say, tone=t, size=14)
    else: f.box(X(a), y, (b - a) * k, 38, say, tone=t, size=15)
    f.box(560, y, 136, 38, ack, tone=at, size=16)
f.line(X(1001), 66, X(1001), 262, "bad", True, 2); f.text(X(1001), 280, "1001", 14, "bad", True, "middle")
f.done()

f = Net("09-04", "구역", "보내는 쪽이 보는 번호", 0, "10,000번까지 확인받았고, 24,480번까지는 확인을 기다리는 중이고, 30,000번까지는 지금 보내도 되고, 그 뒤는 아직 안 돼요")
k = 460 / 20000
f.box(24, 78, 96, 60, "확인받음", tone="good", size=16); f.box(124, 78, 14480 * k - 4, 60, "확인 기다리는 중", "14,480바이트", tone="main", size=17)
f.box(124 + 14480 * k, 78, 5520 * k - 2, 60, "보내도 됨", "5,520바이트", tone="shared", size=17); f.empty(588, 78, 108, 60, "아직")
f.line(123, 150, 584, 150, "plain", width=2); f.line(123, 144, 123, 156, "plain", width=2); f.line(584, 144, 584, 156, "plain", width=2)
f.text(353, 172, "상대의 창 20,000바이트", 15, "plain", True, "middle")
f.done()

f = Net("09-04", "구조", "받는 쪽 커널의 두 자리", 0, "1부터 1448까지는 수신 큐에서 프로그램이 읽고, 사라진 1449부터 2896까지가 비어서 2897부터 4344까지는 순서 어긋남 큐에서 기다려요")
f.panel(24, 66, 220, 118, "수신 큐", "good"); f.box(40, 106, 188, 58, "1:1449", tone="good", size=18)
f.empty(252, 106, 188, 58, "1449:2897")
f.panel(448, 66, 248, 118, "순서 어긋남 큐", "shared"); f.box(464, 106, 216, 58, "2897:4345", tone="shared", size=18)
f.text(134, 208, "프로그램이 읽음", 15, "good", True, "middle"); f.text(346, 208, "사라짐", 15, "bad", True, "middle"); f.text(572, 208, "프로그램은 못 봄", 15, "shared", True, "middle")
f.done()

f = Net("09-04", "중복", "첫 조각을 잃었을 때 b의 답", 0, "0.203초부터 ack 1을 여덟 번 되풀이하고, 다시 보낸 조각이 도착한 0.305초에 ack 15433으로 뛰어요")
for i in range(8): f.box(24 + i * 58, 76, 54, 46, "ack 1", tone="bad", size=14)
f.arrow(490, 99, 558, 99, "", tone="rest"); f.box(562, 76, 134, 46, "ack 15433", tone="good", size=17)
f.text(24, 146, "0.203초", 14, "rest"); f.text(562, 146, "0.305초", 14, "rest"); f.text(256, 146, "여덟 번", 14, "bad", True, "middle")
f.done()
