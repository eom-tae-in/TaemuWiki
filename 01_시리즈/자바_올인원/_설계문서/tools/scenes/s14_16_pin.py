"""14-16 가상 스레드 심화 — 고정(pinning): 내려가지 못하는 가상 스레드"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "내려가지 못하는 가상 스레드", "pinning · JEP 491",
         "가상 스레드는 기다릴 때 스택 프레임을 힙으로 옮기고 운반 스레드에서 내려와요. 그런데 스택에 JVM이 옮길 수 없는 프레임(네이티브 코드, 클래스 초기화 같은 JVM 내부 호출)이 있으면 "
         "내려가지 못하고 운반 스레드를 붙잡은 채 기다려요. 이를 고정(pinning)이라 해요. 자바 21~23에서는 synchronized 안에서 기다려도 고정됐는데, 모니터의 주인이 운반 스레드로 기록됐기 때문이에요. "
         "자바 24(JEP 491)부터는 모니터를 가상 스레드가 직접 소유해 synchronized와 wait에서도 내려갈 수 있어요. 고정은 처리량을 떨어뜨리고, 고정된 채 다른 가상 스레드를 기다리면 교착까지 만들어요. JFR의 jdk.VirtualThreadPinned 이벤트로 찾을 수 있어요.",
         scenes=[(4.2, "① 보통의 가상 스레드: 기다리면 프레임을 힙으로 옮기고 내려가요"),
                 (4.6, "② 고정: 옮길 수 없는 프레임이 있으면 운반 스레드를 붙잡은 채 기다려요"),
                 (4.6, "③ 자바 21~23의 synchronized: 모니터 주인이 운반 스레드라 못 내려갔어요"),
                 (4.4, "④ 자바 24(JEP 491): 모니터를 가상 스레드가 소유 → synchronized에서도 내려감"),
                 (4.6, "⑤ JDK 25에서 실측한 고정 여부"),
                 (4.4, "⑥ 고정의 대가: 50 ms가 2.5초로"),
                 (4.6, "⑦ 고정된 채 기다리면 교착 — B가 A를 풀어 줄 차례가 오지 않아요"),
                 (4.6, "⑧ 찾는 법: JFR jdk.VirtualThreadPinned와 JSON 스레드 덤프")])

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


def stack(x, y, frames, show, label, color="blue", bad=None):
    """frames: 위에서 아래로"""
    out = a.text(x, y - 8, label, size=11.5, weight="700", color=C[color][0])
    for k, f in enumerate(frames):
        col = "red" if bad is not None and k in bad else color
        line, fill = C[col]
        out += a.rect(x, y + k * 30, 220, 26, fill, line, rx=5, sw=1.2) + a.text(x + 10, y + k * 30 + 17.5, f, size=11, mono=True, color=line, weight="700")
    a.add(out, show=show)


def vt(x, y, name, color, show, w=60):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 28, fill, line, rx=14, sw=1.5) + a.text(x + w / 2, y + 18.5, name, size=11, anchor="middle", weight="700", color=line), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 보통 ──────────────────────────────────────────────────────────
stack(48, 136, ["Thread.sleep", "callService", "handle", "run"], [1], "V1의 스택 (운반 스레드 위)")
a.add(a.path_arrow("M 272 190 C 340 190, 380 190, 440 190", "orange", sw=2), show=[1])
stack(450, 136, ["Thread.sleep", "callService", "handle", "run"], [1], "힙의 StackChunk", color="orange")
a.add(a.text(48, 296, "모든 프레임이 자바 프레임 → JVM이 통째로 힙으로 복사할 수 있어요", size=12, weight="700")
      + a.text(48, 320, "운반 스레드는 비고, 다른 가상 스레드가 올라타요 (실측: B가 50~60 ms에 바로 실행)", size=11.5, color=SUB), show=[1])

# ── ② 고정 ──────────────────────────────────────────────────────────
stack(48, 136, ["Thread.sleep", "Comparator.cmp", "qsort (C 코드)", "callNative", "run"], [2], "V1의 스택", bad={2})
a.add(a.rect(320, 136, 160, 70, "#FFFFFF", C["red"][0], rx=10, sw=2) + a.text(400, 166, "운반 스레드", size=12, anchor="middle", weight="700", color=C["red"][0])
      + a.text(400, 188, "V1이 붙잡음 🔒", size=11.5, anchor="middle", color=C["red"][0]), show=[2])
vt(520, 150, "V2", "purple", [2]); vt(590, 150, "V3", "purple", [2]); vt(660, 150, "V4", "purple", [2])
a.add(a.text(520, 200, "운반 스레드가 빌 때까지 대기", size=11.5, color=C["purple"][0]), show=[2])
a.add(a.text(48, 312, "C 코드의 프레임에는 스택 주소를 가리키는 날포인터가 있을 수 있어서 다른 곳으로 옮길 수 없어요", size=11.8, color=TEXT)
      + a.text(48, 334, "→ 가상 스레드는 내려가지 못하고, 운영체제 수준에서 운반 스레드째로 잠들어요", size=11.8, weight="700", color=C["red"][0])
      + a.text(48, 358, "클래스 초기화(<clinit>)처럼 JVM 내부 호출이 스택에 있을 때도 마찬가지", size=11.5, color=SUB), show=[2])

# ── ③ 자바 21~23 synchronized ───────────────────────────────────────
stack(48, 136, ["Thread.sleep", "synchronized (lock) { … }", "handle", "run"], [3], "V1의 스택 (자바 21~23)", bad={1})
a.add(a.rect(320, 136, 200, 90, "#FFFFFF", C["gray"][0], rx=10, sw=1.5)
      + a.text(420, 158, "lock의 모니터", size=12, anchor="middle", weight="700", color=MUTED)
      + a.text(420, 182, "주인 = 운반 스레드", size=11.5, anchor="middle", color=C["red"][0], weight="700")
      + a.text(420, 204, "(잠금 기록도 운반 스택에)", size=10.5, anchor="middle", color=SUB), show=[3])
a.add(a.text(48, 290, "JVM은 모니터의 주인을 '운영체제 스레드(= 운반 스레드)'로 기록했어요", size=11.8, color=TEXT)
      + a.text(48, 312, "가상 스레드가 내려가면 운반 스레드가 다른 가상 스레드를 실행하며 남의 락을 쥔 꼴이 돼요", size=11.8, color=TEXT)
      + a.text(48, 336, "그래서 synchronized 안에서 기다리면 고정 — 'synchronized 대신 ReentrantLock을 쓰라'는 조언의 이유", size=11.8, weight="700", color=C["red"][0])
      + a.text(48, 360, "(실측 버전은 25라 재현은 못 했어요 — JEP 491의 설명)", size=11, color=MUTED), show=[3])

# ── ④ JEP 491 ──────────────────────────────────────────────────────
stack(48, 136, ["Thread.sleep", "synchronized (lock) { … }", "handle", "run"], [4], "V1의 스택 (자바 24+)", color="green")
a.add(a.rect(320, 136, 200, 90, "#FFFFFF", C["green"][0], rx=10, sw=1.5)
      + a.text(420, 158, "lock의 모니터", size=12, anchor="middle", weight="700", color=MUTED)
      + a.text(420, 182, "주인 = 가상 스레드 V1", size=11.5, anchor="middle", color=C["green"][0], weight="700")
      + a.text(420, 204, "(운반 스레드와 무관)", size=10.5, anchor="middle", color=SUB), show=[4])
a.add(a.text(540, 160, "→ 내려갈 수 있음", size=12, weight="700", color=C["green"][0])
      + a.text(540, 184, "Object.wait()도", size=11.5, color=C["green"][0]), show=[4])
a.add(a.text(48, 290, "모니터 주인을 가상 스레드로 기록하도록 HotSpot을 고쳤어요", size=11.8, color=TEXT)
      + a.text(48, 312, "synchronized 진입을 기다리는 가상 스레드도 내려가서 기다려요(상태 BLOCKED)", size=11.8, color=TEXT)
      + a.text(48, 336, "실측(JDK 25): synchronized 안 sleep · wait 모두 B가 50 ms에 실행 → 고정 아님", size=11.8, weight="700", color=C["green"][0])
      + a.text(48, 360, "jdk.tracePinnedThreads 속성은 없어졌어요(설정해도 효과 없음)", size=11.5, color=SUB), show=[4])

# ── ⑤ 표 ───────────────────────────────────────────────────────────
rows5 = [("Thread.sleep", "60 ms", "내려감", "green"), ("synchronized 안에서 sleep", "50 ms", "내려감", "green"),
         ("synchronized 안에서 wait", "50 ms", "내려감", "green"), ("ReentrantLock 안에서 sleep", "50 ms", "내려감", "green"),
         ("클래스 초기화(static 블록) 안에서 sleep", "300 ms", "고정", "red"), ("네이티브 콜백 안에서 sleep", "301 ms", "고정", "red"),
         ("FIFO 파일 read (FileInputStream)", "302 ms", "고정", "red")]
a.add(a.text(48, 128, "운반 스레드 1개 · A가 300 ms 막히는 동안 50 ms에 시작한 B의 실행 시각", size=11.5, weight="700", color=MUTED), show=[5])
for k, (s, t, r, col) in enumerate(rows5):
    y = 138 + k * 34
    line, fill = C[col]
    a.add(a.rect(48, y, 704, 28, fill, line, rx=6, sw=1.1) + a.text(62, y + 19, s, size=12, color=TEXT)
          + a.text(560, y + 19, "B " + t, size=12, mono=True, color=line, weight="700") + a.text(740, y + 19, r, size=12, anchor="end", weight="700", color=line), show=[5])

# ── ⑥ 대가 ─────────────────────────────────────────────────────────
a.add(a.text(48, 134, "가상 스레드 100개가 각자 50 ms 기다리기 (운반 스레드 2개)", size=12.5, weight="700"), show=[6])
for k, (s, v, w, col) in enumerate([("synchronized 안에서 sleep(50)", "61 ms", 14, "green"), ("네이티브 콜백 안에서 sleep(50)", "2,525 ms", 500, "red")]):
    y = 160 + k * 60
    line, fill = C[col]
    a.add(a.text(48, y + 14, s, size=12, color=TEXT) + a.rect(48, y + 22, w, 26, fill, line, rx=5, sw=1.2)
          + a.text(48 + w + 10, y + 40, v, size=13, weight="700", color=line), show=[6])
a.add(a.text(48, 312, "고정되면 운반 스레드 2개가 한 번에 2명씩만 기다려 줘요: 100 × 50 ms ÷ 2 = 2,500 ms", size=11.8, color=TEXT)
      + a.text(48, 336, "고정이 없으면 100명이 한꺼번에 기다려요 — 41배 차이", size=11.8, weight="700", color=C["red"][0])
      + a.text(48, 360, "가상 스레드로 바꿨는데 처리량이 안 늘면 제일 먼저 고정을 의심하세요", size=11.5, color=SUB), show=[6])

# ── ⑦ 교착 ─────────────────────────────────────────────────────────
a.add(a.rect(48, 136, 230, 90, C["red"][1], C["red"][0], rx=10, sw=1.6) + a.text(163, 160, "A (고정됨)", size=12.5, anchor="middle", weight="700", color=C["red"][0])
      + a.text(163, 184, "네이티브 콜백 안에서", size=11, anchor="middle", color=TEXT) + a.text(163, 204, "latch.await()", size=11, anchor="middle", mono=True, color=TEXT), show=[7])
a.add(a.rect(320, 150, 160, 60, "#FFFFFF", C["red"][0], rx=10, sw=2) + a.text(400, 176, "운반 스레드 1개", size=12, anchor="middle", weight="700", color=C["red"][0])
      + a.text(400, 196, "A가 붙잡음", size=11, anchor="middle", color=C["red"][0]), show=[7])
a.add(a.rect(522, 136, 230, 90, C["purple"][1], C["purple"][0], rx=10, sw=1.6) + a.text(637, 160, "B (대기열)", size=12.5, anchor="middle", weight="700", color=C["purple"][0])
      + a.text(637, 184, "latch.countDown()", size=11, anchor="middle", mono=True, color=TEXT) + a.text(637, 204, "하려면 운반 스레드가 필요", size=11, anchor="middle", color=TEXT), show=[7])
a.add(a.path_arrow("M 637 228 C 600 300, 220 300, 170 228", "red", sw=1.8, dash="5 3"), show=[7])
a.add(a.text(400, 250, "A는 B를 기다리고, B는 A가 놓아 줄 운반 스레드를 기다림", size=11.5, anchor="middle", color=C["red"][0], weight="700"), show=[7])
a.add(a.text(48, 312, "실측: A는 2초 시간 초과(2,007 ms), B는 A가 포기한 2,007 ms에야 실행", size=11.8, weight="700", color=C["red"][0])
      + a.text(48, 336, "같은 일을 네이티브 콜백 밖에서 하면 52 ms에 래치 열림", size=11.8, color=C["green"][0])
      + a.text(48, 360, "시간 제한이 없었다면 영원히 멈췄을 거예요 — 운반 스레드 수만큼 고정되면 앱 전체가 멈춰요", size=11.5, color=SUB), show=[7])

# ── ⑧ 찾기 ─────────────────────────────────────────────────────────
t8 = a.text(48, 132, "JFR 이벤트 jdk.VirtualThreadPinned (기본 기준 20 ms)", size=12.5, weight="700")
t8 += a.text(64, 156, "120 ms · pinnedReason=\"VM call to PinDemo$SlowInit2.<clinit> on stack\"", size=11, mono=True, color=SUB)
t8 += a.text(64, 176, "120 ms · pinnedReason=\"Native or VM frame on stack\" · blockingOperation=\"LockSupport.park\"", size=11, mono=True, color=SUB)
t8 += a.text(64, 196, "synchronized 안의 sleep(120)은 이벤트 없음 (고정 아님)", size=11, color=C["green"][0])
t8 += a.text(48, 232, "스레드 덤프 — 가상 스레드 1,000개가 기다릴 때", size=12.5, weight="700")
t8 += a.text(64, 256, "ThreadMXBean.dumpAllThreads → 13개 (플랫폼 스레드만, 가상 스레드는 안 나옴)", size=11.5, color=SUB)
t8 += a.text(64, 276, "JSON 스레드 덤프(jcmd Thread.dump_to_file -format=json과 같은 형식) → \"virtual\": true 1,000개 (1.3 MiB)", size=11.5, color=SUB)
t8 += a.text(64, 296, "{ \"virtual\": true, \"name\": \"\", \"state\": \"WAITING\", \"parkBlocker\": { …CountDownLatch$Sync… } }", size=10.5, mono=True, color=SUB)
a.add(t8, show=[8])

strip("Continuation.yield() 실패 → parkOnCarrierThread()", [1, 2], size=12)
strip("synchronized (lock) { Thread.sleep(…) }   // 자바 21~23: 고정", [3])
strip("synchronized (lock) { Thread.sleep(…) }   // 자바 24+: 내려감 (JEP 491)", [4])
strip("-Djdk.virtualThreadScheduler.parallelism=1 -Djdk.virtualThreadScheduler.maxPoolSize=1", [5], size=11.6)
strip("try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { 100 × submit }", [6])
strip("A: viaNative(() -> latch.await(2, SECONDS))   B: latch.countDown()", [7])
strip("java -XX:StartFlightRecording … · jfr print --events jdk.VirtualThreadPinned", [8], size=12)

note(["가상 스레드가 싼 이유는 '기다릴 때 운반 스레드를 놓아 준다'는 한 가지예요",
      "놓아 주려면 스택의 모든 프레임을 힙으로 옮길 수 있어야 해요",
      "자바 코드의 프레임은 JVM이 구조를 알아서 옮길 수 있어요"], [1], color="green")
note(["고정(pinning) = 가상 스레드가 기다리는 동안 운반 스레드를 붙잡는 상태",
      "고정 자체는 버그가 아니에요 — 짧으면 괜찮고, 길고 잦으면 처리량이 무너져요",
      "고정된 가상 스레드는 그 시간 동안 플랫폼 스레드처럼 동작한다고 보면 돼요"], [2], color="red")
note(["자바 21의 가상 스레드에서 가장 흔한 고정 원인이 synchronized였어요",
      "JDBC 드라이버·라이브러리 곳곳의 synchronized가 문제였고, ReentrantLock으로 바꾸는 패치가 쏟아졌어요",
      "Object.wait()는 고정에 더해 보상용 운반 스레드를 하나 더 만들었어요"], [3], color="red")
note(["자바 24부터는 synchronized를 일부러 ReentrantLock으로 바꿀 이유가 사라졌어요",
      "기능이 필요하면(시간 제한, 공정성, Condition 여러 개) 그때 ReentrantLock을 고르면 돼요(14-07)",
      "자바 21 LTS를 쓰는 동안은 여전히 synchronized 고정을 조심해야 해요"], [4], color="green")
note(["남은 고정: 네이티브 프레임(JNI·FFM 콜백), 클래스 초기화, 일부 파일 I/O",
      "클래스 초기화의 고정은 static 블록에서 오래 기다리지 않으면 대부분 문제없어요",
      "파일 I/O는 보통 짧지만, 느린 네트워크 파일 시스템·FIFO라면 운반 스레드를 오래 붙잡아요"], [5])
note(["운반 스레드 수(코어 수)가 곧 '동시에 고정될 수 있는 수'의 한계예요",
      "고정된 동안엔 그 운반 스레드에 다른 가상 스레드가 올라탈 수 없어요",
      "외부 호출을 네이티브 라이브러리로 하거나 오래 걸리는 static 초기화를 피하세요"], [6], color="red")
note(["고정 + 다른 가상 스레드를 기다림 = 운반 스레드 수만큼 쌓이면 교착",
      "특히 운반 스레드가 적은 컨테이너(1~2코어)에서 쉽게 터져요",
      "고정될 수 있는 구간 안에서는 다른 가상 스레드의 일을 기다리지 마세요"], [7], color="red")
note(["JFR은 운영 중에도 켜 둘 수 있을 만큼 가벼워요 — 고정 이벤트에 이유와 스택이 함께 남아요",
      "가상 스레드는 기존 jstack·ThreadMXBean에 다 나오지 않아요 → JSON 스레드 덤프를 쓰세요",
      "JSON 덤프는 실행기별로 묶여(container) 나와서 수십만 개도 구조적으로 볼 수 있어요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-16_pin.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
