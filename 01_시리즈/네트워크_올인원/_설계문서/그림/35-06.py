"""35-06 AWS와 Kubernetes 비교표"""
from netfig import Net

f = Net("35-06", "대표", "같은 일을 두 곳에서 해요", 0, "주소, 이름, 나누기, 막기, 늘리기를 AWS는 서버까지, 쿠버네티스는 Pod까지 맡아요")
f.grid(76, [
    ("주소 주기", [("VPC, 서브넷", "main"), ("CNI", "plan")]),
    ("이름 찾기", [("Route 53", "main"), ("CoreDNS", "plan")]),
    ("연결 나누기", [("NLB", "main"), ("Service", "plan")]),
    ("요청 나누기", [("ALB", "main"), ("Ingress, Gateway", "plan")]),
    ("막기", [("보안 그룹", "main"), ("NetworkPolicy", "plan")]),
    ("건강 확인", [("대상 그룹", "main"), ("readiness", "plan")]),
    ("늘리기", [("Auto Scaling", "main"), ("HPA", "plan")]),
], heads=("AWS: 서버까지", "쿠버네티스: Pod까지"), x=150, w=546, h=34, size=15)
f.done()

f = Net("35-06", "겹침", "쿠버네티스는 AWS의 서버 안에 있어요", 0, "VPC 안에 서브넷, 그 안에 노드, 그 안에 Pod이 있어요. 보안 그룹은 카드 앞, NetworkPolicy는 Pod 앞이에요")
f.panel(150, 66, 546, 214, "VPC", "main"); f.panel(320, 102, 352, 160, "노드(EC2)  ·  보안 그룹", "shared"); f.panel(344, 140, 304, 104, "NetworkPolicy", "plan")
f.box(366, 178, 120, 48, "Pod", tone="plan", size=16); f.box(506, 178, 120, 48, "Pod", tone="plan", size=16)
f.box(24, 178, 84, 48, "손님", tone="plain", size=16); f.box(174, 178, 110, 48, "ALB", tone="main", size=16)
f.arrow(110, 202, 170, 202, tone="main"); f.arrow(286, 202, 362, 202, tone="main")
f.done()

f = Net("35-06", "나가는_문", "누가 먼저 걸 수 있나요", 0, "인터넷 게이트웨이는 양쪽 다, NAT Gateway는 안에서만, 엔드포인트는 안에서 AWS 서비스로만 걸어요")
for y, name, to, tone, both in ((80, "인터넷 게이트웨이", "인터넷", "main", True), (150, "NAT Gateway", "인터넷", "shared", False), (220, "VPC 엔드포인트", "S3, AWS 서비스", "good", False)):
    f.box(24, y, 120, 48, "내 서버", tone="plain", size=15); f.box(258, y, 180, 48, name, tone=tone, size=16); f.box(540, y, 156, 48, to, tone="plain", size=15)
    f.arrow(146, y + (16 if both else 24), 254, y + (16 if both else 24), tone=tone); f.arrow(440, y + (16 if both else 24), 536, y + (16 if both else 24), tone=tone)
    if both: f.arrow(254, y + 34, 146, y + 34, tone=tone); f.arrow(536, y + 34, 440, y + 34, tone=tone)
f.done()

f = Net("35-06", "서비스_종류", "큰 종류가 작은 종류를 품어요", 0, "LoadBalancer는 NodePort를, NodePort는 ClusterIP를 함께 만들어요")
f.panel(24, 66, 672, 196, "LoadBalancer: 바깥의 로드밸런서까지", "good"); f.panel(150, 104, 526, 142, "NodePort: 모든 노드의 30000번대 문까지", "shared")
f.box(290, 148, 366, 76, "ClusterIP", sub="클러스터 안의 안 바뀌는 주소", tone="plan", size=17)
f.done()

f = Net("35-06", "잇기", "넓게 이을수록 많이 열려요", 0, "PrivateLink는 서비스 하나, Peering은 두 VPC, Transit Gateway는 붙은 VPC 모두를 이어요")
for x, name, sub, tone, n in ((24, "PrivateLink", "서비스 하나", "good", 1), (256, "Peering", "VPC 둘", "shared", 2), (488, "Transit Gateway", "붙은 VPC 모두", "main", 4)):
    f.panel(x, 66, 208, 152, name, tone)
    if n == 1: f.box(x + 20, 112, 68, 44, "VPC", tone="plain", size=15); f.arrow(x + 90, 134, x + 128, 134, tone=tone); f.box(x + 132, 112, 60, 44, "API", tone=tone, size=15)
    if n == 2: f.box(x + 16, 112, 68, 44, "VPC", tone=tone, size=15); f.line(x + 86, 134, x + 122, 134, tone=tone); f.box(x + 124, 112, 68, 44, "VPC", tone=tone, size=15)
    if n == 4:
        f.box(x + 72, 118, 64, 32, "TGW", tone=tone, size=14)
        for cx, cy in ((x + 12, 100), (x + 148, 100), (x + 12, 140), (x + 148, 140)): f.box(cx, cy, 48, 28, "VPC", tone="plain", size=13); f.line(cx + (50 if cx == x + 12 else -2), cy + 14, x + (70 if cx == x + 12 else 138), 134, tone=tone)
    f.text(x + 104, 200, sub, 15, tone, True, "middle")
f.done()
