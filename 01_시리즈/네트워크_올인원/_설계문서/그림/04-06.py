"""04-06 ARP의 동작 원리. 시각과 바이트는 15절 실습에서 잡은 값이에요."""
from netfig import Net

f = Net("04-06", "대표", "묻는 것은 서버가 아니라 공유기의 MAC", 0, "노트북은 다음에 넘길 공유기의 MAC만 묻고, 이 질문은 공유기를 넘어가지 않아요")
f.box(24, 80, 130, 64, "노트북", tone="main", size=17); f.box(400, 80, 130, 64, "공유기", "192.168.0.1", tone="good", size=17); f.box(606, 80, 90, 64, "서버", tone="rest", size=17)
f.arrow(156, 98, 398, 98, "192.168.0.1 누구예요?", tone="shared"); f.arrow(398, 130, 156, 130, tone="good"); f.text(277, 150, "저예요, …:53:01", 13, "good", True, "middle")
f.line(532, 112, 604, 112, "rest", True); f.text(568, 104, "안 넘어감", 13, "rest", anchor="middle")
f.done()

f = Net("04-06", "질문", "묻기는 모두에게, 답은 한 명에게", 0, "a의 요청은 b와 c 모두에게 가고, 찾는 주소를 가진 b만 a에게 답해요")
for x, n, t in ((24, "요청: 172.28.20.2 누구예요?", "shared"), (370, "응답: 저예요", "good")):
    f.panel(x, 66, 326, 166, n, t); f.box(x + 20, 130, 70, 48, "a", ".1", tone="main", size=17); f.box(x + 236, 98, 70, 48, "b", ".2", tone="main", size=17); f.box(x + 236, 168, 70, 48, "c", ".3", tone="rest", size=17)
f.arrow(116, 148, 258, 124, tone="shared"); f.arrow(116, 160, 258, 190, tone="shared"); f.arrow(604, 124, 462, 150, tone="good")
f.done()

f = Net("04-06", "실패", "답이 없으면 약 3초 뒤 포기해요", 0, "1초 간격으로 세 번 묻고 3.075초에 Host Unreachable이 나왔어요")
f.spans(80, [("a의 커널", [(0, 1, "묻기", "shared"), (1, 2, "다시 묻기", "shared"), (2, 3, "다시 묻기", "shared"), (3, 3.8, "FAILED", "bad")])], end=3.8, x=110, w=580, h=50, ticks=(0, 1, 2, 3), unit="초")
f.done()

f = Net("04-06", "칸", "ARP 요청 28바이트", 0, "종류와 길이 6바이트, 동작 2, 보낸 쪽 MAC 6과 IP 4, 찾는 쪽 MAC 6과 IP 4바이트예요")
x = 24; k = 672 / 28
for b, n, v, t in ((6, "종류, 길이", "6바이트", "rest"), (2, "1", "요청", "shared"), (6, "보낸 MAC", "a의 주소", "main"), (4, "보낸 IP", "20.1", "main"), (6, "찾는 MAC", "0 (모름)", "bad"), (4, "찾는 IP", "20.2", "good")):
    f.box(x, 76, b * k - 4, 62, n, v, tone=t, size=15); x += b * k
f.done()

f = Net("04-06", "무작위", "REACHABLE은 15초에서 45초 사이", 0, "기준 30초의 절반에서 1.5배 사이를 무작위로 정해요")
f.spans(80, [("유지 시간", [(0, 15, "항상", "good"), (15, 45, "무작위로 끝나요", "shared")])], end=48, x=120, w=570, h=48, ticks=(0, 15, 30, 45), unit="초")
f.done()
