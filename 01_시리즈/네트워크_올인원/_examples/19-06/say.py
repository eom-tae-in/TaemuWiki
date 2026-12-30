"""STOMP를 라이브러리 없이 말해 봐요.  python3 say.py [hello|secret|token|burst 1000]"""
import base64, os, re, socket, sys, time, urllib.request

def frame(data, opcode=1):
    n = len(data); k = os.urandom(4)
    size = bytes([0x80 | n]) if n < 126 else b"\xfe" + n.to_bytes(2, "big") if n < 65536 else b"\xff" + n.to_bytes(8, "big")
    return bytes([0x80 | opcode]) + size + k + bytes(b ^ k[i % 4] for i, b in enumerate(data))

class Guest:
    """WebSocket 하나를 열고 STOMP 프레임을 주고받아요."""
    def __init__(self, name, port=8080, path="/ws"):
        self.name = name; self.s = socket.create_connection(("localhost", port)); self.s.settimeout(1.5); self.left = b""
        self.s.sendall(f"GET {path} HTTP/1.1\r\nHost: localhost:{port}\r\nConnection: Upgrade\r\nUpgrade: websocket\r\nSec-WebSocket-Version: 13\r\n"
                       f"Sec-WebSocket-Protocol: v12.stomp\r\nSec-WebSocket-Key: {base64.b64encode(os.urandom(16)).decode()}\r\n\r\n".encode())
        head = b""
        while b"\r\n\r\n" not in head: head += self.s.recv(1)
        self.picked = re.search(rb"(?i)sec-websocket-protocol: (\S+)", head)
    def send(self, command, body="", quiet=False, **heads):
        text = command + "\n" + "".join(f"{k.replace('_', '-')}:{v}\n" for k, v in heads.items()) + "\n" + body
        if not quiet: print(f"[{self.name}] 보냄\n" + show(text))
        self.s.sendall(frame((text + "\0").encode()))
    def _more(self, n):
        while len(self.left) < n:
            got = self.s.recv(65536)
            if not got: raise ConnectionError
            self.left += got
        out, self.left = self.left[:n], self.left[n:]; return out
    def read(self):
        """받은 STOMP 프레임 하나. 없으면 None"""
        try:
            a, n = self._more(2); n &= 127
            if n == 126: n = int.from_bytes(self._more(2), "big")
            if n == 127: n = int.from_bytes(self._more(8), "big")
            data = self._more(n)
            return f"닫힘 {int.from_bytes(data[:2], 'big')}" if a == 0x88 else data.decode().rstrip("\0")
        except (TimeoutError, ConnectionError): return None
    def hear(self):
        while (text := self.read()) is not None: print(f"[{self.name}] 받음\n" + show(text))

def show(text): return "\n".join("    " + line for line in (text.strip("\n") or "(줄바꿈 하나, 심장 박동)").split("\n"))

def main():
    what = sys.argv[1] if len(sys.argv) > 1 else "hello"
    a = Guest("mina")
    if what == "hello":
        print("고른 하위 프로토콜:", a.picked and a.picked[1].decode())
        a.send("CONNECT", accept_version="1.2", host="localhost", Authorization="Bearer mina-token"); a.hear()
        b = Guest("jun"); b.send("CONNECT", quiet=True, accept_version="1.2", host="localhost"); b.read()
        a.send("SUBSCRIBE", id="방7", destination="/topic/rooms/7"); b.send("SUBSCRIBE", id="s1", destination="/topic/rooms/8"); time.sleep(0.2)
        a.send("SEND", "hi", destination="/app/rooms/7"); a.hear(); print("[jun] 받은 것:", b.read())
    if what == "secret":
        a.send("CONNECT", accept_version="1.2", host="localhost"); a.hear()
        a.send("SUBSCRIBE", id="s1", destination="/topic/rooms/boss"); a.hear()
    if what == "token":
        a.send("CONNECT", accept_version="1.2", host="localhost", Authorization="Bearer x"); a.hear()
    if what == "burst":
        n = int(sys.argv[2]); a.send("CONNECT", quiet=True, accept_version="1.2", host="localhost"); a.read()
        a.send("SUBSCRIBE", quiet=True, id="s1", destination="/topic/count"); time.sleep(0.3)
        urllib.request.urlopen(f"http://localhost:8080/burst?n={n}").read()
        got = [int(t.rsplit("\n", 1)[1]) for t in iter(a.read, None) if t.startswith("MESSAGE")]
        turned = sum(x > y for x, y in zip(got, got[1:]))
        first = next((i for i, (x, y) in enumerate(zip(got, got[1:])) if x > y), None)
        print(f"{len(got)}개 받음, 순서가 뒤바뀐 곳 {turned}군데" + (f", 처음 뒤바뀐 자리: {got[max(0, first - 2):first + 4]}" if first is not None else ""))

if __name__ == "__main__": main()
