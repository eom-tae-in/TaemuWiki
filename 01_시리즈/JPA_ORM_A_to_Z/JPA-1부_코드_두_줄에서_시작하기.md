---
tags: [spring, database]
---
# 1부. 코드 두 줄에서 시작하기 ^part-1

[[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태|2부]]

> [!abstract] 1부에서 할 수 있게 되는 일
> 코드 두 줄로 시작해서, "객체의 값이 바뀌었다", "SQL이 실행됐다", "저장이 확정됐다"를 **서로 다른 증거로** 확인하게 돼요. JPA를 처음 봐도 괜찮아요. 간단한 `SELECT`와 `UPDATE`를 읽을 줄 알고, 자바 클래스를 만들어 봤으면 충분해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]] | `save` 없이 이름을 바꿨는데 정말 저장됐을까? | 커밋과 롤백의 결과를 새 트랜잭션에서 확인해요 |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01\|01장]] | JDBC로도 되는데 ORM은 무엇을 맡을까? | 같은 일을 두 방식으로 쓰고, ORM을 뺄 조건을 말해요 |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-02\|02장]] | Repository 메서드에서 DB까지 누가 누구를 부를까? | 호출 경로를 그리고, 연결을 빌리는 시점을 짚어요 |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03\|03장]] | 로그 한 줄로 어디까지 알 수 있을까? | 실습 프로젝트를 직접 돌리고, 도구마다 무엇을 세는지 구분해요 |

> [!info] 이 책의 실행 결과를 읽는 법
> 본문의 실행 기록은 손으로 쓴 예상 답안이 아니에요. `_실습` 폴더의 테스트가 실제 MySQL 8.4에서 돌면서 남긴 파일을 그대로 옮겼어요. 코드 발췌에서는 기록을 남기려고 넣은 `log` 줄만 뺐어요. 예상은 "예상"이라고 따로 적어요.
> 사용한 버전은 Java 21, Spring Boot 4.1.3, Hibernate ORM 7.4.15, Jakarta Persistence 3.2예요. 다른 조합에서는 SQL 모양이 다를 수 있어요.

---

## 00장. save 없이 이름을 바꿨는데 정말 저장됐을까? ^jpa-00

### 먼저 답부터

**커밋됐다면 저장됐어요. `UPDATE` 로그만으로는 알 수 없고, 끝난 뒤 새 트랜잭션에서 다시 읽어야 확실해요.**

![[jpa-00-1_저장을_확인하는_세_곳.svg]]

- **자바 객체의 값, 나간 SQL, 끝난 뒤의 표**는 서로 다른 세 가지예요.
- 관리 중인 객체를 바꾸면 `save` 없이도 `UPDATE`가 나가요.
- `UPDATE`가 나갔어도 롤백되면 표에는 남지 않아요.

### 어떤 일이 있었나요

```java
Station station = em.find(Station.class, new StationId("A", "S1"));
station.rename("가람역 2번 출구");
```

> `save()`를 부르지 않았는데 대여소 이름이 바뀌었어요. 그런데 `UPDATE`가 로그에 찍힌 다른 실행에서는 원래 이름이 남았어요. 두 결과가 모두 가능하다면 무엇을 더 확인해야 할까요?

이 장을 마치면 세 문장을 서로 다른 증거로 확인할 수 있어요.

| 문장 | 증거 |
|---|---|
| 자바 객체의 이름이 달라졌다 | 같은 객체의 `getNameKo()` |
| SQL이 실행됐다 | JDBC를 지나간 `UPDATE`와 바뀐 행 수 |
| 저장이 확정됐다 | 끝난 뒤 새로 연 트랜잭션의 `SELECT` |

먼저 알면 좋은 것: 자바의 클래스와 메서드, SQL의 `SELECT`와 `UPDATE`. JPA는 몰라도 돼요.

### 코드 두 줄에 나오는 이름들

우리는 공공자전거를 빌려주는 가상의 **돌멩이 서비스**를 만들어요. A와 B는 서로 다른 지자체이고, 대여소를 담는 `station` 표는 이렇게 생겼어요.

| tenant_id (지역) | station_id (대여소 번호) | name_ko (이름) |
|---|---|---|
| A | S1 | 가람역 |
| B | S1 | 강변 |

번호 `S1`이 두 번 나와서, 대여소 하나를 가리키려면 **지역과 번호가 둘 다** 필요해요. 이런 키를 복합키라고 하고, 만드는 법은 [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]에서 다뤄요.

| 이름 | 무엇인가요 |
|---|---|
| `Station` | `station` 표의 한 줄을 담는 자바 클래스예요. 이렇게 표와 짝지은 클래스를 **엔티티**(entity)라고 불러요 |
| `StationId` | 지역과 번호를 함께 담은 키예요. `new StationId("A", "S1")`은 "A 지역 S1"이에요 |
| `em` | **EntityManager**예요. 엔티티를 찾고, 바뀌었는지 지켜보고, DB와 맞추는 일을 맡아요 |
| `rename` | 우리가 만든 평범한 메서드예요. 필드 하나만 바꿔요 |

**코드: `rename` 안에는 SQL도 저장소 호출도 없어요**

```java src=Station#rename
/** 이름을 바꿔요. 여기에는 SQL도, 저장소 호출도 없어요. 필드 하나를 바꿀 뿐이에요. */
public void rename(String newName) {
    if (newName == null || newName.isBlank()) {
        throw new IllegalArgumentException("대여소 이름은 비워 둘 수 없어요");
    }
    this.nameKo = newName;
}
```

### 눈으로 따라가기: 이름은 객체에서 먼저 바뀌고 표에서 나중에 바뀌어요

![[jpa-00-2_이름이_표에_닿기까지.svg]]

`em`은 읽어 온 엔티티를 **영속성 컨텍스트**(persistence context)라는 작업대에 올려 둬요. 작업대에 올라간 엔티티를 **관리 상태**라고 해요. DB와 맞추는 시점이 되면 처음 값과 지금 값을 비교하고, 다르면 `UPDATE`를 만들어요. 이것이 **변경 감지**(dirty checking)예요.

**트랜잭션**은 여러 DB 작업을 하나로 묶어 전부 확정하거나(**커밋**) 전부 취소하는(**롤백**) 단위예요.

> [!note] 작업대 비유가 맞지 않는 곳
> 실제 작업대는 여러 사람이 함께 쓰지만, 영속성 컨텍스트는 트랜잭션마다 따로 생겨서 다른 요청은 내 작업대를 볼 수 없어요. 작업대에서 고친 물건은 고친 순간 진짜지만, 여기서 고친 이름은 커밋하기 전까지 DB에서 확정된 값이 아니에요.

#### 실행 직전: 네 실험이 끝난 뒤 이름은 무엇일까요?

모든 실험은 A/S1의 이름이 "가람역"인 상태에서 따로 시작해요. 종이에 "자바 객체, 나간 SQL, 끝난 뒤의 이름" 세 칸을 그리고 예상을 적어 보세요.

| 실험 | 하는 일 |
|---|---|
| save 없이 커밋 (A1) | 찾고, 이름을 바꾸고, 커밋해요 |
| UPDATE 뒤 롤백 (A2) | 찾고, 이름을 바꾸고, `UPDATE`를 강제로 내보낸 뒤 롤백해요 |
| 떼어 낸 객체 수정 (A3) | 찾고, 작업대에서 떼어 내고, 이름을 바꾸고, 커밋해요 |
| merge한 뒤 원본 수정 (A4) | 트랜잭션 밖에서 "변경 1"로 바꾼 객체를 `merge`하고, 원본을 다시 "변경 2"로 바꾸고, 커밋해요 |

