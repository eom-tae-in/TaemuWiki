"""함께 고친 횟수로 '같이 바뀌는 것'을 찾아요. 변경 열두 건은 지어낸 기록이에요(02_changes.csv)."""
import csv
from collections import Counter
from itertools import combinations
from pathlib import Path

rows = list(csv.DictReader(Path(__file__).with_name('02_changes.csv').open(encoding='utf-8')))
#region count
touched, together, askers = Counter(), Counter(), {}
for r in rows:
    files = sorted(r['고친 파일'].split(';'))
    for f in files:
        touched[f] += 1
        askers.setdefault(f, Counter())[r['부탁한 사람']] += 1
    for pair in combinations(files, 2): together[pair] += 1
#endregion

print('함께 고친 비율(둘 중 하나라도 고친 변경 가운데)')
for (a, b), n in together.most_common():
    print(f'  {a:14}{b:14}{n}/{touched[a] + touched[b] - n}  {n / (touched[a] + touched[b] - n):.0%}')
print('고쳐 달라고 한 사람')
for f, c in sorted(askers.items(), key=lambda x: -len(x[1])):
    print(f'  {f:14}' + ', '.join(f'{k} {n}' for k, n in c.most_common()))
