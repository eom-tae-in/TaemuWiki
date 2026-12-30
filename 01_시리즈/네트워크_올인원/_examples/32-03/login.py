"""login.py 휴대폰수 초     저마다 쉬지 않고 로그인해요. 1초에 몇 번 됐는지와 걸린 시간을 적어요
login.py forge 100   열쇠 이름(kid)을 아무렇게나 적은 가짜 토큰을 100번 보내요
login.py old         적어 둔 토큰으로 대여 서비스를 불러 봐요"""
import base64, collections, json, os, sys, threading, time
sys.path.insert(0, "/ex/32-01")
import api
b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b"=").decode()
me = json.dumps({"user": "mina", "password": "mina-pw"}); J = {"Content-Type": "application/json"}
look = lambda p, token: p.call("GET", "/rentals/count", None, {"Authorization": "Bearer " + token})[0]
if sys.argv[1] == "forge":
    p, c = api.Phone(), collections.Counter()
    for _ in range(int(sys.argv[2])): c[look(p, ".".join((b64(json.dumps({"alg": "RS256", "kid": os.urandom(4).hex()}).encode()), b64(b'{"sub":"mina","exp":9999999999}'), b64(os.urandom(256)))))] += 1
    print("가짜 토큰의 답", dict(c)); sys.exit()
if sys.argv[1] in ("save", "old"):
    p = api.Phone()
    if sys.argv[1] == "save": open("/tmp/token", "w").write(p.call("POST", "/login", me, J)[1]["access_token"])
    print("적어 둔 토큰으로 부르면", look(p, open("/tmp/token").read())); sys.exit()
n, sec, took = int(sys.argv[1]), float(sys.argv[2]), []
end = time.monotonic() + sec
def go():
    p = api.Phone()
    while time.monotonic() < end: t = time.monotonic(); assert p.call("POST", "/login", me, J)[0] == 200; took.append(1000 * (time.monotonic() - t))
ts = [threading.Thread(target=go) for _ in range(n)]
for t in ts: t.start()
for t in ts: t.join()
took.sort(); print(f"휴대폰 {n:3}대: 1초에 로그인 {len(took) / sec:5.1f}번  P50 {took[len(took) // 2]:5.0f}ms  P95 {took[int(len(took) * .95)]:5.0f}ms")
