"""10-09 HashMap.resize() — 16칸 → 32칸, lo/hi 분할 (값은 JDK 25 실행 결과 그대로)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 500
a = Anim(W, H, "resize() — 칸이 2배가 되면 노드는 어디로 갈까?", "Integer 키 17 · 1 · 33  (hashCode = 값)",
         "16칸 테이블의 1번 칸에 17, 1, 33이 연결되어 있다. 13번째 put으로 임계값 12를 넘자 32칸 새 배열을 만들고, "
         "각 노드의 hash & 16 비트만 보고 0이면 같은 인덱스(lo), 1이면 인덱스+16(hi)으로 옮긴다. 순회 순서가 바뀐다.",
         scenes=[(3.5, "① 13번째 put → size 13 > 임계값 12 → resize() 호출"),
                 (3.0, "② 2배 크기(32칸) 새 배열을 만들어요 — 임계값도 24로"),
                 (4.0, "③ 각 노드는 비트 하나(hash & 16)만 확인해요"),
                 (4.0, "④ 0이면 그 자리(lo), 1이면 +16 자리(hi)로 — 순서는 그대로"),
                 (4.5, "⑤ 그래서 리사이즈 뒤엔 순회 순서가 바뀔 수 있어요")])

LP_X, RP_X = 24, 352
a.static(a.panel(LP_X, 60, 312, 362, "옛 table (16칸)"))
a.static(a.panel(RP_X, 60, 424, 362))
a.add(a.text(RP_X + 14, 80, "새 table (32칸)", size=12.5, color=MUTED, weight="700"), show=[2, 3, 4, 5])

# 행 배치: (라벨, y, 높이)
OLD_ROWS = [("0", 92, 22), ("1", 124, 40), ("2", 174, 22), ("⋮", 204, 0), ("15", 222, 22)]
NEW_ROWS = [("0", 92, 22), ("1", 124, 40), ("2", 174, 22), ("⋮", 204, 0),
            ("16", 222, 22), ("17", 254, 40), ("18", 304, 22), ("⋮", 334, 0), ("31", 352, 22)]
OLD_CELL_X, NEW_CELL_X, CELL_W = 64, 394, 30

def rows(rows, label_x, cell_x, show):
    for lab, y, h in rows:
        if h == 0:
            a.add(a.text(label_x - 12, y + 10, lab, size=13, color=MUTED, anchor="end"), show=show)
            continue
        a.add(a.text(label_x, y + h / 2 + 4, lab, size=11.5, color=MUTED, anchor="end", mono=True), show=show)
        a.add(a.rect(cell_x, y, CELL_W, h, "#FFFFFF", "#D6D2C8", rx=4, sw=1.2), show=show)

rows(OLD_ROWS, OLD_CELL_X - 6, OLD_CELL_X, None)
rows(NEW_ROWS, NEW_CELL_X - 6, NEW_CELL_X, [2, 3, 4, 5])

# 노드: 키 + 아래 6비트 (16의 자리 비트 강조)
NW, NH = 62, 34
def node(x, y, key, b6, hi):
    line, fill = C["orange"]
    out = a.rect(x, y, NW, NH, fill, line, rx=6, sw=1.4)
    out += a.text(x + NW / 2, y + 14, key, size=13, anchor="middle", weight="700", mono=True)
    # 6비트를 "b5b4 b3b2b1b0"로 정확한 위치에 그림
    cx = x + 8
    for i, ch in enumerate(b6):
        px = cx + i * 7.4 + (5 if i >= 2 else 0)
        out += a.text(px, y + 28, ch, size=10.5, color=SUB, mono=True)
    return out

def bit_hl(x, y, hi):
    col = "yellow" if hi else "gray"
    line, fill = C[col]
    px = x + 8 + 1 * 7.4 - 1.5
    return a.rect(px, y + 18.5, 9, 13, "none", line, rx=2, sw=1.6)

ROW1_Y = 124 + 3
OLD_X = {"17": 102, "1": 172, "33": 242}
NODES = [("17", "010001", True), ("1", "000001", False), ("33", "100001", False)]
# 새 위치까지의 이동량
NEW_POS = {"17": (432, 254 + 3), "1": (432, ROW1_Y), "33": (506, ROW1_Y)}
for key, b6, hi in NODES:
    x, y = OLD_X[key], ROW1_Y
    nx, ny = NEW_POS[key]
    d = (nx - x, ny - y)
    a.add(node(x, y, key, b6, hi), pos={4: d, 5: d})
    a.add(bit_hl(x, y, hi), show=[3, 4], pos={4: d})
    tag = ("hi → +16" if hi else "lo → 그대로")
    col = "yellow" if hi else "gray"
    a.add(a.badge(x + 2, y + NH + 4, tag, color=col, size=10.5), show=[3])

# 옛 체인 화살표
a.add(f'<circle cx="{OLD_CELL_X + 15}" cy="{124 + 20}" r="3.5" fill="{C["orange"][0]}"/>'
      + a.arrow(OLD_CELL_X + 20, 144, 100, 144, "orange", sw=1.5)
      + a.arrow(166, 144, 170, 144, "orange", sw=1.5)
      + a.arrow(236, 144, 240, 144, "orange", sw=1.5), show=[1, 2, 3])
# 새 체인 화살표
a.add(f'<circle cx="{NEW_CELL_X + 15}" cy="{124 + 20}" r="3.5" fill="{C["orange"][0]}"/>'
      + a.arrow(NEW_CELL_X + 20, 144, 430, 144, "orange", sw=1.5)
      + a.arrow(496, 144, 504, 144, "orange", sw=1.5)
      + f'<circle cx="{NEW_CELL_X + 15}" cy="{254 + 20}" r="3.5" fill="{C["orange"][0]}"/>'
      + a.arrow(NEW_CELL_X + 20, 274, 430, 274, "orange", sw=1.5), show=[4, 5])
# 옛 칸의 null (이동 후)
a.add(a.text(OLD_CELL_X + 15, 148, "∅", size=12, color="#ADB5BD", anchor="middle"), show=[4, 5])

# 장면 ①: 임계값 초과
a.add(a.badge(40, 270, "size 13 > threshold 12", color="red", size=12), show=[1])
a.add(a.text(40, 312, "임계값 = 칸 수 × 0.75 = 16 × 0.75 = 12", size=12, color=SUB), show=[1, 2])
a.add(a.text(40, 334, "13번째 put이 끝나는 순간 resize()가 불려요", size=12, color=SUB), show=[1])
# 장면 ②: 새 배열
a.add(a.badge(560, 92, "threshold 24", color="green", size=11.5), show=[2, 3])
a.add(a.text(40, 334, "새 배열 = 칸 32개, 임계값 24", size=12, color=SUB), show=[2])
# 장면 ③: 비트 확인 설명
a.add(a.text(40, 290, "인덱스 = hash & (n − 1)", size=12.5, weight="700"), show=[3])
a.add(a.text(40, 312, "n이 16 → 32가 되면 마스크에 비트 하나(16)가", size=12, color=SUB), show=[3])
a.add(a.text(40, 332, "더해져요. 그러니 그 비트만 보면 새 자리를 알아요", size=12, color=SUB), show=[3])
a.add(a.text(40, 356, "16의 자리 비트: 17은 1, 1과 33은 0", size=12, color=TEXT, weight="700"), show=[3])
# 장면 ④: 이동 설명
a.add(a.text(560, 284, "← 1 + 16 = 17번 칸", size=12, weight="700", color=C["yellow"][0]), show=[4, 5])
a.add(a.text(574, 144, "← 1번 칸 그대로", size=12, weight="700", color=SUB), show=[4, 5])
a.add(a.text(40, 290, "다시 계산하는 건 hashCode()가 아니라", size=12, color=SUB), show=[4])
a.add(a.text(40, 310, "이미 저장된 hash의 비트 하나뿐이에요", size=12, color=SUB), show=[4])
a.add(a.rect(LP_X + 1, 61, 310, 360, "#F1F3F5", None, rx=10), show=[5])
a.add(a.text(LP_X + 156, 230, "옛 배열은 참조가 끊겨 GC 대상", size=12.5, color=MUTED, anchor="middle", weight="700"), show=[5])
# 장면 ⑤: 순회 순서
a.add(a.text(40, 400, "순회 순서: 17 → 1 → 33", size=13, weight="700", mono=True), show=[1, 2, 3, 4])
a.add(a.rect(RP_X + 12, 382, 400, 28, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2), show=[5])
a.add(a.text(RP_X + 24, 401, "순회 순서: 1 → 33 → 17", size=13, weight="700", mono=True), show=[5])
a.add(a.text(RP_X + 236, 401, "← 칸 번호 순서대로 돌아요", size=11.5, color=SUB), show=[5])
a.add(a.text(RP_X + 212, 240, "새 배열은 아직 없어요", size=12.5, color="#ADB5BD", anchor="middle"), show=[1])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-09_hashmap-resize.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
