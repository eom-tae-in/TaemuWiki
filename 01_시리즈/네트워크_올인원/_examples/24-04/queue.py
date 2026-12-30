"""누가 일을 안 하는지에 따라 소켓에 쌓이는 곳이 달라져요. app(10.0.10.87)에서 서버, lb에서 손님을 돌려요
  server 9001 lazy|normal|deaf      lazy: 받았지만 안 읽어요   deaf: accept를 안 해요   normal: 읽고 버려요
  client 9001 보낼바이트 [수] [초]   연결 여러 개를 만들고, 정한 초를 쉰 뒤 보내고 가만히 있어요"""
import socket, sys, time
kind, port = sys.argv[1], int(sys.argv[2])
if kind == "server":
    s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1); s.bind(("", port)); s.listen(5)
    how = sys.argv[3]; keep = []
    while how == "deaf": time.sleep(60)
    while True:
        c, _ = s.accept(); keep.append(c)
        while how == "normal" and c.recv(65536): pass
else:
    size, count, wait = [int(x) for x in sys.argv[3:]] + [1, 0][len(sys.argv) - 4:]; keep = []
    for _ in range(count):
        c = socket.socket(); c.settimeout(2); keep.append(c)
        try: c.connect(("10.0.10.87", port))
        except TimeoutError: pass                       # 줄이 차서 못 들어갔어요. 소켓은 그대로 둬요
    time.sleep(wait)
    for c in keep:
        c.setblocking(False)
        try: c.send(b"x" * size)
        except OSError: pass
    time.sleep(300)
