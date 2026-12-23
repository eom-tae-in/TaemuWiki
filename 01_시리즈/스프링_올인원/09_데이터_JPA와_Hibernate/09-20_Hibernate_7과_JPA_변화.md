---
id: "09-20"
title: "Hibernate 7과 JPA 3.2 · 4.0 변화"
part: "09 JPA와 Hibernate"
track: "데이터"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Hibernate 7.4 · Jakarta Persistence 3.2 (예제는 Boot 4.2.1 · H2 2.5 · JDK 21에서 실행 확인, 미리보기는 Hibernate 8.0.0.CR3 · JPA 4.0.0-M8)"
tags: [spring, spring/data]
---

# 09-20. Hibernate 7과 JPA 3.2 · 4.0 변화

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: Spring Boot 4의 JPA는 이전과 무엇이 다를까?
>
> 이 장을 마치면,
> - JPA **3.2의 새 기능** 가운데 매일 쓸 만한 것을 골라 **쓸 수 있어요**
> - Boot 3(Hibernate 6)에서 4(Hibernate 7)로 올릴 때 **깨지는 곳을 미리 찾을 수 있어요**
> - 준영속 엔티티를 다루는 규칙이 왜 엄격해졌는지 **설명할 수 있어요**
> - 다가오는 **JPA 4.0과 Hibernate 8**의 큰 그림을 말하고, 지금 무엇을 준비할지 **정할 수 있어요**
>
> ⏱ 30분 · 난이도 🔴 심화 · 선수 지식: [[09-02_JPA_아키텍처|09-02 JPA 아키텍처]], [[09-04_엔티티_생명주기와_플러시|09-04 엔티티 생명주기]], [[09-18_대량_처리_성능|09-18 StatelessSession]] · 📌 기준 Spring Framework 7.1 · Boot 4.2 · Hibernate 7.4 (확인 2026-12-23)

> **한 줄 요약**: Spring Boot 4는 **JPA 3.2와 Hibernate 7**을 써요. JPA 3.2는 `union`, `getSingleResultOrNull`, enum 코드 매핑, 레코드 임베디드처럼 **매일 쓰는 불편**을 고쳤고, Hibernate 7은 `save`·`update` 같은 옛 메서드를 지우고 **준영속 엔티티를 슬쩍 다시 연결하던 동작을 막았어요**. 다음은 JPA 4.0과 Hibernate 8이에요. 영속성 컨텍스트가 없는 `EntityAgent`가 표준이 돼요.

🗺 **지금 어디쯤?** `데이터` › `09 JPA와 Hibernate` › **Hibernate 7과 JPA 변화** — 이 파트의 마지막 장이에요. 앞 장들은 처음부터 새 버전 기준으로 설명했어요. 이 장은 **옛 코드를 올리는 사람**의 눈으로 무엇이 달라졌는지 모아 보고, 다음 버전도 살짝 열어 봐요. 다음 파트는 이 위에 얹는 [[10-01_Spring_Data_철학과_리포지토리|10-01 Spring Data]]예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **JPA 3.2 · 4.0** | 자바 ORM의 **표준 문서와 인터페이스**. Jakarta EE 11에 3.2가 들어감 |
| **Hibernate 7 · 8** | 그 표준을 구현한 라이브러리. 7은 JPA 3.2, 8은 JPA 4.0 |
| **준영속(detached)** | 예전에 영속이었지만 지금은 영속성 컨텍스트에서 떨어진 엔티티 |
| **재연결(reattach)** | 준영속 엔티티를 조회 없이 다시 영속으로 만드는 것. Hibernate 7에서 사라짐 |
| **`EntityAgent`** | JPA 4.0의 새 인터페이스. 영속성 컨텍스트 **없이** 바로 SQL을 실행 |
| **CR (Candidate Release)** | 정식 직전 버전. 큰 문제가 없으면 그대로 정식이 됨 |
| **deprecated** | 아직 되지만 곧 없앨 예정이라는 표시 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**를 Boot 3.5에서 4로 올렸어요. 앱은 켜졌는데 주문 수정에서 오류가 났어요.

```java
session.update(detachedOrder);            // 컴파일 오류: 메서드가 없음
em.refresh(detachedOrder);                // 실행 오류: Given entity is not associated with the persistence context
```

