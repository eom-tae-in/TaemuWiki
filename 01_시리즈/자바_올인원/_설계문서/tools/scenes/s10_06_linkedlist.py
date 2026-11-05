"""10-06 LinkedList — 노드와 링크, node(index)는 가까운 끝에서 걷기, ListIterator.add의 O(1) 재연결, 캐시 줄, 실측 비교"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "ArrayList vs LinkedList", "한 덩어리 배열과 흩어진 노드",
         "ArrayList는 참조를 연속된 배열 하나에 담고, LinkedList는 원소마다 prev·item·next를 가진 노드 객체를 만들어 서로 이어요. "
         "LinkedList.get(i)는 가까운 끝에서부터 노드를 하나씩 걸어가야 해서 O(n)이에요. 반복자로 위치를 이미 들고 있으면 "
         "새 노드를 만들고 링크 몇 개만 바꿔 O(1)로 끼울 수 있지만, 인덱스로 넣으면 먼저 걸어가야 해서 결국 O(n)이에요. "
         "CPU는 메모리를 64바이트 캐시 줄 단위로 읽어서, 연속된 배열은 한 줄에 참조 16개를 함께 가져오지만 흩어진 노드는 노드마다 새 줄을 읽어야 해요.",
         scenes=[(2.8, "① 같은 원소 다섯 개, 전혀 다른 모양"),
                 (3.0, "② get(2): 배열은 한 번에, 연결 리스트는 가까운 끝에서 걸어가요"),
                 (3.2, "③ 반복자로 위치를 들고 있으면 — 노드 하나 + 링크 4개 = O(1)"),
                 (3.0, "④ 인덱스로 넣으면 — 먼저 걸어가야 해서 결국 O(n)"),
                 (3.2, "⑤ CPU는 64바이트 줄 단위로 읽어요 — 배열이 캐시에 유리"),
                 (3.4, "⑥ 실측: LinkedList가 이기는 건 '반복자 위치에서 넣고 빼기'뿐"),
                 (3.4, "⑦ 기본은 ArrayList, 큐·스택은 ArrayDeque")])

VALS = "ABCDE"
# ── 위: ArrayList ───────────────────────────────────────────────────
AY = 104
CW = 56


def arr(hl=None, line=False):
    out = a.rect(24, AY, 752, 76, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(40, AY + 26, "ArrayList", size=13, weight="700", color=C["orange"][0])
    out += a.text(40, AY + 48, "Object[] 한 덩어리", size=11, color=MUTED)
    for i, v in enumerate(VALS):
        x = 200 + i * CW
        if hl is not None and i == hl:
            out += a.rect(x, AY + 20, CW, 38, C["yellow"][1], C["yellow"][0], rx=0, sw=1.8)
        else:
            out += a.rect(x, AY + 20, CW, 38, C["orange"][1], C["orange"][0], rx=0, sw=1.2)
        out += a.text(x + CW / 2, AY + 45, v, size=13, mono=True, weight="700", anchor="middle")
        out += a.text(x + CW / 2, AY + 16, str(i), size=9.5, mono=True, anchor="middle", color=MUTED)
    out += a.text(200 + 5 * CW + 14, AY + 45, "← 4바이트 참조가 나란히", size=11.5, color=SUB)
    if line:
        out += a.rect(196, AY + 14, 5 * CW + 8, 50, "none", C["green"][0], rx=6, sw=2, dash="6 4")
        out += a.text(200 + 5 * CW + 14, AY + 66, "캐시 줄 1개(64B)에 참조 16개", size=11.5, color=C["green"][0], weight="700")
    return out


# ── 아래: LinkedList 노드 ─────────────────────────────────────────────
POS = [(40, 236), (190, 318), (340, 236), (490, 318), (640, 236)]
NW, NH = 120, 40


def node(x, y, v, color="orange", dash=None):
    line, fill = C[color]
    out = a.rect(x, y, NW, NH, fill, line, rx=6, sw=1.4, dash=dash)
    out += f'<line x1="{x + 30}" y1="{y}" x2="{x + 30}" y2="{y + NH}" stroke="{line}" stroke-width="1"/>'
    out += f'<line x1="{x + 90}" y1="{y}" x2="{x + 90}" y2="{y + NH}" stroke="{line}" stroke-width="1"/>'
    out += a.text(x + 15, y + 25, "p", size=10, mono=True, anchor="middle", color=MUTED)
    out += a.text(x + 60, y + 26, v, size=13, mono=True, weight="700", anchor="middle")
    out += a.text(x + 105, y + 25, "n", size=10, mono=True, anchor="middle", color=MUTED)
    return out


def links(pos, color="orange"):
    out = ""
    for i in range(len(pos) - 1):
        (x1, y1), (x2, y2) = pos[i], pos[i + 1]
        out += a.arrow(x1 + NW - 4, y1 + 14, x2 + 2, y2 + 14, color=color, sw=1.5)
        out += a.arrow(x2 + 6, y2 + 30, x1 + NW - 8, y1 + 30, color="gray", sw=1.1, dash="3 3")
    return out


def ll_frame(label_extra=""):
    out = a.rect(24, 196, 752, 178, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(40, 220, "LinkedList", size=13, weight="700", color=C["orange"][0])
    out += a.text(140, 220, "노드(prev·item·next) 다섯 개가 힙 여기저기에, 노드마다 24바이트" + label_extra, size=11.5, color=SUB)
    return out


def ll(hl=(), walk_color="yellow", extra_nodes=""):
    out = ll_frame()
    out += links(POS)
    for i, ((x, y), v) in enumerate(zip(POS, VALS)):
        out += node(x, y, v, color=walk_color if i in hl else "orange")
    out += a.text(40, 366, "first", size=11, mono=True, color=C["blue"][0], weight="700")
    out += a.text(730, 366, "last", size=11, mono=True, color=C["blue"][0], weight="700", anchor="end")
    return out + extra_nodes


def note(lines, color="gray", y=388):
    line, fill = C[color]
    out = a.rect(24, y, 752, 82, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, y + 30 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


# ① 모양
a.add(arr(), show=[1, 3, 4])
a.add(ll(), show=[1])
a.add(note(["메모리: ArrayList 원소당 약 4~5바이트, LinkedList 원소당 24바이트 노드", "원소 객체 자체(예: Integer 16B)는 둘 다 따로예요(10-02)."]), show=[1])

# ② get(2)
a.add(arr(hl=2), show=[2])
a.add(ll(hl=(2, 3, 4)), show=[2])
a.add(note(["배열: 주소 = 시작 + 2 × 4바이트 → 한 번에(O(1))", "연결 리스트: node(2) — 2 ≥ size/2라 last(E)에서 D → C로 걸어가요(O(n/2) = O(n))."], "yellow"), show=[2])

# ③ ListIterator.add — 한 줄로 다시 그리기: (A …) B C [X] D E
ROW3 = [("B", 40, 250, "orange"), ("C", 186, 250, "yellow"), ("X", 332, 306, "green"), ("D", 478, 250, "yellow"), ("E", 624, 250, "orange")]
ins = ll_frame()
for i in range(len(ROW3) - 1):
    _, x1, y1, _c = ROW3[i]
    _, x2, y2, _c2 = ROW3[i + 1]
    col = "green" if ROW3[i][0] == "X" or ROW3[i + 1][0] == "X" else "orange"
    ins += a.arrow(x1 + NW - 4, y1 + 14, x2 + 2, y2 + 14, color=col, sw=2 if col == "green" else 1.5)
    ins += a.arrow(x2 + 6, y2 + 30, x1 + NW - 8, y1 + 30, color="green" if col == "green" else "gray", sw=1.4 if col == "green" else 1.1, dash="3 3")
for v, x, y, col in ROW3:
    ins += node(x, y, v, color=col)
ins += a.text(40, 366, "(A는 왼쪽 밖, first → A → B …)", size=11, color=MUTED)
a.add(ins, show=[3])
a.add(a.rect(24, AY, 752, 76, "#FFFFFF", "#D6D2C8", rx=10) +
      a.text(40, AY + 30, "it = list.listIterator(3);   it.add(\"X\");".replace(" ", NB), size=13.5, mono=True, weight="700") +
      a.text(40, AY + 56, "반복자가 이미 C와 D 사이를 가리키고 있어요", size=12, color=SUB), show=[3])
a.add(note(["새 노드 1개 + 링크 4개(C.next, X.prev, X.next, D.prev)만 바꾸면 끝 — O(1)", "아무것도 밀거나 당기지 않아요. LinkedList가 진짜 빛나는 유일한 순간이에요."], "green"), show=[3])

# ④ add(i, x) by index
a.add(ll(hl=(0, 1, 2)), show=[4])
a.add(note(["list.add(3, \"X\") — node(3)을 찾으려고 먼저 걸어가요: O(n)", "ArrayList.add(3, x)도 O(n)이지만 System.arraycopy 한 번(블록 복사)이라 대개 훨씬 빨라요."], "red"), show=[4])

# ⑤ cache
a.add(arr(line=True), show=[5])
cache = ll()
for (x, y) in POS:
    cache += a.rect(x - 4, y - 4, NW + 8, NH + 8, "none", C["red"][0], rx=8, sw=1.6, dash="5 4")
a.add(cache, show=[5])
a.add(note(["CPU는 메모리를 64바이트 '캐시 줄' 단위로 가져와요", "배열은 한 번 읽으면 다음 참조 15개가 공짜, 흩어진 노드는 매번 새 줄일 수 있어 캐시 미스가 쌓여요."]), show=[5])

# ⑥ 실측
ROWS = [("for-each로 100만 개 합계", "1.1 ms", "2.2 ms", "AL"),
        ("add(size/2, x) 2만 번", "3.4 ms", "190 ms", "AL"),
        ("반복자 위치에 10만 개 끼우기", "463 ms", "2.7 ms", "LL"),
        ("반복하며 절반 지우기(20만)", "915 ms*", "2.5 ms", "LL"),
        ("큐 offer+poll 100만 번", "ArrayDeque 13.8", "19.7 ms", "AD")]
tb = a.rect(24, 64, 752, 326, "#FFFFFF", "#D6D2C8", rx=10)
tb += a.text(40, 92, "작업", size=12.5, weight="700", color=SUB)
tb += a.text(420, 92, "ArrayList", size=12.5, weight="700", color=SUB, anchor="middle")
tb += a.text(600, 92, "LinkedList", size=12.5, weight="700", color=SUB, anchor="middle")
for k, (job, al_, ll_, win) in enumerate(ROWS):
    yy = 134 + k * 48
    tb += a.text(40, yy, job, size=12.5, weight="700")
    c1 = "green" if win in ("AL", "AD") else "gray"
    c2 = "green" if win == "LL" else "gray"
    tb += a.rect(340, yy - 20, 160, 30, C[c1][1], C[c1][0], rx=6, sw=1.2) + a.text(420, yy, al_, size=12.5, mono=True, weight="700", anchor="middle")
    tb += a.rect(520, yy - 20, 160, 30, C[c2][1], C[c2][0], rx=6, sw=1.2) + a.text(600, yy, ll_, size=12.5, mono=True, weight="700", anchor="middle")
tb += a.text(40, 376, "* ArrayList는 removeIf로 바꾸면 1.1 ms — 반복자 하나씩 지우기만 느려요 (실습 Versus, 이 컴퓨터 기준)", size=11, color=MUTED)
a.add(tb, show=[6])
a.add(note(["LinkedList의 승리는 '반복자로 위치를 들고 넣고 빼기'뿐", "그마저도 removeIf·새 리스트로 모으기 같은 대안이 대개 있어요."], "yellow", y=398), show=[6])

# ⑦ 요약
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("LinkedList = 노드(prev·item·next) + first·last·size", "원소마다 24바이트 노드 객체"),
         ("get(i)는 가까운 끝에서 걸어가요 → O(n)", "인덱스 for문으로 돌면 O(n²)"),
         ("반복자 위치에서의 add·remove만 O(1)", "인덱스로 넣고 빼면 걸어가느라 O(n)"),
         ("흩어진 노드는 캐시에 불리 → 같은 O(n)도 더 느림", "배열은 연속 메모리 + 블록 복사"),
         ("기본은 ArrayList, 큐·스택·덱은 ArrayDeque", "LinkedList는 거의 쓸 일이 없어요")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-06_linkedlist.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
