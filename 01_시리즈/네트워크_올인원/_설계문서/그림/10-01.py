"""10-01 UDP의 구조와 한계. 값은 모두 _examples/10-01의 실습 결과예요."""
from netfig import Net

# 대표 그림: 두 번째 데이터그램이 사라져도 아무도 몰라요
f = Net("10-01", "대표", "세 개를 보냈는데 두 개만 도착했고, 아무도 알려 주지 않았어요", 446,
        "왼쪽 컴퓨터가 0, 21, 42ms에 one, two, three를 보내고 two가 중간에 사라져 오른쪽은 one과 three만 받는 시간표")
f.lanes("보내는 쪽", "받는 쪽", 60, 374, 3.4, xl=180, xr=540)
f.send(0, 25, "one", where=0.42)
f.send(21, 25, "two", lost=True)
f.send(42, 25, "three", where=0.42)
f.mark(0, "0ms send() 성공")
f.mark(21, "21ms send() 성공")
f.mark(42, "42ms send() 성공")
f.mark(25, "one 받음", "right", "good", True)
f.mark(67, "three 받음", "right", "good", True)
f.text(400, f.at(37), "여기서 사라짐", 14, "bad", True)
f.done()

# 4.1 헤더
f = Net("10-01", "헤더", "UDP가 데이터 앞에 붙이는 것은 8바이트, 네 칸이에요", 356,
        "비트 수에 비례한 UDP 헤더. 출발 포트 51234, 목적지 포트 9100, 길이 13, 검사합 0x1b74와 데이터 HELLO")
y = f.fields(86, [[("출발 포트", 16, "51234", "main"), ("목적지 포트", 16, "9100", "main")],
                  [("길이", 16, "13바이트", "plan"), ("검사합", 16, "0x1b74", "plan")],
                  [("데이터 HELL", 32, "4바이트", "rest")], [("O", 8, "1바이트", "rest")]])
f.text(200, 86 + 3 * 50 + 28, "한 줄은 32비트(4바이트)예요. 위의 두 줄이 UDP 헤더예요.", 14, "rest")
f.done()

# 4.2 연결을 기다리지 않아요
f = Net("10-01", "첫_데이터", "HELLO가 상대에게 닿기까지 걸린 시간", 230,
        "TCP는 52.6ms 동안 연결을 맺은 뒤 데이터를 보내 77.6ms에 닿고, UDP는 바로 보내 25ms에 닿아요")
f.spans(66, [("TCP", [(0, 52.6, "연결 맺기 (왕복 한 번)", "wait"), (52.6, 77.6, "HELLO 25ms", "main")]),
             ("UDP", [(0, 25, "HELLO 25ms", "main")])], 80, x=90, w=600, ticks=(0, 25, 52.6, 77.6))
f.note("UDP가 더 빨리 움직인 것이 아니라, 먼저 출발한 거예요.", y=184)
f.done()

# 4.3 메시지 경계
f = Net("10-01", "경계", "UDP는 보낸 덩어리 그대로, TCP는 이어서 건네요", 296,
        "UDP는 보낸 세 덩어리를 세 번에 그대로 받고, TCP는 ABCDEF가 한 덩어리로 읽힐 수 있어요")
for y, name, tone, parts in ((60, "보낸 것", "main", ("AB", "CDE", "F")), (118, "UDP로 받기", "good", ("AB", "CDE", "F")), (176, "TCP로 받기", "shared", ("ABCDEF",))):
    f.text(24, y + 27, name, 15, "plain", True)
    x = 150
    for p in parts:
        w = 60 * len(p) + (8 if len(parts) == 1 else 0) * 2
        f.box(x, y, w, 42, p, tone=tone, code=True)
        x += w + 8
    f.text(x + 10 if len(parts) > 1 else 544, y + 27, {"보낸 것": "send() 3번", "UDP로 받기": "receive() 3번", "TCP로 받기": "read() 1번일 수도"}[name], 14, "rest")
f.done()

# 5.1 검사합
f = Net("10-01", "검사합", "검사합은 IP 주소까지 함께 더해서 만들어요", 380,
        "가짜 헤더의 주소와 17과 길이, UDP 헤더, 데이터 HELLO를 16비트씩 더해 0x1e48a, 접어서 0xe48b, 뒤집어서 0x1b74가 되는 과정")
f.panel(24, 58, 216, 158, "IP에서 빌린 값", "shared")
for i, t in enumerate(("10.99.0.10", "10.99.0.80", "17 (UDP)", "13 (길이)")):
    f.text(44, 112 + i * 27, t, 15, "plain")
f.panel(252, 58, 216, 158, "UDP 헤더", "plan")
for i, t in enumerate(("51234", "9100", "13", "0 (검사합)")):
    f.text(272, 112 + i * 27, t, 15, "plain")
