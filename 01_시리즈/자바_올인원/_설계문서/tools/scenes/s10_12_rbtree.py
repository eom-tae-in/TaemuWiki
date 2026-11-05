"""10-12 TreeMap 레드-블랙 트리 — 새 노드는 빨강, 빨강-빨강 위반을 회전·색 바꾸기로 고치기, 정렬된 입력에도 균형, floor/ceiling"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
RED = "#E03131"
BLK = "#1F2328"
a = Anim(W, H, "TreeMap의 레드-블랙 트리", "넣을 때마다 색과 회전으로 균형을 지켜요",
         "TreeMap은 키를 이진 탐색 트리에 넣어요. 새 노드는 빨강으로 넣고, 빨강 노드가 연달아 나오면 고쳐요. 삼촌이 검정(또는 없음)이면 회전과 색 바꾸기로, "
         "삼촌이 빨강이면 색만 바꿔 위로 문제를 넘겨요. 10, 20, 30, 15, 25, 5, 1을 차례로 넣으면 실습의 TreeMap 내부 구조와 똑같은 모양이 돼요. "
         "덕분에 1부터 순서대로 백만 개를 넣어도 높이가 37에 머물러요. 단순 이진 탐색 트리였다면 높이가 백만인 한 줄이 됐을 거예요.",
         scenes=[(2.4, "① put 10, 20 — 뿌리는 검정, 새 노드는 빨강"),
                 (2.6, "② put 30 — 빨강 아래 빨강: 규칙 위반!"),
                 (2.8, "③ 삼촌이 없음(검정) → 왼쪽 회전 + 색 바꾸기"),
                 (2.8, "④ put 15 — 삼촌(30)이 빨강이면 색만 바꿔요"),
                 (2.8, "⑤ put 25, 5, 1 — 1에서 색 바꾸기가 위로 전파"),
                 (2.8, "⑥ 정렬된 입력: 단순 트리는 한 줄, 레드-블랙은 균형"),
                 (2.8, "⑦ floorKey(22)·ceilingKey(22) — 높이만큼만 내려가요"),
                 (3.0, "⑧ 다섯 가지 규칙이 높이 ≤ 2·log₂(n+1)을 보장해요")])

R = 22


def node(x, y, k, color, ring=None):
    fill = RED if color == "R" else BLK
    out = ""
    if ring:
        out += f'<circle cx="{x}" cy="{y}" r="{R + 6}" fill="none" stroke="{C[ring][0]}" stroke-width="3"/>'
    out += f'<circle cx="{x}" cy="{y}" r="{R}" fill="{fill}" stroke="{fill}" stroke-width="1.5"/>'
    out += a.text(x, y + 5, str(k), size=14, weight="700", anchor="middle", color="#FFFFFF", mono=True)
    return out


def edge(x1, y1, x2, y2, bad=False):
    col = C["red"][0] if bad else "#9CA3AF"
    sw = 3 if bad else 1.8
    dash = ' stroke-dasharray="6 4"' if bad else ""
    return f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{col}" stroke-width="{sw}"{dash}/>'


def tree(nodes, edges, bad=(), rings=None):
    """nodes: {key: (x, y, color)}, edges: [(parent, child)]"""
    rings = rings or {}
    out = a.rect(24, 60, 752, 300, "#FFFFFF", "#D6D2C8", rx=10)
    for p, c in edges:
        (x1, y1, _), (x2, y2, _) = nodes[p], nodes[c]
        out += edge(x1, y1, x2, y2, bad=(p, c) in bad)
    for k, (x, y, col) in nodes.items():
        out += node(x, y, k, col, rings.get(k))
    return out


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 372, 752, 98, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 400 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


# ①
a.add(tree({10: (400, 120, "B"), 20: (520, 200, "R")}, [(10, 20)], rings={20: "yellow"}), show=[1])
a.add(note(["새 노드는 언제나 빨강으로 넣어요", "빨강으로 넣으면 '검정 개수' 규칙을 깨지 않아요. 깨질 수 있는 건 '빨강 아래 빨강 금지' 하나뿐이에요.",
            "부모(10)가 검정이라 아무 문제 없어요."]), show=[1])
# ②
a.add(tree({10: (400, 120, "B"), 20: (520, 200, "R"), 30: (640, 280, "R")}, [(10, 20), (20, 30)], bad={(20, 30)}, rings={30: "yellow"}), show=[2])
a.add(note(["빨강(20) 아래 빨강(30) — 규칙 4 위반", "부모 20의 형제(삼촌) 자리는 비어 있어요. 빈 자리(null)는 검정으로 쳐요.",
            "한쪽으로만 길어지는 중이에요. 그대로 두면 정렬된 입력에 한 줄짜리 트리가 돼요."], "red"), show=[2])
# ③
a.add(tree({20: (400, 120, "B"), 10: (280, 200, "R"), 30: (520, 200, "R")}, [(20, 10), (20, 30)], rings={20: "green"}), show=[3])
a.add(note(["할아버지(10)를 중심으로 왼쪽 회전 + 부모·할아버지 색 바꾸기", "20이 올라가 검정 뿌리가 되고, 10과 30은 빨강 자식이 돼요. 높이 3 → 2.",
            "회전은 링크 몇 개만 바꾸는 O(1) 작업이고, 이진 탐색 트리의 순서(10 < 20 < 30)는 그대로예요."], "green"), show=[3])
# ④
N4 = {20: (400, 120, "B"), 10: (280, 200, "B"), 30: (520, 200, "B"), 15: (340, 280, "R")}
a.add(tree(N4, [(20, 10), (20, 30), (10, 15)], rings={15: "yellow", 10: "green", 30: "green"}), show=[4])
a.add(note(["15를 넣으면 부모 10이 빨강, 삼촌 30도 빨강 → 회전 없이 색만 바꿔요", "10·30은 검정으로, 할아버지 20은 빨강으로. 20이 뿌리라 마지막에 다시 검정으로.",
            "색 바꾸기는 문제를 할아버지 쪽으로 올려 보내요. 위에서 다시 같은 검사를 반복해요."], "yellow"), show=[4])
# ⑤
N5 = {20: (400, 110, "B"), 10: (250, 185, "R"), 30: (550, 185, "B"), 5: (170, 260, "B"), 15: (330, 260, "B"), 25: (490, 260, "R"), 1: (120, 330, "R")}
a.add(tree(N5, [(20, 10), (20, 30), (10, 5), (10, 15), (30, 25), (5, 1)], rings={1: "yellow", 10: "green", 5: "green", 15: "green"}), show=[5])
a.add(note(["25·5는 부모가 검정이라 그대로, 1을 넣을 때 부모 5·삼촌 15가 빨강 → 색 바꾸기", "5·15는 검정, 10은 빨강이 되고, 10의 부모 20이 검정이라 멈춰요.",
            "실습 TreeDump: 20B[10R[5B[1R, ·], 15B], 30B[25R, ·]] — 그림과 같아요."], "green"), show=[5])
# ⑥ degenerate vs balanced
deg = a.rect(24, 60, 752, 300, "#FFFFFF", "#D6D2C8", rx=10)
deg += a.text(40, 86, "1, 2, 3, 4, 5, 6, 7을 순서대로 넣으면", size=12.5, weight="700", color=SUB)
deg += a.text(200, 112, "단순 이진 탐색 트리: 한 줄(높이 7)", size=12, weight="700", color=C["red"][0], anchor="middle")
for i in range(7):
    x, y = 80 + i * 40, 140 + i * 30
    if i < 6:
        deg += edge(x, y, x + 40, y + 30)
    deg += f'<circle cx="{x}" cy="{y}" r="15" fill="#FFFFFF" stroke="{C["gray"][0]}" stroke-width="1.6"/>' + a.text(x, y + 5, str(i + 1), size=12, anchor="middle", mono=True, weight="700")
deg += a.text(600, 112, "레드-블랙 트리(TreeMap 실제 모양): 높이 4", size=12, weight="700", color=C["green"][0], anchor="middle")
# 실제 TreeMap 구조(실습으로 확인): 2B[1B, 4R[3B, 6B[5R, 7R]]]
POS = {2: (580, 140, "B"), 1: (500, 200, "B"), 4: (660, 200, "R"), 3: (620, 262, "B"), 6: (705, 262, "B"), 5: (675, 322, "R"), 7: (740, 322, "R")}
for p_, c_ in [(2, 1), (2, 4), (4, 3), (4, 6), (6, 5), (6, 7)]:
    deg += edge(POS[p_][0], POS[p_][1], POS[c_][0], POS[c_][1])
for k, (x, y, col) in POS.items():
    fill = RED if col == "R" else BLK
    deg += f'<circle cx="{x}" cy="{y}" r="17" fill="{fill}"/>' + a.text(x, y + 5, str(k), size=12, anchor="middle", mono=True, weight="700", color="#FFFFFF")
a.add(deg, show=[6])
a.add(note(["실측(실습 TreeDump): 0부터 순서대로 백만 개 → 높이 37, 무작위 백만 개 → 높이 24", "log₂(백만) ≈ 20, 이론 상한 2·log₂(n+1) ≈ 40. 단순 트리였다면 높이 백만(사실상 연결 리스트).",
            "그래서 TreeMap의 get·put·remove는 어떤 입력에서도 O(log n)이에요."], "green"), show=[6])
# ⑦ floor / ceiling
N7 = dict(N5)
a.add(tree(N7, [(20, 10), (20, 30), (10, 5), (10, 15), (30, 25), (5, 1)], rings={20: "blue", 30: "blue", 25: "blue"}), show=[7])
a.add(a.text(660, 330, "22는 어디에?", size=12.5, weight="700", color=C["blue"][0]) +
      a.text(600, 352, "20 → 오른쪽(30) → 왼쪽(25) → 왼쪽 비었음", size=11.5, color=SUB, anchor="middle"), show=[7])
a.add(note(["floorKey(22) = 20 (22 이하 중 가장 큰 것) · ceilingKey(22) = 25 (22 이상 중 가장 작은 것)", "뿌리에서 내려가며 지나친 후보를 기억해 두면 끝 — 비교 횟수는 높이만큼(O(log n)).",
            "HashMap은 '가장 가까운 키'를 찾을 방법이 없어요. 이게 TreeMap을 쓰는 진짜 이유예요."], "blue"), show=[7])
# ⑧ summary
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "레드-블랙 트리의 다섯 규칙", size=16, weight="700", anchor="middle")
LINES = [("모든 노드는 빨강 아니면 검정", "TreeMap.Entry의 boolean color(BLACK = true)"),
         ("뿌리는 검정", "삽입이 끝나면 언제나 root.color = BLACK"),
         ("빈 자리(null)는 검정으로 친다", "그래서 '삼촌 없음'은 '삼촌 검정'과 같아요"),
         ("빨강 노드의 자식은 둘 다 검정", "빨강-빨강 금지 → 넣을 때 깨지는 유일한 규칙"),
         ("어느 경로든 검정 노드 수가 같다", "그래서 가장 긴 경로 ≤ 가장 짧은 경로의 2배 → 높이 O(log n)")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-12_rbtree.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
