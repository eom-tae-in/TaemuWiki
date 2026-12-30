"""요청 하나를 길 위의 다섯 자리에서 잡아, 장비를 지날 때마다 무엇이 바뀌는지 보여 줘요."""
import json
import re
import struct
import subprocess
import sys
import time

SPOTS = [("laptop", "eth0", 443, "노트북을 나설 때"), ("router", "wan", 443, "공유기를 나설 때"), ("isp", "up0", 443, "사업자를 나설 때"),
         ("lb", "eth0", 443, "로드밸런서에 올 때"), ("app", "eth0", 8080, "앱에 올 때")]
OWNER = {"laptop": "노트북", "phone": "휴대전화", "router": "공유기", "isp": "사업자", "dns": "DNS", "cloud": "클라우드", "lb": "로드밸런서", "app": "앱"}


def on(host, *cmd, **more):
    return subprocess.Popen(["ip", "netns", "exec", host, *cmd], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, **more)


def owners():
    """MAC 주소가 누구의 카드인지"""
    out = {}
    for host, name in OWNER.items():
        for card in json.loads(on(host, "ip", "-j", "link").communicate()[0]):
            out[card["address"]] = name
    return out


def catch():
    """자리마다 데이터가 실린 첫 패킷 하나를 잡아요. 바이트 그대로 돌려줘요."""
    want = "tcp dst port {} and tcp[tcpflags] & tcp-push != 0"
    dogs = [on(h, "tcpdump", "-U", "-c", "1", "-n", "-i", card, "-w", "-", want.format(port)) for h, card, port, _ in SPOTS]
    time.sleep(1.5)
    on("laptop", "curl", "-s", "-o", "/dev/null", "https://api.example.com/bikes/123").wait()
    for dog in dogs:
        try:
            raw = dog.communicate(timeout=5)[0]
        except subprocess.TimeoutExpired:
            dog.kill()
            sys.exit("패킷을 다 잡지 못했어요. see를 한 번 더 실행해요")
        yield raw[24 + 16:]                       # pcap의 머리말 24바이트와 패킷마다의 16바이트를 건너뛰어요


def read(frame):
    mac = lambda b: ":".join(f"{x:02x}" for x in b)
    ip = frame[14:]
    tcp = ip[(ip[0] & 15) * 4:]
    body = tcp[(tcp[12] >> 4) * 4:struct.unpack("!H", ip[2:4])[0] - (ip[0] & 15) * 4]
    addr = lambda b: ".".join(map(str, b))
    src, dst = struct.unpack("!HH", tcp[:4])
    return dict(to=mac(frame[:6]), by=mac(frame[6:12]), type=frame[12:14].hex(), ttl=ip[8], proto=ip[9],
                a=f"{addr(ip[12:16])}:{src}", b=f"{addr(ip[16:20])}:{dst}", body=body)


def inside(body):
    if body[:1] == b"\x16":
        return "TLS 악수(읽을 수 없음)" if body[5] != 1 else "TLS ClientHello"
    return re.split(rb"\r\n", body)[0].decode("ascii", "replace")


def pad(text, width):
    return text + " " * (width - sum(2 if ord(c) > 0x1100 else 1 for c in text))


names, frames = owners(), [read(f) for f in catch()]
if sys.argv[1:] == ["tags"]:
    f = frames[0]
    print(f"EtherType  0x{f['type']}")
    print(f"Protocol   {f['proto']}")
    print(f"Port       {f['b'].split(':')[1]}")
    print(f"담긴 것    {inside(f['body'])}")
else:
    for (_, _, _, spot), f in zip(SPOTS, frames):
        print(pad(spot, 21) + pad(f"{names.get(f['by'], '?')} -> {names.get(f['to'], '?')}", 26) + f"TTL {f['ttl']}")
        print(f"   {f['a']} -> {f['b']}   {inside(f['body'])}")
