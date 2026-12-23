---
id: "10-05"
title: "동적 쿼리: Specification · Query by Example · Querydsl"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data JPA 4.2.1 · Hibernate 7.4.18 · Querydsl OpenFeign 포크 7.8 · H2 2.5 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-05. 동적 쿼리: Specification · Query by Example · Querydsl

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 조건이 매번 다른 검색을 Spring Data로 구현하려면?
>
> 이 장을 마치면,
> - 조건 하나를 **작은 부품**으로 만들고 조립할 수 있어요
> - 값이 없는 조건을 **조용히 빼는** 방법을 알 수 있어요
> - Specification, Query by Example, Querydsl의 **장단점을 비교해 고를 수 있어요**
> - 검색 결과를 DTO, 슬라이스, 스크롤로 **받는 방법**(Fluent API)을 쓸 수 있어요
> - 조인 중복과 페치 조인 오류 같은 **흔한 함정**을 피할 수 있어요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[10-02_쿼리_메서드|10-02 쿼리 메서드]], [[10-04_프로젝션|10-04 프로젝션]], [[09-19_Querydsl과_동적_쿼리|09-19 Querydsl]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: 조건이 그때그때 달라지면 쿼리를 **문자열이 아니라 부품으로** 조립해야 해요. Spring Data에는 세 가지 부품 상자가 있어요. `Specification`은 추가 설치 없이 쓰는 기본 도구, `Example`은 견본 객체로 찾는 간단한 도구, Querydsl은 자바 코드처럼 쓰는 강력한 도구예요. 셋 다 "값이 없으면 조건을 뺀다"가 핵심이에요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **동적 쿼리** — 지금까지의 쿼리는 모양이 정해져 있었어요. 이제 손님이 고른 조건에 따라 모양이 바뀌는 쿼리를 만들어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **동적 쿼리** | 실행할 때마다 `where` 조건이 달라지는 쿼리 |
| **Specification** | 조건 하나를 담은 객체. `and`, `or`로 이어 붙임 |
| **`PredicateSpecification`** | 조회·수정·삭제 어디에나 쓸 수 있는 가벼운 조건 부품(4.0부터) |
| **Criteria API** | 자바 코드로 쿼리를 만드는 JPA 표준. Specification이 안에서 씀 |
| **Query by Example (QBE)** | 견본 객체를 주고 "이렇게 생긴 것"을 찾는 방식 |
| **probe** | QBE에서 쓰는 견본 객체 |
| **Fluent API** | `findBy(조건, q -> q.as(…).sortBy(…).all())`처럼 결과의 모양을 이어서 정하는 방식 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 메뉴 검색 화면에 이름, 최저 가격, 최고 가격, 카테고리, "품절 제외"가 있어요. 모두 선택 사항이에요. 조합은 2의 5제곱, 32가지예요. 쿼리 메서드를 32개 만들 수는 없으니 문자열을 이어 붙였어요.

```java
StringBuilder jpql = new StringBuilder("select m from Menu m where 1=1");     // 😱 1=1은 왜 있을까
Map<String, Object> params = new HashMap<>();
if (name != null)     { jpql.append(" and m.name like :name"); params.put("name", "%" + name + "%"); }
if (minPrice != null) { jpql.append("and m.price >= :min");     params.put("min", minPrice); }   // 띄어쓰기 버그
…
```

띄어쓰기 하나에 깨지고, 컴파일러는 아무 말도 안 해 줘요. "품절 제외" 조건을 다른 화면에서 다시 쓰려면 또 복사해야 해요.

**해결 아이디어**: 조건 하나를 **이름 있는 부품**(`onSale()`, `priceBetween(…)`)으로 만들자. 필요한 부품만 골라 `and`로 잇고, 값이 없는 부품은 **아무 일도 안 하게** 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 새 직원을 뽑는 **채용 조건**을 떠올려요.
>
> - **Specification** = "주말 가능", "라떼 아트 가능", "경력 1년 이상" 같은 **조건 카드**. 필요한 카드만 골라 겹쳐요. 빈 카드는 겹쳐도 아무 영향이 없어요.
> - **Query by Example** = "김라떼 씨 **같은 사람**이요." 본보기를 하나 보여 줘요. 간단하지만 "경력이 김라떼보다 **많은** 사람"은 표현할 수 없어요.
> - **Querydsl** = 채용 전문가. 어떤 복잡한 조건도 정확한 문장으로 써 주지만, 먼저 **전문가를 불러야**(설정) 해요.
>
> **비유와 실제가 다른 점**: 본보기를 보여 줄 때 사람은 "키는 상관없겠지" 하고 알아서 걸러요. QBE는 그러지 않아요. 견본의 `price`가 `0`이면 **가격이 0원인 것만** 찾아요(5.4).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 부품을 조립하는 그림

```mermaid
flowchart LR
    A["nameContains('라떼')"] --> C
    B["priceBetween(null, null)<br/>값 없음 → 조건 없음"] --> C
    D["category('Coffee')"] --> C
    E["onSale()"] --> C
    C["allOf(…)<br/>없는 조건은 빼고 and로 연결"] --> F["where name like ?<br/>and category = ?<br/>and not(sold_out)"]
```

부품은 `(from, cb) -> 조건` 모양의 **함수**예요. 부를 때가 아니라 **쿼리를 만들 때** 실행돼요. `null`이나 `unrestricted()`를 돌려주면 "나는 조건 없음"이라는 뜻이에요.

### 4.2 4.0부터 부품이 넷

| 타입 | 함수 모양 | 언제 |
|---|---|---|
| **`PredicateSpecification`** | `(from, cb)` | **기본으로 이것.** 조회·수정·삭제 모두에서 재사용 |
| `Specification` | `(root, query, cb)` | `distinct`, 페치 조인처럼 **쿼리 자체**를 만져야 할 때 |
| `UpdateSpecification` | `(root, update, cb)` | 조건 + 바꿀 값 |
| `DeleteSpecification` | `(root, delete, cb)` | 삭제 |

예전에는 `Specification` 하나뿐이라, 조회용 부품을 삭제에 쓰면 `query`가 `null`이 되는 식의 어색함이 있었어요. 조건만 담은 가벼운 부품을 떼어 내 어디에나 끼울 수 있게 했어요.

### 4.3 셋을 비교하면

| | Specification | Query by Example | Querydsl |
|---|---|---|---|
| 준비물 | 없음 | 없음 | 의존성, 애노테이션 프로세서 |
| 크거나 작다, 범위 | ⭕ | ❌ | ⭕ |
| `or`, 괄호 | ⭕ | 전부 `and` 또는 전부 `or` | ⭕ |
| 필드 오타를 컴파일러가 잡나 | 타입 안전 경로를 쓰면 ⭕ (4.1부터) | ⭕ (세터) | ⭕ |
| 읽기 쉬움 | 보통 | 쉬움 | 가장 좋음 |
| 원하는 조인·집계·서브쿼리 | 어려움 | ❌ | ⭕ |
| 어울리는 곳 | 검색 조건 3~7개 | 관리자용 단순 검색 | 복잡한 검색과 통계 |

---

## 5. 🟡 코드로 보기

### 5.1 Specification으로 메뉴 검색 (실행 확인)

```java
public interface MenuRepository extends JpaRepository<Menu, Long>, JpaSpecificationExecutor<Menu> {}

public final class MenuSpecs {
    public static PredicateSpecification<Menu> nameContains(String keyword) {
        if (!StringUtils.hasText(keyword)) return PredicateSpecification.unrestricted();      // 조건 없음
        return (from, cb) -> cb.like(from.get("name"), "%" + escape(keyword) + "%", '\\');
    }
    public static PredicateSpecification<Menu> priceBetween(Integer min, Integer max) {
        return (from, cb) -> {
            Path<Integer> price = from.get("price");
            if (min != null && max != null) return cb.between(price, min, max);
            if (min != null) return cb.ge(price, min);
            if (max != null) return cb.le(price, max);
            return null;                                                                      // 이것도 조건 없음
        };
    }
    public static PredicateSpecification<Menu> category(String name) {
        return name == null ? PredicateSpecification.unrestricted()
                            : (from, cb) -> cb.equal(from.join("category").get("name"), name);
    }
    public static PredicateSpecification<Menu> onSale() {
        return (from, cb) -> cb.isFalse(from.get("soldOut"));
    }
}
```

`escape`는 입력 속 `%`, `_`, `\` 앞에 `\`를 붙이는 짧은 함수예요. 이유는 [[10-02_쿼리_메서드|10-02]]에서 봤어요.

```java
menuRepository.findAll(PredicateSpecification.allOf(
        nameContains(search.keyword()), priceBetween(search.min(), search.max()), category(search.category())));
```

```text
조건 없음           select … from menu
이름만              … where name like ? escape '\'
모두 + onSale()     … join category c … where name like ? and price between ? and ? and c.name=? and not(sold_out)
```

`or`와 괄호도 자바 코드의 괄호 그대로예요.

```java
onSale().and(nameContains("홍").or(priceBetween(5500, null)))
// where not(sold_out) and (name like ? or price>=?)
```

### 5.2 결과의 모양 정하기 — Fluent API (실행 확인)

`findBy(조건, q -> …)`를 쓰면 같은 조건으로 여러 모양을 받을 수 있어요.

```java
List<MenuDto> top = menuRepository.findBy(nameContains("라떼"),
        q -> q.as(MenuDto.class).sortBy(Sort.by("price").descending()).limit(2).all());

Slice<Menu>  slice  = menuRepository.findBy(onSale(), q -> q.slice(PageRequest.of(0, 20)));
Window<Menu> window = menuRepository.findBy(onSale(),
        q -> q.sortBy(Sort.by("price")).limit(20).scroll(ScrollPosition.keyset()));
List<Menu>   joined = menuRepository.findBy(onSale(), q -> q.project("category").all());
```

```text
as(MenuDto)          select name, price from menu where … order by 2 desc fetch first ? rows only   ← 필요한 칸만
slice                count 쿼리 없음
scroll               다음 조각: … and (price>? or price=? and id>?) order by price, id
project("category")  select … from menu m left join category c …      ← 카테고리를 함께 읽어 N+1 없음
```

`findAll(spec, pageable)`은 늘 `Page`라 count가 나가요. **count가 필요 없으면 `slice`로** 받아요. `project("연관이름")`은 연관을 함께 읽는 용도로도 써요.

### 5.3 필드 이름을 문자열로 쓰지 않기 (실행 확인)

`from.get("price")`의 `"price"`는 오타를 못 잡아요. Spring Data 4.1부터 메서드 참조로 쓸 수 있어요.

```java
import org.springframework.data.jpa.criteria.Expressions;

PredicateSpecification<Menu> expensive = (from, cb) -> cb.ge(Expressions.get(from, Menu::getPrice), 5000);

menuRepository.findAll(Sort.by(Menu::getPrice));                                              // order by price
menuRepository.findAll(Sort.by(PropertyPath.of(Menu::getCategory).then(Category::getName)));  // left join … order by c.name
```

예전부터 쓰던 방법은 `hibernate-processor`가 만들어 주는 메타모델(`Menu_.price`)이에요. 이미 쓰고 있다면 그대로 좋아요. 새로 시작한다면 추가 설정이 없는 메서드 참조가 간편해요.

### 5.4 Query by Example (실행 확인)

```java
Menu probe = new Menu();
probe.setName("라떼");
menuRepository.findAll(Example.of(probe));      // 라떼가 있는데 결과는 [] 😱
```

```text
where name=? and sold_out=? and price=?
```

`price`는 `int`, `soldOut`은 `boolean`이라 값을 안 넣어도 `0`과 `false`예요. QBE는 `null`만 빼니 "가격이 0원인 라떼"를 찾은 거예요. 빼고 싶은 필드를 알려 줘야 해요.

```java
ExampleMatcher matcher = ExampleMatcher.matching()
        .withIgnorePaths("price", "soldOut")                              // 기본 타입은 빼기
        .withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING)       // 문자열은 포함으로
        .withIgnoreCase("category.name");
