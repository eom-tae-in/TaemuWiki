"""06-06 AS와 BGP. 번호와 경로는 _examples/06-06 실습의 값이에요. 대표 그림의 지연은 예시예요."""
from netfig import Net

SPOT = {"pc": (24, 70, 66), "ISP": (136, 70, 104), "A": (318, 0, 104), "B": (318, 140, 104), "서비스": (560, 40, 136), "다른 곳": (560, 140, 136)}
NUM = {"ISP": "64496", "A": "64497", "B": "64498", "서비스": "64499", "다른 곳": "64500"}
JOIN = {("pc", "ISP"): ((90, 98), (136, 98)), ("ISP", "A"): ((240, 84), (318, 34)), ("ISP", "B"): ((240, 112), (318, 162)), ("A", "서비스"): ((422, 32), (560, 62)), ("B", "서비스"): ((422, 158), (560, 82)), ("B", "다른 곳"): ((422, 172), (560, 172)), ("A", "B"): ((370, 56), (370, 140))}


def asmap(f, y=70, tones=None, flow=None, hide=(), cut=()):         # PART 06의 작은 인터넷. flow는 {(왼쪽, 오른쪽): (색, 방향 1 또는 -1)}
    tones, flow = tones or {}, flow or {}
    for k, (a, b) in JOIN.items():
        if set(k) & set(hide): continue
        (ax, ay), (bx, by) = a, b
        if k in flow:
            t, d = flow[k]; dx, dy = (0, 4) if k == ("A", "B") else (4, 0)
            p, q = (ax + dx, y + ay + dy), (bx - dx, y + by - dy)
            if d < 0: p, q = q, p
            f.arrow(*p, *q, "", tone=t)
        elif k in cut: f.line(ax, y + ay, bx, y + by, "bad", True)
        else: f.line(ax, y + ay, bx, y + by, "rest")
    for n, (x, dy, w) in SPOT.items():
        if n not in hide: f.box(x, y + dy, w, 56, n, NUM.get(n, ""), tone=tones.get(n, "main" if n == "pc" else "good" if n == "서비스" else "rest" if n == "다른 곳" else "shared"), size=17)


if __name__ == "__main__":
    f = Net("06-06", "대표", "지나는 회사가 적은 쪽을 골라요", 0, "회사 한 곳을 지나 220ms가 걸리는 길과 두 곳을 지나 60ms가 걸리는 길 가운데 BGP는 한 곳을 지나는 길을 골라요")
    f.box(24, 116, 100, 62, "통신사", tone="main", size=18); f.box(596, 116, 100, 62, "서비스", tone="good", size=18)
    f.box(300, 74, 120, 48, "회사 A", tone="shared", size=16); f.box(226, 172, 110, 48, "회사 B", tone="rest", size=16); f.box(384, 172, 110, 48, "회사 C", tone="rest", size=16)
    f.arrow(128, 134, 296, 102, "", tone="bad"); f.arrow(424, 102, 592, 134, "", tone="bad"); f.text(508, 92, "220ms, 고름", 16, "bad", True, "middle")
    f.line(128, 162, 222, 192, "rest", True); f.line(340, 196, 380, 196, "rest", True); f.line(498, 192, 592, 162, "rest", True); f.text(572, 206, "60ms", 16, "rest", True, "middle")
    f.done()

    f = Net("06-06", "정책", "길이보다 LOCAL_PREF가 먼저", 0, "A의 길은 LOCAL_PREF 100에 AS 1개, B의 길은 LOCAL_PREF 200에 AS 2개예요. LOCAL_PREF가 큰 B를 골라요")
    f.grid(76, [("A의 길", [("100", "rest"), ("1개", "rest"), ("", "plain")]), ("B의 길", [("200", "good"), ("2개", "rest"), ("고름", "good")])], heads=("LOCAL_PREF", "지나는 AS", "결과"), x=110, w=580, h=46, size=18)
    f.done()

    f = Net("06-06", "정책두번", "받을 때 한 번, 알릴 때 한 번", 0, "이웃에게 받은 경로를 들어오는 정책으로 거르고 하나를 고른 뒤, 나가는 정책으로 다시 걸러 이웃에게 알려요. 고른 것은 라우팅 테이블로 가요")
    xs = (24, 164, 304, 444, 584)
    for x, n, s, t in zip(xs, ("받음", "거르기", "고르기", "거르기", "알림"), ("이웃마다", "들어올 때", "하나만", "나갈 때", "이웃마다"), ("rest", "shared", "good", "shared", "rest")): f.box(x, 74, 112, 60, n, s, tone=t, size=17)
    for x in xs[:-1]: f.arrow(x + 114, 104, x + 138, 104, "", tone="rest")
    f.arrow(360, 138, 360, 166, "", tone="good"); f.box(270, 170, 180, 44, "라우팅 테이블", tone="good", size=16)
    f.done()

    f = Net("06-06", "번호", "지날 때마다 번호가 앞에 붙어요", 0, "서비스가 64499로 알린 경로가 A를 지나면 64497 64499, B를 지나면 64498 64499가 되어 ISP에 도착해요")
    asmap(f, 84, hide=("pc", "다른 곳"), flow={("ISP", "A"): ("good", -1), ("ISP", "B"): ("rest", -1), ("A", "서비스"): ("good", -1), ("B", "서비스"): ("rest", -1)})
    f.text(500, 90, "64499", 15, "good", True, "middle", True); f.text(500, 226, "64499", 15, "rest", True, "middle", True)
    f.text(24, 118, "64497 64499", 15, "good", True, "start", True); f.text(24, 240, "64498 64499", 15, "rest", True, "start", True)
    f.done()

    f = Net("06-06", "실습망", "회사 다섯 곳의 작은 인터넷", 0, "pc는 ISP에 붙어 있고, ISP는 A와 B에 이어져요. 서비스는 A와 B 양쪽에, 다른 곳은 B에만 이어져 있어요")
    asmap(f, 72)
    f.done()
