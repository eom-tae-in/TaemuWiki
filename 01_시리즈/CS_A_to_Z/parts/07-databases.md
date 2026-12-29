---
title: 07. 데이터베이스
part: "07"
tags: [cs]
aliases: [데이터베이스, 트랜잭션, ACID, 격리 수준, MVCC, 인덱스, B+ 트리, 실행 계획, 정규화, NULL, 데드락, 커넥션 풀, WAL]
checked: 2026-12-23
env: PostgreSQL 18, Docker 29
---

# 07 · 데이터베이스: 애플리케이션 인스턴스가 두 개인데 마지막 자전거 한 대를 어떻게 지킬까요?

**두 서버가 모두 거치는 DB에서, 확인과 변경을 한 문장으로 해요.**

![U1과 U2의 요청이 서로 다른 서버를 거쳐 DB의 B17 행에 닿고, 먼저 온 쪽은 바뀐 행 1개로 승인, 뒤에 온 쪽은 0개로 거절되는 그림](assets/cs07_모두_거치는_한곳.svg)

- "아직 `AVAILABLE`일 때만 `HELD`로" 바꾸고, 바뀐 행이 1개일 때만 승인해요.
- 뒤에 온 쪽은 앞이 끝나기를 기다렸다가 조건을 다시 확인해요.
- "진행 중인 승인은 자전거마다 하나"라는 유일 제약이 틀린 코드까지 막아요.

**읽고 나면 할 수 있는 것**

- 두 세션의 문장을 시간순으로 놓고 누가 기다리고 무엇이 바뀌는지 예측할 수 있어요.
- 승인, 자전거 상태, 다시 보낼 결과를 왜 한 트랜잭션에 넣는지 설명할 수 있어요.
- 격리 수준마다 막는 것과 막지 못하는 것을 구분할 수 있어요.
- 실행 계획을 읽고 인덱스가 왜 쓰이거나 안 쓰이는지 말할 수 있어요.
- PostgreSQL에서 맞는 말이 MySQL에서는 틀릴 수 있는 곳을 알아요.

