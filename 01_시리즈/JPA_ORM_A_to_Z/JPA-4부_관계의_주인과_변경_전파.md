---
tags: [spring, database]
---
# 4부. 관계의 주인과 변경 전파 ^part-4

이전: [[JPA-3부_정확한_엔티티와_키_설계|3부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-5부_조회를_설계하는_도구|5부]]

> [!abstract] 4부에서 할 수 있게 되는 일
> 표에서는 외래키 하나면 끝나는 관계가 자바에서는 양쪽 객체의 참조 두 개가 돼요. 둘이 어긋나면 "목록에는 있는데 DB에는 없는" 일이 생겨요. 누가 외래키를 쓰는지, 부모의 변화가 자식에게 어디까지 번지는지, 언제 관계의 모양 자체를 바꿔야 하는지 정해요.
>
> 먼저 알아야 할 것: 외래키가 무엇인지, [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]의 flush, [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]의 복합키

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]] | 객체가 가리키는 방향과 외래키 방향은 왜 다를까? | 외래키를 쓰는 쪽을 찾고 양쪽을 맞춰요 |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-13\|13장]] | 복합 외래키에서 지역 열은 누가 쓸까? | 열 하나에 쓰는 곳 하나만 남겨요 |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] | 부모를 저장·삭제하면 자식도 따라가야 할까? | cascade를 켤 곳과 켜면 안 되는 곳을 가려요 |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] | 일대일·다대다·상속을 언제 다른 구조로 바꿀까? | 연결 엔티티와 합성으로 바꿀 때를 알아요 |

---

## 12장. 객체가 가리키는 방향과 외래키 방향은 왜 다를까? ^jpa-12

### 먼저 답부터

**외래키는 한 곳에만 있으니, 외래키를 쓰는 필드도 하나로 정해요. 그 필드를 가진 쪽이 연관관계의 주인이에요.**

![[jpa-12-1_표는_하나_객체는_둘.svg]]

- `mappedBy`가 붙은 목록은 **아무리 바꿔도** 외래키가 바뀌지 않아요.
- 메모리의 **양쪽을 맞추는 일은** 우리 코드의 책임이에요.
- 단방향 `@ManyToOne`으로 시작하고, 목록은 필요가 확인되면 추가해요.

### 어떤 일이 있었나요

> 거치대의 자전거 목록에 자전거를 추가하고 커밋했어요. 예외도 없었어요. 그런데 **DB의 `rack_id`는 여전히 `NULL`이에요**. 분명히 목록에 넣었는데요.

이 장을 마치면 엔티티 두 개를 보고 외래키를 쓰는 쪽을 찾고, 메모리의 두 참조를 어긋나지 않게 바꿀 수 있어요.

