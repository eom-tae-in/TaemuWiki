---
tags: [spring, database]
---
# 7부. 쓰기 경계와 동시성 ^part-7

이전: [[JPA-6부_로딩과_N+1과_페이지네이션|6부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-8부_운영_가능한_코드로_다듬기|8부]]

> [!abstract] 7부에서 할 수 있게 되는 일
> 지금까지는 한 사람이 차례로 쓰는 세상이었어요. 7부에서는 **어디까지가 한 번의 일인지**(트랜잭션 경계) 정하고, **두 사람이 같은 자전거를 동시에 고를 때** 누가 이기는지 정해요. 롤백될 줄 알았는데 저장된 코드, 성공한 줄 알았는데 사라진 수정이 왜 생기는지 실험으로 확인해요.
>
> 먼저 알아야 할 것: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]의 flush와 커밋, [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07|07장]]의 준영속

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]] | `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? | 커밋될지 롤백될지 코드만 보고 말해요 |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] | 메서드가 둘이면 트랜잭션도 두 개일까? | 전파를 고르고 필요한 연결 수를 계산해요 |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] | 다른 사용자가 먼저 변경했다면 누가 성공할까? | 충돌을 알아채는 방법을 골라요 |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]] | 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? | 벌크와 엔티티를 섞어도 값을 잃지 않아요 |

---

## 24장. `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? ^jpa-24

### 먼저 답부터

**`@Transactional`은 메서드에 붙은 마법이 아니라, 그 객체 앞에 서 있는 문지기에게 주는 메모예요.**

![[jpa-24-1_문지기가_보는_것.svg]]

- 문지기를 **지나지 않은 호출**에는 아무 일도 일어나지 않아요.
- 문지기는 **밖으로 나온 예외**만 봐요. 검사 예외는 기본이 커밋이에요.
- DB 오류는 메서드가 끝난 뒤 **커밋 단계에서** 날 수 있어요.

### 어떤 일이 있었나요

> 대여소 이름을 바꾸고, 파일을 읽다가 예외가 났어요. 메서드에는 `@Transactional`이 붙어 있어요. 당연히 되돌아갔겠죠? DB를 열어 보니 **새 이름이 그대로 저장돼** 있어요.

이 장을 마치면 코드 한 토막을 보고 커밋인지 롤백인지 맞힐 수 있고, 경계를 서비스에 두는 이유를 말할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 검사 예외는 커밋돼요

**커밋(commit)은** 지금까지의 변경을 확정하는 것, **롤백(rollback)은** 모두 없던 일로 되돌리는 것이에요. **검사 예외(checked exception)는** `IOException`처럼 `throws`로 적거나 잡아야 컴파일되는 예외예요.

Spring은 `@Transactional`이 붙은 빈을 그대로 주지 않고, 그 클래스를 상속한 **프록시(proxy, 대신 서는 객체)를** 넣어 줘요. [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]의 Hibernate 프록시는 조회를 미루고, 이쪽은 트랜잭션을 열고 닫아요.

#### 실행 직전: 다섯 경우에 DB의 이름은 무엇일까요?

`RuntimeException`이 나감, `IOException`이 나감, `IOException`에 `rollbackFor`를 붙임, 메서드 안에서 잡음, 안쪽 서비스의 예외를 바깥 서비스가 잡음.

**코드: 검사 예외를 던지는 메서드**

```java src=Ch24RollbackTest#checked
@Transactional
public void renameThenChecked(String name) throws IOException {
    stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
    throw new IOException("파일을 읽지 못했어요");            // 검사 예외
}
```

**안쪽 서비스의 예외를 잡는 바깥 서비스**

```java src=Ch24RollbackTest#outer
@Service static class Outer {
    private final StationService inner;
    Outer(StationService inner) { this.inner = inner; }

    @Transactional
    public String catchInner() {
        try { inner.renameThenUnchecked("중앙역"); }
        catch (IllegalStateException e) { return "잡았으니 괜찮겠지?"; }
        return "";
    }
}
```

#### 실행 직후: 잡았는데 실패한 경우가 가장 뜻밖이에요

![[jpa-24-2_다섯_칸의_답.svg]]

메서드 안에서 잡으면 문지기는 예외를 보지 못해요. 정상으로 끝난 줄 알고 커밋해요.

**정확히 말하면** 어느 문지기를 지난 뒤에 잡았는지가 중요해요. 바깥 서비스는 예외를 잡고 값을 돌려줬는데, 부른 쪽은 `UnexpectedRollbackException`을 받았어요. **안쪽 서비스에도 문지기가 있기** 때문이에요.

![[jpa-24-3_되돌리기로_한_표시.svg]]

바깥이 성공한 줄 아는데 조용히 되돌리면 더 큰 사고가 나니까, Spring이 예외로 알려 줘요.

> [!quote]- 실행 기록 원본: 다섯 경우의 코드와 결과
> ```java src=Ch24RollbackTest#exceptions
> @Transactional
> public void renameThenUnchecked(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     // RuntimeException의 자식
>     throw new IllegalStateException("업무 규칙 위반");
> }
> 
> @Transactional
> public void renameThenChecked(String name) throws IOException {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     throw new IOException("파일을 읽지 못했어요");            // 검사 예외
> }
> 
> @Transactional(rollbackFor = IOException.class)
> public void renameThenCheckedWithRule(String name) throws IOException {
>     renameThenChecked(name);
> }
> 
> @Transactional
> public void renameThenSwallow(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     try { throw new IllegalStateException("업무 규칙 위반"); }
>     catch (IllegalStateException e) { /* 로그만 남기고 넘어가요 */ }
> }
> ```
>
> **결과**
>
> ```text out=24-exceptions
> 런타임 예외         받은 예외 IllegalStateException            끝 rollback DB의 이름 가람역
> 검사 예외           받은 예외 IOException                      끝 commit   DB의 이름 중앙역
> 검사 예외 + 규칙    받은 예외 IOException                      끝 rollback DB의 이름 가람역
> 안에서 잡음         받은 예외 예외 없음                            끝 commit   DB의 이름 중앙역
> 바깥에서 잡음       받은 예외 UnexpectedRollbackException      끝 rollback DB의 이름 가람역
> ```

### 같은 클래스 안에서 부르면 문지기를 지나지 않아요

![[jpa-24-4_문지기를_건너뛴_호출.svg]]

**코드: `rename`에만 `@Transactional`이 있어요**

```java src=Ch24RollbackTest#self
@Service static class StationService {
    private final StationRepository stations;
    StationService(StationRepository stations) { this.stations = stations; }

    @Transactional
    public boolean rename(String id, String name) {
        stations.findById(new StationId("A", id)).orElseThrow().rename(name);
        return active();   // 이 순간 트랜잭션이 있나?
    }

    public boolean renameFromInside(String id, String name) {
        return rename(id, name);   // this.rename(…)이에요. 프록시를 지나지 않아요
    }
```

안에서 부른 쪽은 이름을 바꾼 엔티티가 저장되지 않았어요. **예외도 없었어요.** 이것을 **자기 호출(self-invocation)이라고** 해요. `private` 메서드와 `@PostConstruct` 안의 호출도 같은 이유로 트랜잭션이 없어요.

| 고치는 방법 | 어떻게 | 언제 |
|---|---|---|
| 다른 빈으로 나눈다 | `rename`을 별도 서비스로 옮겨 주입받아요 | 기본 선택이에요. 경계가 눈에 보여요 |
| `TransactionTemplate` | 메서드 안에서 직접 `tx.execute(…)`로 감싸요 | 한 메서드 안에서 경계를 잘게 나눌 때 |
| 바깥 메서드에 붙인다 | `renameFromInside`에 `@Transactional`을 붙여요 | 둘이 같은 트랜잭션이면 될 때 |
| AspectJ 방식 | 프록시 대신 클래스 파일을 고쳐요 | 설정이 늘어요. 꼭 필요할 때만 |

> [!quote]- 실행 기록 원본: 밖에서 부를 때와 안에서 부를 때
> ```text out=24-self
> 주입받은 서비스의 클래스 Ch24RollbackTest$StationService$$SpringCGLIB$$…, 프록시인가 true
> 밖에서 rename           트랜잭션 true, DB의 이름 중앙역
> 안에서 rename           트랜잭션 false, DB의 이름 도서관
> ```

### `try`로 감싸도 커밋 단계의 예외는 못 잡아요

이름은 40글자까지인데 41글자를 넣고, 메서드 안을 통째로 `try`로 감쌌어요.

![[jpa-24-5_try가_끝난_뒤의_예외.svg]]

**코드: 여기서는 예외가 잡히지 않아요**

```java src=Ch24RollbackTest#flush-late
@Transactional
public String renameTooLong() {
    try {
        // 열은 40글자까지예요
        stations.findById(new StationId("A", "S1")).orElseThrow()
                .rename("가".repeat(41));
        return "메서드 안에서는 예외가 없었어요";
    } catch (RuntimeException e) { return "여기서 잡았어요"; }
}
```

DB 제약에서 나는 예외를 업무 결과로 바꾸고 싶다면 **부르는 쪽에서 잡거나**, 안에서 `flush()`를 직접 불러 예외가 나는 자리를 앞당겨요.

**안에서 잡았다고 그 트랜잭션을 계속 쓰면 안 돼요.** flush가 실패한 영속성 컨텍스트는 DB와 어긋났을 수 있고, PostgreSQL은 오류가 난 트랜잭션에서 다음 SQL도 거절해요. 되돌리고 **새 트랜잭션**에서 다시 하세요.

> [!quote]- 실행 기록 원본: 41글자를 저장한 결과
> ```text out=24-commit-stage
> 부른 쪽에서 받은 예외 DataIntegrityViolationException
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S1 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
>  3  [rollback]
> ```

### `readOnly`는 쓰기를 막는 자물쇠가 아니에요

`@Transactional(readOnly = true)`인 메서드에서 이름을 바꾸고, 새 대여소도 넣어 봤어요. 네 가지 중 예외가 난 것은 하나예요.

