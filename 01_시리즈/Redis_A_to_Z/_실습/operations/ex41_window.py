"""연습문제 41. 오늘 적중률은 99%인데 방금 5분은 어떨까요? 그리고 서버가 다시 켜지면?"""
from ops import *

box = Box(); box.start('R', 6379, '--save', '', '--appendonly', 'no'); box.ask('R', 'SET hot 1')
bench = lambda n, key: box.run(f'redis-benchmark -q -n {n} -c 10 -P 50 GET {key}')
def now(): h, m, r = box.info('R', 'keyspace_hits', 'keyspace_misses', 'run_id'); return int(h), int(m), r[:6]
def tell(t, x): print(f'{t}  적중 {x[0]:>9,}  놓침 {x[1]:>7,}  run_id {x[2]}')

bench(990_000, 'hot'); bench(10_000, 'none')
a = now(); tell('10:00', a)
bench(4_000, 'hot'); bench(6_000, 'none')
b = now(); tell('10:05', b)
print(f'   10:05의 누적으로 낸 적중률   {b[0] / (b[0] + b[1]):.1%}')
h, m = b[0] - a[0], b[1] - a[1]; print(f'   5분 동안 늘어난 만큼으로     {h / (h + m):.1%}')
print('# 10:07에 서버가 다시 켜졌어요'); box.ask('R', 'SHUTDOWN NOSAVE'); until(lambda: not box.alive('R')); box.again('R'); box.ask('R', 'SET hot 1'); bench(7_000, 'hot'); bench(3_000, 'none')
c = now(); tell('10:10', c)
print(f'   10:05를 그대로 빼면          적중 {c[0] - b[0]:,}, 놓침 {c[1] - b[1]:,}')
print(f'   run_id가 바뀐 것을 알면      {c[0] / (c[0] + c[1]):.1%}  (다시 켠 뒤만)')
