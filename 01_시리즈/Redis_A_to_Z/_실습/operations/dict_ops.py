"""명령어 사전 가운데 서버를 끄거나 여러 대가 필요한 명령. python3 operations/dict_ops.py save|cluster|sentinel|errors"""
import sys
from ops import *

def save():
    box = Box(); box.start('P', 7001, '--save', '', '--appendonly', 'yes'); box.start('R', 7002, '--save', '', '--appendonly', 'yes', '--repl-diskless-sync-delay', '0')
    print('# 파일로 남기기')
    box.ask('P', 'SET lab05:{A:B17}:rev 7')
    box.type('P', 'BGSAVE'); until(lambda: box.info('P', 'rdb_bgsave_in_progress') == '0')
    box.type('P', 'BGREWRITEAOF'); until(lambda: box.info('P', 'aof_rewrite_in_progress') == '0')
    box.type('P', 'SAVE', 'LASTSAVE')
    print('# 복제')
    box.type('R', 'REPLICAOF 127.0.0.1 7001'); until(lambda: box.info('R', 'master_link_status') == 'up')
    box.type('R', 'SET lab05:{A:B17}:rev 8'); box.type('P', 'ROLE', 'WAIT 1 1000', 'WAIT 2 100', 'WAITAOF 1 1 2000', 'FAILOVER TO 127.0.0.1 7002 TIMEOUT 5000')
    until(lambda: box.info('R', 'role') == 'master' and box.info('P', 'role') == 'slave'); box.type('R', 'REPLICAOF NO ONE')
    box.quit('R', 'SHUTDOWN NOSAVE')

def cluster_():
    box = Box(); cluster(box, ('N1', 'N2', 'N3', 'R1', 'R2', 'R3'), replicas=1); cut = lambda s: re.sub(r'\b([0-9a-f]{8})[0-9a-f]{32}\b', r'\1…', s)
    first = lambda n, line, k: print(f'{n}> {line}\n' + '\n'.join(cut(box.ask(n, line)).split('\n')[:k]))
    box.type('N1', 'CLUSTER KEYSLOT lab05:{A:B17}:rev'); print('N3> SET lab05:{A:B17}:rev 7\n' + box.ask('N3', 'SET lab05:{A:B17}:rev 7'))
    box.type('N1', 'GET lab05:{A:B17}:rev', 'MGET lab05:{A:B17}:rev lab05:{A:B18}:rev'); box.type('N3', 'CLUSTER COUNTKEYSINSLOT 15526', 'CLUSTER GETKEYSINSLOT 15526 10', 'CLUSTER SLOT-STATS SLOTSRANGE 15526 15526')
    first('N1', 'CLUSTER INFO', 3); first('N1', 'CLUSTER MYID', 1); first('N1', 'CLUSTER SHARDS', 8); box.same('N1', 'ASKING')
    n3 = next(n for n in ('R1', 'R2', 'R3') if box.info(n, 'master_port') == '7003')
    box.same(n3, 'GET lab05:{A:B17}:rev', 'READONLY', 'GET lab05:{A:B17}:rev'); box.type(n3, 'CLUSTER FAILOVER'); until(lambda: box.info(n3, 'role') == 'master')
    ids = {n: box.ask(n, 'CLUSTER MYID') for n in ('N1', n3)}
    print(f'{n3}> CLUSTER SETSLOT 15526 MIGRATING (N1의 id)\n' + box.ask(n3, f'CLUSTER SETSLOT 15526 MIGRATING {ids["N1"]}')); box.type(n3, 'GET lab05:{A:B17}:none', 'MIGRATE 127.0.0.1 7001 lab05:{A:B17}:none 0 1000', 'CLUSTER SETSLOT 15526 STABLE')

def sentinel():
    box = Box(); box.start('P', 7001, '--save', ''); box.start('R', 7002, '--save', '', '--replicaof', '127.0.0.1 7001', '--repl-diskless-sync-delay', '0'); until(lambda: box.info('R', 'master_link_status') == 'up')
    for i in (1, 2, 3):
        box.run(f"mkdir -p /data/S{i}; printf 'port 701{i}\\nsentinel monitor lab05 127.0.0.1 7001 2\\nsentinel down-after-milliseconds lab05 1000\\n' > /data/S{i}/s.conf"); sh('docker', 'exec', '-d', box.id, 'redis-sentinel', f'/data/S{i}/s.conf'); box.servers[f'S{i}'] = (7010 + i, (), 'redis-sentinel')
    until(lambda: 'sentinels=3' in box.ask('S1', 'INFO sentinel') and 'slaves=1' in box.ask('S1', 'INFO sentinel'))
    box.type('S1', 'SENTINEL GET-MASTER-ADDR-BY-NAME lab05', 'SENTINEL CKQUORUM lab05', 'SENTINEL GET-MASTER-ADDR-BY-NAME none')
    rows = box.ask('S1', 'SENTINEL REPLICAS lab05').split('\n'); print('S1> SENTINEL REPLICAS lab05'); print('   ' + ', '.join(f'{a}={b}' for a, b in zip(rows[::2], rows[1::2]) if a in ('port', 'flags', 'master-link-status')))
    until(lambda: box.ask('S1', 'SENTINEL FAILOVER lab05') == 'OK'); print('S1> SENTINEL FAILOVER lab05\nOK')
    until(lambda: '7002' in box.ask('S1', 'SENTINEL GET-MASTER-ADDR-BY-NAME lab05')); box.type('S1', 'SENTINEL GET-MASTER-ADDR-BY-NAME lab05')

def errors():
    box = Box(); box.start('R', 6379, '--save', '3600 1', '--appendonly', 'no'); q = lambda *l: box.type('R', *l, prompt='')
    box.ask('R', 'RPUSH lab05:{A}:jobs j1')
    q('GET lab05:{A}:jobs', 'XREADGROUP GROUP rewards w1 STREAMS lab05:{A}:events >', 'XGROUP CREATE lab05:{A}:events rewards 0 MKSTREAM', 'XGROUP CREATE lab05:{A}:events rewards 0')
    print('# 모으는 중에 틀린 명령'); box.same('R', 'MULTI', 'INCRR lab05:{A}:n', 'EXEC')
    print('# 사진 저장이 실패하게 만들어요'); box.run('mkdir -p /data/R/dump.rdb/x'); box.ask('R', 'BGSAVE'); until(lambda: box.info('R', 'rdb_last_bgsave_status') == 'err'); q('SET lab05:{A:B17}:rev 7')
    print('# 비밀값을 켜고, 안 들어온 연결로'); box.ask('R', 'CONFIG SET requirepass a-secret-for-this-run'); q('GET lab05:{A:B17}:rev', 'AUTH wrong')

{'save': save, 'cluster': cluster_, 'sentinel': sentinel, 'errors': errors}[sys.argv[1]]()
