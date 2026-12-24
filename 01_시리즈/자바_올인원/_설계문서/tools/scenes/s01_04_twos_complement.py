"""01-04 2의 보수 — 8비트 원형 시계: -1 + 1 = 0은 매끄럽고, 127 + 1은 -128로 떨어진다"""
import sys, pathlib, math
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "2의 보수 — 8비트는 256칸짜리 원", "자바 byte로 보는 오버플로",
         "8비트로 만들 수 있는 256가지 비트 모양을 원 위에 0부터 시계 방향으로 놓는다. 부호 없이 읽으면 0~255이고, "
         "자바 byte는 맨 앞 비트가 1인 왼쪽 반원을 -128~-1로 읽는다. -1에 1을 더하면 넘친 자리를 버려 0이 되어 매끄럽게 "
         "이어지지만, 127에 1을 더하면 1000 0000이 되어 -128로 떨어진다. 이 경계를 넘는 것이 오버플로다.",
         scenes=[(4.0, "① 8비트 = 256가지. 부호 없이 읽으면 0~255, 255 다음은 다시 0"),
                 (3.5, "② 자바 byte는 맨 앞 비트가 1인 반쪽을 음수(-128~-1)로 읽어요"),
                 (2.5, "③ -1(1111 1111)에 1을 더하면?"),
                 (3.0, "④ 넘친 9번째 자리는 버려요 → 0. 위쪽은 매끄럽게 이어져요"),
                 (2.5, "⑤ 이번엔 127(0111 1111)에 1을 더하면?"),
                 (3.0, "⑥ 1000 0000 = -128! 가장 큰 수 바로 다음이 가장 작은 수예요"),
                 (3.5, "⑦ 이 절벽을 넘는 게 오버플로 — int는 같은 모양의 약 43억 칸 원")])

CX, CY, R = 236, 238, 138

def pt(v, r=R):
    t = v / 256 * 2 * math.pi
    return CX + r * math.sin(t), CY - r * math.cos(t)

def arc(v0, v1, r, color, sw=10):
    x0, y0 = pt(v0, r); x1, y1 = pt(v1, r)
    large = 1 if (v1 - v0) > 128 else 0
    col = C[color][0]
    return (f'<path d="M {x0:.1f} {y0:.1f} A {r} {r} 0 {large} 1 {x1:.1f} {y1:.1f}" fill="none" '
            f'stroke="{col}" stroke-width="{sw}" stroke-linecap="butt" opacity="0.28"/>')

# 원과 눈금
a.static(f'<circle cx="{CX}" cy="{CY}" r="{R}" fill="#FFFFFF" stroke="#D6D2C8" stroke-width="2"/>')
for v in range(0, 256, 8):
    x0, y0 = pt(v, R - (9 if v % 32 == 0 else 5)); x1, y1 = pt(v, R)
    a.static(f'<line x1="{x0:.1f}" y1="{y0:.1f}" x2="{x1:.1f}" y2="{y1:.1f}" stroke="#ADB5BD" stroke-width="1.4"/>')
a.static(a.text(CX, CY + 5, "8비트", size=13, color=MUTED, anchor="middle", weight="700"))

# 바깥 라벨: 부호 없이
OUT = {0: "0", 64: "64", 127: "127", 128: "128", 192: "192", 255: "255"}
for v, s in OUT.items():
    x, y = pt(v, R + 22)
    dx = -10 if v == 255 else (10 if v == 0 else (16 if v == 127 else (-16 if v == 128 else 0)))
    a.add(a.text(x + dx, y + 4, s, size=12, color=MUTED, anchor="middle", mono=True), show=[1])
a.add(a.text(CX, CY + R + 48, "바깥 숫자 = 부호 없이 읽은 값", size=11.5, color=MUTED, anchor="middle"), show=[1])

# 반원 색: 오른쪽 0~127(초록), 왼쪽 -128~-1(파랑)
a.add(arc(0.5, 127.5, R - 16, "green", sw=14), show=[2, 3, 4, 5, 6, 7])
a.add(arc(128.5, 255.5, R - 16, "blue", sw=14), show=[2, 3, 4, 5, 6, 7])
IN = {0: "0", 64: "64", 127: "127", 128: "-128", 192: "-64", 255: "-1"}
for v, s in IN.items():
    x, y = pt(v, R + 22)
    dx = -10 if v == 255 else (10 if v == 0 else (18 if v == 127 else (-22 if v == 128 else 0)))
    col = C["green"][0] if v < 128 else C["blue"][0]
    a.add(a.text(x + dx, y + 4, s, size=12.5, color=col, anchor="middle", mono=True, weight="700"),
          show=[2, 3, 4, 5, 6, 7])
