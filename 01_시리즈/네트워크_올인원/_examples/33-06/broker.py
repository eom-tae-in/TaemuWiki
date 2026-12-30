"""ZTNA의 두 조각. 실제 제품의 생각만 옮긴 작은 판이고 TLS는 뺐어요.
  python3 broker.py edge edge-a       중개소. 80번에서 직원을, 7844번에서 회사의 연결기를 기다려요
  python3 broker.py connector         연결기. 회사 안에서 두 중개소로 먼저 전화를 걸어 놓고 기다려요"""
import asyncio, base64, hashlib, hmac, json, sys, time
EDGES = {"edge-a": "192.0.2.11", "edge-b": "192.0.2.12"}
APPS = {"wiki": ("10.0.10.20", 80), "git": ("10.0.10.30", 80), "pay": ("10.0.10.40", 80)}       # 연결기가 아는 앱
RULES = {"wiki": {"dev", "finance"}, "git": {"dev"}, "pay": {"finance"}}                        # 앱마다 들어올 수 있는 팀
LOST, SECRET, LINE = set(), b"practice-login-key", b"practice-connector-key"
idle = asyncio.Queue()

def badge(who, team, device): b = base64.urlsafe_b64encode(json.dumps([who, team, device, time.time() + 600]).encode()).decode(); return b + "." + hmac.new(SECRET, b.encode(), hashlib.sha256).hexdigest()
def read(text):
    b, _, sign = text.partition(".")
    if not hmac.compare_digest(sign, hmac.new(SECRET, b.encode(), hashlib.sha256).hexdigest()): raise ValueError
    who, team, device, until = json.loads(base64.urlsafe_b64decode(b))
    if until < time.time() or device in LOST: raise ValueError
    return who, team

async def pour(r, w):
    try:
        while data := await r.read(65536): w.write(data); await w.drain()
        w.write_eof()
    except OSError: pass
async def join(a, b):
    await asyncio.gather(pour(a[0], b[1]), pour(b[0], a[1])); a[1].close(); b[1].close()

async def staff(r, w):                                                  # 직원의 요청 하나
    head = await r.readuntil(b"\r\n\r\n"); lines = head.decode().split("\r\n"); h = {k.lower(): v for k, v in (x.split(": ", 1) for x in lines[1:] if ": " in x)}
    app = h.get("host", "").split(".")[0]
    def no(code, why): body = (why + "\n").encode(); w.write(f"HTTP/1.1 {code} -\r\nContent-Length: {len(body)}\r\nConnection: close\r\n\r\n".encode() + body); print(time.strftime("%H:%M:%S"), code, app, why, flush=True); w.close()
    try: who, team = read(h.get("authorization", ""))
    except Exception: return no(401, "누구인지, 어떤 기기인지 몰라요")
    if app == "mail": up = await asyncio.open_connection("192.0.2.80", 80)              # 인터넷의 서비스는 바로 이어 줘요. 여기서 검사해요
    elif team not in RULES.get(app, ()): return no(403, f"{who}({team})은 {app}에 못 들어가요")
    else:
        while True:                                                     # 회사에서 걸어 둔 연결 하나를 꺼내 써요
            try: up = await asyncio.wait_for(idle.get(), 2)
            except asyncio.TimeoutError: return no(503, "회사의 연결기가 없어요")
            if not up[0].at_eof(): break
        up[1].write((app + "\n").encode())
    print(time.strftime("%H:%M:%S"), 200, app, who, flush=True)
    up[1].write(head); await join((r, w), up)

async def company(r, w):                                                # 연결기가 걸어 온 전화
    if (await r.readline()).strip() != LINE: return w.close()
    await idle.put((r, w))

async def hold(edge):                                                   # 연결 하나를 걸어 두고, 쓰이면 새로 걸어요
    while True:
        try:
            r, w = await asyncio.wait_for(asyncio.open_connection(edge, 7844), 2); w.write(LINE + b"\n")
            app = (await r.readline()).decode().strip()
            if app in APPS: asyncio.create_task(join((r, w), await asyncio.open_connection(*APPS[app])))
            else: w.close(); await asyncio.sleep(0.5)
        except (OSError, asyncio.TimeoutError): await asyncio.sleep(0.5)

async def main():
    if sys.argv[1] == "edge":
        a = await asyncio.start_server(staff, EDGES[sys.argv[2]], 80); b = await asyncio.start_server(company, EDGES[sys.argv[2]], 7844); await asyncio.gather(a.serve_forever(), b.serve_forever())
    if sys.argv[1] == "connector": await asyncio.gather(*(hold(e) for e in EDGES.values() for _ in range(8)))
if __name__ == "__main__":
    if sys.argv[1] == "badge": print(badge(*sys.argv[2:5]))
    else: asyncio.run(main())
