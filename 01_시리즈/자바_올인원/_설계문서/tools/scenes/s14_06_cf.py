"""14-06 CompletableFuture — 단계 잇기, 실행 스레드, 예외의 흐름, 시간 제한, 기본 풀"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "결과가 오면 이어서", "CompletableFuture",
         "CompletableFuture는 결과가 들어오면 붙어 있던 다음 단계를 실행해요. 주문을 조회한 결과로 배송을 조회하는 건 thenCompose, 동시에 조회한 가격과 합치는 건 thenCombine으로 이어 붙여요. "
         "그러면 순서대로 450 ms 걸리던 일이 255 ms에 끝나요. 다음 단계의 함수는 앞 단계를 끝낸 스레드에서, 이미 끝난 단계에 붙였다면 붙인 스레드에서 바로 실행되고, Async가 붙으면 실행기에서 실행돼요. "
         "앞 단계가 실패하면 중간 단계는 건너뛰고 CompletionException이 exceptionally나 handle까지 흘러가요. 시간 제한과 취소는 결과만 정할 뿐 실행 중인 작업을 멈추지 않아요.",
         scenes=[(4.4, "① 주문 → 배송(thenCompose) / 동시에 가격 → 합치기(thenCombine)"),
                 (3.8, "② thenApply는 값을 바꾸고, thenCompose는 다음 비동기 작업을 펼쳐 이어요"),
                 (4.2, "③ 다음 단계는 누가 실행할까 — 끝낸 스레드 · 붙인 스레드 · 실행기"),
                 (4.2, "④ 실패하면 중간 단계는 건너뛰고 예외가 아래로 흘러요"),
                 (4.0, "⑤ 예외를 다루는 세 가지: exceptionally · handle · whenComplete"),
                 (4.2, "⑥ 시간 제한·취소는 결과만 정할 뿐, 돌고 있는 작업은 멈추지 않아요"),
                 (4.2, "⑦ 실행기를 안 주면 공용 풀 — 2코어에선 스레드 1개"),
                 (4.8, "⑧ 실측과 정리")])


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def stage(x, y, w, label, sub, color, show, h=46, dash=None):
    line, fill = C[color]
    a.add(a.rect(x, y, w, h, fill, line, rx=9, sw=1.6, dash=dash)
          + a.text(x + w / 2, y + 20, label, size=12.5, anchor="middle", weight="700", mono=True, color=line)
          + a.text(x + w / 2, y + 37, sub, size=10.5, anchor="middle", color=SUB), show=show)


a.add(a.panel(24, 104, 752, 290), show=list(range(1, 9)))

# ── ① 파이프라인 ─────────────────────────────────────────────────────
stage(44, 140, 150, "supplyAsync", "주문 조회 100 ms", "blue", [1])
stage(234, 140, 150, "thenCompose", "배송 조회 150 ms", "blue", [1])
stage(44, 230, 340, "supplyAsync", "가격 조회 200 ms (동시에)", "purple", [1])
stage(430, 184, 150, "thenCombine", "둘을 합치기", "green", [1])
stage(620, 184, 136, "join()", "결과 받기", "gray", [1])
a.add(a.arrow(196, 163, 230, 163, "blue", sw=2) + a.path_arrow("M 386 163 C 410 163, 410 200, 426 202", "blue", sw=2)
      + a.path_arrow("M 386 253 C 410 253, 410 216, 426 214", "purple", sw=2) + a.arrow(582, 207, 616, 207, "green", sw=2), show=[1])
# 시간 막대
a.add(a.text(44, 312, "시간 →", size=11.5, weight="700", color=MUTED), show=[1])
for k, (x0, x1, lab, col) in enumerate([(100, 180, "주문", "blue"), (180, 300, "배송", "blue")]):
    a.add(a.rect(x0, 299, x1 - x0, 18, C[col][1], C[col][0], rx=4, sw=1.2) + a.text((x0 + x1) / 2, 312.3, lab, size=12, anchor="middle", weight="700", color=C[col][0]), show=[1])
a.add(a.rect(100, 321, 160, 18, C["purple"][1], C["purple"][0], rx=4, sw=1.2) + a.text(180, 334.3, "가격", size=12, anchor="middle", weight="700", color=C["purple"][0]), show=[1])
a.add(a.text(310, 322, "→ 255 ms", size=13, weight="700", color=C["green"][0]), show=[1])
a.add(a.text(100, 362, "순서대로 직접 호출하면 100 + 150 + 200 = 453 ms", size=12, color=SUB), show=[1])
for k, (x0, x1, lab, col) in enumerate([(430, 510, "주문", "blue"), (510, 630, "배송", "blue"), (630, 790 - 30, "가격", "purple")]):
    pass
strip("supplyAsync(주문, io).thenCompose(o -> supplyAsync(배송, io)).thenCombine(가격, 합치기)", [1], size=11.5)
note(["각 단계는 '앞이 끝나면 실행할 일'로 미리 붙여 둬요 — 기다리는 스레드 없이 사슬이 만들어져요",
      "주문과 가격은 서로 기다릴 필요가 없으니 동시에, 배송은 주문 결과가 있어야 하니 그다음에",
      "실측: 순서대로 453 ms → 이어 붙이기 255 ms (가장 긴 경로 100 + 150와 200 중 큰 쪽)"], [1], color="green")

# ── ② thenApply vs thenCompose ───────────────────────────────────────
stage(44, 150, 200, "thenApply(f)", "f: T → U", "orange", [2])
a.add(a.text(270, 178, "→ CF<U>", size=14, mono=True, weight="700", color=C["orange"][0])
      + a.text(270, 198, "값을 바꾸기 (map)", size=11.5, color=SUB), show=[2])
stage(430, 150, 300, "thenApply(o -> supplyAsync(…))", "f가 CompletableFuture를 돌려주면", "red", [2])
a.add(a.text(580, 226, "→ CF<CF<String>>  — 두 겹, join().join()", size=12.5, mono=True, anchor="middle", weight="700", color=C["red"][0]), show=[2])
stage(430, 256, 300, "thenCompose(o -> supplyAsync(…))", "펼쳐서 한 겹으로 (flatMap)", "green", [2])
a.add(a.text(580, 332, "→ CF<String>", size=13, mono=True, anchor="middle", weight="700", color=C["green"][0]), show=[2])
a.add(a.text(44, 270, "스트림의 map·flatMap,", size=12.5, weight="700", color=TEXT)
      + a.text(44, 292, "Optional의 map·flatMap과", size=12.5, color=SUB)
      + a.text(44, 314, "같은 짝이에요 (11장)", size=12.5, color=SUB), show=[2])
strip("thenApply = map   ·   thenCompose = flatMap   ·   thenCombine = zip", [2])
note(["다음 단계가 '그 결과로 또 비동기 작업을 시작'하는 거라면 thenCompose를 써요",
      "thenApply로 이으면 겹친 CompletableFuture가 생기고, 안쪽 실패는 바깥에서 보이지 않아요",
      "thenCombine(다른 CF, (a, b) -> …)은 서로 독립인 두 결과를 기다려 합쳐요"], [2], color="orange")

# ── ③ 누가 실행하나 ───────────────────────────────────────────────────
rows3 = [("(가) 앞 단계가 끝나기 전에 붙인 thenApply", "앞 단계를 끝낸 스레드", "io-worker", "blue"),
         ("(나) 이미 끝난 단계에 붙인 thenApply", "붙인(부른) 스레드가 바로", "main", "orange"),
         ("(다) thenApplyAsync(f)", "기본 실행기(공용 풀)", "공용풀-1", "purple"),
         ("(라) thenApplyAsync(f, io)", "넘긴 실행기", "io-worker", "green")]
for k, (what, who, ex, col) in enumerate(rows3):
    y = 126 + k * 62
    a.add(a.rect(44, y, 712, 50, C[col][1], C[col][0], rx=9, sw=1.4)
          + a.text(60, y + 22, what, size=12.5, mono=True, weight="700")
          + a.text(60, y + 41, who, size=11.5, color=SUB)
          + a.text(740, y + 32, "실측: " + ex, size=13, anchor="end", weight="700", color=C[col][0]), show=[3])
strip("CompletableFuture는 '언제 결과가 들어오느냐'에 따라 콜백을 실행하는 스레드가 달라요", [3], size=12)
note(["Async가 없는 메서드는 실행 스레드를 고르지 않아요 — 그때 마침 결과를 넣은 스레드나 붙인 스레드가 실행",
      "그래서 thenApply 안에서 오래 막히면, 앞 단계를 끝낸 스레드(예: 네티 이벤트 루프)를 붙잡을 수 있어요",
      "막히는 함수나 무거운 계산은 Async + 실행기를 명시하세요"], [3], color="purple")

# ── ④ 예외의 흐름 ─────────────────────────────────────────────────────
stage(44, 150, 160, "supplyAsync", "throw 재고 없음", "red", [4])
stage(234, 150, 160, "thenApply", "x + 1 — 건너뜀", "gray", [4], dash="5 3")
stage(424, 150, 160, "thenApply", "… — 건너뜀", "gray", [4], dash="5 3")
stage(614, 150, 142, "exceptionally", "ex → -1 (회복)", "green", [4])
a.add(a.arrow(206, 173, 230, 173, "red", sw=2) + a.arrow(396, 173, 420, 173, "red", sw=2) + a.arrow(586, 173, 610, 173, "red", sw=2), show=[4])
a.add(a.text(400, 232, "실패가 '결과'로 사슬을 따라 내려가요 — 중간 단계는 실행되지 않음(실측: 실행? false)", size=12.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(400, 262, "아래 단계가 받는 예외는 CompletionException(원인 = IllegalStateException)", size=12.5, anchor="middle", color=SUB)
      + a.text(400, 300, "join() → CompletionException  ·  get() → ExecutionException  ·  둘 다 getCause()가 진짜 원인", size=12.5, anchor="middle", mono=True, weight="700", color=TEXT)
      + a.text(400, 334, "아무도 join·get·exceptionally를 하지 않으면 예외는 어디에도 출력되지 않아요", size=12.5, anchor="middle", weight="700", color=C["red"][0]), show=[4])
strip("supplyAsync(() -> { throw … }).thenApply(x -> x + 1).thenApply(…).exceptionally(ex -> -1)", [4], size=11.6)
note(["예외는 try/catch로 잡는 게 아니라, 사슬 안에 '실패를 받는 단계'를 붙여서 다뤄요",
      "runAsync로 던져 놓고 결과를 아무도 안 보면, 실패는 상태 FAILED로만 남고 조용히 사라져요",
      "마지막에 exceptionally·handle로 처리하거나, 결과를 join해 예외를 꺼내세요"], [4], color="red")

# ── ⑤ 세 가지 처리기 ─────────────────────────────────────────────────
rows5 = [("exceptionally(ex -> 대체값)", "실패일 때만 불림", "대체값으로 회복", "green"),
         ("handle((값, ex) -> 새 값)", "성공·실패 모두 불림", "새 값으로 바꿈", "blue"),
         ("whenComplete((값, ex) -> …)", "성공·실패 모두 불림", "결과는 그대로 (로그·정리용)", "gray"),
         ("exceptionallyCompose(ex -> 다른 CF)", "실패일 때 다른 비동기 작업으로", "대체 조회 (자바 12)", "purple")]
for k, (m, when, res, col) in enumerate(rows5):
    y = 126 + k * 62
    a.add(a.rect(44, y, 712, 50, C[col][1], C[col][0], rx=9, sw=1.4)
          + a.text(60, y + 22, m, size=12.5, mono=True, weight="700")
          + a.text(60, y + 41, when, size=11.5, color=SUB)
          + a.text(740, y + 32, res, size=12.5, anchor="end", weight="700", color=C[col][0]), show=[5])
strip("ex는 대개 CompletionException — 진짜 원인은 ex.getCause()", [5])
note(["실측: exceptionally → -1 · handle → \"실패: 재고 없음\" · whenComplete 뒤 상태 FAILED · exceptionallyCompose → 99",
      "whenComplete는 결과를 바꾸지 못해요 — 로그를 남기고 실패를 그대로 흘려보낼 때",
      "처리기 안에서 다시 예외를 던지면 그 예외가 새 실패가 돼요"], [5], color="blue")

# ── ⑥ 시간 제한·취소 ─────────────────────────────────────────────────
a.add(a.text(44, 132, "orTimeout(100 ms) — 500 ms 걸리는 조회", size=12.5, weight="700", color=TEXT), show=[6])
a.add(a.rect(100, 150, 500, 28, C["blue"][1], C["blue"][0], rx=6, sw=1.4) + a.text(410, 169, "조회(supplier)는 끝까지 실행 — 502 ms에 끝남", size=12, anchor="middle", weight="700", color=C["blue"][0]), show=[6])
a.add(f'<line x1="200" y1="140" x2="200" y2="236" stroke="{C["red"][0]}" stroke-width="3"/>' + a.text(206, 228, "100 ms: CF는 TimeoutException으로 완료", size=12, weight="700", color=C["red"][0]), show=[6])
a.add(a.text(44, 272, "cancel(true) — 실행 중인 supplyAsync를 50 ms에", size=12.5, weight="700", color=TEXT)
      + a.text(44, 298, "cancel = true · isCancelled = true · 인터럽트 받음? false · 부작용 일어남? true", size=12.5, mono=True, weight="700", color=C["red"][0])
      + a.text(44, 326, "CompletableFuture의 cancel은 결과를 CancellationException으로 정할 뿐, 실행 중인 함수를 인터럽트하지 않아요", size=12, color=SUB)
      + a.text(44, 350, "(문서: mayInterruptIfRunning — this value has no effect in this implementation)", size=11.5, color=MUTED), show=[6])
strip("cf.orTimeout(100, MILLISECONDS)  ·  cf.completeOnTimeout(기본값, 100, MILLISECONDS)  ·  cf.cancel(true)", [6], size=11.6)
note(["CompletableFuture는 '결과를 담는 상자'라서, 시간 제한·취소는 상자의 결과를 먼저 정해 버리는 것",
      "상자를 채우려던 작업은 그 사실을 모른 채 끝까지 돌아요 — 자원과 부작용이 남아요",
      "작업도 멈추려면 작업 자체에 타임아웃(HTTP 클라이언트 등)이나 취소 확인을 넣으세요"], [6], color="red")

# ── ⑦ 기본 실행기 ─────────────────────────────────────────────────────
rows7 = [("supplyAsync(작업) — 공용 풀 (병렬도 1)", 2009, "red"), ("supplyAsync(작업, 스레드 20개 풀)", 105, "green"), ("supplyAsync(작업, 가상 스레드 실행기)", 113, "green")]
a.add(a.text(44, 132, "100 ms 막히는 조회 20개를 동시에 — 다 끝나는 시간", size=12.5, weight="700", color=MUTED), show=[7])
for k, (lab, ms, col) in enumerate(rows7):
    y = 150 + k * 66
    w = max(30, 560 * ms / 2009)
    a.add(a.text(44, y + 14, lab, size=12.5, weight="700")
          + a.rect(44, y + 24, w, 26, C[col][1], C[col][0], rx=6, sw=1.4)
          + a.text(52 + w, y + 43, f"{ms:,} ms", size=13, weight="700", color=C[col][0]), show=[7])
strip("CompletableFuture.supplyAsync(() -> callRemote(), ioExecutor)   // 실행기를 명시", [7])
note(["실행기를 안 주면 ForkJoinPool.commonPool() — 크기 = 코어 수 − 1, 2코어 컨테이너에선 1개",
      "공용 풀은 CPU 계산용이라 막히는 동안 스레드를 보충하지 않아요 → 20개가 한 줄로 2초",
      "막히는 I/O는 크기를 정한 실행기나 가상 스레드 실행기를 넘기세요 (14-01 퀴즈 2)"], [7], color="red")

# ── ⑧ 정리 ──────────────────────────────────────────────────────────
sm = a.text(44, 134, "실측 (JDK 25, 2코어)", size=12, weight="700", color=MUTED)
rows = [("주문→배송 + 가격 — 순서대로 / 이어 붙이기", "453 ms / 255 ms", "green"),
        ("서버 5곳(80~400 ms) — anyOf / allOf", "88 ms / 409 ms", "gray"),
        ("이미 끝난 단계에 붙인 thenApply의 실행 스레드", "main (붙인 스레드)", "orange"),
        ("실패 뒤 중간 thenApply 실행?", "false — 건너뜀", "red"),
        ("orTimeout(100) / cancel(true) 뒤 원래 작업", "끝까지 실행 (502 ms, 부작용 O)", "red"),
        ("막히는 조회 20개 — 공용 풀 / 실행기 명시", "2,009 ms / 105 ms", "red")]
for k, (what, res, color) in enumerate(rows):
    y = 168 + k * 36
    sm += a.text(44, y, what, size=12.5, weight="700", color=TEXT)
    sm += a.text(756, y, res, size=12.5, anchor="end", weight="700", color=C[color][0] if color != "gray" else TEXT)
a.add(sm, show=[8])
strip("이어 붙이기 · 예외는 사슬 끝에서 · 시간 제한은 작업에도 · 실행기는 명시", [8])
note(["thenApply(map) · thenCompose(flatMap) · thenCombine(zip) · allOf/anyOf로 사슬을 짜요",
      "예외는 CompletionException으로 흘러요 — exceptionally·handle로 받거나 join으로 꺼내기",
      "취소·시간 제한은 결과만 정해요. 막히는 작업은 반드시 실행기를 넘기세요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-06_cf.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
