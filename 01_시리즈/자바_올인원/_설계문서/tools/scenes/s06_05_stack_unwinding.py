"""06-05 throw·throws와 예외 전파 — 예외가 던져진 뒤 맞는 catch를 찾을 때까지 프레임을 하나씩 버리는 스택 되감기"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "스택 되감기", "예외는 맞는 catch를 찾을 때까지, 맨 위 프레임부터 하나씩 버리며 호출한 쪽으로 거슬러 가요",
         "main이 placeOrder를, placeOrder가 reserve를, reserve가 checkQty를 불러 스택에 프레임 네 개가 쌓여요. "
         "checkQty가 음수 수량을 보고 IllegalStateException을 던지면, 예외 객체가 힙에 만들어지면서 지금의 스택 네 칸이 기록돼요. "
         "JVM은 checkQty의 예외 표에서 맞는 catch를 찾지 못해 그 프레임을 버리고, reserve도 try가 없어 버려요. "
         "placeOrder에는 catch 없이 finally만 있어서 finally를 실행한 뒤 프레임을 버려요. "
         "main의 catch(IllegalStateException)가 맞아서 되감기가 멈추고 catch 블록이 실행된 뒤 main은 계속 진행해요. "
         "main에도 맞는 catch가 없었다면 스레드가 끝나고 'Exception in thread main'이 출력돼요.",
         scenes=[(2.8, "① 호출이 쌓여요: main → placeOrder → reserve → checkQty"),
                 (3.2, "② checkQty가 throw — 예외 객체가 힙에 생기고, 지금의 스택 네 칸이 그 안에 기록돼요"),
                 (2.8, "③ checkQty의 예외 표에 맞는 catch가 없어요 → 이 프레임을 버려요"),
                 (2.8, "④ reserve에도 try가 없어요 → 버려요 ('재고 차감' 줄은 실행되지 않아요)"),
                 (3.2, "⑤ placeOrder는 catch 없이 finally만 — finally를 실행한 뒤 계속 되감아요"),
                 (3.0, "⑥ main의 catch (IllegalStateException)가 맞아요 → 되감기가 멈추고 catch 실행"),
                 (3.0, "⑦ main은 정상 흐름으로 계속 — 예외 객체의 스택 트레이스는 처음 네 칸 그대로예요"),
                 (3.4, "⑧ 만약 main에도 맞는 catch가 없다면 → main 스레드가 끝나고 스택 트레이스가 출력돼요")])

# ── 코드 패널 ───────────────────────────────────────────────────────
a.static(a.rect(20, 96, 362, 404, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 118, "코드", size=12, weight="700", color=SUB))
CODE = [
    ("void main() {", 0),
    ("  try { placeOrder(-3); }", 0),
    ("  catch (IllegalStateException e) { … }", 0),
    ("}", 0),
    ("void placeOrder(int q) {", 1),
    ("  try { reserve(q); }", 1),
    ("  finally { unlock(); }", 1),
    ("}", 1),
    ("void reserve(int q) {", 2),
    ("  checkQty(q);  재고 차감…", 2),
    ("}", 2),
    ("void checkQty(int q) {", 3),
    ("  if (q < 0) throw new", 3),
    ("    IllegalStateException(…);", 3),
    ("}", 3),
]
LY0, LDY = 146, 23
def ly(i):
    return LY0 + i * LDY

# 코드 줄 강조: 장면 → 줄 번호들
HL = {1: [1, 5, 9], 2: [12, 13], 3: [12, 13], 4: [9], 5: [6], 6: [2], 7: [2], 8: [1]}
for sc, lines in HL.items():
    color = {5: "yellow", 6: "green", 7: "green", 8: "red"}.get(sc, "yellow")
    if sc in (3, 4):
        color = "red"
    for li in lines:
        a.add(a.rect(28, ly(li) - 16, 346, 22, C[color][1], C[color][0], rx=5, sw=1.1), show=[sc])
for i, (line, _) in enumerate(CODE):
    line = line.replace("  ", "\u00a0\u00a0")
    a.top(a.text(36, ly(i), line, size=12, mono=True, weight="700" if line.strip() not in ("}",) else None))
# 실행되지 않는 줄 표시
a.add(a.text(368, ly(9), "건너뜀", size=10.5, color=C["red"][0], weight="700", anchor="end"), show=[4, 5, 6, 7])
a.add(a.text(36, 486, "예외 표: 각 메서드에 \"이 범위에서 이 타입이면 여기로\"가 적혀 있어요", size=11, color=SUB), show=[3, 4, 5, 6])
a.add(a.text(36, 486, "되감기는 같은 스레드 안에서만 일어나요 (06-01)", size=11, color=SUB), show=[1, 2, 7, 8])

# ── 힙: 예외 객체 ────────────────────────────────────────────────────
a.static(a.rect(398, 96, 382, 104, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(410, 116, "🟧 힙", size=12, weight="700", color=C["orange"][0]))
EXC = (a.rect(414, 126, 352, 64, "#FFFFFF", C["orange"][0], rx=8, sw=1.6) +
       a.text(426, 146, "IllegalStateException", size=12.5, mono=True, weight="700") +
       a.text(426, 166, "stackTrace: checkQty ← reserve", size=11.5, mono=True, color=SUB) +
       a.text(426, 182, "            ← placeOrder ← main", size=11.5, mono=True, color=SUB))
a.add(EXC, show=[2, 3, 4, 5, 6, 7, 8])
a.add(a.badge(660, 102, "방금 생성", "yellow", size=11), show=[2])
a.add(a.text(764, 116, "e가 가리킴", size=11, color=C["green"][0], weight="700", anchor="end"), show=[6, 7])

# ── 스택 패널 ───────────────────────────────────────────────────────
a.static(a.rect(398, 208, 382, 292, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(410, 228, "🟦 스택 (main 스레드)", size=12, weight="700", color=C["blue"][0]))
FX, FW, FH = 418, 342, 44
def fy(level):
    return 444 - level * 54

def frame(level, title, right="", state="normal"):
    y = fy(level)
    if state == "normal":
        line, fill, rc = C["blue"][0], "#FFFFFF", TEXT
    elif state == "now":
        line, fill, rc = C["yellow"][0], C["yellow"][1], TEXT
    elif state == "drop":
        line, fill, rc = C["red"][0], C["red"][1], C["red"][0]
    elif state == "finally":
        line, fill, rc = C["yellow"][0], C["yellow"][1], C["yellow"][0]
    elif state == "catch":
        line, fill, rc = C["green"][0], C["green"][1], C["green"][0]
    else:
        line, fill, rc = C["gray"][0], C["gray"][1], MUTED
    out = a.rect(FX, y, FW, FH, fill, line, rx=8, sw=1.8 if state != "normal" else 1.3,
                 dash="5 4" if state == "drop" else None)
    out += a.text(FX + 14, y + 27, title, size=13, mono=True, weight="700",
                  color=MUTED if state == "drop" else TEXT)
    if right:
        out += a.text(FX + FW - 14, y + 27, right, size=12, weight="700", anchor="end", color=rc)
    return out

# main
a.add(frame(0, "main"), show=[1, 2, 3, 4, 5])
a.add(frame(0, "main", "catch 실행 ✓", "catch"), show=[6])
a.add(frame(0, "main", "계속 진행 →", "normal"), show=[7])
a.add(frame(0, "main", "맞는 catch 없음 ✗", "drop"), show=[8])
# placeOrder
a.add(frame(1, "placeOrder(q=-3)"), show=[1, 2, 3, 4])
a.add(frame(1, "placeOrder(q=-3)", "finally: unlock() → 버림", "finally"), show=[5])
# reserve
a.add(frame(2, "reserve(q=-3)"), show=[1, 2, 3])
a.add(frame(2, "reserve(q=-3)", "try 없음 → 버림", "drop"), show=[4])
# checkQty
a.add(frame(3, "checkQty(q=-3)", "", "now"), show=[1])
a.add(frame(3, "checkQty(q=-3)", "throw!", "now"), show=[2])
a.add(frame(3, "checkQty(q=-3)", "catch 없음 → 버림", "drop"), show=[3])

# 예외가 올라가는 화살표 (오른쪽 바깥)
UPX = FX + FW + 10
def up(from_level, to_level):
    y1 = fy(from_level) + FH / 2
    y2 = fy(to_level) + FH / 2
    return a.arrow(UPX, y1, UPX, y2 + 6, "red", sw=2)
a.add(up(3, 2), show=[3])
a.add(up(2, 1), show=[4])
a.add(up(1, 0), show=[5])

# throw 순간: 프레임 → 힙 객체로 화살표
a.add(a.path_arrow(f"M {FX + 120} {fy(3)} C {FX + 120} {fy(3) - 30}, {FX + 160} {196}, {FX + 170} {194}", "orange", sw=1.6),
      show=[2])
# catch: e → 예외 객체
a.add(a.path_arrow(f"M {FX + 250} {fy(0)} C {FX + 290} {330}, {FX + 290} {230}, {FX + 270} {194}", "green", sw=1.6, dash="5 4"),
      show=[6, 7])

# ⑧ 출력
a.add(a.rect(414, 300, 352, 40, "#1F2328", "#1F2328", rx=6, sw=1) +
      a.text(424, 316, 'Exception in thread "main"', size=11, mono=True, color="#FFFFFF") +
      a.text(424, 332, "java.lang.IllegalStateException: …", size=11, mono=True, color="#FFC9C9"),
      show=[8])
a.add(a.arrow(UPX, fy(0) + FH / 2, UPX, 330, "red", sw=2) +
      a.text(FX + 14, fy(0) - 14, "위 프레임은 모두 버려졌고, main도 끝나요", size=11, color=C["red"][0], weight="700"), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("06-05_stack-unwinding.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
