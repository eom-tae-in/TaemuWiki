#!/usr/bin/env python3
"""26장 실습: 원본 서버 하나와 복제 서버 하나

  python3 tools/replica_lab.py mysql readback [--save]   방금 쓴 것을 복제 서버에서 바로 읽으면?
  python3 tools/replica_lab.py pg    big      [--save]   큰 트랜잭션 하나가 복제를 얼마나 늦출까요
  python3 tools/replica_lab.py pg    failover [--save]   복제가 밀린 채 원본이 죽으면 무엇을 잃을까요
  python3 tools/replica_lab.py pg    conflict [--save]   (PostgreSQL만) 복제 서버의 긴 조회가 끊기는 까닭
  python3 tools/replica_lab.py mysql stale    [--save]   복제를 보고 승인을 판단하면?
  python3 tools/replica_lab.py clean                     이 실습이 만든 컨테이너와 네트워크를 지워요

컨테이너(dbatoz-repl-a, dbatoz-repl-b)와 네트워크(dbatoz-repl-net)를 새로 만들어 쓰고, 끝나면 지워요.
"""
import sys, time, threading, subprocess, pathlib, statistics
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]
NET, A, B = 'dbatoz-repl-net', 'dbatoz-repl-a', 'dbatoz-repl-b'

def sh(*a, ok=True):
    r = subprocess.run(a, capture_output=True, text=True)
    if ok and r.returncode: sys.exit(f"{' '.join(a)}\n{r.stdout}{r.stderr}")
    return (r.stdout + r.stderr).strip()

def clean():
    sh('docker', 'rm', '-fv', A, B, ok=False); sh('docker', 'network', 'rm', NET, ok=False)

def must(con, q):
    r = con.run(q)
    if r['kind'] == 'error': sys.exit(q + '\n' + r['text'])
    return r
def one(con, q): return must(con, q)['rows'][0][0]

class Pair:
    """원본(a)과 복제(b)를 만들어요"""
    def __init__(s, key):
        s.key, s.E, s.inner = key, MySQL if key == 'mysql' else PG, 3306 if key == 'mysql' else 5432
        s.port = {A: 13326, B: 13327} if key == 'mysql' else {A: 15452, B: 15453}
        clean(); sh('docker', 'network', 'create', NET)
        (s.up_mysql if key == 'mysql' else s.up_pg)()
        s.version = s.con(A).version
    def con(s, who, db='shop'): return s.E(db, port=s.port[who])
    def wait(s, who, db=None):
        db = db or ('mysql' if s.key == 'mysql' else 'postgres'); end = time.time() + 90
        while time.time() < end:
            try: s.con(who, db).close(); time.sleep(1); s.con(who, db).close(); return
            except Exception: time.sleep(0.3)
        sys.exit(who + '이(가) 켜지지 않아요\n' + sh('docker', 'logs', '--tail', '20', who))
    def run(s, who, env, image, *cmd):
        sh('docker', 'run', '-d', '--name', who, '-p', f'127.0.0.1:{s.port[who]}:{s.inner}', *env, *image, *cmd)
        sh('docker', 'network', 'connect', NET, who)
    def up_mysql(s):
        for i, who in ((1, A), (2, B)):
            s.run(who, ['-e', 'MYSQL_ROOT_PASSWORD=lab'], ['mysql:8.4'], f'--server-id={i}', '--gtid-mode=ON', '--enforce-gtid-consistency=ON')
        for who in (A, B):
            s.wait(who); c = s.con(who, 'mysql'); must(c, 'RESET BINARY LOGS AND GTIDS'); c.close()
        a, b = s.con(A, 'mysql'), s.con(B, 'mysql')
        must(a, "CREATE USER repl IDENTIFIED BY 'lab'"); must(a, 'GRANT REPLICATION SLAVE ON *.* TO repl')
        must(b, f"CHANGE REPLICATION SOURCE TO SOURCE_HOST = '{A}', SOURCE_USER = 'repl', SOURCE_PASSWORD = 'lab', SOURCE_AUTO_POSITION = 1, GET_SOURCE_PUBLIC_KEY = 1")
        must(b, 'START REPLICA'); must(b, 'SET GLOBAL super_read_only = ON')
        must(a, 'CREATE DATABASE shop'); s.wait(B, 'shop')
    def up_pg(s):
        s.run(A, ['-e', 'POSTGRES_PASSWORD=lab'], ['postgres:17']); s.wait(A)
        sh('docker', 'exec', '-u', 'postgres', A, 'sh', '-c', "echo 'host replication all all scram-sha-256' >> $PGDATA/pg_hba.conf")
        a = s.con(A, 'postgres'); must(a, 'SELECT pg_reload_conf()')
        s.run(B, ['-e', 'PGPASSWORD=lab', '--entrypoint', 'bash'], ['postgres:17'], '-c',
              f"until getent hosts {A}; do sleep 0.2; done; chown postgres:postgres $PGDATA; chmod 700 $PGDATA; "
              f"gosu postgres pg_basebackup -h {A} -U postgres -D $PGDATA -X stream --checkpoint=fast -R && exec gosu postgres postgres")
        s.wait(B); must(a, 'CREATE DATABASE shop'); s.wait(B, 'shop')
    def token(s, a): return one(a, 'SELECT @@GLOBAL.gtid_executed' if s.key == 'mysql' else 'SELECT pg_current_wal_flush_lsn()')
    def catch_up(s, b, token):
        """복제 서버가 token까지 따라올 때까지 기다려요"""
        if s.key == 'mysql': return one(b, f"SELECT WAIT_FOR_EXECUTED_GTID_SET('{token}', 5)")
        end = time.time() + 5
        while time.time() < end:
            if one(b, f"SELECT pg_last_wal_replay_lsn() >= '{token}'::pg_lsn") in ('t', 'true', 'True'): return '0'
            time.sleep(0.0005)
        return '1'

