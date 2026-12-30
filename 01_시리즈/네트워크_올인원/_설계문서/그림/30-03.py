"""30-03 장애 UnknownHostException. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-03", "대표", "환경 변수에 적힌 값과 자바가 찾은 주소", 0, "뒤에 빈칸이 하나 있거나 http://가 붙으면 없는 이름이에요. 빈 값은 오류 없이 내 컴퓨터가 돼요")
rows = [('"pay.example.com"', "198.51.100.77", "good"), ('"pay.example.com "', "UnknownHostException", "bad"), ('"http://pay.example.com"', "UnknownHostException", "bad"), ('""', "127.0.0.1 (내 컴퓨터)", "shared")]
for k, (a, b, tone) in enumerate(rows):
    y = 78 + k * 50; f.box(24, y, 290, 38, a, tone="plain", size=16); f.arrow(320, y + 19, 366, y + 19, ""); f.box(372, y, 324, 38, b, tone=tone, size=16)
f.done()

f = Net("30-03", "기억", "없던 이름을 3초에 만들었을 때", 0, "이름은 3초부터 있지만 앱은 10초까지 실패해요. 첫 실패를 10초 동안 기억하기 때문이에요")
f.spans(80, [("dig", [(0, 3, "없음", "bad"), (3, 14, "198.51.100.77", "good")]), ("앱", [(0, 10, "실패 (첫 실패를 기억)", "bad"), (10.1, 14, "성공", "good")])], end=14, x=90, w=580, h=36, gap=12, ticks=[0, 3, 10, 14], unit="초")
f.done()
