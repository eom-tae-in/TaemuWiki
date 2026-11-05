"""17-04 탈최적화와 OSR — 가정 위에 컴파일한 코드가 가정이 깨지면 버려지고 인터프리터로 돌아갔다가 다시 컴파일되는 과정, OSR"""
import sys, pathlib, math
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = "\u00a0"
a = Anim(W, H, "가정이 깨지면 컴파일 코드를 버리고 인터프리터로", "탈최적화(deoptimization)와 OSR",
         "C2는 프로파일을 믿고 가정 위에 코드를 만들어요. 'Animal의 하위 클래스는 Dog뿐이다', '이 호출 지점엔 Dog만 온다' 같은 가정이에요. "
         "가정이 깨지면 그 코드를 버리고(made not entrant), 실행 중이던 프레임을 인터프리터 프레임으로 다시 만들어(탈최적화) 이어서 실행한 뒤, 새 프로파일로 다시 컴파일해요. "
         "실측으로 묶음당 66 µs이던 반복이 Cat 클래스를 로드하기만 해도 3,421 µs로 튀었다가 69 µs로 돌아왔고, 진짜 Cat이 오자 2,454 µs로 튀었다가 82 µs(두 타입 인라인)가 됐고, "
         "셋째 타입 Cow가 오자 1,230 µs로 튀었다가 240 µs(메가모픽 가상 호출)에 자리 잡았어요. "
         "main에서 한 번만 도는 긴 반복문은 반복 도중에 컴파일된 코드로 갈아타는데(OSR), 이걸 끄면 15배 느렸어요.",
         scenes=[(4.8, "① 실행하며 프로파일을 모음"),
                 (4.8, "② 가정 위에 컴파일"),
                 (5.2, "③ 가정이 깨짐: 새 클래스 로드"),
                 (5.4, "④ 가정이 깨짐: 다른 타입이 옴 → 트랩"),
                 (5.2, "⑤ 단형 → 쌍형 → 메가모픽"),
                 (5.0, "⑥ 60묶음의 기록 (실측)"),
                 (5.4, "⑦ OSR: 반복문 도중에 갈아타기")])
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


def code_box(x, y, w, h, title, lines, show, col="blue", hl=None, hlcol="yellow"):
    line, fill = C[col]
    out = a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 12, y + 20, title, size=11, weight="700", color=line)
    for k, s in enumerate(lines):
        yy = y + 44 + k * 20
        if hl and k in hl:
            out += a.rect(x + 6, yy - 14, w - 12, 19, C[hlcol][1], C[hlcol][0], rx=4, sw=1)
        out += mono(x + 14, yy, s, size=11, color=MUTED if s.strip().startswith("//") else TEXT)
    a.add(out, show=show)


def rows(x, y, w, items, show, h=28, gap=6, size=10.8):
    out = ""
    for k, (s, col) in enumerate(items):
        line, fill = C[col]
        yy = y + k * (h + gap)
        out += a.rect(x, yy, w, h, fill, line, rx=6, sw=1.1) + a.text(x + 12, yy + h / 2 + 4, s, size=size, color=TEXT)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)
CHORUS = ["static long chorus(Animal[] a) {", "  long t = 0;", "  for (int i = 0; i < a.length; i++)", "    t += a[i].sound(i);", "  return t;", "}"]

# 장면 1: 프로파일
code_box(44, 120, 360, 168, "뜨거운 메서드", CHORUS, [1], "blue", hl=[3])
a.add(a.rect(424, 120, 332, 168, "#FFFFFF", C["purple"][0], rx=8, sw=1.3) + a.text(438, 142, "프로파일(MethodData) — 3단계 C1이 기록", size=11, weight="700", color=C["purple"][0]), show=[1])
rows(438, 154, 304, [("a[i].sound 호출 지점: Dog 100% · 다른 타입 0", "purple"), ("반복 조건 i < a.length: 참 1,024 · 거짓 1", "purple"),
                     ("CHA: Animal의 하위 클래스 = Dog 하나뿐", "orange")], [1])
