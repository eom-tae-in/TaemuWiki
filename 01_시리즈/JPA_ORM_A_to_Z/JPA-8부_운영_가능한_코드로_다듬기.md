---
tags: [spring, database]
---
# 8부. 운영 가능한 코드로 다듬기 ^part-8

이전: [[JPA-7부_쓰기_경계와_동시성|7부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-9부_돌멩이_서비스_통합_실전|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> 내 컴퓨터에서 잘 되는 코드와 몇 달 동안 켜 둘 수 있는 코드는 달라요. 데이터가 10만 건으로 늘고, 화면이 엔티티를 그대로 내보내고, 표를 바꾸면서 배포하고, 테스트가 모두 초록인데 장애가 나요. 8부에서는 이 네 가지를 하나씩 재 보고 고쳐요.
>
> 먼저 알아야 할 것: [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09|09장]]의 ID 전략, [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]의 지연 로딩, [[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]]의 트랜잭션 경계

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] | 10만 행을 저장하면 왜 메모리가 늘어날까? | 많이 쓰고 많이 읽는 일을 나누어 이어 해요 |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] | 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? | 응답을 만드는 자리와 캐시의 층을 정해요 |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] | 배포 후 매핑과 데이터가 어긋나지 않게 하려면? | 앱을 끄지 않고 표를 바꾸는 순서를 짜요 |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] | 초록색 테스트가 실제 저장 성공을 증명할까? | 틀린 구현을 정말 잡아내는 시험을 써요 |

---

## 28장. 10만 행을 저장하면 왜 메모리가 늘어날까? ^jpa-28

### 먼저 답부터

**`persist`한 객체는 커밋할 때까지 영속성 컨텍스트가 모두 붙잡고 있어요. 10만 건이면 10만 개예요.**

![[jpa-28-1_크기가_다른_세_묶음.svg]]

- **비우기**: 몇 건마다 `flush`하고 `clear`할까? 메모리가 정해져요.
- **묶어 보내기**: SQL 몇 개를 한 번에 보낼까? 속도가 정해져요.
- **나눠 커밋하기**: 실패하면 어디까지 되돌리고 어디서 다시 할까? 복구가 정해져요.

### 어떤 일이 있었나요

> 센서 기록 10만 건을 옮기는 작업이에요. `for` 문에서 `persist`만 불렀는데 중간쯤부터 점점 느려지더니 메모리 부족으로 죽었어요. 저장한 데이터는 DB에 있을 텐데, **왜 자바의 메모리가 부족할까요?**

이 장을 마치면 세 숫자를 구분해서 정하고, 많이 읽을 때 숨어 있는 메모리 문제도 찾을 수 있어요.

먼저 알면 좋은 것: flush와 변경 감지([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]), 번호를 정하는 방법([[JPA-3부_정확한_엔티티와_키_설계#^jpa-09|09장]])

이삿짐으로 말하면 배치는 상자 하나에 담는 물건 수, 컨텍스트는 거실에 쌓아 두는 상자 수, 트랜잭션은 트럭 한 번에 싣는 양이에요. 다른 점은, 트럭이 도중에 사고가 나면 실었던 짐이 모두 **원래 집으로 돌아간다는** 거예요.

### 눈으로 따라가기: 비우면 메모리가 줄어요

#### 실행 직전: 줄어드는 것은 무엇일까요?

`clear`가 `false`일 때와 `true`일 때, DB로 가는 `INSERT`의 수는 같을까요? 메모리는 얼마나 차이 날까요?

**코드: 1,000건마다 내보내고 비우기**

```java src=Ch28BatchTest#flush-clear
for (int i = 1; i <= 100_000; i++) {
    em.persist(new Reading(i));
    if (clear && i % 1_000 == 0) {
        em.flush();
        em.clear();
    }      // 내보내고, 비워요
}
```

#### 실행 직후: `INSERT`는 같고 메모리가 달라요

![[jpa-28-2_비우면_줄어드는_것.svg]]

필드가 세 개뿐인 엔티티라 수십 MB예요. 필드와 연관이 많은 실제 엔티티라면 몇 배가 돼요.

> [!warning] flush 없이 clear하면 저장이 사라져요
> `clear`는 아직 안 나간 `INSERT`도 함께 버려요. 순서는 언제나 `flush`, 그다음 `clear`예요.

**점점 느려지는 이유도** 여기 있어요. 조회 앞의 자동 flush는 관리 중인 객체를 모두 검사해요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]).

| 관리 중인 객체 | 같은 `count` 쿼리의 시간 |
|---|---|
| 100개 | 0.6ms |
| 50,000개 | **10.0ms** |

반복문 안에 조회가 하나 있으면, 뒤로 갈수록 느려지는 작업이 돼요.

> [!quote]- 실행 기록 원본: 메모리와 검사 시간
> ```text out=28-context
> 10만 건, 비우지 않음            : 커밋 직전 관리 중인 객체 100,000개, 늘어난 메모리 약 66MB
> 10만 건, 1,000건마다 flush·clear: 커밋 직전 관리 중인 객체 0개, 늘어난 메모리 약 0MB
> ```
>
> **관리 중인 객체 수에 따른 조회 시간**
>
> ```text out=28-dirty-check
> 관리 중인 객체    100개: 같은 count 쿼리의 중앙값 0.6ms
> 관리 중인 객체 50,000개: 같은 count 쿼리의 중앙값 10.0ms
> ```

### 배치를 켜도 묶이지 않는 저장이 있어요

**JDBC 배치는** 같은 모양의 SQL을 여러 개 모아 드라이버에 한 번에 넘기는 기능이에요. `hibernate.jdbc.batch_size`의 기본값은 배치 없음이라 **직접 켜야** 해요.

![[jpa-28-3_몇_번_보냈을까.svg]]

- **`IDENTITY`**: 번호를 DB가 `INSERT`하면서 정해요. Hibernate는 `persist`하자마자 번호를 알아야 해서 한 건씩 보내요([[JPA-3부_정확한_엔티티와_키_설계#^jpa-09|09장]]).
- **`SEQUENCE`**: `SELECT` 7번은 번호를 50개씩 받아 온 거예요. MySQL에는 시퀀스가 없어서, Hibernate가 번호표 표로 흉내 내느라 `UPDATE`가 7번 더 나가요.
- **`saveAll`**: `save`를 반복해 부를 뿐, **한 번에 저장하는 SQL이 아니에요.** 번호를 우리가 정한 엔티티는 새 것인지 몰라 `merge`를 하고, `merge`는 먼저 읽어 봐요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05|05장]]).

`saveAll`의 `SELECT`를 없애려면 `@Version`을 두거나 `Persistable`을 구현해 새 객체임을 알려 줘요. `EntityManager.persist`를 직접 불러도 돼요.

> [!quote]- 실행 기록 원본: 세 가지 엔티티와 다섯 가지 저장
> ```java src=Ch28BatchTest#entities
> @Entity(name = "Reading") static class Reading {   // 번호를 우리가 정해요
>     @Id Long id;
>     int amount;
>     @Column(length = 200) String memo;
>     Reading() {}
>     Reading(long id) {
>         this.id = id;
>         this.amount = (int) (id % 1000);
>         this.memo = "센서 기록 ".repeat(20);
>     }
> }
> 
> // DB가 INSERT할 때 번호를 정해요
> @Entity(name = "IdentityReading") static class IdentityReading {
>     @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
>     int amount;
> }
> 
> // 번호를 50개씩 미리 받아요
> @Entity(name = "SequenceReading") static class SequenceReading {
>     @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reading_seq")
>     @SequenceGenerator(name = "reading_seq", allocationSize = 50) Long id;
>     int amount;
> }
> ```
>
> **결과**
>
> ```text out=28-statements
> 300건 저장                              SELECT   INSERT 한 번에 보낸 행
> persist, 배치 없음                            0      300 [1건]
> persist, 배치 100                           0        3 [100건]
> persist IDENTITY, 배치 100                  0      300 [1건]
> persist SEQUENCE, 배치 100                  7        3 [100건] + 번호표 UPDATE 7
> saveAll (번호를 직접 정함), 배치 100             300        3 [100건]
> ```

### 묶어 보냈는데 안 빨라졌다면 드라이버를 보세요

![[jpa-28-4_드라이버가_다시_풀어요.svg]]

MySQL 드라이버의 기본 설정은 받은 묶음을 다시 한 건씩 풀어서 보내요. 접속 주소에 `rewriteBatchedStatements=true`를 붙여야 `values (…), (…), …`로 합쳐 보내요. PostgreSQL 드라이버는 기본으로도 여러 건을 모아 보내요.

1만 건을 넣은 시간이에요. 세 번 실행한 중앙값(ms)이에요.

| 저장 방법 | MySQL | PostgreSQL |
|---|---|---|
| `persist`, 배치 없음 | 1,678 | 1,082 |
| `persist`, 배치 100 | **1,428** | **148** |
| `persist`, 배치 100, 합치기 켬 | **252** | 125 |
| `IDENTITY`, 배치 100, 합치기 켬 | 1,747 | 1,099 |
| `StatelessSession`, 배치 100, 합치기 켬 | 157 | 83 |
| `JdbcTemplate.batchUpdate`, 합치기 켬 | 196 | 97 |

같은 컴퓨터 안의 DB 컨테이너로 쟀어요. 실제로는 앱과 DB 사이에 네트워크가 있어서 왕복을 줄인 효과가 더 커요. 절대 시간이 아니라 **방법 사이의 차이**를 보세요.

**정확히 말하면** "배치를 켰다"에는 층이 셋 있고, 셋이 모두 맞아야 해요.

| 층 | 설정 | 꺼져 있으면 |
|---|---|---|
| Hibernate | `hibernate.jdbc.batch_size` | 한 건마다 실행해요 |
| MySQL 드라이버 | `rewriteBatchedStatements` | 한 건씩 왕복해요 |
| PostgreSQL 드라이버 | `reWriteBatchedInserts` | 모아 보내지만 문장을 합치지는 않아요 |
| 번호를 정하는 방법 | `SEQUENCE` 또는 직접 정한 번호 | `IDENTITY`면 묶지 못해요 |

`StatelessSession`은 매핑은 쓰지만 1차 캐시, 변경 감지, 연쇄 저장이 없어요. `JdbcTemplate`은 SQL을 직접 써요. 이 실험에서는 **배치만 제대로 켜도 엔티티가 둘과 비슷하게** 빨랐어요. 더 빠른 길은 검증, 콜백, 연쇄를 포기하는 값을 치러요.

> [!quote]- 실행 기록 원본: 여섯 가지 방법의 시간
> **영속성 컨텍스트 없이 넣기**
>
> ```java src=Ch28BatchTest#stateless
> // 영속성 컨텍스트가 없어요
> v.emf.unwrap(SessionFactory.class).inStatelessTransaction(session -> {
>     session.setJdbcBatchSize(100);
>     session.insertMultiple(IntStream.rangeClosed(1, n)
>             .mapToObj(Reading::new).toList());
> });
> ```
>
> **결과: MySQL**
>
> ```text out=28-speed
> persist, 배치 없음                   중앙값  1,678ms (가장 빠름 1,643, 가장 느림 1,790)
> persist, 배치 100                  중앙값  1,428ms (가장 빠름 1,354, 가장 느림 1,521)
> persist, 배치 100, 묶음 옵션 켬         중앙값    252ms (가장 빠름 240, 가장 느림 255)
> IDENTITY, 배치 100, 묶음 옵션 켬        중앙값  1,747ms (가장 빠름 1,670, 가장 느림 1,993)
> StatelessSession, 배치 100, 묶음 옵션 켬 중앙값    157ms (가장 빠름 149, 가장 느림 185)
> JdbcTemplate.batchUpdate, 묶음 옵션 켬 중앙값    196ms (가장 빠름 180, 가장 느림 204)
> ```
>
> **결과: PostgreSQL**
>
> ```text out=postgres/28-speed
> persist, 배치 없음                   중앙값  1,082ms (가장 빠름 949, 가장 느림 1,098)
> persist, 배치 100                  중앙값    148ms (가장 빠름 138, 가장 느림 153)
> persist, 배치 100, 묶음 옵션 켬         중앙값    125ms (가장 빠름 119, 가장 느림 137)
> IDENTITY, 배치 100, 묶음 옵션 켬        중앙값  1,099ms (가장 빠름 1,044, 가장 느림 1,380)
> StatelessSession, 배치 100, 묶음 옵션 켬 중앙값     83ms (가장 빠름 83, 가장 느림 140)
> JdbcTemplate.batchUpdate, 묶음 옵션 켬 중앙값     97ms (가장 빠름 97, 가장 느림 104)
> ```

### 진행 위치를 함께 커밋하면 실패한 곳부터 이어요

10만 건을 트랜잭션 하나로 옮기다가 99,000번째에서 실패하면 전부 되돌아가요. 그래서 나눠 커밋하고, **어디까지 했는지를 같은 트랜잭션에** 적어요.

**코드: 100건을 옮기고 진행 위치 적기**

```java src=Ch28BatchTest#copy-next
private static int copyNext(EntityManager em) {
    CopyProgress progress = em.find(CopyProgress.class, "copy");
    List<OldReading> rows = em.createQuery("select o from OldReading o "
            + "where o.id > :last order by o.id", OldReading.class)
            .setParameter("last", progress.lastId).setMaxResults(100).getResultList();
    rows.forEach(o -> em.persist(new NewReading(o)));
    if (!rows.isEmpty()) progress.lastId = rows.getLast().id;
    return rows.size();
}
```

1,000건 중 650번이 새 표에는 너무 긴 글이에요. 한 번 실행하고, 그 글을 줄인 다음 다시 실행했어요.

![[jpa-28-5_실패한_묶음만_되돌아가요.svg]]

601~700번 묶음은 650번 하나 때문에 **통째로** 되돌아갔어요. 데이터와 진행 위치를 함께 커밋해서 둘이 어긋날 수 없어요. 다시 실행한 뒤에는 겹치거나 빠진 것 없이 1,000건이에요.

묶음마다 `EntityManager`가 새로 열려서 `clear`를 따로 부를 필요도 없었어요. 대신 작업이 끝나기 전에 새 표를 읽는 사람에게는 **일부만 보여요.** 그 점을 미리 약속해 두세요.

> [!quote]- 실행 기록 원본: 옛 표, 새 표, 진행 위치와 두 번의 실행
> ```java src=Ch28BatchTest#progress
> @Entity(name = "OldReading") static class OldReading {
>     @Id Long id;
>     @Column(length = 400) String memo;
>     OldReading() {} OldReading(long id, String memo) {
>         this.id = id;
>         this.memo = memo;
>     }
> }
> @Entity(name = "NewReading") static class NewReading {
>     @Id Long id;
>     @Column(length = 200) String memo;
>     NewReading() {} NewReading(OldReading o) { id = o.id; memo = o.memo; }
> }
> @Entity(name = "CopyProgress") static class CopyProgress {
>     @Id String job;
>     long lastId;
>     CopyProgress() {} CopyProgress(String job) { this.job = job; }
> }
> 
> /** 100건씩 옮기고, 어디까지 했는지를 같은 트랜잭션에 적어요. 옮길 것이 없으면 0이에요. */
> private static int copyNext(EntityManager em) {
>     CopyProgress progress = em.find(CopyProgress.class, "copy");
>     List<OldReading> rows = em.createQuery("select o from OldReading o "
>             + "where o.id > :last order by o.id", OldReading.class)
>             .setParameter("last", progress.lastId).setMaxResults(100).getResultList();
>     rows.forEach(o -> em.persist(new NewReading(o)));
>     if (!rows.isEmpty()) progress.lastId = rows.getLast().id;
>     return rows.size();
> }
> ```
>
> **한 번 부를 때마다 새 트랜잭션, 새 컨텍스트**
>
> ```java src=Ch28BatchTest#loop
> // 한 번 부를 때마다 새 트랜잭션, 새 컨텍스트예요
> while (v.<Integer>call(Ch28BatchTest::copyNext) > 0) chunk++;
> ```
>
> **결과**
>
> ```text out=28-chunks
> 1번째 실행: 6묶음 성공 뒤 실패 (MysqlDataTruncation)
>   새 표 600건, 진행 위치 600
> 2번째 실행: 4묶음 성공
>   새 표 1000건, 진행 위치 1000
> ```

### 스트림도 전부 받아 놓고 시작할 수 있어요

10만 건을 읽을 때 `getResultStream`으로 한 건씩 받으면 메모리를 아낄 것 같아요.

![[jpa-28-6_첫_행을_받은_순간.svg]]

힌트 없는 스트림은 **드라이버가 결과를 전부 받아 놓고** 한 건씩 건네준 거예요. 자바의 `Stream` 모양만으로는 전체를 받는 것을 막지 못해요. `fetchSize`는 한 번에 몇 행씩 가져올지 정하는 값이고, DB마다 쓰는 법이 달라요.

| | MySQL | PostgreSQL |
|---|---|---|
| 기본 | 전부 받아 메모리에 둬요 | 전부 받아 메모리에 둬요 |
| 흘려 받기 | `Integer.MIN_VALUE` (이 실험의 값) | 양수(예: 1,000), 그리고 **트랜잭션 안** |
| 흘려 받는 동안 다른 SQL | **같은 연결로 못 보내요** | 보낼 수 있어요 |

**코드: 흘려 받고, 비우고, 닫기**

```java src=Ch28BatchTest#stream
long sum = 0;
int seen = 0;
try (Stream<Reading> rows = em.createQuery("select r from Reading r",
        Reading.class)
        // 다 쓰면 꼭 닫아요
        .setHint("org.hibernate.fetchSize", fetch).getResultStream()) {
    for (Reading r : (Iterable<Reading>) rows::iterator) {
        sum += r.amount;
        // 읽은 객체도 쌓이니 비워요
        if (++seen % 1_000 == 0) em.clear();
    }
}
```

- **`try-with-resources`로 닫아요.** 안 닫으면 커서와 연결이 묶여요.
- **트랜잭션 안에서 끝내요.**
- **주기적으로 `clear`해요.** 읽은 엔티티도 쌓여요.

MySQL에서는 지연 로딩도 같은 연결을 써요. 스트림을 도는 중에 `reading.getStation().getName()` 같은 줄이 있으면 예외를 만나요.

> [!quote]- 실행 기록 원본: 읽기의 메모리와, 흘려 받는 중의 다른 조회
> ```text out=28-reading
> getResultList            다 받았을 때 약 62MB, 관리 중 100,000개
> getResultStream             첫 행을 받았을 때 약 43MB
> getResultStream + fetchSize 첫 행을 받았을 때 약 0MB
> 끝까지 읽기 100,000건, 합계 49,950,000, 마지막에 관리 중 0개
> 키셋으로 읽기 100,000건, 쿼리 101번
> ```
>
> **MySQL에서 흘려 받는 중에 다른 조회를 하면**
>
> ```text out=28-streaming-connection
> SQLException: Streaming result set is still active. No statements may be issued when any streaming result sets are open and in use on a given connection. Ensure that you have called .close() on any active streaming result sets before attempting more queries.
> ```
>
> PostgreSQL에서는 같은 코드가 통과했어요.

### 오래 걸리는 읽기는 끊어 읽는 쪽이 안전해요

키셋([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23|23장]])으로 1,000건씩 끊어 읽으면 쿼리는 101번이에요. 대신 트랜잭션이 짧고, 실패한 곳부터 이어 읽고, DB마다 다른 스트림 규칙도 필요 없어요.

