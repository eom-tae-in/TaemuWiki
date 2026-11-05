"""16-04 세대별 GC — 약한 세대 가설, Eden·Survivor·Old, 왕복, 승격, 조기 승격, 효과"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "젊어서 죽거나, 오래 살거나", "Generational GC · Eden · Survivor · Old",
         "대부분의 객체는 금방 죽어요. 실측에서 Eden을 채운 객체의 94%가 첫 젊은 GC 전에 죽었어요. 그래서 힙을 젊은 세대와 늙은 세대로 나눠요. "
         "새 객체는 Eden에 생기고, 젊은 GC 때 살아 있는 것만 Survivor로 복사돼요. Survivor 두 개가 번갈아 쓰이며 객체의 나이가 하나씩 올라가고, 나이가 문턱(기본 최대 15)에 닿으면 늙은 세대로 승격돼요. "
         "실측으로 객체 하나가 젊은 GC 15번 동안 두 Survivor를 오가다 16번째에 늙은 세대로 갔어요. Survivor가 작으면 중간 수명 객체가 일찍 승격돼 늙은 세대가 차고 전체 GC가 생겨요. "
         "세대를 나누면 매번 힙 전체를 표시하지 않아도 돼서, 같은 일에 세대 모드가 CPU를 30% 안팎 덜 썼어요.",
         scenes=[(4.8, "① 약한 세대 가설: 대부분 금방 죽는다"),
                 (4.6, "② 힙을 세대로 나누기"),
                 (4.2, "③ 새 객체는 Eden에 — 포인터 밀기"),
                 (4.8, "④ 젊은 GC 1번: 살아 있는 것만 Survivor로"),
                 (5.0, "⑤ 젊은 GC 2번: Survivor 두 개가 번갈아"),
                 (5.0, "⑥ 나이가 문턱에 닿으면 승격"),
                 (5.0, "⑦ Survivor가 작으면: 조기 승격"),
                 (5.0, "⑧ 세대를 나눈 효과 (실측)")])

ALL = list(range(1, 9))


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

# ── ① 가설 ────────────────────────────────────────────────────────
a.add(a.text(60, 132, "Eden을 한 번 채운 객체들(51.2 MiB)이 젊은 GC를 몇 번 살아남나 — 실측(요청 처리 흉내, Serial)", size=11.5, weight="700", color=TEXT), show=[1])
BASE = 340
a.add(a.path_arrow(f"M 80 {BASE} L 400 {BASE}", "gray", sw=1.2) + a.path_arrow(f"M 80 {BASE} L 80 150", "gray", sw=1.2), show=[1])
bars = [("태어남", 51.2, "orange"), ("1번 생존", 3.0, "green"), ("2번 생존", 0.05, "green")]
for k, (nm, v, col) in enumerate(bars):
    line, fill = C[col]
    h = max(v / 51.2 * 170, 2)
    x = 110 + k * 96
    a.add(a.rect(x, BASE - h, 64, h, fill, line, rx=3, sw=1.3) + a.text(x + 32, BASE + 18, nm, size=11, anchor="middle", color=SUB)
          + a.text(x + 32, BASE - h - 8, f"{v:g} MiB" if v >= 1 else "≈ 0", size=11.5, anchor="middle", weight="700", color=line), show=[1])
a.add(a.text(430, 186, "94.25%가 첫 GC 전에 죽음", size=16, weight="700", color=C["red"][0])
      + a.text(430, 214, "· 요청마다 만드는 문자열·맵 → 요청이 끝나면 죽음", size=11.3, color=SUB)
      + a.text(430, 236, "· 최근 세션 3,000개(약 3 MiB) → 한 번쯤 살아남음", size=11.3, color=SUB)
      + a.text(430, 258, "· 시작할 때 만든 사전 20 MiB → 끝까지 삶", size=11.3, color=SUB)
      + a.text(430, 296, "\"객체는 대부분 젊어서 죽는다\"", size=13, weight="700", color=TEXT)
      + a.text(430, 318, "= 약한 세대 가설 (weak generational hypothesis)", size=11.3, color=SUB), show=[1])
strip("관찰: 대부분의 객체는 금방 죽고, 살아남은 것은 오래 산다", [1])
note(["16-03에서 복사 GC의 일은 '살아 있는 양'뿐이었어요. 대부분 죽는 곳에 복사를 쓰면 거의 공짜예요.",
      "문제는 오래 사는 객체예요. 매번 함께 복사하거나 표시하면 낭비예요.",
      "그래서 나이로 나눠요. 젊은 것은 자주 싸게, 늙은 것은 드물게 치워요."], [1])

# ── 힙 막대 공통 ─────────────────────────────────────────────────
HY, HH = 160, 70
EX, EW = 60, 250
S0X, SW = 318, 74
S1X = 400
OX, OW = 482, 258
SP = {"Eden": (EX, EW, "orange"), "S0": (S0X, SW, "blue"), "S1": (S1X, SW, "blue"), "Old": (OX, OW, "purple")}


def heap(show, labels=None, hl=None, gen_labels=True):
    out = ""
    for nm, (x, w, col) in SP.items():
        line, fill = C[col]
        sw = 2.4 if hl and nm in hl else 1.4
        out += a.rect(x, HY, w, HH, fill, line, rx=6, sw=sw)
        lab = (labels or {}).get(nm, {"Eden": "Eden", "S0": "Survivor 0", "S1": "Survivor 1", "Old": "Old (Tenured)"}[nm])
        out += a.text(x + w / 2, HY - 8, lab, size=11.3, anchor="middle", weight="700", color=line)
    if gen_labels:
        out += a.text(EX + (S1X + SW - EX) / 2, HY + HH + 22, "젊은 세대 (Young)", size=11, anchor="middle", color=MUTED)
        out += a.text(OX + OW / 2, HY + HH + 22, "늙은 세대 (Old)", size=11, anchor="middle", color=MUTED)
    a.add(out, show=show)


def obj(x, y, age, col="green", dead=False, w=22):
    line, fill = C["gray" if dead else col]
    return a.rect(x, y, w, 22, "#FFFFFF" if dead else fill, line, rx=4, sw=1.3, dash="3 2" if dead else None) + a.text(x + w / 2, y + 16, "" if dead else str(age), size=11, anchor="middle", weight="700", color=line)


# ── ② 구조 ────────────────────────────────────────────────────────
heap([2])
a.add(a.text(60, 276, "기본 비율: NewRatio=2 → 젊은:늙은 = 1:2 · SurvivorRatio=8 → Eden:Survivor 하나 = 8:1", size=11.3, weight="700", color=TEXT)
      + a.text(60, 300, "실측 -Xmx300m(Serial) 최대 크기: Eden 80 MiB · Survivor 10 MiB × 2 · Tenured 200 MiB", size=11.3, color=SUB)
      + a.text(60, 322, "그림의 Survivor는 보이게 키운 것 — 실제로는 Eden의 1/8씩이에요", size=11, color=MUTED)
      + a.text(60, 352, "JDK 25: Serial · Parallel · G1 · ZGC는 세대별, Shenandoah는 세대 모드를 고를 수 있어요", size=11.3, color=SUB), show=[2])
strip("Young = Eden + Survivor 두 개 · Old = 오래 산 객체", [2])
note(["Eden(에덴)은 새 객체가 태어나는 곳, Survivor는 젊은 GC를 살아남은 객체가 잠시 머무는 곳이에요.",
      "Old(Tenured)는 충분히 오래 산 객체가 옮겨 가는 곳이에요. 젊은 GC는 Old를 치우지 않아요.",
      "G1은 이 구역들을 고정된 덩어리 대신 '리전' 여러 개로 나눠 맡겨요(16-08). 생각하는 방식은 같아요."], [2])

# ── ③ 할당 ────────────────────────────────────────────────────────
heap([3], hl={"Eden"})
EDEN3 = [True, False, False, True, False, False, False, True, False, False]
for k, live in enumerate(EDEN3):
    a.add(obj(EX + 8 + k * 24, HY + 24, 0, "orange" if live else "gray"), show=[3])
a.add(a.arrow(EX + 8 + 10 * 24 + 2, HY - 34, EX + 8 + 10 * 24 + 2, HY + 20, "yellow", sw=2) + a.text(EX + 8 + 10 * 24 - 6, HY - 30, "다음 할당 위치 · Eden 거의 꽉 참", size=10.5, anchor="end", weight="700", color=C["yellow"][0]), show=[3])
a.add(a.text(60, 300, "숫자 = 나이(살아남은 젊은 GC 횟수) — 마크 워드의 4비트(3~6번 비트)에 적혀요, 최대 15", size=11.3, weight="700", color=TEXT)
      + a.text(60, 324, "주황 = 아직 쓰는 객체 · 회색 = 이미 버려진 객체 (GC는 아직 모름)", size=11, color=SUB), show=[3])
strip("new → Eden에 포인터만 밀어 할당 (TLAB, 15-15)", [3])
note(["Eden은 늘 빈 칸이 한 덩어리라 할당이 '포인터 밀기'로 끝나요. 스레드마다 TLAB을 떼어 줘서 잠금도 없어요.",
      "Eden이 꽉 차면 할당이 실패하고, 그게 젊은 GC를 부르는 신호예요(로그의 'Allocation Failure').",
      "객체 10개 중 3개만 아직 쓰여요. 나머지는 이미 쓰레기지만 GC는 따로 찾지 않아요."], [3])

# ── ④ 젊은 GC 1 ──────────────────────────────────────────────────
heap([4], labels={"S0": "S0 · to", "S1": "S1"}, hl={"S0"})
for k, live in enumerate(EDEN3):
    a.add(obj(EX + 8 + k * 24, HY + 24, 0, "orange" if live else "gray", dead=not live), show=[4])
for j, k in enumerate([i for i, l in enumerate(EDEN3) if l]):
    x_from = EX + 8 + k * 24 + 11
    a.add(a.path_arrow(f"M {x_from} {HY + 22} Q {(x_from + S0X + 10 + j * 22) / 2:.0f} {HY - 6} {S0X + 11 + j * 22} {HY + 20}", "green", sw=1.4), show=[4])
    a.add(obj(S0X + 4 + j * 22, HY + 24, 1, w=20), show=[4])
a.add(a.text(60, 286, "살아 있는 3개만 Survivor 0으로 복사, 나이 0 → 1", size=11.5, weight="700", color=C["green"][0])
      + a.text(60, 310, "Eden은 하나하나 보지 않고 통째로 '빔' 처리 — 죽은 7개의 비용은 0", size=11.3, color=SUB)
      + a.text(60, 334, "실측: 젊은 세대에 살아 있는 0 MiB면 0.41 ms, 80 MiB면 41.9 ms (16-03)", size=11, color=MUTED), show=[4])
strip("젊은 GC = Eden + Survivor(from)에서 살아 있는 것만 Survivor(to)로 복사", [4])
note(["루트와, 늙은 세대가 젊은 세대를 가리키는 참조(카드 테이블, 16-05)에서 출발해 젊은 세대 안만 따라가요.",
      "늙은 세대 전체를 표시하지 않으니 늙은 세대가 아무리 커도 젊은 GC는 짧아요.",
      "프로그램은 그동안 멈춰요(Stop-The-World). 살아 있는 게 적으니 보통 수 ms예요."], [4], "green")

# ── ⑤ 젊은 GC 2 ──────────────────────────────────────────────────
heap([5], labels={"S0": "S0 · from", "S1": "S1 · to"}, hl={"S1"}, gen_labels=False)
EDEN5 = [False, True, False, False, False, True, False, False, False, False]
for k, live in enumerate(EDEN5):
    a.add(obj(EX + 8 + k * 24, HY + 24, 0, "orange" if live else "gray", dead=not live), show=[5])
S0_5 = [(1, True), (1, False), (1, True)]
for j, (age, live) in enumerate(S0_5):
    a.add(obj(S0X + 4 + j * 22, HY + 24, age, dead=not live, w=20), show=[5])
dest = [("S0", 0, 2), ("S0", 2, 2), ("E", 1, 1), ("E", 5, 1)]
for j, (src, idx, age) in enumerate(dest):
    x_from = (S0X + 4 + idx * 22 + 10) if src == "S0" else (EX + 8 + idx * 24 + 11)
    col = "blue" if src == "S0" else "green"
    a.add(a.path_arrow(f"M {x_from} {HY + HH - 2} Q {(x_from + S1X + 12 + (j % 3) * 22) / 2:.0f} {HY + HH + 50} {S1X + 12 + (j % 3) * 22} {HY + HH + 2}" if j < 3 else
                       f"M {x_from} {HY + HH - 2} Q {(x_from + S1X + 12) / 2:.0f} {HY + HH + 60} {S1X + 12} {HY + 50}", col, sw=1.3), show=[5])
for j, age in enumerate([2, 2, 1]):
    a.add(obj(S1X + 4 + j * 22, HY + 6, age, w=20), show=[5])
a.add(obj(S1X + 4, HY + 38, 1, w=20), show=[5])
a.add(a.text(60, 300, "Survivor 0의 살아 있는 2개(나이 1 → 2) + Eden의 살아 있는 2개(0 → 1)를 Survivor 1로", size=11.3, weight="700", color=TEXT)
      + a.text(60, 324, "끝나면 Eden과 Survivor 0이 통째로 비고, 다음엔 Survivor 1이 from, 0이 to가 돼요", size=11.3, color=SUB)
      + a.text(60, 348, "실측: 객체 하나의 주소가 GC마다 0xfce7a5e0 ↔ 0xfccea5e0 두 곳을 오갔어요", size=11, color=MUTED), show=[5])
strip("Survivor 두 개 = 복사 GC가 쓸 '비워 둔 공간' — 늘 하나는 비어 있음", [5])
note(["복사 GC는 옮겨 갈 빈 공간이 있어야 해요(16-03). 젊은 세대 전체의 절반 대신 작은 Survivor 하나만 비워 둬요.",
      "가능한 이유는 살아남는 게 적어서예요. Eden 8 + Survivor 1 + 1 구성이면 젊은 세대의 10%만 놀아요.",
      "GC 로그와 gcHeapInfo는 GC 뒤에 객체가 든 쪽을 늘 'from'이라고 불러요. 이름이 교대로 바뀌는 거예요."], [5])

# ── ⑥ 승격 ────────────────────────────────────────────────────────
ROWS6 = [("젊은 GC 1번 뒤", "나이 1", "0xfce79c58", "Survivor", "blue"), ("2번 뒤", "나이 2", "0xfcce9d58", "Survivor", "blue"),
         ("3 ~ 15번", "나이 3 → 15", "0xfce7a5e0 ↔ 0xfccea5e0", "Survivor 왕복", "blue"),
         ("16번 뒤", "나이 15", "0xfd204a18", "Old로 승격", "purple"), ("17 · 18번 뒤", "나이 15", "0xfd204a18", "안 움직임", "gray")]
a.add(a.text(52, 128, "Serial -Xmn16m · int[4] 하나를 쥐고 젊은 GC를 18번 일으킴 — 나이는 마크 워드, 주소는 Unsafe로 읽음 (실측)", size=11.2, weight="700", color=TEXT), show=[6])
for k, (nm, age, ad, sp, col) in enumerate(ROWS6):
    y = 140 + k * 44
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 36, fill, line, rx=6, sw=1.2) + a.text(66, y + 23, nm, size=11.5, weight="700", color=line)
          + mono(220, y + 23, age, size=11.5, weight="700", color=line) + mono(340, y + 23, ad, size=11.2) + a.text(736, y + 23, sp, size=11.5, anchor="end", weight="700", color=line), show=[6])
a.add(a.text(52, 376, "문턱은 MaxTenuringThreshold(기본 15)가 최대 — Survivor가 붐비면 GC가 더 낮게 잡아요(TargetSurvivorRatio 50%)", size=10.8, color=SUB), show=[6])
strip("나이 = 살아남은 젊은 GC 횟수 · 문턱에 닿으면 Old로 승격(promotion)", [6])
note(["15번을 살아남았다면 '오래 살 객체'라고 보고 늙은 세대로 보내요. 이제 젊은 GC는 이 객체를 복사하지 않아요.",
      "늙은 세대에선 나이를 더 세지 않아요(실측: 15에서 멈춤). 주소도 늙은 세대가 치워질 때까지 그대로예요.",
      "늙은 세대가 차면 그때 늙은 세대까지 치우는 GC가 돌아요(Serial·Parallel은 전체 GC, G1은 동시 표시 + 혼합 GC)."], [6], "purple")

# ── ⑦ 조기 승격 ───────────────────────────────────────────────────
heap([7], labels={"S0": "S0 (작음)", "S1": "S1"}, hl={"S0", "Old"})
for k in range(4):
    a.add(obj(EX + 8 + k * 24, HY + 24, 0, "orange"), show=[7])
a.add(obj(S0X + 4, HY + 24, 1, w=20) + obj(S0X + 26, HY + 24, 1, w=20) + obj(S0X + 48, HY + 24, 1, w=20), show=[7])
for k in range(2):
    a.add(a.path_arrow(f"M {EX + 8 + (2 + k) * 24 + 11} {HY + 22} Q {(EX + 300 + OX) / 2:.0f} {HY - 8 - k * 4} {OX + 20 + k * 26} {HY + 20}", "red", sw=1.5, dash="5 3"), show=[7])
    a.add(obj(OX + 10 + k * 26, HY + 24, 1, "red"), show=[7])
a.add(a.text(OX + 70, HY + 40, "← 자리가 없어 나이 1에 승격", size=10.5, color=C["red"][0], weight="700"), show=[7])
ROWS7 = [("SurvivorRatio=8 (Survivor 2.4 MiB)", "승격 339 MiB · 전체 GC 3번 · 문턱 1", "red"), ("SurvivorRatio=2 (Survivor 6 MiB)", "승격 0 MiB · 전체 GC 0번 · 문턱 15", "green")]
for k, (nm, v, col) in enumerate(ROWS7):
    y = 282 + k * 42
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 34, fill, line, rx=6, sw=1.2) + a.text(66, y + 22, nm, size=11.5, weight="700", color=line) + a.text(736, y + 22, v, size=11.5, anchor="end", weight="700", color=line), show=[7])
a.add(a.text(52, 378, "실측: 최근 세션 약 3 MiB가 젊은 GC 한두 번을 살아남는 프로그램, -Xmx128m -Xmn24m, 요청 40만 건", size=10.8, color=MUTED), show=[7])
strip("Survivor가 넘치면 → 나이와 상관없이 Old로 (조기 승격)", [7])
note(["조금만 더 살다 죽을 '중간 수명' 객체가 늙은 세대로 가면, 거기서 죽어 쌓여요. 젊은 GC는 그걸 못 치워요.",
      "늙은 세대가 쓰레기로 차면 비싼 전체 GC가 와요. Survivor를 키우자 승격이 339 MiB → 0이 됐어요.",
      "Eden이 작아져 젊은 GC는 250 → 406번으로 늘었지만 합계 시간은 비슷했어요(205 vs 220 ms)."], [7], "red")

# ── ⑧ 효과 ────────────────────────────────────────────────────────
a.add(a.text(52, 128, "끝까지 사는 노드 600만 개 + 짧게 사는 쓰레기 약 4.5 GiB · -Xmx1g · 3번 중 가운데 (실측)", size=11.3, weight="700", color=TEXT), show=[8])
B8 = [("Shenandoah (25) 세대 없음", 1.82, 2.01, "gray"), ("Shenandoah (25) 세대 모드", 1.21, 1.45, "green"),
      ("ZGC (21) 세대 없음", 1.58, 2.14, "gray"), ("ZGC (21) 세대 모드", 0.88, 1.53, "green")]
for k, (nm, wall, cpu, col) in enumerate(B8):
    y = 142 + k * 50 + (12 if k >= 2 else 0)
    line, fill = C[col]
    w1 = wall / 2.2 * 300
    w2 = cpu / 2.2 * 300
    a.add(a.text(262, y + 17, nm, size=11.3, anchor="end", weight="700", color=TEXT)
          + a.rect(274, y + 4, w1, 16, fill, line, rx=3, sw=1.2) + a.text(280 + w1, y + 17, f"걸린 시간 {wall:.2f} s", size=10.8, weight="700", color=line)
          + a.rect(274, y + 23, w2, 14, "#FFFFFF", line, rx=3, sw=1.1, dash="4 2") + a.text(280 + w2, y + 35, f"CPU {cpu:.2f} s", size=10.5, color=SUB), show=[8])
a.add(a.text(52, 378, "세대 없음: 사이클마다 노드 600만 개를 다시 표시 · 세대 모드: 대부분 젊은 영역만 — JDK 24부터 ZGC는 세대 모드만 남음", size=10.8, color=SUB), show=[8])
strip("같은 일, 같은 힙 — 세대를 나누니 시간 33~44%, CPU 28~29% 줄었다", [8])
note(["오래 사는 데이터가 많을수록 세대의 효과가 커요. 세대가 없으면 매번 그것까지 다 표시해야 하거든요.",
      "그래서 동시 GC들도 결국 세대를 나눴어요. ZGC는 21에 세대 모드를 넣고 23에 기본, 24에 유일한 모드가 됐어요.",
      "Shenandoah는 25에서 세대 모드가 정식 기능이 됐지만 기본은 아직 세대 없음이에요(16-10)."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-04_generational-gc.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
