"""08번 프로그래밍 언어론의 그림. 실행 결과는 labs/08의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("글자를 옮기고, 실행하고, 다 쓴 자리를 거둬요", 230, "Hold.java를 javac가 바이트코드로 옮기고 JVM이 실행해 힙에 객체를 만들며, 닿지 않게 되면 GC가 거두는 순서")
for i, (t, s, who, tone) in enumerate((("Hold.java", "글자", "", "rest"), ("Hold.class", "바이트코드", "javac", "main"), ("실행", "해석하다가 기계어로", "JVM", "main"), ("객체", "힙에 생김", "new", "good"), ("빈자리", "닿지 않게 된 뒤", "GC", "shared"))):
    x = 24 + i * 138; f.box(x, 98, 120, 64, t, sub=s, tone=tone, size=15); f.text(x + 60, 86, who, 15, tone, True, "middle") if who else None
    if i: f.arrow(x - 18, 130, x, 130)
f.end(168); f.put("08_글자에서_빈자리까지")

f = Fig("약속에는 기대도 되지만, 선택은 바뀌어요", 230, "int는 32비트라는 것과 닿지 않는 객체를 거둔다는 것은 언어의 약속, 기본 GC와 참조의 크기는 실행기의 선택으로 나눈 그림")
for x, t, tone, rows in ((24, "언어의 약속", "good", ("int는 32비트예요", "안 닿는 객체는 거둬요")), (372, "이 JVM의 선택", "shared", ("기본 GC는 G1이에요", "참조는 4바이트예요"))):
    f.panel(x, 60, 324, 134, t, tone)
    for i, r in enumerate(rows): f.box(x + 20, 96 + i * 46, 284, 38, r, tone=tone, size=15)
f.end(194); f.put("08_약속과_선택")

# ---- 03 ----
f = Fig("변수에는 객체가 아니라 참조가 들어 있어요", 260, "스택의 b17과 same이 힙의 Bike 객체 하나를 함께 가리키고, n에는 7이라는 값이 바로 들어 있는 그림")
f.panel(24, 60, 250, 176, "스택", "main"); f.panel(420, 60, 276, 176, "힙", "good")
for i, (n, v) in enumerate((("b17", "참조"), ("same", "참조"), ("n", "7"))): f.text(44, 118 + i * 46, n, 15, "plain", True, code=True); f.box(120, 94 + i * 46, 130, 38, v, tone="main" if v == "참조" else "rest", size=15)
f.box(460, 104, 196, 68, "Bike", sub="HELD, 8", tone="good"); f.arrow(250, 113, 460, 128, tone="main"); f.arrow(250, 159, 460, 150, tone="main")
f.end(236); f.put("08_이름_둘에_객체_하나")

f = Fig("먼저 해석하고, 자주 쓰는 것만 기계어로 바꿔요", 220, "Hold.java를 javac가 Hold.class로 옮기고 JVM이 해석해 실행하며, 자주 쓰는 부분은 JIT가 기계어로 바꾸는 그림")
f.box(24, 102, 120, 56, "Hold.java", sub="글자", tone="rest", size=15); f.arrow(144, 130, 226, 130, "javac"); f.box(226, 102, 130, 56, "Hold.class", sub="바이트코드", tone="main", size=15)
f.arrow(356, 130, 466, 98, tone="shared"); f.box(466, 68, 230, 52, "해석해서 실행", sub="처음부터 바로", tone="shared"); f.arrow(356, 130, 466, 170, tone="good"); f.box(466, 144, 230, 52, "JIT가 기계어로", sub="자주 쓰는 부분만", tone="good")
f.end(196); f.put("08_해석과_JIT")

f = Fig("곱셈이 먼저인 까닭은 나무의 아래에 있어서예요", 300, "version + 2 * 3이라는 글자가 낱말 다섯 개로 끊기고, 더하기 아래에 곱하기가 있는 나무로 묶이는 그림")
f.text(24, 84, "글자", 14, "rest"); f.box(100, 62, 200, 36, "version + 2 * 3", tone="rest", code=True)
f.text(24, 142, "토큰", 14, "rest")
for i, (t, w) in enumerate((("version", 84), ("+", 36), ("2", 36), ("*", 36), ("3", 36))): f.box(100 + (0 if i == 0 else 48 + i * 44), 120, w, 36, t, tone="main", code=True)
f.arrow(200, 98, 200, 120)
f.text(400, 84, "나무", 14, "rest"); f.box(520, 66, 44, 38, "+", tone="good", code=True); f.box(440, 134, 90, 38, "version", tone="main", code=True); f.box(580, 134, 44, 38, "*", tone="good", code=True); f.box(546, 202, 40, 38, "2", tone="main", code=True); f.box(622, 202, 40, 38, "3", tone="main", code=True)
for a, b, c, d in ((530, 104, 490, 134), (554, 104, 596, 134), (594, 172, 570, 202), (612, 172, 638, 202)): f.line(a, b, c, d, "good")
f.arrow(368, 138, 432, 138); f.end(240); f.put("08_글자에서_나무까지")

pairs("08_거절되는_단계", "잘못된 코드도 거절되는 단계가 달라요 (실측)", "version # 1은 모르는 글자라 어휘 오류, version + * 3은 순서가 틀려 구문 오류, speed + 1은 없는 이름이라 이름 오류가 나는 결과",
      [("", "모르는 글자", "version [[#]] 1", "어휘 오류", "bad"), ("", "틀린 순서", "version [[+ *]] 3", "구문 오류", "bad"), ("", "없는 이름", "[[speed]] + 1", "이름 오류", "bad")],
      "", ("틀린 점", "넣은 코드", "거절한 단계"), (130, 330, 160))

f = Fig("어떤 send인지는 실행할 때 객체가 정해요", 240, "컴파일할 때는 변수의 타입 Notifier에 send(String)이 있는지 확인하고, 실행할 때는 실제 객체 SmsNotifier의 send를 부르는 그림")
f.text(24, 100, "컴파일할 때", 15, "main", True); f.box(150, 70, 230, 52, "Notifier", sub="변수의 타입", tone="main"); f.arrow(380, 96, 440, 96, tone="main"); f.box(440, 70, 256, 52, "send(String)이 있나?", tone="rest", size=15)
f.text(24, 182, "실행할 때", 15, "good", True); f.box(150, 152, 230, 52, "SmsNotifier", sub="객체의 타입", tone="good"); f.arrow(380, 178, 440, 178, tone="good"); f.box(440, 152, 256, 52, "문자를 보내는 send", tone="good", size=15)
f.end(204); f.put("08_두_번_고르는_메서드")

pairs("08_별명으로_고치기", "same을 고쳤는데 b17이 바뀌었어요 (실측)", "Bike same = b17으로 참조를 복사하고 same.version을 100으로 바꾸니 b17.version도 100이 되는 결과",
      [("", "참조를 복사", "Bike same = b17;\n[[same]].version = 100;", "b17.version\n100", "good")],
      "", ("한 일", "실제 코드", "결과"), (120, 360, 160))

pairs("08_언어마다_다른_클로저", "비슷한 코드인데 기억하는 것이 달라요 (실측)", "Java는 값을 복사해 B17 B18 B19를, Python은 변수를 기억해 B19 세 번을, 기본값으로 붙잡으면 B17 B18 B19를 출력하는 비교",
      [("", "Java", "for (String id : …) prints.add([[() -> id]]);", "B17 B18 B19\n값을 기억", "good"), ("", "Python", "prints.append([[lambda: bike]])", "B19 B19 B19\n변수를 기억", "bad"), ("", "Python,\n값을 붙잡기", "[lambda [[bike=bike]]: bike for bike in …]", "B17 B18 B19", "good")],
      "", ("언어", "실제 코드", "출력"), (112, 400, 134))

# ---- 04 ----
f = Fig("프레임은 사라지고, 닿는 객체는 남아요", 270, "approve 메서드가 끝나면 프레임과 지역 변수는 사라지지만, 정적 맵이 가리키는 결과 객체는 힙에 남고 아무도 안 가리키는 자전거 객체는 거둬지는 그림")
for x, t in ((24, "실행 중"), (372, "끝난 뒤")):
    done = x > 24; f.panel(x, 60, 324, 188, t, "good" if done else "main")
    f.box(x + 16, 96, 120, 46, "approve", sub="지역 변수 b", tone="rest" if done else "main", dashed=done, size=15); f.box(x + 16, 176, 120, 46, "정적 맵", tone="shared", size=15)
    f.box(x + 196, 96, 112, 46, "자전거", tone="rest" if done else "good", dashed=done, size=15); f.box(x + 196, 176, 112, 46, "결과", tone="good", size=15); f.arrow(x + 136, 199, x + 196, 199, tone="good")
    if not done: f.arrow(x + 136, 119, x + 196, 119)
    else: f.text(x + 166, 162, "사라짐, 거둬도 됨", 14, "bad", True, "middle")
f.end(248); f.put("08_사라지는_것과_남는_것")

f = Fig("연 순서의 반대로 닫히고, 원래 예외가 살아남아요 (실측)", 250, "연결을 열고 문장을 연 뒤 예외가 나면 문장, 연결 순서로 닫고 finally를 거쳐 main의 catch가 자전거 갱신 실패를 받는 순서")
for i, (t, tone) in enumerate((("열기 연결", "main"), ("열기 문장", "main"), ("예외", "bad"))): f.box(24 + i * 150, 70, 126, 46, t, tone=tone); f.arrow(24 + i * 150 - 24, 93, 24 + i * 150, 93) if i else None
for i, (t, tone) in enumerate((("닫기 문장", "shared"), ("닫기 연결", "shared"), ("finally", "rest"), ("main의 catch", "good"))): f.box(24 + i * 174, 168, 150, 46, t, tone=tone); f.arrow(24 + i * 174 - 24, 191, 24 + i * 174, 191, tone="shared") if i else None
f.line(387, 116, 387, 142, "bad"); f.line(387, 142, 99, 142, "bad"); f.arrow(99, 142, 99, 168, tone="bad"); f.text(405, 142, "접으면서 되돌아감", 14, "bad")
f.end(216); f.put("08_연_순서의_반대로")

f = Fig("넣고, 꺼내 계산하고, 다시 넣어요 (실측)", 270, "7, 2, 3을 차례로 스택에 넣고 mul이 2와 3을 꺼내 6을, add가 7과 6을 꺼내 13을 넣는 모습")
for i, (op, cells, tone) in enumerate((("load version", ["7"], "main"), ("push 2", ["7", "2"], "main"), ("push 3", ["7", "2", "3"], "main"), ("mul", ["7", "6"], "good"), ("add", ["13"], "good"))):
    x = 30 + i * 136
    for k, c in enumerate(cells): f.box(x + 20, 168 - k * 42, 76, 38, c, tone=tone if k == len(cells) - 1 else "rest", code=True)
    f.line(x + 10, 210, x + 106, 210, "rest", width=2); f.text(x + 58, 234, op, 14, tone, True, "middle", code=True)
f.end(240); f.put("08_스택으로_계산하기")

pairs("08_두_번째부터_다른_이름", "처음 쓸 때 한 번, 실패하면 오류 이름이 바뀌어요 (실측)", "상수 MAX를 읽으면 초기화 없이 20, WAIT를 읽으면 초기화한 뒤 2, 초기화에 실패하는 클래스는 처음에 ExceptionInInitializerError, 두 번째부터 NoClassDefFoundError가 나는 결과",
      [("", "상수 읽기", "static final int [[MAX = 20]];", "20\n초기화 안 함", "good"), ("", "상수 아닌\n것 읽기", "static final Integer WAIT = [[Integer.valueOf(2)]];", "초기화한 뒤\n2", "good"), ("", "실패하는\n초기화", 'static final int N = [[Integer.parseInt("스무개")]];', "첫 번째와 그 뒤의\n오류 이름이 다름", "bad")],
      "", ("한 일", "실제 코드", "결과"), (100, 396, 150))

f = Fig("힙은 함께 쓰고, 스택은 스레드마다 따로예요", 250, "스레드 1과 2가 저마다 스택을 갖고, 힙의 객체와 메서드 영역의 클래스 정보는 함께 쓰는 그림")
f.panel(24, 60, 170, 166, "스레드 1", "main"); f.panel(526, 60, 170, 166, "스레드 2", "main"); f.panel(234, 60, 252, 166, "함께 쓰는 곳", "good")
for x in (40, 542): f.box(x, 100, 138, 44, "스택", sub="지역 변수", tone="main"); f.box(x, 160, 138, 44, "지금 명령의 위치", tone="rest", size=14)
f.box(254, 100, 212, 44, "힙", sub="모든 객체", tone="good"); f.box(254, 160, 212, 44, "메서드 영역", sub="클래스 정보", tone="good"); f.arrow(178, 122, 254, 122, tone="good"); f.arrow(542, 122, 466, 122, tone="good")
f.end(226); f.put("08_함께_쓰는_힙")

f = Fig("서로 가리키는 둘을 세기는 못 치워요", 240, "x와 y가 서로 가리킬 때 참조 세기는 수가 1이라 남기고, 추적하는 GC는 출발점에서 닿지 않아 치우는 비교")
for x, t, tone, r in ((24, "참조 세기", "bad", "남음"), (372, "추적 (GC)", "good", "치움")):
    f.panel(x, 60, 324, 158, t, tone); f.box(x + 24, 104, 100, 46, "x", sub="수 1" if tone == "bad" else "", tone="shared"); f.box(x + 200, 104, 100, 46, "y", sub="수 1" if tone == "bad" else "", tone="shared"); f.arrow(x + 124, 118, x + 200, 118, tone="shared"); f.arrow(x + 200, 136, x + 124, 136, tone="shared")
    f.text(x + 162, 192, "0이 안 됨: " + r if tone == "bad" else "출발점에서 안 닿음: " + r, 15, tone, True, "middle")
f.end(218); f.put("08_서로_가리키는_둘")

pairs("08_돌려준_뒤에_읽기", "돌려준 메모리를 다시 읽었어요 (실측)", "free로 돌려준 뒤 b->version을 읽자 AddressSanitizer가 heap-use-after-free를 알리는 결과",
      [("", "C에서 손으로\n관리", 'free(b);\nprintf("%d\\n", [[b->version]]);', "heap-use-\nafter-free", "bad")],
      "", ("한 일", "실제 코드", "검사 도구의 답"), (124, 364, 150))

# ---- 05 ----
f = Fig("같은 객체를 고치면 보이고, 내 변수만 바꾸면 안 보여요", 300, "change는 넘겨받은 참조가 가리키는 같은 객체를 고쳐 부른 쪽에 보이고, reassign은 자기 매개변수만 새 객체로 바꿔 부른 쪽은 그대로인 비교")
for i, (m, tone, r) in enumerate((("change(b17)", "good", "부른 쪽에 보임"), ("reassign(b17)", "bad", "부른 쪽은 그대로"))):
    x = 24 + i * 348; f.panel(x, 60, 324, 216, m, tone)
    f.box(x + 16, 98, 104, 40, "b17", tone="main", code=True); f.box(x + 16, 168, 104, 40, "b", tone="main", code=True); f.box(x + 196, 98, 112, 48, "Bike", sub="HELD, 8" if i == 0 else "AVAILABLE, 7", tone="good" if i == 0 else "rest", size=15); f.arrow(x + 120, 118, x + 196, 118)
    if i == 0: f.arrow(x + 120, 188, x + 196, 138, tone="good")
    else: f.box(x + 196, 168, 112, 48, "새 Bike", sub="HELD, 7", tone="bad", size=15); f.arrow(x + 120, 188, x + 196, 188, tone="bad")
    f.text(x + 162, 256, r, 15, tone, True, "middle")
f.end(276); f.put("08_넘긴_뒤_바뀌는_것")

f = Fig("읽기와 쓰기 사이에 남이 끼어들 틈이 있어요", 250, "aload_0 두 번, getfield로 7을 읽고, iconst_1과 iadd로 8을 만든 뒤 putfield로 힙에 쓰는 명령 여섯 개")
for i, (op, st, tone) in enumerate((("aload_0", "B17", "rest"), ("aload_0", "B17 B17", "rest"), ("getfield", "7 B17", "main"), ("iconst_1", "1 7 B17", "rest"), ("iadd", "8 B17", "rest"), ("putfield", "비어 있음", "good"))):
    x = 24 + i * 114; f.box(x, 80, 102, 40, op, tone=tone, code=True, size=14); f.text(x + 51, 144, st, 14, "rest", anchor="middle", code=st[0] in "B0123456789")
    if i: f.arrow(x - 12, 100, x, 100)
f.text(24, 72, "명령", 13, "rest"); f.line(354, 164, 594, 164, "bad", width=3); f.text(474, 190, "틈", 16, "bad", True, "middle"); f.text(303, 190, "읽기 (7)", 14, "main", True, "middle"); f.text(645, 190, "쓰기 (8)", 14, "good", True, "middle")
f.end(196); f.put("08_한_줄이_여섯_명령")

pairs("08_세_메서드의_결과", "객체를 넘겨도 복사되는 것은 참조예요 (실측)", "number와 reassign을 부른 뒤에는 AVAILABLE 7 그대로이고, change를 부른 뒤에만 HELD 8이 되는 결과",
      [("", "number", "number(int n)    { [[n]] = n + 1; }", "AVAILABLE, 7\n그대로", "rest"), ("", "reassign", 'reassign(Bike b) { [[b]] = new Bike(); … }', "AVAILABLE, 7\n그대로", "rest"), ("", "change", 'change(Bike b)   { [[b.status]] = "HELD"; … }', "HELD, 8\n바뀜", "good")],
      "", ("부른 것", "실제 코드", "b17의 상태"), (92, 424, 130))

f = Fig("출발점에서 닿으면 살아 있고, 안 닿으면 거둬요", 260, "지역 변수에서 승인 R1과 자전거 B17로, 정적 맵에서 캐시된 결과로 닿고, 서로만 가리키는 x와 y는 닿지 않는 그림")
f.box(24, 74, 130, 44, "지역 변수", tone="shared"); f.arrow(154, 96, 220, 96, tone="good"); f.box(220, 74, 120, 44, "승인 R1", tone="good"); f.arrow(340, 96, 406, 96, tone="good"); f.box(406, 74, 130, 44, "자전거 B17", tone="good")
f.box(24, 140, 130, 44, "정적 맵", tone="shared"); f.arrow(154, 162, 220, 162, tone="good"); f.box(220, 140, 150, 44, "캐시된 결과", tone="good")
f.box(406, 176, 100, 44, "x", tone="rest", dashed=True); f.box(576, 176, 100, 44, "y", tone="rest", dashed=True); f.arrow(506, 190, 576, 190, tone="rest"); f.arrow(576, 206, 506, 206, tone="rest"); f.text(541, 244, "안 닿음", 15, "bad", True, "middle"); f.text(89, 210, "출발점 (GC 루트)", 14, "shared", True, "middle")
f.end(248); f.put("08_닿으면_살아_있어요")

pairs("08_치워졌나", "안 쓰는 것과 닿지 않는 것은 달라요 (실측)", "지역 변수를 비우거나 서로만 가리키면 치워지고, 정적 맵에 넣고 잊으면 남으며, 맵에서 빼면 치워지는 결과",
      [("", "지역 변수를 비움", "kept = [[null]];", "치워짐", "good"), ("", "서로만 가리킴", "x.friend = y; y.friend = x;\n…\nx = y = [[null]];", "치워짐", "good"), ("", "맵에 넣고 잊음", 'CACHE.[[put]]("A/B17", new Bike());', "남음", "bad"), ("", "맵에서 뺌", 'CACHE.[[remove]]("A/B17");', "치워짐", "good")],
      "", ("한 일", "실제 코드", "결과"), (138, 380, 110))

# ---- 06 ----
f = Fig("같은 코드가 쓸수록 44배 빨라졌어요 (실측)", 270, "check 메서드 한 번에 걸린 시간이 첫 묶음 53.1ns에서 천 번째 묶음 1.2ns로 줄고, 해석만 하면 28.7ns인 막대")
f.bars(24, 64, [("1번째 묶음", 53.1, "bad", "53.1ns"), ("10번째", 16.0, "shared", "16.0ns"), ("100번째", 3.0, "good", "3.0ns"), ("1,000번째", 1.2, "good", "1.2ns"), ("해석만, 1,000번째", 28.7, "rest", "28.7ns")], 8, h=26, gap=12, label=150)
f.end(246); f.put("08_쓸수록_빨라지는_코드")

f = Fig("자주 불리면 기계어로, 가정이 깨지면 되돌아가요", 210, "바이트코드를 해석하다가 자주 불리면 가볍게 한 번, 더 자주 불리면 공들여 기계어로 바꾸고, 가정이 깨지면 해석으로 되돌아가는 그림")
f.box(24, 80, 160, 52, "해석", tone="rest"); f.arrow(184, 106, 280, 106, "자주", tone="shared"); f.box(280, 80, 160, 52, "가볍게 변환", sub="3단계", tone="shared"); f.arrow(440, 106, 536, 106, "더 자주", tone="good"); f.box(536, 80, 160, 52, "공들여 변환", sub="4단계", tone="good")
f.line(616, 132, 616, 166, "bad", True); f.line(616, 166, 104, 166, "bad", True); f.arrow(104, 166, 104, 132, tone="bad", dashed=True); f.text(360, 188, "가정이 깨짐", 14, "bad", True, "middle")
f.end(192); f.put("08_해석에서_기계어로")

f = Fig("가장 짧게 멈춘 ZGC가 가장 많이 만들지는 않아요 (실측)", 250, "가장 긴 멈춤이 Serial 407ms, G1 165ms, ZGC 0.4ms이고 그동안 만든 객체는 3,646만, 5,430만, 3,757만 개인 비교")
f.text(110, 78, "가장 긴 멈춤", 13, "rest"); f.text(420, 78, "만든 객체", 13, "rest")
for i, (n, p, o, tp, to) in enumerate((("Serial", 406.9, 3646, "bad", "rest"), ("G1", 165.28, 5430, "shared", "good"), ("ZGC", .41, 3757, "good", "rest"))):
    y = 90 + i * 44; f.text(24, y + 20, n, 15, "plain", True); f.bar(110, y, max(3, p * .5), 30, tp); f.text(120 + p * .5, y + 20, ("0.4ms" if p < 1 else f"{p:.0f}ms"), 14, tp, True); f.bar(420, y, o * .035, 30, to); f.text(430 + o * .035, y + 20, f"{o:,}만", 14, "plain", True)
f.end(222); f.put("08_세_GC의_멈춤과_양")

f = Fig("멈춤이 짧아도 빈자리를 기다리는 시간은 길 수 있어요 (실측)", 180, "ZGC에서 전체를 멈춘 가장 긴 시간 0.41ms와, 자리를 기다린 main 스레드의 138.4ms를 견준 막대")
f.bars(24, 66, [("모두 멈춤, 첫 실행", .41, "good", "0.4ms"), ("빈자리 기다림, 둘째 실행", 138.4, "bad", "138.4ms")], 3, h=32, gap=14, label=190)
f.end(144); f.put("08_자리를_기다린_스레드")

f = Fig("작은 컨테이너에서는 다른 GC로 돌아요 (실측)", 240, "JDK 25는 CPU 하나나 메모리 1GB면 Serial, CPU 2개와 2GB면 G1을 고르고, JDK 27은 모두 G1을 고르는 표")
f.table(24, 64, (270, 200, 200), [["컨테이너에 준 자원", "JDK 25", "JDK 27"], ["CPU 1개, 1GB", ("Serial", "shared"), ("G1", "good")], ["CPU 2개, 1GB", ("Serial", "shared"), ("G1", "good")], ["CPU 2개, 2GB", ("G1", "good"), ("G1", "good")]], h=38, size=15)
f.end(216); f.put("08_컨테이너마다_다른_GC")

f = Fig("글자를 하나 읽을 때마다 상태를 옮겨요", 230, "시작에서 대문자를 읽으면 글자 상태, 숫자를 읽으면 합격 상태로 가고 숫자가 더 와도 머물며, 그 밖의 글자는 실패로 가는 기계")
for i, (t, tone) in enumerate((("시작", "rest"), ("글자", "main"), ("합격", "good"))): f.box(40 + i * 240, 88, 130, 52, t, tone=tone)
f.arrow(170, 114, 280, 114, "대문자", tone="main"); f.arrow(410, 114, 520, 114, "숫자", tone="good"); f.line(650, 100, 684, 100, "good"); f.line(684, 100, 684, 130, "good"); f.arrow(684, 130, 650, 130, tone="good"); f.text(662, 88, "숫자", 14, "good")
f.box(280, 184, 130, 36, "실패", tone="bad"); f.arrow(345, 140, 345, 184, tone="bad"); f.arrow(120, 140, 280, 196, tone="bad"); f.arrow(570, 140, 410, 196, tone="bad"); f.text(120, 186, "그 밖의 글자", 14, "bad")
f.end(220); f.put("08_자전거_번호_기계")

f = Fig("여섯 글자 늘었는데 13배 느려졌어요 (실측)", 250, "정규식 (.*a){12}는 a가 20개, 24개, 26개일 때 53, 201, 706ms로 늘고, (a+)+는 26개에서도 4.5ms인 막대")
f.bars(24, 66, [("(.*a){12}, 20자", 53.3, "bad", "53ms"), ("(.*a){12}, 24자", 201.4, "bad", "201ms"), ("(.*a){12}, 26자", 705.6, "bad", "706ms"), ("(a+)+, 26자", 4.5, "good", "4.5ms")], .6, h=30, gap=12, label=150)
f.end(228); f.put("08_되돌아가는_정규식")

# ---- 07 10 ----
f = Fig("언어를 바꿔도 줄어드는 것은 계산뿐이에요", 180, "승인 요청 80ms 가운데 대부분은 DB를 기다리는 시간이고 계산은 2ms 남짓인 막대")
f.bar(24, 76, 640, 44, "rest"); f.text(330, 104, "DB를 기다림", 16, "plain", True, "middle"); f.bar(664, 76, 18, 44, "bad"); f.text(682, 146, "계산 2ms 남짓", 14, "bad", True, "end"); f.text(24, 146, "승인 한 건 80ms (예)", 14, "rest")
f.end(152); f.put("08_계산은_아주_조금")

f = Fig("GC를 해도 바닥이 계속 올라가면 누수예요 (실측)", 270, "GC 직후 사용량이 쌓기만 하면 28MB에서 63MB까지 올라 한도 64MB에 닿고, 2,000개만 남기면 3MB에 머무는 꺾은선")
vals = [28, 46, 46, 55, 56, 60, 62, 63, 63, 63]; Y = lambda v: 236 - v * 2.4
f.line(70, Y(64), 560, Y(64), "bad", True); f.text(572, Y(64) + 5, "한도 64MB", 14, "bad", True); f.line(70, 236, 560, 236, "rest")
for i in range(9): f.line(80 + i * 52, Y(vals[i]), 80 + (i + 1) * 52, Y(vals[i + 1]), "bad", width=3)
f.line(80, Y(3), 548, Y(3), "good", width=3); f.text(80, Y(28) + 22, "28MB", 14, "bad", True); f.text(360, Y(48), "쌓기만", 15, "bad", True); f.text(572, Y(3) + 2, "2,000개만: 3MB", 14, "good", True); f.text(24, 66, "GC 직후 사용량", 13, "rest")
f.end(244); f.put("08_올라가는_바닥")
