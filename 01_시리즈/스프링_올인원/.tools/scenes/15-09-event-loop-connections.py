from anim import Scene

S = Scene(
    "연결마다 담당 이벤트 루프가 정해지는 과정",
    "연결 여섯 개가 이벤트 루프 네 개에 돌아가며 배정된다. 한 연결의 요청은 언제나 같은 루프가 처리한다. 한 루프가 블로킹되면 그 루프에 배정된 연결이 모두 멈춘다.",
    [(3.8, "① 연결이 들어오면 루프에 돌아가며 배정해요"),
     (4.0, "② 한 연결의 요청은 언제나 같은 루프가 처리해요"),
     (4.2, "③ 루프 4가 막히면, 그 루프에 배정된 1번과 5번이 함께 멈춰요")],
    h=500, head="연결마다 담당이 있어요")

A = [4, 2, 3, 1, 4, 2]
LY = {1: 88, 2: 170, 3: 252, 4: 334}
CY = [80 + k * 56 for k in range(6)]
for k in range(6):
    dead = A[k] == 4
    S.box(24, CY[k], 190, 46, f"연결 {k + 1}", "손님 테이블", "aux", on=(1, 1), size=14)
    S.box(24, CY[k], 190, 46, f"연결 {k + 1}", "요청 3개", "flow", on=(2, 2), size=14)
    S.box(24, CY[k], 190, 46, f"연결 {k + 1}", "기다리는 중…" if dead else "잘 돼요", "bad" if dead else "ok", on=(3, 3), size=14)
    S.line(214, CY[k] + 23, 540, LY[A[k]] + 33, "aux", on=(1, 2) if dead else None)
    if dead:
        S.line(214, CY[k] + 23, 540, LY[4] + 33, "bad", on=(3, 3), width=2.4)
for n, y in LY.items():
    S.box(540, y, 236, 66, f"epoll-{n}", "이벤트 루프 스레드", "aux", on=(1, 1), size=16, mono=True)
    S.box(540, y, 236, 66, f"epoll-{n}", "맡은 연결만 처리", "ok", on=(2, 2), size=16, mono=True)
    S.box(540, y, 236, 66, f"epoll-{n}", "sleep 중… 블로킹!" if n == 4 else "맡은 연결만 처리", "bad" if n == 4 else "ok", on=(3, 3), size=16, mono=True)
for k in range(6):
    S.dot([(214, CY[k] + 23), (540, LY[A[k]] + 33)], 1, "flow", f"{k + 1}번", start=0.05 + k * 0.12, end=0.3 + k * 0.12)
for r in range(3):
    for k in range(6):
        S.dot([(214, CY[k] + 23), (540, LY[A[k]] + 33)], 2, "flow", None, r=7, start=0.05 + r * 0.28 + k * 0.02, end=0.3 + r * 0.28 + k * 0.02)
for k in range(6):
    if A[k] == 4:
        S.dot([(214, CY[k] + 23), (377, (CY[k] + 23 + LY[4] + 33) / 2)], 3, "bad", "대기", start=0.1, end=0.85)
    else:
        S.dot([(214, CY[k] + 23), (540, LY[A[k]] + 33)], 3, "flow", None, r=7, start=0.05, end=0.4)
        S.dot([(540, LY[A[k]] + 33), (214, CY[k] + 23)], 3, "ok", "답", start=0.5, end=0.88)