| | 전부 목록으로 | 스트림 + `fetchSize` | 키셋으로 끊어 읽기 |
|---|---|---|---|
| 메모리 | 전체 | 조금 | 한 묶음 |
| 연결과 트랜잭션 | 짧아요 | **끝까지 하나를 쥐어요** | 묶음마다 새로 |
| 읽는 동안의 일관성 | 한 순간의 모습 | 한 순간의 모습 | **묶음마다 시점이 달라요** |
| 다시 시작 | 처음부터 | 처음부터 | 마지막 번호부터 |

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `batch_size`만 켜고 빨라졌다고 믿어요 | `IDENTITY`면 소용없고, MySQL이면 드라이버 옵션이 필요해요 | 바꾸기 전과 후를 재요 |
| Hibernate 로그의 `insert` 줄 수로 왕복을 세요 | 그 로그는 준비한 문장이에요. 드라이버의 왕복은 보이지 않아요 | 시간과 드라이버 기록을 봐요 |
| `clear`한 뒤에 앞에서 읽은 `Station`을 새 엔티티에 연결해요 | 준영속 객체예요 | 번호로 참조만 만들어(`getReference`) 연결해요 |
| 실패하면 처음부터 다시 돌려요 | 이미 들어간 행과 겹쳐요 | 진행 위치를 두거나, 다시 해도 결과가 같게 만들어요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 수백 건 저장 | `saveAll`이나 `persist` 반복으로 충분해요 |
| 수만 건 이상, 업무 규칙이 필요 | `persist` + 배치 + 드라이버 옵션 + 묶음 커밋 |
| 수만 건 이상, 단순 복사 | `StatelessSession` 또는 JDBC |
| DB 안에서 표끼리 옮기기 | `INSERT … SELECT` 한 문장. 자바로 가져오지 않는 것이 가장 빨라요 |
| 많이 읽어 파일로 | 키셋으로 끊어 읽기, 또는 스트림 + `fetchSize` |
| 수백만 건을 정기적으로 | 재시작과 이력을 관리해 주는 Spring Batch 같은 도구 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 100건을 복사하고 커밋한 다음, 진행 위치는 **다른 트랜잭션**에서 적게 바꿨어요. 그 사이에 서버가 꺼졌다면 다시 시작했을 때 무슨 일이 생길까요? [[JPA_연습문제#^ex-28|연습문제 28]] · [[JPA_연습문제_해설#^sol-28|해설 28]]

**면접 질문**: "JPA로 10만 건을 저장해야 한다면 어떻게 하시겠어요?"
- 꼬리 질문: 배치 크기, `clear` 주기, 트랜잭션 크기는 각각 무엇을 정하나요?
- 꼬리 질문: `saveAll`을 쓰면 SQL이 한 번 나가나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-28|면접 질문 28]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 메모리는 영속성 컨텍스트의 크기가, 속도는 묶어 보내기가, 복구는 트랜잭션의 크기가 정해요.
2. 묶어 보내기는 Hibernate 설정, 드라이버 옵션, 번호를 정하는 방법이 모두 맞아야 일어나요.
3. 진행 위치를 데이터와 같은 트랜잭션에 적으면 실패한 곳부터 정확히 이어 할 수 있어요.

**다음 장으로 넘어갈 기준**: "배치 100, clear 1,000, 커밋 10,000"이라는 설정을 보고 각각이 무엇을 정하는지 말할 수 있으면 돼요.

### 출처

- 배치 설정과 `flush`·`clear`: [Hibernate 7.4 사용자 안내서 JDBC batching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-jdbcbatch), [Batch inserts](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-session-batch-insert), [StatelessSession](https://docs.hibernate.org/orm/7.4/userguide/html_single/#_statelesssession)
- MySQL 드라이버의 문장 합치기와 흘려 받기: [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html), [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html)
- PostgreSQL 드라이버의 커서와 합치기: [Getting results based on a cursor](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor), [연결 옵션](https://jdbc.postgresql.org/documentation/use/)
- 직접 실행: `Ch28BatchTest` 8개 테스트를 두 DB에서 실행했어요. 시간과 메모리는 이 실습 환경의 값이에요

---

## 29장. 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? ^jpa-29

### 먼저 답부터

**JSON을 만드는 일은 엔티티의 게터를 전부 부르는 일이에요. 그래서 응답은 트랜잭션 안에서 만든 DTO로 내보내요.**

![[jpa-29-1_게터를_전부_불러요.svg]]

- 엔티티는 서비스 안에서만 쓰고, 밖으로는 **DTO만** 내보내요.
- OSIV를 켜면 서비스 뒤의 `SELECT`가 **조용히 숨어요.**
- "캐시"는 네 층이에요. 층마다 기억하는 것과 낡는 조건이 달라요.

### 어떤 일이 있었나요

> 컨트롤러에서 `Rental`을 그대로 돌려줬어요. JSON이 잘 나와서 배포했는데, 어떤 대여는 500 오류가 나고, 어떤 대여는 응답이 끝나지 않고, 화면에 없던 **`riderId`까지 밖으로** 나가고 있었어요.

이 장을 마치면 SQL이 서비스 안에서 나가는지 밖에서 나가는지 재고, OSIV를 켤지 끌지 근거를 가지고 정하고, 네 가지 캐시의 경계를 구분할 수 있어요.

먼저 알면 좋은 것: 지연 로딩과 프록시([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]), 트랜잭션의 경계([[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]])

### 눈으로 따라가기: 서비스가 끝난 뒤의 `SELECT`

**OSIV(Open Session In View)는** 영속성 컨텍스트를 요청이 시작될 때 열어서 응답이 끝날 때까지 닫지 않는 방식이에요. Spring Boot는 **기본으로 켜요.** 끄려면 `spring.jpa.open-in-view=false`를 적어요. 돌멩이 서비스 실습은 껐어요.

![[jpa-29-2_컨텍스트가_열린_구간.svg]]

#### 실행 직전: 어디서 `SELECT`가 나갈까요?

대여 두 건을 DTO로 바꿔 보여 줘요. 바꾸는 곳이 **컨트롤러**일 때와 **서비스**일 때, OSIV를 켰을 때와 껐을 때를 견줘요. 성공할지, 서비스가 끝난 뒤에 `SELECT`가 몇 번 나갈지 적어 보세요.

**코드: 엔티티를 DTO로 바꾸는 곳**

```java src=OsivScenarios#card
/** 화면에 필요한 것만 담은 응답이에요. 엔티티를 밖으로 내보내지 않아요. */
record RentalCard(String rentalId, String stationName, Instant startedUtc,
        Integer feeKrw, long paidKrw) {
    static RentalCard of(Rental r) {
        long paid = r.getAttempts().stream()
                .filter(a -> a.getPayState() == PayState.CAPTURED)
                .mapToLong(PaymentAttempt::getAmountKrw).sum();
        return new RentalCard(r.getId().getRentalId(), r.getStation().getNameKo(),
                r.getStartedUtc(), r.getFeeKrw(), paid);
    }
}
```

#### 실행 직후: 끄면 예외, 켜면 숨은 `SELECT` 네 번

![[jpa-29-3_서비스_밖의_SELECT.svg]]

OSIV를 끈 앱에서는 실수가 **바로 드러났어요.** 켠 앱에서는 성공했지만, 서비스 메서드만 재면 뒤의 네 번이 보이지 않아요.

**정확히 말하면** 늘어나는 것은 `SELECT`만이 아니에요. 켠 앱은 응답을 다 쓸 때까지 **DB 연결도** 쥐고 있어요. 느린 사용자에게 큰 응답을 보내는 동안에도요.

> [!quote]- 실행 기록 원본: 네 번의 요청
> **서비스**
>
> ```java src=OsivScenarios#services
> @Transactional(readOnly = true)
> public List<Rental> recentEntities() {   // 엔티티를 그대로 돌려줘요
>     return rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
> }
> 
> @Transactional(readOnly = true)
> public List<RentalCard> recentCards() {   // 트랜잭션 안에서 응답을 다 만들어요
>     return recentEntities().stream().map(RentalCard::of).toList();
> }
> 
> @Transactional(readOnly = true)
> // 결제가 한 건 있는 대여예요
> public Rental withPayments() {
>     return em.find(Rental.class, new RentalId("A", "R03"));
> }
> ```
>
> **컨트롤러**
>
> ```java src=OsivScenarios#controller
> @RestController static class RentalScreen {
>     private final Screens service;
>     RentalScreen(Screens service) { this.service = service; }
> 
>     @GetMapping("/lab/entity")
>     // 엔티티를 바로 JSON으로
>     List<Rental> entity() {
>         return measured(service::recentEntities);
>     }
> 
>     @GetMapping("/lab/entity-with-payments")
>     Rental entityWithPayments() { return measured(service::withPayments); }
> 
>     @GetMapping("/lab/convert-late")
>     List<RentalCard> convertLate() {
>         return measured(service::recentEntities).stream().map(RentalCard::of)
>                 .toList();
>     }   // 컨트롤러에서 변환
> 
>     @GetMapping("/lab/convert-inside")
>     // 서비스에서 변환
>     List<RentalCard> convertInside() {
>         return measured(service::recentCards);
>     }
> }
> ```
>
> **OSIV 끔, 컨트롤러에서 변환**
>
> ```text out=29-closed-convert-late
> LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R07' (no session)
> 
> [connection 획득]
> select … from rental → 2행
> [commit]
> [connection 반납]
> ---- 서비스 끝 ----
> ```
>
> **OSIV 켬, 컨트롤러에서 변환**
>
> ```text out=29-osiv-convert-late
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> [commit]
> ---- 서비스 끝 ----
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [connection 반납]
> ```
>
> **OSIV 켬, 서비스에서 변환**
>
> ```text out=29-osiv-convert-inside
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [commit]
> ---- 서비스 끝 ----
> [connection 반납]
> ```
>
> **OSIV 끔, 서비스에서 변환**
>
> ```text out=29-closed-convert-inside
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [commit]
> [connection 반납]
> ---- 서비스 끝 ----
> ```

### 서비스가 빨라졌다고 요청이 빨라진 것은 아니에요

OSIV를 켠 앱에서 두 구간을 따로 쟀어요. 200번의 중앙값이에요.

| DTO를 만든 곳 | 서비스 구간 | 요청 전체 |
|---|---|---|
| 컨트롤러 | `SELECT` 1번, **2.6ms** | `SELECT` 5번, 6.8ms |
| 서비스 | `SELECT` 5번, 4.8ms | `SELECT` 5번, **5.7ms** |

컨트롤러에서 변환하면 서비스 구간만 짧아져요. `SELECT` 네 번을 밖으로 미뤘을 뿐이에요. **두 구간을 함께 재세요.**

둘 다 `SELECT`는 다섯 번이에요. 변환하는 자리를 옮긴다고 N+1이 없어지지는 않아요. 그것은 조회를 바꿔야 줄어요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22|22장]], 아래 과제).

