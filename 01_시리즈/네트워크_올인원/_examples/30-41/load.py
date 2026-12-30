"""1초에 정한 수만큼 이름을 찾아요(앞 답을 안 기다려요).  load.py 이름 1초의수 초   2초마다 찾은 수, 못 찾은 수, 가운데와 가장 오래 걸린 시간"""
import collections, socket, sys, threading, time
name, rate, sec, t0 = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), time.time()
ok, bad, why = collections.defaultdict(list), collections.Counter(), collections.Counter()

def one(k):
    t = time.time()
    try: socket.getaddrinfo(name, 443, type=socket.SOCK_STREAM); ok[k].append(time.time() - t)
    except socket.gaierror as e: bad[k] += 1; why[str(e)] += 1

n = 0; threading.stack_size(256 * 1024)
while (at := time.time() - t0) < sec:
    if at >= n / rate: threading.Thread(target=one, args=(int(at) // 2,), daemon=True).start(); n += 1
    else: time.sleep(0.001)
time.sleep(5.5)
for k in range(sec // 2):
    a = sorted(ok[k]) or [0]; print(f"{k * 2:3}초부터  찾음 {len(ok[k]):4}  못 찾음 {bad[k]:4}  가운데 {a[len(a) // 2] * 1000:6.0f}ms  가장 오래 {a[-1]:.1f}초")
for text, n in why.most_common(1): print(f"오류: {text}")
