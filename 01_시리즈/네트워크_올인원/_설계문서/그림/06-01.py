"""06-01 라우팅과 포워딩. 경로와 출력은 _examples/06-03 실습의 결과예요."""
from netfig import Net


def diamond(f, y=66, cut="", go=(), back=(), names=True, tones=("good", "bad")):   # 실습망. PART 06의 앞쪽 장들이 함께 써요. go는 오른쪽, back은 왼쪽으로 가는 화살표
    for x, dy, n, s, t in ((24, 62, "pc", ".32.10", "main"), (170, 62, "r1", "", "shared"), (318, 0, "r2", "", "shared"), (318, 124, "r3", "", "shared"), (466, 62, "r4", "", "shared"), (612, 62, "server", ".37.20", "good")):
        f.box(x, y + dy, 84, 56, n, s, tone=t, size=16 if s else 17)
    links = {"32": ((108, 90), (170, 90)), "33": ((254, 78), (318, 34)), "34": ((254, 102), (318, 146)), "35": ((402, 34), (466, 78)), "36": ((402, 146), (466, 102)), "37": ((550, 90), (612, 90))}
    for n, (a, b) in links.items():
        ax, ay, bx, by = a[0] + 3, y + a[1], b[0] - 3, y + b[1]
        if n in go: f.arrow(ax, ay, bx, by, "", tone=tones[0])
        elif n in back: f.arrow(bx, by, ax, ay, "", tone=tones[1], dashed=n == cut)
        else: f.line(a[0], ay, b[0], by, "bad" if n == cut else "rest", n == cut, 2)
        if not names and n != cut: continue
        mx, my = (a[0] + b[0]) / 2, y + (a[1] + b[1]) / 2
        if n in ("32", "37"): f.text(mx, my - 10, f".{n}.0", 14, "rest", True, "middle")
        else: f.text(mx + (-8 if n in ("33", "34") else 8), my + (-6 if n in ("33", "35") else 16), f".{n}.0", 14, "bad" if n == cut else "rest", True, "end" if n in ("33", "34") else "start")


