---
id: "09-19"
title: "Querydsl과 동적 쿼리"
part: "09 JPA와 Hibernate"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Hibernate 7.4 · Querydsl(OpenFeign 포크) 7.8 (예제는 Boot 4.2.1 · H2 2.5 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 09-19. Querydsl과 동적 쿼리

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 검색 조건이 그때그때 달라지는 쿼리를 안전하게 만들려면?
>
> 이 장을 마치면,
> - 문자열로 JPQL을 이어 붙이는 방식의 **문제를 설명하고**, Q타입이 **무엇을 막아 주는지** 말할 수 있어요
> - Querydsl의 **원 프로젝트와 OpenFeign 포크의 차이**를 알고 의존성을 **설정할 수 있어요**
> - `where`에 `null`을 넘기는 방식으로 **동적 조건을 만들고 조립할 수 있어요**
> - DTO로 바로 조회하고, **count 쿼리를 나눠** 페이징할 수 있어요
> - Specification, jOOQ, Criteria와 비교해 **고를 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[09-12_JPQL과_쿼리|09-12 JPQL]], [[09-13_N+1_문제|09-13 N+1]] · 📌 기준 Spring Framework 7.1 · Boot 4.2 · Hibernate 7.4 · Querydsl 7.8 (확인 2026-12-23)

> **한 줄 요약**: Querydsl은 JPQL을 **자바 코드로** 쓰게 해 주는 도구예요. 엔티티마다 만들어지는 **Q타입** 덕분에 오타는 컴파일 때 잡히고, 조건이 `null`이면 `where`에서 저절로 빠져서 동적 검색이 쉬워요. 다만 원 프로젝트는 2024년 1월의 5.1.0 이후 새 버전이 없고 보안 취약점도 남아 있어서, 새로 쓴다면 **OpenFeign 포크**를 골라요.

🗺 **지금 어디쯤?** `데이터` › `09 JPA와 Hibernate` › **Querydsl과 동적 쿼리** — 09-12에서 JPQL은 문자열이라 오타가 실행할 때 드러난다고 했어요. 조건이 세 개, 네 개로 늘어나는 관리자 검색 화면에서 그 불편이 가장 커져요. 이 장은 쿼리를 코드로 바꾸는 도구를 다뤄요. 리포지토리에 붙이는 방법은 [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리]]에서 이어져요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **동적 쿼리** | 들어온 조건에 따라 `where`가 달라지는 쿼리 |
| **Q타입** | 엔티티를 보고 빌드할 때 자동으로 만드는 클래스. `Order` → `QOrder` |
| **애노테이션 프로세서(APT)** | 컴파일 중에 애노테이션을 읽어 코드를 만드는 도구 |
| **`JPAQueryFactory`** | Querydsl 쿼리의 출발점. `EntityManager`를 감쌈 |
| **`BooleanExpression`** | 참·거짓 조건 하나. `order.status.eq(PAID)` |
| **`BooleanBuilder`** | 조건을 하나씩 쌓는 그릇 |
| **프로젝션** | 엔티티 대신 필요한 값만 DTO로 꺼내기 |
| **포크(fork)** | 원 프로젝트를 복사해 따로 이어 가는 프로젝트 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 관리자 화면에 주문 검색이 생겼어요. 상태, 회원 이름, 최소·최대 금액을 **골라서** 넣을 수 있어요. JPQL로 쓰면 이렇게 돼요.

```java
String jpql = "select o from CafeOrder o join o.member m";
List<String> conditions = new ArrayList<>();
if (status != null)   conditions.add("o.status = :status");
if (hasText(member))  conditions.add("m.name like :member");
if (minTotal != null) conditions.add("o.total >= :min");
if (!conditions.isEmpty()) jpql += " where " + String.join(" and", conditions);   // 😱 "and" 뒤 공백 빠짐
TypedQuery<CafeOrder> q = em.createQuery(jpql, CafeOrder.class);
if (status != null)   q.setParameter("status", status);      // 같은 if를 한 번 더
if (hasText(member))  q.setParameter("member", "%" + member + "%");
if (minTotal != null) q.setParameter("min", minTotal);
```

공백 하나가 빠져서, **조건을 두 개 이상 넣었을 때만** 실패해요. 하나씩 눌러 본 테스트는 통과해요. 필드 이름을 바꿔도 컴파일러는 문자열 속을 모르니 알려 주지 않아요.

