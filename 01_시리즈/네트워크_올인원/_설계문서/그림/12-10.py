"""12-10 HTTP 버전의 역사. 답의 모습은 12-10 실습에서 nginx 1.29.8에 직접 보내 본 것이고, 날짜는 RFC 원문의 날짜예요."""
from netfig import Net

f = Net("12-10", "대표", "버전마다 이렇게 물었어요", 0,
        "0.9는 한 줄만 묻고 본문만 받았고, 1.0은 버전을 적어 상태와 헤더를 받았고, 1.1은 Host를 적고 연결을 이어 써요")
f.match(70, [("HTTP/0.9", "GET /hi", "본문만\n답하고 닫음", "bad"), ("HTTP/1.0", "GET /hi [[HTTP/1.0]]", "헤더가 생김\n답하고 닫음", "shared"),
             ("HTTP/1.1", "GET /hi HTTP/1.1\n[[Host: api.example.com]]", "헤더가 있음\n연결은 계속", "good")],
        heads=("버전", "보낸 글자", "받은 것"))
f.done()

f = Net("12-10", "연표", "18년 동안 1.1 하나로 버텼어요", 0,
        "0.9는 1991년, 1.0은 1996년, 1.1은 1997년, 2는 2015년, 3은 2022년에 나왔어요")
X = lambda year: 50 + (year - 1990) * 17.5
f.line(24, 142, 696, 142, "rest", width=3)
for year, name, tone, up in ((1991, "0.9", "bad", True), (1996.4, "1.0", "shared", True), (1997.1, "1.1", "good", False),
                             (2015.4, "2", "main", True), (2022.5, "3", "plan", True)):
    x = X(year); f.line(x, 142, x, 120 if up else 164, tone, width=3)
    f.box(x - 38, 66 if up else 164, 76, 54, name, sub=str(int(year)), tone=tone, size=17)
f.done()

f = Net("12-10", "Host가_생긴_까닭", "주소 하나에 사이트 둘", 0,
        "같은 서버에 물어도 Host가 없으면 기본 서버가, Host에 shop을 적으면 shop이 답해요")
f.match(70, [("Host 없음", "GET /hi HTTP/1.0", "기본 서버", "bad"), ("Host 있음", "GET /hi HTTP/1.0\n[[Host: shop.example.com]]", "shop의 hi", "good")],
        heads=("", "172.28.64.20에 보낸 것", "답한 곳"))
f.done()

f = Net("12-10", "번호의_뜻", "서버는 자기가 아는 버전으로 답해요", 0,
        "1.0이나 1.9로 물어도 nginx는 1.1로 답하고, 앞 숫자가 다른 3.0에는 505로 답해요")
f.match(70, [("뒤가 다름", "GET /hi HTTP/[[1.0]]", "HTTP/1.1 200\n닫음", "good"), ("없는 버전", "GET /hi HTTP/[[1.9]]", "HTTP/1.1 200\n이어 씀", "good"),
             ("앞이 다름", "GET /hi HTTP/[[3.0]]", "505\n모르는 버전", "bad")], heads=("", "보낸 첫 줄", "nginx의 답"))
f.done()

f = Net("12-10", "구간마다", "버전은 구간마다 따로 정해요", 0, "브라우저와 nginx는 HTTP/2로, nginx와 앱은 HTTP/1.1로 말해요")
f.box(24, 80, 150, 76, "브라우저", tone="plain"); f.box(285, 80, 150, 76, "nginx", tone="main"); f.box(546, 80, 150, 76, "앱", tone="plain")
f.arrow(174, 118, 285, 118, "HTTP/2", tone="plan"); f.arrow(435, 118, 546, 118, "HTTP/1.1", tone="good")
f.done()

f = Net("12-10", "쌓인_것", "앞의 것 위에 쌓였어요", 0,
        "0.9의 GET 한 줄 위에 1.0이 헤더와 상태를, 1.1이 Host와 이어 쓰기를, 2가 섞어 보내기를, 3이 QUIC을 더했어요")
for i, (v, t, c) in enumerate((("0.9", "GET 한 줄", "bad"), ("1.0", "+ 상태 코드, 헤더, POST", "shared"), ("1.1", "+ Host, 연결 이어 쓰기, 청크", "good"),
                               ("2", "+ 이진 조각, 섞어 보내기", "main"), ("3", "+ TCP 대신 QUIC", "plan"))):
    y = 66 + i * 50
    f.text(24, y + 26, "HTTP/" + v, 15, c, True); f.box(130, y, 230 + i * 84, 40, t, tone=c, size=15)
f.done()
