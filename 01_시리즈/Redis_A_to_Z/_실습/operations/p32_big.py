"""32장. 자료가 크면 사진 찍기와 다시 켜기에 무엇이 드나요? 키 100만 개, 값 100바이트."""
from ops import *
import random, threading

box = Box(); N = 1_000_000
box.start('big', 7001, '--save', '', '--appendonly', 'no')
rows = ''.join(f'SET lab05:k:{i:012d} {random.randbytes(50).hex()}\r\n' for i in range(N))
sh('docker', 'exec', '-i', box.id, 'redis-cli', '-p', '7001', '--pipe', text=rows); check(box.ask('big', 'DBSIZE') == str(N), '넣은 수')
used = int(box.info('big', 'used_memory')); print(f'키 {comma(N)}개, 메모리 {mb(used)}')
def shot(title, busy):
    stop = threading.Event()
    def write():
        while not stop.is_set(): box.run(f'redis-benchmark -p 7001 -q -n 200000 -P 50 -r {N} SET lab05:k:__rand_int__ {random.randbytes(50).hex()} > /dev/null')
    t = threading.Thread(target=write)
    if busy: t.start(); time.sleep(0.3)
    s = time.monotonic(); box.ask('big', 'BGSAVE'); until(lambda: box.info('big', 'rdb_bgsave_in_progress') == '0', 60, 0.1); took = time.monotonic() - s
    fork, cow = box.info('big', 'latest_fork_usec', 'rdb_last_cow_size'); stop.set()
    if busy: t.join()
    print(f'{title} 갈라지느라 멈춘 시간 {int(fork) / 1000:.1f}ms, 사진 {took:.1f}초, 그동안 더 쓴 메모리 {mb(cow)}')
shot('쓰기가 없을 때:  ', False); shot('쓰기가 몰릴 때:  ', True)
size = lambda f: box.run(f'du -cb {f} | tail -1 | cut -f1')
def load(name):
    s = time.monotonic(); box.again(name); up = time.monotonic() - s
    return f'{up:.1f}초'
rdb = size('/data/big/dump.rdb'); box.signal('big', 'KILL')
print(f'RDB          파일 {mb(rdb)}, 다시 켜서 답하기까지 {load("big")}')
box.signal('big', 'KILL')
box.run('mkdir -p /data/cmd && cp /data/big/dump.rdb /data/cmd/')
box.start('cmd', 7002, '--save', '', '--appendonly', 'no', '--aof-use-rdb-preamble', 'no')
box.ask('cmd', 'CONFIG SET appendonly yes'); until(lambda: box.info('cmd', 'aof_rewrite_in_progress', 'aof_rewrite_scheduled') == ['0', '0'], 90, 0.2); time.sleep(0.5)
aof = size('/data/cmd/appendonlydir'); box.signal('cmd', 'KILL'); p, o, k = box.servers['cmd']; box.servers['cmd'] = (p, ('--save', '', '--appendonly', 'yes'), k)
print(f'명령으로 적은 AOF  파일 {mb(aof)}, 다시 켜서 답하기까지 {load("cmd")}')
check(box.ask('cmd', 'DBSIZE') == str(N), '키 수')
# 같은 키 1,000개를 200만 번 덮어쓴 AOF. 다시 쓰기를 꺼 두면 자료는 작아도 다시 할 일이 많아요
box.signal('cmd', 'KILL'); box.start('long', 7003, '--save', '', '--appendonly', 'yes', '--appendfsync', 'no', '--auto-aof-rewrite-percentage', '0')
box.run(f'redis-benchmark -p 7003 -q -n 2000000 -P 100 -r 1000 SET lab05:k:__rand_int__ {random.randbytes(50).hex()} > /dev/null'); time.sleep(0.5)
aof = size('/data/long/appendonlydir'); keys = box.ask('long', 'DBSIZE'); box.signal('long', 'KILL')
print(f'키 {comma(keys)}개를 200만 번 덮어쓴 AOF  파일 {mb(aof)}, 다시 켜서 답하기까지 {load("long")}')