3년 동안 잘 돌던 코드예요. "Hibernate가 갑자기 까다로워졌다"고 느끼기 쉬워요. 그런데 `update`는 예전부터 사고가 잦았어요. 준영속 객체를 그대로 붙이니 **다른 사람이 바꾼 값**을 모른 채 덮어썼고, 같은 ID의 엔티티가 이미 있으면 `NonUniqueObjectException`이 났어요.

**해결 아이디어**: 표준에도 없고 결과를 예측하기 어려운 길을 없애고 **`merge` 하나로 모으자**. 그 밖에도 JPQL로 쓰기 불편하던 것들을 표준에 채워 넣었어요. 그게 Hibernate 7과 JPA 3.2예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카페가 새 건물로 이사했어요.
>
> - **JPA 3.2**는 새로 들인 **편한 도구**예요. 없어도 장사는 했지만, 이제 손으로 짜던 걸 기계가 해 줘요.
> - **Hibernate 7**은 바뀐 **안전 규칙**이에요. 예전에는 퇴근한 직원(준영속)이 뒷문으로 들어와 바로 일할 수 있었어요. 이제는 **정문에서 출근 도장**(`merge`)을 찍어야 해요.
> - **`EntityAgent`**(JPA 4.0)는 쟁반 없이 일하는 **배달 기사**예요. 받자마자 바로 창고에 넣고, 무엇을 옮겼는지 기억하지 않아요.
>
> **비유와 실제가 다른 점**: 도장을 찍는다고 원래 직원이 들어가는 건 아니에요. `merge`는 준영속 객체의 **값을 복사한 다른 객체**를 영속으로 만들어 돌려줘요. 그래서 반환값을 써야 해요([[09-04_엔티티_생명주기와_플러시|09-04]]).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 어느 Boot가 어느 Hibernate를 쓰나

| Spring Boot | Hibernate | JPA |
|---|---|---|
| 3.4.0 · 3.5.0 | 6.6 | 3.1 |
| 4.0.0 | 7.1 | 3.2 |
| 4.0.11 | 7.2 | 3.2 |
| 4.1.0 · 4.2.1 | 7.4 | 3.2 |
| (다음 세대) | 8.0 — 지금 CR3 | 4.0 — 지금 마일스톤 8 |

Boot 4 안에서도 4.0과 4.1 사이에 Hibernate가 7.2에서 7.4로 올라가요. 패치 업그레이드라고 가볍게 보지 말고 **통합 테스트를 돌려요**. [[09-14_페치_조인과_페이징|09-14]]의 컬렉션 페이징처럼 만들어지는 SQL이 달라진 곳이 있어요.

### 4.2 JPA 3.2에서 바로 쓸 것

| 하고 싶은 일 | 3.1까지 | 3.2 |
|---|---|---|
| 없을 수도 있는 하나 조회 | `getSingleResult` + `NoResultException` 잡기 | **`getSingleResultOrNull()`** |
| enum을 짧은 코드로 저장 | `AttributeConverter`를 만들기 | **`@EnumeratedValue`** |
| 값 타입 | 기본 생성자가 있는 클래스 | **레코드**를 `@Embeddable`로 |
| 결과 합치기 | 쿼리 두 번 또는 네이티브 | **`union` · `intersect` · `except`** |
| null을 뒤로 정렬 | `case when` | **`nulls last`** |
| 문자열 자르기·바꾸기·형 변환 | `function(…)` | **`left` · `right` · `replace` · `cast`**, 문자열 잇기 연산자 |
| 트랜잭션 안에서 짧은 작업 | 열고 시작하고 커밋하고 닫기 | **`emf.runInTransaction(em -> …)`** |
| 테스트에서 테이블 비우기 | 직접 `truncate` | **`emf.getSchemaManager().truncate()`** |
| 캐시·락·타임아웃 지정 | 힌트 문자열 맵 | **`find(…, LockModeType, Timeout)`** 옵션 |

### 4.3 Hibernate 7에서 사라진 것과 바뀐 것

