"""02-07 javac와 java — 소스 폴더 → javac → 클래스 파일 폴더 → java -cp → 클래스 로딩 (실행 결과는 JDK 25 그대로)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 520
a = Anim(W, H, "javac로 만들고, java로 찾아서 실행하기", "패키지 = 폴더, 클래스패스 = 찾는 곳",
         "패키지 com.example의 App.java와 Greeter.java를 javac -d out으로 컴파일하면 out/com/example 아래에 클래스 파일이 생긴다. "
         "java -cp out com.example.App은 클래스패스 out에서 App.class를 찾아 불러오고, App이 Greeter를 처음 쓸 때 Greeter.class를 "
         "같은 방식으로 찾는다. 없으면 NoClassDefFoundError가 난다. java App.java는 메모리에서 컴파일해 바로 실행한다.",
         scenes=[(3.5, "① 소스는 패키지 이름대로 폴더에 둬요: com.example → com/example/"),
                 (3.5, "② javac -d out: .class도 패키지 폴더 그대로 out 아래에 만들어요"),
                 (4.0, "③ java -cp out com.example.App: 클래스패스에서 App.class를 찾아 불러요"),
                 (3.5, "④ App이 Greeter를 처음 쓰는 순간, Greeter.class도 같은 방법으로 찾아요"),
                 (3.5, "⑤ 클래스패스에 없으면 → NoClassDefFoundError (실행 중에 터져요)"),
                 (4.0, "⑥ java App.java (11+): 메모리에서 컴파일하고 바로 실행 — .class는 안 남아요")])

def tree(x, y, rows, show, color_of=None):
    for i, (indent, label, kind) in enumerate(rows):
        yy = y + i * 28
        tx = x + indent * 18
        if kind == "dir":
            a.add(a.text(tx, yy + 16, "📁 " + label, size=12.5, color=SUB, mono=True), show=show)
        else:
            col = color_of(label) if color_of else "purple"
            line, fill = C[col]
            w = len(label) * 8.2 + 20
            a.add(a.rect(tx, yy, w, 22, fill, line, rx=5, sw=1.3) +
                  a.text(tx + 10, yy + 15.5, label, size=12, mono=True, weight="700"), show=show)

# A: 소스 폴더
a.static(a.panel(24, 62, 240, 190, "src/  (소스, 사람이 씀)"))
tree(40, 92, [(0, "com/", "dir"), (1, "example/", "dir"), (2, "App.java", "f"), (2, "Greeter.java", "f")],
     None, lambda l: "gray")
a.add(a.text(40, 236, "package com.example;  ← 폴더와 같아야 해요", size=10.5, color=MUTED), show=[1])

# javac
a.static(a.box(286, 136, 92, 40, "purple", "javac -d out", size=11.5, bold=True))
a.add(a.arrow(264, 156, 284, 156, "purple") + a.arrow(378, 156, 404, 156, "purple"), show=[2, 3, 4, 5])

# B: 클래스 파일 폴더
a.static(a.panel(406, 62, 370, 190, "out/  (클래스 파일, javac가 만듦)"))
tree(422, 92, [(0, "com/", "dir"), (1, "example/", "dir"), (2, "App.class", "f"), (2, "Greeter.class", "f")],
     [2, 3, 4], lambda l: "blue")
tree(422, 92, [(0, "com/", "dir"), (1, "example/", "dir"), (2, "App.class", "f")], [5], lambda l: "blue")
a.add(a.rect(458, 176, 150, 22, C["red"][1], C["red"][0], rx=5, sw=1.3, dash="4 3") +
      a.text(468, 191, "Greeter.class 없음", size=12, mono=True, weight="700", color=C["red"][0]), show=[5])
a.add(a.text(591, 160, "(아직 비어 있어요)", size=12, color=MUTED, anchor="middle"), show=[1])
a.add(a.rect(407, 63, 368, 188, "#F1F3F5", None, rx=10) +
      a.text(591, 160, "디스크에 .class를 만들지 않아요", size=12.5, color=MUTED, anchor="middle", weight="700"), show=[6])

# C: 실행
a.static(a.panel(24, 268, 752, 196))
CMD = {3: "$ java -cp out com.example.App", 4: "$ java -cp out com.example.App", 5: "$ java -cp out com.example.App",
       6: "$ java src/com/example/App.java"}
for s, c in CMD.items():
    a.add(a.text(44, 296, c, size=13.5, mono=True, weight="700"), show=[s])
a.add(a.text(44, 296, "$ javac -d out src/com/example/*.java", size=13.5, mono=True, weight="700"), show=[2])
a.add(a.text(44, 296, "실행 칸 — 아직 아무것도 실행하지 않았어요", size=12.5, color=MUTED), show=[1])

# JVM 상자
a.add(a.rect(44, 312, 300, 136, "#FFFFFF", C["blue"][0], rx=9, sw=1.6) +
      a.text(58, 332, "JVM", size=12.5, weight="700", color=C["blue"][0]) +
      a.text(58, 352, "클래스패스 = out", size=12, mono=True, color=SUB), show=[3, 4, 5])
a.add(a.rect(44, 312, 300, 136, "#FFFFFF", C["blue"][0], rx=9, sw=1.6) +
      a.text(58, 332, "JVM (+ 메모리 안의 javac)", size=12.5, weight="700", color=C["blue"][0]) +
      a.text(58, 352, "소스를 읽어 바로 컴파일", size=12, color=SUB), show=[6])
a.add(a.text(58, 378, "불러온 클래스:", size=12, color=SUB), show=[3, 4, 5, 6])
a.add(a.box(156, 364, 120, 24, "green", "com.example.App", size=11.5, bold=True), show=[3, 4, 5, 6])
a.add(a.box(156, 394, 140, 24, "green", "com.example.Greeter", size=11.5, bold=True), show=[4, 6])
# 찾으러 가는 화살표
a.add(a.path_arrow("M 290 376 C 380 376, 380 160, 436 160", "blue", sw=1.6, dash="5 3"), show=[3])
a.add(a.path_arrow("M 300 406 C 400 406, 380 188, 436 188", "blue", sw=1.6, dash="5 3"), show=[4])
# 출력/오류
a.add(a.text(480, 348, "출력:", size=12, color=SUB) + a.text(480, 372, "안녕, 자바!", size=15, weight="700",
                                                              color=C["green"][0]), show=[4, 6])
a.add(a.text(370, 340, "Exception in thread \"main\"", size=11.5, mono=True, color=C["red"][0]) +
      a.text(370, 360, "java.lang.NoClassDefFoundError:", size=11.5, mono=True, color=C["red"][0], weight="700") +
      a.text(370, 380, "  com/example/Greeter", size=11.5, mono=True, color=C["red"][0], weight="700") +
      a.text(370, 410, "App은 불렀는데, Greeter가 필요한 순간 못 찾았어요", size=11.5, color=SUB), show=[5])
a.add(a.text(480, 410, "다른 소스 파일(Greeter.java)도 찾아", size=11.5, color=SUB) + a.text(480, 428, "함께 컴파일해요 (22+)", size=11.5, color=SUB), show=[6])
a.add(a.text(480, 348, "App.class를 찾았어요 → 불러오기", size=12, color=SUB), show=[3])
a.add(a.text(480, 410, "필요할 때 하나씩 불러와요(지연 로딩)", size=11.5, color=SUB), show=[4])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("02-07_compile-run.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
