"""한 연결로 두 번 물어요. 그 사이에 쉬는 동안 NAT Gateway가 잊거나(27-04) 규칙이 바뀌어요(27-06).
python3 twice.py 쉴초 [keep] [상대:포트]"""
import socket
import sys
import time

host, port = next((x.split(":") for x in sys.argv if ":" in x), ("pay.example.net", 80))
s = socket.create_connection((host, int(port)))
s.settimeout(1.5)
if "keep" in sys.argv:                                              # 1초 동안 말이 없으면 빈 신호를 보내요(TCP keepalive)
    s.setsockopt(socket.SOL_SOCKET, socket.SO_KEEPALIVE, 1)
    s.setsockopt(socket.IPPROTO_TCP, socket.TCP_KEEPIDLE, 1)
    s.setsockopt(socket.IPPROTO_TCP, socket.TCP_KEEPINTVL, 1)
for wait in (int(sys.argv[1]), 0):
    try:
        s.sendall(b"GET / HTTP/1.1\r\nHost: x\r\n\r\n")
        print(s.recv(4096).split(b"\r\n")[0].decode())
    except OSError as e:
        print(type(e).__name__, e)
    time.sleep(wait)
