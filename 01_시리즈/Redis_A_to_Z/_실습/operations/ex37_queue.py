"""연습문제 37. 한 대에서 잘 돌던 작업 큐와 장바구니를 클러스터로 옮겼어요."""
from ops import *

box = Box(); names = ('N1', 'N2', 'N3'); cluster(box, names)
def at(key): return names[(int(box.ask('N1', f'CLUSTER KEYSLOT {key}')) * 3) // 16384]
print('# 큐: 이름만 다른 두 List'); n = at('jobs:todo'); box.type(n, 'RPUSH jobs:todo j1', 'LMOVE jobs:todo jobs:doing LEFT RIGHT')
print('# 큐: 중괄호로 묶으면'); n = at('{jobs}:todo'); box.type(n, 'RPUSH {jobs}:todo j1', 'LMOVE {jobs}:todo {jobs}:doing LEFT RIGHT')
print('# 장바구니 9,000개를 묶는 두 방법')
for title, tag in (('{cart}:사용자', '{{cart}}:U{}'), ('cart:{사용자}', 'cart:{{U{}}}')):
    before = [int(box.ask(m, 'DBSIZE')) for m in names]
    sh('docker', 'exec', '-i', box.id, 'sh', '-c', 'redis-cli -c -p 7001 > /dev/null', text=''.join(f'HSET {tag.format(i)} item 1\r\n' for i in range(9000)))
    print(f'{title}: ' + ', '.join(f'{m} {comma(int(box.ask(m, "DBSIZE")) - b)}개' for m, b in zip(names, before)))
