"""09-09 재전송과 RTO. 시각은 _examples/09-01 실습망(왕복 51ms, CUBIC)의 캡처예요."""
from netfig import Net

f = Net("09-09", "대표", "잃어버린 뒤 다시 보내기까지", 0, "뒤에 보낸 것이 있으면 51ms 뒤, 마지막 하나를 잃으면 265ms 뒤에 다시 보내요")
f.bars(70, [("뒤에 보낸 것이 있음", 51, "51ms", "good"), ("뒤가 없음", 265, "265ms", "bad")], 265, x=190, w=420, h=42, gap=14)
f.done()

f = Net("09-09", "RTO", "왕복 100ms를 처음 쟀을 때", 0, "평균 100ms에 흔들림 50ms의 네 배인 200ms를 더해 300ms를 기다려요")
k = 640 / 300
f.box(24, 78, 100 * k - 4, 56, "평균 100", "SRTT", tone="main", size=17)
for i in range(4): f.box(24 + 100 * k + i * 50 * k, 78, 50 * k - 4, 56, "50", "RTTVAR", tone="shared", size=17)
f.line(24, 148, 24 + 300 * k - 4, 148, "plain", width=2); f.text(344, 172, "RTO 300ms", 17, "plain", True, "middle")
f.done()

f = Net("09-09", "빠른", "첫 조각을 잃었을 때", 0, "첫 조각이 사라졌지만 뒤의 조각이 도착해 중복 ACK가 돌아오고, 51ms 뒤에 첫 조각을 다시 보내 102ms 뒤에 ack 15433을 받아요")
f.lanes("a", "b", 62, 402, 2.1, head=90)
f.send(0, 26, "1:1449", "bad", lost=True); f.send(8, 26, "뒤의 9개", "main", where=0.72); f.send(42, 26, "ack 1 + SACK", "shared", back=True); f.send(74, 26, "1:1449 다시", "main"); f.send(106, 26, "ack 15433", "good", back=True)
f.mark(0, "0ms", "left", "rest"); f.mark(68, "51ms", "left", "bad", True); f.mark(132, "102ms", "left", "good", True)
f.done()

f = Net("09-09", "백오프", "한 조각을 다섯 번 잃었을 때 기다린 시간", 0, "TLP까지 0.26초, 그 뒤 RTO로 0.25초, 0.51초, 1.02초, 2.05초를 기다려 4.1초 뒤에 도착해요")
f.spans(66, [("기다림", [(0, 0.265, "", "wait"), (0.265, 0.517, "", "wait"), (0.517, 1.029, "0.5", "wait"), (1.029, 2.053, "1.0", "wait"), (2.053, 4.1, "2.0", "wait")])], 4.1, x=96, w=600, h=48, ticks=(0, 0.52, 1.03, 2.05, 4.1), unit="초에 도착")
f.done()
