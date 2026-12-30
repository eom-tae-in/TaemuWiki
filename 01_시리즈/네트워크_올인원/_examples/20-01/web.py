"""받은 요청이 어떻게 보이는지 그대로 말해 주는 서버.  python3 web.py 포트 [포트…]
/slow?ms=300   그만큼 일하고 답해요     /health   200. /set?health=500 으로 바꿔요     /count   지금까지 받은 요청 수
/set?room=10   한 번에 10개만 일해요. 나머지는 줄을 서요     /set?times=5   일이 다섯 배 오래 걸려요     /set?broken=1   바로 500을 답해요
/cart?add=bike   장바구니에 담아요. 장바구니는 이 프로그램의 메모리에만 있어요
"""
import json, secrets, socket, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

me, state, lock = socket.gethostname(), {"health": 200, "count": 0, "lines": 0, "room": 1000, "times": 1, "broken": 0}, threading.Lock()
desk, carts = threading.Semaphore(1000), {}

class Web(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm = "HTTP/1.1", 65536, True       # 머리와 본문을 한 번에 보내요
    def setup(self):                                      # 연결마다 한 번
        super().setup()
        with lock: state["lines"] += 1; self.line = state["lines"]
    cookie = None
    def answer(self, code, text):
        body = (text + "\n").encode()
        self.send_response(code); self.send_header("Content-Length", str(len(body))); self.send_header("X-Web", me)
        if self.cookie: self.send_header("Set-Cookie", self.cookie)
        self.end_headers(); self.wfile.write(body)
    def do_GET(self):
        size = int(self.headers.get("Content-Length") or 0); self.rfile.read(size)
        url = urlsplit(self.path); ask = {k: v[0] for k, v in parse_qs(url.query).items()}
        if url.path == "/health": return self.answer(state["health"], "health")
        if url.path == "/set":
            global desk
            state.update({k: int(v) for k, v in ask.items()}); desk = threading.Semaphore(state["room"])
            return self.answer(200, json.dumps(state))
        if url.path == "/count": return self.answer(200, str(state["count"]))
        with lock: state["count"] += 1
        if url.path == "/cart": return self.cart(ask.get("add"))
        if state["broken"]: return self.answer(500, "고장")
        if "ms" in ask:
            with desk: time.sleep(int(ask["ms"]) * state["times"] / 1000)
        if url.path == "/name": return self.answer(200, me)
        shown = [f"{k}: {v}" for k, v in self.headers.items() if k.lower() not in ("accept", "user-agent")]
        self.answer(200, "\n".join([f"[{me}] 연결해 온 주소 {self.client_address[0]}", self.requestline, *shown]))
    def cart(self, add):
        mine = next((c.split("=")[1] for c in self.headers.get("Cookie", "").split("; ") if c.startswith("cart=")), None)
        if not mine: mine = secrets.token_hex(4); self.cookie = f"cart={mine}; Path=/"
        if add: carts.setdefault(mine, []).append(add)
        self.answer(200, f"{me}  장바구니 {len(carts.get(mine, []))}개")
    do_POST = do_PUT = do_DELETE = do_GET
    def log_message(self, *a): pass

ThreadingHTTPServer.request_queue_size = 1024; ThreadingHTTPServer.daemon_threads = True
servers = [ThreadingHTTPServer(("", int(p)), Web) for p in sys.argv[1:]]
for s in servers[1:]: threading.Thread(target=s.serve_forever, daemon=True).start()
servers[0].serve_forever()
