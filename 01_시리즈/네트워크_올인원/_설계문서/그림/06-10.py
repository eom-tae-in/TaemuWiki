"""06-10 경로 장애와 수렴. 끊긴 시간은 _examples/06-03 실습에서 0.1초마다 ping을 보내 잰 값이에요."""
from netfig import Net

OSPF = 34.1        # 실습에서 잰 값. 마지막 Hello 뒤 언제 고장 났는지에 따라 30초에서 40초로 달라요

f = Net("06-10", "대표", "같은 고장, 끊긴 시간", 0, "링크가 꺼진 것을 바로 알면 0.1초, BFD가 있으면 0.9초, 인사만 기다리면 34초 동안 끊겨요")
f.bars(74, [("링크가 꺼짐", 0.1, "0.1초", "good"), ("BFD로 확인", 0.9, "0.9초", "main"), ("인사만 기다림", OSPF, f"{OSPF}초", "bad")], OSPF, x=160, w=440, h=36, gap=14)
f.done()

f = Net("06-10", "단계", "고장에서 복구까지", 0, "감지는 1초에서 3분, 알림은 수십 밀리초, 계산은 수 밀리초, 적용은 경로 수에 비례해요")
xs = (24, 201, 378, 555)
for x, n, s, t in zip(xs, ("감지", "알림", "계산", "적용"), ("길게는 3분", "수십 ms", "수 ms", "경로 수만큼"), ("bad", "rest", "rest", "rest")): f.box(x, 74, 141, 66, n, s, tone=t, size=18)
for x in xs[:-1]: f.arrow(x + 143, 107, x + 173, 107, "", tone="rest")
f.done()

f = Net("06-10", "조용한", "불은 켜져 있는데 패킷은 사라져요", 0, "r1과 스위치 사이의 링크는 켜져 있지만 스위치와 r2 사이가 끊겨서 r1은 고장을 몰라요")
f.box(24, 80, 130, 60, "r1", "이상 없음", tone="main", size=18); f.box(280, 80, 130, 60, "스위치", tone="rest", size=18); f.box(566, 80, 130, 60, "r2", tone="rest", size=18)
f.arrow(158, 110, 276, 110, "", tone="good"); f.text(217, 98, "켜짐", 16, "good", True, "middle")
f.line(414, 110, 450, 110, "bad", True, 2); f.empty(450, 90, 76, 40, "끊김"); f.line(526, 110, 562, 110, "bad", True, 2)
f.done()

f = Net("06-10", "감지", "간격 × 횟수", 0, "BFD 0.9초, 상태 확인 30초, OSPF 40초, AWS 전용 회선의 BGP 90초, FRR의 BGP 180초")
f.bars(74, [("BFD", 0.9, "0.3 × 3 = 0.9초", "good"), ("상태 확인", 30, "10 × 3 = 30초", "main"), ("OSPF", 40, "10 × 4 = 40초", "main"), ("BGP (AWS)", 90, "30 × 3 = 90초", "shared"), ("BGP (FRR)", 180, "60 × 3 = 180초", "bad")], 180, x=130, w=420, h=28, gap=10)
f.done()

f = Net("06-10", "재전송", "30초에 고쳐졌는데 51초에 깨어나요", 0, "0초부터 30초까지 끊긴 동안 0.2, 0.6, 1.4, 3, 6.2, 12.6, 25.4초에 다시 보냈고, 다음은 51초예요")
X, S = 110, 560 / 55
f.text(24, 96, "네트워크", 16, "plain", True); f.box(X, 74, 30 * S, 34, "끊김", tone="bad", size=16); f.box(X + 30 * S + 4, 74, 25 * S - 4, 34, "정상", tone="good", size=16)
f.text(24, 146, "다시 보냄", 16, "plain", True); f.line(X, 140, X + 55 * S, 140, "rest")
for t in (0.2, 0.6, 1.4, 3, 6.2, 12.6, 25.4): f.dot(X + t * S, 140, 6, "bad")
f.dot(X + 51 * S, 140, 7, "good")
for t in (0, 12.6, 25.4, 51): f.text(X + t * S, 170, f"{t}초", 14, "plain", True, "middle")
f.empty(X + 30 * S + 4, 124, 21 * S - 16, 32, "그냥 기다림")
f.done()

f = Net("06-10", "BFD", "지켜보는 일만 맡은 BFD", 0, "OSPF, BGP, 정적 경로가 BFD 하나에 이웃을 지켜봐 달라고 맡기고, BFD는 이웃의 BFD와 300밀리초마다 UDP 3784로 확인해요")
for i, n in enumerate(("OSPF", "BGP", "정적 경로")): f.box(24 + i * 116, 72, 104, 46, n, tone="plan", size=16); f.arrow(76 + i * 116, 122, 150 + i * 42, 164, "", tone="plan")
f.box(112, 168, 160, 54, "BFD", tone="main", size=18); f.box(536, 168, 160, 54, "이웃의 BFD", tone="main", size=18)
f.arrow(276, 186, 532, 186, "", tone="main"); f.arrow(532, 206, 276, 206, "", tone="main"); f.text(404, 176, "300ms마다", 16, "main", True, "middle"); f.text(404, 230, "UDP 3784", 15, "main", False, "middle", code=True)
f.done()

f = Net("06-10", "시간표", "r2가 조용히 죽은 뒤", 0, "OSPF만 있으면 34초 동안 패킷이 사라지고 나서 r3로 가고, BFD가 있으면 0.9초 만에 r3로 가요")
f.spans(80, [("OSPF만", [(0, OSPF, "사라짐", "bad"), (OSPF, 40, "r3로", "good")]), ("BFD", [(0, 0.9, "", "bad"), (0.9, 40, "r3로", "good")])], end=40, x=100, w=580, h=40, gap=14, ticks=(0, 10, 20, 30, 40), unit="초")
f.done()
