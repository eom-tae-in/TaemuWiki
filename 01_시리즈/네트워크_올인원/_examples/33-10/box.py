"""443은 보통 길, 1443은 '첫 인사는 한 패킷에 다 들어온다'고 믿는 옛 장비를 흉내 낸 길이에요. 첫 인사의 크기를 적어요"""
import socket, ssl, subprocess, sys, threading
subprocess.run("openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout /tmp/k -out /tmp/c -days 2 -subj /CN=api.example.com".split(), check=True, capture_output=True)
subprocess.Popen("openssl s_server -accept 127.0.0.1:9443 -key /tmp/k -cert /tmp/c -quiet -www".split())
def pipe(a, b):
    try:
        while d := a.recv(65536): b.sendall(d)
    except OSError: pass
    for s in (a, b):
        try: s.shutdown(socket.SHUT_RDWR)
        except OSError: pass
def one(c, old):
    c.settimeout(5); first = c.recv(1400); want = 5 + int.from_bytes(first[3:5], "big")
    print(f"첫 인사 {want}바이트, 첫 패킷에 온 것 {min(len(first), want)}바이트", flush=True)
    if old and want > len(first): print("옛 장비: 이름(SNI)을 다 못 읽어서 끊어요", flush=True); c.close(); return
    u = socket.create_connection(("127.0.0.1", 9443)); u.sendall(first); c.settimeout(None)
    threading.Thread(target=pipe, args=(c, u), daemon=True).start(); pipe(u, c)
def door(port, old):
    s = socket.create_server(("0.0.0.0", port))
    while True: threading.Thread(target=one, args=(s.accept()[0], old), daemon=True).start()
threading.Thread(target=door, args=(1443, True), daemon=True).start(); door(443, False)
