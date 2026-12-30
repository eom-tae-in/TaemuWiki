"""투명 프록시. 커널이 가로채 준 연결에서 원래 가려던 곳을 알아내 대신 연결해요.  python3 clear.py 포트"""
import socket, struct, sys, threading

def pipe(a, b):
    try:
        while (data := a.recv(65536)): b.sendall(data)
    except OSError: pass
    finally:
        try: b.shutdown(socket.SHUT_WR)
        except OSError: pass

door = socket.create_server(("", int(sys.argv[1])))
while True:
    guest, who = door.accept()
    port, ip = struct.unpack("!2xH4s8x", guest.getsockopt(socket.SOL_IP, 80, 16))     # 80 = SO_ORIGINAL_DST
    want = (socket.inet_ntoa(ip), port); print(f"{who[0]}이 {want[0]}:{port}로 가려던 연결을 받음", flush=True)
    web = socket.create_connection(want)
    for a, b in ((guest, web), (web, guest)): threading.Thread(target=pipe, args=(a, b), daemon=True).start()
