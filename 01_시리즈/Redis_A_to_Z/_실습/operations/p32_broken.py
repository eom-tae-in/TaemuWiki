"""32장. AOF의 끝이 잘렸을 때와 가운데가 깨졌을 때는 달라요."""
from ops import *

box = Box(); box.start('aof', 7001, '--save', '', '--appendonly', 'yes', '--appendfsync', 'always')
for k, v in (('a', 1), ('b', 2), ('c', 3)): box.ask('aof', f'SET {k} {v}')
box.signal('aof', 'KILL'); f = '/data/aof/appendonlydir/appendonly.aof.1.incr.aof'; box.run(f'cp {f} /tmp/whole')
print('# 마지막 명령을 쓰는 도중에 전원이 나간 것처럼, 끝의 5바이트를 잘라요')
box.show(f'truncate -s -5 {f}'); box.again('aof')
box.show("grep -o 'Truncating the AOF.*\\|AOF loaded anyway.*' /data/aof/log | head -2")
box.type('aof', 'MGET a b c')
box.signal('aof', 'KILL'); box.run(f'cp /tmp/whole {f}')
print('# 이번에는 가운데의 바이트를 바꿔요')
box.show(f"printf 'XX' | dd of={f} bs=1 seek=50 conv=notrunc 2>/dev/null"); box.run(': > /data/aof/log'); box.again('aof', wait=False); time.sleep(1)
check(not box.alive('aof'), '켜지면 안 돼요')
box.show("grep -o 'Bad file format.*' /data/aof/log | cut -c1-86 | head -1")
print('# 고치기 전에 복사부터. 고치면 깨진 자리 뒤는 모두 버려요')
box.run('cp -r /data/aof/appendonlydir /tmp/keep')
box.show("cd /data/aof/appendonlydir && yes | redis-check-aof --fix appendonly.aof.manifest | grep -o 'ok_up_to.*\\|Successfully truncated.*' | tail -2")
box.again('aof'); box.type('aof', 'MGET a b c')
