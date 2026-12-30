"""04-12 구간마다 바뀌는 MAC 주소. 값은 15절 실습에서 잡은 것이에요."""
from netfig import Net

f = Net("04-12", "대표", "IP는 끝까지, MAC은 구간마다", 0, "pc에서 server까지 IP는 그대로이고, MAC은 pc와 라우터 사이, 라우터와 server 사이에서 달라요")
for x, n, t in ((90, "pc", "main"), (342, "라우터", "plain"), (594, "server", "good")): f.box(x, 72, 102, 50, n, tone=t, size=17)
f.line(194, 97, 340, 97, "rest", False); f.line(446, 97, 592, 97, "rest", False)
f.text(24, 168, "IP", 16, "plain", True); f.box(90, 142, 606, 42, "pc → server", tone="good", size=16)
f.text(24, 224, "MAC", 16, "plain", True); f.box(90, 198, 300, 42, "pc → 라우터", tone="shared", size=16); f.box(396, 198, 300, 42, "라우터 → server", tone="plan", size=16)
f.done()

f = Net("04-12", "두주소", "pc가 server에게 보내는 프레임", 0, "목적지 MAC은 라우터를, 목적지 IP는 server를 가리켜요")
f.box(24, 88, 220, 70, "목적지 MAC", "라우터의 :01", tone="shared", size=17); f.box(250, 88, 220, 70, "목적지 IP", "172.28.22.20", tone="good", size=17); f.box(476, 88, 220, 70, "데이터", tone="rest", size=17)
f.arrow(134, 160, 134, 206, tone="shared"); f.box(54, 208, 160, 46, "라우터", tone="shared", size=16); f.arrow(360, 160, 360, 206, tone="good"); f.box(280, 208, 160, 46, "server", tone="good", size=16)
f.done()

f = Net("04-12", "구성", "라우터는 두 네트워크에 발을 걸쳐요", 0, "집 쪽 172.28.21.0/24에 pc와 phone, 서버 쪽 172.28.22.0/24에 server가 있고 라우터는 MAC이 두 개예요")
f.panel(24, 66, 300, 176, "172.28.21.0/24", "main"); f.panel(396, 66, 300, 176, "172.28.22.0/24", "good")
f.box(44, 102, 130, 54, "pc", ".10  MAC :10", tone="main", size=16); f.box(44, 172, 130, 54, "phone", ".11  MAC :11", tone="main", size=16); f.box(546, 136, 130, 54, "server", ".20  MAC :20", tone="good", size=16)
f.box(256, 120, 208, 88, "라우터", tone="plain", size=17); f.text(268, 194, ":01", 15, "main", True); f.text(452, 194, ":02", 15, "good", True, "end")
f.line(176, 129, 254, 150, "main", False); f.line(176, 199, 254, 178, "main", False); f.line(466, 163, 544, 163, "good", False)
f.done()

f = Net("04-12", "양쪽", "라우터를 지나기 전과 후", 0, "MAC은 :10에서 :01이 :02에서 :20으로, TTL은 64가 63으로 바뀌고 IP와 id는 그대로예요")
f.match(86, [("MAC", ":10 → :01", ":02 → :20", "shared"), ("TTL", "64", "63", "shared"), ("IP", ".21.10 → .22.20", ".21.10 → .22.20", "good"), ("id", "21114", "21114", "good")], heads=("칸", "집 쪽", "서버 쪽"), widths=(130, 245, 245), mono=False)
f.done()
