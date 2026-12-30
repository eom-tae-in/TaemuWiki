"""06-05 RIP와 OSPF와 IS-IS. 비용은 FRR의 기준 100Gbit/s로 계산했고 표와 패킷은 _examples/06-03 실습의 결과예요."""
from math import cos, pi, sin
from netfig import Net

f = Net("06-05", "대표", "같은 네트워크, 다른 선택", 0, "바로 가는 10Mbit/s 길은 1홉에 비용 10,000, 거쳐 가는 1Gbit/s 길은 2홉에 비용 200이에요. RIP는 바로 가는 길을, OSPF는 거쳐 가는 길을 골라요")
f.box(24, 122, 90, 56, "회사", tone="main", size=18); f.box(606, 122, 90, 56, "서버", tone="good", size=18); f.box(315, 72, 90, 50, "라우터", tone="shared", size=16)
f.arrow(118, 134, 311, 100, "", tone="good"); f.arrow(409, 100, 602, 134, "", tone="good"); f.text(200, 102, "1Gbit/s", 15, "good", True, "middle"); f.text(520, 102, "1Gbit/s", 15, "good", True, "middle")
f.arrow(118, 166, 602, 166, "", tone="bad"); f.text(360, 158, "10Mbit/s", 15, "bad", True, "middle")
f.grid(228, [("RIP", [("1홉, 고름", "bad"), ("2홉", "rest")]), ("OSPF", [("비용 10,000", "rest"), ("비용 200, 고름", "good")])], heads=("바로 가는 길", "거쳐 가는 길"), x=100, w=596, h=40, size=16)
f.done()

f = Net("06-05", "비용", "r1에서 서버 쪽까지 30", 0, "r1에서 r2까지 10, r2에서 r4까지 10, r4에서 서버 네트워크까지 10이에요")
for x, n, t in ((24, "r1", "shared"), (218, "r2", "shared"), (412, "r4", "shared"), (576, "172.28.37.0", "good")): f.box(x, 74, 120 if n[0] == "1" else 84, 52, n, tone=t, size=17 if n[0] == "r" else 16)
for a, b in ((108, 218), (302, 412), (496, 576)): f.line(a, 100, b, 100, "main", False, 3); f.text((a + b) / 2, 90, "10", 18, "main", True, "middle")
f.done()

f = Net("06-05", "대표라우터", "서로 맞추기와 대표하고만 맞추기", 0, "라우터 10대가 모두 서로 맞추면 45쌍, 대표하고만 맞추면 9쌍이에요")
for cx, star, word, tone in ((190, False, "45쌍", "bad"), (530, True, "9쌍", "good")):
    p = [(cx + 78 * cos(2 * pi * i / 10 - pi / 2), 160 + 78 * sin(2 * pi * i / 10 - pi / 2)) for i in range(10)]
    for i in range(10):
        for j in range(i + 1, 10):
            if not star or i == 0: f.line(*p[i], *p[j], tone, False, 1.4)
    for i, (x, y) in enumerate(p): f.dot(x, y, 9 if star and i == 0 else 7, "shared" if star and i == 0 else "main")
    f.text(cx, 272, word, 19, tone, True, "middle")
f.text(530 + 16, 80, "대표", 15, "shared", True)
f.done()

f = Net("06-05", "구역", "가운데 area 0에 모두 붙어요", 0, "area 1과 area 2가 area 0에 붙어 있고, 구역의 경계에서는 요약만 넘어가요")
for x, n, t in ((24, "area 1", "main"), (264, "area 0", "shared"), (504, "area 2", "main")): f.box(x, 76, 192, 76, n, "가운데 구역" if n[-1] == "0" else "자세한 지도", tone=t, size=19)
for a, b in ((218, 262), (502, 458)): f.arrow(a, 114, b, 114, "", tone="rest")
f.text(240, 176, "요약만", 15, "rest", True, "middle"); f.text(480, 176, "요약만", 15, "rest", True, "middle")
f.done()

f = Net("06-05", "세표", "이웃에서 지도로, 지도에서 길로", 0, "이웃 표는 누가 살아 있는지, 링크 상태 데이터베이스는 구역의 지도, 라우팅 테이블은 다음 홉을 담아요. 지도에서 다익스트라로 길을 계산해요")
xs = (24, 258, 492)
for x, n, s, t in zip(xs, ("이웃 표", "지도 (LSA 모음)", "라우팅 테이블"), ("누가 살아 있나", "구역의 모두가 같음", "다음 홉"), ("main", "shared", "good")): f.box(x, 88, 180 if x < 492 else 204, 66, n, s, tone=t, size=17)
f.arrow(208, 121, 254, 121, "", tone="rest"); f.arrow(442, 121, 488, 121, "", tone="rest"); f.text(465, 80, "다익스트라", 14, "rest", True, "middle")
f.done()

f = Net("06-05", "인사", "마지막 인사에서 40초 뒤", 0, "r2가 20초에 마지막 Hello를 보내고 멈추면 r1은 60초에 이웃이 죽었다고 판단해요")
f.spans(80, [("r2", [(0, 20, "살아 있음", "good"), (20, 70, "멈춤", "wait")]), ("r1", [(0, 20, "Full", "good"), (20, 60, "40초 기다림", "shared"), (60, 70, "Down", "bad")])], end=70, x=70, w=616, h=44, gap=12, ticks=[0, 10, 20, 30, 40, 50, 60, 70], unit="초")
for t in (0, 10, 20): f.dot(70 + t * 616 / 70, 70, 5, "main")
f.text(70 + 22 * 616 / 70, 72, "점은 Hello", 14, "main", True)
f.done()
