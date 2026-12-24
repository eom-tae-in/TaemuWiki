"""33장. 새 버전에서 찍은 파일을 옛 버전에서 열 수 있나요? 거꾸로는요?"""
from ops import *
import tempfile, os

with tempfile.TemporaryDirectory() as d:
    os.chmod(d, 0o777)
    new = Box(volume=d); old = Box(image='redis:7.2.11', volume=d)
    for name, a, b in (('8.2.13 → 7.2.11', new, old), ('7.2.11 → 8.2.13', old, new)):
        a.start('from', 7001, '--save', '', '--appendonly', 'no'); a.ask('from', 'SET lab05:x 1'); a.ask('from', 'SAVE')
        b.run('rm -rf /data/to; mkdir -p /data/to'); a.run('cp /data/from/dump.rdb /backup/f.rdb; chmod 666 /backup/f.rdb'); b.run('cp /backup/f.rdb /data/to/dump.rdb')
        b.start('to', 7002, '--save', '', '--appendonly', 'no', wait=False); time.sleep(0.8)
        why = b.run("grep -o \"Can't handle.*\" /data/to/log | head -1")
        print(f'{name}: ' + (f'열려요, 키 {b.ask("to", "DBSIZE")}개' if b.alive('to') else f'안 켜져요. {why}'))
        a.signal('from', 'KILL')
        if b.alive('to'): b.signal('to', 'KILL')
        a.run('rm -f /backup/f.rdb')
