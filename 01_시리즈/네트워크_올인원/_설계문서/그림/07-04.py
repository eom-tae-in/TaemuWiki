"""07-04 포트 포워딩과 Hairpin NAT. 주소는 _examples/07-02 실습망의 값이에요."""
from netfig import Net

f = Net("07-04", "대표", "답이 다른 길로 왔어요", 0, "내 PC는 공유기에게 물었는데 서버가 공유기를 거치지 않고 바로 답해서 거절해요")
f.box(24, 86, 170, 64, "내 PC", tone="main", size=18); f.box(276, 86, 170, 64, "공유기", tone="rest", size=18); f.box(526, 86, 170, 64, "서버", tone="shared", size=18)
f.arrow(198, 118, 272, 118, "", tone="main"); f.arrow(450, 118, 522, 118, "", tone="main"); f.text(235, 104, "요청", 15, "main", True, "middle")
f.line(611, 154, 611, 196, "bad", False, 2); f.line(611, 196, 109, 196, "bad", False, 2); f.arrow(109, 196, 109, 154, "", tone="bad"); f.text(360, 186, "직접 답함", 16, "bad", True, "middle"); f.text(109, 222, "모르는 주소라 거절", 15, "bad", True, "middle")
f.done()

f = Net("07-04", "포워딩", "밖에서 8080으로 오면", 0, "공유기가 목적지만 nas로 바꾸고 출발지는 그대로 둬요")
f.grid(80, [("공유기 앞", [("172.28.53.80", "main"), ("172.28.53.2:8080", "shared")]), ("공유기 뒤", [("172.28.53.80", "main"), ("172.28.51.20:8080", "good")])], heads=("출발지 (손님)", "목적지"), x=130, w=530, h=44, size=16)
f.done()

def names(f, y, router="공유기"):
    f.box(24, y, 170, 60, "pc", "172.28.51.10", tone="main", size=17); f.box(275, y, 170, 60, router, "172.28.53.2", tone="rest", size=17); f.box(526, y, 170, 60, "nas", "172.28.51.20", tone="shared", size=17)

f = Net("07-04", "실패", "출발지가 그대로라서", 0, "nas가 받은 패킷의 출발지는 pc이고, 답은 pc에게 바로 가고, pc는 RST로 거절해요")
names(f, 76); f.arrow(198, 106, 271, 106, "", tone="main"); f.arrow(449, 106, 522, 106, "", tone="main")
f.grid(176, [("nas가 받은 것", [("51.10", "main"), ("51.20", "shared")]), ("nas의 답", [("51.20", "shared"), ("51.10", "main")]), ("pc가 기다린 답", [("53.2", "bad"), ("51.10", "main")])], heads=("출발지", "목적지"), x=150, w=510, h=38, size=16)
f.done()

f = Net("07-04", "문", "들어온 문으로 되돌아 나가요", 0, "밖에서 온 패킷은 인터넷 쪽 문에서 안쪽 문으로 지나가고, 안에서 온 패킷은 안쪽 문으로 들어와 같은 문으로 나가요")
for i, (who, left, right, tone) in enumerate((("밖에서", "eth1 (인터넷)", "eth0 (안쪽)", "good"), ("안에서", "eth0 (안쪽)", "eth0 (안쪽)", "bad"))):
    y = 76 + i * 72
    f.text(24, y + 31, who, 16, tone, True); f.box(100, y, 190, 50, left, "들어온 문", tone="rest" if i == 0 else "shared", size=16); f.arrow(294, y + 25, 398, y + 25, "", tone=tone); f.box(402, y, 190, 50, right, "나가는 문", tone="shared", size=16)
f.done()

f = Net("07-04", "헤어핀", "출발지도 공유기로 바꾸면", 0, "nas가 받은 패킷의 출발지가 공유기라서 답이 공유기로 돌아오고, pc는 기다리던 주소의 답을 받아요")
names(f, 76); f.arrow(198, 96, 271, 96, "", tone="main"); f.arrow(449, 96, 522, 96, "", tone="main"); f.arrow(522, 118, 449, 118, "", tone="good"); f.arrow(271, 118, 198, 118, "", tone="good")
f.grid(176, [("nas가 받은 것", [("51.2 (공유기)", "good"), ("51.20", "shared")]), ("nas의 답", [("51.20", "shared"), ("51.2 (공유기)", "good")]), ("pc가 받은 답", [("53.2", "good"), ("51.10", "main")])], heads=("출발지", "목적지"), x=150, w=510, h=38, size=16)
f.done()
