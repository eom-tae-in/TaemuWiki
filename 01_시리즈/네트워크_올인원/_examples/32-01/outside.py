"""우리 것이 아닌 서버들: 지자체, 결제 회사, 예측 서버, 휴대폰 알림. 한 프로그램이 흉내 내요
/knob?name=pay&ms=3000   늦추기      /knob?name=pay&lose=1   일은 하고 답만 버리기      /knob?name=city&code=500   오류로 답하기
/knob?name=city3&ms=9000  끝자리가 3인 자전거의 도시만 늦추기"""
import json, sys, threading, time, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

knob, paid, sent, one, gpu, asked, okay = {}, {}, [], threading.Lock(), threading.Semaphore(4), [0], [0]
BASE = {"city": 0.02, "pay": 0.08, "ai": 0.15, "fcm": 0.03}      # 평소에 걸리는 시간(초)

class Outside(BaseHTTPRequestHandler):
    protocol_version, wbufsize = "HTTP/1.1", -1
    def answer(self, body, code=200):
        data = json.dumps(body, ensure_ascii=False).encode()
        self.send_response(code); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(data))); self.end_headers(); self.wfile.write(data)
    def do_GET(self):
        self.rfile.read(int(self.headers.get("Content-Length") or 0))
        url = urllib.parse.urlparse(self.path); q = dict(urllib.parse.parse_qsl(url.query)); who = url.path.split("/")[1]
        if who == "knob": knob[q.pop("name")] = q; return self.answer(knob)
        if who == "seen": return self.answer({"paid": len(paid), "charged_twice": sum(v["times"] > 1 for v in paid.values()), "asked": sum(v["asked"] for v in paid.values()), "push": len(sent), "ai": asked[0]})
        if url.path == "/city/count": return self.answer({"approved": okay[0]})
        k = knob.get(f"city{int(q['bike']) % 10}" if who == "city" and "bike" in q else who, {}) or knob.get(who, {}); time.sleep(0 if who == "ai" else BASE.get(who, 0) + int(k.get("ms", 0)) / 1000)
        if "code" in k: return self.answer({"error": who}, int(k["code"]))
        if who == "city": okay[0] += 1                              # 지자체에 남은 승인
        if who == "pay" and self.command == "GET": return self.answer({"paid": url.path.rsplit("/", 1)[1] in paid})
        if who == "pay":
            key = self.headers.get("Idempotency-Key") if not k.get("nokey") else str(time.time())
            with one:
                old = paid.setdefault(key, {"won": q["won"], "times": 0, "asked": 0}); old["asked"] += 1
                if old["times"] == 0: old["times"] = 1              # 같은 번호는 한 번만 결제해요
            if float(k.get("lose", 0)) > 0: self.close_connection = True; time.sleep(30); return      # 결제는 됐는데 답을 안 보내요
            return self.answer({"key": key, "won": old["won"], "first": old["asked"] == 1})
        if who == "fcm": sent.append(q); return self.answer({"ok": True})
        if who == "ai":                                              # 예측 서버. 한 번에 네 요청만 계산하고, 나머지는 줄을 서요
            many = int(q.get("count", 1)); asked[0] += 1
            with gpu: time.sleep(BASE["ai"] + many * 0.001 + int(k.get("ms", 0)) / 1000)
            return self.answer({"bikes": [(int(q.get("from", 1)) + i) * 7 % 20 for i in range(many)]})
        self.answer({"ok": True})
    do_POST = do_GET
    def log_message(self, *a): pass

class Server(ThreadingHTTPServer): request_queue_size, daemon_threads = 256, True
Server(("", int(sys.argv[1]) if len(sys.argv) > 1 else 9000), Outside).serve_forever()