| 옛것 | 이제 |
|---|---|
| `session.save(o)` | `persist(o)` |
| `session.update(o)` · `saveOrUpdate(o)` | `merge(o)` (반환값 사용) |
| `session.delete(o)` | `remove(o)` |
| `session.load(…)` | `getReference(…)` |
| `session.get(…)` | 아직 됨(deprecated) → `find(…)` |
| `@Where` | `@SQLRestriction` |
| Hibernate의 `@Table` · `@OrderBy` · `@Index` | JPA의 같은 애노테이션, `@SQLOrder` |
| `@Proxy` · `@LazyCollection` · `@LazyToOne` | `fetch` 설정, 엔티티 그래프 |
| `CascadeType.SAVE_UPDATE` | `PERSIST` · `MERGE` |
| 네이티브 쿼리의 `java.sql.Timestamp` | **`java.time`** 타입 |
| 준영속 엔티티 `refresh` · `lock` | `IllegalArgumentException` |

스프링 데이터만 써 온 코드라면 대부분 걸리지 않아요. `save()`와 `delete()`는 이미 표준 메서드를 부르고 있어요. 문제는 **`Session`을 직접 꺼내 쓴 곳**과 **네이티브 쿼리**, **Hibernate 전용 애노테이션**이에요.

### 4.4 다음 버전 — JPA 4.0과 Hibernate 8

`EntityManager`는 영속성 컨텍스트를 거쳐 **기억했다가 나중에** 저장해요. 새 `EntityAgent`는 부르는 **즉시** SQL을 실행하고 아무것도 기억하지 않아요. Hibernate에서 20년 쓰인 `StatelessSession`이 표준이 된 셈이에요.

```text
EntityManager   persist → (기억) → flush 때 INSERT      변경 감지 O · 1차 캐시 O · cascade O
EntityAgent     insert  → 바로 INSERT                    update를 직접 불러야 함 · 기억 없음
```

---

## 5. 🟡 코드로 보기

> 5.1~5.3은 Spring Boot 4.2.1 + Hibernate 7.4.18 + H2로, 5.4는 여기에 Hibernate를 **8.0.0.CR3**로 바꿔서 실행했어요.

### 5.1 매핑이 짧아졌다 (실행 확인)

```java
public enum Grade {
    BASIC("B"), GOLD("G");
    @EnumeratedValue final String code;          // ① DB에는 이 값이 들어감
    Grade(String code) { this.code = code; }
}

@Embeddable
public record Price(int amount, String currency) {}      // ② 레코드 값 타입

@Entity
public class Menu {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    @Embedded private Price price;
    @Enumerated(EnumType.STRING) private Grade grade;
}
// select grade from menu   → [G, B, B]
// em.find(Menu.class, 1L).getPrice()   → Price[amount=4500, currency=KRW]
```

① 이름을 바꿔도 DB 값이 그대로예요. `EnumType.STRING`과 함께 쓰면 문자열 코드, 숫자 필드라면 숫자로 저장돼요. ② 레코드는 바꿀 수 없으니 값 타입에 딱 맞아요. 바꿀 때는 새 `Price`를 만들어 통째로 넣어요([[09-09_값_타입과_임베디드|09-09]]).

### 5.2 JPQL이 넓어졌다 (실행 확인)

```java
em.createQuery("select m from Menu m where m.name = '없음'", Menu.class)
  .getSingleResultOrNull();                                                    // null. 예외 없음

em.createQuery("""
    select m.name from Menu m where m.price.amount < 4500
    union
    select m.name from Menu m where m.grade = :grade
    """, String.class).setParameter("grade", Grade.GOLD).getResultList();      // [라떼, 아메리카노]

em.createQuery("""
    select m.name || '-' || cast(m.price.amount as string), id(m), left(m.name, 1)
    from Menu m order by m.note asc nulls last, m.id
    """, Object[].class).getResultList();     // [모카-5000, 2, 모], [라떼-4500, 1, 라], [아메리카노-4000, 3, 아]

em.createQuery("from Menu where price.amount >= 4500", Menu.class);            // 별칭 생략
```

`union`은 문자열로 이어 붙이던 두 쿼리를 DB가 한 번에 처리하게 해 줘요. 별칭 생략은 짧은 쿼리에만 써요. 조인이 들어가면 별칭이 있는 쪽이 읽기 쉬워요.

스프링 밖에서(배치 도구, 테스트) `EntityManagerFactory`만 있을 때 쓸 도구도 생겼어요.

```java
emf.runInTransaction(em -> em.persist(new Menu("자바칩", new Price(6000, "KRW"), Grade.GOLD)));
long count = emf.callInTransaction(em -> em.createQuery("select count(m) from Menu m", Long.class).getSingleResult());
emf.getSchemaManager().truncate();       // 외래 키 검사를 잠시 끄고 모든 테이블을 비움. 테스트 전용!
```

