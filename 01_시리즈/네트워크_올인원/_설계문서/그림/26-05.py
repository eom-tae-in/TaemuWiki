"""26-05 Service의 종류. 값은 _examples/26-05에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("26-05", "대표", "새 버전을 배포하기 전과 뒤", 0, "Pod 셋의 주소는 모두 바뀌지만 서비스 bikes의 주소는 그대로예요")
for x, name, pods, tone in [(24, "전", ["10.42.0.4", "10.42.1.2", "10.42.1.3"], "rest"), (372, "후", ["10.42.0.5", "10.42.0.6", "10.42.1.4"], "good")]:
    f.text(x, 82, name, 16, "plain", True)
    f.box(x, 144, 140, 56, "bikes", sub="10.43.103.21", tone="main")
    for i, p in enumerate(pods):
        f.arrow(x + 140, 172, x + 190, 116 + i * 56, tone=tone); f.box(x + 190, 94 + i * 56, 134, 44, p, tone=tone, size=15)
f.done()

f = Net("26-05", "포함", "넓은 종류가 좁은 종류를 품어요", 0, "LoadBalancer 안에 NodePort가 있고 그 안에 ClusterIP가 있어요")
f.panel(24, 62, 672, 214, "LoadBalancer", "good"); f.text(680, 86, "인터넷에서", 14, "good", True, "end")
f.panel(56, 104, 608, 158, "NodePort 30145", "shared"); f.text(648, 128, "노드에 닿는 곳에서", 14, "shared", True, "end")
f.panel(88, 146, 544, 102, "ClusterIP 10.43.105.47", "main"); f.text(616, 170, "클러스터 안에서", 14, "main", True, "end")
for i in range(3): f.box(112 + i * 168, 186, 158, 44, "Pod", tone="rest", size=15)
f.done()

f = Net("26-05", "연결", "서른 번 불러서 답한 Pod", 0, "매번 새 연결이면 셋이 나눠 답하고, 연결 하나를 계속 쓰면 한 Pod이 모두 답해요")
f.fields(66, [[("10", 10, "", "main"), ("15", 15, "", "good"), ("5", 5, "", "plan")]], x=190, w=500, bits=30, h=42, ruler=False)
f.fields(124, [[("30", 30, "", "plan")]], x=190, w=500, bits=30, h=42, ruler=False)
f.text(24, 92, "매번 새 연결", 15, "plain", True); f.text(24, 150, "연결 하나로", 15, "plain", True)
f.done()

f = Net("26-05", "DNS_답", "이름을 물으면 돌아오는 답", 0, "보통 서비스는 서비스 주소 하나, Headless는 Pod 주소 셋, ExternalName은 다른 이름이에요")
y = 64
for name, sub, ans, tone in [("bikes", "ClusterIP", ["10.43.103.21"], "main"), ("bikes-each", "Headless", ["10.42.0.4", "10.42.1.2", "10.42.1.3"], "good"), ("partner", "ExternalName", ["api.partner.example"], "shared")]:
    f.box(24, y, 150, 50, name, sub=sub, tone="rest"); f.arrow(174, y + 25, 222, y + 25, tone="rest")
    w = 150 if len(ans) > 1 else 200
    for i, a in enumerate(ans): f.box(222 + i * (w + 10), y, w, 50, a, tone=tone, size=15)
    y += 64
f.done()

f = Net("26-05", "두_거절", "같은 Connection refused, 다른 자리", 0, "이름표가 틀리면 노드가 거절하고, 포트가 틀리면 Pod이 거절해요")
y = 66
for name, end in [("이름표가 틀림", 1), ("포트가 틀림", 2)]:
    f.text(24, y + 28, name, 15, "plain", True)
    f.box(170, y, 110, 46, "정산", tone="main", size=15); f.arrow(280, y + 23, 340, y + 23, tone="rest")
    f.box(340, y, 130, 46, "노드가 거절" if end == 1 else "노드", tone="bad" if end == 1 else "rest", size=15)
    if end == 2: f.arrow(470, y + 23, 530, y + 23, tone="rest"); f.box(530, y, 130, 46, "Pod이 거절", tone="bad", size=15)
    y += 64
f.done()
