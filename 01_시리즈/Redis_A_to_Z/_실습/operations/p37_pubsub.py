"""37장. 노드마다 구독자를 하나씩 두고, 한 노드에서 방송해요. 누가 받나요?"""
from ops import *

box = Box(); names = ('N1', 'N2', 'N3'); cluster(box, names, opts=('--notify-keyspace-events', 'Ex'))
def listen(cmd): 
    for i, n in enumerate(names): sh('docker', 'exec', '-d', box.id, 'sh', '-c', f"redis-cli -p {7001 + i} {cmd} > /tmp/heard{n} 2>&1")
    time.sleep(0.4)
def heard(word):
    time.sleep(0.5); got = [n for n in names if word in box.run(f'cat /tmp/heard{n}')]; box.run('pkill -f SUBSCRIBE'); time.sleep(0.2); return ', '.join(got) or '아무도'
listen("SUBSCRIBE lab05:notice"); print('# 세 노드에서 저마다 구독하고, N1에서 방송해요'); box.type('N1', 'PUBLISH lab05:notice hello'); print('받은 구독자: ' + heard('hello'))
print('# 샤드 Pub/Sub은 채널도 슬롯이 있어요'); box.type('N1', 'CLUSTER KEYSLOT lab05:notice'); listen("SSUBSCRIBE lab05:notice")
owner = [n for n in names if 'MOVED' not in box.run(f'cat /tmp/heard{n}')][0]; other = [n for n in names if n != owner][0]
box.type(owner, 'SPUBLISH lab05:notice hello'); print('받은 구독자: ' + heard('hello')); print(f'# 맡지 않은 노드에서는'); box.type(other, 'SPUBLISH lab05:notice hello')
print('# 만료 알림은 그 키를 가진 노드만 해요. B17의 임시 키는 N3에 있어요'); listen("SUBSCRIBE __keyevent@0__:expired"); box.type('N3', 'SET lab05:{A:B17}:hold U1 PX 300'); time.sleep(0.6); print('받은 구독자: ' + heard(':hold'))