#### 실행 직후: 자바 객체는 모두 바뀌었지만 표는 달랐어요

| 실험 | 자바 객체의 이름 | `UPDATE` | 끝 | 끝난 뒤의 이름 |
|---|---|---|---|---|
| save 없이 커밋 | 가람역 2번 출구 | 1번 | commit | **가람역 2번 출구** |
| UPDATE 뒤 롤백 | 가람역 2번 출구 | **1번** | rollback | **가람역** |
| 떼어 낸 객체 수정 | 가람역 2번 출구 | **0번** | commit | **가람역** |
| merge한 뒤 원본 수정 | 원본 변경 2, 돌려받은 객체 변경 1 | 1번 | commit | **변경 1** |

네 실험 모두에서 B/S1은 "강변"으로 남았어요. 키에 지역까지 넣었기 때문이고, 테스트가 실험마다 이것도 확인해요.

**코드: 찾고 바꾸기만 해요. `save`가 없어요**

```java src=Ch00RenameTest#a1
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
});
```

`tx.executeWithoutResult(...)`는 "이 안의 일을 트랜잭션 하나로 실행하고, 예외가 없으면 커밋해 줘"라는 뜻이에요.

**정확히 말하면** 객체의 변경이 DB에 반영되는 때는 커밋할 때만이 아니에요. 커밋 전에도 내보낼 수 있어요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]). 누가 정한 약속인지도 나눠 두면, 버전이나 제품이 바뀔 때 무엇이 달라질 수 있는지 보여요.

| 무엇 | 누가 정했나 |
|---|---|
| 관리 상태의 변경은 커밋할 때 DB에 반영된다 | Jakarta Persistence 표준의 약속 |
| 처음 값의 사본을 두고 하나씩 비교한다 | Hibernate의 기본 구현 방법([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]]) |
| `tx`가 커밋과 롤백을 대신 불러 준다 | Spring Framework |
| 롤백하면 `UPDATE`한 행이 원래대로 돌아간다 | DB(InnoDB, PostgreSQL)의 보장 |

> [!quote]- 실행 기록 원본: save 없이 커밋 (A1)
> `?` 자리에 들어간 값이 "바인딩"이에요. `s1_0`은 Hibernate가 붙인 표의 별명이고, `where (a, b) in ((?,?))`는 `a = ? and b = ?`와 같은 뜻이에요. 복합키라서 이렇게 나왔어요.
>
> ```text out=00-A1
> rename 직후  Java 객체의 이름 = 가람역 2번 출구, 지금까지 UPDATE 0번
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역 2번 출구
> ```

### 같은 UPDATE가 나가도 롤백하면 남지 않아요

![[jpa-00-3_마지막_한_줄만_달라요.svg]]

`em.flush()`는 **지금까지 바뀐 내용을 SQL로 내보내라**는 명령이에요. 이름 때문에 "저장 확정"으로 오해하기 쉬운데, 확정은 커밋만 할 수 있어요.

**코드: UPDATE를 먼저 확인하고 롤백해요**

```java src=Ch00RenameTest#a2
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
    em.flush();                       // 바뀐 내용을 SQL로 보내요. 확정은 아니에요
    long updates = SqlTrace.count("update");
    String inside = SqlTrace.verify(() -> jdbc.queryForObject(
            "select name_ko from station where tenant_id = ? and station_id = ?",
            String.class, "A", "S1"));   // 같은 연결, 같은 트랜잭션에서 읽어요
    assertThat(updates).isEqualTo(1);
    assertThat(inside).isEqualTo("가람역 2번 출구");
    status.setRollbackOnly();         // 끝날 때 롤백하라고 표시해요
});

String actual = committedName("A", "S1");
assertThat(actual).isEqualTo("가람역");
```

롤백하기 **전에** `UPDATE` 횟수와 새 이름을 확인한 데에는 이유가 있어요. "롤백 뒤 이름이 가람역이다"만 검사하면, `UPDATE`를 한 번도 보내지 않은 틀린 코드도 통과해요.

**정확히 말하면** 롤백은 DB만 되돌려요. 이미 바뀐 자바 필드를 되감는 기능은 없어서, 이 객체를 화면에 보여 주면 저장되지 않은 이름이 나가요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07|07장]]).

> [!quote]- 실행 기록 원본: UPDATE 뒤 롤백 (A2), 단계마다 달라진 값
> | 단계 | 자바 객체의 이름 | `em`이 관리하나 | SQL | 같은 트랜잭션에서 읽은 이름 | 끝난 뒤 새 트랜잭션 |
> |---|---|---|---|---|---|
> | `find` 직후 | 가람역 | 예 | `SELECT` 1번 | 가람역 | |
> | `rename` 직후 | 가람역 2번 출구 | 예 | 없음 | (읽지 않음) | |
> | `flush` 직후 | 가람역 2번 출구 | 예 | `UPDATE` 1번, 1행 | 가람역 2번 출구 | |
> | 롤백 뒤 | 가람역 2번 출구 | 아니요 | `[rollback]` | | **가람역** |
>
> ```text out=00-A2
> flush 직후   UPDATE 1번, 같은 트랜잭션에서 읽은 이름 = 가람역 2번 출구
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [rollback]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역
> ```

### 작업대에서 떼어 내면 바꿔도 SQL이 안 나가요

![[jpa-00-4_작업대_밖의_객체.svg]]

`detach`는 엔티티를 영속성 컨텍스트에서 떼어 내는 명령이에요. 떼어 낸 객체를 **준영속**(detached) 상태라고 해요. 오류 없이 커밋까지 끝나서 더 알아채기 어려워요.

**코드: 떼어 낸 다음 이름을 바꿔요**

```java src=Ch00RenameTest#a3
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    em.detach(station);   // 영속성 컨텍스트가 더는 이 객체를 보지 않아요
    station.rename("가람역 2번 출구");
});
```

`em.contains(station)`은 "이 객체를 지금 관리하고 있어?"라는 질문이에요. 저장이 안 될 때 가장 먼저 물어보세요.

**정확히 말하면** `detach`하기 **전에** 바꾼 내용은 이미 나갔을 수도, 안 나갔을 수도 있어요. 표준은 그 내용을 꼭 남기려면 `detach` 전에 `flush`를 부르라고 해요.

> [!quote]- 실행 기록 원본: 떼어 낸 객체 수정 (A3)
> ```text out=00-A3
> rename 직후  Java 객체의 이름 = 가람역 2번 출구, em.contains = false
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역
> ```

### merge에 넘긴 객체는 여전히 관리되지 않아요

![[jpa-00-5_merge는_복사해요.svg]]

`merge`는 준영속 객체를 다시 작업대에 올리는 명령이 **아니에요**. 값을 관리되는 다른 객체에 복사하고, **그 객체를 돌려줘요**. 그래서 계속 바꾸려면 돌려받은 쪽을 써야 해요.

**코드: 원본과 돌려받은 객체를 비교해요**

```java src=Ch00RenameTest#a4
Station original = tx.execute(status ->
        // 트랜잭션이 끝나 준영속이 돼요
        em.find(Station.class, new StationId("A", "S1")));
original.rename("변경 1");

tx.executeWithoutResult(status -> {
    Station managed = em.merge(original);
    original.rename("변경 2");         // merge가 끝난 뒤 원본만 바꿔요

});
```

이어서 돌려받은 객체를 "변경 3"으로 바꾸니 `UPDATE`에 변경 3이 들어가고, 새 트랜잭션에서도 변경 3이 읽혔어요.

