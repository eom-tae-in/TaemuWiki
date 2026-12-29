---
tags: [spring, database]
---
# 9부. 돌멩이 서비스 통합 실전 ^part-9

이전: [[JPA-8부_운영_가능한_코드로_다듬기|8부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA_연습문제|연습문제]]

> [!abstract] 9부에서 할 수 있게 되는 일
> 지금까지 배운 것을 한 서비스에 모아요. 매출을 두 방법으로 계산해 서로 맞춰 보고, 10만 건에서 목록 조회의 속도를 재고, 마지막 자전거와 중복 결제를 두 연결로 일부러 부딪혀 봐요. 끝으로 어디까지 JPA에 맡길지 한 장의 표로 정해요.
>
> 먼저 알아야 할 것: [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21|21장]]의 N+1, [[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]의 잠금, [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31|31장]]의 시험 방법

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] | 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? | 통계를 두 방법으로 구하고 틀린 합계를 찾아내요 |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] | 조회 API를 빠르게 만들면서 결과를 지켰을까? | 같은 결과인지 먼저 보고 속도를 재요 |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] | 응답을 못 받아 다시 누른 대여 버튼은 안전할까? | 두 요청의 순서를 정해 실패까지 확인해요 |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35\|35장]] | 이 기능에 JPA를 어디까지 적용할까? | 쓰기, 조회, 통계마다 도구를 골라요 |

---

## 32장. 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? ^jpa-32

### 먼저 답부터

**네. 서로 다른 두 방법으로 계산해서 모든 칸이 같고, 손으로 구한 답과도 같으면 믿을 수 있어요.**

![[jpa-32-1_대여마다_한_줄로_줄여요.svg]]

- 표를 붙이면 같은 요금이 여러 번 나올 수 있어요. **붙이기 전에 대여마다 한 줄로** 줄여요.
- 두 방법의 답이 같다는 것만으로는 부족해요. **손으로 정한 답**과도 맞아야 해요.
- 합계 하나가 아니라 **줄마다, 칸마다** 견줘요. 실적이 0인 대여소도 한 줄이에요.

### 어떤 일이 있었나요

> 화요일 아침 회의예요. 관리 화면의 어제 매출은 3,500원인데, 정산팀이 센 금액은 2,500원이에요. 화면을 만든 사람은 "대여에 결제를 붙여서 더했어요"라고 해요. 오류는 없었어요. 어느 쪽이 맞을까요?

통계가 틀리면 예외가 나지 않고 **그럴듯한 숫자**가 나와요. 이 장을 마치면 통계 하나를 ORM과 SQL로 각각 구하고, 틀린 합계가 어디서 틀렸는지 짚고, 운영에 쓸 방법을 이유와 함께 고를 수 있어요.

