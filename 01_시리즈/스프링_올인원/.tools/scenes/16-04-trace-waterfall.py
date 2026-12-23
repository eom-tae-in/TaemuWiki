from anim import Scene

S = Scene(
    "요청 하나가 두 서비스를 지나며 폭포 그래프가 되는 과정",
    "주문 서비스가 요청을 받으면 루트 span이 시작된다. 메뉴 서비스를 부를 때 클라이언트 span이 생기고 traceparent 헤더로 추적 번호가 전해져 메뉴 서비스의 서버 span이 안쪽에 쌓인다. "
    "이어서 음료 추출과 원두 갈기 span이 붙고 모두 같은 추적 번호로 묶인다.",
    [(3.0, "① 주문 서비스가 요청을 받아요. 루트 span이 시작돼요"),
     (3.0, "② 메뉴 서비스를 불러요. 부르는 쪽에도 span이 생겨요"),
     (3.6, "③ traceparent 헤더가 추적 번호를 실어 날라요. 메뉴 span이 안쪽에!"),
     (3.2, "④ 음료 추출, 그 안의 원두 갈기가 계단처럼 붙어요"),
     (3.6, "⑤ 폭포 완성! 어디서 시간을 썼는지 한눈에 보여요")],
    h=500, head="147ms는 어디에 쓰였을까요?")

X0, SC = 250, 3.4
S.box(24, 78, 170, 52, "cafe-order", "주문 서비스", "flow", size=15)
S.box(330, 78, 170, 52, "cafe-menu", "메뉴 서비스", "warn", size=15)
S.box(560, 78, 216, 52, "traceId 2db6d657…", "모두 같은 번호", "ok", on=(1, 5), size=14)
S.panel(24, 160, 752, 270, "시간 →")
for ms in (0, 50, 100, 147):
    S.text(X0 + ms * SC, 182, f"{ms}ms", 11, "aux")
    S.line(X0 + ms * SC, 188, X0 + ms * SC, 420, "aux", dash=True, width=0.6)
B = [(1, 0, 147, "flow", "http post /orders/{name}", "147ms"), (2, 45, 76, "flow", "http get (부르는 쪽)", "76ms"), (3, 58, 30, "warn", "http get /menus/{name}", "30ms"),
     (4, 122, 21, "flow", "음료 추출", "21ms"), (4, 126, 7, "flow", "원두 갈기", "7ms")]
for k, (st, s, d, c, n, t) in enumerate(B):
    y = 200 + k * 44
    ind = [0, 14, 28, 14, 28][k]
    S.text(38 + ind, y + 20, n, 12, "warn" if c == "warn" else "ink", "start", True, on=(st, 5))
    S.bar(X0 + s * SC, y, max(d * SC, 24), 30, c, t if d > 10 else None, on=(st, 5), grow=st)
    if d <= 10:
        S.text(X0 + s * SC + 32, y + 20, t, 12, "flow", "start", True, on=(st, 5))
S.dot([(10, 104), (60, 104)], 1, "flow", "요청", start=0.05, end=0.5)
S.dot([(194, 96), (330, 96)], 3, "ok", "traceparent", start=0.05, end=0.5)
S.dot([(330, 114), (194, 114)], 3, "warn", "라떼", start=0.6, end=0.95)
S.text(X0 + 88 * SC + 12, 200 + 2 * 44 + 20, "← 네트워크 등 46ms", 12, "bad", "start", True, on=(5, 5))
