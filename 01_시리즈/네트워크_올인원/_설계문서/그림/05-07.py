"""05-07 IPv4 헤더와 단편화. 조각의 값은 서버의 캡처와 FragmentPlan.java의 출력이에요."""
from netfig import Net

f = Net("05-07", "대표", "3,008바이트가 세 조각으로", 0, "1,480바이트, 1,480바이트, 48바이트로 나뉘고 포트는 첫 조각에만 있어요")
k = 640 / 3008
f.box(24, 68, 672, 44, "데이터 3,008바이트", tone="rest", size=16)
for x, n, say, t in ((24, 1480, "1,480", "main"), (24 + 1480 * k + 10, 1480, "1,480", "bad"), (24 + 2960 * k + 20, 48, "", "bad")):
    f.box(x, 142, max(n * k, 11), 50, say, tone=t, size=17)
    f.arrow(min(x + n * k / 2, 688), 115, min(x + n * k / 2, 688), 139, "", tone="rest")
f.text(181, 214, "포트 있음", 15, "main", True, "middle"); f.text(506, 214, "포트 없음", 15, "bad", True, "middle"); f.text(696, 214, "48", 15, "bad", True, "end")
f.done()

f = Net("05-07", "헤더", "IPv4 헤더 20바이트", 0, "한 줄이 32비트이고 다섯 줄이에요. 식별자, 플래그, 조각 오프셋이 단편화에 쓰여요")
f.fields(86, [[("버전", 4, "4", "plain"), ("길이", 4, "5", "plain"), ("DSCP, ECN", 8, "", "rest"), ("전체 길이", 16, "", "plain")], [("식별자", 16, "", "shared"), ("DF MF", 3, "", "shared"), ("조각 오프셋", 13, "", "shared")], [("TTL", 8, "", "main"), ("프로토콜", 8, "", "plain"), ("헤더 체크섬", 16, "", "main")], [("출발지 IP", 32, "", "good")], [("목적지 IP", 32, "", "good")]])
f.done()

f = Net("05-07", "손실", "조각의 수와 전체를 잃을 확률", 0, "조각 하나의 손실이 1%면 1개일 때 1%, 3개 2.97%, 6개 5.85%, 10개 9.56%예요")
f.bars(66, [(f"{n}개", (1 - 0.99 ** n) * 100, f"{(1 - 0.99 ** n) * 100:.2f}%", "bad" if n == 3 else "rest") for n in (1, 3, 6, 10)], 10, x=90, w=500, h=30, gap=10)
f.done()

f = Net("05-07", "전체", "r1이 나누고 서버가 합쳐요", 0, "PC가 보낸 1,428바이트를 r1이 1,300과 148로 나누고 r2는 그대로 넘기고 서버가 합쳐요")
for x, n, t in ((24, "PC", "main"), (228, "r1", "shared"), (432, "r2", "rest"), (616, "서버", "good")): f.box(x, 70, 80, 60, n, tone=t, size=17)
for a, b, say in ((106, 226, "MTU 1,500"), (310, 430, "MTU 1,300"), (514, 614, "MTU 1,500")): f.arrow(a, 100, b, 100, "", tone="rest"); f.text((a + b) / 2, 88, say, 14, "rest", False, "middle")
f.box(112, 150, 108, 38, "1,428", tone="main", size=16)
for x in (316, 510): f.box(x, 150, 98, 38, "1,300", tone="shared", size=16); f.box(x, 194, 42, 34, "148", tone="shared", size=14)
f.box(616, 150, 80, 38, "합침", tone="good", size=16)
f.done()

f = Net("05-07", "캡처", "식별자 43231인 세 조각", 0, "오프셋 0은 flags +와 포트 9999, 오프셋 1480은 flags +와 포트 없음, 오프셋 2960은 flags none과 포트 없음")
f.grid(66, rows=[("offset 0", [("[+]", "shared"), ("9999", "good"), ("1500", "plain")]), ("offset 1480", [("[+]", "shared"), ("없음", "bad"), ("1500", "plain")]), ("offset 2960", [("[none]", "rest"), ("없음", "bad"), ("68", "plain")])], heads=["flags", "포트", "length"], x=170, w=526, h=42, size=16)
f.done()
