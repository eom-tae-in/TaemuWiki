"""WebSocket을 라이브러리 없이 말해 봐요.  python3 raw.py [보낼 글] [포트]"""
import base64, hashlib, os, socket, sys

text = (sys.argv[1] if len(sys.argv) > 1 else "hi").encode(); port = int(sys.argv[2]) if len(sys.argv) > 2 else 8080
s = socket.create_connection(("localhost", port)); s.settimeout(3)
key = base64.b64encode(os.urandom(16)).decode()
s.sendall(f"GET /chat HTTP/1.1\r\nHost: localhost:{port}\r\nConnection: Upgrade\r\nUpgrade: websocket\r\n"
          f"Sec-WebSocket-Version: 13\r\nSec-WebSocket-Key: {key}\r\n\r\n".encode())
reply = s.recv(4096).decode(); print(reply.strip())
if " 101" not in reply: sys.exit()
want = base64.b64encode(hashlib.sha1((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode()).digest()).decode()
print("보낸 열쇠", key); print("계산한 답", want, "같음" if want in reply else "다름")

def frame(data, opcode=1, mask=True):
    n = len(data)
    size = bytes([n]) if n < 126 else b"\x7e" + n.to_bytes(2, "big") if n < 65536 else b"\x7f" + n.to_bytes(8, "big")
    head = bytes([0x80 | opcode, size[0] | (0x80 if mask else 0)]) + size[1:]
    if not mask: return head + data
    k = os.urandom(4)                                         # 프레임마다 새로 뽑아요
    return head + k + bytes(b ^ k[i % 4] for i, b in enumerate(data))

out = frame(text); s.sendall(out)
print(f"보낸 프레임 {len(out)}바이트:", out[:14].hex(" "))
back = s.recv(70000)
print(f"받은 프레임 {len(back)}바이트:", back[:14].hex(" "))
if back[0] == 0x88: print("서버가 닫음:", int.from_bytes(back[2:4], "big"), back[4:60].decode())
if "--no-mask" in sys.argv:
    s.sendall(frame(text, mask=False)); end = s.recv(100)
    print("가리지 않고 보내면:", end.hex(" "), "→ 닫는 번호", int.from_bytes(end[2:4], "big") if len(end) > 3 else "없음")