a.add(a.text(438, 276, "CHA = 클래스 계층 분석: 지금 로드된 클래스 기준", size=10.2, color=MUTED), show=[1])
a.add(a.text(44, 316, "0단계(인터프리터)와 3단계(C1)가 실행하면서 '무엇이 왔는지'를 세요(17-02).", size=11, color=TEXT)
      + a.text(44, 340, "C2는 이 기록을 '앞으로도 그럴 것'이라는 가정으로 바꿔 코드를 만들어요.", size=11, color=TEXT, weight="700")
      + a.text(44, 364, "Dog.sound(x) = x * 3 · 배열 1,024칸 · 묶음 = chorus 200번 = 20.48만 호출", size=10.6, color=MUTED), show=[1])
strip("for (묶음 60번) for (200번) chorus(animals);   // 처음엔 전부 Dog", [1])
note(["JIT의 빠름은 '추측'에서 와요. 지금까지 Dog만 왔으니 앞으로도 Dog만 올 거라고 보는 거예요.",
      "추측이 맞으면 C처럼 빠르고, 틀리면 되돌릴 방법이 있어야 해요. 그게 탈최적화예요.",
      "C(정적 컴파일러)는 실행 전에 이런 기록이 없으니, 맞는지 모르는 가정은 하지 않아요(17-01)."], [1])

# 장면 2: 가정 위에 컴파일
code_box(44, 120, 380, 168, "C2가 만든 코드 (개념)", ["loop:", "  // a[i].sound(i) → Dog.sound 몸체", "  t += i * 3;", "  // 타입 확인 없음!", "  //  (하위 클래스가 Dog뿐이니까)", "  i++; if (i < n) goto loop"], [2], "blue", hl=[2])
a.add(a.rect(444, 120, 312, 168, C["orange"][1], C["orange"][0], rx=8, sw=1.5) + a.text(458, 144, "C2가 같이 남긴 의존성(dependency)", size=11.5, weight="700", color=C["orange"][0])
      + a.text(458, 172, "이 코드는 'Animal의 하위 클래스가", size=10.8, color=TEXT) + a.text(458, 192, "Dog뿐'일 때만 맞아요.", size=10.8, color=TEXT)
      + a.text(458, 222, "→ 새 하위 클래스가 로드되면", size=10.8, color=TEXT, weight="700") + a.text(458, 242, "   이 코드를 버릴 것", size=10.8, color=TEXT, weight="700")
      + a.text(458, 272, "JVM이 클래스 로드 때마다 검사해요", size=10.2, color=MUTED), show=[2])
a.add(a.text(44, 318, "실측: 묶음당 66 µs = 호출당 0.32 ns", size=13, color=C["green"][0], weight="700")
      + a.text(44, 344, "가상 호출이 사라지고 곱셈 한 번 + 덧셈만 남아요. 반복문은 펼쳐지고요(17-03).", size=11, color=SUB), show=[2])
strip("가정: '하위 클래스는 Dog뿐' → 확인 없이 Dog.sound를 인라인", [2])
note(["클래스 계층에 구현이 하나뿐이면, 타입 확인조차 없이 그 구현을 인라인할 수 있어요.",
      "대신 '이 가정에 기댄 코드 목록'을 JVM이 들고 있어요. 이 목록을 의존성(dependency)이라고 해요.",
      "인터페이스·추상 클래스에 구현이 하나뿐인 코드(테스트 외에는 구현 하나)가 흔한 이유로 득을 봐요."], [2], "blue")

# 장면 3: 클래스 로드
FLOW3 = [("Class.forName(\"Cat\") — Cat은 Animal의 새 하위 클래스", "yellow"),
         ("의존성 검사: chorus의 C2 코드가 이 가정에 기대고 있음 → 무효", "orange"),
         ("made not entrant: 새로 들어오는 호출은 이 코드로 못 들어옴", "red"),
         ("지금 실행 중인 프레임 → 탈최적화 표시 → 인터프리터로", "red"),
         ("다시 데우고 재컴파일: 이번엔 'Dog인가?' 확인을 붙여 인라인", "green")]
