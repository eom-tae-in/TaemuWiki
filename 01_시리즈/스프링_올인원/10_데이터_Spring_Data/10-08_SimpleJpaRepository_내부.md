---
id: "10-08"
title: "Spring Data JPA 내부: SimpleJpaRepository"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data JPA 4.2.1 · Hibernate 7.4.18 · H2 2.5와 PostgreSQL 16 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-08. Spring Data JPA 내부: SimpleJpaRepository

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: save·findById·deleteById는 내부에서 무엇을 할까?
>
> 이 장을 마치면,
> - `save`가 `persist`와 `merge` 가운데 **무엇을 부를지 예측할 수 있어요**
> - 직접 정한 ID에서 **쿼리가 두 배**가 되는 문제를 고칠 수 있어요
> - `deleteById`, `deleteAll`, `deleteAllInBatch`의 **쿼리 수를 셀 수 있어요**
> - 리포지토리와 서비스의 `@Transactional`이 **어떻게 겹치는지** 설명할 수 있어요
> - 기본 메서드에 락이나 페치 조인을 **덧붙일 수 있어요**
>
> ⏱ 30분 · 난이도 🔴 심화 · 선수 지식: [[09-04_엔티티_생명주기와_플러시|09-04 엔티티 생명주기]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리 프록시]], [[08-07_트랜잭션_전파|08-07 트랜잭션 전파]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: `SimpleJpaRepository`는 `EntityManager`를 부르는 **얇은 껍질**이에요. `save`는 새것이면 `persist`, 아니면 `merge`를 불러요. `deleteById`는 **먼저 찾고** 지워요. 클래스 전체가 `readOnly = true`이고 바꾸는 메서드만 풀려 있어요. 이 몇 줄을 알면 "왜 select가 나가지?"의 대부분이 풀려요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **SimpleJpaRepository 내부** — 10-01에서 "기본 메서드는 `SimpleJpaRepository`가 처리한다"고만 했어요. 이제 그 클래스를 열어 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`SimpleJpaRepository`** | `JpaRepository`의 기본 구현 클래스 |
| **`isNew`** | "이 엔티티는 아직 DB에 없는 새것인가?"라는 판단 |
| **`persist`** | 새 엔티티를 영속 상태로 만드는 것. 결과는 insert |
| **`merge`** | 이미 있을지 모르는 엔티티의 값을 **영속 객체에 복사**하는 것. 보통 select가 먼저 나감 |
| **`JpaEntityInformation`** | 엔티티의 ID, 버전, 새것 여부를 알려 주는 안내원 |
| **할당 ID** | DB가 아니라 앱이 직접 정하는 ID. 쿠폰 코드, UUID 등 |
| **벌크 삭제** | `delete from …` 한 문장으로 여러 줄을 지우는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 쿠폰 1만 장을 넣는 배치예요. 코드는 한 줄인데 로그가 이상해요.

```java
couponRepository.saveAll(coupons);
```

```text
select … from coupon where code=?      ← 왜 읽지?
select … from coupon where code=?
… (1만 번)
insert into coupon …
```

아무도 조회를 시키지 않았어요. `EntityManager`를 직접 쓰던 시절에는 `persist`라고 적었으니 이런 일이 없었어요. `save`라는 **친절한 이름**이 안쪽의 선택을 가렸어요.

**해결 아이디어**: 마법처럼 보이는 메서드는 **소스를 한 번 읽는 것**이 가장 빨라요. `SimpleJpaRepository`의 핵심 메서드는 대부분 열 줄이 안 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카페 멤버십 카드의 **접수 직원**을 떠올려요.
>
> - **`save` + 새 손님** = 신청서에 회원 번호가 비어 있어요. "새 회원이시네요." 바로 등록(`persist`)해요.
> - **`save` + 번호가 적힌 신청서** = "이미 회원이신가 봐요." 장부를 **먼저 찾아본 뒤**(select) 내용을 옮겨 적어요(`merge`). 처음 오신 손님인데 번호를 직접 정해 오면 헛걸음이 생겨요.
> - **`Persistable`** = 신청서에 "신규입니다"라고 **직접 표시하는 칸**. 직원이 장부를 안 뒤져요.
> - **`deleteById`** = "123번 탈퇴요." 카드를 찾아서 딸린 쿠폰까지 확인하고 하나씩 파기해요.
> - **`deleteAllInBatch`** = 상자째 파쇄기에. 빠르지만 딸린 것은 신경 쓰지 않아요.
>
> **비유와 실제가 다른 점**: 직원은 옮겨 적은 뒤 신청서를 돌려주지만, `merge`는 신청서가 아니라 **장부 쪽 객체**를 돌려줘요. 신청서를 더 고쳐도 장부는 안 바뀌어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 `save`의 갈림길

```mermaid
flowchart TB
    S["save(entity)"] --> P{"Persistable을<br/>구현했나?"}
    P -->|예| Q{"entity.isNew()"}
    P -->|아니오| V{"@Version 필드가<br/>있나? (래퍼 타입)"}
    V -->|예| VN{"버전이 null?"}
    V -->|아니오| I{"ID가 null?<br/>(기본 타입이면 0?)"}
    Q -->|true| N["persist → insert"]
    VN -->|예| N
    I -->|예| N
    Q -->|false| M["merge → select, 그리고 insert나 update"]
    VN -->|아니오| M
    I -->|아니오| M
```

### 4.2 메서드별로 하는 일

| 메서드 | `EntityManager`로 옮기면 | 나가는 쿼리 |
|---|---|---|
| `save` (새것) | `persist` | insert |
| `save` (아님) | `merge` | select + (다르면) update |
| `findById` | `find` | select (1차 캐시에 있으면 0) |
| `getReferenceById` | `getReference` | **0**. 프록시만 줌 |
| `existsById` | `select count(*) … where id=?` | select |
| `deleteById` | `find` + `remove` | select + delete |
| `deleteAll(목록)` | 하나씩 `delete` | 건수만큼 |
| `deleteAllInBatch(목록)` | `delete … where id in (…)` | **1** |
| `findAllById` | `where id in (…)` | 1 |

### 4.3 클래스에 붙은 트랜잭션

```java
@Repository
@Transactional(readOnly = true)              // 기본은 읽기 전용
public class SimpleJpaRepository<T, ID> implements JpaRepositoryImplementation<T, ID> {
    @Transactional                           // 바꾸는 메서드만 풀어 줌
    public <S extends T> S save(S entity) { … }
```

서비스에 트랜잭션이 **없으면** 메서드마다 자기 트랜잭션을 열고 닫아요. **있으면** 거기에 참여해요. 참여할 때는 바깥 설정이 이겨요. 그래서 서비스의 쓰기 트랜잭션 안에서 부른 `findAll`은 `readOnly`가 아니에요.

---

## 5. 🟡 코드로 보기

### 5.1 네 가지 엔티티를 저장해 보기 (실행 확인)

```java
@Entity class Auto   { @Id @GeneratedValue Long id; … }                         // DB가 정하는 ID
@Entity class Code   { @Id String code; … }                                     // 할당 ID
@Entity class CodeV  { @Id String code; @Version Long version; … }              // 할당 ID + 버전
@Entity class CodeP implements Persistable<String> { @Id String code; … }       // 할당 ID + 직접 답하기
```

```text
save(new Auto("a"))         insert
save(new Code("A", "a"))    select, insert      ← 헛걸음
save(new CodeV("A", "a"))   insert
save(new CodeP("A", "a"))   insert
```

`@Version`이 있으면 ID가 채워져 있어도 버전이 비었으니 새것으로 봐요. 낙관적 락과 헛걸음 방지를 **한 번에** 얻는 셈이에요.

### 5.2 `Persistable`로 고치기 (실행 확인)

```java
@Entity
public class Coupon implements Persistable<String> {
    @Id private String code;
    @Transient private boolean isNew = true;             // 만들면 새것

    @Override public String getId() { return code; }
    @Override public boolean isNew() { return isNew; }

    @PostLoad @PostPersist
    void markNotNew() { this.isNew = false; }            // 읽어 왔거나 저장했으면 새것이 아님
}
```

PostgreSQL 16에 1만 건을 `saveAll`한 결과예요. 배치 크기는 100, 네 번 되풀이한 뒤의 값이에요.

| | 시간 | 준비한 문장 수 |
|---|---|---|
| 할당 ID 그대로 (`merge`) | 651 ms | 10,001 |
| `Persistable` (`persist`) | **76 ms** | **1** |

같은 컴퓨터 안의 DB라 이 정도예요. 네트워크를 건너면 select 1만 번의 왕복이 그대로 더해져요. Auditing을 쓴다면 `createdAt == null`로 답하는 방법도 있어요([[10-06_Auditing과_도메인_이벤트|10-06]]).

### 5.3 `merge`의 세 가지 함정 (실행 확인)

```java
Code given = new Code("A", "1");
Code managed = codeRepository.save(given);        // merge
given.setName("인자 수정");                         // ① 무시됨
managed.setName("반환값 수정");                     // DB에 저장된 값
```

```text
같은 객체? false     DB의 이름: 반환값 수정
```

- **① 넘긴 객체는 준영속 그대로예요.** 반드시 **반환값**을 써요.
- **② 비워 둔 필드는 `null`로 덮여요.** `new Code("A", null)`을 저장하니 이름이 `null`이 됐어요. 화면에서 받은 일부 값으로 엔티티를 만들어 `save`하면 나머지가 지워져요. 수정은 **조회해서 바꾸기**로 해요.
- **③ 자동 생성 ID에 없는 번호를 넣으면 예외예요.** 예전에는 조용히 새로 넣었지만 이제는 막아요.

```text
auto.setId(99L); autoRepository.save(auto);
ObjectOptimisticLockingFailureException: Row was already updated or deleted by another transaction …
```

### 5.4 이미 영속이면 `save`는 필요 없다 (실행 확인)

```java
@Transactional
public void rename(Long id, String name) {
    Auto auto = autoRepository.findById(id).orElseThrow();
    auto.setName(name);
    autoRepository.save(auto);          // 있어도 없어도 쿼리는 같음
}
```

영속 상태의 엔티티를 `save`하면 `merge`가 불리지만 이미 관리 중이라 **아무 일도 안 해요**. update는 커밋할 때 변경 감지가 내보내요. 다만 도메인 이벤트를 쓴다면 `save`가 필요해요([[10-06_Auditing과_도메인_이벤트|10-06]]).

### 5.5 삭제 네 가지 (실행 확인)

자식이 둘 딸린(`cascade = ALL`) 엔티티를 지웠어요.

```text
deleteById(1)
    select … from auto where id=?
    select … from child where auto_id=?         ← 딸린 것을 읽고
    delete from child where id=?  (× 2)
    delete from auto where id=?

deleteAllInBatch(목록)
    delete from auto where id in (?, ?, ?)      ← 한 번에. cascade 없음

deleteById(없는 번호)     select 한 번, 예외 없음
delete(new Auto())        쿼리 없음 (새것은 지울 게 없음)
```

1만 건을 지울 때 PostgreSQL에서 하나씩은 1,049ms, `deleteAllByIdInBatch`는 422ms였어요. 벌크는 두 가지를 기억해요.

- 자식이 있으면 **외래 키 제약**에 걸려요. 자식부터 지우거나 DB의 `on delete cascade`를 써요.
- 영속성 컨텍스트는 몰라요. 지운 뒤에 `em.contains(menu)`를 물어보니 여전히 `true`였어요.

### 5.6 기본 메서드에 덧붙이기 (실행 확인)

리포지토리에 **같은 메서드를 다시 선언**하면 애노테이션을 얹을 수 있어요. 구현은 여전히 `SimpleJpaRepository`예요.

```java
public interface MenuRepository extends JpaRepository<Menu, Long> {
    @Override @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Menu> findById(Long id);

    @Override @EntityGraph(attributePaths = "category")
    List<Menu> findAll();
}
```

```text
findById   select … from menu where id=? for update
findAll    select … from menu m left join category c on c.id=m.category_id
```

실제로는 `findById`에 늘 락을 거는 건 과해요. `findWithLockById`처럼 **이름을 따로** 지어 필요한 곳에서만 써요.

### 5.7 읽기 전용 안에서 `save`하면 (실행 확인)

```java
@Transactional(readOnly = true)
public void wrong() { repository.save(new Entity()); }
```

| ID 방식 | H2 | PostgreSQL |
|---|---|---|
| IDENTITY | **저장됨** | `cannot execute INSERT in a read-only transaction` |
| SEQUENCE | **조용히 저장 안 됨** 😱 | `cannot execute nextval() in a read-only transaction` |

H2의 SEQUENCE가 가장 무서워요. 예외도 없이 데이터만 사라져요. `readOnly`이면 Hibernate가 flush를 안 하기 때문이에요. IDENTITY는 번호를 받으려고 insert를 바로 보내서 저장돼 버려요. **테스트는 실제로 쓰는 DB로** 해야 하는 이유가 또 하나 늘었어요([[11-08_Testcontainers|11-08]]).

> [!example] 🧪 직접 해보기
> 1. 할당 ID를 쓰는 엔티티를 찾아 `save` 로그를 보세요. select가 먼저 나가나요?
> 2. IDE에서 `SimpleJpaRepository`를 열어 `save`, `deleteById`, `delete`를 읽어 보세요. 5분이면 충분해요.
> 3. `logging.level.org.springframework.orm.jpa=debug`를 켜고 서비스를 불러 보세요. `Creating new transaction`과 `Participating in existing transaction`이 어디서 나오나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "수정한 뒤에는 `save`를 꼭 불러야 한다"
> ✅ 트랜잭션 안에서 조회한 엔티티라면 변경 감지가 해요. `save`는 새것을 넣을 때 필요해요. 도메인 이벤트를 쓰는 엔티티만 예외로 약속해요.

> [!failure] ❌ 오해 2: "`deleteById`는 delete 한 번이다"
> ✅ 먼저 찾아요. `cascade`와 콜백이 동작하려면 엔티티가 있어야 하니까요. 정말 한 번으로 끝내려면 `@Modifying` 쿼리나 `deleteAllByIdInBatch(List.of(id))`를 써요.

> [!failure] ❌ 오해 3: "`saveAll`은 한 문장으로 넣는다"
> ✅ `for`문으로 `save`를 부를 뿐이에요. 묶어 보내기는 JDBC 배치 설정이 하는 일이에요([[09-18_대량_처리_성능|09-18]]). `saveAll`의 진짜 장점은 **트랜잭션 하나로** 묶인다는 점이에요.

> [!failure] ❌ 오해 4: "리포지토리에 `@Transactional`이 있으니 서비스에는 없어도 된다"
> ✅ 메서드마다 따로 커밋돼요. `findById`로 읽은 엔티티는 돌아오는 순간 준영속이 되니 바꿔도 저장되지 않아요. 업무 하나를 묶는 건 서비스의 몫이에요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: UUID를 앱에서 만들고 `save`
> **증상**: insert마다 select가 붙어요.
> **원인**: 생성자에서 `this.id = UUID.randomUUID()`를 넣으면 할당 ID예요. ID가 있으니 새것이 아니라고 봐요.
> **해결**: `Persistable`을 구현하거나 `@Version`을 둬요. 번호를 미리 알 필요가 없으면 `@GeneratedValue(strategy = UUID)`에 맡겨요.

> [!warning] ⚠️ 함정 2: 기본 타입 `@Version long`
> **증상**: 할당 ID에 버전을 두었는데도 select가 나가요.
> **원인**: 기본 타입은 `null`이 될 수 없어 버전으로 판단하지 않고 ID로 돌아가요(8절).
> **해결**: `Long`으로 선언해요.

> [!warning] ⚠️ 함정 3: 요청 DTO를 엔티티로 바꿔 `save`
> **증상**: 이름만 고쳤는데 가격과 설명이 `null`이 됐어요.
> **원인**: `merge`는 **모든 필드**를 복사해요.
> **해결**: 조회한 엔티티에 필요한 값만 바꾸는 메서드(`menu.rename(name)`)를 둬요.

> [!warning] ⚠️ 함정 4: `deleteAll()`로 테스트 데이터 지우기
> **증상**: 테스트가 갈수록 느려져요.
> **원인**: `deleteAll()`은 **전부 읽은 뒤** 하나씩 지워요.
> **해결**: `deleteAllInBatch()`나 `truncate`를 써요. 운영 코드에서는 인자 없는 `deleteAll()`을 부를 일이 없어야 해요.

> [!warning] ⚠️ 함정 5: `getReferenceById`로 얻은 객체를 트랜잭션 밖에서
> **증상**: `LazyInitializationException`, 또는 나중에야 `EntityNotFoundException`.
> **원인**: 있는지 확인하지 않고 **프록시만** 줘요.
> **해결**: 연관을 이을 때(`order.setMember(memberRepository.getReferenceById(id))`)처럼 **내용이 필요 없을 때만** 써요([[09-10_프록시와_지연_로딩|09-10]]).

**베스트 프랙티스 정리**
- 할당 ID 엔티티에는 `Persistable`이나 `@Version Long`을 꼭 둬요.
- `save`의 **반환값**을 써요.
- 수정은 조회해서 바꾸기. `merge`를 노리고 `save`하지 않아요.
- 서비스 클래스에 `@Transactional(readOnly = true)`, 바꾸는 메서드에 `@Transactional`.
- 많이 지울 때는 벌크로, 딸린 것이 있으면 순서를 정해서.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `save`와 `deleteById`의 전부 (펼치기)
> ```java
> @Transactional
> public <S extends T> S save(S entity) {
>     Assert.notNull(entity, ENTITY_MUST_NOT_BE_NULL);
>     if (entityInformation.isNew(entity)) {
>         entityManager.persist(entity);
>         return entity;
>     } else {
>         return entityManager.merge(entity);
>     }
> }
>
> @Transactional
> public void deleteById(ID id) {
>     Assert.notNull(id, ID_MUST_NOT_BE_NULL);
>     findById(id).ifPresent(this::delete);           // 없으면 조용히 끝
> }
> ```
> 예전 버전의 `deleteById`는 없는 번호에 `EmptyResultDataAccessException`을 던졌어요. 지금은 조용히 지나가니, "없는 걸 지우려 했다"를 알아야 하면 먼저 확인해요.
>
> 📁 `org/springframework/data/jpa/repository/support/SimpleJpaRepository.java`

> [!info]- 🔬 소스 코드로 확인 2 — 새것인지 판단하기: `isNew` 세 곳 (펼치기)
> ```java
> // JpaPersistableEntityInformation : Persistable이면 엔티티의 답을 그대로
> public boolean isNew(T entity) { return entity.isNew(); }
>
> // JpaMetamodelEntityInformation : 버전이 있으면 버전으로
> public boolean isNew(T entity) {
>     if (versionAttribute.isEmpty()
>             || versionAttribute.map(Attribute::getJavaType).map(Class::isPrimitive).orElse(false)) {
>         return super.isNew(entity);                        // 버전이 없거나 기본 타입이면 ID로
>     }
>     …
>     return versionAttribute.map(it -> wrapper.getPropertyValue(it.getName()) == null).orElse(true);
> }
>
> // AbstractEntityInformation : ID로
> ID id = getId(entity);
> if (!idType.isPrimitive()) return id == null;
> if (id instanceof Number n) return n.longValue() == 0L;
> ```
> 4.1의 그림이 이 세 클래스예요. DB를 보는 코드는 **한 줄도 없어요**. `isNew`는 추측이지 확인이 아니에요.
>
> 📁 `…/repository/support/JpaMetamodelEntityInformation.java`, `JpaPersistableEntityInformation.java`, `org/springframework/data/repository/core/support/AbstractEntityInformation.java`

> [!info]- 🔬 소스 코드로 확인 3 — `delete`가 조심스러운 이유: `doDelete` (펼치기)
> ```java
> if (entityInformation.isNew(entity)) {
>     return false;                                          // 저장한 적 없으면 할 일 없음
> }
> if (entityManager.contains(entity)) {
>     entityManager.remove(entity);                          // 영속이면 바로
>     return true;
> }
> T existing = (T) entityManager.find(type, entityInformation.getId(entity));
> if (existing != null) {
>     entityManager.remove(entityManager.merge(entity));     // 준영속이면 붙인 뒤에
>     return true;
> }
> return false;
> ```
> `EntityManager.remove`는 **영속 객체만** 지울 수 있어요. 그래서 준영속 객체를 넘기면 찾고, 붙이고, 지우는 세 단계를 거쳐요. `merge`를 하니 `@Version` 검사도 함께 돼요. 오래된 화면에서 온 삭제를 막아 주는 셈이에요.

> [!info]- 🔬 소스 코드로 확인 4 — 다시 선언한 메서드의 애노테이션은 어떻게 전달될까 (펼치기)
> ```java
> public Optional<T> findById(ID id) {
>     Class<T> domainType = getDomainClass();
>     if (metadata == null) {
>         return Optional.ofNullable(entityManager.find(domainType, id));
>     }
>     LockModeType type = metadata.getLockModeType();        // @Lock
>     Map<String, Object> hints = getHints();                // @QueryHints, @EntityGraph
>     return Optional.ofNullable(type == null
>             ? entityManager.find(domainType, id, hints)
>             : entityManager.find(domainType, id, type, hints));
> }
> ```
> `SimpleJpaRepository`는 내 인터페이스를 몰라요. 10-01에서 본 인터셉터 줄의 **첫 번째**(`CrudMethodMetadata…`)가 호출된 메서드의 애노테이션을 읽어 스레드에 걸어 두고, 여기서 `metadata`로 꺼내요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Data JPA 2.0 | `findOne` → `findById`, `delete(id)` → `deleteById` | `Optional` 도입, 이름 정리 |
> | Spring Data JPA 2.5 | `deleteAllInBatch`, `deleteAllByIdInBatch` 이름 정리 | `deleteInBatch`를 대신함 |
> | Spring Data JPA 2.7 | `getById` → `getReferenceById` | 프록시라는 뜻이 이름에 드러남 |
> | Spring Data JPA 3.0 | `deleteById`가 없는 번호에 예외를 던지지 않음 | 두 번 지워도 안전 |
> | Hibernate 6.6 이후 | 자동 생성 ID에 없는 번호로 `merge`하면 예외 | 예전에는 조용히 insert |

- **왜 `persist`와 `merge`를 숨겼을까?** Spring Data의 약속은 "컬렉션처럼 쓰는 저장소"예요. 컬렉션에 새것과 헌것을 구분해서 넣지는 않죠. MongoDB와 Redis에도 `save` 하나면 충분했어요. 이 단순함이 JPA에서만 `merge`라는 그늘을 만들었어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `save` = `isNew`면 `persist`, 아니면 `merge`.
> - `isNew` 순서: `Persistable` → `@Version`(래퍼) → ID.
> - 할당 ID는 `Persistable`이나 `@Version Long`으로 헛걸음을 막아요.
> - `merge`는 **반환값**이 진짜, 빈 필드는 `null`로 덮어요.
> - `deleteById` = 찾고 지우기, `…InBatch` = 한 문장.
> - 클래스는 `readOnly`, 바깥 트랜잭션이 있으면 거기에 참여.
> - 같은 메서드를 다시 선언해 `@Lock`, `@EntityGraph`를 얹어요.
> - 🔑 **한 문장 암기**: "**`save`는 새것이면 넣고, 아니면 찾아서 베낀다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[09-04_엔티티_생명주기와_플러시|09-04 엔티티 생명주기]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리 프록시]], [[08-08_롤백_규칙과_옵션|08-08 readOnly]]
- 이 장을 기반으로 하는 개념: [[10-09_AOT_리포지토리|10-09 AOT 리포지토리]] → [[11-07_데이터_계층_테스트|11-07 데이터 계층 테스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (쿼리 세기)** `Order`는 할당 ID(`String orderNo`)이고 `@Version Long version`이 있어요. 서비스에는 `@Transactional`이 있어요. 쿼리는 모두 몇 번일까요?

```java
Order o = orderRepository.save(new Order("A-1"));
o.pay();
orderRepository.save(o);
orderRepository.deleteById("A-1");
```

> [!success]- 정답과 해설
> 첫 `save`는 버전이 `null`이라 `persist`. 두 번째 `save`는 이미 영속이라 아무 일도 없어요. `deleteById`의 `find`는 1차 캐시에서 찾으니 select가 없어요. flush할 때 insert, 바뀐 것이 있으면 update, 그리고 delete예요. 그래서 select는 **0번**, 쓰기만 나가요. 같은 코드를 `@Transactional` 없이 부르면 메서드마다 컨텍스트가 새로 생겨 select가 여러 번 붙어요.

**문제 2. (버그 찾기)** 외부 상품 코드를 ID로 쓰는 `Product`를 매일 50만 건 갱신해요. "대부분은 이미 있는 상품"이에요. 누군가 5.2를 읽고 `Persistable`을 붙이면서 `isNew()`가 늘 `true`를 돌려주게 했어요. 무슨 일이 생길까요?

> [!success]- 정답과 해설
> 이미 있는 상품도 `persist`로 가서 **기본 키 중복 오류**가 나요. `@PostLoad`에서 `false`로 바꾸는 부분이 있어도, `new Product(code)`로 만든 객체는 읽어 온 것이 아니니 늘 새것이에요. 이런 "있으면 고치고 없으면 넣기" 작업에는 `save`가 맞지 않아요. PostgreSQL의 `insert … on conflict`, MySQL의 `on duplicate key update`를 `@NativeQuery`나 `JdbcTemplate` 배치로 써요.

**문제 3. (설계 선택)** 회원 탈퇴 시 회원 1명, 주소 3개, 찜 200개를 지워요. 주문은 남겨야 해요. `cascade`로 `delete(member)`를 부를까요, 직접 지울까요?

> [!success]- 정답과 해설
> 주소 3개는 회원의 일부이니 `cascade` + `orphanRemoval`로 맡겨도 좋아요. 찜 200개는 하나씩 지우면 select 1번에 delete 200번이에요. `@Modifying` 벌크로 먼저 지워요. 주문은 회원 번호만 가지고 있거나, 회원을 지우는 대신 **개인정보를 지운 껍데기**로 남겨요. 순서는 "찜 벌크 → flush/clear → 회원 삭제"로 한 트랜잭션 안에서 해요. 규칙은 간단해요. **적고 함께 사는 것은 `cascade`, 많은 것은 벌크.**

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Data JPA의 `save`는 내부에서 어떻게 동작하나요?
> 엔티티가 새것인지 판단해 새것이면 `persist`, 아니면 `merge`를 호출합니다. `Persistable`을 구현했으면 그 결과를 따르고, 그렇지 않으면 래퍼 타입의 버전 필드, 마지막으로 식별자가 null인지로 판단합니다. 데이터베이스를 조회해서 확인하지는 않습니다.
> ↳ **꼬리 질문**: 식별자를 직접 할당하면 어떤 문제가 있나요? → 식별자가 있으므로 새것이 아니라고 판단해 merge가 실행되고, 존재 확인을 위한 select가 먼저 나갑니다. `Persistable`을 구현하거나 버전 필드를 추가해 해결합니다.

> [!question]- Q. `deleteAll`과 `deleteAllInBatch`의 차이는 무엇인가요?
> `deleteAll`은 대상을 조회한 뒤 엔티티를 하나씩 삭제하므로 영속성 전이와 콜백이 동작하지만 건수만큼 쿼리가 실행됩니다. `deleteAllInBatch`는 하나의 delete 문으로 삭제해 빠르지만 전이와 콜백이 동작하지 않고 영속성 컨텍스트에 반영되지 않습니다.

> [!question]- Q. `persist`와 `merge`의 차이를 설명해 주세요.
> `persist`는 전달한 객체 자체를 영속 상태로 만듭니다. `merge`는 식별자로 영속 객체를 찾거나 새로 만들고 전달한 객체의 모든 값을 복사한 뒤 그 영속 객체를 반환합니다. 전달한 객체는 여전히 준영속 상태이므로 반환값을 사용해야 하고, 값이 비어 있는 필드는 null로 덮어쓰게 되므로 수정에는 변경 감지를 사용하는 것이 안전합니다.

> [!question]- Q. 리포지토리의 `@Transactional(readOnly = true)`와 서비스의 `@Transactional`은 어떻게 상호작용하나요?
> 리포지토리의 기본 전파 속성은 REQUIRED이므로 서비스에서 시작한 트랜잭션이 있으면 참여합니다. 이때 읽기 전용 여부는 바깥 트랜잭션의 설정을 따릅니다. 서비스에 트랜잭션이 없으면 리포지토리 메서드마다 별도의 트랜잭션이 시작되고 끝납니다.

---

## ✅ 셀프 체크

- [ ] `isNew`의 판단 순서를 말할 수 있다
- [ ] 할당 ID의 헛걸음을 고치는 두 방법을 쓸 수 있다
- [ ] `merge`의 반환값을 써야 하는 이유를 설명할 수 있다
- [ ] 삭제 메서드별 쿼리 수를 셀 수 있다
- [ ] 읽기 전용 트랜잭션 안의 `save`가 DB마다 다르게 되는 이유를 말할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-jpa` 4.2.1 — `repository/support/SimpleJpaRepository`, `JpaMetamodelEntityInformation`, `JpaPersistableEntityInformation` · `spring-data-commons` 4.2.1 — `repository/core/support/AbstractEntityInformation`
- 실행 확인: `Ch108`(저장·병합·삭제 쿼리), `Ch108b`(PostgreSQL 1만 건 시간), `Ch108c`(다시 선언한 메서드, 트랜잭션 참여), `Ch108d`(읽기 전용 안의 저장, H2와 PostgreSQL) — Boot 4.2.1. 연습 문제의 코드는 실행하지 않았어요

---

⬅️ 이전: [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리와 Fragment]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-09_AOT_리포지토리|10-09 AOT 리포지토리]]
