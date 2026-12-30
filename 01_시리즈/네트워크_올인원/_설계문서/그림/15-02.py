"""15-02 HTTP 인증과 API Key. 값은 _examples/15-01 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1, BCrypt 강도 10)."""
from netfig import Net

f = Net("15-02", "대표", "둘 다 같은 헤더에 실어 보내요", 0, "Basic은 이름과 비밀번호를 글자만 바꿔 보내서 누구나 되돌려요. API Key는 프로그램마다 따로 만든 비밀이라 그것 하나만 폐기할 수 있어요")
f.match(72, [("Basic", "Authorization: Basic\n[[bWluYTptaW5hLXB3]]", "mina:mina-pw", "bad"), ("API Key", "Authorization: Bearer\n[[bike_561a5d…_5ae308…]]", "키 하나만 폐기", "good")], ("방법", "요청 헤더", "새어 나가면"), (120, 340, 150))
f.done()

f = Net("15-02", "확인_시간", "Basic은 요청마다 느린 확인을 해요", 0, "같은 주문을 조회했어요. Basic은 요청마다 비밀번호의 느린 해시를 다시 계산해 77ms, API Key는 3ms예요")
f.spans(80, [("Basic", [(0, 77, "77ms", "bad")]), ("API Key", [(0, 3, "", "good")])], 77, x=130, w=520, ticks=())
f.text(160, 147, "3ms", 14, "good", True)
f.done()

f = Net("15-02", "키의_모양", "키는 세 부분으로 만들어요", 0, "앞머리는 어느 서비스의 키인지, 이름표는 저장소에서 찾을 때, 비밀은 증명할 때 써요. 저장소에는 비밀의 해시만 남겨요")
for x, w, c, a, b, t in ((24, 110, "bike", "앞머리", "찾아내기 쉽게", "plain"), (144, 200, "561a5deaa619", "이름표", "저장소에서 찾기", "main"), (354, 342, "5ae308ea2f5c…10b4455", "비밀", "해시만 저장", "shared")):
    f.box(x, 72, w, 46, c, tone=t, size=15, code=True); f.text(x + w / 2, 142, a, 15, t, True, "middle"); f.text(x + w / 2, 162, b, 14, "rest", False, "middle")
f.done()

f = Net("15-02", "주소에_넣으면", "주소에 넣은 키는 기록에 남아요", 0, "nginx의 기본 기록이에요. 주소에 넣은 키는 글자 그대로 남고, 헤더에 넣은 키는 남지 않아요")
f.match(72, [("주소에 넣음", "GET /me?api_key=\n[[bike_561a5deaa619_5ae30…]]", "키가 보임", "bad"), ("헤더에 넣음", "GET /me", "안 보임", "good")], ("보낸 방법", "서버의 기록", "결과"), (130, 350, 130))
f.done()

f = Net("15-02", "합친_그림", "키의 한살이", 0, "만들 때 한 번만 보여 주고, 해시만 저장하고, 요청마다 범위와 만료를 확인하고, 새면 이름표로 그것만 폐기해요")
for i, (a, b, t) in enumerate((("발급", "한 번만 보임", "main"), ("저장", "해시만", "plan"), ("확인", "범위와 만료", "good"), ("폐기", "그 키만", "bad"))):
    x = 24 + i * 176; f.box(x, 72, 144, 66, a, sub=b, tone=t, size=16)
    if i < 3: f.arrow(x + 147, 105, x + 173, 105, "", tone="rest")
f.done()
