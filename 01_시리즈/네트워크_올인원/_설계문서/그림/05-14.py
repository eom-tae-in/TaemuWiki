"""05-14 IPv4와 IPv6의 공존. 시간은 HappyEyeballs.java, 주소는 실습의 값이에요."""
from netfig import Net

f = Net("05-14", "대표", "IPv6가 막혔을 때 연결까지", 0, "하나씩 시도하면 3,035ms, 겹쳐 시도하면 285ms가 걸려요")
f.bars(66, rows=[("하나씩 시도", 3035, "3,035ms", "bad"), ("겹쳐 시도", 285, "285ms", "good")], most=3035, x=130, w=460, h=38)
f.done()

f = Net("05-14", "세방법", "두 프로토콜을 잇는 방법", 0, "듀얼 스택은 양쪽이 IPv4와 IPv6를 모두 갖고, 터널은 IPv6 패킷을 IPv4 패킷에 넣어 보내고, 변환은 가운데에서 IPv6를 IPv4로 바꿔요")
def ends(y, name, a, b, ta="main", tb="main"):
    f.text(24, y + 36, name, 16, "plain", True); f.box(130, y, 110, 60, "손님", a, tone=ta, size=16); f.box(586, y, 110, 60, "서버", b, tone=tb, size=16)
ends(66, "듀얼 스택", "4와 6", "4와 6"); f.arrow(244, 82, 582, 82, "", tone="shared"); f.text(413, 76, "IPv6", 14, "shared", True, "middle"); f.arrow(244, 114, 582, 114, "", tone="main"); f.text(413, 108, "IPv4", 14, "main", True, "middle")
ends(148, "터널", "6", "6", "shared", "shared"); f.box(290, 150, 246, 56, "", tone="main"); f.text(302, 183, "IPv4", 15, "main", True); f.box(350, 158, 174, 40, "IPv6 패킷", tone="shared", size=15); f.arrow(244, 178, 286, 178, ""); f.arrow(540, 178, 582, 178, "")
ends(230, "변환", "6만", "4만", "shared", "main"); f.box(350, 232, 126, 56, "NAT64", tone="plan", size=17); f.arrow(244, 260, 346, 260, "", tone="shared"); f.text(295, 252, "IPv6", 14, "shared", True, "middle"); f.arrow(480, 260, 582, 260, "", tone="main"); f.text(531, 252, "IPv4", 14, "main", True, "middle")
f.done()

f = Net("05-14", "변환", "IPv4 주소를 뒤 32비트에 넣어요", 0, "192.0.2.10의 네 수를 16진수 c0, 00, 02, 0a로 바꿔 64:ff9b:: 뒤에 붙이면 64:ff9b::c000:020a예요")
f.text(24, 91, "IPv4", 15, "plain", True); f.text(24, 147, "IPv6", 15, "plain", True); f.box(80, 122, 268, 40, "64:ff9b::", tone="rest", size=17, code=True)
for i, (d, h) in enumerate((("192", "c0"), ("0", "00"), ("2", "02"), ("10", "0a"))):
    x = 360 + i * 84; f.box(x, 66, 78, 40, d, tone="main", size=17, code=True); f.box(x, 122, 78, 40, h, tone="main", size=17, code=True)
f.done()

f = Net("05-14", "시간표", "IPv6가 막혔을 때의 시도", 0, "IPv6는 0ms에 시작해 답이 없고, IPv4는 250ms에 시작해 285ms에 연결돼요")
f.spans(66, [("IPv6", [(0, 285, "답이 없어요", "wait")]), ("IPv4", [(250, 285, "", "good")])], end=300, x=80, w=600, h=40, gap=10, ticks=[0, 250, 285])
f.text(80 + 600 * 250 / 300 - 10, 141, "250ms 뒤에 출발", 15, "good", True, "end")
f.done()

f = Net("05-14", "자바", "첫 주소가 죽었을 때", 0, "new Socket은 127.0.0.1만 시도해 Connection refused로 끝나고, 차례로 시도하면 127.0.0.9로 연결돼요")
for y, n, a, ta, b, tb in ((90, "new Socket", "refused", "bad", "", ""), (152, "차례로 시도", "refused", "bad", "연결됨", "good")):
    f.text(24, y + 29, n, 15, "plain", True); f.box(170, y, 220, 46, a, tone=ta, size=16)
    if b: f.arrow(394, y + 23, 442, y + 23, ""); f.box(446, y, 220, 46, b, tone=tb, size=16)
    else: f.empty(446, y, 220, 46, "시도 안 함")
f.text(280, 80, "127.0.0.1", 15, "plain", True, "middle"); f.text(556, 80, "127.0.0.9", 15, "plain", True, "middle")
f.done()
