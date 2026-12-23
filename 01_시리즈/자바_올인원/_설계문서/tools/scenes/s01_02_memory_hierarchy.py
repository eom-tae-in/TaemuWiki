"""01-02 메모리 계층 — 데이터가 SSD → RAM → L3 → L2 → L1 → 레지스터로 올라오는 시간 차이
지연 시간: Brendan Gregg, Systems Performance(2013) 표 2.2 (1 CPU 박자 0.3ns = 1초로 환산)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "메모리 계층 — 값 하나가 CPU까지 오는 길", "CPU 1박자(0.3ns)를 1초로 늘려 보면",
         "SSD에 있던 값이 RAM으로 올라오고, CPU가 L1·L2·L3 캐시를 차례로 찾다 없으면 RAM에서 가져온다. "
         "가져올 때 옆 값까지 64바이트 묶음(캐시 라인)으로 캐시에 복사해 두므로, 바로 옆 값은 L1에서 곧바로 읽힌다. "
         "1박자를 1초로 늘리면 L1은 약 3초, RAM은 약 6분, SSD는 2~6일이다.",
         scenes=[(4.0, "① 처음에 값은 SSD(파일)에 있어요 — 전원을 꺼도 남는 곳"),
                 (4.0, "② 프로그램을 실행하면 OS가 RAM으로 올려요 — 사람 시간으로 며칠"),
                 (4.5, "③ CPU는 가까운 곳부터 찾아요: L1 ✗ → L2 ✗ → L3 ✗ → RAM ✓"),
                 (4.5, "④ 옆 값까지 64바이트 묶음으로 캐시에 복사하며 올라와요 — 약 6분"),
                 (4.0, "⑤ 바로 옆 값을 읽으면? 이미 L1에 있어요(hit) — 약 3초"),
                 (5.5, "⑥ 위로 갈수록 빠르고 작고 비싸요 — 자주 쓰는 걸 가까이 두는 게 핵심")])

CX = 250                      # 피라미드 가운데
ROW_Y0, ROW_GAP, ROW_H = 84, 52, 42
LEVELS = [  # 이름, 크기, 지연, 사람 시간
    ("레지스터", "수십 개", "≈0.3ns", "1초"),
    ("L1 캐시", "수십~백수십 KB", "≈1ns", "3초"),
    ("L2 캐시", "수백 KB~수 MB", "≈3ns", "9초"),
    ("L3 캐시", "수십 MB", "≈13ns", "43초"),
    ("RAM", "수~수십 GB", "≈120ns", "6분"),
    ("SSD", "수백 GB~수 TB", "50~150µs", "2~6일"),
]

def row_y(i):
    return ROW_Y0 + i * ROW_GAP

def row_box(i):
    w = 120 + i * 56
    return CX - w / 2, row_y(i), w

# 표 머리
COL_SIZE, COL_LAT, COL_HUMAN = 486, 610, 712
a.static(a.text(COL_SIZE, 72, "크기", size=11.5, color=MUTED, weight="700"))
a.static(a.text(COL_LAT, 72, "한 번 가져오기", size=11.5, color=MUTED, weight="700"))
a.static(a.text(COL_HUMAN, 72, "1박자=1초면", size=11.5, color=MUTED, weight="700"))

# 지금 주목하는 줄(노란 띠) — 표 쪽
def row_hl(i, show):
    y = row_y(i)
    a.add(a.rect(474, y + 3, 306, ROW_H - 6, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2), show=show)

row_hl(5, [1, 2])
row_hl(4, [3, 4])
row_hl(1, [5])

# 층별 상자
for i, (name, size, lat, human) in enumerate(LEVELS):
    x, y, w = row_box(i)
    color = "gray"
    line, fill = C[color]
    a.static(a.rect(x, y, w, ROW_H, fill, line, rx=8, sw=1.4))
    if i == 3:
        a.static(a.text(x + 12, y + 18, name, size=12.5, weight="700"))
        a.static(a.text(x + 12, y + 34, "코어끼리 공유", size=10.5, color=MUTED))
    else:
        a.static(a.text(x + 12, y + ROW_H / 2 + 4.5, name, size=12.5, weight="700"))
    # 표 글자는 노란 강조 띠보다 위에
    a.top(a.text(COL_SIZE, y + ROW_H / 2 + 4.5, size, size=12, color=SUB))
    a.top(a.text(COL_LAT, y + ROW_H / 2 + 4.5, lat, size=12.5, weight="700", mono=True))
    a.top(a.text(COL_HUMAN, y + ROW_H / 2 + 4.5, human, size=13, weight="700"))

# CPU 코어 / 칩 경계 표시
a.static(a.rect(CX - 112, row_y(0) - 8, 224, row_y(2) + ROW_H + 8 - (row_y(0) - 8), "none", C["blue"][0],
                rx=10, sw=1.3, dash="5 4"))
a.static(a.text(CX - 106, row_y(0) + 12, "코어 1개", size=10.5, color=C["blue"][0], weight="700"))

# 값 칩
CHIP_W, CHIP_H = 34, 24
def chip(x, y, label, color="yellow"):
    line, fill = C[color]
    return (a.rect(x, y, CHIP_W, CHIP_H, fill, line, rx=5, sw=1.4)
            + a.text(x + CHIP_W / 2, y + 16.5, label, size=12, anchor="middle", weight="700", mono=True))

CHIP_X = CX + 8
def chip_y(i):
    return row_y(i) + (ROW_H - CHIP_H) / 2

# 주인공 값 42: SSD → RAM → (복사하며) 레지스터
d_ram = (0, chip_y(4) - chip_y(5))
d_reg = (0, chip_y(0) - chip_y(5))
a.add(chip(CHIP_X, chip_y(5), "42"), show=[1, 2, 3, 4, 5, 6], pos={2: d_ram, 4: d_reg})
# 옆 값 7: 같은 캐시 라인
NB_X = CHIP_X + CHIP_W + 4
a.add(chip(NB_X, chip_y(5), "7", "orange"), show=[1, 2, 3, 4], pos={2: d_ram})
# RAM에 남는 원본(장면 ④부터)
a.add(chip(CHIP_X, chip_y(4), "42", "gray") + chip(NB_X, chip_y(4), "7", "gray"), show=[4, 5, 6])
# 캐시 라인 복사본 L3·L2·L1
for lvl in (3, 2, 1):
    a.add(chip(CHIP_X, chip_y(lvl), "42", "gray") + chip(NB_X, chip_y(lvl), "7", "orange"), show=[4])
    a.add(chip(CHIP_X, chip_y(lvl), "42", "gray") + chip(NB_X, chip_y(lvl), "7", "gray"), show=[5, 6] if lvl != 1 else [6])
# L1의 7은 장면 ⑤에서 레지스터로 올라가요
a.add(chip(CHIP_X, chip_y(1), "42", "gray"), show=[5])
a.add(chip(NB_X, chip_y(1), "7", "orange"), show=[5])
a.add(chip(NB_X, chip_y(0), "7", "orange"), show=[5, 6])
# 묶음 표시
a.add(a.text(NB_X + CHIP_W + 6, chip_y(2) + 16, "← 64바이트 묶음", size=10.5, color=SUB, weight="700"), show=[4])

# 장면 ③: 찾는 순서
for lvl, ok in ((1, False), (2, False), (3, False), (4, True)):
    x, y, w = row_box(lvl)
    a.add(a.badge(x + w + (1 if ok else 6), y + 10, "✓ 있음" if ok else "✗ 없음", color="green" if ok else "red", size=12), show=[3])
a.add(a.path_arrow(f"M 40 {row_y(0) + 21} L 40 {row_y(4) + 21}", "red", sw=1.8, dash="5 4"), show=[3])
a.add(a.text(36, row_y(0) + 8, "찾는 순서", size=10.5, color=C["red"][0], weight="700"), show=[3])
# 장면 ④: 올라가는 화살표
a.add(a.path_arrow(f"M 40 {row_y(4) + 21} L 40 {row_y(0) + 21}", "yellow", sw=2.2), show=[4])
a.add(a.text(36, row_y(0) + 8, "복사하며 위로", size=10.5, color=C["yellow"][0], weight="700"), show=[4])
# 장면 ⑤: hit
x1, y1, w1 = row_box(1)
a.add(a.badge(x1 + w1 + 6, y1 + 10, "✓ hit", color="green", size=12), show=[5])
# 장면 ②: SSD → RAM 화살표
a.add(a.path_arrow(f"M {CHIP_X - 14} {chip_y(5) + 12} L {CHIP_X - 14} {chip_y(4) + 14}", "yellow", sw=2.2), show=[2])

# 하단: 사람 시간 시계
CLK_Y = 402
a.static(a.panel(24, CLK_Y, W - 48, 50))
clock = {
    1: ("⏱", "SSD는 전원을 꺼도 남아요. 위의 다섯 층은 전원을 끄면 비어요"),
    2: ("⏱ 약 2~6일", "SSD에서 한 번 읽기(50~150µs). 그래서 파일은 미리 RAM에 올려 두고 써요"),
    3: ("⏱ …", "가까운 곳부터 확인해요. 캐시에 없으면(miss) 결국 RAM까지 가야 해요"),
    4: ("⏱ 약 6분", "RAM 한 번 읽기(≈120ns). CPU는 그동안 수백 박자를 기다릴 수 있어요"),
    5: ("⏱ 약 3초", "L1 한 번 읽기(≈1ns). 옆 값을 같이 가져온 덕분이에요(공간 지역성)"),
    6: ("↑ 빠름", "위로: 빠르고 작고 비싸요 · 아래로: 느리고 크고 싸요 — 숫자는 자릿수만 기억해요"),
}
for s, (big, small) in clock.items():
    a.add(a.text(44, CLK_Y + 31, big, size=17, weight="700", color=C["yellow"][0] if s in (2, 4, 5) else TEXT), show=[s])
    a.add(a.text(170 if s != 1 else 76, CLK_Y + 30, small, size=12.5, color=SUB), show=[s])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-02_memory-hierarchy.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