먼저 알면 좋은 것: [[JPA-5부_조회를_설계하는_도구#^jpa-18|18장]]의 조인과 행 증가, [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11|11장]]의 한국 날짜와 UTC

### 눈으로 따라가기: 조회 셋을 자바에서 합쳐 2,500원을 만들어요

![[jpa-32-2_조회_셋이_받은_줄.svg]]

한국 날짜 2026년 5월 18일에 **시작해서 반납한** A 지역의 대여를 세어요. R02는 600원과 400원으로 나눠 냈지만, DB가 먼저 1,000원 한 줄로 더해 줘서 자바에서도 한 번만 나와요.

**코드: 낸 돈을 대여마다 한 줄로 줄이는 조회**

```java src=StatsQueries#paid
/** 한 줄 = 성공한 결제가 있는 대여 한 건. 여러 번 냈어도 DB가 먼저 더해요. */
public List<Paid> paidByRental(String tenantId, Period period) {
    return em.createQuery("""
            select new pebble.stats.StatsQueries$Paid(
                       r.id, sum(p.amountKrw))
            from PaymentAttempt p join p.rental r
            where r.id.tenantId = :tenantId and r.rideState = CLOSED
              and r.startedUtc >= :from and r.startedUtc < :until
              and p.payState = CAPTURED
            group by r.id""", Paid.class)
            .setParameter("tenantId", tenantId)
            .setParameter("from", period.from())
            .setParameter("until", period.until())
            .getResultList();
}
```

**정확히 말하면** 여기서 매출은 "그날 **시작한** 대여의 요금과, 그 대여에 성공한 결제"예요. "그날 **결제된** 돈"과는 다른 숫자라서, 계산보다 이 문장을 먼저 정해야 해요. 구간은 UTC로 `15:00 이상, 다음 날 15:00 미만`이에요.

> [!note]- 더 깊이: 조회 셋과, 자바에서 합치는 코드 전체
> R05는 0원이라 낸 적이 없어서 낸 돈의 조회에 줄이 없어요. 그 자리는 `getOrDefault`가 0원으로 채워요.
>
> ```java src=StatsQueries#queries
> /** 한 줄 = 대여소 한 곳. 실적이 없어도 나와요. */
> public List<StationName> stations(String tenantId) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$StationName(
>                        s.id.stationId, s.nameKo)
>             from Station s where s.id.tenantId = :tenantId
>             order by s.id.stationId""", StationName.class)
>             .setParameter("tenantId", tenantId)
>             .getResultList();
> }
> 
> /** 한 줄 = 반납한 대여 한 건. 요금은 여기에서 한 번만 나와요. */
> public List<ClosedRental> closedRentals(String tenantId, Period period) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$ClosedRental(
>                        r.id, r.stationId, r.riderId, r.feeKrw)
>             from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             order by r.id.rentalId""", ClosedRental.class)
>             .setParameter("tenantId", tenantId)
>             .setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .getResultList();
> }
> 
> /** 한 줄 = 성공한 결제가 있는 대여 한 건. 여러 번 냈어도 DB가 먼저 더해요. */
> public List<Paid> paidByRental(String tenantId, Period period) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$Paid(
>                        r.id, sum(p.amountKrw))
>             from PaymentAttempt p join p.rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>               and p.payState = CAPTURED
>             group by r.id""", Paid.class)
>             .setParameter("tenantId", tenantId)
>             .setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .getResultList();
> }
> ```
>
> **합치는 코드**
>
> ```java src=DtoStationStats#report
> @Override
> @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
> public Report report(String tenantId, Period period) {
>     return combine(queries.stations(tenantId),
>             queries.closedRentals(tenantId, period),
>             queries.paidByRental(tenantId, period));
> }
> 
> public static Report combine(List<StationName> stations,
>                              List<ClosedRental> rentals, List<Paid> paid) {
>     Map<RentalId, Long> paidOf = paid.stream()
>             .collect(Collectors.toMap(Paid::rentalId, Paid::amountKrw));
>     Map<String, List<ClosedRental>> byStation = rentals.stream()
>             .collect(Collectors.groupingBy(ClosedRental::stationId));
>     List<StationDay> rows = stations.stream()     // 대여소가 기준이라 0건도 남아요
>             .map(s -> sum(s.stationId(), s.name(),
>                     byStation.getOrDefault(s.stationId(), List.of()), paidOf))
>             .toList();
>     // 합계의 이용자는 대여소별 수를 더하지 않고 처음부터 다시 세요
>     return new Report(rows, sum(null, "합계", rentals, paidOf));
> }
> 
> private static StationDay sum(String id, String name,
>                               Collection<ClosedRental> rentals,
>                               Map<RentalId, Long> paidOf) {
>     Set<String> riders = new HashSet<>();
>     long billed = 0;
>     long paid = 0;
>     for (ClosedRental r : rentals) {
>         riders.add(r.riderId());
>         billed += r.feeKrw();
>         paid += paidOf.getOrDefault(r.id(), 0L);   // 낸 적이 없으면 0원
>     }
>     return new StationDay(id, name, rentals.size(), riders.size(),
>             billed, paid);
> }
> ```

> [!quote]- 실행 기록 원본: SQL 3개, 바인딩 값, 읽은 행
> ```text out=32-dto-sql
>  1  select s1_0.station_id,s1_0.name_ko
>       from station s1_0
>       where s1_0.tenant_id=?
>       order by s1_0.station_id
>       바인딩 A  → 읽은 행 4
>  2  select r1_0.rental_id,r1_0.tenant_id,r1_0.station_id,r1_0.rider_id,r1_0.fee_krw
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.rental_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 4
>  3  select r1_0.rental_id,r1_0.tenant_id,sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       join rental r1_0 on r1_0.rental_id=pa1_0.rental_id and r1_0.tenant_id=pa1_0.tenant_id
>       where pa1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<? and pa1_0.pay_state='CAPTURED'
>       group by r1_0.rental_id,r1_0.tenant_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 3
>  4  [commit]
> ```

#### 실행 직전: 네 대여소와 합계를 적어 보세요

| 대여 | 대여소 | 이용자 | 요금 | 성공한 결제 |
|---|---|---|---|---|
| R02 | 가람역 | U1 | 1,000 | 600 + 400 |
| R03 | 가람역 | U2 | 1,000 | 1,000 |
| R04 | 도서관 | U1 | 500 | 200 |
| R05 | 도서관 | U3 | 0 | 없음 |

시청과 공원에는 대여가 없었어요. **합계의 이용자는 몇 명일까요?**

#### 실행 직후: 손으로 구한 답과 다섯 줄이 모두 같았어요

```text out=32-answer
S1 가람역: 대여 2, 이용자 2, 청구 2,000, 성공 2,000, 미수 0
S2 도서관: 대여 2, 이용자 2, 청구 500, 성공 200, 미수 300
S3 시청: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
S4 공원: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
```

이용자는 4명이 아니라 3명이고, 시청과 공원도 0으로 남았어요.

### DB에서 먼저 더하면 다섯 줄만 받아요

![[jpa-32-3_두_방법은_더하는_자리가_달라요.svg]]

같은 생각을 SQL 하나에 담을 수도 있어요. SQL의 `with`는 **중간 결과에 이름을 붙이는 문법**이에요. 줄여 둔 결과에 `target`과 `paid`라는 이름을 붙인 다음, 그 둘을 붙여서 더해요.

**코드: 붙이기 전에 줄이는 두 중간 결과**

```java src=SqlStationStats#reduce
/** 붙이기 전에 줄여요. 두 임시 결과 모두 대여 하나가 한 줄이에요. */
private static final String TARGET_AND_PAID = """
        with target as (                       -- 한 줄 = 반납한 대여
          select rental_id, station_id, rider_id, fee_krw
          from rental
          where tenant_id = :tenant and ride_state = 'CLOSED'
            and started_utc >= :from and started_utc < :until
        ), paid as (                           -- 한 줄 = 결제가 성공한 대여
          select p.rental_id, sum(p.amount_krw) as amount
          from payment_attempt p
          join target t on t.rental_id = p.rental_id
          where p.tenant_id = :tenant and p.pay_state = 'CAPTURED'
          group by p.rental_id
        )
        """;
```

**정확히 말하면** 이 방법은 JPA를 거치지 않고 Spring의 `JdbcClient`로 SQL을 보내요. 그래서 JPA가 해 주던 일을 직접 챙겨야 해요.

| JPA가 해 주던 일 | SQL에서 직접 한 일 |
|---|---|
| `Instant`를 UTC 열에 맞게 바꾸기 | 물음표에 넣기 전에 UTC 시각으로 바꿨어요 |
| 상태를 `CLOSED`로 비교하기 | 열에 저장된 글자 `'CLOSED'`를 썼어요 |
| 조회 전에 변경을 먼저 내보내기(flush) | 없어요. 아직 안 나간 변경은 보이지 않으니, 조회만 하는 트랜잭션에서 불러요 |

> [!note]- 더 깊이: 대여소별 줄과 합계 줄을 만드는 나머지 SQL
> `from station`에서 시작해 `left join`으로 붙여서 0건인 대여소가 남아요. 합계 줄은 대여소별 줄을 더하지 않고 `target`에서 처음부터 다시 세요.
>
> ```java src=SqlStationStats#sum
> private static final String REPORT = TARGET_AND_PAID + """
>         select 0 as is_total, s.station_id, s.name_ko as name,
>                count(t.rental_id) as rentals,
>                count(distinct t.rider_id) as riders,
>                coalesce(sum(t.fee_krw), 0) as billed_krw,
>                coalesce(sum(p.amount), 0) as paid_krw
>         from station s
>         left join target t on t.station_id = s.station_id
>         left join paid p on p.rental_id = t.rental_id
>         where s.tenant_id = :tenant
>         group by s.station_id, s.name_ko
>         union all
>         select 1, null, '합계', count(*), count(distinct t.rider_id),
>                coalesce(sum(t.fee_krw), 0), coalesce(sum(p.amount), 0)
>         from target t
>         left join paid p on p.rental_id = t.rental_id
>         order by is_total, station_id
>         """;
> ```
>
> **결과를 받는 코드**
>
> ```java src=SqlStationStats#report
> @Override
> @Transactional(readOnly = true)
> public Report report(String tenantId, Period period) {
>     List<StationDay> rows = jdbc.sql(REPORT)
>             .param("tenant", tenantId)
>             .param("from", utc(period.from()))
>             .param("until", utc(period.until()))
>             .query(StationDay.class)  // 열 이름과 record의 이름을 맞춰요
>             .list();
>     return new Report(rows.subList(0, rows.size() - 1), rows.getLast());
> }
> 
> /** 열에 UTC를 적어 둔 약속을 여기서도 직접 지켜요. JPA의 시각 변환을 거치지 않으니까요. */
> private static LocalDateTime utc(java.time.Instant instant) {
>     return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
> }
> ```

> [!quote]- 실행 기록 원본: 두 방법이 받은 줄, DB에서 합치는 SQL
> ```text out=32-cost
> dto: SQL 3번, 받은 줄 [4, 4, 3] = 11
> sql: SQL 1번, 받은 줄 [5] = 5
> ```
>
> **실제로 나간 SQL**
>
> ```text out=32-sql-sql
>  1  with target as ( -- 한 줄 = 반납한 대여 select rental_id, station_id, rider_id, fee_krw
>       from rental
>       where tenant_id = ? and ride_state = 'CLOSED' and started_utc >= ? and started_utc < ? ), paid as ( -- 한 줄 = 결제가 성공한 대여 select p.rental_id, sum(p.amount_krw) as amount
>       from payment_attempt p
>       join target t on t.rental_id = p.rental_id
>       where p.tenant_id = ? and p.pay_state = 'CAPTURED'
>       group by p.rental_id ) select 0 as is_total, s.station_id, s.name_ko as name, count(t.rental_id) as rentals, count(distinct t.rider_id) as riders, coalesce(sum(t.fee_krw), 0) as billed_krw, coalesce(sum(p.amount), 0) as paid_krw
>       from station s
>       left join target t on t.station_id = s.station_id
>       left join paid p on p.rental_id = t.rental_id
>       where s.tenant_id = ?
>       group by s.station_id, s.name_ko
>       union all select 1, null, '합계', count(*), count(distinct t.rider_id), coalesce(sum(t.fee_krw), 0), coalesce(sum(p.amount), 0)
>       from target t
>       left join paid p on p.rental_id = t.rental_id
>       order by is_total, station_id
>       바인딩 A | 2026-05-17T15:00 | 2026-05-18T15:00 | A | A  → 읽은 행 5
>  2  [commit]
> ```

### 두 방법이 같아도 둘 다 틀릴 수 있어요

한 사람이 두 방법을 모두 만들면 같은 착각을 두 번 할 수 있어요. 그래서 **일부러 틀린 계산**을 만들었어요. 굵은 숫자가 맞는 답과 다른 칸이에요.

| 계산 방법 | 대여 | 이용자 | 청구 | 성공 | 미수 |
|---|---|---|---|---|---|
| **맞는 답** | 4 | 3 | 2,500 | 2,200 | 300 |
| 붙인 다음 바로 더함 (회의의 3,500원) | **5** | 3 | **3,500** | 2,200 | **1,300** |
| 요금에 `distinct` | 4 | 3 | **1,500** | 2,200 | **-700** |
| 결제에 지역을 안 씀 | 4 | 3 | 2,500 | **10,200** | **-7,700** |
| 실패한 결제도 더함 | 4 | 3 | 2,500 | **3,200** | **-700** |
| UTC 날짜로 자름 | 4 | 3 | **2,200** | **1,200** | **1,000** |
| 결제 없는 대여를 버림 | **3** | **2** | 2,500 | 2,200 | 300 |
| 대여소별 이용자를 더함 | 4 | **4** | 2,500 | 2,200 | 300 |
| 대여소를 안쪽 조인 | 4 | 3 | 2,500 | 2,200 | 300 |

돈만 맞춰 보면 아래의 셋을 놓쳐요. 대여소를 안쪽 조인으로 붙인 계산은 합계가 다 맞지만, 0건인 두 곳이 사라져 대여소가 4줄이 아니라 2줄이에요.

"요금에 distinct"는 흔한 처방이지만 답이 아니에요. `sum(distinct 요금)`은 같은 **대여**가 아니라 같은 **금액**을 한 번만 더해요. R02와 R03이 똑같이 1,000원이라 하나가 사라졌어요.

그래서 확인은 세 겹으로 했어요.

![[jpa-32-6_세_길로_구한_답.svg]]

검산용 SQL은 표를 붙이지 않고 **칸마다 따로** 세요. 붙여서 늘어나는 실수를 할 수 없는 길이에요. 느려서 운영에는 못 써도, 작은 데이터의 답을 확인하기에는 좋아요.

**정확히 말하면** 데이터 한 벌에서 맞았다고 끝이 아니에요. 답이 그대로여야 하는 변화와 달라져야 하는 변화를 넣었고, 여섯 경우 모두 두 방법의 답이 같았어요.

| 바꾼 것 | 청구 · 성공 · 미수 | 무엇을 확인하나 |
|---|---|---|
| 실패한 결제 500원을 더함 | 2,500 · 2,200 · 300 | 실패는 낸 돈이 아니에요 |
| R03을 250원씩 네 번에 나눠 냄 | 2,500 · 2,200 · 300 | 나눠 내도 요금은 한 번이에요 |
| B 지역에 같은 번호 `R02`의 결제를 더함 | 2,500 · 2,200 · 300 | 지역이 다르면 다른 대여예요 |
| 네 대여의 요금을 모두 1,000원으로 | 4,000 · 2,200 · 1,800 | 같은 금액도 따로 더해요 |
| 아무도 안 탄 날 | 0 · 0 · 0, 대여소 4줄 | 0건도 답이에요 |
| B 지역을 조회 | 8,000 · 8,000 · 0 | A의 숫자가 섞이지 않아요 |

> [!note]- 더 깊이: 칸마다 따로 세는 검산용 SQL
> ```java src=Ch32StatsTest#independent
> /** 검산용 SQL이에요. 조인을 쓰지 않고 칸마다 따로 세서, 두 구현과 다른 길로 가요. */
> static final String CHECK = """
>         select s.station_id,
>           (select count(*)
>             from rental r where %1$s) as rentals,
>           (select count(distinct r.rider_id)
>             from rental r where %1$s) as riders,
>           (select coalesce(sum(r.fee_krw), 0)
>             from rental r where %1$s) as billed,
>           (select coalesce(sum(p.amount_krw), 0) from payment_attempt p
>             where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
>               and exists (select 1 from rental r
>                           where r.rental_id = p.rental_id and %1$s)) as paid
>         from station s where s.tenant_id = 'A' order by s.station_id
>         """.formatted("""
>         r.tenant_id = 'A' and r.station_id = s.station_id
>                 and r.ride_state = 'CLOSED'
>                 and r.started_utc >= '2026-05-17 15:00:00'
>                 and r.started_utc < '2026-05-18 15:00:00'""");
> ```

> [!note]- 더 깊이: 붙인 다섯 행을 그대로 검산하는 도구 JoinCheck
> 실습에는 순수 자바로 만든 검산기 `JoinCheck`가 있어요. 대여와 결제를 붙인 다섯 행을 받아, 대여는 대여 번호로, 결제는 결제 번호로 한 번씩만 더해요. 결과는 `[행, 대여, 이용자, 청구, 성공, 미수]` 순서예요.
>
> 더 중요한 일은 **이상한 입력을 거절하는 것**이에요. 같은 결제가 두 번 들어왔을 때 조용히 더하거나 빼면, 앞 단계의 잘못을 숨기게 돼요.
>
> ```text out=32-joincheck
> DB의 다섯 행: [5, 4, 3, 2500, 2200, 300]
> 같은 결제가 두 번: 거절 - duplicate payment
> 같은 대여에 다른 요금: 거절 - conflicting bill
> 다른 지역의 행: 거절 - unexpected tenant
> ```
>
> **다섯 행을 만드는 SQL**
>
> ```java src=Ch32StatsTest#five-rows
> String fiveRows = """
>         select r.tenant_id, r.rental_id, r.rider_id, r.fee_krw,
>                p.attempt_id, p.amount_krw
>         from rental r
>         left join payment_attempt p
>           on p.tenant_id = r.tenant_id and p.rental_id = r.rental_id
>          and p.pay_state = 'CAPTURED'
>         where r.tenant_id = 'A' and r.ride_state = 'CLOSED'
>           and r.started_utc >= '2026-05-17 15:00:00'
>           and r.started_utc <  '2026-05-18 15:00:00'
>         order by r.rental_id, p.attempt_id""";
> ```

> [!quote]- 실행 기록 원본: 틀린 계산과 바꾼 데이터
> ```text out=32-wrong
> 맞는 답 | 4 | 3 | 2,500 | 2,200 | 300
> 붙인 다음 바로 더함 | 5 | 3 | 3,500 | 2,200 | 1,300
> 요금에 distinct | 4 | 3 | 1,500 | 2,200 | -700
> 결제에 지역을 안 씀 | 4 | 3 | 2,500 | 10,200 | -7,700
> 실패한 결제도 더함 | 4 | 3 | 2,500 | 3,200 | -700
> 결제 없는 대여를 버림 | 3 | 2 | 2,500 | 2,200 | 300
> UTC 날짜로 자름 | 4 | 3 | 2,200 | 1,200 | 1,000
> 대여소별 이용자를 더함 | 4 | 4 | 2,500 | 2,200 | 300
> 대여소를 join으로 붙임: 합계는 맞고 대여소가 2줄 (맞는 답은 4줄)
> ```
>
> **데이터를 바꿨을 때의 합계**
>
> ```text out=32-counter
> 실패만 한 결제 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 한 대여를 네 번에 나눠 냄 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> B 지역에 같은 번호의 결제를 더함 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 요금이 모두 같음 → 합계: 대여 4, 이용자 3, 청구 4,000, 성공 2,200, 미수 1,800
> 아무도 안 탄 날 → 대여소 4줄, 합계: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> B 지역 → 합계: 대여 1, 이용자 1, 청구 8,000, 성공 8,000, 미수 0
> ```

### 사람 수는 줄끼리 더하면 안 돼요

![[jpa-32-4_이용자_수는_더하면_안_돼요.svg]]

돈은 대여소별로 더해도 돼요. 대여 하나가 대여소 하나에만 속하니까요. 사람은 두 대여소에서 탈 수 있어요. 그래서 자바에서는 합계용 `Set`을 새로 만들었고, SQL에서는 합계 줄에 `count(distinct rider_id)`를 다시 썼어요.

**정확히 말하면** 겹치지 않게 나눈 건수와 금액은 더할 수 있지만, **고유한 사람 수, 평균, 중앙값은 더할 수 없어요.** 날마다 센 이용자 수를 30번 더해도 "한 달 동안 이용한 사람 수"가 되지 않아요. 하루치 통계를 저장해 두고 한 달을 보여 주는 화면에서 자주 틀려요.

### 조회가 셋이면 그 사이에 다른 커밋이 끼어들어요

![[jpa-32-5_조회_사이에_끼어든_커밋.svg]]

그 사이에 R06이 반납되고, R04의 남은 300원도 결제됐어요. 미수 0원은 **어느 순간에도 없었던 숫자**예요.

| 언제의 숫자인가 | 대여 | 청구 | 성공 | 미수 |
|---|---|---|---|---|
| 바뀌기 전 | 4 | 2,500 | 2,200 | 300 |
| `READ COMMITTED`의 보고서 | 4 | 2,500 | **2,500** | **0** |
| `REPEATABLE READ`의 보고서 | 4 | 2,500 | 2,200 | 300 |
| 바뀐 뒤 | 5 | 3,500 | 3,500 | 0 |

**격리 수준**은 트랜잭션이 다른 커밋을 언제부터 볼지 정하는 설정이에요. `REPEATABLE READ`로 올리면 세 조회가 모두 처음 읽은 순간을 봐요.

**정확히 말하면** SQL 하나는 `READ COMMITTED`에서도 자기가 시작한 순간의 데이터만 봐요. 그래서 DB에서 합치는 방법은 기본 설정으로도 섞이지 않아요. 조회를 나눴다면 아래 둘이 모두 필요해요.

- **트랜잭션 하나로 묶기.** 묶지 않으면 조회마다 트랜잭션이 따로라서, 격리 수준을 올려도 소용이 없어요.
- **`@Transactional(isolation = Isolation.REPEATABLE_READ)`를 직접 적기.** MySQL은 기본값이 이미 `REPEATABLE READ`지만 PostgreSQL은 `READ COMMITTED`예요. 적어 두지 않으면 DB를 바꿀 때 조용히 틀려요.

> [!quote]- 실행 기록 원본: 조회 사이에 커밋이 끼어든 결과
> ```text out=32-between
> 바뀌기 전: 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> READ COMMITTED : 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,500, 미수 0
> REPEATABLE READ: 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 바뀐 뒤:   합계: 대여 5, 이용자 4, 청구 3,500, 성공 3,500, 미수 0
> ```

### 같은 생각이라도 언어마다 쓸 수 있는 문법이 달라요

"먼저 줄인 결과를 다시 붙이기"를 JPA의 언어로도 쓸 수 있을까요? 언어마다 달라요.

| 언어 | `with`나 `from (서브쿼리)`를 쓸 수 있나요? | 확인한 방법 |
|---|---|---|
| JPQL (JPA 표준) | 없어요. 서브쿼리는 `where`와 `having`에서만 써요 | 명세 4.6.12절 |
| HQL (Hibernate) | 둘 다 있어요 | `with`를 실행해 대여소 네 줄이 같은 것을 봤어요 |
| Querydsl의 `JPAQuery` | `with` 메서드가 없어요 | 7.8 라이브러리의 클래스를 열어 봤어요 |
| Querydsl의 `HibernateQuery` | `with` 메서드가 있어요 | 메서드만 봤고, 실행하지는 않았어요 |
| 네이티브 SQL | DB가 지원하면 모두 돼요 | 앞에서 DB로 합친 SQL이에요 |

표준 JPQL만으로 쓰려고 조회를 셋으로 나눈 거예요. HQL은 조회 하나로 줄지만 Hibernate를 떠날 때, 네이티브 SQL은 DB를 떠날 때 다시 써야 해요.

> [!note]- 더 깊이: HQL의 with로 쓴 같은 통계
> 표 대신 엔티티의 이름을 쓰고, 상태와 시각의 변환은 Hibernate가 해 줘요. 합계 줄은 빼고 대여소별 줄만 구했어요.
>
> ```java src=Ch32StatsTest#hql
> String hql = """
>         with target as (
>           select r.id.rentalId as rentalId, r.stationId as stationId,
>                  r.riderId as riderId, r.feeKrw as fee
>           from Rental r
>           where r.id.tenantId = :tenant and r.rideState = CLOSED
>             and r.startedUtc >= :from and r.startedUtc < :until
>         ), paid as (
>           select p.rentalId as rentalId, sum(p.amountKrw) as amount
>           from PaymentAttempt p
>           where p.id.tenantId = :tenant and p.payState = CAPTURED
>             and p.rentalId in (select t.rentalId from target t)
>           group by p.rentalId
>         )
>         select s.id.stationId, s.nameKo, count(t.rentalId),
>                count(distinct t.riderId),
>                coalesce(sum(t.fee), 0), coalesce(sum(p.amount), 0)
>         from Station s
>         left join target t on t.stationId = s.id.stationId
>         left join paid p on p.rentalId = t.rentalId
>         where s.id.tenantId = :tenant
>         group by s.id.stationId, s.nameKo
>         order by s.id.stationId""";
> ```
>
> **결과**
>
> ```text out=32-hql
> S1 가람역: 대여 2, 이용자 2, 청구 2,000, 성공 2,000, 미수 0
> S2 도서관: 대여 2, 이용자 2, 청구 500, 성공 200, 미수 300
> S3 시청: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> S4 공원: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> SQL 1번
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 엔티티를 모두 읽어 자바에서 더해요 | 대여마다 결제를 읽으러 가서 SQL이 대여 수만큼 나가요. 하루 1,000건이면 객체 수천 개로 숫자 몇 줄을 만들어요 | 필요한 값만 DTO로 읽거나 DB에서 더해요 |
| 합계가 안 맞으면 `distinct`를 붙여 봐요 | 숫자가 우연히 맞을 수도 있어서 더 위험해요 | "지금 한 줄이 대여인가, 결제인가?"에 먼저 답해요 |
| 지역 조건을 한쪽 표에만 써요 | 결제를 대여 번호로만 붙이면 B 지역의 `R02`에 낸 8,000원이 따라와 성공이 10,200원이 돼요 | `tenant_id`와 `rental_id`를 함께 써서 붙여요 |
| 시험의 기대값을 같은 메서드로 구해요 | `report()`를 `report()`로 확인하면 언제나 초록이에요 | 사람이 정한 숫자를 적어요 |

### 더 나은 선택

돌멩이 서비스는 **DB에서 합치는 방법을 운영용으로** 골랐어요. 조회가 하나라 섞이지 않고, 앱이 받는 줄이 대여 수와 상관없이 일정하기 때문이에요. 자바에서 합치는 방법은 시험에서 답을 맞춰 보는 짝으로 남겼어요.

| | 자바에서 합치기 | DB에서 합치기 |
|---|---|---|
| SQL과 받은 줄 | 3번, 11줄 | 1번, 5줄 |
| 만드는 객체 | 대여와 결제 수만큼 늘어요 | 대여소 수만큼이에요 |
| 규칙을 바꾸기 | 자바라서 나눠서 시험하기 쉬워요 | SQL 한 덩어리를 읽어야 해요 |
| 열 이름이 바뀌면 | 매핑 한 곳만 고쳐요 | 매핑과 함께 SQL도 찾아서 고쳐요 |
| 조심할 것 | `REPEATABLE READ`와 메모리 | DB마다 다른 문법, 시각 변환 |
| 언제 좋을까 | 건수가 적고 계산이 복잡할 때 | 건수가 많고 더하기만 할 때 |

DB에서 합친다고 언제나 **빠른 것은 아니에요.** 10만 건에서는 걸린 시간이 비슷하거나 더 길기도 했고, 앱의 메모리만 크게 줄었어요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33|33장]]).

하루치 합계를 미리 저장하는 **집계 표**는 이 조회가 정말 느려진 다음에 만들어요. 그때부터는 원본이 바뀔 때 집계도 고치고, 둘이 어긋났는지 확인하는 일이 새로 생겨요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 정산팀이 "그날 **결제된** 금액"을 달라고 해요. 지금 표만으로 구할 수 있을까요? 무엇이 더 필요하고, 숫자는 어떻게 달라질까요? [[JPA_연습문제#^ex-32|연습문제 32]] · [[JPA_연습문제_해설#^sol-32|해설 32]]

**면접 질문**: "대여와 결제를 조인해서 매출을 구했더니 금액이 부풀었어요. 왜 그렇고 어떻게 고치나요?"
- 꼬리 질문: `sum(distinct 금액)`으로 고치면 안 되는 이유는 무엇인가요?
- 꼬리 질문: 통계를 여러 번 나눠 조회할 때 격리 수준을 왜 생각해야 하나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-32|면접 질문 32]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 1:N 조인은 부모 행을 자식 수만큼 늘리므로, 자식을 부모 키로 먼저 집계한 다음 조인해요.
2. 서로 다른 두 구현과 손으로 정한 기대값을 줄과 칸마다 비교하고, 실패·분할·0건·다른 지역·같은 금액의 반례를 넣어요.
3. 고유 이용자 수는 부분의 합으로 구할 수 없고, 여러 SQL로 나눈 통계는 `REPEATABLE READ` 같은 한 시점의 읽기가 필요해요.

**다음 장으로 넘어갈 기준**: 틀린 계산 가운데 셋을 골라, 어느 칸이 왜 달라지는지 그림 없이 말할 수 있으면 돼요.

### 출처

- 서브쿼리를 쓸 수 있는 자리: [Jakarta Persistence 3.2 명세 4.6.12절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5196), 묶어서 더하기: [4.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5410)
- HQL의 `with`와 `from`의 서브쿼리: [Hibernate 7.4 사용자 안내서 With clause](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-with-cte), [Derived roots](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-derived-root)
- `JdbcClient`: [Spring Framework 7.0 JdbcClient](https://docs.spring.io/spring-framework/reference/7.0/data-access/jdbc/core.html#jdbc-JdbcClient)
- SQL 하나가 보는 시점과 트랜잭션이 보는 시점: [PostgreSQL 17 트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html), [MySQL 8.4 Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html)
- 직접 실행: `Ch32StatsTest` 7개를 MySQL 8.4와 PostgreSQL 17에서 실행했고, 두 DB의 결과가 모두 같았어요. Querydsl의 `with`는 라이브러리의 메서드만 확인했어요

---

## 33장. 조회 API를 빠르게 만들면서 결과를 지켰을까? ^jpa-33

### 먼저 답부터

**네. 답이 같은지 먼저 확인하고, 한 번에 하나씩만 바꿔서 시간을 쟀어요.**

![[jpa-33-1_같은_500건을_만드는_네_방법.svg]]

- 빨라졌어도 **답이 달라졌다면** 개선이 아니에요. 순서, 빈 쪽, 겹친 줄까지 봐요.
- 조회 방법과 인덱스를 **함께 바꾸면** 무엇이 효과였는지 알 수 없어요.
- 느린 이유는 보통 **DB가 읽은 줄**이나 **SQL의 횟수**에 있어요. 그 둘부터 세요.

### 어떤 일이 있었나요

> 관리 화면의 "반납한 대여 목록"이 느리다는 신고가 왔어요. 한 사람은 인덱스를 만들고, 다른 사람은 `join fetch`를 붙여 함께 배포했어요. 빨라졌어요. 며칠 뒤 "목록에서 대여가 하나씩 빠져요"라는 신고가 왔어요. 무엇이 빨라지게 했고, 무엇이 빠지게 했을까요?

이 장을 마치면 10만 건에서 조회를 고칠 때 답을 지키면서, 효과가 있던 변경과 없던 변경을 숫자로 가려낼 수 있어요.

먼저 알면 좋은 것: [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21|21장]]의 N+1, [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23|23장]]의 이어 읽기(커서)

### 눈으로 따라가기: 같은 스무 줄에 SQL이 22번에서 1번까지 달랐어요

![[jpa-33-2_네_방법이_보낸_SQL.svg]]

A 지역 가람역에서 2월 첫 주에 끝난 대여를 최신순으로 보여 주는 화면이에요. 한 줄에는 번호, 시각, 대여소 이름, 요금, 낸 돈이 들어가요. 데이터는 대여 10만 건, 결제 시도 10만 건이에요.

**코드: 화면에 쓸 다섯 값만 묻는 전용 DTO 조회**

```java src=Ways#dto
static List<RentalItem> dto(EntityManager em, Cursor cursor, int size) {
    return query(em, DTO, RentalItem.class, cursor, size).getResultList();
}

private static final String DTO = """
            select new pebble.measure.RentalItem(
                r.id.rentalId, r.startedUtc, s.nameKo, r.feeKrw,
                coalesce((select sum(p.amountKrw) from PaymentAttempt p
                          where p.rental = r and p.payState = CAPTURED), 0L))
            from Rental r join r.station s""";
```

> [!note]- 더 깊이: 네 방법의 코드와, 10만 건을 만드는 규칙
> ```java src=Ways#ways
> static List<RentalItem> lazy(EntityManager em, Cursor cursor, int size) {
>     return query(em, "select r from Rental r", Rental.class, cursor, size)
>             // 한 건마다 결제를 읽어요
>             .getResultStream().map(Ways::item).toList();
> }
> 
> static List<RentalItem> batch(EntityManager em, Cursor cursor, int size) {
>     em.unwrap(Session.class).setFetchBatchSize(100);      // 결제를 모아 읽어요
>     return query(em, "select r from Rental r join fetch r.station",
>             Rental.class, cursor, size)
>             .getResultList().stream().map(Ways::item).toList();
> }
> 
> static List<RentalItem> idsFirst(EntityManager em, Cursor cursor, int size) {
>     List<RentalId> ids = query(em, "select r.id from Rental r",
>             RentalId.class, cursor, size).getResultList();
>     if (ids.isEmpty()) return List.of();
>     Map<RentalId, Rental> found = em.createQuery("""
>             select r from Rental r join fetch r.station
>             left join fetch r.attempts where r.id in :ids""", Rental.class)
>             .setParameter("ids", ids).getResultStream()
>             .collect(Collectors.toMap(Rental::getId, Function.identity()));
>     return ids.stream().map(found::get)      // 번호의 순서대로 다시 놓아요
>             .map(Ways::item).toList();
> }
> 
> static List<RentalItem> dto(EntityManager em, Cursor cursor, int size) {
>     return query(em, DTO, RentalItem.class, cursor, size).getResultList();
> }
> 
> private static final String DTO = """
>             select new pebble.measure.RentalItem(
>                 r.id.rentalId, r.startedUtc, s.nameKo, r.feeKrw,
>                 coalesce((select sum(p.amountKrw) from PaymentAttempt p
>                           where p.rental = r and p.payState = CAPTURED), 0L))
>             from Rental r join r.station s""";
> ```
>
> **난수를 쓰지 않아서 누가 만들어도 같은 10만 건**
>
> ```java src=BigData#rule
> record RentalRow(String tenant, String id, String station, String rider,
>                  LocalDateTime startedUtc, String state, Integer fee) {}
> record AttemptRow(String tenant, String id, String rental, String state,
>         int amount) {}
> 
> static RentalRow rental(int i) {
>     int d = i / 1000;  // 며칠째인지 (0~99)
>     int u = i % 1000;  // 그날의 몇 번째인지
>     boolean open = i % 10 == 0;
>     return new RentalRow(u < 800 ? "A" : "B", "R%06d".formatted(i),
>             u % 100 < 60 ? "S1" : "S2", "U" + i % 997,
>             LocalDateTime.of(2026, 1, 1, 0, 0).plusDays(d).plusSeconds(u / 2 * 120L),
>             open ? "OPEN" : "CLOSED", open ? null : 1000);
> }
> 
> static List<AttemptRow> attempts(int i) {
>     String tenant = i % 1000 < 800 ? "A" : "B";
>     return switch (i % 10) {
>         case 0, 2 -> List.of();                               // 결제한 적 없음
>         case 1 -> List.of(attempt(tenant, i, 1, "FAILED", 1000),
>                           attempt(tenant, i, 2, "CAPTURED", 600),
>                           attempt(tenant, i, 3, "CAPTURED", 400));
>         default -> List.of(attempt(tenant, i, 1, "CAPTURED", 1000));
>     };
> }
> ```

#### 실행 직전: 답이 같은지 무엇으로 확인할까요?

네 방법끼리 비교하면 모두 같이 틀린 경우를 놓쳐요. 그래서 데이터를 만든 **규칙만 보고 자바로 정답 3,024건을 따로 계산**했어요. DB에는 묻지 않았어요. 첫 20건, 첫 500건, 다음 20건, 끝난 뒤의 빈 쪽을 정답과 견주면 어디가 가장 틀리기 쉬울까요?

#### 실행 직후: 답은 모두 같았고, 한 일의 양은 달랐어요

| 500건을 만들 때 | SQL | 받은 줄 | 만든 엔티티 |
|---|---|---|---|
| 지연 로딩 | 502번 | 1,056 | 1,056 |
| 배치 로딩 (100개씩) | 6번 | 1,055 | 1,056 |
| 번호 먼저 | 2번 | 1,110 | 1,056 |
| 전용 DTO | 1번 | 500 | 0 |

번호 먼저 읽는 방법은 번호를 읽을 때 500줄, 상세를 읽을 때 610줄을 받아서 줄이 조금 더 많아요. 대신 SQL은 두 번으로 끝나요.

**정확히 말하면** SQL의 횟수는 JDBC에서 실행한 문장의 수예요. 배치로 묶어 보낸 저장이나, 큰 결과를 나눠 받는 왕복까지 세지는 않아요. 엔티티의 수는 Hibernate의 통계에서 읽었어요. 두 도구가 보는 자리가 달라서 숫자를 서로 바꿔 쓰면 안 돼요.

> [!quote]- 실행 기록 원본: 데이터 검산, 정답과 비교, SQL과 줄의 수
> ```text out=33-data
> 대여 100,000건, 결제 시도 100,000건
> 조건에 맞는 대여 3,024건, 그 결제 시도 3,360건, 왼쪽 조인 3,696행
> 청구 3,024,000원, 성공 2,688,000원, 미수 336,000원
> 첫 20건: R037759 … R037738
> ```
>
> **정답과 비교**
>
> ```text out=33-same
> 지연 로딩: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 배치 로딩 100: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 번호 먼저: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 전용 DTO: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 20건씩 끝까지: 152쪽, 모두 3,024건, 겹친 번호 0개, 같은 시각이 경계에 걸린 곳 67번
> 7건씩 끝까지: 432쪽, 모두 3,024건, 겹친 번호 0개, 같은 시각이 경계에 걸린 곳 192번
> ```
>
> **SQL과 줄의 수**
>
> ```text out=33-counts
> 방법 | 한 쪽 | SQL 실행 | 읽은 행 | 만든 엔티티
> 지연 로딩 | 20 | 22 | 43 | 43
> 배치 로딩 100 | 20 | 2 | 42 | 43
> 번호 먼저 | 20 | 2 | 44 | 43
> 전용 DTO | 20 | 1 | 20 | 0
> 지연 로딩 | 500 | 502 | 1,056 | 1,056
> 배치 로딩 100 | 500 | 6 | 1,055 | 1,056
> 번호 먼저 | 500 | 2 | 1,110 | 1,056
> 전용 DTO | 500 | 1 | 500 | 0
> ```

> [!quote]- 실행 기록 원본: 네 방법이 첫 20건에 보낸 SQL
> **전용 DTO**
>
> ```text out=33-sql-DTO
>  1  select r1_0.rental_id,r1_0.started_utc,s1_0.name_ko,r1_0.fee_krw,coalesce((select sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state='CAPTURED'),0)
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  [commit]
> ```
>
> **번호 먼저**
>
> ```text out=33-sql-번호
>  1  select r1_0.rental_id,r1_0.tenant_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A | R037758 | A | R037757 | A | R037756 | A | R037755 | A | R037754 | A | R037753 | A | R037752 | A | R037751 | A | R037749 | A | R037748 | A | R037747 | A | R037746 | A | R037745 | A | R037744 | A | R037743 | A | R037742 | A | R037741 | A | R037739 | A | R037738 | A  → 읽은 행 24
>  3  [commit]
> ```
>
> **배치 로딩.** 배치 크기가 100이라 남는 자리를 `null`로 채워요. 건수가 달라도 같은 SQL을 다시 쓰려는 거예요
>
> ```text out=33-sql-배치
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A | R037758 | A | R037757 | A | R037756 | A | R037755 | A | R037754 | A | R037753 | A | R037752 | A | R037751 | A | R037749 | A | R037748 | A | R037747 | A | R037746 | A | R037745 | A | R037744 | A | R037743 | A | R037742 | A | R037741 | A | R037739 | A | R037738 | A | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null  → 읽은 행 22
>  3  [commit]
> ```
>
> **지연 로딩**
>
> ```text out=33-sql-지연
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A  → 읽은 행 1
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  4  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037758 | A  → 읽은 행 1
>  5  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037757 | A  → 읽은 행 1
>  6  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037756 | A  → 읽은 행 1
>  7  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037755 | A  → 읽은 행 1
>  8  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037754 | A  → 읽은 행 1
>  9  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037753 | A  → 읽은 행 1
> 10  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037752 | A  → 읽은 행 0
> 11  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037751 | A  → 읽은 행 3
> 12  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037749 | A  → 읽은 행 1
> 13  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037748 | A  → 읽은 행 1
> 14  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037747 | A  → 읽은 행 1
> 15  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037746 | A  → 읽은 행 1
> 16  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037745 | A  → 읽은 행 1
> 17  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037744 | A  → 읽은 행 1
> 18  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037743 | A  → 읽은 행 1
> 19  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037742 | A  → 읽은 행 0
> 20  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037741 | A  → 읽은 행 3
> 21  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037739 | A  → 읽은 행 1
> 22  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037738 | A  → 읽은 행 1
> 23  [commit]
> ```

### 시각만 넘기면 같은 시각의 다음 건이 사라져요

![[jpa-33-3_같은_시각이_쪽의_끝에_걸리면.svg]]

목록에서 대여가 빠진 이유예요. 이 데이터는 2분마다 두 건이 시작해요. 두 건이 쪽의 경계에 걸리면, "이 시각보다 앞선 것"이라는 조건이 남은 한 건까지 버려요. 오류도 없고, 첫 쪽만 봐서는 알 수 없어요.

**코드: 시각이 같으면 번호까지 비교하는 조건**

```java src=Ways#condition
private static final String WHERE = """
        where r.id.tenantId = 'A' and r.stationId = 'S1'
          and r.rideState = CLOSED
          and r.startedUtc >= :from and r.startedUtc < :until""";
private static final String NEXT = """
        and (r.startedUtc < :at
             or (r.startedUtc = :at and r.id.rentalId < :id))""";
private static final String ORDER =
        " order by r.startedUtc desc, r.id.rentalId desc";
```

**정확히 말하면** 한 쪽이 20건이면 경계에 걸린 곳이 67번, 7건이면 192번이었어요. 그래서 시험은 **끝까지 넘겨 보고**, 모은 번호가 정답과 같은지, 겹친 것은 없는지 봐야 해요. 괄호도 지켜요. `or`를 괄호로 묶지 않으면 지역 조건이 풀려서 다른 지역의 대여가 나와요.

> [!quote]- 실행 기록 원본: 시각만 넘겼을 때의 첫 두 쪽과 잃은 건수
> ```text out=33-lost
> 1쪽: [R037759, R037758, R037757, R037756, R037755, R037754, R037753]
> 2쪽: [R037751, R037749, R037748, R037747, R037746, R037745, R037744]
> 시각만 넘겨 끝까지: 2,940건. 정답은 3,024건이라 84건을 잃었어요
> ```

### 스무 줄에서는 작던 차이가 오백 줄에서 커져요

| 중앙값 (p95) | MySQL 20건 | MySQL 500건 | PostgreSQL 20건 | PostgreSQL 500건 |
|---|---|---|---|---|
| 지연 로딩 | 9.9 (16.2) | 189.3 (218.0) | 4.4 (7.0) | 75.3 (98.2) |
| 배치 로딩 | 4.3 (5.9) | 24.5 (28.6) | 2.7 (3.6) | 33.4 (44.1) |
| 번호 먼저 | 3.9 (5.5) | 21.8 (27.8) | 2.6 (3.9) | 20.3 (26.3) |
| 전용 DTO | 2.5 (3.9) | 8.9 (12.1) | 1.2 (1.7) | 4.4 (6.4) |

단위는 밀리초예요. **중앙값**은 줄 세웠을 때 가운데 값이고, **p95**는 100번 가운데 95번이 이 안에 끝났다는 값이에요. 평균은 한 번 튄 값에 끌려가서 쓰지 않았어요.

20건짜리 화면이라면 배치 로딩과 번호 먼저는 거의 같아요. 코드가 쉬운 배치 로딩으로 충분해요. 전용 DTO가 빠른 것은 SQL이 한 번이라서만이 아니에요. 엔티티를 만들지 않고, 변경을 확인할 원본도 남기지 않아서 500건에 할당한 메모리가 7,411KB에서 1,055KB로 줄었어요(MySQL).

**정확히 말하면** 앱과 DB가 같은 컴퓨터에 있어서 한 번 오가는 시간이 거의 0이었어요. 실제 서비스처럼 네트워크를 건너면 **SQL이 여러 번인 방법일수록 더 느려져요.** 한 번 오가는 데 1ms만 걸려도 지연 로딩의 502번은 0.5초가 더해져요. 이 0.5초는 재지 않고 계산한 값이에요.

> [!note]- 더 깊이: 시간을 재는 코드
> 한 방법을 몰아서 재면 나중에 잰 쪽이 유리해요. DB의 캐시가 데워지고 자바의 컴파일도 끝나니까요. 그래서 **네 방법을 번갈아** 실행하고, 앞의 준비 실행은 버렸어요. SQL을 세는 도구와 Hibernate의 통계는 껐어요.
>
> ```java src=Clock#rounds
> static Map<String, Result> compare(Map<String, Runnable> ways, int warmUp,
>         int rounds) {
>     Map<String, List<double[]>> samples = new LinkedHashMap<>();
>     for (int i = -warmUp; i < rounds; i++) {   // 준비 실행은 버려요
>         for (var way : ways.entrySet()) {
>             long bytes = THREADS.getCurrentThreadAllocatedBytes();
>             long start = System.nanoTime();
>             way.getValue().run();
>             long nanos = System.nanoTime() - start;
>             bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
>             if (i >= 0) samples.computeIfAbsent(way.getKey(), k -> new ArrayList<>())
>                     .add(new double[] {nanos / 1e6, bytes / 1024.0});
>         }
>     }
>     Map<String, Result> results = new LinkedHashMap<>();
>     samples.forEach((name, all) -> results.put(name,
>             new Result(at(all, 0, 0.5), at(all, 0, 0.95), at(all, 1, 0.5))));
>     return results;
> }
> ```

> [!quote]- 실행 기록 원본: 두 DB의 시간과 할당한 메모리
> **MySQL 8.4**
>
> ```text out=33-speed
> 방법 | 한 쪽 | 중앙값 ms | p95 ms | 할당 KB
> 지연 로딩 | 20 | 9.9 | 16.2 | 333
> 배치 로딩 100 | 20 | 4.3 | 5.9 | 312
> 번호 먼저 | 20 | 3.9 | 5.5 | 224
> 전용 DTO | 20 | 2.5 | 3.9 | 67
> 지연 로딩 | 500 | 189.3 | 218.0 | 7,411
> 배치 로딩 100 | 500 | 24.5 | 28.6 | 3,626
> 번호 먼저 | 500 | 21.8 | 27.8 | 3,818
> 전용 DTO | 500 | 8.9 | 12.1 | 1,055
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-speed
> 방법 | 한 쪽 | 중앙값 ms | p95 ms | 할당 KB
> 지연 로딩 | 20 | 4.4 | 7.0 | 139
> 배치 로딩 100 | 20 | 2.7 | 3.6 | 199
> 번호 먼저 | 20 | 2.6 | 3.9 | 153
> 전용 DTO | 20 | 1.2 | 1.7 | 31
> 지연 로딩 | 500 | 75.3 | 98.2 | 3,126
> 배치 로딩 100 | 500 | 33.4 | 44.1 | 2,535
> 번호 먼저 | 500 | 20.3 | 26.3 | 2,705
> 전용 DTO | 500 | 4.4 | 6.4 | 567
> ```

### 조회 코드를 그대로 두고 인덱스만 바꿨어요

![[jpa-33-4_필요한_20건을_위해_읽은_줄.svg]]

전용 DTO 조회 하나를 고정하고 잰 결과예요. **인덱스**는 표의 줄을 정해진 순서로 적어 둔 찾아보기예요. 없으면 표를 처음부터 끝까지 읽어야 해요.

두 DB의 출발점이 달랐어요. MySQL은 외래 키를 만들면 그 열의 인덱스도 만들어 줘요. PostgreSQL은 만들지 않아요. 그래서 대여 20건의 결제를 찾을 때마다 10만 줄을 처음부터 읽었어요. **같은 이관 파일로 만든 표라도 실제 인덱스 목록부터 봐야 해요.**

**코드: 목록 화면의 조건과 정렬을 그대로 따라간 인덱스**

```java src=Lab#list-index
static void createListIndex() {
    if (indexes("rental").toString().contains(LIST_INDEX)) return;
    jdbc.execute("create index " + LIST_INDEX
            + " on rental (tenant_id, station_id, ride_state,"
            + " started_utc, rental_id)");
    analyze();
}
```

열의 순서에는 이유가 있어요. 값이 하나로 정해지는 조건(지역, 대여소, 상태)이 앞, 범위와 정렬에 쓰는 시각이 그다음, 같은 시각의 순서를 정하는 번호가 마지막이에요. 그러면 DB가 끝에서부터 20줄만 읽고 멈춰요.

**정확히 말하면** 인덱스는 공짜가 아니에요. 대여를 저장하고 상태를 바꿀 때마다 인덱스도 고쳐야 해요. MySQL에서는 이미 있는 것과 같은 결제 인덱스를 또 만들지 않았어요. 반대로 MySQL은 새 인덱스가 외래 키의 일을 대신할 수 있으면 자동으로 만든 것을 **조용히 지우기도** 해요. 나중에 새 인덱스를 지우려고 하면 "외래 키에 필요하다"는 오류가 나요. 실습에서도 이 오류를 만났어요.

> [!note]- 더 깊이: 실행 계획에서 읽은 줄 찾기
> DB에 `explain analyze`를 붙이면 실제로 실행하고, 단계마다 읽은 줄을 알려 줘요. `rows`는 한 번에 나온 줄, `loops`는 반복한 횟수라서 **둘을 곱해** 읽어요. 비용과 시간은 빼고 옮겼어요.
>
> **MySQL, 처음.** 아래쪽 `rows=80000`이 A 지역의 대여를 모두 읽은 줄이에요
>
> ```text out=33-plan-1
> -> Limit: 20 row(s) (rows=20 loops=1)
>     -> Sort: started_utc DESC, rental_id DESC, limit input to 20 row(s) per chunk (rows=20 loops=1)
>         -> Filter: ((ride_state = 'CLOSED') and (station_id = 'S1') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00')) (rows=3024 loops=1)
>             -> Index lookup on r1_0 using PRIMARY (tenant_id='A') (rows=80000 loops=1)
> -> Select #2 (subquery in projection; dependent)
>     -> Aggregate: sum(amount_krw) (rows=1 loops=20)
>         -> Filter: (pay_state = 'CAPTURED') (rows=1 loops=20)
>             -> Index lookup on pa1_0 using tenant_id (tenant_id=tenant_id, rental_id=rental_id) (rows=1.1 loops=20)
> ```
>
> **PostgreSQL, 처음.** `payment_attempt`의 `Rows Removed by Filter: 99999`와 `loops=20`을 보세요
>
> ```text out=postgres/33-plan-1
> Limit (rows=20 loops=1)
>   ->  Result (rows=20 loops=1)
>         ->  Sort (rows=20 loops=1)
>               Sort Key: started_utc DESC, rental_id DESC
>               Sort Method: top-N heapsort  Memory: 27kB
>               ->  Nested Loop (rows=3024 loops=1)
>                     ->  Seq Scan on station s1_0 (rows=1 loops=1)
>                           Filter: (((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text))
>                           Rows Removed by Filter: 3
>                     ->  Seq Scan on rental r1_0 (rows=3024 loops=1)
>                           Filter: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text) AND ((ride_state)::text = 'CLOSED'::text))
>                           Rows Removed by Filter: 96976
>         SubPlan 1
>           ->  Aggregate (rows=1 loops=20)
>                 ->  Seq Scan on payment_attempt pa1_0 (rows=1 loops=20)
>                       Filter: (((rental_id)::text = (rental_id)::text) AND ((tenant_id)::text = (tenant_id)::text) AND ((pay_state)::text = 'CAPTURED'::text))
>                       Rows Removed by Filter: 99999
> ```
>
> **PostgreSQL, 두 인덱스를 모두 만든 뒤.** 결제를 찾을 때 `tenant_id`와 `rental_id`를 함께 써요
>
> ```text out=postgres/33-plan-3
> Limit (rows=20 loops=1)
>   ->  Nested Loop (rows=20 loops=1)
>         ->  Index Scan Backward using ix_rental_list on rental r1_0 (rows=20 loops=1)
>               Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>         ->  Materialize (rows=1 loops=20)
>               ->  Seq Scan on station s1_0 (rows=1 loops=1)
>                     Filter: (((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text))
>                     Rows Removed by Filter: 3
>         SubPlan 1
>           ->  Aggregate (rows=1 loops=20)
>                 ->  Index Scan using ix_attempt_rental on payment_attempt pa1_0 (rows=1 loops=20)
>                       Index Cond: (((tenant_id)::text = (tenant_id)::text) AND ((rental_id)::text = (rental_id)::text))
>                       Filter: ((pay_state)::text = 'CAPTURED'::text)
>                       Rows Removed by Filter: 0
> ```

> [!quote]- 실행 기록 원본: 두 DB의 인덱스 목록과 시간
> **MySQL 8.4**
>
> ```text out=33-index
> [처음] 표를 만들 때 생긴 인덱스
>   rental: PRIMARY (tenant_id, rental_id)
>   rental: tenant_id (tenant_id, station_id)
>   payment_attempt: PRIMARY (tenant_id, attempt_id)
>   payment_attempt: tenant_id (tenant_id, rental_id)
> [처음] 첫 20건: 중앙값 27.7ms, p95 54.4ms
> [목록 인덱스를 더함] 첫 20건: 중앙값 2.5ms, p95 3.7ms
> [끝] 남은 인덱스
>   rental: ix_rental_list (tenant_id, station_id, ride_state, started_utc, rental_id)
>   rental: PRIMARY (tenant_id, rental_id)
>   rental: tenant_id (tenant_id, station_id)
>   payment_attempt: PRIMARY (tenant_id, attempt_id)
>   payment_attempt: tenant_id (tenant_id, rental_id)
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-index
> [처음] 표를 만들 때 생긴 인덱스
>   rental: rental_pkey (tenant_id, rental_id)
>   payment_attempt: payment_attempt_pkey (tenant_id, attempt_id)
> [처음] 첫 20건: 중앙값 141.0ms, p95 225.2ms
> [결제 인덱스를 더함] 첫 20건: 중앙값 11.1ms, p95 15.7ms
> [목록 인덱스를 더함] 첫 20건: 중앙값 1.7ms, p95 2.3ms
> [끝] 남은 인덱스
>   rental: ix_rental_list (tenant_id, station_id, ride_state, started_utc, rental_id)
>   rental: rental_pkey (tenant_id, rental_id)
>   payment_attempt: ix_attempt_rental (tenant_id, rental_id)
>   payment_attempt: payment_attempt_pkey (tenant_id, attempt_id)
> ```

### 뒤쪽 페이지는 건너뛴 줄까지 읽어요

![[jpa-33-5_건너뛴_줄도_모두_읽어요.svg]]

`offset 3000`은 "3,001번째 줄로 가라"는 뜻이 아니라 "3,000줄을 **세고 버려라**"는 뜻이에요. 몇 번째 줄이 어디 있는지는 인덱스에도 적혀 있지 않거든요. 이어 읽기는 찾을 **값**을 알고 있어서 바로 갈 수 있어요.

**정확히 말하면** PostgreSQL에서는 15.6ms와 1.7ms였어요. 이어 읽기는 "37쪽으로 바로 가기"를 할 수 없어요. 쪽 번호가 꼭 필요하고 앞쪽만 본다면 offset으로도 충분해요.

> [!quote]- 실행 기록 원본: 대여에서 읽은 줄과 시간
> ```text out=33-deep-plan
> [3,000건 건너뛰기: offset]
> -> Limit/Offset: 20/3000 row(s) (rows=20 loops=1)
> -> Index range scan on r1_0 using ix_rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-08 00:00:00') (reverse), with index condition: ((ride_state = 'CLOSED') and (station_id = 'S1') and (tenant_id = 'A') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00')) (rows=3020 loops=1)
> [3,000건 뒤부터: 마지막 줄의 시각과 번호로 이어 읽기]
> -> Limit: 20 row(s) (rows=20 loops=1)
> -> Index range scan on r1_0 using ix_rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-01 00:26:00') OR (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND started_utc = '2026-02-01 00:26:00' AND rental_id < 'R031027') (reverse), with index condition: ((ride_state = 'CLOSED') and (station_id = 'S1') and (tenant_id = 'A') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00') and ((started_utc < TIMESTAMP'2026-02-01 00:26:00') or ((started_utc = TIMESTAMP'2026-02-01 00:26:00') and (rental_id < 'R031027')))) (rows=20 loops=1)
> ```
>
> **시간 (중앙값 ms | p95 ms)**
>
> ```text out=33-deep
> 첫 쪽 | 2.9 | 4.4
> 3,000건 뒤 offset | 10.8 | 18.0
> 3,000건 뒤 이어 읽기 | 1.6 | 2.4
> ```

### 통계는 DB에서 더해도 빨라지지 않을 때가 있었어요

![[jpa-33-6_시간은_비슷하고_메모리만_줄어요.svg]]

[[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32|32장]]의 두 통계를 10만 건에서 쟀어요. DB도 대여 7만 2천 줄을 읽고, 결제를 임시 표에 모으고, 대여소별 줄과 합계 줄을 위해 두 번 더해요. 더하는 일이 앱에서 DB로 옮겨 간 것이지, 사라진 것이 아니에요. 그래도 DB에서 합치는 쪽을 골랐어요. 요청 하나가 객체를 100MB 넘게 만들고 버리는 화면은 **여러 명이 함께 열 때** 앱의 메모리를 크게 흔들어요. 동시에 부르는 시험은 하지 않았어요.

| 중앙값 | 1일 | 7일 | 100일 |
|---|---|---|---|
| MySQL, 자바에서 합치기 | 64.5ms | 98.7ms | 622.5ms |
| MySQL, DB에서 합치기 | 87.1ms | 138.3ms | 1,007.4ms |
| PostgreSQL, 자바에서 합치기 | 22.0ms | 56.2ms | 623.6ms |
| PostgreSQL, DB에서 합치기 | 13.7ms | 50.5ms | 661.7ms |

**정확히 말하면** "DB에서 더하면 빠르다"도 "자바가 빠르다"도 이 표만으로는 말할 수 없어요. DB와 기간에 따라 뒤집혔고, 네트워크가 있으면 13만 줄을 옮기는 쪽이 더 불리해져요.

> [!quote]- 실행 기록 원본: 기간별 받은 줄, 시간, 메모리
> **MySQL 8.4**
>
> ```text out=33-stats
> 기간 | 방법 | 받은 줄 | 중앙값 ms | 할당 KB
> 1일 | DTO 조합 | 1,362 | 64.5 | 1,192
> 1일 | SQL 집계 | 3 | 87.1 | 38
> 7일 | DTO 조합 | 9,522 | 98.7 | 7,685
> 7일 | SQL 집계 | 3 | 138.3 | 38
> 100일 | DTO 조합 | 136,002 | 622.5 | 107,754
> 100일 | SQL 집계 | 3 | 1007.4 | 38
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-stats
> 기간 | 방법 | 받은 줄 | 중앙값 ms | 할당 KB
> 1일 | DTO 조합 | 1,362 | 22.0 | 775
> 1일 | SQL 집계 | 3 | 13.7 | 15
> 7일 | DTO 조합 | 9,522 | 56.2 | 4,977
> 7일 | SQL 집계 | 3 | 50.5 | 15
> 100일 | DTO 조합 | 136,002 | 623.6 | 69,531
> 100일 | SQL 집계 | 3 | 661.7 | 15
> ```

### 저장도 하나씩 바꿔야 무엇이 효과였는지 보여요

![[jpa-33-7_하나씩_바꿔_본_저장.svg]]

네 숫자는 하는 일이 달라요. 묶기는 **DB와 오가는 횟수**, 커밋 간격은 **디스크에 확정하는 횟수**, 비우기 간격은 **메모리**를 줄여요. 그래서 비우기를 바꿔도 시간은 거의 그대로였어요. 효과가 없었던 것이 아니라 다른 것을 지켜 주는 거예요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|메모리는 28장에서 쟀어요]]).

`IDENTITY`가 느린 것은 번호를 DB가 정하기 때문이에요. Hibernate가 저장할 때마다 번호를 받아 와야 해서 묶어 보내지 못해요.

**정확히 말하면** 드라이버가 여러 줄을 한 문장으로 합치는 옵션을 켜고 쟀어요(MySQL은 `rewriteBatchedStatements`, PostgreSQL은 `reWriteBatchedInserts`). PostgreSQL에서도 순서는 비슷했어요. 묶지 않음 2,167ms, `IDENTITY` 2,218ms, 기준 258ms예요. 중간에 실패한 묶음이 어디까지 되돌아가고 어디서 다시 시작하는지, `saveAll` 한 번이 SQL 몇 번인지는 28장에서 실행했어요.

> [!quote]- 실행 기록 원본: 2만 건 저장의 여덟 가지 설정
> **MySQL 8.4**
>
> ```text out=33-insert
> 바꾼 것 | 중앙값 ms (3회)
> 기준 | 430
> 배치 1 (묶지 않음) | 3,749
> 배치 1,000 | 270
> 비우기 100마다 | 421
> 비우지 않음 | 451
> 커밋 100건마다 | 732
> 커밋 1,000건마다 | 441
> ID를 IDENTITY로 | 4,428
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-insert
> 바꾼 것 | 중앙값 ms (3회)
> 기준 | 258
> 배치 1 (묶지 않음) | 2,167
> 배치 1,000 | 129
> 비우기 100마다 | 193
> 비우지 않음 | 225
> 커밋 100건마다 | 373
> 커밋 1,000건마다 | 218
> ID를 IDENTITY로 | 2,218
> ```

### 숫자에는 잰 방법을 함께 적어요

"9ms 걸려요"만 적으면 다음 사람이 다시 확인할 수 없어요. 이번에 잰 것을 이렇게 적었어요.

| 잰 것 | 도구 | 단위 | 결과 (500건, MySQL) | 여기까지만 말할 수 있어요 |
|---|---|---|---|---|
| SQL 횟수 | 실습의 JDBC 관측기 | 번 | 지연 로딩 502, 전용 DTO 1 | 묶음 저장의 네트워크 왕복 수와는 달라요 |
| 받은 줄 | 같은 관측기 | 줄 | 지연 로딩 1,056, 전용 DTO 500 | DB가 안에서 읽은 줄은 아니에요 |
| 만든 엔티티 | Hibernate `Statistics` | 개 | 지연 로딩 1,056, 전용 DTO 0 | DTO는 세지 않아요 |
| DB가 읽은 줄 | `explain analyze` | 줄 | 앞의 인덱스 표 | 데이터가 바뀌면 계획도 바뀔 수 있어요 |
| 시간 | `System.nanoTime` | ms | 지연 로딩 189.3, 전용 DTO 8.9 | 요청 하나씩, 같은 컴퓨터에서 쟀어요 |
| 할당한 메모리 | `ThreadMXBean` | KB | 지연 로딩 7,411, 전용 DTO 1,055 | 만들고 버린 양이에요. 동시에 붙잡은 양이 아니에요 |

| 환경 | 값 |
|---|---|
| 데이터 | 대여 100,000건, 결제 시도 100,000건. 난수 없이 만들었어요 |
| 인덱스 | 조회 방법을 비교할 때는 두 DB 모두 목록용과 결제 찾기용이 있어요 |
| 컴퓨터 | CPU 4개, 자바 힙 최대 1,024MB, DB는 같은 컴퓨터의 컨테이너 |
| DB 캐시 | 두 DB 모두 기본값 128MB. 준비 실행으로 데워진 상태예요 |
| 부하 | 커넥션 풀 4개, 동시에 부르는 요청은 1개 |
| 횟수 | 20건은 준비 200번 뒤 300번, 500건은 준비 20번 뒤 60번 |

**재지 않은 것도 적어요.** 여러 사람이 동시에 부를 때, 커넥션을 붙잡은 시간, 자바가 메모리를 치우는 시간(GC), 네트워크를 건너는 경우, 차가운 캐시는 재지 않았어요. 이 숫자로 "초당 몇 명을 버틴다"고 말할 수 없어요.

> [!quote]- 실행 기록 원본: 측정한 환경
> ```text out=33-env
> 컴퓨터: CPU 4개, JVM 힙 최대 1,024MB, Java 21.0.13.1
> DB: MySQL 8.4.13, 같은 컴퓨터의 컨테이너
> DB의 데이터 캐시: 128MB (innodb_buffer_pool_size)
> 커넥션 풀 4개, 동시에 부르는 요청 1개
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-env
> 컴퓨터: CPU 4개, JVM 힙 최대 1,024MB, Java 21.0.13.1
> DB: PostgreSQL 17.12, 같은 컴퓨터의 컨테이너
> DB의 데이터 캐시: 128MB (shared_buffers)
> 커넥션 풀 4개, 동시에 부르는 요청 1개
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 인덱스와 `join fetch`를 함께 배포해요 | 무엇이 효과였는지 모르고, 하나만 되돌릴 수도 없어요 | 하나를 고정하고 하나만 바꿔서 재요 |
| SQL 로그를 켠 채 시간을 재요 | 로그를 쓰는 시간까지 재요. SQL이 많은 방법이 더 손해예요 | SQL을 셀 때와 시간을 잴 때를 나눠요 |
| 첫 실행 한 번으로 비교해요 | 자바의 컴파일과 DB의 캐시가 준비되기 전이에요 | 준비 실행을 버리고 번갈아 여러 번 재요 |
| 첫 쪽만 비교하고 같다고 해요 | 빠지는 줄은 쪽의 경계에서 생겨요 | 끝까지 넘겨 정답과 견줘요 |
| 결제가 성공한 것만 `join fetch`해요 | 일부만 든 컬렉션이 전체처럼 보여요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]]) | 합계만 필요하면 DTO로 물어요 |

