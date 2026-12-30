"""요청 하나를 하고 조용히 쉬었다가 같은 연결로 다시 물어요.  python3 quiet.py 포트 쉬는초"""
import socket, sys, time
s = socket.create_connection(("api.example.com", int(sys.argv[1]))); s.settimeout(5)
ask = b"GET /name HTTP/1.1\r\nHost: api.example.com\r\n\r\n"
for rest in (0, float(sys.argv[2])):
    time.sleep(rest)
    try:
        s.sendall(ask); got = s.recv(4096)
        print(f"{rest:g}초 쉬고 물음:", got.split(b"\r\n")[0].decode() if got else "연결이 이미 닫혀 있었어요(FIN)")
    except OSError as e: print(f"{rest:g}초 쉬고 물음:", type(e).__name__)