def readback(p, say):
    a, b = p.con(A), p.con(B)
    must(a, 'CREATE TABLE note (n INTEGER PRIMARY KEY)'); p.catch_up(b, p.token(a)); N = 1000
    miss, late = 0, []
    for n in range(1, N + 1):
        must(a, f'INSERT INTO note VALUES ({n})'); t = time.perf_counter()
        if one(b, f'SELECT COUNT(*) FROM note WHERE n = {n}') == '0':
            miss += 1
            while one(b, f'SELECT COUNT(*) FROM note WHERE n = {n}') == '0': pass
            late.append((time.perf_counter() - t) * 1000)
    say(f'원본에 쓰고 바로 복제에서 읽기 {N}번: 못 찾음 {miss}번')
    if late: say(f'  보일 때까지 걸린 시간: 중앙값 {statistics.median(late):.1f}ms, 가장 긴 때 {max(late):.1f}ms')
    miss, waits = 0, []
    for n in range(N + 1, 2 * N + 1):
        must(a, f'INSERT INTO note VALUES ({n})'); tok = p.token(a); t = time.perf_counter()
        if p.catch_up(b, tok) != '0': sys.exit('5초 안에 따라오지 못했어요')
        waits.append((time.perf_counter() - t) * 1000)
        miss += one(b, f'SELECT COUNT(*) FROM note WHERE n = {n}') == '0'
    say(f'번호표를 받아서, 복제가 따라온 뒤 읽기 {N}번: 못 찾음 {miss}번')
    say(f'  기다린 시간: 중앙값 {statistics.median(waits):.1f}ms, 95%는 {sorted(waits)[int(N * .95)]:.1f}ms 안')

def big(p, say):
    a, b = p.con(A), p.con(B)
    must(a, 'CREATE TABLE big (id INTEGER PRIMARY KEY, v INTEGER NOT NULL, memo VARCHAR(60) NOT NULL)')
    if p.key == 'mysql': must(a, 'SET SESSION cte_max_recursion_depth = 1000000')
    must(a, "INSERT INTO big WITH RECURSIVE s (n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM s WHERE n < 300000) SELECT n, 0, REPEAT('x', 50) FROM s")
    must(a, 'CREATE TABLE beat (id INTEGER PRIMARY KEY, n INTEGER NOT NULL)'); must(a, 'INSERT INTO beat VALUES (1, 0)')
    p.catch_up(b, p.token(a)); time.sleep(1)
    on, sent, lag = [True], {0: time.perf_counter()}, []
    w, r = p.con(A), p.con(B)
    def beat():                                              # 원본에서 10ms마다 번호를 하나씩 올려요
        n = 0
        while on[0]:
            n += 1; must(w, f'UPDATE beat SET n = {n} WHERE id = 1'); sent[n] = time.perf_counter(); time.sleep(0.01)
    def watch():                                             # 복제가 몇 번 번호까지 봤는지 보고, 그 번호 다음 것이 언제 써졌는지로 밀린 시간을 재요
        while on[0]:
            n = int(one(r, 'SELECT n FROM beat WHERE id = 1')); now = time.perf_counter()
            lag.append((now, (now - sent[n + 1]) * 1000 if n + 1 in sent else 0.0)); time.sleep(0.005)
    ts = [threading.Thread(target=f, daemon=True) for f in (beat, watch)]; [t.start() for t in ts]
    time.sleep(2); t0 = time.perf_counter()
    must(a, 'UPDATE big SET v = v + 1'); t1 = time.perf_counter(); time.sleep(6); on[0] = False; [t.join() for t in ts]
    before = [x for t, x in lag if t < t0]; during = [x for t, x in lag if t0 <= t < t1]; after = [x for t, x in lag if t >= t1]
    say(f'평소 밀린 시간: 중앙값 {statistics.median(before):.0f}ms, 최대 {max(before):.0f}ms')
    say(f'원본에서 30만 줄을 한 번에 바꾸는 데 걸린 시간: {(t1 - t0) * 1000:,.0f}ms')
    say(f'  그동안 복제가 밀린 시간: 최대 {max(during):,.0f}ms')
    say(f'  끝난 뒤 복제가 밀린 시간: 최대 {max(after):,.0f}ms')

