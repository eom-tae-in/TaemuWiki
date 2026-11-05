"""13-12 데드락·라이브락·기아 — 대기 그래프의 순환, 네 조건, 순서 정하기, 식사하는 철학자"""
import sys, math, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "서로를 기다리는 원", "데드락 · 라이브락 · 기아",
         "스레드 1은 락 A를 쥔 채 B를 기다리고, 스레드 2는 B를 쥔 채 A를 기다려요. 누가 무엇을 기다리는지 화살표로 이으면 원이 생기고, 원 안의 스레드는 영원히 멈춰요. "
         "데드락은 상호 배제, 점유 대기, 비선점, 순환 대기 네 조건이 모두 맞을 때 생기고, 그중 하나만 깨면 막을 수 있어요. 가장 흔한 방법은 모든 스레드가 같은 순서로 락을 잡는 거예요. "
         "식사하는 철학자 다섯 명이 모두 왼쪽 포크부터 들면 원이 생기지만, 한 명만 오른쪽부터 들게 하면 원이 끊어져요. "
         "tryLock으로 못 잡으면 놓고 곧바로 다시 하면 둘이 계속 양보만 하는 라이브락이 생기고, 놓자마자 다시 잡는 스레드가 있으면 다른 스레드는 굶어요.",
         scenes=[(4.2, "① A를 쥐고 B를 기다림 ↔ B를 쥐고 A를 기다림 — 대기 그래프에 원"),
                 (4.4, "② 데드락의 네 조건 — 하나라도 깨면 생기지 않아요"),
                 (4.0, "③ 해결 1: 모두 같은 순서로(A 다음 B) — 원이 생길 수 없어요"),
                 (4.2, "④ 식사하는 철학자: 모두 왼쪽 포크부터 → 다섯 명이 원을 이뤄 멈춤"),
                 (4.0, "⑤ 한 명만 오른쪽부터 → 원이 끊겨 누군가는 먹을 수 있어요"),
                 (4.2, "⑥ 라이브락: 못 잡으면 놓고 곧바로 다시 — 서로 양보만 반복"),
                 (4.2, "⑦ 기아: 놓자마자 다시 잡는 스레드가 있으면 다른 쪽은 굶어요"),
                 (4.8, "⑧ 실측과 정리")])


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def thread(cx, cy, name, color, show, r=30):
    a.add(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{C[color][1]}" stroke="{C[color][0]}" stroke-width="2.2"/>'
          + a.text(cx, cy + 5, name, size=13, anchor="middle", weight="700", color=C[color][0]), show=show)


def lock(cx, cy, name, show, color="orange"):
    a.add(a.rect(cx - 46, cy - 20, 92, 40, C[color][1], C[color][0], rx=8, sw=2)
          + a.text(cx, cy + 5, name, size=13.5, anchor="middle", weight="700", mono=True, color=C[color][0]), show=show)


# ── ①③ 대기 그래프 ───────────────────────────────────────────────────
a.add(a.panel(24, 104, 752, 290), show=[1, 2, 3, 4, 5, 6, 7, 8])
thread(170, 250, "T1", "blue", [1, 3])
thread(630, 250, "T2", "purple", [1, 3])
lock(400, 170, "락 A", [1, 3])
lock(400, 330, "락 B", [1, 3])

