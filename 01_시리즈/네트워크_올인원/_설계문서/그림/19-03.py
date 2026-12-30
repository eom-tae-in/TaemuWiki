"""19-03 WebSocket 핸드셰이크와 프레임. 값은 _examples/19-03 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, Tomcat 11.0.30, nginx 1.29.8, 크롬 161)."""
from netfig import Net

f = Net("19-03", "대표", "HTTP로 인사하고, 그다음은 아무나 먼저", 400, "브라우저가 업그레이드를 부탁하고 서버가 101로 답하면, 같은 연결에서 양쪽이 언제든 메시지를 보내요. 서로 엇갈려도 괜찮아요")
f.lanes("브라우저", "앱", 62, 380, 3.0, xl=200, xr=520)
f.send(2, 8, "GET /chat, Upgrade", "main"); f.send(15, 8, "101", "shared", back=True)
f.send(36, 9, "안녕하세요", "good", back=True, where=0.75); f.send(40, 9, "문의가 있어요", "good", where=0.72)
f.send(62, 8, "네, 말씀하세요", "good", back=True); f.send(80, 8, "배송이 늦나요?", "good")
f.done()

f = Net("19-03", "열쇠", "서버가 WebSocket을 안다는 증거", 0, "브라우저가 아무 값이나 열쇠로 보내면, 서버는 열쇠에 규격의 문자열을 붙여 SHA-1을 계산해 답해요")
f.match(70, [("브라우저", "Sec-WebSocket-Key:\n[[dGhlIHNhbXBsZSBub25jZQ==]]", "아무 값\n16바이트", "main"),
             ("앱", "Sec-WebSocket-Accept:\n[[s3pPLMBiTxaQ9kYGzzhZRbK+xOo=]]", "열쇠로\n계산한 값", "shared")], heads=("보낸 이", "헤더", "정체"), widths=(110, 390, 140))
f.done()

f = Net("19-03", "프레임", "브라우저가 보낸 \"hi\" 8바이트", 0, "첫 바이트는 끝 표시와 종류, 둘째 바이트는 가림 표시와 길이 2, 그다음 4바이트는 가림 열쇠, 마지막 2바이트가 가려진 내용이에요")
f.fields(72, [[("끝", 1, "1", "good"), ("예비", 3, "000", "rest"), ("종류", 4, "1(글자)", "plan"), ("가림", 1, "1", "shared"), ("길이", 7, "2", "main")],
              [("가림 열쇠", 16, "f0 47", "shared")], [("가림 열쇠(이어서)", 16, "6d 8a", "shared")], [("가린 내용", 16, "98 2e", "good")]], bits=16)
f.done()

f = Net("19-03", "크기", "소식 accepted 하나에 오간 바이트", 0, "Long Polling은 341바이트, SSE는 39바이트, WebSocket은 10바이트예요")
f.bars(72, [("Long Polling", 341, "341", "bad"), ("SSE", 39, "39", "shared"), ("WebSocket", 10, "10", "good")], 341, x=150, w=440)
f.done()

f = Net("19-03", "안_열리는_까닭", "nginx 뒤에서 WebSocket을 열면", 0, "업그레이드 헤더를 안 넘기면 400, 넘기면 101, https인 것을 앱에 안 알리면 403, 다른 사이트의 화면에서 열면 403이에요")
f.match(70, [("기본값", "proxy_pass http://app;", "400", "bad"), ("넘겨 줌", "proxy_set_header [[Upgrade]] $http_upgrade;", "101", "good"),
             ("https로 옴", "Origin: [[https]]://www.example.com", "403", "bad", "X-Forwarded-Proto가 없음"), ("다른 사이트", "Origin: https://[[evil]].example.net", "403", "good")], heads=("상황", "설정이나 헤더", "앱의 답"), widths=(130, 390, 120))
f.done()

f = Net("19-03", "HTTP2", "화면은 HTTP/2, WebSocket은?", 0, "nginx에서는 WebSocket이 HTTP/1.1 연결을 따로 써요. RFC 8441을 아는 서버에서는 HTTP/2 연결 하나를 함께 써요")
for i, (who, lines) in enumerate((("nginx", (("HTTP/2", ("화면", "API")), ("HTTP/1.1", ("WebSocket",)))), ("RFC 8441 서버", (("HTTP/2", ("화면", "API", "WebSocket")),)))):
    x = 24 + i * 342
    f.text(x, 82, who, 15, "plain", True)
    for j, (kind, parts) in enumerate(lines):
        f.panel(x, 96 + j * 78, 326, 66)
        f.text(x + 12, 134 + j * 78, kind, 13, "rest")
        for k, name in enumerate(parts): f.box(x + 72 + k * 78, 110 + j * 78, 72 if name != "WebSocket" else 90, 38, name, tone="good" if name == "WebSocket" else "main", size=13)
f.done()
