"""이상하게 답하는 앱. 주소마다 502의 까닭이 달라요:  /close 답 없이 닫음  /reset 강제로 끊음  /cut 본문을 반만 보내고 닫음"""
import socket, struct
s = socket.create_server(("", 9000))
while True:
    c, _ = s.accept(); what = c.recv(4096).split(b" ")[1]
    if what == b"/cut": c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n" + b"x" * 500)
    if what == b"/reset": c.setsockopt(socket.SOL_SOCKET, socket.SO_LINGER, struct.pack("ii", 1, 0))      # 닫을 때 RST를 보내요
    c.close()
