"""앞문. 요청마다 사람, 기기, 역할, 로그인한 지 얼마나 됐는지를 보고 관리 서비스로 넘겨요.  gate.py place|once|each
  place: 사무실 주소에서 왔으면 모두 통과.   once: 연결의 첫 요청만 규칙을 보고 그 뒤는 그대로 통과.   each: 어디서 왔는지 보지 않고 요청마다 규칙(/run/zt/rules.json)을 봐요"""
import base64, hashlib, hmac, http.client, http.server, json, ssl, sys, time

KEY, INNER = open("/run/zt/login.key", "rb").read(), open("/run/zt/inner.key", "rb").read()


def sign(key, data): raw = base64.urlsafe_b64encode(json.dumps(data).encode()).decode(); return raw + "." + hmac.new(key, raw.encode(), hashlib.sha256).hexdigest()
def opened(key, token): raw, _, mac = (token or "").partition("."); return json.loads(base64.urlsafe_b64decode(raw)) if raw and hmac.compare_digest(mac, hmac.new(key, raw.encode(), hashlib.sha256).hexdigest()) else None


def decide(path, who, device):                                       # 판단하는 곳: 규칙을 요청마다 새로 읽어요
    rules = json.load(open("/run/zt/rules.json")); need = rules["paths"].get(path)
    if not need: return 403, "정하지 않은 길"
    if rules["devices"].get(device) != "ok": return 403, "모르거나 막은 기기"
    if not who: return 401, "로그인이 필요해요"
    if need["role"] not in rules["people"].get(who["user"], []): return 403, "이 일을 할 역할이 아님"
    if time.time() - who["at"] > need["fresh"]: return 401, "다시 로그인이 필요해요"
    return 200, "통과"


class Gate(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def do_GET(self):
        cert = self.connection.getpeercert() or {}; device = dict(x[0] for x in cert.get("subject", ())).get("commonName"); who = opened(KEY, self.headers.get("Authorization", "")[7:])
        if sys.argv[1] == "place": code, why = (200, "사무실 주소") if self.client_address[0] == "203.0.113.200" else (403, "사무실이 아님")
        elif sys.argv[1] == "once" and getattr(self, "passed", False): code, why = 200, "연결할 때 이미 확인"
        else: code, why = decide(self.path, who, device)
        self.passed = code == 200
        name = who["user"] if who else "모름"; print(time.strftime("%H:%M:%S"), self.client_address[0], device, name, self.path, code, why, file=open("/run/zt/gate.log", "a"))
        body = (why + "\n").encode()
        if code == 200:
            c = http.client.HTTPConnection("10.0.10.87", 8080, timeout=2); c.request("GET", self.path, headers={"X-Who": sign(INNER, {"user": name, "until": time.time() + 30})}); r = c.getresponse(); code, body = r.status, r.read()
        self.send_response(code); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    def server_bind(self): super(http.server.HTTPServer, self).server_bind(); self.server_name, self.server_port = "web", 443


if __name__ == "__main__":
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); tls.load_cert_chain("/run/zt/gate.crt", "/run/zt/gate.key"); tls.load_verify_locations("/run/zt/ca.crt"); tls.verify_mode = ssl.CERT_OPTIONAL
    s = Server(("0.0.0.0", 443), Gate); s.socket = tls.wrap_socket(s.socket, server_side=True, do_handshake_on_connect=False); s.serve_forever()
