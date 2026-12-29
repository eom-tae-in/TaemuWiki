---
title: 5부. 계획을 읽고 느린 쿼리 고치기
tags: [database]
part: 5
checked: 2026-12-23
---

# 5부. 계획을 읽고 느린 쿼리 고치기

"느려요"는 증상이지 원인이 아니에요. 4부에서 데이터베이스가 일하는 방식을 배웠으니, 5부에서는 그 지식으로 **느린 자리를 찾고, 답을 그대로 둔 채 고치는 법**을 익혀요. 순서는 언제나 같아요. 먼저 재고, 계획을 읽고, 한 가지만 바꾸고, 답이 그대로인지 확인하고, 다시 재요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]] | EXPLAIN에서 무엇부터 읽어야 할까? | 두 제품의 실행 계획을 한 줄씩 해석하고, 병목 줄을 가리켜요 |
| [[#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?\|17장]] | 결과를 유지하면서 읽는 양을 줄일 수 있을까? | 느린 조건을 고치고, 고치기 전후의 답이 같다는 것까지 증명해요 |
| [[#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?\|18장]] | 뒤쪽 페이지로 갈수록 왜 느려질까? | OFFSET을 커서 방식으로 바꾸고, 빠지거나 겹치는 줄이 없는지 확인해요 |
| [[#19장. SQL은 빠른데 왜 API는 느릴까?\|19장]] | SQL은 빠른데 왜 API는 느릴까? | 응답 시간을 연결 대기, DB 실행, 전송, 변환으로 쪼개서 재요 |

이 부만 따로 읽는다면 인덱스가 정렬된 찾아보기라는 것([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]])과 옵티마이저가 통계로 어림한다는 것([[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?|15장]])만 알면 돼요. 실습은 대여 100,000건이 든 성능 DB `dbperf`에서 해요. 시간은 이 교재를 쓴 컴퓨터에서 잰 값이니 여러분의 화면과 달라요. **읽은 줄 수와 페이지 수**는 비슷하게 나와요.

---

## 16장. EXPLAIN에서 무엇부터 읽어야 할까?

**가장 안쪽 줄부터 보면서, 몇 줄을 읽어 몇 줄을 남겼는지 확인해요. 많이 읽고 거의 버린 자리, 여러 번 되풀이한 자리가 느린 곳이에요.**

![[DB-16_안쪽부터_읽기.svg]]

- `EXPLAIN`은 **추정**이고, `EXPLAIN ANALYZE`는 **정말로 실행해서 잰 값**이에요.
- 시간과 줄 수에는 **되풀이한 횟수(`loops`)를 곱해요.**
- 비용은 방법끼리 견주는 점수예요. **시간이 아니에요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]]의 페이지와 버퍼, [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]의 인덱스, [[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15장]]의 추정과 비용 |
| 끝나면 할 수 있는 일 | MySQL과 PostgreSQL의 계획을 하나씩 해석하고, 읽은 줄과 남긴 줄, 추정과 실제, 한 번과 전체를 헷갈리지 않아요 |
| 새로 나오는 말 | 계획 노드, `Filter`, `Rows Removed by Filter`, `loops`, `filtered`, 접근 방법(`type`) |

### 16.1 계획은 나무이고, 일은 가장 안쪽에서 시작해요

칸 하나를 **계획 노드**(plan node)라고 해요. 아래 노드에서 줄을 받아 한 가지 일만 하고 위로 넘겨요. 글자로 된 계획에서는 **들여쓰기가 깊을수록 아래쪽 노드**예요. 요리 과정을 거꾸로 적은 쪽지처럼, 맨 위가 "접시에 담기"이고 맨 아래가 "썰기"예요.

쪽지와 다른 점이 있어요. 요리는 다 썬 뒤에 볶지만, 노드들은 대개 **한 줄씩** 주고받으며 함께 움직여요. 그래서 위에서 "20줄이면 됐어"라고 하면 아래도 도중에 멈춰요. 정렬처럼 다 모아야 시작할 수 있는 노드는 예외예요.

| 명령 | 실행하나요 | 보여 주는 숫자 |
|---|---|---|
| `EXPLAIN` | 아니요 | 옵티마이저의 **추정**만 |
| `EXPLAIN ANALYZE` | **네, 정말로 실행해요** | 추정과 **실제로 잰 값** |

느린 조회에 `EXPLAIN ANALYZE`를 붙이면 그만큼 느리고, `DELETE`에 붙이면 정말 지워질 수 있어요([[#16.7 EXPLAIN ANALYZE는 정말로 실행해요|16.7절]]).

### 16.2 PostgreSQL은 한 줄에 추정과 실제를 함께 적어요

이 부에서 계속 쓸 조회예요. A 지역 S1 대여소에서 2월 첫 주에 시작해 반납까지 끝난 대여를, 최근 것부터 20건 봐요. 추가 인덱스는 아직 없어요.

```sql
-- [16-01] PostgreSQL (성능 DB) (변동)
EXPLAIN (ANALYZE, BUFFERS)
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

![[DB-16_두_괄호.svg]]

나머지 줄은 이렇게 읽어요.

| 계획에 적힌 것 | 뜻 |
|---|---|
| `cost=0.00..3175.00`, `actual time=…` | 점 두 개의 앞은 첫 줄을 내놓기까지, 뒤는 다 내놓기까지예요 |
| `width=20` | 한 줄의 평균 바이트 추정이에요 |
| `Filter: …` | 읽은 **뒤에** 줄마다 검사한 조건이에요 |
| `Rows Removed by Filter: 96976` | 읽었지만 조건에 안 맞아 버린 줄이에요 |
| `Buffers: shared hit=925` | 읽어 달라고 부탁한 페이지 수예요. 모두 메모리(공유 버퍼)에 있었어요 |
| `Sort Method: top-N heapsort` | 전부 줄 세우지 않고 **상위 20개만 들고 있어서** 메모리를 27kB만 썼어요 |
| `Planning Time`, `Execution Time` | 계획을 고르는 데 든 시간과 실행에 든 시간이에요 |

`Planning` 밑의 `Buffers`는 계획을 세우려고 시스템 표를 읽은 양이라 조회 자체의 비용과 나눠서 봐요.

> [!quote]- 실행 결과: 계획 원문
>
> **실행 결과 16-01** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Limit  (cost=3252.91..3252.96 rows=20 width=20) (actual time=7.844..7.848 rows=20 loops=1)
>   Buffers: shared hit=925
>   ->  Sort  (cost=3252.91..3260.23 rows=2928 width=20) (actual time=7.842..7.844 rows=20 loops=1)
>         Sort Key: started_utc DESC, rental_id DESC
>         Sort Method: top-N heapsort  Memory: 27kB
>         Buffers: shared hit=925
>         ->  Seq Scan on rental  (cost=0.00..3175.00 rows=2928 width=20) (actual time=1.862..6.915 rows=3024 loops=1)
>               Filter: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>               Rows Removed by Filter: 96976
>               Buffers: shared hit=925
> Planning:
>   Buffers: shared hit=46
> Planning Time: 0.177 ms
> Execution Time: 7.865 ms
> ```

> [!note] `Execution Time`에 들어 있지 않은 것
> `EXPLAIN ANALYZE`는 결과를 클라이언트로 보내지 않아요. 네트워크 전송 시간은 여기서 알 수 없고, 결과를 글자로 바꾸는 시간도 `SERIALIZE` 옵션을 켜야 보여요(PostgreSQL 17에서 새로 생겼어요). "계획은 7ms인데 화면은 2초"라면 [[#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]으로 가요.

### 16.3 MySQL은 표로 보여 주고, rows의 뜻이 달라요

MySQL의 기본 `EXPLAIN`은 읽을 테이블마다 한 줄이 나오는 표예요. 위에서 아래가 읽는 순서예요.

![[DB-16_rows의_뜻.svg]]

실제로 남은 줄은 3,024개이니 MySQL의 추정은 50배쯤 틀렸어요. 통계가 없는 열은 정해진 비율로 치기 때문이에요([[DB-4부_SQL_아래에서_일어나는_일#15.2 통계를 열어 보면 무엇을 아는지 보여요|15.2절]]).

**SQL: 같은 조회의 MySQL 계획**

```sql
-- [16-02] MySQL (성능 DB) (변동)
EXPLAIN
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

**실행 결과 16-02** · MySQL 8.4.13에서 직접 실행 <!--옵션 세로-->

```text
           id: 1
  select_type: SIMPLE
        table: rental
   partitions: NULL
         type: ref
possible_keys: PRIMARY,tenant_id
          key: PRIMARY
      key_len: 34
          ref: const
         rows: 48808
     filtered: 0.11
        Extra: Using where; Using filesort
```

| 칸 | 뜻 |
|---|---|
| `type` | 줄에 다가가는 방법이에요 |
| `possible_keys`, `key` | 후보로 떠올린 인덱스와 실제로 고른 인덱스예요 |
| `key_len` | 인덱스에서 쓴 앞부분의 바이트예요. 34는 `tenant_id`(8글자 × 4바이트 + 길이 2바이트) 하나만 썼다는 뜻이에요 |
| `Extra` | `Using where`는 읽은 뒤 조건을 더 검사한다, `Using filesort`는 따로 정렬한다는 뜻이에요 |

#### type은 방법이고, 양은 rows가 말해요

위로 갈수록 보통 적게 읽어요.

| `type` | 뜻 | 예 |
|---|---|---|
| `const` | 기본키나 유니크 키로 많아야 한 줄 | `WHERE tenant_id = 'A' AND rental_id = 'R000001'` |
| `eq_ref` | 조인에서 앞 테이블의 한 줄마다 딱 한 줄 | 대여에 대여소 이름 붙이기 |
| `ref` | 같은 값을 가진 여러 줄 | `WHERE rider_id = 'U258'` |
| `range` | 인덱스의 한 구간 | `WHERE started_utc >= ... AND started_utc < ...` |
| `index` | 인덱스를 **처음부터 끝까지** | 이름 때문에 빠르다고 오해하기 쉬워요 |
| `ALL` | 테이블을 처음부터 끝까지 | |

> [!warning] `ref`인데 느릴 수 있어요
> 여기 `type`은 `ref`예요. 표만 외우면 "좋은 값"이지만, A 지역이 8만 줄이라 사실상 테이블의 80%를 읽어요. `type`은 다가가는 **방법**이고, 양은 `rows`가 말해요. 둘을 같이 보세요.

#### 실제로 잰 값은 나무로 보여 줘요

`EXPLAIN ANALYZE`를 붙이면 MySQL도 나무 모양이에요. **"버린 줄" 칸이 없으니 두 줄의 `rows`를 빼서** 구해요. 안쪽 `Index lookup`이 80,000줄을 내보내고 위의 `Filter`가 3,024줄을 남겼으니, 버린 줄은 76,976개예요.

PostgreSQL은 십만 줄, MySQL은 팔만 줄을 읽었어요. InnoDB는 테이블이 기본키 순서(`tenant_id`가 맨 앞)로 놓여 있어서 A 지역 구간만 읽을 수 있었어요([[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?|13장]]).

> [!quote]- SQL과 결과: MySQL의 `EXPLAIN ANALYZE`
>
> ```sql
> -- [16-03] MySQL (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
>   AND station_id = 'S1'
>   AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-08 00:00:00'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> ```
>
> **실행 결과 16-03** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Limit: 20 row(s)  (cost=20.2 rows=20) (actual time=30.5..30.5 rows=20 loops=1)
>     -> Sort: rental.started_utc DESC, rental.rental_id DESC, limit input to 20 row(s) per chunk  (cost=20.2 rows=48808) (actual time=30.5..30.5 rows=20 loops=1)
>         -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=20.2 rows=48808) (actual time=9.51..29.7 rows=3024 loops=1)
>             -> Index lookup on rental using PRIMARY (tenant_id='A')  (cost=20.2 rows=48808) (actual time=0.164..18.1 rows=80000 loops=1)
> ```

#### MySQL 계획에 없는 숫자는 상태값으로 재요

없는 숫자를 짐작으로 채우지 마세요.

| 알고 싶은 것 | PostgreSQL 17 | MySQL 8.4 |
|---|---|---|
| 추정한 줄 | `cost=… rows=`(내보낼 줄) | 표의 `rows`(읽을 줄) × `filtered` |
| 실제로 내보낸 줄 | `actual … rows=` | `actual … rows=` |
| 읽고 버린 줄 | `Rows Removed by Filter` | 직접 빼서 계산 |
| 페이지 요청 수 | `Buffers: shared hit + read` | 계획에는 없음. 상태값 `Innodb_buffer_pool_read_requests`의 앞뒤 차이(서버 전체 값이라 혼자 쓰는 실습 DB에서만 정확해요) |
| 디스크로 넘친 정렬 | `Sort Method: external merge Disk:` | 계획에는 없음. `Sort_merge_passes` |
| 계획을 세운 시간 | `Planning Time` | 계획에는 없음 |

> [!quote]- SQL과 결과: 상태값으로 읽은 줄과 정렬 확인하기
>
> ```sql
> -- [16-04] MySQL (성능 DB) (변동)
> FLUSH STATUS;
> SELECT rental_id, started_utc, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
>   AND station_id = 'S1'
>   AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-08 00:00:00'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> SHOW SESSION STATUS WHERE Variable_name IN
>     ('Handler_read_key', 'Handler_read_next',
>      'Sort_rows', 'Sort_merge_passes');
> ```
>
> **실행 결과 16-04** · MySQL 8.4.13에서 직접 실행 (마지막 결과만) <!--옵션 마지막-->
>
> | Variable_name | Value |
> |---|---|
> | Handler_read_key | 1 |
> | Handler_read_next | 80000 |
> | Sort_merge_passes | 0 |
> | Sort_rows | 20 |
>
> `Handler_read_next`는 "인덱스 순서로 다음 줄 줘"를 부탁한 횟수예요. 80,000이 계획의 숫자와 맞아요. `Sort_merge_passes`가 0이니 정렬이 메모리 안에서 끝났어요.

### 16.4 같은 조건도 붙은 자리에 따라 값어치가 달라요

시작 시각 인덱스를 하나 만들고 같은 조회를 다시 봤어요.

![[DB-16_조건의_자리.svg]]

| 조건의 자리 | PostgreSQL 표시 | MySQL 표시 | 뜻 |
|---|---|---|---|
| 구간을 좁힘 | `Index Cond` | `over (…)` | 이 조건 덕분에 **아예 안 읽은** 줄이 있어요 |
| 인덱스 안에서 검사 | (따로 없음) | `with index condition` | 인덱스 줄은 읽었지만 테이블까지는 안 갔어요 |
| 읽은 뒤 검사 | `Filter` | `Filter` | 다 읽고 나서 버렸어요 |

이 주의 7,000줄을 다 읽지 않고 263줄에서 끝난 까닭은, 인덱스가 **정렬된 순서**를 이미 갖고 있어서 거꾸로 읽다가 20줄이 차는 순간 멈췄기 때문이에요.

`Filter`에서 버린 줄이 많으면 "이 조건을 인덱스로 옮길 수 있을까?"가 다음 질문이에요. 답은 [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]의 열 순서 규칙이 줘요.

> [!quote]- SQL과 결과: 시작 시각 인덱스를 만든 뒤의 두 계획
>
> ```sql
> -- [16-05] 공통 (성능 DB) (변동)
> CREATE INDEX rental_started ON rental (started_utc);
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw
> FROM rental
> WHERE tenant_id = 'A'
>   AND station_id = 'S1'
>   AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-08 00:00:00'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> ```
>
> **실행 결과 16-05** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Limit: 20 row(s)  (cost=3150 rows=20) (actual time=1.72..1.74 rows=20 loops=1)
>     -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1'))  (cost=3150 rows=35) (actual time=1.72..1.73 rows=20 loops=1)
>         -> Index range scan on rental using rental_started over ('2026-02-01 00:00:00' <= started_utc <= '2026-02-08 00:00:00' AND 'A' <= tenant_id) (reverse), with index condition: ((rental.tenant_id = 'A') and (rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-08 00:00:00'))  (cost=3150 rows=7000) (actual time=1.7..1.72 rows=62 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Limit  (cost=0.41..3.49 rows=20 width=20) (actual time=0.120..0.123 rows=20 loops=1)
>   ->  Incremental Sort  (cost=0.41..450.97 rows=2928 width=20) (actual time=0.118..0.119 rows=20 loops=1)
>         Sort Key: started_utc DESC, rental_id DESC
>         Presorted Key: started_utc
>         Full-sort Groups: 1  Sort Method: quicksort  Average Memory: 26kB  Peak Memory: 26kB
>         ->  Index Scan Backward using rental_started on rental  (cost=0.29..320.72 rows=2928 width=20) (actual time=0.078..0.096 rows=21 loops=1)
>               Index Cond: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>               Filter: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>               Rows Removed by Filter: 242
> Planning Time: 0.281 ms
> Execution Time: 0.144 ms
> ```
>
> PostgreSQL의 `Incremental Sort`는 "시각 순서는 이미 맞으니, 시각이 같은 줄끼리만 번호 순으로 세운다"는 뜻이에요.

> [!note]- 두 제품이 버린 줄 수가 왜 다를까요?
> PostgreSQL은 263줄을 읽어 242줄을 버렸어요(정렬 묶음이 끝났는지 알아보려고 21번째 줄까지 읽었어요). MySQL은 62줄 가운데 20줄만 남겼으니 42줄을 버린 것처럼 보여요. 차이 200줄은 B 지역의 대여예요.
>
> InnoDB의 보조 인덱스에는 기본키 열이 함께 들어 있어서([[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?|13장]]), `started_utc` 인덱스만 보고도 `tenant_id`를 검사할 수 있어요. 그래서 B 지역 200줄을 테이블에 가지 않고 인덱스 안에서 걸렀고, 그 수는 계획에 나오지 않아요. InnoDB의 내부 계수기(`icp_no_match`)로 따로 재 보니 정확히 200이었어요. **계획에 안 보이는 일도 있다**는 점을 기억해 두세요.

### 16.5 반복 횟수를 곱하지 않으면 범인을 놓쳐요

4월 10일에 시작한 대여 1,000건마다, 그 이용자가 그전까지 몇 번 탔는지를 세요. [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?|09장]]의 상관 서브쿼리예요.

![[DB-16_반복을_곱해요.svg]]

곱하지 않으면 바깥 읽기가 더 느려 보여서 범인을 거꾸로 지목해요. 계획의 숫자마다 규칙이 달라요.

| 숫자 | 반복이 여러 번일 때 | 전체를 알려면 |
|---|---|---|
| `actual time`, `actual rows` | 한 번의 평균 | `loops`를 곱해요 |
| `Rows Removed by Filter` | 한 번의 평균 | `loops`를 곱해요 |
| `Buffers` | 전체 합계 | 그대로 읽어요 |

**위쪽 노드의 시간과 버퍼에는 아래 노드의 몫이 들어 있어요.** 맨 위 줄이 제일 큰 것은 당연해서 단서가 못 돼요. 어떤 노드 **혼자** 쓴 시간은 그 노드의 전체 시간에서 바로 아래 노드들의 전체 시간을 빼서 구해요.

> [!quote]- SQL과 결과: MySQL 계획의 `loops=1000`
>
> ```sql
> -- [16-06] MySQL (성능 DB) (변동)
> CREATE INDEX rental_rider ON rental (rider_id);
> EXPLAIN ANALYZE
> SELECT r.rental_id,
>        (SELECT COUNT(*) FROM rental AS p
>         WHERE p.rider_id = r.rider_id
>           AND p.started_utc < r.started_utc) AS earlier_count
> FROM rental AS r
> WHERE r.started_utc >= '2026-04-10 00:00:00';
> ```
>
> **실행 결과 16-06** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Index range scan on r using rental_started over ('2026-04-10 00:00:00' <= started_utc), with index condition: (r.started_utc >= TIMESTAMP'2026-04-10 00:00:00')  (cost=450 rows=1000) (actual time=0.232..2.97 rows=1000 loops=1)
> -> Select #2 (subquery in projection; dependent)
>     -> Aggregate: count(0)  (cost=31.9 rows=1) (actual time=0.24..0.24 rows=1 loops=1000)
>         -> Filter: (p.started_utc < r.started_utc)  (cost=28.5 rows=33.5) (actual time=0.0409..0.234 rows=99.3 loops=1000)
>             -> Index lookup on p using rental_rider (rider_id=r.rider_id)  (cost=28.5 rows=101) (actual time=0.0406..0.221 rows=100 loops=1000)
> ```

> [!quote]- SQL과 결과: PostgreSQL의 `Buffers`는 이미 더한 값
>
> ```sql
> -- [16-07] PostgreSQL (성능 DB) (변동)
> CREATE INDEX rental_rider ON rental (rider_id);
> VACUUM ANALYZE rental;
> SET jit = off;
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT r.rental_id,
>        (SELECT COUNT(*) FROM rental AS p
>         WHERE p.rider_id = r.rider_id
>           AND p.started_utc < r.started_utc) AS earlier_count
> FROM rental AS r
> WHERE r.started_utc >= '2026-04-10 00:00:00';
> ```
>
> **실행 결과 16-07** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Index Scan using rental_started on rental r  (cost=0.29..203793.27 rows=690 width=16) (actual time=0.242..107.113 rows=1000 loops=1)
>   Index Cond: (started_utc >= '2026-04-10 00:00:00'::timestamp without time zone)
>   Buffers: shared hit=102229 read=89
>   SubPlan 1
>     ->  Aggregate  (cost=295.30..295.31 rows=1 width=8) (actual time=0.106..0.106 rows=1 loops=1000)
>           Buffers: shared hit=102217 read=86
>           ->  Bitmap Heap Scan on rental p  (cost=5.05..295.22 rows=33 width=0) (actual time=0.014..0.096 rows=99 loops=1000)
>                 Recheck Cond: ((rider_id)::text = (r.rider_id)::text)
>                 Filter: (started_utc < r.started_utc)
>                 Rows Removed by Filter: 1
>                 Heap Blocks: exact=100303
>                 Buffers: shared hit=102217 read=86
>                 ->  Bitmap Index Scan on rental_rider  (cost=0.00..5.04 rows=100 width=0) (actual time=0.006..0.006 rows=100 loops=1000)
>                       Index Cond: ((rider_id)::text = (r.rider_id)::text)
>                       Buffers: shared hit=1914 read=86
> Planning:
>   Buffers: shared hit=19 read=1
> Planning Time: 0.215 ms
> Execution Time: 107.257 ms
> ```
>
> `SubPlan`의 `Buffers`가 십만을 넘는 것은 1,000번을 모두 더한 값이라서예요. 거기에 1,000을 또 곱하면 안 돼요.

#### 추정 비용이 부풀면 필요 없는 준비가 따라올 수 있어요

PostgreSQL은 추정 비용이 십만(`jit_above_cost`의 기본값)을 넘으면 계산식을 즉석에서 기계어로 번역하는 **JIT 컴파일**을 켜요. 방금 조회의 추정 비용은 약 20만이에요. 큰 집계에는 이득이지만, 일의 대부분이 페이지 찾아가기라면 번역하는 시간만 더 들 수 있어요. 켜고 재 보니 전체 시간이 늘었어요.

그래서 계획을 **맨 아래까지** 읽어요. `JIT:` 묶음의 `Timing`에서 `Total`이 번역에 든 시간이에요. 번역기를 처음 불러올 때는 훨씬 커지기도 해요(먼저 해 본 연습 실행에서는 161ms였어요).

> [!quote]- SQL과 결과: JIT를 켜고 다시 재기
>
> ```sql
> -- [16-08] PostgreSQL (성능 DB) (변동)
> SET jit = on;
> EXPLAIN ANALYZE
> SELECT r.rental_id,
>        (SELECT COUNT(*) FROM rental AS p
>         WHERE p.rider_id = r.rider_id
>           AND p.started_utc < r.started_utc) AS earlier_count
> FROM rental AS r
> WHERE r.started_utc >= '2026-04-10 00:00:00';
> ```
>
> **실행 결과 16-08** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Index Scan using rental_started on rental r  (cost=0.29..203793.27 rows=690 width=16) (actual time=9.719..102.082 rows=1000 loops=1)
>   Index Cond: (started_utc >= '2026-04-10 00:00:00'::timestamp without time zone)
>   SubPlan 1
>     ->  Aggregate  (cost=295.30..295.31 rows=1 width=8) (actual time=0.092..0.092 rows=1 loops=1000)
>           ->  Bitmap Heap Scan on rental p  (cost=5.05..295.22 rows=33 width=0) (actual time=0.013..0.084 rows=99 loops=1000)
>                 Recheck Cond: ((rider_id)::text = (r.rider_id)::text)
>                 Filter: (started_utc < r.started_utc)
>                 Rows Removed by Filter: 1
>                 Heap Blocks: exact=100303
>                 ->  Bitmap Index Scan on rental_rider  (cost=0.00..5.04 rows=100 width=0) (actual time=0.006..0.006 rows=100 loops=1000)
>                       Index Cond: ((rider_id)::text = (r.rider_id)::text)
> Planning Time: 0.163 ms
> JIT:
>   Functions: 16
>   Options: Inlining false, Optimization false, Expressions true, Deforming true
>   Timing: Generation 0.592 ms (Deform 0.296 ms), Inlining 0.000 ms, Optimization 0.510 ms, Emission 8.969 ms, Total 10.071 ms
> Execution Time: 122.322 ms
> ```

### 16.6 추정과 실제가 달라도 정상일 때가 있어요

추정은 **"이 노드를 끝까지 돌리면"이라는 가정으로** 적혀요. 시작 시각 인덱스를 쓴 MySQL 계획이 그래요.

![[DB-16_일찍_멈춤.svg]]

| 상황 | 추정과 실제 | 판단 |
|---|---|---|
| 위에 `Limit`이 있고 실제가 훨씬 작다 | 7,000 / 62 | 일찍 멈춘 것이에요. 정상 |
| 멈출 까닭이 없는데 실제가 훨씬 크다 | 1 / 5,000 | 추정이 틀렸어요. 통계를 봐요 |
| `loops`가 큰데 PostgreSQL의 실제 `rows`가 0이다 | 1 / 0 | 평균을 정수로 반올림한 값일 수 있어요. 가끔 한 줄씩 나왔는지 의심해요 |

### 16.7 EXPLAIN ANALYZE는 정말로 실행해요

![[DB-16_정말로_실행해요.svg]]

줄이 되돌아와도 그동안 **잠금을 잡고, 로그를 쓰고, 트리거도 실행했어요.** 운영 DB에서는 되돌릴 수 있다고 안심하지 말고 복사한 DB에서 재요.

**SQL: PostgreSQL에서 삭제의 계획을 재 보기**

```sql
-- [16-09] PostgreSQL (성능 DB)
CREATE TABLE scratch AS SELECT * FROM rental ORDER BY rental_id LIMIT 1000;
SELECT COUNT(*) AS before_count FROM scratch;
EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
DELETE FROM scratch WHERE tenant_id = 'A';
SELECT COUNT(*) AS after_count FROM scratch;
```

> [!quote]- 실행 결과: 1,000줄이 200줄로
>
> **실행 결과 16-09** · PostgreSQL 17.12에서 직접 실행
>
> | before_count |
> |---:|
> | 1000 |
>
> ```text
> Delete on scratch (actual rows=0 loops=1)
>   ->  Seq Scan on scratch (actual rows=800 loops=1)
>         Filter: ((tenant_id)::text = 'A'::text)
>         Rows Removed by Filter: 200
> ```
>
> | after_count |
> |---:|
> | 200 |

> [!quote]- SQL과 결과: 트랜잭션으로 감싸고 되돌리기
>
> ```sql
> -- [16-10] PostgreSQL (성능 DB)
> BEGIN;
> EXPLAIN (ANALYZE, COSTS OFF, TIMING OFF, SUMMARY OFF)
> DELETE FROM scratch;
> ROLLBACK;
> SELECT COUNT(*) AS after_rollback FROM scratch;
> ```
>
> **실행 결과 16-10** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Delete on scratch (actual rows=0 loops=1)
>   ->  Seq Scan on scratch (actual rows=200 loops=1)
> ```
>
> | after_rollback |
> |---:|
> | 200 |

#### MySQL 8.4는 문장에 따라 달라요

문서는 `EXPLAIN ANALYZE`가 `SELECT`, **여러 테이블** `UPDATE`와 `DELETE`, `TABLE` 문을 지원한다고 적어요.

| 문장 | 이 실습의 8.4.13에서 본 결과 |
|---|---|
| 테이블 하나짜리 `DELETE` | 재지 못한다고 나와요 |
| 여러 테이블 `DELETE` | 대상 600줄을 찾는 과정까지 재 줬고, 줄은 **그대로 1,000개** 남았어요 |

> [!warning] 관측과 약속은 달라요
> 지워지지 않은 것은 이 버전에서 본 **관측**이에요. MySQL 문서에는 "문장을 실행한다"고만 적혀 있고, 데이터가 바뀌지 않는다고 약속하는 문장은 찾지 못했어요. 그러니 MySQL에서도 바꾸는 문장에는 실행하지 않는 `EXPLAIN`만 쓰는 편이 안전해요.

> [!quote]- SQL과 결과: MySQL에서 두 가지 `DELETE` 재 보기
>
> ```sql
> -- [16-11] MySQL (성능 DB) (변동)
> CREATE TABLE scratch AS SELECT * FROM rental ORDER BY rental_id LIMIT 1000;
> EXPLAIN ANALYZE DELETE FROM scratch WHERE tenant_id = 'A';
> EXPLAIN ANALYZE
> DELETE s FROM scratch AS s
> JOIN station AS t ON t.tenant_id = s.tenant_id AND t.station_id = s.station_id
> WHERE t.station_id = 'S1';
> SELECT COUNT(*) AS after_count FROM scratch;
> ```
>
> **실행 결과 16-11** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> <not executable by iterator executor>
> ```
>
> ```text
> -> Delete from s (buffered)  (cost=192 rows=10) (actual time=2.03..2.03 rows=0 loops=1)
>     -> Nested loop inner join  (cost=191 rows=10) (actual time=0.0306..1.99 rows=600 loops=1)
>         -> Filter: (t.station_id = 'S1')  (cost=0.65 rows=1) (actual time=0.0148..0.0205 rows=2 loops=1)
>             -> Covering index scan on t using PRIMARY  (cost=0.65 rows=4) (actual time=0.012..0.0161 rows=4 loops=1)
>         -> Filter: ((s.tenant_id = t.tenant_id) and (s.station_id = 'S1'))  (cost=91.3 rows=10) (actual time=0.353..0.954 rows=300 loops=2)
>             -> Table scan on s  (cost=91.3 rows=1000) (actual time=0.00695..0.787 rows=1000 loops=2)
> ```
>
> | after_count |
> |---:|
> | 1000 |

### 16.8 (심화) MariaDB는 다른 명령을 써요

MariaDB는 MySQL에서 갈라져 나왔지만 `EXPLAIN ANALYZE`를 치면 문법 오류가 나요(11.4.14에서 확인). 대신 `ANALYZE FORMAT=JSON`을 써요. `r_`로 시작하는 값이 실제로 잰 값이에요.

| 값 | 뜻 | 같은 조회에서 |
|---|---|---|
| `rows` | 읽을 줄의 추정 | 100,035 |
| `r_rows` | 실제로 읽은 평균 줄 수 | 80,000 |
| `r_filtered` | 조건을 통과한 비율(%) | 3.78 |
| `pages_accessed` | 읽은 페이지 수. InnoDB 테이블에서만, 비교적 새 버전부터 나와요 | 364 |

80,000 × 3.78% = 3,024로 앞의 두 제품과 맞아요. 이름이 비슷한 제품이라고 명령과 출력까지 같다고 여기지 말고, **제품과 버전을 먼저 확인하고** 그 문서의 읽는 법을 따라요.

> [!quote]- 원본: `./lab.sh maria`로 켠 MariaDB 11.4.14에서 직접 실행한 결과(줄임)
>
> ```text
> "filesort": {
>   "r_loops": 1,
>   "r_total_time_ms": 28.69761605,
>   "r_limit": 20,
>   "r_used_priority_queue": true,
>   "table": {
>     "table_name": "rental",
>     "access_type": "range",
>     "key": "PRIMARY",
>     "rows": 100035,
>     "r_rows": 80000,
>     "r_engine_stats": { "pages_accessed": 364 },
>     "filtered": 100,
>     "r_filtered": 3.78
>   }
> }
> ```

### 16.9 틀려 보기: 비용 점수를 시간으로 읽기

동료가 시작 시각 인덱스를 만들기 전과 뒤의 PostgreSQL 계획을 놓고 "비용이 900분의 1로 줄었으니 900배 빨라졌어요"라고 보고했어요.

![[DB-16_비용은_시간이_아니에요.svg]]

비용은 정해 둔 단가를 곱해 더한 것이라 실제 장비의 속도와 비례하지 않아요. **같은 조회의 여러 방법을 서로 견주려고** 만든 점수예요. 게다가 이 시간은 한 번씩만 잰 값이에요. 보고서에 몇 배라고 쓰려면 여러 번 재서 중앙값을 써야 해요([[DB-8부_나_혼자_재현하고_설명하기#29장. 인덱스 하나를 운영에 추가해도 될까?|29장]]).

| 하고 싶은 말 | 써야 할 숫자 |
|---|---|
| "옵티마이저가 왜 이 계획을 골랐나" | 비용 점수와 추정 줄 수 |
| "실제로 얼마나 빨라졌나" | 여러 번 잰 시간의 중앙값, 읽은 페이지 수 |
| "데이터가 열 배가 되면 어떨까" | 읽은 줄이 데이터 크기를 따라 느는지 |

### 16.10 실무로 넓히기

계획을 받으면 이 순서로 읽어요.

1. **실행한 계획인가.** 추정만 있으면 결론을 미뤄요.
2. **가장 안쪽 줄부터** 어떤 테이블을 어떤 방법으로 읽나.
3. **읽은 줄과 남긴 줄**의 비율. 백 줄 읽어 한 줄 남기면 인덱스 후보예요.
4. **추정과 실제**가 열 배 넘게 갈라진 첫 자리. 단, `Limit`이 멈춘 것은 빼요.
5. **`loops`를 곱한 시간**으로 순위를 매겨요.
6. **정렬과 임시 공간**이 디스크로 넘쳤나. 계획 끝의 `JIT`, `Planning Time`도 봐요.

그 밖에 알아 둘 것들이에요.

- **느린 조회를 찾는 일이 먼저예요.** MySQL의 느린 쿼리 로그는 `long_query_time`(기본 10초)보다 오래 걸린 문장을 적어요. 기본으로 꺼져 있으니 켜야 하고, `Rows_examined`(읽은 줄)와 `Rows_sent`(보낸 줄)가 함께 적혀서 **읽은 줄과 남긴 줄의 비율**을 바로 볼 수 있어요. PostgreSQL에는 느린 문장의 계획을 자동으로 남기는 `auto_explain` 모듈이 있어요.
- **재는 일에도 비용이 들어요.** 줄마다 시계를 보느라 `EXPLAIN ANALYZE`가 원래 조회보다 느릴 수 있어요. PostgreSQL에서는 `TIMING OFF`로 줄 수만 재면 덜해요.
- **계획을 남길 때는 조건도 남겨요.** 제품 버전, 데이터 크기, 인덱스 목록, 파라미터 값이 없으면 나중에 비교할 수 없어요. PostgreSQL의 `EXPLAIN (SETTINGS)`는 기본값과 다른 설정을 함께 적어 줘요.
- **첫 실행과 두 번째 실행은 달라요.** 첫 번째는 디스크에서 읽고 두 번째는 메모리에서 읽어요. 시간만 보고 "고쳤더니 빨라졌다"고 하지 말고 `hit`와 `read`를 같이 보세요.

### 16.11 직접 해 보기

연습용으로 지어낸 계획이에요.

```text
Nested Loop  (actual time=0.05..930.0 rows=20000 loops=1)
  ->  Seq Scan on station  (actual time=0.01..12.0 rows=2000 loops=1)
  ->  Index Scan using ix_s on rental  (actual time=0.02..0.45 rows=10 loops=2000)
        Filter: (ride_state = 'CLOSED')
        Rows Removed by Filter: 90
```

- **범인 찾기.** 이 계획에서 가장 오래 걸린 노드를 찾으세요.
- **읽은 줄 세기.** `rental`을 실제로 몇 줄 읽었나요? 다음에 해 볼 일 하나를 제안하세요.
- **한 줄 찾기의 계획.** `WHERE tenant_id = 'A' AND rental_id = 'R037759'`인 대여 하나를 찾는 계획을 두 제품에서 보고, MySQL의 `type`과 PostgreSQL의 노드 이름, 읽은 줄 수를 적으세요.

> [!success]- 해설: 범인은 `Index Scan`이에요
> | 노드 | 계산 | 혼자 쓴 시간 |
> |---|---|---:|
> | `Index Scan` | 0.45 × 2,000번 | **900ms** |
> | `Seq Scan` | 12 × 1번 | 12ms |
> | `Nested Loop` | 930 − 12 − 900 | 18ms |
>
> "전체 읽기니까 `Seq Scan`이 범인"이라고 했다면 계획의 모양만 본 거예요.

> [!success]- 해설: `rental`은 200,000줄을 읽었어요
> 한 번에 10줄을 남기고 90줄을 버렸으니 100줄씩, 2,000번이에요. 그 가운데 90%를 상태 조건으로 버려요. 인덱스를 `(대여소 열, ride_state)`로 만들면 버리는 줄을 읽지 않아요. 그 인덱스가 다른 조회와 쓰기에 주는 부담은 [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]처럼 따로 따져요.

> [!success]- 해설: 두 제품 모두 한 줄을 읽어 한 줄을 냈어요
> PostgreSQL은 `Index Scan using rental_pkey`, MySQL은 `const`예요. MySQL의 `Rows fetched before execution`은, 많아야 한 줄이라 **본격적인 실행을 시작하기 전에 이미 읽어서** 상수처럼 바꿔 놓았다는 뜻이에요.
>
> ```sql
> -- [16-12] 공통 (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND rental_id = 'R037759';
> ```
>
> **실행 결과 16-12** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Rows fetched before execution  (cost=0..0 rows=1) (actual time=178e-6..260e-6 rows=1 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Index Scan using rental_pkey on rental  (cost=0.42..8.44 rows=1 width=12) (actual time=0.022..0.022 rows=1 loops=1)
>   Index Cond: (((tenant_id)::text = 'A'::text) AND ((rental_id)::text = 'R037759'::text))
> Planning Time: 0.061 ms
> Execution Time: 0.032 ms
> ```
>
> ```sql
> -- [16-13] MySQL (성능 DB)
> EXPLAIN SELECT started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND rental_id = 'R037759';
> ```
>
> **실행 결과 16-13** · MySQL 8.4.13에서 직접 실행 <!--옵션 세로-->
>
> ```text
>            id: 1
>   select_type: SIMPLE
>         table: rental
>    partitions: NULL
>          type: const
> possible_keys: PRIMARY,tenant_id
>           key: PRIMARY
>       key_len: 132
>           ref: const,const
>          rows: 1
>      filtered: 100.00
>         Extra: NULL
> ```

**맞았는지 판정하는 법.** 노드마다 "한 번 × `loops`"와 "(남긴 줄 + 버린 줄) × `loops`"를 스스로 계산해서 순위를 매길 수 있으면 돼요.

### 16.12 복습하고 넘어가기

**핵심 세 문장**

1. `EXPLAIN`은 추정이고 `EXPLAIN ANALYZE`는 진짜로 실행한 측정이라, 바꾸는 문장에 함부로 붙이지 않아요.
2. 안쪽부터 읽으며 읽은 줄과 남긴 줄의 비율을 보고, 시간과 줄 수에는 `loops`를 곱해요.
3. 비용은 방법끼리 견주는 점수이지 시간이 아니고, 제품마다 보여 주는 숫자와 뜻이 달라요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "맨 윗줄의 시간이 제일 크니 거기가 문제다" | 윗줄에는 아랫줄의 시간이 들어 있어요. 빼서 혼자 쓴 시간을 봐요 |
| "두 제품의 `rows`는 같은 뜻이다" | PostgreSQL은 내보낼 줄, MySQL 표의 `rows`는 읽을 줄이에요 |
| "`type`이 `index`면 인덱스를 잘 쓴 것이다" | 인덱스를 처음부터 끝까지 읽었다는 뜻이에요 |

**면접 질문.** "느린 쿼리의 실행 계획을 받았습니다. 무엇부터 보시겠어요?" 이어지는 질문: "추정 7,000줄에 실제 62줄이면 통계를 갱신해야 할까요?" 모범 답변은 [[DB_면접_문제집#면접 16. 느린 쿼리의 실행 계획을 받았습니다. 무엇부터 보시겠어요?|면접 16]]에 있어요.

**근거.** 계획의 각 숫자와 `loops`의 평균, 추정이 "끝까지 실행"을 가정한다는 점은 [PostgreSQL 17 Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html), 옵션의 뜻은 [EXPLAIN](https://www.postgresql.org/docs/17/sql-explain.html)에서 확인했어요. MySQL의 칸과 `type`은 [EXPLAIN Output Format](https://dev.mysql.com/doc/refman/8.4/en/explain-output.html), 지원 문장과 `TREE` 출력은 [EXPLAIN Statement](https://dev.mysql.com/doc/refman/8.4/en/explain.html), 상태값은 [Server Status Variables](https://dev.mysql.com/doc/refman/8.4/en/server-status-variables.html), 느린 쿼리 로그는 [The Slow Query Log](https://dev.mysql.com/doc/refman/8.4/en/slow-query-log.html)를 봤어요. MariaDB의 `r_` 값은 [ANALYZE FORMAT=JSON](https://mariadb.com/docs/server/reference/sql-statements/administrative-sql-statements/analyze-and-explain-statements/analyze-format-json)을 따랐어요. `EXPLAIN ANALYZE DELETE` 뒤에 줄이 남는지는 두 제품에서 직접 실행한 결과예요.

**다음 장으로.** 계획에서 "읽고 버린 줄"을 찾았어요. 이제 줄일 차례예요. [[#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]에서 인덱스를 못 쓰게 만드는 조건들을 하나씩 고치고, 고친 뒤의 답이 정말 같은지까지 확인해요.

---

## 17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?

**네, 조건에서 열은 그대로 두고 계산만 상수 쪽으로 옮기면 필요한 구간만 읽어요. 대신 고칠 때마다 답이 정말 같은지 맞춰 봐야 해요.**

![[DB-17_계산을_옮겨요.svg]]

- 열에 함수를 씌우거나 타입이 다르면 **정렬해 둔 순서를 못 써요.**
- 고치기 **전의 답을 먼저 저장하고**, 줄 수와 내용과 순서를 견줘요.
- 빨라졌는지는 **제품마다 재서** 확인해요. 같은 수정이 한쪽에서는 느려지기도 해요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]]의 읽은 줄과 버린 줄, [[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]]의 NULL 조건, [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]의 인덱스 구간 |
| 끝나면 할 수 있는 일 | 인덱스를 못 쓰게 만드는 조건을 찾아 고치고, 고치기 전후의 답이 같은지 SQL로 확인해요 |
| 새로 나오는 말 | 사거블(sargable), 묵시적 형 변환, 인덱스 병합, 선집계 |

### 17.1 고치기 전에 답을 고정해요

자물쇠를 바꾸기 전에 원래 열쇠로 문이 열리는지 확인하는 것과 같아요. 튜닝의 첫 단계는 빠르게 만들기가 아니라 **지금의 답을 저장하기**예요.

![[DB-17_양쪽에서_빼기.svg]]

`EXCEPT`는 앞 결과에서 뒤 결과에 있는 줄을 빼요. 한쪽만 빼면 "뒤에만 더 있는 줄"을 못 봐요. 세 가지 확인을 함께 써요.

| 확인할 것 | 방법 | 이것만으로는 놓치는 것 |
|---|---|---|
| 줄 수와 합계 | `COUNT(*)`, `COUNT(열)`, `SUM(열)` | 다른 줄로 바뀌었는데 숫자만 우연히 같은 경우 |
| 줄의 내용과 중복 개수 | 두 결과를 `EXCEPT ALL`로 **양쪽에서** 빼기 | 순서 |
| 순서 | 줄 번호를 함께 붙여서 비교 | |

- `EXCEPT`의 기본은 중복을 없앤 뒤 비교예요. 같은 줄이 두 번 나오는지까지 보려면 **`ALL`을 붙여요.**
- NULL은 여기서는 **서로 같은 값으로** 쳐요. `=`로 견주면 모름이 되는 것([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]])과 달라요.

**SQL: 고치기 전과 뒤를 견주는 틀**

```sql
-- [17-01] 공통 (성능 DB)
WITH before_fix AS (
    SELECT rental_id, fee_krw FROM rental
    WHERE CAST(started_utc AS DATE) = '2026-02-01'
), after_fix AS (
    SELECT rental_id, fee_krw FROM rental
    WHERE started_utc >= '2026-02-01 00:00:00'
      AND started_utc <  '2026-02-02 00:00:00'
)
SELECT
    (SELECT COUNT(*) FROM before_fix) AS before_rows,
    (SELECT COUNT(*) FROM after_fix)  AS after_rows,
    (SELECT COUNT(*) FROM (SELECT * FROM before_fix
        EXCEPT ALL SELECT * FROM after_fix) AS d1)  AS only_before,
    (SELECT COUNT(*) FROM (SELECT * FROM after_fix
        EXCEPT ALL SELECT * FROM before_fix) AS d2) AS only_after;
```

**실행 결과 17-01** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| before_rows | after_rows | only_before | only_after |
|---:|---:|---:|---:|
| 1000 | 1000 | 0 | 0 |

**지금 데이터에서** 같다는 뜻이지, 어떤 데이터에서도 같다는 증명은 아니에요. NULL, 경계 시각, 중복이 든 줄을 일부러 넣어 확인하면 훨씬 믿을 만해요.

### 17.2 열에 함수를 씌우면 찾아보기가 소용없어요

국어사전에서 "두 번째 글자가 '이'인 낱말"을 찾으려면 처음부터 끝까지 봐야 해요. 인덱스도 `started_utc`의 순서로 정렬되어 있지, `CAST(started_utc AS DATE)`의 순서로 정렬된 표가 따로 있는 게 아니에요. 장의 첫 그림에서 100,000줄을 읽은 까닭이에요.

구간을 좁힐 수 있는 꼴의 조건을 **사거블**(sargable, Search ARGument ABLE)이라고 해요. **열은 그대로 두고, 계산은 상수 쪽으로 옮겨요.**

| 느린 꼴 | 고친 꼴 | 옮긴 계산 |
|---|---|---|
| `CAST(started_utc AS DATE) = '2026-02-01'` | `started_utc >= '2026-02-01' AND started_utc < '2026-02-02'` | 하루를 구간으로 |
| `started_utc + 9시간 >= '2026-02-01'` | `started_utc >= '2026-01-31 15:00:00'` | 한국 시각을 UTC로 |
| `fee_krw * 1.1 > 1100` | `fee_krw > 1000` | 나눗셈을 미리 |
| `UPPER(rider_id) = 'U258'` | 저장할 때 대문자로 통일하고 `rider_id = 'U258'` | 쓰기로 |

요금에 1.1을 곱한 조건은 조심하세요. 정수와 소수의 반올림 때문에 경계에서 답이 달라질 수 있어요.

> [!quote]- SQL과 결과: 날짜로 바꿔 비교하기와 구간으로 비교하기
>
> ```sql
> -- [17-02] 공통 (성능 DB) (변동)
> CREATE INDEX rental_started ON rental (started_utc);
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
> WHERE CAST(started_utc AS DATE) = '2026-02-01';
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
> WHERE started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-02 00:00:00';
> ```
>
> **실행 결과 17-02** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Aggregate: count(0)  (cost=20115 rows=1) (actual time=29.2..29.2 rows=1 loops=1)
>     -> Filter: (cast(rental.started_utc as date) = '2026-02-01')  (cost=10110 rows=100053) (actual time=9.36..29.2 rows=1000 loops=1)
>         -> Covering index scan on rental using rental_started  (cost=10110 rows=100053) (actual time=0.201..21.3 rows=100000 loops=1)
> ```
>
> ```text
> -> Aggregate: count(0)  (cost=317 rows=1) (actual time=0.328..0.328 rows=1 loops=1)
>     -> Filter: ((rental.started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (rental.started_utc < TIMESTAMP'2026-02-02 00:00:00'))  (cost=217 rows=1000) (actual time=0.0343..0.277 rows=1000 loops=1)
>         -> Covering index range scan on rental using rental_started over ('2026-02-01 00:00:00' <= started_utc < '2026-02-02 00:00:00')  (cost=217 rows=1000) (actual time=0.0322..0.152 rows=1000 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Aggregate  (cost=2426.25..2426.26 rows=1 width=8) (actual time=6.583..6.584 rows=1 loops=1)
>   ->  Seq Scan on rental  (cost=0.00..2425.00 rows=500 width=0) (actual time=2.111..6.533 rows=1000 loops=1)
>         Filter: ((started_utc)::date = '2026-02-01'::date)
>         Rows Removed by Filter: 99000
> Planning Time: 0.127 ms
> Execution Time: 6.603 ms
> ```
>
> ```text
> Aggregate  (cost=35.35..35.36 rows=1 width=8) (actual time=0.258..0.259 rows=1 loops=1)
>   ->  Index Only Scan using rental_started on rental  (cost=0.29..32.79 rows=1025 width=0) (actual time=0.041..0.190 rows=1000 loops=1)
>         Index Cond: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-02 00:00:00'::timestamp without time zone))
>         Heap Fetches: 0
> Planning Time: 0.075 ms
> Execution Time: 0.278 ms
> ```

**계획에 인덱스 이름이 있어도 안심하지 마세요.** MySQL의 느린 쪽 계획에도 `Covering index scan`이라고 적혀 있어요. 인덱스를 **처음부터 끝까지** 읽은 거예요. "인덱스를 썼나"가 아니라 "구간을 좁혔나"를 물어요.

#### 조회를 못 고치면 계산 결과로 인덱스를 만들어요

인덱스가 하나 늘어 쓰기마다 갱신해야 하고, 조회가 **똑같은 식**을 써야 쓰여요([[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?|14장]]의 표현식 인덱스).

> [!quote]- SQL과 결과: 날짜로 바꾼 값에 만든 인덱스
>
> ```sql
> -- [17-03] 공통 (성능 DB) (변동)
> CREATE INDEX rental_day ON rental ((CAST(started_utc AS DATE)));
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
> WHERE CAST(started_utc AS DATE) = '2026-02-01';
> ```
>
> **실행 결과 17-03** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Aggregate: count(0)  (cost=450 rows=1) (actual time=1.71..1.71 rows=1 loops=1)
>     -> Index lookup on rental using rental_day (cast(started_utc as date)='2026-02-01')  (cost=350 rows=1000) (actual time=0.198..1.67 rows=1000 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Aggregate  (cost=821.49..821.50 rows=1 width=8) (actual time=0.242..0.243 rows=1 loops=1)
>   ->  Bitmap Heap Scan on rental  (cost=8.17..820.24 rows=500 width=0) (actual time=0.058..0.177 rows=1000 loops=1)
>         Recheck Cond: ((started_utc)::date = '2026-02-01'::date)
>         Heap Blocks: exact=10
>         ->  Bitmap Index Scan on rental_day  (cost=0.00..8.04 rows=500 width=0) (actual time=0.047..0.047 rows=1000 loops=1)
>               Index Cond: ((started_utc)::date = '2026-02-01'::date)
> Planning Time: 0.203 ms
> Execution Time: 0.265 ms
> ```

### 17.3 타입이 다르면 데이터베이스가 몰래 함수를 씌워요

사물함 번호 `locker_no`를 글자로 저장한 테이블이에요. 조회할 때 따옴표를 빼먹었어요.

![[DB-17_숫자로_바뀌는_글자.svg]]

MySQL은 글자와 숫자를 비교할 때 **양쪽을 소수(부동소수점)로 바꿔서** 비교해요. SQL에 적지 않았는데 일어나는 이런 변환을 **묵시적 형 변환**(implicit conversion)이라고 해요. 숫자 7로 바뀔 수 있는 글자가 여러 가지라, 인덱스의 어느 한 자리로 찾아갈 수 없어요.

| 경우 | 어떻게 되나 |
|---|---|
| MySQL, **글자 열**에 숫자 상수 | 줄마다 바꿔서 느리고, 답도 달라질 수 있어요 |
| MySQL, **숫자 열**에 따옴표 붙은 상수 | 상수 하나만 바꾸면 되니 괜찮아요 |
| PostgreSQL, 글자 열에 숫자 상수 | **오류**가 나요. 조용히 느려지지 않아요 |
| PostgreSQL, **정수 열**에 `7.0` | 열을 `numeric`으로 바꿔 비교해서 전체를 읽어요 |

손으로 `7.0`을 치는 일은 드물지만, **애플리케이션이 `BigDecimal` 같은 타입으로 값을 넘기면** 같은 일이 생겨요. 자바 코드에서는 보이지 않으니 [[#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]에서 다시 확인해요.

> [!quote]- SQL과 결과: 표를 만들고 읽은 줄 비교하기 (MySQL)
>
> ```sql
> -- [17-04] MySQL (성능 DB) (변동)
> DROP INDEX rental_day ON rental;  -- 앞 절의 연습용 인덱스를 지워요
>
> CREATE TABLE locker_log (
>     log_id    INTEGER PRIMARY KEY,
>     locker_no VARCHAR(10) NOT NULL,
>     KEY (locker_no)
> );
> INSERT INTO locker_log
> SELECT ROW_NUMBER() OVER (ORDER BY tenant_id, rental_id),
>        CAST(MOD(CAST(SUBSTR(rental_id, 2) AS UNSIGNED), 5000) AS CHAR)
> FROM rental;
> ANALYZE TABLE locker_log;
>
> EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = 7;
> EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = '7';
> ```
>
> **실행 결과 17-04** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: count(0)  (cost=11057 rows=1) (actual time=15.1..15.1 rows=1 loops=1)
>     -> Filter: (locker_log.locker_no = 7)  (cost=10057 rows=10001) (actual time=14.2..15.1 rows=20 loops=1)
>         -> Covering index scan on locker_log using locker_no  (cost=10057 rows=100008) (actual time=0.158..9.12 rows=100000 loops=1)
> ```
>
> ```text
> -> Aggregate: count(0)  (cost=4.28 rows=1) (actual time=0.0154..0.0154 rows=1 loops=1)
>     -> Covering index lookup on locker_log using locker_no (locker_no='7')  (cost=2.28 rows=20) (actual time=0.0107..0.0132 rows=20 loops=1)
> ```

**SQL: 숫자 7로 찾으면 무엇이 걸리나 (MySQL)**

```sql
-- [17-05] MySQL (성능 DB)
INSERT INTO locker_log VALUES (200001, '07'), (200002, '7호'), (200003, ' 7');
SELECT locker_no, COUNT(*) AS row_count
FROM locker_log WHERE locker_no = 7
GROUP BY locker_no ORDER BY row_count DESC, locker_no;
SELECT locker_no, COUNT(*) AS row_count
FROM locker_log WHERE locker_no = '7' GROUP BY locker_no;
```

**실행 결과 17-05** · MySQL 8.4.13에서 직접 실행

| locker_no | row_count |
|---|---:|
| 7 | 20 |
|  7 | 1 |
| 07 | 1 |
| 7호 | 1 |

```text
경고: Warning 1292: Truncated incorrect DOUBLE value: '7호'
```

| locker_no | row_count |
|---|---:|
| 7 | 20 |

둘째 줄의 7은 앞에 빈칸이 있는 `' 7'`이에요. 화면에서는 똑같아 보여서 더 찾기 어려워요.

> [!quote]- SQL과 결과: PostgreSQL의 오류, 그리고 `7`과 `7.0`
>
> ```sql
> -- [17-06] PostgreSQL (성능 DB) (변동) (PostgreSQL 오류 예상)
> DROP INDEX rental_day;  -- 앞 절의 연습용 인덱스를 지워요
>
> CREATE TABLE locker_log AS
> SELECT i AS log_id, i % 5000 AS locker_no, repeat('x', 40) AS memo
> FROM generate_series(1, 100000) AS g(i);
> CREATE INDEX locker_log_no ON locker_log (locker_no);
> ANALYZE locker_log;
>
> SELECT COUNT(*) FROM rental WHERE rider_id = 258;
> EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = 7;
> EXPLAIN ANALYZE SELECT COUNT(*) FROM locker_log WHERE locker_no = 7.0;
> ```
>
> **실행 결과 17-06** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> ERROR:  operator does not exist: character varying = integer
> HINT:  No operator matches the given name and argument types. You might need to
>     add explicit type casts.
> (SQLSTATE 42883)
> ```
>
> ```text
> Aggregate  (cost=76.61..76.62 rows=1 width=8) (actual time=0.083..0.084 rows=1 loops=1)
>   ->  Bitmap Heap Scan on locker_log  (cost=4.45..76.56 rows=20 width=0) (actual time=0.050..0.077 rows=20 loops=1)
>         Recheck Cond: (locker_no = 7)
>         Heap Blocks: exact=20
>         ->  Bitmap Index Scan on locker_log_no  (cost=0.00..4.44 rows=20 width=0) (actual time=0.040..0.040 rows=20 loops=1)
>               Index Cond: (locker_no = 7)
> Planning Time: 0.139 ms
> Execution Time: 0.107 ms
> ```
>
> ```text
> Aggregate  (cost=2589.25..2589.26 rows=1 width=8) (actual time=10.124..10.125 rows=1 loops=1)
>   ->  Seq Scan on locker_log  (cost=0.00..2588.00 rows=500 width=0) (actual time=0.011..10.116 rows=20 loops=1)
>         Filter: ((locker_no)::numeric = 7.0)
>         Rows Removed by Filter: 99980
> Planning Time: 0.058 ms
> Execution Time: 10.138 ms
> ```

### 17.4 앞이 비어 있는 검색어는 구간이 될 수 없어요

![[DB-17_시작과_끝.svg]]

**PostgreSQL에서는 앞이 채워진 `'U25%'`도 기본 인덱스로 구간을 못 좁혔어요.** 이 DB의 정렬 규칙(collation)이 `en_US.utf8`이라 대소문자와 기호를 사람의 사전처럼 섞어 정렬해요. 그러면 "U25로 시작하는 낱말"이 한 덩어리로 모여 있다는 보장이 없어요.

- 글자를 코드 순서대로 비교하는 `varchar_pattern_ops` 인덱스를 따로 만들면 돼요.
- 정렬 규칙이 `C`인 DB라면 기본 인덱스로도 돼요.

**"가운데에 포함된" 검색이 꼭 필요하면** 인덱스의 종류를 바꿔야 해요. 전문 검색 인덱스나 `pg_trgm`이 후보예요([[DB-4부_SQL_아래에서_일어나는_일#14.9 B-트리가 안 맞는 질문에는 다른 인덱스가 있어요|14.9절]]). 그 전에 "앞부분 검색이면 되는가"를 화면 기획과 상의하는 편이 싸요.

> [!quote]- SQL과 결과: 앞이 채워진 검색어와 빈 검색어 (MySQL)
>
> ```sql
> -- [17-07] MySQL (성능 DB) (변동)
> CREATE INDEX rental_rider ON rental (rider_id);
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE 'U25%';
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE '%25';
> ```
>
> **실행 결과 17-07** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Aggregate: count(0)  (cost=365 rows=1) (actual time=0.347..0.347 rows=1 loops=1)
>     -> Filter: (rental.rider_id like 'U25%')  (cost=254 rows=1111) (actual time=0.0257..0.293 rows=1111 loops=1)
>         -> Covering index range scan on rental using rental_rider over ('U25' <= rider_id <= 'U25????????????????????????????????????????????????????????????????????????????????????')  (cost=254 rows=1111) (actual time=0.024..0.191 rows=1111 loops=1)
> ```
>
> ```text
> -> Aggregate: count(0)  (cost=10789 rows=1) (actual time=26.9..26.9 rows=1 loops=1)
>     -> Filter: (rental.rider_id like '%25')  (cost=9720 rows=10683) (actual time=0.89..26.8 rows=1003 loops=1)
>         -> Covering index scan on rental using rental_rider  (cost=9720 rows=96160) (actual time=0.0634..19.2 rows=100000 loops=1)
> ```

> [!quote]- SQL과 결과: `varchar_pattern_ops` 인덱스를 만들기 전과 뒤 (PostgreSQL)
>
> ```sql
> -- [17-08] PostgreSQL (성능 DB) (변동)
> CREATE INDEX rental_rider ON rental (rider_id);
> VACUUM ANALYZE rental;
> SELECT datcollate FROM pg_database WHERE datname = current_database();
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE 'U25%';
> CREATE INDEX rental_rider_prefix ON rental (rider_id varchar_pattern_ops);
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental WHERE rider_id LIKE 'U25%';
> ```
>
> **실행 결과 17-08** · PostgreSQL 17.12에서 직접 실행
>
> | datcollate |
> |---|
> | en_US.utf8 |
>
> ```text
> Aggregate  (cost=2100.77..2100.78 rows=1 width=8) (actual time=6.332..6.333 rows=1 loops=1)
>   ->  Index Only Scan using rental_rider on rental  (cost=0.29..2098.29 rows=991 width=0) (actual time=1.086..6.278 rows=1111 loops=1)
>         Filter: ((rider_id)::text ~~ 'U25%'::text)
>         Rows Removed by Filter: 98889
>         Heap Fetches: 0
> Planning Time: 0.098 ms
> Execution Time: 6.348 ms
> ```
>
> ```text
> Aggregate  (cost=28.64..28.65 rows=1 width=8) (actual time=0.161..0.162 rows=1 loops=1)
>   ->  Index Only Scan using rental_rider_prefix on rental  (cost=0.29..26.16 rows=991 width=0) (actual time=0.021..0.112 rows=1111 loops=1)
>         Index Cond: ((rider_id ~>=~ 'U25'::text) AND (rider_id ~<~ 'U26'::text))
>         Filter: ((rider_id)::text ~~ 'U25%'::text)
>         Heap Fetches: 0
> Planning Time: 0.204 ms
> Execution Time: 0.180 ms
> ```
>
> 첫 계획에는 `Index Cond`가 없고 `Filter`만 있어요. 인덱스를 통째로 읽었다는 뜻이에요.

### 17.5 달력을 이을 때는 달력 쪽에서 계산해요

하루 단위 통계에서는 날짜표(달력)에 대여를 이어 붙이는 일이 많아요([[DB-3부_여러_테이블에서_정확한_답_구하기#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?|11장]]).

| 이은 방법 | 읽은 대여 (MySQL) |
|---|---:|
| `CAST(r.started_utc AS DATE) = c.day_utc` | 100,000줄 |
| `r.started_utc >= c.day_utc`와 다음 날보다 작다는 조건 | 하루 1,000줄씩 일곱 번 |

PostgreSQL에서는 뜻밖의 결과가 나왔어요. 달력 표를 만든 직후에, 통계를 만들지 않고 실행한 거예요.

![[DB-17_통계가_없으면.svg]]

통계가 없는 새 표를 2,550줄로 짐작하는 바람에 비용이 백만 가까이로 부풀어 기계어 번역까지 켜졌어요([[#16.5 반복 횟수를 곱하지 않으면 범인을 놓쳐요|16.5절]]). `ANALYZE calendar` 뒤에는 추정이 7줄로 맞고 JIT도 사라졌어요. SQL을 바르게 고쳤어도 **통계가 없으면 이득이 가려질 수 있어요.** 임시로 만든 표를 조인에 쓰기 전에는 `ANALYZE`를 한 번 해 주세요.

**SQL: 달력 쪽에서 하루의 시작과 끝을 계산하기**

```sql
-- (발췌)
FROM calendar AS c
LEFT JOIN rental AS r
       ON r.started_utc >= c.day_utc
      AND r.started_utc <  c.day_utc + INTERVAL '1' DAY
GROUP BY c.day_utc;
```

> [!quote]- SQL과 결과: MySQL의 두 계획
>
> ```sql
> -- [17-09] MySQL (성능 DB) (변동)
> CREATE TABLE calendar (day_utc DATE PRIMARY KEY);
> INSERT INTO calendar VALUES
>     ('2026-02-01'), ('2026-02-02'), ('2026-02-03'), ('2026-02-04'), ('2026-02-05'), ('2026-02-06'), ('2026-02-07');
>
> -- 대여의 시작 시각에 함수를 씌워요
> EXPLAIN ANALYZE
> SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
> FROM calendar AS c
> LEFT JOIN rental AS r ON CAST(r.started_utc AS DATE) = c.day_utc
> GROUP BY c.day_utc;
>
> -- 달력 쪽에서 하루의 시작과 끝을 계산해요
> EXPLAIN ANALYZE
> SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
> FROM calendar AS c
> LEFT JOIN rental AS r
>        ON r.started_utc >= c.day_utc
>       AND r.started_utc <  c.day_utc + INTERVAL '1' DAY
> GROUP BY c.day_utc;
> ```
>
> **실행 결과 17-09** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Table scan on <temporary>  (actual time=41.4..41.4 rows=7 loops=1)
>     -> Aggregate using temporary table  (actual time=41.4..41.4 rows=7 loops=1)
>         -> Left hash join (cast(r.started_utc as date) = c.day_utc)  (cost=68805 rows=673120) (actual time=33.6..40.2 rows=7000 loops=1)
>             -> Covering index scan on c using PRIMARY  (cost=0.95 rows=7) (actual time=0.00823..0.0139 rows=7 loops=1)
>             -> Hash
>                 -> Covering index scan on r using rental_started  (cost=1389 rows=96160) (actual time=0.0959..14.7 rows=100000 loops=1)
> ```
>
> ```text
> -> Group aggregate: count(r.rental_id)  (cost=134729 rows=7) (actual time=2.27..6.29 rows=7 loops=1)
>     -> Nested loop left join  (cost=67417 rows=673120) (actual time=0.0816..5.87 rows=7000 loops=1)
>         -> Covering index scan on c using PRIMARY  (cost=0.95 rows=7) (actual time=0.0132..0.0207 rows=7 loops=1)
>         -> Filter: ((r.started_utc >= cast(c.day_utc as datetime)) and (r.started_utc < cast((c.day_utc + interval '1' day) as datetime)))  (cost=1389 rows=96160) (actual time=0.0303..0.769 rows=1000 loops=7)
>             -> Index range scan on r (re-planned for each iteration)  (cost=1389 rows=96160) (actual time=0.0293..0.5 rows=1000 loops=7)
> ```
>
> `re-planned for each iteration`은 날짜가 바뀔 때마다 읽을 구간을 새로 정한다는 뜻이에요.

> [!quote]- SQL과 결과: PostgreSQL의 세 계획
>
> ```sql
> -- [17-10] PostgreSQL (성능 DB) (변동)
> CREATE TABLE calendar (day_utc DATE PRIMARY KEY);
> INSERT INTO calendar VALUES
>     ('2026-02-01'), ('2026-02-02'), ('2026-02-03'), ('2026-02-04'), ('2026-02-05'), ('2026-02-06'), ('2026-02-07');
>
> EXPLAIN ANALYZE
> SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
> FROM calendar AS c
> LEFT JOIN rental AS r ON CAST(r.started_utc AS DATE) = c.day_utc
> GROUP BY c.day_utc;
>
> EXPLAIN ANALYZE
> SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
> FROM calendar AS c
> LEFT JOIN rental AS r
>        ON r.started_utc >= c.day_utc
>       AND r.started_utc <  c.day_utc + INTERVAL '1' DAY
> GROUP BY c.day_utc;
>
> ANALYZE calendar;  -- 달력이 일곱 줄뿐이라는 것을 알려 줘요
> EXPLAIN ANALYZE
> SELECT c.day_utc, COUNT(r.rental_id) AS rental_count
> FROM calendar AS c
> LEFT JOIN rental AS r
>        ON r.started_utc >= c.day_utc
>       AND r.started_utc <  c.day_utc + INTERVAL '1' DAY
> GROUP BY c.day_utc;
> ```
>
> **실행 결과 17-10** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> HashAggregate  (cost=2767.85..2793.35 rows=2550 width=12) (actual time=18.464..18.481 rows=7 loops=1)
>   Group Key: c.day_utc
>   Batches: 1  Memory Usage: 121kB
>   ->  Hash Right Join  (cost=67.38..2267.85 rows=100000 width=12) (actual time=5.925..17.716 rows=7000 loops=1)
>         Hash Cond: ((r.started_utc)::date = c.day_utc)
>         ->  Seq Scan on rental r  (cost=0.00..1925.00 rows=100000 width=16) (actual time=0.002..6.252 rows=100000 loops=1)
>         ->  Hash  (cost=35.50..35.50 rows=2550 width=4) (actual time=0.007..0.008 rows=7 loops=1)
>               Buckets: 4096  Batches: 1  Memory Usage: 33kB
>               ->  Seq Scan on calendar c  (cost=0.00..35.50 rows=2550 width=4) (actual time=0.004..0.004 rows=7 loops=1)
> Planning Time: 0.130 ms
> Execution Time: 18.513 ms
> ```
>
> ```text
> GroupAggregate  (cost=0.45..997218.32 rows=2550 width=12) (actual time=113.194..115.800 rows=7 loops=1)
>   Group Key: c.day_utc
>   ->  Nested Loop Left Join  (cost=0.45..855526.15 rows=28333333 width=12) (actual time=112.900..115.285 rows=7000 loops=1)
>         ->  Index Only Scan using calendar_pkey on calendar c  (cost=0.15..86.41 rows=2550 width=4) (actual time=0.032..0.039 rows=7 loops=1)
>               Heap Fetches: 7
>         ->  Index Scan using rental_started on rental r  (cost=0.29..224.36 rows=11111 width=16) (actual time=0.021..0.216 rows=1000 loops=7)
>               Index Cond: ((started_utc >= c.day_utc) AND (started_utc < (c.day_utc + '1 day'::interval day)))
> Planning Time: 0.250 ms
> JIT:
>   Functions: 9
>   Options: Inlining true, Optimization true, Expressions true, Deforming true
>   Timing: Generation 0.330 ms (Deform 0.096 ms), Inlining 50.325 ms, Optimization 36.097 ms, Emission 26.380 ms, Total 113.132 ms
> Execution Time: 131.935 ms
> ```
>
> ```text
> GroupAggregate  (cost=0.43..5376.57 rows=7 width=12) (actual time=0.290..1.895 rows=7 loops=1)
>   Group Key: c.day_utc
>   ->  Nested Loop Left Join  (cost=0.43..4987.61 rows=77778 width=12) (actual time=0.027..1.405 rows=7000 loops=1)
>         ->  Index Only Scan using calendar_pkey on calendar c  (cost=0.13..12.24 rows=7 width=4) (actual time=0.007..0.008 rows=7 loops=1)
>               Heap Fetches: 7
>         ->  Index Scan using rental_started on rental r  (cost=0.29..599.66 rows=11111 width=16) (actual time=0.006..0.107 rows=1000 loops=7)
>               Index Cond: ((started_utc >= c.day_utc) AND (started_utc < (c.day_utc + '1 day'::interval day)))
> Planning Time: 0.203 ms
> Execution Time: 1.917 ms
> ```

> [!warning] `BETWEEN`으로 하루를 쓰지 마세요
> `BETWEEN '2026-02-01' AND '2026-02-02'`는 끝값을 포함해서 2월 2일 0시 정각의 대여까지 들어와요. `BETWEEN '2026-02-01 00:00:00' AND '2026-02-01 23:59:59'`는 59초와 0초 사이의 대여를 빠뜨려요. **시작은 포함하고 끝은 포함하지 않는** `>=`와 `<`가 가장 안전해요.

### 17.6 OR은 두 갈래 길이에요

![[DB-17_OR의_두_갈래.svg]]

두 제품 모두 양쪽을 따로 찾아 합치고, **두 조건에 모두 맞는 줄이 두 번 나오지 않게** 줄의 위치로 중복을 없애요. MySQL은 이 방법을 인덱스 병합(index merge)이라고 부르고, PostgreSQL 계획에는 `BitmapOr`로 나와요.

같은 열의 `OR`은 `IN`으로 쓰면 읽기 쉽고, 두 제품 모두 구간 몇 개로 처리해요.

> [!quote]- SQL과 결과: 두 갈래에 인덱스가 있을 때와 한쪽만 있을 때
>
> ```sql
> -- [17-11] 공통 (성능 DB) (변동)
> EXPLAIN ANALYZE SELECT rental_id, fee_krw FROM rental
> WHERE rider_id = 'U258' OR started_utc = '2026-02-01 00:00:00';
> EXPLAIN ANALYZE SELECT rental_id, fee_krw FROM rental
> WHERE rider_id = 'U258' OR fee_krw = 777;
> ```
>
> **실행 결과 17-11** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Filter: ((rental.rider_id = 'U258') or (rental.started_utc = TIMESTAMP'2026-02-01 00:00:00'))  (cost=55.5 rows=103) (actual time=0.0648..0.481 rows=103 loops=1)
>     -> Deduplicate rows sorted by row ID  (cost=55.5 rows=103) (actual time=0.0628..0.465 rows=103 loops=1)
>         -> Index range scan on rental using rental_rider over (rider_id = 'U258')  (cost=13.9 rows=101) (actual time=0.0359..0.0695 rows=101 loops=1)
>         -> Index range scan on rental using rental_started over (started_utc = '2026-02-01 00:00:00')  (cost=1.22 rows=2) (actual time=0.00981..0.0109 rows=2 loops=1)
> ```
>
> ```text
> -> Filter: ((rental.rider_id = 'U258') or (rental.fee_krw = 777))  (cost=9720 rows=9702) (actual time=0.133..26.3 rows=101 loops=1)
>     -> Table scan on rental  (cost=9720 rows=96160) (actual time=0.065..17 rows=100000 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Bitmap Heap Scan on rental  (cost=9.40..304.70 rows=102 width=12) (actual time=0.030..0.204 rows=103 loops=1)
>   Recheck Cond: (((rider_id)::text = 'U258'::text) OR (started_utc = '2026-02-01 00:00:00'::timestamp without time zone))
>   Heap Blocks: exact=102
>   ->  BitmapOr  (cost=9.40..9.40 rows=102 width=0) (actual time=0.014..0.014 rows=0 loops=1)
>         ->  Bitmap Index Scan on rental_rider_prefix  (cost=0.00..5.04 rows=100 width=0) (actual time=0.010..0.010 rows=101 loops=1)
>               Index Cond: ((rider_id)::text = 'U258'::text)
>         ->  Bitmap Index Scan on rental_started  (cost=0.00..4.31 rows=2 width=0) (actual time=0.003..0.003 rows=2 loops=1)
>               Index Cond: (started_utc = '2026-02-01 00:00:00'::timestamp without time zone)
> Planning Time: 0.093 ms
> Execution Time: 0.247 ms
> ```
>
> ```text
> Seq Scan on rental  (cost=0.00..2425.00 rows=100 width=12) (actual time=0.027..8.530 rows=101 loops=1)
>   Filter: (((rider_id)::text = 'U258'::text) OR (fee_krw = 777))
>   Rows Removed by Filter: 99899
> Planning Time: 0.039 ms
> Execution Time: 8.545 ms
> ```

#### UNION으로 나누면 답이 바뀌기 쉬워요

옵티마이저가 병합을 안 골라 줄 때 `OR`을 두 조회로 나누기도 해요. "꼬리표가 빨강이거나 주인이 민지"인 줄을 네 방법으로 나눠 봤어요.

![[DB-17_OR을_나누면.svg]]

| 방법 | 무엇이 틀렸나 |
|---|---|
| `UNION ALL` | 빨강이면서 민지인 두 줄이 두 번 나왔어요 |
| `UNION` | 원래 두 번 있던 (빨강, 민지)를 한 줄로 합쳤어요 |
| `NOT`으로 제외 | 꼬리표가 NULL인 민지의 줄이 `<>` 비교에서 빠졌어요 |
| NULL까지 처리 | 맞아요 |

**기본키를 함께 조회하는지**가 기준이에요. 줄마다 다른 값이 결과에 들어 있으면 원래 중복이 없으니, `UNION`이 없앤 것은 두 갈래의 겹침뿐이라 답이 맞아요.

> [!quote]- SQL과 결과: 작은 표에서 다섯 방법의 줄 수 세기
>
> ```sql
> -- [17-12] 공통 (성능 DB)
> CREATE TABLE memo (tag VARCHAR(10), owner VARCHAR(10));
> INSERT INTO memo VALUES
>     ('빨강', '민지'), ('빨강', '민지'), ('빨강', '준호'),
>     ('파랑', '민지'), ('파랑', NULL), (NULL, '민지');
>
> SELECT 'OR' AS how, COUNT(*) AS row_count
> FROM memo WHERE tag = '빨강' OR owner = '민지'
> UNION ALL
> SELECT 'UNION ALL', COUNT(*) FROM (
>     SELECT tag, owner FROM memo WHERE tag = '빨강'
>     UNION ALL
>     SELECT tag, owner FROM memo WHERE owner = '민지') AS a
> UNION ALL
> SELECT 'UNION', COUNT(*) FROM (
>     SELECT tag, owner FROM memo WHERE tag = '빨강'
>     UNION
>     SELECT tag, owner FROM memo WHERE owner = '민지') AS b
> UNION ALL
> SELECT 'NOT으로 제외', COUNT(*) FROM (
>     SELECT tag, owner FROM memo WHERE tag = '빨강'
>     UNION ALL
>     SELECT tag, owner FROM memo
>     WHERE owner = '민지' AND tag <> '빨강') AS c
> UNION ALL
> SELECT 'NULL까지 처리', COUNT(*) FROM (
>     SELECT tag, owner FROM memo WHERE tag = '빨강'
>     UNION ALL
>     SELECT tag, owner FROM memo
>     WHERE owner = '민지' AND (tag <> '빨강' OR tag IS NULL)) AS d;
> ```
>
> **실행 결과 17-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | how | row_count |
> |---|---:|
> | OR | 5 |
> | UNION ALL | 7 |
> | UNION | 4 |
> | NOT으로 제외 | 4 |
> | NULL까지 처리 | 5 |

### 17.7 묶을 것은 먼저 묶고, 거를 것은 먼저 걸러요

대여소별 건수와 금액에 대여소 이름을 붙여요. 먼저 묶으면 이름을 네 줄에만 붙이면 돼요.

![[DB-17_먼저_묶기.svg]]

MySQL이 느려진 까닭은 계획 맨 아래에 있어요. 묶는 순서를 얻으려고 `(tenant_id, station_id)` 인덱스를 처음부터 끝까지 읽었는데, 이 인덱스에는 `fee_krw`가 없어요. 줄마다 테이블을 다시 찾아가는 **100,000번의 왕복**이 조인을 아낀 것보다 비쌌어요.

"먼저 묶기가 빠르다"는 규칙이 아니라 **가설**이에요. 이을 표가 크거나 조인이 줄을 불릴수록 이득이 크고, 이번처럼 상대가 네 줄짜리면 손해일 수도 있어요. 다만 "줄이 불어나 합계가 틀리는" 문제는 함께 막아 줘요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]).

> [!quote]- SQL과 결과: 이름부터 붙이기와 묶기부터 하기
>
> ```sql
> -- [17-13] 공통 (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT s.name_ko, COUNT(*) AS rental_count, SUM(r.fee_krw) AS fee_sum
> FROM rental AS r
> JOIN station AS s
>   ON s.tenant_id = r.tenant_id AND s.station_id = r.station_id
> GROUP BY s.tenant_id, s.station_id, s.name_ko;
>
> EXPLAIN ANALYZE
> SELECT s.name_ko, g.rental_count, g.fee_sum
> FROM (
>     SELECT tenant_id, station_id,
>            COUNT(*) AS rental_count, SUM(fee_krw) AS fee_sum
>     FROM rental
>     GROUP BY tenant_id, station_id
> ) AS g
> JOIN station AS s
>   ON s.tenant_id = g.tenant_id AND s.station_id = g.station_id;
> ```
>
> **실행 결과 17-13** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Table scan on <temporary>  (actual time=137..137 rows=4 loops=1)
>     -> Aggregate using temporary table  (actual time=137..137 rows=4 loops=1)
>         -> Nested loop inner join  (cost=43376 rows=96160) (actual time=0.0576..67 rows=100000 loops=1)
>             -> Table scan on r  (cost=9720 rows=96160) (actual time=0.0508..24.9 rows=100000 loops=1)
>             -> Single-row index lookup on s using PRIMARY (tenant_id=r.tenant_id, station_id=r.station_id)  (cost=0.25 rows=1) (actual time=193e-6..227e-6 rows=1 loops=100000)
> ```
>
> ```text
> -> Nested loop inner join  (cost=963 rows=12) (actual time=188..188 rows=4 loops=1)
>     -> Table scan on s  (cost=0.65 rows=4) (actual time=0.0283..0.0334 rows=4 loops=1)
>     -> Index lookup on g using <auto_key0> (tenant_id=s.tenant_id, station_id=s.station_id)  (cost=19337..19601 rows=962) (actual time=47..47 rows=1 loops=4)
>         -> Materialize  (cost=19337..19337 rows=3) (actual time=188..188 rows=4 loops=1)
>             -> Group aggregate: count(0), sum(rental.fee_krw)  (cost=19336 rows=3) (actual time=88.9..188 rows=4 loops=1)
>                 -> Index scan on rental using tenant_id  (cost=9720 rows=96160) (actual time=0.865..177 rows=100000 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> HashAggregate  (cost=3757.35..3757.37 rows=2 width=29) (actual time=47.871..47.877 rows=4 loops=1)
>   Group Key: s.tenant_id, s.station_id
>   Batches: 1  Memory Usage: 24kB
>   ->  Hash Join  (cost=1.10..2757.35 rows=100000 width=17) (actual time=0.014..30.488 rows=100000 loops=1)
>         Hash Cond: (((r.tenant_id)::text = (s.tenant_id)::text) AND ((r.station_id)::text = (s.station_id)::text))
>         ->  Seq Scan on rental r  (cost=0.00..1925.00 rows=100000 width=9) (actual time=0.003..5.866 rows=100000 loops=1)
>         ->  Hash  (cost=1.04..1.04 rows=4 width=13) (actual time=0.006..0.009 rows=4 loops=1)
>               Buckets: 1024  Batches: 1  Memory Usage: 9kB
>               ->  Seq Scan on station s  (cost=0.00..1.04 rows=4 width=13) (actual time=0.002..0.004 rows=4 loops=1)
> Planning Time: 0.229 ms
> Execution Time: 47.908 ms
> ```
>
> ```text
> Hash Join  (cost=2925.14..2926.20 rows=1 width=24) (actual time=27.190..27.195 rows=4 loops=1)
>   Hash Cond: (((s.tenant_id)::text = (g.tenant_id)::text) AND ((s.station_id)::text = (g.station_id)::text))
>   ->  Seq Scan on station s  (cost=0.00..1.04 rows=4 width=13) (actual time=0.006..0.007 rows=4 loops=1)
>   ->  Hash  (cost=2925.08..2925.08 rows=4 width=21) (actual time=27.178..27.179 rows=4 loops=1)
>         Buckets: 1024  Batches: 1  Memory Usage: 9kB
>         ->  Subquery Scan on g  (cost=2925.00..2925.08 rows=4 width=21) (actual time=27.168..27.171 rows=4 loops=1)
>               ->  HashAggregate  (cost=2925.00..2925.04 rows=4 width=21) (actual time=27.166..27.168 rows=4 loops=1)
>                     Group Key: rental.tenant_id, rental.station_id
>                     Batches: 1  Memory Usage: 24kB
>                     ->  Seq Scan on rental  (cost=0.00..1925.00 rows=100000 width=9) (actual time=0.002..6.033 rows=100000 loops=1)
> Planning Time: 0.187 ms
> Execution Time: 27.229 ms
> ```

#### 줄에 거는 조건은 HAVING이 아니라 WHERE에 둬요

이용자 한 명의 대여 수를 `HAVING rider_id = 'U258'`로 구하면 두 제품이 다르게 움직여요.

| | 한 일 | 읽은 줄 |
|---|---|---:|
| MySQL | 이용자 997명을 다 묶은 뒤에 996명을 버렸어요 | 100,000 |
| PostgreSQL | 조건을 `WHERE`로 옮겨서 읽었어요 | 101 |

MySQL 문서는 `HAVING`이 거의 마지막에 최적화 없이 적용되니, `WHERE`에 둘 조건을 `HAVING`에 두지 말라고 적어요.

> [!quote]- SQL과 결과: `HAVING`에 적은 이용자 조건
>
> ```sql
> -- [17-14] 공통 (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT rider_id, COUNT(*) AS ride_count FROM rental
> WHERE ride_state = 'CLOSED'
> GROUP BY rider_id
> HAVING rider_id = 'U258';
> ```
>
> **실행 결과 17-14** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Filter: (rental.rider_id = 'U258')  (cost=10682 rows=1001) (actual time=38.6..320 rows=1 loops=1)
>     -> Group aggregate: count(0)  (cost=10682 rows=1001) (actual time=1.04..319 rows=997 loops=1)
>         -> Filter: (rental.ride_state = 'CLOSED')  (cost=9720 rows=9616) (actual time=1.02..310 rows=90000 loops=1)
>             -> Index scan on rental using rental_rider  (cost=9720 rows=96160) (actual time=1.01..297 rows=100000 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> GroupAggregate  (cost=5.07..295.47 rows=1 width=12) (actual time=0.136..0.137 rows=1 loops=1)
>   ->  Bitmap Heap Scan on rental  (cost=5.07..295.23 rows=90 width=4) (actual time=0.026..0.130 rows=91 loops=1)
>         Recheck Cond: ((rider_id)::text = 'U258'::text)
>         Filter: ((ride_state)::text = 'CLOSED'::text)
>         Rows Removed by Filter: 10
>         Heap Blocks: exact=101
>         ->  Bitmap Index Scan on rental_rider_prefix  (cost=0.00..5.04 rows=100 width=0) (actual time=0.011..0.011 rows=101 loops=1)
>               Index Cond: ((rider_id)::text = 'U258'::text)
> Planning Time: 0.193 ms
> Execution Time: 0.155 ms
> ```

### 17.8 필요한 열만 달라고 해도 읽는 페이지는 그대로예요

행 저장 방식에서는 한 줄이 페이지에 통째로 있어서, 전체를 읽을 때 페이지 수가 줄지 않아요.

![[DB-17_열을_줄이면.svg]]

그래도 이득이 셋 있어요. 셋째가 튜닝에서 가장 커요.

1. 글자로 바꾸고 보낼 양이 줄어요. 네트워크 전송과 애플리케이션의 메모리까지 더하면 차이는 더 벌어져요.
2. 본문 글이나 JSON처럼 따로 저장된 큰 값을 꺼내지 않아요.
3. 필요한 열이 모두 인덱스에 있으면 **테이블에 아예 안 가요.**

`(rider_id, started_utc)` 인덱스 하나를 두고 달라는 열만 바꿔 봤어요.

| 달라는 열 | MySQL | PostgreSQL |
|---|---|---|
| `SELECT *` | 인덱스를 거꾸로 읽고, 테이블로 101번 왕복 | 비트맵으로 모아 읽고 다시 정렬 |
| `rider_id, started_utc` | 왕복이 사라짐(`Covering`) | `Index Only Scan`으로 바뀜 |

> [!quote]- SQL과 결과: 보낼 글자로 바꾸는 시간과 양 (PostgreSQL)
>
> ```sql
> -- [17-15] PostgreSQL (성능 DB) (변동)
> EXPLAIN (ANALYZE, BUFFERS, SERIALIZE)
> SELECT * FROM rental WHERE tenant_id = 'A';
> EXPLAIN (ANALYZE, BUFFERS, SERIALIZE)
> SELECT rental_id FROM rental WHERE tenant_id = 'A';
> ```
>
> **실행 결과 17-15** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Seq Scan on rental  (cost=0.00..2175.00 rows=80447 width=35) (actual time=0.006..8.791 rows=80000 loops=1)
>   Filter: ((tenant_id)::text = 'A'::text)
>   Rows Removed by Filter: 20000
>   Buffers: shared hit=925
> Planning Time: 0.040 ms
> Serialization: time=25.008 ms  output=5653kB  format=text
> Execution Time: 40.592 ms
> ```
>
> ```text
> Seq Scan on rental  (cost=0.00..2175.00 rows=80447 width=8) (actual time=0.023..9.551 rows=80000 loops=1)
>   Filter: ((tenant_id)::text = 'A'::text)
>   Rows Removed by Filter: 20000
>   Buffers: shared hit=925
> Planning Time: 0.069 ms
> Serialization: time=6.411 ms  output=1016kB  format=text
> Execution Time: 22.405 ms
> ```

> [!quote]- SQL과 결과: 달라는 열에 따라 달라지는 계획
>
> ```sql
> -- [17-16] 공통 (성능 DB) (변동)
> CREATE INDEX rental_rider_started ON rental (rider_id, started_utc);
> EXPLAIN ANALYZE SELECT * FROM rental
> WHERE rider_id = 'U258' ORDER BY started_utc DESC;
> EXPLAIN ANALYZE SELECT rider_id, started_utc FROM rental
> WHERE rider_id = 'U258' ORDER BY started_utc DESC;
> ```
>
> **실행 결과 17-16** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Index lookup on rental using rental_rider_started (rider_id='U258') (reverse)  (cost=35.4 rows=101) (actual time=0.108..0.549 rows=101 loops=1)
> ```
>
> ```text
> -> Covering index lookup on rental using rental_rider_started (rider_id='U258') (reverse)  (cost=13.9 rows=101) (actual time=0.0143..0.0527 rows=101 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Sort  (cost=298.30..298.55 rows=100 width=35) (actual time=0.180..0.188 rows=101 loops=1)
>   Sort Key: started_utc DESC
>   Sort Method: quicksort  Memory: 31kB
>   ->  Bitmap Heap Scan on rental  (cost=5.07..294.98 rows=100 width=35) (actual time=0.030..0.154 rows=101 loops=1)
>         Recheck Cond: ((rider_id)::text = 'U258'::text)
>         Heap Blocks: exact=101
>         ->  Bitmap Index Scan on rental_rider_prefix  (cost=0.00..5.04 rows=100 width=0) (actual time=0.012..0.012 rows=101 loops=1)
>               Index Cond: ((rider_id)::text = 'U258'::text)
> Planning Time: 0.274 ms
> Execution Time: 0.212 ms
> ```
>
> ```text
> Index Only Scan Backward using rental_rider_started on rental  (cost=0.42..6.17 rows=100 width=12) (actual time=0.048..0.058 rows=101 loops=1)
>   Index Cond: (rider_id = 'U258'::text)
>   Heap Fetches: 0
> Planning Time: 0.096 ms
> Execution Time: 0.071 ms
> ```

### 17.9 틀려 보기: 빨라졌는데 답이 달라졌어요

요금이 500원보다 적거나 아직 없는 대여를 찾는 조회예요. 열에 함수가 씌워져 있어서 벗겼어요.

![[DB-17_답이_달라졌어요.svg]]

함수를 벗길 때는 그 함수가 **NULL을 어떻게 다뤘는지**까지 옮겨야 해요([[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?|05장]]).

**SQL: 원래 조회, 틀리게 고친 것, 맞게 고친 것**

```sql
-- [17-17] 공통 (성능 DB)
SELECT COUNT(*) AS original  FROM rental WHERE COALESCE(fee_krw, 0) < 500;
SELECT COUNT(*) AS wrong_fix FROM rental WHERE fee_krw < 500;
SELECT COUNT(*) AS right_fix FROM rental
WHERE fee_krw < 500 OR fee_krw IS NULL;
```

**실행 결과 17-17** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음

| original |
|---:|
| 10000 |

| wrong_fix |
|---:|
| 0 |

| right_fix |
|---:|
| 10000 |

이 표에는 500원보다 싼 대여가 하나도 없어서 틀린 답이 0건으로 눈에 띄었어요. 몇 건이라도 있었다면 "조금 줄었네" 하고 지나쳤을지 몰라요. 그래서 답을 견주는 확인을 **매번** 해요.

### 17.10 실무로 넓히기

- **한 번에 하나만 바꿔요.** SQL도 고치고 인덱스도 만들고 설정도 바꾸면, 무엇이 효과였는지 몰라서 나머지를 되돌릴 수 없어요.
- **ORM이 만든 SQL도 같은 규칙이에요.** `findByStartedAtBetween`은 끝값을 포함하고, 날짜 함수로 조건을 거는 메서드는 열에 함수를 씌워요. 실제로 나간 SQL을 로그로 꺼내 계획을 봐요.
- **쓰기 쪽으로 계산을 옮기는 값어치.** 하루에 백만 번 읽고 한 번 쓰는 값이면, 쓸 때 계산한 열을 따로 저장하는 편이 싸요. 생성 열(generated column)을 쓰면 두 값이 어긋날 걱정이 줄어요.
- **고칠 필요가 없는 것도 있어요.** 하루 한 번 새벽에 도는 3초짜리 배치보다, 초당 천 번 불리는 5ms짜리 조회가 먼저예요. **한 번의 시간 × 횟수**로 순서를 정해요.

### 17.11 직접 해 보기

- **한국 시각의 하루.** 한국 시각으로 2026년 2월 1일 하루 동안 시작한 대여 수를, `started_utc` 인덱스로 구간을 좁혀 세세요. 아래 느린 조회와 답이 같은지도 확인하세요.

```sql
-- (발췌) MySQL의 느린 꼴
SELECT COUNT(*) FROM rental
WHERE CAST(started_utc + INTERVAL 9 HOUR AS DATE) = '2026-02-01';
```

- **빈 대여소도 0으로.** 대여소마다 2월 첫 주의 대여 수를 구하되 **대여가 없는 대여소도 0으로** 보여야 해요. 아래 조회의 문제를 두 가지 찾고 고치세요.

```sql
-- (발췌) 고칠 조회
SELECT s.name_ko, COUNT(*) AS rental_count
FROM station s LEFT JOIN rental r
  ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
WHERE r.started_utc >= '2026-02-01' AND r.started_utc < '2026-02-08'
GROUP BY s.tenant_id, s.station_id, s.name_ko;
```

- **벗겨도 되는 함수.** `WHERE COALESCE(ride_state, 'OPEN') = 'CLOSED'`에서 `COALESCE`를 벗겨도 될까요? 요금 조회에서 답이 달라진 것과 무엇이 다른지 설명하세요.

> [!success]- 해설: 한국의 2월 1일 0시는 UTC로 1월 31일 15시예요
> ```sql
> -- [17-18] 공통 (성능 DB)
> SELECT COUNT(*) AS kst_day_count FROM rental
> WHERE started_utc >= '2026-01-31 15:00:00'
>   AND started_utc <  '2026-02-01 15:00:00';
> ```
>
> **실행 결과 17-18** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | kst_day_count |
> |---:|
> | 1000 |
>
> ```sql
> -- [17-19] MySQL (성능 DB) (변동)
> SELECT COUNT(*) AS slow_count FROM rental
> WHERE CAST(started_utc + INTERVAL 9 HOUR AS DATE) = '2026-02-01';
> EXPLAIN ANALYZE SELECT COUNT(*) FROM rental
> WHERE started_utc >= '2026-01-31 15:00:00'
>   AND started_utc <  '2026-02-01 15:00:00';
> ```
>
> **실행 결과 17-19** · MySQL 8.4.13에서 직접 실행
>
> | slow_count |
> |---:|
> | 1000 |
>
> ```text
> -> Aggregate: count(0)  (cost=317 rows=1) (actual time=0.509..0.509 rows=1 loops=1)
>     -> Filter: ((rental.started_utc >= TIMESTAMP'2026-01-31 15:00:00') and (rental.started_utc < TIMESTAMP'2026-02-01 15:00:00'))  (cost=217 rows=1000) (actual time=0.033..0.452 rows=1000 loops=1)
>         -> Covering index range scan on rental using rental_started over ('2026-01-31 15:00:00' <= started_utc < '2026-02-01 15:00:00')  (cost=217 rows=1000) (actual time=0.0302..0.228 rows=1000 loops=1)
> ```
>
> 이 데이터는 하루의 대여가 0시부터 16시 38분 사이에 몰려 있어서, 하루의 경계가 9시간 밀려도 앞뒤가 서로 채워 1,000건이에요. 건수가 같은 것만 보고 안심하지 말고 `rental_id`까지 `EXCEPT ALL`로 비교하세요.

> [!success]- 해설: 조건은 `ON`으로, 세는 것은 대여 번호로
> - `LEFT JOIN`으로 이은 `r`의 조건이 `WHERE`에 있어서 대여가 없는 대여소가 사라져요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?|08장]]).
> - `COUNT(*)`는 빈 줄도 1로 세요. `COUNT(r.rental_id)`를 써요.
>
> ```sql
> -- [17-20] 공통 (성능 DB)
> INSERT INTO station VALUES ('A', 'S9', '새 대여소');
> SELECT s.name_ko, COUNT(r.rental_id) AS rental_count
> FROM station AS s
> LEFT JOIN rental AS r
>        ON r.tenant_id = s.tenant_id AND r.station_id = s.station_id
>       AND r.started_utc >= '2026-02-01' AND r.started_utc < '2026-02-08'
> GROUP BY s.tenant_id, s.station_id, s.name_ko
> ORDER BY s.tenant_id, s.station_id;
> ```
>
> **실행 결과 17-20** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | name_ko | rental_count |
> |---|---:|
> | 가람역 | 3360 |
> | 도서관 | 2240 |
> | 새 대여소 | 0 |
> | 강변 | 840 |
> | 나루 | 560 |
>
> "느린 조회"처럼 보이지만 사실 **틀린 조회**예요. 계획을 보기 전에 답부터 맞는지 확인하는 것이 순서예요.

> [!success]- 해설: 대여 상태의 `COALESCE`는 벗겨도 돼요
> NULL은 `'OPEN'`으로 바뀌어 `'CLOSED'`와 같지 않으니 원래도 빠지고, 벗긴 뒤에도 비교가 "모름"이라 빠져요. 게다가 이 표의 `ride_state`는 `NOT NULL`이에요. 요금 조회는 NULL이 조건을 **통과하던** 경우라 벗기면 답이 달라졌어요.

**맞았는지 판정하는 법.** 고친 조회마다 "읽은 줄이 얼마나 줄었는지"와 "양쪽 `EXCEPT ALL`이 0인지"를 한 쌍으로 적었으면 돼요. 한쪽만 있으면 미완성이에요.

더 풀어 보기: [[DB_연습문제#문제 29. 한 달 통계가 느려요|문제 29]]

### 17.12 복습하고 넘어가기

**핵심 세 문장**

1. 튜닝은 답을 저장하는 데서 시작하고, 줄 수와 내용과 순서가 같다는 확인으로 끝나요.
2. 열은 그대로 두고 계산을 상수 쪽으로 옮기면 인덱스로 구간을 좁힐 수 있어요. 타입이 다르면 데이터베이스가 몰래 함수를 씌워요.
3. 줄에 거는 조건은 일찍 거르고, 묶을 수 있으면 먼저 묶고, 필요한 열만 달라고 하되, 효과는 제품마다 재서 확인해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "인덱스 이름이 계획에 나오면 잘 쓴 것이다" | 처음부터 끝까지 읽어도 이름은 나와요. 구간을 좁혔는지 봐요 |
| "`OR`은 무조건 `UNION`으로 바꾼다" | 두 갈래 모두 인덱스가 있으면 합쳐 읽을 수 있고, 바꾸면 중복과 NULL에서 답이 달라지기 쉬워요 |
| "`SELECT *`를 줄이면 읽는 페이지가 준다" | 전체 읽기의 페이지 수는 같아요. 변환과 전송이 줄고, 커버링 인덱스를 쓸 수 있게 돼요 |

**면접 질문.** "인덱스가 있는 열인데 `WHERE` 조건에서 인덱스를 타지 못하는 경우를 말해 보세요." 이어지는 질문: "조건을 고친 뒤 결과가 같은지 어떻게 증명하나요?" 모범 답변은 [[DB_면접_문제집#면접 17. 인덱스가 있는 열인데 WHERE 조건에서 인덱스를 타지 못하는 경우를 말해 보세요.|면접 17]]에 있어요.

**근거.** 글자와 숫자의 비교 규칙은 MySQL 8.4 [Type Conversion in Expression Evaluation](https://dev.mysql.com/doc/refman/8.4/en/type-conversion.html), `HAVING`은 [SELECT Statement](https://dev.mysql.com/doc/refman/8.4/en/select.html), 인덱스 병합은 [Index Merge Optimization](https://dev.mysql.com/doc/refman/8.4/en/index-merge-optimization.html), `EXCEPT ALL`은 [EXCEPT Clause](https://dev.mysql.com/doc/refman/8.4/en/except.html)에서 확인했어요. PostgreSQL은 [Combining Queries](https://www.postgresql.org/docs/17/queries-union.html), [Operator Classes](https://www.postgresql.org/docs/17/indexes-opclass.html)(`varchar_pattern_ops`), [Indexes on Expressions](https://www.postgresql.org/docs/17/indexes-expressional.html), [Combining Multiple Indexes](https://www.postgresql.org/docs/17/indexes-bitmap-scans.html)를 봤어요. `HAVING` 조건을 옮기는지의 차이, `7.0`이 인덱스를 못 쓰는 것, 선집계의 시간은 직접 실행한 관측이에요.

**다음 장으로.** 한 화면을 빠르게 만들었어요. 그런데 "다음"을 오백 번 누른 사용자의 화면은 다시 느려져요. [[#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]에서 뒤쪽 페이지의 비용과, 그사이 새 대여가 들어오면 생기는 빠짐과 겹침을 다뤄요.

---

## 18장. 뒤쪽 페이지로 갈수록 왜 느려질까?

**앞의 줄을 건너뛰지 못하고, 처음부터 읽어서 버리기 때문이에요. "몇 번째"가 아니라 "이 줄 다음"을 물으면 뒤쪽 페이지도 첫 페이지처럼 빨라요.**

![[DB-18_읽고_버려요.svg]]

- 정렬의 끝에 **겹치지 않는 값**을 붙여야 순서가 하나로 정해져요.
- 마지막으로 본 줄의 **정렬 값을 모두** 넘기면 겹치지도, 빠지지도 않아요.
- 같은 뜻의 조건도 **쓰는 꼴에 따라** 제품마다 읽는 양이 달라요.

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]의 인덱스 정렬 순서, [[#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]]의 읽은 줄 세기, [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?\|04장]]의 `ORDER BY`와 `LIMIT` |
| 끝나면 할 수 있는 일 | OFFSET 목록을 커서 방식으로 바꾸고, 처음부터 끝까지 넘겨도 빠지거나 겹치지 않는지 검사해요 |
| 새로 나오는 말 | 페이지네이션, OFFSET, 키셋(keyset), 커서, 동률, 최종 정렬 키 |

### 18.1 OFFSET은 건너뛰지 않고 읽고 버려요

두꺼운 책에서 "앞의 400쪽을 건너뛰고 읽어 줘"라고 하면 사람은 책을 턱 펼쳐요. 데이터베이스의 `OFFSET 40000`은 그렇게 못 해요. 인덱스는 값을 찾아가는 도구이지 **"몇 번째"를 찾아가는 도구가 아니에요.** 인덱스가 정렬을 없애 줘도 앞을 읽는 일은 못 없애요.

| 연 페이지 | 인덱스에서 읽은 줄 | 화면에 나온 줄 |
|---|---:|---:|
| 첫 페이지 | 20 | 20 |
| 2,001번째 페이지 | **40,020** | 20 |

첫 페이지가 빠르니 개발할 때는 몰라요. 사람은 보통 뒤까지 안 가지만 **검색 로봇과 데이터를 통째로 받아 가는 프로그램**은 끝까지 가요.

**SQL: 2,001번째 페이지**

```sql
-- (발췌)
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20 OFFSET 40000;
```

> [!quote]- SQL과 결과: 첫 페이지와 2,001번째 페이지의 계획
>
> ```sql
> -- [18-01] 공통 (성능 DB) (변동)
> CREATE INDEX rental_list ON rental
>     (tenant_id, station_id, ride_state, started_utc, rental_id);
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20 OFFSET 0;
>
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20 OFFSET 40000;
> ```
>
> **실행 결과 18-01** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Limit: 20 row(s)  (cost=502031 rows=20) (actual time=1.91..1.92 rows=20 loops=1)
>     -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A'))  (cost=502031 rows=50052) (actual time=1.91..1.92 rows=20 loops=1)
> ```
>
> ```text
> -> Limit/Offset: 20/40000 row(s)  (cost=502031 rows=20) (actual time=149..149 rows=20 loops=1)
>     -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A'))  (cost=502031 rows=50052) (actual time=1.82..148 rows=40020 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Limit  (cost=0.42..2.66 rows=20 width=20) (actual time=0.030..0.035 rows=20 loops=1)
>   ->  Index Scan Backward using rental_list on rental  (cost=0.42..4860.22 rows=43319 width=20) (actual time=0.029..0.032 rows=20 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
> Planning Time: 0.217 ms
> Execution Time: 0.048 ms
> ```
>
> ```text
> Limit  (cost=4487.87..4490.11 rows=20 width=20) (actual time=9.857..9.862 rows=20 loops=1)
>   ->  Index Scan Backward using rental_list on rental  (cost=0.42..4860.22 rows=43319 width=20) (actual time=0.024..8.415 rows=40020 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
> Planning Time: 0.088 ms
> Execution Time: 9.877 ms
> ```

### 18.2 순서가 덜 정해진 줄은 페이지마다 자리를 바꿔요

속도보다 먼저 볼 것은 정확성이에요. 같은 시각에 시작한 대여 12건을 네 개씩 세 페이지로 나눴어요(MySQL에서 직접 실행한 결과).

![[DB-18_자리를_바꾸는_줄.svg]]

`LIMIT`이 있으면 두 제품 모두 "상위 몇 개만 들고 있는" 방식으로 정렬해요. 첫 페이지는 상위 4개, 두 번째는 상위 8개를 골라내는 **서로 다른 정렬**이라, 값이 같은 줄끼리의 자리가 그때마다 달라질 수 있어요. PostgreSQL에서는 이번에 12건이 모두 나왔지만, 약속된 순서가 아니라 운이 좋았던 거예요.

**정확히 말하면** 정렬 기준이 같은 줄을 **동률**(tie)이라고 해요. 두 제품의 문서 모두 동률의 순서를 약속하지 않아요. 버그가 아니라 우리가 순서를 덜 정한 거예요. **겹치지 않는 값(기본키)을 정렬의 맨 끝에** 붙이면 고쳐져요. 이걸 최종 정렬 키(tie-breaker)라고 해요.

> [!quote]- SQL과 결과: 시각만으로 정렬한 세 페이지
>
> ```sql
> -- [18-02] 공통 (성능 DB)
> CREATE TABLE feed (
>     id          INTEGER PRIMARY KEY,
>     started_utc TIMESTAMP NOT NULL,
>     note        VARCHAR(200) NOT NULL
> );
> INSERT INTO feed
> WITH RECURSIVE n AS (
>     SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 12)
> SELECT i, TIMESTAMP '2026-02-01 09:00:00', RPAD('x', 100, 'x') FROM n;
>
> SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 0;
> SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 4;
> SELECT id FROM feed ORDER BY started_utc DESC LIMIT 4 OFFSET 8;
> ```
>
> **실행 결과 18-02** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> | id |
> |---:|
> | 10 |
> | 8 |
> | 9 |
> | 7 |
>
> | id |
> |---:|
> | 5 |
> | 6 |
> | 7 |
> | 8 |
>
> | id |
> |---:|
> | 9 |
> | 10 |
> | 11 |
> | 12 |
>
> PostgreSQL 17.12
>
> | id |
> |---:|
> | 2 |
> | 3 |
> | 4 |
> | 1 |
>
> | id |
> |---:|
> | 5 |
> | 6 |
> | 7 |
> | 8 |
>
> | id |
> |---:|
> | 9 |
> | 10 |
> | 11 |
> | 12 |

**SQL: 번호까지 정렬한 세 페이지**

```sql
-- [18-03] 공통 (성능 DB)
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 0;
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 4;
SELECT id FROM feed ORDER BY started_utc DESC, id DESC LIMIT 4 OFFSET 8;
```

> [!quote]- 실행 결과: 12부터 1까지 한 번씩
>
> **실행 결과 18-03** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | id |
> |---:|
> | 12 |
> | 11 |
> | 10 |
> | 9 |
>
> | id |
> |---:|
> | 8 |
> | 7 |
> | 6 |
> | 5 |
>
> | id |
> |---:|
> | 4 |
> | 3 |
> | 2 |
> | 1 |

### 18.3 "몇 번째"가 아니라 "이 줄 다음"을 물어요

책갈피를 끼워 두면 처음부터 쪽수를 세지 않아도 돼요. **키셋 페이지네이션**(keyset pagination)은 마지막으로 본 줄의 정렬 값을 책갈피로 써요.

![[DB-18_이_줄_다음.svg]]

이 책갈피를 커서(cursor)라고도 불러요. 데이터베이스 안의 `DECLARE CURSOR`와 이름만 같고 다른 것이에요.

#### 같은 뜻의 조건도 꼴에 따라 읽는 양이 달라요

`a`는 시작 시각, `b`는 대여 번호예요. 세 꼴은 논리로는 모두 같아요.

![[DB-18_세_가지_꼴.svg]]

MySQL 문서도 이런 상황에서는 묶음 비교를 풀어 쓰라고 권해요. 구간을 먼저 자르는 꼴은 "이 시각 이하"로 자르고 **같은 시각의 줄만** 번호로 걸러요. 그래서 동률이 몇 줄이면 차이가 없지만, 수만 줄이면 그 줄들을 읽어야 하니 제품에 맞는 꼴을 쓰세요. 커서로 바꾼 뒤에도 **계획을 확인해야** 하는 까닭이에요.

> [!quote]- SQL과 결과: 묶음 비교와 OR로 풀기 (MySQL)
>
> ```sql
> -- [18-04] MySQL (성능 DB) (변동)
> -- 묶음 비교: (a, b) < (?, ?)
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND (started_utc, rental_id) < ('2026-01-08 05:16:00', 'R007316')
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
>
> -- OR로 풀기: a < ? OR (a = ? AND b < ?)
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND (started_utc < '2026-01-08 05:16:00'
>        OR (started_utc = '2026-01-08 05:16:00' AND rental_id < 'R007316'))
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> ```
>
> **실행 결과 18-04** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Limit: 20 row(s)  (cost=502031 rows=20) (actual time=102..102 rows=20 loops=1)
>     -> Filter: ((rental.started_utc,rental.rental_id) < ('2026-01-08 05:16:00','R007316'))  (cost=502031 rows=50052) (actual time=102..102 rows=20 loops=1)
>         -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A'))  (cost=502031 rows=50052) (actual time=1.15..99 rows=40020 loops=1)
> ```
>
> ```text
> -> Limit: 20 row(s)  (cost=1441 rows=20) (actual time=1.31..1.31 rows=20 loops=1)
>     -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND started_utc < '2026-01-08 05:16:00') OR (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND started_utc = '2026-01-08 05:16:00' AND rental_id < 'R007316') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and ((rental.started_utc < TIMESTAMP'2026-01-08 05:16:00') or ((rental.started_utc = TIMESTAMP'2026-01-08 05:16:00') and (rental.rental_id < 'R007316'))))  (cost=1441 rows=3201) (actual time=1.3..1.31 rows=20 loops=1)
> ```

> [!quote]- SQL과 결과: 묶음 비교와 OR로 풀기 (PostgreSQL)
>
> ```sql
> -- [18-05] PostgreSQL (성능 DB) (변동)
> VACUUM ANALYZE rental;
> -- 묶음 비교: (a, b) < (?, ?)
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND (started_utc, rental_id) < ('2026-01-08 05:16:00', 'R007316')
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
>
> -- OR로 풀기: a < ? OR (a = ? AND b < ?)
> EXPLAIN (ANALYZE, BUFFERS)
> SELECT rental_id, started_utc, fee_krw FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND (started_utc < '2026-01-08 05:16:00'
>        OR (started_utc = '2026-01-08 05:16:00' AND rental_id < 'R007316'))
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> ```
>
> **실행 결과 18-05** · PostgreSQL 17.12에서 직접 실행
>
> ```text
> Limit  (cost=0.42..18.15 rows=20 width=20) (actual time=0.036..0.042 rows=20 loops=1)
>   Buffers: shared hit=3 read=1
>   ->  Index Scan Backward using rental_list on rental  (cost=0.42..2896.22 rows=3267 width=20) (actual time=0.035..0.038 rows=20 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (ROW(started_utc, (rental_id)::text) < ROW('2026-01-08 05:16:00'::timestamp without time zone, 'R007316'::text)))
>         Buffers: shared hit=3 read=1
> Planning:
>   Buffers: shared hit=22
> Planning Time: 0.180 ms
> Execution Time: 0.078 ms
> ```
>
> ```text
> Limit  (cost=0.42..32.15 rows=20 width=20) (actual time=8.395..8.406 rows=20 loops=1)
>   Buffers: shared hit=1226
>   ->  Index Scan Backward using rental_list on rental  (cost=0.42..5184.24 rows=3267 width=20) (actual time=8.394..8.401 rows=20 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>         Filter: ((started_utc < '2026-01-08 05:16:00'::timestamp without time zone) OR ((started_utc = '2026-01-08 05:16:00'::timestamp without time zone) AND ((rental_id)::text < 'R007316'::text)))
>         Rows Removed by Filter: 40000
>         Buffers: shared hit=1226
> Planning Time: 0.132 ms
> Execution Time: 8.422 ms
> ```

**SQL: 두 제품에서 모두 빠른 꼴**

```sql
-- [18-06] 공통 (성능 DB) (변동)
-- 구간 먼저: a <= ? AND (a < ? OR b < ?)
EXPLAIN ANALYZE
SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
  AND started_utc <= '2026-01-08 05:16:00'
  AND (started_utc < '2026-01-08 05:16:00' OR rental_id < 'R007316')
ORDER BY started_utc DESC, rental_id DESC
LIMIT 20;
```

> [!quote]- 실행 결과: 두 제품 모두 구간을 좁혔어요
>
> **실행 결과 18-06** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Limit: 20 row(s)  (cost=1441 rows=20) (actual time=1.06..1.07 rows=20 loops=1)
>     -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND started_utc <= '2026-01-08 05:16:00') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A') and (rental.started_utc <= TIMESTAMP'2026-01-08 05:16:00') and ((rental.started_utc < TIMESTAMP'2026-01-08 05:16:00') or (rental.rental_id < 'R007316')))  (cost=1441 rows=3202) (actual time=1.06..1.07 rows=20 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Limit  (cost=0.42..119.77 rows=20 width=20) (actual time=0.052..0.058 rows=20 loops=1)
>   ->  Index Scan Backward using rental_list on rental  (cost=0.42..2912.58 rows=488 width=20) (actual time=0.051..0.055 rows=20 loops=1)
>         Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (started_utc <= '2026-01-08 05:16:00'::timestamp without time zone))
>         Filter: ((started_utc < '2026-01-08 05:16:00'::timestamp without time zone) OR ((rental_id)::text < 'R007316'::text))
>         Rows Removed by Filter: 2
> Planning Time: 0.171 ms
> Execution Time: 0.071 ms
> ```

### 18.4 넘기는 사이에 줄이 바뀌면 OFFSET은 겹치거나 빠져요

![[DB-18_밀리고_당겨져요.svg]]

실제로도 그런지, 432페이지를 끝까지 넘기면서 본 줄을 모두 모아 세는 프로그램을 만들었어요. 한 페이지는 100줄, 조건에 맞는 대여는 43,200건이에요.

| 방법 | 넘기는 사이에 | 겹침 | 빠짐 | 전체 시간 (MySQL / PostgreSQL) |
|---|---|---:|---:|---|
| OFFSET | 새 줄 삽입 | **436** | 0 | 3.55초 / 0.93초 |
| OFFSET | 본 줄 삭제 | 0 | **427** | 3.37초 / 1.22초 |
| 시각만 커서 | 없음 | 0 | **343** | 0.36초 / 0.19초 |
| 시각과 번호 커서 | 새 줄 삽입 | 0 | 0 | 0.36초 / 0.20초 |
| 시각과 번호 커서 | 본 줄 삭제 | 0 | 0 | 0.38초 / 0.21초 |

- **빠져도 오류나 경고가 없어요.** 정산이나 이관처럼 전체를 훑는 작업에서 특히 위험해요.
- **커서가 괜찮은 까닭**은 위치가 아니라 값으로 이어 가기 때문이에요. 책갈피로 쓴 줄 자체가 지워져도 "이 값보다 뒤"라는 조건은 그대로예요.
- **전체 시간이 다른 까닭**은 읽은 줄이에요. OFFSET은 100 + 200 + … + 43,200으로 약 930만 줄, 커서는 43,200줄 남짓이에요.

**명령: 직접 끝까지 넘겨 보기**

```bash
cd _실습
python3 tools/walk_pages.py mysql
python3 tools/walk_pages.py pg
```

> [!quote]- 실행 결과: MySQL에서 끝까지 넘긴 일곱 가지 경우
>
> ```text title="_실습/results/walk_pages.mysql.txt"
> MySQL 8.4.13 · 페이지 크기 100 · 조건에 맞는 대여 43,200건
> 
> 방법            사이에 생긴 일   본 줄   겹침   빠짐      첫 쪽      끝 쪽       전체
> OFFSET          없음            43,200      0      0    1.21 ms   14.97 ms    3.33 초
> OFFSET          새 줄 삽입      43,636    436      0    0.91 ms   16.46 ms    3.55 초
> OFFSET          본 줄 삭제      42,773      0    427    0.94 ms   12.57 ms    3.37 초
> 시각만 커서     없음            42,857      0    343    1.01 ms    0.57 ms    0.36 초
> 시각+번호 커서  없음            43,200      0      0    1.08 ms    0.48 ms    0.32 초
> 시각+번호 커서  새 줄 삽입      43,200      0      0    0.78 ms    0.83 ms    0.36 초
> 시각+번호 커서  본 줄 삭제      43,200      0      0    1.01 ms    0.68 ms    0.38 초
> ```
>
> 첫 쪽과 끝 쪽은 다섯 페이지씩의 중앙값, 전체는 모든 페이지 조회 시간의 합이에요.

> [!quote]- 실행 결과: PostgreSQL에서 끝까지 넘긴 일곱 가지 경우
>
> ```text title="_실습/results/walk_pages.pg.txt"
> PostgreSQL 17.12 · 페이지 크기 100 · 조건에 맞는 대여 43,200건
> 
> 방법            사이에 생긴 일   본 줄   겹침   빠짐      첫 쪽      끝 쪽       전체
> OFFSET          없음            43,200      0      0    0.46 ms    4.39 ms    0.94 초
> OFFSET          새 줄 삽입      43,636    436      0    0.82 ms    4.13 ms    0.93 초
> OFFSET          본 줄 삭제      42,773      0    427    0.74 ms    5.29 ms    1.22 초
> 시각만 커서     없음            42,857      0    343    0.59 ms    0.26 ms    0.19 초
> 시각+번호 커서  없음            43,200      0      0    0.63 ms    0.41 ms    0.16 초
> 시각+번호 커서  새 줄 삽입      43,200      0      0    0.47 ms    0.40 ms    0.20 초
> 시각+번호 커서  본 줄 삭제      43,200      0      0    0.87 ms    0.48 ms    0.21 초
> ```

> [!note] 커서도 "그 순간의 전체"를 보장하지는 않아요
> 첫 페이지를 본 뒤에 앞쪽에 들어온 새 줄은 커서로는 끝까지 못 봐요. 정렬 기준이 되는 값이 도중에 바뀌면(예: 마지막 수정 시각으로 정렬) 이미 본 줄이 뒤로 가서 또 나오거나 앞으로 가서 빠질 수 있어요. 한순간의 전체가 꼭 필요하면 내보내기 작업을 한 트랜잭션 안에서 하거나([[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?|21장]]), "여기까지"라는 끝 시각을 처음에 정해 두고 훑어요.

### 18.5 이전 페이지는 두 번 뒤집어요

"이전"은 **책갈피보다 앞에 오는 줄 가운데 가장 가까운 것들**이에요. 지금 페이지의 첫 줄이 `R037737`일 때 이전 다섯 줄이에요.

![[DB-18_이전_페이지.svg]]

- 안쪽만 뒤집고 바깥 정렬을 빠뜨리면 이전 페이지가 거꾸로 나와요.
- 안쪽을 안 뒤집으면 **목록의 맨 앞** 페이지가 나와요.

```sql
-- [18-07] 공통 (성능 DB)
-- 지금 페이지의 첫 줄이 R037737(2026-02-07 12:16:00)일 때, 이전 페이지의 줄 5개
SELECT rental_id, started_utc
FROM (
    SELECT rental_id, started_utc FROM rental
    WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
      AND started_utc >= '2026-02-07 12:16:00'
      AND (started_utc > '2026-02-07 12:16:00' OR rental_id > 'R037737')
    ORDER BY started_utc ASC, rental_id ASC
    LIMIT 5
) AS previous_page
ORDER BY started_utc DESC, rental_id DESC;
```

> [!quote]- 실행 결과: 최근 순으로 되돌린 다섯 줄
>
> **실행 결과 18-07** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R037743 | 2026-02-07 12:22:00 |
> | R037742 | 2026-02-07 12:22:00 |
> | R037741 | 2026-02-07 12:20:00 |
> | R037739 | 2026-02-07 12:18:00 |
> | R037738 | 2026-02-07 12:18:00 |

**두 열의 방향이 다르면 묶음 비교는 답이 틀려요.** 시각은 최근부터, 번호는 작은 것부터라면 부등호도 열마다 달라야 하는데, `(a, b) < (?, ?)`는 두 열에 같은 방향을 써요. `a <= ? AND (a < ? OR b > ?)`로 쓰고, 인덱스도 `(started_utc DESC, rental_id ASC)`처럼 방향을 맞춰요. 가능하면 처음부터 방향을 통일하는 편이 편해요.

### 18.6 전체 건수는 공짜가 아니에요

"총 43,200건, 2,160페이지"를 보여 주려면 조건에 맞는 줄을 **모두** 세야 해요.

![[DB-18_세는_값.svg]]

(한 번씩 잰 값이에요. 크기의 차이만 보세요.)

`COUNT(*) OVER ()`를 목록에 붙이면 조회가 한 번이라 이득처럼 보여요. 하지만 모든 줄에 건수를 붙여야 하니 **43,200줄을 다 만든 뒤에** 20줄을 골라요. `LIMIT`이 일찍 멈추게 하는 이득이 통째로 사라져요.

**정말 정확한 총 건수가 필요한가부터 물어요.**

| 화면이 원하는 것 | 방법 | 대가 |
|---|---|---|
| "다음" 버튼을 보일지 | 한 줄 더(`LIMIT 21`) 가져와서 21번째가 있는지 봐요 | 거의 없음 |
| "1,000건 이상" | 1,001개까지만 세요 | 천 줄 읽기 |
| 대략의 규모 | 미리 세어 둔 집계표나 통계의 추정치 | 약간 틀려요 |
| 정확한 총 건수 | `COUNT(*)`를 따로, 화면을 연 처음 한 번만 | 조건에 맞는 줄 전부 |

> [!quote]- SQL과 결과: 건수를 세는 세 방법
>
> ```sql
> -- [18-08] 공통 (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT COUNT(*) FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED';
>
> EXPLAIN ANALYZE
> SELECT rental_id, started_utc, fee_krw, COUNT(*) OVER () AS total_count
> FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
>
> EXPLAIN ANALYZE
> SELECT COUNT(*) FROM (
>     SELECT 1 AS x FROM rental
>     WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>     LIMIT 1001
> ) AS capped;
> ```
>
> **실행 결과 18-08** · 두 엔진에서 직접 실행
>
> MySQL 8.4.13
>
> ```text
> -> Aggregate: count(0)  (cost=115 rows=1) (actual time=38.2..38.2 rows=1 loops=1)
>     -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1'))  (cost=65.2 rows=501) (actual time=0.0533..35.8 rows=43200 loops=1)
>         -> Index lookup on rental using PRIMARY (tenant_id='A')  (cost=65.2 rows=50052) (actual time=0.0513..23.8 rows=80000 loops=1)
> ```
>
> ```text
> -> Limit: 20 row(s)  (cost=0 rows=20) (actual time=232..232 rows=20 loops=1)
>     -> Window aggregate with buffering: count(0) OVER ()   (cost=0 rows=50052) (actual time=232..232 rows=20 loops=1)
>         -> Index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse), with index condition: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A'))  (cost=502031 rows=50052) (actual time=2.22..194 rows=43200 loops=1)
> ```
>
> ```text
> -> Aggregate: count(0)  (cost=174..174 rows=1) (actual time=1.78..1.78 rows=1 loops=1)
>     -> Table scan on capped  (cost=115..124 rows=501) (actual time=1.53..1.71 rows=1001 loops=1)
>         -> Materialize  (cost=115..115 rows=501) (actual time=1.53..1.53 rows=1001 loops=1)
>             -> Limit: 1001 row(s)  (cost=65.2 rows=501) (actual time=0.13..1.4 rows=1001 loops=1)
>                 -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1'))  (cost=65.2 rows=501) (actual time=0.129..1.3 rows=1001 loops=1)
>                     -> Index lookup on rental using PRIMARY (tenant_id='A')  (cost=65.2 rows=50052) (actual time=0.126..0.857 rows=1833 loops=1)
> ```
>
> PostgreSQL 17.12
>
> ```text
> Aggregate  (cost=2136.82..2136.83 rows=1 width=8) (actual time=8.490..8.492 rows=1 loops=1)
>   ->  Index Only Scan using rental_list on rental  (cost=0.42..2028.78 rows=43216 width=0) (actual time=0.043..6.092 rows=43200 loops=1)
>         Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (ride_state = 'CLOSED'::text))
>         Heap Fetches: 0
> Planning Time: 0.074 ms
> Execution Time: 8.507 ms
> ```
>
> ```text
> Limit  (cost=4365.16..4365.21 rows=20 width=28) (actual time=44.248..44.259 rows=20 loops=1)
>   ->  Sort  (cost=4365.16..4473.20 rows=43216 width=28) (actual time=44.246..44.254 rows=20 loops=1)
>         Sort Key: started_utc DESC, rental_id DESC
>         Sort Method: top-N heapsort  Memory: 27kB
>         ->  WindowAgg  (cost=3215.13..3215.20 rows=43216 width=28) (actual time=21.829..28.671 rows=43200 loops=1)
>               ->  Seq Scan on rental  (cost=0.00..2675.00 rows=43216 width=20) (actual time=0.010..13.584 rows=43200 loops=1)
>                     Filter: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text))
>                     Rows Removed by Filter: 56800
> Planning Time: 0.082 ms
> Execution Time: 44.288 ms
> ```
>
> ```text
> Aggregate  (cost=59.91..59.92 rows=1 width=8) (actual time=0.341..0.342 rows=1 loops=1)
>   ->  Limit  (cost=0.42..47.40 rows=1001 width=4) (actual time=0.053..0.280 rows=1001 loops=1)
>         ->  Index Only Scan using rental_list on rental  (cost=0.42..2028.78 rows=43216 width=4) (actual time=0.053..0.194 rows=1001 loops=1)
>               Index Cond: ((tenant_id = 'A'::text) AND (station_id = 'S1'::text) AND (ride_state = 'CLOSED'::text))
>               Heap Fetches: 0
> Planning Time: 0.115 ms
> Execution Time: 0.364 ms
> ```

### 18.7 OFFSET을 못 버리면 번호만 먼저 찾아요

관리자 화면처럼 "137페이지로 바로 가기"가 꼭 필요하면 커서만으로는 안 돼요. 이때는 버릴 줄의 비용이라도 낮춰요. 늦게 잇는다고 해서 지연 조인(deferred join)이라고 불러요.

![[DB-18_번호만_먼저.svg]]

- 안쪽에서 정했던 순서는 조인하면서 보장되지 않으니 **바깥에도 `ORDER BY`를 다시** 써요.
- 여전히 40,020줄을 읽으니 **뒤로 갈수록 느려지는 성질은 남아 있어요.** "최대 100페이지까지만"처럼 상한을 두거나, 날짜 필터로 바로 가게 하는 편이 나을 때가 많아요.

> [!quote]- SQL과 결과: 기본키 20개를 먼저 찾고 테이블에 잇기 (MySQL)
>
> ```sql
> -- [18-09] MySQL (성능 DB) (변동)
> EXPLAIN ANALYZE
> SELECT r.rental_id, r.started_utc, r.fee_krw
> FROM (
>     SELECT tenant_id, rental_id FROM rental
>     WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>     ORDER BY started_utc DESC, rental_id DESC
>     LIMIT 20 OFFSET 40000
> ) AS k
> JOIN rental AS r ON r.tenant_id = k.tenant_id AND r.rental_id = k.rental_id
> ORDER BY r.started_utc DESC, r.rental_id DESC;
> ```
>
> **실행 결과 18-09** · MySQL 8.4.13에서 직접 실행
>
> ```text
> -> Sort: r.started_utc DESC, r.rental_id DESC  (actual time=29.7..29.7 rows=20 loops=1)
>     -> Stream results  (cost=502162 rows=20) (actual time=29.6..29.7 rows=20 loops=1)
>         -> Nested loop inner join  (cost=502162 rows=20) (actual time=29.6..29.7 rows=20 loops=1)
>             -> Table scan on k  (cost=502033..502035 rows=20) (actual time=29.6..29.6 rows=20 loops=1)
>                 -> Materialize  (cost=502033..502033 rows=20) (actual time=29.6..29.6 rows=20 loops=1)
>                     -> Limit/Offset: 20/40000 row(s)  (cost=502031 rows=20) (actual time=29.6..29.6 rows=20 loops=1)
>                         -> Filter: ((rental.ride_state = 'CLOSED') and (rental.station_id = 'S1') and (rental.tenant_id = 'A'))  (cost=502031 rows=50052) (actual time=0.144..27.4 rows=40020 loops=1)
>                             -> Covering index range scan on rental using rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED') (reverse)  (cost=502031 rows=50052) (actual time=0.143..18.2 rows=40020 loops=1)
>             -> Single-row index lookup on r using PRIMARY (tenant_id=k.tenant_id, rental_id=k.rental_id)  (cost=0.25 rows=1) (actual time=0.00403..0.00409 rows=1 loops=20)
> ```

### 18.8 틀려 보기: 시각만 책갈피로 쓰기

"정렬이 최근 순이니 마지막 시각만 넘기면 되지"라고 생각하기 쉬워요. 이 데이터는 2분마다 두 건씩 시작해요. 한 페이지를 19줄로 하면 페이지의 경계가 같은 시각의 두 건을 갈라놓아요.

![[DB-18_시각만_쓰면.svg]]

끝까지 넘겨 본 실험에서 시각만 쓴 커서가 343줄을 빠뜨린 까닭이에요. `<`를 `<=`로 바꾸면 빠지지는 않지만 이번에는 `R037739`가 또 나와요. 부등호를 바꿔서는 못 고치고, **정렬에 쓴 열을 모두** 책갈피에 넣어야 해요.

> [!quote]- SQL과 결과: 첫 페이지의 끝, 잘못된 다음 페이지, 올바른 다음 페이지
>
> ```sql
> -- [18-10] 공통 (성능 DB)
> -- 첫 페이지 19줄의 마지막 두 줄
> SELECT rental_id, started_utc FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-08 00:00:00'
> ORDER BY started_utc DESC, rental_id DESC LIMIT 2 OFFSET 17;
>
> -- 잘못된 다음 페이지: 시각만 비교
> SELECT rental_id, started_utc FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <  '2026-02-07 12:18:00'
> ORDER BY started_utc DESC, rental_id DESC LIMIT 3;
>
> -- 올바른 다음 페이지: 시각과 번호를 함께 비교
> SELECT rental_id, started_utc FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <= '2026-02-07 12:18:00'
>   AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037739')
> ORDER BY started_utc DESC, rental_id DESC LIMIT 3;
> ```
>
> **실행 결과 18-10** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R037741 | 2026-02-07 12:20:00 |
> | R037739 | 2026-02-07 12:18:00 |
>
> | rental_id | started_utc |
> |---|---|
> | R037737 | 2026-02-07 12:16:00 |
> | R037736 | 2026-02-07 12:16:00 |
> | R037735 | 2026-02-07 12:14:00 |
>
> | rental_id | started_utc |
> |---|---|
> | R037738 | 2026-02-07 12:18:00 |
> | R037737 | 2026-02-07 12:16:00 |
> | R037736 | 2026-02-07 12:16:00 |

### 18.9 실무로 넓히기

- **커서는 감싸서 보내요.** API는 `next_cursor`에 `2026-02-07T12:18:00Z|R037739` 같은 값을 인코딩해 내려 주고, 클라이언트는 그대로 돌려줘요. 안을 해석하지 않게 하면 나중에 정렬 열을 바꿔도 클라이언트를 고치지 않아도 돼요.
- **커서를 믿지 마세요.** 사용자가 고칠 수 있는 입력이에요. 지역 번호 같은 권한 조건을 커서에 담아 그대로 쓰면 남의 지역을 볼 수 있어요. 권한은 항상 로그인 정보에서 가져와요([[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]).
- **필터가 바뀌면 커서도 버려요.** 다른 조건으로 만든 책갈피는 뜻이 없어요. 필터를 요약한 값을 커서에 함께 넣고 다르면 거절하는 방법이 있어요.
- **시각의 정밀도를 맞춰요.** DB에는 마이크로초까지 있는데 JSON에 밀리초만 담으면, 책갈피가 실제 줄보다 앞서거나 뒤처져 겹치거나 빠져요. 저장한 정밀도 그대로 보내요.
- **NULL이 있는 열로 정렬하지 마세요.** NULL과의 부등호는 "모름"이라 그 줄들이 통째로 사라져요. 꼭 필요하면 NULL이 아닌 대체 값을 저장한 열로 정렬해요.

### 18.10 직접 해 보기

- **두 번째 페이지 쓰기.** A 지역 S1의 2월 첫 주 반납 완료 대여(3,024건)의 첫 페이지는 `R037759`에서 `R037738`까지예요. 두 번째 페이지 20건의 조회를 쓰고, 첫 줄과 마지막 줄을 적으세요. 첫 페이지에서 `R037750`과 `R037740`이 빠진 까닭도 설명하세요.
- **순서까지 같은지.** 두 페이지를 이어 붙인 40줄이 `LIMIT 40`의 결과와 **순서까지** 같은지 SQL로 확인하세요.
- **요금이 큰 순서.** 요금이 큰 순서로 목록을 보여 주려고 해요. `ORDER BY fee_krw DESC`에서 무엇이 문제인가요? 정렬, 커서 조건, 인덱스를 고쳐 쓰세요.

> [!success]- 해설: 두 번째 페이지는 `R037737`에서 `R037716`까지예요
> 책갈피는 첫 페이지의 마지막 줄 `(2026-02-07 12:18:00, R037738)`이에요.
>
> ```sql
> -- [18-11] 공통 (성능 DB)
> SELECT rental_id, started_utc FROM rental
> WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>   AND started_utc >= '2026-02-01 00:00:00'
>   AND started_utc <= '2026-02-07 12:18:00'
>   AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037738')
> ORDER BY started_utc DESC, rental_id DESC
> LIMIT 20;
> ```
>
> **실행 결과 18-11** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | rental_id | started_utc |
> |---|---|
> | R037737 | 2026-02-07 12:16:00 |
> | R037736 | 2026-02-07 12:16:00 |
> | R037735 | 2026-02-07 12:14:00 |
> | R037734 | 2026-02-07 12:14:00 |
> | R037733 | 2026-02-07 12:12:00 |
> | R037732 | 2026-02-07 12:12:00 |
> | R037731 | 2026-02-07 12:10:00 |
> | R037729 | 2026-02-07 12:08:00 |
> | R037728 | 2026-02-07 12:08:00 |
> | R037727 | 2026-02-07 12:06:00 |
> | R037726 | 2026-02-07 12:06:00 |
> | R037725 | 2026-02-07 12:04:00 |
> | R037724 | 2026-02-07 12:04:00 |
> | R037723 | 2026-02-07 12:02:00 |
> | R037722 | 2026-02-07 12:02:00 |
> | R037721 | 2026-02-07 12:00:00 |
> | R037719 | 2026-02-07 11:58:00 |
> | R037718 | 2026-02-07 11:58:00 |
> | R037717 | 2026-02-07 11:56:00 |
> | R037716 | 2026-02-07 11:56:00 |
>
> 첫 페이지의 `R037750`과 `R037740`, 이 페이지의 `R037730`과 `R037720`처럼 10의 배수는 아직 반납하지 않은(`OPEN`) 대여라 조건에 안 맞아요. 두 줄씩 시각이 같은 것은 번호 둘마다 2분씩 늘어나게 만든 데이터의 규칙 때문이에요.

> [!success]- 해설: 줄 번호를 붙여 비교하면 순서까지 보여요
> ```sql
> -- [18-12] 공통 (성능 DB)
> WITH target AS (
>     SELECT rental_id, started_utc FROM rental
>     WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'
>       AND started_utc >= '2026-02-01 00:00:00'
>       AND started_utc <  '2026-02-08 00:00:00'
> ), page1 AS (
>     SELECT rental_id, ROW_NUMBER() OVER
>            (ORDER BY started_utc DESC, rental_id DESC) AS pos
>     FROM target ORDER BY started_utc DESC, rental_id DESC LIMIT 20
> ), page2 AS (
>     SELECT rental_id, 20 + ROW_NUMBER() OVER
>            (ORDER BY started_utc DESC, rental_id DESC) AS pos
>     FROM target
>     WHERE started_utc <= '2026-02-07 12:18:00'
>       AND (started_utc < '2026-02-07 12:18:00' OR rental_id < 'R037738')
>     ORDER BY started_utc DESC, rental_id DESC LIMIT 20
> ), both_pages AS (
>     SELECT rental_id, pos FROM page1
>     UNION ALL SELECT rental_id, pos FROM page2
> ), first40 AS (
>     SELECT rental_id, ROW_NUMBER() OVER
>            (ORDER BY started_utc DESC, rental_id DESC) AS pos
>     FROM target ORDER BY started_utc DESC, rental_id DESC LIMIT 40
> )
> SELECT (SELECT COUNT(*) FROM both_pages) AS page_rows,
>        (SELECT COUNT(*) FROM (SELECT * FROM both_pages
>            EXCEPT ALL SELECT * FROM first40) AS a) AS only_pages,
>        (SELECT COUNT(*) FROM (SELECT * FROM first40
>            EXCEPT ALL SELECT * FROM both_pages) AS b) AS only_first40;
> ```
>
> **실행 결과 18-12** · MySQL 8.4.13, PostgreSQL 17.12에서 직접 실행, 결과 같음
>
> | page_rows | only_pages | only_first40 |
> |---:|---:|---:|
> | 40 | 0 | 0 |

> [!success]- 해설: 요금 순서에는 문제가 셋 있어요
> | 문제 | 고친 것 |
> |---|---|
> | 요금이 거의 다 1,000원이라 동률이 수만 줄인데 최종 정렬 키가 없어요 | `ORDER BY fee_krw DESC, rental_id DESC` |
> | `OPEN`인 대여는 요금이 NULL이에요 | `fee_krw IS NOT NULL`(또는 `ride_state = 'CLOSED'`)을 조건에 넣어요 |
> | 이 순서로 놓인 인덱스가 없어요 | `(tenant_id, fee_krw, rental_id)` |
>
> 커서 조건은 `fee_krw <= ? AND (fee_krw < ? OR rental_id < ?)`인데, 동률이 수만 줄이라 구간을 먼저 자르는 꼴은 같은 요금의 줄을 많이 읽을 수 있어요. 이럴 때는 제품에 맞춰 PostgreSQL은 묶음 비교, MySQL은 `OR`로 풀어 쓴 꼴을 써요.

**맞았는지 판정하는 법.** 끝까지 넘긴 줄 수가 전체 건수와 같고, 겹침과 빠짐이 둘 다 0이면 돼요. `walk_pages.py`의 조건을 여러분의 정렬로 바꿔 돌려 보세요.

더 풀어 보기: [[DB_연습문제#문제 25. 다음 페이지|문제 25]]

### 18.11 복습하고 넘어가기

**핵심 세 문장**

1. `OFFSET n`은 n줄을 읽고 버리는 일이라 뒤로 갈수록 느리고, 사이에 줄이 들어오거나 지워지면 겹치거나 빠져요.
2. 정렬의 끝에 고유한 키를 붙이고, 정렬에 쓴 열을 모두 책갈피로 넘기면 빠짐과 겹침이 없어요.
3. 커서 조건은 쓰는 꼴에 따라 제품마다 인덱스를 다르게 쓰니, 바꾼 뒤에 계획을 확인해요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "정렬에 인덱스가 있으면 OFFSET도 빠르다" | 정렬은 없어져도 앞의 줄을 읽는 일은 남아요 |
| "`ORDER BY created_at`이면 순서가 정해진다" | 시각이 같은 줄끼리의 순서는 정해지지 않아요 |
| "커서 방식은 데이터가 바뀌어도 완벽하다" | 새로 앞에 들어온 줄은 못 보고, 정렬 값이 바뀌는 줄은 겹치거나 빠질 수 있어요 |

**면접 질문.** "OFFSET 페이지네이션의 문제와 대안을 설명해 주세요." 이어지는 질문: "정렬 기준 시각이 같은 데이터가 있으면 커서를 어떻게 만드나요?" 모범 답변은 [[DB_면접_문제집#면접 18. OFFSET 페이지네이션의 문제와 대안을 설명해 주세요.|면접 18]]에 있어요.

**근거.** 동률의 순서가 정해지지 않는다는 점은 MySQL 8.4 [LIMIT Query Optimization](https://dev.mysql.com/doc/refman/8.4/en/limit-optimization.html), 묶음 비교를 풀어 쓰라는 권고는 [Row Constructor Expression Optimization](https://dev.mysql.com/doc/refman/8.4/en/row-constructor-optimization.html)에서 확인했어요. PostgreSQL은 [LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html)(건너뛴 줄도 서버 안에서 계산해야 한다는 점)과 [Row and Array Comparisons](https://www.postgresql.org/docs/17/functions-comparisons.html)를 봤어요. 세 꼴의 인덱스 사용 차이와 겹침, 빠짐의 수는 직접 실행한 결과예요.

**다음 장으로.** SQL은 이제 1ms 안에 끝나요. 그런데 API는 여전히 300ms예요. 나머지 299ms는 어디 있을까요? [[#19장. SQL은 빠른데 왜 API는 느릴까?|19장]]에서 자바 프로그램을 돌려 응답 시간을 조각내요.

---

## 19장. SQL은 빠른데 왜 API는 느릴까?

**DB가 일한 시간은 전체의 일부일 뿐이에요. 나머지는 SQL을 여러 번 주고받은 길, 연결을 기다린 줄, 응답을 만들고 보내는 데 들어가요.**

![[DB-19_응답_시간의_조각.svg]]

- 나눠서 재고, **가장 큰 조각부터** 고쳐요.
- 빠른 SQL도 100번 오가면 느려요. **왕복 횟수**를 세요.
- 연결은 함께 쓰는 자원이에요. **쥔 채로 다른 일을 기다리지 않아요.**

| 이 장의 준비 | |
|---|---|
| 필요한 지식 | [[#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]]의 실행 시간, [[#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?\|17장]]의 타입 변환, 자바 문법을 읽을 수 있는 정도 |
| 끝나면 할 수 있는 일 | API 하나의 응답 시간을 연결 대기, SQL 왕복, DB 실행, 줄 읽기, JSON 변환으로 쪼개서 재고, 가장 큰 조각부터 고쳐요 |
| 새로 나오는 말 | JDBC, 커넥션 풀, 왕복(round trip), N+1, 배치, 결과 매핑, 직렬화 |

### 19.1 응답 시간은 여러 조각의 합이에요

조리는 5분인데 배달은 50분 걸릴 수 있어요. 음식점에 물으면 "저희는 5분이에요"라고 해요. DBA의 "DB는 정상"도 그런 답이에요.

![[DB-19_조각의_차례.svg]]

비유와 다른 점은 조각 하나가 **여러 번 되풀이**될 수 있다는 거예요. 음식 100개를 시키면서 배달을 100번 부르는 일이 실제 서버에서는 아주 흔해요.

| 조각 | 하는 일 | 길어지는 까닭 |
|---|---|---|
| 연결 빌리기 | 풀에서 노는 연결을 받아요 | 다른 요청이 연결을 오래 쥐고 있어요 |
| SQL 왕복 | SQL을 보내고 첫 답이 올 때까지예요. 그 안에 DB의 실행 시간이 들어 있어요 | 왕복 횟수가 많거나 DB와 멀어요 |
| 줄 읽기(결과 매핑) | 받은 줄을 자바 객체로 바꿔요 | 줄이나 열이 너무 많아요 |
| JSON 변환(직렬화) | 객체를 글자로 바꿔요 | 응답이 너무 커요 |
| 응답 전송 | 클라이언트로 보내요 | 응답이 크거나 네트워크 설정이 안 맞아요 |

이 장의 숫자는 자바 21로 만든 실습 프로그램 `_실습/java/ApiLab.java`로 쟀어요.

**명령: 준비하고 연결 시간부터 재 보기**

```bash
cd _실습
./lab.sh java-lib      # 드라이버와 커넥션 풀을 받아요. 한 번만 하면 돼요
./lab.sh reset perf    # 성능 DB를 처음 상태로
./lab.sh java ApiLab mysql connect    # 뒤의 두 낱말을 바꿔 가며 실행해요
./lab.sh java ApiLab pg connect
```

### 19.2 자바에서 SQL 한 번 보내기

**JDBC**(Java Database Connectivity)는 자바 프로그램이 데이터베이스와 이야기하는 표준 약속이고, 제품마다 이 약속을 구현한 **드라이버**(driver)를 써요. JPA나 MyBatis를 써도 맨 밑에서는 JDBC가 움직여요.

**자바: 대여 한 건의 요금 찾기**

```java title="_실습/java/ApiLab.java#lookup"
static Integer lookup(Connection con, String rentalId) throws SQLException {
    String sql = "SELECT fee_krw FROM rental "
            + "WHERE tenant_id = ? AND rental_id = ?";
    try (PreparedStatement ps = con.prepareStatement(sql)) {
        ps.setString(1, "A");
        ps.setString(2, rentalId);
        try (ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;               // 없는 대여
            int fee = rs.getInt("fee_krw");
            return rs.wasNull() ? null : fee;          // NULL은 0이 아니에요
        }
    }
}
```

- **`?`에 값을 따로 넣어요**(파라미터 바인딩). 값에 따옴표나 SQL 조각이 들어 있어도 명령이 되지 않아요. SQL 삽입 공격을 막는 기본이에요([[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?|27장]]).
- **`try (...)`가 연결과 결과를 닫아 줘요.** 안 닫으면 풀의 연결이 하나씩 사라져서 결국 모든 요청이 멈춰요.
- **`getInt`는 NULL을 0으로 돌려줘요.** 아직 요금이 없는 대여가 0원이 되어 버리니 `wasNull()`로 확인하거나 `getObject`를 써요.

#### 바인딩한 자바 타입이 계획을 바꿔요

[[#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?|17장]]에서 정수 열에 `7.0`을 비교하면 인덱스를 못 쓴다고 했어요. 자바에서는 넣는 타입이 그 일을 해요. 10만 줄 표에서 값 7을 찾은 시간이에요.

![[DB-19_넣은_타입.svg]]

답은 모두 20건이라 **기능 테스트로는 못 찾아요.** 자바 필드의 타입을 열의 타입과 맞추세요.

**정확히 말하면** 느려지는 자리가 제품마다 달라요. MySQL은 정수 열에 `BigDecimal`을 넣어도 빨랐어요. PostgreSQL은 글자 열에 정수를, 정수 열에 글자를 넣으면 느려지는 대신 **오류**를 내요. SQL에 직접 쓴 `'7'`은 타입이 정해지지 않은 상수라 정수로 봐 주지만, `setString`은 "이건 글자"라고 못 박아 보내거든요.

> [!quote]- 원본: 타입마다 잰 시간 (30번의 중앙값, 직접 실행)
>
> ```text title="_실습/results/api_binding.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> java_lab_locker 100,000줄 · locker_no는 정수 열, locker_code는 글자 열
>   locker_no = ?   setInt(7)                 20건     1.07 ms
>   locker_no = ?   setBigDecimal(7.0)        20건     0.94 ms
>   locker_no = ?   setString("7")            20건     1.02 ms
>   locker_code = ? setString("7")            20건     0.83 ms
>   locker_code = ? setInt(7)                 20건     10.3 ms
> ```
>
> ```text title="_실습/results/api_binding.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> java_lab_locker 100,000줄 · locker_no는 정수 열, locker_code는 글자 열
>   locker_no = ?   setInt(7)                 20건     0.24 ms
>   locker_no = ?   setBigDecimal(7.0)        20건     13.3 ms
>   locker_no = ?   setString("7")         ERROR: operator does not exist: integer = character varying
>   locker_code = ? setString("7")            20건     0.14 ms
>   locker_code = ? setInt(7)              ERROR: operator does not exist: character varying = integer
> ```

#### "바꿨다"는 수를 믿기 전에 뜻을 확인해요

`executeUpdate()`가 돌려준 수로 "내가 빌렸다"를 판단하는 코드가 많아요. 이미 `RENTED`인 줄을 다시 `RENTED`로 바꿔도 1이 나와요.

![[DB-19_바뀐_줄_수.svg]]

MySQL 드라이버는 기본으로 바뀐 줄이 아니라 **조건에 맞은 줄**을 세고, PostgreSQL도 값이 같든 다르든 조건에 맞은 줄을 모두 세요. 그래서 이전 상태를 조건에 넣어요. 자전거 한 대를 두고 다툴 때 이 방법이 주인공이 돼요([[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]).

**SQL: 비어 있을 때만 빌리기**

```sql
-- (발췌)
UPDATE bike SET state = 'RENTED' WHERE bike_id = ? AND state = 'IDLE';
```

> [!quote]- 원본: MySQL 드라이버가 돌려준 수
>
> ```text title="_실습/results/api_rowcount.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> 접속 옵션: 기본값
>   이미 RENTED인 줄을 RENTED로 UPDATE   executeUpdate() = 1
>   조건에 맞는 줄이 없는 UPDATE         executeUpdate() = 0
> 접속 옵션: useAffectedRows=true
>   이미 RENTED인 줄을 RENTED로 UPDATE   executeUpdate() = 0
>   조건에 맞는 줄이 없는 UPDATE         executeUpdate() = 0
> ```
>
> [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?|06장]]에서 본 `mysql` 명령줄 도구는 같은 일에 `Changed: 0`이라고 했어요. `useAffectedRows=true`를 켜면 드라이버도 0을 돌려주지만, 드라이버 문서는 JDBC 표준과 어긋나서 많은 프로그램이 깨질 수 있다고 해요. PostgreSQL은 1을 돌려줘요.

### 19.3 연결을 만드는 값은 조회보다 비싸요

연결 하나를 새로 만들려면 TCP 연결, 암호화 협상, 사용자 확인, 세션 준비가 필요해요. 기본키로 한 줄을 찾는 요청을 두 방법으로 쟀어요.

![[DB-19_연결의_값.svg]]

그래서 연결을 미리 만들어 두고 빌려 써요. 이것이 **커넥션 풀**(connection pool)이에요. 자바에서는 HikariCP가 널리 쓰이고, 스프링 부트의 기본이기도 해요.

풀은 연결의 개수를 **제한하는** 일도 해요. 다 빌려 가면 다음 요청은 줄을 서요.

> [!quote]- 원본: 100번의 중앙값과 p95 (직접 실행, 같은 컴퓨터)
>
> ```text title="_실습/results/api_connect.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> 대여 한 건 조회, 100번의 중앙값 / p95
>   매번 새로 연결           12.9 ms     18.9 ms
>   풀에서 빌려 쓰기         0.57 ms     0.91 ms
> ```
>
> ```text title="_실습/results/api_connect.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> 대여 한 건 조회, 100번의 중앙값 / p95
>   매번 새로 연결           9.25 ms     11.2 ms
>   풀에서 빌려 쓰기         0.09 ms     0.29 ms
> ```

### 19.4 왕복 횟수가 응답 시간을 정해요

최근 대여 100건과 이용자마다 지금까지 탄 횟수를 함께 보여 줘요. 가장 쉽게 떠오르는 코드는 대여마다 한 번씩 물어요. 목록 1번에 대여 수만큼 N번, 그래서 **N+1 문제**라고 해요.

![[DB-19_왕복_횟수.svg]]

각 조회는 인덱스를 잘 쓰고 1ms도 안 걸려요. 느린 것은 오가는 길이라 **101 × 왕복 시간**이라는 곱셈으로 예상할 수 있어요. 개발할 때는 DB가 같은 컴퓨터에 있어서 지나치기 쉬워요.

JPA에서는 `ride.getRider().getName()`처럼 평범한 코드 한 줄이 이 일을 해서 더 눈에 안 띄어요.

**SQL: 대여마다 한 번씩 물으면 100번**

```sql
-- (발췌)
SELECT COUNT(*) FROM rental WHERE rider_id = ?;
```

**SQL: 이용자를 모아 한 번에 물으면 1번**

```sql
-- (발췌)
SELECT rider_id, COUNT(*) FROM rental
WHERE rider_id IN (?, ?, ...)
GROUP BY rider_id;
```

| 고치는 방법 | 어울리는 때 | 조심할 점 |
|---|---|---|
| `IN (...)`으로 모아서 한 번 | 목록을 먼저 얻고 덧붙일 값이 있을 때 | 목록이 수천 개면 나눠서 보내요 |
| 조인으로 처음부터 한 번에 | 덧붙일 것이 한 줄씩일 때 | 일대다를 여러 개 이으면 줄이 불어나요([[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]]) |
| 집계를 먼저 하고 조인 | 건수나 합계를 덧붙일 때 | [[#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?\|17장]]처럼 재 보고 정해요 |

> [!warning] 조회 수만 줄인다고 끝이 아니에요
> `IN` 목록에 화면에 안 쓰는 이용자까지 넣거나, 조인으로 줄이 열 배로 불어나면 왕복은 줄고 읽는 양이 늘어요. **왕복 횟수와 읽은 줄 수를 함께** 보세요.

> [!quote]- 자바: 하나씩 묻는 코드와 모아서 묻는 코드
>
> ```java title="_실습/java/ApiLab.java#nplus1"
> /** 대여마다 이용자의 총 대여 수를 한 번씩 물어요. 목록 1번 + 대여 수만큼 N번 */
> static Map<String, Integer> oneByOne(Connection con, List<Ride> rides)
>         throws SQLException {
>     Map<String, Integer> counts = new HashMap<>();
>     for (Ride ride : rides) {
>         try (PreparedStatement ps = con.prepareStatement(
>                 "SELECT COUNT(*) FROM rental WHERE rider_id = ?")) {
>             ps.setString(1, ride.riderId());
>             try (ResultSet rs = ps.executeQuery()) {
>                 rs.next();
>                 counts.put(ride.riderId(), rs.getInt(1));
>             }
>         }
>     }
>     return counts;
> }
> 
> /** 필요한 이용자를 모아 한 번에 물어요. */
> static Map<String, Integer> together(Connection con, List<Ride> rides)
>         throws SQLException {
>     List<String> riders = rides.stream()
>             .map(Ride::riderId).distinct().toList();
>     String marks = String.join(", ", Collections.nCopies(riders.size(), "?"));
>     Map<String, Integer> counts = new HashMap<>();
>     try (PreparedStatement ps = con.prepareStatement(
>             "SELECT rider_id, COUNT(*) FROM rental "
>             + "WHERE rider_id IN (" + marks + ") GROUP BY rider_id")) {
>         for (int i = 0; i < riders.size(); i++)
>             ps.setString(i + 1, riders.get(i));
>         try (ResultSet rs = ps.executeQuery()) {
>             while (rs.next()) counts.put(rs.getString(1), rs.getInt(2));
>         }
>     }
>     return counts;
> }
> ```

> [!quote]- 원본: 거리를 바꿔 가며 잰 시간 (10번의 중앙값, 직접 실행)
>
> ```text title="_실습/results/api_roundtrip.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> 대여 100건과 이용자별 총 대여 수. 10번의 중앙값
>   더한 왕복 지연        SELECT 1 한 번     하나씩(101번)     모아서(2번)
>   없음(같은 컴퓨터)            0.65 ms           69.4 ms         7.80 ms
>   약 1 ms                      1.97 ms          230.5 ms         12.0 ms
>   약 5 ms                      6.33 ms          653.6 ms         21.0 ms
>   (두 방법의 답이 같은지 매번 비교했어요)
> ```
>
> ```text title="_실습/results/api_roundtrip.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> 대여 100건과 이용자별 총 대여 수. 10번의 중앙값
>   더한 왕복 지연        SELECT 1 한 번     하나씩(101번)     모아서(2번)
>   없음(같은 컴퓨터)            0.22 ms           15.9 ms         2.53 ms
>   약 1 ms                      1.80 ms          197.8 ms         5.82 ms
>   약 5 ms                      6.14 ms          619.5 ms         14.2 ms
>   (두 방법의 답이 같은지 매번 비교했어요)
> ```
>
> 실제 서비스의 DB는 다른 컴퓨터에 있으니, DB 앞에 데이터를 조금씩 늦게 전달하는 중계기를 세워 거리를 흉내 냈어요. "약 1 ms"를 더해도 중계기가 깨어나고 옮기는 시간이 붙어서, 실제로 걸린 `SELECT 1` 한 번의 시간을 함께 적었어요. 그림의 "왕복 한 번"이 그 값이에요.

### 19.5 여러 줄을 쓸 때도 왕복이 문제예요

알림 1,000줄을 넣었어요. 왕복 지연은 약 1ms를 더했어요.

![[DB-19_배치_네_가지.svg]]

- **줄마다 커밋**하면 왕복에 더해, 커밋할 때마다 기록을 디스크에 확실히 남기는 시간이 들어요([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?|25장]]).
- **`addBatch`만으로는 부족할 수 있어요.** MySQL 드라이버는 기본값에서 배치를 받아 놓고도 한 줄씩 보내요. `rewriteBatchedStatements=true`를 켜야 `VALUES (...), (...), ...` 하나로 합쳐 보내요.
- **PostgreSQL 드라이버**는 기본값에서도 답을 기다리지 않고 이어 보내서 빨라요. `reWriteBatchedInserts=true`를 켜면 합쳐 보내서 더 줄어요.
- **도중에 한 줄이 실패하면** 어떻게 할지 정해 두세요. 한 트랜잭션이면 모두 되돌리고 다시 시도하는 것이 가장 단순해요([[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?|20장]]).

"배치를 썼다"가 아니라 "왕복이 몇 번이었나"를 확인하세요.

**자바: 커밋과 배치만 바꿔 넣기**

```java title="_실습/java/ApiLab.java#batch"
static void insertRows(Connection con, boolean oneTransaction, boolean batch)
        throws SQLException {
    con.setAutoCommit(!oneTransaction);
    try (PreparedStatement ps = con.prepareStatement(
            "INSERT INTO java_lab_event (event_id, memo) VALUES (?, ?)")) {
        for (int i = 1; i <= 1000; i++) {
            ps.setInt(1, i);
            ps.setString(2, "반납 알림 " + i);
            if (batch) ps.addBatch(); else ps.executeUpdate();
        }
        if (batch) ps.executeBatch();
    }
    if (oneTransaction) con.commit();
    con.setAutoCommit(true);
}
```

> [!quote]- 원본: 네 방법의 시간 (3번의 중앙값, 직접 실행)
>
> ```text title="_실습/results/api_batch.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> 1,000줄 넣기, 왕복 지연 약 1 ms 더함. 3번의 중앙값
>       3028 ms  한 줄씩, 줄마다 커밋
>       1999 ms  한 줄씩, 마지막에 한 번 커밋
>       2012 ms  addBatch, 드라이버 기본값
>         22 ms  addBatch + rewriteBatchedStatements=true
> ```
>
> ```text title="_실습/results/api_batch.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> 1,000줄 넣기, 왕복 지연 약 1 ms 더함. 3번의 중앙값
>       2261 ms  한 줄씩, 줄마다 커밋
>       1907 ms  한 줄씩, 마지막에 한 번 커밋
>         20 ms  addBatch, 드라이버 기본값
>         11 ms  addBatch + reWriteBatchedInserts=true
> ```

### 19.6 연결을 쥔 채 딴 일을 하면 모두가 기다려요

대여를 승인하려면 외부 결제사에 확인을 받아야 하고, 50ms가 걸린다고 해요. 풀에는 연결이 5개, 요청은 동시에 40개예요.

![[DB-19_연결을_쥔_채.svg]]

연결을 쥐고 기다리면 한 번에 다섯 요청만 나아가요. 마지막 묶음은 앞의 일곱 묶음을, 곧 7 × 50 = 350ms를 기다려요. SQL은 1ms도 안 걸리는데 응답은 400ms가 넘어요.

**자바: 외부 호출을 `try` 안에서 하느냐, 밖에서 하느냐**

```java title="_실습/java/ApiLab.java#pool"
/** 요청 하나. 외부 결제 확인(50 ms)을 연결을 쥔 채로 하거나, 놓고 나서 해요. */
static double[] request(DataSource ds, boolean holdWhileCalling)
        throws Exception {
    long start = System.nanoTime();
    long got;
    try (Connection con = ds.getConnection()) {
        got = System.nanoTime();
        lookup(con, "R037759");
        if (holdWhileCalling) Thread.sleep(50);    // 외부 호출 흉내
    }
    if (!holdWhileCalling) Thread.sleep(50);
    return new double[]{ms(got - start), ms(System.nanoTime() - start)};
}
```

#### 대기 제한을 줄이면 빨라지지 않고 실패해요

| 외부 호출 | 대기 제한 | 응답 최대 (MySQL / PostgreSQL) | 실패 |
|---|---:|---:|---:|
| 연결을 쥔 채 | 3,000ms | 420ms / 410ms | 0건 |
| 연결을 쥔 채 | 250ms | 262ms / 260ms | **15건** |
| 연결을 놓고 | 250ms | 57ms / 62ms | 0건 |

250ms 안에 연결을 받는 것은 다섯 묶음, 25건뿐이에요. 제한 시간은 문제를 없애는 도구가 아니라, 무한정 기다리지 않고 **빨리 알려 주는** 도구예요.

> [!quote]- 원본: 대기와 응답을 잰 표 (직접 실행)
>
> ```text title="_실습/results/api_pool.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> 풀 크기 5, 동시에 요청 40개, 요청마다 외부 호출 50 ms
>   외부 호출          대기 제한   대기 중앙값     대기 최대     응답 최대    실패
>   연결을 쥔 채         3000 ms      156.5 ms      366.6 ms      419.8 ms     0건
>   연결을 놓고          3000 ms       4.38 ms       15.4 ms       67.0 ms     0건
>   연결을 쥔 채          250 ms      101.3 ms      209.4 ms      262.4 ms    15건
>   연결을 놓고           250 ms       0.03 ms       4.15 ms       56.9 ms     0건
> ```
>
> ```text title="_실습/results/api_pool.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> 풀 크기 5, 동시에 요청 40개, 요청마다 외부 호출 50 ms
>   외부 호출          대기 제한   대기 중앙값     대기 최대     응답 최대    실패
>   연결을 쥔 채         3000 ms      153.7 ms      358.6 ms      409.7 ms     0건
>   연결을 놓고          3000 ms       4.78 ms       10.6 ms       61.6 ms     0건
>   연결을 쥔 채          250 ms      101.7 ms      207.9 ms      259.9 ms    15건
>   연결을 놓고           250 ms       3.11 ms       9.37 ms       62.0 ms     0건
> ```

> [!question]- 풀을 40으로 키우면 되지 않나요?
> 이 실습만 보면 그래요. 하지만 연결은 DB 서버의 메모리와 CPU를 써요. 요청이 200개로 늘면 풀을 또 키워야 하고, 서버가 열 대면 연결은 열 배예요. HikariCP의 안내도 연결이 너무 많으면 성능이 오히려 나빠진다고 경고해요. **연결을 쥐는 시간**을 줄이는 것이 먼저이고, 개수는 재면서 조금씩 조정해요.

**스프링의 `@Transactional` 안에서 외부 API를 부르면 바로 이 상황이 돼요.** 트랜잭션이 연결을 쥐고 있고, 앞에서 잠근 줄까지 그동안 잠겨 있어요([[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?|22장]]). 그렇다고 결제 확인을 밖으로 그냥 옮기면 "확인은 됐는데 저장은 실패"가 생겨요. 안전하게 푸는 방법은 [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]에서 다뤄요.

### 19.7 API 하나를 끝까지 쪼개 봐요

대여 100건과 이용자별 횟수를 돌려주는 `GET /rides`를 진짜 HTTP 서버로 띄우고, 조각마다 시계를 달았어요. PostgreSQL에서 잰 결과예요.

![[DB-19_두_번_고치기.svg]]

| 상태 | SQL 왕복 | 그 가운데 DB 안 | 그 밖 | 응답 전체 |
|---|---:|---:|---:|---:|
| 처음(하나씩 101번) | 227ms | 7.5ms | 48ms | 276ms |
| 조회를 모으고(2번) | 6.7ms | 1.7ms | 45ms | 52ms |
| HTTP 설정까지 | 6.2ms | 1.5ms | 2.2ms | 8.5ms |

- **처음.** DB가 7.5ms만 일했다는 DBA의 말도, SQL에 227ms를 썼다는 개발자의 말도 맞아요. 차이 220ms는 오간 길이에요. 인덱스를 아무리 다듬어도 7.5ms 안에서만 줄어들어요.
- **조회를 모은 뒤.** DB도 자바 코드도 아닌 45ms가 남았어요. 두 제품, 두 방법에서 비슷하게 나왔으니 **DB와 상관없는 고정 비용**이에요.
- **HTTP 설정.** 응답의 머리말과 본문을 따로 보내는 방식을 의심해서 설정을 바꾸니 43ms가 사라졌어요.

DB 안에서 줄인 시간은 약 6ms뿐이에요. 가져갈 것은 순서예요. **쪼개고, 가장 큰 조각을 보고, 설명이 안 되는 조각이 남으면 더 쪼개요.**

> [!note]- 더 깊이: 45ms는 왜 생겼나요?
>
> 작은 조각을 보낼 때 TCP는 앞 조각의 확인을 기다렸다가 다음 조각을 보내기도 해요(네이글 알고리즘). 받는 쪽은 확인을 모아서 늦게 보내기도 해서, 서로 기다리는 일이 생겨요. JDK의 간이 HTTP 서버에는 이 기다림을 끄는 설정(`sun.net.httpserver.nodelay`)이 있고 기본값이 꺼짐이에요.
>
> 켜자마자 사라진 것을 보고 한 **추정**이고, 패킷을 떠서 확인하지는 않았어요. 톰캣 같은 서버는 구조가 달라서 같은 증상이 없을 수 있어요.

> [!quote]- 자바: 조각마다 시계를 단 코드
>
> ```java title="_실습/java/ApiLab.java#handle"
> static String handle(DataSource ds, boolean together, List<Timing> timings)
>         throws Exception {
>     Timing t = new Timing();
>     long a = System.nanoTime();
>     List<Ride> rides = new ArrayList<>();
>     Map<String, Integer> counts = new HashMap<>();
>     try (Connection con = ds.getConnection()) {
>         t.poolWait = System.nanoTime() - a;              // 연결을 기다린 시간
>         query(con, t, "SELECT rental_id, station_id, rider_id, fee_krw "
>                 + "FROM rental WHERE tenant_id = 'A' "
>                 + "ORDER BY rental_id DESC LIMIT 100",
>                 List.of(), rs -> rides.add(new Ride(
>                         rs.getString(1), rs.getString(2), rs.getString(3),
>                         (Integer) rs.getObject(4))));
>         List<String> riders = rides.stream()
>                 .map(Ride::riderId).distinct().toList();
>         if (together) {
>             String marks = String.join(", ",
>                     Collections.nCopies(riders.size(), "?"));
>             query(con, t, "SELECT rider_id, COUNT(*) FROM rental "
>                     + "WHERE rider_id IN (" + marks + ") GROUP BY rider_id",
>                     riders, rs -> counts.put(rs.getString(1), rs.getInt(2)));
>         } else {
>             for (Ride r : rides)
>                 query(con, t, "SELECT rider_id, COUNT(*) FROM rental "
>                         + "WHERE rider_id = ? GROUP BY rider_id",
>                         List.of(r.riderId()),
>                         rs -> counts.put(rs.getString(1), rs.getInt(2)));
>         }
>     }
>     long j = System.nanoTime();
>     StringBuilder json = new StringBuilder("[");
>     for (Ride r : rides) {
>         if (json.length() > 1) json.append(',');
>         json.append("{\"rentalId\":\"").append(r.rentalId())
>             .append("\",\"feeKrw\":").append(r.fee())
>             .append(",\"riderRideCount\":").append(counts.get(r.riderId()))
>             .append('}');
>     }
>     json.append(']');
>     t.json = System.nanoTime() - j;                  // 글자로 바꾼 시간
>     timings.add(t);
>     return json.toString();
> }
> 
> interface RowReader { void read(ResultSet rs) throws SQLException; }
> static void query(Connection con, Timing t, String sql, List<String> params,
>                   RowReader reader) throws SQLException {
>     try (PreparedStatement ps = con.prepareStatement(sql)) {
>         for (int i = 0; i < params.size(); i++)
>             ps.setString(i + 1, params.get(i));
>         long s = System.nanoTime();
>         try (ResultSet rs = ps.executeQuery()) {
>             long f = System.nanoTime();
>             t.sql += f - s;                      // SQL을 보내고 답이 올 때까지
>             while (rs.next()) reader.read(rs);
>             t.fetch += System.nanoTime() - f;    // 줄을 자바 객체로 바꾼 시간
>         }
>         if (!mysql) collectPgDuration(ps);
>     }
>     t.queries++;
> }
> ```
>
> DB 안의 시간은 앱이 아니라 **DB 서버가 스스로 잰 값**이에요. MySQL은 `performance_schema`의 문장별 통계에서, PostgreSQL은 `log_min_duration_statement` 설정으로 받은 알림에서 읽었어요.

> [!quote]- 원본: 처음과 조회를 모은 뒤 (두 방법의 JSON이 같은지 매번 확인)
>
> ```text title="_실습/results/api_api.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> GET /rides (대여 100건 + 이용자별 총 대여 수), DB까지 왕복 약 1 ms 더함. 30번의 중앙값(DB 안에서만 평균)
>   방법      쿼리    풀 대기   SQL 왕복 (DB 안에서)    줄 읽기       JSON      그 밖   응답 전체
>   하나씩     101    0.03 ms   226.4 ms   (26.3 ms)    0.67 ms    0.07 ms    52.8 ms    280.0 ms
>   모아서       2    0.03 ms    11.5 ms   (7.15 ms)    0.09 ms    0.04 ms    44.5 ms     56.2 ms
> ```
>
> ```text title="_실습/results/api_api.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> GET /rides (대여 100건 + 이용자별 총 대여 수), DB까지 왕복 약 1 ms 더함. 30번의 중앙값(DB 안에서만 평균)
>   방법      쿼리    풀 대기   SQL 왕복 (DB 안에서)    줄 읽기       JSON      그 밖   응답 전체
>   하나씩     101    0.03 ms   227.2 ms   (7.54 ms)    0.40 ms    0.08 ms    48.2 ms    275.9 ms
>   모아서       2    0.03 ms    6.67 ms   (1.71 ms)    0.04 ms    0.04 ms    45.3 ms     52.0 ms
> ```

> [!quote]- 원본: HTTP 설정을 켠 뒤 (`./lab.sh java ApiLab pg api --nodelay`)
>
> ```text title="_실습/results/api_api_nodelay.mysql.txt"
> MySQL 8.4.13 · MySQL Connector/J mysql-connector-j-26.10.0
> GET /rides (대여 100건 + 이용자별 총 대여 수), DB까지 왕복 약 1 ms 더함. 30번의 중앙값(DB 안에서만 평균)
>   방법      쿼리    풀 대기   SQL 왕복 (DB 안에서)    줄 읽기       JSON      그 밖   응답 전체
>   하나씩     101    0.03 ms   232.1 ms   (25.7 ms)    0.67 ms    0.08 ms    9.58 ms    242.4 ms
>   모아서       2    0.02 ms    11.1 ms   (6.75 ms)    0.09 ms    0.04 ms    2.50 ms     13.8 ms
> ```
>
> ```text title="_실습/results/api_api_nodelay.pg.txt"
> PostgreSQL 17.12 · PostgreSQL JDBC Driver 42.7.15
> GET /rides (대여 100건 + 이용자별 총 대여 수), DB까지 왕복 약 1 ms 더함. 30번의 중앙값(DB 안에서만 평균)
>   방법      쿼리    풀 대기   SQL 왕복 (DB 안에서)    줄 읽기       JSON      그 밖   응답 전체
>   하나씩     101    0.02 ms   225.3 ms   (7.34 ms)    0.44 ms    0.08 ms    7.07 ms    232.9 ms
>   모아서       2    0.01 ms    6.24 ms   (1.54 ms)    0.03 ms    0.04 ms    2.17 ms     8.50 ms
> ```

### 19.8 틀려 보기: 평균 하나로 보고하기

"SQL 평균 0.07ms입니다. DB는 문제없습니다." 숫자는 맞아요(7.5ms ÷ 101번). 그런데 결론은 틀렸어요.

| 보고에서 빠진 것 | 채우면 보이는 것 |
|---|---|
| 요청 하나에 몇 번 불렸나 | 101번 |
| 어디서 잰 시간인가 | DB 안에서 잰 것이라 왕복이 빠졌어요 |
| 기다린 시간 | 연결을 빌리려고 기다린 시간이 빠졌어요 |
| 느린 쪽의 값 | 중앙값이 멀쩡해도 p95가 나쁠 수 있어요 |

시간을 말할 때는 **어디서부터 어디까지, 몇 번, 중앙값인지 p95인지**를 함께 적어요.

### 19.9 실무로 넓히기

- **요청마다 쿼리 수를 세요.** 응답 시간 로그에 쿼리 횟수와 풀 대기 시간을 함께 남기면 N+1과 풀 부족을 바로 가려낼 수 있어요. 테스트에서 "이 API는 쿼리 3번 이하"를 확인하면 다시 생기는 것도 막아요.
- **큰 결과를 한꺼번에 받지 않아요.** 두 드라이버 모두 기본으로 결과를 전부 메모리에 올려요. 백만 줄 내보내기는 나눠 읽기(fetch size)나 [[#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?|18장]]의 커서로 해요. PostgreSQL 드라이버는 자동 커밋을 꺼야 나눠 읽기가 켜지고, MySQL 드라이버는 별도 설정이 필요해요.
- **화면에 필요한 모양으로 조회해요.** 엔티티를 통째로 읽어 JSON으로 바꾸면 안 쓰는 열까지 읽고, 변환 중에 숨은 조회가 또 나가요. 필요한 열만 담은 DTO로 읽으면 두 문제가 함께 사라져요.
- **제한 시간은 바깥이 더 길게.** DB 문장 제한 < 연결 대기 제한 < API 제한 < 클라이언트 제한의 순서가 아니면, 안쪽 일이 끝나기 전에 바깥이 먼저 포기하고 다시 요청해서 부하가 두 배가 돼요. 다시 요청해도 안전한 설계는 [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?|23장]]에서 다뤄요.

### 19.10 직접 해 보기

- **먼저 고칠 조각 고르기.** 어떤 API를 잰 표예요(연습용으로 지어낸 숫자). 가장 먼저 고칠 것과, 고친 뒤의 응답 시간을 어림하세요.

| 조각 | 시간 |
|---|---:|
| 풀 대기 | 2 ms |
| SQL 왕복(쿼리 51번) | 180 ms |
| DB 안에서 | 26 ms |
| 줄 읽기 | 3 ms |
| JSON | 4 ms |
| 응답 전체 | 195 ms |

- **풀을 두 배로.** `ApiLab.java`의 풀 크기를 10으로 바꾸고 `pool`을 실행하세요. 연결을 쥔 채일 때의 대기 최대가 얼마가 될지 **먼저 계산해서 적고** 비교하세요.
- **두 사람이 성공한 대여.** 이미 `RENTED`인 자전거에 `UPDATE bike SET state = 'RENTED' WHERE bike_id = 'B001'`을 보내고 `executeUpdate() == 1`이면 대여 성공으로 처리하는 코드가 있어요. 무엇이 잘못됐고 어떻게 고치나요?

> [!success]- 해설: 왕복 51번을 줄이면 195ms가 47ms쯤 돼요
> SQL 왕복이 가장 커요. 한 번 왕복은 (180 − 26) ÷ 51 ≈ 3ms예요. 두 번으로 줄이면 길에서 쓰는 시간은 약 6ms예요.
>
> DB 안의 26ms도 여러 번 나눠 찾던 것을 모아 찾으면 대개 줄지만, 보수적으로 그대로 둬도 6 + 26 = 32ms예요. 응답 전체는 195 − 180 + 32 ≈ 47ms쯤이에요. 인덱스를 먼저 고쳐 DB 안의 시간을 0으로 만들어도 169ms가 남는 것과 비교해 보세요.

> [!success]- 해설: 풀이 10이면 대기 최대는 약 150ms예요
> 열 개씩 네 묶음이니 마지막 묶음은 앞의 세 묶음을 기다려요. MySQL에서 직접 재 보니 157.9ms였어요. 풀을 두 배로 늘려도 대기가 남지만, 연결을 놓고 기다리는 쪽은 풀 5개로도 15ms 남짓이었어요.

> [!success]- 해설: 조건에 `state = 'IDLE'`을 넣어요
> 두 드라이버 모두 조건에 맞은 줄 수를 돌려주니, 이미 빌려 간 자전거에도 1이 나와서 두 번째 사람도 "성공"이 돼요. `WHERE bike_id = 'B001' AND state = 'IDLE'`처럼 **이전 상태를 조건에** 넣고, 1이면 성공, 0이면 실패로 처리해요.

**맞았는지 판정하는 법.** 여러분의 API 하나를 골라 19.7절의 표처럼 조각을 채우고, "그 밖"이 전체의 10%보다 작아질 때까지 쪼갰으면 돼요. 설명 안 되는 시간이 크게 남았다면 아직 원인을 못 찾은 거예요.

### 19.11 복습하고 넘어가기

**핵심 세 문장**

1. 응답 시간은 연결 대기, SQL 왕복, DB 실행, 줄 읽기, 변환, 전송의 합이니, 나눠서 재고 가장 큰 조각부터 고쳐요.
2. 빠른 SQL도 100번 오가면 느려요. 조회는 모아서, 쓰기는 배치로 보내고 실제 왕복 횟수를 확인해요.
3. 연결은 모두가 나눠 쓰는 자원이니, 쥔 채로 외부 호출을 기다리지 않아요.

**흔한 오해**

| 오해 | 실제 |
|---|---|
| "DB 실행 시간이 짧으니 DB와 상관없다" | 왕복 횟수와 연결 대기는 DB를 **쓰는 방식**의 문제예요 |
| "커넥션 풀은 클수록 좋다" | 연결마다 DB의 자원을 쓰고, 너무 많으면 오히려 느려져요 |
| "`addBatch`를 쓰면 한 번에 간다" | 드라이버와 설정에 따라 한 줄씩 갈 수 있어요 |

**면접 질문.** "쿼리는 1ms인데 API 응답은 300ms입니다. 어떻게 원인을 찾으시겠어요?" 이어지는 질문: "커넥션 풀 크기를 늘리면 해결될까요?" 모범 답변은 [[DB_면접_문제집#면접 19. 쿼리는 1ms인데 API 응답은 300ms입니다. 어떻게 원인을 찾으시겠어요?|면접 19]]에 있어요.

**근거.** 드라이버의 동작은 MySQL Connector/J의 [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html)(`rewriteBatchedStatements` 기본값 `false`), [Connection](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-connection.html)(`useAffectedRows`), [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html)(결과를 메모리에 모두 올림)와 [pgJDBC README](https://github.com/pgjdbc/pgjdbc/blob/master/README.md)(`reWriteBatchedInserts`), [Issuing a Query and Processing the Result](https://jdbc.postgresql.org/documentation/query/)에서 확인했어요. 풀의 설정과 주의는 [HikariCP README](https://github.com/brettwooldridge/HikariCP), HTTP 서버의 `nodelay` 기본값은 [Java 21 jdk.httpserver](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.httpserver/module-summary.html)를 봤어요. 45ms가 네이글 알고리즘과 늦은 확인이 겹친 탓이라는 설명은, 설정 하나로 사라진 것을 보고 한 **추정**이에요. 패킷을 직접 떠서 확인하지는 않았어요.

**다음 부로.** 5부에서 읽는 일을 빠르게 만들었어요. 6부에서는 여러 사람이 **동시에 바꿀 때**를 다뤄요. 먼저 [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?|20장]]에서 여러 SQL을 "모두 되거나 모두 안 되거나"로 묶는 법부터 시작해요.
