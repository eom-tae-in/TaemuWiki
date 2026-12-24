"""장애 대응 매뉴얼의 연습. 증상마다 까닭을 둘씩 일부러 만들고, 어느 지표가 둘을 가르는지 봐요.

    python3 operations/runbook.py           아홉 증상 모두 (1분 안쪽)
    python3 operations/runbook.py 3 7       고른 증상만

서버는 일회용 컨테이너 안에만 있어요. 2번만 실습용 MySQL(redis-atoz-mysql)에 표를 하나 만들었다가 지워요.
"""
import sys
from concurrent.futures import ThreadPoolExecutor
from ops import *

NONE = ('--save', '', '--appendonly', 'no', '--repl-diskless-sync-delay', '0')
def width(s): return sum(2 if ord(c) > 0x1100 else 1 for c in s)
def pad(s, n): return str(s) + ' ' * max(1, n - width(str(s)))
def table(no, symptom, causes, rows):
    print(f'{no}. {symptom}')
    print('   ' + pad('지표', 28) + pad('평소', 10) + pad('가: ' + causes[0], 22) + '나: ' + causes[1])
    for name, *v in rows: print('   ' + pad(name, 28) + pad(v[0], 10) + pad(v[1], 22) + str(v[2]))
def num(box, n, *fields): return [int(x or 0) for x in (box.info(n, *fields) if len(fields) > 1 else [box.info(n, *fields)])]
def error(box, n, code):
    m = re.search(rf'errorstat_{code}:count=(\d+)', box.ask(n, 'INFO errorstats')); return int(m[1]) if m else 0
def feed(box, n, lines): sh('docker', 'exec', '-i', box.id, 'redis-cli', '-p', str(box.servers[n][0]), text='\n'.join(lines) + '\n')

def hits():
    """캐시에서 읽고, 없으면 원본에서 읽은 셈 치고 채워요."""
    box = Box(); box.start('R', 6379, *NONE, '--maxmemory', '8mb', '--maxmemory-policy', 'allkeys-lru')
    sha = box.ask('R', 'SCRIPT LOAD "if redis.call(\'GET\',KEYS[1])==false then redis.call(\'SET\',KEYS[1],string.rep(\'x\',500),\'EX\',600) end"')
    def window(prefix, other=0):
        a = num(box, 'R', 'keyspace_hits', 'keyspace_misses', 'evicted_keys')
        feed(box, 'R', [l for i in range(4000) for l in ([f'EVALSHA {sha} 1 {prefix}{{A:S{i * 7 % 2000}}}:bikes'] + ([f'SET lab05:{{log{other}:{i}}} {"y" * 3000}'] if other else []))])
        h, m, e = [y - x for x, y in zip(a, num(box, 'R', 'keyspace_hits', 'keyspace_misses', 'evicted_keys'))]
        return f'{h * 100 / (h + m):.0f}%', f'+{e:,}', f'{int(box.ask("R", "DBSIZE")):,}'
    window('lab05:'); ok = window('lab05:'); a = window('lab05:v2:'); window('lab05:v2:'); b = window('lab05:v2:', 1)
    table(1, '적중률이 뚝 떨어져요', ('키 이름이 바뀜', '자리를 빼앗김'), list(zip(('적중률', 'evicted_keys', '키 수'), ok, a, b)))

def origin():
    q = lambda sql: sh('docker', 'exec', '-i', '-e', 'MYSQL_PWD=lab', 'redis-atoz-mysql', 'mysql', '-uroot', '-N', text=sql)
    q('CREATE DATABASE IF NOT EXISTS lab05_runbook; USE lab05_runbook; DROP TABLE IF EXISTS stations; CREATE TABLE stations (id INT PRIMARY KEY, spot INT NOT NULL, bikes INT NOT NULL, KEY by_spot (spot)); INSERT INTO stations WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 1000) SELECT i, i % 100, i % 15 FROM n;')
    def window(times, hint=''):
        out = q('USE lab05_runbook; FLUSH STATUS; ' + f'SELECT SUM(bikes) FROM stations {hint} WHERE spot = 7; ' * times + "SHOW SESSION STATUS WHERE Variable_name IN ('Com_select', 'Handler_read_key', 'Handler_read_next', 'Handler_read_rnd_next');")
        s = {k: int(v) for k, v in (l.split('\t') for l in out.splitlines() if '\t' in l)}
        return f'{s["Com_select"]:,}번', f'{(s["Handler_read_next"] + s["Handler_read_rnd_next"]) // s["Com_select"]:,}행'
    ok, a, b = window(20), window(400), window(20, 'IGNORE INDEX (by_spot)')
    q('DROP DATABASE lab05_runbook;')
    table(2, '원본이 버거워해요', ('캐시가 놓침', '색인을 못 씀'), list(zip(('원본이 받은 조회', '조회 하나가 읽은 행'), ok, a, b)))