> [!warning] 스프링 앱의 업무 코드에서는 `emf.runInTransaction`을 쓰지 않아요
> **스프링 트랜잭션과 따로** 도는 트랜잭션이라 `@Transactional` 안에서 불러도 함께 롤백되지 않아요. 스프링에서는 `TransactionTemplate`이 그 자리예요([[08-09_프로그래매틱_트랜잭션|08-09]]).

### 5.3 엄격해진 준영속 규칙 (실행 확인)

`detached`는 앞 트랜잭션에서 조회해 둔 메뉴예요.

| 호출 | Hibernate 7.4의 결과 |
|---|---|
| `em.refresh(detached)` | `IllegalArgumentException` ← `DetachedObjectException: Given entity is not associated with the persistence context` |
| `em.lock(detached, PESSIMISTIC_WRITE)` | 같은 예외 |
| `em.persist(detached)` | `EntityExistsException: Detached entity passed to persist` |
| 새 부모가 `cascade = PERSIST`로 `detached`를 가리킨 채 `persist(부모)` | `EntityExistsException` |
| `@Immutable` 엔티티에 `update` JPQL | `The query attempts to update an immutable entity` |
| `createNativeQuery("select current_timestamp")` | `java.time.OffsetDateTime` |

네 번째가 실무에서 가장 자주 걸려요. 다른 트랜잭션에서 받은 메뉴를 그대로 새 주문에 넣는 코드예요. 이렇게 고쳐요.

```java
@Transactional
public Long addToSet(Long menuId) {
    Menu menu = em.getReference(Menu.class, menuId);     // 이 트랜잭션의 엔티티로
    MenuSet set = new MenuSet(menu);
    em.persist(set);
    return set.getId();
}
```

그리고 애초에 `@ManyToOne`에 `cascade = PERSIST`가 필요한지 다시 봐요. 메뉴는 세트가 만들어 낼 대상이 아니니 **빼는 게 맞아요**([[09-11_영속성_전이와_고아_객체|09-11]]).

### 5.4 미리보기 — Boot 4.2에서 Hibernate 8 켜 보기 (실행 확인)

```groovy
ext['hibernate.version'] = '8.0.0.CR3'                  // 미리보기용. 운영에는 쓰지 않아요
ext['jakarta-persistence.version'] = '4.0.0-M8'
```

```java
@Service
class PointImportService {
    @PersistenceAgent private EntityAgent agent;        // Spring 7.1부터 주입
    @PersistenceContext private EntityManager em;

    @Transactional
    public void add(Point p) {
        agent.insert(p);                                // 바로 INSERT
        p.setAmount(1);
        agent.update(p);                                // 직접 불러야 UPDATE
        em.find(Point.class, p.getId());                // 같은 트랜잭션·같은 커넥션이라 보임
    }
}
```

| 확인한 것 | 결과 |
|---|---|
| Boot 4.2.1 + Hibernate 8.0.0.CR3 시작 | 됨 |
| `@PersistenceAgent`와 `@Autowired EntityAgent` | 둘 다 주입됨 |
| `agent.insert` 뒤 예외 | 함께 롤백 |
| Spring Data `save` · 파생 쿼리 · `Page` | 그대로 동작 |
| `em.get(Menu.class, 999L)` (JPA 4.0의 새 메서드) | `EntityNotFoundException` — 없으면 `null`이 아니라 **예외** |

[[09-18_대량_처리_성능|09-18]]에서는 `StatelessSession` 빈을 직접 등록했죠. JPA 4.0이 되면 그 설정 없이 표준 애노테이션으로 받게 돼요.

> [!example] 🧪 직접 해보기
> 1. 프로젝트에서 `getSingleResult`를 찾아 `NoResultException`을 잡는 곳을 `getSingleResultOrNull`로 바꿔 보세요.
> 2. enum용 `AttributeConverter`가 있다면 `@EnumeratedValue`로 바꾸고 DB 값이 그대로인지 확인해 보세요.
> 3. `grep -rn "unwrap(Session" src/`로 `Session`을 직접 쓰는 곳을 세어 보세요. 그 수가 업그레이드 난이도예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Hibernate 7부터 `save()`를 못 쓴다"
> **왜 그렇게 생각하기 쉬울까?** "save 제거"라는 제목의 글이 많아요.
> ✅ **사실**: 없어진 건 Hibernate **`Session.save()`** 예요. Spring Data의 `repository.save()`는 다른 메서드이고 그대로예요. 안에서 `persist`나 `merge`를 불러요([[10-08_SimpleJpaRepository_내부|10-08]]).

