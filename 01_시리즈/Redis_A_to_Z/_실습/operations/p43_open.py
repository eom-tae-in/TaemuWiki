"""갓 켠 컨테이너에는 누가 들어올 수 있을까요? 같은 도커 망에 있는 다른 컨테이너에서 들어가 봐요."""
from ops import *
import uuid

net = 'rd43-' + uuid.uuid4().hex[:8]; sh('docker', 'network', 'create', net)
r = sh('docker', 'run', '-d', '--rm', '--network', net, '--network-alias', 'redis', IMAGE).split('\n')[-1]
atexit.register(lambda: (sh('docker', 'rm', '-f', r), sh('docker', 'network', 'rm', net))); until(lambda: sh('docker', 'exec', r, 'redis-cli', 'PING') == 'PONG')
def other(*args):
    print('다른 컨테이너> redis-cli -h redis ' + ' '.join(args)); print(sh('docker', 'run', '--rm', '--network', net, IMAGE, 'redis-cli', '-h', 'redis', *args))
other('CONFIG', 'GET', 'protected-mode'); other('ACL', 'LIST'); other('SET', 'lab05:x', '누구나')
