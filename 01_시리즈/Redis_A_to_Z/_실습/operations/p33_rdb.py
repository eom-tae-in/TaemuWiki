"""33장. RDB 백업 한 번을 끝까지: 찍고, 끝났는지 보고, 검사하고, 복사하고, 다른 서버에서 열어요."""
from ops import *

box = Box(); box.start('app', 7001, '--save', '', '--appendonly', 'no')
box.type('app', 'SET lab05:{A:B17}:rev 8', 'SET lab05:session:U1 on EX 60', 'SET lab05:hold:U2 on PX 3000')
print('# 찍기는 뒤에서 돌아요. 끝난 것과 성공한 것을 따로 확인해요')
box.type('app', 'BGSAVE'); until(lambda: box.info('app', 'rdb_bgsave_in_progress') == '0')
print('$ redis-cli INFO persistence | grep rdb_last_bgsave_status'); print('rdb_last_bgsave_status:' + box.info('app', 'rdb_last_bgsave_status'))
box.run('mkdir -p /data/other'); box.show('cp /data/app/dump.rdb /data/other/dump.rdb')
box.show("redis-check-rdb /data/other/dump.rdb | grep -o 'RDB looks OK.*'")
time.sleep(4)
print('# 4초 뒤, 따로 켠 서버에서 열어요')
box.start('other', 7002, '--save', '', '--appendonly', 'no')
box.type('other', 'GET lab05:{A:B17}:rev', 'TTL lab05:session:U1', 'GET lab05:hold:U2')
