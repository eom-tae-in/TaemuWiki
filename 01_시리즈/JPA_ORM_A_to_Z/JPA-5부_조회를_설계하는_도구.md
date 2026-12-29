---
tags: [spring, database]
---
# 5부. 조회를 설계하는 도구 ^part-5

이전: [[JPA-4부_관계의_주인과_변경_전파|4부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-6부_로딩과_N+1과_페이지네이션|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 지금까지는 키로 하나를 찾아 바꿨어요. 실무의 대부분은 "조건에 맞는 것들을 보여 주세요"예요. 객체로 묻는 언어인 JPQL, 메서드 이름으로 묻는 Spring Data JPA, 필요한 값만 꺼내는 프로젝션, 조건을 조립하는 도구를 차례로 써 보고 **언제 무엇을 고를지** 정해요.
>
> 먼저 알아야 할 것: SQL의 `join`과 `group by`, [[JPA-4부_관계의_주인과_변경_전파#^jpa-13|13장]]의 복합 외래키

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] | JPQL에는 왜 테이블명 대신 엔티티명이 나올까? | JPQL을 읽고 나갈 조인을 예측해요 |
| [[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]] | Spring Data JPA가 메서드 이름에서 만드는 쿼리는? | 이름, `@Query`, 직접 구현 중 하나를 골라요 |
| [[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]] | 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? | 바꿀 때와 보여 줄 때의 조회를 나눠요 |
| [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] | 선택 검색 조건이 다섯 개로 늘어나면? | 조건을 안전하게 조립하고 지역 필터를 지켜요 |

---

## 16장. JPQL에는 왜 테이블명 대신 엔티티명이 나올까? ^jpa-16

### 먼저 답부터

**JPQL은 표가 아니라 엔티티 클래스에 묻는 언어예요. Hibernate가 매핑을 보고 우리 DB에 맞는 SQL로 옮겨요.**

![[jpa-16-1_매핑이_통역해요.svg]]

- `Rental`은 **클래스 이름**, `r.riderId`는 **필드 이름**이에요.
- 점으로 연관을 건너가면 안쪽 조인이 되어 **짝이 없는 행이 사라져요**.
- `NULL`은 **`is null`로** 찾고, 더할 것이 없는 `sum`은 `null`이에요.

### 어떤 일이 있었나요

> `select r from Rental r`라고 썼더니 돼요. 표 이름은 `rental`인데 대문자 `Rental`이에요. **DB가 대소문자를 구분하지 않아서** 되는 걸까요?

이 장을 마치면 JPQL의 경로를 보고 어떤 조인이 생길지, 행이 사라지지 않을지 예측할 수 있어요.

먼저 알면 좋은 것: 연관을 매핑하면 조인 조건이 정해져요([[JPA-4부_관계의_주인과_변경_전파#^jpa-13|13장]])

### 눈으로 따라가기: 점 하나를 더 찍었더니 자전거가 사라졌어요

#### 실행 직전: 세 문장은 각각 몇 행일까요?

자전거 두 대가 있어요. 한 대는 정문 거치대에, 다른 한 대는 거치대 없이 길에 있어요(`rack`이 `null`).

**코드: 키까지만, 이름까지, 조인을 직접**

```java src=Ch16PathTest#paths
// 키까지만
String onlyKey = "select c.id, c.rack.id from Cycle c order by c.id";
// 이름까지
String implicit = "select c.id, c.rack.name from Cycle c order by c.id";
// 조인을 직접 써요
String explicit = "select c.id, k.name from Cycle c left join c.rack k "
        + "order by c.id";
```

#### 실행 직후: 이름을 고른 문장에서 한 대가 빠졌어요

![[jpa-16-2_점_하나를_더_찍으면.svg]]

- `c.rack.id`는 외래키 열만 보면 되니 **조인이 없어요.**
- `c.rack.name`은 거치대 표를 봐야 해서 조인이 생겨요. 그런데 안쪽 조인(`join`)이라 짝이 없는 자전거가 빠져요.

점으로 건너가서 생기는 조인을 **암묵적 조인**이라고 해요. 행이 사라지는 것도, SQL이 무거워지는 것도 문장에 드러나지 않아요. **두 엔티티가 나오면 조인을 직접 쓰는 것을** 습관으로 삼으세요.

> [!quote]- 실행 기록 원본: 세 문장이 만든 SQL
> ```text out=16-path
> 키까지만 결과 2행
>  1  select c1_0.id,c1_0.rack_id from Cycle c1_0 order by c1_0.id
>       → 읽은 행 2
>  2  [commit]
> 
> 이름까지 결과 1행
>  1  select c1_0.id,r1_0.name
>       from Cycle c1_0
>       join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by c1_0.id
>       → 읽은 행 1
>  2  [commit]
> 
> 조인을 직접 씀 결과 2행
>  1  select c1_0.id,r1_0.name
>       from Cycle c1_0
>       left join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by c1_0.id
>       → 읽은 행 2
>  2  [commit]
> ```

### JPQL은 엔티티의 이름으로 물어요

| | JPQL | HQL | SQL |
|---|---|---|---|
| 누가 정했나 | Jakarta Persistence 표준 | Hibernate. JPQL을 포함하고 기능을 더해요 | SQL 표준과 각 DB |
| 무엇에 묻나 | 엔티티와 필드 | 엔티티와 필드 | 표와 열 |
| 결과 | 엔티티나 값 | 같음 | 행과 열 |
| DB를 바꾸면 | 대개 그대로 | 대개 그대로 | 고칠 곳이 생길 수 있어요 |

**코드: 엔티티와 필드 이름으로 쓴 조회**

```java src=Ch16JpqlTest#translate
List<String> riders = em.createQuery("""
        select r.riderId from Rental r
        where r.id.tenantId = :tenantId and r.feeKrw >= :fee
        order by r.id.rentalId""", String.class)
        .setParameter("tenantId", "A").setParameter("fee", 1000)
        .getResultList();
```

표 이름(`rental`)이나 열 이름(`rider_id`)으로 쓰면 **SQL이 나가기도 전에** 실패해요. DB에 `rental`이라는 표가 있는지와 상관없이, `rental`이라는 엔티티가 없기 때문이에요. 표준에 따르면 엔티티 이름은 대소문자를 구분해요.

`:tenantId`처럼 콜론을 붙인 자리는 **파라미터**예요. 값이 문장에 붙지 않고 따로 전달되니, 사용자가 `' or '1'='1` 같은 글자를 넣어도 그냥 글자로 비교돼요. JPQL이라도 문자열을 `+`로 이어 붙이면 이 보호가 사라져요.

> [!quote]- 실행 기록 원본: 만들어진 SQL과 잘못된 이름의 오류
> ```text out=16-translate
> 결과: [U1, U2]
>  1  select r1_0.rider_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.fee_krw>=?
>       order by r1_0.rental_id
>       바인딩 A | 1000  → 읽은 행 2
> 
> 표 이름으로 쓰면: UnknownEntityException: Could not resolve root entity 'rental'
> 열 이름으로 쓰면: PathElementException: Could not resolve attribute 'rider_id' of 'pebble.rental.Rental'
> ```

### `NULL`은 등호로 찾을 수 없어요

![[jpa-16-3_비어_있는_요금을_세면.svg]]

SQL에서 `NULL`은 "모르는 값"이라 무엇과 비교해도 참이 아니에요. `r.feeKrw = :fee`에 `null`을 넘기면 **0건**이고, `is null`로 물으면 1건이에요. 선택 조건에 `null`을 그대로 넘기는 코드가 이렇게 조용히 0건이 돼요.

`count(r)`은 행을 세고 `count(r.feeKrw)`는 값이 있는 것만 세요. `sum`과 `avg`는 더할 값이 없으면 0이 아니라 `null`이에요. 표준이 정한 동작이고, 받는 쪽이 `long`이면 여기서 터져요.

> [!quote]- 실행 기록 원본: `NULL`로 찾기와 집계
> ```java src=Ch16JpqlTest#null
> Long equalsNull = em.createQuery("select count(r) from Rental r "
>         + "where r.feeKrw = :fee", Long.class)
>         .setParameter("fee", null).getSingleResult();
> Long isNull = em.createQuery("select count(r) from Rental r "
>         + "where r.feeKrw is null", Long.class).getSingleResult();
> Object[] totals = em.createQuery("""
>         select count(r), count(r.feeKrw), sum(r.feeKrw), avg(r.feeKrw)
>         from Rental r where r.id.tenantId = 'A' and r.stationId = :station""",
>                 Object[].class)
>         .setParameter("station", "S3").getSingleResult();
> ```
>
> **결과**
>
> ```text out=16-null
> fee = null로 찾기: 0건, fee is null로 찾기: 1건
> 요금이 전부 NULL인 S3: count(r)=1, count(fee)=0, sum=null, avg=null
> 값의 타입: count=Long
> ```

### 묶기 전에 거르는 것과 묶은 뒤에 거르는 것은 달라요

![[jpa-16-4_거르는_때가_달라요.svg]]

**코드: 반납이 2건 이상인 대여소**

```java src=Ch16JpqlTest#group
List<Object[]> busy = em.createQuery("""
        select r.stationId, count(r), sum(r.feeKrw)
        from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
        group by r.stationId
        having count(r) >= 2
        order by r.stationId""", Object[].class).getResultList();
```

### 없는 것은 `not exists`로 찾아요

**코드: 성공한 결제가 한 번도 없는 반납**

```java src=Ch16JpqlTest#not-exists
List<String> neverPaid = em.createQuery("""
        select r.id.rentalId from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
          and not exists (select 1 from PaymentAttempt p
                          where p.rental = r and p.payState = :paid)
        order by r.id.rentalId""",
                String.class).setParameter("paid", PayState.CAPTURED)
                .getResultList();
```

| 물어본 것 | 결과 |
|---|---|
| 성공한 결제가 없는 반납 | R01, **R05**, R07 |
| 결제 시도 자체가 없는 대여 (`r.attempts is empty`) | R01, R05, R06, R07 |

R05는 0원 반납이라 결제가 없는 것이 정상이에요. "결제가 없다"와 "돈을 덜 냈다"는 다른 질문이에요. **쿼리가 맞아도 질문이 틀리면 답이 틀려요.**

**정확히 말하면** `is empty`는 목록이 비었는지 묻는 표준 문법이에요. SQL에서는 `not exists`로 바뀌고, 조건에 지역까지 들어갔어요.

> [!quote]- 실행 기록 원본: 묶은 결과와 없는 것을 찾은 결과
> ```text out=16-group
> 반납 2건 이상: [S1, 4, 3600]
> 반납 2건 이상: [S2, 2, 500]
> 성공한 결제가 없는 반납: [R01, R05, R07]
> 결제 시도 자체가 없는 대여(is empty): [R01, R05, R06, R07]
>  1  select r1_0.rental_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and not exists(select 1
>       from payment_attempt a1_0
>       where r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id)
>       order by r1_0.rental_id
>       → 읽은 행 4
> ```

### 하나를 달라고 했는데 여럿이면 언제나 예외예요

| 메서드 | 0건 | 1건 | 2건 이상 |
|---|---|---|---|
| `getResultList` | 빈 목록 | 목록 | 목록 |
| `getSingleResult` | `NoResultException` | 값 | `NonUniqueResultException` |
| `getSingleResultOrNull` (3.2) | **`null`** | 값 | `NonUniqueResultException` |

`getSingleResultOrNull`은 Jakarta Persistence 3.2에서 새로 생겼어요. 없는 것이 정상인 조회라면 예외를 잡는 코드보다 깔끔해요. "하나여야 하는데 둘"은 데이터가 잘못됐다는 신호라서, 조용히 첫 번째를 고르지 않아요.

> [!quote]- 실행 기록 원본: 0건, 1건, 4건일 때
> ```text out=16-single
> U9의 대여 0건
>   getSingleResult      : NoResultException: No result found for query [select r from Rental r where r.id.tenantId = 'A' and r.riderId = :rider]
>   getSingleResultOrNull: null
> U2의 대여 1건
>   getSingleResult      : A/R03
>   getSingleResultOrNull: A/R03
> U1의 대여 4건
>   getSingleResult      : NonUniqueResultException: Query did not return a unique result: 4 results were returned
>   getSingleResultOrNull: NonUniqueResultException: Query did not return a unique result: 4 results were returned
> ```

### Hibernate는 표준보다 많은 문법을 받아 줘요

표준만 허용하는 엄격 모드(`hibernate.jpa.compliance.query`)로 비교했어요.

| 문법 | 엄격 모드 | 표준인가 |
|---|---|---|
| `union`, `id()`, 엔티티끼리의 `on` 조인 | 통과 | 3.2에서 표준이 됐거나 표준 문법에 있어요 |
| `limit` | **거절** | 없어요. 표준에서는 `setMaxResults`를 써요 |
| 집계에 붙인 `filter (where …)` | **통과** | 없어요. Hibernate 문법이에요 |

엄격 모드가 모든 비표준 문법을 잡아 주지는 않아요. 표준인지 확인하려면 명세를 봐야 해요. 비표준을 쓰는 것이 나쁜 것은 아니지만, **알고 쓰는 것과** 모르고 쓰는 것은 달라요.

> [!quote]- 실행 기록 원본: 다섯 문법을 두 모드로 해석한 결과
> ```java src=Ch16PathTest#dialects
> Map<String, String> queries = new java.util.LinkedHashMap<>();
> queries.put("limit", "select c.id from Cycle c order by c.id limit 1");
> queries.put("filter", "select count(c) filter (where c.id > 1) from Cycle c");
> queries.put("엔티티끼리 on 조인",
>         "select c.id from Cycle c join Rack k on k.id = c.id");
> queries.put("union", "select c.id from Cycle c union select k.id from Rack k");
> queries.put("id(c)", "select id(c) from Cycle c");
> ```
>
> **결과**
>
> ```text out=16-standard
> limit: 기본 모드 통과, 엄격 모드 거절(StrictJpaComplianceViolation: Strict JPA query language compliance was violated: use of LIMIT/OFFSET clause)
> filter: 기본 모드 통과, 엄격 모드 통과
> 엔티티끼리 on 조인: 기본 모드 통과, 엄격 모드 통과
> union: 기본 모드 통과, 엄격 모드 통과
> id(c): 기본 모드 통과, 엄격 모드 통과
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `"… where r.riderId = '" + rider + "'"`로 문자열을 이어 붙여요 | 남의 대여까지 읽힐 수 있어요 | 파라미터(`:rider`)로 넘겨요 |
| `p.rental.station.nameKo`처럼 점을 길게 이어요 | 조인 두 번이고, 어디서 행이 빠지는지 보이지 않아요 | 조인을 직접 써요 |
| `not in (서브쿼리)`로 없는 것을 찾아요 | 서브쿼리 결과에 `null`이 하나라도 있으면 전체가 0건이 돼요 | `not exists`를 써요 |

### 더 나은 선택

| 하려는 일 | 권하는 방법 |
|---|---|
| 엔티티와 연관을 조건으로 찾기 | JPQL, 조인은 직접 쓰기 |
| DB만의 기능(윈도 함수, 힌트, 재귀) | 먼저 HQL이 지원하는지 보고, 아니면 네이티브 SQL |
| 복잡한 집계 보고서 | SQL을 먼저 완성하고, JPQL로 옮길지 판단해요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 거치대 이름까지 고른 문장에서 `select`에는 `c.id`만 남기고 `order by c.id`를 `order by c.rack.name`으로 바꾸면 몇 행이 나올까요? [[JPA_연습문제#^ex-16|연습문제 16]] · [[JPA_연습문제_해설#^sol-16|해설 16]]

**면접 질문**: "JPQL과 SQL은 무엇이 다른가요?"
- 꼬리 질문: 암묵적 조인을 피하라는 이유는 무엇인가요?
- 꼬리 질문: 결과가 없을 때 `sum`은 무엇을 돌려주나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-16|면접 질문 16]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. JPQL은 엔티티와 필드의 이름으로 묻고, Hibernate가 SQL로 옮겨요.
2. 점으로 연관을 건너가면 안쪽 조인이 되어 짝이 없는 행이 사라져요.
3. `NULL`은 `is null`로 찾고, 더할 것이 없는 `sum`은 `null`이에요.

**다음 장으로 넘어갈 기준**: JPQL 한 문장을 보고 조인 수와, 빠질 수 있는 행을 말할 수 있으면 돼요.

### 출처

- 엔티티 이름과 경로 표현식: [Jakarta Persistence 3.2 명세 4.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#naming), [4.4.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4792), 조인은 [4.4.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#joins)
- 집계의 타입과 NULL: [같은 명세 4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538)
- 3.2에 추가된 문법: [같은 명세 부록 A.1](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history)
- 직접 실행: `Ch16JpqlTest` 4개, `Ch16PathTest` 2개 테스트. 엄격 모드의 판정은 Hibernate 7.4.15에서 관찰한 결과예요

---

## 17장. Spring Data JPA가 메서드 이름에서 만드는 쿼리는? ^jpa-17

### 먼저 답부터

**Spring Data JPA가 시작할 때 메서드 이름을 단어로 쪼개서 쿼리를 만들어 둬요.**

![[jpa-17-1_이름이_조건이_돼요.svg]]

- 저장소 인터페이스의 자리에는 Spring이 만든 **프록시**가 있어요.
- 이름의 오타는 시작할 때, **네이티브 SQL의 오타는 부를 때** 드러나요.
- 이름이 읽기 어려워지면 `@Query`로, 가공이 필요하면 직접 구현으로 옮겨요.

### 어떤 일이 있었나요

> 인터페이스에 `findByRiderId`라고 **이름만 적었는데 조회가 돼요**. 구현한 사람이 아무도 없는데요. 이름을 `findByRiderrId`로 잘못 적으면 언제 알게 될까요?

이 장을 마치면 메서드 이름에서 나갈 SQL을 예측하고, 이름, `@Query`, 직접 구현 중 하나를 이유를 들어 고를 수 있어요.

먼저 알면 좋은 것: JPQL이 SQL로 옮겨지는 과정([[JPA-5부_조회를_설계하는_도구#^jpa-16|16장]])

### 눈으로 따라가기: 이름이 곧 SQL이에요

#### 실행 직전: `SELECT`는 몇 번, 조인은 어느 줄에 있을까요?

**코드: 이름만 적은 저장소 메서드**

```java src=RentalRepository#derived
List<Rental> findByIdTenantIdAndStationIdAndRideState(String tenantId,
        String stationId, RideState rideState);

long countByIdTenantIdAndStationId(String tenantId, String stationId);

boolean existsByIdTenantIdAndRiderIdAndRideState(String tenantId, String riderId,
        RideState rideState);

List<Rental> findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc(String tenantId);

// 연관을 건너가요
List<Rental> findByIdTenantIdAndStationNameKo(String tenantId, String stationName);
```

#### 실행 직후: 메서드 하나가 `SELECT` 하나가 됐어요

| 이름의 뜻 | 나간 `SELECT` | 눈여겨볼 곳 |
|---|---|---|
| A 지역 S1의 반납한 대여 | 1번, 4행 | 조건 세 개가 이름의 순서대로 |
| A 지역 S1의 대여 수 | 1번 | `count(*)` |
| U4가 타는 중인 대여가 있나 | 1번 | **`limit 1`**. 전체를 세지 않고 하나만 찾아봐요 |
| A 지역의 최근 대여 2건 | 1번, 2행 | `order by`와 `limit 2` |
| 대여소 이름이 "도서관"인 대여 | 1번, 2행 | **`join station`**. 조건에 지역도 들어가요 |

> [!quote]- 실행 기록 원본: 다섯 메서드를 부른 코드와 SQL
> ```java src=Ch17DerivedTest#calls
> List<Rental> closed = rentals.findByIdTenantIdAndStationIdAndRideState("A",
>         "S1", RideState.CLOSED);
> long count = rentals.countByIdTenantIdAndStationId("A", "S1");
> boolean riding = rentals.existsByIdTenantIdAndRiderIdAndRideState("A", "U4",
>         RideState.OPEN);
> List<Rental> latest = rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
> List<Rental> byName = rentals.findByIdTenantIdAndStationNameKo("A", "도서관");
> ```
>
> **결과**
>
> ```text out=17-derived
> 저장소 객체의 실제 클래스: $ProxyN
> 프록시 뒤의 구현 클래스:   SimpleJpaRepository
> 
> find 4건, count 4, exists true, 최근 2건 [R07, R05], 도서관 2건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.ride_state=?
>       바인딩 A | S1 | CLOSED  → 읽은 행 4
>  2  select count(*) from rental r1_0 where r1_0.tenant_id=? and r1_0.station_id=?
>       바인딩 A | S1  → 읽은 행 1
>  3  select r1_0.rental_id,r1_0.tenant_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.rider_id=? and r1_0.ride_state=?
>       limit ?
>       바인딩 A | U4 | OPEN | 1  → 읽은 행 1
>  4  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2  → 읽은 행 2
>  5  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and s1_0.name_ko=?
>       바인딩 A | 도서관  → 읽은 행 2
> ```

### 점이 없는 이름은 오른쪽부터 끊어 봐요

![[jpa-17-2_어디서_끊을까.svg]]

그래서 필드가 겹치면 원하지 않은 쪽을 고를 수 있어요. 돌멩이 서비스의 `Rental`에는 `stationId`(문자열 필드)와 `station`(연관)이 둘 다 있어요. `findByStationId`는 언제나 **문자열 필드**를 골라요. 연관의 `id`를 뜻했다면 `findByStation_Id`처럼 **밑줄로 자리를 정해** 줘요.

| 앞부분 | 하는 일 |
|---|---|
| `find…By`, `get…By`, `read…By` | 조회. `find`와 `By` 사이의 말은 대부분 무시돼요 |
| `count…By` | 건수 |
| `exists…By` | 있는지 |
| `delete…By`, `remove…By` | 삭제. **읽어서 하나씩** 지워요 |
| `findTop2By`, `findFirstBy` | 앞에서 몇 건 |

### 인터페이스 뒤에는 프록시가 있어요

![[jpa-17-3_저장소_뒤에_있는_것.svg]]

Spring이 실행 중에 만든 대리 객체(**프록시**)가 인터페이스 자리에 있어요. 어느 길이든 끝은 `EntityManager`예요. Spring Data JPA는 JPA를 대신하지 않아요. **JPA를 부르는 코드를 대신 써 줄 뿐이에요.**

### 네이티브 SQL의 오타는 부를 때까지 몰라요

![[jpa-17-4_오타가_드러나는_때.svg]]

메서드 이름은 엔티티의 필드와 대조하고, JPQL은 시작하면서 만들어 봐요. `@Query(nativeQuery = true)`로 쓴 네이티브 SQL은 DB에 물어보기 전에는 맞는지 몰라요. 그래서 **그 메서드를 부르는 테스트가 반드시** 있어야 해요. 시작에 성공했다고 안심할 수 없어요.

> [!quote]- 실행 기록 원본: 세 곳에 낸 오타의 오류
> ```text out=17-typos
> 메서드 이름의 오타: 저장소를 만들 때 실패 (No property 'citty' found for type 'Stop'; Did you mean 'city')
> JPQL의 오타       : 저장소를 만들 때 실패 (Could not resolve attribute 'citty' of 'Stop')
> 네이티브 SQL의 오타: 메서드를 부를 때 실패 (Unknown column 'citty' in 'where clause')
> ```

### 조건이 길어지면 `@Query`, 결과를 가공하면 직접 구현이에요

**코드: 뜻이 있는 이름에 문장으로 쓴 쿼리**

```java src=RentalRepository#query
@Query("""
        select r from Rental r
        where r.id.tenantId = :tenantId
          and r.rideState = CLOSED
          and r.startedUtc >= :from and r.startedUtc < :until
        """)
List<Rental> findClosedIn(@Param("tenantId") String tenantId,
        @Param("from") Instant from,
                          @Param("until") Instant until, Sort sort);
```

`:from`은 `@Param("from")`과 연결돼요.

결과를 `Map`으로 바꾸거나, 여러 쿼리를 합치거나, JDBC를 섞고 싶을 때는 **조각 인터페이스**를 만들고 `Impl`을 붙인 클래스에 구현해요. 부르는 쪽은 차이를 몰라요. 결과로 나온 S1의 2,000원과 S2의 500원은 이 교재가 끝까지 맞춰 갈 정답의 일부예요.

**정확히 말하면** `CLOSED`처럼 enum 상수의 이름만 써도 Hibernate는 비교하는 필드의 타입을 보고 알아들어요. 표준 문법은 `pebble.rental.RideState.CLOSED`처럼 전체 이름이에요.

> [!note]- 더 깊이: 조각 인터페이스로 직접 구현하기
> ```java src=RentalBilling#fragment
> /** 메서드 이름이나 @Query로는 만들기 어려운 조회를 담는 조각이에요. */
> public interface RentalBilling {
> 
>     /** 기간 안에 시작해 반납까지 끝난 대여의 청구액을 출발 대여소별로 더해요. */
>     Map<StationId, Long> billedByStation(String tenantId, Instant from, Instant until);
> }
> ```
>
> **구현 클래스**
>
> ```java src=RentalBillingImpl#fragment-impl
> /** 이름 끝의 Impl을 보고 Spring Data가 찾아서 저장소에 끼워 넣어요. */
> class RentalBillingImpl implements RentalBilling {
> 
>     private final EntityManager em;
> 
>     RentalBillingImpl(EntityManager em) { this.em = em; }
> 
>     @Override
>     public Map<StationId, Long> billedByStation(String tenantId, Instant from,
>             Instant until) {
>         Map<StationId, Long> billed = new LinkedHashMap<>();
>         em.createQuery("""
>                         select r.stationId as stationId, sum(r.feeKrw) as billed
>                         from Rental r
>                         where r.id.tenantId = :tenantId and r.rideState = CLOSED
>                           and r.startedUtc >= :from and r.startedUtc < :until
>                         group by r.stationId order by r.stationId""", Tuple.class)
>                 .setParameter("tenantId", tenantId).setParameter("from", from)
>                 .setParameter("until", until)
>                 .getResultList()
>                 .forEach(t ->
>                         billed.put(new StationId(tenantId,
>                                 t.get("stationId", String.class)),
>                                 t.get("billed", Long.class)));
>         return billed;
>     }
> }
> ```
>
> **부르는 쪽**
>
> ```java src=Ch17DerivedTest#use
> List<Rental> closed = rentals.findClosedIn("A", FROM, UNTIL,
>         Sort.by("startedUtc", "id.rentalId"));
> var billed = rentals.billedByStation("A", FROM, UNTIL);
> ```
>
> **결과**
>
> ```text out=17-fragment
> 5월 18일(한국)에 시작해 반납한 대여: [R02, R03, R04, R05]
> 대여소별 청구액: {A/S1=2000, A/S2=500}
> ```

> [!note]- 더 깊이: 엔티티에 붙여 두는 명명 쿼리
> 저장소 메서드 이름이 `엔티티이름.메서드이름`과 같으면 그 쿼리를 써요.
>
> ```java src=Ch17RepositoryTest#named
> @Entity(name = "Stop")
> @NamedQuery(name = "Stop.inCity",
>         query = "select s from Stop s where s.city = ?1 order by s.id")
> static class Stop {
> ```
>
> 쿼리가 엔티티 클래스에 쌓여서 요즘은 `@Query`를 더 많이 써요. 알아 둘 이유는 하나예요. **메서드 이름과 명명 쿼리의 이름이 우연히 같으면, 이름을 쪼개지 않고 명명 쿼리를 실행해요.**

### `deleteBy`는 한 문장이 아니라 읽고 하나씩 지워요

![[jpa-17-5_읽고_하나씩_지워요.svg]]

생명주기 콜백과 cascade를 지키기 위해서예요. 만 건을 지울 때는 벌크 삭제가 맞아요([[JPA-7부_쓰기_경계와_동시성#^jpa-27|27장]]).

반환 타입과 정렬에도 정해진 동작이 있어요.

| 상황 | 결과 |
|---|---|
| 0건, 반환 타입이 엔티티 | **`null`** |
| 0건, 반환 타입이 `Optional` | 빈 `Optional` |
| 하나를 받는 메서드인데 2건 | 예외. Spring의 저장소 빈에서는 `IncorrectResultSizeDataAccessException` |
| `Sort.by("name")` | 속성 이름을 확인해 줘요 |
| `Sort.by("length(name)")` | **거절** |
| `JpaSort.unsafe("length(name)")` | 허용. 사용자가 보낸 문자열을 여기에 넣으면 안 돼요 |

> [!quote]- 실행 기록 원본: 반환 타입, 정렬, 삭제
> ```java src=Ch17RepositoryTest#repository
> interface Stops extends JpaRepository<Stop, Long> {
>     List<Stop> inCity(String city);   // 이름이 같은 명명 쿼리를 써요
> 
>     Stop findByName(String name);  // 0건이면 null
>     Optional<Stop> findOneByName(String name);   // 0건이면 빈 Optional
> 
>     long deleteByCity(String city);   // 읽어서 한 건씩 지워요
> 
>     @Query("select s from Stop s where s.city = ?1")
>     List<Stop> sortedIn(String city, Sort sort);
> }
> ```
>
> **정렬을 부른 코드**
>
> ```java src=Ch17RepositoryTest#sort
> stops.sortedIn("가람", Sort.by("name"));   // 속성 이름은 확인해 줘요
> try { stops.sortedIn("가람", Sort.by("length(name)")); }
> catch (RuntimeException e) {
> }
> // 위험을 알고 허용
> List<Stop> byLength = stops.sortedIn("가람",
>         JpaSort.unsafe("length(name)"));
> ```
>
> **결과**
>
> ```text out=17-behaviours
> 명명 쿼리 inCity: [정문, 도서관]
> 0건: findByName = null, findOneByName = Optional.empty
> 2건: NonUniqueResultException
> 정렬에 함수를 넣으면: InvalidDataAccessApiUsageException
> JpaSort.unsafe로 허용: [정문, 도서관]
> 
> deleteByCity가 지운 수: 2
>  1  select s1_0.id,s1_0.city,s1_0.name from Stop s1_0 where s1_0.city=?
>       바인딩 가람  → 읽은 행 2
>  2  delete from Stop where id=?
>       바인딩 1  → 바뀐 행 1
>  3  delete from Stop where id=?
>       바인딩 2  → 바뀐 행 1
>  4  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `findBy…AndRideStateAnd…GreaterThanEqual…`처럼 이름이 문장이 돼요 | 무슨 조회인지 읽을 수 없고, 필드 이름을 바꾸면 부르는 코드까지 바뀌어요 | `findClosedIn(tenant, from, until, sort)`처럼 뜻이 있는 이름에 `@Query`를 써요 |
| `findByRiderId("U1")`로 지역을 빠뜨려요 | 컴파일도 되고 테스트도 통과해요. 두 지역에 모두 U1이 있을 때만 문제가 보여요 | 지역을 빠뜨릴 수 없는 구조를 만들어요([[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]]) |
| `findById`, `existsById`, `deleteById`가 내 `id` 필드를 볼 거라고 믿어요 | 필드 이름과 상관없이 언제나 **식별자**를 뜻해요 | 식별자가 아닌 필드에 `id`라는 이름을 쓰지 않아요 |

### 더 나은 선택

| 조회 | 선택 | 바꿀 때 |
|---|---|---|
| 조건 한두 개, 고정 | 메서드 이름 | 이름이 한눈에 안 읽히면 |
| 조건 고정, 조인이나 집계 | `@Query` | DB 전용 문법이 필요하면 |
| 결과를 가공, 여러 쿼리 | 직접 구현 조각 | 조각이 커지면 별도 클래스로 |
| 조건이 있다가 없다가 | 조건을 조립하는 도구([[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]]) | |

저장소를 꼭 써야 하는 것도 아니에요. 화면 하나를 위한 복잡한 조회는 `EntityManager`나 `JdbcClient`를 쓰는 평범한 클래스로 두는 편이 찾기 쉬워요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: `findByStationId`와 `findByStation_Id`를 추가하고, 각각 받아야 하는 파라미터 타입과 나가는 SQL을 비교해 보세요. [[JPA_연습문제#^ex-17|연습문제 17]] · [[JPA_연습문제_해설#^sol-17|해설 17]]

**면접 질문**: "인터페이스만 만들었는데 저장소가 동작하는 원리를 설명해 주세요."
- 꼬리 질문: 메서드 이름 쿼리, `@Query`, 직접 구현을 어떤 기준으로 나누시나요?
- 꼬리 질문: `deleteByXxx`가 느린 이유는 무엇인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-17|면접 질문 17]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 저장소는 프록시이고, 메서드 이름은 시작할 때 쿼리로 바뀌어요.
2. 네이티브 SQL의 오타는 부를 때까지 드러나지 않아요.
3. 이름이 읽기 어려워지면 `@Query`로, 가공이 필요하면 직접 구현으로 옮겨요.

**다음 장으로 넘어갈 기준**: 저장소 메서드 다섯 개를 보고 SQL의 조건과 조인을 적을 수 있으면 돼요.

### 출처

- 이름을 쪼개는 규칙과 예약된 이름: [Spring Data JPA 4.1 참고 문서 Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html), [Defining Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html)
- 사용자 정의 조각: [Custom Repository Implementations](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/custom-implementations.html)
- 직접 실행: `Ch17DerivedTest` 2개, `Ch17RepositoryTest` 2개 테스트

---

## 18장. 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? ^jpa-18

### 먼저 답부터

**바꿀 것이면 엔티티로, 보여 주기만 할 것이면 필요한 값만 읽어요.**

![[jpa-18-1_지켜볼_것인가.svg]]

- 엔티티를 읽는 비용은 **변경을 지켜보는 비용**이에요. 바꾸지 않으면 값만 치러요.
- 생성자가 안 맞으면 쿼리를 만들 때, **`NULL`이 안 맞으면 실행할 때** 실패해요.
- 중첩 프로젝션과 열린 프로젝션은 **열을 줄여 주지 않아요**.

### 어떤 일이 있었나요

> 대여 목록 화면에는 대여 번호, 대여소 이름, 요금만 나와요. 그런데 **SQL은 열 개의 열을 읽고**, 메모리에는 고칠 일도 없는 엔티티가 가득해요. 세 개만 읽을 수는 없을까요?

이 장을 마치면 같은 값을 여섯 가지 방법으로 읽고, 매핑이 실패하는 지점과 합계의 타입을 예측할 수 있어요.

먼저 알면 좋은 것: 스냅샷과 변경 감지([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 엔티티만 열 개를 읽고 열 개를 관리해요

필요한 값만 골라 읽는 것을 **프로젝션(projection)이라고** 불러요. 표에서 원하는 열만 비춰 본다는 뜻이에요.

#### 실행 직전: 열과 엔티티는 몇 개일까요?

A 지역의 대여는 일곱 건, 출발 대여소는 세 곳이에요. 같은 목록을 여섯 가지 방법으로 읽어요.

**코드: 필요한 세 값만 담는 record**

```java src=Ch18ProjectionTest#dto-one
// 요금이 없으면 null
public record FeeRow(String rentalId, String stationName, Integer feeKrw) {}
```

**JPQL에서 record를 바로 만들기(생성자 표현식)**

```java src=Ch18ProjectionTest#ways-new
measure(log, "생성자 표현식", em -> em.createQuery("""
        select new pebble.part5.Ch18ProjectionTest$FeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
        from Rental r join r.station s where r.id.tenantId = 'A'
        order by r.id.rentalId""", FeeRow.class).getResultList());
```

#### 실행 직후: 나머지 다섯은 열 셋에 엔티티 0개예요

![[jpa-18-2_읽은_열과_남은_엔티티.svg]]

| 방법 | 좋은 점 | 불편한 점 | 실패를 언제 아나 |
|---|---|---|---|
| 엔티티 | 바꾸면 저장돼요. 연관을 탐색해요 | 열과 메모리를 가장 많이 써요 | |
| `Object[]` | 가장 단순해요 | 순서와 타입을 외워야 해요 | 쓸 때 (`ClassCastException`) |
| `Tuple` | 이름으로 꺼내요 | 이름이 문자열이에요 | 쓸 때 |
| 생성자 표현식 | 타입이 있는 객체가 돼요 | 클래스 전체 이름을 써야 해요 | **쿼리를 만들 때** |
| record로 받기 (Spring Data) | 짧고 타입이 있어요 | Spring Data의 기능이에요 | 시작할 때 또는 실행할 때 |
| 네이티브 SQL | DB 기능을 모두 써요 | 열과 필드를 직접 맞춰요 | 실행할 때 |

Spring Data는 저장소 메서드의 반환 타입이 record인 것을 보고 **생성자 표현식과 같은 문장으로** 바꿔 줘요. 표준만 쓰면 생성자 표현식, Spring Data를 쓰고 있다면 record 반환이 편해요.

**record를 돌려주는 저장소 메서드**

```java src=Ch18ProjectionTest#record-row
@Query("select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
        + "where r.id.tenantId = ?1 order by r.id.rentalId")
List<FeeRow> rows(String tenantId);
```

> [!quote]- 실행 기록 원본: 여섯 방법의 코드와 결과
> ```java src=Ch18ProjectionTest#ways
> measure(log, "엔티티", em -> em.createQuery(
>         "select r from Rental r join fetch r.station where r.id.tenantId = 'A' "
>                 + "order by r.id.rentalId", Rental.class).getResultList());
> measure(log, "Object[]", em -> em.createQuery(
>         "select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
>                 + "where r.id.tenantId = 'A' order by r.id.rentalId",
>                 Object[].class).getResultList());
> measure(log, "Tuple", em -> em.createQuery(
>         "select r.id.rentalId as id, s.nameKo as name, r.feeKrw as fee "
>                 + "from Rental r join r.station s where r.id.tenantId = 'A' "
>                         + "order by r.id.rentalId", Tuple.class).getResultList());
> measure(log, "생성자 표현식", em -> em.createQuery("""
>         select new pebble.part5.Ch18ProjectionTest$FeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
>         from Rental r join r.station s where r.id.tenantId = 'A'
>         order by r.id.rentalId""", FeeRow.class).getResultList());
> measure(log, "record로 받기(Spring Data)", em -> repo(em).rows("A"));
> measure(log, "네이티브 SQL", em -> em.createNativeQuery("""
>         select r.rental_id, s.name_ko, r.fee_krw from rental r
>         join station s on s.tenant_id = r.tenant_id
>         and s.station_id = r.station_id
>         where r.tenant_id = 'A' order by r.rental_id""",
>                 Object[].class).getResultList());
> ```
>
> **결과**
>
> ```text out=18-ways
> 엔티티: 행 7, 열 10, 관리되는 엔티티 10, 첫 행 Rental(A/R01)
> Object[]: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 [R01, 가람역, 900]
> Tuple: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 Tuple[R01, 가람역, 900]
> 생성자 표현식: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 FeeRow[rentalId=R01, stationName=가람역, feeKrw=900]
> record로 받기(Spring Data): 행 7, 열 3, 관리되는 엔티티 0, 첫 행 FeeRow[rentalId=R01, stationName=가람역, feeKrw=900]
> 네이티브 SQL: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 [R01, 가람역, 900]
> ```

### `NULL`이 안 맞는 DTO는 실행하다가 실패해요

![[jpa-18-3_실패하는_때.svg]]

생성자가 안 맞는 쿼리를 저장소의 `@Query`에 썼다면 시작할 때 알게 돼요. `NULL`은 달라요. 테스트 데이터에 타는 중인 대여가 없으면 **배포하고 나서** 알게 돼요. `NULL`이 될 수 있는 열은 `Integer`로 받아요([[JPA-3부_정확한_엔티티와_키_설계#^jpa-11|11장]]).

> [!quote]- 실행 기록 원본: 안 맞는 DTO의 오류
> ```java src=Ch18ProjectionTest#dto
> // 요금이 없으면 null
> public record FeeRow(String rentalId, String stationName, Integer feeKrw) {}
> // null을 담지 못해요
> public record StrictFeeRow(String rentalId, String stationName, int feeKrw) {}
> ```
>
> **결과**
>
> ```text out=18-failures
> 인자 순서가 다른 생성자: 쿼리를 만들 때 실패 (SemanticException: Missing constructor for type 'FeeRow' [select new FeeRow(r.feeKrw, r.id.rentalId, s.nameKo))
> NULL 요금을 int로      : 실행하다 실패 (NullPointerException: Cannot invoke "java.lang.Number.intValue()" because the return value of "sun.invoke.util.ValueConversions.primitiveConversion(sun.invoke.util.Wrapper, Object, boolean)" is null)
> ```

### 인터페이스에 연관을 중첩하면 상대를 통째로 읽어요

Spring Data는 getter만 있는 인터페이스로도 받을 수 있어요. 대여소 이름 하나를 더하려고 `StationName`을 중첩했더니, 대여소의 모든 열을 읽고 `Station` **엔티티까지 관리**하게 됐어요.

![[jpa-18-4_이름만_프로젝션.svg]]

**코드: 연관을 중첩한 인터페이스**

```java src=Ch18ProjectionTest#nested
public interface FeeWithStation {                  // 중첩 프로젝션
    Integer getFeeKrw();
    StationName getStation();
    interface StationName { String getNameKo(); }
```

값 하나가 필요하면 조인해서 record로 받는 편이 나아요.

**정확히 말하면** `@Value("#{…}")`로 여러 값을 섞는 **열린 프로젝션**도 있어요. 어떤 열이 필요한지 Spring Data가 알 수 없어서 엔티티 전체를 읽어요. 이름은 프로젝션이지만 줄어드는 것이 없어요(문서 확인, 실험하지 않았어요).

> [!quote]- 실행 기록 원본: 닫힌 프로젝션과 중첩 프로젝션의 SQL
> ```java src=Ch18ProjectionTest#interfaces
> public interface FeeView {   // 닫힌 프로젝션: 필요한 열이 정해져 있어요
>     String getRiderId();
>     Integer getFeeKrw();
> }
> 
> public interface FeeWithStation {                  // 중첩 프로젝션
>     Integer getFeeKrw();
>     StationName getStation();
>     interface StationName { String getNameKo(); }
> }
> 
> interface Rentals extends Repository<Rental, RentalId> {
>     List<FeeView> findByIdTenantIdAndStationId(String tenantId, String stationId);
> 
>     List<FeeWithStation> findByIdTenantIdAndRiderId(String tenantId, String riderId);
> 
>     @Query("select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
>             + "where r.id.tenantId = ?1 order by r.id.rentalId")
>     List<FeeRow> rows(String tenantId);
> }
> ```
>
> **결과**
>
> ```text out=18-interface
> 닫힌 프로젝션: U1 / 500
>  1  select r1_0.rider_id,r1_0.fee_krw
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.station_id=?
>       바인딩 A | S2  → 읽은 행 2
> 
> 중첩 프로젝션: 가람역 / 1000
>  1  select r1_0.fee_krw,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.rider_id=?
>       바인딩 A | U2  → 읽은 행 1
> 관리되는 엔티티 1개
> ```

### 더할 것이 없는 합계는 0이 아니라 `null`이에요

대여소마다 청구액을 구해요. 반납이 없는 대여소도 남겨요.

![[jpa-18-5_더할_것이_없으면.svg]]

`coalesce`는 앞에서부터 처음으로 `NULL`이 아닌 값을 골라요. 합은 2,000 + 500 = 2,500원이에요.

**코드: 반납이 없는 대여소도 남기는 청구액**

```java src=Ch18ProjectionTest#billed
List<Tuple> billed = em.createQuery("""
        select s.id.stationId as station, sum(r.feeKrw) as billed, coalesce(sum(r.feeKrw), 0) as safe
        from Station s
        left join Rental r on r.station = s and r.rideState = CLOSED
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A'
        group by s.id.stationId order by s.id.stationId""", Tuple.class)
        .setParameter("from", Ch17DerivedTest.FROM)
        .setParameter("until", Ch17DerivedTest.UNTIL).getResultList();
```

조건을 `where`가 아니라 **`on`에** 두었어요. `where r.rideState = CLOSED`로 옮기면 대여가 없는 S4가 결과에서 사라져요.

합계의 타입도 달라요.

| 어디서 더했나 | 자바에서 받은 타입 |
|---|---|
| JPQL의 `sum`, 필드는 `Integer` | `Long`. 표준이 정수의 합은 `Long`이라고 정해요 |
| 네이티브 SQL의 `sum`, MySQL | **`BigDecimal`** |
| 네이티브 SQL의 `sum`, PostgreSQL | **`Long`** |

네이티브 결과를 `(Long) row[0]`으로 바로 바꾸는 코드는 DB를 바꾸면 깨져요. `((Number) row[0]).longValue()`로 받아요.

> [!quote]- 실행 기록 원본: 대여소별 합계와 타입
> **MySQL**
>
> ```text out=18-sum
> S1: 청구액 2000, coalesce 2000
> S2: 청구액 500, coalesce 500
> S3: 청구액 null, coalesce 0
> S4: 청구액 null, coalesce 0
> JPQL sum의 타입:    Long
> 네이티브 sum의 타입: BigDecimal
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/18-sum
> S1: 청구액 2000, coalesce 2000
> S2: 청구액 500, coalesce 500
> S3: 청구액 null, coalesce 0
> S4: 청구액 null, coalesce 0
> JPQL sum의 타입:    Long
> 네이티브 sum의 타입: Long
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| DTO를 고치고 저장되기를 기대해요 | 프로젝션으로 받은 객체는 관리되지 않아서 `UPDATE`가 없어요 | 바꿀 것은 엔티티로 읽어요 |
| `select new Row(r)`로 엔티티를 DTO 생성자에 넘겨요 | 엔티티를 모두 읽고 그 위에 DTO까지 만들어요 | 필요한 필드만 넘겨요 |
| 모든 조회를 DTO로 바꿔요 | 읽은 다음 업무 규칙에 따라 바꿔야 하면 다시 `find`해서 조회가 두 번이에요 | 바꾸는 흐름은 엔티티로 읽어요 |
| DTO로 바꾸면 무조건 빨라진다고 믿어요 | 열이 열 개에서 세 개로 줄어도 행이 7개면 차이를 느낄 수 없어요 | 큰 글(`text`)이 있는 표나 행이 많은 목록부터 재 보고 바꿔요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]]) |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 상태를 바꾼다 | 엔티티 |
| 목록, 검색, 보고서 | record DTO (생성자 표현식 또는 Spring Data의 record 반환) |
| 한 엔티티의 필드 두세 개 | 닫힌 인터페이스 프로젝션도 괜찮아요 |
| DB 전용 기능이 필요한 집계 | 네이티브 SQL이나 JDBC + record |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 청구액 쿼리에서 `r.rideState = CLOSED`를 `on`에서 `where`로 옮기면 어느 대여소가 사라질까요? S3과 S4는 각각 왜 그럴까요? [[JPA_연습문제#^ex-18|연습문제 18]] · [[JPA_연습문제_해설#^sol-18|해설 18]]

**면접 질문**: "조회할 때 엔티티와 DTO를 어떤 기준으로 나누시나요?"
- 꼬리 질문: 인터페이스 프로젝션을 쓰면 항상 필요한 열만 읽나요?
- 꼬리 질문: 네이티브 쿼리의 합계를 `Long`으로 바로 바꾸면 왜 위험한가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-18|면접 질문 18]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 바꿀 것은 엔티티로, 보여 줄 것은 DTO로 읽어요.
2. 생성자가 안 맞으면 만들 때, `NULL`이 안 맞으면 실행할 때 실패해요.
3. 중첩 프로젝션과 열린 프로젝션은 열을 줄여 주지 않아요.

**다음 장으로 넘어갈 기준**: 화면 하나를 골라 필요한 열을 적고, 그만큼만 읽는 쿼리와 record를 만들 수 있으면 돼요.

### 출처

- 생성자 표현식과 집계 타입: [Jakarta Persistence 3.2 명세 4.9.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5500), [4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538)
- 닫힌 프로젝션, 열린 프로젝션, 클래스 기반 프로젝션: [Spring Data JPA 4.1 참고 문서 Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html)
- 직접 실행: `Ch18ProjectionTest` 4개 테스트. 네이티브 합계의 타입은 MySQL Connector/J 26.10.0과 PostgreSQL 드라이버 42.7.14에서 관찰한 결과예요

---

## 19장. 선택 검색 조건이 다섯 개로 늘어나면? ^jpa-19

### 먼저 답부터

**조건 하나를 조각 하나로 만들고, 값이 있는 것만 이어 붙여요. 지역은 빠뜨릴 수 없는 자리에 따로 둬요.**

![[jpa-19-1_필수와_선택.svg]]

- Criteria, Specification, Querydsl은 모두 **조각을 이어 붙이는 도구**예요.
- 조합이 쉬우면 **빠뜨리기도 쉬워요**. 지역을 강제하는 메서드로 감싸요.
- 정렬과 개수는 **허용 목록과 상한으로** 받아요.

### 어떤 일이 있었나요

> 대여소, 이용자, 상태, 날짜, 미납만 보기. 조건 다섯 개가 있을 수도 없을 수도 있어요. **조합은 서른두 가지예요**. 메서드를 서른두 개 만들 수는 없는데, 문자열을 이어 붙이자니 불안해요.

이 장을 마치면 세 도구로 같은 검색을 만들고, 지역 필터와 정렬을 안전하게 지킬 수 있어요.

먼저 알면 좋은 것: record로 필요한 값만 읽기([[JPA-5부_조회를_설계하는_도구#^jpa-18|18장]])

### 눈으로 따라가기: 조건이 없어도 지역은 남아요

#### 실행 직전: `where`에는 무엇이 들어갈까요?

조건을 하나도 주지 않은 검색과 다섯 개를 모두 준 검색을 실행해요.

**코드: 지역을 필수 인자로 꺼낸 검색**

```java src=RentalSearch#interface
public interface RentalSearch {

    /** 지역은 필수예요. 조건 객체에 숨기지 않고 매번 넘기게 했어요. */
    List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
            int limit);
}
```

지역이 `RentalFilter` 안에 있으면 다른 조건처럼 `null`일 수 있어요. 메서드의 첫 인자로 만들면 빠뜨렸을 때 **컴파일이 안 돼요.**

#### 실행 직후: 넘긴 조건만 들어갔어요

![[jpa-19-2_넘긴_조건만_들어가요.svg]]

SQL의 정렬 뒤에는 대여 번호도 붙어 있어요. 시작 시각이 같은 대여(R03과 R04)의 순서가 부를 때마다 달라지지 않게 해 줘요. 이유는 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23|23장]]에서 자세히 봐요.

> [!note]- 더 깊이: 선택 조건 다섯과 허용하는 정렬
> 기간은 시작과 끝이 늘 함께 다니니 `Period`로 묶었어요.
>
> ```java src=RentalFilter#filter
> /** 선택 조건 다섯 가지예요. 지역은 선택이 아니라서 여기에 넣지 않았어요. */
> public record RentalFilter(String stationId, String riderId, RideState rideState,
>                            Period startedIn, boolean unpaidOnly) {
> 
>     public record Period(Instant from, Instant until) {
>         public Period {
>             if (!from.isBefore(until))
>                 throw new IllegalArgumentException("시작은 끝보다 앞이어야 해요");
>         }
>     }
> 
>     public static RentalFilter none() {
>         return new RentalFilter(null, null, null, null, false);
>     }
> }
> ```
>
> **정렬은 문자열 대신 enum이에요**
>
> ```java src=RentalSort#sort
> /** 허용하는 정렬만 적은 목록이에요. 요청 문자열을 정렬식으로 바로 쓰지 않아요. */
> public enum RentalSort { NEWEST, HIGHEST_FEE }
> ```

> [!quote]- 실행 기록 원본: 조건이 없을 때와 다 있을 때의 SQL
> ```text out=19-criteria
> 조건 없음: [R07, R05, R06, R04, R03, R02, R01]
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=?
>       order by 4 desc,1 desc
>       limit ?
>       바인딩 A | 20  → 읽은 행 7
>  2  [commit]
> 
> 다섯 조건 모두: [R04]
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.rider_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.fee_krw>coalesce((select sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state=?),?)
>       order by 6 desc,1 desc
>       limit ?
>       바인딩 A | S2 | U1 | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | CAPTURED | 0 | 20  → 읽은 행 1
>  2  [commit]
> ```

### 표준 Criteria는 라이브러리 없이 되지만 읽기 어려워요

JPQL 문장을 문자열 대신 메서드 호출로 만들어요.

**코드: 값이 있는 조건만 `where`에 더하기**

```java src=CriteriaRentalSearch#criteria-where
List<Predicate> where = new ArrayList<>();
// 항상
where.add(cb.equal(r.get(Rental_.id).get(RentalId_.tenantId),
        Objects.requireNonNull(tenantId)));
if (filter.stationId() != null)
    where.add(cb.equal(r.get(Rental_.stationId), filter.stationId()));
if (filter.riderId() != null)
    where.add(cb.equal(r.get(Rental_.riderId), filter.riderId()));
```

`Rental_.riderId`는 빌드할 때 자동으로 만들어진 **정적 메타모델**이에요. 문자열 `"riderId"`로도 쓸 수 있지만, 그러면 필드 이름을 바꿨을 때 실행하기 전까지 몰라요. 메타모델을 쓰면 **컴파일이 실패해요.** `hibernate-processor`를 `annotationProcessor`에 추가하면 생겨요.

> [!note]- 더 깊이: Criteria 구현 전체와 "미납만 보기"
> ```java src=CriteriaRentalSearch#criteria
> @Override
> @Transactional(readOnly = true)
> public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
>         int limit) {
>     CriteriaBuilder cb = em.getCriteriaBuilder();
>     CriteriaQuery<RentalRow> query = cb.createQuery(RentalRow.class);
>     Root<Rental> r = query.from(Rental.class);
>     var station = r.join(Rental_.station);
> 
>     List<Predicate> where = new ArrayList<>();
>     // 항상
>     where.add(cb.equal(r.get(Rental_.id).get(RentalId_.tenantId),
>             Objects.requireNonNull(tenantId)));
>     if (filter.stationId() != null)
>         where.add(cb.equal(r.get(Rental_.stationId), filter.stationId()));
>     if (filter.riderId() != null)
>         where.add(cb.equal(r.get(Rental_.riderId), filter.riderId()));
>     if (filter.rideState() != null)
>         where.add(cb.equal(r.get(Rental_.rideState), filter.rideState()));
>     if (filter.startedIn() != null) {
>         where.add(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc),
>                 filter.startedIn().from()));
>         where.add(cb.lessThan(r.get(Rental_.startedUtc), filter.startedIn().until()));
>     }
>     if (filter.unpaidOnly())
>         where.add(cb.gt(r.get(Rental_.feeKrw), captured(cb, query, r)));
> 
>     query.select(cb.construct(RentalRow.class,
>             r.get(Rental_.id).get(RentalId_.rentalId),
>                     station.get(Station_.nameKo), r.get(Rental_.riderId),
>                     r.get(Rental_.startedUtc),
>                     r.get(Rental_.rideState), r.get(Rental_.feeKrw)))
>             .where(where.toArray(Predicate[]::new))
>             .orderBy(orders(cb, r, sort));
>     return em.createQuery(query).setMaxResults(limit).getResultList();
> }
> ```
>
> **요금이 성공한 결제의 합보다 큰 대여를 찾는 서브쿼리**
>
> ```java src=CriteriaRentalSearch#criteria-subquery
> /** 이 대여의 성공 결제 합계. 결제가 없으면 0이에요. */
> private static jakarta.persistence.criteria.Expression<Long> captured(CriteriaBuilder cb, CriteriaQuery<?> query, Root<Rental> r) {
>     Subquery<Long> sum = query.subquery(Long.class);
>     Root<PaymentAttempt> p = sum.from(PaymentAttempt.class);
>     sum.select(cb.sumAsLong(p.get(PaymentAttempt_.amountKrw)))
>             .where(cb.equal(p.get(PaymentAttempt_.rental), r),
>                     cb.equal(p.get(PaymentAttempt_.payState), PayState.CAPTURED));
>     return cb.coalesce(sum, 0L);
> }
> ```

### Specification은 조각을 조합하기 쉬운 만큼 빠뜨리기도 쉬워요

Criteria의 조건을 이름 있는 조각으로 떼어 내고 `and`와 `or`로 이어 붙이는 Spring Data JPA의 기능이에요.

![[jpa-19-3_빠뜨린_지역.svg]]

그래서 `findAll(spec)`을 여기저기서 부르게 두지 않고, `inTenant`를 **반드시 붙이는 메서드 하나로** 감싸요.

**코드: 지역 조각과 이용자 조각**

```java src=RentalSpecs#specs-two
public static Specification<Rental> inTenant(String tenantId) {
    Objects.requireNonNull(tenantId, "지역은 필수예요");
    return (r, query, cb) ->
            cb.equal(r.get(Rental_.id).get(RentalId_.tenantId), tenantId);
}

public static Specification<Rental> riddenBy(String riderId) {
    return (r, query, cb) -> cb.equal(r.get(Rental_.riderId), riderId);
```

**정확히 말하면** 예전에는 `Specification.where(null)`로 시작하는 코드가 많았어요. Spring Data JPA 4.0부터 `null`을 넘기면 **예외가 나요.** "조건 없음"은 `Specification.unrestricted()`로 표현하고, 여러 개를 한 번에 이을 때는 `Specification.allOf(…)`를 써요.

> [!note]- 더 깊이: 조각 전체와 이어 붙이는 코드
> ```java src=RentalSpecs#specs
> /** 조건 하나를 이름 있는 조각 하나로 만들어 두고 이어 붙여요. */
> public final class RentalSpecs {
> 
>     private RentalSpecs() {}
> 
>     public static Specification<Rental> inTenant(String tenantId) {
>         Objects.requireNonNull(tenantId, "지역은 필수예요");
>         return (r, query, cb) ->
>                 cb.equal(r.get(Rental_.id).get(RentalId_.tenantId), tenantId);
>     }
> 
>     public static Specification<Rental> riddenBy(String riderId) {
>         return (r, query, cb) -> cb.equal(r.get(Rental_.riderId), riderId);
>     }
> 
>     public static Specification<Rental> inState(RideState state) {
>         return (r, query, cb) -> cb.equal(r.get(Rental_.rideState), state);
>     }
> 
>     public static Specification<Rental> startedIn(RentalFilter.Period period) {
>         return (r, query, cb) ->
>                 cb.and(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc), period.from()),
>                 cb.lessThan(r.get(Rental_.startedUtc), period.until()));
>     }
> }
> ```
>
> **이어 붙여 조회하기**
>
> ```java src=Ch19SearchTest#spec-use
> Specification<Rental> finishedByU1 = riddenBy("U1")
>         .and(inState(RideState.CLOSED));
> List<Rental> forgotten = rentals.findAll(finishedByU1);   // 지역을 빠뜨렸어요
> List<Rental> safe = rentals.findAll(inTenant("A").and(finishedByU1),
>         Sort.by("id.rentalId"));
> List<RentalFeeView> projected = rentals.findBy(inTenant("A").and(finishedByU1),
>         q -> q.as(RentalFeeView.class).sortBy(Sort.by("id.rentalId")).limit(2)
>         .all());
> ```

> [!quote]- 실행 기록 원본: 지역을 빠뜨린 조회와 붙인 조회
> ```text out=19-spec
> 지역을 빠뜨리면: [A/R01, A/R02, A/R04, A/R07, B/R02]
> 지역을 붙이면:   [A/R01, A/R02, A/R04, A/R07]
> 일부 필드만:     [U1=900, U1=1000]
> findOne에 4건:   IncorrectResultSizeDataAccessException
> ```

### Querydsl은 가장 읽기 좋지만 별도의 라이브러리예요

엔티티에서 만든 `QRental` 같은 클래스로 SQL에 가까운 모양의 코드를 써요.

**코드: `null`은 무시돼서 `if`가 없어요**

```java src=QuerydslRentalSearch#search-where
.where(rental.id.tenantId.eq(Objects.requireNonNull(tenantId)),   // 항상
        // null은 무시돼요
        filter.stationId() == null ? null
                : rental.stationId.eq(filter.stationId()),
        filter.riderId() == null ? null
        : rental.riderId.eq(filter.riderId()),
        filter.rideState() == null ? null
        : rental.rideState.eq(filter.rideState()),
        startedIn(filter.startedIn()),
        filter.unpaidOnly() ? unpaid() : null)
```

조건을 바꿔 가며 **288가지 조합**에서 Criteria 구현과 답이 같은지 비교했고, 모두 같았어요. SQL은 조금 달라요. 자바의 타입을 맞추려고 쓴 `rental.feeKrw.longValue()`가 `cast(… as signed)`가 됐어요. 인덱스가 있는 열에 이런 변환이 붙으면 **인덱스를 쓰지 못할 수 있으니** 나간 SQL을 꼭 확인하세요.

> [!warning] Querydsl의 현재 상황을 알고 고르세요
> 원래 프로젝트(`com.querydsl`)는 2026년 12월에 확인했을 때 Maven Central의 마지막 버전이 2024년 1월에 나온 5.1.0이었어요. 이 교재는 OpenFeign이 이어받아 관리하는 배포판(`io.github.openfeign.querydsl` 7.8)을 썼어요. 패키지 이름은 그대로 `com.querydsl`이에요.
>
> Hibernate 7.4.15, Jakarta Persistence 3.2와 함께 빌드하고 실행되는 것을 확인했어요. Spring Data의 `QuerydslPredicateExecutor`와 함께 쓰는 것은 확인하지 않았어요. 실습에서는 `querydsl` 모듈로 떼어 놓아서, 이 라이브러리가 없어도 나머지는 그대로 빌드돼요.

> [!note]- 더 깊이: Querydsl 구현 전체와 Q 클래스가 생기는 곳
> ```java src=QuerydslRentalSearch#search
> @Override
> public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
>         int limit) {
>     return query.select(Projections.constructor(RentalRow.class, rental.id.rentalId,
>             station.nameKo,
>                     rental.riderId, rental.startedUtc, rental.rideState,
>                     rental.feeKrw))
>             .from(rental).join(rental.station, station)
>             // 항상
>             .where(rental.id.tenantId.eq(Objects.requireNonNull(tenantId)),
>                     // null은 무시돼요
>                     filter.stationId() == null ? null
>                             : rental.stationId.eq(filter.stationId()),
>                     filter.riderId() == null ? null
>                     : rental.riderId.eq(filter.riderId()),
>                     filter.rideState() == null ? null
>                     : rental.rideState.eq(filter.rideState()),
>                     startedIn(filter.startedIn()),
>                     filter.unpaidOnly() ? unpaid() : null)
>             .orderBy(orders(sort))
>             .limit(limit)
>             .fetch();
> }
> ```
>
> **떼어 낸 조건 두 개**
>
> ```java src=QuerydslRentalSearch#parts
> private static BooleanExpression startedIn(RentalFilter.Period p) {
>     return p == null ? null
>             : rental.startedUtc.goe(p.from()).and(rental.startedUtc.lt(p.until()));
> }
> 
> private static BooleanExpression unpaid() {
>     var captured = JPAExpressions.select(paymentAttempt.amountKrw.sumLong()
>             .coalesce(0L)).from(paymentAttempt)
>             .where(paymentAttempt.rental.eq(rental),
>                     paymentAttempt.payState.eq(PayState.CAPTURED));
>     return rental.feeKrw.longValue().gt(captured);
> }
> ```
>
> Q 클래스는 빌드할 때 만들어져요. 이 실습에서는 `querydsl/build/generated/q`에 있어요. IDE에서 `QRental`이 빨간색이면 `./gradlew :querydsl:compileJava`를 먼저 실행하세요. 만들어진 파일은 git에 올리지 않아요.

> [!quote]- 실행 기록 원본: 두 구현의 비교와 Querydsl의 SQL
> ```text out=19-querydsl
> 조건 조합 288가지에서 Criteria와 Querydsl의 결과가 같아요
> 다섯 조건을 모두 넣은 SQL
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.rider_id=? and r1_0.ride_state=? and (r1_0.started_utc>=? and r1_0.started_utc<?) and cast(r1_0.fee_krw as signed)>(select coalesce(sum(pa1_0.amount_krw),?)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state=?)
>       order by r1_0.fee_krw desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | S2 | U1 | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | CAPTURED | 20  → 읽은 행 1
>  2  [commit]
> ```

### 검색 API는 이상한 요청을 SQL 전에 막아요

| 요청 | 응답 | 막아 준 것 |
|---|---|---|
| A 지역에서 `rider=U1&state=CLOSED` | R07, R04, R02, R01 | |
| B 지역에서 `rider=U1` | R02 | **지역이 필수 인자**라서 섞이지 않아요 |
| `day=2026-05-18&unpaid=true&sort=HIGHEST_FEE` | R04 | |
| `sort=feeKrw;drop table rental` | **400** | `RentalSort`로 바꾸는 데서 실패해요 |
| `rider=' or '1'='1` | 빈 목록 | 값이 파라미터로 전달돼요 |

`limit`은 1과 50 사이로 자르고 있어요. 상한이 없으면 `limit=1000000` 한 번으로 서버 메모리를 채울 수 있어요.

지역을 주소에서 그대로 받는 것은 **아직 안전하지 않아요.** 로그인한 사람이 그 지역을 볼 권한이 있는지 확인하지 않았어요. [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]]에서 고쳐요.

> [!quote]- 실행 기록 원본: 컨트롤러와 다섯 요청의 응답
> ```java src=RentalSearchController#controller
> @GetMapping("/tenants/{tenantId}/rentals")
> List<RentalRow> search(@PathVariable String tenantId,
>                        @RequestParam(required = false) String station,
>                        @RequestParam(required = false) String rider,
>                        @RequestParam(required = false) RideState state,
>                        // 한국 날짜
>                        @RequestParam(required = false) LocalDate day,
>                        @RequestParam(defaultValue = "false") boolean unpaid,
>                        // 목록에 없으면 400
>                        @RequestParam(defaultValue = "NEWEST") RentalSort sort,
>                        @RequestParam(defaultValue = "20") int limit) {
>     var period = day == null ? null : new RentalFilter.Period(
>             day.atStartOfDay(KST).toInstant(),
>             day.plusDays(1).atStartOfDay(KST).toInstant());
>     return search.search(tenantId,
>             new RentalFilter(station, rider, state, period, unpaid), sort,
>             Math.clamp(limit, 1, MAX_LIMIT));
> }
> ```
>
> **결과**
>
> ```text out=19-api
> GET /tenants/A/rentals?rider=U1&state=CLOSED
>   200 [R07, R04, R02, R01]
> GET /tenants/B/rentals?rider=U1
>   200 [R02]
> GET /tenants/A/rentals?day=2026-05-18&unpaid=true&sort=HIGHEST_FEE
>   200 [R04]
> GET /tenants/A/rentals?sort=feeKrw;drop table rental
>   400 []
> GET /tenants/A/rentals?rider=' or '1'='1
>   200 []
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `:x is null or r.x = :x`를 다섯 번 반복해요 | DB가 조건이 없을 때와 있을 때를 한 실행 계획으로 처리해서 알맞은 인덱스를 고르기 어려워요 | 값이 있는 조건만 붙여요. 한두 개라면 이 방법도 괜찮아요 |
| 지역 조건이 `null`일 때 조용히 빠져요 | 버그 하나로 전체 고객의 데이터가 나와요 | 필수 조건은 `requireNonNull`로 막아요 |
| `Sort.by(request.sort())`로 정렬을 문자열로 받아요 | 없는 필드면 500 오류가 나고, 있는 필드라도 인덱스가 없는 열로 정렬하게 돼요 | 허용하는 정렬만 enum으로 받아요 |

### 더 나은 선택

| | Criteria | Specification | Querydsl |
|---|---|---|---|
| 누가 만들었나 | JPA 표준 | Spring Data JPA (안은 Criteria) | 외부 라이브러리 |
| 읽기 | 어려워요 | 조각은 쉽고 속은 Criteria예요 | 쉬워요 |
| 재사용 | 메서드로 나누기 | **조각 조합이 가장 자연스러워요** | `BooleanExpression`을 돌려주는 메서드 |
| DTO로 받기 | `construct` | 프로젝션과 `findBy`로 제한적 | `Projections`, `@QueryProjection` |
| 준비물 | 메타모델 생성기(선택) | 없음 | 라이브러리, Q 클래스 생성 |
| 어울리는 곳 | 외부 의존을 늘릴 수 없을 때 | 엔티티 목록에 필터 붙이기 | 조인과 DTO가 많은 검색 |

돌멩이 서비스는 **Criteria 구현을 기본**으로 하고 Querydsl은 비교용으로 뒀어요. 화면이 많은 서비스라면 Querydsl의 읽기 쉬움이 의존성 하나의 값을 할 수 있어요.

| 상황 | 선택 |
|---|---|
| 선택 조건 한두 개 | `@Query` 두 개 또는 `is null or` |
| 엔티티 목록에 조건 붙이기 | Specification + 지역을 강제하는 감싸는 메서드 |
| 조인, DTO, 서브쿼리가 있는 검색 | Querydsl 또는 Criteria |
| 글자 검색, 순위 | DB의 전문 검색이나 검색 엔진. JPA의 일이 아니에요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `RentalFilter`에 "대여소 이름에 포함된 글자" 조건을 추가해 보세요. `%`나 `_`가 들어온 입력은 어떻게 처리해야 할까요? [[JPA_연습문제#^ex-19|연습문제 19]] · [[JPA_연습문제_해설#^sol-19|해설 19]]

**면접 질문**: "선택 조건이 많은 검색을 어떻게 구현하시겠어요?"
- 꼬리 질문: 여러 지역이나 회사의 데이터가 한 표에 있을 때, 필터 누락을 어떻게 막나요?
- 꼬리 질문: Querydsl을 도입할 때 고려할 점은 무엇인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-19|면접 질문 19]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 선택 조건은 값이 있는 것만 붙이고, 지역은 선택 조건에 넣지 않아요.
2. Specification은 조합이 쉬운 만큼 빠뜨리기도 쉬워서 감싸는 메서드가 필요해요.
3. 정렬과 개수는 허용 목록과 상한으로 받아요.

**다음 장으로 넘어갈 기준**: 우리 서비스의 검색 하나를 골라 필수 조건, 선택 조건, 허용할 정렬을 나눠 적을 수 있으면 5부를 마쳐도 돼요.

### 출처

- Criteria API와 정적 메타모델: [Jakarta Persistence 3.2 명세 6장](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a6925)
- Specification: [Spring Data JPA 4.1 참고 문서 Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html)
- Querydsl의 OpenFeign 배포판: [OpenFeign/querydsl 저장소](https://github.com/OpenFeign/querydsl), Spring Data와의 연동은 [Core Extensions](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/core-extensions.html)
- 직접 실행: `Ch19SearchTest` 3개, `QuerydslSearchTest` 1개(조합 288가지) 테스트

---

이전: [[JPA-4부_관계의_주인과_변경_전파|4부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-6부_로딩과_N+1과_페이지네이션|6부. 로딩과 N+1과 페이지네이션]]
