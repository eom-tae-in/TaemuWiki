---
id: "10-14"
title: "Spring Data R2DBC (리액티브 관계형)"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data R2DBC 4.2.1 · r2dbc-postgresql 1.1 · PostgreSQL 16 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-14. Spring Data R2DBC (리액티브 관계형)

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 논블로킹으로 RDB를 쓰려면?
>
> 이 장을 마치면,
> - `R2dbcRepository`와 `R2dbcEntityTemplate`으로 저장하고 조회할 수 있어요
> - 연관관계 매핑이 없을 때 **1:N을 조립하는 세 방법**과 속도 차이를 알아요
> - `save`를 불렀는데 저장이 안 되는 **두 가지 이유**를 구분할 수 있어요
> - 지금 내 프로젝트에 R2DBC가 **필요한지** 판단할 수 있어요
>
> ⏱ 25분 · 난이도 🔴 심화 · 선수 지식: [[10-10_Spring_Data_JDBC|10-10 Spring Data JDBC]], [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC와 리액티브 트랜잭션]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Spring Data R2DBC는 결과를 `Mono`와 `Flux`로 돌려주는 리포지토리예요. 객체 매핑은 10-10의 JDBC판보다도 단순해서 **테이블 하나에 객체 하나**예요. 1:N은 직접 조립해야 하고, 이때 `in` 쿼리로 묶는 습관이 성능을 정해요. WebFlux를 쓰지 않는다면 보통은 필요 없어요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **R2DBC** — 드라이버, 커넥션 풀, `DatabaseClient`, 리액티브 트랜잭션의 원리는 [[15-12_R2DBC와_리액티브_데이터|15-12]]에서 다뤄요. 이 장은 그 위의 **Spring Data 층**만 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **R2DBC** | 결과를 기다리며 스레드를 붙잡지 않는 관계형 DB 접속 규격 |
| **`Mono` / `Flux`** | "나중에 0\~1개" / "나중에 0\~N개"가 온다는 약속 |
| **구독(subscribe)** | 약속을 실제로 실행시키는 것. 안 하면 아무 일도 없어요 |
| **`R2dbcEntityTemplate`** | 엔티티 단위로 조건 조회와 수정을 하는 도구 |
| **`flatMap` / `concatMap`** | 여러 개를 동시에 / 하나씩 차례로 이어서 처리 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ WebFlux로 만든 주문 알림 서버예요. 스레드 몇 개로 수천 연결을 처리하는데, 딱 한 줄 때문에 멈춰요.

```java
.map(id -> jdbcOrderRepository.findById(id))     // 이벤트 루프 스레드가 DB 응답을 기다리며 멈춤
```

JDBC는 답이 올 때까지 스레드를 붙잡는 규격이에요. 리액티브 서버에서 쓰려면 따로 스레드 풀을 두고 떠넘겨야 했어요([[15-05_스케줄러와_스레드|15-05]]). 끝까지 논블로킹으로 가려면 DB 접속 규격부터 새로 필요했어요.

**해결 아이디어**: 접속 규격은 R2DBC로, 사용법은 **익숙한 리포지토리 모양** 그대로.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> JDBC는 **카운터 앞에서 기다리는** 주문이에요. 음료가 나올 때까지 못 움직여요. R2DBC는 **진동벨**이에요. 벨을 받고 다른 일을 하다가 울리면 받아 와요.
>
> - **`Mono<Order>`** = 진동벨 하나
> - **구독** = 벨을 받아 드는 것. 메뉴만 말하고 벨을 안 받아 가면 **음료를 만들지 않아요**
> - **`concatMap`** = 음료 하나를 받고 나서 다음 것을 주문하기
> - **`flatMap`** = 벨 여러 개를 한꺼번에 들고 있기
> - **`in` 쿼리** = "다섯 잔 한 번에 주세요"
>
> **비유와 실제가 다른 점**: 벨을 들고 있다고 음료가 빨리 나오지는 않아요. 요청 하나의 속도는 그대로고, **같은 직원 수로 더 많은 손님**을 받을 수 있게 될 뿐이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 무엇이 있고 무엇이 없나

| | JPA | Data JDBC | **Data R2DBC** |
|---|---|---|---|
| 돌려주는 것 | 객체 | 객체 | `Mono`, `Flux` |
| 1:N 목록 매핑 | 있음 | `@MappedCollection` | **없음** |
| 끼워 넣기(`@Embedded`) | 있음 | 있음 | 있음 (4.0부터) |
| 지연 로딩, 변경 감지, 캐시 | 있음 | 없음 | 없음 |
| 이름으로 쿼리 만들기, 페이징 | 있음 | 있음 | 있음 |

