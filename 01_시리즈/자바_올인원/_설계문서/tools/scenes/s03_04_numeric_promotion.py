"""03-04 형변환 — 수치 승격(byte + byte = int)과 좁히기 캐스팅을 비트 칸으로"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 440
a = Anim(W, H, "수치 승격과 캐스팅", "byte + byte는 왜 int일까?",
         "byte 두 개를 더하면 자바는 먼저 둘 다 32비트 int로 넓힌 뒤 int 덧셈을 해요. 결과가 int라서 byte 칸에 그냥 넣으면 "
         "컴파일 오류가 나고, (byte)로 캐스팅하면 위쪽 24비트를 잘라 아래 8비트만 남겨요. 10+20=30은 그대로지만, "
         "100+100=200은 아래 8비트 11001000이 부호 있는 byte로 -56이 돼요.",
         scenes=[(2.5, "① byte a = 10, b = 20 — 8비트 칸 두 개"),
                 (3.0, "② 더하기 전에 둘 다 int(32비트)로 넓혀요 — 수치 승격 (앞을 0으로 채워요)"),
                 (2.5, "③ int끼리 더해요(iadd) → 결과도 int 30"),
                 (3.0, "④ int 결과를 byte 칸에 그냥 넣으면? → 컴파일 오류"),
                 (3.0, "⑤ (byte)로 캐스팅 → 위 24비트를 잘라내요. 30은 8비트에 들어가니 그대로"),
                 (2.5, "⑥ 이번엔 100 + 100 = 200 — int로는 문제없어요"),
                 (3.0, "⑦ (byte)로 자르면 맨 앞 비트가 1 → 부호 비트로 읽혀 -56! 값이 바뀌어요")])

CW, CH = 18, 24          # 칸 크기
X0 = 118                 # 32칸의 왼쪽 끝

def cx(k):               # k: 0(맨 왼쪽, 최상위 비트) ~ 31
    return X0 + k * 20 + (k // 8) * 6

def bits(v, n):
    return format(v & ((1 << n) - 1), f"0{n}b")

def row(y, value, width, color, start=None, hl_prefix=0, faded=False):
    """width 비트를 32칸 기준 오른쪽 정렬로 그려요. hl_prefix: 앞쪽 몇 칸을 노랗게."""
    s = bits(value, width)
    start = 32 - width if start is None else start
    out = ""
    for i, ch in enumerate(s):
        k = start + i
        col = "yellow" if i < hl_prefix else color
        line, fill = C[col]
        if faded:
            line, fill = C["gray"][0], "#F8F9FA"
        out += a.rect(cx(k), y, CW, CH, fill, line, rx=3, sw=1.1)
        out += a.text(cx(k) + CW / 2, y + 17, ch, size=12.5, anchor="middle", mono=True,
                      color=MUTED if faded else TEXT, weight="700" if not faded else None)
    return out

def label(y, s, sub=None):
    out = a.text(20, y + 16, s, size=12.5, weight="700", mono=True)
    if sub:
        out += a.text(20, y + 32, sub, size=10.5, color=MUTED)
    return out

# ── 코드 줄 ───────────────────────────────────────────────
a.static(a.rect(20, 58, 760, 44, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "byte a = 10, b = 20;", 2: "byte a = 10, b = 20;   … a + b",
        3: "byte a = 10, b = 20;   int sum = a + b;  // 30",
        4: "byte c = a + b;        // ❌ 컴파일 오류",
        5: "byte c = (byte) (a + b);   // 30",
        6: "int sum = 100 + 100;   // 200",
        7: "byte c = (byte) (100 + 100);   // ?"}
for sc, code in CODE.items():
    a.add(a.text(36, 86, code, size=14, mono=True, weight="700"), show=[sc])

# 비트 번호 눈금
a.static(a.text(cx(0), 128, "31", size=10, color=MUTED, mono=True) +
         a.text(cx(24), 128, "7", size=10, color=MUTED, mono=True) +
         a.text(cx(31) + 4, 128, "0", size=10, color=MUTED, mono=True) +
         a.text(cx(8) + 40, 128, "← 위쪽(큰 자리)            아래쪽(작은 자리) →", size=10.5, color=MUTED))

YA, YB, YR, YC = 140, 184, 248, 330

# ① byte 두 개
a.add(label(YA, "a", "byte 10") + row(YA, 10, 8, "blue"), show=[1])
a.add(label(YB, "b", "byte 20") + row(YB, 20, 8, "blue"), show=[1])
# ②~⑤ int로 넓힌 모습
a.add(label(YA, "a → int", "10") + row(YA, 10, 32, "blue", hl_prefix=24), show=[2])
a.add(label(YB, "b → int", "20") + row(YB, 20, 32, "blue", hl_prefix=24), show=[2])
a.add(label(YA, "a → int", "10") + row(YA, 10, 32, "blue"), show=[3, 4, 5])
a.add(label(YB, "b → int", "20") + row(YB, 20, 32, "blue"), show=[3, 4, 5])
a.add(a.text(cx(4), YB + 50, "새로 채운 24비트(양수라 0) — 값은 그대로", size=11.5, color=C["yellow"][0], weight="700"), show=[2])
# ③ 합
a.add(label(YR, "a + b", "int 30") + row(YR, 30, 32, "orange"), show=[3, 4])
# ④ 오류
a.add(a.box(X0, YC, 560, 34, "red", "error: incompatible types: possible lossy conversion from int to byte", size=12, bold=True), show=[4])
# ⑤ 자르기
a.add(label(YR, "a + b", "int 30") + row(YR, 30, 32, "orange", faded=False), show=[5])
a.add(row(YR, 0, 24, "gray", start=0, faded=True), show=[5])
a.add(a.rect(cx(0) - 4, YR - 4, cx(23) + CW - cx(0) + 8, CH + 8, "none", C["red"][0], rx=6, sw=2, dash="5 4") +
      a.text(cx(6), YR + 46, "✂ 잘라 버림", size=12, color=C["red"][0], weight="700"), show=[5])
a.add(label(YC, "c", "byte 30 ✓") + row(YC, 30, 8, "green"), show=[5])
# ⑥ 100 + 100
a.add(label(YA, "100 → int") + row(YA, 100, 32, "blue"), show=[6, 7])
a.add(label(YB, "100 → int") + row(YB, 100, 32, "blue"), show=[6, 7])
a.add(label(YR, "합", "int 200") + row(YR, 200, 32, "orange"), show=[6])
a.add(a.text(cx(8), YR + 50, "int 200 = 0000…0000 1100 1000 (int로는 멀쩡한 양수)", size=11.5, color=SUB), show=[6])
# ⑦ 잘라서 -56
a.add(label(YR, "합", "int 200") + row(YR, 200, 32, "orange"), show=[7])
a.add(row(YR, 0, 24, "gray", start=0, faded=True), show=[7])
a.add(a.rect(cx(0) - 4, YR - 4, cx(23) + CW - cx(0) + 8, CH + 8, "none", C["red"][0], rx=6, sw=2, dash="5 4"), show=[7])
a.add(label(YC, "c", "byte -56 ⚠") + row(YC, 200, 8, "red"), show=[7])
a.add(a.path_arrow(f"M {cx(23)} {YC + 12} L {cx(24) - 4} {YC + 12}", "red", sw=1.6) +
      a.text(cx(23) - 6, YC + 8, "맨 앞 1 = 부호 비트 → 음수", size=12, color=C["red"][0], weight="700", anchor="end") +
      a.text(cx(23) - 6, YC + 26, "-128 + 64 + 8 = -56", size=12, mono=True, color=SUB, anchor="end"), show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("03-04_numeric-promotion.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
