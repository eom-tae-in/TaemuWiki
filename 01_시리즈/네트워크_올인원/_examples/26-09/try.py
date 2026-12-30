"""try.py 이름 포트    이름 찾기와 연결을 나눠 해 보고 어디서 막혔는지 적어요"""
import socket, sys, time
name, port = sys.argv[1], int(sys.argv[2]); t = time.time()
try: ip = socket.getaddrinfo(name, port, socket.AF_INET, socket.SOCK_STREAM)[0][4][0]
except OSError as e: sys.exit(print(f"{name}: 이름을 못 찾음 ({e.strerror}), {time.time() - t:.1f}초"))
t = time.time()
try:
    s = socket.create_connection((ip, port), 3); s.sendall(f"GET / HTTP/1.0\r\nHost: {name}\r\n\r\n".encode())
    print(f"{name}: {s.recv(4096).decode().splitlines()[0]}, {time.time() - t:.1f}초")
except OSError as e: print(f"{name}: 연결 못 함 ({e.strerror or e}), {time.time() - t:.1f}초")
