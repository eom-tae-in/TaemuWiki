"""큰 것을 올리면 다 읽지 않고 413으로 답한 뒤 바로 닫는 서버.  python3 early.py"""
import socket
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1); s.bind(("0.0.0.0", 9000)); s.listen(50)
while True:
    c, _ = s.accept(); c.recv(2000)
    c.sendall(b"HTTP/1.1 413 Content Too Large\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"); c.close()
