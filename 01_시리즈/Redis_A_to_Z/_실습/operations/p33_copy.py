"""33장. 켜져 있는 Redis의 파일을 그냥 복사하면 되나요? 복사하는 사이에 다시 쓰기가 끝나면요?"""
from ops import *

box = Box(); box.start('aof', 7001, '--save', '', '--appendonly', 'yes', '--auto-aof-rewrite-percentage', '0')
box.run('seq 1 1000 | sed "s/.*/SET lab05:k:& v/" | redis-cli -p 7001 > /dev/null')
done = lambda: until(lambda: box.info('aof', 'aof_rewrite_in_progress', 'aof_rewrite_scheduled') == ['0', '0'])
D = '/data/aof/appendonlydir'
print('# 목록부터 복사했는데, 나머지를 복사하기 전에 다시 쓰기가 끝났어요')
box.run('mkdir -p /data/bad/appendonlydir /data/good/appendonlydir')
box.show(f'cp {D}/*.manifest /data/bad/appendonlydir/')
box.type('aof', 'BGREWRITEAOF'); done(); time.sleep(0.3)
box.show(f'cp {D}/*.rdb {D}/*.aof /data/bad/appendonlydir/'); box.show('ls /data/bad/appendonlydir')
box.start('bad', 7002, '--save', '', '--appendonly', 'yes', wait=False); time.sleep(0.7); check(not box.alive('bad'), '켜지면 안 돼요')
box.show("grep -o 'AOF file.*' /data/bad/log | cut -c1-90 | head -1")
print('# 다시 쓰기를 잠깐 멈추고, 끝났는지 확인하고, 폴더째 복사해요')
box.type('aof', 'CONFIG SET auto-aof-rewrite-percentage 0'); print('$ redis-cli INFO persistence | grep aof_rewrite_in_progress'); print('aof_rewrite_in_progress:' + box.info('aof', 'aof_rewrite_in_progress'))
box.show(f'cp -r {D} /data/good/')
box.type('aof', 'CONFIG SET auto-aof-rewrite-percentage 100')
box.start('good', 7003, '--save', '', '--appendonly', 'yes'); got = box.type('good', 'DBSIZE'); check(got.endswith('1000'), '1,000개')
