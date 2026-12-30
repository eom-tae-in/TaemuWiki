"""12-03 HTTP 메서드와 멱등성. 답은 모두 _examples/12-03의 자전거 API(Spring Boot 4.2.1)와 nginx 1.29에서 본 값이에요."""
from netfig import Net

# 대표
f = Net("12-03", "대표", "두 번 보내면 POST는 둘, PUT은 하나가 돼요", 0,
        "같은 POST를 두 번 보내면 대여가 1번과 2번 두 건 생기고, 같은 PUT을 두 번 보내면 77번 한 건 그대로예요")
f.match(70, [("만들어 줘", "[[POST]] /rentals\n{\"bike\": 123}", "대여 두 건\n1번, 2번", "bad"),
             ("이 상태로 해 줘", "[[PUT]] /rentals/77\n{\"bike\": 123}", "대여 한 건\n77번", "good")], heads=("뜻", "두 번 보낸 요청", "서버에 남은 것"))
f.done()

# 4.1 포함 관계
f = Net("12-03", "성질", "안전하면 멱등이고, 멱등이라고 안전하지는 않아요", 0,
        "가장 안쪽이 안전한 GET, HEAD, OPTIONS, QUERY이고, 그것을 품은 멱등에는 PUT과 DELETE가 더 있고, 그 바깥에 POST와 PATCH가 있어요")
f.panel(24, 58, 672, 190, "약속 없음", tone="bad")
f.panel(44, 94, 484, 140, "멱등: 두 번 해도 결과가 같음", tone="main")
f.panel(60, 130, 286, 92, "안전: 바꾸지 않음", tone="good")
f.text(203, 184, "GET, HEAD", 17, "good", True, "middle")
f.text(203, 208, "OPTIONS, QUERY", 15, "good", True, "middle")
f.text(436, 184, "PUT, DELETE", 17, "main", True, "middle")
f.text(612, 160, "POST", 17, "bad", True, "middle")
f.text(612, 188, "PATCH", 17, "bad", True, "middle")
f.done()

# 4.3 PUT과 PATCH
f = Net("12-03", "패치", "PATCH는 쓰기에 따라 달라요", 0,
        "PATCH로 배터리를 10 빼라고 두 번 보내면 80이 60이 되고, 50으로 하라고 두 번 보내면 50 그대로예요")
f.match(70, [("얼마만큼", "PATCH /bikes/123\n{\"[[addBattery]]\": -10}", "80, 70, 60\n계속 줄어요", "bad"),
             ("얼마로", "PATCH /bikes/123\n{\"[[battery]]\": 50}", "50, 50\n그대로예요", "good")], heads=("적는 방법", "두 번 보낸 요청", "배터리"))
f.done()

# 5.1 조건을 담는 곳
f = Net("12-03", "검색", "긴 조건은 QUERY의 본문에 담아요", 0,
        "GET은 조건이 주소에, QUERY와 POST는 본문에 있지만, 안전하다고 약속하는 것은 GET과 QUERY예요")
f.match(70, [("GET", "GET /bikes?[[place=마포]]", "안전\n주소에 조건", "good"),
             ("QUERY", "QUERY /bikes\n{\"[[place]]\": \"마포\"}", "안전\n본문에 조건", "good"),
             ("POST", "POST /bikes/search\n{\"[[place]]\": \"마포\"}", "약속 없음\n본문에 조건", "bad")], heads=("메서드", "요청", "성질"))
f.done()

# 6.1 답만 잃은 요청
f = Net("12-03", "답을_잃음", "처리는 됐는데 답만 못 받을 수 있어요", 0,
        "손님은 1초를 기다리다 포기하고 1초 뒤에 다시 보내지만, 서버는 두 요청을 모두 처리해서 대여가 두 건 생겨요")
f.spans(62, [("손님", [(0, 1, "포기", "wait"), (2, 3, "포기", "wait")]),
             ("서버", [(0, 1.5, "대여 3 만듦", "bad"), (2, 3.5, "대여 4 만듦", "bad")])], 3.6, x=90, w=606, ticks=(0, 1, 2, 3), unit="초")
f.done()

# 6.2 프록시
f = Net("12-03", "프록시", "프록시는 멱등일 때만 대신 다시 보내요", 0,
        "두 서버 가운데 하나가 요청을 받자마자 끊을 때, GET과 PUT은 네 번 모두 성공하고 POST는 절반이 502예요")
f.match(70, [("읽기", "GET /half/bikes/123", "모두 성공\n200 200 200 200", "good"),
             ("이 상태로", "PUT /half/rentals/9", "모두 성공\n201 200 200 200", "good"),
             ("만들기", "POST /half/rentals", "절반이 실패\n502 201 502 201", "bad")], heads=("하려는 일", "네 번 보낸 요청", "네 번의 답"))
f.done()
