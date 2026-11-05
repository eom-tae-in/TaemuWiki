"""07-13 BigInteger와 BigDecimal — BigDecimal = 정수(unscaledValue) × 10^-scale, equals vs compareTo, 자리 맞춤 덧셈, 반올림, double 생성자, 나눗셈"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "BigDecimal 해부", "BigDecimal은 \"정수 하나 + 소수점 위치(scale)\"예요 — 그래서 오차 없이 계산해요",
         "new BigDecimal(\"12.30\")은 정수 1230과 scale 2, 즉 1230 × 10⁻²로 저장돼요. \"12.3\"은 123과 scale 1이라 값은 같지만 모양이 달라요. "
         "equals는 정수와 scale을 모두 비교해서 false, compareTo는 자리를 맞춰 값만 비교해서 0이에요. "
         "12.30에 0.005를 더하면 scale을 큰 쪽(3)으로 맞춰 12300 + 5 = 12305, scale 3이 돼요. "
         "setScale(2, HALF_UP)은 12.31, HALF_EVEN은 앞자리 0이 짝수라 12.30이에요. "
         "new BigDecimal(0.1)은 double 0.1의 실제 이진 값을 정확히 옮겨 55자리가 되고, valueOf(0.1)은 1과 scale 1이에요. "
         "1 ÷ 3은 끝나지 않는 소수라 ArithmeticException이 나고, 자릿수와 반올림 방법을 주면 0.3333이 돼요.",
         scenes=[(3.0, "① \"12.30\" → 정수 1230, scale 2 → 1230 × 10⁻²"),
                 (2.8, "② \"12.3\" → 정수 123, scale 1 — 값은 같지만 모양이 달라요"),
                 (3.4, "③ equals는 정수·scale 둘 다 비교 → false, compareTo는 자리를 맞춰 값만 → 0"),
                 (3.2, "④ 12.30 + 0.005 → scale을 3으로 맞춰 12300 + 5 = 12305 → 12.305"),
                 (3.2, "⑤ setScale(2, HALF_UP) → 12.31,  HALF_EVEN → 12.30 (앞자리 0이 짝수)"),
                 (3.4, "⑥ new BigDecimal(0.1) → double의 실제 이진 값 55자리, valueOf(0.1) → 정확히 0.1"),
                 (3.2, "⑦ 1 ÷ 3 → 끝나지 않는 소수 → 예외. 자릿수와 반올림 방법을 정해 주면 0.3333")])

# ── 코드 ─────────────────────────────────────────────────────────────
a.static(a.rect(20, 96, 370, 404, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 118, "코드", size=12, weight="700", color=SUB))
CODE = ['var a = new BigDecimal("12.30");',
        'var b = new BigDecimal("12.3");',
        'a.equals(b);   a.compareTo(b);',
        'var c = a.add(new BigDecimal("0.005"));',
        'c.setScale(2, RoundingMode.HALF_UP);',
        'c.setScale(2, RoundingMode.HALF_EVEN);',
        'new BigDecimal(0.1);',
        'BigDecimal.valueOf(0.1);',
        'BigDecimal.ONE.divide(THREE);',
        'ONE.divide(THREE, 4, HALF_UP);']
LY0, LDY = 148, 30
def ly(i): return LY0 + i * LDY
HL = {1: [0], 2: [1], 3: [2], 4: [3], 5: [4, 5], 6: [6, 7], 7: [8, 9]}
for sc, lines in HL.items():
    for li in lines:
        a.add(a.rect(28, ly(li) - 18, 354, 26, C["yellow"][1], C["yellow"][0], rx=5, sw=1.1), show=[sc])
for i, line in enumerate(CODE):
    a.top(a.text(36, ly(i), line.replace("  ", "  "), size=11.5, mono=True, weight="700"))

# ── 오른쪽 ───────────────────────────────────────────────────────────
RX = 404
a.static(a.rect(RX, 96, 376, 404, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(RX + 12, 118, "🟧 BigDecimal 객체 = 정수 × 10^(−scale)", size=12, weight="700", color=C["orange"][0]))

def bd(y, name, unscaled, scale, value, color="orange", note=None):
    x, w = RX + 14, 348
    out = a.rect(x, y, w, 50, "#FFFFFF", C[color][0], rx=8, sw=1.5)
    out += a.text(x + 12, y + 31, name, size=13, mono=True, weight="700", color=C[color][0])
    out += a.rect(x + 40, y + 10, 128, 30, C["blue"][1], C["blue"][0], rx=5, sw=1)
    out += a.text(x + 48, y + 30, "정수 " + unscaled, size=11.5, mono=True, weight="700")
    out += a.rect(x + 174, y + 10, 66, 30, C["purple"][1], C["purple"][0], rx=5, sw=1)
    out += a.text(x + 182, y + 30, "scale " + scale, size=11.5, mono=True, weight="700")
    out += a.text(x + w - 10, y + 30, "= " + value, size=13, mono=True, weight="700", anchor="end")
    if note:
        out += a.text(x + 12, y + 66, note, size=10.5, color=SUB)
    return out

Y1, Y2 = 134, 210
a.add(bd(Y1, "a", "1230", "2", "12.30", note="1230 × 10⁻² — 끝의 0도 그대로 기억해요"), show=[1])
a.add(bd(Y1, "a", "1230", "2", "12.30"), show=[2, 3, 4])
a.add(bd(Y2, "b", "123", "1", "12.3", note="123 × 10⁻¹ — 값은 a와 같지만 모양이 달라요"), show=[2])
a.add(bd(Y2, "b", "123", "1", "12.3"), show=[3])

# ③ 비교
a.add(a.rect(RX + 14, 286, 348, 120, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) +
      a.text(RX + 26, 308, "equals: (1230, 2) vs (123, 1)", size=11.5, mono=True, weight="700") +
      a.text(RX + 26, 326, "→ 정수도 scale도 달라서", size=11, color=SUB) +
      a.text(RX + 350, 326, "false", size=12.5, weight="700", color=C["red"][0], anchor="end") +
      a.text(RX + 26, 356, "compareTo: 자리를 맞춰 1230 vs 1230", size=11.5, mono=True, weight="700") +
      a.text(RX + 26, 374, "→ 값이 같음", size=11, color=SUB) +
      a.text(RX + 350, 374, "0 (같음)", size=12.5, weight="700", color=C["green"][0], anchor="end") +
      a.text(RX + 26, 396, "HashSet은 equals, TreeSet은 compareTo를 써요", size=10.5, color=SUB), show=[3])

# ④ 덧셈: 자리 맞춤
a.add(a.text(RX + 26, 214, "scale을 큰 쪽(3)으로 맞춰서", size=11, color=SUB) +
      a.text(RX + 26, 240, "\u00a0\u00a012300 × 10⁻³\u00a0\u00a0(12.300)", size=12, mono=True, weight="700") +
      a.text(RX + 26, 264, "+\u00a0\u00a0\u00a0\u00a0\u00a05 × 10⁻³\u00a0\u00a0(\u00a00.005)", size=12, mono=True, weight="700") +
      a.rect(RX + 26, 274, 220, 1.5, TEXT, None, rx=0, sw=0) +
      a.text(RX + 26, 296, "\u00a0\u00a012305 × 10⁻³", size=12, mono=True, weight="700"), show=[4])
a.add(bd(316, "c", "12305", "3", "12.305", color="green", note="정수끼리 더했으니 오차가 없어요"), show=[4])

# ⑤ 반올림
a.add(bd(Y1, "c", "12305", "3", "12.305", color="green"), show=[5])
a.add(bd(220, "UP", "1231", "2", "12.31", note="HALF_UP: 5는 올림 → 12.31") +
      bd(300, "EV", "1230", "2", "12.30", note="HALF_EVEN: 정확히 가운데면 짝수 쪽 → 앞자리 0이 짝수라 12.30"), show=[5])
a.add(a.text(RX + 26, 400, "업무 규칙(세금·이자)에 맞는 모드를 명시해야 해요", size=11, color=C["orange"][0], weight="700"), show=[5])

# ⑥ double 생성자
a.add(a.rect(RX + 14, 134, 348, 104, "#FFFFFF", C["red"][0], rx=8, sw=1.5) +
      a.text(RX + 26, 156, "new BigDecimal(0.1)", size=12, mono=True, weight="700", color=C["red"][0]) +
      a.text(RX + 26, 178, "0.1000000000000000055511151231", size=11.5, mono=True) +
      a.text(RX + 26, 196, "\u00a0\u00a0257827021181583404541015625", size=11.5, mono=True) +
      a.text(RX + 26, 222, "정수 55자리, scale 55 — double의 실제 이진 값", size=10.5, color=SUB), show=[6])
a.add(bd(254, "v", "1", "1", "0.1", color="green", note="valueOf(0.1)·new BigDecimal(\"0.1\") — 우리가 뜻한 0.1"), show=[6])
a.add(a.text(RX + 26, 360, "double을 거치는 순간 오차가 이미 들어가 있어요 (03-07)", size=11, color=C["red"][0], weight="700"), show=[6])

# ⑦ 나눗셈
a.add(a.rect(RX + 14, 134, 348, 78, C["red"][1], C["red"][0], rx=8, sw=1.5) +
      a.text(RX + 26, 156, "1 ÷ 3 = 0.33333…", size=12, mono=True, weight="700") +
      a.text(RX + 26, 176, "ArithmeticException:", size=11, mono=True, weight="700", color=C["red"][0]) +
      a.text(RX + 26, 196, "Non-terminating decimal expansion", size=11, mono=True, color=C["red"][0]), show=[7])
a.add(bd(232, "r", "3333", "4", "0.3333", color="green", note="divide(THREE, 4, HALF_UP) — 자릿수와 반올림을 정해 주면 OK"), show=[7])
a.add(a.text(RX + 26, 340, "정확히 표현할 수 없으면 \"어디서 자를지\"를", size=11, color=SUB) +
      a.text(RX + 26, 358, "프로그래머가 정해야 해요", size=11, color=SUB), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("07-13_bigdecimal.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
