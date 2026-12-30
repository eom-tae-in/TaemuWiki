"""25-08 Spring Boot와 Redis와 Kafka와 MariaDB 구성. 시간은 _examples/25-08에서 2026-12-25에 한 번 잰 것이에요."""
from netfig import Net

f = Net("25-08", "대표", "앱은 이름으로, 사람은 localhost로", 0, "브라우저는 localhost:8080으로 api에 들어가고, api는 db:3306, redis:6379, kafka:9092로 불러요")
f.panel(268, 66, 428, 216, "Compose 네트워크", "main")
f.box(24, 146, 106, 56, "브라우저", tone="rest")
f.box(290, 146, 100, 56, "api", sub="8080", tone="main")
f.arrow(130, 174, 290, 174, tone="rest")
f.text(198, 162, "localhost:8080", 13, "rest", True, "middle", code=True)
for y, name, addr, ty in [(92, "MariaDB", "db:3306", 118), (154, "Redis", "redis:6379", 170), (216, "Kafka", "kafka:9092", 234)]:
    f.box(544, y, 130, 46, name, tone="good"); f.arrow(390, 174, 544, y + 23, tone="good")
f.text(452, 122, "db:3306", 14, "good", True, "middle", code=True)
f.text(484, 166, "redis:6379", 14, "good", True, "middle", code=True)
f.text(452, 236, "kafka:9092", 14, "good", True, "middle", code=True)
f.done()

f = Net("25-08", "두_주소", "앱이 있는 곳에 따라 적는 주소", 0, "컨테이너의 앱은 db:3306, redis:6379, kafka:9092를 적고, 내 컴퓨터의 앱은 localhost:3306, localhost:6379, localhost:29092를 적어요")
m, r = "main", "rest"
f.grid(82, [("MariaDB", [("db:3306", m), ("localhost:3306", r)]), ("Redis", [("redis:6379", m), ("localhost:6379", r)]), ("Kafka", [("kafka:9092", m), ("localhost:29092", "shared")])], ["컨테이너의 앱", "내 컴퓨터의 앱"], 130, 566, h=42)
f.done()

f = Net("25-08", "주소록", "Kafka는 다시 접속할 주소를 알려 줘요", 0, "내 컴퓨터에서 9092로 붙으면 Kafka가 kafka:9092로 다시 오라고 하는데 그 이름을 몰라 실패해요. 29092로 붙으면 localhost:29092로 다시 오라고 해서 돼요")
f.grid(82, [("9092로 접속", [("kafka:9092", "shared"), ("이름을 몰라요", "bad")]), ("29092로 접속", [("localhost:29092", "shared"), ("돼요", "good")])], ["Kafka가 알려 준 주소", "다시 접속하면"], 170, 526, h=44)
f.done()

f = Net("25-08", "준비", "켜진 것과 준비된 것은 달라요", 0, "컨테이너가 켜진 뒤 Redis는 0.2초, MariaDB는 5.4초, Kafka는 7.7초에 준비됐어요. api는 6.4초에 DB를 처음 불렀어요")
f.spans(76, [("Redis", [(0, 0.2, "", "bad"), (0.2, 10, "준비됨", "good")]), ("MariaDB", [(0, 5.4, "준비 중", "bad"), (5.4, 10, "준비됨", "good")]), ("Kafka", [(0, 7.7, "준비 중", "bad"), (7.7, 10, "준비됨", "good")]), ("api", [(0, 6.4, "앱을 켜는 중", "rest"), (6.4, 10, "DB를 불러요", "main")])], 10, x=110, w=570, ticks=(0, 5.4, 6.4, 7.7), unit="초")
f.done()
