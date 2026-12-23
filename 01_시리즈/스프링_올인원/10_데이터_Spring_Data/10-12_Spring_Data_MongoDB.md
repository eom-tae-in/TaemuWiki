---
id: "10-12"
title: "Spring Data MongoDB"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data MongoDB 5.2.1 · 드라이버 5.13 · MongoDB 서버 9.0.9 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-12. Spring Data MongoDB

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 문서 DB를 스프링으로 다루려면?
>
> 이 장을 마치면,
> - 함께 넣을지 따로 둘지(**임베드와 참조**)를 기준을 갖고 정할 수 있어요
> - `MongoRepository`와 `MongoTemplate`을 **역할에 맞게** 나눠 쓸 수 있어요
> - `$push`, `$inc` 같은 **부분 수정**과 집계 파이프라인을 쓸 수 있어요
> - 인덱스가 **자동으로 안 생기는 이유**와 만드는 법을 알아요
> - `@Transactional`이 **조용히 무시되는** 함정을 피할 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리]], [[10-10_Spring_Data_JDBC|10-10 애그리거트]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: MongoDB는 주문과 항목을 테이블로 쪼개지 않고 **JSON 문서 한 장**에 담아요. 한 장을 읽고 쓰는 일은 단순하고 안전해요. 여러 장에 걸친 일(조인, 트랜잭션)은 할 수는 있지만 공짜가 아니에요. 그래서 "**무엇을 한 장에 담을까**"가 설계의 거의 전부예요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **MongoDB** — 10-10의 애그리거트를 기억하나요? 문서 DB에서는 그 덩어리가 그대로 저장 단위가 돼요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 관계형 DB로 치면 | 쉬운 뜻 |
|---|---|---|
| **문서(Document)** | 행 | JSON 비슷한 데이터 한 장 (BSON) |
| **컬렉션(Collection)** | 테이블 | 문서를 모아 둔 곳. 문서마다 모양이 달라도 돼요 |
| **임베드(Embed)** | | 관련 데이터를 문서 **안에** 넣기 |
| **참조(Reference)** | 외래 키 | 다른 문서의 번호만 적기 |
| **집계 파이프라인** | `group by`, `join` | 문서를 여러 단계로 흘려보내며 가공하기 |
| **레플리카 셋** | 복제 구성 | 같은 데이터를 가진 서버 묶음. 트랜잭션의 조건 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 카페 상품마다 속성이 달라요. 원두는 산지와 로스팅, 텀블러는 용량과 색, 기프트카드는 유효기간이 있어요.

```text
product(id, name, price, origin, roast, capacity, color, expires_at, …)     ← 대부분 null
product_attribute(product_id, key, value)                                   ← 값이 전부 문자열, 조인 지옥
```

주문 상세 화면도 그래요. 주문, 항목, 옵션, 배송지, 쿠폰을 테이블 다섯 개로 쪼개 저장하고, 볼 때마다 다시 조립해요. 화면에서는 늘 **한 덩어리**로 보는데 말이에요.

**해결 아이디어**: 쪼개지 말고 **보는 모양 그대로** 저장해요. 원두 문서에는 산지가, 텀블러 문서에는 용량이 있으면 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 관계형 DB는 **부품별 서랍장**이에요. 컵은 컵 서랍, 뚜껑은 뚜껑 서랍에 있고, 주문이 오면 꺼내 조립해요. MongoDB는 **주문별 쟁반 보관함**이에요. 쟁반 하나를 꺼내면 전부 올려져 있어요.
>
> - **임베드** = 쟁반 위에 같이 올리기
> - **참조** = 쟁반에 "단골 카드 7번 참고"라고 쪽지 붙이기
> - **집계 파이프라인** = 쟁반들을 컨베이어에 올려 거르고, 펼치고, 메뉴별로 모으기
> - **인덱스** = 보관함 앞의 찾아보기 표. 없으면 쟁반을 하나씩 다 들여다봐요.
>
> **비유와 실제가 다른 점**: 쟁반에는 크기 제한이 있어요. 문서 하나는 **16MB까지**예요. 그리고 쟁반마다 복사해 둔 메뉴 이름은, 메뉴판을 고쳐도 저절로 바뀌지 않아요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 임베드할까, 참조할까

```mermaid
flowchart TB
    A{"늘 함께 읽나?"} -->|아니오| R["참조 (번호만)"]
    A -->|예| B{"개수가 정해져 있나?"}
    B -->|"끝없이 늘어남"| R
    B -->|예| C{"혼자서도 자주<br/>수정되거나 조회되나?"}
    C -->|예| R
    C -->|아니오| E["임베드"]
```

| 데이터 | 선택 | 까닭 |
|---|---|---|
| 주문의 항목 | 임베드 | 주문 없이는 뜻이 없고 개수가 적음 |
| 주문의 메뉴 이름, 가격 | 임베드(복사) | **주문 당시의 값**이 남아야 함 |
| 주문의 회원 | 참조 | 회원은 따로 살고 자주 바뀜 |
| 글의 댓글 | 참조 | 수만 개가 될 수 있음 |

### 4.2 리포지토리와 템플릿의 역할

| | `MongoRepository` | `MongoTemplate` |
|---|---|---|
| 잘하는 일 | 저장, 이름으로 찾기, 페이징 | 부분 수정, 원자적 변경, 집계, 벌크 |
| `save` | 문서를 **통째로** 바꿈 | 필드 하나만 `$set` 가능 |

MongoDB의 힘은 **부분 수정**에 있어요. 리포지토리만 쓰면 그 힘의 절반을 놓쳐요.

### 4.3 문서 한 장은 원자적이다

문서 하나를 고치는 일은 중간 상태가 보이지 않아요. 항목을 더하고 합계를 올리는 일을 `update` 하나에 담으면 트랜잭션이 필요 없어요. 여러 문서를 함께 바꿔야 할 때만 트랜잭션을 써요. 그래서 한 장에 잘 담는 것이 곧 **동시성 설계**예요.

---

## 5. 🟡 코드로 보기

### 5.1 문서 매핑 (실행 확인)

```properties
spring.mongodb.uri=mongodb://localhost:27017/cafe?replicaSet=rs0
```

Boot 4부터 접속 속성이 `spring.data.mongodb.*`가 아니라 **`spring.mongodb.*`**예요. 매핑에 관한 것(`auto-index-creation` 등)만 `spring.data.mongodb.*`에 남았어요.

```java
@Document("orders")
@CompoundIndex(def = "{'memberId': 1, 'orderedAt': -1}")
public class Order {
    @Id String id;                          // 비워 두면 ObjectId가 채워짐
    @Version Long version;
    String memberId;                        // 참조는 번호만
    String status;
    LocalDateTime orderedAt;
    List<Item> items = new ArrayList<>();   // 임베드
}
public record Item(String menu, int price, int qty) {}
```

```json
{ "_id": { "$oid": "6b2b4c6ba5a2f66aa0e54421" }, "version": 0, "memberId": "m7", "status": "NEW",
  "orderedAt": { "$date": "2026-12-23T09:00:00Z" },
  "items": [ { "menu": "라떼", "price": 4500, "qty": 1 }, { "menu": "모카", "price": 5000, "qty": 2 } ],
  "_class": "ch112.Ch112$Order" }
```

`_class`는 상속 구조에서 어느 클래스로 되살릴지 알려고 적어 두는 이름이에요.

### 5.2 리포지토리 (실행 확인)

```java
interface OrderRepository extends MongoRepository<Order, String> {
    List<Order> findByMemberIdAndStatus(String memberId, String status);
    List<Order> findByItemsMenu(String menu);                         // 배열 안쪽도 이름으로
    List<OrderSummary> findSummaryByStatus(String status);            // record OrderSummary(String id, String status)

    @Query("{ 'items.price' : { $gte : ?0 } }")
    List<Order> findExpensive(int min);

    @Update("{ $set : { status : ?1 } }")
    long findAndSetStatusByMemberId(String memberId, String status);  // 조건은 이름에서, 변경은 @Update에서
}
```

```text
findByItemsMenu      { "items.menu" : "라떼" }
findSummaryByStatus  { "status" : "NEW" }   fields: {_id=1, status=1}      ← 필요한 필드만
```

항목으로 주문을 찾는 데 **조인이 없어요**. 배열 안을 바로 뒤져요.

### 5.3 부분 수정 — `MongoTemplate`의 진짜 쓸모 (실행 확인)

```java
UpdateResult result = mongoTemplate.updateFirst(
    query(where("id").is(orderId).and("status").is("NEW")),                    // 조건도 함께
    new Update().push("items", new Item("쿠키", 2000, 1)).set("memo", "얼음 적게").inc("version", 1),
    Order.class);
if (result.getModifiedCount() == 0) throw new OrderAlreadyStartedException();
```

```text
{ "$push" : { "items" : {…} }, "$set" : { "memo" : "얼음 적게" }, "$inc" : { "version" : 1 } }
```

읽지 않고 고쳤어요. "아직 `NEW`일 때만"이라는 조건을 같은 명령에 넣어서 끼어들 틈도 없어요. 작업 하나를 **집어 가는** 일은 `findAndModify`가 딱 맞아요.

```java
Order mine = mongoTemplate.findAndModify(
    query(where("status").is("NEW")).with(Sort.by("orderedAt")),     // 가장 오래된 것 하나를
    new Update().set("status", "MAKING"),                            // 내 것으로 표시하고
    options().returnNew(true), Order.class);                         // 바뀐 뒤의 모습을 받음
```

`@Version`이 있는 문서면 스프링이 `$inc: {version: 1}`을 **알아서** 넣어 줘요. 그래서 옛 객체를 통째로 `save`하려던 쪽은 `OptimisticLockingFailureException`을 받았어요.

### 5.4 집계 파이프라인 (실행 확인)

메뉴별 판매량을 구해요. 단계마다 문서가 어떻게 변하는지 따라가 봐요.

```java
@Aggregation({
    "{ $unwind : '$items' }",                                                     // 항목마다 한 장으로 펼침
    "{ $group : { _id : '$items.menu', qty : { $sum : '$items.qty' }, " +
        "amount : { $sum : { $multiply : ['$items.price', '$items.qty'] } } } }",  // 메뉴별로 모음
    "{ $sort : { qty : -1 } }" })
List<MenuSales> sales();                                      // record MenuSales(@Id String menu, long qty, long amount)
```

```text
[라떼 4개 18,000원, 모카 2개 10,000원, 쿠키 2개 4,000원]
```

조건이 실행할 때 정해지면 템플릿으로 조립해요. `$match`는 **맨 앞에** 둬야 인덱스를 쓰고 뒤 단계의 일이 줄어요.

```java
newAggregation(Order.class, match(where("status").is("DONE")), unwind("items"),
    group("items.menu").sum("items.qty").as("qty"), sort(DESC, "qty"), limit(3));
```

### 5.5 인덱스 — 애노테이션만으로는 안 생긴다 (실행 확인)

5.1에 `@CompoundIndex`를 붙였는데 확인해 보니 `_id` 인덱스뿐이었어요. `spring.data.mongodb.auto-index-creation`의 기본이 **꺼짐**이기 때문이에요. 20만 건에서 "이 회원의 최근 로그 5개"를 찾아봤어요.

| | 걸린 시간 | 들여다본 문서 | 방법 |
|---|---|---|---|
| 인덱스 없음 | 74.6 ms | 200,000 | `COLLSCAN` + `SORT` |
| `{memberId: 1, at: -1}` | **2.2 ms** | **5** | `IXSCAN` |

작은 서비스라면 자동 생성을 켜도 되지만, 운영에서는 배포할 때 만드는 편이 안전해요. 큰 컬렉션의 인덱스를 앱 시작 중에 만들면 시작이 하염없이 길어져요.

```java
mongoTemplate.indexOps(Order.class).createIndex(
    new CompoundIndexDefinition(new org.bson.Document("memberId", 1).append("orderedAt", -1)).named("member_recent"));
```

### 5.6 트랜잭션 (실행 확인)

```java
@Bean
MongoTransactionManager transactionManager(MongoDatabaseFactory factory) {   // 이 빈이 있어야 함
    return new MongoTransactionManager(factory);
}
```

```java
@Transactional
public void transfer() { template.insert(a); template.insert(b); throw new IllegalStateException(); }
```

| | 롤백 뒤 남은 문서 |
|---|---|
| 트랜잭션 매니저 빈 **없음** | **2개** 😱 |
| 있음 | 0개 |

빈이 없을 때 오류도 경고도 없었어요. 애노테이션이 **아무 일도 안 한 것**이에요. 서버도 레플리카 셋이어야 해요. 개발용으로는 한 대짜리 레플리카 셋이면 충분해요.

> [!example] 🧪 직접 해보기
> 1. `logging.level.org.springframework.data.mongodb.core.MongoTemplate=debug`를 켜고 `save`와 `updateFirst`의 로그를 비교해 보세요.
> 2. MongoDB 셸에서 `db.orders.find({...}).explain("executionStats")`를 실행해 `totalDocsExamined`를 보세요.
> 3. 지금 쓰는 테이블 다섯 개를 문서로 바꾼다면 몇 장이 될까요? 4.1의 그림으로 정해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "스키마가 없으니 설계도 필요 없다"
> ✅ 스키마가 **코드로 옮겨 왔을 뿐**이에요. 필드 없는 옛 문서가 섞여 있어도 DB는 말해 주지 않아요. 오히려 읽는 방식을 먼저 정해야 해서 설계가 더 중요해요.

> [!failure] ❌ 오해 2: "MongoDB는 트랜잭션이 안 된다"
> ✅ 여러 문서 트랜잭션을 지원해요. 다만 자주 필요하다면 문서를 잘못 나눈 신호일 수 있어요. 한 장이면 트랜잭션 없이도 원자적이에요.

> [!failure] ❌ 오해 3: "`@DBRef`는 JPA의 연관관계와 같다"
> ✅ 조인이 아니라 **따로 조회**예요. 글 3개를 읽자 작성자 조회가 3번 더 나갔어요(실행 확인). 번호만 저장하고 필요할 때 `findAllById`로 한 번에 가져오는 편이 낫습니다. 게으르게 읽는 `@DocumentReference(lazy = true)`도 건드리는 순간 하나씩 나가요.

> [!failure] ❌ 오해 4: "관계형 DB보다 빠르다"
> ✅ 한 덩어리를 통째로 읽는 일에는 유리해요. 여러 조건으로 묶고 합치는 보고서에는 관계형이 편하고 빠를 때가 많아요. PostgreSQL의 `jsonb`로 충분한 경우도 많고요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `@Transactional`이 조용히 무시된다
> **증상**: 예외가 났는데 앞의 저장이 남아 있어요(5.6).
> **원인**: Boot는 MongoDB용 트랜잭션 매니저를 **자동으로 만들지 않고**, 매니저가 하나도 없으면 `@Transactional` 처리 자체를 켜지 않아요.
> **해결**: `MongoTransactionManager` 빈을 등록해요. JPA와 함께 쓰는 프로젝트라면 이름을 나누고 `@Transactional("mongoTransactionManager")`로 골라요([[08-12_멀티_데이터소스와_읽기쓰기_분리|08-12]]).

> [!warning] ⚠️ 함정 2: 끝없이 자라는 배열
> **증상**: 처음엔 빠르다가 점점 느려지고, 언젠가 16MB 제한에 걸려요.
> **원인**: 로그, 댓글, 조회 기록을 부모 문서의 배열에 `$push`했어요. 하나를 더해도 문서 전체를 다시 다뤄요.
> **해결**: 따로 된 컬렉션으로 빼요. 화면에 필요한 "최근 5개"만 `$slice`로 잘라 임베드하는 방법도 있어요.

> [!warning] ⚠️ 함정 3: `save`가 남의 수정을 덮는다
> **증상**: 두 사람이 서로 다른 필드를 고쳤는데 한쪽이 사라져요.
> **원인**: `save`는 문서를 통째로 바꿔요.
> **해결**: 한두 필드는 `Update`로. 통째로 저장할 문서에는 `@Version`을 둬요.

> [!warning] ⚠️ 함정 4: UUID를 저장하니 예외
> **증상**: `The uuidRepresentation has not been specified, so the UUID cannot be encoded.`
> **원인**: Spring Data MongoDB 5.0부터 UUID 저장 형식의 기본값이 없어졌어요.
> **해결**: `spring.mongodb.representation.uuid=standard`. 이미 데이터가 있으면 **예전 형식**을 먼저 확인해요. 잘못 고르면 같은 UUID를 못 찾아요.

> [!warning] ⚠️ 함정 5: 돈이 문자열로 정렬된다
> **증상**: 업그레이드 전후로 `BigDecimal` 값의 모양이 달라요.
> **원인**: 예전에는 문자열로, 5.0부터는 `Decimal128` 숫자로 저장해요(5.2에서 `{"$numberDecimal": "1234.50"}` 확인). 섞이면 크기 비교와 합계가 틀려요.
> **해결**: 옛 데이터를 옮기거나 `spring.data.mongodb.representation.big-decimal`로 옛 형식을 유지해요.

> [!warning] ⚠️ 함정 6: 시간이 9시간 어긋나 보인다
> **증상**: 셸에서 보면 09:00이 00:00이에요.
> **원인**: `LocalDateTime`은 서버의 시간대를 기준으로 **UTC로 바꿔** 저장해요. 서울 시간대에서 09:00을 저장하니 `00:00Z`였고, 읽으면 다시 09:00이었어요. 서버마다 시간대가 다르면 진짜로 어긋나요.
> **해결**: 모든 서버의 시간대를 맞추거나, 시점은 `Instant`로 저장해요.

**베스트 프랙티스 정리**
- 화면이 **읽는 모양**에서 문서 설계를 시작해요.
- 문서에 `schemaVersion` 같은 번호를 두면 나중에 모양을 바꾸기 쉬워요.
- 목록은 필요한 필드만(프로젝션), 많은 저장은 `insertAll`이나 벌크로.
- 인덱스는 "같은 값 → 정렬 → 범위" 순서로 필드를 놓아요.
- 테스트는 진짜 MongoDB로 해요([[11-08_Testcontainers|11-08]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `@Version`이 있는 `save` (펼치기)
> ```java
> private <T> T doSaveVersioned(AdaptibleEntity<T> source, String collectionName) {
>     if (source.isNew()) {
>         return (T) doInsert(collectionName, source.getBean());
>     }
>     Query query = source.getQueryForVersion();                  // { _id : …, version : 옛 번호 }
>     T toSave = source.incrementVersion();
>     …
>     UpdateResult result = doUpdate(collectionName, query, update, toSave.getClass(), false, false);
>     if (result.getModifiedCount() == 0) {
>         throw new OptimisticLockingFailureException(…);
>     }
> ```
> JPA의 낙관적 락과 똑같은 원리예요. **조건에 옛 번호를 넣고** 바뀐 문서 수를 봐요. 버전이 없는 문서의 `save`는 이 확인 없이 덮어써요.
>
> 📁 `org/springframework/data/mongodb/core/MongoTemplate.java`

> [!info]- 🔬 소스 코드로 확인 2 — 트랜잭션은 세션에 묶인다 (펼치기)
> ```java
> MongoResourceHolder resourceHolder =
>         (MongoResourceHolder) TransactionSynchronizationManager.getResource(dbFactory);
> if (resourceHolder != null && (resourceHolder.hasSession() || resourceHolder.isSynchronizedWithTransaction())) {
>     …
>     return resourceHolder.getSession();
> }
> if (SessionSynchronization.ON_ACTUAL_TRANSACTION.equals(sessionSynchronization)) {
>     return null;                                   // 트랜잭션이 없으면 세션 없이 그냥 실행
> }
> ```
> 08-06에서 본 `TransactionSynchronizationManager`가 여기에도 있어요. 커넥션 대신 **`ClientSession`**을 스레드에 묶는 것만 달라요. 매니저가 없으면 마지막 `return null`로 가서 명령마다 따로 저장돼요.
>
> 📁 `org/springframework/data/mongodb/MongoDatabaseUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — Boot가 `@Transactional`을 켜는 조건 (펼치기)
> `TransactionAutoConfiguration` 안의 설정 클래스에 이런 조건이 붙어 있어요(4.2.1 클래스 파일에서 확인).
> ```java
> @Configuration(proxyBeanMethods = false)
> @ConditionalOnBean(TransactionManager.class)                                   // 매니저가 있어야
> @ConditionalOnMissingBean(AbstractTransactionManagementConfiguration.class)
> static class EnableTransactionManagementConfiguration { … }                    // @EnableTransactionManagement
> ```
> JPA나 JDBC 스타터는 매니저를 만들어 주니 저절로 켜져요. MongoDB만 쓰는 앱은 아무도 만들지 않아 통째로 꺼져요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | MongoDB 4.0 · Spring Data MongoDB 2.1 | 여러 문서 트랜잭션 | `MongoTransactionManager` |
> | Spring Data MongoDB 3.0 | 인덱스 자동 생성이 기본 꺼짐 | 운영에서 놀랄 일을 줄임 |
> | Spring Boot 4.0 | 접속 속성이 `spring.mongodb.*`로 | 드라이버 설정과 Spring Data 설정을 나눔 |
> | Spring Data MongoDB 5.0 | `BigDecimal`은 `Decimal128`, UUID 기본값 제거, `@VectorSearch` | 업그레이드 때 데이터 형식 점검 |
> | Spring Data MongoDB 5.1 | 여러 컬렉션을 한 요청으로 `bulkWrite` | MongoDB 8.0 이상 |

- **왜 `_class`를 적을까?** 문서에는 타입이 없는데 자바에는 있어요. `List<Payment>`에 카드와 현금이 섞여 있으면 무엇으로 되살릴지 알아야 해요. 클래스 이름을 옮기면 옛 문서를 못 읽으니 `@TypeAlias("order")`로 짧은 별명을 두면 안전해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 늘 함께 읽고, 개수가 적고, 혼자 안 바뀌면 임베드. 아니면 참조.
> - 문서 한 장의 변경은 원자적. 조건과 변경을 **한 명령**에 담아요.
> - 저장은 리포지토리, 부분 수정과 집계는 `MongoTemplate`.
> - 인덱스는 저절로 안 생겨요. `explain`으로 `IXSCAN`을 확인해요.
> - `@Transactional`에는 `MongoTransactionManager` 빈과 레플리카 셋이 필요해요.
> - UUID, `BigDecimal`, 시간대의 저장 형식을 **처음에** 정해요.
> - 🔑 **한 문장 암기**: "**함께 읽는 것을 함께 담는다. 단, 끝없이 자라는 것은 빼고.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[10-10_Spring_Data_JDBC|10-10 애그리거트]], [[08-06_Transactional_동작_원리|08-06 @Transactional 동작 원리]], [[09-15_락과_동시성|09-15 낙관적 락]]
- 이 장을 기반으로 하는 개념: [[19-05_CQRS|19-05 CQRS와 읽기 모델]], [[15-12_R2DBC와_리액티브_데이터|15-12 리액티브 데이터 접근]]

---

## 11. 🏋️ 연습 문제

**문제 1. (모델링)** 카페 앱의 "메뉴 후기"를 저장해요. 후기에는 작성자, 별점, 내용, 사진 최대 5장, "도움돼요" 누른 사람이 있어요. 무엇을 임베드하고 무엇을 뺄까요?

> [!success]- 정답과 해설
> 후기가 한 장이에요. 사진 5장은 개수가 정해져 있으니 임베드(주소만). 작성자는 번호를 저장하고, 목록에 늘 보이는 닉네임은 **복사**해 둬요. "도움돼요" 누른 사람은 끝없이 늘 수 있으니 따로 된 컬렉션에 `{reviewId, memberId}` 유니크 인덱스로 두고, 후기에는 `$inc`로 올리는 숫자만 둬요. 메뉴의 후기 목록은 메뉴 문서에 넣지 않아요.

**문제 2. (버그 찾기)** 선착순 100명 이벤트예요. 무엇이 문제일까요?

```java
Event event = eventRepository.findById(id).orElseThrow();
if (event.getCount() < 100) {
    event.setCount(event.getCount() + 1);
    eventRepository.save(event);
}
```

> [!success]- 정답과 해설
> 읽고 쓰는 사이에 다른 요청이 끼어들어 100명을 넘거나 숫자가 덜 올라가요. 조건과 증가를 한 명령에 담아요: `updateFirst(query(where("id").is(id).and("count").lt(100)), new Update().inc("count", 1), Event.class)`. `modifiedCount`가 1이면 성공, 0이면 마감이에요. 락도 트랜잭션도 필요 없어요.

**문제 3. (설계 선택)** 정산 시스템을 새로 만들어요. 거래 5종류, 월말에 가맹점·기간·상품별 합계를 뽑고, 금액이 1원도 틀리면 안 돼요. 누군가 "유연하니까 MongoDB"를 제안해요.

> [!success]- 정답과 해설
> 관계형 DB가 맞아요. 데이터 모양이 뚜렷하고, 여러 표에 걸친 제약과 트랜잭션이 중요하고, 미리 정하지 않은 기준으로 자꾸 집계해요. MongoDB로도 만들 수는 있지만 외래 키와 `check` 제약이 하던 일을 코드가 떠안아요. 거래마다 달린 부가 정보처럼 모양이 제각각인 부분만 `jsonb` 컬럼에 담으면 유연함도 챙길 수 있어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. MongoDB에서 임베드와 참조는 어떤 기준으로 선택하나요?
> 함께 조회되는지, 개수가 제한적인지, 독립적으로 변경되는지를 기준으로 합니다. 항상 함께 읽고 개수가 적으며 독립적으로 바뀌지 않으면 임베드합니다. 개수가 계속 늘거나 여러 문서가 공유하고 자주 수정되면 참조로 분리합니다. 문서 크기 제한과 배열이 커질 때의 성능 저하도 고려합니다.

> [!question]- Q. MongoDB만 사용하는 Spring Boot 애플리케이션에서 `@Transactional`이 동작하려면 무엇이 필요한가요?
> `MongoTransactionManager`를 빈으로 등록해야 하고, 서버가 레플리카 셋이나 샤드 클러스터로 구성되어 있어야 합니다. Boot는 이 매니저를 자동으로 만들지 않으며, 트랜잭션 매니저가 하나도 없으면 트랜잭션 관리 자체가 활성화되지 않아 애노테이션이 오류 없이 무시됩니다.
> ↳ **꼬리 질문**: 트랜잭션 없이 원자성을 보장하는 방법은요? → 하나의 문서에 대한 변경은 원자적이므로, 함께 바뀌는 데이터를 한 문서에 두고 조건과 변경을 하나의 update 명령으로 처리합니다.

> [!question]- Q. `MongoRepository`와 `MongoTemplate`은 어떻게 나누어 사용하나요?
> 기본적인 저장과 단순 조회, 페이징은 리포지토리로 처리합니다. 필드 단위 수정, 조건부 원자적 변경, 동적 쿼리, 집계 파이프라인처럼 MongoDB의 연산자를 활용해야 하는 작업은 템플릿을 사용하고, 필요하면 커스텀 리포지토리 프래그먼트로 감쌉니다.

---

## ✅ 셀프 체크

- [ ] 임베드와 참조를 정하는 세 가지 질문을 말할 수 있다
- [ ] 읽지 않고 고치는 `Update`를 쓸 수 있다
- [ ] 집계 파이프라인에서 `$match`를 앞에 두는 이유를 안다
- [ ] 인덱스가 쓰였는지 확인하는 방법을 안다
- [ ] `@Transactional`이 무시되는 조건을 설명할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-mongodb` 5.2.1 — `MongoTemplate`, `MongoDatabaseUtils`, `MongoMappingContext` · Boot 4.2.1의 `TransactionAutoConfiguration`과 설정 속성 메타데이터 · Spring Data 2025.1·2026.0 릴리스 노트
- 실행 확인: `Ch112`(매핑, 쿼리, 부분 수정, 집계, 형식), `Ch112b`(트랜잭션 매니저 유무, 시간대, 20만 건 인덱스, `@DBRef`) — MongoDB 9.0.9 한 대짜리 레플리카 셋
- 실행하지 않은 것: 샤딩, 벡터 검색, 여러 컬렉션 `bulkWrite`, 16MB 제한에 걸리는 상황, `@TypeAlias`와 연습 문제의 코드

---

⬅️ 이전: [[10-11_Spring_Data_Redis|10-11 Spring Data Redis]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-13_Spring_Data_Elasticsearch|10-13 Spring Data Elasticsearch]]
