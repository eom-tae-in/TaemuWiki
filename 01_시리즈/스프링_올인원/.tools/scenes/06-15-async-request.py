from anim import Scene

S = Scene(
    "요청 스레드를 일찍 돌려주고 다른 스레드가 응답을 마무리하는 과정",
    "컨트롤러가 Callable을 돌려주면 응답을 열어 둔 채 요청 스레드가 풀로 돌아간다. 작업 스레드가 1초짜리 일을 끝내면 톰캣의 다른 스레드가 같은 주소로 다시 들어와 응답을 쓴다.",
    [(3.0, "① exec-1이 컨트롤러를 불러요. 메뉴판 대신 Callable을 돌려줘요"),
     (2.8, "② startAsync(): 응답을 닫지 않고 열어 둬요"),
     (2.8, "③ 1초짜리 일을 task-1에게 맡겨요"),
     (3.4, "④ exec-1은 풀로 돌아가 다른 손님을 받아요. 응답은 아직이에요"),
     (3.0, "⑤ 결과가 나왔어요! dispatch()로 톰캣을 다시 불러요"),
     (3.6, "⑥ 이번엔 exec-2가 같은 길을 지나 결과로 응답을 써요")],
    h=480, head="스레드를 일찍 돌려줘요")

S.box(24, 190, 96, 60, "손님", None, "ink", size=15)
S.box(24, 262, 96, 34, "기다리는 중", None, "warn", on=(1, 5), size=12)
S.box(24, 262, 96, 34, "받았어요!", None, "ok", on=(6, 6), size=12)
S.panel(160, 74, 200, 336, "톰캣 스레드 풀")
S.box(180, 108, 160, 56, "exec-1", "쉬는 중", "aux", size=14)
S.box(180, 108, 160, 56, "exec-1", "메뉴 요청 처리", "flow", on=(1, 3), size=14)
S.box(180, 108, 160, 56, "exec-1", "다른 손님 응대", "ok", on=(4, 6), size=14)
S.box(180, 184, 160, 56, "exec-2", "쉬는 중", "aux", size=14)
S.box(180, 184, 160, 56, "exec-2", "응답 쓰기", "flow", on=(6, 6), size=14)
S.box(180, 320, 160, 66, "열어 둔 응답", "AsyncContext", "warn", on=(2, 5), size=14, dash=True)
S.box(180, 320, 160, 66, "응답 완료", "200 · 메뉴판", "ok", on=(6, 6), size=14)
S.box(410, 100, 170, 72, "MenuController", "return Callable", "aux", size=14)
S.box(410, 100, 170, 72, "MenuController", "return Callable", "ok", on=(1, 1), size=14)
S.box(410, 320, 170, 66, "WebAsyncManager", "결과를 맡아 두는 곳", "aux", size=14)
S.box(410, 320, 170, 66, "WebAsyncManager", "startAsync()", "warn", on=(2, 2), size=14)
S.box(410, 320, 170, 66, "WebAsyncManager", "결과: 메뉴판", "ok", on=(5, 6), size=14)
S.panel(620, 74, 156, 336, "작업 스레드 풀")
S.box(636, 184, 124, 60, "task-1", "쉬는 중", "aux", size=14)
S.box(636, 184, 124, 60, "task-1", "1초짜리 일", "bad", on=(3, 5), size=14)
S.bar(636, 256, 124, 14, "bad", on=(4, 5), grow=4)
S.dot([(120, 206), (180, 136)], 1, "flow", "요청", start=0.0, end=0.35)
S.dot([(340, 136), (410, 136)], 1, "flow", "부르기", start=0.4, end=0.65)
S.dot([(410, 154), (340, 154)], 1, "ok", "Callable", start=0.7, end=0.95)
S.dot([(260, 164), (410, 340)], 2, "ok", "Callable", start=0.05, end=0.55)
S.dot([(580, 340), (690, 244)], 3, "ok", "Callable", start=0.05, end=0.65)
S.dot([(650, 244), (550, 330)], 5, "ok", "메뉴판", start=0.0, end=0.45)
S.dot([(410, 352), (300, 240)], 5, "warn", "dispatch", start=0.5, end=0.9)
S.dot([(410, 352), (260, 240)], 6, "ok", "메뉴판", start=0.05, end=0.4)
S.dot([(180, 340), (72, 250)], 6, "ok", "200", start=0.5, end=0.85)
