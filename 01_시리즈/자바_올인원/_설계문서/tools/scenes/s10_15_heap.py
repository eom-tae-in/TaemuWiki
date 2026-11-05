"""10-15 PriorityQueue — 배열로 만든 완전 이진 트리(최소 힙), offer의 siftUp, poll의 siftDown, 배열 순서 ≠ 정렬 순서"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "PriorityQueue의 속", "배열 하나로 만든 최소 힙",
         "PriorityQueue는 배열 하나를 완전 이진 트리로 봐요. i번 칸의 부모는 (i−1)/2번, 자식은 2i+1번과 2i+2번이에요. "
         "규칙은 '부모가 자식보다 작거나 같다' 하나뿐이라 맨 위(0번 칸)가 언제나 가장 작아요. offer는 새 원소를 배열 맨 끝에 두고 "
         "부모보다 작은 동안 위로 올려요(siftUp). poll은 맨 위를 꺼내고 맨 끝 원소를 루트로 옮긴 뒤, 두 자식 중 작은 쪽보다 큰 동안 "
         "아래로 내려요(siftDown). 둘 다 트리 높이만큼만 움직여 O(log n)이에요. 형제끼리는 순서가 없어서 배열 순서는 정렬 순서가 아니에요.",
         scenes=[(3.0, "① 힙 = 배열로 만든 완전 이진 트리, 부모 ≤ 자식"),
                 (2.6, "② offer(0) — 일단 배열 맨 끝(6번 칸)에"),
                 (2.8, "③ siftUp — 부모 2보다 작으니 자리를 바꿔요"),
                 (3.0, "④ 부모 1보다도 작아 루트까지 — 비교 2번, O(log n)"),
                 (3.0, "⑤ poll() — 루트 0을 꺼내고 맨 끝 원소 2를 루트로"),
                 (3.2, "⑥ siftDown — 작은 자식 1과 바꾸고, 자식 5보다 작아 멈춤"),
                 (3.2, "⑦ 배열 순서 [1, 3, 2, 7, 4, 5] ≠ 꺼내는 순서 1 2 3 4 5 7"),
                 (3.6, "⑧ 맨 위만 보장하는 부분 정렬 — 그래서 빠르다")])

POS = {0: (400, 132), 1: (250, 192), 2: (550, 192), 3: (175, 252), 4: (325, 252), 5: (475, 252), 6: (625, 252)}
R = 21
COL = {"n": "orange", "y": "yellow", "g": "green", "r": "red"}


def tree(vals, marks=None, ghost=()):
    """vals: 칸 번호 → 값(없으면 빈 자리). marks: 칸 번호 → 'y'·'g'·'r'"""
    marks = marks or {}
    out = ""
    for i in range(1, 7):
        p = (i - 1) // 2
        if i in vals or i in ghost:
            (x1, y1), (x2, y2) = POS[p], POS[i]
            out += f'<line x1="{x1}" y1="{y1 + R}" x2="{x2}" y2="{y2 - R}" stroke="#B8B2A6" stroke-width="1.6"/>'
    for i, (x, y) in POS.items():
        if i in vals:
            line, fill = C[COL[marks.get(i, "n")]]
            out += f'<circle cx="{x}" cy="{y}" r="{R}" fill="{fill}" stroke="{line}" stroke-width="{2 if i in marks else 1.5}"/>'
            out += a.text(x, y + 5.5, str(vals[i]), size=16, mono=True, weight="700", anchor="middle")
            out += a.text(x + R + 4, y - R + 6, f"[{i}]", size=10, mono=True, color=MUTED)
        elif i in ghost:
            out += f'<circle cx="{x}" cy="{y}" r="{R}" fill="#FFFFFF" stroke="#D6D2C8" stroke-width="1.2" stroke-dasharray="3 3"/>'
    return out


CW, GAP, X0, AY = 52, 4, 40, 292


def array(vals, marks=None, n=7):
    marks = marks or {}
    out = ""
    for i in range(n):
        x = X0 + i * (CW + GAP)
        if i in vals:
            line, fill = C[COL[marks.get(i, "n")]]
            out += a.rect(x, AY, CW, 32, fill, line, rx=5, sw=1.8 if i in marks else 1.2)
            out += a.text(x + CW / 2, AY + 21, str(vals[i]), size=14, mono=True, weight="700", anchor="middle")
        else:
            out += a.rect(x, AY, CW, 32, "#FFFFFF", "#D6D2C8", rx=5, sw=1, dash="3 3")
        out += a.text(x + CW / 2, AY - 5, str(i), size=9.5, mono=True, anchor="middle", color=MUTED)
    out += a.text(460, AY + 12, "i의 부모 = (i − 1) / 2", size=12.5, mono=True, weight="700", color=SUB)
    out += a.text(460, AY + 31, "i의 자식 = 2i + 1, 2i + 2", size=12.5, mono=True, weight="700", color=SUB)
    return out


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 340, 752, 128, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 368 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


def swap_arc(i, j, color="yellow"):
    (x1, y1), (x2, y2) = POS[i], POS[j]
    mx = (x1 + x2) / 2 + (30 if x2 > x1 else -30)
    return a.path_arrow(f"M {x1 + (R if x2 > x1 else -R)} {y1} Q {mx} {(y1 + y2) / 2 - 6} {x2 + (-R if x2 > x1 else R) * 0.6} {y2 - R * 0.8}", color=color, sw=1.6, dash="5 4")


def label(x, y, s, color="gray", anchor="middle"):
    return a.text(x, y, s, size=12, weight="700", anchor=anchor, color=C[color][0] if color != "gray" else SUB)


BASE = {0: 1, 1: 3, 2: 2, 3: 7, 4: 4, 5: 5}

# ①
a.add(tree(BASE, ghost=(6,)) + array(BASE), show=[1])
a.add(note(["배열 [1, 3, 2, 7, 4, 5]를 위→아래, 왼쪽→오른쪽으로 채운 트리예요", "규칙은 하나: 부모 ≤ 자식. 형제(3과 2)끼리는 순서가 없어요.",
            "그래서 맨 위(0번 칸)가 언제나 가장 작아요 → peek()은 O(1).", "포인터 없이 칸 번호 계산만으로 부모·자식을 찾아요."]), show=[1])

# ② offer(0) append
S2 = dict(BASE); S2[6] = 0
a.add(tree(S2, {6: "y"}) + array(S2, {6: "y"}), show=[2])
a.add(label(POS[6][0] + 70, POS[6][1] + 5, "새 원소", "yellow", "start"), show=[2])
a.add(note(["새 원소는 배열 맨 끝(6번 칸) — 트리의 다음 빈자리예요", "부모는 (6 − 1) / 2 = 2번 칸의 2. 0 < 2라서 규칙 위반이에요.",
            "배열 끝에 붙이는 건 O(1). 이제 규칙을 되살리러 위로 올라가요."]), show=[2])

# ③ swap with parent 2
S3 = dict(BASE); S3[2] = 0; S3[6] = 2
a.add(tree(S3, {2: "y"}) + swap_arc(6, 2) + array(S3, {2: "y", 6: "n"}), show=[3])
a.add(note(["siftUp 한 걸음: 부모와 자리를 바꿔요", "0은 2번 칸으로, 2는 6번 칸으로 내려갔어요.",
            "이제 부모는 (2 − 1) / 2 = 0번 칸의 1. 0 < 1이라 한 번 더 올라가요."], "yellow"), show=[3])

# ④ to root
S4 = {0: 0, 1: 3, 2: 1, 3: 7, 4: 4, 5: 5, 6: 2}
a.add(tree(S4, {0: "g"}) + swap_arc(2, 0, "green") + array(S4, {0: "g"}), show=[4])
a.add(note(["루트에 닿거나 부모보다 크거나 같으면 멈춰요", "비교는 2번 = 올라간 층수. 많아야 트리 높이(log₂ n)만큼 → offer는 O(log n).",
            "실습 ③과 같아요: offer(0) 후 queue = [0, 3, 1, 7, 4, 5, 2]",
            "무작위 데이터라면 대개 한두 층에서 멈춰서 평균 비교는 2번 남짓이에요(실습 ⑧)."], "green"), show=[4])

# ⑤ poll: remove root, move last to root
S5 = {0: 2, 1: 3, 2: 1, 3: 7, 4: 4, 5: 5}
a.add(tree(S5, {0: "y"}, ghost=(6,)) + array(S5, {0: "y"}), show=[5])
a.add(f'<circle cx="{POS[0][0] + 150}" cy="{POS[0][1] - 4}" r="{R}" fill="{C["red"][1]}" stroke="{C["red"][0]}" stroke-width="1.6" stroke-dasharray="4 3"/>'
      + a.text(POS[0][0] + 150, POS[0][1] + 1.5, "0", size=16, mono=True, weight="700", anchor="middle", color=MUTED)
      + label(POS[0][0] + 180, POS[0][1], "poll()이 돌려줌", "red", "start")
      + a.path_arrow(f"M {POS[6][0] + 10} {POS[6][1] - R} C {POS[6][0] + 70} {POS[6][1] - 120}, {POS[0][0] + 90} {POS[0][1] + 30}, {POS[0][0] + R + 2} {POS[0][1] + 8}", color="yellow", sw=1.5, dash="5 4"), show=[5])
a.add(note(["맨 위(0)를 꺼내고, 빈 루트에 맨 끝 원소(2)를 옮겨요", "배열 끝 칸을 비우는 건 O(1)이라 '맨 끝'을 데려와요. 트리 모양은 그대로 완전해요.",
            "이제 2가 자식들(3, 1)보다 커서 규칙 위반 → 아래로 내려가야 해요."], "yellow"), show=[5])

# ⑥ siftDown
S6 = {0: 1, 1: 3, 2: 2, 3: 7, 4: 4, 5: 5}
a.add(tree(S6, {0: "g", 2: "y"}, ghost=(6,)) + swap_arc(0, 2, "yellow") + array(S6, {0: "g", 2: "y"}), show=[6])
a.add(label(POS[5][0] - 30, POS[5][1] + 5, "2 < 5 → 멈춤", "green", "end"), show=[6])
a.add(note(["siftDown: 두 자식 중 작은 쪽과 비교해 더 크면 자리를 바꿔요", "2의 자식은 3과 1 → 작은 1과 바꿈. 새 자리의 자식은 5뿐, 2 < 5라 멈춰요.",
            "한 층에 비교 2번(자식끼리 + 나와 작은 자식) × 높이 → poll은 O(log n).", "결과 [1, 3, 2, 7, 4, 5] — 실습 ③의 poll() 후와 같아요."], "green"), show=[6])

# ⑦ not sorted
a.add(tree(BASE, {1: "y", 2: "y"}, ghost=(6,)) + array(BASE, {1: "y", 2: "y"}), show=[7])
a.add(label(400, 197, "형제끼리는 순서 없음 (3이 2보다 앞)", "yellow"), show=[7])
a.add(note(["toString·for-each·스트림은 배열 순서: [1, 3, 2, 7, 4, 5]", "정렬된 순서가 필요하면 poll()을 반복해야 해요: 1, 2, 3, 4, 5, 7",
            "보장은 '맨 위가 가장 작다' 하나뿐인 부분 정렬이에요.", "그 덕분에 넣기·꺼내기가 O(log n)으로 정렬 상태 유지(TreeSet)보다 가벼워요."], "red"), show=[7])

# ⑧ summary
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("배열 = 완전 이진 트리, 부모 (i−1)/2 · 자식 2i+1, 2i+2", "포인터 없이 칸 번호 계산으로 오르내려요"),
         ("규칙은 '부모 ≤ 자식' 하나 → 맨 위가 최솟값", "peek O(1), 형제끼리는 순서 없음"),
         ("offer: 맨 끝에 두고 siftUp", "O(log n), 무작위면 평균 비교 2번 남짓"),
         ("poll: 루트를 꺼내고 맨 끝을 루트로, siftDown", "O(log n), 한 층에 비교 2번"),
         ("반복·toString은 배열 순서, 정렬 순서가 아님", "contains·remove(Object)는 O(n)")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-15_heap.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