먼저 알면 좋은 것: 바꾼 값이 `UPDATE`가 되는 과정([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 외래키는 주인만 바꿔요

#### 실행 직전: 외래키가 써지는 것은 어느 방법일까요?

자전거 세 대를 거치대에 꽂아요. 한 대는 목록에만 넣고, 한 대는 자전거의 `rack`만 바꾸고, 한 대는 양쪽을 함께 바꿔요.

**코드: 거치대와 자전거, 양쪽을 함께 바꾸는 `park`**

```java src=Ch12OwnerTest#bidirectional
@Entity(name = "Rack") static class Rack {   // 거치대. 자전거가 여러 대 꽂혀요
    @Id Long id;
    @OneToMany(mappedBy = "rack")   // "외래키는 Cycle.rack이 써요"
    List<Cycle> cycles = new ArrayList<>();
    Rack() {}
    Rack(Long id) { this.id = id; }

    void park(Cycle cycle) {   // 양쪽을 함께 바꾸는 편의 메서드
        if (cycle.rack != null) cycle.rack.cycles.remove(cycle);
        cycle.rack = this;
        cycles.add(cycle);
    }
}

@Entity(name = "Cycle") static class Cycle {
    @Id Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rack_id")   // 외래키 열. 이쪽이 관계의 주인이에요
    Rack rack;
    Cycle() {}
    Cycle(Long id) { this.id = id; }
}
```

`mappedBy`에 적는 것은 열 이름이 아니라 **상대편의 필드 이름**이에요. "외래키는 `Cycle`의 `rack` 필드가 쓰고, 나는 비춰 보기만 한다"는 뜻이에요.

#### 실행 직후: 목록에만 넣은 자전거는 저장되지 않았어요

![[jpa-12-2_어느_쪽을_바꿨나.svg]]

- **목록에만 넣으면** 저장이 안 됐는데 예외도 없어요.
- **주인만 바꾸면** DB는 맞지만 메모리의 목록은 옛 상태예요. 같은 트랜잭션에서 `rack.cycles`로 "빈자리가 있나"를 계산하면 방금 꽂은 자전거가 빠져요. `refresh`로 다시 읽은 뒤에야 1대가 보였어요.

**정확히 말하면** 표준은 양방향 다대일에서 **"여럿" 쪽이 반드시 주인**이어야 한다고 정해요. 외래키 열이 그쪽 표에 있기 때문이에요. 실행 중인 객체들의 양쪽을 맞추는 일은 애플리케이션의 책임이라고도 적어요.

> [!quote]- 실행 기록 원본: 세 방법으로 꽂은 결과
> ```java src=Ch12OwnerTest#three-ways
> v.run(em -> {   // 컬렉션에만 넣기
>     em.find(Rack.class, 1L).cycles.add(em.find(Cycle.class, 1L));
> });
> v.run(em -> {   // 주인 쪽만 바꾸기
>     Rack rack = em.find(Rack.class, 1L);
>     rack.cycles.size();
>     em.find(Cycle.class, 2L).rack = rack;
>     em.flush();
>     em.refresh(rack);
> });
> v.run(em -> {   // 양쪽을 함께 바꾸기
>     Rack rack = em.find(Rack.class, 1L);
>     rack.park(em.find(Cycle.class, 3L));
> });
> ```
>
> **결과**
>
> ```text out=12-owner
> 컬렉션에만:  UPDATE 0번, 외래키 = null
> 주인 쪽만:   외래키 = 1, 그런데 메모리의 목록은 0대
>                다시 읽은 뒤의 목록은 1대
> 편의 메서드: 메모리의 목록 2대
>                외래키 = 1
> ```

### 단방향으로 시작하면 맞출 것이 없어요

| | 단방향 | 양방향 |
|---|---|---|
| 참조 | 한쪽만 | 양쪽 |
| 좋은 점 | 맞출 것이 없어요 | 양쪽에서 탐색할 수 있어요 |
| 비용 | 반대쪽에서 찾으려면 쿼리를 써요 | 두 참조를 항상 함께 바꿔야 해요 |
| 시작할 때 | **여기서 시작해요** | 목록이 정말 필요해지면 추가해요 |

### 옮길 때는 옛 목록에서도 빼야 해요

![[jpa-12-3_한_대가_두_곳에.svg]]

DB는 맞기 때문에 다음 요청에서는 멀쩡해 보여서, 재현하기 어려운 오류가 돼요. 옮기는 메서드는 **옛 목록, 주인 필드, 새 목록** 세 곳을 함께 바꿔요. `park`의 첫 줄이 옛 목록에서 빼는 일을 해요.

> [!quote]- 실행 기록 원본: 옮긴 뒤 두 거치대의 목록
> ```text out=12-move
> 빼지 않으면: 1번 거치대 1대, 2번 거치대 1대 (실제 자전거는 1대)
> park를 쓰면: 1번 거치대 1대, 2번 거치대 0대
> ```

### 목록을 주인으로 만들면 SQL이 더 나가요

"거치대에서 자전거로"만 필요하면 목록 쪽을 주인으로 만들 수도 있어요. 자전거는 거치대를 전혀 몰라요.

![[jpa-12-4_목록이_주인이면.svg]]

- `@JoinColumn`을 붙이면 자전거를 `INSERT`할 때 거치대를 몰라서 `rack_id`가 비어요. `rack_id`가 `NOT NULL`이면 **첫 `INSERT`부터 실패할 수 있어요.**
- 아무것도 안 붙이면 외래키 대신 **연결 표**가 생겨요. 의도하지 않았다면 표가 하나 늘어난 것을 뒤늦게 발견해요.

그래서 일대다는 "여럿" 쪽에 `@ManyToOne`을 두는 방식에서 시작하는 것이 단순해요.

> [!quote]- 실행 기록 원본: 단방향 일대다의 표와 SQL
> ```java src=Ch12OwnerTest#unidirectional
> @Entity(name = "Rack2") static class RackWithJoinColumn {
>     @Id Long id;
>     // 목록 쪽이 주인이에요
>     @OneToMany @JoinColumn(name = "rack_id") List<PlainCycle> cycles = new ArrayList<>();
> }
> 
> @Entity(name = "Rack3") static class RackWithJoinTable {
>     @Id Long id;
>     // 아무것도 안 적으면 연결 표가 생겨요
>     @OneToMany List<PlainCycle> cycles = new ArrayList<>();
> }
> 
> @Entity(name = "PlainCycle") static class PlainCycle {   // 거치대를 전혀 몰라요
>     @Id Long id;
>     PlainCycle() {}
>     PlainCycle(Long id) { this.id = id; }
> }
> ```
>
> **결과**
>
> ```text out=12-unidirectional
> 만들어진 표
>   create table PlainCycle (id bigint not null, rack_id bigint, primary key (id)) engine=InnoDB
>   create table Rack2 (id bigint not null, primary key (id)) engine=InnoDB
>   create table Rack3 (id bigint not null, primary key (id)) engine=InnoDB
>   create table Rack3_PlainCycle (Rack3_id bigint not null, cycles_id bigint not null) engine=InnoDB
> 
> @JoinColumn: 자전거 두 대를 꽂으며 저장
>  1  insert into PlainCycle (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  2  insert into PlainCycle (id) values (?)
>       바인딩 2  → 바뀐 행 1
>  3  insert into Rack2 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  update PlainCycle set rack_id=? where id=?
>       바인딩 1 | 1  → 바뀐 행 1
>  5  update PlainCycle set rack_id=? where id=?
>       바인딩 1 | 2  → 바뀐 행 1
>  6  [commit]
> 
> 연결 표: 자전거 두 대를 꽂으며 저장
>  1  insert into PlainCycle (id) values (?)
>       바인딩 3  → 바뀐 행 1
>  2  insert into PlainCycle (id) values (?)
>       바인딩 4  → 바뀐 행 1
>  3  insert into Rack3 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  insert into Rack3_PlainCycle (Rack3_id,cycles_id) values (?,?)
>       바인딩 1 | 3  → 바뀐 행 1
>  5  insert into Rack3_PlainCycle (Rack3_id,cycles_id) values (?,?)
>       바인딩 1 | 4  → 바뀐 행 1
>  6  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `mappedBy` 목록에만 넣어요 | 저장이 안 되는데 조용해요 | 주인 필드를 바꾸는 편의 메서드를 써요 |
| `getCycles()`가 목록을 그대로 내보내요 | 밖에서 `rack.getCycles().add(cycle)`을 불러도 주인은 바뀌지 않아요 | `Collections.unmodifiableList`로 감싸요. 돌멩이 서비스의 `Rental.getAttempts()`가 그래요 |
| 모든 관계를 양방향으로 만들어요 | 대여소에 `rentals`를 두면 대여 10만 건이 목록 하나로 올라올 수 있어요. 목록은 나눠서 읽을 수도 없어요 | `Rental`에서 대여소로 가는 단방향만 두고, 목록은 조건과 페이지를 붙인 쿼리로 찾아요 |

### 더 나은 선택

| 관계 | 권하는 모양 | 이유 |
|---|---|---|
| 대여 → 대여소 | 단방향 `@ManyToOne` | 대여소에서 모든 대여를 꺼낼 일이 없어요 |
| 대여 ↔ 결제 시도 | 양방향, 목록은 읽기 전용 | 개수가 몇 건으로 제한되고 늘 함께 보여 줘요 |
| 신고 초안 ↔ 임시 사진 | 양방향 + cascade | 초안이 사진의 수명을 책임져요([[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]]) |
| 끝없이 늘어나는 자식 | 목록을 만들지 않기 | 쿼리로 나눠서 읽어요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `Cycle`의 `rack`을 `null`로 바꾸지 않고 `rack.cycles.remove(cycle)`만 하면 외래키는 어떻게 될까요? 예상한 다음 실행해 보세요. [[JPA_연습문제#^ex-12|연습문제 12]] · [[JPA_연습문제_해설#^sol-12|해설 12]]

**면접 질문**: "연관관계의 주인이 무엇인가요? 주인이 아닌 쪽만 바꾸면 어떻게 되나요?"
- 꼬리 질문: 그럼 주인 쪽만 바꾸면 충분한가요?
- 꼬리 질문: 단방향 `@OneToMany`의 단점은 무엇인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-12|면접 질문 12]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 외래키 열을 가진 쪽이 주인이고, 주인의 필드만 외래키를 바꿔요.
2. 메모리의 양쪽을 맞추는 일은 우리 코드의 책임이에요.
3. 단방향 `@ManyToOne`으로 시작하고, 목록은 필요가 확인되면 추가해요.

**다음 장으로 넘어갈 기준**: "목록에 넣었는데 저장이 안 돼요"라는 코드를 보고 원인을 바로 짚을 수 있으면 돼요.

### 출처

- 주인과 반대쪽, 양쪽을 맞추는 책임: [Jakarta Persistence 3.2 명세 2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516), 양방향 다대일의 기본 매핑은 [2.12.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#bidirectional-manytoone-onetomany-relationships)
- 단방향 일대다의 SQL: [Hibernate 7.4 사용자 안내서 3.8.2](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-many-unidirectional)
- 직접 실행: `Ch12OwnerTest` 3개 테스트

---

## 13장. 복합 외래키에서 지역 열은 누가 쓸까? ^jpa-13

### 먼저 답부터

**열 하나에는 쓰는 필드가 하나여야 해요. 그래서 필드가 쓰고, 연관은 읽기만 하게 나눠요.**

![[jpa-13-1_열마다_쓰는_곳은_하나.svg]]

- 한 연관의 조인 열은 **전부 쓰거나 전부 읽어야** 해요. 섞을 수 없어요.
- 번호 필드와 참조는 **메서드 하나로** 함께 바꿔요.
- 지역은 조인 조건에도 들어가야 해요. **`where`만으로는 부족해요**.

### 어떤 일이 있었나요

> `Rental`에 대여소를 연결했더니 **애플리케이션이 시작하지 않아요**. "`tenant_id` 열이 중복됐다"는 거예요. 표에는 `tenant_id`가 하나뿐인데, 왜 중복일까요?

이 장을 마치면 두 칸짜리 외래키를 매핑하고, 쓰기 필드와 읽기 참조를 어긋나지 않게 관리할 수 있어요.

먼저 알면 좋은 것: 두 칸짜리 키([[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]), 연관관계의 주인([[JPA-4부_관계의_주인과_변경_전파#^jpa-12|12장]])

### 눈으로 따라가기: 두 매핑이 같은 열을 쓰겠다고 하면 시작을 막아요

`rental.tenant_id`는 두 가지 일을 해요. 대여의 기본키이면서, 대여소를 가리키는 외래키의 절반이에요.

| `rental`의 열 | 기본키 | 대여소 외래키 | 쓰는 곳 |
|---|---|---|---|
| `tenant_id` | **✓** | **✓** | `RentalId.tenantId` |
| `rental_id` | ✓ | | `RentalId.rentalId` |
| `station_id` | | ✓ | `Rental.stationId` |

#### 실행 직전: 시작에 성공하는 매핑은 어느 것일까요?

같은 표를 세 가지로 매핑해요. 연관도 두 열을 모두 쓰게 하기, 겹치는 `tenant_id`만 읽기 전용으로 하기, 연관의 두 열을 모두 읽기 전용으로 하고 번호는 별도 필드가 쓰게 하기예요.

#### 실행 직후: 겹치는 열만 읽기 전용으로 해도 실패해요

![[jpa-13-2_섞어도_시작이_안_돼요.svg]]

값이 다를 때 누구 말을 들어야 할지 알 수 없어서 Hibernate가 시작을 막아요. "겹치는 열만 읽기 전용"은 가장 많이 떠올리는 해결책이지만 허용되지 않아요.

**코드: 필드가 쓰고, 연관은 두 열을 읽기만 하는 매핑**

```java src=Ch13CompositeFkTest#solution
@Entity(name = "TripC") static class FieldWrites {
    @EmbeddedId TripPk id;   // tenant_id를 쓰는 곳은 여기뿐이에요
    // place_id를 쓰는 곳도 여기뿐이에요
    @Column(name = "place_id", length = 8) String placeId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({@JoinColumn(name = "tenant_id",
            referencedColumnName = "tenant_id", insertable = false,
            updatable = false),
            @JoinColumn(name = "place_id", referencedColumnName = "place_id",
                    insertable = false, updatable = false)})
    Place from;  // 읽기만 해요
}
```

> [!note]- 더 깊이: 돌멩이 서비스의 `Rental`도 같은 모양이에요
> ```java src=Rental#mapping
> @EmbeddedId
> private RentalId id;  // tenant_id, rental_id를 써요
> 
> @Column(name = "station_id", length = 8, nullable = false)
> private String stationId;   // station_id를 쓰는 필드는 이것 하나예요
> 
> @ManyToOne(fetch = FetchType.LAZY, optional = false)  // 읽기 전용 연관이에요
> @JoinColumns({
>         @JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id",
>                 insertable = false, updatable = false),
>         @JoinColumn(name = "station_id", referencedColumnName = "station_id",
>                 insertable = false, updatable = false)})
> private Station station;
> ```

> [!quote]- 실행 기록 원본: 실패한 두 매핑과 오류 문구
> **연관도 두 열을 모두 쓰는 매핑**
>
> ```java src=Ch13CompositeFkTest#both-write
> @Entity(name = "TripA") static class BothWrite {
>     @EmbeddedId TripPk id;   // tenant_id, trip_id를 써요
>     @ManyToOne(fetch = FetchType.LAZY)
>     // 여기도 tenant_id를 써요
>     @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
>             @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
>     Place from;
> }
> ```
>
> **겹치는 열만 읽기 전용으로 한 매핑**
>
> ```java src=Ch13CompositeFkTest#mixed
> @Entity(name = "TripB") static class Mixed {
>     @EmbeddedId TripPk id;
>     @ManyToOne(fetch = FetchType.LAZY)
>     @JoinColumns({@JoinColumn(name = "tenant_id",
>             referencedColumnName = "tenant_id", insertable = false,
>             updatable = false),
>             // 이 열만 써 달라고 했어요
>             @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
>     Place from;
> }
> ```
>
> **세 매핑으로 시작한 결과**
>
> ```text out=13-mapping-errors
> 두 곳에서 쓰면:       MappingException: Column 'tenant_id' is duplicated in mapping for entity 'BothWrite' (use '@Column(insertable=false, updatable=false)' when mapping multiple properties to the same column)
> 한 열만 읽기 전용으로: AnnotationException: Column mappings for property 'from' mix insertable with 'insertable=false'
> 필드가 쓰고 연관은 읽기: 출발지 = 가람역
> ```

### 번호만 바꾸면 이미 읽은 참조는 따라오지 않아요

쓰기 필드(`stationId`)와 읽기 참조(`station`)는 같은 사실을 두 번 적은 것이에요. 하나만 바꾸면 어긋나요.

![[jpa-13-3_참조가_따라오지_않아요.svg]]

**코드: 번호와 참조를 함께 바꾸는 하나뿐인 길**

```java src=Rental#depart-from
/** 외래키를 쓰는 필드와 읽기용 참조를 항상 함께 바꿔요(13장). */
public void departFrom(Station from) {
    if (!from.getId().getTenantId().equals(id.getTenantId())) {
        throw new IllegalArgumentException("다른 지역의 대여소에서 출발할 수 없어요");
    }
    this.stationId = from.getId().getStationId();
    this.station = from;
}
```

반대 방향의 실수도 있어요. `station` 참조만 바꾸고 `stationId`를 그대로 두면, 참조는 읽기 전용이라서 **아무 `UPDATE`도 나가지 않아요.**

> [!quote]- 실행 기록 원본: 번호만 바꿨을 때와 함께 바꿨을 때
> ```text out=13-sync
> 처음:              stationId=S3, station=시청
> 필드만 바꾸고 flush: stationId=S4, station=시청
> 새로 읽으면:       stationId=S4, station=공원
> departFrom:        stationId=S2, station=도서관
> ```

### 두 칸짜리 외래키는 지역이 섞이는 것을 DB가 막아 줘요

A 지역의 대여가 B 지역에만 있는 `S7`에서 출발하려고 하면 두 번 막혀요.

| 시도 | 막은 곳 |
|---|---|
| 엔티티로 대여 만들기 | `Rental.open`의 지역 검사 |
| SQL로 직접 넣기 | **DB의 외래키** `(tenant_id, station_id)` |

외래키가 `station_id` 한 칸이었다면 SQL로 넣은 대여는 통과했을 거예요. 두 칸짜리 키의 번거로움은 이 보장을 얻는 값이에요.

> [!quote]- 실행 기록 원본: 다른 지역의 대여소에서 출발하기
> ```java src=Ch13TenantJoinTest#guard
> assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
>     Station other = em.find(Station.class, new StationId("B", "S7"));
>     Rental.open(new RentalId("A", "X1"), other, "u1",
>             Instant.parse("2026-06-01T00:00:00Z"));
> })).satisfies(e -> log.line("엔티티 메서드: %s", e.getMessage()));
> 
> assertThatThrownBy(() -> jdbc.update("""
>         insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state)
>         values ('A', 'X1', 'S7', 'u1', '2026-06-01 00:00:00', 'OPEN')"""))
>         .satisfies(e -> log.line("DB의 외래키:   %s",
>                 NestedExceptionUtils.getMostSpecificCause(e).getClass()
>                         .getSimpleName()));
> ```
>
> **결과**
>
> ```text out=13-guard
> 엔티티 메서드: 다른 지역의 대여소에서 출발할 수 없어요
> DB의 외래키:   SQLIntegrityConstraintViolationException
> ```

### 지역을 빠뜨린 조인은 다른 지역의 이름을 붙여요

SQL을 직접 쓸 때 자주 생기는 실수예요.

![[jpa-13-4_다른_지역_이름이_붙어요.svg]]

늘어난 네 행은 모두 다른 지역의 "강변"이에요. `where r.tenant_id = 'A'`가 있어도 그 조건은 **대여**만 걸러요. 조인되는 대여소는 걸러지지 않아요. 이 상태로 요금을 더하면 합계까지 부풀어요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32|32장]]).

**코드: 지역을 빠뜨린 조인과 고친 조인**

```java src=Ch13TenantJoinTest#wrong-join
String wrong = """
        select r.rental_id, s.name_ko from rental r
        join station s on s.station_id = r.station_id
        where r.tenant_id = 'A' order by r.rental_id, s.name_ko""";