menuRepository.findAll(Example.of(probe, matcher));
// join category c … where name like ? and lower(c.name) like ?     (probe에 카테고리도 넣은 경우)
```

`JpaRepository`에 이미 들어 있어서 **바로** 쓸 수 있는 게 장점이에요. 대신 범위 조건이 안 되고, 엔티티에 견본을 만들 세터가 필요해요.

### 5.5 Querydsl 붙이기 (실행 확인)

```java
public interface MenuRepository extends JpaRepository<Menu, Long>, QuerydslPredicateExecutor<Menu> {}

QMenu menu = QMenu.menu;
BooleanBuilder where = new BooleanBuilder();
if (keyword != null)  where.and(menu.name.contains(keyword));
if (category != null) where.and(menu.category.name.eq(category));

menuRepository.findAll(where, menu.price.desc());
// join category c … where name like ? escape '!' and c.name=? order by price desc
```

간단히 쓰기에는 좋지만, `leftJoin`이나 집계는 못 해요. `findBy(…).as(MenuDto.class)`로 `record`를 받으려니 이런 오류가 났어요.

```text
ConverterNotFoundException: No converter found capable of converting from type [Menu] to type [MenuDto]
```

그래서 실무에서는 `QuerydslPredicateExecutor`보다 **`JPAQueryFactory`를 쓰는 커스텀 리포지토리**([[10-07_커스텀_리포지토리|10-07]])가 더 흔해요. 문법은 [[09-19_Querydsl과_동적_쿼리|09-19]]에서 자세히 다뤘어요.

### 5.6 조건 부품으로 수정과 삭제 (실행 확인)

```java
menuRepository.update(UpdateSpecification
        .<Menu>update((root, update, cb) -> update.set(root.<Integer>get("price"), cb.sum(root.<Integer>get("price"), 100)))
        .where(nameContains("홍차")));
