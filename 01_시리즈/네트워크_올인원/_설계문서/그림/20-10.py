"""20-10 API Gateway 제품 비교. KrakenD 3.0.7과 Spring Cloud Gateway 5.1.1의 값은 _examples/20-10 실습에서 2026-12-24에 본 것이에요. AWS API Gateway의 값은 문서로 확인했어요."""
from netfig import Net

f = Net("20-10", "대표", "같은 서비스 앞에 문만 바꿔 세우면", 0, "Spring Cloud Gateway는 404와 토큰을 그대로 넘기고 6초도 기다려요. KrakenD는 404를 500으로 바꾸고 토큰을 버리고 2초에 끊어요. AWS HTTP API는 그대로 넘기고 30초까지 기다려요")
f.grid(76, [("Spring Cloud Gateway", [("404", "good"), ("넘겨요", "good"), ("기다려요", "good")]),
            ("KrakenD", [("500", "bad"), ("버려요", "bad"), ("2초에 500", "bad")]),
            ("AWS HTTP API", [("404", "good"), ("넘겨요", "good"), ("30초까지", "shared")])],
       heads=("없는 주문(404)", "토큰 헤더", "6초 걸리는 답"), x=210, w=486)
f.done()

f = Net("20-10", "맡는_사람", "문을 이루는 셋을 누가 맡나요", 0, "Spring Cloud Gateway는 서버만 빌리고 나머지를 우리가 맡아요. KrakenD는 프로그램이 완성되어 있어요. AWS API Gateway는 규칙만 우리가 적어요")
f.grid(76, [("Spring Cloud Gateway", [("우리", "main"), ("우리 코드", "main"), ("우리", "main")]),
            ("KrakenD", [("우리", "main"), ("완성품", "good"), ("우리", "main")]),
            ("AWS API Gateway", [("우리", "main"), ("AWS", "good"), ("AWS", "good")])],
       heads=("라우팅 규칙", "프로그램", "서버와 늘리기"), x=210, w=486)
f.done()

f = Net("20-10", "버리는_헤더", "KrakenD를 지나 서비스에 닿은 것", 0, "KrakenD는 적어 준 것만 넘겨요. 기본 설정에서는 Authorization과 X-Request-Id와 쿼리가 모두 사라지고 X-Forwarded-For만 새로 붙어요")
f.grid(76, [("Authorization", [("버림", "bad"), ("넘김", "good")]), ("X-Request-Id", [("버림", "bad"), ("넘김", "good")]), ("?ms=300", [("버림", "bad"), ("넘김", "good")]), ("X-Forwarded-For", [("새로 붙임", "main"), ("새로 붙임", "main")])],
       heads=("아무것도 안 적으면", "넘길 이름을 적으면"), x=170, w=526)
f.done()

f = Net("20-10", "모으다_늦으면", "주문은 빠르고 회원은 6초 걸릴 때", 0, "KrakenD는 제한 시간 2초의 85퍼센트인 1.7초까지 기다렸다가 도착한 주문만 담아 200으로 답해요")
f.spans(76, [("주문", [(0, 0.03, "", "good")]), ("회원", [(0, 6, "6초 걸려요", "wait")]), ("손님의 답", [(0, 1.7, "주문만, 200", "shared")])], 6, ticks=(0, 1.7, 6), unit="초")
f.done()

f = Net("20-10", "값의_갈림길", "요청이 얼마나 되면 서버 두 대가 더 쌀까요", 0, "HTTP API가 백만 개에 1달러이고 서버 두 대가 한 달 60달러라고 하면, 한 달 6천만 개에서 값이 같아져요")
f.bars(76, [("한 달 100만 개", 1, "1달러", "good"), ("한 달 1,000만 개", 10, "10달러", "good"), ("한 달 6,000만 개", 60, "60달러", "shared"), ("한 달 2억 5,900만 개", 259, "259달러", "bad")], 259, x=170, w=430)
f.done()
