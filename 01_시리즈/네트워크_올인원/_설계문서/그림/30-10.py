"""30-10 장애 No Route to Host. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-10", "대표", "라우터가 3초 동안 찾다가 돌려보내요", 0, "앱의 SYN이 라우터에 오면 라우터가 상대의 MAC 주소를 물어요. 아무도 답하지 않으면 3초 뒤 못 간다고 알려요")
xs = [90, 360, 620]
for x, t in zip(xs, ("앱", "라우터", "198.51.100.99")): f.box(x - 66, 66, 132, 38, t, tone="rest" if x == 620 else "plain", size=16); f.line(x, 104, x, 268, "rest", width=2)
f.arrow(xs[0], 128, xs[1] - 4, 128, ""); f.text(225, 120, "SYN", 14, "main", True, "middle")
for k, y in enumerate((152, 176, 200)): f.line(xs[1], y, xs[2] - 6, y, "shared", width=2, dashed=True); f.text(490, y - 6, "ARP 누구세요?", 13, "shared", True, "middle")
f.arrow(xs[1], 246, xs[0] + 4, 246, ""); f.text(225, 238, "ICMP 못 가요", 14, "bad", True, "middle")
f.text(225, 266, "3.1초 뒤", 14, "bad", True, "middle")
f.done()

f = Net("30-10", "말한_이", "실패의 글과 걸린 시간", 0, "길이 아예 없으면 내 커널이 바로, 이웃이 없으면 3초 뒤, 방화벽이 돌려보내면 바로 알려요. 말없이 버리면 시간 초과예요")
f.grid(100, [("내 길 목록에 없음", [("Network is unreachable", "shared"), ("0초", "plain")]),
             ("상대가 꺼짐", [("No route to host", "bad"), ("3초", "bad")]),
             ("방화벽의 거절", [("No route to host", "bad"), ("0초", "plain")]),
             ("말없이 버림", [("Connect timed out", "rest"), ("정한 시간", "rest")])],
       heads=["자바의 글", "걸린 시간"], x=190, w=490, h=38, size=15)
f.done()
