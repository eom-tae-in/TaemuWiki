"""trace.py 노드1.txt 노드2.txt 이름표.txt    두 노드에서 뜬 첫 패킷(SYN)을 시각 순서로 이어 "어느 카드에서 누가 누구에게"를 적어요"""
import re, sys
names = dict(l.split() for l in open(sys.argv[3]) if len(l.split()) == 2)
rows = []
seq = lambda rest: re.search(r"seq (\d+)", rest)[1]          # 주소가 바뀌어도 첫 번호는 그대로라서, 같은 패킷인지 알 수 있어요
for n, f in ((1, sys.argv[1]), (2, sys.argv[2])):
    outer = None
    for l in open(f):
        m = re.match(r"(\d+\.\d+) (\S+)\s+(In|Out|P|B|M)\s+IP (\S+)\.(\d+) > (\S+)\.(\d+): (.*)", l)
        if m:
            t, dev, way, a, ap, b, bp, rest = m.groups()
            if "[S]" in rest: rows.append((float(t), n, dev, way, a, ap, b, bp, "", seq(rest))); outer = None
            elif "UDP" not in rest and "VXLAN" not in rest and "OTV" not in rest: outer = None
            else: outer = (float(t), dev, way)
        elif outer and (m := re.match(r"\s*IP (\S+)\.(\d+) > (\S+)\.(\d+): (.*\[S\].*)", l)):
            a, ap, b, bp, rest = m.groups(); t, dev, way = outer
            rows.append((t, n, dev, way, a, ap, b, bp, "  봉투에 싸여", seq(rest))); outer = None
who = lambda ip: ip + (f"({names[ip]})" if ip in names else "")
IN = ("In", "P", "B", "M"); first = {}; seen = set()
for r in sorted(rows): first.setdefault(r[9], r[3] in IN)      # 들어온 적 없이 나가기만 한 것은 노드가 보낸 상태 확인이라 빼요
for t, n, dev, way, a, ap, b, bp, env, num in sorted(rows):
    if not first[num]: continue
    dev = re.sub(r"^(veth|cali|lxc)[0-9a-f]+$", r"\1", dev); key = (n, dev, way, a, ap, b, bp, env)
    if key in seen: continue                     # 다시 보낸 것은 한 번만
    seen.add(key); print(f"노드 {n}  {dev:<12} {'들어옴' if way in IN else '나감  '}  {who(a)} > {who(b)}:{bp}{env}")
