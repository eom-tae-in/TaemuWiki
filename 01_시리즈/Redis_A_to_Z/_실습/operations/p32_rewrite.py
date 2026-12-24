"""32장. AOF는 커지기만 하나요? 다시 쓰기 전과 후의 파일을 봐요."""
from ops import *

box = Box(); box.start('aof', 7001, '--save', '', '--appendonly', 'yes', '--auto-aof-rewrite-percentage', '0')
print('# 같은 키에 1을 십만 번 더해요')
box.run('yes "INCR lab05:n" | head -100000 | redis-cli -p 7001 > /dev/null')
box.type('aof', 'GET lab05:n')
box.show("cd /data/aof/appendonlydir && ls -l | awk 'NR>1{print $5, $9}'")
print('# 지금 상태만 남기도록 다시 써요')
box.type('aof', 'BGREWRITEAOF'); until(lambda: box.info('aof', 'aof_rewrite_in_progress') == '0' and box.info('aof', 'aof_rewrite_scheduled') == '0'); time.sleep(0.3)
box.show("cd /data/aof/appendonlydir && ls -l | awk 'NR>1{print $5, $9}'")
print('# 어떤 파일을 어떤 순서로 읽을지 적힌 목록')
box.show('cat /data/aof/appendonlydir/appendonly.aof.manifest')
