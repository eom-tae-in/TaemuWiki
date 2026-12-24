"""34장. 저장하지 않는 주 노드가 죽었다가 저절로 다시 켜지면, 복제본의 자료는 어떻게 되나요?"""
from ops import *

box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0']
box.start('P', 7001, *one); box.start('R', 7002, *one, '--replicaof', '127.0.0.1 7001')
until(lambda: box.info('R', 'master_link_status') == 'up')
box.run('seq 1 1000 | sed "s/.*/SET lab05:k:& v/" | redis-cli -p 7001 > /dev/null'); box.ask('P', 'WAIT 1 3000')
print('# 사고 전'); box.type('P', 'DBSIZE'); box.type('R', 'DBSIZE')
box.signal('P', 'KILL')
print('# 주 노드가 죽은 직후. 복제본에는 아직 다 있어요'); box.type('R', 'DBSIZE')
box.again('P'); until(lambda: box.info('R', 'master_link_status') == 'up' and box.ask('R', 'DBSIZE') == '0')
print('# 자동 재시작으로 빈 주 노드가 켜졌고, 복제본이 다시 이어졌어요'); box.type('P', 'DBSIZE'); box.type('R', 'DBSIZE')
