---
tags: [spring, database]
---
# 2부. 객체의 생명주기와 트랜잭션 안의 상태 ^part-2

이전: [[JPA-1부_코드_두_줄에서_시작하기|1부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-3부_정확한_엔티티와_키_설계|3부]]

> [!abstract] 2부에서 할 수 있게 되는 일
> 1부에서 "작업대"라고 불렀던 **영속성 컨텍스트**를 자세히 봐요. 어떤 객체가 작업대에 있고, 언제 올라가고 내려가며, 언제 SQL로 나가는지 예측하게 돼요. JPA에서 겪는 "저장이 안 돼요", "왜 SELECT가 먼저 나가죠?"의 대부분은 이 네 장 안에 답이 있어요.
>
> 먼저 알아야 할 것: [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]]의 네 실험, 커밋과 롤백의 차이

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]] | 같은 ID를 두 번 읽었는데 왜 같은 객체일까? | 네 가지 상태를 구분하고 SELECT 여부를 예측해요 |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]] | `save`는 INSERT일까, UPDATE일까? | `save`가 어느 길로 갈지 미리 말해요 |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] | 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? | flush가 일어나는 시점과 SQL 순서를 짚어요 |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]] | `clear`를 했더니 무엇이 사라졌을까? | 변경을 잃거나 남의 값을 덮는 코드를 찾아요 |

---

## 04장. 같은 ID를 두 번 읽었는데 왜 같은 객체일까? ^jpa-04

### 먼저 답부터

**영속성 컨텍스트가 "키와 객체"의 목록을 갖고 있어서, 이미 있는 키는 DB에 가지 않고 그 객체를 돌려줘요.**

![[jpa-04-1_키로_찾는_목록.svg]]

- 이 목록을 **1차 캐시**라고 불러요. 트랜잭션이 다르면 목록도 달라요.
- `find`는 목록에 있으면 끝나지만, **조건으로 찾는 JPQL은 매번 DB에** 가요.
- 이미 관리 중인 객체의 값은 다시 조회해도 바뀌지 않아요.

### 어떤 일이 있었나요

> `em.find(Station.class, id)`를 두 번 불렀더니 `==`가 `true`예요. DB에서 두 번 읽었다면 객체도 둘이어야 하지 않을까요?

이 장을 마치면 엔티티의 네 가지 상태를 구분하고, `find`, JPQL, `getReference`가 각각 언제 `SELECT`를 보내는지 예측할 수 있어요.

먼저 알면 좋은 것: 관리 상태와 변경 감지([[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]])

### 눈으로 따라가기: 트랜잭션이 다르면 객체도 달라요

#### 실행 직전: SELECT는 몇 번 나갈까요?

A/S1을 같은 트랜잭션에서 두 번 찾고, 다른 트랜잭션에서 한 번 더 찾아요. `==`의 결과와 `SELECT` 횟수를 예상해 보세요.

**코드: 같은 트랜잭션에서 두 번, 다른 트랜잭션에서 한 번**

```java src=Ch04IdentityTest#identity
Station[] kept = new Station[2];
tx.executeWithoutResult(status -> {
    kept[0] = em.find(Station.class, A_S1);
    Station again = em.find(Station.class, A_S1);
});
tx.executeWithoutResult(status -> kept[1] = em.find(Station.class, A_S1));
```

#### 실행 직후: "같다"에는 세 가지 뜻이 있어요

| 비교 | 같은 컨텍스트에서 두 번 | 다른 컨텍스트에서 다시 |
|---|---|---|
| 같은 객체인가 (`==`) | 같다 | **다르다** |
| DB에 갔나 | 처음 한 번만 | **또 한 번** |
| 값이 같은가 (키와 이름) | 같다 | 같다 |

서로 다른 트랜잭션에서 읽은 두 객체를 `==`로 비교하는 코드는 컴파일도 되고 가끔 통과도 해서 더 위험해요. 비교가 필요하면 키를 비교해요. `equals`를 만드는 법은 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]에서 다뤄요.

> [!quote]- 실행 기록 원본: 두 번 찾기와 새 컨텍스트에서 찾기
> ```text out=04-identity
> 같은 컨텍스트에서 두 번 find:  == true, SELECT 1번
> 새 컨텍스트에서 find:          == false, SELECT 1번
> 키가 같은가: true, 이름이 같은가: true
> ```

### 네 상태 가운데 관리 상태만 지켜봐요

![[jpa-04-2_엔티티의_네_가지_상태.svg]]

준영속에서 관리로 돌아가는 화살표가 **없어요.** `merge`는 준영속 객체를 되돌리는 대신 관리되는 다른 객체를 돌려주기 때문이에요.

| 상태 | 뜻 | `em.contains` | 필드를 바꾸면 |
|---|---|---|---|
| 비영속 (new) | 방금 `new`로 만든 객체. JPA는 존재를 몰라요 | `false` | 아무 일도 없어요 |
| 관리 (managed) | 영속성 컨텍스트에 등록된 객체 | `true` | `UPDATE`가 될 수 있어요 |
| 준영속 (detached) | 전에는 관리됐지만 지금은 아닌 객체. `clear`를 불러도 이 상태가 돼요 | `false` | 아무 일도 없어요 |
| 삭제 (removed) | 지우기로 표시한 객체 | `false` | 곧 `DELETE`돼요 |

상태가 바뀌는 순간과 SQL이 나가는 순간은 달라요. `persist` 직후에도 SQL은 없고 `flush`에서 `INSERT`가 나갔어요. `remove`도 표시만 해 두고 커밋할 때 `DELETE`가 나갔어요.

**정확히 말하면** 비영속과 준영속은 `contains`로 구분할 수 없어요. 차이는 **DB에 그 키의 행이 있느냐**인데, 객체만 봐서는 알 수 없어요. 이 애매함이 `save`가 `INSERT`인지 `UPDATE`인지의 문제로 이어져요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05|05장]]).

> [!quote]- 실행 기록 원본: 상태마다 `contains`와 그 사이에 나간 SQL
> 상태를 천천히 바꾸려고 `EntityManager`를 직접 만들었어요.
>
> ```java src=Ch04IdentityTest#states
> // 상태를 천천히 보려고 직접 만들어요
> try (EntityManager own = emf.createEntityManager()) {
>     own.getTransaction().begin();
>     Station s = new Station(new StationId("A", "S9"), "새 대여소");
>     show(log, own, s, "new로 만든 직후 (비영속)");
>     own.persist(s);
>     show(log, own, s, "persist 직후 (관리)");
>     own.flush();
>     show(log, own, s, "flush 직후 (관리)");
>     own.detach(s);
>     show(log, own, s, "detach 직후 (준영속)");
>     Station managed = own.merge(s);
>     show(log, own, managed, "merge가 돌려준 객체 (관리)");
>     own.remove(managed);
>     show(log, own, managed, "remove 직후 (삭제)");
>     own.getTransaction().commit();
>     show(log, own, managed, "커밋 뒤");
> }
> ```
>
> **결과**
>
> ```text out=04-states
> new로 만든 직후 (비영속): contains=false, 그 사이 SQL: 없음
> persist 직후 (관리): contains=true, 그 사이 SQL: 없음
> flush 직후 (관리): contains=true, 그 사이 SQL: INSERT
> detach 직후 (준영속): contains=false, 그 사이 SQL: 없음
> merge가 돌려준 객체 (관리): contains=true, 그 사이 SQL: SELECT
> remove 직후 (삭제): contains=false, 그 사이 SQL: 없음
> 커밋 뒤: contains=false, 그 사이 SQL: DELETE
> ```

### 다시 조회해도 관리 중인 객체의 값은 그대로예요

