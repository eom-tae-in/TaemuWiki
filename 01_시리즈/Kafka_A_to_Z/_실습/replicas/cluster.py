#!/usr/bin/env python3
"""버려도 되는 Kafka 세 대를 내 컴퓨터에 켜고, 한 대씩 멈추거나 되살려요. 내가 켠 프로세스만 건드려요.

  python3 replicas/cluster.py up            세 대를 새 폴더에 켜기 (EXTRA='설정' 으로 더하기. %i는 그 노드의 번호로 바뀌어요)
  ROLES=split python3 replicas/cluster.py up    브로커 1~3번과 컨트롤러 101~103번을 따로 켜기
  python3 replicas/cluster.py kill 1        1번을 갑자기 죽이기 (kill -9)
  python3 replicas/cluster.py stop 1        1번을 차례대로 끄기
  python3 replicas/cluster.py boot 1        1번을 원래 데이터로 다시 켜기
  python3 replicas/cluster.py launch 1      1번을 켜기만 하고, 준비될 때까지 기다리지 않기
  python3 replicas/cluster.py wipe 3        꺼 둔 3번의 데이터를 비우고 새 디스크처럼 준비하기
  python3 replicas/cluster.py pause 2       2번을 얼리기 (resume 2로 풀기)
  python3 replicas/cluster.py use 1 폴더    꺼 둔 1번이 다음에 켜질 때 쓸 Kafka 배포본 바꾸기
  python3 replicas/cluster.py status        누가 켜져 있는지
  python3 replicas/cluster.py down          모두 끄고 데이터까지 지우기
"""
import base64, json, os, shutil, signal, socket, subprocess, sys, tempfile, time, uuid
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent
HOME = Path(os.environ.get('KAFKA_HOME') or LAB / '.runtime' / 'kafka_2.13-4.2.2')
NAME = os.environ.get('KF_NAME', 'three')
STATE = LAB / '.runtime' / f'{NAME}.json'
SPLIT, STATIC, ALONE = os.environ.get('ROLES') == 'split', bool(os.environ.get('STATIC')), bool(os.environ.get('ALONE'))
RACKS = os.environ.get('RACKS', '').split()      # RACKS='방A 방A 방B'처럼 브로커 1, 2, 3번이 놓인 곳
ENV = dict(os.environ, KAFKA_HEAP_OPTS='-Xms96m -Xmx384m', KAFKA_JVM_PERFORMANCE_OPTS='-XX:+UseSerialGC -XX:TieredStopAtLevel=1', LC_ALL=os.environ.get('LC_ALL', 'C.UTF-8'))

def new_id():
    while (x := base64.urlsafe_b64encode(uuid.uuid4().bytes).decode().rstrip('=')).startswith('-'): pass      # -로 시작하면 명령줄 도구가 옵션으로 읽어요
    return x
def load(): s = json.loads(STATE.read_text()); return s | {k: {int(i): v for i, v in s[k].items()} for k in ('at', 'door', 'pid', 'home')}
def save(s):
    STATE.write_text(json.dumps(s))
    (STATE.parent / f'{NAME}.env').write_text(f"BS={','.join(s['at'][i] for i in (1, 2, 3))}\nCTRL={','.join(s['door'].values())}\nRUN={s['root']}\nCID={s['cid']}\nPID={s['pid'][1]}\n")
def folder(s, i): return Path(s['root']) / f'node{i}'
def mine(s, i):
    """그 번호의 프로세스가 아직 살아 있고, 내가 켠 것이 맞는지"""
    conf = f"{folder(s, i)}/node.properties"
    for _ in range(3):                              # 셸이 java로 바뀌는 찰나에는 이름이 비어 보여서 다시 봐요
        try: args = Path(f"/proc/{s['pid'][i]}/cmdline").read_text() if Path('/proc').exists() else \
            subprocess.run(['ps', '-o', 'args=', '-p', str(s['pid'][i])], capture_output=True, text=True).stdout
        except OSError: return False
        if conf in args: return True
        time.sleep(0.1)
    return False
def launch(s, i):
    d = folder(s, i)
    with (d / 'server.log').open('ab') as out:
        p = subprocess.Popen([Path(s['home'][i]) / 'bin/kafka-server-start.sh', d / 'node.properties'], stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, start_new_session=True, env=dict(ENV, LOG_DIR=str(d / 'log'), KAFKA_OPTS=f'-Djava.io.tmpdir={d}'))
    s['pid'][i] = p.pid; save(s)
def wait_port(s, i):
    host, port = (s['at'].get(i) or s['door'][i]).split(':'); until = time.monotonic() + 60
    while time.monotonic() < until:
        try: socket.create_connection((host, int(port)), 0.3).close(); return
        except OSError: time.sleep(0.2)
        if not mine(s, i): break
    raise SystemExit(f'{i}번이 켜지지 않았어요. {folder(s, i)}/server.log 를 봐요')
def format_disk(s, i, how):
    d = folder(s, i)
    return subprocess.Popen([Path(s['home'][i]) / 'bin/kafka-storage.sh', 'format', *how, '-t', s['cid'], '-c', d / 'node.properties'],
                            stdout=subprocess.DEVNULL, stderr=(d / 'format.log').open('w'), env=dict(ENV, LOG_DIR=str(d / 'log')))

