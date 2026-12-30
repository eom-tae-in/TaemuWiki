"""회사 안의 것들. 이름만 다른 작은 서버예요.   python3 office.py [saas|vpn]"""
import socket, sys, threading
ROOMS = {"10.0.10.20": (80, "위키"), "10.0.10.30": (80, "코드 저장소"), "10.0.10.40": (80, "급여"), "10.0.10.50": (5432, "DB"), "10.0.10.60": (631, "프린터"), "10.0.10.70": (554, "카메라")}
if sys.argv[1:] == ["saas"]: ROOMS = {"192.0.2.80": (80, "업무용 메일")}
if sys.argv[1:] == ["vpn"]: ROOMS = {"198.51.100.1": (443, "VPN 로그인 창")}
def talk(c, name):
    with c:
        c.settimeout(5)
        try:
            if c.recv(4096): body = (name + "\n").encode(); c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: %d\r\nConnection: close\r\n\r\n" % len(body) + body)
        except OSError: pass
def serve(ip, port, name):
    s = socket.create_server((ip, port), backlog=64)
    while True: threading.Thread(target=talk, args=(s.accept()[0], name), daemon=True).start()
for ip, (port, name) in ROOMS.items(): threading.Thread(target=serve, args=(ip, port, name)).start()
