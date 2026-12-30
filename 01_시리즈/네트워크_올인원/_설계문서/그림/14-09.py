"""14-09 HSTS와 Mixed Content. 값은 _examples/14-09 실습에서 2026-12-24에 본 것이에요(Chrome 161, nginx 1.29.8)."""
from netfig import Net

f = Net("14-09", "대표", "기억해 두면 평문이 한 번도 안 나가요", 0, "http://example.com을 열어요. HSTS가 없으면 첫 요청이 평문으로 나가고 301을 받아 https로 다시 가요. 있으면 브라우저가 안에서 https로 바꿔 바로 가요")
for y, name, tone in ((72, "HSTS 없음", "bad"), (196, "HSTS 있음", "good")):
    f.text(24, y + 48, name, 16, tone, True)
    f.box(150, y, 150, 100, "브라우저", sub="" if tone == "bad" else "안에서 307", tone="now", size=16); f.box(546, y, 150, 100, "서버", tone="main", size=16)
f.arrow(304, 92, 542, 92, "http, 엿볼 수 있음", tone="bad"); f.arrow(542, 120, 304, 120, "", tone="rest"); f.text(423, 136, "301", 13, "rest", False, "middle"); f.arrow(304, 160, 542, 160, "https", tone="good")
f.arrow(304, 246, 542, 246, "https", tone="good")
f.done()

O, X = ("보임", "good"), ("막힘", "bad")
f = Net("14-09", "섞인_것", "https 화면에 http가 섞이면", 0, "그림은 브라우저가 https로 올려서 보여요. 스크립트, 끼운 화면, fetch는 막혀요. upgrade-insecure-requests를 적으면 넷 다 https로 올려서 돼요")
f.grid(82, [("그림", (("https로 올림", "good"), ("https로 올림", "good")))] + [(n, (X, ("https로 올림", "good"))) for n in ("스크립트", "끼운 화면", "fetch")], ("그냥", "upgrade-insecure-requests"), 150, 546)
f.done()

f = Net("14-09", "인증서_오류", "HSTS가 있으면 무시하고 갈 수 없어요", 0, "아무도 보증하지 않는 인증서를 내미는 서버를 열었어요. HSTS를 모르는 이름은 계속하기 링크가 있고, 기억한 이름은 없어요")
f.match(72, [("HSTS 없음", "NET::ERR_CERT_AUTHORITY_INVALID", "계속하기 있음", "bad"), ("HSTS 있음", "NET::ERR_CERT_AUTHORITY_INVALID", "계속하기 없음", "good")], ("기억", "화면의 오류", "사용자는"), (124, 370, 120))
f.done()

f = Net("14-09", "늘리기", "기간은 조금씩 늘려요", 0, "max-age를 300초, 604800초, 2592000초, 31536000초로 늘려요. 5분, 한 주, 한 달, 한 해예요. 단계마다 그 기간만큼 지켜봐요")
for x, a, b, t in ((24, "5분", "300", "plain"), (200, "한 주", "604800", "plain"), (376, "한 달", "2592000", "main"), (552, "한 해", "31536000", "good")):
    f.box(x, 74, 144, 64, a, sub=b, tone=t, size=16)
    if x < 552: f.arrow(x + 147, 106, x + 173, 106, "", tone="rest")
f.done()

f = Net("14-09", "합친_그림", "http가 사라지는 두 자리", 0, "주소창과 링크의 http는 HSTS가 브라우저 안에서 https로 바꿔요. 화면 안에 적힌 http는 브라우저가 올리거나 막아요")
f.box(24, 74, 200, 64, "주소창, 링크의 http", sub="화면을 열 때", tone="plain", size=15); f.box(286, 74, 200, 64, "HSTS", sub="안에서 https로", tone="good", size=16)
f.box(24, 154, 200, 64, "화면 안의 http", sub="그림, 스크립트, fetch", tone="plain", size=15); f.box(286, 154, 200, 64, "Mixed Content", sub="올리거나 막음", tone="plan", size=16)
f.box(548, 74, 148, 144, "https만", tone="main", size=17)
for y in (106, 186): f.arrow(228, y, 282, y, "", tone="rest"); f.arrow(490, y, 544, y, "", tone="rest")
f.done()