> [!failure] ❌ 오해 2: "컴파일되면 업그레이드 끝"
> **왜 그렇게 생각하기 쉬울까?** 없어진 메서드는 컴파일러가 다 찾아 주니까요.
> ✅ **사실**: 진짜 위험은 컴파일러가 못 보는 쪽이에요. 네이티브 쿼리 결과의 `(Timestamp) row[2]` 캐스팅, 준영속 `refresh`, JPQL 문자열은 **실행해야** 터져요.

> [!failure] ❌ 오해 3: "`EntityAgent`가 나오면 `EntityManager`는 옛것이 된다"
> **왜 그렇게 생각하기 쉬울까?** 새것이 옛것을 대신하는 경우가 많아서요.
> ✅ **사실**: 둘은 **다른 도구**예요. 요청 안에서 여러 엔티티가 얽혀 바뀌면 변경 감지가 있는 `EntityManager`가 편하고, 대량 저장이나 단순한 명령이면 `EntityAgent`가 예측하기 쉬워요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 네이티브 쿼리의 날짜 캐스팅
> **증상**: 통계 API만 `ClassCastException: OffsetDateTime cannot be cast to Timestamp`로 실패해요.
> **원인**: Hibernate 7은 네이티브 쿼리의 날짜를 `java.time`으로 돌려줘요.
> **해결**: 받는 타입을 `java.time`으로 바꿔요. 급하면 `hibernate.query.native.prefer_jdbc_datetime_types=true`로 되돌리고 나중에 고쳐요.

> [!warning] ⚠️ 함정 2: 조용히 무시되던 애노테이션이 오류가 됨
> **증상**: 시작할 때 매핑 오류가 나요.
> **원인**: 필드에 `@Id`를 붙인 엔티티인데 getter에 `@Column`이 있거나, `@Basic`과 `@ManyToOne`이 함께 붙은 경우처럼 예전에는 무시되던 실수를 7이 거절해요.
> **해결**: 오류가 가리키는 자리를 고쳐요. 그동안 **적용되지 않던** 설정이라, 고친 뒤 컬럼 제약이 실제로 달라지지 않는지 스키마도 확인해요.

> [!warning] ⚠️ 함정 3: 식별 관계의 cascade
> **증상**: 부모와 ID를 함께 쓰는 엔티티(`@Id @OneToOne`)를 저장하니 오류가 나요.
> **원인**: 예전에는 식별 관계에 `PERSIST`가 **자동으로** 전이됐는데, 7.0 마이그레이션 안내는 더는 그렇지 않다고 해요. 7.4.18에서 저장하지 않은 부모로 해 보니 `@Id`를 직접 붙인 연관은 `NullPointerException`으로 실패했고, `@MapsId`는 여전히 부모까지 저장됐어요(실행 확인).
> **해결**: 버전에 따라 달라지는 동작에 기대지 말고, 부모를 먼저 `persist`하거나 `cascade = PERSIST`를 **명시**해요.

> [!warning] ⚠️ 함정 4: 스키마 검사(`validate`) 실패
> **증상**: 엔티티는 그대로인데 `ddl-auto=validate`에서 타입이 다르다고 해요.
> **원인**: 7에서 기본 컬럼 타입이 몇 개 바뀌었어요. `char`·`Character`는 `varchar(1)`, Oracle의 `double`은 `binary_double`, 기본 타입 배열은 DB에 따라 JSON·XML이에요.
> **해결**: DB를 바꾸지 말고 `@JdbcTypeCode`나 `columnDefinition`으로 **지금 DB에 맞춰요**. 옮길지는 따로 정해요.

**업그레이드 체크리스트 (Boot 3.5 → 4)**

