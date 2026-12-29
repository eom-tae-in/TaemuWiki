#!/usr/bin/env python3
"""29장 실습: 인덱스 하나를 운영에 추가해도 될까?

  python3 tools/index_lab.py mysql|pg setup              같은 데이터로 시험용 DB 세 개를 만들어요
  python3 tools/index_lab.py mysql|pg answers [--save]   세 DB의 답이 같은지 봐요. 다르면 여기서 멈춰요
  python3 tools/index_lab.py mysql|pg plans   [--save]   실행 계획과 읽은 양
  python3 tools/index_lab.py mysql|pg latency [--save]   세 DB를 번갈아 200번씩 재요
  python3 tools/index_lab.py mysql|pg width   [--save]   기간을 넓히면 이득이 어떻게 달라지는지
  python3 tools/index_lab.py mysql|pg writes  [--save]   저장과 반납이 얼마나 비싸지는지, 크기와 만드는 시간
  python3 tools/index_lab.py mysql|pg extra   [--save]   과제: 상태를 뺀 후보 C를 후보 A와 견줘요
  python3 tools/index_lab.py mysql|pg drop               시험용 DB를 지워요

세 DB는 dbidx_base(그대로), dbidx_a(후보 A), dbidx_b(후보 B)예요. extra는 dbidx_c를 더 만들어요. 다른 실습 DB는 건드리지 않아요.
"""
import pathlib, random, re, statistics, sys, time, unicodedata
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]
V = {'base': '그대로', 'a': '후보 A', 'b': '후보 B'}
INDEX = {'a': 'CREATE INDEX idx_a ON rental (tenant_id, station_id, ride_state, started_utc, rental_id)',
         'b': 'CREATE INDEX idx_b ON rental (tenant_id, started_utc, station_id, ride_state, rental_id)'}
INDEX_C = 'CREATE INDEX idx_c ON rental (tenant_id, station_id, started_utc, rental_id)'
WEEK = "started_utc >= '2026-02-01 00:00:00' AND started_utc < '2026-02-08 00:00:00'"
S1 = "tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'"
Q = {
    '대여소의 최근 반납 20건': f"SELECT rental_id, started_utc, fee_krw FROM rental WHERE {S1} AND {WEEK} ORDER BY started_utc DESC, rental_id DESC LIMIT 20",
    '위 조건의 전체 건수': f"SELECT COUNT(*) FROM rental WHERE {S1} AND {WEEK}",
    '지역 전체의 최근 20건': f"SELECT rental_id, station_id, started_utc FROM rental WHERE tenant_id = 'A' AND {WEEK} ORDER BY started_utc DESC, rental_id DESC LIMIT 20",
    '대여소의 이용 중 건수': "SELECT COUNT(*) FROM rental WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'OPEN'",
    '대여 번호로 한 건': "SELECT rental_id, ride_state, fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R037759'",
}
TARGET = '대여소의 최근 반납 20건'

def must(c, q):
    r = c.run(q)
    if r['kind'] == 'error': sys.exit(q + '\n' + r['text'])
    return r
