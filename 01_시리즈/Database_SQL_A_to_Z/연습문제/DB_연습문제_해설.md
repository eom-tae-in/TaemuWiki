---
title: Database & SQL A to Z 연습문제 해설
tags: [database]
checked: 2026-12-23
---

# Database & SQL A to Z 연습문제 해설

**정답보다 틀린 답을 먼저 이해해요. 어떤 줄이 그 답을 깨뜨리는지 말할 수 있으면 다음 문제도 풀려요.**

| 풀이마다 있는 것 | 읽는 법 |
|---|---|
| 굵은 한 문장 | 이 문제에서 가져갈 생각 |
| SQL과 결과 | 두 제품, 두 데이터에서 **직접 실행한** 결과예요. 변형 데이터의 결과는 접어 뒀어요 |
| 이렇게 쓰면 틀려요 | 자주 나오는 오답과, 그 오답을 실제로 돌린 결과 |
| 다른 풀이 | 같은 답을 내는 다른 길과 고르는 기준 |

결과는 문제마다 처음 데이터에서 실행하고 되돌린 것이에요. 문제는 [[DB_연습문제|연습문제]]에 있어요.

## 입문 풀이

한 표에서 고르고, 세고, 묶고, 이름을 붙여요.

### 풀이 01. 우리 지역 대여소만

**한 줄을 하나로 정하는 열이 둘이면, 조건에도 둘이 필요해요.**

**SQL: 지역을 먼저 좁히기**

```sql
-- [W1-01] 공통 (연습 DB)
SELECT station_id, name_ko
FROM station
WHERE tenant_id = 'A'
ORDER BY station_id;
```

**실행 결과 W1-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | name_ko |
|---|---|
| S1 | 가람역 |
| S2 | 도서관 |
| S3 | 시청 |
| S4 | 공원 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | name_ko |
> |---|---|
> | S1 | 가람역 |
> | S2 | 도서관 |
> | S3 | 시청 |
> | S4 | 공원 |
> | S5 | 강변 |

**이렇게 쓰면 틀려요.** 지역을 빼면 B 지역의 강변이 섞여요. 이름만 봐서는 남의 지역인지 알 수 없어요.

> [!failure]- 틀린 SQL과 결과: 지역 조건이 없음
> ```sql
> -- [W1-01x] 공통 (연습 DB)
> SELECT station_id, name_ko FROM station ORDER BY station_id, tenant_id;
> ```
>
> **실행 결과 W1-01x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | name_ko |
> |---|---|
> | S1 | 가람역 |
> | S1 | 강변 |
> | S2 | 도서관 |
> | S3 | 시청 |
> | S4 | 공원 |
>
> 변형 데이터
>
> **실행 결과 W1-01x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | name_ko |
> |---|---|
> | S1 | 가람역 |
> | S1 | 강변 |
> | S1 | 항구 |
> | S2 | 도서관 |
> | S2 | 시장 |
> | S3 | 시청 |
> | S4 | 공원 |
> | S5 | 강변 |

> [!note]- 더 깊이: 이름순으로 세우면 제품마다 순서가 달라요
> `ORDER BY name_ko`로 바꾸면 MySQL은 가람역, 공원, 도서관, 시청의 가나다순이에요. 이 실습의 PostgreSQL은 공원, 시청, 가람역, 도서관이 나와요. 컨테이너의 기본 정렬 규칙(`en_US.utf8`)이 한글을 가나다순으로 놓지 않기 때문이에요. 한국어 이름순이 필요하면 정렬 규칙을 정해 줘요([[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?|02장]]).
>
> ```sql
> -- [W1-01c] PostgreSQL (연습 DB)
> SELECT station_id, name_ko FROM station
> WHERE tenant_id = 'A' ORDER BY name_ko COLLATE "ko-x-icu";
> ```
>
> **실행 결과 W1-01c** · PostgreSQL 17.12에서 직접 실행
>
> | station_id | name_ko |
> |---|---|
> | S1 | 가람역 |
> | S4 | 공원 |
> | S2 | 도서관 |
> | S3 | 시청 |

