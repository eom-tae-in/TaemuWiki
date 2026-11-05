"""10-14 ArrayDeque — 배열 하나를 원형으로 돌려쓰는 버퍼, head·tail 두 칸 번호, 가득 차면 늘리고 앞 토막을 뒤로"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "ArrayDeque의 속", "배열 하나를 원형으로 돌려써요",
         "ArrayDeque는 Object 배열 하나와 칸 번호 두 개(head, tail)로 이뤄져요. head는 맨 앞 원소의 칸, tail은 다음에 뒤로 넣을 빈 칸이에요. "
         "뒤에 넣으면 tail이, 앞에서 꺼내면 head가 오른쪽으로 움직일 뿐 다른 원소는 옮기지 않아요. 배열 끝을 넘으면 0번 칸으로 돌아와 "
         "원형처럼 쓰고, 앞에 넣을 때는 head가 왼쪽으로 움직여요. 그래서 양쪽 끝의 넣기·꺼내기가 모두 O(1)이에요. "
         "head와 tail이 만나면 가득 찬 것이라, 더 큰 배열(작을 땐 약 2배, 64칸부터 1.5배)로 복사하고 끝에 걸쳐 있던 앞 토막을 새 배열의 뒤로 밀어 순서를 지켜요.",
         scenes=[(2.6, "① new ArrayDeque<>(7) — 칸 8개, head = tail = 0"),
                 (2.8, "② addLast A·B·C·D — tail만 오른쪽으로"),
                 (3.0, "③ pollFirst ×2 — head만 오른쪽으로, 아무것도 당기지 않아요"),
                 (3.2, "④ addLast E·F·G·H — tail이 끝을 넘어 0번으로 돌아와요"),
                 (3.0, "⑤ addFirst Z — head가 왼쪽으로, 앞에 넣기도 O(1)"),
                 (3.8, "⑥ addLast I — head == tail(가득) → 18칸으로 늘리고 앞 토막을 뒤로"),
                 (3.6, "⑦ 원형 배열 + 칸 번호 둘 = 양쪽 끝이 모두 O(1)")])

CW8, GAP8, X0 = 80, 6, 40
ROW = 162


def cell_x(i, cw=CW8, gap=GAP8):
    return X0 + i * (cw + gap)


def cells(vals, y=ROW, cw=CW8, gap=GAP8, hl=(), gone=(), gray=False, size=15):
    out = ""
    for i, v in enumerate(vals):
        x = cell_x(i, cw, gap)
        if gray:
            out += a.rect(x, y, cw, 40, C["gray"][1], C["gray"][0], rx=5, sw=1.1, dash="4 3")
        elif i in hl:
            out += a.rect(x, y, cw, 40, C["yellow"][1], C["yellow"][0], rx=5, sw=1.8)
        elif i in gone:
            out += a.rect(x, y, cw, 40, C["red"][1], C["red"][0], rx=5, sw=1.2, dash="4 3")
        elif v:
            out += a.rect(x, y, cw, 40, C["orange"][1], C["orange"][0], rx=5, sw=1.2)
        else:
            out += a.rect(x, y, cw, 40, "#FFFFFF", "#D6D2C8", rx=5, sw=1, dash="3 3")
        if v:
            out += a.text(x + cw / 2, y + 26, v, size=size, mono=True, weight="700", anchor="middle", color=MUTED if (gray or i in gone) else TEXT)
        out += a.text(x + cw / 2, y - 7, str(i), size=10 if cw > 50 else 9, mono=True, anchor="middle", color=MUTED)
    return out


def ptr(i, label, color, y=ROW, cw=CW8, gap=GAP8, dy=0):
    x = cell_x(i, cw, gap) + cw / 2
    w = max(26, len(label) * 12 * 0.62 + 14)
    return a.arrow(x, y + 74 + dy, x, y + 46, color=color, sw=1.6) + a.badge(x - w / 2, y + 76 + dy, label, color=color)


def info(head, tail, size, content, extra=""):
    out = a.rect(24, 296, 752, 44, "#FFFFFF", "#D6D2C8", rx=8, sw=1.2)
    out += a.text(40, 323, f"head = {head}", size=13, mono=True, weight="700", color=C["blue"][0])
    out += a.text(150, 323, f"tail = {tail}", size=13, mono=True, weight="700", color=C["green"][0])
    out += a.text(256, 323, f"size = {size}", size=13, mono=True, weight="700")
    out += a.text(370, 323, ("deque = " + content).replace(" ", NB), size=13, mono=True, weight="700", color=C["orange"][0])
    if extra:
        out += a.text(760, 323, extra, size=12, anchor="end", color=SUB, weight="700")
    return out


def strip(code, color="yellow"):
    line, fill = C[color]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(40, 86, code.replace(" ", NB), size=13.5, mono=True, weight="700")


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 356, 752, 112, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 386 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


E = [""] * 8
# ① 빈 deque
a.add(strip("ArrayDeque<String> d = new ArrayDeque<>(7);   // 칸 = 7 + 1"), show=[1])
a.add(cells(E), show=[1])
a.add(ptr(0, "head·tail", "blue"), show=[1])
a.add(info(0, 0, 0, "[]", "head == tail → 비어 있음"), show=[1])
a.add(note(["Object[] elements + int head + int tail", "head: 맨 앞 원소가 있는 칸  /  tail: 다음에 뒤로 넣을 빈 칸",
            "칸 하나는 늘 비워 둬요. 그래서 new ArrayDeque<>(7)은 8칸, 기본 생성자는 17칸(원소 16개)이에요."]), show=[1])

# ② addLast A B C D
V2 = ["A", "B", "C", "D", "", "", "", ""]
a.add(strip("d.addLast(\"A\"); d.addLast(\"B\"); d.addLast(\"C\"); d.addLast(\"D\");"), show=[2])
a.add(cells(V2, hl=(0, 1, 2, 3)), show=[2])
a.add(ptr(0, "head", "blue") + ptr(4, "tail", "green"), show=[2])
a.add(info(0, 4, 4, "[A, B, C, D]"), show=[2])
a.add(note(["addLast: elements[tail] = e; tail = tail + 1", "뒤에 넣기는 빈 칸 하나에 쓰고 칸 번호를 하나 올리면 끝 — O(1).",
            "ArrayList.add와 같아 보이지만, 차이는 다음 장면(앞에서 꺼내기)에서 나와요."]), show=[2])

# ③ pollFirst x2
V3 = ["A", "B", "C", "D", "", "", "", ""]
a.add(strip("d.pollFirst();  d.pollFirst();   // A, B를 꺼냄"), show=[3])
a.add(cells(V3, gone=(0, 1)), show=[3])
a.add(ptr(2, "head", "blue") + ptr(4, "tail", "green"), show=[3])
a.add(info(2, 4, 2, "[C, D]"), show=[3])
a.add(note(["pollFirst: e = elements[head]; elements[head] = null; head = head + 1", "C와 D는 제자리 그대로예요. 앞에서 꺼내도 O(1).",
            "ArrayList.remove(0)은 뒤의 원소를 전부 한 칸씩 당겨야 해서 O(n)이었어요(10-05)."], "green"), show=[3])

# ④ addLast E F G H — wrap
V4 = ["", "", "C", "D", "E", "F", "G", "H"]
a.add(strip("d.addLast(\"E\"); … d.addLast(\"H\");   // 7번 칸 다음은?"), show=[4])
a.add(cells(V4, hl=(4, 5, 6, 7)), show=[4])
a.add(a.path_arrow(f"M {cell_x(7) + 40} {ROW - 16} C {cell_x(7) + 40} {ROW - 44}, {cell_x(0) + 40} {ROW - 44}, {cell_x(0) + 40} {ROW - 18}", color="green", sw=1.6, dash="5 4")
      + a.text(400, ROW - 48, "끝 다음은 0번 칸 (inc: ++i ≥ 길이면 0)", size=11.5, anchor="middle", color=C["green"][0], weight="700"), show=[4])
a.add(ptr(2, "head", "blue") + ptr(0, "tail", "green"), show=[4])
a.add(info(2, 0, 6, "[C, D, E, F, G, H]", "tail < head 이면 '감긴' 상태"), show=[4])
a.add(note(["배열을 원형(고리)처럼 써요", "H를 7번에 넣은 뒤 tail은 8이 아니라 0이 돼요. 앞쪽의 빈 칸 0·1번을 다시 쓰는 거예요.",
            "반복 순서는 칸 번호가 아니라 head에서 출발해 C, D, E, F, G, H예요."]), show=[4])

# ⑤ addFirst Z
V5 = ["", "Z", "C", "D", "E", "F", "G", "H"]
a.add(strip("d.addFirst(\"Z\");   // head = head - 1"), show=[5])
a.add(cells(V5, hl=(1,)), show=[5])
a.add(ptr(1, "head", "blue") + ptr(0, "tail", "green"), show=[5])
a.add(info(1, 0, 7, "[Z, C, D, E, F, G, H]", "빈 칸은 tail 한 칸뿐"), show=[5])
a.add(note(["addFirst: head = head - 1 (0보다 작아지면 끝 칸으로); elements[head] = e", "앞에 넣기도 옮기는 원소 없이 O(1). 스택의 push가 이거예요.",
            "이제 빈 칸은 0번 하나. 여기에 하나만 더 넣으면 head와 tail이 만나요."], "green"), show=[5])

# ⑥ addLast I → grow
OLD = ["I", "Z", "C", "D", "E", "F", "G", "H"]
a.add(strip("d.addLast(\"I\");   // 0번에 쓰고 tail = 1 == head → grow"), show=[6])
a.add(cells(OLD, y=136, cw=38, gap=4, gray=True, size=12.5)
      + a.text(400, 152, "옛 배열 8칸: tail == head → 가득", size=12, weight="700", color=C["red"][0])
      + a.text(400, 174, "새 배열 18칸 = 8 + (8 + 2), 앞 토막(Z…H)을 맨 뒤로", size=12, weight="700", color=C["orange"][0]), show=[6])
NEW = ["I"] + [""] * 10 + ["Z", "C", "D", "E", "F", "G", "H"]
a.add(cells(NEW, y=236, cw=38, gap=2, hl=tuple(range(11, 18)), size=12.5), show=[6])
a.add(a.path_arrow(f"M {cell_x(1, 38, 4) + 19} 180 C {cell_x(1, 38, 4) + 19} 204, {cell_x(11, 38, 2) + 19} 200, {cell_x(11, 38, 2) + 19} 222", color="orange", sw=1.5, dash="5 4"), show=[6])
a.add(a.text(cell_x(0, 38, 2) + 19, 291, "tail=1", size=11, mono=True, weight="700", anchor="start", color=C["green"][0])
      + a.text(cell_x(11, 38, 2), 291, "head=11", size=11, mono=True, weight="700", color=C["blue"][0]), show=[6])
a.add(info(11, 1, 8, "[Z, C, D, E, F, G, H, I]"), show=[6])
a.add(note(["grow: 64칸 미만이면 '길이 + 2'만큼, 이상이면 절반만큼 늘려요", "Arrays.copyOf 후, 끝에 걸려 있던 앞 토막(head부터 옛 끝까지)을 새 배열의 끝으로 옮겨요.",
            "그래서 순서 Z, C, …, H, I가 그대로 이어져요. 가끔 O(n)이지만 평균은 O(1)(분할 상환)."], "yellow"), show=[6])

# ⑦ summary
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("배열 하나 + head(맨 앞 칸) + tail(다음 빈 칸)", "끝을 넘으면 0번으로 — 원형 버퍼"),
         ("앞·뒤 넣기, 앞·뒤 꺼내기 모두 O(1)", "다른 원소를 옮기지 않고 칸 번호만 움직여요"),
         ("head == tail이 되면 즉시 grow", "작을 땐 약 2배, 64칸부터 1.5배 — 분할 상환 O(1)"),
         ("null은 못 넣어요", "빈 칸 표시가 null이라서 — LinkedList와 다른 점"),
         ("큐(offer·poll)도 스택(push·pop)도 이것 하나로", "Stack·LinkedList보다 빠르고 가벼워요")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-14_deque.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
