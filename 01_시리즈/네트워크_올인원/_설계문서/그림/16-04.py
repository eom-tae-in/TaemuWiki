"""16-04 Vary와 캐시 키. 값은 _examples/16-04 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8)."""
from netfig import Net

f = Net("16-04", "대표", "언어를 안 알려 주면 jun이 한국어를 받아요", 0, "답이 언어에 따라 다른데 Vary가 없으면, mina가 받아 둔 한국어 화면이 영어를 원하는 jun에게도 나가요. Vary를 붙이면 따로 저장해요")
f.grid(82, [("mina, 한국어", [("한국어", "good"), ("한국어", "good")]), ("jun, 영어", [("한국어", "bad"), ("영어", "good")])], ("Vary 없음", "Vary: Accept-Language"), 150, 546)
f.done()

f = Net("16-04", "이름표", "이름표가 같으면 같은 물건이에요", 0, "광고 번호가 붙으면 사람마다 다른 물건이 되어 모두 빗나가요. 답과 상관없는 click을 이름표에서 빼면 한 번만 만들어요")
f.match(72, [("주소 그대로", "/pic?click=[[1]]  /pic?click=[[2]]  /pic?click=[[3]]", "3번 만듦", "bad"), ("click을 뺌", "/pic", "1번 만듦", "good")], ("이름표", "캐시가 보는 것", "원본"), (130, 390, 110))
f.done()

f = Net("16-04", "오염", "나쁜 손님이 채운 답을 mina가 받아요", 0, "나쁜 손님이 X-Forwarded-Host에 가짜 이름을 넣어 먼저 불렀어요. 원본이 그 이름으로 링크를 만들었고, 캐시가 그 답을 mina에게도 줬어요")
f.box(24, 92, 150, 60, "나쁜 손님", sub="가짜 이름 헤더", tone="bad", size=16); f.box(24, 188, 150, 60, "mina", sub="평범한 요청", tone="main", size=16)
f.box(300, 140, 130, 60, "캐시", tone="shared", size=16); f.box(556, 140, 140, 60, "원본", sub="링크에 씀", tone="plan", size=16)
f.arrow(178, 122, 296, 158, "", tone="bad"); f.arrow(434, 170, 552, 170, "", tone="bad"); f.arrow(296, 184, 178, 218, "", tone="bad")
f.text(236, 230, "가짜 링크", 14, "bad", True, "middle"); f.text(236, 122, "먼저 옴", 14, "bad", True, "middle")
f.done()