- [ ] Boot 3.5 최신 패치로 먼저 올리고 **deprecated 경고를 0으로** 만들기 (`-Xlint:deprecation`)
- [ ] `unwrap(Session` · `org.hibernate.annotations` · `createNativeQuery`를 검색해 목록 만들기
- [ ] Hibernate 전용 애노테이션을 4.3 표대로 바꾸기
- [ ] 준영속 엔티티를 받아 `refresh`·`lock`·`persist`하는 코드 찾기
- [ ] 네이티브 쿼리마다 **실제 DB로** 도는 테스트 하나씩 ([[11-08_Testcontainers|11-08 Testcontainers]])
- [ ] 주요 화면의 SQL 로그를 올리기 전후로 비교하기 (쿼리 수와 모양)
- [ ] 스키마는 `validate`로만 확인하고 변경은 마이그레이션 도구로 ([[08-14_DB_마이그레이션|08-14]])
- [ ] 함께 쓰는 라이브러리(Querydsl, 하이버네이트 확장)가 Hibernate 7을 지원하는지 확인 ([[09-19_Querydsl과_동적_쿼리|09-19]])

**JPA 4.0을 위해 지금 할 일**

- `@ManyToOne(fetch = LAZY)`를 **계속 명시**해요. 4.0은 기본값을 LAZY로 바꾸는 설정을 주지만, 켜지 않으면 여전히 EAGER예요.
- 수정·삭제 쿼리와 조회 쿼리를 한 메서드에서 섞지 않아요. 4.0은 둘을 `Statement`와 `TypedQuery`로 나눠요.
- `Session` 대신 표준 `EntityManager`를 써 두면 다음 업그레이드가 가벼워요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 스프링이 `EntityAgent`를 준비하는 방법 (펼치기)
> ```java
> // AbstractEntityManagerFactoryBean
> /** JPA 4.0 EntityAgent class, if available. */
> private static final @Nullable Class<?> ENTITY_AGENT_CLASS = EntityManagerFactoryUtils.getEntityAgentClass();
>
> this.sharedEntityManager = SharedEntityManagerCreator.createSharedEntityManager(this.entityManagerFactory);
> if (this.entityAgentInterface != null) {
>     this.sharedEntityAgent = SharedEntityManagerCreator.createSharedEntityAgent(this.entityManagerFactory);
> }
> ```
> - 스프링은 `EntityAgent` 클래스를 **컴파일할 때 참조하지 않고 이름으로** 찾아요. 없으면(JPA 3.2) `null`로 두고 넘어가요. 그래서 7.1 하나로 JPA 3.2와 4.0을 모두 지원해요.
> - Hibernate 쪽 어댑터는 `getEntityAgentInterface()`로 `StatelessSession`을 돌려줘요. 그래서 Hibernate 8에서 주입된 프록시는 `StatelessSession`이기도 해요.
>
> 📁 `org/springframework/orm/jpa/AbstractEntityManagerFactoryBean.java` · `org/springframework/orm/jpa/vendor/HibernateJpaVendorAdapter.java`