f.panel(480, 58, 216, 158, "데이터", "main")
f.text(500, 112, "HELLO", 15, "plain")
f.text(500, 139, "끝에 0을 채움", 14, "rest")
f.box(24, 236, 210, 56, "모두 더하기", sub="16비트씩: 0x1e48a", tone="rest")
f.box(262, 236, 196, 56, "넘친 1을 더하기", sub="0xe48b", tone="rest")
f.box(486, 236, 210, 56, "0과 1을 뒤집기", sub="0x1b74", tone="good")
f.arrow(234, 264, 262, 264)
f.arrow(458, 264, 486, 264)
f.done()

# 5.2 받는 줄
f = Net("10-01", "받는_줄", "프로그램이 쉬는 사이 1,000개가 오면 908개는 버려져요", 306,
        "1000개 가운데 92개만 받는 줄에 들어가고 908개는 자리가 없어 버려지는 비례 막대. 줄 크기는 212,992바이트")
f.text(24, 78, "도착한 데이터그램 1,000개", 15, "plain", True)
f.box(24, 90, 672, 34, "1,000", tone="main")
f.text(24, 154, "받는 줄에 들어간 것", 14, "good", True)
f.text(696, 154, "자리가 없어 버린 것", 14, "bad", True, anchor="end")
f.box(24, 166, 672 * 0.092, 40, "92", tone="good")
f.empty(24 + 672 * 0.092 + 3, 166, 672 * 0.908 - 3, 40, "908")
f.text(24, 230, "줄 크기 212,992바이트 ÷ 하나에 2,304바이트 = 92개", 14, "rest")
f.done()

# 6.1 크기와 조각
f = Net("10-01", "조각", "한 번에 보낸 크기에 따라 IP 패킷 수가 달라져요 (MTU 1500)", 346,
        "1,472바이트는 패킷 하나, 1,473바이트는 둘, 4,000바이트는 셋으로 나뉘고 65,508바이트는 보내기 오류가 나요")
k = 0.128
for y, name, parts, tail in ((66, "1,472바이트", (1500,), "패킷 1개"), (118, "1,473바이트", (1500, 21), "2개 (1,500 + 21)"),
                             (170, "4,000바이트", (1500, 1500, 1068), "")):
    f.text(24, y + 25, name, 15, "plain", True)
    x = 136
    for i, p in enumerate(parts):
        f.box(x, y, max(p * k, 4), 38, f"{p:,}" if p > 100 else "", tone="main" if i == 0 else "shared")
        x += p * k + 4
    if tail:
        f.text(x + 10, y + 25, tail, 14, "rest")
f.text(24, 247, "65,508바이트", 15, "plain", True)
f.empty(136, 222, 300, 38, "보내기 오류: Message too long")
f.done()

# 6.2 받는 쪽의 관문
f = Net("10-01", "관문", "받는 쪽 커널에서 데이터그램이 버려지는 네 곳", 410,
        "조각 모으기, 포트의 소켓 찾기, 검사합 확인, 받는 줄 자리 확인을 차례로 통과해야 프로그램에 닿는 그림")
for i, (name, drop) in enumerate((
        ("조각이 다 왔나?", "30초 뒤 버리고 알림"),
        ("그 포트를 연 소켓이 있나?", "버리고 알림"),
        ("검사합이 맞나?", "조용히 버림"),
        ("받는 줄에 자리가 있나?", "조용히 버림"))):
    y = 60 + i * 62
    f.box(24, y, 290, 42, name, tone="main")
    f.arrow(314, y + 21, 440, y + 21, "아니요", tone="bad", dashed=True)
    f.box(444, y, 252, 42, drop, tone="shared" if i < 2 else "bad")
    f.arrow(169, y + 42, 169, y + 62, tone="main")
f.box(24, 308, 290, 42, "프로그램의 receive()", tone="good")
f.done()

# 6.3 받는 이가 없을 때
f = Net("10-01", "포트_없음", "아무도 없는 포트에 PING을 보낸 뒤 알게 된 시간", 250,
        "connect한 소켓은 2ms 만에 PortUnreachableException을 받고, connect하지 않은 소켓은 1003ms를 기다린 뒤 시간 초과가 나요")
f.text(24, 78, "connect()를 부른 소켓", 14, "plain", True)
f.box(24, 88, 4, 32, tone="good")
f.text(38, 109, "2ms 뒤 PortUnreachableException", 14, "good", True)
f.text(24, 146, "connect()를 안 부른 소켓", 14, "plain", True)
f.empty(24, 156, 672, 32, "1,003ms 뒤 SocketTimeoutException (설정한 1초를 다 기다림)")
f.done()