### 더 나은 선택

돌멩이 서비스의 목록 화면은 **목록용 인덱스 + 전용 DTO + 이어 읽기**로 정했어요.

| 화면이 필요한 것 | 먼저 써 볼 방법 | 이럴 때 바꿔요 |
|---|---|---|
| 목록의 몇 가지 값 | 전용 DTO | 조건이 자주 바뀌면 동적 조회와 함께 ([[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]]) |
| 엔티티와 그 자식 전체 | 배치 로딩 | 쪽이 크고 자식이 많으면 번호 먼저 |
| 한 건의 상세 | `join fetch` | 컬렉션이 둘 이상이면 나눠 읽기 |
| 여러 줄의 합 | DB에서 더하기 | 계산이 복잡하고 건수가 적으면 자바에서 |

아직 미뤄도 되는 것은 캐시, 읽기 전용 DB, 집계 표예요. 셋 다 "방금 바꾼 것이 안 보인다"는 새 문제를 데려와요. 읽는 줄과 SQL의 횟수를 줄여도 부족할 때 시작해요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 목록용 인덱스를 `(tenant_id, started_utc, rental_id)`로 바꾸면 첫 20건을 위해 대여를 몇 줄 읽을까요? 대여가 하나도 없는 대여소 `S9`를 조회하면 몇 줄일까요? [[JPA_연습문제#^ex-33|연습문제 33]] · [[JPA_연습문제_해설#^sol-33|해설 33]]

**면접 질문**: "조회 API를 개선했다고 했는데, 무엇을 어떻게 재고 어떻게 믿었나요?"
- 꼬리 질문: 인덱스와 조회 방법 가운데 무엇이 효과였는지 어떻게 나눴나요?
- 꼬리 질문: 뒤쪽 페이지에서 offset이 느린 이유와 이어 읽기의 단점은 무엇인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-33|면접 질문 33]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 성능을 비교하기 전에 키, 순서, 값, 빈 결과, 페이지 경계의 완전성을 독립적으로 구한 정답과 비교해요.
2. ORM의 조회 전략과 DB 인덱스는 따로 실험하고, SQL 추적과 시간 측정도 분리해요.
3. 등치 조건, 범위와 정렬, 동률을 가르는 키의 순서로 인덱스를 맞추고 키셋 방식으로 읽으면 필요한 줄만 읽어요.

**다음 장으로 넘어갈 기준**: 내가 아는 느린 화면 하나를 골라, 무엇을 고정하고 무엇을 바꿔 잴지와 정답을 무엇으로 정할지 적었으면 돼요.

### 출처

- 배치 로딩: [Hibernate 7.4 사용자 안내서 Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch), 셀 수 있는 것: [Hibernate `Statistics`](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html)
- 외래 키와 인덱스: [MySQL 8.4 FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html), [PostgreSQL 17 Foreign Keys](https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK)
- 건너뛰기: [PostgreSQL 17 LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html)
- 실행 계획 읽기: [PostgreSQL 17 Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html), [MySQL 8.4 EXPLAIN](https://dev.mysql.com/doc/refman/8.4/en/explain.html)
- 직접 실행: `Ch33ListTest` 4개, `Ch33IndexTest` 3개, `Ch33SpeedTest` 4개, `Ch33InsertTest` 1개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요. 답과 SQL 횟수는 두 DB가 같았고, 시간은 DB를 하나씩 따로 실행해 쟀어요

---

## 34장. 응답을 못 받아 다시 누른 대여 버튼은 안전할까? ^jpa-34

### 먼저 답부터

**요청마다 붙인 키와 유일 제약이 있으면 안전해요. 마지막 자전거는 조건을 단 UPDATE가 지켜요.**

![[jpa-34-1_경쟁과_재전송.svg]]

- **경쟁**은 다른 사람이 같은 것을 원한 거예요. 한 명만 되고 나머지는 거절해요.
- **재전송**은 같은 사람이 같은 일을 다시 보낸 거예요. 처음의 답을 그대로 돌려줘요.
- 자전거 확보와 승인 기록을 **한 트랜잭션**에 넣어야 둘 중 하나만 남는 일이 없어요.

### 어떤 일이 있었나요

> 출근길에 한 사람이 "빌리기"를 눌렀는데 화면이 멈췄어요. 다시 눌렀더니 "다른 사람이 이미 빌렸어요"가 나왔어요. 확인해 보니 그 다른 사람은 **조금 전의 자기 자신**이었어요. 서버는 첫 요청을 성공시켰고, 응답만 지하철에서 사라졌던 거예요.

이 장을 마치면 두 요청의 순서를 정해 부딪혀 보고, 누가 다시 보냈는지에 따라 다른 답을 돌려주는 승인 API를 만들 수 있어요.

먼저 알면 좋은 것: [[JPA-7부_쓰기_경계와_동시성#^jpa-26|26장]]의 버전과 잠금, [[JPA-7부_쓰기_경계와_동시성#^jpa-24|24장]]의 커밋과 롤백

여기서 **승인**은 자전거를 확보했다는 뜻이에요. 잠금장치가 열렸거나 요금이 결제됐다는 뜻은 아니에요. 그 둘은 우리 DB 밖의 일이라 같은 트랜잭션에 넣을 수 없어요.

### 눈으로 따라가기: 승인 하나가 네 가지 SQL을 함께 커밋해요

![[jpa-34-2_승인_하나가_보내는_SQL.svg]]

**멱등 키**(Idempotency-Key)는 화면이 버튼 한 번에 하나씩 만들어 붙이는 이름표예요. 다시 보낼 때는 같은 이름표를 써요. 그래야 서버가 "아까 그 요청"임을 알아요.

**코드: 트랜잭션 한 번에 하는 일**

```java src=ApprovalWork#attempt
@Transactional
public Approved attempt(ApproveCommand c, BikeHolder holder) {
    Optional<Approved> before = replay(c);        // 이미 성공한 요청인가?
    if (before.isPresent()) return before.get();
    probe.reached(ApprovalProbe.Step.KEY_CHECKED);

    int heldVersion = holder.hold(                // 자전거를 확보해요
            new BikeId(c.tenantId(), c.bikeId()));
    probe.reached(ApprovalProbe.Step.BIKE_HELD);

    Approval approval = new Approval(
            new ApprovalId(c.tenantId(), numbers.next()),
            c.rider().riderId(), c.key(), c.bikeId(), heldVersion);
    approvals.add(approval);                      // 승인을 기록해요
    probe.reached(ApprovalProbe.Step.APPROVAL_SAVED);
    return Approved.of(approval);
}
```

`probe`는 시험에서 두 요청의 순서를 맞추는 자리예요. 운영에서는 아무 일도 하지 않아요.

#### 실행 직전: 버전은 언제 8이 될까요?

`bike.hold()`는 상태만 `HELD`로 바꿔요. 승인 기록에는 올라간 버전을 적어야 해요. `getVersionNo()`를 어디에서 불러야 8이 나올까요?

#### 실행 직후: UPDATE를 보낸 다음에야 8이 보여요

**코드: 바꾸고, 보내고, 그다음에 버전을 읽어요**

```java src=VersionBikeHolder#version
@Override
public int hold(BikeId id) {
    Bike bike = bikes.findById(id).orElseThrow(BikeNotFoundException::new);
    probe.reached(ApprovalProbe.Step.BIKE_READ);
    bike.hold();                       // 이미 확보됐으면 여기서 거절해요
    bikes.flush();   // UPDATE … where version_no = 읽은 버전. 0행이면 예외예요
    return bike.getVersionNo();        // flush한 뒤에야 올라간 버전이 보여요
}
```

**정확히 말하면** `@Version` 값은 Hibernate가 UPDATE를 만들면서 올려요. `flush()` 앞에서 읽으면 아직 7이라 승인 기록에 틀린 버전이 남아요. 버전 필드를 우리가 직접 올리지도 않아요.

> [!note]- 더 깊이: 키의 유일 제약과, 승인 표를 만드는 이관 파일
> "같은 요청"은 **지역, 사람, 작업의 종류, 키**가 모두 같을 때예요. 키만 비교하면 다른 사람이 우연히 같은 키를 썼을 때 남의 승인을 보여 줘요. `(tenant_id, bike_id, held_version)`도 유일해서, 자전거가 같은 버전으로 두 번 승인되는 일을 한 번 더 막아요.
>
> ```java src=ApprovalStore#find-by-key
> /** 같은 요청이 이미 성공했는지 찾아요. 네 값이 모두 같아야 같은 요청이에요. */
> Optional<Approval> findByKey(String tenantId, String riderId, String idemKey) {
>     return Optional.ofNullable(em.createQuery("""
>             select a from Approval a
>             where a.id.tenantId = :tenantId and a.riderId = :riderId
>               and a.operationName = :operation and a.idemKey = :idemKey""",
>                       Approval.class)
>             .setParameter("tenantId", tenantId).setParameter("riderId", riderId)
>             .setParameter("operation", Approval.APPROVE)
>             .setParameter("idemKey", idemKey)
>             .getSingleResultOrNull());
> }
> ```
>
> **V2__bike_approval.sql**
>
> ```sql src=V2__bike_approval.sql
> -- 실습 D의 표: 자전거, 승인 (집필 지시서 7.1절 원문)
> CREATE TABLE bike (
>     tenant_id VARCHAR(8) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     bike_state VARCHAR(12) NOT NULL,
>     version_no INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, bike_id),
>     CHECK (bike_state IN ('AVAILABLE', 'HELD')),
>     CHECK (version_no >= 0)
> );
> 
> CREATE TABLE approval (
>     tenant_id VARCHAR(8) NOT NULL,
>     approval_id VARCHAR(24) NOT NULL,
>     rider_id VARCHAR(24) NOT NULL,
>     operation_name VARCHAR(16) NOT NULL,
>     idem_key VARCHAR(64) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     held_version INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, approval_id),
>     UNIQUE (tenant_id, rider_id, operation_name, idem_key),
>     UNIQUE (tenant_id, bike_id, held_version),
>     FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
> );
> ```

> [!quote]- 실행 기록 원본: 첫 승인이 보낸 SQL
> ```text out=34-version-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```

### 같은 버전을 읽은 두 사람 가운데 한 명만 바꿔요

![[jpa-34-3_같은_버전을_읽은_두_사람.svg]]

"빌릴 수 있나?"를 읽는 것만으로는 막을 수 없어요. 두 사람 모두 `AVAILABLE`을 봤으니까요. 막는 것은 **바꾸는 순간의 조건**이에요. DB는 한 줄을 동시에 둘이 바꾸지 못하게 세워 두고, 먼저 온 쪽이 커밋하면 다음 쪽의 조건을 다시 봐요.

누가 이기는지는 정해져 있지 않아요. 시험도 "U1이 이긴다"가 아니라 "한 명은 201, 다른 한 명은 409, 승인은 한 건"을 확인해요.

**코드: 지면 새 트랜잭션으로 처음부터 다시 확인해요**

```java src=ApprovalService#approve
public Approved approve(ApproveCommand c) {
    c.rider().requireTenant(c.tenantId());        // 재전송이어도 권한부터 확인해요
    for (int attempt = 1; ; attempt++) {
        try {
            return work.attempt(c, holder);       // 부를 때마다 새 트랜잭션이에요
        } catch (ConcurrencyFailureException
                 | DataIntegrityViolationException e) {
            if (attempt == MAX_ATTEMPTS) throw e; // 졌어요. 처음부터 다시 확인해요
        } catch (BikeUnavailableException e) {
            // 먼저 확보한 사람이 바로 나였을 수도 있어요
            return work.replay(c).orElseThrow(() -> e);
        }
    }
}
```

**정확히 말하면** 진 쪽의 트랜잭션은 되돌린 다음 **버려요.** 예외가 난 영속성 컨텍스트에는 이미 `HELD`로 바꾼 자전거가 남아 있고, PostgreSQL은 오류가 난 트랜잭션에서 다음 SQL도 받지 않아요. 그래서 재시도하는 코드가 `@Transactional` **바깥**에 있어요.

> [!quote]- 실행 기록 원본: 서로 다른 두 사람의 경쟁(T3)
> `요청1`은 U1과 키 k1, `요청2`는 U2와 키 k2예요. 이긴 쪽은 실행할 때마다 달라질 수 있어요.
>
> ```text out=34-version-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, rollback
>   트랜잭션 3: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```

### 바꾼 줄이 0행이면 이유부터 다시 물어봐요

![[jpa-34-4_0행의_네_가지_이유.svg]]

0행은 "조건에 맞는 줄이 없었다"까지만 알려 줘요. 이야기 속의 사람이 "다른 사람이 이미 빌렸어요"를 본 것은, 서버가 0행을 모두 같은 이유로 답했기 때문이에요.

그래서 진 쪽은 새 트랜잭션에서 **내 승인 기록부터** 찾아요. 이미 확보된 자전거를 봤을 때도 거절하기 전에 한 번 더 찾아요. 키를 확인한 바로 뒤에 내 첫 요청이 커밋했을 수 있으니까요.

**정확히 말하면** 우리 구현에서 없는 자전거는 UPDATE까지 가지 않고, 읽을 때 이미 0행이라 404가 돼요. 읽기 없이 UPDATE만 보내는 구현이라면 이 경우도 똑같은 "0행"으로 보여요.

> [!quote]- 실행 기록 원본: 0행 뒤에 갈라진 네 가지 답
> **내 첫 요청이 먼저 커밋한 경우**
>
> ```text out=34-version-T7b
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **누가 빌렸다가 돌려준 경우** (버전만 9로 올랐어요)
>
> ```text out=34-version-stale
> 요청1     201 R1 버전 10
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·10 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v10]
> ```
>
> **없는 자전거**
>
> ```text out=34-version-missing
> 요청1     404 BIKE_NOT_FOUND
>   트랜잭션 1: 키 조회 0행, 자전거 조회 0행, rollback
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> ```
>
> 다른 사람이 가져간 경우는 앞의 경쟁 기록에 있어요.

### 커밋 앞의 실패는 사라지고, 커밋 뒤의 실패는 남아요

![[jpa-34-5_커밋_앞의_실패와_뒤의_실패.svg]]

사용자의 화면에는 둘 다 "실패했어요"예요. 서버도 응답이 도착했는지 알 수 없어요. 키가 있으면 구분할 필요가 없어요. **같은 키로 다시 보내면** 두 경우 모두 승인 한 건으로 끝나요.

**정확히 말하면** 두 실패는 시험도 따로 만들어야 해요. 커밋 전의 실패는 SQL을 보낸 다음 예외를 던져서, 커밋 뒤의 실패는 **커밋이 끝난 응답을 버려서** 만들어요. 같은 자리에서 예외를 던져 놓고 둘 다 시험했다고 하면 하나는 확인하지 않은 거예요.

> [!quote]- 실행 기록 원본: 커밋 전의 장애(T6)와 응답 유실(T2)
> **자전거를 바꾼 다음 실패**
>
> ```text out=34-version-T6a
> 요청1     처리하지 못한 예외(서버라면 500)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, rollback
> 실패 직후   A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> 재시도     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **승인까지 기록한 다음 실패**. 번호 R1은 버려졌고 재시도는 R2를 받았어요. 번호는 되돌리지 않아요.
>
> ```text out=34-version-T6b
> 요청1     처리하지 못한 예외(서버라면 500)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, rollback
> 실패 직후   A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> 재시도     201 R2 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R2 U1 k1 B17 v8]
> ```
>
> **커밋한 다음 응답만 잃음**
>
> ```text out=34-version-T2
> 요청1     응답 유실(커밋은 끝났어요)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 재전송     201 R1 버전 8
>   트랜잭션 1: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```

### 같은 키가 겹쳐 오면 유일 제약이 마지막 문이에요

![[jpa-34-6_같은_키가_다시_왔을_때.svg]]

같은 키를 다른 자전거에 쓰는 것은 화면의 버그일 가능성이 커요. 처음 승인을 돌려주면 B18을 눌렀는데 B17이 나오고, 새로 승인하면 한 번 누른 것으로 두 대를 빌려요. 그래서 거절해요.

두 요청이 **겹치면** 둘 다 키 조회에서 0행을 봐요. 자전거가 서로 달라서 자전거 UPDATE도 둘 다 성공해요. 유일 제약이 없다면 여기서 두 대가 나가요.

**코드: 겹친 키를 바로 알아내려고 INSERT를 곧바로 보내요**

```java src=ApprovalStore#add
/** 바로 INSERT를 보내요. 키가 겹치면 커밋할 때가 아니라 여기서 알 수 있어요. */
void add(Approval approval) {
    em.persist(approval);
    em.flush();
}
```

**정확히 말하면** 유일 제약은 **둘째 기록을 막을 뿐, 답을 정해 주지는 않아요.** 이 DB 오류를 그대로 돌려주면 이미 성공한 사람이 500을 받아요. 되돌리고, 새 트랜잭션에서 첫 기록을 찾고, 자전거가 같은지 비교해야 약속한 답이 돼요.

> [!quote]- 실행 기록 원본: 같은 키의 다른 자전거(T4)와 겹친 재전송(T7)
> **나중에 다른 자전거로**
>
> ```text out=34-version-T4
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     409 KEY_REUSED
>   트랜잭션 1: 키 조회 1행, rollback
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **동시에 다른 자전거로**. 진 쪽의 B18은 바꿨다가 되돌아왔어요.
>
> ```text out=34-version-T4b
> 요청1     409 KEY_REUSED
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 실패(SQLIntegrityConstraintViolationException), rollback
>   트랜잭션 2: 키 조회 1행, rollback
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=HELD·8 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B18 v8]
> ```
>
> **동시에 같은 자전거로**
>
> ```text out=34-version-T7
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```

### 권한은 처음 승인을 돌려주기 전에도 확인해요

U1은 A 지역만 쓸 수 있어요. B 지역의 자전거를 요청하면 **SQL을 하나도 보내지 않고** 403이에요. 있는 자전거든 없는 자전거든 응답이 똑같아서, 다른 지역에 무엇이 있는지 알아낼 수 없어요.

재전송이라고 건너뛰지 않아요. 처음 승인한 뒤에 권한을 잃은 사람이 같은 키로 옛 결과를 꺼내 볼 수 있으니까요.

> [!quote]- 실행 기록 원본: 다른 지역의 자전거(T5)
> `요청1`은 B 지역에 있는 B17, `요청2`는 없는 자전거예요.
>
> ```text out=34-version-T5
> 요청1     403 TENANT_FORBIDDEN
>   (SQL 없음)
> 요청2     403 TENANT_FORBIDDEN
>   (SQL 없음)
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> ```

### 처리가 길면 "처리 중"을 먼저 남겨야 해요

![[jpa-34-7_처리_중인_키를_예약하는_표.svg]]

지금의 승인은 DB 안에서 금방 끝나요. 그래서 겹친 요청은 **DB의 잠금을 기다렸다가** 첫 결과를 받아요. 실습은 10초를 넘으면 포기하게 했어요.

잠금장치를 열거나 카드사를 부르는 일은 달라요. 몇 초씩 걸리는 동안 커넥션과 잠금을 붙잡을 수 없어요. 이때는 성공 기록과 별도로 **처리 중**이라는 줄을 먼저 커밋해요.

| 정해야 하는 것 | 이렇게 정해요 | 빼먹으면 |
|---|---|---|
| 처리 중에 또 온 요청 | 기다려 달라는 409와 다시 물어볼 시각 | 같은 일을 두 번 시작해요 |
| 기한 | 가장 오래 걸리는 일보다 길게 | 아직 하는 중인데 다른 서버가 이어받아요 |
| 기한이 지난 줄 | 외부에 결과를 물어보고 완료하거나 이어받기 | 서버가 죽은 뒤로 그 키는 영원히 처리 중이에요 |
| 외부 호출의 키 | 같은 멱등 키를 그대로 넘기기 | 이어받을 때 두 번 결제돼요 |

**이 표는 설계만 했고 실행하지 않았어요.** 실습의 승인 표에는 성공한 것만 있어요.

**정확히 말하면** 같은 키를 다른 내용으로 다시 쓴 요청에 어떤 상태 코드를 줄지는 약속하기 나름이에요. 이 교재의 API는 409로 정했어요. 표준을 만들고 있는 IETF 초안은 422를, 아직 처리 중일 때는 409를 권해요. 2026년 12월 기준으로 아직 초안이에요.

### 세 방법은 기다리는 자리가 달라요

![[jpa-34-8_진_사람이_알게_되는_때.svg]]

세 방법 모두 같은 시험을 통과했어요. 승인하는 코드는 그대로 두고 `BikeHolder`만 갈아 끼웠어요.

| | 버전 검사 | 조건부 변경 | 먼저 잠그기 |
|---|---|---|---|
| 읽는 것 | 엔티티 | 상태와 버전, 값 두 개 | 엔티티, `for update`로 |
| 버전을 올리는 쪽 | Hibernate | 우리가 쓴 `versionNo + 1` | Hibernate |
| 0행을 알리는 방법 | 예외가 나요 | 숫자 0. **우리가 확인해야 해요** | 정상 흐름에서는 0행이 없어요 |
| `@PreUpdate` 같은 콜백 | 불려요 | 안 불려요 | 불려요 |
| 이미 읽어 둔 엔티티 | 값이 맞아요 | 옛 값이 남아요 | 값이 맞아요 |
| 졌을 때 | 되돌리고 다시 | 되돌리고 다시 | 기다렸다가 바로 거절 |

돌멩이 서비스는 **버전 검사**를 골랐어요. 한 자전거에 두 사람이 몰리는 일이 드물고, 규칙이 `Bike.hold()` 한 곳에 있으며, 확인을 빼먹어도 예외가 나기 때문이에요. 같은 줄에 요청이 계속 몰리면 재시도가 쌓이니 먼저 잠그기가 나아요. 어느 쪽이 빠른지는 재지 않았어요.

> [!note]- 더 깊이: 나머지 두 방법의 코드
> **조건부 변경**. 바뀐 줄 수를 확인하고, 0행의 이유는 단정하지 않아요.
>
> ```java src=ConditionalBikeHolder#conditional
> @Override
> public int hold(BikeId id) {
>     Snapshot seen = bikes.look(id).orElseThrow(BikeNotFoundException::new);
>     probe.reached(ApprovalProbe.Step.BIKE_READ);
>     if (seen.state() != BikeState.AVAILABLE) throw new BikeUnavailableException(id);
>     int changed = bikes.holdIf(id, seen.versionNo());
>     if (changed == 1) return seen.versionNo() + 1;
>     // 0행의 이유는 여기서 단정하지 않아요. 새 트랜잭션에서 처음부터 다시 확인하게 해요
>     throw new OptimisticLockingFailureException("읽은 뒤에 자전거가 바뀌었어요");
> }
> ```
>
> ```java src=BikeRepository#hold-if
> @Modifying
> @Query("""
>         update Bike b
>         set b.bikeState = HELD, b.versionNo = b.versionNo + 1
>         where b.id = :id and b.bikeState = AVAILABLE
>           and b.versionNo = :expectedVersion""")
> int holdIf(@Param("id") BikeId id,
>            @Param("expectedVersion") int expectedVersion);
> ```
>
> **먼저 잠그기**. 3초까지만 기다려요.
>
> ```java src=LockingBikeHolder#locking
> @Override
> public int hold(BikeId id) {
>     // 다른 사람이 잠갔으면 여기서 기다려요
>     Bike bike = bikes.findLocked(id).orElseThrow(BikeNotFoundException::new);
>     probe.reached(ApprovalProbe.Step.BIKE_READ);
>     bike.hold();
>     bikes.flush();
>     return bike.getVersionNo();
> }
> ```
>
> ```java src=BikeRepository#lock
> @Lock(LockModeType.PESSIMISTIC_WRITE)           // 읽으면서 행을 잠가요
> @QueryHints(@QueryHint(                         // 3초까지만 기다려요
>         name = "jakarta.persistence.lock.timeout", value = "3000"))
> @Query("select b from Bike b where b.id = :id")
> Optional<Bike> findLocked(@Param("id") BikeId id);
> ```

> [!quote]- 실행 기록 원본: 두 방법의 SQL과 경쟁 결과
> **조건부 변경의 SQL**
>
> ```text out=34-conditional-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?)
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```
>
> **조건부 변경의 경쟁**
>
> ```text out=34-conditional-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, rollback
>   트랜잭션 3: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```
>
> **먼저 잠그기의 SQL**
>
> ```text out=34-locking-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?)
>      
>       for update of b1_0
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```
>
> **먼저 잠그기의 경쟁**
>
> ```text out=34-locking-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 잠금 조회 1행, rollback
>   트랜잭션 2: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 잠금 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```

### 겹치는 순간은 기다리지 말고 만들어요

두 스레드를 동시에 출발시키기만 하면 대부분 한쪽이 먼저 끝나요. 시험은 초록인데 경쟁은 일어나지 않은 거예요. 그래서 **둘 다 읽은 자리에서 만나게** 했어요.

**코드: 두 요청이 모두 읽은 다음에 출발해요**

```java src=ApprovalScenarios#meet
/** 두 요청이 모두 "아직 아무도 안 가져갔다"를 본 뒤에 출발하게 해요. 다시 시도할 때는 기다리지 않아요. */
void meetOnce() {
    // 먼저 잠그는 방식은 둘째 요청이 자전거를 읽지 못하고 기다려요.
    // 그래서 키를 확인한 자리에서 만나요
    Step where = holdBy.equals("locking") ? Step.KEY_CHECKED : Step.BIKE_READ;
    CyclicBarrier both = new CyclicBarrier(2);
    Set<String> met = ConcurrentHashMap.newKeySet();
    Script.scene = (worker, step) -> {
        if (step == where && met.add(worker))
            both.await(5, TimeUnit.SECONDS);  // 상대가 안 오면 5초 뒤에 실패해요
    };
}
```

| 시험의 규칙 | 어기면 |
|---|---|
| 시험 메서드에 `@Transactional`을 붙이지 않아요 | 준비한 자전거가 커밋되지 않아 다른 연결에 안 보여요 |
| 요청마다 스레드, 트랜잭션, `EntityManager`가 따로예요 | `EntityManager`는 여러 스레드가 함께 쓰면 안 돼요 |
| 기다리는 곳마다 제한 시간이 있어요 | 상대가 안 오면 시험이 영원히 멈춰요 |
| 커넥션 풀이 동시에 도는 요청보다 커요 | 풀에서 기다리는 것을 잠금으로 착각해요 |
| 끝난 뒤 새 연결에서 JDBC로 확인해요 | 메모리의 객체만 보고 커밋됐다고 믿어요 |

> [!note]- 더 깊이: 요청마다 스레드를 나누고, 커밋된 것을 읽는 코드
> ```java src=ApprovalScenarios#workers
> /** 요청마다 스레드 하나예요. EntityManager도 엔티티도 나누지 않고, 결과 값만 돌려줘요. */
> private static final class Worker {
>     private final Thread thread;
>     private volatile Reply reply;
>     private volatile Throwable failure;
> 
>     Worker(String name, Callable<Reply> work) {
>         thread = Thread.ofPlatform().name(name).start(() -> {
>             try { reply = work.call(); } catch (Throwable e) { failure = e; }
>         });
>     }
> 
>     Reply join() {
>         try { thread.join(Duration.ofSeconds(20)); }
>         catch (InterruptedException e) { throw new IllegalStateException(e); }
>         if (thread.isAlive()) {
>             thread.interrupt();
>             throw new IllegalStateException("20초 안에 끝나지 않았어요");
>         }
>         if (failure != null) throw new IllegalStateException(failure);
>         return reply;
>     }
> }
> ```
>
> ```java src=ApprovalScenarios#committed
> /** 모든 요청이 끝난 뒤 새 연결에서 JDBC로 읽어요. 영속성 컨텍스트를 거치지 않아요. */
> String committed() {
>     return SqlTrace.verify(() -> tx.execute(status -> {
>         List<String> bikes = jdbc.queryForList("""
>                 select concat(tenant_id, '/', bike_id, '=', bike_state, '·', version_no)
>                 from bike order by tenant_id, bike_id""", String.class);
>         List<String> approvals = jdbc.queryForList("""
>                 select concat(approval_id, ' ', rider_id, ' ', idem_key, ' ',
>                               bike_id, ' v', held_version)
>                 from approval order by approval_id""", String.class);
>         return String.join(" ", bikes) + ", 승인 " + approvals;
>     }));
> }
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 버튼을 막아 두 번 못 누르게만 해요 | 앱과 통신망이 스스로 다시 보내기도 해요 | 화면이 키를 만들고 서버가 기억해요 |
| 다시 보낼 때마다 새 키를 만들어요 | 서버에는 전혀 다른 요청이에요 | 버튼 한 번에 키 하나, 재전송은 같은 키 |
| 키를 조회만 하고 유일 제약은 안 둬요 | 겹친 요청은 둘 다 "없음"을 봐요 | 제약을 두고, 위반하면 새 트랜잭션에서 찾아요 |
| 키를 먼저 따로 커밋해요 | 승인이 실패해도 키가 남아 다시 못 해요 | 승인과 같은 트랜잭션에 넣거나 처리 중을 관리해요 |
| `@Transactional` 메서드 안에서 예외를 잡고 다시 해요 | 이미 되돌리기로 정해진 트랜잭션이에요 | 재시도는 트랜잭션 바깥에서 해요 |