**해결 아이디어**: 엔티티마다 **필드 이름을 담은 클래스**를 자동으로 만들고, `where`를 문자열이 아니라 **객체로 조립**하면 돼요. 조건 객체가 없으면(`null`) 빼면 되고요. 그게 Querydsl이에요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **JPQL 문자열**은 주문을 **손글씨로** 적는 것이에요. "라떼, 얼음 적게, 샷 추가"를 흘려 쓰면 바리스타가 만들다가 "이게 뭐죠?" 해요.
> - **Querydsl**은 **체크박스가 있는 주문서**예요. 없는 메뉴는 아예 고를 수 없고, 체크하지 않은 칸은 그냥 무시돼요.
> - **Q타입**은 메뉴판을 보고 인쇄한 주문서 양식이에요. 메뉴판(엔티티)이 바뀌면 **다시 인쇄**(빌드)해야 새 칸이 생겨요.
>
> **비유와 실제가 다른 점**: 주문서가 있다고 빨리 만들어지는 건 아니에요. Querydsl은 **JPQL을 만들어 줄 뿐**이고, 실행되는 SQL과 성능은 JPQL로 썼을 때와 같아요. N+1도 그대로 생겨요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 빌드할 때와 실행할 때

```text
[빌드]   @Entity CafeOrder ──애노테이션 프로세서──▶ QCafeOrder.java (필드마다 경로 객체)

[실행]   queryFactory.selectFrom(cafeOrder).where(cafeOrder.status.eq(PAID))
              │  조건들을 트리로 모아 둠
              ▼
         "select cafeOrder from CafeOrder cafeOrder where cafeOrder.status = ?1"   ← JPQL 문자열
              │  EntityManager.createQuery(...)
              ▼
         Hibernate가 SQL로 바꿔 실행        (여기부터는 09-12와 같음)
```

값은 문자열에 끼워 넣지 않고 **항상 바인드 파라미터**(`?1`)로 넘어가요. 그래서 검색어로 SQL 인젝션을 할 수 없어요. 예외가 하나 있는데 7장 함정 1에서 봐요.

### 4.2 동적 조건의 핵심 규칙

> **`where(…)`에 넘긴 조건이 `null`이면 무시해요.**

이 규칙 하나로 조건마다 작은 메서드를 만들고 쉼표로 늘어놓을 수 있어요. 쉼표는 `and`예요. 조건이 모두 `null`이면 `where` 절이 아예 없어요. 검색에서는 편하지만 **수정·삭제에서는 사고**가 돼요(함정 2).

### 4.3 원 프로젝트와 포크

| | `com.querydsl` (원 프로젝트) | `io.github.openfeign.querydsl` (포크) |
|---|---|---|
| 마지막 버전 | 5.1.0 (2024-01) | 7.8.2 (2026-11). 8.0 알파도 나옴 |
| 기준 | JPA 2.2/3.x, Java 8 | Java 17, JPA 3.2, Hibernate 7 |
| CVE-2024-49203 (`orderBy` 인젝션) | **고쳐지지 않음** | 5.6.1 · 6.10.1부터 막음 |
| Spring Boot 4.2의 버전 관리 | 5.1.0을 관리해 줌 | 없음. **버전을 직접** 적어야 함 |
| 패키지 이름 | `com.querydsl.…` | **같음** `com.querydsl.…` |

이 장의 예제를 두 버전으로 모두 실행해 보니, `sum` 이름만 바꾸면 Hibernate 7.4에서 **결과가 모두 같았어요**. 원 프로젝트가 당장 안 돌아가는 건 아니에요. 하지만 취약점이 남아 있고 Hibernate가 바뀔 때 고쳐 줄 곳이 없으니, 새 프로젝트라면 포크를 골라요. 패키지 이름이 같아서 **둘을 함께 넣으면 안 돼요**.

---

## 5. 🟡 코드로 보기

> Spring Boot 4.2.1 + Hibernate 7.4.18 + H2 + 포크 7.8에서 실행하고 SQL 로그를 확인했어요. 회원 3명, 주문 12건이에요.

### 5.1 설정 (실행 확인)

```groovy
dependencies {
    implementation 'io.github.openfeign.querydsl:querydsl-jpa:7.8'
    annotationProcessor 'io.github.openfeign.querydsl:querydsl-apt:7.8:jpa'      // ① 분류자 :jpa
    annotationProcessor 'jakarta.persistence:jakarta.persistence-api'            // ② 프로세서도 JPA 애노테이션을 읽어야 함
}
```

