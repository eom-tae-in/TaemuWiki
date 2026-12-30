"""rtt.py 서버 이름 [횟수]    DNS 질문 하나를 보내고 답을 받기까지의 시간 (질문마다 새 포트)"""
import socket, statistics, struct, sys, time
srv, name, n = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 500
q = b"".join(bytes([len(p)]) + p.encode() for p in name.split(".")) + b"\0" + struct.pack("!HH", 1, 1)
took = []
for i in range(n):
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.settimeout(2)
    t = time.perf_counter(); s.sendto(struct.pack("!6H", i, 0x0100, 1, 0, 0, 0) + q, (srv, 53)); a = s.recv(2048); took.append((time.perf_counter() - t) * 1e6); s.close()
got = struct.unpack("!H", a[6:8])[0]
print(f"{srv:<14} 가운데값 {statistics.median(took):4.0f}마이크로초, 답 {got}개")
sys.exit(0 if got else 1)
