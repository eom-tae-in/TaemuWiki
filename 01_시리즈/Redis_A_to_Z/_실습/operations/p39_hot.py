"""39장. 조회의 절반이 대여소 하나에 몰려요. 노드를 셋에서 다섯으로 늘리면 나아지나요?"""
from ops import *
import random

N = 10_000; HOT = 'lab05:{A:S1}:bikes'; box = Box(); names = ['N1', 'N2', 'N3']; cluster(box, names, opts=('--cluster-slot-stats-enabled', 'yes'))
def pipe(rows): sh('docker', 'exec', '-i', box.id, 'sh', '-c', 'redis-cli -c -p 7001 > /dev/null', text=rows)
pipe(''.join(f'SET lab05:{{A:S{i}}}:bikes {i % 20}\r\n' for i in range(N)))
def share(title):
    for n in names: box.ask(n, 'CONFIG RESETSTAT')
    r = random.Random(39); pipe(''.join(f'GET {HOT if r.random() < 0.5 else f"lab05:{{A:S{r.randrange(N)}}}:bikes"}\r\n' for _ in range(20_000)))
    calls = [int(re.search(r'cmdstat_get:calls=(\d+)', box.ask(n, 'INFO commandstats') + 'cmdstat_get:calls=0')[1]) for n in names]
    print(title); print('   키:   ' + '  '.join(f'{n} {int(box.ask(n, "DBSIZE")) / N:4.0%}' for n in names)); print('   조회: ' + '  '.join(f'{n} {c / sum(calls):4.0%}' for n, c in zip(names, calls)))
    return max(calls) / sum(calls)
a = share('노드 셋')
opts = box.servers['N1'][1]
for i, n in enumerate(('N4', 'N5')):
    box.start(n, 7004 + i, *opts); box.run(f'redis-cli --cluster add-node 127.0.0.1:{7004 + i} 127.0.0.1:7001'); names.append(n)
    for m in names: until(lambda: f'cluster_known_nodes:{len(names)}' in box.ask(m, 'CLUSTER INFO') and 'cluster_state:ok' in box.ask(m, 'CLUSTER INFO'))
time.sleep(1); out = box.run('redis-cli --cluster rebalance 127.0.0.1:7001 --cluster-use-empty-masters'); time.sleep(1.5)
check('All 16384 slots covered' in box.run('redis-cli --cluster check 127.0.0.1:7001'), out[-500:])
b = share('노드 다섯, 슬롯을 고르게 다시 나눔'); check(b > 0.5, '여전히 한 노드가 절반을 넘어요')
hot = next(n for n in names if 'MOVED' not in box.ask(n, f'GET {HOT}'))
print('# 바쁜 노드에서 어느 슬롯이 CPU를 많이 썼나'); box.type(hot, f'CLUSTER KEYSLOT {HOT}')
print(f'{hot}> CLUSTER SLOT-STATS ORDERBY CPU-USEC LIMIT 2')
got = box.ask(hot, 'CLUSTER SLOT-STATS ORDERBY CPU-USEC LIMIT 2').split('\n')
for i, v in enumerate(got):
    if v == 'key-count': print(f'슬롯 {got[i - 1]}: 키 {got[i + 1]}개, CPU {comma(got[i + 3])}마이크로초')
