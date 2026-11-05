"""16-05 카드 테이블 — 늙은→젊은 참조를 기억하는 장부와 쓰기 장벽"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "늙은 세대의 쪽지를 기억하는 장부", "Card Table · Write Barrier",
         "젊은 GC는 늙은 세대를 훑지 않아요. 그런데 늙은 객체가 젊은 객체를 가리키면 그 젊은 객체도 살려야 해요. 그래서 늙은 세대를 512바이트 칸(카드)으로 나누고, 칸마다 1바이트짜리 표시를 둔 카드 테이블을 써요. "
         "참조 필드에 대입할 때마다 JIT이 끼워 넣은 쓰기 장벽이 그 필드가 속한 카드를 더러움으로 표시해요. 젊은 GC는 더러운 카드만 훑어요. "
         "실측으로 더러운 카드가 1장이면 젊은 GC가 0.04 ms, 3만 장 가까이면 8.97 ms였어요. 쓰기 장벽 자체의 비용도 GC마다 달라서, JDK 25의 G1이 다른 리전으로 참조를 쓸 때는 6.13 ns로 가장 비쌌어요.",
         scenes=[(4.8, "① 문제: 늙은 객체가 젊은 객체를 가리키면"),
                 (4.6, "② 늙은 세대를 512바이트 카드로 나누기"),
                 (5.0, "③ 쓰기 장벽: 대입할 때 카드를 더럽힘"),
                 (4.8, "④ 젊은 GC는 더러운 카드만 훑음"),
                 (4.6, "⑤ 실측: 더러운 카드 수 = 젊은 GC 시간"),
                 (5.2, "⑥ 실측: 쓰기 장벽 한 번의 값")])
ALL = list(range(1, 7))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 공통 배치: 왼쪽 젊은 세대, 오른쪽 늙은 세대(카드 8장)
YX, YW = 52, 200
OX, OW = 290, 456
TOP, HGT = 136, 120
CARDS = 8
CW = OW / CARDS
SC = [1, 2, 3, 4]


def gens(show, cards=False):
    yl, yf = C["orange"]
    ol, of = C["purple"]
    out = a.rect(YX, TOP, YW, HGT, yf, yl, rx=8, sw=1.4) + a.text(YX + YW / 2, TOP - 8, "젊은 세대 (젊은 GC가 훑음)", size=11.3, anchor="middle", weight="700", color=yl)
    out += a.rect(OX, TOP, OW, HGT, of, ol, rx=8, sw=1.4) + a.text(OX + OW / 2, TOP - 8, "늙은 세대 (젊은 GC가 훑지 않음)", size=11.3, anchor="middle", weight="700", color=ol)
    if cards:
        for k in range(1, CARDS):
            x = OX + k * CW
            out += f'<line x1="{x:.0f}" y1="{TOP + 2}" x2="{x:.0f}" y2="{TOP + HGT - 2}" stroke="{ol}" stroke-width="1" stroke-dasharray="3 3"/>'
    a.add(out, show=show)


def node(x, y, label, col, w=58):
    line, fill = C[col]
    return a.rect(x, y, w, 30, "#FFFFFF" if col != "green" else fill, line, rx=6, sw=1.5) + a.text(x + w / 2, y + 20, label, size=11.5, anchor="middle", weight="700", color=line)


gens([1])
gens([2, 3, 4], cards=True)
# 객체들
CACHE_X, CACHE_Y = OX + 5 * CW + 6, TOP + 30
NEW_X, NEW_Y = YX + 120, TOP + 70
a.add(node(YX + 16, TOP + 22, "temp", "gray") + node(NEW_X, NEW_Y, "주문 o", "orange"), show=[1])
a.add(node(OX + 22, TOP + 22, "설정", "purple") + node(CACHE_X, CACHE_Y, "cache", "purple"), show=SC)
a.add(a.path_arrow(f"M {CACHE_X} {CACHE_Y + 15} Q {(CACHE_X + NEW_X) / 2:.0f} {TOP + 110} {NEW_X + 58} {NEW_Y + 16}", "red", sw=1.8), show=[1])
a.add(a.text(OX + 120, TOP + HGT + 22, "cache.last = o  — 늙은 → 젊은 참조", size=11.3, weight="700", color=C["red"][0]), show=[1])
a.add(a.text(60, 300, "루트(지역 변수 등)에서는 o에 닿지 않고, 늙은 cache만 o를 가리켜요", size=11.5, weight="700", color=TEXT)
      + a.text(60, 324, "젊은 GC가 늙은 세대를 안 보면 o를 쓰레기로 착각해 치워 버려요 — cache.last가 엉뚱한 곳을 가리키게 돼요", size=11.2, color=SUB)
      + a.text(60, 348, "그렇다고 늙은 세대(수 GB)를 매번 다 훑으면 세대를 나눈 의미가 없어요", size=11.2, color=SUB), show=[1])
strip("젊은 GC의 루트 = GC 루트 + '늙은 세대에서 젊은 세대로 오는 참조'", [1])
note(["16-04의 젊은 GC는 늙은 세대를 표시하지 않았어요. 그래도 정확하려면 늙은 → 젊은 참조를 알아야 해요.",
      "이런 참조는 드물어요. 대부분은 젊은 → 늙은(새 객체가 오래된 설정을 가리킴)이거나 같은 세대 안이에요.",
      "드문 것을 싸게 기억하는 장치가 카드 테이블이에요."], [1], "red")

# ② 카드
TBL_Y = 300
for k in range(CARDS):
    x = OX + k * CW
    a.add(a.text(x + CW / 2, TOP + HGT - 8, f"카드 {k}", size=9.8, anchor="middle", color=MUTED), show=[2, 3, 4])
    a.add(a.rect(x + 6, TBL_Y, CW - 12, 30, "#FFFFFF", C["gray"][0], rx=4, sw=1.2) + mono(x + CW / 2, TBL_Y + 20, "FF", size=11.5, anchor="middle", color=MUTED), show=[2])
a.add(a.text(OX - 10, TBL_Y + 20, "카드 테이블", size=11.3, anchor="end", weight="700", color=TEXT), show=[2, 3, 4])
a.add(a.text(60, 360, "카드 = 늙은 세대의 512바이트 칸(GCCardSizeInBytes=512) · 카드마다 1바이트 → 힙의 0.2%", size=11.3, weight="700", color=TEXT)
      + a.text(60, 382, "FF = 깨끗함(clean) · 00 = 더러움(dirty: 이 칸 어딘가의 참조가 바뀌었음)", size=11.2, color=SUB), show=[2])
strip("카드 테이블: 늙은 세대 512 B마다 1바이트짜리 '바뀜' 표시", [2])
note(["주소 → 카드 번호는 나누기 대신 시프트 한 번이에요: (주소 >> 9) 번째 바이트.",
      "힙 1 GB면 카드 약 200만 장, 테이블은 2 MB예요. 실습의 16 MiB 배열은 카드 32,768장이었어요.",
      "카드는 '어느 객체'가 아니라 '어느 구역'을 기억해요. 그래서 작고 빠르지만, 나중에 그 구역을 다시 훑어야 해요."], [2])

# ③ 쓰기 장벽
for k in range(CARDS):
    x = OX + k * CW
    dirty = k == 5
    a.add(a.rect(x + 6, TBL_Y, CW - 12, 30, C["red"][1] if dirty else "#FFFFFF", C["red"][0] if dirty else C["gray"][0], rx=4, sw=2 if dirty else 1.2)
          + mono(x + CW / 2, TBL_Y + 20, "00" if dirty else "FF", size=11.5, anchor="middle", color=C["red"][0] if dirty else MUTED, weight="700" if dirty else None), show=[3, 4])
a.add(node(NEW_X, NEW_Y, "주문 o", "orange"), show=[3])
a.add(a.path_arrow(f"M {CACHE_X} {CACHE_Y + 15} Q {(CACHE_X + NEW_X) / 2:.0f} {TOP + 110} {NEW_X + 58} {NEW_Y + 16}", "red", sw=1.8), show=[3])
a.add(a.arrow(OX + 5 * CW + CW / 2, TOP + HGT + 2, OX + 5 * CW + CW / 2, TBL_Y - 3, "red", sw=1.8), show=[3])
a.add(a.rect(52, 344, 694, 46, "#FFFFFF", C["gray"][0], rx=6, sw=1.2)
      + mono(64, 364, "cache.last = o;            // 자바 코드", size=11.2)
      + mono(64, 382, "card[(&cache.last) >> 9] = 0;   // JIT이 뒤에 끼워 넣는 쓰기 장벽(Serial·Parallel)", size=11.2, color=C["red"][0], weight="700"), show=[3])
strip("쓰기 장벽: 참조 필드에 대입할 때마다 그 칸의 카드를 00으로", [3])
note(["장벽(barrier)은 GC가 프로그램의 대입·읽기 앞뒤에 끼워 넣는 짧은 코드예요. 인터프리터와 JIT 모두 넣어요.",
      "Serial·Parallel은 '어디에 무엇을 넣든' 카드를 더럽혀요. 시프트 + 바이트 쓰기, 명령어 두세 개예요.",
      "int 같은 기본형 대입에는 장벽이 없어요. 참조를 바꿀 때만이에요."], [3])

# ④ 젊은 GC
a.add(node(NEW_X, NEW_Y, "o ✓ 살림", "green", w=70), show=[4])
a.add(a.rect(OX + 5 * CW + 2, TOP + 2, CW - 4, HGT - 4, "none", C["red"][0], rx=4, sw=2.4, dash="6 3"), show=[4])
a.add(a.path_arrow(f"M {CACHE_X} {CACHE_Y + 15} Q {(CACHE_X + NEW_X) / 2:.0f} {TOP + 110} {NEW_X + 70} {NEW_Y + 16}", "green", sw=1.8), show=[4])
a.add(a.text(60, 360, "젊은 GC: 더러운 카드 5번 칸(512 B)만 훑어 cache.last → o를 찾음 → o를 Survivor로 복사, 참조도 고침", size=11.2, weight="700", color=TEXT)
      + a.text(60, 382, "나머지 깨끗한 카드 7장은 안 봄 — 실제로는 수만~수백만 장 중 몇 장", size=11.2, color=SUB), show=[4])
strip("젊은 GC = 루트 + 더러운 카드 속 참조에서 출발 → 끝나면 카드를 다시 정리", [4])
note(["더러운 카드 안의 모든 객체 필드를 훑어 젊은 세대를 가리키는 참조를 찾아요. 그 참조가 젊은 GC의 추가 루트예요.",
      "G1은 카드 위에 리전마다 '누가 나를 가리키나' 목록(기억 집합, remembered set)을 하나 더 둬요(16-08).",
      "'더러운 카드가 많을수록 젊은 GC가 길다' — 이것을 다음 장면에서 쟀어요."], [4], "green")

# ⑤ 실측 카드 수
R5 = [("한 칸에만 대입 — 더러운 카드 1장", 0.04, "green"), ("곳곳에 대입 — 카드 32,768장 거의 전부", 8.97, "red")]
a.add(a.text(52, 132, "Serial -Xmn32m · 늙은 배열(참조 400만 칸, 16 MiB)에 늙은 객체를 대입하며 쓰레기 만들기 · 젊은 GC 95번의 가운데값", size=11.2, weight="700", color=TEXT), show=[5])
for k, (nm, ms, col) in enumerate(R5):
    y = 156 + k * 78
    line, fill = C[col]
    w = max(ms / 8.97 * 420, 4)
    a.add(a.text(52, y + 16, nm, size=11.8, weight="700", color=line) + a.rect(52, y + 26, w, 30, fill, line, rx=4, sw=1.3)
          + a.text(62 + w, y + 47, f"{ms:.2f} ms", size=13, weight="700", color=line), show=[5])
a.add(a.text(52, 336, "두 경우 모두 젊은 세대에서 살아남는 것은 같아요(늙은 → 늙은 대입이라 젊은 객체를 붙잡지 않음)", size=11.2, color=SUB)
      + a.text(52, 360, "차이는 오직 '훑어야 할 더러운 카드 수' — 약 220배", size=12, weight="700", color=TEXT), show=[5])
strip("젊은 GC 시간 ∝ 살아 있는 젊은 객체 + 더러운 카드 수", [5])
note(["늙은 객체들의 참조 필드를 여기저기 자주 바꾸는 코드(큰 캐시·큰 배열 갱신)는 젊은 GC를 길게 만들어요.",
      "Serial·Parallel은 더러워진 카드를 젊은 GC가 한꺼번에 훑어요. G1은 '정제 스레드'가 프로그램과 동시에 미리 처리해 멈춤을 줄여요.",
      "G1의 그 동시 처리에는 프로그램 스레드와의 동기화가 필요했고, 그것이 다음 장면의 비용이에요."], [5])

# ⑥ 장벽 비용
B6 = [("Epsilon (장벽 없음)", 0.37, "gray"), ("Serial", 0.51, "blue"), ("Parallel", 0.49, "blue"), ("G1 · 같은 리전으로", 0.69, "green"),
      ("G1 · 다른 리전으로", 6.13, "red"), ("ZGC", 0.88, "purple"), ("Shenandoah", 0.61, "purple")]
a.add(a.text(52, 128, "캐시에 들어가는 늙은 배열에 참조 대입 1억 번 — 한 번의 ns (3번 중 가운데, JDK 25) · 비교: int 대입 0.26~0.32 ns", size=11.2, weight="700", color=TEXT), show=[6])
for k, (nm, ns, col) in enumerate(B6):
    y = 140 + k * 34
    line, fill = C[col]
    w = max(ns / 6.13 * 380, 3)
    a.add(a.text(222, y + 19, nm, size=11.3, anchor="end", weight="700", color=TEXT) + a.rect(234, y + 5, w, 22, fill, line, rx=3, sw=1.2)
          + a.text(242 + w, y + 21, f"{ns:.2f} ns", size=11.3, weight="700", color=line), show=[6])
strip("G1(JDK 25): 다른 리전 대입 → 카드 확인 + StoreLoad 펜스 → 6.13 ns", [6])
note(["G1의 장벽은 '같은 리전 / null / 젊은 카드'면 바로 빠져나가요. 아니면 메모리 펜스를 치고 카드를 확인해요. 그 펜스가 비싸요.",
      "JDK 26(JEP 522)이 카드 테이블을 두 벌로 바꿔 이 동기화를 없앴어요. 장벽이 x64 명령어 약 50개 → 12개, 처리량 5~15%.",
      "ZGC는 색칠된 포인터와 읽기·쓰기 장벽을, Shenandoah는 읽기 장벽과 SATB 장벽을 써요(16-09, 16-10)."], [6], "red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-05_card-table.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