| 한 일 | 결과 | 이유 |
|---|---|---|
| 이름 변경 | **조용히 버려요** | Spring이 flush 방식을 `MANUAL`로 바꿔서 커밋 때 flush하지 않아요 |
| 이름 변경 + `flush()` | **조용히 버려요** | 읽어 온 엔티티가 **읽기 전용**이라 변경을 검사하지 않아요 |
| `save()` | **조용히 버려요** | `INSERT`를 보낼 flush가 없었어요 |
| `saveAndFlush()` | 예외 | `INSERT`를 보냈고, DB 연결이 읽기 전용이라 거절했어요 |

**코드: 읽기 전용 메서드에서 이름 바꾸기**

```java src=Ch24RollbackTest#read-only-one
@Transactional(readOnly = true)
public String renameReadOnly(String name) {
    Station station = stations.findById(new StationId("A", "S1")).orElseThrow();
    station.rename(name);
    return station.getNameKo();
}
```

`readOnly`는 "읽기만 할 거예요"라는 **알림**이에요. Spring이 그 알림을 Hibernate와 JDBC 연결에 전하고, 각자 알맞게 줄여요. 스냅숏을 안 만드니 메모리가 줄고, 변경 검사도 없어요. 조회 메서드에 붙였다면 쓰기는 다른 메서드로 나누세요.

> [!quote]- 실행 기록 원본: 읽기 전용 메서드의 네 가지 시도
> ```java src=Ch24RollbackTest#read-only
> @Transactional(readOnly = true)
> public String renameReadOnly(String name) {
>     Station station = stations.findById(new StationId("A", "S1")).orElseThrow();
>     station.rename(name);
>     return station.getNameKo();
> }
> 
> @Transactional(readOnly = true)
> public void renameReadOnlyAndFlush(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     stations.flush();                                   // 직접 flush까지 했어요
> }
> 
> @Transactional(readOnly = true)
> public void addReadOnly() {
>     // 새 엔티티는?
>     stations.save(new Station(new StationId("A", "S9"), "새 대여소"));
> }
> 
> @Transactional(readOnly = true)
> public void addReadOnlyAndFlush() {
>     stations.saveAndFlush(new Station(new StationId("A", "S9"), "새 대여소"));
> }
> ```
>
> **MySQL은 드라이버가 막아요**
>
> ```text out=24-read-only
> 메서드가 본 이름 중앙역, DB의 이름 가람역
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 이름을 바꾸고 flush    쓰기 SQL 0개, 예외 없음
> 새 대여소를 save        쓰기 SQL 0개, 예외 없음
> 새 대여소를 saveAndFlush 쓰기 SQL 1개, JpaSystemException
>       SQLException: Connection is read-only. Queries leading to data modification are not allowed
> DB의 이름 가람역, 대여소 수 5
> ```
>
> **PostgreSQL은 서버가 막아요**
>
> ```text out=postgres/24-read-only
> 메서드가 본 이름 중앙역, DB의 이름 가람역
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 이름을 바꾸고 flush    쓰기 SQL 0개, 예외 없음
> 새 대여소를 save        쓰기 SQL 0개, 예외 없음
> 새 대여소를 saveAndFlush 쓰기 SQL 1개, JpaSystemException
>       PSQLException: ERROR: cannot execute INSERT in a read-only transaction
> DB의 이름 가람역, 대여소 수 5
> ```

### 서비스에 경계가 없으면 반쪽만 저장돼요

서비스에 `@Transactional`을 안 붙여도 `save`는 저장돼요. 저장소에 기본으로 붙어 있기 때문이에요. `SimpleJpaRepository`는 클래스에 `readOnly = true`, `save` 같은 쓰기 메서드에 `@Transactional`이 붙어 있어요. 편하지만 함정이에요.

![[jpa-24-6_저장소마다_따로.svg]]

**코드: 두 대여소의 이름을 바꾸는 서비스**

```java src=Ch24RollbackTest#two-saves
public void renameTwoWithoutTransaction() {   // 서비스에 @Transactional이 없어요
    Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
    Station second = stations.findById(new StationId("A", "S2")).orElseThrow();
    first.rename("중앙역");
    stations.save(first);   // 저장소의 트랜잭션 하나
    second.rename("가".repeat(41));
    stations.save(second);   // 저장소의 트랜잭션 또 하나. 여기서 실패해요
}
```

**S1만 바뀐 반쪽 상태**가 DB에 남았어요. 대여를 시작하면서 자전거를 확보하는 일이었다면, 자전거는 잠겼는데 대여는 없는 상태가 돼요.

그래서 **트랜잭션의 경계는 "함께 성공하거나 함께 실패해야 하는 일"의 크기로, 서비스 메서드에 둬요.** 저장소의 기본값은 경계를 잊었을 때 한 건은 저장되게 해 주는 안전망일 뿐이에요.

> [!quote]- 실행 기록 원본: 네 트랜잭션의 SQL
> ```text out=24-two-saves
> 받은 예외 DataIntegrityViolationException
> S1 중앙역, S2 도서관
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  [commit]
>  5  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  6  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 중앙역 | S1 | A  → 바뀐 행 1
>  7  [commit]
>  8  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  9  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S2 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
> 10  [rollback]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 검사 예외를 던지면서 되돌아가길 기대해요 | 기본은 커밋이에요 | 업무 예외를 `RuntimeException`의 자식으로 통일하거나, 앱 전체의 규칙을 바꿔요 |
| 안쪽 서비스의 예외를 잡아 "실패해도 계속"을 만들어요 | 이미 rollback-only 표시가 돼서 커밋할 때 실패해요 | [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]]의 다른 전파를 고르거나, 커밋한 뒤에 해요 |
| `catch` 안에서 로그만 찍고 정상 종료해요 | 커밋돼요 | 예외를 다시 던져요. `setRollbackOnly()`로 표시할 수도 있지만 코드가 Spring에 직접 묶여요 |

**앱 전체의 규칙을 바꾸는 설정(Spring 6.2부터)**

```java
@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)   // 모든 예외에서 롤백
```

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 여러 저장이 한 묶음이다 | 서비스 메서드에 `@Transactional` |
| 조회만 한다 | `@Transactional(readOnly = true)` |
| 같은 클래스의 다른 메서드를 새 경계로 부른다 | 빈을 나누거나 `TransactionTemplate` |
| 제약 위반을 업무 결과로 바꾼다 | 트랜잭션 **바깥**에서 잡아요. 꼭 안에서 알아야 하면 `flush` 후 다시 던져요 |
| 커밋됐는지 알고 싶다 | 로그의 `UPDATE`가 아니라 `commit`을 보고, 새 연결로 읽어요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `renameThenUnchecked`에서 예외를 던지기 직전에 `stations.flush()`를 넣어 보세요. 로그에는 `UPDATE`가 찍혀요. DB의 이름은 무엇일까요? [[JPA_연습문제#^ex-24|연습문제 24]] · [[JPA_연습문제_해설#^sol-24|해설 24]]

**면접 질문**: "`@Transactional`은 어떻게 동작하나요?"
- 꼬리 질문: 같은 클래스의 메서드를 부르면 왜 적용되지 않나요?
- 꼬리 질문: 예외를 잡았는데 `UnexpectedRollbackException`이 났어요. 왜 그런가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-24|면접 질문 24]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 트랜잭션은 프록시를 지나는 호출에서만 열리고, 프록시는 밖으로 나온 예외만 봐요.
2. 기본은 `RuntimeException`과 `Error`만 롤백이고, 검사 예외는 커밋이에요.
3. DB 오류는 메서드가 끝난 뒤 커밋 단계에서 날 수 있어서, 부르는 쪽이 받아야 해요.

**다음 장으로 넘어갈 기준**: 다섯 경우의 표를 덮고 다시 채울 수 있고, `UPDATE` 로그만으로 저장됐다고 말하지 않게 됐으면 돼요.

### 출처

- 프록시와 자기 호출, `@Transactional` 설정: [Spring Framework 7.0 Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- 기본 롤백 규칙: [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/rolling-back.html)
- `UnexpectedRollbackException`이 나는 이유: [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html)
- 저장소 메서드의 기본 트랜잭션: [Spring Data JPA 4.1 Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html), `SimpleJpaRepository` 4.1.3 소스
- `rollbackOn`은 6.2부터: spring-tx 7.0.11의 `RollbackOn` 소스(`@since 6.2`)
- 직접 실행: `Ch24RollbackTest` 5개 테스트를 두 DB에서 실행했어요

---

## 25장. 메서드가 둘이면 트랜잭션도 두 개일까? ^jpa-25

### 먼저 답부터

**메서드마다 생기는 것은 "논리 트랜잭션"이고, 실제로 DB에 열리는 "물리 트랜잭션"은 전파(propagation) 설정이 정해요.**

![[jpa-25-1_연결_하나와_둘.svg]]

- 기본값 `REQUIRED`는 이미 열린 트랜잭션에 **올라타요**. 함께 살고 함께 죽어요.
- `REQUIRES_NEW`는 바깥을 멈춰 두고 **DB 연결을 하나 더** 써요.
- 트랜잭션은 **스레드와 연결 하나**에 묶여요. 외부 API와 다른 스레드의 일은 되돌려 주지 못해요.

### 어떤 일이 있었나요

> 대여가 실패해도 "실패했다"는 기록은 남기고 싶어요. 그래서 기록 메서드에 `@Transactional`을 따로 붙였어요. 그런데 대여가 롤백되자 **기록도 함께 사라졌어요.** 메서드가 둘인데 왜 트랜잭션은 하나일까요?

이 장을 마치면 전파를 고르고, 그 선택에 필요한 연결 수를 계산하고, 트랜잭션 안에 두면 안 되는 일을 골라낼 수 있어요.

먼저 알면 좋은 것: 프록시와 롤백 규칙([[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]])

### 눈으로 따라가기: 안쪽의 `UPDATE`는 나갔는데 사라졌어요

같은 버스에 타는 것(`REQUIRED`)과 택시를 따로 부르는 것(`REQUIRES_NEW`)의 차이예요. 다른 점은, 택시를 탄 동안 **버스도 멈춰서 기다린다는** 거예요. 바깥 트랜잭션은 연결과 잠금을 쥔 채 안쪽이 끝나기를 기다려요.

#### 실행 직전: S2의 이름은 무엇으로 남을까요?

바깥은 S1(가람역)을, 안쪽은 S2(도서관)를 바꿔요. 바깥은 항상 예외로 끝나요.

**코드: 안쪽의 전파만 바꿔서 두 번 실행해요**

```java src=Ch25PropagationTest#nested-calls
tx.executeWithoutResult(outer -> {
    rename("S1", "바깥이 바꾼 이름");
    // 안쪽 메서드라고 생각하세요
    with(inner).executeWithoutResult(status -> {
        rename("S2", "안쪽이 바꾼 이름");
        em.flush();
    });
    throw new IllegalStateException("바깥에서 실패");
});
```

#### 실행 직후: 연결을 세어 보세요

| | `REQUIRED` | `REQUIRES_NEW` |
|---|---|---|
| 연결 획득 | 1번 | **2번** |
| S1의 이름 | 가람역(되돌아감) | 가람역(되돌아감) |
| S2의 이름 | 도서관(되돌아감) | **안쪽이 바꾼 이름** |
| 영속성 컨텍스트 | 바깥과 같은 것 | **새것.** 바깥이 바꾼 엔티티를 몰라요 |

`REQUIRED`에서도 안쪽의 `UPDATE`는 분명히 나갔어요. **나간 것과 확정된 것은 달라요.** 안쪽이 부른 `flush`는 바깥이 바꾼 S1까지 내보냈어요. 영속성 컨텍스트를 함께 쓰니까요.

**정확히 말하면** 올라탄 쪽의 설정은 무시돼요. 안쪽에 `readOnly = true`나 다른 격리 수준을 적어도 바깥의 설정이 그대로예요.

> [!quote]- 실행 기록 원본: 두 전파의 연결과 SQL
> ```text out=25-required-new
> REQUIRED
> S1 가람역 / S2 도서관
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 바깥이 바꾼 이름 | S1 | A  → 바뀐 행 1
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 안쪽이 바꾼 이름 | S2 | A  → 바뀐 행 1
>  6  [rollback]
>  7  [connection 반납]
> 
> REQUIRES_NEW
> S1 가람역 / S2 안쪽이 바꾼 이름
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [connection 획득]
>  4  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 안쪽이 바꾼 이름 | S2 | A  → 바뀐 행 1
>  6  [commit]
>  7  [connection 반납]
>  8  [rollback]
>  9  [connection 반납]
> ```

### 연결이 모자라면 자기 자신을 기다려요

연결 풀(pool)은 미리 열어 둔 DB 연결을 모아 두고 빌려 주는 곳이에요. 풀의 크기를 1로 두고 `REQUIRES_NEW`를 실행하자 1초를 기다리다 실패했어요. 2로 두면 성공했어요.

![[jpa-25-3_자기를_기다려요.svg]]

풀이 10이어도 똑같이 생겨요. 요청 10개가 동시에 바깥 트랜잭션을 열어 10개를 모두 가져가면, **10개 모두 두 번째 연결을 기다리며 멈춰요.**

**HikariCP 문서가 알려 주는 최소 크기**

```text
풀 크기 ≥ 동시 요청 수 × (요청 하나가 동시에 쥐는 연결 수 - 1) + 1
         10 × (2 - 1) + 1 = 11
