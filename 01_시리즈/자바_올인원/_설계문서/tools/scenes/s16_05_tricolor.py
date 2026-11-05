"""16-05 멈춤과 동시 표시 — 세이프포인트, 늦게 오는 스레드, 삼색 마킹, 사라진 객체, SATB, 증분 갱신, 실측"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "멈추고 표시하기, 함께 표시하기", "Safepoint · Tri-color Marking · SATB",
         "GC가 객체 그래프를 정확히 보려면 프로그램 스레드를 세이프포인트에 세워요. 실측으로 G1 젊은 GC 201번은 스레드가 모이는 데 2.2 µs, 멈춘 채 일한 시간이 690 µs였어요. "
         "그런데 Serial GC에서 긴 int 반복문을 도는 스레드는 반복문 안에 점검 지점이 없어 267 ms 늦게 왔고, 그동안 다른 스레드는 모두 멈춰 기다렸어요. "
         "프로그램과 동시에 표시하려면 흰색·회색·검은색 삼색 마킹을 써요. 표시 도중 프로그램이 검은 객체에 흰 객체를 연결하고 회색에서 오는 길을 끊으면, 살아 있는 객체를 치우는 사고가 나요. "
         "SATB 장벽은 덮어쓰이는 옛 참조를, 증분 갱신 장벽은 검은 객체에 새로 넣는 참조를 회색으로 칠해 막아요. 실측으로 G1의 동시 표시는 최대 137 ms였지만 멈춤은 1 ms 아래였어요.",
         scenes=[(4.8, "① STW: 모두 세이프포인트에 세우기"),
                 (5.0, "② 늦게 오는 스레드 하나가 모두를 붙잡음"),
                 (4.6, "③ 삼색 마킹: 흰 · 회 · 검"),
                 (5.0, "④ 표시 도중 프로그램이 참조를 바꾸면"),
                 (5.0, "⑤ SATB: 덮어쓰이는 옛 값을 칠함"),
                 (4.8, "⑥ 증분 갱신: 검은 객체에 넣는 새 값을 칠함"),
                 (5.0, "⑦ 실측: 표시는 길게, 멈춤은 짧게")])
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

# ── ①② 스레드 타임라인 ────────────────────────────────────────────
LX0, LX1 = 170, 740
LANES = ["main", "worker-1", "worker-2"]


def lanes(show, late=False):
    out = ""
    req = 300
    arrive = [330, 350, 610 if late else 340]
    stop_all = max(arrive)
    gc_end = stop_all + 70
    for k, nm in enumerate(LANES):
        y = 140 + k * 46
        bl, bf = C["blue"]
        out += a.text(LX0 - 12, y + 19, nm, size=11.5, anchor="end", weight="700", color=TEXT)
        out += a.rect(LX0, y + 6, arrive[k] - LX0, 20, bf, bl, rx=3, sw=1.1)
        if late and k == 2:
            rl, rf = C["red"]
            out += a.rect(req, y + 6, arrive[k] - req, 20, rf, rl, rx=3, sw=1.6) + a.text((req + arrive[k]) / 2, y + 20, "for (int i…) — 반복문 안에 점검 없음", size=10.5, anchor="middle", weight="700", color=rl)
        if arrive[k] < stop_all:
            gl, gf = C["gray"]
            out += a.rect(arrive[k], y + 6, stop_all - arrive[k], 20, "#FFFFFF", gl, rx=3, sw=1.1, dash="4 3") + (a.text((arrive[k] + stop_all) / 2, y + 20, "멈춰서 기다림", size=10.3, anchor="middle", color=MUTED) if late else "")
        out += a.rect(stop_all, y + 6, gc_end - stop_all, 20, C["gray"][1], C["gray"][0], rx=3, sw=1.1)
        out += a.rect(gc_end, y + 6, LX1 - gc_end, 20, bf, bl, rx=3, sw=1.1)
        out += f'<circle cx="{arrive[k]}" cy="{y + 16}" r="5" fill="{C["yellow"][0]}"/>'
    gy = 140 + 3 * 46
    gl, gf = C["green"]
    out += a.text(LX0 - 12, gy + 19, "GC", size=11.5, anchor="end", weight="700", color=gl)
    out += a.rect(stop_all, gy + 6, gc_end - stop_all, 20, gf, gl, rx=3, sw=1.5) + a.text((stop_all + gc_end) / 2, gy + 20, "GC 일", size=10.5, anchor="middle", weight="700", color=gl)
    out += f'<line x1="{req}" y1="128" x2="{req}" y2="{gy + 30}" stroke="{C["red"][0]}" stroke-width="1.5" stroke-dasharray="5 3"/>' + a.text(req, 124, "GC 요청", size=10.5, anchor="middle", weight="700", color=C["red"][0])
    out += f'<line x1="{stop_all}" y1="134" x2="{stop_all}" y2="{gy + 30}" stroke="{C["gray"][0]}" stroke-width="1.2"/>'
    out += f'<line x1="{gc_end}" y1="134" x2="{gc_end}" y2="{gy + 30}" stroke="{C["gray"][0]}" stroke-width="1.2"/>'
    a.add(out, show=show)


lanes([1])
a.add(a.text(LX0, 352, "● = 세이프포인트에 도착  ·  회색 칸 = 모든 스레드가 멈춘 구간(Stop-The-World)", size=11, color=SUB)
      + a.text(LX0, 376, "실측(G1, 젊은 GC 201번): 모이는 데 가운데 2.2 µs · 멈춘 채 GC가 일한 시간 가운데 690 µs", size=11.2, weight="700", color=TEXT), show=[1])
strip("STW: GC가 스레드들을 '세이프포인트'에 세운 뒤 일함", [1])
note(["세이프포인트는 스레드가 '지금 스택의 어느 칸이 참조인지' JVM이 정확히 아는 지점이에요(16-02의 OopMap).",
      "JIT 코드는 메서드 끝과 반복문 끝에 '멈춰야 하나?'를 확인하는 짧은 점검(poll)을 넣어 둬요.",
      "멈추게 하는 이유: 객체를 옮기거나 그래프를 한 번에 보려면, 그동안 아무도 참조를 바꾸면 안 되니까요."], [1])

lanes([2], late=True)
R2 = [("Serial (기본: int 반복문에 점검 없음)", "267.3 ms", "red"), ("Serial + -XX:+UseCountedLoopSafepoints", "0.1 ms", "green"), ("G1 (기본: 1,000바퀴마다 점검)", "0.1 ms", "green")]
for k, (nm, v, col) in enumerate(R2):
    y = 336 + k * 19
    a.add(a.text(LX0, y + 12, nm, size=10.8, color=SUB) + a.text(LX1, y + 12, "모이길 기다린 시간 " + v, size=10.8, anchor="end", weight="700", color=C[col][0]), show=[2])
strip("Time To Safepoint: 가장 늦게 오는 스레드까지 모두 기다림", [2])
note(["C2는 int로 세는 반복문(counted loop)의 점검을 빼서 빠르게 만들어요. 그 반복문이 길면 GC가 그만큼 기다려요.",
      "그동안 이미 도착한 스레드들도 멈춰 있어요. GC 로그의 멈춤은 짧은데 응답이 느리다면 이 '모이는 시간'을 보세요.",
      "JDK 10부터 반복문을 1,000바퀴 덩어리로 쪼개 점검을 넣는 기법(loop strip mining)이 있어요. G1·ZGC·Shenandoah는 기본으로 켜요."], [2], "red")

# ── ③~⑥ 삼색 그래프 ───────────────────────────────────────────────
NODES = {"R": (70, 196), "A": (210, 196), "B": (350, 196), "C": (520, 146), "X": (520, 252)}
COLOR = {"white": ("#9CA3AF", "#FFFFFF"), "grey": ("#6B7280", "#D1D5DB"), "black": ("#111827", "#374151")}


def gnode(n, state, extra=""):
    x, y = NODES[n]
    line, fill = COLOR[state]
    tc = "#FFFFFF" if state == "black" else TEXT
    return a.rect(x, y, 64, 36, fill, line, rx=8, sw=2) + a.text(x + 32, y + 24, n + extra, size=13, anchor="middle", weight="700", color=tc)


def edge(s, t, show, color="gray", dash=None, curve=None):
    (x1, y1), (x2, y2) = NODES[s], NODES[t]
    if curve:
        a.add(a.path_arrow(f"M {x1 + 32} {y1} Q {(x1 + x2) / 2 + 40:.0f} {curve} {x2 + 6} {y2 + 4}", color, sw=1.9, dash=dash), show=show)
    else:
        a.add(a.arrow(x1 + 64, y1 + 18, x2 - 2, y2 + 18, color, sw=1.7, dash=dash), show=show)


def legend(show):
    out = ""
    for k, (st, nm) in enumerate([("white", "흰색: 아직 못 봄"), ("grey", "회색: 봤음, 자식은 아직"), ("black", "검은색: 자식까지 다 봄")]):
        line, fill = COLOR[st]
        out += a.rect(616, 136 + k * 30, 18, 18, fill, line, rx=4, sw=1.6) + a.text(642, 150 + k * 30, nm, size=10.6, color=SUB)
    a.add(out, show=show)


legend([3, 4, 5, 6])
# ③ 시작 상태: R·A 검정, B 회색, C·X 흰색
for s, t in [("R", "A"), ("A", "B"), ("B", "C"), ("B", "X")]:
    edge(s, t, [3])
a.add(gnode("R", "black") + gnode("A", "black") + gnode("B", "grey") + gnode("C", "white") + gnode("X", "white"), show=[3])
a.add(a.text(52, 320, "표시 = 회색을 하나 꺼내 → 자식을 회색으로 → 자신은 검은색. 회색이 없어지면 끝.", size=11.5, weight="700", color=TEXT)
      + a.text(52, 344, "지금: R·A는 다 봤고(검정), B는 작업 목록에 있고(회색), C·X는 아직 못 봄(흰색)", size=11.2, color=SUB)
      + a.text(52, 368, "규칙: 검은 객체는 흰 객체를 직접 가리키면 안 됨 — 검정은 다시 안 보니까", size=11.2, weight="700", color=C["red"][0]), show=[3])
strip("삼색 마킹 — 표시를 조금씩 나눠서(또는 동시에) 할 수 있게", [3])
note(["16-02의 표시를 색으로 나타낸 거예요. 색을 쓰면 '어디까지 했나'가 남아서 표시를 쉬었다 이어 할 수 있어요.",
      "그래서 GC 스레드가 프로그램과 '동시에' 표시할 수 있어요. 멈춤 없이 수백 MiB를 표시하는 비결이에요.",
      "문제는 표시하는 동안에도 프로그램이 참조를 바꾼다는 거예요."], [3])

# ④ 사라진 객체
edge("R", "A", [4]); edge("A", "B", [4]); edge("A", "C", [4, 5, 6], color="red", curve=96)
edge("B", "C", [4, 5, 6], color="gray", dash="4 4"); edge("B", "X", [4, 5, 6], color="gray", dash="4 4")
a.add(gnode("R", "black") + gnode("A", "black") + gnode("B", "black") + a.rect(NODES["C"][0], NODES["C"][1], 64, 36, C["red"][1], C["red"][0], rx=8, sw=2.4)
      + a.text(NODES["C"][0] + 32, NODES["C"][1] + 24, "C ✕", size=13, anchor="middle", weight="700", color=C["red"][0]) + gnode("X", "white"), show=[4])
a.add(mono(52, 300, "A.f1 = B.f0;   // ① 검은 A가 흰 C를 가리킴", size=11.2, color=C["red"][0], weight="700")
      + mono(52, 320, "B.f0 = null;   // ② 회색 B → C 길을 끊음", size=11.2, color=C["red"][0], weight="700")
      + mono(52, 340, "B.f1 = null;   //    X는 이제 진짜 쓰레기", size=11.2, color=SUB), show=[4])
a.add(a.text(52, 370, "표시를 마저 하면 C는 흰색으로 끝남 → 살아 있는 C를 치움! (장난감 실측: 흰색 [C, X])", size=11.5, weight="700", color=C["red"][0]), show=[4])
strip("사라진 객체: ① 검정 → 흰색 연결 + ② 회색 → 그 흰색 길이 모두 끊김", [4])
note(["두 조건이 동시에 일어날 때만 사고가 나요. 그래서 둘 중 하나만 막으면 돼요.",
      "막는 도구가 쓰기 장벽이에요. ①을 막으면 '증분 갱신', ②를 막으면 'SATB'예요.",
      "장벽은 표시 중일 때만 켜져요. 평소엔 '표시 중인가?' 확인 하나로 끝나요."], [4], "red")

# ⑤ SATB
a.add(gnode("R", "black") + gnode("A", "black") + gnode("B", "black") + gnode("C", "black", " ✓") + gnode("X", "black", " ✓"), show=[5])
a.add(mono(52, 300, "B.f0 = null;  →  장벽: 옛 값 C를 회색으로", size=11.2, color=C["green"][0], weight="700")
      + mono(52, 320, "B.f1 = null;  →  장벽: 옛 값 X를 회색으로", size=11.2, color=C["green"][0], weight="700")
      + a.text(52, 348, "장난감 실측: 흰색 [] — C는 살았고, 진짜 쓰레기 X도 이번엔 살아남음(떠다니는 쓰레기 → 다음 사이클에)", size=11.2, color=SUB)
      + a.text(52, 372, "G1 · Shenandoah가 이 방식 — 표시 중 새로 만든 객체도 이번 사이클엔 살아 있다고 봐요", size=11.2, weight="700", color=TEXT), show=[5])
strip("SATB: 참조를 덮어쓰기 전에 옛 값을 회색으로 — '표시 시작 순간의 사진'을 지킴", [5])
note(["Snapshot-At-The-Beginning: 표시를 시작한 순간 닿던 객체는 이번에 전부 살아남게 해요. ②의 '길 끊기'를 막는 셈이에요.",
      "G1은 이 옛 값들을 스레드별 SATB 버퍼(1,024칸)에 모았다가 GC 스레드가 처리해요. 짧은 Remark 멈춤에서 마저 비워요.",
      "대가는 떠다니는 쓰레기(floating garbage)예요. 표시 중 죽은 것도 한 사이클 늦게 치워져요."], [5], "green")

# ⑥ 증분 갱신
a.add(gnode("R", "black") + gnode("A", "black") + gnode("B", "black") + gnode("C", "black", " ✓") + gnode("X", "white"), show=[6])
a.add(mono(52, 300, "A.f1 = C;  →  장벽: A가 검정이니 새 값 C를 회색으로", size=11.2, color=C["green"][0], weight="700")
      + a.text(52, 330, "장난감 실측: 흰색 [X] — C는 살았고, 진짜 쓰레기 X는 이번에 바로 치워짐(더 정확)", size=11.2, color=SUB)
      + a.text(52, 354, "대가: 검은 객체가 다시 회색 일거리를 만들어 '끝'이 늦어짐 → 마지막에 멈춰서 다시 훑기", size=11.2, color=SUB)
      + a.text(52, 378, "옛 CMS가 이 방식(카드로 기록 → Remark에서 다시 훑음) — 그 Remark가 길어지곤 했어요", size=11.2, weight="700", color=TEXT), show=[6])
strip("증분 갱신: 검은 객체에 참조를 넣을 때 새 값을 회색으로 — ①을 막음", [6])
note(["Incremental Update(다익스트라·스틸 방식): '검정 → 흰색' 연결이 생기는 순간 그 흰색을 회색으로 돌려요.",
      "SATB보다 정확하지만, 표시가 언제 끝나는지 확신하기 어려워 마지막 멈춤(Remark)이 길어질 수 있어요.",
      "ZGC는 또 다른 길로 가요. 참조를 '읽을 때' 장벽이 포인터 색을 확인하고 표시를 도와요(16-09)."], [6], "green")

# ── ⑦ 실측 ────────────────────────────────────────────────────────
a.add(a.text(52, 130, "살아 있는 노드 400만 개(약 90 MiB)를 쥐고 쓰레기를 4초 만들기 — -Xmx512m (실측)", size=11.3, weight="700", color=TEXT), show=[7])
T0, T1 = 60, 740
gy = 176
gl, gf = C["green"]
bl, bf = C["blue"]
rl, rf = C["red"]
a.add(a.text(T0, gy - 8, "G1 동시 표시 사이클 하나 (12번 중 가장 긴 것)", size=11, weight="700", color=SUB), show=[7])
segs = [(T0, 18, "red", "멈춤 0.9 ms\n표시 시작(젊은 GC에 얹음)"), (T0 + 18, 520, "green", "동시 표시 137 ms — 프로그램은 계속 돎"), (T0 + 538, 12, "red", "Remark 0.41 ms"), (T0 + 550, 110, "green", "기억 집합 재구성 등"), (T0 + 660, 8, "red", "Cleanup 0.02 ms")]
for x, w, col, lab in segs:
    line, fill = C[col]
    a.add(a.rect(x, gy, w, 30, fill, line, rx=3, sw=1.4), show=[7])
a.add(a.text(T0 + 18 + 260, gy + 20, "동시 표시 137 ms — 프로그램은 계속 돎", size=11.3, anchor="middle", weight="700", color=gl)
      + a.text(T0, gy + 50, "▲ 멈춤 0.9 ms (표시 시작, 젊은 GC에 얹음)", size=10.8, color=rl, weight="700")
      + a.text(T0 + 544, gy + 50, "▲ Remark 0.41 ms", size=10.8, anchor="middle", color=rl, weight="700")
      + a.text(T0 + 664, gy + 68, "▲ Cleanup 0.02 ms", size=10.8, anchor="end", color=rl, weight="700"), show=[7])
zy = 290
a.add(a.text(T0, zy - 8, "ZGC (같은 프로그램): 동시 표시 최대 259 ms · 멈춤 479번, 가운데 0.005 ms · 가장 긴 것 0.022 ms", size=11, weight="700", color=gl) + a.rect(T0, zy, 680, 24, gf, gl, rx=3, sw=1.4), show=[7])
for k in range(9):
    a.add(f'<line x1="{T0 + 30 + k * 78}" y1="{zy - 2}" x2="{T0 + 30 + k * 78}" y2="{zy + 26}" stroke="{rl}" stroke-width="2"/>', show=[7])
a.add(a.text(T0, 352, "빨간 선 = 멈춤(너무 짧아 선으로만 보임) · 동시 표시 시간은 살아 있는 객체 수에 비례하지만, 그동안 프로그램은 멈추지 않아요", size=10.8, color=SUB)
      + a.text(T0, 374, "비교: 같은 일을 멈춘 채 하면 — Serial 전체 GC는 살아 있는 160 MiB에 17 ms (16-03)", size=10.8, color=SUB), show=[7])
strip("동시 GC: 표시는 프로그램과 함께, 멈춤은 경계에서만 짧게", [7])
note(["G1의 멈춤은 '표시 시작'(젊은 GC에 얹음), 'Remark'(SATB 버퍼 비우기·참조 처리), 'Cleanup' 세 번이에요. 모두 1 ms 아래였어요.",
      "ZGC는 멈춤이 µs 단위였어요. 표시뿐 아니라 객체 옮기기까지 동시에 하기 때문이에요(16-09).",
      "공짜는 아니에요. 장벽 비용(③)과 GC 스레드의 CPU를 쓰고, 동시 표시가 끝나기 전에 힙이 차면 결국 긴 멈춤이 와요."], [7], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-05_tricolor-marking.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
