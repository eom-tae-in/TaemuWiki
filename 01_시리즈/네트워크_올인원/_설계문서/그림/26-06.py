"""26-06 kube-proxy의 동작 방식. 규칙과 시간은 _examples/26-06에서 2026-12-25에 본 것이에요(한 컴퓨터 안의 노드 둘)."""
from netfig import Net

f = Net("26-06", "대표", "서비스 주소로 온 연결이 노드의 규칙을 지나면", 0, "세 번에 한 번은 첫 Pod, 남은 것의 반은 둘째 Pod, 나머지는 셋째 Pod으로 주소가 바뀌어요")
f.box(24, 118, 150, 56, "10.43.138.137", sub="받는 주소", tone="main", size=15)
f.arrow(174, 146, 212, 146, tone="rest")
rows = [("1/3", "10.42.0.4:8080", "good"), ("남은 것의 1/2", "10.42.1.2:8080", "shared"), ("나머지 모두", "10.42.1.3:8080", "plan")]
for i, (p, a, t) in enumerate(rows):
    y = 66 + i * 58
    f.box(212, y, 180, 44, p, tone="rest", size=15); f.arrow(392, y + 22, 440, y + 22, tone=t); f.box(440, y, 256, 44, a, tone=t, size=15)
    if i: f.arrow(302, y - 14, 302, y, tone="rest")
f.done()

f = Net("26-06", "주소_바꾸기", "패킷에 적힌 받는 주소", 0, "정산을 떠날 때는 서비스의 주소이고, 노드를 지난 뒤에는 Pod의 주소예요. 보낸 주소는 그대로예요")
for y, name, dst, t in [(64, "Pod을 떠날 때", "10.43.138.137:80", "main"), (124, "노드를 지난 뒤", "10.42.0.4:8080", "good")]:
    f.text(24, y + 28, name, 15, "plain", True)
    f.box(190, y, 200, 46, "10.42.0.3", sub="", tone="rest", size=15); f.arrow(390, y + 23, 436, y + 23, tone="rest"); f.box(436, y, 236, 46, dst, tone=t, size=15)
f.done()

f = Net("26-06", "서비스_수", "새 연결 하나에 걸린 시간 (마이크로초)", 0, "서비스가 2,000개로 늘면 iptables는 두 배가 되고 nftables는 그대로예요")
y = f.bars(66, [("5개, iptables", 133, "133", "shared"), ("5개, nftables", 134, "134", "good")], 270, x=190, w=420, h=26, gap=8)
y = f.bars(y + 12, [("1,000개, iptables", 192, "192", "shared"), ("1,000개, nftables", 137, "137", "good")], 270, x=190, w=420, h=26, gap=8)
y = f.bars(y + 12, [("2,000개, iptables", 261, "261", "shared"), ("2,000개, nftables", 125, "125", "good")], 270, x=190, w=420, h=26, gap=8)
f.done()

f = Net("26-06", "찾는_법", "내 서비스의 규칙을 찾는 법", 0, "iptables는 위에서부터 한 줄씩 견주고, nftables는 표에서 바로 찾아요")
f.text(24, 88, "iptables", 15, "plain", True)
for i in range(8): f.box(130 + i * 70, 64, 60, 38, ["아니", "아니", "아니", "아니", "아니", "아니", "아니", "찾음"][i], tone="good" if i == 7 else "rest", size=13)
f.text(24, 152, "nftables", 15, "plain", True)
f.box(130, 128, 270, 38, "주소와 포트로 표 찾기", tone="plan", size=15); f.arrow(400, 147, 620, 147, tone="rest"); f.box(620, 128, 60, 38, "찾음", tone="good", size=13)
f.done()