```java
@Configuration
class QuerydslConfig {
    @Bean
    JPAQueryFactory jpaQueryFactory(EntityManager em) { return new JPAQueryFactory(em); }     // ③
}
```

① 원 프로젝트에서는 `:jakarta`였어요. ② 빠뜨리면 `@Entity` 클래스를 못 찾는 오류가 나요. BOM을 `annotationProcessor`에는 적용하지 않았다면 버전(`3.2.0`)도 적어요. ③ 주입되는 `EntityManager`는 스레드마다 알맞은 것으로 연결하는 프록시([[09-02_JPA_아키텍처|09-02]])라 싱글턴으로 둬도 안전해요.

`./gradlew compileJava`를 돌리면 `build/generated/sources/annotationProcessor/java/main`에 `QCafeOrder.java`가 생겨요. 자동으로 만들어지는 파일이니 git에 올리지 않아요.

### 5.2 기본 조회 (실행 확인)

```java
import static com.springcafe.order.QCafeOrder.cafeOrder;       // 정적 임포트로 짧게

List<CafeOrder> result = queryFactory
        .selectFrom(cafeOrder)
        .where(cafeOrder.status.eq(OrderStatus.PAID), cafeOrder.total.goe(6000))    // 쉼표 = and
        .orderBy(cafeOrder.total.desc(), cafeOrder.id.asc())
        .limit(3)
        .fetch();
// SQL  select … from orders o1_0 where o1_0.status=? and o1_0.total>=?
//      order by o1_0.total desc,o1_0.id fetch first ? rows only
```

| 가져오기 | 결과 |
|---|---|
| `fetch()` | 리스트. 없으면 빈 리스트 |
| `fetchOne()` | 하나. 없으면 `null`, **둘 이상이면 `NonUniqueResultException`** |
| `fetchFirst()` | 첫 행 하나 (`limit 1`) |

### 5.3 동적 조건 — 작은 메서드로 쪼개기 (실행 확인)

```java
public List<OrderRow> search(OrderSearch c) {
    return queryFactory
            .select(new QOrderRow(cafeOrder.id, cafeOrder.member.name, cafeOrder.total))
            .from(cafeOrder)
            .where(statusEq(c.status()), memberContains(c.member()), totalBetween(c.min(), c.max()))
            .orderBy(cafeOrder.id.desc())
            .fetch();
}

private BooleanExpression statusEq(@Nullable OrderStatus s) {
    return s == null ? null : cafeOrder.status.eq(s);
}
private BooleanExpression memberContains(@Nullable String name) {
    return StringUtils.hasText(name) ? cafeOrder.member.name.contains(name) : null;
}
private BooleanExpression totalBetween(@Nullable Integer min, @Nullable Integer max) {
    if (min == null && max == null) return null;
    if (min == null) return cafeOrder.total.loe(max);
    return max == null ? cafeOrder.total.goe(min) : cafeOrder.total.between(min, max);
}
```

| 넘긴 조건 | 만들어진 `where` |
|---|---|
| 없음 | (없음) |
| 상태, 이름, 최대 금액 | `o1_0.status=? and m1_0.name like ? escape '!' and o1_0.total<=?` |
| 네 개 모두 | `… and o1_0.total between ? and ?` |

조건 메서드는 다른 쿼리에서도 다시 쓸 수 있고, 이름이 붙어 읽기 쉬워요. `memberContains`가 알아서 `%`를 붙이고 검색어 속 `%`나 `_`는 `!`로 이스케이프해 줘요.

조건을 `or`로 묶거나 반복문에서 쌓을 때는 `BooleanBuilder`를 써요.

```java
BooleanBuilder keyword = new BooleanBuilder();
for (String word : words) keyword.or(menu.name.contains(word));      // 단어마다 or
queryFactory.selectFrom(menu).where(statusEq(status), keyword).fetch();
```

`BooleanBuilder`의 `and(null)`, `or(null)`은 무시돼요. 반면 `statusEq(null).and(…)`처럼 **`null`인 조건에서 시작하면** `NullPointerException`이에요.

### 5.4 DTO로 바로 받기 (실행 확인)

```java
public record OrderRow(Long id, String member, int total) {
    @QueryProjection                       // ① 생성자에 붙이면 QOrderRow가 생김
    public OrderRow {}
}
```

| 방법 | 장점 | 단점 |
|---|---|---|
| `new QOrderRow(…)` (`@QueryProjection`) | 개수와 타입을 **컴파일 때** 확인 | DTO가 Querydsl을 알게 됨 |
| `Projections.constructor(OrderRow.class, …)` | DTO가 깨끗함 | 순서·타입이 틀리면 **실행할 때** 오류 |
| `Projections.fields(…)` | 필드 이름으로 채움 | 별칭을 맞춰야 함 |

