"""12-04 HTTP 상태 코드. 코드와 기록은 모두 _examples/12-04의 자전거 API(Spring Boot 4.2.1)와 nginx 1.29에서 본 값이에요."""
from netfig import Net

# 대표
f = Net("12-04", "대표", "첫 숫자가 다음에 움직일 쪽을 알려 줘요", 0,
        "1은 아직 진행 중, 2는 됐음, 3은 다른 곳으로, 4는 요청을 고쳐야 함, 5는 서버를 고쳐야 함이에요")
for i, (n, a, b, t) in enumerate((("1xx", "진행 중", "기다려요", "rest"), ("2xx", "됐어요", "끝", "good"), ("3xx", "다른 곳에", "옮겨 가요", "plan"),
                                  ("4xx", "요청이 문제", "요청을 고쳐요", "shared"), ("5xx", "서버가 문제", "서버를 고쳐요", "bad"))):
    f.box(24 + i * 135, 62, 126, 88, n, sub=f"{a}\n{b}", tone=t, size=22)
f.done()

# 4.2 요청이 문제일 때
f = Net("12-04", "틀린_요청", "못 읽으면 400, 값이 틀리면 422, 상태와 부딪히면 409", 0,
        "반납 요청의 JSON이 깨지면 400, 거리가 음수면 422, 같은 반납을 두 번째 보내면 409예요")
f.match(70, [("깨진 JSON", "{\"rental\":1,", "400\n못 읽음", "shared"),
             ("음수 거리", "{\"rental\":1,\"distance\":[[-5]]}", "422\n값이 이상함", "shared"),
             ("이미 반납함", "{\"rental\":1,\"distance\":5}", "409\n두 번째 요청", "shared")], heads=("반납 요청", "보낸 본문", "앱의 답"))
f.done()

# 4.3 401과 403
f = Net("12-04", "401과_403", "누구인지 모르면 401, 알지만 안 되면 403", 0,
        "Authorization이 없으면 401, mina로 부르면 403, boss로 부르면 200이에요")
f.match(70, [("이름표 없음", "GET /admin", "401\n누구세요?", "bad"),
             ("mina", "GET /admin\nAuthorization: Bearer [[mina]]", "403\n권한이 없어요", "bad"),
             ("boss", "GET /admin\nAuthorization: Bearer [[boss]]", "200", "good")], heads=("온 사람", "보낸 요청", "앱의 답"))
f.done()

# 5.1 문제 설명
f = Net("12-04", "문제_설명", "숫자로 모자란 설명은 본문에 적어요", 0,
        "problem+json 본문에는 문제의 종류를 가리키는 type, 짧은 제목 title, 이번 일의 설명 detail, 우리가 더한 returnedAt이 있어요")
f.message(62, [("종류", "", "\"type\": \"https://…/already-returned\"", "main"),
               ("짧은 제목", "", "\"title\": \"이미 반납한 대여\"", "main"),
               ("상태 코드", "", "\"status\": 409", "rest"),
               ("이번 일의 설명", "", "\"detail\": \"대여 1번은 이미 반납했어요\"", "good"),
               ("우리가 더한 것", "", "\"returnedAt\": \"2026-12-23T23:22:40Z\"", "shared")])
f.done()

# 6.1 프록시가 만드는 코드
f = Net("12-04", "프록시의_코드", "502, 503, 504는 앞의 프록시가 만들기도 해요", 0,
        "앱의 포트가 닫혀 있거나 앱이 답 없이 끊으면 502, 정한 시간 안에 답이 없으면 504, 너무 자주 보내면 503이에요")
f.match(70, [("닫힌 포트", "connect() failed\n(111: [[Connection refused]])", "502", "bad"),
             ("답 없이 끊김", "upstream [[prematurely closed]]\nconnection", "502", "bad"),
             ("1초 넘게 걸림", "upstream [[timed out]]\n(110: Connection timed out)", "504", "bad"),
             ("너무 자주 보냄", "[[limiting requests]],\nexcess: 0.795 by zone \"one\"", "503", "shared")],
        heads=("뒤에서 생긴 일", "nginx의 오류 기록", "손님이 받은 코드"))
f.done()

# 7 고르는 순서
f = Net("12-04", "고르는_순서", "위에서부터 물어서, 처음 막힌 곳의 코드를 줘요", 0,
        "누구인지 아나, 해도 되나, 읽을 수 있나, 대상이 있나, 값이 맞나, 지금 상태와 맞나를 차례로 물어요")
rows = (("누구인지 아나?", "401"), ("해도 되나?", "403 · 404"), ("읽을 수 있나?", "400 · 415"),
        ("대상이 있나?", "404"), ("값이 맞나?", "422"), ("지금 상태와 맞나?", "409"))
for i, (q, c) in enumerate(rows):
    y = 66 + i * 62
    f.box(24, y, 250, 42, q, tone="plain")
    f.arrow(274, y + 21, 470, y + 21, "아니요", tone="shared")
    f.box(470, y, 226, 42, c, tone="shared")
    f.arrow(149, y + 42, 149, y + 62, "")
f.box(24, 66 + 6 * 62, 250, 42, "200 · 201 · 204", tone="good")
f.done()
