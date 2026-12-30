"""09-12 Nagle과 Delayed ACK. 시간은 _examples/09-12/Nagle.java로 잰 값(왕복 약 12ms)이에요."""
from netfig import Net

f = Net("09-12", "대표", "같은 요청, 왕복 12ms", 0, "나눠 쓰면 서로 기다리는 40ms가 들어가 64ms, 한 번에 쓰면 12ms예요")
f.spans(66, [("나눠 쓰기", [(0, 12, "", "main"), (12, 52, "서로 기다림 40ms", "wait"), (52, 64, "", "main")]), ("한 번에 쓰기", [(0, 12, "", "good")])], end=66, x=120, w=560, h=40, gap=14, ticks=(0, 12, 64))
f.done()

f = Net("09-12", "모으기", "hello를 한 글자씩 칠 때", 0, "h는 바로 나가고, 그 확인을 기다리는 동안 친 e, l, l, o가 모여 한 번에 나가요")
f.lanes("보내는 쪽", "받는 쪽", 66, 356, 2.4, xl=200, xr=560)
f.send(0, 30, "h", "main"); f.send(32, 30, "ACK", "good", back=True); f.send(64, 30, "ello", "main")
for t, c in ((0, "h"), (14, "e"), (27, "l"), (40, "l"), (53, "o")): f.mark(t, c + " 침", "left", "main" if c == "h" else "shared", True)
f.done()

f = Net("09-12", "미루기", "ACK를 바로 보낼 때와 미룰 때", 0, "바로 보내면 ACK와 응답이 따로 가고, 미루면 응답에 ACK가 얹혀 하나로 가요")
for xl, xr, say, late in ((75, 300, "바로 보내면", False), (425, 650, "미루면", True)):
    f.text((xl + xr) / 2, 82, say, 15, "plain", True, "middle")
    f.lanes("앱", "서버", 94, 306, 2.2, xl=xl, xr=xr, head=90)
    f.send(0, 24, "요청", "main")
    if late: f.send(44, 24, "응답 + ACK", "good", back=True)
    else: f.send(24, 24, "ACK", "shared", back=True); f.send(44, 24, "응답", "good", back=True)
f.done()

f = Net("09-12", "만남", "두 번으로 나눠 쓴 요청", 0, "GET이 간 뒤 서버가 ACK를 40ms 미루고, ACK가 와야 key가 나가서 응답까지 64ms가 걸려요")
f.lanes("앱", "서버", 66, 410, 4.4, xl=200, xr=540, tones=("main", "good"))
f.send(0, 6, "GET ", "main"); f.send(46, 6, "ACK", "shared", back=True); f.send(52, 6, "key\\n", "main"); f.send(58, 6, "응답", "good", back=True)
f.hold(0, 52, "key\\n을 모아 둠", "left", "main"); f.hold(6, 46, "ACK를 미룸 40ms", "right", "shared"); f.mark(64, "64ms", "left", "bad", True)
f.done()
