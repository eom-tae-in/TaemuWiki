"""13-10 volatile — 해제 울타리·획득 울타리, 원자성은 아님, DCL"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "volatile이 세우는 울타리", "가시성 · 순서 · 원자성은 아님 · DCL",
         "volatile 쓰기는 해제 울타리예요. 그 위의 읽기·쓰기는 아래로 내려갈 수 없어요. volatile 읽기는 획득 울타리예요. 그 아래의 읽기·쓰기는 위로 올라갈 수 없어요. "
         "그래서 volatile 쓰기 전에 쓴 값은 그 volatile 값을 읽은 스레드에게 모두 보여요. 하지만 count++처럼 읽고 더하고 쓰는 세 단계는 원자적이지 않아요. "
         "이중 검사 잠금(DCL)에서 instance = new Singleton()은 할당, 생성자, 참조 대입으로 나뉘는데, volatile이 없으면 참조 대입이 생성자보다 먼저 보일 수 있어요. "
         "volatile로 선언하면 참조 대입이 해제 울타리가 되어 이 재정렬이 막혀요.",
         scenes=[(4.0, "① volatile 쓰기 = 해제 울타리: 위의 동작은 아래로 못 내려가요"),
                 (4.0, "② volatile 읽기 = 획득 울타리: 아래의 동작은 위로 못 올라가요"),
                 (4.0, "③ 짝이 맞으면: 쓰기 전의 a, b가 읽은 뒤의 r1, r2에 보장돼요"),
                 (4.2, "④ 하지만 원자성은 아니에요 — count++는 읽기·더하기·쓰기 세 단계"),
                 (4.4, "⑤ DCL의 함정: new는 할당 → 생성자 → 대입, 대입이 먼저 보일 수 있어요"),
                 (4.2, "⑥ volatile 대입은 해제 울타리 — 생성자가 그 뒤로 못 넘어가요"),
                 (4.8, "⑦ 실측과 정리")])

FENCE = [1, 2, 3]


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def row(x, y, s, color="gray", w=250, show=FENCE, size=13):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 30, "#FFFFFF" if color == "gray" else fill, line, rx=7, sw=1.4)
          + a.text(x + 12, y + 20, s.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def xmark(x, y, show):
    a.add(f'<circle cx="{x}" cy="{y}" r="10" fill="{C["red"][0]}"/>'
          + a.text(x, y + 4.5, "✕", size=12, anchor="middle", weight="700", color="#FFFFFF"), show=show)


def okmark(x, y, show):
    a.add(f'<circle cx="{x}" cy="{y}" r="10" fill="{C["green"][0]}"/>'
          + a.text(x, y + 4.5, "✓", size=12, anchor="middle", weight="700", color="#FFFFFF"), show=show)


# ── ①~③ 울타리 ───────────────────────────────────────────────────────
st = a.panel(24, 104, 752, 290)
st += a.text(184, 130, "스레드 A (쓰는 쪽)", size=12.5, anchor="middle", weight="700", color=C["blue"][0])
st += a.text(596, 130, "스레드 B (읽는 쪽)", size=12.5, anchor="middle", weight="700", color=C["purple"][0])
a.add(st, show=FENCE)

# A 열
row(60, 144, "a = 1;")
row(60, 186, "b = 2;")
row(60, 248, "ready = true;", "green")
a.add(a.text(300, 268, "volatile 쓰기", size=11, anchor="end", weight="700", color=C["green"][0]), show=FENCE)
row(60, 320, "c = 3;")
a.add(f'<line x1="48" y1="238" x2="340" y2="238" stroke="{C["green"][0]}" stroke-width="4"/>'
      + a.text(52, 232, "해제 울타리", size=10.5, weight="700", color=C["green"][0]), show=FENCE)

# B 열
row(472, 144, "p = q;")
row(472, 200, "if (ready)", "green")
a.add(a.text(712, 220, "volatile 읽기", size=11, anchor="end", weight="700", color=C["green"][0]), show=FENCE)
a.add(f'<line x1="460" y1="244" x2="752" y2="244" stroke="{C["green"][0]}" stroke-width="4"/>'
      + a.text(464, 260, "획득 울타리", size=10.5, weight="700", color=C["green"][0]), show=FENCE)
row(472, 270, "r1 = a;")
row(472, 320, "r2 = b;")

# ① 화살표: A
a.add(a.path_arrow("M 316 160 C 350 190, 350 250, 322 278", "red", sw=2, dash="5 3"), show=[1])
xmark(352, 222, [1])
a.add(a.path_arrow("M 316 334 C 352 320, 352 300, 328 290", "green", sw=2, dash="5 3"), show=[1])
okmark(354, 314, [1])
# ② 화살표: B
a.add(a.path_arrow("M 730 284 C 762 260, 762 228, 732 214", "red", sw=2, dash="5 3"), show=[2])
xmark(758, 250, [2])
a.add(a.path_arrow("M 730 158 C 762 170, 762 186, 734 194", "green", sw=2, dash="5 3"), show=[2])
okmark(760, 176, [2])
# ③ happens-before
a.add(a.arrow(312, 262, 468, 216, "green", sw=2.8), show=[3])
a.add(a.badge(338, 178, "happens-before", "green", size=11.5), show=[3])
for y in (144, 186):
    a.add(a.rect(60, y, 250, 30, "none", C["green"][0], rx=7, sw=2.6), show=[3])
for y in (270, 320):
    a.add(a.rect(472, y, 250, 30, "none", C["green"][0], rx=7, sw=2.6), show=[3])
a.add(a.text(722 - 12, 290, "→ 1 보장", size=12, anchor="end", weight="700", color=C["green"][0])
      + a.text(722 - 12, 340, "→ 2 보장", size=12, anchor="end", weight="700", color=C["green"][0]), show=[3])

strip("int a, b, c;   volatile boolean ready;     // a, b, c는 평범한 필드", [1, 2, 3])
note(["volatile 쓰기는 '여기까지 한 일을 공개'하는 해제(release) 동작이에요",
      "그 위의 읽기·쓰기(a = 1, b = 2)는 volatile 쓰기 아래로 내려갈 수 없어요 — 공개 전에 끝나 있어야 하니까요",
      "그 아래의 c = 3은 위로 올라가도 돼요: 울타리는 한 방향만 막아요"], [1], color="green")
note(["volatile 읽기는 '공개된 것을 받아 오는' 획득(acquire) 동작이에요",
      "그 아래의 읽기(r1 = a, r2 = b)는 volatile 읽기 위로 올라갈 수 없어요 — 받기 전에 읽으면 안 되니까요",
      "그 위의 p = q는 아래로 내려가도 돼요. 반복문 안이면 매번 다시 읽혀요(끌어올리기 금지)"], [2], color="green")
note(["B가 ready = true를 봤다면, A의 volatile 쓰기 happens-before B의 volatile 읽기",
      "전이성으로 a = 1, b = 2가 r1, r2에 보장돼요 — a, b는 volatile이 아니어도 돼요",
      "c = 3은 울타리 뒤에 썼으니 보장이 없어요. 공개할 것은 volatile 쓰기 '전에' 써야 해요"], [3], color="green")

# ── ④ 원자성은 아님 ──────────────────────────────────────────────────
s4 = a.panel(24, 104, 752, 290)
s4 += a.text(44, 132, "volatile int count = 5;  두 스레드가 동시에 count++", size=12.5, weight="700", color=MUTED)
s4 += a.text(60, 178, "스레드 1", size=12.5, weight="700", color=C["blue"][0])
s4 += a.text(60, 248, "스레드 2", size=12.5, weight="700", color=C["purple"][0])
steps1 = [(140, "읽기 → 5", "blue"), (290, "더하기 → 6", "blue"), (440, "쓰기 6", "blue")]
steps2 = [(215, "읽기 → 5", "purple"), (365, "더하기 → 6", "purple"), (515, "쓰기 6", "purple")]
for x, s, col in steps1:
    s4 += a.box(x, 160, 130, 30, col, s, size=12.5, bold=True)
for x, s, col in steps2:
    s4 += a.box(x, 230, 130, 30, col, s, size=12.5, bold=True)
s4 += a.rect(664, 186, 90, 50, C["red"][1], C["red"][0], rx=10, sw=1.8)
s4 += a.text(709, 207, "count", size=12, anchor="middle", mono=True, weight="700")
s4 += a.text(709, 228, "= 6", size=14, anchor="middle", mono=True, weight="700", color=C["red"][0])
s4 += a.text(400, 300, "각각의 읽기와 쓰기는 원자적이고 바로 보여요 — 하지만 그 사이에 상대가 끼어들어요", size=12.5, anchor="middle", weight="700", color=C["red"][0])
s4 += a.text(400, 330, "실측(13-05): volatile int로 400만 번 count++ → 180만~283만", size=12.5, anchor="middle", color=SUB)
s4 += a.text(400, 356, "해결: synchronized · AtomicInteger.incrementAndGet() · LongAdder", size=12.5, anchor="middle", weight="700", color=C["green"][0])
a.add(s4, show=[4])
strip("count++   ≡   int t = count;  t = t + 1;  count = t;     // 세 동작", [4])
note(["volatile은 '보이게' 하고 '순서'를 지킬 뿐, 여러 동작을 하나로 묶지는 않아요",
      "읽은 값에 따라 쓰는 연산(++, +=, 확인 후 대입)은 volatile만으로 안전하지 않아요",
      "volatile이 맞는 곳: 한 스레드만 쓰고 여럿이 읽는 값, 다른 값에 의존하지 않는 대입"], [4], color="red")

# ── ⑤⑥ DCL ─────────────────────────────────────────────────────────
s5 = a.panel(24, 104, 752, 290)
s5 += a.text(44, 130, "inst = new Single();  — 한 줄이지만 세 단계", size=12.5, weight="700", color=MUTED)
a.add(s5, show=[5, 6])
b1 = (44, 146, "① 메모리 할당", "필드는 모두 0")
b2 = (284, 146, "② 생성자 실행", "value = 7")
b3 = (524, 146, "③ 참조 대입", "inst = 그 객체")
for x, y, t1, t2 in (b1, b2, b3):
    a.add(a.rect(x, y, 220, 52, C["gray"][1], C["gray"][0], rx=9, sw=1.4)
          + a.text(x + 110, y + 22, t1, size=13, anchor="middle", weight="700")
          + a.text(x + 110, y + 42, t2, size=11.5, anchor="middle", mono=True, color=SUB), show=[5, 6])
a.add(a.arrow(266, 172, 280, 172, "gray", sw=1.6) + a.arrow(506, 172, 520, 172, "gray", sw=1.6), show=[5, 6])

# ⑤ 재정렬된 순서
a.add(a.text(44, 236, "다른 스레드에게 보일 수 있는 순서 (volatile 없음)", size=12, weight="700", color=C["red"][0]), show=[5])
for k, (t1, col) in enumerate([("① 할당", "gray"), ("③ 참조 대입", "red"), ("② 생성자", "gray")]):
    x = 44 + k * 170
    a.add(a.box(x, 248, 150, 34, col, t1, size=12.5, mono=False, bold=True), show=[5])
    if k < 2:
        a.add(a.arrow(x + 152, 265, x + 166, 265, "gray", sw=1.6), show=[5])
a.add(a.rect(560, 236, 196, 140, C["purple"][1], C["purple"][0], rx=10, sw=1.5)
      + a.text(658, 258, "스레드 B", size=12.5, anchor="middle", weight="700", color=C["purple"][0])
      + a.text(574, 284, "if (inst == null) …", size=11.5, mono=True, weight="700")
      + a.text(574, 306, "→ null 아님!", size=11.5, weight="700", color=C["red"][0])
      + a.text(574, 330, "return inst;", size=11.5, mono=True, weight="700")
      + a.text(574, 354, "→ value = 0 (덜 만들어짐)", size=11.5, weight="700", color=C["red"][0]), show=[5])
a.add(a.path_arrow("M 300 286 C 380 340, 480 330, 556 300", "red", sw=2, dash="5 3"), show=[5])
a.add(a.text(320, 340, "③과 ② 사이에 B가 읽으면", size=11.5, weight="700", color=C["red"][0]), show=[5])

# ⑥ volatile 울타리
a.add(f'<line x1="516" y1="140" x2="516" y2="206" stroke="{C["green"][0]}" stroke-width="4"/>', show=[6])
a.add(a.text(400, 236, "volatile Single inst;  →  ③은 volatile 쓰기 = 해제 울타리", size=13, anchor="middle", weight="700", color=C["green"][0]), show=[6])
a.add(a.text(400, 262, "①②를 마친 뒤에야 ③이 보여요 · B의 inst 읽기는 획득 울타리", size=12.5, anchor="middle", color=SUB), show=[6])
alts = [("DCL + volatile", "0.55 ns/번", "green"), ("홀더 클래스 static final", "0.03 ns/번", "green"),
        ("enum 싱글톤", "0.03 ns/번", "green"), ("synchronized 메서드", "15.7 ns · 2스레드 141.5 ns", "red")]
for k, (what, res, col) in enumerate(alts):
    x = 44 + (k % 2) * 362
    y = 286 + (k // 2) * 44
    a.add(a.rect(x, y, 350, 34, C[col][1], C[col][0], rx=8, sw=1.2)
          + a.text(x + 14, y + 22, what, size=12, weight="700")
          + a.text(x + 336, y + 22, res, size=12, anchor="end", weight="700", color=C[col][0]), show=[6])

strip("if (inst == null) { synchronized (L) { if (inst == null) inst = new Single(); } } return inst;", [5], size=11.6)
note(["JIT과 CPU는 같은 스레드에서 결과가 같으면 ②의 필드 쓰기와 ③의 참조 쓰기 순서를 바꿀 수 있어요",
      "그러면 바깥 if에서 락 없이 inst를 읽은 B가 생성자가 끝나지 않은 객체를 받아요",
      "이 x86 기계에서는 500만 번 중 0번이었지만 JMM은 허용해요 — 쓰기 순서를 바꾸는 ARM 등에선 나올 수 있어요"], [5], color="red")
strip("private static volatile Single inst;     // DCL에는 volatile이 꼭 필요", [6])
note(["volatile이면 ③이 해제 동작이 되어 ②가 그 뒤로 넘어가지 못하고, B는 다 만들어진 객체만 봐요",
      "더 간단한 길: 지연 로딩이 필요하면 홀더 클래스, 아니면 enum이나 static final 필드",
      "클래스 초기화는 JVM이 락으로 한 번만 실행하고, 그 뒤엔 상수처럼 접는 거라 거의 공짜예요"], [6], color="green")

# ── ⑦ 정리 ──────────────────────────────────────────────────────────
sm = a.panel(24, 104, 752, 290)
sm += a.text(44, 134, "실측 (JDK 25, x86-64 2코어)", size=12, weight="700", color=MUTED)
rows = [("검사 없는 지연 초기화, 두 스레드 동시 get() 1,000번", "616번 객체 2개 이상", "red"),
        ("synchronized 메서드 · DCL + volatile", "0번", "green"),
        ("읽기 2스레드 — get()도 synchronized", "25.5 ns/번", "red"),
        ("읽기 2스레드 — volatile 읽기 + 쓰기만 synchronized", "0.49 ns/번", "green"),
        ("while (arr[0] == 0) — final int[] (평범한 원소)", "3초 뒤에도 돌고 있음", "red"),
        ("while (arr.get(0) == 0) — AtomicIntegerArray", "1.2 ms 만에 멈춤", "green")]
for k, (what, res, color) in enumerate(rows):
    y = 168 + k * 36
    sm += a.text(44, y, what, size=12.5, weight="700", color=TEXT)
    sm += a.text(756, y, res, size=12.5, anchor="end", weight="700", color=C[color][0])
a.add(sm, show=[7])
strip("volatile = 가시성 + 순서 (+ long·double 원자성)   ≠   복합 연산의 원자성", [7], size=12)
note(["volatile이 맞는 곳: 상태 깃발, 불변 객체의 참조 교체(한 번에 공개), 한 스레드만 쓰는 값, DCL",
      "맞지 않는 곳: count++, 확인 후 대입, 여러 변수를 함께 바꾸는 불변식 → 락이나 Atomic*",
      "volatile 배열은 참조만 volatile — 원소는 AtomicIntegerArray나 VarHandle로"], [7], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-10_volatile.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