### 더 나은 선택

| 상황 | 먼저 써 볼 방법 | 비용 |
|---|---|---|
| 드물게 겹치고 금방 끝나는 일 | 버전 검사 + 성공 기록의 유일 제약 | 진 쪽이 처음부터 다시 해요 |
| 숫자 하나를 줄이는 일(재고) | 조건부 변경 | 콜백과 읽어 둔 엔티티를 따로 챙겨요 |
| 같은 줄에 계속 몰리는 일 | 먼저 잠그기 | 줄을 서는 동안 커넥션을 붙잡아요 |
| 외부를 부르는 일 | 처리 중 줄 + 외부에도 같은 키 | 기한과 복구를 직접 만들어야 해요 |

아직 미뤄도 되는 것은 별도의 분산 잠금이에요. 지켜야 할 줄이 DB 하나에 있으면 DB의 조건과 제약으로 충분해요. 키를 언제 지울지는 처음부터 정해요. 지운 뒤에 온 재전송은 새 요청이 되니, 다시 보낼 수 있는 기간보다 오래 남겨요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 승인 표에서 키의 유일 제약을 지우고, 같은 키로 B17과 B18을 동시에 요청하면 무엇이 커밋될까요? 다음에 같은 키로 다시 보내면 무슨 일이 생길까요? [[JPA_연습문제#^ex-34|연습문제 34]] · [[JPA_연습문제_해설#^sol-34|해설 34]]

**면접 질문**: "사용자가 결제 버튼을 두 번 눌렀어요. 한 번만 처리되게 하려면 어떻게 하나요?"
- 꼬리 질문: 유일 제약이 있는데도 왜 새 트랜잭션에서 다시 조회해야 하나요?
- 꼬리 질문: 커밋 전에 실패한 것과 커밋한 뒤 응답을 잃은 것을 어떻게 나눠 시험하나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-34|면접 질문 34]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 서로 다른 명령의 경쟁은 조건부 갱신의 영향 행 수로 승자를 정하고, 같은 명령의 재전송은 멱등 키로 찾아 최초 결과를 돌려줘요.
2. 상태 변경과 승인 기록을 한 트랜잭션에 넣고, 충돌이나 유일 제약 위반 뒤에는 롤백한 다음 새 트랜잭션에서 이유를 다시 조회해요.
3. 동시성 시험은 겹치는 순서를 직접 만들고, 요청마다 트랜잭션을 나누고, 끝난 뒤 새 연결로 커밋된 행을 확인해요.

**다음 장으로 넘어갈 기준**: 0행이 나온 네 가지 이유를 말하고, 각각 어떤 답을 돌려줄지 그림 없이 고를 수 있으면 돼요.

### 출처

- 버전 검사와 잠금: [Jakarta Persistence 3.2 명세 3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052), [Hibernate 7.4 사용자 안내서 Locking](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-optimistic)
- 기다린 UPDATE가 조건을 다시 보는 규칙: [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [MySQL 8.4 InnoDB Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html)
- 멱등 키 헤더: [IETF 초안 The Idempotency-Key HTTP Header Field](https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header) 09판(2026년 11월, 초안)의 2.4절과 2.7절
- 직접 실행: `Ch34VersionTest` 11개, `Ch34ConditionalTest` 10개, `Ch34LockingTest` 10개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요

---

## 35장. 이 기능에 JPA를 어디까지 적용할까? ^jpa-35

### 먼저 답부터

**규칙이 있는 한 건을 바꿀 때 쓰고, 보여 주기만 하거나 한꺼번에 많이 바꿀 때는 SQL에 가깝게 가요.**

![[jpa-35-1_다섯_가지_일과_도구.svg]]

- 도구는 서비스마다 하나가 아니라 **하는 일마다** 골라요.
- 섞어 쓰는 것은 흔해요. 대신 **넘어가는 자리**에서 지킬 것이 있어요.
- 무엇을 고르든 저장됐는지는 **커밋된 뒤의 표**가 말해 줘요.

### 어떤 일이 있었나요

> 월요일 아침에 신고 세 건이 함께 왔어요. "대여소 이름을 바꿨는데 그대로예요." "대여 목록이 너무 느려요." "한 번 눌렀는데 두 대가 빌려졌어요." 누군가 말했어요. "역시 JPA가 문제네요. 다 걷어 내죠."

이 장을 마치면 신고마다 볼 증거를 고르고, 기능마다 JPA를 쓸지 말지를 이유와 함께 정할 수 있어요.

먼저 알면 좋은 것: 앞의 모든 장이에요. 필요한 곳마다 어느 장인지 적어 뒀어요.

### 눈으로 따라가기: 신고 세 건은 서로 다른 문제였어요

![[jpa-35-2_신고_세_건의_증거.svg]]

셋 모두 JPA를 걷어 내도 그대로 남는 문제예요. JDBC로 바꿔도 트랜잭션을 잘못 묶으면 저장이 안 되고, 대여마다 결제를 물으면 느리고, 화면이 새 키를 만들면 두 대가 나가요.

#### 실행 직전: "이름이 그대로예요"의 원인은 하나일까요?

이름을 바꾸는 코드를 세 가지로 잘못 써 봤어요. 끝나고 읽은 이름은 셋 다 "가람역"이에요. 무엇을 보면 셋을 나눌 수 있을까요?

#### 실행 직후: 결과는 같아도 남긴 증거가 달라요

| 원인 | `UPDATE` | 끝 | 저장된 이름 |
|---|---|---|---|
| 트랜잭션 밖에서 바꿈 | **0번** | commit | 가람역 |
| 바꾼 뒤 예외가 남 | 1번 | **rollback** | 가람역 |
| 옛 화면이 다시 저장함 | **2번** | commit, commit | 가람역 |
| 제대로 저장함 | 1번 | commit | 중앙역 |

트랜잭션 밖에서 바꾼 경우의 commit은 읽기만 한 트랜잭션이 끝난 표시예요. **commit이 보인다고 내 변경이 저장된 것은 아니에요.**

**코드: 저장도 커밋도 됐는데 옛 이름이 되는 경우**

```java src=Ch35JudgeTest#stale-form
tx.executeWithoutResult(s -> em.find(Station.class, S1).rename("중앙역"));
// 아까 열어 둔 화면이 옛 이름을 통째로 보내요
tx.executeWithoutResult(s -> em.merge(new Station(S1, "가람역")));
```

**정확히 말하면** 옛 화면이 덮어쓴 경우는 SQL도 커밋도 정상이라, 로그 한 건만 봐서는 찾을 수 없어요. 같은 대여소를 바꾼 **다른 요청**까지 봐야 해요. 화면이 읽은 버전을 함께 보내게 하면 저장하는 순간에 거절할 수 있어요([[JPA-7부_쓰기_경계와_동시성#^jpa-26|버전 검사, 26장]]).

> [!note]- 더 깊이: 나머지 두 원인의 코드
> **트랜잭션이 끝난 객체를 바꿈**
>
> ```java src=Ch35JudgeTest#no-tx
> Station station = tx.execute(s -> em.find(Station.class, S1));
> station.rename("중앙역");           // 트랜잭션이 이미 끝났어요
> ```
>
> **UPDATE를 보낸 다음 예외가 남**
>
> ```java src=Ch35JudgeTest#failed
> assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
>     em.find(Station.class, S1).rename("중앙역");
>     em.flush();
>     throw new IllegalStateException("알림을 보내지 못했어요");
> })).isInstanceOf(IllegalStateException.class);
> ```

> [!quote]- 실행 기록 원본: 원인마다 남은 증거와, 두 대가 빌려진 승인 기록
> ```text out=35-rename
> 원인 | UPDATE | 끝 | 새 트랜잭션에서 읽은 이름
> 트랜잭션 밖에서 바꿈 | 0번 | commit | 가람역
> 바꾼 뒤 예외가 남 | 1번 | rollback | 가람역
> 옛 화면이 다시 저장함 | 2번 | commit, commit | 가람역
> 제대로 저장함 | 1번 | commit | 중앙역
> ```
>
> **두 대가 빌려진 신고의 승인 기록** (자전거, 이용자, 키)
>
> ```text out=35-double
> B17 | U1 | k1
> B18 | U1 | k2
> ```

### 증거를 보는 순서를 정해 두면 추측이 줄어요

| 신고 | 차례로 물어봐요 | 답이 가리키는 곳 |
|---|---|---|
| 이름이 그대로예요 | `UPDATE`가 나갔나? | 안 나갔으면 트랜잭션 밖이거나 관리하지 않는 객체예요 |
| | 끝이 commit인가? | rollback이면 그 뒤에 난 예외를 찾아요 |
| | 그 뒤에 다른 `UPDATE`가 있나? | 있으면 옛 값으로 덮어쓴 거예요 |
| | 표는 새 이름인가? | 새 이름이면 저장이 아니라 캐시나 화면의 문제예요 |
| 목록이 느려요 | SQL이 몇 번인가? | 화면의 줄 수만큼 늘면 [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|N+1이에요(21장)]] |
| | DB가 몇 줄을 읽었나? | 돌려준 줄보다 훨씬 많으면 [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|인덱스예요(33장)]] |
| 두 대가 빌려졌어요 | 두 승인의 키가 같은가? | 다르면 화면이 새 키를 만들었고, 같으면 유일 제약이 없는 거예요 |
| | 자전거가 같은가? | 같은 자전거가 두 번이면 버전 조건을 봐요 |

맨 처음 질문이 모두 **셀 수 있는 것**이에요. "느린 것 같다", "가끔 안 된다"를 숫자로 바꾸면 고친 뒤에도 같은 것을 다시 셀 수 있어요.

### 규칙 없이 많이 옮기는 일은 DB 안에서 끝내요

![[jpa-35-3_9만_건을_옮기는_세_방법.svg]]

셋 다 옮긴 결과는 9만 건, 9,000만 원으로 같았어요. 차이는 **데이터가 앱까지 왔다 가는지**예요. `INSERT … SELECT`에서 앱은 명령만 보내고 끝난 줄 수만 받아요. 엔티티로 옮기면 객체를 만들고, 바뀌었는지 비교할 원본까지 남겨요.

**코드: 번호의 구간마다 DB 안에서 옮겨요**

```java src=Ch35MoveTest#by-sql
static void bySql(Chunk c) {
    Lab.jdbc.update("""
            insert into rental_archive
            select tenant_id, rental_id, station_id, rider_id,
                   started_utc, fee_krw
            from rental
            where tenant_id = ? and ride_state = 'CLOSED'
              and rental_id > ? and rental_id <= ?""",
            c.tenant(), c.after(), c.until());
}
```

그래도 엔티티로 옮길 때가 있어요. 옮기면서 **자바에 있는 규칙**(요금 계산, 암호화)을 거쳐야 하면 SQL로 규칙을 다시 쓰는 것이 더 위험해요. 9만 건에 4초면 밤에 한 번 하는 일로는 충분하기도 해요.

**정확히 말하면** 한 문장으로 한꺼번에 옮기지 않고 구간을 나눈 데에는 이유가 있어요. MySQL은 기본 격리 수준에서 `INSERT … SELECT`가 **읽은 원본 줄도 잠가요.** 그동안 그 대여를 고치려는 사람이 기다려요. 나눠서 커밋하면 짧게 기다리고, 실패해도 그 구간부터 다시 할 수 있어요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|다시 시작하기, 28장]]).

