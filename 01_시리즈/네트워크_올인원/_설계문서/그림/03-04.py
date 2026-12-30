"""03-04 Ethernet의 물리적 구성. 개수는 _examples/03-04에서 잡은 것이에요."""
from netfig import Net

f = Net("03-04", "대표", "a가 b에게 보낼 때, c도 들을까요?", 0, "허브는 신호를 모두에게 보내서 c도 듣고, 스위치는 b의 구멍으로만 보내서 c는 못 들어요")
for x, n, t, mid in ((24, "허브", "bad", "그대로 모두에게"), (370, "스위치", "good", "주소를 보고")):
    f.panel(x, 66, 326, 196, n, t); f.box(x + 16, 142, 62, 44, "a", tone="main", size=18); f.box(x + 120, 136, 92, 56, n, tone=t, size=17)
    f.box(x + 252, 100, 58, 44, "b", tone="main", size=18); f.box(x + 252, 190, 58, 44, "c", tone="bad" if n == "허브" else "rest", size=18)
    f.arrow(x + 80, 164, x + 118, 164, tone=t); f.arrow(x + 214, 152, x + 250, 126, tone=t); f.text(x + 166, 214, mid, 13, t, True, "middle")
    if n == "허브": f.arrow(x + 214, 178, x + 250, 206, tone=t)
f.done()

f = Net("03-04", "NIC", "카드 하나에 회로가 둘이에요", 0, "MAC은 프레임을 만들고 검사하고 PHY는 비트를 신호로 바꿔요")
f.box(24, 96, 110, 60, "커널", "드라이버", tone="rest", size=17); f.panel(176, 66, 370, 108, "NIC", "main"); f.box(194, 100, 160, 58, "MAC", "프레임", tone="shared", size=18); f.box(370, 100, 160, 58, "PHY", "신호", tone="good", size=18); f.box(588, 96, 108, 60, "케이블", tone="plain", size=17)
f.arrow(136, 128, 174, 128, tone="main"); f.arrow(355, 128, 369, 128, tone="main"); f.arrow(548, 128, 586, 128, tone="main")
f.done()

f = Net("03-04", "협상", "둘 다 되는 것 가운데 가장 빠른 것", 0, "서버는 10G까지, 스위치는 1G까지라서 1Gbit/s로 정해요")
f.grid(82, [("서버", [("100M", "main"), ("1G", "good"), ("10G", "main")]), ("스위치", [("100M", "main"), ("1G", "good"), ("없음", "rest")])], ["", "고른 것", ""], 130, 566, 46)
f.done()

f = Net("03-04", "불일치", "한쪽만 고정하면 서로 다르게 믿어요", 0, "고정한 쪽은 전이중이라 아무 때나 보내고, 자동 쪽은 반이중으로 정해 동시에 온 프레임을 충돌로 보고 버려요")
f.box(24, 72, 210, 64, "고정한 쪽: 전이중", "아무 때나 보내요", tone="shared", size=16); f.box(486, 72, 210, 64, "자동인 쪽: 반이중", "충돌로 보고 버려요", tone="bad", size=16)
f.arrow(236, 92, 484, 92, tone="shared"); f.arrow(484, 118, 236, 118, tone="bad"); f.text(360, 84, "동시에", 14, "rest", True, "middle")
f.done()

f = Net("03-04", "상태", "UP은 내 뜻, LOWER_UP은 진짜 신호", 0, "내가 켜도 상대가 꺼져 있으면 NO-CARRIER예요")
f.match(76, [("내가 끔", "상관없음", "(UP 없음)", "rest"), ("내가 켬", "신호 없음", "UP, NO-CARRIER", "bad"), ("내가 켬", "신호 있음", "UP, LOWER_UP", "good")], heads=("관리자", "케이블 반대쪽", "보이는 표시"), widths=(160, 200, 260), mono=False)
f.done()

f = Net("03-04", "실습", "c가 엿들은 패킷", 0, "스위치일 때 0개, 허브처럼 바꾸면 6개예요")
f.bars(66, [("스위치", 0.02, "0개", "good"), ("허브처럼", 6, "6개", "bad")], 6)
f.done()
