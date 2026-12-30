"""06-02 최장 접두사 일치. 고른 경로는 RouteTable.java와 ip route get의 결과예요."""
from netfig import Net


def lengths(f, y, rows, x=180, w=400, h=36, gap=10):          # 접두사 길이에 비례하는 막대. 32비트가 가득 찬 길이예요
    for name, n, who, tone, hit in rows:
        f.text(24, y + h / 2 + 6, name, 15, tone if hit else "rest", True, "start", True)
        if hit:
            f.box(x, y, max(w * n / 32, 5), h, "" if n < 6 else f"{n}비트", tone=tone, size=15)
            f.text(x + max(w * n / 32, 5) + 10, y + h / 2 + 6, who, 15, tone, True)
        else: f.empty(x, y, w * n / 32, h, "안 맞음")
        y += h + gap
    return y


f = Net("06-02", "대표", "172.18.5.20으로 갈 길이 둘", 0, "VPN 경로 172.16.0.0/12는 앞 12비트, Docker 경로 172.18.0.0/16은 앞 16비트가 맞아요. 더 긴 Docker 쪽이 이겨서 사내 서버로 못 가요")
lengths(f, 76, [("172.16.0.0/12", 12, "VPN", "rest", True), ("172.18.0.0/16", 16, "내 Docker가 이김", "bad", True)], h=46, w=480)
f.done()

f = Net("06-02", "고르기", "10.20.30.7에 맞는 앞자리의 길이", 0, "/0, /8, /16 peering, /24 vpn이 맞고 10.0.0.0/16은 안 맞아요. 가장 긴 /24 vpn을 골라요")
lengths(f, 74, [("0.0.0.0/0", 0, "nat-gateway", "rest", True), ("10.0.0.0/8", 8, "transit-gateway", "rest", True), ("10.0.0.0/16", 16, "local", "rest", False), ("10.20.0.0/16", 16, "peering", "rest", True), ("10.20.30.0/24", 24, "vpn", "good", True)])
f.done()

f = Net("06-02", "비트", "셋째 옥텟을 비트로 견주기", 0, "31은 00011111이에요. 16은 00010000이라 앞 4비트가 같아 /20에 맞고, 30은 00011110이라 여덟째 비트가 달라 /24에 안 맞아요")
for y, name, value, n, word, tone in ((76, "10.20.31.7", 31, 0, "목적지", "plain"), (134, "10.20.16.0/20", 16, 4, "맞음", "good"), (192, "10.20.30.0/24", 30, 8, "안 맞음", "bad")):
    f.text(24, y + 26, name, 15, "plain", True, "start", True)
    for j, b in enumerate(f"{value:08b}"):
        same = b == f"{31:08b}"[j]
        f.box(200 + j * 42, y, 38, 40, b, tone="rest" if n == 0 else ("good" if same else "bad") if j < n else "plain", size=17)
    f.text(556, y + 26, word, 17, tone, True)
f.done()

f = Net("06-02", "덮기", "기본 경로는 그대로, 위에 두 줄", 0, "0.0.0.0/1과 128.0.0.0/1 두 줄이 VPN으로 가고, 그 아래 기본 경로는 남아 있지만 쓰이지 않아요")
f.box(24, 72, 333, 50, "0.0.0.0/1", "VPN", tone="good", size=16, code=True); f.box(363, 72, 333, 50, "128.0.0.0/1", "VPN", tone="good", size=16, code=True)
f.box(24, 130, 672, 50, "0.0.0.0/0", "공유기 (남아 있지만 안 쓰임)", tone="rest", size=16, code=True)
f.text(24, 206, "0.0.0.0", 14, "rest", True); f.text(360, 206, "128.0.0.0", 14, "rest", True, "middle"); f.text(696, 206, "255.255.255.255", 14, "rest", True, "end")
f.done()

f = Net("06-02", "나무", "10.20.30.7을 찾아 내려가기", 0, "뿌리 /0 nat-gateway에서 10의 /8 transit-gateway, 20의 /16 peering, 30의 /24 vpn까지 내려가요. 0으로 가는 가지 /16 local은 지나지 않아요")
f.box(24, 76, 140, 54, "/0", "nat-gateway", tone="main", size=17); f.box(212, 76, 146, 54, "/8", "transit-gateway", tone="main", size=17)
f.box(406, 76, 126, 54, "/16", "peering", tone="main", size=17); f.box(580, 76, 116, 54, "/24", "vpn", tone="good", size=17)
f.arrow(168, 103, 208, 103, "10", tone="main"); f.arrow(362, 103, 402, 103, "20", tone="main"); f.arrow(536, 103, 576, 103, "30", tone="good")
f.box(406, 162, 126, 54, "/16", "local", tone="rest", size=17); f.arrow(330, 134, 402, 184, "", tone="rest"); f.text(352, 178, "0", 15, "rest", True)
f.done()

f = Net("06-02", "왕복", "가는 길과 오는 길을 각자 찾아요", 0, "앱 서버 10.0.10.21에서 VPC 라우터, 협력사 라우터를 거쳐 협력사 서버 10.20.30.7로 가고, 응답은 협력사 라우터의 10.0.0.0/16 경로로 돌아와요")
xs = (24, 208, 392, 576)
for x, n, s, t in zip(xs, ("앱 서버", "VPC 라우터", "협력사 라우터", "협력사 서버"), ("10.0.10.21", "표를 찾음", "표를 찾음", "10.20.30.7"), ("main", "shared", "shared", "good")): f.box(x, 98, 120, 66, n, s, tone=t, size=15)
for i, (go, back) in enumerate((("/0", ""), ("/24", "/16"), ("/24", ""))):
    a, b = xs[i] + 124, xs[i + 1] - 4
    f.arrow(a, 118, b, 118, "", tone="main"); f.arrow(b, 146, a, 146, "", tone="good")
f.text(174, 92, "/0", 16, "main", True, "middle"); f.text(358, 92, "/24", 16, "main", True, "middle"); f.text(358, 190, "/16", 16, "good", True, "middle")
f.text(24, 88, "요청", 15, "main", True); f.text(696, 190, "응답", 15, "good", True, "end")
f.done()
