---
title: 1부. 한 행의 의미와 데이터 모델링
tags: [database]
part: 1
checked: 2026-12-23
---

# 1부. 한 행의 의미와 데이터 모델링

데이터베이스에서 나온 숫자가 틀렸다면, 십중팔구 SQL 문법이 아니라 **"이 표의 한 줄이 무엇을 뜻하는가"를** 놓친 거예요. 1부는 그 질문에서 시작해요. 00장에서 작은 표로 사고를 한 번 겪고, 01장에서 표를 설계하고, 02장에서 칸에 넣을 값의 종류를 정하고, 03장에서 잘못된 값이 아예 들어오지 못하게 막아요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#00장. 2,500원이 왜 3,500원이 됐을까?\|00장]] | 2,500원이 왜 3,500원이 됐을까? | 표의 한 줄이 무엇인지 말하고, 숫자가 부풀려진 자리를 손으로 찾아요 |
| [[#01장. 업무 문장을 어떻게 테이블로 바꿀까?\|01장]] | 업무 문장을 어떻게 테이블로 바꿀까? | 문장에서 테이블과 키를 뽑아 관계 그림(ERD)을 그려요 |
| [[#02장. 같은 값이 저장될 때 왜 달라질까?\|02장]] | 같은 값이 저장될 때 왜 달라질까? | 요금, 코드, 좌표, 시각에 맞는 자료형을 고르고 경계값을 시험해요 |
| [[#03장. 잘못된 데이터를 처음부터 막을 수 있을까?\|03장]] | 잘못된 데이터를 처음부터 막을 수 있을까? | 중복이 만드는 문제를 찾아 표를 나누고 제약조건으로 지켜요 |

> [!note] 읽는 방법
> 장마다 맨 위에 **한 문장 답, 그림, 기억할 세 줄**이 있어요. 처음에는 그림을 따라 읽고, SQL은 직접 실행하면서 따라가요. 접힌 상자는 원본 전체나 더 깊은 이야기라서, 처음에는 펴지 않아도 다음 장을 읽을 수 있어요.
>
> SQL 블록 첫 줄의 `[00-01] 공통`은 "00장의 1번 예제이고 MySQL과 PostgreSQL에서 똑같이 실행된다"는 뜻이에요. `실행 결과`라고 적힌 표는 모두 실제로 실행해서 받은 값이고, `(발췌)`는 긴 SQL에서 볼 곳만 옮긴 거예요.

---

## 00장. 2,500원이 왜 3,500원이 됐을까?

**결제를 옆에 붙이는 순간 두 번 나눠 낸 대여가 두 줄이 됐고, 그 요금 1,000원이 한 번 더 더해졌어요.**

![[DB-00_한_건이_두_줄.svg]]

- 숫자를 보기 전에 **"이 표의 한 줄이 무엇인가"부터** 말해요.
- 결제를 붙이면 한 줄의 뜻이 "대여 한 건"에서 **"대여와 결제의 짝"으로** 바뀌어요.
- 여러 개가 딸린 표는 **먼저 한 줄로 접고, 그다음에** 붙여요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | 없어요. 더하기만 할 수 있으면 돼요 |
| 끝나면 할 수 있는 일 | 표의 한 줄이 무엇을 뜻하는지 말하고, 합계가 부풀려진 줄을 짚어요. 데이터베이스에 접속해서 첫 SQL을 실행해요 |
| 쓰는 데이터 | 공공자전거 서비스를 흉내 낸 가상의 데이터예요. 실제 지역의 운영 자료나 정산 규칙이 아니에요 |

### 0.1 손으로 먼저 더해 보기

공공자전거 회사에 이런 부탁이 왔어요.

> "A 지역에서 5월 18일에 빌리고 반납까지 끝난 대여, 요금이 다 해서 얼마예요?"

해당하는 대여만 추린 표예요. **한 줄이 대여 한 건**이고, 더하면 **2,500원**이에요.

| 대여 | 대여소 | 이용자 | 요금 |
|---|---|---|---:|
| R02 | S1 가람역 | U1 | 1,000원 |
| R03 | S1 가람역 | U2 | 1,000원 |
| R04 | S2 도서관 | U1 | 500원 |
| R05 | S2 도서관 | U3 | 0원 |

부탁이 하나 더 왔어요. "그중에 실제로 결제된 금액도 옆에 붙여 주세요." 결제 기록은 다른 표에 있고, 거기서는 **한 줄이 결제 시도 한 번**이에요.

| 결제 시도 | 어느 대여의 결제인가 | 결과 | 금액 |
|---|---|---|---:|
| P01 | R02 | 실패 | 1,000원 |
| P02 | R02 | 성공 | 600원 |
| P03 | R02 | 성공 | 400원 |
| P04 | R03 | 성공 | 1,000원 |
| P05 | R04 | 성공 | 200원 |

R02를 빌린 U1은 1,000원을 한 번에 내려다 실패하고 600원과 400원으로 나눠 냈어요. R04는 500원 가운데 200원만 냈고, R05는 0원이라 결제한 적이 없어요. 읽기 전에 종이에 그려 보세요. **R02 옆에는 무엇을 적어야 할까요?**

### 0.2 줄이 늘면 요금도 두 번 더해져요

성공한 결제만 붙인 표가 이 장 맨 위 그림의 오른쪽이에요. R02에 붙일 결제가 두 개라서 R02를 두 번 적었고, 요금 1,000원도 따라서 두 번 적혔어요.

| | 한 줄의 뜻 | 줄 수 | 요금 칸의 합 |
|---|---|---:|---:|
| 붙이기 전 | 대여 한 건 | 4 | 2,500원 |
| 붙인 다음 | 대여와 성공한 결제의 짝 하나 (결제가 없으면 대여만) | 5 | 3,500원 |

"그럼 같은 값은 한 번만 더하면 되지 않나?" 하고 중복을 지우면 더 틀려요.

![[DB-00_다른_대여까지_지움.svg]]

R02와 R03은 서로 다른 대여인데 **요금이 우연히 같았을 뿐**이에요. 중복을 지우라고만 하고 "무엇의 중복인지"는 말하지 않은 거예요. 3,500원도 1,500원도 계산은 맞았어요. **세려던 것과 센 것이 달랐어요.**

### 0.3 먼저 접고, 나중에 붙이면 맞아요

![[DB-00_접고_붙이기.svg]]

결제를 대여마다 한 줄로 접으면 이 표도 한 줄이 대여 한 건이에요. 양쪽의 뜻이 같으니 붙여도 줄이 늘지 않아요. **아직 안 낸 돈**은 R04의 500원에서 200원을 뺀 **300원**이에요.

**정확히 말하면** R05의 낸 돈 0원은 우리가 정한 규칙이에요. 결제 기록이 없는 대여를 붙이면 SQL에서는 0이 아니라 "값이 없음"이 나타나서 따로 처리해야 해요([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]). 접고 붙이는 SQL은 [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]과 [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]에서 써요.

### 0.4 데이터베이스를 켜고 접속하기

준비물은 [Docker Desktop](https://www.docker.com/products/docker-desktop/) 하나예요. Docker는 프로그램을 필요한 환경까지 통째로 상자(컨테이너)에 담아 실행하는 도구라서, 데이터베이스를 내 컴퓨터에 직접 설치하지 않아도 돼요.

**터미널: 이 교재의 실습 폴더에서 두 데이터베이스 켜기**

```bash
cd _실습
./lab.sh up
```

처음에는 내려받느라 몇 분 걸려요. `dblab 준비 끝`부터 다섯 줄이 나오면 성공이에요. 지금 쓸 것은 `dblab`이고, 위에서 본 대여와 결제가 이미 들어 있어요.

| 하는 일 | MySQL | PostgreSQL |
|---|---|---|
| 접속 | `./lab.sh mysql` | `./lab.sh psql` |
| 접속됐다는 표시 | `mysql>` | `dblab=#` |
| SQL 실행 | 문장 끝에 `;`를 붙이고 Enter | 같아요 |
| 어떤 표가 있나 보기 | `SHOW TABLES;` | `\dt` |
| 나가기 | `exit` | `\q` |
| 데이터를 처음으로 되돌리기 | 밖으로 나와서 `./lab.sh reset` | 같아요 |

> [!tip] 자주 만나는 문제
> - `Cannot connect to the Docker daemon`: Docker Desktop이 꺼져 있어요. 앱을 켜고 다시 해요.
> - `port is already allocated`: 13306이나 15432 포트를 다른 프로그램이 쓰고 있어요. `compose.yaml`의 `127.0.0.1:13306`에서 앞 번호를 바꿔요.
> - 프롬프트가 `->`나 `dblab-#`로 바뀌었어요: 문장이 안 끝났다고 기다리는 중이에요. `;`를 치고 Enter를 눌러요.
> - 실수로 데이터를 망가뜨렸어요: 실습용이라 괜찮아요. `./lab.sh reset`이면 처음으로 돌아가요.

> [!note] 처음에는 MySQL만 따라 해도 충분해요
> 기준은 MySQL 8.4이고 PostgreSQL 17은 비교용이에요. 결과가 서로 다를 때만 멈춰서 이유를 설명해요. 두 버전은 결과를 똑같이 재현하려고 고정한 것이고, 가장 새로운 버전이라는 뜻은 아니에요.

### 0.5 첫 SQL: 필요한 줄만 남기기

`SELECT`는 "보여 줘", `FROM`은 "어느 표에서", `ORDER BY`는 "이 순서로"예요. 대여표를 통째로 보면 여덟 줄이에요.

**SQL: 대여표 전부 보기**

```sql
-- [00-01] 공통
SELECT tenant_id, rental_id, station_id, rider_id,
       started_utc, ride_state, fee_krw
FROM rental
ORDER BY tenant_id, rental_id;
```

**실행 결과 00-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | rental_id | station_id | rider_id | started_utc | ride_state | fee_krw |
|---|---|---|---|---|---|---:|
| A | R01 | S1 | U1 | 2026-05-17 14:59:59 | CLOSED | 900 |
| A | R02 | S1 | U1 | 2026-05-17 15:00:00 | CLOSED | 1000 |
| A | R03 | S1 | U2 | 2026-05-18 00:00:00 | CLOSED | 1000 |
| A | R04 | S2 | U1 | 2026-05-18 00:00:00 | CLOSED | 500 |
| A | R05 | S2 | U3 | 2026-05-18 14:59:59 | CLOSED | 0 |
| A | R06 | S3 | U4 | 2026-05-18 06:00:00 | OPEN | NULL |
| A | R07 | S1 | U1 | 2026-05-18 15:00:00 | CLOSED | 700 |
| B | R02 | S1 | U1 | 2026-05-17 15:00:00 | CLOSED | 8000 |

담당자가 준 표는 네 줄이었어요. `WHERE`는 "이 조건이 참인 줄만"이라는 뜻이고, 조건 셋이 거름망처럼 네 줄을 걸러요.

![[DB-00_거름망_셋.svg]]

- **지역.** `tenant_id`는 지역 칸이에요. B 지역에도 R02가 있어요. 번호가 같아도 지역이 다르면 다른 대여예요.
- **반납.** `CLOSED`는 반납 완료, `OPEN`은 타는 중이에요. R06의 요금 `NULL`은 0원이 아니라 **"아직 모름"이에요**.
- **날짜.** 표는 시각을 **UTC**(협정 세계시, 전 세계가 기준으로 쓰는 시계)로 저장해요. 한국은 UTC보다 9시간 빨라서, R02의 `2026-05-17 15:00:00`이 한국에서는 5월 18일 0시예요.

![[DB-00_하루의_경계.svg]]

그래서 날짜 조건은 "UTC로 5월 17일 15시 **이상**, 5월 18일 15시 **미만**"이에요. 1초 차이로 R01은 빠지고 R05는 들어가요.

**SQL: 거름망 셋을 모두 건 문장**

```sql
-- [00-04] 공통
SELECT rental_id, station_id, rider_id, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00'
ORDER BY rental_id;
```

**실행 결과 00-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | station_id | rider_id | fee_krw |
|---|---|---|---:|
| R02 | S1 | U1 | 1000 |
| R03 | S1 | U2 | 1000 |
| R04 | S2 | U1 | 500 |
| R05 | S2 | U3 | 0 |

> [!quote]- 거름망을 하나씩 늘려 본 SQL과 결과: 지역만, 지역과 반납
> **SQL: A 지역만**
>
> ```sql
> -- [00-02] 공통
> SELECT rental_id, started_utc, ride_state, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
> ORDER BY rental_id;
> ```
>
> **실행 결과 00-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc | ride_state | fee_krw |
> |---|---|---|---:|
> | R01 | 2026-05-17 14:59:59 | CLOSED | 900 |
> | R02 | 2026-05-17 15:00:00 | CLOSED | 1000 |
> | R03 | 2026-05-18 00:00:00 | CLOSED | 1000 |
> | R04 | 2026-05-18 00:00:00 | CLOSED | 500 |
> | R05 | 2026-05-18 14:59:59 | CLOSED | 0 |
> | R06 | 2026-05-18 06:00:00 | OPEN | NULL |
> | R07 | 2026-05-18 15:00:00 | CLOSED | 700 |
>
> **SQL: A 지역에서 반납한 것만**
>
> ```sql
> -- [00-03] 공통
> SELECT rental_id, started_utc, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
>   AND ride_state = 'CLOSED'
> ORDER BY rental_id;
> ```
>
> **실행 결과 00-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc | fee_krw |
> |---|---|---:|
> | R01 | 2026-05-17 14:59:59 | 900 |
> | R02 | 2026-05-17 15:00:00 | 1000 |
> | R03 | 2026-05-18 00:00:00 | 1000 |
> | R04 | 2026-05-18 00:00:00 | 500 |
> | R05 | 2026-05-18 14:59:59 | 0 |
> | R07 | 2026-05-18 15:00:00 | 700 |

이제 더해요. `COUNT(*)`는 줄의 개수를 세고, `SUM`은 칸을 더하고, `AS`는 결과 칸에 이름을 붙여요.

**SQL: 줄 수와 요금 합계**

```sql
-- [00-05] 공통
SELECT COUNT(*) AS rental_count, SUM(fee_krw) AS total_fee
FROM rental
WHERE tenant_id = 'A'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-05-17 15:00:00'
  AND started_utc <  '2026-05-18 15:00:00';
```

**실행 결과 00-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_count | total_fee |
|---:|---:|
| 4 | 2500 |

손으로 더한 값과 같아요.

### 0.6 사고를 직접 재현하기

`LEFT JOIN`은 "왼쪽 표의 줄은 모두 남기고, 오른쪽에서 짝을 찾아 붙여 줘"예요. 문장은 [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]에서 한 줄씩 배우니 지금은 **결과의 줄 수**만 봐요.

**SQL: 대여에 성공한 결제 붙이기**

```sql
-- [00-06] 공통
SELECT r.rental_id, r.fee_krw, p.attempt_id, p.amount_krw
FROM rental AS r
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = r.tenant_id
 AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A'
  AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
ORDER BY r.rental_id, p.attempt_id;
```

**실행 결과 00-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | attempt_id | amount_krw |
|---|---:|---|---:|
| R02 | 1000 | P02 | 600 |
| R02 | 1000 | P03 | 400 |
| R03 | 1000 | P04 | 1000 |
| R04 | 500 | P05 | 200 |
| R05 | 0 | NULL | NULL |

종이에 그린 대로 R02가 두 줄이에요. 같은 표를 네 가지로 세고 더해 봐요.

**SQL: 줄 수, 대여 수, 두 가지 합계**

```sql
-- [00-07] 공통
SELECT COUNT(*)                  AS line_count,
       COUNT(DISTINCT r.rental_id) AS rental_count,
       SUM(r.fee_krw)            AS sum_all_lines,
       SUM(DISTINCT r.fee_krw)   AS sum_distinct_values
FROM rental AS r
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = r.tenant_id
 AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A'
  AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00';
```

**실행 결과 00-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| line_count | rental_count | sum_all_lines | sum_distinct_values |
|---:|---:|---:|---:|
| 5 | 4 | 3500 | 1500 |

줄은 5개인데 대여는 4건이에요. **줄 수와 대여 수가 다르면 대여의 값을 그냥 더하면 안 돼요.** 가장 먼저 봐야 할 경고등이에요.

**정확히 말하면** `SUM(DISTINCT ...)`은 서로 다른 **값**만 더해요. "서로 다른 대여"만 더하라는 뜻이 아니에요.

### 0.7 접속 하나가 대화 하나예요

![[DB-00_접속은_대화.svg]]

방금 한 일에 이름을 붙이면 이래요.

| 이름 | 하는 일 | 방금 한 일에서는 |
|---|---|---|
| **데이터베이스**(database, DB) | 서로 관련된 데이터를 모아 둔 것 | `dblab` 안의 표 세 개 |
| **DBMS**(database management system) | 데이터를 저장하고, 여러 사람이 동시에 써도 망가지지 않게 관리하는 프로그램 | MySQL, PostgreSQL 서버 |
| **SQL**(Structured Query Language) | DBMS에게 일을 시키는 언어. "어떻게 찾을지"가 아니라 "무엇을 원하는지"를 적어요 | `SELECT ... FROM ...` |
| **클라이언트**(client) | SQL을 보내고 결과를 받는 쪽 | 터미널의 `mysql`, `psql` |
| **세션**(session) | 접속해서 나갈 때까지 이어지는 대화 한 번 | `mysql>`이 떠 있는 동안 |
| **테이블**(table) | 같은 종류의 사실을 줄로 모은 표 | `rental` |
| **행**(row), **열**(column) | 표의 한 줄, 한 칸짜리 항목 | R02의 줄, `fee_krw` 칸 |
| **스키마**(schema) | 어떤 표에 어떤 열과 규칙을 둘지 정한 설계 | `rental`에 `fee_krw` 칸이 있다는 약속 |

**정확히 말하면** 시간대 설정, 끝나지 않은 작업, 잠금은 모두 **세션마다 따로** 있어요. 그래서 "내 화면에서는 보이는데 서버에서는 안 보여요" 같은 일이 생겨요. [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?|20장]]부터 이 이야기가 중요해져요.

터미널을 두 개 열어 각각 접속하고 아래를 실행하면 서로 다른 번호가 나와요.

**SQL: 내 세션 번호 보기 (MySQL)**

```sql
-- [00-08] MySQL (변동)
SELECT CONNECTION_ID() AS my_session,
       DATABASE() AS my_database,
       VERSION() AS my_version;
```

**실행 결과 00-08** · MySQL 8.4.13에서 직접 실행

| my_session | my_database | my_version |
|---:|---|---|
| 2575 | dblab | 8.4.13 |

> [!quote]- PostgreSQL에서 세션 번호 보기
> ```sql
> -- [00-09] PostgreSQL (변동)
> SELECT pg_backend_pid() AS my_session,
>        current_database() AS my_database,
>        current_setting('server_version') AS my_version;
> ```
>
> **실행 결과 00-09** · PostgreSQL 17.12에서 직접 실행
>
> | my_session | my_database | my_version |
> |---:|---|---|
> | 11135 | dblab | 17.12 (Debian 17.12-1.pgdg13+1) |

### 0.8 실무로 넓히기: 자바 서버도 다섯 줄을 받아요

Spring으로 만든 서버도 터미널의 `mysql`과 똑같은 클라이언트예요. 결제를 붙인 SQL을 자바에서 실행하면 서버에도 다섯 줄이 와요.

**자바: 결과의 한 줄이 "대여"라고 착각한 코드**

```java
// (발췌)
List<RentalRow> rows = jdbcTemplate.query(sql, rowMapper);
int count = rows.size();   // 5인데 대여는 4건
int total = rows.stream()
    .mapToInt(RentalRow::fee).sum();   // 3500인데 청구액은 2500
```

오류도 경고도 없어요. 틀렸다는 사실은 정산할 때 알게 돼요. 그래서 조회 SQL을 쓸 때마다 물어요.

1. **결과 한 줄은 무엇인가요?** "대여 한 건"처럼 한 문장으로 답할 수 있어야 해요.
2. **그 한 줄을 하나로 정해 주는 값은 무엇인가요?** 여기서는 지역과 대여 번호예요.
3. **지금 더하는 값은 그 한 줄에 딱 한 번 있나요?** 두 번 있으면 부풀려져요.

### 0.9 직접 해 보기

연필과 종이로 먼저 풀고, SQL로 확인해요. 줄 수를 먼저 맞추고 합계를 맞춰요. **줄 수가 틀리면 합계가 맞아도 우연이에요.**

- **남은 300원 내기.** R04의 이용자가 남은 300원을 마저 냈어요. 결제 표에 `P06, R04, 성공, 300원` 한 줄이 늘었어요. 결제를 바로 붙인 표는 몇 줄이 되고, 요금 칸의 합은 얼마가 될까요? 올바른 청구액과 미수액은요?
- **R03이 900원이었다면.** R03의 요금이 1,000원이 아니라 900원이었다면 `SUM(DISTINCT fee_krw)`는 얼마일까요? 그 값이 정답과 같다면 이 방법을 써도 될까요?
- **결제 시도 모두 보기.** `payment_attempt` 표에서 A 지역의 결제 시도를 모두 보여 주는 SQL을 써 보세요. 몇 줄이 나와야 하나요? 그중 성공만 남기면요?

> [!success]- 해설: 남은 300원 내기, 6줄에 4,000원
> R02가 두 줄, R03이 한 줄, R04가 **두 줄**, R05가 한 줄이라 6줄이에요. 요금 칸의 합은 1,000×2 + 1,000 + 500×2 + 0 = 4,000원으로 더 틀려져요.
>
> 올바른 청구액은 여전히 2,500원이고, 낸 돈도 2,500원이 되어 미수액은 0원이에요. **결제가 늘었는데 청구액이 변하면 계산이 틀린 거예요.**

> [!success]- 해설: R03이 900원이었다면, 2,400원으로 우연히 맞아요
> 요금은 1,000, 900, 500, 0원으로 모두 달라요. R02가 두 줄이 돼도 같은 값이 지워지니 2,400원이고, 이때의 정답도 2,400원이에요. 하지만 요금이 같은 대여가 하나라도 생기는 날 틀려요. 데이터에 따라 맞았다 틀렸다 하는 방법은 쓰면 안 돼요.

> [!success]- 해설: 결제 시도 모두 보기, 5줄
> `AND pay_state = 'CAPTURED'`를 더하면 실패한 P01이 빠져 4줄이에요. `tenant_id` 조건을 빼먹으면 B 지역의 P02까지 나와서 6줄이 돼요.
>
> ```sql
> -- [00-10] 공통
> SELECT attempt_id, rental_id, pay_state, amount_krw
> FROM payment_attempt
> WHERE tenant_id = 'A'
> ORDER BY attempt_id;
> ```
>
> **실행 결과 00-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | attempt_id | rental_id | pay_state | amount_krw |
> |---|---|---|---:|
> | P01 | R02 | FAILED | 1000 |
> | P02 | R02 | CAPTURED | 600 |
> | P03 | R02 | CAPTURED | 400 |
> | P04 | R03 | CAPTURED | 1000 |
> | P05 | R04 | CAPTURED | 200 |

더 풀어 보기: [[DB_연습문제#문제 01. 우리 지역 대여소만|문제 01]]

### 0.10 복습하고 넘어가기

**핵심 세 문장**

1. 숫자를 보기 전에 "결과 한 줄이 무엇인가"를 먼저 말해요.
2. 한 건에 여러 개가 딸린 표를 바로 붙이면 줄이 늘고, 늘어난 줄의 값은 여러 번 더해져요.
3. `DISTINCT`는 값의 중복을 지워요. 대여의 중복을 지우는 게 아니에요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "SQL이 오류 없이 돌았으니 숫자도 맞다" | 문법이 맞다는 뜻일 뿐이에요. 3,500원도 1,500원도 오류 없이 나왔어요 |
| "이상하면 `DISTINCT`를 붙여 본다" | 원인을 가려 버려요. 줄이 왜 늘었는지부터 찾아요 |
| "데이터베이스가 5월 18일을 알아서 계산한다" | 저장된 시각이 어느 시계 기준인지는 사람이 정하고 맞춰야 해요 |

**면접 질문.** "조인한 뒤 합계가 예상보다 커졌어요. 무엇부터 확인하나요?" 이어지는 질문: "`DISTINCT`를 붙였더니 숫자가 맞았어요. 그대로 배포해도 되나요?" 모범 답변은 [[DB_면접_문제집#면접 00. 조인한 뒤 합계가 예상보다 커졌어요. 무엇부터 확인하나요?|면접 00]]에 있어요.

**근거.** 이 장의 숫자는 모두 직접 실행한 결과예요. `SUM(DISTINCT ...)`이 서로 다른 값만 더한다는 규칙은 [MySQL 8.4 Aggregate Function Descriptions](https://dev.mysql.com/doc/refman/8.4/en/aggregate-functions.html)의 `SUM()` 항목과 [PostgreSQL 17 Aggregate Expressions](https://www.postgresql.org/docs/17/sql-expressions.html#SYNTAX-AGGREGATES)에 있어요.

**다음 장으로.** 지금은 누가 만들어 둔 표를 읽기만 했어요. 왜 대여와 결제를 한 표에 넣지 않고 둘로 나눴을까요? 왜 `tenant_id`가 모든 표에 있을까요? [[#01장. 업무 문장을 어떻게 테이블로 바꿀까?|01장]]에서 빈 종이로 돌아가 직접 표를 만들어요.

---

## 01장. 업무 문장을 어떻게 테이블로 바꿀까?

**대여소 번호는 지역마다 따로 붙이니까, 지역과 번호를 함께 봐야 대여소 하나가 정해져요. 표도 그렇게 만들어요.**

![[DB-01_번호만으로는_부족해요.svg]]

- 업무 문장에서 **기록할 대상은 표**가 되고, 알아야 할 사실은 열이 돼요.
- 두 대상이 **양쪽에서 몇 개까지 붙는지** 물어야 열을 둘 자리가 정해져요.
- 줄 하나를 정해 주는 값은 **업무의 약속**에서 나와요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#00장. 2,500원이 왜 3,500원이 됐을까?\|00장]]의 "한 줄이 무엇인가" |
| 끝나면 할 수 있는 일 | 업무 문장에서 테이블, 열, 관계, 키를 뽑아 ERD로 그리고 간단한 `CREATE TABLE`로 옮겨요 |
| 새로 나오는 말 | 엔터티, 속성, 관계, 후보키, 기본키, 대체키, 복합키, 외래키 |

### 1.1 문장에 밑줄을 그으면 표의 재료가 나와요

기획자가 이렇게 적어 줬어요.

> "여러 **지역**이 우리 서비스를 써요. 지역마다 **대여소**를 운영하고, 대여소 번호는 지역에서 알아서 붙여요. **이용자**는 대여소에서 자전거를 빌려요(**대여**). 요금이 생기면 **결제**하는데, 실패할 수도 있고 나눠 낼 수도 있어요. 이용자는 자주 가는 대여소를 **즐겨찾기**할 수 있어요."

![[DB-01_문장에서_표로.svg]]

기록할 대상을 **엔터티**(entity), 그 대상에 대해 알아야 할 사실을 **속성**(attribute), 대상 사이의 동사를 **관계**(relationship)라고 해요. 이 문장의 엔터티는 지역, 대여소, 이용자, 대여, 결제, 즐겨찾기예요.

설계가 갈리는 곳은 **"몇 개까지?"예요**. "대여 하나에 결제가 몇 번까지?"에 "한 번"이라고 답했다면 결제 금액을 대여표의 열로 넣었을 거예요. 나중에 나눠 내기가 생기면 표를 통째로 다시 만들어야 해요.

### 1.2 관계의 종류는 양쪽에서 세어 봐야 정해져요

![[DB-01_양쪽에서_세기.svg]]

이런 그림을 **ERD**(entity-relationship diagram)라고 해요. 첫 줄은 "대여소 하나에는 대여가 0건 이상 있고, 대여 한 건은 정확히 대여소 한 곳에서 출발한다"로 읽어요. 새 발가락처럼 갈라진 끝이 "여럿"이라 까마귀발(crow's foot) 표기라고 불러요.

| 질문 | 답 | 반대쪽에서 묻기 | 답 | 종류 |
|---|---|---|---|---|
| 대여소 하나에 대여는 몇 건? | 0건 이상 | 대여 한 건이 출발한 대여소는? | 정확히 1곳 | **1:N** |
| 대여 한 건에 결제 시도는 몇 번? | 0번 이상 | 결제 시도 하나는 어느 대여의 것? | 정확히 1건 | **1:N** |
| 이용자 한 명이 즐겨찾기한 대여소는? | 0곳 이상 | 대여소 하나를 즐겨찾기한 사람은? | 0명 이상 | **N:M** |
| 대여 한 건의 반납 사진은? | 0장 또는 1장 | 사진 한 장은 어느 대여의 것? | 정확히 1건 | **1:1** |

**정확히 말하면** 끝마다 최대와 최소를 함께 정해요. 최소가 0이면 없어도 되는 **선택 관계**, 1이면 반드시 있어야 하는 **필수 관계**예요. 방금 문을 연 공원 대여소(S4)에는 대여가 0건이에요. 이걸 놓치면 통계에서 S4가 통째로 사라져요(없는 짝까지 남기는 조인은 [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]).

> [!quote]- 같은 ERD를 글자로 적은 것(Mermaid)과 표마다의 열
> ```mermaid
> erDiagram
>   STATION ||--o{ RENTAL : "대여가 출발"
>   RENTAL ||--o{ PAYMENT_ATTEMPT : "결제를 시도"
>   STATION {
>     varchar tenant_id PK
>     varchar station_id PK
>     varchar name_ko
>   }
>   RENTAL {
>     varchar tenant_id PK, FK
>     varchar rental_id PK
>     varchar station_id FK
>     varchar rider_id
>     timestamp started_utc
>     varchar ride_state
>     int fee_krw
>   }
>   PAYMENT_ATTEMPT {
>     varchar tenant_id PK, FK
>     varchar attempt_id PK
>     varchar rental_id FK
>     varchar pay_state
>     int amount_krw
>   }
> ```
>
> `||`는 꼭 하나, `o{`는 없거나 여럿, `|{`는 하나 이상, `o|`는 없거나 하나예요. 안쪽 기호가 최소, 바깥쪽 기호가 최대예요.

### 1.3 여럿인 쪽에 적고, 양쪽이 여럿이면 표를 하나 더 만들어요

![[DB-01_관계를_심는_자리.svg]]

- **1:N은 여럿인 쪽에** 상대의 번호를 적어요. 거꾸로 대여소에 대여 목록을 적으면 칸 하나에 값이 몇 개가 될지 몰라요.
- **N:M은 연결 테이블**을 만들어요. 어느 쪽에도 적을 수 없으니 "누가 어디를 즐겨찾기했다"는 사실 자체를 한 줄로 적어요.
- **1:1은 대개 합쳐요.** 없는 경우가 많거나, 값이 커서 평소 조회에 방해되거나, 볼 수 있는 사람이 다를 때만 나눠요. 나눌 때는 한쪽의 기본키를 다른 쪽의 기본키로 그대로 써서 두 줄이 생기지 못하게 해요.

**SQL: 즐겨찾기를 적는 연결 테이블**

```sql
-- (발췌) 01-01
CREATE TABLE favorite_station (
    tenant_id  VARCHAR(8)  NOT NULL,
    rider_id   VARCHAR(24) NOT NULL,
    station_id VARCHAR(8)  NOT NULL,
    added_utc  TIMESTAMP(0) NOT NULL,
    PRIMARY KEY (tenant_id, rider_id, station_id),
    FOREIGN KEY (tenant_id, rider_id)
        REFERENCES rider (tenant_id, rider_id),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id)
);
```

기본키가 셋을 합친 값이라 같은 사람이 같은 곳을 두 번 즐겨찾기할 수 없어요.

> [!quote]- 전체 SQL: 이용자 표, 연결 테이블, 데이터 여섯 줄
> ```sql
> -- [01-01] 공통
> CREATE TABLE rider (
>     tenant_id VARCHAR(8)  NOT NULL,
>     rider_id  VARCHAR(24) NOT NULL,
>     nickname  VARCHAR(40) NOT NULL,
>     PRIMARY KEY (tenant_id, rider_id)
> );
>
> CREATE TABLE favorite_station (
>     tenant_id  VARCHAR(8)  NOT NULL,
>     rider_id   VARCHAR(24) NOT NULL,
>     station_id VARCHAR(8)  NOT NULL,
>     added_utc  TIMESTAMP(0) NOT NULL,
>     PRIMARY KEY (tenant_id, rider_id, station_id),
>     FOREIGN KEY (tenant_id, rider_id)   REFERENCES rider (tenant_id, rider_id),
>     FOREIGN KEY (tenant_id, station_id) REFERENCES station (tenant_id, station_id)
> );
>
> INSERT INTO rider (tenant_id, rider_id, nickname) VALUES
>     ('A', 'U1', '바람'), ('A', 'U2', '구름'), ('B', 'U1', '노을');
>
> INSERT INTO favorite_station (tenant_id, rider_id, station_id, added_utc) VALUES
>     ('A', 'U1', 'S1', '2026-05-01 00:00:00'),
>     ('A', 'U1', 'S4', '2026-05-02 00:00:00'),
>     ('A', 'U2', 'S1', '2026-05-03 00:00:00');
> ```

**SQL: U1이 S1을 한 번 더 즐겨찾기**

```sql
-- [01-02] 공통 (오류 예상)
INSERT INTO favorite_station (tenant_id, rider_id, station_id, added_utc)
VALUES ('A', 'U1', 'S1', '2026-05-09 00:00:00');
```

**실행 결과 01-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1062 (23000): Duplicate entry 'A-U1-S1' for key
               'favorite_station.PRIMARY'
PostgreSQL ERROR:  duplicate key value violates unique constraint
               "favorite_station_pkey"
           DETAIL:  Key (tenant_id, rider_id, station_id)=(A, U1, S1) already
               exists.
           (SQLSTATE 23505)
```

> [!note]- 더 깊이: 연결 테이블이 엔터티가 되는 순간
> 처음에는 번호 둘뿐이라 이름 붙이기가 어색해요. 그런데 `added_utc`처럼 **관계 자체의 사실**이 붙는 순간 하나의 엔터티가 돼요. 이용자와 자전거의 N:M 관계가 바로 "대여"예요. 언제 빌렸고 얼마인지가 붙으니까 대여라는 이름을 얻은 거죠.

### 1.4 키는 줄 하나를 딱 집어내는 값이에요

"R02 보여 줘"라고 했는데 두 줄이 나오면 곤란해요. **키**(key)는 줄 하나를 집어내는 열이나 열의 묶음이에요. 대여소를 번호만으로 구분하는 표를 만들어 직접 실패해 봐요.

**SQL: 번호만 기본키로 삼은 표**

```sql
-- [01-03] 공통
CREATE TABLE station_bad (
    station_id VARCHAR(8)  NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8)  NOT NULL,
    name_ko    VARCHAR(40) NOT NULL
);
INSERT INTO station_bad (station_id, tenant_id, name_ko)
VALUES ('S1', 'A', '가람역');
```

**SQL: B 지역의 S1 등록하기**

```sql
-- [01-04] 공통 (오류 예상)
INSERT INTO station_bad (station_id, tenant_id, name_ko)
VALUES ('S1', 'B', '강변');
```

**실행 결과 01-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1062 (23000): Duplicate entry 'S1' for key
               'station_bad.PRIMARY'
PostgreSQL ERROR:  duplicate key value violates unique constraint
               "station_bad_pkey"
           DETAIL:  Key (station_id)=(S1) already exists.
           (SQLSTATE 23505)
```

B 지역은 자기 번호 규칙대로 S1을 붙였을 뿐이에요. "번호는 지역에서 알아서 붙인다"고 했으니 대여소를 정하는 값은 **`(tenant_id, station_id)` 묶음**이에요. 실습 DB의 `station`은 그렇게 만들어서 S1이 둘 다 있어요.

**SQL: 두 지역의 S1 보기**

```sql
-- [01-05] 공통
SELECT tenant_id, station_id, name_ko
FROM station
WHERE station_id = 'S1'
ORDER BY tenant_id;
```

**실행 결과 01-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | station_id | name_ko |
|---|---|---|
| A | S1 | 가람역 |
| B | S1 | 강변 |

키의 이름은 역할로 나뉘어요. 대여소에 전국에서 하나뿐인 설치 허가 번호 `permit_no`가 있다고 해 봐요.

![[DB-01_키의_이름들.svg]]

| 이름 | 뜻 | 대여소의 예 |
|---|---|---|
| **후보키**(candidate key) | 줄을 하나로 정할 수 있고, 거기서 열을 하나라도 빼면 정할 수 없는 묶음 | `(tenant_id, station_id)`와 `permit_no` |
| **기본키**(primary key, PK) | 후보키 가운데 대표로 고른 것. NULL이 될 수 없어요 | `(tenant_id, station_id)` |
| **대체키**(alternate key) | 대표로 뽑히지 않은 나머지 후보키. `UNIQUE` 제약으로 지켜요 | `permit_no` |
| **복합키**(composite key) | 열이 둘 이상인 키 | `(tenant_id, station_id)` |
| **외래키**(foreign key, FK) | 다른 표의 키를 가리키는 열. 없는 줄을 가리키지 못하게 막아요 | 대여의 `(tenant_id, station_id)` |

**정확히 말하면** 후보키는 "거기서 열을 하나라도 빼면 줄이 안 정해지는" 묶음이에요. `(tenant_id, station_id, name_ko)`는 이름을 빼도 정해지니 후보키가 아니라 **슈퍼키**(super key)예요.

### 1.5 인조키를 써도 진짜 키는 따로 지켜요

업무에 원래 있던 값으로 만든 키를 **자연키**(natural key), 구분하려고 새로 만든 번호를 **인조키**(surrogate key)라고 해요. 자동으로 1씩 늘어나는 `id`가 인조키예요.

![[DB-01_인조키만_걸면.svg]]

인조키는 "번호가 다르다"만 보장하고 "대여소가 다르다"는 보장하지 않아요. **`id`를 정하고 안심하는 것이 가장 흔한 실수**예요.

| | 자연키 `(tenant_id, station_id)` | 인조키 `station_pk` (자동 증가) |
|---|---|---|
| 좋은 점 | 값만 봐도 뜻을 알아요. 표를 붙이지 않아도 지역을 알 수 있어요 | 짧아요. 업무 규칙이 바뀌어도 그대로예요. JPA에서 다루기 쉬워요 |
| 나쁜 점 | 여러 열을 매번 함께 적어야 해요. 값이 바뀌면 가리키던 곳도 다 바꿔야 해요 | 중복을 스스로 막지 못해요. 같은 대여소가 두 번 등록돼도 번호만 달라요 |
| 꼭 할 일 | 값이 안 바뀐다는 약속을 확인해요 | 진짜 후보키에 `UNIQUE`를 **따로** 걸어요 |

이 교재의 실습 표는 지역이 여럿일 때 생기는 문제를 보기 쉬운 자연키를 써요. 실무에서는 인조키를 기본키로 쓰고 `(tenant_id, station_id)`에 `UNIQUE`를 거는 방식도 흔해요. 어느 쪽이든 **지역까지 포함해야 하나로 정해진다**는 사실은 제약으로 남겨요.

### 1.6 비싼 질문을 먼저 하려고 세 번 그려요

| 단계 | 묻는 것 | 대여소와 대여의 예 | 함께 보는 사람 |
|---|---|---|---|
| **개념 모델** | 무엇이 있고 어떻게 이어지나 | "대여소에서 대여가 출발한다. 대여소 하나에 대여는 0건 이상" | 기획자, 현업 |
| **논리 모델** | 어떤 열과 키가 필요한가. 중복은 없나 | 대여(지역, 대여번호, 출발 대여소, 이용자, 시작시각, 상태, 요금), PK는 (지역, 대여번호) | 개발자 |
| **물리 모델** | 이 제품에 실제로 어떻게 만들까 | `VARCHAR(8)`, `TIMESTAMP(0)`, 인덱스, 파티션 | 개발자, DBA |

"대여 하나에 결제가 여러 번 될 수 있나요?"를 개념 단계에서 물으면 말 한마디로 끝나요. 물리 단계까지 와서 알게 되면 표를 다시 만들고 데이터를 옮겨야 해요. 작은 기능에서는 세 단계를 한 번에 그려도 돼요. 문서를 세 장 만드는 것이 목적은 아니에요.

### 1.7 틀려 보기: 그럴듯한 설계 세 가지

![[DB-01_하나_더_생기면.svg]]

| 그럴듯한 설계 | 처음에는 | 언제 깨지나 |
|---|---|---|
| **결제를 열로 늘리기** (`pay1_krw`, `pay2_krw`) | 두 번까지는 잘 돼요 | 세 번에 나눠 내는 날 열을 더하고, 합계를 구하는 모든 SQL에 `+ pay3_krw`를 넣어야 해요. 실패한 시도는 적을 자리도 없어요 |
| **한 칸에 모으기** (`payments = '600,400'`) | 저장이 쉬워요 | "400원짜리 결제를 찾아 줘", "합계를 구해 줘"를 데이터베이스가 못 해요. 잘못된 값도 막지 못해요 |
| **외래키에서 지역 빠뜨리기** (대여에 `station_id`만) | "어차피 대여에 지역이 있으니까" 괜찮아 보여요 | A 지역의 대여가 B 지역의 대여소를 가리키는 줄도 저장돼요. 이 구멍은 [[#3.8 틀려 보기 외래키에서 지역을 빠뜨리면\|3.8절]]에서 직접 뚫어 보고 막아요 |

확인하는 방법은 하나예요. **"이게 하나 더 생기면 무엇을 고쳐야 하지?"** 하고 물어요. 답이 "줄을 하나 추가하면 된다"면 괜찮은 설계이고, "열을 추가한다"나 "프로그램을 고친다"면 다시 봐요.

### 1.8 실무로 넓히기

- **ID를 밖에 보여 줄지 정해요.** 자동 증가 번호를 주소(`/rentals/1024`)에 그대로 쓰면 하루에 몇 건 빌리는지가 드러나고, 번호를 바꿔 가며 남의 대여를 찔러볼 수 있어요. 막는 방법은 두 겹이에요. 밖으로는 추측하기 어려운 번호를 쓰고, 무엇보다 **서버가 권한을 매번 확인해요**. 번호를 숨기는 것만으로는 막은 게 아니에요. [[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]에서 이어져요.
- **JPA와 복합키.** `(tenant_id, rental_id)`처럼 열이 둘인 키는 `@IdClass`나 `@EmbeddedId`로 표현해요. 코드가 길어지는 대신 지역을 빠뜨린 조회를 눈치채기 쉬워요. 매핑 방법은 ORM 교재에서 다뤄요.
- **지우지 않는 엔터티가 있어요.** 문을 닫은 대여소를 지우면 그곳에서 출발한 옛 대여가 가리킬 곳을 잃어요. 그래서 삭제 대신 `closed_utc` 같은 열로 "이제 안 쓴다"를 기록하는 경우가 많아요.
- **같은 값을 일부러 복사할 때도 있어요.** 대여 당시의 요금 단가처럼 **나중에 바뀌면 안 되는 과거의 사실**은 참조하지 않고 값을 복사해 둬요. 중복이 아니라 다른 사실이에요. "지금의 단가"와 "그때의 단가"는 다르니까요.

### 1.9 직접 해 보기

고장 신고 기능을 만들어요. 아래 문장을 읽고 ERD와 `CREATE TABLE`을 만들어 보세요.

> "이용자는 자전거의 고장을 신고할 수 있어요. 신고 한 번에 고장 부위를 여러 개(브레이크, 타이어, 단말기 등) 고를 수 있어요. 정비 기사가 신고를 맡아 처리하는데, 처음에는 맡은 사람이 없어요. 자전거 번호는 지역마다 따로 붙여요."

그리기 전에 답해 보세요.

- **신고 한 줄의 뜻.** 신고 표의 한 줄은 무엇인가요? 줄을 정하는 값은요?
- **신고와 고장 부위.** 둘은 어떤 관계인가요?
- **맡은 기사가 없을 때.** 아직 맡은 사람이 없다는 사실은 어떻게 표현하나요?

> [!success]- 해설: 표 셋과 NULL을 허용하는 기사 번호
> - **신고 한 줄의 뜻.** `damage_report`의 한 줄은 "이용자가 자전거 한 대를 신고한 일 한 번"이에요. 줄을 정하는 값은 `(tenant_id, report_id)`예요.
> - **신고와 고장 부위.** 신고 하나에 부위가 여럿이고 부위 종류 하나가 여러 신고에 나오니 **N:M**이에요. 연결 테이블 `damage_report_part`가 필요해요.
> - **맡은 기사가 없을 때.** 신고에서 기사로 가는 관계는 0명 또는 1명이라 `mechanic_id`가 **NULL을 허용**해요. NULL이면 외래키 검사를 하지 않으니 외래키와 함께 쓸 수 있어요.
>
> ```mermaid
> erDiagram
>   BIKE ||--o{ DAMAGE_REPORT : "신고 대상"
>   MECHANIC |o--o{ DAMAGE_REPORT : "맡아서 처리"
>   DAMAGE_REPORT ||--|{ DAMAGE_REPORT_PART : "포함"
>   PART_TYPE ||--o{ DAMAGE_REPORT_PART : "종류"
> ```

> [!quote]- 해설의 SQL: 부위 종류, 신고, 연결 테이블
> ```sql
> -- [01-06] 공통
> CREATE TABLE part_type (
>     part_code VARCHAR(16) NOT NULL PRIMARY KEY,
>     name_ko   VARCHAR(40) NOT NULL
> );
> CREATE TABLE damage_report (
>     tenant_id    VARCHAR(8)  NOT NULL,
>     report_id    VARCHAR(24) NOT NULL,
>     bike_id      VARCHAR(24) NOT NULL,
>     rider_id     VARCHAR(24) NOT NULL,
>     mechanic_id  VARCHAR(24),
>     reported_utc TIMESTAMP(0) NOT NULL,
>     PRIMARY KEY (tenant_id, report_id),
>     FOREIGN KEY (tenant_id, rider_id) REFERENCES rider (tenant_id, rider_id)
> );
> CREATE TABLE damage_report_part (
>     tenant_id VARCHAR(8)  NOT NULL,
>     report_id VARCHAR(24) NOT NULL,
>     part_code VARCHAR(16) NOT NULL,
>     PRIMARY KEY (tenant_id, report_id, part_code),
>     FOREIGN KEY (tenant_id, report_id) REFERENCES damage_report (tenant_id, report_id),
>     FOREIGN KEY (part_code) REFERENCES part_type (part_code)
> );
> INSERT INTO part_type (part_code, name_ko)
> VALUES ('BRAKE', '브레이크'), ('TIRE', '타이어');
> INSERT INTO damage_report (tenant_id, report_id, bike_id, rider_id, mechanic_id, reported_utc)
> VALUES ('A', 'D1', 'B17', 'U1', NULL, '2026-05-18 01:00:00');
> INSERT INTO damage_report_part (tenant_id, report_id, part_code)
> VALUES ('A', 'D1', 'BRAKE'), ('A', 'D1', 'TIRE');
> ```
>
> 자전거와 기사 표는 실습에 없어서 외래키를 뺐어요. 실제로는 `(tenant_id, bike_id)`와 `(tenant_id, mechanic_id)`에도 외래키를 걸어요.

**맞았는지 판정하는 법.** 신고 D1에 `BRAKE`를 한 번 더 넣으면 기본키 오류가 나야 하고, 없는 부위 `HANDLE`을 넣으면 외래키 오류가 나야 해요. 둘 다 들어간다면 키를 다시 봐요.

> [!note]- 더 깊이: "부위가 하나도 없는 신고"는 이 표로 막지 못해요
> 그림에는 하나 이상(`|{`)으로 그렸지만, 두 표에 나눠 저장하는 순간을 데이터베이스 제약만으로 묶기는 어려워요. 저장하는 프로그램이 함께 확인해야 해요.

더 풀어 보기: [[DB_연습문제#문제 05. 한 사람은 무엇으로 정해지나|문제 05]]

### 1.10 복습하고 넘어가기

**핵심 세 문장**

1. 관계는 양쪽에서 최소와 최대를 물어서 정하고, 1:N은 N쪽에 열로, N:M은 연결 테이블로 심어요.
2. 기본키는 업무에서 줄을 하나로 정하는 값이에요. 번호를 지역이 정한다면 지역까지가 키예요.
3. 인조키를 쓰더라도 진짜 후보키에는 `UNIQUE`를 걸어요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`id` 열이 있으니 중복은 없다" | 번호가 안 겹칠 뿐이에요. 같은 대여소가 두 번 등록될 수 있어요 |
| "외래키는 조인할 때 필요하다" | 조인은 외래키 없이도 돼요. 외래키는 없는 줄을 가리키는 값을 막아요 |
| "1:1은 무조건 합친다" | 없는 경우가 많거나, 크거나, 볼 권한이 다르면 나누는 편이 나아요 |

**면접 질문.** "자연키와 인조키 가운데 무엇을 고르나요?" 이어지는 질문: "인조키를 쓰는데 중복 데이터가 생겼어요. 왜 그럴까요?" 모범 답변은 [[DB_면접_문제집#면접 01. 자연키와 인조키 가운데 무엇을 고르나요?|면접 01]]에 있어요.

**근거.** 기본키, 유일 제약, 외래키의 정의는 [PostgreSQL 17 Constraints](https://www.postgresql.org/docs/17/ddl-constraints.html)와 [MySQL 8.4 FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html)를 따랐어요. 오류 메시지는 직접 실행한 결과예요. 모델을 세 단계로 나누는 방식과 표의 추천 기준은 널리 쓰는 관행이고 제품이 정한 규칙은 아니에요.

**다음 장으로.** `fee_krw`는 왜 정수일까요? `started_utc`는 왜 한국 시각이 아닐까요? [[#02장. 같은 값이 저장될 때 왜 달라질까?|02장]]에서 칸마다 어떤 종류의 값을 담을지 정해요.

---

## 02장. 같은 값이 저장될 때 왜 달라질까?

**초까지만 담는 칸에 59.6초를 넣으면 60초로 올려 저장해요. 그래서 5월 18일 밤에 빌린 자전거가 5월 19일 대여가 됐어요.**

![[DB-02_반올림이_날짜를_바꿔요.svg]]

- 칸의 종류는 담을 수 있는 값뿐 아니라 **비교하고 계산하는 방법**까지 정해요.
- 돈은 딱 떨어지는 종류로, 시각은 **어느 시계 기준인지 정한 뒤에** 저장해요.
- 거절보다 **조용한 변경**이 위험해요. 넣고 나서 다시 꺼내 비교해요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#01장. 업무 문장을 어떻게 테이블로 바꿀까?\|01장]]의 표와 열. 이진수를 몰라도 돼요 |
| 끝나면 할 수 있는 일 | 요금, 코드, 좌표, 시각의 자료형을 정하고 이유를 말해요. 경계값을 넣어 보고 저장된 값이 같은지 확인해요 |
| 새로 나오는 말 | 자료형, 고정소수점, 부동소수점, 문자 집합, 정렬 규칙(콜레이션), 시간대 |

### 2.1 자료형은 비교하는 방법까지 정해요

칸마다 어떤 종류의 값을 담을지 정하는 것이 **자료형**(data type)이에요. 담을 수 있는 범위, 비교하고 계산하는 규칙, 차지하는 크기를 한꺼번에 정해요. 사고는 **비교 규칙**에서 가장 자주 나요.

![[DB-02_글자로_비교하면.svg]]

**SQL: 9와 10을 숫자로, 글자로 비교하기**

```sql
-- [02-01] 공통
SELECT CASE WHEN 9 < 10     THEN '9가 작다' ELSE '10이 작다' END AS as_number,
       CASE WHEN '9' < '10' THEN '9가 작다' ELSE '10이 작다' END AS as_text;
```

**실행 결과 02-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| as_number | as_text |
|---|---|
| 9가 작다 | 10이 작다 |

대여소 번호를 글자로 두면 `S1, S10, S2` 순서로 정렬되는 이유도 이거예요. 크기도 가볍게 볼 일은 아니에요. 줄이 수억 개가 되면 칸 하나의 4바이트 차이도 커져요.

### 2.2 돈은 딱 떨어지는 자료형에 담아요

원화처럼 소수가 없으면 **정수**로 충분해요. 범위만 지키면 정확해요.

| 자료형 | 크기 | 가장 큰 값 | 쓰임 |
|---|---|---|---|
| `INTEGER` | 4바이트 | 2,147,483,647 (약 21억) | 요금 한 건, 수량 |
| `BIGINT` | 8바이트 | 9,223,372,036,854,775,807 | 자동 증가 번호, 누적 합계 |

범위를 넘기면 잘리지 않고 거절당해요.

**SQL: `INTEGER`의 가장 큰 값보다 1 큰 값 넣기**

```sql
-- [02-02] 공통 (오류 예상)
CREATE TABLE fee_int (fee_krw INTEGER);
INSERT INTO fee_int (fee_krw) VALUES (2147483647);
INSERT INTO fee_int (fee_krw) VALUES (2147483648);
```

**실행 결과 02-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      ERROR 1264 (22003): Out of range value for column 'fee_krw' at row 1
PostgreSQL ERROR:  integer out of range
           (SQLSTATE 22003)
```

> [!warning] 물려받은 MySQL이라면 엄격 모드부터 봐요
> MySQL이 거절한 것은 **엄격 모드**(strict SQL mode)가 켜져 있어서예요. MySQL 8.4의 기본값이지만, 오래된 서버에서는 꺼져 있기도 해요. 꺼져 있으면 경고만 남기고 2147483647로 바꿔 저장해요. 물려받은 서버라면 `SELECT @@sql_mode;`에 `STRICT_TRANS_TABLES`가 있는지 먼저 봐요.

소수가 있는 값에는 두 종류가 있고, 이름은 비슷하지만 성격이 정반대예요.

![[DB-02_십진수와_이진수.svg]]

- **고정소수점** `DECIMAL(10,2)`(PostgreSQL에서는 `NUMERIC`이라고도 해요): 전체 10자리 중 소수 2자리까지 **십진수 그대로** 저장해요.
- **부동소수점** `DOUBLE`(PostgreSQL은 `DOUBLE PRECISION`): 넓은 범위를 **이진수로 근사해서** 저장해요. 십진수 0.1은 이진수로 딱 떨어지지 않아요. 1/3을 0.333…으로 적는 것과 같아요.

**SQL: 0.1과 0.2를 두 방식으로 더하기**

```sql
-- [02-03] 공통
CREATE TABLE money_test (exact_v DECIMAL(10,2), approx_v DOUBLE PRECISION);
INSERT INTO money_test (exact_v, approx_v) VALUES (0.10, 0.10), (0.20, 0.20);
SELECT SUM(exact_v) AS exact_sum, SUM(approx_v) AS approx_sum,
       CASE WHEN SUM(exact_v)  = 0.30 THEN '같다' ELSE '다르다' END
         AS exact_is_030,
       CASE WHEN SUM(approx_v) = 0.30 THEN '같다' ELSE '다르다' END
         AS approx_is_030
FROM money_test;
```

**실행 결과 02-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| exact_sum | approx_sum | exact_is_030 | approx_is_030 |
|---:|---:|---|---|
| 0.30 | 0.30000000000000004 | 같다 | 다르다 |

화면에는 0.3으로 보일 때도 많아서 더 찾기 어려워요. 그래서 **돈은 정수(원 단위)나 `DECIMAL`로** 저장해요. 부동소수점은 온도나 배터리 잔량처럼 **애초에 측정 오차가 있는 값**에 써요. "같은가?"가 아니라 "얼마나 가까운가?"를 묻는 값이에요.

열 이름에 단위도 적어요. `fee_krw`라고 하면 1000이 원인지 센트인지 표만 보고 알 수 있어요.

> [!warning] 정수끼리 나누면 PostgreSQL은 몫만 남겨요
> | 식 | MySQL | PostgreSQL |
> |---|---|---|
> | `7 / 2` | 3.5000 | **3** |
> | `7 / 2.0` | 3.5000 | 3.5000000000000000 |
>
> MySQL에서 몫만 원하면 `7 DIV 2`예요. PostgreSQL에서 이용률이 0%만 나온다면 이것부터 의심해요.

> [!quote]- 나눗셈을 실행한 SQL과 결과
> ```sql
> -- [02-04] 공통
> SELECT 7 / 2 AS seven_over_two, 7 / 2.0 AS with_decimal;
> ```
>
> **실행 결과 02-04** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | seven_over_two | with_decimal |
> |---:|---:|
> | 3.5000 | 3.5000 |
>
> PostgreSQL 17.12
>
> | seven_over_two | with_decimal |
> |---:|---:|
> | 3 | 3.5000000000000000 |

### 2.3 글자는 저장하는 규칙과 비교하는 규칙이 따로 있어요

글자는 바이트로 저장돼요. 어떤 글자를 어떤 바이트로 바꿀지 정한 약속이 **문자 집합**(character set)이에요. 두 제품 모두 UTF-8을 써요.

![[DB-02_글자와_바이트.svg]]

**SQL: 글자 수와 바이트 수 세기**

```sql
-- [02-05] 공통
SELECT CHAR_LENGTH('자전거') AS chars_ko, OCTET_LENGTH('자전거') AS bytes_ko,
       CHAR_LENGTH('🚲') AS chars_emoji, OCTET_LENGTH('🚲') AS bytes_emoji;
```

**실행 결과 02-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| chars_ko | bytes_ko | chars_emoji | bytes_emoji |
|---:|---:|---:|---:|
| 3 | 9 | 1 | 4 |

**정확히 말하면** `VARCHAR(40)`의 40은 두 제품 모두 바이트가 아니라 **글자 수**예요. MySQL에서는 이름을 조심해요. `utf8mb4`는 4바이트까지 담고, 옛 이름 `utf8`이 가리키던 `utf8mb3`는 3바이트까지만 담아서 이모지를 저장하지 못해요. 새 표는 기본값인 `utf8mb4`를 그대로 써요.

#### 같은 글자인지는 정렬 규칙이 정해요

![[DB-02_같은_글자인지.svg]]

같은 글자인지, 무엇이 먼저인지 판단하는 규칙을 **정렬 규칙**(collation)이라고 해요. MySQL 8.4의 기본은 `utf8mb4_0900_ai_ci`인데, `ai`는 악센트 무시(accent-insensitive), `ci`는 대소문자 무시(case-insensitive)예요. PostgreSQL의 기본은 바이트가 다르면 다른 글자로 봐요.

> [!quote]- 비교한 SQL과 결과
> ```sql
> -- [02-06] 공통
> SELECT CASE WHEN 'Bike' = 'bike' THEN '같다' ELSE '다르다' END AS upper_lower,
>        CASE WHEN 'café' = 'cafe' THEN '같다' ELSE '다르다' END AS accent,
>        CASE WHEN 'bike' = 'bike ' THEN '같다' ELSE '다르다' END AS trailing_space;
> ```
>
> **실행 결과 02-06** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | upper_lower | accent | trailing_space |
> |---|---|---|
> | 같다 | 같다 | 다르다 |
>
> PostgreSQL 17.12
>
> | upper_lower | accent | trailing_space |
> |---|---|---|
> | 다르다 | 다르다 | 다르다 |

이 차이는 **유일 제약**에서 사고가 돼요.

**SQL: 대문자 쿠폰과 소문자 쿠폰 함께 넣기**

```sql
-- [02-07] 공통 (MySQL 오류 예상)
CREATE TABLE coupon (coupon_code VARCHAR(20) NOT NULL UNIQUE);
INSERT INTO coupon (coupon_code) VALUES ('SPRING');
INSERT INTO coupon (coupon_code) VALUES ('spring');
```

**실행 결과 02-07** · 두 엔진에서 직접 실행

MySQL 8.4.13

```text
ERROR 1062 (23000): Duplicate entry 'spring' for key 'coupon.coupon_code'
```

PostgreSQL 17.12

```text
INSERT 0 1
```

MySQL에서는 이미 있는 쿠폰이고, PostgreSQL에서는 새 쿠폰이에요. 어느 쪽이 옳은지는 **업무가 정하고, 정한 대로 DB에 적어요.**

| 원하는 것 | 예 | 적는 방법 |
|---|---|---|
| 대소문자를 구분 | 대소문자가 섞인 추천 코드 | MySQL에서 그 열만 `COLLATE utf8mb4_0900_as_cs` |
| 대소문자를 무시 | 이메일 | PostgreSQL에서 `LOWER(coupon_code)`에 유일 인덱스 |

> [!note]- 더 깊이: `CHAR`와 `VARCHAR`, 글자가 아닌 바이트, UUID
> - `CHAR(8)`은 길이가 모자라면 뒤를 빈칸으로 채우는 고정 길이예요. 채운 빈칸을 비교하거나 꺼낼 때 무시하는 규칙까지 따라와서 헷갈리기 쉬워요. 항상 길이가 같은 코드가 아니라면 `VARCHAR`를 써요. PostgreSQL에서는 길이 제한이 없는 `TEXT`도 성능 차이 없이 많이 써요.
> - **글자가 아닌 바이트**, 예를 들어 암호화한 값이나 해시는 MySQL의 `BINARY`, `VARBINARY`, PostgreSQL의 `BYTEA`에 넣어요. 글자용 열에 넣으면 문자 집합 규칙이 적용돼서 값이 깨지거나 거절당해요.
> - **UUID**는 PostgreSQL에 전용 `uuid` 타입이 있고, MySQL에서는 `BINARY(16)`에 `UUID_TO_BIN()`으로 넣거나 `CHAR(36)`에 글자로 둬요.

### 2.4 0원과 "아직 모름"은 다른 사실이에요

**NULL**은 "값이 없음"이나 "아직 모름"을 나타내는 표시예요. 0도, 빈 문자열도 아니에요.

![[DB-02_공짜와_아직_모름.svg]]

R06은 타는 중이라 요금이 아직 정해지지 않았어요. NULL 자리에 0을 넣어 버리면 두 사실을 다시는 구분할 수 없어요. NULL의 계산 규칙은 [[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]에서 다뤄요.

> [!quote]- 0과 NULL을 구분한 SQL과 결과
> ```sql
> -- [02-08] 공통
> SELECT rental_id, ride_state, fee_krw,
>        CASE WHEN fee_krw IS NULL THEN '아직 모름'
>             WHEN fee_krw = 0     THEN '공짜로 확정'
>             ELSE '유료로 확정' END AS meaning
> FROM rental
> WHERE tenant_id = 'A' AND rental_id IN ('R04', 'R05', 'R06')
> ORDER BY rental_id;
> ```
>
> **실행 결과 02-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | ride_state | fee_krw | meaning |
> |---|---|---:|---|
> | R04 | CLOSED | 500 | 유료로 확정 |
> | R05 | CLOSED | 0 | 공짜로 확정 |
> | R06 | OPEN | NULL | 아직 모름 |

열을 만들 때는 두 가지를 정해요. **NULL을 허용할까**, 그리고 **값을 안 주면 무엇을 넣을까**(기본값, `DEFAULT`)예요. `priority`는 `NOT NULL DEFAULT 0`, `rider_id`는 `NOT NULL`로만 만들었어요.

![[DB-02_기본값이_쓰이는_때.svg]]

**NULL을 직접 적으면 기본값이 쓰이지 않아요.** Hibernate는 기본 설정에서 null인 필드도 INSERT 문에 NULL로 직접 적기 때문에, DB에 걸어 둔 기본값이 무시되는 일이 바로 여기서 생겨요.

> [!quote]- 기본값을 시험한 전체 SQL과 오류 원문
> ```sql
> -- [02-09] 공통 (오류 예상)
> CREATE TABLE ride_memo (
>     memo_id  INTEGER NOT NULL PRIMARY KEY,
>     rider_id VARCHAR(24) NOT NULL,
>     priority INTEGER NOT NULL DEFAULT 0,
>     note     VARCHAR(100)
> );
> INSERT INTO ride_memo (memo_id, rider_id) VALUES (1, 'U1');
> INSERT INTO ride_memo (memo_id, rider_id, priority) VALUES (2, 'U1', NULL);
> INSERT INTO ride_memo (memo_id) VALUES (3);
> SELECT memo_id, rider_id, priority, note FROM ride_memo ORDER BY memo_id;
> ```
>
> **실행 결과 02-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > INSERT INTO ride_memo (memo_id, rider_id, priority) VALUES (2, 'U1', NULL)
> MySQL      ERROR 1048 (23000): Column 'priority' cannot be null
> PostgreSQL ERROR:  null value in column "priority" of relation "ride_memo"
>                violates not-null constraint
>            DETAIL:  Failing row contains (2, U1, null, null).
>            (SQLSTATE 23502)
>
> > INSERT INTO ride_memo (memo_id) VALUES (3)
> MySQL      ERROR 1364 (HY000): Field 'rider_id' doesn't have a default value
> PostgreSQL ERROR:  null value in column "rider_id" of relation "ride_memo"
>                violates not-null constraint
>            DETAIL:  Failing row contains (3, null, 0, null).
>            (SQLSTATE 23502)
> ```
>
> | memo_id | rider_id | priority | note |
> |---:|---|---:|---|
> | 1 | U1 | 0 | NULL |

### 2.5 시각은 어느 시계로 적었는지가 먼저예요

#### 초 아래는 버리지 않고 반올림해요

**SQL: 59.4초와 59.6초를 초 칸과 밀리초 칸에 넣기**

```sql
-- [02-10] 공통
CREATE TABLE round_test (
    label VARCHAR(10), at_utc TIMESTAMP(0), at_utc_ms TIMESTAMP(3)
);
INSERT INTO round_test (label, at_utc, at_utc_ms) VALUES
    ('59.4초', '2026-05-18 14:59:59.4', '2026-05-18 14:59:59.4'),
    ('59.6초', '2026-05-18 14:59:59.6', '2026-05-18 14:59:59.6');
SELECT label, at_utc, at_utc_ms FROM round_test ORDER BY label;
```

**실행 결과 02-10** · MySQL 8.4.13에서 직접 실행

| label | at_utc | at_utc_ms |
|---|---|---|
| 59.4초 | 2026-05-18 14:59:59 | 2026-05-18 14:59:59.400 |
| 59.6초 | 2026-05-18 15:00:00 | 2026-05-18 14:59:59.600 |

`TIMESTAMP(0)`의 괄호 안 숫자는 초 아래 몇 자리까지 담을지예요. UTC 15시는 한국의 다음 날 0시라서 하루가 밀려요. PostgreSQL도 똑같이 반올림했고, 두 제품 모두 **오류도 경고도 없어요.**

자바의 `Instant.now()`는 마이크로초나 나노초까지 있어요. 칸을 `TIMESTAMP(6)`으로 맞추거나, 저장하기 전에 자바에서 `truncatedTo(ChronoUnit.SECONDS)`로 버리고 넣어요.

> [!quote]- PostgreSQL에서 실행한 결과
> **실행 결과 02-10** · PostgreSQL 17.12에서 직접 실행
>
> | label | at_utc | at_utc_ms |
> |---|---|---|
> | 59.4초 | 2026-05-18 14:59:59 | 2026-05-18 14:59:59.4 |
> | 59.6초 | 2026-05-18 15:00:00 | 2026-05-18 14:59:59.6 |

#### 벽시계 값과 순간은 달라요

![[DB-02_벽시계와_순간.svg]]

- **벽시계 값**은 벽에 걸린 시계의 숫자 그대로예요. 어느 나라 시계인지는 안 적혀 있어요.
- **순간**은 지구 전체에서 같은 한 시점이에요. 저장할 때 접속한 곳의 시간대로 UTC로 바꾸고, 꺼낼 때 다시 바꿔요.

| 담는 것 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 벽시계 값 | `DATETIME` | `TIMESTAMP` (= `timestamp without time zone`) |
| 순간 | `TIMESTAMP` | `TIMESTAMPTZ` (= `timestamp with time zone`) |

**이름에 속지 마세요.** `TIMESTAMP`라는 같은 이름이 두 제품에서 다른 것을 뜻해요.

> [!quote]- 세션의 시간대를 서울로 바꿔 읽은 SQL과 결과: MySQL
> ```sql
> -- [02-11] MySQL
> CREATE TABLE clock_test (wall_v DATETIME(0), instant_v TIMESTAMP(0));
> SET time_zone = '+00:00';
> INSERT INTO clock_test VALUES ('2026-05-18 00:00:00', '2026-05-18 00:00:00');
> SELECT 'UTC 세션' AS reader, wall_v, instant_v FROM clock_test;
> SET time_zone = '+09:00';
> SELECT '서울 세션' AS reader, wall_v, instant_v FROM clock_test;
> SET time_zone = '+00:00';
> ```
>
> **실행 결과 02-11** · MySQL 8.4.13에서 직접 실행
>
> | reader | wall_v | instant_v |
> |---|---|---|
> | UTC 세션 | 2026-05-18 00:00:00 | 2026-05-18 00:00:00 |
>
> | reader | wall_v | instant_v |
> |---|---|---|
> | 서울 세션 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00 |

> [!quote]- 세션의 시간대를 서울로 바꿔 읽은 SQL과 결과: PostgreSQL
> ```sql
> -- [02-12] PostgreSQL
> CREATE TABLE clock_test (wall_v TIMESTAMP(0), instant_v TIMESTAMPTZ(0));
> SET timezone = 'UTC';
> INSERT INTO clock_test VALUES ('2026-05-18 00:00:00', '2026-05-18 00:00:00');
> SELECT 'UTC 세션' AS reader, wall_v, instant_v FROM clock_test;
> SET timezone = 'Asia/Seoul';
> SELECT '서울 세션' AS reader, wall_v, instant_v FROM clock_test;
> SET timezone = 'UTC';
> ```
>
> **실행 결과 02-12** · PostgreSQL 17.12에서 직접 실행
>
> | reader | wall_v | instant_v |
> |---|---|---|
> | UTC 세션 | 2026-05-18 00:00:00 | 2026-05-18 00:00:00+00 |
>
> | reader | wall_v | instant_v |
> |---|---|---|
> | 서울 세션 | 2026-05-18 00:00:00 | 2026-05-18 09:00:00+09 |

**정확히 말하면** 두 가지가 더 있어요.

- PostgreSQL의 `TIMESTAMPTZ`는 이름과 달리 **시간대를 저장하지 않아요**. 넣을 때 적은 `+09`는 UTC로 바꾸는 데만 쓰고 버려요. "이용자가 어느 나라에 있었나"가 필요하면 열을 따로 둬요.
- MySQL의 `TIMESTAMP`는 2038년 1월 19일 03:14:07(UTC)까지만 담아요. 먼 미래의 계약 만료일 같은 값에는 `DATETIME`을 써요.

새 서비스를 만든다면 이렇게 권해요.

| 값 | MySQL | PostgreSQL | 이유 |
|---|---|---|---|
| 대여 시작 같은 **지나간 순간** | `DATETIME(6)`에 UTC로 통일하거나 `TIMESTAMP(6)` | `TIMESTAMPTZ` | 순간이 분명해야 순서와 간격을 계산해요 |
| 대여소 영업 시작 **매일 9시** | `TIME`과 지역 시간대 이름 | `TIME`과 지역 시간대 이름 | 순간이 아니라 현지의 규칙이에요 |
| 생일, 정산 기준일 | `DATE` | `DATE` | 시각이 없는 날짜예요. 시간대로 바꾸면 하루가 밀려요 |

> [!note] 이 교재의 실습 표
> 두 제품에서 같은 SQL을 쓰려고 `TIMESTAMP`를 쓰고 **모든 세션의 시간대를 UTC로 고정**했어요. PostgreSQL에서 이 열은 벽시계 타입이에요. 열이 스스로 UTC임을 아는 게 아니라 이름(`started_utc`)으로 약속한 거예요.

### 2.6 좌표는 쓰임에 맞게, 자주 찾는 값은 JSON 밖에

위도와 경도에는 선택지가 셋이에요.

| 자료형 | 맞는 곳 | 알아 둘 것 |
|---|---|---|
| `DECIMAL(9,6)` | 위치를 **보여 주기만** 할 때 | 소수 여섯째 자리는 위도로 약 11cm예요. 1도가 약 111km(지구 둘레 약 40,000km를 360으로 나눈 값)라서 그 백만분의 1이에요 |
| `DOUBLE PRECISION` | 계산이 많을 때 | 더 작고 빨라요. 좌표에는 어차피 GPS 오차가 있어서 실용적으로 문제가 없어요 |
| 공간 타입 (MySQL `POINT`, PostgreSQL PostGIS 확장) | "내 주변 500m"처럼 **거리로 찾을 때** | 전용 인덱스를 쓸 수 있어요([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]) |

위도(-90~90)와 경도를 바꿔 넣는 실수가 흔해서 범위를 검사하는 제약을 함께 걸어요. 서울의 경도 127을 위도 칸에 넣으면 바로 걸려요.

#### JSON은 보관이 목적일 때

모양이 그때그때 다른 값에는 JSON 타입을 써요. MySQL은 `JSON`, PostgreSQL은 `JSON`과 `JSONB`가 있어요.

![[DB-02_JSON을_담는_법.svg]]

정리해서 담는 쪽은 키의 순서도 보장하지 않아요. **보낸 원문을 증거로 남겨야 한다면**(전자서명 원문 등) 글자로도 따로 보관해요. PostgreSQL 문서는 특별한 이유가 없으면 `jsonb`를 권해요.

> [!quote]- JSON을 넣어 본 SQL과 결과
> ```sql
> -- [02-13] MySQL
> SELECT CAST('{"bell": true, "gear": 3, "bell": false}' AS JSON) AS saved;
> ```
>
> **실행 결과 02-13** · MySQL 8.4.13에서 직접 실행
>
> | saved |
> |---|
> | {"bell": false, "gear": 3} |
>
> ```sql
> -- [02-14] PostgreSQL
> SELECT '{"bell": true, "gear": 3, "bell": false}'::json  AS as_json,
>        '{"bell": true, "gear": 3, "bell": false}'::jsonb AS as_jsonb;
> ```
>
> **실행 결과 02-14** · PostgreSQL 17.12에서 직접 실행
>
> | as_json | as_jsonb |
> |---|---|
> | {"bell": true, "gear": 3, "bell": false} | {"bell": false, "gear": 3} |

JSON 안의 값에는 `NOT NULL`, 외래키, 자료형 검사를 걸기 어려워요. 그래서 **조회 조건, 조인, 합계에 쓰는 값은 열로** 빼고, 장치가 보내는 부가 정보처럼 보관이 주목적인 값만 JSON에 둬요.

### 2.7 틀려 보기: 글자 칸을 숫자로 찾으면

보관함 번호를 글자로 저장했는데 숫자로 찾는 상황이에요.

![[DB-02_숫자로_찾으면.svg]]

**SQL: 글자 칸에서 숫자 7 찾기**

```sql
-- [02-15] 공통 (PostgreSQL 오류 예상)
CREATE TABLE locker (locker_no VARCHAR(10) NOT NULL PRIMARY KEY);
INSERT INTO locker (locker_no) VALUES ('7'), ('07'), ('7번');
SELECT locker_no FROM locker WHERE locker_no = 7 ORDER BY locker_no;
```

**실행 결과 02-15** · 두 엔진에서 직접 실행

MySQL 8.4.13

| locker_no |
|---|
| 07 |
| 7 |
| 7번 |

```text
경고: Warning 1292: Truncated incorrect DOUBLE value: '7번'
```

PostgreSQL 17.12

```text
ERROR:  operator does not exist: character varying = integer
HINT:  No operator matches the given name and argument types. You might need to
    add explicit type casts.
(SQLSTATE 42883)
```

MySQL은 글자를 숫자로 바꿔서 비교하고, '7번'은 앞의 7만 읽고 뒤를 버려요. **`DELETE`였다면 셋을 지웠을 거예요.** 모든 줄의 글자를 숫자로 바꿔야 해서 인덱스도 못 써요(얼마나 느려지는지는 [[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]).

고치는 법은 타입을 맞추는 거예요. `WHERE locker_no = '7'`이라고 쓰고, 자바에서는 `setString`을 써요.

### 2.8 직접 해 보기

- **단말기 상태 표 만들기.** 자전거 단말기가 보내는 상태를 저장해요. 값은 자전거 번호, 측정 시각(밀리초까지), 배터리 잔량(0~100%, 소수 첫째 자리), 위도와 경도, 누적 주행 거리(미터), 단말기 버전마다 다른 진단 정보예요. 열마다 자료형과 이유를 적어 보세요.
- **경계값 넣어 보기.** 배터리 100.0과 100.1, 위도 91, 측정 시각 `2026-12-31 14:59:59.9996`을 넣어 보세요. 무엇이 거절되고 무엇이 조용히 바뀌나요?

> [!success]- 해설: 단말기 상태 표 만들기
> ```sql
> -- [02-16] 공통 (오류 예상)
> CREATE TABLE bike_signal (
>     tenant_id    VARCHAR(8)   NOT NULL,
>     bike_id      VARCHAR(24)  NOT NULL,
>     measured_utc TIMESTAMP(3) NOT NULL,
>     battery_pct  DECIMAL(4,1) NOT NULL CHECK (battery_pct BETWEEN 0 AND 100),
>     lat          DECIMAL(9,6) NOT NULL CHECK (lat BETWEEN -90 AND 90),
>     lng          DECIMAL(9,6) NOT NULL CHECK (lng BETWEEN -180 AND 180),
>     odometer_m   BIGINT       NOT NULL CHECK (odometer_m >= 0),
>     diagnostics  JSON,
>     PRIMARY KEY (tenant_id, bike_id, measured_utc)
> );
> INSERT INTO bike_signal VALUES ('A', 'B17', '2026-12-31 14:59:59.9996', 100.0, 37.566535, 126.977969, 1200, '{"fw": "1.2"}');
> INSERT INTO bike_signal VALUES ('A', 'B18', '2026-12-31 14:00:00.000', 100.1, 37.566535, 126.977969, 1200, NULL);
> INSERT INTO bike_signal VALUES ('A', 'B19', '2026-12-31 14:00:00.000', 50.0, 91.000000, 126.977969, 1200, NULL);
> SELECT bike_id, measured_utc, battery_pct, lat FROM bike_signal;
> ```
>
> 누적 거리는 `INTEGER`로도 21억 미터(약 214만 km)라 자전거 한 대에는 충분해요. 단위를 바꾸거나 전체 합계를 담을 수도 있어서 `BIGINT`로 뒀어요. 어느 쪽이든 이유가 있으면 돼요.

> [!success]- 해설: 경계값 넣어 보기, 가장 위험한 것은 시각이에요
> | 넣은 값 | 결과 | 까닭 |
> |---|---|---|
> | 배터리 100.1 | 거절 | `CHECK`가 막았어요. `DECIMAL(4,1)`은 999.9까지 담아서 자료형만으로는 못 막아요 |
> | 위도 91 | 거절 | `CHECK`가 막았어요 |
> | 14:59:59.9996 | **조용히 15:00:00.000** | 한국 시각으로는 2027년 1월 1일이에요. 연말 통계의 해가 바뀌었어요 |
>
> 단말기가 보내는 정밀도에 맞춰 `TIMESTAMP(6)`으로 두거나, 받는 쪽에서 버림을 정해야 해요.
>
> **실행 결과 02-16** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > INSERT INTO bike_signal VALUES ('A', 'B18', '2026-12-31 14:00:00.000', 100. …
> ERROR 3819 (HY000): Check constraint 'bike_signal_chk_1' is violated.
>
> > INSERT INTO bike_signal VALUES ('A', 'B19', '2026-12-31 14:00:00.000', 50.0 …
> ERROR 3819 (HY000): Check constraint 'bike_signal_chk_2' is violated.
> ```
>
> | bike_id | measured_utc | battery_pct | lat |
> |---|---|---:|---:|
> | B17 | 2026-12-31 15:00:00.000 | 100.0 | 37.566535 |
>
> PostgreSQL 17.12
>
> ```text
> > INSERT INTO bike_signal VALUES ('A', 'B18', '2026-12-31 14:00:00.000', 100. …
> ERROR:  new row for relation "bike_signal" violates check constraint
>     "bike_signal_battery_pct_check"
> DETAIL:  Failing row contains (A, B18, 2026-12-31 14:00:00, 100.1, 37.566535,
>     126.977969, 1200, null).
> (SQLSTATE 23514)
>
> > INSERT INTO bike_signal VALUES ('A', 'B19', '2026-12-31 14:00:00.000', 50.0 …
> ERROR:  new row for relation "bike_signal" violates check constraint
>     "bike_signal_lat_check"
> DETAIL:  Failing row contains (A, B19, 2026-12-31 14:00:00, 50.0, 91.000000,
>     126.977969, 1200, null).
> (SQLSTATE 23514)
> ```
>
> | bike_id | measured_utc | battery_pct | lat |
> |---|---|---:|---:|
> | B17 | 2026-12-31 15:00:00 | 100.0 | 37.566535 |

**맞았는지 판정하는 법.** 넣은 값을 다시 꺼내 처음 값과 비교해요. 거절되거나 그대로면 안전하고, 오류 없이 달라졌다면 그 칸이 위험해요.

더 풀어 보기: [[DB_연습문제#문제 04. 한국 시각의 하루|문제 04]]

### 2.9 복습하고 넘어가기

**핵심 세 문장**

1. 돈은 정수나 `DECIMAL`로, 측정값은 부동소수점으로 저장해요.
2. `TIMESTAMP`는 두 제품에서 뜻이 달라요. 저장한 값이 순간인지 벽시계 값인지 먼저 정하고 타입을 골라요.
3. 거절하는 DB보다 조용히 바꾸는 DB가 위험해요. 경계값을 넣고 다시 꺼내 확인해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`timestamp with time zone`은 시간대를 저장한다" | 순간만 저장해요. 넣을 때 적은 시간대는 버려져요 |
| "초 아래는 잘려 나간다" | 두 제품 모두 반올림해요. 날짜가 바뀔 수 있어요 |
| "`VARCHAR(40)`은 한글 13자까지다" | 40은 글자 수예요. 한글도 40자까지 들어가요 |

**면접 질문.** "서버는 한국, DB는 UTC예요. 대여 시각을 어떤 타입으로 저장하나요?" 이어지는 질문: "자정 직전의 대여가 다음 날로 집계됐어요. 가능한 원인 두 가지는요?" 모범 답변은 [[DB_면접_문제집#면접 02. 서버는 한국, DB는 UTC예요. 대여 시각을 어떤 타입으로 저장하나요?|면접 02]]에 있어요.

**근거.** 시각 타입의 변환 규칙과 2038년 한계는 [MySQL 8.4 The DATE, DATETIME, and TIMESTAMP Types](https://dev.mysql.com/doc/refman/8.4/en/datetime.html)와 [PostgreSQL 17 Date/Time Types](https://www.postgresql.org/docs/17/datatype-datetime.html), 반올림은 [MySQL 8.4 Fractional Seconds in Time Values](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html), 숫자 타입은 [PostgreSQL 17 Numeric Types](https://www.postgresql.org/docs/17/datatype-numeric.html), `jsonb` 권장은 [PostgreSQL 17 JSON Types](https://www.postgresql.org/docs/17/datatype-json.html)에서 확인했어요. 비교 결과와 오류는 모두 직접 실행했어요.

**다음 장으로.** 칸마다 담을 값은 정했어요. 하지만 "반납을 마쳤으면 요금이 있어야 한다"처럼 **여러 칸이나 여러 표에 걸친 약속**은 자료형이 못 지켜요. [[#03장. 잘못된 데이터를 처음부터 막을 수 있을까?|03장]]에서 그 약속을 DB에 적어요.

---

## 03장. 잘못된 데이터를 처음부터 막을 수 있을까?

**네, 같은 사실을 한 곳에만 적고 "이런 값은 안 돼"를 표에 걸어 두면 막을 수 있어요. 이름이 둘이 된 것은 표가 그런 실수를 할 수 있게 생겼기 때문이에요.**

![[DB-03_이름이_두_개가_됐어요.svg]]

- **한 사실은 한 곳에만** 적어요. 여러 곳에 적으면 언젠가 서로 달라져요.
- 표를 나눈 뒤에는 **다시 이어 봐서 줄이 그대로인지** 확인해요.
- 절대로 깨지면 안 되는 약속은 프로그램이 아니라 **표에 걸어요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#01장. 업무 문장을 어떻게 테이블로 바꿀까?\|01장]]의 키, [[#02장. 같은 값이 저장될 때 왜 달라질까?\|02장]]의 자료형과 NULL |
| 끝나면 할 수 있는 일 | 중복이 만드는 세 가지 문제를 찾고, 표를 나눈 다음 다시 합쳐도 원래대로인지 확인하고, 제약조건으로 규칙을 지켜요 |
| 새로 나오는 말 | 함수 종속, 정규형(1NF~3NF, BCNF), 무손실 분해, 반정규화, 제약조건 |

### 3.1 한 줄에 여러 사실을 섞으면 세 가지 이상이 생겨요

조인이 번거로워서 대여소 이름과 동 이름까지 대여표에 다 넣은 팀이 있어요. "가람역"이 두 번, "가람동"이 네 번 적혔어요.

![[DB-03_세_가지_이상.svg]]

뿌리는 하나예요. "R02를 U1이 빌렸다"와 "S1의 이름은 가람역이다"는 **서로 다른 종류의 사실**인데 같은 줄에 적었어요.

> [!quote]- 한 표에 다 넣은 `rental_flat`을 만든 SQL
> ```sql
> -- [03-01] 공통
> CREATE TABLE rental_flat (
>     tenant_id     VARCHAR(8)  NOT NULL,
>     rental_id     VARCHAR(24) NOT NULL,
>     rider_id      VARCHAR(24) NOT NULL,
>     station_id    VARCHAR(8)  NOT NULL,
>     station_name  VARCHAR(40) NOT NULL,
>     district_code VARCHAR(8)  NOT NULL,
>     district_name VARCHAR(40) NOT NULL,
>     PRIMARY KEY (tenant_id, rental_id)
> );
> INSERT INTO rental_flat VALUES
>     ('A', 'R02', 'U1', 'S1', '가람역', 'D1', '가람동'),
>     ('A', 'R03', 'U2', 'S1', '가람역', 'D1', '가람동'),
>     ('A', 'R04', 'U1', 'S2', '도서관', 'D1', '가람동'),
>     ('A', 'R05', 'U3', 'S2', '도서관', 'D1', '가람동');
> ```

**SQL: 대여 한 건만 보고 대여소 이름 고치기**

```sql
-- [03-02] 공통
UPDATE rental_flat SET station_name = '가람중앙역'
WHERE tenant_id = 'A' AND rental_id = 'R02';

SELECT station_id, station_name, COUNT(*) AS row_count
FROM rental_flat
WHERE tenant_id = 'A'
GROUP BY station_id, station_name
ORDER BY station_id, station_name;
```

**실행 결과 03-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행

```text
MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
PostgreSQL UPDATE 1
```

| station_id | station_name | row_count |
|---|---|---:|
| S1 | 가람역 | 1 |
| S1 | 가람중앙역 | 1 |
| S2 | 도서관 | 2 |

S1의 이름이 두 개예요. 어느 쪽이 맞는지 표만 봐서는 알 수 없어요.

### 3.2 무엇을 알면 무엇이 정해지는지부터 적어요

어디서 잘라야 할지는 "무엇을 알면 무엇이 하나로 정해지나"를 적으면 보여요. 이것을 **함수 종속**(functional dependency)이라고 해요.

![[DB-03_무엇이_무엇을_정하나.svg]]

**정확히 말하면** 화살표는 "왼쪽 값이 같으면 오른쪽 값도 반드시 같다"는 뜻이고, 지금 데이터가 아니라 **업무 규칙에서** 나와요. 지금 우연히 이용자마다 대여소가 하나뿐이라고 `이용자 → 대여소`라고 적으면 안 돼요. U1은 S1에서도 S2에서도 빌릴 수 있어요. 데이터는 종속이 **아니라는** 증거는 돼도, 종속이라는 증거는 못 돼요.

### 3.3 단계마다 질문 하나로 나눠요: 1NF에서 BCNF까지

표를 어디까지 나눌지 정한 단계가 **정규형**(normal form)이에요.

| 단계 | 질문 | 어긴 예 | 고치는 법 |
|---|---|---|---|
| **1NF** | 한 칸에 값이 하나인가? | `payments = '600,400'` | 결제를 한 줄에 하나씩 적는 표로 |
| **2NF** | 키가 여러 열일 때, 키의 **일부만으로** 정해지는 열이 있나? | 즐겨찾기 표 `(이용자, 대여소)`에 `대여소이름` | 대여소 표로 |
| **3NF** | 키가 아닌 열이 **다른 키 아닌 열을** 정하나? | 대여소 표의 `동코드 → 동이름` | 동 표로 |
| **BCNF** | 무언가를 정하는 왼쪽은 모두 키인가? | 정비 배정표의 `기사 → 정비종류` ([[#3.5 BCNF가 필요한 드문 경우 (심화)\|3.5절]]) | 정하는 것을 키로 하는 표로 |

외우기 좋은 요약이 있어요. 3NF까지 간 표에서는 키가 아닌 모든 열이 **키에 대해, 키 전체에 대해, 오직 키에 대해서만** 말해요.

대여표를 함수 종속의 화살표대로 자르면 대여, 대여소, 동 표 셋이 돼요.

**SQL: 조회 결과로 표 셋 만들기**

```sql
-- [03-03] 공통
CREATE TABLE district_n AS
SELECT DISTINCT tenant_id, district_code, district_name
FROM rental_flat;

CREATE TABLE station_n AS
SELECT DISTINCT tenant_id, station_id, station_name, district_code
FROM rental_flat
WHERE station_name <> '가람중앙역';

CREATE TABLE rental_n AS
SELECT tenant_id, rental_id, rider_id, station_id FROM rental_flat;

SELECT 'district_n' AS table_name, COUNT(*) AS row_count FROM district_n
UNION ALL SELECT 'station_n', COUNT(*) FROM station_n
UNION ALL SELECT 'rental_n',  COUNT(*) FROM rental_n;
```

**실행 결과 03-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| table_name | row_count |
|---|---:|
| district_n | 1 |
| station_n | 2 |
| rental_n | 4 |

`WHERE`로 한 줄을 거른 것은 S1의 이름이 둘이 됐기 때문이에요. **어느 이름이 맞는지 사람이 골라야** 했어요. 중복을 오래 둔 표를 나눌 때 가장 오래 걸리는 일이 이 선택이에요.

이제 이름을 바꾸면 한 줄만 바뀌고, 대여가 없는 대여소도 등록할 수 있어요.

### 3.4 다시 이었을 때 그대로여야 잘 나눈 거예요

![[DB-03_무손실과_손실.svg]]

다시 붙였을 때 원래의 줄이 하나도 빠지지 않고, 없던 줄도 생기지 않는 나누기를 **무손실 분해**(lossless decomposition)라고 해요. 지역만 남긴 쪽은 줄이 **늘었는데** 정보는 **잃었어요.** R02가 S1에서도 S2에서도 출발했다고 나와서 어느 줄이 진짜인지 알 수 없어요.

**정확히 말하면** 두 표에 **함께 남는 열이 적어도 한쪽 표의 키여야** 무손실이에요.

| 나눈 방법 | 함께 남은 열 | 한쪽의 키인가 |
|---|---|---|
| 대여와 대여소 | `(tenant_id, station_id)` | 네, `station_n`의 키 |
| "누가"와 "어디서" | `tenant_id` | 아니요, 어느 쪽의 키도 아니에요 |

> [!quote]- 다시 이어 본 SQL과 결과: 제대로 나눴을 때 네 줄
> ```sql
> -- [03-04] 공통
> SELECT r.rental_id, r.rider_id, s.station_id, s.station_name, d.district_name
> FROM rental_n AS r
> JOIN station_n  AS s ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
> JOIN district_n AS d ON d.tenant_id = s.tenant_id AND d.district_code = s.district_code
> ORDER BY r.rental_id;
> ```
>
> **실행 결과 03-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | rider_id | station_id | station_name | district_name |
> |---|---|---|---|---|
> | R02 | U1 | S1 | 가람역 | 가람동 |
> | R03 | U2 | S1 | 가람역 | 가람동 |
> | R04 | U1 | S2 | 도서관 | 가람동 |
> | R05 | U3 | S2 | 도서관 | 가람동 |

> [!quote]- 다시 이어 본 SQL과 결과: 지역만 남겼을 때 여덟 줄
> ```sql
> -- [03-05] 공통
> CREATE TABLE who_part AS SELECT tenant_id, rental_id, rider_id FROM rental_n;
> CREATE TABLE where_part AS SELECT DISTINCT tenant_id, station_id FROM rental_n;
>
> SELECT w.rental_id, w.rider_id, p.station_id
> FROM who_part AS w
> JOIN where_part AS p ON p.tenant_id = w.tenant_id
> ORDER BY w.rental_id, p.station_id;
> ```
>
> **실행 결과 03-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | rider_id | station_id |
> |---|---|---|
> | R02 | U1 | S1 |
> | R02 | U1 | S2 |
> | R03 | U2 | S1 |
> | R03 | U2 | S2 |
> | R04 | U1 | S1 |
> | R04 | U1 | S2 |
> | R05 | U3 | S1 |
> | R05 | U3 | S2 |

### 3.5 BCNF가 필요한 드문 경우 (심화)

3NF까지 했는데도 중복이 남는 경우가 있어요. 정비 배정표의 규칙은 두 가지예요.

- 대여소마다 정비 종류(타이어, 단말기)별로 담당 기사가 한 명이에요. `(대여소, 정비종류) → 기사`
- 기사는 한 가지 정비만 해요. `기사 → 정비종류`

![[DB-03_기사가_종류를_정해요.svg]]

김이 단말기로 옮기면 한 표에서는 두 줄을 고쳐야 해요. 3NF는 "키가 아닌 열끼리의 종속"만 금지하는데, `정비종류`는 후보키 `(대여소, 정비종류)`에 속한 열이라 걸리지 않아요. **BCNF는 "정하는 쪽은 무조건 키여야 한다"고** 해서 `기사 → 정비종류`를 잡아내요.

**대가도 있어요.** 나눈 뒤에는 "대여소마다 정비 종류별로 한 명"이라는 규칙을 **한 표의 제약으로 검사할 수 없어요.** S1에 타이어 기사 김과 박을 둘 다 배정해도 `배정` 표만 봐서는 몰라요. 그래서 실무에서는 3NF까지 하고, 이런 표를 만나면 어느 규칙을 DB가 지키게 할지 골라요.

### 3.6 일부러 중복을 둘 때는 네 가지에 답해요

지도 화면이 1초마다 대여소별 남은 자전거 수를 물어요. 매번 자전거 수만 대를 세는 대신 대여소 표에 `available_count` 열을 두면 빨라요. 이렇게 읽기를 위해 중복을 받아들이는 것이 **반정규화**(denormalization)예요. 정규화를 안 한 것과는 달라서, 아래에 답이 있어야 해요.

| 물을 것 | 남은 자전거 수의 답 |
|---|---|
| **원본은 어디인가?** 숫자가 다르면 무엇을 믿나 | 자전거 표가 원본, `available_count`는 사본 |
| **누가 언제 맞추나?** | 같은 트랜잭션에서 함께 고칠지, 몇 초 늦게 맞출지 정해요 |
| **틀린 것을 어떻게 알아채나?** | 하루에 한 번 원본과 비교하는 쿼리를 돌려요 |
| **얼마나 이득인가?** | 측정한 숫자가 있나요? 인덱스([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]])로 충분하지는 않나요? |

답이 없는 중복은 이름이 둘이 된 대여표로 돌아가요.

### 3.7 규칙을 DB에 적으면 모든 경로를 막아요

"이런 값은 안 돼"를 표에 적는 것이 **제약조건**(constraint)이에요. 실습 DB의 `rental`에는 이렇게 걸려 있어요.

```sql
-- (발췌) _실습/sql/base_a.sql
CREATE TABLE rental (
    tenant_id   VARCHAR(8) NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    station_id  VARCHAR(8) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL,
    ride_state  VARCHAR(10) NOT NULL,
    fee_krw     INTEGER,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id),
    CHECK (
        (ride_state = 'OPEN' AND fee_krw IS NULL)
        OR
        (ride_state = 'CLOSED' AND fee_krw IS NOT NULL AND fee_krw >= 0)
    )
);
```

| 제약 | 지키는 약속 | 이 표에서 |
|---|---|---|
| `NOT NULL` | 반드시 값이 있다 | 요금만 비워 둘 수 있어요 |
| `PRIMARY KEY` | 이 값으로 줄이 하나로 정해진다 | 지역과 대여 번호 |
| `UNIQUE` | 대체키도 겹치지 않는다 | 여기에는 없어요. 실습 B의 승인 표에서 써요 |
| `FOREIGN KEY` | 가리키는 줄이 정말 있다 | 있는 대여소에서만 출발해요 |
| `CHECK` | 한 줄 안의 값들이 말이 된다 | 타는 중이면 요금이 없고, 반납했으면 0원 이상의 요금이 있어요 |

이제 깨뜨려 봐요.

![[DB-03_제약이_막은_것.svg]]

부모가 없는 줄을 **고아 행**(orphan row)이라고 불러요. 없는 대여 R99의 결제가 그런 줄이에요.

> [!quote]- 깨뜨려 본 SQL과 오류 원문: 있는 번호를 또 넣기, 없는 대여의 결제
> `BEGIN`(여기서부터 시험)과 `ROLLBACK`(없던 일로)으로 감싸서 데이터를 원래대로 돌려요. 두 단어의 정확한 뜻은 [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]과 [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?|20장]]에서 배워요.
>
> ```sql
> -- [03-06] 공통 (오류 예상)
> BEGIN;
> INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
> VALUES ('A', 'R02', 'S2', 'U9', '2026-05-18 01:00:00', 'CLOSED', 100);
> ROLLBACK;
> ```
>
> **실행 결과 03-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1062 (23000): Duplicate entry 'A-R02' for key 'rental.PRIMARY'
> PostgreSQL ERROR:  duplicate key value violates unique constraint "rental_pkey"
>            DETAIL:  Key (tenant_id, rental_id)=(A, R02) already exists.
>            (SQLSTATE 23505)
> ```
>
> ```sql
> -- [03-07] 공통 (오류 예상)
> BEGIN;
> INSERT INTO payment_attempt (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
> VALUES ('A', 'P90', 'R99', 'CAPTURED', 100);
> ROLLBACK;
> ```
>
> **실행 결과 03-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1452 (23000): Cannot add or update a child row: a foreign key
>                constraint fails (`dblab`.`payment_attempt`, CONSTRAINT
>                `payment_attempt_ibfk_1` FOREIGN KEY (`tenant_id`, `rental_id`)
>                REFERENCES `rental` (`tenant_id`, `rental_id`))
> PostgreSQL ERROR:  insert or update on table "payment_attempt" violates foreign
>                key constraint "payment_attempt_tenant_id_rental_id_fkey"
>            DETAIL:  Key (tenant_id, rental_id)=(A, R99) is not present in table
>                "rental".
>            (SQLSTATE 23503)
> ```

> [!quote]- 깨뜨려 본 SQL과 오류 원문: 요금 없는 반납, 음수 요금
> ```sql
> -- [03-08] 공통 (오류 예상)
> BEGIN;
> INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
> VALUES ('A', 'R91', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', NULL);
> ROLLBACK;
> BEGIN;
> INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
> VALUES ('A', 'R92', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', -100);
> ROLLBACK;
> ```
>
> **실행 결과 03-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc …
> MySQL      ERROR 3819 (HY000): Check constraint 'rental_chk_1' is violated.
> PostgreSQL ERROR:  new row for relation "rental" violates check constraint
>                "rental_check"
>            DETAIL:  Failing row contains (A, R91, S1, U1, 2026-05-18 01:00:00,
>                CLOSED, null).
>            (SQLSTATE 23514)
>
> > INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc …
> MySQL      ERROR 3819 (HY000): Check constraint 'rental_chk_1' is violated.
> PostgreSQL ERROR:  new row for relation "rental" violates check constraint
>                "rental_check"
>            DETAIL:  Failing row contains (A, R92, S1, U1, 2026-05-18 01:00:00,
>                CLOSED, -100).
>            (SQLSTATE 23514)
> ```

#### 오류가 난 다음이 두 제품에서 달라요

![[DB-03_오류_뒤가_달라요.svg]]

MySQL은 실패한 문장만 취소하고 트랜잭션은 계속돼요. PostgreSQL은 트랜잭션 전체를 "실패한 상태"로 만들고 `ROLLBACK`할 때까지 모든 문장을 거절해요. 자바에서 유일 제약 위반을 잡아 "이미 있으면 조회하자"로 이어 가는 코드가 **PostgreSQL에서만 터지는** 이유예요. 해결하는 방법은 [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]에 있어요.

> [!quote]- 오류 뒤에 이어서 조회한 SQL과 결과
> ```sql
> -- [03-09] 공통 (PostgreSQL 오류 예상) (MySQL 오류 예상)
> BEGIN;
> INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
> VALUES ('A', 'R92', 'S1', 'U1', '2026-05-18 01:00:00', 'CLOSED', -100);
> SELECT COUNT(*) AS rental_count FROM rental;
> ROLLBACK;
> SELECT COUNT(*) AS rental_count_after FROM rental;
> ```
>
> **실행 결과 03-09** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> ERROR 3819 (HY000): Check constraint 'rental_chk_1' is violated.
> ```
>
> | rental_count |
> |---:|
> | 8 |
>
> | rental_count_after |
> |---:|
> | 8 |
>
> PostgreSQL 17.12
>
> ```text
> > INSERT INTO rental (tenant_id, rental_id, station_id, rider_id, started_utc …
> ERROR:  new row for relation "rental" violates check constraint "rental_check"
> DETAIL:  Failing row contains (A, R92, S1, U1, 2026-05-18 01:00:00, CLOSED,
>     -100).
> (SQLSTATE 23514)
>
> > SELECT COUNT(*) AS rental_count FROM rental
> ERROR:  current transaction is aborted, commands ignored until end of
>     transaction block
> (SQLSTATE 25P02)
> ```
>
> | rental_count_after |
> |---:|
> | 8 |

### 3.8 틀려 보기: 외래키에서 지역을 빠뜨리면

![[DB-03_지역을_빠뜨린_외래키.svg]]

어떤 팀이 대여소에 전국 공통 번호(인조키)를 붙이고, 대여가 그 번호만 가리키게 했어요.

**SQL: 번호만 가리키는 외래키와, 통과한 잘못된 줄**

```sql
-- [03-11] 공통
CREATE TABLE station_s (
    station_pk INTEGER NOT NULL PRIMARY KEY,
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    UNIQUE (tenant_id, station_id)
);
CREATE TABLE rental_s (
    tenant_id  VARCHAR(8)  NOT NULL,
    rental_id  VARCHAR(24) NOT NULL,
    station_pk INTEGER     NOT NULL,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (station_pk) REFERENCES station_s (station_pk)
);
INSERT INTO station_s VALUES (1, 'A', 'S1'), (2, 'B', 'S1');
INSERT INTO rental_s VALUES ('A', 'R02', 2);

SELECT r.tenant_id AS rental_tenant, r.rental_id,
       s.tenant_id AS station_tenant, s.station_id
FROM rental_s AS r JOIN station_s AS s ON s.station_pk = r.station_pk;
```

**실행 결과 03-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_tenant | rental_id | station_tenant | station_id |
|---|---|---|---|
| A | R02 | B | S1 |

외래키가 확인한 것은 "2번 대여소가 있는가"뿐이고, **"같은 지역인가"는 아무도 묻지 않았어요.** 대여소 쪽에 `(tenant_id, station_pk)`를 유일하게 하고, 외래키를 지역까지 함께 걸어요.

**SQL: 지역까지 함께 가리키게 고치기**

```sql
-- [03-12] 공통 (오류 예상)
DELETE FROM rental_s;
ALTER TABLE station_s
    ADD CONSTRAINT uq_station_tenant UNIQUE (tenant_id, station_pk);
ALTER TABLE rental_s
    ADD CONSTRAINT fk_rental_station_tenant
    FOREIGN KEY (tenant_id, station_pk)
    REFERENCES station_s (tenant_id, station_pk);
INSERT INTO rental_s VALUES ('A', 'R02', 1);
INSERT INTO rental_s VALUES ('A', 'R03', 2);
```

같은 지역인 A의 대여소(번호 1)는 들어가고, B의 대여소(번호 2)는 두 제품 모두 외래키 오류로 막혔어요.

> [!quote]- 고친 뒤의 오류 원문
>
> **실행 결과 03-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > DELETE FROM rental_s
> MySQL      Query OK, 1 row affected
> PostgreSQL DELETE 1
>
> > INSERT INTO rental_s VALUES ('A', 'R03', 2)
> MySQL      ERROR 1452 (23000): Cannot add or update a child row: a foreign key
>                constraint fails (`dblab`.`rental_s`, CONSTRAINT
>                `fk_rental_station_tenant` FOREIGN KEY (`tenant_id`,
>                `station_pk`) REFERENCES `station_s` (`tenant_id`, `station_pk`))
> PostgreSQL ERROR:  insert or update on table "rental_s" violates foreign key
>                constraint "fk_rental_station_tenant"
>            DETAIL:  Key (tenant_id, station_pk)=(A, 2) is not present in table
>                "station_s".
>            (SQLSTATE 23503)
> ```

> [!note]- 더 깊이: `station_id`만 가리키는 외래키는 아예 만들어지지 않아요
> `station_id`만으로는 대여소가 하나로 정해지지 않아서 "어느 줄을 가리키는지" 말할 수 없어요.
>
> ```sql
> -- [03-10] 공통 (오류 예상)
> CREATE TABLE rental_loose (
>     tenant_id  VARCHAR(8)  NOT NULL,
>     rental_id  VARCHAR(24) NOT NULL,
>     station_id VARCHAR(8)  NOT NULL,
>     PRIMARY KEY (tenant_id, rental_id),
>     FOREIGN KEY (station_id) REFERENCES station (station_id)
> );
> ```
>
> **실행 결과 03-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 6125 (HY000): Failed to add the foreign key constraint.
>                Missing unique key for constraint 'rental_loose_ibfk_1' in the
>                referenced table 'station'
> PostgreSQL ERROR:  there is no unique constraint matching given keys for
>                referenced table "station"
>            (SQLSTATE 42830)
> ```
>
> MySQL 8.4에서는 `restrict_fk_on_non_standard_key` 설정이 기본으로 켜져 있어서 막아 줘요. 이 설정이 없던 옛 버전의 MySQL은 가리키는 열이 유일하지 않아도 만들어 줬으니, 오래된 스키마를 옮길 때 이 오류를 만날 수 있어요.

### 3.9 실무로 넓히기: 어디에서 검증할까

"서버에서 이미 검사하는데 DB에도 제약이 필요한가요?" 두 곳은 잡는 것이 달라요. **절대로 깨지면 안 되는 사실은 DB에, 친절함과 정책은 애플리케이션에** 둬요.

| | 애플리케이션 검사 | DB 제약 |
|---|---|---|
| 잘하는 것 | 친절한 안내("요금은 0원 이상이어야 해요"), 외부 시스템 확인, 자주 바뀌는 정책 | 동시에 들어온 요청 사이의 중복, 배치와 수동 SQL까지 포함한 모든 경로 |
| 못하는 것 | 확인하고 저장하는 사이에 다른 요청이 끼어드는 경우 | 여러 표를 오가는 복잡한 규칙, 상황에 맞는 안내 문구 |
| 어겼을 때 | 400과 설명 | 오류. 서버가 잡아서 알맞은 응답으로 바꿔야 해요 |

#### 제약에도 함정이 있어요

![[DB-03_CHECK의_세_답.svg]]

- **`CHECK`는 거짓일 때만 막아요.** 계산 결과가 NULL("모름")이면 통과해요. 그래서 실습 표의 `CHECK`에는 `fee_krw IS NOT NULL`이 함께 적혀 있어요.
- **`UNIQUE`는 NULL 여러 개를 허용해요.** 두 제품의 기본 동작이에요. PostgreSQL 15부터는 `NULLS NOT DISTINCT`를 붙여 하나만 허용할 수 있어요.
- **부모를 지울 때의 행동을 정해요.** 아무것도 안 적으면 자식이 있는 부모는 지워지지 않아요. `ON DELETE CASCADE`는 자식까지 지워서, 대여소를 지웠더니 대여와 결제가 줄줄이 사라질 수 있어요. 기록을 남겨야 하는 표에는 쓰지 않아요.
- **외래키는 쓸 때마다 부모 줄이 있는지 확인하고, 트랜잭션이 끝날 때까지 부모 줄에 공유 잠금을 걸어요.** 쓰기가 아주 많은 표에서는 일부러 걸지 않는 팀도 있어요. 그렇다면 고아 행을 찾는 점검 쿼리를 정기적으로 돌려요. 비용은 측정하고 정해요.
- **외래키 열의 인덱스는 MySQL만 자동으로 만들어요.** PostgreSQL에서 부모를 지울 때 유난히 느리다면 자식 표의 외래키 열에 인덱스가 있는지 봐요.

### 3.10 직접 해 보기

**이용권 판매표 나누기.** 함수 종속을 적고 3NF까지 나눠 보세요.

| 판매번호 | 이용자 | 이용자전화 | 이용권코드 | 이용권이름 | 정가 | 실제결제액 | 판매일 |
|---|---|---|---|---|---:|---:|---|
| T1 | U1 | 010-1 | DAY | 1일권 | 1,000 | 1,000 | 5/18 |
| T2 | U1 | 010-1 | MON | 30일권 | 5,000 | 4,000 | 5/19 |

`정가`와 `실제결제액`이 둘 다 있는 이유도 생각해 보세요. 하나로 합쳐도 될까요?

**규칙을 지킬 곳 고르기.** 아래 규칙마다 어떤 제약으로 지킬 수 있는지, 지킬 수 없다면 어디서 지켜야 하는지 답해 보세요.

- 반납 시각은 시작 시각보다 늦다.
- 결제 성공액의 합은 청구액을 넘지 않는다.
- 이용자 전화번호는 지역 안에서 겹치지 않는다.

> [!success]- 해설: 이용권 판매표는 판매, 이용자, 이용권 셋으로 나뉘어요
> ```text
> 판매번호   → 이용자, 이용권코드, 실제결제액, 판매일
> 이용자     → 이용자전화
> 이용권코드 → 이용권이름, 정가
> ```
>
> 표는 `판매(판매번호, 이용자, 이용권코드, 실제결제액, 판매일)`, `이용자(이용자, 이용자전화)`, `이용권(이용권코드, 이용권이름, 정가)`예요.
>
> **`실제결제액`은 남겨야 해요.** 할인된 T2처럼 정가와 다를 수 있고, 나중에 정가가 6,000원으로 올라도 **그날 받은 돈**은 바뀌면 안 돼요. 이용권이 아니라 판매에서 정해지는 별개의 사실이에요. "판매 당시의 정가"도 필요하다면 그것도 판매표에 복사해요. 중복이 아니라 과거의 사실이에요.
>
> **맞았는지 판정하는 법.** 다시 이었을 때 원래 두 줄이 나오면 돼요. 이으려고 쓴 이용자와 이용권코드가 각각 이용자표와 이용권표의 키이니 무손실이에요.

> [!success]- 해설: 규칙을 지킬 곳 고르기
> | 규칙 | 지키는 곳 | 까닭 |
> |---|---|---|
> | 반납이 시작보다 늦다 | `CHECK (returned_utc > started_utc)` | 한 줄 안의 비교예요. 반납 전에는 `returned_utc`가 NULL이라 통과해요 |
> | 결제액의 합이 청구액을 안 넘는다 | 트랜잭션 | 여러 줄의 합이라 `CHECK`로는 못 해요. 두 제품 모두 `CHECK`에 서브쿼리를 쓸 수 없어요. 대여 줄을 잠그고 합을 확인한 뒤 결제를 넣어요([[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]]) |
> | 전화번호가 지역 안에서 안 겹친다 | `UNIQUE (tenant_id, phone)` | 지역을 빼면 다른 지역의 이용자까지 막아요 |

### 3.11 복습하고 넘어가기

**핵심 세 문장**

1. 갱신·삽입·삭제 이상은 한 줄에 여러 종류의 사실을 섞어 적어서 생겨요.
2. 나눈 뒤에는 공통으로 남긴 열이 한쪽의 키인지 보고, 다시 이어서 줄 수가 같은지 확인해요.
3. 깨지면 안 되는 사실은 DB 제약으로 적고, 제약의 범위에 지역 같은 경계를 빠뜨리지 않아요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "정규화하면 무조건 느리다" | 조인이 늘 수 있지만 줄이 얇아져 빨라지는 조회도 있어요. 측정하고 말해요 |
| "외래키가 있으니 지역도 안전하다" | 외래키는 적힌 열만 확인해요. 지역을 안 적었으면 안 봐요 |
| "`CHECK (fee >= 0)`이면 NULL도 막힌다" | NULL은 거짓이 아니라 '모름'이라 통과해요 |

**면접 질문.** "정규화를 하는 이유와, 하지 않는 경우를 설명해 주세요." 이어지는 질문: "반정규화한 값이 원본과 달라졌어요. 어떻게 알아채고 고치나요?" 모범 답변은 [[DB_면접_문제집#면접 03. 정규화를 하는 이유와, 하지 않는 경우를 설명해 주세요.|면접 03]]에 있어요.

**근거.** 제약의 동작은 [PostgreSQL 17 Constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [MySQL 8.4 CHECK Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html), [MySQL 8.4 FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html)에서 확인했어요. 정규형은 관계형 이론의 표준 정의를 쉬운 말로 옮긴 거예요. 오류 문구와 오류 뒤의 상태는 직접 실행했어요.

**다음 부로.** 표를 설계하고 지키는 법까지 왔어요. 이제 그 표에서 원하는 줄을 정확하게 꺼낼 차례예요. 2부의 [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?|04장]]으로 가요.