> [!note]- 더 깊이: "1,000건씩 끊기"가 매번 5만 줄을 정렬했어요
> 처음에는 `order by rental_id limit 1000`으로 나눴어요. MySQL은 이 SQL에서 지역의 인덱스를 골라, 1,000건을 얻으려고 남은 5만 줄을 **묶음마다** 정렬하겠다는 계획을 세웠어요. 번호의 구간으로 바꾸니 기본 키에서 800줄만 읽어요. PostgreSQL은 두 SQL 모두 기본 키를 썼어요.
>
> **구간을 만드는 규칙**. 번호가 고르게 이어지는 실습 데이터라서 쓸 수 있어요.
>
> ```java src=Ch35MoveTest#chunk
> /** 번호의 구간 하나예요. 구간마다 커밋해서 오래 붙잡지 않아요. */
> record Chunk(String tenant, String after, String until) {}
> 
> static List<Chunk> chunks() {
>     return Stream.of("A", "B").flatMap(tenant -> IntStream.range(0, 100)
>             .mapToObj(k -> new Chunk(tenant,
>                     k == 0 ? "" : "R%06d".formatted(k * 1_000 - 1),
>                     "R%06d".formatted(k * 1_000 + 999)))).toList();
> }
> ```
>
> **MySQL이 세운 계획**
>
> ```text out=35-chunk
> [정렬해서 1,000건씩 끊기]
> -> Limit: 1000 row(s) (예상 줄 1000)
>     -> Sort: rental.rental_id, limit input to 1000 row(s) per chunk (예상 줄 50060)
>         -> Filter: (rental.ride_state = 'CLOSED') (예상 줄 50060)
>             -> Index lookup on rental using tenant_id (tenant_id='A'), with index condition: (rental.rental_id > 'R050000') (예상 줄 50060)
> [번호의 구간으로 나누기]
> -> Filter: ((rental.ride_state = 'CLOSED') and (rental.tenant_id = 'A') and (rental.rental_id > 'R050000') and (rental.rental_id <= 'R051000')) (예상 줄 80)
>     -> Index range scan on rental using PRIMARY over (tenant_id = 'A' AND 'R050000' < rental_id <= 'R051000') (예상 줄 800)
> ```

