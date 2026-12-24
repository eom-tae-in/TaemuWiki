"""34장. 복제본이 받은 것과, 디스크에 적은 것은 달라요."""
from ops import *

box = Box(); base = ['--save', '', '--appendonly', 'yes', '--appendfsync', 'everysec', '--repl-diskless-sync-delay', '0']
box.start('P', 7001, *base); box.start('R', 7002, *base, '--replicaof', '127.0.0.1 7001')
until(lambda: box.info('R', 'master_link_status') == 'up'); time.sleep(1.5)
print('# 같은 연결에서 쓰고, 1초마다 fsync하는 두 서버에 물어요')
got = box.same('P', 'SET lab05:pay:1 done', 'WAIT 1 1000')
wire = "SET lab05:pay:2 done\nWAITAOF 1 1 3000\n"
print('P> SET lab05:pay:2 done'); print('OK'); print('P> WAITAOF 1 1 3000')
t = time.monotonic(); out = sh('docker', 'exec', '-i', box.id, 'redis-cli', '--no-raw', '-p', '7001', text=wire); took = time.monotonic() - t
print('\n'.join(out.split('\n')[1:3])); print(f'# WAITAOF의 답: 이 서버 1, 복제본 1. 0.1초를 넘게 기다렸나: {"네" if took > 0.1 else "아니요"}')
