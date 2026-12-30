"""27-09부터: VPN 터널 하나의 한쪽 끝.   python3 tunnel.py tun1 내주소 상대주소 SPI 열쇠 길파일
커널에 IPsec이 없는 상자에서도 돌도록, 가상 카드(TUN)로 들어온 패킷을 ESP(RFC 4303, AES-GCM은 RFC 4106)로 싸서 보내요.
열쇠를 정하는 IKE는 없고, 두 쪽이 같은 열쇠를 처음부터 받아요. 1초마다 안부를 묻고 3초 동안 답이 없으면 그 터널의 길을 지워요."""
import fcntl
import os
import select
import socket
import struct
import subprocess
import sys
import time

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

dev, me, peer, spi, key, wanted = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), bytes.fromhex(sys.argv[5]), sys.argv[6]
tun = os.open("/dev/net/tun", os.O_RDWR)
fcntl.ioctl(tun, 0x400454CA, struct.pack("16sH", dev.encode(), 0x1001))      # TUNSETIFF, IFF_TUN | IFF_NO_PI
raw = socket.socket(socket.AF_INET, socket.SOCK_RAW, 50)                     # 50: ESP
raw.bind((me, 0))
box, salt, seq = AESGCM(key[:16]), key[16:], 0
IP, NOTHING = 4, 59                                                          # 다음 머리: 안에 든 것이 IPv4 패킷, 또는 빈 안부


def run(*cmd): subprocess.run(cmd, stderr=subprocess.DEVNULL)


def send(inner, kind):
    global seq
    seq += 1
    pad = -(len(inner) + 2) % 4
    head, iv = struct.pack("!II", spi, seq), struct.pack("!Q", seq)
    try: raw.sendto(head + iv + box.encrypt(salt + iv, inner + bytes(range(1, pad + 1)) + bytes([pad, kind]), head), (peer, 0))
    except OSError: pass


run("ip", "link", "set", dev, "mtu", "1446", "up")
run("ip", "addr", "add", open(wanted).read().split("\n")[0], "dev", dev)     # 첫 줄은 터널 안쪽의 주소, 그 뒤는 이 터널로 보낼 대역
heard, asked, up, told = 0, 0, None, ""
while True:
    ready, _, _ = select.select([tun, raw], [], [], 0.2)
    if tun in ready: send(os.read(tun, 9000), IP)
    if raw in ready:
        packet, (who, _) = raw.recvfrom(9100)
        body = packet[(packet[0] & 15) * 4:]
        try:
            plain = box.decrypt(salt + body[8:16], body[16:], body[:8])
            if who == peer:
                heard = time.time()
                if plain[-1] == IP: os.write(tun, plain[:-2 - plain[-2]])
        except (InvalidTag, ValueError): pass                                # 열쇠가 다르거나 고쳐진 것은 버려요
    if time.time() - asked > 1:
        asked = time.time(); send(b"", NOTHING)
        lines = open(wanted).read()
        now = time.time() - heard < 3
        if (now, lines) != (up, told):
            run("ip", "route", "flush", "dev", dev, "proto", "static")
            if now:
                for way in lines.split("\n")[1:]:
                    if way: run("ip", "route", "add", *way.split(), "dev", dev, "proto", "static")
            up, told = now, lines
            open(wanted + ".state", "w").write("UP" if up else "DOWN")
