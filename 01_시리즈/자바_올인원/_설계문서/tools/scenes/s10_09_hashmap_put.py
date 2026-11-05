"""10-09 HashMap.put() — 키가 칸을 찾아가는 과정 (값은 JDK 25 실행 결과 그대로)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "HashMap.put() — 키는 몇 번 칸에 들어갈까?", "JDK 25 · 테이블 16칸",
         "put(\"apple\",1)의 hashCode 계산, 상위 비트 섞기, (n-1)&hash 인덱스 계산 후 1번 칸에 저장. "
         "banana는 0번 칸, cherry는 1번 칸에서 충돌해 apple 뒤에 연결. get(\"cherry\")는 같은 경로로 찾아 hash와 equals로 확인.",
         scenes=[(3.0, "① put(\"apple\", 1) — 먼저 키의 hashCode()를 구해요"),
                 (3.5, "② 위쪽 16비트를 아래쪽에 XOR — 위쪽 비트도 칸 번호에 반영"),
                 (3.5, "③ (16 − 1) & hash = 1 → 1번 칸에 Node를 만들어 저장"),
                 (2.5, "④ banana는 0번 칸 — 칸이 비어 있으면 바로 저장"),
                 (3.5, "⑤ cherry도 1번 칸! 충돌 → 다른 키임을 확인 → 꼬리에 연결"),
                 (4.5, "⑥ get도 같은 길 — 칸을 찾고, 칸 안에서 hash·equals로 확인")])

# ── 패널 ──────────────────────────────────────────────────────────────
a.static(a.panel(24, 60, 392, 392, "계산 과정"))
a.static(a.panel(432, 60, 344, 392, "table  —  Node 배열 (16칸)"))

# ── 오른쪽: 테이블 16칸 ────────────────────────────────────────────────
ROW0, RH = 90, 21.5
def row_y(i): return ROW0 + i * RH
def row_c(i): return row_y(i) + 8.5
CELL_X, CELL_W = 476, 44
for i in range(16):
    a.static(a.text(468, row_y(i) + 13, str(i), size=11.5, color=MUTED, anchor="end", mono=True))
    a.static(a.rect(CELL_X, row_y(i), CELL_W, 17, "#FFFFFF", "#D6D2C8", rx=4, sw=1.2))
# 빈 칸의 null 표시 (0번·1번 칸은 노드가 생기기 전까지만)
for i in range(16):
    show = None
    if i == 0: show = [1, 2, 3]
    if i == 1: show = [1, 2]
    a.add(a.text(CELL_X + CELL_W / 2, row_y(i) + 12.5, "null", size=10, color="#ADB5BD",
                 anchor="middle", mono=True), show=show)

# 현재 보고 있는 칸 하이라이트
def hl(i, color, show):
    line, fill = C[color]
    a.add(a.rect(442, row_y(i) - 2.5, 326, 22, "none", line, rx=6, sw=2), show=show)
hl(1, "yellow", [3]); hl(0, "yellow", [4]); hl(1, "red", [5]); hl(1, "yellow", [6])

# 노드
def node(x, i, label, color="orange", w=104):
    line, fill = C[color]
    return (a.rect(x, row_y(i), w, 17, fill, line, rx=5, sw=1.4)
            + a.text(x + w / 2, row_y(i) + 12.5, label, size=11, color=TEXT, anchor="middle", mono=True))
def cell_ptr(i):
    return (f'<circle cx="{CELL_X + CELL_W / 2}" cy="{row_c(i)}" r="3.5" fill="{C["orange"][0]}"/>'
            + a.arrow(CELL_X + CELL_W / 2 + 5, row_c(i), 534, row_c(i), "orange", sw=1.5))
a.add(cell_ptr(1), show=[3, 4, 5, 6])
a.add(node(536, 1, '"apple"=1'), show=[3, 4, 5, 6])
a.add(cell_ptr(0), show=[4, 5, 6])
a.add(node(536, 0, '"banana"=2'), show=[4, 5, 6])
a.add(a.arrow(640, row_c(1), 654, row_c(1), "orange", sw=1.5), show=[5, 6])
a.add(node(656, 1, '"cherry"=3', w=108), show=[5, 6])
# get 단계 표시
a.add(a.text(588, row_y(1) + 34, "✗ 다른 키", size=11.5, color=C["red"][0], anchor="middle", weight="700"), show=[6])
a.add(a.rect(653, row_y(1) - 3, 114, 23, "none", C["green"][0], rx=6, sw=2.2), show=[6])
a.add(a.text(710, row_y(1) + 34, "✓ 찾음 → 3", size=11.5, color=C["green"][0], anchor="middle", weight="700"), show=[6])

# ── 왼쪽: 계산 과정 (apple) ────────────────────────────────────────────
X0 = 40
def bits(y, s, color=TEXT, hl_low=False, prefix="", label="", size=11.5):
    """32비트 문자열을 4비트 묶음으로 정확한 위치에 그린다 (글꼴 폭에 관계없이 정렬)"""
    groups = s.split()
    out = a.text(X0, y, prefix, size=size, color=MUTED, mono=True) if prefix else ""
    gx = X0 + 16
    for gi, g in enumerate(groups):
        x = gx + gi * 37 + (8 if gi >= 4 else 0)
        if hl_low and gi == 7:
            out += a.rect(x - 3, y - 12, 35, 16, C["yellow"][1], C["yellow"][0], rx=3, sw=1.2)
        out += a.text(x, y, g, size=size, color=color, mono=True)
    if label:
        out += a.text(X0 + 16 + 8 * 37 + 14, y, label, size=11, color=MUTED)
    return out

H_BITS  = "0000 0101 1000 1011 1000 0011 0101 1010"
SH_BITS = "0000 0000 0000 0000 0000 0101 1000 1011"
SP_BITS = "0000 0101 1000 1011 1000 0110 1101 0001"
MASK    = "0000 0000 0000 0000 0000 0000 0000 1111"
IDX     = "0000 0000 0000 0000 0000 0000 0000 0001"

APPLE = [1, 2, 3]
a.add(a.text(X0, 100, 'map.put("apple", 1)', size=14, weight="700", mono=True), show=APPLE)
a.add(a.text(X0, 128, "① key.hashCode()  =  93029210", size=12.5, weight="700"), show=APPLE)
a.add(bits(148, H_BITS, label="h"), show=APPLE)
a.add(a.text(X0 + 16 + 4 * 37 - 6, 162, "위쪽 16비트 │ 아래쪽 16비트", size=10.5, color=MUTED, anchor="middle"), show=APPLE)

a.add(a.text(X0, 192, "② h ^ (h >>> 16)  — 위쪽 절반을 아래로 섞기", size=12.5, weight="700"), show=[2, 3])
a.add(bits(212, H_BITS, prefix=" ", label="h"), show=[2, 3])
a.add(bits(230, SH_BITS, prefix="^", label="h >>> 16"), show=[2, 3])
a.add(f'<line x1="{X0 + 12}" y1="237" x2="{X0 + 318}" y2="237" stroke="{MUTED}" stroke-width="1"/>', show=[2, 3])
a.add(bits(252, SP_BITS, prefix="=", hl_low=True, label="hash"), show=[2, 3])
a.add(a.text(X0, 274, "섞기 전 아래 4비트는 1010(=10)이었는데, 섞은 뒤엔 0001이 됐어요",
             size=11, color=SUB), show=[2, 3])

a.add(a.text(X0, 304, "③ (n − 1) & hash  — 아래 4비트만 남기기", size=12.5, weight="700"), show=[3])
a.add(bits(324, MASK, prefix=" ", label="n − 1 = 15"), show=[3])
a.add(bits(342, SP_BITS, prefix="&", label="hash"), show=[3])
a.add(f'<line x1="{X0 + 12}" y1="349" x2="{X0 + 318}" y2="349" stroke="{MUTED}" stroke-width="1"/>', show=[3])
a.add(bits(364, IDX, prefix="=", hl_low=True), show=[3])
a.add(a.text(X0, 396, "→ 인덱스 1  (나머지 연산 hash % 16과 같은 결과, 더 빠름)", size=12.5,
             color=C["yellow"][0], weight="700"), show=[3])
a.add(a.path_arrow("M 372 392 C 410 392, 420 122, 440 122", "yellow", sw=2), show=[3])

# ── 왼쪽: banana ───────────────────────────────────────────────────────
a.add(a.text(X0, 100, 'map.put("banana", 2)', size=14, weight="700", mono=True), show=[4])
a.add(a.text(X0, 130, "hashCode → 섞기 → 아래 4비트 0000", size=12.5), show=[4])
a.add(a.text(X0, 156, "→ 인덱스 0, 칸이 비어 있으니 바로 저장", size=12.5, weight="700", color=C["green"][0]), show=[4])
a.add(a.path_arrow("M 300 152 C 380 152, 410 100, 440 100", "yellow", sw=2), show=[4])

# ── 왼쪽: cherry (충돌) ────────────────────────────────────────────────
a.add(a.text(X0, 100, 'map.put("cherry", 3)', size=14, weight="700", mono=True), show=[5])
a.add(a.text(X0, 130, "hashCode → 섞기 → 아래 4비트 0001 → 인덱스 1", size=12.5), show=[5])
a.add(a.text(X0, 158, "1번 칸에 이미 \"apple\"이 있어요 → 충돌!", size=12.5, weight="700", color=C["red"][0]), show=[5])
a.add(a.text(X0, 186, "· 저장된 hash와 같나?  ✗ 다름", size=12.5), show=[5])
a.add(a.text(X0, 208, "· hash가 다르면 equals()는 부르지도 않아요 → 다른 키", size=12.5), show=[5])
a.add(a.text(X0, 236, "→ 리스트 꼬리(next)에 새 Node 연결  ☕8+", size=12.5, weight="700", color=C["green"][0]), show=[5])
a.add(a.text(X0, 264, "같은 칸에 노드가 많이 쌓이면 트리로 바뀌어요 (본문 5장)", size=11, color=SUB), show=[5])
a.add(a.path_arrow("M 330 130 C 390 130, 410 122, 440 122", "red", sw=2), show=[5])

# ── 왼쪽: get ──────────────────────────────────────────────────────────
a.add(a.text(X0, 100, 'map.get("cherry")', size=14, weight="700", mono=True), show=[6])
a.add(a.text(X0, 130, "① put과 똑같이 계산 → 인덱스 1", size=12.5), show=[6])
a.add(a.text(X0, 158, "② 첫 노드 \"apple\": hash 비교 ✗ → 다음 노드로", size=12.5), show=[6])
a.add(a.text(X0, 186, "③ \"cherry\": hash ✓ → == 또는 equals ✓ → 3 반환", size=12.5, weight="700",
             color=C["green"][0]), show=[6])
a.add(a.rect(X0 - 4, 214, 356, 58, C["green"][1], C["green"][0], rx=8, sw=1.2), show=[6])
a.add(a.text(X0 + 8, 238, "칸 찾기는 계산 한 번(O(1)),", size=12.5, weight="700"), show=[6])
a.add(a.text(X0 + 8, 260, "칸 안에서는 짧은 리스트(또는 트리)만 확인해요", size=12.5, weight="700"), show=[6])
a.add(a.path_arrow("M 260 130 C 360 130, 410 122, 440 122", "yellow", sw=2), show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-09_hashmap-put.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
