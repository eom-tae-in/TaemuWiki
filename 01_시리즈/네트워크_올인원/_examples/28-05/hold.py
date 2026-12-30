"""app과 TCP 연결 하나를 맺어 두고 1초마다 요청해요. 노트북의 바깥 주소가 바뀌어도 같은 연결이 이어지는지 봐요.  hold.py 25"""
import http.client, sys, time

c = http.client.HTTPConnection("10.0.10.87", 22, timeout=60); c.connect(); first, port, gap = time.time(), c.sock.getsockname()[1], 0
for _ in range(int(sys.argv[1])):
    t = time.time(); c.request("GET", "/"); c.getresponse().read(); gap = max(gap, time.time() - t); time.sleep(max(0, 1 - (time.time() - t)))
    if time.time() - first > int(sys.argv[1]): break
print(f"같은 연결(출발지 포트 {port} 그대로 {c.sock and c.sock.getsockname()[1] == port}), 가장 오래 기다린 요청 {gap:.1f}초")
