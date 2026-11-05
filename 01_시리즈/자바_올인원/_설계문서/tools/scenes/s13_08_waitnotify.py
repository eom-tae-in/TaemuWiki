"""13-08 wait·notify — 웨이트 셋으로 가서 락을 놓고, notify로 엔트리 셋을 거쳐 돌아오는 길"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "기다리는 방과 깨우는 종", "wait · notify · notifyAll",
         "소비자 스레드가 synchronized로 들어왔는데 큐가 비어 있으면 while 반복 안에서 wait를 불러요. wait는 락을 내려놓고 웨이트 셋으로 가요. "
         "생산자가 들어와 원소를 넣고 notifyAll을 부르면 기다리던 스레드들이 웨이트 셋에서 엔트리 셋으로 옮겨지고, 생산자가 락을 놓은 뒤에야 하나씩 락을 다시 얻어요. "
         "깨어난 스레드는 조건을 다시 확인해야 해요. if로 확인하면 두 소비자가 함께 깨어나 둘째가 빈 큐에서 꺼내다 실패해요. "
         "notify로 하나만 깨우면 엉뚱한 스레드를 깨워 모두가 잠들 수 있어요. 실측에서 생산자 2·소비자 2·칸 1개 상자는 notify로 10번 모두 멈췄고 notifyAll로는 한 번도 멈추지 않았어요.",
         scenes=[(3.6, "① 소비자 C가 들어왔는데 큐가 비었어요 — while (q.isEmpty()) wait();"),
                 (3.8, "② wait(): 락을 내려놓고 웨이트 셋(대기실)으로"),
                 (3.8, "③ 생산자 P가 들어와 넣고 notifyAll() — C는 대기실에서 입구 줄로"),
                 (3.8, "④ P가 나가야 C가 락을 다시 얻어요"),
                 (3.6, "⑤ C는 조건을 다시 확인(while) → 원소 있음 → 꺼내기"),
                 (4.2, "⑥ if로 확인했다면: 둘이 함께 깨어나 둘째는 빈 큐에서 꺼내다 실패"),
                 (4.4, "⑦ notify()는 하나만 깨워요 — 엉뚱한 쪽을 깨우면 모두 잠들어요"),
                 (4.6, "⑧ 실측과 정리")])

MAIN = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


stage = a.panel(24, 104, 752, 290)
stage += a.text(140, 138, "엔트리 셋 — 입구의 줄 (BLOCKED)", size=12, anchor="middle", weight="700", color=C["red"][0])
stage += a.rect(44, 160, 196, 150, "#FFFFFF", C["red"][0], rx=10, sw=1.4, dash="6 4")
stage += a.rect(282, 150, 236, 214, C["orange"][1], C["orange"][0], rx=14, sw=2)
stage += a.text(400, 174, "q의 모니터 (방)", size=13, anchor="middle", weight="700", color=C["orange"][0])
stage += a.text(660, 138, "웨이트 셋 — 대기실 (WAITING)", size=12, anchor="middle", weight="700", color=C["blue"][0])
stage += a.rect(560, 160, 200, 150, C["blue"][1], C["blue"][0], rx=10, sw=1.4, dash="6 4")
stage += a.arrow(242, 235, 278, 235, "red", sw=1.6)
a.add(stage, show=MAIN)

# 큐 상태
def queue(items, show, color="orange"):
    line, fill = C[color]
    out = a.text(300, 312, "q =", size=12, mono=True, weight="700", color=MUTED)
    for k in range(3):
        x = 334 + k * 54
        filled = k < len(items)
        out += a.rect(x, 294, 46, 30, fill if filled else "#FFFFFF", line if filled else "#D6D2C8", rx=6, sw=1.3)
        if filled:
            out += a.text(x + 23, 314, str(items[k]), size=13, anchor="middle", mono=True, weight="700")
    a.add(out, show=show)

queue([], [1, 2, 5])
queue([1], [3, 4])
queue([], [6], color="red")

ROOM = (400, 230)


def token(name, places, color="blue"):
    shown = sorted(places)
    bx, by = places[shown[0]]
    svg = (f'<circle cx="{bx}" cy="{by}" r="17" fill="{C[color][0]}" stroke="#FFFFFF" stroke-width="2.5"/>'
           + a.text(bx, by + 5, name, size=12.5, anchor="middle", weight="700", color="#FFFFFF"))
    a.add(svg, show=shown, pos={sc: (x - bx, y - by) for sc, (x, y) in places.items()})

token("C", {1: ROOM, 2: (660, 235), 3: (190, 235), 4: ROOM, 5: ROOM})
token("P", {3: ROOM, 4: (400, 382)}, color="purple")

# 장면 ⑥: 소비자 둘
token("C1", {6: (360, 230)})
token("C2", {6: (440, 230)}, color="red")
a.add(a.rect(392, 252, 112, 22, C["red"][1], C["red"][0], rx=11, sw=1.2) + a.text(448, 268, "빈 큐에서 꺼냄!", size=11, anchor="middle", weight="700", color=C["red"][0]), show=[6])

# 장면 ⑦: 모두 대기실에
for name, (x, y), col in [("P1", (610, 205), "purple"), ("P2", (680, 205), "purple"), ("C1", (610, 265), "blue"), ("C2", (680, 265), "blue")]:
    token(name, {7: (x, y)}, color=col)
a.add(a.text(400, 250, "방이 비었는데", size=13, anchor="middle", weight="700", color=MUTED)
      + a.text(400, 272, "아무도 깨우지 않음", size=13, anchor="middle", weight="700", color=C["red"][0]), show=[7])

# 화살표
a.add(a.path_arrow("M 420 214 C 500 160, 560 170, 640 222", "blue", sw=2, dash="5 3"), show=[2])
a.add(a.text(520, 160, "락을 놓고", size=11.5, anchor="middle", color=C["blue"][0], weight="700"), show=[2])
a.add(a.path_arrow("M 640 250 C 520 380, 260 360, 205 252", "red", sw=2, dash="5 3"), show=[3])
a.add(a.text(420, 382, "notifyAll(): 대기실 → 입구 줄", size=11.5, anchor="middle", color=C["red"][0], weight="700"), show=[3])
a.add(a.arrow(212, 235, 378, 232, "green", sw=2), show=[4])

# ── 띠와 해설 ──────────────────────────────────────────────────────────
strip("synchronized (q) { while (q.isEmpty()) q.wait();  q.removeFirst(); }", [1])
note(["조건(큐에 원소가 있다)을 기다리는 표준 모양: synchronized 안에서, while로 확인하고 wait",
      "wait·notify는 그 객체의 모니터를 쥔 채로만 부를 수 있어요 — 밖에서 부르면 IllegalMonitorStateException"], [1])
strip("q.wait();   // 모니터를 놓고 잠듦 → 상태 WAITING", [2])
note(["wait()는 쥐고 있던 락을 내려놓고(재진입 횟수까지 통째로) 웨이트 셋에서 잠들어요",
      "그래서 다른 스레드가 같은 락으로 들어와 조건을 바꿀 수 있어요 — 실측: main이 4 μs 만에 들어감",
      "sleep()은 락을 쥔 채 자고, wait()는 락을 놓고 자요(13-04)"], [2], color="blue")
strip("synchronized (q) { q.add(1);  q.notifyAll(); }   // 아직 블록 안", [3])
note(["notifyAll()은 웨이트 셋의 스레드를 모두 엔트리 셋으로 옮길 뿐, 락을 넘겨주지 않아요",
      "깨어난 C는 WAITING → BLOCKED: P가 블록을 빠져나갈 때까지 입구에서 줄을 서요(13-03)",
      "실측: notify 후 상대가 락을 200 ms 더 쥐자 깨어나는 데 201 ms"], [3], color="red")
strip("}   // P가 블록을 나가며 락을 놓음 → C가 락을 다시 얻고 wait()에서 돌아옴", [4], size=12)
note(["wait()에서 돌아오는 순간 C는 락을 다시 쥐고 있어요(재진입 횟수도 되돌아옴)",
      "그 사이 다른 스레드가 먼저 들어와 원소를 가져갔을 수도 있어요 — 그래서 다시 확인해야 해요"], [4], color="green")
strip("while (q.isEmpty()) q.wait();   // 돌아오면 조건을 다시 확인", [5])
note(["while이라 조건을 다시 봐요: 원소가 있으니 반복을 빠져나와 removeFirst()",
      "자바 명세는 notify 없이 깨어나는 가짜 깨움(spurious wakeup)도 허용해요 — while이 이것도 막아요",
      "규칙: wait()는 언제나 조건을 확인하는 while 반복 안에서"], [5], color="green")
strip("if (q.isEmpty()) q.wait();   q.removeFirst();   // ❌ 다시 확인하지 않음", [6])
note(["소비자 둘이 기다리는데 원소 하나만 넣고 notifyAll() — 둘 다 깨어나 차례로 들어와요",
      "먼저 들어온 C1이 꺼내 가고, if는 다시 확인하지 않으니 C2는 빈 큐에서 꺼내다 예외",
      "실측: if는 20번 중 20번 NoSuchElementException, while은 0번"], [6], color="red")
strip("notify();   // 웨이트 셋에서 아무나 하나만 깨움", [7])
note(["생산자 2·소비자 2가 칸 하나짜리 상자를 쓰며 notify()로 하나씩 깨우면,",
      "소비자가 소비자를, 생산자가 생산자를 깨우다 결국 넷 다 대기실에서 잠들어요 — 깨워 줄 사람이 없음",
      "실측: notify()는 10번 중 10번 멈춤(3개 옮기고 4스레드 모두 WAITING인 적도), notifyAll()은 0번"], [7], color="red")

# ⑧ 정리
sm = a.panel(24, 104, 752, 290)
sm += a.text(44, 134, "실측 (JDK 25, 2코어)", size=12, weight="700", color=MUTED)
rows = [("synchronized 밖에서 wait()·notify()", "IllegalMonitorStateException", "red"),
        ("if로 확인 · 소비자 2 · 원소 1 · notifyAll", "20번 중 20번 NoSuchElementException", "red"),
        ("notify() · 생산자 2 · 소비자 2 · 칸 1", "10번 중 10번 멈춤 (notifyAll은 0번)", "red"),
        ("notify를 먼저 보낸 뒤 조건 없이 wait()", "0.5초 뒤에도 WAITING (신호를 놓침)", "red"),
        ("200만 개 주고받기 — 손으로 만든 wait/notifyAll 버퍼", "939 ms", "gray"),
        ("                    ArrayBlockingQueue", "252 ms", "green")]
for k, (what, res, color) in enumerate(rows):
    y = 166 + k * 36
    sm += a.text(44, y, what.replace(" ", NB) if what.startswith(" ") else what, size=12.5, weight="700" if not what.startswith(" ") else None, color=TEXT)
    sm += a.text(756, y, res, size=12, anchor="end", mono=res.endswith("ms"), weight="700", color=C[color][0] if color != "gray" else TEXT)
a.add(sm, show=[8])
strip("synchronized { while (!조건) wait(); … }  ·  상태를 바꾼 뒤 notifyAll()", [8], size=12)
note(["세 규칙: 락을 쥐고 · while로 다시 확인하고 · 특별한 이유가 없으면 notifyAll()",
      "조건 변수가 여럿(가득 참/비었음)이면 ReentrantLock의 Condition으로 나누는 게 깔끔해요(14장)",
      "생산자-소비자는 직접 만들기보다 BlockingQueue — 더 빠르고 틀릴 일이 없어요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-08_waitnotify.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