```

이 식은 "멈추지 않는 최소"이지 "빠른 크기"가 아니에요. 연결을 늘리기 전에, 정말 두 개가 필요한지부터 물어보세요.

> [!quote]- 실행 기록 원본: 풀 크기 1과 2
> ```text out=25-pool
> 풀 크기 1: CannotCreateTransactionException (연결을 1초 기다리다 포기)
> 풀 크기 2: 성공
> ```

### JPA에서는 `NESTED`를 쓰지 않아요

`NESTED`는 연결 하나에 **저장점(savepoint, 되돌아올 중간 지점)을** 찍고, 안쪽이 실패하면 거기까지만 되돌려요. JPA 없이 `JdbcTransactionManager`로 실행한 모습이에요.

![[jpa-25-2_저장점까지만.svg]]

`JpaTransactionManager`는 `NESTED`를 **기본으로 거절해요.** 저장점은 DB 연결만 되돌리고 **영속성 컨텍스트는 되돌리지 못하기** 때문이에요. DB의 행은 옛 값인데 관리 중인 객체는 새 값으로 남아요.

`nestedTransactionAllowed`를 `true`로 바꾸면 켤 수 있지만, Spring 문서도 JPA 코드가 중첩 트랜잭션에 제대로 참여할 거라고 기대하지 말라고 적어 두었어요. 저장점을 지원하는 드라이버에서 JDBC만 쓰는 코드라면 쓸 수 있어요.

> [!quote]- 실행 기록 원본: `NESTED`를 거절한 JPA와 저장점을 찍은 JDBC
> ```java src=Ch25PropagationTest#savepoint
> with(jdbcManager, TransactionDefinition.PROPAGATION_REQUIRED, -1)
>         .executeWithoutResult(outer -> {
>     plain.update("update station set name_ko = '바깥' where tenant_id = 'A' "
>             + "and station_id = 'S1'");
>     try {
>         with(jdbcManager, TransactionDefinition.PROPAGATION_NESTED, -1)
>                 .executeWithoutResult(status -> {
>             plain.update("update station set name_ko = '안쪽' "
>                     + "where tenant_id = 'A' and station_id = 'S2'");
>             throw new IllegalStateException("안쪽만 실패");
>         });
>     } catch (IllegalStateException e) { /* 안쪽만 되돌리고 계속해요 */ }
> });
> ```
>
> **결과**
>
> ```text out=25-nested
> JpaTransactionManager: NestedTransactionNotSupportedException
>   Transaction manager does not allow nested transactions by default - specify 'nestedTransactionAllowed' property with value 'true'
> 
> JdbcTransactionManager의 NESTED
>  1  update station set name_ko = '바깥' where tenant_id = 'A' and station_id = 'S1'
>       → 바뀐 행 1
>  2  [savepoint]
>  3  update station set name_ko = '안쪽' where tenant_id = 'A' and station_id = 'S2'
>       → 바뀐 행 1
>  4  [rollback to savepoint]
>  5  [release savepoint]
>  6  [commit]
> S1 바깥 / S2 도서관
> ```

### 외부 API는 트랜잭션 밖에서 기다려요

![[jpa-25-4_연결을_쥐고_기다리면.svg]]

**코드: 결제사 API를 안에서 부를 때와 밖에서 부를 때**

```java src=Ch25PropagationTest#external
if (inside) {
    brief.executeWithoutResult(s -> {
        plain.queryForObject("select 1", Integer.class);
        payGateway();
    });   // 연결을 쥔 채 기다려요
} else {
    brief.executeWithoutResult(s ->
            plain.queryForObject("select 1", Integer.class));
    payGateway();   // 연결을 돌려준 뒤 기다려요
}
```

이 컴퓨터에서 잰 값이고, 중요한 것은 **네 배라는 구조**예요. 결제사가 30초 동안 답하지 않으면 연결도 30초씩 잡혀 있고, 결제와 상관없는 조회까지 연결을 못 얻어요.

그런데 API는 성공했는데 그 뒤의 저장이 실패하면요? 트랜잭션은 **DB 안의 일만** 되돌릴 수 있어요. 이미 나간 결제 요청은 안에 두어도 롤백되지 않아요. 그래서 순서를 나눠요.

![[jpa-25-5_짧게_둘로_나눠요.svg]]

API를 부를 때는 **같은 요청임을 알리는 키**를 함께 보내요. 결과 저장까지 오지 못한 건은 나중에 상태를 물어 맞춰요. 이 키는 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34|34장]]에서 자세히 다뤄요.

> [!quote]- 실행 기록 원본: 여덟 요청에 걸린 시간
> ```text out=25-external
> 외부 API(300ms)를 트랜잭션 안에서: 요청 8개, 연결 2개, 전체 약 1.2초
> 외부 API(300ms)를 트랜잭션 밖에서: 요청 8개, 연결 2개, 전체 약 0.3초
> ```

### 되돌릴 수 없는 일은 커밋이 끝난 뒤에 해요

예약 문자를 보내고 나서 롤백되면 곤란해요.

**코드: 커밋된 뒤에만 문자 보내기**

```java src=Ch25PropagationTest#after-commit
rename("S1", "중앙역");
var afterCommit = new TransactionSynchronization() {
    @Override public void afterCommit() {
        sendText.run();   // 문자를 보내요
    }
};
TransactionSynchronizationManager.registerSynchronization(afterCommit);
```

커밋한 쪽은 문자를 보냈고, 롤백한 쪽은 보내지 않았어요. 보통은 이벤트를 던지고 `@TransactionalEventListener`로 받아요. 기본이 커밋 뒤예요.

커밋 뒤에 실행한 일이 실패하면 **이미 끝난 커밋은 되돌릴 수 없어요.** 꼭 보내야 하는 메시지라면 같은 트랜잭션에서 "보낼 목록" 표에 적어 두고 따로 보내는 방법(아웃박스, outbox)을 써요.

> [!quote]- 실행 기록 원본: 커밋했을 때와 롤백했을 때
> ```text out=25-after-commit
> 문자 발송 (이 순간 DB의 이름 중앙역)
> 롤백: 문자를 보내지 않았어요
> ```

### 격리 수준은 남의 커밋이 언제 보일지 정해요

**격리 수준(isolation level)의** 기본값은 MySQL이 `REPEATABLE READ`, PostgreSQL이 `READ COMMITTED`예요. 같은 이름을 두 번 조회하는 사이에 다른 연결이 이름을 바꾸고 커밋했어요.

![[jpa-25-6_남의_커밋이_보이는_때.svg]]

`READ COMMITTED`는 SQL을 보낼 때마다 그 순간 커밋된 값을, `REPEATABLE READ`는 처음 읽은 순간의 사진을 봐요. **`find`로 받은 객체**가 옛 값인 것은 격리 수준이 아니라 1차 캐시 때문이에요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]).

**정확히 말하면** 같은 이름의 격리 수준이라도 DB마다 다르게 동작해요. 두 사람이 같은 행을 바꿀 때의 차이는 [[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]에서 재요. 격리 수준은 **새 트랜잭션을 열 때만** 정할 수 있어요.

> [!quote]- 실행 기록 원본: 두 격리 수준에서 두 번 조회
> ```java src=Ch25PropagationTest#isolation
> String name = "select s.nameKo from Station s where s.id.tenantId = 'A' "
>         + "and s.id.stationId = 'S1'";
> Station station = em.find(Station.class, new StationId("A", "S1"));
> String first = em.createQuery(name, String.class).getSingleResult();
> // 다른 연결이 커밋했어요
> elsewhere(() ->
>         jdbc.update("update station set name_ko = '중앙역' "
>                 + "where tenant_id = 'A' and station_id = 'S1'"));
> // SQL이 다시 나가요
> String second = em.createQuery(name, String.class).getSingleResult();
> // SQL이 안 나가요
> String cached = em.find(Station.class, new StationId("A", "S1"))
>         .getNameKo();
> ```
>
> **결과**
>
> ```text out=25-isolation
> READ COMMITTED  첫 조회 가람역, 두 번째 조회 중앙역, find로 받은 객체 가람역
> REPEATABLE READ 첫 조회 가람역, 두 번째 조회 가람역, find로 받은 객체 가람역
> ```

### 스레드를 바꾸면 트랜잭션이 따라오지 않아요

Spring은 트랜잭션과 `EntityManager`를 **현재 스레드**에 묶어 둬요. `@Async` 메서드나 `CompletableFuture`는 다른 스레드에서 실행되니, 새 스레드에서 `persist`를 부르자 `TransactionRequiredException`이 났어요.

| 지킬 것 | 이유 |
|---|---|
| 다른 스레드에 **엔티티를 넘기지 않아요** | 한 `EntityManager`와 그 엔티티는 여러 스레드가 함께 쓰도록 만들어지지 않았어요. 번호를 넘기고 새 트랜잭션으로 다시 읽어요 |
| 커밋 **전에** 다른 스레드를 부르지 않아요 | 새 스레드가 먼저 조회하면 아직 커밋되지 않은 행이라 못 찾아요 |

> [!quote]- 실행 기록 원본: 새 스레드의 트랜잭션
> ```java src=Ch25PropagationTest#thread
> pebble.rental.Rental rental = em.find(pebble.rental.Rental.class,
>         new pebble.rental.RentalId("A", "R02"));
> boolean here = TransactionSynchronizationManager.isActualTransactionActive();
> boolean there = CompletableFuture.supplyAsync(TransactionSynchronizationManager::isActualTransactionActive).join();
> ```
>
> **결과**
>
> ```text out=25-thread
> 부른 스레드의 트랜잭션 true, 새 스레드의 트랜잭션 false
> 새 스레드에서 persist  TransactionRequiredException: No EntityManager with actual transaction available for current thread - cannot reliably process 'persist' call
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 바깥이 잠근 행을 `REQUIRES_NEW` 안쪽이 또 고쳐요 | 바깥은 안쪽을, 안쪽은 바깥의 잠금을 기다려요. DB가 보기에 바깥은 놀고 있는 트랜잭션이라 **교착으로 보지 못하고**, 잠금 대기 시간이 다 돼야 끝나요 | 안쪽은 다른 표에만 쓰거나, 바깥이 끝난 뒤 실행해요 |
| 모든 메서드에 `REQUIRES_NEW`를 붙여요 | 연결이 두 배로 들고, 바깥이 실패해도 안쪽은 남아서 반쪽 상태가 돼요 | 정말 따로 남아야 하는 기록에만 써요 |
| 반복문 안에서 외부 API를 부르는 메서드에 `@Transactional`을 붙여요 | 트랜잭션이 전체 반복만큼 길어져요 | 저장할 때만 짧게 열어요 |

