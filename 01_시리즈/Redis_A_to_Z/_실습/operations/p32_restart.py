"""32장. 같은 순서로 v1, v2를 넣고 다시 켜면 무엇이 남나요? RDB와 AOF를 따로 봐요."""
from ops import *

box = Box()
box.start('rdb', 7001, '--save', '', '--appendonly', 'no')                               # 자동 저장도 끔
box.start('aof', 7002, '--save', '', '--appendonly', 'yes', '--appendfsync', 'always')
print('# RDB만: v1을 넣고 사진을 찍은 뒤 v2를 넣어요')
box.type('rdb', 'SET lab05:recover v1', 'SAVE', 'SET lab05:recover v2')
box.quit('rdb', 'SHUTDOWN NOSAVE'); box.again('rdb')
print('# 같은 폴더로 다시 켜요')
got = box.type('rdb', 'GET lab05:recover'); check(got == '"v1"', 'RDB는 v1')
print('# AOF만: 똑같이 v1, v2를 넣어요. SAVE는 없어요')
box.type('aof', 'SET lab05:recover v1', 'SET lab05:recover v2')
box.quit('aof'); box.again('aof')
print('# 같은 폴더로 다시 켜요')
got = box.type('aof', 'GET lab05:recover'); check(got == '"v2"', 'AOF는 v2')
print('# 폴더에 있는 것')
box.show('cd /data && find rdb aof -type f ! -name log ! -name pid | sort')
print('# AOF 파일에는 친 명령이 글자 그대로 있어요')
box.show("tail -c 60 /data/aof/appendonlydir/*.incr.aof | tr -d '\\r' | paste -sd' '")
print('# 두 서버의 실제 저장 설정')
for n in ('rdb', 'aof'):
    got = box.ask(n, 'CONFIG GET save appendonly appendfsync').split('\n'); print(f'{n}: ' + ', '.join(f'{k} {v or "(없음)"}' for k, v in sorted(zip(got[::2], got[1::2] + ['']))))
