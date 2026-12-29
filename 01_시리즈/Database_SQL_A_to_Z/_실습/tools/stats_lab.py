"""28장 실습: 통계 화면의 숫자를 신뢰할 수 있을까?

    python3 tools/stats_lab.py mysql|pg checks [--save]   틀린 집계 일곱 개를 어떤 검산이 잡아내는지 봐요
    python3 tools/stats_lab.py mysql|pg batch  [--save]   두 번 실행했을 때와 검산에 실패했을 때를 봐요

시험용 DB(dbstats)를 새로 만들고 끝나면 지워요. 다른 실습 DB는 건드리지 않아요.
"""
import pathlib, re, sys
HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from engines import MySQL, PG

DAY = "r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'"    # 한국의 5월 18일

# ── 집계 ─────────────────────────────────────────────────────
# #region right
RIGHT = f"""
SELECT s.station_id,
       COUNT(t.rental_id)           AS rides,
       COALESCE(SUM(t.fee_krw), 0)  AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0) AS paid_krw
FROM station s
LEFT JOIN (SELECT * FROM rental r
           WHERE r.ride_state = 'CLOSED' AND {DAY}) t
       ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
LEFT JOIN (SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
           FROM payment_attempt WHERE pay_state = 'CAPTURED'
           GROUP BY tenant_id, rental_id) p
       ON p.tenant_id = t.tenant_id AND p.rental_id = t.rental_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id"""
# #endregion

def change(a, b, base=RIGHT):
    if base.count(a) != 1: sys.exit(f'바꿀 곳이 하나가 아니에요: {a[:40]}')
    return base.replace(a, b)

GROUPED = """(SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
           FROM payment_attempt WHERE pay_state = 'CAPTURED'
           GROUP BY tenant_id, rental_id) p"""
WRONG = {
    '결제를 묶지 않고 조인함': change(GROUPED, "(SELECT tenant_id, rental_id, amount_krw AS paid_krw\n           FROM payment_attempt WHERE pay_state = 'CAPTURED') p"),
    '청구액을 DISTINCT로 더함': change('SUM(t.fee_krw)', 'SUM(DISTINCT t.fee_krw)'),
    '날짜를 UTC로 자름': change(DAY, "r.started_utc >= '2026-05-18 00:00:00' AND r.started_utc < '2026-05-19 00:00:00'"),
    '결제 조인에 지역이 빠짐': change('p.tenant_id = t.tenant_id AND p.rental_id', 'p.rental_id'),
    '실패한 결제도 더함': change(GROUPED, GROUPED.replace("WHERE pay_state = 'CAPTURED'", '')),
    '이용 중인 대여도 셈': change("r.ride_state = 'CLOSED' AND ", ''),
    '실적 없는 대여소가 빠짐': change('LEFT JOIN (SELECT * FROM rental', 'JOIN (SELECT * FROM rental'),
}

# ── 검산 ─────────────────────────────────────────────────────
# #region checks
# 원천에서 바로 센 전체 합계. 집계 쿼리의 조인을 하나도 쓰지 않아요
TOTALS = f"""
SELECT (SELECT COUNT(*) FROM rental r
        WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND {DAY}) AS rides,
       (SELECT SUM(r.fee_krw) FROM rental r
        WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND {DAY}) AS billed_krw,
       (SELECT SUM(p.amount_krw) FROM payment_attempt p
        WHERE p.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
          AND p.rental_id IN (SELECT r.rental_id FROM rental r
                              WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
                                AND {DAY})) AS paid_krw"""

# 대여소마다 따로 센 값. 대여소 명단에서 시작하고 값마다 따로 물어요
BY_STATION = f"""
SELECT s.station_id,
       (SELECT COUNT(*) FROM rental r WHERE r.tenant_id = s.tenant_id
          AND r.station_id = s.station_id AND r.ride_state = 'CLOSED' AND {DAY}) AS rides,
       (SELECT COALESCE(SUM(r.fee_krw), 0) FROM rental r WHERE r.tenant_id = s.tenant_id
          AND r.station_id = s.station_id AND r.ride_state = 'CLOSED' AND {DAY}) AS billed_krw,
       (SELECT COALESCE(SUM(p.amount_krw), 0) FROM payment_attempt p
        WHERE p.tenant_id = s.tenant_id AND p.pay_state = 'CAPTURED'
          AND EXISTS (SELECT 1 FROM rental r
                      WHERE r.tenant_id = p.tenant_id AND r.rental_id = p.rental_id
                        AND r.station_id = s.station_id
                        AND r.ride_state = 'CLOSED' AND {DAY})) AS paid_krw
FROM station s WHERE s.tenant_id = 'A'"""
# #endregion

def rows(c, q):
    r = c.run(q)
    if r['kind'] == 'error': sys.exit(r['text'] + '\n' + q)
    return r.get('rows', [])

def publish(c, q):
    rows(c, 'DELETE FROM stat_18'); rows(c, 'INSERT INTO stat_18 ' + q)

def same_query(c, q):       # 집계에 쓴 쿼리를 그대로 한 번 더
    return sorted(rows(c, 'SELECT station_id, rides, billed_krw, paid_krw FROM stat_18')) == sorted(rows(c, q))
def totals(c, q):
    return rows(c, 'SELECT SUM(rides), SUM(billed_krw), SUM(paid_krw) FROM stat_18')[0] == rows(c, TOTALS)[0]
