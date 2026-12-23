from anim import Scene

S = Scene(
    "예외가 처리해 줄 사람을 찾아 리졸버를 내려가는 과정",
    "컨트롤러에서 난 예외는 DispatcherServlet이 잡아 리졸버들에게 차례로 묻는다. 기록 담당은 적기만 하고 넘긴다. ExceptionHandler, ResponseStatus, 스프링 기본 처리 순서로 묻고, "
    "아무도 못 잡으면 컨테이너가 /error로 다시 보내 BasicErrorController가 응답을 만든다.",
    [(3.0, "① 모카가 없어요! 예외를 DispatcherServlet이 잡아요"),
     (3.0, "② 기록 담당은 적어 두기만 하고 다음 사람에게 넘겨요"),
     (3.6, "③ @ExceptionHandler: 그 컨트롤러 안을 먼저, 없으면 advice를 봐요. 찾으면 끝!"),
     (3.0, "④ 못 찾았다면: @ResponseStatus가 붙어 있나요?"),
     (3.0, "⑤ 그것도 아니면: 405, 400 같은 스프링 자신의 예외인가요?"),
     (3.2, "⑥ 아무도 못 잡으면 컨테이너가 500으로 정하고 /error로 다시 보내요"),
     (3.2, "⑦ BasicErrorController가 ②의 기록을 읽어 응답을 만들어요")],
    h=500, head="예외는 누가 맡나요?")

S.box(24, 80, 150, 60, "MenuController", "find(\"모카\")", "bad", size=14)
S.box(24, 200, 150, 60, "Dispatcher\nServlet", None, "flow", size=14)
S.panel(230, 70, 300, 362, "HandlerExceptionResolver")
R = [(2, 104, "DefaultErrorAttributes", "기록만 하고 넘기기"), (3, 180, "ExceptionHandler…Resolver", "@ExceptionHandler 찾기"),
     (4, 256, "ResponseStatus…Resolver", "@ResponseStatus 보기"), (5, 332, "DefaultHandler…Resolver", "스프링 예외 → 4xx")]
for n, y, a, b in R:
    S.box(250, y, 260, 60, a, b, "aux", size=13)
    S.box(250, y, 260, 60, a, b, "ok" if n == 3 else "warn", on=(n, n), size=13)
S.arrow(380, 164, 380, 180, "aux"); S.arrow(380, 240, 380, 256, "aux"); S.arrow(380, 316, 380, 332, "aux")
S.box(590, 104, 186, 60, "수첩 (요청 속성)", "MenuNotFoundException", "warn", on=(2, 7), size=13)
S.box(590, 180, 186, 60, "404 메뉴가 없어요", "handler가 만든 응답", "ok", on=(3, 3), size=14)
S.box(590, 332, 186, 60, "여기까지 못 잡으면…", None, "aux", on=(5, 5), size=13, dash=True)
S.box(590, 256, 186, 60, "톰캣", "500 · /error로 다시", "bad", on=(6, 7), size=14)
S.box(24, 332, 150, 60, "BasicError\nController", None, "ok", on=(7, 7), size=14)
S.dot([(99, 140), (99, 200)], 1, "bad", "모카 없음!", start=0.15, end=0.8)
S.dot([(174, 230), (250, 134)], 2, "bad", "예외", start=0.0, end=0.4)
S.dot([(510, 134), (590, 134)], 2, "warn", "적기", start=0.5, end=0.85)
S.dot([(380, 150), (380, 210)], 3, "bad", "예외", start=0.0, end=0.3)
S.dot([(510, 210), (590, 210)], 3, "ok", "제가 할게요", start=0.45, end=0.85)
S.dot([(380, 210), (380, 286)], 4, "bad", "예외", start=0.05, end=0.6)
S.dot([(380, 286), (380, 362)], 5, "bad", "예외", start=0.05, end=0.6)
S.dot([(510, 362), (683, 316)], 6, "bad", "예외", start=0.05, end=0.6)
S.dot([(590, 286), (174, 362)], 7, "flow", "/error", start=0.0, end=0.4)
S.dot([(590, 150), (174, 350)], 7, "warn", "기록", start=0.45, end=0.85)
