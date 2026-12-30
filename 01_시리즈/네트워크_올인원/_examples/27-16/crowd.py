"""손님이 1초에 정해진 수만큼 와요. 앞사람이 끝났는지는 상관하지 않아요.   crowd.py 주소 1초의요청 모두몇초 [묶는초] 
손님은 2초까지만 기다리고, 로드밸런서의 주소 여럿 가운데 하나를 골라요. 시간대마다 성공한 비율과, 성공한 것의 90%가 끝난 시간(p90)을 적어요."""
import collections, http.client, random, socket, sys, threading, time
host, rate, run, step = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]) if len(sys.argv) > 4 else 5
done, start = collections.defaultdict(list), time.time()


def one(slot):
    t = time.time()
    try:
        ip = random.choice(socket.gethostbyname_ex(host)[2]); c = http.client.HTTPConnection(ip, 80, timeout=2)
        c.request("GET", "/", headers={"User-Agent": "crowd", "Host": host}); r = c.getresponse(); r.read(); ok = r.status == 200 and time.time() - t < 2.2; c.close()
    except OSError: ok = False
    done[slot].append((ok, time.time() - t))


threads = []
for i in range(rate * run):
    time.sleep(max(0, start + i / rate - time.time())); th = threading.Thread(target=one, args=(int(i / rate) // step,), daemon=True); th.start(); threads.append(th)
for th in threads: th.join(5)
for s in sorted(done):
    good = sorted(t for ok, t in done[s] if ok)
    print(f"{s * step:>3}~{s * step + step:<3}초  성공 {100 * len(good) / len(done[s]):>3.0f}%  " + (f"p90 {good[len(good) * 9 // 10]:.2f}초" if good else "p90 -"))
