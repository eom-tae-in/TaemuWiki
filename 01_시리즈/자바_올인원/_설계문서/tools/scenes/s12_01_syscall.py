"""12-01 I/O의 기초 — in.read(buf) 한 줄이 사용자 공간 → 시스템 콜 → 커널 페이지 캐시 → 디스크를 오가는 모습"""
import sys, pathlib, math
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "read() 한 번에 일어나는 일", "사용자 공간 · 시스템 콜 · 페이지 캐시 · 디스크",
         "자바의 in.read(buf) 한 줄이 실제로 하는 일이에요. 자바 코드는 디스크를 직접 만질 수 없어서, JNI 네이티브 코드가 read 시스템 콜로 커널에 부탁해요. "
         "커널은 파일 내용이 RAM의 페이지 캐시에 있는지 보고, 없으면 디스크에서 가져오는 동안 스레드를 재워요. 그다음 페이지 캐시에서 C 버퍼로, "
         "C 버퍼에서 자바 byte 배열로 두 번 복사해요. 같은 곳을 다시 읽으면 디스크 없이 복사만 해서 20배 넘게 빨라요. 쓰기는 반대로 페이지 캐시에 "
         "더러운 페이지로 남기고 바로 돌아오며, 디스크까지 보내려면 sync가 필요해요. 시스템 콜 한 번이 수백 나노초라서 1바이트씩 읽으면 아주 느려요.",
         scenes=[(3.2, "① in.read(buf) — 자바 한 줄 뒤에 세 층이 있어요"),
                 (3.4, "② 시스템 콜: 경계를 넘어 커널에 부탁 — read(fd 4, 버퍼, 8192)"),
                 (3.6, "③ 페이지 캐시에 없음(miss) → 디스크에 요청, 스레드는 기다려요"),
                 (3.2, "④ 복사 ①: 커널이 페이지 캐시 → C 버퍼"),
                 (3.6, "⑤ 복사 ②: JNI가 C 버퍼 → 자바 byte[] 후 n = 8192를 돌려줘요"),
                 (3.4, "⑥ 다시 읽으면 캐시 적중(hit) — 디스크 없이 복사만"),
                 (3.8, "⑦ 쓰기는 반대로: 페이지 캐시에 '더러운 페이지'로 두고 바로 돌아와요"),
                 (3.6, "⑧ 시스템 콜은 공짜가 아니에요: 1바이트씩 vs 8 KiB씩"),
                 (4.2, "⑨ I/O 비용 = 시스템 콜 횟수 + 복사 + 장치 기다리기")])

LAYER = list(range(1, 8))


