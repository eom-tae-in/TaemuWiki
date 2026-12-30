"""04-07 ARP의 변형과 보안. 시간과 손실은 15절 실습에서 잰 값이에요."""
from netfig import Net

f = Net("04-07", "대표", "알리지 않으면 27초 동안 옛 서버로 보내요", 0, "알림이 없으면 27초 동안 옛 서버로 보내고, 알리면 바로 새 서버로 보내요")
f.spans(80, [("안 알림", [(0, 27, "옛 서버로 보냄", "bad"), (27, 35, "새 서버", "good")]), ("알림", [(0, 35, "새 서버로 보냄", "good")])], end=35, x=110, w=570, h=46, ticks=(0, 27), unit="초")
f.done()

f = Net("04-07", "칸", "두 IP 칸만 봐도 쓰임을 알아요", 0, "보통의 요청은 내 IP로 상대를 찾고, 확인은 0.0.0.0으로, 알림은 두 칸이 같아요")
f.match(86, [("보통의 요청", "192.0.2.10", "192.0.2.20", "main"), ("Probe", "0.0.0.0", "192.0.2.100", "shared"), ("알림(GARP)", "192.0.2.100", "192.0.2.100", "good")], heads=("이름", "보낸 쪽 IP", "찾는 IP"), widths=(170, 225, 225), mono=False)
f.done()

f = Net("04-07", "VIP", "MAC까지 옮기면 이웃은 그대로 써요", 0, "IP만 옮기면 MAC이 b에서 c로 바뀌고, 가상 MAC도 함께 옮기면 MAC이 그대로예요")
for x, n, t, a, b, tb in ((24, "IP만 옮기기", "shared", "b의 MAC", "c의 MAC", "shared"), (370, "가상 MAC도 함께", "good", "…:01:07", "…:01:07", "good")):
    f.panel(x, 66, 326, 128, n, t); f.box(x + 18, 112, 122, 62, "b", a, tone="main", size=17); f.box(x + 186, 112, 122, 62, "c", b, tone=tb, size=17); f.arrow(x + 142, 143, x + 184, 143, tone=t)
f.done()

f = Net("04-07", "검사", "표와 다른 ARP는 버려요", 0, "DHCP로 배정한 짝을 적은 표와 비교해서 맞는 ARP만 지나가요")
f.box(250, 78, 200, 62, "배정한 표", ".10은 …:53:10", tone="plan", size=16)
f.box(24, 170, 200, 58, ".10은 …:53:10", tone="main", size=15); f.arrow(226, 199, 316, 199, tone="good"); f.box(318, 170, 64, 58, "비교", tone="plain", size=15); f.arrow(384, 199, 494, 199, tone="good"); f.box(496, 170, 200, 58, "통과", tone="good", size=16)
f.box(24, 246, 200, 58, ".1은 …:53:77", tone="bad", size=15); f.arrow(226, 275, 316, 275, tone="bad"); f.box(318, 246, 64, 58, "비교", tone="plain", size=15); f.arrow(384, 275, 494, 275, tone="bad"); f.box(496, 246, 200, 58, "버리고 기록", tone="bad", size=16)
f.line(350, 142, 350, 168, "plan", True)
f.done()

f = Net("04-07", "27초", "REACHABLE이어도 옛 MAC이에요", 0, "19초까지 REACHABLE, 24초까지 DELAY, 27초까지 PROBE였고 그 뒤 새 MAC으로 바뀌었어요")
f.spans(80, [("a의 표", [(0, 19, "REACHABLE", "bad"), (19, 24, "DELAY", "bad"), (24, 27, "PROBE", "bad"), (27, 30, "새 MAC", "good")])], end=30, x=80, w=614, h=50, ticks=(0, 19, 24, 27), unit="초")
f.done()

f = Net("04-07", "중복", "요청 하나에 응답이 둘이에요", 0, "a가 한 번 물었는데 b와 c가 서로 다른 MAC으로 답해요")
f.box(24, 108, 130, 62, "a", ".2 누구예요?", tone="main", size=17)
f.box(510, 76, 186, 56, "b", "172.28.20.2", tone="shared", size=16); f.box(510, 146, 186, 56, "c", "172.28.20.2", tone="bad", size=16)
f.arrow(508, 104, 156, 128, tone="shared"); f.arrow(508, 174, 156, 150, tone="bad"); f.text(330, 98, "…:53:0b예요", 14, "shared", True, "middle"); f.text(330, 188, "…:53:0c예요", 14, "bad", True, "middle")
f.done()
