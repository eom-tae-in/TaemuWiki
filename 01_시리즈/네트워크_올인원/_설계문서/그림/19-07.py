"""19-07 WebRTC. 값은 _examples/19-07 실습에서 2026-12-24에 본 것이에요(크롬 161 둘, coturn 4.9, 640×360 화면을 12초)."""
from netfig import Net

f = Net("19-07", "대표", "12초 통화하는 동안 지나간 바이트", 330, "소개는 서버를 거쳐 20킬로바이트, 영상은 두 브라우저 사이로 곧바로 3.8메가바이트가 지나갔어요")
f.box(270, 70, 180, 56, "소개하는 서버", tone="shared", size=16)
f.box(40, 230, 140, 64, "mina", tone="main", size=17); f.box(540, 230, 140, 64, "jun", tone="main", size=17)
f.line(120, 230, 290, 126, "shared", dashed=True); f.line(430, 126, 600, 230, "shared", dashed=True); f.text(360, 158, "20KB", 15, "shared", True, anchor="middle")
f.line(180, 262, 540, 262, "good", width=10); f.text(360, 246, "영상 3.8MB", 16, "good", True, anchor="middle")
f.done()

f = Net("19-07", "소개", "서버를 거쳐 소개하고, 그다음은 곧바로", 434, "mina와 jun이 서버를 거쳐 소개서와 주소를 주고받은 뒤, 둘이 직접 길을 확인하고 암호를 맺고 영상을 보내요")
f.lanes("mina", "jun", 62, 418, 3.0, xl=190, xr=530)
f.send(2, 8, "offer: 나는 이런 걸 할 수 있어요", "shared", dashed=True); f.send(14, 8, "answer", "shared", back=True, dashed=True); f.send(26, 8, "내 주소들", "shared", dashed=True); f.send(38, 8, "내 주소들", "shared", back=True, dashed=True)
f.send(56, 6, "닿나요?", "good"); f.send(65, 6, "닿아요", "good", back=True); f.send(76, 6, "암호 맺기(DTLS)", "good"); f.send(88, 6, "영상", "good"); f.send(97, 6, "영상", "good", back=True)
f.done()

f = Net("19-07", "길", "같은 코드로 전화를 걸었더니", 0, "서로 닿는 망에서는 바로 붙고, 닿지 않는 망에서는 STUN만으로는 15초 뒤 실패하고, TURN을 두면 중계로 붙어요")
f.match(70, [("서로 닿는 망", "iceServers: [{ urls: '[[stun]]:…' }]", "직접", "good"), ("안 닿는 망", "iceServers: [{ urls: '[[stun]]:…' }]", "실패", "bad", "15초 뒤에 포기"), ("안 닿는 망", "iceServers: [{ urls: '[[turn]]:…' }]", "중계", "shared")],
        heads=("두 사람의 망", "설정", "결과"), widths=(130, 390, 120))
f.done()

f = Net("19-07", "중계의_값", "12초 통화에서 서버가 받고 보낸 바이트", 0, "직접 이으면 20킬로바이트, 중계하면 7.7메가바이트예요")
f.bars(72, [("직접", 0.02, "0.02MB", "good"), ("중계", 7.7, "7.7MB", "bad")], 7.7, x=110, w=480)
f.done()

f = Net("19-07", "한_통로", "UDP 포트 하나에 모두 실어요", 266, "UDP 위에 길을 고르는 ICE가 있고, 그 위에서 DTLS가 암호를 맺어요. 글과 파일은 DTLS 안의 SCTP로, 화면과 소리는 DTLS가 준 열쇠로 잠근 SRTP로 가요")
f.box(24, 70, 300, 118, "화면, 소리: SRTP", tone="good", size=15); f.box(396, 70, 300, 55, "글, 파일: SCTP", tone="main", size=15)
f.box(396, 133, 300, 55, "DTLS: 암호", tone="plan", size=15); f.arrow(396, 160, 326, 160, "열쇠", "plan"); f.box(24, 196, 672, 50, "UDP와 ICE: 길 고르기", tone="rest", size=15)
f.done()

f = Net("19-07", "여럿", "네 명이 통화하면 한 사람이 올리는 화면", 320, "서로 직접 이으면 한 사람이 화면을 세 번 올려요. 서버가 나눠 주면 한 번만 올려요")
from itertools import combinations
for x, who, up, tone in ((24, "서로 직접", "3번", "bad"), (372, "서버(SFU)가 나눔", "1번", "good")):
    f.text(x, 84, who, 15, tone, True); f.text(x + 324, 84, up, 17, tone, True, anchor="end")
    spots = [(x + 50, 130), (x + 274, 130), (x + 50, 270), (x + 274, 270)]
    if tone == "bad":
        for (a, b), (c, d) in combinations(spots, 2): f.line(a, b, c, d, tone, width=2)
    else:
        for a, b in spots: f.line(a, b, x + 162, 200, tone, width=2)
        f.box(x + 122, 176, 80, 48, "SFU", tone="shared", size=15)
    for i, (a, b) in enumerate(spots): f.box(a - 32, b - 22, 64, 44, "ABCD"[i], tone="main", size=15)
f.done()
