"""빠른 참고의 표를 실제로 실행해서 채워요.

    python3 _설계문서/db_ref.py        # 두 제품에서 실행하고, 참고/DB_빠른_참고.md의 표를 다시 채워요

표의 자리는 노트 안의 `<!-- 표:이름 -->`와 `<!-- /표 -->` 사이예요. 그 사이는 손으로 고치지 마세요.
결과 원본은 _실습/results/참고.json에 남아요.
"""
import datetime, decimal, json, pathlib, re, sys
import psycopg, pymysql
ROOT = pathlib.Path(__file__).resolve().parents[1]
NOTE = ROOT / '참고' / 'DB_빠른_참고.md'

T = "TIMESTAMP '2026-05-17 15:00:00'"
식 = {
 '숫자': [
  ('소수 한 자리로 반올림', 'ROUND(1234.56, 1)', ''),
  ('백 원 단위로 반올림', 'ROUND(1250, -2)', ''),
  ('올림 / 내림', 'CEILING(1.2)', ''), ('', 'FLOOR(1.8)', ''),
  ('정수끼리 나누기', '7 / 2', '', '두 제품의 답이 달라요'),
  ('나머지', 'MOD(7, 3)', ''),
  ('0으로 나눌 때 NULL로', '100 / NULLIF(0, 0)', ''),
  ('둘 가운데 큰 값', 'GREATEST(3, 7)', ''),
  ('큰 값인데 NULL이 섞임', 'GREATEST(3, NULL)', '', '두 제품의 답이 달라요')],
 '문자': [
  ('이어 붙이기', "CONCAT('R', '02')", ''),
  ('NULL과 이어 붙이기', "CONCAT('R', NULL)", '', '두 제품의 답이 달라요'),
  ('글자 수', "CHAR_LENGTH('대여소')", ''),
  ('바이트 수', "OCTET_LENGTH('대여소')", ''),
  ('일부 떼기', "SUBSTRING('R00021', 2, 5)", ''),
  ('앞을 0으로 채우기', "LPAD('7', 3, '0')", ''),
  ('바꾸기', "REPLACE('A-17', '-', '')", ''),
  ('구분자로 나눈 첫 조각', "SUBSTRING_INDEX('A-17', '-', 1)", "SPLIT_PART('A-17', '-', 1)"),
  ('대소문자가 달라도 같은가', "'u1' = 'U1'", '', 'MySQL은 기본 정렬 규칙 때문이에요'),
  ('밑줄 자체를 찾기', "'A_1' LIKE 'A!_%' ESCAPE '!'", '')],
 '날짜': [
  ('UTC를 한국 시각으로', f"CONVERT_TZ({T}, '+00:00', '+09:00')", f"{T} AT TIME ZONE 'UTC' AT TIME ZONE 'Asia/Seoul'"),
  ('날짜만', f'CAST({T} AS DATE)', ''),
  ('시만', f'EXTRACT(HOUR FROM {T})', ''),
  ('그달의 첫날', f"DATE_FORMAT({T}, '%Y-%m-01')", f"CAST(DATE_TRUNC('month', {T}) AS DATE)"),
  ('하루 더하기', f'{T} + INTERVAL 1 DAY', f"{T} + INTERVAL '1 day'"),
  ('1월 31일에 한 달 더하기', "DATE '2026-01-31' + INTERVAL 1 MONTH", "CAST(DATE '2026-01-31' + INTERVAL '1 month' AS DATE)", '없는 날은 그달의 끝 날이 돼요'),
  ('두 시각의 차이(초)', f"TIMESTAMPDIFF(SECOND, {T}, TIMESTAMP '2026-05-17 15:20:30')", f"EXTRACT(EPOCH FROM TIMESTAMP '2026-05-17 15:20:30' - {T})"),
  ('두 날짜의 차이(일)', "DATEDIFF('2026-06-01', '2026-05-18')", "DATE '2026-06-01' - DATE '2026-05-18'"),
  ('요일(월요일이 1)', "WEEKDAY('2026-05-18') + 1", "EXTRACT(ISODOW FROM DATE '2026-05-18')"),
  ('보기 좋은 모양', f"DATE_FORMAT({T}, '%m/%d %H:%i')", f"TO_CHAR({T}, 'MM/DD HH24:MI')")],
 'NULL': [
  ('NULL끼리 같은가', 'NULL = NULL', ''), ('NULL인가', 'NULL IS NULL', ''),
  ('NULL에 더하기', 'NULL + 1', ''),
  ('거짓과 함께', '(1 = 0) AND (NULL = 1)', '', '하나가 거짓이면 이미 거짓'),
  ('참과 함께', '(1 = 1) OR (NULL = 1)', '', '하나가 참이면 이미 참'),
  ('목록에 있나', '1 IN (2, NULL)', ''), ('목록에 없나', '1 NOT IN (2, NULL)', '', '한 줄도 안 나오는 까닭'),
  ('NULL이면 대신 0', 'COALESCE(NULL, 0)', ''),
  ('같은 값이면 NULL로', 'NULLIF(0, 0)', ''),
  ('NULL도 같다고 보고 견주기', 'NULL <=> NULL', 'NULL IS NOT DISTINCT FROM NULL')],
}
집계 = [
 ('줄 수', 'COUNT(*)', ''), ('값이 있는 줄 수', 'COUNT(fee_krw)', '', '타는 중인 대여는 요금이 NULL'),
 ('서로 다른 사람 수', 'COUNT(DISTINCT rider_id)', ''), ('합계', 'SUM(fee_krw)', ''),
 ('평균', 'ROUND(AVG(fee_krw), 1)', '', 'NULL을 뺀 수로 나눠요'),
 ('조건에 맞는 줄만 세기', "SUM(CASE WHEN fee_krw >= 1000 THEN 1 ELSE 0 END)", "COUNT(*) FILTER (WHERE fee_krw >= 1000)"),
 ('한 칸에 이어 쓰기', "GROUP_CONCAT(DISTINCT rider_id ORDER BY rider_id)", "STRING_AGG(DISTINCT rider_id, ',' ORDER BY rider_id)")]
