#!/usr/bin/env python3
"""25장 실습: 서버를 일부러 꺼 보기

  python3 tools/crash_lab.py mysql fate  [--save]   커밋한 줄과 안 한 줄은 어떻게 될까요
  python3 tools/crash_lab.py pg    loss  [--save]   내구성 설정마다 "저장했어요"라는 답이 지켜지는지 봐요
  python3 tools/crash_lab.py pg    speed [--save]   내구성 설정마다 1초에 몇 번 커밋하는지 재요

이 실험만을 위한 컨테이너(dbatoz-crash-mysql, dbatoz-crash-pg)를 새로 만들어 끄고, 끝나면 지워요.
평소 쓰는 실습 DB는 건드리지 않아요.
끄는 방법은 docker kill(SIGKILL)이에요. DB 프로그램만 갑자기 죽고 운영체제는 살아 있어서,
전원이 나간 상황과는 달라요. 그 차이는 25장 본문에 적어 두었어요.
"""
import re, sys, time, threading, subprocess, pathlib
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]

def sh(*a, ok=True):
    r = subprocess.run(a, capture_output=True, text=True)
    if ok and r.returncode: sys.exit(f"{' '.join(a)}\n{r.stderr}")
    return r.stdout + r.stderr

class Server:
    def __init__(s, key):
        s.key, s.E = key, MySQL if key == 'mysql' else PG
        s.name, s.port = f'dbatoz-crash-{key}', 13316 if key == 'mysql' else 15442
        s.db = 'crash'
        sh('docker', 'rm', '-fv', s.name, ok=False)
        env, img = (['-e', 'MYSQL_ROOT_PASSWORD=lab'], 'mysql:8.4') if key == 'mysql' else (['-e', 'POSTGRES_PASSWORD=lab'], 'postgres:17')
        inner = 3306 if key == 'mysql' else 5432
        sh('docker', 'run', '-d', '--name', s.name, '-p', f'127.0.0.1:{s.port}:{inner}', *env, img)
        s.wait(None); c = s.con(None); must(c, 'CREATE DATABASE crash'); s.version = c.version; c.close()
    def con(s, db='crash'):
        return s.E(db, port=s.port) if db else (MySQL(port=s.port) if s.key == 'mysql' else PG(port=s.port))
    def wait(s, db='crash'):
        """접속에 성공하고, 1초 뒤에도 살아 있을 때까지 기다려요(첫 준비 때는 한 번 껐다 켜져요)"""
        end = time.time() + 90
        while time.time() < end:
            try:
                s.con(db).close(); time.sleep(1); s.con(db).close(); return
            except Exception: time.sleep(0.3)
        sys.exit(s.name + '이(가) 켜지지 않아요')
    def crash(s):
        """갑자기 죽였다가 다시 켜고, 다시 켤 때 남긴 기록을 돌려줘요"""
        sh('docker', 'kill', '-s', 'KILL', s.name)
        since = time.strftime('%Y-%m-%dT%H:%M:%S', time.gmtime()) + 'Z'
        time.sleep(1); sh('docker', 'start', s.name); s.wait()
        return sh('docker', 'logs', '--since', since, s.name).splitlines()
    def remove(s): sh('docker', 'rm', '-fv', s.name)

def must(con, q):
    r = con.run(q)
    if r['kind'] == 'error': sys.exit(q + '\n' + r['text'])
    return r

PICK = {'mysql': ('latest found checkpoint', 'not shutdown normally', 'scanned up to', 'Applying a batch', 'must be rolled back', 'Rolling back trx', 'Rollback of trx', 'ready for connections'),
        'pg': ('not properly shut down', 'redo starts', 'redo done', 'invalid record length', 'ready to accept')}

def short(x):
    """날짜, 스레드 번호, 부품 이름을 떼고 시각과 내용만 남겨요"""
    x = re.sub(r'^\d{4}-\d\d-\d\d[T ](\d\d:\d\d:\d\d\.\d{3})\S*( UTC)?', r'\1', x)
    x = re.sub(r'(\.\d{3}) (\d+ \[\w+\] \[MY-\d+\] \[\w+\]|\[\d+\] LOG: )', r'\1', x)
    return re.sub(r"\s+socket:.*", '', x).strip()