> [!note]- 더 깊이: 엔티티와 JDBC로 옮기는 코드
> **엔티티로 읽고 저장**
>
> ```java src=Ch35MoveTest#by-entity
> static void byEntity(EntityManager em, Chunk c) {
>     em.getTransaction().begin();
>     em.createQuery("""
>             select r from Rental r
>             where r.id.tenantId = :tenant and r.rideState = CLOSED
>               and r.id.rentalId > :after and r.id.rentalId <= :until""", Rental.class)
>             .setParameter("tenant", c.tenant())
>             .setParameter("after", c.after()).setParameter("until", c.until())
>             .getResultList().forEach(r -> em.persist(new ArchivedRental(r)));
>     em.getTransaction().commit();
>     em.clear();                              // 다음 구간 전에 비워요
> }
> ```
>
> **값만 읽고 JDBC로 묶어 저장**
>
> ```java src=Ch35MoveTest#by-jdbc
> static void byJdbc(Chunk c) {
>     Lab.tx.executeWithoutResult(s -> {
>         List<Object[]> rows = Lab.jdbc.query("""
>                 select tenant_id, rental_id, station_id, rider_id,
>                        started_utc, fee_krw
>                 from rental
>                 where tenant_id = ? and ride_state = 'CLOSED'
>                   and rental_id > ? and rental_id <= ?""", (rs, i) -> new Object[] {
>                 rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
>                 rs.getObject(5, LocalDateTime.class), rs.getInt(6)},
>                 c.tenant(), c.after(), c.until());
>         Lab.jdbc.batchUpdate("insert into rental_archive values (?,?,?,?,?,?)", rows);
>     });
> }
> ```

