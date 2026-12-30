"""client.py 방식 초    fresh: 부를 때마다 새로 연결해요.  forget: 상대가 닫아도 안 닫아요.  silent: 말없이 버려지는 포트로 연결해요"""
import http.client, socket, sys, threading, time
how, end, keep = sys.argv[1], time.monotonic() + float(sys.argv[2]) - 1, []
threading.stack_size(256 * 1024)


def one():
    try:
        if how == "silent":
            s = socket.socket(); s.settimeout(5); keep.append(s); s.connect(("pay", 9))      # 방화벽이 말없이 버리는 포트
        elif how == "forget":
            s = socket.create_connection(("pay", 8080)); keep.append(s)
            s.sendall(b"GET /actuator/health HTTP/1.1\r\nHost: pay\r\nConnection: close\r\n\r\n")         # 답도 안 읽고 닫지도 않아요
        else:
            c = http.client.HTTPConnection("pay", 8080); c.request("GET", "/actuator/health"); c.getresponse().read(); c.close()
    except OSError: pass


n = 0; t0 = time.monotonic()
while time.monotonic() < end:
    threading.Thread(target=one, daemon=True).start(); n += 1
    time.sleep(max(0, t0 + n / 40 - time.monotonic()))        # 1초에 40번
