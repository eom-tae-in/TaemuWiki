"""33-05: 손님과 두 클라우드(aws, gcp). 컨테이너 하나 안에 세 곳을 만들어요. 왕복 시간은 견주려고 정한 값이에요.
aws에는 주문 앱과 주문 DB가, gcp에는 분석 서비스와 (둘째 실험부터) 같은 주문 앱이 있어요.   python3 clouds.py [aws|gcp]"""
import http.client, json, os, queue, socket, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse
HERE = os.path.dirname(os.path.abspath(__file__))
LINKS = {("user", "aws"): 10, ("user", "gcp"): 10, ("aws", "gcp"): 8}
ADDR = {"user": "203.0.113.10", "aws": "198.51.100.20", "gcp": "192.0.2.20"}

def sh(line): subprocess.run(line, shell=True, check=True, stderr=subprocess.DEVNULL, stdout=subprocess.DEVNULL)

def build():
    for n, a in ADDR.items(): sh(f"ip netns add {n} && ip -n {n} link set lo up && ip -n {n} addr add {a}/32 dev lo")
    for (a, b), ms in LINKS.items():
        mid = f"{a}-{b}"; sh(f"ip netns add {mid}"); open(f"/run/{mid}", "w").write(str(ms))
        for end, other, card in ((a, b, "west"), (b, a, "east")):
            sh(f"ip link add to-{other} netns {end} type veth peer name {card} netns {mid}")
            sh(f"ip netns exec {end} ethtool -K to-{other} tx off gso off tso off; ip -n {mid} link set {card} up; ip -n {end} link set to-{other} up")
            sh(f"ip -n {end} route add {ADDR[other]}/32 dev to-{other} src {ADDR[end]}")
        subprocess.Popen(["ip", "netns", "exec", mid, "python3", f"{HERE}/../27-01/late.py", f"/run/{mid}"])
    for n in ("aws", "gcp"): subprocess.Popen(["ip", "netns", "exec", n, "python3", __file__, n])

class Pool:                                                    # 저쪽 클라우드와 미리 맺어 두고 다시 쓰는 연결
    def __init__(self, host, port): self.at, self.idle = (host, port), queue.LifoQueue()
    def get(self, path, body=None):
        try: c = self.idle.get_nowait()
        except queue.Empty: c = http.client.HTTPConnection(*self.at, timeout=0.5)
        try: c.request("POST" if body else "GET", path, body); r = c.getresponse(); out = r.read()
        except Exception: c.close(); raise
        self.idle.put(c); return out

class Page(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", -1, True
    def log_message(self, *a): pass
    def say(self, code, out):
        b = out if isinstance(out, bytes) else out.encode(); self.send_response(code); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)

def serve(host, port, page):
    class S(ThreadingHTTPServer):
        daemon_threads, request_queue_size = True, 256
        def server_bind(self): socket.socket.bind(self.socket, self.server_address); self.server_name, self.server_port = "", port
        def handle_error(self, *a): pass
    S((host, port), page).serve_forever()

def cloud(me):
    other = "gcp" if me == "aws" else "aws"; far = Pool(ADDR[other], 9000); own_db, copy, wait, orders = me == "aws", {}, queue.Queue(), {}
    detail = json.dumps({"name": "쿠폰", "items": [{"id": i, "rate": i % 7, "until": "2026-12-31"} for i in range(40)]}).encode()     # 2KB쯤

    class Inside(Page):                                        # 다른 클라우드가 부르는 문(9000)
        def do_GET(self):
            if self.path == "/all": return self.say(200, '{"discount": 300}')         # gcp가 다 셈해서 답만
            if self.path == "/orders": return self.say(200, str(len(orders)))
            self.say(200, detail)
        def do_POST(self):
            for o in json.loads(self.rfile.read(int(self.headers["Content-Length"]))): orders[o] = 1
            self.say(200, "ok")

    class App(Page):
        def do_GET(self):
            u = urlparse(self.path); q = {k: v[0] for k, v in parse_qs(u.query).items()}
            nonlocal own_db
            if u.path == "/own": own_db = q["db"] == "1"; return self.say(200, "ok")     # 주문을 내 DB에 적을지, 저쪽 DB에 적을지
            if u.path == "/orders": return self.say(200, str(len(orders)))
            if u.path == "/rent":                              # 자전거 한 대를 빌려요. 내 DB에 없으면 빌려줘요
                bike = f"bike-{q['bike']}"
                if bike in orders: return self.say(409, f"{bike}: 이미 빌려간 자전거")
                orders[bike] = q["who"]; wait.put(bike); return self.say(200, f"{bike}: {q['who']}에게 빌려줌")
            try:
                way = q.get("way", "none")
                if way == "split": [far.get(p) for p in ("/user", "/price", "/coupon", "/risk")]
                if way == "once": far.get("/all")
                if way == "copy" and "discount" not in copy: raise OSError("사본이 아직 없음")
                if own_db: orders[q["id"]] = 1; wait.put(q["id"])
                else: far.get("/orders", json.dumps([q["id"]]).encode())
                self.say(200, me)
            except Exception as e: self.say(502, type(e).__name__)

    def refresh():                                             # 1초마다 저쪽의 결과를 사본으로 받아 둬요
        mine = Pool(ADDR[other], 9000)
        while True:
            try: copy.update(json.loads(mine.get("/all")))
            except Exception: pass
            time.sleep(1)

    def ship():                                                # 적은 주문을 1초마다 모아 저쪽에 보내요. 못 보내면 들고 있다가 다시 보내요
        mine, held = Pool(ADDR[other], 9000), []
        while True:
            time.sleep(1)
            while not wait.empty(): held.append(wait.get())
            if held:
                try: mine.get("/orders", json.dumps(held).encode()); held = []
                except Exception: pass

    for f in (refresh, ship, lambda: serve(ADDR[me], 9000, Inside)): threading.Thread(target=f, daemon=True).start()
    serve(ADDR[me], 80, App)

if __name__ == "__main__":
    if sys.argv[1:]: cloud(sys.argv[1])
    build(); time.sleep(10**9)