> [!quote]- 실행 기록 원본: 두 DB에서 9만 건을 옮긴 시간
> **MySQL 8.4**
>
> ```text out=35-move
> 옮긴 것: 90,000건, 90,000,000원
> 방법 | 중앙값 ms | 할당 KB
> 엔티티로 읽고 저장 | 3,739 | 1,351,117
> 값만 읽고 JDBC로 묶어 저장 | 1,939 | 462,697
> INSERT … SELECT | 1,044 | 2,912
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/35-move
> 옮긴 것: 90,000건, 90,000,000원
> 방법 | 중앙값 ms | 할당 KB
> 엔티티로 읽고 저장 | 2,257 | 427,707
> 값만 읽고 JDBC로 묶어 저장 | 1,043 | 95,247
> INSERT … SELECT | 491 | 457
> ```

### 어긋난 기록은 SQL로 찾고, 고칠 때는 규칙을 거쳐요

![[jpa-35-4_짝이_없는_줄만_찾아요.svg]]

코드가 맞아도 데이터는 어긋날 수 있어요. 누가 DB를 직접 고치거나, 예전 버전의 버그가 남긴 줄이 있어요. 그래서 **정상이면 0줄이 나오는 SQL**을 밤마다 돌려요.

**코드: 규칙이 깨진 줄만 돌려주는 검사**