// update menu set price=(price+?) where name like ? escape '\'

menuRepository.delete(PredicateSpecification.not(onSale()));
// delete from menu where sold_out
```

조회에 쓰던 `nameContains`를 그대로 썼어요. 둘 다 **벌크**라서 [[10-02_쿼리_메서드|10-02]]의 `@Modifying`과 같은 주의가 필요해요. 영속성 컨텍스트는 바뀐 줄 몰라요.

### 5.7 실무 예제 — 검색 서비스

```java
public record MenuSearch(String keyword, Integer minPrice, Integer maxPrice, String category, boolean includeSoldOut) {

    PredicateSpecification<Menu> toSpec() {                    // 검색 조건이 자기를 부품으로 바꿀 줄 앎
        return PredicateSpecification.allOf(
                nameContains(keyword),
                priceBetween(minPrice, maxPrice),
                category(category),
                includeSoldOut ? PredicateSpecification.unrestricted() : onSale());
    }
}

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MenuSearchService {
    private final MenuRepository menuRepository;

    public Slice<MenuDto> search(MenuSearch search, Pageable pageable) {
        return menuRepository.findBy(search.toSpec(), q -> q.as(MenuDto.class).slice(pageable));
    }
}
```

> [!example] 🧪 직접 해보기
> 1. 5.1의 부품에 `createdAfter(LocalDate)`를 하나 더해 보고, 값이 `null`일 때 SQL에서 사라지는지 확인해 보세요.
> 2. `category("Coffee").and(categoryIdGreaterThan(0))`처럼 **둘 다 조인하는** 부품을 이어 보고 조인이 몇 번 나가는지 보세요. (함정 1)
> 3. QBE에서 엔티티의 `int`를 `Integer`로 바꾸면 5.4의 결과가 어떻게 달라지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "동적 쿼리는 무조건 Querydsl이다"
> ✅ 조건 몇 개를 거르는 정도라면 Specification으로 충분하고, 빌드 설정도 필요 없어요. 반대로 조인과 집계가 얽히면 Specification은 금방 읽기 어려워져요. **조건만 동적이면 Specification, 모양까지 동적이면 Querydsl**이 무난한 기준이에요.

> [!failure] ❌ 오해 2: "`Specification.where(null)`로 시작하면 된다"
> ✅ 예전 글에서 흔한 모양이지만 4.x에서는 `IllegalArgumentException: Specification must not be null`이에요. `unrestricted()`로 시작하거나 `allOf(…)`를 써요.

> [!failure] ❌ 오해 3: "부품으로 나누면 쿼리도 나뉘어 나간다"
> ✅ 부품을 아무리 많이 이어도 쿼리는 한 번이에요. 부품은 쿼리를 **만드는 함수**일 뿐이에요.

> [!failure] ❌ 오해 4: "동적 쿼리는 SQL 주입에 약하다"
> ✅ 위 방식은 모두 값을 바인딩해요. 위험한 건 문자열로 이어 붙인 **정렬 이름이나 필드 이름**이에요. 밖에서 온 이름은 허용 목록으로 걸러요([[10-03_페이징과_정렬|10-03]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 같은 연관을 여러 번 조인
> **증상**: `join category c1 … join category c2 …`. 느려지고, 일대다라면 **뜻까지 달라져요**.
> **원인**: 부품마다 `from.join("category")`를 새로 불러요.
> **해결**: 이미 있는 조인을 찾아 쓰는 도우미를 두거나, 같은 연관을 쓰는 조건을 부품 하나로 합쳐요. 부품이 조인으로 가득해지면 Querydsl로 옮길 때예요.

> [!warning] ⚠️ 함정 2: 페치 조인을 넣은 Specification + `Page`
> **증상**: 목록 쿼리는 되는데 count에서 `Query specified join fetching, but the owner of the fetched association was not present in the select list`.
> **원인**: 같은 Specification이 **count 쿼리에도** 쓰여요. 개수만 세는데 연관을 함께 읽으라고 하니 말이 안 돼요.
> **해결**: Specification에서 `fetch`를 빼고 Fluent API의 `project("category")`나 `@EntityGraph`를 써요. 꼭 넣어야 하면 `if (Long.class != query.getResultType()) root.fetch("category");`로 막아요.

> [!warning] ⚠️ 함정 3: 조건이 하나도 없을 때 전부 조회
> **증상**: 검색 화면을 그냥 열었더니 300만 건을 정렬하느라 DB가 멈칫해요.
> **원인**: 모든 부품이 "조건 없음"이면 `where`가 없는 쿼리예요.
> **해결**: 꼭 필요한 조건 하나(기간, 매장)는 **필수**로 받아요. 삭제에 쓸 때는 더 위험해요. `delete(allOf(…))`가 비면 **전부 지워져요**.

> [!warning] ⚠️ 함정 4: 조건 조합마다 색인이 다름
> **증상**: 어떤 조합은 1ms, 어떤 조합은 5초.
> **원인**: 동적 쿼리는 실행 계획도 조합마다 달라요.
> **해결**: 실제로 많이 쓰는 조합을 로그로 뽑아 그것부터 색인을 만들어요. 자유로운 조합이 꼭 필요하면 검색 엔진([[10-13_Spring_Data_Elasticsearch|10-13]])이 맞아요.

**베스트 프랙티스 정리**
- 부품은 `PredicateSpecification`으로, 이름은 **업무의 말**(`onSale`, `overdue`)로 지어요.
- 값이 없을 때의 처리는 부품 **안에** 둬요. 부르는 쪽에 `if`가 없어야 해요.
- 응답이 `Page`일 필요가 없으면 `slice`, 엔티티일 필요가 없으면 `as(Dto.class)`.
- 새 코드에서는 문자열 필드 이름 대신 메서드 참조나 메타모델을 써요.
- 부품마다 짧은 테스트를 하나씩. 조합 전체를 테스트하려 하지 않아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 없는 조건을 빼는 곳: `SpecificationComposition#composed` (펼치기)
> ```java
> return (root, query, builder) -> {
>     Predicate thisPredicate  = toPredicate(lhs, root, query, builder);
>     Predicate otherPredicate = toPredicate(rhs, root, query, builder);
>     if (thisPredicate == null) {
>         return otherPredicate;
>     }
>     return otherPredicate == null ? thisPredicate : combiner.combine(builder, thisPredicate, otherPredicate);
> };
> ```
> `null`이면 상대편을 그대로 돌려줘요. 둘 다 `null`이면 결과도 `null`이라 `where`가 아예 안 붙어요. 문자열 시절의 `1=1`이 필요 없어진 이유예요. 이 함수도 다시 하나의 Specification이라 끝없이 이어 붙일 수 있어요.
>
> 📁 `org/springframework/data/jpa/domain/SpecificationComposition.java`

