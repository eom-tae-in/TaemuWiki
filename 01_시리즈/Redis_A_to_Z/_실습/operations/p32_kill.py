"""32장. 1씩 더하는 도중에 프로세스를 갑자기 죽여요. 답을 받은 것 가운데 몇 개가 남나요?"""
from ops import *
import threading

port, = free_ports(1); box = Box([port])
print(f'{"설정":<22}{"답을 받은 마지막 수":>12}{"다시 켜니":>12}{"사라진 수":>10}')
for i, (name, opts) in enumerate([
        ('저장 안 함', ['--save', '', '--appendonly', 'no']),
        ('RDB, 중간에 한 번', ['--save', '', '--appendonly', 'no']),
        ('AOF, 1초마다 fsync', ['--save', '', '--appendonly', 'yes', '--appendfsync', 'everysec']),
        ('AOF, 매번 fsync', ['--save', '', '--appendonly', 'yes', '--appendfsync', 'always'])]):
    box.start(f's{i}', port, *opts, '--protected-mode', 'no')
    wire = Wire(port); last = 0
    def kill(): time.sleep(1.5); box.signal(f's{i}', 'KILL')
    if name.startswith('RDB'): threading.Timer(0.7, lambda: box.ask(f's{i}', 'BGSAVE')).start()
    t = threading.Thread(target=kill); t.start()
    try:
        while True: last = wire.ask('INCR', 'lab05:n')
    except (ConnectionError, OSError): pass
    t.join(); box.again(f's{i}'); back = int(box.ask(f's{i}', 'GET lab05:n') or 0)
    wide = sum(2 if ord(c) > 0x1100 else 1 for c in name)
    print(name + ' ' * (24 - wide) + f'{comma(last):>17}{comma(back):>17}{comma(max(0, last - back)):>14}')
    if name.startswith('AOF'): check(back >= last, name)
    box.signal(f's{i}', 'KILL')
