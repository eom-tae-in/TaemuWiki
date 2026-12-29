---
title: 6부. 트랜잭션과 동시성
tags: [database]
part: 6
checked: 2026-12-23
---

# 6부. 트랜잭션과 동시성

지금까지는 한 사람이 데이터베이스를 썼어요. 실제로는 수백 명이 같은 줄을 동시에 읽고 바꿔요. 혼자 쓸 때는 멀쩡하던 코드가 둘이 겹치는 순간 자전거 한 대를 두 사람에게 빌려줘요. 게다가 이런 오류는 **가끔만** 나타나서 테스트로 잡기 어려워요. 6부에서는 겹치는 순간을 일부러 만들어, 무슨 일이 일어나는지 눈으로 보고 막는 법을 배워요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20장]] | 여러 SQL을 하나의 업무로 묶으려면? | 도중에 실패한 대여 승인을 원래 상태로 되돌려요 |
| [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]] | 같은 행을 두 번 읽었는데 왜 다르게 보일까? | 격리 수준마다 무엇이 보이고 안 보이는지 두 제품에서 재현해요 |
| [[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]] | 잠금을 기다리는 것과 교착 상태는 어떻게 다를까? | 누가 누구를 기다리는지 찾아내고, 교착을 없애는 순서를 정해요 |
| [[#23장. 같은 자전거를 두 명이 동시에 요청하면?\|23장]] | 같은 자전거를 두 명이 동시에 요청하면? | 한 명만 승인되고, 같은 요청을 다시 보내도 한 번만 처리되는 승인을 만들어요 |

이 부만 따로 읽는다면 `SELECT`, `INSERT`, `UPDATE`와 기본키, 유니크 제약을 알면 돼요. 실습은 자전거 세 대와 빈 승인 기록이 든 `dbbike`에서 해요([[DB-1부_한_행의_의미와_데이터_모델링#0.4 데이터베이스를 켜고 접속하기|0.4절]]의 `./lab.sh up`이 만들어 두었어요). 두 사람이 동시에 쓰는 실험은 접속 창 두 개를 열어 따라 하거나, `python3 _실습/tools/two_sessions.py mysql 20-03`처럼 실행기로 돌려 보세요.

---

## 20장. 여러 SQL을 하나의 업무로 묶으려면?

**시작과 끝을 표시해서 묶어요. 하나라도 실패하면 모두 되돌리고, 모두 성공했을 때만 한꺼번에 저장해요.**

![[DB-20_반만_된_승인.svg]]

- **어디까지가 한 묶음인지는** 데이터베이스가 아니라 우리가 정해요.
- 중간에 실패하면 **되돌리고 처음부터** 다시 해요. 오류를 삼키고 저장하면 반만 남아요.
- 문장이 실패했을 때, 테이블을 만들 때의 규칙은 **두 제품이 달라요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06장]]의 `INSERT`와 `UPDATE`, [[DB-1부_한_행의_의미와_데이터_모델링#03장. 잘못된 데이터를 처음부터 막을 수 있을까?\|03장]]의 외래키와 제약조건 |
| 끝나면 할 수 있는 일 | 업무 단위로 트랜잭션을 묶고, 실패했을 때 두 제품에서 무엇이 남는지 정확히 말해요 |
| 새로 나오는 말 | 트랜잭션, 커밋, 롤백, 자동 커밋, ACID, 세이브포인트, 암묵적 커밋 |

### 20.1 앞 문장은 이미 저장됐어요

실습 B의 자전거예요. `version_no`는 상태가 바뀔 때마다 1씩 늘어나는 번호예요. U1이 A 지역의 B17을 빌리는데, 승인 기록을 넣다가 자전거 번호를 `B99`로 잘못 적었어요.

![[DB-20_앞_문장은_남아요.svg]]

외래키가 잘못된 기록은 막아 줬어요. 하지만 제약조건은 **문장 하나**를 지켜 줄 뿐, 앞 문장까지 되돌려 주지는 않아요. 자전거는 묶였는데 누가 빌렸는지 기록이 없어요.

> [!quote]- SQL과 결과: 두 문장을 차례로 보내기
>
> ```sql
> -- [20-01] 공통 (승인 DB) (오류 예상)
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
>
> INSERT INTO approval
>     (tenant_id, approval_id, rider_id, operation_name, idem_key,
>      bike_id, held_version)
> VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B99', 8);
>
> SELECT bike_id, bike_state, version_no,
>        (SELECT COUNT(*) FROM approval AS a
>         WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
>        ) AS approval_count
> FROM bike AS b
> WHERE tenant_id = 'A' ORDER BY bike_id;
> ```
>
> **실행 결과 20-01** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR 1452 (23000): Cannot add or update a child row: a foreign key constraint
>     fails (`dbbike`.`approval`, CONSTRAINT `approval_ibfk_1` FOREIGN KEY
>     (`tenant_id`, `bike_id`) REFERENCES `bike` (`tenant_id`, `bike_id`))
> ```
>
> | bike_id | bike_state | version_no | approval_count |
> |---|---|---:|---:|
> | B17 | HELD | 8 | 0 |
> | B18 | AVAILABLE | 7 | 0 |
>
> PostgreSQL 17.12
>
> ```text
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> UPDATE 1
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR:  insert or update on table "approval" violates foreign key constraint
>     "approval_tenant_id_bike_id_fkey"
> DETAIL:  Key (tenant_id, bike_id)=(A, B99) is not present in table "bike".
> (SQLSTATE 23503)
> ```
>
> | bike_id | bike_state | version_no | approval_count |
> |---|---|---:|---:|
> | B17 | HELD | 8 | 0 |
> | B18 | AVAILABLE | 7 | 0 |

### 20.2 모두 되거나, 모두 안 되거나

은행에서 돈을 옮길 때 "뺐는데 넣지는 못했다"는 상태는 있으면 안 돼요. 이렇게 **쪼개지면 안 되는 일의 묶음**을 트랜잭션(transaction)이라고 해요.

![[DB-20_묶음의_두_끝.svg]]

| 명령 | 뜻 |
|---|---|
| `BEGIN` 또는 `START TRANSACTION` | 여기부터 한 묶음이에요 |
| `COMMIT`(커밋) | 묶음을 확정해요. 되돌릴 수 없어요 |
| `ROLLBACK`(롤백) | 묶음을 통째로 없던 일로 해요 |

되돌리는 `UPDATE`를 우리가 쓰지 않았어요. **무엇을 바꿨는지 데이터베이스가 기억하고 있다가** 되돌려요. 그 기억을 어디에 두는지는 [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]에서 봐요.

**SQL: 확보와 기록을 묶어 저장하기**

```sql
-- (발췌)
BEGIN;
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
INSERT INTO approval
    (tenant_id, approval_id, rider_id, operation_name, idem_key,
     bike_id, held_version)
VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B17', 8);
COMMIT;
```

> [!quote]- SQL과 결과: 같은 실수를 묶어서 하고 되돌리기
>
> ```sql
> -- [20-02] 공통 (승인 DB) (오류 예상)
> -- 먼저 자전거를 원래대로 돌려놓아요
> UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7
> WHERE tenant_id = 'A' AND bike_id = 'B17';
>
> BEGIN;
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
> INSERT INTO approval
>     (tenant_id, approval_id, rider_id, operation_name, idem_key,
>      bike_id, held_version)
> VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B99', 8);
> ROLLBACK;
>
> SELECT bike_id, bike_state, version_no
> FROM bike WHERE tenant_id = 'A' ORDER BY bike_id;
> SELECT COUNT(*) AS approval_count FROM approval;
> ```
>
> **실행 결과 20-02** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7 WHERE tenant_id = …
> Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
>
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR 1452 (23000): Cannot add or update a child row: a foreign key constraint
>     fails (`dbbike`.`approval`, CONSTRAINT `approval_ibfk_1` FOREIGN KEY
>     (`tenant_id`, `bike_id`) REFERENCES `bike` (`tenant_id`, `bike_id`))
> ```
>
> | bike_id | bike_state | version_no |
> |---|---|---:|
> | B17 | AVAILABLE | 7 |
> | B18 | AVAILABLE | 7 |
>
> | approval_count |
> |---:|
> | 0 |
>
> PostgreSQL 17.12
>
> ```text
> > UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7 WHERE tenant_id = …
> UPDATE 1
>
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> UPDATE 1
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR:  insert or update on table "approval" violates foreign key constraint
>     "approval_tenant_id_bike_id_fkey"
> DETAIL:  Key (tenant_id, bike_id)=(A, B99) is not present in table "bike".
> (SQLSTATE 23503)
> ```
>
> | bike_id | bike_state | version_no |
> |---|---|---:|
> | B17 | AVAILABLE | 7 |
> | B18 | AVAILABLE | 7 |
>
> | approval_count |
> |---:|
> | 0 |

> [!quote]- SQL과 결과: 바르게 끝내기
>
> ```sql
> -- [20-03] 공통 (승인 DB)
> BEGIN;
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE';
> INSERT INTO approval
>     (tenant_id, approval_id, rider_id, operation_name, idem_key,
>      bike_id, held_version)
> VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B17', 8);
> COMMIT;
>
> SELECT b.bike_id, b.bike_state, b.version_no, a.approval_id, a.rider_id
> FROM bike AS b
> LEFT JOIN approval AS a
>   ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
> WHERE b.tenant_id = 'A' ORDER BY b.bike_id;
> ```
>
> **실행 결과 20-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | bike_id | bike_state | version_no | approval_id | rider_id |
> |---|---|---:|---|---|
> | B17 | HELD | 8 | AP001 | U1 |
> | B18 | AVAILABLE | 7 | NULL | NULL |

### 20.3 커밋하기 전에는 나에게만 보여요

접속 하나를 **세션**(session)이라고 해요. 트랜잭션은 세션에 딸려 있어요. 접속 창 두 개로 같은 자전거를 읽었어요.

![[DB-20_커밋_전과_후.svg]]

반쯤 진행된 일이 남에게 새어 나가지 않아요. 얼마나, 언제 보이는지는 설정에 따라 달라지고, 그 이야기가 [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]이에요.

- **커밋하지 않은 채 접속이 끊기면** 데이터베이스가 그 트랜잭션을 되돌려요.
- **커넥션 풀은 여러 요청이 한 세션을 돌려 써요.** 앞 요청이 트랜잭션을 안 끝내고 돌려주면 다음 요청이 그 안에서 일하게 돼요. 풀이 돌려받을 때 되돌려 주지만, 기대지 말고 직접 끝내세요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 20-03** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 5 | `COMMIT`<br>→ 성공 |  |
> | 6 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |
>
> **두 세션 실행 결과 20-03** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 3 | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 5 | `COMMIT`<br>→ COMMIT |  |
> | 6 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |

#### 말하지 않으면 한 문장이 한 묶음이에요

`BEGIN`을 쓰지 않으면 두 제품 모두 **문장 하나하나가** 트랜잭션이에요. 성공하면 바로 커밋, 실패하면 그 문장만 되돌려요. 이것을 **자동 커밋**(autocommit)이라고 해요. `B99`를 잘못 적었을 때 자전거의 `UPDATE`가 남은 까닭이에요.

JDBC에서는 `setAutoCommit(false)`로 끄고, 스프링의 `@Transactional`이 메서드의 시작과 끝에서 이 일을 대신 해 줘요.

### 20.4 네 가지 약속은 "깨지면"으로 이해해요

트랜잭션이 지키는 약속을 머리글자로 **ACID**라고 해요.

| 약속 | 뜻 | 깨지면 | 누가 지키나요 |
|---|---|---|---|
| 원자성(Atomicity) | 모두 되거나 모두 안 돼요 | 자전거만 묶이고 승인은 없어요 | 데이터베이스. 단, 묶는 범위는 우리가 정해요 |
| 일관성(Consistency) | 규칙을 지키는 상태에서 규칙을 지키는 상태로만 가요 | 없는 자전거의 승인 기록이 생겨요 | 제약조건은 데이터베이스가, 나머지 업무 규칙은 **우리 코드가** |
| 격리성(Isolation) | 동시에 해도 서로 덜 방해해요 | 두 사람이 같은 자전거를 받아요 | 데이터베이스. 단, 정도를 고르게 되어 있어요 |
| 지속성(Durability) | 커밋한 것은 꺼져도 남아요 | "승인됐습니다"를 본 뒤 기록이 사라져요 | 데이터베이스와 디스크 설정 |

- **일관성은 저절로 생기지 않아요.** "승인 기록이 있으면 자전거는 `HELD`"라는 규칙을 제약조건으로 적지 않았다면, 데이터베이스는 어긋나도 몰라요. 두 문장을 한 트랜잭션에 넣는 것은 우리의 일이에요.
- **격리성은 켜고 끄는 스위치가 아니에요.** 기본 설정에서도 막아 주지 않는 겹침이 있어요. [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]에서 하나씩 재현해요.

### 20.5 문장이 실패하면 트랜잭션도 실패할까?

1번을 넣고, 같은 1번을 또 넣어 실패하고, 2번을 넣은 뒤 `COMMIT`을 보냈어요. 두 제품의 답이 달라요.

![[DB-20_문장이_실패하면.svg]]

- **MySQL은 실패한 문장만** 되돌리고 트랜잭션은 살려 둬요.
- **PostgreSQL은 트랜잭션 전체를 중단 상태로** 만들어요. 그 뒤의 문장은 모두 거절하고, 할 수 있는 일은 되돌리기뿐이에요.
- **PostgreSQL의 `COMMIT`에 `ROLLBACK`이라고 답한 것은 오류가 아니라 정상 응답이에요.** 응답을 확인하지 않는 코드는 저장됐다고 착각해요.

| 상황 | MySQL 8.4 (InnoDB) | PostgreSQL 17 |
|---|---|---|
| 유니크 위반, 외래키 위반 | 그 문장만 되돌림 | 트랜잭션이 중단됨 |
| 잠금 대기 시간 초과 | 기본값은 그 문장만 되돌림 | 트랜잭션이 중단됨 |
| 교착 상태의 희생자 | 트랜잭션 전체를 되돌림 | 트랜잭션이 중단됨 |
| 실패 뒤 `COMMIT` | 성공했던 문장들이 저장됨 | `ROLLBACK`으로 처리됨 |

두 제품에서 똑같이 안전한 방법은 하나예요. **문장이 하나라도 실패하면 명시적으로 `ROLLBACK`하고, 업무를 처음부터 다시 시작해요.**

> [!quote]- SQL과 결과: 가운데 문장이 실패하는 묶음
>
> ```sql
> -- [20-04] 공통 (승인 DB) (오류 예상)
> CREATE TABLE notice (notice_id INTEGER PRIMARY KEY, memo VARCHAR(40) NOT NULL);
>
> BEGIN;
> INSERT INTO notice VALUES (1, '첫 번째');
> INSERT INTO notice VALUES (1, '번호가 겹쳐요');
> INSERT INTO notice VALUES (2, '두 번째');
> COMMIT;
>
> SELECT notice_id, memo FROM notice ORDER BY notice_id;
> ```
>
> **실행 결과 20-04** · 두 엔진에서 직접 실행 <!--옵션 전부-->
>
> MySQL 8.4.13
>
> ```text
> > CREATE TABLE notice (notice_id INTEGER PRIMARY KEY, memo VARCHAR(40) NOT NULL)
> Query OK, 0 rows affected
>
> > BEGIN
> Query OK, 0 rows affected
>
> > INSERT INTO notice VALUES (1, '첫 번째')
> Query OK, 1 row affected
>
> > INSERT INTO notice VALUES (1, '번호가 겹쳐요')
> ERROR 1062 (23000): Duplicate entry '1' for key 'notice.PRIMARY'
>
> > INSERT INTO notice VALUES (2, '두 번째')
> Query OK, 1 row affected
>
> > COMMIT
> Query OK, 0 rows affected
> ```
>
> | notice_id | memo |
> |---:|---|
> | 1 | 첫 번째 |
> | 2 | 두 번째 |
>
> PostgreSQL 17.12
>
> ```text
> > CREATE TABLE notice (notice_id INTEGER PRIMARY KEY, memo VARCHAR(40) NOT NULL)
> CREATE TABLE
>
> > BEGIN
> BEGIN
>
> > INSERT INTO notice VALUES (1, '첫 번째')
> INSERT 0 1
>
> > INSERT INTO notice VALUES (1, '번호가 겹쳐요')
> ERROR:  duplicate key value violates unique constraint "notice_pkey"
> DETAIL:  Key (notice_id)=(1) already exists.
> (SQLSTATE 23505)
>
> > INSERT INTO notice VALUES (2, '두 번째')
> ERROR:  current transaction is aborted, commands ignored until end of
>     transaction block
> (SQLSTATE 25P02)
>
> > COMMIT
> ROLLBACK
> ```
>
> ```text
> (결과 0행)
> ```

### 20.6 세이브포인트로 일부만 되돌려요

알림 세 건을 보내는데 한 건이 실패해도 나머지는 저장하고 싶다면, 되돌아올 자리를 표시해 둬요. 게임의 중간 저장과 같아요.

![[DB-20_세이브포인트.svg]]

두 제품의 결과가 같아요. PostgreSQL에서도 표시로 돌아가면 중단 상태가 풀려요.

**SQL: 표시하고, 실패하면 표시로 돌아가기**

```sql
-- [20-05] 공통 (승인 DB) (오류 예상)
DELETE FROM notice;
BEGIN;
INSERT INTO notice VALUES (1, '첫 번째');
SAVEPOINT before_second;
INSERT INTO notice VALUES (1, '번호가 겹쳐요');
ROLLBACK TO SAVEPOINT before_second;
INSERT INTO notice VALUES (3, '세 번째');
COMMIT;

SELECT notice_id, memo FROM notice ORDER BY notice_id;
```

> [!quote]- 실행 결과: 두 제품 모두 1번과 3번이 남아요
>
> **실행 결과 20-05** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > DELETE FROM notice
> Query OK, 2 rows affected
>
> > SAVEPOINT before_second
> Query OK, 0 rows affected
>
> > INSERT INTO notice VALUES (1, '번호가 겹쳐요')
> ERROR 1062 (23000): Duplicate entry '1' for key 'notice.PRIMARY'
> ```
>
> | notice_id | memo |
> |---:|---|
> | 1 | 첫 번째 |
> | 3 | 세 번째 |
>
> PostgreSQL 17.12
>
> ```text
> > DELETE FROM notice
> DELETE 0
>
> > SAVEPOINT before_second
> SAVEPOINT
>
> > INSERT INTO notice VALUES (1, '번호가 겹쳐요')
> ERROR:  duplicate key value violates unique constraint "notice_pkey"
> DETAIL:  Key (notice_id)=(1) already exists.
> (SQLSTATE 23505)
> ```
>
> | notice_id | memo |
> |---:|---|
> | 1 | 첫 번째 |
> | 3 | 세 번째 |

게임과 다른 점이 있어요.

- **아직 확정이 아니에요.** 마지막에 `ROLLBACK`하면 표시 앞의 일까지 모두 사라져요.
- **잠금은 남을 수 있어요.** MySQL 문서에 따르면 표시로 되돌아가도 그사이에 잡은 줄 잠금은 풀리지 않을 수 있어요.

> [!note]- 더 깊이: 스프링의 `NESTED`와 `REQUIRES_NEW`는 달라요
>
> `Propagation.NESTED`가 세이브포인트를 써요. `REQUIRES_NEW`는 **연결을 하나 더 빌려서** 완전히 별개의 트랜잭션을 열어요. 그래서 바깥이 되돌아가도 안쪽은 남고, 풀의 연결을 두 개씩 써요([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]).

### 20.7 테이블을 만드는 문장은 제품마다 달라요

줄 하나를 넣고 테이블을 만든 뒤 `ROLLBACK`했어요.

![[DB-20_몰래_커밋.svg]]

MySQL은 `CREATE TABLE`처럼 표의 구조를 바꾸는 문장(DDL, data definition language)을 만나면 그 자리에서 진행 중인 트랜잭션을 커밋해요. 이것을 **암묵적 커밋**(implicit commit)이라고 해요. 뒤의 `ROLLBACK`은 되돌릴 것이 없는 빈 명령이 되고, **오류도 나지 않아요.**

| MySQL에서 트랜잭션을 몰래 끝내는 것들 | 예 |
|---|---|
| 구조를 바꾸는 문장 | `CREATE TABLE`, `ALTER TABLE`, `DROP TABLE`, `TRUNCATE TABLE`, `CREATE INDEX` |
| 또 다른 시작 | 트랜잭션 안에서 다시 쓴 `BEGIN`, `START TRANSACTION` |
| 계정과 권한 | `CREATE USER`, `GRANT` |
| 관리 명령 | `ANALYZE TABLE`, `OPTIMIZE TABLE` |

**트랜잭션 안에서 `BEGIN`을 또 쓰는 것이 함정이에요.** MySQL에서는 중첩되는 것이 아니라 앞의 것이 커밋돼요. PostgreSQL은 경고만 하고 원래 트랜잭션을 이어 가요.

PostgreSQL에도 묶이지 않는 문장이 있어요. `CREATE DATABASE`, `VACUUM`, `CREATE INDEX CONCURRENTLY`는 트랜잭션 안에서 실행하면 오류를 내요. 이관 도구로 스키마를 바꿀 때 이 차이가 중요해져요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]).

> [!quote]- SQL과 결과: 테이블을 만들고 되돌리기 (MySQL)
>
> ```sql
> -- [20-06] MySQL (승인 DB)
> DELETE FROM notice;
> BEGIN;
> INSERT INTO notice VALUES (10, '되돌릴 거예요');
> CREATE TABLE ddl_test (id INTEGER PRIMARY KEY);
> ROLLBACK;
>
> SELECT notice_id, memo FROM notice;
> SELECT COUNT(*) AS table_exists FROM information_schema.tables
> WHERE table_schema = DATABASE() AND table_name = 'ddl_test';
> ```
>
> **실행 결과 20-06** · MySQL 8.4.13에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > DELETE FROM notice
> Query OK, 2 rows affected
>
> > BEGIN
> Query OK, 0 rows affected
>
> > INSERT INTO notice VALUES (10, '되돌릴 거예요')
> Query OK, 1 row affected
>
> > CREATE TABLE ddl_test (id INTEGER PRIMARY KEY)
> Query OK, 0 rows affected
>
> > ROLLBACK
> Query OK, 0 rows affected
> ```
>
> | notice_id | memo |
> |---:|---|
> | 10 | 되돌릴 거예요 |
>
> | table_exists |
> |---:|
> | 1 |

> [!quote]- SQL과 결과: 테이블을 만들고 되돌리기 (PostgreSQL)
>
> ```sql
> -- [20-07] PostgreSQL (승인 DB)
> DELETE FROM notice;
> BEGIN;
> INSERT INTO notice VALUES (10, '되돌릴 거예요');
> CREATE TABLE ddl_test (id INTEGER PRIMARY KEY);
> ROLLBACK;
>
> SELECT notice_id, memo FROM notice;
> SELECT COUNT(*) AS table_exists FROM information_schema.tables
> WHERE table_schema = 'public' AND table_name = 'ddl_test';
> ```
>
> **실행 결과 20-07** · PostgreSQL 17.12에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > DELETE FROM notice
> DELETE 2
>
> > BEGIN
> BEGIN
>
> > INSERT INTO notice VALUES (10, '되돌릴 거예요')
> INSERT 0 1
>
> > CREATE TABLE ddl_test (id INTEGER PRIMARY KEY)
> CREATE TABLE
>
> > ROLLBACK
> ROLLBACK
> ```
>
> ```text
> (결과 0행)
> ```
>
> | table_exists |
> |---:|
> | 0 |

### 20.8 틀려 보기: 오류를 삼키고 커밋하기

기록 저장이 실패해도 "일단 넘어가자"며 예외를 삼킨 코드예요.

**자바: 이렇게 쓰지 마세요**

```java
// (의사코드)
con.setAutoCommit(false);
updateBike(con);                         // 자전거를 HELD로
try { insertApproval(con); }
catch (SQLException e) { log.warn("기록 실패", e); }   // 삼킴
con.commit();
return "승인되었습니다";
```

B18로 해 봤어요. 승인 번호 `AP001`은 B17이 이미 써서 기록이 실패해요.

![[DB-20_삼킨_오류.svg]]

결과는 달라도 둘 다 거짓말이에요. 트랜잭션을 썼다는 사실만으로는 아무것도 지켜지지 않아요. **실패를 실패로 처리하는 코드**까지가 트랜잭션이에요.

> [!quote]- SQL과 결과: 실패를 무시하고 COMMIT하기
>
> ```sql
> -- [20-08] 공통 (승인 DB) (오류 예상)
> BEGIN;
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B18' AND bike_state = 'AVAILABLE';
> INSERT INTO approval
>     (tenant_id, approval_id, rider_id, operation_name, idem_key,
>      bike_id, held_version)
> VALUES ('A', 'AP001', 'U2', 'APPROVE', 'k9', 'B18', 8);
> COMMIT;
>
> SELECT bike_state, version_no,
>        (SELECT COUNT(*) FROM approval
>         WHERE tenant_id = 'A' AND bike_id = 'B18') AS approval_count
> FROM bike WHERE tenant_id = 'A' AND bike_id = 'B18';
> ```
>
> **실행 결과 20-08** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR 1062 (23000): Duplicate entry 'A-AP001' for key 'approval.PRIMARY'
> ```
>
> | bike_state | version_no | approval_count |
> |---|---:|---:|
> | HELD | 8 | 0 |
>
> PostgreSQL 17.12
>
> ```text
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> UPDATE 1
>
> > INSERT INTO approval (tenant_id, approval_id, rider_id, operation_name, ide …
> ERROR:  duplicate key value violates unique constraint "approval_pkey"
> DETAIL:  Key (tenant_id, approval_id)=(A, AP001) already exists.
> (SQLSTATE 23505)
> ```
>
> | bike_state | version_no | approval_count |
> |---|---:|---:|
> | AVAILABLE | 7 | 0 |

### 20.9 실무로 넓히기

- **묶음은 업무 규칙이 정해요.** "자전거 확보와 승인 기록"은 한 묶음이고, "승인 알림 보내기"는 아니에요. 알림이 실패했다고 승인을 되돌리면 안 되니까요. 무엇이 어긋나면 안 되는지를 먼저 적고 범위를 정해요.
- **짧게 유지해요.** 트랜잭션이 열려 있는 동안 잠근 줄은 남들이 못 바꾸고([[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]), 옛 버전의 줄을 치우지 못해요([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]). 사용자의 입력이나 외부 응답을 기다리는 동안 열어 두지 마세요.
- **다시 시도는 묶음 전체로 해요.** 실패한 문장 하나만 다시 보내면 앞에서 읽은 값이 이미 낡았을 수 있어요.
- **`COMMIT`의 답을 못 받을 수도 있어요.** 커밋은 됐는데 응답이 오는 길에 연결이 끊기면, 앱은 됐는지 안 됐는지 알 수 없어요. "오류가 났으니 안 됐겠지" 하고 다시 보내면 두 번 처리돼요. 이 문제는 [[#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]에서 멱등 키로 풀어요.
- **스프링에서 자주 놓치는 것.** `@Transactional`은 기본으로 `RuntimeException`과 `Error`에만 되돌리고, 확인 예외(checked exception)에는 커밋해요. 같은 클래스 안에서 자기 메서드를 부르면 아예 적용되지 않아요. 예외를 잡아서 삼키면 기록 없는 `HELD`가 똑같이 생겨요.

### 20.10 직접 해 보기

- **무엇이 남나요?** 두 묶음이 끝난 뒤 `notice` 테이블에 남는 번호를 제품별로 적으세요. 시작할 때 테이블은 비어 있어요.

**SQL: `BEGIN`을 두 번 쓴 묶음**

```sql
-- (발췌)
BEGIN; INSERT INTO notice VALUES (1, 'a');
BEGIN; INSERT INTO notice VALUES (2, 'b'); ROLLBACK;
```

**SQL: 표시로 돌아갔다가 통째로 되돌린 묶음**

```sql
-- (발췌)
BEGIN; INSERT INTO notice VALUES (1, 'a');
SAVEPOINT s; INSERT INTO notice VALUES (2, 'b');
ROLLBACK TO SAVEPOINT s; ROLLBACK;
```

- **앱이 도중에 죽었어요.** B18의 상태를 `HELD`로 바꾼 뒤 승인 기록을 남기기 직전에 앱이 죽었어요. 한 트랜잭션 안에서 죽었을 때와 자동 커밋으로 보내다 죽었을 때, 각각 무엇이 남나요? 기록 없는 `HELD`를 찾는 조회도 쓰세요.

> [!success]- 해설: `BEGIN`을 두 번 쓰면 MySQL에만 1번이 남아요
> MySQL은 두 번째 `BEGIN`이 1번을 커밋해 버려요. PostgreSQL은 두 번째 `BEGIN`을 무시하고 전부 되돌려요. 표시로 돌아갔다가 통째로 되돌린 묶음은 두 제품 모두 아무것도 안 남아요. 마지막의 `ROLLBACK`이 표시 앞까지 되돌리기 때문이에요.
>
> ```sql
> -- [20-09] 공통 (승인 DB)
> DELETE FROM notice;
> BEGIN; INSERT INTO notice VALUES (1, 'a');
> BEGIN; INSERT INTO notice VALUES (2, 'b'); ROLLBACK;
> SELECT COUNT(*) AS double_begin_rows, MIN(notice_id) AS left_id FROM notice;
> DELETE FROM notice;
> BEGIN; INSERT INTO notice VALUES (1, 'a');
> SAVEPOINT s; INSERT INTO notice VALUES (2, 'b');
> ROLLBACK TO SAVEPOINT s; ROLLBACK;
> SELECT COUNT(*) AS savepoint_rows FROM notice;
> ```
>
> **실행 결과 20-09** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> > DELETE FROM notice
> Query OK, 1 row affected
>
> > BEGIN
> Query OK, 0 rows affected
> ```
>
> | double_begin_rows | left_id |
> |---:|---:|
> | 1 | 1 |
>
> ```text
> > DELETE FROM notice
> Query OK, 1 row affected
>
> > SAVEPOINT s
> Query OK, 0 rows affected
> ```
>
> | savepoint_rows |
> |---:|
> | 0 |
>
> PostgreSQL 17.12
>
> ```text
> > DELETE FROM notice
> DELETE 0
>
> > BEGIN
> BEGIN
> WARNING:  there is already a transaction in progress
> ```
>
> | double_begin_rows | left_id |
> |---:|---:|
> | 0 | NULL |
>
> ```text
> > DELETE FROM notice
> DELETE 0
>
> > SAVEPOINT s
> SAVEPOINT
> ```
>
> | savepoint_rows |
> |---:|
> | 0 |

> [!success]- 해설: 자동 커밋으로 보내다 죽으면 기록 없는 `HELD`가 남아요
> 한 트랜잭션 안에서 죽으면 아무것도 안 남아요. 연결이 끊기면 데이터베이스가 되돌려요. 자동 커밋이면 자전거가 `HELD`인데 승인 기록이 없어요.
>
> 이런 자전거는 [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]의 `NOT EXISTS`로 찾아요. 자전거의 지금 버전과 승인 당시 버전이 맞는 기록이 있는지를 봐요. MySQL에는 오류를 삼킨 실험에서 만든 B18이 아직 있어요.
>
> ```sql
> -- [20-10] 공통 (승인 DB)
> SELECT b.tenant_id, b.bike_id, b.version_no
> FROM bike AS b
> WHERE b.bike_state = 'HELD'
>   AND NOT EXISTS (
>       SELECT 1 FROM approval AS a
>       WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
>         AND a.held_version = b.version_no
>   );
> ```
>
> **실행 결과 20-10** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | tenant_id | bike_id | version_no |
> |---|---|---:|
> | A | B18 | 8 |
>
> PostgreSQL 17.12
>
> ```text
> (결과 0행)
> ```

**맞았는지 판정하는 법.** "문장이 실패했을 때"와 "트랜잭션이 끝났을 때" 각각 무엇이 남는지를 두 제품으로 나눠 말할 수 있으면 돼요.

### 20.11 복습하고 넘어가기

**핵심 세 문장**

1. 트랜잭션은 쪼개지면 안 되는 업무를 묶어서, 모두 저장하거나 모두 없던 일로 만들어요.
2. 문장이 실패했을 때 MySQL은 그 문장만 되돌리고 PostgreSQL은 트랜잭션을 중단해요. 어느 쪽이든 명시적으로 되돌리고 처음부터 다시 해요.
3. MySQL의 DDL과 두 번째 `BEGIN`은 진행 중인 트랜잭션을 몰래 커밋해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "트랜잭션을 쓰면 데이터가 항상 일관된다" | 제약조건과 코드로 표현한 규칙만 지켜져요 |
| "`COMMIT`에 오류가 없으면 저장됐다" | PostgreSQL은 중단된 트랜잭션의 `COMMIT`에 `ROLLBACK`이라고 답해요 |
| "`BEGIN`을 두 번 쓰면 중첩된다" | MySQL은 앞의 것을 커밋하고, PostgreSQL은 경고하고 무시해요 |

**면접 질문.** "트랜잭션의 ACID를 예를 들어 설명해 주세요." 이어지는 질문: "트랜잭션 도중 유니크 제약을 위반하면 앞에서 한 변경은 어떻게 되나요?" 모범 답변은 [[DB_면접_문제집#면접 20. 트랜잭션의 ACID를 예를 들어 설명해 주세요.|면접 20]]에 있어요.

**근거.** 자동 커밋과 `START TRANSACTION`은 MySQL 8.4 [START TRANSACTION, COMMIT, and ROLLBACK](https://dev.mysql.com/doc/refman/8.4/en/commit.html), 실패의 범위는 [InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html), 몰래 커밋하는 문장 목록은 [Statements That Cause an Implicit Commit](https://dev.mysql.com/doc/refman/8.4/en/implicit-commit.html), 세이브포인트와 잠금은 [SAVEPOINT](https://dev.mysql.com/doc/refman/8.4/en/savepoint.html)에서 확인했어요. PostgreSQL은 [Transactions](https://www.postgresql.org/docs/17/tutorial-transactions.html), [BEGIN](https://www.postgresql.org/docs/17/sql-begin.html), [SAVEPOINT](https://www.postgresql.org/docs/17/sql-savepoint.html)를 봤고, 중단된 트랜잭션의 `COMMIT`이 `ROLLBACK`이 되는 것은 직접 실행해 확인했어요. 스프링의 되돌리기 규칙은 [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html)을 봤어요.

**다음 장으로.** 커밋하면 다른 세션에 보인다고 했어요. 그런데 B가 이미 트랜잭션을 시작한 뒤였다면요? [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]에서 같은 줄을 두 번 읽었는데 값이 달라지는 순간과, 커밋됐는데도 안 보이는 순간을 만들어 봐요.

---

## 21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?

**두 번 읽는 사이에 다른 사람이 바꾸고 저장했기 때문이에요. 그때그때 새로 볼지, 처음 본 모습을 계속 볼지는 설정이 정하고, 그 기본값이 제품마다 달라요.**

![[DB-21_두_번_읽기.svg]]

- 숫자 두 개를 맞춰 보는 화면은 **같은 시점**에서 읽어야 해요.
- 읽은 값으로 계산해서 덮어쓰면 **남의 변경이 사라질 수 있어요.** 계산을 `UPDATE` 안에 넣으세요.
- 설정 이름이 같아도 **막아 주는 것은 제품마다 달라요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20장]]의 트랜잭션과 커밋 |
| 끝나면 할 수 있는 일 | 다섯 가지 이상 현상을 직접 재현하고, 두 제품의 격리 수준이 무엇을 막고 무엇을 안 막는지 말해요 |
| 새로 나오는 말 | 격리 수준, 스냅샷, MVCC, 더티 리드, 반복 불가능 읽기, 팬텀, 갱신 유실, 쓰기 편향, 직렬화 실패 |

### 21.1 같은 코드인데 한 제품에서만 어긋나요

정산 화면은 청구 합계를 구하고, 이어서 결제 합계를 구해요. 그 사이에 다른 사람이 1,500원짜리 대여를 반납하고 결제까지 마쳤어요. 설정은 손대지 않은 **제품 기본값**이에요.

![[DB-21_정산_화면.svg]]

미수금은 앞에서도 뒤에서도 1,900원이었어요. PostgreSQL의 화면에는 새 대여가 청구에는 없고 결제에만 있어서 400원이라는 틀린 통계가 나와요.

두 제품 모두 고장이 아니에요. "트랜잭션이 어느 시점의 데이터를 보느냐"의 기본값이 다를 뿐이고, 이 약속을 **격리 수준**(isolation level)이라고 해요.

**SQL: 정산 화면이 차례로 보내는 두 문장**

```sql
-- (발췌)
SELECT SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED';
-- 이 사이에 다른 사람이 반납과 결제를 저장해요
SELECT SUM(amount_krw) FROM payment_attempt
WHERE tenant_id = 'A' AND pay_state = 'CAPTURED';
```

> [!quote]- 원본: 두 세션이 주고받은 SQL (A는 반납 처리, B는 정산 화면)
>
> **두 세션 실행 결과 21-13** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ 성공 |
> | 2 |  | `SELECT SUM(fee_krw) FROM rental WHERE tenant_id='A' AND ride_state='CLOSED'`<br>→ **4100** |
> | 3 | `BEGIN`<br>→ 성공 |  |
> | 4 | `INSERT INTO rental VALUES ('A','R90','S1','U5','2026-05-19 01:00:00','CLOSED',1500)`<br>→ 1 row affected |  |
> | 5 | `INSERT INTO payment_attempt VALUES ('A','P90','R90','CAPTURED',1500)`<br>→ 1 row affected |  |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | `SELECT SUM(amount_krw) FROM payment_attempt WHERE tenant_id='A' AND pay_state='CAPTURED'`<br>→ **2200** |
> | 8 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 21-13** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ BEGIN |
> | 2 |  | `SELECT SUM(fee_krw) FROM rental WHERE tenant_id='A' AND ride_state='CLOSED'`<br>→ **4100** |
> | 3 | `BEGIN`<br>→ BEGIN |  |
> | 4 | `INSERT INTO rental VALUES ('A','R90','S1','U5','2026-05-19 01:00:00','CLOSED',1500)`<br>→ INSERT 0 1 |  |
> | 5 | `INSERT INTO payment_attempt VALUES ('A','P90','R90','CAPTURED',1500)`<br>→ INSERT 0 1 |  |
> | 6 | `COMMIT`<br>→ COMMIT |  |
> | 7 |  | `SELECT SUM(amount_krw) FROM payment_attempt WHERE tenant_id='A' AND pay_state='CAPTURED'`<br>→ **3700** |
> | 8 |  | `COMMIT`<br>→ COMMIT |

### 21.2 겹치면 이상한 일이 다섯 가지 생겨요

이름이 어렵지만 모두 "둘이 겹쳤을 때, 혼자였다면 없었을 일"이에요.

| 이름 | 무슨 일이 생기나요 | 자전거로 말하면 |
|---|---|---|
| 더티 리드(dirty read) | 커밋하지 않은 값을 읽어요 | 되돌려질 승인을 보고 "이미 나갔네" 하고 돌아서요 |
| 반복 불가능 읽기(non-repeatable read) | 같은 줄을 다시 읽었더니 값이 달라요 | 상태를 두 번 확인했는데 처음엔 가능, 다음엔 불가예요 |
| 팬텀(phantom) | 같은 조건으로 다시 읽었더니 없던 줄이 생기거나 있던 줄이 사라져요 | 승인 건수를 두 번 셌는데 하나 늘었어요 |
| 갱신 유실(lost update) | 둘이 같은 값을 읽고 각자 계산해 덮어써서 한쪽이 사라져요 | 쿠폰 10장에서 1장과 3장을 썼는데 7장이 남아요 |
| 쓰기 편향(write skew) | 같은 것을 보고 판단한 뒤 **서로 다른 줄**을 바꿔서 규칙이 깨져요 | "한 대는 남긴다"고 확인하고 둘이 한 대씩 빼서 0대가 돼요 |

더티 리드, 반복 불가능 읽기, 팬텀은 **읽기**가 이상한 것이고, 갱신 유실과 쓰기 편향은 **쓴 결과**가 망가진 거예요. 데이터에 남는 피해는 쓴 결과 쪽이 커요.

### 21.3 표준은 네 단계를 정했어요

SQL 표준은 각 단계에서 **일어나면 안 되는 일**만 정했고, 어떻게 막는지는 제품에 맡겼어요. 아래로 갈수록 엄격해요.

| 격리 수준 | 더티 리드 | 반복 불가능 읽기 | 팬텀 | 직렬화 이상 |
|---|---|---|---|---|
| READ UNCOMMITTED | 허용 | 허용 | 허용 | 허용 |
| READ COMMITTED | 금지 | 허용 | 허용 | 허용 |
| REPEATABLE READ | 금지 | 금지 | 허용 | 허용 |
| SERIALIZABLE | 금지 | 금지 | 금지 | 금지 |

"직렬화 이상"은 갱신 유실과 쓰기 편향처럼 **한 사람씩 차례로 했다면 나올 수 없는 결과**를 통틀어 부르는 말이에요. SERIALIZABLE은 "겹쳐서 실행해도 어떤 순서로 하나씩 실행한 것과 결과가 같다"는 약속이에요.

기본값은 MySQL(InnoDB)이 **REPEATABLE READ**, PostgreSQL이 **READ COMMITTED**예요. 두 정산 화면이 달랐던 까닭이에요.

> [!warning] '허용'은 '일어난다'가 아니에요
> "일어나도 표준 위반이 아니다"라는 뜻이라, 제품이 더 엄격하게 막아도 돼요. 실제로 두 제품 모두 표준보다 더 막는 칸이 있고 그 칸이 서로 달라요. 표준의 표만 외우면 실제 제품에서 틀려요. [[#21.10 직접 돌려서 표를 만들었어요|21.10절]]에서 직접 돌려 만든 표와 비교해요.

### 21.4 더티 리드는 되돌려질 값을 믿는 일이에요

가장 느슨한 READ UNCOMMITTED로 낮추고, 저장 전의 자전거를 B가 읽었어요. A는 마지막에 되돌려요.

![[DB-21_더티_리드.svg]]

MySQL의 B가 이 값을 보고 손님을 돌려보냈다면, 존재한 적 없는 승인 때문에 손님을 잃은 거예요.

PostgreSQL은 READ UNCOMMITTED를 달라고 하면 받아 주지만 실제로는 READ COMMITTED처럼 동작해요. 공식 문서에 적힌 의도된 동작이에요.

READ UNCOMMITTED를 쓸 일은 거의 없어요. 잠금을 피하려고 쓴다는 말이 있지만, 두 제품의 평범한 조회는 READ COMMITTED에서도 이미 쓰기를 기다리지 않아요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-01** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 READ UNCOMMITTED
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |
> | 4 | `ROLLBACK`<br>→ 성공 |  |
> | 5 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
>
> **두 세션 실행 결과 21-01** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ UNCOMMITTED
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 3 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 4 | `ROLLBACK`<br>→ ROLLBACK |  |
> | 5 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |

### 21.5 언제 사진을 찍느냐가 달라요

READ COMMITTED에서는 두 번 읽은 값이 달라지고, REPEATABLE READ에서는 A가 커밋한 뒤에도 처음 값이 그대로예요. 데이터베이스의 사진, 곧 **스냅샷**(snapshot)을 찍는 때가 달라서예요.

| 격리 수준 | 사진을 찍는 때 | 같은 트랜잭션의 다음 조회 |
|---|---|---|
| READ COMMITTED | **문장마다** 새로 찍어요 | 그사이 커밋된 것이 보여요 |
| REPEATABLE READ | 트랜잭션에서 **한 번만** 찍어요 | 처음 사진을 계속 봐요 |

READ COMMITTED가 틀린 값을 준 것은 아니에요. 정말로 커밋된 최신 값이에요. 다만 첫 번째 값을 보고 **이미 무언가를 결정했다면** 그 근거가 사라진 거예요.

> [!quote]- 원본: READ COMMITTED에서 두 번 읽기 (PostgreSQL도 같은 결과)
>
> **두 세션 실행 결과 21-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 READ COMMITTED
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ 성공 |
> | 2 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 3 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |
> | 5 |  | `COMMIT`<br>→ 성공 |

> [!quote]- 원본: REPEATABLE READ에서 두 번 읽기 (MySQL도 같은 결과)
>
> **두 세션 실행 결과 21-03** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ BEGIN |
> | 2 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 3 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 5 |  | `COMMIT`<br>→ COMMIT |
> | 6 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |

**정확히 말하면** 진짜 사진처럼 데이터를 복사하지는 않아요. "지금까지 커밋된 트랜잭션은 이것들"이라는 **목록만** 적어 두고, 줄을 읽을 때마다 맞춰 보며 보일 것을 골라요. 그래서 100만 건짜리 테이블에서도 순식간이에요. 내 트랜잭션이 바꾼 것은 사진에 없어도 보여요.

#### 사진은 `BEGIN`이 아니라 첫 문장에 찍혀요

![[DB-21_사진은_첫_읽기에.svg]]

A의 변경이 B의 `BEGIN`보다 나중인데도 보여요. 두 제품 모두 이랬어요. `BEGIN`은 "이제 시작할게요"라는 말일 뿐이에요.

- **MySQL**에서 시작하자마자 찍고 싶으면 `START TRANSACTION WITH CONSISTENT SNAPSHOT`을 써요.
- **PostgreSQL**에서는 트랜잭션 안의 첫 조회나 변경 문장이 사진을 찍어요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-04** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ 성공 |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>HELD, 8 |
> | 4 |  | `COMMIT`<br>→ 성공 |

### 21.6 줄 하나에 버전이 여럿이에요

A가 바꾸는 동안에도 B는 기다리지 않고 옛 값을 읽었어요. 옛 값이 **어딘가에 남아 있다는** 뜻이에요. 이렇게 여러 버전을 남겨 두고 사람마다 맞는 버전을 보여 주는 방법을 **MVCC**(Multi-Version Concurrency Control, 다중 버전 동시성 제어)라고 해요.

#### PostgreSQL은 테이블 안에 나란히 둬요

![[DB-21_나란한_두_버전.svg]]

`UPDATE`가 줄을 고친 것이 아니라 **새 자리에 새 버전을 하나 더** 썼어요. 모든 줄에 숨은 열이 있어서 눈으로 볼 수 있어요.

| 숨은 열 | 뜻 | 여기서는 |
|---|---|---|
| `ctid` | 줄의 주소([[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]]) | A와 B가 보는 주소가 달라요 |
| `xmin` | 이 버전을 **만든** 트랜잭션 번호 | 새 버전은 A의 번호 |
| `xmax` | 이 버전을 **없애려는** 트랜잭션 번호 | 옛 버전에 A의 번호가 적혔어요 |

A가 아직 커밋하지 않았으니 B에게는 옛 버전이 맞는 답이에요. 커밋한 뒤에는 B도 새 주소의 줄을 봐요. 번호는 실행할 때마다 달라요.

**SQL: 숨은 열까지 보기 (PostgreSQL)**

```sql
-- (발췌)
SELECT ctid, xmin, xmax, bike_state, version_no
FROM bike WHERE tenant_id = 'A' AND bike_id = 'B17';
```

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-05** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT ctid, xmin, xmax, bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (ctid, xmin, xmax, bike_state, version_no)<br>(0,56), 13489, 0, AVAILABLE, 7 |  |
> | 3 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 4 | `SELECT ctid, xmin, xmax, bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (ctid, xmin, xmax, bike_state, version_no)<br>(0,57), 13490, 0, HELD, 8 |  |
> | 5 |  | `SELECT ctid, xmin, xmax, bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (ctid, xmin, xmax, bike_state, version_no)<br>(0,56), 13489, 13490, AVAILABLE, 7 |
> | 6 | `COMMIT`<br>→ COMMIT |  |
> | 7 |  | `SELECT ctid, xmin, xmax, bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (ctid, xmin, xmax, bike_state, version_no)<br>(0,57), 13490, 0, HELD, 8 |

#### InnoDB는 테이블에 최신만 두고 옛 값은 따로 적어요

![[DB-21_되돌리기_정보.svg]]

| | PostgreSQL 17 | MySQL 8.4 (InnoDB) |
|---|---|---|
| `UPDATE`가 하는 일 | 새 버전을 새 자리에 써요 | 그 자리의 줄을 바꾸고, 옛 값을 undo 로그에 적어요 |
| 옛 버전을 읽을 때 | 테이블에 남은 옛 줄을 그대로 읽어요 | 현재 줄에서 undo를 거슬러 올라가 옛 모습을 만들어요 |
| 줄에 붙은 표시 | `xmin`, `xmax` | 마지막으로 바꾼 트랜잭션 번호(`DB_TRX_ID`)와 되돌리기 포인터(`DB_ROLL_PTR`) |
| 청소 | `VACUUM`이 죽은 줄을 치워요 | purge가 필요 없어진 undo를 치워요 |

어느 쪽이든 **읽는 사람은 쓰는 사람을 막지 않고, 쓰는 사람도 읽는 사람을 막지 않아요.** 그 대신 옛 버전을 보관하고 치우는 일이 생겨요.

**누군가 오래된 사진을 들고 있으면** 그 사진에 필요한 옛 버전을 치울 수 없어요. 트랜잭션을 오래 열어 두면 안 되는 또 하나의 까닭이에요([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]).

### 21.7 팬텀은 없던 줄이 나타나는 일이에요

반복 불가능 읽기는 **있던 줄의 값**이 바뀐 것이고, 팬텀은 **줄의 집합**이 바뀐 거예요. 표준은 REPEATABLE READ에서 팬텀을 허용해요. 실제로 승인을 여러 번 세어 봤어요.

![[DB-21_팬텀.svg]]

- **평범한 조회**는 사진을 보니까 두 제품 모두 새 줄이 안 보여요. 표준보다 엄격해요.
- **`FOR UPDATE`는 "읽으면서 잠글게요"라는 조회예요**([[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]). MySQL은 잠그려고 **지금 있는 진짜 줄**을 봐서 `AP001`이 나타나요. 다시 평범하게 세면 0건이니, 한 트랜잭션 안에 두 개의 세상이 있는 셈이에요.
- **PostgreSQL**은 REPEATABLE READ에서 잠금 조회도 사진 속의 줄만 찾아요.

MySQL 문서도 REPEATABLE READ 트랜잭션 하나에 평범한 조회와 잠금 문장을 섞는 것은 권하지 않아요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-06** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ 성공 |
> | 2 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 3 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ 1 row affected |  |
> | 4 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 5 |  | `SELECT approval_id FROM approval WHERE tenant_id='A' FOR UPDATE`<br>→ **AP001** |
> | 6 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 7 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 21-06** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ BEGIN |
> | 2 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 3 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ INSERT 0 1 |  |
> | 4 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 5 |  | `SELECT approval_id FROM approval WHERE tenant_id='A' FOR UPDATE`<br>→ 0행 |
> | 6 |  | `SELECT COUNT(*) FROM approval WHERE tenant_id='A'`<br>→ **0** |
> | 7 |  | `COMMIT`<br>→ COMMIT |

### 21.8 갱신 유실은 낡은 값으로 덮어쓰는 일이에요

봄맞이 쿠폰이 10장 있어요. 앱은 "남은 수를 읽고, 자바에서 빼고, 결과를 저장"해요.

![[DB-21_갱신_유실.svg]]

A가 쓴 1장이 사라졌어요. B가 **기다렸는데도** 막지 못했어요. 데이터베이스는 같은 줄을 바꾸는 순서를 지켜 준 것이지, B의 계산이 낡았다는 것까지 알아채 준 것은 아니에요.

#### 격리 수준을 올려도 제품마다 결과가 달라요

REPEATABLE READ로 올려서 같은 일을 했어요. 마지막 줄은 계산을 SQL 안으로 옮긴 거예요.

![[DB-21_깨어난_뒤.svg]]

- **MySQL은 REPEATABLE READ에서도 덮어써요.** 이것이 MySQL의 기본값이니, **기본 설정의 MySQL은 갱신 유실을 막아 주지 않아요.**
- **PostgreSQL은 거절해요.** "네 사진을 찍은 뒤에 이 줄이 바뀌었으니 네 판단은 낡았다"는 뜻이에요. 이 오류를 **직렬화 실패**(serialization failure)라고 하고, 되돌리고 처음부터 다시 하면 돼요.
- **계산을 `UPDATE` 안으로 옮기면 두 제품의 기본값에서 모두 안전해요.** 기다렸던 `UPDATE`는 깨어난 뒤 최신 값을 다시 읽고 조건도 다시 확인하거든요.

**SQL: "7로 바꿔"가 아니라 "지금 값에서 3을 빼"**

```sql
-- (발췌) 낡은 값으로 계산한 7을 그대로 덮어써요
UPDATE coupon SET remaining = 7 WHERE coupon_code = 'SPRING';

-- (발췌) 지금 값에서 빼고, 모자라면 바꾸지 않아요
UPDATE coupon SET remaining = remaining - 3
WHERE coupon_code = 'SPRING' AND remaining >= 3;
```

`AND remaining >= 3`이 있으니 모자라면 0행이 바뀌어요. 앱은 그 0을 보고 "품절"이라고 답하면 돼요.

| 방법 | 모양 | 알맞은 때 |
|---|---|---|
| 계산을 SQL 안에서 | `SET remaining = remaining - 3 WHERE … AND remaining >= 3` | 식으로 쓸 수 있는 계산. 첫 번째 선택이에요 |
| 버전을 확인하며 쓰기 | `WHERE … AND version_no = 7`, 0행이면 다시 | 사람이 화면에서 오래 고친 뒤 저장할 때 |
| 읽을 때 미리 잠그기 | `SELECT … FOR UPDATE` 뒤 계산 | 계산이 복잡하고 겹침이 잦을 때 |

버전을 확인하는 방법과 미리 잠그는 방법은 [[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]에서 비교해요.

> [!quote]- 원본: READ COMMITTED에서 덮어쓰기
>
> **두 세션 실행 결과 21-07** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |
> | 5 | `UPDATE coupon SET remaining = 9 WHERE coupon_code='SPRING'`<br>→ UPDATE 1 |  |
> | 6 |  | `UPDATE coupon SET remaining = 7 WHERE coupon_code='SPRING'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `COMMIT`<br>→ COMMIT |  |
> | 8 |  | → 대기 끝: UPDATE 1 |
> | 9 |  | `COMMIT`<br>→ COMMIT |
> | 10 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **7** |  |

> [!quote]- 원본: REPEATABLE READ에서 덮어쓰기 (두 제품)
>
> **두 세션 실행 결과 21-08** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |
> | 5 | `UPDATE coupon SET remaining = 9 WHERE coupon_code='SPRING'`<br>→ 1 row affected |  |
> | 6 |  | `UPDATE coupon SET remaining = 7 WHERE coupon_code='SPRING'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `COMMIT`<br>→ 성공 |  |
> | 8 |  | → 대기 끝: 1 row affected |
> | 9 |  | `COMMIT`<br>→ 성공 |
> | 10 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **7** |  |
>
> **두 세션 실행 결과 21-08** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **10** |
> | 5 | `UPDATE coupon SET remaining = 9 WHERE coupon_code='SPRING'`<br>→ UPDATE 1 |  |
> | 6 |  | `UPDATE coupon SET remaining = 7 WHERE coupon_code='SPRING'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `COMMIT`<br>→ COMMIT |  |
> | 8 |  | → 대기 끝: **오류**: ERROR:  could not serialize access due to concurrent update (SQLSTATE 40001) |
> | 9 |  | `COMMIT`<br>→ ROLLBACK |
> | 10 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **9** |  |

> [!quote]- 원본: 계산을 SQL 안에서 하기 (PostgreSQL의 기본 수준에서도 6)
>
> **두 세션 실행 결과 21-09** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE coupon SET remaining = remaining - 1 WHERE coupon_code='SPRING' AND remaining >= 1`<br>→ 1 row affected |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `UPDATE coupon SET remaining = remaining - 3 WHERE coupon_code='SPRING' AND remaining >= 3`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `COMMIT`<br>→ 성공 |  |
> | 6 |  | → 대기 끝: 1 row affected |
> | 7 |  | `COMMIT`<br>→ 성공 |
> | 8 | `SELECT remaining FROM coupon WHERE coupon_code='SPRING'`<br>→ **6** |  |

### 21.9 쓰기 편향은 서로 다른 줄을 바꿨는데 규칙이 깨지는 일이에요

A 지역에는 "**빌릴 수 있는 자전거를 적어도 한 대는 남긴다**"는 규칙이 있어요. 점검 담당 두 명이 각자 세어 보고, 두 대니까 한 대는 빼도 된다고 판단해요.

![[DB-21_쓰기_편향.svg]]

PostgreSQL의 REPEATABLE READ에서도 똑같이 0대예요(직접 실행). 같은 줄을 건드리지 않았으니 줄 잠금도, 갱신 유실을 막던 검사도 걸릴 것이 없어요. **둘의 판단이 서로의 쓰기에 기대고 있었다는 것**을 알아야 잡을 수 있어요.

#### SERIALIZABLE은 그것까지 봐요

![[DB-21_막는_두_방식.svg]]

- **MySQL**은 트랜잭션 안의 평범한 `SELECT`를 모두 **잠그는 조회**로 바꿔요. 둘 다 두 줄을 공유 잠금으로 붙잡고 있으니 상대의 `UPDATE`가 막히고, 서로를 기다리는 교착이 되어 한쪽이 쓰러져요.
- **PostgreSQL**은 누가 무엇을 읽었는지 적어 두다가, 커밋할 때 "하나씩 차례로 했다면 나올 수 없는 모양"이면 `40001`로 거절해요. 이 방법을 직렬화 가능 스냅샷 격리(SSI)라고 해요.

SERIALIZABLE을 쓰는 코드에는 **다시 시도하는 반복문이 반드시** 있어야 해요. 오류가 나는 것이 정상 동작이에요.

> [!quote]- 원본: REPEATABLE READ에서 0대가 되기까지
>
> **두 세션 실행 결과 21-10** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B18'`<br>→ 1 row affected |
> | 7 | `COMMIT`<br>→ 성공 |  |
> | 8 |  | `COMMIT`<br>→ 성공 |
> | 9 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **0** |  |

> [!quote]- 원본: SERIALIZABLE에서 1대가 남기까지 (두 제품)
>
> **두 세션 실행 결과 21-11** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 SERIALIZABLE
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 6 | → 대기 끝: 1 row affected |  |
> | 7 |  | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B18'`<br>→ **오류**: ERROR 1213 (40001): Deadlock found when trying to get lock; try restarting transaction |
> | 8 | `COMMIT`<br>→ 성공 |  |
> | 9 |  | `COMMIT`<br>→ 성공 |
> | 10 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **1** |  |
>
> **두 세션 실행 결과 21-11** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 SERIALIZABLE
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **2** |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B18'`<br>→ UPDATE 1 |
> | 7 | `COMMIT`<br>→ COMMIT |  |
> | 8 |  | `COMMIT`<br>→ **오류**: ERROR:  could not serialize access due to read/write dependencies among transactions (SQLSTATE 40001) |
> | 9 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **1** |  |

### 21.10 직접 돌려서 표를 만들었어요

다섯 대본을 네 격리 수준에서 모두 돌렸어요.

![[DB-21_직접_돌린_표.svg]]

표준과 다른 칸이에요.

| 칸 | 표준 | 관찰한 것 |
|---|---|---|
| PostgreSQL의 READ UNCOMMITTED, 더티 리드 | 허용 | 막혔어요. 실제로는 READ COMMITTED로 동작해요 |
| 두 제품의 REPEATABLE READ, 팬텀 | 허용 | 평범한 조회에서는 막혔어요. MySQL의 `FOR UPDATE` 조회에는 나타났어요 |
| REPEATABLE READ, 갱신 유실 | 이 이름으로 정하지 않음 | PostgreSQL은 오류로 막고, MySQL은 나타났어요 |

> [!note] 초록 칸을 읽는 방법
> "나타남"은 확실한 증거예요. 한 번이라도 일어났으니까요. 초록 칸은 **이 대본에서는** 안 일어났다는 뜻이에요. 모든 경우에 막힌다는 근거는 우리 실험이 아니라 공식 문서의 약속이에요. 없다는 것을 실험으로 증명할 수는 없어요.

> [!quote]- 원본: 다섯 대본의 결과 (`python3 _실습/tools/isolation_matrix.py`)
>
> ```text title="_실습/results/isolation_matrix.txt"
> MySQL 8.4.13
> 격리 수준          더티 리드    반복 불가능 읽기   팬텀                갱신 유실           쓰기 편향
> READ UNCOMMITTED   나타남       나타남             나타남              나타남              나타남
> READ COMMITTED     막힘         나타남             나타남              나타남              나타남
> REPEATABLE READ    막힘         막힘               막힘                나타남              나타남
> SERIALIZABLE       막힘         막힘(상대가 대기)  막힘(상대가 대기)   막힘(교착 오류)     막힘(교착 오류)
> 
> PostgreSQL 17.12
> 격리 수준          더티 리드    반복 불가능 읽기   팬텀                갱신 유실           쓰기 편향
> READ UNCOMMITTED   막힘         나타남             나타남              나타남              나타남
> READ COMMITTED     막힘         나타남             나타남              나타남              나타남
> REPEATABLE READ    막힘         막힘               막힘                막힘(40001 오류)    나타남
> SERIALIZABLE       막힘         막힘               막힘                막힘(40001 오류)    막힘(40001 오류)
> ```

> [!note]- 더 깊이: 왜 표준의 표에는 갱신 유실이 없나요?
>
> 1995년에 나온 논문 〈A Critique of ANSI SQL Isolation Levels〉가 표준의 정의로는 모자란다며 갱신 유실과 쓰기 편향을 따로 정의했어요. 같은 "REPEATABLE READ"라는 이름 아래 두 제품이 다르게 움직이는 배경이에요.

### 21.11 격리 수준을 쓰는 자리가 정반대예요

![[DB-21_쓰는_자리.svg]]

PostgreSQL에서 앞에 쓰면 바로 다음 `SHOW`가 여전히 `read committed`예요. 경고를 안 보는 코드라면 SERIALIZABLE로 돌고 있다고 착각해요. MySQL은 트랜잭션 안에서 바꾸려 하면 오류를 내요.

| 하고 싶은 일 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 다음 트랜잭션 하나만 | `SET TRANSACTION ISOLATION LEVEL …` 뒤 `BEGIN` | `BEGIN ISOLATION LEVEL …` |
| 이 연결의 모든 트랜잭션 | `SET SESSION TRANSACTION ISOLATION LEVEL …` | `SET SESSION CHARACTERISTICS AS TRANSACTION ISOLATION LEVEL …` |
| 지금 값 확인 | `SELECT @@transaction_isolation` (연결의 기본값) | `SHOW transaction_isolation` (지금 트랜잭션의 값) |

**커넥션 풀을 쓴다면 연결 전체의 설정을 바꾸지 마세요.** 바꾼 채로 돌려주면 다음 요청이 그 설정으로 일하게 돼요. 스프링에서는 `@Transactional(isolation = Isolation.REPEATABLE_READ)`처럼 트랜잭션 단위로 지정하면 끝날 때 원래대로 돌려놔요.

> [!quote]- SQL과 결과: MySQL에서 앞에 쓰기, 안에서 쓰기
>
> ```sql
> -- [21-16] MySQL (승인 DB) (오류 예상)
> SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
> BEGIN;
> SELECT COUNT(*) AS bikes FROM bike;
> SELECT trx_isolation_level FROM information_schema.innodb_trx
> WHERE trx_mysql_thread_id = CONNECTION_ID();
> SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
> COMMIT;
> ```
>
> **실행 결과 21-16** · MySQL 8.4.13에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > SET TRANSACTION ISOLATION LEVEL SERIALIZABLE
> Query OK, 0 rows affected
>
> > BEGIN
> Query OK, 0 rows affected
> ```
>
> | bikes |
> |---:|
> | 3 |
>
> | trx_isolation_level |
> |---|
> | SERIALIZABLE |
>
> ```text
> > SET TRANSACTION ISOLATION LEVEL READ COMMITTED
> ERROR 1568 (25001): Transaction characteristics can't be changed while a
>     transaction is in progress
>
> > COMMIT
> Query OK, 0 rows affected
> ```

> [!quote]- SQL과 결과: PostgreSQL에서 앞에 쓰기, 안에서 쓰기
>
> ```sql
> -- [21-17] PostgreSQL (승인 DB) (오류 예상)
> SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
> BEGIN;
> SHOW transaction_isolation;
> SET TRANSACTION ISOLATION LEVEL SERIALIZABLE;
> SHOW transaction_isolation;
> SELECT COUNT(*) AS bikes FROM bike;
> SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
> ROLLBACK;
> ```
>
> **실행 결과 21-17** · PostgreSQL 17.12에서 직접 실행 <!--옵션 전부-->
>
> ```text
> > SET TRANSACTION ISOLATION LEVEL SERIALIZABLE
> SET
> WARNING:  SET TRANSACTION can only be used in transaction blocks
>
> > BEGIN
> BEGIN
> ```
>
> | transaction_isolation |
> |---|
> | read committed |
>
> ```text
> > SET TRANSACTION ISOLATION LEVEL SERIALIZABLE
> SET
> ```
>
> | transaction_isolation |
> |---|
> | serializable |
>
> | bikes |
> |---:|
> | 3 |
>
> ```text
> > SET TRANSACTION ISOLATION LEVEL READ COMMITTED
> ERROR:  SET TRANSACTION ISOLATION LEVEL must be called before any query
> (SQLSTATE 25001)
>
> > ROLLBACK
> ROLLBACK
> ```

#### 정산 화면은 같은 시점으로 묶어서 고쳐요

보고서처럼 **여러 문장이 같은 시점을 봐야** 하면 REPEATABLE READ의 읽기 전용 트랜잭션으로 묶어요. 결제 합계가 3,700원에서 2,200원으로 바뀌고, 미수금 1,900원이 맞게 나와요.

**SQL: 같은 시점으로 묶어 읽기 (PostgreSQL)**

```sql
-- (발췌)
BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY;
SELECT SUM(fee_krw) FROM rental
WHERE tenant_id = 'A' AND ride_state = 'CLOSED';          -- 4100
SELECT SUM(amount_krw) FROM payment_attempt
WHERE tenant_id = 'A' AND pay_state = 'CAPTURED';         -- 2200
COMMIT;
```

두 합계를 **한 문장**으로 구하는 방법도 있어요. READ COMMITTED에서도 문장 하나는 사진 한 장으로 읽으니 어긋나지 않아요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-14** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN ISOLATION LEVEL REPEATABLE READ READ ONLY`<br>→ BEGIN |
> | 2 |  | `SELECT SUM(fee_krw) FROM rental WHERE tenant_id='A' AND ride_state='CLOSED'`<br>→ **4100** |
> | 3 | `BEGIN`<br>→ BEGIN |  |
> | 4 | `INSERT INTO rental VALUES ('A','R90','S1','U5','2026-05-19 01:00:00','CLOSED',1500)`<br>→ INSERT 0 1 |  |
> | 5 | `INSERT INTO payment_attempt VALUES ('A','P90','R90','CAPTURED',1500)`<br>→ INSERT 0 1 |  |
> | 6 | `COMMIT`<br>→ COMMIT |  |
> | 7 |  | `SELECT SUM(amount_krw) FROM payment_attempt WHERE tenant_id='A' AND pay_state='CAPTURED'`<br>→ **2200** |
> | 8 |  | `COMMIT`<br>→ COMMIT |

### 21.12 틀려 보기: 조회는 7이라는데 `UPDATE`는 0행

MySQL의 기본 설정에서 신입 개발자가 가장 당황하는 장면이에요. 버전이 7인 것을 확인하고 `version_no = 7`인 줄을 바꾸려 했는데 0행이에요. 다시 봐도 여전히 7이에요.

![[DB-21_사진과_진짜_줄.svg]]

여기서 "7이 맞는데 왜 안 바뀌지?" 하고 조건을 빼 버리면 **남의 승인을 덮어써요.** 0행은 버그가 아니라 "네가 본 것은 이미 낡았다"는 답이에요.

되돌리고, 새 트랜잭션에서 다시 읽으세요. 같은 트랜잭션 안에서 다시 읽는 것은 소용이 없어요. 사진이 그대로니까요. PostgreSQL은 이 `UPDATE`에서 0행 대신 `40001` 오류를 내요(직접 실행).

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 21-12** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 |  | `BEGIN`<br>→ 성공 |
> | 2 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 3 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 5 |  | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7`<br>→ 0 rows affected |
> | 6 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 7 |  | `ROLLBACK`<br>→ 성공 |

### 21.13 실무로 넓히기

- **무엇을 고를까.** 대부분의 화면은 제품 기본값에 조건부 `UPDATE`와 유니크 제약을 더하면 충분해요. 격리 수준을 올리는 것은 마지막 수단에 가까워요.

| 하는 일 | 권하는 방법 | 까닭 |
|---|---|---|
| 한 줄의 상태나 수량 바꾸기 | 기본값 + 조건부 `UPDATE` | 깨어난 뒤 최신 값과 조건을 다시 봐요 |
| 여러 문장으로 만드는 보고서, 내보내기 | REPEATABLE READ + 읽기 전용 | 모든 숫자가 같은 시점이에요 |
| 여러 줄을 보고 판단하는 규칙 | 판단에 쓴 줄을 잠그기([[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]]), 또는 SERIALIZABLE + 재시도 | 쓰기 편향은 줄 하나를 지켜서는 못 막아요 |

- **긴 내보내기는 사진값을 내요.** 한 트랜잭션으로 읽는 동안 옛 버전을 못 치워요. 몇 시간씩 걸린다면 복제본에서 하거나([[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]) 나눠서 해요.
- **`@Transactional(readOnly = true)`는 격리 수준이 아니에요.** 쓰기를 막는 표시일 뿐이라, PostgreSQL에서 두 조회를 같은 시점으로 맞추려면 격리 수준도 함께 지정해야 해요.
- **재시도할 오류를 골라내세요.** "처음부터 다시 하면 되는" 오류의 코드예요.

| 상황 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 직렬화 실패 | (따로 없음. 교착으로 나타나요) | SQLSTATE `40001` |
| 교착 | 오류 1213, SQLSTATE `40001` | SQLSTATE `40P01` |

**자바: 문장 하나가 아니라 트랜잭션 전체를 다시 실행하기**

```java
// (의사코드)
for (int attempt = 1; ; attempt++) {
    try { return inTransaction(con -> approve(con, request)); }
    catch (SQLException e) {
        boolean retryable = "40001".equals(e.getSQLState())
                || "40P01".equals(e.getSQLState());
        if (!retryable || attempt == 3) throw e;
        // 조금씩, 서로 다르게 쉬어요
        Thread.sleep(20L * attempt + random.nextInt(20));
    }
}
```

### 21.14 직접 해 보기

- **두 조회에 무엇이 보이나요?** 자전거의 버전은 7이에요. B가 `BEGIN`을 하고, A가 8로 바꿔 커밋하고, B가 읽어요. A가 9로 바꿔 커밋하고, B가 또 읽어요. B의 두 조회를 READ COMMITTED와 REPEATABLE READ로 나눠 적으세요.
- **SERIALIZABLE 없이 한 대 남기기.** "한 대는 남긴다"를 지키는 대본을 쓰세요. `SELECT … FOR UPDATE`를 어디에 넣을지 정하고, 두 번째 사람에게 무엇이 보이는지 예측하세요.
- **맞는 말인가요?** "우리는 MySQL을 REPEATABLE READ로 쓰니까 같은 쿠폰이 두 번 차감될 걱정은 없어요." 근거와 함께 판단하세요.

> [!success]- 해설: READ COMMITTED는 8과 9, REPEATABLE READ는 8과 8
> READ COMMITTED는 문장마다 사진을 새로 찍어요. REPEATABLE READ는 **첫 조회**에 찍은 사진을 계속 봐요. `BEGIN`보다 나중에 저장된 8이 첫 조회에 보이니 7은 어느 쪽에도 안 나와요. 7과 7이라고 적었다면 사진이 `BEGIN`에 찍힌다고 생각한 거예요.

> [!success]- 해설: 세기 전에 잠그면 두 번째 사람은 B18만 받아요
> 세는 줄을 **세기 전에** 잠가요. 집계 함수와 `FOR UPDATE`는 PostgreSQL에서 함께 쓸 수 없으니 줄을 받아서 앱이 세요.
>
> B는 A가 끝날 때까지 기다렸다가 B18 하나만 받아요. 한 대뿐이니 규칙에 따라 포기하고 되돌려요. 1대가 남았어요. PostgreSQL의 기본 수준에서도 B는 기다렸다가 B18만 받았어요(직접 실행). 기다린 뒤에 최신 상태로 조건을 다시 확인하기 때문이에요.
>
> **두 세션 실행 결과 21-15** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT bike_id FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE' ORDER BY bike_id FOR UPDATE`<br>→ (bike_id)<br>B17<br>B18 |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT bike_id FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE' ORDER BY bike_id FOR UPDATE`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | → 대기 끝: **B18** |
> | 8 |  | `ROLLBACK`<br>→ 성공 |
> | 9 | `SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'`<br>→ **1** |  |

> [!success]- 해설: 틀려요. MySQL의 REPEATABLE READ는 덮어쓰기를 막지 않아요
> **읽기**가 반복된다는 약속이지, 읽은 값으로 계산해 덮어쓰는 것을 막아 주지 않아요. 같은 이름이라도 PostgreSQL은 오류로 막아요. 안전하게 해 주는 것은 격리 수준이 아니라 `SET remaining = remaining - 1 WHERE … AND remaining >= 1`이에요.

**맞았는지 판정하는 법.** 현상의 이름을 듣고 두 세션의 순서를 그릴 수 있고, "어느 제품의 어느 수준에서"를 붙여 말할 수 있으면 돼요.

### 21.15 복습하고 넘어가기

**핵심 세 문장**

1. 격리 수준은 "어느 시점의 데이터를 보느냐"의 약속이에요. READ COMMITTED는 문장마다, REPEATABLE READ는 트랜잭션의 첫 읽기에 사진을 찍어요.
2. MVCC는 옛 버전을 남겨 두어 읽기와 쓰기가 서로 기다리지 않게 해요. 대신 옛 버전을 치우는 일이 생겨요.
3. 같은 이름의 수준이라도 제품마다 막아 주는 것이 달라요. 갱신 유실은 조건부 `UPDATE`로, 여러 줄을 보고 판단하는 규칙은 잠금이나 SERIALIZABLE로 지켜요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "표준의 표대로 REPEATABLE READ에서는 팬텀이 생긴다" | 두 제품 모두 평범한 조회에서는 안 생겨요. MySQL의 잠금 조회에서는 새 줄이 보여요 |
| "격리 수준을 올리면 갱신 유실이 사라진다" | MySQL의 REPEATABLE READ에서는 그대로 생겨요 |
| "SERIALIZABLE은 한 번에 하나씩 실행한다" | 동시에 실행하고, 결과가 차례로 한 것과 같도록 막거나 거절해요 |
| "스냅샷은 `BEGIN`할 때 찍힌다" | 그 뒤의 첫 읽기에 찍혀요 |

**면접 질문.** "MVCC가 무엇이고, READ COMMITTED와 REPEATABLE READ에서 어떻게 다르게 쓰이나요?" 이어지는 질문: "REPEATABLE READ인데도 갱신 유실이 생길 수 있나요?" 모범 답변은 [[DB_면접_문제집#면접 21. MVCC가 무엇이고, READ COMMITTED와 REPEATABLE READ에서 어떻게 다르게 쓰이나요?|면접 21]]에 있어요.

**근거.** MySQL은 8.4 [Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html), [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html), [InnoDB Multi-Versioning](https://dev.mysql.com/doc/refman/8.4/en/innodb-multi-versioning.html), [Phantom Rows](https://dev.mysql.com/doc/refman/8.4/en/innodb-next-key-locking.html), [SET TRANSACTION](https://dev.mysql.com/doc/refman/8.4/en/set-transaction.html)을, PostgreSQL은 17 [Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [Introduction to MVCC](https://www.postgresql.org/docs/17/mvcc-intro.html), [System Columns](https://www.postgresql.org/docs/17/ddl-system-columns.html), [Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html), [SET TRANSACTION](https://www.postgresql.org/docs/17/sql-set-transaction.html)을 확인했어요. 표준의 표는 표준 문서가 유료라서 PostgreSQL 문서의 요약(Table 13.1)을 옮겼어요. 갱신 유실과 쓰기 편향의 정의는 Berenson 외 [A Critique of ANSI SQL Isolation Levels](https://arxiv.org/abs/cs/0701157)를 봤어요. 관찰 결과는 모두 이 장의 대본을 직접 실행한 것이에요.

**다음 장으로.** B가 기다리는 장면이 몇 번 나왔어요. 무엇을 기다린 걸까요? MySQL의 SERIALIZABLE에서는 왜 기다림이 아니라 교착이 됐을까요? [[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]에서 줄을 붙잡는 잠금을 직접 들여다봐요.

---

## 22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?

**대기는 앞사람이 끝나면 풀리는 줄이고, 교착은 서로를 기다려서 저절로는 풀리지 않는 고리예요. 대기는 앞사람을 빨리 끝내서, 교착은 잡는 순서를 맞춰서 고쳐요.**

![[DB-22_줄과_고리.svg]]

- 잠금은 문장이 아니라 **트랜잭션이 끝날 때** 풀려요.
- 여러 줄을 바꿀 때는 모두가 **같은 순서로** 잡아요.
- MySQL에서 인덱스 없이 `UPDATE`하면 **읽고 지나간 줄까지** 잠가요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]]의 스냅샷과 갱신 유실, [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]의 인덱스 |
| 끝나면 할 수 있는 일 | 누가 누구를 막고 있는지 조회로 찾고, 교착을 재현한 뒤 잠그는 순서를 바꿔 없애요 |
| 새로 나오는 말 | 공유 잠금, 배타 잠금, 갭 잠금, 넥스트 키 잠금, 교착 상태, 낙관적 잠금, 비관적 잠금 |

### 22.1 줄 서기와 막다른 골목은 고치는 법이 달라요

화장실이 하나예요. 앞사람이 나올 때까지 기다리는 것은 **대기**예요. 한 사람은 안에서 "휴지를 주면 나갈게", 휴지를 가진 사람은 문 앞에서 "나오면 줄게"라고 한다면 둘 다 영원히 기다려요. 이것이 **교착 상태**(deadlock)예요.

| | 잠금 대기 | 교착 상태 |
|---|---|---|
| 모양 | 한 방향으로 줄을 서요 | 서로를 기다려서 고리가 돼요 |
| 가만히 두면 | 앞사람이 끝나면 풀려요 | 영원히 안 풀려요 |
| 데이터베이스가 하는 일 | 정해 둔 시간까지 기다리게 해요 | 고리를 찾아 한쪽을 실패시켜요 |
| 원인 | 누군가 잠금을 **오래** 쥐고 있어요 | 잠그는 **순서**가 서로 달라요 |
| 고치는 방향 | 트랜잭션을 짧게, 한도를 정하기 | 순서를 맞추기, 실패하면 처음부터 다시 |

비유와 다른 점은, 데이터베이스에는 심판이 있어서 막다른 골목을 알아서 끊어 준다는 거예요.

### 22.2 바꾸는 문장이 잠그고, 커밋이 풀어요

A가 B17을 잠근 동안 B가 같은 줄을 읽고, 바꿔 봤어요.

![[DB-22_커밋까지_잠겨요.svg]]

- **평범한 `SELECT`는 줄을 잠그지도, 기다리지도 않아요.** 스냅샷을 읽으니까요([[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]). MySQL의 SERIALIZABLE만 예외예요.
- **`UPDATE`, `DELETE`, `SELECT … FOR UPDATE`는 줄을 잠가요.** 같은 줄을 잠그려는 다른 세션은 기다려요.
- **`UPDATE`가 1밀리초에 끝났어도** 커밋이 10초 뒤면 10초 동안 잠겨 있어요.

> [!quote]- 원본: 두 세션이 주고받은 SQL (C는 관리자 창)
>
> **두 세션 실행 결과 22-01** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE`<br>→ **7** |  |  |
> | 3 |  | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ **7** |  |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 5 |  |  | `SELECT waiting_pid, blocking_pid, locked_index, waiting_lock_mode FROM sys.innodb_lock_waits`<br>→ (waiting_pid, blocking_pid, locked_index, waiting_lock_mode)<br>580, 579, PRIMARY, X,REC_NOT_GAP |
> | 6 | `COMMIT`<br>→ 성공 |  |  |
> | 7 |  | → 대기 끝: 1 row affected |  |
>
> **두 세션 실행 결과 22-01** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |  |
> | 2 | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE`<br>→ **7** |  |  |
> | 3 |  | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ **7** |  |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 5 |  |  | `SELECT pid AS waiting_pid, pg_blocking_pids(pid) AS blocking_pids, wait_event_type, left(query, 40) AS query FROM pg_stat_activity WHERE cardinality(pg_blocking_pids(pid)) > 0`<br>→ (waiting_pid, blocking_pids, wait_event_type, query)<br>2036, {2035}, Lock, UPDATE bike SET bike_state='HELD' WHERE  |
> | 6 | `COMMIT`<br>→ COMMIT |  |  |
> | 7 |  | → 대기 끝: UPDATE 1 |  |

#### 함께 쥘 수 있는 잠금, 혼자만 쥐는 잠금

- **공유 잠금**(shared lock)은 "읽는 동안 아무도 못 바꾸게 해 줘"예요. `FOR SHARE`가 걸어요.
- **배타 잠금**(exclusive lock)은 "내가 바꿀 테니 아무도 잡지 마"예요. `FOR UPDATE`와 `UPDATE`가 걸어요.

| 내가 요청 \ 남이 쥔 것 | 공유 | 배타 |
|---|---|---|
| 공유 | 함께 쥐어요 | 기다려요 |
| 배타 | 기다려요 | 기다려요 |

**정확히 말하면** PostgreSQL의 줄 잠금은 네 단계예요. 외래키를 확인할 때는 가장 약한 `FOR KEY SHARE`를 쓰고, 키가 아닌 열을 바꾸는 `UPDATE`는 `FOR NO KEY UPDATE`를 써서 둘이 부딪히지 않아요. 이 차이가 외래키 교착에서 큰 결과를 만들어요([[#22.8 순서를 맞추면 사라져요|22.8절]]).

> [!quote]- 원본: 둘이 공유 잠금을 쥔 뒤 한쪽이 바꾸기 (PostgreSQL도 같은 결과)
>
> **두 세션 실행 결과 22-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR SHARE`<br>→ **7** |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR SHARE`<br>→ **7** |
> | 5 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | → 대기 끝: 1 row affected |
> | 8 |  | `ROLLBACK`<br>→ 성공 |

### 22.3 막고 있는 연결부터 찾아요

화면이 멈췄다는 신고를 받으면 재시작부터 하지 마세요. **재시작하면 범인이 사라져요.**

**SQL: 누가 누구를 막고 있나 (MySQL)**

```sql
-- (발췌)
SELECT waiting_pid, blocking_pid, locked_index, waiting_lock_mode
FROM sys.innodb_lock_waits;
```

**SQL: 누가 누구를 막고 있나 (PostgreSQL)**

```sql
-- (발췌)
SELECT pid AS waiting_pid, pg_blocking_pids(pid) AS blocking_pids,
       wait_event_type, left(query, 40) AS query
FROM pg_stat_activity
WHERE cardinality(pg_blocking_pids(pid)) > 0;
```

A가 B17을 쥔 동안 관리자 창에서 물으면, B의 연결 번호가 `waiting_pid`에, A의 번호가 `blocking_pid`(PostgreSQL은 `blocking_pids`)에 나와요.

| 알고 싶은 것 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 누가 누구를 기다리나 | `sys.innodb_lock_waits` | `pg_stat_activity`와 `pg_blocking_pids(pid)` |
| 어떤 잠금이 걸려 있나 | `performance_schema.data_locks` | `pg_locks` |
| 열려 있는 트랜잭션 | `information_schema.innodb_trx` | `pg_stat_activity`의 `xact_start` |
| 막는 연결을 끊기 | `KILL 번호` | `pg_terminate_backend(번호)` |

막는 쪽을 끊으면 그 트랜잭션은 되돌려져요. 무엇을 하던 연결인지 확인하고 끊으세요.

### 22.4 기다릴 시간은 우리가 정해요

기본값이 두 제품에서 크게 달라요. 사람은 50초를 기다려 주지 않아요.

| | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 줄 잠금을 기다리는 기본 시간 | **50초** 뒤 포기 | **한도 없음** |
| 설정 이름 | `innodb_lock_wait_timeout` | `lock_timeout`(0은 끔) |

1초로 줄이고, B18을 바꾼 뒤 잠긴 B17을 기다려 봤어요.

![[DB-22_한도가_지난_뒤.svg]]

MySQL은 실패한 문장만 되돌리니 여기서 `COMMIT`하면 **B18만 저장돼요.** 두 제품에서 똑같이 안전한 규칙은 하나예요. **시간 초과가 나면 되돌리고, 다시 한다면 처음부터 해요.**

> [!quote]- 원본: 1초만 기다리게 하고 실패하기
>
> **두 세션 실행 결과 22-04** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 |  | `SET SESSION innodb_lock_wait_timeout = 1`<br>→ 성공 |
> | 4 |  | `BEGIN`<br>→ 성공 |
> | 5 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ 1 row affected |
> | 6 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 |  | → 대기 끝: **오류**: ERROR 1205 (HY000): Lock wait timeout exceeded; try restarting transaction |
> | 8 |  | `SELECT bike_id, bike_state FROM bike WHERE tenant_id='A' ORDER BY bike_id`<br>→ (bike_id, bike_state)<br>B17, AVAILABLE<br>B18, HELD |
> | 9 |  | `ROLLBACK`<br>→ 성공 |
> | 10 | `ROLLBACK`<br>→ 성공 |  |
>
> **두 세션 실행 결과 22-04** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 3 |  | `SET lock_timeout = '1s'`<br>→ SET |
> | 4 |  | `BEGIN`<br>→ BEGIN |
> | 5 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ UPDATE 1 |
> | 6 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 |  | → 대기 끝: **오류**: ERROR:  canceling statement due to lock timeout (SQLSTATE 55P03) |
> | 8 |  | `SELECT bike_id, bike_state FROM bike WHERE tenant_id='A' ORDER BY bike_id`<br>→ **오류**: ERROR:  current transaction is aborted, commands ignored until end of transaction block (SQLSTATE 25P02) |
> | 9 |  | `ROLLBACK`<br>→ ROLLBACK |
> | 10 | `ROLLBACK`<br>→ ROLLBACK |  |

#### 아예 안 기다리는 방법도 있어요

![[DB-22_안_기다리는_법.svg]]

- **`NOWAIT`는** "다른 분이 처리 중이에요"라고 바로 답할 때 써요. 오류 코드는 MySQL이 3572, PostgreSQL이 `55P03`이에요.
- **`SKIP LOCKED`는** 여러 일꾼이 일감을 하나씩 집어 가는 작업 대기열에 알맞아요. 결과에 빠진 줄이 있으니 통계나 정확한 목록에는 쓰면 안 돼요.

**SQL: 잠긴 줄을 건너뛰고 한 대 받기**

```sql
-- (발췌)
SELECT bike_id FROM bike
WHERE tenant_id = 'A' AND bike_state = 'AVAILABLE'
ORDER BY bike_id LIMIT 1
FOR UPDATE SKIP LOCKED;
-- 바로 오류를 받고 싶으면 마지막 줄을 FOR UPDATE NOWAIT로 써요
```

> [!quote]- 원본: 잠긴 줄 앞에서 두 방법 써 보기 (PostgreSQL도 같은 줄을 받음)
>
> **두 세션 실행 결과 22-03** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT bike_id FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE`<br>→ **B17** |  |
> | 3 |  | `SELECT bike_id FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE NOWAIT`<br>→ **오류**: ERROR 3572 (HY000): Statement aborted because lock(s) could not be acquired immediately and NOWAIT is set. |
> | 4 |  | `SELECT bike_id FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE' ORDER BY bike_id LIMIT 1 FOR UPDATE SKIP LOCKED`<br>→ **B18** |
> | 5 | `COMMIT`<br>→ 성공 |  |

### 22.5 InnoDB는 지나간 줄을 모두 잠가요

A가 `HELD`인 자전거의 버전을 올리려는데, 그런 자전거가 없어서 **0행**이 바뀌었어요. 그사이 B는 아무 상관 없는 B 지역의 자전거를 빌리려 해요.

![[DB-22_지나간_줄을_모두.svg]]

`bike_state`에 인덱스가 없어서 InnoDB는 처음부터 끝까지 읽었어요. REPEATABLE READ에서는 **조건에 맞는지와 상관없이 읽으며 지나간 것을 모두** 잠가요. "끝"은 마지막 줄 뒤의 자리예요.

- **PostgreSQL**은 조건에 맞는 줄만 잠가요.
- **MySQL도 READ COMMITTED로 낮추면** 맞지 않는 줄의 잠금을 바로 풀어 줘서 B가 막히지 않았어요(직접 실행).

그래서 InnoDB에서 `UPDATE`와 `DELETE`의 `WHERE`에 쓸 인덱스는 **속도 문제이기 전에 잠금 문제**예요. 느린 조회는 혼자 느리지만, 인덱스 없는 `UPDATE`는 모두를 세워요.

**SQL: 한 줄도 안 바꾸고 모두를 막은 문장**

```sql
-- (발췌)
UPDATE bike SET version_no = version_no + 1 WHERE bike_state = 'HELD';
```

> [!quote]- 원본: 두 세션이 주고받은 SQL과 걸린 잠금의 목록
>
> **두 세션 실행 결과 22-05** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `UPDATE bike SET version_no = version_no + 1 WHERE bike_state = 'HELD'`<br>→ 0 rows affected |  |  |
> | 3 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='B' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 4 |  |  | `SELECT index_name, lock_mode, lock_data FROM performance_schema.data_locks WHERE object_name='bike' AND lock_type='RECORD' AND lock_status='GRANTED'`<br>→ (index_name, lock_mode, lock_data)<br>PRIMARY, X, supremum pseudo-record<br>PRIMARY, X, 'B', 'B17'<br>PRIMARY, X, 'A', 'B18'<br>PRIMARY, X, 'A', 'B17' |
> | 5 | `COMMIT`<br>→ 성공 |  |  |
> | 6 |  | → 대기 끝: 1 row affected |  |
>
> **두 세션 실행 결과 22-05** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE bike SET version_no = version_no + 1 WHERE bike_state = 'HELD'`<br>→ UPDATE 0 |  |
> | 3 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='B' AND bike_id='B17'`<br>→ UPDATE 1 |
> | 4 | `COMMIT`<br>→ COMMIT |  |

#### 빈틈도 잠가요

있지도 않은 승인 `AP005`를 잠갔더니, B가 전혀 다른 번호 `AP001`을 넣지 못했어요.

![[DB-22_빈틈_잠금.svg]]

줄이 들어올 수 있는 빈틈을 잠그는 것을 **갭 잠금**(gap lock), 줄과 그 앞의 빈틈을 함께 잠그는 것을 **넥스트 키 잠금**(next-key lock)이라고 해요. 지금은 테이블이 비어 있어서 빈틈이 테이블 전체였어요.

**왜 이런 일을 할까요?** 팬텀 때문이에요. "이 조건에 맞는 줄은 없다"고 확인한 뒤 일하는 동안 누가 새 줄을 끼워 넣으면 확인이 헛일이 되니, 끼어들 자리까지 막아요.

PostgreSQL의 줄 잠금은 없는 줄을 잠그지 못해서 B의 `INSERT`가 바로 들어갔어요(직접 실행). 대신 그 규칙은 유니크 제약이나 SERIALIZABLE로 지켜야 해요.

| | MySQL REPEATABLE READ | MySQL READ COMMITTED | PostgreSQL |
|---|---|---|---|
| 유니크 인덱스로 한 줄을 찾음 | 그 줄만 | 그 줄만 | 그 줄만 |
| 범위나 유니크가 아닌 조건 | 지나간 줄과 앞의 빈틈 | 맞는 줄만 | 맞는 줄만 |
| 없는 줄을 찾음 | 들어올 빈틈 | 잠그지 않음 | 잠그지 않음 |

**"없으면 넣기"를 `SELECT … FOR UPDATE`로 하지 마세요.** 갭 잠금끼리는 부딪히지 않아서, MySQL에서는 둘이 같은 빈틈을 함께 쥐고 그다음 `INSERT`에서 교착이 돼요(직접 실행). 유니크 제약에 맡기고 그냥 넣으세요([[#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]).

**정확히 말하면** MySQL은 READ COMMITTED에서도 외래키와 중복 키를 확인할 때는 갭 잠금을 써요.

> [!quote]- 원본: 두 세션이 주고받은 SQL과 걸린 잠금의 목록
>
> **두 세션 실행 결과 22-06** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT approval_id FROM approval WHERE tenant_id='A' AND approval_id='AP005' FOR UPDATE`<br>→ 0행 |  |  |
> | 3 |  | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ ⏳ 잠금 대기 시작 |  |
> | 4 |  |  | `SELECT index_name, lock_mode, lock_data FROM performance_schema.data_locks WHERE object_name='approval' AND lock_type='RECORD' AND lock_status='GRANTED'`<br>→ (index_name, lock_mode, lock_data)<br>PRIMARY, X, supremum pseudo-record |
> | 5 | `COMMIT`<br>→ 성공 |  |  |
> | 6 |  | → 대기 끝: 1 row affected |  |

### 22.6 테이블을 잠그는 것들도 있어요

테이블 단위의 잠금은 대개 구조를 바꾸는 문장과 만났을 때 문제가 돼요.

| | 평소의 조회와 변경 | 구조를 바꾸는 `ALTER TABLE` |
|---|---|---|
| MySQL | 메타데이터 잠금을 공유로 잡아요. 줄을 잠글 때는 테이블에 의도 잠금(intention lock)도 표시해요 | 메타데이터 잠금을 배타로 잡는 순간이 있어요 |
| PostgreSQL | 조회는 `ACCESS SHARE`, 변경은 `ROW EXCLUSIVE` | 많은 경우 `ACCESS EXCLUSIVE`라서 **조회까지** 막아요 |

조회가 들어 있는 트랜잭션이 열려 있으면 `ALTER TABLE`이 기다리고, **그 뒤에 온 조회들까지 줄줄이** 기다려요. [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]에서 재현해요.

### 22.7 교착은 반대 순서로 잡을 때 생겨요

점검 담당 A는 B17을 먼저 잡고 B18을 잡아요. 담당 B는 거꾸로예요.

![[DB-22_반대_순서.svg]]

누가 누구를 기다리는지 화살표로 그린 것을 **대기 그래프**(wait-for graph)라고 해요. 화살표를 따라가다 제자리로 돌아오면 교착이에요. 데이터베이스는 이 고리를 찾아 한쪽을 **희생자**로 골라 되돌리고, 다른 쪽을 보내 줘요.

| | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 언제 찾나요 | 기다리기 시작할 때 바로 | 1초 기다려 본 뒤(`deadlock_timeout`) |
| 누가 지나요 | 바꾼 줄이 적은 쪽을 고르려 해요 | 예측하기 어려우니 기대지 말라고 문서에 적혀 있어요 |
| 오류 코드 | 1213, SQLSTATE `40001` | SQLSTATE `40P01` |

- **누가 질지 정해 놓은 코드를 쓰지 마세요.** 같은 대본인데 두 제품의 희생자가 달랐어요.
- **다시 할 때는 처음의 `BEGIN`부터** 해요. 진 쪽은 트랜잭션 전체가 되돌려져요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 22-07** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ 1 row affected |
> | 5 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 6 | → 대기 끝: 1 row affected |  |
> | 7 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ **오류**: ERROR 1213 (40001): Deadlock found when trying to get lock; try restarting transaction |
> | 8 | `COMMIT`<br>→ 성공 |  |
> | 9 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 22-07** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ UPDATE 1 |
> | 5 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | → 대기 끝: **오류**: ERROR:  deadlock detected (SQLSTATE 40P01) |  |
> | 8 |  | → 대기 끝: UPDATE 1 |
> | 9 | `COMMIT`<br>→ ROLLBACK |  |
> | 10 |  | `COMMIT`<br>→ COMMIT |

#### 범인은 기록에서 찾아요

교착은 순식간에 끝나서 조회로는 못 잡아요. 대신 두 제품이 기록을 남겨요. MySQL의 보고서에서는 **두 트랜잭션이 각각 실행하던 문장, 쥔 잠금, 기다리는 잠금**과 마지막 줄의 "누구를 되돌렸는지"를 찾으면 돼요.

```text
-- (발췌)
UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'
UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'
*** WE ROLL BACK TRANSACTION (2)
```

두 문장이 `B18`과 `B17`로 엇갈려 있으니 순서 문제예요.

`SHOW ENGINE INNODB STATUS`는 **마지막 한 건**만 보여 줘요. 자주 생기면 `innodb_print_all_deadlocks`를 켜서 오류 로그에 모두 남겨요. PostgreSQL은 서버 로그에 두 문장을 함께 적어 줘요.

> [!quote]- 원본: 두 제품의 교착 보고서 (`python3 _실습/tools/deadlock_report.py`)
>
> ```text title="_실습/results/deadlock_report.txt"
> MySQL 8.4.13
> ERROR 1213 (40001): Deadlock found when trying to get lock; try restarting transaction
> 
> 2026-12-23 13:07:22 140404578031168
> *** (1) TRANSACTION:
> TRANSACTION 24023, ACTIVE 0 sec starting index read
> UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'
> *** (1) HOLDS THE LOCK(S):
> RECORD LOCKS space id 366 page no 4 n bits 128 index PRIMARY of table `dbbike`.`bike` trx id 24023 lock_mode X locks rec but not gap
> *** (1) WAITING FOR THIS LOCK TO BE GRANTED:
> RECORD LOCKS space id 366 page no 4 n bits 128 index PRIMARY of table `dbbike`.`bike` trx id 24023 lock_mode X locks rec but not gap waiting
> *** (2) TRANSACTION:
> TRANSACTION 24024, ACTIVE 0 sec starting index read
> UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'
> *** (2) HOLDS THE LOCK(S):
> RECORD LOCKS space id 366 page no 4 n bits 128 index PRIMARY of table `dbbike`.`bike` trx id 24024 lock_mode X locks rec but not gap
> *** (2) WAITING FOR THIS LOCK TO BE GRANTED:
> RECORD LOCKS space id 366 page no 4 n bits 128 index PRIMARY of table `dbbike`.`bike` trx id 24024 lock_mode X locks rec but not gap waiting
> *** WE ROLL BACK TRANSACTION (2)
> 
> PostgreSQL 17.12
> ERROR:  deadlock detected
> DETAIL:  Process 2031 waits for ShareLock on transaction 13663; blocked by process 2032.
> Process 2032 waits for ShareLock on transaction 13662; blocked by process 2031.
> HINT:  See server log for query details.
> (SQLSTATE 40P01)
> ```

### 22.8 순서를 맞추면 사라져요

두 담당 모두 **자전거 번호가 작은 것부터** 잠그기로 약속해요.

![[DB-22_같은_순서.svg]]

교착이 **대기**로 바뀌었어요. 고리가 생기려면 누군가 거꾸로 가야 하는데, 모두 같은 방향으로 가니까요. 여러 줄을 한꺼번에 바꿀 때는 앱에서 키를 정렬한 뒤 바꾸거나, 먼저 순서대로 잠그세요.

**SQL: 번호 순서대로 먼저 잠그기**

```sql
-- (발췌)
SELECT bike_id FROM bike
WHERE tenant_id = 'A' AND bike_id IN ('B17', 'B18')
ORDER BY bike_id FOR UPDATE;
```

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 22-08** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |
> | 5 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ 1 row affected |  |
> | 6 | `COMMIT`<br>→ 성공 |  |
> | 7 |  | → 대기 끝: 0 rows affected (matched 1, changed 0) |
> | 8 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B18'`<br>→ 0 rows affected (matched 1, changed 0) |
> | 9 |  | `COMMIT`<br>→ 성공 |

#### 외래키는 순서가 안 보이는 교착을 만들어요

두 사람이 **같은 순서로 같은 일**을 하는데도 교착이 나요. 한 대여의 결제 실패 기록을 넣고, 그 대여의 요금을 고치는 일이에요.

![[DB-22_외래키의_잠금.svg]]

자식 줄(결제)을 넣으면 InnoDB는 부모 줄(대여)이 사라지지 않도록 **공유 잠금**을 걸어요. 둘 다 공유 잠금을 쥔 채 그 줄을 바꾸려 하니 서로를 기다려요. 코드에는 잠금이 하나도 안 보여요.

**PostgreSQL에서는 같은 대본이 교착 없이 끝나요.** 외래키 확인이 더 약한 `FOR KEY SHARE`를 써서, 키가 아닌 `fee_krw`를 바꾸는 것과는 부딪히지 않아요.

**가장 강한 잠금을 처음에 잡으세요.** 부모 줄을 먼저 `UPDATE`(또는 `FOR UPDATE`)하고 자식을 넣으면 두 번째 사람은 첫 문장에서 줄을 서요. [[#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]의 승인도 자전거를 먼저 바꾸고 승인 기록을 나중에 넣어요.

> [!quote]- 원본: 두 세션이 주고받은 SQL (MySQL은 교착, PostgreSQL은 대기)
>
> **두 세션 실행 결과 22-12** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `INSERT INTO payment_attempt VALUES ('A','P91','R91','FAILED',1000)`<br>→ 1 row affected |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `INSERT INTO payment_attempt VALUES ('A','P92','R91','FAILED',1000)`<br>→ 1 row affected |
> | 5 | `UPDATE rental SET fee_krw = 900 WHERE tenant_id='A' AND rental_id='R91'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 6 | → 대기 끝: 1 row affected |  |
> | 7 |  | `UPDATE rental SET fee_krw = 800 WHERE tenant_id='A' AND rental_id='R91'`<br>→ **오류**: ERROR 1213 (40001): Deadlock found when trying to get lock; try restarting transaction |
> | 8 | `COMMIT`<br>→ 성공 |  |
> | 9 |  | `COMMIT`<br>→ 성공 |
>
> **두 세션 실행 결과 22-12** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `INSERT INTO payment_attempt VALUES ('A','P91','R91','FAILED',1000)`<br>→ INSERT 0 1 |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `INSERT INTO payment_attempt VALUES ('A','P92','R91','FAILED',1000)`<br>→ INSERT 0 1 |
> | 5 | `UPDATE rental SET fee_krw = 900 WHERE tenant_id='A' AND rental_id='R91'`<br>→ UPDATE 1 |  |
> | 6 |  | `UPDATE rental SET fee_krw = 800 WHERE tenant_id='A' AND rental_id='R91'`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `COMMIT`<br>→ COMMIT |  |
> | 8 |  | → 대기 끝: UPDATE 1 |
> | 9 |  | `COMMIT`<br>→ COMMIT |

### 22.9 미리 잠글지, 쓸 때 확인할지 골라요

#### 낙관적: 쓸 때 버전이 그대로인지 확인해요

**낙관적**(optimistic) 방법은 "겹칠 일이 별로 없을 거야"라고 보고 잠그지 않아요. 이름은 낙관적 '잠금'이지만 잠그는 것이 없어요.

![[DB-22_버전_확인.svg]]

앱은 0행을 보고 "그사이 바뀌었어요. 다시 불러올까요?"라고 물어요. 사람이 화면을 몇 분씩 열어 두고 고칠 때 알맞아요. 몇 분 동안 트랜잭션을 열어 둘 수는 없으니까요.

**SQL: 내가 본 버전일 때만 바꾸기**

```sql
-- (발췌)
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17' AND version_no = 7;
```

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 22-09** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |  |
> | 2 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |
> | 3 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7`<br>→ 1 row affected |  |
> | 4 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7`<br>→ 0 rows affected |

#### 비관적: 읽을 때부터 잠가요

**비관적**(pessimistic) 방법은 "분명 겹칠 거야"라고 보고 먼저 잠가요. 요금 1,000원짜리 대여에 결제 두 건이 동시에 들어와요. 결제 표에는 아직 줄이 없어서 잠글 것이 없으니, **부모인 대여 줄**을 문지기로 삼아요.

![[DB-22_문지기.svg]]

**SQL: 부모를 잠그고, 그다음에 합계를 확인하기**

```sql
-- (발췌)
SELECT fee_krw FROM rental
WHERE tenant_id = 'A' AND rental_id = 'R91' FOR UPDATE;
SELECT COALESCE(SUM(amount_krw), 0) FROM payment_attempt
WHERE tenant_id = 'A' AND rental_id = 'R91' AND pay_state = 'CAPTURED';
```

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 22-10** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT fee_krw FROM rental WHERE tenant_id='A' AND rental_id='R91' FOR UPDATE`<br>→ **1000** |  |
> | 3 | `SELECT COALESCE(SUM(amount_krw), 0) FROM payment_attempt WHERE tenant_id='A' AND rental_id='R91' AND pay_state='CAPTURED'`<br>→ **0** |  |
> | 4 |  | `BEGIN`<br>→ 성공 |
> | 5 |  | `SELECT fee_krw FROM rental WHERE tenant_id='A' AND rental_id='R91' FOR UPDATE`<br>→ ⏳ 잠금 대기 시작 |
> | 6 | `INSERT INTO payment_attempt VALUES ('A','P91','R91','CAPTURED',1000)`<br>→ 1 row affected |  |
> | 7 | `COMMIT`<br>→ 성공 |  |
> | 8 |  | → 대기 끝: **1000** |
> | 9 |  | `SELECT COALESCE(SUM(amount_krw), 0) FROM payment_attempt WHERE tenant_id='A' AND rental_id='R91' AND pay_state='CAPTURED'`<br>→ **1000** |
> | 10 |  | `ROLLBACK`<br>→ 성공 |

#### 셋 중에 고르기

| | 낙관적 버전 확인 | 비관적 잠금 | 조건부 `UPDATE` 한 문장 |
|---|---|---|---|
| 겹쳤을 때 | 늦은 쪽이 실패하고 다시 해요 | 늦은 쪽이 기다려요 | 늦은 쪽이 0행을 받아요 |
| 알맞은 때 | 겹침이 드물 때, 화면에서 오래 고칠 때 | 겹침이 잦고 계산이 여러 단계일 때 | 조건과 계산을 식으로 쓸 수 있을 때 |
| 조심할 것 | 겹침이 잦으면 재시도만 하다 끝나요 | 트랜잭션이 길면 모두가 기다려요 | 0행의 뜻을 앱이 구분해야 해요 |

JPA의 `@Version`은 낙관적 방법을, `@Lock(LockModeType.PESSIMISTIC_WRITE)`는 `FOR UPDATE`를 만들어 줘요. 조건부 `UPDATE`는 [[#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]의 주인공이에요.

### 22.10 틀려 보기: 잠그기 전에 한 번 읽어 버리면

대여 줄을 문지기로 삼은 코드와 거의 같아요. B가 잠그기 **전에** 대여 상태를 가볍게 한 번 확인했다는 것만 달라요.

![[DB-22_먼저_찍힌_사진.svg]]

잠금은 제대로 했고 기다리기까지 했는데 **두 번 결제돼요.** MySQL의 REPEATABLE READ에서는 `FOR UPDATE`만 최신을 보고, 합계를 묻는 평범한 `SELECT`는 다시 옛 사진을 봐요.

PostgreSQL의 기본값인 READ COMMITTED에서는 문장마다 사진을 새로 찍으니 1,000원이 나와요(직접 실행).

고치는 방법은 셋이에요.

- 잠그는 조회를 트랜잭션의 **첫 문장**으로 둬요.
- 잠근 뒤의 확인도 `FOR UPDATE`나 `FOR SHARE`로 최신을 읽어요.
- 이 트랜잭션을 READ COMMITTED로 해요.

JPA에서는 앞에서 `findById`로 읽어 둔 뒤 잠금 조회를 하는 코드가 똑같은 함정이에요. 영속성 컨텍스트가 들고 있던 옛 객체까지 겹쳐요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 22-11** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT fee_krw FROM rental WHERE tenant_id='A' AND rental_id='R91' FOR UPDATE`<br>→ **1000** |  |
> | 3 | `SELECT COALESCE(SUM(amount_krw), 0) FROM payment_attempt WHERE tenant_id='A' AND rental_id='R91' AND pay_state='CAPTURED'`<br>→ **0** |  |
> | 4 |  | `BEGIN`<br>→ 성공 |
> | 5 |  | `SELECT ride_state FROM rental WHERE tenant_id='A' AND rental_id='R91'`<br>→ **CLOSED** |
> | 6 |  | `SELECT fee_krw FROM rental WHERE tenant_id='A' AND rental_id='R91' FOR UPDATE`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `INSERT INTO payment_attempt VALUES ('A','P91','R91','CAPTURED',1000)`<br>→ 1 row affected |  |
> | 8 | `COMMIT`<br>→ 성공 |  |
> | 9 |  | → 대기 끝: **1000** |
> | 10 |  | `SELECT COALESCE(SUM(amount_krw), 0) FROM payment_attempt WHERE tenant_id='A' AND rental_id='R91' AND pay_state='CAPTURED'`<br>→ **0** |
> | 11 |  | `ROLLBACK`<br>→ 성공 |

### 22.11 실무로 넓히기

- **잠금을 쥔 채 밖에 나가지 마세요.** `@Transactional` 메서드 안에서 결제 회사의 응답을 3초 기다리면, 그 줄을 원하는 모두가 3초씩 기다려요. 커넥션도 함께 붙잡혀요([[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]).
- **한도를 정하세요.** 화면의 요청이라면 잠금 대기 1~3초가 흔한 출발점이에요. MySQL은 `innodb_lock_wait_timeout`, PostgreSQL은 `lock_timeout`이고, 서버 전체보다 앱의 연결이나 트랜잭션 단위로 정해요. PostgreSQL 문서도 서버 설정 파일에 두는 것은 권하지 않아요.
- **놀고 있는 트랜잭션을 끊으세요.** 막는 쪽은 바쁜 연결이 아니라 `BEGIN` 뒤에 아무것도 안 하는 연결일 때가 많아요. PostgreSQL에는 이런 연결을 끊는 `idle_in_transaction_session_timeout`이 있어요.
- **교착은 0이 목표가 아니에요.** MySQL 문서는 교착이 위험한 것이 아니니 다시 시도할 준비를 하라고 적었어요. 갑자기 **늘어나는 것**이 신호예요. 배포한 코드의 잠금 순서가 바뀌었거나, 인덱스가 사라져 잠그는 줄이 늘었을 수 있어요.
- **다시 시도는 트랜잭션의 바깥에서 해요.** 스프링이라면 `@Transactional` 메서드 **안에서** 잡아 다시 하면 이미 되돌려진 트랜잭션 안에서 도는 거예요. 바깥 메서드에서 새 트랜잭션으로 부르세요.

### 22.12 직접 해 보기

- **대기인가요, 교착인가요?** A는 B17을 쥐고 B18을 기다려요. B는 B18을 쥐고 `B` 지역의 B17을 기다려요. C는 `B` 지역의 B17을 쥐고 있어요. 대기 그래프를 그려 판단하고, C가 이제 A 지역의 B17을 바꾸려 하면 어떻게 될지 적으세요.
- **범인 찾기.** "승인이 다 멈췄어요"라는 신고가 들어왔어요. PostgreSQL에서 열린 트랜잭션을 시작한 순서로 조회한 결과예요. 범인을 고르고, 무엇을 물어보고 어떻게 할지 적으세요.

| 연결 | state | wait_event_type | last_query |
|---|---|---|---|
| 먼저 시작 | `idle in transaction` | `Client` | `UPDATE bike SET bike_state='HE…` |
| 나중에 시작 | `active` | `Lock` | `UPDATE bike SET bike_state='HE…` |

- **서로에게 보내기.** 친구 둘이 포인트를 주고받아요. `transfer(from, to, amount)`는 보내는 사람의 줄을 빼고 받는 사람의 줄을 더해요. 둘이 동시에 서로에게 보내면 무슨 일이 생기나요? 코드를 어떻게 바꾸나요?

> [!success]- 해설: 처음에는 긴 줄이고, C가 B17을 바꾸려 하면 교착이에요
> A → B → C로 이어지고 C는 아무도 기다리지 않아요. 고리가 없으니 **긴 줄**이에요. C가 끝나면 B가, B가 끝나면 A가 풀려요.
>
> C가 A 지역의 B17을 바꾸려 하면 C → A가 더해져 고리가 돼요. 셋 중 하나가 희생돼요. 교착은 둘 사이에서만 생기는 것이 아니에요.

> [!success]- 해설: 범인은 놀고 있는 `idle in transaction` 연결이에요
> `wait_event_type`이 `Lock`인 쪽은 피해자예요. 범인은 `UPDATE`를 한 뒤 커밋도 되돌리기도 안 하고 있어요. 먼저 누구의 연결인지(`usename`, `application_name`, `client_addr`) 보고, 사람이 접속 창을 열어 둔 것이면 끝내 달라고 해요.
>
> 급하면 `pg_terminate_backend`로 끊되, 끊으면 그 변경이 되돌려진다는 것을 알리세요. 그리고 왜 안 끝냈는지(외부 호출 대기, 예외 경로에서 커밋을 빠뜨림)를 고쳐야 다시 안 생겨요.
>
> **원본: 두 세션이 주고받은 SQL**
>
> **두 세션 실행 결과 22-13** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |  |
> | 2 | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ UPDATE 1 |  |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |  |
> | 4 |  | `UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 5 |  |  | `SELECT pid, state, wait_event_type, left(query, 30) AS last_query FROM pg_stat_activity WHERE datname = 'dbbike' AND xact_start IS NOT NULL AND pid <> pg_backend_pid() ORDER BY xact_start`<br>→ (pid, state, wait_event_type, last_query)<br>2404, idle in transaction, Client, UPDATE bike SET bike_state='HE<br>2405, active, Lock, UPDATE bike SET bike_state='HE |
> | 6 | `ROLLBACK`<br>→ ROLLBACK |  |  |
> | 7 |  | → 대기 끝: UPDATE 1 |  |
> | 8 |  | `ROLLBACK`<br>→ ROLLBACK |  |

> [!success]- 해설: 역할이 아니라 사용자 번호 순서로 잠가요
> 한 사람은 "나 → 친구", 다른 사람은 "친구 → 나" 순서로 잠그니 교착이에요. `SELECT … WHERE user_id IN (?, ?) ORDER BY user_id FOR UPDATE`로 둘을 먼저 순서대로 잠근 뒤 빼고 더해요. 그래도 교착 오류를 받으면 처음부터 다시 하는 반복문은 남겨 둬요.

**맞았는지 판정하는 법.** 멈춘 상황을 보고 "대기인지 교착인지"를 먼저 나누고, 각각 어디를 고칠지(길이 또는 순서) 말할 수 있으면 돼요.

더 풀어 보기: [[DB_연습문제#문제 30. 잔액이 음수가 되지 않게|문제 30]], [[DB_연습문제#문제 32. 일감을 겹치지 않게 나누기|문제 32]]

### 22.13 복습하고 넘어가기

**핵심 세 문장**

1. 잠금은 트랜잭션이 끝날 때 풀리니, 오래 기다리는 문제는 트랜잭션을 짧게 해서 풀어요.
2. 교착은 잠그는 순서가 엇갈려 생기니, 순서를 맞추고 실패한 쪽은 처음부터 다시 해요.
3. InnoDB의 REPEATABLE READ는 읽고 지나간 인덱스와 빈틈까지 잠가요. `UPDATE`의 `WHERE`에 인덱스가 없으면 모두가 멈춰요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "`SELECT`도 줄을 잠근다" | 평범한 조회는 스냅샷을 읽고 잠그지 않아요. MySQL SERIALIZABLE은 예외예요 |
| "교착은 잠금 대기 시간을 늘리면 풀린다" | 고리는 기다려도 안 풀려요. 순서를 고쳐야 해요 |
| "0행을 바꾼 `UPDATE`는 아무것도 안 잠근다" | InnoDB REPEATABLE READ는 읽은 범위를 잠가요 |
| "`FOR UPDATE`를 썼으니 그 뒤의 조회도 최신이다" | MySQL REPEATABLE READ의 평범한 조회는 여전히 옛 사진이에요 |

**면접 질문.** "교착 상태가 무엇이고 어떻게 막나요?" 이어지는 질문: "같은 코드를 같은 순서로 실행했는데도 교착이 났어요. 무엇을 의심하나요?" 모범 답변은 [[DB_면접_문제집#면접 22. 교착 상태가 무엇이고 어떻게 막나요?|면접 22]]에 있어요.

**근거.** MySQL 8.4 [InnoDB Locking](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking.html), [Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html), [Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html), [Deadlock Detection](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlock-detection.html), [How to Minimize and Handle Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html), [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html#sysvar_innodb_lock_wait_timeout)과 PostgreSQL 17 [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html), [Lock Management](https://www.postgresql.org/docs/17/runtime-config-locks.html), [lock_timeout](https://www.postgresql.org/docs/17/runtime-config-client.html), [SELECT의 잠금 절](https://www.postgresql.org/docs/17/sql-select.html#SQL-FOR-UPDATE-SHARE)을 확인했어요. "막혔다"와 "안 막혔다"는 모두 이 장의 대본을 직접 실행한 결과이고, 대기 여부는 시간을 재는 대신 두 제품의 잠금 정보에 물어 확인했어요.

**다음 장으로.** 이제 도구가 다 모였어요. 트랜잭션으로 묶고, 조건부로 바꾸고, 잠금의 순서를 정할 수 있어요. [[#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]에서 이것으로 "자전거 한 대를 두 사람이 동시에 요청하고, 응답까지 사라지는" 상황을 끝까지 풀어요.

---

## 23장. 같은 자전거를 두 명이 동시에 요청하면?

**한 명만 승인하고 다른 한 명은 거절해요. "아직 빌릴 수 있을 때만 바꾼다"는 문장 하나로 확인과 변경을 합치면 돼요. 같은 사람이 두 번 보낸 것이라면 거절하지 않고 처음 승인을 다시 돌려줘요.**

![[DB-23_늦게_온_요청.svg]]

- 확인하고 나서 바꾸면 **그 틈으로** 다른 사람이 들어와요.
- 다시 보낸 요청인지 알려면 **재전송에도 바뀌지 않는 번호**가 있어야 해요.
- 실패했다고 바로 답하지 말고, 되돌린 뒤 **새로 읽고** 답해요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20장]]의 트랜잭션, [[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]]의 스냅샷, [[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]]의 줄 잠금 |
| 끝나면 할 수 있는 일 | 한 명만 승인되고, 같은 요청을 몇 번 다시 보내도 한 번만 처리되는 승인을 만들고, 조회로 증명해요 |
| 새로 나오는 말 | 멱등성, 멱등 키, 원자적 조건부 갱신 |

### 23.1 확인하고 바꾸면 둘 다 승인돼요

가장 먼저 떠오르는 코드예요. 자전거가 `AVAILABLE`인지 보고, 맞으면 `HELD`로 바꾸고, 승인 기록을 남겨요. 트랜잭션으로도 묶었어요. 혼자 시험하면 완벽해요.

![[DB-23_둘_다_승인.svg]]

두 사람 모두 "승인되었습니다"를 봤고 자전거는 한 대예요. 깨어난 B의 `UPDATE`는 "B17을 `HELD`로 바꿔"라고만 했지 **아직 빌릴 수 있는지는 묻지 않았어요.** 그 확인은 A가 바꾸기 전에 했어요. PostgreSQL도 두 건이 됐어요(직접 실행).

> [!quote]- 원본: 세 세션이 주고받은 SQL
>
> **두 세션 실행 결과 23-01** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |  |  |
> | 3 |  | `BEGIN`<br>→ 성공 |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |  |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17'`<br>→ 1 row affected |  |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17'`<br>→ ⏳ 잠금 대기 시작 |  |
> | 7 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ 1 row affected |  |  |
> | 8 | `COMMIT`<br>→ 성공 |  |  |
> | 9 |  | → 대기 끝: 1 row affected |  |
> | 10 |  | `INSERT INTO approval VALUES ('A','AP002','U2','APPROVE','k2','B17',9)`<br>→ 1 row affected |  |
> | 11 |  | `COMMIT`<br>→ 성공 |  |
> | 12 |  |  | `SELECT approval_id, rider_id, bike_id, held_version FROM approval ORDER BY approval_id`<br>→ (approval_id, rider_id, bike_id, held_version)<br>AP001, U1, B17, 8<br>AP002, U2, B17, 9 |

### 23.2 번호 세 개를 구분해요

승인 요청에는 번호가 세 개 따라다녀요. 셋을 섞어 쓰면 이 장의 문제를 풀 수 없어요.

![[DB-23_번호_세_개.svg]]

| | 요청 ID | 멱등 키 | 승인 ID |
|---|---|---|---|
| 무엇의 번호인가요 | **네트워크 시도** 한 번 | **하려는 업무** 하나 | **저장된 결과** 하나 |
| 누가 만드나요 | 보낼 때마다 새로 | 앱이 버튼을 누를 때 한 번 | 서버가 승인할 때 |
| 쓰임새 | 로그에서 시도 하나를 찾기 | 같은 일을 두 번 하지 않기 | 승인을 가리키기 |

같은 일을 여러 번 해도 결과가 한 번 한 것과 같은 성질을 **멱등성**(idempotency)이라고 해요. 엘리베이터의 층 버튼은 열 번 눌러도 한 번 누른 것과 같아요. 승인은 그냥 두면 멱등하지 않으니, "이것은 아까 그 일이에요"라고 알려 줄 **멱등 키**(idempotency key)가 필요해요.

키의 범위는 `(지역, 인증된 사용자, 작업 종류, 키)`이고, 네 가지를 묶어 유니크로 만들었어요.

- **사용자를 빼면** 우연히 같은 키를 쓴 남의 승인을 돌려주는 사고가 나요.
- **작업 종류를 빼면** 승인의 `k1`과 반납의 `k1`이 부딪혀요.
- **사용자는 요청 본문이 아니라 로그인 정보에서** 가져와야 해요.

### 23.3 두 사람의 경쟁은 조건부 `UPDATE`가 막아요

확인과 변경을 **한 문장**으로 합쳐요. "빌릴 수 있고, 내가 본 그 버전일 때만 바꿔라."

![[DB-23_조건부_확보.svg]]

기다렸다 깨어난 `UPDATE`는 최신 값으로 조건을 다시 확인해요([[#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]). 이런 문장을 **원자적 조건부 갱신**이라고 해요. 확인과 변경 사이에 틈이 없다는 뜻이에요.

**SQL: 확인과 변경을 한 문장으로**

```sql
-- (발췌)
UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'AVAILABLE' AND version_no = 7;
```

앱이 할 일은 **바뀐 줄의 수를 보는 것**뿐이에요.

| 바뀐 줄 | 뜻 | 앱이 할 일 |
|---:|---|---|
| 1 | 내가 확보했어요 | 승인 기록을 남기고 커밋 |
| 0 | 내가 본 뒤에 무언가 바뀌었어요 | 되돌리고, **무엇이 바뀌었는지 새로 확인** |

**버전은 언제 읽어야 할까요?** 이 트랜잭션을 시작하고 바로 읽은 현재 버전을 써요. 지도 화면이 5분 전에 받은 버전을 쓰면, 그사이 누가 빌렸다가 돌려준 멀쩡한 자전거도 거절하게 돼요.

**정확히 말하면** `bike_state = 'AVAILABLE'`만으로도 두 사람이 함께 빌리는 일은 막혀요. 버전까지 넣으면 "내가 본 뒤로 아무 일도 없었다"까지 확인해요.

> [!quote]- 원본: 세 세션이 주고받은 SQL (PostgreSQL도 `UPDATE 0`)
>
> **두 세션 실행 결과 23-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |  |  |
> | 3 |  | `BEGIN`<br>→ 성공 |  |
> | 4 |  | `SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'`<br>→ (bike_state, version_no)<br>AVAILABLE, 7 |  |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ 1 row affected |  |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ ⏳ 잠금 대기 시작 |  |
> | 7 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ 1 row affected |  |  |
> | 8 | `COMMIT`<br>→ 성공 |  |  |
> | 9 |  | → 대기 끝: 0 rows affected |  |
> | 10 |  | `ROLLBACK`<br>→ 성공 |  |
> | 11 |  |  | `SELECT approval_id, rider_id, bike_id, held_version FROM approval ORDER BY approval_id`<br>→ (approval_id, rider_id, bike_id, held_version)<br>AP001, U1, B17, 8 |

### 23.4 한 사람의 중복은 새 트랜잭션에서 확인해요

U1의 손가락이 떨려서 버튼이 두 번 눌렸거나, 앱이 응답을 못 받아 다시 보냈어요. 같은 키 `k1`인 요청 둘이 거의 동시에 도착했고, 늦은 쪽은 이번에도 0행을 받아요. **"이미 대여됨"이 아니라 같은 승인**을 돌려줘야 해요.

늦은 쪽이 "혹시 내 키로 이미 성공한 것이 있나?"를 찾아봐요. 어디서 찾느냐가 문제예요.

![[DB-23_어디서_찾나.svg]]

MySQL의 기본 수준에서는 늦은 쪽의 사진이 이미 찍혔어요. 여기서 "없네, 그럼 남이 가져갔구나" 하면 **내가 빌린 자전거를 "이미 대여된 자전거"라고** 알려 주게 돼요. PostgreSQL의 기본 수준은 문장마다 사진을 새로 찍어서 바로 보여요.

> [!important] 0행을 받았을 때의 규칙
> 1. 지금 트랜잭션을 되돌려요.
> 2. 새 트랜잭션에서 내 키를 찾아요.
> 3. 있으면 그 결과를 돌려주고, 없으면 그때 "이미 대여됨"이라고 답해요.

> [!quote]- 원본: 두 세션이 주고받은 SQL
>
> **두 세션 실행 결과 23-03** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ 0행 |  |
> | 3 |  | `BEGIN`<br>→ 성공 |
> | 4 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ 0행 |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ 1 row affected |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ 1 row affected |  |
> | 8 | `COMMIT`<br>→ 성공 |  |
> | 9 |  | → 대기 끝: 0 rows affected |
> | 10 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ 0행 |
> | 11 |  | `ROLLBACK`<br>→ 성공 |
> | 12 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ (approval_id, bike_id, held_version)<br>AP001, B17, 8 |
>
> **두 세션 실행 결과 23-03** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED (기본값)
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ 0행 |  |
> | 3 |  | `BEGIN`<br>→ BEGIN |
> | 4 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ 0행 |
> | 5 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ UPDATE 1 |  |
> | 6 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ ⏳ 잠금 대기 시작 |
> | 7 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ INSERT 0 1 |  |
> | 8 | `COMMIT`<br>→ COMMIT |  |
> | 9 |  | → 대기 끝: UPDATE 0 |
> | 10 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ (approval_id, bike_id, held_version)<br>AP001, B17, 8 |
> | 11 |  | `ROLLBACK`<br>→ ROLLBACK |
> | 12 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ (approval_id, bike_id, held_version)<br>AP001, B17, 8 |

### 23.5 같은 키인데 자전거가 다르면 거절해요

앱의 버그로 `k1`을 B17과 B18에 함께 썼어요. 자전거가 다르니 줄 잠금에서는 둘이 만나지 않아요.

![[DB-23_같은_키_다른_자전거.svg]]

유니크 제약도 **기다려서** 확인해요. A가 커밋할지 되돌릴지 아직 모르니까요. 조건부 `UPDATE`가 첫 번째 문이라면 유니크 제약은 마지막 문이에요. 코드에 빠뜨린 경우가 있어도 여기서 걸려요.

찾아보면 `k1`은 B17의 승인인데 요청은 B18이에요. **키를 잘못 다시 쓴 것**이니 409 `KEY_REUSED`로 거절해요. 조용히 B17의 승인을 돌려주면 사용자는 B18이 열릴 줄 알고 서 있게 돼요. 키만 비교하지 말고 **입력까지 같은지** 비교하세요.

PostgreSQL에서는 유니크 위반으로 트랜잭션이 중단돼서 그 안에서는 조회 자체가 거절돼요. 역시 **되돌리고 새 트랜잭션에서** 찾아야 두 제품에서 같아요.

> [!quote]- 원본: 세 세션이 주고받은 SQL
>
> **두 세션 실행 결과 23-04** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ (기본값)
>
> | 순서 | 세션 A | 세션 B | 세션 C |
> |---:|---|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |  |
> | 2 | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7`<br>→ 1 row affected |  |  |
> | 3 |  | `BEGIN`<br>→ 성공 |  |
> | 4 |  | `UPDATE bike SET bike_state='HELD', version_no = version_no + 1 WHERE tenant_id='A' AND bike_id='B18' AND bike_state='AVAILABLE' AND version_no=7`<br>→ 1 row affected |  |
> | 5 | `INSERT INTO approval VALUES ('A','AP001','U1','APPROVE','k1','B17',8)`<br>→ 1 row affected |  |  |
> | 6 |  | `INSERT INTO approval VALUES ('A','AP002','U1','APPROVE','k1','B18',8)`<br>→ ⏳ 잠금 대기 시작 |  |
> | 7 | `COMMIT`<br>→ 성공 |  |  |
> | 8 |  | → 대기 끝: **오류**: ERROR 1062 (23000): Duplicate entry 'A-U1-APPROVE-k1' for key 'approval.tenant_id' |  |
> | 9 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ (approval_id, bike_id, held_version)<br>AP001, B17, 8 |  |
> | 10 |  | `ROLLBACK`<br>→ 성공 |  |
> | 11 |  | `SELECT approval_id, bike_id, held_version FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'`<br>→ (approval_id, bike_id, held_version)<br>AP001, B17, 8 |  |
> | 12 |  |  | `SELECT bike_id, bike_state, version_no FROM bike WHERE tenant_id='A' ORDER BY bike_id`<br>→ (bike_id, bike_state, version_no)<br>B17, HELD, 8<br>B18, AVAILABLE, 7 |

### 23.6 응답이 사라져도 같은 키로 다시 보내면 돼요

"연결 오류"를 본 앱은 요청이 못 간 건지, 처리하다 죽은 건지, 다 됐는데 답만 못 받은 건지 몰라요.

![[DB-23_어디서_끊겼나.svg]]

앱은 어디서 끊겼는지 **알 필요가 없어요.** 어느 경우든 같은 키로 다시 보내면 되니까요. 반대로 다시 보낼 때 키를 새로 만들면, 저장된 뒤에 끊긴 경우 "이미 대여됨"을 받아요.

"답이 오다가"는 커밋은 됐는데 **서버가 데이터베이스의 답을 못 받은** 경우, "응답이 오다가"는 **앱이 서버의 응답을 못 받은** 경우예요.

### 23.7 모두 합치면 승인 서비스가 돼요

![[DB-23_승인의_흐름.svg]]

| 하는 일 | 여기서 끝나는 경우 |
|---|---|
| 로그인한 사용자가 이 지역에 권한이 있나 (DB에 가기 전) | 없으면 403 |
| 트랜잭션을 열고 자전거의 상태와 버전을 읽기 | |
| 내 키로 저장된 승인이 있나 | 있고 자전거가 같으면 **처음 결과** 그대로, 다르면 409 `KEY_REUSED` |
| 읽어 둔 상태가 `AVAILABLE`인가 | 아니면 409 `BIKE_UNAVAILABLE` |
| 조건부 `UPDATE`로 확보 | 0행이면 되돌리고 **자전거 읽기부터 다시** |
| 승인 기록 `INSERT` | 유니크 위반이면 되돌리고 **자전거 읽기부터 다시** |
| `COMMIT` 하고 201 | |

**자바: 트랜잭션 하나에서 판단하는 부분**

```java
// (발췌)
Bike bike = findBike(con, r);            // 자전거를 먼저
Approval first = findByKey(con, r);      // 그다음에 키
if (first != null) { … }                 // 처음 결과, 또는 409 KEY_REUSED
if (!bike.state.equals("AVAILABLE")) { … }        // 409 BIKE_UNAVAILABLE
if (hold(con, r, bike.version) == 0) { … }        // 되돌리고 다시
record(con, r, made);                    // 승인 기록이 곧 돌려줄 결과
con.commit();
```

> [!quote]- 자바: 승인 서비스 전체 (프레임워크 없이 JDBC만)
>
> ```java title="_실습/java/ApprovalLab.java#service"
> static class ApprovalService {
>     static final int MAX_ATTEMPTS = 3;
>     final Map<String, Set<String>> allowedTenants =
>             Map.of("U1", Set.of("A"), "U2", Set.of("A"));
> 
>     Response approve(Request r) throws Exception {
>         // 권한은 DB에 가기 전에. 요청에 적힌 지역을 믿지 않아요
>         if (!allowed(r)) return Response.fail(403, "FORBIDDEN");
>         for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
>             try (Connection con = open()) {
>                 con.setAutoCommit(false);
>                 try {
>                     Response answer = tryOnce(con, r, attempt);
>                     // null이면 새 트랜잭션에서 다시 판단해요
>                     if (answer != null) return answer;
>                 } catch (SQLException e) {
>                     log("DB 오류 " + e.getSQLState() + " → 되돌리고 다시 판단");
>                     rollbackQuietly(con);
>                     if (!worthAnotherLook(e)) throw e;
>                 } catch (RuntimeException e) {
>                     rollbackQuietly(con);
>                     throw e;
>                 }
>             }
>             Thread.sleep(ThreadLocalRandom.current().nextInt(5, 20) * attempt);
>         }
>         return Response.fail(503, "TRY_AGAIN");   // 한도를 넘으면 알려요
>     }
> 
>     /** 트랜잭션 하나. 답이 정해지면 응답을, 남이 먼저 바꿨으면 null을 줘요 */
>     Response tryOnce(Connection con, Request r, int attempt) throws Exception {
>         // 자전거를 먼저 읽고, 그다음에 키를 찾아요 (까닭은 23.8절)
>         Bike bike = findBike(con, r);
>         at(Point.BETWEEN_READS, attempt);
>         Approval first = findByKey(con, r);
>         if (first != null) {                 // 이 키로 이미 성공했어요
>             con.rollback();
>             return first.bikeId.equals(r.bikeId)
>                     ? Response.ok(first, true)
>                     : Response.fail(409, "KEY_REUSED");
>         }
>         if (bike == null) {
>             con.rollback();
>             return Response.fail(404, "BIKE_NOT_FOUND");
>         }
>         if (!bike.state.equals("AVAILABLE")) {
>             con.rollback();
>             return Response.fail(409, "BIKE_UNAVAILABLE");
>         }
> 
>         // 내가 본 그대로일 때만 확보해요
>         at(Point.BEFORE_HOLD, attempt);
>         if (hold(con, r, bike.version) == 0) {   // 읽은 뒤에 누가 바꿨어요
>             con.rollback();
>             return null;   // 남인지, 내 중복인지는 새로 읽어야 알아요
>         }
>         at(Point.AFTER_HOLD, attempt);
> 
>         // 승인 기록이 곧 같은 요청에 돌려줄 결과예요. 같은 트랜잭션에 넣어요
>         Approval made = new Approval(newApprovalId(), r.bikeId, bike.version + 1);
>         record(con, r, made);
>         con.commit();
>         log("COMMIT");
>         at(Point.AFTER_COMMIT, attempt);
>         return Response.ok(made, false);
>     }
> 
>     boolean allowed(Request r) {
>         return allowedTenants.getOrDefault(r.riderId, Set.of())
>                 .contains(r.tenantId);
>     }
> 
>     Bike findBike(Connection con, Request r) throws SQLException {
>         return one(con, "SELECT bike_state, version_no FROM bike "
>                 + "WHERE tenant_id = ? AND bike_id = ?",
>                 rs -> new Bike(rs.getString(1), rs.getInt(2)),
>                 "자전거 조회", r.tenantId, r.bikeId);
>     }
>     Approval findByKey(Connection con, Request r) throws SQLException {
>         return one(con, """
>                 SELECT approval_id, bike_id, held_version FROM approval
>                 WHERE tenant_id = ? AND rider_id = ?
>                   AND operation_name = 'APPROVE' AND idem_key = ?""",
>                 rs -> new Approval(rs.getString(1), rs.getString(2),
>                         rs.getInt(3)),
>                 "키 조회", r.tenantId, r.riderId, r.idemKey);
>     }
>     int hold(Connection con, Request r, int seenVersion) throws SQLException {
>         return update(con, """
>                 UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
>                 WHERE tenant_id = ? AND bike_id = ?
>                   AND bike_state = 'AVAILABLE' AND version_no = ?""",
>                 "확보 UPDATE", r.tenantId, r.bikeId, seenVersion);
>     }
>     void record(Connection con, Request r, Approval a) throws SQLException {
>         update(con, """
>                 INSERT INTO approval
>                     (tenant_id, approval_id, rider_id, operation_name,
>                      idem_key, bike_id, held_version)
>                 VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)""",
>                 "승인 INSERT", r.tenantId, a.approvalId, r.riderId,
>                 r.idemKey, a.bikeId, a.heldVersion);
>     }
> 
>     /** 처음부터 다시 하면 답이 정해질 수 있는 오류인가요? */
>     boolean worthAnotherLook(SQLException e) {
>         String state = String.valueOf(e.getSQLState());
>         int code = e.getErrorCode();
>         return state.equals("23505") || code == 1062   // 유니크 위반
>             || state.equals("40001")                   // 직렬화 실패
>             || state.equals("40P01")                   // 교착
>             || state.equals("55P03") || code == 1205   // 잠금 시간 초과
>             || state.startsWith("08");   // 연결 끊김: 키로 확인해야 알아요
>     }
> }
> ```

- **승인 기록이 곧 돌려줄 결과예요.** 승인 ID, 자전거, 승인 당시 버전을 저장했으니 처음 답을 다시 만들 수 있어요. 재전송에 "지금" 자전거 상태를 돌려주면 안 돼요. 반납된 뒤라면 처음 답과 달라지니까요.
- **실패는 저장하지 않아요.** 409를 받은 사람이 잠시 뒤 같은 키로 다시 보내면 새로 시도해요. 실패까지 저장해서 똑같이 돌려주는 서비스도 있으니, 어느 쪽인지 API 문서에 적어 두세요.
- **다시 시도에는 한도가 있어요.** 세 번 안에 답이 안 정해지면 503으로 끝내요. 끝없이 도는 서버는 모두를 느리게 만들어요.
- **`08`로 시작하는 연결 오류도 다시 확인해요.** 커밋됐는지 모르는 상태니까, 새 연결에서 키를 찾아보면 답이 나와요. 키가 없었다면 이런 자동 재시도는 위험해요.

#### 데이터베이스의 오류를 서버가 해석해요

사용자에게 "Duplicate entry"를 보여 주지는 않아요.

| 데이터베이스가 준 것 | 서버가 하는 일 | 사용자가 받는 것 |
|---|---|---|
| `UPDATE`가 0행 | 새로 읽어 원인을 확인 | 409 `BIKE_UNAVAILABLE`, 또는 처음 결과 201 |
| 유니크 위반 (1062, `23505`) | 새로 읽어 키를 확인 | 처음 결과 201, 또는 409 `KEY_REUSED` |
| 교착, 직렬화 실패 (1213, `40P01`, `40001`) | 처음부터 다시, 세 번까지 | 보통 성공, 안 되면 503 |
| 잠금 대기 시간 초과 (1205, `55P03`) | 처음부터 다시, 세 번까지 | 503이면 앱이 같은 키로 다시 |
| 외래키 위반, 문법 오류 | 다시 하지 않음 | 500. 고쳐야 할 버그예요 |

### 23.8 틀려 보기: 키를 먼저 읽었더니

"이미 처리한 요청인지부터 보자"가 더 자연스러워 보여요. 키 조회를 자전거 조회보다 앞으로 옮기고, 두 조회 사이에 **같은 요청이 먼저 끝나게** 했어요. PostgreSQL의 기본 수준에서 이런 일이 생겨요.

![[DB-23_섞인_두_사진.svg]]

READ COMMITTED에서는 두 조회의 사진이 달라요. 키를 먼저 읽으면 "내 승인은 없는데 자전거는 나갔다"는, **어느 시점에도 없었던 상태**를 보고 거짓말로 409를 보내요.

자전거를 먼저 읽으면 이 틈이 사라져요. 확보와 기록이 한 트랜잭션이니, 자전거가 나간 것을 봤다면 그 뒤에 찍은 사진에는 그 승인이 **반드시** 들어 있어요.

MySQL의 REPEATABLE READ에서는 두 조회가 같은 사진이라 순서를 바꿔도 이 문제가 없었어요. **한 제품에서만 나는 오류라서 더 찾기 어려워요.** [[DB-8부_나_혼자_재현하고_설명하기#30장. 한 번만 승인됐다는 증거는 무엇일까?|30장]]에서 이 잘못된 구현을 시험이 잡아내는지 확인해요.

### 23.9 정말 되는지 돌려 봐요

경쟁을 우연에 맡기면 시험이 믿을 수 없어요. 서비스 안에 멈춤 지점을 두고, **둘 다 "빌릴 수 있음"을 읽은 뒤에** 함께 출발시켜요. 먼저 확보한 쪽은 상대가 잠금을 기다리는지 **데이터베이스에 물어 확인한 다음** 커밋해요. "0.1초쯤 자면 겹치겠지"가 아니에요.

![[DB-23_키_조회에서_갈려요.svg]]

**0행만 보고 답했다면 둘을 구분할 수 없었어요.** 일곱 가지 시험과 추가 시험 네 가지를 두 제품에서 돌려 모두 통과했어요.

**명령: 두 사람의 경쟁, 한 사람의 중복, 시험 전체**

```bash
cd _실습
./lab.sh java ApprovalLab mysql show T3    # 두 사람의 경쟁
./lab.sh java ApprovalLab pg show T7       # 한 사람의 중복
./lab.sh java ApprovalLab pg test          # 시험 전체
```

> [!quote]- 자바: 둘을 같은 자리에서 출발시키는 코드
>
> ```java title="_실습/java/ApprovalLab.java#race"
> static List<Response> race(ApprovalService s, Request ra, Request rb)
>         throws Exception {
>     CyclicBarrier bothHaveRead = new CyclicBarrier(2);
>     hook = (label, point, attempt) -> {
>         if (attempt > 1) return;
>         if (point == Point.BEFORE_HOLD)
>             bothHaveRead.await(3, TimeUnit.SECONDS);
>         if (point == Point.AFTER_HOLD) waitUntilSomeoneIsBlocked();
>     };
>     try (ExecutorService two = Executors.newFixedThreadPool(2)) {
>         Future<Response> a = two.submit(() -> send(s, "A", ra));
>         Future<Response> b = two.submit(() -> send(s, "B", rb));
>         return List.of(a.get(), b.get());
>     } finally { hook = (w, p, n) -> {}; }
> }
> ```

> [!quote]- 원본: 두 사람의 경쟁 (MySQL. 누가 이길지는 실행할 때마다 달라요)
>
> ```text title="_실습/results/approval_show_T3.mysql.txt"
> MySQL 8.4.13
> 
> T3. 두 사람이 같은 자전거를 경쟁
>   시각(ms)  세션 A                                        세션 B
>   60        자전거 조회 → AVAILABLE·7
>   62        키 조회 → 없음
>   64                                                      자전거 조회 → AVAILABLE·7
>   66                                                      키 조회 → 없음
>   66                                                      확보 UPDATE 보냄
>   68        확보 UPDATE 보냄
>   71                                                      확보 UPDATE → 1행
>   90                                                      (상대가 잠금을 기다리는 것을 확인)
>   91                                                      승인 INSERT 보냄
>   92                                                      승인 INSERT → 1행
>   95                                                      COMMIT
>   99                                                      응답 201 HELD AP-05B7D1F7 B17·8
>   101       확보 UPDATE → 0행 (27 ms 만에)
>   129       자전거 조회 → HELD·8
>   130       키 조회 → 없음
>   134       응답 409 BIKE_UNAVAILABLE
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  한 명만 201
>   통과  다른 한 명은 409 BIKE_UNAVAILABLE
>   통과  승인 1건·버전 8
> ```

> [!quote]- 원본: 한 사람의 중복 요청 (PostgreSQL)
>
> ```text title="_실습/results/approval_show_T7.pg.txt"
> PostgreSQL 17.12
> 
> T7. 한 사람의 같은 요청 두 건이 겹침
>   시각(ms)  세션 A                                        세션 B
>   44        자전거 조회 → AVAILABLE·7
>   44                                                      자전거 조회 → AVAILABLE·7
>   45        키 조회 → 없음
>   46                                                      키 조회 → 없음
>   46                                                      확보 UPDATE 보냄
>   46        확보 UPDATE 보냄
>   53                                                      확보 UPDATE → 1행
>   74                                                      (상대가 잠금을 기다리는 것을 확인)
>   74                                                      승인 INSERT 보냄
>   75                                                      승인 INSERT → 1행
>   78                                                      COMMIT
>   78        확보 UPDATE → 0행 (31 ms 만에)
>   79                                                      응답 201 HELD AP-AF115C5F B17·8
>   110       자전거 조회 → HELD·8
>   111       키 조회 → AP-AF115C5F
>   112       응답 201 HELD AP-AF115C5F B17·8 (다시 돌려줌)
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  둘 다 201
>   통과  같은 승인 ID
>   통과  승인 1건·상태 전이 1회
> ```

> [!quote]- 원본: 시험 열한 가지의 결과 (PostgreSQL)
>
> ```text title="_실습/results/approval_test.pg.txt"
> PostgreSQL 17.12
> 통과  T1  처음 승인                                       201 / 승인 1건 / A/B17만 HELD·8
> 통과  T2  커밋 직후 응답 유실, 같은 요청 재전송           첫 응답은 못 받음 / 재전송도 201 / 최초 승인 ID / 총 1건·버전 8
> 통과  T3  두 사람이 같은 자전거를 경쟁                    한 명만 201 / 다른 한 명은 409 BIKE_UNAVAILABLE / 승인 1건·버전 8
> 통과  T4  같은 키로 다른 자전거                           409 KEY_REUSED / B18은 AVAILABLE·7 / 승인 1건
> 통과  T5  권한 없는 지역                                  403 / 응답에 다른 지역 정보 없음 / B 지역은 그대로
> 통과  T6  확보한 뒤 기록 전에 앱 예외, 이후 재시도        첫 시도는 500 / 직후에 원래 상태·승인 0건 / 재시도는 201 / 재시도 후 1건·버전 8
> 통과  T7  한 사람의 같은 요청 두 건이 겹침                둘 다 201 / 같은 승인 ID / 승인 1건·상태 전이 1회
> 통과  X1  반납 뒤: 다른 사람의 새 승인과 옛 키 재전송     반납됨 / U2의 새 승인은 버전 10 / 옛 키는 최초 결과(버전 8) / 옛 키가 상태를 안 바꿈
> 통과  X2  같은 키로 서로 다른 자전거 두 건이 겹침         하나는 201, 하나는 KEY_REUSED / 승인 1건, HELD 1대
> 통과  X3  커밋은 됐는데 서버와 DB 사이가 끊김             201 / 저장된 승인 ID / 승인 1건·버전 8
> 통과  X4  두 조회 사이에 같은 요청이 먼저 끝남            201 / 먼저 끝난 것과 같은 승인 ID / 승인 1건·버전 8
> ```

### 23.10 반납하고 다시 빌리면 버전이 또 올라요

![[DB-23_버전은_오르기만.svg]]

| 사건 | 상태 | 버전 | 조건 |
|---|---|---|---|
| 승인 | `AVAILABLE` → `HELD` | +1 | 내가 읽은 버전 그대로일 때 |
| 반납(또는 확보 취소) | `HELD` → `AVAILABLE` | +1 | **그 승인으로 확보한 버전** 그대로일 때 |

승인 기록은 "그때 승인했다"는 사실이라서 반납해도 지우지 않아요. 자전거가 `HELD`이고 **버전이 승인 당시 버전과 같으면** 지금도 유효한 승인이에요.

- **늦은 반납.** U1의 앱이 뒤늦게 반납을 한 번 더 보내도 버전이 8이 아니니 0행이에요. **남의 대여를 내 반납으로 끝내는 사고**를 조건 하나가 막아요.
- **늦은 재전송.** U1이 옛 키 `k1`을 다시 보내면 `AP001`과 버전 8, 곧 **그때의 답**을 돌려주고 자전거는 건드리지 않아요. 다시 빌리려면 앱이 새 키로 요청해야 해요.

**SQL: 그 승인으로 확보한 버전일 때만 반납하기**

```sql
-- (발췌)
UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'HELD' AND version_no = 8;
```

> [!quote]- SQL과 결과: 자전거마다 승인을 하나만 허용하면 다시 못 빌려요
>
> "한 자전거에 승인이 둘이면 안 되니까 자전거 ID에 유니크를 걸자"는 생각은 첫날만 맞아요. U1이 반납해도 U2는 영원히 B17을 못 빌려요.
>
> ```sql
> -- [23-05] 공통 (승인 DB) (오류 예상)
> CREATE TABLE approval_once (
>     tenant_id   VARCHAR(8) NOT NULL,
>     approval_id VARCHAR(24) NOT NULL,
>     rider_id    VARCHAR(24) NOT NULL,
>     bike_id     VARCHAR(24) NOT NULL,
>     PRIMARY KEY (tenant_id, approval_id),
>     UNIQUE (tenant_id, bike_id)
> );
> INSERT INTO approval_once VALUES ('A', 'AP001', 'U1', 'B17');
> -- U1이 반납했고, 이제 U2가 빌려요
> INSERT INTO approval_once VALUES ('A', 'AP002', 'U2', 'B17');
> DROP TABLE approval_once;
> ```
>
> **실행 결과 23-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> MySQL      ERROR 1062 (23000): Duplicate entry 'A-B17' for key
>                'approval_once.tenant_id'
> PostgreSQL ERROR:  duplicate key value violates unique constraint
>                "approval_once_tenant_id_bike_id_key"
>            DETAIL:  Key (tenant_id, bike_id)=(A, B17) already exists.
>            (SQLSTATE 23505)
> ```
>
> 유니크의 범위가 업무 규칙보다 넓었던 거예요. 우리 표의 유니크는 `(지역, 자전거, 승인 당시 버전)`이에요. "**같은 상태를** 두 번 승인하지 않는다"는 규칙이고, 반납하면 버전이 오르니 다음 승인과 부딪히지 않아요.

> [!quote]- SQL과 결과: 승인, 반납, 다시 승인
>
> ```sql
> -- [23-06] 공통 (승인 DB)
> DELETE FROM approval;
> UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7;
>
> BEGIN;
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17'
>   AND bike_state = 'AVAILABLE' AND version_no = 7;
> INSERT INTO approval VALUES ('A', 'AP001', 'U1', 'APPROVE', 'k1', 'B17', 8);
> COMMIT;
>
> -- 반납: AP001로 확보한 버전 8일 때만
> UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17'
>   AND bike_state = 'HELD' AND version_no = 8;
>
> BEGIN;
> UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
> WHERE tenant_id = 'A' AND bike_id = 'B17'
>   AND bike_state = 'AVAILABLE' AND version_no = 9;
> INSERT INTO approval VALUES ('A', 'AP002', 'U2', 'APPROVE', 'k5', 'B17', 10);
> COMMIT;
>
> SELECT a.approval_id, a.rider_id, a.held_version, b.bike_state, b.version_no,
>        CASE WHEN b.bike_state = 'HELD' AND b.version_no = a.held_version
>             THEN '유효' ELSE '지난 승인' END AS now_valid
> FROM approval AS a
> JOIN bike AS b ON b.tenant_id = a.tenant_id AND b.bike_id = a.bike_id
> ORDER BY a.approval_id;
> ```
>
> **실행 결과 23-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > DELETE FROM approval
> MySQL      Query OK, 0 rows affected
> PostgreSQL DELETE 0
>
> > UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7
> MySQL      Query OK, 0 rows affected (Rows matched: 3  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 3
>
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1 WHERE …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tena …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | approval_id | rider_id | held_version | bike_state | version_no | now_valid |
> |---|---|---:|---|---:|---|
> | AP001 | U1 | 8 | HELD | 10 | 지난 승인 |
> | AP002 | U2 | 10 | HELD | 10 | 유효 |

#### 규칙이 지켜졌는지 데이터만 보고 확인해요

"시험이 통과했다"와 별개로, 운영에서도 그대로 쓸 수 있는 조회를 갖춰 두세요.

**SQL: 근거 승인이 없는 자전거와 횟수가 안 맞는 자전거**

```sql
-- [23-07] 공통 (승인 DB)
-- 근거 승인이 없는데 확보된 자전거: 0행이어야 해요
SELECT b.tenant_id, b.bike_id FROM bike AS b
WHERE b.bike_state = 'HELD'
  AND NOT EXISTS (SELECT 1 FROM approval AS a
                  WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
                    AND a.held_version = b.version_no);

-- 상태가 바뀐 횟수와 승인 횟수: 모두 '일치'여야 해요
SELECT b.tenant_id, b.bike_id, b.version_no - 7 AS transitions,
       COUNT(a.approval_id) AS approvals,
       CASE WHEN b.version_no - 7 = 2 * COUNT(a.approval_id)
                 - CASE WHEN b.bike_state = 'HELD' THEN 1 ELSE 0 END
            THEN '일치' ELSE '불일치' END AS verdict
FROM bike AS b
LEFT JOIN approval AS a
  ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
GROUP BY b.tenant_id, b.bike_id, b.version_no, b.bike_state
ORDER BY b.tenant_id, b.bike_id;
```

**실행 결과 23-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

```text
(결과 0행)
```

| tenant_id | bike_id | transitions | approvals | verdict |
|---|---|---:|---:|---|
| A | B17 | 3 | 2 | 일치 |
| A | B18 | 0 | 0 | 일치 |
| B | B17 | 0 | 0 | 일치 |

승인마다 확보 +1과 반납 +1이 짝을 이루니 바뀐 횟수는 승인의 두 배예요. 아직 반납하지 않았으면 하나가 모자라요. B17은 승인 2건에 `HELD`이니 2×2−1=3으로 맞아요. 확인하고 바꾸던 첫 구현이라면 2번 바뀌었는데 승인이 2건이라 3과 어긋나요.

### 23.11 바깥 회사를 불러야 하면 "처리 중"을 적어요 (심화)

지금 구현에는 "처리 중"을 적는 표가 없어요. 겹친 요청은 자전거 줄이나 유니크 제약에서 **커밋될 때까지 기다리니까요.** 데이터베이스 안에서 몇 밀리초에 끝나는 일이라면 이것으로 충분해요.

결제 승인처럼 **중간에 바깥 회사를 불러야** 하면 그 몇 초 동안 트랜잭션을 열어 둘 수 없어요([[#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]). 먼저 "처리 중"을 적어 커밋하고, 바깥을 부르고, 결과를 적어요. 처리 중에 서버가 죽을 수 있으니 기한(lease)을 함께 적어요.

![[DB-23_기한과_시도.svg]]

모든 변경이 조건부 `UPDATE`예요. 이어받은 순간 `attempt_no`가 2가 됐으니, 늦게 깨어난 첫 서버의 결과는 버려져요.

- **바깥 회사를 두 번 부르는 것까지는 막지 못해요.** 첫 서버가 결제를 요청한 뒤 죽었을 수 있어요. 바깥에도 같은 멱등 키를 보내고, 이어받은 서버는 "이 키로 결제된 것이 있나요?"부터 물어야 해요. 결제 회사 Stripe의 API가 `Idempotency-Key`를 받는 까닭이에요.
- **겹친 요청에 무엇을 답할지 정하세요.** `PROCESSING`을 봤다면 "처리 중이니 잠시 뒤 같은 키로 다시 물어보세요"라고 알려 주고, 앱은 간격을 늘려 가며 정해진 횟수만 다시 물어요.

**SQL: 기한이 지났을 때만 이어받기**

```sql
-- (발췌)
UPDATE idempotency_request
SET attempt_no = 2, lease_until_utc = '2026-05-18 10:01:10'
WHERE tenant_id = 'A' AND rider_id = 'U1'
  AND operation_name = 'PAY' AND idem_key = 'k9'
  AND work_state = 'PROCESSING' AND attempt_no = 1
  AND lease_until_utc < '2026-05-18 10:00:40';
```

> [!quote]- SQL과 결과: 처리 중, 이어받기, 늦은 결과
>
> ```sql
> -- [23-08] 공통 (승인 DB) (오류 예상)
> CREATE TABLE idempotency_request (
>     tenant_id       VARCHAR(8)   NOT NULL,
>     rider_id        VARCHAR(24)  NOT NULL,
>     operation_name  VARCHAR(16)  NOT NULL,
>     idem_key        VARCHAR(64)  NOT NULL,
>     input_text      VARCHAR(200) NOT NULL,
>     work_state      VARCHAR(12)  NOT NULL,
>     attempt_no      INTEGER      NOT NULL,
>     lease_until_utc TIMESTAMP(0) NOT NULL,
>     result_text     VARCHAR(500),
>     PRIMARY KEY (tenant_id, rider_id, operation_name, idem_key),
>     CHECK (work_state IN ('PROCESSING', 'DONE')),
>     CHECK ((work_state = 'DONE' AND result_text IS NOT NULL)
>         OR (work_state = 'PROCESSING' AND result_text IS NULL))
> );
> -- 첫 요청: 10:00:30까지 내가 처리해요
> INSERT INTO idempotency_request
> VALUES ('A', 'U1', 'PAY', 'k9', 'rental=R02,amount=1000',
>         'PROCESSING', 1, '2026-05-18 10:00:30', NULL);
> -- 겹친 요청: 이미 누가 하고 있어요
> INSERT INTO idempotency_request
> VALUES ('A', 'U1', 'PAY', 'k9', 'rental=R02,amount=1000',
>         'PROCESSING', 1, '2026-05-18 10:00:35', NULL);
> -- 10:00:20의 재시도: 기한이 남아서 이어받지 못해요
> UPDATE idempotency_request
> SET attempt_no = 2, lease_until_utc = '2026-05-18 10:00:50'
> WHERE tenant_id = 'A' AND rider_id = 'U1'
>   AND operation_name = 'PAY' AND idem_key = 'k9'
>   AND work_state = 'PROCESSING' AND attempt_no = 1
>   AND lease_until_utc < '2026-05-18 10:00:20';
> -- 10:00:40의 재시도: 기한이 지나서 이어받아요
> UPDATE idempotency_request
> SET attempt_no = 2, lease_until_utc = '2026-05-18 10:01:10'
> WHERE tenant_id = 'A' AND rider_id = 'U1'
>   AND operation_name = 'PAY' AND idem_key = 'k9'
>   AND work_state = 'PROCESSING' AND attempt_no = 1
>   AND lease_until_utc < '2026-05-18 10:00:40';
> -- 죽은 줄 알았던 첫 서버가 뒤늦게 결과를 적으려 해요
> UPDATE idempotency_request
> SET work_state = 'DONE', result_text = '첫 서버의 결과'
> WHERE tenant_id = 'A' AND rider_id = 'U1'
>   AND operation_name = 'PAY' AND idem_key = 'k9'
>   AND work_state = 'PROCESSING' AND attempt_no = 1;
> -- 이어받은 서버가 결과를 적어요
> UPDATE idempotency_request
> SET work_state = 'DONE', result_text = 'PAID:PG-20260518-77'
> WHERE tenant_id = 'A' AND rider_id = 'U1'
>   AND operation_name = 'PAY' AND idem_key = 'k9'
>   AND work_state = 'PROCESSING' AND attempt_no = 2;
> SELECT work_state, attempt_no, result_text FROM idempotency_request;
> DROP TABLE idempotency_request;
> ```
>
> **실행 결과 23-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > INSERT INTO idempotency_request VALUES ('A', 'U1', 'PAY', 'k9', 'rental=R02 …
> MySQL      ERROR 1062 (23000): Duplicate entry 'A-U1-PAY-k9' for key
>                'idempotency_request.PRIMARY'
> PostgreSQL ERROR:  duplicate key value violates unique constraint
>                "idempotency_request_pkey"
>            DETAIL:  Key (tenant_id, rider_id, operation_name, idem_key)=(A, U1,
>                PAY, k9) already exists.
>            (SQLSTATE 23505)
>
> > UPDATE idempotency_request SET attempt_no = 2, lease_until_utc = '2026-05-1 …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
>
> > UPDATE idempotency_request SET attempt_no = 2, lease_until_utc = '2026-05-1 …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE idempotency_request SET work_state = 'DONE', result_text = '첫 서버 …
> MySQL      Query OK, 0 rows affected (Rows matched: 0  Changed: 0  Warnings: 0)
> PostgreSQL UPDATE 0
>
> > UPDATE idempotency_request SET work_state = 'DONE', result_text = 'PAID:PG- …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
> ```
>
> | work_state | attempt_no | result_text |
> |---|---:|---|
> | DONE | 2 | PAID:PG-20260518-77 |

### 23.12 실무로 넓히기

- **키는 버튼을 누를 때 만들고, 화면이 꺼져도 남겨요.** 앱이 재전송할 때 키를 새로 만들면 모든 것이 헛일이에요. 추측하기 어려운 무작위 값(예: UUID)을 쓰고, 이메일 같은 개인정보는 넣지 않아요.
- **키를 언제까지 기억할지 정해요.** 승인 기록을 오래된 것부터 지우면 그 키는 처음 보는 키가 돼요. Stripe는 v1 API의 키를 최소 24시간 뒤에 지운다고 적어 두었어요. 앱이 재시도를 포기하는 시간보다 넉넉히 길어야 해요.
- **확보한 채 안 타는 사람.** 승인만 받고 잠금을 안 열면 자전거가 묶여요. 기본 스키마에는 시각이 없으니 만료를 넣으려면 `approval`에 승인 시각과 만료 시각을 더하고, 만료된 확보를 푸는 일도 "버전이 그대로일 때만" 조건부로 해요. 막 잠금을 연 사람과 만료 작업이 부딪힐 수 있으니까요.
- **유니크 위반을 흐름으로 쓰지 않는 길도 있어요.** PostgreSQL의 `INSERT … ON CONFLICT DO NOTHING`은 오류 없이 0행을 돌려줘서 트랜잭션이 중단되지 않아요. MySQL의 `INSERT IGNORE`는 비슷해 보이지만 다른 오류까지 경고로 낮추니 조심하세요. [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]에서 비교해요.
- **데이터베이스 하나로 안 되는 것.** 자전거의 실제 자물쇠를 여는 일은 이 트랜잭션에 들어올 수 없어요. 승인이 커밋된 뒤 "열어라"를 보내고, 실패하면 확보를 푸는 일은 별도의 과정이에요. 커밋과 메시지 전송을 함께 지키려면, 보낼 메시지를 같은 트랜잭션의 표에 적어 두고 따로 보내는 방법(아웃박스)을 써요.

### 23.13 직접 해 보기

- **네 상황의 응답과 상태.** 매번 모두 `AVAILABLE`, 7에서 시작해요. 서버의 응답과 최종 상태를 적으세요.

| 상황 | 먼저 한 일 | 이어서 온 요청 |
|---|---|---|
| 남이 같은 키를 씀 | U1이 k1로 B17 승인 | U2가 k1로 B18 |
| 같은 사람이 새 키로 | U1이 k1로 B17 승인 | U1이 k2로 B17 |
| 반납한 뒤 옛 키로 | U1이 k1로 B17 승인, 반납 | U1이 k1로 B17 |
| 실패한 키로 다시 | U1의 k1 요청이 409를 받고, 자전거가 반납됨 | U1이 k1로 다시 |

- **먼저 잠그면 어떨까요?** 동료가 "`SELECT … FOR UPDATE`로 자전거를 잠그고 확인한 다음 바꾸자"고 해요. 둘 다 승인되던 문제가 풀리나요? 조건부 `UPDATE`와 비교해 좋은 점과 나쁜 점을 적으세요.
- **쿠폰 발급 만들기.** "쿠폰은 100장, 한 사람에 한 장." 표 둘과 문장 둘로 두 규칙을 지키세요. 어떤 규칙을 어느 문장이 지키는지 표시하세요.

> [!success]- 해설: 키의 범위에 사용자가 있고, 실패는 저장하지 않아요
>
> | 상황 | 응답 | 까닭 |
> |---|---|---|
> | 남이 같은 키를 씀 | 201 | 사용자가 다르면 다른 키예요. B17과 B18이 모두 `HELD`, 8이고 승인 2건이에요 |
> | 같은 사람이 새 키로 | 409 `BIKE_UNAVAILABLE` | 새 키는 새 업무예요. 같은 사람이라고 봐주지 않아요 |
> | 반납한 뒤 옛 키로 | 201, **처음 승인**과 버전 8 | 자전거는 `AVAILABLE`, 9 그대로예요. 새로 빌리려면 새 키를 만들어야 해요 |
> | 실패한 키로 다시 | 201, 새 승인 | 실패는 저장하지 않기로 했어요 |

> [!success]- 해설: 풀리지만 줄을 더 오래 붙잡아요
> 두 번째 사람은 잠금을 기다렸다가 최신 상태인 `HELD`를 보고 포기해요.
>
> - **좋은 점.** 확인할 것이 많을 때 코드로 차근차근 판단할 수 있어요.
> - **나쁜 점.** 왕복이 한 번 늘고, 읽는 순간부터 커밋까지 줄을 붙잡아요.
> - **안 풀리는 것.** 늦게 온 쪽이 남인지 나의 중복인지는 잠금이 알려 주지 않아요. 멱등 키는 따로 필요해요.

> [!success]- 해설: 100장은 조건부 `UPDATE`가, 한 사람에 한 장은 유니크가 지켜요
> "100장"은 `remaining >= 1`이, "한 사람에 한 장"은 `(쿠폰, 사람)` 유니크(여기서는 기본키)가 지켜요. 두 문장을 한 트랜잭션에 넣었으니, 이미 받은 사람이라 걸리면 줄였던 재고도 돌아와서 1장이 남았어요.
>
> `(쿠폰, 사람)`이 이미 업무의 이름이라 멱등 키가 따로 없어도 중복 발급은 막혀요. 다만 재전송한 사람에게 "이미 받으셨어요"와 "발급됐어요" 중 무엇을 보여 줄지는 여전히 정해야 해요.
>
> ```sql
> -- [23-09] 공통 (승인 DB) (오류 예상)
> CREATE TABLE coupon_stock (
>     coupon_code VARCHAR(10) PRIMARY KEY,
>     remaining INTEGER NOT NULL, CHECK (remaining >= 0));
> CREATE TABLE coupon_issue (
>     coupon_code VARCHAR(10) NOT NULL, rider_id VARCHAR(24) NOT NULL,
>     PRIMARY KEY (coupon_code, rider_id));
> INSERT INTO coupon_stock VALUES ('SPRING', 1);
>
> BEGIN;
> UPDATE coupon_stock SET remaining = remaining - 1
> WHERE coupon_code = 'SPRING' AND remaining >= 1;
> INSERT INTO coupon_issue VALUES ('SPRING', 'U1');
> COMMIT;
>
> -- 같은 사람이 한 번 더 (재고를 하나 채워 두고)
> UPDATE coupon_stock SET remaining = 1 WHERE coupon_code = 'SPRING';
> BEGIN;
> UPDATE coupon_stock SET remaining = remaining - 1
> WHERE coupon_code = 'SPRING' AND remaining >= 1;
> INSERT INTO coupon_issue VALUES ('SPRING', 'U1');
> ROLLBACK;
> SELECT remaining, (SELECT COUNT(*) FROM coupon_issue) AS issued
> FROM coupon_stock;
> DROP TABLE coupon_issue;
> DROP TABLE coupon_stock;
> ```
>
> **실행 결과 23-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행
>
> ```text
> > UPDATE coupon_stock SET remaining = remaining - 1 WHERE coupon_code = 'SPRI …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE coupon_stock SET remaining = 1 WHERE coupon_code = 'SPRING'
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > UPDATE coupon_stock SET remaining = remaining - 1 WHERE coupon_code = 'SPRI …
> MySQL      Query OK, 1 row affected (Rows matched: 1  Changed: 1  Warnings: 0)
> PostgreSQL UPDATE 1
>
> > INSERT INTO coupon_issue VALUES ('SPRING', 'U1')
> MySQL      ERROR 1062 (23000): Duplicate entry 'SPRING-U1' for key
>                'coupon_issue.PRIMARY'
> PostgreSQL ERROR:  duplicate key value violates unique constraint
>                "coupon_issue_pkey"
>            DETAIL:  Key (coupon_code, rider_id)=(SPRING, U1) already exists.
>            (SQLSTATE 23505)
> ```
>
> | remaining | issued |
> |---:|---:|
> | 1 | 1 |

**맞았는지 판정하는 법.** "두 사람의 경쟁"과 "한 사람의 중복"을 각각 어느 문장이 막는지 짚고, 응답이 어디서 사라지든 같은 답이 나오는 까닭을 설명할 수 있으면 돼요.

더 풀어 보기: [[DB_연습문제#문제 30. 잔액이 음수가 되지 않게|문제 30]], [[DB_연습문제#문제 31. 같은 충전이 두 번 와도|문제 31]]

### 23.14 복습하고 넘어가기

**핵심 세 문장**

1. 확인과 변경을 한 문장으로 합친 조건부 `UPDATE`와 바뀐 줄 수가 두 사람의 경쟁을 막아요.
2. 멱등 키와 유니크 제약, 그리고 같은 트랜잭션에 저장한 결과가 한 사람의 중복과 응답 유실을 해결해요.
3. 0행이나 유니크 위반을 받으면 되돌리고 **새 트랜잭션에서** 원인을 확인한 뒤 답해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "트랜잭션으로 묶었으니 한 명만 승인된다" | 묶기만 하면 둘 다 승인돼요. **"아직 그대로일 때만"이라는 조건**이 있어야 해요 |
| "0행이면 품절이다" | 나의 중복 요청이 먼저 성공했을 수도 있어요 |
| "요청 ID로 중복을 막으면 된다" | 요청 ID는 보낼 때마다 바뀌어요. 바뀌지 않는 멱등 키가 필요해요 |
| "자전거 ID에 유니크를 걸면 안전하다" | 반납한 자전거를 다시 못 빌려요 |

**면접 질문.** "재고가 하나 남은 상품을 두 명이 동시에 주문하면 어떻게 처리하나요?" 이어지는 질문: "주문은 성공했는데 응답이 유실돼서 사용자가 다시 눌렀어요. 어떻게 되나요?" 모범 답변은 [[DB_면접_문제집#면접 23. 재고가 하나 남은 상품을 두 명이 동시에 주문하면 어떻게 처리하나요?|면접 23]]에 있어요.

**근거.** 기다렸던 `UPDATE`가 조건을 다시 확인하는 것은 PostgreSQL 17 [Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)에, MySQL의 변경 문장이 스냅샷이 아닌 최신 상태를 쓰는 것은 8.4 [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html)에 적혀 있어요. 멱등 키의 저장, 입력 비교, 보관 기간의 실제 예는 Stripe [Idempotent requests](https://docs.stripe.com/api/idempotent_requests)를 봤어요. 상태 코드와 오류 이름은 이 교재의 가상 서비스가 정한 계약이에요. 시험 결과는 모두 `ApprovalLab`과 이 장의 대본을 두 제품에서 직접 실행한 것이에요.

**다음 부로.** 6부에서는 겹치는 순간에도 지켜지는 승인을 만들었어요. 이제 이 서비스가 하루 24시간 돌아가요. 멈추지 않고 테이블을 바꾸고, 꺼져도 되살리고, 읽기 서버를 늘리고, 여러 지자체의 데이터를 갈라놓아야 해요. [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]부터 시작하는 [[DB-7부_운영_중인_데이터베이스_다루기|7부]]에서 그 일을 해요.
