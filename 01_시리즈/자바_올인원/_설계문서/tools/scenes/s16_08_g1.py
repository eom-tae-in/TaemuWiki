"""16-08 G1 — 리전, 젊은 GC, 동시 표시와 생존율, 후보 고르기, 혼합 GC, Humongous, 멈춤 목표, 실패"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "쓰레기가 많은 리전부터", "G1 · Regions · Mixed GC · Humongous",
         "G1은 힙을 같은 크기의 리전 2,048개 안팎으로 나누고, 리전마다 Eden·Survivor·Old·Humongous 역할을 그때그때 붙여요. 젊은 GC는 젊은 리전 전부를 비워요. "
         "동시 표시가 끝나면 늙은 리전마다 살아 있는 양을 알게 되고, 쓰레기가 많은 리전부터 후보로 골라 다음 젊은 GC들에 몇 개씩 얹어 함께 비워요. 이것이 혼합 GC예요. "
         "실측으로 늙은 리전 157개 중 생존율 20% 미만이 75개였고, 후보 90개를 세 번의 혼합 GC로 비웠어요. 리전 절반을 넘는 배열은 Humongous가 되어 리전을 통째로 차지해서, 1 MiB 리전에서 byte[1 MiB]가 2 MiB를 썼어요. "
         "멈춤 목표를 10 ms로 낮추자 Eden이 106개에서 21개 리전으로 줄었고 처리량이 23% 줄었어요.",
         scenes=[(4.6, "① 힙을 같은 크기 리전으로"),
                 (4.8, "② 젊은 GC: 젊은 리전을 모두 비움"),
                 (4.8, "③ 동시 표시: 늙은 리전마다 생존율"),
                 (5.0, "④ 쓰레기가 많은 리전부터 후보로"),
                 (5.0, "⑤ 혼합 GC: 젊은 리전 + 후보 몇 개"),
                 (4.8, "⑥ Humongous: 큰 배열은 리전을 통째로"),
                 (4.8, "⑦ 멈춤 목표 = 한 번에 비울 양"),
                 (4.8, "⑧ 따라잡지 못하면")])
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


a.add(a.panel(24, 104, 752, 290), show=ALL)

COLS, ROWS = 12, 4
GX, GY, CWD, CHT, GAP = 52, 136, 52, 40, 6
KIND = {"E": "orange", "S": "blue", "O": "purple", "H": "red", ".": "gray", "X": "green"}


def cell(i, kind, label=None, hl=False, dash=False):
    r, c = divmod(i, COLS)
    x, y = GX + c * (CWD + GAP), GY + r * (CHT + GAP)
    line, fill = C[KIND[kind]]
    if kind == ".":
        out = a.rect(x, y, CWD, CHT, "#FFFFFF", "#CBD5E1", rx=5, sw=1, dash="3 3")
    else:
        out = a.rect(x, y, CWD, CHT, fill, line, rx=5, sw=2.4 if hl else 1.2, dash="5 3" if dash else None)
    lab = label if label is not None else ("" if kind == "." else kind)
    if lab:
        out += a.text(x + CWD / 2, y + CHT / 2 + 5, lab, size=11 if len(lab) > 2 else 12, anchor="middle", weight="700", color=line)
    return out


def grid(layout, show, labels=None, hl=(), dash=()):
    out = ""
    for i, k in enumerate(layout):
        out += cell(i, k, (labels or {}).get(i), i in hl, i in dash)
    a.add(out, show=show)


def legend(show, y=338):
    out = ""
    for k, (kind, nm) in enumerate([("E", "Eden"), ("S", "Survivor"), ("O", "Old"), ("H", "Humongous"), (".", "빈 리전")]):
        x = 52 + k * 128
        line, fill = C[KIND[kind]]
        out += a.rect(x, y, 16, 16, "#FFFFFF" if kind == "." else fill, "#CBD5E1" if kind == "." else line, rx=3, sw=1.2) + a.text(x + 22, y + 13, nm, size=11, color=SUB)
    a.add(out, show=show)


# 기본 배치 (48칸)
BASE = list("EEOO.OEEOSO."
            "OOE.OOHHEO.E"
            "O.EOO.OEE.OO"
            "S.OEO..OEO.E")
# ① 구조
grid(BASE, [1])
legend([1])
a.add(a.text(52, 376, "실측: -Xmx256m → 1 MiB × 256개 · 4g → 2 MiB × 2,048개 · 16g → 8 MiB × 2,048개 · 64g → 32 MiB × 2,048개", size=11, color=SUB), show=[1])
strip("힙 = 같은 크기 리전 약 2,048개 · 역할(E·S·O·H)은 그때그때 붙음", [1])
note(["리전 크기 = 힙 ÷ 2,048을 1~32 MiB로 맞춘 2의 거듭제곱이에요(직접 주면 512 MiB까지).",
      "Eden·Survivor·Old가 주소 범위로 딱 나뉜 Serial·Parallel(16-06)과 달리, 어느 리전이든 무엇이든 될 수 있어요.",
      "그래서 젊은 세대 크기를 GC마다 리전 개수로 늘였다 줄였다 할 수 있어요 — 멈춤 목표를 맞추는 손잡이예요."], [1])

# ② 젊은 GC
young_idx = [i for i, k in enumerate(BASE) if k in "ES"]
after2 = ["." if k in "ES" else k for k in BASE]
for i, j in [(4, "S"), (11, "S"), (13, "O"), (29, "S")]:
    after2[i] = j
grid(BASE, [2], hl=set(young_idx))
a.add(a.text(52, 344, "젊은 GC의 '수거 집합'(collection set) = Eden·Survivor 리전 전부 → 살아 있는 것만 빈 리전으로 복사", size=11.3, weight="700", color=TEXT)
      + a.text(52, 366, "실측 GC(6): Eden 75 → 0 · Survivor 14 → 12 · Old 79 → 105(나이 든 것 승격) · 멈춤 5.7 ms", size=11.2, color=SUB)
      + a.text(52, 386, "→ 비운 리전은 통째로 빈 리전 목록으로. 복사라서 단편화도 없음(16-03)", size=11, color=MUTED), show=[2])
strip("젊은 GC = 젊은 리전(굵은 테두리) 전부를 비우는 복사 — STW, 여러 스레드", [2])
note(["16-04의 젊은 GC와 같아요. 다만 Eden이 한 덩어리가 아니라 리전 여러 개예요.",
      "늙은 → 젊은 참조는 카드 테이블과 리전별 기억 집합(remembered set)으로 찾아요(16-05).",
      "다음 젊은 GC까지 Eden에 리전을 몇 개 줄지는 지난 GC들의 시간을 보고 멈춤 목표에 맞춰 정해요."], [2])

# ③ 동시 표시 — 생존율
LIVE = {2: 12, 3: 85, 5: 30, 8: 6, 10: 92, 12: 15, 13: 88, 16: 40, 17: 9, 21: 95, 24: 18, 27: 70, 28: 3, 30: 22, 34: 90, 35: 11, 38: 14, 40: 97, 43: 8, 45: 26}
lab3 = {i: f"{v}%" for i, v in LIVE.items()}
lay3 = ["O" if i in LIVE else ("H" if BASE[i] == "H" else ".") for i in range(48)]
grid(lay3, [3], labels=lab3)
a.add(a.text(52, 344, "숫자 = 그 리전에서 살아 있는 바이트 비율(동시 표시 결과) — 프로그램은 그동안 계속 돎", size=11.3, weight="700", color=TEXT)
      + a.text(52, 366, "실측 늙은 리전 157개: 0~20% 75개 · 20~40% 36개 · 40~60% 3개 · 60~80% 1개 · 80~100% 42개", size=11.2, color=SUB)
      + a.text(52, 386, "힙 363 MB 중 사용 174 MB, 그중 살아 있는 것은 83 MB(22.9%)", size=11, color=MUTED), show=[3])
strip("늙은 세대가 IHOP 문턱을 넘으면 → 동시 표시(SATB, 16-05) → 리전별 생존량", [3])
note(["표시 시작은 젊은 GC에 얹고(Concurrent Start), 표시는 프로그램과 함께, 끝은 짧은 Remark·Cleanup 멈춤이에요.",
      "결과로 '어느 늙은 리전에 쓰레기가 얼마나 있나'를 알게 돼요. 이게 Garbage-First라는 이름의 근거예요.",
      "생존율이 높은 리전을 옮기면 복사만 많고 얻는 공간은 적어요. 낮은 리전이 '싸고 많이 남는' 리전이에요."], [3], "purple")

# ④ 후보 고르기
cand = {i for i, v in LIVE.items() if v < 85}
excl = {i for i, v in LIVE.items() if v >= 85}
grid(lay3, [4], labels=lab3, hl=cand, dash=excl)
a.add(a.text(52, 344, "굵은 테두리 = 후보(생존율 낮은 순) · 점선 = 제외(생존율 85% 이상: G1MixedGCLiveThresholdPercent)", size=11.2, weight="700", color=TEXT)
      + a.text(52, 366, "실측: 후보 119개 중 29개는 '남겨도 되는 낭비'(힙의 5%, G1HeapWastePercent)로 빼고 90개 → 묶음 17개", size=11.2, color=SUB)
      + a.text(52, 386, "→ 한 번에 최소 90 ÷ 8 = 12개, 최대 힙 리전의 10%(37개)씩 혼합 GC에 얹음", size=11, color=MUTED), show=[4])
strip("후보 = 쓰레기 많은 늙은 리전 · 거의 다 살아 있는 리전은 건드리지 않음", [4])
note(["후보를 '되찾을 공간이 큰 순서'로 줄 세워요. 끝쪽의 비싼 리전 몇 개는 아예 포기해요(낭비 허용 5%).",
      "후보를 혼합 GC 8번(G1MixedGCCountTarget)에 나눠 비우도록 한 번의 양을 정해요. 한꺼번에 비우면 멈춤이 길어지니까요.",
      "JDK 25 로그는 비슷한 리전을 '수거 묶음'(collection group)으로 묶어 함께 다뤄요."], [4], "purple")

# ⑤ 혼합 GC
lay5 = list(lay3)
mixed1 = sorted(cand, key=lambda i: LIVE[i])[:6]
for i in range(48):
    if BASE[i] == "E":
        lay5[i] = "E"
grid(lay5, [5], labels=lab3, hl=set(mixed1) | {i for i in range(48) if BASE[i] == "E"})
a.add(a.text(52, 344, "혼합 GC = 젊은 리전 전부 + 생존율 가장 낮은 후보 몇 개(굵은 테두리) → 함께 비움", size=11.3, weight="700", color=TEXT)
      + a.text(52, 366, "실측: Prepare Mixed → Mixed GC(11) 후보 37개 · GC(12) 40개 · GC(13) 13개(후보 소진) — 멈춤은 매번 5~6 ms", size=11.2, color=SUB)
      + a.text(52, 386, "늙은 리전 수는 189 → 186 → 183: 비운 만큼 살아남은 것·승격된 것이 새 늙은 리전을 채움", size=11, color=MUTED), show=[5])
strip("Mixed GC: 늙은 세대를 '조금씩' 복사로 비우기 = 멈춤이 짧은 압축", [5])
note(["늙은 세대도 복사로 비우니 단편화가 쌓이지 않아요. CMS의 가장 큰 약점(16-07)을 이렇게 풀었어요.",
      "한 번에 비울 늙은 리전 수는 '예상 멈춤 시간'으로 정해요. 남은 후보는 다음 혼합 GC로 미뤄요.",
      "후보를 다 비우면(또는 남은 게 낭비 허용치 이하면) 다시 젊은 GC만 하는 시기로 돌아가요."], [5], "green")

# ⑥ Humongous
lay6 = ["." for _ in range(48)]
for i in [0, 1, 2]:
    lay6[i] = "E"
for i in [5, 6]:
    lay6[i] = "H"
for i in [14, 15, 16]:
    lay6[i] = "H"
lay6[20] = "H"
grid(lay6, [6], labels={5: "H", 6: "H+", 14: "H", 15: "H+", 16: "H+", 20: "H"})
a.add(a.text(52, 344, "리전 1 MiB에서 실측: byte[0.49 MiB] → 0.47 MiB(보통) · byte[0.5 MiB] → 리전 1개 · byte[1 MiB] → 리전 2개(2 MiB!) · byte[2 MiB] → 3개", size=11, weight="700", color=TEXT)
      + a.text(52, 366, "배열 헤더 16바이트 때문에 1 MiB짜리가 리전 하나를 살짝 넘어 두 개를 씀 — 나머지 칸은 아무도 못 씀", size=11.2, color=SUB)
      + a.text(52, 386, "죽은 큰 배열은 젊은 GC 때 바로 회수(eager reclaim): 실측 Humongous regions 40 → 0", size=11, color=MUTED), show=[6])
strip("리전 절반을 넘는 객체 = Humongous → 연속된 빈 리전을 통째로", [6])
note(["큰 객체를 복사하면 비싸니 늙은 세대에 바로 두고 옮기지 않아요. 대신 연속된 빈 리전이 필요해요.",
      "큰 배열을 자주 만들면 리전 낭비와 단편화가 생기고, 연속 리전을 못 찾으면 전체 GC가 와요.",
      "해결: 리전 크기를 키우기(-XX:G1HeapRegionSize), 배열을 작게 쪼개기, 버퍼 재사용하기."], [6], "red")

# ⑦ 멈춤 목표
G7 = [("200 ms(기본)", 5.24, 106, 97424), ("50 ms", 5.55, 104, 90437), ("10 ms", 3.67, 21, 74786), ("2 ms", 2.76, 21, 50816)]
a.add(a.text(52, 130, "같은 일 4초 · 힙 512 MiB · MaxGCPauseMillis만 바꿈 (실측)", size=11.3, weight="700", color=TEXT)
      + a.text(214, 156, "멈춤 가운데", size=10.5, anchor="middle", color=MUTED) + a.text(400, 156, "GC 직전 Eden 리전", size=10.5, anchor="middle", color=MUTED)
      + a.text(620, 156, "4초 동안 처리한 요청", size=10.5, anchor="middle", color=MUTED), show=[7])
for k, (nm, ms, eden, req) in enumerate(G7):
    y = 166 + k * 44
    col = "green" if k < 2 else ("orange" if k == 2 else "red")
    line, fill = C[col]
    a.add(a.text(130, y + 22, "목표 " + nm, size=11.5, anchor="end", weight="700", color=TEXT)
          + a.rect(144, y + 8, ms / 6 * 120, 20, fill, line, rx=3, sw=1.1) + a.text(150 + ms / 6 * 120, y + 23, f"{ms:.2f} ms", size=10.8, weight="700", color=line)
          + a.rect(330, y + 8, eden / 110 * 140, 20, fill, line, rx=3, sw=1.1) + a.text(336 + eden / 110 * 140, y + 23, f"{eden}개", size=10.8, weight="700", color=line)
          + a.rect(520, y + 8, req / 100000 * 200, 20, fill, line, rx=3, sw=1.1) + a.text(526 + req / 100000 * 200, y + 23, f"{req:,}", size=10.8, weight="700", color=line), show=[7])
a.add(a.text(52, 360, "목표를 10 ms로 낮추자 Eden을 106 → 21개로 줄여 GC를 자주·짧게 → 처리량 23% 감소 · 2 ms는 48% 감소", size=11.2, weight="700", color=TEXT)
      + a.text(52, 382, "200 ms와 50 ms는 이미 목표 안이라 거의 같았어요 — 목표는 '상한'이지 '맞추려는 값'이 아니에요", size=11, color=SUB), show=[7])
strip("MaxGCPauseMillis(기본 200 ms) = Eden 리전 수와 혼합 GC 양을 정하는 기준", [7])
note(["G1은 지난 GC들의 시간으로 '리전 하나를 비우는 데 몇 ms'를 예측하고, 목표 안에 들어갈 만큼만 수거 집합에 넣어요.",
      "목표를 낮추면 한 번에 적게 비우니 멈춤은 짧아지지만 더 자주 멈추고, GC 총비용이 늘어 처리량이 줄어요.",
      "그래서 G1에서 -Xmn·NewRatio로 젊은 세대를 고정하면 이 조절이 꺼져요. 목표만 주는 게 정석이에요."], [7])

# ⑧ 실패
F8 = [("대피 실패 (evacuation failure)", "복사할 빈 리전이 모자람 → 못 옮긴 객체는 제자리에 두고(자기 전달) 마저 끝냄", "orange"),
      ("Humongous 할당 실패", "연속된 빈 리전을 못 찾음 → GC로 공간을 만든 뒤 다시 시도", "red"),
      ("전체 GC (Pause Full)", "힙 전체 마크-컴팩트 — 10부터 병렬(JEP 307): 실측 17.8 ms, 스레드 1개면 32.2 ms", "purple")]
for k, (nm, d, col) in enumerate(F8):
    y = 128 + k * 62
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 52, fill, line, rx=7, sw=1.3) + a.text(66, y + 22, nm, size=12, weight="700", color=line) + a.text(66, y + 42, d, size=11, color=SUB), show=[8])
a.add(a.text(52, 340, "실측(16-07 ④, 힙 256 MiB에 계속 승격): 동시 주기 100번 · 대피 실패 168번 · 전체 GC 96번", size=11.2, weight="700", color=TEXT)
      + a.text(52, 362, "→ 힙을 늘리거나, 동시 표시를 더 일찍(IHOP) / 더 빨리(ConcGCThreads) 하거나, 승격을 줄이기", size=11.2, color=SUB)
      + a.text(52, 384, "기본 GC: JDK 9부터 서버급 기계에서 G1 → JDK 27부터 모든 환경에서 G1(JEP 523)", size=11, color=MUTED), show=[8])
strip("동시 표시와 혼합 GC가 할당을 못 따라가면 → 결국 STW로 물러남", [8])
note(["G1의 연료는 여유 리전이에요. 젊은 GC가 옮길 곳, 혼합 GC가 비울 시간이 모두 여유에서 나와요.",
      "적응형 IHOP이 동시 표시 시작 시점을 실측으로 맞춰요(실측 문턱 27.6~49.1% 사이에서 102번 재계산).",
      "그래도 모자라면 전체 GC — CMS와 달리 병렬이지만, 여전히 G1이 가장 피하고 싶은 멈춤이에요."], [8], "red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-08_g1-regions.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
