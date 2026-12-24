"""34장. WAIT 1이 1이라고 답했어도, 다른 복제본이 이어받으면 그 쓰기는 없어요."""
from ops import *

box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0']
box.start('P', 7001, *one)
for r, port in (('R1', 7002), ('R2', 7003)): box.start(r, port, *one, '--replicaof', '127.0.0.1 7001')
for r in ('R1', 'R2'): until(lambda: box.info(r, 'master_link_status') == 'up' and box.info(r, 'master_sync_in_progress') == '0')
box.ask('P', 'SET lab05:{A:B17}:view 7:AVAILABLE'); time.sleep(0.3)
box.signal('R2', 'STOP')
box.run('redis-benchmark -p 7001 -q -n 20000 -r 20000 -d 1000 -P 50 -c 1 -t set > /dev/null')
print('# R2가 20,000건 밀려 있는 사이에 v8을 쓰고, 복제본 하나의 확인을 받았어요')
got = box.same('P', 'SET lab05:{A:B17}:view 8:HELD', 'WAIT 1 1000'); check(got[1] == '(integer) 1', '하나가 확인')
box.signal('P', 'KILL'); box.signal('R2', 'CONT')
print('# 주 노드가 죽었어요. 두 복제본이 어디까지 받았는지')
off = {r: int(box.info(r, 'slave_repl_offset')) for r in ('R1', 'R2')}
check(off['R1'] > off['R2'], 'R2가 늦어요'); print('R1이 R2보다 더 많이 받았어요')
box.type('R1', 'GET lab05:{A:B17}:view')
print('# 그런데 R2를 새 주 노드로 세우면')
box.type('R2', 'REPLICAOF NO ONE'); got = box.type('R2', 'GET lab05:{A:B17}:view'); check('7' in got, '옛값')