```java src=Ch35JudgeTest#check
/** 규칙이 깨진 줄만 돌려줘요. 정상이면 빈 목록이에요. */
static final String CHECK = """
        select '승인 없는 확보' as rule_name, b.bike_id as target_id
        from bike b
        where b.tenant_id = ? and b.bike_state = 'HELD'
          and not exists (select 1 from approval a
                          where a.tenant_id = b.tenant_id
                            and a.bike_id = b.bike_id
                            and a.held_version = b.version_no)
        union all
        select '요금보다 많은 결제', r.rental_id
        from rental r
        join payment_attempt p on p.tenant_id = r.tenant_id
                              and p.rental_id = r.rental_id
                              and p.pay_state = 'CAPTURED'
        where r.tenant_id = ?
        group by r.rental_id, r.fee_krw
        having sum(p.amount_krw) > coalesce(r.fee_krw, 0)
        order by 1, 2""";
```

찾은 줄은 한 문장으로 고치지 않아요. B18은 승인을 만들어야 할 수도, 자전거를 돌려놔야 할 수도 있어요. 사람이 이유를 확인하고 **한 건씩 엔티티의 규칙을 거쳐** 고쳐요. 더 받은 돈의 환불처럼 DB 밖의 일이 따라오기도 해요.

**정확히 말하면** 검사는 이미 벌어진 일을 찾을 뿐이에요. DB 제약으로 막을 수 있는 규칙은 제약이 먼저예요. 여러 표를 함께 봐야 해서 제약으로 못 쓰는 규칙만 검사로 남겨요. 검사하는 순간에 진행 중인 요청을 잘못 잡지 않으려면 SQL 하나로 같은 시점을 읽어요.

> [!quote]- 실행 기록 원본: 정상일 때와 두 곳을 깨뜨린 뒤
> 자전거 B18을 승인 없이 `HELD`로 바꾸고, 다 낸 R03에 1,000원을 한 번 더 넣었어요.
>
> ```text out=35-check
> B17을 정상으로 승인한 뒤  []
> B18과 R03을 깨뜨린 뒤     [승인 없는 확보: B18, 요금보다 많은 결제: R03]
> ```

### 섞어 쓸 때는 넘어가는 자리를 지켜요

![[jpa-35-7_넘어갈_때_할_일.svg]]

영속성 컨텍스트는 SQL이 한 일을 모르고, SQL은 아직 안 나간 변경을 몰라요.

| 넘어가는 자리 | 안 지키면 | 지킬 것 |
|---|---|---|
| 엔티티를 바꾼 다음 JDBC로 읽기 | 옛 값을 읽어요 ([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장에서 실행]]) | 읽기 전에 `flush()` |
| SQL로 바꾼 다음 엔티티로 읽기 | 이미 읽어 둔 옛 객체가 나와요 ([[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장에서 실행]]) | 바꾸기 전에 `flush()`, 바꾼 뒤에 `clear()` |
| SQL로 바꾸기 | 버전, 수정 시각, 콜백을 건너뛰어요 | SQL에 버전과 수정 시각도 적어요 |
| 두 도구의 저장을 함께 확정하기 | 한쪽만 커밋돼요 | 같은 `DataSource`와 같은 트랜잭션 관리자를 써요 |

### 네 가지만 물으면 도구가 정해져요

![[jpa-35-5_도구를_정하는_네_질문.svg]]

두 사람이 같은 줄을 두고 겨루면 어느 길이든 **버전이나 조건**을 더해요. 다시 보낼 수 있는 요청이면 **키와 유일 제약**을 더해요. 이 둘은 도구를 고르는 문제가 아니에요.

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "JPA를 쓰니까 SQL은 안 써요" | 통계를 엔티티로 더하면 객체 수천 개로 숫자 몇 줄을 만들어요 | 하는 일마다 골라요 |
| "느리니까 JPA를 걷어 내요" | N+1은 JDBC로 짜도 똑같이 생겨요 | SQL의 횟수와 읽은 줄부터 세요 |
| 한 건 수정도 `UPDATE` 문으로 써요 | 빈 이름 검사 같은 규칙이 SQL마다 흩어져요 | 엔티티의 메서드를 거쳐요 |
| 정합성 검사가 찾은 줄을 SQL로 한꺼번에 고쳐요 | 이유가 다른 줄을 같은 방법으로 덮어요 | 이유를 확인하고 한 건씩 고쳐요 |
| 처음부터 캐시, 읽기 전용 DB, Querydsl을 다 넣어요 | 지금 없는 문제를 위해 어긋날 자리만 늘려요 | 숫자로 필요가 보일 때 하나씩 넣어요 |

### 더 나은 선택

| 하는 일 | 돌멩이 서비스의 선택 | 바꿀 때 | 함께 드는 비용 |
|---|---|---|---|
| 이름 바꾸기 | 엔티티와 변경 감지 | 수천 건을 같은 값으로 바꿀 때 | 먼저 한 번 읽어요 |
| 자전거 확보 | 엔티티 + 버전 + 멱등 키 | 한 줄에 계속 몰리면 먼저 잠그기 | 진 쪽이 다시 해요 |
| 대여 목록 | DTO 조회와 이어 읽기 | 조건이 자주 바뀌면 Querydsl | 화면마다 조회가 늘어요 |
| 하루 매출 | SQL 하나 | 이 조회가 느려지면 집계 표 | 열이 바뀌면 SQL도 고쳐요 |
| 지난 대여 옮기기 | 구간마다 `INSERT … SELECT` | 자바의 규칙이 필요하면 엔티티 | 진행 위치를 따로 적어요 |
| 어긋난 기록 찾기 | 0줄이 정상인 SQL | 제약으로 막을 수 있게 되면 제약 | 밤마다 돌리고 봐야 해요 |

**JPA를 아예 안 써도 되는 때**도 있어요. 표가 몇 개뿐이고 규칙이 거의 없거나, 하는 일이 대부분 통계와 이관이라면 JDBC만으로 더 단순해요.

### 처음 질문으로 돌아가요

이 책은 "`save` 없이 이름을 바꿨는데 정말 저장됐을까?"로 시작했어요.

![[jpa-35-6_처음_질문의_세_증거.svg]]

**답은 "커밋됐다면 네"예요.** 자바 객체의 이름은 세 번 모두 바뀌었어요. `UPDATE`는 두 번 나갔어요. 저장된 것은 한 번이에요. 그 뒤의 장들은 이 세 칸이 각각 왜, 언제 달라지는지를 배운 거예요.

| 칸 | 언제 달라지나 | 배운 곳 |
|---|---|---|
| 자바 객체 | 관리 중인지, 옛 값인지 | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태\|생명주기(2부)]] |
| 나간 SQL | 매핑, 관계의 주인, 조회 방법, 로딩 | [[JPA-3부_정확한_엔티티와_키_설계\|매핑(3부)]], [[JPA-4부_관계의_주인과_변경_전파\|관계(4부)]], [[JPA-5부_조회를_설계하는_도구\|조회(5부)]], [[JPA-6부_로딩과_N+1과_페이지네이션\|로딩(6부)]] |
| 커밋된 것 | 트랜잭션의 경계, 다른 사람과의 경쟁 | [[JPA-7부_쓰기_경계와_동시성\|경계와 동시성(7부)]] |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 정합성 검사에 "반납했는데 **덜 낸** 대여"를 찾는 규칙을 더하세요. 무료 대여 R05와 아직 타고 있는 R06은 나오면 안 되고, 한 번도 안 낸 대여는 나와야 해요. [[JPA_연습문제#^ex-35|연습문제 35]] · [[JPA_연습문제_해설#^sol-35|해설 35]]

**면접 질문**: "프로젝트에서 JPA를 어디까지 쓰고, 어디서 SQL을 직접 썼나요? 기준은 무엇이었나요?"
- 꼬리 질문: JPA와 JDBC를 한 트랜잭션에서 섞을 때 무엇을 조심해야 하나요?
- 꼬리 질문: 수십만 건을 옮기는 작업을 엔티티로 하면 무엇이 문제이고, 그래도 엔티티를 쓴다면 언제인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-35|면접 질문 35]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 자바의 규칙을 거치는 변경은 엔티티로, 읽기 전용 화면은 DTO로, 집계와 대량 변경은 SQL로 해요. 기준은 손대는 행의 수와 규칙의 유무예요.
2. 영속성 컨텍스트와 직접 실행한 SQL은 서로의 변경을 모르므로, SQL 앞에서 `flush`, 벌크 변경 뒤에 `clear`가 필요해요.
3. 문제를 진단할 때는 객체의 값, 실행된 SQL, 트랜잭션의 끝, 커밋된 행을 따로 확인하고, 그 증거로 원인을 하나씩 지워요.

**책을 덮어도 좋은 기준**: 내가 아는 서비스의 기능 다섯 개에 도구를 하나씩 고르고, 각각 무엇이 달라지면 바꿀지 적었으면 돼요.

### 출처

- 읽은 원본 줄도 잠그는 `INSERT … SELECT`: [MySQL 8.4 Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html)
- 벌크 변경과 영속성 컨텍스트: [Jakarta Persistence 3.2 명세 4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587)
- 커밋할 때 변경이 반영되는 약속: [같은 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955)
- 직접 실행: `Ch35JudgeTest` 4개, `Ch35MoveTest` 2개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요. 이관 시간은 DB를 하나씩 따로 실행해 쟀고, 환경은 33장과 같아요. 원본 줄의 잠금은 문서로 확인했고 실행하지는 않았어요

---

이전: [[JPA-8부_운영_가능한_코드로_다듬기|8부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA_연습문제|연습문제]]
