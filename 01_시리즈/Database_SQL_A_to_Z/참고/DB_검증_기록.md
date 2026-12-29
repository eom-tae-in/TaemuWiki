---
title: Database & SQL A to Z 검증 기록
tags: [database]
checked: 2026-12-23
---

# Database & SQL A to Z 검증 기록

**본문의 결과는 MySQL 8.4.13과 PostgreSQL 17.12에서 실행해 받은 값이에요. 확인하지 못한 것은 아래에 따로 적었어요.**

![[DB-참고_검증한_양.svg]]

- SQL의 결과는 도구가 실행하고 표에 채웠어요. **손으로 고친 값은 없어요.**
- 규칙과 약속은 공식 문서에서 찾아 본문의 "근거"에 적었어요.
- 실습 환경의 시간은 다른 컴퓨터에서 달라져요. 줄 수와 답은 같아야 해요.

## 근거의 네 등급

| 등급 | 뜻 | 본문에서 이렇게 보여요 |
|---|---|---|
| 직접 실행 | 두 제품에서 돌려서 받은 값 | `실행 결과`라는 이름표와 제품의 버전 |
| 공식 문서 확인 | 문서를 열어 해당 문장을 찾음 | 장 끝의 "근거"에 링크 |
| 예상 결과 | 실행하지 않고 규칙으로 미루어 본 값 | `(실행 안 함)`이나 "실행하지 않았어요"라고 적음 |
| 미확인 | 실행도, 문서 확인도 못 함 | 아래의 [[#확인하지 못한 것\|'확인하지 못한 것']] |

직접 실행한 것과 문서의 약속은 달라요. 실험에서 **일어난 것**은 확실한 증거지만, 안 일어난 것은 "이번에는 안 일어났다"일 뿐이에요. 그래서 "막아 준다"는 말은 문서로 뒷받침했어요.

## 실행한 환경

| 항목 | 값 |
|---|---|
| MySQL | 8.4.13 (`mysql:8.4` 이미지), InnoDB, `utf8mb4_0900_ai_ci` |
| PostgreSQL | 17.12 (`postgres:17` 이미지) |
| 심화에서만 | MariaDB 11.4 ([[DB-5부_계획을_읽고_느린_쿼리_고치기#16.8 (심화) MariaDB는 다른 명령을 써요\|16.8절]]) |
| 자바 | JDK 21, MySQL Connector/J 26.10.0, pgJDBC 42.7.15, HikariCP 7.1.0 |
| 컴퓨터 | Linux, CPU 코어 4개, Docker 컨테이너 |
| 시간대 | 두 서버 모두 UTC |

## 장마다 실행한 것

숫자는 도구가 실행해서 결과를 저장한 SQL 블록의 수예요. 빈칸은 그 장에 해당하는 실험이 없다는 뜻이에요. 19장과 22장은 SQL 한 문장이 아니라 자바 프로그램과 두 접속으로 실험했어요.

<!-- 표:실행 -->

| 장 | MySQL | PostgreSQL | 두 접속의 결과표 | 도구로 한 실험의 기록 |
|---|---:|---:|---:|---:|
| [[DB-1부_한_행의_의미와_데이터_모델링#00장. 2,500원이 왜 3,500원이 됐을까?\|00장]] | 9 | 9 |  |  |
| [[DB-1부_한_행의_의미와_데이터_모델링#01장. 업무 문장을 어떻게 테이블로 바꿀까?\|01장]] | 6 | 6 |  |  |
| [[DB-1부_한_행의_의미와_데이터_모델링#02장. 같은 값이 저장될 때 왜 달라질까?\|02장]] | 14 | 14 |  |  |
| [[DB-1부_한_행의_의미와_데이터_모델링#03장. 잘못된 데이터를 처음부터 막을 수 있을까?\|03장]] | 12 | 12 |  |  |
| [[DB-2부_읽고_쓰는_SQL의_기본기#04장. 원하는 행만 정확하게 고르는 법은?\|04장]] | 12 | 12 |  |  |
| [[DB-2부_읽고_쓰는_SQL의_기본기#05장. NULL은 0이나 빈 문자열과 무엇이 다를까?\|05장]] | 10 | 9 |  |  |
| [[DB-2부_읽고_쓰는_SQL의_기본기#06장. 한 번의 저장 요청은 어떤 행을 바꿀까?\|06장]] | 13 | 13 |  |  |
| [[DB-2부_읽고_쓰는_SQL의_기본기#07장. 대여 건수와 이용자 수가 왜 다를까?\|07장]] | 10 | 10 |  |  |
| [[DB-3부_여러_테이블에서_정확한_답_구하기#08장. 조인하면 왜 행이 늘거나 사라질까?\|08장]] | 15 | 15 |  |  |
| [[DB-3부_여러_테이블에서_정확한_답_구하기#09장. 조인 없이 존재 여부만 물을 수 있을까?\|09장]] | 15 | 14 |  |  |
| [[DB-3부_여러_테이블에서_정확한_답_구하기#10장. 행을 합치지 않고 순위와 누적합을 구하려면?\|10장]] | 9 | 9 |  |  |
| [[DB-3부_여러_테이블에서_정확한_답_구하기#11장. 일별 통계에서 하루가 사라지면 어떻게 할까?\|11장]] | 11 | 10 |  |  |
| [[DB-4부_SQL_아래에서_일어나는_일#12장. SELECT 한 줄이 DB 서버에서 어떤 단계를 거칠까?\|12장]] | 9 | 12 |  |  |
| [[DB-4부_SQL_아래에서_일어나는_일#13장. 디스크의 한 행은 어떻게 메모리로 들어올까?\|13장]] | 2 | 8 |  |  |
| [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]] | 10 | 10 |  |  |
| [[DB-4부_SQL_아래에서_일어나는_일#15장. 인덱스가 있는데도 왜 전체를 읽을까?\|15장]] | 5 | 9 |  |  |
| [[DB-5부_계획을_읽고_느린_쿼리_고치기#16장. EXPLAIN에서 무엇부터 읽어야 할까?\|16장]] | 8 | 7 |  |  |
| [[DB-5부_계획을_읽고_느린_쿼리_고치기#17장. 결과를 유지하면서 읽는 양을 줄일 수 있을까?\|17장]] | 16 | 15 |  |  |
| [[DB-5부_계획을_읽고_느린_쿼리_고치기#18장. 뒤쪽 페이지로 갈수록 왜 느려질까?\|18장]] | 11 | 10 |  | 2 |
| [[DB-5부_계획을_읽고_느린_쿼리_고치기#19장. SQL은 빠른데 왜 API는 느릴까?\|19장]] |  |  |  | 15 |
| [[DB-6부_트랜잭션과_동시성#20장. 여러 SQL을 하나의 업무로 묶으려면?\|20장]] | 9 | 9 | 2 |  |
| [[DB-6부_트랜잭션과_동시성#21장. 같은 행을 두 번 읽었는데 왜 다르게 보일까?\|21장]] | 1 | 1 | 20 | 1 |
| [[DB-6부_트랜잭션과_동시성#22장. 잠금을 기다리는 것과 교착 상태는 어떻게 다를까?\|22장]] |  |  | 18 | 1 |
| [[DB-6부_트랜잭션과_동시성#23장. 같은 자전거를 두 명이 동시에 요청하면?\|23장]] | 5 | 5 | 5 | 3 |
| [[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24장]] | 11 | 13 | 4 | 3 |
| [[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?\|25장]] | 2 | 3 | 2 | 7 |
| [[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?\|26장]] | 6 | 2 |  | 8 |
| [[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?\|27장]] | 15 | 20 |  | 6 |
| [[DB-8부_나_혼자_재현하고_설명하기#28장. 통계 화면의 숫자를 신뢰할 수 있을까?\|28장]] | 17 | 17 | 4 | 2 |
| [[DB-8부_나_혼자_재현하고_설명하기#29장. 인덱스 하나를 운영에 추가해도 될까?\|29장]] | 5 | 3 |  | 11 |
| [[DB-8부_나_혼자_재현하고_설명하기#30장. 한 번만 승인됐다는 증거는 무엇일까?\|30장]] | 5 | 5 |  | 13 |
| [[DB-8부_나_혼자_재현하고_설명하기#31장. 느린 API와 틀린 통계가 동시에 신고됐다면?\|31장]] | 6 | 6 |  | 8 |
| 연습문제 | 146 | 153 | 6 | |

<!-- /표 -->

연습문제는 정답과 일부러 틀린 답을 기본 데이터와 변형 데이터에서 모두 채점했어요. 126번의 채점이 모두 예상과 같았고, 틀린 답 셋은 기본 데이터를 통과했다가 변형 데이터에서 걸렸어요.

일부러 낸 오류를 빼면 오류로 끝난 블록은 없어요.

## 확인하지 못한 것

| 무엇을 | 왜 | 어떻게 확인할 수 있나요 |
|---|---|---|
| 전원이 끊기거나 디스크가 고장 난 경우 | DB 프로세스를 강제로 끄는 것까지만 해 봤어요([[DB-7부_운영_중인_데이터베이스_다루기#25장. 커밋 직후 서버가 꺼졌다면?\|25장]]) | 버려도 되는 컴퓨터에서 전원을 끊고 커밋한 줄을 세요 |
| 서버가 멀리 떨어진 복제 | 복제 서버를 같은 컴퓨터에 뒀어요([[DB-7부_운영_중인_데이터베이스_다루기#26장. 읽기 서버를 늘리면 어떤 문제가 새로 생길까?\|26장]]) | 두 지역에 놓고 같은 도구를 돌려요. 지연은 여기보다 커요 |
| 1억 건의 크기 | 성능 데이터는 지어낸 10만 건이에요. 24장의 1억 건은 생각 연습이에요 | 데이터 생성기의 건수를 늘려 읽은 줄 수가 어떻게 느는지 봐요 |
| 클라우드의 관리형 DB | 일반 컨테이너에서만 실행했어요 | 설정과 권한이 달라요. 그 서비스의 문서를 먼저 봐요 |
| MySQL 9와 PostgreSQL 18 | 이 교재가 정한 버전이 아니에요 | 이미지의 번호를 바꿔 실행하고 달라진 결과를 찾아요 |
| MySQL Enterprise의 감사와 마스킹, PostGIS | 유료이거나 따로 설치해야 해요 | 문서에서만 확인했어요([[DB-7부_운영_중인_데이터베이스_다루기#27장. 한 DB를 여러 지자체가 함께 써도 될까?\|27장]], [[DB-4부_SQL_아래에서_일어나는_일#14장. 인덱스에서 열 순서가 왜 중요할까?\|14장]]) |
| `gh-ost`, `pt-online-schema-change` | 이름과 쓰임만 소개했고 돌려 보지 않았어요([[DB-7부_운영_중인_데이터베이스_다루기#24장. 서비스 중인 테이블을 어떻게 바꿀까?\|24장]]) | 실습 DB의 `rental`에 열을 더하며 써 봐요 |
| Windows에서의 실습 명령 | Linux에서만 실행했어요 | WSL 안에서 `./lab.sh up`부터 해 봐요 |

## 다시 확인하는 방법

| 확인할 것 | 명령 | 이렇게 나오면 같아요 |
|---|---|---|
| 본문의 모든 SQL | `python3 _설계문서/db_book.py verify` | 저장된 결과와 다른 블록이 없다고 나와요 |
| 한 장의 SQL을 눈으로 | `cd _실습` 뒤 `./lab.sh run mysql 08` | 본문의 표와 같은 값 |
| 빠른 참고의 표 | `python3 _설계문서/db_ref.py` | 표가 바뀌지 않아요 |
| 연습문제의 정답과 오답 | `python3 _실습/tools/drill_selftest.py` | 예상과 다른 것 0 |
| 링크, 그림, 표시 | `python3 _설계문서/db_book.py check` | 문제 0 |

`(변동)`이라고 적힌 블록은 시간이나 추정값처럼 실행할 때마다 달라지는 값이라 견주지 않아요.

## 참고자료

본문의 "근거"에 적은 문서를 모았어요. 뒤의 숫자는 쓴 장이에요. MySQL은 8.4, PostgreSQL은 17의 문서예요. 다른 버전에서는 내용이 다를 수 있어요.

<!-- 표:자료 -->

> [!quote]- MySQL 8.4 공식 문서 (91쪽)
> - [Aggregate Function Descriptions](https://dev.mysql.com/doc/refman/8.4/en/aggregate-functions.html): 00장, 05장, 07장
> - [FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html): 01장, 03장, 14장, 29장
> - [Fractional Seconds in Time Values](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html): 02장
> - [The DATE, DATETIME, and TIMESTAMP Types](https://dev.mysql.com/doc/refman/8.4/en/datetime.html): 02장
> - [CHECK Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html): 03장
> - [Operator Precedence](https://dev.mysql.com/doc/refman/8.4/en/operator-precedence.html): 04장
> - [Working with NULL Values](https://dev.mysql.com/doc/refman/8.4/en/working-with-null.html): 04장
> - [TRUNCATE TABLE Statement](https://dev.mysql.com/doc/refman/8.4/en/truncate-table.html): 06장
> - [UPDATE Statement](https://dev.mysql.com/doc/refman/8.4/en/update.html): 06장
> - [GROUP BY Modifiers](https://dev.mysql.com/doc/refman/8.4/en/group-by-modifiers.html): 07장
> - [MySQL Handling of GROUP BY](https://dev.mysql.com/doc/refman/8.4/en/group-by-handling.html): 07장
> - [JOIN Clause](https://dev.mysql.com/doc/refman/8.4/en/join.html): 08장
> - [Correlated Subqueries](https://dev.mysql.com/doc/refman/8.4/en/correlated-subqueries.html): 09장
> - [Optimizing Derived Tables, View References, and Common Table Expressions](https://dev.mysql.com/doc/refman/8.4/en/derived-table-optimization.html): 09장
> - [WITH (Common Table Expressions)](https://dev.mysql.com/doc/refman/8.4/en/with.html): 09장
> - [Window Function Frame Specification](https://dev.mysql.com/doc/refman/8.4/en/window-functions-frames.html): 10장
> - [CONVERT_TZ()](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-functions.html): 11장
> - [Time Zone Support](https://dev.mysql.com/doc/refman/8.4/en/time-zone-support.html): 11장
> - [Connection Interfaces](https://dev.mysql.com/doc/refman/8.4/en/connection-interfaces.html): 12장
> - [Extended EXPLAIN Output](https://dev.mysql.com/doc/refman/8.4/en/explain-extended.html): 12장
> - [Prepared Statements](https://dev.mysql.com/doc/refman/8.4/en/sql-prepared-statements.html): 12장, 27장
> - [InnoDB Buffer Pool](https://dev.mysql.com/doc/refman/8.4/en/innodb-buffer-pool.html): 13장
> - [Clustered and Secondary Indexes](https://dev.mysql.com/doc/refman/8.4/en/innodb-index-types.html): 13장
> - [The Physical Structure of an InnoDB Index](https://dev.mysql.com/doc/refman/8.4/en/innodb-physical-structure.html): 13장, 14장
> - [Index Condition Pushdown](https://dev.mysql.com/doc/refman/8.4/en/index-condition-pushdown-optimization.html): 14장, 29장, 31장
> - [CREATE INDEX](https://dev.mysql.com/doc/refman/8.4/en/create-index.html): 14장
> - [Range Optimization](https://dev.mysql.com/doc/refman/8.4/en/range-optimization.html): 14장, 29장
> - [Controlling Query Plan Evaluation](https://dev.mysql.com/doc/refman/8.4/en/controlling-query-plan-evaluation.html): 15장
> - [Hash Join Optimization](https://dev.mysql.com/doc/refman/8.4/en/hash-joins.html): 15장
> - [Optimizer Statistics](https://dev.mysql.com/doc/refman/8.4/en/optimizer-statistics.html): 15장
> - [Persistent Optimizer Statistics](https://dev.mysql.com/doc/refman/8.4/en/innodb-persistent-stats.html): 15장
> - [The Optimizer Cost Model](https://dev.mysql.com/doc/refman/8.4/en/cost-model.html): 15장
> - [EXPLAIN Output Format](https://dev.mysql.com/doc/refman/8.4/en/explain-output.html): 16장, 31장
> - [EXPLAIN Statement](https://dev.mysql.com/doc/refman/8.4/en/explain.html): 16장
> - [Server Status Variables](https://dev.mysql.com/doc/refman/8.4/en/server-status-variables.html): 16장
> - [The Slow Query Log](https://dev.mysql.com/doc/refman/8.4/en/slow-query-log.html): 16장
> - [EXCEPT Clause](https://dev.mysql.com/doc/refman/8.4/en/except.html): 17장, 28장
> - [Index Merge Optimization](https://dev.mysql.com/doc/refman/8.4/en/index-merge-optimization.html): 17장
> - [SELECT Statement](https://dev.mysql.com/doc/refman/8.4/en/select.html): 17장
> - [Type Conversion in Expression Evaluation](https://dev.mysql.com/doc/refman/8.4/en/type-conversion.html): 17장
> - [LIMIT Query Optimization](https://dev.mysql.com/doc/refman/8.4/en/limit-optimization.html): 18장
> - [Row Constructor Expression Optimization](https://dev.mysql.com/doc/refman/8.4/en/row-constructor-optimization.html): 18장
> - [InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html): 20장
> - [SAVEPOINT](https://dev.mysql.com/doc/refman/8.4/en/savepoint.html): 20장
> - [START TRANSACTION, COMMIT, and ROLLBACK](https://dev.mysql.com/doc/refman/8.4/en/commit.html): 20장
> - [Statements That Cause an Implicit Commit](https://dev.mysql.com/doc/refman/8.4/en/implicit-commit.html): 20장
> - [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html): 21장, 23장, 30장
> - [InnoDB Multi-Versioning](https://dev.mysql.com/doc/refman/8.4/en/innodb-multi-versioning.html): 21장
> - [Phantom Rows](https://dev.mysql.com/doc/refman/8.4/en/innodb-next-key-locking.html): 21장
> - [SET TRANSACTION](https://dev.mysql.com/doc/refman/8.4/en/set-transaction.html): 21장
> - [Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html): 21장
> - [Deadlock Detection](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlock-detection.html): 22장
> - [How to Minimize and Handle Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html): 22장
> - [InnoDB Locking](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking.html): 22장
> - [Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html): 22장
> - [Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html): 22장, 28장
> - [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html): 22장, 25장
> - [CREATE TRIGGER](https://dev.mysql.com/doc/refman/8.4/en/create-trigger.html): 24장
> - [INSERT … ON DUPLICATE KEY UPDATE](https://dev.mysql.com/doc/refman/8.4/en/insert-on-duplicate.html): 24장
> - [INSERT의 IGNORE](https://dev.mysql.com/doc/refman/8.4/en/insert.html): 24장
> - [Metadata Locking](https://dev.mysql.com/doc/refman/8.4/en/metadata-locking.html): 24장
> - [Online DDL Operations](https://dev.mysql.com/doc/refman/8.4/en/innodb-online-ddl-operations.html): 24장
> - [Online DDL Performance and Concurrency](https://dev.mysql.com/doc/refman/8.4/en/innodb-online-ddl-performance.html): 24장
> - [Backup Types](https://dev.mysql.com/doc/refman/8.4/en/backup-types.html): 25장
> - [Doublewrite Buffer](https://dev.mysql.com/doc/refman/8.4/en/innodb-doublewrite-buffer.html): 25장
> - [InnoDB Recovery](https://dev.mysql.com/doc/refman/8.4/en/innodb-recovery.html): 25장
> - [OPTIMIZE TABLE](https://dev.mysql.com/doc/refman/8.4/en/optimize-table.html): 25장
> - [Point-in-Time Recovery Using Event Positions](https://dev.mysql.com/doc/refman/8.4/en/point-in-time-recovery-positions.html): 25장
> - [Purge Configuration](https://dev.mysql.com/doc/refman/8.4/en/innodb-purge-configuration.html): 25장
> - [Redo Log](https://dev.mysql.com/doc/refman/8.4/en/innodb-redo-log.html): 25장
> - [The Binary Log](https://dev.mysql.com/doc/refman/8.4/en/binary-log.html): 25장
> - [Undo Logs](https://dev.mysql.com/doc/refman/8.4/en/innodb-undo-logs.html): 25장
> - [GTID Functions](https://dev.mysql.com/doc/refman/8.4/en/gtid-functions.html): 26장
> - [Management of RANGE Partitions](https://dev.mysql.com/doc/refman/8.4/en/partitioning-management-range-list.html): 26장
> - [Partition Pruning](https://dev.mysql.com/doc/refman/8.4/en/partitioning-pruning.html): 26장
> - [Partitioning Keys and Unique Keys](https://dev.mysql.com/doc/refman/8.4/en/partitioning-limitations-partitioning-keys-unique-keys.html): 26장
> - [Partitioning Limitations](https://dev.mysql.com/doc/refman/8.4/en/partitioning-limitations.html): 26장
> - [Replication](https://dev.mysql.com/doc/refman/8.4/en/replication.html): 26장
> - [SHOW REPLICA STATUS](https://dev.mysql.com/doc/refman/8.4/en/show-replica-status.html): 26장
> - [Semisynchronous Replication](https://dev.mysql.com/doc/refman/8.4/en/replication-semisync.html): 26장
> - [Using Replication for Scale-Out](https://dev.mysql.com/doc/refman/8.4/en/replication-solutions-scaleout.html): 26장
> - [Data Masking](https://dev.mysql.com/doc/refman/8.4/en/data-masking.html): 27장
> - [Enterprise Audit](https://dev.mysql.com/doc/refman/8.4/en/audit-log.html): 27장
> - [GRANT](https://dev.mysql.com/doc/refman/8.4/en/grant.html): 27장
> - [Privileges Provided by MySQL](https://dev.mysql.com/doc/refman/8.4/en/privileges-provided.html): 27장
> - [Stored Object Access Control](https://dev.mysql.com/doc/refman/8.4/en/stored-objects-security.html): 27장
> - [WITH CHECK OPTION](https://dev.mysql.com/doc/refman/8.4/en/view-check-option.html): 27장
> - [Date and Time Literals](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-literals.html): 28장
> - [Invisible Indexes](https://dev.mysql.com/doc/refman/8.4/en/invisible-indexes.html): 29장
> - [ORDER BY Optimization](https://dev.mysql.com/doc/refman/8.4/en/order-by-optimization.html): 29장
> - [Statement Summary Tables](https://dev.mysql.com/doc/refman/8.4/en/performance-schema-statement-summary-tables.html): 31장

> [!quote]- PostgreSQL 17 공식 문서 (78쪽)
> - [Aggregate Expressions](https://www.postgresql.org/docs/17/sql-expressions.html): 00장, 10장, 12장
> - [Constraints](https://www.postgresql.org/docs/17/ddl-constraints.html): 01장, 03장
> - [Date/Time Types](https://www.postgresql.org/docs/17/datatype-datetime.html): 02장
> - [JSON Types](https://www.postgresql.org/docs/17/datatype-json.html): 02장
> - [Numeric Types](https://www.postgresql.org/docs/17/datatype-numeric.html): 02장
> - [Lexical Structure](https://www.postgresql.org/docs/17/sql-syntax-lexical.html): 04장
> - [Sorting Rows](https://www.postgresql.org/docs/17/queries-order.html): 04장
> - [Aggregate Functions](https://www.postgresql.org/docs/17/functions-aggregate.html): 05장
> - [Logical Operators](https://www.postgresql.org/docs/17/functions-logical.html): 05장
> - [Subquery Expressions](https://www.postgresql.org/docs/17/functions-subquery.html): 05장, 09장
> - [Returning Data from Modified Rows](https://www.postgresql.org/docs/17/dml-returning.html): 06장
> - [TRUNCATE](https://www.postgresql.org/docs/17/sql-truncate.html): 06장
> - [UPDATE](https://www.postgresql.org/docs/17/sql-update.html): 06장
> - [Table Expressions](https://www.postgresql.org/docs/17/queries-table-expressions.html): 07장, 08장, 10장
> - [Limits](https://www.postgresql.org/docs/17/limits.html): 09장
> - [WITH Queries](https://www.postgresql.org/docs/17/queries-with.html): 09장
> - [AT TIME ZONE](https://www.postgresql.org/docs/17/functions-datetime.html): 11장
> - [Set Returning Functions](https://www.postgresql.org/docs/17/functions-srf.html): 11장
> - [Executor](https://www.postgresql.org/docs/17/executor.html): 12장
> - [How Connections Are Established](https://www.postgresql.org/docs/17/connect-estab.html): 12장
> - [PREPARE](https://www.postgresql.org/docs/17/sql-prepare.html): 12장
> - [The Path of a Query](https://www.postgresql.org/docs/17/query-path.html): 12장
> - [Database Page Layout](https://www.postgresql.org/docs/17/storage-page-layout.html): 13장
> - [Query Planning](https://www.postgresql.org/docs/17/runtime-config-query.html): 13장, 15장
> - [Resource Consumption](https://www.postgresql.org/docs/17/runtime-config-resource.html): 13장, 15장
> - [pg_buffercache](https://www.postgresql.org/docs/17/pgbuffercache.html): 13장
> - [Index-Only Scans](https://www.postgresql.org/docs/17/indexes-index-only-scans.html): 14장
> - [Index Types](https://www.postgresql.org/docs/17/indexes-types.html): 14장
> - [Multicolumn Indexes](https://www.postgresql.org/docs/17/indexes-multicolumn.html): 14장
> - [Automatic Vacuuming](https://www.postgresql.org/docs/17/runtime-config-autovacuum.html): 15장
> - [Planner/Optimizer](https://www.postgresql.org/docs/17/planner-optimizer.html): 15장
> - [Statistics Used by the Planner](https://www.postgresql.org/docs/17/planner-stats.html): 15장
> - [EXPLAIN](https://www.postgresql.org/docs/17/sql-explain.html): 16장
> - [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html): 16장, 29장, 31장
> - [Combining Multiple Indexes](https://www.postgresql.org/docs/17/indexes-bitmap-scans.html): 17장
> - [Combining Queries](https://www.postgresql.org/docs/17/queries-union.html): 17장, 28장
> - [Indexes on Expressions](https://www.postgresql.org/docs/17/indexes-expressional.html): 17장
> - [Operator Classes](https://www.postgresql.org/docs/17/indexes-opclass.html): 17장
> - [LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html): 18장
> - [Row and Array Comparisons](https://www.postgresql.org/docs/17/functions-comparisons.html): 18장
> - [BEGIN](https://www.postgresql.org/docs/17/sql-begin.html): 20장
> - [SAVEPOINT](https://www.postgresql.org/docs/17/sql-savepoint.html): 20장
> - [Transactions](https://www.postgresql.org/docs/17/tutorial-transactions.html): 20장
> - [Introduction to MVCC](https://www.postgresql.org/docs/17/mvcc-intro.html): 21장
> - [SET TRANSACTION](https://www.postgresql.org/docs/17/sql-set-transaction.html): 21장
> - [Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html): 21장
> - [System Columns](https://www.postgresql.org/docs/17/ddl-system-columns.html): 21장
> - [Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html): 21장, 23장, 28장, 30장
> - [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html): 22장
> - [Lock Management](https://www.postgresql.org/docs/17/runtime-config-locks.html): 22장
> - [SELECT의 잠금 절](https://www.postgresql.org/docs/17/sql-select.html): 22장
> - [lock_timeout](https://www.postgresql.org/docs/17/runtime-config-client.html): 22장
> - [ALTER TABLE](https://www.postgresql.org/docs/17/sql-altertable.html): 24장
> - [CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html): 24장, 29장
> - [INSERT의 ON CONFLICT](https://www.postgresql.org/docs/17/sql-insert.html): 24장
> - [Asynchronous Commit](https://www.postgresql.org/docs/17/wal-async-commit.html): 25장
> - [Continuous Archiving and PITR](https://www.postgresql.org/docs/17/continuous-archiving.html): 25장
> - [Routine Vacuuming](https://www.postgresql.org/docs/17/routine-vacuuming.html): 25장
> - [SQL Dump](https://www.postgresql.org/docs/17/backup-dump.html): 25장
> - [WAL Configuration](https://www.postgresql.org/docs/17/wal-configuration.html): 25장
> - [WAL 설정](https://www.postgresql.org/docs/17/runtime-config-wal.html): 25장
> - [Write-Ahead Logging](https://www.postgresql.org/docs/17/wal-intro.html): 25장
> - [Failover](https://www.postgresql.org/docs/17/warm-standby-failover.html): 26장
> - [Hot Standby](https://www.postgresql.org/docs/17/hot-standby.html): 26장
> - [Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html): 26장
> - [Table Partitioning](https://www.postgresql.org/docs/17/ddl-partitioning.html): 26장
> - [복제 설정](https://www.postgresql.org/docs/17/runtime-config-replication.html): 26장
> - [CREATE POLICY](https://www.postgresql.org/docs/17/sql-createpolicy.html): 27장
> - [CREATE VIEW](https://www.postgresql.org/docs/17/sql-createview.html): 27장
> - [Privileges](https://www.postgresql.org/docs/17/ddl-priv.html): 27장
> - [Row Security Policies](https://www.postgresql.org/docs/17/ddl-rowsecurity.html): 27장
> - [pg_dump](https://www.postgresql.org/docs/17/app-pgdump.html): 27장
> - [set_config](https://www.postgresql.org/docs/17/functions-admin.html): 27장
> - [로그 설정](https://www.postgresql.org/docs/17/runtime-config-logging.html): 27장
> - [Materialized Views](https://www.postgresql.org/docs/17/rules-materializedviews.html): 28장
> - [DROP INDEX](https://www.postgresql.org/docs/17/sql-dropindex.html): 29장
> - [Heap-Only Tuples](https://www.postgresql.org/docs/17/storage-hot.html): 29장
> - [Error Codes](https://www.postgresql.org/docs/17/errcodes-appendix.html): 30장

> [!quote]- 드라이버, 자바, 그 밖의 자료 (19쪽)
> - [Docker Desktop](https://www.docker.com/products/docker-desktop/): 00장
> - [ResultSet](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/ResultSet.html): 05장
> - [ANALYZE FORMAT=JSON](https://mariadb.com/docs/server/reference/sql-statements/administrative-sql-statements/analyze-and-explain-statements/analyze-format-json): 16장
> - [Connection](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-connection.html): 19장
> - [HikariCP README](https://github.com/brettwooldridge/HikariCP): 19장
> - [Issuing a Query and Processing the Result](https://jdbc.postgresql.org/documentation/query/): 19장
> - [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html): 19장
> - [Java 21 jdk.httpserver](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.httpserver/module-summary.html): 19장
> - [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html): 19장
> - [pgJDBC README](https://github.com/pgjdbc/pgjdbc/blob/master/README.md): 19장
> - [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html): 20장
> - [A Critique of ANSI SQL Isolation Levels](https://arxiv.org/abs/cs/0701157): 21장
> - [Idempotent requests](https://docs.stripe.com/api/idempotent_requests): 23장
> - [Connector/J의 allowMultiQueries](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-security.html): 27장
> - [MyBatis의 문자열 치환](https://mybatis.org/mybatis-3/sqlmap-xml.html): 27장
> - [SQL Injection Prevention](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html): 27장
> - [pgAudit](https://github.com/pgaudit/pgaudit): 27장
> - [Mapping MySQL Error Numbers to JDBC SQLState Codes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-error-sqlstates.html): 30장
> - [Runtime](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Runtime.html): 30장

<!-- /표 -->
