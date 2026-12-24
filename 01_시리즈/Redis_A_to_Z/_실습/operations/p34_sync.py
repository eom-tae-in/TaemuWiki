"""34장. 잠깐 끊겼다 이어진 복제본은 처음부터 다시 받나요? 놓친 양과 남겨 둔 양을 견줘요."""
from ops import *

box = Box(); one = ['--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0', '--repl-backlog-size', '1mb', '--repl-timeout', '60']
box.start('P', 7001, *one); box.start('R', 7002, *one, '--replicaof', '127.0.0.1 7001')
up = lambda: until(lambda: box.info('R', 'master_link_status') == 'up' and box.info('R', 'master_repl_offset') == box.info('P', 'master_repl_offset'))
up(); box.ask('P', 'CONFIG RESETSTAT')
def cut(kb):
    print(f'# 끊긴 사이에 {kb:,}KB를 써요. 남겨 두는 양은 1MB')
    box.ask('R', 'REPLICAOF 127.0.0.1 1')                          # 없는 주소를 보게 해서 끊어요
    box.run(f'redis-benchmark -p 7001 -q -n {kb // 10} -c 1 -d 10000 -t set > /dev/null')
    behind = int(box.info('P', 'master_repl_offset')) - int(box.info('R', 'slave_repl_offset') or 0)
    t = time.monotonic(); box.ask('R', 'REPLICAOF 127.0.0.1 7001'); up()
    full, ok, err = box.info('P', 'sync_full', 'sync_partial_ok', 'sync_partial_err')
    print(f'부분 동기화 {ok}번, 전체 동기화 {full}번')
box.ask('R', 'CONFIG RESETSTAT')
cut(500); cut(5000)
print('# 이 이력의 이름과 어디까지 왔는지. 두 서버가 같아요')
for n in 'PR':
    i, o = box.info(n, 'master_replid', 'master_repl_offset'); print(f'{n}: {i[:12]}… {o}')
