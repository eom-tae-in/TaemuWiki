---
tags: [database]
---
# 4부. 데이터베이스가 보장하는 범위 ^part-4

이전: [[CC-3부_스레드가_늘어날_때_생기는_실제_문제|3부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계|5부]]

> [!abstract] 4부에서 할 수 있게 되는 일
> 모든 서버가 함께 보는 데이터베이스로 자전거를 지켜요. "트랜잭션에 넣었으니 안전하다"를 **무엇이, 어느 격리 수준에서, 어떤 오류로** 안전한지로 바꿔 말하게 돼요. MySQL 8.4와 PostgreSQL 17에서 같은 사건을 실행해 비교해요. 보호 카드([[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03|03장]])와 조건부로 바꾸기([[CC-2부_Java_메모리_모델과_동기화#^cc-05|05장]])를 알면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]] | 트랜잭션에 넣었는데 왜 중복 처리가 생길까? | 조건부 UPDATE와 유일 제약으로 승자를 한 명으로 정해요 |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-13\|13장]] | 같은 쿼리가 다른 값을 돌려주는 이유는? | 격리 수준마다 무엇이 보이는지 순서표로 설명해요 |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-14\|14장]] | 인덱스가 바뀌면 왜 잠금 범위도 달라질까? | 실제로 잠긴 것을 조회하고, 기다릴지 건너뛸지 골라요 |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]] | 서로 다른 행을 수정했는데 규칙이 왜 깨질까? | 여러 행에 걸친 규칙을 지키는 방법을 비교해 골라요 |

실험은 `_실습/`에서 DB를 켠 뒤 `./db/record.sh`로 다시 할 수 있어요. 실습 전용 DB이고, 데이터는 모두 가짜예요. 사건표 파일은 `_실습/db/`에, 결과는 `_실습/기록/db/`에 있어요. 두 세션이 서로 다른 연결을 쓰니 이 부의 증거 수준은 **실제 두 DB 세션**이에요.

---

## 12장. 트랜잭션에 넣었는데 왜 중복 처리가 생길까? ^cc-12

### 먼저 답부터

**트랜잭션은 내 변경을 묶어 줄 뿐, 내가 읽은 값이 그대로인지는 대신 확인해 주지 않기 때문이에요.**

![[cc-12-1_묶었는데_둘_다_승인.svg]]

- 트랜잭션은 "모두 되거나 모두 안 되거나"를 지켜요. **남과의 경쟁**은 따로 막아야 해요.
- UPDATE에 읽은 값을 조건으로 붙이고 **바뀐 행 수**를 확인해요. 0행이면 진 거예요.
- 유일 제약은 앱이 실수해도 두 번째 승인을 막는 **마지막 문**이에요.

### 어떤 일이 있었나요

> 대여 승인을 `@Transactional`로 묶었어요. 그런데 인기 있는 자전거에서 승인 기록이 두 건 나왔어요. 더 이상한 것은 자전거 표예요. "사용 불가"가 한 행뿐이라 멀쩡해 보여요.

이 장을 마치면 승인 SQL에서 승자를 정하는 줄을 가리킬 수 있어요. 표와 SELECT, UPDATE를 읽을 줄 알면 충분해요.

### 트랜잭션은 여러 문장을 하나로 묶어요

**트랜잭션**(transaction)은 함께 확정하거나 함께 없던 일로 하는 문장의 묶음이에요. 확정이 **커밋**(commit), 없던 일로 하는 것이 **롤백**(rollback)이에요. 따로 시작하지 않으면 DB는 문장 하나하나를 바로 커밋해요. 이것을 **자동 커밋**이라고 해요.

자전거를 사용 불가로 바꾼 직후, 승인을 넣기 전에 서버가 꺼졌어요.

![[cc-12-2_한쪽만_남은_변경.svg]]

자동 커밋에서는 아무도 빌리지 않은 자전거가 영영 사용 불가로 남아요. 이렇게 **원자성**(atomicity)이 없으면 혼자 실행해도 틀려요. 그래서 묶는 것은 꼭 필요해요. 다만 이것만으로는 부족해요.

> [!quote]- 사건표와 실행 기록 원본: 12-자동커밋
> ```text out=db/12-자동커밋
> [MySQL 8.4]
>   A  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE'  →  1행
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT COUNT(*) FROM approval  →  0
>   끝 SELECT b.bike_id, b.version_no, COUNT(a.approval_id) AS matching FROM bike b LEFT JOIN approval a ON a.tenant_id=b.tenant_id AND a.bike_id=b.bike_id AND a.held_version=b.version_no WHERE b.bike_state='HELD' GROUP BY b.tenant_id, b.bike_id, b.version_no HAVING COUNT(a.approval_id) <> 1  →  B17 8 0
>   B  BEGIN
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE'  →  1행
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   끝 SELECT COUNT(*) FROM approval  →  0
> [PostgreSQL 17]
>   A  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE'  →  1행
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT COUNT(*) FROM approval  →  0
>   끝 SELECT b.bike_id, b.version_no, COUNT(a.approval_id) AS matching FROM bike b LEFT JOIN approval a ON a.tenant_id=b.tenant_id AND a.bike_id=b.bike_id AND a.held_version=b.version_no WHERE b.bike_state='HELD' GROUP BY b.tenant_id, b.bike_id, b.version_no HAVING COUNT(a.approval_id) <> 1  →  B17 8 0
>   B  BEGIN
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE'  →  1행
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   끝 SELECT COUNT(*) FROM approval  →  0
> ```

### 자전거 한 행만 보면 두 명을 찾지 못해요

실습에서 쓸 표는 두 개예요. **지금 상태**를 담는 `bike`와, **있었던 일**을 담는 `approval`이에요.

| 표 | 담는 것 | 두 명이 승인되면 |
|---|---|---|
| `bike` | 지금 상태와 번호. `사용 가능·7`에서 `사용 불가·8`로 | 똑같이 `사용 불가·8`. **흔적이 없어요** |
| `approval` | 누가, 어떤 요청으로, 몇 번째로 빌렸나 | 8번이 **두 건** |

상태는 덮어쓰면 과거가 사라져요. 그래서 중복을 찾으려면 이력이 있어야 해요. 지금 상태와 이력이 맞는지 묻는 SQL을 만들어 두면 언제든 확인할 수 있어요.

**SQL: 사용 불가인데 그 번호의 승인이 정확히 한 건이 아닌 자전거 찾기**

```sql
SELECT b.tenant_id, b.bike_id, b.version_no, COUNT(a.approval_id) AS matching
FROM bike AS b
LEFT JOIN approval AS a
  ON a.tenant_id = b.tenant_id
 AND a.bike_id = b.bike_id
 AND a.held_version = b.version_no
WHERE b.bike_state = 'HELD'
GROUP BY b.tenant_id, b.bike_id, b.version_no
HAVING COUNT(a.approval_id) <> 1;
```

정상이면 결과가 없어요. 서버가 꺼진 실험에서는 `B17 8 0`이 나왔어요. 8번으로 사용 불가인데 승인이 0건이라는 뜻이에요. 검사가 정말 오류를 찾는지도 이렇게 확인해 둬야 해요.

> [!quote]- 표와 검사 SQL 원본: schema.sql, check.sql
> ```sql src=schema.sql
> -- 지시서의 자전거와 승인. 두 DB에서 똑같이 만들어요
> DROP TABLE IF EXISTS approval;
> DROP TABLE IF EXISTS bike;
> CREATE TABLE bike (
>     tenant_id VARCHAR(8) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     bike_state VARCHAR(12) NOT NULL,
>     version_no INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, bike_id),
>     CHECK (bike_state IN ('AVAILABLE', 'HELD')),
>     CHECK (version_no >= 0)
> );
> CREATE TABLE approval (
>     tenant_id VARCHAR(8) NOT NULL,
>     approval_id VARCHAR(24) NOT NULL,
>     rider_id VARCHAR(24) NOT NULL,
>     operation_name VARCHAR(16) NOT NULL,
>     idem_key VARCHAR(64) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     held_version INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, approval_id),
>     CONSTRAINT uk_approval_command
>         UNIQUE (tenant_id, rider_id, operation_name, idem_key),
>     CONSTRAINT uk_approval_hold UNIQUE (tenant_id, bike_id, held_version),
>     CONSTRAINT fk_approval_bike FOREIGN KEY (tenant_id, bike_id)
>         REFERENCES bike (tenant_id, bike_id)
> );
> INSERT INTO bike (tenant_id, bike_id, bike_state, version_no) VALUES
>     ('A', 'B17', 'AVAILABLE', 7),
>     ('A', 'B18', 'AVAILABLE', 7),
>     ('B', 'B17', 'AVAILABLE', 7);
> ```
> ```sql src=check.sql
> -- 사용 불가인데 그 번호의 승인이 정확히 한 건이 아닌 자전거
> SELECT b.tenant_id, b.bike_id, b.version_no, COUNT(a.approval_id) AS matching
> FROM bike AS b
> LEFT JOIN approval AS a
>   ON a.tenant_id = b.tenant_id
>  AND a.bike_id = b.bike_id
>  AND a.held_version = b.version_no
> WHERE b.bike_state = 'HELD'
> GROUP BY b.tenant_id, b.bike_id, b.version_no
> HAVING COUNT(a.approval_id) <> 1;
> -- 자전거보다 앞선 번호를 가진 승인, 또는 사용 가능인데 지금 번호의 승인이 있는 것
> SELECT a.tenant_id, a.approval_id, a.bike_id, a.held_version
> FROM approval AS a
> JOIN bike AS b ON b.tenant_id = a.tenant_id AND b.bike_id = a.bike_id
> WHERE a.held_version > b.version_no
>    OR (a.held_version = b.version_no AND b.bike_state <> 'HELD');
> ```

### 늦은 사람을 막을 곳은 두 군데예요

#### 실행 직전: 둘 다 사용 가능을 읽었어요

두 세션이 각자의 트랜잭션에서 `사용 가능·7`을 읽었어요. A가 자전거를 바꾸고 승인을 넣어요. B도 똑같이 해요. B에게는 무슨 일이 생길까요?

#### 실행 직후: 막을 것이 없으면 두 건이에요

![[cc-12-3_누가_둘째를_막나.svg]]

두 DB의 결과가 같았어요. 셋 모두 B의 UPDATE는 A가 커밋할 때까지 **기다렸어요.** 기다렸다고 막힌 것은 아니에요. 조건이 없으면 기다린 뒤에 그대로 덮어써요.

유일 제약이 막은 경우, B의 트랜잭션에는 "자전거를 바꿨다"가 남아 있어요. 그래서 오류를 받으면 **꼭 롤백**해요. 오류가 난 승인만 빼고 커밋하면 안 돼요.

> [!quote]- 실행 기록 원본: T3 세 가지
> ```text out=db/12-T3-제약없이
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',8)  →  1행
>   B  COMMIT
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval ORDER BY approval_id  →  R1 U1 8 / R2 U2 8
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',8)  →  1행
>   B  COMMIT
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval ORDER BY approval_id  →  R1 U1 8 / R2 U2 8
> ```
> ```text out=db/12-T3-조건없이
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',8)  →  오류 23000 (1062): Duplicate entry 'A-B17-8' for key 'approval.uk_approval_hold'
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval  →  R1 U1 8
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',8)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_hold"
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval  →  R1 U1 8
> ```
> ```text out=db/12-T3-조건부
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval  →  R1 U1 8
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=7  →  기다림: A의 잠금
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  ROLLBACK
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT approval_id, rider_id, held_version FROM approval  →  R1 U1 8
> ```

### 조건부 UPDATE는 바꾸는 순간에 다시 확인해요

![[cc-12-4_기다렸다가_0행.svg]]

**SQL: 읽은 번호가 그대로일 때만 바꾸기**

```sql
UPDATE bike
SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'AVAILABLE' AND version_no = 7;
```

CAS([[CC-2부_Java_메모리_모델과_동기화#^cc-05|05장]])와 같은 생각이에요. 확인과 변경이 문장 하나라 틈이 없어요. **1행이면 이겼고, 0행이면 졌어요.** 바뀐 행 수를 버리면 졌는데도 승인을 넣게 되니, 이 숫자를 확인하는 코드까지가 한 세트예요.

`bike_state = 'AVAILABLE'`만 걸어도 이 경쟁은 막아요. 번호까지 거는 이유는 그사이 누가 빌렸다가 반납한 경우([[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00|00장]]) 때문이에요. 상태는 돌아와도 번호는 돌아오지 않아요.

**정확히 말하면** 두 가지를 조심해요.
- 이 동작은 기본 격리 수준에서 본 거예요. PostgreSQL을 `REPEATABLE READ`로 올리면 0행이 아니라 **오류**로 알려 줘요([[CC-4부_데이터베이스가_보장하는_범위#^cc-13|13장]]).
- MySQL은 "찾은 행 수"와 "값이 정말 달라진 행 수"를 구분해요. JDBC는 찾은 행 수를 주고, 콘솔의 `Changed`는 달라진 행 수예요. 번호를 늘 1 올리면 둘이 같아져서 헷갈리지 않아요.

### 제약은 앱이 잊어도 지켜요

| 제약 | 지키는 것 | 못 지키는 것 | 어기면 (MySQL / PostgreSQL) |
|---|---|---|---|
| 기본키 `(지역, 자전거)` | 같은 자전거가 두 행이 되지 않음 | 상태가 맞는지 | 1062 / 23505 |
| 유일 `(지역, 자전거, 번호)` | 한 번의 확보에 승인 한 건 | 번호 8과 9에 한 건씩 두 명 | 1062 / 23505 |
| 유일 `(지역, 회원, 명령, 키)` | 같은 요청의 승인 한 건([[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]]) | 키를 새로 만들어 보낸 요청 | 1062 / 23505 |
| CHECK | 한 행 안의 값의 모양 | 다른 행과 비교하는 규칙([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]) | 3819 / 23514 |
| 외래키 | 없는 자전거의 승인 | 그 자전거를 빌릴 수 있는지 | 1452 / 23503 |

유일 제약을 어기면 두 제약 모두 같은 코드가 나와요. "이미 처리한 요청"인지 "남이 먼저 가져간 자전거"인지는 **제약의 이름**으로 구분해요. 그래서 제약에 이름을 붙였어요.

### 오류를 받고도 커밋하면 반쪽이 남을 수 있어요

자전거를 바꾼 뒤 승인 INSERT를 실패하게 하고, 오류를 무시한 채 커밋했어요.

![[cc-12-5_오류를_무시하고_커밋.svg]]

MySQL은 실패한 **문장만** 되돌리고 트랜잭션을 이어 가요. PostgreSQL은 트랜잭션이 망가진 것으로 보고, 끝낼 때까지 조회도 `25P02` 오류로 거절해요. 어느 쪽이든 규칙은 하나예요. **오류를 받으면 롤백하고, 필요한 조회는 새 트랜잭션에서 해요.**

> [!quote]- 실행 기록 원본: 제약과 오류 뒤의 트랜잭션
> ```text out=db/12-제약
> [MySQL 8.4]
>   A  INSERT INTO bike VALUES ('A','B17','AVAILABLE',0)  →  오류 23000 (1062): Duplicate entry 'A-B17' for key 'bike.PRIMARY'
>   A  UPDATE bike SET bike_state='BROKEN' WHERE tenant_id='A' AND bike_id='B17'  →  오류 HY000 (3819): Check constraint 'bike_chk_1' is violated.
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B99',1)  →  오류 23000 (1452): Cannot add or update a child row: a foreign key constraint fails (`moduta`.`approval`, CONSTRAINT `fk_approval_bike` FOREIGN KEY (`tenant_id`, `bike_id`) REFERENCES `bike` (`tenant_id`, `bike_id`))
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  오류 23000 (1062): Duplicate entry 'A-U1-APPROVE-k1' for key 'approval.uk_approval_command'
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   끝 SELECT approval_id, bike_id, held_version FROM approval  →  R1 B17 8
> [PostgreSQL 17]
>   A  INSERT INTO bike VALUES ('A','B17','AVAILABLE',0)  →  오류 23505: duplicate key value violates unique constraint "bike_pkey"
>   A  UPDATE bike SET bike_state='BROKEN' WHERE tenant_id='A' AND bike_id='B17'  →  오류 23514: new row for relation "bike" violates check constraint "bike_bike_state_check"
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B99',1)  →  오류 23503: insert or update on table "approval" violates foreign key constraint "fk_approval_bike"
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   A  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_command"
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   끝 SELECT approval_id, bike_id, held_version FROM approval  →  R1 B17 8
> ```
> ```text out=db/12-오류뒤
> [MySQL 8.4]
>   A  BEGIN
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B99',8)  →  오류 23000 (1452): Cannot add or update a child row: a foreign key constraint fails (`moduta`.`approval`, CONSTRAINT `fk_approval_bike` FOREIGN KEY (`tenant_id`, `bike_id`) REFERENCES `bike` (`tenant_id`, `bike_id`))
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
>   A  COMMIT
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   끝 SELECT COUNT(*) FROM approval  →  0
> [PostgreSQL 17]
>   A  BEGIN
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B99',8)  →  오류 23503: insert or update on table "approval" violates foreign key constraint "fk_approval_bike"
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  오류 25P02: current transaction is aborted, commands ignored until end of transaction block
>   A  COMMIT
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   끝 SELECT COUNT(*) FROM approval  →  0
> ```

### 무엇을 고를까요

| 보호 카드 | 조건부 UPDATE + 유일 제약, 한 트랜잭션 |
|---|---|
| 무엇을 지키나 | 자전거 한 대의 한 번 확보에 승인 한 건, 상태와 이력이 함께 바뀌는 것 |
| 어디까지 지키나 | 이 DB를 쓰는 **모든 서버** |
| 언제 결정되나 | UPDATE가 1행일 때 이길 자격이 생기고, **커밋**에서 확정돼요 |
| 지면 어떻게 하나 | 0행이면 새 트랜잭션에서 이유를 확인해 "이미 나갔어요"라고 답해요 |
| 남는 위험 | 여러 행에 걸친 규칙([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]), 응답이 사라진 재시도([[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]]), DB 밖의 장치와 메시지([[CC-7부_여러_인스턴스와_분산_환경#^cc-26\|26장]]) |

**상황별로 고르기**

| 하려는 일 | 고를 것 |
|---|---|
| 한 행을 보고 그 행을 바꾸기 | 조건부 UPDATE |
| 없을 때만 새로 만들기 | 유일 제약 + 그냥 INSERT |
| 바꾸기 전에 오래 계산하거나 여러 행을 보기 | 먼저 잠그기([[CC-4부_데이터베이스가_보장하는_범위#^cc-14\|14장]]) 또는 공통 행([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 반납 UPDATE를 써 보세요. U1이 8번 확보를 반납해 9가 되고, U2가 10으로 다시 빌렸어요. 그 뒤에 늦게 도착한 U1의 반납이 U2의 자전거를 풀어 버리지 않아야 해요. [[CC_연습문제#^ex-12|연습문제 12]] · [[CC_연습문제_해설#^sol-12|해설 12]]

**면접 질문**: "트랜잭션으로 묶었는데도 재고가 음수가 될 수 있나요?" [[CC_면접_질문#^iv-12|면접 질문 12]]
- 꼬리 질문: 조건부 UPDATE에서 0행이 나오면 어떤 경우들인가요?
- 꼬리 질문: 유일 제약이 있는데 조건부 UPDATE도 필요한가요?

**핵심 세 문장**
1. 트랜잭션은 내 변경을 묶고, 남과의 경쟁은 조건과 제약이 막아요.
2. UPDATE의 조건에 읽은 번호를 넣고, 1행인지 확인하고, 오류면 통째로 롤백해요.
3. 지금 상태만으로는 중복을 못 찾으니 이력을 남기고, 둘을 비교하는 SQL을 둬요.

**다음 장으로 넘어갈 기준**: B가 0행을 받는 순간을 순서표에 표시할 수 있으면 돼요. 그런데 A가 커밋했는데도 B가 계속 옛 값을 보는 일이 있어요. B는 언제의 값을 읽는 걸까요?

### 출처

- 오류가 문장만 되돌리는지, 트랜잭션을 되돌리는지: [MySQL 8.4 InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html)
- 기다린 뒤 조건을 다시 평가하는 규칙: [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)
- 직접 실행(실제 두 DB 세션): `12-자동커밋`, `12-T3-조건없이`, `12-T3-제약없이`, `12-T3-조건부`, `12-제약`, `12-오류뒤`. 서버가 꺼진 것은 두 번째 문장을 보내지 않고 연결을 닫아 흉내 냈어요

---

## 13장. 같은 쿼리가 다른 값을 돌려주는 이유는? ^cc-13

### 먼저 답부터

**DB는 값을 덮지 않고 새 버전을 쌓아 두고, 격리 수준에 따라 어느 시점의 버전을 보여 줄지 정하기 때문이에요.**

![[cc-13-1_같은_쿼리_다른_값.svg]]

- `READ COMMITTED`는 **문장마다**, `REPEATABLE READ`는 **트랜잭션의 첫 조회에서** 사진을 찍어요.
- 사진이 안정적이어도 **쓰는 순간의 경쟁**은 남아요. 막는 방법이 DB마다 달라요.
- 격리 수준의 이름만 보고 판단하지 말고, 쓰는 DB에서 순서표를 실행해 보세요.

### 어떤 일이 있었나요

> 정산 배치가 자전거 대수를 두 번 세는데 두 값이 달라요. 격리 수준을 `REPEATABLE READ`로 올렸더니 두 값은 같아졌어요. 그런데 이번에는 두 관리자가 함께 고친 요금 하나가 사라졌어요.

이 장을 마치면 순서표를 보고 각 SELECT가 읽을 값을 적을 수 있어요. 조건부 UPDATE([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])를 알면 충분해요.

### 옛 버전을 남겨 두고 골라 보여요

![[cc-13-2_값은_덮지_않고_쌓여요.svg]]

이 방식을 **MVCC**(multi-version concurrency control, 다중 버전 동시성 제어)라고 해요. 덕분에 읽는 쪽은 쓰는 쪽을 기다리지 않고, 쓰는 쪽도 읽는 쪽을 기다리지 않아요. 대신 "내가 읽은 값이 **지금도** 그 값"이라는 보장은 없어요.

어느 시점까지 확정된 것을 볼지 정한 것이 **스냅샷**이에요. 여기서는 사진이라고 부를게요.

| 격리 수준 | 사진을 찍는 때 | 기본값인 DB |
|---|---|---|
| `READ UNCOMMITTED` | 찍지 않고 확정 전 값도 봐요. PostgreSQL에서는 `READ COMMITTED`와 같아요 | |
| `READ COMMITTED` | 문장마다 | PostgreSQL |
| `REPEATABLE READ` | 트랜잭션의 첫 조회 | MySQL |
| `SERIALIZABLE` | 하나씩 실행한 것과 같은 결과만 허락해요 | |

**정확히 말하면** 사진은 `BEGIN`에서 찍히지 않아요. A가 `BEGIN`만 하고 있는 동안 B가 8로 바꾸면, A의 첫 조회는 두 DB 모두 7이 아니라 8을 읽었어요. 그다음 B가 9로 바꿔도 A는 계속 8을 봤어요.

> [!quote]- 실행 기록 원본: 사진을 찍는 때와 다시 읽기
> ```text out=db/13-사진찍는때
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   B  UPDATE bike SET bike_state='AVAILABLE', version_no=9 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   A  COMMIT
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   B  UPDATE bike SET bike_state='AVAILABLE', version_no=9 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   A  COMMIT
> ```
> ```text out=db/13-다시읽기
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   A  COMMIT
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  COMMIT
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   A  COMMIT
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  COMMIT
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> ```

### 이름이 붙은 다섯 가지 틀림

| 이름 | 무슨 일인가요 | 대여소에서는 |
|---|---|---|
| **더티 리드** | 확정되지 않은 값을 읽어요 | 취소될 승인을 보고 "나갔다"고 안내 |
| **반복 불가능 읽기** | 같은 행을 다시 읽었더니 달라요 | 확인한 요금과 계산한 요금이 다름 |
| **팬텀** | 같은 조건으로 다시 찾았더니 행이 늘거나 줄어요 | 셀 때마다 대수가 다름 |
| **갱신 유실** | 늦게 쓴 값이 먼저 쓴 값을 덮어요 | 두 번 더했는데 한 번만 늘어남 |
| **쓰기 편향** | 서로 다른 행을 고쳤는데 합친 규칙이 깨져요 | 마지막 대여소가 둘 다 닫힘([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]) |

앞의 셋은 **읽기**가 흔들리는 문제이고, 뒤의 둘은 읽은 것을 믿고 **썼을 때**의 문제예요. 격리 수준을 한 단계 올려도 뒤의 둘은 남을 수 있어요.

#### 실행 직전: 두 DB에서 똑같이 해 봐요

다섯 가지를 격리 수준마다 실행했어요. `REPEATABLE READ`에서는 무엇이 남을까요? 두 DB의 답이 같을까요?

#### 실행 직후: 같은 이름인데 갱신 유실의 답이 달라요

![[cc-13-3_무엇이_보였나.svg]]

RU, RC, RR, SER는 `READ UNCOMMITTED`부터 `SERIALIZABLE`까지의 줄임말이고, 줄표는 실행하지 않은 칸이에요. "생김"은 이 순서에서 **일어날 수 있다**는 증거예요. "없음"은 이 순서에서 안 나왔다는 뜻이고, 안 나온다고 말할 근거는 각 DB의 문서예요.

> [!quote]- 실행 기록 원본: 더티 리드와 팬텀
> ```text out=db/13-더티리드
> [MySQL 8.4 · READ UNCOMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   A  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  COMMIT
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  COMMIT
> [PostgreSQL 17 · READ UNCOMMITTED]
>   A  BEGIN ISOLATION LEVEL READ UNCOMMITTED
>   B  BEGIN ISOLATION LEVEL READ UNCOMMITTED
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  COMMIT
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  COMMIT
> ```
> ```text out=db/13-팬텀
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   B  INSERT INTO bike VALUES ('A','B19','AVAILABLE',0)  →  1행
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  3
>   A  COMMIT
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   B  INSERT INTO bike VALUES ('A','B19','AVAILABLE',0)  →  1행
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   A  COMMIT
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   B  INSERT INTO bike VALUES ('A','B19','AVAILABLE',0)  →  1행
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  3
>   A  COMMIT
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   B  INSERT INTO bike VALUES ('A','B19','AVAILABLE',0)  →  1행
>   A  SELECT COUNT(*) FROM bike WHERE tenant_id='A' AND bike_state='AVAILABLE'  →  2
>   A  COMMIT
> ```

### 갱신 유실은 DB마다 다르게 알려 줘요

![[cc-13-4_덮어쓴_더하기.svg]]

PostgreSQL의 `REPEATABLE READ`는 "내 사진 뒤에 남이 확정한 행은 못 고친다"는 규칙이 있어서 오류로 알려 줘요. MySQL의 `REPEATABLE READ`에는 그런 검사가 없어서 조용히 덮어써요. 두 DB 모두 `READ COMMITTED`에서는 덮어썼어요.

그래서 **어느 DB, 어느 격리 수준이든** 통하는 방법을 쓰는 것이 안전해요.

| 방법 | 예 |
|---|---|
| 읽지 말고 DB에게 계산시키기 | `SET version_no = version_no + 1` |
| 읽은 값을 조건으로 걸기 | `WHERE … AND version_no = 7`([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]]) |
| 먼저 잠그고 읽기 | `SELECT … FOR UPDATE`([[CC-4부_데이터베이스가_보장하는_범위#^cc-14\|14장]]) |

> [!quote]- 실행 기록 원본: 갱신 유실
> ```text out=db/13-갱신유실
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> [MySQL 8.4 · SERIALIZABLE]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: B의 잠금
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  오류 40001 (1213): Deadlock found when trying to get lock; try restarting transaction
>   A  (기다림이 끝남)  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 40001: could not serialize access due to concurrent update
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> [PostgreSQL 17 · SERIALIZABLE]
>   A  BEGIN ISOLATION LEVEL SERIALIZABLE
>   B  BEGIN ISOLATION LEVEL SERIALIZABLE
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 40001: could not serialize access due to concurrent update
>   B  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  8
> ```

### MySQL에서는 한 트랜잭션에 두 시점이 섞여요

![[cc-13-5_조회는_옛것_갱신은_새것.svg]]

내 화면에는 7이었는데 1을 더했더니 21이 됐어요. MySQL의 사진은 **일반 SELECT에만** 쓰이고, UPDATE와 `FOR UPDATE`는 지금 확정된 값을 봐요. 그래서 "SELECT로 확인하고, 그 판단으로 UPDATE"를 하면 확인한 시점과 바꾼 시점이 어긋나요.

같은 순서에서 PostgreSQL은 `40001` 오류를 냈어요. 섞인 채로 진행하게 두지 않아요.

조건부 UPDATE로 졌을 때도 차이가 나요.

| `REPEATABLE READ`에서 조건부 UPDATE로 짐 | MySQL | PostgreSQL |
|---|---|---|
| UPDATE의 결과 | 0행 | 오류 40001 |
| 같은 트랜잭션에서 다시 SELECT | **여전히 사용 가능·7** | 25P02 오류 |
| 롤백하고 새로 SELECT | 사용 불가·8 | 사용 불가·8 |

졌는데 다시 읽으니 "사용 가능"이라고 나오는 것이 함정이에요. **왜 졌는지는 새 트랜잭션에서 확인하세요.**

> [!quote]- 실행 기록 원본: 섞인 시점과 진 뒤의 조회
> ```text out=db/13-옛사진과새값
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=20 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  21
>   A  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  21
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=20 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  UPDATE bike SET version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17'  →  오류 40001: could not serialize access due to concurrent update
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  오류 25P02: current transaction is aborted, commands ignored until end of transaction block
>   A  COMMIT
>   끝 SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  20
> ```
> ```text out=db/13-조건부와격리
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   B  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
>   B  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  AVAILABLE 7
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  1행
>   B  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17' AND version_no=7  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 40001: could not serialize access due to concurrent update
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  오류 25P02: current transaction is aborted, commands ignored until end of transaction block
>   B  ROLLBACK
>   B  SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 8
> ```

### 무엇을 고를까요

| 보호 카드 | `REPEATABLE READ` 읽기 |
|---|---|
| 무엇을 지키나 | 한 트랜잭션의 여러 조회가 같은 시점을 보는 것 |
| 어디까지 지키나 | 그 트랜잭션의 일반 SELECT |
| 언제 결정되나 | 첫 조회를 한 순간의 사진 |
| 지면 어떻게 하나 | 읽기만 하면 질 일이 없어요. 쓰다가 40001이면 처음부터 다시 해요 |
| 남는 위험 | 쓰기 편향, MySQL의 갱신 유실. 오래 열어 두면 옛 버전이 쌓여요 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 한 행을 확인하고 바꾸는 보통의 요청 | DB의 기본 격리 수준 + 조건부 UPDATE |
| 여러 번 읽어 숫자가 맞아야 하는 보고서 | `REPEATABLE READ`로 읽기만 하는 짧은 트랜잭션 |
| 여러 행에 걸친 규칙 | `SERIALIZABLE`과 재시도, 또는 공통 행([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: B17과 B18의 번호를 SELECT 두 번으로 나눠 읽는 사이에 다른 세션이 둘 다 8로 바꿨어요. 두 번째 SELECT의 값을 격리 수준마다 예측하고, `READ COMMITTED`에서도 같은 시점을 보게 고쳐 보세요. [[CC_연습문제#^ex-13|연습문제 13]] · [[CC_연습문제_해설#^sol-13|해설 13]]

**면접 질문**: "`REPEATABLE READ`면 갱신 유실이 막히나요?" [[CC_면접_질문#^iv-13|면접 질문 13]]
- 꼬리 질문: `BEGIN`을 한 뒤 1분 동안 아무것도 안 했어요. 첫 SELECT는 언제의 값을 보나요?
- 꼬리 질문: 격리 수준을 가장 높게 올리면 되지 않나요?

**핵심 세 문장**
1. 읽기는 사진을 보고, 쓰기는 지금 값과 부딪혀요. 그래서 읽은 것을 믿고 쓰면 틈이 생겨요.
2. 같은 `REPEATABLE READ`라도 MySQL은 덮어쓰고 PostgreSQL은 오류를 내요.
3. 졌거나 오류가 났으면 롤백하고 새 트랜잭션에서 다시 봐요.

**다음 장으로 넘어갈 기준**: 순서표를 보고 두 격리 수준의 SELECT 값을 적을 수 있으면 돼요. 그런데 먼저 잠그고 읽으면 다 해결될 것 같아요. 잠금은 정확히 어디에 걸릴까요?

### 출처

- 첫 조회에서 정해지는 사진, 격리 수준마다의 잠금, `SERIALIZABLE`의 SELECT: [MySQL 8.4 Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html)
- 사진이 SELECT에만 쓰이고 DML에는 아닐 수 있음: [MySQL 8.4 Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html)
- `READ UNCOMMITTED`의 실제 동작, `40001`의 규칙, 통째로 다시 하기: [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)
- 직접 실행(실제 두 DB 세션): `13-`으로 시작하는 사건표 일곱 개

---

## 14장. 인덱스가 바뀌면 왜 잠금 범위도 달라질까? ^cc-14

### 먼저 답부터

**MySQL은 조건에 맞는 행만이 아니라, 그 행을 찾느라 지나간 자리까지 잠글 수 있기 때문이에요.**

![[cc-14-1_찾느라_만진_행까지.svg]]

- 같은 UPDATE라도 **어떤 길로 찾았는지**(실행 계획)에 따라 남이 막히는 범위가 달라요.
- 평범한 SELECT는 막히지 않아요. 잠금은 **바꾸려는 사람끼리** 부딪혀요.
- 아직 없는 것은 행 잠금으로 못 지켜요. **유일 제약에 맡기고 바로 넣어요.**

### 어떤 일이 있었나요

> 3번 대여소의 자전거를 점검 중으로 바꾸는 배치가 돌면, 상관없는 1번 대여소의 대여까지 멈춰요. 개발 환경에는 있던 인덱스가 운영에는 없었어요.

이 장을 마치면 지금 누가 무엇을 잠갔는지 조회할 수 있어요. 인덱스가 책 뒤의 찾아보기 같은 것임을 알면 충분해요.

### 읽기는 막히지 않고, 바꾸려는 사람끼리 부딪혀요

![[cc-14-2_잠긴_행에_다가가는_법.svg]]

`SELECT … FOR UPDATE`는 "읽고 나서 바꿀 테니 잠가 줘"라는 뜻이에요. 이것이 **비관적 잠금**이에요. 잠금은 트랜잭션이 끝날 때 풀려요. `FOR SHARE`는 여럿이 함께 쥘 수 있고, 바꾸려는 사람만 막아요.

| 덧붙이는 말 | 잠겨 있으면 | 어울리는 곳 | 조심할 것 |
|---|---|---|---|
| 없음 | 풀릴 때까지 기다려요 | 짧게 끝나는 확인과 변경 | 기다리는 한도를 꼭 두세요([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]]) |
| `NOWAIT` | 바로 오류(3572 / 55P03) | "지금 다른 분이 처리 중이에요"라고 답할 때 | 오류를 받으면 롤백해요 |
| `SKIP LOCKED` | 없는 셈 치고 다음 행을 봐요 | 아무 일이나 하나 가져가기 | 특정 자전거를 고를 때 쓰면 "없다"고 잘못 답해요 |

기다렸다가 잠근 B는 옛 값 7이 아니라 **8을 봤어요.** 먼저 잠그고 읽으면 판단과 변경 사이에 틈이 없어요.

**정확히 말하면** 이 결과는 `READ COMMITTED`에서 본 거예요. `REPEATABLE READ`에서 이미 7을 읽은 뒤에 `FOR UPDATE`를 하면, MySQL은 8을 돌려주고 PostgreSQL은 `40001` 오류를 내요. **잠그는 조회를 트랜잭션의 첫 조회로** 두면 두 DB 모두 헷갈리지 않아요.

> [!quote]- 실행 기록 원본: 누가 누구를 막는지
> ```text out=db/14-누가막나
> [MySQL 8.4]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  7
>   B  BEGIN
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE NOWAIT  →  오류 HY000 (3572): Statement aborted because lock(s) could not be acquired immediately and NOWAIT is set.
>   B  ROLLBACK
>   B  SELECT bike_id FROM bike WHERE tenant_id='A' ORDER BY bike_id LIMIT 1 FOR UPDATE SKIP LOCKED  →  B18
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  8
> [PostgreSQL 17]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  7
>   B  BEGIN
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE NOWAIT  →  오류 55P03: could not obtain lock on row in relation "bike"
>   B  ROLLBACK
>   B  SELECT bike_id FROM bike WHERE tenant_id='A' ORDER BY bike_id LIMIT 1 FOR UPDATE SKIP LOCKED  →  B18
>   B  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE bike SET bike_state='HELD', version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  8
> ```
> ```text out=db/14-잠그고읽기
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  8
>   A  ROLLBACK
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A' AND bike_id='B17'  →  1행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE  →  오류 40001: could not serialize access due to concurrent update
>   A  ROLLBACK
> ```

### 잠근 수는 찾은 길에 따라 달라져요

#### 실행 직전: 1,000대 가운데 100대만 고쳐요

대여소 10곳에 100대씩 있어요. 3번 대여소만 점검 중으로 바꿔요. 그 사이 4번 자전거(4번 대여소)를 고치면 기다려야 할까요?

**SQL: 두 실험의 차이는 이 인덱스 하나**

```sql
CREATE INDEX ix_station ON fleet (station_id);
UPDATE fleet SET bike_state = 'REPAIR' WHERE station_id = 3;
```

#### 실행 직후: MySQL의 기본 격리 수준에서만 크게 달라요

![[cc-14-3_잠금의_수.svg]]

기다린 것은 **MySQL RR, 인덱스 없음**뿐이었어요. 1,000행을 다 훑었고, 훑은 자리를 모두 잠갔어요. 1,000이 아니라 1,003인 것은 저장 단위인 페이지마다 "맨 끝"을 뜻하는 자리가 하나씩 더 있어서예요.

| | 왜 이 숫자인가요 |
|---|---|
| MySQL RC, 인덱스 없음 | 다 훑지만, 조건에 안 맞는 행의 잠금은 바로 풀어요 |
| MySQL, 인덱스 있음 | 인덱스에서 100개, 그것이 가리키는 행에서 100개. RR은 끝의 빈틈 하나를 더 잠가요 |
| PostgreSQL | 바꾼 행만 잠가요. 찾느라 읽은 행에는 잠금을 남기지 않아요 |

잠금의 수가 적다고 바로 좋은 것은 아니에요. PostgreSQL도 인덱스가 없으면 1,000행을 **읽는 일**은 똑같이 해요.

> [!quote]- 실행 기록 원본: 계획과 잠금
> 표의 `PRIMARY X 1003`처럼 뒤에 아무것도 없는 `X`는 넥스트키 잠금, `X,REC_NOT_GAP`은 행만, `X,GAP`은 빈틈만이에요.
> ```text out=db/14-인덱스없음
> [MySQL 8.4 · READ COMMITTED]
>   A  EXPLAIN FORMAT=TREE SELECT * FROM fleet WHERE station_id=3 FOR UPDATE  →  -> Filter: (fleet.station_id = 3)  (cost=101 rows=100) / -> Table scan on fleet  (cost=101 rows=1000)
>   A  BEGIN
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   A  SELECT index_name, lock_mode, COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD' GROUP BY index_name, lock_mode ORDER BY index_name, lock_mode  →  PRIMARY X,REC_NOT_GAP 100
>   A  SELECT COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_data='supremum pseudo-record'  →  0
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> [MySQL 8.4 · REPEATABLE READ]
>   A  EXPLAIN FORMAT=TREE SELECT * FROM fleet WHERE station_id=3 FOR UPDATE  →  -> Filter: (fleet.station_id = 3)  (cost=101 rows=100) / -> Table scan on fleet  (cost=101 rows=1000)
>   A  BEGIN
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   A  SELECT index_name, lock_mode, COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD' GROUP BY index_name, lock_mode ORDER BY index_name, lock_mode  →  PRIMARY X 1003
>   A  SELECT COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_data='supremum pseudo-record'  →  3
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  기다림: A의 잠금
>   A  ROLLBACK
>   B  (기다림이 끝남)  →  1행
> [PostgreSQL 17 · READ COMMITTED]
>   A  EXPLAIN (COSTS OFF) UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  Update on fleet /   ->  Seq Scan on fleet /         Filter: (station_id = 3)
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   B  SELECT COUNT(*) FROM pgrowlocks('fleet')  →  100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> [PostgreSQL 17 · REPEATABLE READ]
>   A  EXPLAIN (COSTS OFF) UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  Update on fleet /   ->  Seq Scan on fleet /         Filter: (station_id = 3)
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   B  SELECT COUNT(*) FROM pgrowlocks('fleet')  →  100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> ```
> ```text out=db/14-인덱스있음
> [MySQL 8.4 · READ COMMITTED]
>   A  EXPLAIN FORMAT=TREE SELECT * FROM fleet WHERE station_id=3 FOR UPDATE  →  -> Index lookup on fleet using ix_station (station_id=3)  (cost=13 rows=100)
>   A  BEGIN
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   A  SELECT index_name, lock_mode, COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD' GROUP BY index_name, lock_mode ORDER BY index_name, lock_mode  →  ix_station X,REC_NOT_GAP 100 / PRIMARY X,REC_NOT_GAP 100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> [MySQL 8.4 · REPEATABLE READ]
>   A  EXPLAIN FORMAT=TREE SELECT * FROM fleet WHERE station_id=3 FOR UPDATE  →  -> Index lookup on fleet using ix_station (station_id=3)  (cost=13 rows=100)
>   A  BEGIN
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   A  SELECT index_name, lock_mode, COUNT(*) FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD' GROUP BY index_name, lock_mode ORDER BY index_name, lock_mode  →  ix_station X 100 / ix_station X,GAP 1 / PRIMARY X,REC_NOT_GAP 100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> [PostgreSQL 17 · READ COMMITTED]
>   A  EXPLAIN (COSTS OFF) UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  Update on fleet /   ->  Bitmap Heap Scan on fleet /         Recheck Cond: (station_id = 3) /         ->  Bitmap Index Scan on ix_station /               Index Cond: (station_id = 3)
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   B  SELECT COUNT(*) FROM pgrowlocks('fleet')  →  100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> [PostgreSQL 17 · REPEATABLE READ]
>   A  EXPLAIN (COSTS OFF) UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  Update on fleet /   ->  Bitmap Heap Scan on fleet /         Recheck Cond: (station_id = 3) /         ->  Bitmap Index Scan on ix_station /               Index Cond: (station_id = 3)
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  UPDATE fleet SET bike_state='REPAIR' WHERE station_id=3  →  100행
>   B  SELECT COUNT(*) FROM pgrowlocks('fleet')  →  100
>   B  UPDATE fleet SET bike_state='REPAIR' WHERE id=4  →  1행
>   A  ROLLBACK
> ```

### 없는 것은 잠글 수 없어요

같은 요청인지 확인하려고 "k1의 승인이 있나?"를 `FOR UPDATE`로 물었어요. 없으면 넣을 생각이에요.

![[cc-14-4_없는_것을_함께_잠근_둘.svg]]

MySQL은 행이 없으면 **그 자리의 빈틈**을 잠가요. 빈틈 잠금은 "여기에 새로 넣지 마"라는 뜻이고, 여럿이 함께 쥘 수 있어요. 그래서 둘 다 통과하고, 서로의 INSERT를 막다가 교착이 돼요.

| 이름 | 잠그는 곳 | MySQL | PostgreSQL |
|---|---|---|---|
| 레코드 잠금 | 있는 행 | 있음 | 있음(행 잠금) |
| **갭 잠금** | 행과 행 사이의 빈틈 | `REPEATABLE READ`부터 | 없음 |
| **넥스트키 잠금** | 행 + 그 앞의 빈틈 | `REPEATABLE READ`부터 | 없음 |
| 술어 잠금 | 읽은 조건을 기억만 함. 막지 않아요 | 없음 | `SERIALIZABLE`에서만([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]) |

MySQL `READ COMMITTED`와 PostgreSQL에서는 둘 다 "없음"을 받고 아무것도 잠그지 못했어요. 둘째 INSERT를 막은 것은 **유일 제약**이었어요.

그러니 먼저 묻지 말고 **바로 넣으세요.** 중복 오류가 나면 롤백하고, 새 트랜잭션에서 먼저 들어간 승인을 읽어 그대로 답해요([[CC-6부_API와_한_번의_업무_효과#^cc-20|20장]]).

> [!quote]- 실행 기록 원본: 빈자리 잠그기
> ```text out=db/14-빈자리
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  SELECT index_name, lock_mode, lock_data FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD'  →  없음
>   B  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23000 (1062): Duplicate entry 'A-U1-APPROVE-k1' for key 'approval.uk_approval_command'
>   B  COMMIT
>   끝 SELECT approval_id, bike_id FROM approval  →  R1 B17
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  SELECT index_name, lock_mode, lock_data FROM performance_schema.data_locks WHERE thread_id=PS_CURRENT_THREAD_ID() AND lock_type='RECORD'  →  uk_approval_command X supremum pseudo-record
>   B  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  기다림: B의 잠금
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  오류 40001 (1213): Deadlock found when trying to get lock; try restarting transaction
>   A  (기다림이 끝남)  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT approval_id, bike_id FROM approval  →  R1 B17
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   B  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_command"
>   B  COMMIT
>   끝 SELECT approval_id, bike_id FROM approval  →  R1 B17
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   B  SELECT approval_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1' FOR UPDATE  →  없음
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_command"
>   B  COMMIT
>   끝 SELECT approval_id, bike_id FROM approval  →  R1 B17
> ```

### 아무 일이나 하나면 될 때는 건너뛰어요

![[cc-14-5_건너뛰어_나눠_갖기.svg]]

**SQL: 남이 쥔 것을 빼고 두 개 가져가기**

```sql
SELECT id FROM fleet
WHERE bike_state = 'AVAILABLE'
ORDER BY id LIMIT 2
FOR UPDATE SKIP LOCKED;
```

일꾼이 여럿인 작업 목록에 잘 맞아요. 다만 건너뛴 결과는 **전체의 모습이 아니에요.** 합계를 내거나 "남은 것이 없다"고 판단하는 데 쓰면 안 돼요. 일꾼이 트랜잭션을 연 채 오래 일하면 그동안 잠금도 이어지니, 오래 걸리는 일은 "내가 맡음"이라고 적고 커밋한 뒤에 해요([[CC-6부_API와_한_번의_업무_효과#^cc-22|22장]]).

> [!quote]- 실행 기록 원본: 일꾼 둘
> ```text out=db/14-일꾼둘
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT id FROM fleet WHERE bike_state='AVAILABLE' ORDER BY id LIMIT 2 FOR UPDATE SKIP LOCKED  →  1 / 2
>   B  SELECT id FROM fleet WHERE bike_state='AVAILABLE' ORDER BY id LIMIT 2 FOR UPDATE SKIP LOCKED  →  3 / 4
>   A  UPDATE fleet SET bike_state='CHECKED' WHERE id IN (1,2)  →  2행
>   A  COMMIT
>   B  ROLLBACK
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT id FROM fleet WHERE bike_state='AVAILABLE' ORDER BY id LIMIT 2 FOR UPDATE SKIP LOCKED  →  1 / 2
>   B  SELECT id FROM fleet WHERE bike_state='AVAILABLE' ORDER BY id LIMIT 2 FOR UPDATE SKIP LOCKED  →  3 / 4
>   A  UPDATE fleet SET bike_state='CHECKED' WHERE id IN (1,2)  →  2행
>   A  COMMIT
>   B  ROLLBACK
> ```

### 지금 누가 잠갔는지 물어보기

| | 명령 | 볼 것 |
|---|---|---|
| MySQL | `SELECT * FROM sys.innodb_lock_waits\G` | 기다리는 SQL, 막은 연결 번호 |
| MySQL | `SELECT * FROM performance_schema.data_locks` | 잠긴 인덱스, 방식, 값 |
| PostgreSQL | `SELECT pid, pg_blocking_pids(pid), query FROM pg_stat_activity` | 막고 있는 연결 번호 |

조회하는 것만으로는 아무것도 바뀌지 않아요. 막은 쪽이 `BEGIN`만 하고 노는 연결이면 대개 앱이 커밋을 잊었거나, 트랜잭션 안에서 외부 호출을 기다리는 거예요.

### 무엇을 고를까요

| 보호 카드 | `SELECT … FOR UPDATE` |
|---|---|
| 무엇을 지키나 | 잠근 행을 읽고 판단하고 바꾸는 동안 남이 못 바꾸는 것 |
| 어디까지 지키나 | 같은 DB에서 **그 행을 바꾸거나 잠그려는** 모든 연결 |
| 언제 결정되나 | 잠금을 얻은 때. 커밋이나 롤백까지 이어져요 |
| 지면 어떻게 하나 | 기다리거나, 바로 포기하거나, 건너뛰어요 |
| 남는 위험 | 교착([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]]), 오래 쥔 잠금([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]]), 없는 행, 찾는 길에 따라 넓어지는 범위 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 조건 하나로 바꿀 수 있음 | 조건부 UPDATE. 잠그고 있는 시간이 가장 짧아요 |
| 읽고 나서 앱이 계산해야 함 | `FOR UPDATE`를 첫 조회로 |
| 없으면 만들기 | 유일 제약 + 바로 INSERT |
| 남은 일 가운데 아무거나 | `SKIP LOCKED` |

### 스스로 확인하기

**직접 바꿔 볼 과제**: "없으면 넣기"를 `FOR UPDATE` 조회로 시작하는 코드가 가끔 교착 오류를 내요. 이유를 설명하고, 두 요청이 같은 승인 번호를 돌려받게 고쳐 보세요. [[CC_연습문제#^ex-14|연습문제 14]] · [[CC_연습문제_해설#^sol-14|해설 14]]

**면접 질문**: "인덱스가 없으면 왜 UPDATE가 다른 행까지 막나요?" [[CC_면접_질문#^iv-14|면접 질문 14]]
- 꼬리 질문: 격리 수준을 `READ COMMITTED`로 내리면 해결되나요?
- 꼬리 질문: `SKIP LOCKED`로 좌석 예매를 만들어도 되나요?

**핵심 세 문장**
1. 잠금은 결과가 아니라 찾은 길을 따라 걸려요. 계획과 실제 잠금을 함께 확인해요.
2. 일반 조회는 막히지 않아요. 판단에 쓸 값이라면 잠그고 읽거나 조건을 걸어요.
3. 없는 것을 지키는 일은 유일 제약의 몫이에요.

**다음 장으로 넘어갈 기준**: 내 UPDATE의 계획과 잠금을 조회할 수 있으면 돼요. 그런데 잠글 행이 서로 다르면요? 두 사람이 각자의 행만 고쳤는데 규칙이 깨질 수 있어요.

### 출처

- 지나간 자리까지 잠그는 규칙: [MySQL 8.4 Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html) · 격리 수준에 따른 차이: [Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html)
- 행 잠금이 조회를 막지 않음, 잠금 방식: [PostgreSQL 17 Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html)
- 직접 실행(실제 두 DB 세션): `14-`로 시작하는 사건표 일곱 개. 잠금의 수는 InnoDB의 `data_locks`와 PostgreSQL의 `pgrowlocks`로 셌어요. 1,003의 이유는 `data_locks`에 나온 `supremum` 자리의 수로 확인했어요

---

## 15장. 서로 다른 행을 수정했는데 규칙이 왜 깨질까? ^cc-15

### 먼저 답부터

**규칙은 여러 행을 함께 봐야 하는데, 두 트랜잭션이 부딪힐 "같은 행"이 하나도 없기 때문이에요.**

![[cc-15-1_서로_다른_행을_닫았는데.svg]]

- 이것이 **쓰기 편향**(write skew)이에요. 행마다의 버전 검사로는 못 막아요.
- 막으려면 둘이 **부딪힐 곳**을 만들거나, DB에게 전체를 검사하게 해요.
- 막힌 쪽은 옛 판단을 버리고 **처음부터 다시 읽어야** 해요.

### 어떤 일이 있었나요

> 규칙은 "지역마다 대여소가 한 곳은 열려 있어야 한다"예요. 두 관리자가 같은 때에 화면에서 "열린 곳 2"를 보고 서로 다른 대여소를 닫았어요. 둘 다 "1행 변경, 성공"이었는데 지역에 열린 곳이 없어졌어요.

이 장을 마치면 여러 행에 걸친 규칙을 알아보고 지킬 방법을 고를 수 있어요. 격리 수준([[CC-4부_데이터베이스가_보장하는_범위#^cc-13|13장]])과 `FOR UPDATE`([[CC-4부_데이터베이스가_보장하는_범위#^cc-14|14장]])를 알면 준비됐어요.

### 행마다 검사하면 모두 정상이에요

#### 실행 직전: 각자 자기 행의 버전까지 확인해요

닫는 SQL에는 버전 조건도 있어요. `WHERE station_id = 'S1' AND is_open = 1 AND revision = 0`. 격리 수준을 올리면 막힐까요?

#### 실행 직후: 가장 높은 격리 수준만 막았어요

![[cc-15-2_격리_수준마다_남은_곳.svg]]

S1의 버전은 A만, S2의 버전은 B만 바꿨어요. 두 검사 모두 거짓말을 하지 않았어요. **둘을 합친 규칙을 아무도 검사하지 않은 것**이 문제예요.

| `SERIALIZABLE` | 막는 방법 | 오류가 나는 곳 |
|---|---|---|
| MySQL | 일반 SELECT도 `FOR SHARE`처럼 잠가요. 서로의 갱신을 막다가 교착이 돼요 | UPDATE |
| PostgreSQL | 잠그지 않고 "누가 무엇을 읽고 썼는지"를 기억했다가, 하나씩 실행한 결과가 될 수 없으면 거절해요 | UPDATE나 **커밋** |

PostgreSQL은 이번 순서에서 커밋할 때 거절했어요. 그래서 **커밋이 성공한 뒤에야** "닫았어요"라고 답해야 해요.

> [!quote]- 실행 기록 원본: T13 쓰기 편향
> ```text out=db/15-T13-쓰기편향
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> [MySQL 8.4 · SERIALIZABLE]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  기다림: B의 잠금
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  오류 40001 (1213): Deadlock found when trying to get lock; try restarting transaction
>   A  (기다림이 끝남)  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> [PostgreSQL 17 · SERIALIZABLE]
>   A  BEGIN ISOLATION LEVEL SERIALIZABLE
>   B  BEGIN ISOLATION LEVEL SERIALIZABLE
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  COMMIT  →  오류 40001: could not serialize access due to read/write dependencies among transactions
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> ```

### 부딪힐 곳을 하나 만들면 돼요

지역마다 한 행짜리 공통 표를 두고, 대여소를 닫는 사람은 모두 그 행의 번호를 올리게 해요. 서로 다른 행을 고치던 둘이 이제 같은 행에서 만나요.

![[cc-15-3_모두_지나는_문.svg]]

**코드: 번호를 먼저 읽고, 바꿀 때 그 번호를 확인하기**

```java src=LastStation#gate
static boolean closeThroughGate(Connection c, String tenant, String station,
                                Runnable afterRead) throws SQLException {
    // 번호를 먼저, 수는 그다음에 읽어요
    int seen = one(c, "SELECT gate_version FROM service_area"
            + " WHERE tenant_id=?", tenant);
    int open = one(c, "SELECT COUNT(*) FROM station_service"
            + " WHERE tenant_id=? AND is_open=1", tenant);
    if (open < 2) return false;
    if (change(c, "UPDATE service_area SET gate_version=gate_version+1"
            + " WHERE tenant_id=? AND gate_version=?", tenant, seen) == 0)
        throw new SQLException("그새 바뀌었어요", "40001");  // 처음부터 다시
    return change(c, "UPDATE station_service"
            + " SET is_open=0, revision=revision+1"
            + " WHERE tenant_id=? AND station_id=? AND is_open=1",
            tenant, station) == 1;
}
```

두 DB의 `READ COMMITTED`와 `REPEATABLE READ`에서 100번씩 동시에 닫았어요. 400번 모두 한 곳만 닫혔어요. A 지역의 번호가 잠긴 동안에도 B 지역은 기다리지 않았어요. **규칙의 범위와 같은 크기**로 문을 만들었기 때문이에요.

> [!quote]- 실행 기록 원본: 공통 행, 그리고 100번씩 되풀이
> ```text out=db/15-공통행
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  ROLLBACK
>   B  BEGIN
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  ROLLBACK
>   B  BEGIN
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  0행
>   B  ROLLBACK
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 40001: could not serialize access due to concurrent update
>   B  ROLLBACK
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> ```
> ```text out=db/LastStation
> [MySQL 8.4] 두 명이 동시에 닫기, 100번
>   그냥 세고 닫기, RR                 한 곳만 닫힘 0번, 둘 다 닫힘 100번, 다시 시도 0번
>   공통 행, RC                     한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   공통 행, RR                     한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   SERIALIZABLE + 다시 시도         한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   A 지역의 문이 잠긴 동안 B 지역 닫기: 성공, 기다리지 않음
> [PostgreSQL 17] 두 명이 동시에 닫기, 100번
>   그냥 세고 닫기, RR                 한 곳만 닫힘 0번, 둘 다 닫힘 100번, 다시 시도 0번
>   공통 행, RC                     한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   공통 행, RR                     한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   SERIALIZABLE + 다시 시도         한 곳만 닫힘 100번, 둘 다 닫힘 0번, 다시 시도 100번
>   A 지역의 문이 잠긴 동안 B 지역 닫기: 성공, 기다리지 않음
> ```

### 번호를 나중에 읽으면 다시 뚫려요

![[cc-15-4_번호를_나중에_읽으면.svg]]

`READ COMMITTED`는 문장마다 새 사진을 찍어요. 수를 먼저 세고 번호를 나중에 읽으면 **옛 수와 새 번호**가 섞여요. 검사는 통과하는데 판단은 틀렸어요. 번호는 "이 뒤로 아무것도 안 바뀌었다"를 뜻하니, 판단에 쓸 것보다 **먼저** 읽어야 해요.

실수를 줄이려면 처음부터 `SELECT gate_version … FOR UPDATE`로 문을 잠그고 시작해도 돼요. 순서가 틀릴 여지가 없는 대신, 조회와 계산을 하는 동안 같은 지역의 관리자가 기다려요.

> [!quote]- 실행 기록 원본: 순서를 거꾸로 한 공통 행
> ```text out=db/15-공통행-거꾸로
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=1  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  0
>   A  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  2
>   A  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=0  →  1행
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  SELECT gate_version FROM service_area WHERE tenant_id='A'  →  1
>   B  UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A' AND gate_version=1  →  1행
>   B  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S2' AND is_open=1 AND revision=0  →  1행
>   B  COMMIT
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  0
> ```

### 같은 규칙을 지키는 방법을 견줘 보면

| 방법 | 지켰나요 | 좋은 점 | 대가와 조건 |
|---|---|---|---|
| 행마다 버전 검사 | **아니요** | 한 행의 규칙에는 충분 | 여러 행의 규칙은 못 봐요 |
| 공통 행의 번호 | 네 | 격리 수준을 안 바꿔도 돼요 | **닫는 모든 코드**가 이 문을 지나야 해요. 같은 지역은 한 줄로 서요 |
| 읽은 행을 모두 잠그고 세기 | 네 | 표를 새로 안 만들어요 | 새로 **추가되는** 행은 못 막을 수 있어요. 교착이 날 수 있어요 |
| `SERIALIZABLE` + 다시 시도 | 네 | 규칙마다 문을 만들 필요가 없어요 | 이 규칙에 관련된 트랜잭션이 **모두** 이 수준이어야 해요. 다시 시도가 꼭 필요해요 |

규칙의 모양(데이터 모델)을 바꿔서 아예 한 행의 문제로 만들 수도 있어요. "회원은 두 대까지"를 `자리 1`, `자리 2`라는 행으로 만들면, 세 번째 대여는 넣을 자리가 없어요. 유일 제약이 대신 지켜요. 과제에서 만들어 봐요.

> [!quote]- 실행 기록 원본: 모두 잠그고 세기
> ```text out=db/15-모두잠그고세기
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  S1 / S2
>   B  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  S2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  S1 / S2
>   B  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  S2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  S1 / S2
>   B  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  S2
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  S1 / S2
>   B  SELECT station_id FROM station_service WHERE tenant_id='A' AND is_open=1 ORDER BY station_id FOR UPDATE  →  기다림: A의 잠금
>   A  UPDATE station_service SET is_open=0, revision=revision+1 WHERE tenant_id='A' AND station_id='S1' AND is_open=1 AND revision=0  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 40001: could not serialize access due to concurrent update
>   B  SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  오류 25P02: current transaction is aborted, commands ignored until end of transaction block
>   B  ROLLBACK
>   끝 SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1  →  1
> ```

### 다시 시도는 트랜잭션 전체를 다시 해요

**코드: 새 트랜잭션에서 읽기부터 다시**

```java src=LastStation#retry
static boolean inTransaction(String db, int level, Close close,
        String tenant, String station, Runnable afterRead) throws Exception {
    for (int attempt = 1; ; attempt++) {
        try (var c = Sessions.open(db)) {
            c.setTransactionIsolation(level);
            c.setAutoCommit(false);
            try {
                boolean closed = close.run(c, tenant, station,
                        attempt == 1 ? afterRead : () -> { });
                c.commit();                 // 여기서도 거절될 수 있어요
                return closed;
            } catch (SQLException e) {
                c.rollback();
                if (!AGAIN.contains(e.getSQLState()) || attempt == 5) throw e;
                retries.incrementAndGet();
            }
        }
        Thread.sleep(ThreadLocalRandom.current().nextInt(5, 30));
    }
}
```

바깥의 `for`가 한 번 돌 때마다 연결과 트랜잭션이 새로 시작돼요. 실패한 UPDATE만 다시 보내면 "열린 곳 2"라는 옛 판단이 남아서 마지막 대여소를 닫게 돼요. 다시 시도해도 되는 오류인지 고르고, 횟수에 한도를 두고, 조금씩 다르게 쉬어요. 오류를 나누는 기준은 [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19|19장]]에서 다뤄요.

### 잠그는 순서가 엇갈리면 교착이에요

두 대여소를 함께 점검하는 일도 있어요. A는 S1, S2 순서로, B는 S2, S1 순서로 고쳤어요.

![[cc-15-5_엇갈린_점검.svg]]

DB가 고리를 찾아 한쪽을 **통째로 롤백**해요. 누가 희생될지는 예상할 수 없어요. 이번 실험에서 MySQL은 B를, PostgreSQL은 A를 골랐어요.

| 30번씩 되풀이 | 두 곳 모두 두 번 점검됨 | 교착 |
|---|---|---|
| 엇갈린 순서 + 다시 시도 | 30번 | **30번** |
| 이름 순서로 통일 | 30번 | 0번 |

다시 시도하면 결과는 맞지만, 그때마다 한 일을 버리고 기다려요. **순서를 통일**하는 것이 먼저이고, 다시 시도는 남은 경우를 위한 거예요. 외래키나 인덱스 때문에 생각지 못한 잠금도 생기니 다시 시도를 아예 빼지는 마세요.

> [!quote]- 실행 기록 원본: T14 교착과 같은 순서
> ```text out=db/15-T14-교착
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  기다림: B의 잠금
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  오류 40001 (1213): Deadlock found when trying to get lock; try restarting transaction
>   A  (기다림이 끝남)  →  1행
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT station_id, is_open, revision FROM station_service ORDER BY station_id  →  S1 1 1 / S2 1 1
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  기다림: B의 잠금
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  1행
>   A  (기다림이 끝남)  →  오류 40P01: deadlock detected
>   A  COMMIT
>   B  COMMIT
>   끝 SELECT station_id, is_open, revision FROM station_service ORDER BY station_id  →  S1 1 1 / S2 1 1
> ```
> ```text out=db/15-T14-같은순서
> [MySQL 8.4]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  기다림: A의 잠금
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   B  COMMIT
>   끝 SELECT station_id, is_open, revision FROM station_service ORDER BY station_id  →  S1 1 2 / S2 1 2
> [PostgreSQL 17]
>   A  BEGIN
>   B  BEGIN
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S1'  →  기다림: A의 잠금
>   A  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   A  COMMIT
>   B  (기다림이 끝남)  →  1행
>   B  UPDATE station_service SET revision=revision+1 WHERE tenant_id='A' AND station_id='S2'  →  1행
>   B  COMMIT
>   끝 SELECT station_id, is_open, revision FROM station_service ORDER BY station_id  →  S1 1 2 / S2 1 2
> ```
> ```text out=db/InspectTwo
> [MySQL 8.4] 엇갈린 순서+재시도: 두 곳 모두 2번 점검됨 30번, 교착 30번
> [MySQL 8.4] 같은 순서      : 두 곳 모두 2번 점검됨 30번, 교착 0번
> [PostgreSQL 17] 엇갈린 순서+재시도: 두 곳 모두 2번 점검됨 30번, 교착 30번
> [PostgreSQL 17] 같은 순서      : 두 곳 모두 2번 점검됨 30번, 교착 0번
> ```

### 무엇을 고를까요

| 보호 카드 | 공통 행의 번호 |
|---|---|
| 무엇을 지키나 | "이 지역의 열린 대여소는 한 곳 이상"처럼 여러 행을 합친 규칙 |
| 어디까지 지키나 | 이 DB에서 **공통 행을 거쳐 가는** 모든 코드. 직접 닫는 관리 SQL은 못 막아요 |
| 언제 결정되나 | 번호를 올리는 UPDATE가 1행이고, 그 트랜잭션이 커밋된 때 |
| 지면 어떻게 하나 | 롤백하고 번호와 수를 새로 읽어 다시 판단해요 |
| 남는 위험 | 문을 지나지 않는 경로, 번호를 나중에 읽는 실수, 한 지역에 몰리는 요청 |

**상황별로 고르기**

| 규칙 | 고를 것 |
|---|---|
| 한 행 안에서 끝남 | 조건부 UPDATE |
| "같은 것이 둘이면 안 됨" | 유일 제약 |
| "몇 개까지" | 자리 번호 행, 또는 남은 수를 한 행에 두고 조건부로 줄이기 |
| 여러 행의 합이나 개수 | 공통 행 |
| 규칙이 많고 경로도 많음 | `SERIALIZABLE` + 다시 시도 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: "회원 한 명은 동시에 두 대까지"라는 규칙을, 세지 않고 지켜 보세요. 한 대를 빌린 회원이 두 화면에서 동시에 한 대씩 더 빌리려고 해요. [[CC_연습문제#^ex-15|연습문제 15]] · [[CC_연습문제_해설#^sol-15|해설 15]]

**면접 질문**: "모든 엔티티에 `@Version`을 붙이면 정합성이 지켜지나요?" [[CC_면접_질문#^iv-15|면접 질문 15]]
- 꼬리 질문: 공통 행을 만들었는데도 규칙이 깨졌다면 무엇부터 의심하나요?
- 꼬리 질문: 교착이 났을 때 실패한 문장만 다시 실행하면 안 되나요?

**핵심 세 문장**
1. 서로 다른 행을 고치면 부딪히지 않아요. 여러 행의 규칙에는 부딪힐 곳이 필요해요.
2. 공통 행의 번호는 판단에 쓸 것보다 먼저 읽고, 모든 경로가 그 문을 지나야 해요.
3. 교착과 직렬화 실패는 오류가 아니라 "다시 해 달라"는 부탁이에요. 읽기부터 다시 해요.

**다음 장으로 넘어갈 기준**: 자전거와 대여소의 규칙마다 "어느 문장에서, 무엇이 막는지"를 적을 수 있으면 돼요. 이제 이 SQL을 직접 쓰지 않고 `@Transactional`과 JPA에게 맡겨요. 트랜잭션은 정확히 언제 열리고 닫힐까요?

### 출처

- `SERIALIZABLE`에서 SELECT가 `FOR SHARE`가 되는 규칙: [MySQL 8.4 Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · 교착이면 트랜잭션 전체를 되돌림: [InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html)
- 술어 잠금, 모두 같은 수준이어야 하는 조건, 전체 재시도: [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html) · 희생자를 예상할 수 없고 순서를 통일하라는 권고: [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html)
- 직접 실행(실제 두 DB 세션): `15-`로 시작하는 사건표 일곱 개, `LastStation`(방법마다 100번), `InspectTwo`(30번). 두 세션이 함께 읽은 뒤에 쓰도록 순서를 강제했으니, 100번은 "이 순서면 늘 이렇다"는 뜻이고 운영에서 일어날 확률이 아니에요

---

이전: [[CC-3부_스레드가_늘어날_때_생기는_실제_문제|3부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계|5부]]
