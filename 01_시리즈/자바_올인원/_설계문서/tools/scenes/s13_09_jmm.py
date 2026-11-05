"""13-09 자바 메모리 모델 — 저장 버퍼가 만드는 (0,0), 울타리, JIT 끌어올리기, happens-before"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "쓴 값은 언제 보일까", "저장 버퍼 · 울타리 · 재정렬 · happens-before",
         "두 스레드가 각자 자기 변수에 1을 쓴 다음 상대의 변수를 읽어요. 코드 순서대로라면 적어도 한쪽은 1을 봐야 하지만, "
         "코어는 쓰기를 저장 버퍼에 잠시 담아 두고 바로 다음 읽기를 먼저 해요. 그래서 둘 다 0을 읽는 결과가 실제로 나와요. "
         "volatile 쓰기 뒤에는 저장 버퍼를 비우는 울타리가 들어가 이 결과가 사라져요. 컴파일러도 순서를 바꿔, 평범한 boolean을 읽는 반복문은 "
         "읽기를 반복 밖으로 끌어올려 영원히 돌아요. 자바 메모리 모델은 이런 재정렬을 허용하는 대신 happens-before 규칙으로 "
         "언제 보이는지를 약속해요. 실측에서 평범한 필드는 500만 번 중 13만 5천 번 넘게 둘 다 0이었고 volatile은 0번이었어요.",
         scenes=[(3.8, "① 각자 먼저 쓰고 상대 변수를 읽어요 — 둘 다 0이 나올 수 있을까?"),
                 (3.8, "② 쓰기는 곧장 메모리로 가지 않고 코어의 저장 버퍼에 먼저 들어가요"),
                 (4.0, "③ 바로 이어서 읽기 — 상대의 쓰기는 아직 저장 버퍼 안: 둘 다 0"),
                 (3.8, "④ 나중에 저장 버퍼가 비워져 메모리는 x = 1, y = 1 — 이미 늦었어요"),
                 (4.2, "⑤ volatile: 쓰기 뒤 울타리가 저장 버퍼를 비운 다음에야 읽어요"),
                 (4.4, "⑥ 컴파일러도 순서를 바꿔요 — stop 읽기를 반복문 밖으로"),
                 (4.6, "⑦ 그래서 JMM은 'happens-before'로 보이는 때를 약속해요"),
                 (4.8, "⑧ 실측과 정리")])

CORE = [1, 2, 3, 4, 5]


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, show, size=14, color=TEXT, anchor="start", weight="700"):
    a.add(a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, anchor=anchor, weight=weight), show=show)


# ── ①~⑤ 무대: 코어 두 개, 저장 버퍼, 공유 메모리 ─────────────────────────
stage = a.panel(24, 104, 752, 290)
for k, ox in enumerate((44, 436)):
    stage += a.rect(ox, 114, 320, 168, "#FFFFFF", C["blue"][0], rx=12, sw=1.6)
    stage += a.text(ox + 16, 136, f"코어 {k + 1} · 스레드 {k + 1}", size=12.5, weight="700", color=C["blue"][0])
    stage += a.rect(ox + 16, 218, 288, 50, C["gray"][1], C["gray"][0], rx=8, sw=1.2, dash="5 3")
    stage += a.text(ox + 28, 248, "저장 버퍼", size=12, weight="700", color=MUTED)
stage += a.rect(44, 300, 712, 84, C["orange"][1], C["orange"][0], rx=12, sw=1.6)
stage += a.text(60, 322, "캐시 + 메모리 — 코어끼리 일관성 프로토콜(MESI)로 늘 같은 값을 봐요", size=12, weight="700", color=C["orange"][0])
a.add(stage, show=CORE)

# 지금 실행 중인 줄 강조(글자보다 먼저 그림)
for ox in (44, 436):
    a.add(a.rect(ox + 12, 146, 150, 26, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2), show=[2])
    a.add(a.rect(ox + 12, 186, 150, 26, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2), show=[3])

# 코드 두 줄
mono(64, 165, "x = 1;", CORE)
mono(64, 205, "r1 = y;", CORE)
mono(456, 165, "y = 1;", CORE)
mono(456, 205, "r2 = x;", CORE)

# 저장 버퍼 안의 쓰기
for ox, s in ((44, "x = 1"), (436, "y = 1")):
    a.add(a.rect(ox + 130, 226, 86, 34, C["blue"][1], C["blue"][0], rx=7, sw=1.4)
          + a.text(ox + 173, 248, s.replace(" ", NB), size=13.5, anchor="middle", mono=True, weight="700", color=C["blue"][0]), show=[2, 3])
    a.add(a.arrow(ox + 60, 172, ox + 150, 222, "blue", sw=1.6), show=[2])

# 메모리 값
mono(400, 364, "x = 0       y = 0", [1, 2, 3], size=17, anchor="middle")
mono(400, 364, "x = 1       y = 1", [4, 5], size=17, anchor="middle", color=C["orange"][0])

# ③ 읽기: 메모리에서 0
for ox in (44, 436):
    a.add(a.arrow(ox + 250, 300, ox + 250, 212, "red", sw=1.8, dash="5 3"), show=[3])
mono(340, 205, "→ 0", [3, 4], color=C["red"][0], anchor="end")
mono(732, 205, "→ 0", [3, 4], color=C["red"][0], anchor="end")
a.add(a.badge(560, 346, "(r1, r2) = (0, 0)", "red", size=12.5), show=[4])

# ④ 비워짐
for ox in (44, 436):
    a.add(a.arrow(ox + 173, 268, ox + 173, 300, "orange", sw=2), show=[4])

# ⑤ 울타리
for ox in (44, 436):
    a.add(a.rect(ox + 170, 160, 134, 20, C["green"][1], C["green"][0], rx=10, sw=1.2)
          + a.text(ox + 237, 174, "울타리: 버퍼 비우기", size=10.5, anchor="middle", weight="700", color=C["green"][0]), show=[5])
mono(340, 205, "→ 0", [5], color=C["green"][0], anchor="end")
mono(732, 205, "→ 1", [5], color=C["green"][0], anchor="end")
a.add(a.badge(540, 346, "적어도 한쪽은 1 → (0, 0) 불가능", "green", size=11.5), show=[5])

strip("스레드1 { x = 1; r1 = y; }      스레드2 { y = 1; r2 = x; }      처음엔 x = y = 0", [1, 2, 3, 4], size=12)
note(["코드 순서대로 번갈아 실행된다면 어떤 순서든 적어도 한쪽은 상대가 쓴 1을 봐야 해요",
      "그러면 가능한 결과는 (0,1) (1,0) (1,1) 셋뿐 — 이 직관을 '순차적 일관성'이라고 해요",
      "실제 기계와 자바는 이 직관을 기본으로 지켜 주지 않아요"], [1])
note(["코어는 쓰기를 기다리지 않아요: 저장 버퍼에 넣어 두고 바로 다음 명령으로 가요",
      "캐시끼리는 일관성 프로토콜로 맞춰지지만, 저장 버퍼 안의 쓰기는 다른 코어가 볼 수 없어요",
      "x86도 '쓰기 → 다음 읽기' 순서만은 이렇게 바꿔요(TSO). ARM은 더 많이 바꿔요"], [2], color="blue")
note(["r1 = y는 메모리(캐시)에서 y = 0을, r2 = x는 x = 0을 읽어요",
      "각 스레드 안에서 보면 아무 문제가 없어요 — 자기 쓰기는 자기 저장 버퍼에서 바로 보이니까요",
      "다른 스레드에게만 '쓰기가 읽기보다 늦게 일어난 것처럼' 보여요: 재정렬"], [3], color="red")
note(["저장 버퍼는 곧 비워져 메모리는 x = 1, y = 1이 되지만, 두 읽기는 이미 끝났어요",
      "실측(평범한 필드, 500만 번): (0,0)이 135,481번 · 180,267번",
      "release 쓰기 / acquire 읽기로 바꿔도 1,730번 · 69,990번 — 이 순서는 못 막아요"], [4], color="red")
strip("volatile int x, y;    // 또는 VarHandle setVolatile / getVolatile", [5])
note(["volatile 쓰기 뒤에는 울타리(x86: lock addl)가 들어가 저장 버퍼를 비운 뒤에야 다음 읽기를 해요",
      "volatile 접근끼리는 하나의 전체 순서가 있어서, 누군가는 먼저 써야 하고 뒤에 읽는 쪽은 그 1을 봐요",
      "실측: volatile (0,0) 0번 · fullFence() 0번 — 비용은 쓰기 한 번에 약 2.5 ns"], [5], color="green")

# ── ⑥ 컴파일러의 재정렬: 끌어올리기 ────────────────────────────────────
s6 = a.panel(24, 104, 752, 290)
s6 += a.text(44, 134, "작성한 코드", size=12.5, weight="700", color=MUTED)
s6 += a.rect(44, 146, 300, 116, "#FFFFFF", C["gray"][0], rx=10, sw=1.4)
s6 += a.text(456, 134, "C2(JIT)가 만든 모양 — 같은 스레드에선 결과가 같음", size=12.5, weight="700", color=C["red"][0])
s6 += a.rect(456, 146, 300, 116, C["red"][1], C["red"][0], rx=10, sw=1.6)
s6 += a.arrow(352, 204, 446, 204, "red", sw=2.2)
s6 += a.text(399, 194, "끌어올리기", size=11, anchor="middle", weight="700", color=C["red"][0])
for k, s in enumerate(["static boolean stop;", "while (!stop) {", "    n++;", "}"]):
    s6 += a.text(62, 174 + k * 24, s.replace(" ", NB), size=13.5, mono=True, weight="700")
for k, s in enumerate(["boolean r = stop; // 한 번", "if (!r) {", "    while (true) n++;", "}"]):
    s6 += a.text(474, 174 + k * 24, s.replace(" ", NB), size=13.5, mono=True, weight="700", color=C["red"][0] if k == 0 else TEXT)
rows6 = [("기본(JIT, C2)", "3초 뒤에도 돌고 있음 ✗", "red"), ("-Xint 인터프리터만", "0.005 ms 만에 멈춤", "green"),
         ("C1까지만", "0.032 ms 만에 멈춤", "green"), ("volatile boolean", "0.091 ms 만에 멈춤", "green")]
for k, (what, res, col) in enumerate(rows6):
    x = 44 + (k % 2) * 362
    y = 298 + (k // 2) * 40
    s6 += a.rect(x, y, 350, 32, C[col][1], C[col][0], rx=8, sw=1.2)
    s6 += a.text(x + 14, y + 21, what, size=12, weight="700")
    s6 += a.text(x + 336, y + 21, res, size=12, anchor="end", weight="700", color=C[col][0])
a.add(s6, show=[6])
strip("다른 스레드가 0.3초 뒤 stop = true   →   이 스레드는 멈출까?", [6])
note(["같은 스레드 안에서 stop을 바꾸는 코드가 없으니, 컴파일러는 한 번만 읽어도 된다고 판단해요",
      "범인은 캐시가 아니라 컴파일러예요: 같은 코드도 인터프리터·C1에선 바로 멈추고 C2에서만 영원히 돌아요",
      "명세는 이 최적화를 허용해요 — 다른 스레드의 쓰기를 '보여 줘야 할' 이유(happens-before)가 없으니까요"], [6], color="red")

# ── ⑦ happens-before ─────────────────────────────────────────────────
s7 = a.panel(24, 104, 752, 290)
s7 += a.text(200, 134, "스레드 A", size=13, anchor="middle", weight="700", color=C["blue"][0])
s7 += a.text(600, 134, "스레드 B", size=13, anchor="middle", weight="700", color=C["purple"][0])
s7 += f'<line x1="200" y1="144" x2="200" y2="380" stroke="{C["blue"][0]}" stroke-width="2" stroke-dasharray="3 4"/>'
s7 += f'<line x1="600" y1="144" x2="600" y2="380" stroke="{C["purple"][0]}" stroke-width="2" stroke-dasharray="3 4"/>'
s7 += a.box(80, 156, 240, 36, "blue", "data = 42;", size=13.5, bold=True)
s7 += a.box(80, 228, 240, 36, "blue", "ready = true;  // volatile", size=13, bold=True)
s7 += a.arrow(200, 194, 200, 224, "blue", sw=2)
s7 += a.text(212, 214, "프로그램 순서", size=11, color=C["blue"][0], weight="700")
s7 += a.box(480, 268, 240, 36, "purple", "ready를 읽음 → true", size=13, bold=True)
s7 += a.box(480, 336, 240, 36, "purple", "data를 읽음 → 42 보장", size=13, bold=True)
s7 += a.arrow(600, 306, 600, 332, "purple", sw=2)
s7 += a.text(612, 324, "프로그램 순서", size=11, color=C["purple"][0], weight="700")
s7 += a.arrow(322, 248, 476, 284, "green", sw=2.6)
s7 += a.text(410, 230, "happens-before", size=12, anchor="middle", weight="700", color=C["green"][0])
s7 += a.text(410, 246, "volatile 쓰기 → 그 읽기", size=10.5, anchor="middle", color=C["green"][0])
s7 += a.path_arrow("M 322 170 C 560 150, 748 160, 748 262 S 742 354, 726 354", "green", sw=1.6, dash="6 4")
s7 += a.text(500, 198, "전이성: data = 42도 보여요", size=11.5, anchor="middle", weight="700", color=C["green"][0])
a.add(s7, show=[7])
strip("JMM의 약속: A happens-before B이면, A가 쓴 값과 그 앞의 모든 쓰기가 B에게 보인다", [7], size=12)
note(["happens-before를 만드는 것: 같은 스레드의 프로그램 순서 · 모니터 해제 → 같은 모니터의 다음 획득",
      "volatile 쓰기 → 그 값을 읽은 읽기 · start() → 새 스레드의 첫 동작 · 스레드의 끝 → join() 반환 · 전이성",
      "이 사슬이 없는 두 접근 중 하나라도 쓰기면 '데이터 경쟁' — 무엇이 보일지 약속이 없어요"], [7], color="green")

# ── ⑧ 정리 ──────────────────────────────────────────────────────────
sm = a.panel(24, 104, 752, 290)
sm += a.text(44, 134, "실측 (JDK 25, x86-64 2코어)", size=12, weight="700", color=MUTED)
rows = [("SB (0,0) — 평범한 필드, 500만 번", "135,481번 · 180,267번", "red"),
        ("SB (0,0) — release 쓰기 / acquire 읽기", "1,730번 · 69,990번", "red"),
        ("SB (0,0) — volatile · fullFence()", "0번", "green"),
        ("MP (깃발 1, 데이터 0) — 평범한 필드", "3번 · 0번", "red"),
        ("while (!stop) — 평범한 boolean, C2", "3초 뒤에도 돌고 있음", "red"),
        ("쓰기 1번 비용 — 평범 / release / volatile", "0 · 0.31 · 2.46 ns", "gray")]
for k, (what, res, color) in enumerate(rows):
    y = 168 + k * 36
    sm += a.text(44, y, what, size=12.5, weight="700", color=TEXT)
    sm += a.text(756, y, res, size=12.5, anchor="end", weight="700", color=C[color][0] if color != "gray" else TEXT)
a.add(sm, show=[8])
strip("공유 변수는 '같은 락' 또는 'volatile'로 happens-before를 만들어 주고받기", [8], size=12)
note(["재정렬은 CPU(저장 버퍼)와 컴파일러(끌어올리기·순서 바꾸기) 두 곳에서 일어나요",
      "JMM은 재정렬을 허용하는 대신, happens-before가 있는 곳에서만 '보인다'를 보장해요",
      "x86에서 안 보였다고 안전한 게 아니에요 — ARM(애플 실리콘, 클라우드 Graviton)은 더 많이 바꿔요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-09_jmm.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
