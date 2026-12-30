"""05-13 NDP와 SLAAC. 주소는 _examples/05-13의 실행 결과예요."""
from netfig import Net

f = Net("05-13", "대표", "주소의 앞과 뒤를 정하는 쪽이 달라요", 0, "라우터가 앞 64비트 2001:db8:1:1을 알려 주고, 컴퓨터가 뒤 64비트 9091:ec:df1e:4b59를 만들어요")
f.box(24, 66, 334, 56, "2001:db8:1:1", tone="main", size=18, code=True); f.box(362, 66, 334, 56, "9091:ec:df1e:4b59", tone="shared", size=18, code=True)
f.text(191, 150, "라우터가 알려 줘요", 15, "main", True, "middle"); f.text(529, 150, "컴퓨터가 만들어요", 15, "shared", True, "middle")
f.done()

f = Net("05-13", "두쌍", "묻고 답하기", 0, "RS로 라우터를 찾으면 RA로 답하고, NS로 이웃의 MAC을 물으면 NA로 답해요")
for y, a, at, b, bt, who, c in ((66, "RS", "라우터 있나요?", "RA", "앞부분은 이거예요", "라우터", "main"), (152, "NS", "이 주소 쓰는 분?", "NA", "저예요, MAC은…", "이웃", "shared")):
    f.box(24, y, 130, 66, "컴퓨터", tone="rest", size=16); f.box(566, y, 130, 66, who, tone=c, size=16)
    f.arrow(158, y + 22, 562, y + 22, "", tone="rest"); f.text(360, y + 15, f"{a}: {at}", 15, "plain", True, "middle")
    f.arrow(562, y + 54, 158, y + 54, "", tone=c); f.text(360, y + 47, f"{b}: {bt}", 15, c, True, "middle")
f.done()

f = Net("05-13", "요청노드", "뒤 24비트만 옮겨 써요", 0, "찾는 주소 2001:db8:1:1:200:5eff:fe00:530a의 뒤 24비트 00:530a가 멀티캐스트 주소 ff02::1:ff00:530a와 목적지 MAC 33:33:ff:00:53:0a에 그대로 들어가요")
for y, n, a, b in ((66, "찾는 주소", "2001:db8:1:1:200:5eff:fe", "00:530a"), (116, "IP 목적지", "ff02::1:ff", "00:530a"), (166, "MAC 목적지", "33:33:ff:", "00:53:0a")):
    f.text(24, y + 25, n, 15, "plain", True); f.box(140, y, 370, 38, a, tone="rest", size=16, code=True); f.box(514, y, 182, 38, b, tone="shared", size=17, code=True)
f.done()

f = Net("05-13", "세방법", "뒷부분의 끝자리", 0, "MAC으로 만들면 집과 카페에서 모두 530a, 비밀값으로 만들면 집에서는 늘 9cb3이고 카페에서는 c6c0, 임시 주소는 날마다 달라요")
f.grid(64, rows=[("MAC으로", [("530a", "bad"), ("530a", "bad"), ("530a", "bad")]), ("비밀값으로", [("9cb3", "main"), ("9cb3", "main"), ("c6c0", "good")]), ("임시", [("ff06", "shared"), ("또 다른 값", "plan"), ("dc4f", "rest")])], heads=["집", "집, 다음 날", "카페"], x=130, w=566)
f.done()

f = Net("05-13", "일생", "임시 주소 하나의 이틀", 0, "첫 하루는 새 연결에 쓰고, 다음 하루는 있던 연결만 유지하고, 이틀이 지나면 지워요")
f.spans(66, [("옛 주소", [(0, 1, "새 연결에 써요", "good"), (1, 2, "있던 연결만", "shared")]), ("새 주소", [(1, 2, "새 연결에 써요", "good")])], end=2, x=100, w=580, h=40, gap=10, ticks=[0, 1, 2], unit="일")
f.done()

f = Net("05-13", "변환", "MAC에서 뒤 64비트 만들기", 0, "00:00:5e:00:53:0a의 가운데에 ff:fe를 넣고 첫 바이트를 02로 바꾸면 0200:5eff:fe00:530a예요")
W = 68; X = 140
def row(y, n, cells):
    f.text(24, y + 25, n, 15, "plain", True)
    for i, (t, c) in cells: f.box(X + i * (W + 1.5), y, W - 2, 38, t, tone=c, size=16, code=True)
m = "00 00 5e 00 53 0a".split()
row(66, "MAC", [(i if i < 3 else i + 2, (t, "main")) for i, t in enumerate(m)])
row(116, "ff fe 넣기", [(i, (t, "shared" if t in ("ff", "fe") else "main")) for i, t in enumerate(m[:3] + ["ff", "fe"] + m[3:])])
row(166, "비트 뒤집기", [(i, (t, "bad" if i == 0 else "shared" if t in ("ff", "fe") else "main")) for i, t in enumerate(["02"] + m[1:3] + ["ff", "fe"] + m[3:])])
f.done()
