"""04-09 네트워크 루프와 STP. 수와 상태는 15절 실습에서 잰 값이에요."""
from netfig import Net

f = Net("04-09", "대표", "고리를 막으면 폭풍이 멈춰요", 0, "두 케이블이 고리를 만들면 프레임이 끝없이 돌고, 하나를 막으면 한 번만 지나가요")
for x, n, t in ((24, "고리: 끝없이 돎", "bad"), (370, "하나를 막음", "good")):
    f.panel(x, 66, 326, 150, n, t); f.box(x + 18, 104, 80, 92, "sw1", tone="plain", size=17); f.box(x + 228, 104, 80, 92, "sw2", tone="plain", size=17)
f.arrow(124, 126, 250, 126, tone="bad"); f.arrow(250, 174, 124, 174, tone="bad")
f.arrow(470, 126, 596, 126, tone="good"); f.line(470, 174, 596, 174, "rest", True); f.text(533, 168, "막힘", 14, "rest", True, "middle")
f.done()

f = Net("04-09", "나무", "뿌리로 가는 길 하나씩만 남아요", 0, "sw1이 뿌리이고 sw2와 sw3은 뿌리로 가는 길을 하나씩 쓰며, sw2와 sw3 사이는 막혀요")
f.box(270, 72, 180, 52, "sw1", "루트 브리지", tone="plan", size=16)
f.box(70, 190, 150, 52, "sw2", tone="plain", size=16); f.box(500, 190, 150, 52, "sw3", tone="plain", size=16)
f.line(290, 126, 160, 188, "good", False, 4); f.line(430, 126, 560, 188, "good", False, 4); f.line(222, 216, 498, 216, "rest", True, 2); f.text(360, 208, "막힘", 14, "rest", True, "middle")
f.text(196, 150, "루트 포트", 14, "good", True, "end"); f.text(524, 150, "루트 포트", 14, "good", True)
f.done()

f = Net("04-09", "복구", "링크가 끊긴 뒤 다시 통신하기까지", 0, "STP는 듣기 15초와 배우기 15초를 기다리고, RSTP는 조건이 맞으면 1초 안에 열어요")
f.spans(80, [("STP", [(0, 15, "듣기", "bad"), (15, 30, "배우기", "bad"), (30, 38, "통신", "good")]), ("RSTP", [(1, 38, "통신", "good")])], end=38, x=100, w=590, h=46, ticks=(0, 15, 30), unit="초")
f.done()

f = Net("04-09", "폭풍", "안내 프레임 두 개가 1초에 46만 개로", 0, "고리가 있을 때 1초에 467,770개, 케이블 하나를 내리면 0개예요")
f.bars(80, [("고리 있음", 467770, "467,770개", "bad"), ("하나를 내림", 0, "0개", "good")], most=467770, x=140, w=440, h=36)
f.done()

f = Net("04-09", "상태", "한 구멍만 막고 나머지는 차례로 열어요", 0, "세 구멍은 listening, learning, forwarding으로 바뀌고 l2b는 3초부터 blocking이에요")
L, M, F, B = ("듣기", "rest"), ("배우기", "shared"), ("전달", "good"), ("막힘", "bad")
f.grid(94, [("l1a", [L, L, M, F]), ("l1b", [L, L, M, F]), ("l2a", [L, L, M, F]), ("l2b", [L, B, B, B])], heads=("0초", "3초", "6초", "9초"), x=100, w=590, h=36, size=14)
f.done()
