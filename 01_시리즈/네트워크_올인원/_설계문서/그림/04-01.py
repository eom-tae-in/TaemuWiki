"""04-01 데이터 링크 계층의 역할."""
from netfig import Net

def bytesbar(f, y, h, parts, x=24, w=672):
    k = w / sum(p[1] for p in parts)
    for name, n, t, *low in parts:
        ww = n * k
        if low: f.box(x, y, ww - 3, h, "", tone=t); f.text(x + ww / 2 - 1, y + h + 20, name, 13, t, True, "middle")
        else: f.box(x, y, ww - 3, h, name, tone=t, size=15)
        x += ww

if __name__ == "__main__":
    f = Net("04-01", "대표", "봉투는 구간마다 새것, 속 편지는 그대로", 0, "노트북에서 서버까지 구간이 셋이면 프레임도 셋이고, 그 안의 IP 패킷은 하나예요")
    xs = (24, 214, 404, 594); T = ("shared", "plan", "good")
    for x, n in zip(xs, ("노트북", "공유기", "라우터", "서버")): f.box(x, 74, 102, 50, n, tone="main", size=17)
    for i in range(3):
        x = xs[i] + 104; f.arrow(x, 99, xs[i + 1] - 2, 99, tone=T[i]); f.box(x - 10, 142, 104, 58, "", tone=T[i]); f.text(x + 42, 161, f"프레임 {i + 1}", 13, T[i], True, "middle"); f.box(x + 6, 168, 72, 24, "IP 패킷", tone="plain", size=13)
    f.done()

    f = Net("04-01", "링크", "라우터를 넘지 않으면 같은 링크", 0, "스위치에 이어진 a, b, c는 한 링크이고 라우터 너머의 서버는 다른 링크예요")
    f.panel(24, 66, 400, 150, "링크 하나", "good"); f.panel(496, 66, 200, 150, "다른 링크", "shared")
    for x, n in ((44, "a"), (124, "b"), (204, "c")): f.box(x, 98, 60, 38, n, tone="main", size=17); f.line(x + 30, 136, 134 + (x - 124) * .5, 160, "rest")
    f.box(44, 160, 220, 40, "스위치", tone="plain", size=16); f.box(372, 152, 176, 56, "라우터", tone="plan", size=17); f.line(264, 180, 372, 180, "rest"); f.box(570, 98, 100, 38, "서버", tone="main", size=17); f.line(600, 136, 540, 152, "rest")
    f.done()

    f = Net("04-01", "버림", "링크는 모두 정상인데 사라졌어요", 0, "라우터의 메모리가 가득 차 패킷을 버리면 양쪽 링크는 멀쩡하고, 끝의 TCP만 알아채요")
    f.box(24, 76, 130, 64, "보낸 쪽", "TCP", tone="main", size=17); f.box(276, 76, 168, 64, "라우터", "가득 차서 버림", tone="bad", size=17); f.box(566, 76, 130, 64, "받는 쪽", "TCP", tone="main", size=17)
    f.arrow(156, 108, 274, 108, "정상", tone="good"); f.line(446, 108, 564, 108, "rest", True); f.text(505, 100, "정상", 13, "good", anchor="middle")
    f.done()

    f = Net("04-01", "경계", "빈틈과 시작 표시로 프레임을 나눠요", 0, "시작 8바이트, 프레임 64바이트, 12바이트만큼 쉬고 다시 시작 8바이트예요")
    bytesbar(f, 78, 50, [("시작 8", 8, "shared", 1), ("프레임 64바이트", 64, "main"), ("쉼 12", 12, "rest", 1), ("시작 8", 8, "shared", 1), ("다음 프레임", 64, "main")])
    f.done()

    f = Net("04-01", "실습", "IP 없이도 옮겨요", 0, "모두에게 6바이트, 보낸 곳 6바이트, 종류 2바이트, hello 5바이트예요")
    x = 24
    for n, v, b, t in (("받을 곳", "ff:ff:ff:ff:ff:ff", 6, "main"), ("보낸 곳", "00:00:5e:00:53:0a", 6, "main"), ("종류", "0x88b5", 2.4, "shared"), ("데이터", "hello", 4.6, "good")):
        w = b * 672 / 19; f.box(x, 76, w - 4, 62, n, v, tone=t, size=16); x += w
    f.done()
