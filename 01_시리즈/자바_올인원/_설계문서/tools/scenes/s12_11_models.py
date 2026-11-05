"""12-11 I/O 모델 총정리 — 동기/비동기 × 블로킹/논블로킹 네 칸과, 같은 200 ms를 기다리는 다섯 가지 방법의 시간선"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "기다리는 다섯 가지 방법", "동기·비동기 × 블로킹·논블로킹",
         "I/O 모델은 두 질문으로 나눠요. 호출이 일이 끝날 때까지 돌아오지 않으면 블로킹, 바로 돌아오면 논블로킹이에요. "
         "끝났는지를 부른 쪽이 직접 확인하고 가져오면 동기, 끝났다는 통지를 받으면 비동기예요. "
         "200 ms 뒤에 도착하는 64바이트를 받는 실험에서 동기·블로킹 read는 한 번 불러 200 ms 동안 멈췄고, 논블로킹 폴링은 38만~40만 번 불러 CPU를 173~200 ms 썼어요. "
         "Selector는 select에서 한 번 기다린 뒤 직접 읽었고, 비동기 채널은 0.07 ms 만에 돌아온 뒤 다른 스레드가 완료 처리기를 불렀어요. "
         "비동기 API를 바로 get 하면 다시 200 ms 동안 멈춰요. 가상 스레드는 코드는 동기·블로킹이지만 기다리는 동안 캐리어 스레드를 풀어 줘요.",
         scenes=[(4.0, "① 두 질문: 호출이 기다리나? 끝났다는 걸 누가 확인하나?"),
                 (4.0, "② A 동기·블로킹 — 기다리는 동안 스레드가 멈춰요"),
                 (4.0, "③ B 동기·논블로킹 — 멈추진 않지만 계속 물어봐요(폴링)"),
                 (4.2, "④ C 멀티플렉싱 — 기다림은 select()에서 한꺼번에, 읽기는 직접"),
                 (4.4, "⑤ D 비동기 — 맡기고 다른 일, 끝나면 다른 스레드가 알려 줘요"),
                 (4.0, "⑥ D′ 비동기 API를 바로 get() — 결국 블로킹"),
                 (4.4, "⑦ 가상 스레드 — 코드는 A, 속은 C"),
                 (4.8, "⑧ 실측: 같은 200 ms, 다른 비용")])

GRID = list(range(1, 8))


def strip(code, show, size=12.2):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


# ── 왼쪽: 네 칸 ────────────────────────────────────────────────────────
X1, X2, CW = 72, 230, 152          # 칸의 x, 너비
Y1, Y2, CH = 140, 268, 120         # 칸의 y, 높이
grid = a.panel(24, 104, 362, 290)
grid += a.text(X1 + CW / 2, 128, "블로킹", size=12.5, anchor="middle", weight="700", color=SUB)
grid += a.text(X2 + CW / 2, 128, "논블로킹", size=12.5, anchor="middle", weight="700", color=SUB)
grid += a.text(48, Y1 + CH / 2, "동기", size=12.5, anchor="middle", weight="700", color=SUB, extra=f' transform="rotate(-90 48 {Y1 + CH / 2})"')
grid += a.text(48, Y2 + CH / 2, "비동기", size=12.5, anchor="middle", weight="700", color=SUB, extra=f' transform="rotate(-90 48 {Y2 + CH / 2})"')
a.add(grid, show=GRID)

CELLS = {  # 이름: (x, y, 제목, 예시1, 예시2)
    "A": (X1, Y1, "A 동기·블로킹", "in.read(buf)", "블로킹 채널 read"),
    "B": (X2, Y1, "B 동기·논블로킹", "ch.read(buf) → 0", "될 때까지 다시"),
    "D": (X2, Y2, "D 비동기·논블로킹", "read(buf, handler)", "끝나면 통지"),
    "D2": (X1, Y2, "D′ 비동기·블로킹", "read(buf).get()", "맡기고 바로 기다림"),
}
ACTIVE = {"A": [2, 7], "B": [3, 4], "D": [5], "D2": [6]}
COLORS = {"A": "blue", "B": "red", "D": "green", "D2": "gray"}
for k, (x, y, title, ex1, ex2) in CELLS.items():
    def cell(line, fill, tc):
        return (a.rect(x, y, CW, CH, fill, line, rx=8, sw=1.4)
                + a.text(x + 10, y + 24, title, size=12, weight="700", color=tc)
                + a.text(x + 10, y + 46, ex1, size=11, mono=True, color=TEXT)
                + a.text(x + 10, y + 66, ex2, size=11, color=SUB))
    act = ACTIVE[k]
    a.add(cell("#D6D2C8", "#FFFFFF", TEXT), show=[s for s in GRID if s not in act])
    line, fill = C[COLORS[k]]
    a.add(cell(line, fill, line) + a.rect(x - 3, y - 3, CW + 6, CH + 6, "none", C["yellow"][0], rx=10, sw=2.6), show=act)

# C: 경계에 걸친 알약 — 기다림은 블로킹(select), 읽기는 논블로킹·동기
pill_y = Y1 + CH - 30
for show, line, fill in ((list(set(GRID) - {4, 7}), C["purple"][0], "#FFFFFF"), ([4, 7], C["purple"][0], C["purple"][1])):
    out = a.rect(X1 + 52, pill_y, 208, 26, fill, line, rx=13, sw=1.6 if fill != "#FFFFFF" else 1.2)
    out += a.text(X1 + 156, pill_y + 17.5, "C 멀티플렉싱 · select()+read", size=11.2, anchor="middle", weight="700", color=line)
    if 4 in show:
        out += a.rect(X1 + 49, pill_y - 3, 214, 32, "none", C["yellow"][0], rx=16, sw=2.6)
    a.add(out, show=show)

# ── 오른쪽: 시간선 ─────────────────────────────────────────────────────
T0, T1 = 420, 752
ARR = T0 + 200 / 240 * (T1 - T0)   # 200 ms 지점
L1, L2 = 182, 262                  # 레인 y

a.add(a.panel(400, 104, 376, 290, "시간선 — 200 ms 뒤에 64바이트 도착"), show=list(range(2, 8)))
axis = f'<line x1="{T0}" y1="300" x2="{T1}" y2="300" stroke="#C9C4B8" stroke-width="1.2"/>'
axis += a.text(T0, 316, "0", size=10.5, color=MUTED, anchor="middle") + a.text(ARR, 316, "200 ms", size=10.5, color=MUTED, anchor="middle")
axis += f'<line x1="{ARR}" y1="146" x2="{ARR}" y2="300" stroke="{C["yellow"][0]}" stroke-width="1.6" stroke-dasharray="4 3"/>'
axis += a.text(ARR, 142, "▼ 도착", size=11, anchor="middle", color=C["yellow"][0], weight="700")
a.add(axis, show=list(range(2, 8)))


def lane(y, label, show):
    a.add(a.text(T0, y - 8, label, size=11, color=SUB, weight="700")
          + f'<line x1="{T0}" y1="{y + 13}" x2="{T1}" y2="{y + 13}" stroke="#E7E3DA" stroke-width="1" stroke-dasharray="2 3"/>', show=show)


def bar(x1, x2, y, color, label="", show=(), tcolor=None, size=10.8):
    line, fill = C[color]
    out = a.rect(x1, y, x2 - x1, 26, fill, line, rx=5, sw=1.3)
    if label:
        out += a.text((x1 + x2) / 2, y + 17.5, label, size=size, anchor="middle", color=tcolor or TEXT, weight="700")
    a.add(out, show=list(show))


def metric(lines, show, color):
    line, fill = C[color]
    out = a.rect(414, 326, 350, 58, fill, line, rx=8, sw=1.2)
    for k, s in enumerate(lines):
        out += a.text(426, 346 + k * 22, s, size=11.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


DONE = ARR + 2, ARR + 52
# A
lane(L1, "부른 스레드 (main)", [2])
bar(T0, ARR, L1, "gray", "read() — 잠듦", [2], tcolor=SUB)
bar(*DONE, L1, "green", "처리", [2])
metric(["부른 횟수 1 · 가장 긴 호출 200.7 ms", "부른 스레드 CPU 0.4 ms · 받은 스레드 main"], [2], "blue")
# B — 폴링 눈금
lane(L1, "부른 스레드 (main)", [3])
ticks = "".join(f'<line x1="{x}" y1="{L1 + 3}" x2="{x}" y2="{L1 + 23}" stroke="{C["red"][0]}" stroke-width="1.4"/>' for x in range(T0 + 2, int(ARR) - 2, 6))
a.add(ticks + a.text((T0 + ARR) / 2, L1 + 44, "read() = 0 × 약 38만~40만 번", size=11, anchor="middle", color=C["red"][0], weight="700"), show=[3])
bar(*DONE, L1, "green", "처리", [3])
metric(["부른 횟수 381,976~399,441 · 한 번은 μs 단위", "부른 스레드 CPU 173~200 ms — 코어 하나를 다 씀"], [3], "red")
# C
lane(L1, "부른 스레드 (main)", [4])
bar(T0, ARR, L1, "purple", "select() — 잠듦 (채널 여러 개를 한꺼번에)", [4], tcolor=C["purple"][0], size=10.5)
bar(*DONE, L1, "green", "read()", [4])
metric(["부른 횟수 2 (select 1 + read 1) · select 200.7 ms", "부른 스레드 CPU 0.3 ms · 받은 스레드 main"], [4], "purple")
# D
lane(L1, "부른 스레드 (main)", [5])
lane(L2, "JDK 풀 스레드 (InnocuousThread)", [5])
bar(T0, T0 + 26, L1, "yellow", "", [5])
a.add(a.text(T0 + 2, L1 + 44, "read() 접수 0.07 ms", size=10.5, color=C["yellow"][0], weight="700"), show=[5])
bar(T0 + 30, T1, L1, "green", "다른 일 178~181번 (1 ms씩)", [5])
bar(*DONE, L2, "green", "처리기", [5])
a.add(a.text(T1, L2 - 8, "completed(n) 호출", size=10.5, anchor="end", color=C["green"][0], weight="700"), show=[5])
a.add(a.path_arrow(f"M {ARR + 26} {L2} C {ARR + 26} {L2 - 20}, {ARR + 26} {L1 + 40}, {ARR + 26} {L1 + 28}", "green", sw=1.6, dash="4 3"), show=[5])
metric(["부른 횟수 1 · 가장 긴 호출 0.07 ms", "처리기는 풀 스레드에서 · 부른 스레드는 그동안 자유"], [5], "green")
# D'
lane(L1, "부른 스레드 (main)", [6])
bar(T0, T0 + 26, L1, "yellow", "", [6])
bar(T0 + 30, ARR, L1, "gray", "future.get() — 잠듦", [6], tcolor=SUB)
bar(*DONE, L1, "green", "처리", [6])
metric(["부른 횟수 2 · read() 0.03 ms + get() 200.8 ms", "부른 스레드 CPU 0.3 ms — A와 똑같아졌어요"], [6], "gray")
# 가상 스레드
lane(L1, "가상 스레드 — 코드는 평범한 read()", [7])
lane(L2, "캐리어 스레드 (1개)", [7])
bar(T0, ARR, L1, "blue", "read() — 파킹(캐리어에서 내려옴)", [7], tcolor=C["blue"][0], size=10.5)
bar(*DONE, L1, "green", "처리", [7])
bar(T0 + 4, ARR - 2, L2, "green", "다른 가상 스레드 실행 — 1 ms 일 152~164번", [7], size=10.5)
metric(["JDK가 소켓을 epoll(poller)에 올리고 깨워 줘요", "플랫폼 스레드 수 10 → 10"], [7], "blue")

# ① 정의
a.add(a.panel(400, 104, 376, 290, "두 질문")
      + a.text(420, 156, "① 호출이 일이 끝날 때까지 돌아오지 않나?", size=12.5, weight="700")
      + a.text(436, 180, "예 → 블로킹 · 아니요(바로 돌아옴) → 논블로킹", size=12, color=SUB)
      + a.text(420, 228, "② 끝났다는 걸 누가 확인하고 가져오나?", size=12.5, weight="700")
      + a.text(436, 252, "부른 쪽이 직접 → 동기", size=12, color=SUB)
      + a.text(436, 274, "통지(콜백·Future 완료)를 받음 → 비동기", size=12, color=SUB)
      + a.text(420, 326, "두 축은 서로 달라요. 블로킹 ≠ 동기,", size=12, color=TEXT)
      + a.text(420, 348, "논블로킹 ≠ 비동기", size=12, color=TEXT), show=[1])

# ── 코드 띠와 해설 ─────────────────────────────────────────────────────
strip("int n = channel.read(buf);   // 블로킹? 논블로킹? 동기? 비동기?", [1])
note(["같은 '읽기'도 기다리는 방식이 다섯 가지예요 — 두 축으로 나눠 봐요",
      "가로: 호출이 기다리나(블로킹) 바로 돌아오나(논블로킹) — 호출 하나의 성질",
      "세로: 완료를 내가 확인하나(동기) 통지받나(비동기) — 결과를 누가 챙기나"], [1])
strip("int n = in.read(buf);          // 데이터가 올 때까지 이 줄에서 멈춤", [2])
note(["A 동기·블로킹: 가장 단순하고, 기다리는 동안 CPU를 거의 안 써요(0.4 ms)",
      "대신 그 스레드는 200 ms 동안 아무것도 못 해요 — 연결마다 스레드가 필요한 이유",
      "java.io 스트림 전부, FileChannel, 블로킹 모드의 SocketChannel이 여기예요"], [2], color="blue")
strip("while ((n = ch.read(buf)) == 0) { /* 다시 */ }   // configureBlocking(false)", [3])
note(["B 동기·논블로킹: read()는 바로 돌아오지만(0) 언제 올지 몰라 계속 물어봐요",
      "실측: 200 ms에 38만~40만 번 호출, CPU 173~200 ms — 기다림을 CPU로 바꾼 셈",
      "폴링은 사이사이 다른 일을 할 수 있지만, 채널이 많아지면 '누구에게 물을지'가 문제예요"], [3], color="red")
strip("selector.select();   ch.read(buf);   // 기다림은 select에서, 읽기는 직접", [4])
note(["C 멀티플렉싱: 기다림은 select()에서 블로킹, 읽기는 준비된 채널만 논블로킹으로",
      "CPU 0.3 ms — A처럼 쉬면서도, 스레드 하나가 채널 수천 개를 한꺼번에 기다려요",
      "분류는 자료마다 달라요: '비동기·블로킹'(IBM 문서) / 동기(POSIX·Stevens 기준)"], [4], color="purple")
strip("ch.read(buf, null, handler);   // 바로 돌아옴 → 끝나면 handler.completed(n)", [5])
note(["D 비동기·논블로킹: 읽기를 맡기고 바로 돌아와(0.07 ms) 그동안 다른 일을 해요",
      "완료는 JDK의 풀 스레드가 처리기(completed)를 불러 알려 줘요 — 받는 스레드가 달라요",
      "AsynchronousSocketChannel·AsynchronousFileChannel(자바 7, NIO.2)"], [5], color="green")
strip("Future<Integer> f = ch.read(buf);   int n = f.get();   // 맡기자마자 기다림", [6])
note(["D′ 비동기 API를 부르고 곧바로 get(): 결과를 기다리느라 다시 200 ms 멈춰요",
      "비동기의 이득(그동안 다른 일)을 버린 셈 — 숫자가 A와 똑같아요",
      "CompletableFuture.join()·get()을 요청 처리 스레드에서 바로 부르는 코드가 흔한 예예요"], [6])
strip("Thread.ofVirtual().start(() -> { int n = in.read(buf); ... });   // 코드는 A 그대로", [7], size=11.6)
note(["가상 스레드: 코드는 A(동기·블로킹)인데, 기다리는 동안 캐리어 스레드를 놓아줘요",
      "캐리어 1개 JVM에서 read가 200 ms 기다리는 사이 다른 가상 스레드가 152~164번 일했어요",
      "JDK가 안에서 C(epoll)를 대신 해 줘요 — 쓰는 사람은 A, 비용은 C에 가까움(14-15)"], [7], color="blue")

# ⑧ 실측 표
tab = a.panel(24, 104, 752, 290)
heads = [(44, "방식"), (250, "부른 횟수"), (380, "가장 긴 호출"), (520, "부른 스레드 CPU"), (660, "결과를 받은 스레드")]
for x, h in heads:
    tab += a.text(x, 134, h, size=12, weight="700", color=MUTED)
rows = [("A 동기·블로킹 read", "blue", "1", "200.7 ms", "0.4 ms", "main"),
        ("B 논블로킹 폴링", "red", "38만~40만", "μs (밀릴 때 4 ms)", "173~200 ms", "main"),
        ("C select() + read", "purple", "2", "200.7 ms", "0.3 ms", "main"),
        ("D 비동기 + 처리기", "green", "1", "0.07 ms", "다른 일 하며", "JDK 풀 스레드"),
        ("D′ 비동기 + get()", "gray", "2", "200.8 ms", "0.3 ms", "main"),
        ("가상 스레드 + read", "blue", "1", "200 ms (파킹)", "—", "같은 가상 스레드")]
for k, (name, color, calls, longest, cpu, who) in enumerate(rows):
    y = 166 + k * 36
    tab += a.rect(36, y - 17, 6, 22, C[color][0], None, rx=2)
    tab += a.text(50, y, name, size=12.5, weight="700")
    tab += a.text(250, y, calls, size=12, mono=True, weight="700" if color == "red" else None, color=C["red"][0] if color == "red" else TEXT)
    tab += a.text(380, y, longest, size=12, mono=True)
    tab += a.text(520, y, cpu, size=12, mono=True, weight="700" if color == "red" else None, color=C["red"][0] if color == "red" else TEXT)
    tab += a.text(660, y, who, size=12, color=SUB)
a.add(tab, show=[8])
strip("정리 — 기다림을 어디에 맡기나: 스레드(A) · CPU(B) · 커널(C) · JDK 풀(D)", [8])
note(["도착 → 받기까지는 다섯 방식 모두 0.3~0.7 ms로 비슷했어요 — 차이는 '기다리는 비용'",
      "리눅스의 자바 비동기 채널은 속이 C: 소켓은 epoll + 풀 스레드, 파일은 풀 스레드의 pread",
      "요즘 서버 코드의 기본값: 가상 스레드 + 블로킹(A의 코드, C의 비용)"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-11_models.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
