"""리졸버의 기록에서 이상한 물음을 골라요.  dnswatch.py 기록파일
  한 컴퓨터가 한 도메인 아래에서 처음 보는 이름을 20개 넘게 묻고, 맨 앞 칸이 평균 25글자를 넘으면 알려요"""
import collections, re, sys

names = collections.defaultdict(set); total = collections.Counter()
for line in open(sys.argv[1]):
    m = re.search(r"info: (\S+) (\S+)\. (\S+) IN$", line)
    if m: who, name = m[1], m[2].lower(); base = ".".join(name.split(".")[-3:]); names[who, base].add(name.split(".")[0]); total[who] += 1
for (who, base), first in sorted(names.items()):
    long = sum(map(len, first)) / len(first)
    if len(first) > 20 and long > 25: print(f"알림: {who}가 {base} 아래에서 다른 이름 {len(first)}개를 물음, 맨 앞 칸 평균 {long:.0f}글자")
print("모두", ", ".join(f"{w} {n}번" for w, n in total.items()))
