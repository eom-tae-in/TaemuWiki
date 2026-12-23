"""15-11 런타임 데이터 영역 — PC·JVM 스택·네이티브 스택(스레드마다) / 힙·메서드 영역·코드 캐시(공유)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "JVM 안의 메모리 지도", "Run-Time Data Areas",
         "JVM 명세는 실행 중에 쓰는 메모리를 여러 영역으로 나눠요. 스레드마다 하나씩 있는 것은 PC 레지스터(지금 실행 중인 바이트코드 위치), JVM 스택(메서드 호출마다 프레임 하나), 네이티브 메서드 스택이에요. "
         "모든 스레드가 함께 쓰는 것은 힙(객체와 배열), 메서드 영역(클래스 구조, HotSpot에서는 Metaspace), 그리고 HotSpot의 코드 캐시(JIT이 만든 기계어)예요. "
         "static 필드의 값과 문자열 풀은 힙에 있어요. 실측으로 스레드 200개가 스택을 201 MiB 예약하고 20 MiB만 실제로 썼고, 64 MiB짜리 static 배열은 힙을 늘렸어요. "
         "영역마다 넘칠 때의 오류가 달라요: StackOverflowError, Java heap space, Metaspace, direct buffer memory.",
         scenes=[(4.8, "① 지도: 스레드마다 있는 것 · 모두가 함께 쓰는 것"),
                 (4.4, "② PC 레지스터: 지금 실행 중인 바이트코드 위치"),
                 (4.6, "③ JVM 스택: 호출마다 프레임 하나"),
                 (4.4, "④ 스택은 스레드마다 — 예약은 크게, 확보는 쓴 만큼"),
                 (4.6, "⑤ 힙: 객체와 배열, 모든 스레드가 공유"),
                 (4.8, "⑥ 메서드 영역 = Metaspace, static 값은 힙에"),
                 (4.6, "⑦ 코드 캐시와 네이티브 쪽"),
                 (4.8, "⑧ 넘치면: 영역마다 다른 오류")])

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


def mono(x, y, s, size=11, color=TEXT, weight=None):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 지도 ─────────────────────────────────────────────────────────
a.add(a.text(44, 128, "스레드마다 (스레드가 생길 때 만들고 끝날 때 버림)", size=12, weight="700", color=C["blue"][0]), show=[1])
for k, t in enumerate(["main", "worker-1", "worker-2"]):
    x = 44 + k * 116
    line, fill = C["blue"]
    a.add(a.rect(x, 138, 108, 236, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 54, 158, t, size=11.5, anchor="middle", mono=True, weight="700", color=line)
          + a.rect(x + 8, 168, 92, 30, fill, line, rx=5, sw=1.1) + a.text(x + 54, 188, "PC", size=11.5, anchor="middle", weight="700", color=line)
          + a.rect(x + 8, 206, 92, 108, fill, line, rx=5, sw=1.1) + a.text(x + 54, 224, "JVM 스택", size=11.5, anchor="middle", weight="700", color=line), show=[1])
    for f in range(3):
        a.add(a.rect(x + 16, 290 - f * 20, 76, 17, "#FFFFFF", line, rx=3, sw=1) + a.text(x + 54, 302.7 - f * 20, "프레임", size=12, anchor="middle", color=SUB), show=[1])
    a.add(a.rect(x + 8, 322, 92, 44, C["gray"][1], C["gray"][0], rx=5, sw=1.1) + a.text(x + 54, 341, "네이티브", size=10.5, anchor="middle", weight="700", color=MUTED)
          + a.text(x + 54, 357, "메서드 스택", size=10.5, anchor="middle", weight="700", color=MUTED), show=[1])
a.add(a.text(408, 128, "모든 스레드가 함께 (JVM이 시작할 때 만듦)", size=12, weight="700", color=C["orange"][0]), show=[1])
a.add(a.rect(408, 138, 348, 96, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(424, 162, "힙", size=14, weight="700", color=C["orange"][0])
      + a.text(424, 184, "객체 · 배열 · Class 객체(static 값) · 문자열 풀", size=11.3, color=SUB) + a.text(424, 206, "GC가 관리 (16장)", size=11, color=MUTED), show=[1])
for k in range(7):
    a.add(a.rect(560 + k * 26, 196, 20, 20, "#FFFFFF", C["orange"][0], rx=10, sw=1.1), show=[1])
a.add(a.rect(408, 244, 348, 62, C["purple"][1], C["purple"][0], rx=8, sw=1.5) + a.text(424, 268, "메서드 영역 = Metaspace", size=13, weight="700", color=C["purple"][0])
      + a.text(424, 290, "클래스 구조 · 메서드 바이트코드 · 상수 풀 (네이티브 메모리)", size=11, color=SUB), show=[1])
a.add(a.rect(408, 316, 348, 58, C["green"][1], C["green"][0], rx=8, sw=1.5) + a.text(424, 340, "코드 캐시 (HotSpot)", size=13, weight="700", color=C["green"][0])
      + a.text(424, 360, "JIT이 만든 기계어 (17장)", size=11, color=SUB), show=[1])
strip("JVMS 2.5 Run-Time Data Areas: pc · JVM stack · native stack | heap · method area", [1], size=12)
note(["명세가 정한 영역은 여섯이에요: PC 레지스터, JVM 스택, 네이티브 메서드 스택(스레드마다), 힙, 메서드 영역, 런타임 상수 풀(공유).",
      "런타임 상수 풀은 클래스마다 하나씩 메서드 영역 안에 있어요. 코드 캐시는 명세에 없는 HotSpot의 영역이에요.",
      "스레드마다 있는 것은 동기화가 필요 없어요. 공유하는 것은 경쟁이 생길 수 있어요(13장의 출발점)."], [1])

# ── ② PC ───────────────────────────────────────────────────────────
CODE = [("0", "getstatic System.out"), ("3", "ldc \"② 프레임마다…\""), ("5", "invokevirtual println"), ("8", "invokestatic where()"),
        ("11", "istore_0"), ("12", "invokestatic where()"), ("15", "iconst_0 · iadd"), ("…", "…"), ("28", "invokestatic where()  ← 반복문 안")]
a.add(a.rect(44, 120, 360, 262, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(58, 142, "javap -c AreasDemo — pc() 메서드", size=11.5, weight="700", color=TEXT), show=[2])
for k, (bci, ins) in enumerate(CODE):
    y = 166 + k * 24
    col = C["yellow"][0] if bci in ("8", "12", "28") else TEXT
    a.add(mono(64, y, f"{bci:>3}: {ins}", size=11.2, color=col, weight="700" if bci in ("8", "12", "28") else None), show=[2])
a.add(a.path_arrow("M 40 234 L 56 234", "yellow", sw=3), show=[2])
a.add(a.rect(420, 120, 336, 262, C["blue"][1], C["blue"][0], rx=8, sw=1.3)
      + a.text(434, 144, "실측: 부른 쪽 프레임의 '지금 위치'", size=12.3, weight="700", color=C["blue"][0])
      + mono(434, 172, "StackFrame.getByteCodeIndex()", size=11)
      + mono(434, 202, "첫 호출       bci = 8", size=11.5, weight="700")
      + mono(434, 224, "둘째 호출     bci = 12", size=11.5, weight="700")
      + mono(434, 246, "반복문 안 ×2  bci 합 = 56", size=11.5, weight="700")
      + a.text(434, 280, "28에서 두 번 → 같은 명령, 같은 위치", size=11.2, color=SUB)
      + a.text(434, 308, "PC는 '다음에 실행할 명령'을 가리키는", size=11.2, color=SUB)
      + a.text(434, 328, "스레드마다의 책갈피예요.", size=11.2, color=SUB)
      + a.text(434, 360, "네이티브 메서드 실행 중에는 정의되지 않음", size=10.8, color=MUTED), show=[2])
strip("PC 레지스터 = 이 스레드가 지금 실행 중인 바이트코드 명령의 주소(bci)", [2])
note(["스레드가 여럿이면 각자 다른 메서드의 다른 위치를 실행하니, 위치도 스레드마다 하나씩 있어야 해요.",
      "스레드가 다른 스레드로 바뀌었다가 돌아와도 PC 덕분에 이어서 실행해요. 예외 처리표·스택 트레이스의 줄 번호도 이 위치로 찾아요(15-03).",
      "JIT으로 컴파일된 코드에서는 진짜 CPU의 PC를 쓰고, 필요할 때 bci로 되돌려 알려 줘요(역최적화, 17장)."], [2])

# ── ③ JVM 스택 ─────────────────────────────────────────────────────
FR = [("main(String[])", "args", "#E7F0FF"), ("pc()", "x · y · z · i", "#E7F0FF"), ("where()", "(지역 없음)", "#FFF3BF")]
for k, (m, loc, fill) in enumerate(FR):
    y = 312 - k * 70
    a.add(a.rect(52, y, 300, 62, fill, C["blue"][0], rx=6, sw=1.4) + a.text(66, y + 22, m, size=12, mono=True, weight="700", color=C["blue"][0])
          + a.text(66, y + 44, "지역 변수: " + loc, size=10.8, color=SUB) + a.text(338, y + 44, "피연산자 스택", size=10.5, anchor="end", color=MUTED), show=[3])
a.add(a.text(52, 160, "↑ 호출하면 쌓이고(push), 끝나면 빠져요(pop)", size=11.2, color=SUB), show=[3])
a.add(a.rect(52, 128, 300, 20, "none", C["blue"][0], rx=4, sw=1, dash="4 3") + a.text(202, 143, "다음 호출", size=10, anchor="middle", color=MUTED), show=[3])
a.add(a.rect(380, 120, 376, 128, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(394, 144, "프레임 하나에 든 것 (15-04)", size=12.3, weight="700", color=TEXT)
      + a.text(394, 170, "· 지역 변수 배열 — this, 매개변수, 지역 변수", size=11.2, color=SUB)
      + a.text(394, 194, "· 피연산자 스택 — 계산 중간값", size=11.2, color=SUB)
      + a.text(394, 218, "· 프레임 데이터 — 돌아갈 곳, 상수 풀 참조", size=11.2, color=SUB)
      + a.text(394, 240, "크기는 컴파일 때 정해짐(max_locals·max_stack)", size=10.8, color=MUTED), show=[3])
a.add(a.rect(380, 258, 376, 124, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(394, 282, "끝없이 쌓으면", size=12.3, weight="700", color=C["red"][0])
      + mono(394, 308, "static void down() { depth++; down(); }", size=10.8)
      + mono(394, 336, "→ java.lang.StackOverflowError", size=11.3, weight="700", color=C["red"][0])
      + a.text(394, 360, "깊이 22,237에서 (기본 -Xss 1 MiB, 실측)", size=11, color=SUB), show=[3])
strip("스택의 한 칸 = 프레임 = 메서드 호출 하나 — 맨 위가 지금 실행 중", [3])
note(["실측 스택(StackWalker): where → pc @bci 61 → main @bci 15. 스택 트레이스가 바로 이 프레임 목록이에요.",
      "프레임 크기는 컴파일할 때 정해져서 실행 중에 늘지 않아요. 몇 층까지 쌓이는지는 -Xss와 프레임 크기가 정해요(15-12).",
      "지역 변수는 프레임 안에 있어서 다른 스레드가 볼 수 없어요. 그래서 지역 변수는 스레드 안전해요(가리키는 객체는 별개)."], [3])

# ── ④ 스레드마다 스택 ──────────────────────────────────────────────
a.add(a.text(52, 134, "스레드 200개를 더 만들 때 — NMT 'Thread' 항목 (실측)", size=12, weight="700", color=TEXT), show=[4])
BARS = [("예약(reserved)", 18568, 224392, "blue"), ("확보(committed)", 948, 21776, "orange")]
for k, (nm, before, after, col) in enumerate(BARS):
    y = 160 + k * 96
    line, fill = C[col]
    wb, wa = before / 224392 * 460, after / 224392 * 460
    a.add(a.text(52, y + 18, nm, size=12, weight="700", color=line)
          + a.text(52, y + 44, "전", size=10.5, color=MUTED) + a.rect(80, y + 30, max(wb, 2), 20, fill, line, rx=3, sw=1.1) + a.text(88 + max(wb, 2), y + 45, f"{before / 1024:,.1f} MiB (19개)", size=11, color=SUB)
          + a.text(52, y + 74, "후", size=10.5, color=MUTED) + a.rect(80, y + 60, wa, 20, fill, line, rx=3, sw=1.1) + a.text(88 + wa, y + 75, f"{after / 1024:,.1f} MiB (220개)", size=11, weight="700", color=line), show=[4])
a.add(a.text(52, 366, "스레드 하나에 예약 1 MiB(-Xss) · 실제로 쓴 페이지만 확보 ≈ 100 KiB", size=11.5, weight="700", color=TEXT), show=[4])
strip("java -XX:NativeMemoryTracking=summary … · jcmd <pid> VM.native_memory summary", [4], size=12)
note(["스택은 스레드가 생길 때 운영체제에서 주소 공간을 -Xss만큼 예약하고, 실제로 닿은 페이지만 메모리를 써요.",
      "HotSpot은 JVM 스택과 네이티브 메서드 스택을 따로 두지 않고 운영체제 스레드의 스택 하나를 함께 써요.",
      "그래서 스레드 수천 개는 힙 밖의 메모리를 먹어요. 가상 스레드는 스택을 힙에 두어 이 문제를 피해요(14-15)."], [4])

# ── ⑤ 힙 ──────────────────────────────────────────────────────────
POOLS = [("G1 Eden Space", "HEAP", "1.0 / 14.0", "orange"), ("G1 Survivor Space", "HEAP", "0.0 / 0.0", "orange"), ("G1 Old Gen", "HEAP", "1.1 / 82.0 (최대 1,496)", "orange")]
a.add(a.text(52, 134, "MemoryPoolMXBean — 힙 풀 (사용 / 확보 MiB, 시작 직후)", size=12, weight="700", color=TEXT), show=[5])
for k, (nm, ty, v, col) in enumerate(POOLS):
    y = 146 + k * 40
    line, fill = C[col]
    a.add(a.rect(52, y, 400, 32, fill, line, rx=6, sw=1.2) + mono(66, y + 21, nm, size=11.3, weight="700") + a.text(440, y + 21, v, size=11, anchor="end", mono=True, color=SUB), show=[5])
for k, t in enumerate(["main", "worker-1", "worker-2"]):
    y = 290 + k * 30
    a.add(a.rect(52, y, 96, 22, C["blue"][1], C["blue"][0], rx=5, sw=1.1) + a.text(100, y + 15, t, size=10.5, anchor="middle", mono=True, color=C["blue"][0]), show=[5])
    a.add(a.arrow(150, y + 11, 300, 318, "blue", sw=1.3), show=[5])
a.add(a.rect(304, 296, 148, 46, C["orange"][1], C["orange"][0], rx=8, sw=1.4) + a.text(378, 316, "같은 객체", size=12, anchor="middle", weight="700", color=C["orange"][0])
      + a.text(378, 334, "new Order()", size=10.5, anchor="middle", mono=True, color=SUB), show=[5])
a.add(a.rect(470, 134, 286, 248, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(484, 158, "넘치면 (실측, -Xmx32m)", size=12.3, weight="700", color=C["red"][0])
      + mono(484, 186, "while (true)", size=10.8) + mono(484, 204, "  list.add(new long[65536]);", size=10.8)
      + mono(484, 230, "→ OutOfMemoryError:", size=11, weight="700", color=C["red"][0])
      + mono(484, 248, "  Java heap space", size=11, weight="700", color=C["red"][0])
      + mono(484, 282, "new long[Integer.MAX_VALUE]", size=10.8)
      + mono(484, 306, "→ OutOfMemoryError: Requested", size=10.6, weight="700", color=C["red"][0])
      + mono(484, 324, "  array size exceeds VM limit", size=10.6, weight="700", color=C["red"][0])
      + a.text(484, 356, "힙이 남아도 배열 길이 한도에 걸림", size=10.8, color=SUB), show=[5])
strip("힙 = new로 만든 모든 객체와 배열 — 어느 스레드든 참조만 있으면 접근", [5])
note(["힙은 JVM 하나에 하나예요. 스레드 셋이 같은 객체를 가리킬 수 있고, 그래서 동시성 문제가 여기서 생겨요.",
      "G1은 힙을 Eden·Survivor(젊은 세대)와 Old로 나눠 관리해요. 세대 구분과 GC는 16장이에요.",
      "-Xms는 처음 확보, -Xmx는 최대예요. 실측 최대 1,496 MiB는 이 컨테이너 메모리(5.84 GiB)의 1/4쯤이에요."], [5])

# ── ⑥ 메서드 영역 ─────────────────────────────────────────────────
a.add(a.rect(44, 120, 340, 262, C["purple"][1], C["purple"][0], rx=8, sw=1.4)
      + a.text(58, 144, "메서드 영역 = Metaspace (네이티브)", size=12.5, weight="700", color=C["purple"][0])
      + a.text(58, 172, "· 클래스 구조: 이름, 부모, 필드·메서드 목록", size=11.2, color=TEXT)
      + a.text(58, 196, "· 메서드의 바이트코드, 예외 표", size=11.2, color=TEXT)
      + a.text(58, 220, "· 런타임 상수 풀 (클래스마다)", size=11.2, color=TEXT)
      + a.text(58, 244, "· vtable · itable (15-06)", size=11.2, color=TEXT)
      + a.text(58, 280, "Compressed Class Space(최대 1 GiB)는", size=10.8, color=SUB)
      + a.text(58, 300, "Metaspace 중 클래스 구조만 따로 담는 칸", size=10.8, color=SUB)
      + a.text(58, 334, "로더째 내려감 (15-10)", size=11, weight="700", color=C["purple"][0])
      + a.text(58, 358, "기본 최대: 제한 없음 (-XX:MaxMetaspaceSize)", size=10.8, color=MUTED), show=[6])
a.add(a.rect(400, 120, 356, 262, C["orange"][1], C["orange"][0], rx=8, sw=1.4)
      + a.text(414, 144, "힙에 있는 것 (자바 7부터)", size=12.5, weight="700", color=C["orange"][0])
      + mono(414, 174, "class Big { static byte[] DATA", size=10.8) + mono(414, 192, "    = new byte[64 << 20]; }", size=10.8)
      + mono(414, 220, "Big 초기화 → 힙 +65.0 MiB", size=11.3, weight="700", color=C["orange"][0])
      + mono(414, 240, "           Metaspace +0.01 MiB", size=11.3, weight="700", color=C["purple"][0])
      + a.text(414, 276, "· static 필드의 값: 힙의 Class 객체 안 (7)", size=11, color=TEXT)
      + a.text(414, 300, "· 문자열 풀(intern): 힙 (7)", size=11, color=TEXT)
      + a.text(414, 324, "· Class 객체 자체: 힙", size=11, color=TEXT)
      + a.text(414, 356, "자바 7까지의 PermGen은 힙 옆의 고정 크기 영역", size=10.6, color=MUTED), show=[6])
strip("명세의 '메서드 영역'을 HotSpot은 Metaspace(클래스 메타데이터) + 힙(static 값·문자열)으로 구현", [6], size=11.6)
note(["명세는 메서드 영역을 '논리적으로 힙의 일부'라고만 하고 위치·GC 여부를 구현에 맡겨요(JVMS 2.5.4).",
      "HotSpot은 자바 8에서 PermGen을 없애고 클래스 메타데이터를 네이티브 메모리의 Metaspace로 옮겼어요(JEP 122, 15-13).",
      "그래서 '64 MiB static 배열'은 Metaspace가 아니라 힙을 늘려요. static 데이터가 많으면 힙을 키워야 해요."], [6])

# ── ⑦ 코드 캐시와 네이티브 쪽 ─────────────────────────────────────
CH = [("CodeHeap 'non-nmethods'", "1.3 / 2.4 (최대 6)", "인터프리터·스텁 등 JVM 내부 코드"), ("CodeHeap 'profiled nmethods'", "0.1 / 2.4 (최대 117)", "C1이 프로파일을 넣어 만든 코드"),
      ("CodeHeap 'non-profiled nmethods'", "0.1 / 2.4 (최대 117)", "C2가 최적화한 코드")]
a.add(a.text(52, 134, "코드 캐시 — 자바 9부터 세 칸 (사용 / 확보 MiB, 실측)", size=12, weight="700", color=TEXT), show=[7])
for k, (nm, v, d) in enumerate(CH):
    y = 146 + k * 52
    line, fill = C["green"]
    a.add(a.rect(52, y, 704, 44, fill, line, rx=6, sw=1.2) + mono(66, y + 19, nm, size=11.2, weight="700") + a.text(66, y + 37, d, size=10.6, color=SUB)
          + a.text(742, y + 27, v, size=11, anchor="end", mono=True, color=line), show=[7])
a.add(a.rect(52, 308, 340, 74, C["gray"][1], C["gray"][0], rx=8, sw=1.2)
      + a.text(66, 330, "네이티브 메서드 스택", size=12, weight="700", color=MUTED)
      + a.text(66, 352, "JNI로 부른 C 코드가 쓰는 스택", size=10.8, color=SUB)
      + a.text(66, 372, "HotSpot은 스레드 스택 하나에 함께 (④)", size=10.8, color=SUB), show=[7])
a.add(a.rect(408, 308, 348, 74, C["red"][1], C["red"][0], rx=8, sw=1.2)
      + a.text(422, 330, "직접 메모리 (명세 밖)", size=12, weight="700", color=C["red"][0])
      + mono(422, 352, "ByteBuffer.allocateDirect(1 MiB)", size=10.6)
      + a.text(422, 372, "힙 밖 · -XX:MaxDirectMemorySize로 제한", size=10.6, color=SUB), show=[7])
strip("JVM 프로세스의 메모리 = 힙 + Metaspace + 코드 캐시 + 스레드 스택 + 직접 메모리 + GC·JIT 내부", [7], size=11.4)
note(["코드 캐시는 JIT이 만든 기계어를 담는 HotSpot의 영역이에요. 꽉 차면 JIT이 멈추고 경고만 남겨서, 조용히 느려져요(17장).",
      "15-01의 NMT 실측에서 힙(96 MiB 확보) 말고도 GC 38 MiB, 클래스 공유 13.6 MiB, 코드 7.6 MiB가 따로 있었어요.",
      "컨테이너 메모리 한도를 -Xmx만 보고 정하면 이 '힙 밖' 몫 때문에 OOM Killer를 만나요(16-18)."], [7])

# ── ⑧ 오류 표 ─────────────────────────────────────────────────────
ERR = [("JVM 스택", "java.lang.StackOverflowError", "깊이 22,237 (기본 -Xss)", "blue"),
       ("힙", "OutOfMemoryError: Java heap space", "-Xmx32m", "orange"),
       ("힙 (배열)", "OutOfMemoryError: Requested array size exceeds VM limit", "new long[Integer.MAX_VALUE]", "orange"),
       ("Metaspace", "OutOfMemoryError: Metaspace", "-XX:MaxMetaspaceSize=24m · 숨은 클래스 31,861개", "purple"),
       ("직접 메모리", "OutOfMemoryError: Cannot reserve 1048576 bytes of direct buffer memory", "-XX:MaxDirectMemorySize=16m", "red")]
for k, (area, err, how, col) in enumerate(ERR):
    y = 120 + k * 52
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 44, fill, line, rx=6, sw=1.2) + a.text(58, y + 27, area, size=12, weight="700", color=line)
          + mono(160, y + 19, err, size=10.6, weight="700") + a.text(160, y + 37, how, size=10.4, color=SUB), show=[8])
strip("오류 메시지의 마지막 말이 '어느 영역이 넘쳤나'를 알려 줘요 (실측, 각각 새 JVM)", [8])
note(["StackOverflowError는 Error라서 잡을 수는 있지만, 대개 끝나지 않는 재귀라는 버그 신호예요.",
      "OutOfMemoryError는 뒤의 말로 갈래가 나뉘어요. Java heap space면 힙, Metaspace면 클래스, direct buffer면 직접 메모리예요(16-14).",
      "Metaspace가 꽉 차자 문자열 연결(+)조차 실패했어요. 연결에 필요한 클래스를 새로 못 만들어서예요(15-07)."], [8], "red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-11_areas.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