### 더 나은 선택

| 하고 싶은 일 | 선택 | 연결 |
|---|---|---|
| 함께 성공하거나 실패해요 | `REQUIRED`(기본값) | 1개 |
| 바깥이 실패해도 꼭 남아야 하는 기록 | `REQUIRES_NEW`, 또는 바깥이 끝난 뒤 새 트랜잭션 | 2개, 또는 1개씩 차례로 |
| 일부만 되돌리고 계속해요 | JDBC만 쓸 때 저장점. JPA에서는 작업을 나눠요 | 1개 |
| 반드시 트랜잭션 안에서만 불려야 해요 | `MANDATORY`. 없으면 예외예요 | 바깥 것 |
| 외부 API를 불러요 | 트랜잭션 밖 | 0개 |
| 커밋된 뒤에 알려요 | `@TransactionalEventListener`, 꼭 전해야 하면 아웃박스 | |

돌멩이 서비스의 자전거 확보 코드(`BikeHolder`)에는 `MANDATORY`를 붙였어요. 혼자 불리면 자전거만 잠기고 승인 기록이 없는 반쪽이 되기 때문이에요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 바깥이 S1의 이름을 바꾸고 `flush`한 뒤, `REQUIRES_NEW` 안쪽에서도 S1의 이름을 바꿔 보세요. 무슨 일이 얼마나 걸려 일어날까요? [[JPA_연습문제#^ex-25|연습문제 25]] · [[JPA_연습문제_해설#^sol-25|해설 25]]

**면접 질문**: "`REQUIRED`와 `REQUIRES_NEW`는 무엇이 다른가요?"
- 꼬리 질문: `REQUIRES_NEW`를 쓰다가 서비스 전체가 멈췄어요. 어떤 일이 일어났을까요?
- 꼬리 질문: 결제 API 호출은 트랜잭션 안과 밖 중 어디에 두시겠어요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-25|면접 질문 25]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 기본 전파는 이미 열린 트랜잭션에 올라타서, 함께 커밋되고 함께 롤백돼요.
2. `REQUIRES_NEW`는 바깥을 멈춰 두고 연결을 하나 더 써요. 풀이 모자라면 자기 자신을 기다려요.
3. 트랜잭션은 스레드와 DB 연결 하나에 묶여 있어서, 외부 API와 다른 스레드의 일은 되돌려 주지 못해요.

**다음 장으로 넘어갈 기준**: 우리 서비스에서 트랜잭션이 가장 긴 메서드를 찾아, 밖으로 뺄 수 있는 줄에 표시할 수 있으면 돼요.

### 출처

- 논리와 물리 트랜잭션, 올라탄 쪽의 설정 무시, `REQUIRES_NEW`의 연결: [Spring Framework 7.0 Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html)
- `NESTED`를 기본으로 막는 이유: spring-orm 7.0.11 `JpaTransactionManager` 클래스 설명
- 멈추지 않는 풀 크기: [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)
- 커밋에 묶인 이벤트: [Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html)
- 격리 수준: [MySQL 8.4 InnoDB 격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html), [PostgreSQL 17 트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html)
- 직접 실행: `Ch25PropagationTest` 7개 테스트를 두 DB에서 실행했어요. 외부 API를 기다린 시간은 이 실습 환경의 값이에요

---

## 26장. 다른 사용자가 먼저 변경했다면 누가 성공할까? ^jpa-26

### 먼저 답부터

**아무 장치가 없으면 둘 다 성공하고, 늦게 저장한 쪽이 앞의 변경을 덮어써요. 버전을 두면 한 명만 이겨요.**

![[jpa-26-1_버전이라는_도장.svg]]

- 막는 방법은 셋이에요. **낙관적 잠금, 조건부 `UPDATE`, 비관적 잠금.** 모두 한 명만 이겨요.
- 다른 것은 진 사람이 **언제 알게 되는지, 기다리는지, 다시 하는지**예요.
- 진 쪽은 트랜잭션을 끝내고 **새 트랜잭션에서 처음부터** 다시 판단해요.

### 어떤 일이 있었나요

> 남은 자전거는 B17 한 대예요. 두 사람이 거의 동시에 "대여하기"를 눌렀어요. 두 요청 모두 "사용 가능"을 읽었고, 두 요청 모두 "확보"로 바꿔 저장했어요. **두 사람 모두 성공 화면을 봤어요.** 자전거는 한 대인데요.

이 장을 마치면 상황에 맞는 방법 하나를 고르고, 진 쪽의 처리까지 쓸 수 있어요.

먼저 알면 좋은 것: 격리 수준과 트랜잭션의 경계([[JPA-7부_쓰기_경계와_동시성#^jpa-25|25장]])

### 눈으로 따라가기: 같은 `UPDATE`인데 0행이에요

| 방법 | 어떻게 막나 |
|---|---|
| **낙관적 잠금** (`@Version`) | 잠그지 않고 읽고, 저장할 때 "내가 읽은 뒤로 안 바뀌었나?"를 확인해요 |
| **조건부 `UPDATE`** | `where 상태 = 사용 가능`처럼 조건을 달고, 바뀐 행 수를 봐요 |
| **비관적 잠금** (`SELECT … FOR UPDATE`) | 읽을 때부터 행을 잠가 다른 사람을 기다리게 해요 |

버전은 공유 문서에 찍힌 "7번째 저장본"이라는 도장과 비슷해요. 이미 8번째가 나왔으면 거절당해요. 다른 점은, DB가 두 내용을 **합쳐 주지 않는다는** 거예요.

**돌멩이 서비스의 `Bike`에 있는 버전 필드**

```java
@Version
@Column(name = "version_no", nullable = false)
private int versionNo;        // 우리 코드는 읽기만 해요. 값은 Hibernate가 올려요
```

#### 실행 직전: 어느 줄에서 예외가 날까요?

`bike.hold()`는 상태가 `AVAILABLE`인지 확인하고 `HELD`로 바꿔요. 실패한 뒤 내 객체와 DB의 상태와 버전도 적어 보세요.

**코드: 읽은 뒤에 끼어든 사람**

```java src=Ch26VersionTest#conflict
tx.executeWithoutResult(status -> {
    Bike bike = bikes.findById(B17).orElseThrow();   // 버전 7을 읽었어요
    // 그사이 다른 사람이 확보하고 커밋했어요
    someoneElse(() -> bikes.findById(B17).orElseThrow().hold());
    bike.hold();   // 내 객체는 아직 AVAILABLE이라 통과해요
    mine[0] = bike;
});   // 커밋하려고 flush하는 순간 알게 돼요
```

#### 실행 직후: `hold()`는 통과하고 커밋할 때 알게 돼요

![[jpa-26-2_내_객체와_DB.svg]]

두 `UPDATE`의 문장과 값은 똑같았어요. Hibernate는 1행을 기대했는데 0행이라 예외를 던지고, Spring이 `ObjectOptimisticLockingFailureException`으로 바꿔 줬어요.

실패한 객체를 계속 쓰면 안 돼요. **버리고 새로 읽으세요.**

**정확히 말하면** 표준은 충돌을 확인하는 때를 flush나 커밋으로 정하고, 충돌하면 예외를 던지고 트랜잭션을 롤백 전용으로 만들라고 정했어요.

> [!quote]- 실행 기록 원본: 1행과 0행의 `UPDATE`
> ```text out=26-conflict
> 받은 예외 ObjectOptimisticLockingFailureException
> 실패한 내 객체 HELD·7
> DB의 실제 값   HELD·8
> 
>  1  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  [commit]
>  5  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 0
>  6  [rollback]
> ```

### 버전이 없으면 앞사람의 수정이 조용히 사라져요

`Station`에는 버전이 없어요.

![[jpa-26-3_조용히_사라진_수정.svg]]

아무도 예외를 받지 않았어요. 이것을 **사라진 갱신(lost update)이라고** 해요. 오류가 없어서 로그로도 찾기 어려워요.

격리 수준을 `REPEATABLE READ`로 올리면 막아 줄까요? **DB마다 달라요.**

| DB | 늦게 저장한 쪽 | 최종 이름 |
|---|---|---|
| MySQL | 예외 없음 | 가람역(공사 중). **그대로 덮어썼어요** |
| PostgreSQL | `CannotAcquireLockException` | 가람역 3번 출구. **거절했어요** |

격리 수준의 이름만 믿고 설계하면 DB를 바꾸는 날 달라져요. 함께 고치는 데이터라면 `@Version`처럼 **코드에 드러나는 장치**를 쓰세요.

> [!quote]- 실행 기록 원본: 버전 없는 수정과 `REPEATABLE READ`
> ```java src=Ch26VersionTest#lost-update
> tx.executeWithoutResult(status -> {
>     Station mine = em.find(Station.class, s1);   // "가람역"을 읽었어요
>     someoneElse(() -> {
>         Station theirs = em.find(Station.class, s1);
>         theirs.rename(theirs.getNameKo() + " 3번 출구");
>     });
>     mine.rename(mine.getNameKo() + "(공사 중)");   // 옛 이름에 덧붙였어요
> });
> ```
>
> **결과**
>
> ```text out=26-lost-update
> 최종 이름 가람역(공사 중)
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 3번 출구 | S1 | A  → 바뀐 행 1
>  4  [commit]
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역(공사 중) | S1 | A  → 바뀐 행 1
>  6  [commit]
> ```
>
> **`REPEATABLE READ`, MySQL**
>
> ```text out=26-isolation
> 예외 없음
> 최종 이름 가람역(공사 중)
> ```
>
> **`REPEATABLE READ`, PostgreSQL**
>
> ```text out=postgres/26-isolation
> CannotAcquireLockException
>   PSQLException: ERROR: could not serialize access due to concurrent update
> 최종 이름 가람역 3번 출구
> ```

### 화면이 열려 있는 동안은 버전을 직접 비교해요

`@Version`은 **한 트랜잭션 안에서** 읽고 쓰는 사이를 지켜요. 관리자가 수정 화면을 10분 동안 열어 두면, 저장 요청은 최신 버전을 새로 읽으니 충돌이 없어요.

![[jpa-26-4_화면이_열려_있는_동안.svg]]

**코드: 화면이 처음 본 버전을 돌려받아 비교하기**

```java src=Ch26VersionTest#form
// 화면이 처음 받았던 버전을 되돌려 보내요
record HoldForm(String bikeId, int version) {}

private void submit(HoldForm form) {
    Bike bike = bikes.findById(new BikeId("A", form.bikeId())).orElseThrow();
    if (bike.getVersionNo() != form.version())
        throw new OptimisticLockingFailureException("화면을 연 뒤에 바뀌었어요. 화면 "
                + form.version() + ", 지금 " + bike.getVersionNo());
    // 바꾼 필드가 없어도 버전을 올려요
    em.lock(bike, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
}
```

`OPTIMISTIC_FORCE_INCREMENT`는 바꾼 필드가 없어도 버전을 올려요. 자식만 바꿨는데 부모의 버전도 올리고 싶을 때 써요. 여기서는 "이 화면으로 한 번 제출했다"는 표시로 썼어요.

> [!note]- 더 깊이: 화면의 버전을 엔티티에 넣으면 안 되나요?
> ```java src=Ch27DeleteTest#by-hand
> v.run(em -> {
>     Draft draft = em.find(Draft.class, 1L);
>     draft.version = 0;   // 화면이 들고 있던 옛 버전을 넣었어요
>     draft.text = "옛 화면에서 고침";
> });
> ```
>
> **결과**
>
> ```text out=26-version-by-hand
>  1  select d1_0.id,d1_0.text,d1_0.version from Draft d1_0 where d1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Draft set text=?,version=? where id=? and version=?
>       바인딩 옛 화면에서 고침 | 2 | 1 | 1  → 바뀐 행 1
>  3  [commit]
> 커밋됨: 옛 화면에서 고침
> 같은 값을 merge로: OptimisticLockException
> ```
>
> DB의 버전은 1이고 화면의 버전은 0인데 **통과했어요.** Hibernate는 조건을 만들 때 필드의 값이 아니라 **읽을 때 기억해 둔 버전**을 써요(바인딩의 마지막 값이 1이에요).
>
> 반면 준영속 객체를 `merge`하면 그 객체의 버전을 비교해 줘서 예외가 났어요. 하지만 화면에서 온 값으로 엔티티를 통째로 만들어 `merge`하면 화면에 없는 필드가 지워지는 문제가 있으니([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07|07장]]) 직접 비교하는 쪽을 권해요.

> [!quote]- 실행 기록 원본: 같은 화면을 두 번 제출
> ```text out=26-form
> 첫 제출 뒤 AVAILABLE·8
>  1  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  2  update bike set version_no=? where bike_id=? and tenant_id=? and version_no=?
>       바인딩 8 | B17 | A | 7  → 바뀐 행 1
>  3  [commit]
> 같은 화면으로 한 번 더: 화면을 연 뒤에 바뀌었어요. 화면 7, 지금 8
> ```

### 비관적 잠금은 줄을 세워 최신 값을 읽게 해요

![[jpa-26-5_줄을_서서_최신_값.svg]]

**코드: 잠그면서 읽는 저장소 메서드**

```java src=BikeRepository#lock
@Lock(LockModeType.PESSIMISTIC_WRITE)           // 읽으면서 행을 잠가요
@QueryHints(@QueryHint(                         // 3초까지만 기다려요
        name = "jakarta.persistence.lock.timeout", value = "3000"))
@Query("select b from Bike b where b.id = :id")
Optional<Bike> findLocked(@Param("id") BikeId id);
```

옛 값으로 판단할 일이 없으니 진 쪽이 바로 "이미 확보됐어요"라고 말할 수 있어요. PostgreSQL에서는 `for no key update`가 나가요. 이 행을 외래키로 가리키는 `INSERT`는 막지 않는 조금 약한 잠금이에요.

얼마나 기다릴지는 `jakarta.persistence.lock.timeout`으로 정해요. 다른 트랜잭션이 행을 잠가 둔 상태에서 실행했어요.

| 넣은 값 | MySQL | PostgreSQL |
|---|---|---|
| `-2` (잠긴 행 건너뛰기) | 약 0초, 0건 | 약 0초, 0건 |
| `0` (기다리지 않음) | 약 0초, 예외 | 약 0초, 예외 |
| `1000` (1초) | **약 10초**, 예외 | 약 1초, 예외 |

> [!warning] MySQL에서 1초라고 적었는데 10초를 기다렸어요
> PostgreSQL에서는 Hibernate가 `set local lock_timeout`을 먼저 보내 정말 1초만 기다렸어요. MySQL에서는 같은 힌트가 **아무 SQL도 만들지 않았고**, 접속할 때 정한 `innodb_lock_wait_timeout`(이 실습은 10초, MySQL 기본값은 50초)만큼 기다렸어요. Hibernate 안내서도 지원하지 않는 DB에서는 이 힌트를 무시한다고 적었어요.
>
> 그래서 MySQL에서는 접속 문자열로 정해요: `sessionVariables=innodb_lock_wait_timeout=5`. 이 실습의 `application.yaml`도 그렇게 했어요.

> [!quote]- 실행 기록 원본: 기다린 뒤 읽은 값과 대기 제한
> ```text out=26-pessimistic
> 기다린 뒤 읽은 값 HELD·8, 기다렸나 true
> 
> select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0
> ```
>
> **대기 제한을 넣은 코드**
>
> ```java src=Ch26VersionTest#timeout
> int found = tx.execute(s ->
>         em.createQuery("select b from Bike b where b.id = :id",
>                 Bike.class)
>         .setParameter("id", B17)
>         .setLockMode(LockModeType.PESSIMISTIC_WRITE)
>         .setHint("jakarta.persistence.lock.timeout",
>                 option.getValue()).getResultList().size());
> ```
>
> **MySQL**
>
> ```text out=26-lock-timeout
> [-2 (잠긴 행 건너뛰기)] 약 0초: 결과 0건
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0 skip locked
> [0 (기다리지 않음)] 약 0초: LockTimeoutException / SQLException: Statement aborted because lock(s) could not be acquired immediately and NOWAIT is set.
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0 nowait
> [1000 (1초)] 약 10초: LockTimeoutException / MySQLTransactionRollbackException: Lock wait timeout exceeded; try restarting transaction
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/26-lock-timeout
> [-2 (잠긴 행 건너뛰기)] 약 0초: 결과 0건
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0 skip locked
> [0 (기다리지 않음)] 약 0초: PessimisticLockException / PSQLException: ERROR: could not obtain lock on row in relation "bike"
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0 nowait
> [1000 (1초)] 약 1초: PessimisticLockException / PSQLException: ERROR: canceling statement due to lock timeout
>     select current_setting('lock_timeout', true)
>     set local lock_timeout = 1000
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0
> ```

### 조건부 `UPDATE`는 돌아온 숫자를 봐야 해요

![[jpa-26-6_조건을_단_한_문장.svg]]

**코드: "사용 가능하면 확보로"를 문장 하나에 맡기기**

```java src=BikeRepository#hold-if
@Modifying
@Query("""
        update Bike b
        set b.bikeState = HELD, b.versionNo = b.versionNo + 1
        where b.id = :id and b.bikeState = AVAILABLE
          and b.versionNo = :expectedVersion""")
int holdIf(@Param("id") BikeId id,
           @Param("expectedVersion") int expectedVersion);
```

DB는 `UPDATE`할 때 행을 잠그니까, 두 문장이 동시에 와도 차례로 실행돼요. 0행만으로는 이유를 알 수 없어요. 자전거가 없는지, 이미 확보됐는지, 버전이 다른지는 **다시 읽어 봐야** 해요.

이 방법은 엔티티를 거치지 않는 벌크 연산이라 다음 장의 주의점이 모두 적용돼요. 버전도 우리가 직접 올렸어요(`versionNo + 1`).

> [!quote]- 실행 기록 원본: 같은 조건으로 두 번
> ```java src=Ch26VersionTest#conditional
> // AVAILABLE이고 버전이 7이면 HELD로
> int first = tx.execute(s -> bikes.holdIf(B17, 7));
> int second = tx.execute(s -> bikes.holdIf(B17, 7));
> ```
>
> **결과**
>
> ```text out=26-conditional
> 첫 번째 1행, 두 번째 0행, DB HELD·8
>  1  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 1
>  2  [commit]
>  3  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 0
>  4  [commit]
> ```

### 잠그는 순서가 다르면 서로를 기다려요

**교착(deadlock)은** 두 트랜잭션이 상대가 쥔 잠금을 서로 기다려 영원히 끝나지 않는 상태예요.

![[jpa-26-7_서로를_기다려요.svg]]

DB가 원을 찾아내고 **한쪽을 골라 롤백**시켜요. 나머지는 성공해요. 동시성이 있는 곳에서 생길 수 있는 일이라 두 가지로 대비해요. 여러 행은 **항상 같은 순서**(예: 번호순)로 잠그고, 그래도 나면 **새 트랜잭션으로 다시** 해요.

자전거를 한 대씩만 바꿔도 교착이 나는 순서가 있어요. `approval`은 `bike`를 외래키로 가리켜요.

![[jpa-26-8_자식을_먼저_넣으면.svg]]

MySQL은 자식 행을 넣을 때 부모가 정말 있는지 확인하면서 **부모 행에 공유 잠금**을 걸어요. PostgreSQL의 외래키 잠금은 키가 아닌 열의 `UPDATE`를 막지 않아서, 승인을 먼저 넣어도 둘 다 성공했어요.

그래서 돌멩이 서비스의 승인 코드는 **자전거를 먼저 바꾸고 승인을 나중에** 넣어요.

> [!quote]- 실행 기록 원본: 반대 순서의 교착과 외래키의 교착
> ```java src=Ch26VersionTest#deadlock
> Runnable up = () -> tx.executeWithoutResult(s -> {
>     bikes.findLocked(B17);
>     meet(both);
>     bikes.findLocked(B18);
> });
> Runnable down = () -> tx.executeWithoutResult(s -> {
>     bikes.findLocked(B18);
>     meet(both);
>     bikes.findLocked(B17);
> });   // 반대 순서예요
> ```
>
> **결과**
>
> ```text out=26-deadlock
> 한쪽은 성공
> 한쪽은 CannotAcquireLockException
>   MySQLTransactionRollbackException: Deadlock found when trying to get lock; try restarting transaction
> ```
>
> **승인 행을 먼저 넣은 코드**
>
> ```java src=Ch26VersionTest#fk-deadlock
> // 자식 행을 넣고
> jdbc.update("insert into approval "
>         + "values ('A', ?, 'U1', 'APPROVE', ?, 'B17', ?)", id, "key-" + id,
>                 version);
> meet(both);   // 상대도 자식 행을 넣었어요
> // 부모 행을 바꿔요
> jdbc.update("update bike set bike_state = 'HELD' where tenant_id = 'A' "
>         + "and bike_id = 'B17'");
> ```
>
> **MySQL**
>
> ```text out=26-fk-deadlock
> 한쪽은 성공
> 한쪽은 CannotAcquireLockException
>   MySQLTransactionRollbackException: Deadlock found when trying to get lock; try restarting transaction
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/26-fk-deadlock
> 한쪽은 성공
> 한쪽은 성공
> ```

### 진 쪽은 새 트랜잭션에서 다시 해요

![[jpa-26-9_어디서_다시_하나.svg]]

DB의 자전거는 아직 `AVAILABLE`인데, 첫 시도가 바꿔 놓은 **내 객체가 `HELD`로 남아** 있었어요. 사용자에게 거짓말을 한 셈이에요.

**코드: 시도마다 새 트랜잭션을 여는 재시도**

```java src=Ch26VersionTest#retry-outside
RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
        .includes(OptimisticLockingFailureException.class).maxRetries(2)
        .delay(java.time.Duration.ofMillis(20)).build());
// 시도마다 새 트랜잭션이에요
retry.invoke(() -> tx.executeWithoutResult(status -> disturbedHold.run()));
```

| 재시도의 규칙 | 이유 |
|---|---|
| 실패한 트랜잭션을 롤백하고 끝내요 | 남은 객체와 잠금을 버려요 |
| 처음부터 다시 읽고 다시 판단해요 | 그사이 상황이 바뀌었어요 |
| 횟수를 정해요 | 끝없이 다시 하면 몰린 요청이 더 몰려요 |
| 다시 해도 되는 예외만 골라요 | "이미 확보됐어요"는 다시 해도 같아요 |

`RetryTemplate`은 Spring Framework 7부터 기본으로 들어 있어요. `@Retryable`과 `@Transactional`을 같은 메서드에 붙이면 **재시도가 바깥쪽**에 놓여서 시도마다 새 트랜잭션이 열려요. Spring 문서가 약속한 순서이고, 실험에서도 서로 다른 트랜잭션 두 개였어요.

> [!quote]- 실행 기록 원본: 안에서 다시, 바깥에서 다시, `@Retryable`
> ```java src=Ch26VersionTest#retry-inside
> tx.executeWithoutResult(status -> {
>     try { disturbedHold.run(); }
>     // 같은 트랜잭션, 같은 영속성 컨텍스트예요
>     catch (OptimisticLockingFailureException e) {
>         disturbedHold.run();
>     }
> });
> ```
>
> **안에서 다시 했을 때와 바깥에서 다시 했을 때**
>
> ```text out=26-retry
> 안에서 다시: BikeUnavailableException
>   DB AVAILABLE·8, 시도 2번
> 바깥에서 다시: 통과
>   DB HELD·10, 시도 2번
> ```
>
> **애너테이션으로 쓴 코드**
>
> ```java src=Ch26VersionTest#retryable
> // @Retryable을 켜요
> @TestConfiguration(proxyBeanMethods = false) @EnableResilientMethods
> static class Resilience {
>     @Bean HoldService holdService(BikeRepository bikes) {
>         return new HoldService(bikes);
>     }
> }
> 
> static class HoldService {
>     private final BikeRepository bikes;
>     // 시도마다 어떤 트랜잭션이었나 적어요
>     static final java.util.List<Object> transactions = new java.util.ArrayList<>();
>     static Runnable disturb = () -> {};
>     HoldService(BikeRepository bikes) { this.bikes = bikes; }
> 
>     @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 2,
>             delay = 20)
>     @Transactional
>     public void hold(BikeId id) {
>         transactions.add(TransactionAspectSupport.currentTransactionStatus());
>         Bike bike = bikes.findById(id).orElseThrow();
>         if (transactions.size() == 1) disturb.run();   // 첫 시도만 방해해요
>         bike.hold();
>     }   // 충돌은 커밋할 때 알게 돼요
> }
> ```
>
> **결과**
>
> ```text out=26-retryable
> 시도 2번, 서로 다른 트랜잭션 2개, DB HELD·9
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `if (state == AVAILABLE)` 확인만 믿어요 | 확인과 저장 사이에 다른 사람이 끼어들 수 있어요 | 확인은 친절한 메시지용이고, 막는 것은 버전, 조건부 `UPDATE`, 잠금, 유일 제약이에요 |
| `synchronized`로 막아요 | 서버가 두 대면 소용없어요. 한 대여도 `@Transactional`과 함께 붙이면 잠금이 **커밋보다 먼저** 풀려요. 프록시가 커밋하는 것은 메서드가 끝난 뒤니까요 | DB에서 막아요 |
| 비관적 잠금을 쥔 채 외부 API를 불러요 | 같은 자전거를 보는 모든 사람이 그동안 기다려요 | API는 트랜잭션 밖에서 불러요 |
| 버전 필드에 세터를 만들거나, DB를 직접 고칠 때 버전을 안 올려요 | 다른 사람의 낙관적 잠금이 알아채지 못해요 | 운영 SQL에도 버전 올리기를 적어요([[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]]) |

### 더 나은 선택

| | 낙관적 잠금(`@Version`) | 조건부 `UPDATE` | 비관적 잠금 |
|---|---|---|---|
| 진 쪽이 아는 때 | flush나 커밋 | 바로(0행) | 기다린 뒤 최신 값을 읽고 |
| 기다림 | `UPDATE`가 겹칠 때 잠깐 | `UPDATE`가 겹칠 때 잠깐 | 앞사람이 끝날 때까지 |
| 엔티티의 업무 메서드 | 써요 | 못 써요. 규칙이 SQL로 가요 | 써요 |
| 어울리는 곳 | 충돌이 드물고 규칙이 복잡해요 | 한 문장으로 끝나는 상태 변경, 재고 빼기 | 충돌이 잦고 다시 하기 비싸요 |
| 주의 | 재시도 코드가 필요해요 | 버전과 관리 중인 객체를 직접 챙겨요 | 대기 제한과 잠그는 순서를 정해요 |

돌멩이 서비스의 자전거 확보는 셋을 모두 만들어 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34|34장]]에서 같은 시험을 통과시키고, 그 결과로 골라요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: `bike.hold()`를 부른 직후와 `flush()`한 직후에 `bike.getVersionNo()`를 찍어 보세요. 응답에 버전을 담는다면 어느 때 읽어야 할까요? [[JPA_연습문제#^ex-26|연습문제 26]] · [[JPA_연습문제_해설#^sol-26|해설 26]]

**면접 질문**: "낙관적 잠금과 비관적 잠금은 언제 쓰나요?"
- 꼬리 질문: 낙관적 잠금이 실패하면 어떻게 처리하나요? 같은 트랜잭션에서 다시 하면 안 되나요?
- 꼬리 질문: 수정 화면을 오래 열어 둔 사용자의 덮어쓰기는 `@Version`만으로 막히나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-26|면접 질문 26]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 버전은 `UPDATE`의 조건으로 들어가고, 0행이면 내가 읽은 뒤에 누군가 바꿨다는 뜻이에요.
2. 잠금은 기다릴 시간과 순서를 정해야 하고, 시간을 정하는 방법은 DB마다 달라요.
3. 진 쪽은 트랜잭션을 끝내고 새 트랜잭션에서 처음부터 다시 판단해요.

**다음 장으로 넘어갈 기준**: "자전거 한 대에 두 요청"의 순서를 그리고, 세 방법에서 진 쪽이 각각 무엇을 받는지 말할 수 있으면 돼요.

### 출처

- 낙관적 잠금, 버전, 잠금 모드: [Jakarta Persistence 3.2 명세 3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052), 예외는 [3.5.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#optimisticlockexception)
- 지원하지 않으면 잠금 대기 힌트를 무시함: [Hibernate 7.4 사용자 안내서 locking query hints](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-jpa-query-hints)
- `@Lock`: [Spring Data JPA 4.1 Locking](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/locking.html)
- 재시도와 트랜잭션의 순서: [Spring Framework 7.0 Resilience Features](https://docs.spring.io/spring-framework/reference/7.0/core/resilience.html), [Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도: [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html), [Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html), [Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html)
- PostgreSQL의 행 잠금 종류: [PostgreSQL 17 Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html)
- 직접 실행: `Ch26VersionTest` 12개, `Ch27DeleteTest`의 버전 실험 1개를 두 DB에서 실행했어요

---

## 27장. 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? ^jpa-27

### 먼저 답부터

**벌크 연산은 영속성 컨텍스트를 거치지 않고 DB를 바로 바꿔요. 이미 읽어 둔 객체는 그 사실을 몰라요.**

![[jpa-27-1_컨텍스트를_지나쳐요.svg]]

- 벌크 **전에** 밀린 변경을 내보내요(flush).
- 벌크 **뒤에** 옛 객체를 비워요(clear).
- 버전, 수정 시각, 콜백, 연쇄 삭제는 벌크가 해 주지 않아요. **문장에 직접** 적어요.

### 어떤 일이 있었나요

> 이벤트로 모든 대여를 100원씩 깎아 주기로 했어요. 한 건씩 바꾸면 느리니 `UPDATE` 한 문장으로 끝냈어요. DB를 보니 900원이에요. 그런데 같은 요청이 돌려준 **화면에는 1,000원이** 찍혀 있어요.

이 장을 마치면 벌크와 엔티티를 한 트랜잭션에서 섞어도 값을 잃지 않고, 네 가지 삭제 방법의 차이를 말할 수 있어요.

먼저 알면 좋은 것: 1차 캐시([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]), 낙관적 잠금([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]])

### 눈으로 따라가기: `SELECT`가 나갔는데도 옛 값이에요

**벌크(bulk) 연산은** 한 문장으로 여러 행을 바꾸는 `UPDATE`나 `DELETE`예요. 이름은 "대량"이지만 한 행만 바꿔도 이 길로 가면 같은 규칙이 적용돼요.

#### 실행 직전: 세 숫자를 적어 보세요

`again`, `queried`, `column`은 각각 얼마일까요? `queried`는 JPQL로 **새로 조회**한 거예요.

**코드: 요금을 깎고 세 번 물어보기**

```java src=Ch27BulkTest#stale
Rental rental = em.find(Rental.class, R03);   // 요금 1,000원
int changed = bulk.discountPlain();   // 전부 100원 할인
int again = em.find(Rental.class, R03).getFeeKrw();   // 다시 찾아도
int queried = em.createQuery("select r from Rental r where r.id = :id",
        Rental.class)
        // JPQL로 다시 조회해도
        .setParameter("id", R03).getSingleResult().getFeeKrw();
int column = em.createQuery("select r.feeKrw from Rental r "
        + "where r.id = :id", Integer.class)
        .setParameter("id", R03).getSingleResult();   // 값만 조회하면
```

#### 실행 직후: 새로 조회한 엔티티도 1,000원이에요

![[jpa-27-2_세_번_물었어요.svg]]

**정확히 말하면** `SELECT`는 나갔고 DB도 900원을 줬어요. 같은 번호의 객체가 이미 관리 중이면 Hibernate는 읽어 온 900원을 버리고 **기존 객체를 그대로** 줘요. 아직 저장하지 않은 수정을 덮어쓰지 않으려는 약속이에요. 요금만 조회하면 객체를 거치지 않아서 900원이에요.

> [!quote]- 실행 기록 원본: 벌크 메서드와 네 번의 조회
> ```java src=BulkRentals#modifying
> @Modifying @Query(DISCOUNT)
> int discountPlain();
> 
> @Modifying(clearAutomatically = true) @Query(DISCOUNT)
> int discountThenClear();
> 
> @Modifying(flushAutomatically = true, clearAutomatically = true) @Query(DISCOUNT)
> int flushDiscountClear();
> ```
>
> `DISCOUNT`는 A 지역의 끝난 대여 중 100원 이상인 것을 100원 깎는 JPQL이에요.
>
> **결과**
>
> ```text out=27-stale
> 바뀐 행 5
> find 1000원, JPQL 엔티티 조회 1000원, JPQL 값 조회 900원
> refresh 뒤 900원
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  2  update rental r1_0
>       set fee_krw=(r1_0.fee_krw-100)
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.fee_krw>=100
>       → 바뀐 행 5
>  3  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id)=(?,?)
>       바인딩 R03 | A  → 읽은 행 1
>  4  select r1_0.fee_krw from rental r1_0 where (r1_0.rental_id,r1_0.tenant_id)=(?,?)
>       바인딩 R03 | A  → 읽은 행 1
>  5  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  6  [commit]
> ```

### 옛 객체로 다시 쓰면 할인이 되돌아가요

벌크로 깎은 뒤에, 먼저 읽어 둔 객체의 **대여소만** 바꿨어요.

![[jpa-27-3_되돌아간_요금.svg]]

Hibernate의 `UPDATE`는 기본으로 모든 열을 담아요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]). 객체가 들고 있던 옛 요금이 함께 나간 거예요. 창고의 물건값을 바꿔 붙인 뒤 옛 메모를 보고 가격표를 다시 쓴 셈이에요.

> [!quote]- 실행 기록 원본: 대여소만 바꾼 `UPDATE`
> ```java src=Ch27BulkTest#stale-write
> Rental rental = em.find(Rental.class, R03);   // 요금 1,000원을 들고 있어요
> Station park = em.find(Station.class, new StationId("A", "S4"));
> bulk.discountPlain();                                            // DB는 900원
> rental.departFrom(park);   // 대여소만 바꿨어요
> ```
>
> **결과**
>
> ```text out=27-stale-write
> 커밋된 값 U2 S4 1000
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S4 | A  → 읽은 행 1
>  3  update rental r1_0
>       set fee_krw=(r1_0.fee_krw-100)
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.fee_krw>=100
>       → 바뀐 행 5
>  4  update rental
>       set fee_krw=?,ride_state=?,rider_id=?,started_utc=?,station_id=?
>       where rental_id=? and tenant_id=?
>       바인딩 1000 | CLOSED | U2 | 2026-05-18T00:00:00Z | S4 | R03 | A  → 바뀐 행 1
>  5  [commit]
> ```

### 비우기만 하면 아직 안 나간 수정을 잃어요

벌크를 부르기 전에 대여소 이름도 바꿔 두었다고 해요.

![[jpa-27-4_비우기_전에_내보내요.svg]]

`clear`만 켠 쪽은 대여소의 `UPDATE`가 **아예 나가지 않았어요.** 예외도 없어요. 두 설정을 함께 켜세요.

**벌크 메서드의 기본형**

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("update Rental r set …")
int 이름();     // 바뀐 행 수를 돌려받아요
```

`clear`를 하면 그때까지 읽은 **모든** 객체가 준영속이 돼요. 벌크 뒤에 옛 변수를 고쳐도 저장되지 않아요. 가장 안전한 모양은 **벌크 하나만 하는 트랜잭션**이에요.

> [!note]- 더 깊이: "저는 `clear`만 켰는데 저장되던데요?"
> 바뀐 엔티티가 **벌크와 같은 표**이면 그럴 수 있어요.
>
> ```java src=Ch27BulkTest#auto-flush
> // 바뀐 엔티티가 rental 표예요
> em.find(Rental.class, new RentalId("A", "R06")).close(800);
> bulk.discountThenClear();   // 벌크 대상도 rental 표예요
> ```
>
> **결과**
>
> ```text out=27-auto-flush
> R06 U4 S3 700
>   update rental set fee_krw=?,ride_state=?,rider_id=?,started_utc=?,station_id=? where …
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> ```
>
> Hibernate는 벌크를 실행하기 전에 그 표와 관련된 변경이 있으면 먼저 flush해요. 다른 표의 변경은 관련 없다고 보고 남겨 두고요. **표에 따라 저장됐다가 안 됐다가** 하니 우연에 기대지 마세요.

> [!quote]- 실행 기록 원본: `clear`만 켰을 때와 둘 다 켰을 때
> ```java src=Ch27BulkTest#pending
> // 아직 UPDATE가 안 나갔어요
> em.find(Station.class, new StationId("A", "S1")).rename("중앙역");
> if (flush) bulk.flushDiscountClear(); else bulk.discountThenClear();
> ```
>
> **결과**
>
> ```text out=27-pending
> clearAutomatically만
>   대여소 이름 가람역
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> flushAutomatically + clearAutomatically
>   대여소 이름 중앙역
>   update station set name_ko=? where …
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> ```

### 벌크가 버전을 올리지 않으면 남을 속여요

내가 자전거를 읽은 뒤에 누군가 벌크로 모든 자전거의 상태를 되돌렸어요. 그 뒤에 내가 저장해요.

![[jpa-27-5_버전이_그대로면.svg]]

표준은 벌크가 낙관적 잠금 검사를 지나친다고 분명히 적고, 버전은 직접 올리라고 해요. `set b.versionNo = b.versionNo + 1`을 적거나(**표준**), Hibernate의 `update versioned`를 써요(**Hibernate 전용**).

수정 시각과 콜백도 건너뛰어요. 같은 글을 두 방법으로 바꿨어요.

| 바꾼 방법 | 수정 시각(`@UpdateTimestamp`) | `@PreUpdate` 콜백 |
|---|---|---|
| 엔티티 | 방금으로 바뀜 | 1번 |
| 벌크 | **2020년 그대로** | **0번** |

감사(누가 언제 바꿨나) 기록을 콜백에 맡겨 두었다면 **벌크로 바꾼 행만 기록이 빠져요.** 문장에 `set … , n.updatedAt = :now`를 적거나, 그 기록이 꼭 필요하면 DB 트리거를 생각해요. 감사 기록은 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]]에서 이어가요.

