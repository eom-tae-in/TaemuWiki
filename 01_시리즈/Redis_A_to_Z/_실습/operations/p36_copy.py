"""36장. 같은 키 30,000개를 복제본 둘을 붙인 한 대와 세 노드 클러스터에 넣어요. 서버마다 몇 개씩 갖나요?"""
from ops import *

N = 30_000; box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0']
rows = ''.join(f'SET lab05:{{A:B{i}}}:snap 7:{"x" * 200}\r\n' for i in range(N))
box.start('P', 6001, *one)
for r, port in (('R1', 6002), ('R2', 6003)): box.start(r, port, *one, '--replicaof', '127.0.0.1 6001')
for r in ('R1', 'R2'): until(lambda: box.info(r, 'master_link_status') == 'up')
sh('docker', 'exec', '-i', box.id, 'redis-cli', '-p', '6001', '--pipe', text=rows)
for r in ('R1', 'R2'): until(lambda: box.ask(r, 'DBSIZE') == str(N))
def show(title, names):
    print(title)
    for n in names: print(f'   {n:<3} 키 {comma(box.ask(n, "DBSIZE")):>6}개, 메모리 {mb(int(box.info(n, "used_memory_dataset")))}')
show('주 노드 하나와 복제본 둘', ('P', 'R1', 'R2'))
cluster(box, ('N1', 'N2', 'N3'))
# 넣을 때는 클러스터를 아는 클라이언트(-c)로 보내요
sh('docker', 'exec', '-i', box.id, 'sh', '-c', 'redis-cli -c -p 7001 > /dev/null', text=rows)
check(sum(int(box.ask(n, 'DBSIZE')) for n in ('N1', 'N2', 'N3')) == N, '모두 들어갔어요')
show('주 노드 셋으로 나눈 클러스터', ('N1', 'N2', 'N3'))
print('# 누가 어느 번호를 맡았나'); print('$ redis-cli --cluster check 127.0.0.1:7001')
print('\n'.join(re.sub(r'^M: \w{8}(\w+) 127.0.0.1:700(\d)$', r'N\2', l) if l.startswith('M:') else l for l in box.run('redis-cli --cluster check 127.0.0.1:7001').split('\n') if l.startswith(('M:', '   slots', '[OK] All 16384'))))
print('# 이 노드가 보는 클러스터의 상태')
print('N1> CLUSTER INFO'); print('\n'.join(l.strip() for l in box.ask('N1', 'CLUSTER INFO').split('\n') if l.startswith(('cluster_state', 'cluster_slots_assigned', 'cluster_known_nodes', 'cluster_size'))))