def memory():
    port, = free_ports(1); box = Box([port])
    def see():
        used, cap, buf = num(box, 'R', 'used_memory', 'maxmemory', 'mem_clients_normal'); m = re.search(r'keys=(\d+),expires=(\d+)', box.ask('R', 'INFO keyspace')); before = error(box, 'R', 'OOM'); feed(box, 'R', [f'SET lab05:{{probe:{i}}} {"p" * 1000} EX 60' for i in range(1000)])
        return f'{used * 100 // cap}%', f'{int(m[1]) - int(m[2]):,}개', mb(buf), '거절' if error(box, 'R', 'OOM') > before else '됨'
    def fresh():
        box.start('R', port, *NONE, '--bind', '0.0.0.0', '--maxmemory', '40mb', '--maxmemory-policy', 'noeviction', '--protected-mode', 'no')
        box.ask('R', "EVAL \"for i=1,2000 do redis.call('SET','lab05:{A:S'..i..'}:bikes',string.rep('x',1000),'EX',600) end\" 0")
    fresh(); ok = see()
    feed(box, 'R', [f'SET lab05:{{log:{i}}} {"y" * 1000}' for i in range(40000)]); a = see()
    box.signal('R', 'KILL'); fresh(); box.ask('R', "EVAL \"redis.call('SET','lab05:{A}:map',string.rep('m',200000),'EX',600)\" 0")
    lazy = Wire(port); lazy.s.sendall(b'GET lab05:{A}:map\r\n' * 400); until(lambda: num(box, 'R', 'mem_clients_normal')[0] > 38 << 20); b = see()
    box.ask('R', 'CONFIG SET maxmemory-clients 4mb'); until(lambda: num(box, 'R', 'evicted_clients')[0] > 0); after = see(); lazy.close()
    table(3, '메모리가 모자라요', ('기한 없는 키', '답을 안 받는 연결'), list(zip(('used_memory / maxmemory', '기한 없는 키', 'mem_clients_normal', '새 키 1,000개 쓰기'), ok, a, b)))
    print(f'   나에서 CONFIG SET maxmemory-clients 4mb 뒤: 메모리 {after[0]}, 새 키 쓰기 {after[3]}')

def slow():
    port, = free_ports(1); box = Box([port]); box.start('R', port, *NONE, '--bind', '0.0.0.0', '--protected-mode', 'no')
    box.ask('R', "EVAL \"for i=1,300000 do redis.call('HSET','lab05:rides:all',i,'B'..i) end\" 0")
    w = Wire(port)
    def window(do=None):
        box.ask('R', 'SLOWLOG RESET'); p = subprocess.Popen(do, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) if do else None; worst, end = 0, time.monotonic() + 1.5
        while time.monotonic() < end: t = time.monotonic(); w.ask('PING'); worst = max(worst, time.monotonic() - t); time.sleep(0.001)
        if p: p.wait()
        return ('10ms 아래' if worst < 0.01 else '50ms 넘음' if worst > 0.05 else f'{worst * 1000:.0f}ms'), f'{box.ask("R", "SLOWLOG LEN")}줄'
    ok = window(); a = window(['docker', 'exec', box.id, 'sh', '-c', f'redis-cli -p {port} HGETALL lab05:rides:all > /dev/null'])
    b = window(['docker', 'exec', box.id, 'sh', '-c', 'p=$(cat /data/R/pid); kill -STOP $p; sleep 0.3; kill -CONT $p'])
    table(4, '갑자기 느려졌어요', ('무거운 명령', '서버 밖에서 멈춤'), list(zip(('가장 오래 기다린 PING', 'SLOWLOG에 새로 남은 것'), ok, a, b)))

