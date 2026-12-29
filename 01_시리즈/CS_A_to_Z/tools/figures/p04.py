"""04번 자료구조의 그림. 실행 결과는 labs/04의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs


def node(f, x, y, t, tone="main", r=22, size=14, dashed=False): f.box(x - r, y - 17, r * 2, 34, t, tone=tone, size=size, dashed=dashed)


# ---- 대표 그림 ----
f = Fig("질문이 다르면 놓는 방법도 달라요", 330, "번호로 찾을 때는 해시로 칸을 계산하고, 가까운 곳을 찾을 때는 지도를 칸으로 나눠 이웃 칸을 보는 비교")
f.panel(24, 60, 324, 214, "B17은 어디?", "main"); f.panel(372, 60, 324, 214, "가까운 대여소 5곳은?", "good")
f.box(44, 104, 80, 40, "B17", tone="main"); f.arrow(124, 124, 160, 124); f.text(168, 130, "계산하면 0번 칸", 15, "main", True)
for i in range(8): f.box(44 + i * 36, 180, 34, 40, {0: "B17", 6: "B15", 7: "B16"}.get(i, ""), tone="main" if i == 0 else "rest", size=13)
f.arrow(84, 144, 62, 180); f.text(44, 250, "칸의 순서에는 뜻이 없어요", 14, "rest")
for r in range(4):
    for c in range(6): f.bar(396 + c * 34, 98 + r * 34, 33, 33, "good" if 1 <= r <= 3 and 1 <= c <= 3 else "rest")
for x, y in ((452, 166), (470, 140), (486, 190), (440, 206), (512, 160), (414, 112), (570, 120), (580, 216)): f.bar(x, y, 7, 7, "shared" if 430 < x < 531 and y > 131 else "rest")
f.bar(474, 170, 11, 11, "bad"); f.text(612, 150, "내 칸과", 14, "good", True); f.text(612, 170, "옆 칸만", 14, "good", True); f.text(396, 256, "가까운 것끼리 모아 둬요", 14, "good")
f.end(274); f.put("04_질문이_다르면_놓는_방법도")

f = Fig("놓는 방법을 바꾸면 10만 번이 한두 번이 돼요", 260, "앞에서부터 하나씩 비교하면 최대 10만 번, 번호로 자리를 계산하면 한두 번에 B17을 찾는 비교")
f.text(24, 78, "아무렇게나 놓기", 15, "bad", True); f.text(24, 170, "번호로 자리를 정하기", 15, "good", True)
for i, t in enumerate(("B3", "B90", "B41", "B8", "…", "B17")): f.box(24 + i * 84, 90, 76, 38, t, tone="good" if t == "B17" else "rest"); f.arrow(100 + i * 84 - 84, 109, 24 + i * 84, 109, tone="bad") if i else None
f.text(540, 115, "최대 10만 번", 15, "bad", True)
for i in range(6): f.box(24 + i * 84, 182, 76, 38, "B17" if i == 0 else "", tone="good" if i == 0 else "rest")
f.text(540, 207, "한두 번", 15, "good", True)
f.end(220); f.put("04_하나씩_비교와_자리_계산")

# ---- 03 ----
f = Fig("배열은 계산해서 가고, 연결 리스트는 걸어가요", 280, "배열은 시작 주소에 번호 곱하기 4바이트를 더해 50,000번째로 바로 가고, 연결 리스트는 처음부터 하나씩 따라가는 비교")
f.text(24, 78, "배열", 15, "good", True); f.text(24, 192, "연결 리스트", 15, "bad", True)
for i, t in enumerate(("0", "1", "2", "…", "50,000")): f.box(130 + i * 88, 88, 86, 40, t, tone="good" if i == 4 else "rest", code=True)
f.line(150, 88, 150, 74, "good"); f.line(150, 74, 524, 74, "good"); f.arrow(524, 74, 524, 88, tone="good"); f.text(130, 152, "시작 주소 + 50,000 × 4바이트", 14, "good", True)
for i, (t, y) in enumerate((("B15", 200), ("B16", 226), ("B17", 196), ("…", 224), ("찾는 것", 200))): f.box(130 + i * 116, y, 76, 38, t, tone="good" if i == 4 else "rest"); f.arrow(130 + i * 116 - 40, [219, 219, 245, 215, 243][i], 130 + i * 116, y + 19, tone="bad") if i else None
f.end(268); f.put("04_계산하기와_걸어가기")

f = Fig("가운데에 넣으려면 뒤를 모두 밀어야 해요", 230, "B15, B16, B18, B19 배열의 가운데에 B17을 넣으려고 뒤의 두 칸을 한 칸씩 옮기는 그림")
for i, t in enumerate(("B15", "B16", "B18", "B19", "")): f.box(120 + i * 96, 76, 90, 40, t, tone="shared" if i in (2, 3) else "rest", dashed=not t)
for i, t in enumerate(("B15", "B16", "B17", "B18", "B19")): f.box(120 + i * 96, 160, 90, 40, t, tone="good" if i == 2 else "shared" if i > 2 else "rest")
for i in (2, 3): f.arrow(165 + i * 96, 116, 261 + i * 96, 160, tone="shared")
f.text(24, 101, "넣기 전", 14, "plain"); f.text(24, 185, "넣은 뒤", 14, "plain")
f.end(200); f.put("04_뒤를_모두_밀기")

f = Fig("자리를 알면 화살표 두 개만 바꿔요", 220, "연결 리스트에서 B15가 B16을, B16이 B17을 가리키게 하며 B16을 끼워 넣는 그림")
f.box(24, 80, 110, 44, "B15", tone="rest"); f.box(420, 80, 110, 44, "B17", tone="rest"); f.box(222, 150, 110, 44, "B16", sub="", tone="good")
f.arrow(134, 102, 420, 102, tone="bad", dashed=True); f.text(277, 92, "끊음", 14, "bad", True, "middle"); f.arrow(110, 124, 222, 166, tone="good"); f.arrow(332, 166, 440, 124, tone="good")
f.end(194); f.put("04_화살표_두_개만")

f = Fig("데이터를 옮기지 않고 '앞'만 옮겨요", 240, "용량 5인 원형 배열에서 앞이 3번이라 3, 4, 0번 순서로 읽고, 끝에 닿으면 처음으로 돌아가는 그림")
for i, t in enumerate(("R5", "", "", "R3", "R4")): f.box(110 + i * 100, 96, 94, 44, t, tone="main" if t else "rest", dashed=not t); f.text(157 + i * 100, 84, f"{i}번 칸", 13, "rest", anchor="middle")
f.arrow(457, 190, 457, 140, tone="bad"); f.text(468, 184, "앞", 15, "bad", True)
f.line(557, 140, 557, 206, "main"); f.line(557, 206, 157, 206, "main"); f.arrow(157, 206, 157, 140); f.text(300, 198, "끝에 닿으면 처음으로", 14, "main", anchor="middle")
f.end(208); f.put("04_앞만_옮기는_원형_배열")

# ---- 04 ----
f = Fig("자주 하는 질문부터 고르세요", 330, "똑같은 것 찾기는 해시 테이블, 범위와 순서는 트리, 가장 급한 것은 힙, 앞부분 찾기는 트라이, 이어짐은 그래프로 답하는 지도")
for i, (q, a, t) in enumerate((("B17은 어디?", "해시 테이블", "main"), ("9시부터 12시까지의 대여는?", "탐색 트리", "good"), ("가장 급한 정비는?", "힙", "shared"), ("'시청'으로 시작하는 곳은?", "트라이", "plan"), ("여기서 저기로 이어졌나?", "그래프, 유니온 파인드", "rest"))):
    y = 62 + i * 48; f.box(24, y, 330, 40, q, tone="plain", size=15); f.arrow(354, y + 20, 420, y + 20, tone=t); f.box(420, y, 276, 40, a, tone=t)
f.end(294); f.put("04_질문마다_다른_구조")

f = Fig("이름을 숫자로, 숫자를 칸 번호로", 290, "B15, B16, B17의 해시값을 8로 나눈 나머지로 6, 7, 0번 칸을 정하는 그림")
for i, (k, h, b) in enumerate((("B15", "64998", 6), ("B16", "64999", 7), ("B17", "65000", 0))):
    y = 66 + i * 44; f.box(24, y, 80, 36, k, tone="main"); f.arrow(104, y + 18, 190, y + 18); f.box(190, y, 100, 36, h, tone="plan", code=True); f.arrow(290, y + 18, 380, y + 18, tone="plan"); f.box(380, y, 120, 36, f"{b}번 칸", tone="good")
f.text(147, 58, "hashCode", 13, "rest", anchor="middle"); f.text(335, 58, "8로 나눈 나머지", 13, "rest", anchor="middle")
for i in range(8): f.box(24 + i * 84, 216, 82, 40, {0: "B17", 6: "B15", 7: "B16"}.get(i, ""), tone="good" if i in (0, 6, 7) else "rest"); f.text(65 + i * 84, 272, str(i), 13, "rest", anchor="middle")
f.end(276); f.put("04_이름에서_칸_번호까지")

f = Fig("비교 한 번에 절반을 버려요", 280, "10:20을 뿌리로 하는 탐색 트리에서 11:59를 찾으려고 오른쪽, 왼쪽으로 두 번 내려가는 길")
P = {"10:20": (360, 84), "09:00": (200, 154), "12:00": (520, 154), "08:55": (110, 224), "11:59": (440, 224)}
for a, b in (("10:20", "09:00"), ("10:20", "12:00"), ("09:00", "08:55"), ("12:00", "11:59")):
    hot = b in ("12:00", "11:59"); (f.arrow if hot else f.line)(P[a][0], P[a][1] + 17, P[b][0], P[b][1] - 17, tone="good" if hot else "rest")
for k, (x, y) in P.items(): node(f, x, y, k, "good" if k in ("10:20", "12:00", "11:59") else "rest", 38, 15)
f.text(456, 118, "10:20보다 뒤", 14, "good"); f.text(556, 200, "12:00보다 앞", 14, "good"); f.text(24, 128, "버림", 14, "rest", True)
f.end(241); f.put("04_반씩_버리는_길")

f = Fig("정렬된 순서로 넣으면 한 줄로 늘어져요 (2만 개, 실측)", 270, "1, 2, 3, 4를 차례로 넣어 한 줄이 된 트리의 높이는 20,000, 균형 트리의 높이는 15인 비교")
for i in range(4): node(f, 60 + i * 66, 84 + i * 42, str(i + 1), "bad"); f.line(82 + i * 66, 92 + i * 42, 104 + i * 66, 118 + i * 42, "bad") if i < 3 else None
f.text(180, 90, "높이 20,000", 18, "bad", True)
Q = ((540, 84), (470, 146), (610, 146), (430, 208), (506, 208), (574, 208), (650, 208))
for i, (x, y) in enumerate(Q):
    if i: f.line(Q[(i - 1) // 2][0], Q[(i - 1) // 2][1] + 17, x, y - 17, "good")
for i, (x, y) in enumerate(Q): node(f, x, y, "", "good")
f.text(590, 90, "높이 15", 18, "good", True)
f.end(228); f.put("04_늘어진_트리와_균형_트리")

f = Fig("맨 위만 가장 작아요. 형제끼리는 순서가 없어요", 290, "부모가 자식보다 작은 힙 트리와, 같은 내용을 담은 배열 1, 3, 8, 5의 자리 대응")
H = {0: ("1", 200, 84), 1: ("3", 120, 150), 2: ("8", 280, 150), 3: ("5", 76, 216)}
for a, b in ((0, 1), (0, 2), (1, 3)): f.line(H[a][1], H[a][2] + 17, H[b][1], H[b][2] - 17, "rest")
for i, (t, x, y) in H.items(): node(f, x, y, t, "good" if i == 0 else "main", size=16); f.text(x + 28, y + 5, f"{i}번", 13, "rest")
for i, t in enumerate("1385"): f.box(410 + i * 66, 100, 62, 46, t, tone="good" if i == 0 else "main", code=True, size=17); f.text(441 + i * 66, 92, f"{i}번", 13, "rest", anchor="middle")
f.text(410, 184, "i의 부모 = (i - 1) / 2", 15, "plain"); f.text(410, 210, "i의 자식 = 2i + 1, 2i + 2", 15, "plain")
f.end(234); f.put("04_맨_위만_정확한_힙")

f = Fig("앞부분이 같으면 길을 함께 써요", 290, "시, 청, 역과 앞, 민공원으로 갈라지는 트라이에서 시청까지 내려가면 시청역과 시청앞이 나오는 그림")
T = {"시": (320, 80), "청": (210, 146), "민": (450, 146), "역": (130, 212), "앞": (280, 212), "공원": (450, 212)}
for a, b in (("시", "청"), ("시", "민"), ("청", "역"), ("청", "앞"), ("민", "공원")): hot = a == "시" and b == "청" or a == "청"; f.arrow(T[a][0], T[a][1] + 17, T[b][0], T[b][1] - 17, tone="good" if hot else "rest")
for k, (x, y) in T.items(): node(f, x, y, k, "main" if k in "시청" else "good" if k in "역앞" else "rest", 34, 15)
f.text(24, 152, "'시청'까지", 14, "main", True); f.text(24, 250, "여기부터 아래가 후보: 시청역, 시청앞", 14, "good", True)
f.end(252); f.put("04_길을_함께_쓰는_트라이")

f = Fig("점마다 나가는 길만 적어 둬요", 270, "S에서 T로 9, S에서 A로 2, A에서 B로 2, B에서 T로 2인 그래프와 인접 리스트")
G = {"S": (60, 150), "A": (160, 220), "B": (280, 220), "T": (380, 150)}
for a, b, w, x, y in (("S", "T", "9", 220, 140), ("S", "A", "2", 96, 200), ("A", "B", "2", 220, 212), ("B", "T", "2", 346, 200)):
    (x1, y1), (x2, y2) = G[a], G[b]
    if a == "S" and b == "T": f.arrow(82, 150, 358, 150, tone="rest")
    elif a == "A": f.arrow(182, 220, 258, 220)
    elif a == "S": f.arrow(74, 167, 142, 203)
    else: f.arrow(298, 203, 364, 167)
    f.text(x, y, w, 15, "plain", True, "middle")
for k, (x, y) in G.items(): node(f, x, y, k, "main", size=16)
for i, (a, b) in enumerate((("S", ("T, 9", "A, 2")), ("A", ("B, 2",)), ("B", ("T, 2",)), ("T", ()))):
    y = 70 + i * 44; f.box(470, y, 44, 36, a, tone="main")
    for j, t in enumerate(b): f.arrow(514 + j * 90, y + 18, 536 + j * 90, y + 18, tone="rest"); f.box(536 + j * 90, y, 68, 36, t, tone="shared", size=14)
f.end(242); f.put("04_점마다_나가는_길")

f = Fig("대표가 같으면 같은 묶음이에요", 290, "0-1, 2-3을 잇고 1-3을 이으면 대표 0 아래에 모두 모여, 0-2를 이으려 할 때 이미 같은 묶음임을 아는 과정")
for x, t in ((24, "0-1, 2-3을 이음"), (258, "1-3을 이음"), (492, "0-2를 이으면?")): f.text(x, 76, t, 15, "plain", True)
for x, ns, ls in ((24, {"0": (30, 110), "1": (30, 190), "2": (130, 110), "3": (130, 190)}, (("1", "0"), ("3", "2"))), (258, {"0": (80, 110), "1": (30, 180), "2": (130, 180), "3": (130, 246)}, (("1", "0"), ("2", "0"), ("3", "2")))):
    for a, b in ls: f.arrow(x + ns[a][0], ns[a][1] - 17, x + ns[b][0], ns[b][1] + 17, tone="good")
    for k, (dx, y) in ns.items(): node(f, x + dx, y, k, "good" if (k in "02" if x == 24 else k == "0") else "main", size=16)
f.box(492, 100, 204, 62, "둘 다 대표가 0", sub="이미 이어져 있음", tone="shared"); f.arrow(594, 162, 594, 196, tone="bad"); f.box(492, 196, 204, 50, "이으면 고리가 생김", tone="bad", size=15)
f.end(264); f.put("04_대표가_같은_묶음")

# ---- 05 ----
f = Fig("꽉 찰 때만 크게 내고, 나머지는 하나만 내요", 290, "용량 4에서 시작한 동적 배열에 33개를 넣을 때, 5, 9, 17, 33번째에만 4, 8, 16, 32개를 옮기는 막대")
f.line(40, 236, 690, 236, "rest")
for i in range(1, 34):
    m = {5: 4, 9: 8, 17: 16, 33: 32}.get(i, 0); x = 44 + (i - 1) * 19.4; f.bar(x, 236 - 5 - m * 4.6, 13, 5 + m * 4.6, "bad" if m else "good")
    if m: f.text(x + 6, 236 - 14 - m * 4.6, f"{m}개 옮김", 13, "bad", True, "middle" if i < 33 else "end"); f.text(x + 6, 254, f"{i}번째", 13, "bad", anchor="middle" if i < 33 else "end")
f.end(258); f.put("04_이사하는_순간")

f = Fig("100만 개를 넣을 때 하나당 옮긴 횟수 (실측)", 220, "두 배씩 늘리면 하나당 약 1번, 1.5배씩이면 약 2번, 100칸씩이면 약 5,000번 옮기는 막대")
for i, (n, v, w, t) in enumerate((("2배씩", "약 1번", 3, "good"), ("1.5배씩", "약 2번", 6, "good"), ("100칸씩", "약 5,000번", 470, "bad"))): y = 66 + i * 44; f.text(24, y + 21, n, 15, "plain"); f.bar(110, y, w, 32, t); f.text(118 + w, y + 21, v, 15, t, True)
f.text(110, 206, "빨간 막대는 줄여 그렸어요", 13, "rest")
f.end(208); f.put("04_비율로_늘려야_하는_이유")

f = Fig("한 칸에 몰리면 해시 테이블이 목록이 돼요 (실측)", 290, "고른 해시는 가장 붐비는 칸이 3개, 비교 1.13번이고, 길이만 보는 해시는 1만 개가 한 칸에 몰려 비교 5,000번인 비교")
for x, t, tone, fill, a, b in ((24, "고른 해시", "good", (1, 2, 0, 1, 3, 1, 0, 1), "가장 붐비는 칸 3개", "찾을 때 비교 1.13번"), (372, "길이만 보는 해시", "bad", (0, 0, 5, 0, 0, 0, 0, 0), "한 칸에 1만 개", "찾을 때 비교 5,000번")):
    f.panel(x, 60, 324, 190, t, tone)
    for i, n in enumerate(fill):
        f.bar(x + 20 + i * 36, 96, 32, 8, "rest")
        for k in range(n): f.bar(x + 20 + i * 36, 108 + k * 17, 32, 14, tone)
    f.text(x + 20, 216, a, 15, tone, True); f.text(x + 20, 238, b, 15, tone, True)
f.end(250); f.put("04_고른_해시와_나쁜_해시")

f = Fig("가운데 값을 올리면 순서는 그대로, 높이만 낮아져요", 260, "3, 2, 1로 늘어진 트리에서 2를 위로 올리고, 2.5는 3의 왼쪽으로 옮기는 회전")
for (a, b) in (((150, 84), (100, 148)), ((100, 148), (50, 212)), ((100, 148), (160, 212))): f.line(a[0], a[1] + 17, b[0], b[1] - 17, "rest")
for t, x, y, tone in (("3", 150, 84, "main"), ("2", 100, 148, "good"), ("1", 50, 212, "main"), ("2.5", 160, 212, "shared")): node(f, x, y, t, tone, size=16, dashed=t == "2.5")
f.arrow(260, 148, 370, 148, "2를 올림", tone="good")
for (a, b) in (((520, 104), (450, 180)), ((520, 104), (600, 180)), ((600, 180), (550, 236))): f.line(a[0], a[1] + 17, b[0], b[1] - 17, "rest")
for t, x, y, tone in (("2", 520, 104, "good"), ("1", 450, 180, "main"), ("3", 600, 180, "main"), ("2.5", 550, 236, "shared")): node(f, x, y, t, tone, size=16, dashed=t == "2.5")
f.end(254); f.put("04_가운데_값을_올리기")

f = Fig("1을 넣으면 부모보다 큰 동안 위로 올라가요", 240, "배열 3, 5, 8의 끝에 1을 넣고, 부모 5와 바꾸고, 부모 3과 바꿔 1, 3, 8, 5가 되는 세 단계")
for k, (t, arr, hot, par) in enumerate((("끝에 놓기", "3581", 3, 1), ("부모 5와 바꿈", "3185", 1, 0), ("부모 3과 바꿈", "1385", 0, None))):
    x = 24 + k * 236; ps = [(x + 104, 100), (x + 54, 154), (x + 154, 154), (x + 24, 208)]
    f.text(x, 76, t, 15, "plain", True)
    for a, b in ((0, 1), (0, 2), (1, 3)): f.line(ps[a][0], ps[a][1] + 17, ps[b][0], ps[b][1] - 17, "bad" if (a, b) == (par, hot) else "rest")
    for i, c in enumerate(arr): node(f, *ps[i], c, "good" if i == hot else "main", 20, 16)
f.end(226); f.put("04_올라가는_1")

f = Fig("가장 먼 것을 위에 두고, 더 가까우면 바꿔요", 230, "가까운 다섯 곳을 담은 힙의 맨 위에 가장 먼 480m가 있고, 새 후보 300m가 더 가까워 자리를 바꾸는 그림")
f.box(24, 92, 170, 56, "새 후보 300m", tone="good"); f.arrow(194, 120, 290, 120, "더 가까움", tone="good")
f.panel(290, 60, 260, 142, "지금 뽑힌 5곳", "main"); f.box(306, 94, 228, 40, "맨 위: 480m", tone="bad")
for i, d in enumerate((350, 210, 150, 90)): f.box(306 + i * 58, 148, 54, 38, str(d), tone="main", code=True)
f.arrow(550, 114, 620, 114, tone="bad"); f.text(630, 119, "버림", 15, "bad", True)
f.end(202); f.put("04_크기_다섯인_힙")

# ---- 06 ----
f = Fig("넣을 때와 찾을 때 칸이 달라졌어요", 290, "A/B17로 넣은 뒤 지역을 B로 바꾸자 찾을 때 다른 칸을 뒤져 null이 나오는 그림")
f.box(24, 66, 170, 44, "넣을 때: A, B17", tone="main"); f.box(262, 66, 190, 44, 'key.region = "B";', tone="bad", code=True, size=14); f.box(520, 66, 176, 44, "찾을 때: B, B17", tone="bad"); f.arrow(194, 88, 262, 88, tone="bad"); f.arrow(452, 88, 520, 88, tone="bad")
for i in range(8): f.box(24 + i * 84, 180, 82, 46, "값" if i == 1 else "", tone="main" if i == 1 else "bad" if i == 6 else "rest")
f.arrow(109, 110, 145, 180); f.arrow(608, 110, 569, 180, tone="bad"); f.text(569, 250, "빈칸이라 null", 15, "bad", True, "middle"); f.text(149, 250, "여기 있는데", 15, "main", True, "middle")
f.end(254); f.put("04_달라진_칸")

pairs("04_조용히_못_찾는_실수", "오류도 없이 못 찾아요 (실측)", "equals만 고친 키, 넣은 뒤 바뀐 키, record 키로 찾은 결과의 비교",
      [("", "해시를 안 고침", "set.contains(new [[NoHashCode]](\"B17\"))", "false\nequals는 true", "bad"), ("", "넣은 뒤 바꿈", "[[key.region = \"B\";]] … map.get(key)", "null\n크기는 1 그대로", "bad"), ("", "record로 만듦", "bikes.contains(new [[BikeKey]](\"A\", \"B17\"))", "true", "good")],
      "", ("키를 만든 방법", "실제 코드", "결과"), (120, 384, 140))

f = Fig("칸 끝에 서면 가장 가까운 곳이 옆 칸에 있어요 (실측)", 310, "칸의 끝 299m 지점에서 내 칸의 대여소는 289m, 옆 칸의 대여소는 2m 떨어진 그림")
f.box(60, 66, 280, 190, "", tone="main"); f.box(340, 66, 280, 190, "", tone="rest"); f.text(76, 90, "내 칸", 15, "main", True); f.text(604, 90, "옆 칸", 15, "rest", True, "end")
f.bar(330, 156, 12, 12, "bad"); f.text(324, 148, "나", 15, "bad", True, "end"); f.bar(70, 156, 12, 12, "shared"); f.text(76, 190, "1번", 14, "shared", True); f.bar(352, 156, 12, 12, "good"); f.text(376, 168, "2번: 2m", 15, "good", True)
f.line(84, 162, 328, 162, "shared", True); f.text(200, 154, "289m", 14, "shared", True, "middle"); f.text(60, 282, "내 칸만 보면 200번 중 21번만 맞음", 15, "bad", True)
f.end(286); f.put("04_칸_끝에_선_사람")

pairs("04_다섯_줄만_읽기", "인덱스가 있으면 5만 행이 아니라 5행만 읽어요 (실측)", "PostgreSQL이 인덱스 없이는 5만 행을 모두 읽고 정렬하고, GiST 인덱스로는 5행만 읽은 실행 계획",
      [("", "인덱스 없이", "Sort Method: [[top-N heapsort]]  …\nSeq Scan on station (actual [[rows=50000.00]] loops=1)", "모두 읽고\n5개만 유지", "bad"), ("", "GiST 인덱스", "Index Scan using station_location_idx on station\n(actual [[rows=5.00]] loops=1)", "5행만 읽음\n답은 같음", "good")],
      "", ("방법", "실제 실행 계획", "한 일"), (104, 430, 112))

f = Fig("마디 하나에 많이 담으면 높이가 줄어요", 200, "키 1억 개를 이진 트리로 찾으면 약 27번, B+ 트리로 찾으면 3에서 4번 내려가는 막대")
f.bars(24, 66, [("이진 트리", 27, "bad", "약 27번"), ("B+ 트리", 4, "good", "3~4번")], 17, h=34, gap=14, label=110); f.text(24, 172, "키 1억 개에서 하나를 찾을 때 내려가는 횟수", 14, "rest")
f.end(176); f.put("04_높이를_줄이는_B플러스_트리")

# ---- 07 08 ----
f = Fig("같은 정수 하나가 4바이트에서 58바이트까지 (실측)", 320, "정수 하나당 int 배열 4.2, ArrayList 20.7, LinkedList 40.1, TreeMap 56.6, HashMap 57.7바이트인 막대")
f.bars(24, 66, [("int[]", 4.2, "good", "4.2바이트"), ("ArrayList", 20.7, "main", "20.7"), ("LinkedList", 40.1, "shared", "40.1"), ("TreeMap (키와 값)", 56.6, "bad", "56.6"), ("HashMap (키와 값)", 57.7, "bad", "57.7")], 7.6, h=30, gap=12, label=150)
f.end(266); f.put("04_정수_하나의_무게")

f = Fig("가장 빠른 방법은 틀린 방법이었어요 (실측)", 270, "대여소 5만 곳에서 전부 정렬, 크기 5인 힙, 격자와 힙, 내 칸만 보기의 거리 계산 횟수와 시간과 정답 수")
f.table(24, 66, (172, 180, 160, 160), [["방법", "거리 계산", "한 번에", "정답"], ["전부 정렬", "50,000번", ("12,259.3µs", "bad"), ("200/200", "good")], ["크기 5인 힙", "50,000번", ("855.8µs", "shared"), ("200/200", "good")], ["격자 + 힙", "44번", ("11.7µs", "good"), ("200/200", "good")], ["내 칸만 보기", "5번", ("3.2µs", "good"), ("21/200", "bad")]], h=38, size=15)
f.end(256); f.put("04_빠르고_틀린_답")
