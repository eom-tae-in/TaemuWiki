"""west와 east 사이에서 프레임을 받아 정한 시간만큼 늦춰 건네요. 설정은 /run/sea에 적어요: 한쪽 지연(ms) 잃는 비율(%)"""
import heapq, os, random, select, socket, time

def card(name):
    s = socket.socket(socket.AF_PACKET, socket.SOCK_RAW, socket.htons(3)); s.bind((name, 0)); s.setblocking(False); return s

a, b = card("west"), card("east"); other = {a.fileno(): (a, b), b.fileno(): (b, a)}
p = select.poll(); p.register(a, select.POLLIN); p.register(b, select.POLLIN)
late, n, read, delay, loss = [], 0, 0, 5.0, 0.0
while True:
    now = time.monotonic()
    if now - read > 0.2:
        read = now
        try: delay, loss = map(float, open("/run/sea").read().split())
        except (OSError, ValueError): pass
    while late and late[0][0] <= now:
        _, _, out, data = heapq.heappop(late)
        try: out.send(data)
        except OSError: pass
    for fd, _ in p.poll(max(0, (late[0][0] - time.monotonic()) * 1000) if late else 200):
        me, to = other[fd]
        try:
            while True:
                data, addr = me.recvfrom(65535)
                if addr[2] == socket.PACKET_OUTGOING: continue            # 내가 보낸 것이 다시 보이는 것
                if random.random() * 100 < loss: continue
                n += 1; heapq.heappush(late, (time.monotonic() + delay / 1000, n, to, data))
        except BlockingIOError: pass
