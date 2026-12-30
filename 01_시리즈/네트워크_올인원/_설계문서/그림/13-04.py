"""13-04 인증서와 신뢰 체인. 값은 _examples/13-04 실습에서 2026-12-24에 본 것이에요(curl 8.5, JDK 25.0.5, Chromium 159)."""
from netfig import Net

f = Net("13-04", "대표", "모르는 서버를 믿게 되는 길", 0,
        "내 컴퓨터에 있던 Practice Root가 Practice Inter를 보증하고, Practice Inter가 api.example.com을 보증해요. 아래 둘은 서버가 보내 줘요")
for x, name, sub, tone in ((24, "Practice Root", "루트", "shared"), (268, "Practice Inter", "중간", "main"), (512, "api.example.com", "서버", "main")):
    f.box(x, 84, 184, 60, name, sub=sub, tone=tone, size=16)
f.arrow(210, 114, 266, 114, "서명", tone="shared"); f.arrow(454, 114, 510, 114, "서명", tone="main")
f.line(24, 162, 208, 162, "shared", width=3); f.text(116, 186, "내 컴퓨터에 있던 것", 14, "shared", True, "middle")
f.line(268, 162, 696, 162, "main", width=3); f.text(482, 186, "서버가 보낸 것", 14, "main", True, "middle")
f.done()

f = Net("13-04", "인증서_안", "인증서에 적힌 것", 0,
        "이름 api.example.com, 공개 키 P-256, 기한 2026년 12월 24일부터 2027년 3월 24일까지, 발급자 Practice Inter, 그리고 발급자의 서명이 있어요")
f.message(66, [("누구의 것인가", "이름(SAN)", "DNS:api.example.com", "main"), ("무엇으로 확인하나", "공개 키", "P-256  04:0c:68:f3:99:59:84:03…", "main"),
               ("언제까지인가", "기한", "Dec 24 2026 ~ Mar 24 2027", "main"), ("무엇에 쓰나", "용도", "TLS Web Server, CA:FALSE", "main"),
               ("누가 보증하나", "발급자와 서명", "CN = Practice Inter\n30:44:02:20:48:44:18:a3…", "shared")], w=400)
f.done()

f = Net("13-04", "중간_빠짐", "중간 인증서를 빠뜨리면", 0, "서버가 자기 인증서만 보내면 루트까지 이어지는 칸이 비어서 curl이 오류 60을 내요")
for y, ok in ((66, True), (142, False)):
    f.box(24, y, 170, 52, "Practice Root", tone="shared", size=15)
    if ok: f.box(248, y, 170, 52, "Practice Inter", tone="main", size=15)
    else: f.empty(248, y, 170, 52, "없음")
    f.box(472, y, 170, 52, "api.example.com", tone="main", size=15)
    if ok: f.arrow(196, y + 26, 246, y + 26, "", tone="good"); f.arrow(420, y + 26, 470, y + 26, "", tone="good")
    f.text(668, y + 32, "됨" if ok else "(60)", 15, "good" if ok else "bad", True, "middle")
f.done()

f = Net("13-04", "별표", "별표 하나는 이름 한 칸이에요", 0, "*.example.com은 api.example.com에 맞고, a.b.example.com과 example.com에는 맞지 않아요")
f.match(72, [("api.example.com", "[[*]].example.com  =  [[api]].example.com", "맞음", "good"), ("a.b.example.com", "[[*]].example.com  ≠  [[a.b]].example.com", "두 칸이라\n틀림", "bad"),
             ("example.com", "[[*]].example.com  ≠  example.com", "칸이 없어\n틀림", "bad")], ("부른 이름", "견주기", ""), (150, 350, 120))
f.done()

f = Net("13-04", "두_가지_확인", "인증서를 보여 준 것만으로는 모자라요", 0,
        "인증서는 누구나 복사할 수 있어요. 진짜 서버는 개인 키로 이번 연결에 서명하고, 복사한 사람은 개인 키가 없어 서명하지 못해요")
f.match(72, [("진짜 서버", "인증서 + 이번 연결에 한 서명", "주인이 맞음", "good"), ("복사한 사람", "인증서 + [[개인 키가 없음]]", "서명 못 함", "bad")], ("", "내밀 수 있는 것", ""), (130, 340, 130), mono=False)
f.done()

f = Net("13-04", "합친_그림", "발급은 한 번, 확인은 연결마다", 0,
        "발급할 때는 서버가 도메인의 주인임을 보이고 기관이 서명해요. 연결할 때는 서버가 인증서를 보내고 손님이 믿는 목록으로 확인해요")
f.box(24, 72, 160, 60, "인증 기관", sub="Practice Inter", tone="shared", size=16); f.box(278, 72, 160, 60, "서버", sub="개인 키를 가짐", tone="main", size=16); f.box(536, 72, 160, 60, "손님", sub="루트 목록을 가짐", tone="good", size=16)
f.arrow(276, 88, 186, 88, "주인 증명", tone="main"); f.arrow(186, 118, 276, 118, "", tone="shared"); f.text(231, 150, "서명한 인증서", 13, "shared", True, "middle")
f.arrow(440, 102, 534, 102, "인증서", tone="main"); f.text(487, 150, "+ 이번 연결의 서명", 13, "main", True, "middle")
f.done()