> [!quote]- 실행 기록 원본: 두 구간의 시간
> ```text out=29-measure
> convert-late    서비스 SELECT 1번 2.6ms / 전체 HTTP SELECT 5번 6.8ms (200번의 중앙값)
> convert-inside  서비스 SELECT 5번 4.8ms / 전체 HTTP SELECT 5번 5.7ms (200번의 중앙값)
> ```

### 엔티티를 그대로 내보내면 200인데 깨진 JSON이 가요

결제가 한 건 있는 대여를 OSIV를 켠 앱에서 바로 돌려줬어요.

![[jpa-29-4_서로를_가리켜요.svg]]

Jackson이 500단계에서 멈췄지만, 응답을 보내기 시작한 뒤라 이미 보낸 상태 코드를 되돌릴 수 없었어요. 받는 쪽은 **"성공인데 깨진 JSON"을** 받아요.

결제가 없는 대여는 JSON이 나왔어요. 그래도 문제가 셋이에요.

- **`riderId`가 나갔어요.** 아무도 내보내겠다고 정하지 않았는데요.
- **`hibernateLazyInitializer`라는** 정체 모를 필드가 있어요. 프록시([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]])의 내부예요.
- **엔티티의 필드 이름이 곧 API의 약속이** 됐어요. 필드 이름을 바꾸면 앱이 깨져요.

`@JsonIgnore`로 한쪽을 끊으면 멈추기는 해요. 하지만 화면마다 다른 모양이 필요할 때 엔티티 하나에 모든 화면의 사정이 쌓여요. 응답의 모양은 **응답 클래스가** 정하게 하세요.

> [!quote]- 실행 기록 원본: 엔티티를 그대로 돌려준 응답
> ```text out=29-osiv-entity
> 대여 두 건을 그대로
> 200 [{"attempts":[],"feeKrw":700,"id":{"tenantId":"A","rentalId":"R07"},"rideState":"CLOSED","riderId":"U1","startedUtc":"2026-05-18T15:00:00Z","station":{"id":{"tenantId":"A","stationId":"S1"},"nameKo":"가람역","hibernateLazyInitializer":{}},"stationId":"S1"},{"attempts":[],"feeKrw":0,"id":{"tenantId":"A","rentalId":"R05"},"rideState":"CLOSED","riderId":"U3","startedUtc":"2026-05-18T14:59:59Z","station"… (505글자)
> SELECT 5번
> 
> 결제가 있는 대여를 그대로
> 200 StreamConstraintsException: Document nesting depth (501) exceeds the maximum allowed (500, from `StreamWriteConstraints.getMaxNestingDepth()`) (through reference chain: pebble.rental.Rental["attempts"]->java.util.Collections$UnmodifiableList[0]->mo…
> ```
>
> **OSIV를 끈 앱에서는**
>
> ```text out=29-closed-entity
> 대여 두 건을 그대로
> 500 LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R07' (no session)
> SELECT 1번
> 
> 결제가 있는 대여를 그대로
> 500 LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R03' (no session)
> ```

### 요청이 많은 API라면 OSIV를 꺼요

| | 켬(Boot 기본) | 끔 |
|---|---|---|
| 서비스 밖 지연 로딩 | 조용히 `SELECT`가 나가요 | 예외로 바로 드러나요 |
| DB 연결을 쥐는 시간 | **응답이 끝날 때까지** | 트랜잭션 동안만 |
| 필요한 준비 | 없어요 | 서비스에서 필요한 것을 다 읽어요 |
| 어울리는 곳 | 화면을 서버에서 그리는 작은 관리 도구 | 요청이 많은 API |

돌멩이 서비스는 API 서버라 껐어요. 이미 켜서 운영하던 앱이라면 바로 끄지 마세요. 먼저 서비스 밖에서 나가는 SQL을 찾아 안으로 옮긴 다음 꺼요.

### "캐시를 켜면 되지 않나요?" 어느 캐시인지부터 정해요

![[jpa-29-5_캐시가_사는_곳.svg]]

| 층 | 기간과 켜는 법 | 막아 주는 조회 |
|---|---|---|
| 1차 캐시 | 영속성 컨텍스트 하나. 늘 켜져 있어요 | 같은 컨텍스트의 `find` |
| 2차 캐시 | 앱 전체. 설정과 `@Cacheable`이 필요해요 | 다른 트랜잭션의 `find` |
| 쿼리 캐시 | 앱 전체. 쿼리마다 켜요 | **똑같은** 조건의 조회 |
| 애플리케이션 캐시 | 우리가 정해요(`@Cacheable`, Redis) | 서비스 호출 자체 |

2차 캐시의 `@Cacheable`은 표준(`jakarta.persistence`)이고, 애플리케이션 캐시의 `@Cacheable`은 Spring의 것이에요. **이름만 같고 다른 애너테이션이에요.** 애플리케이션 캐시는 Redis처럼 앱 밖에 둘 수도 있어요.

### 쿼리 캐시는 바뀐 표 앞에서 약해요

"도심"이라는 이름의 지역을 찾는 쿼리를 캐시했어요. 그 뒤 **"강변"의** 이름을 바꿨더니 "도심"을 찾는 쿼리도 다시 나갔어요. 쿼리 캐시는 그 표에 무엇이든 바뀌면 모두 버려요. 자주 바뀌는 표에는 거의 도움이 안 돼요.

더 위험한 것은 **버리지 않을 때**예요.

![[jpa-29-6_캐시가_모르는_변경.svg]]

앱이 두 대일 때 다른 앱의 변경도 마찬가지예요. 그래서 여러 대가 함께 쓰는 캐시가 필요해요.

**순서는 이래요.** 먼저 쿼리를 고쳐요. 그래도 느리면 지역 목록처럼 거의 안 바뀌고 자주 읽는 것만 캐시해요.

