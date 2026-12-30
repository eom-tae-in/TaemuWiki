"""13-05 TLS 1.2 핸드셰이크. 값은 _examples/13-05 실습에서 2026-12-24에 잰 것이에요(curl 8.18, nginx 1.29.8, 왕복 50ms)."""
from netfig import Net

f = Net("13-05", "대표", "왕복 두 번을 마쳐야 요청을 보내요", 0,
        "왕복 50ms인 길에서 TLS 1.2 핸드셰이크가 110ms 걸려요. 첫 왕복에서 무엇을 쓸지와 신분을, 다음 왕복에서 열쇠를 나누고 확인해요")
f.lanes("손님", "서버", 66, 396, 1.9)
f.send(6, 25, "할 줄 아는 암호 목록", "main")
f.send(33, 25, "고른 암호, 인증서, 공개 값", "shared", back=True)
f.send(60, 25, "내 공개 값, 확인", "main")
f.send(87, 25, "확인", "shared", back=True)
f.send(116, 25, "GET /price", "good")
f.mark(6, "0ms", "left"); f.mark(58, "55ms", "left"); f.mark(112, "110ms", "left", "good", True)
f.done()

f = Net("13-05", "이름_읽기", "이름 하나에 네 가지 결정이 들어 있어요", 0,
        "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384는 열쇠 만들기 ECDHE, 신분 확인 ECDSA, 데이터 숨기기 AES_256_GCM, 해시 SHA384를 뜻해요")
f.text(24, 88, "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384", 15, "rest", True)
for x, w, code, what, tone in ((24, 140, "ECDHE", "열쇠 만들기", "main"), (176, 140, "ECDSA", "신분 확인", "shared"), (328, 190, "AES_256_GCM", "데이터 숨기기", "good"), (530, 166, "SHA384", "해시", "plan")):
    f.box(x, 108, w, 62, code, sub=what, tone=tone, size=16)
f.done()

f = Net("13-05", "서버의_묶음", "서버의 첫 답은 대부분 인증서예요", 0, "ServerHello 102바이트, Certificate 940바이트, ServerKeyExchange 111바이트, ServerHelloDone 0바이트예요")
f.bars(66, [("ServerHello", 102, "102  고른 암호", "main"), ("Certificate", 940, "940바이트", "shared"), ("ServerKeyExchange", 111, "111  공개 값과 서명", "main"), ("ServerHelloDone", 0, "0  다 보냄", "rest")], 940, x=190, w=390)
f.done()

f = Net("13-05", "서명이_덮는_것", "서명은 이번 연결의 값까지 덮어요", 0, "서버는 손님의 임의 값 32바이트, 자기 임의 값 32바이트, 자기 공개 값을 이어서 개인 키로 서명해요")
for x, w, t, s, tone in ((24, 134, "손님의 임의 값", "32바이트", "main"), (166, 134, "서버의 임의 값", "32바이트", "shared"), (308, 134, "서버의 공개 값", "X25519, 32바이트", "shared")):
    f.box(x, 70, w, 58, t, sub=s, tone=tone, size=14)
f.arrow(446, 99, 548, 99, "개인 키", tone="shared"); f.box(552, 70, 144, 58, "서명", sub="71바이트", tone="good", size=16)
f.done()

f = Net("13-05", "목록을_고치면", "가운데서 목록을 고치면 들켜요", 0,
        "손님이 보낸 암호 목록의 c02c를 가운데 사람이 c02b로 바꾸면, 양쪽이 기억하는 대화가 달라져 열쇠가 달라지고 연결이 끊겨요")
f.match(72, [("손님의 기억", "[[c02c]] c030 009f cca9 …", "열쇠 A", "main"), ("서버의 기억", "[[c02b]] c030 009f cca9 …", "열쇠 B", "bad")], ("", "ClientHello의 암호 목록", ""), (140, 380, 100))
f.done()
