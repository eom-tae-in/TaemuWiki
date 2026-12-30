"""12-02 HTTP 메시지 구조. 응답과 앱이 받은 글자는 _examples/12-02의 프록시(nginx 1.29)와 raw 앱에서 본 값이에요."""
from netfig import Net

# 대표
f = Net("12-02", "대표", "빈 줄 하나가 헤더와 본문을 나눠요", 0,
        "첫 줄은 무엇을 해 달라, 그 아래 헤더는 덧붙이는 정보, 빈 줄로 헤더가 끝나고, Content-Length에 적은 13바이트가 본문이에요")
f.message(62, [("시작 줄", "무엇을 해 달라", "POST /rentals?fast=1 HTTP/1.1", "main"),
               ("헤더", "덧붙이는 정보", "Host: api.example.com\nContent-Type: application/json\nContent-Length: [[13]]", "shared"),
               ("빈 줄", "헤더 끝", "", "bad"),
               ("본문", "13바이트", "{\"bike\": 123}", "good")])
f.done()

# 4.1 첫 줄
f = Net("12-02", "첫_줄", "요청과 응답은 첫 줄의 순서가 달라요", 0,
        "요청의 첫 줄은 메서드, 대상, 버전이고 응답의 첫 줄은 버전, 상태 코드, 이유 문구예요")
for y, who, parts in ((62, "요청", (("POST", "메서드", 110, "main"), ("/rentals?fast=1", "대상", 250, "plan"), ("HTTP/1.1", "버전", 180, "rest"))),
                      (134, "응답", (("HTTP/1.1", "버전", 180, "rest"), ("201", "상태 코드", 140, "main"), ("Created", "이유 문구", 220, "rest")))):
    f.text(24, y + 34, who, 15, "plain", True)
    x = 100
    for t, s, w, tone in parts:
        f.box(x, y, w, 58, t, sub=s, tone=tone, size=16)
        x += w + 10
f.done()

# 4.2 헤더 규칙
f = Net("12-02", "헤더_규칙", "이름의 대소문자는 괜찮고, 빈칸은 안 돼요", 0,
        "hOsT라고 써도 200이지만, 이름과 콜론 사이의 빈칸이나 Host 두 줄은 400이에요")
f.match(70, [("대소문자 섞기", "[[hOsT]]: api.example.com", "200", "good"),
             ("콜론 앞 빈칸", "Host : api.example.com", "400", "bad"),
             ("두 번 쓰기", "Host: a\nHost: b", "400", "bad")], heads=("한 일", "보낸 헤더", "nginx의 답"))
f.done()

# 5.1 길이
f = Net("12-02", "길이", "본문의 끝은 헤더에 적은 숫자가 정해요", 0,
        "본문 hello는 5바이트인데 3이라고 적으면 lo가 다음 요청의 시작으로 읽히고, 10이라고 적으면 서버가 5바이트를 더 기다려요")
f.spans(62, [("5라고 적음", [(0, 5, "hello", "good")]),
             ("3이라고 적음", [(0, 3, "hel", "good"), (3, 5, "lo = 새 요청", "bad")]),
             ("10이라고 적음", [(0, 5, "hello", "good"), (5, 10, "더 기다림", "wait")])], 10, ticks=(0, 3, 5, 10), unit="바이트")
f.done()

# 5.2 두 버전
f = Net("12-02", "두_버전", "HTTP/2에는 첫 줄이 없어요", 0,
        "HTTP/1.1의 첫 줄과 Host가 HTTP/2에서는 콜론으로 시작하는 이름 네 개로 바뀌어요")
f.match(70, [("HTTP/1.1", "[[GET]] [[/page]] HTTP/1.1\nHost: [[api.example.com]]", "글자 줄", "main"),
             ("HTTP/2", ":method: [[GET]]\n:scheme: http\n:authority: [[api.example.com]]\n:path: [[/page]]", "프레임 속\n이름과 값", "plan")],
        heads=("버전", "같은 요청", "옮기는 모습"))
f.done()

# 6.1 프록시가 바꾼 것
f = Net("12-02", "프록시", "앱이 받는 글자는 보낸 글자와 달라요", 0,
        "nginx의 기본 설정에서 Host는 뒤쪽 주소로 바뀌고, 이름에 밑줄이 있는 헤더는 사라져요")
f.match(70, [("Host", "Host: api.example.com", "앱의 주소로\n바뀜", "shared"),
             ("밑줄 있는 이름", "[[user_id]]: 7", "사라짐", "bad"),
             ("본문", "{\"bike\": 123}", "그대로", "good")], heads=("부분", "내가 보낸 것", "앱이 받은 것"))
f.done()
