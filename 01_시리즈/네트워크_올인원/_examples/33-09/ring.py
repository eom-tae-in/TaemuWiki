"""GPU 대신 프로그램 여럿이 숫자 뭉치를 모두 더해 똑같이 나눠 가져요.   python3 ring.py ring|star 내_번호 몇_대 메가바이트
큰 정수 하나에 4바이트짜리 숫자들을 이어 붙여 한 번에 더해요. 넘침이 없게 작은 숫자만 써요"""
import socket, sys, threading, time
way, me, n, mb = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4])
size = mb * 1_000_000 // n * n; ip = lambda i: f"10.9.0.{10 + i}"
mine = bytearray((me + 1).to_bytes(4, "little") * (size // 4))                       # 번호 0은 1, 번호 1은 2 … 를 가득 채워요
add = lambda a, b: (int.from_bytes(a, "little") + int.from_bytes(b, "little")).to_bytes(len(a), "little")
def recv(c, k):
    out = bytearray(k); at = memoryview(out)
    while at: at = at[c.recv_into(at):]
    return out
def dial(i):
    while True:
        try: return socket.create_connection((ip(i), 9000))
        except OSError: time.sleep(0.05)
door = socket.create_server((ip(me), 9000), backlog=64)
if way == "ring":
    right = dial((me + 1) % n); left = door.accept()[0]; peers = [right, left]
elif me == 0: peers = sorted((door.accept()[0] for _ in range(n - 1)), key=lambda c: c.getpeername())
else: peers = [dial(0)]
if me == 0:                                                                          # 모두 준비되면 함께 출발해요
    time.sleep(0.5)
    for c in (peers if way == "star" else [right]): c.sendall(b"G")
    if way == "ring": recv(left, 1)
elif way == "ring": recv(left, 1); right.sendall(b"G")
else: recv(peers[0], 1)
t = time.perf_counter()
if way == "ring":
    part = size // n; cut = lambda k: slice(k % n * part, (k % n + 1) * part)
    def swap(give, take):                                                            # 오른쪽에 주면서 왼쪽에서 받아요
        s = threading.Thread(target=right.sendall, args=(bytes(mine[give]),)); s.start(); got = recv(left, part); s.join(); return got
    for k in range(n - 1): c = cut(me - k - 1); got = swap(cut(me - k), c); mine[c] = add(mine[c], got)        # 돌면서 더하기
    for k in range(n - 1): mine[cut(me - k)] = swap(cut(me - k + 1), cut(me - k))                              # 다 더한 조각을 돌리기
elif me == 0:
    got = [None] * len(peers); ts = [threading.Thread(target=lambda i=i, c=c: got.__setitem__(i, recv(c, size))) for i, c in enumerate(peers)]
    for x in ts: x.start()
    for x in ts: x.join()
    for g in got: mine = bytearray(add(mine, g))
    ts = [threading.Thread(target=c.sendall, args=(mine,)) for c in peers]
    for x in ts: x.start()
    for x in ts: x.join()
    for c in peers: recv(c, 1)
else: peers[0].sendall(mine); mine = recv(peers[0], size); peers[0].sendall(b"K")
took = time.perf_counter() - t; want = (n * (n + 1) // 2).to_bytes(4, "little") * (size // 4)
print(f"{me} {took:.2f} {'맞음' if bytes(mine) == want else '틀림'}", flush=True)
