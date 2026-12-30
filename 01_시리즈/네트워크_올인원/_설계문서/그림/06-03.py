"""06-03 정적 라우팅과 동적 라우팅. 관리 거리는 FRR 문서의 처음 값이고 경로는 _examples/06-03 실습의 결과예요."""
from importlib import import_module
from netfig import Net
diamond = import_module("06-01").diamond

f = Net("06-03", "대표", "본사는 예비로, IDC는 그대로 주 회선으로", 0, "본사의 요청은 예비 회선으로 IDC에 도착하지만 IDC의 응답은 끊긴 주 회선으로 나가 사라져요")
f.box(24, 80, 130, 130, "본사", "예비로 바꿈", tone="main", size=18); f.box(566, 80, 130, 130, "IDC", "그대로", tone="shared", size=18)
f.text(360, 88, "주 회선", 15, "bad", True, "middle"); f.arrow(562, 116, 396, 116, "", tone="bad", dashed=True); f.empty(314, 98, 78, 36, "끊김"); f.line(158, 116, 310, 116, "rest", True); f.text(480, 140, "응답", 16, "bad", True, "middle")
f.text(360, 212, "예비 회선", 15, "good", True, "middle"); f.arrow(158, 184, 562, 184, "", tone="good"); f.text(250, 174, "요청", 16, "good", True, "middle")
f.done()

f = Net("06-03", "순서", "비교하는 것이 단계마다 달라요", 0, "처음에 접두사 길이, 길이가 같으면 관리 거리, 방법까지 같으면 메트릭을 봐요")
xs = (24, 266, 508)
for x, n, s, t in zip(xs, ("접두사 길이", "관리 거리", "메트릭"), ("긴 것", "작은 것", "작은 것"), ("main", "shared", "good")): f.box(x, 90, 188, 66, n, s, tone=t, size=18)
for x, w in ((216, "같으면"), (458, "같으면")): f.arrow(x, 123, x + 46, 123, "", tone="rest"); f.text(x + 23, 84, w, 14, "rest", True, "middle")
f.done()

f = Net("06-03", "거리", "믿는 순서 (작을수록 먼저)", 0, "직접 연결 0, 정적 1, eBGP 20, OSPF 110, RIP 120, iBGP 200")
f.bars(74, [("직접 연결", 0, "0", "good"), ("정적", 1, "1", "good"), ("eBGP", 20, "20", "main"), ("OSPF", 110, "110", "main"), ("RIP", 120, "120", "main"), ("iBGP", 200, "200", "rest")], 200, x=130, w=470, h=28, gap=10)
f.done()

f = Net("06-03", "예비", "주 경로가 사라지면 예비가 올라와요", 0, "평소에는 거리 1인 172.28.33.3만 표에 있고, eth1이 꺼지면 거리 200인 172.28.34.4가 표에 들어가요")
f.panel(24, 66, 326, 162, "평소", "rest"); f.panel(370, 66, 326, 162, "eth1이 꺼진 뒤", "rest")
f.box(40, 102, 294, 50, "via 172.28.33.3", "거리 1, 표에 있음", tone="good", size=15, code=True); f.box(40, 164, 294, 50, "via 172.28.34.4", "거리 200, 대기", tone="rest", size=15, code=True)
f.empty(386, 102, 294, 50, "사라짐"); f.box(386, 164, 294, 50, "via 172.28.34.4", "거리 200, 표에 있음", tone="good", size=15, code=True)
f.done()

f = Net("06-03", "안쪽", "여러 곳에서 배운 경로를 하나로", 0, "커널의 연결 경로 0, 정적 1, bgpd 20 또는 200, ospfd 110, ripd 120이 zebra에 모이고 하나만 커널의 FIB로 가요")
for i, (n, d) in enumerate((("직접 연결", "0"), ("정적 설정", "1"), ("bgpd", "20, 200"), ("ospfd", "110"), ("ripd", "120"))):
    f.box(24 + i * 137, 72, 124, 54, n, d, tone="main", size=16); f.arrow(86 + i * 137, 130, 262 + i * 49, 166, "", tone="rest")
f.box(180, 170, 360, 56, "zebra", "거리가 가장 작은 하나", tone="shared", size=17); f.arrow(360, 230, 360, 262, "", tone="good"); f.box(260, 266, 200, 44, "커널의 FIB", tone="good", size=17)
f.done()

f = Net("06-03", "한쪽", "요청은 r3로, 응답은 r2로", 0, "r1과 r2 사이의 33.0 링크가 끊겼어요. 요청은 r1, r3, r4로 가고, 응답은 r4가 r2로 보내서 사라져요")
diamond(f, 72, cut="33", go=("32", "34", "36", "37"), back=("35",), names=False)
f.text(360, 278, "요청", 16, "good", True, "middle"); f.text(446, 112, "응답", 16, "bad", True, "start")
f.done()
