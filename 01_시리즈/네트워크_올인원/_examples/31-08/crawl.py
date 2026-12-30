"""crawl 사람수 초    본문 20바이트를 그 시간에 걸쳐 나눠 보내요. 느린 통신망의 손님이에요"""
import socket, sys, threading, time

def one(i):
    s = socket.create_connection(("front", 80)); s.sendall(f"POST /rentals/{i + 1} HTTP/1.1\r\nHost: x\r\nContent-Length: 20\r\nConnection: close\r\n\r\n".encode())
    for _ in range(20): time.sleep(float(sys.argv[2]) / 20); s.sendall(b"x")
    while s.recv(4096): pass

crowd = [threading.Thread(target=one, args=(i,)) for i in range(int(sys.argv[1]))]
for t in crowd: t.start()
for t in crowd: t.join()
print(f"천천히 보낸 손님 {len(crowd)}명")
