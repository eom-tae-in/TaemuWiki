"""말없이 붙어만 있는 손님. 핑에는 퐁으로 답해요.  python3 guest.py 주소 [포트] [경로]"""
import base64, os, socket, sys, time

host, port, path = sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 8080, sys.argv[3] if len(sys.argv) > 3 else "/chat"
s = socket.create_connection((host, port)); t0 = time.time()
say = lambda what: print(f"{time.time() - t0:5.1f}초 {what}", flush=True)
s.sendall(f"GET {path} HTTP/1.1\r\nHost: {host}:{port}\r\nConnection: Upgrade\r\nUpgrade: websocket\r\nSec-WebSocket-Version: 13\r\n"
          f"Sec-WebSocket-Key: {base64.b64encode(os.urandom(16)).decode()}\r\n\r\n".encode())
say("붙음 " + s.recv(4096).decode().split()[1])
def send(op, data=b""):
    k = os.urandom(4); s.sendall(bytes([0x80 | op, 0x80 | len(data)]) + k + bytes(b ^ k[i % 4] for i, b in enumerate(data)))
while True:
    got = s.recv(4096)
    if not got: say("연결이 닫힘"); break
    while got:                                           # 한 번에 프레임이 여럿 올 수 있어요
        n = got[1] & 127; one, got = got[:2 + n], got[2 + n:]; op = one[0] & 15
        if op == 9: say("핑 " + one.hex(" ")); send(10, one[2:])
        if op == 1: say("글 " + one.hex(" ") + "  " + one[2:].decode())
        if op == 8: say(f"닫기 {one.hex(' ')} = {int.from_bytes(one[2:4], 'big')}"); send(8, one[2:4])
