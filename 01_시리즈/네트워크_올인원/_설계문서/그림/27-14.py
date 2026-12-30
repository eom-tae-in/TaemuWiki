"""27-14 관리형 데이터 서비스의 접속. 값은 _examples/27-14에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-14", "대표", "DB가 사라진 뒤 답이 없던 시간", 0, "6초에 이름의 주소가 새 서버로 바뀌었어요. 프록시는 6.2초, 이름을 5초 기억한 앱은 8.2초, 30초 기억한 앱은 28.2초, 제한 시간이 없는 앱은 38초가 지나도 답이 없었어요")
f.spans(84, [("RDS Proxy", [(0, 6.2, "6.2초", "good")]), ("이름을 5초 기억", [(0, 8.2, "8.2초", "main")]), ("이름을 30초 기억", [(0, 28.2, "28.2초", "shared")]), ("제한 시간 없음", [(0, 38, "38초째 답 없음", "bad")])],
        end=38, x=180, w=500, h=34, gap=12, ticks=[0, 6, 12, 18, 24, 30, 36], unit="초")
f.done()

f = Net("27-14", "이름", "이름이 가리키는 서버", 0, "RDS는 이름 하나가 주 서버를, ElastiCache는 두 이름이 주 노드와 복제본을, MSK는 브로커마다 이름 하나를 가리켜요")
for x, title, tone in ((24, "RDS", "main"), (254, "ElastiCache", "plan"), (484, "MSK", "shared")): f.panel(x, 68, 212, 214, title, tone)
f.box(44, 108, 172, 42, "shop-db", tone="main"); f.box(44, 218, 80, 46, "주 서버", tone="good"); f.box(136, 218, 80, 46, "대기", tone="rest"); f.arrow(84, 152, 84, 216, "", tone="main")
f.box(268, 108, 86, 42, "primary", tone="plan"); f.box(366, 108, 86, 42, "reader", tone="plan")
f.box(268, 218, 60, 46, "주", tone="good"); f.box(334, 218, 58, 46, "복제", tone="rest"); f.box(398, 218, 58, 46, "복제", tone="rest")
f.arrow(298, 152, 298, 216, "", tone="plan"); f.arrow(400, 152, 366, 216, "", tone="plan", dashed=True); f.arrow(418, 152, 426, 216, "", tone="plan", dashed=True)
for x, n in ((504, "b-1"), (594, "b-2")): f.box(x, 108, 82, 42, n, tone="shared"); f.box(x, 218, 82, 46, "브로커", tone="good"); f.arrow(x + 41, 152, x + 41, 216, "", tone="shared")
f.done()

f = Net("27-14", "읽기", "읽기용 이름으로 20번 물으면", 0, "번번이 새로 연결하면 복제본 둘이 10번씩 답했고, 연결 하나를 계속 쓰면 복제본 하나가 20번 모두 답했어요")
f.spans(76, [("번번이 새 연결", [(0, 10, "redis-r1 10번", "main"), (10, 20, "redis-r2 10번", "good")]), ("연결 하나를 계속", [(0, 20, "redis-r1 20번", "main")])], end=20, x=180, w=500, h=40, gap=14, ticks=[], unit="")
f.done()

f = Net("27-14", "주소록", "주소록은 받았는데 절반만 돼요", 0, "stats-1은 b-1에서 주소록을 받지만, b-2가 있는 서브넷으로 가는 길이 없어 b-2에는 연결하지 못해요")
f.panel(24, 68, 190, 190, "stats VPC", "plan"); f.box(48, 138, 142, 52, "stats-1", tone="plan")
f.panel(426, 68, 270, 190, "shop VPC", "main"); f.box(450, 104, 222, 52, "b-1", sub="10.0.20.51", tone="good"); f.box(450, 188, 222, 52, "b-2", sub="10.0.21.51", tone="bad")
f.arrow(194, 154, 446, 130, "주소록, 연결됨", tone="good"); f.arrow(194, 178, 446, 214, "길 없음", tone="bad", dashed=True)
f.done()
