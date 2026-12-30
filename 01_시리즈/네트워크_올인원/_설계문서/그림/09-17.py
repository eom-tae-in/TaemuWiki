"""09-17 TCP Fast Open과 성능 최적화. 시간은 09-01 실습망(왕복 50ms)에서 잰 값이에요."""
from netfig import Net

f = Net("09-17", "대표", "작은 요청 하나, 왕복 50ms", 0, "새 연결은 악수와 요청으로 100ms, TFO와 연결 재사용은 50ms예요")
f.spans(66, [("새 연결", [(0, 50, "악수", "bad"), (50, 100, "요청과 응답", "main")]), ("TFO", [(0, 50, "악수 + 요청과 응답", "good")]), ("연결 재사용", [(0, 50, "요청과 응답", "good")])], end=100, x=130, w=540, h=38, gap=12, ticks=(0, 50, 100))
f.done()

f = Net("09-17", "두단계", "TFO의 처음과 다음", 0, "처음에는 쿠키를 받고 두 왕복, 다음부터는 SYN에 쿠키와 요청을 실어 한 왕복에 끝나요")
for xl, xr, say, msgs, end in ((75, 300, "처음 만날 때", (("SYN", "main", False), ("SYN+ACK, 쿠키", "shared", True), ("요청", "main", False), ("응답", "good", True)), "2왕복"),
                               (425, 650, "다음부터", (("SYN, 쿠키, 요청", "main", False), ("SYN+ACK, 응답", "good", True)), "1왕복")):
    f.text((xl + xr) / 2, 82, say, 15, "plain", True, "middle"); f.lanes("앱", "서버", 94, 350, 1.9, xl=xl, xr=xr, head=90)
    for i, (t, tone, back) in enumerate(msgs): f.send(i * 25, 23, t, tone, back=back)
    f.text(xl + 8, f.at(len(msgs) * 25) + 14, end, 15, "good" if end == "1왕복" else "bad", True)
f.done()

f = Net("09-17", "크기", "왕복마다 지금까지 보낸 양", 0, "한 왕복에 14KB, 두 왕복에 43KB, 세 왕복에 101KB, 네 왕복에 217KB, 다섯 왕복에 449KB예요")
f.bars(70, [(f"{i}왕복", kb, f"{kb}KB", "good" if i == 1 else "main") for i, kb in enumerate((14, 43, 101, 217, 449), 1)], 449, x=90, w=520, h=28, gap=10)
f.done()

f = Net("09-17", "쉼", "같은 연결로 300KB를 다시 받는 시간", 0, "새 연결은 0.32초, 3초 쉰 연결은 기본값에서 0.26초, 창을 줄이지 않으면 0.105초예요")
f.bars(70, [("새 연결", .315, "0.32초", "rest"), ("3초 쉰 뒤, 기본값", .26, "0.26초", "bad"), ("창을 안 줄이면", .105, "0.105초", "good")], .315, x=170, w=430, h=34, gap=12)
f.done()