> [!quote]- 실행 기록 원본: 버전과 콜백 실험
> ```text out=27-version
> update Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'
>   SQL  update bike b1_0 set bike_state='AVAILABLE' where b1_0.tenant_id='A'
>   결과 통과(중간의 벌크 변경을 눈치채지 못함)
> update versioned Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'
>   SQL  update bike b1_0 set bike_state='AVAILABLE',version_no=(b1_0.version_no+1) where b1_0.tenant_id='A'
>   결과 ObjectOptimisticLockingFailureException
> ```
>
> **수정 시각과 콜백이 있는 엔티티**
>
> ```java src=Ch27DeleteTest#audited
> @Entity(name = "Notice") static class Notice {
>     @Id Long id;
>     String text;
>     @UpdateTimestamp Instant updatedAt;   // Hibernate가 UPDATE 때 채워요
>     int callbacks;
>     @PreUpdate void changed() { callbacks++; }          // JPA 생명주기 콜백이에요
>     Notice() {}
>     Notice(Long id, String text) { this.id = id; this.text = text; }
> }
> ```
>
> **결과**
>
> ```text out=27-callbacks
> update Notice set callbacks=?,text=?,updatedAt=? where id=?
> update Notice n1_0 set text='벌크로 바꿈' where n1_0.id=2
> 1번 엔티티로 바꿈  수정 시각 방금으로 바뀜, 콜백 1번
> 2번 벌크로 바꿈   수정 시각 2020년 그대로, 콜백 0번
> ```