String right = """
        select r.rental_id, s.name_ko from rental r
        join station s on s.tenant_id = r.tenant_id
        and s.station_id = r.station_id
        where r.tenant_id = 'A' order by r.rental_id""";
```

JPQL에서 연관으로 조인하면 매핑에 적어 둔 **두 열이 모두 조건에 들어가요.** 매핑을 한 번 정확히 적어 두면 조인마다 두 열을 기억하지 않아도 돼요. 연관을 매핑하는 큰 이유 하나예요.

> [!quote]- 실행 기록 원본: 세 조인의 행 수와 JPQL이 만든 SQL
> ```java src=Ch13TenantJoinTest#jpql-join
> List<Object[]> jpql = tx.execute(status -> em.createQuery(
>         "select r.id.rentalId, s.nameKo from Rental r join r.station s "
>                 + "where r.id.tenantId = 'A'", Object[].class).getResultList());
> ```
>
> **결과**
>
> ```text out=13-join
> A 지역 대여는 7건이에요
> station_id만으로 조인: 11행, 그중 강변으로 나온 것 4행
> 두 열로 조인:          7행
> 연관으로 조인한 JPQL:  7행
>  1  select r1_0.rental_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A'
>       → 읽은 행 7
>  2  [commit]
> ```

### 부모의 키 전체가 내 키에 들어가면 `@MapsId`를 써요

"A 지역 T1 대여의 첫 번째 사진"처럼 부모의 키 **전체**가 자식 키에 들어가기도 해요. 이런 키를 **파생 식별자**라고 해요.

![[jpa-13-5_부모_키가_내_키의_앞부분.svg]]

쓰는 곳은 여전히 하나인데, 이번에는 **연관이** 쓰는 쪽이에요.

| | 읽기 전용 연관 + 필드 | `@MapsId` |
|---|---|---|
| 상황 | 외래키 **일부**가 내 기본키와 겹쳐요 | 부모 키 **전체**가 내 기본키에 들어가요 |
| 쓰는 쪽 | 필드 | 연관 |
| 부모를 바꿀 수 있나 | 네 (`station_id`는 기본키가 아니에요) | 아니요. 기본키가 바뀌는 일이에요 |
| 돌멩이 서비스의 예 | 대여 → 대여소, 결제 시도 → 대여 | 대여 사진, 일대일의 공유 키([[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]]) |

**정확히 말하면** Hibernate가 만든 표의 기본키 순서는 `(seq, tenant_id, trip_id)`였어요. 이 순서라면 "T1 대여의 사진들"을 찾을 때 기본키 인덱스를 앞에서부터 쓸 수 없어요. 표를 SQL 파일로 직접 정하는 이유가 여기에도 있어요.

> [!quote]- 실행 기록 원본: `@MapsId` 매핑과 저장할 때의 SQL
> ```java src=Ch13CompositeFkTest#maps-id
> // 부모의 키 + 순번
> @Embeddable record PhotoPk(TripPk tripId, @Column(name = "seq") int seq) {}
> 
> @Entity(name = "Trip") static class Trip {
>     @EmbeddedId TripPk id;
>     Trip() {}
>     Trip(String tenant, String trip) { this.id = new TripPk(tenant, trip); }
> }
> 
> @Entity(name = "TripPhoto") static class TripPhoto {
>     @EmbeddedId PhotoPk id;
>     @MapsId("tripId")   // 연관이 키의 tripId 부분을 채워요
>     @ManyToOne(fetch = FetchType.LAZY)
>     @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
>             @JoinColumn(name = "trip_id", referencedColumnName = "trip_id")})
>     Trip trip;
>     TripPhoto() {}
>     TripPhoto(Trip trip, int seq) {
>         this.trip = trip;
>         this.id = new PhotoPk(trip.id, seq);
>     }
> }
> ```
>
> **결과**
>
> ```text out=13-maps-id
> create table TripPhoto (seq integer not null, tenant_id varchar(8) not null, trip_id varchar(8) not null, primary key (seq, tenant_id, trip_id)) engine=InnoDB
>  1  insert into Trip (tenant_id,trip_id) values (?,?)
>       바인딩 A | T1  → 바뀐 행 1
>  2  insert into TripPhoto (tenant_id,trip_id,seq) values (?,?,?)
>       바인딩 A | T1 | 1  → 바뀐 행 1
>  3  insert into TripPhoto (tenant_id,trip_id,seq) values (?,?,?)
>       바인딩 A | T1 | 2  → 바뀐 행 1
>  4  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 겹치는 열만 `insertable = false`로 해요 | 한 연관 안에서 쓰기와 읽기를 섞을 수 없어요 | 연관의 열을 모두 읽기 전용으로 두고 필드가 써요 |
| `station` 참조만 바꿔요 | 읽기 전용이라 `UPDATE`가 나가지 않아요 | `departFrom`처럼 둘을 함께 바꿔요 |
| `s.station_id = r.station_id`로만 조인해요 | 같은 번호를 쓰는 다른 지역의 행까지 붙어요 | `tenant_id`도 `on`에 적거나 연관으로 조인해요 |