def strip(code, size=13, show=None):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 36, fill, line, rx=8, sw=1.4) + a.text(38, 79, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=440):
    line, fill = C[color]
    out = a.rect(24, y, 752, 58, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 24 + k * 22, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def cells(x0, y, n, w, h, color, dash=None, gap=4, labels=None):
    line, fill = C[color]
    out = ""
    for i in range(n):
        out += a.rect(x0 + i * (w + gap), y, w, h, fill, line, rx=4, sw=1.1, dash=dash)
        if labels:
            out += a.text(x0 + i * (w + gap) + w / 2, y + h / 2 + 4, labels[i], size=10.5, anchor="middle", mono=True, color=SUB)
    return out


# ── 층 그리기(①~⑦) ─────────────────────────────────────────────────
UY, KY, DY = 104, 240, 364          # 사용자 공간·커널·장치 판의 위쪽
a.add(a.panel(24, UY, 752, 110, "사용자 공간 — JVM 프로세스"), show=LAYER)
a.add(a.panel(24, KY, 752, 110, "커널 공간 — 운영체제"), show=LAYER)
a.add(a.panel(24, DY, 752, 66, "장치"), show=LAYER)
BY = 227                              # 시스템 콜 경계
a.add(f'<line x1="24" y1="{BY}" x2="776" y2="{BY}" stroke="{C["yellow"][0]}" stroke-width="1.6" stroke-dasharray="6 4"/>'
      + a.rect(560, BY - 10, 210, 20, "#FFFFFF", None, rx=4)
      + a.text(665, BY + 4, "시스템 콜 경계 (모드 전환)", size=11.5, anchor="middle", color=C["yellow"][0], weight="700"), show=LAYER)

# 사용자 공간: 스레드 · 자바 힙 · C 버퍼
TX, HX, CX, BOXY = 44, 236, 520, 132
a.add(a.rect(TX, BOXY, 168, 70, C["blue"][1], C["blue"][0], rx=8)
      + a.text(TX + 84, BOXY + 26, "자바 스레드", size=12.5, anchor="middle", weight="700")
      + a.text(TX + 84, BOXY + 50, "in.read(buf)", size=12.5, anchor="middle", mono=True), show=LAYER)
a.add(a.rect(HX, BOXY, 262, 70, C["orange"][1], C["orange"][0], rx=8)
      + a.text(HX + 14, BOXY + 20, "자바 힙 — byte[] buf (8 KiB)", size=12, weight="700"), show=LAYER)
a.add(a.rect(CX, BOXY, 236, 70, C["purple"][1], C["purple"][0], rx=8)
      + a.text(CX + 14, BOXY + 20, "C 버퍼 — 네이티브 스택 8 KiB", size=12, weight="700"), show=LAYER)
CELLW, CELLH = 23, 28
HCX, CCX, CELLY = HX + 14, CX + 14, BOXY + 30
a.add(cells(HCX, CELLY, 8, CELLW, CELLH, "gray", dash="3 2"), show=LAYER)
a.add(cells(CCX, CELLY, 8, CELLW, CELLH, "gray", dash="3 2"), show=LAYER)

# 커널: fd 표 · 페이지 캐시
FY = KY + 28
a.add(a.rect(TX, FY, 168, 70, C["gray"][1], C["gray"][0], rx=8)
      + a.text(TX + 84, FY + 26, "fd 표", size=12.5, anchor="middle", weight="700")
      + a.text(TX + 84, FY + 50, "4 → data.bin", size=12.5, anchor="middle", mono=True), show=LAYER)
PX = HX
a.add(a.rect(PX, FY, 520, 70, "#FFFFFF", C["gray"][0], rx=8)
      + a.text(PX + 14, FY + 20, "페이지 캐시 (RAM) — 파일 내용을 4 KiB 페이지로 보관", size=12, weight="700"), show=LAYER)
PCX, PCY, PW = PX + 14, FY + 30, 58
a.add(cells(PCX, PCY, 8, PW, CELLH, "gray", dash="3 2"), show=[1, 2])
# 디스크
a.add(a.rect(PX, DY + 14, 520, 42, C["gray"][1], C["gray"][0], rx=8)
      + a.text(PX + 14, DY + 40, "디스크(SSD)", size=12, weight="700"), show=LAYER)
a.add(cells(PX + 110, DY + 22, 8, 46, 26, "gray", labels=[f"블록{k}" for k in range(8)]), show=LAYER)

# ── ① ─────────────────────────────────────────────────────────────
strip("byte[] buf = new byte[8192];   int n = in.read(buf);", show=[1])
note(["자바 코드(사용자 공간)는 디스크도, 커널 메모리도 직접 만질 수 없어요", "읽기·쓰기는 모두 커널에 부탁하는 일, 시스템 콜이에요. 파일은 fd(번호)로 가리켜요."], show=[1])

# ── ② 시스템 콜 ──────────────────────────────────────────────────────
strip("FileInputStream.readBytes (JNI) → libc read(4, C버퍼, 8192) → 커널", size=12.5, show=[2])
a.add(a.arrow(TX + 84, BOXY + 72, TX + 84, FY - 4, "blue", sw=2.2)
      + a.rect(TX + 92, BY - 30, 132, 20, "#FFFFFF", None, rx=4)
      + a.text(TX + 96, BY - 15, "read(4, …, 8192)", size=11.5, mono=True, color=C["blue"][0], weight="700"), show=[2])
note(["CPU가 사용자 모드 → 커널 모드로 바뀌고, 커널이 fd 4로 어느 파일인지 찾아요", "이 왕복만으로 수백 ns가 들어요. 커널 안에서 기다리는 동안에도 자바는 스레드를 RUNNABLE이라고 보여 줘요."], show=[2])

# ── ③ miss → 디스크 ──────────────────────────────────────────────────
strip("페이지 캐시에 data.bin의 그 페이지가 없음 → 디스크 요청 → 스레드는 잠듦", size=12.5, show=[3])
a.add(cells(PCX, PCY, 2, PW, CELLH, "red") + a.text(PCX + 2 * (PW + 4) + 8, PCY + 19, "← 디스크에서 막 채운 페이지", size=11.5, color=C["red"][0], weight="700"), show=[3])
a.add(a.arrow(PX + 160, DY + 20, PX + 160, PCY + CELLH + 4, "red", sw=2.2, dash="5 3")
      + a.text(PX + 170, DY + 8, "DMA", size=11.5, color=C["red"][0], weight="700"), show=[3])
a.add(a.rect(TX, BOXY, 168, 70, C["red"][1], C["red"][0], rx=8)
      + a.text(TX + 84, BOXY + 26, "in.read(buf)", size=12.5, anchor="middle", mono=True)
      + a.text(TX + 84, BOXY + 50, "⏳ 기다리는 중", size=12.5, anchor="middle", color=C["red"][0], weight="700"), show=[3])
note(["차가운(캐시에 없는) 무작위 4 KiB 읽기: 한 번에 31~48 μs (실습 ③)", "디스크 컨트롤러가 RAM으로 직접 옮겨요(DMA). 이 컴퓨터의 가상 디스크 기준이고, 실제 HDD라면 수 ms예요."], show=[3], color="red")

# 페이지 캐시가 채워진 상태(④~⑥)
a.add(cells(PCX, PCY, 2, PW, CELLH, "green") + cells(PCX + 2 * (PW + 4), PCY, 6, PW, CELLH, "gray", dash="3 2"), show=[4, 5, 6])

# ── ④ 복사 ① ─────────────────────────────────────────────────────────
strip("copy_to_user: 페이지 캐시 → C 버퍼 (8 KiB = 페이지 2장)", size=12.5, show=[4])
a.add(a.path_arrow(f"M {PCX + PW} {PCY - 2} C {PCX + PW + 40} {BY + 10}, {CCX + 60} {BY - 10}, {CCX + 100} {CELLY + CELLH + 4}", "purple", sw=2.2), show=[4, 6])
a.add(cells(CCX, CELLY, 8, CELLW, CELLH, "purple"), show=[4, 5, 6])
note(["복사 ① — 커널이 자기 메모리(페이지 캐시)에서 프로세스 메모리(C 버퍼)로 옮겨요", "커널은 자기 페이지를 프로세스에게 그냥 넘기지 않아요. 보호 때문에 복사해서 줘요."], show=[4])

# ── ⑤ 복사 ② ─────────────────────────────────────────────────────────
strip("SetByteArrayRegion: C 버퍼 → 자바 byte[] buf   →   return n = 8192", size=12.5, show=[5])
a.add(a.arrow(CX - 2, CELLY + 14, HX + 262 + 2 - 4, CELLY + 14, "orange", sw=2.2), show=[5, 6])
a.add(cells(HCX, CELLY, 8, CELLW, CELLH, "orange"), show=[5, 6, 7])
note(["복사 ② — GC가 힙의 배열을 옮길 수 있어서, 커널에 힙 주소를 직접 주지 않고 C 버퍼를 거쳐요", "8 KiB까지는 스택 버퍼, 그보다 크게 읽으면 매번 malloc해요(JDK 25 io_util.c). NIO 다이렉트 버퍼는 이 복사를 줄여요."], show=[5], color="yellow")

# ── ⑥ hit ─────────────────────────────────────────────────────────────
strip("같은 곳을 다시 읽기 → 페이지 캐시 적중(hit) → 디스크는 쉼", size=12.5, show=[6])
a.add(a.rect(PX + 1, DY + 15, 518, 40, "#FBFAF7", None, rx=8) + a.text(PX + 260, DY + 40, "디스크는 쉬어요", size=12.5, anchor="middle", color=MUTED, weight="700"), show=[6])
a.add(a.badge(PCX + 2 * (PW + 4) + 8, PCY + 3, "hit", "green", size=11), show=[6])
note(["따뜻한 무작위 4 KiB 읽기: 한 번에 1.5~1.9 μs — 차가울 때보다 20~29배 빨라요", "256 MiB 순서대로 읽기도 116~119 ms → 44~52 ms. 같은 파일을 두 번째로 읽을 때 빠른 이유예요."], show=[6], color="green")

# ── ⑦ 쓰기 ─────────────────────────────────────────────────────────────
strip("out.write(buf) → write(5, …) → 페이지 캐시에 복사하고 바로 return", size=12.5, show=[7])
a.add(a.rect(TX, BOXY, 168, 70, C["blue"][1], C["blue"][0], rx=8)
      + a.text(TX + 84, BOXY + 26, "자바 스레드", size=12.5, anchor="middle", weight="700")
      + a.text(TX + 84, BOXY + 50, "out.write(buf)", size=12.5, anchor="middle", mono=True), show=[7])
a.add(cells(CCX, CELLY, 8, CELLW, CELLH, "purple"), show=[7])
a.add(cells(PCX, PCY, 2, PW, CELLH, "red", labels=["dirty", "dirty"]) + cells(PCX + 2 * (PW + 4), PCY, 6, PW, CELLH, "gray", dash="3 2"), show=[7])
a.add(a.arrow(HX + 264, CELLY + 14, CX - 4, CELLY + 14, "orange", sw=2.0)
      + a.path_arrow(f"M {CCX + 100} {CELLY + CELLH + 2} C {CCX + 60} {BY - 10}, {PCX + PW + 40} {BY + 10}, {PCX + PW} {PCY - 4}", "red", sw=2.0)
      + a.path_arrow(f"M {PX + 160} {PCY + CELLH + 2} L {PX + 160} {DY + 20}", "gray", sw=1.8, dash="5 3")
      + a.rect(PX + 168, DY + 1, 292, 18, "#FFFFFF", None, rx=4)
      + a.text(PX + 172, DY + 14, "sync() 또는 나중에 커널이 알아서 내려보냄", size=11, color=SUB, weight="700"), show=[7])
note(["128 MiB write는 56~71 ms 만에 돌아오고 Dirty가 0 → 128 MiB로 늘었어요 (실습 ④)", "sync()를 부르자 100~155 ms 걸려 디스크까지 갔고 Dirty는 0으로. flush()는 내 버퍼 → 커널까지일 뿐이에요."], show=[7], color="red")

# ── ⑧ 시스템 콜 횟수 ──────────────────────────────────────────────────
strip("1 MiB 파일을 읽을 때 그 파일에 대한 read 시스템 콜 수 (strace)", size=12.5, show=[8])
rows = [("in.read() 1바이트씩", 1048577, "1,048,577번", "4 MiB에 1.7~1.8초", "red"),
        ("BufferedInputStream.read()", 129, "129번", "4 MiB에 0.11~0.12초", "yellow"),
        ("in.read(byte[8192])", 129, "129번", "4 MiB에 3~4 ms", "green"),
        ("in.readAllBytes()", 2, "2번", "크기를 알고 한 번에", "green")]
chart = a.panel(24, 104, 752, 326)
x0, xmax = 260, 400
for k, (name, n, label, t, col) in enumerate(rows):
    y = 140 + k * 66
    w = max(6, xmax * math.log10(n) / math.log10(1048577))
    line, fill = C[col]
    chart += a.text(44, y + 20, name, size=12.5, mono=True, weight="700")
    chart += a.rect(x0, y + 4, w, 24, fill, line, rx=5, sw=1.3)
    chart += a.text(x0 + w + 10, y + 21, label, size=12.5, weight="700", color=line)
    chart += a.text(44, y + 42, t, size=11.5, color=SUB)
chart += a.text(x0, 410, "막대 길이는 로그 눈금 · 시간은 4 MiB를 읽은 실습 ②", size=11, color=MUTED)
a.add(chart, show=[8])
note(["1바이트씩 읽으면 바이트마다 경계를 넘어요 — 바이트당 약 400 ns", "버퍼(8 KiB)로 한 번에 크게 가져오면 같은 일을 129번에 끝내요. 12-02·12-04의 Buffered 계열이 이 일을 해요."], show=[8], color="yellow")

# ── ⑨ 정리 ─────────────────────────────────────────────────────────────
strip("정리 — 자바 I/O는 결국 커널에 부탁하는 일이에요", show=[9])
summ = a.panel(24, 104, 752, 394)
pts = [("blue", "시스템 콜", "자바 → JNI → libc → 커널. 한 번이 수백 ns — 횟수를 줄여요(버퍼, 큰 덩어리)"),
       ("purple", "복사", "페이지 캐시 → C 버퍼 → 자바 byte[]: 두 번. 다이렉트 버퍼·mmap·transferTo가 줄여요(12-08·12-09)"),
       ("red", "장치 기다리기", "캐시에 없으면 디스크를 기다려요(차가움 20~29배 느림). 스레드는 막혀도 RUNNABLE"),
       ("green", "페이지 캐시", "읽기는 캐시가 받아 주고, 쓰기는 캐시에 맡기고 돌아와요 — 디스크까지는 sync"),
       ("yellow", "블로킹", "데이터가 올 때까지 스레드가 멈춰요. 많이 겹치려면 논블로킹·가상 스레드(12-10·12-11)")]
for k, (col, head, body) in enumerate(pts):
    y = 132 + k * 70
    line, fill = C[col]
    summ += a.rect(44, y, 712, 54, fill, line, rx=8, sw=1.2)
    summ += a.text(60, y + 22, head, size=13, weight="700", color=line)
    summ += a.text(60, y + 42, body, size=12, color=TEXT)
a.add(summ, show=[9])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-01_syscall.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