### 4.2 1:N을 조립하는 세 가지 길

```mermaid
flowchart TB
    O["주문 2,000건"] --> A["concatMap<br/>하나씩 항목 조회"]
    O --> B["flatMap<br/>동시에 항목 조회"]
    O --> C["buffer(500) + in 쿼리<br/>묶어서 항목 조회"]
    A --> A1["쿼리 2,001번, 차례로"]
    B --> B1["쿼리 2,001번, 커넥션 여럿이"]
    C --> C1["쿼리 5번"]
```

JPA에서 배운 N+1이 여기서는 **눈에 보이는 코드**로 나타나요. `flatMap`으로 동시에 보내면 빨라 보이지만 쿼리 수는 그대로이고 커넥션을 여러 개 차지해요.

---

## 5. 🟡 코드로 보기

### 5.1 엔티티와 리포지토리 (실행 확인)

```java
@Table("orders")
public record Order(@Id Long id, @Version Long version, Long memberId, String status,
                    @Embedded.Nullable(prefix = "ship_") Address address) {
    Order withStatus(String status) { return new Order(id, version, memberId, status, address); }
}

public interface OrderRepository extends R2dbcRepository<Order, Long> {
    Flux<Order> findByStatus(String status);
    Flux<Order> findByMemberId(Long memberId, Pageable pageable);
    Mono<Long> countByMemberId(Long memberId);

    @Query("select id, status from orders where status = :status")
    Flux<OrderSummary> findSummaries(String status);

    @Modifying @Query("update orders set status = :to where status = :from")
    Mono<Integer> changeStatus(String from, String to);
}
```

```text
INSERT INTO "orders" ("version", "member_id", "status", "ship_city", "ship_zip") VALUES ($1, $2, $3, $4, $5)
UPDATE "orders" SET "version" = $1, … WHERE "orders"."id" = $6 AND ("orders"."version" = $7)
```

- 불변 객체라 `save`가 **번호가 채워진 새 객체**를 돌려줘요. 이어지는 작업에는 그것을 써요.
- `Page`를 돌려주는 메서드는 없어요. 목록과 `count`를 각각 받아 합쳐요.

```java
Mono<Page<Order>> page = orders.findByMemberId(id, pageable).collectList()
    .zipWith(orders.countByMemberId(id))
    .map(t -> new PageImpl<>(t.getT1(), pageable, t.getT2()));
```

### 5.2 조건이 바뀌면 `R2dbcEntityTemplate` (실행 확인)

```java
template.select(Order.class)
    .matching(query(where("status").is("PAID").and("memberId").greaterThan(1)).limit(5))
    .all();                                                             // Flux<Order>

template.update(Order.class)
    .matching(query(where("id").is(id)))
    .apply(Update.update("status", "DONE"));                            // Mono<Long> 바뀐 줄 수
```

```text
UPDATE "orders" SET "status" = $1 WHERE "orders"."id" = $2
```

자바 이름(`memberId`)을 쓰면 컬럼 이름(`member_id`)으로 바꿔 줘요. 복잡한 조인은 `DatabaseClient`로 SQL을 써요([[15-12_R2DBC와_리액티브_데이터|15-12]]).

### 5.3 1:N 조립하기 (실행 확인)

```java
Flux<OrderView> views = orders.findAll()
    .buffer(500)                                                           // 주문을 500개씩 묶고
    .concatMap(batch -> items.findByOrderIdIn(ids(batch))                  // 항목을 한 번에 읽어서
        .collectMultimap(Item::orderId)                                    // 주문 번호별로 나누고
        .flatMapIterable(byOrder -> batch.stream()
            .map(o -> new OrderView(o, List.copyOf(byOrder.getOrDefault(o.id(), List.of()))))   // 붙임
            .toList()));
```

주문 2,000건과 항목 10,000개를 네 번씩 읽은 결과예요(같은 컴퓨터의 PostgreSQL).

| 방법 | 쿼리 수 | 시간 (첫 회 → 마지막 회) |
|---|---|---|
| `concatMap`으로 하나씩 | 2,001 | 2,130 → 423 ms |
| `flatMap`으로 동시에 | 2,001 | 390 → 117 ms |
| **500개씩 `in` 쿼리** | **5** | **79 → 49 ms** |

