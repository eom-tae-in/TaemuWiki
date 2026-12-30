"""UDP로 1,000개를 보내고(send), 하나에 2ms씩 걸리는 앱이 받아요(recv). 앱이 늦으면 커널의 자리가 넘쳐 버려져요"""
import socket, sys, time
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
if sys.argv[1] == "send":
    for i in range(1000): s.sendto(b"x" * 500, (sys.argv[2], 9000)); time.sleep(0.0003)
else:
    s.setsockopt(socket.SOL_SOCKET, socket.SO_RCVBUF, 65536); s.bind(("0.0.0.0", 9000)); s.settimeout(3); n = 0
    try:
        while True: s.recv(2000); n += 1; time.sleep(0.002)
    except TimeoutError: print("앱이 읽은 것", n, flush=True)