- 애플리케이션 캐시에는 **엔티티가 아니라 DTO를** 넣어요. 엔티티를 넣으면 다음 요청에서 준영속 객체가 나와 지연 로딩이 깨져요.
- 잔액이나 자전거 상태처럼 **틀리면 안 되는 값은** 캐시로 판단하지 않아요.

> [!quote]- 실행 기록 원본: 세 가지 캐시가 막은 `SELECT`
> **쿼리 캐시 켜기**
>
> ```java src=Ch29QueryCacheTest#query-cache
> em.createQuery("select z from Zone z where z.name = '도심'", Zone.class)
>         // 이 쿼리의 결과를 기억해 줘
>         .setHint("org.hibernate.cacheable", true).getResultList();
> ```
>
> **결과**
>
> ```text out=29-caches
> 같은 트랜잭션에서 find 두 번: SELECT 1번
> 새 트랜잭션에서 find: SELECT 0번
> 조건 조회 (쿼리 캐시를 켬): SELECT 1번
> 새 트랜잭션에서 같은 조건 조회: SELECT 0번
> 강변의 이름을 엔티티로 바꿈: SELECT 1번
> 다시 같은 조건 조회: SELECT 1번
> JDBC로 바꾼 뒤 같은 조건 조회: SELECT 0번
>   DB에는 도심이 2곳, 받은 결과는 1곳
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `LazyInitializationException`을 없애려고 OSIV를 다시 켜요 | 예외가 조용한 추가 `SELECT`로 바뀔 뿐이에요 | 서비스 안에서 DTO를 만들어요 |
| 요청 본문을 엔티티로 받아요 | 보내지 않은 필드는 `null`이 되고, 권한이나 버전까지 바꿀 수 있어요 | 받는 것도 DTO로 받아요 |
| OSIV를 켠 채 컨트롤러에서 엔티티를 바꿔요 | 트랜잭션이 없어 저장되지 않아요. 그런데 뒤이어 다른 서비스를 부르면 그 변경이 **함께 저장될 수** 있어요 | 변경은 서비스의 트랜잭션 안에서만 해요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 목록 응답 | 쿼리에서 바로 DTO([[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]]) |
| 엔티티의 업무 규칙으로 계산한 응답 | 서비스 안에서 DTO로 변환 |
| 수정 뒤 돌려줄 값 | 트랜잭션 안에서 필요한 값만 담은 DTO |
| 거의 안 바뀌는 코드표 | 애플리케이션 캐시에 DTO |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 최근 대여 카드 목록을 `SELECT` 한 번으로 만들어 보세요. 결제가 없는 대여의 결제 성공액은 0이어야 해요. [[JPA_연습문제#^ex-29|연습문제 29]] · [[JPA_연습문제_해설#^sol-29|해설 29]]

**면접 질문**: "OSIV가 무엇이고, 켜는 것과 끄는 것 중 무엇을 고르시겠어요?"
- 꼬리 질문: 엔티티를 그대로 응답하면 어떤 문제가 생기나요?
- 꼬리 질문: 2차 캐시와 쿼리 캐시는 무엇이 다른가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-29|면접 질문 29]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. JSON 변환은 게터를 모두 부르는 일이라, 응답은 트랜잭션 안에서 만든 DTO로 내보내요.
2. OSIV는 지연 로딩을 살려 주는 대신 연결을 오래 쥐고, 서비스 밖의 SQL을 숨겨요.
3. 캐시마다 기억하는 것과 낡는 조건이 달라서, 이름이 아니라 층으로 말해야 해요.

**다음 장으로 넘어갈 기준**: 우리 API 하나를 골라 서비스가 끝난 뒤의 `SELECT` 수를 셀 수 있으면 돼요.

### 출처

- OSIV가 기본으로 켜지고 끄는 방법: [Spring Boot 4.1 Open EntityManager in View](https://docs.spring.io/spring-boot/4.1/reference/data/sql.html#data.sql.jpa-and-spring-data.open-entity-manager-in-view)
- 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함): [Hibernate 7.4 사용자 안내서 Caching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching), [Query cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-query)
- 표준의 캐시 설정: [Jakarta Persistence 3.2 명세 3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061)
- 직접 실행: OSIV를 끈 앱과 켠 앱에서 `OsivScenarios`의 테스트 3개씩, `Ch29QueryCacheTest` 1개를 두 DB에서 실행했어요. 시간은 이 실습 환경의 값이에요

---

## 30장. 배포 후 매핑과 데이터가 어긋나지 않게 하려면? ^jpa-30

### 먼저 답부터

**표를 먼저 넉넉하게 바꾸고, 새 앱을 올리고, 옛 앱을 모두 내린 다음에 표를 조여요.**

![[jpa-30-1_두_앱이_함께_쓰는_표.svg]]

- 배포하는 몇 분 동안에는 **옛 앱과 새 앱이 같은 표를** 써요.
- 표를 바꾸는 일은 한 번이 아니라 **늘리기, 채우기, 조이기** 세 번이에요.
- 표를 바꾼 기록은 파일로 남기고, 이미 실행한 파일은 고치지 않아요.

### 어떤 일이 있었나요

> 공지에 분류를 붙이려고 `category` 열을 추가했어요. 테스트는 모두 통과했고 배포도 끝났어요. 그런데 배포가 진행되던 3분 동안 **공지 저장이 전부 실패했어요.** 새 앱에는 아무 오류가 없었는데요.

서버가 여러 대면 한 대씩 바꿔요. 그동안에는 옛 코드와 새 코드가 함께 돌아요. 엔티티만 보면 이 시간이 보이지 않아요.

이 장을 마치면 앱을 끄지 않고 표를 바꾸는 순서를 짤 수 있어요. 이력 칸, 지운 척하기, 지역 구분, 오래된 데이터처럼 **운영하면서 생기는 매핑**을 어디까지 믿어도 되는지, 코틀린으로 옮길 때 무엇이 달라지는지도 알게 돼요.

먼저 알면 좋은 것: 매핑 검증([[JPA-3부_정확한_엔티티와_키_설계#^jpa-08|08장]]), 벌크 수정([[JPA-7부_쓰기_경계와_동시성#^jpa-27|27장]])

### 눈으로 따라가기: 늘리고, 채우고, 마지막에 조여요

같은 표를 두 앱이 어떻게 보는지 엔티티 두 개로 흉내 냈어요.

**코드: 옛 앱의 엔티티와 새 앱의 엔티티**

```java src=Ch30MigrationTest#versions
// 지금 돌고 있는 앱: category를 몰라요
@Entity(name = "OldNotice") @Table(name = "notice") static class OldNotice {
    @Id Long id;
    @Column(length = 40, nullable = false) String title;
    OldNotice() {}
    OldNotice(Long id, String title) { this.id = id; this.title = title; }
}
// 새로 배포할 앱
@Entity(name = "NewNotice") @Table(name = "notice") static class NewNotice {
    @Id Long id;
    @Column(length = 40, nullable = false) String title;
    @Column(length = 20) String category;
    NewNotice() {}
    NewNotice(Long id, String title, String category) {
        this.id = id;
        this.title = title;
        this.category = category;
    }
}
```

#### 실행 직전: 옛 앱의 저장은 성공할까요?

`category`를 **필수 열로 한 번에** 추가한 표와, **비어도 되는 열로** 추가한 표가 있어요. 두 표에 옛 앱(`OldNotice`)이 글을 저장해요. 각각 성공할까요?

#### 실행 직후: 한 번에 바꾼 표에서는 옛 앱이 멈췄어요

```text out=30-expand
[한 번에] 비어 있으면 안 되는 열을 추가
  옛 앱: 저장 실패 - SQLException: Field 'category' doesn't have a default value
[나눠서] 비어 있어도 되는 열을 추가하고 있던 행을 채움
  옛 앱: 저장 성공
  새 앱: 저장 성공
  표의 내용 [1 일반, 2 (빈 칸), 3 행사]
```

옛 앱의 `INSERT`에는 `category`가 없어요. 필수 열인데 값도 기본값도 없으니 DB가 거절해요. 나눠서 바꾼 표에서는 둘 다 성공했고, 대신 옛 앱의 글에 빈 칸이 남았어요. 그래서 채우기를 **두 번** 해요.

![[jpa-30-2_늘리고_채우고_조이기.svg]]

**정확히 말하면** 표의 모양을 바꾸는 일을 **스키마 이관**(schema migration), 늘리기와 조이기를 나누는 방법을 확장과 축소(expand and contract)라고 해요. 조건은 하나예요. **어느 순간에 멈춰도 지금 돌고 있는 모든 앱이 읽고 쓸 수 있어야 해요.**

"기본값을 계속 두면 안 되나요?" 돼요. 옛 앱의 글이 모두 '일반'이어도 괜찮다면 `DEFAULT`를 남겨 두는 것이 더 간단해요. 값을 앱이 계산해야 하거나, 빠뜨린 것을 오류로 알고 싶을 때 나눠서 바꿔요.

### 이미 실행한 파일은 고치지 말고 새 파일을 더해요

**Flyway**는 번호가 붙은 SQL 파일을 순서대로 한 번씩 실행하고, 실행한 기록을 DB 안의 표에 남기는 도구예요. 기록에는 파일 내용으로 만든 숫자인 **체크섬**(checksum, 파일의 지문)도 있어요.

![[jpa-30-3_파일의_지문.svg]]

멈추는 것은 고장이 아니라 보호예요. 이미 실행한 DB는 `VARCHAR(40)`이고 새로 만든 DB만 `VARCHAR(80)`이면, 같은 앱이 서버마다 다르게 움직여요.

Hibernate의 `ddl-auto=update`로는 대신할 수 없어요. 없는 표와 열은 만들지만, 있던 행을 채우거나 언제 무엇을 바꿨는지 남기지 못해요.

운영에서는 **표는 Flyway가 바꾸고, Hibernate는 `validate`로 확인만** 해요. 다만 `validate`는 길이와 필수 여부까지 견주지는 않아서([[JPA-3부_정확한_엔티티와_키_설계#^jpa-08|08장]]), 실제 DB로 저장해 보는 테스트가 함께 있어야 해요.

> [!quote]- 실행 기록 원본: 실행한 파일을 고쳤을 때
> ```text out=30-edited
> FlywayValidateException: Validate failed: Migrations have failed validation / Migration checksum mismatch for migration version 1 / -> Applied to database : -1842234120
> ```

### 이관이 중간에 실패하면 DB마다 남는 것이 달라요

한 파일에 두 문장을 넣고 둘째를 일부러 틀리게 썼어요. 첫 문장은 `memo` 열을 추가해요.

![[jpa-30-4_중간에_실패한_이관.svg]]

MySQL에서 표를 바꾸는 문장(DDL)은 진행 중이던 트랜잭션을 **저절로 커밋해요.** 그래서 앞 문장을 되돌릴 방법이 없어요. PostgreSQL은 대부분의 DDL을 트랜잭션 안에서 되돌려요. `CREATE INDEX CONCURRENTLY`처럼 트랜잭션 안에서 못 쓰는 예외도 있어요.

MySQL은 다시 실행해도 앞으로 나가지 않아요. 고치는 순서는 이래요.

1. 남은 `memo` 열을 **사람이 확인하고** 지워요.
2. `flyway repair`로 이력의 실패 기록을 지워요. 이력만 정리할 뿐 **남은 열은 지워 주지 않아요.**
3. 파일을 고쳐 다시 실행해요.

처음부터 **파일 하나에 바꾸는 문장 하나만** 넣으면 반만 바뀐 상태가 생기지 않아요.

> [!quote]- 실행 기록 원본: 중간에 실패한 이관을 다시 실행했을 때
> **MySQL**
>
> ```text out=30-halfway
> 이관 실패: FlywayMigrateException
> notice의 열: id, title, memo
> 이력: [V1 성공=1, V2 성공=0]
> 다시 실행: FlywayValidateException: Validate failed: Migrations have failed validation / Detected failed migration to version 2 (memo and color). / Please remove any half-completed …
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/30-halfway
> 이관 실패: FlywayMigrateException
> notice의 열: id, title
> 이력: [V1 성공=t]
> 다시 실행: FlywayMigrateException: Failed to execute script V2__memo_and_color.sql / ----------------------------------------------- / SQL State  : 42701
> ```

> [!warning] 큰 표의 변경은 시간도 재야 해요
> 이 실험의 표는 한 행이에요. 수천만 행이면 열을 더하거나 필수로 바꾸는 동안 표가 잠기거나 복사될 수 있어요. DB 버전과 문장 종류마다 달라서, 운영과 비슷한 크기의 사본에서 먼저 재 보세요. 이 교재에서는 재지 않았어요.

### 이름을 적지 않으면 규칙이 이름을 정해요

**명명 규칙**(naming strategy)이라는 설정이 자바 이름을 표의 이름으로 바꿔요. 같은 엔티티를 두 규칙으로 만들었어요.

| 자바 이름 | 그대로 쓰는 규칙 | 밑줄로 바꾸는 규칙 |
|---|---|---|
| `StationLog` | `StationLog` | `station_log` |
| `stationName` | `stationName` | `station_name` |
| `feeKRW` | `feeKRW` | **`feekrw`** |

대문자가 이어지면 규칙이 나눌 곳을 못 찾아요. **헷갈릴 이름은 `@Column(name = "fee_krw")`로 직접 적어요.** Hibernate만 따로 쓰던 앱에 Spring Boot를 붙이면 규칙이 바뀌어 모든 열 이름이 어긋날 수도 있어요.

> [!quote]- 실행 기록 원본: 두 규칙이 만든 표
> ```text out=30-naming
> PhysicalNamingStrategyStandardImpl
>   create table StationLog (feeKRW integer, id bigint not null, stationName varchar(255), primary key (id))
> PhysicalNamingStrategySnakeCaseImpl
>   create table station_log (feekrw integer, id bigint not null, station_name varchar(255), primary key (id))
> ```

> [!note]- 더 깊이: Boot 4.1의 기본 규칙 이름이 문서와 코드에서 달라요
> 확인한 Spring Boot 4.1.3의 소스는 기본값으로 `PhysicalNamingStrategySnakeCaseImpl`(Hibernate의 클래스)을 써요. 같은 버전의 안내 문서에는 예전 이름인 `CamelCaseToUnderscoresNamingStrategy`가 남아 있었어요(2026-12-23 확인). 바뀌는 결과는 위 표와 같지만, 규칙을 직접 지정할 때는 소스에 있는 이름을 쓰세요.

### 만든 사람과 고친 사람은 저장 직전에 채워져요

누가 언제 만들고 고쳤는지 적는 일을 **감사**(auditing)라고 해요.

![[jpa-30-5_감사_칸이_바뀌는_순간.svg]]

초록 칸은 앱이 아무것도 적지 않았는데 채워졌어요. U3이 같은 글을 넣었을 때는 바뀐 것이 없어서 고친 사람도 그대로예요. 문제는 벌크예요. 글은 바뀌었는데 고친 사람은 여전히 U2예요.

**정확히 말하면** JPA는 엔티티를 저장하거나 고치기 직전에 약속된 메서드를 불러 줘요. 이것이 **생명주기 콜백**(lifecycle callback)이에요. Spring Data JPA는 `@PrePersist`와 `@PreUpdate` 콜백에서 네 칸을 채워요. JPQL 벌크 수정, 네이티브 SQL, 다른 프로그램의 수정은 **콜백을 거치지 않아요.**

**코드: 네 칸을 채우는 엔티티**

```java src=Ch30AuditTest#audited
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)   // 저장 직전에 아래 칸을 채워 줘요
abstract static class Audited {
    @CreatedDate @Column(updatable = false) Instant createdAt;
    @CreatedBy @Column(updatable = false, length = 24) String createdBy;
    @LastModifiedDate Instant updatedAt;
    @LastModifiedBy @Column(length = 24) String updatedBy;
}

