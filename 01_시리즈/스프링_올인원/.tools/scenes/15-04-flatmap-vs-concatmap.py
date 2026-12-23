from anim import Scene

S = Scene(
    "flatMap, concatMap, flatMapSequential의 순서와 시간 비교",
    "걸리는 시간이 300, 100, 200, 50밀리초인 네 주문을 세 방법으로 처리한다. flatMap은 동시에 만들고 끝나는 순서대로 나와 300밀리초, concatMap은 하나씩 만들어 652밀리초, "
    "flatMapSequential은 동시에 만들되 순서를 지켜 내보내 302밀리초가 걸린다.",
    [(3.0, "① 주문 네 개. 만드는 시간이 300 · 100 · 200 · 50ms로 달라요"),
     (4.4, "② flatMap: 다 같이 만들고, 끝나는 대로 나와요. 4 → 2 → 3 → 1"),
     (5.2, "③ concatMap: 하나가 끝나야 다음을 시작해요. 순서는 지키지만 느려요"),
     (4.4, "④ flatMapSequential: 다 같이 만들되 출구에서 순서를 기다려요")],
    h=500, head="같은 주문, 세 가지 순서")

T = [300, 100, 200, 50]
S.text(24, 88, "시간 (ms)", 12, "aux", "start")
X0, SC = 190, 0.72
for ms in range(0, 700, 100):
    x = X0 + ms * SC
    S.text(x, 88, str(ms), 11, "aux")
    S.line(x, 96, x, 404, "aux", dash=True, width=0.6)
COL = ["flow", "warn", "bad", "ok"]
LANE = [("flatMap", 104, 2, [0, 0, 0, 0], T, "4 → 2 → 3 → 1", "300ms"), ("concatMap", 208, 3, [0, 300, 400, 600], T, "1 → 2 → 3 → 4", "652ms"),
        ("flatMap\nSequential", 312, 4, [0, 0, 0, 0], T, "1 → 2 → 3 → 4", "302ms")]
for name, y, st, starts, dur, order, total in LANE:
    S.box(24, y, 150, 88, name, "순서 상관없이" if st == 2 else "하나씩 차례로" if st == 3 else "동시에 + 순서대로", "aux", size=14)
    S.box(24, y, 150, 88, name, "순서 상관없이" if st == 2 else "하나씩 차례로" if st == 3 else "동시에 + 순서대로", "ok", on=(st, st), size=14)
    for k in range(4):
        S.bar(X0 + starts[k] * SC, y + 2 + k * 21, dur[k] * SC, 17, COL[k], str(k + 1), on=(st, 4), size=11, grow=None)
    if st == 4:
        for k in (1, 2, 3):
            S.line(X0 + dur[k] * SC, y + 10 + k * 21, X0 + 300 * SC, y + 10 + k * 21, COL[k], on=(4, 4), dash=True)
        S.text(X0 + 308 * SC, y + 50, "1번을 기다렸다 나가요", 12, "aux", "start", on=(4, 4))
    ox = X0 + 480 * SC if st != 3 else X0 + 20
    if st == 3:
        S.box(X0 + 4, y + 46, 200, 38, order, total, "ok", on=(3, 4), size=13)
    else:
        S.box(X0 + 520 * SC, y + 22, 200, 44, order, total, "ok" if st == 4 else "warn", on=(st, 4), size=14)
for k in range(4):
    S.box(230 + k * 130, 180 if k % 2 == 0 else 180, 116, 70, f"주문 {k + 1}", f"{T[k]}ms", COL[k], on=(1, 1), size=16)