def replica():
    box = Box(); box.start('P', 7001, *NONE, '--repl-ping-replica-period', '1'); box.start('R', 7002, *NONE, '--replicaof', '127.0.0.1 7001')
    same = lambda: until(lambda: box.info('R', 'master_link_status') == 'up' and box.info('R', 'slave_repl_offset') == box.info('P', 'master_repl_offset')); same()
    def see(link):
        n, mine, s = box.info('P', 'connected_slaves', 'master_repl_offset', 'slave0'); m = re.search(r'offset=(\d+),lag=(\d+)', s)
        return n + '대', '1초 안' if m and int(m[2]) <= 1 else f'{m[2]}초' if m else '안 보임', f'{(int(mine) - int(m[1])) // 1024:,}KB' if m else '모름', link
    write = lambda: box.run('redis-benchmark -p 7001 -q -n 2000 -c 1 -d 1000 -t set > /dev/null')
    ok = see(box.info('R', 'master_link_status'))
    box.signal('R', 'STOP'); time.sleep(3); write(); a = see('답 없음'); box.signal('R', 'CONT'); same()
    box.ask('P', 'CONFIG SET requirepass only-one-side'); cli = 'redis-cli -p 7001 -a only-one-side --no-auth-warning '      # 주 노드만 비밀값을 바꾼 사고
    box.run(cli + 'CLIENT KILL TYPE replica'); until(lambda: box.info('R', 'master_link_status') == 'down'); time.sleep(1.5); link = box.info('R', 'master_link_status')
    out = box.run(cli + 'INFO replication'); n = re.search(r'connected_slaves:(\d+)', out)[1]; b = (n + '대', '안 보임', '모름', link)
    table(5, '복제본이 뒤처져요', ('복제본이 멈춤', '연결을 못 함'), list(zip(('주: connected_slaves', '주: slave0의 lag', '주: 아직 못 받은 양', '복제본: master_link_status'), ok, a, b)))

def missed():
    """캐시의 유효기간은 60초. 남은 시간으로 언제 저장했는지 거꾸로 셀 수 있어요."""
    box = Box(); box.start('R', 6379, *NONE); key = 'lab05:{A:B17}:snap'
    def worker(): p = subprocess.Popen(['docker', 'exec', '-i', box.id, 'sh', '-c', "echo 'SUBSCRIBE lab05:changed' | (cat; sleep 60) | redis-cli > /dev/null 2>&1"]); until(lambda: subs() == '1'); return p
    subs = lambda: box.ask('R', 'PUBSUB NUMSUB lab05:changed').split('\n')[1]
    def see(changed):
        v = box.ask('R', f'GET {key}'); left = int(box.ask('R', f'PTTL {key}')) / 1000; stored = time.monotonic() - (60 - left)
        return subs(), v.split(':')[0], ('나중' if stored > changed else '먼저')
    p = worker(); t = time.monotonic(); box.ask('R', f'SET {key} 8:HELD EX 60'); ok = see(t - 0.5)
    box.ask('R', f'SET {key} 7:AVAILABLE EX 60'); time.sleep(0.5); late = time.monotonic(); box.ask('R', f'DEL {key}'); time.sleep(0.5); box.ask('R', f'SET {key} 7:AVAILABLE EX 60'); b = see(late)
    box.ask('R', 'CLIENT KILL TYPE pubsub'); box.ask('R', f'SET {key} 7:AVAILABLE EX 60'); time.sleep(0.5); lost = time.monotonic(); time.sleep(0.5); a = see(lost); p.kill()
    table(6, '바뀌었는데 옛값이 보여요 (원본은 8)', ('소식을 못 들음', '늦게 온 저장'), list(zip(('PUBSUB NUMSUB', '캐시의 버전', '저장한 때, 변경보다'), ok, a, b)))

def backlog():
    box = Box(); box.start('R', 6379, *NONE); s = 'lab05:{A}:events'
    def fresh(): box.ask('R', f'DEL {s}'); box.ask('R', f'XGROUP CREATE {s} rewards $ MKSTREAM')
    def add(n): feed(box, 'R', [f'XADD {s} * event E{i}' for i in range(n)])
    def see():
        g = box.ask('R', f'XINFO GROUPS {s}').split('\n'); g = dict(zip(g[::2], g[1::2])); d = box.ask('R', f'XPENDING {s} rewards - + 1').split('\n')
        return g['lag'], g['pending'], (d[3] + '번' if len(d) > 3 else '없음')
    def work(n, ack=True):
        ids = re.findall(r'^\d+-\d+$', box.ask('R', f'XREADGROUP GROUP rewards w1 COUNT {n} STREAMS {s} >'), re.M)
        if ack and ids: box.ask('R', f'XACK {s} rewards ' + ' '.join(ids))
    fresh(); add(500); work(500); ok = see()
    fresh(); add(500); work(100); a = see()
    fresh(); add(500); work(400); work(100, ack=False)
    for w in ('w2', 'w3', 'w4'): box.ask('R', f'XAUTOCLAIM {s} rewards {w} 0 0-0 COUNT 100')
    b = see()
    table(7, '처리 못 한 일이 쌓여요', ('일손이 모자람', '받고 못 끝냄'), list(zip(('아직 안 준 것 (lag)', '주고 확인 못 받음 (pending)', '맨 앞 것을 준 횟수'), ok, a, b)))