@Entity(name = "Guide") static class Guide extends Audited {
    @Id Long id;
    String text;
    @Version Integer version;   // 새 객체인지 알려 주는 역할도 해요(5장)
    Guide() {}
    Guide(Long id, String text) { this.id = id; this.text = text; }
}
```

벌크 수정이 필요하면 `set g.updatedBy = :who, g.updatedAt = :now, g.version = g.version + 1`까지 **직접** 적으세요. 이 네 칸은 "마지막에 고친 사람"만 알려 줘요. 무엇을 무엇으로 바꿨는지 남기려면 변경 기록을 쌓는 표가 따로 있어야 해요.

> [!note]- 더 깊이: 콜백 안에서 하지 말아야 할 일
> 명세는 콜백 메서드에서 `EntityManager`나 쿼리를 부르거나, 다른 엔티티에 손대거나, 관계를 바꾸지 말라고 해요. 저장하는 도중에 다시 저장을 시작하는 셈이라 구현체마다 결과가 다를 수 있어서예요. 알림 보내기 같은 바깥일은 커밋 뒤에 하세요([[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]]).

> [!quote]- 실행 기록 원본: 네 번의 변경
> ```text out=30-audit
> U1이 만듦       만든 사람 U1 2026-05-18, 고친 사람 U1 2026-05-18, 버전 0, 글 '헬멧을 쓰세요'
> U2가 고침       만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '헬멧을 꼭 쓰세요'
> U3이 같은 값    만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '헬멧을 꼭 쓰세요'
> U3이 벌크로     만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '벌크'
> ```

### 지운 척한 행은 표에 그대로 남아요

지우지 않고 "지움" 표시만 하는 방법을 **논리 삭제**(soft delete)라고 해요. Hibernate의 `@SoftDelete`를 붙이면 `remove`가 `delete` 대신 `update`를 내보내고, 조회에는 `deleted=false`를 붙여요.

![[jpa-30-6_지운_척한_행.svg]]

표의 유일 제약은 "지움" 표시를 모르고 행만 세요. 그래서 **살아 있는 행끼리만** 겹치지 않게 제약을 바꿔야 해요. 방법은 DB마다 달라요.

- **MySQL**: 지운 행에서 `NULL`이 되는 계산 열을 만들고, 거기에 유일 인덱스를 걸어요. `NULL`끼리는 겹쳐도 돼요.
- **PostgreSQL**: 조건이 붙은 유일 인덱스를 써요.

**정확히 말하면** `deleted=false`는 Hibernate가 만드는 SQL에만 붙어요. 네이티브 SQL과 다른 프로그램에는 지운 행이 그대로 보여요. 개인정보를 지워 달라는 요청에 `deleted=true`만 적으면 **지운 것이 아니에요.**

> [!quote]- 실행 기록 원본: 지운 쿠폰과 유일 제약
> ```java src=Ch30SoftDeleteTest#soft-delete
> @Entity(name = "Coupon") @SoftDelete   // deleted 열을 만들고 관리해 줘요
> @Table(uniqueConstraints = @UniqueConstraint(name = "uk_coupon_code",
>         columnNames = "code"))
> static class Coupon {
>     @Id Long id;
>     @Column(length = 20) String code;
>     Coupon() {}
>     Coupon(Long id, String code) { this.id = id; this.code = code; }
> }
> ```
>
> **DB마다 다른 제약**
>
> ```java src=Ch30SoftDeleteTest#active-unique
> if (LabDb.isMySql()) {
>     v.jdbc.execute("alter table Coupon drop index uk_coupon_code");
>     v.jdbc.execute("alter table Coupon add column active_code varchar(20) generated always as (if(deleted, null, code))");
>     // NULL끼리는 겹쳐도 돼요
>     v.jdbc.execute("create unique index uk_coupon_active "
>             + "on Coupon (active_code)");
> } else {
>     v.jdbc.execute("alter table Coupon drop constraint uk_coupon_code");
>     v.jdbc.execute("create unique index uk_coupon_active on Coupon (code) "
>             + "where not deleted");
> }
> ```
>
> **결과**
>
> ```text out=30-soft-delete
>  1  select c1_0.id,c1_0.code from Coupon c1_0 where c1_0.deleted=false and c1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Coupon set deleted=true where id=? and deleted=false
>       바인딩 1  → 바뀐 행 1
>  3  [commit]
>  4  select count(c1_0.id) from Coupon c1_0 where c1_0.deleted=false
>       → 읽은 행 1
>  5  [commit]
> JPQL로 센 쿠폰 0개, 표의 행 1개
> 같은 코드로 다시 만들기: SQLIntegrityConstraintViolationException
> 제약을 바꾼 뒤 다시 만들기: 성공
> 살아 있는 코드와 겹치기: SQLIntegrityConstraintViolationException
> ```

> [!note]- 더 깊이: 논리 삭제 엔티티는 LAZY로 가리킬 수 없어요
> `@SoftDelete`가 붙은 엔티티를 `@ManyToOne(fetch = LAZY)`로 가리키면 앱이 시작할 때 멈췄어요. 대역 객체를 만들려면 그 행이 살아 있는지 알아야 하는데, 읽지 않고는 알 수 없어서예요.
>
> ```text out=30-soft-delete-lazy
> UnsupportedMappingException: To-one attribute (Usage.coupon) cannot be mapped as LAZY as its associated entity is defined with @SoftDelete
> ```
>
> 연관이 많은 엔티티라면 `@SoftDelete`보다 `cancelledAt` 같은 **업무 상태 열**을 직접 두고 조회 조건에 적는 편이 나을 때가 많아요. 사용자가 보는 "취소"와 운영자가 보는 "숨김"도 구분돼요.

### 지역 조건은 저절로 붙지만, 직접 쓴 SQL에는 안 붙어요

돌멩이 서비스는 A 지역과 B 지역의 데이터가 한 표에 있어요. `@TenantId`를 붙이면 Hibernate가 지금 접속한 지역을 넣고, 조회에도 조건을 붙여요.

![[jpa-30-7_지역_조건이_붙는_곳.svg]]

`@TenantId`는 빠뜨림을 줄여 주는 장치이지 **잠금장치가 아니에요.** 지역을 넘는 조회가 보안 사고라면 한 겹 더 두세요. 키와 외래 키에 `tenant_id`를 넣거나([[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]), 네이티브 SQL을 따로 검토하거나, DB의 행 단위 권한 기능을 써요. 유일 제약도 `(code)`가 아니라 `(tenant_id, code)`여야 두 지역이 같은 코드를 쓸 수 있어요.

이 교재의 핵심 실습은 `tenant_id`를 복합 키에 넣는 방법을 썼어요. 조건이 눈에 보여서 배우기에 좋고, 다른 지역의 번호로는 아예 연결할 수 없어요.

> [!quote]- 실행 기록 원본: B로 접속한 세 가지 조회
> ```java src=Ch30SoftDeleteTest#tenant
> @Entity(name = "Dock") static class Dock {
>     @Id Long id;
>     @TenantId String tenantId;   // Hibernate가 채우고, 조건으로도 붙여요
>     String name;
>     Dock() {}
>     Dock(Long id, String name) { this.id = id; this.name = name; }
> }
> ```
>
> **결과**
>
> ```text out=30-tenant
> B로 접속: find(A의 1번) = null
> B로 접속: JPQL [강변]
> B로 접속: 네이티브 [가람역, 강변]
>  1  select d1_0.id,d1_0.name,d1_0.tenantId
>       from Dock d1_0
>       where d1_0.id=? and d1_0.tenantId = ?
>       바인딩 1 | B  → 읽은 행 0
>  2  select d1_0.name from Dock d1_0 where d1_0.tenantId = ?
>       바인딩 B  → 읽은 행 1
>  3  select name from Dock order by id
>       → 읽은 행 2
>  4  [commit]
> ```

### 오래된 행은 조금씩 나눠 지워요

2026년 1월 1일보다 오래된 접속 기록은 지우기로 했어요. `DELETE` 한 문장으로 지우면 끝날 때까지 2,500행을 모두 잠그고 있어요.

![[jpa-30-8_나눠_지우기.svg]]

커밋할 때마다 잠금을 놓아서 사이사이에 다른 요청이 일해요. 중간에 멈춰도 남은 것 중에서 고르니 **다시 실행하면 돼요.** 조건에 쓰는 날짜 열에는 인덱스가 있어야 매번 전체를 뒤지지 않아요.

**얼마 동안 보관할지, 지워도 되는 데이터인지**는 코드가 아니라 서비스의 약속과 법이 정해요. 결제 기록처럼 보관 의무가 있는 데이터는 담당자에게 확인하세요. 행이 수억 개면 날짜별로 표를 나눠 두고(파티션) 통째로 떼어 내는 방법도 있어요. 이 교재에서는 실행하지 않았어요.

> [!quote]- 실행 기록 원본: 0행이 나올 때까지 지우기
> ```java src=Ch30SoftDeleteTest#retention
> LocalDate keepFrom = LocalDate.of(2026, 1, 1);
> int deleted;
> do {
>     deleted = v.call(em -> {
>         List<Long> ids = em.createQuery("select a.id from AccessLog a "
>                 + "where a.day < :keepFrom order by a.id", Long.class)
>                 .setParameter("keepFrom", keepFrom).setMaxResults(1_000)
>                 .getResultList();
>         return ids.isEmpty() ? 0
>                 : em.createQuery("delete from AccessLog a "
>                         + "where a.id in :ids").setParameter("ids", ids)
>                         .executeUpdate();
>     });   // 1,000건마다 커밋해서 잠금을 짧게 쥐어요
> } while (deleted > 0);
> ```
>
> **결과**
>
> ```text out=30-retention
> 지운 행 1000
> 지운 행 1000
> 지운 행 500
> 지운 행 0
> 커밋 4번, 남은 행 500
> ```

### 코틀린 엔티티에는 플러그인 한 줄이 필요해요

JPA는 엔티티에 **인자 없는 생성자**가 있어야 하고, 지연 로딩 대역(프록시)을 만들려면 **상속할 수 있는 클래스**여야 해요. 코틀린은 둘 다 기본값이 반대예요. 생성자는 적은 대로만 생기고, 클래스는 `final`이에요.

![[jpa-30-9_코틀린_플러그인.svg]]

"플러그인 없음"의 값은 서로 다른 두 클래스로 확인했어요. 생성자가 없는 클래스는 조회가 **실패했어요.** 모든 값에 기본값을 줘서 생성자가 생긴 클래스는 조회가 됐지만, `final`이라 `LAZY`가 듣지 않았어요. **오류가 안 나는 쪽이 더 위험해요.** 조용히 `SELECT`만 늘어나니까요.

**정확히 말하면** `org.jetbrains.kotlin.plugin.jpa` 플러그인이 인자 없는 생성자를 넣어 줘요. 코틀린 2.3.20부터는 클래스를 여는 일까지 함께 해요. 그 전 버전에서는 `plugin.allopen`에 `@Entity`, `@MappedSuperclass`, `@Embeddable`을 직접 적어야 해요. 이 실습은 2.3.21로 확인했어요.

**`String`에도 `NULL`이 들어와요.** Hibernate는 코틀린 생성자를 거치지 않고 필드에 값을 넣어서 `null` 검사가 일어나지 않아요. 조회는 성공하고 **그 값을 쓰는 먼 곳에서** 터져요. 열에 `NOT NULL`이 없으면 필드는 `String?`로 적으세요.

> [!quote]- 실행 기록 원본: 플러그인이 없을 때, 있을 때, 그리고 `NULL`
> **플러그인 없음**
>
> ```text out=30-kotlin-plain
> PlainRider: 인자 없는 생성자 false, final true
> find: InstantiationException: No default constructor for entity 'pebble.ktplain.PlainRider'
> DefaultRide: find 뒤 LAZY 연관을 읽었나 true, SELECT 2번
> ```
>
> **`plugin.jpa` 있음**
>
> ```text out=30-kotlin-plugin
> KtRider: 인자 없는 생성자 true, final false
> KtRide: 인자 없는 생성자 true, final false
> find 뒤 LAZY 연관을 읽었나 false, SELECT 1번
> ```
>
> **`String` 필드에 들어온 `NULL`**
>
> ```text out=30-kotlin-null
> find는 성공했어요
> name.length: NullPointerException
> ```

### data class는 엔티티로 쓰지 않아요

`data class`는 적은 값이 모두 같으면 같은 객체로 봐요. 응답이나 조건을 담는 데는 편하지만, 엔티티는 저장하면서 값이 바뀌어요.

![[jpa-30-10_집합에서_사라진_엔티티.svg]]

문제가 둘 더 있어요.

- 로그에 객체를 찍었을 뿐인데 `toString`이 **연관까지 읽어** `SELECT`가 한 번 늘었어요.
- `copy(memo = "휴가")`로 바꾼 내용은 저장되지 않았어요. `copy`가 만든 것은 **관리되지 않는 새 객체**예요.

**코드: 권하는 모양**

```kotlin src=Ch30KotlinTest#better-entity
// 권하는 모양: 일반 클래스 + 번호로 비교
@Entity(name = "BetterRide")
class BetterRide(memo: String, rider: KtRider) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set
    var memo: String = memo
        protected set   // 바꾸는 길을 메서드로 좁혀요
    @ManyToOne(fetch = FetchType.LAZY)
    var rider: KtRider = rider
        protected set

    fun rewrite(text: String) { memo = text.trim() }

    override fun equals(other: Any?): Boolean = this === other
            || (other is BetterRide && Hibernate.getClass(this) == Hibernate.getClass(other)
                && id != null && id == other.id)
    override fun hashCode(): Int = BetterRide::class.java.hashCode()
    override fun toString(): String = "BetterRide(id=$id)"   // 연관은 넣지 않아요
}
```

같은 행인지는 번호로 판단하고, 해시 값은 저장 전후로 바뀌지 않게 고정해요. 자바에서 정한 규칙과 같아요([[JPA-3부_정확한_엔티티와_키_설계#^jpa-10|10장]]).

> [!quote]- 실행 기록 원본: `data class` 엔티티
> ```text out=30-kotlin-data
> toString: SELECT 1번에서 2번으로
> 저장한 뒤 집합에 있나: data class false
>                       일반 클래스 true
> copy로 바꾼 뒤 DB의 메모: 출근
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 열 이름을 한 번에 바꿔요 | `RENAME COLUMN`이 끝나는 순간 옛 앱의 조회가 모두 실패해요 | 새 열 추가, 둘 다 쓰기, 옮기기, 옛 열 지우기로 배포를 나눠요 |
| 이관 파일 안에서 엔티티 클래스를 써요 | 1년 뒤 새 DB를 만들 때 **1년 뒤의 엔티티**로 실행돼요 | 그 시점의 표만 아는 SQL로 써요 |
| 논리 삭제를 모든 표에 켜요 | 유일 제약, 연관, 통계 SQL이 모두 조건 하나를 더 기억해야 해요 | 되살리거나 보여 줄 이유가 있는 표에만 써요 |
| 조이기까지 한 번에 배포해요 | 새 앱에서 문제가 나오면 옛 앱으로 못 돌아가요 | 되돌릴 일이 없다고 판단한 뒤, 하루 이틀 지나 조여요 |

