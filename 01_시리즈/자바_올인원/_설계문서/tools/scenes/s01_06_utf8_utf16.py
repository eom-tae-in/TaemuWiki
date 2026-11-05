"""01-06 문자 인코딩 — 'A', '가', '😀' → 코드 포인트 → UTF-8 바이트 / UTF-16(char) 단위
바이트 값은 JDK 25 실행 결과(getBytes(UTF_8), getBytes(UTF_16BE)) 그대로"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED, esc  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "글자 → 번호 → 바이트", "UTF-8과 UTF-16(자바 char)",
         "A, 가, 😀에는 유니코드 번호 U+0041, U+AC00, U+1F600이 있다. UTF-8은 번호 크기에 따라 1·3·4바이트로, "
         "UTF-16은 2바이트 단위로 적고 U+FFFF를 넘는 😀는 서로게이트 쌍 D83D DE00 두 단위가 된다. "
         "자바 char는 UTF-16 한 단위라서 \"😀\".length()는 2다.",
         scenes=[(3.5, "① 모든 글자에는 유니코드 번호(코드 포인트)가 있어요"),
                 (4.0, "② UTF-8: 번호가 작으면 짧게, 크면 길게 — A 1, 가 3, 😀 4바이트"),
                 (4.5, "③ '가'를 UTF-8로: 번호의 비트를 정해진 틀에 나눠 담아요"),
                 (4.0, "④ UTF-16(자바 char): 대부분 2바이트, 😀는 char 2개(서로게이트 쌍)"),
                 (4.5, "⑤ 그래서 \"😀\".length()는 2 — 글자 수가 아니라 char 개수예요")])

COLS = [("A", "U+0041", ["41"], ["0041"]),
        ("가", "U+AC00", ["EA", "B0", "80"], ["AC00"]),
        ("😀", "U+1F600", ["F0", "9F", "98", "80"], ["D83D", "DE00"])]
CW = 240
for k, (glyph, cp, u8, u16) in enumerate(COLS):
    x0 = 24 + k * (CW + 16)
    a.static(a.panel(x0, 62, CW, 236))
    a.static(a.text(x0 + CW / 2, 120, glyph, size=46, anchor="middle", weight="700"))
    a.add(a.badge(x0 + CW / 2 - 40, 136, cp, color="yellow", size=13), show=[1, 2, 3, 4, 5])
    # UTF-8
    a.add(a.text(x0 + 14, 186, f"UTF-8 · {len(u8)}바이트", size=12, color=C["blue"][0], weight="700"), show=[2, 3, 4, 5])
    bw = 44
    total = len(u8) * bw + (len(u8) - 1) * 4
    bx = x0 + (CW - total) / 2
    boxes = "".join(a.box(bx + i * (bw + 4), 194, bw, 28, "blue", b, size=13, bold=True) for i, b in enumerate(u8))
    a.add(boxes, show=[2, 3, 4, 5])
    # UTF-16
    a.add(a.text(x0 + 14, 248, f"UTF-16 · char {len(u16)}개 ({len(u16) * 2}바이트)", size=12, color=C["purple"][0], weight="700"),
          show=[4, 5])
    uw = 84
    total = len(u16) * uw + (len(u16) - 1) * 6
    ux = x0 + (CW - total) / 2
    hl = (k == 2)
    units = "".join(a.box(ux + i * (uw + 6), 256, uw, 28, "purple", u, size=13, bold=True) for i, u in enumerate(u16))
    a.add(units, show=[4, 5])
    if hl:
        a.add(a.rect(ux - 5, 251, total + 10, 38, "none", C["red"][0], rx=7, sw=2.2), show=[5])

# 아래 설명 판
a.static(a.panel(24, 310, 752, 160))
# ① 번호 설명
a.add(a.text(44, 344, "유니코드 = 전 세계 글자에 붙인 번호표 (U+0000 ~ U+10FFFF, 약 111만 자리)", size=13.5, weight="700"), show=[1])
a.add(a.text(44, 374, "'가'는 U+AC00 = 10진수 44,032번, '😀'는 U+1F600 = 128,512번 글자예요", size=12.5, color=SUB), show=[1])
a.add(a.text(44, 404, "번호를 정하는 것(유니코드)과, 번호를 바이트로 적는 규칙(인코딩: UTF-8, UTF-16 …)은 따로예요", size=12.5, color=SUB), show=[1])
# ② UTF-8 길이 규칙 표
rows = [("U+0000 ~ U+007F", "1바이트", "영문·숫자 (ASCII와 똑같음)"),
        ("U+0080 ~ U+07FF", "2바이트", "라틴 확장, 그리스·키릴 문자 …"),
        ("U+0800 ~ U+FFFF", "3바이트", "한글·한자·일본 문자 대부분"),
        ("U+10000 ~ U+10FFFF", "4바이트", "이모지, 옛 문자 …")]
a.add(a.text(44, 336, "UTF-8 길이 규칙", size=12.5, color=MUTED, weight="700"), show=[2])
for i, (r, n, ex) in enumerate(rows):
    y = 364 + i * 26
    a.add(a.text(44, y, r, size=12.5, mono=True) + a.text(250, y, n, size=12.5, weight="700", color=C["blue"][0])
          + a.text(330, y, ex, size=12.5, color=SUB), show=[2])
# ③ '가' 비트 나누기
a.add(a.text(44, 336, "'가' = U+AC00 → 2진수 16비트로 쓰면", size=12.5, color=MUTED, weight="700"), show=[3])
a.add(a.text(60, 366, "1010  110000  000000", size=16, mono=True, weight="700", color=C["blue"][0]), show=[3])
a.add(a.text(300, 366, "← 4 · 6 · 6비트로 나눠요", size=12, color=SUB), show=[3])

def seg(x, y, parts):
    out = ""
    for txt, col in parts:
        out += f'<text x="{x}" y="{y}" font-size="16" class="m" font-weight="700" fill="{col}">{esc(txt)}</text>'
        x += len(txt) * 9.7
    return out

g, b = "#ADB5BD", C["blue"][0]
a.add(a.text(44, 404, "3바이트 틀", size=12, color=SUB) +
      seg(130, 404, [("1110", g), ("xxxx", "#868E96"), ("  ", g), ("10", g), ("xxxxxx", "#868E96"), ("  ", g), ("10", g), ("xxxxxx", "#868E96")]),
      show=[3])
a.add(a.text(44, 438, "채우면", size=12, color=SUB) +
      seg(130, 438, [("1110", g), ("1010", b), ("  ", g), ("10", g), ("110000", b), ("  ", g), ("10", g), ("000000", b)]) +
      a.text(470, 438, "→  EA  B0  80", size=16, mono=True, weight="700"), show=[3])
a.add(a.text(470, 404, "회색 = 틀(몇 바이트짜리인지 표시)", size=11.5, color=MUTED), show=[3])
# ④ 서로게이트
a.add(a.text(44, 336, "UTF-16: U+FFFF까지는 번호 그대로 2바이트(char 1개)", size=12.5, color=MUTED, weight="700"), show=[4])
a.add(a.text(44, 368, "😀 U+1F600은 2바이트를 넘어요 → 0x10000을 빼고 남은 20비트를 10비트씩 둘로", size=13, weight="700"), show=[4])
a.add(a.text(60, 400, "1F600 − 10000 = F600  →  위 10비트 03D, 아래 10비트 200", size=13, mono=True, color=SUB), show=[4])
a.add(a.text(60, 430, "D800 + 03D = D83D  ·  DC00 + 200 = DE00   → 서로게이트 쌍", size=13, mono=True, weight="700", color=C["purple"][0]), show=[4])
# ⑤ length
a.add(a.text(44, 340, "자바 String은 char(UTF-16 단위)를 세요", size=12.5, color=MUTED, weight="700"), show=[5])
lines = [('"A".length()', "1"), ('"가".length()', "1"), ('"😀".length()', "2   ← 눈에는 한 글자"),
         ('"😀".codePointCount(0, 2)', "1   ← 코드 포인트 수")]
for i, (code, val) in enumerate(lines):
    y = 370 + i * 24
    a.add(a.text(60, y, code, size=13.5, mono=True) + a.text(330, y, "= " + val, size=13.5, mono=True, weight="700",
                                                             color=C["red"][0] if i == 2 else TEXT), show=[5])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-06_utf8-utf16.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
