"""12-09 메모리 맵 파일과 제로 카피 — read+write의 복사 4번 vs transferTo(sendfile)의 사용자 공간 건너뛰기 vs 메모리 맵"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "복사를 줄이는 두 가지 길", "read+write · transferTo(sendfile) · mmap",
         "파일을 소켓으로 보낼 때 read와 write를 쓰면 데이터가 디스크에서 페이지 캐시로, 페이지 캐시에서 사용자 버퍼로, 사용자 버퍼에서 소켓 버퍼로, "
         "소켓 버퍼에서 네트워크 카드로 네 번 옮겨지고 사용자 모드와 커널 모드를 네 번 오가요. transferTo는 리눅스에서 sendfile 시스템 콜 하나로 "
         "커널 안에서 페이지 캐시를 소켓 버퍼로 넘겨 사용자 공간을 건너뛰어요. 메모리 맵은 페이지 캐시를 프로세스 주소 공간에 겹쳐 놓아 read 없이 "
         "읽게 해 줘요. 실측에서 256 MiB를 보낼 때 write는 4113번, sendfile은 1번이었어요.",
         scenes=[(3.2, "① 파일을 소켓으로: read()로 읽고 write()로 쓰는 전통적인 방법"),
                 (3.0, "② read: 디스크 → 페이지 캐시 (DMA 복사 1)"),
                 (3.2, "③ read: 페이지 캐시 → 사용자 버퍼 (CPU 복사 2)"),
                 (3.2, "④ write: 사용자 버퍼 → 소켓 버퍼 (CPU 복사 3)"),
                 (3.6, "⑤ 소켓 버퍼 → 네트워크 카드 (DMA 복사 4) — 덩어리마다 반복"),
                 (3.8, "⑥ transferTo = sendfile: 사용자 공간을 건너뛰어요"),
                 (3.8, "⑦ 메모리 맵: 페이지 캐시를 내 주소 공간에 겹쳐 놓기"),
                 (4.4, "⑧ 실측 — 언제 무엇이 이기나")])

LAYER = list(range(1, 8))
UY, KY, HY = 104, 210, 330
a.add(a.panel(24, UY, 752, 94, "사용자 공간 — JVM"), show=LAYER)
a.add(a.panel(24, KY, 752, 108, "커널 공간"), show=LAYER)
a.add(a.panel(24, HY, 752, 62) + a.text(400, HY + 37, "하드웨어", size=12.5, anchor="middle", color=MUTED, weight="700"), show=LAYER)


def box(x, y, w, h, color, title, sub=None, show=LAYER, dim=False):
    line, fill = C[color]
    out = a.rect(x, y, w, h, "#F3F1EC" if dim else fill, "#D6D2C8" if dim else line, rx=8, sw=1.4)
    out += a.text(x + w / 2, y + (20 if sub else h / 2 + 5), title, size=12.5, anchor="middle", weight="700", color=MUTED if dim else TEXT)
    if sub:
        out += a.text(x + w / 2, y + 38, sub, size=11, anchor="middle", color=MUTED if dim else SUB, mono=True)
    a.add(out, show=show)


# 상자들
box(300, 128, 200, 52, "orange", "자바 byte[] / 버퍼", "64 KiB씩", show=[1, 2, 3, 4, 5])
box(300, 128, 200, 52, "orange", "자바 byte[] / 버퍼", "안 거침", show=[6], dim=True)
box(60, 238, 200, 58, "green", "페이지 캐시", "파일 내용 (12-01)")
box(540, 238, 200, 58, "blue", "소켓 버퍼", "보낼 바이트", show=[1, 2, 3, 4, 5, 6])
box(540, 238, 200, 58, "blue", "소켓 버퍼", "write 때만", show=[7], dim=True)
box(60, 344, 200, 40, "gray", "디스크")
box(540, 344, 200, 40, "gray", "네트워크 카드", show=[1, 2, 3, 4, 5, 6])
box(540, 344, 200, 40, "gray", "네트워크 카드", show=[7], dim=True)

# 시스템 콜 경계
a.add(f'<line x1="24" y1="{KY - 6}" x2="776" y2="{KY - 6}" stroke="{C["yellow"][0]}" stroke-width="1.4" stroke-dasharray="6 4"/>', show=LAYER)


def strip(code, show, size=12.5):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def label(x, y, s, color, show, anchor="start"):
    a.add(a.rect(x - (4 if anchor == "start" else 4 + len(s) * 6.6), y - 14, len(s) * 6.6 + 8, 19, "#FFFFFF", None, rx=4)
          + a.text(x, y, s, size=11.5, color=C[color][0], weight="700", anchor=anchor), show=show)


# 복사 화살표 — 장면이 지나도 남겨 둠(누적)
dma1 = a.arrow(160, 342, 160, 300, "green", sw=2.4)
cpu2 = a.path_arrow("M 262 252 C 290 230, 280 190, 298 172", "red", sw=2.4)
cpu3 = a.path_arrow("M 502 172 C 520 190, 510 230, 538 252", "red", sw=2.4)
dma4 = a.arrow(640, 298, 640, 342, "green", sw=2.4)
a.add(dma1, show=[2, 3, 4, 5]); label(168, 326, "① DMA", "green", [2, 3, 4, 5])
a.add(cpu2, show=[3, 4, 5]); label(214, 196, "② CPU", "red", [3, 4, 5])
a.add(cpu3, show=[4, 5]); label(516, 196, "③ CPU", "red", [4, 5])
a.add(dma4, show=[5]); label(648, 326, "④ DMA", "green", [5])

strip("byte[] buf = new byte[65536];  while ((n = in.read(buf)) != -1) out.write(buf, 0, n);", [1, 2, 3, 4, 5], size=11.8)
note(["파일 → 소켓 전송은 웹 서버의 정적 파일, 파일 다운로드, 로그 전송에서 매일 일어나요",
      "자바 코드는 데이터를 들여다보지도 않고 그대로 넘겨요. 그런데도 데이터는 사용자 공간까지 올라왔다가 내려가요.",
      "실습 ⑦: 256 MiB를 64 KiB씩 보내니 write 시스템 콜이 4,113번이었어요."], [1])
note(["read 시스템 콜 — 모드 전환 1번(사용자 → 커널)",
      "페이지 캐시에 없으면 디스크 컨트롤러가 RAM으로 옮겨요(DMA, CPU가 거의 안 씀). 있으면 이 단계는 건너뛰어요."], [2], color="green")
note(["커널이 페이지 캐시 → 사용자 버퍼로 복사하고 돌아와요 — 모드 전환 2번째",
      "CPU가 바이트를 직접 옮기는 복사예요. 자바 byte[]라면 C 버퍼를 거쳐 한 번 더(12-01)."], [3], color="red")
note(["write 시스템 콜 — 모드 전환 3번째. 사용자 버퍼 → 커널의 소켓 버퍼로 CPU 복사",
      "방금 커널에서 받아 온 바이트를 그대로 다시 커널에 돌려주는 셈이에요."], [4], color="red")
note(["소켓 버퍼 → 네트워크 카드는 DMA, write가 돌아오며 모드 전환 4번째",
      "덩어리 하나에 복사 4번(그중 CPU 2번) + 모드 전환 4번 — 256 MiB면 이걸 4,096번 반복해요.",
      "CPU 복사 두 번은 데이터를 바꾸지도 않으면서 CPU와 메모리 대역폭, CPU 캐시를 써요."], [5], color="yellow")

# ⑥ sendfile
a.add(a.arrow(160, 342, 160, 300, "green", sw=2.4), show=[6]); label(168, 326, "① DMA", "green", [6])
a.add(a.arrow(262, 266, 536, 266, "red", sw=2.4), show=[6]); label(400, 258, "② 커널 안에서 복사(또는 위치 정보만)", "red", [6], anchor="middle")
a.add(a.arrow(640, 298, 640, 342, "green", sw=2.4), show=[6]); label(648, 326, "③ DMA", "green", [6])
strip("fileChannel.transferTo(position, count, socketChannel);   // 리눅스: sendfile(2)", [6])
note(["transferTo는 \"이 파일의 이 범위를 저 소켓으로\"를 커널에 한 번에 부탁해요 — 시스템 콜 sendfile 1번",
      "데이터가 사용자 공간으로 올라오지 않아 CPU 복사가 하나 줄고, 모드 전환은 2번이에요.",
      "네트워크 카드가 흩어진 메모리를 직접 모을 수 있으면(SG-DMA) ②도 위치 정보만 넘겨 CPU 복사가 0번이 돼요."], [6], color="green")

# ⑦ mmap
box(60, 128, 200, 52, "purple", "맵된 주소 공간", "MappedByteBuffer", show=[7])
a.add(a.path_arrow("M 160 182 C 160 205, 160 215, 160 236", "purple", sw=2.4, dash="5 4"), show=[7])
label(168, 222, "같은 물리 페이지를 가리킴", "purple", [7])
a.add(a.arrow(160, 342, 160, 300, "green", sw=2.4), show=[7]); label(168, 326, "처음 닿을 때만 DMA", "green", [7])
strip("MappedByteBuffer m = fileChannel.map(READ_ONLY, 0, size);   long v = m.getLong(i);", [7])
note(["map은 페이지 캐시를 프로세스 주소에 겹쳐 놓아요 — 이후 읽기는 시스템 콜도 복사도 없는 메모리 읽기",
      "처음 닿은 페이지는 페이지 폴트로 커널이 연결해 줘요. 실습 ②: 무작위 읽기가 pread보다 47~48배 빨랐어요.",
      "보내는 일엔 여전히 write가 필요해요 — 파일 → 소켓이라면 transferTo가 더 나아요."], [7], color="purple")

# ⑧ 실측
chart = a.panel(24, 104, 752, 290)
rows = [("256 MiB → 소켓, 시스템 콜", "스트림 write 4,113번", "transferTo sendfile 1번"),
        ("  보내는 스레드 CPU 시간", "113~154 ms", "67~92 ms"),
        ("256 MiB 처음부터 끝까지 읽기", "read 69~72 ms", "map 74~80 ms (비슷)"),
        ("무작위 위치 long 100만 번", "pread 0.62~0.65 μs/번", "map 0.013~0.014 μs/번 (47~48배)"),
        ("2 GiB 넘는 파일 맵", "ByteBuffer: 예외", "MemorySegment: 됨(자바 22)")]
chart += a.text(300, 134, "전통적인 방법", size=12, weight="700", color=C["red"][0])
chart += a.text(540, 134, "복사를 줄인 방법", size=12, weight="700", color=C["green"][0])
for k, (what, old, new) in enumerate(rows):
    y = 172 + k * 44
    chart += a.text(44, y, what.replace(" ", NB) if what.startswith(" ") else what, size=12.5, weight="700" if not what.startswith(" ") else None, color=TEXT)
    chart += a.text(300, y, old, size=12, mono=True, color=SUB)
    chart += a.text(540, y, new, size=12, mono=True, color=TEXT, weight="700")
a.add(chart, show=[8])
strip("정리 — 내용을 바꾸지 않고 옮길 땐 transferTo, 여기저기 골라 읽을 땐 map", [8])
note(["순서대로 한 번 읽는 일은 read와 map이 비슷했어요 — map이 늘 빠른 건 아니에요",
      "map의 대가: 페이지 폴트, 해제 시점을 못 정함(GC 때), 파일이 줄면 InternalError, ByteBuffer는 2 GiB까지",
      "Kafka(transferTo로 로그 전송)·Lucene(map으로 색인 읽기)이 두 길의 대표 사용자예요."], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-09_zerocopy.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
