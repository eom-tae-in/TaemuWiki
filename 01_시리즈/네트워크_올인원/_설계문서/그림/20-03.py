"""20-03 L4와 L7 로드밸런서. 값은 _examples/20-03 실습에서 2026-12-24에 본 것이에요(nginx 1.30의 stream과 http, nftables, Docker 29.10). DSR의 1KB와 100KB는 가정한 값이에요."""
from netfig import Net

f = Net("20-03", "대표", "연결 하나로 아홉 번 물으면", 0, "L4는 연결을 나눠서 아홉 번이 모두 web1로 가고, L7은 요청을 나눠서 세 번씩 가요")
f.grid(76, [("L4", [("9번", "bad"), ("0번", "rest"), ("0번", "rest")]), ("L7", [("3번", "good"), ("3번", "good"), ("3번", "good")])], heads=("web1", "web2", "web3"), x=100, w=560)
f.done()

f = Net("20-03", "보는_곳", "같은 패킷에서 읽는 데가 달라요", 250, "L4는 IP 주소와 포트까지만 보고 고르고, L7은 그 안의 요청 줄과 쿠키까지 읽고 골라요")
f.box(24, 86, 190, 54, "198.51.100.20", tone="plan", size=15); f.box(214, 86, 110, 54, "포트 443", tone="shared", size=15); f.box(324, 86, 372, 54, "GET /orders/7, Host, Cookie", tone="main", size=15)
f.text(119, 78, "IP", 13, "plan", True, "middle"); f.text(269, 78, "TCP", 13, "shared", True, "middle"); f.text(510, 78, "HTTP", 13, "main", True, "middle")
f.box(24, 160, 300, 32, "L4가 보는 곳", tone="rest", size=14); f.box(24, 200, 672, 32, "L7이 보는 곳", tone="good", size=14)
f.done()

f = Net("20-03", "실패_답", "web2만 503을 답할 때, 아홉 번 물으면", 0, "L4는 내용을 몰라서 web2의 503이 손님에게 세 번 가요. L7은 503을 보고 다른 서버에 다시 물어 모두 200이에요")
ok, no = ("200", "good"), ("503", "bad")
f.grid(76, [("L4", [ok, no, ok, ok, no, ok, ok, no, ok]), ("L7", [ok] * 9)], heads=("",) * 9, x=70, w=626)
f.done()

f = Net("20-03", "DSR", "요청 1KB, 답 100KB일 때 로드밸런서를 지나는 양", 0, "답까지 로드밸런서를 거치면 101KB가 지나요. 서버가 손님에게 바로 답하면 요청 1KB만 지나요")
f.bars(72, [("답도 거쳐 가기", 101, "101KB", "bad"), ("서버가 바로 답하기", 1, "1KB", "good")], 101, x=170, w=420)
f.done()