문제: [[DB_연습문제#문제 01. 우리 지역 대여소만|문제 01]]

### 풀이 02. 양 끝을 포함하는 범위

**`BETWEEN`은 양 끝을 모두 포함해요.**

**SQL: 500원 이상 1,000원 이하**

```sql
-- [W1-02] 공통 (연습 DB)
SELECT rental_id, station_id, fee_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND fee_krw BETWEEN 500 AND 1000
ORDER BY fee_krw DESC, rental_id;
```

**실행 결과 W1-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | station_id | fee_krw |
|---|---|---:|
| R02 | S1 | 1000 |
| R03 | S1 | 1000 |
| R01 | S1 | 900 |
| R07 | S1 | 700 |
| R04 | S2 | 500 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | station_id | fee_krw |
> |---|---|---:|
> | R09 | S1 | 800 |
> | R08 | S1 | 700 |
> | R12 | S3 | 700 |
> | R07 | S3 | 500 |

**이렇게 쓰면 틀려요.** "이상"과 "이하"를 `>`와 `<`로 쓰면 경계에 있는 대여가 빠져요. 기본 데이터에서는 다섯 건 가운데 **세 건**이 사라져요.

> [!failure]- 틀린 SQL과 결과: 등호를 빠뜨림
> ```sql
> -- [W1-02x] 공통 (연습 DB)
> SELECT rental_id, station_id, fee_krw
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
>   AND fee_krw > 500 AND fee_krw < 1000
> ORDER BY fee_krw DESC, rental_id;
> ```
>
> **실행 결과 W1-02x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | station_id | fee_krw |
> |---|---|---:|
> | R01 | S1 | 900 |
> | R07 | S1 | 700 |
>
> 변형 데이터
>
> **실행 결과 W1-02x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | station_id | fee_krw |
> |---|---|---:|
> | R09 | S1 | 800 |
> | R08 | S1 | 700 |
> | R12 | S3 | 700 |

요금은 정수라서 `BETWEEN`이 잘 맞아요. **시각에는 쓰지 않아요.** 하루의 끝을 포함할지 뺄지가 문제가 되거든요. 한국 시각의 하루를 고르는 [[DB_연습문제#문제 04. 한국 시각의 하루|문제 04]]에서 봐요.

문제: [[DB_연습문제#문제 02. 양 끝을 포함하는 범위|문제 02]]

### 풀이 03. 무료와 미정은 달라요

**NULL은 `= NULL`로 찾아지지 않아요. `IS NULL`로 물어요.**

**SQL: NULL부터 묻기**

```sql
-- [W1-03] 공통 (연습 DB)
SELECT rental_id,
       CASE WHEN fee_krw IS NULL THEN '미정'
            WHEN fee_krw = 0     THEN '무료'
            ELSE '유료' END AS fee_kind
FROM rental
WHERE tenant_id = 'A'
ORDER BY rental_id;
```

**실행 결과 W1-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_kind |
|---|---|
| R01 | 유료 |
| R02 | 유료 |
| R03 | 유료 |
| R04 | 유료 |
| R05 | 무료 |
| R06 | 미정 |
| R07 | 유료 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | fee_kind |
> |---|---|
> | R01 | 유료 |
> | R02 | 유료 |
> | R03 | 유료 |
> | R04 | 유료 |
> | R05 | 무료 |
> | R06 | 미정 |
> | R07 | 유료 |
> | R08 | 유료 |
> | R09 | 유료 |
> | R10 | 유료 |
> | R11 | 미정 |
> | R12 | 유료 |

**이렇게 쓰면 틀려요.** `CASE fee_krw WHEN NULL`은 속으로 `fee_krw = NULL`을 물어요. 답은 늘 "모름"이라서 `ELSE`로 떨어지고, **타는 중인 R06이 유료가 돼요.** 오류도 나지 않아요.

> [!failure]- 틀린 SQL과 결과: 값을 견주는 CASE
> ```sql
> -- [W1-03x] 공통 (연습 DB)
> SELECT rental_id,
>        CASE fee_krw WHEN NULL THEN '미정'
>                     WHEN 0    THEN '무료'
>                     ELSE '유료' END AS fee_kind
> FROM rental
> WHERE tenant_id = 'A'
> ORDER BY rental_id;
> ```
>
> **실행 결과 W1-03x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | fee_kind |
> |---|---|
> | R01 | 유료 |
> | R02 | 유료 |
> | R03 | 유료 |
> | R04 | 유료 |
> | R05 | 무료 |
> | R06 | 유료 |
> | R07 | 유료 |
>
> 변형 데이터
>
> **실행 결과 W1-03x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | fee_kind |
> |---|---|
> | R01 | 유료 |
> | R02 | 유료 |
> | R03 | 유료 |
> | R04 | 유료 |
> | R05 | 무료 |
> | R06 | 유료 |
> | R07 | 유료 |
> | R08 | 유료 |
> | R09 | 유료 |
> | R10 | 유료 |
> | R11 | 유료 |
> | R12 | 유료 |

문제: [[DB_연습문제#문제 03. 무료와 미정은 달라요|문제 03]]

### 풀이 04. 한국 시각의 하루

**시작은 포함하고 끝은 빼요. 하루가 겹치지도, 비지도 않아요.**

**SQL: 열은 그대로, 경계를 9시간 앞으로**

```sql
-- [W1-04] 공통 (연습 DB)
SELECT rental_id, started_utc,
       started_utc + INTERVAL '9' HOUR AS started_kst
FROM rental
WHERE tenant_id = 'A'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY started_utc, rental_id;
```

**실행 결과 W1-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc | started_kst |
|---|---|---|
| R02 | 2026-05-17 15:00:00 | 2026-05-18 00:00:00 |
| R03 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |
| R04 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |
| R06 | 2026-05-18 06:00:00 | 2026-05-18 15:00:00 |
| R05 | 2026-05-18 14:59:59 | 2026-05-18 23:59:59 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc | started_kst |
> |---|---|---|
> | R02 | 2026-05-17 15:00:00 | 2026-05-18 00:00:00 |
> | R03 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |
> | R04 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |
> | R05 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |
> | R06 | 2026-05-18 06:00:00 | 2026-05-18 15:00:00 |
> | R07 | 2026-05-18 14:59:59 | 2026-05-18 23:59:59 |

**이렇게 쓰면 틀려요.** 끝을 포함하면 한국 시각 19일 0시 정각에 시작한 대여까지 들어와요. 그 대여는 19일의 통계에도 들어가서 **두 번** 세어져요.

> [!failure]- 틀린 SQL과 결과: BETWEEN으로 하루를 자름
> ```sql
> -- [W1-04x] 공통 (연습 DB)
> SELECT rental_id, started_utc
> FROM rental
> WHERE tenant_id = 'A'
>   AND started_utc BETWEEN '2026-05-17 15:00:00' AND '2026-05-18 15:00:00'
> ORDER BY started_utc, rental_id;
> ```
>
> **실행 결과 W1-04x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R02 | 2026-05-17 15:00:00 |
> | R03 | 2026-05-18 00:00:00 |
> | R04 | 2026-05-18 00:00:00 |
> | R06 | 2026-05-18 06:00:00 |
> | R05 | 2026-05-18 14:59:59 |
> | R07 | 2026-05-18 15:00:00 |
>
> 변형 데이터
>
> **실행 결과 W1-04x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc |
> |---|---|
> | R02 | 2026-05-17 15:00:00 |
> | R03 | 2026-05-18 00:00:00 |
> | R04 | 2026-05-18 00:00:00 |
> | R05 | 2026-05-18 00:00:00 |
> | R06 | 2026-05-18 06:00:00 |
> | R07 | 2026-05-18 14:59:59 |
> | R08 | 2026-05-18 15:00:00 |

끝을 `23:59:59`로 적는 방법도 피해요. 열이 밀리초까지 담으면 `23:59:59.500`이 빠져요. `started_utc`에 함수를 씌우지 않은 까닭은 인덱스를 쓰기 위해서예요([[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

문제: [[DB_연습문제#문제 04. 한국 시각의 하루|문제 04]]

### 풀이 05. 한 사람은 무엇으로 정해지나

**`DISTINCT`는 고른 열 전체로 같은지 판단해요.**

**SQL: 지역과 번호를 함께**

```sql
-- [W1-05] 공통 (연습 DB)
SELECT DISTINCT tenant_id, rider_id
FROM rental
ORDER BY tenant_id, rider_id;
```

**실행 결과 W1-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | rider_id |
|---|---|
| A | U1 |
| A | U2 |
| A | U3 |
| A | U4 |
| B | U1 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | rider_id |
> |---|---|
> | A | U1 |
> | A | U2 |
> | A | U3 |
> | A | U4 |
> | A | U5 |
> | B | U1 |
> | B | U2 |
> | B | U9 |

**이렇게 쓰면 틀려요.** `rider_id`만 고르면 A 지역의 U1과 B 지역의 U1이 한 사람이 돼요. 다섯 명이 **네 명**이 돼요.

> [!failure]- 틀린 SQL과 결과: 번호만 고름
> ```sql
> -- [W1-05x] 공통 (연습 DB)
> SELECT DISTINCT rider_id FROM rental ORDER BY rider_id;
> ```
>
> **실행 결과 W1-05x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id |
> |---|
> | U1 |
> | U2 |
> | U3 |
> | U4 |
>
> 변형 데이터
>
> **실행 결과 W1-05x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id |
> |---|
> | U1 |
> | U2 |
> | U3 |
> | U4 |
> | U5 |
> | U9 |

문제: [[DB_연습문제#문제 05. 한 사람은 무엇으로 정해지나|문제 05]]

### 풀이 06. 시각이 같을 때의 '가장 최근'

**시각이 같은 줄이 있으면, 마지막에 겹치지 않는 열로 순서를 정해요.**

**SQL: 동률까지 순서를 정하기**

```sql
-- [W1-06] 공통 (연습 DB)
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
  AND started_utc < '2026-05-18 09:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 1;
```

**실행 결과 W1-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc |
|---|---|
| R04 | 2026-05-18 00:00:00 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc |
> |---|---|
> | R05 | 2026-05-18 00:00:00 |

**이렇게 쓰면 틀려요.** 시각이 같은 줄 가운데 어느 것이 나올지는 **정해져 있지 않아요.** 이번에는 두 데이터에서 모두 R03이 나왔어요. 맞는 답은 기본이 R04, 변형이 R05예요. 우연히 맞게 나온 날에도 인덱스나 데이터가 바뀌면 달라질 수 있어요.

> [!failure]- 틀린 SQL과 결과: 시각만으로 정렬
> ```sql
> -- [W1-06x] 공통 (연습 DB)
> SELECT rental_id, started_utc
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
>   AND started_utc < '2026-05-18 09:00:00'
> ORDER BY started_utc DESC
> LIMIT 1;
> ```
>
> **실행 결과 W1-06x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R03 | 2026-05-18 00:00:00 |
>
> 변형 데이터
>
> **실행 결과 W1-06x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc |
> |---|---|
> | R03 | 2026-05-18 00:00:00 |

`SELECT MAX(started_utc), rental_id`로도 안 돼요. 가장 큰 시각은 알지만 그 줄의 번호는 따로 찾아야 해요. MySQL의 기본 설정과 PostgreSQL은 이런 문장을 오류로 막아요([[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?|07장]]).

문제: [[DB_연습문제#문제 06. 시각이 같을 때의 '가장 최근'|문제 06]]

### 풀이 07. 묶을 때 빠지는 값

**`COUNT(*)`는 줄을 세고, `COUNT(열)`은 NULL이 아닌 값을 세요.**

**SQL: 세는 대상을 나누기**

```sql
-- [W1-07] 공통 (연습 DB)
SELECT station_id,
       COUNT(*)                   AS started_count,
       COUNT(fee_krw)             AS closed_count,
       COALESCE(SUM(fee_krw), 0)  AS billed_krw
FROM rental
WHERE tenant_id = 'A'
GROUP BY station_id
ORDER BY station_id;
```

**실행 결과 W1-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | started_count | closed_count | billed_krw |
|---|---:|---:|---:|
| S1 | 4 | 4 | 3600 |
| S2 | 2 | 2 | 500 |
| S3 | 1 | 0 | 0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | started_count | closed_count | billed_krw |
> |---|---:|---:|---:|
> | S1 | 5 | 5 | 5700 |
> | S2 | 3 | 2 | 1500 |
> | S3 | 3 | 2 | 1200 |
> | S5 | 1 | 1 | 2000 |

**이렇게 쓰면 틀려요.** S3에는 타는 중인 대여만 있어요. 반납 건수가 1로 부풀고, 합계는 0이 아니라 **NULL**이에요. 합칠 값이 하나도 없으면 `SUM`은 NULL을 돌려줘요.

> [!failure]- 틀린 SQL과 결과: COUNT(*)와 SUM만 씀
> ```sql
> -- [W1-07x] 공통 (연습 DB)
> SELECT station_id, COUNT(*) AS started_count,
>        COUNT(*) AS closed_count, SUM(fee_krw) AS billed_krw
> FROM rental
> WHERE tenant_id = 'A'
> GROUP BY station_id
> ORDER BY station_id;
> ```
>
> **실행 결과 W1-07x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | started_count | closed_count | billed_krw |
> |---|---:|---:|---:|
> | S1 | 4 | 4 | 3600 |
> | S2 | 2 | 2 | 500 |
> | S3 | 1 | 1 | NULL |
>
> 변형 데이터
>
> **실행 결과 W1-07x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | started_count | closed_count | billed_krw |
> |---|---:|---:|---:|
> | S1 | 5 | 5 | 5700 |
> | S2 | 3 | 3 | 1500 |
> | S3 | 3 | 3 | 1200 |
> | S5 | 1 | 1 | 2000 |

`COUNT(fee_krw)`가 반납 건수와 같은 것은 **"타는 중이면 요금이 NULL"이라는 제약** 덕분이에요. 그 약속이 없는 표에서는 `SUM(CASE WHEN ride_state = 'CLOSED' THEN 1 ELSE 0 END)`처럼 상태를 직접 물어요.

문제: [[DB_연습문제#문제 07. 묶을 때 빠지는 값|문제 07]]

### 풀이 08. 두 번 넘게 온 사람

**`WHERE`는 묶기 전의 줄을, `HAVING`은 묶은 뒤의 줄을 걸러요.**

**SQL: 반납한 것만 묶고, 두 번 이상만 남기기**

```sql
-- [W1-08] 공통 (연습 DB)
SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
GROUP BY rider_id
HAVING COUNT(*) >= 2
ORDER BY ride_count DESC, rider_id;
```

**실행 결과 W1-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rider_id | ride_count | billed_krw |
|---|---:|---:|
| U1 | 4 | 3100 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | ride_count | billed_krw |
> |---|---:|---:|
> | U1 | 4 | 5000 |
> | U2 | 3 | 4000 |
> | U3 | 2 | 700 |

**이렇게 쓰면 틀려요.** 상태 조건이 없는데도 기본 데이터에서는 **우연히 맞아요.** 변형 데이터의 U5는 한 번 반납하고 한 번 타는 중이라 끼어들어요. 한 데이터에서 맞았다고 끝내면 안 되는 까닭이에요.

> [!failure]- 틀린 SQL과 결과: 타는 중인 대여까지 셈
> ```sql
> -- [W1-08x] 공통 (연습 DB)
> SELECT rider_id, COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
> FROM rental
> WHERE tenant_id = 'A'
> GROUP BY rider_id
> HAVING COUNT(*) >= 2
> ORDER BY ride_count DESC, rider_id;
> ```
>
> **실행 결과 W1-08x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | ride_count | billed_krw |
> |---|---:|---:|
> | U1 | 4 | 3100 |
>
> 변형 데이터
>
> **실행 결과 W1-08x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | ride_count | billed_krw |
> |---|---:|---:|
> | U1 | 4 | 5000 |
> | U2 | 3 | 4000 |
> | U3 | 2 | 700 |
> | U5 | 2 | 700 |

문제: [[DB_연습문제#문제 08. 두 번 넘게 온 사람|문제 08]]

### 풀이 09. 한 줄에 두 조건 세기

**조건마다 1과 0으로 바꿔 더하면, 한 번 읽고 여러 가지를 세요.**

**SQL: 조건을 1과 0으로 바꾸기**

```sql
-- [W1-09] 공통 (연습 DB)
SELECT tenant_id,
       COUNT(*) AS try_count,
       SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END) AS ok_count,
       ROUND(100.0 * SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END)
             / COUNT(*), 1) AS ok_percent
FROM payment_attempt
GROUP BY tenant_id
ORDER BY tenant_id;
```

**실행 결과 W1-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | try_count | ok_count | ok_percent |
|---|---:|---:|---:|
| A | 5 | 4 | 80.0 |
| B | 1 | 1 | 100.0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | try_count | ok_count | ok_percent |
> |---|---:|---:|---:|
> | A | 13 | 10 | 76.9 |
> | B | 1 | 0 | 0.0 |

**이렇게 쓰면 틀려요.** `COUNT(pay_state = 'CAPTURED')`는 참인 것을 세지 않아요. 거짓도 NULL이 아니라서 **모두** 세요.

> [!failure]- 틀린 SQL과 결과: COUNT에 조건식을 넣음
> ```sql
> -- [W1-09x] 공통 (연습 DB)
> SELECT tenant_id, COUNT(*) AS try_count,
>        COUNT(pay_state = 'CAPTURED') AS ok_count
> FROM payment_attempt
> GROUP BY tenant_id
> ORDER BY tenant_id;
> ```
>
> **실행 결과 W1-09x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | try_count | ok_count |
> |---|---:|---:|
> | A | 5 | 5 |
> | B | 1 | 1 |
>
> 변형 데이터
>
> **실행 결과 W1-09x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | try_count | ok_count |
> |---|---:|---:|
> | A | 13 | 13 |
> | B | 1 | 1 |

**정수 나눗셈도 조심해요.** PostgreSQL은 정수끼리 나누면 소수를 버려서 4 ÷ 5가 0이에요. MySQL의 `/`는 소수로 나눠요. `100.0`을 먼저 곱하면 두 제품에서 같은 답이 나와요.

> [!failure]- 틀린 SQL과 결과: 정수끼리 먼저 나눔 (PostgreSQL)
> ```sql
> -- [W1-09y] PostgreSQL (연습 DB)
> SELECT tenant_id,
>        SUM(CASE WHEN pay_state = 'CAPTURED' THEN 1 ELSE 0 END)
>          / COUNT(*) * 100 AS ok_percent
> FROM payment_attempt
> GROUP BY tenant_id
> ORDER BY tenant_id;
> ```
>
> **실행 결과 W1-09y** · PostgreSQL 17.12에서 직접 실행
>
> | tenant_id | ok_percent |
> |---|---:|
> | A | 0 |
> | B | 100 |

문제: [[DB_연습문제#문제 09. 한 줄에 두 조건 세기|문제 09]]

### 풀이 10. 대여에 이름 붙이기

**기본키의 열을 모두 이어야 한 줄이 한 줄로 남아요.**

**SQL: 두 열로 잇기**

```sql
-- [W1-10] 공통 (연습 DB)
SELECT r.rental_id, s.name_ko
FROM rental r
JOIN station s
  ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
ORDER BY r.rental_id;
```

**실행 결과 W1-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | name_ko |
|---|---|
| R01 | 가람역 |
| R02 | 가람역 |
| R03 | 가람역 |
| R04 | 도서관 |
| R05 | 도서관 |
| R07 | 가람역 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | name_ko |
> |---|---|
> | R01 | 가람역 |
> | R02 | 가람역 |
> | R03 | 가람역 |
> | R04 | 도서관 |
> | R05 | 도서관 |
> | R07 | 시청 |
> | R08 | 가람역 |
> | R09 | 가람역 |
> | R10 | 강변 |
> | R12 | 시청 |

**이렇게 쓰면 틀려요.** 여섯 줄이 **열 줄**이 돼요. A 지역의 S1 대여마다 B 지역의 강변도 붙었어요. 지역이 하나 더 있는 변형 데이터에서는 22줄이에요.

> [!failure]- 틀린 SQL과 결과: 대여소 번호만 이음
> ```sql
> -- [W1-10x] 공통 (연습 DB)
> SELECT r.rental_id, s.tenant_id, s.name_ko
> FROM rental r
> JOIN station s ON s.station_id = r.station_id
> WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
> ORDER BY r.rental_id, s.tenant_id;
> ```
>
> **실행 결과 W1-10x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | tenant_id | name_ko |
> |---|---|---|
> | R01 | A | 가람역 |
> | R01 | B | 강변 |
> | R02 | A | 가람역 |
> | R02 | B | 강변 |
> | R03 | A | 가람역 |
> | R03 | B | 강변 |
> | R04 | A | 도서관 |
> | R05 | A | 도서관 |
> | R07 | A | 가람역 |
> | R07 | B | 강변 |
>
> 변형 데이터
>
> **실행 결과 W1-10x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | tenant_id | name_ko |
> |---|---|---|
> | R01 | A | 가람역 |
> | R01 | B | 강변 |
> | R01 | C | 항구 |
> | R02 | A | 가람역 |
> | R02 | B | 강변 |
> | R02 | C | 항구 |
> | R03 | A | 가람역 |
> | R03 | B | 강변 |
> | R03 | C | 항구 |
> | R04 | A | 도서관 |
> | R04 | B | 시장 |
> | R05 | A | 도서관 |
> | R05 | B | 시장 |
> | R07 | A | 시청 |
> | R08 | A | 가람역 |
> | R08 | B | 강변 |
> | R08 | C | 항구 |
> | R09 | A | 가람역 |
> | R09 | B | 강변 |
> | R09 | C | 항구 |
> | R10 | A | 강변 |
> | R12 | A | 시청 |

줄 수를 먼저 맞춰 봐요. 이름만 붙이는 조인은 **앞뒤의 줄 수가 같아야** 해요. 외래키가 있어서 짝이 없는 대여도 없어요.

문제: [[DB_연습문제#문제 10. 대여에 이름 붙이기|문제 10]]

### 풀이 11. 한 번도 안 빌린 곳

**짝이 없는 줄을 찾을 때도 짝을 정하는 열은 모두 필요해요.**

**SQL: 붙여 보고 짝이 없는 것만**

```sql
-- [W1-11] 공통 (연습 DB)
SELECT s.tenant_id, s.station_id, s.name_ko
FROM station s
LEFT JOIN rental r
  ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
WHERE r.rental_id IS NULL
ORDER BY s.tenant_id, s.station_id;
```

**실행 결과 W1-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | station_id | name_ko |
|---|---|---|
| A | S4 | 공원 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | station_id | name_ko |
> |---|---|---|
> | A | S4 | 공원 |
> | C | S1 | 항구 |

> [!note]- 다른 풀이: `NOT EXISTS`
> "그런 대여가 없다"를 그대로 옮긴 모양이에요. 줄이 늘어날 걱정이 없어서 조건이 많아져도 읽기 쉬워요.
>
> ```sql
> -- [W1-11b] 공통 (연습 DB)
> SELECT s.tenant_id, s.station_id, s.name_ko
> FROM station s
> WHERE NOT EXISTS (
>     SELECT 1 FROM rental r
>     WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id)
> ORDER BY s.tenant_id, s.station_id;
> ```
>
> **실행 결과 W1-11b** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | station_id | name_ko |
> |---|---|---|
> | A | S4 | 공원 |
> | C | S1 | 항구 |

**이렇게 쓰면 틀려요.** 변형 데이터에서 C 지역의 항구가 빠져요. 다른 지역의 S1에 대여가 있어서 "S1은 빌린 적이 있다"고 판단했어요. 게다가 `NOT IN`은 목록에 NULL이 하나라도 있으면 **0줄**이 돼요([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]).

> [!failure]- 틀린 SQL과 결과: 번호만으로 NOT IN
> ```sql
> -- [W1-11x] 공통 (연습 DB)
> SELECT s.tenant_id, s.station_id, s.name_ko
> FROM station s
> WHERE s.station_id NOT IN (SELECT station_id FROM rental)
> ORDER BY s.tenant_id, s.station_id;
> ```
>
> **실행 결과 W1-11x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | station_id | name_ko |
> |---|---|---|
> | A | S4 | 공원 |
>
> 변형 데이터
>
> **실행 결과 W1-11x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | station_id | name_ko |
> |---|---|---|
> | A | S4 | 공원 |

`WHERE r.rental_id IS NULL`에는 NULL일 수 없는 열을 써요. `r.fee_krw IS NULL`이라고 쓰면 타는 중인 대여까지 "짝이 없음"이 돼요.

문제: [[DB_연습문제#문제 11. 한 번도 안 빌린 곳|문제 11]]

### 풀이 12. 한 번만 반납되게

**바꾸기 전의 상태를 `UPDATE`의 조건에 넣어요. 두 번째는 바꿀 줄이 없어요.**

**SQL: 타는 중일 때만 반납**

```sql
-- [W1-12] 공통 (연습 DB)
UPDATE rental
SET ride_state = 'CLOSED', fee_krw = 1500
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
UPDATE rental
SET ride_state = 'CLOSED', fee_krw = 9900
WHERE tenant_id = 'A' AND rental_id = 'R06' AND ride_state = 'OPEN';
SELECT rental_id, ride_state, fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R06';
```

**실행 결과 W1-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
> UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500 WHERE tenant_id = ' …
MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
PostgreSQL UPDATE 1

> UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900 WHERE tenant_id = ' …
MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
PostgreSQL UPDATE 0
```

| rental_id | ride_state | fee_krw |
|---|---|---:|
| R06 | CLOSED | 1500 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W1-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행 (변형 데이터) <!--옵션 변형-->
>
> ```text
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500 WHERE tenant_id = ' …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900 WHERE tenant_id = ' …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
> ```
>
> | rental_id | ride_state | fee_krw |
> |---|---|---:|
> | R06 | CLOSED | 1500 |

**바뀐 줄 수가 곧 답이에요.** 1줄이면 내가 반납했고, 0줄이면 이미 반납됐거나 그런 대여가 없는 거예요. 앱은 0줄일 때 현재 상태를 조회해서 둘을 구분해요([[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]).

**이렇게 쓰면 틀려요.** 늦게 온 요청이 요금을 **9,900원으로 덮어써요.** 변형 데이터에는 B 지역에도 R06이 있어서 첫 문장이 2줄을 바꿨어요. 남의 지역까지 반납시킨 거예요.

> [!failure]- 틀린 SQL과 결과: 상태와 지역을 확인하지 않음
> ```sql
> -- [W1-12x] 공통 (연습 DB)
> UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500
> WHERE rental_id = 'R06';
> UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900
> WHERE rental_id = 'R06';
> SELECT rental_id, ride_state, fee_krw FROM rental
> WHERE tenant_id = 'A' AND rental_id = 'R06';
> ```
>
> **실행 결과 W1-12x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500 WHERE rental_id = ' …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900 WHERE rental_id = ' …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | rental_id | ride_state | fee_krw |
> |---|---|---:|
> | R06 | CLOSED | 9900 |
>
> 변형 데이터
>
> **실행 결과 W1-12x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행 (변형 데이터) <!--옵션 변형-->
>
> ```text
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 1500 WHERE rental_id = ' …
> MySQL      Query OK, 2 rows affected (Rows matched: 2  Changed: 2  Warnings: 0)
> PostgreSQL UPDATE 2
>
> > UPDATE rental SET ride_state = 'CLOSED', fee_krw = 9900 WHERE rental_id = ' …
> MySQL      Query OK, 2 rows affected (Rows matched: 2  Changed: 2  Warnings: 0)
> PostgreSQL UPDATE 2
> ```
>
> | rental_id | ride_state | fee_krw |
> |---|---|---:|
> | R06 | CLOSED | 9900 |

문제: [[DB_연습문제#문제 12. 한 번만 반납되게|문제 12]]

## 활용 풀이

줄 하나의 뜻을 정하고 단계로 나눠요.

### 풀이 13. 미수금 목록

**결제를 대여마다 한 줄로 접은 다음에 붙여요.**

**SQL: 접고, 붙이고, 빼기**

```sql
-- [W2-13] 공통 (연습 DB)
SELECT r.rental_id, r.fee_krw,
       COALESCE(p.paid_krw, 0)             AS paid_krw,
       r.fee_krw - COALESCE(p.paid_krw, 0) AS due_krw
FROM rental r
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.fee_krw > COALESCE(p.paid_krw, 0)
ORDER BY due_krw DESC, r.rental_id;
```

**실행 결과 W2-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | paid_krw | due_krw |
|---|---:|---:|---:|
| R01 | 900 | 0 | 900 |
| R07 | 700 | 0 | 700 |
| R04 | 500 | 200 | 300 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-13** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | fee_krw | paid_krw | due_krw |
> |---|---:|---:|---:|
> | R04 | 1500 | 0 | 1500 |
> | R10 | 2000 | 1000 | 1000 |
> | R08 | 700 | 300 | 400 |

**이렇게 쓰면 틀려요.** 다 낸 R02가 **두 번**(남은 돈 600원, 400원) 나오고, 한 푼도 안 낸 R01과 R07은 짝이 없어 사라져요. 정작 받아야 할 1,600원이 목록에 없어요.

> [!failure]- 틀린 SQL과 결과: 결제를 바로 붙임
> ```sql
> -- [W2-13x] 공통 (연습 DB)
> SELECT r.rental_id, r.fee_krw, p.amount_krw AS paid_krw,
>        r.fee_krw - p.amount_krw AS due_krw
> FROM rental r
> JOIN payment_attempt p
>   ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
>  AND p.pay_state = 'CAPTURED'
> WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
>   AND r.fee_krw > p.amount_krw
> ORDER BY due_krw DESC, r.rental_id, p.attempt_id;
> ```
>
> **실행 결과 W2-13x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | fee_krw | paid_krw | due_krw |
> |---|---:|---:|---:|
> | R02 | 1000 | 400 | 600 |
> | R02 | 1000 | 600 | 400 |
> | R04 | 500 | 200 | 300 |
>
> 변형 데이터
>
> **실행 결과 W2-13x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | fee_krw | paid_krw | due_krw |
> |---|---:|---:|---:|
> | R02 | 1500 | 500 | 1000 |
> | R02 | 1500 | 500 | 1000 |
> | R02 | 1500 | 500 | 1000 |
> | R10 | 2000 | 1000 | 1000 |
> | R08 | 700 | 300 | 400 |

`WHERE`에 `due_krw > 0`이라고는 못 써요. `SELECT`에서 붙인 이름은 `WHERE`보다 나중에 생겨요([[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?|04장]]). `ORDER BY`에서는 쓸 수 있어요.

문제: [[DB_연습문제#문제 13. 미수금 목록|문제 13]]

### 풀이 14. 지역별 한 줄 요약

**남아야 할 것을 맨 왼쪽에 두고, 나머지는 왼쪽 조인으로 붙여요.**

**SQL: 지역 → 대여 → 접어 둔 결제**

```sql
-- [W2-14] 공통 (연습 DB)
WITH done AS (
    SELECT tenant_id, rental_id, rider_id, fee_krw
    FROM rental
    WHERE ride_state = 'CLOSED'
      AND started_utc >= '2026-05-17 15:00:00'
      AND started_utc <  '2026-05-18 15:00:00'
), paid AS (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt
    WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
)
SELECT t.tenant_id,
       COUNT(d.rental_id)             AS ride_count,
       COUNT(DISTINCT d.rider_id)     AS rider_count,
       COALESCE(SUM(d.fee_krw), 0)    AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0)   AS paid_krw,
       SUM(CASE WHEN d.fee_krw > 0 AND p.rental_id IS NULL
                THEN 1 ELSE 0 END)    AS unpaid_count
FROM (SELECT DISTINCT tenant_id FROM station) t
LEFT JOIN done d ON d.tenant_id = t.tenant_id
LEFT JOIN paid p ON p.tenant_id = d.tenant_id AND p.rental_id = d.rental_id
GROUP BY t.tenant_id
ORDER BY t.tenant_id;
```

**실행 결과 W2-14** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | ride_count | rider_count | billed_krw | paid_krw | unpaid_count |
|---|---:|---:|---:|---:|---:|
| A | 4 | 3 | 2500 | 2200 | 0 |
| B | 1 | 1 | 8000 | 8000 | 0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-14** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | ride_count | rider_count | billed_krw | paid_krw | unpaid_count |
> |---|---:|---:|---:|---:|---:|
> | A | 5 | 3 | 5000 | 3500 | 1 |
> | B | 1 | 1 | 8000 | 0 | 1 |
> | C | 0 | 0 | 0 | 0 | 0 |

요금이 있는데 한 푼도 안 낸 대여는 `p.rental_id IS NULL`로 찾았어요. 0원짜리 대여는 결제가 없어도 미납이 아니라서 `d.fee_krw > 0`을 함께 물어요.

**이렇게 쓰면 틀려요.** A 지역은 나눠 낸 결제 때문에 건수와 요금이 부풀고, 변형 데이터의 C 지역은 **아예 사라져요.** 대여에서 시작하면 대여가 없는 지역을 되살릴 방법이 없어요. 낸 돈은 맞게 나와서 더 알아채기 어려워요.

> [!failure]- 틀린 SQL과 결과: 대여에서 시작해 결제를 바로 붙임
> ```sql
> -- [W2-14x] 공통 (연습 DB)
> SELECT r.tenant_id, COUNT(*) AS ride_count,
>        COUNT(DISTINCT r.rider_id) AS rider_count,
>        SUM(r.fee_krw) AS billed_krw, SUM(p.amount_krw) AS paid_krw
> FROM rental r
> LEFT JOIN payment_attempt p
>   ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
>  AND p.pay_state = 'CAPTURED'
> WHERE r.ride_state = 'CLOSED'
>   AND r.started_utc >= '2026-05-17 15:00:00'
>   AND r.started_utc <  '2026-05-18 15:00:00'
> GROUP BY r.tenant_id
> ORDER BY r.tenant_id;
> ```
>
> **실행 결과 W2-14x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | ride_count | rider_count | billed_krw | paid_krw |
> |---|---:|---:|---:|---:|
> | A | 5 | 3 | 3500 | 2200 |
> | B | 1 | 1 | 8000 | 8000 |
>
> 변형 데이터
>
> **실행 결과 W2-14x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | ride_count | rider_count | billed_krw | paid_krw |
> |---|---:|---:|---:|---:|
> | A | 7 | 3 | 8000 | 3500 |
> | B | 1 | 1 | 8000 | NULL |

이용자 수는 지역 전체에서 한 번에 세야 해요. 대여소마다 센 이용자 수를 더하면, 두 곳에서 빌린 사람이 두 번 들어가요([[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?|07장]]).

문제: [[DB_연습문제#문제 14. 지역별 한 줄 요약|문제 14]]

### 풀이 15. 모두 낸 사람

**'모두 그렇다'는 '그렇지 않은 것이 없다'로 바꿔 물어요.**

![[DB-연습_모두_낸_사람.svg]]

**SQL: 대여가 있고, 덜 낸 대여가 없는 사람**

```sql
-- [W2-15] 공통 (연습 DB)
SELECT rd.tenant_id, rd.rider_id
FROM rider rd
WHERE EXISTS (
        SELECT 1 FROM rental r
        WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
          AND r.ride_state = 'CLOSED')
  AND NOT EXISTS (
        SELECT 1 FROM rental r
        WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
          AND r.ride_state = 'CLOSED'
          AND r.fee_krw > (SELECT COALESCE(SUM(p.amount_krw), 0)
                           FROM payment_attempt p
                           WHERE p.tenant_id = r.tenant_id
                             AND p.rental_id = r.rental_id
                             AND p.pay_state = 'CAPTURED'))
ORDER BY rd.tenant_id, rd.rider_id;
```

**실행 결과 W2-15** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | rider_id |
|---|---|
| A | U2 |
| A | U3 |
| B | U1 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-15** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | rider_id |
> |---|---|
> | A | U3 |

**이렇게 쓰면 틀려요.** "덜 낸 대여가 없다"는 **대여가 하나도 없는 사람에게도 참**이에요. 한 번도 안 빌린 U5와, 타는 중인 대여뿐인 U4까지 모범 이용자가 돼요.

> [!failure]- 틀린 SQL과 결과: 대여가 있는지 묻지 않음
> ```sql
> -- [W2-15x] 공통 (연습 DB)
> SELECT rd.tenant_id, rd.rider_id
> FROM rider rd
> WHERE NOT EXISTS (
>         SELECT 1 FROM rental r
>         WHERE r.tenant_id = rd.tenant_id AND r.rider_id = rd.rider_id
>           AND r.ride_state = 'CLOSED'
>           AND r.fee_krw > (SELECT COALESCE(SUM(p.amount_krw), 0)
>                            FROM payment_attempt p
>                            WHERE p.tenant_id = r.tenant_id
>                              AND p.rental_id = r.rental_id
>                              AND p.pay_state = 'CAPTURED'))
> ORDER BY rd.tenant_id, rd.rider_id;
> ```
>
> **실행 결과 W2-15x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | rider_id |
> |---|---|
> | A | U2 |
> | A | U3 |
> | A | U4 |
> | A | U5 |
> | B | U1 |
> | B | U7 |
>
> 변형 데이터
>
> **실행 결과 W2-15x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | rider_id |
> |---|---|
> | A | U3 |
> | A | U4 |
> | A | U6 |
> | A | U7 |
> | A | U8 |
> | B | U2 |
> | B | U9 |

U1은 R02를 다 냈지만 R01, R04, R07이 남아 있어서 빠져요. 대여마다 판정하고 사람에게 모으는 순서가 중요해요. 사람의 합계(낸 돈 ≥ 요금)로 견주면, 한 대여를 더 낸 돈이 다른 대여의 미납을 가릴 수 있어요.

문제: [[DB_연습문제#문제 15. 모두 낸 사람|문제 15]]

### 풀이 16. 결제사와 맞춰 보기

**양쪽을 견줄 때는 왼쪽에만, 오른쪽에만, 둘 다인데 다른 것까지 셋을 찾아요.**

![[DB-연습_양쪽_대조.svg]]

**SQL: 우리 쪽에서 한 번, 결제사 쪽에서 한 번**

```sql
-- [W2-16] 공통 (연습 DB)
SELECT COALESCE(o.attempt_id, x.attempt_id) AS attempt_id,
       o.amount_krw AS our_krw, x.amount_krw AS their_krw,
       CASE WHEN x.attempt_id IS NULL THEN '우리만'
            ELSE '금액 다름' END AS diff_kind
FROM payment_attempt o
LEFT JOIN settlement_line x
  ON x.tenant_id = o.tenant_id AND x.attempt_id = o.attempt_id
WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
  AND (x.attempt_id IS NULL OR x.amount_krw <> o.amount_krw)
UNION ALL
SELECT x.attempt_id, NULL, x.amount_krw, '결제사만'
FROM settlement_line x
LEFT JOIN payment_attempt o
  ON o.tenant_id = x.tenant_id AND o.attempt_id = x.attempt_id
 AND o.pay_state = 'CAPTURED'
WHERE x.tenant_id = 'A' AND o.attempt_id IS NULL
ORDER BY attempt_id;
```

**실행 결과 W2-16** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| attempt_id | our_krw | their_krw | diff_kind |
|---|---:|---:|---|
| P03 | 400 | NULL | 우리만 |
| P05 | 200 | 300 | 금액 다름 |
| P09 | NULL | 500 | 결제사만 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-16** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | attempt_id | our_krw | their_krw | diff_kind |
> |---|---:|---:|---|
> | P02 | NULL | 1500 | 결제사만 |
> | P05 | 500 | NULL | 우리만 |
> | P11 | 800 | 880 | 금액 다름 |

> [!note]- 다른 풀이: `FULL JOIN` (PostgreSQL)
> 한 번에 양쪽을 남겨요. MySQL 8.4에는 `FULL JOIN`이 없어요. 지역과 상태의 조건을 조인 **전에** 걸러야 해서 서브쿼리에 넣었어요. `IS DISTINCT FROM`은 NULL도 값처럼 견줘요.
>
> ```sql
> -- [W2-16b] PostgreSQL (연습 DB)
> SELECT attempt_id, o.amount_krw AS our_krw, x.amount_krw AS their_krw,
>        CASE WHEN x.amount_krw IS NULL THEN '우리만'
>             WHEN o.amount_krw IS NULL THEN '결제사만'
>             ELSE '금액 다름' END AS diff_kind
> FROM (SELECT * FROM payment_attempt
>       WHERE tenant_id = 'A' AND pay_state = 'CAPTURED') o
> FULL JOIN (SELECT * FROM settlement_line WHERE tenant_id = 'A') x
>   USING (tenant_id, attempt_id)
> WHERE o.amount_krw IS DISTINCT FROM x.amount_krw
> ORDER BY attempt_id;
> ```
>
> **실행 결과 W2-16b** · PostgreSQL 17.12에서 직접 실행 (변형 데이터) <!--옵션 변형-->
>
> | attempt_id | our_krw | their_krw | diff_kind |
> |---|---:|---:|---|
> | P02 | NULL | 1500 | 결제사만 |
> | P05 | 500 | NULL | 우리만 |
> | P11 | 800 | 880 | 금액 다름 |

**이렇게 쓰면 틀려요.** `x.amount_krw <> o.amount_krw`는 한쪽이 NULL이면 모름이 돼서 걸러져요. **돈이 통째로 빠진 두 건**을 놓치고 금액이 다른 한 건만 나와요.

> [!failure]- 틀린 SQL과 결과: 금액이 다른 것만 찾음
> ```sql
> -- [W2-16x] 공통 (연습 DB)
> SELECT o.attempt_id, o.amount_krw AS our_krw, x.amount_krw AS their_krw
> FROM payment_attempt o
> LEFT JOIN settlement_line x
>   ON x.tenant_id = o.tenant_id AND x.attempt_id = o.attempt_id
> WHERE o.tenant_id = 'A' AND o.pay_state = 'CAPTURED'
>   AND x.amount_krw <> o.amount_krw
> ORDER BY o.attempt_id;
> ```
>
> **실행 결과 W2-16x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | attempt_id | our_krw | their_krw |
> |---|---:|---:|
> | P05 | 200 | 300 |
>
> 변형 데이터
>
> **실행 결과 W2-16x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | attempt_id | our_krw | their_krw |
> |---|---:|---:|
> | P11 | 800 | 880 |

변형 데이터의 P02는 우리 표에도 있지만 실패한 결제예요. 결제사는 1,500원을 받았다고 해요. 그래서 두 번째 `SELECT`의 `ON`에 `pay_state = 'CAPTURED'`를 넣어야 `결제사만`으로 드러나요. 실제로 가장 먼저 확인할 줄이에요.

문제: [[DB_연습문제#문제 16. 결제사와 맞춰 보기|문제 16]]

### 풀이 17. 지금 상태

**가장 늦은 줄을 통째로 골라요. 열마다 따로 최댓값을 구하면 안 돼요.**

**SQL: 대여소마다 번호를 매기고 1번만**

```sql
-- [W2-17] 공통 (연습 DB)
WITH ranked AS (
    SELECT tenant_id, station_id, check_state, checked_utc,
           ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id
                              ORDER BY checked_utc DESC) AS rn
    FROM station_check
)
SELECT s.station_id,
       COALESCE(c.check_state, '점검 없음') AS last_state, c.checked_utc
FROM station s
LEFT JOIN ranked c
  ON c.tenant_id = s.tenant_id AND c.station_id = s.station_id AND c.rn = 1
WHERE s.tenant_id = 'A'
ORDER BY s.station_id;
```

**실행 결과 W2-17** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | last_state | checked_utc |
|---|---|---|
| S1 | DOWN | 2026-05-18 04:00:00 |
| S2 | OK | 2026-05-18 01:00:00 |
| S3 | DOWN | 2026-05-18 00:30:00 |
| S4 | 점검 없음 | NULL |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-17** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | last_state | checked_utc |
> |---|---|---|
> | S1 | OK | 2026-05-18 07:00:00 |
> | S2 | DOWN | 2026-05-18 04:00:00 |
> | S3 | OK | 2026-05-18 00:30:00 |
> | S4 | 점검 없음 | NULL |
> | S5 | DOWN | 2026-05-18 09:00:00 |

`c.rn = 1`을 `WHERE`가 아니라 **`ON`에** 뒀어요. `WHERE`에 두면 점검이 없는 공원이 사라져요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]).

**이렇게 쓰면 틀려요.** `MAX(check_state)`는 가장 최근의 상태가 아니라 **글자 순서로 가장 뒤**의 상태예요. `OK`가 `DOWN`보다 뒤라서, 고장 난 S1이 정상으로 나와요. 변형 데이터에서는 점검이 있는 네 곳의 상태가 우연히 모두 맞아요. 그래서 더 위험해요.

> [!failure]- 틀린 SQL과 결과: 열마다 MAX
> ```sql
> -- [W2-17x] 공통 (연습 DB)
> SELECT s.station_id, MAX(c.check_state) AS last_state,
>        MAX(c.checked_utc) AS checked_utc
> FROM station s
> LEFT JOIN station_check c
>   ON c.tenant_id = s.tenant_id AND c.station_id = s.station_id
> WHERE s.tenant_id = 'A'
> GROUP BY s.station_id
> ORDER BY s.station_id;
> ```
>
> **실행 결과 W2-17x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | last_state | checked_utc |
> |---|---|---|
> | S1 | OK | 2026-05-18 04:00:00 |
> | S2 | OK | 2026-05-18 01:00:00 |
> | S3 | DOWN | 2026-05-18 00:30:00 |
> | S4 | NULL | NULL |
>
> 변형 데이터
>
> **실행 결과 W2-17x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | last_state | checked_utc |
> |---|---|---|
> | S1 | OK | 2026-05-18 07:00:00 |
> | S2 | DOWN | 2026-05-18 04:00:00 |
> | S3 | OK | 2026-05-18 00:30:00 |
> | S4 | NULL | NULL |
> | S5 | DOWN | 2026-05-18 09:00:00 |

문제: [[DB_연습문제#문제 17. 지금 상태|문제 17]]

### 풀이 18. 몇 번째, 언제 다음으로

**사람마다 다시 세려면 `PARTITION BY`로 창을 나눠요.**

**SQL: 사람마다 나눠서 앞줄 보기**

```sql
-- [W2-18] 공통 (연습 DB)
SELECT rider_id, rental_id, started_utc,
       LAG(started_utc) OVER (PARTITION BY rider_id
                              ORDER BY started_utc, rental_id) AS prev_utc,
       ROW_NUMBER() OVER (PARTITION BY rider_id
                          ORDER BY started_utc, rental_id) AS nth_ride
FROM rental
WHERE tenant_id = 'A'
ORDER BY rider_id, nth_ride;
```

**실행 결과 W2-18** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rider_id | rental_id | started_utc | prev_utc | nth_ride |
|---|---|---|---|---:|
| U1 | R01 | 2026-05-17 14:59:59 | NULL | 1 |
| U1 | R02 | 2026-05-17 15:00:00 | 2026-05-17 14:59:59 | 2 |
| U1 | R04 | 2026-05-18 00:00:00 | 2026-05-17 15:00:00 | 3 |
| U1 | R07 | 2026-05-18 15:00:00 | 2026-05-18 00:00:00 | 4 |
| U2 | R03 | 2026-05-18 00:00:00 | NULL | 1 |
| U3 | R05 | 2026-05-18 14:59:59 | NULL | 1 |
| U4 | R06 | 2026-05-18 06:00:00 | NULL | 1 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-18** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | rental_id | started_utc | prev_utc | nth_ride |
> |---|---|---|---|---:|
> | U1 | R01 | 2026-05-17 14:59:59 | NULL | 1 |
> | U1 | R02 | 2026-05-17 15:00:00 | 2026-05-17 14:59:59 | 2 |
> | U1 | R04 | 2026-05-18 00:00:00 | 2026-05-17 15:00:00 | 3 |
> | U1 | R09 | 2026-05-18 15:30:00 | 2026-05-18 00:00:00 | 4 |
> | U2 | R03 | 2026-05-18 00:00:00 | NULL | 1 |
> | U2 | R07 | 2026-05-18 14:59:59 | 2026-05-18 00:00:00 | 2 |
> | U2 | R10 | 2026-05-20 15:00:00 | 2026-05-18 14:59:59 | 3 |
> | U3 | R12 | 2026-05-16 20:00:00 | NULL | 1 |
> | U3 | R05 | 2026-05-18 00:00:00 | 2026-05-16 20:00:00 | 2 |
> | U4 | R06 | 2026-05-18 06:00:00 | NULL | 1 |
> | U5 | R08 | 2026-05-18 15:00:00 | NULL | 1 |
> | U5 | R11 | 2026-05-21 01:00:00 | 2026-05-18 15:00:00 | 2 |

**이렇게 쓰면 틀려요.** `PARTITION BY`가 없으면 U2의 첫 대여에 **U1의 마지막 시각**이 붙어요. 앞 시각이 더 늦은, 있을 수 없는 기록이 돼요.

> [!failure]- 틀린 SQL과 결과: 창을 나누지 않음
> ```sql
> -- [W2-18x] 공통 (연습 DB)
> SELECT rider_id, rental_id, started_utc,
>        LAG(started_utc) OVER (ORDER BY rider_id, started_utc) AS prev_utc
> FROM rental
> WHERE tenant_id = 'A'
> ORDER BY rider_id, started_utc;
> ```
>
> **실행 결과 W2-18x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | rental_id | started_utc | prev_utc |
> |---|---|---|---|
> | U1 | R01 | 2026-05-17 14:59:59 | NULL |
> | U1 | R02 | 2026-05-17 15:00:00 | 2026-05-17 14:59:59 |
> | U1 | R04 | 2026-05-18 00:00:00 | 2026-05-17 15:00:00 |
> | U1 | R07 | 2026-05-18 15:00:00 | 2026-05-18 00:00:00 |
> | U2 | R03 | 2026-05-18 00:00:00 | 2026-05-18 15:00:00 |
> | U3 | R05 | 2026-05-18 14:59:59 | 2026-05-18 00:00:00 |
> | U4 | R06 | 2026-05-18 06:00:00 | 2026-05-18 14:59:59 |
>
> 변형 데이터
>
> **실행 결과 W2-18x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | rental_id | started_utc | prev_utc |
> |---|---|---|---|
> | U1 | R01 | 2026-05-17 14:59:59 | NULL |
> | U1 | R02 | 2026-05-17 15:00:00 | 2026-05-17 14:59:59 |
> | U1 | R04 | 2026-05-18 00:00:00 | 2026-05-17 15:00:00 |
> | U1 | R09 | 2026-05-18 15:30:00 | 2026-05-18 00:00:00 |
> | U2 | R03 | 2026-05-18 00:00:00 | 2026-05-18 15:30:00 |
> | U2 | R07 | 2026-05-18 14:59:59 | 2026-05-18 00:00:00 |
> | U2 | R10 | 2026-05-20 15:00:00 | 2026-05-18 14:59:59 |
> | U3 | R12 | 2026-05-16 20:00:00 | 2026-05-20 15:00:00 |
> | U3 | R05 | 2026-05-18 00:00:00 | 2026-05-16 20:00:00 |
> | U4 | R06 | 2026-05-18 06:00:00 | 2026-05-18 00:00:00 |
> | U5 | R08 | 2026-05-18 15:00:00 | 2026-05-18 06:00:00 |
> | U5 | R11 | 2026-05-21 01:00:00 | 2026-05-18 15:00:00 |

간격을 초로 바꾸는 함수는 제품마다 달라요. MySQL은 `TIMESTAMPDIFF(SECOND, 앞, 뒤)`, PostgreSQL은 `EXTRACT(EPOCH FROM 뒤 - 앞)`이에요.

문제: [[DB_연습문제#문제 18. 몇 번째, 언제 다음으로|문제 18]]

### 풀이 19. 차지하는 비율과 순위

**묶은 결과 위에서 창 함수가 돌아요. 전체 합계를 다시 조회하지 않아도 돼요.**

**SQL: 묶고, 그 위에서 전체와 견주기**

```sql
-- [W2-19] 공통 (연습 DB)
WITH st AS (
    SELECT s.station_id, COALESCE(SUM(r.fee_krw), 0) AS billed_krw
    FROM station s
    LEFT JOIN rental r
      ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
     AND r.ride_state = 'CLOSED'
    WHERE s.tenant_id = 'A'
    GROUP BY s.station_id
)
SELECT station_id, billed_krw,
       ROUND(100.0 * billed_krw
             / NULLIF(SUM(billed_krw) OVER (), 0), 1) AS share_percent,
       RANK() OVER (ORDER BY billed_krw DESC) AS rk
FROM st
ORDER BY rk, station_id;
```

**실행 결과 W2-19** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | billed_krw | share_percent | rk |
|---|---:|---:|---:|
| S1 | 3600 | 87.8 | 1 |
| S2 | 500 | 12.2 | 2 |
| S3 | 0 | 0.0 | 3 |
| S4 | 0 | 0.0 | 3 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-19** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | billed_krw | share_percent | rk |
> |---|---:|---:|---:|
> | S1 | 5700 | 54.8 | 1 |
> | S5 | 2000 | 19.2 | 2 |
> | S2 | 1500 | 14.4 | 3 |
> | S3 | 1200 | 11.5 | 4 |
> | S4 | 0 | 0.0 | 5 |

변형 데이터의 비율을 더하면 54.8 + 19.2 + 14.4 + 11.5 + 0.0 = **99.9**예요. 틀린 것이 아니라 하나씩 반올림해서 그래요. 화면에 "합계 100%"가 꼭 필요하면 반올림한 값을 더하지 말고, 합계는 따로 적거나 가장 큰 항목에서 맞춰요.

**이렇게 쓰면 틀려요.** 대여가 없는 공원과 아직 요금이 없는 시청이 사라져요. 비율의 합은 여전히 100이라 **빠진 것을 알아채기 어려워요.**

> [!failure]- 틀린 SQL과 결과: 대여에서 시작함
> ```sql
> -- [W2-19x] 공통 (연습 DB)
> SELECT station_id, SUM(fee_krw) AS billed_krw,
>        ROUND(100.0 * SUM(fee_krw) / SUM(SUM(fee_krw)) OVER (), 1) AS share_percent,
>        RANK() OVER (ORDER BY SUM(fee_krw) DESC) AS rk
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> GROUP BY station_id
> ORDER BY rk, station_id;
> ```
>
> **실행 결과 W2-19x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | billed_krw | share_percent | rk |
> |---|---:|---:|---:|
> | S1 | 3600 | 87.8 | 1 |
> | S2 | 500 | 12.2 | 2 |
>
> 변형 데이터
>
> **실행 결과 W2-19x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | billed_krw | share_percent | rk |
> |---|---:|---:|---:|
> | S1 | 5700 | 54.8 | 1 |
> | S5 | 2000 | 19.2 | 2 |
> | S2 | 1500 | 14.4 | 3 |
> | S3 | 1200 | 11.5 | 4 |

`SUM(SUM(fee_krw)) OVER ()`는 이상해 보여도 맞는 문법이에요. 안쪽 `SUM`이 대여소마다 묶고, 바깥 `SUM`이 그 결과를 모두 더해요. `NULLIF(…, 0)`은 전체가 0원일 때 나눗셈을 NULL로 바꿔요.

문제: [[DB_연습문제#문제 19. 차지하는 비율과 순위|문제 19]]

### 풀이 20. 시간대를 옆으로 펼치기

**칸마다 조건이 다른 `COUNT`를 두면, 줄이 열로 펼쳐져요.**

**SQL: 한국 시각의 시를 구하고 칸마다 세기**

```sql
-- [W2-20] 공통 (연습 DB)
SELECT s.station_id,
       COUNT(CASE WHEN h.kst_hour < 12 THEN 1 END)  AS before_noon,
       COUNT(CASE WHEN h.kst_hour >= 12 AND h.kst_hour < 18 THEN 1 END) AS afternoon,
       COUNT(CASE WHEN h.kst_hour >= 18 THEN 1 END) AS evening,
       COUNT(h.rental_id) AS total
FROM station s
LEFT JOIN (
    SELECT tenant_id, station_id, rental_id,
           EXTRACT(HOUR FROM started_utc + INTERVAL '9' HOUR) AS kst_hour
    FROM rental
) h ON h.tenant_id = s.tenant_id AND h.station_id = s.station_id
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
```

**실행 결과 W2-20** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | before_noon | afternoon | evening | total |
|---|---:|---:|---:|---:|
| S1 | 3 | 0 | 1 | 4 |
| S2 | 1 | 0 | 1 | 2 |
| S3 | 0 | 1 | 0 | 1 |
| S4 | 0 | 0 | 0 | 0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-20** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | before_noon | afternoon | evening | total |
> |---|---:|---:|---:|---:|
> | S1 | 4 | 0 | 1 | 5 |
> | S2 | 3 | 0 | 0 | 3 |
> | S3 | 1 | 1 | 1 | 3 |
> | S4 | 0 | 0 | 0 | 0 |
> | S5 | 1 | 0 | 0 | 1 |

**이렇게 쓰면 틀려요.** 두 가지가 틀려요. 9시간을 더하지 않아서 한국의 0시 대여가 **오후 칸**(UTC 15시)으로 가고, 대여가 없는 공원의 전체가 **1**이에요. 왼쪽 조인이 남긴 빈 줄도 한 줄이기 때문이에요.

> [!failure]- 틀린 SQL과 결과: UTC로 나누고 COUNT(*)로 셈
> ```sql
> -- [W2-20x] 공통 (연습 DB)
> SELECT s.station_id,
>        COUNT(CASE WHEN h.kst_hour < 12 THEN 1 END)  AS before_noon,
>        COUNT(CASE WHEN h.kst_hour >= 12 AND h.kst_hour < 18 THEN 1 END) AS afternoon,
>        COUNT(CASE WHEN h.kst_hour >= 18 THEN 1 END) AS evening,
>        COUNT(*) AS total
> FROM station s
> LEFT JOIN (
>     SELECT tenant_id, station_id, rental_id,
>            EXTRACT(HOUR FROM started_utc) AS kst_hour
>     FROM rental
> ) h ON h.tenant_id = s.tenant_id AND h.station_id = s.station_id
> WHERE s.tenant_id = 'A'
> GROUP BY s.station_id
> ORDER BY s.station_id;
> ```
>
> **실행 결과 W2-20x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | before_noon | afternoon | evening | total |
> |---|---:|---:|---:|---:|
> | S1 | 1 | 3 | 0 | 4 |
> | S2 | 1 | 1 | 0 | 2 |
> | S3 | 1 | 0 | 0 | 1 |
> | S4 | 0 | 0 | 0 | 1 |
>
> 변형 데이터
>
> **실행 결과 W2-20x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | before_noon | afternoon | evening | total |
> |---|---:|---:|---:|---:|
> | S1 | 1 | 4 | 0 | 5 |
> | S2 | 3 | 0 | 0 | 3 |
> | S3 | 1 | 1 | 1 | 3 |
> | S4 | 0 | 0 | 0 | 1 |
> | S5 | 0 | 1 | 0 | 1 |

시간대가 스무 개로 늘어나면 열을 스무 개 적는 대신, 시간대마다 한 줄로 묶어서 받고 화면에서 펼치는 편이 나아요.

문제: [[DB_연습문제#문제 20. 시간대를 옆으로 펼치기|문제 20]]

### 풀이 21. 빈 날에도 이어지는 누적

**데이터에서 날짜를 꺼내지 말고, 날짜를 만들어 두고 데이터를 붙여요.**

![[DB-연습_빈_날의_누적.svg]]

**SQL: 달력을 만들고 하루 요금을 붙이기**

```sql
-- [W2-21] 공통 (연습 DB)
WITH RECURSIVE cal (kst_date) AS (
    SELECT CAST('2026-05-17' AS DATE)
    UNION ALL
    SELECT CAST(kst_date + INTERVAL '1' DAY AS DATE) FROM cal
    WHERE kst_date < '2026-05-21'
), daily AS (
    SELECT CAST(started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
           SUM(fee_krw) AS billed_krw
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-16 15:00:00'
      AND started_utc <  '2026-05-21 15:00:00'
    GROUP BY CAST(started_utc + INTERVAL '9' HOUR AS DATE)
)
SELECT c.kst_date, COALESCE(d.billed_krw, 0) AS billed_krw,
       SUM(COALESCE(d.billed_krw, 0)) OVER (ORDER BY c.kst_date) AS running_krw
FROM cal c
LEFT JOIN daily d ON d.kst_date = c.kst_date
ORDER BY c.kst_date;
```

**실행 결과 W2-21** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | billed_krw | running_krw |
|---|---:|---:|
| 2026-05-17 | 900 | 900 |
| 2026-05-18 | 2500 | 3400 |
| 2026-05-19 | 700 | 4100 |
| 2026-05-20 | 0 | 4100 |
| 2026-05-21 | 0 | 4100 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-21** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | kst_date | billed_krw | running_krw |
> |---|---:|---:|
> | 2026-05-17 | 1900 | 1900 |
> | 2026-05-18 | 5000 | 6900 |
> | 2026-05-19 | 1500 | 8400 |
> | 2026-05-20 | 0 | 8400 |
> | 2026-05-21 | 2000 | 10400 |

**이렇게 쓰면 틀려요.** 대여가 없는 20일이 통째로 사라져요. 그래프로 그리면 19일과 21일이 **바로 이어져서** 빈 날이 있었는지 알 수 없어요.

> [!failure]- 틀린 SQL과 결과: 있는 날만 묶음
> ```sql
> -- [W2-21x] 공통 (연습 DB)
> SELECT CAST(started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
>        SUM(fee_krw) AS billed_krw
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-05-16 15:00:00'
>   AND started_utc <  '2026-05-21 15:00:00'
> GROUP BY CAST(started_utc + INTERVAL '9' HOUR AS DATE)
> ORDER BY kst_date;
> ```
>
> **실행 결과 W2-21x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | kst_date | billed_krw |
> |---|---:|
> | 2026-05-17 | 900 |
> | 2026-05-18 | 2500 |
> | 2026-05-19 | 700 |
>
> 변형 데이터
>
> **실행 결과 W2-21x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | kst_date | billed_krw |
> |---|---:|
> | 2026-05-17 | 1900 |
> | 2026-05-18 | 5000 |
> | 2026-05-19 | 1500 |
> | 2026-05-21 | 2000 |

`SUM(…) OVER (ORDER BY 날짜)`는 처음부터 지금 줄까지 더해요. 날짜가 겹치지 않아서 기본 범위로도 안전해요. 같은 날짜가 둘 이상이면 `ROWS`로 범위를 적어요([[DB-3부_여러_테이블에서_정확한_답_구하기#10장. 행을 합치지 않고 순위와 누적합을 구하려면?|10장]]).

문제: [[DB_연습문제#문제 21. 빈 날에도 이어지는 누적|문제 21]]

### 풀이 22. 가운데 값

**번호를 매기면 가운데가 어디인지 계산할 수 있어요.**

![[DB-연습_가운데_값.svg]]

**SQL: 번호와 건수로 가운데 찾기**

```sql
-- [W2-22] 공통 (연습 DB)
WITH ordered AS (
    SELECT station_id, fee_krw,
           ROW_NUMBER() OVER (PARTITION BY station_id ORDER BY fee_krw) AS rn,
           COUNT(*)     OVER (PARTITION BY station_id)                  AS cnt
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
)
SELECT station_id, MAX(cnt) AS ride_count, ROUND(AVG(fee_krw), 1) AS median_krw
FROM ordered
WHERE rn * 2 BETWEEN cnt AND cnt + 2
GROUP BY station_id
ORDER BY station_id;
```

**실행 결과 W2-22** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | ride_count | median_krw |
|---|---:|---:|
| S1 | 4 | 950.0 |
| S2 | 2 | 250.0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-22** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | ride_count | median_krw |
> |---|---:|---:|
> | S1 | 5 | 1200.0 |
> | S2 | 2 | 750.0 |
> | S3 | 2 | 600.0 |
> | S5 | 1 | 2000.0 |

`rn * 2 BETWEEN cnt AND cnt + 2`가 가운데를 골라요. 건수가 4면 2번과 3번, 5면 3번만 남아요. 남은 것의 평균이 중앙값이에요.

> [!note]- 다른 풀이: `PERCENTILE_CONT` (PostgreSQL)
> PostgreSQL에는 중앙값을 바로 구하는 함수가 있어요. MySQL 8.4에는 없어요.
>
> ```sql
> -- [W2-22b] PostgreSQL (연습 DB)
> SELECT station_id, COUNT(*) AS ride_count,
>        PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY fee_krw) AS median_krw
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> GROUP BY station_id
> ORDER BY station_id;
> ```
>
> **실행 결과 W2-22b** · PostgreSQL 17.12에서 직접 실행 (변형 데이터) <!--옵션 변형-->
>
> | station_id | ride_count | median_krw |
> |---|---:|---:|
> | S1 | 5 | 1200 |
> | S2 | 2 | 750 |
> | S3 | 2 | 600 |
> | S5 | 1 | 2000 |

**이렇게 쓰면 틀려요.** 평균은 아주 크거나 작은 값에 끌려가요. 변형 데이터의 S1은 중앙값이 1,200원인데 평균은 1,140원이에요. 값이 두 개뿐이면 둘이 **같아서** S2만 보고는 틀린 줄 몰라요.

> [!failure]- 틀린 SQL과 결과: 평균을 중앙값으로 씀
> ```sql
> -- [W2-22x] 공통 (연습 DB)
> SELECT station_id, COUNT(*) AS ride_count, ROUND(AVG(fee_krw), 1) AS avg_krw
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
> GROUP BY station_id
> ORDER BY station_id;
> ```
>
> **실행 결과 W2-22x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | ride_count | avg_krw |
> |---|---:|---:|
> | S1 | 4 | 900.0 |
> | S2 | 2 | 250.0 |
>
> 변형 데이터
>
> **실행 결과 W2-22x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | ride_count | avg_krw |
> |---|---:|---:|
> | S1 | 5 | 1140.0 |
> | S2 | 2 | 750.0 |
> | S3 | 2 | 600.0 |
> | S5 | 1 | 2000.0 |

문제: [[DB_연습문제#문제 22. 가운데 값|문제 22]]

### 풀이 23. 초대한 사람을 끝까지

**깊이를 모르면 재귀로, 더 나오지 않을 때까지 이어 가요.**

![[DB-연습_초대_나무.svg]]

**SQL: 나온 사람에게서 다시 시작하기**

```sql
-- [W2-23] 공통 (연습 DB)
WITH RECURSIVE tree (rider_id, step_no) AS (
    SELECT rider_id, 0 FROM rider
    WHERE tenant_id = 'A' AND rider_id = 'U1'
    UNION ALL
    SELECT c.rider_id, t.step_no + 1
    FROM tree t
    JOIN rider c ON c.tenant_id = 'A' AND c.invited_by = t.rider_id
    WHERE t.step_no < 10
)
SELECT rider_id, step_no FROM tree WHERE step_no > 0
ORDER BY step_no, rider_id;
```

**실행 결과 W2-23** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rider_id | step_no |
|---|---:|
| U2 | 1 |
| U4 | 1 |
| U3 | 2 |
| U5 | 3 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-23** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | step_no |
> |---|---:|
> | U2 | 1 |
> | U6 | 1 |
> | U3 | 2 |
> | U4 | 3 |
> | U5 | 4 |

**이렇게 쓰면 틀려요.** 기본 데이터는 세 다리까지라 맞아요. 변형 데이터에는 **네 다리**가 있어서 U5가 빠져요. 조인을 하나 더 붙여도 다섯 다리에서 또 틀려요.

> [!failure]- 틀린 SQL과 결과: 조인을 세 번 이어 붙임
> ```sql
> -- [W2-23x] 공통 (연습 DB)
> SELECT c.rider_id, 1 AS step_no FROM rider c WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
> UNION ALL
> SELECT c2.rider_id, 2 FROM rider c JOIN rider c2 ON c2.tenant_id = 'A' AND c2.invited_by = c.rider_id
> WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
> UNION ALL
> SELECT c3.rider_id, 3 FROM rider c JOIN rider c2 ON c2.tenant_id = 'A' AND c2.invited_by = c.rider_id
> JOIN rider c3 ON c3.tenant_id = 'A' AND c3.invited_by = c2.rider_id
> WHERE c.tenant_id = 'A' AND c.invited_by = 'U1'
> ORDER BY step_no, rider_id;
> ```
>
> **실행 결과 W2-23x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rider_id | step_no |
> |---|---:|
> | U2 | 1 |
> | U4 | 1 |
> | U3 | 2 |
> | U5 | 3 |
>
> 변형 데이터
>
> **실행 결과 W2-23x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rider_id | step_no |
> |---|---:|
> | U2 | 1 |
> | U6 | 1 |
> | U3 | 2 |
> | U4 | 3 |

`WHERE t.step_no < 10`은 **멈추게 하는 안전줄**이에요. 초대가 돌고 도는 잘못된 데이터가 있으면 끝나지 않으니까요. MySQL은 1,000번에서 스스로 멈추고(`cte_max_recursion_depth`), PostgreSQL은 그런 기본 한도가 없어요([[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]).

문제: [[DB_연습문제#문제 23. 초대한 사람을 끝까지|문제 23]]

### 풀이 24. 이어진 고장 구간

**이어진 줄은 두 순번의 차이가 같아요.**

![[DB-연습_이어진_구간.svg]]

**SQL: 두 순번의 차이로 묶기**

```sql
-- [W2-24] 공통 (연습 DB)
WITH marked AS (
    SELECT tenant_id, station_id, checked_utc, check_state,
           ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id
                              ORDER BY checked_utc)
         - ROW_NUMBER() OVER (PARTITION BY tenant_id, station_id, check_state
                              ORDER BY checked_utc) AS grp
    FROM station_check
)
SELECT tenant_id, station_id, MIN(checked_utc) AS first_down,
       MAX(checked_utc) AS last_down, COUNT(*) AS checks
FROM marked
WHERE check_state = 'DOWN'
GROUP BY tenant_id, station_id, grp
ORDER BY tenant_id, station_id, first_down;
```

**실행 결과 W2-24** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | station_id | first_down | last_down | checks |
|---|---|---|---|---:|
| A | S1 | 2026-05-18 01:00:00 | 2026-05-18 02:00:00 | 2 |
| A | S1 | 2026-05-18 04:00:00 | 2026-05-18 04:00:00 | 1 |
| A | S3 | 2026-05-18 00:30:00 | 2026-05-18 00:30:00 | 1 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W2-24** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | station_id | first_down | last_down | checks |
> |---|---|---|---|---:|
> | A | S1 | 2026-05-18 00:00:00 | 2026-05-18 01:00:00 | 2 |
> | A | S1 | 2026-05-18 03:00:00 | 2026-05-18 06:00:00 | 3 |
> | A | S2 | 2026-05-18 03:00:00 | 2026-05-18 04:00:00 | 2 |
> | A | S5 | 2026-05-18 09:00:00 | 2026-05-18 09:00:00 | 1 |
> | B | S1 | 2026-05-18 08:00:00 | 2026-05-18 08:00:00 | 1 |

**이렇게 쓰면 틀려요.** 가운데에 `OK`가 있었는데도 하나로 이어져요. 1시부터 4시까지 계속 고장이었다는 보고서가 돼요. 실제로는 3시에 **정상이었어요.**

> [!failure]- 틀린 SQL과 결과: 대여소마다 처음과 끝만 구함
> ```sql
> -- [W2-24x] 공통 (연습 DB)
> SELECT tenant_id, station_id, MIN(checked_utc) AS first_down,
>        MAX(checked_utc) AS last_down, COUNT(*) AS checks
> FROM station_check
> WHERE check_state = 'DOWN'
> GROUP BY tenant_id, station_id
> ORDER BY tenant_id, station_id;
> ```
>
> **실행 결과 W2-24x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | tenant_id | station_id | first_down | last_down | checks |
> |---|---|---|---|---:|
> | A | S1 | 2026-05-18 01:00:00 | 2026-05-18 04:00:00 | 3 |
> | A | S3 | 2026-05-18 00:30:00 | 2026-05-18 00:30:00 | 1 |
>
> 변형 데이터
>
> **실행 결과 W2-24x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | tenant_id | station_id | first_down | last_down | checks |
> |---|---|---|---|---:|
> | A | S1 | 2026-05-18 00:00:00 | 2026-05-18 06:00:00 | 5 |
> | A | S2 | 2026-05-18 03:00:00 | 2026-05-18 04:00:00 | 2 |
> | A | S5 | 2026-05-18 09:00:00 | 2026-05-18 09:00:00 | 1 |
> | B | S1 | 2026-05-18 08:00:00 | 2026-05-18 08:00:00 | 1 |

차이 값 자체에는 뜻이 없어요. 같은 구간인지 가르는 표시일 뿐이에요. 상태가 다르면 차이가 우연히 같을 수 있어서, `DOWN`만 남긴 **다음에** 묶어요.

문제: [[DB_연습문제#문제 24. 이어진 고장 구간|문제 24]]

## 실무 풀이

동시에 오는 요청과 많은 데이터를 견뎌요.

### 풀이 25. 다음 페이지

**시각과 번호를 한 쌍으로 견줘요.**

![[DB-연습_다음_페이지.svg]]

**SQL: 한 쌍으로 견주고, 한 줄 더 달라고 하기**

```sql
-- [W3-25] 공통 (연습 DB)
SELECT rental_id, started_utc
FROM rental
WHERE tenant_id = 'A'
  AND (started_utc, rental_id) < ('2026-05-18 00:00:00', 'R04')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 4;
```

**실행 결과 W3-25** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | started_utc |
|---|---|
| R03 | 2026-05-18 00:00:00 |
| R02 | 2026-05-17 15:00:00 |
| R01 | 2026-05-17 14:59:59 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-25** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc |
> |---|---|
> | R03 | 2026-05-18 00:00:00 |
> | R02 | 2026-05-17 15:00:00 |
> | R01 | 2026-05-17 14:59:59 |
> | R12 | 2026-05-16 20:00:00 |

기본 데이터는 세 줄이라 마지막 페이지예요. 변형 데이터는 네 줄이 와서 다음 페이지가 있어요. 네 번째 줄은 버리고, 세 번째 줄의 시각과 번호를 다음 요청에 써요. 전체 건수를 세지 않아도 돼요.

**이렇게 쓰면 틀려요.** 앞 페이지의 마지막 줄과 **같은 시각에 시작한 R03**이 어느 페이지에도 나오지 않아요. `<=`로 바꾸면 이번에는 R04가 두 번 나와요.

> [!failure]- 틀린 SQL과 결과: 시각만 견줌
> ```sql
> -- [W3-25x] 공통 (연습 DB)
> SELECT rental_id, started_utc
> FROM rental
> WHERE tenant_id = 'A'
>   AND started_utc < '2026-05-18 00:00:00'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 4;
> ```
>
> **실행 결과 W3-25x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R02 | 2026-05-17 15:00:00 |
> | R01 | 2026-05-17 14:59:59 |
>
> 변형 데이터
>
> **실행 결과 W3-25x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | rental_id | started_utc |
> |---|---|
> | R02 | 2026-05-17 15:00:00 |
> | R01 | 2026-05-17 14:59:59 |
> | R12 | 2026-05-16 20:00:00 |

문제: [[DB_연습문제#문제 25. 다음 페이지|문제 25]]

### 풀이 26. 어디서 빠져나가나

**단계마다 세는 단위가 같아야 견줄 수 있어요. 여기서는 모두 대여예요.**

**SQL: 대여마다 한 줄로 만든 뒤 날짜로 묶기**

```sql
-- [W3-26] 공통 (연습 DB)
WITH per_ride AS (
    SELECT CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
           r.rental_id, r.fee_krw,
           COUNT(p.attempt_id) AS tries,
           COALESCE(SUM(CASE WHEN p.pay_state = 'CAPTURED'
                             THEN p.amount_krw END), 0) AS paid_krw
    FROM rental r
    LEFT JOIN payment_attempt p
      ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
    WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND r.fee_krw > 0
    GROUP BY r.tenant_id, r.rental_id, r.started_utc, r.fee_krw
)
SELECT kst_date,
       COUNT(*)                                      AS charged,
       COUNT(CASE WHEN tries > 0 THEN 1 END)         AS tried,
       COUNT(CASE WHEN paid_krw > 0 THEN 1 END)      AS paid_some,
       COUNT(CASE WHEN paid_krw >= fee_krw THEN 1 END) AS paid_all
FROM per_ride
GROUP BY kst_date
ORDER BY kst_date;
```

**실행 결과 W3-26** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | charged | tried | paid_some | paid_all |
|---|---:|---:|---:|---:|
| 2026-05-17 | 1 | 0 | 0 | 0 |
| 2026-05-18 | 3 | 3 | 3 | 2 |
| 2026-05-19 | 1 | 0 | 0 | 0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-26** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | kst_date | charged | tried | paid_some | paid_all |
> |---|---:|---:|---:|---:|
> | 2026-05-17 | 2 | 2 | 2 | 2 |
> | 2026-05-18 | 4 | 4 | 3 | 3 |
> | 2026-05-19 | 2 | 2 | 2 | 1 |
> | 2026-05-21 | 1 | 1 | 1 | 0 |

**이렇게 쓰면 틀려요.** 18일의 대여는 세 건인데 **다섯 건**으로 나와요. 결제 시도의 수가 섞인 거예요. 나눠 내거나 실패했다가 다시 낸 사람이 많을수록 더 부풀어요.

> [!failure]- 틀린 SQL과 결과: 결제를 붙인 채로 셈
> ```sql
> -- [W3-26x] 공통 (연습 DB)
> SELECT CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) AS kst_date,
>        COUNT(*) AS charged, COUNT(p.attempt_id) AS tried,
>        COUNT(CASE WHEN p.pay_state = 'CAPTURED' THEN 1 END) AS paid_some
> FROM rental r
> LEFT JOIN payment_attempt p
>   ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
> WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED' AND r.fee_krw > 0
> GROUP BY CAST(r.started_utc + INTERVAL '9' HOUR AS DATE)
> ORDER BY kst_date;
> ```
>
> **실행 결과 W3-26x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | kst_date | charged | tried | paid_some |
> |---|---:|---:|---:|
> | 2026-05-17 | 1 | 0 | 0 |
> | 2026-05-18 | 5 | 5 | 4 |
> | 2026-05-19 | 1 | 0 | 0 |
>
> 변형 데이터
>
> **실행 결과 W3-26x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | kst_date | charged | tried | paid_some |
> |---|---:|---:|---:|
> | 2026-05-17 | 2 | 2 | 2 |
> | 2026-05-18 | 7 | 7 | 5 |
> | 2026-05-19 | 3 | 3 | 2 |
> | 2026-05-21 | 1 | 1 | 1 |

18일을 보면 세 건 모두 결제를 시도했고, 다 낸 것은 두 건이에요. 이제 남은 한 건(R04)이 왜 덜 냈는지 물을 수 있어요. 숫자는 **어디를 볼지** 알려 줄 뿐 까닭은 알려 주지 않아요.

문제: [[DB_연습문제#문제 26. 어디서 빠져나가나|문제 26]]

### 풀이 27. 통계표 검산

**적힌 값과 다시 센 값을 쌓아서 함께 묶으면, 한쪽에만 있는 것도 드러나요.**

![[DB-연습_통계표_검산.svg]]

**SQL: 위아래로 쌓고 한 번에 묶기**

```sql
-- [W3-27] 공통 (연습 DB)
SELECT station_id, kst_date,
       SUM(saved_n) AS saved_count, SUM(real_n) AS real_count,
       SUM(saved_won) AS saved_krw, SUM(real_won) AS real_krw
FROM (
    SELECT station_id, kst_date, ride_count AS saved_n, 0 AS real_n,
           billed_krw AS saved_won, 0 AS real_won
    FROM daily_station_total
    WHERE tenant_id = 'A' AND kst_date BETWEEN '2026-05-17' AND '2026-05-19'
    UNION ALL
    SELECT station_id, CAST(started_utc + INTERVAL '9' HOUR AS DATE),
           0, 1, 0, fee_krw
    FROM rental
    WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-05-16 15:00:00'
      AND started_utc <  '2026-05-19 15:00:00'
) both_sides
GROUP BY station_id, kst_date
HAVING SUM(saved_n) <> SUM(real_n) OR SUM(saved_won) <> SUM(real_won)
ORDER BY kst_date, station_id;
```

**실행 결과 W3-27** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | kst_date | saved_count | real_count | saved_krw | real_krw |
|---|---|---:|---:|---:|---:|
| S1 | 2026-05-18 | 3 | 2 | 3000 | 2000 |
| S1 | 2026-05-19 | 0 | 1 | 0 | 700 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-27** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | kst_date | saved_count | real_count | saved_krw | real_krw |
> |---|---|---:|---:|---:|---:|
> | S3 | 2026-05-17 | 0 | 1 | 0 | 700 |
> | S2 | 2026-05-18 | 1 | 2 | 1500 | 1500 |
> | S4 | 2026-05-18 | 1 | 0 | 500 | 0 |

변형 데이터의 도서관은 **금액은 같고 건수만** 달라요. 0원짜리 무료 대여를 빠뜨린 거예요. 금액만 견주면 지나쳐요.

**이렇게 쓰면 틀려요.** 조인은 양쪽에 다 있는 것만 남겨요. 통계에서 빠진 날도, 대여가 없는데 적힌 날도 못 찾아요. 변형 데이터에서는 틀린 곳이 셋인데 **0줄**이 나와서 "이상 없음"이 돼요.

> [!failure]- 틀린 SQL과 결과: 적힌 줄에 원천을 붙여 견줌
> ```sql
> -- [W3-27x] 공통 (연습 DB)
> SELECT d.station_id, d.kst_date, d.billed_krw AS saved_krw,
>        SUM(r.fee_krw) AS real_krw
> FROM daily_station_total d
> JOIN rental r
>   ON r.tenant_id = d.tenant_id AND r.station_id = d.station_id
>  AND r.ride_state = 'CLOSED'
>  AND CAST(r.started_utc + INTERVAL '9' HOUR AS DATE) = d.kst_date
> WHERE d.tenant_id = 'A' AND d.kst_date BETWEEN '2026-05-17' AND '2026-05-19'
> GROUP BY d.station_id, d.kst_date, d.billed_krw
> HAVING d.billed_krw <> SUM(r.fee_krw)
> ORDER BY d.kst_date, d.station_id;
> ```
>
> **실행 결과 W3-27x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | station_id | kst_date | saved_krw | real_krw |
> |---|---|---:|---:|
> | S1 | 2026-05-18 | 3000 | 2000 |
>
> 변형 데이터
>
> **실행 결과 W3-27x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> ```text
> (결과 0행)
> ```

검산은 통계를 만든 SQL과 **다른 길**로 세어야 해요. 같은 SQL을 다시 돌리면 같은 실수를 해요([[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]).

문제: [[DB_연습문제#문제 27. 통계표 검산|문제 27]]

### 풀이 28. 대여소마다 최근 두 건을 한 번에

**"묶음마다 몇 건"은 번호를 매겨 자르거나, 묶음마다 꺼내 와요.**

**SQL: 대여소마다 두 건만 꺼내 오기**

```sql
-- [W3-28] 공통 (연습 DB)
SELECT s.station_id, t.rental_id, t.started_utc
FROM station s
JOIN LATERAL (
    SELECT r.rental_id, r.started_utc
    FROM rental r
    WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
    ORDER BY r.started_utc DESC, r.rental_id DESC
    LIMIT 2
) t ON TRUE
WHERE s.tenant_id = 'A'
ORDER BY s.station_id, t.started_utc DESC, t.rental_id DESC;
```

**실행 결과 W3-28** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rental_id | started_utc |
|---|---|---|
| S1 | R07 | 2026-05-18 15:00:00 |
| S1 | R03 | 2026-05-18 00:00:00 |
| S2 | R05 | 2026-05-18 14:59:59 |
| S2 | R04 | 2026-05-18 00:00:00 |
| S3 | R06 | 2026-05-18 06:00:00 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-28** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | rental_id | started_utc |
> |---|---|---|
> | S1 | R09 | 2026-05-18 15:30:00 |
> | S1 | R08 | 2026-05-18 15:00:00 |
> | S2 | R11 | 2026-05-21 01:00:00 |
> | S2 | R05 | 2026-05-18 00:00:00 |
> | S3 | R07 | 2026-05-18 14:59:59 |
> | S3 | R06 | 2026-05-18 06:00:00 |
> | S5 | R10 | 2026-05-20 15:00:00 |

> [!note]- 다른 풀이: 번호를 매겨 자르기
> `LATERAL`이 없는 제품에서도 돼요. 대신 A 지역의 대여를 **모두 읽고** 번호를 매긴 뒤 버려요.
>
> ```sql
> -- [W3-28b] 공통 (연습 DB)
> SELECT station_id, rental_id, started_utc
> FROM (
>     SELECT station_id, rental_id, started_utc,
>            ROW_NUMBER() OVER (
>                PARTITION BY station_id
>                ORDER BY started_utc DESC, rental_id DESC) AS rn
>     FROM rental WHERE tenant_id = 'A'
> ) x
> WHERE rn <= 2
> ORDER BY station_id, started_utc DESC, rental_id DESC;
> ```
>
> **실행 결과 W3-28b** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | rental_id | started_utc |
> |---|---|---|
> | S1 | R09 | 2026-05-18 15:30:00 |
> | S1 | R08 | 2026-05-18 15:00:00 |
> | S2 | R11 | 2026-05-21 01:00:00 |
> | S2 | R05 | 2026-05-18 00:00:00 |
> | S3 | R07 | 2026-05-18 14:59:59 |
> | S3 | R06 | 2026-05-18 06:00:00 |
> | S5 | R10 | 2026-05-20 15:00:00 |

| 고르는 기준 | `LATERAL` | `ROW_NUMBER` |
|---|---|---|
| 읽는 양 | 대여소마다 두 줄 근처. `(tenant_id, station_id, started_utc, rental_id)` 인덱스가 있어야 해요 | 지역의 대여 전부 |
| 알맞은 때 | 묶음은 적고 묶음마다 줄이 많을 때 | 묶음이 많고 거의 다 읽어야 할 때 |
| 대여가 없는 곳 | `LEFT JOIN LATERAL`로 남길 수 있어요 | 대여소 표를 따로 붙여야 해요 |

대여소가 50곳이면 원래 코드는 51번 왕복해요. 한 번의 조회가 빨라도 왕복이 응답 시간을 늘려요([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]).

문제: [[DB_연습문제#문제 28. 대여소마다 최근 두 건을 한 번에|문제 28]]

### 풀이 29. 한 달 통계가 느려요

**조건을 고치고 인덱스를 만들어도, 고르는 것은 옵티마이저예요. 계획으로 확인해요.**

**SQL: 답이 같은지 먼저 확인하기**

```sql
-- [W3-29a] 공통 (성능 DB)
SELECT COUNT(*) AS ride_count, SUM(fee_krw) AS billed_krw
FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';
```

**실행 결과 W3-29a** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| ride_count | billed_krw |
|---:|---:|
| 12096 | 12096000 |

원래 SQL의 답도 12,096건, 12,096,000원이에요. 2월의 양 끝을 9시간 앞으로 옮긴 거예요.

**SQL: 표에 가지 않아도 되는 인덱스와 MySQL의 계획**

```sql
-- [W3-29b] MySQL (성능 DB) (변동)
CREATE INDEX idx_month
    ON rental (tenant_id, station_id, ride_state, started_utc, fee_krw);
ANALYZE TABLE rental;

EXPLAIN SELECT COUNT(*), SUM(fee_krw) FROM rental       -- 한 달
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

EXPLAIN SELECT COUNT(*), SUM(fee_krw) FROM rental       -- 한 주
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-07 15:00:00'
  AND started_utc <  '2026-02-14 15:00:00';
```

**실행 결과 W3-29b** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=type,key,key_len,rows,Extra-->

| type | key | key_len | rows | Extra |
|---|---|---|---:|---|
| ref | PRIMARY | 34 | 50052 | Using where |

| type | key | key_len | rows | Extra |
|---|---|---|---:|---|
| range | idx_month | 114 | 3024 | Using where; Using index |

**한 주는 새 인덱스를 쓰고, 한 달은 쓰지 않아요.** 한 달을 물으면 MySQL은 A 지역 전체를 기본키로 훑는 쪽을 골랐어요. 인덱스에서 읽을 줄을 실제(12,096)의 두 배쯤으로 어림해서, 비용이 약 5,250으로 기본키 쪽의 약 5,019보다 조금 컸기 때문이에요(`optimizer_trace`에서 확인).

**SQL: 정말 더 느린 길을 골랐는지 재 보기**

```sql
-- [W3-29c] MySQL (성능 DB) (변동)
EXPLAIN ANALYZE SELECT COUNT(*), SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';

EXPLAIN ANALYZE SELECT COUNT(*), SUM(fee_krw)
FROM rental FORCE INDEX (idx_month)
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';
```

> [!quote]- 두 계획의 원본
> **실행 결과 W3-29c** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: count(0), sum(rental.fee_krw)  (cost=26.2 rows=1) (actual time=46.8..46.8 rows=1 loops=1)
>     -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.started_utc >= TIMESTAMP'2026-01-31 15:00:00') and (rental.started_utc < TIMESTAMP'2026-02-28 15:00:00'))  (cost=20.7 rows=55.6) (actual time=13.4..45.9 rows=12096 loops=1)
>         -> Index lookup on rental using PRIMARY (tenant_id='A')  (cost=20.7 rows=50052) (actual time=0.106..28.5 rows=80000 loops=1)
> ```
>
> ```text
> -> Aggregate: count(0), sum(rental.fee_krw)  (cost=7529 rows=1) (actual time=12.5..12.5 rows=1 loops=1)
>     -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-01-31 15:00:00') and (rental.started_utc < TIMESTAMP'2026-02-28 15:00:00'))  (cost=5250 rows=22790) (actual time=0.219..11.4 rows=12096 loops=1)
>         -> Covering index range scan on rental using idx_month over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-01-31 15:00:00' <= started_utc < '2026-02-28 15:00:00')  (cost=5250 rows=22790) (actual time=0.215..6.88 rows=12096 loops=1)
> ```

이 실습에서는 인덱스를 쓰게 한 쪽이 더 빨랐어요(원본의 `actual time`). 한 번 잰 값이라 배수까지 믿지는 않아요. 그래도 `FORCE INDEX`를 바로 코드에 넣지는 않아요. 데이터가 바뀌면 그 선택이 틀릴 수 있어요. 한 달 통계를 자주 본다면 **하루 통계표를 만들어 28줄만 더하는 것**이 더 근본적이에요([[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]).

**SQL: PostgreSQL의 계획**

```sql
-- [W3-29d] PostgreSQL (성능 DB)
CREATE INDEX idx_month
    ON rental (tenant_id, station_id, ride_state, started_utc, fee_krw);
VACUUM ANALYZE rental;

EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
SELECT COUNT(*), SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc <  '2026-02-28 15:00:00';
```

**실행 결과 W3-29d** · PostgreSQL 17.12에서 직접 실행

```text
Aggregate (actual rows=1 loops=1)
  ->  Index Only Scan using idx_month on rental (actual rows=12096 loops=1)
        Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (ride_state = 'CLOSED'::text) AND (started_utc >= '2026-01-31 15:00:00'::timestamp without time zone) AND (started_utc < '2026-02-28 15:00:00'::timestamp without time zone))
        Heap Fetches: 0
```

PostgreSQL은 한 달도 `Index Only Scan`을 골랐어요. `Heap Fetches: 0`은 표에 한 번도 가지 않았다는 뜻이에요. `VACUUM`이 "모두에게 보이는 페이지"를 표시해 둔 덕분이에요([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]).

문제: [[DB_연습문제#문제 29. 한 달 통계가 느려요|문제 29]]

### 풀이 30. 잔액이 음수가 되지 않게

**확인과 빼기를 한 문장에 넣고, 바뀐 줄 수로 성공을 알아내요.**

![[DB-연습_잔액_빼기.svg]]

**SQL: 모자라면 0줄이 바뀌는 UPDATE**

```sql
-- [W3-30] 공통 (연습 DB)
UPDATE wallet SET balance_krw = balance_krw - 700
WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700;
UPDATE wallet SET balance_krw = balance_krw - 700
WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700;
SELECT tenant_id, rider_id, balance_krw FROM wallet
WHERE rider_id = 'U1' ORDER BY tenant_id;
```

**실행 결과 W3-30** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
> UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND …
MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
PostgreSQL UPDATE 1

> UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND …
MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
PostgreSQL UPDATE 0
```

| tenant_id | rider_id | balance_krw |
|---|---|---:|
| A | U1 | 300 |
| B | U1 | 1000 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-30** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행 (변형 데이터) <!--옵션 변형-->
>
> ```text
> > UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
>
> > UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
> ```
>
> | tenant_id | rider_id | balance_krw |
> |---|---|---:|
> | A | U1 | 500 |
> | B | U1 | 5000 |

**동시에 와도 안전한 까닭은 줄 잠금이에요.** 두 번째 문장은 첫 번째가 커밋할 때까지 기다렸다가, 바뀐 잔액으로 조건을 **다시** 확인해요.

> [!quote]- 두 접속으로 실제로 겹쳐 본 기록
> **두 세션 실행 결과 W3-30** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700`<br>→ 1 row affected |  |
> | 3 |  | `UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700`<br>→ ⏳ 잠금 대기 시작 |
> | 4 | `COMMIT`<br>→ 성공 |  |
> | 5 |  | → 대기 끝: 0 rows affected |
> | 6 | `SELECT balance_krw FROM wallet WHERE tenant_id = 'A' AND rider_id = 'U1'`<br>→ **300** |  |
>
> **두 세션 실행 결과 W3-30** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700`<br>→ UPDATE 1 |  |
> | 3 |  | `UPDATE wallet SET balance_krw = balance_krw - 700 WHERE tenant_id = 'A' AND rider_id = 'U1' AND balance_krw >= 700`<br>→ ⏳ 잠금 대기 시작 |
> | 4 | `COMMIT`<br>→ COMMIT |  |
> | 5 |  | → 대기 끝: UPDATE 0 |
> | 6 | `SELECT balance_krw FROM wallet WHERE tenant_id = 'A' AND rider_id = 'U1'`<br>→ **300** |  |

**이렇게 쓰면 틀려요.** 앱이 잔액 1,000원을 읽고 `SET balance_krw = 300`이라고 쓰면, 동시에 온 두 요청이 모두 성공하고 잔액은 300원이에요. 1,400원어치를 700원에 준 거예요([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]). `CHECK (balance_krw >= 0)`도 이 실수는 못 막아요. 300은 음수가 아니거든요.

같은 결제가 **재시도**로 두 번 온 것인지, 정말 두 번 산 것인지는 이 문장이 구분하지 못해요. 그것은 요청의 번호로 막아요. 바로 다음 문제예요.

문제: [[DB_연습문제#문제 30. 잔액이 음수가 되지 않게|문제 30]]

### 풀이 31. 같은 충전이 두 번 와도

**처리했다는 기록을 먼저 넣고, 새로 들어갔을 때만 더해요.**

**SQL: MySQL. 바뀐 줄 수로 새 알림인지 알아내기**

```sql
-- [W3-31a] MySQL (연습 DB)
INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
VALUES ('E07', 'A', 'U2', 300)
ON DUPLICATE KEY UPDATE event_id = wallet_event.event_id;
SET @is_new = ROW_COUNT();
UPDATE wallet SET balance_krw = balance_krw + 300
WHERE tenant_id = 'A' AND rider_id = 'U2' AND @is_new = 1;
INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
VALUES ('E07', 'A', 'U2', 300)
ON DUPLICATE KEY UPDATE event_id = wallet_event.event_id;
SET @is_new = ROW_COUNT();
UPDATE wallet SET balance_krw = balance_krw + 300
WHERE tenant_id = 'A' AND rider_id = 'U2' AND @is_new = 1;
SELECT rider_id, balance_krw FROM wallet WHERE tenant_id = 'A' ORDER BY rider_id;
```

**실행 결과 W3-31a** · MySQL 8.4.13에서 직접 실행 (마지막 결과만) <!--옵션 마지막-->

| rider_id | balance_krw |
|---|---:|
| U1 | 1000 |
| U2 | 600 |

**SQL: PostgreSQL. 넣은 줄을 받아서 이어 쓰기**

```sql
-- [W3-31b] PostgreSQL (연습 DB)
WITH ins AS (
    INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
    VALUES ('E07', 'A', 'U2', 300)
    ON CONFLICT (event_id) DO NOTHING
    RETURNING tenant_id, rider_id, amount_krw
)
UPDATE wallet w SET balance_krw = w.balance_krw + ins.amount_krw
FROM ins
WHERE w.tenant_id = ins.tenant_id AND w.rider_id = ins.rider_id;
WITH ins AS (
    INSERT INTO wallet_event (event_id, tenant_id, rider_id, amount_krw)
    VALUES ('E07', 'A', 'U2', 300)
    ON CONFLICT (event_id) DO NOTHING
    RETURNING tenant_id, rider_id, amount_krw
)
UPDATE wallet w SET balance_krw = w.balance_krw + ins.amount_krw
FROM ins
WHERE w.tenant_id = ins.tenant_id AND w.rider_id = ins.rider_id;
SELECT rider_id, balance_krw FROM wallet WHERE tenant_id = 'A' ORDER BY rider_id;
```

**실행 결과 W3-31b** · PostgreSQL 17.12에서 직접 실행

```text
> WITH ins AS ( INSERT INTO wallet_event (event_id, tenant_id, rider_id, amou …
UPDATE 1

> WITH ins AS ( INSERT INTO wallet_event (event_id, tenant_id, rider_id, amou …
UPDATE 0
```

| rider_id | balance_krw |
|---|---:|
| U1 | 1000 |
| U2 | 600 |

같은 문장을 두 번 보냈는데 300원은 한 번만 더해졌어요. PostgreSQL의 두 번째 문장은 `UPDATE 0`이에요. 새로 들어간 줄이 없으니 이어받을 것도 없어요.

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-31a** · MySQL 8.4.13에서 직접 실행 (마지막 결과만, 변형 데이터) <!--옵션 마지막 변형-->
>
> | rider_id | balance_krw |
> |---|---:|
> | U1 | 500 |
> | U2 | 1200 |
> | U3 | 0 |
>
> **실행 결과 W3-31b** · PostgreSQL 17.12에서 직접 실행 (마지막 결과만, 변형 데이터) <!--옵션 마지막 변형-->
>
> | rider_id | balance_krw |
> |---|---:|
> | U1 | 500 |
> | U2 | 1200 |
> | U3 | 0 |

**꼭 한 트랜잭션으로 묶어요.** 기록만 커밋되고 더하기 전에 멈추면, 다시 온 알림은 "이미 처리함"이 돼서 300원이 영영 사라져요. MySQL의 `ROW_COUNT()`를 앱에서 쓰지 않는다면 `executeUpdate()`의 반환값으로 같은 판단을 해요.

**이렇게 쓰면 틀려요.** 먼저 `SELECT`로 `E07`이 있는지 보고 없으면 더하는 코드는, 두 알림이 **동시에** 오면 둘 다 "없음"을 보고 600원을 더해요([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]). MySQL의 `INSERT IGNORE`는 중복 말고 다른 오류까지 경고로 낮춰서 권하지 않아요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]).

문제: [[DB_연습문제#문제 31. 같은 충전이 두 번 와도|문제 31]]

### 풀이 32. 일감을 겹치지 않게 나누기

**잠긴 일감은 기다리지 않고 건너뛰어요.**

![[DB-연습_일감_나누기.svg]]

**SQL: 접속마다 실행할 것**

```sql
-- (발췌) 아래 기록에서 두 접속으로 실행했어요
BEGIN;
SELECT job_id FROM repair_job
WHERE job_state = 'READY'
ORDER BY job_id LIMIT 1
FOR UPDATE SKIP LOCKED;          -- 2번을 받았다면
UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 2;
COMMIT;
```

> [!quote]- 두 접속의 기록: `SKIP LOCKED`가 있을 때
> **두 세션 실행 결과 W3-32** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE SKIP LOCKED`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE SKIP LOCKED`<br>→ **3** |
> | 5 | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 2`<br>→ 1 row affected |  |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 3`<br>→ 1 row affected |
> | 8 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 W3-32** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE SKIP LOCKED`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE SKIP LOCKED`<br>→ **3** |
> | 5 | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 2`<br>→ UPDATE 1 |  |
> | 6 | `COMMIT`<br>→ COMMIT |  |
> | 7 |  | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 3`<br>→ UPDATE 1 |
> | 8 |  | `COMMIT`<br>→ COMMIT |

`SKIP LOCKED`가 없어도 같은 일감을 잡지는 않았어요. 대신 B가 A의 커밋을 **기다렸어요.** 수리 준비에 1분이 걸리면 다른 기사도 1분 동안 멈춰요.

> [!quote]- 두 접속의 기록: `SKIP LOCKED`가 없을 때
> **두 세션 실행 결과 W3-32a** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 2`<br>→ 1 row affected |  |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | → 대기 끝: **3** |
> | 8 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 W3-32a** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT job_id FROM repair_job WHERE job_state = 'READY' ORDER BY job_id LIMIT 1 FOR UPDATE`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `UPDATE repair_job SET job_state = 'WORKING' WHERE job_id = 2`<br>→ UPDATE 1 |  |
> | 6 | `COMMIT`<br>→ COMMIT |  |
> | 7 |  | → 대기 끝: **3** |
> | 8 |  | `COMMIT`<br>→ COMMIT |

- **잠근 채로 일하지 않아요.** `WORKING`으로 바꾸고 바로 커밋한 뒤에 일을 시작해요. 기사가 도중에 사라지면 `WORKING`에 머무르니, 시작 시각을 적어 두고 오래된 것을 되돌리는 일이 따로 필요해요.
- **통계에는 쓰지 않아요.** 잠긴 줄을 빼고 보여 주니 전체를 보는 조회에 쓰면 숫자가 틀려요. 일감을 나눌 때만 써요.

문제: [[DB_연습문제#문제 32. 일감을 겹치지 않게 나누기|문제 32]]

### 풀이 33. 오래된 줄을 나눠 지우기

**조금씩 지우고 바로 커밋해요. 0줄이 나오면 끝이에요.**

**SQL: MySQL. `DELETE`에 바로 `LIMIT`**

```sql
-- [W3-33a] MySQL (성능 DB)
CREATE INDEX idx_old ON rental (tenant_id, started_utc, rental_id);

DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
DELETE FROM rental
WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
ORDER BY started_utc, rental_id LIMIT 1000;
```

> [!quote]- 실행 결과: 1,000건, 1,000건, 400건, 0건
>
> **실행 결과 W3-33a** · MySQL 8.4.13에서 직접 실행
>
> ```text
> > DELETE FROM rental WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:0 …
> Query OK, 1000 rows affected
>
> > DELETE FROM rental WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:0 …
> Query OK, 1000 rows affected
>
> > DELETE FROM rental WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:0 …
> Query OK, 400 rows affected
>
> > DELETE FROM rental WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:0 …
> Query OK, 0 rows affected
> ```

**SQL: PostgreSQL. 지울 줄의 자리를 먼저 1,000개 찾기**

```sql
-- [W3-33b] PostgreSQL (성능 DB) (변동)
CREATE INDEX idx_old ON rental (tenant_id, started_utc, rental_id);
ANALYZE rental;

DELETE FROM rental WHERE ctid = ANY (ARRAY(
    SELECT ctid FROM rental
    WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
    ORDER BY started_utc, rental_id LIMIT 1000));

EXPLAIN (COSTS OFF) DELETE FROM rental WHERE ctid = ANY (ARRAY(
    SELECT ctid FROM rental
    WHERE tenant_id = 'A' AND started_utc < '2026-01-03 15:00:00'
    ORDER BY started_utc, rental_id LIMIT 1000));
```

> [!quote]- 실행 결과: 1,000건을 지우고, 계획 보기
>
> **실행 결과 W3-33b** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> DELETE 1000
> ```
>
> ```text
> Delete on rental
>   InitPlan 1
>     ->  Limit
>           ->  Sort
>                 Sort Key: rental_1.started_utc, rental_1.rental_id
>                 ->  Bitmap Heap Scan on rental rental_1
>                       Recheck Cond: (((tenant_id)::text = 'A'::text) AND (started_utc < '2026-01-03 15:00:00'::timestamp without time zone))
>                       ->  Bitmap Index Scan on idx_old
>                             Index Cond: (((tenant_id)::text = 'A'::text) AND (started_utc < '2026-01-03 15:00:00'::timestamp without time zone))
>   ->  Tid Scan on rental
>         TID Cond: (ctid = ANY ((InitPlan 1).col1))
> ```

MySQL은 1,000건, 1,000건, 400건, 그리고 0건을 지웠어요. PostgreSQL도 같은 문장을 되풀이하면 같은 순서로 줄어요. 계획의 `Tid Scan`은 찾은 자리로 바로 가서 지운다는 뜻이에요.

| 정할 것 | 까닭 |
|---|---|
| 한 번에 지울 양 | 많으면 오래 잠그고 복제본이 늦어져요. 적으면 오래 걸려요. 재 보고 정해요 |
| 사이의 쉼 | 복제 지연이 늘면 쉬어요([[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?\|26장]]) |
| 지울 줄을 찾는 인덱스 | 없으면 1,000건을 지울 때마다 표 전체를 읽어요 |
| 지운 뒤의 공간 | 파일은 바로 줄지 않아요. PostgreSQL은 `VACUUM`이 다시 쓸 자리로 만들어요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24장]]) |

날마다 지울 데이터라면 처음부터 날짜로 **파티션**을 나누고, 오래된 파티션을 통째로 떼는 편이 훨씬 가벼워요([[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]).

문제: [[DB_연습문제#문제 33. 오래된 줄을 나눠 지우기|문제 33]]

### 풀이 34. 동료의 SQL을 검토해요

**오류가 없다는 것은 답이 맞다는 뜻이 아니에요. 줄 하나의 뜻부터 확인해요.**

**SQL: 동료의 것을 그대로 실행**

```sql
-- [W3-34x] 공통 (연습 DB)
SELECT s.station_id, COUNT(*) AS ride_count,
       COUNT(DISTINCT r.rider_id) AS rider_count, SUM(r.fee_krw) AS billed_krw
FROM station s
LEFT JOIN rental r          ON r.station_id = s.station_id
LEFT JOIN payment_attempt p ON p.rental_id = r.rental_id
WHERE s.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND CAST(r.started_utc AS DATE) = '2026-05-18'
GROUP BY s.station_id
ORDER BY s.station_id;
```

**실행 결과 W3-34x** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | ride_count | rider_count | billed_krw |
|---|---:|---:|---:|
| S1 | 2 | 2 | 1700 |
| S2 | 2 | 2 | 500 |

요청은 네 곳인데 두 곳만 나왔고, 가람역은 2,000원이 아니라 1,700원이에요.

| 잘못된 곳 | 무슨 일이 생기나 | 고치기 |
|---|---|---|
| 대여를 `station_id`만으로 이음 | B 지역의 대여가 섞여요 | `tenant_id`도 이어요 |
| 쓰지도 않는 결제를 이음 | 나눠 낸 대여가 여러 줄이 되고, 지역도 빠져 있어요 | 지워요 |
| 반납 상태를 `WHERE`에 둠 | 대여가 없는 곳이 사라져요 | `ON`으로 옮겨요 |
| UTC 날짜로 자름 | 한국의 0시부터 9시까지가 전날로 가고, 열을 감싸 인덱스도 못 써요 | 한국의 하루를 UTC 구간으로 적어요 |
| `COUNT(*)` | 0건인 곳을 1건으로 세요 | `COUNT(r.rental_id)` |
| `SUM`을 그대로 둠 | 0건인 곳이 NULL이에요 | `COALESCE(…, 0)` |

`COUNT(*)`와 `SUM`은 지금 결과에서는 **드러나지 않아요.** 빈 대여소가 이미 사라졌으니까요. 조건을 `ON`으로 옮기는 순간 나타나요. 한 곳만 고치고 다시 보지 않으면 놓쳐요.

**SQL: 모두 고친 것**

```sql
-- [W3-34] 공통 (연습 DB)
SELECT s.station_id, COUNT(r.rental_id) AS ride_count,
       COUNT(DISTINCT r.rider_id) AS rider_count,
       COALESCE(SUM(r.fee_krw), 0) AS billed_krw
FROM station s
LEFT JOIN rental r
  ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
 AND r.ride_state = 'CLOSED'
 AND r.started_utc >= '2026-05-17 15:00:00'
 AND r.started_utc <  '2026-05-18 15:00:00'
WHERE s.tenant_id = 'A'
GROUP BY s.station_id
ORDER BY s.station_id;
```

**실행 결과 W3-34** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | ride_count | rider_count | billed_krw |
|---|---:|---:|---:|
| S1 | 2 | 2 | 2000 |
| S2 | 2 | 2 | 500 |
| S3 | 0 | 0 | 0 |
| S4 | 0 | 0 | 0 |

> [!quote]- 변형 데이터의 결과
> **실행 결과 W3-34** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (변형 데이터) <!--옵션 변형-->
>
> | station_id | ride_count | rider_count | billed_krw |
> |---|---:|---:|---:|
> | S1 | 2 | 2 | 3000 |
> | S2 | 2 | 2 | 1500 |
> | S3 | 1 | 1 | 500 |
> | S4 | 0 | 0 | 0 |
> | S5 | 0 | 0 | 0 |

동료에게는 "틀렸어요"보다 **깨지는 줄**을 보여 줘요. "R02는 한국 시각으로 18일 0시에 시작했는데 이 SQL에서는 빠져요"처럼요.

문제: [[DB_연습문제#문제 34. 동료의 SQL을 검토해요|문제 34]]
