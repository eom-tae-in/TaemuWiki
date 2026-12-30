"""30-25 장애 HTTP 401. 결과는 _examples/30-25에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-25", "대표", "문을 지나며 사라진 열쇠", 260, "손님은 api_key 헤더를 보냈지만 nginx가 밑줄이 든 이름을 버려서, 앱은 열쇠를 못 받고 401을 줘요")
f.box(24, 110, 170, 90, "제휴사", sub="보냈어요", tone="good", size=18)
f.box(274, 110, 170, 90, "nginx", sub="말없이 버림", tone="shared", size=18)
f.box(526, 110, 170, 90, "앱", sub="안 왔어요", tone="bad", size=18)
f.arrow(194, 140, 274, 140, ""); f.text(234, 94, "api_key", 15, "good", True, "middle", code=True)
f.arrow(444, 140, 526, 140, ""); f.text(485, 94, "(없음)", 15, "bad", True, "middle")
f.arrow(526, 176, 444, 176, ""); f.arrow(274, 176, 194, 176, ""); f.text(485, 226, "401", 17, "bad", True, "middle"); f.text(234, 226, "401", 17, "bad", True, "middle")
f.done()

f = Net("30-25", "토큰의_끝", "토큰이 끝난 뒤 스프링이 봐주는 시간", 0, "exp가 지나도 스프링은 60초를 더 받아 줘요. 그 뒤부터 401이에요")
f.spans(80, [("토큰에 적힌 기간", [(0, 120, "살아 있음", "good")]), ("서버의 답", [(0, 180, "200", "good"), (180, 240, "401", "bad")])], end=240, x=170, w=510, h=42, gap=16, ticks=[0, 60, 120, 180, 240], unit="초")
f.done()
