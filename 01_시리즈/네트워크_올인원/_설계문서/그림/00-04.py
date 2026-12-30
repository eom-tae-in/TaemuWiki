"""00-04 네트워크 실습 환경 준비"""
from netfig import Net

f = Net("00-04", "대표", "내 컴퓨터 안의 작은 네트워크", 0, "내 컴퓨터 안의 Docker 안에 client와 server 두 컨테이너가 있고 둘만의 네트워크로 이어져요")
f.panel(24, 66, 672, 172, "내 컴퓨터", "rest"); f.panel(176, 88, 504, 134, "Docker: netlab 172.28.0.0/24", "good")
f.box(40, 126, 116, 58, "인터넷 연결", tone="rest", size=15); f.box(196, 134, 170, 66, "client", "172.28.0.10", tone="main", size=17); f.box(490, 134, 170, 66, "server", "172.28.0.20", tone="shared", size=17)
f.arrow(368, 156, 488, 156, "ping", tone="main"); f.arrow(488, 182, 368, 182, tone="shared")
f.done()
