"""7000번으로 온 연결 하나에서 맨 앞의 바이트를 그대로 보여 줘요. 첫머리가 이진수면 두 글자씩 적어요."""
import socket

door = socket.create_server(("", 7000)); door.settimeout(5)
line, peer = door.accept(); line.settimeout(2)
got = line.recv(500)
print("연결한 상대", peer[0])
if got.startswith(b"\r\n\r\n"):                       # 버전 2의 첫머리예요
    print(got[:12].hex(" ")); print(got[12:28].hex(" ")); got = got[28:]
print("\n".join(got.decode().split("\r\n")[:2]))
line.sendall(b"HTTP/1.0 200 OK\r\n\r\n")
