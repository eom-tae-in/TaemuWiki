"""10-05 ArrayList 내부 — 지연 할당(빈 배열 → 10칸), 가득 차면 1.5배 새 배열로 복사, 분할 상환, remove의 당기기와 null 처리"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "ArrayList의 속", "가득 차면 1.5배 큰 배열로 이사해요",
         "new ArrayList<>()는 처음엔 모두가 공유하는 빈 배열을 가리켜요. 첫 add에서 10칸 배열을 만들고, 10칸이 다 차면 "
         "10 + 10/2 = 15칸짜리 새 배열을 만들어 원소를 모두 복사한 뒤 옛 배열은 버려요. 용량은 10, 15, 22, 33, 49…로 늘어나고, "
         "100만 개를 넣는 동안 복사는 원소당 평균 2.4번뿐이라 add는 분할 상환 O(1)이에요. remove(0)은 뒤 원소를 System.arraycopy로 "
         "한 칸씩 당기고, 비게 된 마지막 칸을 null로 지워 가비지 컬렉터가 객체를 가져갈 수 있게 해요.",
         scenes=[(2.6, "① new ArrayList<>() — 아직 배열이 없어요(공유하는 빈 배열)"),
                 (2.6, "② 첫 add — 그때 10칸짜리 배열을 만들어요"),
                 (2.8, "③ 10개를 넣으면 가득 — size == elementData.length"),
                 (3.4, "④ 11번째 add — 15칸 새 배열을 만들고 10개를 복사해요"),
                 (3.4, "⑤ 10 → 15 → 22 → 33 … 복사는 원소당 평균 2.4번 = 분할 상환 O(1)"),
                 (3.2, "⑥ remove(0) — 뒤를 한 칸씩 당기고 마지막 칸은 null"),
                 (3.6, "⑦ 배열 하나 + size — 빠른 get(i), 가끔 비싼 이사")])

CW, GAP, X0 = 44, 4, 40


def cells(y, n, vals, fill_col="orange", hl=None, gray=False, nulls=()):
    out = ""
    for i in range(n):
        x = X0 + i * (CW + GAP)
        v = vals[i] if i < len(vals) else ""
        if gray:
            out += a.rect(x, y, CW, 34, C["gray"][1], C["gray"][0], rx=5, sw=1.1, dash="4 3")
        elif hl and i in hl:
            out += a.rect(x, y, CW, 34, C["yellow"][1], C["yellow"][0], rx=5, sw=1.8)
        elif v:
            out += a.rect(x, y, CW, 34, C[fill_col][1], C[fill_col][0], rx=5, sw=1.2)
        else:
            out += a.rect(x, y, CW, 34, "#FFFFFF", "#D6D2C8", rx=5, sw=1, dash="3 3")
        if v:
            out += a.text(x + CW / 2, y + 22, v, size=12.5, mono=True, weight="700", anchor="middle", color=MUTED if gray else TEXT)
        if i in nulls:
            out += a.text(x + CW / 2, y + 21, "null", size=10, mono=True, anchor="middle", color=C["red"][0], weight="700")
        out += a.text(x + CW / 2, y - 6, str(i), size=9.5, mono=True, anchor="middle", color=MUTED)
    return out


def strip(code, color="yellow"):
    line, fill = C[color]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(40, 86, code.replace(" ", NB), size=13.5, mono=True, weight="700")


def info(size, length, extra="", ycolor="gray"):
    out = a.rect(24, 296, 752, 44, "#FFFFFF", "#D6D2C8", rx=8, sw=1.2)
    out += a.text(40, 323, f"size = {size}", size=13, mono=True, weight="700")
    out += a.text(170, 323, f"elementData.length = {length}", size=13, mono=True, weight="700", color=C["orange"][0])
    if extra:
        out += a.text(450, 323, extra, size=12, color=C[ycolor][0] if ycolor != "gray" else SUB, weight="700")
    return out


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 356, 752, 112, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 386 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


ROW1, ROW2 = 150, 236
LBL = lambda y, s, col=SUB: a.text(40, y - 22, s, size=12, weight="700", color=col)  # noqa: E731

# ① 빈 배열
a.add(strip("List<String> list = new ArrayList<>();"), show=[1])
a.add(a.rect(40, 130, 150, 54, C["blue"][1], C["blue"][0], rx=8, sw=1.4) + a.text(115, 162, "list", size=13, mono=True, weight="700", anchor="middle", color=C["blue"][0]) +
      a.arrow(194, 157, 300, 157, color="orange") +
      a.rect(306, 136, 230, 42, C["orange"][1], C["orange"][0], rx=8, sw=1.3) +
      a.text(421, 162, "elementData = { }", size=12.5, mono=True, weight="700", anchor="middle") +
      a.text(306, 198, "DEFAULTCAPACITY_EMPTY_ELEMENTDATA", size=11.5, mono=True, color=SUB) + a.text(306, 216, "기본 생성자로 만든 빈 ArrayList들이 함께 쓰는 길이 0 배열", size=11.5, color=SUB), show=[1])
a.add(info(0, 0, "만들기만 하면 메모리를 거의 안 써요"), show=[1])
a.add(note(["지연 할당(lazy allocation)", "기본 생성자는 10칸을 미리 만들지 않아요(자바 7u40부터).", "안 쓰고 버려지는 빈 리스트가 많아서, 첫 add까지 미뤄요."]), show=[1])

# ② 첫 add
a.add(strip("list.add(\"A\");"), show=[2])
a.add(LBL(ROW1, "elementData (새로 만든 10칸)") + cells(ROW1, 10, "A", hl={0}), show=[2])
a.add(info(1, 10, "grow(): max(10, 1) = 10칸", "orange"), show=[2])
a.add(note(["첫 add에서 처음으로 Object[10]을 만들어요", "원소는 0번 칸에, size는 1이 돼요.", "배열 칸에는 객체 자체가 아니라 참조(4바이트)가 들어가요."]), show=[2])

# ③ 가득
a.add(strip("for (…) list.add(…);   // B ~ J"), show=[3])
a.add(LBL(ROW1, "elementData (10칸, 가득)") + cells(ROW1, 10, "ABCDEFGHIJ"), show=[3])
a.add(info(10, 10, "size == length → 다음 add는 이사", "red"), show=[3])
a.add(note(["여기까지는 add 한 번 = 칸 하나 채우기(O(1))", "size는 '쓰는 칸 수', length는 '가진 칸 수(용량)'예요.", "둘이 같아지면 더 넣을 자리가 없어요."]), show=[3])

# ④ 이사
a.add(strip("list.add(\"K\");   // 11번째"), show=[4])
a.add(LBL(ROW1, "옛 배열 (10칸) → 가비지", C["gray"][0]) + cells(ROW1, 10, "ABCDEFGHIJ", gray=True), show=[4])
a.add(LBL(ROW2, "새 배열 (15칸 = 10 + 10 >> 1)", C["orange"][0]) + cells(ROW2, 15, "ABCDEFGHIJK", hl={10}), show=[4])
a.add(a.path_arrow(f"M {X0 + 4.5 * (CW + GAP)} {ROW1 + 36} L {X0 + 4.5 * (CW + GAP)} {ROW2 - 18}", color="orange"), show=[4])
a.add(a.text(X0 + 4.5 * (CW + GAP) + 10, ROW1 + 58, "Arrays.copyOf(…, 15) — 10개 복사", size=11.5, color=C["orange"][0], weight="700"), show=[4])
a.add(info(11, 15, "이번 add만 10번 복사(O(n))", "red"), show=[4])
a.add(note(["새 용량 = 옛 용량 + 옛 용량 >> 1 (1.5배)", "ArraysSupport.newLength(10, 1, 5) = 15. 원소를 모두 새 배열로 옮기고,", "옛 배열은 아무도 가리키지 않아 가비지 컬렉터가 회수해요."]), show=[4])

# ⑤ 성장 곡선
CAPS = [10, 15, 22, 33, 49, 73, 109, 163, 244]
bx, by, bw = 60, 286, 64
chart = a.rect(24, 112, 752, 236, "#FFFFFF", "#D6D2C8", rx=10) + a.text(40, 136, "add를 계속하면 용량은 이렇게 늘어요 (new ArrayList<>())", size=12.5, weight="700", color=SUB)
for i, cval in enumerate(CAPS):
    h = cval * 0.56
    x = bx + i * (bw + 16)
    chart += a.rect(x, by - h, bw, h, C["orange"][1], C["orange"][0], rx=4, sw=1.2)
    chart += a.text(x + bw / 2, by - h - 6, str(cval), size=12, mono=True, weight="700", anchor="middle")
chart += a.text(400, by + 30, "다음 용량 = 지금 × 1.5 (소수점 버림)", size=11.5, color=MUTED, anchor="middle")
a.add(chart, show=[5])
a.add(note(["100만 개 add: 용량 변화 30번(복사 있는 이사 29번), 복사 합계 약 243만 개 → 원소당 2.4번", "가끔 비싼 이사가 있어도 평균하면 원소 하나에 상수 비용이에요 = 분할 상환 O(1).",
            "크기를 미리 알면 new ArrayList<>(n)으로 이사를 아예 없앨 수 있어요."], "green"), show=[5])

# ⑥ remove(0)
a.add(strip("list.remove(0);   // \"A\" 삭제"), show=[6])
a.add(LBL(ROW1, "지우기 전") + cells(ROW1, 15, "ABCDEFGHIJK", hl={0}), show=[6])
a.add(LBL(ROW2, "지운 뒤: 1~10번을 0~9번으로 당기고, 10번 칸은 null", C["orange"][0]) + cells(ROW2, 15, "BCDEFGHIJK", nulls={10}), show=[6])
a.add(a.path_arrow(f"M {X0 + 6 * (CW + GAP) + 22} {ROW1 + 38} L {X0 + 5 * (CW + GAP) + 22} {ROW2 - 16}", color="orange"), show=[6])
a.add(a.text(X0 + 6 * (CW + GAP) + 34, ROW1 + 58, "System.arraycopy — 10개 이동(O(n))", size=11.5, color=C["orange"][0], weight="700"), show=[6])
a.add(info(10, 15, "용량은 그대로(줄지 않아요)", "gray"), show=[6])
a.add(note(["마지막 칸을 null로 지우는 이유", "안 그러면 배열이 \"K\"를 계속 가리켜 가비지 컬렉터가 못 가져가요(메모리 누수).",
            "앞에서 자주 빼야 하면 ArrayList 대신 ArrayDeque(10-14)."]), show=[6])

# ⑦ 요약
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "ArrayList 다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("Object[] elementData + int size", "get(i)·set(i)은 배열 칸 하나 → O(1)"),
         ("기본 생성자는 빈 배열, 첫 add에서 10칸", "new ArrayList<>(n)이면 처음부터 n칸"),
         ("가득 차면 1.5배 새 배열로 복사", "가끔 O(n), 평균 O(1) — 분할 상환"),
         ("중간·앞의 add/remove는 arraycopy로 밀고 당기기", "O(n), 그래도 메모리 블록 복사라 빠른 편"),
         ("지우면 마지막 칸 null, 용량은 그대로", "줄이려면 trimToSize(), 다 쓰면 clear()")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-05_arraylist.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
