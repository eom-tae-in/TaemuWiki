---
title: Database & SQL A to Z 빠른 참고
tags: [database]
checked: 2026-12-23
---

# Database & SQL A to Z 빠른 참고

**적는 차례와 처리되는 차례는 달라요. 줄이 언제 줄어드는지만 알면 SQL이 읽혀요.**

![[DB-참고_처리_차례.svg]]

- `WHERE`는 묶기 전의 줄을, `HAVING`은 묶은 뒤의 묶음을 걸러요.
- `SELECT`에서 지은 이름은 `ORDER BY`에서 쓸 수 있고 `WHERE`에서는 못 써요.
- 위의 차례는 **뜻의 차례**예요. 실제로 읽는 방법은 옵티마이저가 정해요([[DB-4부_SQL_아래에서_일어나는_일#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?|12장]]).

아래 식의 결과는 모두 MySQL 8.4.13과 PostgreSQL 17.12에서 직접 실행한 값이에요. `PG`는 PostgreSQL이에요. 용어의 뜻은 [[DB_용어_사전|용어 사전]]에 있어요.

## 문장의 모양

이 표의 문장은 모두 실습 A에서 실행해 봤어요. 표와 열의 이름을 여러분 것으로 바꿔 쓰세요.

<!-- 표:문법 -->

| 하고 싶은 일 | 모양 | 장 |
|---|---|---|
| 줄 넣기 | `INSERT INTO station (tenant_id, station_id, name_ko) VALUES ('A', 'S9', '강변')` | [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06]] |
| 있으면 고치고 없으면 넣기 | MySQL `INSERT INTO station VALUES ('A', 'S1', '새 이름') AS n ON DUPLICATE KEY UPDATE name_ko = n.name_ko`<br>PG `INSERT INTO station VALUES ('A', 'S1', '새 이름') ON CONFLICT (tenant_id, station_id) DO UPDATE SET name_ko = EXCLUDED.name_ko` | [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24]] |
| 조건을 확인하며 고치기 | `UPDATE rental SET ride_state = 'CLOSED', fee_krw = 800 WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN'` | [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?\|23]] |
| 다른 표를 보고 고치기 | MySQL `UPDATE rental r JOIN station s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id SET r.fee_krw = 0 WHERE s.name_ko = '도서관'`<br>PG `UPDATE rental r SET fee_krw = 0 FROM station s WHERE s.tenant_id = r.tenant_id AND s.station_id = r.station_id AND s.name_ko = '도서관'` | [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06]] |
| 고친 줄 바로 돌려받기 | PG만 `UPDATE rental SET fee_krw = 0 WHERE tenant_id = 'A' AND rental_id = 'R02' RETURNING rental_id, fee_krw` | [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06]] |
| 이름 붙인 중간 결과 | `WITH q AS (SELECT station_id, COUNT(*) AS n FROM rental GROUP BY station_id) SELECT * FROM q WHERE n >= 2` | [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?\|09]] |
| 묶음마다 번호 | `SELECT rental_id, ROW_NUMBER() OVER (PARTITION BY station_id ORDER BY started_utc DESC, rental_id) AS rn FROM rental` | [[DB-3부_여러_테이블에서_정확한_답_구하기#10장. 행을 합치지 않고 순위와 누적합을 구하려면?\|10]] |
| 누적합 | `SELECT rental_id, SUM(fee_krw) OVER (ORDER BY started_utc, rental_id ROWS UNBOUNDED PRECEDING) AS total FROM rental` | [[DB-3부_여러_테이블에서_정확한_답_구하기#10장. 행을 합치지 않고 순위와 누적합을 구하려면?\|10]] |
| 다음 쪽 | `SELECT rental_id FROM rental WHERE (started_utc, rental_id) < ('2026-05-18 00:00:00', 'R03') ORDER BY started_utc DESC, rental_id DESC LIMIT 2` | [[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?\|18]] |
| 잠그고 읽기 | `SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R02' FOR UPDATE` | [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22]] |
| 잠긴 줄은 건너뛰기 | `SELECT rental_id FROM rental WHERE tenant_id = 'A' ORDER BY rental_id LIMIT 1 FOR UPDATE SKIP LOCKED` | [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22]] |
| 추정 계획 보기 | `EXPLAIN SELECT * FROM rental WHERE tenant_id = 'A'` | [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16]] |
| 실행하고 재기 | MySQL `EXPLAIN ANALYZE SELECT * FROM rental WHERE tenant_id = 'A'`<br>PG `EXPLAIN (ANALYZE, BUFFERS) SELECT * FROM rental WHERE tenant_id = 'A'` | [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16]] |
| 통계 새로 만들기 | MySQL `ANALYZE TABLE rental`<br>PG `ANALYZE rental` | [[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15]] |