def failover(p, say):
    for sync in (False, True):
        a, b = p.con(A), p.con(B)
        if sync:
            if p.key == 'mysql':
                must(a, "INSTALL PLUGIN rpl_semi_sync_source SONAME 'semisync_source.so'"); must(b, 'SET GLOBAL super_read_only = OFF'); must(b, 'SET sql_log_bin = 0'); must(b, "INSTALL PLUGIN rpl_semi_sync_replica SONAME 'semisync_replica.so'"); must(b, 'SET GLOBAL super_read_only = ON')
                must(a, 'SET GLOBAL rpl_semi_sync_source_enabled = 1'); must(a, 'SET GLOBAL rpl_semi_sync_source_timeout = 3000')
                must(b, 'SET GLOBAL rpl_semi_sync_replica_enabled = 1'); must(b, 'STOP REPLICA IO_THREAD'); must(b, 'START REPLICA IO_THREAD'); time.sleep(2)
            else:
                must(a, "ALTER SYSTEM SET synchronous_standby_names = '*'"); must(a, 'SELECT pg_reload_conf()'); time.sleep(1)
        must(a, 'CREATE TABLE pay (n INTEGER PRIMARY KEY, who VARCHAR(20) NOT NULL)')
        must(a, "INSERT INTO pay VALUES (1, '옛 원본')"); p.catch_up(b, p.token(a))
        say('■ ' + ('복제가 받았는지 확인하고 답하기' if sync else '기본 설정(비동기)'))
        say('  1번 결제는 복제까지 갔어요. 이제 두 서버 사이의 통신을 끊어요')
        sh('docker', 'network', 'disconnect', NET, B)
        acked = [1]
        def writes():
            for n in range(2, 6):
                t = time.perf_counter()
                try: r = a.run(f"INSERT INTO pay VALUES ({n}, '옛 원본')")
                except Exception: return
                if r['kind'] == 'error': return
                acked[0] = n; say(f'  원본: {n}번 저장했다고 답함 ({time.perf_counter() - t:.1f}초)')
        t = threading.Thread(target=writes, daemon=True); t.start(); t.join(8)
        if t.is_alive(): say(f'  원본: {acked[0] + 1}번 결제를 8초째 답하지 못하고 있음')
        sh('docker', 'kill', '-s', 'KILL', A); t.join(5)
        say('  원본이 죽었어요. 복제를 새 원본으로 올려요')
        if p.key == 'mysql':
            must(b, 'STOP REPLICA'); must(b, 'RESET REPLICA ALL'); must(b, 'SET GLOBAL super_read_only = OFF'); must(b, 'SET GLOBAL read_only = OFF')
        else: must(b, 'SELECT pg_promote()')
        got = [r[0] for r in must(b, 'SELECT n FROM pay ORDER BY n')['rows']]
        say(f"  손님이 답을 받은 결제: {'1번' if acked[0] == 1 else f'1~{acked[0]}번'} · 새 원본에 있는 결제: {', '.join(got)}번")
        say(f'  → 사라진 결제 {acked[0] - len(got)}건')
        if not sync:
            must(b, "INSERT INTO pay VALUES (2, '새 원본')")
            sh('docker', 'start', A); p.wait(A, 'shop'); a = p.con(A)
            must(a, "INSERT INTO pay VALUES (6, '옛 원본')")
            say('  죽었던 원본이 저절로 다시 켜져서 쓰기까지 받았어요. 2번 결제를 비교하면')
            for who, c in (('옛 원본', a), ('새 원본', b)): say(f"    {who}: {[tuple(r) for r in must(c, 'SELECT n, who FROM pay WHERE n IN (2, 6) ORDER BY n')['rows']]}")
            p.__init__(p.key)