> [!quote]- 실행 기록 원본: merge한 뒤 원본 수정 (A4)과, 돌려받은 객체를 바꾼 실험
> ```text out=00-A4
> 원본 == 반환 객체        false
> em.contains(원본)        false, 이름 = 변경 2
> em.contains(반환 객체)   true, 이름 = 변경 1
> 
> 두 번째 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 변경 1 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 변경 1
> ```
>
> **돌려받은 객체를 "변경 3"으로 바꾸는 코드**
>
> ```java src=Ch00RenameTest#a4b
> tx.executeWithoutResult(status -> {
>     Station managed = em.merge(original);
>     managed.rename("변경 3");          // 이번에는 관리되는 쪽을 바꿔요
> });
> ```
>
> **그 결과**
>
> ```text out=00-A4b
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 변경 3 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 변경 3
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 관리 중인 엔티티를 바꾸고 `stations.save(station)`을 또 불러요 | 결과는 같지만 "`save`를 불렀으니 저장됐다"라고 믿게 돼요. 결과를 정하는 것은 **트랜잭션 안에 있는지**예요 | `save`를 빼고 트랜잭션 경계를 확인해요 |
| 트랜잭션 없이 `findById`와 `rename`만 해요 | 관리 상태가 아니라 아무것도 저장되지 않아요. 여기에 `save`를 붙이면 `merge`하는 다른 경로가 돼요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]]) | 찾고 바꾸는 일을 한 트랜잭션에 넣어요 |
| `assertEquals("가람역 2번 출구", station.getNameKo())`로 저장을 검사해요 | 저장되지 않은 두 실험(UPDATE 뒤 롤백, 떼어 낸 객체 수정)도 통과해요 | 끝난 뒤 새 트랜잭션에서 읽어요 |

### 더 나은 선택

| 이름을 바꾸는 방법 | 어울리는 때 | 조심할 점 |
|---|---|---|
| 찾고 바꾸기 (변경 감지) | 규칙 검사가 필요한 한 건 수정. **기본으로 골라요** | 트랜잭션 안에서만 동작하고, 조회 1번이 먼저 나가요 |
| `merge` | 준영속 객체를 통째로 반영할 때 | 원본의 모든 값이 복사돼서 오래된 값으로 덮을 수 있어요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]]) |
| `UPDATE` 쿼리 직접 실행 | 조건에 맞는 많은 행을 한꺼번에 바꿀 때 | 이미 읽어 둔 객체는 옛 값을 갖고 있어요([[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]]) |

찾고 바꾸기가 기본인 이유는 `rename`처럼 뜻이 있는 메서드에 빈 이름 검사를 넣을 수 있기 때문이에요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: UPDATE 뒤 롤백하는 실험(A2)에서 `em.flush()` 한 줄만 지우고 실행해 보세요. 어느 `assert`가 실패하나요? 끝난 뒤의 이름은 달라지나요? [[JPA_연습문제#^ex-00|연습문제 00]] · [[JPA_연습문제_해설#^sol-00|해설 00]]

**면접 질문**: "JPA에서 `save`를 호출하지 않아도 수정이 저장되는 이유를 설명해 주세요."
- 꼬리 질문: `UPDATE` 로그가 찍혔는데 값이 그대로라면 무엇부터 확인하시겠어요?
- 꼬리 질문: `merge`에 넘긴 객체를 계속 수정하면 어떻게 되나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-00|면접 질문 00]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 관리 상태의 엔티티를 바꾸면 `EntityManager`가 달라진 것을 알아채고 `UPDATE`를 만들어요.
2. `flush`는 SQL을 보내는 일이고, 확정은 커밋이 해요.
3. 저장됐는지는 끝난 뒤 새 트랜잭션에서 읽어서 확인해요.

**다음 장으로 넘어갈 기준**: 네 실험의 "끝난 뒤의 이름"을 표를 보지 않고 말할 수 있고, 커밋한 실행과 롤백한 실행의 `UPDATE`가 똑같다는 사실을 설명할 수 있으면 돼요.

### 출처

- 관리 상태의 변경이 커밋할 때 반영되고, 그 밖의 시점에도 반영할 수 있다: [Jakarta Persistence 3.2 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955)
- `merge`가 상태를 관리되는 사본에 복사한다: [같은 명세 3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983)
- `detach` 뒤의 변경은 반영되지 않는다. 다만 `detach` 전에 바꾼 내용은 이미 나갔을 수도 있어서, 이식성 있는 코드는 `flush`를 먼저 부른다: [같은 명세 3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context)
- 롤백 뒤 객체의 상태는 롤백 시점 그대로 남는다: [같은 명세 3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049)
- 직접 실행: `Ch00RenameTest` 5개 테스트, MySQL 8.4와 PostgreSQL 17에서 통과

---

## 01장. JDBC로도 되는데 ORM은 무엇을 맡을까? ^jpa-01

### 먼저 답부터

**ORM은 SQL을 없애 주는 도구가 아니라, 객체와 행 사이에서 값을 옮기고 맞추는 반복 작업을 맡는 도구예요.**

![[jpa-01-1_줄어든_것은_우리_코드예요.svg]]

- DB가 하는 일은 줄지 않아요. **우리가 쓰는 자바 코드**가 줄어요.
- 같은 행을 두 번 읽어도 **같은 객체 하나**로 돌려줘요.
- 대신 어떤 SQL이 언제 나가는지 **확인하는 일**이 우리 몫으로 남아요.

### 어떤 일이 있었나요

> 이름 하나 바꾸는 데 `SELECT` 한 번, `UPDATE` 한 번이면 끝이에요. SQL을 쓸 줄 아는데 왜 JPA를 배워야 할까요?

**ORM**(Object-Relational Mapping)은 "객체와 관계형 표를 짝짓는 일"이라는 뜻이에요. 이 장을 마치면 같은 조회와 수정을 JDBC와 JPA로 나란히 읽고, 어떤 기능에는 ORM을 쓰지 않을지 말할 수 있어요.

먼저 알면 좋은 것: `save` 없이 이름을 바꾼 실험([[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]])

### 눈으로 따라가기: 열을 필드로 옮기는 사람이 달라요

![[jpa-01-2_열과_필드를_짝지어요.svg]]

**JDBC**(Java Database Connectivity)는 자바가 DB와 이야기하는 가장 낮은 단계의 표준 도구예요. JPA도 결국 안에서 JDBC를 불러요. JDBC만 쓰면 열이 하나 늘 때마다 `SELECT` 문, 열을 옮기는 곳, `UPDATE` 문, 물음표를 채우는 곳을 모두 고쳐야 해요.

**코드: JDBC로 찾고, 바꾸고, 확정해요**

```java src=Ch01JdbcAndJpaTest#jdbc-use
try (Connection con = dataSource.getConnection()) {
    con.setAutoCommit(false);                        // 여기서 트랜잭션을 시작해요
    StationRow row = find(con, "A", "S1");
    row.nameKo = "가람역 2번 출구";   // 필드만 바꿔서는 아무 일도 없어요
    int changed = updateName(con, row);              // UPDATE를 직접 불러야 해요
    if (changed != 1) throw new IllegalStateException("대여소가 없어요");
    con.commit();                                    // 확정도 직접 해요
}
```

**코드: 같은 일을 JPA로 하면 이만큼이에요**

```java src=Ch01JdbcAndJpaTest#jpa-use
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
});
```

> [!note]- 더 깊이: JDBC의 `find`와 `updateName` 안쪽, JPA의 짝을 적은 곳
> ```java src=Ch01JdbcAndJpaTest#jdbc-find
> static StationRow find(Connection con, String tenantId,
>         String stationId) throws SQLException {
>     String sql = "select tenant_id, station_id, name_ko from station "
>             + "where tenant_id = ? and station_id = ?";
>     try (PreparedStatement ps = con.prepareStatement(sql)) {
>         ps.setString(1, tenantId);                       // 물음표를 값으로 채우고
>         ps.setString(2, stationId);
>         try (ResultSet rs = ps.executeQuery()) {
>             if (!rs.next()) return null;                 // 행이 있는지 확인하고
>             return new StationRow(rs.getString("tenant_id"),
>                     // 열을 필드로 옮겨요
>                     rs.getString("station_id"), rs.getString("name_ko"));
>         }
>     }
> }
> 
> static int updateName(Connection con, StationRow row) throws SQLException {
>     String sql = "update station set name_ko = ? where tenant_id = ? "
>             + "and station_id = ?";
>     try (PreparedStatement ps = con.prepareStatement(sql)) {
>         ps.setString(1, row.nameKo);
>         ps.setString(2, row.tenantId);
>         ps.setString(3, row.stationId);
>         return ps.executeUpdate();                       // 바뀐 행 수를 돌려받아요
>     }
> }
> ```
>
> **JPA에서 열과 필드의 짝을 적어 둔 곳**
>
> ```java src=Station#station
> @Entity
> @Table(name = "station")
> public class Station {
> 
>     @EmbeddedId
>     private StationId id;
> 
>     @Column(name = "name_ko", length = 40, nullable = false)
>     private String nameKo;
> 
>     protected Station() {}            // JPA가 써요. 우리 코드는 아래 생성자를 써요
> 
>     public Station(StationId id, String nameKo) {
>         this.id = id;
>         rename(nameKo);
>     }
> ```

#### 실행 직전: 두 방식의 SQL은 얼마나 다를까요?

JPA가 코드는 훨씬 짧아요. DB로 가는 SQL도 짧거나 적을까요? 문장 수, 순서, 바뀐 행 수를 예상해 보세요.

#### 실행 직후: DB가 받은 일은 거의 같아요

| 순서 | JDBC로 쓴 코드 | JPA로 쓴 코드 |
|---|---|---|
| 먼저 | `SELECT` 1번, 읽은 행 1 | `SELECT` 1번, 읽은 행 1 |
| 그다음 | `UPDATE` 1번, 바뀐 행 1 | `UPDATE` 1번, 바뀐 행 1 |
| 끝 | commit | commit |

JPA의 SQL은 별명과 키 열의 순서가 다를 뿐이에요. **JPA를 써도 DB가 할 일이 줄어들지는 않아요.**

> [!quote]- 실행 기록 원본: JDBC와 JPA가 보낸 SQL
> **JDBC로 직접 쓴 쪽**
>
> ```text out=01-jdbc
>  1  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
>  2  update station set name_ko = ? where tenant_id = ? and station_id = ?
>       바인딩 가람역 2번 출구 | A | S1  → 바뀐 행 1
>  3  [commit]
> ```
>
> **JPA 쪽**
>
> ```text out=01-jpa
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [commit]
> ```

### 같은 행을 두 번 읽어도 객체는 하나예요

![[jpa-01-3_행_하나에_객체가_몇_개.svg]]

큰 서비스에서는 서로 다른 메서드가 같은 대여소를 각각 읽고 각각 고쳐요. JDBC로 만든 객체는 서로를 몰라서 어느 쪽이 맞는지 알기 어려워져요. JPA는 두 번째 `find`에서 `SELECT`를 보내지도 않고, 이미 읽어 둔 객체를 돌려줘요.

**코드: 두 방식으로 두 번씩 읽어 봐요**

```java src=Ch01JdbcAndJpaTest#identity
try (Connection con = dataSource.getConnection()) {
    StationRow first = find(con, "A", "S1");
    StationRow second = find(con, "A", "S1");
    first.nameKo = "바꾼 이름";   // second는 여전히 "가람역"이에요
}

tx.executeWithoutResult(status -> {
    Station first = em.find(Station.class, new StationId("A", "S1"));
    Station second = em.find(Station.class, new StationId("A", "S1"));
});
```

**정확히 말하면** 객체가 하나인 것은 **영속성 컨텍스트 하나 안에서만**이에요. 다른 트랜잭션에서 다시 읽으면 다른 객체예요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]).

> [!quote]- 실행 기록 원본: 두 번 읽었을 때의 SQL과 비교 결과
> ```text out=01-identity
> JDBC  first == second  false
> JDBC  second의 이름     가람역
>  1  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
>  2  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
> 
> JPA   first == second  true
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> ```

### 객체와 표는 세상을 다르게 표현해요

값을 옮기는 것이 전부라면 작은 도우미 메서드로도 충분해요. ORM이 필요한 진짜 이유는 이 차이를 메우는 일이 어렵기 때문이에요. 흔히 **객체-관계 불일치**라고 불러요.

| 질문 | 자바 객체 | 관계형 표 | ORM이 맡는 일 |
|---|---|---|---|
| 같은 것인지 어떻게 아나 | `==`(같은 객체)와 `equals`(같은 값) | 기본키 값 | 한 컨텍스트 안에서 같은 키는 같은 객체로 돌려줘요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]]) |
| 다른 것과 어떻게 연결하나 | 참조. `rental.getStation()` | 외래키 값. 조인으로 이어요 | 참조와 외래키를 짝지어요([[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]]) |
| 연결의 방향 | 한쪽만 알 수 있어요 | 조인은 어느 쪽에서 시작해도 돼요 | 외래키를 쓰는 쪽을 정해 둬요([[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]]) |
| 상속 | 클래스 상속 | 없음 | 상속을 표로 옮기는 전략을 제공해요([[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]]) |
| 한꺼번에 얼마나 읽나 | 필요할 때 참조를 따라가요 | 조인으로 한 번에 가져와요 | 미룰지 함께 읽을지 정하게 해 줘요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]]) |

### "JPA를 쓴다"는 여러 도구를 함께 쓴다는 뜻이에요

![[jpa-01-4_여섯_도구가_놓인_자리.svg]]

| 이름 | 정체 | 혼자 쓸 수 있나 |
|---|---|---|
| ORM | 개념. 객체와 표를 짝지어요 | 개념이라 구현이 필요해요 |
| JDBC | 자바 표준 API. SQL을 보내고 결과를 받아요 | 예 |
| Jakarta Persistence (JPA) | 표준 명세. `EntityManager`, `@Entity`처럼 **무엇을 약속하는지** 정해요 | 아니요. 구현체가 필요해요 |
| Hibernate ORM | JPA의 구현체. SQL을 만들어요. 표준에 없는 기능도 있어요 | 예. Spring 없이도 돼요 |
| Spring Data JPA | Spring의 라이브러리. 저장소 인터페이스만 쓰면 구현을 만들어 줘요 | 아니요. JPA 구현체 위에서 동작해요 |
| Querydsl | 별도 라이브러리. 쿼리를 문자열 대신 자바 코드로 조립해요 | JPA 모듈은 JPA 위에서 동작해요([[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]]) |

**정확히 말하면** 코드의 `import`를 보면 어느 도구인지 알 수 있어요. `jakarta.persistence`는 표준, `org.hibernate`는 구현체, `org.springframework.data`는 Spring Data예요. 오래된 글의 `javax.persistence`는 Jakarta로 이름이 바뀌기 전 패키지라서 이 책의 버전에서는 동작하지 않아요.

### 틀리기 쉬운 경우

| 잘못된 생각 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "JPA를 쓰면 SQL을 몰라도 돼요" | 아래 반복문은 대여소가 1,000개면 `UPDATE`를 1,000번 보내요 | "이 코드가 어떤 SQL이 될까?"를 늘 물어요. DB에는 `update station set name_ko = trim(name_ko)` 한 문장이면 돼요 |
| "JDBC를 쓰면 무조건 빨라요" | 두 방식의 SQL은 같았어요. 느린 원인은 대부분 **SQL의 수와 모양**이에요 | 바꾸기 전에 측정해요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]]) |

**코드: 자바만 보면 평범하지만 UPDATE가 1,000번 나가요**

```java
for (Station station : stations.findAll()) {          // 1,000개를 전부 읽고
    station.rename(station.getNameKo().strip());      // 하나씩 바꿔요
}
```

### 더 나은 선택

| 상황 | 먼저 고려할 방법 | 이유 |
|---|---|---|
| 규칙이 있는 한 건 조회와 수정 | JPA 엔티티 | 변경 감지와 버전 검사가 도움이 돼요 |
| 화면에 보여 줄 목록 | DTO 조회(JPQL, Querydsl) | 관리할 필요가 없으니 엔티티가 아니어도 돼요([[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]]) |
| 여러 표를 묶는 통계 | SQL을 직접(네이티브 SQL, JDBC) | 집계는 표의 언어가 더 정확해요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]]) |
| 수십만 건 적재 | JDBC 배치, DB의 적재 도구 | 객체를 관리하는 비용이 커져요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]]) |
| 표가 몇 개뿐인 작은 도구 | JDBC, `JdbcTemplate` | 배우고 설정할 것이 더 적어요 |

한 서비스 안에서 섞어 쓰는 것이 보통이에요. 어디까지 JPA를 쓸지는 마지막 장([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35|35장]])에서 정해요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: `station` 표에 주소 열이 하나 늘었다고 생각해 보세요. JDBC 코드와 JPA 코드에서 각각 몇 군데를 고쳐야 하나요? [[JPA_연습문제#^ex-01|연습문제 01]] · [[JPA_연습문제_해설#^sol-01|해설 01]]

**면접 질문**: "JPA, Hibernate, Spring Data JPA의 차이를 설명해 주세요."
- 꼬리 질문: JPA를 쓰면 SQL 실행 횟수가 줄어드나요?
- 꼬리 질문: 어떤 기능이라면 JPA를 쓰지 않으시겠어요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-01|면접 질문 01]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. ORM은 SQL을 없애지 않고, 객체와 행을 옮기고 맞추는 일을 맡아요.
2. JPA는 약속, Hibernate는 구현, Spring Data JPA는 그 위의 편의 도구예요.
3. JPA는 한 컨텍스트 안에서 같은 행을 같은 객체로 돌려줘요.

**다음 장으로 넘어갈 기준**: 여섯 도구의 이름만 보고 정체와 "혼자 쓸 수 있는지"를 설명할 수 있으면 돼요.

### 출처

- 영속성 컨텍스트 안에서 기본키가 엔티티를 하나로 식별한다: [Jakarta Persistence 3.2 명세 2.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a132)
- `find`는 컨텍스트에 이미 있으면 거기서 돌려준다: [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager)의 `find`
- Hibernate의 표준 구현 범위: [Hibernate ORM 7.4 User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) 2장 Architecture
- 직접 실행: `Ch01JdbcAndJpaTest` 3개 테스트

---

## 02장. Repository 메서드에서 DB까지 누가 누구를 부를까? ^jpa-02

### 먼저 답부터

**인터페이스 뒤에는 Spring이 만든 대리 객체(프록시)가 있고, 호출은 트랜잭션, Hibernate, JDBC를 차례로 지나 DB에 닿아요.**

![[jpa-02-1_findById가_내려가는_길.svg]]

- 구현 클래스는 **Spring Data가 대신** 만들어 줘요.
- DB 연결은 엔티티가 아니라 **트랜잭션이** 빌리고 돌려줘요.
- 서비스에 트랜잭션이 없으면 메서드를 부를 때마다 **따로** 열고 닫아요.

### 어떤 일이 있었나요

> `stations.findById(id)` 한 줄을 실행했어요. 우리는 `StationRepository`라는 인터페이스만 만들었는데, 구현 클래스는 누가 만들었고 DB 연결은 언제 빌렸을까요?

이 장을 마치면 오류가 났을 때 어느 층의 문제인지 좁힐 수 있고, "연결을 오래 붙잡는 코드"를 알아볼 수 있어요.

먼저 알면 좋은 것: 도구가 놓인 자리([[JPA-1부_코드_두_줄에서_시작하기#^jpa-01|01장]])

### 눈으로 따라가기: 인터페이스 자리에 대리 객체가 들어와요

![[jpa-02-2_대리_객체가_맡은_일.svg]]

**프록시**(proxy)는 진짜 객체 앞에 서서 호출을 먼저 받는 대리 객체예요. 비서가 전화를 먼저 받아 연결해 주는 것과 비슷해요. 다만 비서와 달리 스스로 판단하지 않고, 트랜잭션을 열고 닫기 같은 정해진 규칙만 수행해요.

**코드: 우리가 쓴 것은 이 한 줄뿐이에요**

```java src=StationRepository
public interface StationRepository extends JpaRepository<Station, StationId> {}
```

실제로 주입된 객체들의 정체를 찍어 봤어요.

| 이름 | 하는 일 | 몇 개 있나 |
|---|---|---|
| `StationRepository` 프록시 | 메서드 호출을 받아 알맞은 구현으로 보내요 | 저장소마다 1개 |
| `SimpleJpaRepository` | `findById`, `save` 같은 기본 메서드의 실제 구현이에요 | 저장소마다 1개 |
| `JpaTransactionManager` | 트랜잭션을 시작하고 커밋하거나 롤백해요 | 보통 애플리케이션에 1개 |
| `EntityManagerFactory` (Hibernate의 `SessionFactory`) | 매핑 정보를 갖고 `EntityManager`를 만들어요. 만드는 비용이 커요 | 애플리케이션에 1개 |
| `EntityManager` (Hibernate의 `Session`) | 영속성 컨텍스트를 갖고 엔티티를 관리해요. 가볍고 짧게 써요 | 트랜잭션마다 1개 |
| `HikariDataSource` | DB 연결을 미리 만들어 두고 빌려주는 **커넥션 풀**이에요 | 1개, 그 안에 연결 여러 개 |

**정확히 말하면** 필드에 주입받은 `em`도 프록시예요. 진짜 `EntityManager`는 여러 스레드가 함께 쓰면 안 돼요. 그런데도 필드 하나를 여러 요청이 함께 쓸 수 있는 이유는, 이 프록시가 부를 때마다 **지금 스레드의 트랜잭션에 묶인 진짜 `EntityManager`를** 찾아 넘겨주기 때문이에요.

> [!quote]- 실행 기록 원본: 주입된 객체들의 클래스 이름
> 숫자는 실행마다 달라서 `N`으로 바꿨어요.
>
> ```text out=02-who
> StationRepository 빈의 클래스     jdk.proxyN.$ProxyN
>   JDK 프록시인가                  true
>   프록시 뒤의 구현                org.springframework.data.jpa.repository.support.SimpleJpaRepository
> 트랜잭션 관리자                   org.springframework.orm.jpa.JpaTransactionManager
> EntityManagerFactory 뒤의 구현    org.hibernate.internal.SessionFactoryImpl
> 주입받은 em의 클래스              jdk.proxyN.$ProxyN
> 트랜잭션 안에서 em 뒤의 구현      org.hibernate.internal.SessionImpl
> DataSource 뒤의 구현              com.zaxxer.hikari.HikariDataSource
> ```

#### 실행 직전: 연결은 언제 빌릴까요?

트랜잭션을 시작하고, 자바 객체를 만들고, 첫 조회를 하고, 끝냈어요. 각 순간에 커넥션 풀에서 빌려 간 연결이 몇 개일지 예상해 보세요.

#### 실행 직후: SQL이 없어도 연결을 붙잡고 있어요

![[jpa-02-3_연결을_빌리는_때.svg]]

**코드: 네 순간마다 빌려 간 연결의 수를 적어요**

```java src=Ch02LayersTest#connection
tx.executeWithoutResult(status -> {
    mark(log, "트랜잭션 시작 직후");
    Station station = new Station(new StationId("A", "S9"), "새 대여소");
    mark(log, "Java 객체를 만든 직후");
    em.find(Station.class, new StationId("A", "S1"));
    mark(log, "첫 조회 직후");
});
mark(log, "트랜잭션이 끝난 직후");
```

`new Station(...)`은 연결과 아무 관계가 없어요. 그런데 **트랜잭션을 시작하는 것만으로 연결 1개**를 빌렸어요. 트랜잭션 안에서 외부 API를 2초 기다리면 SQL을 하나도 보내지 않아도 연결을 2초 동안 붙잡아요. 풀에 연결이 10개뿐이라면 이런 요청 10개만으로 다른 요청이 모두 멈춰요([[JPA-7부_쓰기_경계와_동시성#^jpa-25|25장]]).

**정확히 말하면** 미리 빌리는 이유는, 트랜잭션을 시작하려면 그 연결의 자동 커밋을 꺼야 하기 때문이에요. Spring Boot 4.1에는 첫 SQL까지 미루는 설정이 새로 생겼어요.

**코드: 연결을 늦게 빌리는 설정**

```yaml
spring:
  datasource:
    connection-fetch: lazy    # 기본값은 eager
```

> [!quote]- 실행 기록 원본: 기본 설정과 늦게 빌리는 설정
> **기본 설정**
>
> ```text out=02-connection
> 트랜잭션 시작 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC [connection 획득]
> Java 객체를 만든 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC (없음)
> 첫 조회 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC SELECT
> 트랜잭션이 끝난 직후: 트랜잭션 없음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [commit] [connection 반납]
> ```
>
> **`connection-fetch: lazy`**. `[connection 획득]`은 남지만 풀에서 빌려 간 연결은 0개예요. 겉으로는 연결처럼 보이는 가벼운 대리 객체만 받았고, 첫 `SELECT` 직전에야 진짜 연결을 빌렸어요. 같은 이름의 사건도 어느 층에서 봤는지에 따라 뜻이 달라요.
>
> ```text out=02-connection-lazy
> 트랜잭션 시작 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [connection 획득]
> Java 객체를 만든 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC (없음)
> 첫 조회 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC SELECT
> 트랜잭션이 끝난 직후: 트랜잭션 없음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [commit] [connection 반납]
> ```

### 오류 메시지의 패키지 이름이 실패한 층을 알려 줘요

SQL을 만든 것은 Hibernate이고, 트랜잭션을 열고 닫은 것은 Spring이고, 행을 찾은 것은 DB예요. 그래서 오류를 던진 클래스의 패키지만 봐도 어디를 볼지 좁혀져요.

| 보이는 패키지 | 층 | 흔한 원인 |
|---|---|---|
| `org.springframework.data` | Spring Data JPA | 메서드 이름을 해석하지 못함([[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]]) |
| `org.springframework.transaction` | Spring 트랜잭션 | 트랜잭션 없음, 이미 롤백 표시됨([[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]]) |
| `org.hibernate` | Hibernate | 매핑 오류, 세션이 닫힌 뒤 접근([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]]) |
| `com.zaxxer.hikari` | 커넥션 풀 | 연결이 바닥남([[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]]) |
| `java.sql`, `com.mysql`, `org.postgresql` | JDBC 드라이버와 DB | 제약 위반, 잠금 대기, 연결 끊김 |

> [!note]- 더 깊이: `findById` 한 번이 오가는 차례와 실제 호출 스택
> ![[jpa-02-5_findById가_오가는_차례.svg]]
>
> **SQL이 실행되는 순간의 호출 스택**. 계층마다 첫 호출과 마지막 호출만 남겼어요.
>
> ```text out=02-stack
> 우리 테스트 코드: Ch02LayersTest.callStack
> Spring Data JPA: CrudMethodMetadataPostProcessor.invoke
> Spring 트랜잭션: TransactionInterceptor.invoke … TransactionInterceptor.proceedWithInvocation
> Spring Data JPA: DefaultMethodInvokingMethodInterceptor.invoke … SimpleJpaRepository.findById
> Spring ORM: SharedEntityManagerCreator.invoke … SharedEntityManagerCreator.invokeMethod
> Hibernate ORM: SessionImpl.find … DeferredResultSetAccess.executeQuery
> JDBC 경계 (관측 도구): JdbcSpy.lambda$statement$1
> 
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
>  4  [connection 반납]
> ```

### 서비스에 트랜잭션이 없으면 메서드마다 따로 열어요

![[jpa-02-4_따로_열린_두_트랜잭션.svg]]

`SimpleJpaRepository`의 조회 메서드에는 읽기 전용 트랜잭션이 붙어 있어요. 바깥에 트랜잭션이 없으면 메서드가 **각자 열고 닫아서**, 연결도 두 번, 커밋도 두 번, 영속성 컨텍스트도 두 개예요. 돌려받은 객체는 이미 준영속이라 이름을 바꿔도 저장되지 않아요.

**코드: 트랜잭션 없이 두 번 찾기**

```java src=Ch02LayersTest#no-tx
Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
Station second = stations.findById(new StationId("A", "S1")).orElseThrow();
```

**코드: 하나의 업무는 서비스 메서드에서 묶어요**

```java
@Service
class StationService {
    private final StationRepository stations;
    StationService(StationRepository stations) { this.stations = stations; }

    @Transactional                                   // 업무의 경계는 서비스가 정해요
    public void rename(StationId id, String newName) {
        stations.findById(id).orElseThrow().rename(newName);
    }
}
```

**정확히 말하면** 서비스가 먼저 트랜잭션을 열면 저장소 메서드는 새로 열지 않고 **이미 열린 트랜잭션에 참여**해요.

> [!quote]- 실행 기록 원본: 트랜잭션 없이 두 번 찾은 SQL
> ```text out=02-no-tx
> first == second  false
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
>  4  [connection 반납]
>  5  [connection 획득]
>  6  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  7  [commit]
>  8  [connection 반납]
> 
> first의 이름을 바꾼 뒤 DB의 이름 = 가람역
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 서비스에 트랜잭션이 없는데 여러 저장소 호출을 하나의 작업이라고 생각해요 | 호출마다 커밋돼서 중간에 실패해도 앞의 일은 남아요 | 서비스 메서드에 `@Transactional`을 붙여요 |
| 트랜잭션 안에서 외부 API를 기다려요 | SQL이 없어도 연결을 붙잡아요 | 외부 호출을 트랜잭션 밖으로 빼요([[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]]) |
| `connection-fetch: lazy`로 연결 부족을 해결하려고 해요 | 첫 SQL **앞의** 대기만 줄어요. 첫 SQL 뒤에 외부 API를 부르면 똑같이 붙잡아요 | 트랜잭션부터 짧게 만들어요 |

### 더 나은 선택

| 고민 | 선택지 | 고르는 기준 |
|---|---|---|
| 저장소를 쓸까, `EntityManager`를 직접 쓸까 | 저장소 | 평범한 조회와 저장 |
| | `EntityManager` | `flush`, `clear`, `refresh`처럼 컨텍스트를 직접 다뤄야 할 때 |
| 연결을 미리 빌릴까, 늦게 빌릴까 | 기본값(미리) | 트랜잭션이 짧고 항상 SQL을 보낼 때 |
| | `connection-fetch: lazy` | SQL 없이 끝나는 트랜잭션이 많고, 풀이 부족한 원인으로 **측정된** 때 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 트랜잭션 없이 두 번 찾는 실험을 `tx.executeWithoutResult`로 감싸면 연결 획득, 커밋 횟수와 `first == second`가 어떻게 바뀔까요? [[JPA_연습문제#^ex-02|연습문제 02]] · [[JPA_연습문제_해설#^sol-02|해설 02]]

**면접 질문**: "인터페이스만 만들었는데 Spring Data JPA 저장소가 동작하는 이유는 무엇인가요?"
- 꼬리 질문: `EntityManager`는 스레드에 안전하지 않은데 필드로 주입받아 써도 되는 이유는요?
- 꼬리 질문: 트랜잭션 안에서 오래 걸리는 외부 호출을 하면 왜 위험한가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-02|면접 질문 02]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 저장소 인터페이스 뒤에는 프록시와 `SimpleJpaRepository`가 있어요.
2. 연결은 엔티티가 아니라 트랜잭션이 빌리고 돌려줘요.
3. 서비스에 트랜잭션이 없으면 저장소 메서드마다 트랜잭션과 영속성 컨텍스트가 따로 생겨요.

**다음 장으로 넘어갈 기준**: 첫 그림을 가리고 `findById`가 거치는 참여자를 순서대로 말할 수 있으면 돼요.

### 출처

- 저장소 기본 메서드의 트랜잭션 설정: [Spring Data JPA 4.1 Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html), 소스 `SimpleJpaRepository`(4.1.3)로 교차 확인
- 연결을 늦게 빌리는 설정: `spring.datasource.connection-fetch`, spring-boot-jdbc 4.1.3의 설정 메타데이터(기본값 `eager`)로 확인
- 트랜잭션에 묶인 `EntityManager` 프록시: [Spring Framework JPA 지원 문서](https://docs.spring.io/spring-framework/reference/7.0/data-access/orm/jpa.html)
- 직접 실행: `Ch02LayersTest`, `Ch02LazyConnectionTest`. 호출 스택은 Hibernate 7.4.15와 Spring Data JPA 4.1.3의 것이라 다른 버전에서는 클래스 이름이 다를 수 있어요

---

## 03장. 로그 한 줄로 어디까지 알 수 있을까? ^jpa-03

### 먼저 답부터

**Hibernate의 SQL 로그는 "이런 문장을 실행하려고 했다"까지만 말해 줘요.**

![[jpa-03-1_로그_한_줄이_말하는_것.svg]]

- 커밋한 실행과 롤백한 실행의 SQL 로그는 **똑같아요.**
- 도구마다 **세는 대상**이 달라서 숫자도 달라요.
- 알고 싶은 것을 먼저 정하고, 거기에 맞는 도구를 골라요.

### 어떤 일이 있었나요

> `update station set name_ko=? ...`가 로그에 찍혔어요. 저장된 걸까요? 이 로그 한 줄이 말해 주는 것과 말해 주지 않는 것을 나눠 볼 수 있나요?

이 장을 마치면 실습 프로젝트를 직접 실행하고, "커밋됐다면 저장됐다"는 결론([[JPA-1부_코드_두_줄에서_시작하기#^jpa-00|00장]])을 스스로 확인할 수 있어요.

먼저 알면 좋은 것: 명령어를 입력하는 법. 준비물은 **JDK 21**과, DB를 상자째로 띄워 주는 **Docker**예요. MySQL을 따로 설치하지 않아도 돼요.

### 실습을 먼저 돌려 봐요

```bash
cd _실습
java JoinCheck.java                     # [5, 4, 3, 2500, 2200, 300]이 나오면 돼요
docker version                          # Docker가 켜져 있는지 확인
./gradlew :core:test --tests '*Ch00*'   # 00장의 실험. 처음에는 몇 분 걸려요
```

마지막 명령이 성공하면 `기록/mysql/00-A1.txt`가 새로 쓰여요. 00장에서 접혀 있던 실행 기록이 바로 이 파일이에요. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 쓰고, PostgreSQL로 돌리려면 끝에 `-Pdb=postgres`를 붙여요. 다른 명령은 [[JPA_실습_안내|실습 안내]]에 있어요.

| 준비 단계 | 누가 하나 | 확인하는 법 |
|---|---|---|
| 일회용 DB 띄우기 | Testcontainers | 테스트 중에 `docker ps`를 치면 보여요 |
| 표 만들기(스키마) | Flyway가 `db/migration`의 SQL을 실행 | `flyway_schema_history` 표가 생겨요 |
| 매핑과 표가 맞는지 검사 | Hibernate의 `ddl-auto: validate` | 열 이름이 틀리면 시작할 때 실패해요([[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]]) |
| 기준 데이터 넣기(시드) | 테스트가 실험마다 `db/seed`의 SQL을 실행 | 앞 실험의 결과가 남지 않아요 |
| 업무 코드 실행과 관찰 | 테스트 본문 | `기록/` 폴더의 파일 |
| 검증 | 새 트랜잭션의 JDBC 조회 | 업무 SQL 집계에서 빼고 세요 |

**정확히 말하면** `ddl-auto`는 Hibernate가 표를 어떻게 다룰지 정하는 설정이에요. `create`나 `update`로 두면 표를 만들거나 고치는데, 우리는 `validate`로 **검사만** 시켜요. 표에는 `CHECK` 제약처럼 엔티티에 적지 않은 규칙도 있어서, 표를 정하는 쪽을 하나로 두는 편이 안전해요.

### 눈으로 따라가기: 커밋과 롤백은 SQL 로그에 없어요

이름을 바꾸고 `flush`한 다음, 한 번은 커밋하고 한 번은 롤백했어요.

**코드: Hibernate의 SQL 로그를 켜는 설정**

```yaml
logging:
  level:
    org.hibernate.SQL: debug              # 실행하려는 SQL
    org.hibernate.orm.jdbc.bind: trace    # ? 자리에 들어간 값
```

#### 실행 직전: 로그 두 묶음에서 롤백한 쪽을 찾을 수 있을까요?

`SELECT` 한 줄, `UPDATE` 한 줄, 바인딩된 값이 찍혀요. 무엇이 달라야 롤백한 쪽을 알 수 있을까요?

#### 실행 직후: 로그만으로는 찾을 수 없어요

| | 커밋한 실행 | 롤백한 실행 |
|---|---|---|
| `SELECT` 로그 | 같음 | 같음 |
| `UPDATE` 로그 | 같음 | 같음 |
| 바인딩된 이름 | 저장될 이름 | 취소될 이름 |
| 커밋이나 롤백 | **적혀 있지 않음** | **적혀 있지 않음** |

바인딩 로그에는 실제 값이 그대로 찍혀요. 이메일이나 전화번호도 마찬가지라서 **운영에서는 켜 두지 마세요.**

> [!quote]- 실행 기록 원본: 커밋한 실행과 롤백한 실행의 로그
> ```text out=03-log
> --- 커밋한 실행 ---
> DEBUG org.hibernate.SQL            select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko from station s1_0 where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [A]
> DEBUG org.hibernate.SQL            update station set name_ko=? where station_id=? and tenant_id=?
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [저장될 이름]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (3:VARCHAR) <- [A]
> 
> --- 롤백한 실행 ---
> DEBUG org.hibernate.SQL            select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko from station s1_0 where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [A]
> DEBUG org.hibernate.SQL            update station set name_ko=? where station_id=? and tenant_id=?
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [취소될 이름]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (3:VARCHAR) <- [A]
> ```

### 도구마다 서 있는 자리가 달라서 숫자도 달라요

![[jpa-03-2_자리마다_다른_숫자.svg]]

위쪽 도구는 "어떤 엔티티 때문에"를, 아래쪽 도구는 "실제로 무엇이 도착했는지"를 알려 줘요. JDBC가 `executeBatch`를 한 번 불렀는데 MySQL이 `INSERT`를 세 개 받은 것은, 드라이버의 기본 설정이 묶음을 풀어 하나씩 보내기 때문이에요. 한 문장으로 합치는 설정은 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]]에서 켜 봐요.

**코드: 대여소 세 개를 묶어서 저장해요**

```java src=Ch03ObserveTest#batch
tx.executeWithoutResult(status -> {
    // INSERT를 묶어 보내라고 해요 (28장)
    em.unwrap(Session.class).setJdbcBatchSize(10);
    for (int i = 1; i <= 3; i++) {
        em.persist(new Station(new StationId("A", "T" + i), "임시 " + i));
    }
});
```

| 도구 | 무엇을 세나 | 이번 실험 | 알 수 없는 것 |
|---|---|---:|---|
| Hibernate 통계 `getEntityInsertCount` | 저장한 엔티티 수 | 3 | SQL 모양 |
| Hibernate 통계 `getPrepareStatementCount` | 준비한 JDBC 문장 수 | 1 | 실행 횟수, 바뀐 행 |
| `StatementInspector` | 준비 직전의 SQL 문자열을 한 번씩 받아요 | (재지 않음) | 바인딩 값, 결과 |
| JDBC 관측(`JdbcSpy`) | `execute`를 부른 횟수, 행 수, 커밋과 롤백 | 1 | 드라이버가 실제로 몇 번 전송했는지 |
| MySQL general log | 서버가 받은 문장 수 | 3 | 어느 자바 코드가 보냈는지 |

**정확히 말하면** 이 책은 주로 JDBC 자리에서 봐요. 커밋과 롤백, 행 수가 처음으로 보이는 자리이기 때문이에요. `JdbcSpy`는 `DataSource`를 감싸서 JDBC 호출을 순서대로 적는 이 책의 작은 도구예요. 실무에서는 같은 자리에 datasource-proxy나 p6spy 같은 라이브러리를 쓰기도 해요.

> [!quote]- 실행 기록 원본: 같은 저장을 다섯 자리에서 센 숫자
> ```text out=03-counters
> persist 호출                         3번
> 엔티티 INSERT 수 (Statistics)        3
> 준비한 문장 수 (Statistics)          1
> JDBC 실행 횟수 (JdbcSpy)             1
> DB가 받은 INSERT 문 (general log)    3
> 
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 묶음 3건  → 바뀐 행 3
>  2  [commit]
> ```

### 관찰하려고 한 일이 결과에 섞여요

![[jpa-03-3_확인용_SQL이_섞이면.svg]]

업무 조회는 두 번 모두 1번이에요. N+1을 재는 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21|21장]]에서 이런 실수를 하면 원인을 엉뚱한 데서 찾게 돼요. 그래서 실습의 `SqlTrace.verify(...)`는 검증용 SQL에 표시를 달아 집계에서 빼요.

**코드: 그냥 던진 확인과 표시한 확인**

```java src=Ch03ObserveTest#verify
em.find(Station.class, new StationId("A", "S1"));   // 업무 SQL 1번
// 내가 확인하려고 던진 SQL
jdbc.queryForObject("select count(*) from station", Integer.class);
long mixed = SqlTrace.sqlCount();

em.find(Station.class, new StationId("A", "S1"));
SqlTrace.verify(() ->
        jdbc.queryForObject("select count(*) from station", Integer.class));
long separated = SqlTrace.sqlCount();
```

**정확히 말하면** 관찰은 숫자만 더하는 것이 아니라 **결과를 바꾸기도** 해요. 디버거로 엔티티를 펼치거나 `toString`에 연관 필드를 넣으면 `SELECT`가 나가고([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]), 조회 자체가 `flush`를 일으키기도 해요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]).

