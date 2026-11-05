"""14-03 ThreadPoolExecutor — core → 큐 → 추가 스레드 → 거절, 그리고 팩터리의 함정"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "작업이 갈 곳을 정하는 순서", "ThreadPoolExecutor.execute()",
         "ThreadPoolExecutor는 작업이 들어오면 네 단계로 갈 곳을 정해요. 스레드가 core보다 적으면 새 스레드를 만들어 바로 맡기고, 아니면 큐에 넣고, "
         "큐가 가득 찼을 때만 max까지 추가 스레드를 만들고, 그마저 안 되면 거절해요. 그래서 큐가 가득 찬 뒤에 들어온 작업이 큐에서 기다리던 작업보다 먼저 실행돼요. "
         "큐 크기에 제한이 없으면 큐가 가득 차는 일이 없어 max는 한 번도 쓰이지 않고, 큐만 끝없이 길어져요. 추가 스레드는 keepAlive 동안 놀면 정리돼요.",
         scenes=[(4.2, "① execute()의 네 갈래: core 스레드 → 큐 → 추가 스레드 → 거절"),
                 (3.6, "② 작업1·2: 스레드가 core(2)보다 적으니 새 스레드를 만들어 바로"),
                 (3.6, "③ 작업3·4: core가 다 찼으니 큐로"),
                 (4.4, "④ 작업5·6: 큐도 가득 → 그제야 추가 스레드 — 5·6이 3·4보다 먼저 시작"),
                 (4.0, "⑤ 작업7: 스레드도 max(4), 큐도 가득 → 거절 정책"),
                 (4.6, "⑥ 큐 크기 제한이 없으면 큐가 차지 않아 max는 영영 안 쓰여요"),
                 (4.0, "⑦ 한가해지면 추가 스레드는 keepAlive 뒤 정리, core는 남아요"),
                 (4.8, "⑧ Executors 팩터리의 실체와 실측")])

FLOW = [1, 2, 3, 4, 5, 7]


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def chip(x, y, s, color="orange", show=None, w=58):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 24, fill, line, rx=6, sw=1.3) + a.text(x + w / 2, y + 16.5, s, size=11.5, anchor="middle", weight="700", color=line), show=show)


def thread(cx, cy, name, show, color="blue", dash=False):
    line, fill = C[color]
    d = ' stroke-dasharray="5 3"' if dash else ""
    a.add(f'<circle cx="{cx}" cy="{cy}" r="19" fill="{fill}" stroke="{line}" stroke-width="2"{d}/>'
          + a.text(cx, cy + 4.5, name, size=11, anchor="middle", weight="700", color=line), show=show)


a.add(a.panel(24, 104, 752, 290), show=list(range(1, 9)))

# ── 구조 (①~⑤, ⑦) ────────────────────────────────────────────────────
st = ""
st += a.text(70, 134, "제출", size=12.5, anchor="middle", weight="700", color=MUTED)
st += a.rect(40, 146, 60, 150, "#FFFFFF", "#D6D2C8", rx=8, sw=1.2, dash="4 3")
boxes = [(130, "core 스레드 (2)", "blue"), (316, "큐 ArrayBlockingQueue(2)", "orange"), (502, "추가 스레드 (max 4까지)", "purple")]
for x, label, col in boxes:
    st += a.text(x + 85, 134, label, size=12, anchor="middle", weight="700", color=C[col][0])
    st += a.rect(x, 146, 170, 150, C[col][1], C[col][0], rx=10, sw=1.6)
st += a.rect(688, 318, 76, 60, C["red"][1], C["red"][0], rx=10, sw=1.6)
st += a.text(726, 345, "거절", size=13, anchor="middle", weight="700", color=C["red"][0])
st += a.text(726, 364, "정책", size=11, anchor="middle", color=C["red"][0])
# 순서 번호
for k, (x, y) in enumerate([(116, 222), (302, 222), (488, 222), (676, 318)]):
    st += f'<circle cx="{x}" cy="{y}" r="11" fill="{C["yellow"][0]}"/>' + a.text(x, y + 4.5, str(k + 1), size=12, anchor="middle", weight="700", color="#FFFFFF")
a.add(st, show=FLOW)
a.add(a.text(400, 322, "① core 미만 → 새 스레드   ② 아니면 큐   ③ 큐가 가득 → 추가 스레드   ④ max도 가득 → 거절", size=11.5, anchor="middle", weight="700", color=TEXT), show=[1])
a.add(a.text(400, 346, "(core 2 · max 4 · 큐 2칸 · 작업마다 500 ms)", size=11.5, anchor="middle", color=SUB), show=[1])

# 스레드와 작업
thread(175, 190, "T1", [2, 3, 4, 5, 7]); thread(175, 250, "T2", [2, 3, 4, 5, 7])
chip(205, 178, "작업1", "blue", [2, 3, 4, 5]); chip(205, 238, "작업2", "blue", [2, 3, 4, 5])
chip(345, 178, "작업3", "orange", [3, 4, 5]); chip(345, 238, "작업4", "orange", [3, 4, 5])
thread(547, 190, "T3", [4, 5], "purple"); thread(547, 250, "T4", [4, 5], "purple")
chip(577, 178, "작업5", "purple", [4, 5]); chip(577, 238, "작업6", "purple", [4, 5])
a.add(a.badge(300, 316, "작업5·6이 큐의 3·4보다 먼저 시작!", "red", size=12), show=[4])
chip(696, 382 - 30, "작업7", "red", [5], w=60)
a.add(a.text(44, 330, "AbortPolicy(기본): 예외 · CallerRunsPolicy: 제출한 스레드가 직접 실행", size=11.5, color=SUB)
      + a.text(44, 352, "DiscardPolicy: 조용히 버림 · DiscardOldestPolicy: 큐의 가장 오래된 것을 버림", size=11.5, color=SUB), show=[5])

# ⑦ keepAlive
thread(547, 190, "T3", [7], "gray", dash=True); thread(547, 250, "T4", [7], "gray", dash=True)
a.add(a.text(587, 195, "1초 놂", size=11.5, weight="700", color=MUTED) + a.text(587, 255, "→ 정리", size=11.5, weight="700", color=MUTED)
      + a.text(205, 195, "놀아도 남음", size=11.5, weight="700", color=C["blue"][0]) + a.text(205, 255, "(core)", size=11.5, weight="700", color=C["blue"][0])
      + a.text(401, 222, "비어 있음", size=12, anchor="middle", color=MUTED), show=[7])

strip("new ThreadPoolExecutor(2, 4, 10, SECONDS, new ArrayBlockingQueue<>(2))", [1, 2, 3, 4, 5])
note(["작업이 들어올 때마다 이 순서로 갈 곳을 정해요 — 스레드 수(core·max)와 큐가 함께 결정",
      "직관과 다른 점: 추가 스레드는 큐가 가득 찬 '다음'에야 만들어져요",
      "그래서 core 스레드가 바쁘면 작업은 우선 큐에서 기다려요"], [1])
note(["스레드 수가 core보다 적으면, 놀고 있는 스레드가 있어도 새 스레드를 만들어 그 작업을 첫 일감으로 맡겨요",
      "풀은 처음엔 스레드 0개로 시작해요(prestartAllCoreThreads()로 미리 만들 수도 있어요)",
      "실측: 작업1 → 스레드 1, 작업2 → 스레드 2"], [2], color="blue")
note(["core 스레드가 다 있으니 이제는 큐에 넣어요 — 스레드가 일을 마치면 큐에서 꺼내 가요",
      "실측: 작업3 → 스레드 2 · 큐 1, 작업4 → 스레드 2 · 큐 2"], [3], color="orange")
note(["큐에 넣으려다 실패해야(offer가 false) max까지 새 스레드를 만들어 '방금 온 작업'을 맡겨요",
      "실측 시작 순서: 작업1, 2, 5, 6, 3, 4 — 먼저 온 3·4가 큐에서 기다리는 동안 5·6이 먼저 시작",
      "풀에 넣은 순서 = 실행 순서라고 기대하면 안 되는 이유예요"], [4], color="purple")
note(["스레드가 max(4)에 이르고 큐도 가득이면 RejectedExecutionHandler가 불려요",
      "실측(core 1 · max 1 · 큐 1, 작업 5개): Abort 예외 3개 / CallerRuns는 main이 2개 실행, 제출에 401 ms",
      "CallerRuns는 넣는 쪽을 느리게 해 자연스러운 역압(백프레셔)이 돼요"], [5], color="red")
note(["추가 스레드는 keepAlive(여기선 10초, 실측은 1초) 동안 일이 없으면 스스로 끝나요",
      "core 스레드는 기본적으로 남아요 — allowCoreThreadTimeOut(true)면 core도 정리",
      "실측(core 1 · max 4 · keepAlive 1초): 4 → 0.5초 뒤 4 → 1.7초 뒤 1 → 시간 초과 허용 후 0"], [7], color="gray")

# ── ⑥ 크기 제한 없는 큐 ─────────────────────────────────────────────
s6 = ""
s6 += a.text(215, 134, "core 스레드 (2)", size=12, anchor="middle", weight="700", color=C["blue"][0])
s6 += a.rect(130, 146, 170, 150, C["blue"][1], C["blue"][0], rx=10, sw=1.6)
s6 += a.text(520, 134, "큐 LinkedBlockingQueue() — 크기 제한 없음", size=12, anchor="middle", weight="700", color=C["orange"][0])
s6 += a.rect(316, 146, 408, 150, C["orange"][1], C["orange"][0], rx=10, sw=1.6)
for k in range(12):
    x = 330 + (k % 6) * 64
    y = 162 + (k // 6) * 34
    s6 += a.rect(x, y, 56, 24, "#FFFFFF", C["orange"][0], rx=6, sw=1.2) + a.text(x + 28, y + 16.5, f"작업{k + 3}", size=11, anchor="middle", weight="700", color=C["orange"][0])
s6 += a.text(520, 252, "… 계속 늘어남 — 가득 차는 일이 없음", size=12.5, anchor="middle", weight="700", color=C["red"][0])
s6 += a.text(520, 278, "그래서 ③(추가 스레드)으로 갈 일도 없음", size=12, anchor="middle", color=SUB)
s6 += f'<circle cx="175" cy="190" r="19" fill="{C["blue"][1]}" stroke="{C["blue"][0]}" stroke-width="2"/>' + a.text(175, 194.5, "T1", size=11, anchor="middle", weight="700", color=C["blue"][0])
s6 += f'<circle cx="175" cy="250" r="19" fill="{C["blue"][1]}" stroke="{C["blue"][0]}" stroke-width="2"/>' + a.text(175, 254.5, "T2", size=11, anchor="middle", weight="700", color=C["blue"][0])
s6 += a.text(44, 330, "max = 10으로 줘도: 작업 20개 → 스레드 2 · 큐 18, 가장 컸을 때 스레드 2개, 1,019 ms", size=12.5, weight="700", color=TEXT)
s6 += a.text(44, 356, "큐를 2칸으로 바꾸면: 스레드 10 · 큐 2 · 거절 8, 202 ms", size=12.5, color=SUB)
a.add(s6, show=[6])
strip("new ThreadPoolExecutor(2, 10, …, new LinkedBlockingQueue<>())   // = newFixedThreadPool의 모양", [6], size=11.8)
note(["newFixedThreadPool·newSingleThreadExecutor가 바로 이 모양이에요: 스레드는 고정, 큐는 무한",
      "넣는 속도가 처리 속도보다 빠르면 큐가 메모리를 다 먹어요",
      "실측(-Xmx128m, 처리 10 ms, 1 KiB 작업): 421 ms 만에 OutOfMemoryError — 122,288개가 큐에서 대기"], [6], color="red")

# ── ⑧ 정리 ──────────────────────────────────────────────────────────
sm = a.text(44, 134, "Executors 팩터리의 실체 (JDK 25)", size=12, weight="700", color=MUTED)
rows = [("newFixedThreadPool(n)", "core = max = n · LinkedBlockingQueue(무한)", "큐 폭발 → OOM 421 ms", "red"),
        ("newSingleThreadExecutor()", "core = max = 1 · LinkedBlockingQueue(무한)", "같은 위험", "red"),
        ("newCachedThreadPool()", "core 0 · max ∞ · SynchronousQueue · 60초", "막히는 작업 2,000개 → 스레드 2,000", "red"),
        ("직접 만든 풀", "core·max·유한 큐·거절 정책·이름 붙인 팩터리", "넘치면 거절·역압으로 드러남", "green")]
for k, (a1, a2, a3, col) in enumerate(rows):
    y = 166 + k * 40
    sm += a.text(44, y, a1, size=12.5, mono="(" in a1, weight="700")
    sm += a.text(44, y + 18, a2, size=11.5, color=SUB)
    sm += a.text(756, y + 8, a3, size=12, anchor="end", weight="700", color=C[col][0])
sm += a.text(44, 342, "크기 정하기(2코어, 90 ms 대기 + 10 ms 계산): 공식 N×(1+W/C) = 2×(1+9) = 20", size=12.5, weight="700")
sm += a.text(44, 366, "실측 처리량: 스레드 2 → 20/초 · 8 → 77 · 20 → 137 · 64 → 186 (이론 최대 200)", size=12, color=SUB)
a.add(sm, show=[8])
strip("운영용 풀 = 유한한 큐 + 명시적인 max + 거절 정책 + 이름 있는 ThreadFactory", [8], size=12)
note(["execute(): core 미만이면 새 스레드 → 큐 → 큐가 가득일 때만 max까지 → 거절",
      "무한 큐는 max를 무력화하고 메모리를, 무한 max는 스레드를 터뜨려요",
      "풀 크기는 공식으로 출발점을 잡고, 측정으로 맞추세요(14-22)"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-03_tpe.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