def val(c, q): return must(c, q)['rows'][0][0]
def wide(s): return sum(2 if unicodedata.east_asian_width(ch) in 'WF' else 1 for ch in s)
def left(s, n): return s + ' ' * max(0, n - wide(s))
def right(s, n): return ' ' * max(0, n - wide(s)) + s
def p95(xs): return sorted(xs)[max(0, -(-len(xs) * 95 // 100) - 1)]        # 100번 가운데 95번째로 느린 값

def connect_one(E, v):
    c = E(f'dbidx_{v}')
    if E is PG: c.c.prepare_threshold = None                                # 매번 같은 방식으로 실행해요
    return c
def connect(E): return {v: connect_one(E, v) for v in V}

def setup(E, which=tuple(V)):
    root = E(None) if E is MySQL else E('postgres')
    src = (LAB / 'sql' / ('perf.mysql.sql' if E is MySQL else 'perf.postgres.sql')).read_text()
    for v in which:
        must(root, f'DROP DATABASE IF EXISTS dbidx_{v}' + ('' if E is MySQL else ' WITH (FORCE)')); must(root, f'CREATE DATABASE dbidx_{v}')
        c = E(f'dbidx_{v}')
        for q in re.split(r';\s*\n', re.sub(r'(?m)^--.*$', '', src)):
            if q.strip().rstrip(';'): must(c, q.strip().rstrip(';'))
        if v in INDEX or v == 'c': must(c, INDEX.get(v, INDEX_C))
        must(c, 'ANALYZE TABLE station, rental' if E is MySQL else 'VACUUM (ANALYZE) rental')
        n = [val(c, q) for q in ('SELECT COUNT(*) FROM rental', "SELECT COUNT(*) FROM rental WHERE tenant_id = 'A'", f'SELECT COUNT(*) FROM rental WHERE {S1}')]
        print(f'dbidx_{v}: 전체 {n[0]}, A 지역 {n[1]}, A·S1의 반납 {n[2]}')
        if n != ['100000', '80000', '43200']: sys.exit('생성기가 예상과 달라요. 먼저 고치세요')

# ── 답이 같은가 ──────────────────────────────────────────────
def answers(E, cs, say):
    after = "AND (started_utc < '{0}' OR started_utc = '{0}' AND rental_id < '{1}')"
    base = None
    say(left('무엇을 비교했나', 28) + ''.join(right(V[v], 22) for v in cs))
    table = {}
    for v, c in cs.items():
        p1 = must(c, Q[TARGET])['rows']; n = val(c, Q['위 조건의 전체 건수'])
        p2 = must(c, Q[TARGET].replace(' ORDER BY', ' ' + after.format(p1[-1][1], p1[-1][0]) + ' ORDER BY'))['rows']
        seen, last = list(p1), p1[-1]
        while True:                                                         # 끝까지 넘겨 봐요
            pg = must(c, Q[TARGET].replace(' ORDER BY', ' ' + after.format(last[1], last[0]) + ' ORDER BY'))['rows']
            if not pg: break
            seen += pg; last = pg[-1]
        table[v] = {'전체 건수': n, '첫 페이지의 첫 줄': p1[0][0], '첫 페이지의 끝줄': p1[-1][0], '다음 페이지의 첫 줄': p2[0][0],
                    '끝까지 넘겨 읽은 줄': str(len(seen)), '그 가운데 서로 다른 번호': str(len({r[0] for r in seen}))}
        if base is None: base = seen
        table[v]['모든 줄의 열과 순서'] = '기준' if v == 'base' else ('기준과 같음' if seen == base else '다름')
    for k in table['base']: say(left(k, 28) + ''.join(right(table[v][k], 22) for v in cs))
    if any('다름' in t.values() for t in table.values()): sys.exit('답이 달라요. 속도를 재기 전에 정확성부터 고치세요')

# ── 계획과 읽은 양 ───────────────────────────────────────────
def read_amount(E, c, q):
    """MySQL은 살펴본 줄, PostgreSQL은 만진 페이지 수.
    MySQL은 인덱스 안에서 걸러낸 줄을 세지 않아서, 셀 때만 그 기능(index condition pushdown)을 꺼요. 고르는 인덱스는 같아요"""
    if E is MySQL:
        must(c, "SET optimizer_switch = 'index_condition_pushdown=off'"); must(c, 'FLUSH STATUS'); must(c, q)
        n = sum(int(r[1]) for r in must(c, "SHOW SESSION STATUS LIKE 'Handler_read%'")['rows'])
        must(c, "SET optimizer_switch = 'index_condition_pushdown=on'"); return n
    must(c, q)                                                              # 처음 실행에서만 읽는 시스템 표를 빼려고 한 번 먼저 실행해요
    t = '\n'.join(r[0] for r in must(c, 'EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF) ' + q)['rows'])
    m = re.search(r'Buffers: shared(?: hit=(\d+))?(?: read=(\d+))?', t.split('Planning')[0])
    return sum(int(x or 0) for x in m.groups())
def used(E, c, q):
    """계획에서 고른 인덱스와 정렬 여부"""
    if E is MySQL:
        r = must(c, 'EXPLAIN ' + q); d = dict(zip(r['cols'], r['rows'][0]))
        return (d['key'] or '전체 읽기') + (', 정렬함' if 'filesort' in (d['Extra'] or '') else '')
    t = '\n'.join(r[0] for r in must(c, 'EXPLAIN (COSTS OFF) ' + q)['rows'])
    m = re.search(r'(?:using|on) (rental_pkey|idx_[abc])', t)
    return (m[1] if m else '전체 읽기') + (', 정렬함' if 'Sort' in t else '')
def plans(E, cs, say):
    say(f"{'살펴본 줄' if E is MySQL else '만진 페이지'} 수와 고른 인덱스")
    say(left('조회', 26) + ''.join(right(V[v], 26) for v in cs))
    for n, q in Q.items():
        say(left(n, 26) + ''.join(right(f'{read_amount(E, c, q):,} ({used(E, c, q)})', 26) for c in cs.values()))
    for v, n in (('base', TARGET), ('a', TARGET), ('b', TARGET), ('b', '지역 전체의 최근 20건')):
        say(''); say(f'■ {V[v]}: {n}')
        r = must(cs[v], ('EXPLAIN ANALYZE ' if E is MySQL else 'EXPLAIN (ANALYZE, BUFFERS) ') + Q[n])
        for row in r['rows']:
            for L in row[0].rstrip().split('\n'): say('  ' + L)

# ── 시간 ─────────────────────────────────────────────────────
# #region measure
def measure(conns, query, repeats, warmup=20, seed=29):
    """여러 DB를 번갈아 재요. 순서는 매번 섞어요"""
    order, ms = random.Random(seed), {name: [] for name in conns}
    for i in range(warmup + repeats):
        for name in order.sample(list(conns), len(conns)):
            t = time.perf_counter()
            conns[name].run(query)    # 보내고, 결과를 다 받을 때까지
            took = (time.perf_counter() - t) * 1000
            if i >= warmup: ms[name].append(took)        # 준비 실행은 버려요
    return ms
# #endregion
def line(xs): return f'{statistics.median(xs):8.2f} {p95(xs):8.2f} {min(xs):8.2f} {max(xs):8.2f}'
def latency(E, cs, say, repeats=200):
    say(f'준비 실행 20번 뒤에 {repeats}번씩, 세 DB를 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)')
    say(left('조회', 26) + left('', 10) + '    중앙값     p95     최소     최대')
    for n, q in Q.items():
        ms = measure(cs, q, repeats)
        for i, v in enumerate(cs): say(left(n if i == 0 else '', 26) + left(V[v], 10) + ' ' + line(ms[v]))
def width(E, cs, say, repeats=40):
    say(f'개수 제한 없이 모두 읽기, 준비 5번 뒤에 {repeats}번씩 번갈아 (중앙값 ms)')
    say(left('기간', 10) + right('결과 줄', 10) + ''.join(right(V[v], 26) for v in ('base', 'a')))
    for days in (1, 7, 30, 100):
        q = f"SELECT rental_id, started_utc, fee_krw FROM rental WHERE {S1} AND started_utc >= '2026-01-01' AND started_utc < TIMESTAMP '2026-01-01 00:00:00' + INTERVAL {days} DAY".replace(f'INTERVAL {days} DAY', f"INTERVAL {days} DAY" if E is MySQL else f"INTERVAL '{days} days'")
        two = {v: cs[v] for v in ('base', 'a')}; ms = measure(two, q, repeats, 5)
        say(left(f'{days}일', 10) + right(f"{len(must(two['a'], q)['rows']):,}", 10) + ''.join(right(f'{statistics.median(ms[v]):.1f} ({used(E, two[v], q)})', 26) for v in two))

# ── 쓰기 비용, 크기 ──────────────────────────────────────────
def log_pos(E, c):
    if E is MySQL: return int(must(c, "SHOW GLOBAL STATUS LIKE 'Innodb_redo_log_current_lsn'")['rows'][0][1])
    return int(val(c, "SELECT pg_current_wal_insert_lsn() - '0/0'::pg_lsn").split('.')[0])
def size(E, c):
    if E is MySQL:
        must(c, 'ANALYZE TABLE rental')
        rows = must(c, "SELECT index_name, stat_value * @@innodb_page_size FROM mysql.innodb_index_stats WHERE database_name = DATABASE() AND table_name = 'rental' AND stat_name = 'size'")['rows']
        return {('PRIMARY(표 포함)' if a == 'PRIMARY' else a): int(b) for a, b in rows}
    d = {'표': int(val(c, "SELECT pg_relation_size('rental')"))}
    d.update({a: int(b) for a, b in must(c, "SELECT indexrelid::regclass::text, pg_relation_size(indexrelid) FROM pg_index WHERE indrelid = 'rental'::regclass ORDER BY 1")['rows']})
    return d
def writes(E, cs, say, batches=30):
    say('■ 저장 공간 (MB)')
    for v, c in cs.items():
        s = size(E, c); say('  ' + left(V[v], 10) + f'{sum(s.values()) / 1048576:6.1f}   ' + ', '.join(f'{k} {b / 1048576:.1f}' for k, b in s.items()))
    say('■ 인덱스를 만드는 시간 (외래키 없는 복사본에 5번, ms)')
    c = cs['base']
    must(c, 'DROP TABLE IF EXISTS build'); must(c, 'CREATE TABLE build AS SELECT * FROM rental')
    must(c, 'ALTER TABLE build ADD PRIMARY KEY (tenant_id, rental_id)')
    for v in INDEX:
        xs = []
        for _ in range(5):
            t = time.perf_counter(); must(c, INDEX[v].replace('ON rental', 'ON build')); xs.append((time.perf_counter() - t) * 1000)
            must(c, f'DROP INDEX idx_{v}' + (' ON build' if E is MySQL else ''))
        say('  ' + left(V[v], 10) + f'중앙값 {statistics.median(xs):.0f}, 최소 {min(xs):.0f}, 최대 {max(xs):.0f}')
    must(c, 'DROP TABLE build')
    say(f'■ 대여 1,000건을 저장하고 반납으로 바꾸기, {batches}번씩 번갈아')
    write_cost(E, cs, say, batches)

def write_cost(E, cs, say, batches):
    nums = ("SELECT a.n + b.n*10 + c.n*100 AS g FROM (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a, (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b, (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) c")
    def ins(b):
        at = f"TIMESTAMP '2026-04-11 00:00:00' + INTERVAL ({b * 1000} + g) SECOND" if E is MySQL else f"TIMESTAMP '2026-04-11 00:00:00' + ({b * 1000} + g) * INTERVAL '1 second'"
        return f"INSERT INTO rental SELECT 'A', CONCAT('T', LPAD(CAST({b * 1000} + g AS CHAR(6)), 6, '0')), CASE WHEN MOD(g, 100) < 60 THEN 'S1' ELSE 'S2' END, CONCAT('U', MOD(g, 997)), {at}, 'OPEN', NULL FROM ({nums}) AS d ORDER BY g"
    def upd(b): return f"UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1000 WHERE tenant_id = 'A' AND rental_id >= 'T{b * 1000:06d}' AND rental_id <= 'T{b * 1000 + 999:06d}'"
    order, got = random.Random(29), {(k, v): [] for k in ('저장', '반납') for v in cs}
    for b in range(batches + 3):
        for k, f in (('저장', ins), ('반납', upd)):
            for v in order.sample(list(cs), 3):
                a = log_pos(E, cs[v]); t = time.perf_counter(); r = must(cs[v], f(b)); ms = (time.perf_counter() - t) * 1000
                if r['n'] != 1000: sys.exit(f'{k} {r}')
                if b >= 3: got[k, v].append((ms, log_pos(E, cs[v]) - a))
    say('  ' + left('일', 8) + left('', 10) + '중앙값 ms   p95 ms   로그 KB(중앙값)')
    for (k, v), xs in got.items():
        say('  ' + left(k, 8) + left(V[v], 10) + f'{statistics.median(x for x, _ in xs):9.1f} {p95([x for x, _ in xs]):8.1f} {statistics.median(x for _, x in xs) / 1024:12.0f}')
    for c in cs.values(): must(c, "DELETE FROM rental WHERE rental_id LIKE 'T%'")
    say('  넣었던 줄은 지웠어요')

def extra(E, cs, say):
    setup(E, ('c',)); V['c'] = '후보 C'; three = {v: connect_one(E, v) for v in ('base', 'a', 'c')}
    say('후보 C: ' + INDEX_C)
    for v, c in three.items(): say('  ' + left(V[v], 10) + f'{TARGET}: 살펴본 양 {read_amount(E, c, Q[TARGET]):,} ({used(E, c, Q[TARGET])})')
    ms = measure(three, Q[TARGET], 200)
    for v in three: say('  ' + left(V[v], 10) + '중앙값, p95, 최소, 최대 ms ' + line(ms[v]))
    write_cost(E, three, say, 30)

def main():
    a = [x for x in sys.argv[1:] if x != '--save']
    if len(a) != 2 or a[0] not in ('mysql', 'pg'): sys.exit(__doc__)
    E = MySQL if a[0] == 'mysql' else PG
    if a[1] == 'setup': return setup(E)
    if a[1] == 'drop':
        root = E(None) if E is MySQL else E('postgres')
        for v in (*V, 'c'): must(root, f'DROP DATABASE IF EXISTS dbidx_{v}')
        return print('지웠어요')
    out = []
    def say(s=''): print(s.rstrip()); out.append(s.rstrip())
    cs = connect(E); say(f"{E.name} {cs['base'].version}" + (' (InnoDB)' if E is MySQL else ''))
    {'answers': answers, 'plans': plans, 'latency': latency, 'width': width, 'writes': writes, 'extra': extra}[a[1]](E, cs, say)
    if '--save' in sys.argv: (LAB / 'results' / f'index_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
