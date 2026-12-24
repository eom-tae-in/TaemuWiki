"""39장. 쓰는 도중에 노드를 하나 더하고, 다시 빼요. 단계마다 무엇을 확인하나요?"""
from ops import *
import threading

ports = {}; box = Box(); names = ['N1', 'N2', 'N3']; cluster(box, names); N = 30_000
sh('docker', 'exec', '-i', box.id, 'sh', '-c', 'redis-cli -c -p 7001 > /dev/null', text=''.join(f'SET lab05:{{A:B{i}}}:rev 7\r\n' for i in range(N)))
def cli(line): return box.run(f'redis-cli --cluster {line}')
def look(title):
    ok = 'All 16384 slots covered' in cli('check 127.0.0.1:7001') and '[ERR]' not in cli('check 127.0.0.1:7001')
    size = {n: int(box.ask(n, 'DBSIZE')) for n in names if box.info(n, 'role') == 'master'}
    print(f'{title}: 슬롯 {"모두 맡음" if ok else "빠짐"}, 키 ' + ' + '.join(comma(v) for v in size.values()) + f' = {comma(sum(size.values()))}'); check(ok and sum(size.values()) == N + 1, title)
box.run("redis-cli -c -p 7001 SET 'lab05:{A:B17}:count' 0")
box.run("""cat > /tmp/w.sh <<'X'
n=0; while [ ! -f /tmp/stop ]; do echo "INCR lab05:{A:B17}:count"; n=$((n+1)); echo $n > /tmp/sent; done
X"""); writer = threading.Thread(target=lambda: box.run('sh /tmp/w.sh | redis-cli -c -p 7001 > /tmp/answers'), daemon=True); writer.start(); time.sleep(0.5)
look('처음')
box.start('N4', 7004, *box.servers['N1'][1]); print('$ redis-cli --cluster add-node 127.0.0.1:7004 127.0.0.1:7001'); cli('add-node 127.0.0.1:7004 127.0.0.1:7001'); names.append('N4')
for m in names: until(lambda: 'cluster_known_nodes:4' in box.ask(m, 'CLUSTER INFO') and 'cluster_state:ok' in box.ask(m, 'CLUSTER INFO'))
time.sleep(1); look('넣은 직후')
print('$ redis-cli --cluster rebalance 127.0.0.1:7001 --cluster-use-empty-masters'); t = time.monotonic(); cli('rebalance 127.0.0.1:7001 --cluster-use-empty-masters'); took = time.monotonic() - t; time.sleep(1); look(f'옮긴 뒤({took:.0f}초)')
me = box.ask('N4', 'CLUSTER MYID')
print('# 되돌리기: N4의 몫을 0으로 만들어 비운 다음 빼요'); print('$ redis-cli --cluster rebalance 127.0.0.1:7001 --cluster-weight (N4의 id)=0'); cli(f'rebalance 127.0.0.1:7001 --cluster-weight {me}=0'); time.sleep(1.5); look('비운 뒤'); print(f'   N4의 역할: {dict(master="주 노드", slave="복제본. 마지막 슬롯이 떠나면 저절로 바뀌어요")[box.info("N4", "role")]}')
print('$ redis-cli --cluster del-node 127.0.0.1:7001 (N4의 id)'); cli(f'del-node 127.0.0.1:7001 {me}'); names.remove('N4'); time.sleep(1.5); look('뺀 뒤')
box.run('touch /tmp/stop'); writer.join(); answers = box.run('cat /tmp/answers').split('\n'); good = [a for a in answers if a.isdigit()]; bad = [a for a in answers if a and not a.isdigit() and not a.startswith('->')]       # '->'는 옮겨 간 곳으로 따라갔다는 안내
kept = int(box.run("redis-cli -c -p 7001 GET 'lab05:{A:B17}:count'").split('\n')[-1])
print(f'그동안 쉬지 않고 더한 수: 답을 받은 것과 저장된 것의 차이 {kept - len(good)}, 오류 {", ".join(sorted(set(bad))) or "없음"}'); check(kept >= len(good), '잃지 않음')
