---
tags: [spring, database]
---
# 6부. 로딩과 N+1과 페이지네이션 ^part-6

이전: [[JPA-5부_조회를_설계하는_도구|5부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-7부_쓰기_경계와_동시성|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 화면은 잘 나오는데 느려요. 로그를 켜 보니 목록 하나에 쿼리가 수십 번이에요. 6부에서는 **쿼리가 언제, 왜, 몇 번 나가는지** 예측하고, 고치는 방법들을 같은 조건에서 재서 비교해요. 마지막에는 "결제 내역까지 보여 주면서 두 건씩" 나누는 문제를 풀어요.
>
> 먼저 알아야 할 것: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]의 1차 캐시, [[JPA-5부_조회를_설계하는_도구#^jpa-16|16장]]의 JPQL 조인

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] | 필드 하나를 읽었는데 왜 SELECT가 나갈까? | 어떤 코드가 추가 조회를 부르는지 가려내요 |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]] | 대여가 네 건이면 항상 쿼리 다섯 번일까? | 쿼리 수를 계산하고 재서 확인해요 |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] | 쿼리 한 번이 언제 더 비쌀까? | 연관을 읽는 방법을 행과 칸으로 비교해요 |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] | 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? | 빠지거나 겹치지 않는 페이지를 만들어요 |

---

## 20장. 필드 하나를 읽었는데 왜 SELECT가 나갈까? ^jpa-20

### 먼저 답부터

**`getStation()`이 돌려준 것은 대여소가 아니라, 필요해지면 그때 읽어 오는 대역이에요.**

![[jpa-20-1_번호만_아는_대역.svg]]

- 연관을 꺼내는 것은 공짜예요. **번호가 아닌 것을 물을 때** 읽어요.
- `LAZY`는 표준에서 **힌트**예요. 정말 미뤄졌는지는 나간 SQL로 확인해요.
- `EAGER`는 읽는 **시점**만 약속해요. JPQL에서는 쿼리가 하나씩 더 나가요.

### 어떤 일이 있었나요

> `rental.getStation().getNameKo()`. 자바 코드로는 필드를 두 번 읽었을 뿐이에요. 그런데 로그에는 **`select … from station`이 새로** 찍혔어요. 저장소를 부른 적이 없는데요.

이 장을 마치면 코드 한 줄을 보고 추가 `SELECT`가 나갈지 말할 수 있고, 관찰하려다가 쿼리를 만드는 실수를 피할 수 있어요.

