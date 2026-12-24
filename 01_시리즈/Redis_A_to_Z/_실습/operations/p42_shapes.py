"""Redis가 "안 된다"는 여섯 가지예요. 답이 오는 것과 오지 않는 것을 나눠 봐요."""
from ops import *

ports = free_ports(1); P = ports[0]
box = Box(ports)
box.start('R', P, '--save', '', '--appendonly', 'no', '--protected-mode', 'no', '--enable-debug-command', 'yes', '--busy-reply-threshold', '100')
box.ask('R', 'SET lab05:x 12')

def width(s): return sum(2 if ord(c) > 0x1100 else 1 for c in s)
def ask(what):
    """컨테이너 안에서 물어요. 1초 안에 답이 없으면 그만둬요."""
    t = time.monotonic(); v = box.run(f'timeout 1 redis-cli -p {P} GET lab05:x; [ $? = 124 ] && echo 답이 없어서 1초 만에 그만둠').replace(f'Could not connect to Redis at 127.0.0.1:{P}: ', '')
    late = time.monotonic() - t > 0.9; check(v != '', what)
    print(f"{what}{' ' * (26 - width(what))}{'1초 뒤' if late else '곧바로'}   {v.splitlines()[0]}")

ask('평소')
box.ask('R', 'CONFIG SET maxclients 5'); held = [Wire(P) for _ in range(5)]; [w.ask('PING') for w in held]
ask('연결 자리가 꽉 참'); [w.close() for w in held]
until(lambda: box.ask('R', 'CONFIG SET maxclients 100') == 'OK')

sh('docker', 'exec', '-d', box.id, 'redis-cli', '-p', str(P), 'EVAL', 'while true do end', '0'); time.sleep(0.6)
ask('끝나지 않는 스크립트'); box.ask('R', 'SCRIPT KILL')
box.signal('R', 'STOP'); ask('얼어 있음'); box.signal('R', 'CONT'); time.sleep(0.2)

box.ask('R', 'DEBUG POPULATE 5000000 lab05:fill 100'); box.ask('R', 'SAVE')
box.signal('R', 'KILL'); until(lambda: not box.alive('R')); ask('꺼짐')
box.again('R', wait=False); until(lambda: 'LOADING' in box.ask('R', 'PING')); ask('켜지며 파일을 읽는 중')
until(lambda: box.ask('R', 'PING') == 'PONG'); ask('다 읽은 뒤')
