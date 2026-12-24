"""연습문제 43. +@read와 ~lab05:{A* 로 만든 사용자는 무엇까지 볼 수 있을까요?"""
from session import *

ports = free_ports(1); P = ports[0]; box = Box(ports)
box.start('R', P, '--save', '', '--appendonly', 'no', '--protected-mode', 'no')
for k in ('lab05:{A:B17}:status', 'lab05:{AB:B17}:status', 'lab05:{B:B17}:status', 'lab05:{B:member-0417}:rental'): box.ask('R', f'SET {k} x')
key = secret()
print('admin> ACL SETUSER region-a on >******** ~lab05:{A* -@all +@read'); box.ask('R', f'ACL SETUSER region-a on >{key} ~lab05:{{A* -@all +@read')
a = Session(P, 'region-a', 'region-a', key)
a.type('GET lab05:{B:B17}:status', 'GET lab05:{AB:B17}:status', 'KEYS *')
print('# 고친 뒤')
print('admin> ACL SETUSER region-a resetkeys ~lab05:{A:* -@all +get +mget +hget +hgetall'); box.ask('R', 'ACL SETUSER region-a resetkeys ~lab05:{A:* -@all +get +mget +hget +hgetall')
a.type('GET lab05:{A:B17}:status', 'GET lab05:{AB:B17}:status', 'KEYS *')
