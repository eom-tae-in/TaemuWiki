"""west와 east 사이에서 프레임을 받아 붙잡았다가 건네요.  late.py 파일   파일에 왕복 지연(ms)을 적어요"""
import collections, select, socket, sys, time


def card(name):
    s = socket.socket(socket.AF_PACKET, socket.SOCK_RAW, socket.htons(3)); s.bind((name, 0)); s.setblocking(False); return s


a, b = card("west"), card("east"); other = {a.fileno(): (a, b), b.fileno(): (b, a)}
p = select.poll(); p.register(a, select.POLLIN); p.register(b, select.POLLIN)
line, read, delay = collections.deque(), 0.0, 0.0
while True:
    now = time.monotonic()
    if now - read > 0.2:
        read = now
        try: delay = float(open(sys.argv[1]).read()) / 2000
        except (OSError, ValueError): pass
    while line and line[0][0] <= time.monotonic():
        _, out, data = line.popleft()
        try: out.send(data)
        except OSError: pass
    left = (line[0][0] - time.monotonic()) * 1000 if line else 200
    for fd, _ in p.poll(0 if left < 1 else left - 1):                  # 마지막 1ms는 쉬지 않고 돌아서 맞춰요
        me, to = other[fd]
        try:
            while True:
                data, addr = me.recvfrom(65535)
                if addr[2] != socket.PACKET_OUTGOING: line.append((time.monotonic() + delay, to, data))      # 내가 보낸 것은 빼요
        except BlockingIOError: pass