**이동** [← 06 네트워크](06-networking.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [08 프로그래밍 언어론 →](08-programming-languages.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 파일 하나면 되지 않나요?](#^p07-s01)
> - [02 선수 지식](#^p07-s02)
> - [03 기초 개념: 틀린 데이터가 아예 못 들어오게 하려면?](#^p07-s03)
>   - [3.1 표에는 사실을 적고, 표끼리는 값으로 이어요](#^p07-s03-1) · 관계 모델
>   - [3.2 DB의 제약은 어느 길로 와도 지나는 마지막 문이에요](#^p07-s03-2) · 키와 무결성 제약
>   - [3.3 한 사실을 두 곳에 적으면 언젠가 달라져요](#^p07-s03-3) · 정규화와 이상 현상
>   - [3.4 NULL과 비교하면 답도 "모름"이에요](#^p07-s03-4) · SQL과 NULL
>   - [3.5 조인하면 한 줄이 여러 줄로 불어날 수 있어요](#^p07-s03-5) · 조인과 집계
> - [04 핵심 개념: 자전거는 잡혔는데 승인 기록이 없으면 어떡할까요?](#^p07-s04)
>   - [4.1 트랜잭션에는 함께 참이어야 하는 것만 넣어요](#^p07-s04-1) · 트랜잭션과 ACID
>   - [4.2 격리 수준은 남의 변경이 얼마나 보일지 정해요](#^p07-s04-2) · 격리 수준과 이상 현상
>   - [4.3 조건부 갱신은 확인과 변경을 한 문장으로 해요](#^p07-s04-3)
>   - [4.4 인덱스는 갈림길로 내려가 잎에서 옆으로 읽어요](#^p07-s04-4) · B+ 트리와 복합 인덱스
>   - [4.5 키를 먼저 남기고, 이기면 기록하고, 한꺼번에 커밋해요 (완료 과제)](#^p07-s04-5) · 스키마와 승인 SQL
> - [05 내부 동작 원리: 두 사람이 같은 순간에 보내면 DB 안에서는 무슨 일이 벌어질까요?](#^p07-s05)
>   - [5.1 남에게는 커밋한 순간 한꺼번에 보여요](#^p07-s05-1) · 승인 한 건의 행 변화
>   - [5.2 조건 없이 바꾸면 트랜잭션 안에서도 승인이 두 건이 돼요](#^p07-s05-2) · 두 사람이 겹친 두 세션
>   - [5.3 고칠 때 덮어쓰지 않고 새 버전을 옆에 써요](#^p07-s05-3) · MVCC
>   - [5.4 커밋은 로그만 디스크에 내려가면 성공이에요](#^p07-s05-4) · 로그와 복구
> - [06 심화 개념: 인덱스를 만들었는데 왜 여전히 느릴까요?](#^p07-s06)
>   - [6.1 실행 계획의 `Buffers`가 실제로 한 일의 양이에요](#^p07-s06-1) · 실행 계획·선택도·통계
>   - [6.2 모두가 같은 순서로 잠그면 교착이 안 생겨요](#^p07-s06-2) · 락과 데드락
>   - [6.3 각자는 맞게 확인했는데 합치면 규칙이 깨져요](#^p07-s06-3) · 쓰기 왜곡과 직렬화
>   - [6.4 풀의 크기는 DB가 감당할 수에서 거꾸로 정해요](#^p07-s06-4) · 커넥션 풀
>   - [6.5 Repeatable Read는 DB마다 다르게 움직여요](#^p07-s06-5) · DB마다 다른 점
> - [07 대안과 트레이드오프: 어디에 저장할까](#^p07-s07)
> - [08 코드와 실습: 두 사람을 동시에 부르기](#^p07-s08)
> - [09 실무 적용: 승인 DB를 정하기](#^p07-s09)
> - [10 장애와 해결: 승인이 갑자기 모두 멈췄어요](#^p07-s10)
> - [11 다른 CS 분야와의 연결](#^p07-s11)
> - [12 흔한 오해](#^p07-s12)
> - [13 면접과 꼬리 질문](#^p07-s13)
> - [14 복습 문제와 해설](#^p07-s14)
> - [15 핵심 요약과 근거](#^p07-s15)

<a id="^p07-s01"></a>

## 01 정의와 등장 배경: 파일 하나면 되지 않나요? ^p07-s01

### 파일 하나로는 네 군데서 막혀요

![두 명이 동시에 고치기, 쓰다가 꺼지기, 엉뚱한 값, 커진 데이터를 DB의 동시성 제어, 복구, 무결성, 효율적인 조회가 맡는 대응](assets/cs07_파일이_막히는_네_곳.svg)

혼자 쓰는 프로그램이면 이런 파일로 충분해요.

```text
A/B17,AVAILABLE,7
A/B18,AVAILABLE,7
B/B17,AVAILABLE,7
```

- **두 명이 동시에 고치면** 둘 다 `AVAILABLE`을 보고 둘 다 `HELD`라고 써요. 자전거는 한 대인데 승인은 두 건이에요.
- **쓰다가 꺼지면** 자전거는 잡혔는데 빌린 사람이 없어요. 자전거 줄만 바꾸고 승인 줄은 못 썼으니까요.
- **엉뚱한 값이 들어가도** 파일은 말리지 않아요. `HELDD`도, 없는 자전거 `B99`의 승인도 써져요.
- **백만 줄로 커지면** 한 사람의 이력을 찾으려고 끝까지 읽어야 해요.

**데이터베이스 관리 시스템(DBMS)은** 이 네 가지를 대신 맡는 프로그램이에요. 이 파트에서 "데이터베이스" 또는 DB라고 하면 이 프로그램을 말해요.

### 서버가 두 대면 심판은 DB뿐이에요

애플리케이션이 하나라면 그 안의 잠금으로 동시에 고치는 것을 막을 수 있어요. 두 개가 되는 순간 서로의 잠금이 안 보여요. **둘 다 볼 수 있는 곳이 DB뿐**이라서 DB가 심판이 돼요.

<a id="^p07-s02"></a>

## 02 선수 지식 ^p07-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 불변 조건 | 무엇이 바뀌어도 늘 지켜야 하는 규칙이에요. 여기서는 "진행 중인 승인은 자전거마다 하나" | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](00-overview.md#^p00-s04-2) |
| 읽고 고치고 쓰기 | 세 단계 사이에 남이 끼어들 수 있어요 | [02번 5.1 코드 한 줄의 여행](02-architecture.md#^p02-s05-1) |
| fsync | 전원이 꺼져도 남게 하려면 저장 장치까지 내려야 해요 | [03번 5.3 write에서 디스크까지](03-operating-systems.md#^p03-s05-3) |
| 균형 트리 | 순서와 범위를 물을 수 있고 높이가 낮아요 | [04번 4.2 탐색 트리와 균형 트리](04-data-structures.md#^p04-s04-2) |
| 응답 유실 | 커밋됐는데 앱은 모를 수 있어요 | [06번 5.4 사라진 응답을 네 가지 사실로 나누기](06-networking.md#^p06-s05-4) |

**진단 질문**

- `where coupon <> 'C10'`은 쿠폰을 안 쓴 대여(`null`)를 포함할까요? 포함한다고 생각했다면 [07번 3.4 SQL과 NULL](07-databases.md#^p07-s03-4)를 꼭 읽어요.
- 트랜잭션으로 감싸면 두 사람 경쟁(T3)이 저절로 해결될까요? 그렇다고 생각했다면 [07번 5.2 두 사람이 겹친 두 세션](07-databases.md#^p07-s05-2)의 틀린 방법이 놀라울 거예요.

<a id="^p07-s03"></a>

## 03 기초 개념: 틀린 데이터가 아예 못 들어오게 하려면? ^p07-s03

**규칙을 표에 걸어 두면, DB가 어긋나는 줄을 받지 않아요.**

![상태 HELDD는 검사 제약, 없는 자전거 B99의 승인은 외래 키, B17의 두 번째 승인은 유일 제약이 막고, 올바른 줄만 들어가는 그림](assets/cs07_표에_걸어_둔_규칙.svg)

- 자전거의 키는 번호가 아니라 `(지역, 번호)`예요. B17은 A에도 B에도 있어요.
- 한 사실은 한곳에만 적어요. 두 곳에 적으면 언젠가 달라져요.
- NULL은 "모름"이에요. 비교하면 모름이 되고 줄이 조용히 빠져요.

<a id="^p07-s03-1"></a>

### 3.1 표에는 사실을 적고, 표끼리는 값으로 이어요 ^p07-s03-1

![승인 표의 R1이 가진 지역 A와 번호 B17이 자전거 표의 A, B17 줄을 가리키는 그림](assets/cs07_값으로_이어진_표.svg)

**관계 모델(relational model)은** 데이터를 "같은 모양의 사실들의 집합", 곧 표로 나타내고, 표끼리 **값으로** 잇는 방법이에요.

- **행(row)** 하나는 사실 하나예요. "A 지역의 B17은 AVAILABLE이고 버전이 7이다."
- **열(column)은** 그 사실의 항목이고 저마다 타입이 있어요.
- 행에는 **순서가 없어요.** 집합이니까요([01번 3.4 집합·함수·관계](01-foundations.md#^p01-s03-4)). `order by`를 안 쓰면 어떤 순서로 나와도 DB의 잘못이 아니에요.

잘 정리한 엑셀 시트와 비슷해요. **엑셀과 다른 점은** 둘이에요. 엑셀은 칸마다 아무거나 넣을 수 있지만 표는 약속한 타입과 규칙에 어긋나면 **받아 주지 않아요.** 엑셀은 한 줄씩 손으로 찾지만, DB에는 "무엇을 원하는지"만 말하면 **어떻게 찾을지는 DB가 정해요.**

<a id="^p07-s03-2"></a>

### 3.2 DB의 제약은 어느 길로 와도 지나는 마지막 문이에요 ^p07-s03-2

**키(key)는** 행을 하나로 집어내는 열의 묶음이에요. 우리 자전거의 키는 `bike_id`가 아니라 **`(tenant_id, bike_id)`예요.** B17이 A에도 B에도 있으니까요.

| 제약 | 막는 일 | 우리 스키마에서 |
|---|---|---|
| 기본 키(primary key) | 같은 것이 두 번, 비어 있는 식별자 | `(tenant_id, bike_id)` |
| 외래 키(foreign key) | 없는 것을 가리키기 | 승인은 있는 자전거만 |
| 유일(unique) | 업무 규칙상 하나여야 할 것이 둘 | 진행 중 승인은 자전거마다 하나 |
| 검사(check) | 말이 안 되는 값 | 상태는 `AVAILABLE`이나 `HELD`만 |
| 비어 있지 않음(not null) | 빠진 값 | 거의 모든 열 |

> [!quote]- 코드 전체: 표 세 개와 제약
> ```sql title="labs/07/schema.sql#tables"
> create table bike (
>   tenant_id text    not null,
>   bike_id   text    not null,
>   status    text    not null check (status in ('AVAILABLE', 'HELD')),
>   version   integer not null check (version >= 0),
>   primary key (tenant_id, bike_id)                       -- A/B17과 B/B17은 다른 자전거
> );
>
> create table rental_approval (
>   approval_id bigint generated always as identity primary key,
>   tenant_id   text not null,
>   bike_id     text not null,
>   user_id     text not null,
>   approved_at timestamptz not null default now(),
>   released_at timestamptz,                               -- 반납하면 채워요. 진행 중이면 비어 있어요
>   foreign key (tenant_id, bike_id) references bike (tenant_id, bike_id)
> );
>
> -- 진행 중인 승인은 자전거마다 많아야 하나. 코드가 틀려도 DB가 막아요
> create unique index one_active_approval on rental_approval (tenant_id, bike_id) where released_at is null;
>
> create table idempotency_record (
>   tenant_id   text not null,
>   user_id     text not null,
>   operation   text not null,
>   idem_key    text not null,
>   request     jsonb not null,                            -- 같은 키로 내용을 바꿨는지 비교해요
>   approval_id bigint references rental_approval (approval_id),
>   primary key (tenant_id, user_id, operation, idem_key)
> );
> ```

**애플리케이션에서 검사해도 DB에 또 걸어요.** 애플리케이션의 검사는 **그 코드를 지나는 요청만** 막아요. 다른 서비스, 급하게 실행한 SQL, 버그가 있는 새 버전은 그 코드를 안 지나요. 그래서 애플리케이션은 **친절한 설명**을, DB는 **절대적인 보장**을 맡아요.

![B17의 승인 기록에서 반납한 옛 승인은 몇 건이든 되고, 진행 중인 승인은 두 번째부터 거절되는 그림](assets/cs07_진행_중인_것만_하나.svg)

**코드: 진행 중인 승인은 자전거마다 하나**

```sql
create unique index one_active_approval on rental_approval (tenant_id, bike_id)
 where released_at is null;
```

조건이 붙은 이런 유일 인덱스를 **부분 유일 인덱스**라고 해요. 이 문법은 PostgreSQL의 것이고 모든 DB에 있지는 않아요.

<a id="^p07-s03-3"></a>

### 3.3 한 사실을 두 곳에 적으면 언젠가 달라져요 ^p07-s03-3

![대여 기록마다 대여소 주소를 적은 표를, 대여 표와 대여소 표로 나눠 시청역 주소를 한곳에만 적는 그림](assets/cs07_주소를_한곳에만.svg)

대여마다 주소를 함께 적으면 세 가지가 어긋나요.

- **갱신 이상**: 시청역의 주소가 바뀌면 여러 줄을 고쳐야 해요. 하나를 빠뜨리면 주소가 두 개가 돼요.
- **삽입 이상**: 아직 아무도 안 빌린 새 대여소는 넣을 줄이 없어요.
- **삭제 이상**: R2를 지우면 강변역의 주소까지 사라져요.

**원인은 한 줄에 섞인 서로 다른 사실이에요.** 주소는 대여가 아니라 대여소가 정하는 값이에요. 이렇게 "무엇이 무엇을 정하는가"를 **함수적 종속**이라고 하고, `대여소 → 주소`로 적어요. 회원 이름을 대여마다 적어도 같은 일이 생겨요.

**정규화(normalization)는** 이런 사실들을 따로 떼어 한곳에만 적는 일이에요.

| 단계 | 쉬운 말 | 예 |
|---|---|---|
| 1정규형 | 한 칸에는 값 하나 | `쿠폰: C10,C20`을 나누기 |
| 2정규형 | 키가 여러 열이면, 그 **전체**가 정하는 것만 | 키가 `(대여, 쿠폰)`일 때 대여 시각은 대여만으로 정해지니 떼어 냄 |
| 3정규형 | 키가 **아닌** 열이 다른 열을 정하면 떼어 냄 | `대여소 → 주소` |

한 줄로 외우면 "모든 열은 **키가, 키 전체가, 오직 키만** 정한다"예요.

**대여 당시의 요금은 복사해 둬요.** 그때의 요금은 요금표를 바꿔도 변하면 안 되니까요. 이것은 중복이 아니라 **"그때의 요금"이라는 다른 사실**이에요. 진짜 반정규화는 조회를 빠르게 하려고 같은 사실을 두 곳에 두는 것이고, 그때는 **둘을 맞추는 책임**이 생겨요. 정규화한 다음, 재 보고, 필요한 곳만 어겨요.

<a id="^p07-s03-4"></a>

### 3.4 NULL과 비교하면 답도 "모름"이에요 ^p07-s03-4

![쿠폰이 C10이 아닌 대여를 찾을 때 <>는 0건, is distinct from은 3건, 대여한 적 없는 회원을 찾을 때 not in은 0건, not exists는 1건인 결과](assets/cs07_모름과의_비교.svg)

**NULL은 값이 아니라 "모름"이에요.** 0도, 빈 글자도 아니에요. 모르는 것과 비교하면 답도 "모름"이고, `where`는 **참인 줄만** 통과시켜요.

> [!quote]- 코드 전체: NULL, 세기, 조인, 집계
> ```sql title="labs/07/basics.sql"
> -- NULL, 조인, 집계에서 자주 틀리는 것들이에요
> \pset footer off
> \pset null '(null)'
> \set QUIET on
> drop schema if exists b cascade; create schema b; set search_path = b;
> create table member (user_id text primary key, name text);
> create table rental (rental_id text primary key, user_id text references member, minutes int, coupon text);
> create table payment (rental_id text references rental, amount int);
> insert into member values ('U1','가람'), ('U2','나래'), ('U3','다온');
> insert into rental values ('R1','U1',30,'C10'), ('R2','U1',10,null), ('R3','U2',50,null), ('R4',null,20,null);
> insert into payment values ('R1',1000), ('R1',500), ('R3',2000);
>
> \echo '[1] NULL은 값이 아니라 "모름"'
> select null = null as "null = null", null <> 'C10' as "null <> C10", null is null as "null is null", 1 in (2, null) as "1 in (2,null)", 1 not in (2, null) as "1 not in (2,null)";
> \echo '[2] C10이 아닌 대여를 찾기. 쿠폰을 안 쓴 대여가 빠져요'
> select 'coupon <> C10' as query, count(*) from rental where coupon <> 'C10'
> union all select 'is distinct from', count(*) from rental where coupon is distinct from 'C10';
> \echo '[3] 대여한 적 없는 회원. NOT IN과 NULL'
> select 'not in' as query, count(*) from member where user_id not in (select user_id from rental)
> union all select 'not exists', count(*) from member m where not exists (select 1 from rental r where r.user_id = m.user_id);
> \echo '[4] 세기'
> select count(*) as "count(*)", count(coupon) as "count(coupon)", sum(minutes) as sum, avg(minutes)::numeric(5,1) as avg from rental;
> \echo '[5] 안쪽 조인과 왼쪽 조인'
> select m.name, r.rental_id from member m join rental r using (user_id) order by 1, 2;
> select m.name, r.rental_id from member m left join rental r using (user_id) order by 1, 2;
> \echo '[6] 조인이 행을 불려서 합이 틀려요. 가람의 이용 시간은 30+10=40분'
> select m.name, sum(r.minutes) as wrong_minutes, sum(p.amount) as amount from member m join rental r using (user_id) left join payment p using (rental_id) group by 1 order by 1;
> select m.name, sum(r.minutes) as minutes, sum(p.amount) as amount from member m join rental r using (user_id)
>   left join (select rental_id, sum(amount) as amount from payment group by 1) p using (rental_id) group by 1 order by 1;
> \echo '[7] 묶기 전에 거르기(where)와 묶은 뒤에 거르기(having)'
> select user_id, count(*) from rental where minutes >= 20 group by 1 having count(*) >= 1 order by 1;
> drop schema b cascade;
> ```

> [!quote]- 실제 출력 전체: NULL, 세기, 조인, 집계
> ```text title="labs/07/basics.out"
> Null display is "(null)".
> [1] NULL은 값이 아니라 "모름"
>  null = null | null <> C10 | null is null | 1 in (2,null) | 1 not in (2,null)
> -------------+-------------+--------------+---------------+-------------------
>  (null)      | (null)      | t            | (null)        | (null)
>
> [2] C10이 아닌 대여를 찾기. 쿠폰을 안 쓴 대여가 빠져요
>       query       | count
> ------------------+-------
>  coupon <> C10    |     0
>  is distinct from |     3
>
> [3] 대여한 적 없는 회원. NOT IN과 NULL
>    query    | count
> ------------+-------
>  not in     |     0
>  not exists |     1
>
> [4] 세기
>  count(*) | count(coupon) | sum | avg
> ----------+---------------+-----+------
>         4 |             1 | 110 | 27.5
>
> [5] 안쪽 조인과 왼쪽 조인
>  name | rental_id
> ------+-----------
>  가람 | R1
>  가람 | R2
>  나래 | R3
>
>  name | rental_id
> ------+-----------
>  가람 | R1
>  가람 | R2
>  나래 | R3
>  다온 | (null)
>
> [6] 조인이 행을 불려서 합이 틀려요. 가람의 이용 시간은 30+10=40분
>  name | wrong_minutes | amount
> ------+---------------+--------
>  가람 |            70 |   1500
>  나래 |            50 |   2000
>
>  name | minutes | amount
> ------+---------+--------
>  가람 |      40 |   1500
>  나래 |      50 |   2000
>
> [7] 묶기 전에 거르기(where)와 묶은 뒤에 거르기(having)
>  user_id | count
> ---------+-------
>  U1      |     1
>  U2      |     1
>  (null)  |     1
> ```

- **`null = null`도 참이 아니에요.** 모르는 두 값이 같은지 알 수 없으니까요. 그래서 `is null`이 따로 있어요.
- **`<>`는 오류 없이 줄을 빼먹어서 더 위험해요.**
- **`not in`의 목록에 `null`이 하나라도 있으면 언제나 0건이에요.** "U3은 이 목록에 없나?"에 "모르는 값이 U3일 수도 있어서 모름"이 되기 때문이에요. `not exists`를 쓰세요.
- **`count(*)`는 줄 수, `count(열)`은 그 열이 `null`이 아닌 줄 수예요.**

**SQL은 적는 순서와 생각하는 순서가 달라요.** SQL은 **무엇을 원하는지**를 적는 언어라서예요.

```text
적는 순서    select … from … where … group by … having … order by … limit
생각 순서    from → where → group by → having → select → order by → limit
```

그래서 `where`에서는 `select`에서 붙인 별명을 못 쓰고, 묶은 결과를 거르려면 `having`을 써야 해요. 이것은 뜻을 이해하는 순서이고, 실제로는 DB가 결과가 같은 다른 방법으로 실행해요.

**값이 같은 줄끼리는 순서가 약속되지 않아요.** `order by minutes`로 페이지를 나눠 보여 줄 때 어떤 줄이 두 번 나오거나 빠질 수 있어요. 마지막에 키를 더해 `order by minutes, rental_id`로 써요.

<a id="^p07-s03-5"></a>

### 3.5 조인하면 한 줄이 여러 줄로 불어날 수 있어요 ^p07-s03-5

![R1 30분에 결제 1,000원과 500원이 이어져 두 줄이 되고, R2 10분과 합쳐 40분이어야 할 이용 시간이 70분이 되는 그림](assets/cs07_조인이_불린_줄.svg)

**조인(join)은** 두 표의 줄을 조건에 맞게 짝지어 넓은 줄을 만드는 일이에요.

- **안쪽 조인**: 짝이 있는 줄만. 대여한 적 없는 다온은 안 나와요.
- **왼쪽 조인**: 왼쪽은 모두 남기고 짝이 없으면 `null`. 다온이 `null`과 함께 나와요.

왼쪽 조인 뒤에 `where r.minutes >= 20`을 쓰면 `null`인 줄이 걸러져서 안쪽 조인처럼 돼요. 오른쪽 표의 조건은 `on`에 적어야 해요.

**집계(aggregation)는** 여러 줄을 묶어 하나로 줄이는 일이에요. 조인한 뒤에 집계하면 불어난 줄까지 더해요. **먼저 결제를 대여마다 하나로 묶고, 그다음에 이어야** 해요.

**코드: 결제를 먼저 묶으면 가람은 40분이에요**

```sql
select m.name, sum(r.minutes) as minutes, sum(p.amount) as amount
  from member m join rental r using (user_id)
  left join (select rental_id, sum(amount) as amount
               from payment group by 1) p using (rental_id)
 group by 1 order by 1;
```

조인을 쓸 때마다 물으세요. "이 조인 뒤에 한 줄이 여러 줄이 될 수 있나?"

**조인하는 방법은 DB가 골라요.**

- **중첩 반복**: 한 줄마다 상대를 찾아봐요.
- **해시 조인**: 한쪽으로 해시 테이블([04번 4.1 해시 테이블](04-data-structures.md#^p04-s04-1))을 만들어 찾아요.
- **병합 조인**: 양쪽을 정렬해 두 손가락으로 나란히 훑으며 합쳐요([05번 4.3 투 포인터·슬라이딩 윈도·누적합](05-algorithms.md#^p05-s04-3)).

<a id="^p07-s04"></a>

## 04 핵심 개념: 자전거는 잡혔는데 승인 기록이 없으면 어떡할까요? ^p07-s04

**세 가지 변경을 하나로 묶어, 함께 되거나 함께 없던 일로 해요.**

![자전거 상태, 승인 기록, 다시 보낼 결과의 변경을 하나로 묶어 커밋하면 모두 남고 롤백하면 모두 사라지는 그림](assets/cs07_셋이_함께.svg)

- 원자성은 "전부 아니면 전무"예요. 동시에 해도 안전하다는 뜻은 아니에요.
- 두 사람 경쟁(T3)은 조건부 갱신 한 문장이 막아요.
- 인덱스는 읽기를 빠르게, 쓰기를 느리게 해요.

<a id="^p07-s04-1"></a>

### 4.1 트랜잭션에는 함께 참이어야 하는 것만 넣어요 ^p07-s04-1

![자전거 상태, 승인 기록, 멱등 결과는 트랜잭션 안에, 외부 API 호출, 알림, 사용자 입력 기다리기는 밖에 두는 구분](assets/cs07_안에_둘_것과_밖에_둘_것.svg)

**트랜잭션(transaction)은** 여러 변경을 하나로 묶어, **모두 반영되거나 하나도 반영되지 않게** 하는 단위예요. `begin`으로 시작해 `commit`이나 `rollback`으로 끝나요.

| 글자 | 약속 | 우리 사례에서 | 오해하기 쉬운 점 |
|---|---|---|---|
| **A** 원자성 | 전부 아니면 전무 | 저장 중 고장(T6). 중간에 실패하면 자전거도 되돌아옴 | "동시에 실행돼도 안전하다"는 뜻이 아니에요 |
| **C** 일관성 | 제약을 어기는 상태로 끝나지 않음 | 유일 제약을 어기면 커밋 못 함 | 업무 규칙을 DB가 **아는 만큼만** 지켜요 |
| **I** 격리성 | 동시에 해도 서로 덜 방해함 | 두 사람 경쟁(T3) | **정도**가 있어요. 기본 설정은 완전하지 않아요 |
| **D** 지속성 | 커밋한 것은 꺼져도 남음 | 커밋 뒤 전원이 나가도 R1이 있음 | 디스크가 고장 나면 복제와 백업의 일이에요 |

**트랜잭션의 경계는 업무가 정해요.** "사용자에게 됐다고 말하려면 무엇이 함께 참이어야 하나?"를 물어요. 멱등 결과를 따로 커밋하면 그 사이에 죽었을 때 "승인은 있는데 같은 키로 다시 오면 처음 온 것으로 보는" 틈이 생겨요.

**외부 호출과 기다리는 일은 밖에 둬요.** 트랜잭션은 잠금과 연결을 쥐고 있어서 길어질수록 남을 기다리게 하고, 외부에 보낸 것은 롤백해도 되돌아오지 않아요([13번 4.6 아웃박스와 소비자 중복 제거](13-distributed-systems.md#^p13-s04-6)).

<a id="^p07-s04-2"></a>

### 4.2 격리 수준은 남의 변경이 얼마나 보일지 정해요 ^p07-s04-2

![Read Committed는 7을 읽고 남이 바꾼 뒤 8을 읽으며, Repeatable Read는 8을 읽고 남이 9로 바꾼 뒤에도 8을 읽는 비교](assets/cs07_두_번_읽으면.svg)

하나씩 차례로 실행하면 가장 안전하지만 느려요. 그래서 겹쳐 실행하되 **얼마나 서로 안 보이게 할지**를 골라요. 덜 가릴수록 이런 일이 생겨요.

| 이상 현상 | 무슨 일 | 대여 예 |
|---|---|---|
| 더티 읽기 | 아직 커밋 안 한 것을 읽음 | 롤백될 승인을 보고 "빌려 갔네"라고 판단 |
| 반복 불가능한 읽기 | 같은 줄을 두 번 읽었는데 값이 다름 | 버전이 7이었다가 8 |
| 팬텀 읽기 | 같은 조건으로 두 번 찾았는데 줄이 늘거나 줄어듦 | 가능한 자전거가 2대였다가 3대 |
| 갱신 분실 | 둘 다 읽고 고쳐 써서 하나가 덮임 | 둘 다 버전 8로 씀 |
| 쓰기 왜곡 | 저마다 다른 줄을 고쳤는데 합치면 규칙이 깨짐 | "한 대는 남겨 두기"를 둘이 함께 어김 |

PostgreSQL 18의 문서가 정한 약속이에요.

| 격리 수준 | 더티 | 반복 불가능 | 팬텀 | 직렬화 이상 |
|---|---|---|---|---|
| Read Uncommitted | PostgreSQL에서는 안 생김 | 생길 수 있음 | 생길 수 있음 | 생길 수 있음 |
| **Read Committed**(기본) | 안 생김 | 생길 수 있음 | 생길 수 있음 | 생길 수 있음 |
| Repeatable Read | 안 생김 | 안 생김 | PostgreSQL에서는 안 생김 | 생길 수 있음 |
| Serializable | 안 생김 | 안 생김 | 안 생김 | 안 생김 |

> [!quote]- 실제 출력 전체: 두 세션으로 두 번 읽기, 그리고 고치기
> ```text title="labs/07/levels.out"
>
> # 읽기, READ COMMITTED에서는 같은 트랜잭션에서 두 번 읽은 값이 달라질 수 있어요
>   A> begin isolation level read committed;
>   A> select version from bike where (tenant_id,bike_id)=('A','B18');
>        version
>       ---------
>              7
>   B> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
>       바뀐 행 1개
>   A> select version from bike where (tenant_id,bike_id)=('A','B18');
>        version
>       ---------
>              8
>   A> commit;
>
> # 읽기, REPEATABLE READ에서는 처음 본 장면이 유지돼요
>   A> begin isolation level repeatable read;
>   A> select version from bike where (tenant_id,bike_id)=('A','B18');
>        version
>       ---------
>              8
>   B> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
>       바뀐 행 1개
>   A> select version from bike where (tenant_id,bike_id)=('A','B18');
>        version
>       ---------
>              8
>
> # 쓰기. 그 장면을 믿고 고치려고 하면 PostgreSQL은 오류로 알려 줘요
>   A> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
>       ERROR:  could not serialize access due to concurrent update
>   A> rollback;
> ```

**옛 사진을 믿고 고치면 PostgreSQL은 오류를 내요.** Repeatable Read에서 8을 본 뒤 남이 9로 바꾼 행을 고치려고 한 결과예요.

```text
  A> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
      ERROR:  could not serialize access due to concurrent update
```

오류를 받으면 **트랜잭션 전체를 다시** 해야 해요. 재시도 코드 없이 격리 수준만 올리면 사용자가 오류를 봐요.

<a id="^p07-s04-3"></a>

### 4.3 조건부 갱신은 확인과 변경을 한 문장으로 해요 ^p07-s04-3

![읽기, 판단, 쓰기로 나눈 세 문장은 사이에 틈이 있고, 조건부 갱신은 한 문장 안에서 조건 확인과 변경이 함께 일어나는 비교](assets/cs07_틈이_없는_한_문장.svg)

**코드: 두 사람 경쟁(T3)을 막는 한 문장**

```sql
update bike
   set status = 'HELD', version = version + 1
 where tenant_id = 'A' and bike_id = 'B17'
   and status = 'AVAILABLE';          -- 이 조건이 심판이에요
```

**바뀐 행의 수를 반드시 봐요.** 1이면 이겼고, 0이면 졌어요.

**판단에 무엇이 필요한지에 따라 방법을 골라요.**

| 방법 | 코드 | 어울리는 때 |
|---|---|---|
| 조건부 갱신 | `where status = 'AVAILABLE'` | 판단이 그 행의 값으로 충분할 때. **우리 기본 선택** |
| 버전 비교(낙관적 잠금) | `where version = 7` | 화면에서 읽은 뒤 한참 있다가 저장할 때. 내가 본 뒤로 안 바뀌었는지 확인 |
| 먼저 잠그고 읽기(비관적 잠금) | `select … for update` | 판단에 여러 행과 계산이 필요할 때. 잠금 시간이 길어져요 |

낙관적, 비관적은 "부딪힐 것 같은가"에 대한 태도예요. 낙관적 잠금은 이름과 달리 **아무것도 잠그지 않고** 마지막에 확인해요.

<a id="^p07-s04-4"></a>

### 4.4 인덱스는 갈림길로 내려가 잎에서 옆으로 읽어요 ^p07-s04-4

![뿌리에서 A, U77 갈림길로 두 번 내려가 잎에 닿고, 이어진 잎을 따라 최근 대여를 차례로 읽는 B+ 트리](assets/cs07_잎에서_옆으로.svg)

**인덱스(index)는** 표와 따로 두는, 정렬된 찾아보기예요. 대부분의 관계형 DB에서 기본은 **B+ 트리**예요.

메모리의 균형 트리(04번)와 이런 점이 달라요.

- **마디가 커요.** 마디 하나가 디스크에서 한 번에 읽는 단위(PostgreSQL은 8KB)라서 키가 수백 개 들어가요. 그래서 수억 건도 서너 층이면 돼요.
- **진짜 정보는 잎에만** 있어요. 위층은 길 안내만 해요.
- **잎끼리 이어져 있어요.** 시작점만 찾으면 옆으로 읽어 가면 돼서 범위 조회가 빨라요.

![지역, 회원, 날짜 순으로 정렬된 인덱스에서 지역과 회원을 알면 좁은 구간, 지역과 날짜만 알면 B 지역 전체를 읽는 띠](assets/cs07_좁아지는_구간.svg)

**복합 인덱스 `(tenant_id, user_id, started_at desc)`는** 전화번호부가 성, 이름 순으로 정렬된 것과 같아요.

| 조건 | 이 인덱스가 하는 일 |
|---|---|
| `tenant='A' and user='U77'` | 딱 그 구간만 읽어요 |
| 위 + `order by started_at desc limit 5` | 이미 그 순서라 정렬이 없어요. 다섯 줄에서 멈춰요 |
| `tenant='B' and started_at >= …` | `tenant='B'` 구간을 **모두** 훑으면서 날짜를 확인해요. 가운데(`user_id`)가 비어서 좁히지 못해요 |
| `user='U77'`만 | 앞이 비었어요. **DB와 버전에 따라 달라요** |

**"맨 앞 열이 없으면 인덱스를 못 쓴다"는 오래된 규칙이에요.** PostgreSQL 18은 앞 열의 종류가 적으면 종류마다 건너뛰며 찾는 [skip scan](https://www.postgresql.org/docs/18/indexes-multicolumn.html)을 쓸 수 있어요. 지역이 두 개뿐인 실습 3에서 실제로 `Index Searches: 5`가 나왔어요. 그렇다고 앞 열을 아무거나 둬도 된다는 뜻은 아니에요. 지역이 5,000개라면 이 방법은 힘을 못 써요. 문서도 앞 열에 조건이 있을 때 가장 효율적이라고 적어요.

**열의 순서는 이렇게 정해요.** 같음(`=`)으로 거르는 열을 앞에, 정렬이나 범위로 쓰는 열을 그 뒤에 둬요. 여러 지역이 함께 쓰는 표라면 `tenant_id`를 맨 앞에 둬서 성능과 지역 분리를 함께 얻어요.

**안 쓰는 인덱스는 쓰기를 느리게 하는 짐이에요.** 실습 3에서 20만 건을 넣는 데 인덱스가 없으면 0.17초, 네 개면 2.54초였어요. 약 **15배**예요. 줄 하나를 넣을 때마다 트리 네 개를 고치기 때문이에요.

<a id="^p07-s04-5"></a>

### 4.5 키를 먼저 남기고, 이기면 기록하고, 한꺼번에 커밋해요 (완료 과제) ^p07-s04-5

![멱등 기록을 넣어 처음이면 조건부 갱신으로, 이미 있으면 저장된 결과로 가고, 갱신이 1행이면 승인과 결과를 적어 커밋, 0행이면 롤백하는 흐름](assets/cs07_승인_한_건의_흐름.svg)

**코드: 같은 부탁이면 0행이 되는 insert**

```sql
insert into idempotency_record
  (tenant_id, user_id, operation, idem_key, request)
values (:'tenant', :'user', 'APPROVE', :'key',
  jsonb_build_object('bike_id', :'bike'))
on conflict do nothing
```

전체 코드의 `\if`와 `\gset`은 psql이라는 명령줄 도구의 문법이고, 실제 서비스에서는 Java가 그 자리를 맡아요.

> [!quote]- 코드 전체: 승인 한 건을 처리하는 SQL
> ```sql title="labs/07/approve.sql#approve"
> begin;
> -- 멱등 기록부터. 이 부탁을 처음 받았나? 같은 키가 처리 중이면 그 결과가 정해질 때까지 여기서 기다려요
> with claimed as (
>   insert into idempotency_record (tenant_id, user_id, operation, idem_key, request)
>   values (:'tenant', :'user', 'APPROVE', :'key', jsonb_build_object('bike_id', :'bike'))
>   on conflict do nothing
>   returning 1
> ) select count(*) = 1 as first from claimed \gset
>
> \if :first
>   -- 조건부 갱신. 아직 AVAILABLE일 때만 바꿔요. 바뀐 행이 0개면 누가 먼저 가져간 거예요
>   with held as (
>     update bike set status = 'HELD', version = version + 1
>     where tenant_id = :'tenant' and bike_id = :'bike' and status = 'AVAILABLE'
>     returning 1
>   ) select count(*) = 1 as won from held \gset
>   \if :won
>     \if :fail
>       \echo '  예외 발생! 자전거는 바꿨지만 승인 기록은 아직 없어요. 롤백해요'
>       rollback;
>       \quit
>     \endif
>     -- 승인 기록과 다시 보낼 결과를 같은 트랜잭션에 남겨요
>     insert into rental_approval (tenant_id, bike_id, user_id) values (:'tenant', :'bike', :'user') returning approval_id \gset
>     update idempotency_record set approval_id = :approval_id
>      where (tenant_id, user_id, operation, idem_key) = (:'tenant', :'user', 'APPROVE', :'key');
>     commit;
>     \echo '  201 R':approval_id :tenant/:bike 'HELD'
>   \else
>     rollback;                                            -- 멱등 기록도 함께 사라져요
>     \echo '  409 BIKE_UNAVAILABLE'
>   \endif
> \else
>   select r.request = jsonb_build_object('bike_id', :'bike') as same, r.approval_id
>     from idempotency_record r
>    where (tenant_id, user_id, operation, idem_key) = (:'tenant', :'user', 'APPROVE', :'key') \gset
>   commit;
>   \if :same
>     \echo '  201 R':approval_id :tenant/:bike 'HELD (저장된 결과)'
>   \else
>     \echo '  409 KEY_REUSED'
>   \endif
> \endif
> ```

- **멱등 기록이 맨 먼저예요.** 기본 키가 `(지역, 사용자, 작업, 키)`라서 같은 부탁은 두 번 못 들어가요. 같은 키가 처리 중이면 그 결과가 정해질 때까지 여기서 기다려요.
- **지면 멱등 기록도 함께 롤백해요.** 나중에 같은 키로 다시 와도 새로 판단해요. "실패한 결과는 저장하지 않는다"가 우리 계약이에요.
- **저장된 결과를 볼 때 내용도 비교해요.** 같은 `k1`인데 본문이 B18이면 `KEY_REUSED`예요(다른 요청에 같은 키, T4).

**남의 지역(T5)은 이 SQL이 막지 않아요.** 이 SQL은 `tenant`를 믿고 써요. **누가 A 지역에서 빌릴 수 있는 사람인지**는 애플리케이션이 로그인 정보로 먼저 확인해야 해요([12번 5.1 남의 지역 요청이 거절되는 과정](12-security.md#^p12-s05-1)).

<a id="^p07-s05"></a>

## 05 내부 동작 원리: 두 사람이 같은 순간에 보내면 DB 안에서는 무슨 일이 벌어질까요? ^p07-s05

**한쪽이 행을 잠그고, 다른 쪽은 기다렸다가 최신 값으로 조건을 다시 확인해요.**

![세션 A가 B17 행을 잠그고 1행을 바꾸는 동안 세션 B는 기다리고, A가 커밋한 뒤 최신 값 HELD로 조건을 다시 확인해 0행이 되는 순서](assets/cs07_기다렸다가_다시_확인.svg)

- 남은 커밋 전의 중간 상태를 한 번도 보지 못해요.
- 읽는 쪽은 기다리지 않고 옛 버전을 봐요.
- 커밋은 로그가 저장 장치까지 내려갔다는 뜻이에요.

<a id="^p07-s05-1"></a>

### 5.1 남에게는 커밋한 순간 한꺼번에 보여요 ^p07-s05-1

![승인하는 세션이 멱등 기록, 자전거 HELD 8, 승인 R1, 결과를 차례로 바꾸는 동안 다른 세션은 커밋 전까지 AVAILABLE 7만 보는 띠](assets/cs07_커밋한_순간_한꺼번에.svg)

> [!note]- 순간마다 세 표에 든 값
> | 순간 | bike A/B17 | rental_approval | idempotency_record | 다른 세션이 보는 것 |
> |---|---|---|---|---|
> | 처음 | AVAILABLE, 7 | 없음 | 없음 | AVAILABLE, 7 |
> | 멱등 기록 | AVAILABLE, 7 | 없음 | k1, 결과 비어 있음 | AVAILABLE, 7 |
> | 조건부 갱신 | **HELD, 8** | 없음 | k1, 비어 있음 | **AVAILABLE, 7** (그대로) |
> | 승인 기록 | HELD, 8 | **R1** | k1, 비어 있음 | AVAILABLE, 7 |
> | 결과 기록 | HELD, 8 | R1 | k1 → **R1** | AVAILABLE, 7 |
> | `commit` | HELD, 8 | R1 | k1 → R1 | **모두 한꺼번에 보임** |

커밋 전에 예외가 나면(저장 중 고장, T6) 세 표 모두 처음 상태로 돌아가요. A/B18과 B/B17은 한 번도 변하지 않아요.

<a id="^p07-s05-2"></a>

### 5.2 조건 없이 바꾸면 트랜잭션 안에서도 승인이 두 건이 돼요 ^p07-s05-2

![읽고 판단한 뒤 조건 없이 바꾸면 승인 2건, 같은 코드라도 유일 인덱스가 있으면 오류, 조건부 갱신은 0행이라 승인 1건인 결과](assets/cs07_세_가지_방법의_결과.svg)

**조건부 갱신에서 B가 0행인 이유는** 다시 확인하기 때문이에요. 잠금을 얻은 PostgreSQL은 그 행의 **최신 값으로 `where`를 다시 확인**하고, 이제 `HELD`라서 조건에 안 맞아요. A가 롤백했다면 B는 1행을 받아 이겼을 거예요. 누가 이길지는 정해져 있지 않고, **한 명만 이긴다**는 것이 약속이에요.

> [!quote]- 실제 출력 전체: 두 사람이 조건부 갱신으로 겹칠 때
> ```text title="labs/07/t3.out"
>
> # 두 사람 경쟁(T3), 조건부 갱신. 두 사람이 A/B17을 동시에 원해요
>   A> begin;
>   B> begin;
>   A> update bike set status='HELD', version=version+1 where tenant_id='A' and bike_id='B17' and status='AVAILABLE';
>       바뀐 행 1개
>   B> update bike set status='HELD', version=version+1 where tenant_id='A' and bike_id='B17' and status='AVAILABLE';
>       … 잠금을 기다리는 중
>   A> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U1');
>       바뀐 행 1개
>   A> commit;
>   B  (기다리던 문장의 결과)
>       바뀐 행 0개
>   B> rollback;
>   A> select bike_id, status, version, (select count(*) from rental_approval) as approvals from bike where (tenant_id,bike_id)=('A','B17');
>        bike_id | status | version | approvals
>       ---------+--------+---------+-----------
>        B17     | HELD   |       8 |         1
> ```

**트랜잭션으로 감싸는 것만으로는 두 사람 경쟁(T3)이 해결되지 않아요.** 읽고, 애플리케이션이 "빌릴 수 있네"라고 판단하고, 조건 없이 바꾸는 코드예요. Read Committed는 "커밋된 것만 읽는다"를 약속하지, "읽은 뒤에 안 바뀐다"를 약속하지 않아요. 오류도 경고도 없고, 버전이 8이라 멀쩡해 보이기까지 해요.

> [!quote]- 실제 출력 전체: 읽고, 판단하고, 조건 없이 바꾸기
> ```text title="labs/07/t3_wrong.out"
>
> # 두 사람 경쟁(T3), 틀린 방법. 먼저 읽고, 애플리케이션이 판단하고, 조건 없이 바꿔요 (보호용 유일 인덱스도 잠시 뺐어요)
>   A> drop index one_active_approval;
>   A> begin;
>   B> begin;
>   A> select status, version from bike where (tenant_id,bike_id)=('A','B17');
>         status   | version
>       -----------+---------
>        AVAILABLE |       7
>   B> select status, version from bike where (tenant_id,bike_id)=('A','B17');
>         status   | version
>       -----------+---------
>        AVAILABLE |       7
>   A> update bike set status='HELD', version=8 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   A> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U1');
>       바뀐 행 1개
>   A> commit;
>   B> update bike set status='HELD', version=8 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   B> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U2');
>       바뀐 행 1개
>   B> commit;
>   A> select b.status, b.version, count(*) as approvals, string_agg(user_id, ',' order by user_id) as users from bike b join rental_approval a using (tenant_id,bike_id) where (tenant_id,bike_id)=('A','B17') group by 1,2;
>        status | version | approvals | users
>       --------+---------+-----------+-------
>        HELD   |       8 |         2 | U1,U2
> ```

**조건부 갱신은 올바른 답을 주고, 유일 제약은 틀린 코드를 막아요.** 둘 다 둬요. DB가 거절한 오류는 사용자에게 `409 BIKE_UNAVAILABLE`로 바꿔서 알려 줘요.

> [!quote]- 실제 출력 전체: 같은 틀린 코드에 유일 인덱스를 두었을 때
> ```text title="labs/07/t3_index.out"
>
> # 두 사람 경쟁(T3), 틀린 코드라도 유일 인덱스가 있으면
>   A> begin;
>   B> begin;
>   A> update bike set status='HELD', version=8 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   A> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U1');
>       바뀐 행 1개
>   A> commit;
>   B> update bike set status='HELD', version=8 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   B> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U2');
>       ERROR:  duplicate key value violates unique constraint "one_active_approval"
>   B> rollback;
>   A> select count(*) as approvals from rental_approval;
>        approvals
>       -----------
>                1
> ```

**같은 요청이 겹치는 것(T7)은 다른 문제예요.** 조건부 갱신만 있으면 승인은 하나지만 두 번째는 `BIKE_UNAVAILABLE`을 받아요. **자기가 확보한 자전거인데 못 빌린다고** 듣는 거예요. 멱등 기록이 이것을 막아요.

![겹쳐 온 같은 k1의 두 번째 insert가 기다렸다가 0행이 되고, 저장된 승인 번호 1을 읽어 같은 결과를 돌려주는 기록](assets/cs07_같은_부탁_알아보기.svg)

> [!quote]- 실제 출력 전체: 같은 k1 요청 두 건이 겹칠 때
> ```text title="labs/07/t7.out"
>
> # 같은 요청 겹침(T7). U1의 같은 k1 요청 두 건이 겹쳐요. 둘 다 멱등 기록부터 넣어요
>   A> begin;
>   B> begin;
>   A> insert into idempotency_record values ('A','U1','APPROVE','k1','{"bike_id":"B17"}') on conflict do nothing;
>       바뀐 행 1개
>   B> insert into idempotency_record values ('A','U1','APPROVE','k1','{"bike_id":"B17"}') on conflict do nothing;
>       … 잠금을 기다리는 중
>   A> update bike set status='HELD', version=version+1 where (tenant_id,bike_id)=('A','B17') and status='AVAILABLE';
>       바뀐 행 1개
>   A> insert into rental_approval (tenant_id, bike_id, user_id) values ('A','B17','U1');
>       바뀐 행 1개
>   A> update idempotency_record set approval_id=1 where (tenant_id,user_id,operation,idem_key)=('A','U1','APPROVE','k1');
>       바뀐 행 1개
>   A> commit;
>   B  (기다리던 문장의 결과)
>       바뀐 행 0개
>   B> select request, approval_id from idempotency_record where (tenant_id,user_id,operation,idem_key)=('A','U1','APPROVE','k1');
>             request       | approval_id
>       --------------------+-------------
>        {"bike_id": "B17"} |           1
>   B> commit;
>   A> select version, (select count(*) from rental_approval) as approvals from bike where (tenant_id,bike_id)=('A','B17');
>        version | approvals
>       ---------+-----------
>              8 |         1
> ```

A가 실패해 롤백했다면 B의 `insert`가 성공해서 B가 처리해요. **기다림의 한도는** `set local lock_timeout = '2s'`로 정하고, 넘으면 `409 IN_PROGRESS`로 답해요.

<a id="^p07-s05-3"></a>

### 5.3 고칠 때 덮어쓰지 않고 새 버전을 옆에 써요 ^p07-s05-3

![고친 A는 새 자리의 HELD 8을, B는 옛 자리의 AVAILABLE 7을 보며 두 버전이 함께 있는 그림](assets/cs07_두_버전이_함께.svg)

그래서 A가 B17을 고치는 동안에도 B는 기다리지 않고 읽어요. 이것을 **MVCC(multiversion concurrency control)라고** 해요.

> [!quote]- 실제 출력 전체: 숨은 열까지 찍어 본 두 버전
> ```text title="labs/07/mvcc.out"
>
> # MVCC. 쓰는 사람이 있어도 읽는 사람은 기다리지 않고, 저마다 다른 버전을 봐요
>   A> select status, version, xmin, ctid from bike where (tenant_id,bike_id)=('A','B17');
>         status   | version | xmin | ctid
>       -----------+---------+------+-------
>        AVAILABLE |       7 |  908 | (0,1)
>   A> begin;
>   A> update bike set status='HELD', version=8 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   A> select status, version, xmin, xmax, ctid from bike where (tenant_id,bike_id)=('A','B17');
>        status | version | xmin | xmax | ctid
>       --------+---------+------+------+-------
>        HELD   |       8 |  909 |    0 | (0,4)
>   B> select status, version, xmin, xmax, ctid from bike where (tenant_id,bike_id)=('A','B17');
>         status   | version | xmin | xmax | ctid
>       -----------+---------+------+------+-------
>        AVAILABLE |       7 |  908 |  909 | (0,1)
>   A> commit;
>   B> select status, version, xmin, xmax, ctid from bike where (tenant_id,bike_id)=('A','B17');
>        status | version | xmin | xmax | ctid
>       --------+---------+------+------+-------
>        HELD   |       8 |  909 |    0 | (0,4)
> ```

**B가 옛 버전을 보는 이유는** 그것을 끝낸 909번 트랜잭션이 아직 커밋하지 않았기 때문이에요. 커밋한 뒤에는 B도 새 버전을 봐요. 직접 볼 수 있는 숨은 열이 있어요. `xmin`은 이 버전을 **만든** 트랜잭션, `xmax`는 **끝낸** 트랜잭션, `ctid`는 파일 안의 자리예요.

읽기와 쓰기는 서로 막지 않아요. **쓰기끼리는 여전히 기다려요.**

**긴 트랜잭션은 옛 버전을 못 치우게 해요.** 아무도 안 보는 옛 버전은 PostgreSQL의 VACUUM이 치워요. 트랜잭션을 몇 시간씩 열어 두면 "혹시 저 트랜잭션이 볼지도 몰라서" 못 치우고, 표가 계속 커져요.

새 버전을 다른 곳에 쓰는 방식은 PostgreSQL의 선택이고, MySQL의 InnoDB는 제자리에서 고치고 옛 값을 따로(undo 로그) 적어요.

<a id="^p07-s05-4"></a>

### 5.4 커밋은 로그만 디스크에 내려가면 성공이에요 ^p07-s05-4

![R1은 커밋해 로그에만 내려가고 R2는 커밋하지 않은 채 강제 종료한 뒤, 로그를 다시 적용해 R1만 남는 순서](assets/cs07_로그로_살아난_승인.svg)

커밋할 때마다 표와 인덱스의 여러 곳을 디스크에 쓰면 느려요. 안 쓰면 꺼졌을 때 사라져요. 그래서 로그부터 써요. **WAL(write-ahead logging)의 규칙은** 하나예요. **표를 고친 내용을 디스크에 쓰기 전에, 무엇을 고쳤는지 적은 로그를 먼저 디스크에 쓴다.**

| 비교 | 표 파일 | WAL |
|---|---|---|
| 쓰는 위치 | 여기저기 흩어짐 | 끝에 이어 쓰기 |
| 언제 디스크로 | 나중에 모아서(체크포인트) | 커밋할 때 바로 |
| 한 번에 | 커밋마다 여러 페이지 | 여러 커밋을 묶어 `fsync` 한 번 |

> [!quote]- 실제 출력 전체: 강제로 끄고 다시 켜기
> ```text title="labs/07/crash.out"
> [1] R1을 커밋함
> [2] R2는 넣었지만 커밋 안 함. 실행 중인 트랜잭션: 1개
> [3] 표 파일에 아직 안 내려간 쪽(dirty) 수: 1
> [4] 강제 종료(SIGKILL)
> [5] 다시 켤 때의 로그
>     database system was not properly shut down; automatic recovery in progress
>     redo starts at 0/17AA2D0
>     redo done at 0/17FC5B0
>     database system is ready to accept connections
> [6] 남아 있는 승인: R1
> ```

**R1은 표 파일에 없었는데도 살아났어요.** 다시 켜지면서 마지막 체크포인트 뒤의 로그를 읽어 같은 변경을 다시 적용했기 때문이에요(`redo`). R2는 로그에 커밋 기록이 없어서 사라졌어요.

응답 유실에서 말한 "DB가 커밋했다"([06번 5.4 사라진 응답을 네 가지 사실로 나누기](06-networking.md#^p06-s05-4))의 정확한 뜻은 **로그가 저장 장치까지 내려갔다**예요.

**설정에 따라 약속이 달라져요.** PostgreSQL의 `synchronous_commit = off`는 로그를 내리기 전에 커밋 성공을 답해요. 빨라지는 대신, 꺼지면 **방금 성공이라고 답한 몇 건이 사라질 수 있어요.** 방문 기록에는 괜찮고 대여 승인에는 안 돼요.

<a id="^p07-s06"></a>

## 06 심화 개념: 인덱스를 만들었는데 왜 여전히 느릴까요? ^p07-s06

**인덱스가 있어도 조건이 안 맞으면 읽는 양이 줄지 않아요.**

![읽은 페이지 수가 인덱스 없음 3,712, 지역과 회원 8, 회원만 46, 지역과 날짜 1,230, 전체의 95% 3,712, 전체의 5% 3,700, 함수를 씌움 3,712인 막대](assets/cs07_조건마다_읽은_쪽.svg)

- 실행 계획에서는 시간보다 읽은 페이지 수를 봐요.
- 모두가 같은 순서로 잠그면 교착이 안 생겨요.
- 규칙이 여러 행에 걸치면 조건부 갱신으로는 못 막아요.

[커넥션 풀](#^p07-s06-4)은 서버를 운영한다면 꼭 읽어요. [실행 계획](#^p07-s06-1)은 느린 쿼리를 만났을 때, [쓰기 왜곡](#^p07-s06-3)과 [DB마다 다른 점](#^p07-s06-5)은 격리 수준이나 DB를 고를 때 돌아와도 돼요.

<a id="^p07-s06-1"></a>

### 6.1 실행 계획의 `Buffers`가 실제로 한 일의 양이에요 ^p07-s06-1

![인덱스 없이는 50만 줄을 읽어 3,712쪽, 복합 인덱스로는 5줄만 읽어 8쪽인 실행 계획](assets/cs07_쉰만_줄과_다섯_줄.svg)

어떻게 찾을지는 **옵티마이저(optimizer)가** 여러 방법의 비용을 어림해서 골라요. 그 답이 **실행 계획**이고 `explain`으로 볼 수 있어요. `explain analyze`는 실제로 실행해서 진짜 숫자를 보여 줘요. **`update`나 `delete`에 붙이면 정말로 바뀌니** 트랜잭션 안에서 하고 롤백하세요.

> [!quote]- 실제 출력 전체: 대여 이력 50만 건의 실행 계획 일곱 개와 쓰기 비용
> ```text title="labs/07/index.out"
> [1] 인덱스 없이 한 사람의 최근 이력 5건
>                                  QUERY PLAN
> -----------------------------------------------------------------------------
>  Limit (actual rows=5.00 loops=1)
>    Buffers: shared hit=2304 read=1408
>    ->  Sort (actual rows=5.00 loops=1)
>          Sort Key: started_at DESC
>          Sort Method: top-N heapsort  Memory: 25kB
>          Buffers: shared hit=2304 read=1408
>          ->  Seq Scan on rental (actual rows=27.00 loops=1)
>                Filter: ((tenant_id = 'A'::text) AND (user_id = 'U77'::text))
>                Rows Removed by Filter: 499973
>                Buffers: shared hit=2304 read=1408
>  Planning:
>    Buffers: shared hit=38 read=1
>
> [2] 복합 인덱스 (tenant_id, user_id, started_at desc)
>                                  QUERY PLAN
> ----------------------------------------------------------------------------
>  Limit (actual rows=5.00 loops=1)
>    Buffers: shared hit=5 read=3
>    ->  Index Scan using rental_history on rental (actual rows=5.00 loops=1)
>          Index Cond: ((tenant_id = 'A'::text) AND (user_id = 'U77'::text))
>          Index Searches: 1
>          Buffers: shared hit=5 read=3
>  Planning:
>    Buffers: shared hit=23 read=1
>
> [3] 앞 열이 빠진 조건. tenant_id 없이 user_id만
>                                     QUERY PLAN
> ----------------------------------------------------------------------------------
>  Aggregate (actual rows=1.00 loops=1)
>    Buffers: shared hit=39 read=7
>    ->  Index Only Scan using rental_history on rental (actual rows=29.00 loops=1)
>          Index Cond: (user_id = 'U77'::text)
>          Heap Fetches: 29
>          Index Searches: 5
>          Buffers: shared hit=39 read=7
>  Planning:
>    Buffers: shared hit=3
>
> [4] 가운데 열이 빠진 조건. started_at은 인덱스에 있지만 범위를 좁히지 못해요
>                                                       QUERY PLAN
> ----------------------------------------------------------------------------------------------------------------------
>  Aggregate (actual rows=1.00 loops=1)
>    Buffers: shared hit=1122 read=108
>    ->  Index Only Scan using rental_history on rental (actual rows=1117.00 loops=1)
>          Index Cond: ((tenant_id = 'B'::text) AND (started_at >= '2026-12-01 00:00:00'::timestamp without time zone))
>          Heap Fetches: 1117
>          Index Searches: 1
>          Buffers: shared hit=1122 read=108
>  Planning:
>    Buffers: shared hit=3
>
> [5] 선택도. 전체의 95%를 가져오는 조건
>                         QUERY PLAN
> ----------------------------------------------------------
>  Aggregate (actual rows=1.00 loops=1)
>    Buffers: shared hit=3712
>    ->  Seq Scan on rental (actual rows=474895.00 loops=1)
>          Filter: (tenant_id = 'A'::text)
>          Rows Removed by Filter: 25105
>          Buffers: shared hit=3712
>  Planning:
>    Buffers: shared hit=19 read=1
>
> [6] 선택도. 전체의 5%를 가져오는 조건
>                                   QUERY PLAN
> -------------------------------------------------------------------------------
>  Aggregate (actual rows=1.00 loops=1)
>    Buffers: shared hit=3676 read=24
>    ->  Index Scan using rental_tenant on rental (actual rows=25105.00 loops=1)
>          Index Cond: (tenant_id = 'B'::text)
>          Index Searches: 1
>          Buffers: shared hit=3676 read=24
>
> [7] 열에 함수를 씌우면
>                                   QUERY PLAN
> ------------------------------------------------------------------------------
>  Aggregate (actual rows=1.00 loops=1)
>    Buffers: shared hit=3712
>    ->  Seq Scan on rental (actual rows=27.00 loops=1)
>          Filter: ((tenant_id = 'A'::text) AND (lower(user_id) = 'u77'::text))
>          Rows Removed by Filter: 499973
>          Buffers: shared hit=3712
>
> [8] 크기와 쓰기 비용
>  table_size | history_index
> ------------+---------------
>  29 MB      | 17 MB
>
> Time: 170.294 ms
>    위는 인덱스 0개, 아래는 인덱스 4개일 때 20만 건 넣기
> Time: 2542.743 ms (00:02.543)
> ```

**안쪽(들여쓰기가 깊은 쪽)부터 읽어요.** `rows`는 나온 줄 수, `Buffers`는 읽은 8KB 페이지 수예요. 시간은 캐시에 따라 출렁여서 `Buffers`가 더 믿을 만해요.

> [!note]- 조건마다 DB가 한 일
> | 조건 | 무슨 일 | 페이지 |
> |---|---|---|
> | 인덱스 없음 | 50만 줄을 읽고 27줄만 남김 | 3,712 |
> | 지역과 회원 (복합 인덱스) | 바로 가서 5줄만 | **8** |
> | 회원만 | 지역마다 건너뛰며 찾음 | 46 |
> | 지역과 날짜 (가운데가 빔) | B 지역 전체를 훑음 | 1,230 |
> | 전체의 95% | **인덱스가 있는데도 안 씀** | 3,712 |
> | 전체의 5% | 인덱스를 씀 | 3,700 |
> | 함수를 씌움, `lower(user_id)` | 인덱스를 못 씀 | 3,712 |

**전체의 95%를 읽을 때 인덱스를 안 쓰는 것은 고장이 아니에요.** 찾아보기를 보며 이리저리 뛰느니 처음부터 끝까지 읽는 편이 싸요. 조건이 얼마나 걸러 내는지를 **선택도(selectivity)라고** 해요. 많이 걸러 낼수록 인덱스가 값을 해요.

**인덱스를 쓴다고 일이 줄어드는 것은 아니에요.** 5%만 가져오는데도 95%일 때와 거의 같은 양을 읽었어요. B 지역의 줄이 표 전체에 흩어져 있어서 페이지를 거의 다 건드렸거든요.

**열에 함수를 씌우면 인덱스를 못 써요.** 인덱스는 `user_id`로 정렬돼 있지 `lower(user_id)`로 정렬돼 있지 않아요. 저장할 때 소문자로 맞추거나, 그 식으로 인덱스를 만들어요.

**통계가 틀리면 계획이 틀려요.** 옵티마이저는 모든 줄을 세지 않고 표본으로 어림해요. 데이터가 갑자기 늘었는데 통계가 옛것이면 엉뚱한 계획을 골라요. `explain analyze`에서 예상 줄 수와 실제 줄 수가 **수십 배** 다르면 통계부터 의심하고 `analyze`를 실행해요.

<a id="^p07-s06-2"></a>

### 6.2 모두가 같은 순서로 잠그면 교착이 안 생겨요 ^p07-s06-2

![A는 B17을 쥐고 B18을 기다리고, B는 B18을 쥐고 B17을 기다려 고리가 된 모습](assets/cs07_서로_기다리는_고리.svg)

행을 고치면 그 행의 잠금을 얻고, **트랜잭션이 끝날 때까지** 쥐고 있어요. 문장이 끝날 때가 아니에요. 그래서 트랜잭션이 길수록 남이 오래 기다려요.

> [!quote]- 실제 출력 전체: 두 자전거를 반대 순서로 잠글 때
> ```text title="labs/07/deadlock.out"
>
> # 교착. 두 트랜잭션이 서로 다른 순서로 두 자전거를 잠가요
>   A> begin;
>   B> begin;
>   A> update bike set version=version+1 where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   B> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
>       바뀐 행 1개
>   A> update bike set version=version+1 where (tenant_id,bike_id)=('A','B18');
>       … 잠금을 기다리는 중
>   B> update bike set version=version+1 where (tenant_id,bike_id)=('A','B17');
>       … 잠금을 기다리는 중
>   A  (기다리던 문장의 결과)
>       바뀐 행 1개
>   A> commit;
>   B  (기다리던 문장의 결과)
>       ERROR:  deadlock detected
>   B> rollback;
> ```

서로 쥔 것을 기다리는 **교착**([03번 4.6 경쟁 상태·동기화·교착](03-operating-systems.md#^p03-s04-6))은 저절로 풀리지 않아요. PostgreSQL은 1초쯤 기다린 뒤 고리가 있는지 확인하고, **한쪽을 골라 오류로 끝내요.** 문서는 누가 뽑힐지에 기대지 말라고 적어요. 뽑힌 쪽은 트랜잭션 전체를 다시 하면 돼요.

**자전거 여러 대를** 한꺼번에 바꾼다면 번호순으로 정렬한 뒤 바꿔요. 요청에 온 순서대로 바꾸면 `[B17, B18]`과 `[B18, B17]`이 만나는 날 터져요.

**누가 막고 있는지는 이렇게 봐요.** `pg_stat_activity`에서 `wait_event_type = 'Lock'`인 줄을 찾고, `pg_blocking_pids(pid)`로 누가 막고 있는지 봐요. 범인은 대개 `idle in transaction`, 곧 **트랜잭션을 열어 두고 딴 일을 하는** 세션이에요.

<a id="^p07-s06-3"></a>

### 6.3 각자는 맞게 확인했는데 합치면 규칙이 깨져요 ^p07-s06-3

![두 대가 남은 것을 각자 확인한 A와 B가 B17과 B18을 하나씩 가져가 남은 자전거가 0대가 되는 그림](assets/cs07_각자는_맞는데_합치면_틀림.svg)

"지역마다 자전거 한 대는 비상용으로 남겨 둔다"는 규칙이 생겼어요. 두 사람이 **서로 다른 자전거**를 가져가면 이 규칙이 깨져요.

> [!quote]- 실제 출력 전체: Repeatable Read에서는 0대, Serializable에서는 1대
> ```text title="labs/07/skew.out"
>
> # 쓰기 왜곡. 규칙: 지역마다 AVAILABLE 자전거를 한 대는 남겨 둔다. A에 B17, B18 두 대가 있어요
>   A> begin isolation level repeatable read;
>   B> begin isolation level repeatable read;
>   A> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                2
>   B> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                2
>   A> update bike set status='HELD' where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   B> update bike set status='HELD' where (tenant_id,bike_id)=('A','B18');
>       바뀐 행 1개
>   A> commit;
>   B> commit;
>   A> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                0
>
> # 같은 일을 SERIALIZABLE로
>   A> update bike set status='AVAILABLE' where tenant_id='A';
>       바뀐 행 2개
>   A> begin isolation level serializable;
>   B> begin isolation level serializable;
>   A> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                2
>   B> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                2
>   A> update bike set status='HELD' where (tenant_id,bike_id)=('A','B17');
>       바뀐 행 1개
>   B> update bike set status='HELD' where (tenant_id,bike_id)=('A','B18');
>       바뀐 행 1개
>   A> commit;
>   B> commit;
>       ERROR:  could not serialize access due to read/write dependencies among transactions
>   B> rollback;
>       WARNING:  there is no transaction in progress
>   A> select count(*) as available from bike where tenant_id='A' and status='AVAILABLE';
>        available
>       -----------
>                1
> ```

Repeatable Read에서도 둘 다 성공했어요. **같은 행을 고치지 않았으니** 충돌이 보이지 않아요. 이것이 **쓰기 왜곡(write skew)이에요.** 조건부 갱신으로도 못 막아요. 규칙이 한 행이 아니라 여러 행에 걸쳐 있으니까요.

| 방법 | 어떻게 | 대가 |
|---|---|---|
| Serializable | DB가 "차례로 했다면 나올 수 없는 결과"를 찾아 하나를 거절 | 재시도 코드가 꼭 필요하고, 거절이 늘 수 있음 |
| 대표 행을 잠그기 | `region` 표의 A 행을 `for update`로 먼저 잠금 | 그 지역의 승인이 한 줄로 서게 됨 |
| 규칙을 한 행에 모으기 | `region.available_count`를 두고 `where available_count > 1` | 숫자와 실제를 맞출 책임 |

Serializable이라는 이름은 "정말로 하나씩 실행한다"가 아니에요. **하나씩 실행한 어떤 순서와 결과가 같다**는 약속이에요. 같은 일을 Serializable로 하니 B의 커밋이 거절되고 1대가 남았어요. A가 먼저였다면 B는 "한 대뿐이네"를 봤을 테니, B를 거절하는 것이 맞아요.

<a id="^p07-s06-4"></a>

### 6.4 풀의 크기는 DB가 감당할 수에서 거꾸로 정해요 ^p07-s06-4

![작은 풀은 요청이 애플리케이션에서 줄을 서고 DB는 여유가 있으며, 큰 풀은 DB 안에서 서로 자리를 바꾸느라 느려지는 비교](assets/cs07_줄은_DB_밖에.svg)

DB 연결을 새로 맺으려면 TCP, 인증, 그리고 PostgreSQL에서는 **서버 쪽 프로세스 하나**가 필요해요. 요청마다 새로 만들면 쿼리보다 연결이 더 오래 걸려요. **커넥션 풀(connection pool)은** 연결을 미리 만들어 두고 빌려주고 돌려받아요.

| 설정 | 정하는 기준 | 틀리면 |
|---|---|---|
| 최대 개수 | **DB가 감당할 총합**에서 거꾸로 나눔 | 인스턴스를 늘리는 순간 DB의 한도를 넘어요([15번 5.2 Pod 3개에서 8개, 연결 수 계산](15-infrastructure.md#^p15-s05-2)) |
| 빌리기를 기다리는 시간 | 사용자의 인내보다 짧게 | 스레드가 모두 줄을 서서 서버 전체가 멈춰요 |
| 연결의 최대 수명 | 중간 장치가 끊는 시간보다 짧게 | 죽은 연결을 빌려요 |

**풀을 키워도 대개 빨라지지 않아요.** DB의 CPU가 8개인데 쿼리 200개를 동시에 돌리면 서로 자리를 바꾸느라 모두 느려져요.

**쿼리가 1ms여도 풀은 바닥날 수 있어요.** 트랜잭션을 연 채 외부 API를 3초 부르면 연결도 3초 묶여요. 연결이 20개면 초당 7건 만에 바닥나요.

<a id="^p07-s06-5"></a>

### 6.5 Repeatable Read는 DB마다 다르게 움직여요 ^p07-s06-5

![Repeatable Read에서 남이 먼저 고친 줄을 고치면 PostgreSQL은 오류, MySQL은 조용히 적용하고, 조건부 갱신은 둘 다 통하는 표](assets/cs07_DB마다_다른_동작.svg)

이 파트의 실험은 PostgreSQL 18의 결과예요. 다른 DB에 그대로 옮기면 틀리는 곳이 있어요.

| 주제 | PostgreSQL 18 | MySQL 8.4 (InnoDB) |
|---|---|---|
| 기본 격리 수준 | Read Committed | **Repeatable Read** |
| Repeatable Read에서 남이 먼저 고친 행을 고치면 | **오류**, 다시 해야 함 | 오류 없이 **최신 값에** 적용됨 |
| 같은 트랜잭션의 평범한 `select`와 `update` | 같은 사진을 봄 | 서로 다른 시점을 볼 수 있음. 문서도 섞지 말라고 적음 |
| 범위로 잠글 때 | 찾은 행을 잠금 | 행 사이의 **틈**도 잠글 수 있음(gap lock) |
| 옛 버전을 두는 곳 | 표 안. VACUUM이 치움 | undo 로그 |
| 진행 중인 것만 유일하게 | 부분 인덱스 | 부분 인덱스가 없어서 계산 열 같은 다른 방법을 씀 |
| 표의 줄이 놓이는 순서 | 들어온 대로 | 기본 키의 순서(클러스터형 인덱스) |

**Repeatable Read의 차이가 특히 위험해요.** PostgreSQL에서 "Repeatable Read면 갱신 분실을 막아 준다"고 배운 사람이 MySQL에서 읽고-판단하고-쓰기를 하면 **조용히 덮어써요.** 반대로 `update … where status = 'AVAILABLE'`과 바뀐 행 수 확인은 **두 DB 모두에서** 통해요.

<a id="^p07-s07"></a>

## 07 대안과 트레이드오프: 어디에 저장할까 ^p07-s07

| 저장소 | 잘하는 질문 | 못하거나 조심할 것 | 돌멩이 서비스에서 |
|---|---|---|---|
| 관계형 DB | 여러 사실을 함께 바꾸기, 이어서 묻기, 제약 | 한 대의 쓰기 한계 | **승인, 자전거 상태** |
| 키-값 저장소(Redis) | 키 하나를 아주 빨리 | 메모리가 한계, 설정에 따라 꺼지면 최근 것이 사라짐 | 지도 조회의 캐시 |
| 문서 저장소(MongoDB) | 한 덩어리로 읽고 쓰는 데이터, 모양이 자주 바뀜 | 문서 사이의 관계와 제약 | 지역마다 모양이 다른 설정 |
| 열 지향 저장소(ClickHouse) | 수억 건의 몇 개 열을 합계 | 한 줄씩 자주 고치기 | 통계 |
| 검색 엔진(Elasticsearch) | 글자 검색, 여러 조건의 점수 | 원본 저장소로 쓰기 | 대여소 이름 검색 |

"비관계형은 트랜잭션이 없다"는 옛말이에요. 여러 제품이 어느 정도 지원해요. 다만 **범위와 조건이 제품마다 다르니** 문서를 확인해야 해요. "비관계형이 빠르다"도 마찬가지예요. 무엇을 묻느냐에 달렸어요.

**추천.** PostgreSQL 하나로 시작해요. JSON, 위치 찾기(GiST), 간단한 검색까지 할 수 있어서, 저장소를 늘리는 순간 생기는 **"둘을 어떻게 맞추지?"** 문제를 미룰 수 있어요. 저장소를 더하는 이유는 "유행"이 아니라 "재 보니 이 질문을 이 DB가 감당 못 한다"여야 해요. 승인의 원본은 어느 경우에도 관계형 DB에 둬요.

<a id="^p07-s08"></a>

## 08 코드와 실습: 두 사람을 동시에 부르기 ^p07-s08

**준비.** 실습용 DB를 하나 띄워요. 비밀번호는 실습 전용이에요.

```bash
docker run -d --name cs-pg -p 127.0.0.1:5432:5432 -e POSTGRES_PASSWORD=lab -e POSTGRES_DB=lab postgres:18
```

`labs/07` 폴더에서 실행해요. 두 세션을 자동으로 돌리는 `play.py`에는 Python 3이 필요해요. **없어도 돼요.** 대본(`t3.txt` 등)의 `A>`와 `B>` 줄을 터미널 두 개의 `docker exec -it cs-pg psql -U postgres lab`에 번갈아 붙여 넣으면 똑같이 볼 수 있어요. 직접 해 보는 쪽이 훨씬 잘 남아요.

### 실습 1. 네 시험 모두 어긋난 줄이 없어요 (완료 과제)

![정상 승인은 201 R1, 응답 유실은 저장된 201 R1, 다른 요청에 같은 키는 409 KEY_REUSED, 저장 중 고장은 롤백 뒤 AVAILABLE 7인 결과 표](assets/cs07_네_시험의_결과.svg)

**가설.** 응답 유실(T2)은 승인이 늘지 않고, 다른 요청에 같은 키(T4)는 B18을 건드리지 않고, 저장 중 고장(T6)은 흔적이 남지 않을 거예요.

```bash
bash t1_t6.sh
```

판정하는 쿼리 가운데 뒤의 것은 **어긋난 것을 찾는** 쿼리라서 아무것도 안 나와야 정상이에요.

> [!quote]- 코드 전체: 상태를 보고, 어긋난 것을 찾는 쿼리
> ```sql title="labs/07/verify.sql#verify"
> select tenant_id || '/' || bike_id as bike, status, version,
>        (select count(*) from rental_approval a
>          where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null) as active_approvals
>   from bike b order by 1;
>
> -- 어긋난 것이 하나라도 있으면 줄이 나와요. 아무것도 안 나와야 정상이에요
> select 'HELD인데 승인이 없음' as problem, tenant_id, bike_id from bike b
>  where status = 'HELD' and not exists (select 1 from rental_approval a
>        where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null)
> union all
> select 'AVAILABLE인데 승인이 있음', tenant_id, bike_id from bike b
>  where status = 'AVAILABLE' and exists (select 1 from rental_approval a
>        where (a.tenant_id, a.bike_id) = (b.tenant_id, b.bike_id) and a.released_at is null)
> union all
> select '결과가 없는 멱등 기록', tenant_id, idem_key from idempotency_record where approval_id is null;
> ```

> [!quote]- 실제 출력 전체: 네 시험의 응답과 상태
> ```text title="labs/07/t1_t6.out"
> == 정상 승인(T1)  U1이 A/B17을 k1로 요청
>   201 R1 A/B17 HELD
>    bike  |  status   | version | active_approvals
>   -------+-----------+---------+------------------
>    A/B17 | HELD      |       8 |                1
>    A/B18 | AVAILABLE |       7 |                0
>    B/B17 | AVAILABLE |       7 |                0
>    problem | tenant_id | bike_id
>   ---------+-----------+---------
>
> == 응답 유실(T2)  응답이 사라졌다고 치고 같은 요청을 다시 보냄
>   201 R1 A/B17 HELD (저장된 결과)
>    bike  |  status   | version | active_approvals
>   -------+-----------+---------+------------------
>    A/B17 | HELD      |       8 |                1
>    A/B18 | AVAILABLE |       7 |                0
>    B/B17 | AVAILABLE |       7 |                0
>    problem | tenant_id | bike_id
>   ---------+-----------+---------
>
> == 다른 요청에 같은 키(T4)  같은 k1로 B18을 요청
>   409 KEY_REUSED
>    bike  |  status   | version | active_approvals
>   -------+-----------+---------+------------------
>    A/B17 | HELD      |       8 |                1
>    A/B18 | AVAILABLE |       7 |                0
>    B/B17 | AVAILABLE |       7 |                0
>    problem | tenant_id | bike_id
>   ---------+-----------+---------
>
> == 저장 중 고장(T6)  자전거를 바꾼 직후 예외
>   예외 발생! 자전거는 바꿨지만 승인 기록은 아직 없어요. 롤백해요
>    bike  |  status   | version | active_approvals
>   -------+-----------+---------+------------------
>    A/B17 | AVAILABLE |       7 |                0
>    A/B18 | AVAILABLE |       7 |                0
>    B/B17 | AVAILABLE |       7 |                0
>    problem | tenant_id | bike_id
>   ---------+-----------+---------
>   같은 요청을 다시 처리
>   201 R1 A/B17 HELD
>    bike  |  status   | version | active_approvals
>   -------+-----------+---------+------------------
>    A/B17 | HELD      |       8 |                1
>    A/B18 | AVAILABLE |       7 |                0
>    B/B17 | AVAILABLE |       7 |                0
>    problem | tenant_id | bike_id
>   ---------+-----------+---------
> ```

저장 중 고장(T6)은 롤백한 뒤 **같은 요청을 다시 처리하니** 정상 승인됐어요.

**바꿔 보기.** `approve.sql`의 조건부 갱신에서 `and status = 'AVAILABLE'`을 지우고, U1과 U2가 차례로 같은 자전거를 요청하면 어떻게 될까요? 유일 인덱스가 막아서 오류가 나요. 인덱스까지 지우면 승인이 두 건이 돼요.

### 실습 2. 두 세션을 겹쳐 누가 기다리는지 봐요

```bash
bash two_sessions.sh                # 모두
bash two_sessions.sh "t3 t3_wrong"  # 골라서
```

[두 사람 경쟁과 같은 요청 겹침](#^p07-s05-2), [격리 수준](#^p07-s04-2), [두 버전](#^p07-s05-3), [교착](#^p07-s06-2), [쓰기 왜곡](#^p07-s06-3)의 결과가 이 대본들에서 나왔어요. 실행하기 전에 대본을 읽고 **각 줄에서 누가 기다릴지** 먼저 적어 보세요.

### 실습 3. 인덱스 네 개면 쓰기가 15배 느려져요

![20만 건을 넣는 데 인덱스가 없으면 0.17초, 네 개면 2.54초인 막대](assets/cs07_인덱스가_늘린_쓰기.svg)

```bash
docker exec -i cs-pg psql -U postgres -d lab < index.sql
```

**바꿔 보기.** 인덱스의 열 순서를 `(started_at desc, tenant_id, user_id)`로 바꾸면 8쪽이던 조회는 어떻게 될까요? U77의 5건이 나올 때까지 최근 이력을 훑어야 해서, 재 보니 380쪽으로 늘었어요.

### 실습 4. 강제로 죽여도 커밋한 것은 남아요

결과는 [로그와 복구](#^p07-s05-4)에 있어요. `bash crash.sh`는 전용 컨테이너를 만들고 끝나면 지워요. **실습 전용이에요. 실제 DB에 `SIGKILL`을 보내지 마세요.**

**이 실습의 한계.** 프로세스를 죽인 것이지 전원을 끈 것이 아니에요. 운영체제는 살아 있어서 페이지 캐시도 남아 있어요. 전원 장애까지 견디는지는 저장 장치가 `fsync`를 정직하게 지키는지에 달려 있고, 여기서는 확인하지 못했어요.

**정리.** `docker rm -f cs-pg`로 지워요. 뒤의 파트에서도 쓰니 이어서 읽는다면 남겨 두세요.

<a id="^p07-s09"></a>

## 09 실무 적용: 승인 DB를 정하기 ^p07-s09

- **규칙마다 누가 지키는지 적어요.** "자전거마다 하나"는 DB의 유일 인덱스, "이 지역 회원만"은 애플리케이션, "HELD면 승인이 있다"는 트랜잭션과 정기 점검 쿼리예요. 아무도 안 지키는 규칙은 규칙이 아니에요.
- **`verify.sql` 같은 점검 쿼리를 매일 돌려요.** 버그는 언젠가 들어와요. 사용자보다 먼저 아는 것이 목표예요.
- **읽기 복제본의 값으로 승인을 판단하지 않아요.** 복제는 조금 늦어요([16번 4.4 읽기 복제](16-system-design.md#^p16-s04-4)).
- **트랜잭션은 짧게.** 필요한 값은 미리 준비하고, 외부 호출은 밖에서 해요.
- **스키마 변경은 두 번에 나눠요.** 옛 코드와 새 코드가 함께 도는 시간이 있어요. 열을 더하고, 둘 다 쓰게 하고, 옛것을 지워요([10번 5.4 호환성을 지키는 변경](10-software-engineering.md#^p10-s05-4)).

**구조를 바꿔야 하는 신호.** 한 행에 쓰기가 몰려 잠금 대기가 길어지면(예: 전국 합계 한 줄) 그 숫자를 여러 줄로 쪼개거나 나중에 합쳐요. DB를 더 큰 것으로 바꿔도 **한 행의 줄 서기**는 줄지 않아요.

<a id="^p07-s10"></a>

## 10 장애와 해결: 승인이 갑자기 모두 멈췄어요 ^p07-s10

**증상.** 오후 2시 10분부터 대여 승인이 모두 시간 초과예요. 지도 조회는 멀쩡해요. DB의 CPU는 5%예요. 배포는 없었어요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **안 놓는 잠금** | 승인 쿼리들이 `Lock`을 기다리고, 읽기는 멀쩡해요(MVCC) | `pg_stat_activity`, `pg_blocking_pids` |
| **바닥난 연결 풀** | 지도 조회도 같은 풀이면 **함께** 멈춰야 해요 | 풀의 대기 수 |
| **CPU를 먹는 느린 쿼리** | CPU가 높아야 해요 | CPU 5%. **제거** |
| **바뀐 계획.** 전체를 훑음 | 읽기량이 치솟아야 해요 | 디스크 읽기, 실행 계획 |

읽기는 되고 쓰기만 멈춘 것이 결정적 단서예요. 누가 잠금을 쥐고 안 놓는 쪽이 가장 유력해요.

**확인.**

```sql
select pid, state, now() - xact_start as open_for, pg_blocking_pids(pid) as blocked_by, left(query, 60) as query
  from pg_stat_activity
 where datname = current_database() and pid <> pg_backend_pid()
 order by xact_start;
```

![트랜잭션을 9분째 열어 둔 세션이 자전거 줄을 쥐고 있어 승인들은 기다리고, 지도 조회는 옛 버전을 읽어 지나가는 그림](assets/cs07_열어_둔_트랜잭션.svg)

맨 위에 `idle in transaction`이 9분째인 세션이 있었어요. 운영자가 터미널에서 `begin; update bike …`를 하고 확인하다가 자리를 비운 거였어요.

**긴급 완화.** 그 세션을 `select pg_terminate_backend(<pid>);`로 끝내요. 끊으면 롤백되니 **무엇을 하던 세션인지 먼저 확인**하고, 담당자에게 알려요.

**근본 해결.** `idle_in_transaction_session_timeout = '30s'`로 놀고 있는 트랜잭션을 자동으로 끊고, 승인 쿼리에는 `lock_timeout`을 걸어 줄이 무한정 길어지지 않게 해요.

**재검증.** 실습 DB에서 `begin` 후 자전거를 고치고 놔둔 채 승인을 보내 봐요. 2초 안에 `409 IN_PROGRESS`나 재시도 안내가 오는지, 30초 뒤 막던 세션이 끊기고 승인이 되는지 확인해요.

<a id="^p07-s11"></a>

## 11 다른 CS 분야와의 연결 ^p07-s11

- **[04번 자료구조](04-data-structures.md#^p04-s04-2)**: 인덱스는 디스크 페이지에 맞춘 균형 트리예요.
- **[03번 운영체제](03-operating-systems.md#^p03-s05-3)**: 지속성은 `fsync`의 약속 위에 서 있고, 교착의 네 조건은 여기서도 똑같아요.
- **[06번 네트워크](06-networking.md#^p06-s05-4)**: 커밋됐다는 사실과 앱이 안다는 사실은 달라요. 멱등 기록이 그 틈을 메워요.
- **[11번 동시성](11-concurrency.md#^p11-s04-5)**: JVM 안의 잠금과 DB의 잠금은 지키는 범위가 달라요.
- **[13번 분산 시스템](13-distributed-systems.md#^p13-s04-6)**: 트랜잭션은 DB 하나 안에서만 통해요. DB 밖의 일과 함께 묶으려면 다른 방법이 필요해요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **U1만 이 자전거를 쓸 수 있다**이고, DB의 눈으로는 **(0,4) 자리의 새 버전이 보이게 됐고 그 로그가 디스크에 있다**예요.

<a id="^p07-s12"></a>

## 12 흔한 오해 ^p07-s12

**"`@Transactional`을 붙이면 동시성 문제가 해결돼요."**

- 그럴듯한 이유: "하나의 단위로 실행된다"고 배워서요.
- 반례: [조건 없이 바꾼 실험](#^p07-s05-2)에서 두 트랜잭션이 모두 커밋했고 승인이 두 건이 됐어요.
- 정확한 표현: "원자성은 얻지만, 기본 격리 수준에서는 읽은 뒤 바뀌는 것을 막지 못해요. 조건부 갱신이나 잠금이 필요해요."

**"인덱스를 만들면 빨라져요."**

- 그럴듯한 이유: 느린 쿼리가 인덱스로 좋아진 경험이 있어서요.
- 반례: 실습 3에서 전체의 95%를 읽을 때는 인덱스가 있어도 안 썼고, 쓰기는 15배 느려졌어요.
- 정확한 표현: "많이 걸러 내는 조건과 순서가 맞을 때 **읽기가** 빨라지고, 쓰기는 느려져요."

**"`null`은 빈 값이에요."**

- 그럴듯한 이유: 화면에 빈칸으로 보여서요.
- 반례: `null = null`은 참이 아니에요.
- 정확한 표현: "모름을 뜻하는 표시예요. 비교하면 모름이 되고 `where`를 통과하지 못해요."

**"Serializable은 트랜잭션을 하나씩 실행해요."**

- 그럴듯한 이유: 이름이 "직렬"이라서요.
- 반례: 실습에서 두 트랜잭션이 겹쳐 실행됐고, 끝에 하나가 거절됐어요.
- 정확한 표현: "하나씩 실행한 어떤 순서와 **결과가 같게** 해요. 안 되면 거절하니 다시 시도해야 해요."

**"낙관적 잠금은 가벼운 잠금이에요."**

- 그럴듯한 이유: 이름에 잠금이 들어 있어서요.
- 반례: `where version = 7`은 읽을 때 아무것도 잠그지 않아요.
- 정확한 표현: "안 잠그고, 저장할 때 그사이 바뀌었는지 **확인**하는 방법이에요. 부딪히면 다시 해야 해요."

<a id="^p07-s13"></a>

## 13 면접과 꼬리 질문 ^p07-s13

### Q07-01 트랜잭션을 걸었는데 승인이 두 건이에요 (개념형)

인스턴스 두 대에서 "자전거를 조회하고, AVAILABLE이면 HELD로 바꾸고, 승인을 넣는" 코드를 트랜잭션으로 감쌌어요. 그런데 가끔 한 자전거에 승인이 두 건 생겨요. 왜 그런가요? 어떻게 고치겠어요?

> [!success]- 30초 답변
> 트랜잭션의 원자성은 전부 아니면 전무를 보장하지, 읽은 값이 안 바뀐다고 보장하지 않습니다. 기본 격리 수준인 Read Committed에서는 두 트랜잭션이 모두 AVAILABLE을 읽고 차례로 쓸 수 있습니다. 판단을 갱신 문장에 넣어 `where status = 'AVAILABLE'`로 바꾸고 바뀐 행이 1개일 때만 승인을 넣겠습니다. 그리고 진행 중인 승인은 자전거마다 하나라는 유일 인덱스를 더해, 코드가 틀려도 DB가 막게 하겠습니다.

이어서 물을 만한 질문이에요.

- `select … for update`로 먼저 잠그면요?
- 유일 인덱스만 있으면 조건부 갱신은 필요 없나요?
- `synchronized`를 붙이면요?

심화 설명과 채점 기준은 [문제집의 Q07-01](../INTERVIEW.md#^q07-01)에 있어요.

### Q07-02 두 세션의 문장을 따라가기 (추적형)

자전거 B17은 `AVAILABLE`, 버전 7이에요. PostgreSQL의 기본 설정에서 아래 순서로 실행했어요. B가 조회한 값, A가 롤백한 뒤 B의 갱신이 바꾼 행 수, 마지막에 남는 값은 무엇이고 왜 그런가요?

```text
A: begin; update bike set status='HELD', version=version+1 where bike='B17' and status='AVAILABLE';
B: begin;
B: select status, version from bike where bike='B17';
B: update bike set status='HELD', version=version+1 where bike='B17' and status='AVAILABLE';
A: rollback;
B: commit;
```

> [!success]- 30초 답변
> B의 조회는 기다리지 않고 AVAILABLE, 7을 봅니다. A가 커밋하지 않았고 PostgreSQL은 옛 버전을 남겨 두기 때문입니다. B의 갱신은 A가 쥔 행 잠금을 기다립니다. A가 롤백하면 행은 원래대로 AVAILABLE이므로 B의 갱신은 1행이 됩니다. B가 커밋한 뒤의 값은 HELD, 8입니다. 만약 A가 롤백이 아니라 커밋했다면 B는 조건을 최신 값으로 다시 확인해 0행을 받습니다.

이어서 물을 만한 질문이에요.

- B가 Repeatable Read였고 A가 커밋했다면요?
- B를 얼마나 기다리게 할 건가요?

심화 설명과 채점 기준은 [문제집의 Q07-02](../INTERVIEW.md#^q07-02)에 있어요.

### Q07-03 인덱스를 만들었는데 여전히 느려요 (장애·설계형)

대여 이력이 5천만 건이에요. "우리 지역 회원의 최근 이력 20건" 화면이 3초 걸려요. 동료가 `started_at`에 인덱스를 만들었는데 달라지지 않았어요. 어떻게 확인하고 고치겠어요?

> [!success]- 30초 답변
> 먼저 `explain (analyze, buffers)`로 실제 계획과 읽은 페이지 수를 보겠습니다. 조건은 지역과 회원이고 정렬이 시각이므로, 시각만의 인덱스로는 최근 이력을 훑으며 그 회원을 찾아야 해서 오래 걸릴 수 있습니다. `(tenant_id, user_id, started_at desc)` 복합 인덱스를 만들면 그 회원의 구간에서 앞의 20건만 읽고 멈춥니다. 만든 뒤 페이지 수로 효과를 확인하고, 안 쓰는 인덱스는 쓰기를 느리게 하니 지우겠습니다.

이어서 물을 만한 질문이에요.

- 인덱스가 있는데 안 쓰면요?
- 1,000번째 페이지로 넘기면 다시 느려져요.
- 이력이 10억 건이 되면요?

심화 설명과 채점 기준은 [문제집의 Q07-03](../INTERVIEW.md#^q07-03)에 있어요.

<a id="^p07-s14"></a>

## 14 복습 문제와 해설 ^p07-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 개념 설명.** 두 사람 경쟁(T3)과 같은 요청 겹침(T7)은 둘 다 "승인 1건"으로 끝나야 해요. 왜 서로 다른 문제이고, 조건부 갱신과 멱등 기록이 각각 무엇을 막나요?

> [!success]- 풀이
> 두 사람 경쟁은 **서로 다른 두 부탁**이 한 자원을 두고 다툰 것이고, 한 명은 져야 해요. 같은 요청 겹침은 **같은 부탁이 두 번** 온 것이고, 둘 다 같은 성공을 받아야 해요. 조건부 갱신은 자전거가 두 번 넘어가는 것을 막지만, 겹쳐 온 같은 요청의 두 번째에게 "이미 나갔어요"라고 잘못 답해요. 멱등 기록은 같은 부탁임을 알아보고 처음 결과를 돌려주지만, 키가 다른 U2는 못 막아요. 둘 다 필요해요.

**2. 결과 예측.** Read Committed에서 세션 A가 `update … where status='AVAILABLE'`로 1행을 바꾼 뒤 `rollback`했어요. 그동안 기다리던 세션 B의 같은 문장은 몇 행일까요?

> [!success]- 풀이
> **1행이에요.** A가 롤백하면 행은 `AVAILABLE`인 채로 남고, 잠금을 얻은 B가 조건을 확인해 바꿔요.

**3. SQL.** 지역별로 "대여한 적이 한 번도 없는 자전거"를 찾는 쿼리를 쓰세요. `not in`을 쓰면 안 되는 이유도 말하세요.

> [!success]- 풀이
> ```sql
> select b.tenant_id, b.bike_id
>   from bike b
>  where not exists (select 1 from rental_approval a
>                     where a.tenant_id = b.tenant_id and a.bike_id = b.bike_id);
> ```
>
> `not in`은 목록에 `null`이 하나만 섞여도 결과가 0건이 돼요. 그리고 `bike_id`만 비교하면 **A/B17의 대여 때문에 B/B17도 빠져요.** 지역을 꼭 함께 비교해요.

**4. 설계.** 회원마다 동시에 두 대까지만 빌릴 수 있다는 규칙이 생겼어요. 동료는 `select count(*)`로 확인한 뒤 승인하자고 해요. 문제를 두 세션의 순서로 보이고, 지키는 방법을 두 가지 제안하고 비교하세요.

> [!success]- 풀이
> U1이 한 대를 빌린 상태에서 두 요청을 동시에 보내요. A: `count` = 1, B: `count` = 1, A: 승인, B: 승인. **세 대**가 돼요. 서로 다른 자전거라 자전거 행의 조건부 갱신으로는 안 막혀요. 쓰기 왜곡과 같은 모양이에요.
>
> - **회원 행에 숫자를 두기**: `update member set active = active + 1 where user_id = 'U1' and active < 2`. 바뀐 행이 0이면 거절해요. 조건부 갱신 그대로라 단순하고 빨라요. 반납할 때 숫자를 줄이는 것을 빠뜨리면 어긋나니 점검 쿼리가 필요해요.
> - **회원 행을 먼저 잠그고 세기**: `select … from member where user_id = 'U1' for update` 뒤에 센다. 숫자를 따로 관리하지 않아 어긋날 일이 없어요. 같은 회원의 요청만 줄을 서니 부담도 작아요.
>
> 두 방법 모두 **모든 경로가 회원 행을 거쳐야** 성립해요. 다른 서비스가 바로 승인을 넣으면 뚫려요. 회원, 자전거 순서로 잠그는 규칙도 정해야 교착을 피해요.

<a id="^p07-s15"></a>

## 15 핵심 요약과 근거 ^p07-s15

**내 말로 설명할 수 있어야 할 문장**

- 여러 인스턴스가 함께 지켜야 할 규칙은 모두가 거치는 DB에서 판단해요.
- 판단과 변경을 한 문장에 넣고 바뀐 행 수를 확인해요.
- 원자성은 "전부 아니면 전무"이고, 동시에 실행될 때의 안전은 격리성의 일이에요.
- 트랜잭션에 넣을 것은 "됐다고 말하려면 함께 참이어야 하는 것"이에요.
- 조건부 갱신은 다른 두 부탁을, 멱등 기록은 같은 두 부탁을 다뤄요.
- 커밋은 로그가 저장 장치까지 내려갔다는 뜻이에요.
- 인덱스는 읽기를 빠르게, 쓰기를 느리게 해요. 실행 계획의 페이지 수로 확인해요.
- DB마다 격리 수준의 기본값과 동작이 달라요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [PostgreSQL 18, 트랜잭션 격리](https://www.postgresql.org/docs/18/transaction-iso.html) | 격리 수준의 표, 잠금 뒤 조건을 다시 확인하는 동작, `on conflict do nothing`, 재시도의 필요 |
| [PostgreSQL 18, 명시적 잠금](https://www.postgresql.org/docs/18/explicit-locking.html) | 행 잠금은 읽기를 막지 않음, 교착의 감지와 예방 |
| [PostgreSQL 18, WAL 소개](https://www.postgresql.org/docs/18/wal-intro.html) | 로그를 먼저 쓰는 규칙과 커밋이 로그만 내리는 이유 |
| [PostgreSQL 18, 여러 열 인덱스](https://www.postgresql.org/docs/18/indexes-multicolumn.html) | 앞 열의 효과와 skip scan의 조건 |
| [PostgreSQL 18, 제약](https://www.postgresql.org/docs/18/ddl-constraints.html) | 키와 제약의 뜻, 유일 제약에서의 `null` |
| [MySQL 8.4, InnoDB 격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) | 기본 격리 수준, 틈 잠금, 읽기와 잠금 문장이 다른 시점을 보는 것 |

**직접 확인한 것.** 이 파트의 SQL과 출력은 모두 PostgreSQL 18 컨테이너에서 실행했어요. **확인하지 않은 것.** MySQL은 문서로만 확인했고 실행하지 않았어요. 전원 장애와 저장 장치 고장, 복제는 실험하지 않았어요. 시간 값(0.17초와 2.54초)은 이 가상 머신의 한 번 측정이라 배율만 참고하세요.

**다음 파트로 이어지는 질문.** 이제 SQL을 보내는 쪽으로 돌아갈게요. `bike.hold()`라고 쓴 Java 한 줄은 누가 읽고, 무엇으로 바꾸고, 다 쓴 객체는 누가 치울까요? [08번 프로그래밍 언어론](08-programming-languages.md#^p08-s01)으로 이어져요.

**이동** [← 06 네트워크](06-networking.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [08 프로그래밍 언어론 →](08-programming-languages.md)
