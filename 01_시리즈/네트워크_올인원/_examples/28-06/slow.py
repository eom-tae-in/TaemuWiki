"""요청의 첫 줄만 보내고 말을 멈춘 연결을 열어 둬요. 끊긴 네트워크의 휴대전화도 이렇게 보여요.   slow.py 연결수 초"""
import socket, sys, time

held = []
for _ in range(int(sys.argv[1])):
    s = socket.socket(); s.settimeout(2)
    try: s.connect(("api.example.com", 443)); s.sendall(b"GET /bikes HTTP/1.1\r\n"); held.append(s)
    except OSError: s.close()
time.sleep(float(sys.argv[2])); alive = 0
for s in held:
    s.setblocking(False)
    try: alive += s.recv(1) != b""
    except BlockingIOError: alive += 1
    except OSError: pass
print(f"멈춘 연결 {len(held)}개 가운데 {alive}개가 아직 자리를 차지해요")
