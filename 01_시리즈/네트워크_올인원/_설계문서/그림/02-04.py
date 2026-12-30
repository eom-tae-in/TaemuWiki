"""02-04 캡슐화와 PDU. 크기는 _examples/02-04에서 잡은 HTTP 요청의 것이에요."""
from netfig import Net

def nest(f, y, rows, k, x=24, h=44, gap=12):
    """rows = [(이름, [(글, 바이트, 색)…])]. 왼쪽 이름 다음에 바이트에 비례하는 칸을 오른쪽 끝에 맞춰요."""
    right = 696
    for name, cells in rows:
        total = sum(c[1] for c in cells); left = right - total * k
        f.text(x, y + h / 2 + 5, name, 15, "rest", True)
        for a, n, t in cells: f.box(left, y, n * k - 3, h, a, str(n), tone=t, size=14); left += n * k
        y += h + gap

f = Net("02-04", "대표", "아래로 갈수록 앞에 하나씩 붙어요", 0, "HTTP 89바이트에 TCP 32, IP 20, Ethernet 14바이트가 붙어 155바이트가 돼요")
H = ("HTTP", 89, "main"); T = ("TCP", 32, "shared"); I = ("IP", 20, "plan"); E = ("Eth", 14, "good")
nest(f, 66, [("메시지 89", [H]), ("세그먼트 121", [T, H]), ("패킷 141", [I, T, H]), ("프레임 155", [E, I, T, H])], 3.55)
f.done()

f = Net("02-04", "라우터", "라우터는 겉봉투만 새로 써요", 0, "라우터를 지나면 Ethernet 헤더는 새것이 되고 IP는 TTL과 체크섬만 바뀌고 TCP와 HTTP는 그대로예요")
f.grid(66, [("라우터 앞", [("01 ← 10", "bad"), ("TTL 64", "shared"), ("그대로", "plain"), ("그대로", "plain")]), ("라우터 뒤", [("20 ← 02", "bad"), ("TTL 63", "shared"), ("그대로", "plain"), ("그대로", "plain")])], ["Ethernet의 MAC", "IP", "TCP", "HTTP"], 140, 556, 46)
f.done()

f = Net("02-04", "효율", "작게 보낼수록 헤더가 더 커요", 0, "데이터 1바이트는 71바이트로 나가고, 1448바이트는 1518바이트로 나가요")
f.bars(66, [("1바이트", 1.4, "1.4%", "bad"), ("89바이트", 56, "56.0%", "shared"), ("1448바이트", 95.4, "95.4%", "good")], 100)
f.done()

f = Net("02-04", "터널", "봉투를 한 번 더 싸면 자리가 줄어요", 0, "VXLAN은 50바이트를 더 붙여서 안쪽 패킷에 남는 자리가 1450바이트예요")
f.text(24, 82, "바깥의 최대 1500", 14, "rest", True)
f.box(24, 94, 112, 52, "덧붙은 겹", "50", tone="bad", size=15); f.box(140, 94, 556, 52, "안쪽 패킷", "1450까지", tone="good", size=17)
f.done()

f = Net("02-04", "전체", "싸고, 겉만 바꾸고, 벗겨요", 0, "pc가 층마다 붙이고 라우터가 Ethernet만 바꾸고 서버가 층마다 떼요")
for x, n, top in ((24, "pc: 붙여요", 0), (280, "라우터", 2), (536, "server: 떼요", 0)):
    f.text(x + 80, 82, n, 15, "rest", True, "middle")
    for i, (a, b, t) in enumerate((("HTTP", "89", "main"), ("TCP", "121", "shared"), ("IP", "141", "plan"), ("Ethernet", "155", "good"))):
        if i >= top: f.box(x, 94 + i * 50, 160, 42, a, b, tone=t, size=15)
f.arrow(186, 265, 278, 265, "프레임", tone="main"); f.arrow(442, 265, 534, 265, "새 프레임", tone="main")
f.done()

f = Net("02-04", "실습", "157바이트를 나르는 데 833바이트가 들었어요", 0, "프레임 열 개 가운데 데이터가 든 것은 둘뿐이에요")
f.bars(66, [("SYN 둘", 148, "148", "rest"), ("데이터 없는 여섯", 396, "396", "rest"), ("HTTP 요청", 155, "155 (데이터 89)", "main"), ("HTTP 응답", 134, "134 (데이터 68)", "good")], 400)
f.done()
