"""새 연결을 여러 번 맺어서 하나에 걸린 시간의 가운데값(중앙값)을 재요.   knock.py 주소 포트 횟수"""
import socket, statistics, sys, time
host, port, n = socket.gethostbyname(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3]); took = []
for _ in range(n):
    s = socket.socket(); t = time.perf_counter(); s.connect((host, port)); took.append((time.perf_counter() - t) * 1e6); s.close(); time.sleep(0.001)
print(f"새 연결 하나에 {statistics.median(took):.0f}마이크로초 (가운데값, {n}번)")
