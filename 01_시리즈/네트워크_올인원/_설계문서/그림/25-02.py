"""25-02 Docker 네트워크 드라이버. 주소와 속도는 _examples/25-02에서 2026-12-25에 본 것이에요(Docker 29.10.2)."""
from netfig import Net

f = Net("25-02", "대표", "컨테이너가 서는 자리", 0, "bridge는 서버 뒤에 172.18.0.2로, host는 서버와 같은 198.51.100.20으로, macvlan은 서버 옆에 198.51.100.50으로, overlay는 서버 둘에 걸쳐 10.0.1.2와 10.0.1.4로 서요")
def row(y, name): f.text(24, y + 30, name, 17, "plain", True); f.box(130, y, 84, 48, "바깥", tone="rest", size=15)
def wire(x1, x2, y, tone="rest"): f.line(x1, y + 24, x2, y + 24, tone, width=3)
row(66, "bridge"); wire(214, 262, 66); f.box(262, 66, 170, 48, "서버", sub="198.51.100.20", tone="shared", size=15); wire(432, 480, 66, "main"); f.box(480, 66, 170, 48, "컨테이너", sub="172.18.0.2", tone="main", size=15)
row(128, "host"); wire(214, 262, 128); f.box(262, 128, 170, 48, "서버와 컨테이너", sub="198.51.100.20", tone="bad", size=15)
row(190, "macvlan"); wire(214, 480, 190, "main"); f.box(480, 190, 170, 48, "컨테이너", sub="198.51.100.50", tone="main", size=15)
f.text(24, 282, "overlay", 17, "plain", True); f.box(130, 252, 136, 48, "컨테이너", sub="10.0.1.2", tone="main", size=15); wire(266, 290, 252, "main"); f.box(290, 252, 76, 48, "서버", tone="shared", size=15); wire(366, 390 + 24, 252); f.box(414, 252, 76, 48, "서버", tone="shared", size=15); wire(490, 514, 252, "main"); f.box(514, 252, 136, 48, "컨테이너", sub="10.0.1.4", tone="main", size=15)
f.done()

f = Net("25-02", "나누기", "red에 있는 앱이 부를 수 있는 곳", 0, "같은 red의 이웃은 되고 blue에만 있는 앱은 안 되고, blue의 앱을 red에도 이으면 돼요")
f.grid(82, [("red의 이웃", [("답이 와요", "good")]), ("blue에만 있는 앱", [("시간 초과", "bad")]), ("blue의 앱을 red에도 이음", [("답이 와요", "good")])], ["결과"], 230, 300, h=38)
f.done()
