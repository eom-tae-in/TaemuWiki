"""02번 컴퓨터 구조의 그림. 실행 결과는 labs/02의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 ----
f = Fig("count = count + 1은 한 줄이지만 일은 셋이에요", 300, "메모리의 7을 레지스터로 가져오고, 더해서 8로 만들고, 다시 메모리에 쓰는 세 가지 일과 걸리는 시간의 차이")
f.panel(24, 60, 250, 178, "CPU 안", "main"); f.box(48, 108, 202, 44, "레지스터 7 → 8", tone="main"); f.box(48, 176, 202, 44, "더하기", sub="1ns도 안 걸림", tone="good")
f.arrow(120, 152, 120, 176, tone="good"); f.arrow(178, 176, 178, 152, tone="good")
f.panel(500, 60, 196, 178, "메모리", "shared"); f.box(524, 122, 148, 64, "count", sub="7이었다가 8", tone="shared")
f.arrow(524, 134, 250, 134, tone="bad"); f.text(387, 122, "가져오기", 15, "bad", True, "middle"); f.arrow(250, 146, 524, 146, tone="bad"); f.text(387, 168, "다시 쓰기", 15, "bad", True, "middle")
f.text(387, 206, "멀면 50~100ns", 15, "bad", anchor="middle")
f.end(238); f.put("02_한_줄이_하는_세_가지_일")

# ---- 01 ----
f = Fig("할 일의 목록도 숫자로 바꿔 메모리에 넣었어요", 300, "톱니바퀴 기계는 일마다 기계를 새로 만들지만, 프로그램 내장 방식은 메모리의 명령만 바꾸면 되는 비교")
f.panel(24, 60, 300, 190, "일마다 새 기계", "bad")
for i, t in enumerate(("곱셈 기계", "나눗셈 기계", "다음 일은 또 새 기계")): f.box(48, 98 + i * 48, 252, 38, t, tone="bad" if i < 2 else "rest", dashed=i == 2)
f.panel(348, 60, 348, 190, "기계는 하나, 목록만 바꿈", "good"); f.box(366, 128, 96, 60, "CPU", tone="main")
f.box(520, 100, 158, 58, "명령", sub="더하기, 옮기기, …", tone="plan"); f.box(520, 172, 158, 58, "데이터", sub="7, B17, …", tone="shared"); f.arrow(520, 138, 462, 150, tone="plan"); f.arrow(462, 172, 520, 196, tone="shared")
f.text(599, 92, "메모리", 14, "rest", True, "middle")
f.end(250); f.put("02_목록만_바꾸는_기계")

# ---- 03 ----
f = Fig("계산은 CPU 안에서만, 나머지는 가져와야 해요", 300, "CPU 안의 레지스터와 연산 장치, 바깥의 메모리와 보조기억장치를 거리순으로 놓은 그림")
f.panel(24, 60, 290, 160, "CPU", "main"); f.box(42, 108, 122, 76, "레지스터", sub="지금 쓰는 값\n수십 칸", tone="main"); f.box(192, 108, 104, 76, "연산 장치", sub="더하기, 비교", tone="good"); f.arrow(164, 138, 192, 138); f.arrow(192, 156, 164, 156, tone="good")
f.box(370, 108, 142, 76, "메모리", sub="실행 중인 것\n수십 GB", tone="shared"); f.box(566, 108, 130, 76, "SSD", sub="파일, DB\n수백 GB", tone="plan")
f.arrow(314, 138, 370, 138, tone="shared"); f.arrow(370, 156, 314, 156, tone="shared"); f.arrow(512, 138, 566, 138, tone="plan"); f.arrow(566, 156, 512, 156, tone="plan")
f.text(268, 246, "전원이 꺼지면 사라짐", 14, "bad", True, "middle"); f.line(24, 230, 512, 230, "bad"); f.line(566, 230, 696, 230, "good"); f.text(631, 246, "남음", 14, "good", True, "middle")
f.end(248); f.put("02_CPU_안과_밖")

f = Fig("한 자리 덧셈은 게이트 두 개예요", 250, "a와 b를 XOR에 넣으면 합, AND에 넣으면 올림이 나오는 그림. 1과 1을 넣으면 합 0, 올림 1")
for y, n in ((78, "a = 1"), (158, "b = 1")): f.box(24, y, 100, 44, n, tone="main")
for y, g, o, t in ((78, "XOR", "합 0", "good"), (158, "AND", "올림 1", "shared")):
    f.box(270, y, 130, 44, g, tone=t); f.arrow(400, y + 22, 500, y + 22, tone=t); f.box(500, y, 130, 44, o, tone=t)
f.arrow(124, 94, 270, 94); f.arrow(124, 106, 270, 172); f.arrow(124, 172, 270, 108); f.arrow(124, 186, 270, 186)
f.end(202); f.put("02_게이트_두_개로_덧셈")

f = Fig("3 + 6, 올림이 왼쪽으로 번져요", 300, "0011과 0110을 자리마다 더해 올림이 왼쪽 자리로 전달되고 1001이 되는 세로 덧셈")
xs = [180, 300, 420, 540]
for i, (n, a, b, c, s) in enumerate((("8", 0, 0, 1, 1), ("4", 0, 1, 1, 0), ("2", 1, 1, 0, 0), ("1", 1, 0, 0, 1))):
    x = xs[i]; f.text(x + 38, 76, n + "의 자리", 13, "rest", anchor="middle")
    f.box(x, 86, 76, 32, str(c), tone="shared" if c else "rest", dashed=not c, code=True); f.box(x, 130, 76, 32, str(a), tone="main", code=True); f.box(x, 166, 76, 32, str(b), tone="main", code=True); f.box(x, 216, 76, 38, str(s), tone="good", code=True, size=17)
for i in (2, 1): f.arrow(xs[i], 176, xs[i - 1] + 76, 108, tone="shared")
for y, t in ((107, "온 올림"), (151, "3"), (187, "+ 6"), (240, "= 9")): f.text(60, y, t, 15, "plain", True)
f.line(60, 206, 616, 206, "rest")
f.end(254); f.put("02_올림이_번지는_덧셈")

pairs("02_같은_C_다른_명령", "C 한 줄이 CPU마다 다른 명령이 돼요", "count = count + 1을 arm64는 ldr, add, str 세 명령으로, x86-64는 incl 한 명령으로 바꾼 비교",
      [("", "arm64", "[[ldr]]     w9, [x8, :lo12:count]\nadd     w9, w9, [[#1]]\n[[str]]     w9, [x8, :lo12:count]", "명령 셋\n가져오기, 더하기, 쓰기", "main"), ("", "x86-64", "[[incl]]    count(%rip)", "명령 하나\n안에서는 역시 셋", "shared")],
      "", ("CPU의 종류", "컴파일러가 만든 명령", "일의 수"), (110, 340, 186))

# ---- 04 ----
f = Fig("가까운 것은 빠르고 작고, 먼 것은 느리고 커요", 330, "레지스터, L1, L2, L3, 메모리, SSD의 크기와 읽는 시간을 계단으로 놓은 그림")
for i, (n, size, t, tone) in enumerate((("레지스터", "수백 바이트", "1ns 미만", "good"), ("L1 캐시", "수십 KB", "약 1ns", "good"), ("L2 캐시", "수백 KB~수 MB", "수 ns", "main"), ("L3 캐시", "수십 MB", "십여~수십 ns", "main"), ("메모리", "수십 GB", "50~100ns", "shared"), ("SSD", "수백 GB", "수십~수백 µs", "bad"))):
    w = 150 + i * 60; y = 78 + i * 38; f.box(160 + (300 - i * 60) / 2, y, w, 32, n, tone=tone); f.text(24, y + 21, size, 14, "rest"); f.text(696, y + 21, t, 15, tone, True, "end")
f.text(24, 68, "크기", 13, "rest"); f.text(696, 68, "한 번 읽는 시간", 13, "rest", anchor="end")
f.end(300); f.put("02_메모리_계층")

f = Fig("CPU는 이 세 단계를 되풀이해요", 270, "프로그램 카운터가 가리키는 명령을 가져와 해석하고 실행한 뒤 다음 명령으로 가거나 분기하는 순환")
for i, (a, b, t) in enumerate((("가져오기", "PC가 가리키는 명령", "main"), ("해석하기", "무슨 명령인지", "plan"), ("실행하기", "더하고 읽고 씀", "good"))):
    f.box(24 + i * 240, 70, 192, 62, a, sub=b, tone=t)
    if i: f.arrow(216 + (i - 1) * 240, 101, 24 + i * 240, 101, tone="rest")
f.line(600, 132, 600, 168, "rest"); f.line(600, 168, 120, 168, "rest"); f.arrow(120, 168, 120, 132, tone="rest"); f.text(360, 160, "다음 명령으로: PC 100 → 104", 14, "rest", anchor="middle")
f.line(648, 132, 648, 214, "shared"); f.line(648, 214, 72, 214, "shared"); f.arrow(72, 214, 72, 132, tone="shared"); f.text(360, 206, "if, for, 메서드 호출이면 다른 주소로: PC 100 → 240", 14, "shared", True, "middle")
f.end(216); f.put("02_세_단계의_되풀이")

f = Fig("곧 또 쓰거나, 옆을 쓰니까 통해요", 270, "반복문에서 sum은 계속 다시 쓰이고 배열은 옆 칸으로 이어지는 두 가지 지역성")
f.panel(24, 60, 324, 160, "방금 쓴 것을 또 (시간)", "plan"); f.panel(372, 60, 324, 160, "방금 쓴 것의 옆을 (공간)", "main")
f.box(130, 104, 112, 44, "sum", tone="plan", code=True)
for i in range(4): f.box(48 + i * 72, 172, 58, 32, f"{i + 1}번째", tone="rest", size=13); f.arrow(77 + i * 72, 172, 150 + i * 22, 148, tone="plan")
for i in range(6): f.box(396 + i * 46, 118, 44, 44, str(i), tone="main" if i < 4 else "rest", code=True)
for i in range(3): f.arrow(418 + i * 46, 184, 460 + i * 46, 184)
f.text(534, 208, "배열을 차례로 읽기", 14, "main", anchor="middle")
f.end(220); f.put("02_두_가지_지역성")

f = Fig("하나를 읽으면 16칸이 함께 와요", 330, "int 배열을 차례로 읽으면 라인 하나로 16칸을 쓰고, 16칸씩 건너뛰면 라인마다 한 칸만 쓰고 버리는 비교")
for y, title, tone, used in ((66, "차례로 16번 읽기: 한 번만 가져옴", "good", lambda r, c: r == 0), (170, "16칸씩 건너뛰어 3번 읽기: 세 번 가져옴", "bad", lambda r, c: c == 0)):
    f.text(24, y + 8, title, 15, tone, True)
    for r in range(1 if tone == "good" else 3):
        for c in range(16): f.box(24 + c * 38, y + 20 + r * 36, 36, 28, str(r * 16 + c) if used(r, c) else "", tone=tone if used(r, c) else "rest", code=True, size=13)
        f.text(640, y + 40 + r * 36, "64바이트", 13, "rest")
f.end(290); f.put("02_열여섯_칸이_한_묶음")

f = Fig("넣을 자리를 몇 개 줄까요", 290, "주소 하나가 들어갈 자리가 하나, 여덟, 전부인 세 방식의 장단점")
for i, (n, k, a, b, t) in enumerate((("정해진 한 자리", 1, "찾기 쉬움", "겹치면 서로 쫓아냄", "bad"), ("정해진 8자리", 8, "8곳만 찾음", "겹쳐도 여유", "good"), ("아무 자리나", 16, "안 쫓겨남", "전부 뒤져야 함", "bad"))):
    x = 24 + i * 232; f.panel(x, 60, 208, 192, n, t)
    for c in range(16): f.box(x + 20 + c % 8 * 21, 104 + c // 8 * 26, 19, 24, "", tone=(t if t != "bad" else "shared") if c < k else "rest")
    f.text(x + 20, 190, a, 15, "good", True); f.text(x + 20, 222, b, 15, "good" if t == "good" else "bad", True)
f.end(252); f.put("02_넣을_자리의_수")

seq("02_쓰려면_혼자_가져야", "쓰기 전에 다른 코어의 복사본부터 없애요", "코어 0이 쓰기 전에 코어 1의 복사본을 버리게 하고, 코어 1은 다시 읽을 때 최신 값을 받는 순서", ["코어 0의 캐시", "코어 1의 캐시"],
    [(None, None, "둘 다 count=7이 든 라인을 갖고 있음"), ("코어 0의 캐시", "코어 1의 캐시", "쓸 거예요. 버려 주세요", "bad"), ("코어 1의 캐시", "코어 0의 캐시", "버렸어요", "rest", "답"), ("코어 0의 캐시", "코어 0의 캐시", "혼자 가짐. 8로 바꿈", "good"),
     ("코어 1의 캐시", "코어 0의 캐시", "count를 읽고 싶어요"), ("코어 0의 캐시", "코어 1의 캐시", "최신 라인, 8", "good", "답")], "", step=38)

# ---- 05 ----
f = Fig("두 번 올렸는데 하나만 올랐어요", 320, "두 코어가 모두 7을 읽고 각자 8을 만든 뒤 차례로 8을 써서 결과가 9가 아니라 8이 되는 시간표")
for y, n in ((74, "코어 0"), (134, "코어 1")): f.text(24, y + 26, n, 15, "plain", True)
for y, x, t, tone, w in ((74, 110, "7 가져오기", "main", 130), (74, 244, "+1 = 8", "main", 100), (74, 560, "8 쓰기", "bad", 110), (134, 250, "7 가져오기", "shared", 130), (134, 384, "+1 = 8", "shared", 84), (134, 472, "8 쓰기", "bad", 84)): f.box(x, y, w, 42, t, tone=tone, size=14)
f.text(24, 226, "count", 15, "plain", True); f.box(110, 200, 446, 42, "7", tone="rest"); f.box(560, 200, 136, 42, "8 (9가 아님)", tone="bad")
f.end(242); f.put("02_사라진_증가")

f = Fig("같은 count가 세 곳에서 다른 값이에요", 330, "ldr, add, str을 거치며 레지스터, L1 캐시, 메모리의 count 값이 단계마다 바뀌는 표")
f.table(24, 64, (186, 146, 146, 194), [["한 일", "레지스터 w9", "L1 캐시", "메모리"], ["시작", "모름", "없음", "7"], ["가져오기 (ldr)", ("7", "main"), ("7", "main"), "7"], ["더하기 (add)", ("8", "good"), ("7", "bad"), ("7", "bad")], ["쓰기 (str)", "8", ("8", "good"), ("7", "bad")], ["나중에 내려보냄", "", "비워짐", ("8", "good")]], h=38, size=15)
f.end(292); f.put("02_값이_머무는_세_곳")

f = Fig("같은 32칸, 순서만 달라도 미스는 2번과 32번", 300, "라인을 하나만 담는 캐시에서 차례로 읽으면 2번, 번갈아 읽으면 매번 미스가 나는 그림. 빨간 칸이 미스")
for y, t, order in ((66, "차례대로: 미스 2번", list(range(16))), (166, "16칸씩 번갈아: 미스 32번", [0, 16, 1, 17, 2, 18, 3, 19, 4, 20, 5, 21, 6, 22, 7, 23])):
    f.text(24, y + 8, t, 15, "good" if y < 100 else "bad", True)
    for i, v in enumerate(order):
        miss = y > 100 or v == 0; f.box(24 + i * 38, y + 20, 36, 34, str(v), tone="bad" if miss else "good", code=True, size=14)
    f.text(642, y + 42, "…", 16, "rest")
    if y < 100: f.text(24, y + 76, "16번에서 한 번 더 미스", 14, "rest")
f.bar(24, 240, 16, 14, "bad"); f.text(46, 252, "라인을 새로 가져옴", 13, "bad"); f.bar(196, 240, 16, 14, "good"); f.text(218, 252, "이미 있음", 13, "good")
f.end(254); f.put("02_미스_두_번과_서른두_번")

f = Fig("장치가 나르는 동안 CPU는 다른 스레드를 돌려요", 310, "CPU가 읽기를 부탁한 뒤 다른 스레드를 실행하고, 장치가 메모리로 직접 옮긴 뒤 인터럽트로 알리는 시간표")
f.text(24, 100, "CPU", 15, "plain", True); f.text(24, 180, "장치", 15, "plain", True)
f.bar(110, 74, 70, 42, "main", "부탁"); f.bar(184, 74, 330, 42, "good", "다른 스레드 실행"); f.bar(518, 74, 70, 42, "main", "깨우기"); f.bar(592, 74, 104, 42, "good", "이어서 실행")
f.bar(184, 154, 330, 42, "shared", "데이터를 메모리로 직접 옮김 (DMA)")
f.arrow(180, 116, 188, 154); f.arrow(510, 154, 522, 116, tone="bad"); f.text(530, 146, "인터럽트", 14, "bad", True)
f.end(200); f.put("02_기다리는_동안_다른_일")

# ---- 06 ----
f = Fig("기다리지 않으려고 세 가지를 해요. 값도 치러요", 310, "겹치기, 미리 가 보기, 모아 두기의 세 가지 방법과 저마다의 부작용")
for i, (n, how, cost, t) in enumerate((("겹치기", "앞 명령이 끝나기 전에\n다음 명령 시작", "앞 결과가 필요하면\n부딪힘", "main"), ("미리 가 보기", "if의 답을 찍고\n먼저 실행", "틀리면 버리고\n다시 시작", "plan"), ("모아 두기", "쓸 값을 줄에 세우고\n다음 일", "다른 코어에는\n순서가 달라 보임", "shared"))):
    x = 24 + i * 232; f.box(x, 66, 208, 86, n, sub=how, tone=t); f.arrow(x + 104, 152, x + 104, 182, tone="bad"); f.box(x, 182, 208, 66, cost.split("\n")[0], sub=cost.split("\n")[1], tone="bad")
f.end(248); f.put("02_기다리지_않는_세_방법")

f = Fig("겹치면 같은 시간에 더 많이 끝나요", 340, "바구니 셋의 세탁, 건조, 다림질을 하나씩 하면 9칸, 겹치면 5칸이 걸리는 비교")
C = (("세탁", "main"), ("건조", "shared"), ("다림질", "good"))
for top, title, start, tone in ((66, "하나씩 끝까지: 9칸", lambda k: k * 3, "bad"), (200, "겹쳐서: 5칸", lambda k: k, "good")):
    f.text(24, top + 6, title, 15, tone, True)
    for k in range(3):
        f.text(24, top + 36 + k * 32, f"바구니 {k + 1}", 14, "plain")
        for j, (n, t) in enumerate(C): f.bar(110 + (start(k) + j) * 64, top + 18 + k * 32, 62, 26, t, n)
f.end(310); f.put("02_겹쳐서_일하기")

f = Fig("맞히면 이득, 틀리면 버리고 다시", 270, "if의 답을 예측해 미리 실행하고, 맞으면 그대로 쓰고 틀리면 버리는 흐름")
f.box(24, 120, 120, 50, "if를 만남", tone="main"); f.arrow(144, 145, 190, 145); f.box(190, 120, 170, 50, "답을 찍고 미리 실행", tone="plan", size=15)
f.line(360, 145, 392, 145, "plan"); f.line(392, 95, 392, 195, "plan"); f.arrow(392, 95, 430, 95, tone="good"); f.arrow(392, 195, 430, 195, tone="bad")
f.box(430, 66, 266, 58, "맞음: 그대로 이어 감", sub="기다린 시간 0", tone="good"); f.box(430, 166, 266, 58, "틀림: 버리고 다시", sub="십여~수십 클럭 손해", tone="bad")
f.end(224); f.put("02_찍고_먼저_가기")

f = Fig("다른 칸을 쓰는데도 라인 하나를 빼앗아요", 330, "변수 a와 b가 같은 캐시 라인에 있으면 두 코어가 라인을 주고받고, 떨어져 있으면 각자 갖는 비교")
for y, title, tone, cells in ((66, "같은 라인: 쓸 때마다 주고받음", "bad", [(200, "a", "b")]), (194, "떨어진 라인: 각자 가짐", "good", [(48, "a", ""), (380, "b", "")])):
    f.text(24, y + 8, title, 15, tone, True)
    for x, p, q in cells:
        f.box(x, y + 22, 300, 40, "", tone=tone); f.box(x + 6, y + 27, 60, 30, p, tone="main" if p == "a" else "shared", code=True)
        if q: f.box(x + 70, y + 27, 60, 30, q, tone="shared", code=True)
f.arrow(120, 156, 216, 130, tone="main"); f.arrow(420, 156, 300, 130, tone="shared"); f.text(24, 162, "코어 0이 a에", 14, "main", True); f.text(428, 162, "코어 1이 b에", 14, "shared", True)
f.text(48, 280, "코어 0이 a에", 14, "main", True); f.text(380, 280, "코어 1이 b에", 14, "shared", True)
f.end(284); f.put("02_라인_하나를_빼앗기")

f = Fig("둘 다 썼는데 둘 다 0을 읽을 수 있어요", 300, "코어 0의 x=1과 코어 1의 y=1이 스토어 버퍼에 머무는 동안 각자 상대 변수를 읽어 0을 얻는 그림")
for x, c, w, r, t in ((24, "코어 0", "x = 1;", "r1 = y;", "main"), (476, "코어 1", "y = 1;", "r2 = x;", "shared")):
    f.panel(x, 60, 220, 186, c, t); f.box(x + 16, 98, 188, 60, w, sub="아직 대기 줄에 있음", tone=t, code=True, dashed=True); f.box(x + 16, 174, 188, 56, r, sub="0을 읽음", tone="bad", code=True)
f.box(284, 116, 152, 84, "메모리", sub="x = 0\ny = 0", tone="rest"); f.arrow(284, 186, 228, 200, tone="bad"); f.arrow(436, 186, 492, 200, tone="bad")
f.end(246); f.put("02_둘_다_0을_읽는_순간")

f = Fig("SSD는 덮어쓰지 못해서 새 자리에 써요", 250, "HDD는 제자리에 덮어쓰고 SSD는 새 칸에 쓰고 옛 칸은 나중에 블록째 지우는 비교")
for x, t, tone in ((24, "HDD", "main"), (372, "SSD", "plan")): f.panel(x, 60, 324, 146, t, tone)
for i in range(4): f.box(44 + i * 72, 104, 66, 44, "새 값" if i == 1 else "", tone="good" if i == 1 else "rest", size=14); f.box(392 + i * 72, 104, 66, 44, {1: "옛 값", 3: "새 값"}.get(i, ""), tone={1: "bad", 3: "good"}.get(i, "rest"), dashed=i == 1, size=14)
f.text(44, 182, "제자리에 덮어씀", 15, "main", True); f.text(392, 182, "옛 칸은 나중에 블록째 지움", 15, "plan", True); f.arrow(530, 96, 638, 96, tone="plan")
f.end(206); f.put("02_새_자리에_쓰는_SSD")

# ---- 07 ----
f = Fig("평균에 필요한 것은 잔량뿐이에요", 310, "객체 배열은 참조를 따라 흩어진 객체를 찾아가고, 값 배열은 잔량이 빈틈없이 이어진 비교")
f.panel(24, 60, 324, 206, "객체 배열 Bike[]", "shared"); f.panel(372, 60, 324, 206, "값 배열 int[] battery", "good")
for i in range(3):
    f.box(48 + i * 46, 104, 44, 34, "→", tone="shared", code=True); f.box(46 + i * 100, 176 + (i % 2) * 34, 90, 46, "객체", sub="잔량 …", tone="rest", size=14); f.arrow(70 + i * 46, 138, 90 + i * 100, 176 + (i % 2) * 34, tone="shared")
for i, v in enumerate((80, 64, 91, 33, 57, 72)): f.box(392 + i * 46, 120, 44, 40, str(v), tone="good", code=True)
f.text(392, 198, "한 번에 16대가 옴", 15, "good", True)
f.end(266); f.put("02_객체_배열과_값_배열")

# ---- 08 ----
f = Fig("작은 배열은 똑같고, 큰 배열은 순서대로 갈려요 (실측)", 400, "16KiB 배열은 네 순서 모두 0.24ns, 64MiB 배열은 1.29, 5.17, 12.22, 9.58ns인 막대")
for y, t, v in ((64, "16KiB 배열: 캐시에 다 들어감", (0.24, 0.24, 0.24, 0.24)), (222, "64MiB 배열: 캐시보다 큼", (1.29, 5.17, 12.22, 9.58))):
    f.text(24, y + 8, t, 15, "good" if y < 100 else "bad", True); f.bars(24, y + 20, [(n, a, "good" if a < 2 else "bad" if a > 9 else "shared", f"{a:.2f}ns") for n, a in zip(("차례대로", "64바이트씩", "4KiB씩", "무작위"), v)], 36, h=24, gap=8, label=110)
f.end(366); f.put("02_순서만_바꾼_결과")

pairs("02_이웃한_칸의_대가", "칸만 멀리 떼어도 빨라졌어요. 3회는 빼고요 (실측)", "이웃한 칸과 떨어진 칸을 두 스레드가 올린 세 번의 측정 결과",
      [("", "1회", "1회  이웃한 칸(8바이트 옆)   [[1077ms]]   …    119ms", "9배 느림", "bad"), ("", "2회", "2회  이웃한 칸(8바이트 옆)    [[871ms]]   …    122ms", "7배 느림", "bad"), ("", "3회", "3회  이웃한 칸(8바이트 옆)    [[115ms]]   …    118ms", "차이 없음", "rest")],
      "", ("", "실제 출력 (오른쪽 끝은 떨어진 칸)", "이웃한 칸이"), (70, 440, 126))

f = Fig("같은 값인데 정렬만 해도 7배 넘게 빨라요 (실측)", 230, "섞인 순서는 원소 하나에 4.34ns, 정렬된 순서는 0.58ns인 막대와 비교하는 코드")
f.bars(24, 66, [("섞인 순서", 4.34, "bad", "4.34ns"), ("정렬된 순서", 0.58, "good", "0.58ns")], 100, h=32, gap=14, label=110)
f.box(24, 166, 672, 40, "if (v >= 128) s += expensive(v); else s ^= v;", tone="plain", code=True, size=14, bold=False)
f.end(206); f.put("02_예측하기_쉬운_순서")

# ---- 10 ----
f = Fig("흔한 원인부터 하나씩 지워요", 300, "요청 하나당 호출 수, GC 시간, 명령당 클럭을 차례로 확인해 원인을 좁히는 흐름")
for i, (q, a, t) in enumerate((("호출 수가 늘었나?", "일을 더 많이 함", "main"), ("GC가 늘었나?", "객체를 많이 만듦", "shared"), ("명령 하나가 느려졌나?", "메모리가 멀어짐", "plan"))):
    y = 66 + i * 66; f.box(24, y, 260, 46, q, tone=t); f.arrow(284, y + 23, 360, y + 23, "예", tone=t); f.box(360, y, 230, 46, a, tone=t)
    if i < 2: f.arrow(154, y + 46, 154, y + 66, tone="rest"); f.text(166, y + 61, "아니요", 13, "rest")
f.end(244); f.put("02_원인을_좁히는_순서")