집계처럼 이름이 없는 식을 `Projections.fields`에 넣을 때는 별칭이 꼭 필요해요. `total.sumAggregate()`만 넣으면 `IllegalArgumentException: Unsupported expression sum(…)`이고, `.as("total")`을 붙이면 돼요. DTO 클래스와 생성자는 **`public`** 이어야 해요. 패키지 전용 record를 썼더니 `IllegalAccessException`이 났어요.

### 5.5 조인, 집계, 서브쿼리 (실행 확인)

```java
// 페치 조인 — N+1을 막는 방법은 09-13과 같아요
queryFactory.selectFrom(cafeOrder).join(cafeOrder.member).fetchJoin().where(cafeOrder.id.eq(1L)).fetchOne();

// 메뉴별 판매량
queryFactory.select(menu.name, orderItem.quantity.sumLong(), orderItem.quantity.multiply(menu.price).sumLong())
        .from(orderItem).join(orderItem.menu, menu)
        .groupBy(menu.name)
        .having(orderItem.quantity.sumLong().gt(3))
        .orderBy(orderItem.quantity.sumLong().desc())
        .fetch();                                     // [[모카, 18, 81000], [라떼, 12, 48000], [아메리카노, 9, 45000]]

// 아메리카노가 든 주문
queryFactory.select(cafeOrder.id).from(cafeOrder)
        .where(JPAExpressions.selectOne().from(orderItem)
                .where(orderItem.order.eq(cafeOrder), orderItem.menu.name.eq("아메리카노")).exists())
        .fetch();                                     // [2, 6, 10]
```

> [!note] 📎 포크 7.x에서는 `sum()`이 없어요
> 5.x 예제를 옮기면 `qty.sum()`에서 컴파일 오류가 나요. 정수 합은 `Long`으로 나오는 게 JPA 규칙이라, 포크는 `sumLong()`, `sumDouble()`, `sumBigDecimal()`로 나누고 원래 타입 그대로 쓰는 `sumAggregate()`를 뒀어요.

DB 전용 함수나 윈도 함수는 템플릿으로 끼워 넣어요.

```java
Expressions.numberTemplate(Long.class, "row_number() over(partition by {0} order by {1} desc)",
        cafeOrder.member.id, cafeOrder.total)
// SQL  row_number() over(partition by o1_0.member_id order by o1_0.total desc)
```

### 5.6 실무 예제 — 페이징과 count 분리 (실행 확인)

```java
public Page<OrderRow> searchPage(OrderSearch c, Pageable pageable) {
    List<OrderRow> content = queryFactory
            .select(new QOrderRow(cafeOrder.id, member.name, cafeOrder.total))
            .from(cafeOrder)
            .join(cafeOrder.member, member)                                       // ① 화면에 이름이 필요
            .where(statusEq(c.status()))
            .orderBy(cafeOrder.id.desc())
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();

    JPAQuery<Long> count = queryFactory                                           // ② 아직 실행 안 함
            .select(cafeOrder.count())
            .from(cafeOrder)                                                      // 조인이 필요 없음
            .where(statusEq(c.status()));

    return PageableExecutionUtils.getPage(content, pageable, count::fetchOne);    // ③
}
```

① 내용 쿼리에는 조인이 필요하지만, ② 개수를 세는 데 회원 이름은 필요 없어요. 조인이 많은 목록일수록 차이가 커요. 단, 이름으로 **검색하는 조건**이 있으면 count에도 조인이 있어야 해요. ③ 스프링 데이터의 `PageableExecutionUtils`는 **셀 필요가 없으면 count를 부르지 않아요**.

| 요청 | 나간 SQL |
|---|---|
| 첫 페이지, 3건 꽉 참 (전체 6건) | 내용 + count |
| 마지막 페이지, 4건짜리 페이지에 2건만 | **내용만** — 전체가 6건임을 계산으로 앎 |

예전 글의 `fetchResults()`와 `fetchCount()`는 쓰지 않아요. 복잡한 `groupBy`에서 개수를 정확히 만들 수 없어 deprecated됐어요. 위처럼 count를 직접 써요.

