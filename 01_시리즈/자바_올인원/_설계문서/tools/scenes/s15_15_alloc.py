"""15-15 객체 생성 과정 — new의 단계, 포인터 밀기, TLAB, 0 채우기·헤더, 생성자 체인, 생성자 없는 길, 탈출 분석"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "new 한 줄의 속사정", "Object Allocation · TLAB · Escape Analysis",
         "new Point(1, 2)는 바이트코드 new, dup, invokespecial 세 줄이에요. JVM은 클래스가 초기화됐는지 확인하고, 크기만큼 메모리를 잡고, 0으로 채우고, 헤더를 쓴 뒤 생성자를 실행해요. "
         "메모리는 스레드마다 미리 떼어 준 TLAB에서 포인터를 미는 것만으로 잡아서 아주 빨라요. 실측으로 TLAB을 끄면 한 스레드에서 8배, 두 스레드에서 44배 느려졌어요. "
         "생성자가 돌기 전에 필드는 이미 0과 null이라서, 부모 생성자가 부른 재정의 메서드는 자식 필드의 기본값을 봐요. clone과 역직렬화는 생성자를 건너뛰어요. "
         "메서드 밖으로 나가지 않는 객체는 JIT의 탈출 분석이 아예 만들지 않아서, 할당이 0바이트가 됐어요.",
         scenes=[(4.8, "① new 한 줄 = 여섯 단계"),
                 (4.4, "② 메모리 잡기: 포인터 밀기"),
                 (4.8, "③ TLAB: 스레드마다 떼어 준 구역"),
                 (4.6, "④ TLAB이 차면: 새 TLAB, 큰 객체는 밖에서"),
                 (4.6, "⑤ 0으로 채우고, 헤더를 쓰고"),
                 (4.8, "⑥ 생성자 체인 — 그리고 덜 만들어진 객체"),
                 (4.4, "⑦ 생성자가 안 도는 길"),
                 (4.8, "⑧ 탈출 분석: 아예 안 만들기")])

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


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 여섯 단계 ─────────────────────────────────────────────────────
a.add(a.rect(44, 120, 220, 262, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(58, 142, "javac가 만든 바이트코드", size=11.5, weight="700", color=TEXT)
      + mono(58, 172, "new  Point", size=12, weight="700", color=C["orange"][0]) + a.text(58, 190, "← ①~⑤ 빈 객체 만들기", size=10.5, color=SUB)
      + mono(58, 220, "dup", size=12, weight="700") + a.text(58, 238, "← 참조를 하나 더(생성자용)", size=10.5, color=SUB)
      + mono(58, 268, "iconst_1", size=12) + mono(58, 288, "iconst_2", size=12)
      + mono(58, 318, "invokespecial", size=12, weight="700", color=C["green"][0]) + mono(58, 336, "  Point.<init>(II)V", size=11, color=C["green"][0])
      + a.text(58, 362, "← ⑥ 생성자 실행", size=10.5, color=SUB), show=[1])
STEPS = [("① 클래스 확인", "로딩·초기화가 끝났나? 아니면 지금(15-08)", "purple"), ("② 크기 계산", "클래스가 이미 알고 있음 — Point는 24 B(15-14)", "purple"),
         ("③ 메모리 잡기", "TLAB에서 포인터 밀기(②·③장면)", "orange"), ("④ 0으로 채우기", "모든 필드 = 0 · false · null", "orange"),
         ("⑤ 헤더 쓰기", "마크 워드 + 클래스 포인터", "orange"), ("⑥ 생성자", "<init> 체인: Object → … → Point", "green")]
for k, (t, d, col) in enumerate(STEPS):
    y = 120 + k * 44
    line, fill = C[col]
    a.add(a.rect(284, y, 472, 38, fill, line, rx=6, sw=1.2) + a.text(298, y + 24, t, size=12, weight="700", color=line) + a.text(420, y + 24, d, size=11.2, color=SUB), show=[1])
strip("Point p = new Point(1, 2);   →   new · dup · iconst_1 · iconst_2 · invokespecial <init>", [1], size=11.8)
note(["new 명령이 ①~⑤를 하고 '덜 만들어진 객체'의 참조를 스택에 올려요. dup으로 복사해 하나는 생성자에, 하나는 결과로 써요.",
      "①은 처음 한 번만 비싸요. 그 뒤로 JIT은 이 확인을 지우고, ②의 크기는 상수로 박아 넣어요.",
      "그래서 빠른 경우 new 한 번은 기계어 수십 줄, 몇 나노초예요(③장면 실측)."], [1])

# ── ② 포인터 밀기 ───────────────────────────────────────────────────
a.add(a.text(52, 134, "Eden의 빈 공간 — 다음 객체는 'top' 자리에", size=12, weight="700", color=TEXT), show=[2])
OBJS = [(0, 24, "Point"), (24, 16, "Integer"), (40, 32, "int[4]"), (72, 24, "Point")]
for st, ln, lab in OBJS:
    a.add(a.rect(52 + st * 6, 150, ln * 6, 46, C["orange"][1], C["orange"][0], rx=3, sw=1.3) + a.text(52 + (st + ln / 2) * 6, 178, lab, size=10.5, anchor="middle", weight="700", color=C["orange"][0]), show=[2])
a.add(a.rect(52 + 96 * 6, 150, 112, 46, "#FFFFFF", C["gray"][0], rx=3, sw=1.1, dash="4 3") + a.text(52 + 96 * 6 + 56, 178, "비어 있음", size=10.5, anchor="middle", color=MUTED), show=[2])
a.add(a.path_arrow(f"M {52 + 96 * 6} 228 L {52 + 96 * 6} 202", "red", sw=2.2) + a.text(52 + 96 * 6, 244, "top", size=12, anchor="middle", weight="700", mono=True, color=C["red"][0]), show=[2])
a.add(a.rect(52, 262, 704, 120, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(66, 286, "할당 = 포인터 밀기 (bump the pointer)", size=12.3, weight="700", color=TEXT)
      + mono(66, 314, "obj = top;  top = top + 24;  if (top > end) → 느린 길", size=11.5, weight="700")
      + a.text(66, 342, "빈 칸 목록을 뒤지지 않아요. GC가 살아남은 객체를 옮겨 Eden을 통째로 비워 두니까요(16장).", size=11.2, color=SUB)
      + a.text(66, 366, "C의 malloc이 '맞는 빈칸 찾기'인 것과 달라요. 자바의 new가 빠른 이유예요.", size=11.2, color=SUB), show=[2])
strip("Eden 리전은 항상 '앞에서부터 차고, 뒤는 비어 있음' — 그래서 더하기 한 번이면 끝", [2], size=12)
note(["다만 Eden은 모든 스레드가 함께 써요. 여러 스레드가 동시에 top을 밀면 같은 자리를 받을 수 있어요.",
      "그래서 공유 top을 밀 때는 원자적 연산(CAS)이 필요하고, 스레드가 많으면 여기서 줄을 서요.",
      "해결책이 다음 장면의 TLAB이에요. 스레드마다 Eden을 미리 떼어 줘요."], [2])

# ── ③ TLAB ─────────────────────────────────────────────────────────
a.add(a.text(52, 134, "Eden을 스레드별 조각(TLAB)으로 — 자기 조각 안에서는 잠금 없이 포인터 밀기", size=12, weight="700", color=TEXT), show=[3])
for k, (t, fill_w) in enumerate([("스레드 A", 150), ("스레드 B", 90), ("스레드 C", 200)]):
    x = 52 + k * 236
    a.add(a.rect(x, 150, 220, 44, "#FFFFFF", C["blue"][0], rx=4, sw=1.4) + a.rect(x, 150, fill_w, 44, C["orange"][1], C["orange"][0], rx=4, sw=1.1)
          + a.text(x + 8, 177, t, size=11, weight="700", color=C["orange"][0])
          + a.path_arrow(f"M {x + fill_w} 236 L {x + fill_w} 198", "red", sw=1.8) + a.text(x + fill_w, 250, "top", size=10, anchor="middle", mono=True, color=C["red"][0]), show=[3])
a.add(a.rect(52, 266, 704, 116, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)
      + a.text(66, 290, "실측: new int[4]를 스레드마다 2,000만 번 (ns/개, 새 JVM 3번 중 가운데)", size=12, weight="700", color=TEXT)
      + mono(66, 320, "스레드 1개   TLAB 켬   4.1 ns   TLAB 끔  33.8 ns   (8배)", size=12, weight="700")
      + mono(66, 346, "스레드 2개   TLAB 켬   5.7 ns   TLAB 끔 252.0 ns   (44배)", size=12, weight="700", color=C["red"][0])
      + a.text(66, 372, "TLAB을 끄면 모든 할당이 공유 top을 원자적으로 밀어야 해서, 스레드가 늘수록 서로 기다려요.", size=11, color=SUB), show=[3])
strip("TLAB = Thread-Local Allocation Buffer · -XX:+UseTLAB (기본)", [3])
note(["TLAB은 '할당만' 스레드 전용이에요. 만든 객체는 여전히 힙에 있고 모든 스레드가 볼 수 있어요.",
      "TLAB 크기는 스레드의 할당 속도에 맞춰 GC 때마다 조절돼요(ResizeTLAB). 많이 만드는 스레드는 큰 TLAB을 받아요.",
      "-XX:-UseTLAB은 실험용이에요. 운영에서 끌 이유는 없어요."], [3])

# ── ④ TLAB이 차면 ──────────────────────────────────────────────────
a.add(a.rect(52, 124, 330, 44, "#FFFFFF", C["blue"][0], rx=4, sw=1.4) + a.rect(52, 124, 300, 44, C["orange"][1], C["orange"][0], rx=4, sw=1.1)
      + a.rect(352, 124, 30, 44, C["gray"][1], C["gray"][0], rx=2, sw=1.1) + a.text(367, 150, "?", size=12, anchor="middle", weight="700", color=MUTED)
      + a.text(52, 188, "남은 칸(30)보다 큰 객체가 오면", size=11.2, color=SUB), show=[4])
a.add(a.arrow(392, 146, 440, 146, "blue", sw=2), show=[4])
a.add(a.rect(448, 124, 308, 44, "#FFFFFF", C["blue"][0], rx=4, sw=1.4) + a.rect(448, 124, 40, 44, C["orange"][1], C["orange"][0], rx=4, sw=1.1)
      + a.text(602, 188, "새 TLAB을 받음(refill) · 옛 TLAB의 끝은 버림(waste)", size=11.2, anchor="middle", color=SUB), show=[4])
a.add(a.rect(52, 206, 704, 70, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(66, 228, "GC 때 찍힌 TLAB 통계 (-Xlog:gc+tlab=debug, 실측)", size=12, weight="700", color=TEXT)
      + mono(66, 254, "TLAB totals: thrds: 3 refills: 56 max: 51 slow allocs: 1 … waste: 4.2%", size=11.2), show=[4])
a.add(a.rect(52, 288, 704, 94, C["red"][1], C["red"][0], rx=8, sw=1.2)
      + a.text(66, 312, "TLAB 밖에서 잡는 경우 (느린 길)", size=12, weight="700", color=C["red"][0])
      + a.text(66, 332, "· 남은 칸이 적은데 버리기엔 아까울 때 — 이번 객체만 공유 Eden에서 (slow allocs)", size=11.2, color=SUB)
      + a.text(66, 352, "· 아주 큰 객체 — G1에서는 리전 절반(실측 환경 512 KiB)을 넘으면 큰 객체 리전에 바로(16-08)", size=11.2, color=SUB)
      + a.text(66, 372, "· Eden이 다 찼을 때 — 여기서 젊은 GC가 일어나요", size=11.2, color=SUB), show=[4])
strip("빠른 길: TLAB 안에서 포인터 밀기  ·  느린 길: 새 TLAB · 공유 Eden · 큰 객체 리전 · GC", [4], size=11.8)
note(["refill이 잦으면 TLAB이 작은 것이고, waste가 크면 TLAB 끝을 많이 버린 거예요. JVM이 둘의 균형을 맞추려고 크기를 조절해요.",
      "느린 길은 JVM 런타임 함수를 부르는 길이라 수백 ns~수 µs예요. 그래도 대부분의 할당은 빠른 길로 끝나요.",
      "할당이 너무 많아 Eden이 자주 차면, 그 비용은 할당이 아니라 GC로 나타나요(16-04)."], [4])

# ── ⑤ 0으로 채우고 헤더 ────────────────────────────────────────────
a.add(a.text(52, 134, "생성자가 돌기 전의 Point — 이미 '완성된 모양'", size=12, weight="700", color=TEXT), show=[5])
SEG = [(0, 8, "마크 워드 …01", "purple"), (8, 4, "클래스", "blue"), (12, 4, "x = 0", "orange"), (16, 4, "y = 0", "orange"), (20, 4, "패딩", "gray")]
for st, ln, lab, col in SEG:
    line, fill = C[col]
    a.add(a.rect(52 + st * 20, 148, ln * 20, 44, fill, line, rx=3, sw=1.3) + a.text(52 + (st + ln / 2) * 20, 175, lab, size=10.8, anchor="middle", weight="700", color=line), show=[5])
a.add(a.rect(560, 140, 196, 110, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(574, 162, "④ 0으로 채우기", size=11.8, weight="700", color=TEXT)
      + a.text(574, 186, "필드 전부 0 · null", size=11, color=SUB) + a.text(574, 206, "그래서 지역 변수와 달리", size=11, color=SUB)
      + a.text(574, 226, "필드는 초기화 안 해도 됨", size=11, color=SUB), show=[5])
a.add(a.rect(52, 266, 704, 116, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)
      + a.text(66, 290, "0으로 채우는 비용은 크기에 비례 (new long[n] 한 번, 실측)", size=12, weight="700", color=TEXT)
      + mono(66, 318, "long[    16]      144 B      14 ns", size=11.3) + mono(66, 340, "long[ 1,024]    8,208 B     869 ns", size=11.3)
      + mono(400, 318, "long[ 16,384]  131,088 B   12.4 µs", size=11.3) + mono(400, 340, "long[131,072]  1 MiB       61.8 µs", size=11.3)
      + a.text(66, 368, "1 KiB당 약 60~100 ns — 큰 배열을 자주 새로 만들면 '0 채우기'만으로 시간이 들어요", size=11, color=SUB), show=[5])
strip("④ 메모리를 0으로 → ⑤ 헤더(마크 워드·클래스 포인터) → 이제 '객체'지만 아직 생성자 전", [5], size=11.8)
note(["0으로 채우기 덕분에 자바는 '쓰레기 값'을 읽는 일이 없어요. 필드의 기본값(0, false, null)이 바로 이거예요(04-03).",
      "헤더를 쓰고 나면 GC도 이 객체를 '이런 클래스의, 이런 크기의 객체'로 알아봐요.",
      "TLAB은 미리 0으로 채워 두지 않아요(ZeroTLAB 기본 false). 객체를 만들 때 그 크기만큼만 채워요."], [5])

# ── ⑥ 생성자 체인 ──────────────────────────────────────────────────
CH = [("Object.<init>", "아무것도 안 함", "gray"), ("Parent.<init>", "seen = describe();  ← 재정의된 메서드!", "blue"), ("Child.<init>", "m = 7; s = \"x\";  (필드 초기값)", "green")]
for k, (m, d, col) in enumerate(CH):
    y = 184 + k * 58
    line, fill = C[col]
    a.add(a.rect(52, y, 360, 48, fill, line, rx=6, sw=1.3) + mono(66, y + 20, m, size=11.5, weight="700", color=line) + mono(66, y + 38, d, size=10.6, color=SUB), show=[6])
a.add(a.text(52, 140, "호출은 Child → Parent → Object로 들어가고,", size=11, color=SUB) + a.text(52, 160, "본문은 ↓ Object → Parent → Child 순으로 실행", size=11, weight="700", color=TEXT), show=[6])
a.add(a.rect(430, 124, 326, 124, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(444, 148, "부모 생성자 안에서 자식 메서드 호출", size=12, weight="700", color=C["red"][0])
      + mono(444, 176, "class Child { int m = 7; String s = \"x\"; }", size=10.4)
      + mono(444, 204, "부모가 본 값 → 0/null", size=11.5, weight="700", color=C["red"][0])
      + a.text(444, 232, "자식 필드는 아직 ④의 기본값", size=11, color=SUB), show=[6])
a.add(a.rect(430, 258, 326, 124, C["green"][1], C["green"][0], rx=8, sw=1.3)
      + a.text(444, 282, "자바 25: super() 앞에서 대입 (JEP 513)", size=12, weight="700", color=C["green"][0])
      + mono(444, 308, "Early() { m = 7; s = \"x\"; super(); }", size=10.6)
      + mono(444, 334, "부모가 본 값 → 7/x", size=11.5, weight="700", color=C["green"][0])
      + mono(444, 360, "putfield ×2 → invokespecial", size=10.6, color=SUB), show=[6])
strip("<init> 체인: 자식 생성자가 먼저 불리지만, 첫 일은 부모 생성자 부르기", [6])
note(["new가 끝난 뒤 생성자가 끝나기 전까지, 객체는 '모양은 완성, 값은 기본값'인 상태예요. 이때 this가 새면 덜 만들어진 객체가 보여요(04-06).",
      "자바 25의 유연한 생성자 본문은 super() 앞에서 자기 필드를 채울 수 있게 해요. 바이트코드로는 putfield가 invokespecial보다 먼저예요.",
      "JVM은 원래부터 이걸 허용했어요. 내부 클래스의 this$0가 그렇게 채워져요. 자바 언어가 이제야 열어 준 거예요."], [6])

# ── ⑦ 생성자가 안 도는 길 ───────────────────────────────────────────
PATHS = [("new Box()", "+1", "+1", "v=1", "green"), ("리플렉션 newInstance()", "+1", "+1", "v=1", "green"),
         ("clone()", "+0", "+0", "v=1 (복사)", "orange"), ("역직렬화 readObject()", "+1", "+0", "v=42 (스트림에서)", "red")]
a.add(a.text(52, 134, "class Box extends Base implements Serializable, Cloneable — 생성자 호출 횟수 (실측)", size=11.8, weight="700", color=TEXT)
      + a.text(330, 160, "Base()", size=11, weight="700", color=MUTED) + a.text(420, 160, "Box()", size=11, weight="700", color=MUTED) + a.text(510, 160, "결과 필드", size=11, weight="700", color=MUTED), show=[7])
for k, (how, b, x, v, col) in enumerate(PATHS):
    y = 170 + k * 46
    line, fill = C[col]
    a.add(a.rect(52, y, 704, 38, fill, line, rx=6, sw=1.2) + mono(66, y + 24, how, size=11.5, weight="700") + mono(330, y + 24, b, size=12, weight="700", color=line)
          + mono(420, y + 24, x, size=12, weight="700", color=line) + a.text(510, y + 24, v, size=11.2, color=SUB), show=[7])
a.add(a.text(52, 372, "Base는 Serializable이 아니라서, 역직렬화는 Base의 인자 없는 생성자만 부르고 Box 부분은 스트림 값으로 채워요.", size=10.8, color=SUB), show=[7])
strip("new · 리플렉션 = 생성자 실행  ·  clone · 역직렬화 = 생성자 없이 객체가 생김", [7], size=12)
note(["clone은 헤더만 새로 쓰고 필드를 통째로 복사해요. 생성자에 넣어 둔 검증이나 등록 코드는 돌지 않아요(04-18).",
      "역직렬화도 생성자 없이 객체를 만들고 필드를 스트림에서 채워요. 그래서 '생성자에서 검증했으니 안전'이 깨져요(24장).",
      "불변식을 지키려면 readObject·readResolve에서 다시 검증하거나, 레코드(생성자를 거쳐 역직렬화됨)를 쓰세요."], [7])

# ── ⑧ 탈출 분석 ────────────────────────────────────────────────────
a.add(mono(52, 134, "for (…) { Point p = new Point(i, i + 1); s += p.x + p.y; }   // p는 밖으로 안 나감", size=11.2, weight="700"), show=[8])
ROWS = [("기본(C2 탈출 분석)", 0.0, 0.26, "green"), ("-XX:-DoEscapeAnalysis", 24.0, 5.35, "orange"), ("-Xint (인터프리터)", 24.0, 31.52, "red")]
a.add(a.text(270, 160, "반복 1번당 할당", size=11, weight="700", color=MUTED) + a.text(520, 160, "반복 1번당 시간", size=11, weight="700", color=MUTED), show=[8])
for k, (nm, b, ns, col) in enumerate(ROWS):
    y = 172 + k * 50
    line, fill = C[col]
    a.add(a.text(52, y + 24, nm, size=11.5, weight="700", color=line) + a.rect(270, y + 8, max(b * 8, 3), 22, fill, line, rx=3, sw=1.2)
          + mono(278 + max(b * 8, 3), y + 24, f"{b:.0f} B", size=11.2, weight="700", color=line)
          + a.rect(520, y + 8, max(ns * 5, 3), 22, fill, line, rx=3, sw=1.2) + mono(528 + max(ns * 5, 3), y + 24, f"{ns:.2f} ns", size=11, weight="700", color=line), show=[8])
a.add(a.text(52, 344, "탈출 분석이 'p는 이 메서드 밖으로 안 나간다'를 증명하면, 객체를 만들지 않고 x·y를 지역 변수(레지스터)로 바꿔요.", size=11, color=SUB)
      + a.text(52, 366, "스칼라 치환(scalar replacement) — 할당도, 0 채우기도, 헤더도, GC 부담도 없어요.", size=11, weight="700", color=TEXT), show=[8])
strip("탈출 분석(DoEscapeAnalysis) + 할당 제거(EliminateAllocations) — C2 기본 켜짐", [8], size=12)
note(["그래서 '짧게 쓰고 버리는 작은 객체'는 생각보다 싸요. 실측 0바이트, 반복당 0.26 ns였어요.",
      "단, 메서드 밖으로 나가거나(필드·컬렉션에 저장, 반환), 인라인이 안 된 메서드에 넘기면 탈출로 봐서 진짜로 만들어요.",
      "인터프리터와 C1 단계에서는 늘 만들어요. 시작 직후와 JIT 전의 코드가 할당을 더 많이 하는 이유예요(17장)."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-15_alloc.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
