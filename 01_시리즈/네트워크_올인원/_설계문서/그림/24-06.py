"""24-06 dig와 이름 해석 도구. 값은 _examples/24-06에서 2026-12-24에 본 것이에요(dig 9.18)."""
from netfig import Net

f = Net("24-06", "대표", "dig의 답에서 볼 세 곳", 0, "상태는 NOERROR라 답을 했고, 남은 시간이 56초라 기억해 둔 답이고, 답한 서버는 192.0.2.1이에요")
f.message(70, [("답을 했나요", "", "status: [[NOERROR]]", "good"), ("얼마나 더 쓸 답인가요", "", "api.example.com.  [[56]]  IN  A  198.51.100.20", "shared"), ("누가 답했나요", "", "SERVER: [[192.0.2.1]]#53", "main")], w=440)
f.done()

f = Net("24-06", "두_서버", "주소를 바꾼 직후, 두 서버의 답이 달라요", 0, "원본을 가진 서버는 새 주소 198.51.100.21을 60초로, 기억해 둔 서버는 옛 주소 198.51.100.20을 56초로 답해요")
f.grid(82, [("원본을 가진 서버", [("새 주소(.21)", "good"), ("60초", "rest"), ("aa 있음", "main")]), ("기억해 둔 서버", [("옛 주소(.20)", "bad"), ("56초", "shared"), ("aa 없음", "rest")])],
       ["답", "남은 시간", "깃발"], 180, 516, h=42)
f.done()

f = Net("24-06", "짧은_이름", "짧은 이름 redis를 물었을 때", 0, "getent, host, nslookup은 뒤에 prod.example.com을 붙여 10.0.20.30을 찾고, dig는 redis 그대로 물어서 못 찾아요")
for i, (tool, asked, answer, tone) in enumerate([("getent, host, nslookup", "redis.prod.example.com", "10.0.20.30", "good"), ("dig", "redis", "없음", "bad")]):
    y = 72 + i * 58; f.box(24, y, 200, 42, tool, tone="rest", size=15); f.arrow(224, y + 21, 268, y + 21, tone=tone)
    f.box(268, y, 236, 42, asked, tone=tone, size=15); f.arrow(504, y + 21, 548, y + 21, tone=tone); f.text(560, y + 27, answer, 16, tone, True)
f.done()
