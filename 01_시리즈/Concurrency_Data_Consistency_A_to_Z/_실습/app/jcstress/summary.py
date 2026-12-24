"""jcstress가 화면에 쓴 결과를 시험마다 합쳐요: python3 summary.py 화면출력.txt"""
import re, sys
from collections import defaultdict
total, order = defaultdict(lambda: defaultdict(int)), []
test = None
for line in open(sys.argv[1], encoding='utf-8'):
    m = re.search(r'moduta\.memory\.([\w.$]+)', line)
    if m: test = m[1].replace('$', '.')
    m = re.match(r'\s*(\S.*?)\s{2,}([\d,]+)\s+[<>\d.]+%\s+(\w+)\s+(.*)', line)
    if m and test:
        if test not in order: order.append(test)
        total[test][(m[1], m[4].strip(), m[3])] += int(m[2].replace(',', ''))
for t in sorted(order):
    n = sum(total[t].values())
    print(f'{t}: 모두 {n:,}번')
    for (result, desc, _), count in sorted(total[t].items(), key=lambda x: x[0][0]):
        print(f'   {result:<8}{count:>15,}번  {desc}')
