"""33-06 ZTNA와 SASE. 값은 _examples/33-06(싱가포르에 출장 간 직원, 서울의 회사, 중개소)에서 잰 것이에요"""
from netfig import Net

f = Net("33-06", "대표", "출장 간 mina의 노트북에서 열리는 문", 0, "VPN으로 들어오면 사무실의 여섯 군데가 모두 열리고, 중개소를 거치면 mina의 팀이 쓰는 위키와 코드 저장소만 열려요")
f.text(24, 88, "VPN: 망에 들어와요", 15, "bad", True); f.text(696, 88, "6개", 18, "bad", True, "end")
f.box(24, 100, 90, 92, "mina", "", tone="plain", size=16); f.arrow(114, 146, 180, 146, ""); f.panel(184, 100, 512, 92, "회사 망", "bad")
for i, n in enumerate(("위키", "코드", "급여", "DB", "프린터", "카메라")): f.box(196 + i * 82, 136, 76, 40, n, tone="bad", size=14)
f.text(24, 232, "ZTNA: 앱에 들어와요", 15, "good", True); f.text(696, 232, "2개", 18, "good", True, "end")
f.box(24, 244, 90, 60, "mina", "", tone="plain", size=16); f.arrow(114, 274, 180, 274, ""); f.box(184, 244, 130, 60, "중개소", "누구, 어떤 기기", tone="main", size=16); f.arrow(314, 274, 366, 274, "")
for i, n in enumerate(("위키", "코드")): f.box(370 + i * 84, 254, 76, 40, n, tone="good", size=14)
for i, n in enumerate(("급여", "DB")): f.box(542 + i * 78, 254, 70, 40, n, tone="rest", size=14)
f.done()

f = Net("33-06", "전화", "누가 먼저 거나", 0, "VPN은 회사가 인터넷에 문을 열고 기다려요. ZTNA는 회사 안의 연결기가 중개소로 먼저 걸어 두고, 회사로 들어오는 새 연결은 모두 막아요")
f.text(24, 88, "VPN", 15, "bad", True)
f.box(24, 100, 120, 48, "인터넷의 누구나", tone="plain", size=14); f.arrow(144, 124, 520, 124, "", tone="bad"); f.box(524, 100, 172, 48, "회사", "443이 열려 있음", tone="bad", size=16)
f.text(24, 186, "ZTNA", 15, "good", True)
f.box(24, 198, 120, 48, "직원", tone="plain", size=16); f.arrow(144, 222, 256, 222, "", tone="good"); f.box(260, 198, 130, 48, "중개소", tone="main", size=16); f.arrow(520, 222, 394, 222, "먼저 걸어 둠", tone="good"); f.box(524, 198, 172, 48, "회사", "열린 문 0개", tone="good", size=16)
f.done()

f = Net("33-06", "길", "싱가포르에서 싱가포르의 메일을 여는 시간", 0, "바로 가면 13ms지만 검사가 없고, 서울의 회사를 돌면 314ms, 가까운 중개소를 거치면 23ms예요")
f.bars(78, rows=[("바로(검사 없음)", 13, "13ms", "rest"), ("서울을 돌아서", 314, "314ms", "bad"), ("가까운 중개소", 23, "23ms", "good")], most=314, x=170, w=430, h=32, gap=12)
f.done()

f = Net("33-06", "묶음", "SASE에 든 것", 0, "SASE는 지점과 사람을 잇는 SD-WAN과, 네 가지 검사를 모은 SSE를 한 회사의 엣지에서 함께 빌리는 것이에요")
f.panel(24, 74, 672, 176, "SASE", "plan"); f.box(40, 112, 190, 122, "SD-WAN", "지점의 길 고르기", tone="shared", size=16); f.panel(246, 112, 434, 122, "SSE", "main")
for i, (n, s) in enumerate((("ZTNA", "사내 앱"), ("SWG", "웹 서핑"), ("CASB", "바깥 서비스"), ("FWaaS", "나머지 통신"))): f.box(258 + i * 104, 152, 98, 66, n, s, tone="main", size=15)
f.done()

f = Net("33-06", "멈춤", "중개소 하나가 6초 멈춘 동안", 0, "중개소가 하나면 회사의 위키가 멀쩡해도 못 열어요. 둘이면 도쿄로 돌아가서 열려요. 90ms가 679ms가 됐어요")
f.spans(82, rows=[("중개소 하나", [(0, 4, "90ms", "good"), (4, 10, "못 엶", "bad"), (10, 12, "", "good")]), ("중개소 둘", [(0, 4, "90ms", "good"), (4, 10, "도쿄로, 679ms", "shared"), (10, 12, "", "good")])], end=12, x=130, w=550, h=36, gap=12, ticks=[0, 4, 8, 12], unit="초")
f.done()

f = Net("33-06", "답", "중개소가 mina에게 한 답", 0, "위키는 열리고, 급여는 개발팀이라 403, 출입증이 없으면 401이에요")
f.match(82, rows=[("위키", 'visit wiki "$B"', "200 위키", "good"), ("급여", 'visit pay "$B"', "403 pay에 못 들어가요", "bad"), ("출입증 없이", "visit wiki", "401 누구인지 몰라요", "bad")], heads=["", "명령", "답"], widths=[110, 220, 330])
f.done()
