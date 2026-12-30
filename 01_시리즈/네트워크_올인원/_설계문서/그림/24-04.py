"""24-04 ss와 netstat와 lsof. 값은 _examples/24-04에서 2026-12-24에 본 것이에요(iproute2 6.1, Linux 6.18)."""
from netfig import Net

f = Net("24-04", "대표", "쌓인 칸을 보면 누가 일을 안 하는지 알아요", 0, "내 앱이 안 읽으면 Recv-Q에 2만 바이트가, 내 앱이 연결을 안 받으면 LISTEN 줄의 Recv-Q에 6개가, 상대가 답이 없으면 Send-Q에 5천 바이트가 쌓여요")
f.grid(82, [("데이터를 안 읽음", [("ESTAB", "rest"), ("20000", "bad"), ("0", "rest")]), ("연결을 안 받음", [("LISTEN", "rest"), ("6", "bad"), ("5", "rest")]), ("상대가 답이 없음", [("ESTAB", "rest"), ("0", "rest"), ("5000", "bad")])],
       ["State", "Recv-Q", "Send-Q"], 190, 506, h=40)
f.done()

f = Net("24-04", "공간", "ss는 자기가 있는 공간의 소켓만 봐요", 0, "호스트의 셸에서 ss를 치면 컨테이너 안의 nginx가 연 443번이 안 보여요. 컨테이너의 네트워크 공간으로 들어가서 ss를 쳐야 보여요")
f.panel(24, 64, 672, 150, "서버(호스트)", "rest")
f.box(48, 112, 250, 44, "ss -ltn", tone="rest", size=15); f.text(173, 184, "443번이 안 보임", 15, "bad", True, "middle")
f.panel(372, 88, 300, 110, "컨테이너의 네트워크 공간", "main")
f.box(396, 134, 252, 44, "nginx :443", tone="main", size=15)
f.done()

f = Net("24-04", "빠르기", "연결 9,000개(소켓 18,000개)를 보여 주는 시간", 0, "ss 0.04초, netstat 0.09초, 프로세스까지 찾는 ss -p는 0.19초, lsof는 0.27초예요")
f.bars(74, [("ss -tn", 39, "0.04초", "good"), ("netstat -tn", 88, "0.09초", "shared"), ("ss -tnp", 186, "0.19초", "shared"), ("lsof -i", 269, "0.27초", "bad")], 280, x=130, w=480)
f.done()
