"""13-14 ThreadLocal — 스레드마다 지도 하나, 약한 키와 강한 값, 풀에서의 누수, 가상 스레드와 ScopedValue"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "스레드마다 따로 든 사물함", "ThreadLocal · ThreadLocalMap · 누수 · ScopedValue",
         "ThreadLocal 변수 하나로 스레드마다 다른 값을 가질 수 있는 건, 값이 ThreadLocal이 아니라 각 Thread 객체 안의 ThreadLocalMap에 들어 있기 때문이에요. "
         "ThreadLocal은 그 지도의 열쇠일 뿐이에요. 지도의 칸은 열쇠를 약한 참조로, 값을 강한 참조로 들고 있어서, 열쇠를 버려도 값은 남을 수 있어요. "
         "스레드 풀의 스레드는 오래 살기 때문에 remove를 하지 않으면 이전 요청의 값이 다음 요청에 보이고 큰 값은 메모리에 계속 남아요. "
         "InheritableThreadLocal은 스레드가 만들어질 때 한 번만 복사돼서 풀에서는 첫 값이 계속 보여요. 가상 스레드가 수만 개면 ThreadLocal 캐시가 그만큼 늘어나고, ScopedValue는 범위가 끝나면 사라지는 대안이에요.",
         scenes=[(4.2, "① 값은 ThreadLocal이 아니라 각 스레드의 지도(ThreadLocalMap)에"),
                 (4.2, "② 지도는 16칸 표 — 열쇠마다 해시가 0x61c88647씩 커져 칸이 고르게 흩어져요"),
                 (4.2, "③ 열쇠(ThreadLocal)를 버리면: 약한 키는 GC가 지우지만 강한 값은 남아요"),
                 (4.0, "④ 남은 값은 나중에 같은 지도를 정리할 때에야 치워져요"),
                 (4.4, "⑤ 스레드 풀: 스레드가 안 죽으니 이전 요청의 값이 다음 요청에 보여요"),
                 (3.8, "⑥ 해결: try { set } finally { remove() }"),
                 (4.2, "⑦ InheritableThreadLocal은 스레드를 만들 때 한 번만 복사돼요"),
                 (4.8, "⑧ 가상 스레드 수만 개 × 캐시 = 메모리 — ScopedValue와 실측")])


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=list(range(1, 9)))

# ── ① 스레드마다 지도 ─────────────────────────────────────────────────
s1 = ""
for k, (name, val, col) in enumerate([("Thread X", "\"XXX\"", "blue"), ("Thread Y", "\"YYY\"", "purple")]):
    x = 44 + k * 412
    s1 += a.rect(x, 124, 300, 186, C[col][1], C[col][0], rx=12, sw=1.8)
    s1 += a.text(x + 16, 148, name + " 객체 (힙)", size=13, weight="700", color=C[col][0])
    s1 += a.text(x + 16, 176, "threadLocals →", size=12, mono=True, weight="700")
    s1 += a.rect(x + 16, 188, 268, 104, "#FFFFFF", C["gray"][0], rx=8, sw=1.3)
    s1 += a.text(x + 28, 210, "ThreadLocalMap", size=12, weight="700", color=MUTED)
    s1 += a.text(x + 28, 240, "키: BUF", size=12.5, mono=True, weight="700", color=C["orange"][0])
    s1 += a.text(x + 140, 240, "값: " + val, size=12.5, mono=True, weight="700")
    s1 += a.text(x + 28, 270, "키: (JDK 내부 것들…)", size=11.5, mono=True, color=MUTED)
s1 += a.rect(330, 326, 140, 40, C["orange"][1], C["orange"][0], rx=8, sw=2)
s1 += a.text(400, 351, "static BUF", size=13, anchor="middle", mono=True, weight="700", color=C["orange"][0])
s1 += a.path_arrow("M 360 324 C 300 300, 200 270, 130 246", "orange", sw=1.6, dash="5 3")
s1 += a.path_arrow("M 440 324 C 500 300, 600 270, 542 246", "orange", sw=1.6, dash="5 3")
s1 += a.text(400, 316, "열쇠로만 쓰임", size=11, anchor="middle", weight="700", color=C["orange"][0])
a.add(s1, show=[1])
strip("static final ThreadLocal<StringBuilder> BUF = ThreadLocal.withInitial(StringBuilder::new);", [1], size=11.6)
note(["BUF.get()은 'Thread.currentThread()의 지도에서 BUF라는 열쇠로 찾기'예요",
      "값은 ThreadLocal 객체가 아니라 각 Thread 객체 안에 있어요 — 그래서 스레드가 죽으면 값도 함께 사라져요",
      "실측: X는 \"XXX\", Y는 \"YYY\", main은 \"mmm\" — 같은 변수, 다른 StringBuilder 세 개"], [1], color="blue")

# ── ②③④ 표 ───────────────────────────────────────────────────────────
slots = [6, 13, 4, 11, 2, 9, 0, 7]
TX, TY, CW = 44, 150, 44


def table(show, filled, stale=None, big=None, title="Thread T의 ThreadLocalMap.table (16칸)"):
    out = a.text(TX, TY - 14, title, size=12, weight="700", color=MUTED)
    for i in range(16):
        x = TX + i * CW
        f = i in filled
        st = stale is not None and i == stale
        col = "red" if st else ("orange" if f else "gray")
        out += a.rect(x + 2, TY, CW - 4, 52, C[col][1] if (f or st) else "#FFFFFF", C[col][0] if (f or st) else "#D6D2C8", rx=5, sw=1.2)
        out += a.text(x + CW / 2, TY + 70, str(i), size=10.5, anchor="middle", color=MUTED)
        if f and not st:
            out += a.text(x + CW / 2, TY + 22, "키", size=10.5, anchor="middle", weight="700", color=C["orange"][0])
            out += a.text(x + CW / 2, TY + 40, "값", size=10.5, anchor="middle", weight="700")
        if st:
            out += a.text(x + CW / 2, TY + 22, "null", size=10, anchor="middle", mono=True, weight="700", color=C["red"][0])
            out += a.text(x + CW / 2, TY + 40, big or "값", size=10, anchor="middle", weight="700", color=C["red"][0])
    a.add(out, show=show)


table([2], set(slots))
a.add(a.text(44, 268, "만든 순서대로 칸 번호:  6 → 13 → 4 → 11 → 2 → 9 → 0 → 7", size=14, mono=True, weight="700")
      + a.text(44, 298, "해시 = 이전 해시 + 0x61c88647 (황금비 × 2³²) — 2의 거듭제곱 크기 표에 겹침 없이 퍼짐", size=12.5, color=SUB)
      + a.text(44, 326, "충돌하면 다음 칸으로(선형 탐사) · 2/3가 차면 표를 두 배로", size=12.5, color=SUB)
      + a.text(44, 354, "Entry extends WeakReference<ThreadLocal<?>> { Object value; }", size=12, mono=True, weight="700", color=C["purple"][0]), show=[2])
strip("ThreadLocalMap: 열쇠(ThreadLocal)는 약한 참조, 값은 강한 참조", [2])
note(["지도는 HashMap이 아니라 열린 주소 방식의 전용 표예요 — 연결 리스트 없이 칸에 바로",
      "실측: 연달아 만든 ThreadLocal의 해시 차이는 정확히 0x61c88647, 16칸에 8개가 6 13 4 11 2 9 0 7로 흩어짐",
      "칸(Entry)은 열쇠를 WeakReference로 들고 있어요 — 열쇠가 버려지면 GC가 지울 수 있게"], [2], color="purple")

table([3], {6}, stale=6, big="32M")
a.add(a.text(44, 268, "big = null;  System.gc();", size=14, mono=True, weight="700")
      + a.text(44, 298, "키(약한 참조)는 수거됨 → 칸의 키가 null", size=12.5, color=C["green"][0], weight="700")
      + a.text(44, 324, "값 32 MiB는 칸이 강하게 붙잡고 있어 그대로 — 아무도 꺼낼 수 없는 값", size=12.5, color=C["red"][0], weight="700")
      + a.text(44, 354, "Thread → threadLocals → table → Entry → value  (스레드가 살아 있는 한)", size=12, mono=True, weight="700", color=SUB), show=[3])
strip("ThreadLocal<byte[]> big = new ThreadLocal<>();  big.set(new byte[32 << 20]);", [3])
note(["실측: 참조를 버리고 GC — '키 수거됨? true', 표에 '키 없는 항목 1 (값 32.0 MiB 남음)', 힙 34.6 MiB 그대로",
      "약한 키는 '열쇠를 잃어버린 칸'을 알아볼 수 있게 해 줄 뿐, 값을 자동으로 치워 주지는 않아요",
      "이게 'ThreadLocal 메모리 누수'의 정체예요 — 값이 크거나 클래스 로더를 붙잡으면 문제가 돼요"], [3], color="red")

table([4], set(range(16)) - {6, 13, 4, 11, 2, 9, 0, 7} | {6}, title="같은 표 — 다른 ThreadLocal 20개를 set한 뒤 (실제로는 64칸으로 커짐)")
a.add(a.text(44, 268, "다른 열쇠로 set·get 한 번:  키 없는 항목 1, 32 MiB 그대로", size=13, weight="700", color=C["red"][0])
      + a.text(44, 298, "새 열쇠 20개를 set:  표가 커지며(rehash) 키 없는 칸을 모두 치움 → 힙 1.6 MiB", size=13, weight="700", color=C["green"][0])
      + a.text(44, 330, "정리는 set·get·remove가 그 근처 칸을 지나갈 때, 또는 표를 키울 때만 일어나요", size=12.5, color=SUB)
      + a.text(44, 354, "→ 언제 치워질지 알 수 없으니 기대지 말고 remove()로 직접 지우세요", size=12.5, weight="700", color=TEXT), show=[4])
strip("expungeStaleEntry() · cleanSomeSlots() · rehash()  — 지나가다 치우기", [4])
note(["ThreadLocalMap은 따로 청소 스레드가 없어요. 다른 ThreadLocal을 쓰다가 '우연히' 치워져요",
      "그래서 ThreadLocal을 많이 쓰지 않는 스레드에서는 키 없는 값이 오래 남아요",
      "확실한 건 두 가지뿐: 스레드가 죽거나, 그 ThreadLocal로 remove()를 부르거나"], [4])

# ── ⑤⑥ 스레드 풀 ─────────────────────────────────────────────────────
for sc in (5, 6):
    out = a.rect(44, 124, 712, 60, C["gray"][1], C["gray"][0], rx=10, sw=1.4)
    out += a.text(60, 150, "pool-1-thread-1", size=12.5, mono=True, weight="700", color=C["blue"][0])
    out += a.text(60, 172, "(풀의 스레드는 요청이 끝나도 죽지 않고 다음 요청을 받아요)", size=11.5, color=SUB)
    reqs = [("요청 1: 로그인", "set(user-2)", "blue"), ("요청 2: 익명", "get() → ?", "red" if sc == 5 else "green"), ("요청 3: 로그인", "set(user-4)", "blue"), ("요청 4: 익명", "get() → ?", "red" if sc == 5 else "green")]
    for k, (t1, t2, col) in enumerate(reqs):
        x = 44 + k * 180
        out += a.rect(x, 204, 168, 64, C[col][1], C[col][0], rx=8, sw=1.4)
        out += a.text(x + 84, 228, t1, size=12, anchor="middle", weight="700")
        res = t2.replace("?", "user-2" if (sc == 5 and k == 1) else ("user-4" if sc == 5 else "null"))
        out += a.text(x + 84, 252, res, size=12, anchor="middle", mono=True, weight="700", color=C[col][0])
        if k < 3:
            out += a.arrow(x + 168, 236, x + 178, 236, "gray", sw=1.4)
    a.add(out, show=[sc])
a.add(a.text(44, 300, "③ 익명 요청 1,000개 중 다른 사용자로 보인 요청: 999개", size=13.5, weight="700", color=C["red"][0])
      + a.text(44, 328, "④ 16 MiB씩 넣은 작업 40개가 끝난 뒤에도 힙 68 MiB 남음 (스레드 4개 × 16 MiB)", size=13.5, weight="700", color=C["red"][0])
      + a.text(44, 356, "  풀을 종료해 스레드가 죽어야 0 MiB", size=12.5, color=SUB), show=[5])
a.add(a.text(44, 300, "③ 익명 요청 1,000개 중 다른 사용자로 보인 요청: 0개", size=13.5, weight="700", color=C["green"][0])
      + a.text(44, 328, "④ 작업 40개가 끝난 뒤 남은 힙 0 MiB", size=13.5, weight="700", color=C["green"][0])
      + a.text(44, 356, "  set한 곳에서 반드시 finally로 지우기 — 필터·인터셉터가 그 자리", size=12.5, color=SUB), show=[6])
strip("CURRENT_USER.set(user);  handle(request);      // remove() 없음", [5])
note(["ThreadLocal의 수명 = 스레드의 수명. 풀의 스레드는 사실상 영원히 살아요",
      "그래서 요청이 끝나도 값이 남아 다음 요청이 그대로 봐요 — 다른 사용자의 권한으로 처리되는 보안 사고",
      "큰 값(버퍼, 캐시)이면 스레드 수 × 값 크기만큼 메모리가 묶여요"], [5], color="red")
strip("CURRENT_USER.set(user);  try { handle(request); } finally { CURRENT_USER.remove(); }", [6], size=11.8)
note(["set과 remove를 같은 곳에서 짝으로 — 예외가 나도 지워지게 finally에서",
      "remove()는 그 칸을 지우고 근처의 키 없는 칸까지 정리해요",
      "set(null)은 칸을 남겨 두니 remove()를 쓰세요"], [6], color="green")

# ── ⑦ InheritableThreadLocal ─────────────────────────────────────────
s7 = ""
for k, rid in enumerate(["req-1", "req-2", "req-3"]):
    y = 132 + k * 78
    s7 += a.rect(44, y, 150, 52, C["blue"][1], C["blue"][0], rx=8, sw=1.4) + a.text(119, y + 32, f"main: {rid}", size=13, anchor="middle", mono=True, weight="700", color=C["blue"][0])
    s7 += a.arrow(198, y + 26, 286, y + 26, "gray", sw=1.6)
    s7 += a.rect(290, y, 210, 52, C["red"][1] if k else C["green"][1], C["red"][0] if k else C["green"][0], rx=8, sw=1.4)
    s7 += a.text(395, y + 22, "풀의 작업이 본 값", size=11.5, anchor="middle", color=SUB)
    s7 += a.text(395, y + 42, "req-1", size=13, anchor="middle", mono=True, weight="700", color=C["red"][0] if k else C["green"][0])
    s7 += a.rect(530, y, 210, 52, C["green"][1], C["green"][0], rx=8, sw=1.4)
    s7 += a.text(635, y + 22, "새 스레드가 본 값", size=11.5, anchor="middle", color=SUB)
    s7 += a.text(635, y + 42, rid, size=13, anchor="middle", mono=True, weight="700", color=C["green"][0])
s7 += a.text(395, 370, "풀 스레드는 req-1 때 만들어져 그때 복사됨", size=11.5, anchor="middle", weight="700", color=C["red"][0])
a.add(s7, show=[7])
strip("static final InheritableThreadLocal<String> REQUEST_ID = new InheritableThreadLocal<>();", [7], size=11.8)
note(["InheritableThreadLocal은 Thread 생성자에서 부모의 값을 한 번 복사해요 — 작업을 넘길 때가 아니라",
      "풀의 스레드는 첫 작업 때 만들어져 그때의 값을 계속 들고 있어요(실측: req-2, req-3 때도 req-1)",
      "작업마다 문맥을 넘기려면 작업을 감싸 직접 복사하거나, ScopedValue·구조적 동시성을 쓰세요"], [7], color="red")

# ── ⑧ 가상 스레드와 ScopedValue ──────────────────────────────────────
s8 = a.text(44, 134, "실측 (JDK 25, 2코어)", size=12, weight="700", color=MUTED)
rows = [("가상 스레드 1만 개 × ThreadLocal 16 KiB 버퍼 캐시", "힙 +179.3 MiB", "red"),
        ("가상 스레드 1만 개 × 쓸 때 만들고 버리기", "힙 +16.2 MiB", "green"),
        ("값 읽기 1억 번 — static 필드", "0.04 ns/번", "gray"),
        ("                    ThreadLocal.get()", "1.96 ns/번", "gray"),
        ("                    ScopedValue.get()", "0.11 ns/번", "green"),
        ("ScopedValue.where(V, x).run(…) 뒤 V.isBound()", "false — 범위가 끝나면 사라짐", "green")]
for k, (what, res, color) in enumerate(rows):
    y = 166 + k * 36
    s8 += a.text(44, y, what.replace(" ", NB) if what.startswith(" ") else what, size=12.5, weight="700" if not what.startswith(" ") else None, color=TEXT)
    s8 += a.text(756, y, res, size=12.5, anchor="end", weight="700", color=C[color][0] if color != "gray" else TEXT)
a.add(s8, show=[8])
strip("ScopedValue.where(USER, alice).run(() -> handle(request));     // JDK 25 정식", [8], size=12)
note(["ThreadLocal을 '스레드마다 하나씩 재사용하는 캐시'로 쓰는 건 스레드가 적을 때의 기법이에요",
      "가상 스레드는 요청마다 새로 만드니 캐시가 재사용되지 않고, 수만 개면 그만큼 메모리만 늘어요",
      "요청 문맥 전달엔 ScopedValue: 바꿀 수 없고, 범위가 끝나면 사라지고, 읽기도 빨라요"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "13-14_threadlocal.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
