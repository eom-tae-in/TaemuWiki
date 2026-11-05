"""04-19 중첩 클래스 — 내부 클래스 객체의 숨은 this$0가 바깥 객체를 붙잡는 누수"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "내부 클래스가 바깥 객체를 붙잡는다", "숨은 필드 this$0와 GC 루트 (JDK 25)",
         "10MB 이미지를 가진 Screen 객체를 만들고 screen.new Handler()로 내부 클래스 객체를 만들면, 핸들러 안에 숨은 필드 this$0가 "
         "Screen을 가리켜요. 핸들러를 static 리스트에 등록한 뒤 screen 변수를 버려도, static 리스트 → 핸들러 → this$0 → Screen으로 "
         "닿을 수 있어서 GC가 치우지 못해요. 화면을 열 때마다 10MB씩 쌓여요. static 중첩 클래스로 바꾸면 this$0가 없어서 핸들러만 남고 "
         "Screen은 회수돼요.",
         scenes=[(2.8, "① Screen screen = new Screen(); → 10MB 이미지를 가진 바깥 객체"),
                 (3.2, "② screen.new Handler() → 핸들러 안에 컴파일러가 만든 숨은 필드 this$0 = screen"),
                 (3.0, "③ LISTENERS.add(handler) → 오래 사는 static 리스트에 핸들러 등록"),
                 (3.2, "④ screen = null; 화면은 닫았는데… static 리스트 → 핸들러 → this$0 → Screen 경로가 살아 있어요"),
                 (3.0, "⑤ GC: 닿을 수 있으니 Screen(10MB)은 살아남아요 — 누수"),
                 (3.0, "⑥ 화면을 열고 닫을 때마다 반복 → 10MB씩 쌓여요 (실측 20번에 약 200MB)"),
                 (3.2, "⑦ 해결: static class Handler → this$0 없음 → 등록돼 있어도 Screen과 연결이 없어요"),
                 (3.2, "⑧ screen = null 후 GC → Screen은 회수, 작은 핸들러만 남아요 (+0 MB)")])

a.static(a.rect(20, 58, 760, 40, "#FFFFFF", C["gray"][0], rx=8, sw=1.2))
CODE = {1: "Screen screen = new Screen();          // byte[] image = 10MB",
        2: "Screen.Handler h = screen.new Handler();   // 내부 클래스",
        3: "LISTENERS.add(h);                      // static List",
        4: "screen = null;                         // 화면 닫음",
        5: "System.gc();",
        6: "for (…20번) { 화면 열기 → 핸들러 등록 → 화면 닫기 }",
        7: "static class Handler { … }             // static 중첩으로 변경",
        8: "screen = null;  System.gc();"}
for sc, code in CODE.items():
    a.add(a.text(36, 84, code, size=13.5, mono=True, weight="700"), show=[sc])

# GC 루트 패널
a.static(a.rect(20, 110, 230, 380, C["blue"][1], C["blue"][0], rx=10, sw=1.3) +
         a.text(32, 130, "🟦 GC 루트", size=12, weight="700", color=C["blue"][0]) +
         a.text(32, 148, "(여기서 닿으면 살아남음)", size=11, color=SUB))
a.static(a.rect(264, 110, 516, 380, C["orange"][1], C["orange"][0], rx=10, sw=1.3) +
         a.text(276, 130, "🟧 힙", size=12, weight="700", color=C["orange"][0]))

def var_screen(null=False, hl=False):
    out = a.box(34, 170, 202, 36, "yellow" if hl else "blue", "", size=12)
    out += a.text(46, 193, "스택: screen", size=12.5, mono=True, weight="700")
    out += a.text(224, 193, "null" if null else "●", size=13 if null else 15, mono=null, anchor="end",
                  color=MUTED if null else C["blue"][0])
    return out
def var_list(hl=False, n=None):
    out = a.box(34, 330, 202, 36, "yellow" if hl else "blue", "", size=12)
    out += a.text(46, 353, "static LISTENERS", size=12.5, mono=True, weight="700")
    out += a.text(224, 354, "●", size=15, color=C["blue"][0], anchor="end")
    if n:
        out += a.text(46, 384, n, size=11.5, color=SUB)
    return out

def screen_obj(x, y, w=230, state="normal", label="Screen 객체", small=False):
    colors = {"normal": C["orange"], "hl": C["yellow"], "leak": C["red"], "gone": C["gray"]}
    line, fill = colors[state]
    h = 70 if small else 120
    out = a.rect(x, y, w, h, fill, line, rx=8, sw=1.8 if state in ("hl", "leak") else 1.3, dash="5 4" if state == "gone" else None)
    out += a.text(x + 12, y + 20, label, size=12.5, weight="700", color=line)
    if not small:
        out += a.rect(x + 12, y + 32, w - 24, 72, "#FFFFFF", C["gray"][0], rx=4, sw=1)
        out += a.text(x + w / 2, y + 66, "byte[] image", size=13, mono=True, weight="700", anchor="middle")
        out += a.text(x + w / 2, y + 88, "10 MB", size=13, weight="700", anchor="middle", color=line)
    else:
        out += a.text(x + 12, y + 46, "image 10MB", size=12, mono=True, color=line)
    return out

def handler(x, y, inner=True, hl=False):
    line, fill = C["yellow"] if hl else C["purple"]
    out = a.rect(x, y, 200, 74 if inner else 50, fill, line, rx=8, sw=1.6 if hl else 1.3)
    out += a.text(x + 12, y + 20, "Handler 객체" + ("" if inner else " (static)"), size=12.5, weight="700", color=line)
    if inner:
        out += a.rect(x + 12, y + 32, 176, 30, "#FFFFFF", C["gray"][0], rx=4, sw=1)
        out += a.text(x + 22, y + 52, "숨은 필드 this$0 ●", size=12, mono=True, weight="700", color=C["red"][0])
    else:
        out += a.text(x + 12, y + 40, "바깥 참조 없음", size=12, color=SUB)
    return out

SX, SY = 290, 160          # Screen
HX, HY = 560, 330          # Handler
def arrow_screen_var():
    return a.path_arrow(f"M 236 188 C 262 188, 262 {SY + 40}, {SX - 2} {SY + 40}", "blue", sw=1.8)
def arrow_list_handler():
    return a.path_arrow(f"M 236 348 C 380 348, 420 {HY + 30}, {HX - 2} {HY + 30}", "blue", sw=1.8)
def arrow_this0(color="red"):
    return a.path_arrow(f"M {HX + 160} {HY + 47} C {HX + 230} {HY + 47}, {HX + 160} {SY + 60}, {SX + 232} {SY + 60}", color, sw=2.2)

a.add(var_screen(hl=True) + var_list() + screen_obj(SX, SY, state="hl") + arrow_screen_var(), show=[1])
a.add(var_screen() + var_list() + screen_obj(SX, SY) + arrow_screen_var() + handler(HX, HY, hl=True) + arrow_this0() +
      a.text(HX + 40, HY - 14, "컴파일러가 몰래 넣은 참조", size=11.5, color=C["red"][0], weight="700"), show=[2])
a.add(var_screen() + var_list(hl=True) + screen_obj(SX, SY) + arrow_screen_var() + handler(HX, HY) + arrow_this0() + arrow_list_handler(), show=[3])
a.add(var_screen(null=True, hl=True) + var_list() + screen_obj(SX, SY, state="leak") + handler(HX, HY) + arrow_this0() + arrow_list_handler() +
      a.badge(SX + 6, SY + 130, "아직 닿을 수 있음!", "red", size=11.5), show=[4])
a.add(var_screen(null=True) + var_list() + screen_obj(SX, SY, state="leak") + handler(HX, HY) + arrow_this0() + arrow_list_handler() +
      a.badge(SX + 6, SY + 130, "GC 후에도 살아남음 (10MB)", "red", size=11.5), show=[5])
# ⑥ 쌓이는 모습
stack = ""
for i in range(3):
    stack += screen_obj(SX + i * 8, SY + i * 52, w=230, state="leak", label=f"Screen #{i + 1}", small=True)
a.add(var_screen(null=True) + var_list(n="핸들러 20개 = 화면 20개 붙잡음") + stack + handler(HX, HY) + arrow_this0() + arrow_list_handler() +
      a.badge(SX + 6, 420, "열고 닫을 때마다 +10MB", "red", size=11.5), show=[6])
a.add(var_screen() + var_list() + screen_obj(SX, SY) + arrow_screen_var() + handler(HX, HY, inner=False, hl=True) + arrow_list_handler() +
      a.badge(HX, HY + 64, "this$0 없음", "green", size=11.5), show=[7])
a.add(var_screen(null=True) + var_list() + screen_obj(SX, SY, state="gone", label="Screen 객체 (회수됨)") + handler(HX, HY, inner=False) + arrow_list_handler() +
      a.badge(SX + 6, SY + 130, "GC가 회수 → +0 MB", "green", size=11.5), show=[8])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("04-19_inner-class-leak.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
