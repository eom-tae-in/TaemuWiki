"""36장. 복제본 없는 세 노드에서 하나가 죽으면? 복제본을 하나씩 붙이면?"""
from ops import *

KEYS = ('lab05:{A:B17}:rev', 'lab05:{B:B17}:snap', 'lab05:{A:B1}:rev')         # 각각 N3, N1, N2가 맡아요
def ask(box, via, key): return box.run(f'timeout 2 redis-cli -c -p {box.servers[via][0]} GET "{key}" 2>&1').split('\n')[-1] or '(답 없음)'
for title, replicas, opts in (('복제본 없음, 기본 설정', 0, ()), ('복제본 없음, cluster-require-full-coverage no', 0, ('--cluster-require-full-coverage', 'no')), ('복제본 하나씩', 1, ())):
    box = Box(); names = ('N1', 'N2', 'N3', 'R1', 'R2', 'R3')[:3 * (1 + replicas)]; cluster(box, names, replicas, opts=opts)
    for k in KEYS: box.run(f'redis-cli -c -p 7001 SET "{k}" ok')
    time.sleep(0.3); t = time.monotonic(); box.signal('N3', 'KILL')
    state = lambda: re.search(r'cluster_state:(\w+)', box.ask('N1', 'CLUSTER INFO'))[1]
    until(lambda: 'fail' in ''.join(l for l in box.ask('N1', 'CLUSTER NODES').split('\n') if ':7003@' in l and 'fail?' not in l)); 
    if replicas: until(lambda: state() == 'ok' and 'ok' == ask(box, 'N1', KEYS[0])); took = f', 다시 되기까지 {time.monotonic() - t:.1f}초'
    else: time.sleep(1); took = ''
    print(f'{title}{took}')
    for k, n in zip(KEYS, ('죽은 N3의 키', '산 N1의 키', '산 N2의 키')): print(f'   {n}: {ask(box, "N1", k)}')
    sh('docker', 'rm', '-f', box.id)