def by_station(c, q):       # 양쪽에서 빼 봐서 남는 줄이 없어야 해요
    a = 'SELECT station_id, rides, billed_krw, paid_krw FROM stat_18'
    return not rows(c, f'{a} EXCEPT {BY_STATION}') and not rows(c, f'{BY_STATION} EXCEPT {a}')

def pad(s, n):
    import unicodedata
    return s + ' ' * max(0, n - sum(2 if unicodedata.east_asian_width(ch) in 'WF' else 1 for ch in s))

def checks(c, say):
    C = [('같은 쿼리를 한 번 더', same_query), ('원천의 전체 합계', totals), ('대여소마다 따로', by_station)]
    say(pad('집계', 28) + pad('청구액 합계', 14) + ''.join(pad(n, 24) for n, _ in C))
    found = [0] * 3
    for name, q in [('맞는 집계', RIGHT)] + list(WRONG.items()):
        publish(c, q); total = int(rows(c, 'SELECT SUM(billed_krw) FROM stat_18')[0][0]); cells = []
        for i, (_, f) in enumerate(C):
            ok = f(c, q); cells.append('차이 없음' if ok else '차이 찾음')
            if q is not RIGHT: found[i] += not ok
        say(pad(name, 28) + pad(f'{total:,}', 14) + ''.join(pad(x, 24) for x in cells))
    say(pad('찾아낸 틀린 집계', 42) + ''.join(pad(f'{n} / {len(WRONG)}', 24) for n in found))

def batch(c, say):
    show = lambda: '{:,}'.format(int(rows(c, "SELECT billed_krw FROM region_day WHERE kst_date = '2026-05-18'")[0][0]))
    rows(c, "INSERT INTO region_day VALUES ('2026-05-18', 0)")
    say('■ 새로 센 만큼 더하기: UPDATE … SET billed_krw = billed_krw + 2500')
    for n in (1, 2): rows(c, f'UPDATE region_day SET billed_krw = billed_krw + (SELECT SUM(billed_krw) FROM ({RIGHT}) AS q)'); say(f'  {n}번째 실행 뒤 청구액: {show()}')
    say('■ 통째로 다시 계산해 바꾸기: UPDATE … SET billed_krw = 2500')
    for n in (1, 2): rows(c, f'UPDATE region_day SET billed_krw = (SELECT SUM(billed_krw) FROM ({RIGHT}) AS q)'); say(f'  {n}번째 실행 뒤 청구액: {show()}')
    say('■ 검산을 통과해야 커밋하는 배치')
    publish(c, RIGHT)
    for name, q in (('맞는 집계', RIGHT), ('결제를 묶지 않고 조인한 집계', WRONG['결제를 묶지 않고 조인함'])):
        say(f'  {name}: {run_batch(c, q)}')
        say('    화면이 읽는 S1의 청구액: {:,}'.format(int(rows(c, "SELECT billed_krw FROM stat_18 WHERE station_id = 'S1'")[0][0])))

COLS = 'station_id, rides, billed_krw, paid_krw'

def same_snapshot(c):
    """집계와 검산이 같은 순간의 데이터를 보게 해요"""
    c.run('SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ' if c.key == 'mysql'
          else 'SET SESSION CHARACTERISTICS AS TRANSACTION ISOLATION LEVEL REPEATABLE READ')

# #region batch
def run_batch(c, aggregate):
    """지우고, 다시 채우고, 검산하고, 맞을 때만 커밋해요"""
    same_snapshot(c)                                     # REPEATABLE READ
    rows(c, 'START TRANSACTION')
    rows(c, 'DELETE FROM stat_18')
    rows(c, 'INSERT INTO stat_18 ' + aggregate)
    left = rows(c, f"""
        SELECT COUNT(*) FROM (
            (SELECT {COLS} FROM stat_18 EXCEPT {BY_STATION}) UNION ALL
            ({BY_STATION} EXCEPT SELECT {COLS} FROM stat_18)
        ) AS d""")[0][0]
    if left != '0':
        rows(c, 'ROLLBACK')
        return f'맞지 않는 줄 {left}개 → 되돌리고 알림'
    rows(c, 'COMMIT')
    return '맞지 않는 줄 0개 → 커밋'
# #endregion

def main():
    a = [x for x in sys.argv[1:] if x != '--save']
    if len(a) != 2 or a[0] not in ('mysql', 'pg') or a[1] not in ('checks', 'batch'): sys.exit(__doc__)
    E = MySQL if a[0] == 'mysql' else PG
    adm = E(); drop = 'DROP DATABASE IF EXISTS dbstats' + ('' if a[0] == 'mysql' else ' WITH (FORCE)')
    rows(adm, drop); rows(adm, 'CREATE DATABASE dbstats'); c = E('dbstats'); out = []
    def say(x): print(x.rstrip(), flush=True); out.append(x.rstrip())
    try:
        for q in re.sub(r'(?m)^--.*$', '', (HERE.parent / 'sql' / 'base_a.sql').read_text()).split(';'):
            if q.strip(): rows(c, q)
        rows(c, 'CREATE TABLE stat_18 (station_id VARCHAR(8) PRIMARY KEY, rides INTEGER NOT NULL, billed_krw INTEGER NOT NULL, paid_krw INTEGER NOT NULL)')
        rows(c, 'CREATE TABLE region_day (kst_date DATE PRIMARY KEY, billed_krw INTEGER NOT NULL)')
        say(f'{E.name} {c.version}'); {'checks': checks, 'batch': batch}[a[1]](c, say)
    finally: c.close(); rows(adm, drop)
    if '--save' in sys.argv: (HERE.parent / 'results' / f'stats_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
