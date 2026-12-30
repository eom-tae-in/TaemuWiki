"""로드밸런서의 카드 하나(AZ마다 한 대).   python3 lb.py 이름    설정은 cloud.py가 /run/lb/이름.json에 적어 둬요.
ALB(application)는 HTTP를 읽어 대신 물어보고, NLB(network)는 nftables로 목적지 주소만 바꿔요. 대상의 상태는 카드마다 따로 확인해서
/run/lb/health/에 적어요. describe-target-health가 그것을 보여 줘요."""
import base64, collections, fnmatch, http.client, ipaddress, itertools, json, os, random, socket, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ME, FILE = sys.argv[1], f"/run/lb/{sys.argv[1]}.json"
conf, state, turn, one = {}, {}, itertools.count(), threading.RLock()


def read():
    global conf
    try: conf = json.load(open(FILE))
    except (OSError, ValueError): pass


# ---------------------------------------------------------------- 대상의 상태

def ask(g, ip, port):
    """상태 확인 한 번: (됐나, 이유, 설명)"""
    port, wait = port if g["port"] == "traffic-port" else int(g["port"]), g["timeout"]
    try:
        if g["protocol"] == "TCP": socket.create_connection((ip, port), wait).close(); return True, None, None
        c = http.client.HTTPConnection(ip, port, timeout=wait); c.request("GET", g["path"], headers={"User-Agent": "ELB-HealthChecker/2.0"})
        code = str(c.getresponse().status); c.close()
        good = any(code == x or ("-" in x and x.split("-")[0] <= code <= x.split("-")[1]) for x in g["codes"].split(","))
        return good, None if good else "Target.ResponseCodeMismatch", None if good else f"Health checks failed with these codes: [{code}]"
    except socket.timeout: return False, "Target.Timeout", "Request timed out"
    except OSError: return False, "Target.FailedHealthChecks", "Health checks failed"


def watch(tg, key, ip, port):
    run, now = 0, state[tg, key]
    while True:
        g = conf["groups"].get(tg)
        if not g or key not in g["targets"]: state.pop((tg, key), None); return tell()
        t = time.time(); good, reason, text = ask(g, ip, port)
        run = max(run, 0) + 1 if good else min(run, 0) - 1
        was = now["state"]
        if was == "initial": now.update(state="healthy" if good else "unhealthy")               # 처음 한 번은 바로 믿어요
        elif good and run >= g["up"]: now.update(state="healthy")
        elif not good and -run >= g["down"]: now.update(state="unhealthy")
        now.update(reason=reason if now["state"] == "unhealthy" else None, text=text if now["state"] == "unhealthy" else None)
        if was != now["state"] or now.get("told") != reason: now["told"] = reason; tell()
        time.sleep(max(0.1, g["interval"] - time.time() + t))


def tell():
    os.makedirs("/run/lb/health", exist_ok=True)
    with one:
        for tg in conf["groups"]:
            f = f"/run/lb/health/{tg.rsplit('/', 1)[1]}.{ME}"; open(f + ".new", "w").write(json.dumps({k: v for (t, k), v in list(state.items()) if t == tg})); os.replace(f + ".new", f)
        if conf["type"] == "network": rewrite()


def usable(tg):
    """보낼 수 있는 대상: 건강한 것. 하나도 없으면 모두에게 보내요(fail open)"""
    g = conf["groups"].get(tg) or {"targets": {}}
    near = {k: v for k, v in g["targets"].items() if (g.get("cross", True) or v[2] == conf["az"]) and v[2] not in conf.get("shifted", [])}
    good = [v for k, v in near.items() if state.get((tg, k), {}).get("state") == "healthy"]
    return good or list(near.values())


# ---------------------------------------------------------------- NLB: 주소만 바꿔요

def rewrite():
    pre, post, keep = [], ["ct mark 7 masquerade"], []
    for l in conf["listeners"]:
        to = usable(l["group"]); pre_to = ", ".join(f"{i} : {ip} . {p}" for i, (ip, p, _) in enumerate(to))
        if to: pre.append(f"fib daddr type local tcp dport {l['port']} dnat ip to jhash ip saddr . tcp sport mod {len(to)} map {{ {pre_to} }}")
        if not conf["groups"].get(l["group"], {}).get("preserve"): post += [f"ip daddr {ip} tcp dport {p} ct status dnat masquerade" for ip, p, _ in to]
    text = "\n".join(["add table ip lb", "delete table ip lb", "table ip lb {", "chain ends { type filter hook prerouting priority -150;", 'iifname "ep*" ct mark set 7', "}",
                      "chain pre { type nat hook prerouting priority -100;", *pre, "}", 'chain post { type nat hook postrouting priority 100; oifname "eth0" jump to_target', "}", "chain to_target {", *post, "}", "}"]) + "\n"
    if text != rewrite.__dict__.get("last"): rewrite.last = text; subprocess.run(["nft", "-f", "-"], input=text, text=True)


# ---------------------------------------------------------------- WAF: ALB가 규칙을 보고 요청을 거르게 해요

