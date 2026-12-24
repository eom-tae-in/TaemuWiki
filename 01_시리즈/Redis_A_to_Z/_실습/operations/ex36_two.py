"""연습문제 36. 주 노드 셋에 복제본이 하나씩 있어요. 주 노드 둘이 죽으면?"""
from ops import *

for together in (True, False):
    box = Box(); names = ('N1', 'N2', 'N3', 'R1', 'R2', 'R3'); cluster(box, names, 1)
    state = lambda: re.search(r'cluster_state:(\w+)', box.ask('N1', 'CLUSTER INFO'))[1]
    masters = lambda: sum(1 for l in box.ask('N1', 'CLUSTER NODES').split('\n') if 'master' in l and 'fail' not in l and '-' in l.split()[-1])
    box.signal('N2', 'KILL')
    if not together: until(lambda: masters() == 3 and state() == 'ok')
    box.signal('N3', 'KILL')
    if together: time.sleep(12)
    else: until(lambda: masters() == 3 and state() == 'ok')
    print(f'{"둘이 한꺼번에 죽음" if together else "하나가 이어받은 뒤 또 하나가 죽음"}: 슬롯을 맡은 산 주 노드 {masters()}개, cluster_state:{state()}')
    sh('docker', 'rm', '-f', box.id)