> [!info]- 🔬 소스 코드로 확인 2 — 트랜잭션에 붙는 순간: `HibernateJpaDialect` (펼치기)
> ```java
> public StatelessSession deriveEntityAgent(EntityManager entityManager, @Nullable Map<?, ?> properties) {
>     StatelessSession entityAgent = entityManager.unwrap(Session.class).statelessWithOptions().connection().open();
>     …
> }
> ```
> `connection()`은 "부모 세션의 커넥션을 **함께 쓴다**"는 뜻이에요. 그래서 5.4에서 `agent`가 넣은 행을 `em`이 바로 보고, 예외가 나면 함께 롤백됐어요.
>
> 📁 `org/springframework/orm/jpa/vendor/HibernateJpaDialect.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 시기 | 핵심 |
> |---|---|---|
> | Hibernate 6.0 | 2022 | 쿼리 엔진(SQM)을 새로 씀. `jakarta` 패키지 |
> | Hibernate 6.6 | 2024 | Boot 3.4·3.5가 사용. 지금은 제한 지원 |
> | JPA 3.2 | 2024 | Jakarta EE 11. 이 장의 4.2 |
> | Hibernate 7.0 | 2025 | JPA 3.2, 옛 `Session` 메서드 제거, 라이선스를 Apache 2.0으로 |
> | Hibernate 7.4 | 2026 | Boot 4.1·4.2가 사용. 컬렉션 페치 페이징을 SQL로 |
> | Hibernate 8.0 | CR3 (2026-12-11) | JPA 4.0, 플러시 순서를 관계 그래프로 계산, HQL 안전 모드 |
> | Spring Framework 7.1 | 2026 | `@PersistenceAgent` 주입 등 JPA 4.0·Hibernate 8 **선택 지원** |

- **왜 옛 메서드를 지웠을까?** `save`와 `persist`, `update`와 `merge`가 비슷한데 미묘하게 달라 20년 동안 같은 질문이 반복됐어요. 표준과 겹치는 길을 없애 **하나의 이름에 하나의 뜻**만 남긴 거예요.
- **왜 `EntityAgent`가 이제야 표준이 됐을까?** 영속성 컨텍스트 없이 일하고 싶다는 요구가 레코드, 함수형 스타일, Jakarta Data(리포지토리 표준)와 함께 커졌기 때문이에요. Jakarta Data의 리포지토리는 이 방식을 바탕으로 해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Boot 4 = JPA 3.2 + Hibernate 7. 4.1부터 7.4.
> - 3.2에서 바로 쓰기: `getSingleResultOrNull`, `@EnumeratedValue`, 레코드 임베디드, `union`, `nulls last`.
> - 7에서 막힌 것: `save`·`update`, 준영속 `refresh`·`lock`, 준영속에 `PERSIST` 전이.
> - 컴파일러가 못 찾는 것: 네이티브 쿼리의 날짜 타입, JPQL 문자열, 스키마 타입.
> - 다음은 JPA 4.0의 `EntityAgent`. 기억하지 않고 바로 실행. 대체가 아니라 **추가**.
> - 🔑 **한 문장 암기**: "**퇴근한 직원은 뒷문 말고 정문(`merge`)으로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[09-04_엔티티_생명주기와_플러시|09-04 준영속과 merge]], [[09-18_대량_처리_성능|09-18 StatelessSession]]
- 이 장을 기반으로 하는 개념: [[10-01_Spring_Data_철학과_리포지토리|10-01 Spring Data]] → [[10-08_SimpleJpaRepository_내부|10-08 save의 내부]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 메뉴 테이블이 비어 있어요. 두 줄의 결과는 각각 무엇일까요?

```java
em.createQuery("select m from Menu m where m.id = 1", Menu.class).getSingleResultOrNull();
em.createQuery("select m from Menu m where m.id = 1", Menu.class).getSingleResult();
```

> [!success]- 정답과 해설
> 첫 줄은 `null`, 둘째 줄은 `NoResultException`이에요. 결과가 **둘 이상**이면 둘 다 `NonUniqueResultException`이에요. `OrNull`은 없을 때만 봐 줘요.

**문제 2. (버그 찾기)** Boot 4로 올린 뒤 세트 메뉴 등록이 `EntityExistsException: Detached entity passed to persist`로 실패해요. 왜일까요?

```java
public Long create(Long menuId) {                      // @Transactional 없음
    Menu menu = menuService.find(menuId);              // 여기서 트랜잭션이 끝남
    return setService.save(new MenuSet(menu));         // MenuSet.menu에 cascade = PERSIST
}
```

> [!success]- 정답과 해설
> `menu`는 첫 트랜잭션이 끝나 **준영속**이에요. `persist(set)`이 `PERSIST`를 `menu`로 전이하면서 준영속 엔티티를 저장하려 해요.
> 고치기: ① `cascade = PERSIST`를 지워요. 메뉴는 세트가 만들 대상이 아니에요. 지우면 준영속 참조라도 ID만 써서 외래 키를 채울 수 있어요. ② 더 깔끔하게는 `create`에 `@Transactional`을 붙이거나, 저장하는 트랜잭션 안에서 `getReference(menuId)`로 얻어요.

**문제 3. (설계 선택)** Boot 3.5로 운영 중인 서비스예요. 네이티브 쿼리가 120개, Hibernate 전용 애노테이션이 많고 통합 테스트는 거의 없어요. 어떤 순서로 올릴까요?

> [!success]- 정답과 해설
> **테스트부터**예요. 네이티브 쿼리 문제는 컴파일러가 못 찾으니, 쿼리마다 "실행해서 매핑까지 되는지"만 보는 가벼운 테스트를 Testcontainers로 먼저 만들어요. 3.5 위에서 초록색으로 만든 뒤, 전용 애노테이션을 3.5에서도 되는 새 이름(`@SQLRestriction` 등)으로 바꿔요. 그다음 Boot 4로 올려요. 이러면 실패가 "업그레이드 때문"임이 분명해져요. 한 번에 다 바꾸면 원인을 가를 수 없어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Hibernate 7에서 달라진 점을 설명해 주세요.
> Jakarta Persistence 3.2를 구현하며 Java 17 이상을 요구합니다. `Session`의 `save`, `update`, `saveOrUpdate`, `delete` 같은 레거시 메서드가 제거되어 표준 메서드를 사용해야 합니다. 준영속 엔티티에 대한 `refresh`와 `lock`이 예외로 바뀌었고, 네이티브 쿼리의 날짜 결과가 `java.time` 타입으로 반환됩니다.
> ↳ **꼬리 질문**: 준영속 엔티티를 수정하려면 어떻게 하나요? → 다시 조회해 변경 감지를 이용하거나 `merge`를 호출하고 반환된 영속 엔티티를 사용합니다.

> [!question]- Q. JPA 3.2에서 추가된 기능 중 유용한 것은 무엇인가요?
> 결과가 없을 때 `null`을 반환하는 `getSingleResultOrNull`, enum의 저장 값을 지정하는 `@EnumeratedValue`, 레코드를 임베디드 타입으로 사용하는 기능이 있습니다. JPQL에는 `union`과 `intersect`, `nulls first/last`, 문자열 함수가 추가되어 네이티브 쿼리에 의존하던 일부 경우를 대체할 수 있습니다.

> [!question]- Q. `EntityAgent`는 무엇이고 `EntityManager`와 어떻게 다른가요?
> Jakarta Persistence 4.0에서 도입되는 인터페이스로, 영속성 컨텍스트 없이 `insert`, `update`, `delete`, `upsert`를 호출 즉시 데이터베이스에 실행합니다. 변경 감지와 1차 캐시, 영속성 전이가 없어 수정하려면 명시적으로 호출해야 합니다. 대량 처리나 단순 명령에 적합하며 `EntityManager`를 대체하는 것이 아니라 함께 사용합니다.

---

## ✅ 셀프 체크

- [ ] Boot 버전마다 어떤 Hibernate를 쓰는지 알고 업그레이드 범위를 정할 수 있다
- [ ] JPA 3.2의 새 기능 세 가지를 코드로 쓸 수 있다
- [ ] 준영속 엔티티에 하면 안 되는 일을 말할 수 있다
- [ ] 컴파일러가 찾지 못하는 업그레이드 위험을 테스트로 잡을 계획을 세울 수 있다
- [ ] `EntityAgent`가 어울리는 자리를 설명할 수 있다

## 📚 참고 자료

- [Hibernate ORM 7.0 Migration Guide](https://docs.hibernate.org/orm/7.0/migration-guide/)
- [Hibernate ORM 8.0 — What's New](https://docs.hibernate.org/orm/8.0/whats-new/) · [8.0 Migration Guide](https://docs.hibernate.org/orm/8.0/migration-guide/)
- [Hibernate ORM Releases](https://hibernate.org/orm/releases/) — 지원 상태와 날짜
- [Jakarta Persistence 4.0 Milestone 1 — In Relation To](https://in.relation.to/2026/01/20/JPA-4-M1/)
- [Spring Framework 7.1 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes)
- 소스 대조: `spring-orm` 7.1.1 — `jpa/AbstractEntityManagerFactoryBean`, `jpa/vendor/HibernateJpaDialect`, `jpa/vendor/HibernateJpaVendorAdapter` · 4.1의 버전은 각 `spring-boot-dependencies` pom에서 확인
- 실행 확인: `Ch20`(Boot 4.2.1 · Hibernate 7.4.18 — 5.1~5.3 전부), `Ch20h`(같은 Boot에 Hibernate 8.0.0.CR3 · JPA 4.0.0-M8 — 5.4), `Ch20b`·`Ch20c`(연습문제 2, 함정 3). 함정 2·4와 JPA 4.0의 LAZY 기본값 설정은 마이그레이션 안내와 공식 글을 정리한 것으로 직접 실행하지 않았어요. JPA 4.0은 아직 정식이 아니라 바뀔 수 있어요

---

⬅️ 이전: [[09-19_Querydsl과_동적_쿼리|09-19 Querydsl과 동적 쿼리]] · 🗺 [[09-00_JPA와_Hibernate_개요|파트 지도]] · ➡️ 다음: [[10-01_Spring_Data_철학과_리포지토리|10-01 Spring Data 철학과 Repository 추상화]]
