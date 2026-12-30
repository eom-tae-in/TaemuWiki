"""DB를 쓰는 앱.  client.py 이름 주소 초 기억 제한     0.2초마다 한 번씩 물어요. 연결은 하나를 계속 다시 써요(커넥션 풀 하나와 같아요).
   기억: 이름의 답을 몇 초 동안 다시 묻지 않나.   제한: 답을 몇 초까지 기다리나(0이면 끝없이)"""
import http.client, json, socket, sys, time
label, where, run, keep, limit = sys.argv[1], sys.argv[2], *map(float, sys.argv[3:6])
host, port = where.split(":"); start, known, conn = time.time(), None, None
ok = last = time.time(); fails, slow, who = 0, 0, []


def find():
    """이름을 주소로. 기억이 남아 있으면 다시 묻지 않아요"""
    global known
    if not known or time.time() - known[1] > keep: known = socket.gethostbyname(host), time.time()
    return known[0]


while time.time() - start < run:
    began = time.time()
    try:
        if not conn: conn = http.client.HTTPConnection(find(), int(port), timeout=limit or run - (began - start)); conn.connect()
        conn.request("GET", "/"); name = json.loads(conn.getresponse().read())["answered_by"]
        slow = max(slow, time.time() - ok); ok = time.time()
        if name not in who: who.append(name)
    except OSError: fails += 1; conn = None
    except http.client.HTTPException: fails += 1; conn = None
    time.sleep(max(0, 0.2 - (time.time() - began)))
end = f"답이 없던 시간 {slow:.1f}초" if time.time() - ok < 1 else f"{time.time() - ok:.0f}초째 답이 없음"
print(f"{label}: {end}, 실패 {fails}번, 답한 곳 {' 다음 '.join(who)}", flush=True)
