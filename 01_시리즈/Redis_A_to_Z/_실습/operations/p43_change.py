"""권한이나 비밀값을 바꾸면, 이미 들어와 있는 연결은 어떻게 될까요?"""
from session import *

ports = free_ports(1); P = ports[0]; box = Box(ports)
box.start('R', P, '--save', '', '--appendonly', 'no', '--protected-mode', 'no'); box.ask('R', 'SET lab05:{A:B17}:status AVAILABLE')
def admin(shown, real=None): print(f'admin> {shown}'); print(box.ask('R', real or shown))
one, two = secret(), secret()
box.ask('R', f'ACL SETUSER region-a on >{one} ~lab05:{{A:* resetchannels -@all +get')
G = 'GET lab05:{A:B17}:status'

print('# 권한은 바로 바뀌어요')
old = Session(P, 'old', 'region-a', one); old.type(G)
admin('ACL SETUSER region-a -get +strlen'); old.type(G); box.ask('R', 'ACL SETUSER region-a +get')

print('# 비밀값은 바꿔도 들어와 있는 연결이 남아요')
admin('ACL SETUSER region-a >새값 <옛값', f'ACL SETUSER region-a >{two} <{one}')
Session(P, 'new', 'region-a', one); old.type(G)

print('# 사용자를 꺼도 마찬가지예요')
admin('ACL SETUSER region-a off'); Session(P, 'new', 'region-a', two); old.type(G)

print('# 연결까지 끊어야 끝나요')
admin('CLIENT KILL USER region-a'); old.type(G)

print('# 사용자를 지우면 연결도 함께 끊겨요')
box.ask('R', 'ACL SETUSER region-a on'); old = Session(P, 'old', 'region-a', two)
admin('ACL DELUSER region-a'); old.type(G)
