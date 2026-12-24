"""15-14 객체의 메모리 레이아웃 — 헤더(마크 워드 + 클래스 포인터), 필드 배치, 배열, 압축 포인터, Compact Object Headers"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "객체 하나를 바이트로 보면", "Object Layout · Headers · Compressed Pointers",
         "HotSpot의 객체는 헤더와 필드로 이뤄져요. 64비트 기본 설정에서 헤더는 마크 워드 8바이트와 압축된 클래스 포인터 4바이트, 모두 12바이트예요. "
         "마크 워드에는 잠금 상태 2비트, GC 나이 4비트, 아이덴티티 해시 31비트가 들어 있어요. 필드는 선언 순서가 아니라 큰 것부터, 빈틈을 채우도록 배치되고, 객체 크기는 8바이트 단위로 맞춰져요. "
         "배열은 헤더 뒤에 길이 4바이트가 붙어요. 참조는 압축 oop로 4바이트이고, 끄면 8바이트가 돼요. "
         "자바 25에서 정식이 된 Compact Object Headers는 헤더를 8바이트로 줄여서, new Object()는 16에서 8바이트로, Point는 24에서 16바이트로 줄었어요. 자바 27에서는 이게 기본값이 됐어요.",
         scenes=[(4.6, "① 객체 = 헤더 12바이트 + 필드 + 패딩"),
                 (4.6, "② 마크 워드 64비트의 배치"),
                 (4.8, "③ 마크 워드는 살아 움직인다 — 해시·잠금·나이"),
                 (4.4, "④ 클래스 포인터: 64비트 주소를 32비트로"),
                 (4.8, "⑤ 필드는 선언 순서가 아니라 빈틈을 채우게"),
                 (4.4, "⑥ 배열: 헤더 + 길이 + 원소"),
                 (4.6, "⑦ 압축 oop: 참조도 4바이트"),
                 (5.0, "⑧ Compact Object Headers: 헤더 8바이트 (25 정식 · 27 기본)")])

ALL = list(range(1, 9))
PX = 19  # 바이트당 픽셀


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


def bar(x, y, total, segs, show, h=40, title=None, scale=PX):
    """segs: (시작 바이트, 길이, 라벨, 색)"""
    out = ""
    if title:
        out += a.text(x, y - 8, title, size=11.5, weight="700", color=TEXT)
    for st, ln, lab, col in segs:
        line, fill = C[col]
        out += a.rect(x + st * scale, y, ln * scale, h, fill, line, rx=3, sw=1.3)
        if lab:
            out += a.text(x + (st + ln / 2) * scale, y + h / 2 + 4, lab, size=10.5 if ln >= 2 else 9, anchor="middle", weight="700", color=line)
    for b in range(0, total + 1, 4):
        out += a.text(x + b * scale, y + h + 13, str(b), size=9.5, anchor="middle", mono=True, color=MUTED)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 객체 = 헤더 + 필드 + 패딩 ───────────────────────────────────
bar(52, 140, 24, [(0, 8, "마크 워드 8", "purple"), (8, 4, "클래스 4", "blue"), (12, 4, "int x", "orange"), (16, 4, "int y", "orange"), (20, 4, "패딩", "gray")], [1],
    title="class Point { int x, y; }  →  24 B (실측)")
bar(52, 236, 16, [(0, 8, "마크 워드 8", "purple"), (8, 4, "클래스 4", "blue"), (12, 4, "패딩", "gray")], [1], title="new Object()  →  16 B")
bar(420, 236, 16, [(0, 8, "마크 워드 8", "purple"), (8, 4, "클래스 4", "blue"), (12, 4, "value", "orange")], [1], title="Integer  →  16 B", scale=19)
a.add(a.text(52, 330, "헤더 12 B = 마크 워드(상태 정보) 8 + 압축된 클래스 포인터 4", size=11.5, weight="700", color=TEXT)
      + a.text(52, 352, "객체 크기는 8의 배수로 맞춤(ObjectAlignmentInBytes=8) → 20이면 24", size=11.2, color=SUB)
      + a.text(52, 374, "그래서 int 필드 둘짜리 Point가 24바이트 — 필드 값은 8바이트, 나머지 16바이트는 '관리비'", size=11.2, color=SUB), show=[1])
strip("크기 측정: ThreadMXBean.getCurrentThreadAllocatedBytes() 차이 ÷ 20만 개", [1], size=12)
note(["객체마다 헤더가 붙어요. 작은 객체일수록 헤더 비중이 커서, int 하나 담는 Integer도 16바이트예요.",
      "패딩은 다음 객체가 8바이트 경계에서 시작하도록 채우는 빈칸이에요. 필드가 꽉 차면 패딩이 0일 수도 있어요.",
      "이 노트의 크기는 모두 JDK 25 기본 설정(G1, 압축 oop, 압축 클래스 포인터)에서 잰 거예요."], [1])

# ── ② 마크 워드 비트 ───────────────────────────────────────────────
MW = [(0, 22, "unused 22", "gray"), (22, 31, "hash 31", "orange"), (53, 4, "gap 4", "gray"), (57, 4, "age 4", "green"), (61, 1, "f", "red"), (62, 2, "lock", "purple")]
for st, ln, lab, col in MW:
    line, fill = C[col]
    x = 52 + st * 11
    # 1~2비트짜리 칸은 글자가 안 들어가서 칸 위에 적음
    lx, ly, an = (x + ln * 11 / 2, 167, "middle") if ln > 2 else (x + 9, 134, "end") if ln == 1 else (x + 2, 134, "start")
    a.add(a.rect(x, 140, ln * 11, 44, fill, line, rx=3, sw=1.3) + a.text(lx, ly, lab, size=12, anchor=an, weight="700", color=line), show=[2])
a.add(mono(52, 202, "63", size=9.5, color=MUTED) + mono(748, 202, "0", size=9.5, color=MUTED, anchor="end")
      + a.text(52, 230, "64비트 마크 워드 (markWord.hpp, 위가 높은 비트)", size=11.5, weight="700", color=TEXT), show=[2])
LOCK = [("01", "잠기지 않음(보통 상태)"), ("00", "가벼운 잠금 — synchronized 중"), ("10", "모니터 — 경쟁·wait로 부풀린 잠금"), ("11", "GC 표시용")]
for k, (b, d) in enumerate(LOCK):
    a.add(mono(64, 262 + k * 26, b, size=12, weight="700", color=C["purple"][0]) + a.text(100, 262 + k * 26, d, size=11.2, color=SUB), show=[2])
a.add(a.rect(420, 240, 336, 140, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)
      + a.text(434, 262, "나머지 칸", size=12, weight="700", color=TEXT)
      + a.text(434, 288, "age 4비트: 젊은 GC를 몇 번 버텼나(최대 15)", size=11, color=SUB)
      + a.text(434, 312, "hash 31비트: identityHashCode를 처음", size=11, color=SUB)
      + a.text(434, 332, "  부를 때 채움(그전엔 0)", size=11, color=SUB)
      + a.text(434, 356, "f(self-fwd): GC가 객체를 못 옮겼을 때의 표시", size=11, color=SUB), show=[2])
strip("unused:22  hash:31  gap:4  age:4  self-fwd:1  lock:2  (64비트, 기본 헤더)", [2], size=12)
note(["마크 워드는 '이 객체의 지금 상태'를 담는 8바이트예요. 필드가 아니라서 자바 코드로는 볼 수 없어요.",
      "MaxTenuringThreshold 기본값이 15인 이유가 age 칸이 4비트라서예요(16-04).",
      "실측은 관찰용 sun.misc.Unsafe로 읽었어요. 실무 코드에서는 쓰지 마세요(15-18)."], [2])

# ── ③ 마크 워드 변화 ───────────────────────────────────────────────
STATES = [("새 객체", "0x0000000000000001", "001", "lock 01 · 해시 없음", "gray"),
          ("identityHashCode", "0x0000017870a05801", "001", "해시 0x2f0e140b가 11번 비트부터", "orange"),
          ("synchronized 안", "0x0000017870a05800", "000", "lock 00 · 해시는 그대로", "purple"),
          ("synchronized 뒤", "0x0000017870a05801", "001", "다시 01", "gray")]
for k, (nm, v, low, d, col) in enumerate(STATES):
    y = 124 + k * 50
    line, fill = C[col]
    a.add(a.rect(44, y, 712, 42, fill, line, rx=6, sw=1.2) + a.text(58, y + 26, nm, size=12, weight="700", color=line)
          + mono(220, y + 26, v, size=12, weight="700") + mono(420, y + 26, "끝 3비트 " + low, size=11.2, color=SUB) + a.text(744, y + 26, d, size=11, anchor="end", color=SUB), show=[3])
a.add(a.rect(44, 330, 712, 52, C["green"][1], C["green"][0], rx=6, sw=1.2) + a.text(58, 352, "젊은 GC를 겪으며 age 칸", size=12, weight="700", color=C["green"][0])
      + mono(58, 372, "0 → 1 → 2 → 3", size=12, weight="700") + a.text(744, 362, "살아남을 때마다 하나씩 · 기준을 넘으면 Old로 승격(16-04)", size=11, anchor="end", color=SUB), show=[3])
strip("Unsafe.getLong(obj, 0) — 헤더의 첫 8바이트를 그대로 읽기 (실측, JDK 25 기본)", [3], size=12)
note(["해시는 처음 물어볼 때 만들어 마크 워드에 적어요. 그래서 같은 객체는 늘 같은 identityHashCode를 돌려줘요(15-02).",
      "자바 25 기본(가벼운 잠금)은 잠글 때 끝 2비트만 00으로 바꾸고, 누가 잠갔는지는 스레드의 잠금 스택에 적어요(14장).",
      "마크 워드 하나로 해시·잠금·GC 나이를 함께 관리해요. 그래서 헤더를 줄이는 일이 어려웠어요(⑧)."], [3])

# ── ④ 클래스 포인터 압축 ───────────────────────────────────────────
a.add(a.rect(44, 124, 330, 120, C["blue"][1], C["blue"][0], rx=8, sw=1.3)
      + a.text(58, 148, "헤더의 클래스 포인터 (4 B)", size=12.3, weight="700", color=C["blue"][0])
      + mono(58, 178, "압축값 0x00001a3c", size=12, weight="700")
      + mono(58, 204, "실제 주소 = 기준 + 압축값 × 8", size=11.3, color=SUB)
      + a.text(58, 230, "64비트 주소를 32비트로 — 객체마다 4 B 절약", size=11, color=SUB), show=[4])
a.add(a.arrow(376, 184, 440, 184, "blue", sw=2), show=[4])
a.add(a.rect(444, 124, 312, 120, C["purple"][1], C["purple"][0], rx=8, sw=1.3)
      + a.text(458, 148, "Compressed Class Space (15-13)", size=12.3, weight="700", color=C["purple"][0])
      + a.text(458, 176, "Klass 구조체가 모여 있는 1 GiB 칸", size=11.2, color=TEXT)
      + a.text(458, 200, "vtable · 필드 정보 · 슈퍼클래스 …", size=11, color=SUB)
      + a.text(458, 226, "모여 있어야 32비트로 가리킬 수 있어요", size=11, color=SUB), show=[4])
a.add(a.rect(44, 256, 712, 126, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(58, 280, "누가 이 포인터를 쓰나", size=12, weight="700", color=TEXT)
      + a.text(58, 306, "· obj.getClass(), instanceof, 형변환 검사 — 헤더에서 Klass를 찾아 확인", size=11.2, color=SUB)
      + a.text(58, 330, "· 가상 메서드 호출 — Klass의 vtable에서 주소를 찾음(15-06)", size=11.2, color=SUB)
      + a.text(58, 354, "· GC — 객체 크기와 참조 필드 위치를 Klass에서 알아냄", size=11.2, color=SUB)
      + a.text(58, 376, "-XX:-UseCompressedClassPointers는 자바 25에서 폐기 예고(실측 경고)", size=10.8, color=MUTED), show=[4])
strip("헤더 = 마크 워드 8 B + 클래스 포인터 4 B (압축) — 압축 안 하면 8 B로 헤더 16 B", [4], size=12)
note(["클래스 포인터는 '이 객체가 무슨 클래스인가'예요. 모든 형 검사와 가상 호출의 출발점이에요.",
      "압축 덕분에 헤더가 16에서 12바이트가 됐고, 남은 4바이트 자리에 int 필드가 들어갈 수 있어요(⑤).",
      "자바 25에서 압축을 끄는 옵션 자체가 폐기 예고됐어요. 앞으로는 늘 압축이에요."], [4])

# ── ⑤ 필드 배치 ───────────────────────────────────────────────────
a.add(mono(52, 132, "class Mix { byte a; long b; byte c; int d; Object e; short f; }   // 선언 순서", size=11.2, weight="700"), show=[5])
bar(52, 156, 32, [(0, 8, "마크 워드", "purple"), (8, 4, "클래스", "blue"), (12, 4, "int d", "orange"), (16, 8, "long b", "orange"), (24, 2, "f", "orange"),
                  (26, 1, "a", "orange"), (27, 1, "c", "orange"), (28, 4, "e(참조)", "green")], [5], scale=21)
a.add(a.text(52, 242, "실측 오프셋: int d@12 · long b@16 · short f@24 · byte a@26 · byte c@27 · Object e@28 → 32 B, 빈칸 0", size=11.2, weight="700", color=TEXT), show=[5])
a.add(a.rect(52, 258, 340, 124, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(66, 280, "배치 규칙 (HotSpot, 자바 15+)", size=12, weight="700", color=TEXT)
      + a.text(66, 304, "· 큰 기본형부터: long/double → int → short → byte", size=11, color=SUB)
      + a.text(66, 326, "· 헤더 뒤 빈틈(12~15)에 맞는 필드를 먼저 끼움", size=11, color=SUB)
      + a.text(66, 348, "· 각 필드는 자기 크기의 배수 위치에", size=11, color=SUB)
      + a.text(66, 370, "· 참조 필드는 모아서 (GC가 훑기 쉽게)", size=11, color=SUB), show=[5])
a.add(a.rect(408, 258, 348, 124, C["orange"][1], C["orange"][0], rx=8, sw=1.2)
      + a.text(422, 280, "상속하면: 부모 필드가 먼저", size=12, weight="700", color=C["orange"][0])
      + mono(422, 306, "class Sub extends Point { byte z; }", size=10.8)
      + mono(422, 330, "int x@12 · int y@16 · byte z@20", size=11.2, weight="700")
      + a.text(422, 354, "부모의 배치는 그대로, 자식은 뒤에 → 24 B", size=11, color=SUB)
      + a.text(422, 374, "(부모 타입으로 봐도 같은 오프셋이어야 하니까)", size=10.6, color=MUTED), show=[5])
strip("선언 순서를 바꿔도 크기는 같아요 — JVM이 다시 배치해요", [5])
note(["뒤죽박죽 선언한 Mix도 빈칸 없이 32바이트로 들어갔어요. 선언 순서를 맞추려고 애쓸 필요는 없어요.",
      "하지만 바꿀 수 없는 것도 있어요. 부모 필드는 자식이 바꿀 수 없고, 헤더와 정렬은 어떤 배치로도 못 없애요.",
      "필드 배치는 명세가 정하지 않아요. HotSpot 15부터의 새 배치 코드(JDK-8237767) 기준이에요."], [5])

# ── ⑥ 배열 ───────────────────────────────────────────────────────
bar(52, 140, 24, [(0, 8, "마크 워드", "purple"), (8, 4, "클래스", "blue"), (12, 4, "길이=1", "red"), (16, 4, "[0]", "orange"), (20, 4, "패딩", "gray")], [6],
    title="new int[1]  →  24 B · 원소 시작 16 (arrayBaseOffset)")
bar(52, 236, 24, [(0, 8, "마크 워드", "purple"), (8, 4, "클래스", "blue"), (12, 4, "길이=5", "red"), (16, 5, "byte ×5", "orange"), (21, 3, "패딩", "gray")], [6],
    title="new byte[5]  →  24 B")
a.add(a.rect(560, 132, 196, 250, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(574, 156, "실측 크기 (B)", size=12, weight="700", color=TEXT)
      + mono(574, 184, "int[0]     16", size=11.3) + mono(574, 208, "int[1]     24", size=11.3) + mono(574, 232, "int[2]     24", size=11.3)
      + mono(574, 256, "long[1]    24", size=11.3) + mono(574, 280, "Object[2]  24", size=11.3)
      + a.text(574, 316, "길이 칸 4 B가 헤더에", size=10.8, color=SUB) + a.text(574, 338, "붙어 배열 헤더 = 16 B", size=10.8, color=SUB)
      + a.text(574, 366, "빈 배열도 16 B", size=10.8, weight="700", color=C["red"][0]), show=[6])
a.add(a.text(52, 330, "배열은 헤더에 '길이' 4바이트가 더 붙어요. arr.length는 이 칸을 읽는 것뿐이에요.", size=11.2, color=SUB)
      + a.text(52, 352, "원소는 빈틈 없이 이어지고, 배열 전체를 8의 배수로 맞춰요.", size=11.2, color=SUB)
      + a.text(52, 374, "length가 int라서 배열 길이의 상한이 약 21억(15-11의 배열 한도 오류).", size=11.2, color=SUB), show=[6])
strip("배열 = 헤더 12 + 길이 4 + 원소들 + 패딩", [6])
note(["boolean[]도 원소 하나에 1바이트예요(비트 하나가 아니라). 비트가 필요하면 BitSet을 써요.",
      "Object[]의 원소는 객체가 아니라 '참조'(압축 oop 4바이트)예요. 객체는 따로 힙 어딘가에 있어요.",
      "빈 배열 하나도 16바이트라서, 자주 만드는 빈 배열은 상수 하나를 공유하는 게 관례예요(List.of() 등)."], [6])

# ── ⑦ 압축 oop ─────────────────────────────────────────────────────
ROWS = [("R1 {Object}", 16, 24), ("Object[2]", 24, 32), ("new String(\"ab\") 객체", 24, 32), ("new ArrayList<>()", 24, 32), ("new HashMap<>()", 48, 64), ("Mix", 32, 40)]
a.add(a.text(52, 132, "참조 크기에 따른 객체 크기 (실측, B)", size=12, weight="700", color=TEXT)
      + a.text(330, 132, "압축 oop(기본)", size=11, weight="700", color=C["green"][0]) + a.text(500, 132, "-XX:-UseCompressedOops", size=11, weight="700", color=C["red"][0]), show=[7])
for k, (nm, on, off) in enumerate(ROWS):
    y = 146 + k * 30
    a.add(mono(52, y + 17, nm, size=11.2) + a.rect(330, y + 4, on * 2.4, 18, C["green"][1], C["green"][0], rx=3, sw=1.1) + mono(336 + on * 2.4, y + 17, str(on), size=11, weight="700", color=C["green"][0])
          + a.rect(500, y + 4, off * 2.4, 18, C["red"][1], C["red"][0], rx=3, sw=1.1) + mono(506 + off * 2.4, y + 17, str(off), size=11, weight="700", color=C["red"][0]), show=[7])
a.add(a.text(52, 344, "압축 oop: 참조를 32비트로 저장, 쓸 때 '기준 + 값 × 8'로 펼침 → 힙 32 GiB까지", size=11.3, weight="700", color=TEXT)
      + a.text(52, 368, "힙이 32 GiB를 넘으면 자동으로 꺼져서, 33 GiB 힙이 31 GiB 힙보다 담는 게 적을 수도 있어요.", size=11.2, color=SUB), show=[7])
strip("-XX:+UseCompressedOops (힙 32 GiB 미만이면 기본으로 켜짐)", [7])
note(["참조가 많은 자료구조일수록 차이가 커요. HashMap 하나가 48에서 64바이트로, 33% 커졌어요.",
      "압축 oop는 객체가 8바이트 경계에 있다는 점을 이용해요. 주소의 아래 3비트는 늘 0이니 저장할 필요가 없죠.",
      "그래서 '힙을 32 GiB보다 약간 크게'는 손해일 수 있어요. 큰 힙이 필요하면 아예 크게 잡거나 31 GiB 이하로(16-17)."], [7])

# ── ⑧ Compact Object Headers ──────────────────────────────────────
bar(52, 136, 8, [(0, 8, "마크 워드 + 클래스(22비트)", "purple")], [8], title="new Object() → 8 B (기본 16 B)", scale=30)
bar(330, 136, 16, [(0, 8, "헤더 8", "purple"), (8, 4, "int x", "orange"), (12, 4, "int y", "orange")], [8], title="Point → 16 B (기본 24 B)", scale=26)
CMP = [("new Object()", 16, 8), ("Long", 24, 16), ("Point {int,int}", 24, 16), ("int[1]", 24, 16), ("HashMap", 48, 40)]
for k, (nm, d, c) in enumerate(CMP):
    y = 214 + k * 30
    a.add(mono(52, y + 17, nm, size=11.2) + a.rect(220, y + 4, d * 4, 18, C["gray"][1], C["gray"][0], rx=3, sw=1.1) + mono(226 + d * 4, y + 17, str(d), size=10.8, color=MUTED)
          + a.rect(500, y + 4, c * 4, 18, C["green"][1], C["green"][0], rx=3, sw=1.1) + mono(506 + c * 4, y + 17, str(c), size=10.8, weight="700", color=C["green"][0]), show=[8])
a.add(a.text(220, 208, "기본 헤더", size=10.8, weight="700", color=MUTED) + a.text(500, 208, "-XX:+UseCompactObjectHeaders", size=10.8, weight="700", color=C["green"][0]), show=[8])
a.add(a.text(52, 376, "마크 워드의 안 쓰던 22비트에 클래스 포인터를 넣어 헤더를 12 → 8 B로", size=11.2, weight="700", color=TEXT), show=[8])
strip("자바 24 실험(JEP 450) → 25 정식·선택(JEP 519) → 27 기본값(JEP 534)", [8], size=12)
note(["작은 객체가 많은 앱일수록 효과가 커요. 실측 new Object()는 절반, Point·Long·int[1]은 3분의 2가 됐어요.",
      "대가는 클래스 포인터가 22비트라 담을 수 있는 클래스 수에 상한이 생기는 것, 잠금이 늘 가벼운 잠금 방식이어야 하는 것이에요.",
      "자바 25에서는 옵션으로 켜고, 자바 27부터는 기본으로 켜져 있어요(-XX:-UseCompactObjectHeaders로 끌 수 있음)."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "15-14_layout.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
