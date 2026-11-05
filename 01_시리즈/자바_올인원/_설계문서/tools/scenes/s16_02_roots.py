"""16-02 도달 가능성과 GC 루트 — 루트에서 출발해 표시하기, 순환, 루트 종류, JIT의 지역 변수, 스레드, 비용, 누수"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "누가 객체를 살려 두나", "Reachability · GC Roots",
         "GC는 객체를 앞으로 쓸지 묻지 않아요. GC 루트, 즉 실행 중인 메서드의 지역 변수, static 필드, 살아 있는 스레드, JNI 전역 참조 같은 출발점에서 참조를 따라가며 닿는 객체에 표시하고, 표시 안 된 객체를 치워요. "
         "서로만 가리키는 순환도 루트에서 닿지 않으면 치워요. JIT이 컴파일한 코드는 다 쓴 지역 변수를 루트에서 빼서, 실측으로 메서드가 끝나기 전에 객체가 치워졌어요. reachabilityFence로 막을 수 있어요. "
         "스레드가 살아 있으면 그 스레드가 쥔 객체도 살아 있어요. 표시 비용은 살아 있는 객체 수에 비례해서, 살아 있는 노드 400만 개면 전체 GC가 93 ms였어요. 닿기만 하면 안 쓰는 객체도 치울 수 없어서 누수가 생겨요.",
         scenes=[(4.6, "① 힙 속 객체들과 GC 루트"),
                 (4.2, "② 루트에서 출발해 한 칸씩 표시"),
                 (4.8, "③ 표시 안 된 것 = 쓰레기 (순환도)"),
                 (4.6, "④ HotSpot이 훑는 루트 종류"),
                 (4.8, "⑤ 지역 변수: 인터프리터 vs JIT"),
                 (4.4, "⑥ 살아 있는 스레드도 루트"),
                 (4.6, "⑦ 표시 비용 = 살아 있는 객체 수"),
                 (4.8, "⑧ 닿기만 하면 못 치운다 — 누수")])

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

# ── ①~③ 객체 그래프 ────────────────────────────────────────────────
GRAPH = [1, 2, 3]
ROOTS = [("스택: main의 지역 변수 list", 128, "blue"), ("static 필드 CACHE", 198, "purple"), ("스레드 worker", 268, "blue"), ("JNI 전역 참조 (없음)", 338, "gray")]
for nm, y, col in ROOTS:
    line, fill = C[col]
    a.add(a.rect(40, y, 186, 38, fill, line, rx=7, sw=1.4) + a.text(52, y + 24, nm, size=11, weight="700", color=line), show=GRAPH)
a.add(a.text(133, 122, "GC 루트", size=11.5, anchor="middle", weight="700", color=MUTED), show=GRAPH)
NODES = {"A": (300, 128), "B": (430, 112), "C": (430, 172), "D": (300, 198), "E": (430, 226), "F": (300, 268), "I": (600, 150), "G": (560, 284), "H": (690, 284)}
for k, (x, y) in NODES.items():
    a.add(a.rect(x, y, 62, 36, "#FFFFFF", C["orange"][0], rx=8, sw=1.4) + a.text(x + 31, y + 23, k, size=13, anchor="middle", weight="700", color=C["orange"][0]), show=GRAPH)
EDGES = [((226, 147), "A", "blue"), ((226, 217), "D", "purple"), ((226, 287), "F", "blue")]
for (x1, y1), n, col in EDGES:
    x2, y2 = NODES[n]
    a.add(a.arrow(x1, y1, x2 - 2, y2 + 18, col, sw=1.8), show=GRAPH)
for s, t in [("A", "B"), ("A", "C"), ("D", "E")]:
    (x1, y1), (x2, y2) = NODES[s], NODES[t]
    a.add(a.arrow(x1 + 62, y1 + 18, x2 - 2, y2 + 18, "gray", sw=1.6), show=GRAPH)
a.add(a.path_arrow("M 622 292 C 640 282, 660 282, 688 292", "gray", sw=1.6) + a.path_arrow("M 690 312 C 660 322, 640 322, 624 312", "gray", sw=1.6), show=GRAPH)
a.add(a.text(625, 346, "G ⇄ H 순환", size=11, anchor="middle", color=MUTED) + a.text(631, 206, "I (혼자)", size=11, anchor="middle", color=MUTED), show=GRAPH)
for k in "ADF":
    x, y = NODES[k]
    a.add(a.rect(x, y, 62, 36, C["green"][1], C["green"][0], rx=8, sw=2.2) + a.text(x + 31, y + 23, k + " ✓", size=13, anchor="middle", weight="700", color=C["green"][0]), show=[2, 3])
for k in "BCE":
    x, y = NODES[k]
    a.add(a.rect(x, y, 62, 36, C["green"][1], C["green"][0], rx=8, sw=2.2) + a.text(x + 31, y + 23, k + " ✓", size=13, anchor="middle", weight="700", color=C["green"][0]), show=[3])
for k in "GHI":
    x, y = NODES[k]
    a.add(a.rect(x, y, 62, 36, C["red"][1], C["red"][0], rx=8, sw=2, dash="5 3") + a.text(x + 31, y + 23, k + " ✕", size=13, anchor="middle", weight="700", color=C["red"][0]), show=[3])
strip("살아 있음 = GC 루트에서 참조를 따라 닿을 수 있음", [1])
note(["GC는 '이 객체를 앞으로 쓸까?'를 알 수 없어요. 대신 '닿을 수 있나?'로 판단해요.",
      "출발점이 GC 루트예요. 지금 실행 중인 메서드의 지역 변수, static 필드, 살아 있는 스레드, JNI 전역 참조 등이에요.",
      "그림의 A~F는 루트에서 닿고, G·H·I는 어느 루트에서도 닿지 않아요."], [1])
strip("1단계: 루트가 직접 가리키는 A · D · F에 표시", [2])
note(["표시(mark)는 루트에서 시작해 참조를 한 칸씩 따라가요. 이미 표시한 객체는 다시 보지 않아요.",
      "그래프 탐색(너비 우선이든 깊이 우선이든)과 같아요. 객체마다 '표시했음' 비트가 있어요.",
      "다음 단계에서 A·D가 가리키는 B·C·E까지 표시돼요."], [2])
strip("표시가 끝나면: 표시 안 된 G · H · I가 쓰레기 (G ⇄ H 순환도)", [3])
note(["G와 H는 서로를 가리키지만 루트에서 닿지 않아요. 참조 카운팅이라면 0이 안 돼 못 치우지만, 추적 GC는 치워요(16-03).",
      "실측: 서로만 가리키는 배열 두 개를 만들고 루트에서 끊자 System.gc() 뒤 치워졌어요.",
      "GC가 하는 일은 '쓰레기 찾기'가 아니라 '살아 있는 것 찾기'예요. 나머지는 전부 쓰레기예요."], [3], "green")

# ── ④ 루트 종류 ────────────────────────────────────────────────────
RT = [("Thread Roots", "각 스레드 스택의 지역 변수·피연산자, 잡고 있는 모니터", "blue"),
      ("CLDG Roots", "클래스 로더 데이터 — 살아 있는 클래스의 Class 객체(static 필드)", "purple"),
      ("VM Global Roots", "JVM 내부가 쥔 객체(시스템 클래스, 미리 만든 예외 등)", "gray"),
      ("Thread OopStorage Roots", "스레드에 딸린 JVM 쪽 참조(예: 스레드 객체)", "blue"),
      ("JNI Global Roots", "네이티브 코드가 NewGlobalRef로 잡은 객체(15-16)", "red"),
      ("JVMTI · ThreadService · CM RefProcessor", "디버거·관리 도구·참조 처리용", "gray")]
a.add(a.text(52, 128, "-Xlog:gc+phases=trace 의 'Ext Root Scanning' 아래 항목 (실측, G1 젊은 GC)", size=11.8, weight="700", color=TEXT), show=[4])
for k, (nm, d, col) in enumerate(RT):
    y = 138 + k * 38
    line, fill = C[col]
    a.add(a.rect(52, y, 704, 32, fill, line, rx=6, sw=1.1) + mono(64, y + 21, nm, size=11, weight="700", color=line) + a.text(744, y + 21, d, size=10.8, anchor="end", color=SUB), show=[4])
a.add(a.text(52, 380, "+ Code Root Scan(컴파일된 코드에 박힌 객체 참조) · Scan Heap Roots(옛 세대 → 젊은 세대 참조, 16-05)", size=10.8, color=MUTED), show=[4])
strip("GC 루트는 '힙 밖에서 힙 안을 가리키는 참조' 전부", [4])
note(["static 필드는 클래스(Class 객체)를 통해 루트가 돼요. 클래스가 살아 있는 한 static 필드가 가리키는 객체도 살아요(15-10).",
      "젊은 세대만 치울 때는 옛 세대가 젊은 세대를 가리키는 참조도 루트처럼 써요(카드 테이블·기억 집합).",
      "루트의 종류와 개수는 GC마다 조금씩 달라요. 어느 것이든 '힙 밖에서 들어오는 문'이에요."], [4])

# ── ⑤ 지역 변수와 JIT ──────────────────────────────────────────────
a.add(a.rect(44, 120, 712, 96, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + mono(58, 144, "static boolean probe(int kb) {", size=11.2)
      + mono(58, 164, "    Object o = new Object();  WeakReference<Object> w = new WeakReference<>(o);", size=11.2)
      + mono(58, 184, "    for (…) sink = new byte[1024];      // 젊은 GC 여러 번 — o는 이후로 안 씀", size=11.2)
      + mono(58, 204, "    return w.get() == null; }           // o가 이미 치워졌나?", size=11.2), show=[5])
ROWS5 = [("-Xint (인터프리터)", "false", "프레임의 지역 변수 칸이 끝까지 루트", "gray"), ("기본 (JIT·OSR 컴파일)", "true", "다 쓴 o는 루트에서 빠짐 → 메서드 도중에 치워짐", "red"),
         ("reachabilityFence(o)를 끝에", "false", "여기까지 '닿을 수 있음'으로 붙잡아 둠", "green")]
for k, (nm, v, d, col) in enumerate(ROWS5):
    y = 228 + k * 50
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 42, fill, line, rx=6, sw=1.2) + a.text(58, y + 26, nm, size=11.8, weight="700", color=line)
          + mono(300, y + 27, "치워짐? " + v, size=12, weight="700", color=line) + a.text(744, y + 26, d, size=11, anchor="end", color=SUB), show=[5])
strip("JIT은 '살아 있는 지역 변수'만 GC 루트로 알려 줘요 (OopMap)", [5])
note(["컴파일된 코드는 안전 지점마다 '지금 어느 칸에 살아 있는 참조가 있나' 표(OopMap)를 둬요. 다 쓴 변수는 빠져요.",
      "그래서 '객체의 메서드가 아직 실행 중인데 그 객체가 치워지는' 일이 생겨요. Cleaner·네이티브 자원에서 버그가 돼요(16-12).",
      "자바 9의 Reference.reachabilityFence(obj)가 '여기까지는 살려 둬'를 명시하는 방법이에요."], [5], "red")

# ── ⑥ 스레드 ──────────────────────────────────────────────────────
STEPS6 = [("스레드 시작 — 객체를 지역 변수로 쥐고 대기", "false", "살아 있는 스레드의 스택 = 루트", "blue"), ("스레드 끝남 (join)", "true", "스택이 사라지니 닿을 길이 없음", "green")]
for k, (nm, v, d, col) in enumerate(STEPS6):
    y = 130 + k * 70
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 56, fill, line, rx=8, sw=1.3) + a.text(58, y + 24, nm, size=12.3, weight="700", color=line)
          + a.text(58, y + 44, d, size=11, color=SUB) + mono(742, y + 34, "치워짐? " + v, size=12.5, weight="700", color=line, anchor="end"), show=[6])
a.add(a.rect(44, 280, 712, 100, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 302, "실측(① 실습)", size=12, weight="700", color=TEXT)
      + mono(58, 326, "static 필드가 가리킴 → false · 실행 중 메서드의 지역 변수 → false", size=11.3)
      + mono(58, 348, "살아 있는 스레드만 가리킴 → false · 그 스레드가 끝난 뒤 → true", size=11.3)
      + mono(58, 370, "서로만 가리키는 순환 → true", size=11.3), show=[6])
strip("스레드는 끝날 때까지 루트 — 스레드 풀의 스레드는 '끝나지 않는' 루트", [6])
note(["풀 스레드는 프로그램 내내 살아 있어요. 그 스레드의 ThreadLocal 값이나 실행 중인 작업이 쥔 객체도 내내 살아요(13-14).",
      "멈춰 있는(대기 중인) 스레드도 살아 있는 스레드예요. 잠든 스레드 하나가 큰 객체를 붙잡을 수 있어요(15-10의 누수).",
      "가상 스레드는 멈추면 스택이 힙의 객체(스택 조각)가 돼요. 그 조각을 누가 가리키느냐에 따라 살고 죽어요(14-15)."], [6])

# ── ⑦ 비용 ────────────────────────────────────────────────────────
BARS = [("살아 있는 노드 0개", 2204, 1.2, "gray"), ("1,000,000개", 23219, 16.5, "orange"), ("4,000,000개", 93119, 62.3, "red")]
a.add(a.text(52, 130, "연결 리스트 노드를 살려 둔 채 System.gc() (전체 GC) 한 번의 시간 — 실측, 3번 중 가운데", size=11.8, weight="700", color=TEXT), show=[7])
for k, (nm, us, mib, col) in enumerate(BARS):
    y = 150 + k * 62
    line, fill = C[col]
    w = max(us / 93119 * 360, 4)
    a.add(a.text(52, y + 30, nm, size=12, weight="700", color=TEXT) + a.rect(220, y + 12, w, 30, fill, line, rx=4, sw=1.3)
          + a.text(230 + w, y + 32, f"{us / 1000:.1f} ms · 힙 {mib} MiB", size=11.5, weight="700", color=line), show=[7])
a.add(a.text(52, 360, "노드 하나에 약 23 ns — 표시할 객체가 4배면 시간도 4배", size=12, weight="700", color=TEXT)
      + a.text(52, 382, "쓰레기는 표시하지 않으니, 쓰레기 양은 표시 시간에 거의 영향이 없어요", size=11, color=SUB), show=[7])
strip("표시 비용 ∝ 살아 있는(닿는) 객체 수 · 참조 수", [7])
note(["GC의 일은 '닿는 것 찾기'라서, 큰 캐시·큰 세션 저장소처럼 살아 있는 객체가 많을수록 GC가 오래 걸려요.",
      "그래서 G1·ZGC는 표시를 애플리케이션과 '동시에' 해서 멈춤을 줄여요(16-05, 16-08, 16-09).",
      "객체를 많이 만드는 것보다 오래 쥐는 것이 GC에 더 부담이에요(16-01)."], [7])

# ── ⑧ 누수 ────────────────────────────────────────────────────────
a.add(a.rect(44, 120, 220, 54, C["purple"][1], C["purple"][0], rx=8, sw=1.4) + mono(58, 143, "static Map CACHE", size=12, weight="700", color=C["purple"][0])
      + a.text(58, 163, "GC 루트(클래스의 static)", size=10.8, color=SUB), show=[8])
for k in range(5):
    x = 300 + k * 92
    a.add(a.rect(x, 128, 80, 38, C["green"][1], C["green"][0], rx=7, sw=1.4) + a.text(x + 40, 152, f"세션{k + 1}", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[8])
    if k == 0:
        a.add(a.arrow(266, 147, x - 2, 147, "purple", sw=1.8), show=[8])
    else:
        a.add(a.arrow(x - 12, 147, x - 2, 147, "gray", sw=1.4), show=[8])
a.add(a.text(300, 194, "로그아웃한 지 오래된 세션도 '닿으니까' 모두 살아 있음 ✓ — GC는 못 치워요", size=11.5, weight="700", color=C["red"][0]), show=[8])
a.add(a.rect(44, 214, 712, 166, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 238, "자바 누수의 정체: '안 쓰지만 닿는' 객체", size=12.3, weight="700", color=TEXT)
      + a.text(58, 264, "· static 컬렉션에 넣고 빼지 않음 (상한 없는 캐시)", size=11.3, color=SUB)
      + a.text(58, 288, "· 리스너·콜백을 등록하고 해제하지 않음", size=11.3, color=SUB)
      + a.text(58, 312, "· 풀 스레드의 ThreadLocal에 남긴 값 (13-14)", size=11.3, color=SUB)
      + a.text(58, 336, "· 클래스 로더를 붙잡는 참조 하나 (15-10)", size=11.3, color=SUB)
      + a.text(58, 366, "찾는 법: 힙 덤프에서 '그 객체에서 GC 루트까지의 경로'를 보면 누가 쥐고 있는지 나와요(16-16)", size=11, weight="700", color=C["green"][0]), show=[8])
strip("GC는 '닿음 = 살아 있음'만 안다 — 다 쓴 객체는 프로그래머가 끊어 줘야", [8])
note(["C의 누수는 '반납을 잊음', 자바의 누수는 '참조를 끊는 것을 잊음'이에요(16-01).",
      "해결은 참조를 끊거나(remove), 크기 상한을 두거나(LRU 캐시, 10-11), GC가 끊어도 되는 약한 참조를 쓰는 것(16-11)이에요.",
      "패턴과 진단은 16-13·16-16에서 자세히 봐요."], [8], "red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-02_roots.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
