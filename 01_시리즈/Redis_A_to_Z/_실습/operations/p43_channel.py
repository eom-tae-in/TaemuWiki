"""키를 막아도 채널로 새어 나가요. 채널에도 범위를 정해요."""
from session import *

ports = free_ports(1); P = ports[0]; box = Box(ports)
box.start('R', P, '--save', '', '--appendonly', 'no', '--protected-mode', 'no')
def admin(shown, real=None): print(f'admin> {shown}'); print(box.ask('R', real or shown))
key = secret()
admin('ACL SETUSER region-a on >******** ~lab05:{A:* &* -@all +get +subscribe +psubscribe', f'ACL SETUSER region-a on >{key} ~lab05:{{A:* &* -@all +get +subscribe +psubscribe')
a = Session(P, 'region-a', 'region-a', key); a.type('GET lab05:{B:B17}:status', 'SUBSCRIBE lab05:{B:events}')
admin('PUBLISH lab05:{B:events} "B17 HELD member-0417"'); print('region-a 에 온 것: ' + str(a.wire.read()[2]))

print('# 채널에도 범위를 정해요')
admin('ACL SETUSER region-a resetchannels &lab05:{A:*')
print('region-a 의 구독 연결: ' + ('끊겼어요' if a.type('PING').startswith('(연결') else '남아 있어요'))
b = Session(P, 'region-a', 'region-a', key); b.type('SUBSCRIBE lab05:{B:events}', 'PSUBSCRIBE lab05:*', 'SUBSCRIBE lab05:{A:events}')