MANAGED = {"AWSManagedRulesCommonRuleSet": [("NoUserAgent_HEADER", lambda r: "user-agent" not in r["headers"]), ("SizeRestrictions_BODY", lambda r: len(r["body"]) > 8192)]}   # 진짜는 23개. 그 가운데 둘만
came, over, counted = collections.defaultdict(collections.deque), {}, {}


def part(field, r):
    """규칙이 볼 부분. 본문은 8KB까지만 봐요. (글자, 넘쳤을 때의 처리)"""
    kind, how = next(iter(field.items()))
    if kind == "SingleHeader": return r["headers"].get(how["Name"].lower(), "").encode(), None
    if kind == "Body": return r["body"][:8192], how.get("OversizeHandling", "CONTINUE") if len(r["body"]) > 8192 else None
    return {"UriPath": r["path"], "QueryString": r["query"], "Method": r["method"]}[kind].encode(), None


def client(way, r):
    """규칙이 손님으로 볼 주소: 연결의 상대, 또는 머리에 적힌 첫 번째 주소"""
    if not way: return r["ip"]
    return r["headers"].get(way["HeaderName"].lower(), "").split(",")[0].strip()


def fits(name, st, r):
    kind, x = next(iter(st.items()))
    if kind == "NotStatement": return not fits(name, x["Statement"], r)
    if kind == "AndStatement": return all(fits(name, y, r) for y in x["Statements"])
    if kind == "OrStatement": return any(fits(name, y, r) for y in x["Statements"])
    if kind == "IPSetReferenceStatement":
        who = client(x.get("IPSetForwardedIPConfig"), r); return bool(who) and any(ipaddress.ip_address(who) in ipaddress.ip_network(n) for n in conf["ipsets"].get(x["ARN"], []))
    if kind == "SizeConstraintStatement":
        return {"GT": len(r["body"]) > x["Size"], "LT": len(r["body"]) < x["Size"]}[x["ComparisonOperator"]]
    if kind == "ByteMatchStatement":
        text, big = part(x["FieldToMatch"], r); find = base64.b64decode(x["SearchString"])
        if big in ("MATCH", "NO_MATCH"): return big == "MATCH"
        return {"CONTAINS": find in text, "EXACTLY": find == text, "STARTS_WITH": text.startswith(find), "ENDS_WITH": text.endswith(find)}[x["PositionalConstraint"]]
    if kind == "RateBasedStatement":                                                     # 요청마다 세지 않고 5초마다 셈을 맞춰요. 그래서 한도를 조금 넘겨서 막혀요
        if "ScopeDownStatement" in x and not fits(name, x["ScopeDownStatement"], r): return False
        who = client(x.get("ForwardedIPConfig") if x["AggregateKeyType"] == "FORWARDED_IP" else None, r); q, now = came[name, who], time.time(); q.append(now)
        if now - counted.get(name, 0) > 5:
            counted[name] = now
            for (n, w), t in came.items():
                while n == name and t and t[0] < now - x.get("EvaluationWindowSec", 300): t.popleft()
                if n == name: over[n, w] = len(t) > x["Limit"]
        return over.get((name, who), False)
    return False


def waf(acl, r):
    """규칙을 번호가 작은 것부터 봐요: 막을지, 어느 규칙이 정했는지"""
    seen, end = [], ("ALLOW" if "Allow" in acl["DefaultAction"] else "BLOCK", "Default_Action")
    with one:
        for rule in sorted(acl["Rules"], key=lambda x: x["Priority"]):
            group = rule["Statement"].get("ManagedRuleGroupStatement")
            if group:
                change = {o["Name"]: next(iter(o["ActionToUse"])) for o in group.get("RuleActionOverrides", [])}
                hits = [(f"{rule['Name']}/{n}", "Count" if "Count" in rule.get("OverrideAction", {}) else change.get(n, "Block")) for n, test in MANAGED.get(group["Name"], []) if test(r)]
            else: hits = [(rule["Name"], next(iter(rule["Action"])))] if fits(rule["Name"], rule["Statement"], r) else []
            for n, act in hits:
                if act == "Count": seen.append(n)
                else: end = (act.upper(), n); break
            if end[1] != "Default_Action": break
    with open(f"/run/lb/{ME}.waf", "a") as f:
        f.write(json.dumps({"action": end[0], "terminatingRuleId": end[1], "nonTerminatingMatchingRules": seen, "clientIp": r["ip"], "httpMethod": r["method"], "uri": r["path"]}) + "\n")
    return end[0] == "BLOCK"


# ---------------------------------------------------------------- ALB: 요청을 읽고 대신 물어요

