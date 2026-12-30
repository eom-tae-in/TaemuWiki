"""33-07 QUIC과 HTTP/3의 발전과 WebTransport. 값은 _examples/33-07(크롬, 왕복 100ms, 2%를 잃는 길, JDK 26)에서 잰 것이에요"""
from netfig import Net

f = Net("33-07", "대표", "위치 소식 열 개가 온 시간(ms)", 0, "소식 하나를 담은 패킷을 잃은 때예요. WebSocket은 뒤의 여섯 개까지 함께 늦었고, WebTransport의 스트림은 그 하나만 늦었고, 데이터그램은 그 하나가 사라졌어요")
G = lambda *v: [(str(x), "bad" if x == "없음" or x > 60 else "good") for x in v]
f.grid(100, rows=[("WebSocket", G(52, 183, 163, 143, 123, 103, 83, 64, 52, 52)), ("스트림마다 하나", G(52, 175, 52, 52, 52, 52, 52, 52, 52, 52)), ("데이터그램", G(52, "없음", 52, 52, 52, 52, 52, 52, 52, 52))], heads=[f"{i}번" for i in range(1, 11)], x=150, w=546, h=42, size=15)
f.done()

f = Net("33-07", "층", "QUIC 위에 올라간 것", 0, "UDP와 QUIC 위에 HTTP/3가 있고, 그 위에 웹 요청과 gRPC와 WebTransport가 있어요. MoQ는 WebTransport나 QUIC 위에서 돌아요")
f.box(462, 78, 234, 48, "MoQ", "초안", tone="bad", size=16)
f.box(24, 134, 210, 48, "웹 요청", "널리 쓰임", tone="good", size=16); f.box(243, 134, 210, 48, "gRPC", "일부 언어만", tone="shared", size=16); f.box(462, 134, 234, 48, "WebTransport", "2026년에 모든 브라우저", tone="shared", size=16)
f.box(24, 190, 672, 48, "HTTP/3", "RFC 9114", tone="good", size=16); f.box(24, 246, 672, 48, "QUIC", "RFC 9000. TLS 1.3이 안에 있음", tone="main", size=16); f.box(24, 302, 672, 36, "UDP", "", tone="rest", size=16)
f.done()

f = Net("33-07", "점유", "Cloudflare로 온 요청 가운데 HTTP/3", 0, "2026년 11월에 사람의 요청은 33퍼센트, 자동 프로그램은 2퍼센트, 모두 합치면 21퍼센트예요")
f.bars(78, rows=[("사람", 32.94, "33%", "good"), ("자동 프로그램", 2.18, "2%", "bad"), ("모두", 20.97, "21%", "main")], most=60, x=150, w=530, h=32, gap=12)
f.done()

f = Net("33-07", "막힘", "UDP가 막힌 곳에서 JDK 26이 부른 세 번", 0, "서버가 Alt-Svc로 HTTP/3를 알리면 두 번째부터 계속 실패했고, 알리지 않으면 HTTP/2로 바꾼 것을 기억했어요")
f.grid(100, rows=[("UDP가 됨", [("0.55초", "good"), ("0.11초", "good"), ("0.11초", "good")]), ("막힘, 안 알림", [("3.4초", "shared"), ("0.11초", "good"), ("0.11초", "good")]), ("막힘, Alt-Svc", [("3.4초", "shared"), ("실패", "bad"), ("실패", "bad")])], heads=["처음", "다음", "그다음"], x=150, w=546, h=42, size=16)
f.done()

f = Net("33-07", "두길", "집을 나서는 동안 쓰는 길", 0, "RFC 9000은 한 번에 한 길만 써서 Wi-Fi에서 5G로 옮겨요. RFC 10069는 둘을 함께 써요")
f.spans(82, rows=[("옮기기", [(0, 6, "Wi-Fi", "main"), (6, 12, "5G", "shared")]), ("함께: Wi-Fi", [(0, 7.5, "Wi-Fi", "main")]), ("함께: 5G", [(4, 12, "5G", "shared")])], end=12, x=130, w=550, h=34, gap=10, ticks=[], unit="")
f.done()
