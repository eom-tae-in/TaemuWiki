"""06-09 ECMP와 비대칭 라우팅, 정책 라우팅. 흐름의 갈림과 버림은 _examples/06-03 실습의 결과예요."""
from importlib import import_module
from netfig import Net
diamond = import_module("06-01").diamond

f = Net("06-09", "대표", "SYN은 위로, SYN-ACK는 아래로", 0, "요청은 위쪽 방화벽을 지나 서버에 도착하지만, 응답은 요청을 못 본 아래쪽 방화벽에서 버려져요")
f.box(24, 126, 110, 60, "사용자", tone="main", size=18); f.box(586, 126, 110, 60, "서버", tone="main", size=18)
f.box(280, 72, 160, 60, "방화벽", "SYN을 기록함", tone="good", size=17); f.box(280, 186, 160, 60, "방화벽", "처음 보는 연결", tone="bad", size=17)
f.arrow(138, 146, 276, 106, "", tone="good"); f.arrow(444, 106, 582, 146, "", tone="good"); f.arrow(582, 170, 444, 214, "", tone="bad"); f.line(276, 214, 138, 170, "rest", True)
f.text(200, 112, "SYN", 16, "good", True, "middle"); f.text(530, 222, "SYN-ACK", 16, "bad", True, "middle")
f.done()

f = Net("06-09", "단위", "도착 순서: 패킷마다와 연결마다", 0, "패킷마다 길을 나누면 1 3 2 4로 뒤바뀌어 도착하고, 연결마다 나누면 1 2 3 4 그대로 도착해요")
f.grid(76, [("패킷마다", [("1", "main"), ("3", "bad"), ("2", "bad"), ("4", "main")]), ("연결마다", [("1", "main"), ("2", "main"), ("3", "main"), ("4", "main")])], heads=("먼저", "", "", "나중"), x=130, w=560, h=44, size=17)
f.done()

f = Net("06-09", "해시", "포트만 다른 연결 12개", 0, "IP만 넣으면 12개가 모두 r2로 가고, 포트까지 넣으면 r2로 7개, r3로 5개가 가요")
for row, (n, k) in enumerate((("IP만 (L3)", 12), ("포트까지 (L4)", 7))):
    y = 74 + row * 62; f.text(24, y + 27, n, 16, "plain", True)
    for i in range(12): f.box(164 + i * 36, y, 32, 40, "r2" if i < k else "r3", tone="main" if i < k else "shared", size=14)
    f.text(608, y + 27, "12 : 0" if k == 12 else "7 : 5", 17, "plain", True)
f.done()

f = Net("06-09", "이동", "길 다섯 중 하나가 빠질 때 옮기는 연결", 0, "나머지 연산은 80%, 구간 나누기는 최대 50%, 가장 무거운 짝 고르기는 20%가 옮겨요")
f.bars(74, [("나머지 연산", 80, "80%", "bad"), ("구간 나누기", 50, "최대 50%", "shared"), ("무거운 짝(HRW)", 20, "20%", "good")], 80, x=160, w=420, h=32, gap=12)
f.done()

f = Net("06-09", "역방향", "eth1로 들어왔는데, 돌아가는 길은 eth0", 0, "엄격하면 문이 달라서 버리고, 느슨하면 돌아가는 길이 있으니 통과해요")
f.grid(76, [("엄격 (1)", [("문이 다르다", "bad"), ("버림", "bad")]), ("느슨 (2)", [("길은 있다", "good"), ("통과", "good")])], heads=("검사", "결과"), x=130, w=500, h=44, size=17)
f.done()

f = Net("06-09", "정책", "443으로 가는 pc의 패킷", 0, "0번 규칙의 local 표에는 없고, 100번 규칙의 조건에 맞아 100번 표에서 r3로 가요. 32766번 main 표는 보지 않아요")
f.grid(76, [("규칙 0", [("모두", "plain"), ("local", "plain"), ("없음, 다음으로", "rest")]), ("규칙 100", [("443으로", "good"), ("100번 표", "good"), ("r3로 보냄", "good")]), ("규칙 32766", [("모두", "rest"), ("main", "rest"), ("안 봄", "rest")])], heads=("조건", "볼 표", "결과"), x=130, w=560, h=42, size=16)
f.done()

f = Net("06-09", "버림", "443 접속: 응답이 r3에서 사라져요", 0, "SYN은 r1, r2, r4를 지나 server에 도착하지만 SYN-ACK는 r4에서 r3로 가서 버려져요")
diamond(f, 72, go=("32", "33", "35", "37"), back=("36",), names=False)
f.text(258, 104, "SYN", 16, "good", True, "end"); f.text(442, 226, "SYN-ACK", 16, "bad", True, "start"); f.text(304, 232, "버림", 16, "bad", True, "end")
f.done()
