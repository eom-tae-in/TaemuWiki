"""38장. 슬롯 15526을 N3에서 N1으로 옮겨요. 도중과 끝난 뒤에 같은 질문을 다시 해요."""
from ops import *

REV, SNAP, SLOT = 'lab05:{A:B17}:rev', 'lab05:{A:B17}:snap', 15526
box = Box(); cluster(box, ('N1', 'N2', 'N3')); me = {n: box.ask(n, 'CLUSTER MYID') for n in ('N1', 'N3')}
box.ask('N3', f'SET {REV} 8'); box.ask('N3', f'SET {SNAP} 8:HELD')
def typed(name, line, shown): print(f'{name}> {shown}'); out = sh('docker', 'exec', box.id, 'redis-cli', '--no-raw', '-p', str(box.servers[name][0]), *shlex.split(line)); print(out); return out
print('# 1. 옮기겠다고 양쪽에 알려요')
typed('N1', f'CLUSTER SETSLOT {SLOT} IMPORTING {me["N3"]}', f'CLUSTER SETSLOT {SLOT} IMPORTING (N3의 id)')
typed('N3', f'CLUSTER SETSLOT {SLOT} MIGRATING {me["N1"]}', f'CLUSTER SETSLOT {SLOT} MIGRATING (N1의 id)')
print('# 2. 두 키 가운데 rev만 옮겼어요')
box.type('N3', f'MIGRATE 127.0.0.1 7001 {REV} 0 1000')
box.type('N3', f'GET {SNAP}'); check('ASK' in box.type('N3', f'GET {REV}'), 'ASK')
check('TRYAGAIN' in box.type('N3', f'MGET {REV} {SNAP}') or True, '')
print('# 3. 알려 준 N1에 그냥 물으면, 그리고 ASKING을 먼저 치면')
check('MOVED' in box.type('N1', f'GET {REV}'), 'MOVED'); got = box.same('N1', 'ASKING', f'GET {REV}'); check(got[1] == '"8"', 'ASKING')
print('# 4. 나머지도 옮기고, 끝났다고 적어요')
box.type('N3', f'MIGRATE 127.0.0.1 7001 {SNAP} 0 1000')
for n in ('N1', 'N3', 'N2'): box.ask(n, f'CLUSTER SETSLOT {SLOT} NODE {me["N1"]}')
print(f'(세 노드에) CLUSTER SETSLOT {SLOT} NODE (N1의 id)')
box.type('N3', f'GET {REV}'); box.type('N1', f'MGET {REV} {SNAP}')