def conflict(p, say):
    if p.key != 'pg': sys.exit('PostgreSQL에서만 해요')
    a, b = p.con(A), p.con(B)
    must(b, "ALTER SYSTEM SET max_standby_streaming_delay = '2s'"); must(b, 'SELECT pg_reload_conf()')
    must(a, 'CREATE TABLE ride AS SELECT g AS n, 0 AS v FROM generate_series(1, 20000) g'); p.catch_up(b, p.token(a))
    def go(label):
        out = []
        def q():
            c = p.con(B); t = time.perf_counter(); r = c.run('SELECT COUNT(*), pg_sleep(6) FROM ride'); out.append((time.perf_counter() - t, r)); c.close()
        t = threading.Thread(target=q); t.start(); time.sleep(1)
        must(a, 'UPDATE ride SET v = v + 1'); must(a, 'VACUUM ride'); t.join()
        d, r = out[0]; say(f"{label}\n  복제 서버의 6초짜리 조회: {d:.1f}초 만에 " + ('끊김\n    ' + r['text'].replace('that must', 'that\n             must').replace(chr(10), '\n    ') if r['kind'] == 'error' else '성공'))
    go('■ hot_standby_feedback = off (기본값)')
    must(b, 'ALTER SYSTEM SET hot_standby_feedback = on'); must(b, 'SELECT pg_reload_conf()'); time.sleep(12)
    go('■ hot_standby_feedback = on')
    must(a, 'CREATE EXTENSION pgstattuple')
    say(f"  대신 원본의 VACUUM이 치우지 못한 죽은 줄: {one(a, chr(39).join(['SELECT dead_tuple_count FROM pgstattuple(', 'ride', ')']))}개")

def stale(p, say):
    a, b = p.con(A), p.con(B)
    must(a, "CREATE TABLE bike (bike_id VARCHAR(8) PRIMARY KEY, bike_state VARCHAR(12) NOT NULL, version_no INTEGER NOT NULL)")
    must(a, 'CREATE TABLE approval (rider_id VARCHAR(8) PRIMARY KEY, bike_id VARCHAR(8) NOT NULL)')
    pause, go = ('STOP REPLICA SQL_THREAD', 'START REPLICA SQL_THREAD') if p.key == 'mysql' else ('SELECT pg_wal_replay_pause()', 'SELECT pg_wal_replay_resume()')
    for title, cond in (('■ 복제에서 확인하고, 원본에는 조건 없이 UPDATE', ''), ('■ 복제는 참고만 하고, 원본에서 조건을 걸고 UPDATE', " AND bike_state = 'AVAILABLE'")):
        must(a, 'DELETE FROM approval'); must(a, 'DELETE FROM bike'); must(a, "INSERT INTO bike VALUES ('B17', 'AVAILABLE', 7)"); p.catch_up(b, p.token(a))
        must(b, pause); time.sleep(0.5); say(title)
        for who in ('U2', 'U3'):
            st = one(b, "SELECT bike_state FROM bike WHERE bike_id = 'B17'")
            must(a, 'BEGIN'); r = must(a, f"UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE bike_id = 'B17'{cond}")
            n = r['n'] if 'n' in r else int(r['text'].split()[-1])
            if n: must(a, f"INSERT INTO approval VALUES ('{who}', 'B17')")
            must(a, 'COMMIT'); say(f"  {who}: 복제에서 본 상태 {st} · 원본에서 바뀐 줄 {n} → {'승인' if n else '이미 나감'}")
        say(f"  원본의 승인 기록: {[r[0] for r in must(a, 'SELECT rider_id FROM approval ORDER BY 1')['rows']]}, B17의 버전 {one(a, 'SELECT version_no FROM bike')}")
        must(b, go)

def main():
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    if a == ['clean']: return clean()
    jobs = {'readback': readback, 'big': big, 'failover': failover, 'conflict': conflict, 'stale': stale}
    if len(a) != 2 or a[0] not in ('mysql', 'pg') or a[1] not in jobs: print(__doc__); return
    out = []
    def say(x): print(x, flush=True); out.append(x)
    try:
        p = Pair(a[0]); say(f'{p.E.name} {p.version}'); jobs[a[1]](p, say)
    finally: clean()
    if '--save' in sys.argv: (LAB / 'results' / f'replica_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
