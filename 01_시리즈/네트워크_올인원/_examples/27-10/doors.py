"""27-10: 프랑크푸르트의 손님이 서울의 서비스로 들어가는 세 가지 문. 컨테이너 하나 안에 다섯 곳을 만들어요.

  user(손님)   edge(프랑크푸르트의 AWS 엣지)   seoul, tokyo(서비스가 있는 두 리전)
  곳과 곳 사이의 왕복 시간은 LINKS에 있어요. 진짜로 잰 값이 아니라 견주려고 정한 값이에요.

엣지는 세 가지 일을 해요.
  192.0.2.10:443  CloudFront처럼: TLS를 여기서 풀고, /img/는 저장해 두고, 서울과는 미리 맺어 둔 연결을 다시 써요
  192.0.2.20:443  Global Accelerator처럼: TCP만 여기서 받아서 안의 글자는 그대로 서울이나 도쿄로 넘겨요
  192.0.2.53:53   Route 53처럼: 서울이 살아 있으면 서울, 아니면 도쿄의 주소를 답해요(TTL 5초)
"""
import http.client, json, os, queue, select, socket, ssl, struct, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = os.path.dirname(os.path.abspath(__file__))
LINKS = {("user", "edge"): 10, ("user", "seoul"): 240, ("user", "tokyo"): 230, ("edge", "seoul"): 220, ("edge", "tokyo"): 210}
ADDR = {"user": ["203.0.113.10"], "edge": ["192.0.2.10", "192.0.2.20", "192.0.2.53"], "seoul": ["198.51.100.20"], "tokyo": ["198.51.100.120"]}
CERT = "/run/cert.pem"


def sh(line): subprocess.run(line, shell=True, check=True, stderr=subprocess.DEVNULL, stdout=subprocess.DEVNULL)


def build():
    sh(f"openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 -subj /CN=api.example.com -addext subjectAltName=DNS:api.example.com -keyout {CERT} -out /run/crt && cat /run/crt >> {CERT}")
    for n, ads in ADDR.items():
        sh(f"ip netns add {n} && ip -n {n} link set lo up")
        for a in ads: sh(f"ip -n {n} addr add {a}/32 dev lo")
    for i, ((a, b), ms) in enumerate(LINKS.items()):
        mid = f"{a}-{b}"; sh(f"ip netns add {mid}"); open(f"/run/{mid}", "w").write(str(ms))
        for end, card in ((a, "west"), (b, "east")):
            other = b if end == a else a
            sh(f"ip link add to-{other} netns {end} type veth peer name {card} netns {mid}")
            sh(f"ip netns exec {end} ethtool -K to-{other} tx off gso off tso off; ip -n {mid} link set {card} up; ip -n {end} link set to-{other} up")
            for x in ADDR[other]: sh(f"ip -n {end} route add {x}/32 dev to-{other} src {ADDR[end][0]}")
        subprocess.Popen(["ip", "netns", "exec", mid, "python3", f"{HERE}/../27-01/late.py", f"/run/{mid}"])
    for n in ("seoul", "tokyo", "edge"): subprocess.Popen(["ip", "netns", "exec", n, "python3", __file__, n])


def tls():
    c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain(CERT); return c


class Server(ThreadingHTTPServer):
    daemon_threads, request_queue_size = True, 64
    def server_bind(self): socket.socket.bind(self.socket, self.server_address); self.server_name, self.server_port = "", 443
    def handle_error(self, *a): pass


class Page(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", -1, True
    def log_message(self, *a): pass
    def say(self, code, body, **more):
        self.send_response(code)
        for k, v in {"Content-Length": len(body), **more}.items(): self.send_header(k.replace("_", "-"), str(v))
        self.end_headers(); self.wfile.write(body); self.wfile.flush()


def serve(address, page):
    s = Server((address, 443), page); s.socket = tls().wrap_socket(s.socket, server_side=True, do_handshake_on_connect=False); s.serve_forever()


def region(name):
    class Origin(Page):
        def do_GET(self): self.say(200, (json.dumps({"answered_by": name, "client": self.client_address[0]}) + "\n").encode())
    serve(ADDR[name][0], Origin)


def edge():
    alive, idle, saved = {"seoul": True, "tokyo": True}, queue.LifoQueue(), {}

    def check(name, bad=0):                                      # 1초마다 물어서 세 번 이어 실패하면 죽은 것으로 봐요
        while True:
            t = time.time()
            try: socket.create_connection((ADDR[name][0], 443), 0.9).close(); bad = 0
            except OSError: bad += 1
            alive[name] = bad < 3
            time.sleep(max(0, 1 - time.time() + t))

    def best(): return next((n for n in ("seoul", "tokyo") if alive[n]), "seoul")

    def dial():                                                  # 서울까지 TCP와 TLS를 마친 연결 하나
        c = http.client.HTTPSConnection(ADDR["seoul"][0], timeout=3, context=ssl._create_unverified_context()); c.connect(); return c

    class CloudFront(Page):
        def do_GET(self):
            if self.path in saved: return self.say(200, saved[self.path], X_Cache="Hit from edge")
            try: c = idle.get_nowait()
            except queue.Empty: c = dial()
            c.request("GET", self.path, headers={"Host": "api.example.com", "X-Forwarded-For": self.client_address[0]})
            r = c.getresponse(); body = r.read(); idle.put(c)
            if self.path.startswith("/img/"): saved[self.path] = body
            self.say(r.status, body, X_Cache="Miss from edge")

    def relay(a):
        b = socket.create_connection((ADDR[best()][0], 443), 3); [s.setsockopt(6, 1, 1) for s in (a, b)]
        pair = {a: b, b: a}
        while True:
            for s in select.select([a, b], [], [])[0]:
                try: data = s.recv(65536)
                except OSError: data = b""
                if not data: a.close(); b.close(); return
                pair[s].sendall(data)

    def accelerator():
        s = socket.create_server((ADDR["edge"][1], 443), backlog=64)
        while True: threading.Thread(target=quietly, args=(relay, s.accept()[0]), daemon=True).start()

    def quietly(f, *a):
        try: f(*a)
        except OSError: pass

    def route53():
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.bind((ADDR["edge"][2], 53))
        while True:
            q, who = s.recvfrom(512); ask = q[12:q.index(0, 12) + 5]; is_a = ask[-4:-2] == b"\x00\x01"
            s.sendto(q[:2] + struct.pack("!HHHHH", 0x8580, 1, int(is_a), 0, 0) + ask + (struct.pack("!HHHIH", 0xC00C, 1, 1, 5, 4) + socket.inet_aton(ADDR[best()][0]) if is_a else b""), who)

    for n in alive: threading.Thread(target=check, args=(n,), daemon=True).start()
    for f in (accelerator, route53): threading.Thread(target=f, daemon=True).start()
    idle.put(dial()); serve(ADDR["edge"][0], CloudFront)


if __name__ == "__main__":
    who = sys.argv[1] if len(sys.argv) > 1 else ""
    if who == "edge": edge()
    elif who: region(who)
    else: build(); time.sleep(10**9)