### 더 나은 선택

| 하려는 일 | 먼저 고를 방법 | 대가와 미룰 조건 |
|---|---|---|
| 필수 열 추가 | 늘리기, 채우기, 배포, 다시 채우기, 조이기 | 배포가 두세 번. 앱을 잠깐 꺼도 되는 내부 도구라면 한 번에 해도 돼요 |
| 표의 모양 관리 | Flyway로 바꾸고 `validate`로 확인 | 파일이 쌓여요. 혼자 만드는 첫 주에는 `create`로 시작해도 돼요 |
| 고친 사람 남기기 | 감사 콜백 네 칸 | 벌크와 SQL은 직접 적어야 해요. 전체 이력이 필요하면 이력 표 |
| 지운 것 되살리기 | 업무 상태 열(`cancelledAt`) | 조회마다 조건을 적어요. 표시가 단순하고 연관이 적으면 `@SoftDelete` |
| 지역 나누기 | 키에 `tenant_id`, 유일 제약에도 포함 | 매핑이 길어져요. 이미 단일 키라면 `@TenantId`와 네이티브 SQL 검토 |
| 코틀린 엔티티 | 일반 클래스 + `plugin.jpa` | `data class`는 DTO에만 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 늘리고 채운 다음 옛 앱이 글을 하나 더 저장했어요. 이때 바로 `NOT NULL`로 바꾸면 어떻게 될까요? 성공시키려면 무엇을 먼저 해야 할까요? [[JPA_연습문제#^ex-30|연습문제 30]] · [[JPA_연습문제_해설#^sol-30|해설 30]]

**면접 질문**: "서비스를 멈추지 않고 필수 열을 추가해야 해요. 어떤 순서로 하시겠어요?"
- 꼬리 질문: 이관 파일이 중간에 실패하면 MySQL과 PostgreSQL에서 무엇이 다른가요?
- 꼬리 질문: 논리 삭제를 쓰면 유일 제약에 어떤 문제가 생기나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-30|면접 질문 30]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 배포 중에는 두 버전이 함께 도니까, 스키마는 지금 도는 모든 버전이 읽고 쓸 수 있는 순서로 바꿔요.
2. MySQL의 DDL은 저절로 커밋되어 되돌릴 수 없으니, 이관 파일 하나에 변경 하나만 넣어요.
3. 감사 콜백, `@SoftDelete`, `@TenantId`는 Hibernate를 거친 SQL에만 듣고, 벌크와 네이티브 SQL은 직접 챙겨야 해요.

**다음 장으로 넘어갈 기준**: "`name_ko` 열을 `name`으로 바꿔 주세요"라는 요청을 받고, 각 단계에서 옛 앱과 새 앱이 무엇을 읽고 쓰는지 표로 적을 수 있으면 돼요.

### 출처

- 생명주기 콜백과 하지 말아야 할 일: [Jakarta Persistence 3.2 명세 3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2153)
- 이관의 기록과 실패 처리: [Flyway schema history table](https://documentation.red-gate.com/fd/flyway-schema-history-table-273973417.html), [Migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html), [Repair](https://documentation.red-gate.com/flyway/reference/commands/repair)
- MySQL DDL의 자동 커밋: [Atomic DDL](https://dev.mysql.com/doc/refman/8.4/en/atomic-ddl.html)
- Spring Boot의 Flyway와 명명 규칙: [Flyway로 시작하기](https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html#howto.data-initialization.migration-tool.flyway), [명명 규칙 설정](https://docs.spring.io/spring-boot/4.1/how-to/data-access.html#howto.data-access.configure-hibernate-naming-strategy)
- 감사: [Spring Data JPA 4.1 Auditing](https://docs.spring.io/spring-data/jpa/reference/4.1/auditing.html)
- 논리 삭제와 지역 구분: [Hibernate 7.4 사용자 안내서 Soft delete](https://docs.hibernate.org/orm/7.4/userguide/html_single/#soft-delete), [Multitenancy의 구분 열](https://docs.hibernate.org/orm/7.4/userguide/html_single/#multitenacy-discriminator)
- Kotlin 플러그인: [no-arg](https://kotlinlang.org/docs/no-arg-plugin.html), [all-open](https://kotlinlang.org/docs/all-open-plugin.html), [2.3.20에서 달라진 JPA 플러그인](https://kotlinlang.org/docs/whatsnew2320.html#improved-jpa-support-in-the-kotlin-plugin-jpa-plugin)
- 직접 실행: `Ch30MigrationTest` 5개, `Ch30SoftDeleteTest` 4개, `Ch30AuditTest` 1개, `Ch30KotlinTest` 3개, `Ch30PlainKotlinTest` 1개를 두 DB에서 실행했어요

---

## 31장. 초록색 테스트가 실제 저장 성공을 증명할까? ^jpa-31

### 먼저 답부터

**아니요. 시험이 메모리 안의 객체만 다시 읽었다면, 표에 저장됐는지는 확인하지 않은 거예요.**

![[jpa-31-1_초록_불이_본_것.svg]]

- 초록 불은 "내가 확인한 만큼은 맞다"는 뜻이에요. 확인하지 않은 것은 알려 주지 않아요.
- 저장을 확인하려면 **정말 커밋한 다음, 새 트랜잭션에서** 다시 읽어요.
- 바뀐 행만 보지 말고, **바뀌면 안 되는 행도** 함께 봐요.

### 어떤 일이 있었나요

> 대여소 이름 바꾸기의 테스트가 모두 초록이라 배포했어요. 그런데 이름이 바뀌지 않아요. 로그에 오류도 없어요. 코드를 열어 보니 `@Transactional`이 빠져 있었어요. **테스트는 왜 이걸 몰랐을까요?**

시험(테스트)의 목적은 초록 불을 켜는 것이 아니라 **틀린 코드를 잡아내는 것**이에요. 그래서 이 장에서는 거꾸로 해요. 일부러 틀린 구현을 만들고, 어떤 시험이 그것을 잡는지 봐요.

이 장을 마치면 내 시험이 무엇을 증명하고 무엇을 모르는지 말하고, 시험마다 어느 방식을 쓸지 고를 수 있어요.

먼저 알면 좋은 것: flush와 커밋([[JPA-1부_코드_두_줄에서_시작하기#^jpa-02|02장]]), 영속성 컨텍스트([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]])

### 눈으로 따라가기: 시험 방식마다 잡아내는 실수가 달라요

A 지역 대여소 S1의 이름을 "중앙역"으로 바꾸는 서비스예요. 바른 구현 하나와 틀린 구현 셋을 만들었어요.

**코드: 트랜잭션을 빠뜨린 구현**

```java src=Ch31TestStylesTest#forgot
// 틀림: @Transactional을 빠뜨렸어요
static class ForgotTransaction implements Renamer {
    private final StationRepository stations;
    ForgotTransaction(StationRepository stations) { this.stations = stations; }
    public void rename(String id, String name) {
        stations.findById(new StationId("A", id)).orElseThrow().rename(name);
    }
}
```

나머지 둘은 앞에 말을 붙여 **40글자를 넘기는** 구현과, 지역을 확인하지 않고 **B 지역의 S1까지 바꾸는** 구현이에요.

#### 실행 직전: 어느 시험이 잡을까요?

| 시험 | 확인하는 방법 |
|---|---|
| 가짜 저장소 | DB 없이 객체의 값만 봐요 |
| 되돌림 | 시험이 연 트랜잭션 안에서 `find`로 봐요. 끝나면 되돌려요 |
| 되돌림 + 비우기 | `flush`와 `clear`를 한 뒤 `find`로 봐요. 끝나면 되돌려요 |
| 진짜 커밋 | 커밋한 뒤 새 트랜잭션에서 JDBC로 읽어요 |
| 진짜 커밋 + 다른 행 | 거기에 다른 대여소의 이름까지 모두 읽어요 |

틀린 구현 셋을 각각 어느 시험이 잡을지 적어 보세요.

#### 실행 직후: 셋을 모두 잡은 시험은 하나였어요

![[jpa-31-2_시험마다_잡는_실수.svg]]

바른 구현만 넣으면 다섯 시험이 똑같아 보여요. **틀린 구현을 넣어 봐야 차이가 드러나요.** 빠뜨린 트랜잭션은 커밋까지 가야 보였고, 긴 이름은 SQL이 DB에 닿아야 보였고, 다른 지역은 그 행을 읽어야 보였어요.

**정확히 말하면** 이 결과는 이 세 가지 실수에 대한 거예요. 마지막 시험이 모든 실수를 잡는다는 뜻은 아니에요. 동시에 바꾸는 경쟁([[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]])이나 느린 SQL은 또 다른 시험이 필요해요.

> [!quote]- 실행 기록 원본: 네 가지 구현과 다섯 가지 시험
> **구현**
>
> ```java src=Ch31TestStylesTest#implementations
> static class Right implements Renamer {   // 바른 구현
>     private final StationRepository stations;
>     Right(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         if (name.length() > 40)
>             throw new IllegalArgumentException("이름은 40글자까지예요");
>         stations.findById(new StationId("A", id)).orElseThrow().rename(name);
>     }
> }
> 
> // 틀림: @Transactional을 빠뜨렸어요
> static class ForgotTransaction implements Renamer {
>     private final StationRepository stations;
>     ForgotTransaction(StationRepository stations) { this.stations = stations; }
>     public void rename(String id, String name) {
>         stations.findById(new StationId("A", id)).orElseThrow().rename(name);
>     }
> }
> 
> // 틀림: 앞에 붙인 말 때문에 40글자를 넘겨요
> static class NoLengthCheck implements Renamer {
>     private final StationRepository stations;
>     NoLengthCheck(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         stations.findById(new StationId("A", id)).orElseThrow()
>                 .rename("[이름 변경 안내] ".repeat(5) + name);
>     }
> }
> 
> // 틀림: 지역을 확인하지 않고 모두 바꿔요
> static class EveryTenant implements Renamer {
>     private final StationRepository stations;
>     EveryTenant(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         stations.findAll().stream().filter(s -> s.getId().getStationId().equals(id))
>                 .forEach(s -> s.rename(name));
>     }
> }
> ```
>
> **시험**
>
> ```java src=Ch31TestStylesTest#styles
> /** 가짜 저장소로 하는 단위 테스트 */
> private void unit(Function<StationRepository, Renamer> create) {
>     Station station = new Station(S1, "가람역");
>     StationRepository fake = mock(StationRepository.class);
>     when(fake.findById(any())).thenReturn(Optional.of(station));
>     when(fake.findAll()).thenReturn(List.of(station));
>     create.apply(fake).rename("S1", "중앙역");
>     assertThat(station.getNameKo()).endsWith("중앙역");
> }
> 
> /** 되돌림: 테스트에 @Transactional을 붙인 것과 같아요. 끝나면 되돌려요 */
> private void inTestTransaction(Renamer renamer) {
>     tx.executeWithoutResult(status -> {
>         status.setRollbackOnly();
>         renamer.rename("S1", "중앙역");
>         assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
>     });
> }
> 
> /** 되돌림 + 비우기: flush와 clear를 더해 DB에서 다시 읽어요 */
> private void inTestTransactionWithFlush(Renamer renamer) {
>     tx.executeWithoutResult(status -> {
>         status.setRollbackOnly();
>         renamer.rename("S1", "중앙역");
>         em.flush();
>         em.clear();
>         assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
>     });
> }
> 
> /** 진짜 커밋: 테스트는 트랜잭션을 열지 않아요. 새 트랜잭션의 JDBC로 읽어요 */
> private void committed(Renamer renamer) {
>     renamer.rename("S1", "중앙역");
>     assertThat(committedName("A", "S1")).endsWith("중앙역");
> }
> 
> /** 커밋 + 다른 행: 바뀌면 안 되는 행이 그대로인지도 봐요 */
> private void committedAndNothingElse(Renamer renamer) {
>     renamer.rename("S1", "중앙역");
>     List<String> all = SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForList("""
>             select concat(tenant_id, '/', station_id, ' ', name_ko)
>             from station order by tenant_id, station_id""", String.class)));
>     assertThat(all)
>             .containsExactly("A/S1 중앙역", "A/S2 도서관", "A/S3 시청", "A/S4 공원",
>                     "B/S1 강변");
> }
> ```
>
> **결과**
>
> ```text out=31-matrix
> 구현 | 가짜 저장소 | 되돌림 | 되돌림+비우기 | 진짜 커밋 | 커밋+다른 행
> 바른 구현 | 초록 | 초록 | 초록 | 초록 | 초록
> 트랜잭션 빠뜨림 | 초록 | 초록 | 초록 | 빨강 | 빨강
> 길이 초과 | 초록 | 초록 | 빨강 | 빨강 | 빨강
> 모든 지역을 바꿈 | 초록 | 초록 | 초록 | 초록 | 빨강
> ```

### 확인하는 자리마다 증명하는 것이 달라요

![[jpa-31-3_어디에서_읽었나.svg]]

바른 구현으로 `UPDATE`가 정말 나갔는지 세어 봤어요.

| 시험 | 나간 `UPDATE` | 끝난 뒤 표의 이름 |
|---|---|---|
| 되돌림 | **0번** | 가람역 |
| 되돌림 + 비우기 | 1번 | 가람역 |
| 진짜 커밋 | 1번 | 중앙역 |

되돌림 시험은 `UPDATE`가 한 번도 나가지 않았는데 초록이었어요. 영속성 컨텍스트가 바꾼 객체를 그대로 돌려줬으니까요.

**정확히 말하면** 세 가지 확인은 서로 대신할 수 없어요.

| 확인하는 방법 | 증명하는 것 | 아직 모르는 것 |
|---|---|---|
| `flush()`를 직접 불러요 | SQL이 만들어지고 DB의 길이, 필수, 유일, 외래 키 규칙을 통과했어요 | 읽어 온 값이 맞는지 |
| `clear()` 뒤에 다시 찾아요 | 매핑이 값을 제대로 쓰고 읽어요(시각의 소수점, 변환기) | 커밋될지 |
| 커밋이 끝난 뒤 새 트랜잭션에서 읽어요 | 저장됐고 다른 요청에도 보여요 | 다른 행이 망가졌는지 |

`flush` 없이 `clear`만 부르면 안 돼요. 아직 안 나간 변경까지 사라져서, **맞는 구현이 빨강이** 돼요.

> [!quote]- 실행 기록 원본: 나간 `UPDATE`의 수
> ```text out=31-sent
> 되돌림:        UPDATE 0번, 끝난 뒤 표의 이름 가람역
> 되돌림+비우기: UPDATE 1번, 끝난 뒤 표의 이름 가람역
> 진짜 커밋:     UPDATE 1번, 끝난 뒤 표의 이름 중앙역
> ```

### 시험이 연 트랜잭션이 빠뜨린 트랜잭션을 가려요

![[jpa-31-4_시험이_대신_열어_준_트랜잭션.svg]]

운영에서는 조회가 끝나면 트랜잭션도 끝나요. 이름을 바꿀 때는 그 객체를 지켜보는 곳이 없어요. 시험에서는 **테스트가 연 트랜잭션이 서비스 전체를 감싸서,** 빠뜨린 `@Transactional`을 대신해 줬어요.

**정확히 말하면** 테스트 메서드에 `@Transactional`을 붙이면 Spring은 테스트 전에 트랜잭션을 열고 끝난 뒤에 **되돌려요**(rollback). 그 안에서 부른 서비스는 기본 전파 방식([[JPA-7부_쓰기_경계와_동시성#^jpa-25|25장]])에 따라 같은 트랜잭션에 참여해요. 데이터가 남지 않아 편하지만 이런 것들을 확인하지 못해요.

- 서비스에 `@Transactional`이 있는지, `readOnly`를 잘못 붙이지 않았는지
- 커밋할 때 일어나는 일: 커밋 뒤에 보내는 알림, 커밋하면서 나가는 마지막 SQL
- 서비스가 끝난 뒤의 지연 로딩 예외. 테스트에서는 컨텍스트가 아직 열려 있어요
- 다른 스레드나 HTTP 요청이 보는 값. 되돌릴 데이터는 다른 연결에서 안 보여요

> [!note]- 더 깊이: 되돌려도 남는 것
> 자동 증가 번호와 시퀀스는 되돌려도 돌아오지 않아요. 번호가 1이라고 적은 시험이 두 번째 실행에서 깨지는 이유예요. `REQUIRES_NEW`로 따로 커밋한 것도 남아요.
>
> 꼭 한 메서드 안에서 커밋해 보고 싶다면 `@Commit`을 붙이거나 `TestTransaction.end()`로 중간에 끝낼 수 있어요. 이 실습처럼 테스트에서 트랜잭션을 아예 열지 않는 쪽이 읽기 쉬웠어요.

### @DataJpaTest도 되돌리는 시험이에요

`@DataJpaTest`는 엔티티와 저장소만 띄우는 가벼운 시험이에요. 이름은 40글자까지인데 41글자를 저장했어요.

**코드: `save`한 시험과 `saveAndFlush`한 시험**

```java src=Ch31DataJpaTest#data-jpa-test
@Test @DisplayName("저장하고 찾았는데 INSERT가 없다")
void saved() {
    // 40글자까지인데요
    stations.save(new Station(new StationId("A", "S9"), "가".repeat(41)));
    // 초록!
    assertThat(stations.findById(new StationId("A", "S9"))).isPresent();
}

@Test @DisplayName("flush를 부르면 DB의 판단까지 확인한다")
void savedAndFlushed() {
    Station tooLong = new Station(new StationId("A", "S9"), "가".repeat(41));
    assertThrows(DataIntegrityViolationException.class,
            () -> stations.saveAndFlush(tooLong));
}
```

![[jpa-31-5_나가지_않은_INSERT.svg]]

`save`만 한 시험은 저장하고 바로 찾았더니 있다고 해요. 하지만 `INSERT`는 나간 적이 없어요. DB의 규칙을 확인하려면 **SQL이 나가게** 해야 해요.

**정확히 말하면** `@DataJpaTest`에는 `@Transactional`이 들어 있어서 기본으로 되돌려요. 직접 정한 키라 `save`가 먼저 `SELECT`를 했고, 새 객체라는 것을 안 뒤에는 커밋이나 flush를 기다렸어요. 번호를 `IDENTITY`로 받는 엔티티였다면 `INSERT`가 바로 나가서 이 시험도 빨강이 됐을 거예요. **번호를 정하는 방법에 따라 같은 시험의 힘이 달라져요.**

서비스는 띄우지 않으니 업무 규칙과 트랜잭션 경계는 볼 수 없어요. 매핑, 쿼리 메서드, JPQL의 결과를 확인하는 데 쓰세요. 쿼리를 부르면 그 앞에서 flush가 일어나지만, 조회한 엔티티가 처음 넣은 그 객체일 수 있으니 `clear`를 함께 불러요.

> [!quote]- 실행 기록 원본: 두 시험이 보낸 SQL
> **`save`**
>
> ```text out=31-datajpa-saved
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S9 | A  → 읽은 행 0
>  2  [rollback]
> ```
>
> **`saveAndFlush`**
>
> ```text out=31-datajpa-savedAndFlushed
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S9 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S9 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
>  3  [rollback]
> ```

### 비슷한 DB에서 통과한 시험은 비슷한 DB에서만 맞아요

**H2**는 앱과 함께 메모리에서 도는 작은 DB예요. 빠르고 설치도 필요 없어서 시험에 많이 써요.

![[jpa-31-6_비슷한_DB와_같은_DB.svg]]

MySQL의 기본 문자 비교 규칙은 대문자와 소문자를 **같게** 봐요. PostgreSQL은 다르게 봐서 두 건 모두 저장했어요. 흉내 내는 DB가 틀린 것이 아니라, 같은 표를 DB마다 다르게 이해하는 거예요.

**정확히 말하면** 호환 모드는 문법 일부를 맞춰 줄 뿐이에요. 잠금, 기다리는 시점, 실행 계획, 시각의 정밀도, 오류의 종류는 그 DB의 것이에요. 잠금이나 실행 계획을 H2로 확인했다고 쓰면 안 돼요.

> [!quote]- 실행 기록 원본: H2와 진짜 DB
> **MySQL 8.4와 견줬을 때**
>
> ```text out=31-h2
> H2 (MODE=MySQL)  두 건 모두 저장
> MySQL 8.4        두 번째 저장 실패 - SQLIntegrityConstraintViolationException: Duplicate entry 'welcome' for key 'PromoCode.PRI…
> ```
>
> **PostgreSQL 17과 견줬을 때**
>
> ```text out=postgres/31-h2
> H2 (MODE=MySQL)  두 건 모두 저장
> PostgreSQL 17    두 건 모두 저장
> ```

### 진짜 DB는 시험이 켜고 끄게 해요

**Testcontainers**는 시험이 시작될 때 DB를 상자(컨테이너) 하나로 켜고, 끝나면 버리는 도구예요.

**코드: MySQL 8.4를 켜서 저장하고 읽기**

```java src=Ch31ContainerTest#container
@DataJpaTest
@Testcontainers
class Ch31ContainerTest {

    @Container @ServiceConnection   // 주소, 계정, 비밀번호를 Spring에 알려 줘요
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired StationRepository stations;
    @Autowired JdbcTemplate jdbc;

    @Test @DisplayName("Flyway가 만든 표에 저장하고 읽는다")
    void realDatabase() {
        stations.saveAndFlush(new Station(new StationId("A", "S1"), "가람역"));
        assertThat(jdbc.queryForObject("select version()", String.class))
                .startsWith("8.4");
        assertThat(jdbc.queryForObject("select name_ko from station", String.class))
                .isEqualTo("가람역");
    }
}
```

- `@ServiceConnection`이 상자의 주소와 계정을 Spring에 알려 줘요. 설정 파일에 비밀번호를 적지 않아요.
- `mysql:8.4`는 **운영에서 쓰는 버전으로** 바꾸세요.
- 표는 Hibernate가 아니라 Flyway가 만들어요. 그래야 이관 파일까지 함께 시험해요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]]).

Docker가 필요하고, 켜는 데 몇 초에서 몇십 초가 걸려요. 여러 시험이 상자 하나를 함께 쓰게 하면 한 번만 기다려요.

### 진짜로 커밋하는 시험은 뒷정리를 직접 해요

되돌리지 않으니 앞 시험의 데이터가 다음 시험에 남아요. 이 교재의 실습은 **시작할 때** 정해진 데이터로 되돌려요.

**코드: 시작할 때 맞추고, JDBC로 확인하기**

```java src=LabTest#reset-and-read
@BeforeEach
void resetData() { LabData.reset(jdbc); }

/** 새 트랜잭션에서 JDBC로 직접 읽은 이름이에요. 영속성 컨텍스트를 거치지 않아요. */
protected String committedName(String tenant, String station) {
    return SqlTrace.verify(() -> tx.execute(status -> jdbc.queryForObject(
            "select name_ko from station "
                    + "where tenant_id = ? and station_id = ?",
            String.class, tenant, station)));
}
```

끝날 때 지우는 것보다 시작할 때 맞추는 쪽이 안전해요. 시험이 중간에 죽으면 끝나는 코드가 실행되지 않을 수 있고, 실패한 뒤의 데이터도 들여다볼 수 있으니까요. 대신 같은 DB를 쓰는 시험을 **동시에 돌리면** 서로의 데이터를 지워요. 동시에 돌리려면 DB나 스키마를 나눠요.

확인을 **JDBC로** 하는 데도 이유가 있어요. 저장도 확인도 Hibernate가 하면, 매핑이 양쪽에서 똑같이 틀렸을 때 서로 맞아 버려요.

> [!note]- 더 깊이: 모든 실험이 물려받는 준비 클래스
> ```java src=LabTest
> /**
>  * 모든 실험의 공통 준비예요. 클래스에 @Transactional을 일부러 붙이지 않았어요.
>  * 테스트가 바깥 트랜잭션을 열어 버리면 "커밋된 뒤"를 확인할 수 없기 때문이에요.
>  */
> @SpringBootTest
> @Import(SpyConfig.class)
> public abstract class LabTest {
> 
>     // 현재 트랜잭션의 EntityManager로 연결해 주는 공유 프록시
>     @Autowired protected EntityManager em;
>     @Autowired protected EntityManagerFactory emf;
>     @Autowired protected TransactionTemplate tx;
>     @Autowired protected JdbcTemplate jdbc;
> 
>     @DynamicPropertySource
>     static void database(DynamicPropertyRegistry registry) {
>         LabDb.register(registry, "pebble_core");
>     }
> 
>     @BeforeEach
>     void resetData() { LabData.reset(jdbc); }
> 
>     /** 새 트랜잭션에서 JDBC로 직접 읽은 이름이에요. 영속성 컨텍스트를 거치지 않아요. */
>     protected String committedName(String tenant, String station) {
>         return SqlTrace.verify(() -> tx.execute(status -> jdbc.queryForObject(
>                 "select name_ko from station "
>                         + "where tenant_id = ? and station_id = ?",
>                 String.class, tenant, station)));
>     }
> }
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 가짜 저장소에 `verify(…).save(any())`로 저장을 확인해요 | 메서드가 불렸다는 것만 증명해요. 관리 중인 엔티티는 `save` 없이도 저장되니 맞는 코드가 빨강이 되기도 해요 | 커밋한 뒤 표를 읽어요 |
| 모든 테스트 클래스에 `@Transactional`을 붙여요 | 서비스가 빠뜨린 트랜잭션을 영영 못 잡아요 | 서비스 시험에서는 떼요 |
| 결과만 보고 SQL이 몇 번 나갔는지는 안 봐요 | N+1은 결과가 맞아요 | 목록 조회에는 `SELECT`의 수도 함께 확인해요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]]) |
| 실패를 본 적 없는 시험을 믿어요 | 무엇을 잡는지 확인한 적이 없어요 | 구현을 한 줄 망가뜨려 **빨강이 되는지** 먼저 봐요 |

### 더 나은 선택

하나만 고르지 말고, 확인할 것에 맞는 **가장 가벼운 시험**을 골라요. 아래로 갈수록 빠르고, 위로 갈수록 많이 증명해요.

| 확인할 것 | 시험 | 많이 쓸까? |
|---|---|---|
| 경쟁, 재전송 | 연결 두 개로 순서를 정한 시험([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]]) | 돈과 재고가 걸린 곳에 |
| 저장, 트랜잭션 경계, 다른 행 | 실제 DB + 진짜 커밋 + 새 트랜잭션에서 읽기 | 쓰기 업무마다 하나씩은 꼭 |
| 매핑, 쿼리 메서드, 제약 | `@DataJpaTest` + 실제 DB + `flush`·`clear` | 엔티티와 쿼리마다 |
| 요금 계산, 상태 규칙 | Spring 없이 객체만 만드는 단위 테스트 | 규칙의 경우의 수만큼 많이 |

H2는 화면의 모양처럼 DB마다 다른 규칙이 상관없는 시험에는 쓸 수 있어요. 저장이 맞는지를 판단하는 시험에는 운영과 같은 DB를 써요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 이름을 바꾸는 서비스에 `@Transactional(readOnly = true)`를 붙이고, 되돌림 + 비우기 시험과 진짜 커밋 시험으로 확인해 보세요. 무엇이 초록이고 무엇이 빨강일까요? 이유는 무엇일까요? [[JPA_연습문제#^ex-31|연습문제 31]] · [[JPA_연습문제_해설#^sol-31|해설 31]]

**면접 질문**: "테스트에 `@Transactional`을 붙이면 어떤 점이 편하고, 무엇을 놓치나요?"
- 꼬리 질문: `flush`, `clear`, 커밋 뒤에 다시 읽기는 각각 무엇을 확인하나요?
- 꼬리 질문: H2로 통과한 테스트를 어디까지 믿을 수 있나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-31|면접 질문 31]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 같은 영속성 컨텍스트에서 다시 찾으면 1차 캐시의 객체가 나와서, SQL이 나가지 않아도 시험이 통과해요.
2. 테스트의 `@Transactional`은 서비스에 빠진 트랜잭션을 대신해 주므로, 쓰기 서비스는 트랜잭션을 열지 않은 시험에서 커밋까지 확인해요.
3. 제약, 문자 비교, 잠금은 DB마다 달라서 운영과 같은 종류와 버전의 DB로 확인해요.

**다음 장으로 넘어갈 기준**: 지금 가진 테스트 하나를 골라, 구현에서 `@Transactional`을 지웠을 때 빨강이 되는지 확인했으면 돼요.

### 출처

- 테스트의 트랜잭션과 거짓 통과: [Spring Framework 7.0 Transaction Management in Tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-false-positives), [기본으로 되돌리는 동작](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-rollback-and-commit-behavior)
- `@DataJpaTest`: [Spring Boot 4.1 Auto-configured Data JPA Tests](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html#testing.spring-boot-applications.autoconfigured-spring-data-jpa)
- Testcontainers 연결: [Spring Boot 4.1 Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html)
- 직접 실행: `Ch31TestStylesTest` 2개, `Ch31DataJpaTest` 2개, `Ch31H2Test` 1개를 두 DB에서 실행했어요. `Ch31ContainerTest` 1개는 Testcontainers가 켠 MySQL 8.4에서 실행했어요

---

이전: [[JPA-7부_쓰기_경계와_동시성|7부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-9부_돌멩이_서비스_통합_실전|9부]]
