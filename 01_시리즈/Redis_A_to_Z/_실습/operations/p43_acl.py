"""A 지역의 읽기만 되는 사용자를 만들고, 되는 것 하나와 안 되는 것 둘을 확인해요. (F06)"""
from session import *

ports = free_ports(1); P = ports[0]; box = Box(ports)
box.start('R', P, '--save', '', '--appendonly', 'no', '--protected-mode', 'no')
for r in 'AB': box.ask('R', f'SET lab05:{{{r}:B17}}:status AVAILABLE')

key = secret()
print('admin> ACL SETUSER region-a on >******** ~lab05:{A:* resetchannels -@all +get')
print(box.ask('R', f'ACL SETUSER region-a on >{key} ~lab05:{{A:* resetchannels -@all +get'))
a = Session(P, 'region-a', 'region-a', key)
a.type('GET lab05:{A:B17}:status', 'SET lab05:{A:B17}:status HELD', 'GET lab05:{B:B17}:status')
print('admin> ACL LOG'); log = box.ask('R', 'ACL LOG').split('\n')
for i, w in enumerate(log):
    if w == 'reason': print(f'  까닭 {log[i + 1]:<8} 막힌 것 {log[i + 5]:<24} 사용자 {log[i + 7]}')
print('admin> ACL LIST'); print(re.sub(r'#\w{58}', '#', box.ask('R', 'ACL LIST')))
