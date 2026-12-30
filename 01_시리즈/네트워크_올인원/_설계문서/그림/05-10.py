"""05-10 라우터와 기본 게이트웨이. 오류와 시간은 _examples/05-01을 망가뜨린 실습의 결과예요."""
from netfig import Net

f = Net("05-10", "대표", "밖으로 가는 문은 하나예요", 0, "PC는 같은 네트워크의 서버에는 직접 가고, 인터넷은 기본 게이트웨이를 거쳐야 가요")
f.panel(24, 66, 420, 172, "우리 네트워크 192.168.0.0/24", "main")
f.box(44, 128, 110, 62, "PC", ".10", tone="main", size=17); f.box(290, 98, 134, 50, "사무실 서버", tone="good", size=15); f.box(290, 172, 134, 52, "게이트웨이", ".1", tone="shared", size=15)
f.arrow(158, 146, 286, 124, "", tone="good"); f.arrow(158, 172, 286, 196, "", tone="shared")
f.box(572, 172, 124, 52, "인터넷", tone="rest", size=17); f.arrow(428, 198, 568, 198, "", tone="shared")
f.done()

f = Net("05-10", "증상", "고장마다 메시지와 시간이 달라요", 0, "게이트웨이가 없으면 바로 Network is unreachable, 주소가 틀리면 3초 뒤 No route to host, 전달을 안 하거나 돌아오는 길이 없으면 시간 초과예요")
f.match(76, [("게이트웨이가 없음", "Network is unreachable", "바로", "bad"), ("주소가 틀림", "No route to host", "3초", "shared"), ("전달하지 않음", "timed out", "끝까지", "rest"), ("돌아올 길이 없음", "timed out", "끝까지", "rest")], heads=("무엇이 틀렸나", "메시지", "걸린 시간"), widths=(200, 290, 130), mono=False)
f.done()

f = Net("05-10", "이어받기", "r1이 멈추면 r2가 이어받아요", 0, "r1이 2초에 멈추면 r2는 3.6초를 기다린 뒤 5.6초에 Active가 돼요")
f.spans(76, [("r1", [(0, 2, "Active", "good"), (2, 8, "멈춤", "wait")]), ("r2", [(0, 2, "Backup", "rest"), (2, 5.61, "3.6초 기다림", "shared"), (5.61, 8, "Active", "good")])], end=8, x=70, w=620, h=46, gap=12, ticks=[0, 2, 4, 6, 8], unit="초")
f.done()

f = Net("05-10", "평면", "지도를 만드는 곳과 넘기는 곳", 0, "제어 평면이 지도를 만들어 내려보내고 데이터 평면이 그 지도로 패킷을 넘겨요")
f.box(190, 66, 340, 54, "제어 평면", "지도를 만든다 (CPU)", tone="plan", size=17); f.arrow(360, 124, 360, 158, "", tone="plan"); f.text(376, 147, "지도", 15, "plan", True)
f.box(190, 162, 340, 54, "데이터 평면", "지도대로 넘긴다 (전용 칩)", tone="main", size=17)
f.arrow(40, 189, 186, 189, "", tone="main"); f.arrow(534, 189, 680, 189, "", tone="main"); f.text(110, 180, "패킷", 15, "main", True, "middle")
f.done()

f = Net("05-10", "전체", "가상 주소 .1 뒤에 라우터 두 대", 0, "PC는 가상 게이트웨이 .1로 보내고 r1이 Active, r2가 Backup이에요. r1이 멈추면 r2가 다른 네트워크로 넘겨요")
f.box(24, 122, 130, 68, "PC .10", "게이트웨이 .1", tone="main", size=17)
f.panel(250, 66, 220, 190, "가상 게이트웨이 .1", "shared")
f.box(270, 102, 180, 58, "r1 .2", "Active", tone="good", size=17); f.box(270, 184, 180, 58, "r2 .3", "Backup", tone="rest", size=17)
f.box(576, 122, 120, 68, "다른", "네트워크", tone="plain", size=17)
f.arrow(158, 156, 246, 156, "", tone="shared"); f.arrow(454, 131, 572, 146, "", tone="good"); f.line(454, 213, 572, 172, "rest", True)
f.arrow(330, 162, 330, 182, "", tone="rest"); f.text(342, 177, "1초마다 알림", 13, "rest")
f.done()
