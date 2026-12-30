"""상자 안에서만 쓰는 작은 부하. 한도가 제대로 듣는지 보려는 것이에요.   load.py 주소수 한_주소의_1초_요청수 초 [경로]
  받은 답을 코드별로 세요. 경로에 N이 있으면 요청마다 다른 수로 바꿔요"""
import collections, http.client, itertools, sys, threading, time

people, rate, secs = int(sys.argv[1]), float(sys.argv[2]), float(sys.argv[3]); path = sys.argv[4] if len(sys.argv) > 4 else "/bikes"
seen, serial, end = collections.Counter(), itertools.count(), time.time() + secs


def person(k):
    due = time.time() + k / people / rate
    while due < end:
        time.sleep(max(0, due - time.time())); due += 1 / rate; threading.Thread(target=ask, args=(k,)).start()


def ask(k):
    c = http.client.HTTPConnection("api.example.com", 443, timeout=5, source_address=(f"203.0.113.{100 + k}", 0))
    try: c.request("GET", path.replace("N", str(next(serial)))); r = c.getresponse(); r.read(); seen[r.status] += 1
    except OSError: seen["답 없음"] += 1
    c.close()


crew = [threading.Thread(target=person, args=(k,)) for k in range(people)]; [t.start() for t in crew]; [t.join() for t in crew]
while threading.active_count() > 1: time.sleep(0.05)
print("몰려온 쪽:", ", ".join(f"{k} {v}번" for k, v in sorted(seen.items(), key=str)))