S, R = "station s", "rental r ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id"
조인 = [
 ('`INNER JOIN`', '짝이 있는 것만', f"FROM {S} JOIN {R} WHERE s.tenant_id = 'A'", 1),
 ('`LEFT JOIN`', '왼쪽은 모두, 짝이 없으면 NULL', f"FROM {S} LEFT JOIN {R} WHERE s.tenant_id = 'A'", 1),
 ('`CROSS JOIN`', '모든 조합', "FROM station s CROSS JOIN rental r WHERE s.tenant_id = 'A' AND r.tenant_id = 'A'", 1),
 ('`EXISTS`', '짝이 있는 왼쪽만, 한 번씩', f"FROM {S} WHERE s.tenant_id = 'A' AND EXISTS (SELECT 1 FROM rental r WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id)", 1),
 ('`NOT EXISTS`', '짝이 없는 왼쪽만', f"FROM {S} WHERE s.tenant_id = 'A' AND NOT EXISTS (SELECT 1 FROM rental r WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id)", 1)]
단계 = [('FROM', 'SELECT COUNT(*) FROM rental'), ('WHERE', "SELECT COUNT(*) FROM rental WHERE tenant_id = 'A'"),
 ('GROUP BY', "SELECT COUNT(*) FROM (SELECT station_id FROM rental WHERE tenant_id = 'A' GROUP BY station_id) q"),
 ('HAVING', "SELECT COUNT(*) FROM (SELECT station_id FROM rental WHERE tenant_id = 'A' GROUP BY station_id HAVING COUNT(*) >= 2) q"),
 ('LIMIT', "SELECT COUNT(*) FROM (SELECT station_id FROM rental WHERE tenant_id = 'A' GROUP BY station_id HAVING COUNT(*) >= 2 ORDER BY COUNT(*) DESC, station_id LIMIT 1) q")]
