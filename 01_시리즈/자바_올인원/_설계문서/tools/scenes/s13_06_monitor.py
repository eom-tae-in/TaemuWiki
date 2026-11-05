"""13-06 synchronized와 모니터 — 객체마다 하나인 방과 열쇠, 엔트리 셋, 재진입 횟수, 예외 때의 반납"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "객체마다 하나인 방, 열쇠 하나", "모니터 · 엔트리 셋 · 재진입",
         "자바의 모든 객체에는 모니터가 하나씩 있어요. synchronized는 그 객체의 모니터에 들어가는 거예요. 들어간 스레드가 주인이 되고, "
         "다른 스레드는 엔트리 셋에서 BLOCKED로 기다려요. 주인이 같은 객체의 synchronized에 다시 들어가면 재진입 횟수만 올라가고, "
         "나올 때마다 내려가서 0이 되면 모니터가 풀려요. 예외로 빠져나가도 컴파일러가 넣은 monitorexit가 반드시 풀어요. "
         "다른 객체는 다른 모니터라서 인스턴스 메서드의 this, static 메서드의 클래스 객체, 문자열 리터럴은 서로 다른 방이에요.",
         scenes=[(3.6, "① 객체마다 모니터가 하나: 방 하나, 열쇠 하나"),
                 (3.6, "② T1이 synchronized(obj) — monitorenter: 주인 T1, 횟수 1"),
                 (3.8, "③ T2·T3가 도착 — 엔트리 셋에서 BLOCKED로 줄 서기"),
                 (3.8, "④ T1이 안에서 또 synchronized(obj) — 재진입: 횟수 2"),
                 (3.8, "⑤ 나올 때마다 횟수 −1, 0이 되면 열쇠 반납"),
                 (3.8, "⑥ 줄에서 하나가 들어가요 — 순서는 명세가 정하지 않아요"),
                 (4.0, "⑦ 예외로 빠져나가도 monitorexit — 열쇠는 반드시 반납"),
                 (4.8, "⑧ 다른 객체는 다른 방: this · 클래스 객체 · 문자열 리터럴")])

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


# ── 무대 ───────────────────────────────────────────────────────────────
stage = a.panel(24, 104, 752, 290)
stage += a.text(140, 138, "엔트리 셋 — 입구의 줄 (BLOCKED)", size=12, anchor="middle", weight="700", color=C["red"][0])
stage += a.rect(44, 178, 196, 104, "#FFFFFF", C["red"][0], rx=10, sw=1.4, dash="6 4")
stage += a.rect(286, 150, 278, 200, C["orange"][1], C["orange"][0], rx=14, sw=2)
stage += a.text(425, 176, "obj의 모니터 (방)", size=13, anchor="middle", weight="700", color=C["orange"][0])
stage += a.arrow(242, 230, 282, 230, "red", sw=1.6)
stage += a.text(670, 138, "웨이트 셋 — wait() 대기실", size=12, anchor="middle", weight="700", color=MUTED)
stage += a.rect(596, 178, 148, 104, "#FFFFFF", "#C9C4B8", rx=10, sw=1.2, dash="4 4")
stage += a.text(670, 236, "13-08에서", size=11.5, anchor="middle", color=MUTED)
a.add(stage, show=MAIN)


def room_state(owner, count, show, color="orange"):
    line, fill = C[color]
    out = a.rect(300, 300, 250, 36, "#FFFFFF", line, rx=8, sw=1.3)
    out += a.text(312, 323, "주인", size=11.5, color=MUTED, weight="700")
    out += a.text(348, 323, owner, size=12.5, mono=True, weight="700", color=TEXT)
    out += a.text(440, 323, "재진입 횟수", size=11.5, color=MUTED, weight="700")
    out += a.text(536, 323, str(count), size=14, mono=True, weight="700", anchor="end", color=line)
    a.add(out, show=show)

room_state("없음", 0, [1, 5])
room_state("T1", 1, [2, 3])
room_state("T1", 2, [4], color="green")
room_state("T2", 1, [6])
room_state("T3", 1, [7])

# 열쇠 표시
a.add(a.rect(470, 186, 80, 26, C["yellow"][1], C["yellow"][0], rx=13, sw=1.3) + a.text(510, 204, "🔑 열쇠", size=11.5, anchor="middle", weight="700"), show=[1, 5])

# ── 스레드 토큰 ────────────────────────────────────────────────────────
ROOM, EXIT, Q1, Q2 = (400, 240), (425, 380), (190, 230), (110, 230)


def token(name, places, color="blue"):
    """places: {장면: (x, y)}"""
    shown = sorted(places)
    bx, by = places[shown[0]]
    svg = (f'<circle cx="{bx}" cy="{by}" r="18" fill="{C[color][0]}" stroke="#FFFFFF" stroke-width="2.5"/>'
           + a.text(bx, by + 5, name, size=13, anchor="middle", weight="700", color="#FFFFFF"))
    a.add(svg, show=shown, pos={sc: (x - bx, y - by) for sc, (x, y) in places.items()})

token("T1", {2: ROOM, 3: ROOM, 4: ROOM, 5: (425, 372)})
token("T2", {3: Q1, 4: Q1, 5: Q1, 6: ROOM})
token("T3", {3: Q2, 4: Q2, 5: Q2, 6: Q1, 7: ROOM})
token("T2", {7: (440, 372)}, color="red")

# 재진입 표시(장면 ④): 안쪽 synchronized 테두리
a.add(a.rect(340, 196, 120, 88, "none", C["green"][0], rx=10, sw=2, dash="5 3")
      + a.text(400, 278, "안쪽 synchronized", size=10.5, anchor="middle", color=C["green"][0], weight="700"), show=[4])
a.add(a.text(462, 378, "← 나감", size=11.5, color=MUTED, weight="700"), show=[5])
a.add(a.rect(462, 362, 96, 22, C["red"][1], C["red"][0], rx=11, sw=1.2) + a.text(510, 378, "예외로 나감", size=11, anchor="middle", weight="700", color=C["red"][0]), show=[7])

# ── 띠와 해설 ──────────────────────────────────────────────────────────
strip("Object obj = new Object();      // 모든 객체는 모니터(내장 락)를 하나 가져요", [1])
note(["synchronized는 '어떤 객체의 모니터에 들어간다'는 뜻이에요 — 잠그는 대상은 코드가 아니라 객체",
      "모니터 = 주인 한 명만 들어갈 수 있는 방 + 입구의 줄(엔트리 셋) + wait() 대기실(웨이트 셋)",
      "열쇠는 객체마다 하나뿐이에요"], [1])
strip("synchronized (obj) {            // 바이트코드: monitorenter", [2])
note(["T1이 들어가면 주인이 T1이 되고 재진입 횟수가 1이 돼요",
      "주인은 한 번에 한 스레드 — 이 방 안의 코드가 임계 영역이에요(13-05)"], [2], color="green")
strip("synchronized (obj) { … }        // T2, T3: 주인이 있으니 입구에서 대기", [3])
note(["T2와 T3는 엔트리 셋에 줄을 서고 상태는 BLOCKED예요(13-03)",
      "BLOCKED는 interrupt()로도 깨지 않아요 — 락을 얻을 때까지 기다려요(13-04)"], [3], color="red")
strip("synchronized (obj) { helper(); }   void helper() { synchronized (obj) { … } }", [4], size=11.8)
note(["주인이 같은 모니터에 또 들어가면 막히지 않고 횟수만 2로 올라가요 — 재진입(reentrancy)",
      "그래서 synchronized 메서드가 같은 객체의 다른 synchronized 메서드를 불러도, 재귀해도 괜찮아요",
      "실측: synchronized 재귀 1,000단계 정상 · ReentrantLock도 getHoldCount() = 3까지 쌓였어요"], [4], color="green")
strip("}  }                            // monitorexit 두 번 → 횟수 2 → 1 → 0", [5])
note(["블록을 하나 나올 때마다 횟수가 1씩 줄고, 0이 되는 순간 모니터가 풀려요",
      "이때 주인이 쓴 값이 다음에 들어오는 스레드에게 보이도록 보장돼요(happens-before, 13-09)"], [5])
strip("// 줄 서 있던 T2, T3 중 하나가 들어가요", [6])
note(["누가 먼저 들어갈지 자바 명세는 정하지 않아요 — synchronized는 '공정하지 않은' 락이에요",
      "실측(JDK 25): 이번엔 줄 선 순서 0→4대로 들어갔어요. 하지만 막 나간 스레드가 다시 가로챌 수도 있어요",
      "공정 락 ReentrantLock(true)는 순서를 지키는 대신 처리량이 7~12배 떨어졌어요"], [6], color="orange")
strip("monitorexit (정상 경로) · Exception table: any → monitorexit → athrow", [7], size=12)
note(["synchronized 블록 안에서 예외가 나도 javac가 넣은 예외 처리기가 monitorexit를 해요",
      "실측: 예외로 죽은 스레드가 쥐었던 락을 main이 바로 얻었어요 — 락이 새는 일은 없어요",
      "단, 반쯤 고친 상태는 그대로 남아요. 불변식은 예외에도 지켜지게 짜야 해요"], [7], color="red")

# ⑧ 세 개의 방
rooms = a.panel(24, 104, 752, 290)
spec = [(44, "인스턴스 synchronized 메서드", "this의 모니터", "orange", "객체마다 따로"),
        (290, "static synchronized 메서드", "Counter.class의 모니터", "purple", "클래스에 하나"),
        (536, "synchronized (\"LOCK\")", "문자열 \"LOCK\"의 모니터", "red", "JVM 전체가 공유")]
for x, who, mon, color, sub in spec:
    line, fill = C[color]
    rooms += a.text(x + 110, 140, who, size=11.8, anchor="middle", weight="700", mono=who.startswith("synchronized ("))
    rooms += a.rect(x, 154, 220, 120, fill, line, rx=12, sw=1.8)
    rooms += a.text(x + 110, 206, mon, size=12.5, anchor="middle", weight="700", color=line)
    rooms += a.text(x + 110, 232, sub, size=11.5, anchor="middle", color=SUB)
rooms += a.text(400, 306, "실측: 인스턴스 synchronized + static synchronized (200 ms씩) → 202 ms에 같이 끝남 — 서로 막지 않아요", size=12, anchor="middle", color=TEXT)
rooms += a.text(400, 330, "서로 다른 객체 a, b의 synchronized 메서드로 static 필드 증가 → 2,000,000 중 189만~194만", size=12, anchor="middle", color=C["red"][0], weight="700")
rooms += a.text(400, 354, "관계없는 두 클래스가 synchronized (\"LOCK\") → 한쪽이 279 ms 기다림 (같은 문자열 = 같은 객체)", size=12, anchor="middle", color=C["red"][0], weight="700")
a.add(rooms, show=[8])
strip("정리 — 지키려는 상태와 같은 객체를, 모든 접근에서 잠그세요", [8])
note(["static 필드는 클래스 객체로, 인스턴스 필드는 그 인스턴스로 — 지킬 상태와 락의 범위를 맞춰요",
      "문자열 리터럴·박싱된 Integer·Boolean은 JVM 어디서나 같은 객체일 수 있어 락으로 쓰면 안 돼요",
      "가장 안전한 락: private final Object lock = new Object();"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-06_monitor.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
