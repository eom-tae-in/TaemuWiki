"""04-17 equals와 hashCode — HashMap이 hashCode로 칸을 찾고 equals로 확인하는 과정, 계약이 깨지면"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
a = Anim(W, H, "HashMap은 hashCode로 칸을, equals로 주인을 찾는다", "칸 16개짜리 HashMap (JDK 25)",
         "put은 키의 hashCode로 칸 번호를 정해 저장해요. get은 같은 계산으로 칸을 찾고, 그 칸의 키들과 해시를 비교한 뒤 equals로 확인해요. "
         "hashCode를 재정의하지 않으면 내용이 같은 새 키가 다른 칸으로 가서 못 찾고, equals를 재정의하지 않으면 같은 칸에서도 다른 객체라고 답해요. "
         "해시가 같은 다른 키는 한 칸에 줄을 서고 equals로 구별돼요. 키를 넣은 뒤 바꾸면 해시가 달라져 그 항목은 영영 못 찾아요.",
         scenes=[(3.2, "① put(Point(1,2), \"보물\"): hashCode() = 994 → 칸 번호 2 → 2번 칸에 저장"),
                 (3.2, "② get(new Point(1,2)): 해시 994 → 2번 칸 → 해시 같음 + equals true → \"보물\""),
                 (3.4, "③ hashCode를 재정의 안 했다면: 새 객체의 해시는 제각각 → 다른 칸 → null"),
                 (3.2, "④ equals를 재정의 안 했다면: 2번 칸까지 와도 '같은 객체인가?'로 답해 false → null"),
                 (3.0, "⑤ 충돌: \"Aa\"와 \"BB\"는 해시가 둘 다 2112 → 같은 0번 칸에 줄을 서요"),
                 (3.0, "⑥ get(\"BB\"): 0번 칸을 차례로 — 해시 같음 → equals로 하나씩 → 두 번째에서 일치"),
                 (3.6, "⑦ 가변 키: 넣은 뒤 key.x = 5 → 해시 1118 → 14번 칸을 찾음 → 없음. 2번 칸 항목은 고아"),
                 (3.4, "⑧ 계약: equals가 true면 hashCode는 반드시 같게. 해시가 같아도 equals는 다를 수 있음(충돌 OK)")])

a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: 'map.put(new Point(1, 2), "보물");', 2: 'map.get(new Point(1, 2));      // 내용이 같은 새 객체',
        3: 'map.get(new Point(1, 2));      // hashCode 재정의 없음', 4: 'map.get(new Point(1, 2));      // equals 재정의 없음',
        5: 'map.put("Aa", 1);  map.put("BB", 2);', 6: 'map.get("BB");',
        7: 'key.x = 5;  map.get(key);      // 넣은 뒤 키를 바꿈', 8: '// a.equals(b) → a.hashCode() == b.hashCode()'}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=14, mono=True, weight="700"), show=[sc])

# 왼쪽: 단계 패널
a.static(a.rect(20, 110, 300, 400, "#FFFFFF", C["gray"][0], rx=10, sw=1.2) +
         a.text(34, 132, "찾아가는 3단계", size=12.5, weight="700", color=MUTED))
def step(i, title, value, color="gray", ok=None):
    y = 148 + i * 112
    line, fill = C[color]
    out = a.rect(34, y, 272, 96, fill, line, rx=8, sw=1.4)
    out += a.text(48, y + 22, title, size=12.5, weight="700", color=line)
    out += a.text(48, y + 56, value, size=15, mono=True, weight="700")
    if ok is not None:
        out += a.text(292, y + 56, "✓" if ok else "✗", size=22, weight="700",
                      color=C["green"][0] if ok else C["red"][0], anchor="end")
    return out
STEPS = {
    1: [("1) hashCode()", "994", "yellow", None), ("2) 칸 번호 = 해시 → 16칸", "994 → [2]", "yellow", None), ("3) 저장", "[2] ← (1,2)=보물", "green", None)],
    2: [("1) hashCode()", "994", "blue", None), ("2) 칸 번호", "→ [2]", "blue", None), ("3) 해시 같음? equals?", "994 = 994, true", "green", True)],
    3: [("1) hashCode() (기본: 정체성 해시)", "1829164700 (예)", "red", None), ("2) 칸 번호", "→ [10]  (엉뚱한 칸)", "red", None), ("3) 빈 칸 → equals는 불리지도 않음", "null", "red", False)],
    4: [("1) hashCode()", "994", "blue", None), ("2) 칸 번호", "→ [2]", "blue", None), ("3) equals (기본: 같은 객체?)", "다른 객체 → false", "red", False)],
    5: [("1) \"Aa\".hashCode()", "2112", "yellow", None), ("1) \"BB\".hashCode()", "2112 (같음!)", "yellow", None), ("2) 칸 번호", "둘 다 → [0]", "yellow", None)],
    6: [("1) \"BB\".hashCode()", "2112 → [0]", "blue", None), ("첫 노드 \"Aa\"", "해시 같음, equals ✗", "orange", False), ("둘째 노드 \"BB\"", "해시 같음, equals ✓ → 2", "green", True)],
    7: [("넣을 때: (1,2)", "994 → [2]", "gray", None), ("바꾼 뒤: (5,2)", "1118 → [14]", "red", None), ("[14]는 비어 있음", "null, size는 그대로 1", "red", False)],
    8: [("규칙 1 (필수)", "equals 같음 → 해시 같음", "green", None), ("규칙 2 (허용)", "해시 같음 ↛ equals 같음", "blue", None), ("규칙 3 (실무)", "키는 불변으로", "purple", None)],
}
for sc, steps in STEPS.items():
    a.add("".join(step(i, *s) for i, s in enumerate(steps)), show=[sc])

# 오른쪽: 테이블
TX, TY, RH = 336, 116, 24
a.static(a.rect(330, 110, 450, 400, C["orange"][1], C["orange"][0], rx=10, sw=1.3))
for i in range(16):
    a.static(a.rect(TX + 4, TY + 6 + i * RH, 40, RH - 4, "#FFFFFF", C["gray"][0], rx=3, sw=1) +
             a.text(TX + 24, TY + 22 + i * RH, f"[{i}]", size=11.5, mono=True, anchor="middle", color=SUB))
def node(row, k, label, hl=None, gray=False):
    x = TX + 52 + k * 150
    y = TY + 6 + row * RH
    if hl == "yellow": line, fill = C["yellow"]
    elif hl == "green": line, fill = C["green"]
    elif hl == "red": line, fill = C["red"]
    elif gray: line, fill = C["gray"]
    else: line, fill = ("#E8590C", "#FFFFFF")
    out = a.rect(x, y, 140, RH - 4, fill, line, rx=4, sw=1.6 if hl else 1.1)
    out += a.text(x + 8, y + 15, label, size=11.5, mono=True, weight="700" if hl else None)
    if k > 0:
        out += a.arrow(x - 10, y + 10, x - 1, y + 10, "gray", sw=1.3)
    return out
def row_hl(row, color):
    return a.rect(TX + 2, TY + 4 + row * RH, 440, RH, "none", C[color][0], rx=4, sw=2)

a.add(node(2, 0, "(1,2) = 보물", hl="yellow"), show=[1])
a.add(node(2, 0, "(1,2) = 보물", hl="green") + row_hl(2, "green"), show=[2])
a.add(node(2, 0, "(1,2) = 보물") + row_hl(10, "red") + a.text(TX + 60, TY + 21 + 10 * RH, "← 비어 있음", size=11.5, color=C["red"][0]), show=[3])
a.add(node(2, 0, "(1,2) = 보물", hl="red") + row_hl(2, "red"), show=[4])
a.add(node(0, 0, '"Aa" = 1', hl="yellow") + node(0, 1, '"BB" = 2', hl="yellow"), show=[5])
a.add(node(0, 0, '"Aa" = 1', hl="red") + node(0, 1, '"BB" = 2', hl="green") + row_hl(0, "blue"), show=[6])
a.add(node(2, 0, "(5,2) = 보물", gray=True) + a.text(TX + 200, TY + 21 + 2 * RH, "← 고아(못 꺼냄, 누수)", size=11.5, weight="700", color=C["red"][0]) +
      row_hl(14, "red") + a.text(TX + 60, TY + 21 + 14 * RH, "← 여기서 찾음: 비어 있음", size=11.5, color=C["red"][0]), show=[7])
a.add(node(2, 0, "(1,2) = 보물") + node(0, 0, '"Aa" = 1') + node(0, 1, '"BB" = 2'), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-17_equals-hashcode.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