문법 = [  # (하고 싶은 일, 두 제품 공통 모양 또는 MySQL, PostgreSQL, 장)
 ('줄 넣기', "INSERT INTO station (tenant_id, station_id, name_ko) VALUES ('A', 'S9', '강변')", '', '06장'),
 ('있으면 고치고 없으면 넣기', "INSERT INTO station VALUES ('A', 'S1', '새 이름') AS n ON DUPLICATE KEY UPDATE name_ko = n.name_ko", "INSERT INTO station VALUES ('A', 'S1', '새 이름') ON CONFLICT (tenant_id, station_id) DO UPDATE SET name_ko = EXCLUDED.name_ko", '24장'),
 ('조건을 확인하며 고치기', "UPDATE rental SET ride_state = 'CLOSED', fee_krw = 800 WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN'", '', '23장'),
 ('다른 표를 보고 고치기', "UPDATE rental r JOIN station s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id SET r.fee_krw = 0 WHERE s.name_ko = '도서관'", "UPDATE rental r SET fee_krw = 0 FROM station s WHERE s.tenant_id = r.tenant_id AND s.station_id = r.station_id AND s.name_ko = '도서관'", '06장'),
 ('고친 줄 바로 돌려받기', '', "UPDATE rental SET fee_krw = 0 WHERE tenant_id = 'A' AND rental_id = 'R02' RETURNING rental_id, fee_krw", '06장'),
 ('이름 붙인 중간 결과', "WITH q AS (SELECT station_id, COUNT(*) AS n FROM rental GROUP BY station_id) SELECT * FROM q WHERE n >= 2", '', '09장'),
 ('묶음마다 번호', "SELECT rental_id, ROW_NUMBER() OVER (PARTITION BY station_id ORDER BY started_utc DESC, rental_id) AS rn FROM rental", '', '10장'),
 ('누적합', "SELECT rental_id, SUM(fee_krw) OVER (ORDER BY started_utc, rental_id ROWS UNBOUNDED PRECEDING) AS total FROM rental", '', '10장'),
 ('다음 쪽', "SELECT rental_id FROM rental WHERE (started_utc, rental_id) < ('2026-05-18 00:00:00', 'R03') ORDER BY started_utc DESC, rental_id DESC LIMIT 2", '', '18장'),
 ('잠그고 읽기', "SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R02' FOR UPDATE", '', '22장'),
 ('잠긴 줄은 건너뛰기', "SELECT rental_id FROM rental WHERE tenant_id = 'A' ORDER BY rental_id LIMIT 1 FOR UPDATE SKIP LOCKED", '', '22장'),
 ('추정 계획 보기', "EXPLAIN SELECT * FROM rental WHERE tenant_id = 'A'", '', '16장'),
 ('실행하고 재기', "EXPLAIN ANALYZE SELECT * FROM rental WHERE tenant_id = 'A'", "EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM rental WHERE tenant_id = 'A'", '16장'),
 ('통계 새로 만들기', 'ANALYZE TABLE rental', 'ANALYZE rental', '15장')]

def 글(v, eng):
    if v is None: return 'NULL'
    if isinstance(v, bool): return '참' if v else '거짓'
    if isinstance(v, datetime.datetime): return v.strftime('%Y-%m-%d %H:%M:%S')
    if isinstance(v, decimal.Decimal): return format(v.normalize(), 'f') if v == v.to_integral() else format(v, 'f').rstrip('0')
    return str(v)
T2 = "TIMESTAMP '2026-05-17 15:20:30'"
def 코(s): return '`' + s.replace(T, 't').replace(T2, 't2').replace('|', '\\|') + '`'   # 긴 시각은 t로 줄여 보여 줘요

