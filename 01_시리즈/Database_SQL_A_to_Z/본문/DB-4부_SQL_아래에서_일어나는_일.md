---
title: 4부. SQL 아래에서 일어나는 일
tags: [database]
part: 4
checked: 2026-12-23
---

# 4부. SQL 아래에서 일어나는 일

3부까지는 "무엇을 원하는가"를 SQL로 정확히 말하는 법이었어요. 4부는 그 말을 들은 데이터베이스가 **어떻게 일하는가**예요. 같은 답을 내는 방법은 여러 가지이고, 방법에 따라 읽는 양이 수백 배 달라져요. 그 차이를 이해하려면 SQL이 처리되는 단계, 데이터가 디스크와 메모리에 놓인 모양, 인덱스의 구조, 방법을 고르는 기준을 차례로 알아야 해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?\|12장]] | SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까? | 오류와 느림이 어느 단계에서 생겼는지 가려내고, 같은 답을 내는 두 실행 경로를 그려요 |
| [[#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]] | 디스크의 한 행은 어떻게 메모리로 들어올까? | 기본키 조회와 보조 인덱스 조회가 각각 몇 페이지를 읽는지 그림으로 설명해요 |
| [[#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]] | 인덱스에서 열 순서가 왜 중요할까? | 조회 조건을 보고 복합 인덱스의 열 순서를 정하고, 대가까지 말해요 |
| [[#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15장]] | 인덱스가 있는데도 왜 전체를 읽을까? | 옵티마이저의 추정이 틀린 자리를 찾아내요 |

이 부만 따로 읽는다면 `SELECT`, `JOIN`, `GROUP BY`를 읽을 수 있으면 충분해요. 실습에는 대여 100,000건이 든 성능 DB `dbperf`를 함께 써요. [[DB-1부_한_행의_의미와_데이터_모델링#0.4 데이터베이스를 켜고 접속하기|0.4절]]의 `./lab.sh up`이 이미 만들어 두었어요. 이 부에 나오는 시간과 페이지 수는 이 교재를 쓴 컴퓨터에서 잰 값이에요. 여러분의 숫자는 다를 수 있으니 **크기의 비율과 이유**를 보세요.

---

## 12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?

**글자를 읽고, 이름과 타입을 확인하고, 답을 얻는 방법을 하나 골라서 실행해요. 답이 같은 방법이 여러 개라서, 무엇을 고르느냐로 0.1초와 10초가 갈려요.**

![[DB-12_같은_답_다른_줄_수.svg]]

- SQL은 **원하는 답**만 말해요. 방법은 서버가 정해요.
- 빠르기는 답의 줄 수가 아니라 **읽고 이은 줄 수**가 정해요.
- 먼저 쓴 조건이 **먼저 실행된다는 보장은 없어요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?\|04장]]의 "SQL을 이해하는 순서", [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]의 조인 |
| 끝나면 할 수 있는 일 | 오류 메시지를 보고 어느 단계에서 멈췄는지 말하고, 한 SQL의 실행 경로 두 개를 그려요 |
| 새로 나오는 말 | 파서, 재작성, 옵티마이저, 실행 계획, 저장 엔진, 관계 대수 |

### 12.1 답을 얻기까지 일곱 걸음을 거쳐요

SQL은 "어떻게"가 빠진 주문서예요. `SELECT ... WHERE tenant_id = 'A'`에는 어떤 파일을 어떤 순서로 읽으라는 말이 없어요. 그 빈칸을 서버가 채워요.

| 걸음 | 서버가 하는 일 | 여기서 멈추면 보이는 것 |
|---|---|---|
| 연결 | 신분을 확인하고, 이 연결을 맡을 일꾼을 붙여요 | 접속 거부, 연결 수 초과 |
| 구문 분석(parsing) | 글자를 낱말로 자르고 문법에 맞는지 봐요 | 문법 오류 |
| 이름과 타입 확인 | 테이블과 열이 있는지, 권한이 있는지, 계산할 수 있는 타입인지 봐요 | 없는 열, 없는 테이블, 타입 오류 |
| 재작성(rewrite) | 뷰를 원래 테이블로 펼치고, 뜻이 같은 더 단순한 꼴로 바꿔요 | 보통 보이지 않아요 |
| 최적화(optimization) | 답을 얻는 방법을 여러 개 떠올려 비용을 어림하고 하나를 골라요 | 느린 계획 |
| 실행(execution) | 고른 방법대로 줄을 읽고, 거르고, 잇고, 묶어요 | 값을 계산하다 나는 오류, 잠금 대기 |
| 결과 전송 | 만들어진 줄을 네트워크로 보내요 | 결과가 크면 오래 걸려요 |

최적화에서 고른 방법을 **실행 계획**(execution plan), 고르는 부품을 **옵티마이저**(optimizer)라고 해요. PostgreSQL 문서는 플래너(planner)라고도 불러요.

> [!note] 이 순서는 이해를 위한 지도예요
> PostgreSQL 문서는 연결, 파서, 재작성, 플래너, 실행기 다섯 단계로 설명해요. MySQL은 재작성과 최적화가 섞여 있어서 칸이 딱 나뉘지 않아요. 제품마다 경계가 조금 달라도 "읽고, 펼치고, 고르고, 실행한다"는 흐름은 같아요.

### 12.2 일부러 틀리면 어느 단계인지 보여요

![[DB-12_어디서_멈추나.svg]]

**SQL: 문법과 테이블 이름을 함께 틀리기**

```sql
-- [12-01] 공통 (오류 예상)
SELEC station_id FROM no_such_table;
```

`no_such_table`이라는 없는 테이블도 적었는데 문법 이야기만 해요. 문법을 고치면 그제야 다음 단계의 오류가 보여요.

> [!quote]- 오류 원문: 문법에서 멈춤
>
> **실행 결과 12-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1064 (42000): You have an error in your SQL syntax; check the
>                manual that corresponds to your MySQL server version for the
>                right syntax to use near 'SELEC station_id FROM no_such_table'
>                at line 1
> PostgreSQL ERROR:  syntax error at or near "SELEC"
>            (SQLSTATE 42601)
> ```

**SQL: 문법은 맞고 이름만 틀리기**

```sql
-- [12-02] 공통 (오류 예상)
SELECT station_id FROM no_such_table;
SELECT no_such_column FROM station;
```

> [!quote]- 오류 원문: 이름 확인에서 멈춤
>
> **실행 결과 12-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > SELECT station_id FROM no_such_table
> MySQL      ERROR 1146 (42S02): Table 'dblab.no_such_table' doesn't exist
> PostgreSQL ERROR:  relation "no_such_table" does not exist
>            (SQLSTATE 42P01)
>
> > SELECT no_such_column FROM station
> MySQL      ERROR 1054 (42S22): Unknown column 'no_such_column' in 'field list'
> PostgreSQL ERROR:  column "no_such_column" does not exist
>            (SQLSTATE 42703)
> ```

#### 이름은 맞는데 타입이 안 맞으면 두 제품이 갈려요

**SQL: 대여소 이름을 더하기**

```sql
-- [12-03] 공통 (PostgreSQL 오류 예상)
SELECT SUM(name_ko) FROM station;
```

PostgreSQL은 "글자를 더하는 함수는 없다"며 실행 전에 거절해요. MySQL은 글자를 숫자로 바꿔 보고, 숫자로 읽을 수 없으면 0으로 쳐서 **0이라는 답**을 내요. 경고만 남아요. 오류가 없다고 맞는 답은 아니에요.

> [!quote]- 원문: MySQL의 경고와 PostgreSQL의 오류
>
> **실행 결과 12-03** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | SUM(name_ko) |
> |---:|
> | 0 |
>
> ```text
> 경고: Warning 1292: Truncated incorrect DOUBLE value: '가람역'
> 경고: Warning 1292: Truncated incorrect DOUBLE value: '도서관'
> 경고: Warning 1292: Truncated incorrect DOUBLE value: '시청'
> 경고: Warning 1292: Truncated incorrect DOUBLE value: '공원'
> 경고: Warning 1292: Truncated incorrect DOUBLE value: '강변'
> ```
>
> PostgreSQL 17.12
>
> ```text
> ERROR:  function sum(character varying) does not exist
> HINT:  No function matches the given name and argument types. You might need to
>     add explicit type casts.
> (SQLSTATE 42883)
> ```

#### 줄을 읽어 봐야만 나는 오류도 있어요

**SQL: 줄이 없는 지역과 있는 지역에서 같은 계산하기**

```sql
-- [12-04] PostgreSQL (오류 예상)
SELECT CAST(name_ko AS INTEGER) FROM station WHERE tenant_id = 'Z';
SELECT CAST(name_ko AS INTEGER) FROM station WHERE tenant_id = 'A';
```

> [!quote]- 실행 결과: `Z` 지역은 0행, `A` 지역은 오류
>
> **실행 결과 12-04** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> (결과 0행)
> ```
>
> ```text
> ERROR:  invalid input syntax for type integer: "가람역"
> (SQLSTATE 22P02)
> ```

문법도 이름도 타입도 똑같은데, `Z` 지역에는 줄이 없어서 바꿀 글자를 만나지 않았을 뿐이에요. **개발할 때는 되다가 데이터가 쌓이면 터지는 오류**가 이 단계에 살아요.

### 12.3 뷰는 펼쳐져서 직접 쓴 것과 같아져요

뷰는 이름 붙인 `SELECT`예요([[DB-3부_여러_테이블에서_정확한_답_구하기#9.7 뷰는 결과가 아니라 조회문을 저장해요|9.7절]]). 서버가 뷰의 결과를 먼저 다 만든 다음 거기서 고를까요?

![[DB-12_뷰가_펼쳐져요.svg]]

`EXPLAIN`은 실행하지 않고 계획만 보여 달라는 명령이에요. 읽는 법은 [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]에서 다루고, 여기서는 **뷰 이름이 사라지고 `rental`이 나온다**는 것만 보세요.

**SQL: PostgreSQL에서 뷰를 조회하는 계획 보기**

```sql
-- [12-06] PostgreSQL
CREATE VIEW closed_a AS
SELECT * FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED';

EXPLAIN (COSTS OFF)
SELECT station_id, fee_krw FROM closed_a WHERE fee_krw > 800;
```

**실행 결과 12-06** · PostgreSQL 17.12에서 직접 실행

```text
Index Scan using rental_pkey on rental
  Index Cond: ((tenant_id)::text = 'A'::text)
  Filter: ((fee_krw > 800) AND ((ride_state)::text = 'CLOSED'::text))
```

**SQL: MySQL에서 다시 쓴 문장까지 보기**

```sql
-- [12-05] MySQL
CREATE VIEW closed_a AS
SELECT * FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED';

EXPLAIN SELECT station_id, fee_krw FROM closed_a WHERE fee_krw > 800;
SHOW WARNINGS;
```

> [!quote]- 실행 결과: MySQL도 `rental`을 바로 읽어요
>
> **실행 결과 12-05** · MySQL 8.4.13에서 직접 실행
>
> | id | select_type | table | partitions | type | possible_keys | key | key_len | ref | rows | filtered | Extra |
> |---:|---|---|---|---|---|---|---|---|---:|---:|---|
> | 1 | SIMPLE | rental | NULL | ref | PRIMARY,tenant_id | PRIMARY | 34 | const | 7 | 12.50 | Using where |
>
> | Level | Code | Message |
> |---|---:|---|
> | Note | 1003 | /* select#1 */ select `dblab`.`rental`.`station_id` AS `station_id`,`dblab`.`rental`.`fee_krw` AS `fee_krw` from `dblab`.`rental` where ((`dblab`.`rental`.`ride_state` = 'CLOSED') and (`dblab`.`rental`.`tenant_id` = 'A') and (`dblab`.`rental`.`fee_krw` > 800)) |
>
> `SHOW WARNINGS`가 옵티마이저가 다시 쓴 문장을 보여 줘요. 이 글은 설명용이라 그대로 실행할 수 있는 SQL이 아닐 수도 있다고 문서가 밝혀요.

그래서 "뷰를 쓰면 느리다"도 "뷰를 쓰면 빠르다"도 틀린 말이에요. 다만 뷰 안에 `GROUP BY`, `DISTINCT`, `LIMIT`, 윈도 함수가 있으면 펼칠 수 없어 **먼저 계산해야 할 때**가 있어요.

### 12.4 같은 답을 내는 식은 여러 개예요

2 × (3 + 4)와 2 × 3 + 2 × 4가 같은 것처럼, 표를 다루는 계산에도 **바꿔 써도 답이 같은 규칙**이 있어요. 이 수학을 **관계 대수**(relational algebra)라고 해요. 이 책에서 필요한 연산은 셋뿐이에요.

| 연산 | 기호 | 하는 일 | SQL에서 |
|---|---|---|---|
| 선택(selection) | σ (시그마) | 조건에 맞는 **줄**만 남겨요 | `WHERE` |
| 투영(projection) | π (파이) | 필요한 **열**만 남겨요 | `SELECT` 뒤의 열 목록 |
| 결합(join) | ⋈ | 두 표의 줄을 짝지어요 | `JOIN ... ON` |

"A 지역에서 요금이 900원 이상인 대여의 번호와 대여소 이름"을 두 가지 식으로 써요.

- **먼저 잇는 식.** π( σ( 대여 ⋈ 대여소 ) )
- **먼저 거르는 식.** π( σ(대여) ⋈ 대여소 )

장의 첫 그림이 이 둘이에요. 이어야 할 줄이 8개와 3개로 달라요.

**SQL: 두 식이 들고 다니는 줄 수 세기**

```sql
-- [12-07] 공통
WITH joined AS (
    SELECT r.tenant_id, r.fee_krw
    FROM rental AS r
    JOIN station AS s
      ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
)
SELECT 'join first' AS plan_name,
       (SELECT COUNT(*) FROM rental) AS rental_read,
       (SELECT COUNT(*) FROM joined) AS rows_joined,
       (SELECT COUNT(*) FROM joined
        WHERE tenant_id = 'A' AND fee_krw >= 900) AS rows_out
UNION ALL
SELECT 'filter first',
       (SELECT COUNT(*) FROM rental),
       (SELECT COUNT(*) FROM rental WHERE tenant_id = 'A' AND fee_krw >= 900),
       (SELECT COUNT(*) FROM joined WHERE tenant_id = 'A' AND fee_krw >= 900);
```

**실행 결과 12-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| plan_name | rental_read | rows_joined | rows_out |
|---|---:|---:|---:|
| join first | 8 | 8 | 3 |
| filter first | 8 | 3 | 3 |

여기서는 8과 3의 차이지만, 1억 건 가운데 3건을 찾는 질문이라면 1억 번과 3번의 차이예요. "거르기를 되도록 일찍 한다"는 규칙을 **조건 밀어내리기**(predicate pushdown)라고 불러요. 옵티마이저가 알아서 해 줘요.

**아무 때나 바꿔도 되는 것은 아니에요.** `LEFT JOIN`에서 오른쪽 표의 조건을 `WHERE`에서 `ON`으로 옮기면 답이 달라져요([[DB-3부_여러_테이블에서_정확한_답_구하기#8.3 오른쪽 조건을 WHERE에 두면 남긴 줄이 지워져요|8.3절]]). 옵티마이저는 **답이 같음이 보장되는** 변환만 해요.

### 12.5 같은 SQL도 실행 경로가 여러 개예요

식이 정해져도 "어느 표부터 읽고 어떻게 잇느냐"가 남아요. 같은 SQL을 MySQL이 두 가지 방법으로 실행하게 해 봐요.

![[DB-12_두_갈래_경로.svg]]

대여를 기본키 순서로 읽으면 이미 번호 순서라서 정렬이 필요 없어요. 옵티마이저는 어림한 비용이 1.3으로 작은 **대여부터 읽는 길**을 골랐어요. 대여소부터 읽는 길은 3.72예요.

**SQL: 고른 경로 보기, 힌트로 다른 경로 시켜 보기**

```sql
-- [12-08] MySQL
EXPLAIN FORMAT=TREE
SELECT r.rental_id, s.name_ko
FROM rental AS r
JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
ORDER BY r.rental_id;

EXPLAIN FORMAT=TREE
SELECT /*+ JOIN_ORDER(s, r) */ r.rental_id, s.name_ko
FROM rental AS r
JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
ORDER BY r.rental_id;
```

`/*+ ... */` 안에 적는 것이 **힌트**(hint)예요.

> [!quote]- 실행 결과: MySQL의 두 계획 (안쪽으로 들여 쓴 줄이 먼저 일해요)
>
> **실행 결과 12-08** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Nested loop inner join  (cost=1.3 rows=2.33)
>     -> Filter: (r.fee_krw >= 900)  (cost=0.485 rows=2.33)
>         -> Index lookup on r using PRIMARY (tenant_id='A')  (cost=0.485 rows=7)
>     -> Single-row index lookup on s using PRIMARY (tenant_id='A', station_id=r.station_id)  (cost=0.293 rows=1)
> ```
>
> ```text
> -> Sort: r.rental_id
>     -> Stream results  (cost=3.45 rows=2.67)
>         -> Nested loop inner join  (cost=3.45 rows=2.67)
>             -> Index lookup on s using PRIMARY (tenant_id='A')  (cost=0.651 rows=4)
>             -> Filter: (r.fee_krw >= 900)  (cost=0.517 rows=0.667)
>                 -> Index lookup on r using tenant_id (tenant_id='A', station_id=s.station_id)  (cost=0.517 rows=2)
> ```

#### PostgreSQL은 힌트 대신 스위치가 있어요

PostgreSQL에는 힌트 문법이 없어요. "이 방법은 되도록 쓰지 마라"는 설정을 세션에서 잠깐 바꿀 수 있어요.

**SQL: 한 줄씩 짝 찾기를 막아 보기**

```sql
-- (발췌)
SET enable_nestloop = off;
EXPLAIN (COSTS OFF) SELECT … ;
RESET enable_nestloop;
```

> [!quote]- SQL과 결과: `Nested Loop`가 `Hash Join`으로 바뀌어요
>
> ```sql
> -- [12-09] PostgreSQL
> EXPLAIN (COSTS OFF)
> SELECT r.rental_id, s.name_ko
> FROM rental AS r
> JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
> WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
> ORDER BY r.rental_id;
>
> SET enable_nestloop = off;
> EXPLAIN (COSTS OFF)
> SELECT r.rental_id, s.name_ko
> FROM rental AS r
> JOIN station AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
> WHERE r.tenant_id = 'A' AND r.fee_krw >= 900
> ORDER BY r.rental_id;
> RESET enable_nestloop;
> ```
>
> **실행 결과 12-09** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Nested Loop
>   Join Filter: ((s.station_id)::text = (r.station_id)::text)
>   ->  Index Scan using rental_pkey on rental r
>         Index Cond: ((tenant_id)::text = 'A'::text)
>         Filter: (fee_krw >= 900)
>   ->  Bitmap Heap Scan on station s
>         Recheck Cond: ((tenant_id)::text = 'A'::text)
>         ->  Bitmap Index Scan on station_pkey
>               Index Cond: ((tenant_id)::text = 'A'::text)
> ```
>
> ```text
> Sort
>   Sort Key: r.rental_id
>   ->  Hash Join
>         Hash Cond: ((r.station_id)::text = (s.station_id)::text)
>         ->  Index Scan using rental_pkey on rental r
>               Index Cond: ((tenant_id)::text = 'A'::text)
>               Filter: (fee_krw >= 900)
>         ->  Hash
>               ->  Bitmap Heap Scan on station s
>                     Recheck Cond: ((tenant_id)::text = 'A'::text)
>                     ->  Bitmap Index Scan on station_pkey
>                           Index Cond: ((tenant_id)::text = 'A'::text)
> ```

`Nested Loop`는 한 줄씩 짝을 찾고, `Hash Join`은 대여소로 해시표를 만들어 두고 대여를 대 봐요. 두 방식의 차이는 [[#15장. 인덱스가 있는데도 왜 전체를 읽을까?|15장]]에서 비교해요. 이 스위치는 **실험할 때만** 써요. 데이터가 바뀌면 그때의 좋은 방법도 바뀌니까요.

### 12.6 실행기는 저장 엔진에게 한 줄씩 부탁해요

MySQL은 층이 둘이에요. 위층의 서버가 SQL을 이해하고 계획을 세우고, 아래층의 **저장 엔진**(storage engine)이 실제 줄을 읽고 써요. 이 책이 쓰는 엔진은 InnoDB예요. 위층이 아래층에 몇 번 부탁했는지 세어 봐요.

![[DB-12_몇_번_부탁했나.svg]]

**SQL: 부탁한 횟수 세기**

```sql
-- [12-10] MySQL
FLUSH STATUS;
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R03';
SHOW SESSION STATUS WHERE Variable_name IN
    ('Handler_read_key', 'Handler_read_next', 'Handler_read_rnd_next');

FLUSH STATUS;
SELECT COUNT(*) FROM rental WHERE fee_krw > 800;
SHOW SESSION STATUS WHERE Variable_name IN
    ('Handler_read_key', 'Handler_read_next', 'Handler_read_rnd_next');
```

> [!quote]- 실행 결과: 키로 찾기 1번, 다음 줄 달라기 9번
>
> **실행 결과 12-10** · MySQL 8.4.13에서 직접 실행
>
> | rental_id | fee_krw |
> |---|---:|
> | R03 | 1000 |
>
> | Variable_name | Value |
> |---|---|
> | Handler_read_key | 1 |
> | Handler_read_next | 0 |
> | Handler_read_rnd_next | 0 |
>
> | COUNT(*) |
> |---:|
> | 4 |
>
> | Variable_name | Value |
> |---|---|
> | Handler_read_key | 1 |
> | Handler_read_next | 0 |
> | Handler_read_rnd_next | 9 |
>
> 두 번째 조회의 `Handler_read_key` 1은 읽기 시작할 자리를 잡은 한 번이에요.

답이 몇 줄인지와 **몇 줄을 읽었는지**는 다른 숫자예요. 앞으로 성능 이야기는 거의 다 읽은 줄 수를 줄이는 이야기예요.

> [!note]- 더 깊이: PostgreSQL의 끌어당기기와 `LIMIT`
> PostgreSQL 문서는 실행기를 "부를 때마다 한 줄을 더 내놓거나 끝났다고 알리는" 끌어당기기 방식이라고 설명해요. 맨 위 단계가 "한 줄 줘"라고 하면 아래 단계가 자기 아래에 또 부탁해서 한 줄을 올려 보내요. 그래서 `LIMIT 1`이 붙으면 첫 줄만 올라온 뒤 멈출 수 있어요. 정렬처럼 다 받아야 첫 줄을 낼 수 있는 단계가 중간에 있으면 그러지 못해요.

### 12.7 연결과 구문 분석은 되풀이하지 않는 게 좋아요

#### 연결은 공짜가 아니에요

MySQL은 연결마다 전담 스레드를, PostgreSQL은 연결마다 전담 프로세스를 붙여요. 네트워크 왕복, 신분 확인, 일꾼 준비가 필요해서 짧은 조회보다 연결이 더 오래 걸리는 일도 흔해요. 그래서 자바 서버는 맺은 연결을 **풀**(pool)에 모아 두고 돌려써요. [[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]에서 직접 재요.

**SQL: 지금 누가 붙어 있는지 보기**

```sql
-- [12-11] PostgreSQL (변동)
SELECT backend_type, datname, state, LEFT(query, 40) AS query
FROM pg_stat_activity
ORDER BY backend_type, datname;
```

> [!quote]- 실행 결과: `client backend`가 우리 연결이에요
>
> **실행 결과 12-11** · PostgreSQL 17.12에서 직접 실행
>
> | backend_type | datname | state | query |
> |---|---|---|---|
> | autovacuum launcher | NULL | NULL | (빈 문자열) |
> | background writer | NULL | NULL | (빈 문자열) |
> | checkpointer | NULL | NULL | (빈 문자열) |
> | client backend | dblab | active | SELECT backend_type, datname, state, LEF |
> | logical replication launcher | NULL | NULL | (빈 문자열) |
> | walwriter | NULL | NULL | (빈 문자열) |
>
> 나머지는 뒤에서 일하는 부품들이에요. `checkpointer`와 `walwriter`는 [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]에서 다시 만나요.

#### 준비된 문장은 값만 바꿔 보내요

**준비된 문장**(prepared statement)은 값 자리를 비워 둔 SQL을 먼저 등록하고, 값만 바꿔 여러 번 실행하는 방법이에요. 자바의 `PreparedStatement`가 이 개념을 쓰는 도구예요.

![[DB-12_문장과_값.svg]]

구문 분석을 되풀이하지 않고, 값이 SQL 문장과 섞이지 않아서 [[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]에서 볼 **SQL 삽입 공격**을 막아요.

**SQL: 한 번 준비하고 두 번 실행하기**

```sql
-- [12-12] PostgreSQL
PREPARE by_station (VARCHAR, VARCHAR) AS
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = $1 AND station_id = $2
ORDER BY rental_id;

EXECUTE by_station('A', 'S1');
EXECUTE by_station('A', 'S2');
SELECT name, custom_plans, generic_plans FROM pg_prepared_statements;
```

> [!quote]- 실행 결과: S1 네 줄, S2 두 줄, 계획은 두 번 모두 새로
>
> **실행 결과 12-12** · PostgreSQL 17.12에서 직접 실행
>
> | rental_id | fee_krw |
> |---|---:|
> | R01 | 900 |
> | R02 | 1000 |
> | R03 | 1000 |
> | R07 | 700 |
>
> | rental_id | fee_krw |
> |---|---:|
> | R04 | 500 |
> | R05 | 0 |
>
> | name | custom_plans | generic_plans |
> |---|---:|---:|
> | by_station | 2 | 0 |

**계획까지 늘 재사용하는 것은 아니에요.** PostgreSQL은 처음 다섯 번은 값에 맞춘 계획(custom plan)을 새로 세우고, 그 뒤 값과 무관한 공용 계획(generic plan)의 비용이 그보다 많이 비싸지 않으면 공용을 써요. "처음에는 빠르다가 여섯 번째부터 느려지는" 증상이 나오면 이 규칙을 의심해요.

> [!info]- (심화) MySQL의 준비된 문장과 사라진 쿼리 캐시
> MySQL도 `PREPARE`와 `EXECUTE`를 지원하고, 문서는 이점으로 구문 분석 비용 절감과 SQL 삽입 방지를 들어요. PostgreSQL 같은 공용 계획과 값별 계획의 구분은 문서에서 찾지 못했어요.
>
> 예전 MySQL에는 같은 글자의 `SELECT`가 오면 결과를 그대로 돌려주는 쿼리 캐시가 있었어요. 지금은 없어요. 이 책의 8.4.13 서버에서 `SHOW VARIABLES LIKE 'query_cache%'`를 실행하면 0줄이 나와요. 옛 글에서 `query_cache_size`를 늘리라는 조언을 만나면 버전부터 확인하세요.

### 12.8 틀려 보기: 먼저 쓴 조건이 먼저 실행된다는 믿음

설정 값을 모두 글자로 저장하는 테이블에서, `kind`가 숫자인 것만 골라 숫자로 바꾸고 5보다 큰지 봐요. 서브쿼리로 감쌌으니 안쪽이 먼저 걸러 줄 것 같아요.

![[DB-12_기대한_순서와_실제.svg]]

**SQL: 서브쿼리로 먼저 거르려고 해 보기**

```sql
-- [12-13] PostgreSQL (오류 예상)
CREATE TABLE code_book (kind VARCHAR(10), val VARCHAR(10));
INSERT INTO code_book VALUES ('num', '10'), ('txt', 'abc'), ('num', '3');

SELECT val
FROM (SELECT val FROM code_book
      WHERE REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM') AS only_num
WHERE CAST(val AS INTEGER) > 5;

EXPLAIN (COSTS OFF)
SELECT val
FROM (SELECT val FROM code_book
      WHERE REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM') AS only_num
WHERE CAST(val AS INTEGER) > 5;
```

> [!quote]- 실행 결과: 오류 원문과, 숫자 변환이 앞에 온 계획
>
> **실행 결과 12-13** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> ERROR:  invalid input syntax for type integer: "abc"
> (SQLSTATE 22P02)
> ```
>
> ```text
> Seq Scan on code_book
>   Filter: (((val)::integer > 5) AND (replace(upper(TRIM(BOTH FROM kind)), '-'::text, ''::text) = 'NUM'::text))
> ```

서브쿼리가 펼쳐져서 두 조건이 한 줄(`Filter`)에 놓였고, 계산이 더 가볍다고 본 숫자 변환이 앞에 왔어요. PostgreSQL 문서는 식의 계산 순서가 정해져 있지 않다고 못 박아요.

#### MySQL은 실패하는 대신 경고를 남겨요

> [!quote]- SQL과 결과: MySQL은 `'abc'`를 0으로 바꾸고 10을 돌려줘요
>
> ```sql
> -- [12-14] MySQL
> CREATE TABLE code_book (kind VARCHAR(10), val VARCHAR(10));
> INSERT INTO code_book VALUES ('num', '10'), ('txt', 'abc'), ('num', '3');
>
> SELECT val
> FROM (SELECT val FROM code_book
>       WHERE REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM') AS only_num
> WHERE CAST(val AS SIGNED) > 5;
> ```
>
> **실행 결과 12-14** · MySQL 8.4.13에서 직접 실행
>
> | val |
> |---|
> | 10 |
>
> ```text
> 경고: Warning 1292: Truncated incorrect INTEGER value: 'abc'
> ```

경고는 MySQL도 그 줄을 **건드렸다는** 증거예요. 답은 맞았지만, 같은 일이 `UPDATE` 안에서 벌어지면 엄격 모드에서는 오류가 나요.

#### 순서가 꼭 필요하면 CASE로 묶어요

**SQL: 조건이 참일 때만 변환하기**

```sql
-- [12-15] 공통
SELECT val
FROM code_book
WHERE CASE WHEN REPLACE(UPPER(TRIM(kind)), '-', '') = 'NUM'
           THEN CAST(val AS DECIMAL(10, 0)) END > 5;
```

**실행 결과 12-15** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| val |
|---|
| 10 |

0으로 나누기를 피하려고 `WHERE x <> 0 AND 10 / x > 1`처럼 쓰는 것도 같은 이유로 믿을 수 없어요. 근본 처방은 숫자를 **숫자 타입 열에 저장하는 것**이에요([[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?|02장]]).

### 12.9 실무로 넓히기

- **느린 단계를 나눠 봐요.** "SQL이 느려요"는 연결 대기, 계획 세우기, 실행, 잠금 대기, 결과 전송 가운데 하나예요. PostgreSQL의 `EXPLAIN ANALYZE`는 계획 시간(Planning Time)과 실행 시간(Execution Time)을 따로 보여 줘요. 둘을 합친 시간이 짧은데 화면이 느리다면 원인은 데이터베이스 바깥이에요([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]).
- **ORM이 만든 SQL도 같은 길을 가요.** JPA가 만든 문장도 서버에는 글자로 도착해요. 로그에 찍힌 SQL을 그대로 가져와 `EXPLAIN`을 붙이면 돼요. `?` 자리에는 실제로 들어간 값을 넣어야 같은 계획이 나와요.
- **`IN` 목록의 길이.** 값을 수천 개 붙인 `IN (...)`은 구문 분석과 계획 비용도 커지고, 개수가 바뀔 때마다 다른 문장이 돼서 준비된 문장의 이점이 사라져요.

### 12.10 직접 해 보기

- **어느 걸음에서 멈추나.** 다음 오류들이 어느 걸음에서 나는지 맞히고 PostgreSQL에서 실행해 확인하세요.

```sql
-- (발췌)
SELECT * FORM station;
SELECT s.fee_krw FROM station s;
SELECT 10 / fee_krw FROM rental WHERE rental_id = 'R05';
SELECT started_utc + 1 FROM rental;
```

- **순서를 바꿔도 답이 같을까.** [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?|00장]]의 "대여와 결제를 이은 뒤 합계"를 관계 대수 두 가지 식으로 그려 보세요. 결제를 대여별로 먼저 묶는 식과 나중에 묶는 식은 **답이 같은가요?**

> [!success]- 해설: 어느 걸음에서 멈추나
> | 문장 | 멈춘 걸음 | 까닭 |
> |---|---|---|
> | `SELECT * FORM station` | 구문 분석 | `FROM`을 잘못 썼어요 |
> | `SELECT s.fee_krw …` | 이름 확인 | `station`에는 `fee_krw`가 없어요 |
> | `SELECT 10 / fee_krw …` | 실행 | R05의 요금이 0원이에요 |
> | `SELECT started_utc + 1 …` | 타입 확인 | 시각에 정수를 더할 수 없어요 |
>
> ```sql
> -- [12-16] PostgreSQL (오류 예상)
> SELECT * FORM station;
> SELECT s.fee_krw FROM station s;
> SELECT 10 / fee_krw FROM rental WHERE rental_id = 'R05';
> SELECT started_utc + 1 FROM rental;
> ```
>
> **실행 결과 12-16** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> > SELECT * FORM station
> ERROR:  syntax error at or near "FORM"
> (SQLSTATE 42601)
>
> > SELECT s.fee_krw FROM station s
> ERROR:  column s.fee_krw does not exist
> (SQLSTATE 42703)
>
> > SELECT 10 / fee_krw FROM rental WHERE rental_id = 'R05'
> ERROR:  division by zero
> (SQLSTATE 22012)
>
> > SELECT started_utc + 1 FROM rental
> ERROR:  operator does not exist: timestamp without time zone + integer
> HINT:  No operator matches the given name and argument types. You might need to
>     add explicit type casts.
> (SQLSTATE 42883)
> ```
>
> `FORM`은 틀린 낱말을 바로 가리켰지만 늘 그렇지는 않아요. 파서는 의도를 모르고 **문법에 안 맞기 시작한 자리**만 알아요. 쉼표나 괄호를 빠뜨리면 그다음 낱말을 가리키니, 오류 위치의 바로 앞도 함께 보세요. MySQL에서 0으로 나누면 결과가 `NULL`이에요. 조회에서는 오류가 아니에요.

> [!success]- 해설: 합계와 조인은 순서를 마음대로 바꿀 수 없어요
> 같지 않아요. 대여 ⋈ 결제를 먼저 하면 성공한 결제가 두 번인 R02의 요금이 두 줄로 늘고, 그 뒤에 더하면 3,500원이에요. 결제를 대여별로 묶은 다음 이으면 줄이 늘지 않아 2,500원이에요. 옵티마이저가 이 변환을 알아서 해 주지 않는 것도 답이 달라지기 때문이에요.

**맞았는지 판정하는 법.** 두 식이 같은지 의심되면 결제가 0번, 1번, 2번인 대여가 모두 있는 데이터로 양쪽을 실행해 보세요.

### 12.11 복습하고 넘어가기

**핵심 세 문장**

1. SQL은 원하는 답만 말하고, 방법은 서버가 구문 확인, 재작성, 최적화를 거쳐 정해요.
2. 답이 같은 실행 경로는 여러 개이고, 차이는 읽고 들고 다니는 줄 수예요.
3. SQL을 쓴 순서, 뜻을 이해하는 순서, 실제로 실행하는 순서는 서로 달라요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`WHERE`에 먼저 쓴 조건이 먼저 실행된다" | 순서는 옵티마이저가 정해요. 서브쿼리로 감싸도 펼쳐질 수 있어요 |
| "뷰는 결과를 저장해 둔 것이다" | 보통은 이름 붙인 SQL이라서 조회할 때마다 펼쳐져요 |
| "준비된 문장은 계획도 늘 재사용한다" | 제품과 상황에 따라 달라요. 확실한 이점은 구문 분석 절약과 값의 분리예요 |

**면접 질문.** "`SELECT` 문을 보내면 데이터베이스 안에서 어떤 일이 일어나나요?" 이어지는 질문: "같은 결과를 내는 실행 방법이 여러 개라는 것을 예를 들어 설명해 보세요." 모범 답변은 [[DB_면접_문제집#면접 12. SELECT 문을 보내면 데이터베이스 안에서 어떤 일이 일어나나요?|면접 12]]에 있어요.

**근거.** 처리 단계는 [PostgreSQL 17 The Path of a Query](https://www.postgresql.org/docs/17/query-path.html), 한 줄씩 끌어당기는 실행은 [PostgreSQL 17 Executor](https://www.postgresql.org/docs/17/executor.html), 연결마다 프로세스를 두는 방식은 [PostgreSQL 17 How Connections Are Established](https://www.postgresql.org/docs/17/connect-estab.html), 계산 순서가 정해지지 않음은 [PostgreSQL 17 Expression Evaluation Rules](https://www.postgresql.org/docs/17/sql-expressions.html#SYNTAX-EXPRESS-EVAL), 준비된 문장의 다섯 번 규칙은 [PostgreSQL 17 PREPARE](https://www.postgresql.org/docs/17/sql-prepare.html)에서 확인했어요. MySQL은 [Extended EXPLAIN Output](https://dev.mysql.com/doc/refman/8.4/en/explain-extended.html), [Connection Interfaces](https://dev.mysql.com/doc/refman/8.4/en/connection-interfaces.html), [Prepared Statements](https://dev.mysql.com/doc/refman/8.4/en/sql-prepared-statements.html)를 확인했어요.

**다음 장으로.** 실행기가 저장 엔진에게 "한 줄 줘"라고 부탁했어요. 그 한 줄은 어디에 있다가 어떻게 올라올까요? [[#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?|13장]]에서 디스크 쪽으로 내려가요.

---

## 13장. 디스크의 한 행은 어떻게 메모리로 들어올까?

**그 행이 들어 있는 큰 묶음을 통째로 옮겨요. 60바이트짜리 한 건이 필요해도 PostgreSQL은 8KB, MySQL은 16KB를 읽어요.**

![[DB-13_한_쪽을_통째로.svg]]

- 느림의 크기는 **읽은 쪽수**로 가늠해요. 결과의 줄 수가 아니에요.
- MySQL의 표는 **기본키 순서**로, PostgreSQL의 표는 **빈 곳에** 줄을 놓아요.
- 고친 내용은 **메모리에 먼저** 적히고, 디스크의 쪽은 나중에 따라가요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?\|12장]]의 실행 단계. 메모리는 빠르지만 전원이 꺼지면 사라지고, 디스크는 느리지만 남는다는 것 |
| 끝나면 할 수 있는 일 | 기본키 조회와 보조 인덱스 조회가 읽는 페이지를 그림으로 그리고, 실제로 읽은 페이지 수를 재요 |
| 새로 나오는 말 | 레코드, 페이지, 버퍼 풀, 더티 페이지, 클러스터드 인덱스, 힙 |

### 13.1 한 줄만 옮기는 법은 없어요

책장에서 한 문장만 뜯어 올 수는 없어요. 그 문장이 있는 쪽을 펴야 해요. 디스크와 메모리 사이에도 줄이 아니라 정해진 크기의 묶음이 오가요. 이 묶음을 **페이지**(page), 디스크에 저장된 줄 하나를 **레코드**(record)라고 해요. 페이지는 블록(block)이라고도 불러요.

| | 기본 페이지 크기 | 확인하는 법 |
|---|---:|---|
| InnoDB | 16KB (16,384바이트) | `SHOW VARIABLES LIKE 'innodb_page_size'` |
| PostgreSQL | 8KB (8,192바이트) | `SHOW block_size` |

**왜 이렇게 만들었을까요?** 디스크는 어디를 읽을지 찾아가는 준비가 비싸고, 일단 찾아가면 옆의 것까지 읽는 비용은 적어요. 곁의 줄을 곧 찾을 가능성도 높아요.

쪽 비유는 여기까지만 맞아요. 책의 쪽은 인쇄된 뒤 바뀌지 않지만 페이지는 안의 줄이 계속 바뀌고, 꽉 차면 둘로 갈라져요.

### 13.2 페이지 안에는 목록과 내용이 마주 보고 자라요

PostgreSQL에는 페이지 내용을 보여 주는 확장이 들어 있어요. 성능 DB의 대여표에서 0번 페이지를 열어 봤어요.

![[DB-13_페이지_안의_모양.svg]]

앞쪽 목록은 "몇 번째 줄은 어디에 있다"는 짧은 안내예요. 빈 곳 52바이트에는 한 줄이 더 들어가기에 모자라요. 가장 짧은 53바이트는 요금이 NULL인 대여예요. NULL은 값 자리를 차지하지 않고 "여기는 비었음"이라는 표시만 남겨요.

**SQL: 0번 페이지 열어 보기**

```sql
-- [13-01] PostgreSQL (성능 DB)
CREATE EXTENSION IF NOT EXISTS pageinspect;

SELECT lower, upper, special, pagesize
FROM page_header(get_raw_page('rental', 0));

SELECT COUNT(*) AS rows_in_page, MIN(lp_len) AS min_len, MAX(lp_len) AS max_len
FROM heap_page_items(get_raw_page('rental', 0));

SELECT ctid, rental_id, station_id, fee_krw
FROM rental
WHERE ctid IN ('(0,1)', '(0,2)', '(0,109)', '(1,1)');
```

> [!quote]- 실행 결과: 빈 곳의 시작과 끝, 줄 수와 길이, 줄의 주소
>
> **실행 결과 13-01** · PostgreSQL 17.12에서 직접 실행
>
> | lower | upper | special | pagesize |
> |---:|---:|---:|---:|
> | 460 | 512 | 8192 | 8192 |
>
> | rows_in_page | min_len | max_len |
> |---:|---:|---:|
> | 109 | 53 | 68 |
>
> | ctid | rental_id | station_id | fee_krw |
> |---|---|---|---:|
> | (0,1) | R000000 | S1 | NULL |
> | (0,2) | R000001 | S1 | 1000 |
> | (0,109) | R000108 | S1 | 1000 |
> | (1,1) | R000109 | S1 | 1000 |
>
> 빈 곳은 `lower`(460)부터 `upper`(512)까지예요.

`ctid`는 줄의 주소예요. `(0,109)`는 "0번 페이지의 109번째 줄"이라는 뜻이에요. 100,000건을 109로 나누면 약 918쪽이고, 실제로는 925쪽이에요.

**SQL: 표와 기본키 인덱스는 몇 쪽인가**

```sql
-- [13-02] PostgreSQL (성능 DB)
SELECT pg_relation_size('rental') / 8192        AS table_pages,
       pg_relation_size('rental_pkey') / 8192   AS pk_index_pages,
       pg_size_pretty(pg_relation_size('rental')) AS table_size;
```

**실행 결과 13-02** · PostgreSQL 17.12에서 직접 실행

| table_pages | pk_index_pages | table_size |
|---:|---:|---|
| 925 | 388 | 7400 kB |

### 13.3 한 번 읽은 페이지는 메모리에 둬요

읽은 페이지를 모아 두는 메모리 공간을 InnoDB는 **버퍼 풀**(buffer pool), PostgreSQL은 **공유 버퍼**(shared buffers)라고 불러요. 읽을 때 먼저 여기를 뒤지고, 없을 때만 아래로 내려가요.

![[DB-13_처음과_두_번째.svg]]

**read**는 공유 버퍼에 없어서 가져온 페이지, **hit**는 이미 있던 페이지예요. 두 번 모두 925쪽을 봤다는 점은 같아요.

**SQL: 버퍼를 비우고 같은 조회 두 번 하기**

```sql
-- [13-03] PostgreSQL (성능 DB) (변동)
CREATE EXTENSION IF NOT EXISTS pg_buffercache;

SELECT COUNT(*) FILTER (WHERE pg_buffercache_evict(bufferid)) AS evicted
FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental');

EXPLAIN (ANALYZE, BUFFERS) SELECT SUM(fee_krw) FROM rental;
EXPLAIN (ANALYZE, BUFFERS) SELECT SUM(fee_krw) FROM rental;
```

> [!quote]- 실행 결과: 처음은 `read=925`, 두 번째는 `hit=925`
>
> **실행 결과 13-03** · PostgreSQL 17.12에서 직접 실행
>
> | evicted |
> |---:|
> | 929 |
>
> ```text
> Aggregate  (cost=2175.00..2175.01 rows=1 width=8) (actual time=25.985..25.987 rows=1 loops=1)
>   Buffers: shared read=925
>   ->  Seq Scan on rental  (cost=0.00..1925.00 rows=100000 width=4) (actual time=0.021..12.107 rows=100000 loops=1)
>         Buffers: shared read=925
> Planning:
>   Buffers: shared hit=3
> Planning Time: 0.053 ms
> Execution Time: 26.011 ms
> ```
>
> ```text
> Aggregate  (cost=2175.00..2175.01 rows=1 width=8) (actual time=22.286..22.287 rows=1 loops=1)
>   Buffers: shared hit=925
>   ->  Seq Scan on rental  (cost=0.00..1925.00 rows=100000 width=4) (actual time=0.008..9.975 rows=100000 loops=1)
>         Buffers: shared hit=925
> Planning Time: 0.069 ms
> Execution Time: 22.341 ms
> ```

> [!warning] read가 곧 디스크는 아니에요
> PostgreSQL이 "가져왔다"고 해도 그 페이지가 운영체제의 파일 캐시에 있었다면 디스크는 움직이지 않아요. 위에서 두 실행의 시간 차이가 크지 않은 까닭도 그래서예요. 진짜 디스크 읽기까지 구분하려면 운영체제 쪽 지표를 함께 봐야 해요. `pg_buffercache_evict`는 문서가 시험용이라고 밝힌 함수라서 운영 서버에서 쓰지 마세요.

#### 꽉 차면 무언가를 내보내야 해요

"가장 오래 안 쓴 것부터"가 자연스럽지만, 전체 훑기 한 번이 자주 쓰는 페이지를 몽땅 밀어낼 수 있어요. 그래서 InnoDB는 새로 읽은 페이지를 줄의 맨 앞이 아니라 **뒤에서 3/8 지점**에 넣어요. 한 번 훑고 지나간 페이지는 금방 나가고, 다시 쓰인 페이지만 앞으로 가요.

### 13.4 바뀐 페이지는 나중에 써요

![[DB-13_나중에_쓰기.svg]]

디스크의 것과 내용이 달라진 페이지를 **더티 페이지**(dirty page)라고 해요. "아직 디스크에 옮겨 적지 않았다"는 뜻이에요. 바로바로 쓰지 않는 까닭은 같은 페이지가 1초에 백 번 바뀌어도 디스크에는 한 번만 쓰면 되기 때문이에요.

**SQL: 고친 뒤와 `CHECKPOINT` 뒤의 더티 페이지 세기**

```sql
-- [13-04] PostgreSQL (성능 DB) (변동)
CREATE TABLE rental_copy AS SELECT * FROM rental;
VACUUM rental_copy;
CHECKPOINT;

UPDATE rental_copy SET fee_krw = 1100
WHERE tenant_id = 'A' AND rental_id < 'R005000' AND ride_state = 'CLOSED';
SELECT isdirty, COUNT(*) AS pages FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental_copy')
GROUP BY isdirty ORDER BY isdirty;

CHECKPOINT;
SELECT isdirty, COUNT(*) AS pages FROM pg_buffercache
WHERE relfilenode = pg_relation_filenode('rental_copy')
GROUP BY isdirty ORDER BY isdirty;
```

> [!quote]- 실행 결과: `isdirty`가 참(t)인 페이지가 생겼다가 사라져요
>
> **실행 결과 13-04** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> UPDATE 3600
> ```
>
> | isdirty | pages |
> |---|---:|
> | f | 886 |
> | t | 78 |
>
> | isdirty | pages |
> |---|---:|
> | f | 964 |

`CHECKPOINT`는 밀린 페이지를 모두 디스크에 쓰라는 명령이에요.

**쓰기 전에 전원이 나가면요?** 커밋했다고 답한 변경이 사라지면 안 돼요. 그래서 바뀐 **내용**을 짧은 기록으로 먼저 디스크에 남겨요. 이 기록이 redo 로그와 WAL이고, [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]에서 서버를 진짜로 꺼 보며 확인해요.

### 13.5 골라 읽는 한 쪽은 차례로 읽는 한 쪽보다 비싸요

처음부터 끝까지 차례로 넘기는 것이 **순차 접근**(sequential access), 필요한 쪽만 골라 펴는 것이 **무작위 접근**(random access)이에요. PostgreSQL은 차례로 읽는 한 쪽을 1.0, 골라 읽는 한 쪽을 4.0으로 쳐요(`seq_page_cost`, `random_page_cost`의 기본값).

![[DB-13_골라_읽기와_차례로.svg]]

"인덱스가 있는데 왜 전체를 읽지?"의 첫 번째 답이 여기 있어요. 나머지는 [[#15장. 인덱스가 있는데도 왜 전체를 읽을까?|15장]]에서 이어져요.

회전하는 디스크에서는 팔이 움직이는 시간 때문에 무작위 접근이 훨씬 비쌌어요. SSD와 네트워크 저장소에서는 차이가 줄었지만 요청 횟수가 많아지는 비용은 남아요.

### 13.6 줄이 놓이는 자리는 두 제품이 달라요

![[DB-13_놓이는_자리.svg]]

**SQL: MySQL에 뒤죽박죽 넣고 순서 없이 읽기**

```sql
-- [13-05] MySQL
CREATE TABLE pk_order (id INTEGER PRIMARY KEY, memo VARCHAR(10));
INSERT INTO pk_order
VALUES (5, 'first'), (2, 'second'), (9, 'third'), (1, 'fourth');
SELECT * FROM pk_order;
```

**실행 결과 13-05** · MySQL 8.4.13에서 직접 실행

| id | memo |
|---:|---|
| 1 | fourth |
| 2 | second |
| 5 | first |
| 9 | third |

**SQL: PostgreSQL에 같은 순서로 넣고, 한 줄 고치기**

```sql
-- [13-06] PostgreSQL
CREATE TABLE pk_order (id INTEGER PRIMARY KEY, memo VARCHAR(10));
INSERT INTO pk_order
VALUES (5, 'first'), (2, 'second'), (9, 'third'), (1, 'fourth');
SELECT ctid, id, memo FROM pk_order;

UPDATE pk_order SET memo = 'changed' WHERE id = 2;
SELECT ctid, id, memo FROM pk_order;
```

**실행 결과 13-06** · PostgreSQL 17.12에서 직접 실행

| ctid | id | memo |
|---|---:|---|
| (0,1) | 5 | first |
| (0,2) | 2 | second |
| (0,3) | 9 | third |
| (0,4) | 1 | fourth |

```text
UPDATE 1
```

| ctid | id | memo |
|---|---:|---|
| (0,1) | 5 | first |
| (0,3) | 9 | third |
| (0,4) | 1 | fourth |
| (0,5) | 2 | changed |

둘 다 `ORDER BY` 없이는 보장되지 않는 순서지만([[DB-2부_읽고_쓰는_SQL의_기본기#4.5 순서를 끝까지 정하지 않으면 순서가 없어요|4.5절]]), 저장된 모양을 엿볼 수는 있어요.

- **InnoDB: 테이블이 곧 기본키 인덱스예요.** 기본키로 만든 나무 모양 인덱스의 맨 아래 칸에 줄 전체가 들어 있어요. 이것을 **클러스터드 인덱스**(clustered index)라고 해요.
- **PostgreSQL: 테이블은 쌓아 둔 더미예요.** 줄은 빈 곳이 있는 페이지에 놓이고 기본키 인덱스는 따로 있어요. 이런 저장 방식을 **힙**(heap)이라고 해요. 줄을 제자리에서 고치지 않고 새 버전을 다른 자리에 써서, 고친 줄의 주소가 `(0,2)`에서 `(0,5)`로 바뀌었어요. 옛 버전은 나중에 치워요([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]], [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]).

> [!note]- 더 깊이: InnoDB 표에 기본키가 없으면
> `NOT NULL`인 첫 `UNIQUE` 인덱스를 쓰고, 그것도 없으면 숨은 번호를 만들어 써요. 그래서 InnoDB에는 "인덱스가 하나도 없는 테이블"이 없어요.

#### 보조 인덱스에서 줄까지 가는 길도 달라요

기본키가 아닌 열로 만든 인덱스를 **보조 인덱스**(secondary index)라고 해요.

![[DB-13_보조_인덱스의_화살표.svg]]

InnoDB의 보조 인덱스는 **기본키 값**을 들고 있어서 나무를 한 번 더 내려가요. PostgreSQL은 어느 인덱스든 주소를 들고 있어서 힙을 바로 펴요.

| | InnoDB (클러스터드) | PostgreSQL (힙) |
|---|---|---|
| 기본키로 한 건 | 나무를 내려가면 줄이 바로 있어요 | 나무를 내려간 뒤 힙을 한 번 더 펴요 |
| 기본키 범위로 여러 건 | 이웃한 줄이 같은 페이지에 모여 있어요 | 넣은 순서와 기본키 순서가 비슷할 때만 모여 있어요 |
| 보조 인덱스로 한 건 | 보조 나무, 다시 기본키 나무 | 보조 나무, 힙 한 번 |
| 기본키가 길면 | 모든 보조 인덱스가 함께 커져요 | 다른 인덱스에 영향이 없어요 |
| 줄을 고치면 | 제자리에서 고치고 옛 값은 undo에 남겨요 | 새 버전을 다른 자리에 써요 |

어느 쪽이 더 낫다는 표가 아니에요. 기본키 순서로 묶어 읽는 일이 많으면 InnoDB가, 여러 인덱스로 한 건씩 찾는 일이 많으면 PostgreSQL이 유리한 경향이 있어요.

### 13.7 몇 페이지를 읽었는지 재 봐요

이용자별 인덱스를 만들고 MySQL에서 세 가지 조회의 페이지 요청 수를 비교했어요.

![[DB-13_읽은_쪽수.svg]]

- **기본키로 한 건.** 나무의 꼭대기(뿌리) 한 쪽과 맨 아래(잎) 한 쪽이에요. 100,000건짜리 테이블인데 두 번 만에 찾았어요.
- **세기만.** 보조 인덱스 안에 기본키가 들어 있으니 줄까지 가지 않아도 셀 수 있어요.
- **요금 합계.** 요금은 보조 인덱스에 없어요. 101건마다 기본키 나무를 다시 내려가서 읽었어요.

**SQL: 조회 하나가 요청한 페이지 수 재기**

```sql
-- (발췌)
SELECT variable_value INTO @before FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';

SELECT SUM(fee_krw) AS fee_sum FROM rental WHERE rider_id = 'U258';

SELECT variable_value - @before AS pages_with_lookup
FROM performance_schema.global_status
WHERE variable_name = 'Innodb_buffer_pool_read_requests';
```

> [!quote]- SQL과 결과: 세 조회를 차례로 재기
>
> ```sql
> -- [13-07] MySQL (성능 DB) (변동)
> CREATE INDEX rental_rider ON rental (rider_id);
>
> SELECT variable_value INTO @before FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
> SELECT rental_id, fee_krw FROM rental
> WHERE tenant_id = 'A' AND rental_id = 'R037759';
> SELECT variable_value - @before AS pages_pk
> FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
>
> SELECT variable_value INTO @before FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
> SELECT COUNT(rental_id) AS cnt FROM rental WHERE rider_id = 'U258';
> SELECT variable_value - @before AS pages_index_only
> FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
>
> SELECT variable_value INTO @before FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
> SELECT SUM(fee_krw) AS fee_sum FROM rental WHERE rider_id = 'U258';
> SELECT variable_value - @before AS pages_with_lookup
> FROM performance_schema.global_status
> WHERE variable_name = 'Innodb_buffer_pool_read_requests';
> ```
>
> **실행 결과 13-07** · MySQL 8.4.13에서 직접 실행
>
> | rental_id | fee_krw |
> |---|---:|
> | R037759 | 1000 |
>
> | pages_pk |
> |---:|
> | 2 |
>
> | cnt |
> |---:|
> | 101 |
>
> | pages_index_only |
> |---:|
> | 13 |
>
> | fee_sum |
> |---:|
> | 91000 |
>
> | pages_with_lookup |
> |---:|
> | 310 |

**정확히 말하면** 이건 페이지 "요청" 수이지 서로 다른 페이지의 수가 아니에요. 같은 뿌리 페이지를 101번 거치면 101번으로 세요. 서버 전체의 누적값이라서 다른 연결이 일하면 섞이니, 혼자 쓰는 실습 DB에서만 이렇게 재세요.

#### PostgreSQL에서 재면

| 조회 | 읽은 쪽 | 까닭 |
|---|---|---|
| 기본키로 한 건 | 4쪽 | 기본키 인덱스의 뿌리, 가지, 잎 세 층과 힙 한 쪽 |
| 101건 세기만 | 3쪽 | 인덱스만 읽었어요(`Heap Fetches: 0`) |
| 101건 요금 합계 | 103쪽 | 인덱스 2쪽과 힙 101쪽. 대여가 100일에 흩어져 있어 **한 건마다 다른 페이지**예요 |

**SQL: 같은 세 조회를 `BUFFERS`로 재기**

```sql
-- [13-08] PostgreSQL (성능 DB) (변동)
CREATE INDEX rental_rider ON rental (rider_id);
VACUUM (ANALYZE) rental;

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT rental_id, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R037759';

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT COUNT(*) FROM rental WHERE rider_id = 'U258';

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT SUM(fee_krw) FROM rental WHERE rider_id = 'U258';
```

> [!quote]- 실행 결과: 세 계획의 원문
>
> **실행 결과 13-08** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Index Scan using rental_pkey on rental  (cost=0.42..8.44 rows=1 width=12) (actual rows=1 loops=1)
>   Index Cond: (((tenant_id)::text = 'A'::text) AND ((rental_id)::text = 'R037759'::text))
>   Buffers: shared hit=4
> Planning:
>   Buffers: shared hit=14
> Planning Time: 0.147 ms
> Execution Time: 0.041 ms
> ```
>
> ```text
> Aggregate  (cost=6.29..6.30 rows=1 width=8) (actual rows=1 loops=1)
>   Buffers: shared hit=1 read=2
>   ->  Index Only Scan using rental_rider on rental  (cost=0.29..6.04 rows=100 width=0) (actual rows=101 loops=1)
>         Index Cond: (rider_id = 'U258'::text)
>         Heap Fetches: 0
>         Buffers: shared hit=1 read=2
> Planning:
>   Buffers: shared hit=3
> Planning Time: 0.093 ms
> Execution Time: 0.074 ms
> ```
>
> ```text
> Aggregate  (cost=295.23..295.24 rows=1 width=8) (actual rows=1 loops=1)
>   Buffers: shared hit=103
>   ->  Bitmap Heap Scan on rental  (cost=5.07..294.98 rows=100 width=4) (actual rows=101 loops=1)
>         Recheck Cond: ((rider_id)::text = 'U258'::text)
>         Heap Blocks: exact=101
>         Buffers: shared hit=103
>         ->  Bitmap Index Scan on rental_rider  (cost=0.00..5.04 rows=100 width=0) (actual rows=101 loops=1)
>               Index Cond: ((rider_id)::text = 'U258'::text)
>               Buffers: shared hit=2
> Planning Time: 0.094 ms
> Execution Time: 0.499 ms
> ```
>
> `Bitmap Heap Scan`은 인덱스에서 주소를 먼저 다 모은 뒤 페이지 번호 순으로 정리해서 읽는 방법이에요. 같은 페이지를 두 번 펴지 않고, 여기저기 읽기를 차례로 읽기에 가깝게 바꿔요.

### 13.8 줄로 모을 수도, 열로 모을 수도 있어요

![[DB-13_줄과_열.svg]]

지금까지처럼 한 줄의 모든 열을 붙여 저장하면 **행 지향**(row-oriented), 같은 열의 값끼리 붙여 저장하면 **열 지향**(column-oriented)이에요. 행 지향은 한 건을 통째로 읽고 쓰는 서비스에 어울려요. BigQuery, ClickHouse, Parquet 파일은 열 지향이에요.

| | 전체 요금 합계에 읽는 양 | 계산 |
|---|---:|---|
| 행 지향 | 약 7.6MB | 925쪽 × 8,192바이트 |
| 열 지향 | 약 0.4MB | 100,000건 × 4바이트 |

같은 종류의 값이 이어지니 압축도 잘돼요. 대신 대여 한 건을 고치려면 열마다 흩어진 자리를 모두 손봐야 해요. 표의 숫자는 **크기만 어림한 값**이고, 이 책에서 열 지향 제품을 실행하지는 않았어요. 언제 따로 두는지는 [[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]에서 다뤄요.

### 13.9 틀려 보기: 결과 줄 수로 비용을 짐작하기

"결과가 한 줄뿐인데 왜 느리죠?" 이런 질문을 자주 받아요.

![[DB-13_0줄인데_전부.svg]]

**SQL: 없는 요금 찾기와 아무 100줄 가져오기**

```sql
-- [13-09] PostgreSQL (성능 DB) (변동)
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT rental_id FROM rental WHERE fee_krw = 777;

EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT * FROM rental LIMIT 100;
```

> [!quote]- 실행 결과: 0줄에 925쪽, 100줄에 2쪽
>
> **실행 결과 13-09** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Seq Scan on rental  (cost=0.00..2175.00 rows=1 width=8) (actual rows=0 loops=1)
>   Filter: (fee_krw = 777)
>   Rows Removed by Filter: 100000
>   Buffers: shared hit=925
> Planning Time: 0.039 ms
> Execution Time: 9.874 ms
> ```
>
> ```text
> Limit  (cost=0.00..1.93 rows=100 width=35) (actual rows=100 loops=1)
>   Buffers: shared hit=2
>   ->  Seq Scan on rental  (cost=0.00..1925.00 rows=100000 width=35) (actual rows=100 loops=1)
>         Buffers: shared hit=2
> Planning:
>   Buffers: shared hit=13
> Planning Time: 0.120 ms
> Execution Time: 0.021 ms
> ```

느린 조회를 볼 때 처음 던질 질문은 "몇 줄이 나왔나"가 아니라 **"몇 쪽을 읽었나"예요.**

### 13.10 실무로 넓히기

- **버퍼 적중률만 보고 안심하지 않아요.** 적중률 99.9%라도 조회 한 번이 메모리에서 100만 쪽을 훑으면 느려요. CPU를 태우며 읽는 양 자체를 줄이는 게 먼저예요.
- **메모리 크기.** 전용 서버에서 InnoDB 버퍼 풀은 물리 메모리의 최대 80%까지 주는 일이 많다고 MySQL 문서가 적고, PostgreSQL 문서는 운영체제 캐시도 쓰기 때문에 `shared_buffers`를 25%에서 시작하라고 권해요. 같은 숫자를 옮겨 쓰면 안 되는 대표적인 설정이에요.
- **InnoDB의 기본키는 짧게.** 보조 인덱스마다 기본키가 따라 들어가요. 36글자 UUID를 기본키로 쓰면 인덱스 다섯 개에 36바이트가 다섯 번 더 들어가는 셈이에요. 순서 없는 값의 다른 문제는 [[#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]에서 봐요.
- **큰 글은 따로 저장돼요.** 긴 `TEXT`나 JSON은 줄과 다른 페이지에 놓일 수 있어요. 그런 열을 `SELECT *`로 함께 읽으면 줄마다 페이지를 더 펴요. 목록 화면에서는 빼세요.

### 13.11 직접 해 보기

- **조회가 지나가는 길 그리기.** 종이에 InnoDB와 PostgreSQL의 그림을 그리고, `SELECT fee_krw FROM rental WHERE rider_id = 'U258'`이 지나가는 길을 화살표로 표시하세요. 인덱스를 `(rider_id, fee_krw)`로 만들면 어느 화살표가 없어지나요?
- **이용자 순서로 다시 쌓기.** PostgreSQL에서 `rental`을 이용자 순서로 다시 쌓는 `CLUSTER rental USING rental_rider`를 실행한 뒤, U258의 요금 합계를 구하는 조회를 다시 재 보세요. 페이지 수가 어떻게 될까요?

> [!success]- 해설: 요금까지 인덱스에 있으면 줄로 가는 화살표가 없어져요
> InnoDB에서는 기본키 나무로 내려가는 화살표가, PostgreSQL에서는 힙으로 가는 화살표가 없어져요. 필요한 열이 모두 인덱스 안에 있는 이런 인덱스를 커버링 인덱스라고 하고, [[#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]에서 다뤄요.

> [!success]- 해설: 다시 쌓으면 101쪽이던 힙 읽기가 한두 쪽으로 줄어요
> 같은 이용자의 대여가 나란히 모여요. 줄 수도 SQL도 그대로인데 **놓인 자리**만 바뀌었어요.
>
> ```sql
> -- [13-10] PostgreSQL (성능 DB) (변동)
> CLUSTER rental USING rental_rider;
> VACUUM (ANALYZE) rental;
> EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
> SELECT SUM(fee_krw) FROM rental WHERE rider_id = 'U258';
> ```
>
> **실행 결과 13-10** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> CLUSTER
> ```
>
> ```text
> Aggregate  (cost=10.29..10.30 rows=1 width=8) (actual rows=1 loops=1)
>   Buffers: shared hit=2 read=2
>   ->  Index Scan using rental_rider on rental  (cost=0.29..10.04 rows=100 width=4) (actual rows=101 loops=1)
>         Index Cond: ((rider_id)::text = 'U258'::text)
>         Buffers: shared hit=2 read=2
> Planning:
>   Buffers: shared hit=10
> Planning Time: 0.179 ms
> Execution Time: 0.078 ms
> ```
>
> 다만 `CLUSTER`는 한 번 정리할 뿐이고 그 뒤에 들어오는 줄은 다시 흩어져요. 실행하는 동안 테이블을 읽지도 쓰지도 못하게 잠가서 운영 중에는 쉽게 쓸 수 없어요. 그리고 시작 시각 순서로 모여 있던 장점은 사라져요. 한 테이블이 물리적으로 따를 수 있는 순서는 하나뿐이에요.

**맞았는지 판정하는 법.** `Buffers`의 숫자가 인덱스 몇 쪽과 테이블 몇 쪽인지 나눠서 말할 수 있으면 돼요.

### 13.12 복습하고 넘어가기

**핵심 세 문장**

1. 디스크와 메모리 사이에는 줄이 아니라 페이지가 오가고, 느림의 크기는 읽은 페이지 수로 가늠해요.
2. InnoDB의 테이블은 기본키 순서로 짠 나무이고 보조 인덱스는 기본키를 들고 있어요. PostgreSQL의 테이블은 쌓아 둔 더미이고 모든 인덱스가 주소를 들고 있어요.
3. 고친 내용은 메모리의 페이지에 먼저 적히고, 디스크의 페이지는 나중에 따라가요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "결과가 적으면 조금 읽는다" | 결과가 0줄이어도 전부 읽을 수 있어요 |
| "`Buffers: read`는 디스크를 읽은 것이다" | 운영체제 캐시에서 왔을 수도 있어요 |
| "기본키 인덱스는 두 제품에서 같은 구조다" | InnoDB는 잎에 줄이 있고, PostgreSQL은 주소가 있어요 |

**면접 질문.** "InnoDB에서 보조 인덱스로 조회하면 왜 한 번 더 찾아가나요?" 이어지는 질문: "그 비용을 없애려면 어떻게 하고, 대신 무엇을 내주나요?" 모범 답변은 [[DB_면접_문제집#면접 13. InnoDB에서 보조 인덱스로 조회하면 왜 한 번 더 찾아가나요?|면접 13]]에 있어요.

**근거.** InnoDB의 저장 구조는 [MySQL 8.4 Clustered and Secondary Indexes](https://dev.mysql.com/doc/refman/8.4/en/innodb-index-types.html)와 [The Physical Structure of an InnoDB Index](https://dev.mysql.com/doc/refman/8.4/en/innodb-physical-structure.html), 버퍼 풀의 3/8 지점과 80%는 [InnoDB Buffer Pool](https://dev.mysql.com/doc/refman/8.4/en/innodb-buffer-pool.html), PostgreSQL의 페이지 구조와 CTID는 [PostgreSQL 17 Database Page Layout](https://www.postgresql.org/docs/17/storage-page-layout.html), 공유 버퍼 권장값은 [Resource Consumption](https://www.postgresql.org/docs/17/runtime-config-resource.html), 페이지 비용은 [Query Planning](https://www.postgresql.org/docs/17/runtime-config-query.html), 버퍼 비우기는 [pg_buffercache](https://www.postgresql.org/docs/17/pgbuffercache.html)에서 확인했어요. 페이지 수와 시간은 모두 직접 실행한 값이에요.

**다음 장으로.** 나무를 두세 번 내려가면 십만 건에서 한 건을 찾는다고 했어요. 그 나무는 어떻게 생겼고, 왜 열의 순서가 중요할까요? [[#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]에서 인덱스를 만들어 봐요.

---

## 14장. 인덱스에서 열 순서가 왜 중요할까?

**인덱스는 첫 열부터 차례로 정렬해 둔 목록이라서예요. 앞 열을 모르거나 앞 열이 범위면, 찾는 줄이 여기저기 흩어져서 필요 없는 줄까지 읽어요.**

![[DB-14_붙어_있나_흩어졌나.svg]]

- **딱 맞는 값**으로 거르는 열을 앞에, **범위나 정렬**에 쓰는 열을 그다음에 둬요.
- 필요한 열이 모두 인덱스 안에 있으면 **표를 펴지 않아도** 돼요.
- 인덱스마다 **쓰는 일이 늘어요.** 열마다 하나씩 만드는 건 답이 아니에요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]]의 페이지, 클러스터드 인덱스와 힙 |
| 끝나면 할 수 있는 일 | 조회 조건을 "딱 맞는 값, 범위, 정렬"로 나눠 복합 인덱스의 열 순서를 정하고, 늘어나는 비용을 말해요 |
| 새로 나오는 말 | B-트리, 복합 인덱스, 선택도, 커버링 인덱스, 페이지 분할 |

### 14.1 인덱스는 정렬해 둔 찾아보기예요

책 뒤의 찾아보기는 낱말을 가나다순으로 늘어놓고 쪽 번호를 적어 둬요. **인덱스**(index)도 고른 열의 값을 순서대로 늘어놓고, 줄을 찾아갈 단서를 붙여 둔 별도의 자료예요. 단서는 InnoDB에서는 기본키, PostgreSQL에서는 줄의 주소예요([[#13.6 줄이 놓이는 자리는 두 제품이 달라요|13.6절]]).

찾아보기와 다른 점은 둘이에요. 줄이 바뀔 때마다 **인덱스도 함께 고쳐야** 하고, 백만 개의 값에서도 몇 번 만에 찾도록 **B-트리**(B-tree)라는 나무 모양으로 쌓아 둬요.

![[DB-14_나무를_내려가기.svg]]

"R033 이하니까 왼쪽", "R011부터니까 두 번째"처럼 **층마다 한 쪽만** 읽어요. 진짜 나무는 훨씬 넓적하고, 잎끼리 이어 두는 등 조금씩 고친 형태를 써요.

**SQL: 성능 DB의 기본키 인덱스 열어 보기**

```sql
-- [14-01] PostgreSQL (성능 DB)
CREATE EXTENSION IF NOT EXISTS pgstattuple;
SELECT tree_level, internal_pages, leaf_pages, avg_leaf_density
FROM pgstatindex('rental_pkey');
```

**실행 결과 14-01** · PostgreSQL 17.12에서 직접 실행

| tree_level | internal_pages | leaf_pages | avg_leaf_density |
|---:|---:|---:|---:|
| 2 | 3 | 384 | 89.84 |

`tree_level`이 2라는 말은 잎 위로 두 층이 더 있다는 뜻이에요. 잎이 384쪽인데 그 위는 뿌리까지 합쳐 3쪽뿐이에요. 한 가지가 백 개가 넘는 자식을 가리키니까요.

#### 줄이 700배가 되어도 읽는 쪽은 하나만 늘어요

InnoDB의 대여표에서 어림하면 가지 한 쪽이 약 700개를 가리키고 잎 한 쪽에 약 290줄이 들어요.

| 나무의 높이 | 담을 수 있는 줄 | 계산 |
|---|---|---|
| 2층 (뿌리와 잎) | 약 20만 줄 | 700 × 290 |
| 3층 | 약 1억 4천만 줄 | 700 × 700 × 290 |

인덱스로 한 건 찾기가 데이터가 커져도 거의 그대로 빠른 이유예요. 키가 길거나 줄이 크면 700과 290은 줄어들어요.

### 14.2 정렬되어 있어서 세 가지를 할 수 있어요

| 할 수 있는 일 | 어떻게 | 쓰이는 조건 |
|---|---|---|
| 딱 한 값 찾기 | 나무를 내려가요 | `=` |
| 구간 읽기 | 시작점을 찾은 뒤 옆 잎으로 계속 넘어가요 | `>=`, `<`, `BETWEEN`, `LIKE '가람%'` |
| 정렬 건너뛰기 | 이미 순서대로라서 읽는 대로 내보내요. 거꾸로도 읽을 수 있어요 | `ORDER BY` |

**못 하는 일은 "끝만 아는 값 찾기"예요.** 찾아보기에서 끝 글자가 '역'인 낱말을 찾으려면 처음부터 끝까지 봐야 해요. `LIKE '%역'`이 그래요. [[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]에서 직접 봐요.

### 14.3 여러 열을 묶으면 앞 열부터 정렬돼요

열 여러 개로 만든 **복합 인덱스**(composite index)는 첫 열로 먼저 줄을 세우고, 같으면 둘째 열, 그것도 같으면 셋째 열로 세워요. 전화번호부가 성, 이름 순서인 것과 같아요. "이름이 지은인 사람"은 성마다 흩어져 있어서 전화번호부로 못 찾아요.

장의 첫 그림이 "A 지역 S1 대여소에서 5월 18일(한국 날짜)에 시작한 반납 완료 대여"를 두 순서로 늘어놓은 모습이에요.

> [!quote]- SQL과 결과: 일곱 줄을 두 순서로 정렬해 보기 (`hit`가 찾는 줄)
>
> ```sql
> -- [14-02] 공통
> SELECT station_id, ride_state, started_utc, rental_id,
>        CASE WHEN station_id = 'S1' AND ride_state = 'CLOSED'
>              AND started_utc >= '2026-05-17 15:00:00'
>              AND started_utc <  '2026-05-18 15:00:00'
>             THEN 'hit' ELSE '' END AS wanted
> FROM rental WHERE tenant_id = 'A'
> ORDER BY station_id, ride_state, started_utc, rental_id;
>
> SELECT started_utc, station_id, ride_state, rental_id,
>        CASE WHEN station_id = 'S1' AND ride_state = 'CLOSED'
>              AND started_utc >= '2026-05-17 15:00:00'
>              AND started_utc <  '2026-05-18 15:00:00'
>             THEN 'hit' ELSE '' END AS wanted
> FROM rental WHERE tenant_id = 'A'
> ORDER BY started_utc, station_id, ride_state, rental_id;
> ```
>
> **실행 결과 14-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | ride_state | started_utc | rental_id | wanted |
> |---|---|---|---|---|
> | S1 | CLOSED | 2026-05-17 14:59:59 | R01 | (빈 문자열) |
> | S1 | CLOSED | 2026-05-17 15:00:00 | R02 | hit |
> | S1 | CLOSED | 2026-05-18 00:00:00 | R03 | hit |
> | S1 | CLOSED | 2026-05-18 15:00:00 | R07 | (빈 문자열) |
> | S2 | CLOSED | 2026-05-18 00:00:00 | R04 | (빈 문자열) |
> | S2 | CLOSED | 2026-05-18 14:59:59 | R05 | (빈 문자열) |
> | S3 | OPEN | 2026-05-18 06:00:00 | R06 | (빈 문자열) |
>
> | started_utc | station_id | ride_state | rental_id | wanted |
> |---|---|---|---|---|
> | 2026-05-17 14:59:59 | S1 | CLOSED | R01 | (빈 문자열) |
> | 2026-05-17 15:00:00 | S1 | CLOSED | R02 | hit |
> | 2026-05-18 00:00:00 | S1 | CLOSED | R03 | hit |
> | 2026-05-18 00:00:00 | S2 | CLOSED | R04 | (빈 문자열) |
> | 2026-05-18 06:00:00 | S3 | OPEN | R06 | (빈 문자열) |
> | 2026-05-18 14:59:59 | S2 | CLOSED | R05 | (빈 문자열) |
> | 2026-05-18 15:00:00 | S1 | CLOSED | R07 | (빈 문자열) |

#### 100,000건에서 재면 3,024줄과 5,600줄이에요

두 인덱스를 차례로 쓰게 하고, 저장 엔진에게 "다음 줄"을 몇 번 부탁했는지 셌어요([[#12.6 실행기는 저장 엔진에게 한 줄씩 부탁해요|12.6절]]).

| 인덱스의 열 순서 | 답 | 읽은 줄 |
|---|---:|---:|
| 지역, 대여소, 상태, 시각 (`idx_a`) | 3,024건 | **3,024** |
| 지역, 시각, 대여소, 상태 (`idx_b`) | 3,024건 | **5,600** |

5,600은 "A 지역의 일주일 치 전부"(하루 800건 × 7일)예요. **범위 조건을 만나면 그 뒤의 열은 더 이상 구간을 좁히지 못해요.**

**SQL: 인덱스를 정해 주고 읽은 줄 세기**

```sql
-- [14-03] MySQL (성능 DB)
CREATE INDEX idx_a ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id);
CREATE INDEX idx_b ON rental
    (tenant_id, started_utc, station_id, ride_state, rental_id);

FLUSH STATUS;
SELECT COUNT(rental_id) AS cnt FROM rental FORCE INDEX (idx_a)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
SHOW SESSION STATUS LIKE 'Handler_read_next';

FLUSH STATUS;
SELECT COUNT(rental_id) AS cnt FROM rental FORCE INDEX (idx_b)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
SHOW SESSION STATUS LIKE 'Handler_read_next';
```

> [!quote]- 실행 결과: 답은 같고 `Handler_read_next`만 달라요
>
> **실행 결과 14-03** · MySQL 8.4.13에서 직접 실행
>
> | cnt |
> |---:|
> | 3024 |
>
> | Variable_name | Value |
> |---|---|
> | Handler_read_next | 3024 |
>
> | cnt |
> |---:|
> | 3024 |
>
> | Variable_name | Value |
> |---|---|
> | Handler_read_next | 5600 |

### 14.4 열 순서는 "딱 맞는 값, 범위나 정렬, 끝맺음"이에요

1. **딱 맞는 값(`=`, `IN`)으로 거르는 열을 앞에** 둬요.
2. 그다음에 **범위로 거르거나 정렬하는 열**을 하나 둬요.
3. 정렬의 끝을 유일하게 만드는 열(`rental_id`)을 이어 붙여요.
4. 읽기만 할 열은 맨 뒤에 붙일지 따로 정해요([[#14.6 필요한 열이 다 있으면 표에 안 가요|14.6절]]).

이 규칙으로 만든 `idx_a`에 조건을 하나씩 빼면서 읽은 페이지를 쟀어요.

![[DB-14_어디까지_좁히나.svg]]

- **상태가 빠지면** 시각은 상태마다 따로 정렬돼 있어서, S1의 모든 줄을 지나가며 시각을 확인해요.
- **지역이 빠지면** 맨 앞 열을 모르니 구간을 못 잡아서 표 전체를 읽어요.

**SQL: 세 조회의 계획과 읽은 페이지**

```sql
-- [14-04] PostgreSQL (성능 DB) (변동)
CREATE INDEX idx_a ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id);
VACUUM (ANALYZE) rental;

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT rental_id FROM rental
WHERE station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
```

> [!quote]- 실행 결과: 세 계획의 원문
>
> **실행 결과 14-04** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Index Only Scan using idx_a on rental (actual rows=3024 loops=1)
>   Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (ride_state = 'CLOSED'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>   Heap Fetches: 0
>   Buffers: shared hit=1 read=21
> Planning:
>   Buffers: shared hit=24
> ```
>
> ```text
> Index Only Scan using idx_a on rental (actual rows=3360 loops=1)
>   Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>   Heap Fetches: 0
>   Buffers: shared hit=22 read=271
> ```
>
> ```text
> Seq Scan on rental (actual rows=3780 loops=1)
>   Filter: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>   Rows Removed by Filter: 96220
>   Buffers: shared hit=925
> ```

> [!warning] 계획에 조건이 적혀 있다고 구간을 좁힌 건 아니에요
> 상태가 빠진 조회의 `Index Cond`에도 시각 조건이 적혀 있어서 인덱스를 잘 쓴 것처럼 보여요. PostgreSQL 문서의 규칙은 이래요. 앞쪽 열의 `=` 조건과, `=`이 없는 첫 열의 범위 조건까지만 **읽을 구간을 줄여요.** 그보다 오른쪽 열의 조건은 인덱스 안에서 확인해서 테이블에 가는 횟수만 줄여요. 그래서 이름이 아니라 **페이지 수**를 봐야 해요.

> [!info]- (심화) 앞 열을 건너뛰는 방법
> 앞 열의 값 종류가 아주 적으면 "A일 때, B일 때"로 나눠 각각 구간을 잡을 수 있어요. MySQL은 이것을 스킵 스캔(skip scan)이라고 하고, 조회가 인덱스의 열만 참조하고 한 테이블만 쓰는 등 조건이 맞을 때 골라요. `EXPLAIN`에 `Using index for skip scan`이라고 나와요. PostgreSQL 17에는 이 방법이 없어서 지역이 빠진 조회가 전체를 읽었어요. 앞 열의 종류가 많으면 어차피 소용없으니, 이 기능을 믿고 열 순서를 정하지는 마세요.

> [!info]- (심화) MySQL에서 몇 번째 열까지 썼는지 보기: key_len
> MySQL의 `EXPLAIN`에는 `key_len`이 있어요. 구간을 잡는 데 쓴 키의 최대 길이(바이트)예요. `idx_a`에서 `VARCHAR(8)`은 글자당 최대 4바이트에 길이 표시 2바이트를 더해 34, `VARCHAR(10)`은 42, `TIMESTAMP`는 4예요. 34 + 34 + 42 + 4 = 114가 나오면 시각까지 네 열을 썼다는 뜻이고, 34면 지역까지만 썼다는 뜻이에요.

### 14.5 조건이 얼마나 걸러 주는지는 값마다 달라요

**선택도**(selectivity)는 조건을 통과하는 줄의 비율이에요. 작을수록 잘 거르는 조건이에요.

![[DB-14_통과하는_비율.svg]]

`CLOSED`처럼 90%가 통과하는 조건 하나만으로는 인덱스가 도움이 안 돼요. 9만 번 테이블을 오가느니 처음부터 읽는 게 싸니까요([[#13.5 골라 읽는 한 쪽은 차례로 읽는 한 쪽보다 비싸요|13.5절]]).

**SQL: 조건마다 통과하는 비율 구하기**

```sql
-- [14-05] 공통 (성능 DB)
SELECT ROUND(AVG(CASE WHEN tenant_id = 'A'
                      THEN 1.0 ELSE 0 END), 4) AS tenant_a,
       ROUND(AVG(CASE WHEN station_id = 'S1'
                      THEN 1.0 ELSE 0 END), 4) AS station_s1,
       ROUND(AVG(CASE WHEN ride_state = 'CLOSED'
                      THEN 1.0 ELSE 0 END), 4) AS state_closed,
       ROUND(AVG(CASE WHEN ride_state = 'OPEN'
                      THEN 1.0 ELSE 0 END), 4) AS state_open,
       ROUND(AVG(CASE WHEN rider_id = 'U258'
                      THEN 1.0 ELSE 0 END), 4) AS rider_u258,
       COUNT(DISTINCT rider_id) AS riders
FROM rental;
```

**실행 결과 14-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_a | station_s1 | state_closed | state_open | rider_u258 | riders |
|---:|---:|---:|---:|---:|---:|
| 0.8000 | 0.6000 | 0.9000 | 0.1000 | 0.0010 | 997 |

**"선택도가 좋은 열을 앞에 두라"는 말은 반만 맞아요.** 모든 조건이 `=`인 조회라면 `(대여소, 이용자)`든 `(이용자, 대여소)`든 찾는 줄이 딱 붙어 있어서 읽는 양이 같아요. 순서를 가르는 것은 두 가지예요.

- 그 앞부분을 **함께 쓰는 다른 조회**가 있는가
- **범위와 정렬**이 뒤에 오는가

우리 조회에서 지역 A는 80%나 통과시키는 약한 조건이지만, 모든 조회에 `=`으로 들어가니 맨 앞이 맞아요.

### 14.6 필요한 열이 다 있으면 표에 안 가요

조회에 필요한 열이 모두 인덱스 안에 있으면, 그 인덱스를 그 조회의 **커버링 인덱스**(covering index)라고 해요. [[#13.7 몇 페이지를 읽었는지 재 봐요|13.7절]]에서 요금 합계가 300쪽, 건수 세기가 13쪽이었던 차이가 이것이에요.

![[DB-14_표까지_가나.svg]]

**SQL: 요금을 빼고, 넣고 계획 비교하기**

```sql
-- [14-06] MySQL (성능 DB)
EXPLAIN SELECT rental_id, started_utc FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
```

**실행 결과 14-06** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=table,type,key,key_len,rows,Extra-->

| table | type | key | key_len | rows | Extra |
|---|---|---|---|---:|---|
| rental | range | idx_a | 114 | 3024 | Using where; Using index |

| table | type | key | key_len | rows | Extra |
|---|---|---|---|---:|---|
| rental | range | idx_a | 114 | 3024 | Using index condition |

두 표시는 이름이 비슷하지만 뜻이 달라요.

| `Extra` | 뜻 |
|---|---|
| `Using index` | 인덱스만으로 답했어요 |
| `Using index condition` | 인덱스 안에서 조건을 먼저 확인하고, 통과한 줄만 **테이블에서 가져와요** |

#### PostgreSQL은 읽기만 할 열을 INCLUDE로 실어 보내요

정렬에는 끼지 않고 잎에 실려만 가요.

**SQL: 요금을 덧붙인 인덱스로 합계 구하기**

```sql
-- [14-07] PostgreSQL (성능 DB) (변동)
CREATE INDEX idx_a_fee ON rental
    (tenant_id, station_id, ride_state, started_utc, rental_id)
    INCLUDE (fee_krw);
VACUUM (ANALYZE) rental;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
DROP INDEX idx_a_fee;
```

> [!quote]- 실행 결과: `Index Only Scan`, `Heap Fetches: 0`
>
> **실행 결과 14-07** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate (actual rows=1 loops=1)
>   Buffers: shared hit=1 read=25
>   ->  Index Only Scan using idx_a_fee on rental (actual rows=3024 loops=1)
>         Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (ride_state = 'CLOSED'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>         Heap Fetches: 0
>         Buffers: shared hit=1 read=25
> Planning:
>   Buffers: shared hit=21
> ```

**이름이 `Index Only Scan`이어도 표에 갈 수 있어요.** 줄이 지금 보여도 되는 버전인지는 힙에 적혀 있어요. 그래서 "이 페이지의 줄은 모두에게 보인다"는 표시를 모아 둔 **가시성 지도**(visibility map)를 확인하고, 표시가 없는 페이지는 힙에 다녀와요. 자주 바뀌는 테이블에서는 `Heap Fetches`가 커질 수 있어요. `VACUUM`이 이 표시를 해 줘요.

### 14.7 인덱스마다 쓰는 일이 늘어요

줄을 하나 넣을 때마다 모든 인덱스의 알맞은 자리에도 넣어야 해요.

![[DB-14_쓰기의_값.svg]]

기록량은 고장에 대비해 디스크에 남기는 `WAL`의 양이에요([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]). 인덱스를 합친 크기도 테이블의 두 배를 넘었어요. 100,000건을 한 번에 넣은 실험이라서 한 건씩 넣을 때의 비율과는 다를 수 있어요.

> [!quote]- SQL과 결과: 인덱스 없는 표와 다섯 개인 표에 100,000건 넣기
>
> ```sql
> -- [14-08] PostgreSQL (성능 DB) (변동)
> CREATE TABLE ride_0 (LIKE rental);
> CREATE TABLE ride_5 (LIKE rental);
> CREATE INDEX ON ride_5 (tenant_id, rental_id);
> CREATE INDEX ON ride_5 (rider_id);
> CREATE INDEX ON ride_5 (station_id, started_utc);
> CREATE INDEX ON ride_5 (started_utc);
> CREATE INDEX ON ride_5
>     (tenant_id, station_id, ride_state, started_utc, rental_id);
>
> EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF)
> INSERT INTO ride_0 SELECT * FROM rental;
> EXPLAIN (ANALYZE, WAL, COSTS OFF, TIMING OFF)
> INSERT INTO ride_5 SELECT * FROM rental;
>
> SELECT pg_size_pretty(pg_table_size('ride_5'))   AS table_size,
>        pg_size_pretty(pg_indexes_size('ride_5')) AS index_size;
> ```
>
> **실행 결과 14-08** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Insert on ride_0 (actual rows=0 loops=1)
>   WAL: records=100000 bytes=9821920
>   ->  Seq Scan on rental (actual rows=100000 loops=1)
> Planning Time: 0.119 ms
> Execution Time: 88.124 ms
> ```
>
> ```text
> Insert on ride_5 (actual rows=0 loops=1)
>   WAL: records=606678 bytes=52957290
>   ->  Seq Scan on rental (actual rows=100000 loops=1)
> Planning Time: 0.071 ms
> Execution Time: 1831.278 ms
> ```
>
> | table_size | index_size |
> |---|---|
> | 7424 kB | 18 MB |

#### 뒤죽박죽인 키는 잎을 자꾸 나눠요

꽉 찬 잎에 새 값을 끼워 넣어야 하면 잎을 둘로 나눠 반씩 담아요. 이것이 **페이지 분할**(page split)이에요.

![[DB-14_잎이_나뉘어요.svg]]

줄 수와 글자 수가 같은데 무작위 키의 잎이 30~40% 더 많아요. InnoDB에서는 이 잎이 **테이블 자체**라서 영향이 더 커요. PostgreSQL은 테이블 크기는 같고 인덱스만 커졌어요. UUID를 기본키로 쓰고 싶다면 앞부분이 시간순으로 커지는 버전(UUIDv7)이 이 문제를 줄여 줘요.

> [!quote]- SQL과 결과: 차례대로인 키와 무작위 키 100,000건씩 넣기 (MySQL)
>
> ```sql
> -- [14-09] MySQL (성능 DB)
> SET SESSION cte_max_recursion_depth = 200000;
> CREATE TABLE key_seq (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
> CREATE TABLE key_rnd (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
> INSERT INTO key_seq
> WITH RECURSIVE n(i) AS (
>     SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 100000)
> SELECT LPAD(i, 32, '0'), REPEAT('a', 20) FROM n;
> INSERT INTO key_rnd
> WITH RECURSIVE n(i) AS (
>     SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 100000)
> SELECT MD5(i), REPEAT('a', 20) FROM n;
> ANALYZE TABLE key_seq, key_rnd;
>
> SELECT table_name, stat_value AS leaf_pages
> FROM mysql.innodb_index_stats
> WHERE database_name = DATABASE()
>   AND table_name IN ('key_seq', 'key_rnd') AND stat_name = 'n_leaf_pages'
> ORDER BY table_name DESC;
> ```
>
> **실행 결과 14-09** · MySQL 8.4.13에서 직접 실행
>
> | table_name | leaf_pages |
> |---|---:|
> | key_seq | 477 |
> | key_rnd | 656 |
>
> MySQL 문서는 순서대로 넣으면 페이지가 약 15/16까지 차고, 무작위면 1/2에서 15/16 사이라고 적어요.

> [!quote]- SQL과 결과: 같은 실험 (PostgreSQL)
>
> ```sql
> -- [14-10] PostgreSQL (성능 DB)
> CREATE TABLE key_seq (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
> CREATE TABLE key_rnd (id CHAR(32) PRIMARY KEY, pad VARCHAR(20) NOT NULL);
> INSERT INTO key_seq SELECT LPAD(i::text, 32, '0'), REPEAT('a', 20)
> FROM generate_series(1, 100000) AS g(i);
> INSERT INTO key_rnd SELECT MD5(i::text), REPEAT('a', 20)
> FROM generate_series(1, 100000) AS g(i);
>
> SELECT 'key_seq' AS table_name,
>        pg_relation_size('key_seq') / 8192 AS table_pages,
>        leaf_pages, avg_leaf_density
> FROM pgstatindex('key_seq_pkey')
> UNION ALL
> SELECT 'key_rnd', pg_relation_size('key_rnd') / 8192,
>        leaf_pages, avg_leaf_density
> FROM pgstatindex('key_rnd_pkey');
> ```
>
> **실행 결과 14-10** · PostgreSQL 17.12에서 직접 실행
>
> | table_name | table_pages | leaf_pages | avg_leaf_density |
> |---|---:|---:|---:|
> | key_seq | 1031 | 715 | 89.9 |
> | key_rnd | 1031 | 943 | 68.33 |

### 14.8 겹치는 인덱스는 지우기 전에 외래키를 봐요

`(지역, 대여소)` 인덱스가 있는데 `(지역, 대여소, 상태, …)`를 새로 만들면 짧은 것은 대부분 필요 없어져요. 앞부분이 같으니까요.

**SQL: MySQL이 찾아 주는 겹친 인덱스**

```sql
-- [14-12] MySQL (성능 DB)
CREATE INDEX idx_dup ON rental (tenant_id, station_id);
SELECT redundant_index_name, redundant_index_columns, dominant_index_name
FROM sys.schema_redundant_indexes WHERE table_schema = DATABASE();
DROP INDEX idx_dup ON rental;
```

**실행 결과 14-12** · MySQL 8.4.13에서 직접 실행

| redundant_index_name | redundant_index_columns | dominant_index_name |
|---|---|---|
| idx_dup | tenant_id,station_id | idx_a |

지우기 전에 **안 쓰는지도** 확인해요. MySQL은 `sys.schema_unused_indexes`, PostgreSQL은 `pg_stat_user_indexes`의 `idx_scan`이 서버가 켜진 뒤(또는 통계를 초기화한 뒤) 쓰인 횟수를 알려 줘요. 월말 정산에만 쓰는 인덱스는 월초에 0으로 보이니, 관찰 기간이 업무 주기를 덮는지 따져요.

#### 외래키가 기댄 인덱스는 지울 수 없어요

MySQL은 외래키 열에 인덱스가 없으면 자동으로 만들어요([[DB-1부_한_행의_의미와_데이터_모델링#03장. 잘못된 데이터를 처음부터 막을 수 있을까?|03장]]).

![[DB-14_말없이_바뀐_인덱스.svg]]

"외래키를 지킬 수 있는 다른 인덱스를 만들면 나중에 조용히 지워질 수 있다"고 문서에도 적혀 있어요. **"문제가 생기면 새 인덱스만 지우면 되지"라는 계획이 막히는 순간**이에요. [[DB-8부_나_혼자_재현하고_설명하기#29장. 인덱스 하나를 운영에 추가해도 될까?|29장]]의 철회 계획에서 꼭 확인해요.

> [!quote]- SQL과 결과: 넓은 인덱스를 만들고 지워 보기
>
> ```sql
> -- [14-11] MySQL (성능 DB) (오류 예상)
> CREATE TABLE ride_fk LIKE rental;
> ALTER TABLE ride_fk DROP INDEX idx_a, DROP INDEX idx_b;
> ALTER TABLE ride_fk ADD CONSTRAINT ride_fk_station
>     FOREIGN KEY (tenant_id, station_id)
>     REFERENCES station (tenant_id, station_id);
> SELECT DISTINCT index_name FROM information_schema.statistics
> WHERE table_schema = DATABASE() AND table_name = 'ride_fk'
> ORDER BY index_name;
>
> CREATE INDEX idx_wide ON ride_fk
>     (tenant_id, station_id, ride_state, started_utc);
> SELECT DISTINCT index_name FROM information_schema.statistics
> WHERE table_schema = DATABASE() AND table_name = 'ride_fk'
> ORDER BY index_name;
>
> DROP INDEX idx_wide ON ride_fk;
> ```
>
> **실행 결과 14-11** · MySQL 8.4.13에서 직접 실행
>
> | INDEX_NAME |
> |---|
> | PRIMARY |
> | ride_fk_station |
>
> | INDEX_NAME |
> |---|
> | idx_wide |
> | PRIMARY |
>
> ```text
> ERROR 1553 (HY000): Cannot drop index 'idx_wide': needed in a foreign key
>     constraint
> ```

### 14.9 B-트리가 안 맞는 질문에는 다른 인덱스가 있어요

어떤 도구가 있는지 알아 두고 필요할 때 문서를 펴면 돼요.

| 종류 | 어떤 질문에 | MySQL 8.4 (InnoDB) | PostgreSQL 17 |
|---|---|---|---|
| 부분 인덱스 | 일부 줄만 자주 찾을 때 (`OPEN`만) | 없어요 | `CREATE INDEX … WHERE …` |
| 표현식 인덱스 | 계산한 값으로 찾을 때 | `((식))` 괄호 두 겹 | `((식))` |
| 해시 | `=`만 쓰는 긴 값 | 직접 만들 수 없어요 | `USING hash` |
| 전문 검색 | 글 속의 낱말 | `FULLTEXT` (한국어는 `ngram` 파서) | GIN + `tsvector`, `pg_trgm` 확장 |
| 공간 | 근처 찾기, 영역 안에 있는지 | `SPATIAL` (R-트리) | GiST, PostGIS 확장 |

#### 부분 인덱스: 자주 찾는 일부만 담아요

![[DB-14_일부만_담기.svg]]

반납된 대여를 고칠 때는 이 인덱스에 손대지 않아도 돼요. 대신 조회의 `WHERE`에 `ride_state = 'OPEN'`이 있어야 쓸 수 있어요.

**SQL: 타는 중인 대여만 담은 인덱스**

```sql
-- [14-13] PostgreSQL (성능 DB)
CREATE INDEX rental_all_time  ON rental (tenant_id, started_utc);
CREATE INDEX rental_open_time ON rental (tenant_id, started_utc)
WHERE ride_state = 'OPEN';

SELECT indexrelid::regclass AS index_name,
       pg_relation_size(indexrelid) / 8192 AS pages
FROM pg_index
WHERE indexrelid IN
    ('rental_all_time'::regclass, 'rental_open_time'::regclass)
ORDER BY 1;

EXPLAIN (COSTS OFF) SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND ride_state = 'OPEN' AND started_utc < '2026-01-02';
```

> [!quote]- 실행 결과: 크기와, 이 인덱스를 쓴 계획
>
> **실행 결과 14-13** · PostgreSQL 17.12에서 직접 실행
>
> | index_name | pages |
> |---|---:|
> | rental_all_time | 306 |
> | rental_open_time | 41 |
>
> ```text
> Index Scan using rental_open_time on rental
>   Index Cond: (((tenant_id)::text = 'A'::text) AND (started_utc < '2026-01-02 00:00:00'::timestamp without time zone))
> ```

"타는 중인 대여는 자전거마다 하나"처럼 **조건부 유일 제약**을 걸 때도 써요. `CREATE UNIQUE INDEX … WHERE ride_state = 'OPEN'`이면 돼요.

#### 전문 검색: 글을 조각내서 찾아요

`LIKE '%도서관%'`은 앞이 비어 있어 B-트리로 못 찾아요. PostgreSQL의 `pg_trgm`은 글을 세 글자씩, MySQL의 `ngram` 파서는 기본으로 두 글자씩 잘라 색인해요.

![[DB-14_글자_조각.svg]]

두 글자 낱말이 많은 **한국어에서는 `pg_trgm`의 이 한계가 자주 드러나요.** 조각이 안 만들어지면 표 전체를 읽어요.

> [!quote]- SQL과 결과: PostgreSQL에서 '도서관'과 '서관' 찾기
>
> ```sql
> -- [14-14] PostgreSQL (성능 DB)
> CREATE EXTENSION IF NOT EXISTS pg_trgm;
> CREATE TABLE place (id INTEGER PRIMARY KEY, name_ko VARCHAR(40) NOT NULL);
> INSERT INTO place SELECT i, '대여소 ' || i || '번'
> FROM generate_series(1, 20000) AS g(i);
> INSERT INTO place
> VALUES (100001, '가람역 1번 출구'), (100002, '중앙도서관 정문');
> CREATE INDEX place_trgm ON place USING gin (name_ko gin_trgm_ops);
> ANALYZE place;
>
> EXPLAIN (COSTS OFF) SELECT * FROM place WHERE name_ko LIKE '%도서관%';
> EXPLAIN (COSTS OFF) SELECT * FROM place WHERE name_ko LIKE '%서관%';
> ```
>
> **실행 결과 14-14** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Bitmap Heap Scan on place
>   Recheck Cond: ((name_ko)::text ~~ '%도서관%'::text)
>   ->  Bitmap Index Scan on place_trgm
>         Index Cond: ((name_ko)::text ~~ '%도서관%'::text)
> ```
>
> ```text
> Seq Scan on place
>   Filter: ((name_ko)::text ~~ '%서관%'::text)
> ```

> [!quote]- SQL과 결과: MySQL에서 '도서관'과 '서관' 찾기
>
> ```sql
> -- [14-15] MySQL (성능 DB)
> CREATE TABLE place (
>     id      INTEGER PRIMARY KEY,
>     name_ko VARCHAR(40) NOT NULL,
>     FULLTEXT INDEX ft_name (name_ko) WITH PARSER ngram
> );
> INSERT INTO place VALUES
>     (1, '가람역 1번 출구'), (2, '가람역 4번 출구'),
>     (3, '중앙도서관 정문'), (4, '시청 앞'), (5, '공원 북문');
> SELECT id, name_ko FROM place
> WHERE MATCH(name_ko) AGAINST('도서관' IN BOOLEAN MODE);
> SELECT id, name_ko FROM place
> WHERE MATCH(name_ko) AGAINST('서관' IN BOOLEAN MODE);
> ```
>
> **실행 결과 14-15** · MySQL 8.4.13에서 직접 실행
>
> | id | name_ko |
> |---:|---|
> | 3 | 중앙도서관 정문 |
>
> | id | name_ko |
> |---:|---|
> | 3 | 중앙도서관 정문 |

#### 공간 인덱스: 두 방향을 함께 좁혀요

위도와 경도를 각각 B-트리에 넣으면 "동서로 좁은 띠"나 "남북으로 좁은 띠"만 고를 수 있어요. 공간 인덱스는 가까운 점들을 네모 상자로 묶어 둬서 두 방향을 함께 좁혀요. [[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?|02장]]에서 약속한 "내 주변 500m"를 MySQL로 해 봐요.

**SQL: 내 주변 500m 찾기**

```sql
-- (발췌)
SET @here = ST_SRID(POINT(127.0276, 37.4979), 4326);
SELECT id, ROUND(ST_Distance_Sphere(pos, @here)) AS meters
FROM spot
WHERE ST_Within(pos, ST_Buffer(@here, 500))
ORDER BY meters;
```

> [!quote]- SQL과 결과: 세 곳 중 0m와 111m 떨어진 두 곳이 나와요
>
> ```sql
> -- [14-16] MySQL (성능 DB)
> CREATE TABLE spot (
>     id  INTEGER PRIMARY KEY,
>     pos POINT NOT NULL SRID 4326,
>     SPATIAL INDEX sp_pos (pos)
> );
> INSERT INTO spot VALUES
>   (1, ST_SRID(POINT(127.0276, 37.4979), 4326)),
>   (2, ST_SRID(POINT(127.0286, 37.4985), 4326)),
>   (3, ST_SRID(POINT(127.1000, 37.5133), 4326));
>
> SET @here = ST_SRID(POINT(127.0276, 37.4979), 4326);
> SELECT id, ROUND(ST_Distance_Sphere(pos, @here)) AS meters
> FROM spot
> WHERE ST_Within(pos, ST_Buffer(@here, 500))
> ORDER BY meters;
> EXPLAIN SELECT id FROM spot WHERE ST_Within(pos, ST_Buffer(@here, 500));
> ```
>
> **실행 결과 14-16** · MySQL 8.4.13에서 직접 실행
>
> | id | meters |
> |---:|---:|
> | 1 | 0 |
> | 2 | 111 |
>
> | id | select_type | table | partitions | type | possible_keys | key | key_len | ref | rows | filtered | Extra |
> |---:|---|---|---|---|---|---|---|---|---:|---:|---|
> | 1 | SIMPLE | spot | NULL | range | sp_pos | sp_pos | 34 | NULL | 3 | 100.00 | Using where |

`SRID 4326`은 "지구 위의 위도와 경도"라는 좌표계 번호예요. 이 번호를 붙이지 않으면 MySQL은 평평한 좌표로 계산하고, 거리의 단위도 미터가 아니에요. 좌표는 지어낸 값이에요. PostgreSQL은 PostGIS 확장을 설치하면 `geography` 타입과 `ST_DWithin`으로 같은 일을 해요(이 책에서는 PostGIS를 설치하지 않아 **실행하지 않았어요**).

### 14.10 틀려 보기: 열마다 하나씩 만들기

"자주 쓰는 열에 인덱스를 거세요"를 곧이곧대로 따라 대여소, 상태, 시작 시각에 하나씩 만들었어요.

![[DB-14_셋보다_하나.svg]]

한 열짜리 셋 가운데 **시작 시각 하나만** 썼어요. 일주일 치를 찾아 테이블까지 가서 읽은 다음 다른 대여소와 상태를 버렸어요.

> [!quote]- SQL과 결과: 두 방법의 실제 실행 계획
>
> ```sql
> -- [14-17] MySQL (성능 DB) (변동)
> CREATE TABLE ride_single LIKE rental;
> ALTER TABLE ride_single DROP INDEX idx_a, DROP INDEX idx_b;
> INSERT INTO ride_single SELECT * FROM rental;
> CREATE INDEX ix_station ON ride_single (station_id);
> CREATE INDEX ix_state   ON ride_single (ride_state);
> CREATE INDEX ix_started ON ride_single (started_utc);
> ANALYZE TABLE ride_single;
>
> EXPLAIN ANALYZE SELECT SUM(fee_krw) FROM ride_single
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
>
> EXPLAIN ANALYZE SELECT SUM(fee_krw) FROM rental FORCE INDEX (idx_a)
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08';
> ```
>
> **실행 결과 14-17** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: sum(ride_single.fee_krw)  (cost=3500 rows=1) (actual time=26.6..26.6 rows=1 loops=1)
>     -> Filter: ((ride_single.ride_state = 'CLOSED') and (ride_single.station_id = 'S1'))  (cost=3150 rows=3500) (actual time=1.31..26.3 rows=3024 loops=1)
>         -> Index range scan on ride_single using ix_started over ('2026-02-01 00:00:00' <= started_utc <= '2026-02-08 00:00:00' AND 'A' <= tenant_id), with index condition: ((ride_single.tenant_id = 'A') and (ride_single.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (ride_single.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=3150 rows=7000) (actual time=1.3..25.3 rows=5600 loops=1)
> ```
>
> ```text
> -> Aggregate: sum(rental.fee_krw)  (cost=1663 rows=1) (actual time=12.9..12.9 rows=1 loops=1)
>     -> Index range scan on rental using idx_a over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-08 00:00:00'), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=1361 rows=3024) (actual time=1.29..12.6 rows=3024 loops=1)
> ```

여러 인덱스의 결과를 합치는 방법도 있기는 해요. MySQL은 인덱스 병합(index merge), PostgreSQL은 주소 목록끼리 겹치는 것만 남기는 `BitmapAnd`를 써요. 각 조건이 잘 거를 때 쓸모가 있지만, 한 번에 딱 맞는 복합 인덱스보다 할 일이 많아요.

**공정하게 덧붙이면,** 이 데이터에서 최근 20건만 보는 조회라면 시작 시각 인덱스 하나로도 충분히 빨라요. 뒤에서부터 읽다가 20건을 채우면 멈추니까요. 인덱스의 좋고 나쁨은 **조회와 함께** 말해야 해요.

### 14.11 실무로 넓히기

- **조회 목록에서 시작해요.** 테이블을 보고 인덱스를 짐작하지 말고, 실제로 자주 나가는 조회와 느린 조회를 모아 공통 앞부분을 찾아요. 하나의 복합 인덱스가 여러 조회를 떠받치는 게 좋아요.
- **비정규화보다 인덱스 먼저.** [[DB-1부_한_행의_의미와_데이터_모델링#03장. 잘못된 데이터를 처음부터 막을 수 있을까?|03장]]에서 "대여소별 대여 수"를 열로 저장할지 고민했어요. 세는 조회에 맞는 커버링 인덱스로 충분하다면 숫자가 어긋날 위험을 떠안지 않아도 돼요.
- **정렬 방향.** 두 제품 모두 인덱스를 거꾸로 읽을 수 있어서 `ORDER BY a DESC, b DESC`에는 오름차순 인덱스로 충분해요. `a ASC, b DESC`처럼 방향이 섞일 때는 `(a, b DESC)`처럼 방향을 적어 만들어요.
- **JPA에서 만든 인덱스.** `@Index(columnList = "…")`로 적은 순서가 그대로 열 순서예요. 운영에서는 이 표시에 맡기지 않고 이관 스크립트로 만들어요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]).

### 14.12 직접 해 보기

- **가장 적은 수의 인덱스.** 다음 세 조회를 떠받치려면 어떤 인덱스가 필요할까요? 지역은 늘 `=`이에요.
    - 대여소별 최근 대여 20건 (상태 무관)
    - 한 이용자의 최근 대여 20건
    - 한 대여소에서 지금 타는 중인 대여의 수
- **정렬 없이 최근 20건.** `(tenant_id, station_id, ride_state, started_utc, rental_id)`가 있을 때 `WHERE tenant_id = 'A' AND station_id = 'S1' ORDER BY started_utc DESC LIMIT 20`은 정렬 없이 답할 수 있을까요? 예상한 뒤 PostgreSQL에서 확인하세요.

> [!success]- 해설: 가장 적은 수의 인덱스는 두 개
> | 조회 | 인덱스 |
> |---|---|
> | 대여소별 최근 20건 | `(tenant_id, station_id, started_utc, rental_id)` |
> | 이용자의 최근 20건 | `(tenant_id, rider_id, started_utc, rental_id)` |
> | 타는 중인 대여의 수 | 대여소별 인덱스의 뒤에 `ride_state`를 붙여 함께 써요 |
>
> 타는 중인 수를 위해 상태를 **가운데** 끼우면 대여소별 최근 20건의 정렬이 깨져요. 뒤에 붙이면 테이블에 가지 않고 셀 수 있지만, 그 대여소의 모든 대여를 지나가야 해요. 타는 중인 대여가 적다면 PostgreSQL에서는 부분 인덱스가 어울려요. 정답이 하나는 아니에요. 어느 조회를 얼마나 자주 하는지에 따라 달라져요.

> [!success]- 해설: 최근 20건은 정렬 없이 못 해요
> 시각은 상태마다 따로 정렬돼 있어서, `CLOSED` 묶음과 `OPEN` 묶음을 합쳐 다시 세워야 해요. 상태 조건이 빠지면 시각으로 구간을 못 좁히던 것과 같은 이유예요.
>
> ```sql
> -- [14-18] PostgreSQL (성능 DB)
> DROP INDEX rental_all_time;
> DROP INDEX rental_open_time;
> EXPLAIN (COSTS OFF)
> SELECT rental_id FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1'
> ORDER BY started_utc DESC LIMIT 20;
> ```
>
> **실행 결과 14-18** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Limit
>   ->  Sort
>         Sort Key: started_utc DESC
>         ->  Index Only Scan using idx_a on rental
>               Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text))
> ```

**맞았는지 판정하는 법.** 작은 표를 인덱스 순서로 정렬해 놓고, 찾는 줄이 딱 붙어 있는지 눈으로 확인하면 돼요.

### 14.13 복습하고 넘어가기

**핵심 세 문장**

1. 복합 인덱스는 앞 열부터 정렬한 목록이라서, `=` 조건들과 그다음 범위 하나까지만 읽을 구간을 줄여요.
2. 필요한 열이 모두 인덱스에 있으면 테이블을 펴지 않아도 돼요.
3. 인덱스는 읽기를 빠르게 하는 대신 쓰기, 기록량, 저장 공간을 늘려요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "선택도가 좋은 열을 무조건 앞에 둔다" | `=` 조건끼리는 순서가 읽는 양을 바꾸지 않아요. 범위와 정렬의 위치, 다른 조회와의 공유가 더 중요해요 |
| "`EXPLAIN`에 인덱스 이름이 있으면 잘 쓴 것이다" | 구간을 거의 못 줄이고 인덱스 전체를 훑었을 수도 있어요 |
| "인덱스는 언제든 지울 수 있다" | MySQL에서는 외래키가 그 인덱스에 기대고 있으면 지울 수 없어요 |

**면접 질문.** "복합 인덱스의 열 순서를 어떻게 정하나요?" 이어지는 질문: "`(a, b, c)` 인덱스가 있을 때 `WHERE a = 1 AND c = 3`은 인덱스를 쓴다고 말할 수 있나요?" 모범 답변은 [[DB_면접_문제집#면접 14. 복합 인덱스의 열 순서를 어떻게 정하나요?|면접 14]]에 있어요.

**근거.** 구간을 줄이는 규칙은 [PostgreSQL 17 Multicolumn Indexes](https://www.postgresql.org/docs/17/indexes-multicolumn.html)와 [MySQL 8.4 Range Optimization](https://dev.mysql.com/doc/refman/8.4/en/range-optimization.html)(스킵 스캔 조건 포함), 인덱스 안에서 조건을 거르는 방식은 [Index Condition Pushdown](https://dev.mysql.com/doc/refman/8.4/en/index-condition-pushdown-optimization.html), 가시성 지도와 `INCLUDE`는 [Index-Only Scans](https://www.postgresql.org/docs/17/indexes-index-only-scans.html), 페이지가 차는 정도는 [Physical Structure of an InnoDB Index](https://dev.mysql.com/doc/refman/8.4/en/innodb-physical-structure.html), 외래키 인덱스가 조용히 바뀌는 동작은 [FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html), 인덱스 종류는 [MySQL 8.4 CREATE INDEX](https://dev.mysql.com/doc/refman/8.4/en/create-index.html)와 [PostgreSQL 17 Index Types](https://www.postgresql.org/docs/17/indexes-types.html)에서 확인했어요.

**다음 장으로.** 좋은 인덱스를 만들어 줬는데도 데이터베이스가 외면할 때가 있어요. 무엇을 보고 고르는 걸까요? [[#15장. 인덱스가 있는데도 왜 전체를 읽을까?|15장]]에서 옵티마이저의 계산을 따라가요.

---

## 15장. 인덱스가 있는데도 왜 전체를 읽을까?

**인덱스로 찾은 줄은 하나마다 표에 다녀와야 하기 때문이에요. 찾는 줄이 많으면 처음부터 끝까지 읽는 편이 싸고, 데이터베이스는 그 값을 미리 계산해서 골라요.**

![[DB-15_많아지면_전체가_싸요.svg]]

- 고르는 근거는 실제 줄이 아니라 **표본으로 만든 요약**이에요. 요약이 틀리면 계획도 틀려요.
- 두 방법이 뒤집히는 **갈림길은 제품과 데이터마다 달라요.** 외울 숫자는 없어요.
- 계획이 이상하면 **안쪽 줄부터** 어림한 줄 수와 실제를 견줘요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]]의 페이지와 비용, [[#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]의 인덱스 |
| 끝나면 할 수 있는 일 | 옵티마이저가 본 숫자(추정 줄 수, 비용)를 실제와 견줘서, 추정이 처음 틀린 자리를 가리켜요 |
| 새로 나오는 말 | 통계, 카디널리티, 비용 모델, 중첩 루프, 해시 조인, 병합 조인 |

### 15.1 옵티마이저는 세지 않고 어림해요

지도 앱은 모든 길을 달려 보지 않고 도로 길이와 평균 속도로 시간을 어림해요. 옵티마이저도 같아요. 실제로 실행해 보면 정확하겠지만, 그럴 거면 고를 필요가 없으니까요.

![[DB-15_요약에서_계획까지.svg]]

지도 앱과 다른 점은, 옵티마이저는 **출발한 뒤에는 길을 바꾸지 않는다**는 거예요. 실행하다가 "생각보다 줄이 많네"를 알아도 세운 계획을 끝까지 따라가요. 그래서 앞쪽의 어림이 틀리면 뒤가 모두 어긋나요.

### 15.2 통계를 열어 보면 무엇을 아는지 보여요

옵티마이저가 보는 요약을 **통계**(statistics)라고 하고, 조건이나 조인이 돌려줄 줄 수를 어림하는 일을 **카디널리티 추정**(cardinality estimation)이라고 해요.

**SQL: PostgreSQL이 대여표에 대해 아는 것**

```sql
-- [15-01] PostgreSQL (성능 DB) (변동)
SELECT attname, n_distinct,
       LEFT(most_common_vals::text, 24)  AS common_values,
       LEFT(most_common_freqs::text, 36) AS common_freqs,
       ROUND(correlation::numeric, 3)    AS correlation
FROM pg_stats
WHERE tablename = 'rental'
  AND attname IN
      ('tenant_id', 'station_id', 'ride_state', 'rider_id', 'started_utc')
ORDER BY attname;
```

**실행 결과 15-01** · PostgreSQL 17.12에서 직접 실행

| attname | n_distinct | common_values | common_freqs | correlation |
|---|---:|---|---|---:|
| ride_state | 2 | {CLOSED,OPEN} | {0.8993,0.1007} | 0.821 |
| rider_id | 997 | {U561,U926,U252,U26,U288 | {0.0015333333,0.0014666667,0.0014333 | 0.010 |
| started_utc | -0.4998 | NULL | NULL | 1.000 |
| station_id | 2 | {S1,S2} | {0.5995333,0.40046668} | 0.524 |
| tenant_id | 2 | {A,B} | {0.7994,0.2006} | 0.682 |

열마다 이렇게 읽어요.

| 열 | 뜻 | 우리 데이터에서 |
|---|---|---|
| `n_distinct` | 서로 다른 값의 수. 음수면 줄 수에 대한 비율 | `started_utc`가 약 -0.5인 것은 같은 시각에 두 건씩 시작해서예요 |
| `common_values`, `common_freqs` | 자주 나오는 값과 그 비율 | `CLOSED`가 약 0.9예요. **쏠림**(skew)을 아는 게 이 목록 덕분이에요 |
| `correlation` | 값의 순서와 디스크에 놓인 순서가 닮은 정도. 1이면 똑같아요 | `started_utc`는 1, `rider_id`는 거의 0이에요 |

전체를 센 게 아니라 **표본**을 뽑아 만든 값이라 실제와 조금 다르고, 다시 만들면 숫자가 살짝 바뀌어요.

#### MySQL은 인덱스가 없는 열을 기본으로는 몰라요

인덱스에서는 서로 다른 값의 수를 어림해 두지만, 인덱스가 없는 열은 정해진 어림값을 써요.

![[DB-15_모르면_십_퍼센트.svg]]

값의 분포를 모아 둔 **히스토그램**(histogram)을 만들어 주면 고쳐져요. 단, **저절로 갱신되지 않으니** 분포가 크게 바뀌면 다시 만들어야 해요.

> [!quote]- SQL과 결과: 히스토그램을 만들기 전과 뒤의 `filtered`
>
> ```sql
> -- [15-02] MySQL (성능 DB) (변동)
> EXPLAIN SELECT * FROM rental WHERE ride_state = 'CLOSED';
>
> ANALYZE TABLE rental UPDATE HISTOGRAM ON ride_state WITH 8 BUCKETS;
> EXPLAIN SELECT * FROM rental WHERE ride_state = 'CLOSED';
> ANALYZE TABLE rental DROP HISTOGRAM ON ride_state;
> ```
>
> **실행 결과 15-02** · MySQL 8.4.13에서 직접 실행
>
> | id | select_type | table | partitions | type | possible_keys | key | key_len | ref | rows | filtered | Extra |
> |---:|---|---|---|---|---|---|---|---|---:|---:|---|
> | 1 | SIMPLE | rental | NULL | ALL | NULL | NULL | NULL | NULL | 100087 | 10.00 | Using where |
>
> | Table | Op | Msg_type | Msg_text |
> |---|---|---|---|
> | dbperf.rental | histogram | status | Histogram statistics created for column 'ride_state'. |
>
> | id | select_type | table | partitions | type | possible_keys | key | key_len | ref | rows | filtered | Extra |
> |---:|---|---|---|---|---|---|---|---|---:|---:|---|
> | 1 | SIMPLE | rental | NULL | ALL | NULL | NULL | NULL | NULL | 100087 | 90.00 | Using where |
>
> | Table | Op | Msg_type | Msg_text |
> |---|---|---|---|
> | dbperf.rental | histogram | status | Histogram statistics removed for column 'ride_state'. |
>
> `filtered`는 조건을 통과할 것으로 보는 비율(%)이에요.

### 15.3 두 조건을 곱하면 틀릴 때가 있어요

조건이 두 개면 따로 아는 비율을 **곱해요.** 동전 두 개가 모두 앞면일 확률을 1/2 × 1/2로 구하듯, 두 조건이 서로 상관없다고 보는 거예요. 그런데 "타는 중이다"와 "요금이 아직 없다"는 **항상 함께** 일어나요.

![[DB-15_곱하면_틀려요.svg]]

0.1 × 0.1 × 100,000으로 어림해서 열 배 틀렸어요. 시와 도, 상품과 분류, 상태와 완료 시각처럼 **하나를 알면 다른 하나를 알 수 있는 열들**에서 흔해요.

| 제품 | 고치는 방법 |
|---|---|
| PostgreSQL 17 | `CREATE STATISTICS`로 두 열의 조합을 함께 세어 두게 해요. 만들고 나니 거의 맞았어요 |
| MySQL 8.4 | 여러 열을 묶은 통계가 따로 없어요. 두 열을 앞에 둔 복합 인덱스가 있으면 해당 구간을 직접 살짝 들여다보고(index dive) 어림해요 |

**SQL: 두 열을 함께 세어 두기**

```sql
-- [15-03] PostgreSQL (성능 DB) (변동)
EXPLAIN ANALYZE
SELECT * FROM rental WHERE ride_state = 'OPEN' AND fee_krw IS NULL;

CREATE STATISTICS rental_state_fee (mcv) ON ride_state, fee_krw FROM rental;
ANALYZE rental;
EXPLAIN ANALYZE
SELECT * FROM rental WHERE ride_state = 'OPEN' AND fee_krw IS NULL;
```

> [!quote]- 실행 결과: 앞 괄호의 `rows`가 추정, `actual` 괄호의 `rows`가 실제
>
> **실행 결과 15-03** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Seq Scan on rental  (cost=0.00..2175.00 rows=1014 width=35) (actual time=0.008..6.496 rows=10000 loops=1)
>   Filter: ((fee_krw IS NULL) AND ((ride_state)::text = 'OPEN'::text))
>   Rows Removed by Filter: 90000
> Planning Time: 0.093 ms
> Execution Time: 6.857 ms
> ```
>
> ```text
> Seq Scan on rental  (cost=0.00..2175.00 rows=9813 width=35) (actual time=0.008..6.636 rows=10000 loops=1)
>   Filter: ((fee_krw IS NULL) AND ((ride_state)::text = 'OPEN'::text))
>   Rows Removed by Filter: 90000
> Planning Time: 0.116 ms
> Execution Time: 7.019 ms
> ```

### 15.4 줄 수에 단가를 곱하면 비용이 돼요

100,000줄짜리 대여표를 처음부터 끝까지 읽는 비용 `2175.00`을 손으로 맞혀 봐요. 앞의 실행 결과에 나온 그 숫자예요.

![[DB-15_비용은_더하기.svg]]

곱한 단가는 `seq_page_cost`(1), `cpu_tuple_cost`(0.01), `cpu_operator_cost`(0.0025)예요. 비용은 초가 아니라 **"페이지 하나 차례로 읽기 = 1"인 상대 점수**예요. MySQL도 `mysql.server_cost`와 `mysql.engine_cost`에 비슷한 단가를 두고 계산해요.

#### 갈림길은 제품마다 달라요

시작 시각 인덱스를 두고 기간을 늘려 가며 두 제품이 무엇을 고르는지 봤어요.

| 기간 | 실제 줄 수 | MySQL | PostgreSQL |
|---|---:|---|---|
| 하루 | 1,000 | 인덱스 | 인덱스 |
| 일주일 | 7,000 | 인덱스 | (실행 안 함) |
| 한 달 | 31,000 | **전체 읽기** | **인덱스** |
| 두 달 | 59,000 | 전체 읽기 | 전체 읽기 |

한 달 치에서 답이 갈린 데는 이유가 있어요.

- **PostgreSQL**은 시각 순서와 저장 순서가 같다는 것(`correlation` 1)을 알아서, 31,000줄이 300쪽 정도에 모여 있다고 계산했어요.
- **InnoDB**는 보조 인덱스에서 찾은 줄마다 기본키 나무를 다시 내려가야 해요([[#13.6 줄이 놓이는 자리는 두 제품이 달라요|13.6절]]).

"20%를 넘으면 인덱스를 안 쓴다" 같은 고정된 숫자를 외우면 안 되는 까닭이에요.

**SQL: 두 달 치를 찾을 때의 계획**

```sql
-- (발췌)
CREATE INDEX rental_started ON rental (started_utc);
EXPLAIN SELECT SUM(fee_krw) FROM rental
WHERE started_utc < '2026-03-01 00:00:00';
```

> [!quote]- SQL과 결과: 하루, 일주일, 한 달, 두 달 (MySQL)
>
> ```sql
> -- [15-04] MySQL (성능 DB) (변동)
> CREATE INDEX rental_started ON rental (started_utc);
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-01-02 00:00:00';
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-01-08 00:00:00';
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-02-01 00:00:00';
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-03-01 00:00:00';
> ```
>
> **실행 결과 15-04** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=type,key,rows,filtered,Extra-->
>
> | type | key | rows | filtered | Extra |
> |---|---|---:|---:|---|
> | range | rental_started | 1000 | 100.00 | Using index condition |
>
> | type | key | rows | filtered | Extra |
> |---|---|---:|---:|---|
> | range | rental_started | 7000 | 100.00 | Using index condition |
>
> | type | key | rows | filtered | Extra |
> |---|---|---:|---:|---|
> | ALL | NULL | 100087 | 50.00 | Using where |
>
> | type | key | rows | filtered | Extra |
> |---|---|---:|---:|---|
> | ALL | NULL | 100087 | 50.00 | Using where |
>
> `type`이 `range`면 인덱스로 구간을 읽고, `ALL`이면 전체를 읽어요. 두 달 치의 추정이 전체의 50% 근처에서 멈춘 것은 넓은 구간을 다 세지 않고 어림하기 때문이에요.

> [!quote]- SQL과 결과: 하루, 한 달, 두 달 (PostgreSQL)
>
> ```sql
> -- [15-05] PostgreSQL (성능 DB) (변동)
> CREATE INDEX rental_started ON rental (started_utc);
> CREATE INDEX rental_rider   ON rental (rider_id);
> VACUUM (ANALYZE) rental;
>
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-01-02 00:00:00';
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-02-01 00:00:00';
> EXPLAIN SELECT SUM(fee_krw) FROM rental
> WHERE started_utc < '2026-03-01 00:00:00';
> ```
>
> **실행 결과 15-05** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate  (cost=45.05..45.06 rows=1 width=8)
>   ->  Index Scan using rental_started on rental  (cost=0.29..42.58 rows=988 width=4)
>         Index Cond: (started_utc < '2026-01-02 00:00:00'::timestamp without time zone)
> ```
>
> ```text
> Aggregate  (cost=1240.57..1240.58 rows=1 width=8)
>   ->  Index Scan using rental_started on rental  (cost=0.29..1161.91 rows=31464 width=4)
>         Index Cond: (started_utc < '2026-02-01 00:00:00'::timestamp without time zone)
> ```
>
> ```text
> Aggregate  (cost=2322.45..2322.46 rows=1 width=8)
>   ->  Seq Scan on rental  (cost=0.00..2175.00 rows=58981 width=4)
>         Filter: (started_utc < '2026-03-01 00:00:00'::timestamp without time zone)
> ```

### 15.5 두 표를 잇는 방법은 세 가지예요

![[DB-15_세_가지_조인.svg]]

- **중첩 루프**(nested loop)는 반복문 두 개를 겹친 모양이에요. 한쪽의 줄마다 다른 쪽을 찾아가요.
- **해시 조인**(hash join)은 작은 쪽을 다 읽어 서랍장(해시표)을 만들고, 큰 쪽을 한 번 훑으며 서랍을 열어 봐요. 서랍장을 놓을 메모리가 필요해요.
- **병합 조인**(merge join)은 양쪽을 조인 열로 정렬해 놓고 지퍼를 올리듯 나란히 내려가요.

| | 중첩 루프 | 해시 조인 | 병합 조인 |
|---|---|---|---|
| 일의 크기 | 바깥 줄 수 × 한 번 찾는 비용 | 양쪽을 한 번씩 읽기 | 정렬 비용 + 양쪽을 한 번씩 |
| 첫 줄이 나오는 때 | 바로 | 해시표를 다 만든 뒤 | 정렬이 끝난 뒤 |
| 잘 맞는 때 | 소수의 줄, 인덱스 있음 | 다수의 줄, `=` 조건 | 이미 정렬된 큰 표 |
| MySQL 8.4 | 있어요 | 있어요 | 없어요 |
| PostgreSQL 17 | 있어요 | 있어요 | 있어요 |

**SQL: PostgreSQL에게 세 방법을 차례로 시키기**

```sql
-- (발췌)
EXPLAIN ANALYZE SELECT COUNT(*)        -- 처음 고른 것: 해시 조인
FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;
SET enable_hashjoin = off;             -- 막고 다시: 병합 조인
SET enable_mergejoin = off;            -- 또 막고 다시: 중첩 루프
```

> [!quote]- SQL과 결과: 이용자 997명과 대여 100,000건을 잇는 세 계획
>
> ```sql
> -- [15-06] PostgreSQL (성능 DB) (변동)
> CREATE TABLE rider (
>     rider_id VARCHAR(24) PRIMARY KEY,
>     grade    VARCHAR(10) NOT NULL
> );
> INSERT INTO rider
> SELECT DISTINCT rider_id,
>        CASE WHEN CAST(SUBSTR(rider_id, 2) AS INTEGER) % 50 = 0
>             THEN 'GOLD' ELSE 'BASIC' END
> FROM rental;
> VACUUM (ANALYZE) rider;
> SET max_parallel_workers_per_gather = 0;
>
> EXPLAIN ANALYZE SELECT COUNT(*)
> FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;
>
> SET enable_hashjoin = off;
> EXPLAIN ANALYZE SELECT COUNT(*)
> FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;
>
> SET enable_mergejoin = off;
> EXPLAIN ANALYZE SELECT COUNT(*)
> FROM rental AS r JOIN rider AS d ON d.rider_id = r.rider_id;
>
> RESET enable_hashjoin;
> RESET enable_mergejoin;
> ```
>
> **실행 결과 15-06** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate  (cost=2390.34..2390.35 rows=1 width=8) (actual time=26.237..26.240 rows=1 loops=1)
>   ->  Hash Join  (cost=28.73..2140.34 rows=100000 width=0) (actual time=0.166..21.566 rows=100000 loops=1)
>         Hash Cond: ((r.rider_id)::text = (d.rider_id)::text)
>         ->  Index Only Scan using rental_rider on rental r  (cost=0.29..1848.29 rows=100000 width=4) (actual time=0.003..7.154 rows=100000 loops=1)
>               Heap Fetches: 0
>         ->  Hash  (cost=15.97..15.97 rows=997 width=4) (actual time=0.158..0.159 rows=997 loops=1)
>               Buckets: 1024  Batches: 1  Memory Usage: 44kB
>               ->  Seq Scan on rider d  (cost=0.00..15.97 rows=997 width=4) (actual time=0.004..0.069 rows=997 loops=1)
> Planning Time: 0.221 ms
> Execution Time: 26.263 ms
> ```
>
> ```text
> Aggregate  (cost=3394.01..3394.03 rows=1 width=8) (actual time=26.036..26.037 rows=1 loops=1)
>   ->  Merge Join  (cost=0.57..3144.01 rows=100000 width=0) (actual time=0.013..19.272 rows=100000 loops=1)
>         Merge Cond: ((r.rider_id)::text = (d.rider_id)::text)
>         ->  Index Only Scan using rental_rider on rental r  (cost=0.29..1848.29 rows=100000 width=4) (actual time=0.004..7.562 rows=100000 loops=1)
>               Heap Fetches: 0
>         ->  Index Only Scan using rider_pkey on rider d  (cost=0.28..43.23 rows=997 width=4) (actual time=0.006..0.114 rows=997 loops=1)
>               Heap Fetches: 0
> Planning Time: 0.171 ms
> Execution Time: 26.060 ms
> ```
>
> ```text
> Aggregate  (cost=3647.34..3647.35 rows=1 width=8) (actual time=20.811..20.812 rows=1 loops=1)
>   ->  Nested Loop  (cost=0.29..3397.34 rows=100000 width=0) (actual time=0.020..16.130 rows=100000 loops=1)
>         ->  Seq Scan on rider d  (cost=0.00..15.97 rows=997 width=4) (actual time=0.007..0.072 rows=997 loops=1)
>         ->  Index Only Scan using rental_rider on rental r  (cost=0.29..2.39 rows=100 width=4) (actual time=0.002..0.008 rows=100 loops=997)
>               Index Cond: (rider_id = (d.rider_id)::text)
>               Heap Fetches: 0
> Planning Time: 0.111 ms
> Execution Time: 20.834 ms
> ```

중첩 루프의 결과에 나오는 `loops=997`은 안쪽을 997번 실행했다는 뜻이에요. 그 줄의 `actual time`과 `rows`는 **한 번 실행한 평균**이라서 총량은 곱해야 나와요. [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]에서 다시 연습해요.

### 15.6 많이 걸러 주는 표를 먼저 읽어요

"GOLD 등급 이용자의 요금 합계"를 두 순서로 실행했어요.

![[DB-15_먼저_거르기.svg]]

옵티마이저가 대개 알아서 해요. 두 번째 순서는 힌트로 일부러 시킨 거예요.

> [!quote]- SQL과 결과: 이용자 먼저, 대여 먼저 (MySQL)
>
> ```sql
> -- [15-07] MySQL (성능 DB) (변동)
> CREATE TABLE rider (
>     rider_id VARCHAR(24) PRIMARY KEY,
>     grade    VARCHAR(10) NOT NULL
> );
> INSERT INTO rider
> SELECT DISTINCT rider_id,
>        IF(CAST(SUBSTR(rider_id, 2) AS UNSIGNED) % 50 = 0, 'GOLD', 'BASIC')
> FROM rental;
> CREATE INDEX rental_rider ON rental (rider_id);
> ANALYZE TABLE rider, rental;
>
> EXPLAIN ANALYZE
> SELECT SUM(r.fee_krw)
> FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
> WHERE d.grade = 'GOLD';
>
> EXPLAIN ANALYZE
> SELECT /*+ JOIN_ORDER(r, d) */ SUM(r.fee_krw)
> FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
> WHERE d.grade = 'GOLD';
> ```
>
> **실행 결과 15-07** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: sum(r.fee_krw)  (cost=4556 rows=1) (actual time=8.07..8.07 rows=1 loops=1)
>     -> Nested loop inner join  (cost=3566 rows=9901) (actual time=0.277..7.91 rows=2006 loops=1)
>         -> Filter: (d.grade = 'GOLD')  (cost=101 rows=99.7) (actual time=0.0206..0.279 rows=20 loops=1)
>             -> Table scan on d  (cost=101 rows=997) (actual time=0.0189..0.208 rows=997 loops=1)
>         -> Index lookup on r using rental_rider (rider_id=d.rider_id)  (cost=24.9 rows=99.3) (actual time=0.122..0.373 rows=100 loops=20)
> ```
>
> ```text
> -> Aggregate: sum(r.fee_krw)  (cost=46152 rows=1) (actual time=204..204 rows=1 loops=1)
>     -> Nested loop inner join  (cost=45151 rows=10010) (actual time=0.081..203 rows=2006 loops=1)
>         -> Table scan on r  (cost=10115 rows=100104) (actual time=0.0715..21.2 rows=100000 loops=1)
>         -> Filter: (d.grade = 'GOLD')  (cost=0.25 rows=0.1) (actual time=0.0017..0.00171 rows=0.0201 loops=100000)
>             -> Single-row index lookup on d using PRIMARY (rider_id=r.rider_id)  (cost=0.25 rows=1) (actual time=0.00147..0.00151 rows=1 loops=100000)
> ```

**표가 많아지면 순서를 다 따져 보지 못해요.** 표가 열 개면 순서가 10 × 9 × … × 1, 곧 3,628,800가지예요. PostgreSQL은 `geqo_threshold`(기본 12개)부터 유전 알고리즘으로 바꾸고, MySQL은 유망하지 않은 순서를 건너뛰어요(`optimizer_prune_level`).

### 15.7 정렬이 메모리를 넘치면 디스크를 써요

정렬과 해시표는 메모리에서 해요. 허락된 크기를 넘으면 임시 파일을 써요.

![[DB-15_메모리를_넘치면.svg]]

| | 넘쳤다는 표시 | 허락된 크기 |
|---|---|---|
| PostgreSQL | 계획의 `external merge  Disk`와 `temp read/written` | `work_mem` (기본 4MB) |
| MySQL | 조각을 합친 횟수 `Sort_merge_passes` | `sort_buffer_size` |

임시 파일이 사라져도 **시간이 언제나 크게 줄지는 않아요.** 접어 둔 두 실행 시간을 비교해 보세요.

> [!quote]- SQL과 결과: 4MB와 64MB에서 100,000줄 정렬 (PostgreSQL)
>
> ```sql
> -- [15-08] PostgreSQL (성능 DB) (변동)
> SHOW work_mem;
> EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
> SELECT rental_id, fee_krw FROM rental ORDER BY fee_krw, station_id, rental_id;
>
> SET work_mem = '64MB';
> EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
> SELECT rental_id, fee_krw FROM rental ORDER BY fee_krw, station_id, rental_id;
> RESET work_mem;
> ```
>
> **실행 결과 15-08** · PostgreSQL 17.12에서 직접 실행
>
> | work_mem |
> |---|
> | 4MB |
>
> ```text
> Sort (actual time=265.039..283.157 rows=100000 loops=1)
>   Sort Key: fee_krw, station_id, rental_id
>   Sort Method: external merge  Disk: 2416kB
>   Buffers: shared hit=925, temp read=302 written=303
>   ->  Seq Scan on rental (actual time=0.006..9.680 rows=100000 loops=1)
>         Buffers: shared hit=925
> Planning:
>   Buffers: shared hit=6
> Planning Time: 0.073 ms
> Execution Time: 289.596 ms
> ```
>
> ```text
> Sort (actual time=363.878..371.084 rows=100000 loops=1)
>   Sort Key: fee_krw, station_id, rental_id
>   Sort Method: quicksort  Memory: 6198kB
>   Buffers: shared hit=925
>   ->  Seq Scan on rental (actual time=0.013..9.511 rows=100000 loops=1)
>         Buffers: shared hit=925
> Planning Time: 0.080 ms
> Execution Time: 380.949 ms
> ```

> [!quote]- SQL과 결과: 정렬 버퍼를 늘리면 합치는 횟수가 0 (MySQL)
>
> ```sql
> -- [15-09] MySQL (성능 DB)
> FLUSH STATUS;
> SELECT rental_id FROM rental
> ORDER BY fee_krw, station_id, rental_id LIMIT 50000, 1;
> SHOW SESSION STATUS LIKE 'Sort_merge_passes';
>
> SET SESSION sort_buffer_size = 33554432;
> FLUSH STATUS;
> SELECT rental_id FROM rental
> ORDER BY fee_krw, station_id, rental_id LIMIT 50000, 1;
> SHOW SESSION STATUS LIKE 'Sort_merge_passes';
> SET SESSION sort_buffer_size = DEFAULT;
> ```
>
> **실행 결과 15-09** · MySQL 8.4.13에서 직접 실행
>
> | rental_id |
> |---|
> | R074045 |
>
> | Variable_name | Value |
> |---|---|
> | Sort_merge_passes | 5 |
>
> | rental_id |
> |---|
> | R074045 |
>
> | Variable_name | Value |
> |---|---|
> | Sort_merge_passes | 0 |

> [!warning] 서버 전체 설정을 크게 올리지 마세요
> `work_mem`은 연결 하나가 아니라 **정렬이나 해시 하나마다** 쓸 수 있는 크기예요. 연결 100개가 정렬 두 개씩 하면 200배가 필요해요. 무거운 보고서를 돌리는 세션에서만 올리고, 정렬 자체를 없애는 인덱스를 먼저 생각해요.

### 15.8 틀려 보기: 낡은 통계가 고른 계획

통계는 어느 순간의 사진이에요. 통계를 만든 **뒤에** 대기 중인 일감 5,000개가 몰려왔어요. 자동 갱신은 일부러 꺼 뒀어요.

![[DB-15_낡은_통계.svg]]

한 줄뿐이라면 이용자 한 명의 대여만 찾으면 되니 단순한 되풀이가 합리적이에요. 통계를 새로 만들자 계획에 `Memoize`가 끼었어요. 같은 이용자를 다시 찾으면 **기억해 둔 답을 쓰는** 단계예요. SQL도 인덱스도 그대로예요.

**계획을 읽는 요령.** 맨 안쪽부터 추정과 실제를 견줘요. `job`을 읽는 줄에서 이미 `rows=1`과 `rows=5000`으로 갈라져요. 처음 갈라진 자리가 고칠 곳이에요.

> [!quote]- SQL과 결과: 통계가 낡았을 때와 새로 만든 뒤
>
> ```sql
> -- [15-10] PostgreSQL (성능 DB) (변동)
> CREATE TABLE job (
>     job_id   INTEGER,
>     state    VARCHAR(10) NOT NULL,
>     rider_id VARCHAR(24) NOT NULL
> ) WITH (autovacuum_enabled = false);
> INSERT INTO job SELECT i, 'DONE', 'U' || (i % 997)
> FROM generate_series(1, 20000) AS g(i);
> CREATE INDEX job_state ON job (state);
> ANALYZE job;
>
> -- 통계를 만든 뒤에 대기 중인 일감 5,000개가 몰려왔어요
> INSERT INTO job SELECT i, 'WAIT', 'U' || (i % 997)
> FROM generate_series(20001, 25000) AS g(i);
>
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT SUM(r.fee_krw)
> FROM job AS j JOIN rental AS r ON r.rider_id = j.rider_id
> WHERE j.state = 'WAIT';
>
> ANALYZE job;
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT SUM(r.fee_krw)
> FROM job AS j JOIN rental AS r ON r.rider_id = j.rider_id
> WHERE j.state = 'WAIT';
> ```
>
> **실행 결과 15-10** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate  (cost=300.54..300.55 rows=1 width=8) (actual time=362.898..362.900 rows=1 loops=1)
>   Buffers: shared hit=511548
>   ->  Nested Loop  (cost=5.36..300.29 rows=100 width=4) (actual time=0.040..334.599 rows=501515 loops=1)
>         Buffers: shared hit=511548
>         ->  Index Scan using job_state on job j  (cost=0.29..4.30 rows=1 width=4) (actual time=0.011..1.244 rows=5000 loops=1)
>               Index Cond: ((state)::text = 'WAIT'::text)
>               Buffers: shared hit=33
>         ->  Bitmap Heap Scan on rental r  (cost=5.07..294.98 rows=100 width=8) (actual time=0.009..0.054 rows=100 loops=5000)
>               Recheck Cond: ((rider_id)::text = (j.rider_id)::text)
>               Heap Blocks: exact=501515
>               Buffers: shared hit=511515
>               ->  Bitmap Index Scan on rental_rider  (cost=0.00..5.04 rows=100 width=0) (actual time=0.004..0.004 rows=100 loops=5000)
>                     Index Cond: ((rider_id)::text = (j.rider_id)::text)
>                     Buffers: shared hit=10000
> Planning:
>   Buffers: shared hit=13
> Planning Time: 0.257 ms
> Execution Time: 362.983 ms
> ```
>
> ```text
> Aggregate  (cost=10538.78..10538.79 rows=1 width=8) (actual time=156.178..156.179 rows=1 loops=1)
>   Buffers: shared hit=102027
>   ->  Nested Loop  (cost=0.59..9285.46 rows=501328 width=4) (actual time=0.025..128.894 rows=501515 loops=1)
>         Buffers: shared hit=102027
>         ->  Index Scan using job_state on job j  (cost=0.29..138.79 rows=5000 width=4) (actual time=0.010..0.774 rows=5000 loops=1)
>               Index Cond: ((state)::text = 'WAIT'::text)
>               Buffers: shared hit=33
>         ->  Memoize  (cost=0.30..2.86 rows=100 width=8) (actual time=0.001..0.016 rows=100 loops=5000)
>               Cache Key: j.rider_id
>               Cache Mode: logical
>               Hits: 4003  Misses: 997  Evictions: 0  Overflows: 0  Memory Usage: 4022kB
>               Buffers: shared hit=101994
>               ->  Index Scan using rental_rider on rental r  (cost=0.29..2.85 rows=100 width=8) (actual time=0.003..0.044 rows=100 loops=997)
>                     Index Cond: ((rider_id)::text = (j.rider_id)::text)
>                     Buffers: shared hit=101994
> Planning:
>   Buffers: shared hit=22
> Planning Time: 0.258 ms
> Execution Time: 156.339 ms
> ```

#### 자동 갱신은 조금 늦게 와요

MySQL은 줄의 10%가 넘게 바뀌면, PostgreSQL은 기본으로 10%와 50줄이 넘게 바뀌면 뒤에서 통계를 다시 만들어요. 그 틈에 걸리는 경우가 둘 있어요.

- 대량으로 넣은 **직후에** 도는 조회. 적재 뒤에는 `ANALYZE`를 직접 실행해요.
- 값이 몇 시간마다 완전히 뒤집히는 일감 표

### 15.9 계산이 맞아도 현실과 다를 수 있어요

옵티마이저의 단가는 평균적인 컴퓨터를 가정한 숫자예요. 이 책의 컴퓨터에서는 두 번 어긋났어요.

#### MySQL: 비싸다던 해시 조인이 빨랐어요

모든 이용자의 모든 대여를 잇는 조회예요.

![[DB-15_비용과_시간.svg]]

이 결과로 "MySQL에서는 해시 조인이 낫다"고 말할 수는 없어요. 데이터가 모두 메모리에 있는 작은 실험이에요. 말할 수 있는 것은 **비용은 어림이고, 시간은 재 봐야 안다**는 것이에요.

> [!quote]- SQL과 결과: 고른 계획과, 인덱스를 막고 시킨 해시 조인
>
> ```sql
> -- [15-12] MySQL (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT SUM(r.fee_krw) FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id;
>
> EXPLAIN ANALYZE
> SELECT /*+ NO_INDEX(r) NO_INDEX(d) */ SUM(r.fee_krw)
> FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id;
> ```
>
> **실행 결과 15-12** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: sum(r.fee_krw)  (cost=44656 rows=1) (actual time=240..240 rows=1 loops=1)
>     -> Nested loop inner join  (cost=34755 rows=99012) (actual time=0.0836..233 rows=100000 loops=1)
>         -> Covering index scan on d using PRIMARY  (cost=101 rows=997) (actual time=0.0198..0.317 rows=997 loops=1)
>         -> Index lookup on r using rental_rider (rider_id=d.rider_id)  (cost=24.8 rows=99.3) (actual time=0.035..0.226 rows=100 loops=997)
> ```
>
> ```text
> -> Aggregate: sum(r.fee_krw)  (cost=9.99e+6 rows=1) (actual time=36.5..36.5 rows=1 loops=1)
>     -> Inner hash join (r.rider_id = d.rider_id)  (cost=9.98e+6 rows=99012) (actual time=0.347..29.9 rows=100000 loops=1)
>         -> Table scan on r  (cost=0.153 rows=100104) (actual time=0.048..14 rows=100000 loops=1)
>         -> Hash
>             -> Table scan on d  (cost=101 rows=997) (actual time=0.0199..0.133 rows=997 loops=1)
> ```

#### PostgreSQL: 골라 읽는 값을 낮추니 계획이 바뀌었어요

기본 설정은 골라 읽는 페이지를 차례로 읽는 것보다 네 배 비싸게 쳐요. 그래서 GOLD 20명의 대여를 찾는 데도 대여를 전부 읽었어요. 모든 페이지가 이미 메모리에 있는 이 실습에서는 맞지 않는 값이에요. `random_page_cost`를 1.1로 낮추자 중첩 루프를 골랐고 실제로 몇 배 빨랐어요.

PostgreSQL 문서도 데이터가 대부분 캐시에 있거나 무작위 읽기가 싼 저장 장치라면 이 값을 낮추라고 안내해요.

> [!quote]- SQL과 결과: 단가 4와 1.1에서의 두 계획
>
> ```sql
> -- [15-11] PostgreSQL (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT SUM(r.fee_krw)
> FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
> WHERE d.grade = 'GOLD';
>
> SET random_page_cost = 1.1;
> EXPLAIN ANALYZE
> SELECT SUM(r.fee_krw)
> FROM rider AS d JOIN rental AS r ON r.rider_id = d.rider_id
> WHERE d.grade = 'GOLD';
> RESET random_page_cost;
> ```
>
> **실행 결과 15-11** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate  (cost=2212.34..2212.35 rows=1 width=8) (actual time=16.464..16.467 rows=1 loops=1)
>   ->  Hash Join  (cost=18.71..2207.33 rows=2006 width=4) (actual time=0.085..16.341 rows=2006 loops=1)
>         Hash Cond: ((r.rider_id)::text = (d.rider_id)::text)
>         ->  Seq Scan on rental r  (cost=0.00..1925.00 rows=100000 width=8) (actual time=0.008..6.178 rows=100000 loops=1)
>         ->  Hash  (cost=18.46..18.46 rows=20 width=4) (actual time=0.072..0.073 rows=20 loops=1)
>               Buckets: 1024  Batches: 1  Memory Usage: 9kB
>               ->  Seq Scan on rider d  (cost=0.00..18.46 rows=20 width=4) (actual time=0.007..0.066 rows=20 loops=1)
>                     Filter: ((grade)::text = 'GOLD'::text)
>                     Rows Removed by Filter: 977
> Planning Time: 0.235 ms
> Execution Time: 16.500 ms
> ```
>
> ```text
> Aggregate  (cost=1121.50..1121.51 rows=1 width=8) (actual time=1.566..1.567 rows=1 loops=1)
>   ->  Nested Loop  (cost=0.29..1116.48 rows=2006 width=4) (actual time=0.023..1.475 rows=2006 loops=1)
>         ->  Seq Scan on rider d  (cost=0.00..18.46 rows=20 width=4) (actual time=0.011..0.061 rows=20 loops=1)
>               Filter: ((grade)::text = 'GOLD'::text)
>               Rows Removed by Filter: 977
>         ->  Index Scan using rental_rider on rental r  (cost=0.29..53.90 rows=100 width=8) (actual time=0.004..0.060 rows=100 loops=20)
>               Index Cond: ((rider_id)::text = (d.rider_id)::text)
> Planning Time: 0.202 ms
> Execution Time: 1.594 ms
> ```

**그럼 힌트로 고정하면 될까요?** 오늘은 맞아도 데이터가 열 배가 된 날에는 틀릴 수 있어요. 통계, 인덱스, SQL 고치기를 먼저 하고, 힌트는 이유와 되돌릴 조건을 적어 두고 써요.

### 15.10 실무로 넓히기

- **"어제까지 빨랐는데 갑자기 느려졌어요."** 코드가 그대로라면 계획이 바뀐 것인지 확인해요. 통계 갱신, 데이터 증가, 파라미터 값의 변화가 흔한 원인이에요. 평소의 계획을 저장해 두면 비교할 수 있어요.
- **쏠린 값과 파라미터.** 대형 고객 한 곳이 전체의 80%라면, 그 고객의 조회와 나머지 고객의 조회는 좋은 계획이 달라요. 성능 시험을 할 때 **가장 큰 값과 보통 값** 둘 다로 재요.
- **`LIMIT`이 추정을 흔들 때.** "조건에 맞는 줄이 골고루 있을 테니 정렬 순서로 읽다 보면 20개는 금방 나온다"고 계산했는데, 맞는 줄이 전부 뒤쪽에 있으면 거의 전부를 읽어요. 최근 데이터만 조건에 안 맞는 경우에 나타나요.
- **개발 DB에서 본 계획은 참고만.** 10줄짜리 개발 DB에서는 무엇이든 전체 읽기가 싸요. 운영과 비슷한 크기와 분포에서 확인해요.

### 15.11 직접 해 보기

- **통계로 줄 수 맞히기.** PostgreSQL에서 `WHERE tenant_id = 'B' AND station_id = 'S2' AND ride_state = 'OPEN'`의 줄 수를 통계로 먼저 계산하고, `EXPLAIN ANALYZE`의 추정, 실제와 비교하세요. 이번에는 곱셈이 맞을까요?
- **통계가 낡아도 견디는 SQL.** 대기 중인 일감과 대여를 잇던 조회를 고쳐 보세요. 힌트: 같은 이용자를 여러 번 찾아가는 까닭은 일감이 이용자마다 여러 개이기 때문이에요.

> [!success]- 해설: 이번에는 곱셈이 거의 맞아요
> B는 0.2, S2는 0.4, OPEN은 0.1이니 0.2 × 0.4 × 0.1 × 100,000 = 800건이에요.
>
> ```sql
> -- [15-13] PostgreSQL (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT rental_id FROM rental
> WHERE tenant_id = 'B' AND station_id = 'S2' AND ride_state = 'OPEN';
> ```
>
> **실행 결과 15-13** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Bitmap Heap Scan on rental  (cost=467.62..1744.94 rows=808 width=8) (actual time=0.951..3.945 rows=800 loops=1)
>   Recheck Cond: ((tenant_id)::text = 'B'::text)
>   Filter: (((station_id)::text = 'S2'::text) AND ((ride_state)::text = 'OPEN'::text))
>   Rows Removed by Filter: 19200
>   Heap Blocks: exact=275
>   ->  Bitmap Index Scan on rental_pkey  (cost=0.00..467.42 rows=20133 width=0) (actual time=0.841..0.841 rows=20000 loops=1)
>         Index Cond: ((tenant_id)::text = 'B'::text)
> Planning Time: 0.092 ms
> Execution Time: 4.000 ms
> ```
>
> 이 데이터는 지역, 대여소, 상태를 번호의 서로 다른 자릿수로 정해서 세 열이 서로 상관없어요. `OPEN`과 요금 없음은 항상 함께 움직여서 틀렸고요. 곱셈이 맞는지는 SQL의 모양이 아니라 **데이터의 성질**이 정해요.

> [!success]- 해설: 이용자별로 먼저 묶고 나서 이어요
> 일감을 이용자별로 묶어 개수를 구하면 이용자마다 한 번만 찾아가요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]의 "먼저 묶고 나서 잇기"). 통계가 전혀 모르는 상태 `HOLD`를 새로 넣어 추정을 일부러 틀리게 했어요.
>
> ```sql
> -- [15-14] PostgreSQL (성능 DB) (변동)
> INSERT INTO job SELECT i, 'HOLD', 'U' || (i % 997)
> FROM generate_series(25001, 30000) AS g(i);
>
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT SUM(r.fee_krw * j.job_count)
> FROM (SELECT rider_id, COUNT(*) AS job_count
>       FROM job WHERE state = 'HOLD' GROUP BY rider_id) AS j
> JOIN rental AS r ON r.rider_id = j.rider_id;
> ```
>
> **실행 결과 15-14** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Aggregate  (cost=300.83..300.84 rows=1 width=32) (actual time=98.445..98.448 rows=1 loops=1)
>   Buffers: shared hit=102027
>   ->  Nested Loop  (cost=9.38..300.33 rows=100 width=12) (actual time=5.101..90.686 rows=100000 loops=1)
>         Buffers: shared hit=102027
>         ->  GroupAggregate  (cost=4.31..4.33 rows=1 width=12) (actual time=5.069..6.720 rows=997 loops=1)
>               Group Key: job.rider_id
>               Buffers: shared hit=33
>               ->  Sort  (cost=4.31..4.32 rows=1 width=4) (actual time=5.062..5.553 rows=5000 loops=1)
>                     Sort Key: job.rider_id
>                     Sort Method: quicksort  Memory: 232kB
>                     Buffers: shared hit=33
>                     ->  Index Scan using job_state on job  (cost=0.29..4.30 rows=1 width=4) (actual time=0.015..1.276 rows=5000 loops=1)
>                           Index Cond: ((state)::text = 'HOLD'::text)
>                           Buffers: shared hit=33
>         ->  Bitmap Heap Scan on rental r  (cost=5.07..294.98 rows=100 width=8) (actual time=0.011..0.068 rows=100 loops=997)
>               Recheck Cond: ((rider_id)::text = (job.rider_id)::text)
>               Heap Blocks: exact=100000
>               Buffers: shared hit=101994
>               ->  Bitmap Index Scan on rental_rider  (cost=0.00..5.04 rows=100 width=0) (actual time=0.005..0.005 rows=100 loops=997)
>                     Index Cond: ((rider_id)::text = (job.rider_id)::text)
>                     Buffers: shared hit=1994
> Planning:
>   Buffers: shared hit=9
> Planning Time: 0.182 ms
> Execution Time: 98.490 ms
> ```
>
> 추정은 여전히 1줄로 틀렸지만 찾아가는 횟수가 5,000번이 아니라 997번이에요. 요금에 일감 수를 곱해서 답도 같아요. 추정이 틀려도 **할 일의 상한이 작은 SQL**은 크게 망하지 않아요.

**맞았는지 판정하는 법.** 계획의 가장 안쪽 줄부터 추정과 실제의 비율을 적어 보고, 열 배 이상 벌어진 첫 줄을 가리킬 수 있으면 돼요.

더 풀어 보기: [[DB_연습문제#문제 29. 한 달 통계가 느려요|문제 29]]

### 15.12 복습하고 넘어가기

**핵심 세 문장**

1. 옵티마이저는 표본 통계로 줄 수를 어림하고, 줄 수에 단가를 곱해 가장 싼 계획을 골라요.
2. 많은 줄이 필요하면 인덱스보다 전체 읽기가 싸고, 그 갈림길은 데이터가 놓인 모양과 제품에 따라 달라요.
3. 계획이 이상하면 안쪽부터 추정과 실제를 견줘, 처음 크게 갈라진 자리를 찾아요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "전체 읽기(Full Scan)는 무조건 나쁘다" | 표가 작거나 대부분의 줄이 필요하면 가장 좋은 방법이에요 |
| "비용이 작은 계획이 항상 빠르다" | 비용은 어림이에요. 단가가 실제 장비와 다르면 뒤집혀요 |
| "통계는 자동이니 신경 쓸 필요가 없다" | 대량으로 넣은 직후와, 함께 움직이는 두 열에서는 틀려요 |

**면접 질문.** "인덱스가 있는데 옵티마이저가 쓰지 않는 이유를 말해 보세요." 이어지는 질문: "그게 옳은 선택인지 잘못된 선택인지 어떤 증거로 판단하나요?" 모범 답변은 [[DB_면접_문제집#면접 15. 인덱스가 있는데 옵티마이저가 쓰지 않는 이유를 말해 보세요.|면접 15]]에 있어요.

**근거.** 통계와 여러 열 통계는 [PostgreSQL 17 Statistics Used by the Planner](https://www.postgresql.org/docs/17/planner-stats.html), 비용 단가와 `geqo_threshold`는 [Query Planning](https://www.postgresql.org/docs/17/runtime-config-query.html), 세 조인 방법은 [Planner/Optimizer](https://www.postgresql.org/docs/17/planner-optimizer.html), `work_mem`은 [Resource Consumption](https://www.postgresql.org/docs/17/runtime-config-resource.html), 자동 갱신 기준은 [Automatic Vacuuming](https://www.postgresql.org/docs/17/runtime-config-autovacuum.html)에서 확인했어요. MySQL은 [Optimizer Statistics](https://dev.mysql.com/doc/refman/8.4/en/optimizer-statistics.html)(히스토그램), [Persistent Optimizer Statistics](https://dev.mysql.com/doc/refman/8.4/en/innodb-persistent-stats.html)(10%), [The Optimizer Cost Model](https://dev.mysql.com/doc/refman/8.4/en/cost-model.html), [Hash Join Optimization](https://dev.mysql.com/doc/refman/8.4/en/hash-joins.html), [Controlling Query Plan Evaluation](https://dev.mysql.com/doc/refman/8.4/en/controlling-query-plan-evaluation.html)을 확인했어요. MySQL 문서의 조인 설명에 병합 조인은 나오지 않아요.

**다음 부로.** 4부에서 계획이 만들어지는 과정을 봤어요. 이제 계획을 **읽을** 차례예요. 5부의 [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]에서 두 제품의 `EXPLAIN`을 한 줄씩 해석해요.
