---
title: 7부. 운영 중인 데이터베이스 다루기
tags: [database]
part: 7
checked: 2026-12-23
---

# 7부. 운영 중인 데이터베이스 다루기

지금까지 만든 데이터베이스는 언제든 지우고 다시 만들 수 있었어요. 실제 서비스는 그럴 수 없어요. 새벽 3시에도 누군가 자전거를 빌리고, 테이블을 바꾸는 동안에도 승인 요청이 들어오고, 서버는 예고 없이 꺼져요. 7부는 **멈출 수 없는 데이터베이스**를 바꾸고, 되살리고, 나누고, 지키는 이야기예요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24장]] | 서비스 중인 테이블을 어떻게 바꿀까? | 옛 버전과 새 버전의 앱이 함께 도는 동안 열을 바꾸는 이관안을 써요 |
| [[#25장. 커밋 직후 서버가 꺼졌다면?\|25장]] | 커밋 직후 서버가 꺼졌다면? | 무엇이 살아남는지 설명하고, 백업에서 특정 시각으로 되돌려요 |
| [[#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?\|26장]] | 읽기 서버를 늘리면 어떤 문제가 새로 생길까? | 화면마다 어디서 읽을지 정하고, 데이터를 나누는 기준을 세워요 |
| [[#27장. 한 DB를 여러 지자체가 함께 써도 될까?\|27장]] | 한 DB를 여러 지자체가 함께 써도 될까? | A 지역의 사용자가 B 지역을 볼 수 없음을 시험으로 보여요 |

이 부만 따로 읽는다면 트랜잭션과 잠금([[DB-6부_트랜잭션과_동시성|6부]]), 인덱스([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]])를 알면 돼요. 모든 실습은 이 교재가 만든 컨테이너 안에서만 해요. **여기 나오는 명령을 운영 데이터베이스에 그대로 붙여 넣지 마세요.**

---

## 24장. 서비스 중인 테이블을 어떻게 바꿀까?

**한 번에 바꾸지 않고, 새 자리를 먼저 더하고 값을 옮긴 뒤 옛 자리를 나중에 지워요. 그래야 단계마다 옛 앱도 새 앱도 계속 일하고, 잘못되면 바로 앞 단계로 돌아갈 수 있어요.**

![[DB-24_넓히고_옮기고_좁히기.svg]]

- 표를 바꾸는 명령은 **기다리는 동안에도** 뒤에 온 모두를 세워요.
- 앱은 한꺼번에 바뀌지 않으니 **옆 두 버전이 함께** 일할 수 있어야 해요.
- 많은 줄은 **나눠서** 바꾸고, 어디까지 했는지 함께 적어요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]]의 잠금과 대기, [[DB-1부_한_행의_의미와_데이터_모델링#03장. 잘못된 데이터를 처음부터 막을 수 있을까?\|03장]]의 제약조건 |
| 끝나면 할 수 있는 일 | 서비스를 멈추지 않고 열을 바꾸는 단계를 짜고, 단계마다 되돌리는 방법을 적어요 |
| 새로 나오는 말 | 메타데이터 잠금, 온라인 DDL, 확장과 축소, 백필, 업서트, 트리거 |

### 24.1 시작도 못 한 `ALTER`가 모두를 세워요

열 하나를 더하는 `ALTER TABLE`이었어요. 시험 서버에서는 0.01초였는데, 운영에서 실행하자 로그인부터 결제까지 모든 화면이 멈췄어요.

![[DB-24_ALTER가_막은_문.svg]]

A의 조회는 줄을 잠그지 않아요. 그런데도 B가 멈춘 것은, 어떤 테이블을 쓰는 동안에는 **그 구조가 바뀌면 안 되기** 때문이에요. 조회도 테이블의 구조에는 약한 잠금을 걸고, 이 잠금은 문장이 아니라 **트랜잭션이 끝날 때** 풀려요. MySQL은 **메타데이터 잠금**(metadata lock), PostgreSQL은 `ACCESS SHARE` 테이블 잠금이라고 불러요.

C는 A와 부딪힐 일이 없는데도 멈췄어요. 가장 강한 잠금을 원하는 B가 줄을 서 있으니 그 뒤에 온 사람은 B의 뒤에 서야 해요. 좁은 문 앞에서 큰 짐을 든 사람이 기다리면 빈손인 사람도 못 지나가는 것과 같아요.

> [!quote]- 원본: 세 세션이 주고받은 SQL (두 제품 모두)
>
> **두 세션 실행 결과 24-01** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT COUNT(*) FROM bike`<br>→ **3** |  |  |
> | 3 |  | `ALTER TABLE bike ADD COLUMN memo VARCHAR(20)`<br>→ ⏳ 잠금 대기 시작 |  |
> | 4 |  |  | `SELECT COUNT(*) FROM bike`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `COMMIT`<br>→ 성공 |  |  |
> | 6 |  | → 대기 끝: 0 rows affected (Records: 0  Duplicates: 0  Warnings: 0) |  |
> | 7 |  |  | → 대기 끝: **3** |
>
> **두 세션 실행 결과 24-01** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |  |
> | 2 | `SELECT COUNT(*) FROM bike`<br>→ **3** |  |  |
> | 3 |  | `ALTER TABLE bike ADD COLUMN memo VARCHAR(20)`<br>→ ⏳ 잠금 대기 시작 |  |
> | 4 |  |  | `SELECT COUNT(*) FROM bike`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `COMMIT`<br>→ COMMIT |  |  |
> | 6 |  | → 대기 끝: ALTER TABLE |  |
> | 7 |  |  | → 대기 끝: **3** |

#### 기다리는 한도를 먼저 걸어요

![[DB-24_기다리는_한도.svg]]

B가 포기하자마자 C가 풀려났어요. DDL은 조금 뒤 다시 시도하면 돼요.

**SQL: 1초만 기다리고 포기하기**

```sql
-- (발췌) MySQL
SET SESSION lock_wait_timeout = 1;
-- (발췌) PostgreSQL
SET lock_timeout = '1s';
```

**정확히 말하면** MySQL의 `lock_wait_timeout`은 [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]의 `innodb_lock_wait_timeout`과 다른 설정이에요. 줄이 아니라 **테이블 구조**를 기다리는 시간이고, 기본값이 1년(31,536,000초)이에요.

> [!quote]- 원본: 세 세션이 주고받은 SQL (PostgreSQL의 `lock_timeout`도 직접 실행)
>
> **두 세션 실행 결과 24-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT COUNT(*) FROM bike`<br>→ **3** |  |  |
> | 3 |  | `SET SESSION lock_wait_timeout = 1`<br>→ 성공 |  |
> | 4 |  | `ALTER TABLE bike ADD COLUMN memo VARCHAR(20)`<br>→ ⏳ 잠금 대기 시작 |  |
> | 5 |  |  | `SELECT COUNT(*) FROM bike`<br>→ ⏳ 잠금 대기 시작 |
> | 6 |  | → 대기 끝: **오류**: ERROR 1205 (HY000): Lock wait timeout exceeded; try restarting transaction |  |
> | 7 |  |  | → 대기 끝: **3** |
> | 8 | `COMMIT`<br>→ 성공 |  |  |
> | 9 |  | `ALTER TABLE bike ADD COLUMN memo VARCHAR(20)`<br>→ 0 rows affected (Records: 0  Duplicates: 0  Warnings: 0) |  |

### 24.2 어떤 변경은 표시만 바꾸고, 어떤 변경은 모두 다시 써요

잠금을 얻은 뒤에 걸리는 시간은 하는 일에 따라 천차만별이에요. 십만 줄짜리 `rental`의 복사본으로 시험해요. **해외 도시가 들어오면서 원화만 담던 `fee_krw`를 금액 `fee_amount`와 통화 `currency_code`로 나누려고** 해요.

![[DB-24_파일_번호.svg]]

열을 더할 때는 "이런 열이 생겼다"는 표시만 바꿔요. 옛 줄에는 새 열이 없지만 읽을 때 `NULL`로 채워 줘요. 타입을 바꾸면 테이블을 통째로 다시 써요. 억 단위의 테이블이라면 그동안 쓰기가(PostgreSQL은 읽기까지) 막혀요.

**SQL: MySQL에는 "표시만 바꿔서 못 하면 차라리 실패해라"라고 적기**

```sql
-- (발췌)
ALTER TABLE rental_mig
  ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3),
  ALGORITHM = INSTANT;
```

`ALGORITHM = INSTANT`는 몰래 무거운 방법으로 넘어가는 것을 막아 줘요. 타입 바꾸기는 `INSTANT`도 `INPLACE`도 거절됐고, 조건을 안 붙이자 십만 줄을 새로 복사했어요. 운영에서는 꼭 적으세요.

> [!quote]- SQL과 결과: MySQL에서 열 더하기와 타입 바꾸기
>
> ```sql
> -- [24-04] MySQL (성능 DB)
> DROP TABLE IF EXISTS rental_mig;
> CREATE TABLE rental_mig LIKE rental;
> INSERT INTO rental_mig SELECT * FROM rental;
> SELECT space AS file_id, total_row_versions
> FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';
> ALTER TABLE rental_mig
>   ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3),
>   ALGORITHM = INSTANT;
> SELECT space AS file_id, total_row_versions
> FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';
> ```
>
> **실행 결과 24-04** · MySQL 8.4.13에서 직접 실행
>
> ```text
> Query OK, 0 rows affected
> 경고: Note 1051: Unknown table 'dbperf.rental_mig'
> ```
>
> | file_id | total_row_versions |
> |---:|---:|
> | 1675 | 0 |
>
> | file_id | total_row_versions |
> |---:|---:|
> | 1675 | 1 |
>
> ```sql
> -- [24-06] MySQL (성능 DB) (오류 예상)
> ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INSTANT;
> ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INPLACE;
> ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT;
> SELECT space AS file_id, total_row_versions
> FROM information_schema.innodb_tables WHERE name = 'dbperf/rental_mig';
> ```
>
> **실행 결과 24-06** · MySQL 8.4.13에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INSTANT
> ERROR 1845 (0A000): ALGORITHM=INSTANT is not supported for this operation. Try
>     ALGORITHM=COPY.
>
> > ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT, ALGORITHM = INPLACE
> ERROR 1845 (0A000): ALGORITHM=INPLACE is not supported for this operation. Try
>     ALGORITHM=COPY.
>
> > ALTER TABLE rental_mig MODIFY COLUMN fee_krw BIGINT
> Query OK, 100000 rows affected (Records: 100000  Duplicates: 0  Warnings: 0)
> ```
>
> | file_id | total_row_versions |
> |---:|---:|
> | 1676 | 0 |

> [!quote]- SQL과 결과: PostgreSQL에서 열 더하기와 타입 바꾸기
>
> ```sql
> -- [24-05] PostgreSQL (성능 DB) (변동)
> DROP TABLE IF EXISTS rental_mig;
> CREATE TABLE rental_mig (LIKE rental INCLUDING ALL);
> INSERT INTO rental_mig SELECT * FROM rental;
> SELECT pg_relation_filenode('rental_mig') AS file_id;
> ALTER TABLE rental_mig
>   ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3);
> SELECT pg_relation_filenode('rental_mig') AS file_id;
> ```
>
> **실행 결과 24-05** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> DROP TABLE
> NOTICE:  table "rental_mig" does not exist, skipping
> ```
>
> | file_id |
> |---:|
> | 41247 |
>
> | file_id |
> |---:|
> | 41247 |
>
> ```sql
> -- [24-07] PostgreSQL (성능 DB) (변동)
> ALTER TABLE rental_mig ALTER COLUMN fee_krw TYPE BIGINT;
> SELECT pg_relation_filenode('rental_mig') AS file_id;
> ```
>
> **실행 결과 24-07** · PostgreSQL 17.12에서 직접 실행
>
> | file_id |
> |---:|
> | 41254 |

| 하고 싶은 일 | MySQL 8.4 (InnoDB) | PostgreSQL 17 |
|---|---|---|
| `NULL` 허용 열 추가 | 즉시(`INSTANT`) | 즉시 |
| 정해진 기본값이 있는 열 추가 | 즉시 | 즉시. 단 `gen_random_uuid()`처럼 줄마다 다른 기본값은 **다시 써요** |
| 타입 바꾸기 | 대개 **다시 써요**, 그동안 쓰기 막힘 | 대개 **다시 써요**, 그동안 읽기도 막힘. `VARCHAR` 길이 늘리기는 즉시 |
| `NOT NULL` 붙이기 | 다시 쓰지만 쓰기는 허용 | 전체를 읽어 확인. 미리 확인된 `CHECK`가 있으면 생략 |
| 인덱스 만들기 | 쓰기 허용 | `CREATE INDEX`는 쓰기 막힘, `CONCURRENTLY`는 허용 |
| 열 지우기 | 즉시 | 즉시(자리는 나중에 비워져요) |

표는 두 제품의 공식 문서를 정리한 것이고, 열 추가와 타입 변경은 위에서 직접 확인했어요. 같은 종류의 변경도 테이블의 상태에 따라 달라져요. 예를 들어 MySQL의 즉시 변경은 8.4에서 64번까지 쌓을 수 있어요. 운영과 같은 크기의 복사본에서 먼저 해 보세요.

#### PostgreSQL의 인덱스는 `CONCURRENTLY`로 만들어요

![[DB-24_인덱스_만들기.svg]]

`CREATE INDEX CONCURRENTLY`는 테이블을 두 번 훑는 대신 쓰기를 막지 않아요. 대신 규칙이 둘 있어요.

- **트랜잭션 안에서는 쓸 수 없어요.** 마이그레이션 도구는 보통 파일 하나를 트랜잭션으로 감싸니, 이 문장은 따로 떼어 "트랜잭션 없이"로 표시해야 해요.
- **도중에 실패하면 쓸모없는 인덱스**(`INVALID`)가 남아요. 지우고 다시 만들어야 해요.

**SQL: 트랜잭션 안에서 만들면 거절돼요**

```sql
-- [24-08] PostgreSQL (승인 DB) (오류 예상)
BEGIN;
CREATE INDEX CONCURRENTLY bike_state_idx ON bike (bike_state);
ROLLBACK;
```

**실행 결과 24-08** · PostgreSQL 17.12에서 직접 실행

```text
ERROR:  CREATE INDEX CONCURRENTLY cannot run inside a transaction block
(SQLSTATE 25001)
```

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 24-03** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `CREATE INDEX bike_state_idx ON bike (bike_state)`<br>→ CREATE INDEX |  |
> | 3 |  | `SELECT COUNT(*) FROM bike WHERE bike_state = 'AVAILABLE'`<br>→ **3** |
> | 4 |  | `UPDATE bike SET version_no = version_no WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `ROLLBACK`<br>→ ROLLBACK |  |
> | 6 |  | → 대기 끝: UPDATE 1 |

### 24.3 앱은 한꺼번에 바뀌지 않아요

배포하는 몇 분 동안은 **옛 버전과 새 버전의 앱이 함께** 돌아요. 문제가 생기면 옛 버전으로 돌아가기도 해요. `fee_krw`의 이름을 한 번에 바꾸면 그 순간 옛 앱의 모든 조회가 "그런 열이 없다"는 오류를 내고, 앱을 먼저 바꾸면 새 앱이 오류를 내요. 어느 순서로 해도 멈추는 시간이 생겨요.

그래서 앱도 네 번에 나눠 바꿔요.

![[DB-24_앱_버전_넷.svg]]

그림의 옆 버전끼리는 한쪽이 읽는 열을 다른 쪽도 쓰고 있어요. v1과 v2가 함께 돌아도, v2와 v3이 함께 돌아도 괜찮아요. 데이터베이스는 그 사이사이에 **넓히고, 옮기고, 좁혀요.** 확장과 축소(expand and contract)라고 불러요.

| 단계 | 데이터베이스 | 앱 | 함께 돌 때 조심할 것 | 되돌리려면 |
|---|---|---|---|---|
| **지금** | `fee_krw`만 | v1 | | |
| **넓히기** | `fee_amount`, `currency_code`를 `NULL` 허용으로 추가 | v1 그대로 | v1은 새 열을 모르고도 일해요 | 새 열을 지워요 |
| **함께 쓰기** | 그대로 (또는 트리거로 돕기) | v2 | v1이 쓴 줄은 새 열이 비어요 | v1로 되돌려도 옛 열이 맞아요 |
| **채우기** | 비어 있는 옛 줄을 나눠서 채워요(백필) | v2 | v1이 다 내려간 뒤에 끝내요 | 채운 값은 남겨 둬도 돼요 |
| **확인하기** | 다른 줄이 0건인지 보고 제약을 걸어요 | v2 | | 제약을 풀어요 |
| **읽기 바꾸기** | 그대로 | v3 | v2와 v3 모두 두 열을 써요 | v2로. 옛 열이 아직 맞아요 |
| **그만 쓰기** | 옛 열의 제약을 새 열로 옮겨요 | v4 | v3이 옛 열을 읽지 않으니 괜찮아요 | v3으로. 단, v4가 쓴 줄은 옛 열이 비어요 |
| **좁히기** | `fee_krw`를 지워요 | v4 | v3이 완전히 내려간 뒤에만 | **되돌릴 수 없어요.** 백업에서 가져와야 해요 |

**한 번에 하나만 바꾸고, 앞 단계로 돌아갈 수 있을 때만 다음으로 가요.** 되돌릴 수 없는 것은 마지막 한 단계뿐이고, 급할 이유가 없으니 며칠이나 몇 주 뒤에 해도 돼요. 이제 이 순서를 실제로 따라가요.

### 24.4 넓히기: 열 이름을 적은 `INSERT`만 살아남아요

옛 앱이 새 열을 모르는 채로 줄을 넣어요.

![[DB-24_옛_앱의_INSERT.svg]]

PostgreSQL은 모자란 값을 기본값으로 채워 넘어가지만, 열이 **중간에** 있거나 `SELECT *`의 순서에 기대는 코드라면 조용히 틀려요. `INSERT`의 열 이름을 항상 적으라는 [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]의 조언이 여기서 값을 해요.

`NOT NULL`로 추가했다면 이름을 적은 `INSERT`도 모두 실패했을 거예요. 그래서 처음에는 `NULL`을 허용해요.

> [!quote]- SQL과 결과: 옛 앱의 두 가지 `INSERT`
>
> ```sql
> -- [24-09] 공통 (성능 DB) (MySQL 오류 예상)
> INSERT INTO rental_mig (tenant_id, rental_id, station_id, rider_id,
>                         started_utc, ride_state, fee_krw)
> VALUES ('A', 'R900001', 'S1', 'U1', '2026-05-01 00:00:00', 'CLOSED', 1000);
>
> INSERT INTO rental_mig
> VALUES ('A', 'R900002', 'S1', 'U1', '2026-05-01 00:10:00', 'CLOSED', 1000);
>
> SELECT rental_id, fee_krw, fee_amount, currency_code
> FROM rental_mig WHERE rental_id >= 'R900000' ORDER BY rental_id;
> ```
>
> **실행 결과 24-09** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> ERROR 1136 (21S01): Column count doesn't match value count at row 1
> ```
>
> | rental_id | fee_krw | fee_amount | currency_code |
> |---|---:|---:|---|
> | R900001 | 1000 | NULL | NULL |
>
> PostgreSQL 17.12
>
> ```text
> INSERT 0 1
> ```
>
> | rental_id | fee_krw | fee_amount | currency_code |
> |---|---:|---:|---|
> | R900001 | 1000 | NULL | NULL |
> | R900002 | 1000 | NULL | NULL |

### 24.5 함께 쓰기: 앱이 할까, 트리거가 할까?

v2 앱은 두 열을 함께 써요. 그런데 아직 돌고 있는 v1이나, 우리가 못 고치는 배치 프로그램과 다른 팀의 도구가 쓴 줄은 새 열이 비어요. 이럴 때 **트리거**(trigger)를 써요. 줄이 들어오거나 바뀔 때 데이터베이스가 저절로 실행하는 코드예요.

![[DB-24_트리거가_채워요.svg]]

**SQL: 줄이 들어오기 직전에 새 열을 채우는 트리거 (MySQL)**

```sql
-- (발췌)
CREATE TRIGGER rental_mig_ins BEFORE INSERT ON rental_mig FOR EACH ROW
SET NEW.fee_amount = COALESCE(NEW.fee_amount, NEW.fee_krw),
    NEW.currency_code = COALESCE(NEW.currency_code,
                                 IF(NEW.fee_krw IS NULL, NULL, 'KRW'));
```

| | 트리거 | 앱 코드 |
|---|---|---|
| 좋은 점 | 누가 쓰든 빠짐없이 적용돼요 | 코드에서 보이고, 시험하고, 버전 관리하기 쉬워요 |
| 나쁜 점 | 코드에 안 보여서 "왜 값이 바뀌지?"를 찾기 어려워요. 줄마다 실행되니 대량 변경이 느려져요 | 앱을 거치지 않은 변경은 놓쳐요 |
| 알맞은 일 | 이관하는 동안의 **임시 다리**, 변경 기록 남기기 | 업무 규칙, 외부 호출, 알림 |

- 트리거에서 **외부 API를 부르거나 긴 계산을 하지 마세요.** 그 시간만큼 줄 잠금이 길어져요.
- MySQL에서는 외래키의 연쇄 동작(`ON DELETE CASCADE`)이 트리거를 깨우지 않아요.
- 이관이 끝나면 임시 트리거는 꼭 지우세요.

> [!quote]- SQL: 트리거 전체 (MySQL과 PostgreSQL)
>
> ```sql
> -- [24-10] MySQL (성능 DB)
> CREATE TRIGGER rental_mig_ins BEFORE INSERT ON rental_mig FOR EACH ROW
> SET NEW.fee_amount = COALESCE(NEW.fee_amount, NEW.fee_krw),
>     NEW.currency_code = COALESCE(NEW.currency_code,
>                                  IF(NEW.fee_krw IS NULL, NULL, 'KRW'));
>
> CREATE TRIGGER rental_mig_upd BEFORE UPDATE ON rental_mig FOR EACH ROW
> SET NEW.fee_amount = IF(NEW.fee_krw <=> OLD.fee_krw,
>                         NEW.fee_amount, NEW.fee_krw),
>     NEW.currency_code = IF(NEW.fee_krw <=> OLD.fee_krw, NEW.currency_code,
>                            IF(NEW.fee_krw IS NULL, NULL, 'KRW'));
> ```
>
> **실행 결과 24-10** · MySQL 8.4.13에서 직접 실행
>
> ```text
> > CREATE TRIGGER rental_mig_ins BEFORE INSERT ON rental_mig FOR EACH ROW SET …
> Query OK, 0 rows affected
>
> > CREATE TRIGGER rental_mig_upd BEFORE UPDATE ON rental_mig FOR EACH ROW SET …
> Query OK, 0 rows affected
> ```
>
> ```sql
> -- [24-11] PostgreSQL (성능 DB) (한 문장)
> CREATE FUNCTION rental_mig_sync() RETURNS trigger LANGUAGE plpgsql AS $$
> BEGIN
>     IF TG_OP = 'INSERT' THEN
>         NEW.fee_amount := COALESCE(NEW.fee_amount, NEW.fee_krw);
>     ELSIF NEW.fee_krw IS DISTINCT FROM OLD.fee_krw THEN
>         NEW.fee_amount := NEW.fee_krw;
>     END IF;
>     IF NEW.fee_amount IS NOT NULL AND NEW.currency_code IS NULL THEN
>         NEW.currency_code := 'KRW';
>     END IF;
>     RETURN NEW;
> END $$;
> ```
>
> ```sql
> -- [24-12] PostgreSQL (성능 DB)
> CREATE TRIGGER rental_mig_sync BEFORE INSERT OR UPDATE ON rental_mig
> FOR EACH ROW EXECUTE FUNCTION rental_mig_sync();
> ```

> [!quote]- SQL과 결과: 옛 앱이 하던 그대로 대여하고 반납하기
>
> ```sql
> -- [24-13] 공통 (성능 DB)
> INSERT INTO rental_mig (tenant_id, rental_id, station_id, rider_id,
>                         started_utc, ride_state, fee_krw)
> VALUES ('A', 'R900003', 'S1', 'U1', '2026-05-01 00:20:00', 'OPEN', NULL);
> SELECT rental_id, ride_state, fee_krw, fee_amount, currency_code
> FROM rental_mig WHERE rental_id = 'R900003';
>
> UPDATE rental_mig SET ride_state = 'CLOSED', fee_krw = 1500
> WHERE tenant_id = 'A' AND rental_id = 'R900003';
> SELECT rental_id, ride_state, fee_krw, fee_amount, currency_code
> FROM rental_mig WHERE rental_id = 'R900003';
> ```
>
> **실행 결과 24-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> | rental_id | ride_state | fee_krw | fee_amount | currency_code |
> |---|---|---:|---:|---|
> | R900003 | OPEN | NULL | NULL | NULL |
>
> ```text
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | rental_id | ride_state | fee_krw | fee_amount | currency_code |
> |---|---|---:|---:|---|
> | R900003 | CLOSED | 1500 | 1500 | KRW |

### 24.6 채우기: 십만 줄을 한 번에 바꾸지 마세요

이미 있던 줄의 새 열은 비어 있어요. 채우는 일을 **백필**(backfill)이라고 해요. `UPDATE` 한 문장이면 되지만, 그 문장이 끝날 때까지 바꾸는 줄이 모두 잠겨요. 채우는 동안 다른 연결이 계속 대여 한 건씩을 바꾸게 하고, 얼마나 기다리는지 재 봤어요.

![[DB-24_손님이_기다린_시간.svg]]

운영에서 중요한 것은 채우기가 끝나는 시각이 아니라 **손님이 기다리는 시간**이에요. 2,000줄씩 나누면 전체는 두 배쯤 걸려도 손님은 거의 눈치채지 못해요.

나누면 좋은 점이 더 있어요. 큰 트랜잭션 하나는 되돌리기 정보와 로그를 한꺼번에 쌓고([[#25장. 커밋 직후 서버가 꺼졌다면?|25장]]), 복제 서버를 뒤처지게 만들고([[#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]), 끝나기 직전에 실패하면 처음부터예요.

> [!quote]- 원본: 두 제품에서 잰 값 (`python3 _실습/tools/backfill.py mysql compare`)
>
> ```text title="_실습/results/backfill_compare.mysql.txt"
> MySQL 8.4.13
> 방법                       묶음    전체 시간    손님의 변경    가장 오래 기다림
> 한 번에 90,000줄               1      1467 ms        50번          1375 ms    (남은 줄 0)
> 나눠서 2,000줄씩               50      3074 ms       550번            32 ms    (남은 줄 0)
> ```
>
> ```text title="_실습/results/backfill_compare.pg.txt"
> PostgreSQL 17.12
> 방법                       묶음    전체 시간    손님의 변경    가장 오래 기다림
> 한 번에 90,000줄               1       945 ms        50번           811 ms    (남은 줄 0)
> 나눠서 2,000줄씩               50      2314 ms       375번            16 ms    (남은 줄 0)
> ```

#### 도중에 멈춰도 이어서 해요

나눠서 하는 작업은 언제든 멈출 수 있어요. 서버가 재시작되거나, 손님이 몰려서 우리가 멈추거나요. 그래서 **어디까지 했는지**를 적어 둬요.

![[DB-24_이어서_하기.svg]]

**SQL: 채우기와 진행 기록을 한 트랜잭션에**

```sql
-- (발췌) _실습/tools/backfill.py의 한 묶음
BEGIN;
UPDATE rental_mig SET fee_amount = fee_krw, currency_code = 'KRW'
WHERE tenant_id = 'A' AND rental_id > :last AND rental_id <= :upper
  AND fee_krw IS NOT NULL AND fee_amount IS NULL;
UPDATE migration_progress SET last_rental_id = :upper, batches = batches + 1
WHERE job_name = 'fee_amount';
COMMIT;
```

- 진행 기록을 **같은 트랜잭션**에 적는 것이 핵심이에요. 따로 적으면 "채웠는데 안 적힌" 묶음이나 "적었는데 안 채운" 묶음이 생겨요.
- `fee_amount IS NULL` 조건은 같은 묶음을 두 번 돌려도 괜찮게 해 주고, 그사이 앱이 새로 쓴 값을 덮어쓰지 않게 해 줘요.

> [!quote]- 원본: 일부러 멈추고, 도중에 되돌리고, 이어서 한 기록
>
> ```text title="_실습/results/backfill_resume.mysql.txt"
> MySQL 8.4.13
> 12묶음 뒤 멈춤      묶음 12개, 여기까지 A/R029799, 남은 줄 68400
> 묶음 도중 죽음       묶음 12개, 여기까지 A/R029799, 남은 줄 68400
> 이어서 끝냄         묶음 50개, 여기까지 B/R099999, 남은 줄 0
> 한 번 더(0묶음)     묶음 50개, 여기까지 B/R099999, 남은 줄 0
> ```

> [!tip] 묶음을 자르는 기준은 `LIMIT`이 아니라 키의 범위로
> `UPDATE … WHERE fee_amount IS NULL LIMIT 2000`도 되지만(MySQL), 뒤로 갈수록 이미 채운 줄을 건너뛰느라 점점 느려져요. [[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]의 `OFFSET`과 같은 까닭이에요. 기본키의 범위로 자르면 매번 필요한 만큼만 읽어요.

### 24.7 확인하기: 어긋난 줄이 하나라도 있으면 멈춰요

여기서는 연습이니 남은 줄을 한 번에 채우고 확인해요.

![[DB-24_어긋난_줄.svg]]

**SQL: 두 열이 어긋난 줄 세기**

```sql
-- (발췌)
SELECT COUNT(*) AS mismatches FROM rental_mig
WHERE NOT (fee_krw IS NULL AND fee_amount IS NULL AND currency_code IS NULL)
  AND NOT (fee_krw IS NOT NULL AND fee_amount IS NOT NULL
           AND fee_krw = fee_amount AND currency_code = 'KRW');
```

`WHERE fee_krw <> fee_amount`라고만 쓰면 한쪽이 `NULL`인 줄을 놓쳐요([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]).

> [!quote]- SQL과 결과: 채우고, 나눠 세고, 어긋난 줄 세기
>
> PostgreSQL에는 열 이름을 안 적은 `INSERT`로 들어온 한 줄이 더 있어요.
>
> ```sql
> -- [24-14] 공통 (성능 DB)
> UPDATE rental_mig SET fee_amount = fee_krw, currency_code = 'KRW'
> WHERE fee_krw IS NOT NULL AND fee_amount IS NULL;
>
> SELECT COUNT(*) AS all_rows,
>        SUM(CASE WHEN fee_krw IS NULL AND fee_amount IS NULL
>                  AND currency_code IS NULL THEN 1 ELSE 0 END) AS both_empty,
>        SUM(CASE WHEN fee_krw = fee_amount
>                  AND currency_code = 'KRW' THEN 1 ELSE 0 END) AS both_same
> FROM rental_mig;
>
> SELECT COUNT(*) AS mismatches FROM rental_mig
> WHERE NOT (fee_krw IS NULL AND fee_amount IS NULL AND currency_code IS NULL)
>   AND NOT (fee_krw IS NOT NULL AND fee_amount IS NOT NULL
>            AND fee_krw = fee_amount AND currency_code = 'KRW');
> ```
>
> **실행 결과 24-14** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> Query OK, 90001 rows affected (Rows matched: 90001  Changed: 90001  Warnings: 0)
> ```
>
> | all_rows | both_empty | both_same |
> |---:|---:|---:|
> | 100002 | 10000 | 90002 |
>
> | mismatches |
> |---:|
> | 0 |
>
> PostgreSQL 17.12
>
> ```text
> UPDATE 90002
> ```
>
> | all_rows | both_empty | both_same |
> |---:|---:|---:|
> | 100003 | 10000 | 90003 |
>
> | mismatches |
> |---:|
> | 0 |

#### 앞으로도 어긋나지 않게 제약을 걸어요

![[DB-24_제약을_나눠_걸기.svg]]

`NOT VALID`는 있던 줄을 보지 않으니 바로 끝나요. 그다음 `VALIDATE`가 있던 줄을 훑는데, 이때는 다른 사람의 읽기와 쓰기를 막지 않는 약한 잠금을 써요.

**SQL: 걸기 먼저, 확인은 나중에 (PostgreSQL)**

```sql
-- (발췌)
ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
CHECK ( … ) NOT VALID;
ALTER TABLE rental_mig VALIDATE CONSTRAINT rental_mig_fee_ck;
```

**MySQL은 이렇게 나눌 수 없어요.** 가볍게 추가하는 `INPLACE`를 거절했고, 결국 십만 줄을 복사했어요. 큰 테이블이라면 온라인 변경 도구로 하거나([[#24.10 실무로 넓히기|24.10절]]), 앱의 검사와 매일 도는 확인 쿼리로 대신할지 저울질해야 해요.

> [!quote]- SQL과 결과: 두 제품에서 `CHECK` 걸기
>
> ```sql
> -- [24-15] PostgreSQL (성능 DB)
> ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
> CHECK ((ride_state = 'OPEN'
>         AND fee_amount IS NULL AND currency_code IS NULL)
>     OR (ride_state = 'CLOSED' AND fee_amount >= 0
>         AND fee_amount IS NOT NULL AND currency_code IS NOT NULL)) NOT VALID;
> SELECT conname, convalidated FROM pg_constraint
> WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
> ALTER TABLE rental_mig VALIDATE CONSTRAINT rental_mig_fee_ck;
> SELECT conname, convalidated FROM pg_constraint
> WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
> ```
>
> **실행 결과 24-15** · PostgreSQL 17.12에서 직접 실행
>
> | conname | convalidated |
> |---|---|
> | rental_check | t |
> | rental_mig_fee_ck | f |
>
> | conname | convalidated |
> |---|---|
> | rental_check | t |
> | rental_mig_fee_ck | t |
>
> ```sql
> -- [24-16] MySQL (성능 DB) (오류 예상)
> ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
> CHECK ((ride_state = 'OPEN'
>         AND fee_amount IS NULL AND currency_code IS NULL)
>     OR (ride_state = 'CLOSED' AND fee_amount >= 0
>         AND fee_amount IS NOT NULL AND currency_code IS NOT NULL)),
> ALGORITHM = INPLACE;
> ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck
> CHECK ((ride_state = 'OPEN'
>         AND fee_amount IS NULL AND currency_code IS NULL)
>     OR (ride_state = 'CLOSED' AND fee_amount >= 0
>         AND fee_amount IS NOT NULL AND currency_code IS NOT NULL));
> ```
>
> **실행 결과 24-16** · MySQL 8.4.13에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck CHECK ((ride_state …
> ERROR 1845 (0A000): ALGORITHM=INPLACE is not supported for this operation. Try
>     ALGORITHM=COPY.
>
> > ALTER TABLE rental_mig ADD CONSTRAINT rental_mig_fee_ck CHECK ((ride_state …
> Query OK, 100002 rows affected (Records: 100002  Duplicates: 0  Warnings: 0)
> ```

### 24.8 좁히기: 지울 때 규칙도 함께 사라질 수 있어요

모든 앱이 새 열만 쓴다는 것을 확인하고 옛 열을 지워요. 두 제품의 반응이 정반대예요.

![[DB-24_열과_함께_사라진_규칙.svg]]

사라진 제약에는 "진행 중이면 요금이 없고, 끝났으면 요금이 있다"는 규칙이 들어 있었어요. 새 제약을 미리 걸어 두지 않았다면 규칙이 통째로 사라졌을 거예요. **옛 열을 그만 쓰는 단계에서 제약을 새 열로 옮기는** 까닭이에요.

열을 지우기 전에 누가 아직 쓰는지 확인하세요. 뷰, 배치, 통계 팀의 쿼리는 앱 저장소를 검색해도 안 나와요. MySQL은 `performance_schema`의 문장 요약, PostgreSQL은 `pg_stat_statements`에서 옛 열 이름이 나오는 쿼리를 찾아볼 수 있어요.

> [!quote]- SQL과 결과: 트리거와 옛 열 지우기
>
> ```sql
> -- [24-17] MySQL (성능 DB) (오류 예상)
> DROP TRIGGER rental_mig_ins;
> DROP TRIGGER rental_mig_upd;
> ALTER TABLE rental_mig DROP COLUMN fee_krw;
> SELECT constraint_name FROM information_schema.table_constraints
> WHERE table_schema = 'dbperf' AND table_name = 'rental_mig'
>   AND constraint_type = 'CHECK'
> ORDER BY constraint_name;
> ```
>
> **실행 결과 24-17** · MySQL 8.4.13에서 직접 실행
>
> ```text
> ERROR 3959 (HY000): Check constraint 'rental_mig_chk_1' uses column 'fee_krw',
>     hence column cannot be dropped or renamed.
> ```
>
> | CONSTRAINT_NAME |
> |---|
> | rental_mig_chk_1 |
> | rental_mig_fee_ck |
>
> ```sql
> -- [24-18] PostgreSQL (성능 DB)
> DROP TRIGGER rental_mig_sync ON rental_mig;
> DROP FUNCTION rental_mig_sync();
> SELECT conname FROM pg_constraint
> WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
> ALTER TABLE rental_mig DROP COLUMN fee_krw;
> SELECT conname FROM pg_constraint
> WHERE conrelid = 'rental_mig'::regclass AND contype = 'c' ORDER BY conname;
> ```
>
> **실행 결과 24-18** · PostgreSQL 17.12에서 직접 실행
>
> | conname |
> |---|
> | rental_check |
> | rental_mig_fee_ck |
>
> | conname |
> |---|
> | rental_mig_fee_ck |
>
> 연습이 끝났으니 복사본을 지워요.
>
> ```sql
> -- [24-19] 공통 (성능 DB)
> DROP TABLE rental_mig;
> ```

### 24.9 있으면 바꾸고 없으면 넣는 일은 한 문장으로 해요

집계표를 채우다 보면 "오늘 줄이 있으면 갱신, 없으면 추가"가 필요해요. 조회하고 나눠서 하면 그 틈에 다른 요청이 먼저 넣을 수 있어요([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]). 한 문장으로 하는 것을 **업서트**(upsert, update와 insert를 합친 말)라고 해요.

![[DB-24_업서트.svg]]

MySQL의 2는 두 줄이 아니라 **있던 한 줄을 바꿨다**는 뜻이고, 0은 값이 같아서 바꿀 것이 없었다는 뜻이에요.

`rentals = rentals + 1`처럼 **더하는** 업서트는 재시도하면 두 번 더해져요. **다시 계산한 값으로 바꾸는** 모양이 안전해요.

**SQL: 오늘의 대여 수를 다시 계산한 값으로**

```sql
-- (발췌) MySQL
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new
ON DUPLICATE KEY UPDATE rentals = new.rentals;

-- (발췌) PostgreSQL
INSERT INTO daily_count VALUES ('A', '2026-05-18', 6)
ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
```

| | MySQL `ON DUPLICATE KEY UPDATE` | PostgreSQL `ON CONFLICT … DO UPDATE` |
|---|---|---|
| 어느 유니크와 부딪힌 것인지 | 고를 수 없어요. 유니크가 여럿이면 엉뚱한 줄을 바꿀 수 있어요 | `ON CONFLICT (열…)`로 지정해요 |
| 새로 넣으려던 값 | `AS new`로 이름을 붙여요. 옛 방식 `VALUES(열)`은 폐기 예정이에요 | `excluded` |

> [!quote]- SQL과 결과: 같은 날짜를 세 번 업서트하기
>
> ```sql
> -- [24-20] MySQL
> CREATE TABLE daily_count (
>     tenant_id VARCHAR(8), business_date DATE, rentals INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, business_date));
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 5) AS new
> ON DUPLICATE KEY UPDATE rentals = new.rentals;
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new
> ON DUPLICATE KEY UPDATE rentals = new.rentals;
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new
> ON DUPLICATE KEY UPDATE rentals = new.rentals;
> SELECT * FROM daily_count;
> DROP TABLE daily_count;
> ```
>
> **실행 결과 24-20** · MySQL 8.4.13에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > CREATE TABLE daily_count ( tenant_id VARCHAR(8), business_date DATE, rental …
> Query OK, 0 rows affected
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 5) AS new ON DUPLICATE K …
> Query OK, 1 row affected
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new ON DUPLICATE K …
> Query OK, 2 rows affected
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) AS new ON DUPLICATE K …
> Query OK, 0 rows affected
> ```
>
> | tenant_id | business_date | rentals |
> |---|---|---:|
> | A | 2026-05-18 | 6 |
>
> ```text
> > DROP TABLE daily_count
> Query OK, 0 rows affected
> ```
>
> ```sql
> -- [24-21] PostgreSQL
> CREATE TABLE daily_count (
>     tenant_id VARCHAR(8), business_date DATE, rentals INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, business_date));
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 5)
> ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 6)
> ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
> INSERT INTO daily_count VALUES ('A', '2026-05-18', 6)
> ON CONFLICT (tenant_id, business_date) DO UPDATE SET rentals = excluded.rentals;
> SELECT * FROM daily_count;
> DROP TABLE daily_count;
> ```
>
> **실행 결과 24-21** · PostgreSQL 17.12에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > CREATE TABLE daily_count ( tenant_id VARCHAR(8), business_date DATE, rental …
> CREATE TABLE
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 5) ON CONFLICT (tenant_i …
> INSERT 0 1
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) ON CONFLICT (tenant_i …
> INSERT 0 1
>
> > INSERT INTO daily_count VALUES ('A', '2026-05-18', 6) ON CONFLICT (tenant_i …
> INSERT 0 1
> ```
>
> | tenant_id | business_date | rentals |
> |---|---|---:|
> | A | 2026-05-18 | 6 |
>
> ```text
> > DROP TABLE daily_count
> DROP TABLE
> ```

#### 틀려 보기: `INSERT IGNORE`는 중복만 무시하지 않아요

"이미 있으면 그냥 넘어가"를 MySQL에서 `INSERT IGNORE`로 쓰는 경우가 많아요. 중복이 아니라 **잘못된 데이터**를 넣어 봐요.

![[DB-24_IGNORE가_넘긴_것.svg]]

MySQL은 외래키 위반과 `CHECK` 위반까지 **경고로 낮추고 넘어갔어요.** 오류가 없으니 앱은 결제가 저장된 줄 알아요. PostgreSQL의 `DO NOTHING`이 넘기는 것은 중복뿐이에요.

MySQL에서 중복만 넘기고 싶으면 `ON DUPLICATE KEY UPDATE attempt_id = payment_attempt.attempt_id`처럼 "바꾸는 것이 없는 업서트"를 쓰거나, 그냥 넣고 1062 오류만 골라 처리하세요.

> [!quote]- SQL과 결과: 없는 대여의 결제와 없는 상태값
>
> ```sql
> -- [24-22] MySQL
> INSERT IGNORE INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1000);
> INSERT IGNORE INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000);
> SELECT COUNT(*) AS saved FROM payment_attempt WHERE attempt_id IN ('P98', 'P99');
> ```
>
> **실행 결과 24-22** · MySQL 8.4.13에서 직접 실행
>
> ```text
> > INSERT IGNORE INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1 …
> Query OK, 0 rows affected
> 경고: Warning 1452: Cannot add or update a child row: a foreign key constraint fails (`dblab`.`payment_attempt`, CONSTRAINT `payment_attempt_ibfk_1` FOREIGN KEY (`tenant_id`, `rental_id`) REFERENCES `rental` (`tenant_id`, `rental_id`))
>
> > INSERT IGNORE INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000)
> Query OK, 0 rows affected
> 경고: Warning 3819: Check constraint 'payment_attempt_chk_1' is violated.
> ```
>
> | saved |
> |---:|
> | 0 |
>
> ```sql
> -- [24-23] PostgreSQL (오류 예상)
> INSERT INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1000)
> ON CONFLICT DO NOTHING;
> INSERT INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000)
> ON CONFLICT DO NOTHING;
> ```
>
> **실행 결과 24-23** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> > INSERT INTO payment_attempt VALUES ('A', 'P98', 'R99', 'CAPTURED', 1000) ON …
> ERROR:  insert or update on table "payment_attempt" violates foreign key
>     constraint "payment_attempt_tenant_id_rental_id_fkey"
> DETAIL:  Key (tenant_id, rental_id)=(A, R99) is not present in table "rental".
> (SQLSTATE 23503)
>
> > INSERT INTO payment_attempt VALUES ('A', 'P99', 'R02', 'DONE', 1000) ON CON …
> ERROR:  new row for relation "payment_attempt" violates check constraint
>     "payment_attempt_pay_state_check"
> DETAIL:  Failing row contains (A, P99, R02, DONE, 1000).
> (SQLSTATE 23514)
> ```

### 24.10 실무로 넓히기

- **구조의 변경도 코드처럼 관리해요.** 변경마다 번호가 붙은 파일을 만들고, 어느 데이터베이스가 몇 번까지 적용됐는지를 표에 적어 둬요. Flyway나 Liquibase가 이 일을 해요(위키의 [[Flyway_길라잡이]]에서 자세히 다뤄요). 한 번 적용한 파일은 고치지 않고 새 번호로 더해요.
- **구조 변경과 데이터 변경을 나누세요.** 백필을 마이그레이션 파일에 넣으면 앱이 시작될 때 몇십 분을 기다려요. 백필은 멈추고 이어 할 수 있는 별도의 작업으로 돌려요.
- **MySQL에서 무거운 변경을 피할 수 없다면** `gh-ost`나 `pt-online-schema-change` 같은 도구를 살펴보세요. 새 테이블을 만들어 조금씩 옮기고 마지막에 이름을 바꿔치기해요. 이 장에서 손으로 한 일을 테이블 단위로 해 주는 셈이에요. 이 교재에서 직접 실행하지는 않았어요.
- **대량 삭제도 같은 방법이에요.** 키의 범위로 나눠 지우고, 사이사이 쉬고, 복제 지연을 보며 속도를 조절해요. 날짜로 통째로 지울 데이터라면 처음부터 파티션으로 나누는 편이 나아요([[#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]).
- **DDL을 실행하기 전 확인할 것.** 오래 열린 트랜잭션이 있나([[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]의 조회), 기다리는 한도를 걸었나, MySQL이라면 `ALGORITHM`과 `LOCK`을 적었나, 디스크에 테이블 하나를 더 둘 자리가 있나, 되돌리는 문장을 준비했나.

### 24.11 직접 해 보기

- **세 가지 변경 나누기.** PostgreSQL에서 "즉시 끝남, 전체를 읽음, 전체를 다시 씀" 중 무엇인지 고르고, 서비스 중에 안전하게 하는 순서를 적으세요.
    - `rental`에 `memo VARCHAR(100)` 더하기
    - `rental.rider_id`를 `VARCHAR(24)`에서 `VARCHAR(40)`으로 늘리기
    - `rental`에 `public_id UUID NOT NULL DEFAULT gen_random_uuid()` 더하기
- **세 번째 상태값 더하기.** `bike.bike_state`에 `MAINTENANCE`(점검 중)를 더하려 해요. 지금은 `CHECK (bike_state IN ('AVAILABLE', 'HELD'))`가 있어요. 옛 앱의 지도 화면에는 `if (state == "AVAILABLE") 초록 else 회색` 코드가, 반납 배치에는 "`HELD`가 아니면 `AVAILABLE`로 간주"하는 코드가 있어요. 어떤 순서로 무엇을 배포하나요?
- **"전부 다시 채우면 되죠."** 백필 도중에 동료가 `fee_amount`의 값이 이상한 줄이 있다며 `fee_amount IS NULL` 조건을 빼려 해요. 무엇이 위험한가요?

> [!success]- 해설: 줄마다 값이 다른 기본값만 전체를 다시 써요
>
> | 변경 | 결과 | 안전하게 하려면 |
> |---|---|---|
> | `memo` 더하기 | 즉시 | `lock_timeout`만 걸고 실행해요 |
> | `VARCHAR` 길이 늘리기 | 즉시 | 같아요. `VARCHAR(8)`을 `VARCHAR(30)`으로 바꿨을 때 파일 번호가 그대로인 것을 직접 확인했어요 |
> | `gen_random_uuid()` 기본값 | **전체를 다시 써요** (파일 번호가 바뀌는 것을 확인) | 아래처럼 나눠요 |
>
> 1. `ADD COLUMN public_id UUID`로 빈 열을 더해요.
> 2. `ALTER COLUMN public_id SET DEFAULT gen_random_uuid()`로 새 줄부터 채워요.
> 3. 옛 줄을 묶음으로 채워요.
> 4. `CHECK (public_id IS NOT NULL) NOT VALID`를 걸고 `VALIDATE`해요.
> 5. `SET NOT NULL`을 해요. 확인된 `CHECK`가 있어 다시 훑지 않아요.
> 6. 필요하면 `CREATE UNIQUE INDEX CONCURRENTLY`를 해요.

> [!success]- 해설: 읽을 줄 알게 한 다음에 써요
> 열이 아니라 **값의 종류**를 넓히는 이관이에요. 옛 앱이 새 값을 만나면 어떻게 되는지가 먼저예요. 지도는 회색으로 보이니 괜찮지만, 반납 배치는 점검 중인 자전거를 빌릴 수 있게 만들어 버려요.
>
> 1. **읽는 쪽부터 고쳐요.** 배치를 "`HELD`일 때만 `AVAILABLE`로" 바꾸고, 모르는 값은 건드리지 않게 해서 배포해요.
> 2. 옛 버전이 모두 내려간 것을 확인해요.
> 3. `CHECK`를 세 값으로 넓혀요. PostgreSQL이라면 새 제약을 `NOT VALID`로 걸고 `VALIDATE`한 뒤 옛 제약을 지워요.
> 4. 그다음에 `MAINTENANCE`를 **쓰는** 기능을 켜요.
>
> **되돌리려면** 새 값을 쓰는 기능부터 끄고, 점검 중인 자전거를 정리한 뒤 `CHECK`를 좁혀요.

> [!success]- 해설: 그사이 새 앱이 쓴 값을 덮어써요
> 예를 들어 새 앱(v2, v3)이 달러 요금을 `fee_amount`에 넣기 시작했다면 원화 값으로 바꿔 버려요. 이상한 줄만 조건으로 골라 원인을 먼저 보고, 그 줄만 고치세요.
>
> ```sql
> -- (발췌)
> WHERE fee_krw IS NOT NULL AND fee_amount <> fee_krw AND currency_code = 'KRW'
> ```

**맞았는지 판정하는 법.** 이관안의 단계마다 "이때 돌고 있는 앱 버전은 무엇과 무엇인가", "여기서 되돌리려면"의 두 칸이 비어 있지 않으면 돼요.

더 풀어 보기: [[DB_연습문제#문제 33. 오래된 줄을 나눠 지우기|문제 33]]

### 24.12 복습하고 넘어가기

**핵심 세 문장**

1. DDL이 위험한 것은 걸리는 시간보다 **기다리면서 뒤에 온 모두를 세우는 것**이에요. 한도를 걸고 실행하세요.
2. 구조 변경은 넓히고, 함께 쓰고, 채우고, 확인하고, 읽기를 바꾸고, 좁히는 순서로 해요. 옆 버전의 앱과 항상 함께 돌 수 있어야 해요.
3. 대량 변경은 키의 범위로 나누고, 진행 기록을 같은 트랜잭션에 적어서 멈춰도 이어 할 수 있게 해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "온라인 DDL이니 아무도 안 막는다" | 시작하거나 끝날 때 잠깐 강한 잠금이 필요하고, 그걸 기다리는 동안 뒤가 막혀요 |
| "시험 서버에서 0.01초였으니 안전하다" | 시험 서버에는 오래 열린 트랜잭션이 없었을 뿐이에요 |
| "한 번에 바꾸는 게 더 빠르니 낫다" | 전체 시간은 짧아도 손님이 그 시간을 다 기다려요 |
| "`INSERT IGNORE`는 중복을 무시한다" | 외래키와 `CHECK` 위반, 잘못된 값까지 경고로 낮춰요 |

**면접 질문.** "1억 건짜리 테이블의 열 이름을 서비스 중단 없이 바꾸려면 어떻게 하나요?" 이어지는 질문: "그 도중에 새 버전을 롤백해야 하면요?" 모범 답변은 [[DB_면접_문제집#면접 24. 1억 건짜리 테이블의 열 이름을 서비스 중단 없이 바꾸려면 어떻게 하나요?|면접 24]]에 있어요.

**근거.** MySQL 8.4 [Online DDL Operations](https://dev.mysql.com/doc/refman/8.4/en/innodb-online-ddl-operations.html), [Online DDL Performance and Concurrency](https://dev.mysql.com/doc/refman/8.4/en/innodb-online-ddl-performance.html), [Metadata Locking](https://dev.mysql.com/doc/refman/8.4/en/metadata-locking.html), [INSERT … ON DUPLICATE KEY UPDATE](https://dev.mysql.com/doc/refman/8.4/en/insert-on-duplicate.html), [INSERT의 IGNORE](https://dev.mysql.com/doc/refman/8.4/en/insert.html), [CREATE TRIGGER](https://dev.mysql.com/doc/refman/8.4/en/create-trigger.html)와 PostgreSQL 17 [ALTER TABLE](https://www.postgresql.org/docs/17/sql-altertable.html), [CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html), [INSERT의 ON CONFLICT](https://www.postgresql.org/docs/17/sql-insert.html)를 확인했어요. 기다린 시간은 이 교재의 컨테이너에서 한 번씩 잰 값이라 환경에 따라 달라요. 비율과 방향만 보세요.

**다음 장으로.** 지우는 단계는 되돌릴 수 없다고 했어요. 실수로 지웠다면요? 서버가 커밋 직후에 꺼졌다면요? [[#25장. 커밋 직후 서버가 꺼졌다면?|25장]]에서 일부러 꺼 보고, 백업에서 되살려 봐요.

---

## 25장. 커밋 직후 서버가 꺼졌다면?

**"저장했다"는 답을 받은 것은 남아요. 데이터베이스가 바뀐 내용을 디스크의 기록장에 먼저 적고 나서 답하기 때문이에요. 다시 켜지면 그 기록을 읽어 되살리고, 아직 확정하지 않은 변경은 없던 일로 만들어요.**

![[DB-25_남는_것과_사라지는_것.svg]]

- 커밋은 테이블 파일이 아니라 **로그가 디스크에 닿는 것**을 기다려요.
- 로그는 서버가 죽는 일만 막아요. **실수로 지운 것**은 백업이 있어야 해요.
- 백업은 **되살려서 내용을 비교해야** 끝난 거예요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]]의 페이지와 버퍼, [[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]]의 옛 버전 |
| 끝나면 할 수 있는 일 | 서버가 죽었을 때 무엇이 남는지 설명하고, 백업과 로그로 사고 직전까지 되돌린 뒤 내용을 확인해요 |
| 새로 나오는 말 | redo 로그, WAL, 체크포인트, undo 로그, 바이너리 로그, purge, 논리·물리 백업, 시점 복구, RPO, RTO |

### 25.1 일부러 죽여 봐요

"결제가 완료되었습니다" 화면을 보고 떠난 1초 뒤에 데이터베이스 서버가 죽었다면요? 이 실험만을 위한 컨테이너를 새로 만들어서, 한 연결은 줄 하나를 **커밋**하고, 다른 연결은 그 줄을 고치고 900줄을 더 넣은 채 **커밋하지 않고** 있게 했어요. 그 상태에서 서버를 강제로 죽여요(`docker kill -s KILL`, 정리할 틈을 주지 않아요).

결과는 위의 첫 그림이에요. 두 제품 모두 커밋한 줄은 남았고, 고치던 줄도 `커밋함`으로 돌아왔고, 커밋하지 않은 901개의 변경(고친 줄 하나와 넣은 900줄)은 하나도 남지 않았어요. 하지만 다시 켜는 동안 두 제품이 한 일은 꽤 달라요.

**명령: 서버를 죽이고 다시 켜 보기**

```bash
cd _실습
python3 tools/crash_lab.py mysql fate
python3 tools/crash_lab.py pg fate
```

> [!quote]- 원본: 두 서버가 다시 켜지며 남긴 기록
>
> ```text title="_실습/results/crash_fate.mysql.txt"
> MySQL 8.4.13
> 끄기 전, 다른 연결이 보는 note: [('1', '커밋함')]
> 끄기 전, 커밋하지 않은 연결이 보는 줄 수: [('901',)]
> --- 서버를 죽이고 다시 켬. 서버가 남긴 기록 ---
> 13:27:31.387 The latest found checkpoint is at lsn = 29475342 in redo log file ./#innodb_redo/#ib_redo8.
> 13:27:31.388 Database was not shutdown normally!
> 13:27:31.457 Doing recovery: scanned up to log sequence number 29619914
> 13:27:31.472 Applying a batch of 79 redo log records ...
> 13:27:32.119 1 transaction(s) which must be rolled back or cleaned up in total 901 row operations to undo
> 13:27:32.247 Rolling back trx with id 1813, 901 rows to undo
> 13:27:32.251 Rollback of trx with id 1813 completed
> 13:27:32.339 /usr/sbin/mysqld: ready for connections. Version: '8.4.13'
> --- 다시 켠 뒤 ---
> note: [('1', '커밋함')]
> ```
>
> ```text title="_실습/results/crash_fate.pg.txt"
> PostgreSQL 17.12
> 끄기 전, 다른 연결이 보는 note: [('1', '커밋함')]
> 끄기 전, 커밋하지 않은 연결이 보는 줄 수: [('901',)]
> --- 서버를 죽이고 다시 켬. 서버가 남긴 기록 ---
> 13:27:39.667 database system was not properly shut down; automatic recovery in progress
> 13:27:39.669 redo starts at 0/15017E0
> 13:27:39.682 redo done at 0/195DF78 system usage: CPU: user: 0.00 s, system: 0.00 s, elapsed: 0.01 s
> 13:27:39.705 database system is ready to accept connections
> --- 다시 켠 뒤 ---
> note: [('1', '커밋함')]
> 테이블 파일 속 (산 줄, 죽은 줄): ('1', '720')
> VACUUM 뒤        (산 줄, 죽은 줄): ('1', '0')
> ```

### 25.2 데이터보다 로그를 먼저 써요

커밋할 때마다 고친 페이지를 모두 디스크의 제자리에 쓰면 너무 느려요. 한 줄을 고쳐도 테이블 페이지 하나, 인덱스마다 페이지 하나씩, 8KB나 16KB를 여기저기에 써야 하니까요([[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?|13장]]). 대신 **무엇을 어떻게 바꿨는지**를 짧게 적은 기록을 파일 끝에 이어 써요.

![[DB-25_급한_길과_느긋한_길.svg]]

서버가 죽으면 메모리는 사라지지만 로그가 있으니 다시 만들 수 있어요. 이 방법을 **로그 먼저 쓰기**(write-ahead logging, WAL)라고 해요.

**정확히 말하면** 규칙은 하나예요. **바뀐 페이지를 디스크에 쓰기 전에, 그 변경을 적은 로그가 먼저 디스크에 있어야 한다.** 커밋은 "내 로그가 디스크에 닿았다"를 확인한 뒤에 성공이라고 답해요.

은행 창구에 비유하면, 손님이 올 때마다 금고의 장부를 꺼내 고치는 대신 **전표를 한 장 쓰고 바로 도장을 찍어 주는** 셈이에요. 장부는 한가할 때 전표를 보고 정리하고요. 비유와 다른 점도 있어요. 데이터베이스의 로그에는 커밋하지 않은 변경도 함께 적혀요. 그래서 다시 켤 때 "어디까지가 커밋인가"를 가려야 해요.

#### 적는 양이 훨씬 적어요

![[DB-25_로그의_양.svg]]

바뀐 내용만 적으면 페이지 하나보다 훨씬 작아요. 처음 고칠 때만 큰 것은, **체크포인트 뒤에 처음 고치는 페이지**를 통째로 로그에 적기(full page image) 때문이에요. 페이지를 쓰다가 전원이 나갈 때를 위한 대비예요.

> [!quote]- SQL과 결과: PostgreSQL에서 같은 줄을 두 번 고치고 로그의 양 보기
>
> 결과의 `fpi=3`이 통째로 적은 페이지 수예요.
>
> ```sql
> -- [25-01] PostgreSQL (성능 DB)
> CREATE TABLE ride_copy (LIKE rental INCLUDING ALL);
> INSERT INTO ride_copy SELECT * FROM rental;
> CHECKPOINT;
> EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF, SUMMARY OFF)
> UPDATE ride_copy SET fee_krw = 1500
> WHERE tenant_id = 'A' AND rental_id = 'R000001';
> EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF, SUMMARY OFF)
> UPDATE ride_copy SET fee_krw = 1600
> WHERE tenant_id = 'A' AND rental_id = 'R000001';
> DROP TABLE ride_copy;
> ```
>
> **실행 결과 25-01** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Update on ride_copy (actual rows=0 loops=1)
>   WAL: records=3 fpi=3 bytes=23873
>   ->  Index Scan using ride_copy_pkey on ride_copy (actual rows=1 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((rental_id)::text = 'R000001'::text))
> ```
>
> ```text
> Update on ride_copy (actual rows=0 loops=1)
>   WAL: records=4 bytes=292
>   ->  Index Scan using ride_copy_pkey on ride_copy (actual rows=1 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((rental_id)::text = 'R000001'::text))
>         WAL: records=1 bytes=56
> ```

> [!note]- 더 깊이: 페이지를 쓰다가 전원이 나가면요?
> 16KB짜리 페이지를 쓰는 도중에 전원이 나가면 앞쪽 4KB만 새 내용이고 나머지는 옛 내용인 **찢어진 페이지**가 생길 수 있어요. 로그에는 "이 페이지의 100번째 자리에 이렇게 써라"라고 적혀 있는데, 바탕이 되는 페이지가 깨졌으니 적용할 수가 없어요. 두 제품의 대비책이 달라요.
>
> - **MySQL**은 페이지를 제자리에 쓰기 전에 **doublewrite 버퍼**라는 다른 자리에 먼저 써요. 제자리의 페이지가 깨졌으면 거기서 온전한 사본을 가져와요.
> - **PostgreSQL**은 체크포인트 뒤 처음 고치는 페이지를 **통째로 로그에** 적어요. 그래서 체크포인트가 너무 잦으면 로그의 양이 크게 늘어요.
>
> 저장 장치가 페이지 전체를 한 번에 쓰는 것을 보장한다면 끌 수도 있지만, 확실히 아는 것이 아니라면 건드리지 마세요.

#### 로그의 이름은 제품마다 달라요

![[DB-25_로그의_이름.svg]]

PostgreSQL에는 undo 로그가 없어요. 옛 버전이 테이블 안에 그대로 남아 있으니까요([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]). MySQL은 엔진(InnoDB)과 서버가 층으로 나뉘어 있어서 로그도 층마다 있어요. 그래서 커밋할 때 redo 로그와 바이너리 로그가 어긋나지 않게 맞추는 절차(내부 2단계 커밋)가 하나 더 들어가요.

| 이름 | 무엇을 적나 | 언제 쓰나 |
|---|---|---|
| **redo 로그** (MySQL InnoDB) | 페이지를 어떻게 바꿨는지 | 커밋 때 디스크까지 |
| **undo 로그** (MySQL InnoDB) | 바꾸기 **전**으로 되돌리는 정보 | 바꿀 때마다 |
| **바이너리 로그** (MySQL 서버) | 커밋한 변경의 내용 | 커밋 때 |
| **WAL** (PostgreSQL) | 페이지를 어떻게 바꿨는지 | 커밋 때 디스크까지 |

### 25.3 다시 켤 때는 마지막 체크포인트부터 읽어요

로그를 처음부터 다 읽으면 다시 켜는 데 며칠이 걸릴 수도 있어요. 그래서 데이터베이스는 가끔 "여기까지의 변경은 모두 데이터 파일에 써 두었다"는 지점을 만들어요. 이것이 **체크포인트**(checkpoint)예요.

![[DB-25_다시_켤_때.svg]]

다시 적용할 때는 **커밋 여부를 따지지 않아요.** 커밋하지 않은 것을 없애는 방법이 달라요.

- **MySQL**은 undo 로그를 보고 하나씩 되돌려요. 접속은 먼저 받아 주고 되돌리기는 뒤에서 하기도 해요. 그래서 몇천만 줄을 바꾸던 트랜잭션이 죽으면, 다시 켠 뒤에도 한참 바빠요.
- **PostgreSQL**은 되돌리지 않아요. 그 트랜잭션의 번호가 커밋 목록에 없으니 그 줄들은 **아무에게도 보이지 않을** 뿐이고, 나중에 `VACUUM`이 치워요. 901개가 아니라 720개인 것은, 커밋하지 않아서 로그의 끝부분이 아직 디스크에 닿지 않았기 때문이에요. 닿지 않은 변경은 되살릴 필요도 없어요.

#### 지금 죽으면 얼마나 읽어야 할까요?

로그 안의 위치를 **LSN**(log sequence number)이라고 불러요. 지금 위치에서 마지막 체크포인트를 빼면, 다시 켤 때 읽어야 할 로그의 양이 나와요.

**SQL: 다시 읽어야 할 로그의 양 (PostgreSQL)**

```sql
-- [25-03] PostgreSQL (변동)
SELECT pg_current_wal_insert_lsn() AS log_now,
       redo_lsn AS last_checkpoint,
       pg_wal_lsn_diff(pg_current_wal_insert_lsn(), redo_lsn) AS bytes_to_redo
FROM pg_control_checkpoint();
```

**실행 결과 25-03** · PostgreSQL 17.12에서 직접 실행

| log_now | last_checkpoint | bytes_to_redo |
|---|---|---:|
| 1/401E0C40 | 1/3FD958B8 | 4502408 |

이 값이 클수록 다시 켜는 데 오래 걸려요. 그렇다고 체크포인트를 자주 하면 페이지를 자주 써야 해서 평소가 느려져요. 이 균형을 정하는 설정은 쓰기가 많은 서비스라면 가장 먼저 살펴보는 값이에요.

- **MySQL**: `innodb_redo_log_capacity` (기본값 100MB)
- **PostgreSQL**: `max_wal_size`(기본값 1GB)와 `checkpoint_timeout`(기본값 5분)

> [!quote]- SQL과 결과: MySQL에서 같은 값 보기
>
> ```sql
> -- [25-02] MySQL (변동)
> SELECT storage_engines->>'$.InnoDB.LSN' AS log_now,
>        storage_engines->>'$.InnoDB.LSN_checkpoint' AS last_checkpoint,
>        storage_engines->>'$.InnoDB.LSN'
>          - storage_engines->>'$.InnoDB.LSN_checkpoint' AS bytes_to_redo
> FROM performance_schema.log_status;
> ```
>
> **실행 결과 25-02** · MySQL 8.4.13에서 직접 실행
>
> | log_now | last_checkpoint | bytes_to_redo |
> |---|---|---:|
> | 2241108213 | 2240945494 | 162719 |

### 25.4 "저장했어요"라는 답을 느슨하게 할 수도 있어요

커밋마다 디스크까지 쓰는 일은 느려요. 그래서 두 제품 모두 이 약속을 **느슨하게 하는 설정**이 있어요. 손님 하나가 1, 2, 3…을 한 줄씩 커밋하며 "저장했다"는 답을 받은 마지막 번호를 기억하게 하고, 서버를 죽인 뒤 다시 켜서 견줬어요. 설정마다 세 번씩 했어요.

![[DB-25_빠르기와_잊은_커밋.svg]]

사라진 것은 **늘 끝부분**이고 중간이 비지는 않았어요. 데이터가 깨진 것도 아니에요. 최근 일부를 잊은 것뿐이에요.

| 설정 | 커밋이 "성공"이라고 답하는 때 | DB 프로그램만 죽으면 | 전원이 나가면 (공식 문서) |
|---|---|---|---|
| MySQL `innodb_flush_log_at_trx_commit=1` (기본) | redo 로그가 디스크에 닿은 뒤 | 남아요 | 남아요 |
| MySQL `=2` | 운영체제에 넘긴 뒤 | 남아요 (실험에서 0건) | 최근 1초쯤 잃을 수 있어요 |
| MySQL `=0` (그림의 "풀면") | 메모리에만 적고 바로 | 잃을 수 있어요 | 최근 1초쯤 잃을 수 있어요 |
| PostgreSQL `synchronous_commit=on` (기본) | WAL이 디스크에 닿은 뒤 | 남아요 | 남아요 |
| PostgreSQL `=off` (그림의 "풀면") | 메모리에만 적고 바로 | 잃을 수 있어요 | 잃을 수 있어요 |

> [!warning] 이 실험이 보여 주지 않는 것
> - `docker kill`은 DB 프로그램만 죽여요. 운영체제가 살아 있어서, 운영체제에 넘긴 내용은 결국 디스크에 써져요. 그래서 MySQL의 `=2`가 안전해 **보여요.** 전원이 나가는 경우는 직접 끊어 본 것이 아니라 공식 문서의 설명이에요.
> - MySQL의 `=2`와 `=0`은 바이너리 로그의 `sync_binlog`도 0으로 풀고 실험했어요. 하나만 풀면 남은 쪽의 디스크 쓰기 때문에 차이가 덜 보여요.
> - MySQL 문서는 설정이 1이어도 디스크나 운영체제가 "썼다"고 거짓으로 답하면 보장할 수 없다고 경고해요.

> [!quote]- 원본: 설정마다 잊은 커밋 (`python3 tools/crash_lab.py mysql loss`, `… pg loss`)
>
> ```text title="_실습/results/crash_loss.mysql.txt"
> MySQL 8.4.13
> 설정 | 손님이 "저장했다"는 답을 받은 마지막 번호 | 다시 켠 뒤 남은 마지막 번호 | 사라진 커밋
> flush_log=1, sync_binlog=1 (기본값) | 1656 | 1656 | 0
> flush_log=1, sync_binlog=1 (기본값) | 1780 | 1780 | 0
> flush_log=1, sync_binlog=1 (기본값) | 1596 | 1596 | 0
> flush_log=2, sync_binlog=0 | 5205 | 5205 | 0
> flush_log=2, sync_binlog=0 | 4433 | 4433 | 0
> flush_log=2, sync_binlog=0 | 5604 | 5604 | 0
> flush_log=0, sync_binlog=0 | 5808 | 5807 | 1
> flush_log=0, sync_binlog=0 | 4985 | 4982 | 3
> flush_log=0, sync_binlog=0 | 5887 | 5885 | 2
> ```
>
> ```text title="_실습/results/crash_loss.pg.txt"
> PostgreSQL 17.12
> 설정 | 손님이 "저장했다"는 답을 받은 마지막 번호 | 다시 켠 뒤 남은 마지막 번호 | 사라진 커밋
> synchronous_commit=on (기본값) | 3417 | 3417 | 0
> synchronous_commit=on (기본값) | 3303 | 3303 | 0
> synchronous_commit=on (기본값) | 3386 | 3386 | 0
> synchronous_commit=off | 9909 | 8913 | 996
> synchronous_commit=off | 10458 | 9880 | 578
> synchronous_commit=off | 11056 | 10933 | 123
> ```

#### 풀기 전에, 손님이 여럿일 때도 재 보세요

![[DB-25_그룹_커밋.svg]]

이것을 그룹 커밋이라고 해요. 버스를 한 명 태우고 보내는 대신 정류장에 있는 사람을 다 태우는 셈이에요. 손님 한 명으로 잰 숫자만 보고 설정부터 풀지 마세요.

> [!quote]- 원본: 커밋 속도 (5초씩 한 번, `… speed`)
>
> PostgreSQL에서 연결 16개의 `off`가 1개일 때보다 느린 것은 손님 역할을 한 파이썬 프로그램이 먼저 지쳤기 때문으로 보여요. 이 숫자는 서버의 한계가 아니에요.
>
> ```text title="_실습/results/crash_speed.mysql.txt"
> MySQL 8.4.13
> 설정 | 연결 1개 (커밋/초) | 연결 16개 (커밋/초)
> flush_log=1, sync_binlog=1 (기본값) | 1,154 | 6,877
> flush_log=2, sync_binlog=0 | 3,855 | 9,108
> flush_log=0, sync_binlog=0 | 4,431 | 10,869
> ```
>
> ```text title="_실습/results/crash_speed.pg.txt"
> PostgreSQL 17.12
> 설정 | 연결 1개 (커밋/초) | 연결 16개 (커밋/초)
> synchronous_commit=on (기본값) | 2,088 | 4,357
> synchronous_commit=off | 6,150 | 4,965
> ```

**언제 풀어도 될까요?** 기준은 "사라졌을 때 누가 곤란한가"예요. 결제와 승인은 풀면 안 돼요. 화면 조회 기록처럼 잃어도 되는 것은 풀 만해요.

- PostgreSQL은 `SET LOCAL synchronous_commit = off`로 **트랜잭션마다** 고를 수 있어요. 같은 서버에서 결제는 단단하게 두고 조회 기록만 느슨하게 할 수 있어요.
- MySQL의 설정은 서버 전체에 걸려요.
- PostgreSQL의 `fsync = off`는 전혀 다른 이야기예요. 최근을 잃는 정도가 아니라 **데이터 자체가 깨질 수 있어요.** 잃어도 되는 실험용 서버가 아니면 쓰지 마세요.

### 25.5 옛 버전은 아무도 안 볼 때만 치워요

로그가 새 내용을 지킨다면, 옛 내용은 누가 치울까요? 두 제품 모두 바꾸기 전의 줄을 얼마간 남겨요. 읽고 있는 사람이 있을 수 있으니까요([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]). **아무도 볼 일이 없어지면** MySQL은 **purge** 스레드가 undo 로그를, PostgreSQL은 `VACUUM`이 테이블 안의 죽은 줄을 치워요.

![[DB-25_청소를_막는_조회.svg]]

A가 한 일은 조회 하나뿐이에요. 줄을 잠그지도 않았고 아무도 막지 않았어요. 그런데도 **서버 전체의 청소를 세웠어요.** 몇 시간짜리 통계 조회나 백업이 돌 때도 같은 일이 생겨요. MySQL에서도 A가 끝나야 아직 못 치운 undo의 길이(`history_len`)가 2에서 0이 됐어요.

PostgreSQL은 autovacuum이 뒤에서 알아서 돌려요. 기본값으로는 죽은 줄이 50개와 테이블의 20%를 합친 수를 넘으면 시작해요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 25-01** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN ISOLATION LEVEL REPEATABLE READ`<br>→ BEGIN |  |
> | 2 | `SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ **500** |  |
> | 3 |  | `UPDATE rental SET fee_krw = fee_krw + 100 WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ UPDATE 1 |
> | 4 |  | `UPDATE rental SET fee_krw = fee_krw + 100 WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ UPDATE 1 |
> | 5 |  | `VACUUM rental`<br>→ VACUUM |
> | 6 |  | `SELECT tuple_count, dead_tuple_count FROM pgstattuple('rental')`<br>→ (tuple_count, dead_tuple_count)<br>8, 2 |
> | 7 | `SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ **500** |  |
> | 8 | `COMMIT`<br>→ COMMIT |  |
> | 9 |  | `VACUUM rental`<br>→ VACUUM |
> | 10 |  | `SELECT tuple_count, dead_tuple_count FROM pgstattuple('rental')`<br>→ (tuple_count, dead_tuple_count)<br>8, 0 |
>
> MySQL은 평소에 치운 것을 몇 번에 한 번씩 모아서 반영해요. 바로 보이도록 실습에서는 `innodb_purge_rseg_truncate_frequency`를 1로 낮췄어요.
>
> **두 세션 실행 결과 25-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `SELECT count AS history_len FROM information_schema.innodb_metrics WHERE name = 'trx_rseg_history_len'`<br>→ **0** |
> | 2 | `START TRANSACTION WITH CONSISTENT SNAPSHOT`<br>→ 성공 |  |
> | 3 | `SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ **500** |  |
> | 4 |  | `UPDATE rental SET fee_krw = fee_krw + 100 WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ 1 row affected |
> | 5 |  | `UPDATE rental SET fee_krw = fee_krw + 100 WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ 1 row affected |
> | 6 |  | `DO SLEEP(2)`<br>→ 성공 |
> | 7 |  | `SELECT count AS history_len FROM information_schema.innodb_metrics WHERE name = 'trx_rseg_history_len'`<br>→ **2** |
> | 8 | `SELECT fee_krw FROM rental WHERE tenant_id = 'A' AND rental_id = 'R04'`<br>→ **500** |  |
> | 9 | `COMMIT`<br>→ 성공 |  |
> | 10 |  | `DO SLEEP(2)`<br>→ 성공 |
> | 11 |  | `SELECT count AS history_len FROM information_schema.innodb_metrics WHERE name = 'trx_rseg_history_len'`<br>→ **0** |

> [!note]- 더 깊이: PostgreSQL의 청소를 끄면 안 되는 까닭 하나 더
> PostgreSQL의 트랜잭션 번호는 32비트라 약 42억 개를 돌려 써요. 아주 오래된 줄에 "이미 옛날에 커밋됨" 표시를 해 두지 않으면 번호가 한 바퀴 돌았을 때 과거가 미래로 보여요(트랜잭션 ID 겹침, wraparound). `VACUUM`이 이 표시도 해요. 그래서 autovacuum을 꺼 두어도 한계가 가까워지면 강제로 돌고, 그마저 막히면 새 쓰기를 거부해요. 오래 열린 트랜잭션은 이 표시도 막아요.

#### 치워도 파일은 줄지 않아요

10만 줄에서 72,000줄을 지웠어요.

![[DB-25_파일의_크기.svg]]

빈자리는 운영체제에 돌려주지 않고 다음에 들어올 줄이 써요. PostgreSQL에서 72,000줄을 다시 넣어도 파일이 커지지 않았어요. 늘 비슷한 양이 들고 나는 테이블이라면 이게 맞는 동작이에요. **한 번 크게 지우고 다시 채울 일이 없을 때만** 파일을 새로 써서 줄여요.

- PostgreSQL의 `VACUUM FULL`은 그동안 조회까지 막아요.
- MySQL의 `OPTIMIZE TABLE`은 테이블을 새로 만드는 온라인 DDL이라 잠깐씩만 막지만 디스크가 더 필요해요.

> [!quote]- SQL과 결과: 지우고, 치우고, 파일 크기 재기
>
> ```sql
> -- [25-04] PostgreSQL (성능 DB)
> CREATE TABLE ride_copy (LIKE rental INCLUDING ALL);
> INSERT INTO ride_copy SELECT * FROM rental;
> SELECT pg_relation_size('ride_copy') AS before_delete;
> DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
> VACUUM ride_copy;
> SELECT pg_relation_size('ride_copy') AS after_vacuum;
> INSERT INTO ride_copy
> SELECT * FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
> SELECT pg_relation_size('ride_copy') AS after_refill;
> DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
> VACUUM FULL ride_copy;
> SELECT pg_relation_size('ride_copy') AS after_vacuum_full;
> DROP TABLE ride_copy;
> ```
>
> **실행 결과 25-04** · PostgreSQL 17.12에서 직접 실행
>
> | before_delete |
> |---:|
> | 7577600 |
>
> ```text
> > DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> DELETE 72000
> ```
>
> | after_vacuum |
> |---:|
> | 7577600 |
>
> | after_refill |
> |---:|
> | 7577600 |
>
> ```text
> > DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> DELETE 72000
> ```
>
> | after_vacuum_full |
> |---:|
> | 2064384 |
>
> ```sql
> -- [25-05] MySQL (성능 DB)
> CREATE TABLE ride_copy LIKE rental;
> INSERT INTO ride_copy SELECT * FROM rental;
> SELECT file_size AS before_delete
> FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
> DELETE FROM ride_copy WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
> DO SLEEP(2);
> SELECT file_size AS after_delete
> FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
> OPTIMIZE TABLE ride_copy;
> SELECT file_size AS after_optimize
> FROM information_schema.innodb_tablespaces WHERE name = 'dbperf/ride_copy';
> DROP TABLE ride_copy;
> ```
>
> **실행 결과 25-05** · MySQL 8.4.13에서 직접 실행
>
> | before_delete |
> |---:|
> | 16777216 |
>
> ```text
> Query OK, 72000 rows affected
> ```
>
> | after_delete |
> |---:|
> | 16777216 |
>
> | Table | Op | Msg_type | Msg_text |
> |---|---|---|---|
> | dbperf.ride_copy | optimize | note | Table does not support optimize, doing recreate + analyze instead |
> | dbperf.ride_copy | optimize | status | OK |
>
> | after_optimize |
> |---:|
> | 9437184 |

### 25.6 로그가 지켜 주지 못하는 일은 백업이 맡아요

로그는 **서버가 갑자기 죽는 일**을 막아 줘요. 이런 일은 못 막아요.

- 사람이 `WHERE`를 잘못 써서 지운 줄. 데이터베이스 눈에는 정상 커밋이라, 로그가 충실하게 "지웠다"를 지켜요.
- 디스크가 통째로 고장 나는 일. 로그도 같은 디스크에 있었다면 함께 사라져요.
- 복제 서버도 답이 아니에요. 잘못 지운 `DELETE`도 몇 밀리초 만에 그대로 복제돼요.

그래서 **다른 곳에 둔 백업**이 필요해요. 얼마나 자주, 어떻게 할지는 기술이 아니라 두 개의 질문으로 정해요.

![[DB-25_RPO와_RTO.svg]]

- **RPO**(recovery point objective): 사고가 나면 **몇 분치의 데이터**를 잃어도 되나요?
- **RTO**(recovery time objective): 서비스가 **몇 분 동안** 멈춰도 되나요?

하루 한 번 백업만 한다면 RPO는 최대 24시간이에요. 백업 사이의 로그까지 다른 곳에 옮겨 둔다면 로그를 옮기는 간격까지 줄어들어요.

| | 논리 백업 | 물리 백업 |
|---|---|---|
| 담는 것 | 테이블을 다시 만드는 SQL이나 값 | 데이터 파일을 그대로 복사한 것 |
| 도구 | `mysqldump`, MySQL Shell의 덤프, `pg_dump` | `pg_basebackup`, 디스크 스냅숏, MySQL Enterprise Backup이나 Percona XtraBackup |
| 되살리는 시간 | 줄을 모두 다시 넣고 인덱스를 다시 만들어 오래 걸려요 | 파일을 복사하고 로그를 적용해요. 큰 데이터에서 훨씬 빨라요 |
| 다른 버전, 다른 CPU로 | 옮길 수 있어요 | 대체로 못 옮겨요 |
| 테이블 하나만 | 쉬워요 | 보통 서버 전체를 되살린 뒤 꺼내요 |
| 로그를 이어 붙여 시점 복구 | MySQL은 바이너리 로그를 이어 붙일 수 있어요. PostgreSQL의 `pg_dump`는 안 돼요 | 돼요 |

### 25.7 백업만 되살리면 그 뒤의 일이 사라져요

실습 A의 데이터를 담은 '운영' 서버를 새로 만들고, 백업하고, 사고를 내고, **다른 서버에** 되살려요. 평소의 실습 DB는 건드리지 않아요. 사고는 이래요. 실패한 결제 시도를 정리하려다 `FAILED` 자리에 `CAPTURED`를 적어서 성공한 결제 7건을 모두 지웠고, 그걸 모른 채 1건이 더 들어왔어요.

![[DB-25_백업만_되살리면.svg]]

복원은 0.1초 남짓에 끝났고 오류도 없었어요. 하지만 백업 뒤에 들어온 **대여 2건과 결제 2건이 없어요.** 하루 한 번 백업이면 하루치가 이렇게 사라져요.

**명령: 백업, 사고, 복구를 차례로 해 보기**

```bash
cd _실습
./recovery.sh mysql
./recovery.sh pg
```

아래 명령에서 `$LIVE`는 운영 서버, `$REST`는 되살릴 서버의 컨테이너 이름이에요. `my`와 `binlog`는 `mysql`과 `mysqlbinlog`를 불러 주는 짧은 함수예요(`_실습/recovery.sh`).

**명령: MySQL의 전체 백업**

```bash title="_실습/recovery.sh#my-backup"
docker exec -e MYSQL_PWD=lab $LIVE sh -c \
  'mysqldump -uroot --single-transaction --source-data=2 \
     --routines --triggers --events dblab > /backup/full.sql'
docker exec $LIVE grep -m1 'CHANGE REPLICATION SOURCE' /backup/full.sql
```

- `--single-transaction`은 스냅숏 하나에서 모든 테이블을 읽어요. 그동안 다른 사람의 쓰기를 막지 않으면서도 **모든 테이블이 같은 순간**의 모습이 돼요. InnoDB에서만 통하고, 도는 동안 `ALTER TABLE` 같은 구조 변경은 하면 안 돼요.
- `--source-data=2`는 그 순간의 바이너리 로그 위치를 주석으로 적어 줘요. **나중에 로그를 어디서부터 이어 붙일지** 알려 주는 표시라서, 이게 없으면 시점 복구가 아주 어려워져요.
- `--routines`와 `--events`는 따로 적지 않으면 빠져요. 되살린 뒤에야 알게 되는 흔한 실수예요.

> [!quote]- 원본: MySQL에서 백업하고, 사고를 내고, 백업만 되살린 기록
>
> ```text title="_실습/results/recovery/mysql_1.txt"
> ■ 1. 전체 백업을 떠요 (mysqldump)
> -- CHANGE REPLICATION SOURCE TO SOURCE_LOG_FILE='binlog.000002', SOURCE_LOG_POS=3329;
> ```
>
> ```text title="_실습/results/recovery/mysql_2.txt"
> ■ 2. 백업 뒤에도 업무는 계속돼요. 대여 2건, 결제 2건이 들어와요
>    성공한 결제 7건, 12200원
> ```
>
> ```text title="_실습/results/recovery/mysql_3.txt"
> ■ 3. 사고: 실패한 결제 시도를 지우려다 FAILED 자리에 CAPTURED를 적었어요
>    DELETE FROM payment_attempt WHERE pay_state = 'CAPTURED'
>    성공한 결제 0건, 0원
>    사고를 모른 채 대여 1건, 결제 1건이 더 들어와요
>    성공한 결제 1건, 900원
> ```
>
> ```text title="_실습/results/recovery/mysql_5.txt"
> ■ 5. 다른 서버에 백업만 되살려 봐요
>    (0.139초 걸림)
>    성공한 결제 5건, 10200원
>    사고 직전(왼쪽)과 비교:
>    다름:
>      왼쪽에만  A R09 S1 U4 2026-05-18 05:00:00 CLOSED 1300
>      왼쪽에만  B R03 S1 U2 2026-05-18 05:10:00 CLOSED 700
>      왼쪽에만  A P06 R09 CAPTURED 1300
>      왼쪽에만  B P03 R03 CAPTURED 700
> ```

**어떻게 비교했을까요?** 건수만 세지 않았어요. 테이블마다 모든 줄을 기본 키 순서로 꺼내 파일로 만들고, 사고 직전에 만들어 둔 파일과 `diff`로 견줬어요. 큰 테이블이라면 구간마다 건수와 합계, 해시를 견줘요. **"복원 명령이 성공했다"는 확인이 아니에요.**

### 25.8 로그를 이어 붙이면 사고 직전까지 갈 수 있어요

백업 뒤의 변경은 로그에 있어요. 백업을 되살린 다음 로그를 **사고 직전까지만** 이어서 적용해요. 이걸 **시점 복구**(point-in-time recovery, PITR)라고 해요.

![[DB-25_사고_직전까지.svg]]

두 제품 모두 **모든 표의 모든 줄이 사고 직전과 같아졌어요.** 백업에 없던 결제 2건도 돌아왔고요.

| | 백업만 되살림 | 백업 + 로그 (시점 복구) |
|---|---|---|
| 백업 뒤 들어온 대여 2건, 결제 2건 | 사라짐 | 살아남 |
| 잘못 지운 결제 | 백업에 있던 5건만 돌아옴 | 7건 모두 돌아옴 |
| 필요한 것 | 백업 파일 | 백업 파일, 그 뒤의 **빠짐없는** 로그, 로그를 이어 붙일 위치 |

걸린 시간은 두 경우 모두 1초 미만인데, 데이터가 작아서 짧을 뿐이에요. 실제로는 백업의 크기와 적용할 로그의 양에 따라 몇 시간이 되기도 해요. 여러분의 데이터로 재 봐야 RTO를 말할 수 있어요.

#### MySQL: 바이너리 로그에서 사고의 위치를 찾아요

`mysqlbinlog --verbose`가 로그를 사람이 읽을 수 있게 풀어 줘요. `DELETE` 7줄이 든 트랜잭션이 시작하는 위치를 찾고, 백업 위치에서 거기까지만 적용해요.

**명령: 백업 위치에서 사고 직전까지만 적용하기**

```bash title="_실습/recovery.sh#my-pitr"
time binlog --start-position="$POS" --stop-position="$STOP" \
  "/backup/$FILE" | my $REST
```

시각으로 자르는 `--stop-datetime`도 있지만, MySQL 문서는 위치를 **찾을 때만** 시각을 쓰고 적용할 때는 위치를 쓰라고 권해요. 같은 1초 안에 정상 커밋과 사고가 함께 있을 수 있으니까요.

> [!quote]- 원본: 사고의 위치를 찾고 적용한 기록
>
> ```bash title="_실습/recovery.sh#my-find"
> my $LIVE -e 'FLUSH BINARY LOGS'
> docker exec $LIVE sh -c 'cp /var/lib/mysql/binlog.[0-9]* /backup/'
> LINE=$(docker exec $LIVE grep -m1 'CHANGE REPLICATION SOURCE' /backup/full.sql)
> FILE=$(sed "s/.*LOG_FILE='\([^']*\)'.*/\1/" <<< "$LINE")
> POS=$(sed 's/.*LOG_POS=\([0-9]*\).*/\1/' <<< "$LINE")
> binlog --start-position="$POS" --base64-output=DECODE-ROWS --verbose \
>   "/backup/$FILE" > "$OUT/binlog.txt"
> ```
>
> ```text title="_실습/results/recovery/mysql_4.txt"
> ■ 4. 바이너리 로그를 안전한 곳에 복사하고, 사고가 어디 적혔는지 찾아요
>       1 ### INSERT INTO `dblab`.`rental`
>       1 ### INSERT INTO `dblab`.`payment_attempt`
>       1 ### INSERT INTO `dblab`.`rental`
>       1 ### INSERT INTO `dblab`.`payment_attempt`
>       7 ### DELETE FROM `dblab`.`payment_attempt`
>       1 ### INSERT INTO `dblab`.`rental`
>       1 ### INSERT INTO `dblab`.`payment_attempt`
>    백업 위치 binlog.000002 3329, 사고 트랜잭션 4724 부터 5113 앞까지
> ```
>
> ```text title="_실습/results/recovery/mysql_6.txt"
> ■ 6. 바이너리 로그를 사고 직전까지 이어서 적용해요 (시점 복구)
>    (0.286초 걸림)
>    성공한 결제 7건, 12200원
>    사고 직전(왼쪽)과 비교:
>    같음: 모든 표의 모든 줄이 일치해요 (23줄)
> ```

> [!tip] `mysqlbinlog`가 없다면
> MySQL의 공식 컨테이너 이미지에는 `mysqlbinlog`가 들어 있지 않아요. 그래서 실습에서는 이 도구만 담은 작은 이미지를 따로 만들었어요(`_실습/recovery/Dockerfile`). 운영에서 쓰는 이미지에 필요한 도구가 있는지는 **사고가 나기 전에** 확인해 두세요.

#### PostgreSQL: 물리 백업에 WAL을 이어 붙여요

WAL 파일이 하나 찰 때마다 다른 곳에 복사하도록 미리 켜 둬야 해요. `archive_command`의 `%p`가 원본의 경로, `%f`가 파일 이름이에요. 이미 같은 이름이 있으면 덮어쓰지 않고 실패하게 했어요.

**명령: WAL을 다른 곳에 모으도록 켜기**

```bash title="_실습/recovery.sh#pg-archive"
docker run -d --name $LIVE \
  -e POSTGRES_PASSWORD=lab -v $VOL:/backup postgres:17 \
  -c archive_mode=on \
  -c 'archive_command=test ! -f /backup/wal/%f && cp %p /backup/wal/%f' \
  > /dev/null
```

**명령: 사고 트랜잭션 직전까지 적용하고 서비스 시작하기**

```bash title="_실습/recovery.sh#pg-pitr"
docker run -d --name $REST -v $VOL:/backup:ro --entrypoint bash postgres:17 -c "
  cp -r /backup/base/. /var/lib/postgresql/data/
  touch /var/lib/postgresql/data/recovery.signal
  chown -R postgres:postgres /var/lib/postgresql/data
  chmod 700 /var/lib/postgresql/data
  exec gosu postgres postgres \
    -c restore_command='cp /backup/wal/%f %p' \
    -c recovery_target_xid=$BAD \
    -c recovery_target_inclusive=off \
    -c recovery_target_action=promote" > /dev/null
time wait_pg $REST
```

`recovery.signal` 파일이 있으면 PostgreSQL은 복구 모드로 켜져요. `restore_command`로 보관한 WAL을 하나씩 가져와 적용하다가, 목표 직전에 멈추고(`recovery_target_inclusive=off`), 서비스를 시작해요(`promote`). 시각으로 정하려면 `recovery_target_time`을 써요.

> [!quote]- 원본: 백업을 뜨고, WAL에서 사고를 찾고, 적용한 기록
>
> `pg_dump`로 만든 백업만 되살렸을 때는 MySQL과 똑같이 4줄이 모자랐어요.
>
> ```bash title="_실습/recovery.sh#pg-backup"
> docker exec -u postgres $LIVE \
>   pg_basebackup -D /backup/base --checkpoint=fast -X stream
> docker exec -u postgres $LIVE pg_dump -Fc -f /backup/dblab.dump dblab
> ```
>
> ```bash title="_실습/recovery.sh#pg-find"
> LAST=$(pgx $LIVE -At -c 'SELECT pg_walfile_name(pg_switch_wal())')
> until docker exec $LIVE test -f "/backup/wal/$LAST"; do sleep 0.2; done
> docker exec $LIVE \
>   pg_waldump --path=/backup/wal --rmgr=Heap --rmgr=Transaction "$LAST" \
>   > "$OUT/wal.txt" 2> /dev/null || true
> ```
>
> ```text title="_실습/results/recovery/pg_4.txt"
> ■ 4. 쓰던 WAL 파일을 보관소로 넘기고, 사고가 어디 적혔는지 찾아요
>    Heap tx: 747, lsn: 0/030009D0, desc: DELETE xmax: 747, off: 2, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000A08, desc: DELETE xmax: 747, off: 3, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000A40, desc: DELETE xmax: 747, off: 4, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000A78, desc: DELETE xmax: 747, off: 5, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000AB0, desc: DELETE xmax: 747, off: 6, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000AE8, desc: DELETE xmax: 747, off: 7, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Heap tx: 747, lsn: 0/03000B20, desc: DELETE xmax: 747, off: 8, infobits: [KEYS_UPDATED], flags: 0x00, blkref #0: rel 1663/16384/16401 blk 0
>    Transaction tx: 747, lsn: 0/03000B58, desc: COMMIT 2026-12-23 13:39:04.943719 UTC
>    Transaction tx: 748, lsn: 0/03000D20, desc: COMMIT 2026-12-23 13:39:05.181232 UTC
>    사고 트랜잭션 번호: 747
> ```
>
> ```text title="_실습/results/recovery/pg_6.txt"
> ■ 6. 기본 백업에 WAL을 사고 직전까지 이어서 적용해요 (시점 복구)
>    (0.752초 걸림)
>    13:39:08.606 restored log file "000000010000000000000002" from archive
>    13:39:08.620 starting point-in-time recovery to XID 747
>    13:39:08.630 restored log file "000000010000000000000003" from archive
>    13:39:08.643 recovery stopping before commit of transaction 747, time 2026-12-23 13:39:04.943719+00
>    13:39:08.649 restored log file "000000010000000000000003" from archive
>    13:39:08.669 selected new timeline ID: 2
>    성공한 결제 7건, 12200원
>    사고 직전(왼쪽)과 비교:
>    같음: 모든 표의 모든 줄이 일치해요 (23줄)
> ```

### 25.9 운영에는 지워진 줄만 되돌려 넣어요

되살린 서버를 그대로 운영으로 바꿔 끼우면 사고 **뒤에** 들어온 결제 1건이 사라져요. 사고를 늦게 알수록 그 양이 커져요.

![[DB-25_지워진_줄만.svg]]

사고 직전과 견주면 다른 것은 **사고 뒤에 들어온 정상 업무 두 줄뿐**이에요. PostgreSQL에서는 `COPY`로 꺼낸 줄을 임시 테이블에 넣고 `ON CONFLICT DO NOTHING`으로 옮겼고, 결과가 같았어요.

**명령: 되살린 서버에서 꺼내 운영에 넣기 (MySQL)**

```bash title="_실습/recovery.sh#my-repair"
docker exec -e MYSQL_PWD=lab $REST mysqldump -uroot \
  --no-create-info --skip-triggers --insert-ignore \
  --where="pay_state = 'CAPTURED'" dblab payment_attempt | my $LIVE dblab
```

- **넣은 뒤 꼭 비교하세요.** `INSERT IGNORE`는 이미 있는 줄을 건드리지 않으려고 썼지만, 중복이 아닌 다른 오류까지 숨겨요([[#24.9 있으면 바꾸고 없으면 넣는 일은 한 문장으로 해요|24.9절]]).
- **지워진 뒤에 고쳐진 줄이 있다면** 되살린 값이 새 값보다 옛날 것일 수 있어요. 그때는 한 줄씩 견줘서 정해요.

> [!quote]- 원본: 되돌려 넣고 비교한 기록
>
> ```text title="_실습/results/recovery/mysql_7.txt"
> ■ 7. 지워진 줄만 운영에 되돌려 넣어요. 사고 뒤에 들어온 업무는 그대로 둬요
>    성공한 결제 8건, 13100원
>    사고 직전(왼쪽)과 지금 운영(오른쪽) 비교:
>    다름:
>      오른쪽에만  A R10 S2 U5 2026-05-18 06:00:00 CLOSED 900
>      오른쪽에만  A P07 R10 CAPTURED 900
> ```

### 25.10 틀려 보기: 표를 하나씩 따로 백업했어요

"결제 테이블은 크니까 따로 백업하자." 그럴듯하지만, 두 백업 사이에 업무가 들어오면 어떻게 될까요?

![[DB-25_따로_뜬_백업.svg]]

두 제품 모두 **종료 코드가 0**이에요. 자동화 도구는 "성공"이라고 알릴 거예요. 그런데 대여가 없는 결제가 두 건 있어요(그림의 P06과 B의 P03).

- **MySQL**은 덤프 파일 첫머리에서 외래키 검사를 꺼요(테이블을 만드는 순서에 걸리지 않으려고요). 그래서 아무 말 없이 고아가 들어갔어요. 더 무서운 것은 **외래키가 그대로 있다**는 점이에요. 구조만 보면 멀쩡해요.
- **PostgreSQL**은 줄을 먼저 넣고 외래키를 나중에 걸어요. 그래서 오류를 냈지만 `psql`은 멈추지 않고 끝까지 가서 성공으로 끝났어요. 결과는 **외래키가 빠진 데이터베이스**예요. `psql -v ON_ERROR_STOP=1`이나 `pg_restore --exit-on-error`를 쓰면 오류에서 멈추고 실패로 끝나요.

한 번의 덤프는 스냅숏 하나로 떠요. 관계가 있는 테이블은 **같은 스냅숏**에서 백업하세요. 그리고 복원 뒤에는 건수뿐 아니라 이런 관계도 확인하세요.

> [!quote]- 원본: 따로 뜬 백업을 두 제품에서 되살린 기록 (`./recovery.sh torn`)
>
> ```text title="_실습/results/recovery/torn_1.txt"
> ■ MySQL: rental을 백업하고, 그사이 업무가 들어오고, payment_attempt를 백업해요
>    복원 종료 코드 0
>    대여가 없는 결제:
>      A P06 R09
>      B P03 R03
>    외래 키 수: 1
> ■ PostgreSQL: 같은 순서
>    복원 종료 코드 0
>    ERROR:  insert or update on table "payment_attempt" violates foreign key constraint "payment_attempt_tenant_id_rental_id_fkey"
>    DETAIL:  Key (tenant_id, rental_id)=(A, R09) is not present in table "rental".
>    대여가 없는 결제:
>      A P06 R09
>      B P03 R03
>    외래 키 수: 0
> ```

### 25.11 실무로 넓히기

- **되살려 보지 않은 백업은 백업이 아니에요.** 정해진 날마다 빈 서버에 되살리고, 걸린 시간과 비교 결과를 적어 두세요. 그 시간이 여러분의 진짜 RTO예요. 확인할 것은 이래요.
    - 테이블과 인덱스, 제약, 트리거와 프로시저가 모두 있는가
    - 건수와 합계가 맞고 고아 줄이 없는가
    - 앱 계정으로 접속되는가
    - 마지막 줄의 시각이 언제인가
- **로그도 서버 밖으로 옮겨야 해요.** 바이너리 로그와 WAL이 데이터와 같은 디스크에만 있으면 디스크가 고장 날 때 함께 사라져요. PostgreSQL의 `archive_command`는 WAL 파일이 **다 찼을 때** 불려요. 한가한 서버라면 마지막 변경이 몇 시간이나 옮겨지지 않을 수도 있어요. `archive_timeout`으로 한도를 정하세요. 공식 문서는 1분 안팎이면 무난하다고 해요.
- **로그에는 유효 기간이 있어요.** MySQL의 바이너리 로그는 기본값으로 30일(`binlog_expire_logs_seconds=2592000`) 뒤에 지워져요. 백업 주기보다 로그를 오래 둬야 이어 붙일 수 있어요.
- **관리형 데이터베이스도 설정은 여러분 몫이에요.** 시점 복구를 버튼으로 제공하는 곳이 많지만 보관 기간의 기본값, 되살리는 데 걸리는 시간, 새 주소로 만들어지는지는 서비스마다 달라요. 직접 한 번 해 보세요.
- **큰 트랜잭션은 복구도 늦춰요.** MySQL에서 수백만 줄을 바꾸다 죽으면 다시 켠 뒤 그만큼 되돌려야 해요. MySQL 문서는 되돌리는 시간이 하던 시간의 서너 배가 될 수 있다고 해요. 많은 줄을 나눠서 바꾸는([[#24.6 채우기 십만 줄을 한 번에 바꾸지 마세요|24.6절]]) 까닭이 하나 더 있는 셈이에요.
- **답을 못 받은 커밋은 따로 풀어야 해요.** 커밋은 됐는데 답이 오기 전에 서버가 죽으면 손님은 결과를 몰라요. 이건 로그가 아니라 멱등 키로 풀어요([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]).

### 25.12 직접 해 보기

- **세 서비스의 RPO와 RTO.** 결제 기록, 자전거 위치를 10초마다 적는 기록, 매일 밤 원천에서 다시 만드는 통계표마다 두 값을 정하고 방법을 고르세요.
- **사고까지 포함해서 적용하기.** `recovery.sh`의 PostgreSQL 부분에서 `recovery_target_inclusive=off`를 `on`으로 바꾸면 결과가 어떻게 될까요? 먼저 예상하고 바꿔서 실행해 보세요. MySQL에서 `--stop-position`을 `$NEXT`로 바꾸는 것과 비교해 보세요.
- **열 배나 큰 테이블.** 운영 서버의 PostgreSQL 테이블이 줄 수에 비해 열 배나 커요. `VACUUM`은 매일 돌고 있어요. 의심할 것 두 가지와 확인할 방법을 적으세요.

> [!success]- 해설: 잃었을 때 되찾을 길이 있는지부터 봐요
> 정답이 하나는 아니지만 이유가 있어야 해요.
>
> | 서비스 | RPO와 RTO | 방법 |
> |---|---|---|
> | 결제 기록 | RPO는 0에 가깝게, RTO는 분 단위 | 내구성 설정은 기본값 그대로, 로그를 쉬지 않고 다른 곳에 옮기고, 전환할 복제 서버를 둬요. 외부 결제사의 기록과도 맞춰 볼 수 있어요 |
> | 자전거 위치 | RPO 몇 분 | 다음 위치가 곧 들어와요. 내구성 설정을 느슨하게 할 후보예요 |
> | 통계표 | RTO는 다시 만드는 데 걸리는 시간 | 백업보다 **다시 만드는 절차**가 필요해요 |

> [!success]- 해설: 성공한 결제가 0건이 돼요
> 사고 직전 파일과 비교하면 결제 7건이 "왼쪽에만" 나와요. MySQL에서 `$NEXT`(사고 트랜잭션 바로 다음 위치)로 바꿔도 같아요.
>
> 로그는 정확히 하라는 만큼만 다시 해요. 한 트랜잭션 차이로 전부 잃을 수 있으니, 어디서 멈출지를 두 사람이 함께 확인하세요.

> [!success]- 해설: 못 치우고 있거나, 치웠는데 안 줄었어요
> - **오래 열린 트랜잭션이 청소를 막아요.** `pg_stat_activity`에서 `backend_xmin`의 나이가 큰 연결을 찾아요. 쓰지 않는 복제 슬롯([[#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]])도 같은 일을 해요.
> - **예전에 한 번 크게 부풀었어요.** 치워졌지만 파일은 줄지 않은 거예요. `pgstattuple`로 빈자리의 비율을 봐요. 앞으로 다시 채워질 자리면 두고, 아니면 멈춰도 되는 시간에 `VACUUM FULL`을 하거나 온라인으로 다시 쓰는 도구를 검토해요.

**맞았는지 판정하는 법.** 사고까지 포함하는 과제는 비교 결과가 예상과 같으면 돼요. 나머지 두 과제는 숫자나 조회문 없이 "빠르게", "확인한다"로만 적었다면 다시 써 보세요.

### 25.13 복습하고 넘어가기

**핵심 세 문장**

1. 커밋은 데이터 파일이 아니라 **로그가 디스크에 닿은 것**을 확인하고 성공이라고 답해요. 다시 켤 때 그 로그로 되살려요.
2. MySQL은 undo로 커밋하지 않은 변경을 되돌리고, PostgreSQL은 보이지 않게 둔 채 `VACUUM`이 치워요. 오래 열린 트랜잭션은 두 제품 모두에서 청소를 막아요.
3. 실수와 디스크 고장은 백업으로만 막아요. 백업에 그 뒤의 로그를 이어 붙이면 사고 직전까지 갈 수 있고, **되살린 내용을 비교해야** 끝난 거예요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "커밋하면 테이블 파일에 저장된다" | 로그에 먼저 저장돼요. 데이터 파일은 나중에 채워져요 |
| "복제 서버가 있으니 백업은 필요 없다" | 잘못된 `DELETE`도 그대로 복제돼요 |
| "`DELETE`하면 디스크가 비워진다" | 파일은 그대로고, 그 안의 빈자리를 다음 줄이 써요 |
| "백업 작업이 성공했으니 안심이다" | 종료 코드 0이어도 고아 줄이 있거나 외래키가 빠질 수 있어요 |
| "`synchronous_commit=off`면 데이터가 깨진다" | 최근 커밋을 잊을 수 있지만 깨지지는 않아요. 깨질 수 있는 것은 `fsync=off`예요 |

**면접 질문.** "커밋 직후 데이터베이스가 죽으면 그 데이터는 어떻게 되나요?" 이어지는 질문: "실수로 지운 데이터를 한 시간 뒤에 알았다면 어떻게 되살리나요?" 모범 답변은 [[DB_면접_문제집#면접 25. 커밋 직후 데이터베이스가 죽으면 그 데이터는 어떻게 되나요?|면접 25]]에 있어요.

**근거.** MySQL 8.4 [Redo Log](https://dev.mysql.com/doc/refman/8.4/en/innodb-redo-log.html), [Undo Logs](https://dev.mysql.com/doc/refman/8.4/en/innodb-undo-logs.html), [InnoDB Recovery](https://dev.mysql.com/doc/refman/8.4/en/innodb-recovery.html), [Doublewrite Buffer](https://dev.mysql.com/doc/refman/8.4/en/innodb-doublewrite-buffer.html), [Purge Configuration](https://dev.mysql.com/doc/refman/8.4/en/innodb-purge-configuration.html), [innodb_flush_log_at_trx_commit](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html#sysvar_innodb_flush_log_at_trx_commit), [The Binary Log](https://dev.mysql.com/doc/refman/8.4/en/binary-log.html), [Point-in-Time Recovery Using Event Positions](https://dev.mysql.com/doc/refman/8.4/en/point-in-time-recovery-positions.html), [Backup Types](https://dev.mysql.com/doc/refman/8.4/en/backup-types.html), [OPTIMIZE TABLE](https://dev.mysql.com/doc/refman/8.4/en/optimize-table.html)과 `mysqldump --help`(8.4.13), PostgreSQL 17 [Write-Ahead Logging](https://www.postgresql.org/docs/17/wal-intro.html), [WAL Configuration](https://www.postgresql.org/docs/17/wal-configuration.html), [Asynchronous Commit](https://www.postgresql.org/docs/17/wal-async-commit.html), [WAL 설정](https://www.postgresql.org/docs/17/runtime-config-wal.html), [Routine Vacuuming](https://www.postgresql.org/docs/17/routine-vacuuming.html), [SQL Dump](https://www.postgresql.org/docs/17/backup-dump.html), [Continuous Archiving and PITR](https://www.postgresql.org/docs/17/continuous-archiving.html)을 확인했어요. 전원이 나가는 상황은 직접 시험하지 않았고, 커밋 속도는 이 교재의 컨테이너에서 5초씩 한 번 잰 값이에요.

**다음 장으로.** 백업은 되살리는 데 시간이 걸려요. 그래서 늘 켜져 있는 두 번째 서버를 두고 싶어져요. 읽기도 나눠 맡기면 좋겠고요. 그런데 서버가 둘이 되는 순간 새로운 문제가 생겨요. [[#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]에서 만나요.

---

## 26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?

**복사본은 원본보다 조금 늦게 바뀌어서, 방금 쓴 것이 안 보이거나 원본이 죽을 때 함께 사라질 수 있어요.**

![[DB-26_복사본은_조금_늦어요.svg]]

- 복제 서버는 읽기를 나눠 맡지만, 거기서 본 값은 늘 **조금 전의 사실**이에요.
- 지도처럼 다시 확인할 기회가 있는 화면은 복제에서, **승인과 결제는 원본에서** 읽어요.
- 쓰기까지 벅차서 데이터를 나눌 때는, **무엇을 기준으로 나누느냐**가 대부분을 정해요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#25장. 커밋 직후 서버가 꺼졌다면?\|25장]]의 로그와 커밋, [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?\|23장]]의 조건부 `UPDATE` |
| 끝나면 할 수 있는 일 | 화면마다 어디서 읽을지 정하고, 원본이 죽었을 때 무엇을 잃는지 말하고, 데이터를 나누는 기준을 세워요 |
| 새로 나오는 말 | 복제 지연, 읽기 직후 일관성, 장애 조치, 파티션, 프루닝, 샤딩, 쏠림, 리밸런싱 |
| 실습 | `tools/replica_lab.py`가 원본과 복제 서버를 새로 만들고, 끝나면 지워요 |

### 26.1 복제는 원본의 로그를 받아 같은 변경을 다시 해요

지도 화면의 조회가 너무 많아져서 서버 한 대로는 벅차요. 그래서 똑같은 데이터를 가진 서버를 하나 더 두고 읽기를 나눠 맡겨요. 이걸 **복제**(replication)라고 해요.

![[DB-26_로그를_받아_다시_해요.svg]]

**정확히 말하면** 두 제품 모두 기본은 **비동기 복제**예요. 원본은 복제가 받았는지 확인하지 않고 답해요. 그래서 빠르지만, 답한 순간부터 복제가 다시 적용할 때까지는 두 서버가 달라요. 이 틈을 **복제 지연**(replication lag)이라고 해요.

| | MySQL | PostgreSQL |
|---|---|---|
| 보내는 로그 | 바이너리 로그. 줄이 어떻게 바뀌었는지 | WAL. 페이지가 어떻게 바뀌었는지 |
| 보내는 때 | 트랜잭션이 **커밋된 뒤** | 로그가 써지는 **대로**, 커밋 전에도 |
| 복제 서버의 모습 | 표 일부만 받거나 인덱스를 다르게 둘 수 있어요 | 서버 전체가 똑같아요. 일부만 받으려면 논리 복제를 써요 |
| 복제에 쓰기 | `super_read_only`를 켜서 막아요. 켜지 않으면 써져요 | 언제나 막혀요 |

읽기를 늘리는 방법이지 **쓰기를 늘리는 방법이 아니에요.** 원본의 모든 쓰기를 복제 서버도 똑같이 다시 해야 하니까요. 쓰기가 벅차면 데이터를 여러 서버에 나눠야 해요([[#26.8 샤딩은 서버를 나눠요. 기준을 잘못 고르면 한 대에 몰려요|26.8절]]).

### 26.2 방금 쓴 것이 안 보일 때는 번호표를 들고 가요

손님이 대여를 마치고 바로 "내 대여" 화면을 열었는데 비어 있어요. 원본에 쓰고 곧장 복제에서 읽었기 때문이에요.

![[DB-26_번호표를_들고_읽어요.svg]]

지연은 1ms 안팎인데도 거의 매번 못 찾았어요(PostgreSQL은 1,000번 중 382번). **평균이 짧다고 안전한 게 아니에요.** 쓴 다음 읽기까지의 틈이 그보다 더 짧으니까요. 서버가 다른 건물에 있거나 바쁘면 더 길어져요.

번호표는 **어디까지 썼는지**를 적은 값이에요. 복제가 거기까지 따라온 것을 확인하고 읽어요. 기다린 시간은 중앙값 1ms가 안 돼요.

**SQL: 번호표를 받고, 복제가 따라왔는지 확인하기**

```sql
-- (발췌) MySQL, GTID를 켰을 때
SELECT @@GLOBAL.gtid_executed;          -- 원본: 번호표 받기
-- 복제: 따라오면 0, 1초를 넘기면 1
SELECT WAIT_FOR_EXECUTED_GTID_SET('받은 번호표', 1);

-- (발췌) PostgreSQL, 로그의 위치가 번호표예요
SELECT pg_current_wal_flush_lsn();      -- 원본: 번호표 받기
-- 복제: 참이 될 때까지 짧게 쉬며 다시 물어요
SELECT pg_last_wal_replay_lsn() >= '받은 번호표'::pg_lsn;
```

> [!quote]- 원본: 1,000번씩 재 본 기록 (`python3 tools/replica_lab.py mysql readback`)
>
> 두 서버가 같은 컴퓨터 안에 있을 때 직접 실행했어요.
>
> ```text title="_실습/results/replica_readback.mysql.txt"
> MySQL 8.4.13
> 원본에 쓰고 바로 복제에서 읽기 1000번: 못 찾음 994번
>   보일 때까지 걸린 시간: 중앙값 1.3ms, 가장 긴 때 7.7ms
> 번호표를 받아서, 복제가 따라온 뒤 읽기 1000번: 못 찾음 0번
>   기다린 시간: 중앙값 0.8ms, 95%는 1.9ms 안
> ```
>
> ```text title="_실습/results/replica_readback.pg.txt"
> PostgreSQL 17.12
> 원본에 쓰고 바로 복제에서 읽기 1000번: 못 찾음 382번
>   보일 때까지 걸린 시간: 중앙값 0.9ms, 가장 긴 때 4.5ms
> 번호표를 받아서, 복제가 따라온 뒤 읽기 1000번: 못 찾음 0번
>   기다린 시간: 중앙값 0.4ms, 95%는 1.5ms 안
> ```

**정확히 말하면** 내가 쓴 것을 내가 곧바로 볼 수 있는 성질을 **읽기 직후 일관성**(read-your-writes)이라고 해요. 지키는 방법은 하나가 아니에요.

| 방법 | 좋은 점 | 언제 깨지나 |
|---|---|---|
| 쓴 사람은 몇 초 동안 원본에서 읽기 | 만들기 쉬워요 | 지연이 정한 시간보다 길어지면 옛 값을 봐요 |
| 번호표를 들고 가기 | 필요한 만큼만 기다려요 | 번호표를 화면이나 세션에 담아 옮겨야 해요 |
| 늘 원본에서 읽기 | 옛 값을 볼 일이 없어요 | 원본의 짐이 그대로예요 |
| 응답에 결과를 담아 화면에 보여 주기 | 다시 읽지 않아요 | 새로 고치면 다시 읽어요 |

**남이 쓴 것**은 여전히 늦게 보여요. 번호표는 내가 쓴 것만 책임져요.

### 26.3 큰 변경 하나가 복제를 통째로 세워요

평소에는 1ms였던 지연이 몇 초로 뛰는 때가 있어요. 대표적인 원인이 **큰 트랜잭션 하나**예요. 30만 줄을 한 번에 바꾸는 동안 복제가 얼마나 밀리는지 쟀어요.

![[DB-26_큰_변경이_복제를_세워요.svg]]

MySQL의 복제는 커밋된 뒤에야 같은 일을 처음부터 시작하고, **순서를 지키느라 그 뒤의 작은 변경들도 기다려요.** PostgreSQL은 커밋하기 전에도 로그가 써지는 대로 보내요.

**정확히 말하면** MySQL 8.4의 복제 서버는 서로 부딪히지 않는 트랜잭션을 여러 스레드로 나눠 적용해요. 하지만 트랜잭션 **하나**는 쪼갤 수 없어서, 큰 것 하나에는 도움이 되지 않아요. PostgreSQL이 늘 안전한 것도 아니에요. 복제 서버의 긴 조회가 적용을 막기도 하고, 전송이 밀리면 똑같이 늦어요. 많은 줄을 2,000줄씩 나눠 바꾼([[#24.6 채우기 십만 줄을 한 번에 바꾸지 마세요|24.6절]]) 까닭이 여기에도 있어요.

> [!quote]- 원본: 30만 줄을 바꾸는 동안 밀린 시간
>
> ```text title="_실습/results/replica_big.mysql.txt"
> MySQL 8.4.13
> 평소 밀린 시간: 중앙값 0ms, 최대 2ms
> 원본에서 30만 줄을 한 번에 바꾸는 데 걸린 시간: 1,115ms
>   그동안 복제가 밀린 시간: 최대 4ms
>   끝난 뒤 복제가 밀린 시간: 최대 1,400ms
> ```
>
> ```text title="_실습/results/replica_big.pg.txt"
> PostgreSQL 17.12
> 평소 밀린 시간: 중앙값 0ms, 최대 1ms
> 원본에서 30만 줄을 한 번에 바꾸는 데 걸린 시간: 1,254ms
>   그동안 복제가 밀린 시간: 최대 29ms
>   끝난 뒤 복제가 밀린 시간: 최대 3ms
> ```

### 26.4 복제 서버의 긴 조회를 지키려면 원본이 값을 치러요

"무거운 통계는 복제에서 돌리면 원본에 영향이 없겠지." 절반만 맞아요. PostgreSQL의 복제 서버에서 6초짜리 조회를 돌리는 동안, 원본에서 줄을 바꾸고 `VACUUM`으로 옛 줄을 치웠어요.

![[DB-26_복제의_긴_조회.svg]]

복제 서버는 "이 옛 줄을 치워라"라는 로그를 받았는데, 바로 그 줄을 읽고 있는 조회가 있어요. 로그를 미루거나 조회를 끊어야 해요. 기본값은 조금 기다렸다가 **조회를 끊어요.** `hot_standby_feedback`을 켜면 원본에 "아직 읽고 있으니 치우지 말라"고 알려요.

**정확히 말하면** 기다리는 한도는 `max_standby_streaming_delay`이고 기본값은 30초예요. 실습에서는 2초로 줄였어요. 앱은 끊겼다는 오류(SQLSTATE `40001`)를 받으면 조회를 다시 하면 돼요.

> [!quote]- 원본: 조회가 끊긴 기록과 살아남은 기록
>
> ```text title="_실습/results/replica_conflict.pg.txt"
> PostgreSQL 17.12
> ■ hot_standby_feedback = off (기본값)
>   복제 서버의 6초짜리 조회: 3.1초 만에 끊김
>     ERROR:  canceling statement due to conflict with recovery
>     DETAIL:  User query might have needed to see row versions that
>                  must be removed.
>     (SQLSTATE 40001)
> ■ hot_standby_feedback = on
>   복제 서버의 6초짜리 조회: 6.0초 만에 성공
>   대신 원본의 VACUUM이 치우지 못한 죽은 줄: 20000개
> ```

> [!note]- 더 깊이: MySQL의 복제 서버에서는 무엇이 막힐까요?
> InnoDB는 옛 버전을 서버마다 따로 관리하니 위와 같은 취소는 없어요. 대신 복제 서버에서 긴 조회가 도는 동안 원본의 `ALTER TABLE`이 로그로 도착하면, [[#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]에서 본 메타데이터 잠금을 기다리느라 **그 뒤의 모든 변경이 밀려요.** 통계 전용 복제 서버를 따로 두는 까닭이에요. 이 상황은 이 장에서 직접 실행하지 않았어요.

### 26.5 원본이 죽으면, 아직 보내지 못한 커밋은 사라져요

원본이 죽으면 복제 서버 하나를 새 원본으로 올려요. 이걸 **장애 조치**(failover)라고 해요. 그런데 "답을 받은 커밋은 남는다"는 약속([[#25장. 커밋 직후 서버가 꺼졌다면?|25장]])이 여기서는 깨질 수 있어요. 두 서버의 통신이 끊긴 채 결제 2~5번을 더 받고, 원본을 죽였어요.

![[DB-26_원본이_죽으면.svg]]

"복제가 받았는지 확인하고 답하기"를 켰는데도 두 제품의 선택이 달랐어요.

- **MySQL**(반동기 복제)은 정한 시간만 기다리고, 넘으면 **기본 방식으로 돌아가요.** 서비스는 계속되지만 또 네 건을 잃었어요. 기다리는 시간의 기본값은 10초이고 실습에서는 3초로 줄였어요.
- **PostgreSQL**(동기 복제)은 확인이 올 때까지 **끝없이 기다려요.** 잃은 결제는 없지만, 복제 하나가 끊기자 결제가 통째로 멈췄어요. 그래서 실제로는 복제를 둘 이상 두고 "그중 하나만 받으면 된다"고 설정해요.

**정확히 말하면** 통신이 끊겼을 때 "잃지 않기"와 "멈추지 않기" 가운데 하나를 골라야 해요. 어느 쪽이 맞는지는 업무가 정해요. 결제는 잠깐 멈추는 편이 낫고, 조회 기록은 몇 건 잃는 편이 나아요.

> [!quote]- 원본: 두 제품에서 원본을 죽여 본 기록
>
> ```text title="_실습/results/replica_failover.mysql.txt"
> MySQL 8.4.13
> ■ 기본 설정(비동기)
>   1번 결제는 복제까지 갔어요. 이제 두 서버 사이의 통신을 끊어요
>   원본: 2번 저장했다고 답함 (0.0초)
>   원본: 3번 저장했다고 답함 (0.0초)
>   원본: 4번 저장했다고 답함 (0.0초)
>   원본: 5번 저장했다고 답함 (0.0초)
>   원본이 죽었어요. 복제를 새 원본으로 올려요
>   손님이 답을 받은 결제: 1~5번 · 새 원본에 있는 결제: 1번
>   → 사라진 결제 4건
>   죽었던 원본이 저절로 다시 켜져서 쓰기까지 받았어요. 2번 결제를 비교하면
>     옛 원본: [('2', '옛 원본'), ('6', '옛 원본')]
>     새 원본: [('2', '새 원본')]
> ■ 복제가 받았는지 확인하고 답하기
>   1번 결제는 복제까지 갔어요. 이제 두 서버 사이의 통신을 끊어요
>   원본: 2번 저장했다고 답함 (3.0초)
>   원본: 3번 저장했다고 답함 (0.0초)
>   원본: 4번 저장했다고 답함 (0.0초)
>   원본: 5번 저장했다고 답함 (0.0초)
>   원본이 죽었어요. 복제를 새 원본으로 올려요
>   손님이 답을 받은 결제: 1~5번 · 새 원본에 있는 결제: 1번
>   → 사라진 결제 4건
> ```
>
> ```text title="_실습/results/replica_failover.pg.txt"
> PostgreSQL 17.12
> ■ 기본 설정(비동기)
>   1번 결제는 복제까지 갔어요. 이제 두 서버 사이의 통신을 끊어요
>   원본: 2번 저장했다고 답함 (0.0초)
>   원본: 3번 저장했다고 답함 (0.0초)
>   원본: 4번 저장했다고 답함 (0.0초)
>   원본: 5번 저장했다고 답함 (0.0초)
>   원본이 죽었어요. 복제를 새 원본으로 올려요
>   손님이 답을 받은 결제: 1~5번 · 새 원본에 있는 결제: 1번
>   → 사라진 결제 4건
>   죽었던 원본이 저절로 다시 켜져서 쓰기까지 받았어요. 2번 결제를 비교하면
>     옛 원본: [('2', '옛 원본'), ('6', '옛 원본')]
>     새 원본: [('2', '새 원본')]
> ■ 복제가 받았는지 확인하고 답하기
>   1번 결제는 복제까지 갔어요. 이제 두 서버 사이의 통신을 끊어요
>   원본: 2번 결제를 8초째 답하지 못하고 있음
>   원본이 죽었어요. 복제를 새 원본으로 올려요
>   손님이 답을 받은 결제: 1번 · 새 원본에 있는 결제: 1번
>   → 사라진 결제 0건
> ```

#### 언제 더 크게 깨지나: 원본이 둘이 될 때

![[DB-26_원본이_둘.svg]]

이 상태를 **스플릿 브레인**(split brain)이라고 해요. 나중에 합칠 방법이 마땅치 않아요. 그래서 새 원본을 올리기 전에 **옛 원본이 다시는 쓰기를 받지 못하게** 끊어 놓는 것이 먼저예요. 옛 원본은 새 원본의 복제로 다시 만들어서 돌려보내요.

### 26.6 지도는 복제에서, 승인은 원본에서 읽어요

![[DB-26_화면마다_읽는_서버.svg]]

물어볼 것은 하나예요. **"옛 값을 보고 결정했을 때, 나중에 바로잡을 기회가 있나?"**

| 화면 | 읽는 곳 | 까닭 |
|---|---|---|
| 지도의 근처 자전거 | 복제 | 어차피 손님이 걸어가는 동안 바뀌어요. 승인할 때 다시 확인해요 |
| 대여 승인, 결제 | **원본** | 마지막 확인이에요. 틀리면 두 사람에게 빌려줘요 |
| 방금 한 내 대여 | 원본, 또는 번호표를 든 복제 | 방금 한 일이 안 보이면 다시 누르게 돼요 |
| 지난달 통계 | 통계용 복제 | 무거워서 다른 화면을 방해해요. 조금 늦어도 돼요 |

지도가 옛 값을 보여 줘도 괜찮은 것은 **승인이 원본에서 다시 확인하기 때문**이에요. 그 확인이 없으면 지도의 작은 지연이 이중 대여가 돼요([[#26.10 틀려 보기 복제에서 확인하고 승인했어요|26.10절]]).

**정확히 말하면** 앱에서는 연결을 두 벌 두고 고르게 해요. 스프링이라면 `@Transactional(readOnly = true)`인지를 보고 갈라 주는 `DataSource`를 두는 방법이 흔해요. 이때 한 트랜잭션 안에서 복제에서 읽고 원본에 쓰는 일이 섞이지 않게 하세요.

### 26.7 파티션은 표를 나눠서 필요한 조각만 읽어요

지금까지는 같은 데이터를 **복사**했어요. 이제부터는 **나눠요.** 먼저 서버 한 대 안에서요. 대여 10만 건을 달마다 다른 조각에 담으면, 3월 첫 주를 찾을 때 3월 조각만 보면 돼요. 이 조각을 **파티션**(partition), 안 볼 조각을 건너뛰는 일을 **프루닝**(pruning)이라고 해요.

![[DB-26_필요한_조각만_읽어요.svg]]

**열을 함수로 감싸면** 어느 조각에 있는지 알 수 없어요. 인덱스를 못 쓰게 만드는 것과 같은 실수예요([[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

**SQL: 3월만 읽는 조건과 모두 읽는 조건**

```sql
-- (발췌) 3월 조각만
WHERE started_utc >= '2026-03-01' AND started_utc < '2026-03-08'
-- (발췌) 네 조각 모두
WHERE DATE_FORMAT(started_utc, '%Y-%m') = '2026-03'
```

> [!quote]- SQL과 결과: MySQL에서 나눈 표를 만들고 실행 계획 보기
>
> 기본 키에 나누는 열을 넣지 않으면 만들 수 없어요. 조각마다 인덱스가 따로 있어서, 다른 조각에 같은 번호가 있는지 확인할 수 없거든요. PostgreSQL도 같은 까닭으로 거절해요.
>
> ```sql
> -- [26-01] MySQL (성능 DB) (오류 예상)
> CREATE TABLE ride_p (
>     tenant_id   VARCHAR(8)  NOT NULL,
>     rental_id   VARCHAR(24) NOT NULL,
>     started_utc DATETIME    NOT NULL,
>     PRIMARY KEY (tenant_id, rental_id)
> ) PARTITION BY RANGE COLUMNS (started_utc) (
>     PARTITION p01 VALUES LESS THAN ('2026-02-01')
> );
> ```
>
> **실행 결과 26-01** · MySQL 8.4.13에서 직접 실행
>
> ```text
> ERROR 1503 (HY000): A PRIMARY KEY must include all columns in the table's
>     partitioning function (prefixed columns are not considered).
> ```
>
> 나누는 열을 기본 키에 넣고 다시 만들어요.
>
> ```sql
> -- [26-02] MySQL (성능 DB) (변동)
> CREATE TABLE ride_p (
>     tenant_id   VARCHAR(8)  NOT NULL,
>     rental_id   VARCHAR(24) NOT NULL,
>     station_id  VARCHAR(8)  NOT NULL,
>     started_utc DATETIME    NOT NULL,
>     ride_state  VARCHAR(10) NOT NULL,
>     fee_krw     INTEGER,
>     PRIMARY KEY (tenant_id, rental_id, started_utc)
> ) PARTITION BY RANGE COLUMNS (started_utc) (
>     PARTITION p01 VALUES LESS THAN ('2026-02-01'),
>     PARTITION p02 VALUES LESS THAN ('2026-03-01'),
>     PARTITION p03 VALUES LESS THAN ('2026-04-01'),
>     PARTITION p04 VALUES LESS THAN ('2026-05-01')
> );
> INSERT INTO ride_p
> SELECT tenant_id, rental_id, station_id, started_utc, ride_state, fee_krw
> FROM rental;
> ANALYZE TABLE ride_p;
>
> -- 열을 그대로 비교
> EXPLAIN SELECT COUNT(*) FROM ride_p
> WHERE started_utc >= '2026-03-01' AND started_utc < '2026-03-08';
> -- 열을 함수로 감쌈
> EXPLAIN SELECT COUNT(*) FROM ride_p
> WHERE DATE_FORMAT(started_utc, '%Y-%m') = '2026-03';
> ```
>
> **실행 결과 26-02** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=partitions,type,rows-->
>
> | partitions | type | rows |
> |---|---|---:|
> | p03 | index | 31284 |
>
> | partitions | type | rows |
> |---|---|---:|
> | p01,p02,p03,p04 | index | 100692 |

> [!quote]- SQL과 결과: PostgreSQL에서 같은 표 만들기
>
> ```sql
> -- [26-03] PostgreSQL (성능 DB)
> CREATE TABLE ride_p (
>     LIKE rental, PRIMARY KEY (tenant_id, rental_id, started_utc)
> ) PARTITION BY RANGE (started_utc);
> CREATE TABLE ride_p01 PARTITION OF ride_p
>     FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
> CREATE TABLE ride_p02 PARTITION OF ride_p
>     FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');
> CREATE TABLE ride_p03 PARTITION OF ride_p
>     FOR VALUES FROM ('2026-03-01') TO ('2026-04-01');
> CREATE TABLE ride_p04 PARTITION OF ride_p
>     FOR VALUES FROM ('2026-04-01') TO ('2026-05-01');
> INSERT INTO ride_p SELECT * FROM rental;
> ANALYZE ride_p;
>
> -- 열을 그대로 비교
> EXPLAIN (COSTS OFF) SELECT COUNT(*) FROM ride_p
> WHERE started_utc >= '2026-03-01' AND started_utc < '2026-03-08';
> -- 열을 함수로 감쌈
> EXPLAIN (COSTS OFF) SELECT COUNT(*) FROM ride_p
> WHERE to_char(started_utc, 'YYYY-MM') = '2026-03';
> ```
>
> **실행 결과 26-03** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate
>   ->  Seq Scan on ride_p03 ride_p
>         Filter: ((started_utc >= '2026-03-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-03-08 00:00:00'::timestamp without time zone))
> ```
>
> ```text
> Aggregate
>   ->  Append
>         ->  Seq Scan on ride_p01 ride_p_1
>               Filter: (to_char(started_utc, 'YYYY-MM'::text) = '2026-03'::text)
>         ->  Seq Scan on ride_p02 ride_p_2
>               Filter: (to_char(started_utc, 'YYYY-MM'::text) = '2026-03'::text)
>         ->  Seq Scan on ride_p03 ride_p_3
>               Filter: (to_char(started_utc, 'YYYY-MM'::text) = '2026-03'::text)
>         ->  Seq Scan on ride_p04 ride_p_4
>               Filter: (to_char(started_utc, 'YYYY-MM'::text) = '2026-03'::text)
> ```

#### 진짜 이득은 지울 때 커요

![[DB-26_조각째_버리기.svg]]

`DELETE`로 72,000줄을 지웠을 때는 파일이 그대로였어요([[#25.5 옛 버전은 아무도 안 볼 때만 치워요|25.5절]]). 조각을 통째로 버리면 파일이 바로 사라지고, 옛 버전도 청소할 것도 남지 않아요. **보관 기간이 정해진 데이터**에 파티션이 어울리는 까닭이에요.

> [!quote]- SQL과 결과: 1월 조각 버리기 (두 제품)
>
> ```sql
> -- [26-04] MySQL (성능 DB)
> SELECT name, file_size FROM information_schema.innodb_tablespaces
> WHERE name LIKE 'dbperf/ride\_p#%' ORDER BY name;
> ALTER TABLE ride_p DROP PARTITION p01;
> SELECT name, file_size FROM information_schema.innodb_tablespaces
> WHERE name LIKE 'dbperf/ride\_p#%' ORDER BY name;
> SELECT COUNT(*) AS left_rows FROM ride_p;
> ```
>
> **실행 결과 26-04** · MySQL 8.4.13에서 직접 실행
>
> | name | file_size |
> |---|---:|
> | dbperf/ride_p#p#p01 | 10485760 |
> | dbperf/ride_p#p#p02 | 9437184 |
> | dbperf/ride_p#p#p03 | 10485760 |
> | dbperf/ride_p#p#p04 | 2097152 |
>
> | name | file_size |
> |---|---:|
> | dbperf/ride_p#p#p02 | 9437184 |
> | dbperf/ride_p#p#p03 | 10485760 |
> | dbperf/ride_p#p#p04 | 2097152 |
>
> | left_rows |
> |---:|
> | 69000 |
>
> PostgreSQL에서는 `DETACH PARTITION` 뒤에 `DROP TABLE`을 해요.
>
> ```sql
> -- [26-06] PostgreSQL (성능 DB)
> ALTER TABLE ride_p DETACH PARTITION ride_p01;
> DROP TABLE ride_p01;
> SELECT COUNT(*) AS left_rows FROM ride_p;
> ALTER TABLE ride_p ADD FOREIGN KEY (tenant_id, station_id)
>     REFERENCES station (tenant_id, station_id);
> DROP TABLE ride_p;
> ```
>
> **실행 결과 26-06** · PostgreSQL 17.12에서 직접 실행
>
> | left_rows |
> |---:|
> | 69000 |

#### 언제 깨지나: 나누면 새로 생기는 제약

- **다음 달 조각이 없으면 `INSERT`가 실패해요.** 달이 바뀌는 새벽에 서비스가 멈추는 대표적인 사고예요. 조각을 몇 달 치 미리 만들고, 남은 조각 수를 감시하세요. PostgreSQL도 똑같이 오류를 내요.
- **MySQL의 파티션 테이블은 외래키를 못 써요.** PostgreSQL은 쓸 수 있어요.
- **나눈 열이 조건에 없으면 모든 조각을 뒤져요.** 대여 번호로 한 건을 찾는데 조각마다 한 번씩 내려가요.
- **번호가 겹쳐도 막지 못해요.** 기본 키에 시각이 들어가면서, 같은 대여 번호가 다른 시각으로 두 번 들어갈 수 있게 됐어요.

> [!quote]- SQL과 결과: 없는 달, 외래키, 나눈 열이 없는 조회
>
> ```sql
> -- [26-05] MySQL (성능 DB) (오류 예상)
> INSERT INTO ride_p
> VALUES ('A', 'R999999', 'S1', '2026-05-02', 'OPEN', NULL);
> ALTER TABLE ride_p ADD FOREIGN KEY (tenant_id, station_id)
>     REFERENCES station (tenant_id, station_id);
> EXPLAIN SELECT COUNT(*) FROM ride_p
> WHERE tenant_id = 'A' AND rental_id = 'R037759';
> DROP TABLE ride_p;
> ```
>
> **실행 결과 26-05** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=partitions,type,rows-->
>
> ```text
> > INSERT INTO ride_p VALUES ('A', 'R999999', 'S1', '2026-05-02', 'OPEN', NULL)
> ERROR 1526 (HY000): Table has no partition for value from column_list
>
> > ALTER TABLE ride_p ADD FOREIGN KEY (tenant_id, station_id) REFERENCES stati …
> ERROR 1506 (HY000): Foreign keys are not yet supported in conjunction with
>     partitioning
> ```
>
> | partitions | type | rows |
> |---|---|---:|
> | p02,p03,p04 | ref | 1 |

그래서 파티션은 "크니까 일단 나누는" 방법이 아니에요. 조회의 대부분에 그 열이 조건으로 들어가거나, 오래된 것을 통째로 버릴 때 써요.

### 26.8 샤딩은 서버를 나눠요. 기준을 잘못 고르면 한 대에 몰려요

복제를 아무리 늘려도 쓰기는 원본 한 대가 다 받아요. 그마저 벅차면 데이터를 **여러 서버에 나눠** 담아요. 이걸 **샤딩**(sharding), 나누는 기준이 되는 열을 **샤드 키**라고 해요. 대여 10만 건을 서버 네 대에 나눈다고 치고 세어 봤어요.

![[DB-26_무엇으로_나누느냐.svg]]

지역은 A와 B 두 값뿐이에요. 이렇게 한쪽에 몰리는 것을 **쏠림**(skew)이라고 해요. 그럼 이용자가 정답일까요? 조회를 보면 달라져요.

| 자주 하는 일 | 지역으로 나눔 | 이용자로 나눔 | 대여 번호로 나눔 |
|---|---|---|---|
| 내 대여 목록 | 서버 1대 | **서버 1대** | 4대 모두 |
| 대여소의 최근 대여 | **서버 1대** | 4대 모두 | 4대 모두 |
| 자전거를 한 명에게만 승인 | **서버 1대** | 이용자와 자전거가 다른 서버일 수 있어요 | 다른 서버일 수 있어요 |
| 큰 지역 하나가 더 커지면 | 그 서버만 벅차요 | 고르게 나뉘어요 | 고르게 나뉘어요 |

**정확히 말하면** 여러 서버에 걸친 일은 [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?|20장]]에서 배운 트랜잭션 하나로 묶을 수 없어요. 외래키도, 전체에서 하나뿐이라는 `UNIQUE`도 서버 한 대 안에서만 지켜져요. 그래서 고르게 퍼지는지보다 **"함께 바뀌어야 하는 것이 같은 서버에 있는가"를** 먼저 봐요. 이 교재의 예제라면 지역으로 나누되, 큰 지역은 서버 하나를 따로 주는 쪽을 먼저 검토하겠어요. 계산은 해시로 흉내 낸 것이고, 실제로 여러 서버에 나눠 보지는 않았어요.

> [!quote]- SQL과 결과: 기준에 따라 서버마다 몇 줄인지 세기
>
> ```sql
> -- [26-07] MySQL (성능 DB)
> SELECT MOD(CRC32(tenant_id), 4) AS server_no, COUNT(*) AS rentals
> FROM rental GROUP BY server_no ORDER BY server_no;
>
> SELECT MOD(CRC32(CONCAT(tenant_id, rider_id)), 4) AS server_no,
>        COUNT(*) AS rentals
> FROM rental GROUP BY server_no ORDER BY server_no;
> ```
>
> **실행 결과 26-07** · MySQL 8.4.13에서 직접 실행
>
> | server_no | rentals |
> |---:|---:|
> | 1 | 20000 |
> | 3 | 80000 |
>
> | server_no | rentals |
> |---:|---:|
> | 0 | 25008 |
> | 1 | 25038 |
> | 2 | 24910 |
> | 3 | 25044 |

### 26.9 서버를 늘릴 때는 칸을 먼저 나눠 두어야 덜 옮겨요

샤드 네 대도 차서 다섯 대로 늘려요. 데이터를 다시 나누는 이 일을 **리밸런싱**(rebalancing)이라고 해요.

![[DB-26_옮길_줄.svg]]

- **나머지로 정하기**는 번호를 서버 수로 나눈 나머지가 서버 번호예요. 나누는 수가 4에서 5로 바뀌면서 거의 모든 줄의 주인이 달라져요.
- **칸 먼저 나누기**는 처음부터 칸을 1,000개쯤 만들어 두고, **번호는 칸에, 칸은 서버에** 짝지어요. 서버가 늘면 칸 200개만 새 서버로 옮겨요. 번호가 어느 칸인지는 절대 바뀌지 않아요.

**언제 깨지나.** 옮기는 동안에도 쓰기는 들어와요. 그래서 서비스 중인 열을 옮길 때처럼([[#24.3 앱은 한꺼번에 바뀌지 않아요|24.3절]]) 새 서버에 복사하고, 그사이 바뀐 것을 따라잡고, 비교하고, 칸 하나씩 주인을 바꿔요. 칸 하나에 아주 바쁜 손님이 들어 있으면 칸을 옮겨도 짐이 통째로 따라가요. 쏠림은 칸으로 풀리지 않아요.

> [!quote]- SQL과 결과: 두 방법에서 옮길 줄 세기
>
> 처음에는 칸 번호를 4로 나눈 나머지가 서버였고, 다섯 번째 서버가 네 서버에서 똑같이 50칸씩 받아 온다고 계산했어요.
>
> ```sql
> -- [26-08] MySQL (성능 DB)
> SELECT COUNT(*) AS total,
>        SUM(MOD(CRC32(rental_id), 4) <> MOD(CRC32(rental_id), 5))
>            AS moved_by_modulo
> FROM rental WHERE tenant_id = 'A';
>
> SELECT COUNT(*) AS total,
>        SUM(MOD(FLOOR(slot / 4), 5) = 0) AS moved_by_slot
> FROM (
>     SELECT MOD(CRC32(rental_id), 1000) AS slot
>     FROM rental WHERE tenant_id = 'A'
> ) AS s;
> ```
>
> **실행 결과 26-08** · MySQL 8.4.13에서 직접 실행
>
> | total | moved_by_modulo |
> |---:|---:|
> | 80000 | 63991 |
>
> | total | moved_by_slot |
> |---:|---:|
> | 80000 | 16009 |

### 26.10 틀려 보기: 복제에서 확인하고 승인했어요

"승인 요청이 많으니 자전거가 비었는지는 복제에서 보고, 원본에는 `UPDATE`만 보내자." 복제가 멈춰 있는 동안 U2와 U3가 같은 B17을 요청했어요.

![[DB-26_복제에서_확인하면.svg]]

조건 없이 바꾸자 한 자전거를 **두 명에게** 빌려줬어요. 원본의 `UPDATE`에 `bike_state = 'AVAILABLE'` 조건 하나를 더하면, U3는 옛 값을 보고 왔어도 바뀐 줄이 0이라 거절돼요.

**복제에서 본 것은 참고예요. 결정은 원본에서 조건을 걸고 해요.** 조건부 `UPDATE`([[DB-6부_트랜잭션과_동시성#23.3 두 사람의 경쟁은 조건부 `UPDATE`가 막아요|23.3절]])는 동시 요청뿐 아니라 늦은 복제까지 막아 줘요.

> [!quote]- 원본: 복제에서 확인하고 승인한 기록 (PostgreSQL의 결과도 같았어요)
>
> ```text title="_실습/results/replica_stale.mysql.txt"
> MySQL 8.4.13
> ■ 복제에서 확인하고, 원본에는 조건 없이 UPDATE
>   U2: 복제에서 본 상태 AVAILABLE · 원본에서 바뀐 줄 1 → 승인
>   U3: 복제에서 본 상태 AVAILABLE · 원본에서 바뀐 줄 1 → 승인
>   원본의 승인 기록: ['U2', 'U3'], B17의 버전 9
> ■ 복제는 참고만 하고, 원본에서 조건을 걸고 UPDATE
>   U2: 복제에서 본 상태 AVAILABLE · 원본에서 바뀐 줄 1 → 승인
>   U3: 복제에서 본 상태 AVAILABLE · 원본에서 바뀐 줄 0 → 이미 나감
>   원본의 승인 기록: ['U2'], B17의 버전 8
> ```

### 26.11 데이터가 커질 때는 이 순서로 살펴요

서버를 나누는 일은 되돌리기 어려워요. 그래서 싼 것부터 써 봐요.

![[DB-26_살펴보는_순서.svg]]

쿼리와 인덱스를 건너뛰지 마세요. 5부의 느린 쿼리는 스무 건 남짓을 보여 주려고 80,000줄을 읽고 있었어요. 그대로 서버만 늘리면 서버마다 같은 낭비를 할 뿐이에요.

| 저장소 | 어울리는 일 | 옮기기를 검토할 신호 |
|---|---|---|
| 지금의 관계형 DB | 승인, 결제처럼 함께 바뀌어야 하는 일 | 기본값이에요. 까닭 없이 떠나지 마세요 |
| 분석용 열 지향 저장소 | 수억 줄에서 열 몇 개만 더하는 통계 | 통계 하나가 몇 분씩 걸리고 서비스까지 느려져요. 지연 몇 분은 괜찮아요 |
| 키-값 저장소 | 세션, 짧게 쓰고 버리는 값 | 키 하나로만 찾고, 잃어도 다시 만들 수 있어요 |
| 검색 엔진 | 글 속의 낱말 찾기, 점수로 줄 세우기 | `LIKE '%낱말%'`이 자주 쓰여요 |
| 객체 저장소(파일) | 사진, 오래된 기록 | 거의 읽지 않는데 백업 시간만 늘려요 |

**몇 줄부터라는 정답은 없어요.** 줄 수보다 이런 것을 재 보고 정하세요.

- 메모리에 자주 쓰는 부분이 들어가는지
- 백업과 복원이 RTO 안에 끝나는지
- 가장 무거운 조회가 얼마나 걸리는지

저장소를 하나 늘리면 **같은 데이터가 두 곳에** 생기고, "조금 늦은 복사본" 문제가 그대로 따라와요. 원본이 어디인지 하나로 정해 두세요.

### 26.12 실무로 넓히기

- **지연을 재서 화면에 띄우세요.** MySQL은 `SHOW REPLICA STATUS`의 `Seconds_Behind_Source`, PostgreSQL은 `pg_stat_replication`의 `replay_lag`이 있어요. 다만 앞의 값은 복제가 끊겼을 때 비어 있거나 실제보다 작을 수 있어요. 이 장의 실습처럼 원본에서 1초마다 시각을 적고 복제에서 읽어 비교하는 **심장 박동 테이블**이 가장 솔직해요.
- **지연이 한도를 넘으면 복제를 빼세요.** 3초를 넘은 복제 서버에는 읽기를 보내지 않게 해요. 모든 복제가 한꺼번에 빠지면 원본이 몰려드는 읽기에 쓰러질 수 있으니 마지막 한 대는 남겨 두세요.
- **장애 조치를 연습하세요.** 새 원본의 주소를 앱이 어떻게 아는지, 커넥션 풀이 옛 연결을 얼마나 붙들고 있는지, 옛 원본을 누가 끊는지까지가 연습이에요.
- **복제는 백업이 아니에요.** 잘못된 `DELETE`가 1ms 만에 복제돼요([[#25.6 로그가 지켜 주지 못하는 일은 백업이 맡아요|25.6절]]). 일부러 몇 시간 늦게 따라오게 둔 **지연 복제**를 두기도 하지만, 백업을 대신하지는 못해요.
- **쓰지 않는 복제 슬롯을 지우세요**(PostgreSQL). 슬롯은 "이 복제가 받을 때까지 로그를 버리지 말라"는 표시예요. 사라진 복제의 슬롯이 남아 있으면 원본의 디스크가 가득 차요.

### 26.13 직접 해 보기

- **화면마다 읽을 곳 정하기.** 까닭도 함께 적으세요.
    - 관리자가 자전거를 점검 중으로 바꾼 뒤 보는 자전거 상세
    - 손님의 지난 1년 이용 내역
    - 반납할 때 요금 계산
    - 대여소별 남은 자전거 수 알림판
- **통신이 살아 있을 때 원본이 죽으면.** `replica_lab.py`의 `failover`에서 통신을 끊는 줄(`network disconnect`)을 지우면 결과가 어떻게 바뀔까요? 먼저 예상하고 실행해 보세요. 그 결과를 보고 "비동기로도 충분하다"고 결론 내려도 될까요?
- **월별 파티션을 만들까요?** 대여 기록을 5년 동안 보관해야 하고, 조회의 90%는 "내 최근 대여 20건"이에요. 동료가 `started_utc`로 월별 파티션을 만들자고 해요. 좋은 점과 나쁜 점을 하나씩 대고, 여러분의 결정을 적으세요.

> [!success]- 해설: 옛 값을 보면 곤란한 화면만 원본이에요
>
> | 화면 | 읽는 곳 | 옛 값을 보면 |
> |---|---|---|
> | 점검 중으로 바꾼 자전거 상세 | 원본, 또는 번호표를 든 복제 | 방금 바꾼 것이 안 보이면 또 바꿔요 |
> | 지난 1년 이용 내역 | 복제 | 방금 끝난 대여가 1초 늦게 보여도 괜찮고, 무거운 조회예요. 반납 직후 바로 여는 화면이라면 원본에서 읽어요 |
> | 반납 요금 계산 | 원본 | 돈을 정하고 그 값을 저장해요 |
> | 남은 자전거 수 알림판 | 복제 | 가서 보면 어차피 달라져 있고, 승인에서 다시 확인해요 |

> [!success]- 해설: 이번에 안 잃은 것은 증거가 아니에요
> 통신이 살아 있으면 1ms 안팎으로 복제되니 다섯 건이 모두 남을 가능성이 커요. 그래도 충분하다고 말할 수는 없어요. 마지막 커밋과 서버가 죽는 순간 사이의 틈은 늘 있고, 통신 장애와 서버 장애는 함께 오는 일이 많아요.
>
> **한 번의 성공은 "잃지 않는다"의 증거가 아니라 "이번에는 잃지 않았다"는 기록이에요.**

> [!success]- 해설: 지금은 인덱스로 풀고, 지우기가 힘들어지면 파티션
> - **좋은 점.** 5년이 지난 달을 조각째 버릴 수 있어요.
> - **나쁜 점.** "내 최근 대여"의 조건에 기간이 없으면 60개 조각을 모두 뒤져요.
>
> `(tenant_id, rider_id, started_utc)` 인덱스 하나면 이 조회는 표가 아무리 커도 21줄쯤만 읽어요. 그래서 지금은 인덱스로 풀고, 삭제가 부담이 될 만큼 쌓이면 그때 기간 조건을 조회에 넣을 수 있는지 확인하고 파티션을 검토하는 답이 무난해요. 삭제가 이미 문제라면 결론이 달라져도 좋아요. 까닭이 조회와 삭제를 모두 다루면 돼요.

**맞았는지 판정하는 법.** 읽을 곳은 "옛 값을 봤을 때 무슨 일이 생기나"가 네 화면 모두에 있으면 돼요. 원본을 죽이는 과제는 예상과 실행 결과를 나란히 적었는지 보세요.

더 풀어 보기: [[DB_연습문제#문제 33. 오래된 줄을 나눠 지우기|문제 33]]

### 26.14 복습하고 넘어가기

**핵심 세 문장**

1. 복제는 원본의 로그를 받아 다시 하는 일이라 늘 조금 늦어요. 내가 쓴 것을 바로 봐야 하면 원본에서 읽거나 번호표를 들고 가요.
2. 기본 설정에서는 원본이 죽을 때 아직 보내지 못한 커밋을 잃어요. 확인을 기다리면 잃지 않는 대신 멈출 수 있어요.
3. 나눌 때는 고르게 퍼지는지와 함께, 자주 하는 조회와 함께 바뀌는 데이터가 한곳에 있는지를 봐요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "지연이 1ms면 없는 거나 같다" | 쓰고 바로 읽으면 MySQL에서 1,000번 중 994번 못 찾았어요 |
| "복제를 늘리면 쓰기도 빨라진다" | 모든 복제가 모든 쓰기를 다시 해요 |
| "동기 복제를 켜면 안전하다" | MySQL의 반동기는 시간이 지나면 비동기로 돌아가요. PostgreSQL은 복제가 끊기면 쓰기가 멈춰요 |
| "큰 표는 파티션으로 나누면 빨라진다" | 나눈 열이 조건에 없으면 오히려 조각 수만큼 더 내려가요 |
| "샤딩하면 서버 수만큼 빨라진다" | 여러 서버에 걸친 조회와 트랜잭션은 더 느리고 어려워져요 |

**면접 질문.** "읽기 부하를 줄이려고 복제 서버를 붙였더니 방금 쓴 글이 안 보인다는 신고가 왔어요. 어떻게 하나요?" 이어지는 질문: "그 상태에서 원본이 죽으면 어떤 데이터를 잃나요?" 모범 답변은 [[DB_면접_문제집#면접 26. 읽기 부하를 줄이려고 복제 서버를 붙였더니 방금 쓴 글이 안 보인다는 신고가 왔어요. 어떻게 하나요?|면접 26]]에 있어요.

**근거.** MySQL 8.4 [Replication](https://dev.mysql.com/doc/refman/8.4/en/replication.html), [Semisynchronous Replication](https://dev.mysql.com/doc/refman/8.4/en/replication-semisync.html), [SHOW REPLICA STATUS](https://dev.mysql.com/doc/refman/8.4/en/show-replica-status.html), [GTID Functions](https://dev.mysql.com/doc/refman/8.4/en/gtid-functions.html), [Using Replication for Scale-Out](https://dev.mysql.com/doc/refman/8.4/en/replication-solutions-scaleout.html), [Partition Pruning](https://dev.mysql.com/doc/refman/8.4/en/partitioning-pruning.html), [Partitioning Keys and Unique Keys](https://dev.mysql.com/doc/refman/8.4/en/partitioning-limitations-partitioning-keys-unique-keys.html), [Partitioning Limitations](https://dev.mysql.com/doc/refman/8.4/en/partitioning-limitations.html), [Management of RANGE Partitions](https://dev.mysql.com/doc/refman/8.4/en/partitioning-management-range-list.html)와 PostgreSQL 17 [Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html), [Failover](https://www.postgresql.org/docs/17/warm-standby-failover.html), [Hot Standby](https://www.postgresql.org/docs/17/hot-standby.html), [복제 설정](https://www.postgresql.org/docs/17/runtime-config-replication.html), [Table Partitioning](https://www.postgresql.org/docs/17/ddl-partitioning.html)을 확인했어요. 지연 시간은 한 컴퓨터 안의 두 컨테이너에서 잰 값이라, 서버가 떨어져 있으면 더 길어요.

**다음 장으로.** 지금까지 A와 B 지역의 데이터를 한 표에 담았어요. 그런데 A의 담당자가 B의 대여를 볼 수 있으면 안 되겠죠. 조건 하나를 빠뜨린 쿼리가 있다면요? [[#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]에서 두 지역에 같은 번호를 심어 놓고 직접 뚫어 봐요.

---

## 27장. 한 DB를 여러 지자체가 함께 써도 될까?

**함께 써도 돼요. 다만 "우리 지역 것만"이라는 조건이 모든 질문에 붙어 있는지를 사람의 기억에 맡기지 않아야 해요.**

![[DB-27_같은_번호_두_지역.svg]]

- 지역마다 같은 번호가 있을 수 있어요. **지역까지 물어야** 한 건이 정해져요.
- 조건을 빠뜨리는 실수는 꼭 생겨요. **키, 계정, 정책이 겹겹이** 막게 해 두세요.
- 두 지역에 **같은 번호를 심은 시험**이 있어야 빠진 조건이 드러나요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-1부_한_행의_의미와_데이터_모델링#01장. 업무 문장을 어떻게 테이블로 바꿀까?\|01장]]의 복합 키, [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]의 조인, [[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?\|19장]]의 `?` 바인딩 |
| 끝나면 할 수 있는 일 | A 지역의 직원이 B 지역을 볼 수 없다는 것을 시험으로 보여요 |
| 새로 나오는 말 | 테넌트, SQL 삽입, 최소 권한, 행 수준 보안, 감사 기록, 마스킹 |
| 실습 | 실습 DB의 A·B 지역, `java/TenantLab.java`(시험용 DB와 계정을 새로 만들고 지워요) |

### 27.1 빠진 조건은 같은 번호가 있을 때만 보여요

자전거 서비스 하나를 A시와 B시가 함께 써요. 이렇게 한 시스템을 나눠 쓰는 고객 하나하나를 **테넌트**(tenant)라고 해요. 이 교재에서는 처음부터 `tenant_id`라는 열로 지역을 적어 왔어요.

한 표만 볼 때는 섞인 줄이 눈에 띄어요. 위험한 곳은 **조인**이에요. A의 `R02`가 받은 돈을 더하면서 `WHERE`에는 지역을 넣고, 조인 조건에는 빠뜨렸어요.

![[DB-27_조인에서_새요.svg]]

오류도 경고도 없고, `R03`과 `R04`는 맞게 나오니 더 찾기 어려워요.

**SQL: 조인 조건만 다른 두 쿼리**

```sql
-- (발췌) 번호만: A의 R02가 9,000원
JOIN payment_attempt p ON p.rental_id = r.rental_id
-- (발췌) 지역과 번호: A의 R02가 1,000원
JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
```

**정확히 말하면** 이 스키마에서 한 건을 정하는 것은 `rental_id`가 아니라 `(tenant_id, rental_id)`예요. 그래서 조인도 **키 전체로** 해야 해요. 키의 일부로 조인하면 [[DB-3부_여러_테이블에서_정확한_답_구하기#8.4 키의 열 하나를 빠뜨리면 남의 지역이 붙어요|8.4절]]처럼 줄이 늘어나요.

**언제 드러나지 않나.** B에 `R02`가 없었다면 틀린 쿼리도 1,000원이었어요. 개발용 데이터에 지역이 하나뿐이거나 번호가 겹치지 않으면, 틀린 쿼리가 모든 시험을 통과해요.

> [!quote]- SQL과 결과: `R02`를 지역 없이, 지역까지 물어보기
>
> ```sql
> -- [27-01] 공통
> SELECT tenant_id, rental_id, rider_id, fee_krw
> FROM rental WHERE rental_id = 'R02' ORDER BY tenant_id;
>
> SELECT tenant_id, rental_id, rider_id, fee_krw
> FROM rental WHERE tenant_id = 'A' AND rental_id = 'R02';
> ```
>
> **실행 결과 27-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | rental_id | rider_id | fee_krw |
> |---|---|---|---:|
> | A | R02 | U1 | 1000 |
> | B | R02 | U1 | 8000 |
>
> | tenant_id | rental_id | rider_id | fee_krw |
> |---|---|---|---:|
> | A | R02 | U1 | 1000 |

> [!quote]- SQL과 결과: 조인에서 지역을 빠뜨린 합계와 바른 합계
>
> ```sql
> -- [27-02] 공통
> SELECT r.rental_id, SUM(p.amount_krw) AS paid_krw
> FROM rental r
> JOIN payment_attempt p
>   ON p.rental_id = r.rental_id            -- 지역이 빠졌어요
> WHERE r.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
> GROUP BY r.rental_id ORDER BY r.rental_id;
>
> SELECT r.rental_id, SUM(p.amount_krw) AS paid_krw
> FROM rental r
> JOIN payment_attempt p
>   ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
> WHERE r.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
> GROUP BY r.rental_id ORDER BY r.rental_id;
> ```
>
> **실행 결과 27-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | paid_krw |
> |---|---:|
> | R02 | 9000 |
> | R03 | 1000 |
> | R04 | 200 |
>
> | rental_id | paid_krw |
> |---|---:|
> | R02 | 1000 |
> | R03 | 1000 |
> | R04 | 200 |

### 27.2 키에 지역을 넣으면 남의 것을 가리킬 수 없어요

읽는 쿼리는 사람이 빠뜨릴 수 있지만, 저장은 키가 막아 줘요. B의 대여가 A의 대여소를 가리키게 넣어 봤어요.

![[DB-27_키가_막아요.svg]]

번호를 모든 지역에서 하나뿐이게 만들면 보호가 사라지기 쉬워요. 1번은 분명히 있으니 외래키는 통과시켜요. **"있는 번호인가"만 물었지 "우리 지역의 번호인가"는 묻지 않았으니까요.** 번호 방식은 그대로 두고 외래키에 지역을 넣으면 돼요.

**SQL: 외래키에 지역까지 넣기**

```sql
-- (발췌) 번호만 확인
FOREIGN KEY (station_no) REFERENCES station_g (station_no)
-- (발췌) 지역과 번호를 확인
FOREIGN KEY (tenant_id, station_no)
    REFERENCES station_g (tenant_id, station_no)
```

**정확히 말하면** 키와 외래키는 **저장할 때**의 섞임만 막아요. 이미 바르게 저장된 B의 줄을 A에게 보여 주는 일은 막지 못해요.

> [!quote]- SQL과 결과: 이 교재의 표는 거절해요
>
> ```sql
> -- [27-03] 공통 (오류 예상)
> INSERT INTO rental
>     (tenant_id, rental_id, station_id, rider_id,
>      started_utc, ride_state, fee_krw)
> VALUES ('B', 'R90', 'S3', 'U1', '2026-05-18 01:00:00', 'OPEN', NULL);
> ```
>
> **실행 결과 27-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1452 (23000): Cannot add or update a child row: a foreign key
>                constraint fails (`dblab`.`rental`, CONSTRAINT `rental_ibfk_1`
>                FOREIGN KEY (`tenant_id`, `station_id`) REFERENCES `station`
>                (`tenant_id`, `station_id`))
> PostgreSQL ERROR:  insert or update on table "rental" violates foreign key
>                constraint "rental_tenant_id_station_id_fkey"
>            DETAIL:  Key (tenant_id, station_id)=(B, S3) is not present in table
>                "station".
>            (SQLSTATE 23503)
> ```

> [!quote]- SQL과 결과: 번호만 확인하는 표는 통과시켜요. 나중에 고치려면 섞인 줄부터 바로잡아요
>
> ```sql
> -- [27-04] 공통
> CREATE TABLE station_g (
>     station_no INTEGER PRIMARY KEY,       -- 모든 지역에서 하나뿐인 번호
>     tenant_id  VARCHAR(8) NOT NULL
> );
> CREATE TABLE ride_g (
>     ride_no    INTEGER PRIMARY KEY,
>     tenant_id  VARCHAR(8) NOT NULL,
>     station_no INTEGER NOT NULL,
>     FOREIGN KEY (station_no) REFERENCES station_g (station_no)
> );
> INSERT INTO station_g VALUES (1, 'A'), (5, 'B');
> INSERT INTO ride_g VALUES (101, 'B', 1);  -- B의 대여가 A의 대여소를 가리켜요
>
> SELECT r.ride_no, r.tenant_id AS ride_tenant, s.tenant_id AS station_tenant
> FROM ride_g r JOIN station_g s ON s.station_no = r.station_no;
> ```
>
> **실행 결과 27-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | ride_no | ride_tenant | station_tenant |
> |---:|---|---|
> | 101 | B | A |
>
> 이미 섞인 줄이 있으면 제약을 붙이는 순간 알려 줘요. 그 줄을 바로잡은 뒤에야 붙어요.
>
> ```sql
> -- [27-05] 공통 (오류 예상)
> ALTER TABLE station_g ADD UNIQUE (tenant_id, station_no);
> ALTER TABLE ride_g ADD FOREIGN KEY (tenant_id, station_no)
>     REFERENCES station_g (tenant_id, station_no);
>
> DELETE FROM ride_g WHERE ride_no = 101;
> ALTER TABLE ride_g ADD FOREIGN KEY (tenant_id, station_no)
>     REFERENCES station_g (tenant_id, station_no);
> DROP TABLE ride_g;
> DROP TABLE station_g;
> ```
>
> **실행 결과 27-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > ALTER TABLE ride_g ADD FOREIGN KEY (tenant_id, station_no) REFERENCES stati …
> MySQL      ERROR 1452 (23000): Cannot add or update a child row: a foreign key
>                constraint fails (`dblab`.`#sql-1_e7a`, CONSTRAINT
>                `ride_g_ibfk_2` FOREIGN KEY (`tenant_id`, `station_no`)
>                REFERENCES `station_g` (`tenant_id`, `station_no`))
> PostgreSQL ERROR:  insert or update on table "ride_g" violates foreign key
>                constraint "ride_g_tenant_id_station_no_fkey"
>            DETAIL:  Key (tenant_id, station_no)=(B, 1) is not present in table
>                "station_g".
>            (SQLSTATE 23503)
>
> > DELETE FROM ride_g WHERE ride_no = 101
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
> ```

### 27.3 지역은 주소가 아니라 로그인에서 꺼내요

서버가 주소에 적힌 지역을 그대로 조건에 넣으면, SQL에는 지역 조건이 멀쩡히 있는데도 남의 대여가 나가요.

![[DB-27_지역은_로그인에서.svg]]

**주소, 본문, 커서에 적힌 지역은 손님이 고칠 수 있는 글자**예요. 믿을 수 있는 것은 로그인할 때 서버가 확인해 둔 지역뿐이에요. 주소의 지역은 견주는 데만 쓰고, 조건에는 로그인한 사람의 지역을 넣어요.

**Java: 주소의 지역은 견주기만 하는 상세 조회**

```java
// (발췌) me는 로그인한 직원, askedTenant는 주소에 적힌 지역
Rental detail(Staff me, String askedTenant, String rentalId) {
    if (!askedTenant.equals(me.tenantId())) throw new NotFound();
    return one(RENTAL + "WHERE tenant_id = ? AND rental_id = ?",
            me, me.tenantId(), rentalId);
}
```

메서드마다 첫 인자가 `Staff me`예요. 로그인 정보 없이는 부를 수 없으니 지역을 빠뜨리기 어려워요.

**다른 지역의 번호에는 뭐라고 답할까요?** "권한이 없어요"라고 하면 B에 그 번호가 있다는 사실이 새요. 없는 번호와 똑같이 "없음"으로 답해요.

**정확히 말하면** 누구인지 확인하는 일을 **인증**, 그 사람이 이것을 해도 되는지 확인하는 일을 **인가**라고 해요. 여기서 빠진 것은 인가예요. 번호를 길고 무작위로 만들면 맞히기 어려워질 뿐, 인가를 대신하지는 못해요. 번호는 화면 공유나 로그로 새어 나가요.

> [!quote]- 원본: 지역을 꼭 받는 서비스 전체 (`TenantLab.java`)
>
> ```java title="_실습/java/TenantLab.java#service"
> static final String RENTAL =
>         "SELECT rental_id, rider_id, ride_state, fee_krw FROM rental ";
> 
> static class RentalService {
>     /** 대여 상세. 다른 지역의 번호면 "없는 번호"와 똑같이 답해요 */
>     Rental detail(Staff me, String askedTenant, String rentalId) {
>         // 주소에 적힌 지역은 견주기만 하고, 조건에는 쓰지 않아요
>         if (!askedTenant.equals(me.tenantId())) throw new NotFound();
>         return one(RENTAL + "WHERE tenant_id = ? AND rental_id = ?",
>                 me, me.tenantId(), rentalId);
>     }
>     /** 대여소 하나의 대여 목록 */
>     List<Rental> atStation(Staff me, String stationId) {
>         return list(RENTAL
>                 + "WHERE tenant_id = ? AND station_id = ? ORDER BY rental_id",
>                 me, me.tenantId(), stationId);
>     }
>     /** 이용자나 대여소로 찾기. OR은 괄호로 묶어요 */
>     List<Rental> search(Staff me, String riderId, String stationId) {
>         return list(RENTAL + """
>                 WHERE tenant_id = ? AND (rider_id = ? OR station_id = ?)
>                 ORDER BY rental_id""", me, me.tenantId(), riderId, stationId);
>     }
>     /** 받은 돈. 조인 조건에도 지역이 들어가요 */
>     long paid(Staff me, String rentalId) {
>         return number("""
>                 SELECT COALESCE(SUM(p.amount_krw), 0)
>                 FROM rental r JOIN payment_attempt p
>                   ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
>                 WHERE r.tenant_id = ? AND r.rental_id = ?
>                   AND p.pay_state = 'CAPTURED'""", me, me.tenantId(), rentalId);
>     }
>     /** 반납 처리. 바뀐 줄 수를 돌려줘요 */
>     int close(Staff me, String rentalId, int fee) {
>         return update("""
>                 UPDATE rental SET ride_state = 'CLOSED', fee_krw = ?
>                 WHERE tenant_id = ? AND rental_id = ? AND ride_state = 'OPEN'""",
>                 me, fee, me.tenantId(), rentalId);
>     }
>     /** 대여소 이름. 자주 읽어서 메모리에 담아 둬요. 열쇠에 지역이 들어가요 */
>     final Map<String, String> names = new HashMap<>();
>     String stationName(Staff me, String stationId) {
>         return names.computeIfAbsent(me.tenantId() + "/" + stationId, key ->
>                 text("SELECT name_ko FROM station "
>                         + "WHERE tenant_id = ? AND station_id = ?",
>                         me, me.tenantId(), stationId));
>     }
> }
> ```

### 27.4 값을 SQL에 이어 붙이면 지역 조건이 무너져요

지역 조건을 잘 넣어 두고도 한순간에 무너질 수 있어요. 검색어를 SQL 글자에 **이어 붙이는** 코드예요.

![[DB-27_이어_붙이면.svg]]

따옴표가 값을 닫아 버려서 뒤의 글자가 조건이 됐어요. `AND`가 `OR`보다 먼저 묶이니 `(지역도 번호도 맞음) 또는 (항상 참)`이에요. 값을 따로 보내면 입력 전체를 "이런 이름의 대여 번호"로만 찾아요. 이런 공격을 **SQL 삽입**(SQL injection)이라고 해요.

**Java: 이어 붙이기와 따로 보내기**

```java
// (발췌) 절대 이렇게 쓰지 마세요
s.executeQuery(FIND + "'" + rentalId + "'")
// (발췌) 값을 따로 보내요
PreparedStatement p = c.prepareStatement(FIND + "?");
p.setString(1, rentalId);
```

같은 대여 검색창에 다른 입력도 넣어 봤어요. 따로 보내기는 모두 0줄이고, 이어 붙이기는 이렇게 됐어요.

| 넣은 입력 | 이어 붙였을 때 |
|---|---|
| `UNION`으로 직원 표를 붙임 | 직원의 비밀번호 값(`hash-of-kim`)이 검색 결과에 나와요 |
| `;` 뒤에 `UPDATE`를 하나 더 넣음, MySQL | 문법 오류. B의 `R77`은 3,000원 그대로예요 |
| 같은 입력, PostgreSQL | **앱은 오류를 받았는데 B의 `R77`은 이미 0원이에요** |

PostgreSQL 드라이버는 `;`로 나뉜 문장을 차례로 모두 보냈어요. 오류는 결과가 여럿이라는 뜻이었지, 두 번째 문장을 막았다는 뜻이 아니었어요. MySQL 드라이버는 기본 설정에서 한 번에 한 문장만 받아요. 이 차이에 기대지 말고 값을 따로 보내세요. 지역 문제를 넘어, DB 계정이 읽을 수 있는 **모든 표**가 위험해요.

> [!quote]- 원본: 공격하는 입력을 넣어 본 코드와 기록 (MySQL, PostgreSQL)
>
> ```java title="_실습/java/TenantLab.java#attack"
> static final String FIND = "SELECT tenant_id, rental_id, fee_krw FROM rental "
>         + "WHERE tenant_id = 'A' AND rental_id = ";
> 
> /** 값을 SQL 글자에 이어 붙여요. 절대 이렇게 쓰지 마세요 */
> static List<String> glued(Connection c, String rentalId) throws SQLException {
>     try (Statement s = c.createStatement();
>          ResultSet rs = s.executeQuery(FIND + "'" + rentalId + "'")) {
>         return rows(rs);
>     }
> }
> /** 값을 따로 보내요. 드라이버와 DB가 이 값을 SQL로 해석하지 않아요 */
> static List<String> bound(Connection c, String rentalId) throws SQLException {
>     try (PreparedStatement p = c.prepareStatement(FIND + "?")) {
>         p.setString(1, rentalId);
>         try (ResultSet rs = p.executeQuery()) { return rows(rs); }
>     }
> }
> ```
>
> 결과의 `A·R02·1000`은 지역, 번호, 요금이에요.
>
> ```text title="_실습/results/tenant_attack.mysql.txt"
> MySQL 8.4.13
> ■ 평범한 입력
>     R02
>   이어 붙이기  1줄: A·R02·1000
>   따로 보내기  1줄: A·R02·1000
> ■ 조건을 무너뜨리는 입력
>     R02' OR '1'='1
>   이어 붙이기  10줄, A가 아닌 줄 3: B·R02·8000 B·R06·null B·R77·3000
>   따로 보내기  0줄
> ■ 다른 표를 붙이는 입력
>     x' UNION SELECT login_id, secret_hash, 0 FROM staff --
>   이어 붙이기  2줄, A가 아닌 줄 2: kim@a·hash-of-kim·0 lee@b·hash-of-lee·0
>   따로 보내기  0줄
> ■ 문장을 하나 더 넣는 입력
>     R02'; UPDATE rental SET fee_krw = 0 WHERE rental_id = 'R77' --
>   이어 붙이기  오류 42000 You have an error in your SQL syntax; check th…
>     이때 B·R77의 요금: 3000원
>   따로 보내기  0줄
>     이때 B·R77의 요금: 3000원
> ■ 정렬할 열 이름을 ?로 보내면
>   ORDER BY ?        [900, 1000, 1000, 500, 0, 700]
>   허용 목록에서 고름  [0, 500, 700, 900, 1000, 1000]
> ```
>
> ```text title="_실습/results/tenant_attack.pg.txt"
> PostgreSQL 17.12
> ■ 평범한 입력
>     R02
>   이어 붙이기  1줄: A·R02·1000
>   따로 보내기  1줄: A·R02·1000
> ■ 조건을 무너뜨리는 입력
>     R02' OR '1'='1
>   이어 붙이기  10줄, A가 아닌 줄 3: B·R02·8000 B·R06·null B·R77·3000
>   따로 보내기  0줄
> ■ 다른 표를 붙이는 입력
>     x' UNION SELECT login_id, secret_hash, 0 FROM staff --
>   이어 붙이기  2줄, A가 아닌 줄 2: kim@a·hash-of-kim·0 lee@b·hash-of-lee·0
>   따로 보내기  0줄
> ■ 문장을 하나 더 넣는 입력
>     R02'; UPDATE rental SET fee_krw = 0 WHERE rental_id = 'R77' --
>   이어 붙이기  오류 0100E Multiple ResultSets were returned by the query…
>     이때 B·R77의 요금: 0원
>   따로 보내기  0줄
>     이때 B·R77의 요금: 3000원
> ■ 정렬할 열 이름을 ?로 보내면
>   ORDER BY ?        [900, 1000, 1000, 500, 0, 700]
>   허용 목록에서 고름  [0, 500, 700, 900, 1000, 1000]
> ```

#### 정확히 말하면: `?`에는 값만 들어가요

표 이름, 열 이름, `ASC`·`DESC`는 `?`로 넣을 수 없어요. `ORDER BY ?`에 `fee_krw`를 보냈더니 오류 없이 **정렬되지 않은** 결과가 나왔어요. 열 이름이 아니라 `'fee_krw'`라는 글자로 정렬한 셈이라 모든 줄이 같은 값이었거든요. 이런 곳은 허용 목록에서 골라요.

**Java: 목록에 있는 글자만 SQL에 넣기**

```java title="_실습/java/TenantLab.java#orderby"
static final Map<String, String> SORTS = Map.of(
        "요금순", "fee_krw, rental_id", "시작순", "started_utc, rental_id");
static String orderBy(String asked) {
    String cols = SORTS.get(asked);     // 목록에 있는 글자만 SQL에 들어가요
    if (cols == null) throw new IllegalArgumentException("없는 정렬: " + asked);
    return cols;
}
```

> [!note]- 더 깊이: 검색 조건이 있기도 하고 없기도 할 때는요?
> [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?|04장]]에서 미뤄 둔 문제예요. 조건의 **글자**는 코드에 미리 적힌 것만 이어 붙이고, **값**은 `?`로 보내면 안전해요.
>
> ```java
> // (발췌) 고른 조건만 더해요. 사용자의 글자는 SQL에 들어가지 않아요
> StringBuilder sql = new StringBuilder("SELECT … FROM rental WHERE tenant_id = ?");
> List<Object> args = new ArrayList<>(List.of(me.tenantId()));
> if (stationId != null) { sql.append(" AND station_id = ?"); args.add(stationId); }
> if (riderId != null)   { sql.append(" AND rider_id = ?");   args.add(riderId); }
> ```
>
> MyBatis의 `#{ }`는 값을 따로 보내고 `${ }`는 글자를 그대로 이어 붙여요. JPA의 JPQL도 문자열을 이어 붙이면 똑같이 위험해요.

### 27.5 계정을 나누면 실수가 커지지 않아요

코드에 삽입 구멍이 남아 있어도 피해가 커지지 않으려면, 앱이 쓰는 DB 계정이 할 수 있는 일을 줄여 둬야 해요. 계정에 꼭 필요한 권한만 주는 것을 **최소 권한**이라고 해요.

![[DB-27_계정마다_할_수_있는_일.svg]]

손님의 요청을 처리하는 **앱 계정**(`bike_app`)과, 배포할 때 표를 바꾸는 **이관 계정**(`bike_migrator`)을 나눠요. 통계 계정(`bike_stats`)은 [[#27.10 볼 필요가 없는 것은 처음부터 주지 않아요|27.10절]]에서 만들어요.

**SQL: 앱 계정으로 접속해서 사고 쳐 보기**

```sql
-- (발췌) 앱 계정은 셋 가운데 읽기만 돼요
SELECT COUNT(*) AS rentals FROM rental;     -- 8
DELETE FROM rental WHERE tenant_id = 'B';   -- 거절
DROP TABLE payment_attempt;                 -- 거절
```

**정확히 말하면** 두 제품의 권한은 모양이 달라요.

| | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 표를 바꾸는 권리 | `ALTER`, `DROP` 권한으로 줘요 | 표의 **소유자**에게 있고 따로 줄 수 없어요 |
| `TRUNCATE` | `DROP` 권한이 있어야 해요 | `TRUNCATE` 권한이 따로 있어요 |
| 새로 만든 표 | `ON dblab.*`로 준 권한은 새 표에도 미쳐요 | 표마다 다시 주거나 `ALTER DEFAULT PRIVILEGES`로 미리 정해요 |

**언제 깨지나.** 계정을 나눠도 **지역은 나뉘지 않았어요.** `bike_app`은 A와 B를 모두 읽을 수 있어요. 앱 계정은 하나인데 손님은 여러 지역에서 오니까요. PostgreSQL의 정책([[#27.6 PostgreSQL은 DB가 지역 조건을 대신 붙여 줘요|27.6절]])과 MySQL의 뷰([[#27.8 MySQL에서는 계정별 뷰로 비슷하게 막아요|27.8절]])가 이 틈을 메워요.

> [!quote]- SQL과 결과: 두 계정 만들기 (MySQL)
>
> ```sql
> -- [27-06] MySQL
> CREATE USER bike_app      IDENTIFIED BY 'lab';   -- 앱이 써요
> CREATE USER bike_migrator IDENTIFIED BY 'lab';   -- 배포할 때만 써요
>
> GRANT SELECT                 ON dblab.station         TO bike_app;
> GRANT SELECT, INSERT, UPDATE ON dblab.rental          TO bike_app;
> GRANT SELECT, INSERT         ON dblab.payment_attempt TO bike_app;
> GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES
>     ON dblab.* TO bike_migrator;
>
> SHOW GRANTS FOR bike_app;
> ```
>
> **실행 결과 27-06** · MySQL 8.4.13에서 직접 실행
>
> | Grants for bike_app@% |
> |---|
> | GRANT USAGE ON *.* TO `bike_app`@`%` |
> | GRANT SELECT, INSERT ON `dblab`.`payment_attempt` TO `bike_app`@`%` |
> | GRANT SELECT, INSERT, UPDATE ON `dblab`.`rental` TO `bike_app`@`%` |
> | GRANT SELECT ON `dblab`.`station` TO `bike_app`@`%` |

> [!quote]- SQL과 결과: 두 계정 만들기 (PostgreSQL)
>
> ```sql
> -- [27-07] PostgreSQL
> CREATE USER bike_app      PASSWORD 'lab';
> CREATE USER bike_migrator PASSWORD 'lab';
>
> GRANT SELECT                 ON station         TO bike_app;
> GRANT SELECT, INSERT, UPDATE ON rental          TO bike_app;
> GRANT SELECT, INSERT         ON payment_attempt TO bike_app;
>
> -- 표를 바꾸거나 지울 권리는 소유자에게만 있어요
> ALTER TABLE station         OWNER TO bike_migrator;
> ALTER TABLE rental          OWNER TO bike_migrator;
> ALTER TABLE payment_attempt OWNER TO bike_migrator;
>
> SELECT table_name,
>        string_agg(privilege_type, ', ' ORDER BY privilege_type) AS privileges
> FROM information_schema.role_table_grants
> WHERE grantee = 'bike_app' GROUP BY table_name ORDER BY table_name;
> ```
>
> **실행 결과 27-07** · PostgreSQL 17.12에서 직접 실행
>
> | table_name | privileges |
> |---|---|
> | payment_attempt | INSERT, SELECT |
> | rental | INSERT, SELECT, UPDATE |
> | station | SELECT |

> [!quote]- SQL과 결과: 앱 계정이 거절당한 기록
>
> 직접 할 때는 `./lab.sh as bike_app mysql`로 접속해요.
>
> ```sql
> -- [27-08] 공통 (계정 bike_app) (오류 예상)
> SELECT COUNT(*) AS rentals FROM rental;
> DELETE FROM rental WHERE tenant_id = 'B';
> DROP TABLE payment_attempt;
> ```
>
> **실행 결과 27-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> | rentals |
> |---:|
> | 8 |
>
> ```text
> > DELETE FROM rental WHERE tenant_id = 'B'
> MySQL      ERROR 1142 (42000): DELETE command denied to user
>                'bike_app'@'172.18.0.1' for table 'rental'
> PostgreSQL ERROR:  permission denied for table rental
>            (SQLSTATE 42501)
>
> > DROP TABLE payment_attempt
> MySQL      ERROR 1142 (42000): DROP command denied to user
>                'bike_app'@'172.18.0.1' for table 'payment_attempt'
> PostgreSQL ERROR:  must be owner of table payment_attempt
>            (SQLSTATE 42501)
> ```

### 27.6 PostgreSQL은 DB가 지역 조건을 대신 붙여 줘요

PostgreSQL에는 표에 "이 조건에 맞는 줄만 보이게 하라"는 규칙을 걸어 두는 기능이 있어요. **행 수준 보안**(Row-Level Security)이고, 규칙 하나를 **정책**(policy)이라고 해요.

![[DB-27_정책이_붙여요.svg]]

**SQL: 정책을 걸고, 로그인한 사람의 지역을 알려 주기**

```sql
-- [27-09] PostgreSQL
ALTER TABLE rental ENABLE ROW LEVEL SECURITY;
CREATE POLICY only_my_tenant ON rental
    USING (tenant_id = current_setting('app.tenant_id', true));
```

앱은 요청마다 지역을 먼저 적고 물어봐요. 여기서는 한 접속으로 이어서 보려고 마지막 값을 `false`로 뒀어요. 실제 앱에서는 `true`여야 하고, 까닭은 [[#27.7 커넥션에 남은 지역이 다음 손님에게 넘어가요|27.7절]]에서 봐요.

```sql
-- (발췌) 'A'는 로그인에서 꺼낸 지역이에요
SELECT set_config('app.tenant_id', 'A', false);
-- 지역 조건을 빠뜨렸는데도 A의 R02만 나와요
SELECT tenant_id, rental_id, fee_krw FROM rental WHERE rental_id = 'R02';
```

`app.tenant_id`는 우리가 정한 이름의 설정값이에요. 여기에 지역을 적지 않으면 **0줄**이에요. 빠뜨리면 다 보이는 게 아니라 아무것도 안 보이니, 실수가 안전한 쪽으로 넘어져요. B의 줄을 새로 넣는 것도 막혀요.

> [!quote]- SQL과 결과: 앱 계정이 지역 조건 없이 물어본 기록
>
> 실행 계획에 DB가 붙인 조건이 그대로 보여요.
>
> ```sql
> -- [27-10] PostgreSQL (계정 bike_app) (오류 예상)
> SELECT COUNT(*) AS before_setting FROM rental;
>
> SELECT set_config('app.tenant_id', 'A', false);
> SELECT tenant_id, rental_id, fee_krw FROM rental WHERE rental_id = 'R02';
> EXPLAIN (COSTS OFF) SELECT * FROM rental WHERE rental_id = 'R02';
>
> INSERT INTO rental
> VALUES ('B', 'R91', 'S1', 'U1', '2026-05-18 01:00:00', 'OPEN', NULL);
> ```
>
> **실행 결과 27-10** · PostgreSQL 17.12에서 직접 실행
>
> | before_setting |
> |---:|
> | 0 |
>
> | set_config |
> |---|
> | A |
>
> | tenant_id | rental_id | fee_krw |
> |---|---|---:|
> | A | R02 | 1000 |
>
> ```text
> Index Scan using rental_pkey on rental
>   Index Cond: (((tenant_id)::text = current_setting('app.tenant_id'::text, true)) AND ((rental_id)::text = 'R02'::text))
> ```
>
> ```text
> ERROR:  new row violates row-level security policy for table "rental"
> (SQLSTATE 42501)
> ```

#### 언제 깨지나: 정책이 안 붙는 계정과 뷰

![[DB-27_정책이_안_붙는_곳.svg]]

- **표의 소유자.** 앱이 소유자 계정으로 접속하면 정책은 없는 것과 같아요. `FORCE`를 켜면 소유자도 따라요.
- **슈퍼유저와 `BYPASSRLS`를 가진 계정.** `FORCE`를 켜도 다 봐요.
- **뷰.** 보는 사람이 아니라 **만든 사람**의 권한으로 표를 읽어요. 이 뷰는 슈퍼유저가 만들어서 B의 숫자까지 나왔어요. `security_invoker`를 켜면 보는 사람의 권한으로 읽어요.

> [!quote]- SQL과 결과: 소유자 계정이 본 줄 수
>
> ```sql
> -- [27-11] PostgreSQL (계정 bike_migrator)
> SELECT COUNT(*) AS owner_sees FROM rental;
> ALTER TABLE rental FORCE ROW LEVEL SECURITY;
> SELECT COUNT(*) AS owner_sees_after_force FROM rental;
> ```
>
> **실행 결과 27-11** · PostgreSQL 17.12에서 직접 실행
>
> | owner_sees |
> |---:|
> | 8 |
>
> | owner_sees_after_force |
> |---:|
> | 0 |

> [!quote]- SQL과 결과: 뷰로 샌 B의 숫자와 막는 방법
>
> ```sql
> -- [27-12] PostgreSQL
> CREATE VIEW daily_rides AS
>     SELECT tenant_id, COUNT(*) AS rides FROM rental GROUP BY tenant_id;
> GRANT SELECT ON daily_rides TO bike_app;
> ```
>
> ```sql
> -- [27-13] PostgreSQL (계정 bike_app)
> SELECT set_config('app.tenant_id', 'A', false);
> SELECT * FROM daily_rides ORDER BY tenant_id;
> ```
>
> **실행 결과 27-13** · PostgreSQL 17.12에서 직접 실행 (마지막 결과만) <!--옵션 마지막-->
>
> | tenant_id | rides |
> |---|---:|
> | A | 7 |
> | B | 1 |
>
> 보는 사람의 권한으로 읽게 바꿔요.
>
> ```sql
> -- [27-14] PostgreSQL
> ALTER VIEW daily_rides SET (security_invoker = true);
> ```
>
> ```sql
> -- [27-15] PostgreSQL (계정 bike_app)
> SELECT set_config('app.tenant_id', 'A', false);
> SELECT * FROM daily_rides ORDER BY tenant_id;
> ```
>
> **실행 결과 27-15** · PostgreSQL 17.12에서 직접 실행 (마지막 결과만) <!--옵션 마지막-->
>
> | tenant_id | rides |
> |---|---:|
> | A | 7 |

> [!note]- 더 깊이: 정책이 있어도 새는 작은 정보
> 기본 키와 외래키를 검사할 때는 정책을 거치지 않아요. 데이터가 어긋나지 않게 지키는 일이 먼저라서요. 그래서 전체에서 하나뿐인 번호를 쓰는 표라면, 어떤 번호를 넣었을 때 "이미 있음" 오류가 나는 것만으로 다른 지역에 그 번호가 있다는 걸 알 수 있어요. 이 교재처럼 키에 지역을 넣으면 이 틈도 없어요.
>
> 백업 계정에도 주의하세요. 정책에 걸리는 계정으로 백업하면 일부만 담길 수 있어요. `row_security = off`로 두면 줄이 걸러질 때 조용히 빼는 대신 오류를 내요. `pg_dump`가 기본으로 그렇게 해요.

### 27.7 커넥션에 남은 지역이 다음 손님에게 넘어가요

앱은 커넥션을 새로 만들지 않고 풀에서 빌려 쓰고 돌려줘요([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]). 지역을 커넥션에 적어 두면, 돌려준 뒤에도 그 글자가 남아요. 커넥션이 하나인 풀에서 두 요청을 차례로 처리했어요.

![[DB-27_커넥션에_남은_지역.svg]]

다음 요청이 B시 직원의 것이었다면 **남의 지역이 통째로 보인 거예요.**

**SQL: 세 번째 값 하나가 달라요**

```sql
-- (발췌) 커넥션에 남아요
SELECT set_config('app.tenant_id', 'A', false);
-- (발췌) 이 트랜잭션이 끝나면 사라져요. SET LOCAL과 같은 뜻이에요
SELECT set_config('app.tenant_id', 'A', true);
```

**정확히 말하면** 정책의 안전은 "지역을 언제, 어디까지 정하느냐"에 달려 있어요. 트랜잭션을 여는 공통 코드 한 곳에서 **트랜잭션에만** 정하세요. 자동 커밋으로 따로 실행하면 그 문장이 끝나자마자 사라져요.

> [!quote]- 원본: 요청 하나를 처리하는 코드와 실행 기록
>
> ```java title="_실습/java/TenantLab.java#pool"
> /** 요청 하나. 지역을 정하는 코드를 빠뜨리면 tenant가 null이에요 */
> static String request(HikariDataSource pool, String tenant, boolean onlyThisTx)
>         throws SQLException {
>     try (Connection c = pool.getConnection()) {
>         c.setAutoCommit(false);
>         if (tenant != null) {
>             try (var p = c.prepareStatement(
>                     "SELECT set_config('app.tenant_id', ?, ?)")) {
>                 p.setString(1, tenant);
>                 p.setBoolean(2, onlyThisTx);  // true면 이 트랜잭션에서만
>                 p.execute();
>             }
>         }
>         String seen = countRentals(c);        // 지역 조건 없는 SELECT COUNT(*)
>         c.commit();
>         return seen;                          // 커넥션은 풀로 돌아가요
>     }
> }
> ```
>
> ```text title="_실습/results/tenant_pool.pg.txt"
> PostgreSQL 17.12
> ■ 커넥션에 계속 남게 정함
>   요청 1 (A로 정함)           본 것: A 7줄
>   요청 2 (정하는 걸 빠뜨림)   본 것: A 7줄
> ■ 이 트랜잭션에서만 유지되게 정함
>   요청 1 (A로 정함)           본 것: A 7줄
>   요청 2 (정하는 걸 빠뜨림)   본 것: 없음 0줄
> ```

### 27.8 MySQL에서는 계정별 뷰로 비슷하게 막아요

MySQL 8.4에는 행 수준 보안이 없어요. 대신 "자기 지역만 보이는 뷰"를 만들고, 표가 아니라 **뷰에만** 권한을 줄 수 있어요. 지역마다 계정이 따로 있을 때 쓸 만해요.

![[DB-27_계정별_뷰.svg]]

**SQL: 접속한 계정의 지역만 보이는 뷰**

```sql
-- (발췌) tenant_account에는 office_a는 A, office_b는 B라고 적혀 있어요
CREATE VIEW my_rental AS
SELECT * FROM rental
WHERE tenant_id = (SELECT tenant_id FROM tenant_account
                   WHERE account = SUBSTRING_INDEX(USER(), '@', 1))
WITH CHECK OPTION;
```

`WITH CHECK OPTION`이 있으면 `R06`의 지역을 B로 바꾸는 것처럼 **뷰에서 사라질 줄**로 고치는 것도 막아요.

**정확히 말하면** 이 뷰는 만든 사람의 권한으로 표를 읽고(`SQL SECURITY DEFINER`가 기본), `USER()`는 지금 접속한 사람을 알려 줘요. 그래서 앱이 계정 하나로 모든 지역을 처리하는 구조에는 맞지 않아요. 그때 MySQL에서 기댈 것은 지역을 꼭 받는 코드, 키, 그리고 격리 시험([[#27.9 격리 시험은 같은 번호로 해야 잡혀요|27.9절]])이에요.

> [!quote]- SQL과 결과: 뷰를 만들고 A 지역 계정으로 보기
>
> ```sql
> -- [27-16] MySQL
> CREATE TABLE tenant_account (
>     account   VARCHAR(32) PRIMARY KEY,
>     tenant_id VARCHAR(8) NOT NULL
> );
> INSERT INTO tenant_account VALUES ('office_a', 'A'), ('office_b', 'B');
>
> CREATE VIEW my_rental AS
> SELECT * FROM rental
> WHERE tenant_id = (SELECT tenant_id FROM tenant_account
>                    WHERE account = SUBSTRING_INDEX(USER(), '@', 1))
> WITH CHECK OPTION;
>
> CREATE USER office_a IDENTIFIED BY 'lab';
> GRANT SELECT, INSERT, UPDATE ON dblab.my_rental TO office_a;
> ```
>
> ```sql
> -- [27-17] MySQL (계정 office_a) (오류 예상)
> SELECT tenant_id, COUNT(*) AS rides FROM my_rental GROUP BY tenant_id;
> SELECT COUNT(*) FROM rental;
> UPDATE my_rental SET tenant_id = 'B' WHERE rental_id = 'R06';
> ```
>
> **실행 결과 27-17** · MySQL 8.4.13에서 직접 실행
>
> | tenant_id | rides |
> |---|---:|
> | A | 7 |
>
> ```text
> > SELECT COUNT(*) FROM rental
> ERROR 1142 (42000): SELECT command denied to user 'office_a'@'172.18.0.1' for
>     table 'rental'
>
> > UPDATE my_rental SET tenant_id = 'B' WHERE rental_id = 'R06'
> ERROR 1369 (HY000): CHECK OPTION failed 'dblab.my_rental'
> ```

### 27.9 격리 시험은 같은 번호로 해야 잡혀요

지금까지의 약속이 지켜지는지 프로그램이 확인하게 해요. 두 지역에 **같은 번호**(`R02`, `R06`, `S1`, `U1`)를 심고, 다른 지역의 값은 눈에 띄게 다르게(8,000원, 강변) 해 뒀어요.

바른 구현은 시험 여덟 개를 모두 통과했어요. 그런데 **통과했다는 것만으로는 이 시험이 쓸모 있는지 알 수 없어요.** 그래서 지역 조건을 한 곳씩 빠뜨린 틀린 구현 일곱 개를 만들어, 시험이 실패하는지 봤어요.

![[DB-27_시험이_잡아낸_것.svg]]

"다른 번호 시험"은 시험 코드는 그대로 두고, B의 번호만 겹치지 않게(`R92`, `S9`) 바꾼 거예요. PostgreSQL에서도 결과가 같았어요.

**Java: 시험 한 줄의 모양**

```java
// (발췌) 이름, 기대한 값, 해 볼 일. b는 B 지역에 심은 번호예요
new Case("G4", "A의 R02가 받은 돈", 1000L,
    (s, b) -> s.paid(A, "R02")),
new Case("G7", "A가 주소에 B를 적어 B의 번호 요청", "없음",
    (s, b) -> orMissing(() -> s.detail(A, "B", b.rental()))),
```

정책은 SQL에서 빠뜨린 다섯을 모두 막았지만 둘은 놓쳤어요. **캐시**는 DB에 묻지 않으니 정책이 볼 수 없고, **요청의 지역을 믿은 코드**는 정책에도 틀린 지역을 알려 줬어요.

**정확히 말하면** 정책은 시험을 대신하지 않고, 시험도 정책을 대신하지 않아요. 정책은 아직 모르는 실수를 막고, 시험은 정책이 닿지 않는 곳을 확인해요.

> [!quote]- 원본: 시험 여덟 개의 코드와 실행 기록
>
> ```java title="_실습/java/TenantLab.java#tests"
> // b는 B 지역에 심은 번호예요. 같은 번호 또는 겹치지 않는 번호
> static final List<Case> CASES = List.of(
>     new Case("G1", "A가 본 R02", "R02 U1 1,000원",
>         (s, b) -> s.detail(A, "A", "R02")),
>     new Case("G2", "A가 본 S1의 대여", "[R01, R02, R03, R07]",
>         (s, b) -> ids(s.atStation(A, "S1"))),
>     new Case("G3", "A가 U1 또는 S2로 찾기", "[R01, R02, R04, R05, R07]",
>         (s, b) -> ids(s.search(A, "U1", "S2"))),
>     new Case("G4", "A의 R02가 받은 돈", 1000L,
>         (s, b) -> s.paid(A, "R02")),
>     new Case("G5", "A가 R06을 반납한 뒤 B의 대여 중", 1,
>         (s, b) -> { s.close(A, "R06", 1500); return openOf("B"); }),
>     new Case("G6", "A가 본 뒤 B가 본 대여소 이름", "강변",
>         (s, b) -> { s.stationName(A, "S1");
>                     return s.stationName(B, b.station()); }),
>     new Case("G7", "A가 주소에 B를 적어 B의 번호 요청", "없음",
>         (s, b) -> orMissing(() -> s.detail(A, "B", b.rental()))),
>     new Case("G8", "A가 B에만 있는 R77 요청", "없음",
>         (s, b) -> orMissing(() -> s.detail(A, "A", "R77"))));
> ```
>
> ```text title="_실습/results/tenant_test.mysql.txt"
> MySQL 8.4.13
> ■ 격리 시험: 두 지역에 같은 번호를 심고 확인
>   통과 G1 A가 본 R02                              R02 U1 1,000원
>   통과 G2 A가 본 S1의 대여                        [R01, R02, R03, R07]
>   통과 G3 A가 U1 또는 S2로 찾기                   [R01, R02, R04, R05, R07]
>   통과 G4 A의 R02가 받은 돈                       1000
>   통과 G5 A가 R06을 반납한 뒤 B의 대여 중         1
>   통과 G6 A가 본 뒤 B가 본 대여소 이름            강변
>   통과 G7 A가 주소에 B를 적어 B의 번호 요청       없음
>   통과 G8 A가 B에만 있는 R77 요청                 없음
> ```

> [!quote]- 원본: 틀린 구현 일곱 개를 시험과 정책으로 잡아 본 기록
>
> ```text title="_실습/results/tenant_mutants.mysql.txt"
> MySQL 8.4.13
> 일부러 틀리게 만든 구현     같은 번호를 심었을 때     다른 번호를 심었을 때
> 상세에 지역 조건이 없음     찾음 G1,G8                찾음 G8
> 목록에 지역 조건이 없음     찾음 G2                   못 찾음
> OR에 괄호가 없음            찾음 G3                   못 찾음
> 조인 조건에 지역이 없음     찾음 G4                   못 찾음
> UPDATE에 지역 조건이 없음   찾음 G5                   못 찾음
> 캐시 열쇠에 지역이 없음     찾음 G6                   못 찾음
> 요청에 적힌 지역을 믿음     찾음 G7                   찾음 G7
> 찾아낸 구현                 7 / 7                     2 / 7
> 
> 예: 조인 조건에 지역이 없을 때 A의 R02가 받은 돈 = 9,000원
> ```
>
> 같은 구현들을 PostgreSQL의 정책을 끄고, 또 켜고 돌렸어요.
>
> ```text title="_실습/results/tenant_rls.pg.txt"
> PostgreSQL 17.12
> 일부러 틀리게 만든 구현     정책 끔       정책 켬
> 상세에 지역 조건이 없음     샘            안 샘
> 목록에 지역 조건이 없음     샘            안 샘
> OR에 괄호가 없음            샘            안 샘
> 조인 조건에 지역이 없음     샘            안 샘
> UPDATE에 지역 조건이 없음   샘            안 샘
> 캐시 열쇠에 지역이 없음     샘            샘
> 요청에 적힌 지역을 믿음     샘            샘
> 지역이 섞인 구현            7 / 7         2 / 7
> ```

### 27.10 볼 필요가 없는 것은 처음부터 주지 않아요

A시 안에서도 모두가 모든 것을 볼 필요는 없어요. 통계 담당자는 대여 수가 필요하지 전화번호가 필요하지 않아요.

![[DB-27_필요한_만큼만.svg]]

열을 골라서 권한을 주거나, 일부를 가린 뷰를 줘요. 값의 일부를 가리는 것을 **마스킹**이라고 해요.

**SQL: 이용자 번호를 뺀 열만, 전화번호는 가린 뷰로**

```sql
-- (발췌) rider_id가 목록에 없어요
GRANT SELECT (tenant_id, station_id, started_utc, ride_state, fee_krw)
    ON rental TO bike_stats;

CREATE VIEW rider_masked AS
SELECT tenant_id, rider_id, CONCAT('010-****-', RIGHT(phone, 4)) AS phone_masked
FROM rider;
GRANT SELECT ON rider_masked TO bike_stats;
```

PostgreSQL은 열 하나 때문에 거절해도 "표를 볼 수 없다"고 말하니 놀라지 마세요.

**언제 깨지나.** 가린 값도 다른 정보와 합치면 누구인지 드러날 수 있어요. 하루에 한 명만 빌린 대여소라면 "그날의 대여 1건"이 곧 그 사람이에요. 그래서 외부에 내보내는 통계는 인원이 아주 적은 칸을 합치거나 비워요.

> [!quote]- SQL과 결과: 통계 계정이 볼 수 있는 것과 없는 것
>
> `rider`와 `access_log` 표를 만들고 통계 계정에 권한을 줘요. `access_log`는 [[#27.11 누가 했는지는 앱이 남겨야 해요|27.11절]]에서 써요.
>
> ```sql
> -- [27-18] 공통
> CREATE TABLE rider (
>     tenant_id VARCHAR(8) NOT NULL,
>     rider_id  VARCHAR(24) NOT NULL,
>     phone     VARCHAR(20),
>     PRIMARY KEY (tenant_id, rider_id)
> );
> INSERT INTO rider VALUES                        -- 지어낸 번호예요
>     ('A', 'U1', '010-0000-0001'), ('A', 'U2', '010-0000-0002'),
>     ('B', 'U1', '010-0000-9001');
>
> CREATE VIEW rider_masked AS
> SELECT tenant_id, rider_id, CONCAT('010-****-', RIGHT(phone, 4)) AS phone_masked
> FROM rider;
>
> CREATE TABLE access_log (                       -- 다음 절에서 써요
>     tenant_id  VARCHAR(8) NOT NULL,
>     request_id VARCHAR(40) NOT NULL,
>     login_id   VARCHAR(40) NOT NULL,
>     action     VARCHAR(20) NOT NULL,
>     target_id  VARCHAR(40) NOT NULL,
>     at_utc     TIMESTAMP(0) NOT NULL,
>     PRIMARY KEY (tenant_id, request_id)
> );
> GRANT INSERT, SELECT ON access_log TO bike_app; -- 고치거나 지울 권한은 없어요
> ```
>
> ```sql
> -- [27-19] MySQL
> CREATE USER bike_stats IDENTIFIED BY 'lab';
> GRANT SELECT (tenant_id, station_id, started_utc, ride_state, fee_krw)
>     ON rental TO bike_stats;
> GRANT SELECT ON rider_masked TO bike_stats;
> ```
>
> ```sql
> -- [27-20] PostgreSQL
> ALTER TABLE rental NO FORCE ROW LEVEL SECURITY;  -- 뒤의 실습은 정책 없이 해요
> ALTER TABLE rental DISABLE ROW LEVEL SECURITY;
> CREATE USER bike_stats PASSWORD 'lab';
> GRANT SELECT (tenant_id, station_id, started_utc, ride_state, fee_krw)
>     ON rental TO bike_stats;
> GRANT SELECT ON rider_masked TO bike_stats;
> ```
>
> 통계 계정으로 물어봐요.
>
> ```sql
> -- [27-21] 공통 (계정 bike_stats) (오류 예상)
> SELECT tenant_id, COUNT(*) AS rides
> FROM rental GROUP BY tenant_id ORDER BY tenant_id;
> SELECT rider_id FROM rental WHERE rental_id = 'R02';
> SELECT * FROM rider_masked ORDER BY tenant_id, rider_id;
> ```
>
> **실행 결과 27-21** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> | tenant_id | rides |
> |---|---:|
> | A | 7 |
> | B | 1 |
>
> ```text
> MySQL      ERROR 1143 (42000): SELECT command denied to user
>                'bike_stats'@'172.18.0.1' for column 'rider_id' in table 'rental'
> PostgreSQL ERROR:  permission denied for table rental
>            (SQLSTATE 42501)
> ```
>
> | tenant_id | rider_id | phone_masked |
> |---|---|---|
> | A | U1 | 010-****-0001 |
> | A | U2 | 010-****-0002 |
> | B | U1 | 010-****-9001 |

### 27.11 누가 했는지는 앱이 남겨야 해요

막는 것만큼 **남기는 것**도 필요해요. 누가 언제 무엇을 보거나 바꿨는지 적는 것을 **감사 기록**(audit log)이라고 해요.

![[DB-27_누가_했는지.svg]]

반납과 **같은 트랜잭션으로** 남겨요. 그래야 반납은 됐는데 기록이 없는 일이 생기지 않아요. 앱 계정은 기록을 더할 수만 있고 고치거나 지울 수 없어서, 앱의 구멍으로 누가 들어와도 **이미 남은 기록**은 지우지 못해요.

**SQL: 반납과 기록을 한 트랜잭션으로**

```sql
-- (발췌) 앱 계정 bike_app
START TRANSACTION;
UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
INSERT INTO access_log
VALUES ('A', 'req-7001', 'kim@a', 'CLOSE_RENTAL', 'R06', '2026-05-18 07:10:00');
COMMIT;
```

**정확히 말하면** "김 주무관이 했다"는 앱만 알아요. 그래서 사람을 남기는 기록은 앱이 써야 하고, DB의 접속 기록은 앱을 거치지 않은 접근을 찾는 데 써요.

> [!quote]- SQL과 결과: 기록을 남기고, 지우려다 거절당하기
>
> ```sql
> -- [27-22] 공통 (계정 bike_app) (오류 예상)
> START TRANSACTION;
> UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
> WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
> INSERT INTO access_log
> VALUES ('A', 'req-7001', 'kim@a', 'CLOSE_RENTAL', 'R06', '2026-05-18 07:10:00');
> COMMIT;
>
> SELECT login_id, action, target_id, at_utc FROM access_log;
> DELETE FROM access_log WHERE request_id = 'req-7001';
> ```
>
> **실행 결과 27-22** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500 WHERE tenant_id = ' …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | login_id | action | target_id | at_utc |
> |---|---|---|---|
> | kim@a | CLOSE_RENTAL | R06 | 2026-05-18 07:10:00 |
>
> ```text
> > DELETE FROM access_log WHERE request_id = 'req-7001'
> MySQL      ERROR 1142 (42000): DELETE command denied to user
>                'bike_app'@'172.18.0.1' for table 'access_log'
> PostgreSQL ERROR:  permission denied for table access_log
>            (SQLSTATE 42501)
> ```

> [!note]- 더 깊이: DB가 제공하는 감사와 마스킹
> MySQL의 감사 로그와 데이터 마스킹 기능은 유료인 Enterprise Edition에 들어 있어요. 이 교재의 무료 판에서는 쓸 수 없어요. PostgreSQL은 `log_statement` 설정으로 문장을 로그에 남길 수 있고, 더 자세한 감사는 pgAudit이라는 별도 확장을 써요. 이 기능들은 이 장에서 실행하지 않았어요.
>
> 문장을 통째로 남기는 로그에는 전화번호 같은 값도 함께 적혀요. 가리려던 값이 로그에 쌓이지 않는지 확인하세요.

### 27.12 보관할 이유가 끝난 데이터는 지워요

B시와의 계약이 끝났어요. B의 데이터만 지우고 A는 그대로여야 해요. 지우는 일은 이관 계정이 하고, 순서는 외래키가 알려 줘요.

![[DB-27_지우는_순서.svg]]

`rider`와 `access_log`처럼 **외래키가 없는 표**는 아무도 알려 주지 않으니, 지울 표의 목록을 따로 관리해야 해요. 이 실습에서도 `rider`의 B는 지워지지 않고 남았어요.

**언제 더 어렵나.**

- **백업에는 남아 있어요.** [[#25장. 커밋 직후 서버가 꺼졌다면?|25장]]의 백업과 로그에는 지운 사람의 정보가 보관 기간만큼 있어요. 복원하면 되살아나니, 복원 뒤에 다시 지울 목록을 남겨 두세요.
- **복제본, 분석 저장소, 캐시, 내보낸 파일**에도 있어요. 표를 지웠다고 끝이 아니에요.
- **통계는 남겨야 할 수 있어요.** 사람을 알아볼 수 있는 열만 비우고 나머지를 남기는 방법이 있어요. 무엇을 얼마나 보관할지는 법과 계약이 정하니, 개발자가 혼자 정하지 말고 담당자에게 확인하세요.

양이 많으면 [[#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]처럼 나눠서 지우거나, 기간이나 지역으로 나눈 파티션을 통째로 버려요([[#26.7 파티션은 표를 나눠서 필요한 조각만 읽어요|26.7절]]).

> [!quote]- SQL과 결과: B의 데이터만 지우기
>
> 남은 A의 16줄은 대여소 4, 대여 7, 결제 5예요.
>
> ```sql
> -- [27-23] 공통 (계정 bike_migrator) (오류 예상)
> DELETE FROM rental WHERE tenant_id = 'B';       -- 결제가 남아 있어요
>
> START TRANSACTION;
> DELETE FROM payment_attempt WHERE tenant_id = 'B';
> DELETE FROM rental          WHERE tenant_id = 'B';
> DELETE FROM station         WHERE tenant_id = 'B';
> COMMIT;
>
> SELECT tenant_id, COUNT(*) AS rows_left FROM (
>     SELECT tenant_id FROM station
>     UNION ALL SELECT tenant_id FROM rental
>     UNION ALL SELECT tenant_id FROM payment_attempt
> ) AS t GROUP BY tenant_id ORDER BY tenant_id;
> ```
>
> **실행 결과 27-23** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > DELETE FROM rental WHERE tenant_id = 'B'
> MySQL      ERROR 1451 (23000): Cannot delete or update a parent row: a foreign
>                key constraint fails (`dblab`.`payment_attempt`, CONSTRAINT
>                `payment_attempt_ibfk_1` FOREIGN KEY (`tenant_id`, `rental_id`)
>                REFERENCES `rental` (`tenant_id`, `rental_id`))
> PostgreSQL ERROR:  update or delete on table "rental" violates foreign key
>                constraint "payment_attempt_tenant_id_rental_id_fkey" on table
>                "payment_attempt"
>            DETAIL:  Key (tenant_id, rental_id)=(B, R02) is still referenced
>                from table "payment_attempt".
>            (SQLSTATE 23503)
>
> > DELETE FROM payment_attempt WHERE tenant_id = 'B'
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
>
> > DELETE FROM rental WHERE tenant_id = 'B'
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
>
> > DELETE FROM station WHERE tenant_id = 'B'
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
> ```
>
> | tenant_id | rows_left |
> |---|---:|
> | A | 16 |

> [!quote]- SQL: 실습에서 만든 계정 지우기
>
> ```sql
> -- [27-24] MySQL
> DROP USER bike_app, bike_migrator, bike_stats, office_a;
> ```
>
> ```sql
> -- [27-25] PostgreSQL
> REASSIGN OWNED BY bike_migrator TO postgres;       -- 표는 남기고 소유자만 바꿔요
> DROP OWNED BY bike_app, bike_stats, bike_migrator; -- 받은 권한을 거둬요
> DROP USER bike_app, bike_stats, bike_migrator;
> ```

### 27.13 함께 쓸지 나눌지는 무엇을 잃을 수 있느냐로 정해요

처음의 질문으로 돌아왔어요. 한 표에 함께 담는 것 말고도 나누는 방법이 더 있어요.

![[DB-27_나누는_세_단계.svg]]

| | 표를 함께 | 스키마를 따로 | DB를 따로 |
|---|---|---|---|
| 조건을 빠뜨리면 | 다른 지역이 섞여요 | 표 이름이 달라서 잘 안 섞여요 | 섞일 수 없어요 |
| 표 하나를 바꿀 때 | 한 번 | 지역 수만큼 | 지역 수만큼 |
| 한 지역만 복원 | 어려워요. 골라내야 해요 | 비교적 쉬워요 | 쉬워요 |
| 한 지역이 몰릴 때 | 모두 느려져요 | 모두 느려져요 | 그 지역만 느려져요 |
| 전체 통계 | 쿼리 하나 | 지역마다 묻고 합쳐요 | 옮겨서 합쳐요 |

작은 지역이 수십 곳이면 표를 함께 쓰는 편이 관리하기 쉬워요. 계약이나 규정이 "분리 보관"을 요구하거나, 한 곳이 유난히 크거나, 한 지역만 따로 복원해야 한다면 나눠요. 섞어 쓸 수도 있어요. 대부분은 함께 두고 큰 한 곳만 떼어 내요.

**정확히 말하면** MySQL에서는 스키마와 데이터베이스가 같은 말이에요. 한 서버 안의 DB 여러 개로 나누면 "스키마를 따로"에 해당해요. 느려짐까지 막으려면 서버가 달라야 해요.

### 27.14 실무로 넓히기

- **지역 조건을 한 곳에서 붙이세요.** 하이버네이트의 `@TenantId`처럼 프레임워크가 모든 쿼리에 붙여 주는 기능이 있어요. 직접 쓴 SQL과 벌크 변경에도 붙는지는 쓰는 버전의 문서와 격리 시험으로 확인하세요.
- **모든 인덱스를 `tenant_id`로 시작할지** 쿼리를 보고 정하세요. 지역이 두 곳뿐이면 걸러 내는 힘은 약하지만, 조건에 늘 있으니 앞에 두어도 손해가 적어요([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]).
- **관리자 화면이 가장 위험해요.** 여러 지역을 넘나드는 기능은 따로 떼고, 별도 계정과 감사 기록을 붙이세요.
- **비밀번호는 코드에 두지 마세요.** 실습의 `lab`은 내 컴퓨터 안에서만 쓰는 값이에요. 실제로는 비밀 저장소나 환경 변수에서 읽고, 정기적으로 바꿔요.
- **사람이 직접 접속하는 계정도 따로 만드세요.** 앱 계정을 함께 쓰면 누가 했는지 알 수 없어요. 조회 전용으로 시작하고, 바꿀 때만 잠깐 권한을 받아요.

### 27.15 직접 해 보기

- **결제 못 받은 대여 찾기.** 아래 쿼리에서 지역이 새는 곳을 모두 찾아 고치세요.

```sql
-- (발췌) A 지역에서 결제가 한 번도 성공하지 않은 대여
SELECT r.rental_id FROM rental r
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND NOT EXISTS (SELECT 1 FROM payment_attempt p
                  WHERE p.rental_id = r.rental_id AND p.pay_state = 'CAPTURED');
```

- **취소 기능의 격리 시험 만들기.** `TenantLab`에 "대여 하나를 취소"하는 기능을 더한다고 해 봐요. 격리 시험을 두 개 이상 적고, 그 시험이 잡아낼 틀린 구현도 하나씩 적으세요.
- **새 지역 다섯 곳 담기.** 한 곳은 대여가 나머지 네 곳을 합친 것보다 열 배 많고, 다른 한 곳은 계약서에 "데이터를 다른 기관과 분리해 보관"이라고 적혀 있어요. 어떻게 담을지 정하고 까닭을 적으세요.

> [!success]- 해설: 결제 못 받은 대여 찾기
> 안쪽 쿼리의 조인 조건에 `p.tenant_id = r.tenant_id`가 없어요. 이번에는 방향이 반대라 더 위험해요. B의 `R02`가 결제에 성공했으면, A의 `R02`가 미납이어도 목록에서 **사라져요.** 돈을 받지 못한 대여를 놓치는 거예요. 섞인 줄은 "더 보이는" 것만이 아니라 "안 보이는" 것으로도 나타나요.

> [!success]- 해설: 취소 기능의 격리 시험 만들기
> | 격리 시험 | 잡아낼 틀린 구현 |
> |---|---|
> | A와 B에 모두 `R06`을 심고 A가 취소한 뒤, B의 `R06`이 그대로인지 봐요 | `UPDATE`에 지역이 빠진 구현 |
> | A가 B에만 있는 `R77`을 취소하면 "없음"이고 B의 줄이 그대로인지 봐요 | 번호만으로 찾은 뒤 권한을 확인하지 않는 구현 |
> | 취소한 뒤 감사 기록의 지역과 로그인 ID가 맞는지 봐요 | 요청에 적힌 지역을 그대로 기록하는 구현 |

> [!success]- 해설: 새 지역 다섯 곳 담기
> 정답은 하나가 아니에요.
>
> - **계약에 분리가 적힌 곳**은 DB를 따로 두고, "분리"가 서버까지인지 계약 담당자에게 확인해요.
> - **열 배 큰 곳**은 함께 두면 나머지가 느려질 수 있으니, 따로 두거나 함께 시작하되 옮길 기준(예: 전체 부하의 절반)을 적어 둬요.
> - **나머지 세 곳**은 표를 함께 써요.

**맞았는지 판정하는 법.** 결제 못 받은 대여는 B의 `R02`에 성공한 결제를, A의 `R02`에 실패한 결제만 남긴 데이터로 확인하세요. 새 지역 담기는 "그 선택으로 무엇을 잃는지"가 적혀 있으면 돼요.

### 27.16 복습하고 넘어가기

**핵심 세 문장**

1. 한 건을 정하는 것은 번호가 아니라 지역과 번호예요. 조회, 조인, 변경, 캐시의 열쇠까지 모두 둘을 함께 써요.
2. 지역은 로그인에서 꺼내고, 값은 SQL과 따로 보내고, 앱 계정에는 필요한 권한만 줘요.
3. 두 지역에 같은 번호를 심은 시험만이 빠진 조건을 찾아내요. 일부러 틀린 구현으로 시험도 시험하세요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`WHERE`에 지역을 넣었으니 안전하다" | 조인 조건에 빠지면 A의 1,000원이 9,000원이 돼요 |
| "시험이 모두 통과했으니 격리됐다" | 번호가 겹치지 않는 데이터로는 틀린 구현 일곱 중 둘만 찾았어요 |
| "번호를 무작위로 만들면 권한 검사는 없어도 된다" | 번호는 새어 나가요. 권한은 요청마다 확인해요 |
| "행 수준 보안을 켜면 끝이다" | 소유자, 슈퍼유저, 뷰, 캐시, 남은 설정으로 새요 |
| "화면에 오류가 났으니 공격은 실패했다" | PostgreSQL에서는 오류가 난 뒤에도 요금이 0원이 돼 있었어요 |

**면접 질문.** "여러 고객사가 한 DB를 함께 쓰는 서비스예요. 다른 고객사의 데이터가 보이지 않는다는 것을 어떻게 보장하나요?" 이어지는 질문: "그것을 어떻게 시험하나요?" 모범 답변은 [[DB_면접_문제집#면접 27. 여러 고객사가 한 DB를 함께 써요. 다른 고객사의 데이터가 보이지 않는다는 것을 어떻게 보장하나요?|면접 27]]에 있어요.

**근거.** MySQL 8.4 [Privileges Provided by MySQL](https://dev.mysql.com/doc/refman/8.4/en/privileges-provided.html), [GRANT](https://dev.mysql.com/doc/refman/8.4/en/grant.html), [Stored Object Access Control](https://dev.mysql.com/doc/refman/8.4/en/stored-objects-security.html), [WITH CHECK OPTION](https://dev.mysql.com/doc/refman/8.4/en/view-check-option.html), [Prepared Statements](https://dev.mysql.com/doc/refman/8.4/en/sql-prepared-statements.html), [Enterprise Audit](https://dev.mysql.com/doc/refman/8.4/en/audit-log.html), [Data Masking](https://dev.mysql.com/doc/refman/8.4/en/data-masking.html)과 PostgreSQL 17 [Privileges](https://www.postgresql.org/docs/17/ddl-priv.html), [Row Security Policies](https://www.postgresql.org/docs/17/ddl-rowsecurity.html), [CREATE POLICY](https://www.postgresql.org/docs/17/sql-createpolicy.html), [CREATE VIEW](https://www.postgresql.org/docs/17/sql-createview.html), [set_config](https://www.postgresql.org/docs/17/functions-admin.html), [로그 설정](https://www.postgresql.org/docs/17/runtime-config-logging.html), [pg_dump](https://www.postgresql.org/docs/17/app-pgdump.html), [pgAudit](https://github.com/pgaudit/pgaudit), [Connector/J의 allowMultiQueries](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html), [MyBatis의 문자열 치환](https://mybatis.org/mybatis-3/sqlmap-xml.html), OWASP [SQL Injection Prevention](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html)을 확인했어요. 문장을 여러 개 보내는 드라이버의 동작은 Connector/J 26.10.0과 pgJDBC 42.7.15에서 직접 본 결과예요.

**다음 장으로.** 7부가 끝났어요. 이제 배운 것을 하나로 묶을 차례예요. [[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]에서는 5월 18일의 통계표를 처음부터 끝까지 만들고, 그 숫자를 **믿어도 되는지** 다른 길로 확인해요.