a.add(a.text(CX + 70, CY - 40, "0 ~ 127", size=12, color=C["green"][0], anchor="middle", weight="700"), show=[2, 3, 4, 5, 6, 7])
a.add(a.text(CX - 70, CY - 40, "-128 ~ -1", size=12, color=C["blue"][0], anchor="middle", weight="700"), show=[2, 3, 4, 5, 6, 7])
a.add(a.text(CX, CY + R + 48, "맨 앞 비트 0 → 오른쪽 · 1 → 왼쪽", size=11.5, color=MUTED, anchor="middle"), show=[2, 3, 4, 5, 6, 7])

# 위쪽 이음새(매끄러움)와 아래쪽 절벽
tx, ty = pt(0, R)
a.add(a.badge(tx + 30, ty - 40, "매끄러움 ✓", color="green", size=12), show=[4, 7])
bx, by = pt(128, R)
a.add(f'<line x1="{bx}" y1="{by - 26}" x2="{bx}" y2="{by + 12}" stroke="{C["red"][0]}" stroke-width="3" stroke-dasharray="4 3"/>',
      show=[6, 7])
a.add(a.badge(bx - 132, by - 6, "절벽 ⚠", color="red", size=12), show=[6, 7])

# 움직이는 점
def dot(v, color="yellow"):
    x, y = pt(v)
    line, fill = C[color]
    return f'<circle cx="{x:.1f}" cy="{y:.1f}" r="9" fill="{line}" stroke="#FFFFFF" stroke-width="2.5"/>'

x255, y255 = pt(255); x0, y0 = pt(0); x127, y127 = pt(127); x128, y128 = pt(128)
a.add(dot(255), show=[1, 3, 4], pos={4: (x0 - x255, y0 - y255)})
a.add(dot(127), show=[5, 6, 7], pos={6: (x128 - x127, y128 - y127)})
a.add(dot(0, "gray"), show=[2])

# 오른쪽 패널: 비트와 두 가지 읽기
PX, PY, PW, PH = 452, 70, 324, 330
a.static(a.panel(PX, PY, PW, PH, "지금 점이 가리키는 비트"))
BX0, BY, BW = PX + 26, PY + 44, 32

def bitrow(bits, hl=None, carry=False):
    out = ""
    for i, ch in enumerate(bits):
        x = BX0 + i * (BW + 2) + (8 if i >= 4 else 0)
        col = "yellow" if (hl is not None and i == hl) else ("gray" if ch == "0" else "purple")
        line, fill = C[col]
        out += a.rect(x, BY, BW, 38, fill, line, rx=5, sw=1.4)
        out += a.text(x + BW / 2, BY + 25, ch, size=17, anchor="middle", weight="700", mono=True)
    if carry:
        out += a.rect(BX0 - 30, BY, 24, 38, C["red"][1], C["red"][0], rx=5, sw=1.4, dash="3 2")
        out += a.text(BX0 - 18, BY + 25, "1", size=15, anchor="middle", weight="700", mono=True, color=C["red"][0])
    return out

def reading(u, s, note, s_color=TEXT):
    y = BY + 76
    out = a.text(PX + 24, y, "부호 없이 읽으면", size=12.5, color=SUB)
    out += a.text(PX + PW - 24, y, str(u), size=18, anchor="end", weight="700", mono=True)
    out += a.text(PX + 24, y + 36, "byte(2의 보수)로", size=12.5, color=SUB)
    out += a.text(PX + PW - 24, y + 36, str(s), size=18, anchor="end", weight="700", mono=True, color=s_color)
    for k, line in enumerate(note):
        out += a.text(PX + 24, y + 84 + k * 22, line, size=12.5, color=SUB)
    return out

STATES = {
    1: ("11111111", None, False, 255, "?", ["256가지 비트 모양을 0부터 차례로", "원 위에 늘어놓았어요"], TEXT),
    2: ("00000000", 0, False, 0, 0, ["맨 앞 비트(노란 칸)가 0이면 그대로,", "1이면 '256을 뺀 값'으로 읽어요", "예: 1111 1111 → 255 − 256 = −1"], TEXT),
    3: ("11111111", None, False, 255, -1, ["여기에 1을 더하면…"], TEXT),
    4: ("00000000", None, True, 0, 0, ["1 0000 0000 → 9번째 자리(빨강)는", "8비트에 못 들어가 버려져요", "→ −1 + 1 = 0  ✓"], C["green"][0]),
    5: ("01111111", 0, False, 127, 127, ["byte로 가장 큰 수예요.", "여기에 1을 더하면…"], TEXT),
    6: ("10000000", 0, False, 128, -128, ["맨 앞 비트가 1이 됐어요", "→ byte로는 −128 (가장 작은 수)", "자바는 아무 경고도 안 해요"], C["red"][0]),
    7: ("10000000", 0, False, 128, -128, ["int는 32비트 원이에요:", "2,147,483,647 + 1", "= −2,147,483,648"], C["red"][0]),
}
for s, (bits, hl, carry, u, sv, note, col) in STATES.items():
    a.add(bitrow(bits, hl, carry), show=[s])
    a.add(reading(u, sv, note, col), show=[s])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-04_twos-complement.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
