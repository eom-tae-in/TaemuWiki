"""17-01 사용자 공간과 커널 공간. 값은 _examples/17-01 실습에서 2026-12-24에 본 것이에요(Linux 6.18, x86-64 가상 머신)."""
from netfig import Net

f = Net("17-01", "대표", "앱은 네트워크 카드를 직접 못 만져요", 268, "앱과 라이브러리는 사용자 공간에 있고, 소켓과 TCP와 드라이버는 커널 공간에 있어요. 앱은 read와 write 같은 시스템 콜로만 경계를 넘어요")
f.box(24, 56, 672, 78, "", tone="main"); f.text(44, 100, "사용자 공간", 15, "main", True)
f.box(150, 73, 526, 44, "앱: guest.read(b)", tone="main", size=15)
f.box(24, 180, 672, 78, "", tone="shared"); f.text(44, 224, "커널 공간", 15, "shared", True)
f.box(150, 197, 160, 44, "소켓과 버퍼", tone="shared", size=15); f.box(333, 197, 160, 44, "TCP와 IP", tone="shared", size=15); f.box(516, 197, 160, 44, "카드 드라이버", tone="shared", size=15)
f.arrow(230, 134, 230, 194, "", tone="bad"); f.text(246, 162, "시스템 콜로만 넘어가요", 15, "bad", True)
f.done()

f = Net("17-01", "코드와_시스템_콜", "자바 한 줄이 커널에 부탁한 것", 0, "ServerSocket을 만들면 socket, bind, listen을 부르고, accept와 read와 write는 같은 이름의 시스템 콜을 하나씩 불러요")
f.match(72, [("ServerSocket(8080)", "socket(…) = [[5]]\nbind(5, … 8080 …) = 0\nlisten(5, 50) = 0", "문을 열었음", "main"), ("door.accept()", "accept(5, …) = [[6]]", "손님 6번", "good"),
             ("read(b)", "read(6, \"GET / HTTP…\", 1000) = [[77]]", "77바이트", "good"), ("write(…)", "write(6, \"HTTP/1.1 200…\", 41) = [[41]]", "41바이트", "good")], ("자바", "strace가 본 시스템 콜", "돌아온 것"), (170, 370, 100))
f.done()

f = Net("17-01", "비용", "한 번에 걸리는 시간", 0, "함수를 부르는 데 0.4ns, 시스템 콜에 90ns, 다른 프로세스로 바뀌는 데 1,200ns쯤 걸렸어요")
f.bars(72, [("함수 부르기", 0.4, "0.4ns", "good"), ("시스템 콜", 90, "90ns", "shared"), ("문맥 교환", 1200, "약 1,200ns", "bad")], 1200, x=140, w=430)
f.done()

f = Net("17-01", "기다리는_동안", "기다리는 앱은 CPU를 안 써요", 0, "앱 A가 read로 데이터를 기다리면 커널이 A를 재우고 B를 돌려요. 데이터가 오면 A를 다시 깨워요. 길이는 보기예요")
f.spans(66, [("앱 A", [(0, 3, "실행", "main"), (3, 7, "read()에서 잠듦", "wait"), (7, 10, "실행", "main")]), ("앱 B", [(3, 7, "실행", "good")])], 10, ticks=(), grid=False)
f.done()
