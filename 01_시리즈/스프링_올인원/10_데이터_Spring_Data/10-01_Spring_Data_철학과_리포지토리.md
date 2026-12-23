---
id: "10-01"
title: "Spring Data 철학과 Repository 추상화"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 완료
star: true
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data JPA 4.2.1 · H2 2.5 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-01. Spring Data 철학과 Repository 추상화 ⭐ 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 인터페이스만 선언했는데 구현체는 누가 만들까?
>
> 이 장을 마치면,
> - 리포지토리 인터페이스가 **언제, 무엇으로 진짜 객체가 되는지** 설명할 수 있어요
> - 메서드 호출이 **쿼리 메서드 · 기본 구현 · 내 코드** 중 어디로 가는지 **예측할 수 있어요**
> - `CrudRepository`부터 `JpaRepository`까지 **무엇을 상속할지 고를 수 있어요**
> - 시작할 때 나는 리포지토리 오류를 **읽고 고칠 수 있어요**
> - Spring Data의 모듈 구조와 **버전 읽는 법**(릴리스 트레인)을 알 수 있어요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[01-04_프록시_기술|01-04 JDK 동적 프록시]], [[09-02_JPA_아키텍처|09-02 EntityManager]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Spring Data는 "저장소에 접근하는 코드는 **대부분 똑같다**"에서 출발해요. 우리는 인터페이스만 쓰고, 앱이 시작할 때 `RepositoryFactory`가 그 인터페이스를 구현한 **JDK 프록시**를 만들어 빈으로 등록해요. 호출이 들어오면 프록시가 **이름으로 만든 쿼리**, **기본 구현**(`SimpleJpaRepository`), **내가 쓴 조각** 가운데 알맞은 곳으로 보내요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **철학과 Repository** — 09 파트에서는 `EntityManager`를 직접 불렀어요. 이제 그 위에 얹는 층을 배워요. 이 장에서 프록시의 정체를 알고 나면, 다음 장의 `findByName…`도 마법이 아니라 규칙으로 보여요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **리포지토리(repository)** | 엔티티를 넣고 꺼내는 창구. 컬렉션처럼 쓰는 저장소 |
| **`Repository<T, ID>`** | Spring Data의 최상위 표시용 인터페이스. 메서드가 없음 |
| **프록시(proxy)** | 인터페이스를 대신 구현한 가짜 객체. 호출을 가로채 알맞은 곳에 넘김 |
| **`SimpleJpaRepository`** | JPA용 기본 구현. `save`, `findById`가 실제로 들어 있는 클래스 |
| **쿼리 메서드** | 이름이나 `@Query`로 쿼리가 정해지는 메서드 |
| **조각(fragment)** | 내가 직접 구현해 리포지토리에 붙이는 작은 인터페이스 + 클래스 |
| **릴리스 트레인** | 여러 Spring Data 모듈을 맞춰서 한꺼번에 내는 버전 묶음. 예: 2026.1 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**에 엔티티가 열 개 있어요. `EntityManager`로 DAO를 만들면 이런 클래스가 열 개예요.

```java
@Repository
class MenuDao {
    @PersistenceContext EntityManager em;

    void save(Menu m)            { em.persist(m); }
    Menu find(Long id)           { return em.find(Menu.class, id); }
    List<Menu> findAll()         { return em.createQuery("select m from Menu m", Menu.class).getResultList(); }
    void delete(Menu m)          { em.remove(m); }
    List<Menu> findByName(String n) {
        return em.createQuery("select m from Menu m where m.name = :n", Menu.class).setParameter("n", n).getResultList();
    }
}
// OrderDao, MemberDao, CategoryDao … 이름만 다른 같은 코드 😱
```

그래서 다들 `GenericDao<T, ID>`를 직접 만들었어요. 회사마다 모양이 달랐고, MongoDB나 Redis를 붙이면 처음부터 다시 만들어야 했어요.

**해결 아이디어**: ① 뻔한 메서드는 **미리 구현해 두고**, ② 단순한 조회는 **메서드 이름만 보고** 쿼리를 만들고, ③ 이 방식을 **저장소가 달라도 똑같이** 쓰게 하자. 개발자는 인터페이스만 쓰면 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 리포지토리 인터페이스는 **"이런 일을 해 주세요"라고 적은 구인 공고**예요. 사람은 아직 없어요.
>
> - 가게를 열 때 **인력 회사**(`RepositoryFactory`)가 공고를 보고 **안내 직원**(프록시)을 한 명 보내요.
> - 손님이 "라떼라는 이름의 메뉴 찾아 주세요"(`findByName`)라고 하면, 안내 직원은 공고를 받을 때 미리 적어 둔 **요령 쪽지**를 보고 처리해요.
> - "이 메뉴 저장해 주세요"(`save`)라고 하면 **베테랑 직원**(`SimpleJpaRepository`)에게 넘겨요.
> - 공고에 특별히 적은 일(`hello`)은 **내가 추천한 사람**(`Impl`)에게 넘겨요.
>
> **비유와 실제가 다른 점**: 인력 회사는 일을 시키는 순간이 아니라 **가게 문을 열기 전에** 요령 쪽지를 다 만들어요. 그래서 공고에 오타가 있으면 손님을 받기도 전에 가게를 못 열어요(5.4). 좋은 일이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 그림으로 보기 🎬

![[10-01-repository-proxy.svg]]

1. **① 선언** — 우리가 쓴 건 인터페이스뿐이에요.
2. **② 시작할 때** — `RepositoryFactory`가 인터페이스를 읽어 엔티티 타입을 알아내고, 쿼리 메서드를 미리 해석한 뒤, 프록시를 만들어 빈으로 등록해요.
3. **③ `findByName`** — 쿼리 메서드 목록에 있으니 준비해 둔 쿼리를 실행해요.
4. **④ `save`** — 물려받은 메서드라 기본 구현이 처리해요.
5. **⑤ `hello`** — 내가 붙인 조각의 구현이 처리해요.

### 4.2 호출이 지나가는 길

프록시 안에는 인터셉터가 줄지어 있어요. 바깥부터 차례로 지나가요([[04-03_스프링_AOP_구조|04-03]]의 그 프록시예요).

```text
menuRepository.findByName("라떼")
  │
  ├─ 락·힌트 정보 보관        CrudMethodMetadata…        @Lock, @QueryHints를 읽어 둠
  ├─ 예외 변환               PersistenceExceptionTranslation…   JPA 예외 → DataAccessException
  ├─ 트랜잭션                TransactionInterceptor      @Transactional 처리
  ├─ 인터페이스 default 메서드인가?  → 그 자리에서 실행
  ├─ 쿼리 메서드인가?         QueryExecutorMethodInterceptor    → 준비한 쿼리 실행하고 끝
  └─ 구현이 있는 조각은?       ImplementationMethodExecution…    → 내 Impl 또는 SimpleJpaRepository
```

### 4.3 무엇을 상속할까

```text
Repository<T, ID>                       표시만. 메서드 0개
  ├─ CrudRepository                     save, findById, delete, count …  (목록은 Iterable)
  │    └─ ListCrudRepository            같은 일, 목록이 List                (3.0부터)
  ├─ PagingAndSortingRepository         findAll(Sort), findAll(Pageable)
  │    └─ ListPagingAndSortingRepository
  └─ JpaRepository                      위의 List 버전 전부 + flush, saveAndFlush, deleteAllInBatch, getReferenceById …
```

| 고르기 | 이럴 때 |
|---|---|
| `JpaRepository` | 대부분의 JPA 앱. 편하고 다 있음 |
| `ListCrudRepository` | JPA 전용 기능이 필요 없거나 JDBC·MongoDB와 모양을 맞추고 싶을 때 |
| `Repository`를 상속해 **필요한 메서드만 적기** | 지우면 안 되는 데이터, 조회 전용. **할 수 있는 일을 줄이는** 설계 |

메서드를 많이 물려받으면 팀원 누구나 `deleteAll()`을 부를 수 있어요. 막고 싶으면 처음부터 안 보이게 하는 게 가장 확실해요(5.3).

### 4.4 모듈과 릴리스 트레인

```text
             Spring Data Commons   (Repository, 쿼리 메서드 해석, 페이징, 프로젝션, Auditing …)
        ┌───────────┬───────────┼────────────┬───────────────┐
      JPA         JDBC·R2DBC    MongoDB       Redis       Elasticsearch …     저장소별 "번역기"
```

공통 규칙은 Commons에 있고, 저장소 모듈은 그걸 JPQL·SQL·MongoDB 쿼리로 번역해요. 그래서 `findByName`은 어디서나 `findByName`이에요. 다만 **저장소의 성격까지 같아지는 건 아니에요**. MongoDB에는 조인이 없고 Redis는 조건 검색이 약해요.

모듈마다 버전 번호가 달라서 **2026.1** 같은 연도 이름으로 묶어요. 2026.1.1에는 Commons·JPA·JDBC·Redis 4.2.1, MongoDB·REST 5.2.1, Elasticsearch 6.2.1이 들어 있어요. Boot가 이 묶음을 골라 주니, 모듈 버전을 하나씩 적지 않아요.

---

## 5. 🟡 코드로 보기

> Spring Boot 4.2.1 + Spring Data JPA 4.2.1 + H2에서 실행했어요.

### 5.1 인터페이스 하나로 (실행 확인)

```java
public interface MenuRepository extends JpaRepository<Menu, Long>, MenuExtra {     // ①
    List<Menu> findByName(String name);                                            // ② 쿼리 메서드

    default Menu require(long id) {                                                // ③ default 메서드
        return findById(id).orElseThrow(() -> new NoSuchElementException("menu " + id));
    }
}

public interface MenuExtra { String hello(); }                                     // ④ 조각
class MenuExtraImpl implements MenuExtra {
    public String hello() { return "fragment"; }
}
```

① 제네릭 `<Menu, Long>`에서 엔티티와 ID 타입을 읽어요. ② 이름이 곧 쿼리예요([[10-02_쿼리_메서드|10-02]]). ③ 자주 쓰는 "없으면 예외"를 인터페이스에 바로 적을 수 있어요. ④ 인터페이스 이름 + `Impl`이면 자동으로 찾아 붙여요([[10-07_커스텀_리포지토리|10-07]]).

`@Repository`나 `@EnableJpaRepositories`를 쓰지 않았어요. Boot가 메인 클래스의 패키지 아래에서 `Repository`를 상속한 인터페이스를 찾아 줘요.

### 5.2 주입받은 객체의 정체 (실행 확인)

```java
System.out.println(menuRepository.getClass());                    // jdk.proxy2.$Proxy103
Advised proxy = (Advised) menuRepository;
System.out.println(proxy.getTargetSource().getTarget());          // …SimpleJpaRepository@20a3321a
for (Advisor a : proxy.getAdvisors()) System.out.println(a.getAdvice().getClass().getSimpleName());
```

```text
CrudMethodMetadataPopulatingMethodInterceptor
PersistenceExceptionTranslationInterceptor
TransactionInterceptor
DefaultMethodInvokingMethodInterceptor
QueryExecutorMethodInterceptor
ImplementationMethodExecutionInterceptor
```

빈 정의에 적힌 클래스는 `MenuRepository`가 아니라 **`JpaRepositoryFactoryBean`** 이에요. `FactoryBean`([[02-12_컨테이너_확장_포인트|02-12]])이 프록시를 만들어 내놓는 구조예요. 스택 트레이스에서 리포지토리 이름 대신 `$Proxy103`과 인터셉터가 보이는 이유이기도 해요.

### 5.3 할 수 있는 일 줄이기 (실행 확인)

```java
@NoRepositoryBean                                                    // ① 이건 빈으로 만들지 마
public interface ReadOnlyRepository<T, ID> extends Repository<T, ID> {
    Optional<T> findById(ID id);
    List<T> findAll();
    long count();
}

public interface SalesReportRepository extends ReadOnlyRepository<SalesReport, Long> {}
```

`SalesReportRepository`로는 `save`도 `delete`도 **부를 수 없어요**. 메서드 이름과 모양이 `CrudRepository`와 같으면 기본 구현이 그대로 처리해 줘요. ①을 빠뜨리면 스프링 데이터가 이 인터페이스도 리포지토리로 만들려다 실패해요.

```text
IllegalArgumentException: Not a managed type: class java.lang.Object
```

`T`가 무엇인지 모르니 `Object`를 엔티티로 여긴 거예요.

### 5.4 오타는 시작할 때 드러난다 (실행 확인)

```java
List<Menu> findByNmae(String name);        // name을 nmae로
// 앱이 시작되지 않아요
// PropertyReferenceException: No property 'nmae' found for type 'Menu'; Did you mean 'name'
```

DAO에 문자열 JPQL을 쓰면 그 메서드를 **부를 때** 터졌을 오류예요. 리포지토리는 시작할 때 모든 쿼리 메서드를 검사해요. `@Query`에 적은 JPQL도 마찬가지로 검사해요.

### 5.5 실무 예제 — 서비스에서 쓰기

```java
@Service
@Transactional(readOnly = true)
public class MenuService {
    private final MenuRepository menus;

    public MenuService(MenuRepository menus) { this.menus = menus; }

    public MenuView get(long id) {
        return MenuView.from(menus.require(id));
    }

    @Transactional                                                   // ①
    public void changePrice(long id, int price) {
        menus.require(id).changePrice(price);                        // ② save 없음
    }

    @Transactional
    public void order(long menuId, int quantity) {
        Menu menu = menus.require(menuId);
        menu.sell(quantity);
        salesLog.save(new SalesLog(menu, quantity));                 // ③ 두 작업이 한 트랜잭션
    }
}
```

① 트랜잭션 경계는 **서비스**에 둬요. 기본 구현의 메서드에도 `@Transactional`이 붙어 있지만, 그건 메서드 하나짜리예요. ② 영속 엔티티는 변경 감지로 저장돼서 `save`가 필요 없어요([[09-03_영속성_컨텍스트|09-03]]). ③ 서비스에 트랜잭션이 없으면 두 줄이 **따로** 커밋돼요.

> [!example] 🧪 직접 해보기
> 1. 내 프로젝트의 리포지토리를 주입받아 `getClass()`와 `getAdvisors()`를 출력해 보세요.
> 2. `ReadOnlyRepository`에서 `@NoRepositoryBean`을 지우고 오류 메시지를 읽어 보세요.
> 3. `repository.save(null)`을 부르고 스택 트레이스에서 인터셉터 이름을 찾아보세요. 어떤 예외로 바뀌어 나오나요? (`InvalidDataAccessApiUsageException`)

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Data가 구현 클래스 소스를 생성한다"
> **왜 그렇게 생각하기 쉬울까?** "구현을 만들어 준다"고 하니까요.
> ✅ **사실**: 일반 실행에서는 소스가 없어요. 메모리에 **JDK 프록시**가 하나 있고, 호출을 나눠 줄 뿐이에요. 진짜로 소스를 만드는 건 AOT 모드예요([[10-09_AOT_리포지토리|10-09]]).

> [!failure] ❌ 오해 2: "Spring Data JPA가 JPA를 대신한다"
> **왜 그렇게 생각하기 쉬울까?** `EntityManager`를 볼 일이 거의 없어서요.
> ✅ **사실**: 리포지토리 밑에서 `EntityManager`와 Hibernate가 그대로 일해요. N+1, 변경 감지, 플러시도 똑같이 일어나요. 문제가 생기면 09 파트의 지식으로 풀어야 해요.

> [!failure] ❌ 오해 3: "저장소를 바꿔도 리포지토리 코드는 그대로다"
> **왜 그렇게 생각하기 쉬울까?** 인터페이스 모양이 같으니까요.
> ✅ **사실**: 바뀌지 않는 건 **사용법**이에요. 트랜잭션, 조인, 일관성, 쿼리 성능은 저장소마다 달라요. JPA에서 MongoDB로 옮기면 데이터 모델부터 다시 짜야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 리포지토리를 찾지 못함
> **증상**: `required a bean of type 'MenuRepository' that could not be found`.
> **원인**: 인터페이스가 메인 클래스의 패키지 **밖에** 있어요. 멀티 모듈에서 자주 생겨요.
> **해결**: 메인 클래스를 공통 상위 패키지에 두거나 `@EnableJpaRepositories(basePackages = …)`와 `@EntityScan`을 **함께** 지정해요. 하나만 적으면 `Not a managed type`이 나요.

> [!warning] ⚠️ 함정 2: 여러 저장소 모듈을 함께 쓸 때
> **증상**: JPA와 Redis를 함께 넣었더니 시작 로그에 `Multiple Spring Data modules found, entering strict repository configuration mode`가 나오고 어떤 리포지토리가 빠져요.
> **원인**: 모듈이 둘 이상이면 인터페이스가 어느 쪽 것인지 **확실할 때만** 만들어요.
> **해결**: `JpaRepository`처럼 모듈 전용 인터페이스를 상속하거나, 엔티티에 `@Entity`·`@RedisHash`를 붙이거나, 패키지를 나눠요. 안 쓰는 쪽은 `spring.data.redis.repositories.enabled=false`로 꺼요.

> [!warning] ⚠️ 함정 3: 엔티티마다 리포지토리
> **증상**: `OrderItemRepository.delete(item)`을 부른 곳 때문에 주문 총액이 틀려요.
> **원인**: 주문을 거치지 않고 주문 항목을 직접 고쳤어요.
> **해결**: 리포지토리는 **함께 바뀌어야 하는 덩어리의 대표**(애그리거트 루트)에만 만들어요([[19-02_DDD와_스프링|19-02]]). 주문 항목은 `Order`를 통해서만 바꿔요.

> [!warning] ⚠️ 함정 4: 서비스 없이 컨트롤러에서 바로 사용
> **증상**: 두 번의 저장 중 하나만 성공한 데이터가 생겨요.
> **원인**: 리포지토리 메서드마다 따로 트랜잭션이 돌아요.
> **해결**: 저장이 둘 이상이면 서비스의 `@Transactional`로 묶어요.

**베스트 프랙티스**

- 기본은 `JpaRepository`, **지우면 안 되는 데이터**는 좁은 인터페이스로 시작해요.
- `findById(id).orElseThrow(…)`가 반복되면 `default` 메서드로 모아요.
- 리포지토리에는 **저장과 조회만** 둬요. "할인 계산" 같은 업무 규칙은 엔티티나 서비스에 있어야 해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 프록시를 조립하는 곳: `RepositoryFactorySupport#getRepository` (펼치기)
> ```java
> RepositoryMetadata metadata = getRepositoryMetadata(repositoryInterface);     // 제네릭에서 엔티티·ID 타입
> …
> Object target = getTargetRepository(information);                             // SimpleJpaRepository 생성
> RepositoryComposition compositionToUse = composition.append(RepositoryFragment.implemented(target));
> validate(information, compositionToUse);
>
> ProxyFactory result = new ProxyFactory();
> result.setTarget(target);
> result.setInterfaces(repositoryInterface, Repository.class, TransactionalProxy.class);
> …
> postProcessors.forEach(processor -> processor.postProcess(result, information));      // 예외 변환, 트랜잭션
> …
> result.addAdvice(new QueryExecutorMethodInterceptor(information, …));                  // 쿼리 메서드
> result.addAdvice(new ImplementationMethodExecutionInterceptor(information, compositionToUse, …));
> return (T) result.getProxy(classLoader);
> ```
> - 04 파트에서 배운 `ProxyFactory`를 그대로 써요. 스프링 AOP를 이해했다면 새로 배울 게 없어요.
> - 기본 구현도 조각(`RepositoryFragment`) 목록의 **맨 뒤에** 붙어요. 그래서 내 조각이 `save`를 다시 구현하면 내 것이 먼저 선택돼요.
> - 각 단계가 `StartupStep`으로 기록돼, 리포지토리가 많아 시작이 느릴 때 어디서 시간이 가는지 볼 수 있어요.
>
> 📁 `org/springframework/data/repository/core/support/RepositoryFactorySupport.java`

> [!info]- 🔬 소스 코드로 확인 2 — 쿼리 메서드냐 아니냐: `QueryExecutorMethodInterceptor` (펼치기)
> ```java
> private @Nullable Object doInvoke(MethodInvocation invocation) throws Throwable {
>     Method method = invocation.getMethod();
>     if (hasQueryFor(method)) {
>         RepositoryMethodInvoker invocationMetadata = invocationMetadataCache.get(method);
>         …
>         return invocationMetadata.invoke(…, invocation.getArguments());       // 여기서 끝
>     }
>     return invocation.proceed();                                              // 다음 인터셉터로
> }
> ```
> `hasQueryFor`가 보는 목록은 **생성자에서** 모든 쿼리 메서드를 해석해 채워 둔 것이에요. 5.4의 오타가 시작할 때 드러난 이유예요.
>
> 📁 `org/springframework/data/repository/core/support/QueryExecutorMethodInterceptor.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 2011 | Spring Data 시작. 그 전의 오픈소스 Hades를 JPA 모듈로 | NoSQL이 늘던 때 "저장소가 달라도 같은 방식"을 목표로 |
> | Spring Data 3.0 (2022) | `ListCrudRepository`, `ListPagingAndSortingRepository` | `Iterable` 대신 `List` |
> | Spring Data 4.0 (2025.1) | AOT 리포지토리, null 안전성(JSpecify) | 시작할 때 할 일을 빌드 때로 ([[10-09_AOT_리포지토리\|10-09]]) |
> | Spring Data 4.1 (2026.0) | `PropertyPath.of(Person::getName)` 같은 **타입 안전 경로** | 문자열 필드 이름의 오타를 컴파일러가 잡음 |
> | Spring Data 4.2 (2026.1) | JPA 4.0·Hibernate 8 선택 지원, `@Query`의 `name`·`countName`이 없는 쿼리를 가리키면 **시작 실패** | 예전에는 조용히 다른 쿼리로 대신했음 |

- **왜 인터페이스일까?** 구현을 바꿔 끼우기 쉽고, 테스트에서 가짜를 넣기 쉽고, 무엇보다 **"무엇을 하는지"만 남아** 읽기 좋아요. "어떻게"는 프레임워크가 책임져요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 인터페이스 → 시작할 때 `RepositoryFactory` → **JDK 프록시** 빈.
> - 호출의 세 갈래: 쿼리 메서드 / 기본 구현 `SimpleJpaRepository` / 내 조각 `Impl`.
> - 오타는 **시작할 때** 드러나요. 공통 부모에는 `@NoRepositoryBean`.
> - 다 주지 말고 필요한 것만: 좁은 인터페이스도 설계예요.
> - 2026.1 = 모듈 버전 묶음. Boot가 골라 줘요.
> - 🔑 **한 문장 암기**: "**공고만 붙이면, 안내 직원이 알맞은 사람에게 연결.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[04-03_스프링_AOP_구조|04-03 프록시 구조]], [[02-12_컨테이너_확장_포인트|02-12 FactoryBean]], [[09-02_JPA_아키텍처|09-02 EntityManager]]
- 이 장을 기반으로 하는 개념: [[10-02_쿼리_메서드|10-02 쿼리 메서드]] → [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리]] → [[10-08_SimpleJpaRepository_내부|10-08 SimpleJpaRepository 내부]]

---

## 11. 🏋️ 연습 문제

**문제 1. (흐름 추적)** 아래 네 호출은 각각 어디에서 처리될까요?

```java
menuRepository.count();
menuRepository.findByName("라떼");
menuRepository.require(1);
menuRepository.hello();
```

> [!success]- 정답과 해설
> `count` → 기본 구현 `SimpleJpaRepository`. `findByName` → 쿼리 메서드 실행기. `require` → 인터페이스의 `default` 메서드가 실행되고, 그 안의 `findById`는 **다시 프록시를 거쳐** 기본 구현으로 가요. `hello` → `MenuExtraImpl`.

**문제 2. (버그 찾기)** 시작할 때 `Not a managed type: class com.cafe.menu.Menu`가 나요. `Menu`에는 `@Entity`가 있어요. 무엇을 의심할까요?

> [!success]- 정답과 해설
> 리포지토리는 찾았는데 **엔티티는 스캔되지 않은** 상태예요. `@EnableJpaRepositories(basePackages = "com.cafe")`만 적고 `@EntityScan`을 빠뜨린 경우가 가장 많아요. 메인 클래스가 `com.cafe.app`에 있으면 엔티티 스캔은 그 아래만 봐요. `@EntityScan("com.cafe")`를 더하거나 메인 클래스를 `com.cafe`로 올려요. 드물게는 `javax.persistence.Entity`를 임포트한 옛 코드일 때도 있어요.

**문제 3. (설계 선택)** 회계 장부(`LedgerEntry`)는 추가와 조회만 되고 수정·삭제는 절대 안 돼요. 리포지토리를 어떻게 만들까요?

> [!success]- 정답과 해설
> `Repository<LedgerEntry, Long>`를 상속하고 `LedgerEntry save(LedgerEntry e)`, `findById`, 기간 조회만 적어요. `delete…`가 없으니 코드로 지울 길이 없어요. 하지만 `save`는 수정에도 쓰이니 엔티티에 **세터를 두지 않고** `@Immutable`이나 `updatable = false`로 막아요. 마지막으로 DB 계정의 권한에서도 UPDATE·DELETE를 빼요. 앱의 실수는 앱 밖에서도 한 번 더 막아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Data JPA에서 인터페이스만 정의해도 동작하는 이유를 설명해 주세요.
> 애플리케이션이 시작될 때 스프링 데이터가 `Repository`를 상속한 인터페이스를 스캔해 `JpaRepositoryFactoryBean`을 빈으로 등록합니다. 이 팩토리가 인터페이스를 구현하는 JDK 동적 프록시를 생성합니다. 호출이 들어오면 쿼리 메서드는 미리 해석한 쿼리로 실행하고, 기본 제공 메서드는 `SimpleJpaRepository`에, 직접 구현한 메서드는 해당 구현체에 위임합니다.
> ↳ **꼬리 질문**: 메서드 이름에 오타가 있으면 언제 알 수 있나요? → 시작 시점에 쿼리 메서드를 모두 해석하므로 애플리케이션이 시작되지 않고 오류가 발생합니다.

> [!question]- Q. `CrudRepository`와 `JpaRepository`의 차이는 무엇인가요?
> `CrudRepository`는 저장소에 관계없이 기본 CRUD를 제공하는 공통 인터페이스입니다. `JpaRepository`는 여기에 페이징과 정렬, `flush`, `saveAndFlush`, 배치 삭제, `getReferenceById` 같은 JPA 전용 기능을 더하고 목록을 `List`로 반환합니다. JPA에 의존하고 싶지 않거나 기능을 제한하려면 더 상위의 인터페이스를 선택합니다.

> [!question]- Q. 리포지토리는 엔티티마다 하나씩 만들어야 하나요?
> 그렇지 않습니다. 함께 변경되어야 하는 객체 묶음인 애그리거트의 루트에만 만드는 것이 좋습니다. 예를 들어 주문 항목은 주문을 통해서만 변경해야 주문 총액 같은 규칙을 지킬 수 있으므로 별도 리포지토리를 두지 않습니다. 조회 전용 목적이라면 예외적으로 둘 수 있습니다.

> [!question]- Q. 리포지토리 메서드에 이미 트랜잭션이 있는데 서비스에도 필요한가요?
> 필요합니다. 기본 구현의 트랜잭션은 메서드 하나에 대한 것이라 여러 저장이 각각 커밋됩니다. 업무 단위로 원자성을 보장하려면 서비스 메서드에 `@Transactional`을 선언해 하나의 트랜잭션으로 묶어야 합니다.

---

## ✅ 셀프 체크

- [ ] 리포지토리 프록시가 만들어지는 시점과 재료를 설명할 수 있다
- [ ] 메서드 호출이 어디로 가는지 예측할 수 있다
- [ ] 상황에 맞는 부모 인터페이스를 고를 수 있다
- [ ] `Not a managed type`과 `No property … found`의 원인을 말할 수 있다
- [ ] 릴리스 트레인 버전이 무엇을 묶는지 설명할 수 있다

## 📚 참고 자료

- [Spring Data 2026.1.0 generally available](https://spring.io/blog/2026/11/19/spring-data-2026-1-0-generally-available/)
- [Spring Data 2026.0 Release Notes](https://github.com/spring-projects/spring-data-commons/wiki/Spring-Data-2026.0-Release-Notes) · [2026.1 Release Notes](https://github.com/spring-projects/spring-data-commons/wiki/Spring-Data-2026.1-Release-Notes)
- 소스 대조: `spring-data-commons` 4.2.1 — `repository/core/support/RepositoryFactorySupport`, `QueryExecutorMethodInterceptor` · `spring-data-bom` 2026.1.1
- 실행 확인: `Ch101`(프록시와 인터셉터, 조각, `default` 메서드), `Ch101b`(오타, `@NoRepositoryBean`, 조회 전용 인터페이스) — Boot 4.2.1 · H2. 5.5와 함정 1~4는 구조를 설명하는 예로, 따로 실행하지 않았어요

---

⬅️ 이전: [[09-20_Hibernate_7과_JPA_변화|09-20 Hibernate 7과 JPA 3.2 · 4.0 변화]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-02_쿼리_메서드|10-02 쿼리 메서드]]