def up():
    if STATE.exists() and any(mine(load(), i) for i in load()['pid']): return print('이미 켜져 있어요')
    brokers, voters = [1, 2, 3], [101, 102, 103] if SPLIT else [1, 2, 3]
    socks = [socket.socket() for _ in range(6)]
    for k in socks: k.bind(('127.0.0.1', 0))
    free = [f'127.0.0.1:{k.getsockname()[1]}' for k in socks]
    for k in socks: k.close()
    at, door = dict(zip(brokers, free)), dict(zip(voters, free[3:])); nodes = sorted({*brokers, *voters})
    s = dict(root=tempfile.mkdtemp(prefix='kf-three.'), at=at, door=door, cid=new_id(), pid=dict.fromkeys(nodes, 0), home=dict.fromkeys(nodes, str(HOME)))
    quorum = 'controller.quorum.voters=' + ','.join(f'{i}@{door[i]}' for i in voters) if STATIC else 'controller.quorum.bootstrap.servers=' + ','.join(door.values())
    first = ','.join(f'{i}@{door[i]}:{new_id()}' for i in voters); jobs = []
    for i in nodes:
        d = folder(s, i); d.mkdir()
        roles = ','.join(['broker'] * (i in at) + ['controller'] * (i in door))
        listeners = ','.join(f'{name}://{doors[i]}' for name, doors in (('PLAINTEXT', at), ('CONTROLLER', door)) if i in doors)
        # #region config
        text = f"""process.roles={roles}
node.id={i}
{quorum}
listeners={listeners}
{f'advertised.listeners=PLAINTEXT://{at[i]}' if i in at else ''}
controller.listener.names=CONTROLLER
{'inter.broker.listener.name=PLAINTEXT' if i in at else ''}
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
log.dirs={d}/data
auto.create.topics.enable=false
group.initial.rebalance.delay.ms=0
offsets.topic.replication.factor=3
offsets.topic.num.partitions=3
transaction.state.log.replication.factor=3
transaction.state.log.min.isr=2
transaction.state.log.num.partitions=3
share.coordinator.state.topic.replication.factor=3
share.coordinator.state.topic.min.isr=2
{f'broker.rack={RACKS[i - 1]}' if RACKS and i in at else ''}
{os.environ.get('EXTRA', '').replace('%i', str(i))}
"""
        # #endregion
        (d / 'node.properties').write_text('\n'.join(x for x in text.splitlines() if x) + '\n', encoding='utf-8')
        how = [] if STATIC else ['--standalone'] if ALONE else ['--initial-controllers', first] if i in door else ['--no-initial-controllers']
        jobs.append(format_disk(s, i, how))
    if any(j.wait(60) for j in jobs): raise SystemExit(f"저장소를 준비하지 못했어요. {s['root']}/node*/format.log 를 봐요")
    for i in nodes: launch(s, i)
    for i in nodes: wait_port(s, i)
    print(f"켜짐: {','.join(at.values())}  클러스터 {s['cid']}")

def end(s, i, how):
    if not mine(s, i): return
    pid = s['pid'][i]
    if how == 'stop': os.kill(pid, signal.SIGCONT)
    os.kill(pid, signal.SIGKILL if how == 'kill' else signal.SIGTERM)
    until = time.monotonic() + 60
    while mine(s, i):
        if time.monotonic() > until: os.kill(pid, signal.SIGKILL)
        time.sleep(0.05)

def main():
    what, *which = sys.argv[1:] or ['status']
    if what == 'up': return up()
    if not STATE.exists(): return print('켜진 실습 브로커가 없어요')
    s = load()
    if what == 'use':
        i, home = int(which[0]), Path(which[1]).resolve()
        if mine(s, i) or not (home / 'bin/kafka-server-start.sh').exists(): raise SystemExit('켜져 있거나, 그 폴더에 Kafka가 없어요')
        s['home'][i] = str(home); save(s); return
    which = [int(x) for x in which]
    if what in ('kill', 'stop'): [end(s, i, what) for i in which]
    elif what == 'boot': [launch(s, i) for i in which if not mine(s, i)]; [wait_port(s, i) for i in which]
    elif what == 'launch': [launch(s, i) for i in which if not mine(s, i)]
    elif what in ('pause', 'resume'): [os.kill(s['pid'][i], signal.SIGSTOP if what == 'pause' else signal.SIGCONT) for i in which if mine(s, i)]
    elif what == 'wipe':
        for i in which:
            if mine(s, i) or i in s['door']: raise SystemExit('켜져 있거나 컨트롤러를 겸하는 노드는 비우지 않아요')
            shutil.rmtree(folder(s, i) / 'data')
            if format_disk(s, i, ['--no-initial-controllers']).wait(60): raise SystemExit('저장소를 준비하지 못했어요')
    elif what == 'down':
        for i in s['pid']: end(s, i, 'kill')
        if Path(s['root']).name.startswith('kf-three.'): shutil.rmtree(s['root'], ignore_errors=True)
        STATE.unlink(); (STATE.parent / f'{NAME}.env').unlink(missing_ok=True); return print('끄고 지웠어요')
    elif what != 'status': raise SystemExit(__doc__)
    print('  '.join(f"{i}번 {'켜짐' if mine(s, i) else '꺼짐'}" for i in s['pid']))

if __name__ == '__main__': main()