> [!example] 🧪 직접 해보기
> 1. 엔티티의 필드 이름을 바꾸고 다시 빌드해 보세요. 어느 쿼리를 고쳐야 하는지 컴파일러가 모두 짚어 줘요.
> 2. 쿼리 객체에 `toString()`을 불러 만들어진 JPQL을 출력해 보세요. `where cafeOrder.member.name like ?1 escape '!'`처럼 나와요.
> 3. 5.3의 `totalBetween`에 `min > max`를 넣으면 어떤 결과인가요? 어디서 막는 게 좋을까요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Querydsl로 바꾸면 빨라진다"
> **왜 그렇게 생각하기 쉬울까?** 성능 개선 글에 함께 자주 나와요.
> ✅ **사실**: 만들어지는 건 똑같은 JPQL이에요. 빨라졌다면 그건 DTO 조회나 count 분리처럼 **쿼리를 바꾼** 덕분이에요.

> [!failure] ❌ 오해 2: "컴파일되면 실행도 된다"
> **왜 그렇게 생각하기 쉬울까?** 타입 안전하다고 하니까요.
> ✅ **사실**: 필드 이름과 타입만 보장돼요. `groupBy`에 빠진 컬럼, `Projections`의 순서, 템플릿 문자열은 **실행해야** 드러나요. 쿼리마다 실제 DB로 도는 테스트가 하나씩 필요해요([[11-07_데이터_계층_테스트|11-07]]).

> [!failure] ❌ 오해 3: "모든 쿼리를 Querydsl로 통일해야 한다"
> **왜 그렇게 생각하기 쉬울까?** 방법이 하나면 일관돼 보여요.
> ✅ **사실**: `findByStatus`나 고정된 JPQL 한 줄은 리포지토리 메서드가 더 짧고 읽기 쉬워요. Querydsl은 **조건이 변하거나 조인·집계가 긴** 쿼리에 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 정렬 필드를 요청에서 그대로 받기
> **증상**: `?sort=price`를 받아 `new PathBuilder<>(Menu.class, "menu").getString(sort)`로 정렬했어요. 그런데 `sort`에 `price desc, menu.name`이나 서브쿼리를 넣어도 실행돼요.
> **원인**: 경로 이름은 바인드 파라미터가 아니라 **JPQL 문장의 일부**가 돼요(CVE-2024-49203). 5.1.0에서는 `(select max(m.name) from Menu m)`까지 실행됐고, 포크 7.8은 `IllegalStateException: Unsafe due to CVE-2024-49203`으로 막았어요(실행 확인).
> **해결**: 포크를 쓰고, **허용한 이름만** 받아요. 7.8에서도 `Expressions.stringPath`나 템플릿으로 만든 식은 검사하지 않았어요.
> ```java
> private OrderSpecifier<?> sortBy(String sort) {
>     return switch (sort) {
>         case "price" -> menu.price.asc();
>         case "name"  -> menu.name.asc();
>         default      -> menu.id.desc();          // 모르는 값은 기본 정렬
>     };
> }
> ```

> [!warning] ⚠️ 함정 2: 조건이 모두 `null`인 수정·삭제
> **증상**: 주문 상태를 바꾸는 기능이 **주문 전체**를 바꿨어요.
> **원인**: `queryFactory.update(cafeOrder).set(…).where(statusEq(null)).execute()`는 `where` 없는 UPDATE예요. 12건이 모두 바뀌었어요(실행 확인).
> **해결**: 수정·삭제의 조건에는 `null`을 돌려주는 메서드를 쓰지 않아요. 필수 값은 `Objects.requireNonNull`로 확인해요. 벌크 연산이라 뒤에 `em.clear()`도 필요해요([[09-18_대량_처리_성능|09-18]]).

> [!warning] ⚠️ 함정 3: 깊은 경로에서 `NullPointerException`
> **증상**: `a.b.c.d.name`처럼 연관을 여러 번 건너가면 `because "….d" is null`로 실패해요.
> **원인**: Q타입은 기본으로 **두 단계까지만** 연관 경로를 만들어 둬요(`PathInits.DIRECT2`).
> **해결**: 중간을 별칭으로 조인해요. `.join(orderItem.order, cafeOrder).join(cafeOrder.member, member)`로 풀면 경로가 짧아지고 어떤 조인이 나가는지도 보여요. 어쩔 수 없을 때만 `@QueryInit`을 써요.