> [!quote]- 실행 기록 원본: 섞어서 센 횟수와 검증을 뺀 횟수
> ```text out=03-verify
> 섞어서 셈     2번
> 검증을 뺌     1번
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `UPDATE` 로그를 보고 저장됐다고 판단해요 | 롤백한 실행의 로그도 똑같아요 | 새 트랜잭션에서 읽어요 |
| 확인하려고 던진 SQL까지 함께 세요 | 업무 쿼리가 늘어난 것처럼 보여요 | 확인용 SQL은 표시하고 빼요 |
| SQL 시점을 보는 도중에 엔티티를 펼치거나 더 조회해요 | 보려는 행동이 `SELECT`와 `flush`를 일으켜요 | 기록만 남기고, 끝난 뒤에 봐요 |
| 운영에서 바인딩 로그를 켜 둬요 | 개인정보가 로그에 남고, 로그가 많아져 느려져요 | 느린 쿼리만 남기고, 의심되는 요청은 테스트로 재현해요 |

### 더 나은 선택

| 알고 싶은 것 | 볼 도구 |
|---|---|
| 이 코드가 어떤 SQL을 만들지 | Hibernate SQL 로그 |
| 저장이 확정됐는지 | 새 트랜잭션의 조회 |
| 쿼리가 몇 번 실행됐는지 | JDBC 관측 도구, 또는 배치가 아닐 때 `getPrepareStatementCount` |
| 왜 느린지 | DB의 `EXPLAIN ANALYZE`, 슬로 쿼리 로그 |
| 연결이 부족한지 | HikariCP의 활성 연결 수와 대기 수 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `Ch00RenameTest`에서 `save` 없이 커밋하는 실험(A1)을 실행한 다음, 이름을 여러분이 정한 값으로 바꿔 다시 실행하고 기록 파일이 바뀌는지 확인해 보세요. 그리고 로그만 보고 알 수 있는 사실과 알 수 없는 사실을 나눠 보세요. [[JPA_연습문제#^ex-03|연습문제 03]] · [[JPA_연습문제_해설#^sol-03|해설 03]]

**면접 질문**: "운영에서 '저장이 안 돼요'라는 신고가 왔는데 `UPDATE` 로그는 있어요. 어떻게 확인하시겠어요?"
- 꼬리 질문: Hibernate 통계의 문장 수와 DB가 받은 문장 수가 다를 수 있는 이유는요?
- 꼬리 질문: 운영에서 바인딩 로그를 켜 두면 무엇이 문제인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-03|면접 질문 03]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. SQL 로그는 실행 시도를 보여 줄 뿐, 커밋을 보여 주지 않아요.
2. 도구마다 세는 대상이 달라서 숫자가 다를 수 있어요.
3. 검증용 SQL은 업무 SQL과 나눠서 세요.

**다음 장으로 넘어갈 기준**: 여러분의 컴퓨터에서 `Ch00RenameTest`가 통과하고, "저장됐다"는 사실을 어떤 증거로 확인할지 말할 수 있으면 1부를 마쳐도 돼요.

### 출처

- Hibernate 통계가 세는 값: [Statistics API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html)의 `getEntityInsertCount`, `getPrepareStatementCount`
- `StatementInspector`가 끼어드는 자리: [StatementInspector API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html)
- Testcontainers와 Spring Boot: [Spring Boot 4.1 Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html)
- 직접 실행: `Ch03ObserveTest` 3개 테스트. general log 비교는 MySQL에서만 했어요

---

[[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태|2부. 객체의 생명주기와 트랜잭션 안의 상태]]