> [!info]- 🔬 소스 코드로 확인 2 — count에도 같은 조건을 쓰는 곳: `SimpleJpaRepository#getCountQuery` (펼치기)
> ```java
> CriteriaQuery<Long> query = builder.createQuery(Long.class);
> Root<S> root = applySpecificationToCriteria(spec, domainClass, query);     // 같은 spec을 다시 적용
> if (query.isDistinct()) {
>     query.select(builder.countDistinct(root));
> } else {
>     query.select(builder.count(root));
> }
> query.orderBy(Collections.emptyList());                                     // 정렬은 떼어 냄
> ```
> 정렬은 알아서 떼어 주지만 **페치 조인은 떼어 주지 않아요**. 함정 2의 오류가 여기서 나요. `query.getResultType()`이 `Long`인지 보는 요령도 이 코드 첫 줄을 보면 이해돼요.
>
> 📁 `org/springframework/data/jpa/repository/support/SimpleJpaRepository.java`

> [!info]- 🔬 소스 코드로 확인 3 — QBE가 기본값을 못 거르는 이유: `QueryByExamplePredicateBuilder` (펼치기)
> ```java
> for (SingularAttribute attribute : type.getSingularAttributes()) {
>     …
>     Optional<Object> optionalValue = transformer.apply(
>             Optional.ofNullable(beanWrapper.getPropertyValue(attribute.getName())));
>     if (optionalValue.isEmpty()) {
>         if (exampleAccessor.getNullHandler().equals(ExampleMatcher.NullHandler.INCLUDE)) {
>             predicates.add(cb.isNull(from.get(attribute)));
>         }
>         continue;                                       // null일 때만 건너뜀
>     }
>     …
> }
> ```
> `int`의 `0`은 `null`이 아니니 그대로 조건이 돼요. 연관 엔티티를 만나면 조인해서 안쪽을 다시 훑고, 모두 맞아야 하면 `INNER`, 하나만 맞아도 되면 `LEFT` 조인을 골라요.
>
> 📁 `org/springframework/data/jpa/convert/QueryByExamplePredicateBuilder.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 2003 | 에릭 에번스의 『도메인 주도 설계』가 Specification 패턴을 소개 | "조건도 객체다" |
> | Spring Data JPA 3.0 | `Specification.allOf`, `anyOf` | 여러 조건을 한 번에 |
> | Spring Data JPA 4.0 (2025.1) | `PredicateSpecification`, `UpdateSpecification`, `DeleteSpecification`, `unrestricted()`. `where(null)` 금지 | 조건 부품을 조회·수정·삭제에서 함께 사용 |
> | Spring Data JPA 4.1 (2026.0) | `Expressions`, `Sort.by(Menu::getPrice)` 같은 타입 안전 경로 | 메타모델 없이도 오타를 컴파일러가 잡음 |

- **왜 `null`을 금지했을까?** `where(null)`이 "조건 없음"인지 "깜빡 잊음"인지 코드만 봐서는 알 수 없었어요. `unrestricted()`라고 쓰면 **일부러 그랬다**는 뜻이 보여요. 특히 삭제에서는 이 차이가 사고를 막아요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 조건 하나 = 부품 하나. 값이 없으면 `unrestricted()`.
> - 기본은 `PredicateSpecification` + `allOf`.
> - 결과의 모양은 `findBy(조건, q -> q.as().slice())`로.
> - QBE는 `null`만 빼요. `int`와 `boolean`은 `withIgnorePaths`.
> - 부품마다 조인하면 조인이 겹쳐요. 페치 조인은 count에서 터져요.
> - 조건만 동적이면 Specification, 모양까지 동적이면 Querydsl.
> - 🔑 **한 문장 암기**: "**조건은 카드처럼 겹치고, 빈 카드는 없는 셈.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[10-02_쿼리_메서드|10-02 쿼리 메서드]], [[10-03_페이징과_정렬|10-03 페이징과 정렬]], [[10-04_프로젝션|10-04 프로젝션]], [[09-19_Querydsl과_동적_쿼리|09-19 Querydsl]]
- 이 장을 기반으로 하는 개념: [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리]] → [[19-05_CQRS|19-05 CQRS와 읽기 모델]]

---

## 11. 🏋️ 연습 문제

**문제 1. (결과 예측)** `keyword = ""`, `min = null`, `max = 5000`, `category = null`일 때 5.1의 `allOf(…)`가 만드는 `where`는?

> [!success]- 정답과 해설
> `where price<=?` 하나뿐이에요. 빈 문자열은 `StringUtils.hasText`가 `false`라 조건이 없어요. 만약 `keyword != null`로만 검사했다면 `like '%%'`가 붙어 결과는 같아도 쓸데없는 조건이 하나 늘어요. 이름이 `null`인 줄은 빠지기까지 해요.

**문제 2. (버그 찾기)** 오래된 장바구니를 지우는 배치예요. 어느 날 **모든 장바구니가** 사라졌어요.

```java
public long purge(LocalDate before, String status) {
    return cartRepository.delete(PredicateSpecification.allOf(updatedBefore(before), hasStatus(status)));
}
```

> [!success]- 정답과 해설
> 설정값을 못 읽어 `before`와 `status`가 모두 `null`이었고, 두 부품이 "조건 없음"이 되어 `delete from cart`가 나갔어요. **검색에서 편리한 규칙이 삭제에서는 흉기**가 돼요. 삭제 메서드에서는 `Objects.requireNonNull(before)`로 필수 조건을 확인하고, 삭제용 부품은 `null`이면 예외를 던지게 따로 만들어요. 먼저 `count(spec)`으로 건수를 보고 이상하게 많으면 멈추는 안전장치도 좋아요.

**문제 3. (설계 선택)** 주문 검색에 조건이 12개 있고, 그중 셋은 주문 항목(일대다)의 상품 이름, 옵션, 수량이에요. 결과에는 주문별 합계도 나와요. 어떤 도구를 쓸까요?

> [!success]- 정답과 해설
> Querydsl이에요. 일대다 조건은 조인하면 주문이 여러 줄로 불어나니 `exists` 서브쿼리로 걸러야 하고, "같은 항목이 이름과 옵션을 **함께** 만족"하려면 세 조건이 한 서브쿼리 안에 있어야 해요. 부품마다 따로 조인하는 Specification으로는 뜻이 틀어지기 쉬워요. 합계까지 있으니 커스텀 리포지토리([[10-07_커스텀_리포지토리|10-07]])에서 `JPAQueryFactory`로 쓰고 `record`로 받아요. 이 화면이 아주 중요하고 무거워지면 읽기 모델을 따로 두는 것([[19-05_CQRS|19-05]])도 생각해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 동적 쿼리를 구현하는 방법들을 비교해 주세요.
> Spring Data JPA에서는 Specification, Query by Example, Querydsl을 사용할 수 있습니다. Specification은 별도 설정 없이 조건을 객체로 만들어 조합할 수 있지만 조인과 집계가 복잡해지면 가독성이 떨어집니다. Query by Example은 견본 객체로 간단히 검색하지만 범위 조건을 지원하지 않습니다. Querydsl은 타입 안전하고 표현력이 가장 좋지만 의존성과 코드 생성 설정이 필요합니다. 조건만 달라지는 검색은 Specification, 조회 모양까지 복잡하면 Querydsl을 선택합니다.

> [!question]- Q. Specification 패턴의 장점은 무엇인가요?
> 조건 하나를 이름 있는 객체로 만들어 재사용하고 조합할 수 있습니다. 예를 들어 "판매 중"이라는 업무 규칙을 한곳에 두고 조회, 수정, 삭제에서 함께 사용할 수 있습니다. 값이 없는 조건을 부품 내부에서 처리하므로 호출하는 코드가 단순해집니다.
> ↳ **꼬리 질문**: 단점은요? → 부품마다 독립적으로 조인을 추가하면 같은 테이블을 여러 번 조인하게 됩니다. 또한 count 쿼리에도 같은 조건이 적용되므로 페치 조인을 넣으면 오류가 발생할 수 있습니다.

> [!question]- Q. Query by Example을 사용할 때 주의할 점은 무엇인가요?
> null인 속성만 조건에서 제외되므로 int나 boolean 같은 기본 타입은 0과 false가 조건에 포함됩니다. `withIgnorePaths`로 제외하거나 래퍼 타입을 사용해야 합니다. 또한 크다, 작다, 사이 같은 비교를 표현할 수 없고 조건 전체를 and나 or 중 하나로만 묶을 수 있습니다.

---

## ✅ 셀프 체크

- [ ] 값이 없으면 사라지는 조건 부품을 만들 수 있다
- [ ] `PredicateSpecification`과 `Specification`을 언제 쓰는지 구분할 수 있다
- [ ] Fluent API로 DTO와 슬라이스를 받을 수 있다
- [ ] QBE의 기본 타입 함정을 설명할 수 있다
- [ ] 페치 조인을 넣은 Specification이 count에서 실패하는 이유를 말할 수 있다

## 📚 참고 자료

- [Spring Data 2025.1 Release Notes](https://github.com/spring-projects/spring-data-commons/wiki/Spring-Data-2025.1-Release-Notes) (새 Specification 타입) · [2026.0 Release Notes](https://github.com/spring-projects/spring-data-commons/wiki/Spring-Data-2026.0-Release-Notes) (타입 안전 경로)
- 소스 대조: `spring-data-jpa` 4.2.1 — `domain/SpecificationComposition`, `domain/PredicateSpecification`, `repository/JpaSpecificationExecutor`, `repository/support/SimpleJpaRepository`, `convert/QueryByExamplePredicateBuilder`, `criteria/Expressions` · `spring-data-commons` 4.2.1 — `repository/query/FluentQuery`, `core/TypedPropertyPath`
- 실행 확인: `Ch105`(부품 조합, Fluent API, 타입 안전 경로, QBE, Querydsl, 벌크 수정·삭제, 페치 조인 오류) — Boot 4.2.1 · H2. 5.7의 서비스와 연습 문제의 코드는 실행하지 않았어요

---

⬅️ 이전: [[10-04_프로젝션|10-04 프로젝션]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-06_Auditing과_도메인_이벤트|10-06 Auditing과 도메인 이벤트]]
