"""07-03 연결 추적과 타임아웃. 시간 값은 커널과 AWS 문서의 기본값이고, 상태의 흐름은 _examples/07-02 실습에서 conntrack -E로 본 거예요."""
from netfig import Net

f = Net("07-03", "대표", "가운데의 기록만 사라졌어요", 0, "앱과 DB는 연결됐다고 믿지만 가운데 NAT 장비의 기록은 지워졌어요")
f.box(24, 80, 160, 60, "앱", "연결됨", tone="main", size=18); f.box(536, 80, 160, 60, "DB", "연결됨", tone="main", size=18); f.empty(280, 80, 160, 60, "기록 없음"); f.text(360, 166, "NAT 장비", 16, "bad", True, "middle")
f.arrow(188, 110, 276, 110, "", tone="bad"); f.line(444, 110, 532, 110, "rest", True); f.text(232, 98, "새 요청", 15, "bad", True, "middle")
f.done()

f = Net("07-03", "가득", "표가 가득 찼을 때", 0, "이미 표에 있는 연결은 지나가고 새 연결의 첫 패킷은 버려져요")
f.panel(280, 66, 170, 160, "연결 추적 표", "shared")
for i in range(4): f.box(296, 100 + i * 29, 138, 24, ("A", "B", "C", "D")[i], tone="shared", size=14)
f.box(24, 84, 150, 48, "이어진 연결 A", tone="good", size=16); f.arrow(178, 108, 276, 108, "", tone="good"); f.arrow(454, 108, 552, 108, "", tone="good"); f.box(556, 84, 140, 48, "통과", tone="good", size=17)
f.box(24, 166, 150, 48, "새 연결 E", tone="bad", size=16); f.arrow(178, 190, 276, 190, "", tone="bad"); f.empty(556, 166, 140, 48, "버림")
f.done()

f = Net("07-03", "안쪽", "표에 넣는 것은 맨 끝이에요", 0, "표에 있는 패킷은 상태와 시간을 갱신하고 주소를 바꿔요. 없는 패킷은 새 기록을 만들고 규칙을 지난 뒤에 표에 넣어요")
f.box(24, 112, 120, 56, "표에서 찾기", tone="main", size=16)
f.box(236, 72, 200, 48, "시간 갱신, 주소 바꿈", tone="good", size=15); f.arrow(148, 128, 232, 98, "", tone="good"); f.text(176, 100, "있음", 15, "good", True, "middle")
f.box(236, 162, 120, 48, "새 기록", tone="shared", size=16); f.arrow(148, 154, 232, 184, "", tone="shared"); f.text(176, 192, "없음", 15, "shared", True, "middle")
f.box(406, 162, 120, 48, "규칙 확인", tone="rest", size=16); f.arrow(360, 186, 402, 186, "", tone="rest"); f.box(576, 162, 120, 48, "표에 넣음", tone="good", size=16); f.arrow(530, 186, 572, 186, "", tone="good")
f.arrow(466, 214, 466, 240, "", tone="bad"); f.empty(406, 244, 120, 40, "기록도 버림")
f.done()

f = Net("07-03", "일생", "HTTP 요청 하나의 기록", 0, "SYN_SENT 120초, SYN_RECV 60초, ESTABLISHED 432000초, FIN_WAIT 120초, LAST_ACK 30초, TIME_WAIT 120초")
f.grid(76, [("SYN 보냄", [("SYN_SENT", "main"), ("120", "main")]), ("SYN-ACK 옴", [("SYN_RECV", "main"), ("60", "main")]), ("연결됨", [("ESTABLISHED", "good"), ("432000 (5일)", "good")]), ("한쪽이 끝냄", [("FIN_WAIT", "rest"), ("120", "rest")]), ("다른 쪽도", [("LAST_ACK", "rest"), ("30", "rest")]), ("끝남", [("TIME_WAIT", "rest"), ("120", "rest")])], heads=("공유기가 적은 상태", "남은 초"), x=130, w=530, h=34, size=15)
f.done()

f = Net("07-03", "서버먼저", "서버가 먼저 말하면", 0, "서버의 알림이 공유기에서 막혀 서버는 RST를 받고, PC는 아무것도 모른 채 연결됐다고 믿어요")
f.box(24, 84, 150, 64, "PC", "ESTAB (모름)", tone="main", size=18); f.empty(290, 84, 140, 64, "기록 없음"); f.box(546, 84, 150, 64, "서버", "끊긴 것을 앎", tone="shared", size=18)
f.arrow(542, 104, 434, 104, "", tone="shared"); f.text(488, 92, "알림", 16, "shared", True, "middle"); f.arrow(434, 130, 542, 130, "", tone="bad"); f.text(488, 156, "RST", 16, "bad", True, "middle"); f.line(178, 116, 286, 116, "rest", True); f.text(360, 174, "공유기", 16, "bad", True, "middle")
f.done()

f = Net("07-03", "간격", "350초마다 지우는 장비 앞에서", 0, "120초마다 확인하면 기록이 계속 살아 있지만, 쉬기만 하면 350초에 지워지고 기본값 7200초의 확인은 너무 늦어요")
f.spans(84, [("120초마다", [(0, 120, "", "good"), (120, 240, "", "good"), (240, 360, "", "good"), (360, 480, "", "good"), (480, 600, "", "good")]), ("쉬기만", [(0, 350, "기록 있음", "main"), (350, 600, "지워짐", "bad")])], end=600, x=110, w=570, h=40, gap=14, ticks=(0, 120, 240, 350, 480, 600), unit="초")
f.done()
