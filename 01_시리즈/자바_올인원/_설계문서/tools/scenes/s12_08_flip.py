"""12-08 NIO 핵심: Buffer와 Channel — position·limit·capacity가 put → flip → get → compact → clear로 움직이는 모습"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "ByteBuffer의 세 표시", "position · limit · capacity · flip",
         "8칸짜리 ByteBuffer에서 position(다음에 읽거나 쓸 칸), limit(여기까지만), capacity(전체 칸 수)가 움직이는 모습이에요. "
         "put은 position을 앞으로 밀고, flip은 limit을 지금 position으로 옮기고 position을 0으로 되돌려 쓰기에서 읽기로 바꿔요. "
         "get은 다시 position을 밀고, compact는 덜 읽은 바이트를 앞으로 옮긴 뒤 이어서 쓸 수 있게 하고, clear는 내용은 그대로 둔 채 표시만 처음으로 되돌려요. "
         "flip을 잊고 채널에 쓰면 position부터 limit까지, 즉 비어 있는 뒤쪽 칸을 보내게 돼요.",
         scenes=[(3.0, "① allocate(8): 빈 칸 8개 — position 0, limit 8"),
                 (3.0, "② put(a), put(b), put(c): 쓸 때마다 position이 한 칸씩"),
                 (3.4, "③ flip(): limit = position, position = 0 — 쓰기 → 읽기"),
                 (3.0, "④ get(), get(): 읽은 만큼 position이 가요"),
                 (3.6, "⑤ compact(): 덜 읽은 c를 맨 앞으로, 이어서 쓰기"),
                 (3.0, "⑥ put(d), put(e): c 뒤에 이어서"),
                 (3.4, "⑦ flip() 후 channel.write(buf): position부터 limit까지 보내요"),
                 (3.4, "⑧ clear(): 내용은 그대로, 표시만 처음으로"),
                 (4.2, "⑨ flip을 잊으면: position~limit = 빈 뒤쪽 칸을 보내요")])

N, CW, GAP = 8, 64, 6
X0, CY, CH = 120, 196, 56
STEP = CW + GAP


def cx(i):
    return X0 + i * STEP


def strip(code, show):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=13, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=402):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


# 칸 테두리와 번호(항상)
frame = ""
for i in range(N):
    frame += a.rect(cx(i), CY, CW, CH, "#FFFFFF", "#D6D2C8", rx=8, sw=1.3)
    frame += a.text(cx(i) + CW / 2, CY + CH + 20, str(i), size=11.5, anchor="middle", color=MUTED, mono=True)
frame += a.text(cx(N) - GAP + 8, CY + CH / 2 + 5, "capacity 8", size=12, color=MUTED, weight="700")
a.static(frame)

# [position, limit) 범위 강조 — 장면마다
P = {1: 0, 2: 3, 3: 0, 4: 2, 5: 1, 6: 3, 7: 3, 8: 0, 9: 3}
L = {1: 8, 2: 8, 3: 3, 4: 3, 5: 8, 6: 8, 7: 3, 8: 8, 9: 8}
for s in range(1, 10):
    p, l = P[s], L[s]
    if l > p:
        col = "red" if s == 9 else "yellow"
        line, fill = C[col]
        a.add(a.rect(cx(p) - 3, CY - 6, (l - p) * STEP - GAP + 6, CH + 12, "none", line, rx=10, sw=2.2, dash="6 4"), show=[s])
        label = {1: "쓸 수 있는 칸", 2: "남은 칸", 3: "읽을 칸", 4: "남은 칸", 5: "쓸 수 있는 칸", 6: "남은 칸", 8: "다시 쓸 칸", 9: "write가 보내는 범위"}[s]
        a.add(a.text(cx(p) + ((l - p) * STEP - GAP) / 2, CY + CH + 40, f"{label} = remaining {l - p}", size=12, anchor="middle", color=line, weight="700"), show=[s])
    else:
        a.add(a.text(cx(4) - GAP / 2, CY + CH + 40, "remaining 0 — 다 보냄", size=12, anchor="middle", color=C["green"][0], weight="700"), show=[s])


def cell(i, ch, show, style="normal"):
    if style == "normal":
        line, fill, tc = C["blue"][0], C["blue"][1], TEXT
    elif style == "read":
        line, fill, tc = "#D6D2C8", "#F3F1EC", MUTED
    elif style == "stale":
        line, fill, tc = "#D6D2C8", "#F3F1EC", "#B8B2A6"
    else:  # sent
        line, fill, tc = C["green"][0], C["green"][1], TEXT
    a.add(a.rect(cx(i) + 2, CY + 2, CW - 4, CH - 4, fill, line, rx=7, sw=1.3) + a.text(cx(i) + CW / 2, CY + CH / 2 + 7, ch, size=20, anchor="middle", mono=True, color=tc, weight="700"), show=show)


for i, ch in enumerate("abc"):
    cell(i, ch, [2, 3, 9])
cell(0, "a", [4], "read"); cell(1, "b", [4], "read"); cell(2, "c", [4])
cell(0, "c", [5, 6]); cell(1, "b", [5], "stale"); cell(2, "c", [5], "stale")
cell(1, "d", [6]); cell(2, "e", [6])
for i, ch in enumerate("cde"):
    cell(i, ch, [7], "sent")
    cell(i, ch, [8], "stale")

# position(위) · limit(아래) 표시 — 장면마다 미끄러져 움직여요
def marker(name, color, top):
    line, fill = C[color]
    x = cx(0) - GAP / 2
    if top:
        y = CY - 14
        tri = f'<path d="M {x - 8} {y - 12} L {x + 8} {y - 12} L {x} {y} z" fill="{line}"/>'
        txt = a.text(x, y - 18, name, size=12.5, anchor="middle", color=line, weight="700", mono=True)
    else:
        y = CY + CH + 52
        tri = f'<path d="M {x - 8} {y + 12} L {x + 8} {y + 12} L {x} {y} z" fill="{line}"/>'
        txt = a.text(x, y + 30, name, size=12.5, anchor="middle", color=line, weight="700", mono=True)
    return tri + txt + f'<line x1="{x}" y1="{CY - 6 if top else CY + CH + 6}" x2="{x}" y2="{y if top else y}" stroke="{line}" stroke-width="2"/>'


a.add(marker("position", "blue", True), pos={s: (P[s] * STEP, 0) for s in P})
a.add(marker("limit", "orange", False), pos={s: (L[s] * STEP, 0) for s in L})

# 상태 줄
for s in range(1, 10):
    a.add(a.text(400, 376, f"position={P[s]}  limit={L[s]}  capacity=8  remaining={L[s] - P[s]}".replace(" ", NB), size=13, anchor="middle", mono=True, weight="700", color=SUB), show=[s])

# 채널 상자(⑦⑨)
a.add(a.rect(560, 112, 216, 30, C["gray"][1], C["gray"][0], rx=8) + a.text(668, 132, "FileChannel / SocketChannel", size=11.5, anchor="middle", weight="700"), show=[7, 9])

strip("ByteBuffer buf = ByteBuffer.allocate(8);", [1])
note(["버퍼는 칸이 정해진 배열 + 표시 세 개예요",
      "position: 다음에 읽거나 쓸 칸 · limit: 여기 앞까지만 · capacity: 전체 칸 수(바뀌지 않아요)",
      "늘  0 ≤ position ≤ limit ≤ capacity — 읽고 쓰는 범위는 [position, limit)이에요."], [1])

strip("buf.put((byte) 'a').put((byte) 'b').put((byte) 'c');", [2])
note(["상대 위치 put은 position 칸에 쓰고 position을 한 칸 밀어요",
      "남은 칸(remaining = limit − position)이 0이면 BufferOverflowException이에요."], [2])

strip("buf.flip();      // limit = position; position = 0;", [3])
note(["flip은 \"다 썼으니 이제 읽자\"예요 — 쓴 데까지(3)를 limit으로, 읽기는 처음부터",
      "채널에서 read로 채운 뒤에도, 채널에 write하기 전에도 반드시 flip해요.",
      "버퍼에는 \"읽기 모드·쓰기 모드\" 구분이 따로 없어요. 표시를 옮겨 모드를 흉내 낼 뿐이에요."], [3], color="yellow")

strip("char x = (char) buf.get(), y = (char) buf.get();   // a, b", [4])
note(["get도 position 칸을 읽고 한 칸 밀어요 — 이제 남은 건 c 하나",
      "limit에 닿으면 BufferUnderflowException. get(i)·put(i, x)처럼 위치를 주는 판은 표시를 안 움직여요."], [4])

strip("buf.compact();   // 남은 [position, limit)를 0으로 복사, position = 남은 수, limit = capacity", [5])
note(["덜 읽은 c를 맨 앞으로 옮기고, 그 뒤부터 다시 쓸 수 있게 해요",
      "1·2번 칸의 b, c는 지워지지 않고 남아 있지만, 다음 쓰기가 덮어써요(회색).",
      "read → flip → write → compact를 반복하면 덜 보낸 바이트를 잃지 않고 이어 갈 수 있어요(실습 ②)."], [5], color="yellow")

strip("buf.put((byte) 'd').put((byte) 'e');", [6])
note(["compact 뒤라서 c 다음 칸부터 이어서 써요",
      "만약 compact 대신 clear를 했다면 c를 잃었을 거예요(덮어씀)."], [6])

strip("buf.flip();  int n = channel.write(buf);   // n = 3", [7])
a.add(a.path_arrow(f"M {cx(1) + CW / 2} {CY - 8} C {cx(2)} 150, 520, 140, 556, 128", "green", sw=2.2), show=[7])
note(["write는 [position, limit)를 보내고 보낸 만큼 position을 밀어요",
      "소켓은 한 번에 다 못 보낼 수 있어요 — remaining이 0이 될 때까지 반복하거나 compact로 남겨 둬요(12-10)."], [7], color="green")

strip("buf.clear();     // position = 0; limit = capacity;  (내용은 그대로!)", [8])
note(["clear는 \"버퍼를 비운다\"가 아니라 표시만 처음으로 되돌려요",
      "c, d, e는 그대로 남아 있지만 이제 의미 없는 값 — 다음 read가 덮어써요.",
      "다음 read 전에 clear(또는 compact)를 잊으면 남은 칸이 0이라 read가 계속 0을 돌려줘요(실습 ②)."], [8])

strip("buf.put(…);  channel.write(buf);   // ⚠️ flip을 잊음", [9])
a.add(a.path_arrow(f"M {cx(5) + CW / 2} {CY - 8} C {cx(5) + 40} 160, 640, 160, 668, 144", "red", sw=2.2), show=[9])
note(["flip을 잊으면 position(3)부터 limit(8)까지 — 쓰지도 않은 빈칸 5개를 보내요",
      "실습 ②: 파일에서 11바이트를 읽고 flip 없이 쓰자, 내용 대신 0이 5바이트 쓰였어요.",
      "\"채운 다음엔 flip, 비운 다음엔 clear·compact\" — NIO 버퍼 코드에서 가장 흔한 실수가 이 짝을 잊는 거예요."], [9], color="red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-08_flip.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