### 한 문장으로 지우면 자식을 챙기지 않아요

앨범 세 개에 사진이 두 장씩 있고, `cascade = ALL`과 `orphanRemoval = true`가 켜져 있어요. 네 가지 방법으로 앨범을 모두 지웠어요.

| 방법 | 하는 일 | `SELECT` | `DELETE` | 삭제 콜백 | 결과 |
|---|---|---|---|---|---|
| `deleteAll()` | 모두 **읽고** 한 건씩 `remove` | 4 | 9 | 3 | 성공 |
| 이름으로 만든 `deleteBy…` | 역시 읽고 한 건씩 `remove` | 4 | 9 | 3 | 성공 |
| `deleteAllInBatch()` | `DELETE` 한 문장 | 0 | 1 | **0** | **외래키 위반** |
| `@Query("delete …")` | `DELETE` 한 문장 | 0 | 1 | **0** | **외래키 위반** |

`deleteBy…`는 문장 하나 같지만 만 건이면 만 건을 객체로 만들어요. 한 문장짜리는 `cascade`를 몰라요. 자식을 먼저 벌크로 지우고 부모를 지우거나, DB의 `ON DELETE CASCADE`에 맡겨요.

`deleteAllInBatch`의 "배치"는 JDBC 배치([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]])가 아니라 **"한 문장으로"라는 뜻**이에요.

