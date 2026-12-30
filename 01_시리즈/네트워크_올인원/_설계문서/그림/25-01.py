"""25-01 컨테이너 네트워크의 원리. 값은 _examples/25-01에서 2026-12-25에 본 것이에요(Docker 29.10.2)."""
from netfig import Net

f = Net("25-01", "대표", "두 컨테이너를 다시 켠 뒤의 주소", 0, "처음에는 db가 172.17.0.2, web이 172.17.0.3이었는데, 둘을 끄고 web부터 켰더니 주소가 서로 바뀌었어요")
f.grid(82, [("처음", [("db", "main"), ("web", "plan")]), ("다시 켠 뒤", [("web", "plan"), ("db", "main")])], ["172.17.0.2", "172.17.0.3"], 130, 566, h=46, size=18)
f.done()

f = Net("25-01", "만든_것", "docker run web이 서버에 더한 것", 0, "서버의 스위치 docker0(172.17.0.1)에 veth 선 하나로 이어진 새 네트워크 공간이 생기고, 그 안에 eth0(172.17.0.3)과 lo가 있어요")
f.panel(24, 62, 300, 124, "원래 있던 서버", "rest"); f.box(44, 106, 112, 60, "eth0", sub="198.51.100.20", tone="shared", size=16); f.box(192, 106, 112, 60, "docker0", sub="172.17.0.1", tone="plan", size=16)
f.line(156, 136, 192, 136, "rest", width=3)
f.panel(430, 62, 266, 124, "새로 생긴 공간", "main"); f.box(450, 106, 108, 60, "eth0", sub="172.17.0.3", tone="main", size=16); f.box(570, 106, 106, 60, "lo", sub="127.0.0.1", tone="main", size=16)
f.line(304, 136, 450, 136, "main", width=4); f.text(377, 126, "veth", 15, "main", True, "middle")
f.done()

f = Net("25-01", "겹침", "회사 서버 172.18.5.5로 가는 길", 0, "네트워크를 만들기 전에는 서버의 eth0으로 나가 닿고, 172.18.0.0/16 네트워크를 만든 뒤에는 서버 안의 스위치로 가서 못 닿아요")
for y, who, mid, end, tone in [(74, "만들기 전", "eth0으로 나감", "닿아요", "good"), (136, "새 네트워크 뒤", "서버 안의 스위치", "못 닿아요", "bad")]:
    f.box(24, y, 190, 44, who, tone="rest", size=16); f.arrow(214, y + 22, 262, y + 22, tone="rest")
    f.box(262, y, 210, 44, mid, tone=tone, size=16); f.arrow(472, y + 22, 522, y + 22, tone=tone); f.text(536, y + 28, end, 16, tone, True)
f.done()
