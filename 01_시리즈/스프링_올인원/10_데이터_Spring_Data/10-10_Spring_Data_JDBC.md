---
id: "10-10"
title: "Spring Data JDBC"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data JDBC 4.2.1 · PostgreSQL 16 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-10. Spring Data JDBC

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: JPA 없이 단순하게 객체를 저장하는 방식은?
>
> 이 장을 마치면,
> - 지연 로딩, 캐시, 변경 감지가 **없다는 것**이 코드에 어떤 차이를 만드는지 알아요
> - 주문과 주문 항목을 **한 덩어리로** 저장하고 읽을 수 있어요
> - 다른 덩어리를 `AggregateReference`로 **번호만** 가리킬 수 있어요
> - `save` 한 번에 어떤 SQL이 나가는지 **예측할 수 있어요**
> - JPA와 Spring Data JDBC 가운데 **무엇을 고를지** 판단할 수 있어요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[08-02_JdbcTemplate과_JdbcClient|08-02 JdbcTemplate과 JdbcClient]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리]], [[08-16_데이터_접근_기술_선택|08-16 데이터 접근 기술 선택]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Spring Data JDBC는 "`save`를 부르면 **그 자리에서** SQL이 나가고, 끝"인 단순한 객체 저장 도구예요. 숨은 상태가 없어서 예측하기 쉬워요. 대신 함께 저장되는 덩어리(애그리거트)를 **작게** 잡아야 해요. 덩어리가 크면 `save` 한 번이 통째로 지우고 다시 넣는 일이 돼요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **Spring Data JDBC** — 10-08까지 `save`의 뒤에 있는 JPA의 복잡함을 봤어요. 같은 리포지토리 모양에서 그 복잡함을 덜어 낸 모듈이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **애그리거트(Aggregate)** | **늘 함께** 저장하고 함께 읽는 객체 덩어리. 주문 + 주문 항목 |
| **애그리거트 루트** | 덩어리의 대표. 밖에서는 이것만 통해 드나들어요. 주문 |
| **`AggregateReference`** | 다른 덩어리를 **번호로만** 가리키는 표. `Member` 대신 회원 번호 |
| **`@MappedCollection`** | 덩어리 안의 목록을 어느 테이블, 어느 컬럼에 둘지 적는 것 |
| **단일 쿼리 로딩** | 덩어리를 SQL 하나로 읽는 기능. 켜야 동작해요 |
| **upsert** | 있으면 고치고 없으면 넣기를 SQL 한 문장으로 하는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ JPA로 만든 카페 주문 서비스에서 신입 개발자가 물어요.

```java
@Transactional
public void pay(Long id) {
    Order order = orderRepository.findById(id).orElseThrow();
    order.pay();
}   // save를 안 불렀는데 왜 저장되죠?
```

답하려면 영속성 컨텍스트, 변경 감지, 플러시, 준영속, 지연 로딩, 프록시를 설명해야 해요. 강력하지만 **눈에 안 보이는 규칙**이 많아요.

반대쪽 끝에는 `JdbcTemplate`이 있어요. 숨은 것은 없지만 `insert` 문과 `RowMapper`를 테이블마다 손으로 써야 해요.

**해결 아이디어**: 그 사이에 자리를 잡아요. 매핑과 기본 SQL은 **자동으로**, 숨은 동작은 **없게**. 그러려면 "어디까지 함께 저장할까?"를 정해야 하는데, DDD의 **애그리거트**가 그 답이에요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **주문서 파일철**을 떠올려요. 주문서 한 장에 항목 목록이 스테이플러로 붙어 있어요.
>
> - **애그리거트** = 스테이플러로 묶인 한 묶음. 꺼내면 전부, 넣으면 전부예요.
> - **`AggregateReference`** = 주문서에 적힌 **회원 번호**. 회원 카드는 다른 서랍에 있어요. 필요하면 번호로 찾으러 가요.
> - **변경 감지 없음** = 꺼낸 주문서는 **복사본**이에요. 고쳤으면 다시 갖다 넣어야(`save`) 바뀌어요.
> - **`save`** = 파일철에서 옛 묶음의 항목들을 떼어 버리고, 새 항목들을 다시 붙여요.
>
> **비유와 실제가 다른 점**: 사람은 바뀐 항목 한 줄만 고칠 수 있지만, Spring Data JDBC는 **무엇이 바뀌었는지 몰라요**. 처음 읽은 값을 기억하지 않으니 항목을 전부 지우고 전부 다시 넣어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 JPA에는 있고 여기에는 없는 것

| | JPA | Spring Data JDBC |
|---|---|---|
| 1차 캐시 | 같은 번호는 같은 객체 | **매번 새 객체** |
| 변경 감지 | 커밋할 때 자동 update | 없음. `save`를 불러야 함 |
| 지연 로딩 | 있음 | 없음. 덩어리는 **한 번에 전부** |
| 쓰기 지연 | 모았다가 flush | 없음. 부르면 **바로** SQL |
| 다른 엔티티 참조 | 객체로 | **번호로** |
| 다대일, 다대다 매핑 | 있음 | 없음 |

없는 것이 많아 보이지만, 그만큼 **사고 날 거리도 없어요**. `LazyInitializationException`도, 준영속도, flush 순서도 없어요.

### 4.2 덩어리의 경계

```mermaid
flowchart LR
    subgraph 주문 애그리거트
      O["Order (루트)"] --> I["Item 목록"]
      O --> A["Address (끼워 넣기)"]
    end
    subgraph 회원 애그리거트
      M["Member (루트)"]
    end
    O -. "memberId (번호만)" .-> M
```

- 실선은 **함께** 저장돼요. 주문을 지우면 항목도 지워져요.
- 점선은 **따로** 살아요. 회원을 지워도 주문은 그대로예요.
- 리포지토리는 **루트마다 하나**예요. `ItemRepository`는 만들지 않아요.

### 4.3 `save`가 하는 일

| 상황 | SQL |
|---|---|
| 새 주문 | `insert orders` + 항목 `insert`(배치) |
| 있는 주문 | `update orders`(모든 컬럼) + 항목 **전부 `delete`** + 항목 **전부 `insert`** |
| `@Version`이 다름 | `OptimisticLockingFailureException` |

새것인지는 JPA와 같은 방법으로 정해요. ID나 버전이 비어 있으면 새것이에요.

---

## 5. 🟡 코드로 보기

### 5.1 매핑 (실행 확인)

```java
@Table("orders")
class Order {
    @Id Long id;
    @Version Long version;
    AggregateReference<Member, Long> memberId;                       // 번호만
    String status;
    LocalDateTime orderedAt;

    @Embedded.Nullable(prefix = "ship_") Address address;            // ship_city, ship_zip 컬럼

    @MappedCollection(idColumn = "order_id", keyColumn = "line_no")  // 항목 테이블의 외래 키와 순번
    List<Item> items = new ArrayList<>();
}

@Table("order_item") record Item(String menu, int price, int qty) {} // ID가 없어도 됨
record Address(String city, String zip) {}

@Table("member") record Member(@Id Long id, String name) {}          // 레코드도 엔티티가 됨
```

```java
interface OrderRepository extends ListCrudRepository<Order, Long>, PagingAndSortingRepository<Order, Long> {
    List<Order> findByStatus(String status);
    Page<Order> findByMemberId(AggregateReference<Member, Long> memberId, Pageable pageable);
}
```

- 애노테이션이 `jakarta.persistence`가 아니라 **`org.springframework.data`** 것이에요. 섞어 쓰면 조용히 무시되니 import를 꼭 확인해요.
- `record`를 쓸 수 있어요. 생성된 번호는 **새 객체**에 담겨 돌아오니 `save`의 반환값을 받아야 해요.
- 테이블은 **직접 만들어요**. Flyway 같은 도구가 맡아요([[08-14_DB_마이그레이션|08-14]]).

### 5.2 저장하고 읽으면 나가는 SQL (실행 확인)

```text
orders.save(새 주문, 항목 2개)
    INSERT INTO orders (member_id, ordered_at, ship_city, ship_zip, status, version) VALUES (…)
    INSERT INTO order_item (line_no, menu, order_id, price, qty) VALUES (…)      ← 배치 1번

orders.findById(1)
    SELECT … FROM orders WHERE orders.id = ?
    SELECT … FROM order_item WHERE order_item.order_id = ? ORDER BY line_no      ← 항목까지 바로
```

같은 트랜잭션에서 두 번 읽으면 SQL이 **두 배**로 나가고 서로 **다른 객체**예요. 읽은 객체의 `status`를 바꾸고 커밋해도 DB는 그대로였어요.

### 5.3 고치기 — 항목 하나를 더해도 (실행 확인)

```java
Order order = orders.findById(1L).orElseThrow();
order.items.add(new Item("쿠키", 2000, 1));
orders.save(order);                                   // 꼭 불러야 함
```

```text
UPDATE orders SET version=?, status=?, … WHERE orders.id = ? AND orders.version = ?
DELETE FROM order_item WHERE order_item.order_id = ?       ← 전부 지우고
INSERT INTO order_item … (3개, 배치)                         ← 전부 다시
```

**아무것도 안 바꾸고** `save`해도 똑같이 나가요. 항목이 1,000개인 주문의 상태만 바꾸는 데 `save`는 23\~43ms, 한 줄짜리 `UPDATE`는 0.5\~4ms가 걸렸어요. 상태 변경처럼 잦은 일은 쿼리를 따로 둬요.

```java
@Modifying
@Query("update orders set status = :to where id = :id and status = :from")
int changeStatus(Long id, String from, String to);
```

### 5.4 여러 건을 읽으면 N+1 (실행 확인)

지연 로딩이 없으니 N+1도 없을까요? 아니에요.

```text
orders.findAll()   (주문 3건)
    SELECT … FROM orders
    SELECT … FROM order_item WHERE order_id = ?   × 3
```

주문이 1,000건이면 쿼리가 1,001번이에요. 방법은 두 가지예요.

**① 목록 화면은 필요한 것만 DTO로.** 대부분 이걸로 충분해요.

```java
@Query("select o.id, o.status from orders o where o.status = :status")
List<OrderSummary> findSummaries(String status);              // record OrderSummary(Long id, String status)
```

**② 단일 쿼리 로딩을 켜요.** 창 함수(`row_number()`)로 엮은 SQL 하나로 읽어 와요.

```java
@Bean
static BeanPostProcessor singleQueryLoading() {
    return new BeanPostProcessor() {
        @Override public Object postProcessAfterInitialization(Object bean, String name) {
            if (bean instanceof RelationalMappingContext context) context.setSingleQueryLoadingEnabled(true);
            return bean;
        }
    };
}
```

| 주문 1,000건 · 항목 5,000개 (PostgreSQL) | 쿼리 | 시간 (첫 회 빼고) |
|---|---|---|
| 기본 | 1,001 | 109~203 ms |
| 단일 쿼리 로딩 | **1** | **30~46 ms** |

조건이 있어요. H2에서는 안 되고, `@Embedded`나 한 단계 더 깊은 목록이 있으면 **조용히 예전 방식으로** 돌아가요(8절). 5.1의 `Order`는 주소를 끼워 넣어서 대상이 아니에요.

### 5.5 직접 정한 ID — `save`가 아무것도 안 넣는다 (실행 확인)

```java
@Table("coupon") record Coupon(@Id String code, int discount) {}

coupons.save(new Coupon("A", 10));        // 예외 없음. 그런데 테이블은 비어 있음 😱
```

```text
UPDATE coupon SET discount = ? WHERE coupon.code = ?       ← 0줄이 바뀜
```

ID가 있으니 "이미 있는 것"으로 보고 `update`만 해요. JPA라면 select로 확인이라도 했겠지만([[10-08_SimpleJpaRepository_내부|10-08]]) 여기서는 **성공한 척** 끝나요. `JdbcAggregateTemplate`으로 뜻을 분명히 말해요.

```java
template.insert(new Coupon("A", 10));     // 무조건 insert
template.upsert(new Coupon("A", 30));     // 있으면 고치고 없으면 넣기 (Spring Data JDBC 4.1부터)
```

```text
INSERT INTO coupon (code, discount) VALUES (?, ?)
  ON CONFLICT (code) DO UPDATE SET discount = EXCLUDED.discount
```

`@Version Long version`을 두거나 `Persistable`을 구현하는 방법도 JPA 때와 같아요.

### 5.6 저장하기 전에 손보기와 변환기 (실행 확인)

```java
@Bean
BeforeConvertCallback<Member> memberId() {                    // SQL을 만들기 전에 불림
    return m -> m.id() == null ? m.withId(UUID.randomUUID()) : m;
}
```

`isNew` 판단이 **먼저** 끝난 뒤에 불리므로, 여기서 번호를 넣어도 `insert`가 나가요. 앱에서 만드는 UUID에 딱 맞는 자리예요.

- `enum`은 이름 문자열로 저장돼요.
- PostgreSQL의 `jsonb` 같은 특별한 타입은 `JdbcCustomConversions`에 읽기·쓰기 변환기를 등록해요.
- `@InsertOnlyProperty`를 붙인 필드는 처음 넣을 때만 저장되고 `update`에서 빠져요. 가입 경로처럼 바뀌면 안 되는 값에 써요.

> [!example] 🧪 직접 해보기
> 1. `logging.level.org.springframework.jdbc.core.JdbcTemplate=debug`를 켜고 항목이 있는 주문을 `save`해 보세요. `DELETE`가 보이나요?
> 2. 두 번 읽은 객체를 `==`로 비교해 보세요.
> 3. 지금 프로젝트의 엔티티 다섯 개를 골라 "함께 저장해야 하는 덩어리"로 묶어 보세요. 선이 몇 개나 끊어지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Data JDBC는 가벼운 JPA다"
> ✅ 생각하는 방식이 달라요. JPA는 객체의 **상태**를 지켜보고, 이쪽은 시킨 **동작**만 해요. JPA처럼 큰 객체 그래프를 만들면 오히려 더 느리고 불편해요.

> [!failure] ❌ 오해 2: "지연 로딩이 없으니 N+1도 없다"
> ✅ 여러 덩어리를 읽으면 목록마다 쿼리가 나가요(5.4). 눈에 잘 보일 뿐, 없지는 않아요.

> [!failure] ❌ 오해 3: "트랜잭션이 없어도 된다"
> ✅ `save` 한 번이 SQL 여러 개예요. 리포지토리 메서드마다 트랜잭션이 붙지만, 업무 하나를 묶는 건 여전히 서비스의 `@Transactional`이에요.

> [!failure] ❌ 오해 4: "외래 키가 있는 테이블은 모두 `@MappedCollection`으로 이어야 한다"
> ✅ 함께 살고 함께 죽는 것만 이어요. 회원과 주문은 외래 키가 있어도 **다른 덩어리**예요. 주문 1만 건을 가진 회원을 읽을 때마다 주문을 전부 읽고 싶지는 않으니까요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 덩어리가 너무 크다
> **증상**: 게시글의 제목만 고쳤는데 댓글 3,000개가 지워졌다가 다시 들어가요. 그사이 달린 댓글은 사라져요.
> **원인**: 댓글을 게시글의 목록으로 넣었어요.
> **해결**: 댓글을 **따로 된 덩어리**로 빼고 `AggregateReference<Post, Long> postId`만 둬요. 목록의 개수가 끝없이 늘 수 있으면 덩어리에 넣지 않아요.

> [!warning] ⚠️ 함정 2: 항목의 ID가 자꾸 바뀐다
> **증상**: 주문 항목 번호를 참조하던 리뷰가 엉뚱한 곳을 가리켜요.
> **원인**: `save`할 때마다 항목을 지우고 다시 넣으니 자동 생성 ID도 새로 매겨져요.
> **해결**: 덩어리 안쪽은 밖에서 참조하지 않아요. 참조해야 한다면 그건 **독립된 덩어리**라는 신호예요.

> [!warning] ⚠️ 함정 3: 할당 ID가 조용히 안 들어간다
> **증상**: 5.5처럼 예외 없이 데이터가 없어요.
> **해결**: `insert`나 `upsert`를 쓰거나 `@Version`을 둬요.

> [!warning] ⚠️ 함정 4: 대소문자 때문에 테이블을 못 찾는다
> **증상**: H2 테스트에서 `Table "member" not found (candidates are: "MEMBER")`.
> **원인**: Spring Data JDBC는 이름을 **따옴표로 감싸요**. `@Table("member")`라고 적으면 소문자 그대로 찾는데, H2는 따옴표 없이 만든 테이블을 대문자로 저장해요.
> **해결**: 테스트도 운영과 같은 DB로 하거나([[11-08_Testcontainers|11-08]]), H2 주소에 `DATABASE_TO_UPPER=false`를 넣어요. 이름을 아예 안 적으면 방언에 맞춰 정해 줘요.

> [!warning] ⚠️ 함정 5: 두 사람이 같은 주문을 고친다
> **증상**: 나중에 저장한 사람이 앞사람이 더한 항목을 지워요.
> **원인**: 통째로 덮어쓰는 방식이라 JPA보다 피해가 커요.
> **해결**: 루트에 `@Version`을 **기본으로** 둬요. 항목만 바뀌어도 루트의 버전이 올라가니 덩어리 전체가 지켜져요.

**베스트 프랙티스 정리**
- 덩어리는 작게. "한 트랜잭션에서 반드시 맞아야 하는 것"까지만.
- 루트에는 `@Version`.
- 목록 화면은 DTO, 잦은 한 컬럼 변경은 `@Modifying` 쿼리.
- 복잡한 조회는 `JdbcClient`로. 둘은 같은 커넥션과 트랜잭션을 써요.
- `save`의 반환값을 받아요. 레코드라면 필수예요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 버전이 없으면 결과를 확인하지 않는다 (펼치기)
> ```java
> private <T> void updateWithoutVersion(DbAction.UpdateRoot<T> update) {
>     accessStrategy.update(update.entity(), update.getEntityType());          // 반환값을 안 봄
> }
>
> private <T> void updateWithVersion(DbAction.UpdateRoot<T> update) {
>     …
>     if (!accessStrategy.updateWithVersion(update.entity(), update.getEntityType(), previousVersion)) {
>         throw OptimisticLockingUtils.updateFailed(…);
>     }
> }
> ```
> `update`는 바뀐 줄이 있는지를 돌려주지만, 버전이 없을 때는 아무도 보지 않아요. 5.5의 "성공한 척"이 여기서 나와요.
>
> 📁 `org/springframework/data/jdbc/core/JdbcAggregateChangeExecutionContext.java`

> [!info]- 🔬 소스 코드로 확인 2 — 단일 쿼리 로딩의 조건 (펼치기)
> ```java
> for (PersistentPropertyPath<RelationalPersistentProperty> path : …findPersistentPropertyPaths(entityType, __ -> true)) {
>     RelationalPersistentProperty property = path.getLeafProperty();
>     if (property.isEntity()) {
>         // single references are currently not supported
>         if (!(property.isMap() || property.isCollectionLike())) return false;
>         // embedded entities are currently not supported
>         if (property.isEmbedded()) return false;
>         // nested references are currently not supported
>         if (path.getLength() > 1) return false;
>     }
> }
> return true;
> ```
> 하나라도 걸리면 로그도 없이 여러 번 나눠 읽는 방식으로 돌아가요. 또 이 기능을 쓸지는 `DataAccessStrategyFactory.create()`에서 **시작할 때 한 번** 정해요. 앱이 뜬 뒤에 켜면 아무 일도 일어나지 않아요(직접 겪었어요). 그래서 5.4에서 `BeanPostProcessor`로 일찍 켰어요.
>
> 📁 `…/jdbc/core/convert/SingleQueryFallbackDataAccessStrategy.java`, `DataAccessStrategyFactory.java`

> [!info]- 🔬 실행으로 확인 3 — 지울 때는 루트를 먼저 잠근다 (펼치기)
> ```text
> SELECT orders.id FROM orders WHERE orders.id = ? FOR UPDATE OF orders
> DELETE FROM order_item WHERE order_item.order_id = ?
> DELETE FROM orders WHERE orders.id = ?
> ```
> 항목부터 지워야 외래 키에 안 걸려요. 그런데 항목을 지우는 사이에 다른 트랜잭션이 항목을 새로 넣으면 마지막 줄이 실패해요. 그래서 **루트를 먼저 잠가요**. 덩어리의 문은 루트 하나라는 규칙이 SQL에도 드러나요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Data JDBC 1.0 (2018) | 첫 버전 | 애그리거트 중심의 단순한 매핑 |
> | 3.2 | 단일 쿼리 로딩 | 덩어리 조회의 N+1 해결책 |
> | 4.0 | AOT 리포지토리 | 쿼리 메서드를 빌드 때 생성 ([[10-09_AOT_리포지토리\|10-09]]) |
> | 4.1 | `upsert` | 한 문장으로 있으면 고치고 없으면 넣기 |

- **왜 변경 감지를 뺐을까?** 만들 때부터 "JPA를 쓰기 싫은 사람을 위한 JPA"가 아니라 **더 단순한 모델**을 목표로 했어요. 기억하는 것이 없으면 헷갈릴 것도 없어요. 그 대가인 "전부 지우고 다시 넣기"는 덩어리가 작으면 싸다는 계산이에요.
- **리액티브 형제**인 Spring Data R2DBC는 더 단순해서 목록 매핑도 없어요([[10-14_Spring_Data_R2DBC|10-14]]).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 캐시, 변경 감지, 지연 로딩, 쓰기 지연이 **없어요**. 부르면 바로 SQL이에요.
> - 덩어리 안은 `@MappedCollection`, 덩어리 사이는 `AggregateReference`.
> - `save` = 루트 `update` + 항목 전부 `delete` + 전부 `insert`.
> - 여러 덩어리를 읽으면 N+1. DTO나 단일 쿼리 로딩으로.
> - 할당 ID는 `insert`나 `upsert`로. `save`는 조용히 실패해요.
> - 루트에 `@Version`은 기본.
> - 🔑 **한 문장 암기**: "**묶음째 읽고 묶음째 쓴다. 그러니 묶음은 작게.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[08-02_JdbcTemplate과_JdbcClient|08-02 JdbcTemplate과 JdbcClient]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리]], [[09-15_락과_동시성|09-15 락]]
- 이 장을 기반으로 하는 개념: [[10-14_Spring_Data_R2DBC|10-14 Spring Data R2DBC]] → [[19-02_DDD와_스프링|19-02 도메인 주도 설계]]

---

## 11. 🏋️ 연습 문제

**문제 1. (SQL 예측)** 5.1의 `Order`에 항목이 4개 있어요. 아래 코드에서 `order_item`에 나가는 SQL을 적어 보세요.

```java
Order order = orders.findById(1L).orElseThrow();
order.items.remove(0);
orders.save(order);
orders.save(order);
```

> [!success]- 정답과 해설
> `SELECT` 1번, 첫 `save`에서 `DELETE … WHERE order_id=?` 1번과 `INSERT` 3개(배치 1번), 두 번째 `save`에서 **똑같이 한 번 더**예요. 바뀐 게 없다는 걸 모르니까요. 줄 번호(`line_no`)는 목록 순서대로 0부터 다시 매겨져요.

**문제 2. (모델링)** 쇼핑몰의 `Product`, `ProductOption`(상품당 최대 20개), `Review`(상품당 수만 개), `Category`를 덩어리로 나눠 보세요.

> [!success]- 정답과 해설
> `Product` + `ProductOption`이 한 덩어리예요. 개수가 정해져 있고 상품 없이는 뜻이 없어요. `Review`는 끝없이 늘고 따로 등록되니 자기 덩어리로 두고 상품 번호만 가져요. `Category`도 따로예요. 다만 옵션마다 재고가 초 단위로 바뀐다면 재고를 `Product` 덩어리에 넣으면 안 돼요. 상품 설명을 고치는 `save`가 재고를 옛 값으로 덮어쓸 수 있으니 `Stock`을 떼어 내요.

**문제 3. (설계 선택)** 새 서비스의 팀원 넷 중 셋이 JPA를 처음 써요. 테이블은 15개, 통계 화면이 많아요. JPA와 Spring Data JDBC 가운데 무엇을 고를까요?

> [!success]- 정답과 해설
> Spring Data JDBC에 `JdbcClient`를 곁들이는 조합이 잘 맞아요. 쓰기는 덩어리 단위로 단순하고, 통계는 어차피 SQL로 써요. 배울 규칙이 적어 실수도 적어요. 반대로 상속 구조나 깊은 연관이 많고 화면마다 다른 그래프를 다뤄야 하면 JPA의 기능이 필요해져요. 팀에 JPA에 밝은 사람이 있고 이미 다른 서비스가 JPA라면 **통일의 이득**도 따져요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Data JDBC와 JPA의 가장 큰 차이는 무엇인가요?
> 영속성 컨텍스트의 유무입니다. JPA는 엔티티의 상태를 추적해 변경 감지와 지연 로딩, 쓰기 지연을 제공합니다. Spring Data JDBC는 상태를 추적하지 않으므로 save를 호출할 때 즉시 SQL이 실행되고, 조회할 때 애그리거트 전체를 바로 읽습니다. 동작이 단순해 예측하기 쉬운 대신 애그리거트를 작게 설계해야 합니다.

> [!question]- Q. Spring Data JDBC에서 컬렉션을 가진 엔티티를 수정하면 어떤 SQL이 실행되나요?
> 루트 테이블을 update하고, 하위 테이블의 행을 모두 delete한 뒤 현재 컬렉션을 다시 insert합니다. 이전 상태를 기억하지 않아 무엇이 바뀌었는지 알 수 없기 때문입니다. 하위 항목이 많거나 자주 수정되면 별도의 애그리거트로 분리하거나 전용 update 쿼리를 사용합니다.
> ↳ **꼬리 질문**: 동시에 수정하면 어떻게 되나요? → 나중에 저장한 쪽이 전체를 덮어쓰므로 변경이 유실됩니다. 루트에 `@Version`을 두어 충돌을 감지합니다.

> [!question]- Q. `AggregateReference`는 왜 사용하나요?
> 서로 다른 애그리거트를 객체가 아니라 식별자로 참조하기 위해서입니다. 이렇게 하면 한 애그리거트를 저장하거나 조회할 때 다른 애그리거트가 딸려 오지 않고, 트랜잭션과 일관성의 경계가 분명해집니다. 필요한 경우 해당 리포지토리에서 식별자로 따로 조회합니다.

---

## ✅ 셀프 체크

- [ ] JPA에는 있고 여기에는 없는 것 네 가지를 말할 수 있다
- [ ] `save` 한 번의 SQL을 순서대로 적을 수 있다
- [ ] 덩어리의 경계를 정하는 기준을 설명할 수 있다
- [ ] 할당 ID에서 `save` 대신 무엇을 쓸지 안다
- [ ] N+1을 피하는 두 방법을 말할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-jdbc` 4.2.1 — `JdbcAggregateChangeExecutionContext`, `SingleQueryFallbackDataAccessStrategy`, `DataAccessStrategyFactory`, `JdbcAggregateOperations` · `spring-data-relational` 4.2.1 — `RelationalMappingContext`
- 실행 확인: `Ch110`(저장·조회·수정·삭제·upsert의 SQL), `Ch110b`(콜백, 변환기, 단일 쿼리 로딩 시간, 항목 1,000개 저장 시간) — PostgreSQL 16. `Persistable`과 연습 문제의 코드는 실행하지 않았어요

---

⬅️ 이전: [[10-09_AOT_리포지토리|10-09 AOT 리포지토리]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-11_Spring_Data_Redis|10-11 Spring Data Redis]]
