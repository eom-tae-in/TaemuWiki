---
title: 3부. 여러 테이블에서 정확한 답 구하기
tags: [database]
part: 3
checked: 2026-12-23
---

# 3부. 여러 테이블에서 정확한 답 구하기

2부까지는 표 하나를 다뤘어요. 실제 질문은 거의 다 표 여러 개에 걸쳐 있어요. "대여가 없는 대여소도 보여 주고, 결제된 금액도 옆에 붙여 줘"처럼요. 표를 잇는 순간 줄이 늘거나 사라지고, 그때 숫자가 틀려요. 3부는 그 순간을 하나씩 멈춰서 들여다봐요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]] | 조인하면 왜 행이 늘거나 사라질까? | 00장의 3,500원을 직접 고쳐서 대여소별 정산표를 완성해요 |
| [[#09장. 조인 없이 존재 여부만 물을 수 있을까?\|09장]] | 조인 없이 존재 여부만 물을 수 있을까? | '이력이 전혀 없음'과 '그날 실적이 없음'을 구분하고, 긴 조회를 단계로 나눠요 |
| [[#10장. 행을 합치지 않고 순위와 누적합을 구하려면?\|10장]] | 행을 합치지 않고 순위와 누적합을 구하려면? | 동률까지 생각한 순위, 누적합, 그룹별 최신 한 건을 구해요 |
| [[#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?\|11장]] | 일별 통계에서 하루가 사라지면 어떻게 할까? | 빈 날짜를 0으로 채우고, 전일 대비와 재방문율의 정의를 정해요 |

이 부만 따로 읽는다면 두 가지만 알고 오세요. 실습 DB를 켜는 법([[DB-1부_한_행의_의미와_데이터_모델링#0.4 데이터베이스를 켜고 접속하기|0.4절]])과, `NULL`과 비교하면 참도 거짓도 아닌 '모름'이 된다는 규칙([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]])이에요.

---

## 08장. 조인하면 왜 행이 늘거나 사라질까?

**왼쪽 한 줄이 오른쪽에서 찾은 짝의 수만큼 나오기 때문이에요. 짝이 없으면 사라지고, 둘이면 두 줄이 돼요.**

대여소 네 곳 중 두 곳이 통계에서 빠진 일과, 결제를 붙였더니 청구액이 1,000원 늘어난 일은 원인이 같아요.

![[DB-08_짝의_수만큼.svg]]

- 조인하기 전에 **짝이 몇 개인지**부터 세요.
- 짝이 없는 줄도 남기려면 `LEFT JOIN`을 쓰고, **오른쪽 조건은 `ON`에** 둬요.
- 여러 건이 딸린 표는 **먼저 한 줄로 접어서** 붙여요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?\|00장]]의 사고, [[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?\|07장]]의 `GROUP BY` |
| 끝나면 할 수 있는 일 | 조인한 뒤의 줄 수를 미리 맞히고, 부풀려진 합계를 고치고, 0건인 곳까지 나오는 정산표를 만들어요 |
| 새로 나오는 말 | 조인, 내부 조인, 외부 조인, 행 증폭 |

### 8.1 조인은 모든 짝에서 맞는 짝만 남겨요

**조인**(join)은 두 표의 줄을 짝지어 옆으로 붙이는 일이에요. 모든 줄끼리 짝을 지어 본 다음 조건에 맞는 짝만 남긴다고 생각하면 돼요.

![[DB-08_모든_짝에서_고르기.svg]]

`ON` 뒤에 적은 "대여소가 같다"가 짝의 조건이에요. 이렇게 맞는 짝만 남기는 조인이 `INNER JOIN`이고, 그냥 `JOIN`이라고 써도 같아요.

**SQL: 대여소에 5월 18일의 대여를 붙이기**

```sql
-- [08-02] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT s.station_id, s.name_ko, m.rental_id, m.fee_krw
FROM station AS s
JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
ORDER BY s.station_id, m.rental_id;
```

**실행 결과 08-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko | rental_id | fee_krw |
|---|---|---|---:|
| S1 | 가람역 | R02 | 1000 |
| S1 | 가람역 | R03 | 1000 |
| S2 | 도서관 | R04 | 500 |
| S2 | 도서관 | R05 | 0 |

`may18_a`는 [[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?|07장]]에서 만든 것과 같은 뷰예요. 한 줄은 "A 지역에서 5월 18일에 시작해 반납을 마친 대여 한 건"이에요.

**정확히 말하면** 이건 결과를 이해하는 순서예요. 데이터베이스가 정말로 16개를 다 만들어 보는 건 아니고, 같은 결과가 나오는 더 빠른 길을 골라요([[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]).

#### 조건 없이 모든 짝을 다 쓸 때도 있어요

**SQL: 대여소 4곳과 결제 상태 2가지의 모든 짝**

```sql
-- [08-01] 공통
SELECT s.station_id, st.pay_state
FROM station AS s
CROSS JOIN (SELECT 'CAPTURED' AS pay_state UNION ALL SELECT 'FAILED') AS st
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, st.pay_state;
```

4 × 2 = 8줄이 나와요. "대여소마다 상태별 칸을 빈칸 없이" 만들 때처럼 **빠짐없는 틀**이 필요하면 `CROSS JOIN`을 써요.

> [!quote]- 실행 결과: 여덟 줄
>
> **실행 결과 08-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | pay_state |
> |---|---|
> | S1 | CAPTURED |
> | S1 | FAILED |
> | S2 | CAPTURED |
> | S2 | FAILED |
> | S3 | CAPTURED |
> | S3 | FAILED |
> | S4 | CAPTURED |
> | S4 | FAILED |

### 8.2 LEFT JOIN은 짝이 없는 왼쪽 줄도 남겨요

`LEFT JOIN`은 짝을 못 찾은 왼쪽 줄을 버리지 않고, **오른쪽 칸을 NULL로 채워서** 남겨요. 이런 조인을 **외부 조인**(outer join)이라고 해요.

**SQL: 대여가 없는 대여소까지 모두 보기**

```sql
-- [08-03] 공통
SELECT s.station_id, s.name_ko, m.rental_id, m.fee_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, m.rental_id;
```

**실행 결과 08-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko | rental_id | fee_krw |
|---|---|---|---:|
| S1 | 가람역 | R02 | 1000 |
| S1 | 가람역 | R03 | 1000 |
| S2 | 도서관 | R04 | 500 |
| S2 | 도서관 | R05 | 0 |
| S3 | 시청 | NULL | NULL |
| S4 | 공원 | NULL | NULL |

S4의 `rental_id`는 저장된 NULL이 아니에요. 대여표 어디에도 그런 줄은 없어요. **짝이 없었다는 자국**이에요.

#### 세는 순간 함정이 나와요

![[DB-08_남은_줄은_대여소.svg]]

**SQL: 대여소별 건수와 합계를 여러 방법으로 세기**

```sql
-- [08-04] 공통
SELECT s.station_id,
       COUNT(*)           AS count_star,
       COUNT(m.rental_id) AS count_rental,
       SUM(m.fee_krw)     AS sum_raw,
       COALESCE(SUM(m.fee_krw), 0) AS billed_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id
 AND m.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
```

**실행 결과 08-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | count_star | count_rental | sum_raw | billed_krw |
|---|---:|---:|---:|---:|
| S1 | 2 | 2 | 2000 | 2000 |
| S2 | 2 | 2 | 500 | 500 |
| S3 | 1 | 0 | NULL | 0 |
| S4 | 1 | 0 | NULL | 0 |

대여를 세려면 `COUNT(*)`가 아니라 **대여의 기본키**인 `rental_id`를 세요. 합계는 더할 값이 없어 NULL이니 `COALESCE`로 0을 정해 줘요([[DB-2부_읽고_쓰는_SQL의_기본기#5.4 합계와 평균에서는 모름이 조용히 빠져요|5.4절]]).

### 8.3 오른쪽 조건을 WHERE에 두면 남긴 줄이 지워져요

"반납을 마친 대여만"이라는 조건 하나를 `ON`과 `WHERE`에 번갈아 둬 봐요. S3에는 아직 타는 중인 R06(`OPEN`)이 있고, S4에는 아무것도 없어요.

![[DB-08_ON과_WHERE.svg]]

`WHERE` 쪽에서 S3은 `'OPEN' = 'CLOSED'`가 거짓이라서, S4는 `NULL = 'CLOSED'`가 "모름"이라서 버려져요. 애써 남긴 줄이 도로 지워지니 `INNER JOIN`과 같아져요.

**SQL: 조건을 `ON`에 두기**

```sql
-- [08-05] 공통
SELECT s.station_id, r.rental_id, r.ride_state
FROM station AS s
LEFT JOIN rental AS r
  ON r.tenant_id = s.tenant_id
 AND r.station_id = s.station_id
 AND r.ride_state = 'CLOSED'
WHERE s.tenant_id = 'A' AND s.station_id IN ('S2', 'S3', 'S4')
ORDER BY s.station_id, r.rental_id;
```

**실행 결과 08-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rental_id | ride_state |
|---|---|---|
| S2 | R04 | CLOSED |
| S2 | R05 | CLOSED |
| S3 | NULL | NULL |
| S4 | NULL | NULL |

**SQL: 같은 조건을 `WHERE`로 옮기기**

```sql
-- [08-06] 공통
SELECT s.station_id, r.rental_id, r.ride_state
FROM station AS s
LEFT JOIN rental AS r
  ON r.tenant_id = s.tenant_id
 AND r.station_id = s.station_id
WHERE s.tenant_id = 'A' AND s.station_id IN ('S2', 'S3', 'S4')
  AND r.ride_state = 'CLOSED'
ORDER BY s.station_id, r.rental_id;
```

**실행 결과 08-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rental_id | ride_state |
|---|---|---|
| S2 | R04 | CLOSED |
| S2 | R05 | CLOSED |

- **짝이 되기 위한 조건**, 오른쪽 표를 미리 좁히는 조건은 `ON`에 둬요.
- **결과로 남을 왼쪽 줄**을 고르는 조건은 `WHERE`에 둬요.
- `INNER JOIN`에서는 어디에 둬도 결과가 같아요. 이때도 "짝의 조건"과 "거르는 조건"을 나눠 쓰면 읽기 쉬워요.

예외처럼 보이는 쓰임이 하나 있어요. `WHERE r.rental_id IS NULL`은 일부러 **짝이 없는 줄만** 남기는 방법이에요. [[#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]에서 `NOT EXISTS`와 비교해요.

### 8.4 키의 열 하나를 빠뜨리면 남의 지역이 붙어요

키가 `(tenant_id, station_id)`인데 `station_id`만으로 이었어요.

![[DB-08_다른_지역이_붙어요.svg]]

**SQL: 대여소 번호만으로 잇기**

```sql
-- [08-07] 공통
SELECT s.tenant_id AS station_tenant, s.station_id,
       r.tenant_id AS rental_tenant, r.rental_id, r.fee_krw
FROM station AS s
JOIN rental AS r
  ON r.station_id = s.station_id
WHERE s.tenant_id = 'A' AND s.station_id = 'S1'
ORDER BY r.tenant_id, r.rental_id;
```

`WHERE s.tenant_id = 'A'`라고 분명히 적었는데도 붙었어요. 그 조건은 **대여소만** A로 좁혔을 뿐이에요. 복합 키는 모든 열로 이어야 해요.

> [!quote]- 실행 결과: 마지막 줄에 B 지역의 8,000원
>
> **실행 결과 08-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_tenant | station_id | rental_tenant | rental_id | fee_krw |
> |---|---|---|---|---:|
> | A | S1 | A | R01 | 900 |
> | A | S1 | A | R02 | 1000 |
> | A | S1 | A | R03 | 1000 |
> | A | S1 | A | R07 | 700 |
> | A | S1 | B | R02 | 8000 |

지역이 하나뿐인 개발 DB에서는 이 버그가 절대 드러나지 않아요. 시험 데이터에는 꼭 **두 지역에 같은 번호**를 넣어 둬요. 이 교재의 B 지역 데이터가 그 역할이에요.

### 8.5 부풀린 합계는 먼저 접어서 고쳐요

이제 [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?|00장]]의 정산 사고를 끝까지 풀어요. 단계마다 **한 줄의 뜻과 줄 수**를 확인해요.

![[DB-08_접어서_붙이기.svg]]

**SQL: 성공한 결제를 대여마다 한 줄로 접기**

```sql
-- [08-08] 공통
SELECT p.tenant_id, p.rental_id,
       COUNT(*)          AS captured_count,
       SUM(p.amount_krw) AS paid_krw
FROM payment_attempt AS p
JOIN may18_a AS m
  ON m.tenant_id = p.tenant_id AND m.rental_id = p.rental_id
WHERE p.pay_state = 'CAPTURED'
GROUP BY p.tenant_id, p.rental_id
ORDER BY p.rental_id;
```

**실행 결과 08-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | rental_id | captured_count | paid_krw |
|---|---|---:|---:|
| A | R02 | 2 | 1000 |
| A | R03 | 1 | 1000 |
| A | R04 | 1 | 200 |

R05는 결제가 없어서 여기에 없어요. 붙일 때 `LEFT JOIN`을 쓰는 이유예요.

**SQL: 접은 결제를 대여에 붙이고 미수 구하기**

```sql
-- [08-09] 공통
SELECT m.rental_id, m.fee_krw,
       COALESCE(paid.paid_krw, 0)             AS paid_krw,
       m.fee_krw - COALESCE(paid.paid_krw, 0) AS due_krw
FROM may18_a AS m
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) AS paid
  ON paid.tenant_id = m.tenant_id AND paid.rental_id = m.rental_id
ORDER BY m.rental_id;
```

**실행 결과 08-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | paid_krw | due_krw |
|---|---:|---:|---:|
| R02 | 1000 | 1000 | 0 |
| R03 | 1000 | 1000 | 0 |
| R04 | 500 | 200 | 300 |
| R05 | 0 | 0 | 0 |

양쪽 모두 한 줄이 대여 한 건이라 네 줄 그대로예요. [[DB-1부_한_행의_의미와_데이터_모델링#0.3 먼저 접고, 나중에 붙이면 맞아요|0.3절]]에서 손으로 그린 표와 같아요. `FROM` 안에 괄호로 넣은 조회를 **파생 테이블**이라고 해요. 그 조회 안에서만 쓰는 표에 `paid`라는 이름을 붙인 거예요.

#### 대여소를 왼쪽에 두면 부탁받은 정산표가 돼요

![[DB-08_줄_수의_흐름.svg]]

대여소에 대여를 붙일 때는 줄이 늘어도 괜찮아요. **대여소의 값을 더하지 않으니까요.** 결제를 붙일 때는 대여의 요금을 더해야 하니 늘면 안 돼요.

**SQL: 대여소별 정산표**

```sql
-- [08-10] 공통
SELECT s.station_id, s.name_ko,
       COUNT(m.rental_id)              AS ride_count,
       COUNT(DISTINCT m.rider_id)      AS rider_count,
       COALESCE(SUM(m.fee_krw), 0)     AS billed_krw,
       COALESCE(SUM(paid.paid_krw), 0) AS paid_krw,
       COALESCE(SUM(m.fee_krw), 0) - COALESCE(SUM(paid.paid_krw), 0) AS due_krw
FROM station AS s
LEFT JOIN may18_a AS m
  ON m.tenant_id = s.tenant_id AND m.station_id = s.station_id
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) AS paid
  ON paid.tenant_id = m.tenant_id AND paid.rental_id = m.rental_id
WHERE s.tenant_id = 'A'
GROUP BY s.tenant_id, s.station_id, s.name_ko
ORDER BY s.station_id;
```

**실행 결과 08-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko | ride_count | rider_count | billed_krw | paid_krw | due_krw |
|---|---|---:|---:|---:|---:|---:|
| S1 | 가람역 | 2 | 2 | 2000 | 2000 | 0 |
| S2 | 도서관 | 2 | 2 | 500 | 200 | 300 |
| S3 | 시청 | 0 | 0 | 0 | 0 | 0 |
| S4 | 공원 | 0 | 0 | 0 | 0 | 0 |

네 대여소가 모두 나왔고 청구 2,500원, 결제 2,200원, 미수 300원이에요.

### 8.6 딸린 표가 둘이면 서로 곱해져요

R02 하나에 결제 두 건도 붙이고, 이용 중 신고 세 건도 붙여 봐요.

![[DB-08_딸린_표_둘.svg]]

결제와 신고는 서로 아무 상관이 없는데, 같은 대여에 붙었다는 이유로 짝지어졌어요. 딸린 표가 두 개 이상이면 **각각 따로 접어서** 붙여요.

**SQL: 결제와 신고를 한꺼번에 붙이기**

```sql
-- [08-11] 공통
CREATE TABLE ride_note (
    tenant_id VARCHAR(8) NOT NULL,
    note_id   VARCHAR(8) NOT NULL,
    rental_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (tenant_id, note_id)
);
INSERT INTO ride_note (tenant_id, note_id, rental_id) VALUES
    ('A', 'N1', 'R02'), ('A', 'N2', 'R02'), ('A', 'N3', 'R02');

SELECT m.rental_id, COUNT(*) AS line_count,
       SUM(p.amount_krw) AS wrong_paid, COUNT(n.note_id) AS wrong_notes
FROM may18_a AS m
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = m.tenant_id AND p.rental_id = m.rental_id
 AND p.pay_state = 'CAPTURED'
LEFT JOIN ride_note AS n
  ON n.tenant_id = m.tenant_id AND n.rental_id = m.rental_id
WHERE m.rental_id = 'R02'
GROUP BY m.rental_id;
```

**실행 결과 08-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | line_count | wrong_paid | wrong_notes |
|---|---:|---:|---:|
| R02 | 6 | 3000 | 6 |

### 8.7 나머지 조인은 무엇을 지키느냐가 달라요

| 조인 | 남기는 줄 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|---|
| `INNER JOIN` | 짝이 있는 줄만 | O | O |
| `LEFT JOIN` | 왼쪽 전부 | O | O |
| `RIGHT JOIN` | 오른쪽 전부 | O | O |
| `FULL JOIN` | 양쪽 전부 | **없음** | O |
| `CROSS JOIN` | 모든 짝 | O | O |

`RIGHT JOIN`은 표의 순서를 바꾼 `LEFT JOIN`과 같아요. "왼쪽을 지킨다"로 통일하면 읽기 쉬워서 실무에서는 `LEFT JOIN`만 쓰는 팀이 많아요.

#### FULL JOIN은 두 목록을 대조할 때 써요

우리 결제 기록과 결제 대행사가 준 명세를 맞대요.

![[DB-08_양쪽을_맞대기.svg]]

**SQL: 결제사 명세 준비하기**

```sql
-- [08-12] 공통
CREATE TABLE pg_statement (
    attempt_id VARCHAR(24) NOT NULL PRIMARY KEY,
    amount_krw INTEGER     NOT NULL
);
INSERT INTO pg_statement (attempt_id, amount_krw)
VALUES ('P02', 600), ('P03', 450), ('P77', 900);
```

**SQL: 양쪽을 모두 지키면서 다른 줄만 고르기**

```sql
-- [08-13] PostgreSQL
SELECT COALESCE(o.attempt_id, x.attempt_id) AS attempt_id,
       o.amount_krw AS ours, x.amount_krw AS theirs
FROM (SELECT attempt_id, amount_krw FROM payment_attempt
      WHERE tenant_id = 'A' AND pay_state = 'CAPTURED') AS o
FULL JOIN pg_statement AS x ON x.attempt_id = o.attempt_id
WHERE o.amount_krw IS DISTINCT FROM x.amount_krw
ORDER BY 1;
```

**실행 결과 08-13** · PostgreSQL 17.12에서 직접 실행

| attempt_id | ours | theirs |
|---|---:|---:|
| P03 | 400 | 450 |
| P04 | 1000 | NULL |
| P05 | 200 | NULL |
| P77 | NULL | 900 |

MySQL에는 `FULL JOIN`이 없어요. "왼쪽 기준"과 "오른쪽에만 있는 것"을 따로 구해 이어 붙여요. 두 번째 조각에 **"저쪽에만 있는 것"** 조건이 없으면 양쪽에 있는 P02와 P03이 두 번 나와요.

> [!quote]- SQL과 결과: MySQL에서 같은 답 내기
>
> ```sql
> -- [08-14] MySQL
> SELECT o.attempt_id, o.amount_krw AS ours, x.amount_krw AS theirs
> FROM payment_attempt AS o
> LEFT JOIN pg_statement AS x ON x.attempt_id = o.attempt_id
> WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
>   AND NOT (o.amount_krw <=> x.amount_krw)
> UNION ALL
> SELECT x.attempt_id, NULL, x.amount_krw
> FROM pg_statement AS x
> WHERE NOT EXISTS (
>     SELECT 1 FROM payment_attempt AS o
>     WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED' AND o.attempt_id = x.attempt_id
> )
> ORDER BY attempt_id;
> ```
>
> **실행 결과 08-14** · MySQL 8.4.13에서 직접 실행
>
> | attempt_id | ours | theirs |
> |---|---:|---:|
> | P03 | 400 | 450 |
> | P04 | 1000 | NULL |
> | P05 | 200 | NULL |
> | P77 | NULL | 900 |

#### 자기 자신과도 이을 수 있어요

같은 표를 다른 이름으로 두 번 불러요. 이걸 **자기 자신과 잇기**(self join, 셀프 조인)라고 해요.

**SQL: 같은 이용자가 빌린 대여의 짝**

```sql
-- [08-15] 공통
SELECT a.rider_id, a.rental_id AS first_rental, b.rental_id AS second_rental
FROM may18_a AS a
JOIN may18_a AS b
  ON b.tenant_id = a.tenant_id
 AND b.rider_id = a.rider_id
 AND b.rental_id > a.rental_id
ORDER BY a.rider_id, a.rental_id;
```

**실행 결과 08-15** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rider_id | first_rental | second_rental |
|---|---|---|
| U1 | R02 | R04 |

`b.rental_id > a.rental_id`가 없으면 자기 자신과의 짝(R02, R02)과 순서만 뒤집힌 짝(R04, R02)까지 나와요. `<>`만 쓰면 뒤집힌 짝이 남아요.

> [!warning] NATURAL JOIN은 쓰지 않아요
> `NATURAL JOIN`은 **이름이 같은 모든 열**로 자동으로 이어요. 나중에 두 표에 `updated_utc`를 추가하는 순간, 아무도 조회를 고치지 않았는데 결과가 0건이 돼요. 조인 조건은 직접 적어요.

### 8.8 실무로 넓히기

- **조인하기 전에 키를 확인하는 습관.** 오른쪽 표를 조인 열로 묶어 `HAVING COUNT(*) > 1`인 줄이 있는지 봐요. 있으면 그 조인은 줄을 늘려요. 유일 제약이 걸려 있다면 물어볼 필요도 없어요. 제약은 읽는 사람에게 주는 약속이기도 해요.
- **`DISTINCT`로 덮지 않기.** 조인 뒤에 붙은 `DISTINCT`는 "왜 늘었는지 모르겠다"는 표시인 경우가 많아요. 늘어난 이유를 찾아 접거나, 존재만 물을 거라면 `EXISTS`로 바꿔요.
- **JPA의 컬렉션 페치 조인**도 같은 SQL이에요. 대여와 결제를 `JOIN FETCH`하면 DB에서는 다섯 줄이 와요. Hibernate 6부터는 같은 엔터티를 하나로 합쳐 돌려주지만, 여기에 페이지를 걸면 DB의 줄 수로는 자를 수 없어서 전부 메모리로 가져온 뒤 잘라요. 경고 로그 `HHH90003004`가 그 신호예요. 자세한 내용은 ORM 교재로 넘겨요.
- **조인이 많으면 느린가요?** 개수보다 "몇 줄을 읽고, 인덱스를 쓰는가"가 중요해요. [[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?|15장]]과 [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]에서 확인해요.

### 8.9 직접 해 보기

- **줄 수 맞히기.** 실행하기 전에 맞혀 보세요. A 지역 대여소 4곳을 왼쪽에 두고, 상태와 날짜 조건 없이 `rental` 전체를 `LEFT JOIN`하면 몇 줄일까요? `INNER JOIN`이면요?
- **이용자별 정산.** 이용자마다 "대여 건수, 청구액, 결제 성공액"을 구하세요. A 지역 전체 기간이고, 타는 중인 대여는 건수에만 넣어요. 네 명이 나와야 하고, 전체 결제 성공액은 2,200원이어야 해요.

> [!success]- 해설: 줄 수는 `LEFT JOIN` 8줄, `INNER JOIN` 7줄
> S1에 네 건(R01, R02, R03, R07), S2에 두 건, S3에 한 건(R06), S4에 없음이에요. `LEFT JOIN`은 4 + 2 + 1 + 1 = 8줄, `INNER JOIN`은 S4가 빠져 7줄이에요. 조인 조건에서 `tenant_id`를 빠뜨리면 B의 R02가 붙어서 9줄과 8줄이 돼요.

> [!success]- 해설: 이용자별 정산은 결제를 먼저 접고 붙이기
> ```sql
> -- [08-16] 공통
> SELECT r.rider_id,
>        COUNT(*)                        AS ride_count,
>        COALESCE(SUM(r.fee_krw), 0)     AS billed_krw,
>        COALESCE(SUM(paid.paid_krw), 0) AS paid_krw
> FROM rental AS r
> LEFT JOIN (
>     SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
>     FROM payment_attempt
>     WHERE pay_state = 'CAPTURED'
>     GROUP BY tenant_id, rental_id
> ) AS paid
>   ON paid.tenant_id = r.tenant_id AND paid.rental_id = r.rental_id
> WHERE r.tenant_id = 'A'
> GROUP BY r.rider_id
> ORDER BY r.rider_id;
> ```
>
> **실행 결과 08-16** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | ride_count | billed_krw | paid_krw |
> |---|---:|---:|---:|
> | U1 | 4 | 3100 | 1200 |
> | U2 | 1 | 1000 | 1000 |
> | U3 | 1 | 0 | 0 |
> | U4 | 1 | 0 | 0 |
>
> 여기서는 왼쪽이 대여라서 `COUNT(*)`를 써도 돼요. 한 줄이 언제나 대여 한 건이니까요. U4의 청구액 0원은 "타는 중이라 아직 모름"을 0으로 보여 준 거라, 화면에 그대로 쓰려면 "미정 1건"을 함께 알려 주는 편이 정직해요.

**맞았는지 판정하는 법.** 조인 전후의 줄 수를 비교하고, 접기 전 결제표의 성공액 합(2,200원)과 결과의 합이 같은지 봐요.

더 풀어 보기: [[DB_연습문제#문제 10. 대여에 이름 붙이기|문제 10]], [[DB_연습문제#문제 11. 한 번도 안 빌린 곳|문제 11]], [[DB_연습문제#문제 12. 한 번만 반납되게|문제 12]]

### 8.10 복습하고 넘어가기

**핵심 세 문장**

1. 왼쪽 한 줄마다 오른쪽 짝이 0개면 사라지고, 여러 개면 늘어요. 조인은 늘 줄 수부터 세요.
2. `LEFT JOIN`의 오른쪽 조건은 `ON`에 둬요. `WHERE`에 두면 남겨 둔 줄이 지워져요.
3. 1:N으로 딸린 표는 먼저 접어서 붙이고, 딸린 표가 여럿이면 각각 접어요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`LEFT JOIN`의 줄 수는 왼쪽 표와 같다" | 짝이 여러 개면 늘어요. 적어도 왼쪽만큼은 나온다는 뜻이에요 |
| "외래키가 있으니 조인해도 안 늘어난다" | N쪽에서 1쪽으로 이을 때만 그래요. 반대 방향은 늘어요 |
| "`COUNT(*)`가 0을 돌려줄 것이다" | 외부 조인으로 남은 줄이 있어서 1이에요. 오른쪽 기본키를 세요 |

**면접 질문.** "`LEFT JOIN`에서 조건을 `ON`에 둘 때와 `WHERE`에 둘 때의 차이를 데이터로 설명해 주세요." 이어지는 질문: "조인 뒤 합계가 맞는지 어떻게 증명하나요?" 모범 답변은 [[DB_면접_문제집#면접 08. LEFT JOIN에서 조건을 ON에 둘 때와 WHERE에 둘 때의 차이를 데이터로 설명해 주세요.|면접 08]]에 있어요.

**근거.** 외부 조인이 NULL을 채우는 순서와 `ON`·`WHERE`의 차이는 [PostgreSQL 17 Table Expressions](https://www.postgresql.org/docs/17/queries-table-expressions.html)의 Joined Tables 절에 예제와 함께 있어요. MySQL의 조인 종류는 [MySQL 8.4 JOIN Clause](https://dev.mysql.com/doc/refman/8.4/en/join.html)에서 확인했고, 목록에 `FULL JOIN`이 없어요. 결과는 모두 직접 실행했어요.

**다음 장으로.** "결제한 적이 있는 이용자"를 찾으려고 조인하면 줄이 늘고, 다시 `DISTINCT`로 지워야 해요. 있는지 없는지만 물을 수는 없을까요? [[#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]에서 배워요.

---

## 09장. 조인 없이 존재 여부만 물을 수 있을까?

**네. 줄을 붙이지 않고 "짝이 하나라도 있나, 없나"만 물을 수 있어요. 그러면 똑같은 0건도 까닭을 나눌 수 있어요.**

![[DB-09_같은_0건_다른_까닭.svg]]

- **있는지만** 물을 때는 `EXISTS`, **없는지만** 물을 때는 `NOT EXISTS`를 써요. 줄이 늘지 않아요.
- 긴 조회는 단계마다 이름을 붙이고 **한 줄의 뜻과 줄 수**를 적어요.
- 조회 안의 조회에서는 열마다 **표 별칭**을 붙여요. 안 붙이면 오타가 조용히 지나가요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]의 조인과 줄 수, [[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]]의 `NOT IN` 함정 |
| 끝나면 할 수 있는 일 | 존재만 묻는 조회를 쓰고, 긴 조회를 이름 붙인 단계로 나누고, 두 결과가 같은지 증명해요 |
| 새로 나오는 말 | 서브쿼리, 상관 서브쿼리, 세미 조인, 안티 조인, 집합 연산, CTE, 재귀, 뷰 |

### 9.1 조회 안에 조회를 넣을 수 있어요

괄호로 묶어 다른 SQL 안에 넣은 조회를 **서브쿼리**(subquery)라고 해요. 돌려주는 모양에 따라 쓰는 자리가 달라요.

| 모양 | 이름 | 쓰는 자리 |
|---|---|---|
| 값 하나 | 스칼라 서브쿼리 | 값이 들어가는 모든 곳 |
| 한 열, 여러 줄 | 목록 | `IN (...)` |
| 표 | 파생 테이블 | `FROM (...) AS 이름` |
| 있음 / 없음 | 존재 확인 | `EXISTS (...)` |

**SQL: 평균보다 비싼 대여**

```sql
-- [09-01] 공통
SELECT rental_id, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND fee_krw > (SELECT AVG(fee_krw) FROM rental WHERE tenant_id = 'A')
ORDER BY rental_id;
```

**실행 결과 09-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw |
|---|---:|
| R01 | 900 |
| R02 | 1000 |
| R03 | 1000 |
| R07 | 700 |

#### 값 하나여야 하는 자리에 여러 줄이 오면 멈춰요

**SQL: 대여소 네 곳을 값 하나의 자리에 넣기**

```sql
-- [09-02] 공통 (오류 예상)
SELECT (SELECT station_id FROM station WHERE tenant_id = 'A') AS one_station;
```

**실행 결과 09-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1242 (21000): Subquery returns more than 1 row
PostgreSQL ERROR:  more than one row returned by a subquery used as an
               expression
           (SQLSTATE 21000)
```

이 오류는 **데이터가 늘어난 뒤에야** 나타나서 골치예요. 대여소가 하나뿐인 개발 DB에서는 잘 되다가, 두 번째 대여소를 등록하는 순간 화면이 죽어요. 값 하나를 기대한다면 기본키로 찾거나 집계 함수로 하나임을 보장해요. 반대로 줄이 하나도 없으면 오류가 아니라 NULL이에요.

### 9.2 안쪽 조회가 바깥 줄의 값을 쓸 수 있어요

안쪽 조회가 바깥 줄의 값을 쓰면 **상관 서브쿼리**(correlated subquery)예요. 대여소마다 마지막으로 빌려 간 시각을 붙여 봐요.

![[DB-09_바깥_줄마다_한_번.svg]]

**SQL: 대여소마다 마지막 대여 시각 붙이기**

```sql
-- [09-03] 공통
SELECT s.station_id, s.name_ko,
       (SELECT MAX(r.started_utc)
        FROM rental AS r
        WHERE r.tenant_id = s.tenant_id
          AND r.station_id = s.station_id) AS last_started_utc
FROM station AS s
WHERE s.tenant_id = 'A'
ORDER BY s.station_id;
```

**실행 결과 09-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko | last_started_utc |
|---|---|---|
| S1 | 가람역 | 2026-05-18 15:00:00 |
| S2 | 도서관 | 2026-05-18 14:59:59 |
| S3 | 시청 | 2026-05-18 06:00:00 |
| S4 | 공원 | NULL |

스칼라 서브쿼리는 **바깥 줄 수를 바꾸지 않는다**는 게 큰 장점이에요. 늘 대여소 네 줄이에요.

> [!note] 이해하는 방법과 실행하는 방법은 달라요
> 데이터베이스가 정말 바깥 줄 수만큼 안쪽을 실행하는지는 최적화기가 정해요. 조인으로 바꾸거나 한 번 구한 답을 기억해 두기도 해요. 그래서 "상관 서브쿼리는 항상 느리다"는 말은 틀려요. 다만 바깥이 많고 안쪽에 쓸 인덱스가 없으면 정말로 느려질 수 있으니, 실행 계획으로 확인해요([[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]).

### 9.3 있는지만 물으면 줄이 늘지 않아요

**결제에 성공한 적이 있는 대여**를 찾아요.

![[DB-09_JOIN과_EXISTS.svg]]

**SQL: 성공한 결제가 있는 대여**

```sql
-- [09-04] 공통
SELECT r.rental_id, r.fee_krw
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND EXISTS (
      SELECT 1
      FROM payment_attempt AS p
      WHERE p.tenant_id = r.tenant_id
        AND p.rental_id = r.rental_id
        AND p.pay_state = 'CAPTURED'
  )
ORDER BY r.rental_id;
```

**실행 결과 09-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw |
|---|---:|
| R02 | 1000 |
| R03 | 1000 |
| R04 | 500 |

`SELECT 1`의 1은 아무 뜻이 없어요. 있는지만 보니까 무엇을 골라도 결과가 같아요.

**정확히 말하면** 짝의 **존재만** 확인하고 줄을 늘리지 않는 연산을 **세미 조인**(semi join), 짝이 **없는** 줄만 남기는 `NOT EXISTS` 쪽을 **안티 조인**(anti join)이라고 해요.

#### 0건의 까닭 나누기

S3과 S4를 고르는 조건은 "그날 반납 실적이 없음"이고, 까닭을 나누는 조건은 "이력이 전혀 없음"이에요. **안쪽 조회의 조건이 다른** 두 개의 안티 조인이에요.

> [!quote]- SQL: 실적이 0건인 대여소와 그 까닭
>
> ```sql
> -- [09-05] 공통
> SELECT s.station_id, s.name_ko,
>        CASE WHEN NOT EXISTS (
>                 SELECT 1 FROM rental AS r
>                 WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>             ) THEN '이력 없음'
>             WHEN EXISTS (
>                 SELECT 1 FROM rental AS r
>                 WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>                   AND r.ride_state = 'OPEN'
>             ) THEN '이용 중 있음'
>             ELSE '그날 반납 실적만 없음'
>        END AS reason
> FROM station AS s
> WHERE s.tenant_id = 'A'
>   AND NOT EXISTS (
>       SELECT 1 FROM rental AS r
>       WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>         AND r.ride_state = 'CLOSED'
>         AND r.started_utc >= '2026-05-17 15:00:00'
>         AND r.started_utc <  '2026-05-18 15:00:00'
>   )
> ORDER BY s.station_id;
> ```

**실행 결과 09-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko | reason |
|---|---|---|
| S3 | 시청 | 이용 중 있음 |
| S4 | 공원 | 이력 없음 |

통계에는 둘 다 0이지만 할 일은 달라요. S3은 지켜보면 되고, S4는 위치가 나쁜지 고장인지 살펴야 해요.

#### 짝이 없는 줄을 찾는 네 가지 방법

| 방법 | 줄이 늘어나나 | NULL이 섞이면 | 이 교재의 추천 |
|---|---|---|---|
| `NOT EXISTS (...)` | 아니요 | 안전해요 | 기본으로 써요 |
| `NOT IN (SELECT ...)` | 아니요 | 목록에 NULL이 하나라도 있으면 0건 | 목록이 `NOT NULL`일 때만 |
| `LEFT JOIN ... WHERE 오른쪽키 IS NULL` | 짝이 없는 줄만 남으니 괜찮아요 | 오른쪽 **기본키**로 검사하면 안전해요 | 써도 돼요. 뜻은 덜 드러나요 |
| `EXCEPT` | 중복이 지워져요 | NULL끼리 같다고 봐요 | 두 결과를 비교할 때 |

### 9.4 위아래로 쌓을 때는 중복을 지울지 정해요

조인이 옆으로 붙이는 일이라면, **집합 연산**은 위아래로 쌓는 일이에요. S1에서 빌린 이용자 목록과 S2에서 빌린 이용자 목록을 네 가지로 합쳐요.

![[DB-09_네_가지_합치기.svg]]

**SQL: 두 목록을 합치는 모양** (`UNION` 자리만 바꿔 써요)

```sql
-- (발췌)
SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
UNION
SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2'
```

> [!quote]- SQL과 결과: 네 가지의 줄 수를 한 번에 세기
>
> ```sql
> -- [09-06] 공통
> SELECT 'UNION ALL' AS op, COUNT(*) AS row_count FROM (
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
>     UNION ALL
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
> UNION ALL
> SELECT 'UNION', COUNT(*) FROM (
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
>     UNION
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
> UNION ALL
> SELECT 'INTERSECT', COUNT(*) FROM (
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
>     INTERSECT
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x
> UNION ALL
> SELECT 'EXCEPT', COUNT(*) FROM (
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S1'
>     EXCEPT
>     SELECT rider_id FROM rental WHERE tenant_id = 'A' AND station_id = 'S2') AS x;
> ```
>
> **실행 결과 09-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | op | row_count |
> |---|---:|
> | UNION ALL | 6 |
> | UNION | 3 |
> | INTERSECT | 1 |
> | EXCEPT | 1 |

열의 개수와 순서, 타입이 맞아야 하고, 이름이 아니라 **위치로** 맞춰요. MySQL은 8.0.31부터 `INTERSECT`와 `EXCEPT`를 지원해요.

`UNION`은 중복을 찾느라 일을 더 해요. 겹칠 일이 없거나 겹쳐도 되면 `UNION ALL`을 써요. **금액을 합칠 때 `UNION`을 쓰면** 금액과 나머지 칸이 우연히 같은 두 줄이 한 줄이 돼서 합계가 줄어요. [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?|00장]]에서 `DISTINCT`로 합계를 망친 사고와 똑같아요.

### 9.5 긴 조회는 이름 붙인 단계로 나눠요

`WITH 이름 AS (...)`로 중간 결과에 이름을 붙이는 문법을 **CTE**(common table expression, 공통 테이블 표현식)라고 해요. [[#8.5 부풀린 합계는 먼저 접어서 고쳐요|8.5절]]의 정산표를 단계로 다시 써요.

![[DB-09_단계마다_줄_수.svg]]

**SQL: 정산표의 뼈대**

```sql
-- (발췌)
WITH target AS ( … ),   -- 한 줄 = 대상 대여 한 건
     paid   AS ( … )    -- 한 줄 = 결제가 성공한 대상 대여 한 건
SELECT …                -- 한 줄 = 대여소 하나
FROM station AS s
LEFT JOIN target AS t ON …
LEFT JOIN paid   AS p ON …
GROUP BY …
```

> [!quote]- SQL과 결과: 정산표 전체 (08장의 결과와 같아요)
>
> ```sql
> -- [09-07] 공통
> WITH target AS (              -- 한 줄 = 대상 대여 한 건
>     SELECT tenant_id, rental_id, station_id, rider_id, fee_krw
>     FROM rental
>     WHERE tenant_id = 'A'
>       AND ride_state = 'CLOSED'
>       AND started_utc >= '2026-05-17 15:00:00'
>       AND started_utc <  '2026-05-18 15:00:00'
> ),
> paid AS (                     -- 한 줄 = 결제가 성공한 대상 대여 한 건
>     SELECT p.tenant_id, p.rental_id, SUM(p.amount_krw) AS paid_krw
>     FROM payment_attempt AS p
>     JOIN target AS t
>       ON t.tenant_id = p.tenant_id AND t.rental_id = p.rental_id
>     WHERE p.pay_state = 'CAPTURED'
>     GROUP BY p.tenant_id, p.rental_id
> )
> SELECT s.station_id, s.name_ko,
>        COUNT(t.rental_id) AS ride_count,
>        COUNT(DISTINCT t.rider_id) AS rider_count,
>        COALESCE(SUM(t.fee_krw), 0) AS billed_krw,
>        COALESCE(SUM(p.paid_krw), 0) AS paid_krw,
>        COALESCE(SUM(t.fee_krw), 0)
>          - COALESCE(SUM(p.paid_krw), 0) AS due_krw
> FROM station AS s
> LEFT JOIN target AS t
>   ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
> LEFT JOIN paid AS p
>   ON p.tenant_id = t.tenant_id AND p.rental_id = t.rental_id
> WHERE s.tenant_id = 'A'
> GROUP BY s.tenant_id, s.station_id, s.name_ko
> ORDER BY s.station_id;
> ```
>
> **실행 결과 09-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | name_ko | ride_count | rider_count | billed_krw | paid_krw | due_krw |
> |---|---|---:|---:|---:|---:|---:|
> | S1 | 가람역 | 2 | 2 | 2000 | 2000 | 0 |
> | S2 | 도서관 | 2 | 2 | 500 | 200 | 300 |
> | S3 | 시청 | 0 | 0 | 0 | 0 | 0 |
> | S4 | 공원 | 0 | 0 | 0 | 0 | 0 |

틀렸을 때 `target`까지만 실행해서 4줄인지, `paid`까지만 실행해서 3줄인지 확인하면 어디서 틀어졌는지 바로 보여요.

> [!note]- 더 깊이: CTE는 결과를 미리 저장해 둘까요?
> 단정하면 안 돼요. PostgreSQL은 한 번만 쓰인 단순한 CTE를 본문에 **녹여서** 함께 최적화하고, 여러 번 쓰이면 따로 계산해 두는 것이 기본이에요. `MATERIALIZED`, `NOT MATERIALIZED`로 직접 정할 수도 있어요. MySQL도 상황에 따라 합치거나 임시 테이블로 만들어요. 결과는 같고 속도만 달라요.

#### 다른 길로 구해서 검산하기

같은 답을 두 방법으로 구한 뒤 서로 빼 봐요. 이때 **양쪽 방향을 모두** 빼야 해요.

![[DB-09_양쪽으로_빼_보기.svg]]

이번에는 대여소별 청구액을 조인과 상관 서브쿼리로 각각 구해 비교했어요.

**SQL: 두 결과를 양쪽으로 빼는 부분**

```sql
-- (발췌)
only_join AS (SELECT * FROM by_join EXCEPT SELECT * FROM by_subquery),
only_sub  AS (SELECT * FROM by_subquery EXCEPT SELECT * FROM by_join)
```

**실행 결과 09-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| only_in_join | only_in_subquery |
|---:|---:|
| 0 | 0 |

> [!quote]- SQL: 검산 조회 전체
>
> ```sql
> -- [09-08] 공통
> WITH by_join AS (
>     SELECT s.station_id, COALESCE(SUM(r.fee_krw), 0) AS billed_krw
>     FROM station AS s
>     LEFT JOIN rental AS r
>       ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>      AND r.ride_state = 'CLOSED'
>      AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
>     WHERE s.tenant_id = 'A'
>     GROUP BY s.station_id
> ),
> by_subquery AS (
>     SELECT s.station_id,
>            COALESCE((SELECT SUM(r.fee_krw) FROM rental AS r
>                      WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>                        AND r.ride_state = 'CLOSED'
>                        AND r.started_utc >= '2026-05-17 15:00:00'
>                        AND r.started_utc <  '2026-05-18 15:00:00'), 0) AS billed_krw
>     FROM station AS s
>     WHERE s.tenant_id = 'A'
> ),
> only_join AS (SELECT * FROM by_join EXCEPT SELECT * FROM by_subquery),
> only_sub  AS (SELECT * FROM by_subquery EXCEPT SELECT * FROM by_join)
> SELECT (SELECT COUNT(*) FROM only_join) AS only_in_join,
>        (SELECT COUNT(*) FROM only_sub)  AS only_in_subquery;
> ```

둘 다 0이어야 같은 거예요. `EXCEPT`는 중복을 지우니 줄 수도 따로 맞춰 봐요. 두 방법이 **같은 잘못된 가정**을 공유하면(예: 둘 다 지역 조건을 빠뜨림) 똑같이 틀릴 수 있다는 한계도 기억해요.

### 9.6 자기 결과로 다음 줄을 만들 수 있어요

표에 없는 줄을 만들거나, 몇 단계인지 모르는 위아래 관계를 따라갈 때 **재귀 CTE**를 써요.

![[DB-09_줄이_줄을_만들어요.svg]]

**SQL: 1부터 5까지 만들기**

```sql
-- [09-09] 공통
WITH RECURSIVE day_list (day_no) AS (
    SELECT 1                           -- 시작 줄
    UNION ALL
    SELECT day_no + 1 FROM day_list    -- 앞의 결과로 다음 줄을 만듦
    WHERE day_no < 5                   -- 멈추는 조건
)
SELECT day_no FROM day_list ORDER BY day_no;
```

> [!quote]- 실행 결과: 다섯 줄
>
> **실행 결과 09-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | day_no |
> |---:|
> | 1 |
> | 2 |
> | 3 |
> | 4 |
> | 5 |

새 줄이 하나도 안 나올 때까지 반복해요. 그래서 **멈추는 조건**이 꼭 있어야 해요.

#### 위아래 관계 따라가기

![[DB-09_단계를_따라_내려가기.svg]]

**SQL: 가람시 아래의 정비 구역 모두 찾기**

```sql
-- [09-10] 공통
CREATE TABLE zone (
    zone_id   VARCHAR(8) NOT NULL PRIMARY KEY,
    parent_id VARCHAR(8),
    name_ko   VARCHAR(20) NOT NULL
);
INSERT INTO zone (zone_id, parent_id, name_ko) VALUES
    ('Z0', NULL, '가람시'), ('Z1', 'Z0', '동부'),
    ('Z2', 'Z0', '서부'),   ('Z3', 'Z1', '역 앞');

WITH RECURSIVE tree (zone_id, name_ko, depth) AS (
    SELECT zone_id, name_ko, 1 FROM zone WHERE zone_id = 'Z0'
    UNION ALL
    SELECT z.zone_id, z.name_ko, t.depth + 1
    FROM zone AS z JOIN tree AS t ON z.parent_id = t.zone_id
)
SELECT zone_id, name_ko, depth FROM tree ORDER BY depth, zone_id;
```

**실행 결과 09-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| zone_id | name_ko | depth |
|---|---|---:|
| Z0 | 가람시 | 1 |
| Z1 | 동부 | 2 |
| Z2 | 서부 | 2 |
| Z3 | 역 앞 | 3 |

#### 멈추지 않는 재귀는 사고예요

멈추는 조건을 빠뜨리거나, 데이터가 빙글빙글 돌면(가람시의 위가 '역 앞'이면) 끝나지 않아요.

**SQL: 멈추는 조건을 빼 보기**

```sql
-- [09-11] MySQL (오류 예상)
WITH RECURSIVE no_end (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM no_end
)
SELECT COUNT(*) FROM no_end;
```

**실행 결과 09-11** · MySQL 8.4.13에서 직접 실행

```text
ERROR 3636 (HY000): Recursive query aborted after 1001 iterations. Try
    increasing @@cte_max_recursion_depth to a larger value.
```

MySQL은 `cte_max_recursion_depth`(기본 1,000)를 넘으면 끊어 줘요. PostgreSQL에는 이런 기본 한도가 없어서 디스크를 채울 때까지 계속할 수 있어요. 위아래 관계를 따라갈 때는 `WHERE t.depth < 20`처럼 말이 되는 최대 깊이를 걸어 두면 데이터가 돌아도 안전해요.

### 9.7 뷰는 결과가 아니라 조회문을 저장해요

`CREATE VIEW may18_a AS SELECT ...`로 만든 **뷰**(view)는 읽을 때마다 원본 표에서 다시 구해요.

- **쓰는 이유**: 복잡한 조건을 한곳에 모아 모두가 같은 정의를 쓰게 해요. 일부 열만 보여 주는 뷰를 만들고 원본 권한은 주지 않는 식으로 보안에도 써요.
- **빨라지지는 않아요.** 저장해 두는 게 아니니까요. PostgreSQL에는 결과를 저장하는 `MATERIALIZED VIEW`가 따로 있는데, `REFRESH`를 해야 새 데이터가 보여요. MySQL에는 없어서 집계 테이블을 직접 만들어요.
- **뷰 위에 뷰를 쌓지 않아요.** 세 겹쯤 되면 이 숫자가 어디서 왔는지, 왜 느린지 아무도 몰라요.

### 9.8 틀려 보기: 오류가 나야 할 오타가 조용히 지나갈 때

"대여소 표에 있는 대여만 골라 줘"라는 말도 안 되는 조회예요. `station`에는 `rental_id`라는 열이 없으니 오류가 나야 하겠죠?

**SQL: 안쪽 표에 없는 열을 별칭 없이 쓰기**

```sql
-- [09-12] 공통
SELECT COUNT(*) AS found
FROM rental
WHERE tenant_id = 'A'
  AND rental_id IN (SELECT rental_id FROM station);
```

**실행 결과 09-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| found |
|---:|
| 7 |

오류 없이 일곱 건이 모두 나왔어요.

![[DB-09_바깥에서_찾은_이름.svg]]

상관 서브쿼리를 가능하게 하는 규칙이 여기서는 함정이 돼요. 이게 `DELETE FROM rental WHERE rental_id IN (SELECT rental_id FROM station)`이었다면 표가 비었을 거예요. 막는 법은 간단해요. 서브쿼리 안의 열에는 **반드시 표 별칭을 붙여요**.

**SQL: 별칭을 붙여 다시 쓰기**

```sql
-- [09-13] 공통 (오류 예상)
SELECT COUNT(*) AS found
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND r.rental_id IN (SELECT s.rental_id FROM station AS s);
```

**실행 결과 09-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1054 (42S22): Unknown column 's.rental_id' in 'field list'
PostgreSQL ERROR:  column s.rental_id does not exist
           HINT:  Perhaps you meant to reference the column "r.rental_id".
           (SQLSTATE 42703)
```

이제 오타가 오타로 드러나요.

### 9.9 실무로 넓히기

- **존재만 물을 때 개수를 세지 않기.** `SELECT COUNT(*) ... > 0`은 끝까지 다 세요. `EXISTS`는 하나만 찾으면 멈출 수 있어요. JPA의 `existsBy...` 메서드가 이 역할이에요.
- **`IN` 목록이 수만 개일 때.** 자바에서 만든 긴 목록을 `IN (?, ?, ...)`에 넣으면 문장이 거대해지고 파라미터 개수 제한에 걸려요. 드라이버의 바인딩 파라미터 한도는 PostgreSQL이 65,535개예요. 나눠 보내거나, 임시 표에 넣고 조인해요.
- **CTE로 검산을 남기기.** 정산처럼 중요한 배치에는 본 조회와 검산 조회를 함께 두고, 차이가 0이 아니면 멈추게 해요. [[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]에서 만들어요.

### 9.10 직접 해 보기

- **실패만 있는 대여.** "실패한 결제는 있지만 성공한 결제는 하나도 없는 대여"를 찾는 SQL을 쓰세요. 기본 데이터에서는 0건이에요. R03에 실패 한 건, R05에 실패 한 건을 넣고(`BEGIN` 뒤에 넣고 나중에 되돌려요) 결과를 예측하세요.
- **위로 올라가기.** 정비 구역 표 `zone`에서 '역 앞'(Z3)부터 **위로** 올라가며 소속을 모두 구하세요. 시작 줄과 이어 가는 조건 가운데 무엇이 바뀌나요?

> [!success]- 해설: 실패만 있는 대여는 R05 하나
> 실패가 있고(`EXISTS`), 성공이 없어야(`NOT EXISTS`) 해요. R03은 성공(P04)이 있으니 빠져요.
>
> ```sql
> -- [09-14] 공통
> BEGIN;
> INSERT INTO payment_attempt
>     (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
> VALUES ('A', 'P06', 'R03', 'FAILED', 1000), ('A', 'P07', 'R05', 'FAILED', 100);
> SELECT r.rental_id
> FROM rental AS r
> WHERE r.tenant_id = 'A'
>   AND EXISTS (
>       SELECT 1 FROM payment_attempt AS p
>       WHERE p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
>         AND p.pay_state = 'FAILED')
>   AND NOT EXISTS (
>       SELECT 1 FROM payment_attempt AS p
>       WHERE p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
>         AND p.pay_state = 'CAPTURED')
> ORDER BY r.rental_id;
> ROLLBACK;
> ```
>
> **실행 결과 09-14** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id |
> |---|
> | R05 |
>
> `WHERE pay_state <> 'CAPTURED'`로 조인하는 풀이는 틀려요. R02와 R03처럼 성공도 있는 대여의 실패 줄까지 잡으니까요. "성공하지 않은 시도가 있다"와 "성공한 시도가 없다"는 다른 말이에요.

> [!success]- 해설: 위로 올라가면 역 앞, 동부, 가람시
> 시작 줄이 Z3이 되고, 조인 방향이 `z.zone_id = u.parent_id`로 뒤집혀요. 맨 위의 `parent_id`가 NULL이라 짝이 없어 저절로 멈춰요.
>
> ```sql
> -- [09-15] 공통
> WITH RECURSIVE up (zone_id, name_ko, parent_id, step) AS (
>     SELECT zone_id, name_ko, parent_id, 1 FROM zone WHERE zone_id = 'Z3'
>     UNION ALL
>     SELECT z.zone_id, z.name_ko, z.parent_id, u.step + 1
>     FROM zone AS z JOIN up AS u ON z.zone_id = u.parent_id
>     WHERE u.step < 20
> )
> SELECT step, zone_id, name_ko FROM up ORDER BY step;
> ```
>
> **실행 결과 09-15** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | step | zone_id | name_ko |
> |---:|---|---|
> | 1 | Z3 | 역 앞 |
> | 2 | Z1 | 동부 |
> | 3 | Z0 | 가람시 |

**맞았는지 판정하는 법.** 존재 문제는 "있음만", "없음만", "둘 다", "둘 다 아님" 네 종류의 줄을 모두 넣어 시험해요.

더 풀어 보기: [[DB_연습문제#문제 11. 한 번도 안 빌린 곳|문제 11]], [[DB_연습문제#문제 15. 모두 낸 사람|문제 15]], [[DB_연습문제#문제 23. 초대한 사람을 끝까지|문제 23]]

### 9.11 복습하고 넘어가기

**핵심 세 문장**

1. 존재만 물을 때는 `EXISTS`와 `NOT EXISTS`를 써요. 줄이 늘지 않고 NULL에도 안전해요.
2. CTE로 단계를 나누고 단계마다 한 줄의 뜻과 줄 수를 적으면 틀린 곳을 바로 찾아요.
3. 서브쿼리 안의 열에는 별칭을 붙여요. 안 붙이면 오타가 "항상 참"이 될 수 있어요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "서브쿼리는 조인보다 항상 느리다" | 최적화기가 조인으로 바꾸는 경우가 많아요. 계획으로 확인해요 |
| "CTE는 항상 임시 테이블에 저장된다" | 제품과 쓰인 횟수에 따라 본문에 녹아들기도 해요 |
| "뷰를 만들면 조회가 빨라진다" | 조회문을 저장할 뿐이에요. 읽을 때마다 다시 구해요 |

**면접 질문.** "`IN`, `EXISTS`, 조인으로 같은 요구를 풀 수 있을 때 무엇을 고르나요?" 이어지는 질문: "두 SQL의 결과가 같다는 것을 어떻게 증명하나요?" 모범 답변은 [[DB_면접_문제집#면접 09. IN, EXISTS, 조인으로 같은 요구를 풀 수 있을 때 무엇을 고르나요?|면접 09]]에 있어요.

**근거.** 바깥 열을 참조하는 규칙과 `NOT IN`의 NULL 처리는 [PostgreSQL 17 Subquery Expressions](https://www.postgresql.org/docs/17/functions-subquery.html)와 [MySQL 8.4 Correlated Subqueries](https://dev.mysql.com/doc/refman/8.4/en/correlated-subqueries.html), CTE를 합치거나 따로 계산하는 규칙은 [PostgreSQL 17 WITH Queries](https://www.postgresql.org/docs/17/queries-with.html#QUERIES-WITH-CTE-MATERIALIZATION)와 [MySQL 8.4 Optimizing Derived Tables, View References, and Common Table Expressions](https://dev.mysql.com/doc/refman/8.4/en/derived-table-optimization.html), 재귀 한도는 [MySQL 8.4 WITH (Common Table Expressions)](https://dev.mysql.com/doc/refman/8.4/en/with.html)에서 확인했어요. PostgreSQL의 파라미터 한도는 [PostgreSQL 17 Limits](https://www.postgresql.org/docs/17/limits.html)에 있어요.

**다음 장으로.** 대여 목록을 그대로 두고 옆에 "이 이용자의 몇 번째 대여인지", "여기까지 누적 얼마인지"를 붙이고 싶어요. 묶으면 줄이 사라지는데 어떻게 할까요? [[#10장. 행을 합치지 않고 순위와 누적합을 구하려면?|10장]]의 윈도 함수가 답이에요.

---

## 10장. 행을 합치지 않고 순위와 누적합을 구하려면?

**묶는 대신, 줄마다 "함께 볼 줄의 범위"를 정하고 계산한 값을 옆 칸에 적어요. 원래 줄은 하나도 사라지지 않아요.**

![[DB-10_줄을_남기고_붙이기.svg]]

- `OVER`가 붙으면 **줄은 그대로** 두고 옆 칸에 값을 적어요.
- 누적합에는 더할 범위를 **`ROWS`로 직접** 적어요. 안 적으면 시각이 같은 줄이 한꺼번에 더해져요.
- 순위와 누적의 정렬 끝에는 **유일한 값**을 붙여요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?\|07장]]의 집계, [[DB-2부_읽고_쓰는_SQL의_기본기#4.5 순서를 끝까지 정하지 않으면 순서가 없어요\|4.5절]]의 동률 |
| 끝나면 할 수 있는 일 | 줄을 그대로 두고 옆에 순위, 누적합, 앞줄의 값을 붙이고, 동률일 때의 결과를 예측해요 |
| 새로 나오는 말 | 윈도 함수, 파티션, 프레임 |

### 10.1 묶지 않고 옆에 붙이는 것이 윈도 함수예요

"대여마다, 그 대여소 전체 청구액에서 차지하는 비율"을 구해요. 묶으면 대여 줄이 사라져서 비율을 적을 자리가 없어요. **윈도 함수**(window function)는 함께 볼 줄의 범위를 창문(window)처럼 열어 계산해요.

**SQL: 대여 네 건 옆에 대여소 합계와 비율 붙이기**

```sql
-- [10-01] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT rental_id, station_id, fee_krw,
       SUM(fee_krw) OVER (PARTITION BY station_id) AS station_fee,
       SUM(fee_krw) OVER ()                        AS all_fee,
       ROUND(100.0 * fee_krw / NULLIF(
           SUM(fee_krw) OVER (PARTITION BY station_id), 0), 1) AS pct_in_station
FROM may18_a
ORDER BY station_id, rental_id;
```

**실행 결과 10-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | station_id | fee_krw | station_fee | all_fee | pct_in_station |
|---|---|---:|---:|---:|---:|
| R02 | S1 | 1000 | 2000 | 2500 | 50.0 |
| R03 | S1 | 1000 | 2000 | 2500 | 50.0 |
| R04 | S2 | 500 | 500 | 2500 | 100.0 |
| R05 | S2 | 0 | 500 | 2500 | 0.0 |

`PARTITION BY station_id`는 "대여소가 같은 줄끼리만 본다"는 뜻이고, `OVER ()`처럼 비우면 결과 전체를 봐요.

**정확히 말하면** 윈도 함수는 `WHERE`, `GROUP BY`, `HAVING`이 끝난 **다음**, `ORDER BY`와 `LIMIT` **전**에 계산돼요. 그래서 `WHERE`로 걸러진 줄은 창문에서도 안 보이고, 윈도 함수의 결과를 `WHERE`에서 바로 쓸 수 없어요.

### 10.2 순위 함수는 동률을 다루는 법이 달라요

요금이 비싼 순으로 순위를 매겨요.

![[DB-10_순위_세_가지.svg]]

| 함수 | 어울리는 질문 |
|---|---|
| `ROW_NUMBER` | 그룹마다 딱 한 건 고르기, 줄 번호 붙이기 |
| `RANK` | 공동 1위가 둘이면 다음은 3위인 대회 순위 |
| `DENSE_RANK` | 요금 단계가 몇 가지인지, 상위 세 **가격**에 드는 것 모두 |

**SQL: 세 가지 순위를 나란히**

```sql
-- [10-02] 공통
SELECT rental_id, fee_krw,
       ROW_NUMBER() OVER (ORDER BY fee_krw DESC, rental_id) AS row_no,
       RANK()       OVER (ORDER BY fee_krw DESC)            AS rank_no,
       DENSE_RANK() OVER (ORDER BY fee_krw DESC)            AS dense_no
FROM may18_a
ORDER BY fee_krw DESC, rental_id;
```

**실행 결과 10-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | row_no | rank_no | dense_no |
|---|---:|---:|---:|---:|
| R02 | 1000 | 1 | 1 | 1 |
| R03 | 1000 | 2 | 1 | 1 |
| R04 | 500 | 3 | 3 | 2 |
| R05 | 0 | 4 | 4 | 3 |

`ROW_NUMBER`의 `ORDER BY`에만 `rental_id`를 더 넣었어요. 동률인데 순서를 정하지 않으면 누가 1번인지 실행할 때마다 바뀔 수 있거든요. [[DB-2부_읽고_쓰는_SQL의_기본기#4.5 순서를 끝까지 정하지 않으면 순서가 없어요|4.5절]]과 같은 이야기예요. 반대로 `RANK`에 `rental_id`를 넣으면 동률이 없어져서 순위의 뜻이 사라져요.

### 10.3 1번만 남기면 그룹별 최신 한 건이에요

"대여소마다 가장 최근 대여 한 건"은 실무에서 가장 자주 만나는 질문이에요.

![[DB-10_1번만_남기기.svg]]

**SQL: 번호를 매긴 다음 1번만 고르기**

```sql
-- [10-03] 공통
WITH ranked AS (
    SELECT station_id, rental_id, rider_id, started_utc, ride_state,
           ROW_NUMBER() OVER (
               PARTITION BY station_id
               ORDER BY started_utc DESC, rental_id DESC) AS row_no
    FROM rental
    WHERE tenant_id = 'A'
)
SELECT station_id, rental_id, rider_id, started_utc, ride_state
FROM ranked
WHERE row_no = 1
ORDER BY station_id;
```

**실행 결과 10-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rental_id | rider_id | started_utc | ride_state |
|---|---|---|---|---|
| S1 | R07 | U1 | 2026-05-18 15:00:00 | CLOSED |
| S2 | R05 | U3 | 2026-05-18 14:59:59 | CLOSED |
| S3 | R06 | U4 | 2026-05-18 06:00:00 | OPEN |

윈도 함수의 결과는 `WHERE`에서 바로 못 쓰니 CTE로 한 겹 감쌌어요. S4는 대여가 없어 나오지 않아요. 필요하면 대여소를 왼쪽에 두고 `LEFT JOIN`해요.

**`GROUP BY`로 하면 안 되나요?** `MAX(started_utc)`로 시각은 구할 수 있지만, 그 시각의 대여 번호와 이용자를 함께 가져오기가 어려워요. `MAX(rental_id)`를 옆에 쓰면 **서로 다른 줄의 최댓값**이 한 줄에 섞여요.

**동률을 어떻게 할지는 업무가 정해요.** "한 건만"이면 `ROW_NUMBER`와 유일한 정렬 끝 값, "가장 최근 시각의 것은 모두"면 `RANK`예요. S1에서 같은 초에 두 건이 시작됐다면 `ROW_NUMBER`는 한 건, `RANK`는 두 건을 돌려줘요.

### 10.4 누적합은 더할 범위를 안 적으면 한꺼번에 뛰어요

시작 시각 순으로 청구액을 쌓았더니 1,000원 다음이 2,000원이 아니라 2,500원이에요. R03과 R04의 시작 시각이 같아서예요.

![[DB-10_RANGE와_ROWS.svg]]

**SQL: 범위를 안 적은 누적합과 적은 누적합**

```sql
-- [10-04] 공통
SELECT rental_id, started_utc, fee_krw,
       SUM(fee_krw) OVER (ORDER BY started_utc) AS running_default,
       SUM(fee_krw) OVER (
           ORDER BY started_utc, rental_id
           ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS running_rows
FROM may18_a
ORDER BY started_utc, rental_id;
```

**실행 결과 10-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc | fee_krw | running_default | running_rows |
|---|---|---:|---:|---:|
| R02 | 2026-05-17 15:00:00 | 1000 | 1000 | 1000 |
| R03 | 2026-05-18 00:00:00 | 1000 | 2500 | 2000 |
| R04 | 2026-05-18 00:00:00 | 500 | 2500 | 2500 |
| R05 | 2026-05-18 14:59:59 | 0 | 2500 | 2500 |

**정확히 말하면** 윈도 함수가 실제로 더하는 줄의 범위를 **프레임**(frame)이라고 해요. `ORDER BY`만 쓰고 프레임을 안 적으면 두 제품 모두 이것이 기본값이에요.

```text
RANGE BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
```

`RANGE`에서 "현재 줄까지"는 **정렬 값이 현재 줄과 같은 줄까지 모두**라는 뜻이에요.

틀린 답은 아니에요. "그 시각까지의 합계"를 묻는다면 `RANGE`가 맞고, "한 건씩 쌓이는 잔액"을 묻는다면 `ROWS`가 맞아요. 문제는 **안 적으면 `RANGE`라는 걸 모르고 쓰는 것**이에요.

#### 자주 쓰는 프레임

| 프레임 | 뜻 | 예 |
|---|---|---|
| `ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW` | 처음부터 지금 줄까지 | 누적합 |
| `ROWS BETWEEN 2 PRECEDING AND CURRENT ROW` | 앞의 두 줄과 지금 줄 | 3줄 이동평균 |
| `ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING` | 구획 전체 | 마지막 값 구하기 |
| `RANGE BETWEEN INTERVAL ...` | 값의 거리로 | 최근 24시간 |

> [!note]- 더 깊이: `RANGE`에 기간을 쓰는 법과 `GROUPS`
> MySQL은 `RANGE BETWEEN INTERVAL 1 DAY PRECEDING AND CURRENT ROW`, PostgreSQL은 `RANGE BETWEEN INTERVAL '1 day' PRECEDING AND CURRENT ROW`예요. PostgreSQL에는 동률 덩어리 단위로 세는 `GROUPS`도 있고, MySQL 8.4에는 없어요.

### 10.5 앞줄과 뒷줄의 값도 가져올 수 있어요

"이 이용자가 지난번 빌린 뒤 몇 분 만에 다시 빌렸나?"는 앞줄의 시각이 필요해요. `LAG`는 구획 안에서 앞줄의 값을, `LEAD`는 뒷줄의 값을 가져와요.

![[DB-10_앞줄과의_간격.svg]]

R01과 R02는 1초 차이라 0분이에요. 첫 줄의 NULL은 "첫 이용"이라는 뜻이니 0으로 바꾸지 않아요.

**SQL: 이용자마다 바로 앞 대여 붙이기**

```sql
-- [10-05] 공통
SELECT rider_id, rental_id, started_utc,
       LAG(rental_id)   OVER w AS prev_rental,
       LAG(started_utc) OVER w AS prev_started
FROM rental
WHERE tenant_id = 'A' AND rider_id IN ('U1', 'U2')
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY rider_id, started_utc, rental_id;
```

**실행 결과 10-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rider_id | rental_id | started_utc | prev_rental | prev_started |
|---|---|---|---|---|
| U1 | R01 | 2026-05-17 14:59:59 | NULL | NULL |
| U1 | R02 | 2026-05-17 15:00:00 | R01 | 2026-05-17 14:59:59 |
| U1 | R04 | 2026-05-18 00:00:00 | R02 | 2026-05-17 15:00:00 |
| U1 | R07 | 2026-05-18 15:00:00 | R04 | 2026-05-18 00:00:00 |
| U2 | R03 | 2026-05-18 00:00:00 | NULL | NULL |

같은 창문을 여러 번 쓸 때 `WINDOW w AS (...)`로 이름을 붙이면 짧아져요.

**동률이면 앞줄이 흔들려요.** 시작 시각이 같은 줄이 있는데 `ORDER BY started_utc`까지만 쓰면 누가 앞인지 정해지지 않아 `LAG`의 값이 바뀔 수 있어요.

#### 간격을 분으로 바꾸는 함수는 제품마다 달라요

**SQL: MySQL은 `TIMESTAMPDIFF`**

```sql
-- [10-06] MySQL
SELECT rental_id,
       TIMESTAMPDIFF(MINUTE,
                     LAG(started_utc) OVER w, started_utc) AS gap_minutes
FROM rental
WHERE tenant_id = 'A' AND rider_id = 'U1'
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY started_utc, rental_id;
```

**SQL: PostgreSQL은 두 시각을 빼고 초로 바꾸기**

```sql
-- [10-07] PostgreSQL
SELECT rental_id,
       FLOOR(EXTRACT(EPOCH FROM started_utc - LAG(started_utc) OVER w)
             / 60) AS gap_minutes
FROM rental
WHERE tenant_id = 'A' AND rider_id = 'U1'
WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
ORDER BY started_utc, rental_id;
```

> [!quote]- 실행 결과: 두 제품 모두 NULL, 0, 540, 900
>
> **실행 결과 10-06** · MySQL 8.4.13에서 직접 실행
>
> | rental_id | gap_minutes |
> |---|---:|
> | R01 | NULL |
> | R02 | 0 |
> | R04 | 540 |
> | R07 | 900 |
>
> **실행 결과 10-07** · PostgreSQL 17.12에서 직접 실행
>
> | rental_id | gap_minutes |
> |---|---:|
> | R01 | NULL |
> | R02 | 0 |
> | R04 | 540 |
> | R07 | 900 |

### 10.6 틀려 보기: LAST_VALUE가 마지막이 아니에요

"대여소마다 가장 비싼 요금과 가장 싼 요금"을 옆에 붙이려고 `FIRST_VALUE`와 `LAST_VALUE`를 썼어요.

![[DB-10_마지막_값의_범위.svg]]

**SQL: 기본 프레임과 끝까지 연 프레임**

```sql
-- [10-08] 공통
SELECT station_id, rental_id, fee_krw,
       FIRST_VALUE(fee_krw) OVER w AS highest,
       LAST_VALUE(fee_krw)  OVER w AS lowest_wrong,
       LAST_VALUE(fee_krw)  OVER (
           PARTITION BY station_id ORDER BY fee_krw DESC, rental_id
           ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING
       ) AS lowest_right
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
WINDOW w AS (PARTITION BY station_id ORDER BY fee_krw DESC, rental_id)
ORDER BY station_id, fee_krw DESC, rental_id;
```

**실행 결과 10-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rental_id | fee_krw | highest | lowest_wrong | lowest_right |
|---|---|---:|---:|---:|---:|
| S1 | R02 | 1000 | 1000 | 1000 | 700 |
| S1 | R03 | 1000 | 1000 | 1000 | 700 |
| S1 | R01 | 900 | 1000 | 900 | 700 |
| S1 | R07 | 700 | 1000 | 700 | 700 |
| S2 | R04 | 500 | 500 | 500 | 0 |
| S2 | R05 | 0 | 500 | 0 | 0 |

기본 프레임이 "처음부터 **지금 줄까지**"라서, 지금까지 본 줄 중 마지막은 늘 자기 자신이에요. `FIRST_VALUE`는 첫 줄이 늘 프레임 안에 있어서 우연히 맞았어요.

고치는 법은 세 가지예요. 프레임을 구획 끝까지 열거나, 정렬을 뒤집어 `FIRST_VALUE`를 쓰거나, 이 경우라면 그냥 `MIN(fee_krw) OVER (PARTITION BY station_id)`가 가장 쉬워요.

### 10.7 실무로 넓히기

- **중복 줄 정리.** 같은 결제가 두 번 저장됐다면 `ROW_NUMBER() OVER (PARTITION BY 업무키 ORDER BY 저장시각, id)`로 번호를 매기고 2번 이상을 지워요. 지우기 전에 2번 이상인 줄을 **먼저 조회해서** 사람이 확인해요. 근본 해결은 유일 제약이에요.
- **페이지마다 전체 건수를 함께 보여 주려고** `COUNT(*) OVER ()`를 붙이는 방법이 있어요. 편하지만 `LIMIT 20`이어도 전체 건수를 세려고 모든 줄을 읽게 돼요. 자세한 비교는 [[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]에 있어요.
- **비용.** 윈도 함수는 구획과 순서대로 정렬해야 해요. 알맞은 인덱스가 있으면 정렬을 줄일 수 있고, 없으면 줄이 많을 때 메모리나 디스크에서 정렬해요. 창문의 정의가 서로 다르면 정렬도 여러 번 할 수 있어요.
- **자바에서 직접 돌리지 않기.** 목록을 가져와 반복문으로 앞줄을 기억하며 계산하면, 페이지 경계에서 앞줄이 없어서 값이 틀려요. DB에서 계산한 다음 자르는 게 안전해요.

### 10.8 직접 해 보기

- **몇 번째 대여, 누적 얼마.** A 지역 전체 대여에서 이용자마다 "몇 번째 대여인지"와 "지금까지의 누적 요금"을 구하세요. 타는 중인 대여의 NULL은 누적에 어떤 영향을 줄까요?
- **비싼 두 건과 비싼 두 종류.** 요금이 가장 비싼 **대여 두 건**과, 가장 비싼 **요금 두 종류**에 해당하는 대여를 각각 구하세요. 대상은 A 지역의 반납한 대여 전체예요. 결과의 줄 수가 다를까요?

> [!success]- 해설: 누적합은 NULL을 건너뛰어요
> 집계 함수는 NULL을 건너뛰니 누적합이 끊기지 않아요. U4는 더할 값이 하나도 없어서 누적도 NULL이에요. 0원으로 보여 줄지는 업무가 정해요.
>
> ```sql
> -- [10-09] 공통
> SELECT rider_id, rental_id, fee_krw,
>        ROW_NUMBER() OVER w AS nth,
>        SUM(fee_krw) OVER (
>            PARTITION BY rider_id ORDER BY started_utc, rental_id
>            ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS running_fee
> FROM rental
> WHERE tenant_id = 'A'
> WINDOW w AS (PARTITION BY rider_id ORDER BY started_utc, rental_id)
> ORDER BY rider_id, nth;
> ```
>
> **실행 결과 10-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | rental_id | fee_krw | nth | running_fee |
> |---|---|---:|---:|---:|
> | U1 | R01 | 900 | 1 | 900 |
> | U1 | R02 | 1000 | 2 | 1900 |
> | U1 | R04 | 500 | 3 | 2400 |
> | U1 | R07 | 700 | 4 | 3100 |
> | U2 | R03 | 1000 | 1 | 1000 |
> | U3 | R05 | 0 | 1 | 0 |
> | U4 | R06 | NULL | 1 | NULL |

> [!success]- 해설: 비싼 두 건은 두 줄, 비싼 두 종류는 세 줄
> 두 건은 R02와 R03(둘 다 1,000원), 두 종류는 1,000원과 900원이라 R01까지 세 건이에요. "상위 2개"라는 말만 듣고는 정할 수 없어요.
>
> ```sql
> -- [10-10] 공통
> WITH ranked AS (
>     SELECT rental_id, fee_krw,
>            ROW_NUMBER() OVER (ORDER BY fee_krw DESC, rental_id) AS row_no,
>            DENSE_RANK() OVER (ORDER BY fee_krw DESC)            AS dense_no
>     FROM rental
>     WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> )
> SELECT rental_id, fee_krw,
>        CASE WHEN row_no   <= 2 THEN 'O' ELSE '-' END AS top2_rows,
>        CASE WHEN dense_no <= 2 THEN 'O' ELSE '-' END AS top2_fees
> FROM ranked
> WHERE row_no <= 2 OR dense_no <= 2
> ORDER BY fee_krw DESC, rental_id;
> ```
>
> **실행 결과 10-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | fee_krw | top2_rows | top2_fees |
> |---|---:|---|---|
> | R02 | 1000 | O | O |
> | R03 | 1000 | O | O |
> | R01 | 900 | - | O |

**맞았는지 판정하는 법.** 순위 문제는 동률이 있는 데이터와, 구획에 줄이 하나뿐인 데이터로 시험해요.

더 풀어 보기: [[DB_연습문제#문제 17. 지금 상태|문제 17]], [[DB_연습문제#문제 18. 몇 번째, 언제 다음으로|문제 18]], [[DB_연습문제#문제 19. 차지하는 비율과 순위|문제 19]]

### 10.9 복습하고 넘어가기

**핵심 세 문장**

1. 윈도 함수는 줄을 합치지 않고, 함께 볼 줄의 범위를 정해 옆 칸에 값을 적어요.
2. 프레임을 안 적으면 `RANGE`라서 동률이 한꺼번에 더해져요. 누적합에는 `ROWS`를 직접 적어요.
3. `ROW_NUMBER`, `LAG`, 누적합의 정렬 끝에는 유일한 값을 붙여요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`PARTITION BY`는 `GROUP BY`와 같다" | 구획만 나눌 뿐 줄은 그대로 남아요 |
| "`LAST_VALUE`는 구획의 마지막 값이다" | 기본 프레임이 지금 줄까지라 자기 값이 나와요 |
| "`RANK() <= 3`이면 세 건이다" | 동률이 있으면 더 많거나, 종류로는 더 적을 수 있어요 |

**면접 질문.** "그룹별 최신 한 건을 구하는 방법과, 동률일 때의 처리를 설명해 주세요." 이어지는 질문: "`ROWS`와 `RANGE`의 결과가 달라지는 데이터를 만들어 보세요." 모범 답변은 [[DB_면접_문제집#면접 10. 그룹별 최신 한 건을 구하는 방법과, 동률일 때의 처리를 설명해 주세요.|면접 10]]에 있어요.

**근거.** 기본 프레임과 `ROWS`·`RANGE`의 정의는 [MySQL 8.4 Window Function Frame Specification](https://dev.mysql.com/doc/refman/8.4/en/window-functions-frames.html)과 [PostgreSQL 17 Window Function Calls](https://www.postgresql.org/docs/17/sql-expressions.html#SYNTAX-WINDOW-FUNCTIONS), 처리 순서는 [PostgreSQL 17 Window Function Processing](https://www.postgresql.org/docs/17/queries-table-expressions.html#QUERIES-WINDOW)에서 확인했어요. MySQL 8.4가 `GROUPS`를 거절하는 것은 직접 실행해서 확인했어요.

**다음 장으로.** 앞줄을 보면 "어제보다 몇 건 늘었나"를 구할 수 있을 것 같아요. 그런데 어제 대여가 한 건도 없었다면 앞줄은 어제가 아니라 그제예요. [[#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?|11장]]에서 날짜를 다뤄요.

---

## 11장. 일별 통계에서 하루가 사라지면 어떻게 할까?

**날짜가 빠짐없이 들어 있는 표를 왼쪽에 두고 이어요. 대여가 없던 날은 묶을 줄이 없어서 통계에 아예 나오지 않거든요.**

![[DB-11_사라진_하루.svg]]

- 날짜로 묶기 전에 **어느 시계의 날짜인지**부터 정해요.
- 빈 날은 저절로 0이 되지 않아요. **달력을 왼쪽에** 둬요.
- 전일 대비와 재방문율은 **어제가 0건일 때**의 정의까지 있어야 숫자가 돼요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-1부_한_행의_의미와_데이터_모델링#2.5 시각은 어느 시계로 적었는지가 먼저예요\|2.5절]]의 시각 타입, [[#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]의 `LEFT JOIN`, [[#10장. 행을 합치지 않고 순위와 누적합을 구하려면?\|10장]]의 `LAG`와 프레임 |
| 끝나면 할 수 있는 일 | 현지 날짜로 묶고, 빈 날을 0으로 채우고, 전일 대비와 재방문율의 정의를 정해서 구해요 |
| 새로 나오는 말 | 달력 테이블, 이동평균, 코호트, 재방문율 |

### 11.1 여러 날의 데이터가 필요해요

지금까지의 데이터는 하루치뿐이라 새 표를 만들어요. 원본 `rental`은 건드리지 않아요. 한 줄은 "반납까지 마친 대여 한 건"이고, 모두 A 지역이에요.

**SQL: 이레 동안의 대여 열한 건**

```sql
-- [11-01] 공통
CREATE TABLE ride_log (
    ride_id     INTEGER     NOT NULL PRIMARY KEY,
    rider_id    VARCHAR(8)  NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL
);
INSERT INTO ride_log (ride_id, rider_id, started_utc) VALUES
    ( 1, 'U1', '2026-05-17 14:59:59'),
    ( 2, 'U1', '2026-05-17 15:00:00'),
    ( 3, 'U2', '2026-05-18 03:00:00'),
    ( 4, 'U3', '2026-05-18 14:59:59'),
    ( 5, 'U1', '2026-05-18 15:00:00'),
    ( 6, 'U2', '2026-05-19 09:00:00'),
    ( 7, 'U4', '2026-05-20 23:00:00'),
    ( 8, 'U1', '2026-05-21 01:00:00'),
    ( 9, 'U3', '2026-05-22 02:00:00'),
    (10, 'U4', '2026-05-22 03:00:00'),
    (11, 'U5', '2026-05-22 16:00:00');
```

### 11.2 어느 시계의 날짜인지에 따라 묶음이 달라져요

![[DB-11_두_시계의_날짜.svg]]

UTC로 묶었다면 20일에 1건이 있었겠지만, 한국 날짜로는 그날 아무도 안 탔어요. `GROUP BY`는 있는 줄만 묶으니 **0건인 날은 묶음 자체가 없어요.**

**SQL: 한국 날짜로 묶기 (MySQL)**

```sql
-- [11-02] MySQL
SELECT CAST(CONVERT_TZ(started_utc, 'UTC', 'Asia/Seoul') AS DATE) AS kst_date,
       COUNT(*) AS ride_count
FROM ride_log
GROUP BY kst_date
ORDER BY kst_date;
```

**실행 결과 11-02** · MySQL 8.4.13에서 직접 실행

| kst_date | ride_count |
|---|---:|
| 2026-05-17 | 1 |
| 2026-05-18 | 3 |
| 2026-05-19 | 2 |
| 2026-05-21 | 2 |
| 2026-05-22 | 2 |
| 2026-05-23 | 1 |

**SQL: 한국 날짜로 묶기 (PostgreSQL)**

```sql
-- [11-03] PostgreSQL
SELECT CAST(started_utc AT TIME ZONE 'UTC'
                        AT TIME ZONE 'Asia/Seoul' AS DATE) AS kst_date,
       COUNT(*) AS ride_count
FROM ride_log
GROUP BY 1
ORDER BY 1;
```

> [!quote]- 실행 결과: PostgreSQL도 같은 여섯 줄
>
> **실행 결과 11-03** · PostgreSQL 17.12에서 직접 실행
>
> | kst_date | ride_count |
> |---|---:|
> | 2026-05-17 | 1 |
> | 2026-05-18 | 3 |
> | 2026-05-19 | 2 |
> | 2026-05-21 | 2 |
> | 2026-05-22 | 2 |
> | 2026-05-23 | 1 |

PostgreSQL의 `AT TIME ZONE`이 두 번 나오는 이유는 이래요. 첫 번째는 "이 벽시계 값은 UTC로 적은 것"이라고 알려 줘서 순간으로 만들고, 두 번째는 그 순간을 서울의 벽시계로 바꿔요. 열이 `TIMESTAMPTZ`라면 두 번째 하나만 쓰면 돼요.

> [!warning] MySQL에서 CONVERT_TZ가 NULL을 돌려준다면
> 시간대 이름을 쓰려면 서버의 시간대 표가 채워져 있어야 해요. Docker 공식 이미지는 채워 주지만, 직접 설치한 서버는 비어 있을 수 있어요. 비어 있으면 오류 없이 **NULL**이 나와서 모든 대여가 "날짜 없음" 한 묶음이 돼요. `mysql_tzinfo_to_sql`로 채우거나, 한국처럼 서머타임이 없는 곳이면 `'+09:00'`을 써요.

### 11.3 달력을 왼쪽에 두면 빈 날이 나와요

**날짜가 다 들어 있는 표**를 **달력 테이블**이라고 해요. [[#8.2 LEFT JOIN은 짝이 없는 왼쪽 줄도 남겨요|8.2절]]에서 대여소를 왼쪽에 둔 것과 같은 방법이에요. 날짜 옆에 그날의 시작과 끝을 UTC로 적어 둬요.

![[DB-11_하루의_시작과_끝.svg]]

`14:59:59`와 `15:00:00`은 1초 차이로 날이 갈려요. 끝 시각과 똑같은 `05-18 15:00:00`은 다음 날이에요.

**SQL: 이레치 달력 만들기 (MySQL)**

```sql
-- [11-04] MySQL
CREATE TABLE calendar_day AS
WITH RECURSIVE d (kst_date) AS (
    SELECT CAST('2026-05-17' AS DATE)
    UNION ALL
    SELECT kst_date + INTERVAL 1 DAY FROM d WHERE kst_date < '2026-05-23'
)
SELECT kst_date,
       CAST(kst_date AS DATETIME) - INTERVAL 9 HOUR AS start_utc,
       CAST(kst_date AS DATETIME)
         + INTERVAL 1 DAY - INTERVAL 9 HOUR         AS end_utc
FROM d;
SELECT kst_date, start_utc, end_utc FROM calendar_day ORDER BY kst_date LIMIT 3;
```

**실행 결과 11-04** · MySQL 8.4.13에서 직접 실행

| kst_date | start_utc | end_utc |
|---|---|---|
| 2026-05-17 | 2026-05-16 15:00:00 | 2026-05-17 15:00:00 |
| 2026-05-18 | 2026-05-17 15:00:00 | 2026-05-18 15:00:00 |
| 2026-05-19 | 2026-05-18 15:00:00 | 2026-05-19 15:00:00 |

> [!quote]- SQL과 결과: PostgreSQL에서 같은 달력 만들기
>
> ```sql
> -- [11-05] PostgreSQL
> CREATE TABLE calendar_day AS
> SELECT CAST(g AS DATE) AS kst_date,
>        CAST(g AS TIMESTAMP)
>          AT TIME ZONE 'Asia/Seoul' AT TIME ZONE 'UTC' AS start_utc,
>        (CAST(g AS TIMESTAMP) + INTERVAL '1 day')
>          AT TIME ZONE 'Asia/Seoul' AT TIME ZONE 'UTC' AS end_utc
> FROM generate_series(TIMESTAMP '2026-05-17', TIMESTAMP '2026-05-23',
>                      INTERVAL '1 day') AS s(g);
> SELECT kst_date, start_utc, end_utc FROM calendar_day ORDER BY kst_date LIMIT 3;
> ```
>
> **실행 결과 11-05** · PostgreSQL 17.12에서 직접 실행
>
> | kst_date | start_utc | end_utc |
> |---|---|---|
> | 2026-05-17 | 2026-05-16 15:00:00 | 2026-05-17 15:00:00 |
> | 2026-05-18 | 2026-05-17 15:00:00 | 2026-05-18 15:00:00 |
> | 2026-05-19 | 2026-05-18 15:00:00 | 2026-05-19 15:00:00 |

**SQL: 달력에 대여를 붙여 날마다 세기** (두 제품에서 똑같아요)

```sql
-- [11-06] 공통
SELECT c.kst_date,
       COUNT(l.ride_id)           AS ride_count,
       COUNT(DISTINCT l.rider_id) AS rider_count
FROM calendar_day AS c
LEFT JOIN ride_log AS l
  ON l.started_utc >= c.start_utc
 AND l.started_utc <  c.end_utc
GROUP BY c.kst_date
ORDER BY c.kst_date;
```

**실행 결과 11-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | ride_count | rider_count |
|---|---:|---:|
| 2026-05-17 | 1 | 1 |
| 2026-05-18 | 3 | 3 |
| 2026-05-19 | 2 | 2 |
| 2026-05-20 | 0 | 0 |
| 2026-05-21 | 2 | 2 |
| 2026-05-22 | 2 | 2 |
| 2026-05-23 | 1 | 1 |

조인 조건이 `=`이 아니라 **구간**이에요. 시각에 함수를 씌우지 않고 원래 값 그대로 비교해서, `started_utc` 인덱스를 쓸 길이 열려 있어요([[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

달력 테이블은 한 번 만들어 몇십 년치를 채워 두고 계속 써요. 공휴일, 요일, 정산 월 같은 열을 붙이면 "평일 평균"도 쉬워져요. 여러 시간대를 다루면 시간대마다 줄을 따로 만들어요.

> [!note] 하루가 24시간이 아닌 곳도 있어요
> 서머타임을 쓰는 지역에서는 하루가 23시간이거나 25시간인 날이 있어요. 뉴욕의 2026년 3월 8일은 23시간이에요. "시작에 24시간을 더해 끝을 구하는" 계산은 그날 틀려요. 현지 날짜에 **하루를 더한 다음** UTC로 바꾸면(PostgreSQL로 달력을 만든 방법) 맞아요. 한국은 지금 서머타임이 없어서 9시간을 빼도 괜찮아요.

### 11.4 어제와 비교하려면 어제가 줄로 있어야 해요

![[DB-11_앞줄이_어제인가.svg]]

달력 없이 앞줄을 보면 **"전일 대비 0%"라는 그럴듯한 거짓말**이 나와요.

**SQL: 달력 위에서 전일 대비 구하기**

```sql
-- [11-07] 공통
WITH daily AS (
    SELECT c.kst_date, COUNT(l.ride_id) AS ride_count
    FROM calendar_day AS c
    LEFT JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
    GROUP BY c.kst_date
)
SELECT kst_date, ride_count,
       LAG(ride_count) OVER w AS prev_count,
       ride_count - LAG(ride_count) OVER w AS diff,
       ROUND(100.0 * (ride_count - LAG(ride_count) OVER w)
             / NULLIF(LAG(ride_count) OVER w, 0), 1) AS change_pct
FROM daily
WINDOW w AS (ORDER BY kst_date)
ORDER BY kst_date;
```

**실행 결과 11-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | ride_count | prev_count | diff | change_pct |
|---|---:|---:|---:|---:|
| 2026-05-17 | 1 | NULL | NULL | NULL |
| 2026-05-18 | 3 | 1 | 2 | 200.0 |
| 2026-05-19 | 2 | 3 | -1 | -33.3 |
| 2026-05-20 | 0 | 2 | -2 | -100.0 |
| 2026-05-21 | 2 | 0 | 2 | NULL |
| 2026-05-22 | 2 | 2 | 0 | 0.0 |
| 2026-05-23 | 1 | 2 | -1 | -50.0 |

증가율의 NULL 두 개는 **까닭이 달라요.**

| 날짜 | 왜 NULL인가 | 화면에는 |
|---|---|---|
| 21일 | 0건에서 2건이 됐으니 몇 % 늘었는지 수학으로 정할 수 없어요 | `-`와 `+2건`을 함께 |
| 17일 | 달력의 첫날이라 어제를 **몰라요** | `-`. 필요하면 하루 앞부터 구한 뒤 바깥에서 잘라요 |

그래서 **정의를 먼저 정해야** 해요. 이 교재의 정의는 "전일이 0건이면 증가율은 표시하지 않고 증가 건수만 보여 준다"예요. "100%로 표시"도 가능한 정의지만, 0에서 1이 된 날과 0에서 1,000이 된 날이 똑같아 보여요.

### 11.5 빈 날을 빼면 이동평균이 부풀려져요

하루하루 들쭉날쭉한 값을 부드럽게 보려고 최근 며칠의 평균을 내요. 21일의 3일 **이동평균**을 두 방법으로 구해요.

![[DB-11_세_줄_평균.svg]]

`ROWS 2 PRECEDING`은 "앞의 두 **줄**"이지 "앞의 이틀"이 아니에요. 빈 날이 줄로 존재할 때만 둘이 같아요.

**SQL: 이동평균의 핵심**

```sql
-- (발췌)
ROUND(AVG(ride_count) OVER (
    ORDER BY kst_date
    ROWS BETWEEN 2 PRECEDING AND CURRENT ROW), 2) AS avg3
```

**실행 결과 11-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | ride_count | avg3 | days_in_window | wrong_avg3 |
|---|---:|---:|---:|---:|
| 2026-05-17 | 1 | 1.00 | 1 | 1.00 |
| 2026-05-18 | 3 | 2.00 | 2 | 2.00 |
| 2026-05-19 | 2 | 2.00 | 3 | 2.00 |
| 2026-05-20 | 0 | 1.67 | 3 | NULL |
| 2026-05-21 | 2 | 1.33 | 3 | 2.33 |
| 2026-05-22 | 2 | 1.33 | 3 | 2.00 |
| 2026-05-23 | 1 | 1.67 | 3 | 1.67 |

> [!quote]- SQL: 두 이동평균을 나란히 구하는 전체 조회
>
> ```sql
> -- [11-08] 공통
> WITH daily AS (
>     SELECT c.kst_date, COUNT(l.ride_id) AS ride_count
>     FROM calendar_day AS c
>     LEFT JOIN ride_log AS l
>       ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
>     GROUP BY c.kst_date
> ),
> only_days_with_rides AS (
>     SELECT kst_date,
>            ROUND(AVG(ride_count) OVER (
>                ORDER BY kst_date
>                ROWS BETWEEN 2 PRECEDING AND CURRENT ROW), 2) AS wrong_avg3
>     FROM daily
>     WHERE ride_count > 0
> )
> SELECT d.kst_date, d.ride_count,
>        ROUND(AVG(d.ride_count) OVER w, 2) AS avg3,
>        COUNT(*) OVER w AS days_in_window,
>        o.wrong_avg3
> FROM daily AS d
> LEFT JOIN only_days_with_rides AS o ON o.kst_date = d.kst_date
> WINDOW w AS (ORDER BY d.kst_date ROWS BETWEEN 2 PRECEDING AND CURRENT ROW)
> ORDER BY d.kst_date;
> ```

처음 이틀은 `days_in_window`가 3이 안 돼요. 데이터가 모자란 날의 평균을 보여 줄지, 비워 둘지도 정해야 해요.

### 11.6 한 달 뒤는 생각보다 애매해요

![[DB-11_한_달_더하기.svg]]

두 제품 모두, 없는 날짜(2월 31일)는 그달의 마지막 날로 당겨요. 이용권의 만료일을 "직전 만료일 + 1개월"로 구하면 31일 가입자의 만료일이 28일로 굳어 버려요. **최초 시작일에서 N개월을 더하는** 방식이 안전해요.

**SQL: 말일과 윤일에 한 달, 두 달, 한 해 더하기**

```sql
-- [11-09] 공통
SELECT CAST(CAST('2026-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
           AS jan31_plus_1m,
       CAST(CAST('2028-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
           AS leap_jan31_plus_1m,
       CAST(CAST('2028-02-29' AS DATE) + INTERVAL '1' YEAR AS DATE)
           AS leap_day_plus_1y,
       CAST(CAST(CAST('2026-01-31' AS DATE) + INTERVAL '1' MONTH AS DATE)
            + INTERVAL '1' MONTH AS DATE)
           AS plus_1m_twice,
       CAST(CAST('2026-01-31' AS DATE) + INTERVAL '2' MONTH AS DATE)
           AS plus_2m;
```

**실행 결과 11-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| jan31_plus_1m | leap_jan31_plus_1m | leap_day_plus_1y | plus_1m_twice | plus_2m |
|---|---|---|---|---|
| 2026-02-28 | 2028-02-29 | 2029-02-28 | 2026-03-28 | 2026-03-31 |

월별 집계의 경계는 [[DB-2부_읽고_쓰는_SQL의_기본기#4.3 조건은 말로 풀어 보고 괄호로 묶어요|4.3절]]과 똑같이 반개방으로 써요. "5월"은 `>= 5월 1일 0시`이고 `< 6월 1일 0시`예요. 말일이 며칠인지 신경 쓸 필요가 없어져요. UTC로 저장했다면 두 경계를 각각 9시간 앞으로 당기고요.

### 11.7 재방문율은 정의가 먼저예요

"재방문율이 몇 %예요?"는 정의가 없으면 답할 수 없는 대표적인 질문이에요. 이렇게 정해 봐요.

> 어떤 날 이용한 사람 가운데, **바로 다음 날** 다시 이용한 사람의 비율. 날짜는 한국 날짜이고, 하루에 여러 번 타도 한 명으로 센다.

![[DB-11_누가_언제_왔나.svg]]

사람과 날짜의 짝으로 먼저 접고, 하루 뒤의 자신과 이어요.

**SQL: 다음 날 다시 온 사람의 비율**

```sql
-- [11-10] 공통
WITH visit AS (          -- 한 줄 = 이용자 한 명이 하루에 한 번이라도 이용한 사실
    SELECT DISTINCT c.kst_date, l.rider_id
    FROM calendar_day AS c
    JOIN ride_log AS l
      ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
)
SELECT v.kst_date,
       COUNT(*)              AS riders,
       COUNT(n.rider_id)     AS came_next_day,
       ROUND(100.0 * COUNT(n.rider_id) / NULLIF(COUNT(*), 0), 1) AS next_day_pct
FROM visit AS v
LEFT JOIN visit AS n
  ON n.rider_id = v.rider_id
 AND n.kst_date = CAST(v.kst_date + INTERVAL '1' DAY AS DATE)
GROUP BY v.kst_date
ORDER BY v.kst_date;
```

**실행 결과 11-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | riders | came_next_day | next_day_pct |
|---|---:|---:|---:|
| 2026-05-17 | 1 | 1 | 100.0 |
| 2026-05-18 | 3 | 2 | 66.7 |
| 2026-05-19 | 2 | 0 | 0.0 |
| 2026-05-21 | 2 | 1 | 50.0 |
| 2026-05-22 | 2 | 0 | 0.0 |
| 2026-05-23 | 1 | 0 | 0.0 |

- **20일은 줄이 없는 게 맞아요.** 아무도 안 와서 분모가 0이라 비율이 정의되지 않아요.
- **마지막 날의 0%는 조심해요.** 24일이 **아직 오지 않았을 뿐**일 수 있어요. 관찰이 끝나지 않은 날은 화면에서 빼요.

#### 같은 날 시작한 사람끼리 묶어 보기

**코호트**(cohort)는 같은 때에 시작한 사람들의 묶음이에요. "첫 이용 날짜가 같은 사람들이 며칠 뒤까지 남아 있나"를 봐요.

**실행 결과 11-11** · MySQL 8.4.13에서 직접 실행

| cohort_date | cohort_size | day1 | within_4_days |
|---|---:|---:|---:|
| 2026-05-17 | 1 | 1 | 1 |
| 2026-05-18 | 2 | 1 | 2 |
| 2026-05-21 | 1 | 1 | 1 |
| 2026-05-23 | 1 | 0 | 0 |

18일에 처음 온 사람은 U2와 U3이에요. 다음 날 온 사람은 U2 한 명이고, 나흘 안에는 U3도 22일에 왔으니 두 명이에요. "1일 차 재방문율 50%"와 "4일 이내 재방문율 100%"는 **둘 다 맞는 말**이에요. 숫자를 비교하기 전에 정의부터 비교해요.

> [!quote]- SQL: 코호트를 구하는 MySQL과 PostgreSQL 조회
>
> ```sql
> -- [11-11] MySQL
> WITH visit AS (
>     SELECT DISTINCT c.kst_date, l.rider_id
>     FROM calendar_day AS c
>     JOIN ride_log AS l
>       ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
> ),
> first_visit AS (
>     SELECT rider_id, MIN(kst_date) AS cohort_date FROM visit GROUP BY rider_id
> ),
> gap AS (
>     SELECT f.cohort_date, v.rider_id,
>            DATEDIFF(v.kst_date, f.cohort_date) AS days_after
>     FROM first_visit AS f
>     JOIN visit AS v ON v.rider_id = f.rider_id
> )
> SELECT cohort_date,
>        COUNT(DISTINCT rider_id) AS cohort_size,
>        COUNT(DISTINCT CASE WHEN days_after = 1
>                            THEN rider_id END) AS day1,
>        COUNT(DISTINCT CASE WHEN days_after BETWEEN 1 AND 4
>                            THEN rider_id END) AS within_4_days
> FROM gap
> GROUP BY cohort_date
> ORDER BY cohort_date;
> ```
>
> ```sql
> -- [11-12] PostgreSQL
> WITH visit AS (
>     SELECT DISTINCT c.kst_date, l.rider_id
>     FROM calendar_day AS c
>     JOIN ride_log AS l
>       ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
> ),
> first_visit AS (
>     SELECT rider_id, MIN(kst_date) AS cohort_date FROM visit GROUP BY rider_id
> ),
> gap AS (
>     SELECT f.cohort_date, v.rider_id,
>            v.kst_date - f.cohort_date AS days_after
>     FROM first_visit AS f
>     JOIN visit AS v ON v.rider_id = f.rider_id
> )
> SELECT cohort_date,
>        COUNT(DISTINCT rider_id) AS cohort_size,
>        COUNT(DISTINCT rider_id) FILTER (WHERE days_after = 1) AS day1,
>        COUNT(DISTINCT rider_id)
>            FILTER (WHERE days_after BETWEEN 1 AND 4) AS within_4_days
> FROM gap
> GROUP BY cohort_date
> ORDER BY cohort_date;
> ```
>
> **실행 결과 11-12** · PostgreSQL 17.12에서 직접 실행
>
> | cohort_date | cohort_size | day1 | within_4_days |
> |---|---:|---:|---:|
> | 2026-05-17 | 1 | 1 | 1 |
> | 2026-05-18 | 2 | 1 | 2 |
> | 2026-05-21 | 1 | 1 | 1 |
> | 2026-05-23 | 1 | 0 | 0 |

첫 이용일은 **보고 있는 데이터 안에서의** 첫날이에요. U1이 16일에도 탔는데 데이터를 17일부터 가져왔다면 U1의 코호트는 틀려요.

### 11.8 실무로 넓히기

- **"오늘"은 누가 정하나요?** `CURRENT_DATE`는 세션 시간대의 오늘이에요. 서버가 UTC면 한국의 아침 9시까지는 어제예요. 자바에서 `LocalDate.now(ZoneId.of("Asia/Seoul"))`로 정하고 UTC 경계를 계산해 파라미터로 넘기면 시험하기도 쉬워요.
- **늦게 도착하는 데이터.** 통신이 끊겼던 자전거의 기록이 이틀 뒤에 올라오면 이미 만든 18일 통계가 바뀌어야 해요. "최근 3일은 매일 다시 계산한다"처럼 재집계 범위를 정해요. [[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]에서 만들어요.
- **그래프의 0과 빈칸은 달라요.** 0은 "없었다", 빈칸은 "모른다"예요. 수집 장애로 데이터가 없는 날을 0으로 그리면 사고를 숨기는 셈이에요. 달력에 수집 상태 열을 두는 팀도 있어요.

### 11.9 직접 해 보기

- **달력으로 일별 청구액.** 달력 테이블을 써서 A 지역의 `rental`로 5월 17일부터 19일까지 "일별 시작 건수(타는 중 포함), 청구액"을 구하세요. 한국 날짜 기준이에요. 19일에는 무엇이 잡혀야 할까요?
- **가장 긴 연속 이용.** 이용자마다 이용한 날이 며칠 연속인지 가장 긴 기록을 구해 보세요. 힌트: 연속된 날짜에서 순번을 빼면 같은 값이 나와요.

> [!success]- 해설: 달력으로 일별 청구액은 900원, 2,500원, 700원
> 17일에 R01, 18일에 R02부터 R06까지 다섯 건, 19일에 R07이에요. R06은 요금이 NULL이라 청구액에는 안 들어가요.
>
> ```sql
> -- [11-13] 공통
> SELECT c.kst_date, COUNT(r.rental_id) AS started_count,
>        COALESCE(SUM(r.fee_krw), 0) AS billed_krw
> FROM calendar_day AS c
> LEFT JOIN rental AS r
>   ON r.tenant_id = 'A'
>  AND r.started_utc >= c.start_utc AND r.started_utc < c.end_utc
> WHERE c.kst_date BETWEEN '2026-05-17' AND '2026-05-19'
> GROUP BY c.kst_date
> ORDER BY c.kst_date;
> ```
>
> **실행 결과 11-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | kst_date | started_count | billed_krw |
> |---|---:|---:|
> | 2026-05-17 | 1 | 900 |
> | 2026-05-18 | 5 | 2500 |
> | 2026-05-19 | 1 | 700 |
>
> 지역 조건을 `WHERE`에 두면 대여가 없는 날이 사라져요. 날짜 열은 시각이 없는 `DATE`라서 `BETWEEN`을 써도 경계 문제가 없어요.

> [!success]- 해설: 가장 긴 연속 이용은 U1의 3일
> 17, 18, 19일에서 순번 1, 2, 3을 빼면 모두 16일이 돼요. 하루가 비면 값이 달라져요. 이 값이 같은 줄끼리 묶어 세면 연속 일수예요.
>
> ```sql
> -- [11-14] MySQL
> WITH visit AS (
>     SELECT DISTINCT c.kst_date, l.rider_id
>     FROM calendar_day AS c
>     JOIN ride_log AS l
>       ON l.started_utc >= c.start_utc AND l.started_utc < c.end_utc
> ),
> numbered AS (
>     SELECT rider_id, kst_date,
>            kst_date - INTERVAL ROW_NUMBER() OVER (
>                PARTITION BY rider_id ORDER BY kst_date) DAY AS island
>     FROM visit
> ),
> streak AS (
>     SELECT rider_id, island, COUNT(*) AS days
>     FROM numbered GROUP BY rider_id, island
> )
> SELECT rider_id, MAX(days) AS longest_streak
> FROM streak GROUP BY rider_id ORDER BY rider_id;
> ```
>
> **실행 결과 11-14** · MySQL 8.4.13에서 직접 실행
>
> | rider_id | longest_streak |
> |---|---:|
> | U1 | 3 |
> | U2 | 2 |
> | U3 | 1 |
> | U4 | 2 |
> | U5 | 1 |
>
> PostgreSQL에서는 `kst_date - CAST(ROW_NUMBER() OVER (...) AS INTEGER)`라고 써요. 날짜에서 정수를 빼면 날짜가 되거든요. U4는 21일과 22일에 이용해서 2일 연속이에요. 7번 대여를 UTC로 20일에 넣었다면 20일과 22일이 되어 1일로 틀려요.

**맞았는지 판정하는 법.** 날짜 문제는 자정 1초 전, 자정 정각, 월말, 빈 날 네 가지를 넣어 시험해요.

더 풀어 보기: [[DB_연습문제#문제 04. 한국 시각의 하루|문제 04]], [[DB_연습문제#문제 21. 빈 날에도 이어지는 누적|문제 21]], [[DB_연습문제#문제 24. 이어진 고장 구간|문제 24]]

### 11.10 복습하고 넘어가기

**핵심 세 문장**

1. 날짜로 묶기 전에 어느 시계의 날짜인지 정하고, 경계는 시작 이상, 끝 미만으로 써요.
2. 0건인 날은 저절로 나오지 않아요. 달력을 왼쪽에 두고 이어요.
3. 전일 대비, 재방문율은 분모가 0일 때와 관찰이 끝나지 않은 날의 정의까지 정해야 숫자가 돼요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`LAG`는 어제 값이다" | 앞줄의 값이에요. 빈 날이 줄로 있어야 어제가 돼요 |
| "7일 평균은 `ROWS 6 PRECEDING`이면 된다" | 날마다 정확히 한 줄이 있을 때만 맞아요 |
| "하루는 24시간이다" | 서머타임이 있는 지역에서는 23시간, 25시간인 날이 있어요 |

**면접 질문.** "일별 통계에서 데이터가 없는 날을 0으로 보여 주려면 어떻게 하나요?" 이어지는 질문: "그 0이 '이용이 없었다'인지 '수집이 안 됐다'인지 어떻게 구분하나요?" 모범 답변은 [[DB_면접_문제집#면접 11. 일별 통계에서 데이터가 없는 날을 0으로 보여 주려면 어떻게 하나요?|면접 11]]에 있어요.

**근거.** 시간대 변환은 [MySQL 8.4 CONVERT_TZ()](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-functions.html#function_convert-tz)와 [MySQL 8.4 Time Zone Support](https://dev.mysql.com/doc/refman/8.4/en/time-zone-support.html), [PostgreSQL 17 AT TIME ZONE](https://www.postgresql.org/docs/17/functions-datetime.html#FUNCTIONS-DATETIME-ZONECONVERT), 날짜 생성은 [PostgreSQL 17 Set Returning Functions](https://www.postgresql.org/docs/17/functions-srf.html)에서 확인했어요. 재방문율과 전일 대비의 정의는 이 교재가 수업을 위해 고른 업무 규칙이에요.

**다음 부로.** 여기까지가 "맞는 답을 얻는 법"이었어요. 이제 데이터베이스가 그 답을 **어떻게** 만들어 내는지 들여다볼 차례예요. 4부의 [[DB-4부_SQL_아래에서_일어나는_일#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?|12장]]에서 `SELECT` 한 줄을 따라 서버 안으로 들어가요.