def main():
    my = pymysql.connect(host='127.0.0.1', port=13306, user='root', password='lab', database='dblab', charset='utf8mb4'); m = my.cursor()
    pg = psycopg.connect('host=127.0.0.1 port=15432 user=postgres password=lab dbname=dblab'); p = pg.cursor()
    def 둘(a, b):
        r = []
        for cur, con, q, e in ((m, my, a, 'my'), (p, pg, b or a, 'pg')):
            cur.execute(q); r.append(글(cur.fetchone()[0], e)); con.rollback()
        return r
    참 = {'0': '거짓', '1': '참'}
    표, 원본 = {}, {}
    for name, rows in 식.items():
        o = ['| 하고 싶은 일 | 식 | 결과 |', '|---|---|---|']; 원본[name] = []
        for r in rows:
            w, a, b, note = (*r, '')[:4]
            x, y = 둘('SELECT ' + a, ('SELECT ' + b) if b else '')
            if y in ('참', '거짓'): x = 참.get(x, x)
            원본[name].append([a, b or a, x, y])
            e = f'MySQL {코(a)}<br>PG {코(b)}' if b else 코(a)
            res = x if x == y else f'MySQL {x}, PG {y}'
            o.append(f'| {w} | {e} | {res}{" · " + note if note else ""} |')
        표[name] = o
    o = ['| 하고 싶은 일 | 식 | 결과 |', '|---|---|---|']; 원본['집계'] = []
    for r in 집계:
        w, a, b, note = (*r, '')[:4]
        x, y = 둘(f"SELECT {a} FROM rental WHERE tenant_id = 'A'", f"SELECT {b or a} FROM rental WHERE tenant_id = 'A'")
        assert x == y, (a, x, y); 원본['집계'].append([a, b or a, x, y])
        e = f'MySQL {코(a)}<br>PG {코(b)}' if b else 코(a)
        o.append(f'| {w} | {e} | {x}{" · " + note if note else ""} |')
    표['집계'] = o
    o = ['| 이름 | 남는 것 | 결과 줄 수 |', '|---|---|---:|']; 원본['조인'] = []
    for n, d, q, _ in 조인:
        x, y = 둘('SELECT COUNT(*) ' + q, ''); assert x == y; o.append(f'| {n} | {d} | {x} |'); 원본['조인'].append([n.strip('`'), int(x)])
    p.execute(f"SELECT COUNT(*) FROM (SELECT * FROM station WHERE tenant_id = 'A') s FULL JOIN (SELECT * FROM rental WHERE tenant_id = 'A') r ON r.station_id = s.station_id")
    o.append(f'| `FULL JOIN` | 양쪽 모두. PostgreSQL에만 있어요 | {p.fetchone()[0]} |'); pg.rollback()
    표['조인'] = o
    원본['단계'] = []
    for n, q in 단계:
        x, y = 둘(q, ''); assert x == y; 원본['단계'].append([n, int(x)])
    for q in ("SELECT COUNT(*) FROM station WHERE tenant_id = 'A'",): 원본['대여소'] = int(둘(q, '')[0])
    o = ['| 하고 싶은 일 | 모양 | 장 |', '|---|---|---|']; 원본['문법'] = []
    for w, a, b, c in 문법:
        for cur, con, q in ((m, my, a), (p, pg, b or a)):
            if not q: continue
            cur.execute(q)
            if cur.description: cur.fetchall()
            원본['문법'].append([w, q, cur.rowcount]); con.rollback()
        e = '<br>'.join(f'{t} {코(q)}' if t else 코(q) for t, q in ((('MySQL', a), ('PG', b)) if a and b else ((('PG만', b),) if b else (('', a),))))
        o.append(f'| {w} | {e} | [[{c[:2]}]] |')
    표['문법'] = o
    t = NOTE.read_text()
    for k, v in 표.items():
        t, n = re.subn(rf'(<!-- 표:{k} -->\n).*?(<!-- /표 -->)', lambda mm: mm[1] + '\n' + '\n'.join(v) + '\n\n' + mm[2], t, flags=re.S)
        if n != 1: print('표 자리가 없어요:', k)
    NOTE.write_text(t)
    (ROOT / '_실습/results/참고.json').write_text(json.dumps(원본, ensure_ascii=False, indent=1))
    print('표', len(표), '개를 채웠어요')
if __name__ == '__main__': main()
