"""14-15 가상 스레드 — 운반 스레드 위에 올라탔다 내렸다"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "기다리는 동안 자리를 비켜 주는 스레드", "Virtual Threads (JDK 21+)",
         "플랫폼 스레드는 운영체제 스레드와 1대 1이라, 외부 응답을 기다리는 동안에도 운영체제 스레드와 그 스택 메모리를 붙잡고 있어요. "
         "가상 스레드는 JVM이 관리하는 가벼운 스레드로, 몇 개 안 되는 운반 스레드(carrier) 위에 올라타(mount) 실행돼요. "
         "기다리는 연산을 만나면 자기 스택 프레임을 힙으로 옮기고 내려와(unmount) 운반 스레드를 다른 가상 스레드에게 넘겨줘요. "
         "기다림이 끝나면 아무 운반 스레드에나 다시 올라타 이어서 실행해요. 그래서 기다리는 일이 많은 서버에서는 스레드를 수백만 개 만들어도 되지만, 계산만 하는 일은 빨라지지 않아요.",
         scenes=[(4.4, "① 플랫폼 스레드: 운영체제 스레드와 1:1 — 기다리는 동안에도 통째로 붙잡아요"),
                 (4.0, "② 가상 스레드: 많은 가상 스레드, 적은 운반 스레드(코어 수만큼)"),
                 (3.8, "③ 마운트: 운반 스레드 위에서 평범하게 실행"),
                 (4.6, "④ 기다리는 연산 → 스택을 힙으로 옮기고 내려와 자리를 비켜요(언마운트)"),
                 (4.2, "⑤ 비켜 준 자리에 다른 가상 스레드가 올라타요"),
                 (4.4, "⑥ 기다림이 끝나면 아무 운반 스레드에나 다시 올라타 이어서"),
                 (4.6, "⑦ 실측: 기다리는 일은 약 24배, 계산만 하는 일은 그대로"),
                 (4.8, "⑧ 가상 스레드를 쓸 때의 규칙")])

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


def vt(x, y, name, color, show, w=56, pos=None):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 28, fill, line, rx=14, sw=1.5) + a.text(x + w / 2, y + 18.5, name, size=11, anchor="middle", weight="700", color=line), show=show, pos=pos)


def carrier(x, y, name, show, w=150):
    line, fill = C["gray"]
    a.add(a.rect(x - 14, y, w + 28, 70, "#FFFFFF", line, rx=10, sw=1.8) + a.text(x + w / 2, y + 62, name, size=12, anchor="middle", color=MUTED, mono=True), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 플랫폼 스레드 ──────────────────────────────────────────────────
for k in range(4):
    x = 48 + k * 180
    col = "blue" if k < 3 else "red"
    line, fill = C[col]
    a.add(a.rect(x, 130, 160, 34, fill, line, rx=8, sw=1.4) + a.text(x + 80, 152, f"자바 스레드 {k + 1}", size=11.5, anchor="middle", weight="700", color=line)
          + a.arrow(x + 80, 166, x + 80, 186, "gray", sw=1.4)
          + a.rect(x, 190, 160, 34, C["gray"][1], C["gray"][0], rx=8, sw=1.4) + a.text(x + 80, 212, f"OS 스레드 {k + 1}", size=11.5, anchor="middle", weight="700", color=MUTED)
          + a.rect(x, 230, 160, 26, "#FFFFFF", C["orange"][0], rx=6, sw=1.2, dash="4 3") + a.text(x + 80, 247, "스택(최대 1 MiB 예약)", size=10.5, anchor="middle", color=C["orange"][0]), show=[1])
for k in range(3):
    a.add(a.text(128 + k * 180, 278, "💤 응답 대기 중", size=11.5, anchor="middle", color=C["blue"][0]), show=[1])
a.add(a.text(668, 278, "✘ 더 못 만듦", size=11.5, anchor="middle", weight="700", color=C["red"][0]), show=[1])
a.add(a.text(48, 312, "실측(2코어 컨테이너): 플랫폼 스레드 1만 개 → 1,918 ms, RSS 263 MiB(하나당 27 KiB)", size=11.8, color=TEXT)
      + a.text(48, 334, "4만 개 시도 → 32,417개에서 OutOfMemoryError: unable to create native thread (프로세스 한도)", size=11.8, weight="700", color=C["red"][0])
      + a.text(48, 358, "고정 풀 200개로 100 ms 기다리는 일 1만 개 → 5,045 ms (기다리기만 하는데도 스레드가 모자람)", size=11.5, color=SUB), show=[1])

# ── ②~⑥ 공통: 운반 스레드 두 개 ─────────────────────────────────────
CX = [250, 470]
for i, x in enumerate(CX):
    carrier(x, 220, f"ForkJoinPool-1-worker-{i + 1}", [2, 3, 4, 5, 6])
a.add(a.text(400, 208, "운반 스레드(carrier) = 플랫폼 스레드, 기본 코어 수만큼", size=11.5, anchor="middle", weight="700", color=MUTED), show=[2, 3, 4, 5, 6])
a.add(a.text(48, 132, "대기열(실행할 차례를 기다리는 가상 스레드)", size=11.5, weight="700", color=MUTED), show=[2, 3, 4, 5, 6])
a.add(a.rect(560, 290, 200, 96, C["orange"][1], C["orange"][0], rx=10, sw=1.4, dash="5 3")
      + a.text(660, 308, "힙", size=11.5, anchor="middle", weight="700", color=C["orange"][0]), show=[4, 5, 6])

# ② 많은 가상 스레드
names = ["V1", "V2", "V3", "V4", "V5", "V6", "V7"]
for k, n in enumerate(names):
    vt(48 + k * 66, 144, n, "purple", [2])
a.add(a.text(48, 312, "가상 스레드는 JVM이 만드는 자바 객체 — 운영체제는 존재를 몰라요", size=11.8, color=TEXT)
      + a.text(48, 334, "실측: 1만 개 129 ms · RSS 30 MiB(하나당 3.1 KiB) · 100만 개 2,179 ms · RSS 957 MiB(하나당 1.0 KiB)", size=11.5, color=SUB), show=[2])

# ③ 마운트
for k, n in enumerate(names[2:]):
    vt(48 + k * 66, 144, n, "purple", [3])
vt(CX[0] + 47, 236, "V1", "green", [3]); vt(CX[1] + 47, 236, "V2", "green", [3])
a.add(a.text(48, 312, "V1, V2가 운반 스레드에 올라타(mount) 실행 중 — 프레임은 운반 스레드의 스택에", size=11.8, color=TEXT)
      + a.text(48, 334, "Thread.currentThread()는 가상 스레드: VirtualThread[#24]/runnable@ForkJoinPool-1-worker-1", size=11.5, mono=False, color=SUB), show=[3])

# ④ 언마운트
for k, n in enumerate(names[2:]):
    vt(48 + k * 66, 144, n, "purple", [4])
vt(CX[1] + 47, 236, "V2", "green", [4])
vt(580, 316, "V1 💤", "orange", [4], w=70)
a.add(a.text(660, 364, "V1의 스택 프레임(StackChunk)", size=10.5, anchor="middle", color=C["orange"][0]), show=[4])
a.add(a.path_arrow(f"M {CX[0] + 75} 292 C {CX[0] + 120} 340, 520 340, 576 330", "orange", sw=2), show=[4])
a.add(a.text(48, 312, "V1이 sleep / 소켓 읽기 / 락 대기를 만나면", size=11.8, weight="700", color=TEXT)
      + a.text(48, 334, "→ 프레임을 힙으로 복사하고 운반 스레드에서 내려와요", size=11.8, color=TEXT)
      + a.text(48, 358, "worker-1은 이제 비었어요", size=11.5, color=SUB), show=[4])

# ⑤ 다른 가상 스레드가 올라탐
for k, n in enumerate(names[3:]):
    vt(48 + k * 66, 144, n, "purple", [5])
vt(CX[0] + 47, 236, "V3", "green", [5]); vt(CX[1] + 47, 236, "V2", "green", [5])
vt(580, 316, "V1 💤", "orange", [5], w=70)
a.add(a.text(48, 312, "비운 자리에 대기열의 V3가 바로 올라타요", size=11.8, weight="700", color=TEXT)
      + a.text(48, 334, "운반 스레드는 한 번도 놀지 않아요 — 기다림은 힙에서", size=11.8, color=TEXT)
      + a.text(48, 358, "차례 넘기기: 플랫폼 23.22 μs · 가상 1.38 μs", size=11.5, color=SUB), show=[5])

# ⑥ 다시 올라탐
for k, n in enumerate(names[4:]):
    vt(48 + k * 66, 144, n, "purple", [6])
vt(48 + 3 * 66, 144, "V1", "yellow", [6])
vt(CX[0] + 47, 236, "V3", "green", [6]); vt(CX[1] + 47, 236, "V2", "green", [6])
a.add(a.path_arrow("M 600 316 C 560 250, 320 200, 290 176", "yellow", sw=1.8), show=[6])
a.add(a.text(48, 312, "기다림이 끝나면(unpark) V1은 대기열로 → 빈 운반 스레드 아무 데나 올라타요", size=11.8, color=TEXT)
      + a.text(48, 334, "실측: worker-3 → sleep(50) → worker-2 (바뀜) · worker-2 → worker-2", size=11.5, color=SUB)
      + a.text(48, 356, "코드에서 보이는 스레드는 내내 같은 V1이에요", size=11.5, color=SUB), show=[6])

# ⑦ 실측
rows7 = [("100 ms 기다리는 일 1만 개", "", ""),
         ("고정 풀 200 스레드", "5,045 ms", "red"), ("고정 풀 1,000 스레드", "1,117 ms", "orange"), ("작업마다 가상 스레드", "207 ms", "green"),
         ("CPU만 쓰는 일 8개", "", ""),
         ("고정 풀 2 스레드", "247 ms", "gray"), ("작업마다 가상 스레드", "235 ms", "gray")]
for k, (s, v, col) in enumerate(rows7):
    y = 136 + k * 36
    if not v:
        a.add(a.text(48, y + 14, s, size=12.5, weight="700", color=MUTED), show=[7])
        continue
    line, fill = C[col]
    width = {"5,045 ms": 420, "1,117 ms": 93, "207 ms": 17, "247 ms": 20.6, "235 ms": 19.6}[v]
    a.add(a.text(68, y + 14, s, size=12, color=TEXT) + a.rect(250, y, max(width, 4), 22, fill, line, rx=4, sw=1.2)
          + a.text(250 + max(width, 4) + 10, y + 16, v, size=12, weight="700", color=line), show=[7])

# ⑧ 규칙
rules = [("풀에 담지 마세요", "작업마다 새로 — newVirtualThreadPerTaskExecutor()", "green"),
         ("개수 제한은 Semaphore로", "풀 크기 대신 '동시에 몇 개'를 직접 (14-13)", "green"),
         ("계산만 하는 일엔 이득 없음", "CPU 일은 플랫폼 풀·병렬 스트림으로", "orange"),
         ("ThreadLocal 캐시 조심", "수백만 개 × 캐시 = 메모리 폭발 → Scoped Values(14-18)", "orange"),
         ("고정(pinning) 조심", "네이티브 프레임·일부 상황에선 못 내려옴 (14-16)", "red")]
for k, (t1, t2, col) in enumerate(rules):
    y = 128 + k * 52
    line, fill = C[col]
    a.add(a.rect(48, y, 704, 44, fill, line, rx=8, sw=1.3) + a.text(64, y + 19, t1, size=12.5, weight="700", color=line)
          + a.text(64, y + 37, t2, size=11.5, color=SUB), show=[8])

strip("new Thread(task).start();   // 플랫폼 스레드 = OS 스레드", [1])
strip("Thread.ofVirtual().start(task);   Executors.newVirtualThreadPerTaskExecutor()", [2])
strip("VirtualThread → mount() → Continuation.run() on carrier", [3])
strip("Thread.sleep / Socket.read / LockSupport.park → yield → unmount", [4])
strip("carrier는 다음 가상 스레드의 Continuation을 실행", [5])
strip("LockSupport.unpark(v) → 스케줄러 대기열 → mount → 이어서", [6])
strip("try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { ex.submit(…); }", [7], size=12)
strip("가상 스레드 = 기다림을 싸게 만든 스레드 (계산을 빠르게 하는 게 아님)", [8], size=12)

note(["요청 하나 = 스레드 하나(thread-per-request)는 쉽고 읽기 좋은 코드 모양이에요",
      "하지만 OS 스레드는 비싸서 수천 개가 한계 — 기다리기만 하는 스레드가 자원을 다 먹어요",
      "그래서 비동기·리액티브 코드로 갔지만, 코드가 어려워졌어요(14-06, 14-19)"], [1], color="red")
note(["가상 스레드도 java.lang.Thread예요 — 같은 API, 같은 디버거, 같은 스택 트레이스",
      "기본 스케줄러는 비동기(FIFO) 모드 ForkJoinPool, 일꾼 = 코어 수(14-14)",
      "가상 스레드는 항상 데몬이고, 우선순위는 5 고정, 기본 이름은 빈 문자열"], [2], color="purple")
note(["올라탄 동안은 평범한 스레드와 똑같이 실행돼요",
      "가상 스레드의 실행은 Continuation(이어서 실행할 수 있는 계산)이라는 JVM 내부 객체로 표현돼요",
      "운반 스레드의 존재는 코드에서 거의 보이지 않아요"], [3], color="green")
note(["JDK의 막히는 API 대부분이 가상 스레드를 알아봐요: 소켓, sleep, 락, BlockingQueue …",
      "가상 스레드면 OS를 막는 대신 '내려가기'를 해요 — 운영체제 스레드는 막히지 않아요",
      "프레임은 필요한 만큼만 힙으로 — 스택이 얕으면 1 KiB 남짓(실측)"], [4], color="orange")
note(["N개의 운반 스레드로 수백만 개의 '기다리는 스레드'를 돌릴 수 있는 이유예요",
      "가상 스레드 사이의 전환은 운영체제를 거치지 않아 플랫폼보다 17배 빨랐어요",
      "단, 운반 스레드가 계속 계산만 하는 가상 스레드에 잡혀 있으면 다른 가상 스레드는 기다려요"], [5], color="green")
note(["다시 올라탈 때 운반 스레드가 바뀔 수 있어요 — 코드는 신경 쓸 필요 없어요",
      "단, 운반 스레드에 붙은 무언가(네이티브 코드의 스레드 ID 등)에 기대면 안 돼요",
      "가상 스레드의 ThreadLocal은 가상 스레드마다 따로라 그대로 동작해요"], [6], color="yellow")
note(["기다림이 대부분인 일(HTTP·DB 호출)에서 가상 스레드는 고정 풀 200의 24배 처리량",
      "계산만 하는 일은 코어 수가 한계라 그대로 — 가상 스레드는 CPU를 늘려 주지 않아요",
      "'더 빠른 스레드'가 아니라 '기다림이 싼 스레드'예요"], [7], color="green")
note(["가상 스레드는 '작업 하나에 하나' 쓰고 버리는 값싼 물건이에요",
      "자원 보호(DB 커넥션 수 등)는 스레드 수가 아니라 세마포어·커넥션 풀이 해요",
      "다음 노트(14-16)에서 고정(pinning)과 내부 구조를 더 깊이 봐요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-15_vt.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