> [!warning] ⚠️ 함정 4: Q타입을 못 찾는다
> **증상**: `cannot find symbol: class QCafeOrder`가 수십 개 나와요.
> **원인**: 다른 컴파일 오류 때문에 프로세서가 끝까지 돌지 못했거나, IDE가 생성 폴더를 모르거나, 두 Querydsl이 섞였어요.
> **해결**: 오류 목록의 **맨 위나 맨 아래에 있는 Q타입이 아닌 오류**부터 고쳐요. 그다음 `./gradlew clean compileJava`, 마지막으로 `./gradlew dependencies`에서 `com.querydsl`이 섞였는지 봐요.

**무엇을 고를까**

| | Querydsl | Specification | jOOQ | Criteria API |
|---|---|---|---|---|
| 타입 안전 | Q타입 | 메타모델을 쓰면 | DB 스키마에서 생성 | 메타모델을 쓰면 |
| 읽기 쉬움 | ⭐ SQL과 비슷 | 조건 조각만 재사용 | ⭐ SQL 그대로 | 길고 어려움 |
| 다루는 것 | JPQL (엔티티) | 리포지토리의 `where` | **SQL 전체** (CTE, 윈도 함수, `merge`) | JPQL |
| 추가 의존성 | 포크 + 코드 생성 | 없음 (Spring Data) | 있음 + 코드 생성. 상용 DB는 유료 | 없음 (표준) |
| 어울리는 곳 | 엔티티 중심 앱의 복잡한 조회 | 조건 몇 개짜리 검색 | 통계·리포트가 많은 앱 | 라이브러리·프레임워크 |

- 조건 두세 개짜리 검색이면 [[10-05_동적_쿼리_Specification|10-05 Specification]]으로 충분할 때가 많아요.
- Querydsl은 외부 라이브러리예요. 도입한다면 **조회 전용 클래스에 모아** 두면, 나중에 바꾸더라도 고칠 곳이 좁아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `null`이 사라지는 곳: `DefaultQueryMetadata` (펼치기)
> ```java
> public void addWhere(Predicate e) {
>     if (e == null) {
>         return;                                   // null이면 아무 일도 안 함
>     }
>     e = (Predicate) ExpressionUtils.extract(e);   // 빈 BooleanBuilder도 여기서 null이 됨
>     if (e != null) {
>         validate(e);
>         where = and(where, e);                    // 지금까지의 조건과 and
>     }
> }
> ```
> - 조건이 하나도 안 들어오면 `where` 필드가 `null`로 남아 `where` 절이 만들어지지 않아요. 함정 2가 생기는 자리이기도 해요.
>
> 📁 `com/querydsl/core/DefaultQueryMetadata.java`

> [!info]- 🔬 소스 코드로 확인 2 — 생성된 Q타입 (펼치기)
> ```java
> public class QCafeOrder extends EntityPathBase<CafeOrder> {
>     private static final PathInits INITS = PathInits.DIRECT2;               // 두 단계까지
>     public static final QCafeOrder cafeOrder = new QCafeOrder("cafeOrder"); // JPQL의 별칭
>
>     public final NumberPath<Integer> total = createNumber("total", Integer.class);
>     public final EnumPath<OrderStatus> status = createEnum("status", OrderStatus.class);
>     public final QMember member;
>
>     public QCafeOrder(Class<? extends CafeOrder> type, PathMetadata metadata, PathInits inits) {
>         super(type, metadata, inits);
>         this.member = inits.isInitialized("member") ? new QMember(forProperty("member")) : null;
>     }
> }
> ```
> - 숫자 필드는 `NumberPath`라 `goe`가 있고, 문자열은 `StringPath`라 `contains`가 있어요. 필드에 맞지 않는 비교는 **메서드가 없어서** 못 써요.
> - 끝없이 이어지는 연관(주문 → 회원 → 주문 → …)을 다 만들 수 없어서 깊이를 정해 두고 나머지는 `null`로 둬요. 함정 3의 이유예요.
> - 같은 엔티티를 한 쿼리에서 두 번 쓰면 별칭이 겹쳐요. 서브쿼리에서는 `new QCafeOrder("sub")`처럼 새 별칭을 만들어요.