def fate(sv, say):
    a, b = sv.con(), sv.con()
    if sv.key == 'mysql': must(a, 'SET PERSIST log_error_verbosity = 3')   # 복구 과정을 자세히 남기게 해요
    must(a, 'CREATE TABLE note (id INTEGER PRIMARY KEY, memo VARCHAR(20) NOT NULL)')
    must(a, "INSERT INTO note VALUES (1, '커밋함')")
    must(b, 'BEGIN')
    must(b, "UPDATE note SET memo = '고치는 중' WHERE id = 1")
    must(b, "INSERT INTO note SELECT n + 100, '커밋 안 함' FROM (WITH RECURSIVE s (n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM s WHERE n < 900) SELECT n FROM s) AS x")
    say(f"끄기 전, 다른 연결이 보는 note: {rows(a, 'SELECT id, memo FROM note ORDER BY id LIMIT 3')}")
    say(f"끄기 전, 커밋하지 않은 연결이 보는 줄 수: {rows(b, 'SELECT COUNT(*) FROM note')}")
    time.sleep(2)
    log = sv.crash()
    say('--- 서버를 죽이고 다시 켬. 서버가 남긴 기록 ---')
    for x in log:
        if any(k in x for k in PICK[sv.key]) and 'X Plugin' not in x: say(short(x))
    c = sv.con()
    say('--- 다시 켠 뒤 ---')
    say(f"note: {rows(c, 'SELECT id, memo FROM note ORDER BY id LIMIT 3')}")
    if sv.key == 'pg':
        must(c, 'CREATE EXTENSION pgstattuple')
        q = "SELECT tuple_count, dead_tuple_count FROM pgstattuple('note')"
        say(f'테이블 파일 속 (산 줄, 죽은 줄): {rows(c, q)[0]}')
        must(c, 'VACUUM note'); say(f'VACUUM 뒤        (산 줄, 죽은 줄): {rows(c, q)[0]}')
    c.close()

def rows(con, q): return [tuple(r) for r in must(con, q)['rows']]

SET = {'mysql': [('flush_log=1, sync_binlog=1 (기본값)', 1, 1), ('flush_log=2, sync_binlog=0', 2, 0), ('flush_log=0, sync_binlog=0', 0, 0)],
       'pg': [('synchronous_commit=on (기본값)', 'on'), ('synchronous_commit=off', 'off')]}

def apply(sv, st):
    c = sv.con()
    if sv.key == 'mysql':
        must(c, f'SET GLOBAL innodb_flush_log_at_trx_commit = {st[1]}'); must(c, f'SET GLOBAL sync_binlog = {st[2]}')
    else:
        must(c, f"ALTER SYSTEM SET synchronous_commit = '{st[1]}'"); must(c, 'SELECT pg_reload_conf()'); time.sleep(0.3)
    c.close()

def loss(sv, say):
    say('설정 | 손님이 "저장했다"는 답을 받은 마지막 번호 | 다시 켠 뒤 남은 마지막 번호 | 사라진 커밋')
    c = sv.con(); must(c, 'CREATE TABLE hit (n INTEGER PRIMARY KEY)'); c.close()
    for st in SET[sv.key]:
        for turn in (1, 2, 3):
            apply(sv, st)
            c = sv.con(); must(c, 'TRUNCATE TABLE hit'); time.sleep(1.2)
            acked = [0]
            def work():
                try:
                    while True:
                        r = c.run(f'INSERT INTO hit VALUES ({acked[0] + 1})')
                        if r['kind'] == 'error': return
                        acked[0] += 1
                except Exception: return
            t = threading.Thread(target=work, daemon=True); t.start()
            time.sleep(1.5 + 0.13 * turn); sv.crash(); t.join(5)
            d = sv.con(); last = int(rows(d, 'SELECT COALESCE(MAX(n), 0) FROM hit')[0][0]); cnt = int(rows(d, 'SELECT COUNT(*) FROM hit')[0][0]); d.close()
            say(f'{st[0]} | {acked[0]} | {last} | {max(0, acked[0] - last)}' + ('' if cnt == last else f' (중간 빠짐 {last - cnt})'))

def speed(sv, say):
    say('설정 | 연결 1개 (커밋/초) | 연결 16개 (커밋/초)')
    c = sv.con(); must(c, 'CREATE TABLE tick (who INTEGER, n INTEGER, PRIMARY KEY (who, n))'); c.close()
    for st in SET[sv.key]:
        apply(sv, st); out = []
        for k in (1, 16):
            c = sv.con(); must(c, 'TRUNCATE TABLE tick'); c.close()
            cs = [sv.con() for _ in range(k)]; done = [0] * k; end = time.perf_counter() + 5
            def work(i):
                while time.perf_counter() < end:
                    done[i] += 1; must(cs[i], f'INSERT INTO tick VALUES ({i}, {done[i]})')
            ts = [threading.Thread(target=work, args=(i,)) for i in range(k)]
            [t.start() for t in ts]; [t.join() for t in ts]; [x.close() for x in cs]
            out.append(round(sum(done) / 5))
        say(f'{st[0]} | {out[0]:,} | {out[1]:,}')

def main():
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    if len(a) != 2 or a[0] not in ('mysql', 'pg') or a[1] not in ('fate', 'loss', 'speed'): print(__doc__); return
    out = []
    def say(x): print(x, flush=True); out.append(x)
    sv = Server(a[0])
    try:
        say(f'{sv.E.name} {sv.version}')
        {'fate': fate, 'loss': loss, 'speed': speed}[a[1]](sv, say)
    finally: sv.remove()
    if '--save' in sys.argv:
        (LAB / 'results' / f'crash_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
