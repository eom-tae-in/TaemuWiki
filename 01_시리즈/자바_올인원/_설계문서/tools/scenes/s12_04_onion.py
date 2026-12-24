"""12-04 데코레이터로 읽는 I/O 클래스 — 스트림이 양파처럼 겹겹이 감싸지고, write 한 번이 층마다 모양을 바꾸며 안으로 들어가는 모습"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "스트림은 양파처럼 감싸요", "데코레이터 · 층마다 한 가지 일",
         "BufferedWriter, OutputStreamWriter, GZIPOutputStream, BufferedOutputStream, FileOutputStream을 겹겹이 감싼 출력 스트림이에요. "
         "바깥 층에 쓴 글자는 층마다 모양이 바뀌며 안으로 들어가요. BufferedWriter가 글자를 모으고, OutputStreamWriter가 UTF-8 바이트로 바꾸고, "
         "GZIPOutputStream이 압축하고, BufferedOutputStream이 조각을 8 KiB로 모아, FileOutputStream이 write 시스템 콜을 해요. "
         "close는 바깥 층에서 한 번 부르면 안쪽으로 차례로 전해져요. 층을 쌓는 순서에 따라 시스템 콜 수가 크게 달라지고, "
         "바깥 층의 생성자가 예외를 던지면 안쪽 층이 닫히지 않고 남는 함정이 있어요.",
         scenes=[(3.4, "① 조립은 안쪽부터, 쓰기는 바깥부터 — 층마다 한 가지 일만 해요"),
                 (3.2, "② BufferedWriter: 글자를 8192자까지 모아 두었다가 한꺼번에"),
                 (3.2, "③ OutputStreamWriter: 글자 → UTF-8 바이트 (인코딩, 12-03)"),
                 (3.4, "④ GZIPOutputStream: 1.69 MB → 247 KB로 압축, 512바이트 조각으로"),
                 (3.4, "⑤ BufferedOutputStream: 조각 490개를 8 KiB로 모아 파일엔 32번만"),
                 (3.6, "⑥ close()는 바깥에서 한 번 — flush가 안쪽으로 차례로 전해져요"),
                 (3.8, "⑦ 쌓는 순서가 시스템 콜 수를 정해요"),
                 (4.2, "⑧ 바깥 층 생성자가 던지면, 안쪽 층은 아무도 안 닫아요")])

LAYERS = [  # (이름, 설명 두 줄, 색)
    ("BufferedWriter", ["글자를 모음", "char[8192]"], "orange"),
    ("OutputStreamWriter", ["글자 → 바이트", "UTF-8 인코더"], "purple"),
    ("GZIPOutputStream", ["바이트를 압축", "512바이트 조각"], "green"),
    ("BufferedOutputStream", ["조각을 모음", "byte[8192]"], "orange"),
    ("FileOutputStream", ["fd에 write", "시스템 콜"], "gray"),
]
XS, Y0, INSET, RIGHT = [24, 148, 300, 438, 602], 104, 10, 8      # 층마다 왼쪽 위치(이름 길이에 맞춤)
ONION = list(range(1, 7))


def onion():
    out = ""
    for i, (name, desc, col) in enumerate(LAYERS):
        x, y = XS[i], Y0 + i * INSET
        w, h = 776 - x - i * RIGHT, 226 - i * 2 * INSET
        line, fill = C[col]
        out += a.rect(x, y, w, h, fill if col != "gray" else "#F1F3F5", line, rx=12, sw=1.5)
        out += a.text(x + 10, y + 22, name, size=12, weight="700", color=line if col != "gray" else TEXT, mono=True)
        out += a.text(x + 10, y + 42, desc[0], size=11.5, color=TEXT)
        out += a.text(x + 10, y + 59, desc[1], size=11, color=SUB, mono=True)
    return out


a.add(onion(), show=ONION)
a.add(a.rect(24, 344, 752, 38, "#F1F3F5", C["gray"][0], rx=8)
      + a.text(40, 368, "커널 · 페이지 캐시 · 디스크 (12-01)", size=12, weight="700"), show=ONION)


def strip(code, size=12, show=None):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(36, 80, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=394):
    line, fill = C[color]
    out = a.rect(24, y, 752, 104, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def hl(i, show, color="yellow"):
    x, y = XS[i], Y0 + i * INSET
    w, h = 776 - x - i * RIGHT, 226 - i * 2 * INSET
    a.add(a.rect(x - 2, y - 2, w + 4, h + 4, "none", C[color][0], rx=13, sw=3), show=show)


def token(i, text, show, color="yellow", y=250):
    x, w = XS[i] + 8, min(128, XS[i + 1] - XS[i] - 16)
    line, fill = C[color]
    a.add(a.rect(x, y, w, 26, fill, line, rx=6, sw=1.3) + a.text(x + w / 2, y + 17, text, size=11, anchor="middle", mono=True, weight="700"), show=show)


def flow(i, label, show, y=236, color="gray"):
    x1, x2 = XS[i + 1] - 16, XS[i + 1] + 12
    a.add(a.arrow(x1, y + 27, x2, y + 27, color, sw=2) + a.text(XS[i] + 8, y - 4, label, size=11, color=C[color][0], weight="700"), show=show)


# ── ① 조립 ─────────────────────────────────────────────────────────────
a.add(a.rect(24, 56, 752, 38, C["yellow"][1], C["yellow"][0], rx=8, sw=1.4)
      + a.text(36, 72, "new BufferedWriter(new OutputStreamWriter(".replace(" ", NB), size=12, mono=True, weight="700")
      + a.text(36, 87, "    new GZIPOutputStream(new BufferedOutputStream(new FileOutputStream(f))), UTF_8))".replace(" ", NB), size=12, mono=True, weight="700"), show=[1])
note(["생성자 안쪽(FileOutputStream)부터 만들어지고, write는 바깥(BufferedWriter)에 해요",
      "각 층은 자기 일 하나만 하고 \"안쪽 스트림\"에 넘겨요 — 이 구조가 데코레이터 패턴이에요.",
      "층은 모두 같은 타입(Writer·OutputStream)이라 어떤 순서로든 끼우고 뺄 수 있어요."], show=[1])

# ── ② BufferedWriter ─────────────────────────────────────────────────
strip("for (10만 줄) { w.write(\"한글 줄 \"); w.write(n); w.write('\\n'); }   // write 30만 번", show=[2])
hl(0, [2])
token(0, "\"한글 줄 1\\n\"", [2])
note(["BufferedWriter는 글자를 자기 배열(8192자)에 모아요 — 대부분의 write는 배열 복사로 끝나요",
      "배열이 차면 그제야 안쪽(OutputStreamWriter)에 한꺼번에 넘겨요."], show=[2])

# ── ③ 인코더 ──────────────────────────────────────────────────────────
strip("OutputStreamWriter.write(char[], 0, 8192) → UTF-8 인코딩 → GZIP에 8 KiB 바이트 묶음", show=[3])
hl(1, [3])
token(1, "ED 95 9C EA …", [3], color="purple")
flow(0, "8192자씩", [3, 4, 5])
note(["글자를 UTF-8 바이트로 바꿔요 — 한글은 글자당 3바이트(12-03)",
      "안쪽 GZIP에 넘어간 양: write 207번 · 1,688,890바이트 (실습 ①)"], show=[3])

# ── ④ GZIP ────────────────────────────────────────────────────────────
strip("GZIPOutputStream: Deflater로 압축 → 512바이트 출력 버퍼가 찰 때마다 안쪽에 write", show=[4])
hl(2, [4])
token(2, "1F 8B 08 …", [4], color="green")
flow(1, "207번 · 1.69 MB", [4, 5], color="purple")
note(["압축하면 1,688,890바이트가 246,945바이트로 줄었어요(약 1/7)",
      "대신 512바이트씩 잘게 내보내서, 안쪽으로 write가 490번 나갔어요."], show=[4], color="green")

# ── ⑤ BufferedOutputStream → FileOutputStream ─────────────────────────
strip("BufferedOutputStream: 512바이트 조각을 8 KiB로 모아 → FileOutputStream.write → write(2)", show=[5])
hl(3, [5])
token(3, "8 KiB 묶음", [5])
flow(2, "490번 · 247 KB", [5], color="green")
a.add(a.arrow(673, 292, 673, 344, "gray", sw=2) + a.text(661, 368, "write 시스템 콜 32번 →", size=11.5, color=TEXT, weight="700", anchor="end"), show=[5])
note(["파일까지 내려간 write는 32번 — 바깥에서 부른 write 30만 번이 층을 지나며 32번이 됐어요",
      "이 층이 없으면 GZIP의 512바이트 조각마다 시스템 콜이 나가요(⑦)."], show=[5], color="yellow")

# ── ⑥ close 전파 ──────────────────────────────────────────────────────
strip("w.close()  →  flush ▸ flush ▸ finish(GZIP 트레일러: CRC·길이) ▸ flush ▸ close(fd)", show=[6])
for i in range(4):
    x1, x2 = XS[i] + 70, XS[i + 1] + 60
    a.add(a.path_arrow(f"M {x1} 276 C {x1 + 40} 252, {x2 - 40} 252, {x2} 276", "red", sw=2), show=[6])
a.add(a.badge(XS[0] + 8, 284, "close()", "red", size=12), show=[6])
note(["바깥 층의 close가 자기 버퍼를 비우고(flush) 안쪽 층의 close를 불러요 — 차례로 끝까지",
      "그래서 닫는 건 바깥 층 하나면 돼요. 안 닫으면? BufferedWriter 안의 글자는 파일에 0바이트(실습 ④).",
      "GZIP은 close(finish) 때 끝 표시를 써요. 빠뜨리면 \"Unexpected end of ZLIB input stream\"이 나는 파일이 돼요."], show=[6], color="red")

# ── ⑦ 순서 비교 ────────────────────────────────────────────────────────
strip("같은 층이라도 어디에 버퍼를 끼우느냐에 따라 — 파일에 닿은 write 수 (실습 ②③)", show=[7])
chart = a.panel(24, 104, 752, 280)
rows = [("Writer → GZIP → 파일", 1378, "1,378번", "red"),
        ("Writer → GZIP → Buffered → 파일", 87, "87번", "green"),
        ("DataOutputStream(파일) writeInt 100만", 1_000_000, "100만 번 · 507~726 ms", "red"),
        ("DataOutputStream(Buffered(파일))", 489, "489번 · 48~51 ms", "green")]
import math
for k, (name, n, label, col) in enumerate(rows):
    y = 128 + k * 62
    w = max(8, 230 * math.log10(n) / 6)
    line, fill = C[col]
    chart += a.text(44, y + 18, name, size=12, mono=True, weight="700")
    chart += a.rect(368, y + 4, w, 22, fill, line, rx=5, sw=1.3)
    chart += a.text(368 + w + 8, y + 20, label, size=12, weight="700", color=line)
chart += a.text(368, 372, "막대는 로그 눈금", size=11, color=MUTED)
a.add(chart, show=[7])
note(["시스템 콜을 부르는 층(FileOutputStream) 바로 바깥에 버퍼를 두세요",
      "작게 자주 쓰는 층(DataOutputStream.writeInt는 한 번에 4바이트, GZIP은 512바이트)은 버퍼 바깥에.",
      "gzip은 압축이 시간을 대부분 써서 시간 차이는 작았지만(84~112 ms), 시스템 콜은 16배 줄었어요."], show=[7], color="yellow")

# ── ⑧ 생성자 예외 누수 ─────────────────────────────────────────────────
strip("try (InputStream in = new GZIPInputStream(new FileInputStream(f))) { … }   // f가 gzip이 아니면?", size=11.5, show=[8])
leak = a.panel(24, 104, 752, 280)
leak += a.rect(60, 140, 300, 200, C["red"][1], C["red"][0], rx=12, sw=1.5, dash="6 4")
leak += a.text(76, 164, "GZIPInputStream — 생성자에서 실패", size=12, weight="700", color=C["red"][0])
leak += a.text(76, 184, "ZipException: Not in GZIP format", size=11, mono=True, color=SUB)
leak += a.rect(120, 210, 220, 110, C["gray"][1], C["gray"][0], rx=10)
leak += a.text(134, 236, "FileInputStream", size=12, weight="700", mono=True)
leak += a.text(134, 260, "fd는 열린 채로…", size=12, color=C["red"][0], weight="700")
leak += a.text(134, 282, "try는 in을 모름 → 안 닫음", size=11.5, color=SUB)
leak += a.text(134, 302, "200번 → 열린 fd +200", size=11.5, color=C["red"][0], weight="700")
leak += a.rect(400, 140, 356, 200, C["green"][1], C["green"][0], rx=12, sw=1.5)
leak += a.text(416, 164, "층마다 따로 선언하면", size=12, weight="700", color=C["green"][0])
leak += a.text(416, 190, "try (var raw = new FileInputStream(f);", size=11, mono=True)
leak += a.text(416, 208, "     var in  = new GZIPInputStream(raw))".replace(" ", NB), size=11, mono=True)
leak += a.text(416, 240, "앞의 raw는 이미 자원으로 등록돼서", size=12, color=TEXT)
leak += a.text(416, 260, "뒤의 생성자가 던져도 닫혀요", size=12, color=TEXT)
leak += a.text(416, 292, "200번 → 열린 fd +0 (실습 ⑤)", size=12, weight="700", color=C["green"][0])
a.add(leak, show=[8])
note(["try-with-resources는 \"선언한 변수\"만 닫아요 — 생성자 인자 속에 만든 안쪽 스트림은 모름",
      "생성자에서 무언가를 읽는 층(GZIPInputStream, ObjectInputStream)은 특히 조심해요.",
      "샌 fd는 GC가 언젠가 Cleaner로 닫아 주지만(System.gc() 뒤 5개로 돌아옴), 그 전에 한도에 닿을 수 있어요."], show=[8], color="red")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "12-04_onion.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")
