"""07-09 IPv6 환경의 NAT. 접두사 계산은 RFC 6296의 예, 캡처와 방화벽 결과는 _examples/07-09를 커널 6.8에서 돌려 본 거예요."""
from importlib import import_module
from netfig import Net

f = Net("07-09", "대표", "밖에서 먼저 온 연결은", 0, "IPv4와 NAT는 갈 곳을 몰라 막히고, IPv6만 있으면 닿고, IPv6와 방화벽은 막혀요")
for i, (name, sub, tone, end) in enumerate((("IPv4와 NAT", "갈 곳을 모름", "rest", None), ("IPv6만", "막는 것이 없음", "bad", "컴퓨터에 닿음"), ("IPv6와 방화벽", "허락한 적 없음", "good", None))):
    y = 72 + i * 66
    f.box(24, y, 110, 50, "밖", tone="rest", size=16); f.arrow(138, y + 25, 216, y + 25, "", tone="rest"); f.box(220, y, 220, 50, name, sub, tone=tone, size=16); f.arrow(444, y + 25, 522, y + 25, "", tone=tone)
    if end: f.box(526, y, 170, 50, end, tone="bad", size=16)
    else: f.empty(526, y, 170, 50, "막힘")
f.done()

f = Net("07-09", "세_가지", "무엇을 무엇으로 바꾸나", 0, "NAT66은 여러 IPv6를 주소 하나와 포트로, NPTv6는 앞부분만 1대1로, NAT64는 IPv6를 IPv4 하나와 포트로 바꿔요")
f.grid(80, [("NAT66", [("IPv6 여럿", "main"), ("IPv6 하나와 포트", "shared")]), ("NPTv6", [("앞부분 A, 뒷부분", "main"), ("앞부분 B, 뒷부분", "good")]), ("NAT64", [("IPv6 여럿", "main"), ("IPv4 하나와 포트", "plan")])], heads=("안쪽", "바깥쪽"), x=110, w=560, h=44, size=16)
f.done()

f = Net("07-09", "방화벽", "NAT 없이 이었을 때", 0, "나가는 연결은 방화벽이 있어도 되고, 밖에서 온 연결은 방화벽이 없으면 되고 있으면 시간 초과예요")
f.grid(80, [("방화벽 없음", [("됨", "good"), ("들어옴", "bad")]), ("방화벽 있음", [("됨", "good"), ("시간 초과", "good")])], heads=("pc에서 밖으로", "밖에서 pc로"), x=140, w=520, h=44, size=17)
f.done()

bytesbar = import_module("04-01").bytesbar
f = Net("07-09", "자리", "앞 48비트를 바꾸면", 0, "접두사 48비트가 바뀌고 서브넷 16비트가 조정되고 인터페이스 ID 64비트는 그대로예요")
for y, a, b, t in ((94, "fd01:0203:0405", "0001", "main"), (178, "2001:0db8:0001", "d550", "good")):
    bytesbar(f, y, 46, [(a, 48, t), (b, 16, "shared"), ("0000:0000:0000:1234", 64, "rest")])
for x, n, c in ((150, "접두사 48", "plain"), (317, "서브넷 16", "plain"), (527, "인터페이스 ID 64", "plain")): f.text(x, 82, n, 14, c, True, "middle")
for x, n, c in ((150, "바꿈", "good"), (317, "조정", "shared"), (527, "그대로", "rest")): f.text(x, 164, n, 15, c, True, "middle")
f.done()

f = Net("07-09", "상쇄", "조각의 합은 달라져도 전체 합은 같아요", 0, "안쪽은 030a, 0001, 1234의 합이 153f이고 바깥쪽은 2dba, d550, 1234의 합이 153f예요")
f.grid(80, [("안쪽", [("030a", "main"), ("0001", "shared"), ("1234", "rest"), ("153f", "plain")]), ("바깥쪽", [("2dba", "good"), ("d550", "shared"), ("1234", "rest"), ("153f", "plain")])], heads=("접두사의 합", "서브넷", "뒷부분", "전체 합"), x=110, w=560, h=44, size=18)
f.done()

f = Net("07-09", "캡처", "주소는 바뀌고 체크섬은 그대로", 0, "라우터 안쪽의 출발지 fd01:203:405:1::1234와 바깥쪽의 2001:db8:1:d550::1234의 체크섬이 모두 0x4b42예요")
f.grid(80, [("안쪽", [("fd01:203:405:1::1234", "main"), ("0x4b42", "good")]), ("바깥쪽", [("2001:db8:1:d550::1234", "shared"), ("0x4b42", "good")])], heads=("출발지", "TCP 체크섬"), x=110, w=560, h=44, size=16)
f.done()
