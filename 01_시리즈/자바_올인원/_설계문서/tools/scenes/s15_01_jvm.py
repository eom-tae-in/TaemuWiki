"""15-01 JVM 아키텍처 한 장 정리 — 클래스 로더 · 런타임 데이터 영역 · 실행 엔진"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = "\u00a0"
a = Anim(W, H, "JVM 한 장 지도", "JVM Architecture (HotSpot, JDK 25)",
         "JVM은 크게 세 부분으로 나뉘어요. 클래스 로더 서브시스템이 클래스 파일을 찾아 읽고 검사해 메서드 영역에 올리고, "
         "런타임 데이터 영역은 모두가 함께 쓰는 메서드 영역과 힙, 스레드마다 하나씩 있는 PC·JVM 스택·네이티브 스택으로 나뉘며, "
         "실행 엔진은 인터프리터로 바이트코드를 실행하다가 자주 쓰이는 코드를 JIT 컴파일러로 기계어로 바꿔 코드 캐시에 두고, "
         "GC로 힙을 치워요. 운영체제와 C 라이브러리는 네이티브 인터페이스(JNI·FFM)로 불러요. "
         "실측에서 내 코드는 main 스레드 하나였지만 JVM 안에는 스레드가 19개 있었고, 운영체제에서 받은 메모리 168 MiB 중 힙이 96 MiB였어요.",
         scenes=[(4.6, "① JVM = 클래스 로더 + 런타임 데이터 영역 + 실행 엔진"),
                 (4.6, "② 클래스 로더: 앱 → 플랫폼 → 부트스트랩에 먼저 물어보고, 읽은 클래스는 메서드 영역에"),
                 (4.6, "③ 스레드마다 PC와 스택 — 호출마다 프레임이 쌓이고, new는 힙에"),
                 (4.4, "④ 처음엔 인터프리터, 뜨거워지면 JIT이 기계어로 바꿔 코드 캐시에"),
                 (4.2, "⑤ GC: 아무도 가리키지 않는 힙 객체를 치워요"),
                 (4.2, "⑥ 네이티브 인터페이스: 운영체제와 C 라이브러리로 가는 문"),
                 (4.6, "⑦ 함께 쓰는 곳(메서드 영역·힙·코드 캐시) vs 스레드마다 따로(PC·스택)"),
                 (5.0, "⑧ 실측: 운영체제에서 받은 메모리 168 MiB, 부품별로")])

ALL = list(range(1, 9))
D = list(range(1, 8))  # 지도가 보이는 장면


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def chip(x, y, w, h, color, label, sub=None, show=D, dash=None, size=11.5):
    line, fill = C[color]
    out = a.rect(x, y, w, h, fill, line, rx=8, sw=1.4, dash=dash)
    if sub:
        out += a.text(x + w / 2, y + h / 2 - 3, label, size=size, anchor="middle", weight="700", color=line)
        out += a.text(x + w / 2, y + h / 2 + 12, sub, size=9.8, anchor="middle", color=SUB)
    else:
        out += a.text(x + w / 2, y + h / 2 + 4, label, size=size, anchor="middle", weight="700", color=line)
    a.add(out, show=show)


def hl(x, y, w, h, show, color="yellow"):
    a.add(a.rect(x - 4, y - 4, w + 8, h + 8, "none", C[color][0], rx=10, sw=3), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 지도: 클래스 로더 서브시스템 ─────────────────────────────────────
a.add(a.rect(36, 112, 728, 42, C["purple"][1], C["purple"][0], rx=9, sw=1.3)
      + a.text(48, 138, "클래스 로더 서브시스템", size=12.5, weight="700", color=C["purple"][0])
      + a.text(752, 138, "로딩 → 링킹(검증·준비·해석) → 초기화", size=10.8, anchor="end", color=SUB), show=D)
for k, (nm, x) in enumerate([("부트스트랩", 214), ("플랫폼", 324), ("앱", 418)]):
    a.add(a.rect(x, 121, 84 if k < 2 else 64, 24, "#FFFFFF", C["purple"][0], rx=12, sw=1.2)
          + a.text(x + (42 if k < 2 else 32), 137.5, nm, size=10.8, anchor="middle", weight="700", color=C["purple"][0]), show=D)
a.add(a.arrow(322, 133, 300, 133, "purple", sw=1.3) + a.arrow(416, 133, 410, 133, "purple", sw=1.3), show=D)

# ── 지도: 런타임 데이터 영역 ─────────────────────────────────────────
a.add(a.rect(36, 162, 728, 138, "#FFFFFF", "#D6D2C8", rx=9, sw=1.2)
      + a.text(48, 180, "런타임 데이터 영역", size=12.5, weight="700", color=MUTED), show=D)
a.add(a.rect(48, 188, 150, 104, C["purple"][1], C["purple"][0], rx=8, sw=1.4)
      + a.text(123, 205, "메서드 영역", size=11.5, anchor="middle", weight="700", color=C["purple"][0])
      + a.text(123, 252, "HotSpot: Metaspace", size=9.8, anchor="middle", color=SUB)
      + a.text(123, 268, "클래스 구조·바이트코드", size=9.8, anchor="middle", color=SUB)
      + a.text(123, 284, "런타임 상수 풀", size=9.8, anchor="middle", color=SUB), show=D)
a.add(a.rect(208, 188, 254, 104, C["orange"][1], C["orange"][0], rx=8, sw=1.4)
      + a.text(335, 205, "힙", size=11.5, anchor="middle", weight="700", color=C["orange"][0]), show=D)
a.add(a.text(335, 280, "객체·배열 (Class 객체, static 값도 HotSpot은 여기)", size=9.6, anchor="middle", color=SUB), show=D)
a.add(a.rect(472, 188, 284, 104, "#FFFFFF", C["blue"][0], rx=8, sw=1.3, dash="5 3")
      + a.text(614, 179.5, "스레드마다 하나씩", size=12, anchor="middle", weight="700", color=C["blue"][0]), show=D)
for k, nm in enumerate(["main", "worker"]):
    x = 480 + k * 140
    a.add(a.text(x + 64, 201, nm, size=12, anchor="middle", weight="700", color=C["blue"][0], extra=' font-family="monospace"')
          + a.rect(x, 207, 128, 17, C["blue"][1], C["blue"][0], rx=4, sw=1)
          + a.text(x + 64, 220, "PC", size=12, anchor="middle", color=C["blue"][0])
          + a.rect(x, 227, 128, 42, C["blue"][1], C["blue"][0], rx=4, sw=1)
          + a.text(x + 64, 241, "JVM 스택", size=12, anchor="middle", color=C["blue"][0])
          + a.rect(x, 272, 128, 17, C["gray"][1], C["gray"][0], rx=4, sw=1)
          + a.text(x + 64, 285, "네이티브 스택", size=12, anchor="middle", color=MUTED), show=D)

# ── 지도: 실행 엔진 ─────────────────────────────────────────────────
a.add(a.rect(36, 308, 728, 80, C["green"][1], C["green"][0], rx=9, sw=1.3)
      + a.text(48, 326, "실행 엔진", size=12.5, weight="700", color=C["green"][0]), show=D)
chip(48, 334, 128, 46, "green", "인터프리터", "바이트코드 한 줄씩", show=D)
chip(186, 334, 128, 46, "green", "JIT · C1 / C2", "뜨거운 코드 → 기계어", show=D)
chip(324, 334, 118, 46, "gray", "코드 캐시", "기계어 보관(힙 밖)", show=D)
chip(452, 334, 118, 46, "red", "GC", "힙 치우기", show=D)
chip(580, 334, 176, 46, "gray", "네이티브 인터페이스", "JNI · FFM → OS·C 라이브러리", show=D)

# ── ① 전체 ──────────────────────────────────────────────────────────
strip("$ java Hello      # JVM = 클래스 로더 + 런타임 데이터 영역 + 실행 엔진", [1])
note(["JVM 명세(JVMS)가 정한 건 '무엇을 해야 하나'예요. HotSpot은 그걸 C++로 구현한 한 가지 방법이에요.",
      "위: 클래스 파일을 들여오는 곳 · 가운데: 실행 중 데이터가 사는 곳 · 아래: 실제로 일을 하는 곳",
      "코드 캐시·Metaspace 같은 이름은 명세가 아니라 HotSpot의 선택이에요(15-02)."], [1])

# ── ② 클래스 로딩 ───────────────────────────────────────────────────
strip("Hello.class: CA FE BA BE · 주 버전 69(=자바 25)  →  앱 → 플랫폼 → 부트스트랩", [2])
hl(36, 112, 728, 42, [2])
a.add(a.badge(612, 64, "Hello.class", "purple", size=12), show=[2])
a.add(a.path_arrow("M 452 154 C 452 172, 170 170, 140 210", "purple", sw=2.2), show=[2])
a.add(a.rect(70, 214, 106, 24, "#FFFFFF", C["purple"][0], rx=6, sw=1.4) + a.text(123, 230, "Hello 클래스", size=10.5, anchor="middle", weight="700", color=C["purple"][0]), show=[2, 3, 4, 5, 6, 7])
a.add(a.rect(222, 215, 90, 22, "#FFFFFF", C["orange"][0], rx=11, sw=1.3) + a.text(267, 230, "Class 객체", size=10, anchor="middle", color=C["orange"][0]), show=[2, 3, 4, 5, 6, 7])
a.add(a.arrow(178, 226, 220, 226, "orange", sw=1.4, dash="3 3"), show=[2])
note(["앱 로더는 먼저 부모(플랫폼 → 부트스트랩)에게 물어보고, 아무도 없을 때 클래스패스에서 직접 읽어요(15-09).",
      "읽은 클래스는 검증·준비·해석을 거쳐 메서드 영역에, 그 클래스를 대표하는 Class 객체는 힙에 생겨요(15-08).",
      "실측: Hello 같은 작은 프로그램도 JDK 클래스를 947개 불러왔어요 — 대부분 CDS 아카이브에서."], [2])

# ── ③ 스레드와 스택 ─────────────────────────────────────────────────
strip("main → new Greeter(\"자바\") → g.greet()   # 호출 하나 = 프레임 하나", [3])
a.add(a.rect(477, 204, 134, 68, "none", C["blue"][0], rx=7, sw=2.4), show=[3])
a.add(a.rect(484, 247, 58, 18, "#FFFFFF", C["blue"][0], rx=3, sw=1) + a.text(513, 260, "main()", size=12, anchor="middle", color=C["blue"][0], extra=' font-family="monospace"')
      + a.rect(546, 247, 58, 18, C["yellow"][1], C["yellow"][0], rx=3, sw=1.2) + a.text(575, 260, "greet()", size=12, anchor="middle", color=TEXT, extra=' font-family="monospace"'), show=[3, 4])
a.add(a.rect(340, 236, 96, 26, "#FFFFFF", C["orange"][0], rx=13, sw=1.6) + a.text(388, 253, "Greeter 객체", size=10.3, anchor="middle", weight="700", color=C["orange"][0]), show=[3, 4, 5])
a.add(a.path_arrow("M 512 266 C 500 284, 456 278, 438 256", "orange", sw=1.8), show=[3])
note(["스레드마다 PC(지금 실행 중인 바이트코드 위치)와 JVM 스택이 하나씩 있어요. 호출할 때마다 프레임이 쌓여요(15-12).",
      "프레임 안에는 지역 변수 배열과 오퍼랜드 스택이 있어요(15-04). 지역 변수 g는 참조만 들고 있고,",
      "new로 만든 Greeter 객체는 모든 스레드가 함께 쓰는 힙에 생겨요(15-15)."], [3])

# ── ④ 인터프리터 → JIT → 코드 캐시 ──────────────────────────────────
strip("-XX:+PrintCompilation : 인터프리터 → C1(1~3단계) → C2(4단계)", [4])
hl(48, 334, 394, 46, [4])
a.add(a.arrow(176, 357, 186, 357, "green", sw=2) + a.arrow(314, 357, 324, 357, "green", sw=2), show=[4])
a.add(a.badge(214, 290, "greet() 1만 번 → 뜨거움", "yellow", size=12), show=[4])
note(["처음에는 인터프리터가 바이트코드를 한 줄씩 실행하며 횟수와 타입을 세요(프로파일링).",
      "자주 불리는 메서드·루프는 JIT 컴파일러(C1 → C2)가 기계어로 바꿔 힙 밖의 코드 캐시에 둬요(17장).",
      "실측: 아무 일도 안 하는 프로그램도 시작하는 동안 이미 컴파일에 20~35 ms를 썼어요."], [4])

# ── ⑤ GC ────────────────────────────────────────────────────────────
strip("-Xlog:gc : 살아 있는 객체만 남기고 치우기 (VM Thread가 세이프포인트에서 멈춤)", [5])
hl(452, 334, 118, 46, [5], "red")
hl(208, 188, 254, 104, [5], "red")
for k, (x, y) in enumerate([(234, 244), (276, 250), (306, 240), (428, 212)]):
    a.add(a.rect(x, y, 26, 18, C["red"][1], C["red"][0], rx=9, sw=1.2) + a.text(x + 13, y + 13, "×", size=12, anchor="middle", weight="700", color=C["red"][0]), show=[5])
note(["GC는 아무도 가리키지 않는 힙 객체를 찾아 치워요. 살아 있는 Greeter는 남아요(16장).",
      "G1을 쓰는 이 JVM에는 GC 전용 스레드가 5개(GC Thread·G1 Conc·Refine·Main Marker·Service) 있었어요.",
      "모든 자바 스레드를 잠깐 세워야 할 때는 VM Thread가 세이프포인트를 걸어요."], [5], "red")

# ── ⑥ 네이티브 ──────────────────────────────────────────────────────
strip("System.out.println → FileOutputStream.writeBytes (native) → write(2)", [6])
hl(580, 334, 176, 46, [6])
a.add(a.rect(477, 269, 134, 21.5, "none", C["blue"][0], rx=7, sw=2.4), show=[6])
a.add(a.path_arrow("M 560 294 C 580 318, 640 312, 660 330", "gray", sw=2), show=[6])
note(["자바 코드가 운영체제에 일을 시키려면 네이티브 메서드를 거쳐요. 이때 스레드는 네이티브 스택을 써요.",
      "옛 길은 JNI(15-16), 자바 22부터 정식이 된 새 길은 Foreign Function & Memory API(15-17)예요.",
      "자바 24부터 JNI를 쓰면 경고가 나와요 — 앞으로 제한하기 위한 준비예요(JEP 472)."], [6])

# ── ⑦ 공유 vs 스레드별 ──────────────────────────────────────────────
strip("jcmd <pid> Thread.print : 스레드 19개 — 자바 코드에서 보이는 건 8개", [7])
hl(48, 188, 414, 104, [7], "green")
hl(324, 334, 118, 46, [7], "green")
hl(472, 188, 284, 104, [7], "blue")
note(["초록 = 모든 스레드가 함께 쓰는 곳: 메서드 영역·힙·코드 캐시 → 여기서 경쟁 조건이 생겨요(13장).",
      "파랑 = 스레드마다 따로: PC·JVM 스택·네이티브 스택 → 지역 변수는 다른 스레드가 못 봐요.",
      "실측: 내 코드는 main 하나인데 JIT·GC·참조 처리·시그널 등 JVM 스레드가 18개 더 있었어요."], [7], "green")

# ── ⑧ 실측 메모리 ───────────────────────────────────────────────────
strip("jcmd <pid> VM.native_memory summary : 확보(committed) 168 MiB", [8])
rows = [("Java Heap (힙)", 96.0, "orange"), ("GC (카드 테이블·리전 표 등)", 38.4, "red"), ("Shared class space (CDS)", 13.6, "purple"),
        ("Code (코드 캐시)", 7.6, "green"), ("Arena Chunk (컴파일러 등 임시)", 7.0, "gray"), ("Metaspace", 1.4, "purple"),
        ("Internal · Symbol", 2.4, "gray"), ("Thread (스택 19개)", 1.0, "blue")]
for k, (nm, mib, col) in enumerate(rows):
    y = 122 + k * 32
    line, fill = C[col]
    w = max(4, mib / 96.0 * 420)
    a.add(a.text(48, y + 15, nm, size=11.3, weight="700", color=TEXT)
          + a.rect(284, y + 2, w, 18, fill, line, rx=4, sw=1.2)
          + a.text(292 + w, y + 16, f"{mib:.1f} MiB", size=11, color=SUB), show=[8])
note(["힙은 메모리 한도(이 컨테이너 5.84 GiB)의 1/64인 96 MiB를 확보하고, 1/4인 1.5 GiB까지 예약해 둬요.",
      "GC가 쓰는 표도 38 MiB — 힙 밖 메모리가 결코 작지 않아요. 컨테이너 메모리 한도는 이 합계로 정해요.",
      "압축 클래스 공간은 1 GiB를 예약했지만 확보한 건 0.3 MiB뿐이에요(예약 ≠ 사용, 15-13)."], [8])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-01_jvm.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
