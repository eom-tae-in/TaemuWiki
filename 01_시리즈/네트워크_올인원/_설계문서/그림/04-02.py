"""04-02 Ethernet 프레임과 오류 검출. 검사 결과는 _examples/04-02/EthernetFcs.java의 출력이에요."""
import importlib
from netfig import Net
bytesbar = importlib.import_module("04-01").bytesbar

f = Net("04-02", "대표", "hello를 보내는 데 케이블은 84바이트를 써요", 0, "시작 8, 헤더 14, hello 5, 채운 0이 41, FCS 4, 쉼 12를 더하면 84바이트예요")
bytesbar(f, 80, 54, [("시작 8", 8, "rest", 1), ("헤더 14", 14, "main"), ("hello 5", 5, "good", 1), ("0으로 채움 41", 41, "shared"), ("FCS 4", 4, "plan", 1), ("쉼 12", 12, "rest", 1)])
f.done()

f = Net("04-02", "칸", "프레임의 다섯 칸", 0, "목적지 6, 출발지 6, 종류 2, 데이터 46에서 1500, FCS 4바이트이고 CRC는 FCS 앞까지 전부를 검사해요")
x = 24
for n, s, w, t in (("목적지", "6", 104, "main"), ("출발지", "6", 104, "main"), ("종류", "2", 64, "shared"), ("데이터 (IP 패킷)", "46~1500", 304, "good"), ("FCS", "4", 80, "plan")):
    f.box(x, 76, w, 60, n, s, tone=t, size=16); x += w + 4
for a, b, y, s in ((24, 610, 152, "CRC가 검사하는 범위"), (24, 694, 186, "64~1518바이트")): f.line(a, y, b, y, "rest", False, 2); f.line(a, y - 6, a, y + 6, "rest"); f.line(b, y - 6, b, y + 6, "rest"); f.text((a + b) / 2, y + 18, s, 13, "rest", True, "middle")
f.done()

f = Net("04-02", "구분", "같은 2바이트, 크기로 구분해요", 0, "1500 이하면 길이, 1536 이상이면 종류예요")
f.box(24, 80, 262, 56, "길이", "예: 38", tone="shared", size=17); f.box(290, 80, 40, 56, "", tone="rest"); f.box(334, 80, 362, 56, "종류 (EtherType)", "예: 0x0800 = 2048", tone="main", size=17)
f.text(282, 158, "1500", 14, "shared", True, "end"); f.text(334, 158, "1536 (0x0600)", 14, "main", True); f.text(24, 158, "0", 14, "rest"); f.text(696, 158, "65535", 14, "rest", anchor="end")
f.done()

f = Net("04-02", "검사", "우연은 찾고, 일부러는 못 찾아요", 0, "비트 하나나 이웃한 두 바이트가 바뀌면 버리지만, 내용을 바꾸고 FCS를 다시 계산하면 통과해요")
f.match(76, [("우연", "비트 하나가 뒤집힘", "버림", "good"), ("우연", "이웃한 두 바이트가 바뀜", "버림", "good"), ("일부러", "바꾸고 FCS도 다시 계산", "통과", "bad")], heads=("", "무슨 일", "받는 NIC는"), widths=(110, 370, 140), mono=False)
f.done()

f = Net("04-02", "효율", "작은 데이터일수록 포장이 커요", 0, "데이터 46바이트면 54.8퍼센트, 1500이면 97.5퍼센트, 9000이면 99.6퍼센트가 내용이에요")
f.bars(66, [("46바이트", 54.8, "54.8%", "bad"), ("1500바이트", 97.5, "97.5%", "main"), ("9000바이트", 99.6, "99.6%", "good")], 100)
f.done()

f = Net("04-02", "전체", "라우터에서만 검사값을 새로 써요", 0, "스위치는 FCS를 확인하고 그대로 넘기지만, 라우터는 주소와 TTL을 바꿔서 FCS를 새로 계산해요")
xs = (24, 204, 384, 564)
for x, n, s, t in zip(xs, ("보낸 NIC", "스위치", "라우터", "받는 NIC"), ("FCS 계산", "확인만", "확인, 새로 계산", "확인"), ("main", "rest", "bad", "main")): f.box(x, 76, 132, 62, n, s, tone=t, size=17)
for i, (s, t) in enumerate((("FCS A", "main"), ("FCS A", "main"), ("FCS B", "shared"))): f.arrow(xs[i] + 134, 107, xs[i + 1] - 2, 107, tone=t); f.text(xs[i] + 156, 164, s, 15, t, True, "middle")
f.done()
