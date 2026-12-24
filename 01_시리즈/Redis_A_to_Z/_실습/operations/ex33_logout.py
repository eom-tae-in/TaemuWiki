"""연습문제 33. 백업한 뒤 로그아웃한 사람이 있어요. 백업을 되살리면 어떻게 되나요?"""
from ops import *

box = Box(); box.start('app', 7001, '--save', '', '--appendonly', 'no')
box.type('app', 'SET lab05:session:U1 on EX 1800', 'SET lab05:session:U2 on EX 1800', 'SET lab05:session:U3 on EX 2')
box.ask('app', 'SAVE'); box.run('mkdir -p /data/new && cp /data/app/dump.rdb /data/new/')
print('# 백업한 뒤 U1이 로그아웃했어요'); box.type('app', 'DEL lab05:session:U1'); time.sleep(3)
print('# 3초 뒤 새 서버에 백업을 되살려요'); box.start('new', 7002, '--save', '', '--appendonly', 'no')
box.type('new', 'EXISTS lab05:session:U1', 'EXISTS lab05:session:U2', 'EXISTS lab05:session:U3')
