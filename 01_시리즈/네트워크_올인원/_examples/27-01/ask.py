"""27-05: DNS로 1초 동안 많이 물어요.   python3 ask.py 물을수 [서로다른이름수]
이름을 기억해 두지 않는 프로그램이 요청마다 묻는 것과 같아요."""
import socket
import struct
import sys
import time

count = int(sys.argv[1])
server = next(x.split()[1] for x in open("/etc/resolv.conf") if x.startswith("nameserver"))
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
s.setsockopt(socket.SOL_SOCKET, socket.SO_RCVBUF, 4 << 20)
s.setblocking(False)
name = b"".join(bytes([len(p)]) + p for p in b"db.shop".split(b".")[:1]) + b"\0"
got = 0
begin = time.time()
for i in range(count):
    while time.time() < begin + i / count:                          # 1초에 고르게 나눠 물어요
        time.sleep(0.0002)
    s.sendto(struct.pack(">6H", i & 0xFFFF, 0x0100, 1, 0, 0, 0) + name + struct.pack(">2H", 1, 1), (server, 53))
    try:
        while s.recv(512): got += 1
    except BlockingIOError:
        pass
time.sleep(0.5)
try:
    while s.recv(512): got += 1
except BlockingIOError:
    pass
print(f"1초에 {count}번 물어서 답 {got}개, 사라진 것 {count - got}개")