먼저 알면 좋은 것: 1차 캐시([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]]), 단건 연관의 외래키([[JPA-4부_관계의_주인과_변경_전파#^jpa-12|12장]])

### 눈으로 따라가기: 이름을 물은 줄에서 읽어요

이 대역을 **프록시(proxy)라고** 불러요. 필요할 때까지 미루는 것은 **지연 로딩(lazy loading)이에요**.

호텔의 프런트 직원과 비슷해요. 방 번호는 바로 알려 주지만, 방 안의 물건을 물으면 올라가서 확인하고 와요. 다른 점도 있어요. 프록시는 **세션이 닫힌 뒤에 물으면 예외를 던져요.**

#### 실행 직전: 두 번째 `SELECT`는 어느 줄일까요?

`find`에서 한 번 나가는 것은 확실해요. 그다음은 어느 줄일까요? `station.getClass()`는 무엇을 찍을까요?

**코드: 대여소에 차례로 묻기**

```java
Rental rental = em.find(Rental.class, new RentalId("A", "R01"));
Station station = rental.getStation();   // 꺼내기만 해요
station.getId();                         // 번호를 물어요
station.getNameKo();                     // 이름을 물어요
station.getNameKo();                     // 한 번 더 물어요
```

#### 실행 직후: 이름을 처음 물은 줄에서 한 번이에요

![[jpa-20-2_네_번_물었어요.svg]]

번호는 `rental.station_id`에 이미 있어서 물으러 갈 필요가 없어요. 모르는 것을 물어 DB에서 읽어 오는 순간을 **초기화(initialize)라고** 해요. 한 번 초기화되면 계속 써요.

**정확히 말하면** 받은 객체의 클래스는 `Station`이 아니라 `Station$HibernateProxy`예요. Hibernate가 실행 중에 `Station`을 **상속한 하위 클래스**를 만들어 끼워 넣었어요. `Station` 타입 변수에 들어가야 하니까요. 엔티티 클래스를 `final`로 만들지 말라고 한 이유([[JPA-3부_정확한_엔티티와_키_설계#^jpa-08|08장]])예요.

> [!quote]- 실행 기록 원본: 네 번 물었을 때의 SQL
> ```text out=20-proxy
> 꺼내기만       SELECT 1번, 읽었나 false
>    클래스는      Station$HibernateProxy
> 식별자 A/S1   SELECT 1번
> 이름 가람역    SELECT 2번, 읽었나 true
> 한 번 더 가람역 SELECT 2번
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R01 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
> ```

### 컬렉션은 개수만 물어도 전부 읽어요

결제 시도 목록(`@OneToMany`)에는 프록시 대신 Hibernate가 만든 **목록 객체**가 들어 있어요. "아직 안 읽음" 표시가 붙은 목록이에요.

![[jpa-20-3_하나와_전부.svg]]

단건 연관은 **가리키는 대상 하나**를, 컬렉션은 **주인 하나에 속한 전부**를 읽어요. 이 차이가 다음 장의 계산식이 돼요.

개수만 필요하면 `count` 쿼리나 Hibernate의 도구를 써요.

**코드: 일부러 읽기, 읽지 않고 세기, 읽었는지 확인하기**

```java src=Ch20LazyTest#initialize
Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
Hibernate.initialize(rental.getStation());   // 의도를 드러내며 읽기
int count = Hibernate.size(attemptsOf(rental));   // 컬렉션을 읽지 않고 개수만
boolean loaded = emf.getPersistenceUnitUtil().isLoaded(rental, "attempts");
```

`Hibernate.size()`는 `count`만 보냈고 목록은 그대로 안 읽은 상태였어요. `Hibernate.initialize()`는 "여기서 일부러 읽어요"라는 뜻이 드러나요. `rental.getStation().getNameKo();`처럼 결과를 버리는 줄로도 읽히지만, 누군가 **필요 없는 줄인 줄 알고 지워요.**

> [!quote]- 실행 기록 원본: 목록을 꺼낼 때와 `size()`를 부를 때
> ```text out=20-collection
> 꺼내기만        SELECT 1번
> size() = 3      SELECT 2번
> 끝까지 순회 2000원 SELECT 2번
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 3
>  3  [commit]
> ```
>
> **`Hibernate.initialize`와 `Hibernate.size`**
>
> ```text out=20-initialize
> 개수 3, 컬렉션을 읽었나 false
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  select count(attempt_id) from payment_attempt where rental_id=? and tenant_id=?
>       바인딩 R02 | A  → 읽은 행 1
> ```

### 세션이 끝나면 물어볼 곳이 없어요

![[jpa-20-4_세션이_닫힌_뒤.svg]]

**코드: 트랜잭션이 끝난 뒤에 묻기**

```java
Rental rental = tx.execute(status -> em.find(Rental.class, new RentalId("A", "R02")));   // 트랜잭션과 세션이 끝났어요
rental.getStation().getId();         // 괜찮아요
rental.getStation().getNameKo();     // 예외
rental.getAttempts().size();         // 예외
```

이름과 목록은 DB에 다녀와야 하는데 세션이 없어서 `LazyInitializationException`이 나요. 이 예외는 **버그의 위치가 아니라 증상의 위치**를 알려 줘요. 고칠 곳은 이 줄이 아니라, 트랜잭션 안에서 필요한 것을 다 읽지 않은 조회예요.

> [!warning] 예외만 없애는 설정
> `hibernate.enable_lazy_load_no_trans=true`를 켜면 예외가 사라져요. 닫힌 뒤에 물을 때마다 임시 세션을 새로 열어서 읽기 때문이에요. 대여를 읽은 시점과 대여소를 읽은 시점의 데이터가 서로 다를 수 있고, 쿼리도 끝없이 늘어요. Hibernate 문서도 안전하지 않은 설정이라고 적었어요. 요청이 끝날 때까지 세션을 열어 두는 OSIV는 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29|29장]]에서 따로 재 봐요.

> [!quote]- 실행 기록 원본: 닫힌 뒤의 응답과 예외 문장
> ```text out=20-closed
> 대여 번호  A/R02
> 대여소 번호 A/S1
> 대여소 이름 LazyInitializationException: Could not initialize proxy [pebble.station.Station#A/S1] - no session
> 결제 건수   LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R02' (no session)
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  [commit]
> ```

### 보려고 한 행동이 쿼리를 만들어요

**코드: 컬렉션을 문자열에 붙이면**

```java src=Ch20LazyTest#observer-line
text = "결제 " + rental.getAttempts();   // 문자열로 바꾸며 전부 읽어요
```

이 한 줄에서 `SELECT`가 한 번 나갔어요. 로그 한 줄, `toString`에 넣은 연관 필드, IDE 디버거에서 변수를 펼친 것이 모두 같은 일을 해요. 디버거로 멈춰서 "이미 읽혀 있네"라고 확인했다면, **확인하면서 읽은 것**일 수 있어요.

| 확인하는 방법 | 어디 것인가 | 쿼리를 만들까 |
|---|---|---|
| `PersistenceUnitUtil.isLoaded(rental, "attempts")` | 표준 | 아니요 |
| `Hibernate.isInitialized(rental.getStation())` | Hibernate | 아니요 |
| 이 책의 `SqlTrace`, 나간 SQL의 수 | 실습 도구 | 아니요 |
| `System.out.println(rental.getAttempts())`, 디버거에서 펼치기 | | **예** |

그래서 엔티티의 `toString`에는 연관을 넣지 않아요. 번호와 기본 속성만으로 충분해요.

> [!quote]- 실행 기록 원본: 세 가지 확인 방법의 추가 `SELECT`
> ```java src=Ch20LazyTest#observer
> Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
> long before = SqlTrace.count("select");
> // 클래스 이름만
> String text = "대여 " + rental.getAttempts().getClass().getSimpleName();
> before = SqlTrace.count("select");
> text = "결제 " + rental.getAttempts();   // 문자열로 바꾸며 전부 읽어요
> ```
>
> **결과**
>
> ```text out=20-observer
> 클래스 이름만 찍기        추가 SELECT 0번
> 컬렉션을 문자열에 붙이기  추가 SELECT 1번
> isLoaded로 확인하기       추가 SELECT 0번 (읽었나 false)
> ```

### 필드를 직접 읽으면 조용히 틀려요

프록시는 **메서드 호출**을 가로채요. 메서드를 거치지 않으면 끼어들 틈이 없어요.

![[jpa-20-5_껍데기와_원본.svg]]

**코드: 이름이 같은지 비교하는 두 방법**

```java src=Ch20ProxyTest#peek-direct
// 상대의 필드를 직접 읽어요
boolean hasSameName(Dock other) {
    return name.equals(other.name);
}
boolean hasSameNameSafely(Dock other) { return name.equals(other.getName()); }
```

이름이 같은 두 곳인데 `hasSameName`은 `false`였어요. 상대의 필드를 직접 읽었기 때문이에요. **예외도 `SELECT`도 없어요.** `equals`를 만들 때 자주 하는 실수예요. `final` 메서드도 하위 클래스가 재정의할 수 없어서 `null`을 돌려줘요.

그래서 엔티티 안에서도 **상대 객체의 값은 게터로 읽어요**(`other.getName()`). 클래스를 비교해야 하면 `getClass()` 대신 `Hibernate.getClass(o)`를, 진짜 객체가 꼭 필요하면 `Hibernate.unproxy`를 써요.

> [!quote]- 실행 기록 원본: 프록시에 여섯 가지 방법으로 물은 결과
> ```java src=Ch20ProxyTest#peek
> @Entity(name = "Dock") static class Dock {
>     @Id Long id;
>     String name;   // 같은 패키지에서 바로 읽을 수 있어요
>     Dock() {}
>     Dock(Long id, String name) { this.id = id; this.name = name; }
>     String getName() { return name; }
>     // final이라 하위 클래스가 가로챌 수 없어요
>     final String getNameFinal() {
>         return name;
>     }
>     // 상대의 필드를 직접 읽어요
>     boolean hasSameName(Dock other) {
>         return name.equals(other.name);
>     }
>     boolean hasSameNameSafely(Dock other) { return name.equals(other.getName()); }
> }
> ```
>
> **결과**
>
> ```text out=20-field
> 필드 직접 읽기         null
> final 메서드           null
> hasSameName            false
> hasSameNameSafely      true
> 읽은 뒤 필드 직접 읽기 null (읽었나 true)
> unproxy로 꺼낸 원본    정문
> ```

### `LAZY`라고 적어도 미뤄지지 않을 때가 있어요

| | 표준(Jakarta Persistence 3.2) | Hibernate 7.4 |
|---|---|---|
| `EAGER` | 반드시 함께 읽어야 해요 | 따르지만 **어떻게** 읽는지는 상황마다 달라요 |
| `LAZY` | **힌트**예요. 미리 읽어도 규칙 위반이 아니에요 | 가능하면 미뤄요 |
| 프록시 | 표준에 없는 말이에요 | 하위 클래스 또는 바이트코드 향상으로 구현해요 |
| 닫힌 뒤 접근 | 결과를 정하지 않았어요 | `LazyInitializationException` |

"`LAZY`라고 적었으니 안 읽었겠지"는 추측이에요. 실제로 미루지 못한 세 경우예요.

| 적은 것 | 왜 못 미루나 |
|---|---|
| 긴 본문에 `@Basic(fetch = LAZY)` | 기본 속성은 프록시로 바꿔 끼울 수 없어요 |
| 가리키는 클래스가 `final` | 하위 클래스를 못 만들어요 |
| 주인이 아닌 쪽의 일대일 | 상대가 있는지 없는지 외래키를 봐야 알아요([[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]]) |

> [!note]- 더 깊이: 이런 곳까지 미루는 바이트코드 향상
> **바이트코드 향상(bytecode enhancement)은** 빌드할 때 Hibernate의 Gradle 플러그인이 엔티티 클래스 파일에 코드를 더 넣는 방법이에요. 필드를 읽는 순간을 엔티티 스스로 알아차려요. 본문을 물었을 때 그 열만 읽었어요.
>
> ```text out=20-lazy-basic
> find 뒤   본문을 읽었나 false, 진짜 클래스인가 true
> 제목 = 브레이크, SELECT 1번
> 본문 = 아주 긴 본문, SELECT 2번
> 
>  1  select m1_0.id,m1_0.title from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select m1_0.body from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```
>
> **연관도 달라져요.** 프록시가 아니라 진짜 클래스이고, 필드를 직접 읽어도 DB에서 읽어 왔어요.
>
> ```text out=20-enhanced-reference
> 클래스 Manual, 읽었나 false, SELECT 1번
> 상대의 필드를 직접 비교 true, SELECT 2번
> 
>  1  select r1_0.id,r1_0.manual_id from Repair r1_0 where r1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select m1_0.id,m1_0.title from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```
>
> | | 프록시(기본) | 바이트코드 향상 |
> |---|---|---|
> | 끼어드는 방법 | 하위 클래스가 메서드를 가로채요 | 엔티티의 코드가 직접 확인해요 |
> | `getClass()` | `Station$HibernateProxy` | `Manual` 그대로 |
> | 필드를 직접 읽으면 | `null` | 향상된 클래스 안에서는 읽어 와요 |
> | 기본 속성 미루기 | 못 해요 | 돼요 |
> | 비용 | 준비할 것이 없어요 | 빌드 설정, 만들어진 코드가 소스와 달라요 |
>
> 돌멩이 서비스는 프록시로 충분해요. 긴 본문은 표를 나누거나 DTO로 빼고 읽어요. 향상은 큰 열이 있는 표를 나눌 수 없을 때 생각해요.

> [!quote]- 실행 기록 원본: 미뤄지지 않은 본문과 `final` 클래스
> ```text out=20-ignored
> @Basic(LAZY) 본문이 있는 엔티티를 find
>  1  select n1_0.id,n1_0.body,n1_0.title from Note n1_0 where n1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  [commit]
> 
> LAZY로 적은 final 클래스 연관: 읽었나 true, 클래스 Trail
>  1  select w1_0.id,w1_0.trail_id from Walk w1_0 where w1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select t1_0.id,t1_0.name from Trail t1_0 where t1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```

### `EAGER`는 한 번에 읽는다는 약속이 아니에요

"그럼 처음부터 다 읽으면 되지 않나요?" `EAGER`는 `@ManyToOne`의 **기본값**이에요. 대여소를 쓰지 않는 코드로 `find`와 JPQL을 실행했어요.

![[jpa-20-6_EAGER의_두_얼굴.svg]]

`EAGER`는 "돌려주기 전에 다 읽어라"일 뿐이에요. JPQL은 적힌 `from`을 먼저 그대로 실행하고, 약속을 지키려고 나머지를 **하나씩** 읽어요.

JPQL 문장 안에서는 `EAGER`를 끌 방법이 없어요(EntityGraph로 바꾸는 방법은 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22|22장]]). 반대로 `LAZY`로 두고 필요한 화면에서만 함께 읽는 것은 쉬워요. 그래서 **모든 연관은 `LAZY`로 적고, 필요한 조회에서만 함께 읽어요.**

> [!quote]- 실행 기록 원본: `find`와 JPQL의 SQL
> ```text out=20-eager
> find 한 번
>  1  select et1_0.id,d1_0.id,d1_0.name
>       from EagerTrip et1_0
>       left join Dock d1_0 on d1_0.id=et1_0.dock_id
>       where et1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  [commit]
> 
> JPQL 한 번 (대여 4건, 대여소 3곳)
>  1  select et1_0.id,et1_0.dock_id from EagerTrip et1_0 order by et1_0.id
>       → 읽은 행 4
>  2  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 2  → 읽은 행 1
>  4  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 3  → 읽은 행 1
>  5  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 롬복 `@ToString`, `@Data`를 엔티티에 붙여요 | 로그 한 줄이 쿼리 수십 번이 되고, 서로를 가리키는 두 엔티티는 끝없이 서로를 불러 `StackOverflowError`가 나요 | 번호와 기본 속성만 담은 `toString`을 직접 써요 |
| 예외가 나면 `EAGER`로 바꿔요 | 그 엔티티를 읽는 **모든** 조회에 쿼리가 붙어요 | 그 화면의 조회에서만 함께 읽어요 |
| `rental.getStation() != null`로 대여소가 DB에 있는지 확인해요 | 외래키 값만 있으면 프록시는 만들어져요. 제약이 없는 오래된 표에서는 이름을 물을 때 비로소 `EntityNotFoundException`을 만나요 | 외래키 제약을 두거나 존재를 직접 조회해요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 번호만 필요하다 | 프록시의 `getId()` 또는 기본 필드 `stationId`. 쿼리가 없어요 |
| 이 화면에서는 이름도 필요하다 | 그 조회에서 fetch join 또는 DTO([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]]) |
| 개수만 필요하다 | `count` 쿼리 |
| 읽혔는지 확인한다 | `isLoaded`, `isInitialized` |
| 큰 열을 미룬다 | DTO, 표 분리, 그다음이 바이트코드 향상 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: "보려고 한 행동이 쿼리를 만들어요" 실험의 `rental.getAttempts()`를 `rental.getStation()`으로 바꾸면 문자열에 붙일 때 `SELECT`가 나갈까요? `Station`에는 `toString`을 만들지 않았어요. 예상하고 실행해 보세요. [[JPA_연습문제#^ex-20|연습문제 20]] · [[JPA_연습문제_해설#^sol-20|해설 20]]

**면접 질문**: "지연 로딩은 어떻게 동작하나요?"
- 꼬리 질문: 프록시의 `getId()`는 왜 쿼리를 만들지 않나요? 항상 그런가요?
- 꼬리 질문: `LazyInitializationException`을 만나면 어떻게 고치시겠어요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-20|면접 질문 20]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 연관을 꺼내는 것은 공짜이고, 번호가 아닌 것을 묻거나 컬렉션을 들여다보면 그때 읽어요.
2. `LAZY`는 표준에서 힌트라서, 적용됐는지는 `isLoaded`와 나간 SQL로 확인해요.
3. `EAGER`는 읽는 시점만 약속해요. JPQL에서는 쿼리가 하나씩 더 나가요.

**다음 장으로 넘어갈 기준**: 우리 코드의 한 메서드를 골라, 추가 `SELECT`가 나갈 줄에 표시할 수 있으면 돼요.

### 출처

- `LAZY`는 힌트, `EAGER`는 요구: [Jakarta Persistence 3.2 명세 11.1.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14205), 준영속과 지연 로딩은 [3.3.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1982)
- `find`와 쿼리에서 `EAGER`가 다르게 동작하는 이유: [Hibernate 7.4 사용자 안내서 Direct fetching vs. entity queries](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-direct-vs-query)
- 필드 단위 지연 로딩: [Lazy attribute loading](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement-lazy-loading)
- 안전하지 않은 설정: [hibernate.enable_lazy_load_no_trans](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.enable_lazy_load_no_trans)
- 직접 실행: `Ch20LazyTest` 5개, `Ch20ProxyTest` 3개, `EnhancementTest` 3개 테스트를 MySQL과 PostgreSQL에서 실행했어요

---

## 21장. 대여가 네 건이면 항상 쿼리 다섯 번일까? ^jpa-21

### 먼저 답부터

**N은 목록의 행 수가 아니에요. 단건 연관은 서로 다른 대상의 수만큼, 컬렉션은 주인의 수만큼 늘어요.**

![[jpa-21-1_모이는_쪽과_안_모이는_쪽.svg]]

- 같은 네 건이라도 **1번, 2번, 3번, 5번, 7번**이 모두 나올 수 있어요.
- 1차 캐시, 배치 크기, 2차 캐시가 숫자를 바꿔요. **한 번에 하나씩만** 바꿔서 재요.
- 쿼리 수가 줄어도 **읽은 행은 그대로**일 수 있어요. 둘을 함께 봐요.

### 어떤 일이 있었나요

> "N+1은 목록 한 번에 N번이 더 나가는 문제예요. 네 건이면 다섯 번이죠." 면접에서 이렇게 답했더니 물어요. **"대여 네 건이 모두 같은 대여소라면요?"**

이 장을 마치면 코드를 실행하기 전에 쿼리 수를 계산하고, 한 가지 조건만 바꿔 가며 재서 확인할 수 있어요.

먼저 알면 좋은 것: 프록시와 컬렉션이 읽히는 때([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]])

### 눈으로 따라가기: 무엇을 읽느냐로 1, 3, 5, 7번이 돼요

5월 18일(한국 날짜)에 끝난 A 지역의 대여 네 건이에요. R04와 R05는 도서관, R02와 R03은 가람역에서 출발했어요.

```text
쿼리 수 = 목록 1
        + (단건 연관) 아직 안 읽은 서로 다른 대상의 수
        + (컬렉션)   아직 안 읽은 주인의 수
```

#### 실행 직전: 네 실험의 숫자를 적어요

요금만 읽기, 대여소 이름 읽기, 결제 시도 읽기, 둘 다 읽기. 각각 몇 번일까요?

**코드: 목록을 받은 뒤 읽는 것만 바꿔요**

```java src=Ch21CountTest#reads
static void basics(List<Rental> rentals)   { rentals.forEach(Rental::getFeeKrw); }
static void stations(List<Rental> rentals) {
    rentals.forEach(r -> r.getStation().getNameKo());
}
static void attempts(List<Rental> rentals) {
    rentals.forEach(r -> r.getAttempts().forEach(p -> p.getAmountKrw()));
}
```

실험마다 **새 영속성 컨텍스트**에서 시작해요. 앞 실험에서 읽은 대여소가 남아 있으면 숫자가 달라지기 때문이에요. 2차 캐시, 쿼리 캐시, 배치 로딩은 꺼져 있어요(이 프로젝트의 기본값).

#### 실행 직후: 계산식과 같아요

| 실험 | 목록 | 대여소 | 결제 | 쿼리 | 읽은 행 |
|---|---|---|---|---|---|
| C1 요금만 | 1 | 0 | 0 | **1번** | 4 |
| C2 대여소 이름 | 1 | 2 | 0 | **3번** | 6 |
| C3 결제 시도 | 1 | 0 | 4 | **5번** | 9 |
| C4 둘 다 | 1 | 2 | 4 | **7번** | 11 |

**정확히 말하면** 결제가 없는 R05도 조회해요. **없다는 것을 알려면 물어봐야** 하니까요. R04의 대여소를 물을 때는 R05가 이미 읽어 둔 도서관이 **1차 캐시**에 있어서 묻지 않았어요. MySQL과 PostgreSQL에서 숫자가 같았어요.

> [!quote]- 실행 기록 원본: 네 실험의 숫자와 일곱 번 나간 SQL
> ```java src=Ch21CountTest#list
> static final String LIST = """
>         select r
>         from Rental r
>         where r.id.tenantId = :tenant
>           and r.rideState = :closed
>           and r.startedUtc >= :fromUtc
>           and r.startedUtc < :untilUtc
>         order by r.startedUtc desc, r.id.rentalId desc""";
> ```
>
> **네 실험**
>
> ```text out=21-c1-c4
> C1 기본 속성만         목록 1 + 대여소 0 + 결제 0 = 1번, 읽은 행 4
> C2 대여소 이름         목록 1 + 대여소 2 + 결제 0 = 3번, 읽은 행 6
> C3 결제 시도           목록 1 + 대여소 0 + 결제 4 = 5번, 읽은 행 9
> C4 대여소와 결제 시도  목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> ```
>
> **C4에서 나간 SQL**
>
> ```text out=21-seven
> R05 도서관 시도 0건 성공 0원
> R04 도서관 시도 1건 성공 200원
> R03 가람역 시도 1건 성공 1,000원
> R02 가람역 시도 3건 성공 1,000원
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 4
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R05 | A  → 읽은 행 0
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R04 | A  → 읽은 행 1
>  5  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R03 | A  → 읽은 행 1
>  6  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  7  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 3
>  8  [commit]
> ```

### 대여소의 수만 바꾸면 쿼리 수가 달라져요

![[jpa-21-2_대여소의_수만_바꿔요.svg]]

개발 DB에는 대여소가 세 곳뿐이라 문제가 없다가, 대여소가 수백 곳인 **운영에서 느려지는 이유**이기도 해요.

> [!quote]- 실행 기록 원본: 대여소 한 곳, 두 곳, 네 곳
> ```text out=21-targets
> 대여 4건, 대여소 1곳: 목록 1 + 대여소 1 + 결제 0 = 2번, 읽은 행 5
> 대여 4건, 대여소 2곳: 목록 1 + 대여소 2 + 결제 0 = 3번, 읽은 행 6
> 대여 4건, 대여소 4곳: 목록 1 + 대여소 4 + 결제 0 = 5번, 읽은 행 8
> ```

### 배치 크기는 왕복을 줄이고 행은 줄이지 않아요

대여소와 결제를 모두 읽는 경우를 기준으로, 조건을 하나씩만 바꿨어요.

| 바꾼 조건 | 대여소 | 결제 | 쿼리 | 읽은 행 | 이유 |
|---|---|---|---|---|---|
| 기준 | 2 | 4 | **7번** | 11 | |
| 대여소를 먼저 읽어 둠 | **0** | 4 | **5번** | 9 | 1차 캐시에 이미 있어요 |
| 같은 컨텍스트에서 두 번째 | **0** | **0** | **1번** | 4 | 연관이 이미 초기화됐어요. **목록은 다시 나가요** |
| 배치 크기 2 | 1 | **2** | **4번** | **11** | 주인 네 건을 두 건씩 묶었어요 |
| 배치 크기 10 | 1 | **1** | **3번** | **11** | 한 번에 다 묶였어요 |
| 서브셀렉트 | 2 | **1** | **4번** | **11** | 컬렉션에만 적용돼요 |

배치와 서브셀렉트가 줄인 것은 왕복 횟수이지 데이터의 양이 아니에요. 두 방법의 SQL은 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22|22장]]에서 봐요.

> [!quote]- 실행 기록 원본: 조건을 하나씩 바꾼 결과
> ```java src=Ch21CountTest#both
> prepare.accept(em.unwrap(Session.class));     // 조건 하나만 바꿔요
> List<Rental> rentals = list();
> stations(rentals);
> attempts(rentals);
> ```
>
> **결과**
>
> ```text out=21-controls
> 기준(하나씩)                  목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> 대여소를 먼저 읽어 둠         목록 1 + 대여소 0 + 결제 4 = 5번, 읽은 행 9
> 같은 컨텍스트에서 두 번째로   목록 1 + 대여소 0 + 결제 0 = 1번, 읽은 행 4
> 배치 크기 2                   목록 1 + 대여소 1 + 결제 2 = 4번, 읽은 행 11
> 배치 크기 10                  목록 1 + 대여소 1 + 결제 1 = 3번, 읽은 행 11
> 서브셀렉트                    목록 1 + 대여소 2 + 결제 1 = 4번, 읽은 행 11
> ```

### 2차 캐시는 다른 프로그램이 바꾼 값을 몰라요

1차 캐시는 트랜잭션과 함께 사라져요. **2차 캐시**는 여러 세션이 함께 쓰는 별도의 저장소예요. 자주 읽고 거의 바뀌지 않는 대여소에만 켰더니 두 번째 요청의 대여소 조회가 2번에서 0번이 됐어요. 그사이 다른 프로그램이 DB를 직접 고쳤어요.

![[jpa-21-3_캐시가_모르는_것.svg]]

캐시는 "지금 DB의 값"이라는 약속을 하나 내놓아야 해요. 그래서 N+1을 고치는 **첫 번째 방법이 되지 않아요.** 언제 쓰는지는 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29|29장]]에서 봐요.

> [!quote]- 실행 기록 원본: 2차 캐시를 켠 엔티티와 결과
> ```java src=Ch21CacheTest#cached
> @Entity(name = "Stop") @Cacheable @Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
> static class Stop {   // 자주 읽고 거의 안 바뀌는 대여소
>     @Id Long id; String name;
>     Stop() {} Stop(Long id, String name) { this.id = id; this.name = name; }
>     String getName() { return name; }
> }
> ```
>
> **결과**
>
> ```text out=21-second-level
> 1번째 요청: 목록 1번 + 대여소 2번
> 2번째 요청: 목록 1번 + 대여소 0번
> 다른 프로그램이 DB에서 '중앙역'으로 바꾼 뒤 읽은 이름: 가람역
> ```

### "쿼리는 한 번"이라는 통계가 N+1을 숨겨요

![[jpa-21-4_서로_다른_숫자.svg]]

Hibernate의 `getQueryExecutionCount()`는 **JPQL이나 Criteria를 실행한 횟수**만 세요. 지연 로딩으로 나간 조회는 빠져요. 전체를 보려면 `getPrepareStatementCount()`나 JDBC 경계의 기록을 써요.

가설과 다른 숫자가 나왔다면 이 순서로 확인하세요.

1. 연관이 정말 `LAZY`인가, 프록시가 만들어졌나([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]])
2. 같은 컨텍스트에서 먼저 읽은 것이 있나
3. `default_batch_fetch_size`나 `@BatchSize`가 켜져 있나
4. 2차 캐시나 쿼리 캐시가 켜져 있나
5. 로그가 배치 문장이나 다른 스레드의 SQL을 빠뜨리지 않나

> [!quote]- 실행 기록 원본: 기록장과 Hibernate 통계
> ```text out=21-statistics
> JDBC 기록장   목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> 준비한 문장   7
> 쿼리 실행     1  (JPQL을 실행한 횟수만 세요)
> 엔티티 추가 조회 2, 컬렉션 추가 조회 4
> 읽은 엔티티   11
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 테스트 데이터가 한 곳만 가리켜요 | 대여 100건이 모두 "테스트 대여소"라면 추가 쿼리가 한 번이에요. 테스트는 통과하고 운영에서 느려요 | **서로 다른 대상**을 넣고 쿼리 수를 확인해요 |
| N+1을 `EAGER`로 고쳐요 | JPQL에서는 쿼리 수가 그대로이거나 늘고, 쓰지 않는 화면까지 느려져요 | 그 조회에서만 함께 읽어요 |
| 서비스 테스트 전체에서 쿼리 수를 세요 | 준비하며 읽은 대여소가 1차 캐시에 남아서 적게 나와요 | 재는 구간 앞에서 `flush`와 `clear`를 하거나 새 트랜잭션을 열어요 |
| 쿼리 수를 줄이는 것만 목표로 삼아요 | 세 번이 한 번보다 빠를 수 있어요 | 다음 장처럼 행 수와 함께 재요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 추가 조회의 원인을 모르겠다 | 기준 실험 하나를 만들고 조건을 하나씩 바꿔요 |
| 고친 것이 되돌아가지 않게 한다 | "이 조회는 SELECT 2번 이하"를 테스트로 남겨요 |
| 대상이 적고 거의 안 바뀐다 | 먼저 읽어 두거나, 근거가 있으면 2차 캐시 |
| 그 밖의 대부분 | 배치 크기 설정을 기본으로, 화면별로 fetch join이나 DTO([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 6월의 대여가 1,000건이고, 대여소는 40곳, 배치 크기는 100이에요. 대여소 이름과 결제 시도를 모두 읽으면 쿼리는 몇 번일까요? 배치를 끄면 몇 번일까요? 계산식을 써서 답하고 실습 코드로 작은 규모에서 확인해 보세요. [[JPA_연습문제#^ex-21|연습문제 21]] · [[JPA_연습문제_해설#^sol-21|해설 21]]

**면접 질문**: "N+1 문제가 무엇인지, N이 정확히 무엇인지 설명해 보세요."
- 꼬리 질문: 대여 네 건이 모두 같은 대여소를 가리키면 쿼리는 몇 번인가요?
- 꼬리 질문: 쿼리가 한 번뿐인데 N+1이 숨어 있을 수 있나요? 무엇을 보고 확인하나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-21|면접 질문 21]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 단건 연관은 서로 다른 대상의 수만큼, 컬렉션은 주인의 수만큼 추가 조회가 나가요.
2. 1차 캐시, 배치 크기, 2차 캐시가 숫자를 바꾸니 한 번에 하나씩만 바꿔서 재요.
3. 쿼리 수가 줄어도 읽은 행이 그대로일 수 있어요. 둘을 함께 봐요.

**다음 장으로 넘어갈 기준**: 목록 화면 하나를 골라 추가 쿼리 수를 계산하고, 실제로 재서 맞으면 돼요. 틀렸다면 숫자를 바꾸는 다섯 가지 가운데 무엇 때문인지 찾으세요.

### 출처

- 배치 로딩과 서브셀렉트: [Hibernate 7.4 사용자 안내서 Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch), [FetchMode.SUBSELECT](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-fetchmode-subselect)
- 2차 캐시: [Hibernate 7.4 사용자 안내서 Entity cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-entity), 표준의 정의는 [Jakarta Persistence 3.2 명세 3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061)
- 직접 실행: `Ch21CountTest` 5개, `Ch21CacheTest` 1개 테스트. 두 DB에서 쿼리 수가 같았어요. 2차 캐시는 Hibernate JCache 연동과 Caffeine으로 확인했어요

---

## 22장. 쿼리 한 번이 언제 더 비쌀까? ^jpa-22

### 먼저 답부터

**쿼리 횟수는 왕복 비용이고, 행과 열은 옮기는 비용이에요. 컬렉션 둘을 한 번에 조인하면 행이 곱해져요.**

![[jpa-22-1_곱하기와_더하기.svg]]

- 비싼지 알려면 **쿼리 수, 행 수, 칸 수**(행 × 열)를 함께 봐요.
- 단건 연관은 조인하고, **컬렉션은 배치로 묶는 것**이 엔티티 조회의 안전한 기본이에요.
- 보여 주기만 할 값은 DTO로 읽어요. 엔티티의 컬렉션은 **전부 읽거나 안 읽거나** 둘 중 하나예요.

### 어떤 일이 있었나요

> N+1을 없애려고 결제와 사진을 모두 fetch join했어요. 쿼리는 41번에서 1번으로 줄었는데 **화면은 더 느려졌어요.** DB가 보낸 행이 820건에서 8,000건으로 늘어 있었어요.

이 장을 마치면 연관을 읽는 일곱 가지 방법을 같은 조건에서 비교하고, 화면에 맞는 것을 고를 수 있어요.

먼저 알면 좋은 것: 쿼리 수 계산식([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21|21장]])

### 눈으로 따라가기: 쿼리가 가장 적은 방법이 가장 많이 옮겼어요

결제가 세 건인 R02는 요금, 시각, 이용자, 대여소 이름이 세 번 반복돼요.

![[jpa-22-2_여섯_행이_네_건으로.svg]]

#### 실행 직전: 가장 적은 것은 무엇일까요?

앞 장처럼 대여 네 건의 대여소 이름과 결제 시도를 모두 읽어요. 쿼리 수, 읽은 행, 읽은 칸에서 1등이 모두 같을까요?

**코드: 연관 둘을 한 번에 조인**

```java src=Ch22FetchTest#ways-join
measure(log, "fetch join 둘           ", em -> bind(em.createQuery(
        "select r from Rental r join fetch r.station left "
                + "join fetch r.attempts " + WHERE, Rental.class))
                .getResultList());
```

**대여소만 조인하고 결제는 배치로**

```java src=Ch22FetchTest#ways-balance
measure(log, "대여소만 fetch join+배치", em -> {
    em.unwrap(Session.class).setFetchBatchSize(10);
    return bind(em.createQuery("select r from Rental r join fetch r.station "
            + WHERE, Rental.class)).getResultList();
});
```

**성공한 결제의 합계만 DTO로**

```java src=Ch22FetchTest#paid
List<PaidRow> rows = bind(em.createQuery("""
        select new pebble.part6.Ch22FetchTest$PaidRow(r.id.rentalId, s.nameKo,
            coalesce((select sum(p.amountKrw) from PaymentAttempt p
            where p.rental = r and p.payState = CAPTURED), 0L))
        from Rental r join r.station s
        """ + WHERE, PaidRow.class)).getResultList();
```

#### 실행 직후: 1등이 서로 달라요

| 방법 | 쿼리 | 행 | 칸 | 결제 객체 |
|---|---|---|---|---|
| 하나씩 지연 로딩 | 7번 | 11 | 59 | 5개 |
| fetch join 둘 | **1번** | 6 | **90** | 5개 |
| EntityGraph | **1번** | 6 | **90** | 5개 |
| 배치 로딩(10) | 3번 | 11 | 59 | 5개 |
| 서브셀렉트 | 4번 | 11 | 59 | 5개 |
| 대여소만 fetch join + 배치 | 2번 | 9 | 65 | 5개 |
| 전용 DTO(성공액만) | **1번** | **4** | **12** | **0개** |

네 건에서는 의미 없는 차이지만, 자식이 많아질수록 벌어져요. **대여소만 조인하고 결제를 배치로** 읽으면 컬렉션이 늘어도 곱해지지 않아요. 성공액만 보여 주는 화면이라면 결제 객체를 읽을 이유가 없어요.

> [!quote]- 실행 기록 원본: 일곱 방법의 코드와 결과
> ```java src=Ch22FetchTest#ways
> measure(log, "fetch join 둘           ", em -> bind(em.createQuery(
>         "select r from Rental r join fetch r.station left "
>                 + "join fetch r.attempts " + WHERE, Rental.class))
>                 .getResultList());
> measure(log, "EntityGraph             ", em -> {
>     EntityGraph<Rental> graph = em.createEntityGraph(Rental.class);
>     graph.addAttributeNodes("station", "attempts");
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .setHint("jakarta.persistence.fetchgraph", graph).getResultList();
> });
> measure(log, "배치 로딩(10)           ", em -> {
>     em.unwrap(Session.class).setFetchBatchSize(10);
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .getResultList();
> });
> measure(log, "서브셀렉트              ", em -> {
>     em.unwrap(Session.class).setSubselectFetchingEnabled(true);
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .getResultList();
> });
> measure(log, "대여소만 fetch join+배치", em -> {
>     em.unwrap(Session.class).setFetchBatchSize(10);
>     return bind(em.createQuery("select r from Rental r join fetch r.station "
>             + WHERE, Rental.class)).getResultList();
> });
> ```
>
> **결과**
>
> ```text out=22-ways
> 하나씩 지연 로딩         쿼리 7번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> fetch join 둘            쿼리 1번, 행  6, 칸 90, 결과 4건, 결제 객체 5개
> EntityGraph              쿼리 1번, 행  6, 칸 90, 결과 4건, 결제 객체 5개
> 배치 로딩(10)            쿼리 3번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> 서브셀렉트               쿼리 4번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> 대여소만 fetch join+배치 쿼리 2번, 행  9, 칸 65, 결과 4건, 결제 객체 5개
> 전용 DTO(성공액만)       쿼리 1번, 행  4, 칸 12, 결과 4건, 결제 객체 0개
> ```

### fetch join은 이 조회에서만 연관을 채워요

`join fetch`는 "조인한 상대를 결과에 담지 말고, **연관 필드를 채우는 데 써라**"라는 뜻이에요. SQL은 여섯 행인데 돌려받은 대여는 네 건이었어요. DB가 아니라 **Hibernate가 메모리에서** 접었어요.

**정확히 말하면** 표준의 설명은 달라요. 명세는 부서 하나에 직원이 다섯이면 그 부서를 가리키는 참조가 다섯 개 온다고 적어요. 다른 구현이나 Hibernate 5에서는 여섯 건이 와요. 오래된 글에 `select distinct`가 꼭 붙어 있는 이유예요.

**`fetch`를 빠뜨리면** 조인은 하지만 결제를 읽지 않아요. SQL의 `select`에 결제 열이 없었어요. 나중에 결제를 물으면 다시 네 번 나가니 N+1을 고치지 못해요.

결제가 없는 대여도 남기려면 **왼쪽 조인**이어야 해요.

![[jpa-22-3_목록에서_사라진_대여.svg]]

컬렉션은 `left join fetch`가 기본이고, `optional = false`인 단건 연관(대여소)은 `join fetch`로 충분해요.

> [!quote]- 실행 기록 원본: `fetch`가 있을 때와 없을 때
> ```text out=22-rows
> fetch join: 돌려받은 대여 4건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc,a1_0.attempt_id
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> 
> fetch 없는 join: 돌려받은 대여 4건 [R05, R04, R03, R02]
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> ```
>
> **왼쪽 조인과 안쪽 조인**
>
> ```text out=22-inner
> left join fetch r.attempts [R05, R04, R03, R02]
> join fetch r.attempts      [R04, R03, R02]
> ```

### fetch join에 조건을 걸면 거짓말하는 목록이 돼요

"성공한 결제만 보여 주세요." 그래서 fetch join한 결제에 조건을 걸었어요.

![[jpa-22-4_일부만_담긴_목록.svg]]

같은 트랜잭션의 **다른 코드**가 같은 대여를 찾으면 1차 캐시의 그 객체를 받아요. 이 목록이 일부라는 표시는 어디에도 없어요.

표준은 아예 fetch join한 대상에 **별명을 붙이지 못하게** 했어요. Hibernate는 허용하지만, 안내서에서 조건을 거는 것은 대개 나쁜 생각이라고 말해요. 일부만 필요하면 결제를 직접 조회하거나 DTO로 받으세요.

> [!quote]- 실행 기록 원본: 조건을 건 fetch join
> ```java src=Ch22FetchTest#partial
> Rental partial = em.createQuery("""
>         select r from Rental r left join fetch r.attempts p
>         where r.id = :id and p.payState = CAPTURED""", Rental.class)
>         .setParameter("id", new RentalId("A", "R02")).getSingleResult();
> // 같은 트랜잭션의 다른 코드
> Rental again = em.find(Rental.class, new RentalId("A", "R02"));
> ```
>
> **결과**
>
> ```text out=22-partial
> 결제 시도 2건 (DB에는 3건)
> 다른 코드가 본 결제 시도 2건, 실패한 시도 0건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where (r1_0.rental_id,r1_0.tenant_id)=(?,?) and a1_0.pay_state='CAPTURED'
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 2
>  2  [commit]
> ```

### EntityGraph는 무엇을 읽을지 쿼리 밖에서 정해요

JPQL은 그대로 두고 "이 연관도 함께"를 따로 적어요. Spring Data에서는 애너테이션 한 줄이에요.

**코드: 대여소와 결제도 함께 읽기**

```java src=Ch22FetchTest#repo
interface Rentals extends Repository<Rental, RentalId> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"station", "attempts"})
    List<Rental> findByIdTenantIdAndRideStateOrderByIdRentalId(String tenantId,
            RideState state);
}
```

결제는 왼쪽 조인, `optional = false`인 대여소는 안쪽 조인을 골라 썼어요. 지도(graph)를 넘기는 방법은 두 가지예요. 구역은 `EAGER`, 브랜드는 `LAZY`로 매핑하고 비교했어요.

![[jpa-22-5_지도에_브랜드만_적으면.svg]]

| | 적은 것 | 적지 않은 것 |
|---|---|---|
| `fetchgraph` | 읽어요 | `LAZY`로 취급해요. 매핑이 `EAGER`여도요 |
| `loadgraph` | 읽어요 | 매핑에 적힌 대로 해요 |

**정확히 말하면** 표준은 적은 것보다 **더 읽는 것을 허용해요.** "안 읽힌다"는 보장이 아니에요. Spring Data의 `@EntityGraph`는 기본이 `FETCH`예요. 모든 연관을 `LAZY`로 매핑했다면 두 방법의 결과가 같아요.

fetch join과 EntityGraph는 이 예에서 SQL이 거의 같아요. 조건이나 정렬에 연관을 쓰면 fetch join이, 같은 조회 메서드를 화면마다 다르게 채우고 싶으면 EntityGraph가 편해요.

> [!quote]- 실행 기록 원본: `@EntityGraph`의 SQL과 두 지도의 차이
> ```text out=22-spring
> 대여 6건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=?
>       order by r1_0.rental_id,a1_0.attempt_id
>       바인딩 A | CLOSED  → 읽은 행 8
> ```
>
> **두 지도의 차이**
>
> ```text out=22-graphs
> 없음         구역(EAGER) 읽음 true, 브랜드(LAZY) 읽음 false, SELECT 2번
> fetchgraph 구역(EAGER) 읽음 false, 브랜드(LAZY) 읽음 true, SELECT 1번
> loadgraph  구역(EAGER) 읽음 true, 브랜드(LAZY) 읽음 true, SELECT 2번
> ```

### 배치 로딩은 기다리는 주인을 함께 물어요

지연 로딩을 그대로 두고, 하나를 읽을 때 **기다리는 다른 것들도 함께** 읽어요.

![[jpa-22-6_기다리는_것도_함께.svg]]

**설정: 한 번에 묶을 주인의 수**

```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_batch_fetch_size: 100     # 100을 바꿔 보며 재세요
```

어떤 화면에서 fetch join을 빠뜨려도 피해가 "N번"에서 "N ÷ 크기"번으로 줄어드는 **안전망**이에요.

**서브셀렉트**는 번호를 나열하는 대신 **처음 쿼리를 서브쿼리로 다시 실행**해요. 주인이 아주 많아도 한 번이지만, 첫 목록을 만든 쿼리가 무거우면 그 비용을 한 번 더 내요. 페이지로 나눈 목록에서는 배치가 예측하기 쉬워요.

> [!note]- 더 깊이: 두 DB가 번호를 보내는 모양
> MySQL은 배치 크기(5)만큼 물음표를 만들고 남는 자리를 `null`로 채워요. 물음표 개수가 늘 같아야 준비한 문장을 다시 쓸 수 있어서예요.
>
> ```text out=22-batch-sql
>  1  select sr1_0.id from SetRide sr1_0 order by sr1_0.id
>       → 읽은 행 3
>  2  select c1_0.ride_id,c1_0.id from SetCharge c1_0 where c1_0.ride_id in (?,?,?,?,?)
>       바인딩 1 | 2 | 3 | null | null  → 읽은 행 3
>  3  [commit]
> ```
>
> **PostgreSQL은 배열 하나로 보내서** 채울 자리가 없어요.
>
> ```text out=postgres/22-batch-sql
>  1  select sr1_0.id from SetRide sr1_0 order by sr1_0.id
>       → 읽은 행 3
>  2  select c1_0.ride_id,c1_0.id from SetCharge c1_0 where c1_0.ride_id = any (?)
>       바인딩 {"1","2","3"}  → 읽은 행 3
>  3  [commit]
> ```
>
> 다만 키가 두 열이면(돌멩이 서비스의 대여처럼) PostgreSQL에서도 `in ((?,?),(?,?),…)` 모양이에요. 배치 크기를 100으로 하면 물음표가 200개가 돼요.

### 컬렉션 두 개를 한 번에 읽으면 목록이 부풀어요

대여에 결제 목록과 사진 목록이 있고 둘 다 `List`예요. 함께 fetch join했더니 Hibernate가 `MultipleBagFetchException`으로 거절했어요.

순서 열이 없는 `List`를 **bag(가방)이라고** 불러요. 순서도 없고 중복도 허용하는 모음이에요. 같은 결제가 네 번 보일 때 "정말 네 번 들어 있는 것"인지 "사진 때문에 반복된 것"인지 가방만 보고는 알 수 없어요.

인터넷에는 "하나를 `Set`으로 바꾸면 됩니다"라는 답이 많아요. 사진을 `Set`으로 바꿔 봤어요.

![[jpa-22-7_세_건이_열두_개로.svg]]

예외는 사라졌는데 이 목록으로 금액을 더하면 **네 배**예요. 예외가 났을 때보다 위험해요. 둘 다 `Set`으로 바꾸면 개수는 맞지만 DB는 여전히 12행을 보내요.

첫 화면의 규모(대여 20건, 결제와 사진 20씩)로 시간도 쟀어요.

| 읽는 방법 | 쿼리 | 읽은 행 | MySQL | PostgreSQL |
|---|---|---|---|---|
| 한 번에(fetch join 둘) | 1번 | 8,000 | 17.4ms | 12.3ms |
| 나눠서(배치 100) | 3번 | 820 | **8.0ms** | **8.1ms** |

같은 컴퓨터의 컨테이너 DB에서 31번 실행한 중앙값이라 여러분의 환경과 달라요. DB가 멀어서 왕복이 비싸면 차이가 줄고, 자식이 많아지면 벌어져요. **곱셈이 되는지**는 환경과 상관없어요.

> [!quote]- 실행 기록 원본: 가방 둘, 가방과 집합, 시간 비교
> ```java src=Ch22CollectionsTest#two-bags
> @Entity(name = "Ride") static class Ride {
>     @Id Long id;
>     // 순서 열이 없는 List, 곧 bag이에요
>     @OneToMany(mappedBy = "ride") List<Charge> charges = new ArrayList<>();
>     @OneToMany(mappedBy = "ride") List<Photo> photos = new ArrayList<>();
>     Ride() {}
>     Ride(Long id) { this.id = id; }
> }
> ```
>
> **가방 둘을 함께 읽은 결과**
>
> ```text out=22-bags
> MultipleBagFetchException: cannot simultaneously fetch multiple bags: [Ride.charges, Ride.photos]
> ```
>
> **사진만 `Set`으로 바꾼 엔티티**
>
> ```java src=Ch22CollectionsTest#bag-and-set
> @Entity(name = "SetRide") static class SetRide {
>     @Id Long id;
>     // bag
>     @OneToMany(mappedBy = "ride") List<SetCharge> charges = new ArrayList<>();
>     // 집합
>     @OneToMany(mappedBy = "ride") Set<SetPhoto> photos = new LinkedHashSet<>();
>     SetRide() {}
>     SetRide(Long id) { this.id = id; }
> }
> ```
>
> **결과**
>
> ```text out=22-cartesian
> 결제 3건, 사진 4장을 저장했어요
> SQL이 읽은 행 12, 대여 1건, 결제 목록 12개, 사진 집합 4개
> ```
>
> **시간을 비교한 코드**
>
> ```java src=Ch22CollectionsTest#one-or-three
> Read one = em ->
>         em.createQuery("select r from SetRide r left join fetch r.charges "
>                 + "left join fetch r.photos", SetRide.class).getResultList();
> Read three = em -> {
>     em.unwrap(Session.class).setFetchBatchSize(100);
>     List<SetRide> rides = em.createQuery("select r from SetRide r",
>             SetRide.class).getResultList();
>     rides.forEach(r -> { r.charges.size(); r.photos.size(); });
>     return rides;
> };
> ```
>
> **결과**
>
> ```text out=22-one-or-three
> 한 번에(fetch join 둘) 쿼리 1번, 읽은 행 8,000, 31번 실행한 중앙값 17.4ms
> 나눠서(배치 100)       쿼리 3번, 읽은 행 820, 31번 실행한 중앙값 8.0ms
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 모든 저장소 메서드에 fetch join을 붙여요 | 요금만 바꾸는 코드도 결제까지 읽어요 | 화면마다 필요한 조회를 따로 둬요 |
| 중복이 생기면 `Set`으로 바꿔요 | 읽은 행은 그대로이고 `equals`가 필요해요. 가방과 섞이면 조용히 틀려요 | 컬렉션을 나눠서 읽어요 |
| `select distinct`로 중복을 없앴다고 생각해요 | Hibernate 6부터 엔티티 중복은 이미 접혀요. `distinct`는 DB가 모든 열을 비교하는 일만 더할 수 있어요. DTO로 조인한 결과의 중복은 접히지 않아요 | DTO의 중복은 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]]처럼 고쳐요 |
| 배치 크기를 1,000으로 올려요 | 물음표가 많아지고, 하나만 필요할 때도 천 개를 끌고 와요 | 100 안팎에서 시작해 재면서 정해요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 단건 연관(대여소) | fetch join. 행이 늘지 않아요 |
| 컬렉션 하나, 목록이 짧다 | `left join fetch` 또는 배치 |
| 컬렉션 둘 이상 | 단건만 조인하고 컬렉션은 배치로 |
| 컬렉션 + 페이지 | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]]의 방법 |
| 보여 주기만 한다 | DTO. 합계는 DB에서 계산해요 |
| 컬렉션의 일부만 필요하다 | 자식을 직접 조회해요. 엔티티의 컬렉션을 거르지 않아요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 결제 3건과 사진 4장을 함께 읽는 실험에서 `charges`도 `Set`으로 바꾸면 결제 목록은 몇 개, SQL이 읽은 행은 몇 행이 될까요? [[JPA_연습문제#^ex-22|연습문제 22]] · [[JPA_연습문제_해설#^sol-22|해설 22]]

**면접 질문**: "N+1을 해결하는 방법들을 비교해 보세요."
- 꼬리 질문: 컬렉션 두 개를 동시에 fetch join하면 어떤 일이 생기나요?
- 꼬리 질문: fetch join한 컬렉션에 조건을 걸면 왜 위험한가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-22|면접 질문 22]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 쿼리 수, 행 수, 칸 수를 함께 봐야 비싼지 알 수 있어요.
2. 단건은 조인하고 컬렉션은 배치로 묶는 것이 엔티티 조회의 안전한 기본이에요.
3. 엔티티의 컬렉션은 전부 읽거나 안 읽거나 둘 중 하나로 둬요.

**다음 장으로 넘어갈 기준**: 화면 하나를 골라 두 가지 방법의 쿼리 수와 행 수를 계산하고, 왜 하나를 골랐는지 말할 수 있으면 돼요.

### 출처

- fetch join의 의미, 별명 금지, 참조가 자식 수만큼 온다는 설명: [Jakarta Persistence 3.2 명세 4.4.5.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4931)
- fetchgraph와 loadgraph: [명세 3.8.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2814)
- 중복 제거와 `distinct`, 조건을 건 fetch join, 컬렉션 곱집합: [Hibernate 7.4 사용자 안내서 join fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-explicit-fetch-join), 같은 문서의 17.9.2절 distinct
- `@EntityGraph`의 기본값: [Spring Data JPA 4.1 참고 문서](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html)
- 직접 실행: `Ch22FetchTest` 5개, `Ch22CollectionsTest` 5개 테스트. 시간은 준비 실행 30번 뒤 31번의 중앙값이고, 같은 컴퓨터의 컨테이너 DB라서 다른 환경의 값으로 쓰지 마세요

---

## 23장. 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? ^jpa-23

### 먼저 답부터

**순서가 하나로 정해져야 페이지가 정확해요. 시각이 같을 수 있으면 번호까지 정렬과 커서에 넣어요.**

![[jpa-23-1_경계에_걸린_같은_시각.svg]]

- 커서에는 **정렬에 쓴 값을 모두** 담아요.
- 컬렉션은 **페이지를 나눈 뒤에** 읽어요. 먼저 조인하면 대여가 아니라 결제까지 합친 행을 자르게 돼요.
- fetch join과 페이지를 함께 쓴 결과는 **버전과 정렬에 따라** 달라요. SQL과 경고를 확인해요.

### 어떤 일이 있었나요

> 목록을 두 건씩 나눴어요. 첫 쪽은 R05와 R04, 다음 쪽을 눌렀더니 R02만 있어요. **R03은 어디로 갔을까요?** 결제 목록까지 함께 읽었더니 이번에는 로그에 경고가 찍혔어요.

이 장을 마치면 빠지거나 겹치지 않는 페이지를 만들고, 결제 내역이 온전히 담겼는지 증명할 수 있어요.

먼저 알면 좋은 것: fetch join과 배치 로딩([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22|22장]])

### 눈으로 따라가기: 시각과 번호를 함께 들고 다녀요

R04와 R03은 시각이 같아요. "R04의 시각보다 **이른** 대여"를 찾으면 R03은 이르지 않아서 빠져요.

#### 실행 직전: 두 번째 쪽에는 무엇이 나올까요?

두 건씩 읽을 때 1쪽의 커서에 담길 값을 적어 보세요.

**코드: 마지막으로 본 대여의 위치**

```java src=RentalPages#cursor
/** 다음 페이지를 어디서부터 읽을지예요. 시각이 같을 수 있어서 번호를 함께 들고 다녀요. */
public record Cursor(Instant startedUtc, String rentalId) {
    static Cursor of(Rental last) {
        return new Cursor(last.getStartedUtc(), last.getId().getRentalId());
    }
}

// next가 null이면 마지막이에요
public record Slab(List<Rental> rentals, Cursor next) {}
```

**커서 뒤의 대여만 고르는 조건**

```java src=RentalPages#cursor-after
String after = cursor == null ? "" : """
          and (r.startedUtc < :startedUtc
               or (r.startedUtc = :startedUtc and r.id.rentalId < :rentalId))
        """;
```

**하나 더 읽어서 다음이 있는지 알기**

```java src=RentalPages#keyset-next
List<Rental> found = query.getResultList();
List<Rental> page = found.size() > size ? found.subList(0, size) : found;
return new Slab(page, found.size() > size ? Cursor.of(page.getLast()) : null);
```

#### 실행 직후: 빠진 대여가 없어요

| 읽은 쪽 | 대여 | 다음 커서 |
|---|---|---|
| 1쪽 | R05, R04 | 2026-05-18T00:00:00Z, **R04** |
| 2쪽 | **R03**, R02 | 없음 |
| 시각만 담은 커서의 2쪽 | R02 | |

시각만 쓰면 **오류도 경고도 없이** R03이 사라져요. 이용자가 "내 대여가 없어요"라고 말해 줘야 알 수 있어요. (그림의 시각은 한국 시각, 커서는 UTC예요.)

정렬에 번호를 넣는 것은 커서를 쓰지 않을 때도 필요해요. 같은 시각의 순서를 DB가 매번 똑같이 준다는 보장이 없어서, 1쪽과 2쪽에 같은 대여가 나오거나 아예 안 나올 수 있어요.

> [!quote]- 실행 기록 원본: 커서로 읽는 코드 전체와 결과
> ```java src=RentalPages#keyset
> /** 커서 뒤의 대여를 size개 읽어요. 하나 더 읽어 보고 다음이 있는지 알아내요. */
> @Transactional(readOnly = true)
> public Slab closedAfter(String tenantId, Period period, Cursor cursor, int size) {
>     String after = cursor == null ? "" : """
>               and (r.startedUtc < :startedUtc
>                    or (r.startedUtc = :startedUtc and r.id.rentalId < :rentalId))
>             """;
>     var query = em.createQuery("""
>             select r from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             """ + after + "order by r.startedUtc desc, r.id.rentalId desc",
>                     Rental.class)
>             .setParameter("tenantId", tenantId).setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .setMaxResults(size + 1);
>     if (cursor != null)
>         query.setParameter("startedUtc", cursor.startedUtc())
>         .setParameter("rentalId", cursor.rentalId());
> 
>     List<Rental> found = query.getResultList();
>     List<Rental> page = found.size() > size ? found.subList(0, size) : found;
>     return new Slab(page, found.size() > size ? Cursor.of(page.getLast()) : null);
> }
> ```
>
> **결과**
>
> ```text out=23-keyset
> 1쪽 [R05, R04], 다음 커서 Cursor[startedUtc=2026-05-18T00:00:00Z, rentalId=R04]
> 2쪽 [R03, R02], 다음 커서 null
> 
> 2쪽을 읽은 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<? and (r1_0.started_utc<? or (r1_0.started_utc=? and r1_0.rental_id<?))
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2026-05-18T00:00:00Z | 2026-05-18T00:00:00Z | R04 | 3  → 읽은 행 2
> 
> R04 다음을 시각만으로 찾으면 [R02]
> ```

### 전체 수를 보여 주려면 쿼리가 하나 더 필요해요

![[jpa-23-2_다음이_있는지_아는_법.svg]]

| 이름 | 다음 쪽을 찾는 방법 | 알 수 있는 것 |
|---|---|---|
| `Page` | 앞의 N건을 건너뛰어요(offset) | 내용, 다음 여부, **전체 수** |
| `Slice` | 앞의 N건을 건너뛰어요(offset) | 내용, 다음 여부 |
| `Window` + 키셋 | 마지막으로 본 값의 **다음**을 찾아요 | 내용, 다음 여부, 다음 커서 |

**코드: `Page`는 전체 수까지**

```java src=Ch23PageTest#repo-page
Page<Rental> page(String tenantId, Instant from, Instant until,
        Pageable pageable);
```

**`Slice`는 다음이 있는지만**

```java src=Ch23PageTest#repo-slice
Slice<Rental> slice(String tenantId, Instant from, Instant until,
        Pageable pageable);
```

건수가 많은 표에서는 `count`가 목록보다 느릴 때가 많아요. 조건에 맞는 행을 끝까지 세야 하니까요. "더 보기" 버튼이라면 `Slice`로 충분해요. 첫 쪽에 전부 들어오면(크기 10) `Page`도 `count`를 생략해요.

**정확히 말하면** `@Query`에 fetch join이 있으면 Spring Data가 `count` 쿼리에서 **fetch join을 빼고** 만들어요. 자동으로 만든 문장이 틀리거나 느리면 `countQuery`로 직접 적어요.

> [!quote]- 실행 기록 원본: `Page`와 `Slice`의 SQL, fetch join이 있을 때의 `count`
> ```java src=Ch23PageTest#repo
> interface Rentals extends Repository<Rental, RentalId> {
>     String WHERE = " where r.id.tenantId = ?1 and r.rideState = CLOSED "
>             + "and r.startedUtc >= ?2 and r.startedUtc < ?3";
> 
>     @Query("select r from Rental r" + WHERE)
>     // 전체 수까지
>     Page<Rental> page(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     @Query("select r from Rental r" + WHERE)
>     // 다음이 있는지만
>     Slice<Rental> slice(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     @Query("select r from Rental r join fetch r.station" + WHERE)
>     Page<Rental> pageWithStation(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     Window<Rental> findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
>             String tenantId, RideState state, Instant from, Instant until,
>             ScrollPosition position, Sort sort);
> }
> ```
>
> **정렬**
>
> ```java src=Ch23PageTest#order
> static final Sort NEWEST = Sort.by(Sort.Order.desc("startedUtc"),
>         Sort.Order.desc("id.rentalId"));
> ```
>
> **`Page`와 `Slice`**
>
> ```text out=23-page-slice
> Page  [R05, R04], 전체 4건, 2쪽 중 1쪽, 다음 있음 true
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select count(*)
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 1
> 
> Slice [R05, R04], 다음 있음 true
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 3  → 읽은 행 3
> 
> Page(크기 10) 전체 4건, SELECT 1번
> ```
>
> **fetch join이 있는 `Page`**
>
> ```text out=23-count
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select count(*)
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 1
> ```

### 괄호 하나를 빠뜨리면 다른 지역이 보여요

![[jpa-23-3_괄호가_없으면.svg]]

**코드: 괄호가 없는 조건과 있는 조건**

```java src=Ch23PageTest#parenthesis-two
String wrong = "r.id.tenantId = 'A' "
        + "and r.startedUtc < :t or r.startedUtc = :t "
                + "and r.id.rentalId < :id";
String right = "r.id.tenantId = 'A' "
        + "and (r.startedUtc < :t or r.startedUtc = :t "
                + "and r.id.rentalId < :id)";
```

뒤쪽 조건만으로 통과한 행에는 지역 조건이 없었어요. **다른 회사의 데이터가 보이는 사고**예요. 커서 조건 전체를 괄호로 묶고, 다른 지역에 같은 시각의 데이터를 넣은 테스트를 남기세요.

`(시각, 번호) < (:시각, :번호)`로 한 번에 비교하면 괄호 실수가 생기지 않아요. 다만 표준 JPQL이 아니라 Hibernate의 확장이고, 두 열의 **정렬 방향이 같을 때만** 쓸 수 있어요.

> [!quote]- 실행 기록 원본: 괄호가 없을 때, 있을 때, 튜플로 비교할 때
> ```java src=Ch23PageTest#parenthesis
> String wrong = "r.id.tenantId = 'A' "
>         + "and r.startedUtc < :t or r.startedUtc = :t "
>                 + "and r.id.rentalId < :id";
> String right = "r.id.tenantId = 'A' "
>         + "and (r.startedUtc < :t or r.startedUtc = :t "
>                 + "and r.id.rentalId < :id)";
> // Hibernate 확장 문법
> String tuple = "r.id.tenantId = 'A' "
>         + "and (r.startedUtc, r.id.rentalId) < (:t, :id)";
> ```
>
> **결과**
>
> ```text out=23-parenthesis
> 괄호 없음 [A/R03, B/R01, A/R02, A/R01]
> 괄호 있음 [A/R03, A/R02, A/R01]
> 튜플 비교 [A/R03, A/R02, A/R01]
> 
> 튜플 비교의 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and (r1_0.started_utc,r1_0.rental_id)<(?,?)
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 2026-05-18T00:00:00Z | R04  → 읽은 행 3
> ```

### 읽는 사이에 새 대여가 들어와도 커서는 밀리지 않아요

![[jpa-23-4_앞에_새_대여가_들어오면.svg]]

| | offset | 키셋(커서) |
|---|---|---|
| 앞에 새 행이 들어오면 | 밀려서 같은 대여가 **두 번** 보여요 | 영향이 없어요 |
| 앞의 행이 지워지면 | 당겨져서 한 건을 **건너뛰어요** | 영향이 없어요 |
| 뒤쪽으로 갈수록 | 건너뛸 행을 다 읽고 버려요 | 인덱스에서 바로 시작해요 |
| 특정 쪽으로 바로 가기 | 돼요 | 안 돼요. 앞에서부터 이어 가요 |
| 정렬 값이 바뀌는 열 | 그 순간의 순서예요 | 값이 바뀐 행은 건너뛰거나 다시 볼 수 있어요 |

쪽 번호가 필요한 관리자 화면은 offset, 앱의 끝없는 목록이나 대량 처리는 키셋이 어울려요. 두 방식은 **약속하는 것이 달라서** 속도만 나란히 놓고 비교하지 않아요. 얼마나 느려지는지는 10만 건으로 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33|33장]]에서 재요.

> [!note]- 더 깊이: Spring Data의 `Window`가 만들어 주는 커서
> 직접 쓴 커서를 Spring Data가 대신 만들어 줘요. `Window`는 내용과 다음 위치를 함께 담아요.
>
> ```java src=Ch23PageTest#window
> ScrollPosition position = ScrollPosition.keyset();   // 맨 앞부터
> Window<Rental> window;
> do {
>     window = repo().findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
>             "A", RideState.CLOSED, DAY.from(), DAY.until(), position, NEWEST);
>     // 마지막 대여의 정렬 값
>     if (window.hasNext()) position = window.positionAt(window.size() - 1);
> } while (window.hasNext());
> ```
>
> **결과**
>
> ```text out=23-window
> [R05, R04] 다음 있음 true
> [R03, R02] 다음 있음 false
> 커서에 든 값 KeysetScrollPosition [FORWARD, {id=A/R04, startedUtc=2026-05-18T00:00:00Z, id.rentalId=R04}]
> 
> 2쪽을 읽은 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?) and (r1_0.started_utc<? or r1_0.started_utc=? and r1_0.rental_id<? or r1_0.started_utc=? and r1_0.rental_id=? and (r1_0.rental_id,r1_0.tenant_id)>(?,?))
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.rental_id,r1_0.tenant_id
>       limit ?
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2026-05-18T00:00:00Z | 2026-05-18T00:00:00Z | R04 | 2026-05-18T00:00:00Z | R04 | R04 | A | 3  → 읽은 행 2
> 
> 같은 일을 Specification으로 하면: ClassCastException: class pebble.rental.RentalId cannot be cast to class java.lang.Comparable
> ```
>
> `Sort`에 적은 두 값 뒤에 **키 전체를 한 번 더** 붙였어요. 순서가 하나로 정해지지 않을 때를 대비한 거예요. 결과는 맞지만 조건이 길어졌어요.
>
> 마지막 줄은 뜻밖이었어요. 같은 일을 Specification과 `findBy`로 하면 `ClassCastException`이 나요. 이 길에서는 키 객체를 크기 비교할 수 있는 값(`Comparable`)으로 다루는데, 우리 `RentalId`는 그런 타입이 아니에요. Spring Data JPA 4.1.3에서 **복합키 엔티티로 직접 확인한 결과**예요. 돌멩이 서비스는 조건이 뚜렷이 보이는 `RentalPages`를 써요.

> [!quote]- 실행 기록 원본: 새 대여가 들어온 뒤의 2쪽
> ```text out=23-shift
> 1쪽                   [R05, R04]
> 새 대여 R09가 맨 앞에 들어왔어요
> offset 2로 읽은 2쪽   [R04, R03]
> 커서로 읽은 2쪽       [R03, R02]
> ```

### 컬렉션 fetch join에 페이지를 붙이면 전부 읽을 수 있어요

"결제 내역까지 두 건씩." 가장 먼저 떠오르는 것은 `left join fetch r.attempts`에 `setMaxResults(2)`를 붙인 코드예요.

![[jpa-23-5_어디서_자르나.svg]]

같은 코드인데 **정렬만 바꿔도** 자르는 곳이 달라졌어요.

| 정렬 기준 | 어디서 잘랐나 | 읽은 행 | 경고 |
|---|---|---|---|
| 시각, 키 전체(`r.id`) | DB에서 대여를 **먼저** | 2 | 없음 |
| 시각, 키의 일부(`r.id.rentalId`) | 다 읽고 **메모리에서** | 6 | 있음 |
| 결제의 금액 | 다 읽고 **메모리에서** | 6 | 있음 |

키의 일부로 정렬하는 것은 이 장 내내 쓴 평범한 정렬이에요. 결과는 맞지만, 대여가 10만 건이면 두 건을 보여 주려고 10만 건과 그 결제를 전부 메모리로 읽어요.

버전마다 답이 다르니 외우지 말고 확인하세요.

| 기준 | 어떻게 하나 |
|---|---|
| 표준 | 결과가 **정해지지 않았어요**. 다른 구현에서 똑같이 되리라고 기대할 수 없어요 |
| Hibernate 7.3까지 | 메모리에서 잘랐어요. "같이 쓰면 안 된다"라는 조언이 이때 나왔어요 |
| Hibernate 7.4부터 | 서브쿼리에서 대여를 먼저 잘라요. 새 기능 안내에는 이제 완전히 안전하다고 적혀 있어요 |
| 직접 해 본 7.4.15 | 복합키의 한 부분으로 정렬하면 **여전히 메모리에서** 잘랐어요 |

조용히 느려지는 대신 **실패하게** 만들 수 있어요. 새 프로젝트라면 켜 두세요.

**설정: 메모리에서 자르려고 하면 예외**

```java src=Ch23FetchLimitTest#fail-fast
var settings = Map.of("hibernate.query.fail_on_pagination_over_collection_fetch", "true");
```

> [!note]- 더 깊이: 왜 키의 일부로 정렬하면 옛 방식으로 돌아가나
> 7.4.15의 소스를 보면, 정렬에 쓴 경로가 대여 바로 아래의 속성이 아니면 컬렉션에서 온 것으로 여겨 옛 방식으로 돌아가요. `r.id.rentalId`는 한 단계 더 들어간 경로라서 여기에 걸려요.
>
> ```java src=Ch23PageTest#fetch-limit
> String fetch = """
>         select r from Rental r left join fetch r.attempts
>         where r.id.tenantId = :tenant and r.startedUtc >= :from
>         and r.startedUtc < :until and r.rideState = CLOSED
>         """;
> page(log, "대여의 열로 정렬 ", fetch + "order by r.startedUtc desc, r.id desc");
> page(log, "키의 일부로 정렬 ",
>         fetch + "order by r.startedUtc desc, r.id.rentalId desc");
> page(log, "자식의 열로 정렬 ", """
>         select r from Rental r left join fetch r.attempts p
>         where r.id.tenantId = :tenant and r.startedUtc >= :from
>         and r.startedUtc < :until and r.rideState = CLOSED
>         order by p.amountKrw desc, r.id desc""");
> ```
>
> **결과**
>
> ```text out=23-fetch-limit
> 대여의 열로 정렬  대여 [R05, R04], 결제 시도 수 [0, 1]
> 경고: 없음
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from (select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.tenant_id desc
>       limit ?,?) r1_0(rental_id,tenant_id,fee_krw,ride_state,rider_id,started_utc,station_id)
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.tenant_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | 2  → 읽은 행 2
> 
> 키의 일부로 정렬  대여 [R05, R04], 결제 시도 수 [0, 1]
> 경고: WARN HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by r1_0.started_utc desc,r1_0.rental_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> 
> 자식의 열로 정렬  대여 [R03, R02], 결제 시도 수 [1, 3]
> 경고: WARN HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by a1_0.amount_krw desc,r1_0.rental_id desc,r1_0.tenant_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> ```
>
> 결제의 금액으로 정렬한 결과는 PostgreSQL에서 `[R05, R03]`으로 달랐어요. 결제가 없는 R05의 금액이 `NULL`이고, 내림차순에서 `NULL`을 앞에 두는지가 DB마다 달라요.
>
> **실패하게 만든 설정의 결과**
>
> ```text out=23-fail-fast
> order by r.id desc: [3번(결제 2건), 2번(결제 2건)]
> select sr1_0.id,c1_0.ride_id,c1_0.id
>       from (select sr1_0.id
>       from SetRide sr1_0
>       where exists(select 1
>       from SetCharge c1_0
>       where sr1_0.id=c1_0.ride_id)
>       order by sr1_0.id desc
>       limit ?,?) sr1_0(id)
>       join SetCharge c1_0 on sr1_0.id=c1_0.ride_id
>       order by sr1_0.id desc
>       바인딩 0 | 2  → 읽은 행 4
> order by c.id desc: 실패 HibernateException: setFirstResult() or setMaxResults() specified with collection fetch join (in-memory pagination was about to be applied, but 'hibernate.query.fail_on_pagination_over_collection_fetch' is enabled)
> ```
>
> 대여 자신의 열로 정렬하면 통과하고, 자식의 열로 정렬하면 실행하기 전에 실패해요. 첫 번째 SQL의 `where exists`도 눈여겨보세요. `join fetch`는 결제가 있는 대여만 돌려주는 조인이라, 자르기 전에 "결제가 있는 대여인지"를 먼저 확인했어요.

### 단건만 조인하고 컬렉션은 배치로 읽으면 간단해요

![[jpa-23-8_단건은_조인_컬렉션은_배치.svg]]

대여소는 단건이라 조인해도 행이 늘지 않아요. 그래서 `limit 2`가 대여 두 건을 뜻해요. 번호를 따로 읽거나 순서를 되돌리는 코드가 없어서 **대부분의 화면에서 이 방법이 가장 간단해요.**

**코드: 대여소만 조인하고 두 건으로 자르기**

```java src=Ch23PageTest#batch
// 설정 파일이라면 hibernate.default_batch_fetch_size
em.unwrap(Session.class).setFetchBatchSize(4);
List<Rental> rentals = em.createQuery("""
        select r from Rental r join fetch r.station
        where r.id.tenantId = 'A' and r.rideState = CLOSED
        and r.startedUtc >= :from and r.startedUtc < :until
        order by r.startedUtc desc, r.id.rentalId desc""",
                // 대여 하나에 대여소는 하나라 행이 늘지 않아요
                Rental.class)
        .setParameter("from", DAY.from()).setParameter("until", DAY.until())
        .setMaxResults(2).getResultList();
rentals.forEach(r -> log.line("%s %s 결제 시도 %d건",
        r.getId().getRentalId(),
                r.getStation().getNameKo(), r.getAttempts().size()));
```

> [!quote]- 실행 기록 원본: 조인한 쿼리와 배치 쿼리
> ```text out=23-batch
> R05 도서관 결제 시도 0건
> R04 도서관 결제 시도 1건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R05 | A | R04 | A | null | null | null | null  → 읽은 행 1
>  3  [commit]
> ```

### 번호를 먼저 나누면 어느 버전에서나 같아요

![[jpa-23-6_번호_먼저_상세는_나중.svg]]

2쪽의 R02에 결제 시도 세 건이 모두 있어요. 페이지는 대여로 나눴고, 결제는 온전해요.

**코드: 번호로 상세를 읽는 두 번째 쿼리**

```java src=RentalPages#ids-detail
List<Rental> rentals = em.createQuery("""
        select r from Rental r join fetch r.station left join fetch r.attempts
        where r.id.tenantId = :tenantId and r.id.rentalId in :ids""",
                Rental.class)    // 지역은 여기에도 필요해요
        .setParameter("tenantId", tenantId).setParameter("ids", ids)
        .getResultList();
```

| 놓치기 쉬운 곳 | 이유 |
|---|---|
| 두 번째 쿼리에도 지역 조건 | `rentalId in (…)`만 쓰면 B 지역의 R02 같은 대여가 섞여요 |
| 순서 되돌리기 | `in`은 순서를 지켜 주지 않아요. 번호의 위치로 다시 정렬했어요 |
| 빈 목록이면 두 번째 쿼리 생략 | 끝을 넘긴 페이지에서는 `SELECT`가 한 번뿐이에요 |
| 두 쿼리 사이의 변경 | 번호는 두 개인데 상세는 하나일 수 있어요 |

마지막 경우를 확인하려고, 번호를 읽은 뒤 다른 사람이 R05를 지우고 커밋하게 했어요.

![[jpa-23-7_두_쿼리_사이에.svg]]

`REPEATABLE READ`는 트랜잭션이 처음 본 모습을 끝까지 보고, `READ COMMITTED`는 문장마다 최신 커밋을 봐요. 화면이 한 건 짧아지는 정도면 괜찮고, 정산처럼 어긋나면 안 되는 일이면 격리 수준을 올려요([[JPA-7부_쓰기_경계와_동시성#^jpa-25|25장]]).

> [!quote]- 실행 기록 원본: 번호 먼저 읽는 코드 전체와 결과
> ```java src=RentalPages#ids-first
> /** 번호만 먼저 나누고, 그 번호의 대여와 연관을 한 번에 읽어요. */
> @Transactional(readOnly = true)
> public List<Rental> closedWithAttempts(String tenantId, Period period, int offset,
>         int size) {
>     List<String> ids = em.createQuery("""
>             select r.id.rentalId from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             order by r.startedUtc desc, r.id.rentalId desc""", String.class)
>             .setParameter("tenantId", tenantId).setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .setFirstResult(offset).setMaxResults(size).getResultList();
>     if (ids.isEmpty()) return List.of();   // 빈 in 목록을 보내지 않아요
> 
>     List<Rental> rentals = em.createQuery("""
>             select r from Rental r join fetch r.station left join fetch r.attempts
>             where r.id.tenantId = :tenantId and r.id.rentalId in :ids""",
>                     Rental.class)    // 지역은 여기에도 필요해요
>             .setParameter("tenantId", tenantId).setParameter("ids", ids)
>             .getResultList();
>     Map<String, Integer> order = new HashMap<>();
>     for (String id : ids) order.put(id, order.size());
>     // 순서 되돌리기
>     return rentals.stream()
>             .sorted(Comparator.comparing(r -> order.get(r.getId().getRentalId())))
>             .toList();
> }
> ```
>
> **결과**
>
> ```text out=23-ids-first
> 1쪽 R05 도서관 결제 시도 0건
> 1쪽 R04 도서관 결제 시도 1건
> 2쪽 R03 가람역 결제 시도 1건
> 2쪽 R02 가람역 결제 시도 3건
> 
> 1쪽의 SQL
>  1  select r1_0.rental_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?,?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | 2  → 읽은 행 2
>  2  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.rental_id in (?,?)
>       order by a1_0.attempt_id
>       바인딩 A | R05 | R04  → 읽은 행 2
>  3  [commit]
> 
> 끝을 넘긴 페이지 [], SELECT 1번
> ```
>
> **사이에 R05가 지워졌을 때, MySQL**
>
> ```text out=23-between
> 먼저 읽은 번호      [R05, R04]
> 상세로 읽은 대여    2건
> 격리 수준           REPEATABLE READ
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/23-between
> 먼저 읽은 번호      [R05, R04]
> 상세로 읽은 대여    1건
> 격리 수준           READ COMMITTED
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `PageRequest.of(0, 20)`처럼 정렬 없이 나눠요 | 우연히 번호 순으로 나오다가 인덱스가 바뀌는 날 달라져요 | 번호까지 넣은 정렬을 늘 적어요 |
| 커서를 그대로 주소에 넣고 믿어요 | 이용자가 값을 바꿀 수 있어요 | 지역은 로그인 정보에서 정하고, 형식이 틀린 커서는 400으로 거절해요 |
| `Page`의 전체 수로 업무 판단을 해요 | 목록과 `count`는 다른 문장이라 그 사이에 바뀔 수 있어요 | 화면용 숫자로만 써요 |
| 경고 로그 `HHH90003004`를 무시해요 | "지금은 맞지만 데이터가 늘면 메모리를 다 쓴다"는 뜻이에요 | 설정으로 실패하게 만들어요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 쪽 번호가 있는 관리자 화면 | `Page` + 번호까지 넣은 정렬 |
| "더 보기" | `Slice` 또는 커서 |
| 끝없는 목록, 대량 처리 | 커서. 정렬 값과 번호를 함께 |
| 엔티티 + 컬렉션 | 단건 조인 + 배치 |
| 정렬이나 조건이 복잡해 배치가 어렵다 | 번호를 먼저 나누고 상세 읽기 |
| 합계만 보여 준다 | 페이지를 나눈 DTO |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 정렬을 "시각은 최신부터, 같은 시각이면 번호가 **작은** 것부터"로 바꾸면 커서 조건을 어떻게 고쳐야 할까요? `(시각, 번호) < (…)`로 쓸 수 있을까요? [[JPA_연습문제#^ex-23|연습문제 23]] · [[JPA_연습문제_해설#^sol-23|해설 23]]

**면접 질문**: "offset 방식과 커서 방식의 차이를 설명하고, 커서를 어떻게 설계할지 말해 보세요."
- 꼬리 질문: 컬렉션을 fetch join하면서 페이징하면 어떻게 되나요? 버전에 따라 다른가요?
- 꼬리 질문: 커서 조건에서 회사(지역) 필터가 풀리는 버그는 어떻게 생기나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-23|면접 질문 23]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 정렬은 번호까지 넣어 하나로 정하고, 커서에는 정렬에 쓴 값을 모두 담아요.
2. 컬렉션은 페이지를 나눈 뒤에 읽어요. 단건은 조인하고 컬렉션은 배치로 읽으면 돼요.
3. fetch join과 페이지를 함께 쓴 결과는 버전과 정렬에 따라 달라지니 SQL과 경고를 확인해요.

**다음 장으로 넘어갈 기준**: 같은 시각의 행이 경계에 걸린 데이터를 직접 만들고, 1쪽과 2쪽을 합쳐 빠진 것도 겹친 것도 없음을 테스트로 보일 수 있으면 6부를 마쳐도 돼요.

### 출처

- 컬렉션 fetch join과 `setMaxResults`의 결과는 정해지지 않음: [Jakarta Persistence 3.2 명세 3.11.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#query-execution)
- 7.4에서 바뀐 동작: [Hibernate 7.4 새 기능 Limits and Fetch Joins](https://docs.hibernate.org/orm/7.4/whats-new/#limit-fetch-join), [7.4 이관 안내](https://docs.hibernate.org/orm/7.4/migration-guide/)
- 실패하게 만드는 설정: [hibernate.query.fail_on_pagination_over_collection_fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.query.fail_on_pagination_over_collection_fetch)
- 키의 일부로 정렬하면 메모리에서 잘린 이유: hibernate-core 7.4.15의 `BaseSqmToSqlAstConverter.ordersByPluralFetchBeforeOwner` 소스를 읽고, 실행 결과와 맞춰 봤어요. 다음 버전에서 달라질 수 있어요
- `Page`, `Slice`, `Window`와 키셋: [Spring Data JPA 4.1 참고 문서 Paging and Scrolling](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html)
- 직접 실행: `Ch23PageTest` 10개, `Ch23FetchLimitTest` 1개 테스트를 두 DB에서 실행했어요

---

이전: [[JPA-5부_조회를_설계하는_도구|5부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-7부_쓰기_경계와_동시성|7부. 쓰기 경계와 동시성]]
