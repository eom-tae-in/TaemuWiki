"""14-10 원자적 연산과 CAS — 비교 후 교체, 재시도, 다툼, LongAdder, ABA"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "락 없이 고치기: 비교하고 바꾸기", "CAS · LongAdder · ABA",
         "count++는 읽기, 더하기, 쓰기의 세 단계라 두 스레드가 같은 값을 읽으면 증가 하나가 사라져요. "
         "CAS(compare-and-set)는 '지금 값이 내가 읽은 값과 같을 때만 새 값을 쓴다'를 CPU 명령 하나로 해요. 실패하면 다시 읽고 다시 시도해요. "
         "스레드가 많아지면 실패와 캐시 줄 이동이 늘어 느려지는데, LongAdder는 값을 여러 칸에 나눠 더하고 읽을 때 합쳐서 이 다툼을 줄여요. "
         "CAS는 값이 같은지만 보기 때문에, 그 사이 A에서 B로 갔다가 다시 A로 돌아온 변화(ABA)는 알아채지 못해요. 도장(버전)을 함께 비교하면 막을 수 있어요.",
         scenes=[(4.0, "① count++는 세 단계 — 두 스레드가 같은 값을 읽으면 하나가 사라져요"),
                 (4.0, "② CAS: '지금 값이 기대값이면 새 값으로' — CPU 명령 하나"),
                 (4.6, "③ 실패하면 다시 읽고 다시 시도 — 락도, 잠도 없어요"),
                 (4.4, "④ 스레드가 많으면 실패와 캐시 줄 이동이 늘어요"),
                 (4.6, "⑤ LongAdder: 칸을 나눠 따로 더하고, 읽을 때 합쳐요"),
                 (4.8, "⑥ ABA: A → B → A로 돌아오면 CAS는 모르고 성공해요"),
                 (4.4, "⑦ 막는 법: 도장(버전)을 함께 비교 — 또는 노드를 재사용하지 않기"),
                 (4.8, "⑧ 무엇을 쓸까")])

ALL = list(range(1, 9))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def cell(x, y, label, val, show, color="orange", w=120):
    line, fill = C[color]
    a.add(a.text(x + w / 2, y - 8, label, size=11.5, anchor="middle", weight="700", color=MUTED)
          + a.rect(x, y, w, 52, "#FFFFFF", line, rx=10, sw=1.8)
          + a.text(x + w / 2, y + 35, val, size=22, anchor="middle", weight="700", color=line, mono=True), show=show)


def step(x, y, s, color, show, w=300, mono=True):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 28, fill, line, rx=6, sw=1.2) + a.text(x + 10, y + 19, s, size=11.8, mono=mono, color=TEXT), show=show)


def thread(cx, cy, name, show, color="blue"):
    line, fill = C[color]
    a.add(f'<circle cx="{cx}" cy="{cy}" r="17" fill="{fill}" stroke="{line}" stroke-width="2"/>'
          + a.text(cx, cy + 4.5, name, size=11, anchor="middle", weight="700", color=line), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① count++ ───────────────────────────────────────────────────────
cell(340, 134, "count (메모리)", "5 → 6", [1])
thread(70, 150, "T1", [1]); thread(730, 150, "T2", [1], "purple")
for k, (s, c) in enumerate([("① 읽기: 5", "blue"), ("② 더하기: 6", "blue"), ("③ 쓰기: 6", "blue")]):
    step(44, 200 + k * 36, s, c, [1], w=250)
for k, (s, c) in enumerate([("① 읽기: 5", "purple"), ("② 더하기: 6", "purple"), ("③ 쓰기: 6", "purple")]):
    step(506, 200 + k * 36, s, c, [1], w=250)
a.add(a.badge(318, 216, "두 번 더했는데 6", "red", size=13), show=[1])
a.add(a.text(400, 330, "실측: 스레드 2개 × 1,000만 번 → int++ 결과 1,012만(실행마다 잃는 양이 7천~995만으로 들쭉날쭉)", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 352, "volatile int++도 1,310만 — volatile은 '보이게'만 할 뿐 세 단계를 한 덩어리로 묶지 못해요", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 374, "AtomicInteger.incrementAndGet → 정확히 20,000,000", size=12, anchor="middle", weight="700", color=C["green"][0]), show=[1])

# ── ② CAS 정의 ──────────────────────────────────────────────────────
cell(330, 134, "value (메모리)", "5", [2], w=140)
c2 = a.rect(60, 210, 680, 116, C["green"][1], C["green"][0], rx=12, sw=1.6)
c2 += a.text(400, 238, "compareAndSet(기대값 5, 새 값 6)", size=14, anchor="middle", weight="700", mono=True, color=C["green"][0])
c2 += a.text(400, 266, "지금 value == 5 ?  →  맞으면 6을 쓰고 true  ·  아니면 아무것도 안 하고 false", size=12.5, anchor="middle", color=TEXT)
c2 += a.text(400, 292, "비교와 쓰기 사이에 아무도 끼어들 수 없어요 — x86에서는 lock cmpxchg 한 명령", size=12, anchor="middle", color=SUB)
c2 += a.text(400, 314, "getAndIncrement는 더 단순한 lock xadd 한 명령(실패가 없음)", size=11.5, anchor="middle", color=SUB)
a.add(c2, show=[2])
a.add(a.text(400, 360, "실측(경쟁 없음): CAS 루프 증가 11.8 ns · getAndIncrement 11.1 ns · 보통 int++는 1 ns 미만", size=11.5, anchor="middle", color=SUB), show=[2])

# ── ③ CAS 루프 ──────────────────────────────────────────────────────
for val, sc in [("5", None)]:
    pass
cell(340, 134, "value", "5 → 6 → 7", [3])
thread(70, 150, "T1", [3]); thread(730, 150, "T2", [3], "purple")
step(44, 200, "읽기: cur = 5", "blue", [3], w=270)
step(44, 236, "CAS(5 → 6) ✔ true", "green", [3], w=270)
step(486, 200, "읽기: cur = 5", "purple", [3], w=270)
step(486, 236, "CAS(5 → 6) ✘ false (이미 6)", "red", [3], w=270)
step(486, 272, "다시 읽기: cur = 6", "purple", [3], w=270)
step(486, 308, "CAS(6 → 7) ✔ true", "green", [3], w=270)
a.add(a.text(44, 300, "do { cur = v.get(); }", size=12, mono=True, color=TEXT)
      + a.text(44, 320, "while (!v.compareAndSet(cur, cur + 1));", size=12, mono=True, color=TEXT)
      + a.text(44, 352, "진 쪽은 잠들지 않고 바로 다시 시도", size=11.5, color=SUB)
      + a.text(44, 372, "→ 누가 멈춰도 다른 스레드는 계속 진행(락 프리)", size=11.5, color=SUB), show=[3])

# ── ④ 다툼 ─────────────────────────────────────────────────────────
for k, (x, nm) in enumerate([(70, "코어 1"), (430, "코어 2")]):
    a.add(a.rect(x, 130, 300, 120, C["gray"][1], C["gray"][0], rx=10, sw=1.3)
          + a.text(x + 150, 152, nm + "의 캐시", size=12, anchor="middle", weight="700", color=MUTED), show=[4])
a.add(a.rect(110, 170, 150, 44, C["orange"][1], C["orange"][0], rx=7, sw=1.6)
      + a.text(185, 197, "value가 든 줄", size=12, anchor="middle", weight="700", color=C["orange"][0]), show=[4], pos={4: (0, 0)})
a.add(a.rect(470, 170, 150, 44, "#FFFFFF", C["gray"][0], rx=7, sw=1.2, dash="4 3")
      + a.text(545, 197, "(빼앗김)", size=12, anchor="middle", color=MUTED), show=[4])
a.add(a.path_arrow("M 262 186 C 330 160, 400 160, 466 186", "red", sw=2) + a.path_arrow("M 466 206 C 400 232, 330 232, 262 206", "red", sw=2), show=[4])
a.add(a.text(400, 268, "CAS를 할 때마다 그 캐시 줄을 독점으로 가져와야 해서 코어 사이를 왕복해요", size=12, anchor="middle", weight="700"), show=[4])
rows4 = [("스레드", "CAS 실패 (성공 1번당)", "증가 1번당"), ("1개", "0번", "11.8 ns"), ("2개", "63만 번 (0.16)", "31.7 ns"), ("4개", "142만 번 (0.18)", "33.6 ns"), ("8개", "321만 번 (0.20)", "35.7 ns")]
t4 = ""
for k, (r1, r2, r3) in enumerate(rows4):
    y = 296 + k * 19
    wgt = "700" if k == 0 else None
    t4 += a.text(150, y, r1, size=11.5, anchor="middle", weight=wgt, color=MUTED if k == 0 else TEXT)
    t4 += a.text(400, y, r2, size=11.5, anchor="middle", weight=wgt, color=MUTED if k == 0 else TEXT)
    t4 += a.text(650, y, r3, size=11.5, anchor="middle", weight=wgt, color=MUTED if k == 0 else TEXT)
a.add(t4, show=[4])

# ── ⑤ LongAdder ───────────────────────────────────────────────────
t5 = a.text(48, 134, "LongAdder (Striped64)", size=12, weight="700", color=MUTED)
t5 += a.rect(48, 146, 130, 52, "#FFFFFF", C["orange"][0], rx=9, sw=1.6) + a.text(113, 166, "base", size=11.5, anchor="middle", color=MUTED) + a.text(113, 188, "3", size=16, anchor="middle", weight="700", mono=True, color=C["orange"][0])
for k, v in enumerate(["5,000,121", "4,999,876"]):
    x = 210 + k * 150
    t5 += a.rect(x, 146, 130, 52, C["orange"][1], C["orange"][0], rx=9, sw=1.6) + a.text(x + 65, 166, f"cells[{k}]", size=11.5, anchor="middle", color=MUTED, mono=True) + a.text(x + 65, 188, v, size=14, anchor="middle", weight="700", mono=True, color=C["orange"][0])
t5 += a.text(530, 166, "sum() = base + Σ cells", size=12.5, weight="700", mono=True)
t5 += a.text(530, 188, "= 10,000,000", size=12.5, mono=True, color=SUB)
a.add(t5, show=[5])
for k, (cx, tgt) in enumerate([(230, 0), (300, 1), (370, 0), (440, 1)]):
    thread(cx, 252, f"T{k + 1}", [5], "blue" if tgt == 0 else "purple")
    a.add(a.arrow(cx, 234, 275 + tgt * 150 + (k // 2) * 0, 202, "blue" if tgt == 0 else "purple", sw=1.4), show=[5])
a.add(a.text(48, 296, "다툼이 없으면 base 하나만 CAS · 처음 실패하면 칸 2개를 만들고, 코어 수까지 두 배씩(실측: 2코어 → 2칸)", size=11.5, color=SUB)
      + a.text(48, 318, "스레드는 자기 '탐침값'(probe)으로 칸을 고르고, 다투면 탐침값을 바꿔 다른 칸으로 옮겨요", size=11.5, color=SUB), show=[5])
rows5 = "스레드 1 · 2 · 4 · 8개, 500만 번씩(ms):   AtomicLong 31 · 168 · 317 · 571   ·   LongAdder 57 · 63 · 126 · 240"
a.add(a.text(400, 350, rows5, size=11.8, anchor="middle", weight="700")
      + a.text(400, 372, "대신 읽기는 비싸요: AtomicLong.get() 0.69 ns · LongAdder.sum() 2.65 ns — 그리고 sum()은 순간 스냅숏이 아니에요", size=11.5, anchor="middle", color=SUB), show=[5])

# ── ⑥ ABA ─────────────────────────────────────────────────────────
def stack(x, nodes, show, colors=None, title=None):
    out = ""
    if title:
        out += a.text(x, 130, title, size=11.5, weight="700", color=MUTED)
    for k, n in enumerate(nodes):
        y = 140 + k * 40
        col = (colors or {}).get(n, "orange")
        out += a.rect(x, y, 70, 30, C[col][1], C[col][0], rx=6, sw=1.4) + a.text(x + 35, y + 20, n, size=13, anchor="middle", weight="700", mono=True, color=C[col][0])
        if k < len(nodes) - 1:
            out += a.arrow(x + 35, y + 30, x + 35, y + 38, "gray", sw=1.3)
    out += a.text(x - 8, 160, "top→", size=11, anchor="end", color=MUTED, mono=True)
    a.add(out, show=show)


stack(70, ["A", "B", "C"], [6], title="처음")
a.add(a.text(44, 274, "T1: top=A, next=B를 읽고 멈춤", size=11.5, color=C["blue"][0], weight="700"), show=[6])
stack(330, ["A", "C"], [6], colors={"A": "purple"}, title="T2: pop A, pop B, push A")
a.add(a.text(410, 165, "B는 T2가 가져가 사용 중", size=11.5, color=C["purple"][0])
      + a.text(410, 185, "A는 풀에서 다시 꺼내 재사용", size=11.5, color=C["purple"][0]), show=[6])
stack(590, ["B", "C"], [6], colors={"B": "red"}, title="T1: CAS(top, A → B) ✔")
a.add(a.text(400, 300, "top이 여전히 A라서 CAS 성공 — 하지만 그 A는 '다른 일생'을 산 A예요", size=12.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(400, 324, "결과: T2가 이미 가져간 B가 스택에 되살아남 (실측 최종 [B, C])", size=12, anchor="middle", color=SUB)
      + a.text(400, 348, "값도 같아요: 잔액 100 → 50 → 100 사이의 CAS(100 → 90)는 성공(true)", size=11.5, anchor="middle", color=SUB), show=[6])

# ── ⑦ 막는 법 ─────────────────────────────────────────────────────
t7 = ""
for k, (title, l1, l2, col) in enumerate([
        ("AtomicStampedReference", "(A, 도장 0)을 읽었는데 지금은 (A, 도장 3)", "→ CAS 실패 → 다시 읽어 pop A → 최종 [C] ✔", "green"),
        ("노드를 재사용하지 않기 (자바의 기본)", "T1이 A를 쥐고 있으니 GC가 A를 회수 못 함", "push는 새 A' → CAS 실패 → 최종 [C] ✔", "green"),
        ("AtomicMarkableReference", "참조 + boolean 표시 하나 (예: '삭제됨')", "버전까지는 필요 없을 때", "blue")]):
    y = 128 + k * 84
    line, fill = C[col]
    t7 += a.rect(48, y, 704, 72, fill, line, rx=10, sw=1.4)
    t7 += a.text(66, y + 24, title, size=13, weight="700", mono=k != 1, color=line)
    t7 += a.text(66, y + 46, l1, size=12, color=TEXT) + a.text(66, y + 64, l2, size=11.5, color=SUB)
a.add(t7, show=[7])

# ── ⑧ 정리 ─────────────────────────────────────────────────────────
rows = [("변수 하나를 원자적으로", "AtomicInteger · AtomicLong · AtomicReference", "green"),
        ("자주 쓰고 가끔 읽는 카운터·합계", "LongAdder · LongAccumulator", "green"),
        ("객체 수백만 개의 필드", "volatile 필드 + VarHandle (객체당 16바이트 절약)", "blue"),
        ("상태 여러 개를 한 번에", "불변 객체 + AtomicReference CAS, 아니면 락", "purple"),
        ("노드를 재사용하는 자료구조", "AtomicStampedReference (ABA)", "orange"),
        ("여러 변수 사이의 규칙(불변식)", "락 — CAS 하나로는 못 지켜요", "red")]
t8 = a.text(48, 132, "상황", size=11.5, weight="700", color=MUTED) + a.text(330, 132, "도구", size=11.5, weight="700", color=MUTED)
for k, (s1, s2, col) in enumerate(rows):
    y = 160 + k * 37
    t8 += a.rect(40, y - 18, 720, 30, C[col][1], C[col][0], rx=6, sw=1.0)
    t8 += a.text(52, y + 2, s1, size=12.2, weight="700") + a.text(330, y + 2, s2, size=12, mono=False, color=SUB)
a.add(t8, show=[8])

strip("count++  =  temp = count;  temp = temp + 1;  count = temp;   // 세 단계", [1])
strip("boolean compareAndSet(int expectedValue, int newValue)", [2])
strip("int cur; do { cur = v.get(); } while (!v.compareAndSet(cur, cur + 1));", [3])
strip("스레드 8개 → 성공 1번당 실패 0.2번, 증가 1번당 11.8 ns → 35.7 ns", [4])
strip("LongAdder adder = new LongAdder();  adder.increment();  long n = adder.sum();", [5])
strip("Node old = top.get(); Node next = old.next;  …  top.compareAndSet(old, next)", [6])
strip("stamped.compareAndSet(old, next, stamp, stamp + 1)   // 참조와 도장을 함께", [7])
strip("CAS = 변수 하나의 원자성 · 여러 변수의 약속은 락이나 불변 객체로", [8])

note(["읽고-고치고-쓰기 사이에 다른 스레드가 끼어들면 증가가 사라져요",
      "volatile은 보이게 할 뿐, 세 단계를 하나로 묶지는 못해요(13-10)",
      "원자적 연산 = 중간 상태를 아무도 볼 수 없는 한 덩어리 연산"], [1], color="red")
note(["CAS는 '조건부 쓰기'예요: 내가 본 값이 아직 그대로일 때만 바꿔요",
      "자바에서는 Atomic*.compareAndSet, VarHandle.compareAndSet이 이 명령으로 컴파일돼요",
      "volatile 읽기·쓰기와 같은 메모리 효과(앞뒤 순서 보장)가 따라와요"], [2], color="green")
note(["실패는 '누가 먼저 바꿨다'는 뜻일 뿐 — 새 값을 읽어 다시 계산하면 돼요",
      "락과 달리 잠들지 않으니, 한 스레드가 멈춰도 나머지는 계속 진행해요(락 프리)",
      "대신 재시도마다 계산을 다시 해요 — updateAndGet의 함수가 1.3~1.5배 불렸어요"], [3])
note(["다툼이 심해지면 CAS도 공짜가 아니에요: 실패한 만큼 다시 하고, 캐시 줄이 오가요",
      "그래도 synchronized보다 나았어요(8개: synchronized 885 ms vs AtomicLong 571 ms)",
      "한 곳에 몰리는 쓰기 자체를 줄이는 게 다음 단계예요 → LongAdder"], [4], color="orange")
note(["LongAdder는 쓰기를 여러 칸으로 흩어서 다툼을 줄여요 — 8개 스레드에서 2.4배 빨랐어요",
      "칸끼리 같은 캐시 줄에 놓이지 않게 @Contended로 띄워 둬요(14-20)",
      "정확한 순간 값이 필요하거나 읽기가 잦으면 AtomicLong이 맞아요"], [5], color="green")
note(["CAS는 '값이 같은가'만 봐요 — 그 사이 무슨 일이 있었는지는 몰라요",
      "자바는 GC 덕분에 참조의 ABA가 드물어요: 쥐고 있는 객체는 재사용되지 않으니까요",
      "노드를 풀에 모아 재사용하거나, 값(정수)으로 상태를 판단할 때 위험해요"], [6], color="red")
note(["버전(도장)을 함께 비교하면 '같은 A지만 다른 일생'을 구별할 수 있어요",
      "AtomicStampedReference는 (참조, int) 쌍을 새 객체로 묶어 CAS해요 — 바꿀 때마다 할당",
      "자바에서 가장 쉬운 방어는 노드 재사용(객체 풀)을 하지 않는 거예요"], [7], color="green")
note(["원자적 클래스는 '변수 하나'의 원자성만 보장해요",
      "두 변수(예: 최솟값·최댓값)를 따로 CAS하면 그 사이 상태가 보여요(13-13의 NumberRange)",
      "여러 값은 불변 객체 하나로 묶어 AtomicReference로 바꾸거나, 락을 쓰세요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-10_cas.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
