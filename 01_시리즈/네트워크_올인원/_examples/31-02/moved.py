"""moved.py save   지금 값을 적어 둬요.   moved.py   버림, 오류, 재전송에 관한 숫자 가운데 그 뒤로 늘어난 것만 적어요"""
import os, re, sys, urllib.request
SAVE = "/tmp/before"
now = {}
for line in urllib.request.urlopen("http://rental:9100/metrics").read().decode().splitlines():
    if not line.startswith("#"):
        name, value = line.rsplit(" ", 1); now[name] = float(value)
if "save" in sys.argv:
    with open(SAVE, "w") as f: f.writelines(f"{v} {k}\n" for k, v in now.items())
else:
    old = {k.rstrip("\n"): float(v) for v, k in (l.split(" ", 1) for l in open(SAVE))}
    want = re.compile(r"drop|err|overflow|overrun|fifo|missed|Retrans|Rcvbuf", re.I)
    rows = [(v - old.get(k, 0), k) for k, v in now.items() if want.search(k) and v > old.get(k, 0)]
    for d, k in sorted(rows, reverse=True): print(f"{d:10,.0f}  {k.removeprefix('node_')}")
    if not rows: print("         -  늘어난 숫자가 없어요")
