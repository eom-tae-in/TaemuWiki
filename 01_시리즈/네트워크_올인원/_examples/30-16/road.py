"""먼 길을 흉내 내요. 양쪽 카드에서 프레임을 받아 늦추고, 잃고, 좁은 길처럼 줄을 세워 건네요.
설정은 /run/road에 적어요. 예) delay=20 loss=1 rate=10 queue=64 big=1400
  delay 한쪽 지연(ms)  loss 잃는 비율(%)  rate 1초에 보낼 메가비트(0은 끝없이)  queue 줄의 길이(KB)
  big 이보다 큰 IP 패킷은 말없이 버려요(0은 안 버림)  way 고장을 주는 방향(both, go, back)"""
import heapq, random, select, socket, time

def card(name):
    s = socket.socket(socket.AF_PACKET, socket.SOCK_RAW, socket.htons(3)); s.bind((name, 0))
    s.setsockopt(socket.SOL_SOCKET, 33, 8 << 20); s.setblocking(False); return s   # 33은 SO_RCVBUFFORCE: 이 프로그램이 스스로 잃지 않게 해요

a, b = card("near"), card("far"); other = {a.fileno(): (a, b, "go"), b.fileno(): (b, a, "back")}
p = select.poll(); p.register(a, select.POLLIN); p.register(b, select.POLLIN)
o = dict(delay=0.0, loss=0.0, rate=0.0, queue=256.0, big=0.0); way, text = "both", ""
free = {"go": 0.0, "back": 0.0}; seen = dict(pass_=0, lost=0, full=0, big=0); late, n, read = [], 0, 0
while True:
    now = time.monotonic()
    if now - read > 0.1:
        read = now
        try: new = open("/run/road").read()
        except OSError: new = text
        if new != text:
            text = new; o = dict(delay=0.0, loss=0.0, rate=0.0, queue=256.0, big=0.0); way = "both"
            for k, v in (x.split("=") for x in text.split()):
                if k == "way": way = v
                elif k in o: o[k] = float(v)
            seen = dict.fromkeys(seen, 0)
        open("/run/road.stat", "w").write("건넴 %(pass_)d  길에서 잃음 %(lost)d  줄이 넘쳐 버림 %(full)d  커서 버림 %(big)d\n" % seen)
    while late and late[0][0] <= now:
        _, _, out, data = heapq.heappop(late)
        try: out.send(data)
        except OSError: pass
    for fd, _ in p.poll(min(100, max(0, (late[0][0] - time.monotonic()) * 1000)) if late else 100):
        me, to, d = other[fd]
        try:
            for _ in range(200):
                data, addr = me.recvfrom(65535)
                if addr[2] == socket.PACKET_OUTGOING: continue            # 내가 보낸 것이 다시 보이는 것
                now = time.monotonic(); at = now
                if way in ("both", d) and data[12:14] == b"\x08\x00":
                    if o["big"] and len(data) - 14 > o["big"]: seen["big"] += 1; continue
                    if random.random() * 100 < o["loss"]: seen["lost"] += 1; continue
                    if o["rate"]:
                        start = max(now, free[d])
                        if (start - now) * o["rate"] * 125 > o["queue"]: seen["full"] += 1; continue      # 메가비트 하나는 1초에 125KB
                        at = free[d] = start + len(data) / (o["rate"] * 125000)
                seen["pass_"] += 1; n += 1; heapq.heappush(late, (at + o["delay"] / 1000, n, to, data))
        except BlockingIOError: pass
