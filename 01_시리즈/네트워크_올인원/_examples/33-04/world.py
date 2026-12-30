"""33-04: 서울의 손님, 서울과 프랑크푸르트의 엣지, 버지니아의 원본. 컨테이너 하나 안에 네 곳을 만들어요.
왕복 시간은 LINKS에 있어요. 견주려고 정한 값이에요. TLS는 빼서, 진짜로는 먼 길의 차이가 더 커요."""
import json, os, socket, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
HERE = os.path.dirname(os.path.abspath(__file__))
LINKS = {("user", "seoul"): 10, ("user", "frankfurt"): 240, ("user", "origin"): 170, ("seoul", "origin"): 160, ("frankfurt", "origin"): 90}
ADDR = {"user": "203.0.113.10", "seoul": "192.0.2.10", "frankfurt": "192.0.2.20", "origin": "198.51.100.20"}

def sh(line): subprocess.run(line, shell=True, check=True, stderr=subprocess.DEVNULL, stdout=subprocess.DEVNULL)

def build():
    for n, a in ADDR.items(): sh(f"ip netns add {n} && ip -n {n} link set lo up && ip -n {n} addr add {a}/32 dev lo")
    for (a, b), ms in LINKS.items():
        mid = f"{a[:3]}-{b[:3]}"; sh(f"ip netns add {mid}"); open(f"/run/{mid}", "w").write(str(ms))
        for end, other, card in ((a, b, "west"), (b, a, "east")):
            sh(f"ip link add to-{other} netns {end} type veth peer name {card} netns {mid}")
            sh(f"ip netns exec {end} ethtool -K to-{other} tx off gso off tso off; ip -n {mid} link set {card} up; ip -n {end} link set to-{other} up")
            sh(f"ip -n {end} route add {ADDR[other]}/32 dev to-{other} src {ADDR[end]}")
        subprocess.Popen(["ip", "netns", "exec", mid, "python3", f"{HERE}/../27-01/late.py", f"/run/{mid}"])
    subprocess.Popen(["ip", "netns", "exec", "origin", "python3", __file__, "origin"])

banned, seen = [], {"요청": 0}
class Origin(BaseHTTPRequestHandler):                        # 버지니아의 서비스. DB도 여기에 있어요
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", -1, True
    def log_message(self, *a): pass
    def say(self, code, body):
        b = body.encode(); self.send_response(code); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        p = self.path
        if p == "/seen": return self.say(200, f"{seen['요청']}\n")
        if p == "/banned": return self.say(200, json.dumps(banned))
        if p.startswith("/ban/"): banned.append(p[5:]); return self.say(200, "막았어요\n")
        if p.startswith("/unban/"): banned.clear(); return self.say(200, "풀었어요\n")
        if p.startswith("/db/"): time.sleep(0.001); return self.say(200, p[4:] + " ")
        seen["요청"] += 1
        if p == "/page": time.sleep(0.003); return self.say(200, "user station bikes ")
        if p.startswith("/raw") and not self.headers.get("Authorization"): return self.say(401, "토큰이 없어요\n")
        self.say(200, f"{self.headers.get('X-User', '?')}에게 자전거 12대\n")
class Server(ThreadingHTTPServer):
    daemon_threads, request_queue_size = True, 256
    def server_bind(self): socket.socket.bind(self.socket, self.server_address); self.server_name, self.server_port = "", 80

if __name__ == "__main__":
    if sys.argv[1:] == ["origin"]: Server((ADDR["origin"], 80), Origin).serve_forever()
    build(); time.sleep(10**9)