if __name__ == "__main__":
    f = Net("06-01", "대표", "정하는 일과 넘기는 일은 따로예요", 0, "위의 라우팅은 네트워크가 바뀔 때 표를 만들고, 아래의 포워딩은 패킷마다 그 표를 보고 넘겨요")
    f.box(190, 66, 340, 58, "라우팅", "길을 정해 표를 만든다", tone="plan", size=18)
    f.arrow(360, 128, 360, 166, "", tone="plan"); f.text(376, 153, "바뀔 때만", 15, "plan", True)
    f.box(190, 170, 340, 58, "포워딩", "표를 보고 넘긴다", tone="main", size=18)
    f.arrow(36, 199, 186, 199, "", tone="main"); f.arrow(534, 199, 684, 199, "", tone="main")
    f.text(110, 189, "패킷마다", 15, "main", True, "middle")
    f.done()

    f = Net("06-01", "두일", "한 번에 걸리는 시간", 0, "라우팅은 밀리초에서 수 분, 포워딩은 마이크로초 이하가 걸려요")
    f.grid(76, [("라우팅", [("네트워크가 바뀔 때", "plan"), ("밀리초 ~ 수 분", "plan")]), ("포워딩", [("패킷이 올 때마다", "main"), ("마이크로초 이하", "main")])], heads=("언제", "걸리는 시간"), x=120, w=560, h=44, size=16)
    f.done()

    f = Net("06-01", "한줄", "경로 한 줄의 조각", 0, "172.28.37.0/24로 갈 패킷은 172.28.33.3 라우터에게 eth1로 넘기라는 뜻이고, 관리자가 넣은 정적 경로예요")
    f.match(76, [("여기로 가려면", "172.28.37.0/24", "목적지 범위", "main"), ("이 라우터에게", "via 172.28.33.3", "다음 홉", "good"), ("이 문으로", "dev eth1", "인터페이스", "shared"), ("넣은 사람", "proto static", "정적 경로", "rest"), ("겹칠 때 순위", "metric 20", "작은 것 먼저", "rest")], heads=("뜻", "적힌 글", "부르는 말"), widths=(190, 240, 190))
    f.done()

    f = Net("06-01", "두표", "후보는 둘, 넘길 때 보는 것은 하나", 0, "RIB에는 r2로 가는 길과 r3로 가는 예비 길이 모두 있고, FIB에는 r2로 가는 길만 있어요")
    f.panel(24, 66, 320, 176, "RIB: 모든 후보", "plan"); f.panel(436, 66, 260, 176, "FIB: 고른 것만", "main")
    f.box(44, 104, 280, 54, "via 172.28.33.3", "r2, 거리 1", tone="good", size=15, code=True)
    f.box(44, 172, 280, 54, "via 172.28.34.4", "r3, 거리 200", tone="rest", size=15, code=True)
    f.box(456, 104, 220, 54, "via 172.28.33.3", "", tone="good", size=15, code=True)
    f.arrow(328, 131, 452, 131, "", tone="good"); f.empty(456, 172, 220, 54, "없음")
    f.done()

    f = Net("06-01", "안쪽", "Linux 라우터의 안쪽", 0, "위의 사용자 공간에서 ospfd, bgpd, staticd가 zebra에 경로를 맡기고, zebra와 관리자의 ip 명령이 netlink로 커널의 FIB를 고쳐요. 커널은 FIB로 패킷을 넘겨요")
    f.panel(24, 66, 672, 170, "제어 평면: 커널 밖의 프로그램", "plan")
    for i, name in enumerate(("ospfd", "bgpd", "staticd")):
        f.box(48 + i * 126, 102, 110, 40, name, tone="plan", size=15, code=True); f.arrow(103 + i * 126, 144, 229 + (i - 1) * 60, 172, "", tone="plan")
    f.box(98, 176, 262, 44, "zebra: RIB", tone="plan", size=16); f.box(480, 176, 190, 44, "ip route", tone="shared", size=16, code=True); f.text(575, 164, "관리자", 14, "shared", True, "middle")
    f.panel(24, 262, 672, 98, "데이터 평면: 커널", "main")
    f.arrow(229, 224, 229, 296, "", tone="plan"); f.arrow(575, 224, 575, 296, "", tone="shared"); f.text(402, 256, "netlink", 15, "rest", True, "middle", True)
    f.box(98, 300, 572, 44, "FIB로 찾아 넘기기", tone="main", size=17)
    f.done()

    f = Net("06-01", "응답길", "요청과 응답이 다른 문으로", 0, "사무실의 요청은 eth0로 들어왔지만 응답은 10.0.0.0/8 경로 때문에 백업망 eth1로 나가 사라져요")
    f.box(24, 106, 140, 60, "사무실", "10.50.1.20", tone="main", size=17)
    f.panel(330, 66, 170, 170, "서버", "shared"); f.box(346, 112, 138, 44, "eth0", tone="good", size=16, code=True); f.box(346, 176, 138, 44, "eth1", tone="bad", size=16, code=True)
    f.arrow(168, 134, 342, 134, "", tone="good"); f.text(255, 122, "요청", 16, "good", True, "middle")
    f.arrow(488, 198, 572, 198, "", tone="bad"); f.text(530, 186, "응답", 16, "bad", True, "middle"); f.empty(576, 172, 120, 52, "백업망")
    f.done()

    f = Net("06-01", "실습망", "길이 두 갈래인 실습망", 0, "pc와 r1은 172.28.32.0, r1과 r2는 33.0, r1과 r3는 34.0, r2와 r4는 35.0, r3와 r4는 36.0, r4와 server는 37.0 네트워크예요")
    diamond(f)
    f.done()
