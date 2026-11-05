"""17-03 JIT 최적화 기법 — 인라이닝 후 탈출 분석으로 객체 할당이 사라짐(스칼라 치환), 실패하는 경우, 락 제거"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "인라이닝 → 탈출 분석 → 할당이 사라짐", "C2가 new Point(a, b)를 지우는 과정",
         "C2는 먼저 호출된 메서드의 몸체를 호출한 자리에 복사해 넣어요(인라이닝). 그러면 new로 만든 Point 객체가 메서드 밖으로 나가는지 한눈에 보이고(탈출 분석), "
         "나가지 않으면 객체를 만들지 않고 필드를 지역 변수로 바꿔요(스칼라 치환). 실측으로 반복마다 new Point를 만들고 필드만 읽는 코드는 탈출 분석을 끄면 2.86 ns에 24바이트를 할당했고, "
         "켜면 0.37 ns에 0바이트였어요. 1,024번에 한 번이라도 static 필드에 저장하거나, 인라인되지 않는 메서드에 넘기면 할당이 그대로 남았어요. "
         "같은 원리로 지역 객체의 synchronized는 사라져 34.5 ns가 0.32 ns가 됐어요.",
         scenes=[(4.8, "① 원래 코드: 객체를 만들고 메서드를 부름"),
                 (4.6, "② 인라이닝: 호출을 몸체로 바꿈"),
                 (4.6, "③ 탈출 분석: p는 밖으로 나가나?"),
                 (4.6, "④ 스칼라 치환: 필드를 지역 변수로"),
                 (4.8, "⑤ 결과 (실측)"),
                 (5.0, "⑥ 실패하는 경우 (실측)"),
                 (5.2, "⑦ 인라이닝은 최적화의 문")])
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


def mono(x, y, s, size=11.5, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def code_box(x, y, w, h, title, lines, show, col="blue", hl=None, strike=None):
    line, fill = C[col]
    out = a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 12, y + 20, title, size=11, weight="700", color=line)
    for k, s in enumerate(lines):
        yy = y + 44 + k * 20
        if hl and k in hl:
            out += a.rect(x + 6, yy - 14, w - 12, 19, C["yellow"][1], C["yellow"][0], rx=4, sw=1)
        out += mono(x + 14, yy, s, size=11, color=MUTED if (strike and k in strike) else TEXT)
        if strike and k in strike:
            out += f'<line x1="{x + 14}" y1="{yy - 4}" x2="{x + 14 + len(s) * 6.7:.0f}" y2="{yy - 4}" stroke="{C["red"][0]}" stroke-width="1.6"/>'
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

ORIG = ["static int dist(int a, int b) {", "    Point p = new Point(a, b);", "    return p.len2();", "}"]
CALLEE = ["record Point(int x, int y) {", "  int len2() {", "    return x * x + y * y;", "  }", "}"]

# 장면 1: 원래 코드
code_box(44, 120, 360, 128, "호출하는 쪽", ORIG, [1], "blue", hl=[1, 2])
code_box(424, 120, 332, 128, "불리는 쪽", CALLEE, [1], "purple", hl=[2])
a.add(a.rect(44, 264, 230, 60, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(159, 286, "힙: Point 객체 24바이트", size=11.5, anchor="middle", weight="700", color=C["orange"][0])
      + a.text(159, 308, "헤더 12 + x 4 + y 4 + 빈칸 4", size=10.6, anchor="middle", color=SUB), show=[1])
a.add(a.arrow(159, 249, 159, 262, "orange", sw=1.8) + a.arrow(405, 186, 423, 186, "purple", sw=1.8), show=[1])
a.add(a.text(300, 300, "반복마다: 객체 할당 + 메서드 호출 + 필드 읽기", size=11, color=TEXT, weight="700")
      + a.text(300, 322, "실측(탈출 분석 끔): 2.86 ns/번 · 24 바이트/번", size=11, color=C["red"][0], weight="700"), show=[1])
a.add(a.text(44, 360, "반복문 1,000만 번 = 객체 1,000만 개 = 240 MB의 쓰레기 → 영 GC가 자주 돌아요", size=11, color=SUB), show=[1])
strip("for (…) sum += dist(i, i + 1);    // 뜨거운 반복문 안에서 불림", [1])
note(["작은 값 묶음을 객체로 만드는 건 자바에서 아주 흔해요: Point, Range, Optional, Map.Entry, 람다의 캡처…",
      "객체를 만들면 힙에서 자리를 받고(TLAB, 15-15) 필드를 채우고, 나중에 GC가 치워야 해요.",
      "C2는 이 객체가 '정말 필요한가'를 따져요. 그 첫걸음이 인라이닝이에요."], [1])

# 장면 2: 인라이닝
code_box(44, 120, 400, 148, "인라이닝 뒤의 dist (C2의 머릿속)", ["static int dist(int a, int b) {", "    Point p = new Point(a, b);", "    // p.len2() 의 몸체가 여기로", "    return p.x * p.x + p.y * p.y;", "}"], [2], "blue", hl=[3])
a.add(a.rect(464, 120, 292, 148, "#FFFFFF", C["purple"][0], rx=8, sw=1.2, dash="5 3") + a.text(478, 142, "len2() 호출은 사라짐", size=11.5, weight="700", color=C["purple"][0])
      + a.text(478, 168, "호출 비용(인자 넘기기, 점프, 복귀) 없음", size=10.6, color=SUB)
      + a.text(478, 190, "더 중요한 것: 이제 p를 쓰는 모든 곳이", size=10.6, color=TEXT) + a.text(478, 210, "dist 한 메서드 안에 다 보여요", size=10.6, color=TEXT)
      + a.text(478, 240, "뜨거운 호출이면 325바이트까지", size=10.4, color=MUTED), show=[2])
a.add(a.text(44, 300, "실측: f(x)가 322바이트면 인라인(0.24 ms), 330바이트면 'hot method too big'(1.04 ms, 4.3배)", size=11, color=TEXT, weight="700")
      + a.text(44, 324, "    — 실행되지 않는 if 블록도 크기에 들어가요(바이트코드 크기가 기준)", size=10.6, color=SUB)
      + a.text(44, 350, "실측: 호출 사슬 20단계 → 15단계를 넘는 곳에서 'inlining too deep'(1.52 vs 0.26 ns)", size=11, color=TEXT, weight="700"), show=[2])
strip("FreqInlineSize=325(뜨거운 호출) · MaxInlineSize=35(덜 뜨거운 호출) · MaxInlineLevel=15", [2], size=11.6)
note(["인라이닝은 '불리는 메서드의 몸체를 부르는 자리에 복사'하는 거예요. 그 자체로 호출 비용이 사라져요.",
      "하지만 진짜 가치는 다음 최적화들이 '한 덩어리 코드'를 보게 해 준다는 데 있어요.",
      "가상 호출이라도 프로파일상 늘 같은 타입이면 그 타입의 메서드를 인라인해요(17-01의 람다, 17-04)."], [2], "blue")

# 장면 3: 탈출 분석
code_box(44, 120, 400, 148, "p는 어디로 가나?", ["static int dist(int a, int b) {", "    Point p = new Point(a, b);", "    return p.x * p.x + p.y * p.y;", "}"], [3], "blue", hl=[1])
CHK = [("필드나 static에 저장?", "아니요"), ("반환값으로 나감?", "아니요(int만 반환)"), ("다른 메서드에 넘김?", "아니요(인라인됨)"), ("다른 스레드가 볼 수 있음?", "아니요")]
for k, (q, ans) in enumerate(CHK):
    y = 128 + k * 34
    a.add(a.rect(464, y, 292, 28, C["green"][1], C["green"][0], rx=6, sw=1.1) + a.text(476, y + 19, q, size=10.8, color=TEXT) + a.text(746, y + 19, ans, size=10.8, anchor="end", weight="700", color=C["green"][0]), show=[3])
a.add(a.rect(464, 272, 292, 32, C["green"][1], C["green"][0], rx=6, sw=1.8) + a.text(610, 293, "판정: 탈출하지 않음(NoEscape)", size=12, anchor="middle", weight="700", color=C["green"][0]), show=[3])
a.add(a.text(44, 300, "객체가 만들어진 메서드(인라인된 것 포함) 밖에서", size=11, color=TEXT) + a.text(44, 320, "누구도 볼 수 없다면 → 꼭 힙에 있을 필요가 없어요", size=11, color=TEXT, weight="700"), show=[3])
strip("탈출 분석: 이 객체를 '만든 곳 밖'에서 볼 수 있는 길이 있나?", [3])
note(["C2는 객체의 참조가 흘러가는 모든 길을 따라가요: 필드 저장, 반환, 호출 인자, 배열 저장, 예외…",
      "하나라도 바깥으로 이어지면 '탈출'이에요. 인라인되지 않은 호출에 넘기면 그 안을 모르니 탈출로 쳐요.",
      "C2는 '가끔 탈출'도 탈출로 봐요(부분 탈출 분석이 없어요 — ⑥에서 실측)."], [3], "green")

# 장면 4: 스칼라 치환
code_box(44, 120, 400, 148, "스칼라 치환 뒤", ["static int dist(int a, int b) {", "    Point p = new Point(a, b);", "    int px = a, py = b;     // 필드 → 지역", "    return px * px + py * py;", "}"], [4], "blue", hl=[2, 3], strike=[1])
a.add(a.rect(464, 120, 292, 148, "#FFFFFF", C["green"][0], rx=8, sw=1.3) + a.text(478, 142, "최종 기계어가 하는 일(개념)", size=11.5, weight="700", color=C["green"][0])
      + mono(478, 172, "imul  eax, eax      ; a*a", size=10.8) + mono(478, 194, "imul  edx, edx      ; b*b", size=10.8) + mono(478, 216, "add   eax, edx", size=10.8)
      + a.text(478, 248, "new도, 필드 읽기도, 호출도 없음", size=10.8, color=C["green"][0], weight="700"), show=[4])
a.add(a.rect(44, 280, 230, 52, "#FFFFFF", C["red"][0], rx=8, sw=1.3, dash="5 3") + a.text(159, 302, "힙의 Point 객체", size=11.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(159, 322, "만들지 않음 ✕", size=11, anchor="middle", color=C["red"][0]), show=[4])
strip("객체 → 필드 개수만큼의 지역 변수(레지스터)로 쪼갬 = 스칼라 치환", [4])
note(["객체를 통째로 없애고 필드 하나하나를 지역 변수로 바꿔요. 지역 변수는 레지스터에 살아요.",
      "흔히 '스택에 할당한다'고 말하지만, HotSpot은 스택에 객체를 만들지 않아요. 아예 객체가 없어지는 거예요.",
      "필요한 곳(탈최적화 때)만 그 자리에서 객체를 다시 만들 수 있게 정보를 남겨 둬요(17-04)."], [4], "green")

# 장면 5: 결과
R5 = [("탈출 분석 끔(-XX:-DoEscapeAnalysis)", "2.86 ns/번", "24 바이트/번", "red"), ("기본(인라이닝 + 탈출 분석 + 스칼라 치환)", "0.37 ns/번", "0 바이트/번", "green")]
for k, (nm, t, b, col) in enumerate(R5):
    y = 128 + k * 74
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 62, fill, line, rx=8, sw=1.5) + a.text(60, y + 26, nm, size=12, weight="700", color=line)
          + a.text(560, y + 40, t, size=16, anchor="middle", weight="700", color=line) + a.text(690, y + 40, b, size=14, anchor="middle", weight="700", color=line), show=[5])
a.add(a.text(44, 300, "7.7배 빠르고, 반복 1,000만 번에 240 MB였던 쓰레기가 0이에요", size=12, weight="700", color=TEXT)
      + a.text(44, 324, "GC 입장에선 할당 속도가 줄어 영 GC가 덜 자주 돌아요(16-04)", size=11, color=SUB)
      + a.text(44, 350, "ThreadMXBean.getCurrentThreadAllocatedBytes()로 반복당 할당량을 재서 확인", size=10.6, color=MUTED), show=[5])
strip("실측: 반복마다 new Point(i, i + 1)을 만들고 필드만 읽기", [5])
note(["'작은 객체를 많이 만들면 느리다'는 걱정은 이런 코드에선 맞지 않아요. JIT이 지워 버리니까요.",
      "그래서 가독성을 위해 값 객체(record)를 쓰는 걸 망설일 필요가 없어요 — 단, 아래 ⑥의 조건 안에서요.",
      "벤치마크에서 '할당이 0'이 나오면 이 최적화 덕분이에요. 반대로 실제 코드에선 실패할 수도 있어요."], [5], "green")

# 장면 6: 실패
R6 = [("1,024번에 한 번 static 필드에 저장", "2.88 ns · 24 B", "가끔이라도 탈출 = 탈출(부분 탈출 분석 없음)", "red"),
      ("인라인 안 되는 메서드에 넘김", "6.24 ns · 24 B", "그 안을 모르니 탈출로 봄 (인라인되면 0.39 ns · 0 B)", "red"),
      ("조건에 따라 두 객체 중 하나(p = c ? new P(..) : new P(..))", "0.26 ns · 0 B", "JDK 25에선 성공(ReduceAllocationMerges) · 그걸 끄면 2.93 ns · 24 B", "green")]
for k, (nm, r, d, col) in enumerate(R6):
    y = 120 + k * 88
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 78, fill, line, rx=8, sw=1.3) + a.text(60, y + 26, nm, size=12, weight="700", color=line)
          + a.text(740, y + 26, r, size=12.5, anchor="end", weight="700", color=line) + a.text(60, y + 54, d, size=10.8, color=SUB), show=[6])
strip("탈출 분석이 실패하면 할당이 그대로 남아요 (실측)", [6])
note(["실패의 대부분은 인라이닝 실패에서 와요: 너무 큰 메서드, 너무 깊은 호출, 메가모픽 호출(17-04).",
      "'가끔 로그로 남기기', '가끔 캐시에 넣기'처럼 드문 탈출 경로 하나가 뜨거운 경로의 최적화를 막아요.",
      "Graal 같은 다른 JIT은 '탈출하는 경로에서만 객체를 만드는' 부분 탈출 분석을 해요(17-08)."], [6], "red")

# 장면 7: 문
CH = [("인라이닝", "호출을 몸체로", "blue"), ("탈출 분석", "밖으로 나가나?", "green"), ("스칼라 치환", "객체 → 지역 변수", "green"), ("락 제거", "지역 객체 synchronized", "green"), ("상수 접기·죽은 코드", "안 쓰는 계산 삭제", "green")]
for k, (nm, d, col) in enumerate(CH):
    x = 44 + k * 146
    line, fill = C[col]
    a.add(a.rect(x, 130, 130, 70, fill, line, rx=8, sw=1.4) + a.text(x + 65, 158, nm, size=11.5, anchor="middle", weight="700", color=line) + a.text(x + 65, 182, d, size=10, anchor="middle", color=SUB), show=[7])
    if k < 4:
        a.add(a.arrow(x + 131, 165, x + 145, 165, "gray", sw=1.6), show=[7])
a.add(a.text(44, 232, "실측: synchronized(new Object()) 두 번 — 기본 0.32 ns · 0 B  |  -XX:-EliminateLocks 34.5 ns · 16 B", size=11, color=TEXT, weight="700")
      + a.text(44, 256, "실측: 지역 StringBuffer(동기화) 11.9 ns ≈ StringBuilder 10.8 ns  |  락 제거 끔 69.1 ns", size=11, color=TEXT, weight="700")
      + a.text(44, 280, "실측: sqrt 100만 번의 합을 안 쓰면 0.000 ms(통째로 삭제) · 쓰면 1.474 ms", size=11, color=TEXT, weight="700")
      + a.text(44, 312, "→ 벤치마크가 '아무것도 안 잰' 결과를 내는 이유(17-09)", size=10.8, color=MUTED), show=[7])
strip("인라이닝이 먼저 열어 줘야, 그 뒤의 최적화들이 들어올 수 있어요", [7])
note(["C2의 큰 최적화들은 대부분 '코드 한 덩어리를 통째로 볼 수 있을 때' 가능해요. 그래서 인라이닝이 문이에요.",
      "작고 단순한 메서드, 단형(monomorphic) 호출, 얕은 호출 깊이 — JIT이 좋아하는 코드는 사람이 읽기 좋은 코드와 닮았어요.",
      "다음: 반복문 최적화(펼치기·벡터화·범위 검사)와 인트린식은 본문 4·5절에서 실측으로 봐요."], [7], "blue")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "17-03_inlining-escape.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
