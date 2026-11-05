"""09-05 와일드카드와 PECS — 배열 공변 vs 제네릭 무공변, ? extends(생산자), ? super(소비자), copy에서 원소가 옮겨 가는 장면, 요약"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "와일드카드와 PECS", "꺼내는 쪽은 extends, 넣는 쪽은 super",
         "배열은 공변이라 String[] 객체를 Object[] 변수로 가리킬 수 있고, 거기에 Integer를 넣으면 실행 중에 ArrayStoreException이 나요. "
         "제네릭은 무공변이라 List<String>을 List<Object> 변수에 대입하는 것 자체를 컴파일러가 막아요. "
         "List<? extends Number>는 List<Integer>, List<Double>, List<Number> 중 무엇인지 모르는 리스트라 꺼낸 값은 Number로 쓸 수 있지만 넣을 수는 없어요. "
         "List<? super Integer>는 List<Integer>, List<Number>, List<Object> 중 하나라 Integer를 넣는 건 언제나 안전하지만 꺼낸 값은 Object일 뿐이에요. "
         "copy(List<? super T> dest, List<? extends T> src)에서 T가 Dog이면 List<Dog>에서 강아지를 꺼내 List<Animal>에 넣어요. "
         "요약: 꺼내기만 하면 extends, 넣기만 하면 super, 둘 다면 T, 아무거나 읽기만 하면 ?.",
         scenes=[(3.0, "① 배열은 공변: 잘못 넣으면 실행 중에야 터져요"),
                 (3.0, "② 제네릭은 무공변: 대입 자체를 컴파일러가 막아요"),
                 (3.4, "③ ? extends Number — 꺼내기는 OK, 넣기는 안 돼요"),
                 (3.4, "④ ? super Integer — 넣기는 OK, 꺼내면 Object예요"),
                 (2.4, "⑤ copy: 생산자(? extends T)에서 꺼내서…"),
                 (2.8, "⑥ …소비자(? super T)에 넣어요. T = Dog"),
                 (3.8, "⑦ PECS — Producer Extends, Consumer Super")])

PANEL_BG, PANEL_LINE = "#FFFFFF", "#D6D2C8"

def var_box(x, y, label, w=None):
    w = w or max(150, len(label) * 7.6 + 24)
    return a.rect(x, y, w, 34, C["blue"][1], C["blue"][0], rx=7, sw=1.5) + \
        a.text(x + w / 2, y + 22, label, size=12, mono=True, weight="700", anchor="middle")

def list_box(x, y, label, items, w=150, color="orange"):
    line, fill = C[color]
    out = a.rect(x, y, w, 62, fill, line, rx=8, sw=1.5)
    out += a.text(x + 10, y + 19, label, size=11.5, mono=True, weight="700", color=line)
    cx = x + 10
    for it in items:
        tw = max(30, len(it) * 7.2 + 14)
        out += a.rect(cx, y + 28, tw, 24, "#FFFFFF", line, rx=5, sw=1.1)
        out += a.text(cx + tw / 2, y + 45, it, size=11.5, mono=True, anchor="middle")
        cx += tw + 6
    return out

# ── 장면 ①②: 배열 vs 제네릭 ──────────────────────────────────────────
LX, RX, PW = 24, 408, 368
left = a.rect(LX, 62, PW, 408, PANEL_BG, C["red"][0], rx=10, sw=1.5)
left += a.text(LX + 16, 86, "❌ 배열 — 공변(covariant)", size=13.5, weight="700", color=C["red"][0])
for k, line in enumerate(['Object[] objs = new String[2];', 'objs[0] = 42;   // 컴파일은 통과']):
    left += a.text(LX + 16, 116 + k * 22, line.replace(" ", NB), size=12, mono=True, weight="700")
left += var_box(LX + 16, 178, "Object[] objs", w=132)
left += a.arrow(LX + 150, 195, LX + 186, 195, color="blue")
left += a.rect(LX + 190, 168, 160, 58, C["orange"][1], C["orange"][0], rx=8, sw=1.5)
left += a.text(LX + 200, 186, "String[] 객체", size=11.5, mono=True, weight="700", color=C["orange"][0])
left += a.rect(LX + 200, 194, 66, 24, "#FFFFFF", C["orange"][0], rx=5, sw=1.1) + a.text(LX + 233, 211, "[0]", size=11, mono=True, anchor="middle", color=MUTED)
left += a.rect(LX + 274, 194, 66, 24, "#FFFFFF", C["orange"][0], rx=5, sw=1.1) + a.text(LX + 307, 211, "[1]", size=11, mono=True, anchor="middle", color=MUTED)
left += a.rect(LX + 40, 262, 92, 28, C["red"][1], C["red"][0], rx=6, sw=1.3) + a.text(LX + 86, 281, "42 (Integer)", size=11, mono=True, anchor="middle", weight="700")
left += a.path_arrow(f"M {LX + 132} 270 C {LX + 190} 262 {LX + 220} 250 {LX + 230} 222", color="red", sw=1.6)
left += a.text(LX + 236, 252, "✗", size=22, weight="700", color=C["red"][0])
left += a.rect(LX + 16, 314, PW - 32, 68, C["red"][1], C["red"][0], rx=8, sw=1.2)
left += a.text(LX + 28, 338, "ArrayStoreException", size=12.5, mono=True, weight="700", color=C["red"][0])
left += a.text(LX + 28, 360, "객체는 자기가 String[]인 걸 기억하고 있다가", size=11.5, color=SUB)
left += a.text(LX + 28, 376, "넣는 순간 검사해요 — 실행 중에야 발견", size=11.5, color=SUB)
left += a.text(LX + 16, 412, "String이 Object의 하위라서", size=11.5, color=SUB)
left += a.text(LX + 16, 430, "String[]도 Object[]의 하위로 취급(공변)", size=11.5, color=SUB)
a.add(left, show=[1, 2])

right = a.rect(RX, 62, PW, 408, PANEL_BG, C["green"][0], rx=10, sw=1.5)
right += a.text(RX + 16, 86, "✅ 제네릭 — 무공변(invariant)", size=13.5, weight="700", color=C["green"][0])
for k, line in enumerate(['List<String> strings = new ArrayList<>();', 'List<Object> objs = strings;']):
    right += a.text(RX + 16, 116 + k * 22, line.replace(" ", NB), size=11.5, mono=True, weight="700")
right += a.rect(RX + 16, 150, PW - 32, 52, C["red"][1], C["red"][0], rx=7, sw=1.2)
right += a.text(RX + 28, 170, "✗ 컴파일 오류 (incompatible types)", size=11.5, mono=True, weight="700", color=C["red"][0])
right += a.text(RX + 28, 190, "List<String> → List<Object> 변환 불가", size=11, mono=True, color=C["red"][0])
right += a.text(RX + 16, 226, "만약 허용했다면?", size=12.5, weight="700")
right += a.text(RX + 16, 250, "objs.add(42);   // List<Object>니까 OK…", size=11.5, mono=True)
right += a.text(RX + 16, 272, "String s = strings.get(0);   // 💥", size=11.5, mono=True)
right += a.text(RX + 16, 300, "실행 중엔 리스트가 타입 인자를 모르니(소거)", size=11.5, color=SUB)
right += a.text(RX + 16, 318, "배열처럼 넣을 때 검사할 방법이 없어요.", size=11.5, color=SUB)
right += a.rect(RX + 16, 340, PW - 32, 62, C["green"][1], C["green"][0], rx=8, sw=1.2)
right += a.text(RX + 28, 364, "그래서 대입 자체를 막아요.", size=12.5, weight="700", color=C["green"][0])
right += a.text(RX + 28, 386, "List<String>은 List<Object>가 아니다", size=11.5, mono=True)
right += a.text(RX + 16, 430, "유연하게 받고 싶으면 → 와일드카드", size=11.5, color=SUB, weight="700")
a.add(right, show=[2])

# ── 장면 ③④: ? extends / ? super ─────────────────────────────────────
def wildcard_scene(scene, title, var_label, candidates, ok_line, ok_why, bad_line, bad_why, ok_first):
    g = a.text(28, 86, title, size=14, weight="700")
    vx = 400 - 130
    g += var_box(vx, 102, var_label, w=260)
    g += a.text(546, 114, "← 실제로 가리키는 리스트는", size=11.5, color=SUB)
    g += a.text(546, 132, "   셋 중 무엇? 컴파일러는 몰라요", size=11.5, color=SUB)
    xs = [60, 300, 540]
    for x, (lab, items) in zip(xs, candidates):
        g += a.arrow(400, 137, x + 100, 172, color="gray", dash="4 3", sw=1.4)
        g += list_box(x, 176, lab, items, w=200)
    rows = [(ok_line, ok_why, "green", "✓"), (bad_line, bad_why, "red", "✗")]
    if not ok_first:
        rows = rows[::-1]
    for k, (code, why, col, mark) in enumerate(rows):
        y = 268 + k * 96
        g += a.rect(24, y, 752, 82, C[col][1], C[col][0], rx=10, sw=1.5)
        g += a.text(44, y + 30, f"{mark}  {code}".replace(" ", NB), size=13, mono=True, weight="700", color=C[col][0])
        g += a.text(44, y + 58, why, size=12, color=SUB)
    a.add(g, show=[scene])

wildcard_scene(3, "List<? extends Number> — \"Number의 어떤 하위 타입\"의 리스트 (생산자)",
               "List<? extends Number> src",
               [("List<Integer>", ["1", "2"]), ("List<Double>", ["0.5"]), ("List<Number>", ["9.9"])],
               "Number n = src.get(0);", "셋 중 무엇이든 원소는 Number예요 → 꺼내서 Number로 쓰는 건 안전",
               "src.add(1);   // 컴파일 오류", "실제로 List<Double>일 수도 있어요 → 무엇을 넣어도 안전하다고 보장 못 해요 (null만 예외)",
               ok_first=True)
wildcard_scene(4, "List<? super Integer> — \"Integer의 어떤 상위 타입\"의 리스트 (소비자)",
               "List<? super Integer> dest",
               [("List<Integer>", ["7"]), ("List<Number>", ["9.9"]), ("List<Object>", ["\"a\""])],
               "dest.add(1);", "셋 중 무엇이든 Integer는 들어갈 수 있어요 → 넣는 건 안전",
               "Integer i = dest.get(0);   // 컴파일 오류", "꺼낸 값은 9.9나 \"a\"일 수도 있어요 → Object로만 받을 수 있어요",
               ok_first=True)

# ── 장면 ⑤⑥: copy에서 원소가 옮겨 간다 ───────────────────────────────
cp = a.text(28, 86, "static <T> void copy(List<? super T> dest, List<? extends T> src)", size=13, mono=True, weight="700")
cp += a.text(28, 110, "Collections.copy와 같은 모양 — copy(shelter, dogs)라면 T = Dog", size=12, color=SUB)
SRC_X, DST_X, BOX_Y = 40, 430, 150
cp += a.rect(SRC_X, BOX_Y, 330, 150, C["orange"][1], C["orange"][0], rx=10, sw=1.5)
cp += a.text(SRC_X + 14, BOX_Y + 24, "src: List<Dog>", size=13, mono=True, weight="700", color=C["orange"][0])
cp += a.badge(SRC_X + 14, BOX_Y + 112, "생산자 · ? extends T · 꺼내기만", color="green", size=11.5)
cp += a.rect(DST_X, BOX_Y, 330, 150, C["orange"][1], C["orange"][0], rx=10, sw=1.5)
cp += a.text(DST_X + 14, BOX_Y + 24, "dest: List<Animal>", size=13, mono=True, weight="700", color=C["orange"][0])
cp += a.badge(DST_X + 14, BOX_Y + 112, "소비자 · ? super T · 넣기만", color="green", size=11.5)
cp += a.rect(DST_X + 14, BOX_Y + 44, 86, 30, "#FFFFFF", C["orange"][0], rx=6, sw=1.2) + a.text(DST_X + 57, BOX_Y + 64, "나비(Cat)", size=11.5, mono=True, anchor="middle")
cp += a.arrow(SRC_X + 340, BOX_Y + 75, DST_X - 10, BOX_Y + 75, color="yellow", sw=2.2)
cp += a.text(400, BOX_Y + 66, "T", size=13, mono=True, weight="700", anchor="middle", color=C["yellow"][0])
a.add(cp, show=[5, 6])
for k, name in enumerate(["콩이(Dog)", "보리(Dog)"]):
    tok = a.rect(SRC_X + 14 + k * 96, BOX_Y + 44, 86, 30, "#FFFFFF", C["blue"][0], rx=6, sw=1.6) + \
        a.text(SRC_X + 57 + k * 96, BOX_Y + 64, name, size=11.5, mono=True, anchor="middle", weight="700")
    a.add(tok, show=[5, 6], pos={5: (0, 0), 6: (DST_X - SRC_X + 96, 0)})
note5 = a.rect(24, 330, 752, 120, "#FFFFFF", "#D6D2C8", rx=10)
note5 += a.text(44, 358, "for (T t : src) dest.add(t);", size=13, mono=True, weight="700")
note5 += a.text(44, 386, "src에서는 T(Dog)로 꺼내기만 해요 → List<Dog>, List<Puppy>… T의 하위 리스트면 다 OK (extends)", size=12, color=SUB)
note5 += a.text(44, 410, "dest에는 T(Dog)를 넣기만 해요 → List<Dog>, List<Animal>, List<Object>… T의 상위 리스트면 다 OK (super)", size=12, color=SUB)
note5 += a.text(44, 434, "와일드카드가 없으면 copy(List<Animal>, List<Dog>)는 T를 하나로 정할 수 없어 컴파일 오류예요", size=12, color=C["red"][0])
a.add(note5, show=[5, 6])

# ── 장면 ⑦: 요약 ─────────────────────────────────────────────────────
sm = a.text(400, 104, "PECS — Producer Extends, Consumer Super", size=20, weight="700", anchor="middle")
ROWS = [("값을 꺼내기만 한다 (생산자)", "? extends T", "sum(Collection<? extends Number>)"),
        ("값을 넣기만 한다 (소비자)", "? super T", "addAll(Collection<? super T>, T...)"),
        ("넣고 꺼내기 둘 다", "T (와일드카드 없이)", "swap(List<T>, int, int)"),
        ("아무 타입이든 읽기만 (Object로)", "?", "countNulls(List<?>)")]
for k, (when, use, ex) in enumerate(ROWS):
    y = 130 + k * 70
    sm += a.rect(24, y, 752, 58, "#FFFFFF", C["green"][0], rx=10, sw=1.4)
    sm += a.text(44, y + 36, when, size=13, weight="700")
    sm += a.text(330, y + 36, use, size=14, mono=True, weight="700", color=C["green"][0])
    sm += a.text(520, y + 36, ex, size=11, mono=True, color=SUB)
sm += a.text(400, 432, "와일드카드는 매개변수에만 — 반환 타입에 쓰면 받는 쪽이 고생해요", size=12.5, weight="700", anchor="middle", color=C["purple"][0])
sm += a.text(400, 456, "표준 API: List.sort(Comparator<? super E>) · Stream.map(Function<? super T, ? extends R>)", size=11.5, color=SUB, anchor="middle")
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("09-05_pecs.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
