"""13-06 TLS 1.3 핸드셰이크. 값은 _examples/13-05 실습에서 2026-12-24에 잰 것이에요(curl 8.18, nginx 1.29.8, 왕복 50ms)."""
from netfig import Net

f = Net("13-06", "대표", "왕복 한 번이면 요청을 보내요", 0,
        "왕복 50ms인 길에서 TLS 1.3 핸드셰이크가 57ms 만에 끝나고 바로 GET을 보내요. 손님이 공개 값을 첫 메시지에 함께 보내기 때문이에요")
f.lanes("손님", "서버", 66, 334, 1.9)
f.send(6, 25, "암호 목록 + 내 공개 값", "main")
f.send(33, 25, "공개 값 + 암호로 인증서, 확인", "shared", back=True)
f.send(62, 25, "확인 + GET /price", "good")
f.mark(6, "0ms", "left"); f.mark(58, "57ms", "left", "good", True)
f.done()

f = Net("13-06", "시간", "왕복 하나가 사라졌어요", 0, "첫 답까지 TLS 1.2는 164ms, TLS 1.3은 111ms, 재료를 잘못 골라 다시 보낸 TLS 1.3은 164ms예요")
f.spans(80, [("TLS 1.2", [(0, 110, "핸드셰이크 110ms", "shared"), (110, 164, "요청과 답", "good")]), ("TLS 1.3", [(0, 57, "57ms", "main"), (57, 111, "요청과 답", "good")]),
             ("1.3, 다시 보냄", [(0, 110, "핸드셰이크 110ms", "bad"), (110, 164, "요청과 답", "good")])], 170, ticks=(0, 50, 100, 150))
f.done()

f = Net("13-06", "평문과_암호문", "인증서가 암호문 안으로 들어갔어요", 0,
        "TLS 1.2에서는 ServerHello, Certificate, ServerKeyExchange가 모두 평문이에요. TLS 1.3에서는 ServerHello만 평문이고 인증서와 서명, 확인은 암호문이에요")
f.text(24, 98, "TLS 1.2", 15, "rest", True); f.text(24, 176, "TLS 1.3", 15, "rest", True)
for x, w, t in ((110, 130, "ServerHello"), (248, 130, "인증서"), (386, 150, "공개 값, 서명")): f.box(x, 70, w, 48, t, tone="bad", size=14)
f.box(110, 148, 130, 48, "ServerHello", tone="bad", size=14); f.panel(248, 142, 448, 60, "", tone="good")
for x, w, t in ((256, 130, "인증서"), (394, 130, "서명"), (532, 156, "확인")): f.box(x, 148, w, 48, t, tone="good", size=14)
f.box(110, 220, 18, 18, "", tone="bad"); f.text(136, 234, "엿보면 읽힘", 13, "bad"); f.box(248, 220, 18, 18, "", tone="good"); f.text(274, 234, "암호문", 13, "good")
f.done()

f = Net("13-06", "열쇠_계단", "대화가 길어질 때마다 새 열쇠를 뽑아요", 0,
        "키 교환으로 얻은 값에 ServerHello까지의 대화를 섞어 핸드셰이크 열쇠를, 서버의 Finished까지의 대화를 섞어 데이터 열쇠를 뽑아요")
for y, a, b, c, tone in ((66, "키 교환 값", "ServerHello까지의 대화", "핸드셰이크 열쇠", "shared"), (138, "앞 단계의 값", "서버의 Finished까지", "데이터 열쇠", "good")):
    f.box(24, y, 150, 52, a, tone="main", size=15); f.text(192, y + 32, "+", 18, "rest", True, "middle"); f.box(210, y, 226, 52, b, tone="plain", size=15)
    f.arrow(440, y + 26, 512, y + 26, "HKDF", tone=tone); f.box(516, y, 180, 52, c, tone=tone, size=15)
f.done()

f = Net("13-06", "변장", "겉은 1.2인 척하고 속에 진짜를 적어요", 0,
        "버전 칸에는 03 03(TLS 1.2)을 적고, supported_versions에 03 04(TLS 1.3)를 적어요. 1.2로 내려가면 임의 값 끝에 DOWNGRD와 01을 남겨요")
f.match(72, [("옛 버전 칸", "[[03 03]]", "1.2인 척", "shared"), ("supported_versions", "[[03 04]]", "진짜는 1.3", "good"), ("1.2로 내려간 때", "… [[44 4f 57 4e 47 52 44]] 01", "DOWNGRD 표시", "bad")], ("", "ServerHello의 바이트", ""), (190, 290, 140))
f.done()
