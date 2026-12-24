"""32장. 쓰기의 답을 받은 뒤, 디스크에 확정될 때까지 얼마나 걸리나요? 전원이 나가면 이만큼이 위험해요."""
import random
from ops import *

port, = free_ports(1); box = Box([port])
for policy in ('always', 'everysec', 'no'):
    box.start(policy, port, '--save', '', '--appendonly', 'yes', '--appendfsync', policy, '--protected-mode', 'no')
    wire = Wire(port); waits = []; sure = 0
    for i in range(20):
        wire.ask('SET', 'lab05:x', i); t = time.monotonic()
        local, _ = wire.ask('WAITAOF', 1, 0, 1500 if policy != 'no' else 200)       # 이 서버의 디스크에 확정될 때까지
        waits.append((time.monotonic() - t) * 1000); sure += local
        time.sleep(random.uniform(0.05, 1.05))
    waits.sort()
    if policy == 'no': print(f'appendfsync {policy:<9} 0.2초 안에 확정된 것 {sure}개 (운영체제가 알아서 내려써요)')
    else: print(f'appendfsync {policy:<9} 확정까지 가운데값 {waits[10]:6.1f}ms, 가장 긴 것 {waits[-1]:6.1f}ms')
    wire.close(); box.signal(policy, 'KILL')
