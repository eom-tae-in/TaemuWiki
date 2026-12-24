"""키마다 권한을 나눴어요. 백업 파일을 가진 사람에게도 통할까요?"""
from session import *

box = Box(); box.start('R', 6379, '--save', '', '--appendonly', 'no', '--hide-user-data-from-log', 'yes')
box.ask('R', f'ACL SETUSER region-a on >{secret()} ~lab05:{{A:* resetchannels -@all +get')
box.ask('R', 'SET lab05:{B:R7}:phone 010-0000-0417'); box.ask('R', 'SAVE')
print('admin> ACL LIST'); print(re.sub(r'#\w{58}', '#', box.ask('R', 'ACL LIST')))
print('# 파일을 글자로 열어 봐요'); box.show("grep -a -o '010-[0-9]*-[0-9]*' /data/R/dump.rdb")
print('# 그 파일로 다른 서버를 켜 봐요'); box.run('mkdir -p /data/other && cp /data/R/dump.rdb /data/other/')
box.start('other', 6380, '--save', '', '--appendonly', 'no')
box.type('other', 'ACL LIST', 'GET lab05:{B:R7}:phone')
print('# 느린 명령 기록에도 값이 남아요 (hide-user-data-from-log를 켰는데도)')
box.ask('R', 'CONFIG SET slowlog-log-slower-than 0'); box.ask('R', 'SET lab05:{B:R8}:phone 010-0000-0418'); box.ask('R', 'CONFIG SET slowlog-log-slower-than 10000')
print('R> SLOWLOG GET'); print('\n'.join('  ' + l for l in box.ask('R', 'SLOWLOG GET').split('\n') if 'phone' in l or '010-' in l))
