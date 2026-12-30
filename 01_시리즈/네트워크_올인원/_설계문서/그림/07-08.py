"""07-08 클라우드 NAT와 포트 고갈. 필요한 포트는 _examples/07-08/NatPorts.java의 계산, 포트 10개는 _examples/07-02 실습에서 본 값이에요."""
from netfig import Net

f = Net("07-08", "대표", "문 앞에서 버려졌어요", 0, "이어진 연결은 NAT를 지나 결제사로 가고, 새 연결은 남은 포트가 없어 NAT에서 버려져요")
f.box(24, 80, 150, 50, "이어진 연결", tone="good", size=16); f.box(24, 150, 150, 50, "새 연결", tone="bad", size=16)
f.panel(270, 66, 180, 148, "NAT", "shared"); f.text(360, 140, "55,000개", 20, "shared", True, "middle"); f.text(360, 166, "포트를 모두 씀", 15, "plain", True, "middle")
f.arrow(178, 105, 266, 105, "", tone="good"); f.arrow(454, 105, 552, 105, "", tone="good"); f.box(556, 80, 140, 50, "결제사", tone="main", size=17); f.arrow(178, 175, 266, 175, "", tone="bad"); f.empty(556, 150, 140, 50, "도착 안 함")
f.done()

f = Net("07-08", "목적지", "포트는 목적지마다 따로 세요", 0, "공인 IP 하나에서 결제사로 55000개를 다 써도 문자 발송사로는 다시 55000개를 쓸 수 있어요")
f.box(24, 104, 160, 64, "공인 IP 하나", tone="shared", size=17)
f.box(420, 74, 276, 54, "결제사", "55,000개까지 (꽉 참)", tone="bad", size=16); f.box(420, 146, 276, 54, "문자 발송사", "또 55,000개까지", tone="good", size=16)
f.arrow(188, 126, 416, 101, "", tone="bad"); f.arrow(188, 146, 416, 173, "", tone="good")
f.done()

f = Net("07-08", "필요", "동시에 필요한 포트", 0, "평소 30100개, 행사 때 90300개, 상대가 느려지면 97500개, 커넥션 풀은 2000개이고 한계는 55000개예요")
f.bars(92, [("평소", 30100, "30,100", "main"), ("행사로 세 배", 90300, "90,300", "bad"), ("상대가 느려짐", 97500, "97,500", "bad"), ("커넥션 풀", 2000, "2,000", "good")], most=100000, x=150, w=460, h=32, gap=12)
f.line(403, 80, 403, 266, "plain", True, 2); f.text(403, 74, "IP 하나의 한계 55,000", 14, "plain", True, "middle")
f.done()

f = Net("07-08", "두_번", "나가는 길의 출발지 주소", 0, "앱의 10.0.10.21이 NAT Gateway에서 10.0.0.25로, 인터넷 게이트웨이에서 Elastic IP로 바뀌어요")
f.box(24, 82, 150, 62, "앱", "10.0.10.21", tone="main", size=17); f.box(275, 82, 170, 62, "NAT Gateway", "10.0.0.25", tone="shared", size=17); f.box(546, 82, 150, 62, "인터넷", "203.0.113.50", tone="good", size=17)
f.arrow(178, 113, 271, 113, "", tone="rest"); f.arrow(449, 113, 542, 113, "", tone="rest"); f.text(224, 102, "여럿을 하나로", 14, "plain", True, "middle"); f.text(495, 102, "1:1", 15, "plain", True, "middle"); f.text(495, 136, "게이트웨이", 14, "rest", True, "middle")
f.done()

f = Net("07-08", "악순환", "재시도가 더 모자라게 해요", 0, "포트가 없으면 SYN이 버려지고 타임아웃이 나고 재시도가 새 연결을 늘려 포트가 더 모자라요")
for i, (n, t) in enumerate((("포트 없음", "bad"), ("SYN 버림", "bad"), ("타임아웃", "shared"), ("재시도", "shared"))):
    f.box(24 + i * 176, 80, 144, 54, n, tone=t, size=17)
    if i: f.arrow(24 + i * 176 - 30, 107, 24 + i * 176 - 2, 107, "", tone="rest")
f.line(624, 138, 624, 176, "bad", False, 2); f.line(624, 176, 96, 176, "bad", False, 2); f.arrow(96, 176, 96, 138, "", tone="bad"); f.text(360, 166, "새 연결이 더 늘어남", 15, "bad", True, "middle")
f.done()

f = Net("07-08", "열_개", "같은 번호를 다른 목적지에 또 써요", 0, "web으로는 5000부터 5009까지 모두 쓰고 web2로는 5001과 5002를 빼고 8개를 써요")
f.grid(80, [("web으로", [(str(i), "bad") for i in range(5000, 5010)]), ("web2로", [("", "plain") if i in (5001, 5002) else (str(i), "good") for i in range(5000, 5010)])], heads=("",) * 10, x=100, w=590, h=42, size=14)
f.done()
