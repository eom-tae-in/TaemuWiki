"""손님의 휴대폰 앱이 하는 일. HTTPS로 api.bike.test를 불러요"""
import http.client, json, ssl, threading, uuid
CTX = ssl.create_default_context(cafile="/c/bike.pem")
tokens, lock = {}, threading.Lock()

class Phone:
    def __init__(self, user="mina", timeout=10): self.user, self.timeout, self.c = user, timeout, None
    def call(self, method, path, body=None, head={}):
        if not self.c: self.c = http.client.HTTPSConnection("api.bike.test", timeout=self.timeout, context=CTX)
        try:
            self.c.request(method, path, body, head); r = self.c.getresponse(); data = r.read().decode()
        except Exception: self.close(); raise
        return r.status, json.loads(data) if data[:1] in "{[" and data else data, r.headers
    def close(self):
        if self.c: self.c.close(); self.c = None
    def login(self):
        with lock:
            if self.user not in tokens: tokens[self.user] = self.call("POST", "/login", json.dumps({"user": self.user, "password": self.user + "-pw"}), {"Content-Type": "application/json"})[1]["access_token"]
        return {"Authorization": "Bearer " + tokens[self.user]}
    def station(self, no): return self.call("GET", f"/stations/{no}")
    def rent(self, bike, key=None): return self.call("POST", f"/rentals?bike={bike}", "", self.login() | {"Idempotency-Key": key or str(uuid.uuid4())})
    def back(self, rental, station=1, minutes=20): return self.call("POST", f"/rentals/{rental}/return?station={station}&minutes={minutes}", "", self.login())
