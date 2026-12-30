"""06-04 라우팅 알고리즘. 값은 PathFinding.java의 출력이에요."""
from netfig import Net

f = Net("06-04", "대표", "무엇을 누구에게 전하나", 0, "거리 벡터는 D까지 3이라는 결과를 이웃에게, 링크 상태는 내 링크 목록을 구역의 모두에게, 경로 벡터는 지나온 길을 이웃에게 전해요")
f.grid(76, [("거리 벡터", [("D까지 3", "main"), ("이웃에게", "main")]), ("링크 상태", [("내 링크: B 1, D 5", "good"), ("모두에게", "good")]), ("경로 벡터", [("지나온 길: B, C, D", "plan"), ("이웃에게", "plan")])], heads=("전하는 말", "누구에게"), x=130, w=560, h=44, size=16)
f.done()

f = Net("06-04", "망", "A에서 D까지, 바로 가면 5", 0, "A와 B, B와 C, C와 D는 비용 1, A와 D는 비용 5로 이어져 있어요")
for x, n in ((90, "A"), (270, "B"), (450, "C"), (630, "D")): f.box(x - 28, 72, 56, 50, n, tone="good" if n in "AD" else "main", size=20)
for x in (118, 298, 478): f.line(x, 97, x + 124, 97, "main", False, 3); f.text(x + 62, 88, "1", 17, "main", True, "middle")
f.line(90, 122, 90, 162, "rest"); f.line(90, 162, 630, 162, "rest"); f.line(630, 162, 630, 122, "rest"); f.text(360, 154, "5", 17, "rest", True, "middle")
f.done()

f = Net("06-04", "벡터", "A의 표가 채워지는 모습", 0, "0번 교환에는 모두 모름, 1번에 B 1과 D 5, 2번에 C 2, 3번에 D가 3으로 바뀌어요")
f.grid(76, [("처음", [("모름", "rest"), ("모름", "rest"), ("모름", "rest")]), ("1번 교환", [("1", "good"), ("모름", "rest"), ("5", "shared")]), ("2번 교환", [("1", "plain"), ("2", "good"), ("5", "plain")]), ("3번 교환", [("1", "plain"), ("2", "plain"), ("3", "good")])], heads=("B까지", "C까지", "D까지"), x=130, w=560, h=38, size=17)
f.done()

f = Net("06-04", "확정", "비용이 작은 것부터 확정해요", 0, "비용의 눈금 위에서 A는 0, B는 1, C는 2, D는 3에 확정되고, D로 바로 가는 5는 버려요")
f.line(60, 128, 664, 128, "rest")
for i in range(6): f.line(60 + i * 116, 122, 60 + i * 116, 134, "rest"); f.text(60 + i * 116, 154, str(i), 15, "rest", True, "middle")
for i, n in enumerate("ABCD"): f.box(60 + i * 116 - 24, 72, 48, 42, n, tone="good", size=19)
f.empty(610, 72, 60, 42, "D")
f.text(24, 180, "비용", 15, "rest", True)
f.done()

f = Net("06-04", "되돌림", "Y가 했던 말을 Z가 되돌려 말해요", 0, "X가 사라진 뒤 Z가 Y에게 X까지 2라고 말하고, Y는 Z를 거치면 3이라고 답해요")
f.empty(24, 84, 110, 62, "X"); f.box(230, 84, 110, 62, "Y", tone="main", size=20); f.box(586, 84, 110, 62, "Z", tone="shared", size=20)
f.line(138, 115, 226, 115, "bad", True)
f.arrow(582, 100, 344, 100, "X까지 2 (Y를 거쳐)", tone="shared"); f.arrow(344, 134, 582, 134, "그럼 나는 3", tone="main", above=False)
f.done()

f = Net("06-04", "세기", "16에 닿아야 끝나요", 0, "Y의 거리는 못 감, 3, 5, 7, 9, 11, 13, 15, 못 감으로, Z의 거리는 2, 4, 6, 8, 10, 12, 14, 못 감, 못 감으로 바뀌어요")
f.text(74, 82, "교환", 14, "rest", True, "end")
for row, (n, vals, tone) in enumerate((("Y", (16, 3, 5, 7, 9, 11, 13, 15, 16), "main"), ("Z", (2, 4, 6, 8, 10, 12, 14, 16, 16), "shared"))):
    f.text(60, 122 + row * 50, n, 18, tone, True, "middle")
    for i, v in enumerate(vals): f.box(88 + i * 68, 94 + row * 50, 62, 42, "못 감" if v == 16 else str(v), tone="bad" if v == 16 else tone, size=16)
for i in range(9): f.text(88 + i * 68 + 31, 82, "처음" if i == 0 else str(i), 14, "rest", True, "middle")
f.done()

f = Net("06-04", "퍼짐", "소식이 C까지 가는 차례", 0, "링크 상태는 A, B, C가 차례로 전하고 각자 계산해서 빨리 끝나고, 거리 벡터는 A가 계산한 뒤에야 B가 받고, B가 계산한 뒤에야 C가 받아요")
y = 88
for title, rows in (("링크 상태", [("A", [(0, 1, "전함", "good"), (1, 4, "계산", "main")]), ("B", [(1, 2, "전함", "good"), (2, 5, "계산", "main")]), ("C", [(2, 3, "받음", "good"), (3, 6, "계산", "main")])]), ("거리 벡터", [("A", [(0, 3, "계산", "main"), (3, 4, "전함", "good")]), ("B", [(4, 7, "계산", "main"), (7, 8, "전함", "good")]), ("C", [(8, 11, "계산", "main")])])):
    f.text(24, y - 8, title, 15, "plain", True)
    f.spans(y, rows, end=11, x=60, w=630, h=32, gap=6); y += 3 * 38 + 34
f.done()
