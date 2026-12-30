"""손님이 적은 주소의 사진을 app이 대신 가져와요. 검사하는 방법을 바꿔 가며 안쪽(redis)까지 닿는지 봐요.   fetch.py none|text|name|pinned"""
import http.client, ipaddress, re, socket, sys, urllib.parse, urllib.request

INSIDE = [ipaddress.ip_network(n) for n in ("0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8", "169.254.0.0/16", "172.16.0.0/12", "192.168.0.0/16", "::1/128", "fc00::/7", "fe80::/10")]


def inside(ip): a = ipaddress.ip_address(ip); a = getattr(a, "ipv4_mapped", None) or a; return any(a in n for n in INSIDE)
def addresses(host): return [i[4][0] for i in socket.getaddrinfo(host, None, socket.AF_INET, socket.SOCK_STREAM)]
def body(raw): return "사진" if raw == b"photo" else "안쪽의 답: " + raw.decode()[:26]


def none(url): return body(urllib.request.urlopen(url, timeout=2).read())


def text(url):                                                       # 주소의 글자만 봐요
    if re.search(r"//(10|127|192\.168)\.", url): return "막음"
    return none(url)


def name(url):                                                       # 이름을 풀어 확인하지만, 연결할 때 다시 풀고 넘겨주는 답도 따라가요
    if any(map(inside, addresses(urllib.parse.urlsplit(url).hostname))): return "막음"
    return none(url)


def pinned(url):                                                     # 한 번 푼 주소를 확인하고 바로 그 주소로 연결해요. 넘겨주는 답은 따라가지 않아요
    u = urllib.parse.urlsplit(url); found = addresses(u.hostname); port = u.port or {"http": 80, "https": 443}.get(u.scheme)
    if not port or any(map(inside, found)): return "막음"
    c = http.client.HTTPConnection(found[0], port, timeout=2); c.request("GET", u.path or "/", headers={"Host": u.hostname}); r = c.getresponse()
    return body(r.read(100_000)) if r.status == 200 else f"막음(답 {r.status}을 따라가지 않음)"


for label, url in (("보통 사진", "http://image.example.net:443/"), ("안쪽 주소를 그대로", "http://10.0.20.30:6379/"), ("안쪽을 가리키는 이름", "http://trick.example.net:6379/"),
                   ("안쪽으로 넘기는 답", "http://away.example.net:443/"), ("답이 바뀌는 이름", "http://flip.example.net:6379/")):
    if label == "답이 바뀌는 이름" and sys.argv[1] in ("none", "text"): continue                   # 이름을 확인하는 방법에만 뜻이 있어요
    try: out = globals()[sys.argv[1]](url)
    except OSError as e: out = f"안쪽에 닿지 않음({type(e).__name__})"
    print(f"{label}: {out}")
