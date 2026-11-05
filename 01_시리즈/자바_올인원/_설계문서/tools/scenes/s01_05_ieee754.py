"""01-05 IEEE 754 — 0.1을 2진수로 바꾸면 끝없이 반복 → 52비트에서 반올림 → 오차 → 0.1 + 0.2 ≠ 0.3
비트와 값은 JDK 25 실행 결과(Double.doubleToRawLongBits, new BigDecimal(double), Math.nextUp/nextDown) 그대로"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "0.1은 왜 정확히 저장되지 않을까?", "IEEE 754 double (64비트)",
         "0.1에 2를 계속 곱해 정수 부분을 떼면 0.2로 돌아와 0011이 끝없이 반복된다. double은 부호 1비트, 지수 11비트, "
         "가수 52비트로 1.xxx × 2^n 꼴을 담으므로 52비트에서 반올림해 자른다. 그래서 저장된 0.1은 "
         "0.1000000000000000055511…로 조금 크고, 0.1 + 0.2의 결과는 0.3에 가장 가까운 double의 바로 다음 칸에 떨어진다.",
         scenes=[(3.0, "① 0.1을 2진수로: 2를 곱해서 정수 부분을 하나씩 떼어 내요"),
                 (3.0, "② 0.2로 돌아왔어요 → 0011이 끝없이 반복돼요 (10진수의 1/3처럼)"),
                 (4.0, "③ double은 1.xxx × 2ⁿ 꼴로 담아요: 부호 1 + 지수 11 + 가수 52비트"),
                 (3.5, "④ 가수는 52비트뿐이라 반올림해서 잘라요 → 끝이 …1010"),
                 (3.5, "⑤ 그래서 저장된 0.1은 진짜 0.1보다 아주 조금 커요"),
                 (4.5, "⑥ 0.1 + 0.2는 '0.3에 가장 가까운 double'의 바로 다음 칸에 떨어져요")])

# ── 왼쪽 위: 0.1 → 2진수 ───────────────────────────────────────────
a.static(a.panel(24, 60, 372, 238))
a.add(a.text(38, 80, "0.1을 2진수로 (× 2 하고 정수 부분 떼기)", size=12.5, color=MUTED, weight="700"), show=[1, 2])
a.add(a.text(38, 80, "0.1이 담긴 double 읽기", size=12.5, color=MUTED, weight="700"), show=[3, 4, 5, 6])
STEPS = [("0.1 × 2 = 0.2", "0"), ("0.2 × 2 = 0.4", "0"), ("0.4 × 2 = 0.8", "0"),
         ("0.8 × 2 = 1.6", "1"), ("0.6 × 2 = 1.2", "1"), ("0.2 × 2 = 0.4", "0")]
for i, (expr, bit) in enumerate(STEPS):
    y = 102 + i * 26
    a.add(a.text(44, y, expr, size=13, mono=True, color=TEXT if i < 5 else C["red"][0]), show=[1, 2])
    a.add(a.text(220, y, "→ " + bit, size=13, mono=True, weight="700"), show=[1, 2])
a.add(a.rect(36, 102 + 4 * 26 + 8, 348, 26, "none", C["red"][0], rx=5, sw=1.4, dash="4 3"), show=[2])
a.add(a.text(262, 102 + 5 * 26, "← 처음의 0.2로 돌아옴!", size=11.5, color=C["red"][0], weight="700"), show=[2])
a.add(a.text(44, 276, "0.1 = 0.0", size=14, mono=True, weight="700"), show=[1, 2])
a.add(a.text(125, 276, "0011", size=14, mono=True, weight="700", color=C["red"][0]) +
      a.text(165, 276, "0011 0011 0011 …", size=14, mono=True, weight="700", color=C["red"][0]), show=[2])
a.add(a.text(125, 276, "0011 0…", size=14, mono=True, weight="700"), show=[1])
# 같은 판넬 자리에 장면 ③~⑥: 지수·가수 해석
a.add(a.rect(25, 85, 370, 212, "#FFFFFF"), show=[3, 4, 5, 6])
dec = [("부호 0", "→ 양수", TEXT),
       ("지수 01111111011 = 1019", "→ 1019 − 1023 = −4", C["purple"][0]),
       ("가수 1.1001 1001 1001 …₂", "→ 약 1.6 (앞의 1은 저장 안 함)", C["blue"][0]),
       ("값 = 1.6 × 2⁻⁴", "= 1.6 ÷ 16 = 0.1 (근삿값)", TEXT)]
for i, (l1, l2, col) in enumerate(dec):
    y = 106 + i * 46
    a.add(a.text(44, y, l1, size=12.5, mono=True, weight="700", color=col), show=[3, 4, 5, 6])
    a.add(a.text(60, y + 19, l2, size=12, color=SUB), show=[3, 4, 5, 6])

# ── 오른쪽 위: 비교 / 설명 ─────────────────────────────────────────
a.static(a.panel(408, 60, 368, 238))
a.add(a.text(422, 80, "10진수에도 같은 일이 있어요", size=12.5, color=MUTED, weight="700"), show=[1, 2])
a.add(a.text(430, 120, "1 ÷ 3 = 0.3333333…", size=16, mono=True, weight="700"), show=[1, 2])
a.add(a.text(430, 150, "→ 10진수 칸이 유한하면 정확히 못 적어요", size=12.5, color=SUB), show=[1, 2])
a.add(a.text(430, 196, "1 ÷ 10 = 0.0001100110011…₂", size=15, mono=True, weight="700", color=C["red"][0]), show=[2])
a.add(a.text(430, 226, "→ 2진수에서는 0.1이 바로 그런 수예요", size=12.5, color=SUB), show=[2])
a.add(a.text(430, 256, "(분모가 2의 거듭제곱인 수만 딱 떨어져요)", size=11.5, color=MUTED), show=[2])
a.add(a.text(422, 80, "double = (−1)^부호 × 1.가수 × 2^(지수−1023)", size=12.5, color=MUTED, weight="700"), show=[3, 4])
a.add(a.text(430, 122, "과학적 표기법의 2진수 버전이에요", size=13, color=SUB), show=[3, 4])
a.add(a.text(430, 150, "6.02 × 10²³ 처럼 '숫자 몇 자리 × 거듭제곱'", size=12.5, color=SUB), show=[3, 4])
a.add(a.text(430, 186, "가수 52비트 + 숨은 1비트 = 53비트", size=13, weight="700", color=C["blue"][0]), show=[3, 4])
a.add(a.text(430, 212, "≈ 10진수 15~17자리 정밀도", size=12.5, color=SUB), show=[3, 4])
a.add(a.text(430, 248, "지수 11비트 → 약 10⁻³⁰⁸ ~ 10³⁰⁸", size=12.5, color=SUB), show=[3, 4])
a.add(a.text(422, 80, "저장된 값을 10진수로 정확히 펼치면", size=12.5, color=MUTED, weight="700"), show=[5, 6])
a.add(a.text(430, 116, "0.1 →", size=12.5, color=SUB), show=[5, 6])
a.add(a.text(430, 138, "0.1000000000000000055511151…", size=13, mono=True, weight="700", color=C["red"][0]), show=[5, 6])
a.add(a.text(430, 170, "0.2 →", size=12.5, color=SUB), show=[5, 6])
a.add(a.text(430, 192, "0.2000000000000000111022302…", size=13, mono=True, weight="700", color=C["red"][0]), show=[5, 6])
a.add(a.text(430, 224, "0.3 →", size=12.5, color=SUB), show=[5, 6])
a.add(a.text(430, 246, "0.2999999999999999888977697…", size=13, mono=True, weight="700", color=C["blue"][0]), show=[5, 6])
a.add(a.text(430, 278, "둘은 조금 크고, 0.3은 조금 작아요", size=12, color=SUB), show=[5, 6])

# ── 가운데: 64비트 띠 ──────────────────────────────────────────────
BITS = "0" + "01111111011" + "1001100110011001100110011001100110011001100110011010"
X0, Y0, BW, BH = 24, 336, 752 / 64, 30
labels = [(0, 1, "부호", "gray"), (1, 12, "지수 11비트", "purple"), (12, 64, "가수(소수 부분) 52비트", "blue")]
for s, e, lab, col in labels:
    x = X0 + s * BW
    yy = Y0 - 26 if s == 0 else Y0 - 8
    a.add(a.text(x, yy, lab, size=11.5, color=C[col][0], weight="700"), show=[3, 4, 5, 6])
a.add(f'<line x1="{X0 + BW / 2:.1f}" y1="{Y0 - 22}" x2="{X0 + BW / 2:.1f}" y2="{Y0 - 2}" stroke="{C["gray"][0]}" stroke-width="1.2"/>', show=[3, 4, 5, 6])
# 장면 ①②: 빈 칸 64개 예고
ghost = ""
for i in range(64):
    ghost += a.rect(round(X0 + i * BW, 2), Y0, round(BW - 1, 2), BH, "#F1F3F5", "#D6D2C8", rx=2, sw=0.8)
a.add(ghost, show=[1, 2])
a.add(a.text(X0, Y0 - 8, "double이 가진 칸은 64개뿐이에요", size=12, color=MUTED, weight="700"), show=[1, 2])
a.add(a.text(X0, Y0 + 56, "끝없이 반복되는 0011…을 64칸에 어떻게 담을까요?", size=13, color=SUB, weight="700"), show=[2])
strip = ""
for i, ch in enumerate(BITS):
    col = "gray" if i == 0 else ("purple" if i < 12 else "blue")
    line, fill = C[col]
    x = X0 + i * BW
    strip += a.rect(round(x, 2), Y0, round(BW - 1, 2), BH, fill, line, rx=2, sw=0.8)
    strip += a.text(round(x + BW / 2 - 0.5, 2), Y0 + 20, ch, size=10.5, anchor="middle", mono=True, weight="700")
a.add(strip, show=[3, 4, 5, 6])
# 마지막 4비트 강조와 자르기 설명
xl = X0 + 60 * BW
a.add(a.rect(round(xl - 1, 2), Y0 - 3, round(4 * BW + 1, 2), BH + 6, "none", C["yellow"][0], rx=3, sw=2.4), show=[4])
a.add(a.text(776, Y0 + 52, "자르기 전: … 1001 1001 | 1001 1001 1001 …  (영원히 계속)", size=12, anchor="end", mono=True, color=SUB), show=[4])
a.add(a.text(776, Y0 + 74, "자를 자리 뒤가 1001…(절반보다 큼) → 올림 → 끝이 …1010", size=12.5, anchor="end", weight="700", color=C["yellow"][0]), show=[4])
a.add(a.text(24, Y0 + 52, "16진수로 0x3FB999999999999A", size=12, mono=True, color=SUB), show=[3, 5])
a.add(a.text(24, Y0 + 74, "올림 때문에 진짜 0.1보다 약 5.55 × 10⁻¹⁸ 커요", size=12.5, weight="700", color=C["red"][0]), show=[5])

# ── 아래: 0.3 근처의 수직선 ────────────────────────────────────────
LY = 414
a.add(f'<line x1="60" y1="{LY}" x2="740" y2="{LY}" stroke="#ADB5BD" stroke-width="2"/>', show=[6])
TICKS = [(180, "0.29999999999999993…", None), (400, "0.29999999999999998…", "blue"), (620, "0.30000000000000004…", "red")]
for x, lab, col in TICKS:
    a.add(f'<line x1="{x}" y1="{LY - 9}" x2="{x}" y2="{LY + 9}" stroke="#6B7280" stroke-width="2"/>'
          + a.text(x, LY + 26, lab, size=11, anchor="middle", mono=True, color=SUB), show=[6])
a.add(f'<circle cx="400" cy="{LY}" r="7" fill="{C["blue"][0]}"/>' +
      a.text(400, LY - 16, "0.3을 적으면 여기", size=12, anchor="middle", weight="700", color=C["blue"][0]), show=[6])
a.add(f'<circle cx="620" cy="{LY}" r="7" fill="{C["red"][0]}"/>' +
      a.text(620, LY - 16, "0.1 + 0.2는 여기", size=12, anchor="middle", weight="700", color=C["red"][0]), show=[6])
a.add(a.text(510, LY + 50, "↔ 이웃한 두 칸 사이에는 double이 하나도 없어요 (간격 ≈ 5.55 × 10⁻¹⁷)", size=11.5, anchor="middle", color=MUTED), show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-05_ieee754.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
