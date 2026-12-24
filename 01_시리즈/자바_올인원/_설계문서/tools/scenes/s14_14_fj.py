"""14-14 Fork/Join — 나누고 정복하기, 일꾼마다의 덱, 반대쪽 끝에서 훔치기"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "일이 떨어지면 남의 일을 훔쳐 와요", "ForkJoinPool · work stealing",
         "Fork/Join은 큰 일을 반으로, 또 반으로 쪼개 문턱값보다 작아지면 직접 계산하고 결과를 합쳐요. "
         "일꾼마다 자기 덱(양쪽 끝 큐)이 있어서, 쪼갠 일은 자기 덱의 위쪽(top)에 넣고 위쪽에서 꺼내요(LIFO). "
         "자기 덱이 빈 일꾼은 다른 일꾼 덱의 반대쪽 끝(base)에서 가장 오래된 일을 훔쳐 와요. 오래된 일일수록 커서 몇 번만 훔쳐도 일이 고르게 나뉘어요. "
         "join으로 결과를 기다릴 때도 그냥 쉬지 않고 남은 일을 거들어요. 공용 풀은 코어 수보다 하나 적은 일꾼을 쓰고, 막히는 일을 넣으면 일꾼이 묶이니 managedBlock으로 알려 보충 일꾼을 받아요.",
         scenes=[(4.2, "① 나누고 정복하기: 문턱값보다 크면 반으로, 작으면 직접 계산"),
                 (4.4, "② 일꾼마다 자기 덱 — 쪼갠 일은 위(top)에 넣고 위에서 꺼내요"),
                 (4.4, "③ 덱이 빈 일꾼은 남의 덱 아래(base)에서 가장 오래된 일을 훔쳐요"),
                 (4.4, "④ 반대쪽 끝이라 덜 부딪치고, 오래된 일은 커서 몇 번만 훔치면 돼요"),
                 (4.2, "⑤ join은 쉬지 않아요 — 기다리는 동안 남은 일을 거들어요"),
                 (4.2, "⑥ 고르지 않은 일: 고정 분할 450 ms vs 훔치기 265 ms"),
                 (4.8, "⑦ 공용 풀과 막히는 일 — managedBlock으로 보충 일꾼")])

ALL = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def box(x, y, w, s, color, show, h=26, size=11):
    line, fill = C[color]
    a.add(a.rect(x, y, w, h, fill, line, rx=5, sw=1.3) + a.text(x + w / 2, y + h / 2 + 4, s, size=size, anchor="middle", mono=True, weight="700", color=line), show=show)


def deque(x, y, label, items, show, color="blue", hl=None, thief_mark=None):
    """items: 아래(base)→위(top) 순서"""
    line, fill = C[color]
    out = a.text(x, y - 8, label, size=11.5, weight="700", color=line)
    out += a.rect(x, y, 300, 40, "#FFFFFF", line, rx=8, sw=1.5)
    for k, s in enumerate(items):
        col = (hl or {}).get(k, color)
        l2, f2 = C[col]
        out += a.rect(x + 7 + k * 58, y + 7, 55, 26, f2, l2, rx=5, sw=1.2) + a.text(x + 34.5 + k * 58, y + 24.5, s, size=12, anchor="middle", mono=True, weight="700", color=l2)
    out += a.text(x + 4, y + 56, "base(아래·오래됨)", size=10.5, color=MUTED) + a.text(x + 296, y + 56, "top(위·최근)", size=10.5, anchor="end", color=MUTED)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 나누고 정복 ───────────────────────────────────────────────────
tree = [(400, 128, 160, "[0, 64)", "purple"),
        (220, 172, 140, "[0, 32)", "purple"), (580, 172, 140, "[32, 64)", "purple"),
        (130, 216, 110, "[0, 16)", "purple"), (310, 216, 110, "[16, 32)", "purple"), (490, 216, 110, "[32, 48)", "purple"), (670, 216, 110, "[48, 64)", "purple")]
for cx, y, w, s, col in tree:
    box(cx - w / 2, y, w, s, col, [1])
for (px, py), (cx, cy) in [((400, 154), (220, 172)), ((400, 154), (580, 172)), ((220, 198), (130, 216)), ((220, 198), (310, 216)), ((580, 198), (490, 216)), ((580, 198), (670, 216))]:
    a.add(a.arrow(px, py, cx, cy - 2, "gray", sw=1.2), show=[1])
for k in range(8):
    box(64 + k * 86, 262, 70, "잎", "green", [1])
a.add(a.text(400, 312, "크기 ≤ 문턱값이면 for 문으로 직접 계산 → 결과를 위로 더해 올라감", size=12, anchor="middle", weight="700")
      + a.text(400, 336, "실측(5천만 개 합, 2코어): 순차 96 ms · 문턱 100 → 95 ms(작업 104만 개) · 문턱 1만 → 51 ms", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 358, "문턱값이 너무 작으면 쪼개고 합치는 비용이 계산을 잡아먹어요 — 충분히 크면 거의 같은 속도", size=11.5, anchor="middle", color=SUB), show=[1])

# ── ② 덱 ────────────────────────────────────────────────────────────
deque(48, 150, "일꾼 W1의 덱", ["[32,64)", "[16,32)", "[8,16)", "[4,8)"], [2], hl={3: "yellow"})
a.add(a.path_arrow("M 370 170 C 410 140, 420 110, 400 108", "blue") if False else "", show=[2])
a.add(a.text(370, 166, "← fork(): 위에 넣기(push)", size=11.5, color=C["blue"][0], weight="700")
      + a.text(370, 186, "← 다음 일: 위에서 꺼내기(pop, LIFO)", size=11.5, color=C["blue"][0], weight="700"), show=[2])
deque(48, 270, "일꾼 W2의 덱", [], [2], color="purple")
a.add(a.text(370, 294, "비었음 — 할 일 없음", size=11.5, color=C["purple"][0]), show=[2])
a.add(a.text(48, 352, "W1은 [0,64)를 받아 반으로 쪼갤 때마다 한쪽을 fork(덱 위에 넣기), 다른 쪽을 직접 계속 쪼개요", size=11.5, color=SUB)
      + a.text(48, 374, "그래서 덱 아래쪽엔 일찍 넣은 큰 일, 위쪽엔 방금 넣은 작은 일이 쌓여요", size=11.5, color=SUB), show=[2])

# ── ③ 훔치기 ────────────────────────────────────────────────────────
deque(48, 150, "일꾼 W1의 덱", ["[32,64)", "[16,32)", "[8,16)", "[4,8)"], [3], hl={0: "red"})
deque(48, 270, "일꾼 W2의 덱", ["[32,64)"], [3], color="purple", hl={0: "red"})
a.add(a.path_arrow("M 82 192 C 60 225, 60 245, 78 272", "red", sw=2.2), show=[3])
a.add(a.text(110, 236, "훔치기(poll, FIFO) — 아래쪽 = 가장 오래되고 가장 큰 일", size=12, weight="700", color=C["red"][0]), show=[3])
a.add(a.text(370, 294, "W2는 훔친 [32,64)를 다시 쪼개", size=11.5, color=C["purple"][0])
      + a.text(370, 314, "자기 덱을 채워요", size=11.5, color=C["purple"][0]), show=[3])
a.add(a.text(48, 374, "W1은 위쪽에서 [4,8)을 꺼내 계속 — 주인과 도둑이 다른 끝을 만지니 거의 부딪치지 않아요", size=11.5, color=SUB), show=[3])

# ── ④ 왜 반대쪽 끝인가 ─────────────────────────────────────────────
rows4 = [("주인(W1)", "top에서 넣고 꺼냄 (LIFO)", "방금 쪼갠 작은 일 → 캐시에 데이터가 남아 있음", "blue"),
         ("도둑(W2)", "base에서 훔침 (FIFO)", "가장 오래된 큰 일 → 한 번 훔치면 오래 바쁨", "red"),
         ("부딪침", "양 끝이 다르니 대부분 CAS 없이", "덱에 하나 남았을 때만 경쟁", "green")]
for k, (r1, r2, r3, col) in enumerate(rows4):
    y = 134 + k * 58
    line, fill = C[col]
    a.add(a.rect(48, y, 704, 48, fill, line, rx=8, sw=1.3)
          + a.text(64, y + 20, r1, size=12.5, weight="700", color=line) + a.text(170, y + 20, r2, size=12, mono=False, color=TEXT)
          + a.text(170, y + 39, r3, size=11.5, color=SUB), show=[4])
a.add(a.text(48, 330, "실측(일 64개, 일꾼 2명): 훔친 횟수 단 2번 — 일꾼별 처리량 130 : 126 (2 ms 단위)", size=12, weight="700")
      + a.text(48, 354, "큰 덩어리를 훔치면 그 안의 쪼개기는 훔친 일꾼이 자기 덱에서 해요", size=11.5, color=SUB), show=[4])

# ── ⑤ join ─────────────────────────────────────────────────────────
a.add(a.text(48, 134, "left.fork();  long r = right.compute();  return left.join() + r;", size=12.5, mono=True, weight="700"), show=[5])
steps5 = [("1", "left를 내 덱 위에 넣음", "blue"), ("2", "right는 내가 바로 계산", "blue"),
          ("3", "left.join(): 아직 내 덱에 있으면 → 꺼내서 내가 계산", "green"),
          ("4", "누가 훔쳐 갔으면 → 그 도둑의 덱에서 거들 일을 찾음(helpJoin)", "green"),
          ("5", "정말 할 일이 없을 때만 잠듦", "gray")]
for k, (n, s, col) in enumerate(steps5):
    y = 150 + k * 32
    line, fill = C[col]
    a.add(f'<circle cx="62" cy="{y + 12}" r="10" fill="{line}"/>' + a.text(62, y + 16.5, n, size=11, anchor="middle", weight="700", color="#FFFFFF")
          + a.text(82, y + 17, s, size=12, color=TEXT), show=[5])
a.add(a.text(48, 334, "실측(fib(36), 일꾼 2명, 모양마다 새 JVM 2번): fork 1 + compute 40·48 ms · 둘 다 fork 42·41 / 43·42 ms", size=11.5, color=SUB)
      + a.text(48, 356, "invokeAll 41·49 ms · fork 안 함(한 스레드) 80·82 ms — 지금의 JDK에선 모양보다 '쪼개느냐'가 중요", size=11.5, color=SUB), show=[5])

# ── ⑥ 고르지 않은 일 ───────────────────────────────────────────────
a.add(a.text(48, 134, "일 64개: 앞 32개는 2 ms, 뒤 32개는 14 ms (합 512 ms → 둘이 완벽히 나누면 256 ms)", size=12, weight="700"), show=[6])
for k, (lab, segs, total, col) in enumerate([("고정 분할", [("T1: 앞 절반 64 ms", 64, "blue"), ("T2: 뒤 절반 448 ms", 448, "purple")], "450 ms", "red"),
                                             ("훔치기", [("W1 ≈ 260 ms", 260, "blue"), ("W2 ≈ 252 ms", 252, "purple")], "265 ms", "green")]):
    y0 = 160 + k * 110
    a.add(a.text(48, y0 + 14, lab, size=12.5, weight="700", color=C[col][0]) + a.text(752, y0 + 14, total, size=13, anchor="end", weight="700", color=C[col][0]), show=[6])
    for j, (s, v, c2) in enumerate(segs):
        y = y0 + 24 + j * 34
        line, fill = C[c2]
        tx = 158 if v * 1.2 > 160 else 150 + v * 1.2 + 8
        a.add(a.rect(150, y, v * 1.2, 26, fill, line, rx=5, sw=1.2) + a.text(tx, y + 18, s, size=11, color=line, weight="700"), show=[6])
a.add(a.text(48, 384, "고정 분할은 무거운 쪽을 맡은 한 명이 끝날 때까지 다른 한 명이 놀아요", size=11.5, color=SUB), show=[6])

# ── ⑦ 공용 풀과 막히는 일 ──────────────────────────────────────────
a.add(a.text(48, 134, "ForkJoinPool.commonPool()", size=12.5, mono=True, weight="700")
      + a.text(48, 156, "· 일꾼 수 = 코어 수 − 1 (실측 2코어 → 1) · 병렬 스트림, CompletableFuture(…Async)의 기본 실행기", size=11.5, color=SUB)
      + a.text(48, 176, "· 부른 스레드도 함께 일함 — 병렬 스트림이 쓴 스레드: [commonPool-worker-1, main]", size=11.5, color=SUB), show=[7])
for k, (lab, bars, total, mx, col) in enumerate([("Thread.sleep(100) 그대로", 4, "405 ms", "일꾼 최대 2", "red"),
                                                ("managedBlock으로 알림", 1, "102 ms", "일꾼 최대 9", "green")]):
    y = 208 + k * 70
    line, fill = C[col]
    a.add(a.text(48, y + 14, lab, size=12, weight="700", color=line) + a.text(752, y + 14, total + " · " + mx, size=12, anchor="end", weight="700", color=line), show=[7])
    for b in range(bars):
        lab2 = "100 ms 막힘 × 2 (일꾼 2명)" if bars > 1 else "100 ms 막힘 × 8 (보충 일꾼과 함께 한 번에)"
        a.add(a.rect(48 + b * 170, y + 24, 162 if bars > 1 else 330, 26, fill, line, rx=5, sw=1.2) + a.text((129 + b * 170) if bars > 1 else 213, y + 42, lab2, size=10.5, anchor="middle", color=line), show=[7])
a.add(a.text(48, 368, "ForkJoinPool(2)에 100 ms 막히는 일 8개 — 알리면 풀이 보충 일꾼을 만들어 막힌 동안 대신 일해요", size=11.5, color=SUB), show=[7])

strip("class Sum extends RecursiveTask<Long> { protected Long compute() { … } }", [1])
strip("WorkQueue { ForkJoinTask<?>[] array; int base; int top; … }", [2])
strip("q.poll()  // 다른 일꾼의 덱 base에서 — 무작위로 고른 덱부터", [3])
strip("주인: push/pop @ top  ·  도둑: poll @ base", [4])
strip("join() → helpJoin / tryCompensate — 기다리는 동안 거들기", [5])
strip("pool.getStealCount() = 2 · 일꾼별 130 : 126", [6])
strip("ForkJoinPool.managedBlock(new ManagedBlocker() { block(); isReleasable(); })", [7], size=11.8)

note(["Fork/Join은 '같은 모양의 작은 문제로 나눠지는' 계산에 맞춘 풀이에요",
      "정렬, 합계, 트리·그래프 순회, 이미지 처리처럼 CPU를 쓰는 재귀적인 일",
      "문턱값은 '작업 하나가 수십 μs 이상' 걸릴 정도로 — 너무 작으면 관리 비용이 이겨요"], [1], color="purple")
note(["일꾼마다 자기 덱이 있어서 평소엔 남과 다툴 일이 없어요",
      "LIFO로 꺼내면 방금 쪼갠 일(데이터가 캐시에 있는 일)을 바로 이어서 해요",
      "ThreadPoolExecutor처럼 모두가 큐 하나를 두고 다투지 않아요"], [2])
note(["할 일이 없는 일꾼은 무작위로 고른 다른 일꾼의 덱을 훔쳐 봐요",
      "가장 오래된 일 = 가장 위쪽에서 쪼갠 큰 일 → 훔쳐 오면 오래 바빠요",
      "그래서 훔치는 횟수 자체가 아주 적어요"], [3], color="red")
note(["작업 훔치기(work stealing)는 '누가 무엇을 할지' 미리 정하지 않아도 저절로 고르게 나뉘는 방법",
      "덱의 양 끝을 나눠 쓰는 게 핵심 — 주인은 top만, 도둑은 base만",
      "Go 런타임, Tokio, .NET 스레드 풀, Cilk도 같은 방식"], [4], color="green")
note(["옛날(자바 7) 조언 '하나는 fork, 하나는 직접 compute'는 join이 스레드를 묶던 시절의 것",
      "지금은 join이 거들기를 잘 해서 모양에 따른 차이가 작았어요(40~49 ms)",
      "그래도 직접 compute하면 작업 객체 하나를 덱에 넣고 빼는 비용을 아껴요"], [5], color="green")
note(["일의 크기가 고르지 않을 때 작업 훔치기의 진가가 나와요",
      "고정 분할은 미리 정한 몫 때문에 한쪽이 놀아요 — 훔치기는 일이 남은 곳으로 일꾼이 와요",
      "실측: 이론 최적 256 ms에 265 ms로 거의 붙었어요"], [6], color="green")
note(["Fork/Join 일꾼이 막히면(sleep, I/O, 락) 그 일꾼은 아무것도 못 해요 — 일꾼 수가 적어 치명적",
      "공용 풀은 앱 전체가 함께 쓰니, 한 곳의 막히는 일이 병렬 스트림 전부를 느리게 해요",
      "막힐 일은 전용 풀이나 가상 스레드(14-15)로, 꼭 넣어야 하면 managedBlock으로 알리기"], [7], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-14_fj.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
