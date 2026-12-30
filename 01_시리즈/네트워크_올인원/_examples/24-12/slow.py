"""줄을 1024까지 부탁하고, 하나를 받을 때마다 3ms를 쓰는 서버(9000번)."""
import socket
import time

s = socket.socket()
s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("10.0.10.87", 9000))
s.listen(1024)
while True:
    c, _ = s.accept()
    time.sleep(0.003)
    c.sendall(b"ok")
    c.close()
