"""try.py save 7   로그인하고 7번 자전거를 빌려 둔 것을 적어 둬요
try.py 8        그 토큰으로 네 가지 일을 해 보고 한 줄로 적어요. 반납은 빌려 둔 것으로 해요
try.py 8 rent   빌리기만"""
import json, sys, time
sys.path.insert(0, "/ex/32-01")
import api
KEEP = "/tmp/keep"
if sys.argv[1] == "save":
    p = api.Phone(); p.login(); json.dump([api.tokens, p.rent(int(sys.argv[2]))[1]["id"]], open(KEEP, "w")); sys.exit()

def do(name, f, *a):
    p, t = api.Phone(timeout=12), time.monotonic()
    try: s, body, _ = f(p, *a)
    except Exception as e: s, body = type(e).__name__, {}
    out.append(f"{name} {s} {1000 * (time.monotonic() - t):.0f}ms" + (f" {body['state']}" if isinstance(body, dict) and "state" in body else ""))

out, bike, only = [], int(sys.argv[1]), len(sys.argv) > 2
tokens, riding = json.load(open(KEEP))
if not only: do("로그인", lambda p: p.call("POST", "/login", json.dumps({"user": "mina", "password": "mina-pw"}), {"Content-Type": "application/json"}))
api.tokens.update(tokens)
if not only: do("보기", api.Phone.station, bike % 3000 + 1)
do("빌리기", api.Phone.rent, bike)
if not only: do("반납", api.Phone.back, riding)
print("   ".join(out))
