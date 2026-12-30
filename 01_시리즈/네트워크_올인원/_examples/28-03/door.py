"""바깥의 모르는 사람이 app의 40000번을 세 가지로 두드려요. 연결만 해 보고 끊어요.   door.py"""
import socket, struct, sys

DST, PORT = "198.51.100.21", 40000


def syn(source):
    s = socket.socket(); s.settimeout(1); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    if source: s.bind(("", source))
    try: s.connect((DST, PORT)); s.setsockopt(socket.SOL_SOCKET, socket.SO_LINGER, struct.pack("ii", 1, 0)); return "닿음"
    except OSError: return "막힘"
    finally: s.close()


def lone_ack(source=443):
    """연결 없이 ACK 하나만 보내요. app까지 닿으면 app이 RST로 답해요"""
    me = "203.0.113.66"; head = struct.pack("!HHIIBBHHH", source, PORT, 1000, 1000, 5 << 4, 0x10, 1024, 0, 0)
    pseudo = socket.inet_aton(me) + socket.inet_aton(DST) + struct.pack("!BBH", 0, 6, len(head)); data = pseudo + head
    total = sum(struct.unpack(f"!{len(data) // 2}H", data)); total = (total & 0xFFFF) + (total >> 16); total += total >> 16
    head = head[:16] + struct.pack("!H", ~total & 0xFFFF) + head[18:]
    s = socket.socket(socket.AF_INET, socket.SOCK_RAW, socket.IPPROTO_TCP); s.settimeout(1); s.sendto(head, (DST, 0))
    try:
        while True:
            seg = s.recv(200)[20:]
            if struct.unpack("!HH", seg[:4]) == (PORT, source) and seg[13] & 4: return "닿음"
    except OSError: return "막힘"


print(f"보통의 출발지 포트 {syn(0)}, 출발지 포트 443 {syn(443)}, ACK 하나만 {lone_ack()}")
