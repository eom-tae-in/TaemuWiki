"""14-20 하드웨어와 동시성 — 캐시 계층, 캐시 줄, MESI, 거짓 공유, @Contended"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "코어 사이를 오가는 64바이트", "cache line · MESI · false sharing",
         "CPU는 메모리를 바이트가 아니라 64바이트짜리 캐시 줄 단위로 가져와 코어마다의 캐시에 둬요. 가까운 캐시일수록 빠르고(L1 약 1.8 ns, 메모리 약 150 ns), "
         "여러 코어가 같은 줄을 들고 있을 때는 MESI 같은 캐시 일관성 프로토콜이 '쓰려면 남의 사본을 무효로 만들고 독점해야 한다'는 규칙으로 값을 맞춰요. "
         "그래서 서로 다른 변수라도 같은 캐시 줄에 있으면, 두 코어가 번갈아 쓸 때마다 줄이 코어 사이를 왕복해 느려져요. 이게 거짓 공유예요. "
         "변수 사이를 64바이트 이상 띄우거나 @Contended로 떼어 놓으면 사라져요.",
         scenes=[(4.4, "① 메모리 계층: 가까울수록 빠르고 작아요"),
                 (4.2, "② 캐시 줄: 한 바이트를 읽어도 64바이트를 통째로"),
                 (4.8, "③ MESI: 쓰려면 남의 사본을 무효로 만들고 독점해야 해요"),
                 (4.6, "④ 거짓 공유: 다른 변수인데 같은 줄이라 줄이 왕복해요"),
                 (4.4, "⑤ 해결: 64바이트 넘게 띄우기 — @Contended"),
                 (4.4, "⑥ 저장 버퍼가 가려 줄 때와 못 가릴 때"),
                 (4.6, "⑦ JDK가 이미 쓰고 있는 곳과 실무 요령")])

ALL = list(range(1, 8))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def core_box(x, y, name, show, state=None, state_color="gray", w=300):
    line, fill = C["gray"]
    out = a.rect(x, y, w, 120, "#FFFFFF", line, rx=10, sw=1.6) + a.text(x + 14, y + 22, name, size=12.5, weight="700", color=MUTED)
    out += a.text(x + 14, y + 44, "L1 캐시", size=11, color=SUB)
    a.add(out, show=show)


def line_box(x, y, label, color, show, state=None, w=272):
    line, fill = C[color]
    out = a.rect(x, y, w, 40, fill, line, rx=7, sw=1.6)
    cells = 8
    for k in range(cells):
        out += a.rect(x + 6 + k * ((w - 12) / cells), y + 6, (w - 12) / cells - 3, 28, "#FFFFFF", line, rx=3, sw=0.8)
    lw = len(label) * 8.5 + 16
    out += a.rect(x + w / 2 - lw / 2, y + 9, lw, 22, "#FFFFFF", line, rx=5, sw=1.0)
    out += a.text(x + w / 2, y + 25, label, size=11.5, anchor="middle", weight="700", color=line)
    if state:
        out += a.badge(x + w - 30, y - 26, state, color, size=12)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① 계층 ──────────────────────────────────────────────────────────
levels = [("레지스터", "참고", "1 ns 미만", 120, "green"), ("L1 (코어마다 48 KiB)", "16~32 KiB 무작위 읽기", "1.8 ns", 200, "green"),
          ("L2 (코어마다 2 MiB)", "256 KiB~2 MiB", "5~11 ns", 290, "blue"), ("L3 (코어들이 공유)", "8 MiB", "34 ns", 400, "purple"),
          ("메모리(DRAM)", "64~256 MiB", "136~151 ns", 560, "red")]
for k, (n, ws, lat, w, col) in enumerate(levels):
    y = 128 + k * 48
    line, fill = C[col]
    x = 400 - w / 2
    a.add(a.rect(x, y, w, 38, fill, line, rx=8, sw=1.4) + a.text(400, y + 17, n, size=12, anchor="middle", weight="700", color=line)
          + a.text(400, y + 32, ws + " · " + lat, size=10.5, anchor="middle", color=SUB), show=[1])
a.add(a.text(400, 380, "실측: 무작위 포인터 따라가기의 한 번 읽기 지연 (이 VM의 L3는 호스트 값으로 보여요)", size=11, anchor="middle", color=MUTED), show=[1])

# ── ② 캐시 줄 ────────────────────────────────────────────────────────
line_box(48, 140, "캐시 줄 하나 = 64바이트 = int 16개 = long 8개", "orange", [2], w=420)
a.add(a.text(490, 156, "int 하나를 읽어도", size=12, color=TEXT) + a.text(490, 176, "줄 전체가 캐시로 와요", size=12, weight="700", color=C["orange"][0]), show=[2])
rows2 = [("간격 1 (4바이트)", "6,710만 칸", "73.7 ms", "1.10 ns"), ("간격 4 (16바이트)", "1,680만 칸", "46.1 ms", "2.75 ns"),
         ("간격 16 (64바이트)", "419만 칸", "27.4 ms", "6.53 ns"), ("간격 64 (256바이트)", "105만 칸", "12.0 ms", "11.47 ns"),
         ("간격 128 (512바이트)", "52만 칸", "6.2 ms", "11.85 ns")]
t2 = a.text(48, 216, "256 MiB 배열을 간격 k로 건너뛰며 읽기", size=11.5, weight="700", color=MUTED)
t2 += a.text(300, 216, "읽은 칸", size=11, color=MUTED) + a.text(440, 216, "전체", size=11, color=MUTED) + a.text(560, 216, "한 칸당", size=11, color=MUTED)
for k, (s, n, tot, per) in enumerate(rows2):
    y = 238 + k * 22
    t2 += a.text(48, y, s, size=11.5, color=TEXT) + a.text(300, y, n, size=11.5, mono=True, color=SUB) + a.text(440, y, tot, size=11.5, mono=True, color=SUB) + a.text(560, y, per, size=11.5, mono=True, weight="700", color=C["orange"][0])
a.add(t2, show=[2])
a.add(a.text(48, 368, "칸을 16분의 1만 읽어도 시간은 37%만 줄었어요 — 비용은 '칸'이 아니라 '줄'에서 나와요", size=11.5, weight="700"), show=[2])

# ── ③ MESI ─────────────────────────────────────────────────────────
core_box(48, 124, "코어 1", [3, 4, 5]); core_box(452, 124, "코어 2", [3, 4, 5])
line_box(62, 176, "x = 7", "green", [3], state="M")
line_box(466, 176, "x = 5 (낡음)", "gray", [3], state="I")
a.add(a.text(400, 270, "코어 1이 x에 쓰려면: 다른 코어의 사본을 무효(I)로 만들고 → 자기 것은 수정됨(M)", size=11.8, anchor="middle", weight="700"), show=[3])
mesi = [("M", "Modified", "나만 가졌고, 메모리와 다름(내가 고침)", "green"), ("E", "Exclusive", "나만 가졌고, 메모리와 같음", "blue"),
        ("S", "Shared", "여럿이 읽기 전용으로 가짐", "purple"), ("I", "Invalid", "무효 — 쓰려면/읽으려면 다시 가져와야", "gray")]
for k, (s, n, d, col) in enumerate(mesi):
    y = 290 + k * 22
    a.add(a.text(70, y + 6, s, size=12.5, weight="700", color=C[col][0], mono=True) + a.text(96, y + 6, n, size=11.5, weight="700", color=TEXT)
          + a.text(200, y + 6, d, size=11.5, color=SUB), show=[3])

# ── ④ 거짓 공유 ────────────────────────────────────────────────────
line_box(62, 176, "a  b", "red", [4], state="M ⇄ I")
line_box(466, 176, "a  b", "red", [4], state="I ⇄ M")
a.add(a.text(80, 240, "코어 1은 a만 고침", size=11.5, color=C["blue"][0], weight="700") + a.text(484, 240, "코어 2는 b만 고침", size=11.5, color=C["purple"][0], weight="700"), show=[4])
a.add(a.path_arrow("M 340 190 C 380 160, 420 160, 460 190", "red", sw=2.2) + a.path_arrow("M 460 206 C 420 236, 380 236, 340 206", "red", sw=2.2), show=[4])
a.add(a.text(400, 272, "같은 줄이라 쓸 때마다 상대 사본을 무효로 → 줄이 계속 왕복", size=12, anchor="middle", weight="700", color=C["red"][0])
      + a.text(400, 300, "실측(getAndAdd 5천만 번씩): 스레드 하나 334 ms", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 322, "arr[0]·arr[1](8바이트 떨어짐) 1,592 ms  vs  arr[0]·arr[16](128바이트) 325 ms", size=12, anchor="middle", weight="700")
      + a.text(400, 346, "공유하는 데이터가 하나도 없는데 4.9배 느려요", size=11.5, anchor="middle", color=C["red"][0]), show=[4])

# ── ⑤ @Contended ───────────────────────────────────────────────────
line_box(62, 176, "a  (빈칸…)", "green", [5], state="M")
line_box(466, 176, "b  (빈칸…)", "green", [5], state="M")
t5 = a.text(48, 286, "class Plain  { volatile long a; volatile long b; }", size=11.5, mono=True, color=TEXT)
t5 += a.text(500, 286, "a@16 · b@24 → 2,309 ms", size=11.5, mono=True, weight="700", color=C["red"][0])
t5 += a.text(48, 310, "class Padded { @Contended volatile long a; @Contended volatile long b; }", size=11.5, mono=True, color=TEXT)
t5 += a.text(560, 334, "a@144 · b@280 → 501 ms", size=11.5, mono=True, weight="700", color=C["green"][0])
t5 += a.text(48, 334, "(volatile ++ 5천만 번씩, -XX:-RestrictContended)", size=11, color=MUTED)
t5 += a.text(48, 364, "대가: 객체 크기 32바이트 → 288바이트 (앞뒤 128바이트씩 빈칸)", size=11.5, weight="700", color=C["orange"][0])
a.add(t5, show=[5])

# ── ⑥ 저장 버퍼 ───────────────────────────────────────────────────
rows6 = [("getAndAdd (lock xadd)", "334", "1,592", "325", "red"), ("getOpaque + setOpaque (울타리 없음)", "213", "143", "131", "green")]
t6 = a.text(48, 134, "같은 실험, 쓰는 방식만 다르게 (ms)", size=12, weight="700", color=MUTED)
t6 += a.text(340, 160, "스레드 하나", size=11.5, anchor="middle", color=MUTED) + a.text(470, 160, "같은 줄(8 B)", size=11.5, anchor="middle", color=MUTED) + a.text(610, 160, "다른 줄(128 B)", size=11.5, anchor="middle", color=MUTED)
for k, (n, s1, s2, s3, col) in enumerate(rows6):
    y = 188 + k * 30
    t6 += a.text(48, y, n, size=12, color=TEXT) + a.text(340, y, s1, size=12.5, anchor="middle", mono=True) + a.text(470, y, s2, size=12.5, anchor="middle", mono=True, weight="700", color=C[col][0]) + a.text(610, y, s3, size=12.5, anchor="middle", mono=True)
t6 += a.text(48, 268, "울타리 없는 쓰기는 저장 버퍼(store buffer)에 쌓아 두고 계속 달려서, 줄이 왕복하는 비용이 가려졌어요", size=11.5, color=TEXT)
t6 += a.text(48, 290, "lock 접두어 명령(CAS·getAndAdd·volatile 쓰기 뒤의 울타리)은 저장 버퍼를 비우고 줄을 독점해야 해서 다 드러나요", size=11.5, color=TEXT)
t6 += a.text(48, 318, "→ 동시성 코드의 공유 변수는 대부분 volatile·원자적이라, 거짓 공유가 그대로 비용이 돼요", size=11.8, weight="700", color=C["red"][0])
t6 += a.text(48, 346, "(13-09의 SB 리트머스에서 본 '저장 버퍼 재정렬'과 같은 장치예요)", size=11, color=MUTED)
a.add(t6, show=[6])

# ── ⑦ JDK에서 ─────────────────────────────────────────────────────
uses = [("Striped64.Cell", "LongAdder의 칸 (14-10)"), ("ConcurrentHashMap.CounterCell", "size() 칸 (14-11)"),
        ("ForkJoinPool.WorkQueue", "top·phase 등 주인이 고치는 필드 (14-14)"), ("Exchanger", "소거 무대의 칸 (14-13)"), ("SubmissionPublisher", "구독자 버퍼 (14-19)")]
t7 = a.text(48, 132, "JDK 25 java.util.concurrent에서 @Contended를 쓰는 곳", size=12, weight="700", color=MUTED)
for k, (n, d) in enumerate(uses):
    y = 158 + k * 24
    t7 += a.text(64, y, n, size=11.8, mono=True, weight="700", color=C["purple"][0]) + a.text(330, y, d, size=11.5, color=SUB)
t7 += a.text(48, 296, "사용자 코드의 @Contended는 기본적으로 무시돼요(RestrictContended=true) — JDK 내부 전용", size=11.5, color=TEXT)
t7 += a.text(48, 318, "직접 띄우려면: long 필드 7~15개로 손 패딩 · 스레드마다 다른 객체 · LongAdder 같은 도구 쓰기", size=11.5, color=TEXT)
t7 += a.text(48, 346, "Thread.onSpinWait() → x86의 pause 명령 — 바쁜 대기가 옆 하이퍼스레드와 버스를 덜 괴롭혀요", size=11.5, color=SUB)
a.add(t7, show=[7])

strip("$ cat /sys/devices/system/cpu/cpu0/cache/index*/coherency_line_size  → 64", [1, 2], size=12)
strip("코어가 쓰기 전: Read-For-Ownership(RFO) → 다른 코어 사본 Invalidate", [3])
strip("long[] arr = new long[64];  스레드1: arr[0]++  스레드2: arr[1]++", [4])
strip("@jdk.internal.vm.annotation.Contended  (-XX:ContendedPaddingWidth=128)", [5], size=12)
strip("getAndAdd = lock xadd · setOpaque = 평범한 mov", [6])
strip("instruct onspinwait() %{ … __ pause(); %}   // x86.ad", [7], size=12)

note(["CPU는 메모리를 기다리는 동안 수백 개의 명령을 실행할 수 있어요 — 그래서 캐시가 있어요",
      "작업 집합(자주 만지는 데이터)이 캐시에 들어가면 빠르고, 넘치면 메모리 속도로 떨어져요",
      "무작위로 흩어진 객체를 따라가는 코드(연결 리스트, 트리)는 이 지연을 그대로 맞아요"], [1])
note(["메모리와 캐시 사이를 오가는 최소 단위가 64바이트 캐시 줄이에요",
      "연달아 읽으면 한 줄에서 16개를 공짜로 얻고, 하드웨어 미리 가져오기(prefetch)도 도와요",
      "배열이 연결 리스트보다 빠른 이유, 객체를 작게·붙여 두라는 조언이 여기서 나와요(10-06)"], [2], color="orange")
note(["여러 코어가 같은 주소를 캐시에 들고 있어도 값이 어긋나지 않게 하는 게 캐시 일관성 프로토콜",
      "쓰기 전에 '독점권'을 얻어야 해요(RFO) — 다른 코어의 사본은 무효가 돼요",
      "그래서 여러 코어가 같은 줄에 번갈아 쓰면 그 줄이 코어 사이를 계속 오가요(14-10의 CAS 다툼)"], [3], color="purple")
note(["거짓 공유(false sharing) = 논리적으로 공유하지 않는데 같은 캐시 줄이라 일관성 비용을 무는 것",
      "배열의 이웃 칸, 한 객체 안의 붙은 필드에 서로 다른 스레드가 쓰면 생겨요",
      "코드만 봐서는 안 보여요 — 프로파일러(perf c2c 등)나 측정으로 찾아요"], [4], color="red")
note(["변수 사이를 64바이트(인접 줄 미리 가져오기까지 고려하면 128바이트) 이상 띄우면 사라져요",
      "@Contended는 그 필드 앞뒤에 빈칸을 넣어 다른 줄에 놓이게 해요 — 4.6배 빨라졌어요",
      "대신 메모리를 9배 썼어요 — 진짜로 여러 스레드가 마구 쓰는 필드에만"], [5], color="green")
note(["거짓 공유의 비용은 '쓰기 방식'에 따라 크게 달랐어요",
      "울타리 없는 평범한 쓰기는 저장 버퍼가 줄 왕복을 숨겨 줬지만, 원자적·volatile 쓰기는 못 숨겨요",
      "동시성 코드의 핫 필드는 거의 다 후자라, 거짓 공유를 의심할 가치가 있어요"], [6], color="yellow")
note(["LongAdder, ConcurrentHashMap, ForkJoinPool은 이미 @Contended로 거짓 공유를 막아 두었어요",
      "직접 만든 고성능 카운터·큐·링 버퍼(LMAX Disruptor 등)는 손 패딩을 써요",
      "대부분의 애플리케이션 코드는 걱정할 필요 없어요 — 측정에서 보일 때만"], [7], color="purple")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-20_hw.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
