"""07-06 NAT Traversal. 주소와 포트는 _examples/07-06 실습에서 본 값이에요."""
from importlib import import_module
from netfig import Net

f = Net("07-06", "대표", "양쪽이 먼저 보내면 양쪽이 열려요", 0, "두 사람이 동시에 보내서 각자의 공유기에 구멍이 생기고 서로의 패킷이 통과해요")
f.box(24, 90, 120, 64, "나", tone="main", size=18); f.box(190, 90, 120, 64, "내 공유기", "열림", tone="good", size=16); f.box(410, 90, 120, 64, "친구 공유기", "열림", tone="good", size=16); f.box(576, 90, 120, 64, "친구", tone="shared", size=18)
f.arrow(148, 122, 186, 122, "", tone="main"); f.arrow(572, 122, 534, 122, "", tone="shared"); f.arrow(314, 108, 406, 108, "", tone="main"); f.arrow(406, 136, 314, 136, "", tone="shared"); f.text(360, 90, "동시에", 16, "plain", True, "middle")
f.done()

f = Net("07-06", "매핑", "같은 소켓으로 두 서버에 물었어요", 0, "평범한 공유기는 두 서버에 모두 포트 43437로 보이고, 대칭형 공유기는 35388과 34802로 다르게 보여요")
f.grid(80, [("평범한 공유기", [("43437", "good"), ("43437", "good")]), ("대칭형 공유기", [("35388", "bad"), ("34802", "bad")])], heads=("172.28.53.80이 본 포트", "172.28.53.81이 본 포트"), x=150, w=510, h=44, size=17)
f.done()

f = Net("07-06", "세_길", "좋은 길부터 시험해요", 0, "같은 집이면 바로, 아니면 공유기를 지나 직접, 그것도 안 되면 중계 서버를 거쳐요")
for i, (name, mid, sub, tone) in enumerate((("host", "바로", "같은 집", "good"), ("srflx", "공유기 사이로 직접", "STUN이 알려 준 주소", "main"), ("relay", "TURN 서버가 중계", "비용이 큼", "shared"))):
    y = 72 + i * 66
    f.text(24, y + 32, name, 16, tone, True); f.box(110, y, 90, 50, "나", tone="rest", size=16); f.box(250, y, 240, 50, mid, sub, tone=tone, size=16); f.box(540, y, 90, 50, "친구", tone="rest", size=16); f.arrow(204, y + 25, 246, y + 25, "", tone=tone); f.arrow(494, y + 25, 536, y + 25, "", tone=tone)
f.done()

bytesbar = import_module("04-01").bytesbar
f = Net("07-06", "STUN", "요청 20바이트, 응답은 주소가 더 붙어요", 0, "요청은 종류 2, 길이 2, 매직 쿠키 4, 번호 12바이트이고 응답은 XOR한 주소가 12바이트 더 붙어요")
f.text(24, 80, "요청", 15, "plain", True); bytesbar(f, 90, 48, [("종류 2", 2, "main", 1), ("길이 2", 2, "rest", 1), ("쿠키 4", 4, "plan"), ("요청 번호 12", 12, "rest")], x=24, w=420)
f.text(24, 188, "응답", 15, "plain", True); bytesbar(f, 198, 48, [("종류 2", 2, "main", 1), ("길이 2", 2, "rest", 1), ("쿠키 4", 4, "plan"), ("같은 번호 12", 12, "rest"), ("바깥 주소 (XOR) 12", 12, "good")], x=24, w=672)
f.done()

f = Net("07-06", "구멍", "버려진 패킷이 구멍을 만들어요", 0, "pc의 첫 패킷은 공유기 B에서 버려지지만 공유기 A에 기록이 남고, friend의 패킷이 그 기록 덕분에 A를 통과해요")
X = (24, 200, 416, 592)
for i, (label, tones, subs) in enumerate((("pc가 먼저 보냄", ("good", "rest"), ("기록 생김", "기록 없음")), ("friend가 보냄", ("good", "good"), ("기록 있음", "기록 생김")))):
    y = 98 + i * 122
    f.text(24, y - 14, label, 15, "plain", True)
    f.box(X[0], y, 104, 56, "pc", tone="main", size=17); f.box(X[1], y, 104, 56, "공유기 A", subs[0], tone=tones[0], size=15); f.box(X[2], y, 104, 56, "공유기 B", subs[1], tone=tones[1], size=15); f.box(X[3], y, 104, 56, "friend", tone="shared", size=17)
f.arrow(132, 126, 196, 126, "", tone="main"); f.arrow(308, 126, 412, 126, "", tone="main"); f.text(556, 131, "버림", 16, "bad", True, "middle")
f.arrow(588, 248, 524, 248, "", tone="shared"); f.arrow(412, 248, 308, 248, "", tone="shared"); f.arrow(196, 248, 132, 248, "", tone="shared"); f.text(164, 236, "통과", 15, "good", True, "middle")
f.done()

f = Net("07-06", "자리", "먼저 온 패킷이 자리를 차지했어요", 0, "friend의 공유기에서 55362 포트를 모르는 패킷이 먼저 차지해서 friend는 57254로 나가요")
f.panel(200, 66, 300, 150, "friend의 공유기", "rest")
f.box(218, 104, 264, 42, "55362: 먼저 온 pc의 패킷", tone="bad", size=15); f.box(218, 158, 264, 42, "57254: friend", tone="shared", size=15)
f.box(24, 122, 110, 56, "friend", tone="shared", size=17); f.arrow(138, 150, 214, 174, "", tone="shared"); f.arrow(486, 179, 566, 179, "", tone="shared"); f.box(570, 98, 126, 48, "pc", "55362를 기다림", tone="main", size=16); f.text(633, 184, "57254로 나감", 15, "bad", True, "middle")
f.done()
