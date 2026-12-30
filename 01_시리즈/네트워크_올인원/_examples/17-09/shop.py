# 파일로 된 문에서 HTTP를 받는 아주 작은 가게
import os, socket
door = socket.socket(socket.AF_UNIX); door.bind("/run/shop/shop.sock"); os.chmod("/run/shop/shop.sock", 0o660); door.listen()
while True:
    guest, _ = door.accept(); guest.recv(4096)
    guest.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 6\r\nConnection: close\r\n\r\nhello\n"); guest.close()
