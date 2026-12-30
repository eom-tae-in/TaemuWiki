"""실습용 이름 서버(fw의 10.0.10.1:53). flip은 물을 때마다 바깥 주소와 안쪽 주소를 번갈아 답해요"""
import itertools, socket

FIXED = {"image.example.net": "192.0.2.80", "away.example.net": "192.0.2.80", "trick.example.net": "10.0.20.30"}
flip = itertools.cycle(["192.0.2.80", "10.0.20.30"])
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.bind(("10.0.10.1", 53))
while True:
    q, who = s.recvfrom(512); i, labels = 12, []
    while q[i]: labels.append(q[i + 1:i + 1 + q[i]].decode()); i += q[i] + 1
    name, kind = ".".join(labels).lower(), int.from_bytes(q[i + 1:i + 3], "big")
    if name == "image.example.net": flip = itertools.cycle(["192.0.2.80", "10.0.20.30"])      # 보통 사진을 물으면 처음부터 다시 번갈아요
    addr = (next(flip) if name == "flip.example.net" else FIXED.get(name)) if kind == 1 else None
    tail = b"\xc0\x0c\x00\x01\x00\x01\x00\x00\x00\x00\x00\x04" + socket.inet_aton(addr) if addr else b""
    s.sendto(q[:2] + b"\x85\x80\x00\x01" + (b"\x00\x01" if addr else b"\x00\x00") + bytes(4) + q[12:i + 5] + tail, who)
