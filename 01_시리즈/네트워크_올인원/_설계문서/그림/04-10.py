"""04-10 링크 집계와 LACP. 쏠림의 값은 LinkHash.java의 출력이에요."""
from netfig import Net

f = Net("04-10", "대표", "연결 하나는 케이블 하나만 써요", 0, "케이블 네 개를 묶어도 연결 하나는 10Gbit/s이고, 연결이 많으면 합계 40Gbit/s를 써요")
for x, n, t, k, v in ((24, "연결 하나", "bad", 1, "10Gbit/s"), (370, "연결 많음", "good", 4, "40Gbit/s")):
    f.panel(x, 66, 326, 190, n, t); f.box(x + 16, 104, 64, 104, "서버", tone="plain", size=15); f.box(x + 232, 104, 78, 104, "스위치", tone="plain", size=15)
    for i in range(4):
        y = 120 + i * 24; on = i < k
        f.line(x + 82, y, x + 230, y, t if on else "rest", not on, 5 if on else 1.5)
    f.text(x + 163, 240, v, 17, t, True, "middle")
f.done()

f = Net("04-10", "순서", "돌아가며 쓰면 순서가 섞여요", 0, "1, 2, 3, 4로 보냈는데 케이블마다 걸리는 시간이 달라 2, 1, 4, 3으로 도착해요")
T = {1: "main", 2: "shared", 3: "plan", 4: "good"}
for y, n, row in ((78, "보낸 순서", (1, 2, 3, 4)), (140, "받은 순서", (2, 1, 4, 3))):
    f.text(24, y + 30, n, 15, "plain", True)
    for i, v in enumerate(row): f.box(130 + i * 140, y, 130, 46, str(v), tone=T[v], size=18)
f.done()

f = Net("04-10", "확인", "다른 장비에 꽂힌 케이블은 빼요", 0, "서버의 케이블 셋 가운데 둘은 스위치 A에, 하나는 스위치 B에 꽂혀 있어 LACP가 하나를 묶음에서 빼요")
f.box(24, 80, 150, 160, "서버", tone="plain", size=17); f.box(520, 80, 176, 92, "스위치 A", tone="good", size=17); f.box(520, 192, 176, 48, "스위치 B", tone="bad", size=17)
f.line(176, 106, 518, 106, "good", False, 4); f.line(176, 146, 518, 146, "good", False, 4); f.line(176, 216, 518, 216, "bad", True, 2)
f.text(347, 132, "묶음", 16, "good", True, "middle"); f.text(347, 206, "상대가 달라서 뺌", 15, "bad", True, "middle")
f.done()

f = Net("04-10", "쏠림", "가장 바쁜 케이블이 맡은 비율", 0, "흐름이 1개면 100%, 8개면 50%, 100개면 29%, 10,000개면 25%이고, 주소만 쓰면 100개여도 100%예요")
f.bars(80, [("흐름 1개", 100, "100%", "shared"), ("흐름 8개", 50, "50%", "shared"), ("흐름 100개", 29, "29%", "good"), ("흐름 10,000개", 25, "25%", "good"), ("주소만, 100개", 100, "100%", "bad")], most=100, x=150, w=470, h=32)
f.done()
