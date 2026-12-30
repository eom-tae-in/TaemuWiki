"""요청을 끝까지 안 보내는 손님. slow.py 주소 포트 none(아무것도 안 보냄) | head(머리만 반쯤) | body(본문을 반쯤)"""
import socket, sys, time
host, port, how = sys.argv[1], int(sys.argv[2]), sys.argv[3]
s = socket.create_connection((host, port)); t = time.time(); s.settimeout(10)
if how == "head": s.sendall(b"GET /health HTTP/1.1\r\nHost: api.example.com\r\n")
if how == "body": s.sendall(b"POST /reservations HTTP/1.1\r\nHost: api.example.com\r\nContent-Type: application/json\r\nContent-Length: 40\r\n\r\n{\"bike\":1,")
got = b""
try:
    while (d := s.recv(4096)): got += d
except (TimeoutError, ConnectionResetError) as e: got += repr(e).encode()
print(f"{how}: {time.time() - t:.1f}초 뒤 닫힘. 받은 것: {got.split(b'\r\n')[0].decode() or '없음'}")
