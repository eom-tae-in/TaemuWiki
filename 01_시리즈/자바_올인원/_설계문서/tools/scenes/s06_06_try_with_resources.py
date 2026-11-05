"""06-06 try-with-resources — 자원은 연 순서의 반대로 catch보다 먼저 닫히고, 닫기 중 예외는 주 예외에 '억제됨'으로 붙는다"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "try-with-resources", "자원은 연 순서의 반대로, catch보다 먼저 닫혀요 — 닫기 중 예외는 사라지지 않고 '억제됨'으로 붙어요",
         "try 괄호 안에서 연결 A를 열고, 이어서 A로 문장 B를 열어요. 열린 자원은 순서대로 쌓여요. "
         "본문에서 B를 실행하다 예외 E1이 나면 본문은 그 자리에서 멈추고, catch로 가기 전에 자원부터 닫아요. "
         "닫는 순서는 연 순서의 반대라 B를 먼저 닫는데, B의 close가 예외 E2를 던지면 E2는 버려지지 않고 E1의 억제된 예외로 붙어요. "
         "이어서 A를 닫고, 그다음에야 catch가 E1을 받아요. getSuppressed()로 E2도 확인할 수 있어요. 마지막으로 finally가 실행돼요. "
         "옛날 방식인 try-finally로 닫았다면 E2가 E1을 덮어써서 진짜 원인 E1이 사라졌을 거예요.",
         scenes=[(2.6, "① try 괄호에서 A를 열어요 → 열린 자원 목록에 A"),
                 (2.6, "② 이어서 B를 열어요 → 목록 맨 위에 B"),
                 (3.0, "③ 본문에서 예외 E1 발생 → 본문은 그 자리에서 멈춰요"),
                 (3.4, "④ catch 전에 자원부터, 연 순서의 반대로 B부터 닫아요 — B.close()의 예외 E2는 E1에 '억제됨'으로"),
                 (2.8, "⑤ 이어서 A를 닫아요 → 열린 자원이 모두 정리됐어요"),
                 (3.2, "⑥ 이제 catch가 E1을 받아요 — e.getSuppressed()에 E2도 남아 있어요"),
                 (2.4, "⑦ 마지막으로 finally"),
                 (3.6, "⑧ 비교: try-finally로 직접 닫았다면 E2가 E1을 덮어써서 진짜 원인 E1이 사라져요 (06-03)")])

NB = " "
def code(s):
    return s.replace("  ", NB * 2)

# ── 코드 패널 ───────────────────────────────────────────────────────
a.static(a.rect(20, 96, 362, 404, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 118, "코드", size=12, weight="700", color=SUB))
CODE = ["try (Conn a = open(\"A\");",
        "     Stmt b = a.prepare(\"B\")) {",
        "  b.execute();",
        "  done();",
        "} catch (Exception e) {",
        "  log(e);",
        "} finally {",
        "  cleanupFlags();",
        "}"]
LY0, LDY = 150, 26
def ly(i):
    return LY0 + i * LDY
HL = {1: ([0], "yellow"), 2: ([1], "yellow"), 3: ([2], "red"), 6: ([4, 5], "green"), 7: ([6, 7], "yellow")}
for sc, (lines, color) in HL.items():
    for li in lines:
        a.add(a.rect(28, ly(li) - 17, 346, 24, C[color][1], C[color][0], rx=5, sw=1.1), show=[sc])
for i, line in enumerate(CODE):
    a.top(a.text(36, ly(i), code(line).replace(" ", NB) if line.startswith("     ") else code(line),
                 size=12.5, mono=True, weight="700" if line != "}" else None))
a.add(a.text(368, ly(3), "건너뜀", size=10.5, color=C["red"][0], weight="700", anchor="end"), show=[4, 5, 6, 7])
a.add(a.text(36, 400, "컴파일러가 숨은 close() 호출과", size=11.5, color=SUB) +
      a.text(36, 418, "addSuppressed()를 대신 써 줘요", size=11.5, color=SUB), show=[4, 5])

# ⑧ 비교용 옛 코드
OLD = ["Conn a = open(\"A\");",
       "try {",
       "  … E1 발생 …",
       "} finally {",
       "  a.close();   // E2 발생!",
       "}"]
a.add(a.rect(28, 372, 346, 120, C["gray"][1], C["gray"][0], rx=8, sw=1.1) +
      a.text(40, 390, "옛 방식 (try-finally)", size=11.5, weight="700", color=SUB) +
      "".join(a.text(40, 410 + i * 15, code(s), size=11, mono=True) for i, s in enumerate(OLD[:5])),
      show=[8])

# ── 자원 패널 ───────────────────────────────────────────────────────
a.static(a.rect(398, 96, 382, 196, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(410, 116, "🟦 열린 자원 (연 순서대로 쌓임)", size=12, weight="700", color=C["blue"][0]))
RX, RW, RH = 418, 342, 46
def ry(level):
    return 232 - level * 56

def res(level, label, right="", state="open"):
    y = ry(level)
    if state == "open":
        line, fill, rc = C["blue"][0], "#FFFFFF", TEXT
    elif state == "new":
        line, fill, rc = C["yellow"][0], C["yellow"][1], TEXT
    elif state == "closing_fail":
        line, fill, rc = C["red"][0], C["red"][1], C["red"][0]
    elif state == "closing_ok":
        line, fill, rc = C["green"][0], C["green"][1], C["green"][0]
    out = a.rect(RX, y, RW, RH, fill, line, rx=8, sw=1.6)
    out += a.text(RX + 14, y + 28, label, size=13, mono=True, weight="700")
    if right:
        out += a.text(RX + RW - 14, y + 28, right, size=12, weight="700", anchor="end", color=rc)
    return out

a.add(res(0, "A: Conn", "열림", "new"), show=[1])
a.add(res(0, "A: Conn"), show=[2, 3, 4])
a.add(res(0, "A: Conn", "close() ✓ 2번째", "closing_ok"), show=[5])
a.add(res(1, "B: Stmt", "열림", "new"), show=[2])
a.add(res(1, "B: Stmt", "본문에서 사용 중"), show=[3])
a.add(res(1, "B: Stmt", "close() ✗ 1번째 → E2", "closing_fail"), show=[4])
a.add(a.text(RX + RW / 2, 200, "모두 닫힘 — 비어 있어요", size=12.5, color=C["green"][0], weight="700", anchor="middle"),
      show=[6, 7])

# ── 예외 패널 ───────────────────────────────────────────────────────
a.static(a.rect(398, 302, 382, 198, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(410, 322, "🟧 예외 객체 (힙)", size=12, weight="700", color=C["orange"][0]))
def e1(suppressed=False, highlight=None):
    line = C[highlight][0] if highlight else C["orange"][0]
    fill = C[highlight][1] if highlight else "#FFFFFF"
    out = a.rect(414, 334, 350, 72 if suppressed else 46, fill, line, rx=8, sw=1.7)
    out += a.text(426, 362, "E1: SQLException (본문)", size=12.5, mono=True, weight="700")
    if suppressed:
        out += a.text(436, 390, "suppressed: [ E2 ]", size=12, mono=True, color=C["red"][0], weight="700")
    return out
a.add(e1(), show=[3])
a.add(e1(True), show=[4, 5])
a.add(e1(True, "green"), show=[6, 7])
a.add(a.rect(414, 420, 350, 40, "#FFFFFF", C["red"][0], rx=8, sw=1.4, dash="5 4") +
      a.text(426, 445, "E2: 닫기 실패 (B.close)", size=12, mono=True, weight="700", color=C["red"][0]), show=[4])
a.add(a.path_arrow("M 589 420 C 600 410, 600 400, 590 398", "red", sw=1.6), show=[4])
a.add(a.text(426, 480, "catch(e): e = E1, e.getSuppressed() = [E2]", size=11.5, mono=True, color=C["green"][0], weight="700"),
      show=[6, 7])
# ⑧ 옛 방식: E2만 남음
a.add(a.rect(414, 334, 350, 46, "#FFFFFF", C["gray"][0], rx=8, sw=1.3, dash="5 4") +
      a.text(426, 362, "E1: SQLException  → 버려짐", size=12.5, mono=True, color=MUTED) +
      a.rect(414, 392, 350, 46, C["red"][1], C["red"][0], rx=8, sw=1.7) +
      a.text(426, 420, "E2: 닫기 실패  ← 이것만 전파", size=12.5, mono=True, weight="700", color=C["red"][0]) +
      a.text(426, 470, "진짜 원인(E1)이 로그에 남지 않아요", size=12, weight="700", color=C["red"][0]),
      show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("06-06_try-with-resources.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
