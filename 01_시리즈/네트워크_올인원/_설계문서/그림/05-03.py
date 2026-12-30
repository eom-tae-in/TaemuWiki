"""05-03 서브넷 마스크와 CIDR. 길의 판단은 ip route get, 계산은 Cidr.java의 출력이에요."""
from netfig import Net
from importlib import import_module
bits = import_module("05-02").bits

X, W = 90, 606                                              # 주소 0~255를 이 폭에 비례해 놓아요
at = lambda v: X + W * v / 256

f = Net("05-03", "대표", "130과 200은 이웃일까요?", 0, "/24면 0부터 255까지 한 묶음이라 둘이 이웃이고, /26이면 64개씩 네 묶음이라 다른 네트워크예요")
for y, name, n, say, tones in ((96, "/24", 1, "이웃이라 직접", ("main",)), (196, "/26", 4, "다른 묶음이라 게이트웨이로", ("rest", "rest", "main", "shared"))):
    t = "good" if n == 1 else "bad"; f.text(24, y + 33, name, 19, "plain", True); f.text(X, y - 9, say, 15, t, True)
    for i in range(n): f.box(at(256 / n * i), y, W / n - (0 if n == 1 else 5), 52, "", tone=tones[i])
    for v in (130, 200): f.dot(at(v) + (4 if v == 130 else 0), y + 37, 5, t); f.text(at(v) + (4 if v == 130 else 3), y + 22, f".{v}", 15, "plain", True, "start" if v == 130 else "middle")
for v in (0, 64, 128, 192, 255): f.text(at(v), 268, str(v), 13, "rest", False, "end" if v == 255 else "start")
f.done()

f = Net("05-03", "마스크", "슬래시 뒤 = 1의 개수", 0, "/20, /24, /26 마스크를 32비트로 적은 모습")
for y, p, m in ((76, 20, "255.255.240.0"), (138, 24, "255.255.255.0"), (200, 26, "255.255.255.192")):
    f.text(24, y, f"/{p}  =  {m}", 15, "main", True)
    b = "1" * p + "0" * (32 - p); bits(f, y + 8, ".".join(b[i:i + 8] for i in range(0, 32, 8)), lambda k, c: "main" if c == "1" else "plain", 32)
f.done()

f = Net("05-03", "크기", "묶음 하나의 주소 수", 0, "/24는 256개, /25는 128개, /26은 64개, /27은 32개, /28은 16개예요")
f.bars(66, [(f"/{p}", 2 ** (32 - p), f"{2 ** (32 - p)}개", "main" if p == 24 else "rest") for p in range(24, 29)], 256, x=90, w=520, h=28, gap=9)
f.done()

f = Net("05-03", "판단", "내 주소 192.168.0.10/24", 0, "내 마스크로 자른 앞부분이 192.168.0으로 같으면 직접, 다르면 게이트웨이로 보내요")
for y, who, net, host, t, r in ((70, "나", "192.168.0", "10", "main", ""), (124, "상대", "192.168.0", "20", "good", "직접"), (178, "상대", "192.168.1", "20", "bad", "게이트웨이로")):
    f.text(24, y + 28, who, 15, "plain", True); f.box(84, y, 300, 44, net, tone=t, size=17); f.box(388, y, 100, 44, host, tone="plain", size=17)
    if r: f.text(508, y + 28, r, 17, t, True)
f.done()

f = Net("05-03", "집계", "네 줄이 한 줄로", 0, "198.51.100.0/26, .64/26, .128/26, .192/26을 198.51.100.0/24로 합쳐요")
for i in range(4): f.box(24 + i * 169, 70, 164, 50, f".{64 * i}/26", tone="rest", size=17)
f.arrow(360, 126, 360, 156, "", tone="main")
f.box(24, 162, 671, 50, "198.51.100.0/24", tone="main", size=18)
f.done()

f = Net("05-03", "커널", "커널의 답", 0, "/24일 때 172.28.28.200은 직접, /26일 때는 172.28.28.129를 거쳐요")
f.grid(66, rows=[("172.28.28.190", [("직접", "good"), ("직접", "good")]), ("172.28.28.200", [("직접", "good"), ("via 172.28.28.129", "bad")]), ("172.28.29.10", [("via 172.28.28.1", "bad"), ("via 172.28.28.129", "bad")])], heads=["/24", "/26"], x=170, w=520, h=44, size=16)
f.done()
