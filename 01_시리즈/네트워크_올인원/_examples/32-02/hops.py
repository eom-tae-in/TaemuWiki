"""tcpdump의 출력에서 서버들이 서로 부른 일만 골라 시간 순서로 적어요.  hops.py 이름=주소 …"""
import re, sys
name = dict(reversed(a.split("=")) for a in sys.argv[1:])
packets = []
for line in sys.stdin.buffer.read().decode(errors="replace").splitlines():
    m = re.match(r"(\d+\.\d+) IP (\S+)\.(\d+) > (\S+)\.(\d+): .*length (\d+)", line)
    if m: packets.append([float(m[1]), m[2], m[3], m[4], m[5], ""])
    elif packets: packets[-1][5] += line
def what(text):
    if m := re.search(r"(GET|POST) (/[^? ]*)\S* HTTP/1.1", text): return f"{m[1]} {m[2]}"
    if m := re.search(r"(SELECT|UPDATE|INSERT (?:IGNORE )?INTO)\s.*?(?:FROM )?\b(rentals|bikes|outbox|stations|mileage|done|users)\b", text): return f"{m[1]} {m[2]}"
    if "COMMIT" in text and "isolation" not in text: return "COMMIT"
    if "PUBLISH" in text: return "PUBLISH live"
    if "rental-producer" in text: return "SEND rental"
start, dirty = None, set()          # dirty: 고친 것이 있어 COMMIT을 적을 연결
for i, (t, a, ap, b, bp, text) in enumerate(packets):
    w = what(text)
    if not w or bp not in ("8080", "9000", "6379", "3306", "9092") or w == "SELECT outbox": continue
    if start is None:
        if name.get(a) != "front": continue
        start = t
    if w == "COMMIT" and (a, ap) not in dirty: continue
    dirty.discard((a, ap)) if w == "COMMIT" else bp == "3306" and w[0] in "UI" and dirty.add((a, ap))
    back = next((p[0] for p in packets[i + 1:] if (p[1], p[2], p[3], p[4]) == (b, bp, a, ap)), None)
    print(f"{(t - start) * 1000:6.1f}ms  {name.get(a, a) + ':' + ap:14} → {name.get(b, b) + ':' + bp:13} {w:22}" + (f"{(back - t) * 1000:6.1f}ms 뒤 답" if back else ""))
