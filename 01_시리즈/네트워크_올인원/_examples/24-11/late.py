"""연결을 맺고 1초 쉬었다가 손님이 먼저 요청을 보내요."""
import socket
import time

s = socket.create_connection(("198.51.100.20", 80), 1)
s.settimeout(1.5)
time.sleep(1)
s.sendall(b"GET / HTTP/1.1\r\nHost: api.example.com\r\nConnection: close\r\n\r\n")
try:
    print("손님이 먼저 보냄:", s.recv(12).decode())
except TimeoutError:
    print("손님이 먼저 보냄: 답이 없어요")
