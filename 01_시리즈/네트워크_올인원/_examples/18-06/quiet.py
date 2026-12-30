# 서버가 말없는 손님을 몇 초 만에 끊는지 재요.  상자 안에서 python3 quiet.py
import socket, time

def door(text=b""):
    s = socket.create_connection(("127.0.0.1", 8080)); s.settimeout(70); s.sendall(text); return s
def until_cut(name, s):
    t = time.time(); d = s.recv(12); print(f"{name}: {time.time() - t:.2f}초 뒤 {'답 ' + d.decode() if d else '끊음'}")

ask = b"GET /who HTTP/1.1\r\nHost: a\r\n\r\n"
until_cut("연결하고 말이 없음", door())
until_cut("헤더를 쓰다 맒", door(b"GET /who HTTP/1.1\r\nHost: a\r\nX: "))
until_cut("본문을 쓰다 맒", door(b"POST /upload HTTP/1.1\r\nHost: a\r\nContent-Length: 100\r\n\r\nhalf"))
s = door(ask); s.recv(1000); until_cut("답을 받고 쉼", s)
s = door()
for i in range(1, 4):
    s.sendall(ask); print(f"요청 {i}:", "Connection: close" if b"Connection: close" in s.recv(1000) else "연결을 이어 씀")