DB가 네트워크 건너에 있으면 차이는 훨씬 커져요. 논블로킹이라고 N+1이 공짜가 되지는 않아요.

### 5.4 `save`를 불렀는데 저장이 안 된다 — 두 가지 이유 (실행 확인)

**① 구독하지 않았어요.**

```java
orders.save(new Order(null, null, 7L, "GHOST", null));      // 반환값을 버림
```

SQL이 **아예 나가지 않았어요**. 반환된 `Mono`를 이어 붙이거나 컨트롤러가 돌려줘야 실행돼요.

**② ID를 직접 정했어요.**

```java
coupons.save(new Coupon("A", 10)).block();                  // 구독했고, 예외도 없음
```

```text
UPDATE "coupon" SET "discount" = $1 WHERE "coupon"."code" = $2      ← 0줄이 바뀌고 끝
```

10-10에서 본 함정과 똑같아요. `template.insert(…)`나 `template.upsert(…)`를 써요.

> [!example] 🧪 직접 해보기
> 1. `logging.level.org.springframework.r2dbc.core=debug`를 켜고, 구독을 빼먹은 `save`에 로그가 없는 것을 확인해 보세요.
> 2. `flatMap(…, 1)`과 `flatMap(…, 64)`로 동시에 보내는 수를 바꿔 시간을 재 보세요.
> 3. 커넥션 풀 크기를 2로 줄이고 다시 재 보세요. 무엇이 달라지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "R2DBC로 바꾸면 쿼리가 빨라진다"
> ✅ 쿼리를 실행하는 건 여전히 DB예요. 기다리는 동안 **스레드를 놀리지 않는** 것이 이득이에요. DB가 병목이면 아무것도 안 달라져요.

> [!failure] ❌ 오해 2: "Spring MVC에 R2DBC만 넣으면 된다"
> ✅ MVC에서 `block()`으로 기다리면 JDBC보다 나을 게 없어요. 처음부터 끝까지 리액티브여야 뜻이 있어요. MVC에서 많은 동시 요청이 고민이면 **가상 스레드 + JDBC**가 훨씬 쉬운 답이에요([[15-16_가상_스레드_vs_리액티브|15-16]]).

> [!failure] ❌ 오해 3: "JPA 엔티티를 그대로 쓸 수 있다"
> ✅ 애노테이션부터 달라요. `jakarta.persistence`가 아니라 `org.springframework.data`예요. 연관관계도 번호로 풀어야 해요. 옮긴다면 다시 설계하는 셈이에요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 업그레이드 뒤 테이블을 못 찾는다
> **증상**: Boot 4로 올렸더니 `relation "Orders" does not exist`.
> **원인**: Spring Data R2DBC 4.0부터 이름을 **따옴표로 감싸요**. `@Table("Orders")`처럼 적어 둔 대소문자가 그대로 비교돼요.
> **해결**: 애노테이션의 이름을 실제와 똑같이 맞춰요. 급하면 `RelationalMappingContext`의 `setForceQuote(false)`로 예전처럼 돌릴 수 있어요.

> [!warning] ⚠️ 함정 2: 트랜잭션 안에서 `flatMap`으로 동시에 보내기
> **증상**: 기대한 만큼 빨라지지 않아요.
> **원인**: 트랜잭션은 커넥션 **하나**에 묶여요. 동시에 보내도 그 커넥션에서 줄을 서요.
> **해결**: 트랜잭션 안에서는 묶음 쿼리로 횟수를 줄여요.

> [!warning] ⚠️ 함정 3: 블로킹 라이브러리 하나가 전체를 망친다
> **증상**: 평소엔 빠르다가 갑자기 모든 요청이 멈춰요.
> **원인**: 어딘가에서 JDBC, 파일 읽기, `block()`이 이벤트 루프를 붙잡아요.
> **해결**: BlockHound로 테스트에서 찾아내요([[15-08_리액티브_테스트와_디버깅|15-08]]).

> [!warning] ⚠️ 함정 4: Flyway가 안 돈다
> **증상**: R2DBC를 넣자 마이그레이션이 실행되지 않아요.
> **원인**: Flyway는 JDBC로 동작하는데, R2DBC가 있으면 Boot가 `DataSource`를 만들지 않아요.
> **해결**: JDBC 드라이버를 넣고 `spring.flyway.url`을 따로 적어요([[15-12_R2DBC와_리액티브_데이터|15-12]]).

