"""로그인하는 작은 가게.  shop.py none|ip|account|both|known
  ip: 주소마다 10번, account: 계정마다 5번 틀리면 그 뒤로는 429.  known: both와 같지만 전에 로그인한 기기는 따로 세요.   모두 1분 동안이에요"""
import collections, http.cookies, http.server, secrets, sys, threading, time, urllib.parse

MODE, fails, checked, sessions, devices = sys.argv[1], collections.defaultdict(list), 0, {}, {}


def many(key, limit): fails[key] = [t for t in fails[key] if t > time.time() - 60]; return len(fails[key]) >= limit


class Shop(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def say(self, code, text, *cookies):
        raw = (text + "\n").encode(); self.send_response(code); self.send_header("Content-Length", str(len(raw)))
        for c in cookies: self.send_header("Set-Cookie", c + "; Path=/; Secure; HttpOnly; SameSite=Lax")
        self.end_headers(); self.wfile.write(raw)

    def do_POST(self):
        global checked
        form = dict(urllib.parse.parse_qsl(self.rfile.read(int(self.headers.get("Content-Length") or 0)).decode())); jar = {k: v.value for k, v in http.cookies.SimpleCookie(self.headers.get("Cookie", "")).items()}
        me = sessions.get(jar.get("__Host-sid"))
        if self.path == "/login":
            user, ip = form["user"], self.client_address[0]; known = MODE == "known" and devices.get(jar.get("__Host-device")) == user
            keys = [("device", jar["__Host-device"], 5)] if known else [k for k in (("ip", ip, 10), ("account", user, 5)) if MODE in (k[0], "both", "known")]
            if any(many(k[:2], k[2]) for k in keys): return self.say(429, "잠시 뒤에 다시 해 주세요")
            checked += 1
            if form["password"] != "right-9": [fails[k[:2]].append(time.time()) for k in keys]; return self.say(401, "아이디나 비밀번호가 달라요")
            sid, dev = secrets.token_urlsafe(16), secrets.token_urlsafe(16); sessions[sid] = [user, time.time()]; devices[dev] = user
            return self.say(200, "로그인", "__Host-sid=" + sid, "__Host-device=" + dev)
        if self.path == "/count": out, checked = checked, 0; return self.say(200, str(out))
        if not me: return self.say(401, "로그인이 필요해요")
        if self.path == "/me": return self.say(200, me[0] + "의 주문 목록")
        if self.path == "/address":                                   # 배송지 바꾸기: 방금(3초 안에) 비밀번호를 확인했어야 해요
            if form.get("password") == "right-9": me[1] = time.time()
            return self.say(200, "배송지를 바꿨어요") if time.time() - me[1] < 3 else self.say(403, "비밀번호를 다시 확인해 주세요")
        if self.path == "/logout-all": [sessions.pop(s) for s in [s for s, v in sessions.items() if v[0] == me[0]]]; return self.say(200, "모든 기기에서 로그아웃")

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    request_queue_size = 256
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "web", 443


Server(("0.0.0.0", 443), Shop).serve_forever()
