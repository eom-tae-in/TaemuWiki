"""14-09 AQS — state 하나 + 대기 줄 + park/unpark"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "락 하나가 스레드를 줄 세우는 법", "AbstractQueuedSynchronizer",
         "AQS는 정수 하나(state)와 대기 줄, 그리고 스레드를 재우고 깨우는 park/unpark로 이루어져요. "
         "스레드는 먼저 tryAcquire로 state를 CAS해 보고, 성공하면 바로 들어가요. 실패하면 줄 끝에 노드를 붙이고 WAITING 표시를 한 뒤 잠들어요. "
         "주인이 release로 state를 되돌리면 줄 맨 앞 스레드 하나만 깨우고, 깨어난 스레드가 다시 tryAcquire에 성공하면 그 노드가 새 head가 돼요. "
         "공유 모드(CountDownLatch 등)에서는 깨어난 스레드가 다음 스레드를 깨우는 연쇄가 일어나요. "
         "ReentrantLock, Semaphore, CountDownLatch, ReentrantReadWriteLock은 모두 이 엔진에 state를 해석하는 규칙만 다르게 얹은 것이에요.",
         scenes=[(4.2, "① AQS = state 하나 + 대기 줄 + park/unpark — 규칙(tryAcquire)만 하위 클래스가"),
                 (3.6, "② T1: state를 CAS(0→1) — 성공, 줄은 아직 없어요"),
                 (4.6, "③ T2: CAS 실패 → 줄을 만들고 끝에 붙어 WAITING 표시 → park()"),
                 (3.4, "④ T3도 T2 뒤에 줄을 서요"),
                 (4.2, "⑤ T1이 release: state 1→0, 줄 맨 앞(T2) 하나만 unpark"),
                 (4.4, "⑥ T2가 tryAcquire 성공 → T2의 노드가 새 head(빈 자리)"),
                 (4.6, "⑦ 공유 모드: 깨어난 스레드가 다음을 깨우는 연쇄"),
                 (4.8, "⑧ 같은 엔진, 다른 규칙 — state를 어떻게 읽느냐가 도구를 정해요")])

ALL = list(range(1, 9))
MAIN = list(range(1, 7))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def node(x, title, sub, color, show, dash=None, label=None, label_color=MUTED, y=240):
    line, fill = C[color]
    out = a.rect(x, y, 128, 60, fill, line, rx=9, sw=1.6, dash=dash)
    out += a.text(x + 64, y + 25, title, size=12.5, anchor="middle", weight="700", color=line, mono=True)
    out += a.text(x + 64, y + 45, sub, size=11, anchor="middle", color=SUB, mono=True)
    if label:
        out += a.text(x + 64, y + 78, label, size=11.5, anchor="middle", weight="700", color=label_color)
    a.add(out, show=show)


def link(x1, x2, show, y=270, color="gray"):
    a.add(a.arrow(x1, y, x2 - 4, y, color, sw=1.6), show=show)


def action(lines, show, color="blue"):
    line, fill = C[color]
    out = a.rect(392, 118, 360, 96, fill, line, rx=9, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(406, 140 + k * 21, s, size=11.6, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None, mono=(k > 0))
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── 상단: state와 주인 (①~⑦) ─────────────────────────────────────────
top = a.text(48, 132, "state (volatile int)", size=11.5, weight="700", color=MUTED)
top += a.rect(48, 140, 150, 64, "#FFFFFF", C["orange"][0], rx=10, sw=1.8)
top += a.text(224, 132, "주인 (exclusiveOwnerThread)", size=11.5, weight="700", color=MUTED)
top += a.rect(224, 140, 150, 64, "#FFFFFF", C["blue"][0], rx=10, sw=1.8)
a.add(top, show=list(range(1, 8)))
for val, scenes in [("0", [1]), ("1", [2, 3, 4]), ("1 → 0", [5]), ("0 → 1", [6]), ("1 → 0", [7])]:
    a.add(a.text(123, 182, val, size=26 if len(val) == 1 else 20, anchor="middle", weight="700", color=C["orange"][0], mono=True), show=scenes)
for val, scenes in [("없음", [1]), ("T1", [2, 3, 4]), ("없음", [5]), ("T2", [6]), ("(공유 모드엔 없음)", [7])]:
    a.add(a.text(299, 180, val, size=20 if len(val) < 4 else 12, anchor="middle", weight="700", color=C["blue"][0] if val not in ("없음",) else MUTED), show=scenes)

# ── 오른쪽 위: 지금 일어나는 일 ─────────────────────────────────────────
action(["하위 클래스가 채우는 것은 규칙뿐", "tryAcquire / tryRelease      (혼자)", "tryAcquireShared / tryReleaseShared (함께)",
        "줄 세우기·재우기·깨우기·시간 초과는 AQS가"], [1], "purple")
action(["T1 → acquire(1)", "tryAcquire: compareAndSetState(0, 1) ✔", "setExclusiveOwnerThread(T1)", "→ 줄을 거치지 않고 바로 들어감"], [2], "green")
action(["T2 → acquire(1): CAS(0,1) 실패", "① 줄이 없으니 빈 head 노드 만들기", "② tail을 CAS해 내 노드 붙이기", "③ status = WAITING → 다시 시도 → park()"], [3], "orange")
action(["T3 → acquire(1): CAS 실패", "tail CAS로 T2 뒤에 붙기", "status = WAITING → park()", "(앞 노드가 head가 아니면 tryAcquire도 안 해요)"], [4], "orange")
action(["T1 → release(1)", "tryRelease: setState(0)  ← volatile 쓰기", "signalNext(head): 맨 앞 노드의 WAITING을 지우고", "LockSupport.unpark(T2) — 딱 한 명만"], [5], "yellow")
action(["T2: park()에서 돌아와 tryAcquire ✔", "head = T2의 노드, waiter = null", "옛 head는 줄에서 떨어져 GC로", "비공정이면 이 틈에 새로 온 스레드가 먼저 CAS할 수도"], [6], "green")
action(["CountDownLatch.countDown() → state 1→0", "releaseShared → 맨 앞 W1 unpark", "W1이 성공하면 signalNextIfShared → W2 unpark", "W2 → W3 … 깨어난 쪽이 다음을 깨워요"], [7], "yellow")

# ── 대기 줄 ────────────────────────────────────────────────────────────
a.add(a.text(48, 230, "대기 줄 (CLH 변형) — head는 '지금 주인' 자리의 빈 노드, 그 뒤가 기다리는 스레드", size=11.5, weight="700", color=MUTED), show=[1, 2, 3, 4, 6, 7])
a.add(a.text(48, 274, "head = null — 아무도 기다린 적이 없으면 줄 자체가 없어요", size=12.5, color=SUB)
      + a.text(48, 298, "(실측: 경쟁이 없을 때 head는 null)", size=11.5, color=MUTED), show=[1, 2])

X = [48, 210, 372, 534]
# ③④⑤: 빈 head → T2 → (T3)
node(X[0], "head", "waiter=null", "gray", [3, 4, 5], label="head")
node(X[1], "T2", "status=1 WAITING", "orange", [3, 4], label="tail" if False else None)
a.add(a.text(X[1] + 64, 318, "tail", size=11.5, anchor="middle", weight="700", color=MUTED), show=[3])
a.add(a.text(X[1] + 64, 334, "💤 park", size=11.5, anchor="middle", color=C["orange"][0]), show=[3, 4])
link(X[0] + 128, X[1], [3, 4, 5])
node(X[2], "T3", "status=1 WAITING", "orange", [4, 5, 6])
a.add(a.text(X[2] + 64, 318, "tail", size=11.5, anchor="middle", weight="700", color=MUTED)
      + a.text(X[2] + 64, 334, "💤 park", size=11.5, anchor="middle", color=C["orange"][0]), show=[4, 5, 6])
link(X[1] + 128, X[2], [4, 5, 6])
# ⑤ T2를 깨움
node(X[1], "T2", "status=0", "yellow", [5])
a.add(a.text(X[1] + 64, 334, "unpark!", size=12, anchor="middle", weight="700", color=C["yellow"][0])
      + a.path_arrow(f"M 123 206 C 123 226, {X[1] + 20} 214, {X[1] + 40} 238", "yellow", sw=2), show=[5])
# ⑥ T2 노드가 새 head
node(X[0], "옛 head", "떨어져 나감", "gray", [6], dash="5 3")
node(X[1], "head", "waiter=null (전 T2)", "green", [6], label="head", label_color=C["green"][0])
# ⑦ 공유 모드
node(X[0], "head", "waiter=null", "gray", [7], label="head")
for k, nm in enumerate(["W1", "W2", "W3"]):
    node(X[k + 1], nm, "SharedNode", "yellow" if k == 0 else "orange", [7])
    link(X[k] + 128, X[k + 1], [7])
for k in range(2):
    x1, x2 = X[k + 1] + 90, X[k + 2] + 40
    a.add(a.path_arrow(f"M {x1} 302 C {x1 + 20} 340, {x2 - 20} 340, {x2} 304", "yellow", sw=1.8), show=[7])
a.add(a.text(X[1] + 64 + 81, 352, "깨움", size=11.5, anchor="middle", weight="700", color=C["yellow"][0])
      + a.text(X[2] + 64 + 81, 352, "깨움", size=11.5, anchor="middle", weight="700", color=C["yellow"][0]), show=[7])
a.add(a.text(48, 382, "실측: 8개가 줄을 선 OneShotLatch를 열자 120 μs → 620 μs에 걸쳐 대체로 줄 순서대로 깨어남", size=11.5, color=SUB), show=[7])

# 측정 줄 (②~⑥)
a.add(a.text(48, 382, "실측: 경쟁 없는 lock()은 CAS 한 번 — 줄도 노드도 만들지 않아요", size=11.5, color=SUB), show=[2])
a.add(a.text(48, 382, "실측(리플렉션, main이 쥔 락에 T1·T2·T3가 줄 섬): head[waiter=null] → [T1, 1] → [T2, 1] → [T3, 1]", size=11.5, color=SUB), show=[3, 4])
a.add(a.text(48, 382, "실측: park/unpark로 차례를 넘기면 한 번에 23 μs — 바쁜 대기(0.13 μs)의 약 180배, 재우고 깨우기는 비싸요", size=11.5, color=SUB), show=[5])
a.add(a.text(48, 382, "실측: unlock 40 ms 뒤 주인=T1, 줄 = head[waiter=null] → T2 → T3 (한 칸씩 당겨짐)", size=11.5, color=SUB), show=[6])

strip("class Sync extends AbstractQueuedSynchronizer { tryAcquire · tryRelease · isHeldExclusively }", [1], size=11.8)
strip("if (compareAndSetState(0, 1)) { setExclusiveOwnerThread(current); return true; }", [2])
strip("acquire(1) → tryAcquire 실패 → 노드 생성 → casTail → status = WAITING → LockSupport.park(this)", [3], size=11.6)
strip("acquire(1) → tryAcquire 실패 → casTail(T2 노드, T3 노드) → park", [4])
strip("release(1) { if (tryRelease(1)) signalNext(head); }", [5])
strip("if (acquired) { head = node; node.waiter = null; pred.next = null; }", [6])
strip("acquireShared → 성공하면 signalNextIfShared(node) — 다음 SharedNode를 깨움", [7], size=12)
strip("state = 정수 하나 + 줄 하나 + park/unpark  →  java.util.concurrent의 락·세마포어·래치", [8], size=12)

note(["AQS의 세 부품: state(volatile int) · 대기 줄(노드의 연결 리스트) · LockSupport.park/unpark",
      "하위 클래스는 'state가 이 값이면 들어가도 되나'만 tryAcquire/tryRelease로 정해요",
      "나머지(줄 서기, 재우기, 깨우기, 시간 초과, 인터럽트, Condition)는 AQS가 다 해요"], [1], color="purple")
note(["경쟁이 없으면 줄을 거치지 않아요 — CAS 한 번이 전부",
      "대기 줄은 처음으로 누군가 기다려야 할 때 게으르게 만들어져요",
      "그래서 대부분 경쟁 없는 락은 아주 싸요"], [2])
note(["실패한 스레드는 줄 끝에 노드를 붙이고(tail CAS) 앞 노드가 head인지 봐요",
      "WAITING 표시를 먼저 하고 한 번 더 시도한 뒤 잠들어요 — 깨우기 신호를 놓치지 않으려는 순서",
      "잠든 스레드의 상태는 WAITING(park) — synchronized의 BLOCKED와 달라요"], [3], color="orange")
note(["맨 앞(head 바로 뒤)만 tryAcquire를 시도해요 — 뒤쪽 스레드는 그냥 자요",
      "그래서 락이 풀려도 줄 전체가 한꺼번에 깨어나 다투는 일(떼 지어 깨기)이 없어요",
      "시간 초과·인터럽트로 포기한 노드는 CANCELLED가 되어 줄에서 치워져요(실측: 5개 → 0개)"], [4])
note(["release는 딱 한 명만 깨워요: signalNext(head)",
      "깨어난 T2는 '들어가도 된다'는 보장이 아니라 '다시 시도해 봐도 된다'는 신호를 받은 거예요",
      "비공정 락에선 그 사이에 새로 온 스레드가 CAS로 먼저 가져갈 수 있어요(끼어들기, 14-07)"], [5], color="yellow")
note(["성공한 스레드의 노드가 새 head가 되고, waiter를 비워 '주인 자리' 표시가 돼요",
      "옛 head는 연결이 끊겨 GC가 가져가요 — 줄은 이렇게 한 칸씩 앞으로 당겨져요",
      "실패하면? 깨어난 맨 앞은 다시 잠들기 전 잠깐(onSpinWait) 재시도하고, 그래도 안 되면 park"], [6], color="green")
note(["공유 모드는 '성공해도 다음 사람도 될 수 있다'는 뜻 — 그래서 깨어난 쪽이 다음을 깨워요",
      "CountDownLatch, Semaphore, 읽기 락이 이 모드를 써요",
      "한꺼번에 다 깨우지 않고 연쇄로 깨워서 줄 순서가 대체로 지켜져요"], [7], color="yellow")

# ── ⑧ 정리 ──────────────────────────────────────────────────────────
sm = a.text(48, 134, "JDK 25에서 AQS 위에 있는 것 (java.base 전체를 훑어 찾은 5개)과 state의 뜻", size=12, weight="700", color=MUTED)
rows = [("ReentrantLock", "재진입 횟수", "0 → lock 1 → 또 lock 2"),
        ("Semaphore", "남은 허가 수", "3 → acquire(2) 1"),
        ("CountDownLatch", "남은 카운트 (0이면 열림)", "3 → countDown 2"),
        ("ReentrantReadWriteLock", "long: 위 32비트 읽기 · 아래 32비트 쓰기", "읽기 2번 0x200000000"),
        ("ThreadPoolExecutor.Worker", "-1 시작 전 · 0 쉬는 중 · 1 일하는 중", "일꾼 2명 [0, 1]"),
        ("직접 만든 Mutex", "0 비었음 · 1 잠김 (메서드 3개로 완성)", "1,000만 번 증가 정확")]
for k, (a1, a2, a3) in enumerate(rows):
    y = 166 + k * 36
    sm += a.text(48, y, a1, size=12.5, mono=True, weight="700", color=C["purple"][0] if k == 5 else TEXT)
    sm += a.text(300, y, a2, size=12, color=SUB)
    sm += a.text(752, y, a3, size=11.5, anchor="end", mono=True, color=C["orange"][0])
sm += a.text(48, 386, "AQS를 안 쓰는 것: CyclicBarrier(ReentrantLock+Condition) · StampedLock · Phaser · FutureTask (각자 줄)", size=11.5, color=MUTED)
a.add(sm, show=[8])
note(["모든 도구가 같은 엔진: 들어갈 수 있는지는 state로, 못 들어가면 줄에서 잠들기",
      "도구마다 다른 건 tryAcquire/tryRelease의 규칙뿐 — 그래서 직접 만들기도 쉬워요",
      "줄은 FIFO지만 '깨어나서 다시 시도'라 비공정 끼어들기가 생겨요 — 공정 모드는 줄을 먼저 확인"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-09_aqs.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
