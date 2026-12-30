"""story.py    여러 자리에서 뜬 패킷(표준 입력)을 한 시계로 읽어, 요청마다 큰 일이 언제 일어났는지 적어요. 시각은 첫 패킷부터 센 ms예요"""
import re, sys
P = re.compile(r"(\S+) > (\S+), ethertype IPv4 \S+, length \d+: (\S+?)\.(\d+) > (\S+?)\.(\d+): (.*)")
NAME = {"198.51.100.20": "CDN", "198.51.100.21": "CDN", "198.51.100.150": "로드밸런서", "10.0.0.50": "로드밸런서", "10.0.10.60": "게이트웨이", "10.0.10.87": "대여소 앱",
        "10.0.20.30": "Redis", "10.0.20.40": "MariaDB", "10.0.10.98": "예측 서버", "192.168.0.10": "노트북", "192.0.2.53": "DNS", "10.0.10.72": "회원 앱"}
rows, seen, t0, asked, busy = [], set(), None, 0, False
def say(t, who, what): rows.append((t, who, what))
for line in sys.stdin:
    p = line.rstrip("\n").split(" ", 2)
    if len(p) < 3 or not re.match(r"\d+\.\d+$", p[1]): continue
    spot, t, rest = p[0], float(p[1]), p[2]
    if spot == "pc:eth0" and "Request who-has" in rest and t0 is None: t0 = t; say(t, "노트북", "ARP: 공유기의 MAC을 물음")
    m = P.match(rest)
    if not m or t0 is None: continue
    _, _, a, ap, b, bp, x = m.groups(); n = int((re.search(r"length (\d+)", x) or [0, 0])[1]); who, to = NAME.get(a, a), NAME.get(b, b)
    if spot == "pc:eth0":
        if "A? " in x: say(t, who, "DNS에 이름을 물음")
        elif " A 198" in x: say(t, who, "주소를 답함")
        elif "[S]" in x: say(t, who, f"CDN에 연결 시작 {a}:{ap}")
        elif ap == "443" and n > 700 and "TLS" not in seen: seen.add("TLS"); say(t, who, "인증서를 보냄")
        elif bp == "443" and 517 == n: say(t, who, "TLS 인사(ClientHello)")
        elif bp == "443" and n > 400: asked += 1; busy = True; say(t, who, f"요청 {asked} 보냄, {n}바이트")
        elif ap == "443" and 150 < n < 260 and busy: busy = False; say(t, who, f"답 {asked} 받음, {n}바이트")
        elif "[F.]" in x and bp == "443": say(t, who, "연결을 닫음")
    elif (spot, a) in (("lb:eth0", "198.51.100.21"), ("gw:eth0", "10.0.0.50"), ("station:eth0", "10.0.10.60"), ("station:eth0", "10.0.10.87")):
        if "[S]" in x: say(t, who, f"{to}에 연결 시작 {a}:{ap} → {b}:{bp}")
        elif "GET /" in x: say(t, who, f"{to}에 요청, {n}바이트")
        elif spot == "station:eth0" and a == "10.0.10.87" and n > 5 and busy:
            say(t, who, "게이트웨이에 답, " + f"{n}바이트" if b == "10.0.10.60" else f"{to}에 " + ('GET' if '"GET"' in x else 'SET' if '"SET"' in x else "물음") + f", {n}바이트")
    elif spot == "station:eth0" and n > 1 and busy and (n != 11): say(t, who, f"대여소 앱에 답, {n}바이트")
    elif spot == "lb:eth1" and a == "10.0.10.60" and n > 100: say(t, who, f"로드밸런서에 답, {n}바이트")
base = t0
for t, who, what in rows:
    if "요청 2 보냄" in what: base = t; print()
    print(f"{(t - base) * 1000:8.2f}ms  {who:6} {what}")
