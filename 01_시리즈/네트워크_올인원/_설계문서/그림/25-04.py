"""25-04 컨테이너의 localhost. 결과는 _examples/25-01의 상자에서 2026-12-25에 본 것이에요(Docker 29.10.2)."""
from netfig import Net

# 대표: 방마다 자기 localhost
n = Net("25-04", "대표", "방마다 자기 localhost가 있어요", 0, "서버와 app 컨테이너와 redis 컨테이너가 저마다 자기 127.0.0.1을 가져요. app이 localhost:6379를 부르면 app 자신을 부르는 것이라 거절돼요. redis:6379로 불러야 닿아요.")
n.panel(24, 66, 672, 216, "서버", "rest")
n.panel(44, 104, 244, 160, "app 컨테이너", "main")
n.panel(456, 104, 220, 160, "redis 컨테이너", "good")
n.box(64, 140, 204, 40, "앱", tone="main")
n.box(64, 202, 204, 48, "localhost:6379", sub="아무도 없음", tone="bad")
n.box(476, 140, 180, 40, "Redis 6379", tone="good")
n.arrow(166, 180, 166, 202, tone="bad")
n.arrow(268, 160, 476, 160, tone="good")
n.text(372, 148, "redis:6379", 15, "good", True, "middle", code=True)
n.done()

# 여는 주소: 누구에게 닿나
n = Net("25-04", "여는_주소", "앱이 연 주소마다 부를 수 있는 곳", 0, "앱이 127.0.0.1로 열면 같은 컨테이너 안에서만 되고, 0.0.0.0으로 열면 이웃 컨테이너와 -p로 온 손님도 돼요.")
ok, no = ("돼요", "good"), ("거절", "rest")
n.grid(82, [("127.0.0.1:8080", [ok, no, no]), ("0.0.0.0:8080", [ok, ok, ok])], ["컨테이너 안", "이웃 컨테이너", "-p로 온 손님"], 190, 506)
n.done()

# 서버의 프로그램 부르기
n = Net("25-04", "서버_부르기", "서버의 프로그램이 연 주소마다 부를 수 있는 곳", 0, "서버의 프로그램이 127.0.0.1로 열면 컨테이너가 못 부르고, 172.17.0.1로 열면 컨테이너만 부르고, 0.0.0.0으로 열면 바깥의 손님까지 불러요.")
n.grid(82, [("127.0.0.1", [ok, no, no]), ("172.17.0.1", [ok, ok, no]), ("0.0.0.0", [ok, ok, ("돼요", "bad")])], ["서버 자신", "컨테이너", "바깥의 손님"], 160, 536)
n.done()

# 한 방 쓰기
n = Net("25-04", "한_방", "두 컨테이너가 네트워크 하나를 함께 써요", 0, "side를 --network container:web으로 켜면 둘이 같은 주소와 같은 localhost를 써요. 포트는 서로 달라야 해요.")
n.panel(24, 66, 672, 124, "네트워크 하나: 172.17.0.2", "shared")
n.box(56, 110, 230, 56, "web", sub="8080", tone="main")
n.box(434, 110, 230, 56, "side", sub="9090", tone="plan")
n.arrow(434, 128, 286, 128, tone="plan")
n.arrow(286, 150, 434, 150, tone="main")
n.text(360, 118, "localhost:8080", 14, "plan", True, "middle", code=True)
n.text(360, 172, "localhost:9090", 14, "main", True, "middle", code=True)
n.done()
