"""24-02 ip 명령어. 값은 _examples/24-01의 노트북에서 2026-12-24에 본 것이에요(iproute2 6.1)."""
from netfig import Net

f = Net("24-02", "대표", "ip route get: 커널에게 미리 물어봐요", 0, "198.51.100.20으로 보내면 192.168.0.1에게 넘기고, eth0으로 나가고, 보내는 주소는 192.168.0.10이에요")
f.text(24, 82, "$ ip route get 198.51.100.20", 15, "plain", code=True)
x = 24
for text, what, tone, w in [("198.51.100.20", "목적지", "rest", 142), ("via 192.168.0.1", "넘길 기계", "main", 162), ("dev eth0", "나갈 카드", "good", 114), ("src 192.168.0.10", "보내는 주소", "shared", 176)]:
    f.box(x, 102, w, 44, text, tone=tone, size=15); f.text(x + w / 2, 172, what, 15, tone, True, "middle"); x += w + 14
f.done()

f = Net("24-02", "겹침", "같은 주소대를 쓰는 카드가 생기면 길이 바뀌어요", 0, "서버 198.51.100.20으로 가는 길이 원래는 기본 길이라 공유기로 나가요. docker0에 198.51.100.0/24가 생기면 더 자세한 길이 이겨서 상자 안의 스위치로 가고, 거기에는 서버가 없어요")
f.box(24, 106, 150, 54, "198.51.100.20", sub="보낼 곳", tone="rest", size=15)
f.arrow(174, 122, 262, 98, tone="rest", dashed=True); f.arrow(174, 144, 262, 168, tone="bad")
f.box(262, 74, 236, 44, "default → eth0", tone="rest", size=15); f.box(262, 148, 236, 44, "198.51.100.0/24 → docker0", tone="bad", size=15)
f.arrow(498, 96, 560, 96, tone="rest", dashed=True); f.arrow(498, 170, 560, 170, tone="bad")
f.box(560, 74, 136, 44, "진짜 서버", tone="good", size=15); f.text(568, 175, "아무도 없음", 15, "bad", True)
f.done()

f = Net("24-02", "옛_MAC", "게이트웨이의 MAC이 바뀐 뒤, 옛 주소로 보낸 시간", 0, "알림이 없으면 REACHABLE 33초, DELAY 5초, PROBE 3초를 지나 40초 뒤에야 새 MAC을 배워요. 새 게이트웨이가 GARP로 알리면 한 번만 잃어요")
f.spans(76, [("알림 없음", [(0, 33, "옛 MAC을 믿음", "bad"), (33, 41, "확인 중", "shared"), (41, 50, "새 MAC", "good")]), ("GARP로 알림", [(0.4, 50, "새 MAC", "good")])], 50, x=140, w=556, ticks=(0, 10, 20, 30, 40, 50), unit="초")
f.done()
