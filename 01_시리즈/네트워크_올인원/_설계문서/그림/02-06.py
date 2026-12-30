"""02-06 바이트로 읽는 헤더. 값은 _examples/02-04에서 잡은 HTTP 요청의 것이에요."""
from netfig import Net

f = Net("02-06", "대표", "자리를 알면 숫자가 말로 보여요", 0, "45는 IPv4와 20바이트, 40은 TTL 64, 06은 TCP, ac1c0b0a는 172.28.11.10이에요")
U = 33.6; x = 24
for b, n, t, m in (("45", 1, "main", "IPv4"), ("00", 1, "plain", ""), ("00 8d", 2, "plain", "141"), ("26 e0", 2, "plain", ""), ("40 00", 2, "plain", ""), ("40", 1, "shared", "TTL 64"), ("06", 1, "plan", "TCP"), ("a4 34", 2, "plain", ""), ("ac 1c 0b 0a", 4, "good", "172.28.11.10"), ("ac 1c 0c 14", 4, "good", "172.28.12.20")):
    f.box(x, 72, n * U - 3, 46, b, tone=t, size=15)
    if m: f.text(x + n * U / 2 - 1 - (9 if m == "TTL 64" else -9 if m == "TCP" else 0), 142, m, 14, "rest" if t == "plain" else t, True, "middle")
    x += n * U
f.done()

f = Net("02-06", "비트", "한 바이트에 두 값도, 여덟 값도 들어가요", 0, "45는 위 네 비트가 버전 4, 아래 네 비트가 길이 5예요. 18은 ACK와 PSH 비트가 켜진 것이에요")
f.text(24, 88, "45", 18, "main", True); f.box(90, 68, 300, 48, "0100", "버전 4", tone="main", size=17); f.box(394, 68, 300, 48, "0101", "길이 5 × 4바이트 = 20", tone="main", size=17)
f.text(24, 160, "18", 18, "shared", True)
for i, (b, n) in enumerate(zip("00011000", ("CWR", "ECE", "URG", "ACK", "PSH", "RST", "SYN", "FIN"))): f.box(90 + i * 75.6, 136, 72, 48, b, n, tone="shared" if b == "1" else "rest", size=17)
f.done()

f = Net("02-06", "순서", "읽는 방향이 바뀌면 다른 수가 돼요", 0, "1f 90을 큰 자리부터 읽으면 8080, 작은 자리부터 읽으면 36895예요")
f.match(76, [("큰 자리부터", "1f × 256 + 90 = 31 × 256 + 144", "8080", "good"), ("작은 자리부터", "90 × 256 + 1f = 144 × 256 + 31", "36895", "bad")], heads=("읽는 순서", "1f 90", "포트"), widths=(150, 330, 140), mono=False)
f.done()

f = Net("02-06", "IP", "IPv4 헤더 20바이트", 0, "한 줄이 32비트이고 다섯 줄이에요")
f.fields(86, [[("버전", 4, "4", "main"), ("길이", 4, "5", "main"), ("DSCP, ECN", 8, "00", "rest"), ("전체 길이", 16, "008d (141)", "plain")], [("식별자", 16, "26e0", "plain"), ("DF", 3, "1", "plain"), ("조각 위치", 13, "0", "plain")], [("TTL", 8, "40 (64)", "shared"), ("프로토콜", 8, "06 (TCP)", "plan"), ("헤더 체크섬", 16, "a434", "bad")], [("출발지 IP", 32, "ac1c0b0a", "good")], [("목적지 IP", 32, "ac1c0c14", "good")]])
f.done()

f = Net("02-06", "TCP", "TCP 헤더 32바이트", 0, "기본 20바이트 다섯 줄과 옵션 12바이트예요")
f.fields(86, [[("출발지 포트", 16, "e9d2 (59858)", "good"), ("목적지 포트", 16, "1f90 (8080)", "good")], [("순서 번호", 32, "ec032497", "plain")], [("확인 응답 번호", 32, "767cd33c", "plain")], [("길이", 4, "8", "main"), ("예약", 4, "0", "rest"), ("플래그", 8, "18", "shared"), ("윈도우", 16, "003f (63)", "plain")], [("체크섬", 16, "6fd6", "bad"), ("긴급 포인터", 16, "0000", "rest")], [("옵션 (12바이트)", 32, "0101080a…", "plain")]])
f.done()

f = Net("02-06", "체크섬", "TTL이 1 줄면 체크섬은 0100 늘어요", 0, "합 5bcb를 뒤집으면 a434, 합 5acb를 뒤집으면 a534예요")
f.match(76, [("TTL 64", "4006이 든 합: 5bcb", "a434", "main"), ("TTL 63", "3f06이 든 합: 5acb", "a534", "shared")], heads=("라우터", "2바이트씩 더한 값", "뒤집은 값"), widths=(130, 330, 160), mono=False)
f.done()

f = Net("02-06", "오프로드", "tcpdump는 카드가 채우기 전을 봐요", 0, "커널은 체크섬 칸에 6fd6만 적어 넘기고 네트워크 카드가 27f8로 채워서 내보내요")
f.box(24, 72, 190, 54, "커널", "6fd6 (미완성)", tone="shared", size=17); f.box(350, 72, 160, 54, "네트워크 카드", "계산", tone="main", size=16); f.box(596, 72, 100, 54, "선", "27f8", tone="good", size=17)
f.arrow(216, 99, 348, 99, tone="shared"); f.arrow(512, 99, 594, 99, tone="good"); f.arrow(282, 160, 282, 106, tone="bad"); f.text(282, 180, "tcpdump가 보는 곳", 15, "bad", True, "middle")
f.done()

f = Net("02-06", "전체", "앞의 값이 다음 자리를 알려 줘요", 0, "EtherType이 14번부터 IP라고, IP의 길이가 34번부터 TCP라고, TCP의 길이가 66번부터 HTTP라고 알려 줘요")
for x, w, a, p, t in ((24, 120, "Ethernet", "0", "good"), (148, 140, "IP", "14", "plan"), (292, 180, "TCP", "34", "shared"), (476, 220, "HTTP", "66", "main")):
    f.text(x + 2, 80, p, 15, t, True); f.box(x, 88, w, 50, a, tone=t, size=17)
for x, a, t in ((148, "0800: IP", "good"), (292, "5 × 4 = 20", "plan"), (476, "8 × 4 = 32", "shared")): f.arrow(x, 172, x, 142, tone=t); f.text(x + 10, 170, a, 15, t, True)
f.done()
