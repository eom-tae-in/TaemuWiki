"""07-05 문자열 연결의 진화 — 같은 + 한 줄이 JDK 8까지는 StringBuilder 코드로, JDK 9부터는 invokedynamic 한 줄로 바뀌는 과정"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "문자열 연결의 진화", "JDK 8까지는 StringBuilder 여러 줄로, JDK 9부터는 invokedynamic 한 줄로 컴파일돼요",
         "소스의 \"id=\" + id + \", name=\" + name 한 줄을 JDK 5~8의 javac는 new StringBuilder, append 네 번, toString 호출로 번역했어요. "
         "StringBuilder는 기본 16칸 버퍼로 시작해서 \"id=7, name=\"까지 담고, 14글자 이름을 더하려면 칸이 모자라 34칸 버퍼를 새로 만들고 기존 내용을 복사해요. "
         "toString은 다시 정확한 크기의 배열을 만들어 한 번 더 복사해요. 배열 세 개를 만들고 두 번 복사한 셈이에요. "
         "JDK 9부터 javac는 invokedynamic 명령 하나와 조각 설계도 \"id=\\u0001, name=\\u0001\", 인자 두 개만 남겨요. "
         "처음 실행될 때 한 번 StringConcatFactory가 이 모양에 맞는 코드를 만들어 호출 지점에 연결하고, "
         "그 뒤로는 매번 전체 길이와 인코딩을 먼저 계산해 정확한 크기의 byte 배열을 한 번만 만들고, 뒤에서부터 채운 뒤 복사 없이 String으로 감싸요.",
         scenes=[(2.8, "① 소스 한 줄 — id=7, name=\"taein.kim@shop\"(14글자)"),
                 (3.0, "② JDK 5~8의 javac: StringBuilder를 만들고 append 네 번, toString 한 번"),
                 (3.0, "③ 기본 16칸 버퍼에 \"id=7, name=\"(11글자)까지 담아요"),
                 (3.2, "④ 이름 14글자가 안 들어가요 → 34칸 버퍼를 새로 만들고 기존 내용을 복사"),
                 (3.0, "⑤ toString()이 정확한 크기의 배열을 또 만들어 복사 — 배열 3개, 복사 2번"),
                 (3.2, "⑥ JDK 9+의 javac: invokedynamic 한 줄 + 조각 설계도 + 인자 2개만 남겨요"),
                 (3.2, "⑦ 처음 실행될 때 딱 한 번: 이 모양 전용 코드를 만들어 호출 지점에 연결해요"),
                 (3.4, "⑧ 매번: 길이·인코딩 먼저 계산 → 배열 1개만 할당 → 채우기 → 복사 없이 String")])

# ── 소스 패널 ────────────────────────────────────────────────────────
a.static(a.rect(20, 92, 760, 58, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 114, "소스", size=12, weight="700", color=SUB) +
         a.text(34, 138, 'String s = "id=" + id + ", name=" + name;', size=14, mono=True, weight="700") +
         a.text(766, 138, "id = 7,  name = \"taein.kim@shop\"", size=12, mono=True, color=SUB, anchor="end"))
a.add(a.rect(26, 120, 380, 26, "none", C["yellow"][0], rx=6, sw=2), show=[1])

# ── 왼쪽: JDK 5~8 ───────────────────────────────────────────────────
LX, LY, LW, LH = 20, 162, 372, 338
a.static(a.rect(LX, LY, LW, LH, C["gray"][1], C["gray"][0], rx=10, sw=1.2) +
         a.text(LX + 14, LY + 22, "JDK 5 ~ 8 (javac가 직접 번역)", size=12.5, weight="700", color=SUB))
BC = ["new StringBuilder()          // 16칸",
      '.append("id=")',
      ".append(id)",
      '.append(", name=")',
      ".append(name)",
      ".toString()"]
for i, line in enumerate(BC):
    a.add(a.text(LX + 16, LY + 50 + i * 18, line.replace("  ", "\u00a0\u00a0"), size=11.5, mono=True, weight="700"),
          show=[2, 3, 4, 5, 6, 7, 8])
a.add(a.rect(LX + 8, LY + 36, LW - 16, 112, "none", C["yellow"][0], rx=6, sw=2), show=[2])

def bar(x, y, cap, used, text, state="normal", px=9.4):
    w = cap * px
    if state == "garbage":
        line, fill, tc = C["red"][0], C["red"][1], MUTED
    else:
        line, fill, tc = C["orange"][0], "#FFFFFF", TEXT
    out = a.rect(x, y, w, 26, fill, line, rx=4, sw=1.4, dash="4 3" if state == "garbage" else None)
    if state != "garbage":
        out += a.rect(x + 1, y + 1, used * px - 2, 24, C["orange"][1], None, rx=3, sw=0)
    out += a.text(x + 6, y + 18, text, size=11, mono=True, color=tc, weight="700")
    return out

BX = LX + 16
B1Y, B2Y, B3Y = LY + 170, LY + 214, LY + 262
a.add(a.text(BX, B1Y - 6, "버퍼 16칸", size=10.5, color=SUB), show=[3, 4, 5, 6, 7, 8])
a.add(bar(BX, B1Y, 16, 11, "id=7, name="), show=[3])
a.add(bar(BX, B1Y, 16, 11, "id=7, name=", "garbage") +
      a.text(BX + 16 * 9.4 + 8, B1Y + 18, "버려짐", size=10.5, color=C["red"][0], weight="700"), show=[4, 5, 6, 7, 8])
a.add(a.text(BX + 34 * 9.4, B2Y - 6, "버퍼 34칸 (16×2+2)", size=10.5, color=SUB, anchor="end"), show=[4, 5, 6, 7, 8])
a.add(bar(BX, B2Y, 34, 25, "id=7, name=taein.kim@shop"), show=[4])
a.add(bar(BX, B2Y, 34, 25, "id=7, name=taein.kim@shop", "garbage"), show=[5, 6, 7, 8])
a.add(a.arrow(BX + 110, B1Y + 27, BX + 110, B2Y - 2, "red", sw=1.6) +
      a.text(BX + 118, B1Y + 41, "복사 ①", size=10.5, color=C["red"][0], weight="700"), show=[4])
a.add(a.text(BX, B3Y - 6, "String의 byte[25]", size=10.5, color=SUB), show=[5, 6, 7, 8])
a.add(bar(BX, B3Y, 25, 25, "id=7, name=taein.kim@shop"), show=[5, 6, 7, 8])
a.add(a.arrow(BX + 200, B2Y + 27, BX + 200, B3Y - 2, "red", sw=1.6) +
      a.text(BX + 208, B2Y + 40, "복사 ②", size=10.5, color=C["red"][0], weight="700"), show=[5])
a.add(a.text(LX + 16, LY + LH - 12, "배열 3개 할당 · 복사 2번", size=12, weight="700", color=C["red"][0]), show=[5, 6, 7, 8])

# ── 오른쪽: JDK 9+ ──────────────────────────────────────────────────
RX, RY, RW, RH = 408, 162, 372, 338
a.static(a.rect(RX, RY, RW, RH, C["purple"][1], C["purple"][0], rx=10, sw=1.2) +
         a.text(RX + 14, RY + 22, "JDK 9+ (invokedynamic, JEP 280)", size=12.5, weight="700", color=C["purple"][0]))
a.add(a.text(RX + 16, RY + 50, "invokedynamic makeConcatWithConstants", size=11.5, mono=True, weight="700") +
      a.rect(RX + 16, RY + 60, 236, 26, "#FFFFFF", C["purple"][0], rx=5, sw=1.2) +
      a.text(RX + 24, RY + 78, '"id=\\u0001, name=\\u0001"', size=11.5, mono=True) +
      a.text(RX + 262, RY + 78, "← 설계도", size=10.5, color=SUB) +
      a.text(RX + 16, RY + 106, "인자: (int 7, String name)", size=11.5, mono=True, color=SUB),
      show=[6, 7, 8])
a.add(a.rect(RX + 8, RY + 34, RW - 16, 82, "none", C["yellow"][0], rx=6, sw=2), show=[6])

# 부트스트랩
a.add(a.rect(RX + 16, RY + 128, 150, 44, "#FFFFFF", C["purple"][0], rx=7, sw=1.4) +
      a.text(RX + 26, RY + 146, "StringConcatFactory", size=11, mono=True, weight="700") +
      a.text(RX + 26, RY + 163, "처음 실행 때 1번", size=10.5, color=SUB) +
      a.arrow(RX + 168, RY + 150, RX + 196, RY + 150, "purple", sw=1.6) +
      a.rect(RX + 198, RY + 128, 158, 44, "#FFFFFF", C["green"][0], rx=7, sw=1.4) +
      a.text(RX + 208, RY + 146, "이 모양 전용 코드", size=11, weight="700") +
      a.text(RX + 208, RY + 163, "(int, String) → 호출 지점에 연결", size=10, color=SUB),
      show=[7, 8])
a.add(a.badge(RX + 290, RY + 120, "한 번만", "yellow", size=10.5), show=[7])

# 매번 실행
STEPS = ["① 길이 = 3 + 1 + 7 + 14 = 25, 모두 라틴-1",
         "② byte[25]를 딱 한 번 할당",
         "③ 뒤에서부터 조각·인자를 채움",
         "④ 복사 없이 그 배열로 String 생성"]
for i, st in enumerate(STEPS):
    a.add(a.text(RX + 16, RY + 198 + i * 20, st, size=11.5, weight="700" if i == 1 else None), show=[8])
a.add(bar(RX + 16, RY + 280, 25, 25, "id=7, name=taein.kim@shop"), show=[8])
a.add(a.text(RX + 16, RY + RH - 12, "배열 1개 할당 · 복사 0번", size=12, weight="700", color=C["green"][0]), show=[8])
a.add(a.text(RX + 16, RY + 210, "javac는 조각을 어떻게 합칠지 정하지 않아요", size=11, color=SUB) +
      a.text(RX + 16, RY + 230, "→ 방법은 실행 중 JVM(라이브러리)이 정해요", size=11, color=SUB), show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("07-05_string-concat.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
