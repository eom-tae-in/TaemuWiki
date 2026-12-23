"""16-13 자바 메모리 누수 패턴 — static 컬렉션에 쌓여 영원히 살아남는 객체, 바닥이 올라가는 톱니, 같은 구조의 다른 모양"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "static 컬렉션에 쌓여 영원히 사는 객체", "자바 메모리 누수 = 다 쓴 객체를 가리키는 참조",
         "요청을 처리하는 동안 만든 객체는 요청이 끝나 지역 변수가 사라지면 닿을 수 없게 되어 GC가 치워요. 그런데 그중 일부를 static 리스트에 넣으면, "
         "클래스가 살아 있는 동안 리스트가 GC 루트에서 닿으니 그 객체들도 영원히 살아남아요. 실측으로 요청마다 1 KiB를 static 리스트에 남기자 "
         "GC 직후 힙 사용량(바닥)이 2만 요청마다 약 20 MiB씩 올라 26, 46, 66, 81, 101, 122 MiB가 됐고, GC 시간 비율이 20%에서 47%로 늘다가 125,343번째 요청에서 OutOfMemoryError가 났어요. "
         "누수가 없으면 바닥은 1~6 MiB로 평평했어요. 리스너, 캐시 키, 캡처, 자료구조의 다 쓴 칸, 무한 큐도 모두 '오래 사는 것이 짧게 살아야 할 것을 붙잡는' 같은 구조예요.",
         scenes=[(4.6, "① 정상: 요청이 끝나면 쓰레기"),
                 (4.6, "② 누수 한 줄: static 리스트에 add"),
                 (4.6, "③ GC: static은 루트 → 살아남음"),
                 (4.6, "④ 요청이 쌓일수록 Old가 참"),
                 (5.0, "⑤ 바닥이 올라가는 톱니 (실측)"),
                 (5.0, "⑥ 같은 구조, 다른 모양"),
                 (5.2, "⑦ 고치기: 수명을 맞추기")])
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


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 고정 배치(장면 1~4): 왼쪽 스택 · 가운데 힙 · 힙 안 오른쪽에 Class 객체 ──
MAP = [1, 2, 3, 4]
a.add(a.rect(40, 118, 150, 262, C["blue"][1], C["blue"][0], rx=8, sw=1.3) + a.text(115, 138, "요청 스레드 스택", size=11.5, anchor="middle", weight="700", color=C["blue"][0])
      + a.rect(206, 118, 554, 262, C["orange"][1], C["orange"][0], rx=8, sw=1.3) + a.text(220, 138, "힙", size=11.5, weight="700", color=C["orange"][0]), show=MAP)
# Class 객체(static 필드가 사는 곳, HotSpot)
CLS = (590, 150, 156, 74)
a.add(a.rect(*CLS, "#FFFFFF", C["purple"][0], rx=7, sw=1.4) + a.text(668, 170, "LeakDemo.class 객체", size=10.8, anchor="middle", weight="700", color=C["purple"][0])
      + mono(604, 192, "static AUDIT ●", size=10.8, color=C["purple"][0], weight="700") + a.text(732, 212, "로더가 살아 있는 한 유지", size=10, color=MUTED, anchor="end"), show=MAP)

# 장면 1: 정상 요청
a.add(a.rect(52, 160, 126, 54, "#FFFFFF", C["blue"][0], rx=6, sw=1.4) + mono(115, 182, "handle(req)", size=11, anchor="middle", weight="700", color=C["blue"][0])
      + mono(115, 202, "tmp ●", size=10.8, anchor="middle"), show=[1])
a.add(a.arrow(150, 198, 248, 198, "blue", sw=1.8), show=[1])
a.add(a.rect(250, 172, 140, 48, C["orange"][1], C["orange"][0], rx=6, sw=1.6) + a.text(320, 194, "byte[100 KiB]", size=11, anchor="middle", weight="700", color=C["orange"][0])
      + a.text(320, 211, "요청 처리 중 씀", size=10, anchor="middle", color=SUB), show=[1])
a.add(a.rect(52, 250, 126, 40, "#FFFFFF", C["gray"][0], rx=6, sw=1.2, dash="5 3") + a.text(115, 267, "요청 끝 →", size=12, anchor="middle", color=MUTED) + a.text(115, 282, "프레임 사라짐", size=12, anchor="middle", color=MUTED), show=[1])
a.add(a.rect(250, 250, 140, 48, "#FFFFFF", C["red"][0], rx=6, sw=1.4, dash="5 3") + a.text(320, 272, "닿을 수 없음", size=11, anchor="middle", weight="700", color=C["red"][0])
      + a.text(320, 289, "→ 다음 GC가 치움", size=10, anchor="middle", color=C["red"][0]), show=[1])
a.add(a.text(220, 344, "지역 변수가 사라지면 그 객체로 가는 길도 사라져요 — 일부러 null을 넣을 필요가 없어요(04-02)", size=11, color=SUB), show=[1])
strip("void handle(Request req) { byte[] tmp = new byte[100 * 1024]; … }   // 끝나면 tmp는 쓰레기", [1], size=11.6)
note(["대부분의 객체는 이렇게 살아요: 메서드 안에서 만들어 쓰고, 메서드가 끝나면 닿을 수 없게 돼요.",
      "GC의 기준은 '쓰이나'가 아니라 '루트에서 닿나'예요(16-02). 닿지 않으니 치워요.",
      "실측: 요청 20만 번 동안 GC 직후 힙(바닥)은 1~6 MiB로 평평했어요."], [1], "green")

# 장면 2~4 공통: 리스트 구조
LIST = (430, 248, 150, 40)
a.add(a.path_arrow("M 600 218 C 596 240, 592 256, 583 264", "purple", sw=1.8), show=[2, 3])
a.add(a.path_arrow("M 600 218 C 596 240, 588 262, 571 268", "purple", sw=1.8), show=[4])
a.add(a.rect(*LIST, "#FFFFFF", C["orange"][0], rx=6, sw=1.4) + mono(505, 266, "ArrayList", size=11, anchor="middle", weight="700", color=C["orange"][0])
      + mono(505, 282, "elementData[]", size=10, anchor="middle", color=SUB), show=[2, 3])

# 장면 2: 누수 한 줄
a.add(a.rect(52, 160, 126, 54, "#FFFFFF", C["blue"][0], rx=6, sw=1.4) + mono(115, 182, "handle(req)", size=11, anchor="middle", weight="700", color=C["blue"][0])
      + mono(115, 202, "tmp ●", size=10.8, anchor="middle"), show=[2])
a.add(a.arrow(150, 198, 248, 198, "blue", sw=1.8), show=[2])
a.add(a.rect(250, 172, 140, 48, C["orange"][1], C["orange"][0], rx=6, sw=1.6) + a.text(320, 194, "byte[100 KiB]", size=11, anchor="middle", weight="700", color=C["orange"][0])
      + a.text(320, 211, "요청 처리 중 씀", size=10, anchor="middle", color=SUB), show=[2])
a.add(a.arrow(505, 290, 505, 316, "orange", sw=1.6), show=[2])
a.add(a.rect(462, 318, 86, 30, C["yellow"][1], C["yellow"][0], rx=6, sw=1.6) + a.text(505, 338, "byte[1 KiB]", size=10.8, anchor="middle", weight="700"), show=[2])
a.add(a.text(220, 372, "요청이 끝나도 1 KiB로 가는 길이 남아요: Class 객체 → AUDIT → ArrayList → 배열 → byte[1 KiB]", size=11, color=TEXT, weight="700"), show=[2])
strip("static final List<byte[]> AUDIT = new ArrayList<>();   …   AUDIT.add(new byte[1024]);", [2], size=11.6)
note(["'나중에 보려고', '혹시 몰라서' 모아 두는 한 줄이 누수의 시작이에요. 지우는 코드가 없어요.",
      "static 필드는 클래스에 속해요. HotSpot은 static 값을 힙의 Class 객체에 두고, 클래스는 로더가 살아 있는 한 안 사라져요(15-10).",
      "그래서 static 필드에서 닿는 것은 사실상 프로그램이 끝날 때까지 루트에서 닿아요."], [2], "orange")

# 장면 3: GC
a.add(a.rect(52, 160, 126, 54, "#FFFFFF", C["gray"][0], rx=6, sw=1.2, dash="5 3") + a.text(115, 191, "요청 끝 (프레임 없음)", size=10.2, anchor="middle", color=MUTED), show=[3, 4])
a.add(a.rect(250, 172, 140, 48, "#FFFFFF", C["red"][0], rx=6, sw=1.4, dash="5 3") + a.text(320, 194, "byte[100 KiB]", size=11, anchor="middle", weight="700", color=C["red"][0])
      + a.text(320, 211, "치워짐 ✕", size=10, anchor="middle", color=C["red"][0]), show=[3])
a.add(a.arrow(505, 290, 505, 316, "green", sw=1.8), show=[3])
a.add(a.rect(462, 318, 86, 30, C["green"][1], C["green"][0], rx=6, sw=1.6) + a.text(505, 338, "살아남음 ✓", size=10.8, anchor="middle", weight="700", color=C["green"][0]), show=[3])
a.add(a.rect(604, 290, 146, 56, C["purple"][1], C["purple"][0], rx=7, sw=1.2) + a.text(677, 310, "GC 루트", size=11, anchor="middle", weight="700", color=C["purple"][0])
      + a.text(677, 330, "시스템 로더 → 클래스", size=10, anchor="middle", color=SUB), show=[3])
a.add(a.arrow(690, 290, 690, 228, "purple", sw=1.6), show=[3])
a.add(a.text(220, 372, "GC는 루트에서 따라가며 표시해요 — static에서 닿는 1 KiB는 '살아 있는 객체'예요", size=11, color=TEXT, weight="700"), show=[3])
strip("GC 표시: 루트(클래스) → AUDIT → ArrayList → 배열 → 1 KiB   ⇒ 살림", [3])
note(["GC 입장에서 이건 누수가 아니에요. 닿으니까 살리는 거예요. '다시는 안 쓸 객체'인지는 GC가 알 수 없어요.",
      "그래서 자바의 누수는 C의 '반납을 잊음'이 아니라 '다 쓴 객체를 가리키는 참조를 잊음'이에요(16-01).",
      "살아남은 객체는 나이를 먹어 Old 영역으로 승격돼요(16-04). 영 GC로는 다시 못 치워요."], [3], "green")

# 장면 4: 쌓임
for k in range(18):
    x = 222 + (k % 9) * 38
    y = 236 + (k // 9) * 34
    a.add(a.rect(x, y, 32, 26, C["green"][1], C["green"][0], rx=4, sw=1.1) + a.text(x + 16, y + 17, "1K", size=9.6, anchor="middle", color=C["green"][0]), show=[4])
a.add(a.rect(216, 228, 352, 78, "none", C["gray"][0], rx=6, sw=1.2, dash="4 3") + a.text(222, 324, "Old 영역 — 요청마다 하나씩 늘어남 (AUDIT의 배열이 모두 가리킴)", size=10.6, weight="700", color=SUB), show=[4])
a.add(a.text(220, 162, "20,000 요청 = 1 KiB × 20,000 ≈ 20 MiB", size=11.5, weight="700", color=TEXT)
      + a.text(220, 182, "+ ArrayList 배열이 커질 때마다 1.5배 새 배열로 복사", size=10.6, color=SUB), show=[4])
a.add(a.text(220, 372, "128 MiB 힙에서는 약 12만 요청이면 힙이 1 KiB 배열들로 가득 차요", size=11, color=TEXT, weight="700"), show=[4])
strip("요청 1번 = 1 KiB 영구 보존  →  요청 12만 번 = 힙 전체", [4])
note(["하나하나는 작아서 테스트에서는 안 보여요. 운영에서 며칠, 몇 주가 지나야 드러나요.",
      "Old가 차면 G1은 혼합 GC·전체 GC를 점점 자주 해요. 치울 게 없으니 GC를 해도 공간이 거의 안 늘어요.",
      "그래서 누수의 첫 증상은 OOM이 아니라 'GC가 점점 잦아지고 길어지는 것'이에요(⑤)."], [4], "orange")

# 장면 5: 그래프
GX0, GY0, GW, GH = 96, 132, 560, 210        # 그래프 영역 (y 위가 128 MiB)
def gx(req):
    return GX0 + req / 200_000 * GW
def gy(mib):
    return GY0 + GH - mib / 128 * GH
g = a.rect(GX0, GY0, GW, GH, "#FFFFFF", "#D6D2C8", rx=4, sw=1)
for m in (0, 32, 64, 96, 128):
    g += f'<line x1="{GX0}" y1="{gy(m):.1f}" x2="{GX0 + GW}" y2="{gy(m):.1f}" stroke="#ECE9E2" stroke-width="1"/>' + a.text(GX0 - 8, gy(m) + 4, f"{m}", size=10, anchor="end", color=MUTED)
for r in (0, 50_000, 100_000, 150_000, 200_000):
    g += a.text(gx(r), GY0 + GH + 16, f"{r // 1000}k", size=10, anchor="middle", color=MUTED)
g += a.text(GX0 - 8, GY0 - 11, "MiB", size=12, anchor="end", color=MUTED) + a.text(GX0 + GW, GY0 + GH + 32, "요청 수", size=10, anchor="end", color=MUTED)
g += f'<line x1="{GX0}" y1="{gy(128):.1f}" x2="{GX0 + GW}" y2="{gy(128):.1f}" stroke="{C["red"][0]}" stroke-width="1.4" stroke-dasharray="5 3"/>'
g += a.text(GX0 + GW - 4, gy(128) + 14, "-Xmx128m", size=10, anchor="end", color=C["red"][0], weight="700")
a.add(g, show=[5])
LEAK = [(0, 1), (20_000, 26), (40_000, 46), (60_000, 66), (80_000, 81), (100_000, 101), (120_000, 122)]
OK = [(0, 1), (20_000, 6), (40_000, 6), (60_000, 6), (80_000, 1), (100_000, 1), (120_000, 1), (140_000, 1), (160_000, 1), (180_000, 1), (200_000, 1)]
# 톱니(개념): 바닥 사이에서 할당으로 올라갔다 GC로 떨어짐
saw = ""
for (r0, f0), (r1, f1) in zip(LEAK, LEAK[1:]):
    for k in range(4):
        ra = r0 + (r1 - r0) * k / 4
        rb = r0 + (r1 - r0) * (k + 1) / 4
        fa = f0 + (f1 - f0) * k / 4
        fb = f0 + (f1 - f0) * (k + 1) / 4
        top = min(fb + 18, 127)
        saw += f"L {gx(ra):.1f} {gy(fa):.1f} L {gx(rb):.1f} {gy(top):.1f} L {gx(rb):.1f} {gy(fb):.1f} "
a.add(f'<path d="M {gx(0):.1f} {gy(1):.1f} {saw}" fill="none" stroke="{C["orange"][0]}" stroke-width="1" opacity="0.55"/>', show=[5])
a.add('<polyline points="' + " ".join(f"{gx(r):.1f},{gy(m):.1f}" for r, m in OK) + f'" fill="none" stroke="{C["green"][0]}" stroke-width="2.4"/>', show=[5])
a.add('<polyline points="' + " ".join(f"{gx(r):.1f},{gy(m):.1f}" for r, m in LEAK) + f'" fill="none" stroke="{C["red"][0]}" stroke-width="2.6"/>', show=[5])
for r, m in LEAK[1:]:
    lx, ly, anc = (gx(r) + 8, gy(m) + 14, "start") if m > 110 else (gx(r) - 6, gy(m) - 8, "end")
    a.add(f'<circle cx="{gx(r):.1f}" cy="{gy(m):.1f}" r="3.4" fill="{C["red"][0]}"/>' + a.text(lx, ly, f"{m} MiB", size=10, anchor=anc, weight="700", color=C["red"][0]) if m > 110 else
          f'<circle cx="{gx(r):.1f}" cy="{gy(m):.1f}" r="3.4" fill="{C["red"][0]}"/>' + a.text(lx, ly, f"{m}", size=10, anchor=anc, weight="700", color=C["red"][0]), show=[5])
a.add(a.text(gx(125_343) + 8, gy(97), "125,343번째 요청 OOM", size=10.6, weight="700", color=C["red"][0]), show=[5])
a.add(a.text(gx(150_000), gy(14), "누수 없음: 바닥 1~6 MiB", size=10.6, anchor="middle", weight="700", color=C["green"][0]), show=[5])
a.add(a.rect(672, 132, 92, 210, "#FFFFFF", "#D6D2C8", rx=6, sw=1) + a.text(718, 152, "GC 시간 비율", size=10.2, anchor="middle", weight="700", color=SUB)
      + "".join(a.text(718, 176 + k * 26, s, size=10.4, anchor="middle", color=c, weight=w) for k, (s, c, w) in enumerate(
          [("2만: 20.0%", SUB, None), ("4만: 25.0%", SUB, None), ("6만: 25.3%", SUB, None), ("8만: 30.0%", SUB, None), ("10만: 29.7%", SUB, None), ("12만: 47.1%", C["red"][0], "700")]))
      + a.text(718, 322, "누수 없는 쪽", size=12, anchor="middle", color=C["green"][0]) + a.text(718, 337, "12~15%", size=12, anchor="middle", color=C["green"][0]), show=[5])
strip("진단의 핵심: '최고점'이 아니라 GC 직후의 '바닥'이 올라가나?", [5])
note(["힙 사용량은 할당으로 오르고 GC로 떨어지는 톱니 모양이에요. 톱니의 높이는 상관없고, 바닥이 문제예요.",
      "실측(요청마다 1 KiB 누수, -Xmx128m): 바닥 26 → 46 → 66 → 81 → 101 → 122 MiB, 2만 요청마다 약 20 MiB.",
      "끝무렵 2만 요청 동안 GC 349번, 시간의 47%가 GC — 그리고 125,343번째 요청에서 OutOfMemoryError."], [5], "red")

# 장면 6: 같은 구조
R6 = [("static 컬렉션", "AUDIT.add(…) — 지우는 코드 없음", "바닥 2만 요청마다 +20 MiB"),
      ("equals 없는 캐시 키", "new Key(id)를 매번 새로 put", "100종류인데 맵 크기 100,000"),
      ("해제 안 한 리스너", "bus.register(this::onEvent)", "닫은 화면 1,000개 생존, +100 MiB"),
      ("콜백의 캡처", "() -> count++ 를 오래 사는 목록에", "1000 KiB 바깥 객체 100개, +100 MiB"),
      ("다 쓴 칸", "pop()이 elements[size]를 안 비움", "스택 크기 0인데 +100 MiB"),
      ("무한 큐", "newFixedThreadPool + 느린 처리", "0.1초 만에 OOM")]
a.add(a.text(44, 128, "오래 사는 것", size=11, weight="700", color=C["purple"][0]) + a.text(234, 128, "→ 짧게 살아야 할 것을 붙잡는 코드", size=11, weight="700", color=SUB)
      + a.text(760, 128, "실측", size=11, weight="700", color=C["red"][0], anchor="end"), show=[6])
for k, (nm, code, m) in enumerate(R6):
    y = 138 + k * 42
    a.add(a.rect(40, y, 720, 36, "#FFFFFF", "#D6D2C8", rx=6, sw=1) + a.text(54, y + 23, nm, size=11.5, weight="700", color=C["purple"][0])
          + mono(234, y + 23, code, size=10.4) + a.text(748, y + 23, m, size=10.8, anchor="end", weight="700", color=C["red"][0]), show=[6])
strip("모든 누수의 공통 구조: 수명이 긴 객체 → (참조) → 수명이 짧아야 할 객체", [6])
note(["모양은 달라도 질문은 하나예요: '이 참조를 쥔 쪽이, 쥐인 쪽보다 오래 사는가? 그렇다면 누가 언제 끊나?'",
      "static·싱글턴·스레드 풀 스레드·캐시·이벤트 버스가 '오래 사는 쪽'의 단골이에요.",
      "ThreadLocal(13-14)과 클래스 로더(15-10)도 같은 구조예요. 스레드와 로더가 오래 살아요."], [6], "orange")

# 장면 7: 고치기
R7 = [("지우기", "remove · unregister · 다 쓴 칸 = null — '넣는 곳'과 '빼는 곳'을 짝으로", "green"),
      ("크기 제한", "LRU·만료가 있는 캐시, 크기 제한 큐 + 거절 정책(실측: 5초 동안 OOM 없음)", "green"),
      ("수명 맞추기", "요청 범위 객체는 요청 범위에 — try/finally, try-with-resources, ScopedValue", "green"),
      ("올바른 키·값", "equals·hashCode 있는 불변 키(record), 값이 키를 잡지 않게", "green"),
      ("약한 참조는 신중히", "약한 리스너 목록에 넣은 람다는 GC에 그냥 사라짐(실측)", "orange")]
for k, (nm, d, col) in enumerate(R7):
    y = 124 + k * 52
    line, fill = C[col]
    a.add(a.rect(40, y, 720, 44, fill, line, rx=7, sw=1.3) + a.text(56, y + 28, nm, size=12, weight="700", color=line) + a.text(196, y + 28, d, size=11.2, color=SUB), show=[7])
strip("고치는 방향 = 참조의 수명을 객체의 수명에 맞추기", [7])
note(["누수를 찾는 법: GC 직후 바닥을 지표로 보고(⑤), 클래스 히스토그램을 두 번 떠서 늘어난 것을 봐요.",
      "실측: 그사이 늘어난 우리 클래스는 LeakDemo$Screen +500개, 그 리스너 람다 +500개 — 범인이 바로 보였어요.",
      "어디서 붙잡는지(GC 루트까지의 경로)는 힙 덤프로 봐요 → 16-16."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-13_memory-leak.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
