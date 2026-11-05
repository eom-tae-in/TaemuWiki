"""12-10 논블로킹 I/O와 Selector — 연결마다 스레드 vs 스레드 하나가 준비된 채널만 처리하는 이벤트 루프"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "스레드 하나로 연결 여러 개", "블로킹 · Selector · 이벤트 루프",
         "블로킹 방식은 연결마다 스레드를 하나씩 두고, 스레드는 read()에서 데이터가 올 때까지 잠들어요. "
         "논블로킹 방식은 채널을 Selector에 등록해 두고, 이벤트 루프 스레드 하나가 select()로 커널(epoll)에 기다림을 맡겨요. "
         "데이터가 도착한 채널의 키만 selectedKeys에 들어오고, 스레드는 키를 꺼내고 지우고 처리한 뒤 다시 select()로 돌아가요. "
         "키를 지우지 않거나 OP_WRITE를 늘 켜 두면 헛일을 하고, 루프 안에서 느린 일을 하면 모든 연결이 기다려요. "
         "실측에서 동시 연결 1,000개에 블로킹은 스레드 1,011개와 메모리 113~122 MiB 증가, Selector는 스레드 11개와 22 MiB 증가였어요.",
         scenes=[(4.0, "① 블로킹: 연결마다 스레드 하나 — 대부분은 기다리기만"),
                 (3.8, "② 논블로킹 채널을 Selector에 등록 (관심사: OP_READ)"),
                 (3.8, "③ select(): 준비된 게 없으면 스레드 하나가 커널에서 잠들어요"),
                 (3.8, "④ 데이터 도착 → 준비된 키만 selectedKeys로"),
                 (3.8, "⑤ 꺼내고 → 지우고 → 처리 (B)"),
                 (3.8, "⑥ D도 처리하고 다시 select() — 이것이 이벤트 루프"),
                 (4.4, "⑦ 함정: 키를 안 지우면 · OP_WRITE를 늘 켜 두면"),
                 (4.2, "⑧ 함정: 이벤트 루프를 막으면 모두가 기다려요"),
                 (4.8, "⑨ 실측: 동시 연결 1,000개, 세 가지 서버")])

MAIN = list(range(1, 9))   # 채널 열이 보이는 장면
NIO = list(range(2, 9))    # Selector와 이벤트 루프가 보이는 장면
CY = [156, 202, 248, 294, 340]
NAMES = "ABCDE"


def strip(code, show, size=12.2):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def group(states):
    """{장면: 값} → {값: [장면들]}"""
    out = {}
    for sc, v in states.items():
        out.setdefault(v, []).append(sc)
    return out


# ── 왼쪽: 채널(연결) 다섯 개 ───────────────────────────────────────────
a.add(a.panel(24, 104, 220, 290, "채널 = 연결 하나"), show=MAIN)
chan = {i: {} for i in range(5)}
for sc in MAIN:
    for i in range(5):
        chan[i][sc] = ("gray", "조용함")
chan[2][1] = ("yellow", "데이터 옴")
for i in (1, 3):
    chan[i][4] = ("yellow", "데이터 도착")
chan[1][5] = ("green", "에코 완료")
chan[3][5] = ("yellow", "데이터 도착")
chan[1][6] = chan[3][6] = ("green", "에코 완료")
chan[1][7] = ("red", "읽을 것 없음")
chan[2][8] = ("red", "느린 요청")
chan[3][8] = ("yellow", "빠른 요청 대기")
for i in range(5):
    for (color, state), scenes in group(chan[i]).items():
        line, fill = C[color]
        y = CY[i]
        out = a.rect(40, y, 188, 36, fill, line, rx=7, sw=1.4)
        out += a.text(52, y + 23, f"채널 {NAMES[i]}", size=12.5, weight="700")
        out += a.text(218, y + 23, state, size=11.2, anchor="end", color=line if color != "gray" else MUTED, weight="700")
        a.add(out, show=scenes)

# ── ① 블로킹: 연결마다 스레드 ──────────────────────────────────────────
blk = a.panel(262, 104, 514, 290, "연결마다 스레드 하나 (블로킹 I/O)")
for i in range(5):
    y = CY[i]
    busy = i == 2
    line, fill = C["green" if busy else "gray"]
    blk += a.arrow(230, y + 18, 296, y + 18, "green" if busy else "gray", sw=1.6)
    blk += a.rect(300, y, 460, 36, fill, line, rx=7, sw=1.4)
    blk += a.text(314, y + 23, f"스레드 {i + 1}", size=12.5, weight="700", color=C["blue"][0])
    blk += a.text(386, y + 23, "깨어나 read → write 처리 중" if busy else "in.read() 대기 중 — 잠듦 (스택 할당된 채로)", size=11.8,
                  color=TEXT if busy else MUTED, weight="700" if busy else None)
a.add(blk, show=[1])
strip("while (true) { Socket s = server.accept();  new Thread(() -> echo(s)).start(); }   // echo: read → write", [1], size=11.8)
note(["블로킹: 스레드 하나가 연결 하나를 맡아 read()에서 데이터가 올 때까지 잠들어요",
      "연결 1,000개 = 스레드 1,000개. 그중 대부분은 아무 일 없이 기다리기만 해요.",
      "실습 ②: 연결 1,000개에 JVM 스레드 1,011개, 메모리(RSS) +113~122 MiB"], [1])

# ── 가운데: Selector ─────────────────────────────────────────────────
a.add(a.panel(262, 104, 260, 290, "Selector")
      + a.text(276, 146, "keys() — 등록된 키", size=11.2, color=MUTED, weight="700")
      + a.text(400, 146, "selectedKeys()", size=11.2, color=MUTED, weight="700")
      + f'<line x1="392" y1="134" x2="392" y2="384" stroke="#E7E3DA" stroke-width="1.2"/>', show=NIO)
for i in range(5):
    y = CY[i]
    a.add(a.rect(276, y + 4, 108, 28, C["gray"][1], C["gray"][0], rx=6, sw=1.2)
          + a.text(330, y + 23, f"{NAMES[i]} · OP_READ", size=11, anchor="middle", mono=True), show=NIO)
    a.add(f'<line x1="228" y1="{y + 18}" x2="276" y2="{y + 18}" stroke="#C9C4B8" stroke-width="1.2" stroke-dasharray="3 3"/>', show=list(range(3, 9)))
    a.add(a.arrow(230, y + 18, 272, y + 18, "blue", sw=1.8), show=[2])


def sel_chip(i, text, color, show):
    line, fill = C[color]
    y = CY[i]
    a.add(a.rect(400, y + 4, 112, 28, fill, line, rx=6, sw=1.4)
          + a.text(456, y + 23, text, size=11, anchor="middle", weight="700", color=TEXT), show=show)


sel_chip(1, "B · 읽기 준비", "yellow", [4])
sel_chip(3, "D · 읽기 준비", "yellow", [4, 5])
sel_chip(1, "B · 그대로 남음", "red", [7])
a.add(a.text(456, 262, "(비어 있음)", size=11.2, anchor="middle", color=MUTED), show=[2, 3, 6])
a.add(a.text(456, 252, "D의 키는 다음", size=11, anchor="middle", color=C["red"][0], weight="700")
      + a.text(456, 270, "select()까지 못 들어와요", size=11, anchor="middle", color=C["red"][0], weight="700"), show=[8])

# ── 오른쪽: 이벤트 루프 스레드 ──────────────────────────────────────────
a.add(a.panel(540, 104, 236, 290, "이벤트 루프 스레드 (1개)"), show=NIO)
th = {2: ("gray", "등록만 — 아직 select 전"), 3: ("blue", "select() — 커널에서 잠듦"), 4: ("yellow", "깨어남: select() = 2"),
      5: ("green", "B 처리: read → write"), 6: ("blue", "D 처리 → 다시 select()"), 7: ("red", "B를 또 처리 — 헛일"),
      8: ("red", "C 처리 중… 300 ms")}
for (color, state), scenes in group(th).items():
    line, fill = C[color]
    a.add(a.rect(556, 134, 204, 54, fill, line, rx=8, sw=1.6)
          + a.text(568, 155, "nio-event-loop", size=11.5, mono=True, color=C["blue"][0], weight="700")
          + a.text(568, 177, state, size=12, weight="700", color=TEXT), show=scenes)
STEPS = ["① select() — 준비될 때까지", "② it.next() — 키 꺼내기", "③ it.remove() — 키 지우기", "④ read / write — 처리"]
SY = [204, 246, 288, 330]
for k, s in enumerate(STEPS):
    a.add(a.rect(556, SY[k], 196, 30, "#FFFFFF", "#D6D2C8", rx=15, sw=1.2)
          + a.text(570, SY[k] + 20, s, size=11.5, color=TEXT), show=NIO)
a.add(a.rect(556, SY[2], 196, 30, C["red"][1], C["red"][0], rx=15, sw=1.6)
      + a.text(570, SY[2] + 20, "③ it.remove() — 빠뜨림!", size=11.5, color=C["red"][0], weight="700"), show=[7])
a.add(a.path_arrow("M 752 345 C 772 345, 772 219, 756 219", "gray", sw=1.6), show=NIO)
a.add(a.rect(553, SY[0] - 3, 202, 36, "none", C["yellow"][0], rx=18, sw=3), show=[3, 4, 5, 6, 7],
      pos={3: (0, 0), 4: (0, 0), 5: (0, SY[3] - SY[0]), 6: (0, 0), 7: (0, SY[3] - SY[0])})
a.add(a.rect(553, SY[3] - 3, 202, 36, "none", C["red"][0], rx=18, sw=3), show=[8])

# ── 장면별 코드 띠와 해설 ──────────────────────────────────────────────
strip("ch.configureBlocking(false);   SelectionKey key = ch.register(selector, SelectionKey.OP_READ);", [2])
note(["논블로킹 채널을 Selector에 등록하며 '무엇을 기다리는지(관심사)'를 알려요",
      "OP_ACCEPT 새 연결 · OP_CONNECT 연결 완료 · OP_READ 읽을 거리 · OP_WRITE 쓸 자리",
      "등록 결과가 SelectionKey예요 — 채널 · Selector · 관심사 · 첨부 객체를 묶은 표"], [2], color="blue")
strip("int n = selector.select();   // 준비된 채널이 생길 때까지 잠들어요", [3])
note(["준비된 채널이 없으면 이벤트 루프 스레드가 커널(리눅스 epoll_wait)에서 잠들어요",
      "기다림을 스레드 1,000개가 나눠 맡는 대신 커널 하나가 대신 맡아요 — CPU는 거의 0",
      "실습 ⑤: 다른 스레드가 selector.wakeup()을 부르면 0.24~0.28 ms 만에 깨어나요"], [3])
strip("int n = selector.select();   // n = 2   →   selector.selectedKeys() = { B, D }", [4])
note(["B와 D에 데이터가 도착 → 커널이 '준비된 것만' 골라 알려 줘요",
      "select()는 새로 준비된 키 개수(2)를 돌려주고, 그 키들이 selectedKeys에 들어가요",
      "1,000개를 하나하나 확인하지 않아요 — epoll은 준비된 목록만 넘겨줘요"], [4], color="yellow")
strip("var it = selector.selectedKeys().iterator();   key = it.next();   it.remove();   handle(key);", [5], size=11.6)
note(["준비된 키를 하나 꺼내고(it.next) → 바로 지우고(it.remove) → 처리해요",
      "B에는 이미 데이터가 와 있으니 논블로킹 read가 있는 만큼 읽고 바로 돌아와요",
      "selectedKeys는 Selector가 비워 주지 않아요 — 지우는 건 내 코드의 책임이에요"], [5], color="green")
strip("while (true) { selector.select();  for (it ...) { it.remove(); handle(key); } }   // 처음으로", [6], size=11.6)
note(["D도 처리하면 selectedKeys가 비고 다시 select()로 — 이것이 이벤트 루프예요",
      "스레드 하나가 '준비된 일'만 쉬지 않고 처리하니 연결 수천 개도 감당해요",
      "실습 ②: 같은 1,000 연결에 JVM 스레드 11개, RSS +22 MiB (블로킹은 +113~122)"], [6], color="blue")
strip("for (SelectionKey key : selector.selectedKeys()) handle(key);   // ✗ 지우지 않음", [7])
note(["함정 ① it.remove()를 빠뜨리면 처리한 키가 selectedKeys에 그대로 남아요",
      "다음 바퀴에 select()가 0을 돌려줘도 B를 또 처리 — 실습 ③: accept 5번 중 4번이 null",
      "함정 ② OP_WRITE를 늘 켜 두면 소켓은 거의 늘 '쓸 수 있음' → 0.2초에 262,451번 헛깨어남"], [7], color="red")
strip("if (key.isReadable()) { slowWork(); }   // ✗ 이벤트 루프 안에서 300 ms", [8])
note(["함정 ③ 이벤트 루프 안에서 오래 걸리는 일(DB 호출, sleep, 큰 계산)을 하면",
      "그동안 다른 모든 연결이 줄을 서요 — 실습 ⑥: 빠른 요청 응답이 0 ms → 290 ms",
      "느린 일은 다른 스레드(풀)로 넘기세요. Netty의 첫 규칙 '이벤트 루프를 막지 마라'"], [8], color="red")

# ── ⑨ 실측 차트 ─────────────────────────────────────────────────────
chart = a.panel(24, 104, 752, 290)
chart += a.text(44, 134, "에코 서버", size=12, weight="700", color=MUTED)
chart += a.text(236, 134, "연결 1,000개 동안 JVM 스레드 수", size=12, weight="700", color=C["blue"][0])
chart += a.text(520, 134, "메모리 증가 (RSS)", size=12, weight="700", color=C["orange"][0])
rows = [("연결마다 플랫폼 스레드", "red", 1011, "1,011개", 117.5, "+113~122 MiB"),
        ("Selector 스레드 1개", "green", 11, "11개", 22, "+22 MiB"),
        ("연결마다 가상 스레드", "blue", 10, "10개", 34.5, "+34~35 MiB")]
for k, (name, color, thr, thr_s, rss, rss_s) in enumerate(rows):
    y = 160 + k * 62
    line, fill = C[color]
    chart += a.text(44, y + 18, name, size=12.5, weight="700")
    tw = max(3, thr / 1011 * 190)
    chart += a.rect(236, y, tw, 26, fill, line, rx=4, sw=1.4)
    chart += a.text(236 + tw + 8, y + 18, thr_s, size=12, mono=True, weight="700")
    rw = rss / 120 * 140
    chart += a.rect(520, y, rw, 26, fill, line, rx=4, sw=1.4)
    chart += a.text(520 + rw + 8, y + 18, rss_s, size=12, mono=True, weight="700")
chart += f'<line x1="44" y1="350" x2="756" y2="350" stroke="#E7E3DA" stroke-width="1.2"/>'
chart += a.text(44, 374, "64바이트 × 20번 왕복을 끝낸 시간: 플랫폼 323~391 ms · Selector 369~406 ms · 가상 351~416 ms (비슷해요)", size=12, color=SUB)
a.add(chart, show=[9])
strip("정리 — 기다림은 커널(epoll)에 맡기고, 스레드는 준비된 일만", [9])
note(["속도는 셋이 비슷했어요 — 차이는 '기다리는 데 드는 비용'(스레드·메모리)에서 나요",
      "Selector: 가장 가볍지만 코드가 상태 기계가 돼요(부분 읽기·쓰기, 연결별 버퍼 관리)",
      "가상 스레드: 블로킹 코드 그대로인데, JDK가 안에서 epoll을 대신 써 줘요(14-15)"], [9], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-10_selector.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