### 더 나은 선택

| 방법 | 장점 | 치르는 값 |
|---|---|---|
| 복합 외래키 + 읽기 전용 연관 (돌멩이 서비스) | 지역이 섞이는 것을 DB가 막아요 | 두 필드를 함께 바꾸는 메서드가 필요해요 |
| 연관을 만들지 않고 키 필드만 두기 | 매핑이 단순해요 | JPQL에서 조인 조건을 매번 직접 써요 |
| 단일 대리 키로 바꾸기 | 외래키가 한 칸이에요 | 지역 일치를 애플리케이션이 책임져요 |

Hibernate에는 조인 열을 하나씩 다르게 지정하는 `@JoinColumnsOrFormulas` 같은 비표준 기능도 있어요. 코드가 짧아지지만 구현체를 바꾸기 어려워지고 읽는 사람도 낯설어요. 이 교재는 표준만으로 풀었어요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 지역을 빠뜨린 조인에서 `where`를 `s.tenant_id = 'A'`로만 바꾸면 결과는 몇 행일까요? 그 결과는 왜 맞다고 할 수 없을까요? [[JPA_연습문제#^ex-13|연습문제 13]] · [[JPA_연습문제_해설#^sol-13|해설 13]]

**면접 질문**: "기본키와 외래키가 같은 열을 공유할 때 어떻게 매핑하시겠어요?"
- 꼬리 질문: `insertable = false, updatable = false`를 붙인 연관에 새 값을 넣으면 어떻게 되나요?
- 꼬리 질문: `@MapsId`는 언제 쓰나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-13|면접 질문 13]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 열 하나에는 쓰는 필드가 하나예요. 나머지는 읽기 전용으로 둬요.
2. 한 연관의 조인 열은 전부 쓰거나 전부 읽어야 해요.
3. 지역은 조인 조건에도 들어가야 해요. `where`만으로는 부족해요.

**다음 장으로 넘어갈 기준**: 우리 회사 표에서 기본키와 외래키가 겹치는 열을 찾고, 각 열을 누가 쓰는지 표로 적을 수 있으면 돼요.

### 출처

- 조인 열과 읽기 전용 지정: [Jakarta Persistence 3.2 명세 11.1.26절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14922)
- 파생 식별자: [같은 명세 2.4.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a149), `@MapsId`는 [11.1.40절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapsid-annotation)
- 직접 실행: `Ch13CompositeFkTest` 2개, `Ch13TenantJoinTest` 3개 테스트. 두 오류 문구와 기본키 열의 순서는 Hibernate 7.4.15에서 관찰한 결과예요

---

## 14장. 부모를 저장·삭제하면 자식도 따라가야 할까? ^jpa-14

### 먼저 답부터

**자식이 부모 없이는 의미가 없고, 그 부모 하나만 쓰는 것일 때만 따라가게 해요.**

![[jpa-14-1_수명을_묻는_두_질문.svg]]

- cascade는 **수명을 책임지는 관계**에만 켜요. "저장이 편해서"는 이유가 아니에요.
- `orphanRemoval`은 **목록에서 빠진 자식을** 지워요.
- 벌크 삭제와 DB의 삭제 규칙은 **JPA의 전파와 1차 캐시를 거치지 않아요**.

### 어떤 일이 있었나요

> 메모 하나를 지웠는데 **대여가 사라졌어요**. 누군가 "저장이 편하다"며 붙여 둔 `CascadeType.ALL` 때문이었어요. 편리함이 어디까지 번지는지 확인하지 않은 거예요.

이 장을 마치면 cascade, orphanRemoval, DB의 삭제 규칙, 벌크 삭제를 구분하고 어디에 무엇을 켤지 정할 수 있어요.

먼저 알면 좋은 것: 외래키를 쓰는 쪽([[JPA-4부_관계의_주인과_변경_전파#^jpa-12|12장]])

### 눈으로 따라가기: cascade가 없으면 조용히 빠져요

이 장의 실험은 모두 버려도 되는 별도의 표에서 실행했어요. **삭제 실습을 실제 데이터에 하지 마세요.**

#### 실행 직전: 부모만 저장하면 자식은 몇 건 저장될까요?

초안에는 사진 두 장이 달려 있고 cascade가 있어요. 대여에는 결제 한 건이 달려 있고 cascade가 없어요.

**코드: cascade가 있는 부모와 없는 부모**

```java src=Ch14LifecycleTest#persist
// cascade가 있는 부모만 저장
v.run(em -> em.persist(draftWithPhotos(1, 2)));
v.run(em -> {   // cascade가 없는 부모만 저장
    Ride ride = new Ride(1L);
    ride.pays.add(new Pay(1L, ride));
    em.persist(ride);
});
```

#### 실행 직후: 결제가 예외도 없이 저장되지 않았어요

![[jpa-14-2_부모만_저장하면.svg]]

`mappedBy` 목록은 외래키를 쓰지 않아서, Hibernate가 목록에 든 모르는 객체를 그냥 넘어간 거예요. 반대로 자식을 저장하는데 부모가 저장되지 않았다면 외래키에 쓸 값이 없어서 예외가 나요.

이 예외를 만나면 cascade부터 붙이고 싶어져요. 먼저 **"부모를 저장하는 것을 잊지 않았나"를** 확인하세요. 대부분은 그쪽이 원인이에요.

> [!note]- 더 깊이: 초안과 임시 사진의 매핑
> ```java src=Ch14LifecycleTest#draft
> @Entity(name = "Draft") static class Draft {  // 고장 신고 초안
>     @Id Long id;
>     @OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
>     List<Photo> photos = new ArrayList<>();   // 초안에만 속한 임시 사진
>     Draft() {}
>     Draft(Long id) { this.id = id; }
>     void attach(Photo photo) { photo.draft = this; photos.add(photo); }
>     void detach(Photo photo) { photos.remove(photo); photo.draft = null; }
> }
> 
> @Entity(name = "Photo") static class Photo {
>     @Id Long id;
>     @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "draft_id") Draft draft;
>     Photo() {}
>     Photo(Long id) { this.id = id; }
> }
> ```

> [!quote]- 실행 기록 원본: 한쪽만 저장한 세 경우
> ```java src=Ch14LifecycleTest#transient
> // 저장 안 한 부모를 가리키는 자식
> assertThatThrownBy(() -> v.run(em -> em.persist(new Pay(2L, new Ride(2L)))))
> ```
>
> **결과**
>
> ```text out=14-persist
> cascade 있음: 사진 2장 저장됨
> cascade 없음: 결제 0건 저장됨 (예외도 없어요)
> 저장 안 한 부모를 가리키면: TransientPropertyValueException: Persistent instance of 'Pay' references an unsaved transient instance of 'Ride' (persist the transient instance before flushing) [Pay.ride -> Ride]
> ```

### 비슷해 보이는 네 가지는 시작하는 것이 달라요

| | 무엇이 시작하나 | 무엇을 하나 | 누가 실행하나 |
|---|---|---|---|
| `cascade = PERSIST` 등 | 부모에게 한 **작업** | 같은 작업을 자식에게도 해요 | JPA |
| `orphanRemoval = true` | 자식이 목록에서 **빠짐** | 그 자식을 지워요 | JPA |
| `ON DELETE CASCADE` | 부모 행의 `DELETE` | 자식 행을 지워요 | **DB** |
| 벌크 `DELETE` | JPQL 한 문장 | 조건에 맞는 행을 지워요. **전파하지 않아요** | DB. JPA는 문장만 보내요 |

cascade로 전파할 수 있는 작업은 `PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`이고, `ALL`은 이 다섯을 모두 뜻해요.

**정확히 말하면** 필드 값을 바꾼 것은 cascade와 상관없어요. 관리되는 자식이라면 cascade가 없어도 변경 감지로 `UPDATE`돼요.

### `orphanRemoval`은 목록에서 빠진 것을 지워요

![[jpa-14-3_목록에서_빼면.svg]]

켜 둔 목록을 새 `ArrayList`로 바꾸면, Hibernate가 지켜보던 목록이 사라져서 무엇이 빠졌는지 알 수 없어요. 목록을 바꾸지 말고 **`clear()`와 `add()`로 내용만** 바꿔요.

**정확히 말하면** 표준은 `orphanRemoval`을 부모가 **혼자 소유한** 자식에게 쓰라고 정하고, 빠진 자식을 다른 부모에게 옮기지 말라고 해요. "이 사진을 다른 초안으로 옮기기"가 필요하다면 이 옵션은 맞지 않아요.

> [!quote]- 실행 기록 원본: 목록을 바꿨을 때의 SQL과 예외
> ```text out=14-orphan
> orphanRemoval이 있는 목록에서 빼면
>  1  delete from Photo where id=?
>       바인딩 11  → 바뀐 행 1
>  2  [commit]
> 
> orphanRemoval이 없는 목록을 비우면
>  1  [commit]
> 
> 목록을 새 ArrayList로 바꾸면: HibernateException: A collection with orphan deletion was no longer referenced by the owning entity instance: Draft.photos
> ```

### 지우는 방법마다 SQL 수와 반영되는 것이 달라요

![[jpa-14-4_지우는_네_방법.svg]]

| 방법 | 콜백과 1차 캐시 | 어울리는 곳 |
|---|---|---|
| `em.remove` + cascade | 모두 반영돼요. 자식을 읽고 **한 건씩** 지워요 | 자식이 몇 건일 때 |
| 벌크로 부모만 | 전파하지 않아요 | 쓰지 않아요 |
| 벌크로 자식 먼저 | **반영되지 않아요** | 자식이 많고, 지운 뒤 컨텍스트를 비울 수 있을 때 |
| DB의 `ON DELETE CASCADE` | **반영되지 않아요** | 자식 이력이 필요 없고 DB가 책임져도 될 때 |

사진이 만 장이면 `em.remove`는 `DELETE`가 만 번이에요. 벌크와 DB의 규칙은 그대로 2번과 1번이에요. 대신 메모리에 남아 있는 사진 객체는 지워진 것을 몰라요([[JPA-7부_쓰기_경계와_동시성#^jpa-27|27장]]).

**코드: 자식 먼저, 부모 나중에 벌크로 지우기**

```java src=Ch14LifecycleTest#bulk
v.run(em -> {
    em.createQuery("delete from Photo p where p.draft.id = :id")
            .setParameter("id", 2L).executeUpdate();
    em.createQuery("delete from Draft d where d.id = :id")
            .setParameter("id", 2L).executeUpdate();
});
```

> [!note]- 더 깊이: 표를 만들 때 `ON DELETE CASCADE` 붙이기
> ```java src=Ch14LifecycleTest#on-delete
> @Entity(name = "Box") static class Box {
>     @Id Long id;
>     Box() {} Box(Long id) { this.id = id; }
> }
> 
> @Entity(name = "Item") static class Item {
>     @Id Long id;
>     @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "box_id")
>     // 표를 만들 때 on delete cascade를 붙여요. Hibernate 기능이에요
>     @OnDelete(action = OnDeleteAction.CASCADE)
>     Box box;
>     Item() {}
>     Item(Long id, Box box) { this.id = id; this.box = box; }
> }
> ```

> [!quote]- 실행 기록 원본: 네 방법의 SQL 수
> ```text out=14-delete
> em.remove + cascade: SELECT 2번, DELETE 4번
> 벌크 DELETE로 부모만: SQLIntegrityConstraintViolationException
> 벌크 DELETE로 자식 먼저: SELECT 0번, DELETE 2번
> DB의 on delete cascade: SELECT 1번, DELETE 1번, 남은 자식 0개
> ```

### 여럿이 함께 쓰는 쪽으로 cascade를 켜면 삭제가 위로 번져요

`@ManyToOne`에 붙은 `CascadeType.ALL`은 자식에게 한 작업을 **부모에게** 전파해요.

![[jpa-14-5_삭제가_위로_번져요.svg]]

외래키가 없었다면 메모가 둘이던 대여도 사라졌을 거예요.

**코드: 삭제를 부모에게 전파하는 위험한 매핑**

```java src=Ch14LifecycleTest#dangerous
@Entity(name = "Trip2") static class Trip {
    @Id Long id;
    Trip() {} Trip(Long id) { this.id = id; }
}

@Entity(name = "Memo2") static class Memo {
    @Id Long id;
    // 자식이 부모에게 삭제를 전파해요
    @ManyToOne(cascade = CascadeType.ALL) Trip trip;
    Memo() {}
    Memo(Long id, Trip trip) { this.id = id; this.trip = trip; }
}
```

**정확히 말하면** 표준은 `cascade = REMOVE`를 `@OneToOne`과 `@OneToMany`에만 쓰라고 해요.

> [!quote]- 실행 기록 원본: 메모를 지운 뒤 남은 대여
> ```text out=14-upwards
> 메모가 하나뿐인 대여: 메모를 지운 뒤 대여 1건 (2건이어야 해요)
> 메모가 둘인 대여: 하나를 지우면 SQLIntegrityConstraintViolationException
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "저장이 편해서" `CascadeType.ALL`을 붙여요 | 삭제까지 함께 전파돼요 | 수명을 묻는 두 질문에 답하고 정해요 |
| `@ManyToOne`에 cascade를 켜요 | 메모를 지우면 대여가 사라져요 | 여럿이 함께 쓰는 쪽으로는 켜지 않아요 |
| `draft.photos = new ArrayList<>()`로 갈아 끼워요 | 지켜보던 목록이 사라져 예외가 나요 | `clear()`와 `add()`로 내용만 바꿔요 |
| cascade 없는 목록에 넣고 저장됐다고 믿어요 | 예외 없이 빠져요 | 자식도 `persist`하고, 저장된 건수를 테스트로 확인해요 |

### 더 나은 선택

돌멩이 서비스의 결정이에요.

| 관계 | cascade | orphanRemoval | DB 삭제 규칙 | 이유 |
|---|---|---|---|---|
| 신고 초안 → 임시 사진 | `ALL` | 켬 | 없음 | 초안과 수명이 같고 개수가 적어요 |
| 대여 → 결제 시도 | **없음** | **끔** | 막음(기본) | 돈의 이력은 대여를 지운다고 사라지면 안 돼요 |
| 대여 → 대여소 | 없음 | 해당 없음 | 막음(기본) | 대여소는 다른 대여도 써요 |

결제 시도에 cascade가 없으니 저장할 때 한 줄을 더 써야 해요. 그 한 줄이 "돈을 기록한다"는 뜻을 코드에 드러내요. 이력이 있는 대여를 정말 지워야 하는지도 다시 물어보세요. 취소 상태로 바꾸는 편이 대개 더 안전해요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]]).

### 스스로 확인하기

**직접 바꿔 볼 과제**: `Draft`에서 `orphanRemoval = true`만 지우고 `cascade = ALL`은 남기면, 목록에서 사진을 뺐을 때와 초안을 지웠을 때 각각 어떻게 될까요? [[JPA_연습문제#^ex-14|연습문제 14]] · [[JPA_연습문제_해설#^sol-14|해설 14]]

**면접 질문**: "`CascadeType.REMOVE`와 `orphanRemoval`은 무엇이 다른가요?"
- 꼬리 질문: 결제 이력에 `CascadeType.ALL`을 걸면 어떤 일이 생길 수 있나요?
- 꼬리 질문: 자식이 10만 건인 부모를 지울 때 어떻게 하시겠어요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-14|면접 질문 14]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. cascade는 수명을 책임지는 관계에만 켜요. 저장이 편해서 켜는 것이 아니에요.
2. `orphanRemoval`은 목록에서 빠진 자식을 지우고, 목록 자체를 바꾸면 안 돼요.
3. 벌크 삭제와 DB의 삭제 규칙은 JPA의 전파와 1차 캐시를 거치지 않아요.

**다음 장으로 넘어갈 기준**: 우리 도메인의 관계 세 개를 골라 "부모가 사라지면 자식은?"에 답하고 설정을 정할 수 있으면 돼요.

### 출처

- cascade와 orphanRemoval의 뜻, 쓸 수 있는 관계: [Jakarta Persistence 3.2 명세 2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516), 삭제의 전파는 [3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946)
- 벌크 연산은 전파하지 않는다: [같은 명세 4.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5636)
- `@OnDelete`: [Hibernate 7.4 사용자 안내서 6.15.8](https://docs.hibernate.org/orm/7.4/userguide/html_single/#pc-cascade-on-delete)
- 직접 실행: `Ch14LifecycleTest` 4개 테스트. cascade 없는 목록의 자식이 예외 없이 빠지는 것은 Hibernate 7.4.15에서 관찰한 결과예요

---

## 15장. 일대일·다대다·상속을 언제 다른 구조로 바꿀까? ^jpa-15

### 먼저 답부터

**관계 자체에 할 말이 생기면, 그 관계를 엔티티로 만들어요.**

![[jpa-15-1_선이_상자가_되는_순간.svg]]

- 관계에 **속성이 생기면** `@ManyToMany`를 연결 엔티티로 바꿔요.
- 외래키가 없는 쪽의 일대일은 **`LAZY`여도 바로 조회해요**.
- 종류가 바뀔 수 있거나 공통 필드뿐이라면 **상속 대신** 다른 구조를 써요.

### 어떤 일이 있었나요

> 이용자와 쿠폰을 `@ManyToMany`로 연결했어요. 일주일 뒤 **"쿠폰을 언제 썼는지도 저장해 주세요"** 라는 요청이 왔어요. 사용 시각은 어느 엔티티에 넣어야 할까요? 이용자도, 쿠폰도 아니에요.

이 장을 마치면 다대다, 일대일, 상속의 SQL 비용을 알고, 연결 엔티티나 합성으로 바꿀 때를 판단할 수 있어요.

먼저 알면 좋은 것: 연관관계의 주인([[JPA-4부_관계의_주인과_변경_전파#^jpa-12|12장]]), `@MapsId`([[JPA-4부_관계의_주인과_변경_전파#^jpa-13|13장]])

### 눈으로 따라가기: 쿠폰 하나를 빼려고 전부 지웠어요

#### 실행 직전: `DELETE`와 `INSERT`가 몇 번 나갈까요?

쿠폰 세 장을 가진 이용자에게서 한 장을 빼요. 다대다를 `List`로 만든 경우와 `Set`으로 만든 경우를 비교해요. 연결 엔티티에는 사용 시각을 기록해요.

**코드: 다대다의 두 모양**

```java src=Ch15StructureTest#many-to-many
@Entity(name = "Coupon") static class Coupon {
    @Id Long id;
    Coupon() {} Coupon(Long id) { this.id = id; }
}

@Entity(name = "RiderBag") static class RiderWithList {
    @Id Long id;
    @ManyToMany List<Coupon> coupons = new ArrayList<>();
}

@Entity(name = "RiderSet") static class RiderWithSet {
    @Id Long id;
    @ManyToMany Set<Coupon> coupons = new HashSet<>();
}
```

#### 실행 직후: 연결 표에 기본키가 있는지가 갈랐어요

![[jpa-15-2_하나를_바꾸는_값.svg]]

`@ManyToMany List`가 만든 연결 표에는 **기본키가 없어요.** 같은 쿠폰이 두 번 들어갈 수 있으니 하나만 짚어 지울 수 없어요. [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11|11장]]의 값 목록과 같은 이유예요.

**코드: 연결 자체를 엔티티로 만들기**

```java src=Ch15StructureTest#link-entity
@Embeddable record IssuedPk(@Column(name = "rider_id") Long riderId,
        @Column(name = "coupon_id") Long couponId) {}

// 연결 자체가 엔티티예요
@Entity(name = "IssuedCoupon") static class IssuedCoupon {
    @EmbeddedId IssuedPk id;
    @MapsId("riderId") @ManyToOne(fetch = FetchType.LAZY) Rider rider;
    @MapsId("couponId") @ManyToOne(fetch = FetchType.LAZY) Coupon coupon;
    Instant usedAt;   // 관계에 속성이 생겼어요
    IssuedCoupon() {}
    IssuedCoupon(Rider rider, Coupon coupon) {
        this.id = new IssuedPk(rider.id, coupon.id);
        this.rider = rider;
        this.coupon = coupon;
    }
}
```

`@MapsId`가 두 번 나와요. 두 부모의 키를 합친 것이 자기 키이기 때문이에요.

| | `@ManyToMany` | 연결 엔티티 |
|---|---|---|
| 관계의 속성 | **담을 수 없어요** | 자유롭게 추가해요 |
| 하나만 바꾸기 | 컬렉션 종류에 따라 전체 재작성 | 그 행만 |
| 연결 자체를 조회하기 | JPQL로 직접 물을 수 없어요 | `select i from IssuedCoupon i where …` |
| 코드 양 | 적어요 | 클래스가 하나 늘어요 |

쿠폰 발급, 수강 신청, 장바구니 항목처럼 실무의 다대다는 거의 언제나 속성이 생겨요. 처음부터 연결 엔티티로 시작해도 손해가 적어요. 태그처럼 정말 "있다, 없다"뿐이라면 `Set`으로 만든 `@ManyToMany`도 괜찮아요.

> [!quote]- 실행 기록 원본: 만들어진 표와 하나를 바꿨을 때의 SQL
> ```text out=15-many-to-many
> create table IssuedCoupon (coupon_id bigint not null, rider_id bigint not null, usedAt datetime(6), primary key (coupon_id, rider_id)) engine=InnoDB
> create table RiderBag_Coupon (RiderBag_id bigint not null, coupons_id bigint not null) engine=InnoDB
> 
> List로 만든 다대다에서 쿠폰 하나를 빼면: DELETE 1번, INSERT 2번
> Set으로 만든 다대다에서 쿠폰 하나를 빼면:  DELETE 1번, INSERT 0번
> 
> 연결 엔티티에 사용 시각을 기록하면
>  1  select ic1_0.rider_id,ic1_0.coupon_id,ic1_0.usedAt
>       from IssuedCoupon ic1_0
>       where (ic1_0.rider_id,ic1_0.coupon_id) in ((?,?))
>       바인딩 1 | 2  → 읽은 행 1
>  2  update IssuedCoupon set usedAt=? where rider_id=? and coupon_id=?
>       바인딩 2026-06-01T00:00:00Z | 1 | 2  → 바뀐 행 1
>  3  [commit]
> ```

### 외래키가 없는 쪽의 일대일은 미룰 수 없어요

이용자마다 면허 정보가 0개 또는 1개예요. `license`는 `LAZY`인데도 바로 조회했어요.

![[jpa-15-3_없는지_확인하러_가요.svg]]

이용자 표에는 면허가 있는지 알려 주는 열이 없어요. 대리 객체를 넣어 두면 "면허가 없음"을 `null`로 표현할 수 없으니, 지금 확인하러 가는 수밖에 없어요. 반대로 외래키를 가진 **면허 쪽에서는 `SELECT` 한 번**으로 끝났어요.

| 바꾸는 방법 | 결과 |
|---|---|
| 이용자 쪽의 `license` 필드를 없애기 | 가장 단순해요. 면허가 필요하면 같은 키로 `find(License.class, riderId)`예요 |
| 외래키를 이용자 쪽으로 옮기기 | 이용자 표에 열이 생기니 `null`인지 알 수 있어요 |
| 함께 필요하면 처음부터 조인으로 읽기 | 이용자 목록마다 면허를 보여 주는 화면이라면 이쪽이에요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]]) |

**정확히 말하면** `optional = false`는 "항상 있다"는 약속이에요. 약속이 깨진 데이터가 있으면 조회 결과가 달라질 수 있으니, DB의 `NOT NULL`과 함께 써요.

> [!note]- 더 깊이: 이용자의 키를 함께 쓰는 면허, 그리고 표를 나누는 이유
> 면허의 기본키로 이용자의 키를 그대로 쓰면(**공유 기본키**) 일대일이 표의 구조만으로 보장돼요.
>
> ```java src=Ch15StructureTest#one-to-one
> @Entity(name = "Rider") static class Rider {
>     @Id Long id;
>     // 외래키가 없는 쪽
>     @OneToOne(mappedBy = "rider", fetch = FetchType.LAZY) License license;
>     Rider() {}
>     Rider(Long id) { this.id = id; }
> }
> 
> @Entity(name = "License") static class License {
>     @Id Long id;   // 이용자의 id를 그대로 써요
>     @MapsId @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "rider_id")
>     Rider rider;   // 기본키이면서 외래키
>     String number;
>     License() {}
>     License(Rider rider, String number) { this.rider = rider; this.number = number; }
> }
> ```
>
> 애초에 **왜 표를 나눴는지**도 물어보세요. 항상 함께 읽고 함께 저장한다면 한 표의 열로 두고 `@Embeddable`로 묶는 편이 간단해요. 나누는 이유는 보통 접근 권한이 다르거나, 거의 읽지 않는 큰 값이거나, 나중에 생기는 정보이기 때문이에요.

> [!quote]- 실행 기록 원본: 이용자 셋을 읽을 때의 SQL
> ```text out=15-one-to-one
> create table License (rider_id bigint not null, number varchar(255), primary key (rider_id)) engine=InnoDB
> create table Rider (id bigint not null, primary key (id)) engine=InnoDB
> alter table License add constraint FK8ruch1xkbdgu7vjwqfxufyq3j foreign key (rider_id) references Rider (id)
> 
> 이용자 3명만 읽었는데 SELECT 4번
>  1  select r1_0.id from Rider r1_0
>       → 읽은 행 3
>  2  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 1  → 읽은 행 1
>  3  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 2  → 읽은 행 1
>  4  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 3  → 읽은 행 0
>  5  [commit]
> 
> 반대로 면허 2건을 읽으면 SELECT 1번
> ```

### 상속의 세 전략은 표의 모양이 달라요

이용권에 1회권과 월정기권이 있어요. 가격은 공통이고, 1회권에는 분, 월정기권에는 일수가 있어요.

![[jpa-15-4_세_전략의_표.svg]]

| | `SINGLE_TABLE` | `JOINED` | `TABLE_PER_CLASS` |
|---|---|---|---|
| 저장 | `INSERT` 1번 | **2번** | 1번 |
| 부모로 조회 | 한 표만 읽어요 | 자식 수만큼 `left join` | 자식 수만큼 `union all` |
| 자식 열의 `NOT NULL` | **걸 수 없어요** (다른 종류는 비어요) | 걸 수 있어요 | 걸 수 있어요 |
| 부모를 외래키로 가리키기 | 돼요 | 돼요 | **안 돼요** (부모 표가 없어요) |

`SINGLE_TABLE`에서 1회권의 `minutes`가 비어 있어도 DB는 막지 못해요. `CHECK (kind <> 'SinglePass' or minutes is not null)` 같은 제약을 따로 적어야 해요.

**코드: 전략은 한 줄로 바뀌어요**

```java src=Ch15StructureTest#inheritance
@Entity(name = "Pass") @Inheritance(strategy = InheritanceType.SINGLE_TABLE) @DiscriminatorColumn(name = "kind", length = 10)
static abstract class Pass { @Id Long id; int price; }
@Entity(name = "SinglePass") static class SinglePass extends Pass { Integer minutes; }
@Entity(name = "MonthPass") static class MonthPass extends Pass { Integer days; }
```

**정확히 말하면** `TABLE_PER_CLASS`는 표준에서 구현체가 선택으로 지원하는 전략이라 이식성도 떨어져요.

> [!quote]- 실행 기록 원본: 세 전략의 표와 조회 SQL
> ```text out=15-inheritance
> ■ SINGLE_TABLE
>   create table Pass (days integer, minutes integer, price integer not null, id bigint not null, kind varchar(10) not null check ((kind in ('SinglePass','MonthPass'))), primary key (id)) engine=InnoDB
>   저장: INSERT 1번
>   부모 타입으로 조회:
>  1  select p1_0.id,p1_0.kind,p1_0.price,p1_0.days,p1_0.minutes
>       from Pass p1_0
>       where p1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> 
> ■ JOINED
>   create table JMonth (days integer, id bigint not null, primary key (id)) engine=InnoDB
>   create table JPass (price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   create table JSingle (minutes integer, id bigint not null, primary key (id)) engine=InnoDB
>   저장: INSERT 2번
>   부모 타입으로 조회:
>  1  select j1_0.id,case when j1_2.id is not null then 1 when j1_1.id is not null then 2 end,j1_0.price,j1_1.days,j1_2.minutes
>       from JPass j1_0
>       left join JMonth j1_1 on j1_0.id=j1_1.id
>       left join JSingle j1_2 on j1_0.id=j1_2.id
>       where j1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> 
> ■ TABLE_PER_CLASS
>   create table TMonth (days integer, price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   create table TSingle (minutes integer, price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   저장: INSERT 1번
>   부모 타입으로 조회:
>  1  select t1_0.id,t1_0.clazz_,t1_0.price,t1_0.days,t1_0.minutes
>       from (select minutes, price, id, null as days, 1 as clazz_
>       from TSingle
>       union all select null as minutes, price, id, days, 2 as clazz_
>       from TMonth) t1_0
>       where t1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> ```

### 종류가 바뀔 수 있으면 상속 대신 값으로 가져요

| 이런 상황이면 | 이렇게 | 이유 |
|---|---|---|
| 종류마다 규칙이 크게 다르고, 종류가 바뀌지 않는다 | 상속. 특별한 이유가 없으면 `SINGLE_TABLE`부터 | 조회가 한 표로 끝나요 |
| 자식마다 필수 열이 많고 DB로 지켜야 한다 | `JOINED` | 자식 표에 `NOT NULL`을 걸 수 있어요 |
| 종류가 바뀔 수 있다, 종류가 자주 늘어난다 | **enum과 합성** | 필드 하나만 바꿔요 |
| 공통 필드만 있다 | `@MappedSuperclass` | 부모의 표가 없고, 부모 타입으로 조회할 수도 없어요 |

**합성**은 이용권 하나에 `kind` enum과 규칙 객체를 두는 방식이에요. 월정기권 고객이 1회권으로 바꾸는 일이 생기면 차이가 드러나요. 상속은 저장된 엔티티의 **클래스를 바꿀 수 없어서** 지우고 새로 만들어야 해요.

> [!note]- 더 깊이: 필드만 물려주는 `@MappedSuperclass`
> 모든 엔티티에 생성 시각을 넣고 싶을 때처럼, "이용권의 한 종류"가 아니라 "공통 필드"일 때 써요.
>
> ```java src=Ch15StructureTest#mapped-superclass
> @MappedSuperclass static abstract class Audited {   // 표가 없어요. 필드만 물려줘요
>     Instant createdAt;
> }
> 
> @Entity(name = "Notice") static class Notice extends Audited { @Id Long id; }
> ```
>
> **부모 이름으로 조회한 결과**
>
> ```text out=15-mapped-superclass
> create table Notice (createdAt datetime(6), id bigint not null, primary key (id)) engine=InnoDB
> 부모 이름으로 조회: UnknownEntityException: Could not resolve root entity 'Audited'
> ```

### 함께 바뀌어야 하는 것까지만 한 묶음으로 이어요

![[jpa-15-5_함께_바뀌는_묶음.svg]]

**집합체**(aggregate)는 함께 바뀌어야 규칙이 지켜지는 것들의 묶음이에요. 대여소 이름이 바뀌는 일과 대여가 시작되는 일은 따로 일어나니 한 묶음이 아니에요.

- 묶음 **안**은 연관과 cascade로 이어요.
- 묶음 **사이**는 키로 가리키거나, 읽기 편하도록 단방향 연관만 둬요.

이 구분은 JPA의 규칙이 아니라 설계 방법이에요. 묶음이 크면 한 번에 읽고 잠그는 범위가 커지고, 너무 작으면 규칙을 지킬 곳이 없어져요. 트랜잭션의 크기를 정하는 [[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]]에서 다시 만나요.

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 일대일을 양방향으로 만들고 목록을 조회해요 | 이용자 100명이면 `SELECT`가 101번이에요. N+1([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]])인데 `LAZY`로 고칠 수 없어요 | 외래키가 없는 쪽의 필드를 없애거나 조인으로 읽어요 |
| 다대다의 연결 표에 SQL로 `used_at`을 몰래 추가해요 | `List`의 전체 재작성이 그 값을 지워 버려요 | 연결 엔티티로 바꿔요 |
| 공통 필드 때문에 상속을 써요 | 가격이라는 필드가 같다고 "같은 것의 한 종류"는 아니에요 | `@MappedSuperclass`나 값 타입을 써요 |

### 더 나은 선택

바꾸는 데는 비용이 있어요. 이미 데이터가 있는 `@ManyToMany`를 연결 엔티티로 바꾸려면 연결 표에 열을 추가하고, 겹친 행을 정리하고, 기본키를 만들어야 해요. 그래서 처음부터 이 질문을 해 보세요.

| "이 관계를 두고 나중에 언제, 누가, 얼마나를 물어볼까?" | 시작하는 모양 |
|---|---|
| 물어볼 것 같다 | **연결 엔티티** |
| "있다, 없다"만 알면 된다 | `Set`으로 만든 `@ManyToMany` |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `JOINED` 전략에서 자식 타입(`JSingle`)으로만 조회하면 조인은 몇 번 나갈까요? 부모 타입으로 조회할 때와 비교해 보세요. [[JPA_연습문제#^ex-15|연습문제 15]] · [[JPA_연습문제_해설#^sol-15|해설 15]]

**면접 질문**: "`@ManyToMany`를 실무에서 피하라고 하는 이유가 무엇인가요?"
- 꼬리 질문: 일대일 관계에서 `LAZY`가 동작하지 않는 경우는 언제인가요?
- 꼬리 질문: 상속 매핑 전략 세 가지를 비교하고 하나를 골라 보세요.
- 답과 채점 기준: [[JPA_면접_질문#^iv-15|면접 질문 15]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 관계에 속성이 생기면 연결 엔티티로 바꿔요.
2. 외래키가 없는 쪽의 일대일은 `LAZY`여도 바로 조회해요.
3. 종류가 바뀔 수 있거나 공통 필드뿐이라면 상속 대신 합성이나 `@MappedSuperclass`를 써요.

**다음 장으로 넘어갈 기준**: 새 요구사항 하나를 받아 "선"으로 둘지 "상자"로 만들지 이유를 들어 정할 수 있으면 4부를 마쳐도 돼요.

### 출처

- 상속 전략과 지원 범위: [Jakarta Persistence 3.2 명세 2.14절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a966), `@MappedSuperclass`는 [2.13.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapped-superclasses)
- 양방향 일대일의 지연 로딩: [Hibernate 7.4 사용자 안내서 3.8.3](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-one-bidirectional-lazy)
- 연결 엔티티: [같은 안내서 3.8.4](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-many-to-many-bidirectional-with-link-entity)
- 직접 실행: `Ch15StructureTest` 4개 테스트

---

이전: [[JPA-3부_정확한_엔티티와_키_설계|3부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-5부_조회를_설계하는_도구|5부. 조회를 설계하는 도구]]
