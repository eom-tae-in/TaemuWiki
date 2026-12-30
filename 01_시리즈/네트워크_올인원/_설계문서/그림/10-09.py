"""10-09 TCP와 QUIC의 비교. 값은 _examples/10-09/main.go의 page, big, visit 결과예요. TCP 연결과 TLS가 끝난 때는 10-05의 ask예요."""
from netfig import Net

# 대표
f = Net("10-09", "대표", "문서 하나와 파일 10개를 새로 연결해 다 받기까지", 0,
        "왕복 200ms에서는 TCP 1616ms와 QUIC 1220ms, 왕복 52ms에서는 415ms와 314ms, 같은 컴퓨터에서는 4ms와 5ms, 왕복 52ms에 2%를 잃으면 779ms와 579ms예요")
y = 60
for name, sub, tcp, quic in (("먼 나라", "왕복 200ms", 1616, 1220), ("조금 먼 곳", "왕복 52ms", 415, 314), ("서버끼리", "왕복 1ms 안쪽", 4, 5), ("2%를 잃는 길", "왕복 52ms", 779, 579)):
    f.text(24, y + 18, name, 15, "plain", True)
    f.text(24, y + 37, sub, 13, "rest")
    for i, (who, v, tone) in enumerate((("TCP", tcp, "main"), ("QUIC", quic, "shared"))):
        w = max(3, v / 1616 * 440)
        f.box(140, y + i * 23, w, 20, "", tone=tone)
        f.text(140 + w + 8, y + i * 23 + 15, f"{who} {v:,}ms", 13, tone, v < (quic if who == "TCP" else tcp))
    y += 60
f.done()

# 4.1 구간
f = Net("10-09", "구간", "왕복 52ms인 곳에서 첫 파일 30KB를 받기까지", 0,
        "TCP는 연결, TLS, 요청과 앞부분, 나머지로 네 번 오가서 211ms, QUIC은 두 번 오가서 120ms예요")
f.spans(62, [("TCP", [(0, 53, "연결", "wait"), (53, 108, "TLS", "wait"), (108, 160, "요청", "main"), (160, 211, "나머지", "main")]),
             ("QUIC", [(0, 57, "연결, TLS", "wait"), (57, 120, "요청과 답", "shared")])], 215, x=90, w=600, h=38, ticks=(0, 57, 120, 211))
f.done()

# 4.2 유실
f = Net("10-09", "유실", "2%를 잃는 길에서 다 받기까지", 0,
        "TCP가 CUBIC이면 TCP 779ms와 QUIC 579ms로 QUIC이 빠르고, TCP가 BBR이면 511ms와 591ms로 TCP가 빨라요")
f.bars(62, [("TCP, CUBIC", 779, "779ms", "main"), ("QUIC", 585, "579, 591ms", "shared"), ("TCP, BBR", 511, "511ms", "good")], 779, x=140, w=440)
f.done()

# 4.2 나눠 쓰는 창
f = Net("10-09", "창", "하나를 잃으면, 모든 스트림이 함께 느려져요", 0,
        "잃기 전에는 혼잡 창 하나를 스트림 셋이 나눠 쓰고, 하나를 잃으면 창이 0.7배로 줄어 셋 모두 몫이 줄어요")
for y, name, w in ((62, "잃기 전", 560), (122, "B 하나를 잃음", 392)):
    f.text(24, y + 26, name, 15, "plain", True)
    for i, s in enumerate("ABC"):
        f.box(136 + i * w / 3, y, w / 3 - 5, 42, f"스트림 {s}", tone="bad" if y > 100 and s == "B" else "main", size=14)
f.empty(136 + 392, 122, 163, 42, "줄어든 창")
f.done()

# 4.3 CPU
f = Net("10-09", "서버_CPU", "500MB를 보내느라 서버가 쓴 CPU 시간", 0, "TCP는 1.44초, QUIC은 1.88초예요")
f.bars(62, [("TCP, HTTP/2", 1441, "1.44초", "main"), ("QUIC, HTTP/3", 1876, "1.88초", "shared")], 1876, x=140, w=440)
f.done()

# 5.2 안내
f = Net("10-09", "안내", "처음에는 TCP로 가고, 안내를 받으면 QUIC으로 가요", 0,
        "첫 방문의 응답에 h3 안내가 있고, 다음 연결은 HTTP/3로 120ms에 받고, UDP가 막힌 곳에서는 다시 TCP를 써요")
f.match(62, [("첫 방문\nHTTP/2, TCP", 'Alt-Svc: [[h3=":8443"]]\nma=2592000', "안내를 기억\n30일 동안", "main"),
             ("다음 연결", 'UDP [[8443]]', "HTTP/3\n211ms가 120ms로", "good"),
             ("UDP가 막힌 곳", "UDP 8443: 답 없음", "TCP로 돌아감", "bad")], heads=("때", "주고받은 것", "결과"), widths=(150, 290, 180))
f.done()
