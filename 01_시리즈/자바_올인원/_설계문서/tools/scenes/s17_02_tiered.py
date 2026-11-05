"""17-02 계층형 컴파일 — 호출 횟수에 따라 0 → 3 → 4단계로 올라가는 메서드, 지름길(1·2단계), 코드 캐시"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "계층형 컴파일: 0 → 3 → 4단계", "인터프리터 · C1 · C2 · 코드 캐시",
         "HotSpot은 메서드를 인터프리터(0단계)로 시작해 호출 횟수와 반복 횟수를 세요. 실측으로 반복문 10번짜리 메서드는 205번째 호출 때 "
         "C1의 3단계(전체 프로파일)로, 1,844번째 호출 때 C2의 4단계로 올라갔어요. 필드 하나 돌려주는 단순 메서드는 128번째 호출 때 곧장 1단계(프로파일 없는 C1)로 갔어요. "
         "같은 메서드의 속도는 0단계 1,497, 1단계 168, 3단계 216, 4단계 92 마이크로초였어요. 3단계가 1단계보다 느린 건 프로파일을 모으는 비용이에요. "
         "컴파일된 코드는 코드 캐시의 세 구역에 들어가고, 코드 캐시를 3 MiB로 줄이고 비우기를 끄자 컴파일러가 꺼져 같은 일이 4.5배 느려졌어요.",
         scenes=[(4.6, "① 0단계: 인터프리터가 세면서 실행"),
                 (4.6, "② 문턱을 넘으면 3단계(C1) 요청"),
                 (4.8, "③ 3단계: C1 코드가 프로파일을 모음"),
                 (4.8, "④ 다시 문턱 → 4단계(C2)"),
                 (4.8, "⑤ 지름길: 1단계와 2단계"),
                 (4.8, "⑥ 코드 캐시의 세 구역"),
                 (5.2, "⑦ 코드 캐시가 가득 차면")])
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


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 파이프라인(장면 1~5): 0단계 → 3단계 → 4단계, 아래에 1·2단계 ──
PIPE = [1, 2, 3, 4, 5]
S0, S3, S4 = (44, 130, 180, 96), (310, 130, 180, 96), (576, 130, 180, 96)


def stage(box, title, sub, col, show, hot=False):
    x, y, w, h = box
    line, fill = C[col]
    out = a.rect(x, y, w, h, fill if hot else "#FFFFFF", line, rx=9, sw=2.2 if hot else 1.3)
    out += a.text(x + w / 2, y + 26, title, size=13, anchor="middle", weight="700", color=line)
    out += a.text(x + w / 2, y + 48, sub, size=10.6, anchor="middle", color=SUB)
    a.add(out, show=show)


for sc in PIPE:
    stage(S0, "0단계 인터프리터", "바이트코드를 한 줄씩 · 셈", "gray", [sc], hot=(sc == 1))
    stage(S3, "3단계 C1 + 프로파일", "빨리 컴파일 · 타입·분기 기록", "blue", [sc], hot=(sc == 3))
    stage(S4, "4단계 C2", "늦게, 깊게 최적화", "green", [sc], hot=(sc == 4))
a.add(a.arrow(226, 178, 306, 178, "gray", sw=2) + a.arrow(492, 178, 572, 178, "gray", sw=2), show=PIPE)

# 장면 1: 카운터
a.add(a.rect(56, 194, 156, 24, "#FFFFFF", C["orange"][0], rx=5, sw=1.2) + mono(134, 211, "호출 i · 반복 b", size=10.6, anchor="middle", color=C["orange"][0], weight="700"), show=[1])
CNT = [("103번째", "b=1,030", "반복 1,024번째 → 물어봄: 아직"), ("128번째", "i=128", "호출 128번째 → 물어봄: 아직"), ("205번째", "b=2,050", "반복 2,048번째 → 물어봄: 올려!")]
for k, (c, v, d) in enumerate(CNT):
    col = C["orange"][0] if k == 2 else TEXT
    a.add(mono(56, 248 + k * 34, f"{c} 호출 {v}", size=10.6, color=col, weight="700") + a.text(56, 264 + k * 34, d, size=10.2, color=col if k == 2 else SUB), show=[1])
a.add(a.text(56, 362, "호출 128번마다, 반복 1,024번마다 '올려 보낼까?'를 정책에 물어요", size=10.4, color=MUTED), show=[1])
a.add(a.text(310, 262, "work(10): 반복문 10번짜리 메서드", size=11, weight="700", color=TEXT)
      + mono(310, 284, "long s = 0;", size=10.6) + mono(310, 302, "for (int i = 0; i < n; i++) s += …;", size=10.6)
      + mono(310, 320, "return s;", size=10.6), show=[1])
strip("인터프리터는 실행하면서 메서드마다 호출 횟수(i)와 반복문 횟수(b)를 세요", [1])
note(["처음엔 모든 메서드가 0단계예요. 바로 시작할 수 있지만 느려요(실측 같은 일 1,497 µs).",
      "세는 것이 핵심이에요. '얼마나 뜨거운가'를 알아야 어디에 컴파일 비용을 쓸지 정하니까요.",
      "반복문이 있는 메서드는 호출 한 번에 b가 여러 번 올라가서 더 빨리 뜨거워져요."], [1])

# 장면 2: 문턱
a.add(a.rect(44, 244, 446, 62, C["yellow"][1], C["yellow"][0], rx=8, sw=1.4)
      + mono(58, 268, "0 → 3:  i ≥ 200  또는  (i ≥ 100 그리고 i + b ≥ 2,000)", size=11.2, weight="700")
      + a.text(58, 292, "실측 work(10): 205번째 호출 때 → i 205 + b 약 2,050 ≥ 2,000", size=10.8, color=SUB), show=[2])
a.add(a.rect(514, 244, 242, 62, "#FFFFFF", C["blue"][0], rx=8, sw=1.2) + a.text(528, 266, "C1 대기열 → C1 컴파일러 스레드", size=11, weight="700", color=C["blue"][0])
      + a.text(528, 290, "앱 스레드는 기다리지 않고 계속 0단계로", size=10.4, color=SUB), show=[2])
a.add(a.path_arrow("M 226 200 C 260 230, 280 240, 300 244", "orange", sw=1.6), show=[2])
a.add(a.text(44, 340, "대기열이 길면 문턱이 높아져요(대기열 길이 ÷ (Tier3LoadFeedback × 컴파일러 수) + 1 배)", size=10.8, color=MUTED), show=[2])
strip("Tier3InvocationThreshold=200 · Tier3MinInvocationThreshold=100 · Tier3CompileThreshold=2000", [2], size=11.2)
note(["호출만 200번이거나, 호출이 100번 넘고 '호출 + 반복'이 2,000을 넘으면 3단계로 올려요.",
      "반복문 하나에 오래 머무는 메서드는 반복 횟수(60,000)만으로 실행 도중 갈아타요(OSR, 17-04).",
      "컴파일은 백그라운드 스레드가 해요. 끝나면 다음 호출부터 새 코드로 들어가요."], [2], "yellow")

# 장면 3: 3단계
a.add(a.rect(44, 244, 712, 92, "#FFFFFF", C["blue"][0], rx=8, sw=1.2)
      + a.text(58, 266, "3단계 C1 코드가 기록하는 것(MethodData)", size=11.5, weight="700", color=C["blue"][0])
      + a.text(58, 290, "• 분기마다 어느 쪽으로 몇 번 갔나   • 호출·형변환 지점마다 어떤 타입이 왔나   • 호출·반복 횟수", size=10.8, color=SUB)
      + a.text(58, 314, "→ C2가 '한 번도 안 간 분기는 빼고, 늘 오는 타입은 인라인'하는 재료(17-03)", size=10.8, color=TEXT), show=[3])
BARS = [("0단계", 1497, "gray"), ("1단계 C1", 168, "blue"), ("3단계 C1+프로파일", 216, "blue"), ("4단계 C2", 92, "green")]
for k, (nm, us, col) in enumerate(BARS):
    y = 344 + k * 13
    w = us / 1497 * 420
    a.add(a.rect(200, y, w, 10, C[col][1], C[col][0], rx=2, sw=1) + a.text(192, y + 9, nm, size=9.6, anchor="end", color=SUB) + a.text(206 + w, y + 9, f"{us} µs", size=9.6, color=C[col][0], weight="700"), show=[3])
strip("3단계는 1단계보다 느려요 — 프로파일을 모으는 값(실측 216 vs 168 µs)", [3])
note(["C1은 빨리 컴파일하는 대신 최적화가 얕아요. 3단계는 거기에 프로파일 기록 코드를 더 넣어요.",
      "그래서 3단계는 오래 머물 곳이 아니라 C2로 가는 정거장이에요. 프로파일이 모이면 다음으로 가요.",
      "실측(배열 10만 칸 훑기): 0단계 1,497 · 1단계 168 · 2단계 167 · 3단계 216 · 4단계 92 µs."], [3], "blue")

# 장면 4: 4단계
a.add(a.rect(44, 244, 446, 62, C["yellow"][1], C["yellow"][0], rx=8, sw=1.4)
      + mono(58, 268, "3 → 4:  i ≥ 5,000  또는  (i ≥ 600 그리고 i + b ≥ 15,000)", size=11.2, weight="700")
      + a.text(58, 292, "실측 work(10): 1,844번째 호출 때 4단계(3단계에서 다시 센 값으로)", size=10.8, color=SUB), show=[4])
a.add(a.rect(514, 244, 242, 62, "#FFFFFF", C["green"][0], rx=8, sw=1.2) + a.text(528, 266, "C2 대기열 → C2 컴파일러 스레드", size=11, weight="700", color=C["green"][0])
      + a.text(528, 290, "바이트당 C1보다 5배 이상 느리게 컴파일", size=10.4, color=SUB), show=[4])
a.add(mono(44, 336, "b 4 TieredDemo::work (29 bytes)", size=10.8, color=C["green"][0], weight="700")
      + mono(44, 356, "  3 TieredDemo::work (29 bytes) made not entrant: not used", size=10.8, color=MUTED)
      + a.text(44, 380, "4단계가 준비되면 3단계 코드는 '새로 들어가지 마'(not entrant) 표시 후 치워져요", size=10.6, color=SUB), show=[4])
strip("CITime 실측: C1 746개 0.16초(36만 B/s) · C2 112개 0.35초(6.7만 B/s)", [4], size=11.6)
note(["C2는 프로파일을 믿고 깊게 최적화해요: 인라이닝, 반복문 펼치기, 벡터화, 탈출 분석(17-03).",
      "C2가 모든 메서드에 가는 게 아니에요. 1초 남짓한 부하에서 C1은 746개, C2는 112개를 컴파일했어요.",
      "프로파일이 틀린 것으로 드러나면 4단계 코드도 버리고 0단계로 돌아가요(탈최적화, 17-04)."], [4], "green")

# 장면 5: 지름길
S1, S2 = (176, 250, 200, 70), (424, 250, 200, 70)
a.add(a.rect(*S1, C["blue"][1], C["blue"][0], rx=9, sw=1.8) + a.text(276, 274, "1단계 C1 (프로파일 없음)", size=12, anchor="middle", weight="700", color=C["blue"][0])
      + a.text(276, 296, "더 좋아질 게 없는 단순 메서드", size=10.4, anchor="middle", color=SUB), show=[5])
a.add(a.rect(*S2, "#FFFFFF", C["blue"][0], rx=9, sw=1.3) + a.text(524, 274, "2단계 C1 + 횟수만", size=12, anchor="middle", weight="700", color=C["blue"][0])
      + a.text(524, 296, "C2 대기열이 길 때 잠시 머무는 곳", size=10.4, anchor="middle", color=SUB), show=[5])
a.add(a.path_arrow("M 134 226 C 140 260, 150 280, 172 284", "blue", sw=1.6) + a.path_arrow("M 400 226 C 410 240, 420 248, 470 250", "blue", sw=1.4, dash="4 3"), show=[5])
a.add(a.text(176, 342, "실측: 필드 하나 돌려주는 getValue() → 128번째 호출 때 곧장 1단계", size=10.8, color=TEXT, weight="700")
      + a.text(176, 362, "실측: 메서드 600개를 한꺼번에 뜨겁게 → 2단계 컴파일 4~108번(실행마다 다름)", size=10.8, color=TEXT, weight="700")
      + a.text(176, 382, "어느 단계에서든 가정이 깨지면 → 0단계로(탈최적화)", size=10.6, color=MUTED), show=[5])
strip("흔한 길 0 → 3 → 4 · 단순하면 0 → 1 · C2가 바쁘면 0 → 2 → 3 → 4", [5])
note(["접근자(getter)나 상수를 돌려주는 메서드는 프로파일을 모아도 더 좋아질 게 없어서 1단계에서 끝내요.",
      "C2 대기열이 길면 3단계에서 비싼 프로파일을 오래 돌리는 대신 2단계(횟수만)로 기다려요.",
      "02-08에서 Life$Item::price가 1단계로 간 이유가 이거예요."], [5], "blue")

# 장면 6: 코드 캐시 구역
SEG = [("non-nmethods", "인터프리터·스텁·어댑터", 5.7, 1.45, "gray"), ("profiled nmethods", "2·3단계 코드", 117.2, 1.11, "blue"), ("non-profiled nmethods", "1·4단계 코드", 117.2, 0.39, "green")]
for k, (nm, d, size, used, col) in enumerate(SEG):
    y = 126 + k * 84
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 70, "#FFFFFF", line, rx=8, sw=1.3) + a.text(60, y + 26, f"CodeHeap '{nm}'", size=12, weight="700", color=line)
          + a.text(60, y + 50, d, size=11, color=SUB)
          + a.text(740, y + 26, f"크기 {size:.1f} MiB", size=11.5, anchor="end", weight="700", color=TEXT)
          + a.text(740, y + 50, f"부하 끝 사용 {used:.2f} MiB", size=11, anchor="end", color=line, weight="700"), show=[6])
strip("기본 ReservedCodeCacheSize = 240 MiB → 세 구역으로 나눔(SegmentedCodeCache)", [6])
note(["JIT이 만든 기계어(nmethod)는 힙이 아니라 코드 캐시라는 별도 메모리에 살아요(16-18의 NMT 'Code').",
      "수명이 다른 것끼리 나눠 둬요: 곧 버릴 3단계 코드와 오래 쓸 4단계 코드를 섞지 않으려고요.",
      "실측: 컬렉션·스트림·정규식 1초 부하 뒤 nmethod 1,031개, 합쳐 3 MiB 남짓. 큰 서버 앱은 수십~수백 MB."], [6])

# 장면 7: 가득 차면
R7 = [("기본 240 MiB", [1260, 490, 458, 450], "green", "컴파일 1.8초"), ("3 MiB (비우기 켬)", [2357, 1776, 1074, 1130], "orange", "컴파일 3.7초 — 버리고 또 컴파일"),
      ("3 MiB, 비우기 끔", [2476, 2174, 1969, 2005], "red", "CodeCache is full. Compiler has been disabled.")]
a.add(a.text(44, 128, "서로 다른 뜨거운 메서드 2,000개 × 300번 호출을 네 차례(ms)", size=11.5, weight="700", color=TEXT), show=[7])
for k, (nm, vals, col, msg) in enumerate(R7):
    y = 144 + k * 80
    line, fill = C[col]
    out = a.rect(44, y, 712, 70, fill, line, rx=8, sw=1.3) + a.text(58, y + 24, nm, size=12, weight="700", color=line) + a.text(58, y + 50, msg, size=10.8, color=SUB)
    for j, v in enumerate(vals):
        bx = 330 + j * 104
        bw = v / 2500 * 92
        out += a.rect(bx, y + 34, bw, 14, "#FFFFFF", line, rx=2, sw=1) + a.text(bx, y + 28, f"{v:,}", size=10.4, color=line, weight="700")
    a.add(out, show=[7])
strip("코드 캐시가 모자라면: 버리고 다시 컴파일하거나, 아예 컴파일을 멈춰요", [7])
note(["가득 차면 HotSpot은 오래 안 쓴 코드를 버려(비우기) 자리를 만들지만, 계속 모자라면 컴파일과 버리기를 반복해요.",
      "비우기를 끄면 'Compiler has been disabled' — 이후 새로 뜨거워지는 코드는 영영 인터프리터로 돌아요(실측 4.5배 느림).",
      "로그에서 이 경고를 보면 -XX:ReservedCodeCacheSize를 늘려요. jcmd Compiler.codecache로 사용량을 봐요."], [7], "red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "17-02_tiered-compilation.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
