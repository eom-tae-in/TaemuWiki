"""01-08 컨텍스트 스위칭 — CPU 코어 하나가 스레드 A·B·C를 번갈아 실행"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
a = Anim(W, H, "코어 하나, 스레드 셋 — 컨텍스트 스위칭", "운영체제의 스케줄링",
         "CPU 코어 하나가 스레드 A, B, C를 번갈아 실행한다. 운영체제는 스레드에게 짧은 시간을 주고, 시간이 끝나면 "
         "현재 스레드의 레지스터와 실행 위치(PC)를 저장한 뒤 다음 스레드의 것을 꺼내 실행한다. 파일을 기다리는 스레드는 "
         "대기 상태가 되어 CPU를 쓰지 않는다. 빠르게 번갈아 실행되어 동시에 도는 것처럼 보인다.",
         scenes=[(3.5, "① 코어는 1개, 스레드는 3개 — 한 번에 하나만 실행할 수 있어요"),
                 (3.5, "② 운영체제가 A에게 아주 짧은 시간(타임 슬라이스)을 줘요"),
                 (4.0, "③ 시간이 끝나면 A의 작업 메모(PC·레지스터)를 저장하고 B의 것을 꺼내요"),
                 (3.5, "④ B가 파일을 기다리는 동안은 CPU를 쓰지 않아요(대기) → 바로 C로"),
                 (3.5, "⑤ A 차례가 다시 오면 저장해 둔 PC=17부터 이어서 실행해요"),
                 (4.0, "⑥ 몇 ms씩 번갈아 돌아서 동시에 도는 것처럼 보여요 (동시성)")])

TH = {"A": "blue", "B": "orange", "C": "purple"}

# ── 왼쪽 위: CPU 코어 ─────────────────────────────────────────
a.static(a.panel(24, 62, 236, 180, "CPU 코어 1개"))
CPU = {1: ("(비어 있음)", None, "-", "-"), 2: ("A", "A", "12", "5"), 3: ("B", "B", "40", "8"),
       4: ("C", "C", "90", "1"), 5: ("A", "A", "17", "7"), 6: ("B", "B", "43", "9")}
for s, (label, th, pc, r1) in CPU.items():
    col = C[TH[th]][0] if th else MUTED
    a.add(a.text(40, 112, "실행 중:", size=13, color=SUB) + a.text(104, 114, label, size=20 if th else 14,
                                                                  weight="700", color=col), show=[s])
    regs = a.box(40, 136, 92, 32, "yellow" if th else "gray", f"PC = {pc}", size=13, bold=True) + \
           a.box(144, 136, 92, 32, "yellow" if th else "gray", f"R1 = {r1}", size=13, bold=True)
    a.add(regs, show=[s])
a.static(a.text(40, 196, "PC: 다음에 실행할 명령의 위치", size=11, color=MUTED))
a.static(a.text(40, 214, "R1: 계산 중인 값(레지스터)", size=11, color=MUTED))

# ── 오른쪽 위: 시간표(간트) ───────────────────────────────────
a.static(a.panel(276, 62, 500, 180, "시간 →  (한 칸 = 몇 ms)"))
LANE_Y = {"A": 92, "B": 140, "C": 188}
for t, y in LANE_Y.items():
    a.static(a.text(296, y + 18, t, size=14, weight="700", color=C[TH[t]][0]))
    a.static(f'<line x1="314" y1="{y + 13}" x2="760" y2="{y + 13}" stroke="#E7E3DA" stroke-width="1.5"/>')
SEGS = [("A", 320, 410, 2), ("B", 420, 470, 3), ("C", 480, 580, 4), ("A", 590, 680, 5), ("B", 690, 756, 6)]
for t, x1, x2, s in SEGS:
    line, fill = C[TH[t]]
    y = LANE_Y[t]
    a.add(a.rect(x1, y, x2 - x1, 26, fill, line, rx=5, sw=1.5), show=list(range(s, 7)))
# 전환 표시
for x, s in ((415, 3), (475, 4), (585, 5), (685, 6)):
    a.add(f'<line x1="{x}" y1="84" x2="{x}" y2="226" stroke="{C["red"][0]}" stroke-width="1.6" stroke-dasharray="3 3"/>',
          show=list(range(s, 7)))
a.add(a.text(415, 238, "전환", size=10.5, color=C["red"][0], anchor="middle", weight="700"), show=[3])
# B의 대기 구간
a.add(a.rect(471, 143, 213, 20, "#FFFFFF", C["gray"][0], rx=3, sw=1.2, dash="4 3")
      + a.text(578, 157.3, "파일 기다리는 중", size=12, color=MUTED, anchor="middle"), show=[4, 5])

# ── 아래: 스레드 상태와 저장된 작업 메모 ──────────────────────
a.static(a.panel(24, 256, 752, 214, "스레드마다 운영체제가 보관하는 것"))
a.static(a.text(420, 276, "저장된 작업 메모(스레드가 CPU에서 내려올 때 저장)", size=11.5, color=MUTED, weight="700"))
ROW_Y = {"A": 292, "B": 346, "C": 400}
STATE = {
    1: {"A": "준비", "B": "준비", "C": "준비"},
    2: {"A": "실행", "B": "준비", "C": "준비"},
    3: {"A": "준비", "B": "실행", "C": "준비"},
    4: {"A": "준비", "B": "대기 (파일 I/O)", "C": "실행"},
    5: {"A": "실행", "B": "준비 (파일 도착)", "C": "준비"},
    6: {"A": "준비", "B": "실행", "C": "준비"},
}
SCOL = {"실행": "yellow", "준비": "gray", "대기": "red"}
MEMO = {
    1: {"A": "PC=12  R1=5", "B": "PC=40  R1=8", "C": "PC=90  R1=1"},
    2: {"A": "(CPU에서 실행 중)", "B": "PC=40  R1=8", "C": "PC=90  R1=1"},
    3: {"A": "PC=17  R1=7  ← 방금 저장", "B": "(CPU에서 실행 중)", "C": "PC=90  R1=1"},
    4: {"A": "PC=17  R1=7", "B": "PC=43  R1=9  ← 방금 저장", "C": "(CPU에서 실행 중)"},
    5: {"A": "(CPU로 꺼내 감 → PC=17부터)", "B": "PC=43  R1=9", "C": "PC=96  R1=3  ← 방금 저장"},
    6: {"A": "PC=23  R1=4", "B": "(CPU에서 실행 중)", "C": "PC=96  R1=3"},
}
for t, y in ROW_Y.items():
    a.static(a.text(44, y + 26, f"스레드 {t}", size=13.5, weight="700", color=C[TH[t]][0]))
    a.static(a.rect(420, y + 6, 340, 30, "#FFFFFF", "#D6D2C8", rx=6, sw=1.2))
for s in range(1, 7):
    for t, y in ROW_Y.items():
        st = STATE[s][t]
        col = SCOL[st.split()[0]]
        a.add(a.badge(130, y + 10, st, color=col, size=12), show=[s])
        memo = MEMO[s][t]
        hl = "방금 저장" in memo or "PC=17부터" in memo
        a.add(a.text(434, y + 26, memo, size=12.5, mono=not memo.startswith("("),
                     color=C["red"][0] if hl else (MUTED if memo.startswith("(") else TEXT),
                     weight="700" if hl else None), show=[s])
a.add(a.text(44, 458, "코어가 여러 개면 여러 스레드가 진짜로 같은 순간에 돌아요 (병렬성)", size=12, color=SUB, weight="700"),
      show=[6])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("01-08_context-switch.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")
