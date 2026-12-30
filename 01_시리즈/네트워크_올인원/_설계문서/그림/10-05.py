"""10-05 QUIC의 등장 배경과 구조. 시간과 바이트는 _examples/10-05/main.go와 tcpdump의 실습 결과예요(한쪽 25ms)."""
from netfig import Net

# 대표
f = Net("10-05", "대표", "새 기능을 쓰려면 누가 바뀌어야 할까요?", 0,
        "TCP는 두 운영체제와 도중의 방화벽이 함께 바뀌어야 하고, QUIC은 양 끝의 앱만 바뀌면 돼요")
for i, name in enumerate(("클라이언트 앱", "운영체제", "방화벽, 공유기", "운영체제", "서버 앱")):
    f.text(104 + i * 122 + 56, 64, name, 13, "rest", anchor="middle")
for y, name, does, change in ((76, "TCP", ("데이터", "TCP", "TCP를 읽음", "TCP", "데이터"), (1, 2, 3)),
                              (138, "QUIC", ("QUIC", "UDP", "UDP만 봄", "UDP", "QUIC"), (0, 4))):
    f.text(24, y + 29, name, 16, "plain", True)
    for i, text in enumerate(does):
        on = i in change
        f.box(104 + i * 122, y, 112, 48, text, sub="바뀌어야 함" if on else "", tone=("bad" if name == "TCP" else "good") if on else "rest")
f.done()

# 4.1 보이는 것
f = Net("10-05", "보이는_것", "도중의 장비가 읽을 수 있는 칸", 0,
        "TCP는 포트, 순서 번호, 플래그, 창이 모두 보이고 내용만 암호화돼요. QUIC은 포트와 연결 이름만 보여요")
f.text(24, 88, "TCP + TLS", 15, "plain", True)
for x, w, a, b in ((116, 92, "포트", "4433"), (212, 122, "순서 번호", "2397000169"), (338, 82, "플래그", "ACK"), (424, 62, "창", "63")):
    f.box(x, 60, w, 48, a, sub=b, tone="shared", size=14)
f.empty(490, 60, 206, 48, "암호화: 내용")
f.text(24, 150, "QUIC", 15, "plain", True)
f.box(116, 122, 92, 48, "포트", sub="4433", tone="shared", size=14)
f.box(212, 122, 122, 48, "연결 이름", sub="fdc09de5", tone="shared", size=14)
f.empty(338, 122, 358, 48, "암호화: 번호, 확인, 창, 내용")
f.done()

# 4.2 층
f = Net("10-05", "층", "재전송과 순서 맞추기가 앱 안으로 들어왔어요", 0,
        "왼쪽은 앱의 HTTP/2와 TLS, 커널의 TCP와 IP. 오른쪽은 앱의 HTTP/3와 TLS를 품은 QUIC, 커널의 UDP와 IP")
for x, rows in ((104, (("HTTP/2", "main"), ("TLS 1.3", "plan"), ("TCP", "shared"), ("IP", "rest"))), (410, (("HTTP/3", "main"), None, ("UDP", "rest"), ("IP", "rest")))):
    for i, row in enumerate(rows):
        if row:
            f.box(x, 58 + i * 52 + (14 if i > 1 else 0), 286, 44, row[0], sub="재전송, 순서, 속도 조절" if row[0] == "TCP" else "", tone=row[1])
f.box(410, 110, 286, 44, "", tone="shared")
f.text(424, 129, "QUIC", 15, "shared", True)
f.text(424, 146, "재전송, 순서, 속도 조절", 13, "rest")
f.box(594, 116, 94, 32, "TLS 1.3", tone="plan", size=14)
f.text(24, 112, "앱", 15, "plain", True)
f.text(24, 230, "커널", 15, "plain", True)
f.line(24, 165, 696, 165, "rest", dashed=True)
f.done()

# 4.3 연결
f = Net("10-05", "연결", "연결부터 첫 답까지 (왕복 약 50ms)", 0,
        "TCP와 TLS는 53ms, 108ms, 159ms로 세 번 오가고, QUIC은 57ms와 109ms로 두 번, 다시 연결할 때는 55ms로 한 번 오가요")