class Door(BaseHTTPRequestHandler):
    protocol_version, wbufsize, disable_nagle_algorithm, timeout = "HTTP/1.1", -1, True, 60
    def log_message(self, *a): pass

    def reply(self, code, body=b"", head=()):
        self.send_response_only(code); self.send_header("Server", "awselb/2.0")
        for k, v in head: self.send_header(k, v)
        self.send_header("Content-Length", str(len(body))); self.end_headers()
        if self.command != "HEAD": self.wfile.write(body)
        self.wfile.flush()

    def fail(self, code):
        name = {502: "Bad Gateway", 503: "Service Temporarily Unavailable", 504: "Gateway Time-out", 403: "Forbidden"}[code]
        self.reply(code, f"<html><head><title>{code} {name}</title></head></html>\n".encode())

    def pick(self):
        l = next(l for l in conf["listeners"] if l["port"] == self.server.server_address[1])
        host = self.headers.get("Host", "").split(":")[0]
        for r in l["rules"]:
            if all(any(fnmatch.fnmatch({"path-pattern": self.path.split("?")[0], "host-header": host}.get(f, ""), v) for v in vs) for f, vs in r["if"]): return r["do"]
        return l["do"]

    def do_GET(self):
        start, body = time.time(), self.rfile.read(int(self.headers.get("Content-Length") or 0))
        do, sent, code, target_code, took = self.pick(), "-", 0, "-", -1
        path, _, query = self.path.partition("?")
        if conf.get("acl") and waf(conf["acl"], dict(ip=self.client_address[0], method=self.command, path=path, query=query, body=body, headers={k.lower(): v for k, v in self.headers.items()})): code = 403; self.fail(403)
        elif do["Type"] == "fixed-response":
            x = do["FixedResponseConfig"]; code = int(x["StatusCode"]); self.reply(code, (x.get("MessageBody", "") + "\n").encode())
        elif do["Type"] == "redirect":
            x = do["RedirectConfig"]; code = int(x["StatusCode"][-3:]); self.reply(code, head=[("Location", f"{x['Protocol'].lower()}://{self.headers.get('Host', '').split(':')[0]}:{x['Port']}{self.path}")])
        else:
            gs = do.get("ForwardConfig", {}).get("TargetGroups") or [{"TargetGroupArn": do["TargetGroupArn"], "Weight": 1}]
            tg = random.choices([g["TargetGroupArn"] for g in gs], [g.get("Weight", 1) for g in gs])[0]; to = usable(tg)
            if not to: code = 503; self.fail(503)
            else:
                ip, port, _ = to[next(turn) % len(to)]; sent, asked = f"{ip}:{port}", time.time()
                head = {k: v for k, v in self.headers.items() if k.lower() not in ("connection", "keep-alive", "x-forwarded-for")}
                seen = self.headers.get("X-Forwarded-For"); me = self.client_address[0]
                head |= {"X-Forwarded-For": f"{seen}, {me}" if seen else me, "X-Forwarded-Proto": "http", "X-Amzn-Trace-Id": self.headers.get("X-Amzn-Trace-Id", f"Root=1-{int(start):08x}-{os.urandom(12).hex()}")}
                try:
                    c = http.client.HTTPConnection(ip, port, timeout=conf["connect"]); c.connect(); c.sock.settimeout(conf["idle"])
                    c.request(self.command, self.path, body or None, head); r = c.getresponse(); data = r.read()
                    took = time.time() - asked; code = target_code = r.status; self.reply(code, data, [(k, v) for k, v in r.getheaders() if k.lower() not in ("content-length", "server", "connection")])
                except socket.timeout: code = 504; self.fail(504)
                except (OSError, http.client.HTTPException): code = 502; self.fail(502)
        with open(f"/run/lb/{ME}.log", "a") as f:
            f.write(f"http {time.strftime('%Y-%m-%dT%H:%M:%S', time.gmtime())}Z {conf['id']} {self.client_address[0]}:{self.client_address[1]} {sent} {"0.000" if took >= 0 else "-1"} {took if took < 0 else f"{took:.3f}"} {"0.000" if took >= 0 else "-1"} {code} {target_code} \"{self.command} http://{self.headers.get('Host', '-')}{self.path} HTTP/1.1\"\n")

    do_POST = do_PUT = do_DELETE = do_HEAD = do_GET


class Server(ThreadingHTTPServer):
    request_queue_size, daemon_threads = 128, True
    def server_bind(self): self.socket.setsockopt(1, 2, 1); self.socket.bind(self.server_address); self.server_name, self.server_port = ME, self.server_address[1]
    def handle_error(self, *a): pass


doors, seen = {}, None
while True:
    read()
    now = json.dumps(conf)
    if conf and now != seen:
        seen = now
        for tg, g in conf["groups"].items():
            for key, (ip, port, _) in g["targets"].items():
                if (tg, key) not in state: state[tg, key] = {"state": "initial", "reason": "Elb.InitialHealthChecking", "text": "Initial health checks in progress"}; threading.Thread(target=watch, args=(tg, key, ip, port), daemon=True).start()
        if conf["type"] == "application":
            for l in conf["listeners"]:
                if l["port"] not in doors: doors[l["port"]] = s = Server(("0.0.0.0", l["port"]), Door); threading.Thread(target=s.serve_forever, daemon=True).start()
        tell()
    time.sleep(0.2)
