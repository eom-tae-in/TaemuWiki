"""14-02 주소창에 URL을 입력하면. 값은 _examples/14-02 실습에서 2026-12-24에 본 것이에요(Chrome 161, 왕복 50ms)."""
from netfig import Net

f = Net("14-02", "대표", "첫 그림까지 왕복이 다섯 번이에요", 0, "왕복 50ms인 서버를 처음 열었어요. DNS, TCP, TLS, HTML, 화면에 쓸 파일이 차례로 한 왕복씩 걸려서 308ms에 첫 그림이 보여요")
y = f.spans(76, [("DNS", [(3, 51, "48", "shared")]), ("TCP", [(51, 105, "54", "main")]), ("TLS", [(105, 165, "60", "plan")]), ("HTML", [(166, 219, "53", "good")]), ("CSS, JS, 그림", [(228, 287, "59", "good")])], 320, x=150, w=546, ticks=(0, 100, 200, 300))
f.shapes.append(f'<path d="M{150 + 308 * 546 / 320:g} 70V290" stroke="#C2410C" stroke-width="2" stroke-dasharray="5 4"/>')
f.text(150 + 308 * 546 / 320 - 8, 92, "첫 그림 308ms", 14, "shared", True, "end")
f.done()

f = Net("14-02", "주소_읽기", "적은 대로 보내지 않아요", 0, "브라우저는 주소를 표준대로 고쳐 읽어요. 대문자를 소문자로, 기본 포트를 지우고, 한글 이름과 경로를 바꿔 써요")
f.match(72, [("대문자와 기본 포트", "[[HTTPS]]://[[WWW]].example.com[[:443]]/", "www.example.com/", "good"), ("한글 경로", "https://www.example.com/[[자전거]]", "/%EC%9E%90%EC…", "good"), ("한글 이름", "https://[[예시.kr]]/", "xn--vv4b11d.kr", "good")], ("", "적은 것", "보내는 것"), (142, 320, 164))
f.done()

f = Net("14-02", "https_먼저", "http로 적어도 https로 먼저 가요", 0, "http://example.com/을 열었는데 서버에는 http 요청이 한 번도 오지 않았어요. 크롬이 https로 바꿔서 물었고, www로 가라는 301을 받아 한 번 더 갔어요")
f.box(24, 82, 190, 60, "적은 주소", sub="http://example.com/", tone="plain", size=15); f.arrow(217, 112, 252, 112, "", tone="main")
f.box(256, 82, 196, 60, "https로 바꿔 물음", sub="301, www로 가세요", tone="shared", size=15); f.arrow(455, 112, 490, 112, "", tone="good")
f.box(494, 82, 202, 60, "200", sub="https://www.example.com/", tone="good", size=15)
f.done()

f = Net("14-02", "다시_열기", "두 번째부터는 건너뛰는 것이 많아요", 0, "처음은 291ms, 같은 사이트의 다른 화면은 73ms, 다시 연 화면은 66ms, 뒤로 가기는 18ms예요")
f.bars(72, [("처음", 291, "291ms", "bad"), ("다른 화면", 73, "73ms  연결과 파일을 다시 씀", "main"), ("다시", 66, "66ms  안 바뀌었는지만 물어봄", "main"), ("뒤로 가기", 18, "18ms  화면째 꺼냄", "good")], 291, x=124, w=470)
f.done()

f = Net("14-02", "답의_종류", "받은 것마다 다르게 다뤄요", 0, "이름표가 글자라면 태그도 글자로 보여 주고, 첨부 표시가 있으면 내려받고, 204면 보던 화면을 그대로 둬요")
f.match(72, [("글자 이름표", "Content-Type: [[text/plain]]", "태그까지 글자로", "main"), ("첨부 표시", "Content-Disposition: [[attachment]]; …", "파일로 내려받음", "shared"), ("내용 없음", "HTTP/2 [[204]]", "보던 화면 그대로", "rest"), ("이름표 없음", "(Content-Type 없음)", "내용을 보고 짐작", "bad")], ("", "서버의 답", "브라우저"), (116, 350, 166))
f.done()

f = Net("14-02", "합친_그림", "엔터에서 화면까지", 0, "주소를 고쳐 읽고, 이미 가진 것이 있는지 보고, 없으면 연결해서 받고, 종류를 본 뒤 화면을 바꿔요")
for x, a, b, tone in ((24, "주소 읽기", "검색어인지도", "plain"), (200, "가진 것 보기", "캐시, 연결, HSTS", "good"), (376, "받아 오기", "DNS부터 HTTP까지", "main"), (552, "종류 보기", "화면, 파일, 그대로", "shared")):
    f.box(x, 76, 144, 62, a, sub=b, tone=tone, size=15)
    if x < 552: f.arrow(x + 147, 107, x + 173, 107, "", tone="rest")
f.arrow(624, 142, 624, 176, "", tone="good"); f.box(424, 180, 272, 58, "화면 바꾸기", sub="이때 주소창이 바뀌고 그리기 시작", tone="good", size=15)
f.done()
