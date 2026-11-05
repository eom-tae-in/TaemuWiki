"""22-02 TCP 소켓 프로그래밍 — 3-way handshake, accept 큐, 순서 번호, 경계 없는 흐름, 4-way 종료와 TIME_WAIT, 오류"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "연결은 커널이 맺고, 자바는 바이트를 넣고 꺼내요", "TCP 한 연결의 일생",
         "서버는 ServerSocket으로 포트를 열고(LISTEN) 기다려요. 클라이언트가 SYN(순서 번호 0, MSS 65495)을 보내면 서버 커널이 SYN,ACK(ack 1)로 답하고 "
         "클라이언트가 ACK를 보내 양쪽이 ESTABLISHED가 돼요. 이 3-way handshake는 커널이 하고, 다 맺어진 연결은 accept 큐에 들어가 있다가 accept()가 꺼내 가요. "
         "실측으로 backlog=2인 서버가 accept를 부르지 않아도 클라이언트 3개가 연결과 데이터 전송까지 성공했고 4번째부터는 SYN이 버려져 700ms 연결 시간 초과가 났어요. "
         "데이터 hello(5바이트)는 seq 1로 가고 받는 쪽은 ack 6으로 답해요. 순서 번호는 바이트를 세요. write를 A, B, C 세 번 해서 패킷이 세 개 가도 "
         "받는 쪽은 read 한 번에 ABC를 받아요. TCP에는 메시지 경계가 없어서 길이 접두 같은 경계를 응용이 만들어야 해요. "
         "닫을 때는 먼저 닫는 쪽이 FIN을 보내 FIN_WAIT1→FIN_WAIT2가 되고, 받은 쪽은 CLOSE_WAIT에서 read()가 -1을 돌려줘요. 그쪽도 FIN을 보내면 LAST_ACK, "
         "마지막 ACK를 보낸 먼저 닫은 쪽이 TIME_WAIT에 남아요(리눅스 60초). 아무도 없는 포트는 RST로 즉시 Connection refused, 받기 버퍼에 안 읽은 데이터를 두고 닫거나 "
         "SO_LINGER 0으로 닫으면 RST가 가서 Connection reset이나 Broken pipe가 나요.",
         scenes=[(4.6, "① 서버는 포트를 열고 기다려요 (LISTEN)"),
                 (4.4, "② SYN — 순서 번호를 정하고 MSS를 알려요"),
                 (4.4, "③ SYN,ACK — 서버 커널이 답해요"),
                 (5.4, "④ ACK → 연결 완성, accept 큐 → accept()"),
                 (5.2, "⑤ 데이터: 순서 번호는 바이트를 세요"),
                 (5.0, "⑥ 패킷 3개, read 1번 — 경계가 없어요"),
                 (5.8, "⑦ FIN 두 번, 먼저 닫은 쪽이 TIME_WAIT"),
                 (5.6, "⑧ 오류는 패킷으로 읽어요 (요약)")])
ALL = list(range(1, 9))
CX, SX = 232, 568          # 클라·서버 시간선
Y0 = 176                   # 첫 화살표 높이


def strip(code, show, size=12.2):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.4, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def state(x, y, s, col, show):
    line, fill = C[col]
    w = max(96, len(s) * 8.2 + 20)
    a.add(a.rect(x - w / 2, y, w, 24, fill, line, rx=12, sw=1.3) + mono(x, y + 16.5, s, size=11, anchor="middle", weight="700", color=line), show=show)


def seg(y, right, label, col, show, sub=None):
    """시간선 사이의 패킷 화살표. right=True면 클라→서버"""
    x1, x2 = (CX, SX) if right else (SX, CX)
    out = a.arrow(x1, y, x2, y + 22, col, sw=1.8)
    mx = (CX + SX) / 2
    out += a.rect(mx - 130, y - 4, 260, 20, "#FFFFFF", None, rx=4) + mono(mx, y + 10.5, label, size=10.8, anchor="middle", weight="700", color=C[col][0])
    if sub:
        out += a.text(mx, y + 38, sub, size=9.8, anchor="middle", color=SUB)
    a.add(out, show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# 양쪽 머리와 시간선 (장면 1~5, 7)
LANES = [1, 2, 3, 4, 5, 7]
a.add(a.box(44, 116, 176, 34, "blue", "클라이언트 Socket", size=11.5, bold=True), show=LANES)
a.add(a.box(580, 116, 176, 34, "green", "서버 :41887", size=11.5, bold=True), show=LANES)
a.add(f'<line x1="{CX}" y1="154" x2="{CX}" y2="386" stroke="{C["blue"][0]}" stroke-width="1.6" stroke-dasharray="4 4"/>'
      f'<line x1="{SX}" y1="154" x2="{SX}" y2="386" stroke="{C["green"][0]}" stroke-width="1.6" stroke-dasharray="4 4"/>', show=LANES)
a.add(a.text(CX - 8, 166, "↓ 시간", size=9.6, color=MUTED, anchor="end"), show=LANES)

# 장면 1: LISTEN + 두 큐
state(668, 160, "LISTEN", "green", [1])
for k, (t, d) in enumerate([("SYN 큐", "반쯤 맺은 연결"), ("accept 큐", "다 맺은 연결 · backlog")]):
    y = 206 + k * 76
    a.add(a.rect(592, y, 164, 62, "#FFFFFF", C["green"][0], rx=8, sw=1.3) + a.text(604, y + 20, t, size=11.5, weight="700", color=C["green"][0])
          + a.text(604, y + 40, d, size=10, color=SUB), show=[1, 2, 3, 4])
a.add(a.text(260, 214, "new ServerSocket(41887, backlog)", size=11, color=TEXT, weight="700")
      + a.text(260, 236, "= socket() + bind() + listen()", size=10.6, color=SUB)
      + a.text(260, 268, "연결을 맺는 건 커널이에요.", size=11, color=TEXT, weight="700")
      + a.text(260, 290, "자바의 accept()는 다 맺어진 연결을", size=10.6, color=SUB)
      + a.text(260, 310, "accept 큐에서 꺼내 갈 뿐이에요.", size=10.6, color=SUB), show=[1])
strip("ServerSocket ss = new ServerSocket(41887, 50);   Socket s = ss.accept();", [1])
note(["서버는 포트를 열고 LISTEN 상태로 기다려요 (실측: /proc/net/tcp의 LISTEN).",
      "들어오는 연결은 커널의 두 큐를 거쳐요: 맺는 중이면 SYN 큐, 다 맺으면 accept 큐.",
      "accept 큐의 길이가 backlog예요. 리눅스는 net.core.somaxconn(여기선 4096)으로 상한을 둬요."], [1], "green")

# 장면 2~4: 3-way handshake (누적)
seg(Y0, True, "SYN  seq=0  MSS 65495", "blue", [2, 3, 4], "클라가 고른 첫 순서 번호(실제론 무작위, 여기선 0으로 맞춤)")
seg(Y0 + 64, False, "SYN,ACK  seq=0  ack=1", "green", [3, 4], "서버도 첫 순서 번호를 정하고 '0번까지 받았다'")
seg(Y0 + 128, True, "ACK  seq=1  ack=1", "blue", [4])
state(126, 160, "SYN_SENT", "yellow", [2, 3])
state(126, 160, "ESTABLISHED", "blue", [4, 5])
# 큐 안의 연결 토큰
a.add(a.rect(604, 250, 140, 14, C["yellow"][1], C["yellow"][0], rx=4, sw=1) + mono(674, 260.5, "클라 :48212", size=9.4, anchor="middle"), show=[2, 3, 4], pos={4: (0, 76)})
a.add(a.badge(612, 360, "accept() → Socket", "green", size=10.5), show=[4])
strip("Socket c = new Socket(\"127.0.0.1\", 41887);   // connect() = SYN을 보내고 SYN,ACK를 기다림", [2, 3])
note(["connect()는 SYN을 보내요. 순서 번호(seq)는 이 방향 바이트에 매길 번호의 시작이에요.",
      "SYN에는 옵션이 붙어요: MSS(받을 수 있는 최대 데이터) 65495 = 65535 − IP 20 − TCP 20.",
      "서버 커널은 이 연결을 SYN 큐에 넣고 SYN,ACK로 답해요. 아직 자바 코드는 아무것도 안 했어요."], [2], "blue")
note(["SYN,ACK의 ack=1은 '네 0번(SYN)까지 받았으니 1번을 기다린다'는 뜻이에요. SYN은 1바이트로 쳐요.",
      "서버도 자기 방향의 첫 순서 번호를 정해요. 양쪽 순서 번호는 서로 따로 세요.",
      "SYN,ACK를 받은 클라는 ESTABLISHED가 되고 connect()가 돌아와요 — 왕복 한 번(RTT)."], [3], "green")
note(["클라의 ACK가 닿으면 서버 쪽도 ESTABLISHED, 연결은 accept 큐로 옮겨져요.",
      "실측: backlog=2인 서버가 accept()를 안 불러도 클라 3개는 연결·전송까지 성공(\"early1~3\"),",
      "4번째부터 SYN이 버려져 Connect timed out(700ms). 나중에 accept()하자 와 있던 데이터가 그대로 읽혔어요."], [4], "yellow")
strip("Socket s = ss.accept();   // 이미 맺어진 연결을 큐에서 꺼냄 — 큐가 비면 기다림", [4])
state(668, 160, "SYN_RECV", "yellow", [2, 3])
state(668, 160, "ESTABLISHED", "green", [4, 5])

# 장면 5: 데이터
seg(Y0, True, "PSH,ACK  seq=1  \"hello\" 5바이트", "blue", [5])
seg(Y0 + 52, False, "ACK  ack=6", "green", [5], None)
seg(Y0 + 104, False, "PSH,ACK  seq=1  \"HELLO\" 5바이트", "green", [5])
seg(Y0 + 156, True, "ACK  ack=6", "blue", [5])
a.add(a.text(44, 214, "1 + 5 = 6", size=12, weight="700", color=C["blue"][0]) + a.text(44, 234, "다음에 기다리는 번호", size=10, color=SUB)
      + a.text(756, 214, "1 + 5 = 6", size=12, weight="700", color=C["green"][0], anchor="end") + a.text(756, 234, "서버 방향도 따로 셈", size=10, color=SUB, anchor="end"), show=[5])
strip("c.getOutputStream().write(\"hello\".getBytes());   // 커널 보내기 버퍼에 넣고 돌아옴", [5])
note(["seq는 '이 패킷 데이터의 첫 바이트 번호', ack는 '다음에 받을 바이트 번호'예요 (실측 #4~#7).",
      "ACK가 안 오면 커널이 같은 바이트를 다시 보내요(재전송). 자바의 write()는 그걸 기다리지 않아요.",
      "write()가 돌아왔다 = 커널 버퍼에 들어갔다, 상대가 읽었다는 뜻이 아니에요."], [5], "blue")

# 장면 6: 경계 없음
a.add(a.box(44, 124, 120, 30, "blue", "write('A')", size=11) + a.box(44, 164, 120, 30, "blue", "write('B')", size=11) + a.box(44, 204, 120, 30, "blue", "write('C')", size=11), show=[6])
for k, ch in enumerate("ABC"):
    a.add(a.arrow(170, 139 + k * 40, 300, 139 + k * 40, "blue", sw=1.6) + a.box(306, 126 + k * 40, 70, 26, "gray", f"\"{ch}\"", size=11), show=[6])
a.add(a.text(306, 262, "실측: 패킷도 따로 3개", size=10.6, color=SUB), show=[6])
a.add(a.rect(430, 124, 150, 110, "#FFFFFF", C["green"][0], rx=8, sw=1.3) + a.text(442, 144, "받기 버퍼", size=11, weight="700", color=C["green"][0])
      + mono(505, 192, "A B C", size=20, anchor="middle", weight="700"), show=[6])
for k in range(3):
    a.add(a.arrow(382, 139 + k * 40, 428, 179, "gray", sw=1.3), show=[6])
a.add(a.arrow(582, 179, 620, 179, "green", sw=1.8) + a.box(624, 160, 132, 38, "green", "read() = 3", size=12, bold=True)
      + a.text(690, 216, "\"ABC\" 한 번에", size=10.6, color=SUB, anchor="middle"), show=[6])
a.add(a.rect(44, 288, 712, 92, C["purple"][1], C["purple"][0], rx=8, sw=1.3)
      + a.text(58, 310, "경계는 응용이 만들어요 — 길이 접두", size=11.5, weight="700", color=C["purple"][0])
      + mono(58, 334, "out.writeInt(b.length); out.write(b);        in.readInt() → in.readFully(new byte[len])", size=10.4)
      + a.text(58, 360, "실측: [\"안녕\"(6), \"\"(0), \"세 번째 메시지\"(20)] 그대로 · 1MB write 1번 → read 여러 번(한 번에 1051~65536바이트)", size=10.4, color=SUB), show=[6])
strip("TCP는 '메시지'가 아니라 '바이트 흐름' — 보낸 횟수와 받은 횟수는 상관없어요", [6])
note(["write 3번, 패킷 3개였는데 서버가 조금 늦게 read하자 한 번에 \"ABC\" 3바이트가 나왔어요(실측).",
      "반대로 큰 write 한 번은 여러 read로 쪼개져 와요. read(buf)의 반환값은 '이번에 온 만큼'이에요.",
      "그래서 HTTP는 Content-Length, 이진 프로토콜은 길이 접두나 구분자로 경계를 정해요(22-01)."], [6], "purple")

# 장면 7: 종료
seg(Y0, True, "FIN,ACK  seq=6", "blue", [7])
seg(Y0 + 52, False, "ACK  ack=7", "green", [7], None)
seg(Y0 + 104, False, "FIN,ACK  seq=6  ack=7", "green", [7])
seg(Y0 + 156, True, "ACK  ack=7", "blue", [7])
for k, (s, col) in enumerate([("FIN_WAIT1", "yellow"), ("FIN_WAIT2", "yellow"), ("TIME_WAIT 60초", "red")]):
    state(150, 186 + k * 74, s, col, [7])
for k, (s, col, d) in enumerate([("CLOSE_WAIT", "yellow", "read() = -1"), ("LAST_ACK", "yellow", "s.close()"), ("CLOSED", "gray", "")]):
    state(662, 210 + k * 74, s, col, [7])
    a.add(mono(662, 248 + k * 74, d, size=10.2, anchor="middle", weight="700", color=C["green"][0]), show=[7])
a.add(mono(44, 178, "c.close()", size=10.4, weight="700", color=C["blue"][0]), show=[7])
strip("c.close();  →  서버 read() == -1  →  s.close();", [7])
note(["먼저 닫는 쪽이 FIN을 보내요. 받은 쪽은 CLOSE_WAIT가 되고 read()가 -1(흐름의 끝)을 돌려줘요.",
      "그쪽도 close()하면 FIN을 보내고, 마지막 ACK를 보낸 '먼저 닫은 쪽'이 TIME_WAIT에 남아요(실측).",
      "늦게 도착한 옛 패킷이 새 연결에 섞이지 않게 기다리는 거예요. 서버가 먼저 닫으면 서버에 쌓여요."], [7], "red")

# 장면 8: 오류 요약
ROWS = [("아무도 없는 포트", "SYN → RST,ACK", "ConnectException: Connection refused (즉시)", "red"),
        ("accept 큐가 가득", "SYN이 버려짐 → 재전송", "SocketTimeoutException: Connect timed out", "orange"),
        ("응답이 없음 (soTimeout)", "아무 패킷도 없음", "Read timed out — 소켓은 살아 있음", "yellow"),
        ("상대가 닫은 뒤 write", "1번째 성공 → 상대가 RST", "2번째부터 Broken pipe", "red"),
        ("SO_LINGER 0으로 close", "FIN 없이 RST만", "Connection reset · TIME_WAIT 없음", "red"),
        ("안 읽은 데이터를 두고 close", "FIN 뒤 RST (자바가 먼저 FIN)", "read = -1, 다음 write Broken pipe", "orange"),
        ("작은 write 두 번 + 응답 대기", "Nagle × 지연 ACK", "왕복 44 ms → TCP_NODELAY 0.03 ms", "purple")]
for k, (t, p, e, col) in enumerate(ROWS):
    y = 114 + k * 40
    line, fill = C[col]
    a.add(a.rect(40, y, 720, 34, fill, line, rx=7, sw=1.2) + a.text(52, y + 22, t, size=11, weight="700", color=line)
          + mono(258, y + 22, p, size=10.2) + a.text(748, y + 22, e, size=10.4, anchor="end", weight="700"), show=[8])
strip("예외 이름이 층을 알려 줘요: 패킷이 거절됐나, 버려졌나, 끊겼나", [8])
note(["요약: 연결은 커널이 3-way handshake로 맺고, accept()는 맺어진 연결을 꺼낼 뿐이에요.",
      "TCP는 바이트 흐름이라 경계는 응용이 만들고, 순서 번호·ACK·재전송은 커널이 해요.",
      "닫기는 FIN 두 번, 먼저 닫은 쪽에 TIME_WAIT. RST는 '이 연결은 없다'는 강제 종료예요."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "22-02_tcp.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)
