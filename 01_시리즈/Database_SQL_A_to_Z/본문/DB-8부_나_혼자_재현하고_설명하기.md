---
title: 8부. 나 혼자 재현하고 설명하기
tags: [database]
part: 8
checked: 2026-12-23
---

# 8부. 나 혼자 재현하고 설명하기

7부까지 도구를 하나씩 배웠어요. 8부에서는 배운 것을 모아 네 가지 일을 끝까지 해요. 통계가 맞는지, 인덱스를 추가해도 되는지, 한 명만 승인됐는지, 장애의 원인이 무엇인지를 **증거로 보여 주는** 일이에요. 새로운 문법은 거의 없어요. 대신 "그걸 어떻게 아느냐"는 질문에 답하는 연습이에요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#28장. 통계 화면의 숫자를 신뢰할 수 있을까?\|28장]] | 통계 화면의 숫자를 신뢰할 수 있을까? | 집계표를 만들고, 다른 길로 세어 차이가 0임을 보여요 |
| [[#29장. 인덱스 하나를 운영에 추가해도 될까?\|29장]] | 인덱스 하나를 운영에 추가해도 될까? | 이득과 비용을 재서 한 장의 결정 기록으로 남겨요 |
| [[#30장. 한 번만 승인됐다는 증거는 무엇일까?\|30장]] | 한 번만 승인됐다는 증거는 무엇일까? | 시험 일곱 가지와, 틀린 구현을 잡아내는 시험을 만들어요 |
| [[#31장. 느린 API와 틀린 통계가 동시에 신고됐다면?\|31장]] | 느린 API와 틀린 통계가 동시에 신고됐다면? | 신고를 나눠 조사하고 보고서를 써요 |

---

## 28장. 통계 화면의 숫자를 신뢰할 수 있을까?

**숫자 하나만 봐서는 알 수 없어요. 다른 길로 한 번 더 세어 같은 값이 나오고, 언제까지의 데이터인지 적혀 있을 때 믿을 수 있어요.**

![[DB-28_두_길로_세요.svg]]

- 숫자마다 **무엇을 세고 무엇을 뺐는지** 먼저 적어요.
- 확인은 **집계와 다른 쿼리로** 해요. 같은 쿼리는 같은 실수를 되풀이해요.
- 늦게 온 결제와 환불은 어제의 숫자를 바꿔요. **언제 기준인지** 함께 보여 줘요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | 조인으로 줄이 늘어나는 일([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]), CTE와 `EXISTS`([[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?\|09장]]), 한국 날짜로 자르기([[DB-3부_여러_테이블에서_정확한_답_구하기#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?\|11장]]), 격리 수준([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]]) |
| 끝나면 할 수 있는 일 | 일별 집계표를 만들고, 검산을 통과한 숫자만 화면에 올려요 |
| 새로 나오는 말 | 대사, 원장, 재집계, 기준 시각 |
| 실습 | 실습 DB의 대여와 결제, 이 장에서 새로 만드는 `pay_ledger`(확장 데이터), `tools/stats_lab.py` |

### 28.1 숫자를 세기 전에 무엇을 셀지 적어요

![[DB-28_여덟_줄에서_네_줄.svg]]

00장에서 받은 요청이에요. **"A 지역에서 5월 18일에 시작해 반납을 마친 대여를 대여소별로 집계해 줘."** 이 한 문장에 정할 것이 다섯 가지 들어 있어요.

| 정할 것 | 이 통계의 답 | 어기면 |
|---|---|---|
| 한 줄은 무엇인가 | 대여 한 건 | 결제 줄을 세면 R02가 두 번 |
| 어느 하루인가 | **한국 시각**으로 5월 18일에 **시작** | UTC로 자르면 R02가 빠지고 R07이 들어와요 |
| 무엇을 빼나 | 이용 중(`OPEN`)은 요금이 없어 빼요 | 건수만 하나 늘어요 |
| 돈은 무엇인가 | 성공한 결제(`CAPTURED`)만 | 실패한 1,000원이 더해져요 |
| 없는 곳은 | 0으로 보여 줘요 | 대여소가 화면에서 사라져요 |

**정확히 말하면** 이 표는 정답이 아니라 **약속**이에요. 반납한 날로 세는 통계도 맞는 통계예요. 화면과 쿼리와 읽는 사람이 서로 다른 약속을 떠올릴 때 문제가 생겨요. 그래서 숫자 옆에 약속을 적어요.

이 데이터로 답할 수 없는 질문도 있어요. 결제한 날이 저장돼 있지 않아서 "18일에 들어온 돈"은 셀 수 없어요. 필요한 열은 늦은 결제를 다루는 28.6절에서 더해요.

### 28.2 날짜와 대여소마다 한 줄인 집계표를 만들어요

![[DB-28_집계표의_한_줄.svg]]

화면을 열 때마다 대여와 결제를 모두 읽으면 느려요. 그래서 미리 센 값을 **집계표**에 담아 둬요. 원래 데이터가 담긴 표는 **원천**이라고 불러요.

**SQL: 집계표를 만들어요.** 기본 키의 네 열이 그림의 "어느 줄인지 정하는 칸"이에요.

```sql
-- [28-01] 공통
CREATE TABLE daily_stats (
    tenant_id  VARCHAR(8) NOT NULL,
    kst_date   DATE NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    as_of_utc  TIMESTAMP(0) NOT NULL,       -- 언제까지의 데이터로 셌나
    rides      INTEGER NOT NULL,
    riders     INTEGER NOT NULL,
    billed_krw INTEGER NOT NULL,
    paid_krw   INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, kst_date, station_id, as_of_utc),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id)
);
```

미수액 열은 일부러 두지 않았어요. 청구액에서 결제액을 빼면 되는 값을 따로 저장하면, 둘이 어긋날 수 있는 곳이 하나 더 생겨요.

채우는 순서는 조인으로 줄이 늘어나는 일을 막을 때([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]])와 같아요.

![[DB-28_고르고_묶고_붙이기.svg]]

결제를 **먼저** 묶는 까닭은 대여 한 건을 한 줄로 만들기 위해서예요. 묶지 않고 붙이면 결제가 두 줄인 R02의 요금이 두 번 더해져요.

> [!quote]- 전체 SQL: 날짜 표 만들기와 집계표 채우기
> ```sql
> -- [28-01a] 공통
> CREATE TABLE stat_day (                    -- 한국 날짜와 그날의 UTC 구간
>     kst_date DATE PRIMARY KEY,
>     from_utc TIMESTAMP(0) NOT NULL,
>     to_utc   TIMESTAMP(0) NOT NULL
> );
> INSERT INTO stat_day VALUES
>     ('2026-05-17', '2026-05-16 15:00:00', '2026-05-17 15:00:00'),
>     ('2026-05-18', '2026-05-17 15:00:00', '2026-05-18 15:00:00'),
>     ('2026-05-19', '2026-05-18 15:00:00', '2026-05-19 15:00:00'),
>     ('2026-05-20', '2026-05-19 15:00:00', '2026-05-20 15:00:00');
> ```
>
> **집계표 채우기**
> ```sql
> -- [28-02] 공통
> INSERT INTO daily_stats
> WITH target AS (                            -- 셀 대여 고르기: 대여 한 건이 한 줄
>     SELECT d.kst_date, r.tenant_id, r.rental_id, r.station_id, r.rider_id, r.fee_krw
>     FROM stat_day d
>     JOIN rental r ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
>     WHERE r.ride_state = 'CLOSED'
> ),
> paid AS (                                   -- 결제를 묶기: 이것도 대여 한 건이 한 줄
>     SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
>     FROM payment_attempt WHERE pay_state = 'CAPTURED'
>     GROUP BY tenant_id, rental_id
> )
> SELECT s.tenant_id, d.kst_date, s.station_id, TIMESTAMP '2026-05-19 00:00:00',
>        COUNT(t.rental_id), COUNT(DISTINCT t.rider_id),
>        COALESCE(SUM(t.fee_krw), 0), COALESCE(SUM(p.paid_krw), 0)
> FROM station s
> CROSS JOIN stat_day d                       -- 모든 대여소에 붙이기: 실적이 없어도 줄이 생겨요
> LEFT JOIN target t ON t.tenant_id = s.tenant_id
>                   AND t.station_id = s.station_id AND t.kst_date = d.kst_date
> LEFT JOIN paid p ON p.tenant_id = t.tenant_id AND p.rental_id = t.rental_id
> WHERE d.kst_date <= DATE '2026-05-18'
> GROUP BY s.tenant_id, d.kst_date, s.station_id;
> ```

**SQL: 18일의 A 지역만 꺼내요**

```sql
-- [28-02a] 공통
SELECT station_id, rides, riders, billed_krw, paid_krw,
       billed_krw - paid_krw AS due_krw
FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
ORDER BY station_id;
```

**실행 결과 28-02a** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rides | riders | billed_krw | paid_krw | due_krw |
|---|---:|---:|---:|---:|---:|
| S1 | 2 | 2 | 2000 | 2000 | 0 |
| S2 | 2 | 2 | 500 | 200 | 300 |
| S3 | 0 | 0 | 0 | 0 | 0 |
| S4 | 0 | 0 | 0 | 0 | 0 |

**정확히 말하면** 집계표는 원천의 **복사본**이에요. 읽기는 빨라지지만 원천이 바뀌면 틀린 값이 돼요. 이 장의 나머지는 그 틈을 다루는 방법이에요.

PostgreSQL에는 쿼리의 결과를 저장해 두는 **구체화 뷰**(materialized view)도 있어요. 다시 채우는 때를 우리가 정해야 하는 것은 같아요. MySQL 8.4에는 없어서, 두 제품에서 똑같이 되는 표를 썼어요.

### 28.3 이용자 수는 더하면 틀려요

![[DB-28_이용자는_겹쳐요.svg]]

대여소별로 셀 때는 U1을 S1에서 한 번, S2에서 한 번 세는 것이 맞아요. 하지만 집계표에는 `2명`이라는 수만 남고 **누구였는지**가 없어요. 그래서 합칠 때 겹친 사람을 뺄 방법이 없어요.

**SQL: 집계표를 더한 값과 원천에서 다시 센 값**

```sql
-- [28-03] 공통
SELECT SUM(rides) AS rides, SUM(billed_krw) AS billed_krw,
       SUM(riders) AS riders_added
FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18';

SELECT COUNT(DISTINCT r.rider_id) AS riders_real
FROM rental r
JOIN stat_day d ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND d.kst_date = DATE '2026-05-18';
```

**실행 결과 28-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rides | billed_krw | riders_added |
|---:|---:|---:|
| 4 | 2500 | 4 |

| riders_real |
|---:|
| 3 |

**정확히 말하면** 대여소를 날짜로 바꿔도 똑같아요. 일별 이용자 수를 더해도 월간 이용자 수가 되지 않아요. 지역용과 월간용은 원천에서 따로 세어 따로 저장해요.

### 28.4 원천에서 다시 세어 차이가 0인지 봐요

![[DB-28_검산.svg]]

두 곳에 있는 값을 맞대어 보는 일을 **대사**(reconciliation)라고 해요. 이 교재에서는 숫자를 확인한다는 뜻으로 **검산**이라고도 부를게요. 집계가 조인 때문에 틀렸다면, 조인하지 않은 쿼리는 다른 값을 내놓아요.

> [!quote]- 전체 SQL과 결과: 원천의 합계와 집계표를 맞대기
> ```sql
> -- [28-04] 공통
> WITH src AS (
>     SELECT 1 AS n, 'rides' AS item, COUNT(*) AS value FROM rental r
>     WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
>       AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
>     UNION ALL
>     SELECT 2, 'billed_krw', SUM(r.fee_krw) FROM rental r
>     WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
>       AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'
>     UNION ALL
>     SELECT 3, 'paid_krw', SUM(p.amount_krw) FROM payment_attempt p
>     WHERE p.tenant_id = 'A' AND p.pay_state = 'CAPTURED'
>       AND EXISTS (SELECT 1 FROM rental r
>                   WHERE r.tenant_id = p.tenant_id AND r.rental_id = p.rental_id
>                     AND r.ride_state = 'CLOSED'
>                     AND r.started_utc >= '2026-05-17 15:00:00'
>                     AND r.started_utc <  '2026-05-18 15:00:00')
> ),
> agg AS (
>     SELECT SUM(rides) AS rides, SUM(billed_krw) AS billed_krw, SUM(paid_krw) AS paid_krw
>     FROM daily_stats
>     WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
> )
> SELECT src.item, src.value AS from_source,
>        CASE src.n WHEN 1 THEN rides WHEN 2 THEN billed_krw ELSE paid_krw END AS from_stats,
>        CASE src.n WHEN 1 THEN rides WHEN 2 THEN billed_krw ELSE paid_krw END - src.value AS diff
> FROM src CROSS JOIN agg ORDER BY src.n;
> ```
>
> **실행 결과 28-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | item | from_source | from_stats | diff |
> |---|---:|---:|---:|
> | rides | 4 | 4 | 0 |
> | billed_krw | 2500 | 2500 | 0 |
> | paid_krw | 2200 | 2200 | 0 |

합계가 맞아도 **대여소끼리 뒤바뀐 값**은 남아 있을 수 있어요. S1과 S2의 요금이 서로 바뀌어도 더하면 2,500원이니까요. 그래서 한 줄씩도 맞대요. `EXCEPT`는 위쪽 결과에서 아래쪽에도 있는 줄을 빼요. **남는 줄이 없으면** 같은 거예요.

**SQL: 집계표에서 다시 센 값을 빼 보기**

```sql
-- [28-05] 공통
SELECT station_id, rides, billed_krw FROM daily_stats
WHERE tenant_id = 'A' AND kst_date = DATE '2026-05-18'
EXCEPT
SELECT s.station_id,
       (SELECT COUNT(*) FROM rental r
        WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
          AND r.ride_state = 'CLOSED'
          AND r.started_utc >= '2026-05-17 15:00:00'
          AND r.started_utc <  '2026-05-18 15:00:00'),
       (SELECT COALESCE(SUM(r.fee_krw), 0) FROM rental r
        WHERE r.tenant_id = s.tenant_id AND r.station_id = s.station_id
          AND r.ride_state = 'CLOSED'
          AND r.started_utc >= '2026-05-17 15:00:00'
          AND r.started_utc <  '2026-05-18 15:00:00')
FROM station s WHERE s.tenant_id = 'A';
```

**실행 결과 28-05** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

```text
(결과 0행)
```

**정확히 말하면** `EXCEPT`는 한쪽만 봐요. 집계표에 **없는** 대여소는 이 쿼리로 드러나지 않으니, 위아래를 바꾼 쿼리도 함께 돌려요. 똑같은 줄이 여러 번 있어도 하나로 쳐요. 집계표는 기본 키가 겹치는 줄을 막아 줘서 괜찮아요.

### 28.5 같은 쿼리를 두 번 돌리는 것은 검산이 아니에요

![[DB-28_검산이_잡아낸_것.svg]]

"다시 돌려도 같은 값이 나왔어요." 자주 듣는 말이에요. 정말 확인이 되는지, 일부러 틀리게 만든 집계 일곱 개에 검산 세 가지를 대 봤어요. PostgreSQL의 결과도 같았어요.

| 검산 | 그런 결과가 나온 까닭 |
|---|---|
| 같은 쿼리를 한 번 더 | 같은 실수를 똑같이 되풀이해요 |
| 전체 합계 | 빠진 대여소 S3와 S4의 값은 0이라, 더하나 빼나 합계가 같아요 |
| 대여소마다 따로 | 대여소 명단에서 시작해서, 빠진 줄까지 드러나요 |

> [!quote]- 실행 방법과 기록 원본
> ```bash
> cd _실습
> python3 tools/stats_lab.py mysql checks
> python3 tools/stats_lab.py pg checks
> ```
>
> **기록**
> ```text title="_실습/results/stats_checks.mysql.txt"
> MySQL 8.4.13
> 집계                        청구액 합계   같은 쿼리를 한 번 더    원천의 전체 합계        대여소마다 따로
> 맞는 집계                   2,500         차이 없음               차이 없음               차이 없음
> 결제를 묶지 않고 조인함     3,500         차이 없음               차이 찾음               차이 찾음
> 청구액을 DISTINCT로 더함    1,500         차이 없음               차이 찾음               차이 찾음
> 날짜를 UTC로 자름           2,200         차이 없음               차이 찾음               차이 찾음
> 결제 조인에 지역이 빠짐     3,500         차이 없음               차이 찾음               차이 찾음
> 실패한 결제도 더함          2,500         차이 없음               차이 찾음               차이 찾음
> 이용 중인 대여도 셈         2,500         차이 없음               차이 찾음               차이 찾음
> 실적 없는 대여소가 빠짐     2,500         차이 없음               차이 없음               차이 찾음
> 찾아낸 틀린 집계                          0 / 7                   6 / 7                   7 / 7
> ```

**정확히 말하면** 대여소마다 따로 센 검산도 완벽하지 않아요. 날짜의 약속을 처음부터 잘못 알았다면 두 쿼리가 함께 틀려요. 그래서 마지막 하나는 **사람이 손으로 센 작은 정답표**여야 해요. 이 교재에서는 여덟 줄에서 골라낸 네 줄이 그 역할이에요.

### 28.6 늦게 온 결제는 어제의 숫자를 바꿔요

![[DB-28_늦게_온_결제.svg]]

첫 발표가 틀린 것이 아니에요. 그때 알던 것으로는 맞았어요.

통신이 끊긴 단말기는 결제를 갖고 있다가 나중에 보내요. 그래서 시각이 **두 개** 필요해요. 일이 일어난 때와 우리 DB에 적힌 때예요. 기본 데이터에는 이 열이 없어서 확장 표를 따로 만들어요. 돈의 움직임을 한 줄씩 적고 고치지 않는 표를 **원장**(ledger)이라고 해요.

**SQL: 시각이 두 개인 원장**

```sql
-- [28-06] 공통
CREATE TABLE pay_ledger (
    tenant_id    VARCHAR(8) NOT NULL,
    entry_id     VARCHAR(8) NOT NULL,
    rental_id    VARCHAR(24) NOT NULL,
    entry_kind   VARCHAR(12) NOT NULL,
    amount_krw   INTEGER NOT NULL,          -- 돌려준 돈과 깎아 준 요금은 음수
    occurred_utc TIMESTAMP(0) NOT NULL,     -- 일이 일어난 때
    recorded_utc TIMESTAMP(0) NOT NULL,     -- 우리 DB에 적힌 때
    PRIMARY KEY (tenant_id, entry_id),
    FOREIGN KEY (tenant_id, rental_id) REFERENCES rental (tenant_id, rental_id),
    CHECK (entry_kind = 'CAPTURE' AND amount_krw > 0
           OR entry_kind IN ('REFUND', 'FEE_ADJUST') AND amount_krw < 0)
);
```

**SQL: 이 장에서 쓸 여덟 줄.** 늦게 온 R04의 300원만 두 시각이 달라요.

```sql
-- [28-06a] 공통
INSERT INTO pay_ledger VALUES
 ('A','L01','R02','CAPTURE', 600, '2026-05-17 15:20:00', '2026-05-17 15:20:00'),
 ('A','L02','R02','CAPTURE', 400, '2026-05-17 15:21:00', '2026-05-17 15:21:00'),
 ('A','L03','R03','CAPTURE', 1000, '2026-05-18 00:40:00', '2026-05-18 00:40:00'),
 ('A','L04','R04','CAPTURE', 200, '2026-05-18 00:30:00', '2026-05-18 00:30:00'),
 ('A','L05','R04','CAPTURE', 300, '2026-05-18 12:00:00', '2026-05-20 01:10:00'),
 ('A','L06','R03','REFUND', -400, '2026-05-20 02:00:00', '2026-05-20 02:00:00'),
 ('A','L07','R03','FEE_ADJUST', -400, '2026-05-20 02:00:00', '2026-05-20 02:00:00'),
 ('B','L01','R02','CAPTURE', 8000, '2026-05-17 15:30:00', '2026-05-17 15:30:00');
```

이제 "18일의 통계"를 **그때까지 적힌 줄만** 써서 세 시점에 세어 봐요. 조건은 `l.recorded_utc <= a.as_of_utc` 하나예요. 결과의 시각은 UTC라서 9시간을 더하면 한국 시각으로 19일 9시, 20일 10시 30분, 21일 9시예요.

**실행 결과 28-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| as_of_utc | billed_krw | paid_krw | due_krw |
|---|---:|---:|---:|
| 2026-05-19 00:00:00 | 2500 | 2200 | 300 |
| 2026-05-20 01:30:00 | 2500 | 2500 | 0 |
| 2026-05-21 00:00:00 | 2100 | 2100 | 0 |

> [!quote]- 전체 SQL: 세 시점의 청구액, 결제액, 미수액
> ```sql
> -- [28-07] 공통
> WITH asof AS (
>     SELECT TIMESTAMP '2026-05-19 00:00:00' AS as_of_utc
>     UNION ALL SELECT TIMESTAMP '2026-05-20 01:30:00'
>     UNION ALL SELECT TIMESTAMP '2026-05-21 00:00:00'
> ),
> target AS (
>     SELECT tenant_id, rental_id, fee_krw FROM rental
>     WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
>       AND started_utc >= '2026-05-17 15:00:00' AND started_utc < '2026-05-18 15:00:00'
> ),
> moved AS (
>     SELECT a.as_of_utc,
>            SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN l.amount_krw ELSE 0 END) AS adjust_krw,
>            SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0 ELSE l.amount_krw END) AS paid_krw
>     FROM asof a
>     JOIN pay_ledger l ON l.recorded_utc <= a.as_of_utc
>     JOIN target t ON t.tenant_id = l.tenant_id AND t.rental_id = l.rental_id
>     GROUP BY a.as_of_utc
> )
> SELECT m.as_of_utc, b.fee_krw + m.adjust_krw AS billed_krw, m.paid_krw,
>        b.fee_krw + m.adjust_krw - m.paid_krw AS due_krw
> FROM moved m CROSS JOIN (SELECT SUM(fee_krw) AS fee_krw FROM target) b
> ORDER BY m.as_of_utc;
> ```

**정확히 말하면** 시각이 하나뿐이면 둘 중 하나를 잃어요. 일어난 때만 있으면 19일의 발표를 다시 만들어 볼 수 없고, 적힌 때만 있으면 18일의 결제가 20일의 결제가 돼요.

### 28.7 환불은 지우지 않고 반대 줄을 더해요

![[DB-28_환불은_두_줄.svg]]

R03의 자전거가 고장 나서 400원을 돌려줬어요. 이미 있는 1,000원 줄을 600원으로 고쳐도 숫자는 맞아요. 하지만 **19일에 왜 1,000원이라고 발표했는지** 설명할 길이 사라져요. 그래서 원장에는 -400원 줄을 새로 더해요.

**SQL: 요금을 깎은 줄이 없을 때와 있을 때의 미수액**

```sql
-- [28-08] 공통
SELECT r.rental_id, r.fee_krw,
       SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN l.amount_krw
                ELSE 0 END) AS adjust_krw,
       SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0
                ELSE l.amount_krw END) AS paid_krw,
       r.fee_krw - SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN 0
                            ELSE l.amount_krw END) AS due_without_adjust,
       r.fee_krw - SUM(CASE WHEN l.entry_kind = 'FEE_ADJUST' THEN -l.amount_krw
                            ELSE l.amount_krw END) AS due_krw
FROM rental r
JOIN pay_ledger l ON l.tenant_id = r.tenant_id AND l.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.rental_id = 'R03'
GROUP BY r.rental_id, r.fee_krw;
```

**실행 결과 28-08** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | fee_krw | adjust_krw | paid_krw | due_without_adjust | due_krw |
|---|---:|---:|---:|---:|---:|
| R03 | 1000 | -400 | 600 | 400 | 0 |

**정확히 말하면** 환불이 늘 요금 감면은 아니에요. 두 번 결제된 것을 돌려줄 때는 요금은 그대로고 돈만 움직여요. 어떤 일이 어느 쪽 줄을 만드는지 업무 담당자와 정해 두세요.

### 28.8 "18일 매출"은 기준일에 따라 다른 숫자예요

![[DB-28_기준일이_다르면.svg]]

둘 다 맞는 숫자예요. 그래서 "18일 매출"이라고만 쓰지 말고 **어느 날로 모았는지**를 이름에 넣어요. 원장이 있으면 돈이 움직인 날로도 모을 수 있어요.

**SQL: 돈이 움직인 날로 모으기**

```sql
-- [28-09] 공통
SELECT d.kst_date, COALESCE(SUM(l.amount_krw), 0) AS cash_krw
FROM stat_day d
LEFT JOIN pay_ledger l
  ON l.occurred_utc >= d.from_utc AND l.occurred_utc < d.to_utc
 AND l.tenant_id = 'A' AND l.entry_kind <> 'FEE_ADJUST'
WHERE d.kst_date >= DATE '2026-05-18'
GROUP BY d.kst_date ORDER BY d.kst_date;
```

**실행 결과 28-09** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date | cash_krw |
|---|---:|
| 2026-05-18 | 2500 |
| 2026-05-19 | 0 |
| 2026-05-20 | -400 |

회의에서 두 부서가 다른 숫자를 들고 있으면, 틀린 쪽을 찾기 전에 **무엇의 기준일인지** 먼저 물어보세요. 전체 기간의 합은 어느 기준으로도 같아야 해요. 이것도 좋은 검산이에요.

### 28.9 다시 계산은 몇 번을 해도 같은 값이어야 해요

![[DB-28_두_번_돌리면.svg]]

늦은 결제가 오면 18일을 다시 집계해요. 이것을 **재집계**라고 해요. 배치는 중간에 실패해서 다시 돌기도 하고, 실수로 두 번 돌기도 해요. 그래서 같은 요청을 여러 번 보내도 결과가 하나인 성질, **멱등**([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]])이 통계에도 필요해요.

이 장의 `daily_stats`는 기준 시각이 키에 들어 있어요. 같은 기준으로 두 번 넣으면 기본 키가 막고, 기준이 다르면 새 줄이 돼서 옛 발표도 남아요.

**어느 날을 다시 셀까요?** 전부 다시 세면 확실하지만 느려요. "최근 3일"처럼 정하면 나흘 늦은 데이터를 놓쳐요. 원장에는 적힌 때가 있으니 **지난번 집계 뒤에 적힌 줄이 건드린 날**만 골라낼 수 있어요.

**SQL: 다시 세어야 할 날 찾기**

```sql
-- [28-10] 공통
SELECT DISTINCT d.kst_date
FROM pay_ledger l
JOIN rental r ON r.tenant_id = l.tenant_id AND r.rental_id = l.rental_id
JOIN stat_day d ON r.started_utc >= d.from_utc AND r.started_utc < d.to_utc
WHERE l.recorded_utc > '2026-05-19 00:00:00'      -- 지난번 집계의 기준 시각
ORDER BY d.kst_date;
```

**실행 결과 28-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| kst_date |
|---|
| 2026-05-18 |

20일에 적힌 줄이 셋인데 20일은 나오지 않아요. 셋 다 18일에 시작한 대여의 돈이라, 대여한 날로 모으는 통계에서는 18일만 바뀌어요.

> [!note]- 더 깊이: "지난번 뒤에 적힌 줄"에도 틈이 있어요
> `recorded_utc`는 앱이 저장을 **시작**한 때이고, 다른 접속에 보이는 것은 **커밋**한 뒤예요. 8시 59분 59초로 적힌 줄이 9시 00분 02초에 커밋되면, 9시 기준 집계는 그 줄을 못 봐요. 다음번에는 "9시 뒤에 적힌 줄"이 아니라서 또 못 봐요.
>
> 그래서 겹치게 잡아요. 예를 들어 지난번 기준보다 10분 앞에서부터 다시 봐요. 통째로 다시 계산하는 방식이면 겹쳐도 해가 없어요.

### 28.10 검산을 통과한 숫자만 화면에 올려요

![[DB-28_통과해야_커밋.svg]]

검산은 사람이 가끔 하는 일이 아니라 **배치의 한 단계**여야 해요. 집계와 검산을 한 트랜잭션에 넣으면, 틀렸을 때 되돌리기만 하면 돼요. 화면은 커밋된 값만 읽으니 틀린 숫자를 볼 틈이 없어요.

**코드: 맞지 않는 줄이 있으면 되돌리는 배치**

```python title="_실습/tools/stats_lab.py#batch"
def run_batch(c, aggregate):
    """지우고, 다시 채우고, 검산하고, 맞을 때만 커밋해요"""
    same_snapshot(c)                                     # REPEATABLE READ
    rows(c, 'START TRANSACTION')
    rows(c, 'DELETE FROM stat_18')
    rows(c, 'INSERT INTO stat_18 ' + aggregate)
    left = rows(c, f"""
        SELECT COUNT(*) FROM (
            (SELECT {COLS} FROM stat_18 EXCEPT {BY_STATION}) UNION ALL
            ({BY_STATION} EXCEPT SELECT {COLS} FROM stat_18)
        ) AS d""")[0][0]
    if left != '0':
        rows(c, 'ROLLBACK')
        return f'맞지 않는 줄 {left}개 → 되돌리고 알림'
    rows(c, 'COMMIT')
    return '맞지 않는 줄 0개 → 커밋'
```

> [!quote]- 실행 기록 원본: 두 번 돌린 결과와 배치의 판정
> ```text title="_실습/results/stats_batch.mysql.txt"
> MySQL 8.4.13
> ■ 새로 센 만큼 더하기: UPDATE … SET billed_krw = billed_krw + 2500
>   1번째 실행 뒤 청구액: 2,500
>   2번째 실행 뒤 청구액: 5,000
> ■ 통째로 다시 계산해 바꾸기: UPDATE … SET billed_krw = 2500
>   1번째 실행 뒤 청구액: 2,500
>   2번째 실행 뒤 청구액: 2,500
> ■ 검산을 통과해야 커밋하는 배치
>   맞는 집계: 맞지 않는 줄 0개 → 커밋
>     화면이 읽는 S1의 청구액: 2,000
>   결제를 묶지 않고 조인한 집계: 맞지 않는 줄 2개 → 되돌리고 알림
>     화면이 읽는 S1의 청구액: 2,000
> ```

#### 언제 깨지나: 세는 도중에 결제가 들어올 때

![[DB-28_같은_순간에서.svg]]

`READ COMMITTED`는 문장마다 데이터를 새로 읽어요. 집계와 검산은 다른 문장이라 서로 다른 순간을 봐요. 격리 수준을 `REPEATABLE READ`로 올리면 둘이 같은 순간을 봐요([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]의 스냅숏). 위의 배치에서 `same_snapshot`이 하는 일이에요.

> [!quote]- 실행 기록 원본: PostgreSQL의 두 접속 (READ COMMITTED와 REPEATABLE READ)
> **두 세션 실행 결과 28-01** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 READ COMMITTED
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `INSERT INTO stat_paid SELECT tenant_id, SUM(amount_krw) FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED' GROUP BY tenant_id`<br>→ INSERT 0 1 |  |
> | 3 |  | `INSERT INTO payment_attempt VALUES ('A', 'P06', 'R04', 'CAPTURED', 300)`<br>→ INSERT 0 1 |
> | 4 | `SELECT paid_krw AS stat FROM stat_paid`<br>→ **2200** |  |
> | 5 | `SELECT SUM(amount_krw) AS source FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED'`<br>→ **2500** |  |
> | 6 | `ROLLBACK`<br>→ ROLLBACK |  |
>
> **두 세션 실행 결과 28-02** (pg) · PostgreSQL 17.12에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ BEGIN |  |
> | 2 | `INSERT INTO stat_paid SELECT tenant_id, SUM(amount_krw) FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED' GROUP BY tenant_id`<br>→ INSERT 0 1 |  |
> | 3 |  | `INSERT INTO payment_attempt VALUES ('A', 'P06', 'R04', 'CAPTURED', 300)`<br>→ INSERT 0 1 |
> | 4 | `SELECT paid_krw AS stat FROM stat_paid`<br>→ **2200** |  |
> | 5 | `SELECT SUM(amount_krw) AS source FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED'`<br>→ **2200** |  |
> | 6 | `ROLLBACK`<br>→ ROLLBACK |  |

#### 언제 깨지나: 집계가 손님의 결제를 세울 때

![[DB-28_집계가_결제를_세워요.svg]]

MySQL의 `REPEATABLE READ`에서 `INSERT … SELECT`는 읽은 줄과 그 사이에도 잠금을 걸어요. 새 결제가 그 사이에 끼어들려면 기다려야 해요. 같은 일을 PostgreSQL에서 하면 결제가 기다리지 않아요. MySQL에서 큰 집계는 이렇게 피해요.

- `SELECT`와 `INSERT`를 나눠요. 보통의 `SELECT`는 잠그지 않아요.
- 복제 서버에서 읽고, 결과만 원본에 넣어요([[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?|26장]]).
- 요청이 적은 때에 날짜를 나눠서 돌려요.

> [!quote]- 실행 기록 원본: MySQL의 두 접속 (바로 저장할 때와 나눠서 저장할 때)
> **두 세션 실행 결과 28-02** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `INSERT INTO stat_paid SELECT tenant_id, SUM(amount_krw) FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED' GROUP BY tenant_id`<br>→ 1 row affected (Records: 1  Duplicates: 0  Warnings: 0) |  |
> | 3 |  | `INSERT INTO payment_attempt VALUES ('A', 'P06', 'R04', 'CAPTURED', 300)`<br>→ ⏳ 잠금 대기 시작 |
> | 4 | `SELECT paid_krw AS stat FROM stat_paid`<br>→ **2200** |  |
> | 5 | `SELECT SUM(amount_krw) AS source FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED'`<br>→ **2200** |  |
> | 6 | `ROLLBACK`<br>→ 성공 |  |
> | 7 |  | → 대기 끝: 1 row affected |
>
> **두 세션 실행 결과 28-03** (mysql) · MySQL 8.4.13에서 직접 실행 · 격리 수준 REPEATABLE READ
>
> | 순서 | 세션 A | 세션 B |
> |---:|---|---|
> | 1 | `BEGIN`<br>→ 성공 |  |
> | 2 | `SELECT SUM(amount_krw) AS counted FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED'`<br>→ **2200** |  |
> | 3 |  | `INSERT INTO payment_attempt VALUES ('A', 'P06', 'R04', 'CAPTURED', 300)`<br>→ 1 row affected |
> | 4 | `INSERT INTO stat_paid VALUES ('A', 2200)`<br>→ 1 row affected |  |
> | 5 | `SELECT SUM(amount_krw) AS source FROM payment_attempt WHERE tenant_id = 'A' AND pay_state = 'CAPTURED'`<br>→ **2200** |  |
> | 6 | `ROLLBACK`<br>→ 성공 |  |

### 28.11 화면에는 숫자의 이력도 함께 보여 줘요

![[DB-28_화면에_적을_것.svg]]

그림의 숫자는 21일 기준으로 다시 집계해 새 줄로 넣은 값이에요. 옛 줄을 지우지 않았으니 두 발표를 나란히 놓을 수 있어요.

> [!quote]- 전체 SQL: 21일 기준으로 다시 집계해 새 줄로 넣기
> ```sql
> -- [28-11] 공통
> INSERT INTO daily_stats
> WITH target AS (
>     SELECT tenant_id, rental_id, station_id, rider_id, fee_krw FROM rental
>     WHERE ride_state = 'CLOSED'
>       AND started_utc >= '2026-05-17 15:00:00' AND started_utc < '2026-05-18 15:00:00'
> ),
> moved AS (
>     SELECT tenant_id, rental_id,
>            SUM(CASE WHEN entry_kind = 'FEE_ADJUST' THEN amount_krw ELSE 0 END) AS adjust_krw,
>            SUM(CASE WHEN entry_kind = 'FEE_ADJUST' THEN 0 ELSE amount_krw END) AS paid_krw
>     FROM pay_ledger WHERE recorded_utc <= '2026-05-21 00:00:00'
>     GROUP BY tenant_id, rental_id
> )
> SELECT s.tenant_id, DATE '2026-05-18', s.station_id, TIMESTAMP '2026-05-21 00:00:00',
>        COUNT(t.rental_id), COUNT(DISTINCT t.rider_id),
>        COALESCE(SUM(t.fee_krw), 0) + COALESCE(SUM(m.adjust_krw), 0),
>        COALESCE(SUM(m.paid_krw), 0)
> FROM station s
> LEFT JOIN target t ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
> LEFT JOIN moved m ON m.tenant_id = t.tenant_id AND m.rental_id = t.rental_id
> GROUP BY s.tenant_id, s.station_id;
> ```

**SQL: 19일 발표와 21일 발표를 나란히 놓기**

```sql
-- [28-11a] 공통
SELECT o.station_id, o.billed_krw AS billed_19th, n.billed_krw AS billed_21st,
       o.paid_krw AS paid_19th, n.paid_krw AS paid_21st
FROM daily_stats o
JOIN daily_stats n ON n.tenant_id = o.tenant_id AND n.kst_date = o.kst_date
                  AND n.station_id = o.station_id
WHERE o.tenant_id = 'A' AND o.kst_date = DATE '2026-05-18'
  AND o.as_of_utc = '2026-05-19 00:00:00' AND n.as_of_utc = '2026-05-21 00:00:00'
ORDER BY o.station_id;
```

**실행 결과 28-11a** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | billed_19th | billed_21st | paid_19th | paid_21st |
|---|---:|---:|---:|---:|
| S1 | 2000 | 1600 | 2000 | 1600 |
| S2 | 500 | 500 | 200 | 500 |
| S3 | 0 | 0 | 0 | 0 |
| S4 | 0 | 0 | 0 | 0 |

**SQL: 그 사이에 원장에 적힌 줄.** "왜 어제와 달라요?"에 답하는 세 줄이에요.

```sql
-- [28-11b] 공통
SELECT entry_id, rental_id, entry_kind, amount_krw, occurred_utc, recorded_utc
FROM pay_ledger
WHERE tenant_id = 'A'
  AND recorded_utc >  '2026-05-19 00:00:00'
  AND recorded_utc <= '2026-05-21 00:00:00'
ORDER BY entry_id;
```

**실행 결과 28-11b** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| entry_id | rental_id | entry_kind | amount_krw | occurred_utc | recorded_utc |
|---|---|---|---:|---|---|
| L05 | R04 | CAPTURE | 300 | 2026-05-18 12:00:00 | 2026-05-20 01:10:00 |
| L06 | R03 | REFUND | -400 | 2026-05-20 02:00:00 | 2026-05-20 02:00:00 |
| L07 | R03 | FEE_ADJUST | -400 | 2026-05-20 02:00:00 | 2026-05-20 02:00:00 |

0에도 두 가지가 있어요. S3은 지금 누군가 타고 있고, S4는 대여가 아예 없었어요. 화면에 0만 적으면 구분할 수 없어요.

**SQL: 세지 않은 대여의 수**

```sql
-- [28-12] 공통
SELECT s.station_id,
       SUM(CASE WHEN r.ride_state = 'CLOSED' THEN 1 ELSE 0 END) AS rides,
       SUM(CASE WHEN r.ride_state = 'OPEN' THEN 1 ELSE 0 END) AS not_counted_open
FROM station s
LEFT JOIN rental r ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
                  AND r.started_utc >= '2026-05-17 15:00:00'
                  AND r.started_utc <  '2026-05-18 15:00:00'
WHERE s.tenant_id = 'A'
GROUP BY s.station_id ORDER BY s.station_id;
```

**실행 결과 28-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | rides | not_counted_open |
|---|---:|---:|
| S1 | 2 | 0 |
| S2 | 2 | 0 |
| S3 | 0 | 1 |
| S4 | 0 | 0 |

### 28.12 실무로 넓히기

| 정할 것 | 이렇게 해요 | 안 하면 |
|---|---|---|
| **마감** | "다음 달 5일까지 온 것은 그 달에, 그 뒤는 조정 줄로 다음 달에"처럼 정해요. 마감한 숫자는 고치지 않아요 | 지난달의 정산이 끝나지 않아요 |
| **감시** | 차이가 0이 아닌 횟수와 마지막 성공 시각을 지표로 남겨요. **"새 줄이 없음"도** 따로 알려요 | 배치가 아예 돌지 않은 날은 오류도 없어서 몰라요 |
| **허용 오차** | 정수 원이면 0이에요. 분석용 근사 집계만 0.1%처럼 정하고 정산에는 쓰지 않아요 | "조금은 틀려도 돼"가 습관이 돼요 |
| **정의의 자리** | "완료된 대여"의 조건을 뷰나 문서 하나에 둬요. 다만 검산은 그 뷰를 쓰지 않고 원천에서 세요 | 화면마다 복사한 조건 가운데 하나만 바뀌어요 |

### 28.13 직접 해 보기

**과제 1. 합계로는 안 보이는 실수 찾기.** 틀린 집계 가운데 청구액이 맞는 값과 똑같이 2,500원인 것이 셋 있었어요. 어느 열을 봐야 드러날까요? 먼저 적고, 도구의 `WRONG`에 있는 쿼리를 실행해 확인하세요.

**과제 2. 잘못 낸 1,000원 돌려주기.** R05는 요금이 0원이에요. 손님이 이 대여에 1,000원을 잘못 결제했다가 다음 날 전액 돌려받았어요. 원장에 어떤 줄을 더해야 할까요? 18일 통계의 청구액, 결제액, 미수액은 어떻게 되나요?

**과제 3. 오차 1%를 허용하자는 제안.** 동료가 "검산이 자꾸 실패해서 오차 1%까지는 통과시키자"고 해요. 받아들일지 정하고, 먼저 확인할 것을 적으세요.

> [!success]- 해설 보기
> **합계로는 안 보이는 실수**
>
> | 틀린 집계 | 드러나는 곳 | 까닭 |
> |---|---|---|
> | 실패한 결제도 더함 | **결제액**이 2,200원이 아니라 3,200원 | 실패한 1,000원이 들어왔어요 |
> | 이용 중인 대여도 셈 | **대여 수**가 4가 아니라 5 | 요금이 `NULL`이라 청구액에는 티가 안 나요 |
> | 실적 없는 대여소가 빠짐 | **줄 수**가 4가 아니라 2 | 0은 더해도 합계가 그대로예요 |
>
> **잘못 낸 1,000원.** `CAPTURE` 1,000과 `REFUND` -1,000 두 줄이에요. 요금은 처음부터 0원이라 `FEE_ADJUST`는 없어요. 돌려받은 뒤에는 청구액, 결제액, 미수액이 모두 0이에요. 돌려받기 전에 집계했다면 미수액이 -1,000원이에요. 음수 미수는 "더 받은 돈"이니, 0으로 고쳐 보이지 말고 따로 알려야 해요.
>
> 확인하려면 `BEGIN` 뒤에 두 줄을 넣고, 세 시점의 미수액을 세는 SQL(28-07)을 실행한 뒤 `ROLLBACK`하세요. 기준 시각을 환불 전과 후로 하나씩 넣으면 -1,000과 0을 모두 볼 수 있어요.
>
> **오차 1% 허용.** 정수 원의 정산이라면 받아들이지 않는 편이 맞아요. 1%를 허용하면 큰 지역에서 작은 지역의 전체 매출만큼 틀려도 통과해요. 먼저 세 가지를 확인하세요.
>
> - 집계와 검산이 같은 순간의 데이터를 보나요?
> - 두 쿼리의 기준 시각이 같나요? 늦게 온 데이터를 한쪽만 셌을 수 있어요
> - 차이가 늘 같은 대여소나 같은 날짜에서 나나요? 그렇다면 집계의 버그일 수 있어요

### 28.14 복습하고 넘어가기

**핵심 세 문장**

1. 통계의 숫자는 무엇을, 어느 날짜로, 언제 기준으로 셌는지가 함께 있어야 뜻이 있어요.
2. 검산은 집계와 다른 길로 세고, 합계와 줄마다의 값을 모두 맞대고, 배치 안에서 자동으로 해요.
3. 늦은 결제와 환불은 고치지 말고 새 줄로 더하고, 재집계는 통째로 다시 계산해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "다시 돌려도 같으니 맞다" | 틀린 집계 일곱 개를 하나도 찾지 못했어요 |
| "합계가 맞으면 된다" | 대여소가 통째로 빠져도 합계는 같았어요 |
| "일별 이용자를 더하면 월간 이용자다" | 겹치는 사람을 여러 번 세요. 하루 안에서도 4명과 3명이었어요 |
| "어제의 통계가 바뀌면 버그다" | 늦은 데이터가 오면 바뀌는 게 맞아요. 까닭을 보여 줄 수 있어야 해요 |
| "집계 배치는 읽기만 하니 서비스에 영향이 없다" | MySQL에서 `INSERT … SELECT`가 결제를 기다리게 했어요 |

**면접 질문.** "매일 새벽에 만드는 매출 통계가 맞는지 어떻게 확인하나요?" 이어지는 질문: "어제 발표한 숫자가 오늘 바뀌었어요. 버그인가요?" 모범 답변은 [[DB_면접_문제집#면접 28. 매일 새벽에 만드는 매출 통계가 맞는지 어떻게 확인하나요?|면접 28]]에 있어요.

**근거.** MySQL 8.4 [Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html), [EXCEPT](https://dev.mysql.com/doc/refman/8.4/en/except.html), [Date and Time Literals](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-literals.html)과 PostgreSQL 17 [Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [Combining Queries](https://www.postgresql.org/docs/17/queries-union.html), [Materialized Views](https://www.postgresql.org/docs/17/rules-materializedviews.html)를 확인했어요. 환불과 감면의 줄을 나누는 방식은 이 교재가 수업을 위해 정한 규칙이고, 실제 회계 처리는 담당자에게 확인하세요.

**다음 장으로.** 숫자가 맞다는 것을 보였으니, 이제 **빠르게** 할 차례예요. 인덱스 하나를 운영에 더해도 될까요? [[#29장. 인덱스 하나를 운영에 추가해도 될까?|29장]]에서 이득과 비용을 직접 재서 한 장의 결정 기록으로 남겨요.

---

## 29장. 인덱스 하나를 운영에 추가해도 될까?

**답이 그대로인지 먼저 확인하고, 빨라진 만큼과 느려진 만큼을 함께 재고, 되돌리는 방법까지 연습했다면 추가해도 돼요.**

![[DB-29_얻은_것과_낸_것.svg]]

- **답이 같은지**가 속도보다 먼저예요.
- 한 번 잰 시간은 쓰지 않아요. **번갈아 여러 번** 재고 중앙값과 p95를 함께 적어요.
- 인덱스는 저장할 때마다 값을 치러요. **얻은 것, 낸 것, 되돌리는 길**을 한 장에 적어요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | 인덱스의 열 순서([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]), 통계와 비용([[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15장]]), 실행 계획 읽기([[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]]), 외래키와 인덱스([[DB-4부_SQL_아래에서_일어나는_일#14.8 겹치는 인덱스는 지우기 전에 외래키를 봐요\|14.8절]]) |
| 끝나면 할 수 있는 일 | 인덱스 후보 둘을 같은 데이터에서 재고, 한 장의 결정 기록으로 추가할지 정해요 |
| 새로 나오는 말 | 준비 실행, 변동 폭, 결정 기록 |
| 실습 | 성능 DB의 대여 100,000건, `tools/index_lab.py` |

### 29.1 고칠 조회와 정답을 먼저 못 박아요

![[DB-29_스무_줄의_모양.svg]]

A 지역 S1 대여소의 화면은 일주일 동안 출발해서 반납까지 끝난 대여를 최근 순서로 20건 보여 줘요. 줄여서 **최근 반납 20건**이라고 부를게요. 이 조회가 느리다는 신고가 들어왔으니, 고치기 전에 정답부터 적어 둬요.

**SQL: 느리다고 신고된 조회**

```sql
-- [29-01] 공통 (성능 DB)
SELECT rental_id, started_utc, fee_krw
FROM rental
WHERE tenant_id = 'A'
  AND station_id = 'S1'
  AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01 00:00:00'
  AND started_utc <  '2026-02-08 00:00:00'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;
```

> [!quote]- 결과 원본: 정답 20줄
> **실행 결과 29-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc | fee_krw |
> |---|---|---:|
> | R037759 | 2026-02-07 12:38:00 | 1000 |
> | R037758 | 2026-02-07 12:38:00 | 1000 |
> | R037757 | 2026-02-07 12:36:00 | 1000 |
> | R037756 | 2026-02-07 12:36:00 | 1000 |
> | R037755 | 2026-02-07 12:34:00 | 1000 |
> | R037754 | 2026-02-07 12:34:00 | 1000 |
> | R037753 | 2026-02-07 12:32:00 | 1000 |
> | R037752 | 2026-02-07 12:32:00 | 1000 |
> | R037751 | 2026-02-07 12:30:00 | 1000 |
> | R037749 | 2026-02-07 12:28:00 | 1000 |
> | R037748 | 2026-02-07 12:28:00 | 1000 |
> | R037747 | 2026-02-07 12:26:00 | 1000 |
> | R037746 | 2026-02-07 12:26:00 | 1000 |
> | R037745 | 2026-02-07 12:24:00 | 1000 |
> | R037744 | 2026-02-07 12:24:00 | 1000 |
> | R037743 | 2026-02-07 12:22:00 | 1000 |
> | R037742 | 2026-02-07 12:22:00 | 1000 |
> | R037741 | 2026-02-07 12:20:00 | 1000 |
> | R037739 | 2026-02-07 12:18:00 | 1000 |
> | R037738 | 2026-02-07 12:18:00 | 1000 |

일주일 전체로는 3,024줄이에요. 같은 시각에 두 건씩 있어서, 시각만으로 정렬하면 두 줄의 순서가 정해지지 않아요. `rental_id DESC`가 있어야 다음 페이지에서 줄이 빠지거나 겹치지 않아요([[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]의 책갈피).

**정확히 말하면** 이 데이터는 규칙적으로 쏠리게 만든 **가상 데이터**예요. A 지역이 80%이고, A 지역의 60%가 S1이에요. 여기서 나온 배수를 우리 회사의 배수로 옮겨 쓰면 안 돼요.

### 29.2 이미 있는 인덱스부터 세어요

![[DB-29_이미_있는_인덱스.svg]]

"인덱스가 없어서 느리다"는 말은 확인하기 전까지 추측이에요.

**SQL: MySQL의 인덱스와 통계**

```sql
-- [29-02] MySQL (성능 DB)
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;
```

**실행 결과 29-02** · MySQL 8.4.13에서 직접 실행

| INDEX_NAME | cols |
|---|---|
| PRIMARY | tenant_id,rental_id |
| tenant_id | tenant_id,station_id |

**SQL: PostgreSQL의 인덱스와 통계의 나이**

```sql
-- [29-03] PostgreSQL (성능 DB)
SELECT indexname, substring(indexdef FROM '\(.*\)') AS cols
FROM pg_indexes WHERE tablename = 'rental';

SELECT n_live_tup AS estimated_rows, n_mod_since_analyze,
       last_analyze IS NOT NULL OR last_autoanalyze IS NOT NULL AS analyzed
FROM pg_stat_user_tables WHERE relname = 'rental';
```

**실행 결과 29-03** · PostgreSQL 17.12에서 직접 실행

| indexname | cols |
|---|---|
| rental_pkey | (tenant_id, rental_id) |

| estimated_rows | n_mod_since_analyze | analyzed |
|---:|---:|---|
| 100000 | 0 | t |

`n_mod_since_analyze`는 통계를 낸 뒤에 바뀐 줄의 수예요. 0이 아니라 표의 큰 부분이라면, 인덱스를 더하기 전에 `ANALYZE`부터 해요. 낡은 통계 때문에 나쁜 길을 고른 것이라면 인덱스가 답이 아니에요([[DB-4부_SQL_아래에서_일어나는_일#15.8 틀려 보기 낡은 통계가 고른 계획|15.8절]]).

**정확히 말하면** MySQL에 저절로 생긴 인덱스는 외래키 검사용이에요. 이 조회에도 앞의 두 열이 맞지만, S1의 줄이 48,000개라 옵티마이저가 고르지 않았어요. 이 인덱스는 뒤에서 후보 A를 되돌릴 때 다시 나와요.

### 29.3 후보 둘을 종이 위에서 먼저 비교해요

![[DB-29_후보의_줄_순서.svg]]

| 후보 | 열의 순서 | 짧게 말하면 |
|---|---|---|
| **A** | `(tenant_id, station_id, ride_state, started_utc, rental_id)` | 같음 조건 셋을 앞에, 범위와 정렬을 뒤에 |
| **B** | `(tenant_id, started_utc, station_id, ride_state, rental_id)` | 지역 다음에 바로 시각 |

만들기 전에 예측을 적어 둬요. 예측이 있어야 결과를 보고 놀랄 수 있고, 놀란 곳에서 배워요.

| 조회 | 후보 A의 예측 | 후보 B의 예측 |
|---|---|---|
| 대여소의 최근 반납 20건 | 원하는 줄만 읽음 | 다른 대여소의 줄을 조금 지나감 |
| 지역 전체의 최근 20건 | 대여소마다 흩어져 있어 도움이 적음 | 시각 순서라 도움이 됨 |
| 대여소의 이용 중 건수 | 상태까지 앞에 있어 도움이 됨 | 시각 조건이 없어서 도움이 안 됨 |

### 29.4 속도를 재기 전에 답이 같은지 봐요

인덱스를 더한다고 답이 바뀌지는 않아요. 하지만 고치는 김에 SQL도 손대는 일이 많아서, 이 검사는 늘 먼저 해요. 같은 데이터를 담은 DB 셋을 비교했어요.

| 비교한 것 | 그대로 | 후보 A | 후보 B |
|---|---:|---:|---:|
| 조건에 맞는 전체 건수 | 3,024 | 3,024 | 3,024 |
| 첫 페이지의 처음과 끝 | R037759, R037738 | 같음 | 같음 |
| 다음 페이지의 첫 줄 | R037737 | 같음 | 같음 |
| 끝까지 넘겨 읽은 줄 | 3,024 | 3,024 | 3,024 |
| 모든 줄의 열과 순서 | 기준 | 같음 | 같음 |

MySQL과 PostgreSQL에서 똑같이 나왔어요. **하나라도 다르면 여기서 멈춰요.** 틀린 답을 빨리 주는 것은 개선이 아니에요.

> [!quote]- 실행 방법과 기록 원본
> ```bash
> cd _실습
> python3 tools/index_lab.py mysql setup      # 시험용 DB 셋을 만들어요. 다른 실습 DB는 건드리지 않아요
> python3 tools/index_lab.py mysql answers
> ```
>
> **기록**
> ```text title="_실습/results/index_answers.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> 무엇을 비교했나                             그대로                후보 A                후보 B
> 전체 건수                                     3024                  3024                  3024
> 첫 페이지의 첫 줄                          R037759               R037759               R037759
> 첫 페이지의 끝줄                           R037738               R037738               R037738
> 다음 페이지의 첫 줄                        R037737               R037737               R037737
> 끝까지 넘겨 읽은 줄                           3024                  3024                  3024
> 그 가운데 서로 다른 번호                      3024                  3024                  3024
> 모든 줄의 열과 순서                           기준           기준과 같음           기준과 같음
> ```

### 29.5 얼마나 읽는지 봐요

![[DB-29_살펴본_양.svg]]

시간은 컴퓨터의 사정에 따라 흔들리지만 **읽은 양은 거의 흔들리지 않아요.** 그래서 계획부터 봐요. 최근 반납 20건에서 두 후보가 이렇게 적게 읽는 까닭은 정렬이 사라졌기 때문이에요. 인덱스가 이미 원하는 순서라서, 끝에서부터 20개만 집고 멈춰요.

PostgreSQL은 줄이 아니라 **만진 페이지**(8KB)로 셌어요. 결과가 갈리는 곳은 지역 전체의 최근 20건이에요.

| 만진 페이지 | 그대로 | 후보 A | 후보 B |
|---|---:|---:|---:|
| **대여소의 최근 반납 20건** | 925 | 4 | 4 |
| 위 조건의 전체 건수 | 925 | 22 | 43 |
| 지역 전체의 최근 20건 | 925 | **925** | 4 |
| 대여소의 이용 중 건수 | 925 | 36 | 925 |
| 대여 번호로 한 건 | 4 | 4 | 4 |

**계획에서 볼 줄: 후보 A를 고른 PostgreSQL**

```text
Limit  (cost=0.42..19.32 rows=20 …) (actual … rows=20 loops=1)
  ->  Index Scan Backward using idx_a …  (… rows=3047 …) (actual … rows=20 …)
        Buffers: shared hit=4
```

예상은 3,047줄인데 실제는 20줄이에요. 어림이 틀린 것이 아니라 `LIMIT`이 20줄에서 멈춰 세운 거예요([[DB-5부_계획을_읽고_느린_쿼리_고치기#16.6 추정과 실제가 달라도 정상일 때가 있어요|16.6절]]).

#### 예측이 빗나간 곳: MySQL의 후보 B는 정렬을 했어요

![[DB-29_남은_정렬.svg]]

지역 전체의 최근 20건은 시각과 번호의 순서로 정렬해요. 그런데 후보 B에는 두 열 사이에 대여소와 상태가 끼어 있어서, 시각이 같은 줄끼리는 번호 순서가 아니에요.

MySQL은 그래서 인덱스의 순서를 아예 쓰지 않아요. PostgreSQL은 시각까지는 맞는 것을 이용해, 시각이 같은 묶음 안에서만 정렬해요. **점진 정렬**(incremental sort)이라고 해요.

**정확히 말하면** 대여소 하나의 최근 반납 20건에서는 같은 후보 B가 정렬 없이 끝났어요. 대여소와 상태를 `=`로 고정하면 사이에 낀 두 열이 늘 같은 값이기 때문이에요. **인덱스가 순서를 주는지는 열만이 아니라 조건까지 봐야 알아요.**

> [!note]- 더 깊이: 후보 A가 지역 전체의 조회까지 도운 까닭 (MySQL)
> 후보 A의 둘째 열은 대여소인데 이 조회에는 대여소 조건이 없어요. 그런데도 MySQL은 5,609줄만 읽었어요. 계획에 `Using index for skip scan`이 나와요. 대여소와 상태의 값이 몇 개뿐이라, 조합마다 한 번씩 시각의 범위를 찾아 들어간 거예요. 조회가 인덱스에 있는 열만 쓰고, 건너뛰는 열의 값이 적을 때 쓰는 방법이에요. PostgreSQL 17에는 이 방법이 없어서 925페이지를 모두 읽었어요.

> [!quote]- 기록 원본: 조회 다섯 개의 읽은 양과 계획 (MySQL)
> 인덱스 안에서 걸러낸 줄까지 세려고, 줄 수를 셀 때만 인덱스 조건 내려보내기를 껐어요. 켜면 MySQL의 카운터가 후보 B를 62줄이 아니라 20줄로 세요.
>
> ```text title="_실습/results/index_plans.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> 살펴본 줄 수와 고른 인덱스
> 조회                                          그대로                    후보 A                    후보 B
> 대여소의 최근 반납 20건     80,001 (PRIMARY, 정렬함)                20 (idx_a)                62 (idx_b)
> 위 조건의 전체 건수                 80,001 (PRIMARY)             3,025 (idx_a)             5,601 (idx_b)
> 지역 전체의 최근 20건       80,001 (PRIMARY, 정렬함)     5,609 (idx_a, 정렬함)     5,601 (idx_b, 정렬함)
> 대여소의 이용 중 건수               80,001 (PRIMARY)             4,801 (idx_a)          80,001 (PRIMARY)
> 대여 번호로 한 건                        1 (PRIMARY)               1 (PRIMARY)               1 (PRIMARY)
> 
> ■ 그대로: 대여소의 최근 반납 20건
>   -> Limit: 20 row(s)  (cost=20.7 rows=20) (actual time=26.5..26.5 rows=20 loops=1)
>       -> Sort: rental.started_utc DESC, rental.rental_id DESC, limit input to 20 row(s) per chunk  (cost=20.7 rows=50043) (actual time=26.5..26.5 rows=20 loops=1)
>           -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=20.7 rows=50043) (actual time=7.88..25.8 rows=3024 loops=1)
>               -> Index lookup on rental using PRIMARY (tenant_id='A')  (cost=20.7 rows=50043) (actual time=0.0972..15.9 rows=80000 loops=1)
> 
> ■ 후보 A: 대여소의 최근 반납 20건
>   -> Limit: 20 row(s)  (cost=1361 rows=20) (actual time=1.02..1.03 rows=20 loops=1)
>       -> Index range scan on rental using idx_a over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-08 00:00:00') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=1361 rows=3024) (actual time=1.02..1.03 rows=20 loops=1)
> 
> ■ 후보 B: 대여소의 최근 반납 20건
>   -> Limit: 20 row(s)  (cost=4534 rows=20) (actual time=1.44..1.45 rows=20 loops=1)
>       -> Index range scan on rental using idx_b over (tenant_id = 'A' AND '2026-02-01 00:00:00' <= started_utc <= '2026-02-08 00:00:00' AND 'S1' <= station_id AND 'CLOSED' <= ride_state) (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=4534 rows=10076) (actual time=1.44..1.44 rows=20 loops=1)
> 
> ■ 후보 B: 지역 전체의 최근 20건
>   -> Limit: 20 row(s)  (cost=2436 rows=20) (actual time=3.53..3.53 rows=20 loops=1)
>       -> Sort: rental.started_utc DESC, rental.rental_id DESC, limit input to 20 row(s) per chunk  (cost=2436 rows=10076) (actual time=3.53..3.53 rows=20 loops=1)
>           -> Filter: ((rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=2436 rows=10076) (actual time=0.0894..2.15 rows=5600 loops=1)
>               -> Covering index range scan on rental using idx_b over (tenant_id = 'A' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-08 00:00:00')  (cost=2436 rows=10076) (actual time=0.0865..1.21 rows=5600 loops=1)
> ```

> [!quote]- 기록 원본: 조회 다섯 개의 읽은 양과 계획 (PostgreSQL)
> ```text title="_실습/results/index_plans.pg.txt"
> PostgreSQL 17.12
> 만진 페이지 수와 고른 인덱스
> 조회                                          그대로                    후보 A                    후보 B
> 대여소의 최근 반납 20건      925 (전체 읽기, 정렬함)                 4 (idx_a)                 4 (idx_b)
> 위 조건의 전체 건수                  925 (전체 읽기)                22 (idx_a)                43 (idx_b)
> 지역 전체의 최근 20건        925 (전체 읽기, 정렬함)   925 (전체 읽기, 정렬함)         4 (idx_b, 정렬함)
> 대여소의 이용 중 건수                925 (전체 읽기)                36 (idx_a)           925 (전체 읽기)
> 대여 번호로 한 건                    4 (rental_pkey)           4 (rental_pkey)           4 (rental_pkey)
> 
> ■ 그대로: 대여소의 최근 반납 20건
>   Limit  (cost=3256.00..3256.05 rows=20 width=20) (actual time=8.954..8.958 rows=20 loops=1)
>     Buffers: shared hit=925
>     ->  Sort  (cost=3256.00..3263.61 rows=3044 width=20) (actual time=8.951..8.953 rows=20 loops=1)
>           Sort Key: started_utc DESC, rental_id DESC
>           Sort Method: top-N heapsort  Memory: 27kB
>           Buffers: shared hit=925
>           ->  Seq Scan on rental  (cost=0.00..3175.00 rows=3044 width=20) (actual time=1.900..8.040 rows=3024 loops=1)
>                 Filter: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>                 Rows Removed by Filter: 96976
>                 Buffers: shared hit=925
>   Planning Time: 0.083 ms
>   Execution Time: 8.980 ms
> 
> ■ 후보 A: 대여소의 최근 반납 20건
>   Limit  (cost=0.42..20.08 rows=20 width=20) (actual time=0.101..0.107 rows=20 loops=1)
>     Buffers: shared hit=4
>     ->  Index Scan Backward using idx_a on rental  (cost=0.42..2984.78 rows=3036 width=20) (actual time=0.100..0.104 rows=20 loops=1)
>           Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>           Buffers: shared hit=4
>   Planning Time: 0.105 ms
>   Execution Time: 0.122 ms
> 
> ■ 후보 B: 대여소의 최근 반납 20건
>   Limit  (cost=0.42..21.17 rows=20 width=20) (actual time=0.046..0.052 rows=20 loops=1)
>     Buffers: shared hit=4
>     ->  Index Scan Backward using idx_b on rental  (cost=0.42..3200.02 rows=3084 width=20) (actual time=0.045..0.049 rows=20 loops=1)
>           Index Cond: (((tenant_id)::text = 'A'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>           Buffers: shared hit=4
>   Planning Time: 0.100 ms
>   Execution Time: 0.068 ms
> 
> ■ 후보 B: 지역 전체의 최근 20건
>   Limit  (cost=0.51..2.98 rows=20 width=19) (actual time=0.048..0.052 rows=20 loops=1)
>     Buffers: shared hit=4
>     ->  Incremental Sort  (cost=0.51..701.94 rows=5677 width=19) (actual time=0.048..0.049 rows=20 loops=1)
>           Sort Key: started_utc DESC, rental_id DESC
>           Presorted Key: started_utc
>           Full-sort Groups: 1  Sort Method: quicksort  Average Memory: 26kB  Peak Memory: 26kB
>           Buffers: shared hit=4
>           ->  Index Only Scan Backward using idx_b on rental  (cost=0.42..452.15 rows=5677 width=19) (actual time=0.026..0.028 rows=21 loops=1)
>                 Index Cond: ((tenant_id = 'A'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>                 Heap Fetches: 0
>                 Buffers: shared hit=4
>   Planning Time: 0.075 ms
>   Execution Time: 0.065 ms
> ```

### 29.6 시간은 번갈아, 여러 번 재요

![[DB-29_번갈아_재기.svg]]

`EXPLAIN ANALYZE`가 알려 주는 시간은 DB 안에서 걸린 시간이고, 줄마다 시계를 보느라 조금 부풀어요. 손님이 겪는 시간은 **조회를 보내고 결과를 다 받을 때까지**예요.

**코드: 순서를 섞어서 재는 함수**

```python title="_실습/tools/index_lab.py#measure"
def measure(conns, query, repeats, warmup=20, seed=29):
    """여러 DB를 번갈아 재요. 순서는 매번 섞어요"""
    order, ms = random.Random(seed), {name: [] for name in conns}
    for i in range(warmup + repeats):
        for name in order.sample(list(conns), len(conns)):
            t = time.perf_counter()
            conns[name].run(query)    # 보내고, 결과를 다 받을 때까지
            took = (time.perf_counter() - t) * 1000
            if i >= warmup: ms[name].append(took)        # 준비 실행은 버려요
    return ms
```

처음 스무 번은 버려요. 이것을 **준비 실행**(warm-up)이라고 해요. 필요한 페이지가 메모리에 올라오고, 연결이 자리를 잡을 때까지의 값은 평소와 다르거든요.

![[DB-29_잰_시간.svg]]

말할 수 있는 것은 "그대로보다 빠르다"까지예요. 후보끼리의 차이는 한 번 실행할 때마다 흔들리는 폭보다 작고, 제품을 바꾸니 순서도 뒤집혔어요. 그래서 둘 가운데 하나를 고를 근거로는 쓰지 않아요.

**정확히 말하면** 이 숫자는 다음 조건에서만 맞아요. 조건이 빠진 숫자는 다른 사람이 다시 확인할 수 없어요.

| 적어 둘 것 | 이 실험 |
|---|---|
| 표본 | 조회마다 준비 20번 뒤 200번, 세 DB를 번갈아 |
| 잰 구간 | 같은 컴퓨터의 클라이언트에서 보내고 다 받을 때까지. 네트워크는 거의 없음 |
| 캐시 | 표와 인덱스가 모두 메모리에 있는 상태. **디스크에서 처음 읽을 때는 미측정** |
| 동시 요청 | 없음. **여러 사람이 함께 쓸 때는 미측정** |
| 변동 폭 | MySQL의 최소와 최대. 그대로 17.9ms와 45.1ms, 후보 A 1.0ms와 3.2ms |

> [!quote]- 기록 원본: 조회 다섯 개를 200번씩 (MySQL, PostgreSQL)
> ```text title="_실습/results/index_latency.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> 준비 실행 20번 뒤에 200번씩, 세 DB를 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)
> 조회                                    중앙값     p95     최소     최대
> 대여소의 최근 반납 20건   그대로        22.71    30.73    17.95    45.06
>                           후보 A         1.49     2.29     1.04     3.18
>                           후보 B         1.76     2.68     1.39     3.56
> 위 조건의 전체 건수       그대로        19.63    24.88    15.38    43.25
>                           후보 A         1.85     2.74     1.31     3.98
>                           후보 B         2.24     3.50     1.78     4.17
> 지역 전체의 최근 20건     그대로        17.26    20.06    13.54    39.64
>                           후보 A         3.62     4.77     2.85     7.50
>                           후보 B         3.19     4.90     2.35     7.72
> 대여소의 이용 중 건수     그대로        13.82    15.76    10.81    24.04
>                           후보 A         1.67     2.47     1.18     3.66
>                           후보 B        13.86    18.54    10.80    25.54
> 대여 번호로 한 건         그대로         0.20     0.49     0.14     1.19
>                           후보 A         0.20     0.57     0.14     1.09
>                           후보 B         0.20     0.51     0.14     1.15
> ```
>
> **PostgreSQL**
> ```text title="_실습/results/index_latency.pg.txt"
> PostgreSQL 17.12
> 준비 실행 20번 뒤에 200번씩, 세 DB를 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)
> 조회                                    중앙값     p95     최소     최대
> 대여소의 최근 반납 20건   그대로         6.77     8.43     5.33    12.74
>                           후보 A         0.58     0.95     0.24     1.59
>                           후보 B         0.56     0.89     0.24     1.87
> 위 조건의 전체 건수       그대로         6.10     8.99     4.69    11.10
>                           후보 A         0.80     1.29     0.45     1.83
>                           후보 B         1.03     1.62     0.66     2.35
> 지역 전체의 최근 20건     그대로         7.33    10.35     5.54    12.03
>                           후보 A         7.35    10.73     5.44    14.09
>                           후보 B         0.68     1.10     0.31     1.42
> 대여소의 이용 중 건수     그대로         9.00    11.75     7.19    14.88
>                           후보 A         1.18     1.57     0.66     2.06
>                           후보 B         8.96    11.92     6.99    14.32
> 대여 번호로 한 건         그대로         0.20     0.66     0.14     0.99
>                           후보 A         0.20     0.66     0.14     1.11
>                           후보 B         0.19     0.66     0.14     3.52
> ```

### 29.7 저장할 때마다 치르는 값도 재요

![[DB-29_쓰기의_값.svg]]

반납은 `ride_state`를 `OPEN`에서 `CLOSED`로 바꿔요. 두 후보 모두 이 열을 품고 있어서, 인덱스에서도 옛 자리의 줄을 지우고 새 자리에 넣어야 해요. 그만큼 로그가 늘고, 로그는 디스크와 복제 서버와 백업까지 따라가요.

MySQL에서 후보 A가 후보 B보다 값이 싼 까닭은 **추가가 아니라 교체**였기 때문이에요. 후보 A는 앞의 두 열이 외래키와 같아서, 저절로 생겼던 인덱스가 사라졌어요.

| 저장 공간 | 그대로 | 후보 A | 후보 B |
|---|---:|---:|---:|
| MySQL, 표와 인덱스 전부 | 9.0MB | 10.0MB | 12.5MB |
| PostgreSQL, 표와 인덱스 전부 | 10.3MB | 15.0MB | 15.8MB |

**정확히 말하면** 저장에 걸린 시간은 많이 흔들렸어요. MySQL에서 1,000건을 반납으로 바꾸는 시간의 중앙값은 14.9ms, 20.4ms, 18.9ms인데 p95는 18.8ms, 24.2ms, 25.1ms예요. 후보끼리의 순서를 말하기에는 모자라요. 같은 일을 해도 거의 변하지 않는 **로그의 양**을 함께 보는 까닭이에요.

> [!quote]- 기록 원본: 공간, 만드는 시간, 쓰기 비용 (MySQL, PostgreSQL)
> ```text title="_실습/results/index_writes.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> ■ 저장 공간 (MB)
>   그대로       9.0   PRIMARY(표 포함) 6.5, tenant_id 2.5
>   후보 A      10.0   PRIMARY(표 포함) 6.5, idx_a 3.5
>   후보 B      12.5   PRIMARY(표 포함) 6.5, idx_b 3.5, tenant_id 2.5
> ■ 인덱스를 만드는 시간 (외래키 없는 복사본에 5번, ms)
>   후보 A    중앙값 207, 최소 198, 최대 257
>   후보 B    중앙값 131, 최소 124, 최대 137
> ■ 대여 1,000건을 저장하고 반납으로 바꾸기, 30번씩 번갈아
>   일                중앙값 ms   p95 ms   로그 KB(중앙값)
>   저장    그대로         10.0     11.5          103
>   저장    후보 A         10.0     13.4          110
>   저장    후보 B         11.3     13.3          135
>   반납    그대로         14.9     18.8          129
>   반납    후보 A         20.4     24.2          234
>   반납    후보 B         18.9     25.1          308
>   넣었던 줄은 지웠어요
> ```
>
> **PostgreSQL**
> ```text title="_실습/results/index_writes.pg.txt"
> PostgreSQL 17.12
> ■ 저장 공간 (MB)
>   그대로      10.3   표 7.2, rental_pkey 3.0
>   후보 A      15.0   표 7.2, idx_a 4.8, rental_pkey 3.0
>   후보 B      15.8   표 7.2, idx_b 5.5, rental_pkey 3.0
> ■ 인덱스를 만드는 시간 (외래키 없는 복사본에 5번, ms)
>   후보 A    중앙값 199, 최소 169, 최대 212
>   후보 B    중앙값 108, 최소 107, 최대 133
> ■ 대여 1,000건을 저장하고 반납으로 바꾸기, 30번씩 번갈아
>   일                중앙값 ms   p95 ms   로그 KB(중앙값)
>   저장    그대로          8.8     22.6          171
>   저장    후보 A         11.8     18.3          296
>   저장    후보 B         11.8     16.9          298
>   반납    그대로          7.2     11.4          259
>   반납    후보 A         11.0     16.3          387
>   반납    후보 B          9.7     15.0          392
>   넣었던 줄은 지웠어요
> ```

### 29.8 어디까지 통하는지 넓혀 봐요

![[DB-29_기간이_넓어지면.svg]]

`LIMIT` 없이 기간만 늘려 봤어요. 인덱스에는 요금이 없어서, 찾은 줄마다 표로 가서 요금을 읽어야 해요. 줄이 많아지면 이 왕복이 전체를 한 번 읽는 것보다 비싸져요. 그래서 옵티마이저가 **있는 인덱스를 일부러 안 써요.**

**정확히 말하면** 돌아서는 지점은 제품과 데이터마다 달라요. PostgreSQL은 30일(12,960줄)까지 인덱스를 썼고 20.7ms가 14.4ms가 됐어요. 100일에서는 이쪽도 전체를 읽었어요. 그래서 결론은 "15배 빨라진다"가 아니라 이렇게 써요. **"일주일의 최근 20건에서는 크게 빨라지고, 한 달치를 모두 내려받는 화면에는 도움이 없다."**

> [!quote]- 기록 원본: 기간을 넓혀 본 결과 (MySQL, PostgreSQL)
> ```text title="_실습/results/index_width.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> 개수 제한 없이 모두 읽기, 준비 5번 뒤에 40번씩 번갈아 (중앙값 ms)
> 기간         결과 줄                    그대로                    후보 A
> 1일              432            23.4 (PRIMARY)               2.8 (idx_a)
> 7일            3,024            26.9 (PRIMARY)              10.9 (idx_a)
> 30일          12,960            33.7 (PRIMARY)            33.0 (PRIMARY)
> 100일         43,200           104.4 (PRIMARY)           101.4 (PRIMARY)
> ```
>
> **PostgreSQL**
> ```text title="_실습/results/index_width.pg.txt"
> PostgreSQL 17.12
> 개수 제한 없이 모두 읽기, 준비 5번 뒤에 40번씩 번갈아 (중앙값 ms)
> 기간         결과 줄                    그대로                    후보 A
> 1일              432           7.4 (전체 읽기)               1.2 (idx_a)
> 7일            3,024          10.1 (전체 읽기)               3.8 (idx_a)
> 30일          12,960          20.7 (전체 읽기)              14.4 (idx_a)
> 100일         43,200          53.4 (전체 읽기)          51.6 (전체 읽기)
> ```

### 29.9 되돌리는 길을 먼저 걸어 봐요

![[DB-29_되돌리는_길.svg]]

"문제가 생기면 지우면 되지"는 연습하지 않은 계획이에요. MySQL에서는 후보 A가 외래키의 인덱스 자리를 물려받아서, 그것만 지울 수 없어요.

**SQL: 후보 A를 만들고 바로 지워 보기 (MySQL)**

```sql
-- [29-04] MySQL (성능 DB) (오류 예상)
CREATE INDEX idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;

DROP INDEX idx_a ON rental;
```

**실행 결과 29-04** · MySQL 8.4.13에서 직접 실행

| INDEX_NAME | cols |
|---|---|
| idx_a | tenant_id,station_id,ride_state,started_utc,rental_id |
| PRIMARY | tenant_id,rental_id |

```text
ERROR 1553 (HY000): Cannot drop index 'idx_a': needed in a foreign key
    constraint
```

지우기 전에 **숨겨 볼** 수 있어요. 숨긴 인덱스는 옵티마이저가 쓰지 않지만 계속 최신으로 유지돼서, 다시 보이게 하는 것도 금방이에요. 외래키도 그대로 지켜요. 다만 저장할 때 치르는 값은 줄지 않아요.

**SQL: 숨기면 조회의 계획이 예전으로 돌아가요 (MySQL)**

```sql
-- [29-05] MySQL (성능 DB) (오류 예상) (변동)
ALTER TABLE rental ALTER INDEX idx_a INVISIBLE;
EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-02-01' AND started_utc < '2026-02-08'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;

-- 외래키가 아직 지키는지 봐요
DELETE FROM station WHERE tenant_id = 'A' AND station_id = 'S1';
```

**실행 결과 29-05** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=type,key,rows,Extra-->

| type | key | rows | Extra |
|---|---|---:|---|
| ref | PRIMARY | 50026 | Using where; Using filesort |

```text
ERROR 1451 (23000): Cannot delete or update a parent row: a foreign key
    constraint fails (`dbperf`.`rental`, CONSTRAINT `rental_ibfk_1` FOREIGN KEY
    (`tenant_id`, `station_id`) REFERENCES `station` (`tenant_id`,
    `station_id`))
```

**SQL: 외래키가 쓸 인덱스를 먼저 만들고 지우기 (MySQL)**

```sql
-- [29-06] MySQL (성능 DB)
CREATE INDEX fk_station ON rental (tenant_id, station_id);
DROP INDEX idx_a ON rental;
SELECT index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'rental'
GROUP BY index_name;
```

**실행 결과 29-06** · MySQL 8.4.13에서 직접 실행

| INDEX_NAME | cols |
|---|---|
| fk_station | tenant_id,station_id |
| PRIMARY | tenant_id,rental_id |

PostgreSQL의 외래키는 이쪽 표의 인덱스가 필요 없어서 바로 지울 수 있어요. 대신 만들고 지울 때 쓰기를 막지 않도록 `CONCURRENTLY`를 붙여요. 만들다가 실패하면 **쓸 수 없는 인덱스가 남아서 저장할 때 값만 치러요.** 그래서 끝난 뒤에 상태를 확인해요.

**SQL: 쓰기를 막지 않고 만들고, 확인하고, 지우기 (PostgreSQL)**

```sql
-- [29-07] PostgreSQL (성능 DB)
CREATE INDEX CONCURRENTLY idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);
SELECT indexrelid::regclass AS index_name, indisvalid
FROM pg_index WHERE indrelid = 'rental'::regclass;
DROP INDEX CONCURRENTLY idx_a;
```

**실행 결과 29-07** · PostgreSQL 17.12에서 직접 실행

| index_name | indisvalid |
|---|---|
| rental_pkey | t |
| idx_a | t |

### 29.10 한 장의 결정 기록으로 남겨요

여섯 달 뒤에 누군가 "이 인덱스는 왜 있어요?"라고 물을 거예요. **결정 기록**은 그 사람에게 주는 답이에요. 아래는 이 장의 실험을 그대로 채운 예예요.

> [!example] 결정 기록: `rental`에 최근 반납 조회용 인덱스 추가 (MySQL)
>
> **결정.** 후보 A를 추가해요. 후보 B는 추가하지 않아요.
>
> **까닭.** 최근 반납 20건에서 두 후보의 차이는 재 봐도 구분되지 않았어요. 후보 A는 대여소의 이용 중 건수도 돕고, 기존 인덱스를 대신해서 공간과 로그가 덜 늘어요.
>
> | 측정 | 그대로 | 후보 A | 후보 B |
> |---|---|---|---|
> | 제품 | MySQL 8.4.13, InnoDB | 같음 | 같음 |
> | 인덱스 | 기본 키, 외래키용 | 기본 키, `idx_a`(외래키용을 대신함) | 기본 키, 외래키용, `idx_b` |
> | 예상한 줄 → 실제 줄 | 50,043 → 3,024 | 3,024 → 20 | 10,076 → 20 |
> | 살펴본 줄 | 80,001 | 20 | 62 |
> | 정렬 | 함 | 안 함 | 안 함 |
> | 조회 시간, 중앙값과 p95 | 22.7ms, 30.7ms | 1.5ms, 2.3ms | 1.8ms, 2.7ms |
> | 반납 1,000건, 중앙값과 p95 | 14.9ms, 18.8ms | 20.4ms, 24.2ms | 18.9ms, 25.1ms |
> | 반납 1,000건의 로그 | 129KB | 234KB | 308KB |
> | 저장 공간 | 9.0MB | 10.0MB | 12.5MB |
> | 만드는 시간(중앙값) | 해당 없음 | 207ms | 131ms |
> | 답이 같은가 | 기준 | 같음 | 같음 |
> | 디스크에서 처음 읽을 때, 여럿이 함께 쓸 때 | 미측정 | 미측정 | 미측정 |
>
> **적용할 조건.** 답이 같고, 조회의 p95가 절반 아래로 줄고, 반납 처리의 p95가 우리가 약속한 시간 안이에요. 요청이 적은 시간에, 쓰기를 막지 않는 방식(`ALGORITHM=INPLACE, LOCK=NONE`)으로 만들어요. 디스크 여유가 인덱스 크기의 몇 배인지 먼저 봐요.
>
> **되돌릴 조건.** 하루 안에 반납의 p95가 약속을 넘거나, 복제 지연이 늘거나, 다른 조회의 계획이 나빠져요.
>
> **되돌리는 방법.** `idx_a`를 숨겨서 조회를 바로 되돌려요. 쓰기까지 되돌리려면 `fk_station`을 만들고 `idx_a`를 지워요. 이 순서는 미리 연습했어요(29.9절).
>
> **다시 볼 때.** 기간을 한 달로 늘리는 화면이 생기거나, 지역 전체의 최근 목록이 자주 불리거나, 데이터의 쏠림이 달라질 때예요.

같은 데이터인데 **PostgreSQL에서는 이 실험만으로 정하지 못해요.** 최근 반납 20건에서는 두 후보가 똑같고, 공간과 로그도 비슷해요. 후보 A는 이용 중 건수를, 후보 B는 지역 전체의 목록을 도와요. 어느 조회가 더 자주 불리는지 모르면 **보류**가 맞는 결정이고, 다음에 할 일은 호출 횟수를 세는 거예요.

> [!note]- 같은 표의 PostgreSQL 판
> | 측정 | 그대로 | 후보 A | 후보 B |
> |---|---|---|---|
> | 제품 | PostgreSQL 17.12 | 같음 | 같음 |
> | 인덱스 | 기본 키 | 기본 키, `idx_a` | 기본 키, `idx_b` |
> | 예상한 줄 → 실제 줄 | 2,972 → 3,024 | 3,047 → 20 | 3,062 → 20 |
> | 만진 페이지 | 925 | 4 | 4 |
> | 정렬 | 함 | 안 함 | 안 함 |
> | 조회 시간, 중앙값과 p95 | 6.77ms, 8.43ms | 0.58ms, 0.95ms | 0.56ms, 0.89ms |
> | 반납 1,000건, 중앙값과 p95 | 7.2ms, 11.4ms | 11.0ms, 16.3ms | 9.7ms, 15.0ms |
> | 반납 1,000건의 로그 | 259KB | 387KB | 392KB |
> | 저장 공간 | 10.3MB | 15.0MB | 15.8MB |
> | 만드는 시간(중앙값) | 해당 없음 | 199ms | 108ms |
> | 답이 같은가 | 기준 | 같음 | 같음 |
> | 디스크에서 처음 읽을 때, 여럿이 함께 쓸 때 | 미측정 | 미측정 | 미측정 |

### 29.11 틀려 보기: 한 번 재고 몇 배라고 쓰기

![[DB-29_한_번만_재면.svg]]

셋 다 거짓말은 아니에요. 어떤 순간을 골랐는지 말하지 않았을 뿐이에요. 보고서에서 배수를 보면 이렇게 물어보세요.

- 몇 번 쟀고, 중앙값인가요?
- 순서를 섞었나요, 한쪽을 먼저 다 쟀나요? 먼저 잰 쪽은 캐시가 비어 있어서 불리해요
- 느린 쪽의 값(p95)도 좋아졌나요?

### 29.12 실무로 넓히기

| 할 일 | 방법 | 놓치면 |
|---|---|---|
| **자주 불리는 조회 찾기** | MySQL은 `performance_schema`의 문장 요약, PostgreSQL은 `pg_stat_statements`에서 **횟수 × 평균 시간**이 큰 것부터 | 하루 한 번 도는 보고서를 고치느라 하루 백만 번 도는 조회를 못 봐요 |
| **운영과 닮은 데이터로 재기** | 줄 수와 쏠림이 비슷한 복제본에서, 개인정보는 가린 채로 | 작은 데이터에서는 전체 읽기가 더 빨라서 결론이 뒤집혀요 |
| **배포한 뒤 확인하기** | 계획이 바뀐 다른 조회, 저장 시간, 복제 지연을 하루 동안 봐요 | 고친 화면만 보고 "성공"이라고 닫아요 |
| **안 쓰는 인덱스 치우기** | 업무 주기를 덮는 기간 동안 쓰인 횟수가 0인 것을 숨기고, 다시 한 주기를 기다렸다가 지워요 | 저장할 때마다 이유 없는 값을 치러요 |

### 29.13 직접 해 보기

**과제 1. S2 대여소로 바꾸기.** 최근 반납 20건을 S2 대여소로 바꾸면 후보 B가 살펴보는 줄은 62개보다 늘까요, 줄까요? 먼저 까닭을 적고 재 보세요.

**과제 2. 상태를 뺀 후보 C.** 동료가 `(tenant_id, station_id, started_utc, rental_id)`를 제안했어요. 상태가 없으니 이용 중인 줄까지 지나가야 해요. 대신 얻는 것은 무엇일까요? 조회와 반납의 비용을 각각 예측하고 `python3 tools/index_lab.py mysql extra`로 확인하세요.

**과제 3. 결정 뒤집기.** 이 결정 기록의 숫자 가운데 하나만 바꿔서 "추가하지 않는다"가 맞는 결정이 되게 만들어 보세요.

> [!success]- 해설 보기
> **S2 대여소.** 줄어요. 하루의 가장 늦은 시각에 출발한 A 지역의 줄이 모두 S2라서, 후보 B를 끝에서부터 읽으면 곧바로 원하는 줄이 나와요. 이용 중인 두 줄만 더 지나가서 **22줄**이에요. 같은 인덱스와 같은 모양의 조회인데 값에 따라 비용이 달라져요. 그래서 한 가지 값만 재고 끝내지 않아요.
>
> **상태를 뺀 후보 C.** MySQL에서 잰 결과예요. 후보 A와 C, 그대로를 다시 번갈아 쟀어요.
>
> | 측정 | 그대로 | 후보 A | 후보 C |
> |---|---:|---:|---:|
> | 살펴본 줄 | 80,001 | 20 | 22 |
> | 조회 시간의 중앙값 | 22.80ms | 1.44ms | 1.54ms |
> | 반납 1,000건의 중앙값 | 16.9ms | 25.0ms | 16.8ms |
> | 반납 1,000건의 로그 | 157KB | 229KB | 174KB |
>
> 반납이 인덱스의 열을 건드리지 않으니 값이 거의 들지 않아요. 조회는 두 줄을 더 지나갈 뿐이에요. 이 화면만 보면 후보 C가 가장 나은 거래예요. 이용 중인 대여가 10%뿐이라 그래요. 절반이 이용 중이면 이야기가 달라져요.
>
> PostgreSQL에서는 이득이 작았어요. 반납의 로그가 386KB에서 349KB로만 줄었어요. 인덱스를 건드리지 않고 줄을 바꾸려면 **같은 페이지에 빈자리**가 있어야 하는데, 방금 채운 페이지는 꽉 차 있었어요. 표를 만들 때 빈자리를 남기는 설정(`fillfactor`)이 이럴 때 쓰여요.
>
> **결정 뒤집기.** 답은 여럿이에요. 예를 들어 반납의 p95 약속이 20ms인데 24.2ms가 나왔거나, 이 조회가 하루에 세 번만 불리거나, 답이 한 줄이라도 달랐거나, 디스크가 1%만 남았어요. **숫자가 아니라 기준이 결정을 만든다**는 것을 확인하는 과제예요.

> [!quote]- 기록 원본: 후보 C의 비교 (MySQL, PostgreSQL)
> ```text title="_실습/results/index_extra.mysql.txt"
> MySQL 8.4.13 (InnoDB)
> 후보 C: CREATE INDEX idx_c ON rental (tenant_id, station_id, started_utc, rental_id)
>   그대로    대여소의 최근 반납 20건: 살펴본 양 80,001 (PRIMARY, 정렬함)
>   후보 A    대여소의 최근 반납 20건: 살펴본 양 20 (idx_a)
>   후보 C    대여소의 최근 반납 20건: 살펴본 양 22 (idx_c)
>   그대로    중앙값, p95, 최소, 최대 ms    22.80    36.02    17.28    43.70
>   후보 A    중앙값, p95, 최소, 최대 ms     1.44     2.33     0.86     3.07
>   후보 C    중앙값, p95, 최소, 최대 ms     1.54     2.30     0.94     2.63
>   일                중앙값 ms   p95 ms   로그 KB(중앙값)
>   저장    그대로         11.4     15.5           87
>   저장    후보 A         13.2     18.4          102
>   저장    후보 C         13.1     19.7          120
>   반납    그대로         16.9     26.4          157
>   반납    후보 A         25.0     37.0          229
>   반납    후보 C         16.8     25.1          174
>   넣었던 줄은 지웠어요
> ```
>
> **PostgreSQL**
> ```text title="_실습/results/index_extra.pg.txt"
> PostgreSQL 17.12
> 후보 C: CREATE INDEX idx_c ON rental (tenant_id, station_id, started_utc, rental_id)
>   그대로    대여소의 최근 반납 20건: 살펴본 양 925 (전체 읽기, 정렬함)
>   후보 A    대여소의 최근 반납 20건: 살펴본 양 4 (idx_a)
>   후보 C    대여소의 최근 반납 20건: 살펴본 양 4 (idx_c)
>   그대로    중앙값, p95, 최소, 최대 ms     6.79     9.47     5.24    10.92
>   후보 A    중앙값, p95, 최소, 최대 ms     0.55     0.96     0.24     2.18
>   후보 C    중앙값, p95, 최소, 최대 ms     0.53     0.95     0.24     1.94
>   일                중앙값 ms   p95 ms   로그 KB(중앙값)
>   저장    그대로         10.0     14.0          171
>   저장    후보 A         12.3     17.8          296
>   저장    후보 C         11.7     19.4          279
>   반납    그대로          7.7     11.2          259
>   반납    후보 A         11.4     17.8          386
>   반납    후보 C         10.8     17.3          349
>   넣었던 줄은 지웠어요
> ```

### 29.14 복습하고 넘어가기

**핵심 세 문장**

1. 인덱스를 더하기 전에 정답, 지금 있는 인덱스, 통계의 나이를 먼저 적어요.
2. 읽은 양은 계획에서 보고, 시간은 순서를 섞어 여러 번 재고, 조건과 재지 못한 것을 함께 적어요.
3. 인덱스의 값은 저장, 공간, 되돌리기에서 나와요. 기준을 먼저 정해야 숫자가 결정이 돼요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "보조 인덱스가 하나도 없다" | MySQL은 외래키 때문에 하나를 만들어 두었어요 |
| "가장 딱 맞는 인덱스가 정답이다" | 시각을 앞에 둔 후보 B와 상태를 뺀 후보 C도 최근 반납 20건에서는 구분되지 않을 만큼 빨랐어요 |
| "인덱스를 만들면 그 인덱스를 쓴다" | 한 달치를 모두 읽을 때 MySQL은 쓰지 않았어요 |
| "추가하면 그만큼 무거워진다" | 후보 A는 기존 인덱스를 대신해서 저장의 로그가 103KB에서 110KB로만 늘었어요 |
| "문제가 생기면 지우면 된다" | 외래키가 쓰고 있어서 지워지지 않았어요 |

**면접 질문.** "이 조회가 느린데 인덱스를 추가해도 될까요? 어떻게 판단하겠어요?" 이어지는 질문: "추가했더니 조회는 빨라졌는데 저장이 느려졌어요. 어떻게 하겠어요?" 모범 답변은 [[DB_면접_문제집#면접 29. 이 조회가 느린데 인덱스를 추가해도 될까요? 어떻게 판단하겠어요?|면접 29]]에 있어요.

**근거.** MySQL 8.4 [Invisible Indexes](https://dev.mysql.com/doc/refman/8.4/en/invisible-indexes.html), [FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html), [ORDER BY Optimization](https://dev.mysql.com/doc/refman/8.4/en/order-by-optimization.html), [Range Optimization](https://dev.mysql.com/doc/refman/8.4/en/range-optimization.html)(skip scan), [Index Condition Pushdown](https://dev.mysql.com/doc/refman/8.4/en/index-condition-pushdown-optimization.html)과 PostgreSQL 17 [CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html), [DROP INDEX](https://www.postgresql.org/docs/17/sql-dropindex.html), [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html)(incremental sort), [Heap-Only Tuples](https://www.postgresql.org/docs/17/storage-hot.html)를 확인했어요. 숨긴 인덱스가 외래키를 계속 지킨다는 것은 문서에서 찾지 못해 직접 실행해 확인했어요.

**다음 장으로.** 빠른 조회를 증거로 보였어요. 이번에는 **한 번만 일어났다**는 것을 증명할 차례예요. 요청이 두 번 오고, 응답이 사라지고, 두 사람이 동시에 눌러도 승인이 하나라는 것을 [[#30장. 한 번만 승인됐다는 증거는 무엇일까?|30장]]에서 시험으로 보여요.

---

## 30장. 한 번만 승인됐다는 증거는 무엇일까?

**손님이 받은 답과 데이터베이스에 남은 기록이 서로 맞고, 일부러 틀리게 만든 프로그램이 같은 시험에서 떨어지면 증거가 돼요.**

![[DB-30_응답과_기록과_시험.svg]]

- **응답과 기록을 맞대요.** 한쪽만 보면 틀린 구현을 놓쳐요.
- **정말 겹쳤는지** 확인한 시험만 증거로 써요. 우연히 통과한 시험은 아무것도 말해 주지 않아요.
- 시험도 시험해요. **틀린 구현을 넣었을 때 떨어져야** 믿을 수 있어요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | 승인 서비스와 멱등 키([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?\|23장]]), 격리 수준([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]]), 잠금 대기([[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]]), 커밋과 로그([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?\|25장]]) |
| 끝나면 할 수 있는 일 | "중복 승인은 없어요"라는 말을 다시 실행할 수 있는 증거로 바꿔요 |
| 새로 나오는 말 | 변이 시험, 사후 쿼리 |
| 실습 | 승인 DB의 자전거 세 대, `java/ApprovalLab.java` |

버전은 자전거의 상태가 바뀔 때마다 1씩 올라요. 7에서 한 번 승인되면 8이에요.

### 30.1 남은 기록만으로는 무슨 일이 있었는지 몰라요

![[DB-30_남은_기록은_같아요.svg]]

네 사건 모두 승인 1건으로 끝났으니 "한 번만 승인됐다"는 말은 맞아요. 하지만 손님에게 무슨 답을 했는지는 여기에 없어요. 같은 요청이 겹쳤을 때 한쪽에 409를 줬다면, 승인받은 손님이 "이미 다른 사람이 빌렸어요"를 본 거예요. **DB는 멀쩡한데 서비스는 틀린 상태**예요.

그래서 증거를 셋으로 모아요.

| 증거 | 답하는 질문 | 어디에 있나 |
|---|---|---|
| **응답** | 손님은 무엇을 들었나 | 시험의 반환값, 운영에서는 응답 로그 |
| **기록** | 무엇이 남았나 | `approval`의 줄, `bike`의 상태와 버전 |
| **시간표** | 정말 겹쳤나, 어디서 기다렸나 | 문장을 보낸 때와 끝난 때, 잠금 대기 |

> [!quote]- 기록 원본: 네 사건과, 같은 키로 다른 자전거가 겹친 사건의 시간표 (MySQL)
> 다시 보기: `./lab.sh java ApprovalLab mysql show T3 T7 T2 T6 X2`. 승인 번호와 시각은 실행할 때마다 달라요.
>
> ```text title="_실습/results/approval_show_T3_T7_T2_T6_X2.mysql.txt"
> MySQL 8.4.13
> 
> T3. 두 사람이 같은 자전거를 경쟁
>   시각(ms)  세션 A                                        세션 B
>   77                                                      자전거 조회 → AVAILABLE·7
>   79        자전거 조회 → AVAILABLE·7
>   80                                                      키 조회 → 없음
>   80        키 조회 → 없음
>   81        확보 UPDATE 보냄
>   82                                                      확보 UPDATE 보냄
>   87                                                      확보 UPDATE → 1행
>   108                                                     (상대가 잠금을 기다리는 것을 확인)
>   110                                                     승인 INSERT 보냄
>   110                                                     승인 INSERT → 1행
>   113                                                     COMMIT
>   117       확보 UPDATE → 0행 (33 ms 만에)
>   118                                                     응답 201 HELD AP-DC31FF32 B17·8
>   158       자전거 조회 → HELD·8
>   160       키 조회 → 없음
>   167       응답 409 BIKE_UNAVAILABLE
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  한 명만 201
>   통과  다른 한 명은 409 BIKE_UNAVAILABLE
>   통과  승인 1건·버전 8
> 
> T7. 한 사람의 같은 요청 두 건이 겹침
>   시각(ms)  세션 A                                        세션 B
>   23                                                      자전거 조회 → AVAILABLE·7
>   24        자전거 조회 → AVAILABLE·7
>   24                                                      키 조회 → 없음
>   28        키 조회 → 없음
>   28        확보 UPDATE 보냄
>   28                                                      확보 UPDATE 보냄
>   30        확보 UPDATE → 1행
>   44        (상대가 잠금을 기다리는 것을 확인)
>   45        승인 INSERT 보냄
>   47        승인 INSERT → 1행
>   49        COMMIT
>   49                                                      확보 UPDATE → 0행 (21 ms 만에)
>   50        응답 201 HELD AP-23F0C9F6 B17·8
>   89                                                      자전거 조회 → HELD·8
>   90                                                      키 조회 → AP-23F0C9F6
>   92                                                      응답 201 HELD AP-23F0C9F6 B17·8 (다시 돌려줌)
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  둘 다 201
>   통과  같은 승인 ID
>   통과  승인 1건·상태 전이 1회
> 
> T2. 커밋 직후 응답 유실, 같은 요청 재전송
>   시각(ms)  누가    한 일
>   18        U1      자전거 조회 → AVAILABLE·7
>   19        U1      키 조회 → 없음
>   19        U1      확보 UPDATE 보냄
>   20        U1      확보 UPDATE → 1행
>   20        U1      승인 INSERT 보냄
>   22        U1      승인 INSERT → 1행
>   24        U1      COMMIT
>   25        U1      응답이 오는 길에 끊김
>   58        U1      자전거 조회 → HELD·8
>   60        U1      키 조회 → AP-9D752591
>   62        U1      응답 201 HELD AP-9D752591 B17·8 (다시 돌려줌)
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  첫 응답은 못 받음
>   통과  재전송도 201
>   통과  최초 승인 ID
>   통과  총 1건·버전 8
> 
> T6. 확보한 뒤 기록 전에 앱 예외, 이후 재시도
>   시각(ms)  누가    한 일
>   14        U1      자전거 조회 → AVAILABLE·7
>   15        U1      키 조회 → 없음
>   15        U1      확보 UPDATE 보냄
>   16        U1      확보 UPDATE → 1행
>   17        U1      앱 예외: 승인 기록 직전에 죽음
>   17        U1      응답 500 ERROR
>   75        U1      사이 확인 → A/B17=AVAILABLE·7, 승인 0건
>   89        U1      자전거 조회 → AVAILABLE·7
>   90        U1      키 조회 → 없음
>   90        U1      확보 UPDATE 보냄
>   91        U1      확보 UPDATE → 1행
>   92        U1      승인 INSERT 보냄
>   92        U1      승인 INSERT → 1행
>   95        U1      COMMIT
>   96        U1      응답 201 HELD AP-8F75346C B17·8
>   사후 확인: A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  첫 시도는 500
>   통과  직후에 원래 상태·승인 0건
>   통과  재시도는 201
>   통과  재시도 후 1건·버전 8
> 
> X2. 같은 키로 서로 다른 자전거 두 건이 겹침
>   시각(ms)  세션 A                                        세션 B
>   14        자전거 조회 → AVAILABLE·7
>   16        키 조회 → 없음
>   17        확보 UPDATE 보냄
>   17                                                      자전거 조회 → AVAILABLE·7
>   17        확보 UPDATE → 1행
>   18                                                      키 조회 → 없음
>   18                                                      확보 UPDATE 보냄
>   19                                                      확보 UPDATE → 1행
>   20                                                      승인 INSERT 보냄
>   20        승인 INSERT 보냄
>   22                                                      승인 INSERT → 1행
>   23                                                      COMMIT
>   23                                                      응답 201 HELD AP-BA210082 B18·8
>   96        DB 오류 23000 → 되돌리고 다시 판단
>   129       자전거 조회 → AVAILABLE·7
>   131       키 조회 → AP-BA210082
>   132       응답 409 KEY_REUSED
>   사후 확인: A/B17=AVAILABLE·7 A/B18=HELD·8 B/B17=AVAILABLE·7, A 지역 승인 1건
>   통과  하나는 201, 하나는 KEY_REUSED
>   통과  승인 1건, HELD 1대
> ```

### 30.2 DB의 오류와 손님이 받는 답은 달라요

![[DB-30_DB의_말과_서버의_답.svg]]

`0행`은 "조건에 맞는 줄이 없었다"는 뜻일 뿐, **왜** 없는지는 말해 주지 않아요. 남이 가져갔을 수도, 내 요청이 먼저 성공했을 수도 있어요. 그래서 새 트랜잭션에서 키를 다시 찾은 다음에 답해요.

**정확히 말하면** 유니크 위반은 제품마다 이름이 달라요. PostgreSQL은 SQLSTATE `23505`, MySQL은 오류 번호 `1062`와 SQLSTATE `23000`이에요. `23000`은 외래키 위반에도 쓰이니 MySQL에서는 번호까지 봐요. PostgreSQL은 오류가 난 트랜잭션에서 더 읽을 수 없어서 `ROLLBACK`이 먼저예요([[DB-6부_트랜잭션과_동시성#20.5 문장이 실패하면 트랜잭션도 실패할까?|20.5절]]).

### 30.3 틀린 구현을 넣어서 시험을 시험해요

![[DB-30_틀린_구현.svg]]

모두 통과하는 시험은 두 가지로 읽혀요. 구현이 맞거나, **시험이 아무것도 안 보거나.** 둘을 가르려고 일부러 틀린 구현을 넣어요. 이 방법을 **변이 시험**(mutation testing)이라고 해요.

| 틀린 구현 | 처음 잡아낸 시험 | 손님이나 자전거에 생긴 일 |
|---|---|---|
| 조건 없이 `UPDATE` | 두 사람의 경쟁 | 둘 다 승인. 자전거는 한 대 |
| 0행이면 바로 품절 | 같은 요청이 겹침 | 승인받은 사람이 409를 받음 |
| 멱등 키를 안 찾음 | 응답을 잃고 다시 보냄 | 승인받은 사람이 409를 받음 |
| 키가 같으면 자전거는 안 봄 | 같은 키로 다른 자전거 | B18을 승인했다고 답했는데 확보는 B17 |
| 트랜잭션으로 안 묶음 | 확보한 뒤 실패하고 재시도 | 아무도 못 빌리는 자전거가 남음 |
| 요청에 적힌 지역을 믿음 | 권한 없는 지역 | A 지역 사람이 B 지역 자전거를 승인받음 |
| 재전송에 지금 버전을 돌려줌 | 반납 뒤 옛 키를 다시 보냄 | 버전 8의 승인이 10으로 바뀐 답 |
| 키를 먼저, 자전거를 나중에 읽음 | 두 조회 사이에 같은 요청이 끝남 | 승인받은 사람이 409를 받음 (**PostgreSQL에서만**) |

마지막 줄은 MySQL에서 떨어지지 않아요. MySQL의 기본 격리 수준에서는 두 조회가 같은 순간을 보니까요. **같은 코드가 한 제품에서만 틀려요.** 그래서 시험은 운영과 같은 제품, 같은 격리 수준에서 돌려요.

> [!note]- 시험 열한 개의 이름과 전체 결과
> | 이름 | 시험 번호 |
> |---|---|
> | 처음 승인 | T1 |
> | 응답을 잃고 다시 보냄 | T2 |
> | 두 사람의 경쟁 | T3 |
> | 같은 키로 다른 자전거 | T4 |
> | 권한 없는 지역 | T5 |
> | 확보한 뒤 실패하고 재시도 | T6 |
> | 같은 요청이 겹침 | T7 |
> | 반납 뒤 새 승인과 옛 키 재전송 | X1 |
> | 같은 키로 다른 자전거 둘이 겹침 | X2 |
> | 커밋의 답을 서버가 못 받음 | X3 |
> | 두 조회 사이에 같은 요청이 끝남 | X4 |
>
> **PostgreSQL**
> ```text title="_실습/results/approval_mutants.pg.txt"
> PostgreSQL 17.12
> 구현                              T1    T2    T3    T4    T5    T6    T7    X1    X2    X3    X4
> 올바른 구현                       .     .     .     .     .     .     .     .     .     .     .
> 조건 없이 UPDATE                  .     .     실패  .     .     .     .     .     .     .     .
> 0행이면 바로 품절                 .     .     .     .     .     .     실패  .     .     .     .
> 멱등 키를 안 찾음                 .     실패  .     실패  .     .     실패  실패  실패  실패  실패
> 키가 같으면 자전거는 안 봄        .     .     .     실패  .     .     .     .     실패  .     .
> 트랜잭션으로 안 묶음              .     .     .     .     .     실패  실패  .     실패  .     .
> 요청에 적힌 지역을 믿음           .     .     .     .     실패  .     .     .     .     .     .
> 재전송에 지금 버전을 돌려줌       .     .     .     .     .     .     .     실패  .     .     .
> 키를 먼저, 자전거를 나중에 읽음   .     .     .     .     .     .     .     .     .     .     실패
> ```
>
> **MySQL**
> ```text title="_실습/results/approval_mutants.mysql.txt"
> MySQL 8.4.13
> 구현                              T1    T2    T3    T4    T5    T6    T7    X1    X2    X3    X4
> 올바른 구현                       .     .     .     .     .     .     .     .     .     .     .
> 조건 없이 UPDATE                  .     .     실패  .     .     .     .     .     .     .     .
> 0행이면 바로 품절                 .     .     .     .     .     .     실패  .     .     .     실패
> 멱등 키를 안 찾음                 .     실패  .     실패  .     .     실패  실패  실패  실패  실패
> 키가 같으면 자전거는 안 봄        .     .     .     실패  .     .     .     .     실패  .     .
> 트랜잭션으로 안 묶음              .     .     .     .     .     실패  실패  .     실패  .     .
> 요청에 적힌 지역을 믿음           .     .     .     .     실패  .     .     .     .     .     .
> 재전송에 지금 버전을 돌려줌       .     .     .     .     .     .     .     실패  .     .     .
> 키를 먼저, 자전거를 나중에 읽음   .     .     .     .     .     .     .     .     .     .     .
> ```

> [!quote]- 코드: 틀린 구현 여덟 개
> ```java title="_실습/java/ApprovalLab.java#mutants"
> static Map<String, ApprovalService> mutants() {
>     Map<String, ApprovalService> m = new LinkedHashMap<>();
>     m.put("조건 없이 UPDATE", new ApprovalService() {
>         @Override int hold(Connection con, Request r, int seen) throws SQLException {
>             return update(con, "UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = ? AND bike_id = ?",
>                     "확보 UPDATE", r.tenantId, r.bikeId);
>         }
>         @Override void record(Connection con, Request r, Approval a) throws SQLException {
>             int now = one(con, "SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?", rs -> rs.getInt(1), "버전 조회", r.tenantId, r.bikeId);
>             super.record(con, r, new Approval(a.approvalId, a.bikeId, now));
>         }
>     });
>     m.put("0행이면 바로 품절", new ApprovalService() {
>         @Override Response tryOnce(Connection con, Request r, int attempt) throws Exception {
>             Response x = super.tryOnce(con, r, attempt);
>             return x == null ? Response.fail(409, "BIKE_UNAVAILABLE") : x;
>         }
>     });
>     m.put("멱등 키를 안 찾음", new ApprovalService() {
>         @Override Approval findByKey(Connection con, Request r) { return null; }
>     });
>     m.put("키가 같으면 자전거는 안 봄", new ApprovalService() {
>         @Override Approval findByKey(Connection con, Request r) throws SQLException {
>             Approval a = super.findByKey(con, r);
>             return a == null ? null : new Approval(a.approvalId, r.bikeId, a.heldVersion);
>         }
>     });
>     m.put("트랜잭션으로 안 묶음", new ApprovalService() {
>         @Override Response tryOnce(Connection con, Request r, int attempt) throws Exception {
>             con.setAutoCommit(true);
>             Bike bike = findBike(con, r);
>             Approval first = findByKey(con, r);
>             if (first != null) return first.bikeId.equals(r.bikeId) ? Response.ok(first, true) : Response.fail(409, "KEY_REUSED");
>             if (!bike.state.equals("AVAILABLE")) return Response.fail(409, "BIKE_UNAVAILABLE");
>             at(Point.BEFORE_HOLD, attempt);
>             if (hold(con, r, bike.version) == 0) return null;
>             at(Point.AFTER_HOLD, attempt);
>             Approval a = new Approval(newApprovalId(), r.bikeId, bike.version + 1);
>             record(con, r, a);
>             at(Point.AFTER_COMMIT, attempt);
>             return Response.ok(a, false);
>         }
>     });
>     m.put("요청에 적힌 지역을 믿음", new ApprovalService() {
>         @Override boolean allowed(Request r) { return true; }
>     });
>     m.put("재전송에 지금 버전을 돌려줌", new ApprovalService() {
>         @Override Approval findByKey(Connection con, Request r) throws SQLException {
>             Approval a = super.findByKey(con, r);
>             if (a == null) return null;
>             int now = one(con, "SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?", rs -> rs.getInt(1), "버전 조회", r.tenantId, a.bikeId);
>             return new Approval(a.approvalId, a.bikeId, now);
>         }
>     });
>     m.put("키를 먼저, 자전거를 나중에 읽음", new ApprovalService() {
>         Approval early;
>         @Override Bike findBike(Connection con, Request r) throws SQLException {
>             early = super.findByKey(con, r);
>             try { at(Point.BETWEEN_READS, 1); } catch (Exception e) { throw new SQLException(e); }
>             return super.findBike(con, r);
>         }
>         @Override Approval findByKey(Connection con, Request r) { return early; }
>     });
>     return m;
> }
> ```

> [!quote]- 기록 원본: 틀린 구현이 남긴 응답과 기록 (PostgreSQL)
> ```text title="_실습/results/approval_traces.pg.txt"
> PostgreSQL 17.12
> 
> 올바른 구현 · T3 두 사람이 같은 자전거를 경쟁
>   응답  201 HELD AP-BCB575DC B17·8 | 409 BIKE_UNAVAILABLE
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 1건 B 0건
>   판정  통과
> 
> 조건 없이 UPDATE · T3 두 사람이 같은 자전거를 경쟁
>   응답  201 HELD AP-3308307B B17·8 | 201 HELD AP-B89F02FA B17·8
>   기록  A/B17=HELD·9 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 2건 B 0건
>   판정  떨어짐: 한 명만 201 / 다른 한 명은 409 BIKE_UNAVAILABLE / 승인 1건·버전 8
> 
> 0행이면 바로 품절 · T7 한 사람의 같은 요청 두 건이 겹침
>   응답  201 HELD AP-05172F9B B17·8 | 409 BIKE_UNAVAILABLE
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 1건 B 0건
>   판정  떨어짐: 둘 다 201 / 같은 승인 ID
> 
> 멱등 키를 안 찾음 · T2 커밋 직후 응답 유실, 같은 요청 재전송
>   응답  409 BIKE_UNAVAILABLE
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 1건 B 0건
>   판정  떨어짐: 재전송도 201 / 최초 승인 ID
> 
> 키가 같으면 자전거는 안 봄 · T4 같은 키로 다른 자전거
>   응답  201 HELD AP-E0135623 B17·8 | 201 HELD AP-E0135623 B18·8 (다시 돌려줌)
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 1건 B 0건
>   판정  떨어짐: 409 KEY_REUSED
> 
> 트랜잭션으로 안 묶음 · T6 확보한 뒤 기록 전에 앱 예외, 이후 재시도
>   응답  500 ERROR | 409 BIKE_UNAVAILABLE
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 0건 B 0건
>   판정  떨어짐: 직후에 원래 상태·승인 0건 / 재시도는 201 / 재시도 후 1건·버전 8
> 
> 요청에 적힌 지역을 믿음 · T5 권한 없는 지역
>   응답  201 HELD AP-628DDF76 B17·8
>   기록  A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=HELD·8, 승인 A 0건 B 1건
>   판정  떨어짐: 403 / 응답에 다른 지역 정보 없음 / B 지역은 그대로
> 
> 재전송에 지금 버전을 돌려줌 · X1 반납 뒤: 다른 사람의 새 승인과 옛 키 재전송
>   응답  201 HELD AP-476317D7 B17·8 | 201 HELD AP-AFCC574E B17·10 | 201 HELD AP-476317D7 B17·10 (다시 돌려줌)
>   기록  A/B17=HELD·10 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 2건 B 0건
>   판정  떨어짐: 옛 키는 최초 결과(버전 8)
> 
> 키를 먼저, 자전거를 나중에 읽음 · X4 두 조회 사이에 같은 요청이 먼저 끝남
>   응답  201 HELD AP-41B31ACE B17·8 | 409 BIKE_UNAVAILABLE
>   기록  A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 A 1건 B 0건
>   판정  떨어짐: 201 / 먼저 끝난 것과 같은 승인 ID
> ```

### 30.4 기록이 깨끗해도 응답은 틀릴 수 있어요

![[DB-30_응답만_기록만.svg]]

**사후 쿼리**는 일이 끝난 뒤 데이터만 보고 규칙이 깨졌는지 묻는 조회예요. 운영에서도 돌릴 수 있지만, 데이터를 망가뜨리지 않는 잘못은 볼 수 없어요. 여덟 개 가운데 다섯 개는 기록이 완벽하게 깨끗했어요.

**정확히 말하면** "응답만 봐도 다 찾는다"는 뜻이 아니에요. 시험은 정답을 알고 응답을 하나하나 견줘요. 운영에서는 정답을 모르니 응답 로그에 **요청 번호, 멱등 키, 승인 번호, 상태 코드**를 남겨 둬야 나중에 맞댈 수 있어요. 트랜잭션으로 묶지 않은 구현은 첫 응답(500)까지 올바른 구현과 똑같고, 다시 보냈을 때에야 드러났어요.

> [!quote]- 기록 원본: 무엇을 봐야 들키나 (PostgreSQL, MySQL)
> ```text title="_실습/results/approval_views.pg.txt"
> PostgreSQL 17.12
> 틀린 구현                         응답만    기록만    사후 쿼리
> 올바른 구현                       .         .         .
> 조건 없이 UPDATE                  들킴      들킴      들킴
> 0행이면 바로 품절                 들킴      .         .
> 멱등 키를 안 찾음                 들킴      .         .
> 키가 같으면 자전거는 안 봄        들킴      .         .
> 트랜잭션으로 안 묶음              들킴      들킴      들킴
> 요청에 적힌 지역을 믿음           들킴      들킴      .
> 재전송에 지금 버전을 돌려줌       들킴      .         .
> 키를 먼저, 자전거를 나중에 읽음   들킴      .         .
> ```
>
> **MySQL**
> ```text title="_실습/results/approval_views.mysql.txt"
> MySQL 8.4.13
> 틀린 구현                         응답만    기록만    사후 쿼리
> 올바른 구현                       .         .         .
> 조건 없이 UPDATE                  들킴      들킴      들킴
> 0행이면 바로 품절                 들킴      .         .
> 멱등 키를 안 찾음                 들킴      .         .
> 키가 같으면 자전거는 안 봄        들킴      .         .
> 트랜잭션으로 안 묶음              들킴      들킴      들킴
> 요청에 적힌 지역을 믿음           들킴      들킴      .
> 재전송에 지금 버전을 돌려줌       들킴      .         .
> 키를 먼저, 자전거를 나중에 읽음   .         .         .
> ```

### 30.5 겹치지 않은 시험은 통과해도 증거가 아니에요

![[DB-30_겹쳐야_드러나요.svg]]

버튼을 차례로 두 번 눌러 보는 시험은 두 구현을 한 번도 못 잡았어요. 첫 요청이 끝난 다음에 두 번째가 오기 때문이에요. 두 요청을 동시에 출발시켜도, 위험한 틈이 좁으면 **거의 늘 통과해요.** 키를 먼저 읽는 구현은 200번 가운데 7번만 들켰어요.

이런 시험은 가끔 이유 없이 빨간불이 켜져요. 그러면 사람들은 "또 그 불안정한 시험이네" 하고 다시 돌려요. 진짜 오류를 스물아홉 번 가운데 한 번쯤 알려 주고 있는데도요.

**코드: 그냥 동시에 출발시키기**

```java title="_실습/java/ApprovalLab.java#together"
static List<Response> together(ApprovalService s, Request ra, Request rb)
        throws Exception {
    CountDownLatch go = new CountDownLatch(1);          // 출발 신호 하나뿐이에요
    try (ExecutorService two = Executors.newFixedThreadPool(2)) {
        var a = two.submit(() -> { go.await(); return send(s, "A", ra); });
        var b = two.submit(() -> { go.await(); return send(s, "B", rb); });
        go.countDown();
        return List.of(a.get(), b.get());
    }
}
```

겹치게 만드는 시험은 두 요청이 모두 "빌릴 수 있음"을 읽을 때까지 붙잡았다가 놓아요. 그리고 상대가 잠금을 기다리는지 DB에 물어본 다음에 커밋해요([[DB-6부_트랜잭션과_동시성#23.9 정말 되는지 돌려 봐요|23.9절]]). 200번을 되풀이한 결과예요.

| 올바른 구현, PostgreSQL | 통과 | 먼저 커밋한 쪽 | 대기를 확인함 |
|---|---:|---|---:|
| 두 사람의 경쟁 | 200 / 200 | 첫째 97번, 둘째 103번 | 200 / 200 |
| 같은 요청이 겹침 | 200 / 200 | 첫째 99번, 둘째 101번 | 200 / 200 |

**누가 이겨도 통과해야 해요.** 판정을 "U1이 이긴다"로 적으면 올바른 구현이 절반쯤 떨어져요. "정확히 한 명이 이긴다"로 적어요.

**정확히 말하면** 200번 통과가 "언제나 안전하다"의 증명은 아니에요. 우리가 정한 자리에서 겹쳤을 때 안전했다는 증거예요. 생각하지 못한 자리는 시험하지 않았어요. 그래서 시험과 별개로 유니크 제약 같은 **마지막 방어선**을 DB에 둬요.

> [!quote]- 기록 원본: 200번씩 돌린 결과 (PostgreSQL, MySQL)
> 들킨 횟수는 컴퓨터의 속도에 따라 달라요.
>
> ```text title="_실습/results/approval_luck.pg.txt"
> PostgreSQL 17.12
> 틀린 구현을 200번씩 시험해서 들킨 횟수
> 틀린 구현                         차례로    그냥 동시에   겹치게 만듦
> 조건 없이 UPDATE                  0         200           200
> 0행이면 바로 품절                 0         182           200
> 키를 먼저, 자전거를 나중에 읽음   0         7             200
> ```
> ```text title="_실습/results/approval_luck.mysql.txt"
> MySQL 8.4.13
> 틀린 구현을 200번씩 시험해서 들킨 횟수
> 틀린 구현                         차례로    그냥 동시에   겹치게 만듦
> 조건 없이 UPDATE                  0         194           200
> 0행이면 바로 품절                 0         196           200
> 키를 먼저, 자전거를 나중에 읽음   0         0             0
> ```
> ```text title="_실습/results/approval_repeat.pg.txt"
> PostgreSQL 17.12
> 올바른 구현을 200번씩 겹쳐 본 결과
> 시험                                        통과    A가 먼저    B가 먼저    대기를 확인함
> T3 두 사람이 같은 자전거를 경쟁             200     97          103         200
> T7 한 사람의 같은 요청 두 건이 겹침         200     99          101         200
> ```
> ```text title="_실습/results/approval_repeat.mysql.txt"
> MySQL 8.4.13
> 올바른 구현을 200번씩 겹쳐 본 결과
> 시험                                        통과    A가 먼저    B가 먼저    대기를 확인함
> T3 두 사람이 같은 자전거를 경쟁             200     98          102         200
> T7 한 사람의 같은 요청 두 건이 겹침         200     102         98          200
> ```

### 30.6 서버를 정말 죽여 봐요

![[DB-30_죽은_자리마다.svg]]

예외를 던지는 시험에서는 `catch`와 `finally`가 실행돼요. 진짜 사고에서는 그럴 틈이 없어요. 그래서 시험이 띄운 서버 프로세스를 정해 둔 자리에서 `halt`로 끝냈어요. 되돌리라는 명령을 아무도 보내지 않았는데도, 연결이 끊긴 것을 본 DB가 커밋하지 않은 일을 모두 되돌렸어요. 두 제품의 결과가 같았어요.

같은 키로 다시 보냈을 때의 답도 달라요.

| 죽은 자리 | 트랜잭션으로 묶었을 때 | 묶지 않았을 때 |
|---|---|---|
| 확보하기 전 | 201, 새로 승인 | 201, 새로 승인 |
| 확보한 뒤 | 201, 새로 승인 | **409. 이 자전거는 아무도 못 빌려요** |
| 승인을 적은 뒤 | 201, 새로 승인 | 201, 처음 승인을 다시 돌려줌 |
| 커밋한 뒤 | 201, 처음 승인을 다시 돌려줌 | 201, 처음 승인을 다시 돌려줌 |

묶지 않은 구현도 네 자리 가운데 셋에서는 멀쩡해요. **어디서 죽을지 고르지 않은 시험**이 이 오류를 놓치는 까닭이에요.

**정확히 말하면** 여기서 죽인 것은 승인 서버예요. DB 서버가 죽는 경우는 로그로 복구하는 [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]에서 따로 시험했어요. 컴퓨터의 전원이 나가는 경우는 **미확인**이에요.

> [!quote]- 기록 원본: 죽은 자리마다 남은 것 (PostgreSQL)
> ```text title="_실습/results/approval_crash.pg.txt"
> PostgreSQL 17.12
> 구현                    서버가 죽은 자리    죽은 직후               같은 키로 다시 보내면
> 올바른 구현             확보하기 전         AVAILABLE·7, 승인 0건   201 HELD, 승인 1건
> 올바른 구현             확보한 뒤           AVAILABLE·7, 승인 0건   201 HELD, 승인 1건
> 올바른 구현             승인을 적은 뒤      AVAILABLE·7, 승인 0건   201 HELD, 승인 1건
> 올바른 구현             커밋한 뒤           HELD·8, 승인 1건        201 HELD (다시 돌려줌), 승인 1건
> 트랜잭션으로 안 묶음    확보하기 전         AVAILABLE·7, 승인 0건   201 HELD, 승인 1건
> 트랜잭션으로 안 묶음    확보한 뒤           HELD·8, 승인 0건        409 BIKE_UNAVAILABLE, 승인 0건
> 트랜잭션으로 안 묶음    승인을 적은 뒤      HELD·8, 승인 1건        201 HELD (다시 돌려줌), 승인 1건
> 트랜잭션으로 안 묶음    커밋한 뒤           HELD·8, 승인 1건        201 HELD (다시 돌려줌), 승인 1건
> ```

### 30.7 운영에서는 사후 쿼리로 계속 물어요

시험은 배포하기 전에 돌고, 사후 쿼리는 배포한 뒤에 돌아요. 틀린 구현 둘이 남긴 데이터를 그대로 만들어 두고, 조회가 찾아내는지 봐요.

**SQL: 망가진 데이터 만들기**

```sql
-- [30-01] 공통 (승인 DB)
-- B17: 트랜잭션으로 묶지 않은 서버가 확보한 뒤 죽었어요
UPDATE bike SET bike_state = 'HELD', version_no = 8
WHERE tenant_id = 'A' AND bike_id = 'B17';
-- B18: 조건 없이 UPDATE해서 두 사람이 모두 승인받았어요
UPDATE bike SET bike_state = 'HELD', version_no = 9
WHERE tenant_id = 'A' AND bike_id = 'B18';
INSERT INTO approval VALUES ('A', 'AP01', 'U1', 'APPROVE', 'k1', 'B18', 8),
                            ('A', 'AP02', 'U2', 'APPROVE', 'k2', 'B18', 9);
```

**SQL: 확보됐는데 근거가 되는 승인이 없는 자전거**

```sql
-- [30-02] 공통 (승인 DB)
SELECT b.tenant_id, b.bike_id, b.version_no
FROM bike b
WHERE b.bike_state = 'HELD' AND NOT EXISTS (
    SELECT 1 FROM approval a
    WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
      AND a.held_version = b.version_no);
```

**실행 결과 30-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| tenant_id | bike_id | version_no |
|---|---|---:|
| A | B17 | 8 |

B18은 나오지 않아요. 버전 9의 승인이 있으니까요. 그래서 다른 규칙으로 하나 더 물어요. 승인마다 상태가 두 번(확보, 반납) 바뀌고, 아직 안 돌려줬으면 한 번이 모자라야 해요.

**SQL: 상태가 바뀐 횟수와 승인 횟수가 어긋난 자전거**

```sql
-- [30-03] 공통 (승인 DB)
SELECT bike_id, moved, approvals, 2 * approvals - held AS should_be
FROM (
    SELECT b.bike_id, b.version_no - 7 AS moved,
           COUNT(a.approval_id) AS approvals,
           CASE WHEN b.bike_state = 'HELD' THEN 1 ELSE 0 END AS held
    FROM bike b
    LEFT JOIN approval a ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
    GROUP BY b.tenant_id, b.bike_id, b.version_no, b.bike_state
) x
WHERE moved <> 2 * approvals - held
ORDER BY bike_id;
```

**실행 결과 30-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| bike_id | moved | approvals | should_be |
|---|---:|---:|---:|
| B17 | 1 | 0 | -1 |
| B18 | 2 | 2 | 3 |

B17의 `-1`은 승인이 없는데도 확보돼 있다는 뜻이고, B18은 세 번 바뀌었어야 할 상태가 두 번만 바뀌었어요.

**정확히 말하면** 7은 이 실습의 시작 버전이에요. 운영에서는 자전거를 등록할 때의 버전을 적어 둬야 이 셈을 할 수 있어요. 그리고 승인이 계속 들어오는 중에 두 표를 따로 읽으면 어긋나 보일 수 있으니, **한 문장으로** 읽어요.

허락 없는 지역의 승인은 이 두 조회로 볼 수 없어요. 누가 어느 지역에서 빌릴 수 있는지가 DB에 없기 때문이에요. **규칙을 물어보려면 규칙이 데이터로 있어야 해요.**

**SQL: 권한 표가 있으면 물어볼 수 있어요**

```sql
-- [30-04] 공통 (승인 DB)
CREATE TABLE rider_region (
    rider_id VARCHAR(24) NOT NULL, tenant_id VARCHAR(8) NOT NULL,
    PRIMARY KEY (rider_id, tenant_id));
INSERT INTO rider_region VALUES ('U1', 'A'), ('U2', 'A');
INSERT INTO approval VALUES ('B', 'AP03', 'U1', 'APPROVE', 'k3', 'B17', 8);

SELECT a.tenant_id, a.approval_id, a.rider_id
FROM approval a
WHERE NOT EXISTS (SELECT 1 FROM rider_region r
                  WHERE r.rider_id = a.rider_id AND r.tenant_id = a.tenant_id);
```

**실행 결과 30-04** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음 (마지막 결과만) <!--옵션 마지막-->

| tenant_id | approval_id | rider_id |
|---|---|---|
| B | AP03 | U1 |

**SQL: 처음 상태로 되돌리기**

```sql
-- [30-05] 공통 (승인 DB)
DROP TABLE rider_region;
DELETE FROM approval;
UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7;
```

### 30.8 실무로 넓히기

| 할 일 | 방법 | 놓치면 |
|---|---|---|
| **운영과 같은 제품으로 시험하기** | 시험마다 같은 버전의 컨테이너를 띄워요 | 메모리 DB에서는 통과하고 운영에서만 틀려요 |
| **응답을 로그로 남기기** | 요청 번호, 멱등 키, 승인 번호, 상태 코드, 다시 돌려준 것인지 | "저는 못 받았는데요"에 답할 수 없어요 |
| **사후 쿼리를 정해진 때에 돌리기** | 5분마다 돌리고, 한 줄이라도 나오면 알려요 | 손님의 전화로 알게 돼요 |
| **비율 보기** | 409의 비율, 다시 돌려준 201의 비율, 재시도 한도를 넘긴 503 | 앱이 재전송을 쏟아내는 것을 모르고 지나쳐요 |
| **시험을 코드처럼 고치기** | 사고가 나면 그 사고를 재현하는 시험부터 더해요 | 같은 사고가 돌아와요 |

### 30.9 직접 해 보기

**과제 1. 유니크 제약 빼기.** 올바른 프로그램은 그대로 두고 `approval`의 멱등 키 유니크만 지우면, 열한 개의 시험 가운데 무엇이 떨어질까요? `(지역, 자전거, 승인 당시 버전)` 유니크를 지우면요? 먼저 적고 `./lab.sh java ApprovalLab pg constraints`로 확인하세요.

**과제 2. 재시도를 멈추는지 보기.** 확보하려는 순간마다 다른 사람이 빌렸다가 반납하면, 읽은 버전이 늘 옛것이 돼요. 이 상황을 만드는 시험을 설계하고, 통과 기준을 응답과 기록으로 나눠 적어 보세요.

**과제 3. 증거 문장 고치기.** 동료가 "동시에 두 번 눌러 봤는데 한 번만 승인됐어요. 안전해요"라고 적었어요. 이 장의 세 가지 증거로 다시 써 보세요.

> [!success]- 해설 보기
> **유니크 제약 빼기.** 멱등 키 유니크를 빼면 **같은 키로 다른 자전거 둘이 겹치는 시험 하나만** 떨어져요. 처음 승인부터 같은 요청의 겹침까지, 기본 시험 일곱 개는 모두 통과해요. 다른 경쟁은 자전거 줄에서 먼저 만나지만, 자전거가 다르면 만날 곳이 유니크뿐이거든요. 이 시험이 없었다면 제약이 사라져도 몰랐을 거예요.
>
> 승인 당시 버전의 유니크는 빼도 **아무 시험도 떨어지지 않아요.** 올바른 프로그램은 이 제약에 걸릴 일이 없으니까요. 필요 없다는 뜻이 아니라, **다른 프로그램이 틀렸을 때**를 위한 방어선이에요. 제약이 있는지는 따로 확인해요. 같은 버전의 승인을 직접 두 번 넣어 보고, 거절되는지 보면 돼요.
>
> ```text title="_실습/results/approval_constraints.pg.txt"
> PostgreSQL 17.12
> 뺀 유니크 제약                                T1    T2    T3    T4    T5    T6    T7    X1    X2    X3    X4
> tenant_id,rider_id,operation_name,idem_key    .     .     .     .     .     .     .     .     실패  .     .
> tenant_id,bike_id,held_version                .     .     .     .     .     .     .     .     .     .     .
> ```
>
> **재시도를 멈추는지 보기.** 응답은 503이고 시도는 정확히 3번이어야 해요. 기록은 승인 0건이고 자전거는 `AVAILABLE`이어야 해요. 버전이 7에서 13이 된 것은 끼어든 사람이 세 번 빌렸다가 반납한 자국이에요.
>
> ```java title="_실습/java/ApprovalLab.java#limit"
> static void limit() throws Exception {
>     reset(); events.clear(); t0 = System.nanoTime();
>     int[] tries = {0};
>     hook = (w, point, attempt) -> {
>         if (point != Point.BEFORE_HOLD) return;
>         tries[0]++;
>         ddl("UPDATE bike SET version_no = version_no + 2 WHERE tenant_id = 'A' AND bike_id = 'B17'");
>     };
>     Response r = send(new ApprovalService(), "U1", req("U1", "k1", "B17"));
>     hook = (w, p, n) -> {};
>     print("시도 " + tries[0] + "번, 응답 " + r + ", 승인 " + approvals("A") + "건, B17 " + bike("A", "B17"));
> }
> ```
> ```text title="_실습/results/approval_limit.pg.txt"
> PostgreSQL 17.12
> 시도 3번, 응답 503 TRY_AGAIN, 승인 0건, B17 AVAILABLE·13
> ```
>
> **증거 문장 고치기.** 이렇게 쓸 수 있어요. "두 요청이 모두 '빌릴 수 있음'을 읽은 뒤에 출발시켰고, 200번 모두 한쪽이 잠금을 기다린 것을 확인했습니다. 응답은 매번 201 하나와 409 하나였고, 승인은 1건, 버전은 8이었습니다. 조건을 뺀 구현을 넣으면 같은 시험이 200번 모두 떨어집니다. PostgreSQL 17.12, READ COMMITTED에서 확인했습니다."

### 30.10 복습하고 넘어가기

**핵심 세 문장**

1. 한 번만 승인됐다는 증거는 응답, 기록, 겹쳤다는 시간표가 서로 맞을 때 생겨요.
2. 틀린 구현을 넣어 떨어지는 것을 봐야 시험을 믿을 수 있어요.
3. 배포한 뒤에는 사후 쿼리와 응답 로그가 시험을 이어받아요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "승인이 1건이면 성공이다" | 손님에게 409를 줬다면 실패예요. 기록만 보면 여덟 가운데 다섯을 놓쳤어요 |
| "동시에 여러 번 눌러 봤으니 안전하다" | 틈이 좁은 오류는 200번 가운데 7번만 들켰어요 |
| "가끔 실패하는 시험은 다시 돌리면 된다" | 그 가끔이 진짜 오류일 수 있어요. 겹침을 만들어 늘 실패하게 바꿔요 |
| "예외 처리를 했으니 서버가 죽어도 된다" | 죽은 서버는 예외 처리를 실행하지 못해요. 트랜잭션이 지켜 줘요 |
| "제약은 프로그램이 맞으면 필요 없다" | 다른 프로그램이나 사람이 틀렸을 때 막아 줘요 |

**면접 질문.** "중복 승인이 없다는 것을 어떻게 증명하겠어요?" 이어지는 질문: "그 시험이 우연히 통과한 것이 아니라는 것은 어떻게 알죠?" 모범 답변은 [[DB_면접_문제집#면접 30. 중복 승인이 없다는 것을 어떻게 증명하겠어요?|면접 30]]에 있어요.

**근거.** 이 장의 결과는 모두 직접 실행한 것이에요. 오류의 이름은 PostgreSQL 17 [Error Codes](https://www.postgresql.org/docs/17/errcodes-appendix.html)와 MySQL Connector/J [Mapping MySQL Error Numbers to JDBC SQLState Codes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-error-sqlstates.html), 두 조회가 다른 순간을 보는 까닭은 PostgreSQL 17 [Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)과 MySQL 8.4 [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html)로 확인했어요. 프로세스를 바로 끝내는 `halt`가 종료 작업을 건너뛴다는 것은 Java 17 [Runtime](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Runtime.html)의 `halt` 설명에 있어요. 실습은 Java 21로 돌렸어요.

**다음 장으로.** 이제 숫자가 맞는지, 빠른지, 한 번만 일어났는지를 증거로 말할 수 있어요. 마지막은 셋이 **한꺼번에** 신고되는 날이에요. [[#31장. 느린 API와 틀린 통계가 동시에 신고됐다면?|31장]]에서 처음의 세 숫자로 돌아가요.

---

## 31장. 느린 API와 틀린 통계가 동시에 신고됐다면?

**둘을 한 원인으로 묶지 말고 나눠서 조사해요. 틀린 숫자는 조용할 때도 틀리고, 느린 화면은 읽는 양을 보면 드러나요.**

![[DB-31_배포_하나_원인_둘.svg]]

- 먼저 **피해가 커지는 것을 멈추고**, 그다음에 원인을 찾아요.
- "조용할 때 혼자 돌려도 그래요?"라는 질문 하나로 **정확성과 성능을 나눠요.**
- 고친 뒤에는 같은 사고를 잡는 **시험과 지표**를 남겨요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | 조인으로 줄이 늘어나는 일([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]), 함수로 감싼 열([[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?\|17장]]), 실행 계획([[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]]), 검산([[#28장. 통계 화면의 숫자를 신뢰할 수 있을까?\|28장]]), 다시 재는 방법([[#29장. 인덱스 하나를 운영에 추가해도 될까?\|29장]]) |
| 끝나면 할 수 있는 일 | 신고 두 개를 나눠 조사하고, 한 장의 사고 보고서로 남겨요 |
| 새로 나오는 말 | 임시 완화, 근본 수정, 회귀 시험 |
| 실습 | `tools/incident_lab.py`. 대여 여덟 건과 대여 100,000건 |

사고의 줄거리, 시각, 신고 문장은 **지어낸 것**이에요. 원 단위의 금액과 밀리초는 그 사고를 실습 DB에 재현해서 **직접 잰 값**이에요.

### 31.1 신고를 사실과 추측으로 나눠 적어요

![[DB-31_신고가_온_시간.svg]]

> [!example] 5월 19일 아침에 온 신고
> **09:05, 정산 담당자.** "어제 A 지역 청구액이 3,500원으로 나와요. 어제 저녁에 손으로 더했을 때는 2,500원이었어요."
>
> **09:10, 대여소 직원.** "가람역의 2월 첫 주 기록 화면이 너무 느려요. DB가 아픈 것 같아요."
>
> **개발팀 대화방.** "DB가 느려서 통계도 잘못 나온 거 아니에요? 재시작할까요?"

그럴듯한 이야기일수록 먼저 나눠 적어요.

| 말 | 사실인가 | 확인하려면 |
|---|---|---|
| 청구액이 3,500원으로 나온다 | 사실. 화면에 보여요 | |
| 2,500원이 맞다 | 추측. 손으로 더한 값이에요 | 원천에서 다시 세요 |
| 화면이 느리다 | 사실. 하지만 얼마나인지 몰라요 | 조회를 재요 |
| DB가 아프다, 그래서 통계도 틀렸다 | 추측 둘이 붙어 있어요 | 조용할 때 다시 돌려요 |
| 08:30에 배포했다 | 사실. 배포 기록에 있어요 | |

재시작은 아직 하지 않아요. 무엇이 문제인지 모르는 채로 증거(지금 도는 문장, 잠금, 메모리의 상태)만 지우게 돼요.

### 31.2 조용할 때도 틀린지 물어요

![[DB-31_나누는_질문.svg]]

**틀린 답은 바쁜 정도와 상관없어요.** 커밋된 같은 데이터에 같은 SQL을 보내면, 오래 걸릴 뿐 답은 같아요. 그래서 "느려서 틀렸다"는 말이 성립하려면 **시간 초과 뒤에 반쪽 결과를 쓰는 코드**처럼 둘을 잇는 고리를 따로 보여 줘야 해요.

신고 둘의 가설을 같은 방법으로 하나씩 지웠어요.

| 가설 | 확인한 것 | 결과 |
|---|---|---|
| DB가 바빠서 통계가 틀렸다 | 혼자 쓸 때와 16명이 쓸 때 50번씩 셈 | 늘 3,500원. **아니에요** |
| 통계 배치가 화면을 느리게 했다 | 배치 없이 화면 조회만 실행 | 그래도 21.9ms. **아니에요** |
| 데이터가 늘어서 느려졌다 | 같은 데이터에 배포 전 SQL을 실행 | 1.1ms. **아니에요** |
| 배포가 바꿨다 | 배포 전과 뒤의 SQL을 나란히 실행 | 둘 다 배포한 SQL에서만 나와요. **맞아요** |

**어느 가설부터 볼까요?** 시각이 맞고, 확인이 싸고, 맞았을 때 되돌리기 쉬운 것부터예요. 이 사고에서는 배포가 그랬어요. 배포가 언제나 범인이라는 뜻은 아니에요.

**정확히 말하면** 동시에 일어난 일이 정말 답을 바꾸는 경우도 있어요. 집계하는 도중에 결제가 들어오면 두 문장이 다른 순간을 봐요([[#28장. 통계 화면의 숫자를 신뢰할 수 있을까?|28장]]). 그때는 다시 돌릴 때마다 값이 **달라져요.** 이번에는 늘 똑같이 3,500원이라 그 경우가 아니에요.

> [!quote]- 기록 원본: 통계 네 판과 화면 조회 세 판 (MySQL)
> 함께 쓰는 사람은 같은 컴퓨터의 Python 프로그램이 흉내 냈어요. 이 프로그램이 기다린 시간도 섞여 있어서, 배포 전과 뒤를 견주는 데만 써요.
>
> ```text title="_실습/results/incident_numbers.mysql.txt"
> MySQL 8.4.13
> 
> 통계의 판            한가할 때     바쁠 때   바쁠 때는 느린 화면 조회를 16명이 보내는 동안 50번 센 값
> 배포 전                   2500        2500
> 배포한 것                 3500        3500
> 급히 고친 것              1500        1500
> 제대로 고친 것            2500        2500
> ```
> ```text title="_실습/results/incident_load.mysql.txt"
> MySQL 8.4.13
> 
> 1초씩 6번 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)
> 동시에 쓰는 사람  화면 조회의 판        중앙값       p95    1초에 처리
> 1명               배포 전                  1.1       1.9         797번
> 1명               배포한 것               21.9      32.4          43번
> 1명               고친 것                  1.2       2.0         771번
> 16명              배포 전                  5.3      13.9       2,499번
> 16명              배포한 것               88.6     145.2         178번
> 16명              고친 것                  5.5      13.3       2,563번
> ```

> [!quote]- 기록 원본: 같은 실험 (PostgreSQL)
> ```text title="_실습/results/incident_numbers.pg.txt"
> PostgreSQL 17.12
> 
> 통계의 판            한가할 때     바쁠 때   바쁠 때는 느린 화면 조회를 16명이 보내는 동안 50번 센 값
> 배포 전                   2500        2500
> 배포한 것                 3500        3500
> 급히 고친 것              1500        1500
> 제대로 고친 것            2500        2500
> ```
> ```text title="_실습/results/incident_load.pg.txt"
> PostgreSQL 17.12
> 
> 1초씩 6번 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)
> 동시에 쓰는 사람  화면 조회의 판        중앙값       p95    1초에 처리
> 1명               배포 전                  0.3       0.7       2,702번
> 1명               배포한 것                4.4       7.3         210번
> 1명               고친 것                  0.3       0.7       2,560번
> 16명              배포 전                  3.8       9.0       3,694번
> 16명              배포한 것               18.6      40.5         769번
> 16명              고친 것                  3.7       8.5       3,873번
> ```

### 31.3 원인을 찾기 전에 피해부터 멈춰요

둘 가운데 **틀린 통계를 먼저** 막아요. 느린 화면은 기다리면 답이 나오지만, 틀린 숫자는 정산과 보고서로 퍼져서 나중에 거둬들이기 어려워요.

| 시각 | 임시 완화 | 까닭 | 되돌리는 방법 |
|---|---|---|---|
| 09:12 | 통계 화면에 "확인 중"을 띄우고 숫자를 가려요 | 틀린 숫자보다 빈칸이 나아요 | 가림을 풀어요 |
| 09:12 | 정산 담당자에게 3,500원을 쓰지 말라고 알려요 | 이미 가져간 숫자는 화면을 고쳐도 안 바뀌어요 | 확정 값을 다시 보내요 |
| 09:20 | 08:30 배포를 되돌려요 | 화면이 빨라지고, 새로 세는 통계도 맞아져요 | 고친 뒤 다시 배포해요 |

되돌리기 전에 하나를 확인해요. **배포가 표의 모양도 바꿨나요?** 바꿨다면 옛 코드가 새 표에서 돌아가는지부터 봐요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?|24장]]). 이번 배포는 SQL만 바꿨어요.

#### 급히 고치다가 숫자가 한 번 더 틀렸어요

누군가 "줄이 겹친 것 같으니 `DISTINCT`를 넣자"고 했다면 화면은 **1,500원**이 됐을 거예요. 3,500원이 사라졌으니 고친 것처럼 보여요. 임시 완화는 **전에 맞았던 상태로 돌아가는 것**이지, 새 코드를 급히 넣는 것이 아니에요.

### 31.4 통계의 원인: 한 줄의 뜻이 바뀌었어요

![[DB-31_두_줄이_된_요금.svg]]

배포한 SQL은 통계 옆에 결제액을 보여 주려고 결제 표를 붙였어요. 합계가 이상할 때는 합계를 들여다보지 말고 **대여마다 몇 줄이 됐는지** 세요.

**SQL: 신고된 3,500원 다시 만들기**

```sql
-- [31-01] 공통
SELECT r.station_id, SUM(r.fee_krw) AS billed_krw
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.station_id
ORDER BY r.station_id;
```

**실행 결과 31-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | billed_krw |
|---|---:|
| S1 | 3000 |
| S2 | 500 |

**SQL: 두 줄이 된 대여 찾기**

```sql
-- [31-02] 공통
SELECT r.rental_id, COUNT(*) AS lines_in_join, MAX(r.fee_krw) AS fee_krw
FROM rental r
LEFT JOIN payment_attempt p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.tenant_id, r.rental_id
HAVING COUNT(*) > 1;
```

**실행 결과 31-02** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| rental_id | lines_in_join | fee_krw |
|---|---:|---:|
| R02 | 2 | 1000 |

늘어난 줄 하나가 1,000원이고, 3,500원과 2,500원의 차이도 1,000원이에요. **차이를 끝까지 설명할 수 있을 때** 원인을 찾았다고 말해요.

**SQL: 근본 수정. 결제를 대여마다 한 줄로 묶은 다음에 붙여요**

```sql
-- [31-03] 공통
SELECT r.station_id, SUM(r.fee_krw) AS billed_krw,
       COALESCE(SUM(p.paid_krw), 0) AS paid_krw
FROM rental r
LEFT JOIN (
    SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw
    FROM payment_attempt WHERE pay_state = 'CAPTURED'
    GROUP BY tenant_id, rental_id
) p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
WHERE r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
GROUP BY r.station_id
ORDER BY r.station_id;
```

**실행 결과 31-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| station_id | billed_krw | paid_krw |
|---|---:|---:|
| S1 | 2000 | 2000 |
| S2 | 500 | 200 |

### 31.5 화면의 원인: 날짜 열을 함수로 감쌌어요

![[DB-31_감싼_날짜.svg]]

인덱스에는 UTC 시각이 순서대로 놓여 있어요. 9시간을 더하고 날짜로 자른 값은 인덱스에 없어서, 줄마다 계산해 봐야 알아요. 가장 최근인 4월 10일부터 거꾸로 걸으며 2월 7일이 나올 때까지 모두 계산했어요. 고친 조건은 **열을 그대로 두고 날짜의 양 끝을 9시간 앞으로** 옮겼어요. 두 SQL의 20줄은 똑같아요.

**SQL: 계획에서 날짜가 쓰였는지 보기 (MySQL)**

```sql
-- [31-04] MySQL (성능 DB) (변동)
CREATE INDEX idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND DATE(started_utc + INTERVAL 9 HOUR)
      BETWEEN '2026-02-01' AND '2026-02-07'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;

EXPLAIN SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc >= '2026-01-31 15:00:00'
  AND started_utc < '2026-02-07 15:00:00'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;
```

**실행 결과 31-04** · MySQL 8.4.13에서 직접 실행 (일부 열만) <!--옵션 열=type,key,key_len,rows,Extra-->

| type | key | key_len | rows | Extra |
|---|---|---|---:|---|
| range | idx_a | 110 | 50060 | Using index condition; Backward index scan |

| type | key | key_len | rows | Extra |
|---|---|---|---:|---|
| range | idx_a | 114 | 3024 | Using index condition; Backward index scan |

두 계획 모두 `idx_a`를 써요. 그래서 "인덱스를 타니까 괜찮다"고 지나치기 쉬워요. 다른 곳은 `key_len`과 `rows`예요. **`key_len`은 인덱스를 앞에서부터 몇 바이트까지 써서 좁혔는지**예요. 늘어난 4바이트가 시각 열이에요.

**SQL: 계획에서 날짜가 쓰였는지 보기 (PostgreSQL)**

```sql
-- [31-05] PostgreSQL (성능 DB)
CREATE INDEX idx_a
    ON rental (tenant_id, station_id, ride_state, started_utc, rental_id);
ANALYZE rental;

EXPLAIN (COSTS OFF) SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND (started_utc + INTERVAL '9 hours')::date
      BETWEEN '2026-02-01' AND '2026-02-07'
ORDER BY started_utc DESC, rental_id DESC LIMIT 20;
```

**실행 결과 31-05** · PostgreSQL 17.12에서 직접 실행

```text
Limit
  ->  Index Scan Backward using idx_a on rental
        Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
        Filter: ((((started_utc + '09:00:00'::interval))::date >= '2026-02-01'::date) AND (((started_utc + '09:00:00'::interval))::date <= '2026-02-07'::date))
```

PostgreSQL은 자리로 알려 줘요. 날짜가 `Index Cond`에 있으면 좁히는 데 쓴 것이고, `Filter`에 있으면 **읽고 나서 버린** 거예요.

> [!quote]- 기록 원본: 화면 조회 세 판의 답과 계획 (MySQL, PostgreSQL)
> ```text title="_실습/results/incident_reads.mysql.txt"
> MySQL 8.4.13
> 
> 화면 조회의 판         살펴본 줄           고른 인덱스       첫 줄        끝줄            답
> 배포 전                       20                 idx_a     R037759     R037738          같음
> 배포한 것                 26,804                 idx_a     R037759     R037738          같음
> 고친 것                       20                 idx_a     R037759     R037738          같음
> 
> ■ 배포한 것
>   -> Limit: 20 row(s)  (cost=501860 rows=20) (actual time=21.1..21.1 rows=20 loops=1)
>       -> Index range scan on rental using idx_a over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (cast((rental.started_utc + interval 9 hour) as date) between '2026-02-01' and '2026-02-07'))  (cost=501860 rows=50035) (actual time=21.1..21.1 rows=20 loops=1)
> 
> ■ 고친 것
>   -> Limit: 20 row(s)  (cost=1361 rows=20) (actual time=1.22..1.24 rows=20 loops=1)
>       -> Index range scan on rental using idx_a over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-01-31 15:00:00' <= started_utc < '2026-02-07 15:00:00') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-01-31 15:00:00') and (rental.started_utc < TIMESTAMP'2026-02-07 15:00:00'))  (cost=1361 rows=3024) (actual time=1.21..1.23 rows=20 loops=1)
> ```
>
> **PostgreSQL**
> ```text title="_실습/results/incident_reads.pg.txt"
> PostgreSQL 17.12
> 
> 화면 조회의 판       만진 페이지           고른 인덱스       첫 줄        끝줄            답
> 배포 전                        4                 idx_a     R037759     R037738          같음
> 배포한 것                    824                 idx_a     R037759     R037738          같음
> 고친 것                        4                 idx_a     R037759     R037738          같음
> 
> ■ 배포한 것
>   Limit  (cost=0.42..509.05 rows=20 width=20) (actual time=4.394..4.399 rows=20 loops=1)
>     Buffers: shared hit=824
>     ->  Index Scan Backward using idx_a on rental  (cost=0.42..5519.05 rows=217 width=20) (actual time=4.393..4.397 rows=20 loops=1)
>           Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>           Filter: ((((started_utc + '09:00:00'::interval))::date >= '2026-02-01'::date) AND (((started_utc + '09:00:00'::interval))::date <= '2026-02-07'::date))
>           Rows Removed by Filter: 26784
>           Buffers: shared hit=824
>   Planning Time: 0.051 ms
>   Execution Time: 4.410 ms
> 
> ■ 고친 것
>   Limit  (cost=0.42..19.77 rows=20 width=20) (actual time=0.061..0.068 rows=20 loops=1)
>     Buffers: shared hit=4
>     ->  Index Scan Backward using idx_a on rental  (cost=0.42..2894.16 rows=2990 width=20) (actual time=0.060..0.065 rows=20 loops=1)
>           Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (started_utc >= '2026-01-31 15:00:00'::timestamp without time zone) AND (started_utc < '2026-02-07 15:00:00'::timestamp without time zone))
>           Buffers: shared hit=4
>   Planning Time: 0.072 ms
>   Execution Time: 0.079 ms
> ```

### 31.6 코드를 되돌려도 적힌 숫자는 그대로예요

![[DB-31_적힌_숫자는_남아요.svg]]

화면은 배포를 되돌린 순간 빨라졌어요. 통계는 그렇지 않아요. 09:00의 배치가 틀린 값을 **표에 적어 뒀기** 때문이에요. 사고에서 데이터가 바뀌었다면 코드와 데이터를 따로 고쳐요.

**SQL: 틀린 줄을 지우지 않고 새로 센 줄을 더해요**

```sql
-- [31-06] 공통
CREATE TABLE daily_total (
    tenant_id VARCHAR(8) NOT NULL, kst_date DATE NOT NULL,
    as_of_kst TIMESTAMP(0) NOT NULL, billed_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, kst_date, as_of_kst));
INSERT INTO daily_total VALUES
    ('A', '2026-05-18', '2026-05-19 09:00:00', 3500);  -- 배포한 배치
INSERT INTO daily_total VALUES
    ('A', '2026-05-18', '2026-05-19 10:00:00', 2500);  -- 다시 센 값

SELECT billed_krw, as_of_kst FROM daily_total            -- 화면이 읽는 줄
WHERE tenant_id = 'A' AND kst_date = '2026-05-18'
ORDER BY as_of_kst DESC LIMIT 1;

DROP TABLE daily_total;
```

**실행 결과 31-06** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| billed_krw | as_of_kst |
|---:|---|
| 2500 | 2026-05-19 10:00:00 |

옛 줄을 남겨 두면 "09시부터 10시 사이에 3,500원을 본 사람이 누구인지" 나중에 찾을 수 있어요. 배포가 살아 있던 동안 **다시 계산된 다른 날짜**도 같은 방법으로 찾아서 고쳐요.

### 31.7 같은 사고를 잡는 시험을 남겨요

![[DB-31_시험_데이터.svg]]

배포한 SQL에도 시험이 있었을 거예요. 그런데 시험 데이터의 모든 대여가 **결제 한 번, 서로 다른 요금**이었다면 틀린 SQL이 정답을 내요. 시험을 믿게 하는 것은 시험의 개수가 아니라 **까다로운 줄**이에요.

| 고친 것 | 회귀 시험 | 판정 |
|---|---|---|
| 통계 | 나눠 낸 대여, 요금이 같은 대여, 결제가 없는 대여를 모두 넣고 셈 | 2,500원이고, 다른 길로 센 값과 차이가 0 |
| 화면 | 배포 전과 뒤의 20줄을 견줌. 9시간 경계의 앞뒤 1초를 넣음 | 열과 순서까지 같음 |
| 화면의 속도 | 계획에서 날짜가 범위 조건으로 쓰였는지 봄 | MySQL은 `key_len`, PostgreSQL은 `Index Cond` |

**회귀 시험**(regression test)은 한 번 고친 문제가 돌아오지 않는지 지키는 시험이에요. 속도의 시험은 밀리초로 판정하지 않아요. 시험 서버가 바쁘면 이유 없이 떨어지고, 그러면 아무도 믿지 않게 돼요.

> [!quote]- 기록 원본: 시험 데이터에서 줄을 빼 본 결과
> ```text title="_실습/results/incident_fixtures.mysql.txt"
> MySQL 8.4.13
> 
> 시험 데이터                           정답         배포한 것      급히 고친 것
> 다 있음                               2500         3500 잡음         1500 잡음
> 두 번 나눠 낸 대여(R02) 없음          1500      1500 못 잡음      1500 못 잡음
> 요금이 같은 대여(R03) 없음            1500         2500 잡음      1500 못 잡음
> 둘 다 없음                             500       500 못 잡음       500 못 잡음
> ```

### 31.8 다음에는 신고보다 먼저 알아요

![[DB-31_안_보이는_줄.svg]]

MySQL은 어떤 모양의 문장이 몇 번, 얼마나 걸렸는지 스스로 적어 둬요. 여기서 "많이 읽은 문장"부터 찾으면 이번 조회를 **놓쳐요.** 인덱스 안에서 걸러 낸 26,784줄을 `rows_examined`가 세지 않거든요. 느린 쿼리 로그의 `Rows_examined`를 볼 때도 조심해요. 시간의 합이 큰 문장부터 봐요.

| 지표 | 이 사고였다면 | 알림의 예 |
|---|---|---|
| 통계의 검산 차이 | 09:00에 1,000원 | 0원이 아니면 화면에 올리지 않음 |
| 통계의 기준 시각 | 정상 | 정해진 때보다 한 시간 늦으면 |
| 화면 조회의 p95 | 1.9ms가 32.4ms로 | 지난주 같은 시간의 3배를 넘으면 |
| 문장별 시간의 합 | 새 문장이 갑자기 1등 | 배포 뒤 30분 동안 전과 견줌 |
| 잠금 대기, 연결 수 | 정상 | 원인을 **지우는** 데 써요 |

**정확히 말하면** 알림의 기준은 예예요. 우리 서비스의 약속과 평소의 흔들림을 보고 정해요. PostgreSQL에서 같은 기록을 보려면 `pg_stat_statements` 확장을 켜야 해요. 이 실습에서는 켜지 않아서 PostgreSQL의 값은 **미측정**이에요.

> [!quote]- 기록 원본: MySQL이 적어 둔 문장별 기록
> ```text title="_실습/results/incident_digest.mysql.txt"
> MySQL 8.4.13
> 
>   호출   평균 ms    p95 ms   rows_examined   날짜 조건
>    100      21.1      22.9              20   DATE ( `started_utc` + INTERVAL ? SQL_TSI_HOUR ) BETWEEN ? AND ?
>    200       0.9       1.3              20   `started_utc` >= ? AND `started_utc` < ?
> ```

### 31.9 한 장의 사고 보고서로 마쳐요

> [!example] 사고 보고서: 5월 19일 통계 오류와 화면 지연 (가상)
>
> **요약.** 08:30 배포의 SQL 두 곳이 잘못됐어요. A 지역의 18일 청구액이 2,500원이 아니라 3,500원으로 나갔고, 대여소 기록 화면이 약 20배 느려졌어요. 두 문제의 원인은 서로 달라요.
>
> **영향.** 틀린 청구액은 09:00부터 09:12까지 보였고, 정산 담당자 한 명이 봤어요. 느린 화면은 08:30부터 09:20까지였어요. 대여 승인과 결제에는 영향이 없었어요.
>
> | 시각 | 있었던 일 |
> |---|---|
> | 08:30 | 배포 |
> | 09:00 | 통계 배치가 3,500원을 적음 |
> | 09:05, 09:10 | 통계 신고, 화면 신고 |
> | 09:12 | 통계 화면을 가림 |
> | 09:20 | 배포를 되돌림. 화면이 정상으로 돌아옴 |
> | 10:00 | 고친 SQL로 다시 세어 2,500원을 적고 화면을 염 |
>
> | | 통계 (정확성) | 화면 (성능) |
> |---|---|---|
> | **증거** | 혼자 돌려도 3,500원. R02가 두 줄 | 혼자 돌려도 21.9ms. 26,804줄을 살펴봄 |
> | **근본 원인** | 결제를 묶지 않고 붙임 | 날짜 열을 함수로 감쌈 |
> | **근본 수정** | 결제를 대여마다 한 줄로 묶은 뒤 붙임 | 열은 그대로 두고 날짜의 양 끝을 옮김 |
> | **왜 못 잡았나** | 시험 데이터에 나눠 낸 대여가 없었음 | 계획을 보는 시험이 없었음 |
> | **남긴 시험** | 까다로운 대여 세 건, 검산 차이 0 | 계획에서 날짜를 범위로 쓰는지 |
>
> **확인하지 못한 것.** 09:00부터 09:12 사이에 화면을 저장해 둔 다른 사람이 있는지 몰라요. 화면 접속 기록으로 확인할 거예요.
>
> **할 일.** 검산을 통과해야 화면에 올리기(담당과 날짜), 배포 뒤 30분 비교(담당과 날짜).

> [!note]- 빈 양식
> | 칸 | 스스로 물을 것 |
> |---|---|
> | 요약 | 무슨 일이 누구에게 얼마나 있었나요? 두세 문장이면 돼요 |
> | 영향 | 언제부터 언제까지, 누가, 돈이나 데이터가 바뀌었나요? |
> | 시간표 | 처음 잘못된 때와 알아챈 때 사이가 얼마나 비었나요? |
> | 증거 | 다른 사람이 똑같이 다시 볼 수 있나요? |
> | 근본 원인 | 이것이 없었다면 일어나지 않았나요? 차이를 끝까지 설명하나요? |
> | 임시 완화와 근본 수정 | 완화를 언제 걷어 내나요? 이미 적힌 데이터도 고쳤나요? |
> | 왜 못 잡았나 | 시험, 검토, 지표 가운데 무엇이 통과시켰나요? |
> | 확인하지 못한 것 | 무엇을 모르고, 어떻게 알아낼 건가요? |
> | 할 일 | 담당과 날짜가 있고, 끝났는지 확인할 수 있나요? |

사람의 이름 대신 **무엇이 이 실수를 통과시켰는지**를 적어요. "다음에는 조심하기"는 할 일이 아니에요. 시험, 지표, 절차처럼 확인할 수 있는 것만 적어요.

### 31.10 처음의 세 숫자로 돌아가요

![[DB-31_세_숫자.svg]]

이 교재는 "대여 네 건을 합치면 2,500원인데 왜 3,500원과 1,500원이 나왔을까요?"로 시작했어요([[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?|00장]]). 이제 **SQL이라는 말 없이** 친구에게 설명해 보세요. 표도, 화면도 없이 말로만요. 설명을 마쳤다면 펼쳐 보세요.

> [!success]- 설명의 예와, 들어 있어야 할 것
> "자전거를 네 번 빌렸고 영수증 요금은 1,000원, 1,000원, 500원, 0원이야. 더하면 2,500원이지.
>
> 그런데 첫 번째 사람이 1,000원을 카드 두 장으로 나눠 냈어. 카드 전표마다 '요금 1,000원짜리 대여'라고 옮겨 적었더니 그 대여가 두 줄이 됐고, 요금도 두 번 더해져서 3,500원이 됐어.
>
> 똑같은 금액이 여러 번 보이니까 같은 숫자를 하나만 남겼대. 그랬더니 두 번째 사람의 1,000원까지 지워져서 1,500원이 됐어. 두 사람은 우연히 요금이 같았을 뿐인데.
>
> 처음부터 **'대여 한 건에 한 줄'로** 적었으면 됐어. 전표는 대여마다 먼저 합치고."
>
> | 들어 있어야 할 것 | 까닭 |
> |---|---|
> | 한 줄이 무엇인지 | 세 숫자의 차이가 모두 여기서 나와요 |
> | 어느 대여가 두 줄이 됐는지 | "중복됐다"만으로는 고칠 수 없어요 |
> | 같은 금액과 같은 대여는 다르다는 것 | 1,500원의 까닭이에요 |
> | 어떻게 해야 했는지 | 원인을 알면 고치는 방법이 따라와요 |

### 31.11 직접 해 보기

**과제 1. 숫자만 같은 원인 가려내기.** 다음 날 청구액이 **2,200원**으로 나왔어요. 동료는 "18일의 결제액이 2,200원이니, 청구액 자리에 결제액을 쓴 거예요"라고 해요. 다른 원인도 똑같이 2,200원을 만들 수 있을까요? 있다면 둘을 어떻게 가려낼까요?

**과제 2. 임시 완화 고르기.** 통계는 맞는데 화면이 느리고, 이번 배포가 표에 새 열을 더해서 바로 되돌릴 수 없어요. 임시 완화를 두 가지 적고, 각각 무엇을 잃는지 적어 보세요.

**과제 3. 내 사고 보고서.** 최근에 겪은 오류 하나를 이 장의 표로 옮겨 보세요. "확인하지 못한 것" 칸을 비우지 말고요.

> [!success]- 해설 보기
> **숫자만 같은 원인 가려내기.** 있어요. 하루를 **UTC 날짜로 자르면** 정확히 2,200원이 나와요. 18일 0시에 빌린 R02가 빠지고, 19일 0시에 빌린 R07의 700원이 들어오거든요. 합계가 같으면 합계로는 못 가려내요. **어느 대여를 셌는지** 번호를 늘어놓고 봐요.
>
> **SQL: 같은 2,200원, 다른 대여**
>
> ```sql
> -- [31-07] 공통
> SELECT rental_id, fee_krw
> FROM rental
> WHERE tenant_id = 'A' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-05-18 00:00:00'
>   AND started_utc <  '2026-05-19 00:00:00'
> ORDER BY rental_id;
> ```
>
> **실행 결과 31-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | fee_krw |
> |---|---:|
> | R03 | 1000 |
> | R04 | 500 |
> | R05 | 0 |
> | R07 | 700 |
>
> R07이 있으면 날짜의 경계가 원인이고, R02가 있고 금액이 결제액이면 열을 잘못 고른 거예요. 숫자가 맞아떨어진다는 것은 가설이 **가능하다**는 뜻이지, 맞다는 뜻이 아니에요.
>
> **임시 완화 고르기.** 예를 들어 이런 것들이에요.
>
> | 임시 완화 | 잃는 것 |
> |---|---|
> | 화면 조회의 SQL만 옛것으로 바꿔 다시 배포 | 한국 날짜 표시가 잠시 사라져요. 어느 기준인지 화면에 적어요 |
> | 기록 화면의 기간을 최근 7일로 줄임 | 오래된 기록을 잠시 못 봐요 |
> | 결과를 1분 동안 저장해 두고 돌려줌 | 1분 전의 값이 보여요. 승인처럼 지금 값이 필요한 곳에는 쓰면 안 돼요 |
>
> 인덱스를 급히 더하는 것은 권하지 않아요. 원인이 함수로 감싼 열이라 **같은 열의 인덱스를 더해도 그대로 느리고**, 저장만 무거워져요.
>
> **내 사고 보고서.** 스스로 확인할 것은 세 가지예요. 사실과 추측이 나뉘어 있나요? 차이(시간, 금액, 줄 수)를 끝까지 설명했나요? 할 일이 확인할 수 있는 모양인가요?

### 31.12 복습하고 넘어가기

**핵심 세 문장**

1. 함께 신고됐어도 원인은 따로일 수 있어요. 조용할 때 다시 돌려 보면 정확성과 성능이 나뉘어요.
2. 피해를 멈추고, 증거로 가설을 지우고, 차이를 끝까지 설명한 다음에 고쳐요.
3. 코드를 되돌려도 이미 적힌 데이터는 남아요. 데이터도 고치고, 시험과 지표를 남겨요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "DB가 느려서 숫자가 틀렸다" | 바빠도 답은 같았어요. 틀린 SQL은 한가해도 틀려요 |
| "인덱스를 타면 빠르다" | 두 SQL 모두 같은 인덱스를 썼는데 살펴본 줄은 20과 26,804였어요 |
| "3,500원이 사라졌으니 고쳤다" | `DISTINCT`는 1,500원이라는 다른 틀린 답을 줬어요 |
| "합계가 맞아떨어지니 원인을 찾았다" | 2,200원을 만드는 원인은 둘이었어요 |
| "되돌렸으니 끝났다" | 표에 적힌 틀린 값은 다시 세어야 바뀌어요 |

**면접 질문.** "API가 느리다는 신고와 통계가 틀리다는 신고가 동시에 왔어요. 무엇부터 하겠어요?" 이어지는 질문: "원인을 찾았다고 어떻게 확신하죠?" 모범 답변은 [[DB_면접_문제집#면접 31. API가 느리다는 신고와 통계가 틀리다는 신고가 동시에 왔어요. 무엇부터 하겠어요?|면접 31]]에 있어요.

**근거.** 이 장의 금액, 시간, 읽은 양은 모두 직접 실행한 것이에요. 문장별 기록은 MySQL 8.4 [Statement Summary Tables](https://dev.mysql.com/doc/refman/8.4/en/performance-schema-statement-summary-tables.html), `key_len`은 [EXPLAIN Output Format](https://dev.mysql.com/doc/refman/8.4/en/explain-output.html), 인덱스 안에서 거르는 방법은 [Index Condition Pushdown](https://dev.mysql.com/doc/refman/8.4/en/index-condition-pushdown-optimization.html), `Index Cond`와 `Filter`는 PostgreSQL 17 [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html)을 확인했어요. `rows_examined`가 인덱스 안에서 거른 줄을 세지 않는다는 것은 직접 실행한 결과예요.

**여기까지 왔다면** 표를 만들고, 묻고, 빠르게 하고, 겹쳐도 안전하게 하고, 그것을 증거로 보일 수 있어요. 다음에는 [[DB_연습문제|연습문제]]로 손을 풀고, [[DB_면접_문제집|면접 문제집]]으로 말해 보고, 여러분의 서비스에서 가장 느린 조회 하나를 골라 이 장의 순서대로 조사해 보세요.
