"""27-16 AZ 하나가 멈췄을 때. 값은 _examples/27-16에서 2026-12-25에 본 것이에요."""
from netfig import Net
tone = lambda v: "good" if v >= 95 else "shared" if v >= 60 else "bad"
cells = lambda vs: [(f"{v}%", tone(v)) for v in vs]
heads = [f"{s}초" for s in range(0, 40, 5)]

f = Net("27-16", "대표", "AZ a가 10초에 멈췄을 때 성공한 요청", 0, "요청은 1초에 70번이에요. 서버가 AZ마다 한 대면 20초쯤 잠깐 돌아오는 듯하다가 0%가 되고, AZ마다 두 대면 25초부터 100%로 돌아와요")
f.grid(78, heads=heads, rows=[("서버 2대", cells([100, 100, 30, 37, 93, 3, 0, 0])), ("서버 4대", cells([100, 100, 32, 27, 89, 100, 100, 100]))], x=110, w=586, h=44, size=14)
f.done()

f = Net("27-16", "여유", "평소에 30대가 필요할 때 켜 둘 서버", 0, "AZ가 2개면 60대, 3개면 45대, 4개면 40대예요")
f.bars(74, [("AZ 2개", 60, "60대", "bad"), ("AZ 3개", 45, "45대", "shared"), ("AZ 4개", 40, "40대", "good")], most=60, x=120, w=500, h=32, gap=12)
f.done()

f = Net("27-16", "줄", "서버 2대, 줄의 길이만 다를 때", 0, "줄이 끝없으면 한 대가 감당하는 50번도 모두 늦어 0%가 되고, 줄을 10명으로 자르면 71%는 제때 답해요")
f.grid(78, heads=heads, rows=[("줄이 끝없음", cells([100, 100, 30, 37, 93, 3, 0, 0])), ("줄은 10명", cells([100, 100, 31, 34, 72, 71, 71, 71]))], x=120, w=576, h=44, size=14)
f.done()

f = Net("27-16", "의존", "AZ a가 멈춘 뒤 app-c에서 불러 보면", 0, "app-c는 살아 있지만 AZ a에만 있는 DB와 Redis는 안 되고, AZ c의 NAT Gateway로 나가는 결제사는 돼요")
f.panel(24, 70, 250, 196, "AZ a (멈춤)", "bad"); f.panel(294, 70, 402, 196, "AZ c", "good")
f.box(314, 156, 120, 60, "app-c", tone="good")
for y, n in ((110, "db"), (186, "redis")): f.box(54, y, 130, 48, n, tone="rest"); f.arrow(312, 176 if y == 110 else 200, 188, y + 24, "", tone="bad", dashed=True)
f.box(540, 110, 130, 48, "db-2", tone="good"); f.box(540, 200, 130, 48, "nat-c", tone="good")
f.arrow(436, 176, 537, 136, "이름이 바뀐 뒤", tone="main"); f.arrow(436, 198, 537, 222, "결제사", tone="good")
f.done()

f = Net("27-16", "느림", "상태 확인은 둘 다 정상인데", 0, "AZ a의 서버가 1.5초씩 걸려도 상태 확인은 통과해요. 존 이동으로 AZ a를 빼면 0.2초로 돌아와요")
f.bars(74, [("그대로 두면", 1.5, "p90 1.50초", "bad"), ("AZ a를 빼면", 0.2, "p90 0.20초", "good")], most=1.5, x=140, w=440, h=36, gap=14)
f.done()
