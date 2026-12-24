"""32장. fsync를 기다리면 쓰기 하나가 얼마나 느려지나요? 연결 1개와 50개를 견줘요."""
from ops import *
import re

box = Box()
for c, n in ((1, 5000), (50, 50000)):
    for policy in ('no', 'everysec', 'always'):
        box.start(policy, 7001, '--save', '', '--appendonly', 'yes', '--appendfsync', policy)
        out = box.run(f'redis-benchmark -p 7001 -q -c {c} -n {n} -t set')
        rps = float(re.findall(r'([\d.]+) requests per second', out)[-1]); p50 = re.findall(r'p50=([\d.]+)', out)[-1]
        print(f'연결 {c:>2}개, {policy:<9} 초당 {comma(rps):>8}번, 가운데값 {p50}ms')
        box.signal(policy, 'KILL')
