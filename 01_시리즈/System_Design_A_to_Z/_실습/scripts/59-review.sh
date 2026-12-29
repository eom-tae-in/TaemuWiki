# 결정문의 "다시 볼 조건"을 켜져 있는 앱에 물어요. 평소에 한 번, A의 장치가 끊겼을 때 한 번. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
cap_sql "INSERT INTO bikes(tenant_id, bike_id, station_id) SELECT t, 'E' || n, 'S1' FROM generate_series(1, 4000) n, (VALUES ('A'), ('B')) v(t)"
crowd() { python3 - "$A" "$1" <<'P'
import http.client, sys, threading, time                        # 지역마다 초당 열 번씩 10초 동안 빌려요
port, first = int(sys.argv[1]), int(sys.argv[2])
def one(t, n):
    c = http.client.HTTPConnection("127.0.0.1", port, timeout=5); h = {"Authorization": f"Bearer lab-{t}-u1", "Content-Type": "application/json"}
    c.request("POST", "/v1/ride-intents", '{"bike_id":"E%d"}' % n, {**h, "Idempotency-Key": f"E{n}"}); r = c.getresponse().read().decode()
for n in range(first, first + 100):
    for t in "ab": threading.Thread(target=one, args=(t, n)).start()
    time.sleep(0.1)
P
}
ask() { RUN_BUILT=1 ./run ch59.ReviewKt "http://127.0.0.1:$A" "$PG_URL" "$1" 2>&1 | grep -v Picked; }
crowd 1; for n in 1 2 3; do ride_once lab-a-u1 K$n B1$((n + 6)) > /dev/null; done; sleep 2; ask "평소"
curl -s -X POST -d 'hang=A' "http://127.0.0.1:$L/mode"; crowd 200; ask "A의 장치가 10초째 답하지 않음"
