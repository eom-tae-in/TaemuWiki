from anim import Scene

S = Scene(
    "publishOn과 subscribeOn이 어느 스레드를 바꾸는지",
    "스케줄러가 없으면 모두 구독한 스레드에서 돈다. publishOn은 그 아래쪽만 바꾸고, subscribeOn은 구독 신호를 타고 올라가 소스부터 전체를 바꾼다. 둘을 함께 쓰면 소스부터는 subscribeOn, publishOn 아래부터는 그 스케줄러다.",
    [(3.0, "① 아무것도 없으면 구독한 스레드(main)가 다 해요"),
     (3.4, "② publishOn은 자기 아래쪽만 바꿔요"),
     (3.8, "③ subscribeOn은 구독 신호를 타고 올라가 소스부터 전부 바꿔요"),
     (3.8, "④ 둘 다: 소스부터는 boundedElastic, publishOn 뒤는 parallel")],
    h=440, head="누가 일하나요?")

N = [(24, "① 소스"), (204, "② map A"), (464, "③ map B"), (644, "④ 구독자")]
TH = {1: ["main"] * 4, 2: ["main", "main", "parallel", "parallel"], 3: ["boundedElastic"] * 4, 4: ["boundedElastic", "boundedElastic", "parallel", "parallel"]}
CO = {"main": "aux", "parallel": "flow", "boundedElastic": "ok"}
for st in range(1, 5):
    for k, (x, n) in enumerate(N):
        S.box(x, 150, 132, 96, n, TH[st][k], CO[TH[st][k]], on=(st, st), size=16)
S.arrow(156, 198, 204, 198, "aux"); S.arrow(336, 198, 464, 198, "aux"); S.arrow(596, 198, 644, 198, "aux")
for st in (2, 4):
    S.box(352, 168, 96, 60, "publishOn", "parallel", "flow", on=(st, st), size=12)
for st in (3, 4):
    S.box(540, 290, 236, 56, "subscribeOn(boundedElastic)", "맨 끝에 두어도", "ok", on=(st, st), size=13)
S.text(24, 116, "실행 스레드", 13, "aux", "start", True)
for k, (n, c) in enumerate([("main", "aux"), ("parallel", "flow"), ("boundedElastic", "ok")]):
    S.box(130 + k * 150, 96, 138, 30, n, None, c, size=12)
for st in range(1, 5):
    if st in (3, 4):
        S.dot([(658, 318), (480, 278), (90, 278), (90, 246)], st, "ok", "구독 신호", start=0.0, end=0.42)
        S.dot([(90, 134), (270, 134), (530, 134), (710, 134)], st, "warn", "라떼", start=0.5, end=0.95)
    else:
        S.dot([(90, 134), (270, 134), (530, 134), (710, 134)], st, "warn", "라떼", start=0.15, end=0.9)
