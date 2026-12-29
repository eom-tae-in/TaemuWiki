---
tags: [spring, database]
---
# JPA 연습문제 해설

[[JPA_학습_로드맵|학습 로드맵]] · 먼저 풀기: [[JPA_연습문제|연습문제]]

> [!abstract] 답, 바꾼 코드, 실제 결과를 나란히 놓았어요
> 36문제 가운데 34문제의 결과는 실습의 테스트가 MySQL 8.4에서 남긴 기록이에요. 시퀀스 문제(09)만 PostgreSQL 17의 기록이고, 열을 세는 문제(01)만 실행하지 않고 코드를 읽어 셌어요. 나머지도 PostgreSQL에서 같은 답이 나오는지 함께 확인했어요.

## 1부. 코드 두 줄에서 시작하기

### 00. flush 한 줄을 지우면 ^sol-00

**답: `UPDATE`가 1번이라는 `assertThat(updates).isEqualTo(1)`이 실패해요. 끝난 뒤의 이름은 둘 다 `가람역`이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex00
tx.executeWithoutResult(status -> {
    em.find(Station.class, S1).rename("가람역 2번 출구");
    // em.flush()를 지웠어요
    String inside = SqlTrace.verify(() -> jdbc.queryForObject(
            "select name_ko from station "
                    + "where tenant_id = 'A' and station_id = 'S1'", String.class));
    status.setRollbackOnly();
});
```

**결과**

```text out=ex-00
같은 트랜잭션에서 읽은 이름 = 가람역, UPDATE 0번
끝난 뒤의 이름 = 가람역, UPDATE 0번
```

| | `flush`가 있을 때 | 지웠을 때 |
|---|---|---|
| 같은 트랜잭션에서 읽은 이름 | 가람역 2번 출구 | **가람역** |
| `UPDATE` | 1번 | **0번** |
| 끝난 뒤의 이름 | 가람역 | 가람역 |

롤백될 트랜잭션은 커밋 직전의 flush도 하지 않아요. 그래서 바뀐 값이 DB로 한 번도 가지 않았어요. **마지막 결과만 비교하면 이 차이를 놓쳐요.**

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-00|문제 00]] · 배운 곳 [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]]

### 01. 열 하나가 늘면 몇 군데를 고칠까 ^sol-01

**답: 표를 바꾸는 이관 파일은 둘 다 하나 필요해요. 자바 쪽은 JDBC가 다섯 곳, JPA가 한 곳이에요.**

| 고칠 곳 | JDBC | JPA |
|---|---|---|
| 표에 열을 더하는 Flyway 파일 | 고쳐요 | 고쳐요 |
| 클래스의 필드 | 고쳐요 | 고쳐요 |
| 생성자의 파라미터와 대입 | 고쳐요 | 만들 때부터 받게 할 때만 |
| `SELECT`의 열 목록 | 고쳐요 | - |
| `rs.getString("address")` | 고쳐요 | - |
| `UPDATE`의 `set`과 `setString` 번호 | 고쳐요 | - |

- JDBC에서는 물음표 하나가 늘면 **뒤의 번호도 하나씩 밀려요.** 하나를 놓쳐도 컴파일은 돼요.
- JPA에서는 빠뜨린 것을 시작할 때 알려 줘요. 표에 열이 없으면 `missing column`으로 멈춰요. 반대로 표에만 있고 필드가 없으면 조용해요. [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08|08장]]에서 이 검사의 범위를 봤어요.
- 줄어든 것은 **옮겨 적는 일**이에요. 어떤 SQL이 나가는지 아는 일은 줄지 않아요.

확인하는 방법: 실행하지 않고 코드를 읽고 세요

[[JPA_연습문제#^ex-01|문제 01]] · 배운 곳 [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01|01장]]

### 02. 트랜잭션 하나로 감싸면 ^sol-02

**답: 연결과 커밋이 두 번에서 한 번으로 줄고, `SELECT`도 한 번이 돼요. 두 변수는 같은 객체예요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex02
tx.executeWithoutResult(status -> {
    Station first = stations.findById(S1).orElseThrow();
    Station second = stations.findById(S1).orElseThrow();
});
```

**결과**

```text out=ex-02
first == second  true
 1  [connection 획득]
 2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
      from station s1_0
      where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
      바인딩 S1 | A  → 읽은 행 1
 3  [commit]
 4  [connection 반납]
```

| | 감싸기 전 | 감싼 뒤 |
|---|---|---|
| 연결 획득 | 2번 | **1번** |
| 커밋 | 2번 | **1번** |
| `SELECT` | 2번 | **1번** |
| `first == second` | false | **true** |

