"""12-06 콘텐츠 협상과 본문 형식. 값은 _examples/12-06에서 Spring Boot 4.2.1, curl 8.5, Chromium 159로 본 것이에요."""
from netfig import Net

BODY = '{"bike":123,"note":"브레이크 고장"}'

# 대표
f = Net("12-06", "대표", "본문은 같은데 이름표만 달라요", 0,
        "같은 JSON을 text/plain으로 보내면 415, application/json으로 보내면 200이에요")
f.match(70, [("이름표 없이 fetch", "Content-Type: [[text/plain]];…\n" + BODY, "415\n못 읽는 형식", "bad"),
             ("이름표를 적음", "Content-Type: [[application/json]]\n" + BODY, "200", "good")],
        heads=("자바스크립트", "보낸 요청", "앱의 답"))
f.done()

# 4.2 Accept
f = Net("12-06", "받고_싶은_형식", "같은 주소가 원하는 모양으로 답해요", 0,
        "Accept가 application/json이면 JSON 75바이트, text/csv이면 CSV 40바이트, application/xml만 적으면 406이에요")
f.match(70, [("JSON", "GET /stations\nAccept: [[application/json]]", "JSON\n75바이트", "main"),
             ("CSV", "GET /stations\nAccept: [[text/csv]]", "CSV\n40바이트", "good"),
             ("XML만", "GET /stations\nAccept: [[application/xml]]", "406\n없는 형식", "bad")],
        heads=("받고 싶은 것", "보낸 요청", "앱의 답"))
f.done()

# 4.3 세 가지 모양
f = Net("12-06", "세_가지_모양", "같은 신고를 담는 세 가지 모양", 0,
        "폼은 69바이트, JSON은 41바이트, 멀티파트는 272바이트예요")
f.match(70, [("폼", "bike=123&note=%EB%B8%8C%EB\n%A0%88%EC%9D%B4%ED%81%AC+…", "69바이트", "shared"),
             ("JSON", BODY, "41바이트", "good"),
             ("멀티파트", "--경계\n…name=\"bike\"\n\n123\n--경계\n…", "272바이트", "plan")],
        heads=("모양", "본문", "크기"))
f.done()

# 5.1 멀티파트
f = Net("12-06", "멀티파트_구조", "멀티파트는 작은 메시지를 이어 붙인 것이에요", 0,
        "경계 줄로 나뉜 조각마다 자기 헤더와 빈 줄과 내용이 있고, 마지막 경계에는 --가 더 붙어요")
f.message(62, [("경계", "", "--…mMZr", "rest"),
               ("글자 조각", "이름은 bike", "Content-Disposition: form-data; name=\"bike\"\n\n123", "good"),
               ("경계", "", "--…mMZr", "rest"),
               ("파일 조각", "종류와 이름이 더 있어요", "…; name=\"photo\"; filename=\"s.jpg\"\nContent-Type: image/jpeg\n\n12345", "main"),
               ("끝 경계", "", "--…mMZr[[--]]", "shared")])
f.done()

# 6.1 사진의 크기
f = Net("12-06", "사진의_크기", "사진을 JSON에 넣으면 3분의 1이 불어나요", 0,
        "900,000바이트 사진이 멀티파트로는 900,298바이트, base64로 JSON에 넣으면 1,200,023바이트예요")
f.bars(70, [("원본 사진", 900000, "900,000", "rest"), ("멀티파트", 900298, "900,298", "good"),
            ("JSON 속 base64", 1200023, "1,200,023바이트", "bad")], 1200023, w=380)
f.done()

# 6.2 큰 숫자
f = Net("12-06", "큰_숫자", "자바스크립트는 큰 번호를 다르게 읽어요", 0,
        "9007199254740993이라는 숫자를 자바스크립트가 읽으면 9007199254740992가 되고, 따옴표로 감싸면 그대로예요")
f.match(70, [("숫자로", "\"id\": 900719925474099[[3]]", "…740992\n다른 번호", "bad"),
             ("글자로", "\"id\": [[\"]]9007199254740993[[\"]]", "…740993\n그대로", "good")],
        heads=("서버가 보낸", "JSON", "브라우저가 읽은 값"))
f.done()

# 7
f = Net("12-06", "읽고_고르기", "들어올 때 한 번, 나갈 때 한 번 이름표를 봐요", 0,
        "요청의 Content-Type을 못 읽으면 415, 읽어서 처리한 뒤 Accept에 맞는 형식이 없으면 406, 있으면 응답에 Content-Type을 적어요")
for x, n, s, t in ((24, "Content-Type을 봄", "읽을 수 있나?", "main"), (260, "처리", "앱이 할 일", "plain"), (496, "Accept를 봄", "줄 수 있나?", "main")):
    f.box(x, 66, 200, 60, n, sub=s, tone=t, size=15)
f.arrow(224, 96, 260, 96, ""); f.arrow(460, 96, 496, 96, "")
f.box(24, 176, 200, 44, "415", tone="bad"); f.arrow(124, 126, 124, 176, "아니요", tone="bad")
f.box(496, 176, 96, 44, "406", tone="bad"); f.arrow(544, 126, 544, 176, "아니요", tone="bad")
f.box(604, 176, 92, 44, "200", tone="good"); f.arrow(650, 126, 650, 176, "네", tone="good")
f.done()
