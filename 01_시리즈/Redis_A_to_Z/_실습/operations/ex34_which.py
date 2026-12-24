"""연습문제 34. WAIT 1이 1이라고 답한 뒤에도 화면에 옛값이 보여요. 복제본은 둘이에요."""
from ops import *

box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0']
box.start('P', 7001, *one)
for r, port in (('R1', 7002), ('R2', 7003)): box.start(r, port, *one, '--replicaof', '127.0.0.1 7001')
for r in ('R1', 'R2'): until(lambda: box.info(r, 'master_link_status') == 'up' and box.info(r, 'master_sync_in_progress') == '0')
box.ask('P', 'SET lab05:post:count 7'); time.sleep(0.3); box.ask('R2', 'REPLICAOF 127.0.0.1 1')
print('# R2의 복제가 끊긴 사이에 글을 하나 올려요')
got = box.same('P', 'INCR lab05:post:count', 'WAIT 1 1000'); check(got[1] == '(integer) 1', 'R1이 확인')
box.type('R1', 'GET lab05:post:count'); got = box.type('R2', 'GET lab05:post:count'); check(got == '"7"', '옛값')
print('# 끊긴 복제본은 옛값을 답하지 못하게 정하면'); box.ask('R2', 'CONFIG SET replica-serve-stale-data no')
box.type('R2', 'GET lab05:post:count')
