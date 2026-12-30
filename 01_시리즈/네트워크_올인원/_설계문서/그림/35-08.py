"""35-08 혼동하기 쉬운 개념"""
from netfig import Net

f = Net("35-08", "대표", "물음 하나면 둘이 갈려요", 0, "흐름 제어는 받는 쪽을, 혼잡 제어는 길을 지켜요. 인증은 누구인지, 인가는 해도 되는지예요")
f.grid(58, [
    ("누구를 지키나", [("흐름 제어: 받는 쪽", "main"), ("혼잡 제어: 길", "shared")]),
    ("누가 닫아야 하나", [("TIME_WAIT: 다 닫힘", "main"), ("CLOSE_WAIT: 우리 앱", "shared")]),
    ("무엇을 확인하나", [("인증: 누구인지", "main"), ("인가: 해도 되는지", "shared")]),
    ("연결이 몇 개인가", [("NAT: 하나", "main"), ("프록시: 둘", "shared")]),
], heads=("", ""), x=180, w=516, h=40, size=15)
f.done()

f = Net("35-08", "어디까지", "어디까지 됐다는 말인가요", 0, "TCP의 ACK는 상대 커널까지, HTTP의 200은 앱까지, 승인 기록은 결제까지 됐다는 말이에요")
f.bars(76, [("TCP의 ACK", 1, "커널이 받음", "main"), ("HTTP 200", 2, "앱이 답함", "shared"), ("승인 기록", 3, "돈이 나감", "good")], 3, 140, 420, 38, 14)
f.done()

f = Net("35-08", "상자", "큰 상자부터 차례로 들어 있어요", 0, "서버 한 대 안에 Pod이, Pod 안에 컨테이너가, 컨테이너 안에 프로세스가 있고 localhost는 Pod 안이에요")
f.panel(24, 64, 672, 212, "EC2 인스턴스  =  쿠버네티스의 노드", "main")
for x, cs in ((44, (("앱 컨테이너", "java"), ("프록시 컨테이너", "envoy"))), (478, (("DB 컨테이너", "mysqld"),))):
    w = 414 if len(cs) == 2 else 198
    f.panel(x, 100, w, 160, "Pod  ·  localhost는 여기까지", "good") if len(cs) == 2 else f.panel(x, 100, w, 160, "Pod", "good")
    for i, (c, pr) in enumerate(cs): f.panel(x + 14 + i * 196, 138, 182 if len(cs) == 2 else 170, 106, c, "plan"); f.box(x + 34 + i * 196, 182, 130, 42, pr, tone="rest", size=15)
f.done()

f = Net("35-08", "연결_수", "NAT은 고쳐 쓰고, 프록시는 새로 맺어요", 0, "NAT을 지나는 연결은 하나이고, 프록시는 손님 쪽과 서버 쪽에 연결이 하나씩이에요")
for y, name, tone, two in ((80, "NAT", "main", False), (160, "프록시", "shared", True)):
    f.box(24, y, 100, 52, "손님", tone="plain", size=16); f.box(300, y, 120, 52, name, tone=tone, size=17); f.box(596, y, 100, 52, "서버", tone="plain", size=16)
    f.arrow(126, y + 26, 296, y + 26, tone=tone); f.arrow(424, y + 26, 592, y + 26, tone=tone)
    if two: f.text(210, y + 16, "연결 하나", 14, tone, True, "middle"); f.text(508, y + 16, "또 하나", 14, tone, True, "middle")
    else: f.text(210, y + 16, "연결 하나", 14, tone, True, "middle"); f.text(508, y + 16, "같은 연결", 14, tone, True, "middle")
f.done()

f = Net("35-08", "시간_초과", "기다림을 끝내는 시계가 달라요", 0, "풀에서 연결을 얻는 시간, 연결을 맺는 시간, 답을 기다리는 시간은 저마다 한도가 있어요")
f.spans(76, [("풀", [(0, 20, "빌리기", "plan")]), ("연결", [(20, 40, "맺기", "main")]), ("읽기", [(40, 100, "답 기다리기", "shared")])], 100, 90, 420, 34, 10, (), "")
for y, t, tone in ((98, "아직 안 보냄", "good"), (142, "아직 안 보냄", "good"), (186, "처리됐을 수도", "bad")): f.text(530, y, t, 15, tone, True)
f.done()
