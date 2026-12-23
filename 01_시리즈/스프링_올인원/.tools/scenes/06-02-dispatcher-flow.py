from anim import Scene

S = Scene(
    "요청 하나가 DispatcherServlet의 부서들을 도는 과정",
    "요청이 DispatcherServlet에 도착하면 HandlerMapping이 담당 메서드를 찾고, 인터셉터의 앞 체크를 지나, 어댑터가 컨트롤러를 부르고 메시지 변환기가 JSON을 쓴다. "
    "그다음 인터셉터의 뒤 체크, 예외와 뷰 처리, 마무리 체크를 거쳐 응답이 나간다.",
    [(2.6, "① 필터를 지난 요청이 창구(DispatcherServlet)에 도착해요"),
     (3.0, "② 매핑 부서: 이 주소는 누가 맡나요? MenuController#find예요"),
     (2.6, "③ 인터셉터의 앞 체크(preHandle)를 등록한 순서대로 지나요"),
     (2.6, "④ 이 메서드를 부를 줄 아는 어댑터를 골라요"),
     (3.8, "⑤ 어댑터가 인자를 만들어 컨트롤러를 부르고, 변환기가 JSON을 써요"),
     (2.6, "⑥ 뒤 체크(postHandle)는 거꾸로 돌아요. 예외가 났으면 건너뛰어요"),
     (2.8, "⑦ 예외가 있으면 처리 담당에게, 화면이 있으면 뷰에게 물어요"),
     (3.0, "⑧ 마무리 체크(afterCompletion)를 하고 응답이 나가요")],
    h=470, head="요청 한 통이 도는 길")

S.box(24, 206, 84, 56, "손님", None, "ink", size=15)
S.box(170, 184, 170, 100, "DispatcherServlet", "창구 하나가 모두 받아요", "flow", size=15)
D = [(2, 420, 76, "HandlerMapping", "담당 찾기"), (3, 420, 146, "인터셉터", "앞 체크"), (4, 420, 216, "HandlerAdapter", "부르는 법을 아는 사람"), (7, 420, 330, "예외 처리 · View", "문제나 화면이 있을 때")]
for n, x, y, a, b in D:
    S.box(x, y, 180, 56, a, b, "aux", size=14)
    S.box(x, y, 180, 56, a, b, "ok" if n != 3 else "flow", on=(n, n), size=14)
S.box(420, 146, 180, 56, "인터셉터", "뒤 체크 (거꾸로)", "flow", on=(6, 6), size=14)
S.box(420, 146, 180, 56, "인터셉터", "마무리 (거꾸로)", "flow", on=(8, 8), size=14)
S.box(420, 216, 180, 56, "HandlerAdapter", "부르는 중", "ok", on=(5, 5), size=14)
S.box(650, 130, 126, 70, "MenuController", "find(\"라떼\")", "aux", size=13)
S.box(650, 130, 126, 70, "MenuController", "find(\"라떼\")", "ok", on=(5, 5), size=13)
S.box(650, 240, 126, 70, "메시지 변환기", "객체 → JSON", "aux", size=13)
S.box(650, 240, 126, 70, "메시지 변환기", "객체 → JSON", "ok", on=(5, 5), size=13)
S.text(255, 314, "요청 꼬리표", 12, "aux")
S.box(170, 324, 170, 40, "MenuController#find", None, "warn", on=(2, 8), size=13)
S.text(24, 290, "GET /api/menus/라떼", 12, mono=True, anchor="start")

S.dot([(108, 234), (170, 234)], 1, "flow", "요청", start=0.1, end=0.8)
S.dot([(340, 210), (420, 104)], 2, "flow", "누가?", start=0.02, end=0.4)
S.dot([(420, 104), (340, 210)], 2, "ok", "find!", start=0.5, end=0.9)
S.dot([(340, 220), (420, 174), (340, 220)], 3, "flow", "통과?", start=0.05, end=0.9)
S.dot([(340, 240), (420, 244), (340, 240)], 4, "flow", "할 줄 알아?", start=0.05, end=0.9)
S.dot([(340, 240), (510, 244), (713, 165)], 5, "flow", "라떼", start=0.0, end=0.4)
S.dot([(713, 165), (713, 275)], 5, "ok", "Menu", start=0.44, end=0.62)
S.dot([(713, 275), (510, 244), (340, 240)], 5, "ok", "{JSON}", start=0.66, end=0.95)
S.dot([(340, 220), (420, 174), (340, 220)], 6, "flow", "확인", start=0.05, end=0.9)
S.dot([(340, 260), (420, 358), (340, 260)], 7, "flow", "예외 있어?", start=0.05, end=0.9)
S.dot([(340, 220), (420, 174), (340, 220)], 8, "flow", "끝!", start=0.0, end=0.45)
S.dot([(170, 248), (108, 248)], 8, "ok", "200", start=0.5, end=0.9)
