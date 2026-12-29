---
title: 2부. 읽고 쓰는 SQL의 기본기
tags: [database]
part: 2
checked: 2026-12-23
---

# 2부. 읽고 쓰는 SQL의 기본기

1부에서 표를 만들고 지키는 법을 배웠어요. 2부에서는 **표 하나**를 정확하게 다뤄요. 원하는 줄을 고르고(04장), 값이 없는 칸을 조심하고(05장), 줄을 바꾸고(06장), 여러 줄을 하나로 합쳐요(07장). 여러 표를 잇는 일은 3부에서 해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#04장. 원하는 행만 정확하게 고르는 법은?\|04장]] | 원하는 행만 정확하게 고르는 법은? | 조건을 말로 풀고, 실행할 때마다 순서가 같은 목록을 만들어요 |
| [[#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]] | NULL은 0이나 빈 문자열과 무엇이 다를까? | '모름'이 섞인 조건과 합계의 결과를 예측해요 |
| [[#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06장]] | 한 번의 저장 요청은 어떤 행을 바꿀까? | 바꾸기 전에 확인하고, 바뀐 건수로 성공을 판정하고, 되돌려요 |
| [[#07장. 대여 건수와 이용자 수가 왜 다를까?\|07장]] | 대여 건수와 이용자 수가 왜 다를까? | 더해도 되는 숫자와 더하면 안 되는 숫자를 구분해요 |

이 부만 따로 읽는다면 [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?|00장]]의 0.4절에서 실습 DB를 켜고, 표 세 개(`station`, `rental`, `payment_attempt`)를 한 번씩 훑어보고 오세요.

---

## 04장. 원하는 행만 정확하게 고르는 법은?

**같은 시각에 시작한 대여가 둘이라서예요. 순서를 정하는 값이 같으면 누가 먼저인지 약속이 없고, 데이터베이스가 그때그때 달리 내놓을 수 있어요.**

![[DB-04_동률의_순서.svg]]

- 순서는 **끝까지** 정해요. 마지막에는 겹치지 않는 값을 붙여요.
- "그리고"와 "또는"이 섞이면 **괄호로** 묶어요.
- 기간은 **시작은 넣고 끝은 빼요.** 그래야 하루가 겹치지도 비지도 않아요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?\|00장]]의 `SELECT`, `WHERE` 맛보기 |
| 끝나면 할 수 있는 일 | 조건을 괄호까지 정확하게 쓰고, 같은 시각의 두 건도 늘 같은 순서로 나오는 목록을 만들어요 |
| 새로 나오는 말 | 술어, 연산자 우선순위, 논리적 처리 순서, 동률 |

### 4.1 쓸 때는 SELECT부터, 읽을 때는 FROM부터

![[DB-04_읽는_차례.svg]]

이것을 **논리적 처리 순서**라고 해요. 표를 정하고, 줄을 거르고, 칸을 만들고, 줄을 세우고, 앞에서 자르는 차례예요. (묶어서 세는 `GROUP BY`와 `HAVING`은 `WHERE`와 `SELECT` 사이에 들어가요. [[#07장. 대여 건수와 이용자 수가 왜 다를까?|07장]])

차례를 알면 이런 오류가 이해돼요.

**SQL: 방금 붙인 이름으로 거르기**

```sql
-- [04-01] 공통 (오류 예상)
SELECT rental_id, fee_krw * 2 AS double_fee
FROM rental
WHERE double_fee > 1500;
```

**실행 결과 04-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1054 (42S22): Unknown column 'double_fee' in 'where clause'
PostgreSQL ERROR:  column "double_fee" does not exist
           (SQLSTATE 42703)
```

`WHERE`를 처리할 때는 아직 `SELECT`가 이름을 붙이기 전이에요. `WHERE fee_krw * 2 > 1500`이라고 다시 적어요. `ORDER BY`는 `SELECT` 뒤라서 별칭을 쓸 수 있어요.

**정확히 말하면** 이건 **이해를 위한 순서**예요. 결과만 같으면 데이터베이스는 인덱스로 정렬을 건너뛰거나 다섯 줄을 찾자마자 멈춰요. 그래서 이 교재는 **작성 순서**, **논리적 처리 순서**, **물리적 실행 순서**를 나눠서 말해요. 실제로 어떻게 했는지는 실행 계획으로 봐요([[DB-4부_SQL_아래에서_일어나는_일#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?|12장]], [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?|16장]]).

### 4.2 칸에는 계산식과 갈림길도 쓸 수 있어요

![[DB-04_처음_참에서_멈춰요.svg]]

`CASE`의 순서를 바꾸면 '무료'는 영영 나오지 않아요. 모든 조건이 거짓이고 `ELSE`도 없으면 NULL이에요. 결과의 칸 이름은 `AS`로 붙여요.

**SQL: 요금을 십 원 단위로 자르고, 구간 이름 붙이기**

```sql
-- [04-02] 공통
SELECT rental_id,
       fee_krw,
       fee_krw / 10 * 10 AS fee_floor10,
       CASE
           WHEN fee_krw = 0    THEN '무료'
           WHEN fee_krw < 1000 THEN '1,000원 미만'
           ELSE '1,000원 이상'
       END AS fee_band
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
ORDER BY rental_id;
```

**실행 결과 04-02** · MySQL 8.4.13에서 직접 실행

| rental_id | fee_krw | fee_floor10 | fee_band |
|---|---:|---:|---|
| R01 | 900 | 900.0000 | 1,000원 미만 |
| R02 | 1000 | 1000.0000 | 1,000원 이상 |
| R03 | 1000 | 1000.0000 | 1,000원 이상 |
| R04 | 500 | 500.0000 | 1,000원 미만 |
| R05 | 0 | 0.0000 | 무료 |
| R07 | 700 | 700.0000 | 1,000원 미만 |

**`fee_floor10`은 두 제품이 달라요.** 정수끼리 나누면 PostgreSQL은 몫만 남겨서([[DB-1부_한_행의_의미와_데이터_모델링#2.2 돈은 딱 떨어지는 자료형에 담아요|2.2절]]) 요금이 905원이라면 PostgreSQL은 900, MySQL은 905.0000이에요. 십 원 미만을 버리려면 두 제품 모두에서 뜻이 분명한 `FLOOR(fee_krw / 10.0) * 10`을 써요.

> [!quote]- PostgreSQL에서 실행한 결과
>
> **실행 결과 04-02** · PostgreSQL 17.12에서 직접 실행
>
> | rental_id | fee_krw | fee_floor10 | fee_band |
> |---|---:|---:|---|
> | R01 | 900 | 900 | 1,000원 미만 |
> | R02 | 1000 | 1000 | 1,000원 이상 |
> | R03 | 1000 | 1000 | 1,000원 이상 |
> | R04 | 500 | 500 | 1,000원 미만 |
> | R05 | 0 | 0 | 무료 |
> | R07 | 700 | 700 | 1,000원 미만 |

> [!tip] `SELECT *`는 훑어볼 때만
> 서버 코드에서는 필요한 열을 적어요. 표에 큰 열이 추가되면 아무도 고치지 않은 조회가 느려지고, 주민번호 같은 열이 응답에 섞여 나갈 수 있어요. 필요한 열만 읽으면 인덱스만 보고 답하는 빠른 길([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]])도 열려요.

### 4.3 조건은 말로 풀어 보고 괄호로 묶어요

줄마다 참인지 거짓인지 답하는 식을 **술어**(predicate)라고 해요.

| 쓰는 법 | 읽는 법 | 조심할 점 |
|---|---|---|
| `fee_krw = 500`, `<>`, `<`, `>=` | 같다, 다르다, 작다, 크거나 같다 | `<>`는 NULL인 줄을 찾지 못해요 ([[#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]]) |
| `station_id IN ('S1', 'S2')` | 목록 안에 있다 | `OR`를 짧게 쓴 거예요 |
| `fee_krw BETWEEN 500 AND 1000` | 500 이상 1000 **이하** | 양 끝을 모두 포함해요 |
| `name_ko LIKE '가람%'` | '가람'으로 시작한다 | `%`는 아무 글자 0개 이상, `_`는 정확히 한 글자 |
| `NOT`, `AND`, `OR` | 아니다, 그리고, 또는 | `NOT` → `AND` → `OR` 순서로 묶여요 |

#### AND가 OR보다 먼저 묶여요

"S1이나 S2에서 출발해서 반납까지 마친 A 지역의 대여"를 말하는 순서대로 적으면 B 지역의 대여가 섞여요.

![[DB-04_괄호가_없으면.svg]]

**SQL: 괄호를 빠뜨린 조건**

```sql
-- [04-03] 공통
SELECT tenant_id, rental_id, station_id, ride_state
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND station_id = 'S2'
   OR station_id = 'S1'
ORDER BY tenant_id, rental_id;
```

**실행 결과 04-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | rental_id | station_id | ride_state |
|---|---|---|---|
| A | R01 | S1 | CLOSED |
| A | R02 | S1 | CLOSED |
| A | R03 | S1 | CLOSED |
| A | R04 | S2 | CLOSED |
| A | R05 | S2 | CLOSED |
| A | R07 | S1 | CLOSED |
| B | R02 | S1 | CLOSED |

**다른 지역의 데이터가 새어 나가는 사고가 이 괄호 하나에서 시작돼요.** 우선순위를 외웠더라도 `AND`와 `OR`가 함께 나오면 읽는 사람을 위해 괄호를 써요.

> [!quote]- `IN`으로 묶어 고친 SQL과 결과: A 지역 여섯 줄
>
> ```sql
> -- [04-04] 공통
> SELECT tenant_id, rental_id, station_id, ride_state
> FROM rental
> WHERE tenant_id = 'A'
>   AND ride_state = 'CLOSED'
>   AND station_id IN ('S1', 'S2')
> ORDER BY tenant_id, rental_id;
> ```
>
> **실행 결과 04-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | rental_id | station_id | ride_state |
> |---|---|---|---|
> | A | R01 | S1 | CLOSED |
> | A | R02 | S1 | CLOSED |
> | A | R03 | S1 | CLOSED |
> | A | R04 | S2 | CLOSED |
> | A | R05 | S2 | CLOSED |
> | A | R07 | S1 | CLOSED |

#### 기간에 BETWEEN을 쓰면 다음 날이 들어와요

![[DB-04_끝을_포함하면.svg]]

끝을 `14:59:59`로 줄이면 이번에는 14시 59분 59.5초 같은 값이 빠져요. 그래서 **시작은 포함(`>=`), 끝은 제외(`<`)로** 적어요. 이런 구간을 반개방 구간이라고 해요. 오늘의 끝과 내일의 시작이 같은 숫자라서 겹치지도 비지도 않아요.

> [!quote]- `BETWEEN`으로 찾은 SQL과 결과: R07이 들어온 여섯 줄
>
> ```sql
> -- [04-05] 공통
> SELECT rental_id, started_utc
> FROM rental
> WHERE tenant_id = 'A'
>   AND started_utc BETWEEN '2026-05-17 15:00:00' AND '2026-05-18 15:00:00'
> ORDER BY started_utc, rental_id;
> ```
>
> **실행 결과 04-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R02 | 2026-05-17 15:00:00 |
> | R03 | 2026-05-18 00:00:00 |
> | R04 | 2026-05-18 00:00:00 |
> | R06 | 2026-05-18 06:00:00 |
> | R05 | 2026-05-18 14:59:59 |
> | R07 | 2026-05-18 15:00:00 |

#### 글자 찾기도 정렬 규칙을 따라요

**SQL: 소문자 `r`로 대여 번호 찾기**

```sql
-- [04-06] 공통
SELECT rental_id FROM rental
WHERE tenant_id = 'A' AND rental_id LIKE 'r0_'
ORDER BY rental_id;
```

MySQL은 R01부터 R07까지 **7줄**, PostgreSQL은 **0줄**이에요. MySQL의 기본 정렬 규칙은 대소문자를 무시해요([[DB-1부_한_행의_의미와_데이터_모델링#2.3 글자는 저장하는 규칙과 비교하는 규칙이 따로 있어요|2.3절]]). PostgreSQL에서 무시하고 찾으려면 `ILIKE`를 써요.

**검색어에 `%`나 `_`가 들어올 때**도 조심해요. "50%"를 그대로 넣으면 "50으로 시작하는 모든 것"을 찾아요. 글자 그대로 찾으려면 `LIKE '50!%%' ESCAPE '!'`처럼 앞에 탈출 문자를 붙여요.

> [!quote]- 소문자로 찾은 결과 원본
>
> **실행 결과 04-06** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | rental_id |
> |---|
> | R01 |
> | R02 |
> | R03 |
> | R04 |
> | R05 |
> | R06 |
> | R07 |
>
> PostgreSQL 17.12
>
> ```text
> (결과 0행)
> ```

### 4.4 DISTINCT는 줄 전체가 같을 때만 지워요

![[DB-04_줄_전체가_같아야.svg]]

`SELECT DISTINCT (rider_id), station_id`처럼 괄호를 쳐도 이용자만 골라 주지 않아요. "이용자마다 한 줄, 대여소는 아무거나"가 필요하다면 **어느 대여소를 고를지 먼저** 정해야 해요. 순위를 매겨 하나를 고르는 방법은 [[DB-3부_여러_테이블에서_정확한_답_구하기#10장. 행을 합치지 않고 순위와 누적합을 구하려면?|10장]]에 있어요.

> [!quote]- 중복을 지운 SQL과 결과
>
> ```sql
> -- [04-07] 공통
> SELECT DISTINCT rider_id FROM rental WHERE tenant_id = 'A' ORDER BY rider_id;
>
> SELECT DISTINCT rider_id, station_id FROM rental WHERE tenant_id = 'A' ORDER BY rider_id, station_id;
> ```
>
> **실행 결과 04-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id |
> |---|
> | U1 |
> | U2 |
> | U3 |
> | U4 |
>
> | rider_id | station_id |
> |---|---|
> | U1 | S1 |
> | U1 | S2 |
> | U2 | S1 |
> | U3 | S2 |
> | U4 | S3 |

### 4.5 순서를 끝까지 정하지 않으면 순서가 없어요

정렬 기준이 같은 줄을 **동률**(tie)이라고 해요. R03과 R04는 시작 시각이 똑같아요.

**SQL: 최근 대여부터, 같으면 대여 번호로**

```sql
-- [04-08] 공통
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY started_utc DESC, rental_id DESC;
```

**실행 결과 04-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc |
|---|---|
| R05 | 2026-05-18 14:59:59 |
| R04 | 2026-05-18 00:00:00 |
| R03 | 2026-05-18 00:00:00 |
| R02 | 2026-05-17 15:00:00 |

`ORDER BY started_utc DESC`까지만 썼다면 둘 중 누가 먼저인지 정해지지 않아요. 인덱스가 생기거나 데이터가 늘어 데이터베이스가 다른 방법을 고르면 순서가 바뀌어요. **맨 끝에 유일한 값**을 붙이면 어떤 두 줄도 완전한 동률이 될 수 없어요. 여기서는 `rental_id`가 A 지역 안에서 유일해요.

목록을 페이지로 나누는 순간 이 차이는 "같은 대여가 두 페이지에 나온다"나 "어느 페이지에도 안 나온다"는 버그가 돼요. 직접 보는 곳은 [[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]이에요.

> [!note] 몇 줄만 가져올 때도 순서부터
> `LIMIT 2`는 앞에서 두 줄이에요. 두 제품 모두 써요. 순서가 없는데 "앞의 두 줄"이라는 말은 뜻이 없으니 반드시 `ORDER BY`와 함께 써요.

#### NULL의 자리는 제품마다 달라요

![[DB-04_NULL의_자리.svg]]

| 원하는 것 | PostgreSQL | MySQL 8.4 |
|---|---|---|
| NULL을 앞으로 | `ORDER BY fee_krw NULLS FIRST` | 기본 동작 |
| NULL을 뒤로 | 기본 동작 | `ORDER BY fee_krw IS NULL, fee_krw` |

"NULL인지"를 먼저 정렬하는 방법(`fee_krw IS NULL, fee_krw`)은 두 제품에서 모두 NULL을 뒤로 보내요.

> [!quote]- 요금순으로 세운 SQL과 결과
>
> ```sql
> -- [04-09] 공통
> SELECT rental_id, fee_krw
> FROM rental
> WHERE tenant_id = 'A' AND station_id IN ('S2', 'S3')
> ORDER BY fee_krw, rental_id;
> ```
>
> **실행 결과 04-09** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | rental_id | fee_krw |
> |---|---:|
> | R06 | NULL |
> | R05 | 0 |
> | R04 | 500 |
>
> PostgreSQL 17.12
>
> | rental_id | fee_krw |
> |---|---:|
> | R05 | 0 |
> | R04 | 500 |
> | R06 | NULL |

### 4.6 날짜를 떼기 전에 어느 시계인지 정해요

글자로 받은 값을 숫자나 날짜로 바꿀 때 `CAST(값 AS 타입)`을 써요.

![[DB-04_날짜만_떼면.svg]]

**SQL: UTC로 저장된 시각에서 날짜만 떼기**

```sql
-- [04-10] 공통
SELECT rental_id,
       started_utc,
       CAST(started_utc AS DATE) AS date_in_utc
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R02', 'R03')
ORDER BY rental_id;
```

**실행 결과 04-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc | date_in_utc |
|---|---|---|
| R02 | 2026-05-17 15:00:00 | 2026-05-17 |
| R03 | 2026-05-18 00:00:00 | 2026-05-18 |

R02는 한국의 5월 18일 대여인데 5월 17일이 됐어요. 한국 날짜로 바꾸는 방법은 [[DB-3부_여러_테이블에서_정확한_답_구하기#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?|11장]]에 있어요.

바꿀 수 없는 글자를 주면 PostgreSQL은 오류를 내고, MySQL의 `CAST('12abc' AS SIGNED)`는 경고와 함께 12를 돌려줘요. 글자 '7번'이 숫자 7이 됐던 것과 같은 **조용히 바꾸기**예요([[DB-1부_한_행의_의미와_데이터_모델링#2.7 틀려 보기 글자 칸을 숫자로 찾으면|2.7절]]).

### 4.7 틀려 보기: 잘 도는 것 같은 SQL 세 개

| 잘못된 SQL | 언제 드러나나 | 고친 것 |
|---|---|---|
| `... LIMIT 20` (정렬 없음) | 새로고침했더니 목록이 바뀜 | `ORDER BY started_utc DESC, rental_id DESC LIMIT 20` |
| `WHERE tenant_id = 'A' AND a OR b` | 다른 지역 데이터가 보임 | `WHERE tenant_id = 'A' AND (a OR b)` |
| `WHERE CAST(started_utc AS DATE) = '2026-05-18'` | 한국 새벽 0~9시 대여가 전날로 셈 | 시작 이상, 끝 미만의 UTC 구간 |

날짜를 `CAST`로 떼는 SQL은 날짜도 틀리고, 모든 줄을 바꿔야 해서 인덱스도 잘 못 써요. 정확성과 속도를 함께 잃어요(속도는 [[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

### 4.8 실무로 넓히기

- **검색 조건이 있기도 하고 없기도 할 때.** 문자열을 이어 붙여 SQL을 만들면 `WHERE` 뒤가 비거나 따옴표가 어긋나고, 공격자가 SQL을 끼워 넣을 수 있어요. MyBatis의 `<where>`, `<if>`나 QueryDSL처럼 조건을 조립해 주는 도구를 쓰고 값은 항상 파라미터로 넘겨요(공격을 막는 법은 [[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]).
- **지역 조건은 맨 앞에 두고 절대 생략하지 않아요.** 결과는 순서와 상관없지만 빠뜨린 걸 알아채기 쉬워요.
- **페이지 목록의 정렬 기준은 API 약속이에요.** "최신순"이라고만 적지 말고 "시작 시각 내림차순, 같으면 대여 번호 내림차순"까지 적어요.

### 4.9 직접 해 보기

- **두 가지로 읽히는 질문.** B 지역을 포함해, 요금이 500원 이상이고 S1이 아닌 대여소에서 출발했거나 아직 타는 중인 대여를 찾아 보세요. 먼저 괄호로 조건을 묶는 두 가지 방법을 말로 써 보세요. 어느 쪽이 질문의 뜻일까요?
- **타는 중인 대여부터 세우기.** A 지역의 모든 대여를 "타는 중인 것 먼저, 그다음 요금이 비싼 순, 같으면 대여 번호 순"으로 세워 보세요. 두 제품에서 같은 순서가 나와야 해요.

> [!success]- 해설: 두 가지로 읽히는 질문
> | 묶는 방법 | 타는 중인 대여는 |
> |---|---|
> | (500원 이상이고 S1이 아님) **또는** 타는 중 | 나와요 |
> | 500원 이상이고 **(S1이 아니거나 타는 중)** | 요금이 NULL이라 절대 나올 수 없어요 |
>
> 그래서 질문의 뜻은 "타는 중"을 따로 묶은 쪽일 가능성이 높아요. 애매하면 되물어요.
>
> ```sql
> -- [04-11] 공통
> SELECT tenant_id, rental_id, station_id, ride_state, fee_krw
> FROM rental
> WHERE (fee_krw >= 500 AND station_id <> 'S1')
>    OR ride_state = 'OPEN'
> ORDER BY tenant_id, rental_id;
> ```
>
> **실행 결과 04-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | rental_id | station_id | ride_state | fee_krw |
> |---|---|---|---|---:|
> | A | R04 | S2 | CLOSED | 500 |
> | A | R06 | S3 | OPEN | NULL |

> [!success]- 해설: 타는 중인 대여부터 세우기
> `CASE`로 순서를 숫자로 만들면 NULL의 자리에 기대지 않아도 돼요.
>
> ```sql
> -- [04-12] 공통
> SELECT rental_id, ride_state, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
> ORDER BY CASE WHEN ride_state = 'OPEN' THEN 0 ELSE 1 END,
>          fee_krw DESC,
>          rental_id;
> ```
>
> **실행 결과 04-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | ride_state | fee_krw |
> |---|---|---:|
> | R06 | OPEN | NULL |
> | R02 | CLOSED | 1000 |
> | R03 | CLOSED | 1000 |
> | R01 | CLOSED | 900 |
> | R07 | CLOSED | 700 |
> | R04 | CLOSED | 500 |
> | R05 | CLOSED | 0 |
>
> 1,000원인 R02와 R03은 동률이라 대여 번호로 순서가 정해졌어요.

**맞았는지 판정하는 법.** 정렬 문제는 **동률인 줄**을 일부러 넣어 확인해요. 동률이 없는 데이터로는 틀린 SQL도 맞아 보여요.

더 풀어 보기: [[DB_연습문제#문제 02. 양 끝을 포함하는 범위|문제 02]], [[DB_연습문제#문제 06. 시각이 같을 때의 '가장 최근'|문제 06]]

### 4.10 복습하고 넘어가기

**핵심 세 문장**

1. 결과를 이해할 때는 `FROM → WHERE → SELECT → ORDER BY → LIMIT` 순서로 읽어요.
2. 기간은 시작 이상, 끝 미만으로 쓰고, `AND`와 `OR`가 섞이면 괄호를 써요.
3. 정렬의 끝에 유일한 값을 붙여야 실행할 때마다 순서가 같아요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "기본키 순서로 나온다" | 우연이에요. `ORDER BY`가 없으면 순서를 약속하지 않아요 |
| "`DISTINCT (a), b`는 a만 중복 제거한다" | 줄 전체가 같아야 지워져요 |
| "`WHERE`의 조건은 쓴 순서대로 검사된다" | 순서는 최적화기가 정해요. 앞 조건이 뒤 조건의 오류를 막아 준다고 믿으면 안 돼요 |

**면접 질문.** "`ORDER BY created_at DESC LIMIT 20`으로 만든 목록에서 같은 글이 두 페이지에 나왔어요. 왜 그럴까요?" 이어지는 질문: "정렬 기준을 추가하면 성능은 어떻게 되나요?" 모범 답변은 [[DB_면접_문제집#면접 04. ORDER BY created_at DESC LIMIT 20으로 만든 목록에서 같은 글이 두 페이지에 나왔어요. 왜 그럴까요?|면접 04]]에 있어요.

**근거.** 정렬을 지정하지 않으면 순서가 정해지지 않는다는 규칙과 `NULLS FIRST`는 [PostgreSQL 17 Sorting Rows](https://www.postgresql.org/docs/17/queries-order.html), 연산자 우선순위는 [MySQL 8.4 Operator Precedence](https://dev.mysql.com/doc/refman/8.4/en/operator-precedence.html)와 [PostgreSQL 17 Lexical Structure](https://www.postgresql.org/docs/17/sql-syntax-lexical.html#SQL-PRECEDENCE)에 있어요. MySQL의 `ORDER BY`에서 NULL이 앞에 온다는 설명은 [MySQL 8.4 Working with NULL Values](https://dev.mysql.com/doc/refman/8.4/en/working-with-null.html)에 있어요.

**다음 장으로.** `<>`가 NULL인 줄을 못 찾는다고 했어요. "500원이 아닌 것"을 찾는데 왜 요금을 모르는 줄은 안 나올까요? [[#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]에서 '모름'을 계산하는 규칙을 배워요.

---

## 05장. NULL은 0이나 빈 문자열과 무엇이 다를까?

**0과 빈 글은 아는 값이고, NULL은 "아직 모름"이에요. 사라진 한 건은 요금을 모르는 대여라서 "500원이다"에도 "500원이 아니다"에도 못 들어갔어요.**

![[DB-05_어디에도_안_든_한_건.svg]]

- 모르는 값에 대한 질문의 답은 **참도 거짓도 아닌 모름**이에요.
- 조회는 **참인 줄만** 남겨요. 거짓과 모름은 똑같이 버려져요.
- 모름은 계산에서는 **번지고**, 합계와 평균에서는 **조용히 빠져요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#04장. 원하는 행만 정확하게 고르는 법은?\|04장]]의 `WHERE`와 `CASE`, [[DB-1부_한_행의_의미와_데이터_모델링#2.4 0원과 "아직 모름"은 다른 사실이에요\|2.4절]]의 NULL 뜻 |
| 끝나면 할 수 있는 일 | NULL이 섞인 비교, 계산, 합계, `NOT IN`의 결과를 실행하기 전에 맞혀요 |
| 새로 나오는 말 | 3값 논리, UNKNOWN |

### 5.1 WHERE는 참인 줄만 남겨요

"R06의 요금이 500원이야?" "몰라." "그럼 500원이 아니야?" "그것도 몰라." 이런 답을 **모름**(UNKNOWN)이라고 해요.

**SQL: 7건을 두 질문으로 나눠 세기**

```sql
-- [05-01] 공통
SELECT COUNT(*) AS all_rows,
       SUM(CASE WHEN fee_krw =  500  THEN 1 ELSE 0 END) AS is_500,
       SUM(CASE WHEN fee_krw <> 500  THEN 1 ELSE 0 END) AS not_500,
       SUM(CASE WHEN fee_krw IS NULL THEN 1 ELSE 0 END) AS unknown_fee
FROM rental
WHERE tenant_id = 'A';
```

**실행 결과 05-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| all_rows | is_500 | not_500 | unknown_fee |
|---:|---:|---:|---:|
| 7 | 1 | 5 | 1 |

**세 칸을 더해 전체와 같은지** 보면 빠진 줄을 찾을 수 있어요. 1 + 5 = 6이고, 나머지 하나가 모름이에요.

### 5.2 모르는 쪽을 바꿔도 답이 같으면 그 답이에요

![[DB-05_모르는_쪽을_바꿔_봐요.svg]]

참과 거짓에 모름을 더한 규칙을 **3값 논리**(three-valued logic)라고 해요. 외울 필요 없이, 모르는 값이 참이든 거짓이든 답이 같으면 그 답이고 달라지면 모름이에요.

> [!quote]- 직접 계산해 본 SQL과 결과
>
> ```sql
> -- [05-02] MySQL
> SELECT (NULL AND FALSE) AS null_and_false,
>        (NULL AND TRUE)  AS null_and_true,
>        (NULL OR TRUE)   AS null_or_true,
>        (NULL OR FALSE)  AS null_or_false,
>        (NOT NULL)       AS not_null_v,
>        (NULL = NULL)    AS null_eq_null;
> ```
>
> **실행 결과 05-02** · MySQL 8.4.13에서 직접 실행
>
> | null_and_false | null_and_true | null_or_true | null_or_false | not_null_v | null_eq_null |
> |---:|---:|---:|---:|---:|---:|
> | 0 | NULL | 1 | NULL | NULL | NULL |
>
> MySQL은 참을 1, 거짓을 0으로 보여 줘요. PostgreSQL도 같은 답을 `t`, `f`로 보여 줘요.

#### NULL인지 물을 때는 `IS NULL`

"모르는 값과 모르는 값이 같은가?"의 답도 모름이에요. 그래서 `= NULL`은 **오류 없이 0건**을 돌려줘요. 오류가 안 나서 더 위험해요.

**SQL: `= NULL`과 `IS NULL`로 찾기**

```sql
-- [05-03] 공통
SELECT 'fee_krw = NULL' AS condition_text, COUNT(*) AS found
FROM rental WHERE tenant_id = 'A' AND fee_krw = NULL
UNION ALL
SELECT 'fee_krw IS NULL', COUNT(*)
FROM rental WHERE tenant_id = 'A' AND fee_krw IS NULL;
```

**실행 결과 05-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| condition_text | found |
|---|---:|
| fee_krw = NULL | 0 |
| fee_krw IS NULL | 1 |

> [!note]- 더 깊이: 둘 다 모름이면 같은 것으로 치고 싶을 때
> 수정 전후를 비교해 바뀐 줄만 찾을 때가 그래요. MySQL은 `a <=> b`, PostgreSQL은 `a IS NOT DISTINCT FROM b`를 써요.

### 5.3 계산에 섞이면 모름이 번져요

![[DB-05_모름은_번져요.svg]]

**SQL: 요금에 100원 더하기**

```sql
-- [05-04] 공통
SELECT rental_id, fee_krw,
       fee_krw + 100              AS plus_100,
       COALESCE(fee_krw, 0) + 100 AS as_zero_plus_100
FROM rental
WHERE tenant_id = 'A' AND rental_id IN ('R05', 'R06')
ORDER BY rental_id;
```

**실행 결과 05-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | plus_100 | as_zero_plus_100 |
|---|---:|---:|---:|
| R05 | 0 | 100 | 100 |
| R06 | NULL | NULL | 100 |

`COALESCE(a, b, ...)`는 앞에서부터 **NULL이 아닌 첫 값**을 돌려줘요. 하지만 R06의 100원은 근거가 없는 숫자예요. **"모름을 0으로 봐도 되는가?"에 업무가 그렇다고 답했을 때만** 써요. "결제 기록이 없으면 낸 돈은 0원"은 맞지만, "요금이 정해지지 않았으면 0원"은 틀려요.

| 함수 | 하는 일 | 자주 쓰는 곳 |
|---|---|---|
| `COALESCE(a, b)` | NULL이 아닌 첫 값 | 화면에 0이나 '미정'을 보여 줄 때 |
| `NULLIF(a, b)` | a와 b가 같으면 NULL, 아니면 a | 0으로 나누기 피하기. `paid / NULLIF(billed, 0)`은 청구액이 0일 때 NULL이에요. "0원 중 0원을 냈으니 납부율은?"의 답은 모름이 맞아요 |

글자를 이을 때도 번지는데, 같은 이름의 함수라도 제품마다 달라요.

| 식 | 결과 |
|---|---|
| MySQL `CONCAT('이름: ', NULL)` | NULL |
| PostgreSQL <code>'이름: ' &#124;&#124; NULL</code> | NULL |
| PostgreSQL `CONCAT('이름: ', NULL)` | `이름: ` (NULL을 빈 문자열로 봐요) |

> [!note] 빈 문자열은 값이에요
> `''`은 "글자가 0개인 글"이라는 **아는 값**이에요. 두 제품 모두 `''`과 NULL을 구분해요. 메모를 "비워 두겠다"고 저장한 것과 "아직 입력한 적 없음"을 나눠야 할 때 이 차이를 써요. 구분할 필요가 없다면 한 가지로 통일해요. 섞이면 조건을 두 개씩 써야 해요.

### 5.4 합계와 평균에서는 모름이 조용히 빠져요

![[DB-05_평균의_분모.svg]]

**SQL: 세고, 더하고, 평균 내기**

```sql
-- [05-05] 공통
SELECT COUNT(*)       AS all_rows,
       COUNT(fee_krw) AS known_fees,
       SUM(fee_krw)   AS total_fee,
       ROUND(AVG(fee_krw), 2)              AS avg_known,
       ROUND(AVG(COALESCE(fee_krw, 0)), 2) AS avg_as_zero
FROM rental
WHERE tenant_id = 'A';
```

**실행 결과 05-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| all_rows | known_fees | total_fee | avg_known | avg_as_zero |
|---:|---:|---:|---:|---:|
| 7 | 6 | 4100 | 683.33 | 585.71 |

`COUNT(*)`는 줄을 세고, `COUNT(fee_krw)`는 **요금이 있는 줄**만 세요. NULL을 0으로 바꾼 평균은 아직 타는 사람을 공짜로 친 숫자예요. R05의 0원은 평균에 들어가야 하고 R06의 NULL은 들어가면 안 돼요. **0원과 미정을 구분해 저장했기 때문에** 가능한 계산이에요.

#### 줄이 하나도 없으면 합계는 0이 아니라 NULL이에요

**SQL: 없는 지역 C의 합계**

```sql
-- [05-06] 공통
SELECT COUNT(*) AS rental_count,
       SUM(fee_krw) AS total_fee,
       MAX(fee_krw) AS max_fee
FROM rental
WHERE tenant_id = 'C';
```

**실행 결과 05-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_count | total_fee | max_fee |
|---:|---:|---:|
| 0 | NULL | NULL |

자바에서 이 합계를 `int`로 받으면 `null`을 풀다가 `NullPointerException`이 나거나(`Integer`를 `int`로), JDBC의 `getInt()`처럼 말없이 0을 돌려받아요. 화면에 0원을 보여 줄 거라면 SQL에서 `COALESCE(SUM(fee_krw), 0)`으로 정해요.

### 5.5 틀려 보기: NOT IN 목록에 NULL이 섞이면 0줄이에요

문의 표에는 대여와 무관한 문의도 있어서 `rental_id`가 비어 있을 수 있어요. 문의가 R02, R04, NULL로 세 건일 때 "문의가 없는 대여"를 찾아요.

![[DB-05_NOT_IN이_비는_까닭.svg]]

**SQL: `NOT IN`으로 문의가 없는 대여 찾기**

```sql
-- [05-07] 공통
CREATE TABLE inquiry (
    inquiry_id INTEGER NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    rental_id  VARCHAR(24)
);
INSERT INTO inquiry (inquiry_id, tenant_id, rental_id) VALUES
    (1, 'A', 'R02'), (2, 'A', 'R04'), (3, 'A', NULL);

SELECT rental_id
FROM rental
WHERE tenant_id = 'A'
  AND rental_id NOT IN (SELECT rental_id FROM inquiry WHERE tenant_id = 'A')
ORDER BY rental_id;
```

**실행 결과 05-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

```text
(결과 0행)
```

답은 R01, R03, R05, R06, R07 다섯 건인데 **한 줄도 안 나왔어요.** 목록에 모르는 값이 하나 있으면 "R01이 그 목록에 확실히 없다"고 아무도 말할 수 없어요. `IN`은 괜찮아요. R02는 목록에 확실히 있으니까 참이에요.

**고치기.** 존재를 묻는 `NOT EXISTS`를 써요. 목록에서 NULL을 빼는 방법(`AND rental_id IS NOT NULL`)도 있지만 빠뜨리기 쉬워요. 자세한 비교는 [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]에 있어요.

**SQL: `NOT EXISTS`로 문의가 없는 대여 찾기**

```sql
-- [05-08] 공통
SELECT r.rental_id
FROM rental AS r
WHERE r.tenant_id = 'A'
  AND NOT EXISTS (
      SELECT 1 FROM inquiry AS q
      WHERE q.tenant_id = r.tenant_id AND q.rental_id = r.rental_id
  )
ORDER BY r.rental_id;
```

**실행 결과 05-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id |
|---|
| R01 |
| R03 |
| R05 |
| R06 |
| R07 |

#### 같은 NULL인데 곳마다 규칙이 달라요

| 쓰는 곳 | NULL을 만나면 | 까닭 |
|---|---|---|
| `WHERE` | 버려요 | 참인 줄만 남겨요 |
| `CHECK` | 통과시켜요 | 거짓일 때만 막아요 |
| `UNIQUE` | 여러 개를 허용해요 | "모르는 값끼리 같다"고 말할 수 없어요 |
| `GROUP BY`, `DISTINCT` | NULL끼리 **같은 묶음**으로 봐요 | 비교가 아니라 분류예요 |

### 5.6 실무로 넓히기: 자바에서 만나는 NULL

- `ResultSet.getInt("fee_krw")`는 NULL이면 **0**을 돌려줘요. 미정인 요금이 공짜가 되는 거예요. `getObject("fee_krw", Integer.class)`를 쓰거나 바로 뒤에 `wasNull()`을 확인해요.
- 엔터티 필드에는 `int`보다 `Integer`를 써요. DB가 NULL을 허용하는 열이면 자바도 "없음"을 표현할 수 있어야 해요.
- 조건에 자바의 `null`을 파라미터로 넘기면 `WHERE station_id = NULL`이 돼서 0건이 나와요. 조건을 빼려던 것인지, `IS NULL`을 물으려던 것인지 나눠서 처리해요.
- 외부 조인 결과의 NULL은 "값이 NULL로 저장됨"과 "짝이 없음" 두 가지일 수 있어요. 구분하려면 오른쪽 표의 기본키가 NULL인지 봐요. [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]에서 다뤄요.

NULL을 아예 안 쓰면 되지 않느냐는 의견도 있어요. `-1`이나 `'1900-01-01'` 같은 가짜 값을 쓰면 비교는 편해지지만, 합계와 평균에 -1이 섞이고 모든 사람이 그 약속을 외워야 해요. 정말 "없을 수 있는" 사실에는 NULL을 쓰고, 없을 수 없는 열에는 `NOT NULL`을 걸어 NULL이 나타날 곳을 줄이는 편이 나아요.

### 5.7 직접 해 보기

먼저 종이에 답을 적고 실행해서 맞혀 보세요.

- **900원 이상이 아닌 대여.** A 지역에서 `WHERE NOT (fee_krw >= 900)`은 몇 건일까요? `WHERE fee_krw < 900 OR fee_krw IS NULL`은요?
- **0원짜리의 납부율.** 납부율(결제 성공액 ÷ 청구액)을 R02, R05에 대해 구하면 각각 무엇이어야 할까요? R05에서 오류가 나지 않게 써 보세요. 결제 성공액은 R02가 1,000원, R05가 0원이라고 숫자로 직접 적어도 돼요.

> [!success]- 해설: 900원 이상이 아닌 대여, 3건과 4건
> 900원 미만은 R04(500), R05(0), R07(700)로 3건이에요. `NOT (모름)`은 모름이라 R06은 빠져요. `IS NULL`을 더한 조건은 R06까지 4건이에요.
>
> ```sql
> -- [05-09] 공통
> SELECT 'NOT (fee >= 900)' AS condition_text, COUNT(*) AS found
> FROM rental WHERE tenant_id = 'A' AND NOT (fee_krw >= 900)
> UNION ALL
> SELECT 'fee < 900 OR fee IS NULL', COUNT(*)
> FROM rental WHERE tenant_id = 'A' AND (fee_krw < 900 OR fee_krw IS NULL);
> ```
>
> **실행 결과 05-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | condition_text | found |
> |---|---:|
> | NOT (fee >= 900) | 3 |
> | fee < 900 OR fee IS NULL | 4 |

> [!success]- 해설: 0원짜리의 납부율은 NULL
> R02는 1.00, R05는 0 ÷ 0이라 정할 수 없으니 NULL이에요. PostgreSQL은 0으로 나누면 오류가 나고, MySQL의 `SELECT`는 경고와 함께 NULL을 줘요. `NULLIF`를 쓰면 두 제품이 똑같이 동작해요.
>
> ```sql
> -- [05-10] 공통
> SELECT rental_id, fee_krw,
>        ROUND(CASE rental_id WHEN 'R02' THEN 1000.0 ELSE 0.0 END / NULLIF(fee_krw, 0), 2) AS paid_ratio
> FROM rental
> WHERE tenant_id = 'A' AND rental_id IN ('R02', 'R05')
> ORDER BY rental_id;
> ```
>
> **실행 결과 05-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | fee_krw | paid_ratio |
> |---|---:|---:|
> | R02 | 1000 | 1.00 |
> | R05 | 0 | NULL |

**맞았는지 판정하는 법.** 참인 줄, 거짓인 줄, 모름인 줄의 개수를 더해 전체와 같은지 봐요. 모자라면 모름을 빠뜨린 거예요.

더 풀어 보기: [[DB_연습문제#문제 03. 무료와 미정은 달라요|문제 03]]

### 5.8 복습하고 넘어가기

**핵심 세 문장**

1. NULL과 비교한 답은 모름이고, `WHERE`는 참인 줄만 남겨요.
2. NULL은 계산에서는 번지고 집계에서는 빠져요. 빈 집합의 `SUM`은 0이 아니라 NULL이에요.
3. 목록에 NULL이 하나라도 있으면 `NOT IN`은 한 줄도 돌려주지 않아요. `NOT EXISTS`를 써요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "NULL은 0이나 빈 문자열과 같다" | 아는 값과 모르는 값의 차이예요. 저장도 비교도 달라요 |
| "`COALESCE(x, 0)`은 늘 안전하다" | 모름을 0으로 봐도 된다는 업무 판단이 있어야 해요 |
| "합계가 NULL이면 버그다" | 더할 값이 없을 때의 정상 결과예요 |

**면접 질문.** "`NOT IN`과 `NOT EXISTS`는 어떻게 다른가요?" 이어지는 질문: "`COUNT(*)`와 `COUNT(열)`의 차이가 실제 통계에서 문제가 된 예를 들어 주세요." 모범 답변은 [[DB_면접_문제집#면접 05. NOT IN과 NOT EXISTS는 어떻게 다른가요?|면접 05]]에 있어요.

**근거.** 3값 논리의 표는 [PostgreSQL 17 Logical Operators](https://www.postgresql.org/docs/17/functions-logical.html), 집계의 NULL 처리와 빈 집합의 결과는 [PostgreSQL 17 Aggregate Functions](https://www.postgresql.org/docs/17/functions-aggregate.html)와 [MySQL 8.4 Aggregate Function Descriptions](https://dev.mysql.com/doc/refman/8.4/en/aggregate-functions.html), `NOT IN`과 NULL은 [PostgreSQL 17 Subquery Expressions](https://www.postgresql.org/docs/17/functions-subquery.html)에서 확인했어요. `getInt()`가 0을 돌려주는 규칙은 Java SE의 [ResultSet](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/ResultSet.html) 문서에 있어요.

**다음 장으로.** 지금까지는 읽기만 했어요. 읽기는 틀려도 다시 하면 되지만 쓰기는 데이터를 바꿔요. [[#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]에서 바꾸기 전에 확인하고, 바꾼 뒤에 증명하는 법을 배워요.

---

## 06장. 한 번의 저장 요청은 어떤 행을 바꿀까?

**조건에 맞는 줄은 모두 바꿔요. 맞는 줄이 없으면 오류 없이 0줄을 바꾸고 끝나니까, 성공했는지는 바뀐 줄 수로 판단해요.**

![[DB-06_바뀐_줄_수.svg]]

- 오류가 없다는 말은 "문장을 잘 처리했다"는 뜻이에요. **원하던 줄이 바뀌었다는 뜻은 아니에요.**
- 확인할 조건은 **고치는 문장 안에** 넣어요. 그래야 확인과 수정 사이에 틈이 없어요.
- 손으로 고칠 때는 **조회하고, 고치고, 다시 보고** 확정해요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#04장. 원하는 행만 정확하게 고르는 법은?\|04장]]의 `WHERE`, [[#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]]의 NULL |
| 끝나면 할 수 있는 일 | 줄을 넣고 고치고 지우고, 영향받은 행 수로 결과를 판정하고, 잘못됐으면 되돌려요 |
| 새로 나오는 말 | DML, 영향받은 행 수, 자동 커밋, 트랜잭션, 커밋, 롤백 |

### 6.1 연습용 표 만들기

원본 대여 데이터를 망치지 않게 새 표를 만들어요. 한 줄은 "정비 창고에 있는 자전거 한 대"이고, 번호는 데이터베이스가 붙여요.

**SQL: 정비 창고 표 만들기 (MySQL)**

```sql
-- [06-01] MySQL
CREATE TABLE workshop_bike (
    id          BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    bike_no     VARCHAR(24) NOT NULL UNIQUE,
    condition_v VARCHAR(10) NOT NULL DEFAULT 'WAITING',
    battery_pct INTEGER,
    CHECK (condition_v IN ('WAITING', 'FIXING', 'DONE'))
);
```

PostgreSQL에서는 번호를 붙이는 줄만 달라요. `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`라고 써요.

> [!quote]- PostgreSQL에서 만드는 전체 SQL
>
> ```sql
> -- [06-02] PostgreSQL
> CREATE TABLE workshop_bike (
>     id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
>     bike_no     VARCHAR(24) NOT NULL UNIQUE,
>     condition_v VARCHAR(10) NOT NULL DEFAULT 'WAITING',
>     battery_pct INTEGER,
>     CHECK (condition_v IN ('WAITING', 'FIXING', 'DONE'))
> );
> ```

### 6.2 한 문장으로 넣은 줄은 전부 들어가거나 하나도 안 들어가요

**SQL: 자전거 한 대와 세 대 넣기**

```sql
-- [06-03] 공통
INSERT INTO workshop_bike (bike_no, battery_pct) VALUES ('B17', 80);
INSERT INTO workshop_bike (bike_no, condition_v, battery_pct) VALUES
    ('B18', 'FIXING', 35),
    ('B19', 'WAITING', NULL),
    ('B20', 'DONE', 100);
SELECT id, bike_no, condition_v, battery_pct FROM workshop_bike ORDER BY id;
```

`id`와 B17의 `condition_v`는 적지 않았는데 자동 번호와 기본값으로 채워져요. **열 이름은 항상 적으세요.** 빼면 표의 열 순서에 기대게 돼서, 나중에 열이 하나 늘면 오류가 나거나 엉뚱한 칸에 들어가요([[DB-7부_운영_중인_데이터베이스_다루기#24.4 넓히기 열 이름을 적은 `INSERT`만 살아남아요|24.4절]]).

**실행 결과 06-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행 <!--옵션 전부-->

```text
> INSERT INTO workshop_bike (bike_no, battery_pct) VALUES ('B17', 80)
MySQL      Query OK, 1 row affected
PostgreSQL INSERT 0 1

> INSERT INTO workshop_bike (bike_no, condition_v, battery_pct) VALUES ('B18' …
MySQL      Query OK, 3 rows affected (Records: 3  Duplicates: 0  Warnings: 0)
PostgreSQL INSERT 0 3
```

| id | bike_no | condition_v | battery_pct |
|---:|---|---|---:|
| 1 | B17 | WAITING | 80 |
| 2 | B18 | FIXING | 35 |
| 3 | B19 | WAITING | NULL |
| 4 | B20 | DONE | 100 |

![[DB-06_하나가_걸리면.svg]]

**SQL: 이미 있는 B17을 가운데 끼워 넣기**

```sql
-- [06-04] 공통 (오류 예상)
INSERT INTO workshop_bike (bike_no, battery_pct)
VALUES ('B21', 50), ('B17', 60), ('B22', 70);
SELECT COUNT(*) AS row_count FROM workshop_bike;
```

**실행 결과 06-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1062 (23000): Duplicate entry 'B17' for key
               'workshop_bike.bike_no'
PostgreSQL ERROR:  duplicate key value violates unique constraint
               "workshop_bike_bike_no_key"
           DETAIL:  Key (bike_no)=(B17) already exists.
           (SQLSTATE 23505)
```

| row_count |
|---:|
| 4 |

#### 자동 번호에는 구멍이 생겨요

새 줄의 번호를 응답에 담아야 할 때 `MAX(id)`로 다시 조회하면 그 사이에 다른 사람이 넣은 줄을 볼 수 있어요. 전용 방법을 써요.

| 방법 | 쓰는 곳 | 특징 |
|---|---|---|
| `SELECT LAST_INSERT_ID()` | MySQL | **내 세션이** 넣은 번호만 돌려줘서 다른 사람과 섞이지 않아요 |
| `INSERT … RETURNING id` | PostgreSQL | 넣은 문장이 바로 돌려줘요 |
| `Statement.RETURN_GENERATED_KEYS` | 자바의 JDBC | 두 제품에서 같은 방식으로 받아요 |

![[DB-06_번호의_구멍.svg]]

MySQL은 세 줄이 들어올 것을 알고 번호 셋을 한꺼번에 받아 뒀고, PostgreSQL은 한 줄씩 받다가 둘째 줄에서 실패했어요. **번호는 겹치지 않는다는 것만 약속해요.** 연속된다거나, 번호가 큰 줄이 나중에 커밋됐다는 약속은 없어요. "빠진 번호가 있으니 데이터가 지워졌다"고 판단하거나, 영수증 번호처럼 연속이어야 하는 값에 쓰면 안 돼요.

> [!quote]- 다섯 번째 자전거를 넣고 번호를 받은 SQL과 결과
>
> ```sql
> -- [06-05] MySQL
> INSERT INTO workshop_bike (bike_no) VALUES ('B23');
> SELECT LAST_INSERT_ID() AS new_id;
> ```
>
> **실행 결과 06-05** · MySQL 8.4.13에서 직접 실행
>
> | new_id |
> |---:|
> | 8 |
>
> ```sql
> -- [06-06] PostgreSQL
> INSERT INTO workshop_bike (bike_no) VALUES ('B23') RETURNING id AS new_id;
> ```
>
> **실행 결과 06-06** · PostgreSQL 17.12에서 직접 실행
>
> | new_id |
> |---:|
> | 7 |

### 6.3 고친 뒤에는 바뀐 줄 수를 봐요

**SQL: 있는 자전거와 없는 자전거 고치기**

```sql
-- [06-07] 공통
UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B17';
UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B99';
```

**실행 결과 06-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
> UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B17'
MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
PostgreSQL UPDATE 1

> UPDATE workshop_bike SET condition_v = 'FIXING' WHERE bike_no = 'B99'
MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
PostgreSQL UPDATE 0
```

#### 조건을 넣으면 "내가 바꿨는지"까지 알 수 있어요

"수리 중일 때만 완료로 바꾼다"처럼 확인할 조건을 `WHERE`에 넣는 것을 **조건부 갱신**이라고 해요.

![[DB-06_조건부_갱신.svg]]

1줄이면 "내가 바꿨다", 0줄이면 "누가 먼저 바꿨거나, 없거나, 상태가 다르다"예요. 두 사람이 같은 자전거를 동시에 요청하는 문제를 이 한 줄로 풀어요([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]).

> [!quote]- 같은 문장을 두 번 보낸 SQL과 결과
>
> ```sql
> -- [06-08] 공통
> UPDATE workshop_bike SET condition_v = 'DONE'
> WHERE bike_no = 'B18' AND condition_v = 'FIXING';
>
> UPDATE workshop_bike SET condition_v = 'DONE'
> WHERE bike_no = 'B18' AND condition_v = 'FIXING';
> ```
>
> **실행 결과 06-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > UPDATE workshop_bike SET condition_v = 'DONE' WHERE bike_no = 'B18' AND con …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE workshop_bike SET condition_v = 'DONE' WHERE bike_no = 'B18' AND con …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
> ```

#### 값이 그대로면 MySQL 터미널은 0줄이라고 해요

![[DB-06_맞은_줄과_달라진_줄.svg]]

**SQL: 이미 `DONE`인 B18을 다시 `DONE`으로**

```sql
-- [06-09] 공통
UPDATE workshop_bike SET condition_v = 'DONE' WHERE bike_no = 'B18';
```

**실행 결과 06-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      Query OK, 0 rows affected (Rows matched: 1  Changed: 0  Warnings: 0)
PostgreSQL UPDATE 1
```

**터미널에서 본 숫자와 자바의 `executeUpdate()` 결과가 다를 수 있어요.** 판정에 쓰는 갱신은 `version_no = version_no + 1`처럼 **항상 값이 달라지게** 만들면 어느 쪽으로 세도 같아요. 드라이버가 돌려주는 숫자는 [[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]에서 확인해요.

#### 방금 바꾼 칸을 같은 문장에서 다시 읽지 않아요

![[DB-06_두_칸_맞바꾸기.svg]]

표준 SQL과 PostgreSQL에서는 오른쪽이 모두 **바꾸기 전** 값이에요. MySQL은 `a`가 20이 된 뒤에 `b = a`를 해요. MySQL 문서도 표준과 다르다고 적어 뒀어요.

> [!quote]- 두 칸을 맞바꾼 SQL과 결과
>
> ```sql
> -- [06-10] 공통
> CREATE TABLE swap_test (id INTEGER NOT NULL PRIMARY KEY, a INTEGER, b INTEGER);
> INSERT INTO swap_test VALUES (1, 10, 20);
> UPDATE swap_test SET a = b, b = a;
> SELECT a, b FROM swap_test;
> ```
>
> **실행 결과 06-10** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> ```
>
> | a | b |
> |---:|---:|
> | 20 | 20 |
>
> PostgreSQL 17.12
>
> ```text
> UPDATE 1
> ```
>
> | a | b |
> |---:|---:|
> | 20 | 10 |

#### 다른 표를 보고 고칠 수도 있어요

배터리를 새로 잰 기록이 다른 표에 있어요. 두 표를 이어서 고치는 문법은 제품마다 달라요.

**SQL: 잰 기록 세 건 준비하기**

```sql
-- [06-14] 공통
CREATE TABLE battery_check (
    bike_no      VARCHAR(24) NOT NULL PRIMARY KEY,
    measured_pct INTEGER NOT NULL
);
INSERT INTO battery_check (bike_no, measured_pct) VALUES
    ('B19', 45), ('B23', 90), ('B99', 10);
```

**SQL: MySQL은 `UPDATE … JOIN`**

```sql
-- [06-15] MySQL
BEGIN;
UPDATE workshop_bike AS w
JOIN battery_check AS c ON c.bike_no = w.bike_no
SET w.battery_pct = c.measured_pct;
SELECT bike_no, battery_pct FROM workshop_bike ORDER BY bike_no;
ROLLBACK;
```

**실행 결과 06-15** · MySQL 8.4.13에서 직접 실행

```text
Query OK, 2 rows affected (Rows matched: 2  Changed: 2  Warnings: 0)
```

| bike_no | battery_pct |
|---|---:|
| B17 | 80 |
| B18 | 35 |
| B19 | 45 |
| B20 | 100 |
| B23 | 90 |

**SQL: PostgreSQL은 `UPDATE … FROM`**

```sql
-- [06-16] PostgreSQL
BEGIN;
UPDATE workshop_bike AS w
SET battery_pct = c.measured_pct
FROM battery_check AS c
WHERE c.bike_no = w.bike_no;
SELECT bike_no, battery_pct FROM workshop_bike ORDER BY bike_no;
ROLLBACK;
```

두 제품 모두 짝이 있는 B19와 B23만 바뀌어 **2줄**이에요. 창고에 없는 B99는 아무 일도 하지 않아요.

**짝이 둘 이상이면 어느 값이 들어갈지 약속이 없어요.** 고칠 줄은 한 번만 바뀌고, 그중 어느 짝을 쓸지 고를 수 없어요. 그래서 이을 열이 상대 표에서 유일한지(여기서는 `battery_check`의 기본키) 먼저 봐요.

> [!quote]- PostgreSQL에서 실행한 결과
>
> **실행 결과 06-16** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> UPDATE 2
> ```
>
> | bike_no | battery_pct |
> |---|---:|
> | B17 | 80 |
> | B18 | 35 |
> | B19 | 45 |
> | B20 | 100 |
> | B23 | 90 |

### 6.4 지울 때는 되돌릴 수 있는지부터 봐요

`DELETE FROM 표 WHERE 조건`은 맞는 줄을 지워요. **`WHERE`를 빠뜨리면 전부 지워요.** 표를 통째로 비우는 `TRUNCATE TABLE`은 성격이 달라요.

| | `DELETE` | `TRUNCATE` |
|---|---|---|
| 조건 | 쓸 수 있어요 | 못 써요. 전부 비워요 |
| 속도 | 줄마다 지워요 | 표를 새로 만드는 것에 가까워 빨라요 |
| 되돌리기 (MySQL) | 커밋 전이면 돼요 | **안 돼요.** 실행하는 순간 커밋돼요 |
| 되돌리기 (PostgreSQL) | 커밋 전이면 돼요 | 커밋 전이면 돼요 |

### 6.5 손으로 고칠 때는 다섯 단계를 지켜요

지금까지는 문장 하나를 실행할 때마다 바로 확정됐어요. 이것을 **자동 커밋**(autocommit)이라고 하고, 두 제품의 기본값이에요. `BEGIN`을 쓰면 확정을 미뤄요. 그 뒤로 한 일은 **트랜잭션**(transaction)이라는 한 묶음이 되고, `COMMIT`으로 확정하거나 `ROLLBACK`으로 없던 일로 해요.

![[DB-06_고치는_다섯_단계.svg]]

"배터리가 50% 미만이거나 잰 적이 없는 자전거를 모두 수리 중으로 바꿔 줘"라는 부탁을 받았어요.

**SQL: 고치기 전에 같은 조건으로 조회하기**

```sql
-- [06-11] 공통
SELECT bike_no, condition_v, battery_pct
FROM workshop_bike
WHERE battery_pct < 50 OR battery_pct IS NULL
ORDER BY bike_no;
```

**실행 결과 06-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| bike_no | condition_v | battery_pct |
|---|---|---:|
| B18 | DONE | 35 |
| B19 | WAITING | NULL |
| B23 | WAITING | NULL |

B18은 이미 `DONE`인데 다시 수리 중으로 돌려도 될까요? 물었더니 "완료된 건 빼 주세요"라고 해요. **조건을 고칠 기회가 여기예요.**

**SQL: 고치고, 줄 수와 내용을 보고, 되돌리기**

```sql
-- [06-12] 공통
BEGIN;

UPDATE workshop_bike
SET condition_v = 'FIXING'
WHERE (battery_pct < 50 OR battery_pct IS NULL)
  AND condition_v = 'WAITING';

SELECT bike_no, condition_v, battery_pct FROM workshop_bike ORDER BY bike_no;

ROLLBACK;

SELECT bike_no, condition_v FROM workshop_bike
WHERE bike_no IN ('B19', 'B23') ORDER BY bike_no;
```

**실행 결과 06-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      Query OK, 2 rows affected (Rows matched: 2  Changed: 2  Warnings: 0)
PostgreSQL UPDATE 2
```

| bike_no | condition_v | battery_pct |
|---|---|---:|
| B17 | FIXING | 80 |
| B18 | DONE | 35 |
| B19 | FIXING | NULL |
| B20 | DONE | 100 |
| B23 | FIXING | NULL |

| bike_no | condition_v |
|---|---|
| B19 | WAITING |
| B23 | WAITING |

예상한 2줄이 바뀌었어요. 연습이라 롤백했고 B19와 B23이 `WAITING`으로 돌아왔어요.

> [!warning] `BEGIN`을 연 채로 자리를 뜨지 않아요
> 고친 줄은 트랜잭션이 끝날 때까지 잠겨서 다른 요청이 기다려요. 얼마나 기다리는지는 [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]에서 직접 겪어요.

### 6.6 틀려 보기: 확인하고 고치는 사이

![[DB-06_확인과_수정_사이.svg]]

혼자 쓰면 멀쩡해요. 두 기사가 동시에 누르면 확인한 순간과 고친 순간 사이의 틈에 서로가 들어와요.

**자바: 확인과 수정이 떨어져 있는 코드**

```java
// (발췌)
String state = jdbc.queryForObject(
    "SELECT condition_v FROM workshop_bike WHERE bike_no = ?",
    String.class, bikeNo);
if (state.equals("WAITING")) {
    jdbc.update("UPDATE workshop_bike SET condition_v = 'FIXING'"
              + " WHERE bike_no = ?", bikeNo);
}
```

**자바: 확인을 갱신 조건에 넣고 줄 수로 판정하는 코드**

```java
// (발췌)
int changed = jdbc.update(
    "UPDATE workshop_bike SET condition_v = 'FIXING'"
  + " WHERE bike_no = ? AND condition_v = 'WAITING'", bikeNo);
if (changed == 0) {
    throw new IllegalStateException(
        "이미 다른 기사가 맡았거나 없는 자전거예요");
}
```

### 6.7 실무로 넓히기

- **영향받은 행 수를 버리지 마세요.** `jdbc.update()`가 돌려주는 숫자를 확인하지 않으면 "저장했다고 했는데 안 바뀌었어요"라는 문의를 받아요. JPA의 `@Modifying` 쿼리도 `int`를 돌려받을 수 있어요.
- **대량 변경은 나눠서 해요.** 한 문장으로 백만 줄을 바꾸면 오래 잠기고, 되돌리는 데도 그만큼 걸려요. 나누는 법은 [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]에 있어요.
- **`WHERE` 없는 실수 막기.** MySQL 클라이언트를 `--safe-updates`로 켜면 키 조건이나 `LIMIT`이 없는 `UPDATE`와 `DELETE`를 거절해요. 사람이 접속하는 계정에 쓰기 권한을 최소로 주는 것이 더 근본적이에요.
- **지우기 대신 표시하기.** `deleted_utc`를 채워 지운 셈 치는 방식을 소프트 삭제라고 해요. 복구와 추적은 쉬워지지만 **모든** 조회에 `deleted_utc IS NULL`을 붙여야 하고, 유일 제약도 다시 생각해야 해요.

### 6.8 직접 해 보기

**B20 내보내기.** 정비 창고 표에서 "B20을 창고에서 내보낸다"를 해 보세요. 내보낼 수 있는 조건은 상태가 `DONE`이고 배터리가 90% 이상인 거예요. 조건을 `DELETE`에 넣고, 줄 수로 성공을 판정하고, 마지막에 되돌리세요. 그런 다음 B18(`DONE`, 35%)로 같은 문장을 실행하면 몇 줄이 지워질지 예상해 보세요.

> [!success]- 해설: B20은 1줄, B18은 0줄
> ```sql
> -- [06-13] 공통
> BEGIN;
> DELETE FROM workshop_bike WHERE bike_no = 'B20' AND condition_v = 'DONE' AND battery_pct >= 90;
> DELETE FROM workshop_bike WHERE bike_no = 'B18' AND condition_v = 'DONE' AND battery_pct >= 90;
> ROLLBACK;
> SELECT COUNT(*) AS row_count FROM workshop_bike;
> ```
>
> **실행 결과 06-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > DELETE FROM workshop_bike WHERE bike_no = 'B20' AND condition_v = 'DONE' AN …
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
>
> > DELETE FROM workshop_bike WHERE bike_no = 'B18' AND condition_v = 'DONE' AN …
> MySQL      Query OK, 0 rows affected
> PostgreSQL DELETE 0
> ```
>
> | row_count |
> |---:|
> | 5 |
>
> 0줄일 때 이유가 "배터리 부족"인지 "없는 자전거"인지는 이 숫자만으로 알 수 없어요. 이용자에게 이유를 알려 줘야 한다면 0줄일 때 **다시 조회**해서 설명을 만들어요. **판정은 갱신이 하고, 조회는 설명에만** 써요. 거꾸로 하면 확인과 수정 사이의 틈이 다시 생겨요.

**맞았는지 판정하는 법.** 되돌린 뒤 줄 수가 처음과 같은 5인지 확인해요.

### 6.9 복습하고 넘어가기

**핵심 세 문장**

1. 오류가 없다는 것과 원하던 줄이 바뀌었다는 것은 달라요. 영향받은 행 수로 판정해요.
2. 확인할 조건을 `WHERE`에 넣으면 확인과 수정 사이의 틈이 없어져요.
3. 손으로 고칠 때는 조회 → `BEGIN` → 수정 → 검증 → `COMMIT`이나 `ROLLBACK` 순서로 해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "자동 번호는 1부터 빈틈없이 늘어난다" | 실패하거나 롤백한 시도도 번호를 써 버려요 |
| "`UPDATE`의 0줄은 오류다" | 정상 처리예요. 무엇을 뜻하는지는 업무가 정해요 |
| "어떤 문장이든 롤백할 수 있다" | MySQL의 `TRUNCATE`와 `ALTER TABLE` 같은 문장은 그 자리에서 커밋돼요 |

**면접 질문.** "`UPDATE`가 0건을 돌려줬어요. 가능한 원인과 확인 순서를 말해 주세요." 이어지는 질문: "MySQL 콘솔과 JDBC에서 숫자가 달랐어요. 왜 그럴까요?" 모범 답변은 [[DB_면접_문제집#면접 06. UPDATE가 0건을 돌려줬어요. 가능한 원인과 확인 순서를 말해 주세요.|면접 06]]에 있어요.

**근거.** 왼쪽부터 처리하는 규칙, 바뀐 행 수, 두 표를 이어 고칠 때 한 줄이 한 번만 바뀌는 규칙은 [MySQL 8.4 UPDATE Statement](https://dev.mysql.com/doc/refman/8.4/en/update.html), 짝이 여럿이면 어느 값이 쓰일지 예측할 수 없다는 주의는 [PostgreSQL 17 UPDATE](https://www.postgresql.org/docs/17/sql-update.html), `RETURNING`은 [PostgreSQL 17 Returning Data from Modified Rows](https://www.postgresql.org/docs/17/dml-returning.html), `TRUNCATE`의 되돌리기 차이는 [MySQL 8.4 TRUNCATE TABLE Statement](https://dev.mysql.com/doc/refman/8.4/en/truncate-table.html)와 [PostgreSQL 17 TRUNCATE](https://www.postgresql.org/docs/17/sql-truncate.html)에서 확인했어요. 숫자는 모두 직접 실행한 결과예요.

**다음 장으로.** 줄을 고르고 바꾸는 법을 배웠어요. 이제 여러 줄을 숫자 하나로 합쳐요. [[#07장. 대여 건수와 이용자 수가 왜 다를까?|07장]]에서 "대여소별 이용자 수를 더했더니 전체 이용자보다 많아요"라는 문의를 받아요.

---

## 07장. 대여 건수와 이용자 수가 왜 다를까?

**두 대여소에서 모두 빌린 사람이 있어서예요. 대여는 한 곳에만 속하지만 사람은 여러 곳에 속할 수 있어서, 사람 수는 더하면 안 돼요.**

![[DB-07_두_곳에_있는_한_사람.svg]]

- 묶고 나면 **한 줄이 묶음 하나**예요. 그 안의 한 건은 더 이상 말할 수 없어요.
- 묶기 전에 거를지, **묶은 뒤에 거를지** 구분해요. 다른 질문이 돼요.
- 사람 수, 평균, 비율은 **더하지 말고 처음부터 다시** 세요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#04장. 원하는 행만 정확하게 고르는 법은?\|04장]]의 처리 순서, [[#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]]의 NULL과 집계 |
| 끝나면 할 수 있는 일 | 묶음별 합계를 내고, 묶기 전과 후의 조건을 구분하고, 더하면 안 되는 숫자를 알아봐요 |
| 새로 나오는 말 | 집계 함수, 그룹, HAVING, 조건부 집계, 가산 지표 |

### 7.1 여러 줄을 숫자 하나로 접는 것이 집계예요

5월 18일의 대여 네 건을 계속 써요. 매번 긴 조건을 적지 않도록 **뷰**(view)로 이름을 붙여 둬요. 뷰는 "저장해 둔 조회문"이고 표처럼 읽을 수 있어요([[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]).

**SQL: 네 건에 이름을 붙이고, 세고, 더하기**

```sql
-- [07-01] 공통
CREATE VIEW may18_a AS
SELECT tenant_id, rental_id, station_id, rider_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';

SELECT COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw,
       MIN(fee_krw)             AS min_fee,
       MAX(fee_krw)             AS max_fee
FROM may18_a;
```

**실행 결과 07-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| ride_count | rider_count | billed_krw | min_fee | max_fee |
|---:|---:|---:|---:|---:|
| 4 | 3 | 2500 | 0 | 1000 |

`COUNT(*)`는 줄을, `COUNT(DISTINCT rider_id)`는 서로 다른 사람을 세요. U1이 두 번 타서 4건에 3명이에요.

### 7.2 묶은 뒤에는 묶음의 값만 말할 수 있어요

![[DB-07_묶음마다_한_줄.svg]]

`GROUP BY station_id`는 "대여소가 같은 줄끼리 모아, 묶음마다 한 줄로 만들어라"예요.

**SQL: 대여소별 건수, 이용자, 요금**

```sql
-- [07-02] 공통
SELECT station_id,
       COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw
FROM may18_a
GROUP BY station_id
ORDER BY station_id;
```

**실행 결과 07-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | ride_count | rider_count | billed_krw |
|---|---:|---:|---:|
| S1 | 2 | 2 | 2000 |
| S2 | 2 | 2 | 500 |

2 + 2 = 4는 "이용자"가 아니라 **"대여소와 이용자의 짝"의** 수예요.

S1 묶음에는 이용자가 둘이에요. `rider_id`를 보여 달라고 하면 누구를 골라야 할까요?

**SQL: 묶음에서 이용자 한 명을 보여 달라고 하기**

```sql
-- [07-03] 공통 (오류 예상)
SELECT station_id, rider_id, COUNT(*) AS ride_count
FROM may18_a
GROUP BY station_id;
```

두 제품 모두 거절해요. `SELECT`에는 묶은 기준이나 집계 함수만 쓸 수 있어요.

> [!quote]- 오류 원문
>
> **실행 결과 07-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1055 (42000): Expression #2 of SELECT list is not in GROUP BY
>                clause and contains nonaggregated column
>                'dblab.may18_a.rider_id' which is not functionally dependent on
>                columns in GROUP BY clause; this is incompatible with
>                sql_mode=only_full_group_by
> PostgreSQL ERROR:  column "may18_a.rider_id" must appear in the GROUP BY clause
>                or be used in an aggregate function
>            (SQLSTATE 42803)
> ```

> [!warning] 오래된 MySQL을 올렸더니 조회가 갑자기 실패한다면
> 예전 MySQL은 이걸 허용하고 아무 줄의 값이나 보여 줬어요. MySQL 5.7부터 `ONLY_FULL_GROUP_BY`가 기본으로 켜졌어요. 이 설정을 끄기 전에, 지금까지 **아무 값이나 보여 주고 있었다**는 사실부터 확인해요.

**없는 묶음은 나오지 않아요.** S3과 S4는 5월 18일에 끝난 대여가 없어서 결과에 없어요. "0건"으로 보여 주려면 대여소 표를 왼쪽에 두고 이어야 해요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]).

### 7.3 WHERE는 줄을, HAVING은 묶음을 걸러요

"0원 대여를 뺀 합계가 1,000원 이상인 대여소"를 찾아요.

![[DB-07_WHERE와_HAVING.svg]]

**SQL: 0원은 미리 빼고, 합계로 다시 거르기**

```sql
-- [07-04] 공통
SELECT station_id, COUNT(*) AS paid_ride_count, SUM(fee_krw) AS billed_krw
FROM may18_a
WHERE fee_krw > 0
GROUP BY station_id
HAVING SUM(fee_krw) >= 1000
ORDER BY station_id;
```

**실행 결과 07-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | paid_ride_count | billed_krw |
|---|---:|---:|
| S1 | 2 | 2000 |

`WHERE fee_krw >= 1000`이라고 쓰면 "한 건이 1,000원 이상"이라는 **다른 질문**이 돼요. 집계가 필요 없는 조건은 `WHERE`에 써요. 버릴 줄을 일찍 버리니 묶을 양도 줄어요.

**정확히 말하면** 처리 순서는 `FROM → WHERE → GROUP BY → HAVING → SELECT → ORDER BY`예요. `HAVING billed_krw >= 1000`처럼 별칭을 쓰는 건 MySQL만 허용하는 확장이고, PostgreSQL에서는 오류가 나니 식을 그대로 적어요.

### 7.4 집계 안에 조건을 넣으면 나란히 셀 수 있어요

전체, 유료, 무료 건수를 옆으로 나란히 보려면 `CASE`를 집계 **안에** 넣어요.

![[DB-07_세지_않게_하기.svg]]

**`ELSE 0`을 붙이면 전부 세 버려요.** `COUNT`는 NULL만 안 세고 0은 값으로 세요. 흔한 실수예요.

**SQL: 대여소별 전체, 유료, 무료 건수**

```sql
-- [07-05] 공통
SELECT station_id,
       COUNT(*) AS ride_count,
       COUNT(CASE WHEN fee_krw > 0 THEN 1 END) AS paid_count,
       COUNT(CASE WHEN fee_krw = 0 THEN 1 END) AS free_count,
       SUM(CASE WHEN fee_krw > 0 THEN fee_krw ELSE 0 END) AS paid_fee
FROM may18_a
GROUP BY station_id
ORDER BY station_id;
```

**실행 결과 07-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | ride_count | paid_count | free_count | paid_fee |
|---|---:|---:|---:|---:|
| S1 | 2 | 2 | 0 | 2000 |
| S2 | 2 | 1 | 1 | 500 |

PostgreSQL에는 뜻이 더 잘 보이는 `COUNT(*) FILTER (WHERE fee_krw > 0)`가 있어요.

### 7.5 비율에는 분모를 말로 적어요

![[DB-07_분모가_달라요.svg]]

둘 다 "유료 이용률"이라고 부를 수 있어요. 그래서 지표 이름에 분모를 넣거나 설명을 붙여요.

**SQL: 대여 기준과 이용자 기준의 유료 이용률**

```sql
-- [07-06] 공통
SELECT ROUND(100.0 * COUNT(CASE WHEN fee_krw > 0 THEN 1 END)
             / NULLIF(COUNT(*), 0), 1) AS paid_ride_pct,
       ROUND(100.0 * COUNT(DISTINCT CASE WHEN fee_krw > 0 THEN rider_id END)
             / NULLIF(COUNT(DISTINCT rider_id), 0), 1) AS paid_rider_pct
FROM may18_a;
```

**실행 결과 07-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| paid_ride_pct | paid_rider_pct |
|---:|---:|
| 75.0 | 66.7 |

`100.0`처럼 소수를 먼저 곱해 PostgreSQL의 정수 나눗셈을 피하고, `NULLIF(..., 0)`으로 대여가 없는 날의 0 나눗셈을 막았어요.

#### 평균의 평균은 우연히만 맞아요

지금 데이터에서는 S1 평균 1,000원과 S2 평균 250원의 평균이 625원이고, 지역 전체 평균도 2,500 ÷ 4 = 625원이에요. 대여소마다 건수가 2건으로 **같아서** 맞았어요. S1에 1,000원짜리가 8건 더 있었다면 이렇게 돼요.

![[DB-07_평균의_평균.svg]]

`AVG`로 구한 대여소마다의 평균을 또 `AVG`하지 마세요. 합계와 건수를 따로 더한 뒤 **마지막에** 나눠요.

### 7.6 더해도 되는 숫자와 안 되는 숫자가 있어요

| 지표 | 대여소별 값을 더해 지역 값이 되나? | 이유 |
|---|---|---|
| 대여 건수, 요금 합계 | 돼요 | 대여 하나는 한 대여소에만 속해요 |
| 이용자 수(중복 제거) | **안 돼요** | 한 사람이 여러 대여소에 속할 수 있어요 |
| 평균, 비율 | **안 돼요** | 분모가 달라요. 합계와 건수를 따로 더해요 |
| 최댓값, 최솟값 | 더하지는 않지만, 최댓값의 최댓값은 맞아요 | |

건수나 합계처럼 더해도 되는 지표를 **가산 지표**(additive measure)라고 해요. 날짜로 나눠도 똑같아요. 일별 이용자 수를 30일 더해도 월간 이용자 수가 되지 않아요. **일별 집계표만 남기고 원본을 지우면 월간 이용자 수는 다시는 구할 수 없어요.**

대여소별 값과 지역 전체를 한 번에 정확히 구하려면 데이터베이스에게 묶음을 여러 단계로 만들라고 시켜요.

**SQL: 대여소별 묶음에 전체 묶음 하나 더하기**

```sql
-- [07-07] 공통
SELECT CASE WHEN GROUPING(station_id) = 1 THEN '지역 전체'
            ELSE station_id END AS scope,
       COUNT(*)                 AS ride_count,
       COUNT(DISTINCT rider_id) AS rider_count,
       SUM(fee_krw)             AS billed_krw
FROM may18_a
GROUP BY ROLLUP (station_id)
ORDER BY GROUPING(station_id), station_id;
```

**실행 결과 07-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| scope | ride_count | rider_count | billed_krw |
|---|---:|---:|---:|
| S1 | 2 | 2 | 2000 |
| S2 | 2 | 2 | 500 |
| 지역 전체 | 4 | 3 | 2500 |

전체 줄의 이용자 수가 4가 아니라 3이에요. 위의 두 줄을 더한 게 아니라 **원본 네 줄에서 다시 센 값**이에요.

> [!note]- 더 깊이: `GROUPING()`이 필요한 까닭과 옛 문법
> `GROUPING(station_id)`는 "이 줄이 전체를 뜻하는 줄인가?"를 1과 0으로 답해요. `ROLLUP`의 전체 줄은 대여소 칸이 NULL이라서, 대여소가 진짜 NULL인 묶음과 구분하려고 써요. MySQL에는 `GROUP BY station_id WITH ROLLUP`이라는 옛 문법도 있어요.

### 7.7 틀려 보기: 조인 뒤에 묶으면 부풀린 흔적이 숨어요

![[DB-07_묶고_나면_안_보여요.svg]]

**SQL: 결제를 붙인 뒤 대여소로 묶기**

```sql
-- [07-08] 공통
SELECT m.station_id,
       COUNT(*)                    AS line_count,
       COUNT(DISTINCT m.rental_id) AS ride_count,
       SUM(m.fee_krw)              AS wrong_billed
FROM may18_a AS m
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = m.tenant_id
 AND p.rental_id = m.rental_id
 AND p.pay_state = 'CAPTURED'
GROUP BY m.station_id
ORDER BY m.station_id;
```

**실행 결과 07-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | line_count | ride_count | wrong_billed |
|---|---:|---:|---:|
| S1 | 3 | 2 | 3000 |
| S2 | 2 | 2 | 500 |

S1의 청구액이 2,000원에서 3,000원이 됐어요. 결과만 보면 이상한 줄이 없어요. 그래서 `line_count`와 `ride_count`를 나란히 두고 **다르면 멈춰요.**

### 7.8 실무로 넓히기

- **같은 이름, 다른 숫자.** 기획의 "이용자 수"와 운영의 "이용자 수"가 다르면 십중팔구 기간의 기준(시작? 반납?), 상태(타는 중 포함?), 중복 제거 범위가 달라요. SQL을 고치기 전에 정의를 한 줄로 적어 맞춰요.
- **묶음 기준에 지역을 빠뜨리지 않아요.** `GROUP BY station_id`만 쓰면 A의 S1과 B의 S1이 합쳐져요. 여러 지역을 함께 집계할 때는 `GROUP BY tenant_id, station_id`예요.
- **자바에서 집계하지 않기.** 대여 10만 건을 모두 가져와 `stream().collect(groupingBy(...))`로 세면 네트워크와 메모리를 다 써요. 집계는 데이터가 있는 곳에서 하고 결과만 받아요.
- **아주 큰 데이터의 고유 이용자 수**는 정확히 세는 비용이 커요. 그럴 때는 작은 오차를 받아들이는 근사 계산(예: HyperLogLog)을 쓰는 저장소도 있어요. 근사값이면 화면에 근사라고 적어요.

### 7.9 직접 해 보기

- **두 번 이상 빌린 이용자.** A 지역의 **전체 기간**에서, 두 번 이상 빌린 이용자와 그 사람의 대여 건수, 요금 합계를 구해 보세요. 타는 중인 대여도 건수에 넣어요. 몇 명이 나와야 할까요?
- **결제 성공률 두 가지.** 결제 시도 표에서 A 지역의 성공률을 "시도 기준"과 "대여 기준"(성공한 결제가 하나라도 있는 대여 ÷ 결제를 시도한 대여)으로 각각 구하고, 어느 쪽이 "결제가 잘 되고 있나?"에 더 가까운지 생각해 보세요.

> [!success]- 해설: 두 번 이상 빌린 이용자는 U1 한 명
> U1만 네 건(R01, R02, R04, R07)이에요. 요금은 900 + 1,000 + 500 + 700 = 3,100원이에요.
>
> ```sql
> -- [07-09] 공통
> SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
> FROM rental
> WHERE tenant_id = 'A'
> GROUP BY rider_id
> HAVING COUNT(*) >= 2
> ORDER BY rider_id;
> ```
>
> **실행 결과 07-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | ride_count | billed_krw |
> |---|---:|---:|
> | U1 | 4 | 3100 |
>
> `tenant_id` 조건을 빠뜨리면 B 지역의 U1까지 합쳐져 5건, 11,100원이 돼요. 번호가 같아도 다른 사람이에요.

> [!success]- 해설: 결제 성공률은 80.0%와 100.0%
> 시도 5번 중 4번 성공이라 80.0%, 대여 3건(R02, R03, R04)은 모두 성공이 하나 이상 있어 100.0%예요.
>
> ```sql
> -- [07-10] 공통
> SELECT ROUND(100.0 * COUNT(CASE WHEN pay_state = 'CAPTURED' THEN 1 END) / NULLIF(COUNT(*), 0), 1) AS attempt_pct,
>        ROUND(100.0 * COUNT(DISTINCT CASE WHEN pay_state = 'CAPTURED' THEN rental_id END)
>              / NULLIF(COUNT(DISTINCT rental_id), 0), 1) AS rental_pct
> FROM payment_attempt
> WHERE tenant_id = 'A';
> ```
>
> **실행 결과 07-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | attempt_pct | rental_pct |
> |---:|---:|
> | 80.0 | 100.0 |
>
> 카드사 연동의 안정성을 보려면 시도 기준이, 이용자가 결국 결제에 성공했는지 보려면 대여 기준이 맞아요. 다만 대여 기준 100%에도 R04는 200원만 냈다는 사실이 숨어 있어요. 숫자 하나로 모든 질문에 답할 수는 없어요.

**맞았는지 판정하는 법.** 비율을 구하면 분자와 분모를 따로 출력해 손으로 나눠 봐요.

더 풀어 보기: [[DB_연습문제#문제 07. 묶을 때 빠지는 값|문제 07]], [[DB_연습문제#문제 08. 두 번 넘게 온 사람|문제 08]], [[DB_연습문제#문제 09. 한 줄에 두 조건 세기|문제 09]]

### 7.10 복습하고 넘어가기

**핵심 세 문장**

1. `GROUP BY` 뒤의 한 줄은 묶음 하나예요. 묶음 안의 개별 값은 더 이상 말할 수 없어요.
2. `WHERE`는 줄을, `HAVING`은 묶음을 걸러요.
3. 고유 인원, 평균, 비율은 더해서 합칠 수 없어요. 원본에서 다시 세요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`COUNT(1)`이 `COUNT(*)`보다 빠르다" | 뜻이 같아요. MySQL 문서도 InnoDB가 둘을 같은 방식으로 처리한다고 해요 |
| "`HAVING`은 `WHERE`의 다른 이름이다" | 묶기 전과 후예요. 바꿔 쓰면 다른 질문이 돼요 |
| "묶으면 0건인 대여소도 나온다" | 줄이 없으면 묶음도 없어요 |

**면접 질문.** "일별 이용자 수만 저장한 표로 월간 이용자 수를 구할 수 있나요?" 이어지는 질문: "그럼 무엇을 저장해야 하나요?" 모범 답변은 [[DB_면접_문제집#면접 07. 일별 이용자 수만 저장한 표로 월간 이용자 수를 구할 수 있나요?|면접 07]]에 있어요.

**근거.** `ONLY_FULL_GROUP_BY`와 `HAVING` 별칭은 [MySQL 8.4 MySQL Handling of GROUP BY](https://dev.mysql.com/doc/refman/8.4/en/group-by-handling.html), `ROLLUP`과 `GROUPING()`은 [MySQL 8.4 GROUP BY Modifiers](https://dev.mysql.com/doc/refman/8.4/en/group-by-modifiers.html)와 [PostgreSQL 17 Table Expressions](https://www.postgresql.org/docs/17/queries-table-expressions.html#QUERIES-GROUPING-SETS), `COUNT(1)` 설명은 [MySQL 8.4 Aggregate Function Descriptions](https://dev.mysql.com/doc/refman/8.4/en/aggregate-functions.html)에서 확인했어요.

**다음 부로.** 표 하나로 할 수 있는 일을 다 배웠어요. S3과 S4를 0건으로 보여 주고, 결제를 틀리지 않게 붙이려면 표를 이어야 해요. 3부의 [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]에서 00장의 사고를 직접 고쳐요.
