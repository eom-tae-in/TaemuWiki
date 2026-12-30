"""16-08 AWS CloudFront. 값은 2026-12-24에 확인한 CloudFront 개발자 안내서의 표를 _examples/16-08/Policy.java로 셈한 것이에요."""
from netfig import Net

f = Net("16-08", "대표", "mina의 요청이 원본에 닿을 때", 0, "CachingOptimized만 켜면 CloudFront가 Authorization과 Cookie를 지우고 User-Agent와 Host를 자기 것으로 바꿔서 원본에 보내요")
f.grid(82, [("Authorization", [("Bearer mina", "main"), ("지워짐", "bad")]), ("Cookie", [("SESSION=mina", "main"), ("지워짐", "bad")]),
            ("User-Agent", [("Chrome", "main"), ("Amazon CloudFront", "shared")])], ("브라우저가 보낸 것", "원본이 받은 것"), 160, 536)
f.done()

f = Net("16-08", "두_정책", "보내는 것과 나누는 것은 달라요", 236, "이름표에 넣은 것은 원본에도 가요. 원본에 보내기만 하는 것은 이름표에 없어서, 그 값으로 답이 달라지면 손님끼리 섞여요")
f.box(24, 62, 672, 156, "", tone="plan"); f.text(44, 90, "원본에 보내는 것 (원본 요청 정책이 더함)", 15, "plan", True)
f.box(44, 108, 340, 90, "", tone="good"); f.text(64, 136, "이름표에도 넣는 것 (캐시 정책)", 15, "good", True); f.text(64, 172, "주소, ?sort=, Accept-Encoding", 14, "plain")
f.text(412, 144, "Authorization", 14, "plain"); f.text(412, 172, "다르면 답이 섞여요", 14, "bad", True)
f.done()

f = Net("16-08", "얼마나_두나", "같은 헤더인데 정책마다 두는 시간이 달라요", 0, "헤더가 없으면 CachingOptimized는 1일을 둬요. private, no-store를 붙여도 최소 시간인 1초는 둬요")
f.grid(82, [("(없음)", [("1일", "bad"), ("안 둠", "rest"), ("안 둠", "rest")]), ("max-age=600", [("10분", "good"), ("10분", "good"), ("안 둠", "rest")]),
            ("private, no-store", [("1초", "bad"), ("안 둠", "good"), ("안 둠", "good")])], ("CachingOptimized", "UseOrigin…Headers", "CachingDisabled"), 180, 516)
f.done()
