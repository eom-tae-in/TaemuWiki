"""00-03 자바 공장 세계관 — 원고에서 공장까지 전경 투어"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 500
a = Anim(W, H, "🏭 자바 공장 — 한눈에 보기", "이 정리본의 모든 비유가 사는 곳",
         "개발자가 쓴 .java 원고를 javac가 바이트코드(.class)로 번역하고, JVM 공장의 클래스 로더가 이를 메서드 영역에 들인다. "
         "스레드는 스택에 프레임을 쌓으며 일하고, 객체는 힙에 만들어져 스택의 참조가 가리킨다. JIT는 자주 쓰는 코드를 기계어로 바꾸고 GC는 GC 루트에서 닿지 않는 객체를 치운다.",
         scenes=[(2.5, "① 개발자가 사람이 읽기 쉬운 원고(.java)를 써요"),
                 (3.0, "② 번역가 javac가 공장 공용어(바이트코드 .class)로 옮겨요"),
                 (3.5, "③ 자재 반입 담당(클래스 로더)이 설계도를 보관실(메서드 영역)에 들여요"),
                 (3.0, "④ 직원(스레드)이 작업대(스택)에 작업 메모(프레임)를 쌓으며 일해요"),
                 (3.5, "⑤ 만든 물건(객체)은 공용 창고(힙)에, 작업대엔 위치표(참조)만"),
                 (5.0, "⑥ 자주 하는 일은 숙련공(JIT)이 외우고, 버려진 물건은 정리반(GC)이 치워요")])

# ── 공장 밖: 개발자 영역 ───────────────────────────────────────────────
a.static(a.panel(24, 60, 196, 380, "공장 밖 (개발자 책상)"))
a.add(a.box(44, 100, 156, 46, "gray", "📄 Hello.java", size=13, mono=True, bold=True), show=None)
a.add(a.text(122, 162, "사람이 쓰는 원고 (소스 코드)", size=11, color=SUB, anchor="middle"))
a.add(a.arrow(122, 172, 122, 204, "gray"), show=[2, 3, 4, 5, 6])
a.add(a.box(44, 206, 156, 40, "gray", "🧑‍💼 javac (번역가)", size=12.5, mono=False, bold=True), show=[2, 3, 4, 5, 6])
a.add(a.arrow(122, 252, 122, 284, "purple"), show=[2, 3, 4, 5, 6])
# .class 칩: 장면 2에 등장, 장면 3에서 메서드 영역으로 이동
CLS_X, CLS_Y = 44, 288
a.add(a.text(122, 346, "공용어 지시서 (바이트코드)", size=11, color=SUB, anchor="middle"), show=[2])
a.add(a.text(122, 346, "어느 OS 공장에서도 그대로 읽혀요", size=11, color=SUB, anchor="middle"), show=[3, 4, 5, 6])

# ── 공장: JVM ──────────────────────────────────────────────────────────
a.add(a.rect(236, 60, 540, 380, "#FFFFFF", "#D6D2C8", rx=10), show=[3, 4, 5, 6])
a.add(a.text(250, 80, "🏭 JVM — 어느 운영체제에 지어도 내부가 똑같은 공장", size=12.5, color=MUTED, weight="700"),
      show=[3, 4, 5, 6])
# 클래스 로더 (입구)
a.add(a.box(252, 96, 170, 44, "yellow", "🚚 자재 반입 (클래스 로더)", size=11.5, mono=False, bold=True), show=[3])
a.add(a.box(252, 96, 170, 44, "gray", "🚚 자재 반입 (클래스 로더)", size=11.5, mono=False), show=[4, 5, 6])
a.add(a.path_arrow("M 422 118 C 480 118, 520 118, 578 118", "purple", sw=2), show=[3])
# 메서드 영역
a.add(a.rect(574, 92, 190, 116, C["purple"][1], C["purple"][0], rx=8), show=[3, 4, 5, 6])
a.add(a.text(669, 110, "🟪 설계도 보관실", size=12, anchor="middle", weight="700"), show=[3, 4, 5, 6])
a.add(a.text(669, 194, "(메서드 영역 · Metaspace)", size=10.5, color=SUB, anchor="middle"), show=[3, 4, 5, 6])
# 스택
a.add(a.rect(252, 224, 170, 200, C["blue"][1], C["blue"][0], rx=8), show=[4, 5, 6])
a.add(a.text(337, 242, "🟦 작업대 (스택)", size=12, anchor="middle", weight="700"), show=[4, 5, 6])
a.add(a.text(337, 258, "직원 = 스레드 main", size=10.5, color=SUB, anchor="middle"), show=[4, 5, 6])
a.add(a.box(266, 376, 142, 34, "blue", "main() 프레임", size=12, mono=False), show=[4, 5, 6])
a.add(a.box(266, 336, 142, 34, "blue", "greet() 프레임", size=12, mono=False), show=[4, 5, 6])
a.add(a.text(337, 300, "↑ 메서드를 부를 때마다", size=10.5, color=SUB, anchor="middle"), show=[4])
a.add(a.text(337, 316, "작업 메모가 쌓여요", size=10.5, color=SUB, anchor="middle"), show=[4])
# 힙
a.add(a.rect(438, 224, 326, 200, C["orange"][1], C["orange"][0], rx=8), show=[5, 6])
a.add(a.text(601, 242, "🟧 공용 창고 (힙) — 모든 직원이 함께 써요", size=12, anchor="middle", weight="700"), show=[5, 6])
a.add(a.box(470, 320, 128, 36, "orange", "Greeting 객체", size=12, mono=False, bold=True), show=[5, 6])
a.add(a.box(620, 270, 120, 36, "orange", "String \"안녕\"", size=12, mono=False), show=[5])
a.add(a.box(620, 270, 120, 36, "red", "String \"안녕\"", size=12, mono=False), show=[6])
a.add(a.arrow(408, 353, 466, 340, "orange", sw=1.8), show=[5, 6])
a.add(a.text(437, 330, "위치표", size=10.5, color=SUB, anchor="middle"), show=[5])
a.add(a.arrow(408, 390, 616, 294, "orange", sw=1.6, dash="4 3"), show=[5])
a.add(a.text(680, 326, "🧹 GC 루트에서 닿지 않음", size=11, color=C["red"][0], anchor="middle", weight="700"), show=[6])
a.add(a.text(680, 342, "→ 정리반(GC)이 치워요", size=11, color=C["red"][0], anchor="middle", weight="700"), show=[6])
# JIT
a.add(a.badge(272, 268, "⚡ 숙련공 JIT", color="yellow", size=11.5), show=[6])
a.add(a.text(337, 310, "자주 하는 일은 외워서", size=10.5, color=SUB, anchor="middle"), show=[6])
a.add(a.text(337, 324, "기계어로 바로 처리", size=10.5, color=SUB, anchor="middle"), show=[6])
a.add(a.text(122, 386, "색의 뜻 (정리본 전체 공통)", size=11, color=TEXT, anchor="middle", weight="700"), show=[6])
a.add(a.text(122, 404, "파랑 = 내 것 · 주황 = 모두의 것", size=10.5, color=SUB, anchor="middle"), show=[6])
a.add(a.text(122, 420, "보라 = 설계도", size=10.5, color=SUB, anchor="middle"), show=[6])
# .class 칩은 메서드 영역보다 나중에 그려야 가려지지 않아요
a.add(a.box(CLS_X, CLS_Y, 156, 40, "purple", "📜 Hello.class", size=13, mono=True, bold=True),
      show=[2, 3, 4, 5, 6], pos={3: (547, -148)})

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("00-03_java-factory-world.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