저장소 메서드에도 트랜잭션이 붙어 있어요. 밖에 이미 열린 것이 있으면 거기에 올라타요. 영속성 컨텍스트도 하나를 같이 써서, 두 번째 `findById`는 DB에 가지 않아요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-02|문제 02]] · 배운 곳 [[JPA-1부_코드_두_줄에서_시작하기#^jpa-02|02장]]

### 03. 로그가 말해 주는 것과 말해 주지 않는 것 ^sol-03

**답: 로그는 "이 SQL을 보냈다"까지만 말해 줘요. "남았다"는 끝난 뒤 새 트랜잭션에서 읽어야 알아요.**

| 질문 | Hibernate의 SQL 로그로 | 무엇으로 확인하나요 |
|---|---|---|
| 어떤 SQL이 나갔나 | 알 수 있어요 | - |
| 어떤 값이 들어갔나 | 바인딩 로그를 켜야 알아요 | 실습의 SQL 기록 |
| 몇 행이 바뀌었나 | 몰라요 | JDBC 층의 기록 `바뀐 행 1` |
| 커밋됐나, 롤백됐나 | 몰라요 | 트랜잭션 로그, JDBC 층의 `[commit]` |
| **지금 DB에 무엇이 있나** | **몰라요** | **새 트랜잭션에서 `SELECT`** |

이 교재의 기록에 `[commit]`이 보이는 것은 Hibernate보다 한 층 아래에서 적었기 때문이에요. 운영의 SQL 로그에는 보통 없어요.

확인하는 테스트: `./gradlew :core:test --tests "*Ch00RenameTest"`

[[JPA_연습문제#^ex-03|문제 03]] · 배운 곳 [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03|03장]]

## 2부. 객체의 생명주기와 트랜잭션 안의 상태

### 04. 두 번 찾는 사이에 비우면 ^sol-04

**답: `==`는 false가 되고 `SELECT`가 두 번 나가요. 키는 여전히 같아요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex04
tx.executeWithoutResult(status -> {
    Station first = em.find(Station.class, S1);
    em.clear();
    Station second = em.find(Station.class, S1);
});
```

**결과**

```text out=ex-04
== false, 키가 같은가 true, SELECT 2번
```

"같은 행이면 같은 객체"라는 약속은 **영속성 컨텍스트 하나 안에서만** 지켜져요. `clear`는 그 기억을 지우므로, 다음 `find`는 처음 보는 것처럼 새 객체를 만들어요. 먼저 받은 `first`는 이제 아무도 지켜보지 않는 객체예요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-04|문제 04]] · 배운 곳 [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]

### 05. 새것 표시를 지우지 않으면 ^sol-05

**답: 읽어 온 메모도 스스로 새것이라고 말해서 `INSERT`가 나가요. 키가 겹쳐 실패하고 글은 `처음` 그대로예요.**

**바꾼 엔티티**

```java src=ExerciseTest#ex05-entity
@Entity(name = "ForgetfulMemo") static class ForgetfulMemo implements Persistable<String> {
    @Id String id;
    String text;
    @Transient boolean isNew = true;
    @Override public String getId() { return id; }
    @Override public boolean isNew() { return isNew; }
    @PostPersist void markNotNew() { isNew = false; }   // @PostLoad를 지웠어요
}
```

**결과**

```text out=ex-05
읽어 온 메모의 isNew: true
save: SQLIntegrityConstraintViolationException: Duplicate entry 'm1' for key 'ForgetfulMemo.PRIMARY'
INSERT 1번, DB의 내용 = 처음
```

`save`는 DB에 묻지 않고 `isNew()`를 믿어요. `@Transient` 필드는 DB에서 읽어 채우지 않으니 언제나 `true`로 시작해요. 그래서 **저장한 뒤(`@PostPersist`)와 읽은 뒤(`@PostLoad`) 둘 다** 꺼야 해요.

표에 유일 제약이 없었다면 오류도 없이 같은 메모가 두 줄이 됐을 거예요. 여기서는 기본키가 막았어요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-05|문제 05]] · 배운 곳 [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05|05장]]

### 06. 어떤 조회가 먼저 flush를 부를까 ^sol-06

**답: 대여소 표를 읽는 두 번째 조회만 `UPDATE`를 먼저 내보내요. 그래서 결과가 0건이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex06
for (String jpql : List.of("select count(r) from Rental r",
        "select count(r) from Rental r where r.station.nameKo = '가람역'")) {
    tx.executeWithoutResult(status -> {
        em.find(Station.class, S1).rename("새 이름");
        Long count = em.createQuery(jpql, Long.class).getSingleResult();
        status.setRollbackOnly();
    });
}
```

**결과**

```text out=ex-06
select count(r) from Rental r
  조회 전에 UPDATE 0번, 결과 8건
select count(r) from Rental r where r.station.nameKo = '가람역'
  조회 전에 UPDATE 1번, 결과 0건
```

Hibernate는 조회가 읽을 표와 밀린 변경의 표가 **겹치는지** 봐요. 첫 번째 조회는 `rental`만 읽어서 대여소 변경을 기다리게 둬요. 두 번째는 조인으로 `station`을 읽으니 먼저 내보내요.

이 판단은 `AUTO` 방식에서 Hibernate가 하는 일이에요. 표준은 "조회 결과에 영향을 줄 수 있는 변경이 보이게 하라"까지만 정해요. 네이티브 SQL은 어떤 표를 읽는지 알기 어려워서 다르게 움직여요. [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]에서 비교했어요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-06|문제 06]] · 배운 곳 [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]

### 07. 떼어 낸 것과 다시 읽은 것 ^sol-07

**답: 두 번 다 `UPDATE`는 1번이고, S1의 변경만 사라져요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex07
tx.executeWithoutResult(status -> {
    Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
    one.rename("하나"); two.rename("둘");
    em.detach(one);                 // S1은 이제 지켜보지 않아요
});
tx.executeWithoutResult(status -> {
    Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
    one.rename("셋"); two.rename("넷");
    em.refresh(one);                // S1은 DB의 값으로 돌아가요
});
```

**결과**

```text out=ex-07
detach:  UPDATE 1번, S1 가람역, S2 둘
refresh: UPDATE 1번, S1 가람역, S2 넷
```

| S1에 한 일 | S1의 변경이 사라진 이유 | 그 뒤의 S1 |
|---|---|---|
| `detach` | 관리에서 빠져서 비교하지 않아요 | 바꾼 값을 든 채 남아요 |
| `refresh` | DB의 값이 객체를 덮어써요 | 계속 관리돼요 |

둘 다 오류가 없어요. **바꾼 것을 지키려면 먼저 `flush`를 불러야 해요.**

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-07|문제 07]] · 배운 곳 [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07|07장]]

## 3부. 정확한 엔티티와 키 설계

### 08. getter에서 setter로 옮기면 나아질까 ^sol-08

**답: 첫 번째 읽기에서 `UPDATE`가 1번 나가고, 두 번째에는 0번이에요. 자리를 옮겨도 나아지지 않아요.**

**바꾼 엔티티**

```java src=ExerciseTest#ex08
@Entity(name = "SetterStop") static class SetterStop {
    private Long id;
    private String name;
    @Id public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name.strip(); }   // 옮겼어요
}
```

**결과**

```text out=ex-08
첫 번째 읽기: UPDATE 1번
두 번째 읽기: UPDATE 0번
DB에 남은 이름의 길이 3글자
```

이 엔티티는 getter에 `@Id`가 있어서 Hibernate도 getter와 setter로 값을 옮겨요. DB에서 읽은 5자는 setter를 지나며 3자가 되고, 커밋할 때 비교하면 **처음 읽은 5자와 달라요.** 한 번 고쳐 쓰면 DB도 3자가 되니 두 번째는 조용해요.

고치는 방법은 `@Id`를 필드에 두고, 공백은 이름을 바꾸는 메서드에서 지우는 거예요. 이미 있는 자료의 공백은 이관 SQL로 한 번에 정리해요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-08|문제 08]] · 배운 곳 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08|08장]]

### 09. 번호를 하나씩 받으면 ^sol-09

**답: `nextval`이 5번 나가요. 간격이 다른 시퀀스를 연결하면 앱이 시작할 때 멈춰요.**

**결과 (PostgreSQL)**

```text out=postgres/ex-09
allocationSize = 1, 다섯 건: nextval 5번, INSERT 5번
1씩 증가하는 시퀀스 + allocationSize = 50: MappingException: The increment size of the [one_by_one_db] sequence is set to [50] in the entity mapping but the mapped database sequence increment size is [1]
```

`allocationSize`는 "한 번 물어보면 몇 개를 쓸 수 있나"예요. DB의 시퀀스가 1씩만 느는데 자바가 50개를 쓴다고 믿으면, 다른 서버가 받은 번호와 **겹칠 수 있어요.** 그래서 `validate`가 둘의 간격을 비교해 멈춰 줘요. 검사를 끄면 이 안전장치도 사라져요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest" -Pdb=postgres`

[[JPA_연습문제#^ex-09|문제 09]] · 배운 곳 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09|09장]]

### 10. 번호만으로 묶으면 누가 합쳐질까 ^sol-10

**답: A 지역의 R02와 B 지역의 R02가 합쳐져서 9,000원이 돼요. 실제로는 1,000원과 8,000원이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex10
List<PaymentAttempt> captured = em.createQuery(
        "select p from PaymentAttempt p where p.payState = :state",
        PaymentAttempt.class).setParameter("state", PayState.CAPTURED)
        .getResultList();
Map<String, Integer> byText = captured.stream().collect(Collectors.groupingBy(
        p -> p.getRental().getId().getRentalId(), TreeMap::new,
        Collectors.summingInt(PaymentAttempt::getAmountKrw)));
Map<RentalId, Integer> byKey = captured.stream().collect(Collectors.groupingBy(
        p -> p.getRental().getId(),
        Collectors.summingInt(PaymentAttempt::getAmountKrw)));
```

**결과**

```text out=ex-10
번호 문자열로: R02 = 9,000원
RentalId로:    A/R02 = 1,000원, B/R02 = 8,000원
```

대여 번호는 **지역 안에서만** 하나예요. 키의 일부만 쓰면 다른 지역의 돈이 섞여요. 오류가 나지 않고, 한 지역만 있는 개발 자료에서는 맞는 답이 나와서 더 위험해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-10|문제 10]] · 배운 곳 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]

### 11. 끝을 포함하면 어느 대여가 두 번 셀까 ^sol-11

**답: 7월 1일 0시의 `T-4`가 두 달에 다 들어가서, 실제 2건이 3건이 돼요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex11
String closed = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
        + "and r.startedUtc between :from and :until order by r.startedUtc";
String halfOpen = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
        + "and r.startedUtc >= :from and r.startedUtc < :until order by r.startedUtc";
```

**결과**

```text out=ex-11
between:    6월 [T-3, T-4], 7월 [T-4], 더하면 3건
>= 와 <:    6월 [T-3], 7월 [T-4], 더하면 2건
```

`between`은 양쪽 끝을 모두 포함해요. 끝을 `23:59:59`로 줄이면 이번에는 그 뒤의 1초 미만이 빠져요. **시작은 포함하고 끝은 포함하지 않게** 쓰면 칸을 어떻게 나눠도 겹치거나 비지 않아요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[JPA_연습문제#^ex-11|문제 11]] · 배운 곳 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11|11장]]

## 4부. 관계의 주인과 변경 전파

### 12. 목록에서만 빼면 ^sol-12

**답: 아무 일도 없어요. `UPDATE`는 0번이고 외래키는 1 그대로예요.**

**바꾼 코드**

```java src=ExerciseTest#ex12
v.run(em -> {
    Ch12OwnerTest.Rack rack = em.find(Ch12OwnerTest.Rack.class, 1L);
    Ch12OwnerTest.Cycle cycle = rack.cycles.getFirst();
    rack.cycles.remove(cycle);      // cycle.rack은 그대로 뒀어요
});
```

**결과**

```text out=ex-12
UPDATE 0번, 외래키 = 1
다시 읽은 목록 1대
```

외래키를 쓰는 것은 주인인 `Cycle.rack` 하나예요. `mappedBy`가 붙은 목록은 읽기만 해요. 메모리에서는 0대로 보이다가 다시 읽으면 1대로 돌아오니, 그 사이의 코드가 **틀린 목록을 믿게** 돼요. 자전거를 빼는 메서드 하나에서 양쪽을 함께 바꾸세요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-12|문제 12]] · 배운 곳 [[JPA-4부_관계의_주인과_변경_전파#^jpa-12|12장]]

### 13. 대여소만 A로 거르면 ^sol-13

**답: 8행이에요. B 지역의 대여가 A 지역의 대여소 이름을 달고 끼어들어요.**

**바꾼 SQL**

```java src=ExercisePart4To6Test#ex13
String sql = """
        select r.tenant_id, r.rental_id, s.name_ko from rental r
        join station s on s.station_id = r.station_id
        where s.tenant_id = 'A' order by r.tenant_id, r.rental_id""";
```

**결과**

```text out=ex-13
8행
  A/R01 가람역
  A/R02 가람역
  A/R03 가람역
  A/R04 도서관
  A/R05 도서관
  A/R06 시청
  A/R07 가람역
  B/R02 가람역
```

`where`는 대여소만 걸렀어요. B의 대여도 번호가 `S1`로 같으니 A의 가람역과 짝이 됐어요. 조인 조건에 `s.tenant_id = r.tenant_id`가 들어가야 해요.

**행 수만 보면 7과 8이라 눈치채기 어려워요.** 결과에 대여의 지역을 함께 찍어 보세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-13|문제 13]] · 배운 곳 [[JPA-4부_관계의_주인과_변경_전파#^jpa-13|13장]]

### 14. `orphanRemoval`만 끄면 ^sol-14

**답: 목록에서 뺀 사진은 남아요. 초안을 지우면 그때 목록에 있는 사진만 함께 지워져요.**

**바꾼 코드**

```java src=ExerciseTest#ex14
// 목록에서만 빼요
v.run(em -> em.find(KeepDraft.class, 1L).photos.removeFirst());
v.run(em -> {
    KeepPhoto photo = em.find(KeepDraft.class, 1L).photos.removeFirst();
    photo.draft = null;  // 주인 쪽도 끊어요
});
v.run(em -> em.remove(em.find(KeepDraft.class, 1L)));
```

**결과**

```text out=ex-14
목록에서만 빼면:       DELETE 0번, UPDATE 0번, 남은 사진 3장
주인 쪽까지 끊으면:    DELETE 0번, UPDATE 1번, 남은 사진 3장
초안을 지우면:         DELETE 3번, 남은 사진 1장
```

- 목록에서만 빼면 주인 쪽(`photo.draft`)이 그대로라 SQL이 하나도 없어요.
- 주인 쪽까지 끊으면 `draft_id`만 `null`이 되고, 어느 초안에도 속하지 않는 사진이 남아요.
- 초안을 지울 때 `DELETE` 3번은 남은 사진 2장과 초안 1개예요. 앞에서 끊은 사진은 남아요.

`REMOVE`는 **부모를 지울 때** 따라가는 일이고, `orphanRemoval`은 **부모와 헤어졌을 때** 지우는 일이에요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-14|문제 14]] · 배운 곳 [[JPA-4부_관계의_주인과_변경_전파#^jpa-14|14장]]

### 15. 자식 타입으로 조회하면 ^sol-15

**답: 자식 타입이면 부모 표와 1번, 부모 타입이면 자식 수만큼 2번이에요.**

| 조회 | 조인 | 함께 읽는 표 |
|---|---|---|
| `select p from JSingle p` | **1번** | 부모 `JPass` |
| `select p from JPass p` | **2번** | 자식 `JMonth`, `JSingle` |

> [!quote]- 실행 기록 원본: 두 조회의 SQL
> ```text out=ex-15
> select p from JSingle p: 조인 1번
>  1  select j1_0.id,j1_1.price,j1_0.minutes
>       from JSingle j1_0
>       join JPass j1_1 on j1_0.id=j1_1.id
>       → 읽은 행 1
>  2  [commit]
> 
> select p from JPass p: 조인 2번
>  1  select j1_0.id,case when j1_2.id is not null then 1 when j1_1.id is not null then 2 end,j1_0.price,j1_1.days,j1_2.minutes
>       from JPass j1_0
>       left join JMonth j1_1 on j1_0.id=j1_1.id
>       left join JSingle j1_2 on j1_0.id=j1_2.id
>       → 읽은 행 1
>  2  [commit]
> ```

자식을 콕 집으면 어느 표를 볼지 이미 알아요. 부모로 물으면 실제 종류를 몰라서 자식 표를 모두 `left join`하고, `case`로 종류를 가려내요. **자식이 늘 때마다 부모 조회의 조인도 늘어요.**

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-15|문제 15]] · 배운 곳 [[JPA-4부_관계의_주인과_변경_전파#^jpa-15|15장]]

## 5부. 조회를 설계하는 도구

### 16. 정렬에서만 건너가도 ^sol-16

**답: 1행만 나와요. 정렬에서 점으로 건너가도 안쪽 조인이 되어 거치대 없는 자전거가 사라져요.**

| 정렬을 적은 방법 | 나간 조인 | 결과 |
|---|---|---|
| `order by c.rack.name` | `join` | **1행** |
| `left join c.rack k order by k.name` | `left join` | **2행** |

> [!quote]- 실행 기록 원본: 두 정렬의 SQL
> ```text out=ex-16
> select c.id from Cycle c order by c.rack.name
>   → 1행
>  1  select c1_0.id from Cycle c1_0 join Rack r1_0 on r1_0.id=c1_0.rack_id order by r1_0.name
>       → 읽은 행 1
>  2  [commit]
> 
> select c.id from Cycle c left join c.rack k order by k.name
>   → 2행
>  1  select c1_0.id
>       from Cycle c1_0
>       left join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by r1_0.name
>       → 읽은 행 2
>  2  [commit]
> ```

점으로 연관을 건너가면 `select`, `where`, `order by` 어디서든 안쪽 조인이에요. 없는 것도 보여야 하면 `left join`을 직접 적고 그 별칭으로 정렬하세요.

이때 이름이 `null`인 행의 자리는 DB마다 달라요. MySQL은 오름차순에서 `null`이 앞에, PostgreSQL은 뒤에 와요. 순서가 중요하면 `nulls last`를 적어요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-16|문제 16]] · 배운 곳 [[JPA-5부_조회를_설계하는_도구#^jpa-16|16장]]

### 17. 밑줄 하나의 차이 ^sol-17

**답: 앞의 것은 글자 하나로 두 지역의 S1을 모두 찾고(5건), 뒤의 것은 복합키로 A 지역만 찾아요(4건).**

**더한 메서드**

```java src=ExercisePart4To6Test#ex17
interface Rentals extends Repository<Rental, RentalId> {
    List<Rental> findByStationId(String stationId);  // Rental.stationId 필드
    List<Rental> findByStation_Id(StationId id);  // Rental.station 안의 id
}
```

| 메서드 | 받는 값 | 나간 `where` | 결과 |
|---|---|---|---|
| `findByStationId` | `String` | `station_id = ?` | **5건**(B 지역 포함) |
| `findByStation_Id` | `StationId` | `(station_id, tenant_id) = (?, ?)` | **4건** |

> [!quote]- 실행 기록 원본: 두 메서드의 SQL
> ```text out=ex-17
> findByStationId("S1"): 5건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.station_id=?
>       바인딩 S1  → 읽은 행 5
> 
> findByStation_Id(A/S1): 4건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.station_id,r1_0.tenant_id)=(?,?)
>       바인딩 S1 | A  → 읽은 행 4
> ```

Spring Data는 이름을 통째로 필드에서 먼저 찾아요. `Rental.stationId`가 있으니 `StationId`는 그 글자 필드가 돼요. 밑줄은 "여기서 끊어서 `station` 안의 `id`를 보라"는 표시예요.

**첫 번째 메서드에는 지역 조건이 없어요.** 이런 표에서는 지역을 받지 않는 조회 메서드를 두지 마세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-17|문제 17]] · 배운 곳 [[JPA-5부_조회를_설계하는_도구#^jpa-17|17장]]

### 18. 조건을 어디에 두느냐 ^sol-18

**답: S3과 S4가 사라져요. 까닭은 서로 달라요.**

**두 쿼리**

```java src=ExercisePart4To6Test#ex18
String inOn = """
        select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
        from Station s
        left join Rental r on r.station = s and r.rideState = CLOSED
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A'
        group by s.id.stationId order by s.id.stationId""";
String inWhere = """
        select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
        from Station s
        left join Rental r on r.station = s
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A' and r.rideState = CLOSED
        group by s.id.stationId order by s.id.stationId""";
```

**결과**

```text out=ex-18
on에 두면:    [S1=2000, S2=500, S3=0, S4=0]
where에 두면: [S1=2000, S2=500]
```

| 대여소 | `left join` 뒤의 행 | `where r.rideState = CLOSED` |
|---|---|---|
| S3 시청 | 타는 중인 R06 | `OPEN`이라 떨어져요 |
| S4 공원 | 대여 쪽이 모두 `NULL` | `NULL = CLOSED`는 참이 아니라 떨어져요 |

`on`은 **짝을 고르는 조건**이고 `where`는 **완성된 행을 거르는 조건**이에요. 0원인 대여소도 보여야 하면 오른쪽 표의 조건은 `on`에 두세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-18|문제 18]] · 배운 곳 [[JPA-5부_조회를_설계하는_도구#^jpa-18|18장]]

### 19. 글자가 규칙이 되지 않게 ^sol-19

**답: 이스케이프해야 해요. 그대로 넣으면 `%`가 "아무 글자나"로 읽혀 모든 대여소가 나와요.**

**더한 코드**

```java src=ExercisePart4To6Test#ex19
/** 사용자가 적은 %와 _를 글자 그대로 찾게 바꿔요. 이스케이프 문자는 !예요. */
static String escape(String text) {
    return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
}

private List<String> named(String part) {
    return em.createQuery("""
            select s.nameKo from Station s
            where s.id.tenantId = 'A' and s.nameKo like :pattern escape '!'
            order by s.id.stationId""", String.class)
            .setParameter("pattern", "%" + escape(part) + "%").getResultList();
}
```

**결과**

```text out=ex-19
'%'를 그대로 넣으면:  [가람역, 도서관, 시청, 공원, 50% 할인역]
'%'를 이스케이프하면: [50% 할인역]
'역'으로 찾으면:      [가람역, 50% 할인역]
```

- 이스케이프 문자 자신(`!`)도 **가장 먼저** 바꿔야 해요. 순서가 바뀌면 방금 넣은 `!`가 두 번 바뀌어요.
- `\` 대신 `!`를 쓴 것은 자바 문자열과 MySQL이 `\`를 한 번씩 더 해석하기 때문이에요.
- 앞에 `%`가 붙은 검색은 보통의 인덱스로 시작 위치를 정할 수 없어요. 건수의 상한을 함께 두세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-19|문제 19]] · 배운 곳 [[JPA-5부_조회를_설계하는_도구#^jpa-19|19장]]

## 6부. 로딩과 N+1과 페이지네이션

### 20. 문자열에 붙이기만 했는데 ^sol-20

**답: 1번 나가요. 그런데 찍히는 것은 쓸모없는 클래스 이름과 숫자예요.**

**바꾼 코드**

```java src=ExercisePart4To6Test#ex20
Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
long before = SqlTrace.count("select");
String text = "대여소 " + rental.getStation();
```

**결과**

```text out=ex-20
추가 SELECT 1번, 읽었나 true
찍힌 글자 대여소 pebble.station.Station@…
```

`rental.getStation()`은 대역 객체예요. 대역은 키를 묻는 메서드가 아니면 무엇이든 **진짜 객체를 불러온 다음** 넘겨요. `toString()`도 그래요. 진짜 `Station`은 물려받은 기본 `toString`을 실행하니 이름은 나오지 않아요.

로그에는 엔티티 대신 `rental.getStation().getId()`처럼 키를 적으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-20|문제 20]] · 배운 곳 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]

### 21. 식으로 세는 쿼리 수 ^sol-21

**답: 배치가 있으면 12번, 끄면 1,041번이에요.**

| | 목록 | 대여소 | 결제 | 합 |
|---|---|---|---|---|
| 배치 100 | 1 | 40 ÷ 100 → 1 | 1,000 ÷ 100 = 10 | **12** |
| 배치 끔 | 1 | 서로 다른 대여소 40 | 대여마다 1,000 | **1,041** |

**센 코드**

```java src=ExercisePart4To6Test#ex21
em.unwrap(Session.class).setFetchBatchSize(size);      // 1이면 하나씩 읽어요
List<Rental> june = em.createQuery("select r from Rental r "
        + "where r.id.tenantId = 'A' and r.riderId = 'U9'", Rental.class)
        .getResultList();
june.forEach(r -> r.getStation().getNameKo());
june.forEach(r -> r.getAttempts().size());
```

**결과**

```text out=ex-21
배치 크기 100: 대여 1,000건, SELECT 12번
배치 크기 1: 대여 1,000건, SELECT 1,041번
```

- 이미 읽은 대여소는 1차 캐시에서 꺼내요. 그래서 단건 연관은 40번에서 멈춰요.
- 결제가 없는 대여도 "없음"을 알려면 물어봐야 해요. 그래서 컬렉션은 대여의 수만큼이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-21|문제 21]] · 배운 곳 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21|21장]]

### 22. 둘 다 Set으로 바꾸면 ^sol-22

**답: 결제는 3개로 맞지만 SQL이 읽은 행은 12행 그대로예요.**

**바꾼 매핑**

```java src=ExerciseTest#ex22
@OneToMany(mappedBy = "ride") Set<TwoSetCharge> charges = new LinkedHashSet<>();
@OneToMany(mappedBy = "ride") Set<TwoSetPhoto> photos = new LinkedHashSet<>();
```

**결과**

```text out=ex-22
SQL이 읽은 행 12, 결제 3개, 사진 4개
```

`Set`은 자바에 도착한 다음 중복을 버려요. DB가 만들고 네트워크로 보낸 행은 3 × 4 그대로예요. 결제 30건에 사진 40장이면 1,200행이에요. 컬렉션이 둘이면 **따로 읽으세요.** 배치 로딩이나 쿼리 두 번이면 3 + 4행이에요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[JPA_연습문제#^ex-22|문제 22]] · 배운 곳 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22|22장]]

### 23. 방향이 섞인 커서 ^sol-23

**답: "시각이 더 이르거나, 시각이 같고 번호가 더 크거나"로 풀어 써야 해요. 한 번에 비교하면 R04를 잃어요.**

**바꾼 쿼리**

```java src=ExercisePart4To6Test#ex23
String next = """
        select r from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
          and (r.startedUtc < :time
               or (r.startedUtc = :time and r.id.rentalId > :id))
        order by r.startedUtc desc, r.id.rentalId asc""";
```

**결과**

```text out=ex-23
[R07, R05]
[R03, R04]
[R02, R01]
커서 R03에서 (시각, 번호) < (…)로 쓰면: [R02, R01]
```

`(a, b) < (x, y)`는 두 열을 **같은 방향**으로만 비교해요. 여기서는 시각은 작아지고 번호는 커져야 하니 한 줄로 쓸 수 없어요. `or`로 풀 때는 지역 조건이 풀리지 않게 **바깥 괄호**를 꼭 둬요.

방향이 같으면 인덱스 하나를 그대로 거꾸로 읽을 수 있어요. 꼭 섞어야 하는 요구가 아니라면 방향을 맞추는 쪽이 간단해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[JPA_연습문제#^ex-23|문제 23]] · 배운 곳 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23|23장]]

## 7부. 쓰기 경계와 동시성

### 24. 이미 나간 UPDATE도 되돌아갈까 ^sol-24

**답: `가람역`이에요. 나간 `UPDATE`도 커밋되기 전이면 함께 되돌아가요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex24
tx.executeWithoutResult(status -> {
    em.find(Station.class, S1).rename("중앙역");
    em.flush();  // UPDATE는 이미 나갔어요
    throw new IllegalStateException("업무 규칙 위반");
});
```

**결과**

```text out=ex-24
DB의 이름 가람역
 1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
      from station s1_0
      where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
      바인딩 S1 | A  → 읽은 행 1
 2  update station set name_ko=? where station_id=? and tenant_id=?
      바인딩 중앙역 | S1 | A  → 바뀐 행 1
 3  [rollback]
```

`flush`는 보내는 일이고 확정은 커밋이 해요. 마지막 줄이 `[rollback]`이면 그 위에 무엇이 찍혀 있든 남지 않아요. `flush`로 얻는 것은 **제약 위반을 일찍 아는 것**이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[JPA_연습문제#^ex-24|문제 24]] · 배운 곳 [[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]]

### 25. 스스로를 기다리는 두 트랜잭션 ^sol-25

**답: 정해 둔 10초를 기다린 뒤 잠금 예외가 나요. 둘 다 남지 않아요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex25
tx.executeWithoutResult(outer -> {
    em.find(Station.class, S1).rename("바깥");
    em.flush();  // S1 행을 잠갔어요. 풀리는 것은 바깥이 끝날 때예요
    fresh.executeWithoutResult(inner -> em.find(Station.class, S1).rename("안쪽"));
});
```

**결과**

```text out=ex-25
약 10초 뒤 CannotAcquireLockException
DB의 이름 가람역
```

잠금의 주인은 스레드가 아니라 **DB의 트랜잭션**이에요. 안쪽은 바깥이 끝나길 기다리고, 바깥은 안쪽 메서드가 돌아오길 기다려요. DB는 한쪽의 기다림만 보니 교착 상태로 알아채지 못하고, 시간이 다 되어야 끝나요.

기다리는 시간을 정하지 않으면 MySQL은 50초, PostgreSQL은 끝없이 기다리는 것이 기본값이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[JPA_연습문제#^ex-25|문제 25]] · 배운 곳 [[JPA-7부_쓰기_경계와_동시성#^jpa-25|25장]]

### 26. 응답에 담을 버전은 언제 읽을까 ^sol-26

**답: 직후에는 7, `flush` 뒤에는 8이에요. 응답에 담을 버전은 `flush` 뒤에 읽어요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex26
Bike bike = bikes.findById(new BikeId("A", "B17")).orElseThrow();
bike.hold();
int before = bike.getVersionNo();
bikes.flush();
int after = bike.getVersionNo();
```

**결과**

```text out=ex-26
flush 전 7, flush 뒤 8
```

버전은 자바 메서드가 아니라 **`UPDATE`를 만들 때** 올라가요. 트랜잭션이 끝난 뒤에 읽어도 돼요. 다만 `flush` 뒤에 롤백되면 객체에는 8이 남고 DB는 7이에요. 실패한 객체는 버리고 다시 읽으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[JPA_연습문제#^ex-26|문제 26]] · 배운 곳 [[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]

### 27. 비운 뒤에 옛 변수를 고치면 ^sol-27

**답: 대여소는 S1 그대로, 요금은 900원이에요. 대여소 변경은 소리 없이 사라져요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex27
Rental rental = em.find(Rental.class, new RentalId("A", "R03"));
Station park = em.find(Station.class, new StationId("A", "S4"));
em.flush();
em.createQuery("update Rental r set r.feeKrw = r.feeKrw - 100 where r.id.tenantId = 'A' and r.rideState = CLOSED and r.feeKrw >= 100").executeUpdate();
em.clear();
rental.departFrom(park);                                    // 준영속 객체예요
```

**결과**

```text out=ex-27
관리 중인가 false
커밋된 값 S1 900
```

`clear` 뒤의 `rental`은 아무도 지켜보지 않는 객체예요. 값은 바뀌지만 `UPDATE`가 없어요. 벌크와 `clear` 다음에도 고칠 것이 있으면 **다시 찾아서** 고치세요. 가장 쉬운 방법은 벌크를 트랜잭션의 맨 앞에 두거나 따로 떼는 거예요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[JPA_연습문제#^ex-27|문제 27]] · 배운 곳 [[JPA-7부_쓰기_경계와_동시성#^jpa-27|27장]]

## 8부. 운영 가능한 코드로 다듬기

### 28. 진행 위치를 따로 적으면 ^sol-28

**답: 이미 넣은 100건을 다시 넣으려다 키가 겹쳐 실패해요.**

**바꾼 코드**

```java src=Ch28BatchTest#ex28
v.run(em -> em.createQuery("select o from OldReading o where o.id <= 100", OldReading.class)
        // 100건 복사하고 커밋
        .getResultList().forEach(o -> em.persist(new NewReading(o))));
// 여기서 서버가 꺼졌어요. 진행 위치를 적는 두 번째 트랜잭션은 실행되지 못했어요
```

**결과**

```text out=ex-28
꺼진 뒤: 새 표 100건, 진행 위치 0
다시 시작: SQLIntegrityConstraintViolationException: Duplicate entry '100' for key 'NewReading.PRIMARY'
```

자료와 위치가 **따로 커밋되면 둘이 어긋나는 순간**이 생겨요. 같은 트랜잭션에 넣으면 둘 다 남거나 둘 다 없어요.

여기서는 기본키가 겹침을 막아 줘서 알 수 있었어요. 번호를 새로 매기는 복사였다면 오류 없이 100건이 두 번 들어가요.

확인하는 테스트: `./gradlew :variants:test --tests "*Ch28BatchTest"`

[[JPA_연습문제#^ex-28|문제 28]] · 배운 곳 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]]

### 29. 카드 목록을 조회 한 번으로 ^sol-29

**답: 필요한 다섯 값만 고르고, 성공액은 카드마다 스칼라 서브쿼리로 더해요.**

**더한 코드**

```java src=ExercisePart8Test#ex29
record Card(String rentalId, String stationName, Instant startedUtc, Integer feeKrw, Long paidKrw) {}

private List<Card> recentCards() {
    return em.createQuery("""
            select r.id.rentalId, s.nameKo, r.startedUtc, r.feeKrw,
                   (select coalesce(sum(p.amountKrw), 0) from PaymentAttempt p where p.rental = r and p.payState = CAPTURED)
            from Rental r join r.station s
            where r.id.tenantId = 'A'
            order by r.startedUtc desc, r.id.rentalId desc""", Card.class).setMaxResults(4).getResultList();
}
```

**결과**

```text out=ex-29
Card[rentalId=R07, stationName=가람역, startedUtc=2026-05-18T15:00:00Z, feeKrw=700, paidKrw=0]
Card[rentalId=R05, stationName=도서관, startedUtc=2026-05-18T14:59:59Z, feeKrw=0, paidKrw=0]
Card[rentalId=R06, stationName=시청, startedUtc=2026-05-18T06:00:00Z, feeKrw=null, paidKrw=0]
Card[rentalId=R04, stationName=도서관, startedUtc=2026-05-18T00:00:00Z, feeKrw=500, paidKrw=200]
SELECT 1번
```

- 결제를 조인하지 않으니 카드의 수가 변하지 않아요. `setMaxResults(4)`도 카드 4장이라는 뜻 그대로예요.
- `coalesce(sum(...), 0)`이 결제 없는 대여를 0으로 만들어요. 요금에는 쓰지 않았어요. **아직 모르는 것과 0원은 달라요.**
- 서브쿼리는 카드 4장에 대해서만 돌아요. 수천 줄을 뽑는 화면이면 먼저 묶어서 더한 뒤 조인하는 쪽과 비교하세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart8Test"`

[[JPA_연습문제#^ex-29|문제 29]] · 배운 곳 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29|29장]]

### 30. 너무 일찍 조이면 ^sol-30

**답: 빈 칸이 하나 있어서 실패해요. 옛 앱을 모두 내리고, 한 번 더 채운 다음에 바꿔요.**

**조이는 SQL**

```java src=Ch30MigrationTest#ex30
String tighten = LabDb.isMySql() ? "ALTER TABLE notice MODIFY category VARCHAR(20) NOT NULL"
                                 : "ALTER TABLE notice ALTER COLUMN category SET NOT NULL";
```

**결과**

```text out=ex-30
바로 조이기: 실패 - MysqlDataTruncation: Data truncation: Invalid use of NULL value
다시 채우고 조이기: 성공
그 뒤에 옛 앱이 저장하면: 저장 실패 - SQLException: Field 'category' doesn't have a default value
```

| 차례 | 할 일 | 빠뜨리면 |
|---|---|---|
| 먼저 | 옛 앱을 모두 내려요 | 조인 다음부터 옛 앱의 저장이 실패해요 |
| 그다음 | 남은 빈 칸을 다시 채워요 | `NOT NULL`이 실패해요 |
| 마지막 | `NOT NULL`로 바꿔요 | - |

확인하는 테스트: `./gradlew :variants:test --tests "*Ch30MigrationTest"`

[[JPA_연습문제#^ex-30|문제 30]] · 배운 곳 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]]

### 31. 초록인데 저장은 안 되는 서비스 ^sol-31

**답: 되돌리는 시험은 통과하고, 커밋하는 시험만 실패해요. 실제 서비스에서는 저장되지 않아요.**

**틀린 서비스**

```java src=ExercisePart8Test#ex31
static class ReadOnlyRename {  // 틀림: 쓰기 메서드에 readOnly를 붙였어요
    private final StationRepository stations;
    ReadOnlyRename(StationRepository stations) { this.stations = stations; }
    @Transactional(readOnly = true)
    public void rename(String name) { stations.findById(new StationId("A", "S1")).orElseThrow().rename(name); }
}
```

**결과**

```text out=ex-31
테스트의 트랜잭션 안(flush·clear까지): 중앙역
테스트가 트랜잭션을 열지 않았을 때:   가람역
```

테스트가 먼저 연 쓰기 트랜잭션에 서비스가 올라타면 `readOnly`는 무시돼요. 그래서 `UPDATE`가 나가요. 실제 요청에서는 서비스가 트랜잭션을 직접 열고, Hibernate는 읽기 전용이라 변경을 내보내지 않아요.

**쓰기 서비스는 트랜잭션을 열지 않은 시험**에서 부르고, 끝난 뒤 새 트랜잭션에서 읽으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart8Test"`

[[JPA_연습문제#^ex-31|문제 31]] · 배운 곳 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31|31장]]

## 9부. 돌멩이 서비스 통합 실전

### 32. 언제 결제됐는지 묻는다면 ^sol-32

**답: 지금은 구할 수 없어요. 결제가 확정된 시각이 필요하고, 그러면 18일은 1,800원이에요.**

**더한 표와 쿼리**

```java src=ExercisePart9Test#ex32
jdbc.execute("create temporary table payment_time (attempt_id varchar(24) primary key, captured_utc timestamp(0) not null)");
// P03은 한국 시각으로 19일이에요
Map.of("P02", "2026-05-18 01:00:00", "P03", "2026-05-18 15:30:00",
       "P04", "2026-05-18 02:00:00", "P05", "2026-05-18 10:00:00")
        .forEach((id, at) -> jdbc.update("insert into payment_time values (?, " + "timestamp '" + at + "')", id));
String byDay = """
        select coalesce(sum(p.amount_krw), 0)
        from payment_attempt p join payment_time t on t.attempt_id = p.attempt_id
        where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
          and t.captured_utc >= timestamp '%s' and t.captured_utc < timestamp '%s'""";
```

**결과**

```text out=ex-32
5월 18일에 결제된 금액 1,800원
5월 19일에 결제된 금액 400원
5월 18일에 시작한 대여의 결제 2,200원
```

| 묻는 것 | 날짜의 기준 | 5월 18일 |
|---|---|---|
| 그날 빌린 대여로 받은 돈 | `rental.started_utc` | 2,200원 |
| 그날 들어온 돈 | 결제 확정 시각 | 1,800원 |

둘 다 맞는 숫자예요. 화면의 이름을 "매출" 하나로 두면 두 팀이 서로 틀렸다고 말하게 돼요. **기준이 되는 시각을 이름에 넣으세요.**

여기서 넣은 결제 시각은 실습을 위해 지어낸 값이에요. 실제로는 이관 파일로 열을 더하고, 이미 있는 결제의 시각은 결제 대행사의 기록에서 가져와야 해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart9Test"`

[[JPA_연습문제#^ex-32|문제 32]] · 배운 곳 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32|32장]]

### 33. 시각을 앞에 둔 인덱스 ^sol-33

**답: S1은 62줄, S9는 그 주의 대여 5,600줄을 모두 읽어요. 원래 인덱스로는 20줄과 0줄이에요.**

**찾는 쿼리**

```java src=Ch33IndexTest#ex33
String page = """
        select rental_id from rental
        where tenant_id = 'A' and station_id = '%s' and ride_state = 'CLOSED'
          and started_utc >= timestamp '2026-02-01 00:00:00'
          and started_utc <  timestamp '2026-02-08 00:00:00'
        order by started_utc desc, rental_id desc limit 20""";
```

**결과 (MySQL)**

```text out=ex-33
(tenant_id, station_id, ride_state, started_utc, rental_id)
  S1: Limit rows=20 / Filter rows=20 / Covering index range scan rows=20
  S9: Limit rows=0 / Filter rows=0 / Covering index range scan rows=0
(tenant_id, started_utc, rental_id)
  S1: Limit rows=20 / Filter rows=20 / Index range scan rows=62
  S9: Limit rows=0 / Filter rows=0 / Index range scan rows=5600
```

| 인덱스의 순서 | S1에서 20건 | S9에서 0건 |
|---|---|---|
| 지역, 대여소, 상태, 시각, 번호 | 20줄 | 0줄 |
| 지역, 시각, 번호 | 62줄 | **5,600줄** |

시각이 앞에 있으면 그 주의 대여를 차례로 보면서 대여소가 맞는지 하나씩 물어요. S1은 금방 20건이 모이지만, S9는 **끝까지 봐야 없다는 것을 알아요.** 흔한 대여소로만 재면 이 차이를 놓쳐요.

PostgreSQL에서도 S9는 5,600줄을 읽고 버렸어요. 줄의 수는 이 자료의 값이에요. 여러분의 표에서는 실행 계획으로 다시 확인하세요.

확인하는 테스트: `./gradlew :measure:test --tests "*Ch33IndexTest"`

[[JPA_연습문제#^ex-33|문제 33]] · 배운 곳 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33|33장]]

### 34. 유일 제약이 없다면 ^sol-34

**답: 두 대가 모두 확보되고 같은 키의 승인이 2건 생겨요. 그 키로 다시 보내면 500이 나요.**

**결과**

```text out=ex-34
요청1     201 R1 버전 8
  트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
요청2     201 R2 버전 8
  트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
커밋된 자전거 A/B17=HELD·8 A/B18=HELD·8 B/B17=AVAILABLE·7
같은 키의 승인 2건
다시 보냄   처리하지 못한 예외(서버라면 500)
  트랜잭션 1: 키 조회 2행, rollback
```

조회와 저장 사이에는 늘 틈이 있어요. 자전거가 서로 다르니 자전거의 버전 검사도 둘을 말리지 못해요. **틈을 막는 것은 DB의 유일 제약뿐이에요.**

다음 재전송은 키로 승인을 찾다가 2행을 받아요. 하나여야 하는 조회라 예외가 나고, 이 사용자는 같은 키로는 더 나아갈 수 없어요.

확인하는 테스트: `./gradlew :core:test --tests "*Ch34VersionTest"`

[[JPA_연습문제#^ex-34|문제 34]] · 배운 곳 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34|34장]]

### 35. 덜 낸 대여를 찾는 규칙 ^sol-35

**답: 반납된 대여에 성공한 결제를 `left join`해서 더하고, 요금보다 적은 것만 골라요.**

**더한 규칙**

```java src=Ch35JudgeTest#ex35
String underpaid = """
        select r.rental_id, r.fee_krw - coalesce(sum(p.amount_krw), 0)
        from rental r
        left join payment_attempt p on p.tenant_id = r.tenant_id
                                   and p.rental_id = r.rental_id
                                   and p.pay_state = 'CAPTURED'
        where r.tenant_id = ? and r.ride_state = 'CLOSED'
        group by r.rental_id, r.fee_krw
        having coalesce(sum(p.amount_krw), 0) < r.fee_krw
        order by r.rental_id""";
```

**결과**

```text out=ex-35
R01 900원
R04 300원
R07 700원
```

| 대여 | 요금 | 성공한 결제 | 나오나요 |
|---|---|---|---|
| R01 | 900 | 없음 → 0 | **900원** |
| R04 | 500 | 200 | **300원** |
| R05 | 0 | 없음 → 0 | 0 < 0이 아니라서 빠져요 |
| R06 | `NULL` | 없음 | 반납 전이라 `where`에서 빠져요 |
| R07 | 700 | 없음 → 0 | **700원** |

`CAPTURED` 조건은 `on`에 둬야 해요. `where`로 옮기면 한 번도 안 낸 대여가 사라져서, **가장 급한 줄을 놓쳐요.**

확인하는 테스트: `./gradlew :core:test --tests "*Ch35JudgeTest"`

[[JPA_연습문제#^ex-35|문제 35]] · 배운 곳 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35|35장]]
