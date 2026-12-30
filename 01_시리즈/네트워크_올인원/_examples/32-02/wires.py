"""ss의 출력을 받아 '누가 → 누구  몇 개'로 세요. 앱의 이름과 주소는 인자로 받아요"""
import collections, sys
name = {ip: n for n, ip in (a.split("=") for a in sys.argv[1:])}
DOOR = {"443", "8080", "9000", "6379", "3306", "9092"}
n = collections.Counter()
for line in sys.stdin:
    a, b = (x.replace("[::ffff:", "").replace("]", "").rsplit(":", 1) for x in line.split()[2:4])
    if b[1] in DOOR and b[0] in name and a[0] in name: n[name[a[0]], name[b[0]], b[1]] += 1
for (who, to, port), k in sorted(n.items()): print(f"{who:8}→ {to}:{port:5} {k:3}개")