> [!info]- 🔬 소스 코드로 확인 3 — 마지막은 `EntityManager` (펼치기)
> ```java
> // AbstractJPAQuery
> public List<T> fetch() {
>     try {
>         var query = createQuery();                 // JPQL 문자열로 바꿔 entityManager.createQuery(...)
>         return (List<T>) getResultList(query);
>     } finally {
>         reset();
>     }
> }
> ```
> 여기서부터는 09-12의 JPQL과 같은 길이에요. 플러시도 하고, 영속성 컨텍스트에 엔티티도 담고, 지연 로딩도 똑같이 동작해요.
>
> 📁 `com/querydsl/jpa/impl/AbstractJPAQuery.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Querydsl 5.0 (2021) | `fetchResults`·`fetchCount` deprecated, `jakarta` 분류자 | count를 직접 쓰는 방식으로 |
> | Querydsl 5.1.0 (2024-01) | 원 프로젝트의 **마지막 릴리스** | 이후 새 버전 없음 |
> | OpenFeign 포크 5.6.1 · 6.10.1 | CVE-2024-49203 수정 | `PathBuilder` 이름 검사 |
> | 포크 7.0 | Java 17, JPA 3.2, Hibernate 7 기준. 오래된 모듈 정리 | `sum()` 대신 `sumLong()` 등 |
> | 포크 7.4 | Hibernate CTE, 서브쿼리 `limit` 지원 | JPQL만으로 부족하던 조회 일부를 해결 |

- **왜 Spring Data는 아직 원 프로젝트를 바라볼까?** Spring Data JPA 4.2.1의 pom은 `com.querydsl` 5.1.0을 선택 의존성으로 두고 있어요. 포크가 같은 패키지 이름을 쓰기 때문에, 포크를 넣어도 `QuerydslPredicateExecutor` 같은 연동 코드가 그대로 클래스를 찾아요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Querydsl = JPQL을 자바로. **Q타입**이 오타를 컴파일 때 잡아요. 성능은 JPQL과 같아요.
> - `where(null)`은 무시 → 조건마다 작은 메서드. 수정·삭제에서는 **절대** `null` 금지.
> - 원 프로젝트는 5.1.0에서 멈춤. 새로 쓰면 OpenFeign 포크, 둘을 섞지 않기.
> - 페이징은 내용과 count를 나누고 `PageableExecutionUtils`로.
> - 정렬 필드는 허용 목록으로만.
> - 🔑 **한 문장 암기**: "**체크 안 한 칸은 무시되는 주문서.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[09-12_JPQL과_쿼리|09-12 JPQL]], [[09-13_N+1_문제|09-13 페치 조인]], [[09-14_페치_조인과_페이징|09-14 페이징]]
- 이 장을 기반으로 하는 개념: [[10-05_동적_쿼리_Specification|10-05 Specification과 Querydsl 연동]] → [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 쿼리의 `where`는 어떻게 될까요?

```java
BooleanBuilder b = new BooleanBuilder();
b.and(statusEq(null)).and(memberContains("김"));
queryFactory.selectFrom(cafeOrder).where(b, totalBetween(null, null)).fetch();
```

> [!success]- 정답과 해설
> `where m.name like ? escape '!'` 하나만 남아요. `BooleanBuilder.and(null)`은 무시되고, 두 번째 인자도 `null`이라 빠져요. 회원 이름을 쓰니 `member` 조인은 자동으로 붙어요. 값은 `%김%`로 바인딩돼요.

**문제 2. (버그 찾기)** 상태를 고르지 않고 검색하면 500 오류가 나요.

```java
private BooleanExpression activeOf(OrderStatus status, String member) {
    return statusEq(status).and(memberContains(member));
}
```

> [!success]- 정답과 해설
> `status`가 없으면 `statusEq`가 `null`을 돌려주고, 거기에 `.and`를 불러 `NullPointerException`이에요. 오른쪽 `memberContains`가 `null`인 건 괜찮아요. `and(null)`은 자기 자신을 돌려주기 때문이에요.
> 고치기: 합치지 말고 `where(statusEq(status), memberContains(member))`로 나열하거나, `new BooleanBuilder(statusEq(status)).and(memberContains(member))`로 시작해요.

**문제 3. (설계 선택)** 세 조회를 각각 무엇으로 만들까요? (A) 회원의 최근 주문 10건 (B) 조건 8개를 골라 쓰는 관리자 주문 검색 (C) 카테고리별 전월 대비 매출과 누적 비율 리포트

> [!success]- 정답과 해설
> (A) **리포지토리 메서드**. `findTop10ByMemberIdOrderByIdDesc`면 충분해요.
> (B) **Querydsl**. 조건 메서드로 나누고 DTO로 받고 count를 분리해요. 외부 의존성을 피하고 싶다면 Specification도 가능하지만 DTO 조회와 조인이 불편해요.
> (C) **네이티브 SQL이나 jOOQ**. 윈도 함수와 CTE가 중심이고 엔티티가 필요 없어요. Querydsl 템플릿으로 억지로 만들면 SQL보다 읽기 어려워요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Querydsl을 사용하는 이유는 무엇인가요?
> JPQL을 문자열이 아닌 자바 코드로 작성하므로 필드 이름이나 타입 오류를 컴파일 시점에 발견할 수 있습니다. 또한 조건을 객체로 다루어 동적 쿼리를 쉽게 조립하고 재사용할 수 있습니다. 실행되는 것은 결국 JPQL이므로 성능 자체가 좋아지는 것은 아닙니다.
> ↳ **꼬리 질문**: 단점은 무엇인가요? → Q타입 생성을 위한 빌드 설정이 필요하고, 원 프로젝트의 릴리스가 중단되어 포크 선택과 유지보수 상황을 고려해야 합니다.

> [!question]- Q. Querydsl로 동적 쿼리를 작성하는 방법을 설명해 주세요.
> `where` 절에 전달한 조건이 `null`이면 무시되는 특성을 이용해, 조건마다 `BooleanExpression`을 반환하는 메서드를 만들고 값이 없으면 `null`을 반환하게 합니다. OR 조합이나 반복이 필요하면 `BooleanBuilder`를 사용합니다. 다만 수정이나 삭제 쿼리에서 모든 조건이 `null`이면 전체 행에 적용되므로 필수 조건을 검증해야 합니다.

> [!question]- Q. 페이징에서 count 쿼리를 분리하는 이유는 무엇인가요?
> 내용을 조회할 때 필요한 조인이 전체 개수를 세는 데는 필요 없는 경우가 많기 때문입니다. count 쿼리에서 불필요한 조인을 제거하면 비용이 줄어듭니다. 또한 `PageableExecutionUtils`를 사용하면 마지막 페이지처럼 개수를 계산할 수 있는 경우 count 쿼리를 생략합니다.
> ↳ **꼬리 질문**: `fetchResults`를 쓰면 안 되나요? → 그룹화가 있는 쿼리 등에서 정확한 count를 만들 수 없어 deprecated되었으므로 직접 작성합니다.

> [!question]- Q. Querydsl을 쓰면 SQL 인젝션에서 안전한가요?
> 비교 값은 바인드 파라미터로 전달되므로 안전합니다. 그러나 정렬 필드처럼 경로 이름을 사용자 입력으로 만들면 쿼리 문장에 그대로 들어가 인젝션이 가능합니다. 실제로 CVE-2024-49203이 보고되었습니다. 허용한 필드 이름만 받도록 하고, 수정된 버전을 사용해야 합니다.

---

## ✅ 셀프 체크

- [ ] Q타입이 언제 어떻게 만들어지는지 설명할 수 있다
- [ ] 조건 메서드를 만들어 동적 검색을 조립할 수 있다
- [ ] 원 프로젝트와 포크 중 무엇을 쓸지 이유를 들어 말할 수 있다
- [ ] count를 분리한 페이징을 작성할 수 있다
- [ ] 정렬 필드와 벌크 수정에서 생기는 사고를 막을 수 있다

## 📚 참고 자료

- [OpenFeign Querydsl — Releases](https://github.com/OpenFeign/querydsl/releases)
- [GitLab Advisory Database — CVE-2024-49203](https://advisories.gitlab.com/maven/io.github.openfeign.querydsl/querydsl-jpa/CVE-2024-49203/)
- 소스 대조: `querydsl-core` 7.8 — `DefaultQueryMetadata`, `types/dsl/NumberExpression`, `types/dsl/PathBuilderValidator`, `types/dsl/BooleanExpression` · `querydsl-jpa` 7.8 — `impl/AbstractJPAQuery` · Boot 4.2.1과 Spring Data JPA 4.2.1의 pom
- 실행 확인: `Ch19`(포크 7.8과 원 프로젝트 5.1.0으로 각각 실행해 결과 비교), `Ch19b`(경로 깊이), `Ch19c`(정렬 인젝션 비교), Gradle 8.14로 5.1의 설정 컴파일. 7.8.2는 받을 수 있는 저장소에 프로세서가 없어 7.8로 확인했고, jOOQ는 실행하지 않았어요. 본문의 클래스 이름은 읽기 쉽게 바꿨어요

---

⬅️ 이전: [[09-18_대량_처리_성능|09-18 대량 처리 성능]] · 🗺 [[09-00_JPA와_Hibernate_개요|파트 지도]] · ➡️ 다음: [[09-20_Hibernate_7과_JPA_변화|09-20 Hibernate 7과 JPA 3.2 · 4.0 변화]]