<!-- /표 -->

`UPDATE`와 `DELETE`는 **같은 조건의 `SELECT`로 줄 수를 먼저 확인하고**, 트랜잭션 안에서 실행해요([[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]).

## 함수

### 숫자

<!-- 표:숫자 -->

| 하고 싶은 일 | 식 | 결과 |
|---|---|---|
| 소수 한 자리로 반올림 | `ROUND(1234.56, 1)` | 1234.6 |
| 백 원 단위로 반올림 | `ROUND(1250, -2)` | 1300 |
| 올림 / 내림 | `CEILING(1.2)` | 2 |
|  | `FLOOR(1.8)` | 1 |
| 정수끼리 나누기 | `7 / 2` | MySQL 3.5, PG 3 · 두 제품의 답이 달라요 |
| 나머지 | `MOD(7, 3)` | 1 |
| 0으로 나눌 때 NULL로 | `100 / NULLIF(0, 0)` | NULL |
| 둘 가운데 큰 값 | `GREATEST(3, 7)` | 7 |
| 큰 값인데 NULL이 섞임 | `GREATEST(3, NULL)` | MySQL NULL, PG 3 · 두 제품의 답이 달라요 |

<!-- /표 -->

### 문자

<!-- 표:문자 -->

| 하고 싶은 일 | 식 | 결과 |
|---|---|---|
| 이어 붙이기 | `CONCAT('R', '02')` | R02 |
| NULL과 이어 붙이기 | `CONCAT('R', NULL)` | MySQL NULL, PG R · 두 제품의 답이 달라요 |
| 글자 수 | `CHAR_LENGTH('대여소')` | 3 |
| 바이트 수 | `OCTET_LENGTH('대여소')` | 9 |
| 일부 떼기 | `SUBSTRING('R00021', 2, 5)` | 00021 |
| 앞을 0으로 채우기 | `LPAD('7', 3, '0')` | 007 |
| 바꾸기 | `REPLACE('A-17', '-', '')` | A17 |
| 구분자로 나눈 첫 조각 | MySQL `SUBSTRING_INDEX('A-17', '-', 1)`<br>PG `SPLIT_PART('A-17', '-', 1)` | A |
| 대소문자가 달라도 같은가 | `'u1' = 'U1'` | MySQL 참, PG 거짓 · MySQL은 기본 정렬 규칙 때문이에요 |
| 밑줄 자체를 찾기 | `'A_1' LIKE 'A!_%' ESCAPE '!'` | 참 |

<!-- /표 -->

### 날짜와 시각

표의 `t`는 UTC로 저장된 `2026-05-17 15:00:00`(한국 시각 5월 18일 0시), `t2`는 20분 30초 뒤예요.

<!-- 표:날짜 -->

| 하고 싶은 일 | 식 | 결과 |
|---|---|---|
| UTC를 한국 시각으로 | MySQL `CONVERT_TZ(t, '+00:00', '+09:00')`<br>PG `t AT TIME ZONE 'UTC' AT TIME ZONE 'Asia/Seoul'` | 2026-05-18 00:00:00 |
| 날짜만 | `CAST(t AS DATE)` | 2026-05-17 |
| 시만 | `EXTRACT(HOUR FROM t)` | 15 |
| 그달의 첫날 | MySQL `DATE_FORMAT(t, '%Y-%m-01')`<br>PG `CAST(DATE_TRUNC('month', t) AS DATE)` | 2026-05-01 |
| 하루 더하기 | MySQL `t + INTERVAL 1 DAY`<br>PG `t + INTERVAL '1 day'` | 2026-05-18 15:00:00 |
| 1월 31일에 한 달 더하기 | MySQL `DATE '2026-01-31' + INTERVAL 1 MONTH`<br>PG `CAST(DATE '2026-01-31' + INTERVAL '1 month' AS DATE)` | 2026-02-28 · 없는 날은 그달의 끝 날이 돼요 |
| 두 시각의 차이(초) | MySQL `TIMESTAMPDIFF(SECOND, t, t2)`<br>PG `EXTRACT(EPOCH FROM t2 - t)` | 1230 |
| 두 날짜의 차이(일) | MySQL `DATEDIFF('2026-06-01', '2026-05-18')`<br>PG `DATE '2026-06-01' - DATE '2026-05-18'` | 14 |
| 요일(월요일이 1) | MySQL `WEEKDAY('2026-05-18') + 1`<br>PG `EXTRACT(ISODOW FROM DATE '2026-05-18')` | 1 |
| 보기 좋은 모양 | MySQL `DATE_FORMAT(t, '%m/%d %H:%i')`<br>PG `TO_CHAR(t, 'MM/DD HH24:MI')` | 05/17 15:00 |

<!-- /표 -->

MySQL의 `CONVERT_TZ`에는 `'Asia/Seoul'` 같은 이름도 쓸 수 있어요. 시간대 표가 있어야 하고, 실습용 이미지에는 들어 있어요. 표가 없거나 이름이 틀리면 오류 대신 **NULL**이 나와요.

**하루를 거를 때는 열을 그대로 두고 구간으로 써요.** 열을 함수로 감싸면 인덱스로 구간을 못 잡아요([[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

```sql
-- (발췌) 한국 시각 5월 18일 하루
WHERE started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
```

### 집계

실습 A의 A 지역 대여 일곱 건에서 계산한 값이에요.

<!-- 표:집계 -->

| 하고 싶은 일 | 식 | 결과 |
|---|---|---|
| 줄 수 | `COUNT(*)` | 7 |
| 값이 있는 줄 수 | `COUNT(fee_krw)` | 6 · 타는 중인 대여는 요금이 NULL |
| 서로 다른 사람 수 | `COUNT(DISTINCT rider_id)` | 4 |
| 합계 | `SUM(fee_krw)` | 4100 |
| 평균 | `ROUND(AVG(fee_krw), 1)` | 683.3 · NULL을 뺀 수로 나눠요 |
| 조건에 맞는 줄만 세기 | MySQL `SUM(CASE WHEN fee_krw >= 1000 THEN 1 ELSE 0 END)`<br>PG `COUNT(*) FILTER (WHERE fee_krw >= 1000)` | 2 |
| 한 칸에 이어 쓰기 | MySQL `GROUP_CONCAT(DISTINCT rider_id ORDER BY rider_id)`<br>PG `STRING_AGG(DISTINCT rider_id, ',' ORDER BY rider_id)` | U1,U2,U3,U4 |

<!-- /표 -->

## 비교표

### 조인

왼쪽은 A 지역의 대여소 네 곳, 오른쪽은 대여 일곱 건이에요. 자세한 이야기는 [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]에 있어요.

<!-- 표:조인 -->

| 이름 | 남는 것 | 결과 줄 수 |
|---|---|---:|
| `INNER JOIN` | 짝이 있는 것만 | 7 |
| `LEFT JOIN` | 왼쪽은 모두, 짝이 없으면 NULL | 8 |
| `CROSS JOIN` | 모든 조합 | 28 |
| `EXISTS` | 짝이 있는 왼쪽만, 한 번씩 | 3 |
| `NOT EXISTS` | 짝이 없는 왼쪽만 | 1 |
| `FULL JOIN` | 양쪽 모두. PostgreSQL에만 있어요 | 8 |

<!-- /표 -->

줄 수가 왼쪽보다 **많아지면** 짝이 여럿인 것이고, **적어지면** 짝이 없는 줄이 빠진 것이에요. 오른쪽 표의 조건을 `WHERE`에 쓰면 `LEFT JOIN`도 `INNER JOIN`처럼 돼요.

### NULL

<!-- 표:NULL -->

| 하고 싶은 일 | 식 | 결과 |
|---|---|---|
| NULL끼리 같은가 | `NULL = NULL` | NULL |
| NULL인가 | `NULL IS NULL` | 참 |
| NULL에 더하기 | `NULL + 1` | NULL |
| 거짓과 함께 | `(1 = 0) AND (NULL = 1)` | 거짓 · 하나가 거짓이면 이미 거짓 |
| 참과 함께 | `(1 = 1) OR (NULL = 1)` | 참 · 하나가 참이면 이미 참 |
| 목록에 있나 | `1 IN (2, NULL)` | NULL |
| 목록에 없나 | `1 NOT IN (2, NULL)` | NULL · 한 줄도 안 나오는 까닭 |
| NULL이면 대신 0 | `COALESCE(NULL, 0)` | 0 |
| 같은 값이면 NULL로 | `NULLIF(0, 0)` | NULL |
| NULL도 같다고 보고 견주기 | MySQL `NULL <=> NULL`<br>PG `NULL IS NOT DISTINCT FROM NULL` | 참 |

<!-- /표 -->

`WHERE`는 **참인 줄만** 남겨요. 결과가 NULL인 줄은 거짓인 줄과 똑같이 빠져요([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]).

### 실행 계획

| 읽는 방법 | MySQL의 `type` | PostgreSQL의 노드 |
|---|---|---|
| 처음부터 끝까지 | `ALL` | `Seq Scan` |
| 인덱스를 처음부터 끝까지 | `index` | 조건(`Index Cond`)이 없는 `Index Scan` |
| 인덱스의 한 구간 | `range` | `Index Cond`가 붙은 `Index Scan` |
| 같은 값인 여러 줄 | `ref` | 위와 같아요 |
| 키로 많아야 한 줄 | `const`, 조인에서는 `eq_ref` | 위와 같아요 |
| 테이블에 안 감 | `Extra`에 `Using index` | `Index Only Scan`, `Heap Fetches`가 0에 가까움 |
| 자리를 모아 차례로 읽기 | 여러 인덱스를 합칠 때 `index_merge` | `Bitmap Heap Scan` |

| 이런 것이 보이면 | 확인할 것 |
|---|---|
| 읽은 줄은 많고 남긴 줄은 적다 | 조건이 구간을 좁혔는지. PG는 `Rows Removed by Filter`, MySQL은 `key_len` |
| 추정과 실제가 크게 다르다 | 위에 `LIMIT`이 있으면 정상. 없으면 통계([[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15장]]) |
| `loops`가 크다 | 한 번의 시간에 `loops`를 곱해요 |
| 정렬이 디스크로 넘쳤다 | PG는 `external merge Disk`, MySQL은 `Sort_merge_passes` |
| 계획은 멀쩡한데 느리다 | 잠금 대기, 왕복 횟수, 연결 대기([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?\|19장]]) |

`EXPLAIN ANALYZE`는 **문장을 정말로 실행해요.** PostgreSQL에서는 `UPDATE`나 `DELETE`의 데이터도 바뀌니, 트랜잭션 안에서 돌리고 되돌리세요. MySQL은 테이블 하나짜리 `UPDATE`와 `DELETE`를 재 주지 않아요([[DB-5부_계획을_읽고_느린_쿼리_고치기#16.7 EXPLAIN ANALYZE는 정말로 실행해요|16.7절]]).

### 격리 수준

[[DB-6부_트랜잭션과_동시성#21.10 직접 돌려서 표를 만들었어요|21.10절]]의 대본을 두 제품에서 직접 돌린 결과예요. "생겨요"는 실제로 일어난 것, "막혀요"는 이 대본에서 안 일어난 것이에요.

| 격리 수준 | 더티 리드 | 반복 불가능 읽기 | 팬텀 | 갱신 유실 | 쓰기 편향 |
|---|---|---|---|---|---|
| READ UNCOMMITTED | MySQL만 생겨요 | 생겨요 | 생겨요 | 생겨요 | 생겨요 |
| READ COMMITTED (PG 기본) | 막혀요 | 생겨요 | 생겨요 | 생겨요 | 생겨요 |
| REPEATABLE READ (MySQL 기본) | 막혀요 | 막혀요 | 막혀요 | **MySQL만 생겨요** | 생겨요 |
| SERIALIZABLE | 막혀요 | 막혀요 | 막혀요 | 막혀요 | 막혀요 |

MySQL의 SERIALIZABLE은 기다리게 하거나 교착 오류로, PostgreSQL은 40001 오류로 막아요. 그래서 **다시 하는 코드**가 함께 있어야 해요.

### 잠금

| 문장 | 그 줄을 남이 읽기 | 그 줄을 남이 바꾸기 |
|---|---|---|
| `SELECT` | 돼요 | 돼요 |
| `SELECT … FOR SHARE` | 돼요 | 기다려요 |
| `SELECT … FOR UPDATE`, `UPDATE`, `DELETE` | 그냥 읽기는 돼요. 잠그고 읽기는 기다려요 | 기다려요 |
| `ALTER TABLE` | 종류에 따라 잠깐 또는 끝까지 기다려요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24장]]) | 왼쪽과 같아요 |

MySQL의 SERIALIZABLE에서는 평범한 `SELECT`도 `FOR SHARE`처럼 잠가요. InnoDB는 구간을 잠글 때 행 사이의 빈자리도 함께 잠가요([[DB-6부_트랜잭션과_동시성#22.5 InnoDB는 지나간 줄을 모두 잠가요|22.5절]]).

| 알고 싶은 것 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 누가 누구를 막나 | `sys.innodb_lock_waits` | `pg_stat_activity`와 `pg_blocking_pids(pid)` |
| 기다리는 한도 | `innodb_lock_wait_timeout`(기본 50초) | `lock_timeout`(기본 한도 없음) |
| 한도를 넘으면 | **그 문장만** 실패, 트랜잭션은 살아 있음 | 트랜잭션이 중단됨 |
| 교착이 나면 | 1213 오류, 전체가 되돌려짐 | 40P01 오류, 트랜잭션이 중단됨 |
| 막는 연결 끊기 | `KILL 번호` | `pg_terminate_backend(번호)` |

## 두 제품에서 조용히 달라지는 것

오류가 나는 차이는 바로 알아채요. 아래는 **오류 없이** 답이나 동작이 달라요.

| 상황 | MySQL 8.4 | PostgreSQL 17 | 장 |
|---|---|---|---|
| `7 / 2` | 3.5 | 3 | [[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?\|07]] |
| `CONCAT('R', NULL)` | NULL | R | [[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05]] |
| `'u1' = 'U1'` | 참(기본 정렬 규칙) | 거짓 | [[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?\|02]] |
| 오름차순에서 NULL의 자리 | 맨 앞 | 맨 뒤 | [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?\|04]] |
| `TIMESTAMP`의 뜻 | 순간. 접속의 시간대로 바뀌어 보임 | 벽시계. 순간은 `timestamptz` | [[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?\|02]] |
| 문장이 실패한 뒤의 트랜잭션 | 살아 있음 | 중단됨. `ROLLBACK`만 가능 | [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20]] |
| 트랜잭션 안의 `CREATE`, `ALTER` | 앞의 일을 저절로 커밋 | 함께 되돌릴 수 있음 | [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20]] |
| 외래키 열의 인덱스 | 저절로 만듦 | 직접 만들어야 함 | [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14]] |
| 같은 값으로 `UPDATE` | 바뀐 줄 0 | 바뀐 줄 1 | [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06]] |

## 명령줄

| 하고 싶은 일 | `mysql` | `psql` |
|---|---|---|
| 접속 | `mysql -h 127.0.0.1 -P 13306 -u root -p dblab` | `psql -h 127.0.0.1 -p 15432 -U postgres dblab` |
| 표 목록 | `SHOW TABLES;` | `\dt` |
| 표의 구조와 인덱스 | `SHOW CREATE TABLE rental\G` | `\d rental` |
| 세로로 보기 | 문장 끝에 `\G` | `\x` |
| 버전 | `SELECT VERSION();` | `SELECT version();` |
| 접속의 시간대 | `SELECT @@session.time_zone;` | `SHOW timezone;` |
| 나가기 | `\q` | `\q` |