**베스트 프랙티스 정리**
- 고르는 기준은 **DB가 아니라 웹 계층**이에요. WebFlux를 쓸 까닭이 뚜렷할 때만 R2DBC를 골라요.
- 1:N은 `in` 쿼리로 묶거나, 처음부터 조인한 SQL을 `DatabaseClient`로 읽어요.
- `flatMap`의 동시 실행 수를 커넥션 풀보다 **작게** 잡아요.
- `save`의 결과를 버리지 않는지 코드 리뷰에서 꼭 봐요.
- 테스트는 `StepVerifier`로([[15-08_리액티브_테스트와_디버깅|15-08]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `save`는 JPA보다 단순하다 (펼치기)
> ```java
> @Transactional
> public <S extends T> Mono<S> save(S objectToSave) {
>     if (this.entity.isNew(objectToSave)) {
>         return this.entityOperations.insert(objectToSave);
>     }
>     return this.entityOperations.update(objectToSave);
> }
> ```
> `merge`도 select도 없어요. 새것이면 insert, 아니면 update예요. 클래스에는 `@Transactional(readOnly = true)`가 붙어 있고, 이 애노테이션은 리액티브 트랜잭션 매니저가 처리해요.
>
> 📁 `org/springframework/data/r2dbc/repository/support/SimpleR2dbcRepository.java`

> [!info]- 🔬 소스 코드로 확인 2 — 0줄이 바뀌어도 조용한 이유 (펼치기)
> ```java
> .rowsUpdated()
> .handle((rowsUpdated, sink) -> {
>     if (rowsUpdated != 0) {
>         return;
>     }
>     if (persistentEntity.hasVersionProperty()) {
>         sink.error(OptimisticLockingUtils.updateFailed(entity, version, persistentEntity));
>     }
> })
> ```
> 바뀐 줄 수를 **보기는** 해요. 그런데 버전 필드가 없으면 아무 말 없이 지나가요. `@Version`이 동시 수정뿐 아니라 이런 실수도 잡아 준다는 뜻이에요.
>
> 📁 `org/springframework/data/r2dbc/core/R2dbcEntityTemplate.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Data R2DBC 1.0 (2019) | 첫 버전 | R2DBC 규격과 함께 자람 |
> | Spring Framework 5.3 | `DatabaseClient`가 프레임워크로 이동 | 리포지토리 없이도 쓸 수 있음 |
> | Spring Data R2DBC 4.0 | 이름을 따옴표로 감싸기, `@Embedded`, 복합 ID | JDBC판과 동작을 맞춤 |
> | Spring Data R2DBC 4.1 | `upsert` | 한 문장으로 있으면 고치고 없으면 넣기 |

- **가상 스레드가 나온 뒤**로 "많은 동시 요청"이라는 이유만으로 R2DBC를 고를 까닭은 줄었어요. 남는 이유는 끝까지 이어지는 **흐름 제어**(배압)와, 이미 WebFlux로 만든 서비스예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 테이블 하나에 객체 하나. 1:N은 직접 조립해요.
> - 조립은 `in` 쿼리로 묶기. 하나씩보다 열 배쯤 빨랐어요.
> - 저장이 안 되면: ① 구독했나 ② ID를 직접 정했나.
> - 4.0부터 이름에 따옴표. 대소문자를 맞춰요.
> - WebFlux가 아니라면 JDBC + 가상 스레드.
> - 🔑 **한 문장 암기**: "**구독 없이는 저장도 없다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[10-10_Spring_Data_JDBC|10-10 Spring Data JDBC]], [[15-02_Reactive_Streams와_배압|15-02 리액티브 프로그래밍]]
- 이 장을 기반으로 하는 개념: [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC와 리액티브 트랜잭션]], [[15-16_가상_스레드_vs_리액티브|15-16 가상 스레드와 리액티브]]

---

## 11. 🏋️ 연습 문제

**문제 1. (버그 찾기)** 주문은 저장되는데 이력이 안 남아요. 왜일까요?

```java
@Transactional
public Mono<Order> create(Order order) {
    return orders.save(order)
        .doOnNext(saved -> histories.save(new History(saved.id(), "CREATED")));
}
```

> [!success]- 정답과 해설
> `doOnNext` 안의 `save`는 `Mono`를 만들기만 하고 **아무도 구독하지 않아요**. `.flatMap(saved -> histories.save(…).thenReturn(saved))`로 흐름에 이어 붙여요. 안에서 `.subscribe()`를 부르는 것도 답이 아니에요. 실행은 되지만 트랜잭션 밖에서 따로 돌아서 롤백이 안 돼요.

**문제 2. (성능)** `flatMap`으로 주문 5만 건의 항목을 동시에 조회하니 `Connection acquisition timed out`이 나와요. 무엇을 바꿀까요?

> [!success]- 정답과 해설
> `flatMap`의 기본 동시 실행 수는 256개인데 풀은 보통 10개예요. 급한 대로 `flatMap(…, 8)`로 줄이면 오류는 사라져요. 근본 해결은 `buffer(500)`과 `in` 쿼리로 5만 번을 100번으로 줄이는 거예요. 화면에 전부 필요한 게 맞는지도 다시 물어봐요.

**문제 3. (설계 선택)** 사내 관리 시스템을 새로 만들어요. 동시 사용자 200명, 화면은 대부분 목록과 등록이에요. 팀장이 "요즘은 리액티브"라며 WebFlux + R2DBC를 제안해요.

> [!success]- 정답과 해설
> Spring MVC + JPA(또는 Data JDBC)가 맞아요. 200명이면 기본 스레드 풀로 넉넉해요. 리액티브는 디버깅, 라이브러리 선택, 학습에서 비용을 계속 치르는데 여기서는 얻는 게 없어요. 나중에 동시 요청이 크게 늘면 가상 스레드를 켜는 설정 한 줄이 먼저예요.

---

## 12. 🎤 면접 질문

> [!question]- Q. JDBC 대신 R2DBC를 사용하는 이유는 무엇인가요?
> JDBC는 응답을 받을 때까지 호출한 스레드를 점유하는 API여서 이벤트 루프 기반의 리액티브 서버에서 사용하면 전체 처리가 멈춥니다. R2DBC는 결과를 Publisher로 전달해 대기하는 동안 스레드를 점유하지 않고, 소비자가 받을 수 있는 만큼만 요청하는 배압을 지원합니다. 개별 쿼리의 속도가 빨라지는 것은 아닙니다.

> [!question]- Q. Spring Data R2DBC에서 1:N 관계는 어떻게 처리하나요?
> 연관관계 매핑을 지원하지 않으므로 애플리케이션에서 조립합니다. 부모를 일정 개수씩 묶어 자식을 in 조건으로 한 번에 조회한 뒤 부모 식별자로 그룹화해 합치는 방식이 효율적입니다. 부모마다 자식을 조회하면 N+1 문제가 그대로 발생합니다.
> ↳ **꼬리 질문**: flatMap으로 병렬 조회하면 해결되나요? → 시간은 줄지만 쿼리 수는 같고 커넥션을 많이 점유합니다. 트랜잭션 안에서는 커넥션이 하나라 병렬 효과도 없습니다.

> [!question]- Q. 가상 스레드가 있는데도 R2DBC가 필요한가요?
> 단순히 많은 동시 요청을 적은 자원으로 처리하는 목적이라면 JDBC와 가상 스레드로 충분한 경우가 많고 코드도 단순합니다. 이미 WebFlux로 구성되어 있거나, 큰 결과를 배압을 유지하며 흘려보내야 하는 경우에는 R2DBC가 적합합니다.

---

## ✅ 셀프 체크

- [ ] JPA, Data JDBC와의 차이를 표로 그릴 수 있다
- [ ] 1:N을 `in` 쿼리로 조립할 수 있다
- [ ] `save`가 반영되지 않는 두 가지 이유를 구분할 수 있다
- [ ] R2DBC를 고를 조건을 말할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-r2dbc` 4.2.1 — `SimpleR2dbcRepository`, `R2dbcEntityTemplate` · Spring Data 2025.1·2026.0 릴리스 노트(이름 따옴표, `@Embedded`, `upsert`)
- 실행 확인: `Ch114`(저장, 수정, 낙관적 락, 구독 누락, 할당 ID, `upsert`, 롤백, 1:N 조립 시간) — PostgreSQL 16
- 함정 1의 오류 문구와 함정 2~4는 이 장에서 실행하지 않았어요. 풀 고갈과 `DataSource`가 안 생기는 문제는 15-12에서 실행했어요

---

⬅️ 이전: [[10-13_Spring_Data_Elasticsearch|10-13 Spring Data Elasticsearch]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-15_기타_저장소_지도|10-15 그 밖의 저장소]]
