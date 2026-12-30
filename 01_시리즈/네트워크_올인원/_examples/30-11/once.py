"""한 번 받고 먼저 끊는 서버. TIME_WAIT를 내 쪽에 남겨요.  python3 once.py [reuse]"""
import socket, sys
s = socket.socket()
if "reuse" in sys.argv: s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
try: s.bind(("0.0.0.0", 9000))
except OSError as e: sys.exit(f"실패: {e.strerror}")
s.listen(5); print("9000을 열었어요", flush=True)
c, _ = s.accept(); c.recv(100); c.close()
