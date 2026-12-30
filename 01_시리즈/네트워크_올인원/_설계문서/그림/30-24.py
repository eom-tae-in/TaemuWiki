"""30-24 장애 HTTP 400. 결과는 _examples/30-24에서 2026-12-25에 본 것이에요(nginx 1.30, 톰캣 11, 스프링 부트 4.2)."""
from netfig import Net

f = Net("30-24", "대표", "대괄호가 든 주소가 멈춘 곳", 0, "대괄호를 그대로 적은 주소는 톰캣이 거절해서 내 코드에 닿지 않아요. 퍼센트로 바꿔 적은 주소는 닿아요")
f.grid(100, [("filter[size]=20", [("통과", "good"), ("400", "bad"), ("안 불림", "rest")]), ("filter%5Bsize%5D=20", [("통과", "good"), ("통과", "good"), ("200", "good")])],
       heads=["nginx", "톰캣", "내 코드"], x=230, w=450, h=46, size=17)
f.done()

f = Net("30-24", "문_셋", "내 코드까지 400을 낼 수 있는 문", 210, "요청은 nginx, 톰캣, 스프링의 확인을 차례로 지나야 내 코드에 닿아요")
for x, name, sub, tone in [(24, "nginx", "쿠키 8KB", "main"), (196, "톰캣", "글자, 머리 8KB", "main"), (368, "스프링", "숫자, JSON", "main"), (540, "내 코드", "나이, 수량", "good")]:
    f.box(x, 92, 146, 74, name, sub=sub, tone=tone, size=18)
for x in (170, 342, 514): f.arrow(x, 129, x + 26, 129, "")
f.done()
