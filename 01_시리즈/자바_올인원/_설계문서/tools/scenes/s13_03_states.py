"""13-03 스레드 생명주기와 6가지 상태 — 상태 그림 위를 움직이는 스레드 하나와 실측 타임라인"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "스레드의 여섯 가지 상태", "NEW · RUNNABLE · BLOCKED · WAITING · TIMED_WAITING · TERMINATED",
         "스레드는 new로 만들면 NEW, start하면 RUNNABLE이 돼요. RUNNABLE은 실제로 실행 중인 것과 코어를 기다리는 것, "
         "소켓 읽기처럼 운영체제 안에서 기다리는 것을 모두 포함해요. sleep처럼 시간을 정해 기다리면 TIMED_WAITING, "
         "다른 스레드가 쥔 synchronized 입구에서 막히면 BLOCKED, wait나 join, park로 기한 없이 기다리면 WAITING이에요. "
         "wait 중에 notify를 받아도 락을 다시 얻어야 해서 BLOCKED를 거쳐요. ReentrantLock을 기다리는 스레드는 BLOCKED가 아니라 WAITING이에요. "
         "run이 끝나면 TERMINATED예요. 실측한 한 스레드의 일생은 RUNNABLE 49 ms, TIMED_WAITING 100 ms, BLOCKED 103 ms, WAITING 80 ms, "
         "BLOCKED 40 ms, WAITING 80 ms였어요.",
         scenes=[(3.6, "① new Thread(…) — 아직 NEW: 사원증만 있고 출근 전"),
                 (3.8, "② start() → RUNNABLE: 실행 중이거나, 코어를 기다리는 중"),
                 (3.8, "③ sleep(100) → TIMED_WAITING: 시간이 지나면 RUNNABLE로"),
                 (4.0, "④ 남이 쥔 synchronized → BLOCKED: 모니터 입구에서 줄 서기"),
                 (4.0, "⑤ wait() → WAITING: 락을 내려놓고 notify를 기다려요"),
                 (4.0, "⑥ notify를 받아도 락을 다시 얻어야 해요 → BLOCKED를 거쳐요"),
                 (4.0, "⑦ ReentrantLock·park·join 대기는 BLOCKED가 아니라 WAITING"),
                 (4.0, "⑧ 소켓 read에서 기다려도 RUNNABLE — JVM은 OS 안의 기다림을 몰라요"),
                 (4.8, "⑨ run()이 끝나면 TERMINATED — 한 스레드의 일생 실측")])

ALL = list(range(1, 10))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


a.static(a.panel(24, 104, 752, 290))

# ── 상태 상자 ─────────────────────────────────────────────────────────
NODES = {  # 이름: (x, y, w, h, 색, 보조 설명, 점선)
    "NEW": (40, 226, 150, 46, "gray", "start() 전", None),
    "RUNNABLE": (300, 212, 200, 74, "green", "실행 중 · 코어 대기 · 블로킹 I/O", None),
    "TERMINATED": (610, 226, 150, 46, "gray", "run() 끝", None),
    "BLOCKED": (325, 116, 150, 46, "red", "모니터 입구에서 줄", None),
    "WAITING": (150, 330, 180, 46, "blue", "기한 없이 기다림", None),
    "TIMED_WAITING": (470, 330, 190, 46, "blue", "⏱ 시간을 정해 기다림", "5 3"),
}
for name, (x, y, w, h, color, sub, dash) in NODES.items():
    line, fill = C[color]
    out = a.rect(x, y, w, h, fill, line, rx=9, sw=1.6, dash=dash)
    out += a.text(x + w / 2, y + (h / 2 - 2 if h > 50 else 20), name, size=13 if name != "TIMED_WAITING" else 12.5, anchor="middle", weight="700", mono=True, color=line if color != "gray" else TEXT)
    out += a.text(x + w / 2, y + (h / 2 + 18 if h > 50 else 37), sub, size=10.8, anchor="middle", color=SUB)
    a.static(out)

# ── 화살표 ───────────────────────────────────────────────────────────
arr = ""
arr += a.arrow(192, 249, 296, 249, "gray", sw=1.6) + a.text(244, 241, "start()", size=11, anchor="middle", mono=True, color=SUB)
arr += a.arrow(502, 249, 606, 249, "gray", sw=1.6) + a.text(554, 241, "run() 끝", size=11, anchor="middle", color=SUB)
arr += a.arrow(385, 210, 385, 166, "red", sw=1.6) + a.text(377, 192, "남이 쥔 synchronized", size=10.8, anchor="end", color=C["red"][0])
arr += a.arrow(415, 166, 415, 208, "green", sw=1.6) + a.text(423, 192, "락 얻음", size=10.8, color=C["green"][0])
arr += a.arrow(326, 288, 262, 326, "blue", sw=1.6) + a.text(268, 300, "wait()·join()·park()", size=10.8, anchor="end", mono=True, color=C["blue"][0])
arr += a.arrow(282, 328, 346, 290, "green", sw=1.4)
arr += a.text(338, 352, "notify·unpark", size=10.5, color=C["green"][0])
arr += a.text(338, 366, "·상대가 끝남", size=10.5, color=C["green"][0])
arr += a.arrow(456, 288, 520, 326, "blue", sw=1.6) + a.text(530, 300, "sleep(t)·wait(t)·join(t)", size=10.8, mono=True, color=C["blue"][0])
arr += a.arrow(536, 328, 472, 290, "green", sw=1.4)
arr += a.text(668, 352, "시간 끝·notify", size=10.5, color=C["green"][0])
arr += a.path_arrow("M 190 328 C 170 220, 230 150, 321 140", "red", sw=1.4, dash="5 4")
arr += a.text(176, 196, "notify 뒤 락", size=10.5, anchor="middle", color=C["red"][0])
arr += a.text(176, 210, "다시 얻기", size=10.5, anchor="middle", color=C["red"][0])
a.static(arr)

# 장면 ⑥에서 W → B 점선 강조
a.add(a.path_arrow("M 190 328 C 170 220, 230 150, 321 140", "yellow", sw=4), show=[6])
a.add(a.path_arrow("M 190 328 C 170 220, 230 150, 321 140", "red", sw=1.6, dash="5 4"), show=[6])

# ── 현재 상태 강조 + 움직이는 스레드 ─────────────────────────────────────
CUR = {1: "NEW", 2: "RUNNABLE", 3: "TIMED_WAITING", 4: "BLOCKED", 5: "WAITING", 6: "BLOCKED", 7: "WAITING", 8: "RUNNABLE", 9: "TERMINATED"}
for sc, name in CUR.items():
    x, y, w, h, *_ = NODES[name]
    a.add(a.rect(x - 4, y - 4, w + 8, h + 8, "none", C["yellow"][0], rx=12, sw=3.2), show=[sc])
BASE = (NODES["NEW"][0] + 14, NODES["NEW"][1] - 2)
token = (f'<circle cx="{BASE[0]}" cy="{BASE[1]}" r="13" fill="{C["blue"][0]}" stroke="#FFFFFF" stroke-width="2"/>'
         + a.text(BASE[0], BASE[1] + 4.5, "T", size=12.5, anchor="middle", weight="700", color="#FFFFFF"))
pos = {}
for sc, name in CUR.items():
    x, y, *_ = NODES[name]
    pos[sc] = (x + 14 - BASE[0], y - 2 - BASE[1])
a.add(token, show=ALL, pos=pos)

# 장면별 말풍선(상태 옆 작은 표시)
def tag(x, y, s, color, show):
    line, fill = C[color]
    w = len(s) * 6.9 + 14
    a.add(a.rect(x, y, w, 22, fill, line, rx=11, sw=1.2) + a.text(x + w / 2, y + 15.5, s, size=11, anchor="middle", weight="700", mono=True), show=show)

def sub_over(s, show):                       # WAITING 상자의 보조 설명 자리를 덤프 표기로 바꿔 보여 줘요
    x, y, w, h, *_ = NODES["WAITING"]
    line, fill = C["blue"]
    a.add(a.rect(x + 8, y + 26, w - 16, 16, fill, None, rx=3) + a.text(x + w / 2, y + 38, s, size=10.8, anchor="middle", mono=True, weight="700", color=line), show=show)

sub_over("(on object monitor)", [5])
sub_over("(parking)", [7])
tag(510, 186, "RUNNABLE · CPU 0.0 ms", "green", [8])

# ── 코드 띠와 해설 ────────────────────────────────────────────────────
strip("Thread t = new Thread(task);        t.getState()  // NEW", [1])
note(["Thread 객체를 만들었을 뿐 운영체제 스레드는 아직 없어요",
      "start()를 부를 때까지 아무 일도 하지 않아요 — 사원증만 만든 신입 직원",
      "getState()는 그 순간의 상태를 알려 주는 스냅숏이라, 읽는 사이에도 바뀔 수 있어요"], [1])
strip("t.start();                          // NEW → RUNNABLE", [2])
note(["RUNNABLE = \"실행할 수 있음\": 지금 코어에서 도는 중이든, 코어 차례를 기다리든 같아요",
      "누가 언제 코어를 쓰는지는 운영체제 스케줄러가 정해요 — 자바는 둘을 구분하지 않아요",
      "실측: 50 ms 계산하는 동안 상태는 계속 RUNNABLE (46~49 ms 관찰)"], [2], color="green")
strip("Thread.sleep(100);                  // RUNNABLE → TIMED_WAITING → RUNNABLE", [3])
note(["시간을 정해 기다리면 TIMED_WAITING: sleep(t), wait(t), join(t), parkNanos(t)",
      "시간이 지나면(또는 notify·interrupt) 다시 RUNNABLE로 돌아가요",
      "실측: 99~100 ms 동안 TIMED_WAITING · 락을 쥔 채 sleep하면 락도 그대로 쥐고 있어요"], [3], color="blue")
strip("synchronized (lock) { … }           // 다른 스레드가 lock을 쥐고 있으면 BLOCKED", [4])
note(["BLOCKED는 딱 한 가지 상황: synchronized 블록·메서드 입구에서 모니터 락을 기다릴 때",
      "실측: 다른 스레드가 쥔 lock 앞에서 103~104 ms BLOCKED",
      "interrupt()로도 깨울 수 없어요 — 0.1초 뒤에도 BLOCKED (락을 얻을 때까지)"], [4], color="red")
strip("synchronized (lock) { lock.wait(); }   // 락을 내려놓고 WAITING", [5])
note(["wait()는 쥐고 있던 모니터 락을 내려놓고, notify()가 올 때까지 기한 없이 기다려요",
      "join()·LockSupport.park()도 WAITING — 스레드 덤프엔 \"WAITING (on object monitor)\"",
      "실측: notify가 올 때까지 79~80 ms WAITING"], [5], color="blue")
strip("synchronized (lock) { lock.notify(); /* 아직 락을 쥐고 있음 */ }", [6])
note(["notify()를 받았다고 바로 RUNNABLE이 아니에요 — wait() 전에 내려놓은 락을 다시 얻어야 해요",
      "notify한 스레드가 synchronized를 빠져나갈 때까지 WAITING → BLOCKED",
      "실측: notify 후 상대가 락을 40 ms 더 쥐자 BLOCKED 40 ms → RUNNABLE"], [6], color="red")
strip("reentrantLock.lock();   // java.util.concurrent의 락은 park()로 기다려요", [7])
note(["ReentrantLock·Semaphore·CountDownLatch를 기다리는 스레드는 BLOCKED가 아니라 WAITING",
      "이 락들은 내부에서 LockSupport.park()로 잠들기 때문 — 덤프엔 \"WAITING (parking)\"",
      "실측: ReentrantLock을 79~80 ms 기다리는 동안 WAITING. \"BLOCKED가 없다 = 락 경합 없음\"이 아니에요"], [7], color="blue")
strip("int b = socket.getInputStream().read();   // 데이터가 올 때까지 기다리는데…", [8])
note(["블로킹 I/O에서 기다리는 스레드는 RUNNABLE이에요 — 네이티브 코드(커널) 안의 기다림은 JVM이 몰라요",
      "실측 0.5초: 소켓 read 대기 RUNNABLE·CPU 0.0 ms / 계산 RUNNABLE·CPU 491.9 ms",
      "스레드 덤프의 RUNNABLE이 다 일하는 중은 아니에요 — 스택 꼭대기(read0·EPoll.wait)를 보세요"], [8], color="green")

# ⑨ 타임라인
segs = [("RUNNABLE", 49, "green"), ("TIMED_WAITING", 100, "blue"), ("BLOCKED", 103, "red"),
        ("WAITING", 80, "blue"), ("BLOCKED", 40, "red"), ("R", 1, "green"), ("WAITING", 80, "blue")]
total = sum(s[1] for s in segs)
tl = a.rect(24, 404, 752, 96, "#FFFFFF", "#D6D2C8", rx=10, sw=1.3)
tl += a.text(40, 428, "한 스레드의 일생 (1 ms마다 getState() 관찰, 두 번 실행 중 하나)", size=12.5, weight="700")
x = 40.0
for name, ms, color in segs:
    w = ms / total * 716
    line, fill = C[color]
    tl += a.rect(x, 442, w, 26, fill, line, rx=3, sw=1.2, dash="4 2" if name == "TIMED_WAITING" else None)
    if w > 60:
        tl += a.text(x + w / 2, 459, name.replace("TIMED_WAITING", "TIMED_W…"), size=10.5, anchor="middle", mono=True, weight="700", color=line)
    tl += a.text(x + w / 2, 486, f"{ms} ms" if w > 30 else "", size=10.5, anchor="middle", color=SUB)
    x += w
tl += a.text(40, 486 + 0, "", size=10)
a.add(tl, show=[9])
strip("계산 → sleep → synchronized 대기 → wait → notify → ReentrantLock 대기 → 끝", [9], size=11.8)

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-03_states.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
