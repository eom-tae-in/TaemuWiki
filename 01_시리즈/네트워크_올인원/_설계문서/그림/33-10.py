"""33-10 기술 성숙도 정리. 첫 인사의 크기는 _examples/33-10(JDK 21, 25, 27)에서 잰 것이에요"""
from netfig import Net

f = Net("33-10", "대표", "2026년 12월의 자리", 0, "널리 쓰임: SDN, eBPF 도구, HTTP/3, IPv6, ZTNA, 양자 대비 TLS. 막 들어온 것: 앰비언트 메시, WebTransport, Ultra Ethernet, L4S. 아직 아닌 것: 6G, 양자 인터넷, MoQ")
for x, name, tone, items in ((24, "널리 쓰임", "good", ["SDN", "eBPF로 만든 도구", "HTTP/3", "IPv6", "ZTNA", "양자 대비 TLS"]), (254, "막 들어온 것", "shared", ["앰비언트 메시", "WebTransport", "Ultra Ethernet", "L4S"]), (484, "아직 아닌 것", "bad", ["MoQ", "6G", "양자 인터넷"])):
    f.panel(x, 70, 212, 226, name, tone)
    for i, t in enumerate(items): f.text(x + 20, 124 + i * 29, t, 16, "plain")
f.done()

f = Net("33-10", "문서", "문서의 번호와 실제로 쓰이는 정도", 0, "양자 인터넷은 RFC가 있지만 연구 단계예요. L4S는 실험 표시의 RFC인데 천만 가구가 써요. 양자 대비 TLS는 RFC보다 크롬이 2년 먼저 켰어요. SASE는 표준이 없지만 팔려요")
f.match(82, rows=[("양자 인터넷", "RFC 9340", "연구 단계", "bad"), ("L4S", "RFC 9331 (실험)", "천만 가구", "good"), ("양자 대비 TLS", "RFC보다 2년 먼저", "크롬 기본값", "good"), ("SASE", "표준 없음", "제품이 많음", "shared")], heads=("기술", "문서", "실제"), widths=(200, 256, 216), mono=False)
f.done()

f = Net("33-10", "인사", "TLS 첫 인사의 크기 (바이트)", 0, "JDK 21은 446, 한 패킷에 담기는 양은 1,460, JDK 25의 2026년 10월 업데이트는 1,599예요. 넘쳐서 두 패킷이 돼요")
f.bars(78, rows=[("JDK 21", 446, "446", "good"), ("JDK 25 (10월)", 1599, "1,599", "bad"), ("한 패킷의 한도", 1460, "1,460", "rest")], most=1900, x=150, w=530, h=36, gap=12)
f.done()

f = Net("33-10", "줄", "붐빌 때의 왕복 시간, 느린 쪽 1% (ms)", 0, "Comcast가 잰 값이에요. 예전 65, 버퍼를 줄인 뒤 33, L4S의 짧은 줄은 18밀리초예요")
f.bars(78, rows=[("예전", 65, "65", "bad"), ("버퍼를 줄임", 33, "33", "shared"), ("L4S의 짧은 줄", 18, "18", "good")], most=78, x=150, w=530, h=36, gap=12)
f.done()

f = Net("33-10", "6G", "6G의 규격이 나올 때", 0, "2027년 3월에 규격 쓰기를 시작하고 2029년 3월에 첫 규격이 끝나는 계획이에요")
f.spans(82, rows=[("3GPP의 계획", [(0, 14, "연구", "rest"), (14, 38, "첫 규격 쓰기", "shared")])], end=48, x=130, w=550, h=40, gap=10, ticks=[], unit="")
for i in range(5): f.text(130 + min(i * 137.5, 545), 146, str(2026 + i), 14, "rest", False, "middle" if 0 < i < 4 else ("start" if i == 0 else "end"))
f.done()
