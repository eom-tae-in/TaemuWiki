"""25-07 Docker Desktop과 Linux의 차이. 구조는 Docker의 문서로 확인했어요(2026-12-25). 컨테이너에서 맥의 127.0.0.1을 부르는 것은 Docker 포럼의 답이에요."""
from netfig import Net

f = Net("25-07", "대표", "맥에서 컨테이너까지", 0, "맥의 터미널이 localhost:8080을 부르면 com.docker.backend가 받아 가상 머신으로 넘겨요. docker0과 컨테이너의 주소 172.17.0.2는 가상 머신 안에만 있어요")
f.panel(24, 66, 672, 196, "맥", "rest")
f.box(44, 142, 132, 60, "터미널", sub="localhost:8080", tone="main")
f.box(212, 142, 176, 60, "Docker의 프로그램", sub="com.docker.backend", tone="shared", size=15)
f.panel(424, 90, 256, 156, "가상 머신(Linux)", "good")
f.text(552, 228, "docker0", 15, "rest", True, "middle", code=True)
f.box(452, 142, 200, 60, "컨테이너", sub="172.17.0.2:8080", tone="good")
f.arrow(176, 172, 212, 172, tone="main"); f.arrow(388, 172, 452, 172, tone="shared")
f.done()

f = Net("25-07", "되는_것", "같은 명령, 다른 결과", 0, "컴퓨터에서 localhost:8080은 둘 다 돼요. 컨테이너의 주소 172.17.0.2:8080은 Linux에서만 돼요. 컨테이너가 컴퓨터의 127.0.0.1로만 연 프로그램을 부르면 Linux에서는 거절, Docker Desktop에서는 돼요")
ok, no = ("돼요", "good"), ("안 돼요", "bad")
f.grid(82, [("localhost:8080", [ok, ok]), ("172.17.0.2:8080", [ok, no]), ("컨테이너 → 127.0.0.1만 연 앱", [no, ok])], ["Linux 서버", "Docker Desktop"], 260, 436, h=42)
f.done()