for k, (s, col) in enumerate(FLOW3):
    y = 118 + k * 40
    line, fill = C[col]
    a.add(a.rect(44, y, 470, 32, fill, line, rx=6, sw=1.2) + a.text(56, y + 21, s, size=10.8, color=TEXT), show=[3])
    if k < 4:
        a.add(a.arrow(279, y + 32, 279, y + 40, "gray", sw=1.4), show=[3])
a.add(a.rect(530, 118, 226, 192, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(544, 140, "실측 (묶음당 µs)", size=11.5, weight="700", color=TEXT)
      + mono(544, 168, "#19      66", size=11.5) + mono(544, 192, "#20   3,421  ← 로드", size=11.5, color=C["red"][0], weight="700")
      + mono(544, 216, "#21   2,677", size=11.5, color=C["red"][0]) + mono(544, 240, "#22      69", size=11.5, color=C["green"][0], weight="700")
      + a.text(544, 272, "Cat 객체는 하나도 안 넘겼는데", size=10.4, color=SUB) + a.text(544, 292, "두 묶음이 40~50배 느려졌어요", size=10.4, color=SUB), show=[3])
a.add(mono(44, 340, "PrintCompilation:  4  Deopt::chorus (29 bytes)  made not entrant: marked for deoptimization", size=10.2, color=MUTED)
      + a.text(44, 366, "재컴파일된 코드는 타입 확인 한 번이 붙었지만 거의 같은 속도(69 µs)", size=10.8, color=SUB), show=[3])
strip("Cat을 넘긴 적이 없어도, 로드되기만 하면 가정이 깨져요", [3])
note(["클래스 로드가 '가정을 깨는 사건'이에요. 플러그인을 늦게 로드하거나 프록시 클래스를 만들면 일어나요.",
      "버려진 코드는 바로 지워지지 않아요. 실행 중인 프레임이 다 빠져나간 뒤에 코드 캐시에서 치워져요(17-02).",
      "이번 재컴파일은 CHA 대신 프로파일(여전히 Dog 100%)을 믿고 '확인 + 인라인'을 했어요."], [3], "red")

# 장면 4: 트랩
code_box(44, 120, 360, 168, "재컴파일된 C2 코드 (개념)", ["loop:", "  if (a[i].klass != Dog)", "      uncommon_trap(class_check);", "  t += i * 3;", "  i++; if (i < n) goto loop", "  // 트랩 = '안 일어날 줄 안 길'"], [4], "blue", hl=[1, 2], hlcol="red")
STEPS4 = [("① Cat이 옴 → 확인 실패 → 트랩", "red"), ("② 컴파일된 프레임 → 인터프리터 프레임으로 재구성", "orange"),
          ("    레지스터 값 → 지역 변수, 지운 객체는 다시 만듦", "orange"), ("③ 같은 바이트코드 위치부터 인터프리터로 계속", "yellow"),
          ("④ 새 프로파일(Dog 50 · Cat 50) → 두 타입 인라인", "green")]
rows(420, 120, 336, STEPS4, [4], h=26, gap=6, size=10.6)
a.add(mono(44, 312, "[deoptimization] … Deopt.chorus … trap_bci=15 class_check maybe_recompile", size=10.4, color=MUTED)
      + a.text(44, 340, "실측: #34 69 µs → #35 2,454 µs(트랩·재컴파일) → #36 82 µs", size=12, color=TEXT, weight="700")
      + a.text(44, 364, "쌍형 인라인: 'Dog면 x*3, Cat이면 x+7, 그 밖이면 트랩' — 확인 분기 하나가 늘어 66 → 82 µs", size=10.6, color=SUB), show=[4])
strip("가정한 타입이 아닌 객체가 오면 → uncommon trap → 탈최적화", [4])
note(["C2는 '안 일어날 것 같은 길'을 코드로 만들지 않고 트랩 하나만 놓아요. 그래서 코드가 작고 빨라요.",
      "트랩에 걸리면 그 순간의 레지스터·스택 상태를 인터프리터가 이해하는 모양으로 바꿔요(탈최적화).",
      "-Xlog:deoptimization=debug로 이유(class_check, unstable_if, null_check, range_check…)를 볼 수 있어요."], [4], "orange")

# 장면 5: 단형·쌍형·메가모픽
COL5 = [("단형 (1타입)", ["확인 1번 + 인라인"], "0.44 ns", "66 µs", "green"),
        ("쌍형 (2타입)", ["확인 2번 + 둘 다 인라인"], "0.58 ns", "82 µs", "green"),
        ("메가모픽 (3타입+)", ["가상 호출(vtable·itable)", "인라인 없음"], "5.38 ns", "240 µs", "red")]
for k, (nm, ds, t1, t2, col) in enumerate(COL5):
    x = 44 + k * 240
    line, fill = C[col]
    out = a.rect(x, 120, 224, 168, fill, line, rx=8, sw=1.4) + a.text(x + 112, 146, nm, size=12.5, anchor="middle", weight="700", color=line)
    for j, d in enumerate(ds):
        out += a.text(x + 112, 172 + j * 20, d, size=10.8, anchor="middle", color=TEXT)
    out += a.text(x + 112, 232, "무작위 순서 " + t1 + "/호출", size=11, anchor="middle", weight="700", color=line)
    out += a.text(x + 112, 258, "타임라인 묶음 " + t2, size=11, anchor="middle", weight="700", color=line)
    a.add(out, show=[5])
a.add(a.text(44, 316, "타입 프로파일은 호출 지점마다 2칸(TypeProfileWidth=2) — 셋째 타입부터는 '여러 타입'으로만 남아요", size=11, color=TEXT)
      + a.text(44, 340, "한 타입이 90% 이상이면(TypeProfileMajorReceiverPercent) 그것만 인라인 → 실측 95%: 0.70 ns", size=11, color=TEXT)
      + a.text(44, 364, "8타입 9.59 ns · 네 타입으로 데운 뒤 한 타입만 넣어도 1.81 ns(프로파일 오염)", size=11, color=C["red"][0], weight="700"), show=[5])
strip("x.area() 한 호출 지점에 오는 타입 수 (실측, 1,024개 배열)", [5])
note(["메가모픽이 되면 인라인이 막히고, 인라인이 막히면 탈출 분석·상수 접기도 같이 막혀요(17-03).",
      "무작위 순서의 가상 호출은 CPU의 분기 예측도 자주 틀려서 더 느려요(5.38 vs 오염된 한 타입 1.81 ns).",
      "한 번 메가모픽으로 컴파일되면 가정이 깨질 일이 없으니, 다시 단형이 돼도 그대로예요(오염)."], [5], "red")

# 장면 6: 타임라인 그래프
DATA = [2644, 699, 641, 521, 66, 67, 66, 66, 66, 66, 71, 66, 66, 68, 66, 66, 66, 66, 66, 66, 3421, 2677, 69, 69, 69, 70, 69, 69, 69, 69,
        70, 69, 70, 69, 69, 2454, 82, 82, 96, 82, 82, 82, 82, 83, 82, 82, 82, 82, 82, 82, 1230, 542, 273, 239, 240, 240, 255, 240, 240, 253]
X0, Y0, GW, GH = 84, 340, 660, 200          # 그래프 영역: 바닥 Y0, 높이 GH
LO, HI = math.log10(30), math.log10(5000)
out = ""
for v in (50, 100, 300, 1000, 3000):
    y = Y0 - (math.log10(v) - LO) / (HI - LO) * GH
    out += f'<line x1="{X0}" y1="{y:.1f}" x2="{X0 + GW}" y2="{y:.1f}" stroke="#E4E0D6" stroke-width="1"/>' + a.text(X0 - 6, y + 4, f"{v:,}", size=9.5, anchor="end", color=MUTED)
bw = GW / len(DATA)
for i, v in enumerate(DATA):
    h = (math.log10(v) - LO) / (HI - LO) * GH
    col = C["red"][0] if v > 400 else (C["green"][0] if i < 35 else (C["blue"][0] if i < 50 else C["orange"][0]))
    out += f'<rect x="{X0 + i * bw + 1:.1f}" y="{Y0 - h:.1f}" width="{bw - 2:.1f}" height="{h:.1f}" fill="{col}" rx="1.5"/>'
out += f'<line x1="{X0}" y1="{Y0}" x2="{X0 + GW}" y2="{Y0}" stroke="{MUTED}" stroke-width="1.2"/>'
for i, lab in ((0, "데우기"), (20, "Cat 로드"), (35, "Cat 절반"), (50, "Cow 추가")):
    out += a.text(X0 + i * bw + 2, Y0 + 18, "#" + str(i) + " " + lab, size=10, color=TEXT, weight="700")
out += a.text(X0 + 4 * bw, 128, "단형 66 µs", size=10.6, color=C["green"][0], weight="700") + a.text(X0 + 36 * bw, 128, "쌍형 82 µs", size=10.6, color=C["blue"][0], weight="700")
out += a.text(X0 + 52 * bw, 128, "메가모픽 240 µs", size=10.6, color=C["orange"][0], weight="700")
out += a.text(40, 132, "µs", size=10, color=MUTED) + a.text(X0 + GW, 378, "가로: 묶음 번호 · 세로: µs(로그 눈금)", size=10, anchor="end", color=MUTED)
a.add(out, show=[6])
strip("묶음마다 걸린 시간 — 빨간 막대 = 탈최적화 후 인터프리터·재컴파일 구간", [6], size=11.8)
note(["사건마다 '튀었다가 → 새 자리에 안착'하는 모양이 반복돼요. 튀는 건 한두 묶음(수 ms)뿐이에요.",
      "진짜 비용은 튀는 순간보다 '어디에 안착하느냐'예요: 66 → 82 → 240 µs(메가모픽은 3.6배).",
      "운영에서 배포 직후나 새 기능이 처음 쓰일 때 지연이 잠깐 튀는 이유 중 하나예요(17-07의 워밍업과도 연결)."], [6])

# 장면 7: OSR
code_box(44, 120, 330, 148, "main에서 딱 한 번 불리는 메서드", ["static void main(…) {", "  for (int i = 1; i <= 6710만; i++)", "    s += (i ^ (s >>> 7)) * 31;", "  …결과 출력…", "}"], [7], "blue", hl=[1])
OSR = [("호출은 1번뿐 → 호출 횟수로는 컴파일 안 됨", "gray"), ("반복(되돌아가기) 6만 번 → 3단계 OSR 컴파일", "yellow"),
       ("반복 도중 인터프리터 프레임 → 컴파일된 프레임", "green"), ("더 뜨거워지면 4단계 OSR로 또 갈아탐", "green"),
       ("반복이 끝남 → 안 가 본 출구 → 트랩(unstable_if)", "orange")]
rows(390, 120, 366, OSR, [7], h=24, gap=6, size=10.6)
a.add(mono(44, 296, "PrintCompilation:  15 % 4  Deopt::osrChild @ 21 (146 bytes)   ← %가 OSR, @ 21은 반복문 위치", size=10.2, color=MUTED)
      + a.text(44, 324, "실측(419만 번씩 끊어 잼): 기본 7.4 → 6.2 → 5.1 ms … · OSR 끔 76~102 ms(15배)", size=11.5, color=TEXT, weight="700")
      + a.text(44, 350, "C1만(TieredStopAtLevel=1) 6.5 ms · 같은 반복문을 메서드로 데워 일반 컴파일 85 ms ≈ OSR 86 ms", size=10.8, color=SUB), show=[7])
strip("On-Stack Replacement: 실행 중인 반복문 한가운데서 코드를 바꿔 끼움", [7], size=12)
note(["OSR은 '실행 중인 프레임을 컴파일된 프레임으로' 바꾸는, 탈최적화의 반대 방향이에요.",
      "main의 긴 반복문, 한 번 불려 오래 도는 배치 작업이 이걸로 빨라져요. 순진한 벤치마크도 대부분 OSR 코드를 재요(17-09).",
      "반복이 끝나 한 번도 안 가 본 출구에 닿으면 트랩으로 다시 인터프리터로 돌아가요 — 그래도 맞게 동작해요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "17-04_deoptimization.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
