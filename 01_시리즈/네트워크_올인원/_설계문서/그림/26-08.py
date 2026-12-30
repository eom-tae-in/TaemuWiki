"""26-08 Ingress와 Gateway API. 값은 _examples/26-08에서 2026-12-25에 본 것이에요(Traefik 3.8.1, Gateway API 1.7)."""
from netfig import Net

f = Net("26-08", "대표", "클러스터의 입구에 선 프록시", 0, "프록시가 규칙을 읽어 두고, 요청의 이름과 경로를 보고 Pod을 골라요")
f.box(300, 66, 176, 44, "HTTPRoute", sub="", tone="shared", size=15); f.arrow(388, 110, 388, 142, tone="shared", dashed=True); f.text(400, 132, "지켜봐요", 13, "shared")
f.box(24, 146, 130, 60, "손님", tone="main", size=15); f.arrow(154, 176, 300, 176, tone="main"); f.text(226, 166, "GET /bikes", 13, "main", True, "middle")
f.box(300, 146, 176, 60, "프록시 Pod", sub="Traefik", tone="plan", size=15)
f.box(556, 132, 140, 40, "대여 Pod", tone="good", size=15); f.box(556, 182, 140, 40, "정산 Pod", tone="rest", size=15)
f.arrow(476, 168, 556, 152, tone="good"); f.arrow(476, 186, 556, 202, tone="rest", dashed=True)
f.done()

f = Net("26-08", "나눠_맡기", "누가 무엇을 적나", 0, "플랫폼 팀은 문을 만들고, 앱 팀은 자기 앱으로 가는 길만 적어요")
f.panel(24, 62, 672, 108, "플랫폼 팀 (이름 공간 front)", "plan")
f.box(44, 100, 190, 52, "GatewayClass", sub="어떤 제품", tone="plan", size=15); f.box(260, 100, 416, 52, "Gateway", sub="포트, 받을 이름, 인증서, 붙을 수 있는 팀", tone="plan", size=15); f.arrow(260, 126, 234, 126, tone="rest")
f.panel(24, 204, 324, 100, "대여 팀", "good"); f.box(44, 240, 284, 46, "HTTPRoute  /bikes", tone="good", size=15); f.arrow(186, 240, 330, 152, tone="good")
f.panel(372, 204, 324, 100, "정산 팀", "main"); f.box(392, 240, 284, 46, "HTTPRoute  /pay", tone="main", size=15); f.arrow(534, 240, 534, 152, tone="main")
f.done()

f = Net("26-08", "한_연결", "연결 하나로 30번 불렀을 때 답한 Pod", 0, "서비스만 있으면 한 Pod이 모두 답하고, 프록시가 있으면 고르게 나뉘어요")
y = f.bars(66, [("서비스만, 대여 하나", 30, "30번", "shared"), ("서비스만, 나머지 둘", 0, "0번", "shared")], 30, x=210, w=420, h=26, gap=8)
f.bars(y + 14, [("프록시, 대여 하나", 9, "9번", "good"), ("프록시, 대여 둘", 9, "9번", "good"), ("프록시, 대여 셋", 9, "9번", "good"), ("프록시, 새 버전", 3, "3번", "plan")], 30, x=210, w=420, h=26, gap=8)
f.done()