> [!quote]- 실행 기록 원본: 네 가지 삭제
> ```java src=Ch27DeleteTest#repository
> interface Albums extends JpaRepository<Album, Long> {
>     long deleteByIdGreaterThanEqual(Long id);   // 파생 삭제
>     // JPQL 벌크 삭제
>     @Modifying @Query("delete from Album a "
>             + "where a.id >= :id") int deleteBulk(Long id);
> }
> ```
>
> **결과**
>
> ```text out=27-deletes
> deleteAll()                     select 4, delete 문장 9, 삭제 콜백 3, 성공
> deleteByIdGreaterThanEqual(1)   select 4, delete 문장 9, 삭제 콜백 3, 성공
> deleteAllInBatch()              select 0, delete 문장 1, 삭제 콜백 0, 실패: 외래키 위반
> @Query delete                   select 0, delete 문장 1, 삭제 콜백 0, 실패: 외래키 위반
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 벌크 뒤에 `findById`로 다시 읽어 응답을 만들어요 | 1차 캐시의 옛 객체가 나와요 | `clear`한 뒤에 읽거나 값만 조회해요 |
| `@Modifying`을 빼먹어요 | Spring Data가 조회로 알고 실행하려다 예외를 던져요 | 벌크 메서드에 늘 붙여요 |
| 바뀐 행 수를 버려요 | `where`를 잘못 적어 0행이거나 예상의 백 배여도 모르고 지나가요 | 기대한 범위를 벗어나면 예외를 던져 되돌려요 |
| 운영 데이터를 한 번에 전부 바꿔요 | 수십만 행을 한 트랜잭션에서 바꾸면 그만큼 많은 행을 오래 잠가요 | 번호 구간으로 나눠 여러 번 커밋해요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 몇 건을 업무 규칙에 따라 바꾼다 | 엔티티를 읽어 바꿔요. 버전, 콜백, 연쇄가 모두 따라와요 |
| 같은 계산을 많은 행에 한다 | 벌크 `UPDATE`. 버전과 수정 시각을 문장에 적어요 |
| 벌크와 엔티티를 섞어야 한다 | flush, 벌크, clear 순서. 그 뒤에는 새로 읽어요 |
| 자식이 있는 부모를 많이 지운다 | 자식 벌크 삭제 뒤 부모 벌크 삭제 |
| 지운 기록이 필요하다 | 지우지 않고 표시해요(논리 삭제, [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: R03을 읽어 두고, `flush`와 할인 벌크와 `clear`를 차례로 한 다음, 처음에 읽은 변수의 대여소를 공원(S4)으로 바꿔 보세요. 커밋된 대여소와 요금은 무엇일까요? [[JPA_연습문제#^ex-27|연습문제 27]] · [[JPA_연습문제_해설#^sol-27|해설 27]]

**면접 질문**: "벌크 연산을 쓸 때 주의할 점은 무엇인가요?"
- 꼬리 질문: `clearAutomatically`만 켜면 어떤 문제가 생길 수 있나요?
- 꼬리 질문: `deleteAll()`과 `deleteAllInBatch()`는 무엇이 다른가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-27|면접 질문 27]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 벌크는 DB만 바꾸고, 관리 중인 객체는 옛 값을 들고 있어요.
2. 벌크 전에는 flush로 밀린 수정을 지키고, 뒤에는 clear로 옛 객체의 재사용을 막아요.
3. 버전, 수정 시각, 콜백, 연쇄 삭제는 벌크가 해 주지 않으니 문장에 직접 적어요.

**다음 장으로 넘어갈 기준**: `flush`를 빼면 잃는 것과 `clear`를 빼면 잃는 것을 각각 한 문장으로 말할 수 있으면 돼요.

### 출처

- 벌크는 낙관적 잠금 검사를 지나치고 영속성 컨텍스트와 맞춰지지 않음: [Jakarta Persistence 3.2 명세 4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587)
- `update versioned`: [Hibernate 7.4 사용자 안내서 Update statements](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-update)
- `@Modifying`, 자동으로 clear하지 않는 이유, 파생 삭제와 벌크 삭제의 차이: [Spring Data JPA 4.1 Modifying Queries](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html#jpa.modifying-queries)
- 직접 실행: `Ch27BulkTest` 5개, `Ch27DeleteTest` 2개 테스트를 두 DB에서 실행했어요

---

이전: [[JPA-6부_로딩과_N+1과_페이지네이션|6부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-8부_운영_가능한_코드로_다듬기|8부. 운영 가능한 코드로 다듬기]]