f.spans(60, [("TCP + TLS", [(0, 53, "TCP 연결", "wait"), (53, 108, "TLS", "wait"), (108, 159, "물음과 답", "main")]),
             ("QUIC, 처음", [(0, 57, "연결과 TLS", "wait"), (57, 109, "물음과 답", "main")]),
             ("QUIC, 다시", [(0, 55, "물음과 답", "main")])], 164, x=124, w=566, ticks=(0, 55, 109, 159))
f.done()

# 4.4 대체
f = Net("10-05", "대체", "UDP가 막힌 곳에서는 뒤따라 떠난 TCP를 써요", 0,
        "QUIC은 답이 없고, 0.3초 뒤에 시작한 TCP가 407ms에 연결돼요")
f.spans(60, [("QUIC", [(0, 407, "답이 없음", "wait")]), ("TCP", [(300, 407, "연결", "good")])], 430, x=124, w=566, ticks=(0, 300, 407))
f.done()

# 5.1 상자
f = Net("10-05", "상자", "서버가 처음 보낸 UDP 데이터그램 하나를 열어 보면", 0,
        "589바이트 데이터그램 안에 498바이트 Handshake 패킷과 91바이트 1-RTT 패킷이 있고, 그 안에 프레임이 들어 있어요")
f.panel(24, 56, 672, 156, "UDP 데이터그램 589바이트", tone="rest")
f.box(40, 92, 390, 104, "", tone="plan")
f.text(54, 114, "QUIC 패킷 (Handshake) 498바이트", 14, "plan", True)
f.box(54, 128, 362, 54, "프레임: CRYPTO", sub="인증서와 서명", tone="main", size=14)
f.box(442, 92, 238, 104, "", tone="shared")
f.text(456, 114, "QUIC 패킷 (1-RTT) 91바이트", 14, "shared", True)
f.box(456, 128, 210, 54, "프레임 세 개", sub="예비 연결 이름", tone="main", size=14)
f.done()

# 5.2 헤더
f = Net("10-05", "헤더", "처음에는 긴 헤더, 열쇠를 나눈 뒤에는 짧은 헤더", 0,
        "긴 헤더는 첫 비트가 1이고 버전과 연결 이름 둘을 담아요. 짧은 헤더는 첫 비트가 0이고 연결 이름 하나만 담아요")
def header(y, name, bits, rest):
    f.text(24, y, name, 15, "plain", True)
    at = 24
    for value, n, tone in bits:
        if tone == "wait":
            f.empty(at, y + 12, n * 30 - 4, 44, value)
        else:
            f.box(at, y + 12, n * 30 - 4, 44, value, tone=tone, size=14)
        at += n * 30
    at = 274
    for a, b, w, tone in rest:
        if tone == "wait":
            f.empty(at, y + 12, w - 6, 44, a)
        else:
            f.box(at, y + 12, w - 6, 44, a, sub=b, tone=tone, size=14)
        at += w
header(70, "긴 헤더 (첫 바이트 cf)", (("1", 1, "plan"), ("1", 1, "rest"), ("00", 2, "main"), ("가려짐", 4, "wait")),
       (("버전", "4바이트", 86, "main"), ("받는 쪽 이름", "20바이트", 124, "shared"), ("보내는 쪽 이름", "0바이트", 124, "shared"), ("암호화", "", 94, "wait")))
header(158, "짧은 헤더 (첫 바이트 49)", (("0", 1, "plan"), ("1", 1, "rest"), ("0", 1, "rest"), ("가려짐", 5, "wait")),
       (("받는 쪽 이름", "4바이트", 124, "shared"), ("암호화", "", 304, "wait")))
f.done()

# 6.1 첫 연결
f = Net("10-05", "첫_연결", "처음 연결해서 답을 받기까지 두 번 오가요", 0,
        "0ms에 인사를 보내고 57ms에 서버의 인증서를 받아, 물음을 함께 보내고 110ms에 답을 받아요")
f.lanes("클라이언트", "서버", 56, 366, 2.0, xl=170, xr=550)
f.send(0, 26, "인사, 열쇠 재료 (1,280 × 2)")
f.send(29, 27, "열쇠 재료, 인증서 (1,280 + 589)", tone="good", back=True)
f.send(58, 26, "마침 확인, 물음 (1,280 + 48)")
f.send(86, 24, "연결 확정, 답 (325 + 48)", tone="good", back=True)
f.mark(0, "0ms", dy=5)
f.mark(57, "57ms", dy=5)
f.mark(110, "110ms", dy=5)
f.done()