# ① 원
a.add(a.path_arrow("M 354 172 C 280 172, 210 196, 190 222", "green", sw=2.6), show=[1])
a.add(a.text(250, 168, "쥐고 있음", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[1])
a.add(a.path_arrow("M 190 278 C 210 310, 280 330, 350 330", "red", sw=2.4, dash="7 4"), show=[1])
a.add(a.text(250, 344, "기다림", size=11.5, anchor="middle", weight="700", color=C["red"][0]), show=[1])
a.add(a.path_arrow("M 446 330 C 520 330, 590 306, 610 278", "green", sw=2.6), show=[1])
a.add(a.text(552, 344, "쥐고 있음", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[1])
a.add(a.path_arrow("M 610 222 C 590 196, 520 172, 450 172", "red", sw=2.4, dash="7 4"), show=[1])
a.add(a.text(552, 168, "기다림", size=11.5, anchor="middle", weight="700", color=C["red"][0]), show=[1])
a.add(a.text(400, 256, "순환 → 영원히 멈춤", size=13, anchor="middle", weight="700", color=C["red"][0]), show=[1])

# ③ 순서
a.add(a.path_arrow("M 354 172 C 280 172, 210 196, 190 222", "green", sw=2.6), show=[3])
a.add(a.path_arrow("M 350 330 C 280 330, 210 310, 190 278", "green", sw=2.6), show=[3])
a.add(a.text(250, 168, "① A를 쥠", size=11.5, anchor="middle", weight="700", color=C["green"][0])
      + a.text(250, 350, "② 그다음 B도 쥠", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[3])
a.add(a.path_arrow("M 610 222 C 590 196, 520 172, 450 172", "red", sw=2.4, dash="7 4"), show=[3])
a.add(a.text(552, 168, "A부터 기다림", size=11.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(560, 330, "B는 아직 안 쥠", size=11.5, anchor="middle", weight="700", color=MUTED), show=[3])
a.add(a.text(400, 256, "원이 없음 → T1이 끝나면 T2 차례", size=13, anchor="middle", weight="700", color=C["green"][0]), show=[3])

strip("synchronized (A) { synchronized (B) { … } }   vs   synchronized (B) { synchronized (A) { … } }", [1], size=11.8)
note(["누가 무엇을 기다리는지 화살표로 이은 '대기 그래프'에 원이 생기면 그 안의 스레드는 영원히 멈춰요",
      "실측: 반대 방향 이체 두 스레드가 2~38 ms 만에 데드락 (5번 중 5번)",
      "상태는 둘 다 BLOCKED, jcmd Thread.print가 'Found one Java-level deadlock'으로 알려 줘요"], [1], color="red")

# ② 네 조건
conds = [("상호 배제", "한 번에 한 스레드만 락을 쥘 수 있음", "락 대신 불변·무잠금 자료구조"),
         ("점유 대기", "쥔 채로 다른 것을 기다림", "필요한 것을 한 번에 잡거나, 못 잡으면 다 놓기"),
         ("비선점", "남이 쥔 락을 빼앗을 수 없음", "tryLock(시간) — 기다림에 한계를 둠"),
         ("순환 대기", "기다림이 원을 이룸", "모두 같은 순서로 잡기 ← 가장 흔한 해결")]
for k, (t1, t2, fix) in enumerate(conds):
    x = 44 + (k % 2) * 362
    y = 120 + (k // 2) * 134
    col = "green" if k == 3 else "gray"
    a.add(a.rect(x, y, 350, 120, C[col][1], C[col][0], rx=10, sw=1.6)
          + a.text(x + 18, y + 32, f"{k + 1}. {t1}", size=15, weight="700", color=TEXT)
          + a.text(x + 18, y + 60, t2, size=12.5, color=SUB)
          + a.text(x + 18, y + 96, "깨기: " + fix, size=12, weight="700", color=C["green"][0] if k == 3 else C["blue"][0]), show=[2])
strip("데드락 = 상호 배제 ∧ 점유 대기 ∧ 비선점 ∧ 순환 대기   (Coffman, 1971)", [2])
note(["네 조건이 모두 맞아야 데드락이 생겨요 — 그래서 하나만 깨도 막을 수 있어요",
      "자바의 synchronized는 앞의 세 조건을 늘 만족해요(인터럽트로도 못 빼앗음)",
      "그래서 실무 해결은 대부분 '순환 대기'를 깨는 것: 락을 잡는 순서를 전역으로 정하기"], [2])
strip("Account first = from.id < to.id ? from : to;   // 항상 id가 작은 쪽부터", [3])
note(["모든 스레드가 A → B 순서로만 잡으면, B를 쥔 스레드는 이미 A도 쥔 스레드뿐이에요",
      "그래서 'B를 쥐고 A를 기다리는' 화살표가 생길 수 없고, 원도 생길 수 없어요",
      "실측: 반대 방향 이체 각 1,000만 번 × 3번, 데드락 0번 · 잔액 합 그대로"], [3], color="green")

# ── ④⑤ 철학자 ─────────────────────────────────────────────────────────
CX, CY, RP, RF = 400, 250, 108, 66


def ppos(i, r):
    ang = math.radians(-90 + 72 * i)
    return CX + r * math.cos(ang), CY + r * math.sin(ang)


def fpos(i, r=RF):
    ang = math.radians(-90 + 72 * i + 36)
    return CX + r * math.cos(ang), CY + r * math.sin(ang)


a.add(f'<circle cx="{CX}" cy="{CY}" r="52" fill="#F8F5EE" stroke="#D6D2C8" stroke-width="1.4"/>'
      + a.text(CX, CY + 5, "식탁", size=12, anchor="middle", color=MUTED, weight="700"), show=[4, 5])
for i in range(5):
    x, y = fpos(i)
    a.add(f'<rect x="{x - 5:.1f}" y="{y - 16:.1f}" width="10" height="32" rx="4" fill="{C["gray"][0]}" '
          f'transform="rotate({-90 + 72 * i + 36 + 90:.0f} {x:.1f} {y:.1f})"/>', show=[4, 5])
    tx, ty = fpos(i, 34)
    a.add(a.text(tx, ty + 4, f"F{i}", size=10, anchor="middle", weight="700", color=MUTED), show=[4, 5])
# ④ 모두 왼쪽(F_i)을 쥐고 오른쪽(F_{i+1}=F_{(i-1)})... 철학자 i의 왼쪽 = F_i, 오른쪽 = F_{i-1}
for i in range(5):
    px, py = ppos(i, RP)
    held = fpos(i, RF + 6)
    want = fpos((i - 1) % 5, RF + 6)
    a.add(a.arrow(px + (held[0] - px) * 0.32, py + (held[1] - py) * 0.32, held[0] + (px - held[0]) * 0.25, held[1] + (py - held[1]) * 0.25, "green", sw=2.4), show=[4])
    a.add(a.arrow(px + (want[0] - px) * 0.32, py + (want[1] - py) * 0.32, want[0] + (px - want[0]) * 0.25, want[1] + (py - want[1]) * 0.25, "red", sw=2, dash="5 3"), show=[4])
for i in range(5):
    px, py = ppos(i, RP)
    thread(px, py, f"P{i}", "red", [4], r=22)
# ⑤ P4만 오른쪽(F3)부터: P4는 F3을 기다리며 아무것도 안 쥠 → F4가 비어 P0이 F0과 F4를 쥐고 먹음
eat = {0}
for i in range(5):
    px, py = ppos(i, RP)
    if i == 4:
        want = fpos(3, RF + 6)
        a.add(a.arrow(px + (want[0] - px) * 0.32, py + (want[1] - py) * 0.32, want[0] + (px - want[0]) * 0.25, want[1] + (py - want[1]) * 0.25, "red", sw=2, dash="5 3"), show=[5])
        thread(px, py, "P4", "gray", [5], r=22)
        continue
    for fi in ([0, 4] if i == 0 else [i]):
        held = fpos(fi, RF + 6)
        a.add(a.arrow(px + (held[0] - px) * 0.32, py + (held[1] - py) * 0.32, held[0] + (px - held[0]) * 0.25, held[1] + (py - held[1]) * 0.25, "green", sw=2.4), show=[5])
    if i != 0:
        want = fpos((i - 1) % 5, RF + 6)
        a.add(a.arrow(px + (want[0] - px) * 0.32, py + (want[1] - py) * 0.32, want[0] + (px - want[0]) * 0.25, want[1] + (py - want[1]) * 0.25, "red", sw=2, dash="5 3"), show=[5])
    thread(px, py, f"P{i}", "green" if i in eat else "blue", [5], r=22)
a.add(a.badge(436, 116, "P0: 포크 두 개 — 식사 중", "green", size=11.5), show=[5])
a.add(a.text(60, 140, "모두 '왼쪽'을 쥐고", size=12.5, weight="700", color=C["green"][0])
      + a.text(60, 162, "'오른쪽'을 기다림", size=12.5, weight="700", color=C["red"][0])
      + a.text(60, 196, "실측: 5 ms 만에", size=12.5, color=SUB)
      + a.text(60, 218, "5명 모두 BLOCKED", size=12.5, weight="700", color=C["red"][0]), show=[4])
a.add(a.text(60, 140, "P4만 오른쪽(F3)부터:", size=12.5, weight="700", color=TEXT)
      + a.text(60, 162, "F3을 기다리느라", size=12.5, color=SUB)
      + a.text(60, 184, "F4를 안 쥠", size=12.5, color=SUB)
      + a.text(60, 218, "실측: 2초 동안", size=12.5, color=SUB)
      + a.text(60, 240, "데드락 없음", size=12.5, weight="700", color=C["green"][0]), show=[5])
a.add(a.text(740, 300, "식사 횟수 (2초)", size=11.5, anchor="end", weight="700", color=MUTED)
      + a.text(740, 322, "P0 31만 · P1 57만", size=11.5, anchor="end", color=SUB)
      + a.text(740, 342, "P2 34만 · P3 114만", size=11.5, anchor="end", color=SUB)
      + a.text(740, 362, "P4 34만 — 고르지 않음", size=11.5, anchor="end", weight="700", color=C["orange"][0]), show=[5])
strip("synchronized (left) { synchronized (right) { eat(); } }      // 철학자 5명이 모두", [4], size=12)
note(["철학자 i는 포크 F(i)와 F(i-1)이 있어야 먹어요 — 다섯이 동시에 왼쪽 포크를 들면 오른쪽은 이미 이웃 손에",
      "다섯 개의 '쥐고 있음'과 다섯 개의 '기다림'이 식탁을 한 바퀴 도는 원이 돼요",
      "다익스트라가 1965년 낸 문제로, 자원을 나눠 쓰는 모든 시스템의 축소판이에요"], [4], color="red")
strip("Object first = (me == 4) ? right : left;    // 한 명만 순서를 뒤집기", [5])
note(["P4가 오른쪽부터 들려고 기다리는 동안 왼쪽 포크(F4)를 쥐지 않으니, 원의 한 고리가 빠져요",
      "포크에 번호를 매기고 '작은 번호부터'로 정한 것과 같아요 — 순환 대기를 깬 거예요",
      "데드락은 없어졌지만 식사 횟수는 3.7배까지 차이 났어요: 공정성은 별개의 문제(⑦)"], [5], color="green")

# ── ⑥ 라이브락 ───────────────────────────────────────────────────────
s6 = ""
s6 += a.text(44, 134, "tryLock()으로 둘 다 못 잡으면 놓고 곧바로 다시", size=12.5, weight="700", color=C["red"][0])
for row, (name, col, own, other) in enumerate([("T1", "blue", "A", "B"), ("T2", "purple", "B", "A")]):
    y = 152 + row * 46
    s6 += a.text(60, y + 21, name, size=13, weight="700", color=C[col][0])
    for k in range(4):
        x = 96 + k * 166
        s6 += a.rect(x, y, 70, 30, C[col][1], C[col][0], rx=6, sw=1.3) + a.text(x + 35, y + 20, f"{own} 쥠", size=11.5, anchor="middle", weight="700")
        s6 += a.rect(x + 74, y, 84, 30, C["red"][1], C["red"][0], rx=6, sw=1.3) + a.text(x + 116, y + 20, f"{other} 실패·놓음", size=11, anchor="middle", weight="700", color=C["red"][0])
s6 += a.text(44, 270, "각자 잠깐 무작위로 쉬었다 다시 (백오프)", size=12.5, weight="700", color=C["green"][0])
for row, (name, col, off) in enumerate([("T1", "blue", 0), ("T2", "purple", 120)]):
    y = 284 + row * 46
    s6 += a.text(60, y + 21, name, size=13, weight="700", color=C[col][0])
    s6 += a.rect(96 + off, y, 112, 30, C["green"][1], C["green"][0], rx=6, sw=1.3) + a.text(152 + off, y + 20, "A·B 쥠 → 이체", size=11.5, anchor="middle", weight="700", color=C["green"][0])
    s6 += a.rect(330 + off, y, 112, 30, C["green"][1], C["green"][0], rx=6, sw=1.3) + a.text(386 + off, y + 20, "A·B 쥠 → 이체", size=11.5, anchor="middle", weight="700", color=C["green"][0])
a.add(s6, show=[6])
strip("if (from.lock.tryLock()) { try { if (to.lock.tryLock()) { … } } finally { … } }  // 실패하면 다시", [6], size=11.4)
note(["멈추지는 않지만(상태는 RUNNABLE) 서로 양보만 하느라 일이 거의 진행되지 않는 게 라이브락이에요",
      "실측(각 20만 번): 곧바로 다시 → 988~3,321 ms, 이체 1번당 재시도 11~33번",
      "무작위로 0~199번 쉬고 다시 → 171~183 ms, 재시도 0.23~0.25번 — 최대 19배 빨라짐"], [6], color="red")

# ── ⑦ 기아 ────────────────────────────────────────────────────────────
s7 = a.text(44, 134, "같은 락을 1초 동안: 스레드0은 놓자마자 다시, 스레드1은 놓은 뒤 잠깐 다른 일", size=12.5, weight="700", color=MUTED)
bars = [("synchronized", 87.1, "92.7만 번"), ("ReentrantLock()", 78.2, "68.8만 번"), ("ReentrantLock(true) 공정", 63.2, "21.9만 번")]
for k, (name, p0, tot) in enumerate(bars):
    y = 162 + k * 68
    s7 += a.text(44, y + 4, name, size=12.5, weight="700")
    s7 += a.text(756, y + 4, "전체 " + tot, size=12, anchor="end", color=SUB)
    w0 = 712 * p0 / 100
    s7 += a.rect(44, y + 14, w0, 30, C["red"][1], C["red"][0], rx=6, sw=1.3)
    s7 += a.text(54, y + 34, f"스레드0 {p0:.1f}%", size=12, weight="700", color=C["red"][0])
    s7 += a.rect(44 + w0, y + 14, 712 - w0, 30, C["blue"][1], C["blue"][0], rx=6, sw=1.3)
    s7 += a.text(750, y + 34, f"스레드1 {100 - p0:.1f}%", size=12, anchor="end", weight="700", color=C["blue"][0])
a.add(s7, show=[7])
strip("new ReentrantLock(true)   // 공정: 오래 기다린 스레드부터 — 대신 느림", [7])
note(["락을 놓은 스레드가 곧바로 다시 잡으면(끼어들기) 기다리던 스레드는 계속 밀려요 — 기아",
      "공정 락은 격차를 줄였지만 전체 처리량이 92.7만 → 21.9만 번으로 4배 넘게 줄었어요",
      "기아의 다른 원인: 우선순위, 너무 긴 임계 영역, 읽기 락에 밀리는 쓰기 락(14장)"], [7], color="blue")

# ── ⑧ 정리 ──────────────────────────────────────────────────────────
sm = a.text(44, 134, "실측 (JDK 25, 2코어)", size=12, weight="700", color=MUTED)
rows = [("반대 방향 이체 (중첩 synchronized)", "5번 중 5번 데드락, 2~38 ms", "red"),
        ("id 순서로 잠그기, 각 1,000만 번 × 3", "데드락 0번", "green"),
        ("tryLock 곧바로 다시 / 무작위 백오프", "재시도 11~33 / 0.25번", "orange"),
        ("철학자 5명 — 모두 왼쪽 / 한 명만 오른쪽", "5 ms 데드락 / 없음", "orange"),
        ("1스레드 풀에서 하위 작업 get()", "영원히 WAITING — 탐지 안 됨", "red"),
        ("ThreadMXBean.findDeadlockedThreads()", "락 순환만 찾음", "gray")]
for k, (what, res, color) in enumerate(rows):
    y = 168 + k * 36
    sm += a.text(44, y, what, size=12.5, weight="700", color=TEXT)
    sm += a.text(756, y, res, size=12.5, anchor="end", weight="700", color=C[color][0] if color != "gray" else TEXT)
a.add(sm, show=[8])
strip("락 순서 정하기 · 락 안에서 남의 코드 부르지 않기 · tryLock(시간) · 풀 안에서 같은 풀 기다리지 않기", [8], size=11.4)
note(["데드락은 '언젠가' 생겨요 — 반대 방향 이체는 수천 번 만에 멈췄어요. 순서를 코드 구조로 강제하세요",
      "라이브락은 무작위 백오프로, 기아는 공정성(대신 처리량을 내줌)이나 임계 영역 줄이기로",
      "스레드 풀 데드락은 락 순환이 없어 탐지되지 않아요 — 덤프에서 get()·join() 대기를 찾으세요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-12_deadlock.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
