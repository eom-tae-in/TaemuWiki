"""34장. 쓰기는 성공했는데 복제본은 옛값이에요. WAIT의 답은 무엇을 뜻하나요?"""
from ops import *

box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0']
box.start('P', 7001, *one); box.start('R', 7002, *one, '--replicaof', '127.0.0.1 7001')
until(lambda: box.info('R', 'master_link_status') == 'up' and box.info('R', 'master_sync_in_progress') == '0')
print('# P는 주 노드, R은 복제본. 평소에는')
got = box.same('P', 'SET lab05:{A:B17}:view 7:AVAILABLE', 'WAIT 1 3000'); check(got[1] == '(integer) 1', '복제본 1개'); box.type('R', 'GET lab05:{A:B17}:view')
box.signal('R', 'STOP')
print('# 복제본이 멈춘 사이에 v8로 바꿔요')
got = box.same('P', 'SET lab05:{A:B17}:view 8:HELD', 'WAIT 1 500', 'GET lab05:{A:B17}:view'); check(got[1:] == ['(integer) 0', '"8:HELD"'], '확인은 0, 값은 그대로')
print('# 새 연결에서 WAIT만 따로 부르면. 이 연결은 쓴 것이 없어요')
box.type('P', 'WAIT 1 500')
box.ask('P', 'CONFIG SET min-replicas-max-lag 1'); box.ask('P', 'CONFIG SET min-replicas-to-write 1'); time.sleep(3)
print('# 건강한 복제본이 없으면 쓰기를 받지 않게 정하면')
box.type('P', 'SET lab05:{A:B17}:view 9:AVAILABLE')
box.signal('R', 'CONT'); until(lambda: box.ask('R', 'GET lab05:{A:B17}:view') == '8:HELD')
print('# 복제본이 다시 움직인 뒤')
box.type('R', 'GET lab05:{A:B17}:view', 'SET lab05:{A:B17}:view 9:AVAILABLE')
