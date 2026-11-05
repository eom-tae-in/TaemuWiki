"""19-05 동적 프록시 — JDK Proxy가 호출을 처리기로 돌리는 길, self-invocation 함정, 클래스 기반 프록시(위임형 vs 상속형), 해결책과 비용"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "진짜 객체 앞에 끼어드는 대리인", "동적 프록시와 self-invocation 함정",
         "동적 프록시는 실행 중에 만든 클래스예요. 호출자는 프록시를 진짜 객체로 알고 부르고, 프록시는 그 호출을 처리기(InvocationHandler)로 넘겨 "
         "앞뒤에 트랜잭션 같은 일을 붙인 뒤 진짜 객체에 전달해요. 실측으로 JDK 25의 프록시 클래스는 jdk.proxy1.$Proxy0이고 final이며, "
         "메서드마다 Method 필드(m0~m5)를 들고 h.invoke(this, m4, args)를 부르는 똑같은 모양이었어요. "
         "진짜 객체 안에서 this.audit()를 부르면 프록시를 거치지 않아 audit의 @Tx가 걸리지 않았어요(self-invocation). "
         "클래스를 상속하는 프록시도 스프링처럼 별도 대상에 위임하면 똑같이 우회됐고, super로 자기 몸통을 부르는 방식만 가로챘어요. final 메서드는 어느 쪽도 못 가로챘어요. "
         "비용은 JDK 프록시 3.5 ns, 생성한 하위 클래스 2.3~2.9 ns, 처리기가 매번 getMethod를 하면 27~71 ns였어요.",
         scenes=[(4.6, "① 프록시가 없을 때: 직접 호출"),
                 (5.2, "② JDK 동적 프록시: 처리기로 돌아가는 길"),
                 (5.4, "③ 실행 중에 만들어진 $Proxy0의 정체"),
                 (5.6, "④ self-invocation: this는 프록시가 아니에요"),
                 (5.2, "⑤ 클래스 기반 프록시: 상속해서 덮어쓰기"),
                 (5.6, "⑥ 위임형 vs 상속형 (실측 기록)"),
                 (5.6, "⑦ 피하는 법과 비용 (요약)")])
ALL = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=11.5, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def code_box(x, y, w, h, title, lines, show, col="blue", hl=None, hlcol="yellow", lh=20, size=11):
    line, fill = C[col]
    out = a.rect(x, y, w, h, "#FFFFFF", line, rx=8, sw=1.3) + a.text(x + 12, y + 20, title, size=11, weight="700", color=line)
    for k, s in enumerate(lines):
        yy = y + 44 + k * lh
        if hl and k in hl:
            out += a.rect(x + 6, yy - 14, w - 12, lh - 1, C[hlcol][1], C[hlcol][0], rx=4, sw=1)
        out += mono(x + 14, yy, s, size=size, color=MUTED if s.strip().startswith("//") else TEXT)
    a.add(out, show=show)


def rows(x, y, w, items, show, h=28, gap=6, size=10.8):
    out = ""
    for k, (s, col) in enumerate(items):
        line, fill = C[col]
        yy = y + k * (h + gap)
        out += a.rect(x, yy, w, h, fill, line, rx=6, sw=1.1) + a.text(x + 12, yy + h / 2 + 4, s, size=size, color=TEXT)
    a.add(out, show=show)


def obj(x, y, w, h, col, title, sub, show, dash=None):
    line, fill = C[col]
    a.add(a.rect(x, y, w, h, fill, line, rx=8, sw=1.5, dash=dash) + a.text(x + w / 2, y + 22, title, size=12, anchor="middle", weight="700", color=line, mono=True)
          + "".join(a.text(x + w / 2, y + 42 + k * 17, s, size=10.4, anchor="middle", color=SUB) for k, s in enumerate(sub)), show=show)


def log_box(x, y, w, title, items, show, col="gray"):
    line, fill = C[col]
    out = a.rect(x, y, w, 26 + len(items) * 22, "#FFFFFF", line, rx=8, sw=1.2) + a.text(x + 12, y + 18, title, size=10.8, weight="700", color=line)
    for k, (s, c) in enumerate(items):
        out += mono(x + 14, y + 40 + k * 22, s, size=10.6, color=C[c][0] if c != "text" else TEXT, weight="700" if c not in ("text", "gray") else None)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 장면 1: 직접 호출
obj(44, 150, 150, 70, "blue", "호출자", ["컨트롤러 등", "api.place(\"책\")"], [1])
a.add(a.rect(300, 124, 300, 196, C["orange"][1], C["orange"][0], rx=10, sw=1.5) + a.text(450, 146, "OrderService (진짜 객체)", size=12, anchor="middle", weight="700", color=C["orange"][0]), show=[1])
code_box(316, 160, 268, 70, "@Tx place(item)", ["log(\"place 본문\");", "return \"주문(\"+item+\")+\" + audit(item);"], [1], "orange", lh=18, size=10.4)
code_box(316, 240, 268, 66, "@Tx audit(item)", ["log(\"audit 본문\"); return \"감사\";"], [1], "orange", lh=18, size=10.4)
a.add(a.arrow(194, 185, 312, 190, "blue", sw=2) + a.path_arrow("M 584 214 C 640 222 640 262 588 270", "orange", sw=1.8)
      + a.text(646, 246, "this.audit()", size=10.4, color=C["orange"][0], mono=True, weight="700"), show=[1])
a.add(a.text(44, 350, "@Tx는 '여기 트랜잭션이 필요해요'라는 표시일 뿐이에요. 누가 읽어 주지 않으면 아무 일도 안 일어나요(19-03).", size=11, color=TEXT)
      + a.text(44, 374, "기록: [place 본문, audit 본문] — 트랜잭션 시작·커밋은 어디에도 없어요", size=11, color=MUTED, mono=False), show=[1])
strip("OrderApi api = new OrderService();  api.place(\"책\");", [1])
note(["코드를 고치지 않고 '모든 @Tx 메서드 앞뒤에 트랜잭션'을 붙이고 싶어요. 방법은 두 가지예요.",
      "① 바이트코드를 직접 고치기(AspectJ 위빙·에이전트, 19-07·19-08) ② 진짜 객체 앞에 대리인(프록시)을 세우기.",
      "스프링 AOP·@Transactional·@Async·@Cacheable이 ②를 써요. 이 노트는 ②가 어떻게 생겼고 어디서 새는지 봐요."], [1])

# 장면 2: JDK 동적 프록시 경로
obj(36, 150, 120, 74, "blue", "호출자", ["api.place(\"책\")", "프록시인 줄 몰라요"], [2])
obj(186, 136, 168, 102, "purple", "$Proxy0", ["implements OrderApi", "실행 중에 만든 클래스", "final · jdk.proxy1"], [2])
obj(384, 136, 196, 102, "yellow", "TxHandler", ["invoke(proxy, m, args)", "@Tx면 [TX 시작]", "m.invoke(target, args)", ], [2])
obj(610, 150, 150, 74, "orange", "OrderService", ["진짜 객체(target)", "place 본문 실행"], [2])
a.add(a.arrow(156, 187, 182, 187, "blue", sw=2) + a.arrow(354, 187, 380, 187, "purple", sw=2) + a.arrow(580, 187, 606, 187, "yellow", sw=2), show=[2])
rows(44, 262, 712, [("1  호출자가 api.place(\"책\") → 실제로는 $Proxy0.place가 받음", "blue"),
                    ("2  $Proxy0.place = h.invoke(this, m4, new Object[]{\"책\"})   — 모든 메서드가 이 한 줄", "purple"),
                    ("3  처리기: [TX 시작 place] → m.invoke(target, args) → [TX 커밋 place]  (finally로 커밋 흉내)", "yellow")], [2], h=28, gap=6, size=10.8)
a.add(a.text(44, 380, "Proxy.newProxyInstance(로더, new Class<?>[]{OrderApi.class}, new TxHandler(target))", size=10.6, color=MUTED, mono=True), show=[2])
strip("OrderApi api = (OrderApi) Proxy.newProxyInstance(…, handler);", [2])
note(["JDK 프록시는 '인터페이스를 구현한 클래스'를 실행 중에 만들어요. 그래서 인터페이스로만 받을 수 있어요.",
      "실측: proxy instanceof OrderApi true · instanceof OrderService false · (OrderService) proxy → ClassCastException.",
      "어떤 메서드가 불렸는지는 Method 객체로, 인자는 Object[]로 받아요. 처리기 하나가 모든 메서드를 처리해요."], [2], "purple")

# 장면 3: $Proxy0의 정체 (javap)
code_box(44, 118, 404, 266, "javap -p -c jdk/proxy1/$Proxy0.class (요약)", [
    "public final class $Proxy0 extends Proxy",
    "                    implements OrderApi {",
    "  private static final Method m0, m1, … m5;",
    "  public $Proxy0(InvocationHandler h) { super(h); }",
    "  public final String place(String s) {",
    "    return (String) h.invoke(this, m4,",
    "                             new Object[]{s});",
    "  } // Error·RuntimeException은 그대로 던지고",
    "    // 선언 안 한 검사 예외는 UndeclaredThrowable…로",
    "  // equals·hashCode·toString·audit·hello도 같은 모양",
], [3], "purple", hl=[4, 5, 6], lh=21, size=10.5)
rows(464, 118, 292, [("Method 필드 m0~m5: 메서드 6개(Object 3 + OrderApi 3)", "purple"),
                     ("hashCode → (Integer) 결과 .intValue()", "purple"),
                     ("처리기가 null을 주면 hashCode → NPE", "red"),
                     ("toString() → 처리기 결과 그대로(null)", "red"),
                     ("default hello → invokeDefault(16)", "green"),
                     ("캐시: (로더, 인터페이스 목록·순서)당 1개", "gray"),
                     ("[A, B]와 [B, A]는 다른 클래스($Proxy3·4)", "gray")], [3], h=30, gap=6, size=10.4)
strip("-Djdk.proxy.ProxyGenerator.saveGeneratedFiles=true  → .class로 저장", [3], size=12)
note(["프록시 클래스는 손으로 쓴 클래스와 다르지 않은 진짜 바이트코드예요. 다만 실행 중에 만들어 바로 정의했을 뿐이에요.",
      "Object의 equals·hashCode·toString까지 처리기로 가요. 처리기를 대충 짜면 HashMap에 넣는 순간 터질 수 있어요.",
      "같은 인터페이스 조합이면 클래스를 다시 쓰고(캐시) 객체만 새로 만들어요. 처리기는 객체마다 따로예요."], [3], "purple")

# 장면 4: self-invocation
obj(36, 150, 112, 74, "blue", "호출자", ["proxy.place()"], [4])
obj(168, 136, 132, 102, "purple", "$Proxy0", ["h.invoke(…)"], [4])
obj(318, 136, 120, 102, "yellow", "TxHandler", ["[TX 시작 place]", "m.invoke(target)"], [4])
a.add(a.rect(458, 122, 302, 136, C["orange"][1], C["orange"][0], rx=10, sw=1.5) + a.text(609, 142, "OrderService (target)", size=12, anchor="middle", weight="700", color=C["orange"][0])
      + mono(474, 170, "place(): log(\"place 본문\");", size=10.4) + mono(474, 190, "         … + this.audit(item)", size=10.4, weight="700", color=C["red"][0])
      + mono(474, 226, "audit(): log(\"audit 본문\");", size=10.4) + a.text(474, 248, "this = target 자신 → 프록시를 안 거침", size=10.2, color=C["red"][0], weight="700"), show=[4])
a.add(a.arrow(148, 187, 164, 187, "blue", sw=2) + a.arrow(300, 187, 314, 187, "purple", sw=2) + a.arrow(438, 180, 454, 180, "yellow", sw=2)
      + a.path_arrow("M 700 196 C 742 200 742 214 704 220", "red", sw=2, dash="5 3"), show=[4])
log_box(44, 270, 360, "기록 (실측) — proxy.place(\"책\")", [("[TX 시작 place]", "blue"), ("place 본문", "text"), ("audit 본문        ← @Tx인데 TX 없음!", "red"), ("[TX 커밋 place]", "blue")], [4], col="red")
log_box(420, 270, 336, "비교 — proxy.audit(\"책\") 직접", [("[TX 시작 audit]", "blue"), ("audit 본문", "text"), ("[TX 커밋 audit]", "blue")], [4], col="green")
strip("proxy.place() 안의 this.audit()는 그냥 자바 메서드 호출이에요", [4])
note(["프록시는 '밖에서 들어오는 호출'만 가로채요. 진짜 객체 안에 들어온 뒤의 this.xxx()는 프록시가 볼 수 없어요.",
      "그래서 @Transactional(REQUIRES_NEW)인 메서드를 같은 클래스에서 부르면 새 트랜잭션이 안 열려요.",
      "@Async·@Cacheable·@Retryable·@PreAuthorize도 같은 이유로 같은 클래스 안 호출에선 조용히 무시돼요."], [4], "red")

# 장면 5: 클래스 기반 프록시
a.add(a.rect(44, 118, 300, 120, C["orange"][1], C["orange"][0], rx=10, sw=1.5) + a.text(194, 140, "class OrderService", size=12, anchor="middle", weight="700", color=C["orange"][0], mono=True)
      + mono(60, 166, "public OrderService() { … }", size=10.4) + mono(60, 186, "@Tx public String place(…)", size=10.4)
      + mono(60, 206, "@Tx public String audit(…)", size=10.4) + mono(60, 226, "public final String id()", size=10.4, color=C["red"][0], weight="700"), show=[5])
a.add(a.path_arrow("M 194 254 L 194 242", "purple", sw=2) + a.text(206, 252, "extends (상속)", size=10.4, color=C["purple"][0], weight="700"), show=[5])
code_box(44, 258, 300, 126, "OrderService$$Proxy (실행 중에 생성)", ["public String place(String s) {", "  before(\"place\"); r = …; after(…);", "}", "// audit도 덮어씀 · id()는 final→못 덮음"], [5], "purple", hl=[1], lh=19, size=10.3)
rows(364, 118, 392, [("instanceof OrderService true — 클래스 타입으로 주입 가능", "green"),
                     ("인터페이스가 없어도 됨 (CGLIB·ByteBuddy)", "green"),
                     ("final 클래스 → 상속 불가 → 프록시 못 만듦", "red"),
                     ("final·private·static 메서드 → 못 가로챔 (실측: id())", "red"),
                     ("우리 실험: 생성할 때 [OrderService 생성자 실행]", "orange"),
                     ("스프링: Objenesis로 생성자를 건너뜀 → 필드는 전부 null", "orange"),
                     ("실험은 ClassFile API(24 정식)로 하위 클래스를 직접 만듦", "gray")], [5], h=31, gap=6, size=10.5)
strip("defineClass(ClassFile.of().build(\"…$$Proxy\", 상위 = OrderService))", [5], size=12)
note(["CGLIB·ByteBuddy는 인터페이스 대신 클래스를 상속한 하위 클래스를 만들어 메서드를 덮어써요.",
      "덮어쓸 수 없는 것(final·private·static)은 그냥 원래 메서드가 실행돼요. 오류도 경고도 없어요.",
      "스프링 부트 2.0부터 기본값이 이쪽(proxyTargetClass=true)이에요. 인터페이스가 있어도 클래스 프록시를 만들어요."], [5], "purple")

# 장면 6: 위임형 vs 상속형
a.add(a.rect(44, 118, 348, 266, "#FFFFFF", C["red"][0], rx=10, sw=1.4) + a.text(58, 140, "위임형 — 스프링 CGLIB 프록시", size=12, weight="700", color=C["red"][0])
      + mono(58, 166, "place(s) { before; target.place(s); after }", size=10.2)
      + a.text(58, 190, "프록시 객체 ≠ 진짜 객체(빈). this = target", size=10.6, color=SUB), show=[6])
log_box(58, 202, 320, "기록 (실측)", [("[TX 시작 place]", "blue"), ("place 본문", "text"), ("audit 본문     ← 또 우회!", "red"), ("[TX 커밋 place]", "blue")], [6], col="red")
a.add(a.text(58, 362, "JDK 프록시와 같은 함정. 상속해도 소용없어요", size=10.6, color=C["red"][0], weight="700"), show=[6])
a.add(a.rect(408, 118, 348, 266, "#FFFFFF", C["green"][0], rx=10, sw=1.4) + a.text(422, 140, "상속형 — super로 자기 몸통 호출", size=12, weight="700", color=C["green"][0])
      + mono(422, 166, "place(s) { before; super.place(s); after }", size=10.2)
      + a.text(422, 190, "객체가 하나뿐. this = 프록시 자신", size=10.6, color=SUB), show=[6])
log_box(422, 202, 320, "기록 (실측)", [("[TX 시작 place]", "blue"), ("place 본문", "text"), ("[TX 시작 audit]   ← 가로챔", "green"), ("audit 본문", "text"),
                                       ("[TX 커밋 audit]", "green"), ("[TX 커밋 place]", "blue")], [6], col="green")
strip("같은 하위 클래스라도 '누구의 몸통을 부르느냐'가 결과를 가름", [6], size=12)
note(["스프링은 위임형이에요. 진짜 빈은 따로 있고 프록시는 앞에 서서 target.place()를 불러요 → self-invocation 우회.",
      "상속형은 this가 곧 프록시라 안쪽 호출도 가로채요. 대신 '이미 만든 객체를 감싸기'는 못 해요(객체를 처음부터 하위 클래스로 만들어야 해요).",
      "어느 쪽이든 final id()는 못 가로챘어요: 기록 [id 본문(final)]. 위임형에선 이게 프록시 객체(필드 null) 위에서 돌아요."], [6], "gray")

# 장면 7: 해결책 + 비용
rows(44, 118, 360, [("① 다른 빈으로 나누기 (가장 권장)", "green"), ("② 자기 자신의 프록시를 주입받아 self.audit()", "yellow"),
                    ("③ TransactionTemplate로 코드에서 직접 감싸기", "yellow"), ("④ AopContext.currentProxy() (문서도 비권장)", "red"),
                    ("⑤ AspectJ 컴파일·로드 시 위빙 — 프록시가 아님", "purple"), ("스프링 7: @Proxyable(INTERFACES/TARGET_CLASS)", "gray")], [7], h=30, gap=6, size=10.6)
BARS = [("직접 호출", 0.0, "0 (상수 접기)", "green"), ("생성한 하위 클래스", 2.6, "2.3~2.9 ns", "green"),
        ("JDK 프록시 (m.invoke)", 3.55, "3.5~3.6 ns", "purple"), ("처리기가 매번 getMethod", 49, "27~71 ns", "red")]
a.add(a.rect(420, 118, 336, 210, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(434, 140, "호출 1번 비용 (실측, 1천만 번 × 3바퀴 최소)", size=10.8, weight="700", color=TEXT), show=[7])
out = ""
for k, (nm, v, lab, col) in enumerate(BARS):
    y = 156 + k * 42
    wbar = 3 if v == 0 else min(300, v * 15)
    out += a.text(434, y + 10, nm, size=10.4, color=TEXT) + a.rect(434, y + 16, wbar, 12, C[col][0], None, rx=3)
    out += (a.text(434 + wbar - 6, y + 26, lab, size=10.2, color="#FFFFFF", weight="700", anchor="end") if wbar >= 300
            else a.text(440 + wbar, y + 26, lab, size=10.2, color=C[col][0], weight="700"))
out += a.text(434, 322, "막대 길이는 대략 · 마지막 막대는 잘림", size=9.6, color=MUTED)
a.add(out, show=[7])
a.add(a.text(44, 350, "처리기에서 Method·어노테이션 조회는 처음 한 번만(캐시) 하세요. 스프링도 메서드별로 결정을 캐시해요.", size=10.8, color=TEXT)
      + a.text(44, 374, "ns 단위 비용보다 '트랜잭션이 안 걸리는 버그'가 훨씬 비싸요.", size=10.8, color=C["red"][0], weight="700"), show=[7])
strip("프록시 = 밖에서 오는 호출만, 덮어쓸 수 있는 메서드만 가로챔", [7])
note(["요약: JDK 프록시는 인터페이스 구현, CGLIB·ByteBuddy는 하위 클래스. 둘 다 '대리인 객체'를 하나 더 세워요.",
      "대리인을 거치지 않는 호출(this.xxx())과 덮어쓸 수 없는 메서드(final·private·static)는 조용히 빠져요.",
      "그게 싫으면 바이트코드 자체를 바꾸는 위빙(19-07)이나 에이전트(19-08)로 가요. 다음은 더 빠른 호출 도구 MethodHandle이에요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "19-05_dynamic_proxy.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