![[jpa-04-3_표는_새_이름_객체는_옛_이름.svg]]

내가 A/S1을 읽은 뒤, 다른 요청이 이름을 바꾸고 커밋까지 했어요. **JPQL**(표 대신 엔티티를 대상으로 쓰는 쿼리 언어, [[JPA-5부_조회를_설계하는_도구#^jpa-16|16장]])은 DB에 다녀오지만, 돌아온 행의 키가 목록에 이미 있으면 **관리 중인 객체를 그대로** 돌려줘요. 내가 고치던 값을 조회가 덮어쓰면 안 되기 때문이에요. 이름만 받으면 엔티티가 아니라 문자열이라서 DB가 준 값이 나와요.

**코드: 같은 행을 엔티티로도, 이름만으로도 받아요**

```java src=Ch04IdentityTest#jpql
TransactionTemplate readCommitted = new TransactionTemplate(tx.getTransactionManager());
readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

readCommitted.executeWithoutResult(status -> {
    Station first = em.find(Station.class, A_S1);
    // 다른 연결에서 바꾸고 커밋까지 해요
    renameFromAnotherTransaction("다른 요청이 바꾼 이름");

    Station fromJpql = em.createQuery("select s from Station s "
            + "where s.id = :id", Station.class)
            .setParameter("id", A_S1).getSingleResult();
    String nameOnly = em.createQuery("select s.nameKo from Station s "
            + "where s.id = :id", String.class)
            .setParameter("id", A_S1).getSingleResult();

    em.refresh(first);
});
```

**정확히 말하면** 이 실험은 격리 수준을 READ COMMITTED로 낮췄어요. MySQL의 기본값인 REPEATABLE READ에서는 같은 데이터를 다시 읽어도 처음 본 시점의 값을 돌려줘서, 다른 요청의 커밋이 아예 보이지 않아요. DB의 격리 수준과 1차 캐시는 **서로 다른 층의 장치**예요.

> [!quote]- 실행 기록 원본: 세 가지로 받은 이름
> ```text out=04-jpql
> SELECT 2번 실행
> 엔티티로 받기:   같은 객체 true, 이름 = 가람역
> 이름만 받기:     다른 요청이 바꾼 이름
> refresh 한 뒤:   다른 요청이 바꾼 이름
> ```

### getReference는 키만 아는 대리 객체를 줘요

![[jpa-04-4_키만_든_대리_객체.svg]]

외래키만 채우면 되고 값은 필요 없을 때 `SELECT` 한 번을 아낄 수 있어요. 대신 **없는 키로 불러도 그 순간에는 조용하고**, 값을 읽을 때 `EntityNotFoundException`이 나요.

**코드: 값을 읽을 때까지 기다리는 참조**

```java src=Ch04IdentityTest#reference
tx.executeWithoutResult(status -> {
    Station ref = em.getReference(Station.class, A_S1);
    ref.getId();
    ref.getNameKo();
});
tx.executeWithoutResult(status -> {
    Station ghost = em.getReference(Station.class, new StationId("A", "없음"));
    assertThatThrownBy(ghost::getNameKo)
            .isInstanceOf(EntityNotFoundException.class)
            .satisfies(e -> log.line("값을 읽는 순간 %s",
                    e.getClass().getSimpleName()));
});
```

| 방법 | `SELECT` | 없는 키 | 언제 쓰나 |
|---|---|---|---|
| `find` | 컨텍스트에 없을 때 1번 | `null` | 값을 읽거나 바꿀 때 |
| JPQL | 부를 때마다 | 빈 결과 또는 예외 | 키가 아닌 조건으로 찾을 때 |
| `getReference` | 값을 읽을 때 1번 | 나중에 예외 | 외래키만 채울 때 |

**정확히 말하면** 표준은 없는 키로 부르는 즉시 예외를 던지는 것도 허용해요. 값을 읽을 때 던진 것은 Hibernate에서 관찰한 결과예요.

> [!quote]- 실행 기록 원본: 참조를 받고, 번호를 읽고, 이름을 읽었을 때
> ```text out=04-reference
> getReference 직후   SELECT 0번, 진짜 Station 클래스인가 false, 초기화됐나 false
> getId() 뒤          SELECT 0번
> getNameKo() 뒤      SELECT 1번, 초기화됐나 true
> 이어서 find         같은 객체인가 true
> 없는 키도 참조는 만들어진다: A/없음
> 값을 읽는 순간 EntityNotFoundException
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 다른 요청의 변경을 확인하려고 `find`를 다시 불러요 | 1차 캐시에서 끝나요. DB에 가지 않아요 | `em.refresh(station)`을 쓰거나 새 트랜잭션에서 읽어요 |
| 1차 캐시를 성능 기능으로 기대해요 | 요청마다 컨텍스트가 새로 생겨서 다른 요청이 읽어 둔 대여소는 도움이 안 돼요 | 여러 요청이 함께 쓰는 캐시는 다른 장치예요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]]) |
| 저장하고 같은 트랜잭션에서 `find`로 확인하는 테스트를 써요 | 방금 넣은 객체를 돌려받아요. 표에 들어갔는지는 확인하지 못했어요 | `flush`하고 비운 뒤 읽거나 새 트랜잭션에서 읽어요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]]) |

### 더 나은 선택

| 상황 | 선택 | 이유 |
|---|---|---|
| 결제 시도를 저장하는데 대여는 키만 안다 | `getReference(Rental.class, id)` | 외래키를 채우는 데 대여의 값은 필요 없어요 |
| 결제 시도를 저장하면서 대여가 있는지 확인도 해야 한다 | `find` | 없는 키를 일찍 알아채요. 참조는 나중에 외래키 오류로 터져요 |
| 화면에 이름만 보여 준다 | 이름만 고르는 JPQL | 관리할 엔티티가 필요 없어요([[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]]) |
| 방금 다른 트랜잭션이 바꾼 값을 읽어야 한다 | `refresh` 또는 새 트랜잭션 | 컨텍스트는 먼저 읽은 객체를 지켜요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 두 번 찾는 실험에서 두 `find` 사이에 `em.clear()`를 넣으면 `==`와 `SELECT` 횟수가 어떻게 바뀔까요? [[JPA_연습문제#^ex-04|연습문제 04]] · [[JPA_연습문제_해설#^sol-04|해설 04]]

**면접 질문**: "JPA의 1차 캐시는 무엇이고, 애플리케이션 전체의 캐시와 어떻게 다른가요?"
- 꼬리 질문: JPQL로 조회해도 같은 객체가 나오는데, 그럼 JPQL도 SELECT를 생략하나요?
- 꼬리 질문: `find`와 `getReference`는 언제 다르게 쓰나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-04|면접 질문 04]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 한 영속성 컨텍스트 안에서는 키 하나에 객체도 하나예요.
2. `find`는 컨텍스트에 있으면 DB에 가지 않고, JPQL은 항상 DB에 가요.
3. 이미 관리 중인 객체의 값은 다시 조회해도 바뀌지 않아요. `refresh`가 필요해요.

**다음 장으로 넘어갈 기준**: 네 상태를 그림 없이 그리고, 각 상태에서 필드를 바꿨을 때 어떻게 되는지 말할 수 있으면 돼요.

### 출처

- 네 가지 상태와 전이: [Jakarta Persistence 3.2 명세 3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1929), `contains`의 판정은 [3.3.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#managed-instances)
- `getReference`가 예외를 던지는 시점: [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager)
- MySQL의 격리 수준: [InnoDB Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html)
- 직접 실행: `Ch04IdentityTest` 4개 테스트

---

## 05장. save는 INSERT일까, UPDATE일까? ^jpa-05

### 먼저 답부터

**`save`는 새것처럼 보이면 `persist`, 아니면 `merge`를 부르는 짧은 메서드예요.**

![[jpa-05-1_save는_갈림길이에요.svg]]

- 새것인지는 DB를 보지 않고 **버전이나 키가 비어 있는지**로 추측해요.
- 키를 직접 정하는 엔티티는 새 객체여도 `merge`로 가요.
- `merge`로 가면 **돌려받은 객체**를 써야 해요.

### 어떤 일이 있었나요

> 새 대여소를 `stations.save(...)`로 저장했는데 `SELECT`가 먼저 나가요. 또 다른 날에는 새 대여소를 등록했더니 **기존 대여소의 이름이 바뀌어** 버렸어요. `save`는 대체 무엇을 하는 걸까요?

이 장을 마치면 엔티티 클래스를 보고 `save`가 어느 길로 갈지, 어떤 SQL이 나갈지 미리 말할 수 있어요.

먼저 알면 좋은 것: `merge`가 값을 복사한 다른 객체를 돌려준다는 것([[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]])

### 눈으로 따라가기: 비어 있는 칸을 보고 새것이라고 추측해요

![[jpa-05-2_새것인지_보는_순서.svg]]

어느 규칙에도 "DB에 이 키가 있는지 확인한다"는 없어요.

**코드: `SimpleJpaRepository.save`의 핵심 (Spring Data JPA 4.1.3)**

```java
if (entityInformation.isNew(entity)) {
    entityManager.persist(entity);
    return entity;                          // 넘긴 객체를 그대로 돌려줘요
} else {
    return entityManager.merge(entity);     // 관리되는 다른 객체를 돌려줘요
}
```

#### 실행 직전: 새 객체 다섯 개 가운데 SELECT가 먼저 나가는 것은?

키와 버전을 다르게 선언한 엔티티 다섯 종류를 `save`했어요. 다섯 개 모두 **DB에 없는 새 객체**예요.

#### 실행 직후: 새 객체인데도 두 개는 merge로 가요

| 엔티티 | 비어 있는 칸 | 간 길 | `SELECT` | `INSERT` |
|---|---|---|---|---|
| 키를 DB가 만듦 | 키가 `null` | `persist` | 0번 | 1번 |
| 키를 직접 정함, 버전 없음 | **없음** | `merge` | **1번** | 1번 |
| 키를 직접 정함, 버전이 `Integer` | 버전이 `null` | `persist` | 0번 | 1번 |
| `Persistable`을 구현함 | `isNew()`가 `true` | `persist` | 0번 | 1번 |
| 키를 직접 정함, 버전이 `int` | **없음** (버전이 0) | `merge` | **1번** | 1번 |

버전이 `int`처럼 기본형이면 `null`일 수 없어서 판단에 쓰지 않고, 키를 보는 규칙으로 넘어가요. 우리 `Station`은 키를 직접 정하고 버전이 없는 엔티티라서 `merge`로 가요.

**정확히 말하면** 한 건이라면 `SELECT` 한 번이 큰 차이가 아니에요. 하지만 새 행 10만 개를 넣으면 쓸모없는 `SELECT`가 10만 번 더 나가요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]]). 키가 기본형(`long` 등)이면 `null` 대신 0일 때 새것으로 봐요.

> [!note]- 더 깊이: 다섯 종류의 엔티티를 선언한 코드
> 버전이 `int`인 엔티티는 두 번째 엔티티에 `@Version int version`만 더한 모양이에요.
>
> ```java src=Ch05NewDetectionTest#entities
> // 키를 DB가 만들어요
> @Entity(name = "GeneratedMemo") static class GeneratedMemo {
>     @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
>     String text;
> }
> 
> // 키를 우리가 정하고, 버전이 없어요
> @Entity(name = "AssignedMemo") static class AssignedMemo {
>     @Id String id;
>     String text;
> }
> 
> // 키를 우리가 정하고, null이 될 수 있는 버전이 있어요
> @Entity(name = "VersionedMemo") static class VersionedMemo {
>     @Id String id;
>     @Version Integer version;
>     String text;
> }
> 
> // 스스로 알려 줘요
> @Entity(name = "PersistableMemo") static class PersistableMemo implements Persistable<String> {
>     @Id String id;
>     String text;
>     @Transient boolean isNew = true;
> 
>     @Override public String getId() { return id; }
>     @Override public boolean isNew() { return isNew; }
>     // 저장했거나 읽어 왔으면 새것이 아니에요
>     @PostPersist @PostLoad void markNotNew() {
>         this.isNew = false;
>     }
> }
> ```

> [!quote]- 실행 기록 원본: 다섯 엔티티가 간 길과, 새 `Station`을 저장한 SQL
> ```text out=05-paths
> 생성 키, id=null: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> 직접 정한 키, 버전 없음: SELECT 1번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 false → merge
> 직접 정한 키, version=null: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> Persistable, isNew=true: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> 직접 정한 키, int 버전: SELECT 1번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 false → merge
> ```
>
> **새 대여소를 `save`와 `persist`로 저장하기**
>
> ```java src=Ch05SaveTest#new
> tx.executeWithoutResult(status -> {
>     Station input = new Station(new StationId("A", "S8"), "시장");
>     Station saved = stations.save(input);
> });
> tx.executeWithoutResult(status -> {
>     Station input = new Station(new StationId("A", "S9"), "운동장");
>     em.persist(input);
> });
> ```
>
> **결과**
>
> ```text out=05-new
> save:    넘긴 객체와 돌려받은 객체가 같은가 false, 관리 중인 쪽은 돌려받은 객체
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S8 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 시장 | S8 | A  → 바뀐 행 1
>  3  [commit]
> 
> persist: 관리 중인 쪽은 넘긴 객체
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 운동장 | S9 | A  → 바뀐 행 1
>  2  [commit]
> ```

### persist는 새것만 받고, merge는 있는 것도 덮어써요

| | `persist` | `merge` |
|---|---|---|
| 대상 | 새 객체 | 준영속 객체(또는 새 객체) |
| 넘긴 객체는 | 관리 상태가 돼요 | 그대로 관리 밖에 있어요 |
| 돌려주는 것 | 없음(`void`) | 값이 복사된 **관리되는 객체** |
| 먼저 `SELECT`하나 | 아니요 | 컨텍스트에 없으면 해요 |
| 같은 키의 행이 이미 있으면 | 기본키 중복으로 **실패** | 그 행을 **`UPDATE`** |

마지막 줄이 이 장에서 가장 위험한 실수로 이어져요.

![[jpa-05-3_새로_만들려다_덮어썼어요.svg]]

`save`는 이미 있는 가람역을 "실수로 만든 대여소"로 조용히 바꿔 놓았어요. 예외도 경고도 없어요. **"새로 만든다"라는 뜻이 분명한 코드라면 `persist`가 더 안전해요.**

**코드: 이미 있는지 묻지 않고 저장해요**

```java src=Ch05SaveTest#duplicate
tx.executeWithoutResult(status ->
        stations.save(new Station(new StationId("A", "S1"),
                "실수로 만든 대여소")));

assertThatThrownBy(() -> tx.executeWithoutResult(status ->
        em.persist(new Station(new StationId("A", "S2"), "실수로 만든 대여소"))))
        .satisfies(e -> log.line("persist는 %s", e.getClass().getSimpleName()));
```

> [!quote]- 실행 기록 원본: 덮어쓴 `save`와 거절당한 `persist`
> ```text out=05-duplicate
> save 뒤 A/S1의 이름    = 실수로 만든 대여소
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 실수로 만든 대여소 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> persist는 DataIntegrityViolationException
> persist 뒤 A/S2의 이름 = 도서관
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 실수로 만든 대여소 | S2 | A
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'A-S2' for key 'station.PRIMARY'
>  2  [rollback]
> ```

### save에 넘긴 객체를 계속 고치면 사라져요

![[jpa-05-4_돌려받은_객체를_버리면.svg]]

**코드: 돌려받은 객체를 버리고 넘긴 객체를 고쳐요**

```java src=Ch05SaveTest#returned
tx.executeWithoutResult(status -> {
    Station input = new Station(new StationId("A", "S8"), "시장");
    stations.save(input);             // 돌려받은 객체를 버렸어요
    input.rename("중앙 시장");         // 관리되지 않는 객체를 고쳤어요
});
```

**코드: 돌려받은 객체를 쓰면 저장돼요**

```java
Station saved = stations.save(input);
saved.rename("중앙 시장");
```

> [!quote]- 실행 기록 원본: 넘긴 객체를 고친 뒤 표에 남은 이름
> ```text out=05-returned
> DB의 이름 = 시장
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S8 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 시장 | S8 | A  → 바뀐 행 1
>  3  [commit]
> ```

### 버전을 빠뜨리면 이미 있는 행을 새것으로 봐요

| 저장한 것 | 추측 | 결과 |
|---|---|---|
| 이미 있는 행인데 화면이 버전을 안 보냄 (`null`) | 새것 | `INSERT`가 기본키 중복으로 실패. 데이터는 그대로예요 |
| 누군가 지운 행인데 버전이 0 | 전에 있던 것 | 행이 없어서 `OptimisticLockException` |

두 경우 모두 예외가 막아 줬어요. 특히 두 번째는, 버전이 없었다면 지운 행이 되살아나는 사고예요. 버전은 동시 수정뿐 아니라 이런 사고도 막아 줘요([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]).

**코드: 버전을 빠뜨린 화면의 값을 저장해요**

```java src=Ch05NewDetectionTest#null-version
v.run(em -> {
    VersionedMemo m = new VersionedMemo();
    m.id = "m1";
    m.text = "처음";
    em.persist(m);
});

// 화면에서 받은 값으로 만들었는데 version을 빠뜨렸어요
VersionedMemo fromForm = new VersionedMemo();
fromForm.id = "m1"; fromForm.text = "수정";
assertThatThrownBy(() -> v.run(em ->
        new JpaRepositoryFactory(em).getRepository(VersionedRepo.class)
                .save(fromForm)))
        .satisfies(e -> log.line("version=null인 채 save: %s",
                e.getClass().getSimpleName()));
```

> [!quote]- 실행 기록 원본: 버전이 비었을 때와, 이미 지워진 행일 때
> ```text out=05-null-version
> version=null인 채 save: RollbackException
>  1  insert into VersionedMemo (text,version,id) values (?,?,?)
>       바인딩 수정 | 0 | m1
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'm1' for key 'VersionedMemo.PRIMARY'
>  2  [rollback]
> 
> DB의 내용 = 처음
> 
> 이미 지워진 행을 version=0으로 save: OptimisticLockException
>  1  select vm1_0.id,vm1_0.text,vm1_0.version from VersionedMemo vm1_0 where vm1_0.id=?
>       바인딩 m1  → 읽은 행 0
>  2  select vm1_0.id,vm1_0.text,vm1_0.version from VersionedMemo vm1_0 where vm1_0.id=?
>       바인딩 m1  → 읽은 행 0
>  3  [rollback]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 새로 등록할 때 `save`를 써요 (키를 직접 정하는 엔티티) | 같은 키가 있으면 그 행을 덮어써요 | `em.persist`로 저장해 중복을 거절해요 |
| `save`에 넘긴 객체를 계속 고쳐요 | `merge`로 갔다면 관리되지 않아요 | 돌려받은 객체를 고쳐요 |
| 수정 화면이 버전을 안 보내요 | 이미 있는 행을 새것으로 보고 `INSERT`해요 | 화면에 버전을 넣고 함께 받아요 |

### 더 나은 선택

키를 직접 정하는 엔티티라면 이 가운데에서 골라요.

| 방법 | 좋은 점 | 나쁜 점 | 어울리는 때 |
|---|---|---|---|
| `em.persist`를 직접 부르기 | 뜻이 분명하고 중복을 막아요 | 저장소 인터페이스에 메서드를 추가해야 해요 | 등록과 수정이 다른 업무일 때 |
| `Persistable` 구현 | `save` 하나로 새것을 정확히 알려요 | 엔티티에 Spring Data 코드가 들어와요. `@PostPersist`, `@PostLoad`를 빠뜨리면 틀려요 | 저장소를 통일해서 쓰고 싶을 때 |
| `Integer`, `Long` 버전 추가 | 동시 수정 검사까지 얻어요 | 표에 열이 하나 늘어요 | 어차피 동시 수정이 걱정될 때 |
| 그냥 `save` | 코드가 가장 짧아요 | `SELECT`가 한 번 더 나가고, 덮어쓰기 위험이 있어요 | 건수가 적고 덮어써도 되는 기준 정보 |

돌멩이 서비스의 대여소 등록은 "이미 있으면 거절"이 규칙이라서 `em.persist`를 골라요. 기존 데이터를 갈아 끼우는 배치라면 `save`의 덮어쓰기가 오히려 원하는 동작이에요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: `Persistable`을 구현한 `PersistableMemo`에서 `@PostLoad`를 지우면, 이미 있는 메모를 읽어서 `save`할 때 어떤 일이 생길까요? [[JPA_연습문제#^ex-05|연습문제 05]] · [[JPA_연습문제_해설#^sol-05|해설 05]]

**면접 질문**: "Spring Data JPA의 `save`가 `INSERT`인지 `UPDATE`인지 어떻게 결정되나요?"
- 꼬리 질문: 키를 직접 할당하는 엔티티를 `save`하면 왜 `SELECT`가 먼저 나가나요?
- 꼬리 질문: `save`가 돌려준 객체를 꼭 써야 하는 이유는요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-05|면접 질문 05]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `save`는 새것처럼 보이면 `persist`, 아니면 `merge`를 불러요.
2. 새것인지는 DB가 아니라 버전과 키가 비어 있는지로 판단해요.
3. `merge`로 가면 넘긴 객체는 관리되지 않으니 돌려받은 객체를 써요.

**다음 장으로 넘어갈 기준**: 엔티티의 키와 버전 선언만 보고 `save`가 어느 길로 갈지 맞힐 수 있으면 돼요.

### 출처

- 새 객체 판정 순서: [Spring Data JPA 4.1 Persisting Entities](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/entity-persistence.html)의 Entity State-detection Strategies
- `save`와 `isNew`의 구현: 배포된 소스 `SimpleJpaRepository`, `JpaMetamodelEntityInformation`(spring-data-jpa 4.1.3)에서 확인
- `persist`와 `merge`의 뜻: [Jakarta Persistence 3.2 명세 3.3.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#persisting-an-entity-instance), [3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983). `merge`가 `SELECT`로 기존 행을 찾는 방식은 Hibernate에서 관찰한 결과예요
- 직접 실행: `Ch05SaveTest` 3개, `Ch05NewDetectionTest` 2개 테스트. 엔티티를 바꿔 보는 실험은 `variants` 모듈에 있어요. 필요한 엔티티만 등록한 작은 `EntityManagerFactory`를 띄우고 `JpaRepositoryFactory`로 저장소를 만들어서, 이름이 비슷한 엔티티가 서로 섞이지 않아요

---

## 06장. 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? ^jpa-06

### 먼저 답부터

**Hibernate는 바뀐 내용을 모아 두었다가, 커밋하기 전이나 그 결과가 필요한 조회 직전에 한꺼번에 내보내요.**

![[jpa-06-1_UPDATE가_나가는_줄.svg]]

- 모아 두는 것을 **쓰기 지연**, 내보내는 것을 **flush**라고 해요.
- 몇 번 바꿨는지가 아니라 **처음 값과 지금 값이 다른지**를 비교해요.
- `JdbcTemplate`으로 읽으면 아직 안 나간 변경이 **보이지 않아요.**

### 어떤 일이 있었나요

> `rename`을 부른 줄에는 SQL이 없고, 한참 아래의 엉뚱한 조회 바로 앞에서 `UPDATE`가 나가요. 디버거로 따라가다 보면 귀신이 곡할 노릇이에요.

이 장을 마치면 flush가 일어나는 세 가지 때를 짚고, 어떤 조회가 flush를 일으키지 **않는지**도 말할 수 있어요.

먼저 알면 좋은 것: 관리 상태([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]])

### 눈으로 따라가기: 처음 값을 사진처럼 찍어 두고 비교해요

#### 실행 직전: UPDATE는 몇 번 나갈까요?

읽기만 했을 때, 같은 이름을 다시 넣었을 때, 바꿨다가 원래대로 되돌렸을 때, 세 번 연달아 바꿨을 때의 `UPDATE` 횟수를 적어 보세요.

#### 실행 직후: 달라졌을 때만, 마지막 값만 나가요

![[jpa-06-2_처음_값과_비교해요.svg]]

Hibernate는 엔티티를 읽을 때 값의 사본을 하나 더 만들어 둬요. 이것을 **스냅샷**(snapshot)이라고 해요. `rename`이 불렸는지를 지켜보는 것이 아니라 flush할 때 **결과 값**을 스냅샷과 비교해요. 내보낸 다음에는 스냅샷도 새 값으로 바뀌어요.

**코드: 네 가지로 바꿔 봐요**

```java src=Ch06FlushTest#nochange
tx.executeWithoutResult(s -> em.find(Station.class, A_S1));

tx.executeWithoutResult(s -> em.find(Station.class, A_S1).rename("가람역"));

tx.executeWithoutResult(s -> {
    Station station = em.find(Station.class, A_S1);
    station.rename("임시"); station.rename("가람역");
});

tx.executeWithoutResult(s -> {
    Station station = em.find(Station.class, A_S1);
    station.rename("1차"); station.rename("2차"); station.rename("3차");
});
```

**정확히 말하면** 비교는 flush할 때마다 **관리 중인 모든 엔티티**를 대상으로 해요. 조회만 하는데 엔티티 수천 개를 관리하면 비교 비용과 사본의 메모리가 그대로 들어요.

> [!quote]- 실행 기록 원본: 네 경우의 UPDATE 횟수
> ```text out=06-nochange
> 읽기만 함:             UPDATE 0번
> 같은 값을 다시 넣음:   UPDATE 0번
> 바꿨다가 되돌림:       UPDATE 0번
> 세 번 바꿈:            UPDATE 1번, 저장된 이름 = 3차
> ```

### flush가 일어나는 때는 셋이고, 어느 것도 커밋이 아니에요

![[jpa-06-4_flush가_일어나는_세_때.svg]]

이름을 바꾸기만 하고 `flush`는 부르지 않은 채 여섯 가지로 조회해 봤어요.

| 조회 | flush했나 | 이유 |
|---|---|---|
| 같은 표를 읽는 JPQL | 예 | 바뀐 이름이 결과에 영향을 줄 수 있어요 |
| 다른 표만 읽는 JPQL | 아니요 | `bike`의 개수는 대여소 이름과 관계없어요 |
| `find` | 아니요 | 키로 찾는 조회는 flush를 일으키지 않아요 |
| 네이티브 SQL | 예 | 직접 쓴 SQL이 어떤 표를 읽는지 확신할 수 없어서 전부 내보내요 |
| `JdbcTemplate` | **아니요** | 영속성 컨텍스트를 거치지 않아요. **옛 이름이 읽혔어요** |
| FlushMode COMMIT + JPQL | **아니요** | 커밋 때만 내보내라고 했어요. **옛 이름이 읽혔어요** |

**코드: 이름을 바꾸고 조회한 뒤 `UPDATE`가 먼저 나갔는지 봐요**

```java src=Ch06FlushTest#measure
private void measure(Observation log, String name,
        java.util.function.Supplier<Object> query) {
    tx.executeWithoutResult(status -> {
        // 바꾸기만 하고 flush는 부르지 않아요
        em.find(Station.class, A_S1).rename("새 이름");
        Object result = query.get();
        status.setRollbackOnly();   // 다음 실험을 위해 되돌려요
    });
}
```

**정확히 말하면** 표준의 약속과 Hibernate의 방법은 달라요.

| 내용 | 근거 |
|---|---|
| `AUTO`(기본)에서는 바꾼 내용이 쿼리 결과에 보여야 한다 | JPA 표준. flush로 하든 다른 방법으로 하든 상관없어요 |
| 관련 없는 표만 읽는 JPQL 앞에서는 flush를 생략한다 | Hibernate의 최적화 |
| `COMMIT` 모드에서 쿼리가 무엇을 보게 될지 | 표준이 정하지 않았어요. 기대지 마세요 |
| 스냅샷과 비교해서 찾는다 | Hibernate의 기본 방법 |

> [!quote]- 실행 기록 원본: 여섯 가지 조회
> ```java src=Ch06FlushTest#autoflush
> measure(log, "같은 표를 읽는 JPQL", () ->
>         em.createQuery("select s.nameKo from Station s where s.id = :id")
>                 .setParameter("id", A_S1).getSingleResult());
> measure(log, "다른 표만 읽는 JPQL", () ->
>         em.createQuery("select count(b) from Bike b").getSingleResult());
> measure(log, "find로 다른 대여소 읽기", () ->
>         em.find(Station.class, new StationId("A", "S2")).getNameKo());
> measure(log, "네이티브 SQL (다른 표)", () ->
>         em.createNativeQuery("select count(*) from bike").getSingleResult());
> measure(log, "JdbcTemplate (같은 표)", () -> jdbc.queryForObject(
>         "select name_ko from station where tenant_id = 'A' "
>                 + "and station_id = 'S1'", String.class));
> measure(log, "FlushMode COMMIT + 같은 표 JPQL", () ->
>         em.createQuery("select s.nameKo from Station s where s.id = :id")
>                 .setParameter("id", A_S1)
>                 .setFlushMode(FlushModeType.COMMIT).getSingleResult());
> ```
>
> **결과**
>
> ```text out=06-autoflush
> 같은 표를 읽는 JPQL: 조회 전에 UPDATE가 나갔나 예, 조회 결과 = 새 이름
> 다른 표만 읽는 JPQL: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 3
> find로 다른 대여소 읽기: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 도서관
> 네이티브 SQL (다른 표): 조회 전에 UPDATE가 나갔나 예, 조회 결과 = 3
> JdbcTemplate (같은 표): 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 가람역
> FlushMode COMMIT + 같은 표 JPQL: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 가람역
> ```

### JDBC로 읽기 전에는 직접 내보내요

![[jpa-06-3_JDBC는_돌아서_가요.svg]]

같은 트랜잭션, 같은 연결인데도 방금 바꾼 이름이 안 보여요. DB에 아직 보내지 않았으니까요. MyBatis처럼 JPA 밖에서 SQL을 실행하는 도구를 섞어 쓸 때도 똑같아요.

**코드: 먼저 내보내고 JDBC로 읽어요**

```java src=Ch06FlushTest#flush-before-jdbc
em.find(Station.class, A_S1).rename("새 이름");
em.flush();   // JDBC는 영속성 컨텍스트를 몰라서 우리가 맞춰 줘야 해요
String name = jdbc.queryForObject(
        "select name_ko from station where tenant_id = 'A' "
                + "and station_id = 'S1'", String.class);
```

### SQL은 코드에 쓴 순서대로 나가지 않아요

![[jpa-06-5_코드_순서와_SQL_순서.svg]]

보관함 코드 `A-1`은 하나만 있을 수 있어요(유일 제약). Hibernate는 flush할 때 **INSERT, UPDATE, DELETE의 정해진 순서**로 보내요. 외래키를 안전하게 지키려는 순서예요.

**코드: 중간에 flush하면 지우기가 먼저 나가요**

```java src=Ch06WriteTest#order-fixed
v.run(em -> {
    em.remove(em.find(Locker.class, 1L));
    em.flush();                               // DELETE를 먼저 내보내요
    em.persist(new Locker(2L, "A-1"));
});
```

지우고 새로 넣는 대신 기존 행의 값을 바꾸는 편이 더 자연스러운지도 먼저 따져 보세요.

**정확히 말하면** 고아 객체 삭제([[JPA-4부_관계의_주인과_변경_전파#^jpa-14|14장]]) 같은 일부 `DELETE`는 앞서 나가요.

> [!quote]- 실행 기록 원본: 중복 오류가 난 순서와, 중간에 flush한 순서
> ```java src=Ch06WriteTest#order
> assertThatThrownBy(() -> v.run(em -> {
>     em.remove(em.find(Locker.class, 1L));     // 1번 보관함을 지우고
>     em.persist(new Locker(2L, "A-1"));   // 같은 코드로 새 보관함을 만들어요
> })).satisfies(e -> log.line("그냥 커밋: %s", e.getClass().getSimpleName()));
> ```
>
> **결과**
>
> ```text out=06-order-failed
>  1  select l1_0.id,l1_0.code from Locker l1_0 where l1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  insert into Locker (code,id) values (?,?)
>       바인딩 A-1 | 2
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'A-1' for key 'Locker.UKmrvrlw8dthswbwyvgtvgnk3os'
>  3  [rollback]
> ```
>
> **중간에 flush한 결과**
>
> ```text out=06-order
> 그냥 커밋: RollbackException
> 중간에 flush: 성공
>  1  select l1_0.id,l1_0.code from Locker l1_0 where l1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  delete from Locker where id=?
>       바인딩 1  → 바뀐 행 1
>  3  insert into Locker (code,id) values (?,?)
>       바인딩 A-1 | 2  → 바뀐 행 1
>  4  [commit]
> ```

### DB가 번호를 매기는 키는 INSERT를 미루지 못해요

| 키 | `persist` 직후 나간 `INSERT` | 이유 |
|---|---|---|
| 직접 정한 키 | 0번 | 이미 키를 알아서 나중에 보내도 돼요 |
| DB가 매기는 키 (IDENTITY) | **2번** | 행을 넣어야 번호를 알 수 있어요. 미뤄 둔 앞의 메모까지 함께 나갔어요 |

앞의 `INSERT`까지 나간 것은 넣은 순서를 지키려는 Hibernate의 동작이고, 표준의 약속은 아니에요. 키를 만드는 방법은 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09|09장]]에서 이어서 봐요.

**코드: 직접 정한 키와 IDENTITY 키를 차례로 저장해요**

```java src=Ch06WriteTest#identity
v.run(em -> {
    AssignedMemo assigned = new AssignedMemo();
    assigned.id = 1L;
    em.persist(assigned);

    IdentityMemo identity = new IdentityMemo();
    em.persist(identity);
});
```

> [!note]- 더 깊이: 제목만 바꿨는데 UPDATE에 본문까지 들어가요
> Hibernate는 기본으로 모든 열을 적어요. SQL 문장이 늘 같아야 미리 만들어 둔 문장을 다시 쓸 수 있거든요. 바뀐 열만 적으려면 엔티티에 `@DynamicUpdate`를 붙여요. 열이 아주 많거나, 서로 다른 열을 동시에 고치는 일이 잦을 때 고려해요.
>
> 다만 두 사람이 서로 다른 열을 고쳐서 **조합이 맞지 않는 행**이 만들어질 수 있으니, 동시 수정 방지는 버전 검사로 따로 해야 해요([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]).
>
> ```text out=06-columns
> update Notice set body=?,title=? where id=?
>       바인딩 새벽 2시 | 점검 안내 | 1  → 바뀐 행 1
> update DynamicNotice set title=? where id=?
>       바인딩 점검 안내 | 1  → 바뀐 행 1
> ```

> [!quote]- 실행 기록 원본: 키를 만드는 방법과 INSERT 시점
> ```text out=06-identity
> 직접 정한 키: persist 직후 INSERT 0번
> IDENTITY:    persist 직후 INSERT 2번, 받은 id = 1
> 
> IDENTITY를 persist한 뒤의 SQL
>  1  insert into AssignedMemo6 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  2  insert into IdentityMemo values ( )
>       → 바뀐 행 1
>  3  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| JPA로 바꾸고 `JdbcTemplate`으로 읽어요 | 아직 안 나간 변경은 DB에 없어요 | 읽기 전에 `em.flush()`를 불러요 |
| 지운 다음 같은 유일 값으로 새로 만들어요 | `INSERT`가 `DELETE`보다 먼저 나가요 | 중간에 flush하거나 기존 행을 바꿔요 |
| 조회만 하는데 엔티티 수천 개를 관리해요 | flush할 때마다 전부 비교해요 | DTO로 받거나 읽기 전용 트랜잭션을 써요([[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]], [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]]) |

### 더 나은 선택

| 선택 | 얻는 것 | 잃는 것 |
|---|---|---|
| 기본값(AUTO, 스냅샷 비교) | 신경 쓸 것이 가장 적어요 | 엔티티가 많으면 비교 비용과 사본 메모리가 들어요 |
| `flush`를 직접 부르기 | SQL 시점과 오류 위치가 분명해져요 | 묶어 보낼 기회가 줄어요. 여기저기 넣으면 읽기 어려워요 |
| FlushMode COMMIT | 조회 앞의 flush가 없어져요 | 방금 바꾼 값이 조회에 안 보일 수 있어요 |
| 바이트코드 향상 | 바뀐 필드를 엔티티가 스스로 기억해서 전체 비교를 줄여요 | 빌드에 플러그인이 필요하고, 컴파일된 클래스가 원본과 달라져요 |

기본값으로 시작하고, flush가 느리다는 측정 결과가 나왔을 때 나머지를 검토하세요.

> [!note]- 더 깊이: 바이트코드 향상을 직접 켜 봤어요
> **바이트코드 향상**(bytecode enhancement)은 컴파일된 엔티티 클래스에 Hibernate가 코드를 더 넣는 기능이에요. 향상된 엔티티는 `retitle`을 부르는 순간 `title`이 바뀌었다고 적어 둬서, 스냅샷과 하나하나 비교하지 않아도 돼요. 효과는 관리하는 엔티티 수와 필드 수에 달려 있어요. `enhanced` 모듈에서 켰어요.
>
> ```java src=EnhancementTest#tracking
> v.run(em -> {
>     Manual manual = em.find(Manual.class, 1L);
>     // 향상이 끼워 넣은 인터페이스
>     SelfDirtinessTracker tracker = (SelfDirtinessTracker) manual;
>     manual.retitle("브레이크 점검");
> });
> ```
>
> **결과**
>
> ```text out=06-enhanced
> 처음:           바뀐 필드 []
> retitle 뒤:     바뀐 필드 [title]
> ```

### 스스로 확인하기

**직접 바꿔 볼 과제**: 대여소 이름을 바꾼 뒤 `select count(r) from Rental r`을 실행하면 `UPDATE`가 먼저 나갈까요? `select count(r) from Rental r where r.station.nameKo = '가람역'`이라면요? [[JPA_연습문제#^ex-06|연습문제 06]] · [[JPA_연습문제_해설#^sol-06|해설 06]]

**면접 질문**: "변경 감지는 어떻게 동작하고, `UPDATE`는 언제 실행되나요?"
- 꼬리 질문: flush와 커밋은 어떻게 다른가요?
- 꼬리 질문: 같은 트랜잭션에서 JPA로 바꾼 값을 JDBC로 읽었는데 옛 값이 나왔어요. 왜일까요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-06|면접 질문 06]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `UPDATE`는 값을 바꾼 줄이 아니라 flush가 일어난 줄에서 나가요.
2. flush는 직접 부를 때, 커밋 직전, 영향받는 쿼리 직전에 일어나요.
3. `JdbcTemplate`은 flush를 일으키지 않고, SQL 순서는 코드 순서와 다를 수 있어요.

**다음 장으로 넘어갈 기준**: 여섯 가지 조회 표에서 "flush했나" 칸을 가리고 맞힐 수 있으면 돼요.

### 출처

- flush 시점과 `FlushModeType`의 뜻: [Jakarta Persistence 3.2 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955), [3.11.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4374)
- Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서: [User Guide 7.1절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-auto), [7.5절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-order). 네이티브 쿼리의 전체 flush는 소스 `NativeQueryImpl.prepareForExecution`(7.4.15)으로 교차 확인
- IDENTITY가 앞선 INSERT까지 내보내는 동작: 소스 `ActionQueue.addInsertAction`(7.4.15)과 실행 기록으로 확인
- 바이트코드 향상: [User Guide 6.2절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement)
- 직접 실행: `Ch06FlushTest` 3개, `Ch06WriteTest` 4개, `EnhancementTest.dirtyTracking`

---

## 07장. clear를 했더니 무엇이 사라졌을까? ^jpa-07

### 먼저 답부터

**`clear`는 영속성 컨텍스트를 통째로 비워서, 아직 SQL로 나가지 않은 변경도 함께 잊어버려요.**

![[jpa-07-1_비우기와_내보내기의_순서.svg]]

- 비울 때는 언제나 **`flush` 다음에 `clear`예요**.
- `merge`는 화면에서 온 **오래된 값과 빈 값까지** 전부 덮어써요.
- 롤백은 DB만 되돌려요. 자바 객체에는 취소된 값이 남아요.

### 어떤 일이 있었나요

> 메모리를 아끼려고 `em.clear()`를 넣었더니 저장이 안 돼요. 다른 화면에서는 제목만 고쳤는데 **동료가 바꾼 전화번호가 예전 값으로** 돌아갔어요. 둘 다 예외는 없었어요.

이 장을 마치면 `detach`, `clear`, `refresh`, `remove`, `close`가 각각 무엇을 버리고 남기는지 구분할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 순서만 바꿨는데 하나는 저장되지 않아요

#### 실행 직전: 두 트랜잭션이 끝난 뒤 이름은 무엇일까요?

두 트랜잭션 모두 `rename`, `clear`, `flush`, 커밋을 해요. 순서만 달라요.

**코드: 먼저 비우기와 먼저 내보내기**

```java src=Ch07ClearTest#order
tx.executeWithoutResult(status -> {
    em.find(Station.class, A_S1).rename("먼저 clear");
    em.clear();                       // 아직 SQL로 나가지 않은 변경을 잊어버려요
    em.flush();                       // 작업대가 비어서 보낼 것이 없어요
});

tx.executeWithoutResult(status -> {
    em.find(Station.class, A_S1).rename("먼저 flush");
    em.flush();                       // 먼저 내보내고
    em.clear();                       // 비워요
});
```

#### 실행 직후: 예외 없이 저장만 안 됐어요

| 단계 | `clear`를 먼저 부름 | `flush`를 먼저 부름 |
|---|---|---|
| `rename` 뒤 | 객체만 바뀜 | 객체만 바뀜 |
| 첫 번째 명령 뒤 | **변경을 잊음** | `UPDATE` 1번 |
| 두 번째 명령 뒤 | 보낼 것 없음 | 컨텍스트가 비워짐 |
| 새 트랜잭션에서 읽은 이름 | **가람역** | 먼저 flush |

커밋까지 정상으로 끝나서 알아채기 어려워요. 대량 저장에서는 "내보내고 비우기"를 반복해서 써요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]]).

> [!quote]- 실행 기록 원본: 순서에 따른 UPDATE 횟수와 저장된 이름
> ```text out=07-order
> clear → flush: UPDATE 0번, 저장된 이름 = 가람역
> flush → clear: UPDATE 1번, 저장된 이름 = 먼저 flush
> ```

### 정리 도구마다 버리는 범위가 달라요

![[jpa-07-2_무엇을_어디까지_버리나.svg]]

| 도구 | 범위 | 아직 내보내지 않은 변경 | 객체 자체 | DB |
|---|---|---|---|---|
| `detach(x)` | 엔티티 하나 | x의 변경을 잊어요 | 그대로, 준영속 | 변화 없음 |
| `clear()` | 컨텍스트 전체 | 전부 잊어요 | 그대로, 준영속 | 변화 없음 |
| `refresh(x)` | 엔티티 하나 | x의 변경을 DB 값으로 **덮어써요** | 관리 상태 유지 | `SELECT` 1번 |
| `remove(x)` | 엔티티 하나 | 삭제로 표시해요 | 그대로, 삭제 상태 | flush 때 `DELETE` |
| `close()` | `EntityManager` | 더 쓸 수 없어요 | 그대로, 준영속 | 변화 없음 |

어느 도구도 **자바 객체를 없애지는 않아요.** 변수에 담아 둔 객체는 그대로 남아서, 겉보기에는 멀쩡한 "관리되지 않는 객체"가 돼요.

**코드: 하나만 떼어 내기, 전부 비우기, 다시 채우기**

```java src=Ch07ClearTest#scope
tx.executeWithoutResult(status -> {
    Station s1 = em.find(Station.class, A_S1);
    Station s2 = em.find(Station.class, new StationId("A", "S2"));
    em.detach(s1);
    em.clear();

    Station s3 = em.find(Station.class, new StationId("A", "S3"));
    s3.rename("잘못 입력한 이름");
    em.refresh(s3);                   // DB에서 다시 읽어 와서 덮어써요
});
```

**정확히 말하면** `remove`는 커밋 전까지 표시일 뿐이에요. 삭제 표시한 엔티티를 다시 `persist`하면 표시가 거둬지고 `DELETE`가 나가지 않아요.

> [!note]- 더 깊이: 삭제 표시를 거두는 실험과, 닫은 뒤에 남는 것
> **지우기로 표시했다가 다시 `persist`하기**
>
> ```java src=Ch07ClearTest#remove
> tx.executeWithoutResult(status -> {
>     // 대여 기록이 없는 공원
>     Station park = em.find(Station.class, new StationId("A", "S4"));
>     em.remove(park);
>     em.persist(park);                 // 삭제 표시를 거둬요
> });
> 
> tx.executeWithoutResult(status ->
>         em.remove(em.find(Station.class, new StationId("A", "S4"))));
> ```
>
> **결과**. 표시를 거두지 않은 두 번째 트랜잭션에서는 `DELETE`가 1번 나갔어요.
>
> ```text out=07-remove
> remove 직후: contains=false, DELETE 0번
> 다시 persist: contains=true
> 커밋 뒤 DELETE 0번, 이름 = 공원
> remove 후 커밋: DELETE 1번
> ```
>
> **닫힌 `EntityManager`는 못 쓰지만, 읽어 둔 값은 남아 있어요**
>
> ```text out=07-close
> 닫은 뒤에도 읽어 둔 이름은 보여요: 가람역
> 닫은 뒤 find: IllegalStateException
> ```

> [!quote]- 실행 기록 원본: 도구를 쓴 뒤의 관리 상태
> ```text out=07-scope
> detach(s1) 뒤   s1 관리 false, s2 관리 true
> clear() 뒤      s1 관리 false, s2 관리 false
> refresh(s3) 뒤  이름 = 시청, 관리 true
> UPDATE 0번
> ```

### 롤백은 DB만 되돌려요

![[jpa-07-3_롤백은_표만_되돌려요.svg]]

실패한 뒤에 다시 시도하려면 이 객체를 재활용하지 말고 **새 트랜잭션에서 다시 조회**해야 해요([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]).

**코드: 내보낸 다음 롤백하고, 객체와 표를 비교해요**

```java src=Ch07ClearTest#rollback
Station[] kept = new Station[1];
tx.executeWithoutResult(status -> {
    kept[0] = em.find(Station.class, A_S1);
    kept[0].rename("취소될 이름");
    em.flush();
    status.setRollbackOnly();
});
```

**정확히 말하면** JPA 명세는 롤백된 객체가 롤백 시점의 값을 그대로 가진 준영속 객체가 된다고 정했어요. 버전이나 생성된 키가 맞지 않을 수 있어서 **다시 `merge`해서 쓰지 못할 수 있다고** 적어 두었어요.

> [!quote]- 실행 기록 원본: 롤백 뒤 객체와 DB의 이름
> ```text out=07-rollback
> 롤백 뒤 Java 객체의 이름 = 취소될 이름
> 롤백 뒤 DB의 이름        = 가람역
> ```

### merge는 바꾸려던 값과 낡은 값을 구분하지 못해요

도서관 안내의 제목과 전화번호를 고치는 화면이 있어요. 민수가 화면을 열어 둔 사이에 지우가 전화번호를 바꿨어요.

![[jpa-07-4_낡은_값이_되돌아왔어요.svg]]

`merge`는 "무엇을 바꾸려 했는지"를 모르고 받은 값을 **전부** 옮겨요. 화면이 전화번호를 아예 보내지 않았다면 더 나빠요. `null`도 값이라서 그대로 덮여요.

![[jpa-07-5_저장하는_방법과_남은_전화번호.svg]]

**코드: 찾아서, 바꾸려는 것만 바꿔요**

```java src=Ch07StaleMergeTest#fixed
TitleForm form = new TitleForm(1L, "중앙도서관 안내");
// 바꾸려는 것만 바꿔요
v.run(em -> em.find(Guide.class, form.id()).changeTitle(form.title()));
```

**정확히 말하면** 찾아서 바꿔도 두 사람이 **같은 제목**을 고치면 나중에 저장한 쪽이 이겨요. 그걸 알아채려면 화면을 열 때의 버전을 함께 받아 비교해야 해요([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]).

> [!quote]- 실행 기록 원본: 세 방법으로 저장한 뒤의 안내
> ```java src=Ch07StaleMergeTest#stale
> // 민수가 수정 화면을 열어요
> GuideForm opened = new GuideForm(1L, "도서관 안내", "02-100-0001");
> // 그 사이 지우가 전화번호를 바꿔요
> v.run(em -> em.find(Guide.class, 1L).phone = "02-999-9999");
> // 민수는 제목만 고쳐서 제출해요
> GuideForm submitted = new GuideForm(opened.id(), "중앙도서관 안내",
>         opened.phone());
> v.run(em -> em.merge(new Guide(submitted.id(), submitted.title(),
>         submitted.phone())));
> ```
>
> **결과**
>
> ```text out=07-stale
> 화면 값을 통째로 merge:   {title=중앙도서관 안내, phone=02-100-0001}
> 전화번호를 빠뜨리고 merge: {title=중앙도서관 안내, phone=null}
> 찾아서 제목만 변경:       {title=중앙도서관 안내, phone=02-999-9999}
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `flush` 없이 `clear`만 불러요 | 내보내지 않은 변경을 모두 잊어요 | `flush()` 다음에 `clear()`를 불러요 |
| 화면 입력으로 엔티티를 만들어 `merge`해요 | 낡은 값과 빈 값까지 덮어써요 | 찾아서 뜻이 있는 메서드로 바꿔요 |
| 엔티티 하나를 되돌리려고 `clear()`를 불러요 | 다른 변경까지 잊어요 | `refresh(x)`를 써요 |
| 롤백된 객체를 `merge`해서 다시 시도해요 | 버전과 생성된 키가 DB와 안 맞을 수 있어요 | 새 트랜잭션에서 다시 조회해요 |

### 더 나은 선택

| 하려는 일 | 권하는 방법 |
|---|---|
| 화면에서 온 값으로 일부 수정 | `find` 뒤 뜻이 있는 메서드 호출. 입력도 바꾸려는 것만 담아요 |
| 잘못 바꾼 엔티티 하나 되돌리기 | `refresh(x)` |
| 대량 처리에서 메모리 비우기 | `flush()` 다음 `clear()` |
| 실패한 작업 다시 하기 | 새 트랜잭션에서 다시 조회 |
| 파일로 받은 전체 데이터로 행을 통째로 갈아 끼우기 | `merge`. **모든 값을 바꾸는 것이 의도**라면 알맞은 도구예요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 두 대여소의 이름을 바꾼 뒤 하나만 `detach`하고 커밋하면 `UPDATE`는 몇 번 나갈까요? 두 이름을 바꾸고 하나만 `flush` 없이 `refresh`하면요? [[JPA_연습문제#^ex-07|연습문제 07]] · [[JPA_연습문제_해설#^sol-07|해설 07]]

**면접 질문**: "수정 API에서 `merge`와 변경 감지 중 무엇을 쓰시겠어요? 이유는요?"
- 꼬리 질문: `em.clear()`를 부르기 전에 확인해야 할 것은 무엇인가요?
- 꼬리 질문: 트랜잭션이 롤백된 뒤 그 엔티티를 다시 저장하려고 하면 어떤 문제가 있나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-07|면접 질문 07]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `clear`와 `detach`는 내보내지 않은 변경을 잊게 만들어요. `flush`를 먼저 불러요.
2. `merge`는 오래된 값과 `null`까지 전부 덮어써요.
3. 롤백은 DB만 되돌리고 자바 객체는 되돌리지 않아요.

**다음 장으로 넘어갈 기준**: "저장이 안 된다"는 코드를 받았을 때 관리 여부, flush 전 `clear`, 트랜잭션 유무를 차례로 확인할 수 있으면 2부를 마쳐도 돼요.

### 출처

- `detach`, `refresh`, 삭제의 뜻: [Jakarta Persistence 3.2 명세 3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946), [3.3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#refreshing-an-entity-instance), [3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context)
- 롤백된 객체를 다시 쓰기 어려운 이유: [같은 명세 3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049)
- 직접 실행: `Ch07ClearTest` 5개, `Ch07StaleMergeTest` 1개 테스트

---

이전: [[JPA-1부_코드_두_줄에서_시작하기|1부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-3부_정확한_엔티티와_키_설계|3부. 정확한 엔티티와 키 설계]]