def routing():
    box = Box(); cluster(box, ('N1', 'N2', 'N3', 'R1', 'R2', 'R3'), replicas=1); keys = [f'lab05:{{A:S{i}}}:bikes' for i in range(300)]
    base = {n: (error(box, n, 'MOVED'), error(box, n, 'READONLY')) for n in ('N1', 'N2', 'N3')}
    home = {}                                                    # 키가 사는 노드: 슬롯을 셋으로 나눈 처음 모양
    slots = box.run('for k in ' + ' '.join(f"'{k}'" for k in keys) + '; do redis-cli -p 7001 CLUSTER KEYSLOT "$k"; done').split('\n')
    for k, v in zip(keys, slots): home[k] = 'N1' if int(v) <= 5460 else 'N2' if int(v) <= 10922 else 'N3'
    for n in base: feed(box, n, [f'SET {k} 1' for k in keys if home[k] == n])
    total = lambda i: sum((error(box, n, 'MOVED'), error(box, n, 'READONLY'))[i] - base[n][i] for n in base)
    role = lambda n: {'master': '주', 'slave': '복제본'}[box.info(n, 'role')]
    ok = (f'+{total(0)}', '0', role('N1'))
    feed(box, 'N1', [f'SET {k} 1' for k in keys]); a = (f'+{total(0)}', '0', role('N1'))
    old = Box(); old.start('P', 7001, *NONE); old.start('R', 7002, *NONE, '--replicaof', '127.0.0.1 7001'); until(lambda: old.info('R', 'master_link_status') == 'up')
    old.ask('R', 'REPLICAOF NO ONE'); old.ask('P', 'REPLICAOF 127.0.0.1 7002'); until(lambda: old.info('P', 'master_link_status') == 'up')
    feed(old, 'P', [f'SET {k} 1' for k in keys]); b = ('+0', f'+{error(old, "P", "READONLY")}', {'master': '주', 'slave': '복제본'}[old.info('P', 'role')])
    table(8, '엉뚱한 서버로 가요 (쓰기 300번)', ('클러스터인 줄 모름', '주 노드가 바뀜'), list(zip(('errorstat_MOVED', 'errorstat_READONLY', '쓰기를 받은 서버의 역할'), (ok[0], '+0', ok[2]), (a[0], '+0', a[2]), b)))

def refused():
    port, = free_ports(1); box = Box([port]); box.start('R', port, *NONE, '--bind', '0.0.0.0', '--protected-mode', 'no', '--maxclients', '20')
    first = Wire(port); info = lambda: first.ask('INFO', 'everything')                     # 자리가 꽉 차면 redis-cli도 못 들어가서, 먼저 잡은 연결로 물어요
    get = lambda pattern: int((re.search(pattern, info()) or [0, 0])[1])
    now = lambda: (get(r'rejected_connections:(\d+)'), get(r'errorstat_WRONGPASS:count=(\d+)'))
    def see(before): r = now(); return f"{get(r'connected_clients:(\d+)')}개", f'+{r[0] - before[0]}', f'+{r[1] - before[1]}'
    m = now(); some = [Wire(port) for _ in range(4)]; ok = see(m)
    m = now(); more = [Wire(port) for _ in range(15)]; [c.ask('PING') for c in more]
    for _ in range(30): s = Wire(port); s.read(); s.close()
    a = see(m)
    for s in more: s.close()
    until(lambda: get(r'connected_clients:(\d+)') == 5); m = now()
    for _ in range(30): some[0].ask('AUTH', 'region-a', 'old-secret')
    b = see(m)
    for s in [first, *some]: s.close()
    table(9, '연결이 안 돼요 (30번 시도, 자리는 20)', ('자리가 꽉 참', '비밀값이 바뀜'), list(zip(('열린 연결', 'rejected_connections', 'errorstat_WRONGPASS'), ok, a, b)))

ALL = [hits, origin, memory, slow, replica, missed, backlog, routing, refused]
def alone(i): return sh(sys.executable, __file__, str(i))
if __name__ == '__main__':
    pick = [int(x) for x in sys.argv[1:]] or list(range(1, 10))
    if len(pick) == 1: ALL[pick[0] - 1]()
    else:                                                        # 서버가 저마다 따로라서 넷씩 함께 돌려요. 시간을 재는 지연 급증만 혼자
        with ThreadPoolExecutor(4) as pool: out = dict(zip(pick, pool.map(lambda i: '' if i == 4 else alone(i), pick)))
        if 4 in out: out[4] = alone(4)
        print('\n'.join(out[i] for i in pick))
