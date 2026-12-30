---
id: "23-10"
title: "DB Proxy와 Read Replica"
part: "23 Redis, Kafka, Database 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, MariaDB 11.8, ProxySQL 3.0, HikariCP 7.1, 스프링 7.1, JDK 25"
tags: [network]
aliases: [DB Proxy, RDS Proxy, ProxySQL, PgBouncer, 연결 다중화, Multiplexing, Pinning, Read Replica, 읽기 복제본, Replication Lag, 복제 지연, LazyConnectionDataSourceProxy, SQLExceptionOverride, Failover]
---

# 23-10. DB Proxy와 Read Replica

**방금 자전거를 빌렸는데, 새로 고침한 화면에는 왜 대여가 없을까요?**

> **한 문장 답**: 쓴 곳과 읽은 곳이 다른 서버이고, 아직 사본이 도착하지 않아서예요.

![[네트워크_23-10_대표.svg]]

**기억할 세 줄**

1. 복제본은 늦어요. 보통 1ms쯤이지만 큰 작업 하나에 **몇 초, 몇 분이** 돼요.
2. 프록시는 앱의 많은 연결을 DB의 적은 연결로 나눠 써요. 거래와 세션 변수가 그것을 막아요.
3. 주 서버가 바뀌면 **옛 연결과 옛 주소가** 남아 있는지 먼저 봐요.

## 0. 학습 정보

- **목표**
  - 복제본에서 읽어도 되는 것과 안 되는 것을 나눠요.
  - 프록시가 연결을 줄이는 원리와 못 줄이는 때를 설명해요.
  - 주 서버가 바뀔 때 앱이 오래 실패하는 까닭 둘을 없애요.
- **선행 지식**: [[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]], [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]
- **난이도**: 어려움
- **관련 장**: [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[22-03_CAP와_PACELC|22-03 CAP와 PACELC]], [[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]], [[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 연결 나눠 쓰기 | 3 | 4 | 5 | 4 | 4 |
| 복제 지연 | 4 | 5 | 4 | 5 | 5 |
| 주 서버가 바뀜 | 3 | 5 | 5 | 4 | 5 |

## 1. 한 문장 정의

- **읽기 복제본(Read Replica)은** 주 서버의 바뀐 내용을 받아 똑같이 따라 하는, 읽기만 하는 DB예요.
- **복제 지연(Replication Lag)은** 주 서버에 쓴 것이 복제본에 보이기까지의 시간이에요.
- **DB 프록시는** 앱과 DB 사이에서 SQL을 알아듣고 연결을 나눠 쓰게 하는 서버예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 본점 장부와 지점의 사본
> 본점이 장부에 적으면, 지점들은 적힌 순서대로 자기 사본에 옮겨 적어요. 손님이 본점에서 돈을 넣고 바로 지점에 가면 "아직 안 들어왔어요"를 들을 수 있어요. 본점이 긴 정리를 한 번에 넘기면, 지점은 그것을 다 옮길 때까지 뒤의 것을 못 적어요.
>
> 프록시는 창구 앞의 번호표예요. 손님 200명이 와도 창구는 20개면 돼요. 단 창구에서 서류를 펼쳐 둔 손님은 자리를 못 비켜요.

**비유와 다른 점**: 지점 직원은 "본점에 물어볼게요"라고 할 수 있어요. 복제본은 자기가 늦은 줄 **알아도 말하지 않고** 옛 답을 줘요.

## 3. 등장 배경

웹 서비스는 읽기가 쓰기보다 훨씬 많아요. 주 서버 하나의 CPU가 모자라면 읽기를 나누는 것이 가장 쉬워요.

연결도 문제예요. 앱이 100대이고 저마다 20개씩 쥐면 2,000개예요. 대부분은 쉬는데 DB는 연결마다 메모리를 써요. 순간만 켜지는 함수(Lambda)는 켜질 때마다 새 연결을 열어요. 그래서 가운데에 연결을 모으는 서버를 둬요.

## 4. 핵심 개념

### 4.1 복제본은 큰 작업 하나에 뒤처져요

주 서버에서 200만 줄을 한 번에 고쳤어요. 3.3초가 걸렸어요. 이것이 끝난 **바로 뒤에** 대여 하나를 썼어요.

![[네트워크_23-10_뒤처짐.svg]]

주 서버는 여러 일을 함께 하지만, 복제본은 **끝난 순서대로** 따라 해요. 앞의 일이 안 끝나면 뒤의 대여도 못 적어요.

| 0.2초마다 쓰고 바로 읽기 | 못 본 횟수 | 가장 늦게 보인 것 |
|---|--:|--:|
| 평소 | 0번 | 이미 와 있음 |
| 큰 작업 뒤 | 1번 | 3.2초 |

**평소에는 늘 보여요.** 그래서 시험할 때는 모르다가, 새벽 정리 작업이 도는 날에만 "방금 쓴 글이 없어요"가 나와요.

### 4.2 내가 쓴 것은 내가 봐야 해요

모든 읽기가 최신일 필요는 없어요. 남의 글이 3초 늦는 것은 몰라요. **내가 방금 쓴 것이** 안 보이면 고장으로 느껴요([[22-03_CAP와_PACELC|22-03 CAP와 PACELC]]).

| 방법 | 하는 일 | 값 |
|---|---|---|
| 주 서버에서 읽기 | 돈, 재고, 방금 쓴 사람 | 주 서버의 일이 늘어요 |
| 쓴 뒤 몇 초는 주 서버 | 사용자마다 "방금 썼음"을 쿠키나 Redis에 | 지연이 그보다 길면 새요 |
| 그 글까지 기다렸다 읽기 | 쓴 번호(GTID)를 들고 가서 기다려요 | 늦은 만큼 **기다려요** |

기다리는 방법으로 바꾸니 못 본 횟수가 0이 됐어요. 대신 큰 작업 뒤의 읽기 하나가 3.1초 걸렸어요. **틀린 답을 느린 답으로 바꾼 것이에요.** 기다림에 끝을 두고, 넘으면 주 서버로 가요.

### 4.3 스프링에서는 거래의 표시로 나눠요

읽기 전용 거래만 복제본으로 보내는 부품이 스프링에 있어요. 연결을 **첫 조회 때까지 미뤘다가,** 거래의 표시를 보고 풀을 골라요.

| | 답한 서버 | 걸린 시간 |
|---|---|--:|
| 보통 거래 | 주 서버 | 27.0ms |
| 읽기 전용 거래 | 복제본 | 26.5ms |
| 거래 없이 | **주 서버** | |

[[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]]에서 본 읽기 전용의 왕복 두 번도 여기서는 안 늘었어요. 복제본의 풀을 따로 쓰니 켜고 끌 필요가 없어서예요.

### 4.4 프록시는 한가한 연결을 남에게 빌려줘요

앱의 연결 200개가 0.1초마다 조회 하나씩을 해요. 조회는 1ms도 안 걸리니 연결은 대부분 쉬어요.

![[네트워크_23-10_나눠_씀.svg]]

프록시는 **조회 하나, 또는 거래 하나가 끝날 때마다** DB의 연결을 다음 손님에게 줘요. 이것을 연결 다중화(Multiplexing)라고 해요. 조회만 할 때의 수는 돌릴 때마다 10~32개였어요.

**계산(거래가 쥐는 연결)**: 거래 하나가 연결을 27ms(일 20ms와 왕복 한 번) 쥐고, 초마다 1,500번쯤이에요.

```text
1,500 × 0.027초 = 평균 40개        잰 값은 몰릴 때 66개
```

거래 안에서 바깥 API를 0.5초 부르면 1,500 × 0.5 = 750개예요. **프록시도 긴 거래는 못 줄여요.**

프록시를 거치면 조회 하나가 6.4ms에서 6.6ms로 늘었어요. 같은 컴퓨터라서 이만큼이고, 실제로는 프록시까지의 왕복이 더해져요.

### 4.5 세션에 흔적을 남기면 묶여요

`SELECT @me := 7`처럼 세션 변수를 쓰면 그 값은 **그 DB 연결에만** 있어요. 프록시는 이 연결을 남에게 못 줘요. 200개가 모두 묶여 201개가 됐어요. AWS는 이것을 고정(Pinning)이라고 불러요.

| 묶이는 일 | ProxySQL | RDS Proxy(MySQL, MariaDB) |
|---|:-:|:-:|
| 세션 변수, 일부 `SET` | 네 | 네 |
| 임시 표, `GET_LOCK`, `LOCK TABLES` | 네 | 네 |
| 서버 쪽 PreparedStatement | 글자로 쓴 `PREPARE`만 | **네** |

PostgreSQL의 PgBouncer는 거래마다 나눠 쓸 때 **묶어 주지 않아요.** `SET`이나 임시 표를 쓰면 다음 손님에게 섞이거나 사라져요. 그래서 앱이 안 써야 해요.

**드라이버가 몰래 묶기도 해요.** MariaDB 드라이버 3.5는 연결마다 준비 명령을 보내요([[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]]). ProxySQL 3.0이 이 명령을 못 알아듣고 연결을 묶었어요. 첫 조회부터 실패했어요.

```text
ProxySQL Error: connection is locked to hostgroup 1
  but trying to reach hostgroup 2
```

프록시가 이 명령에 대신 "됐어요"라고 답하게 규칙을 하나 넣어 풀었어요. 프록시를 넣으면 **우리 앱의 드라이버로** 꼭 시험해요.

### 4.6 SELECT를 모두 복제본으로 보내면 위험해요

프록시에 "SELECT는 복제본으로"라는 규칙을 두면 앱을 안 고쳐도 돼요. 그런데 거래 안의 첫 조회에 **복제본이** 답했어요.

JDBC는 `BEGIN`을 보내지 않고 자동 확정을 꺼서 거래를 시작해요. 첫 조회가 올 때 프록시는 아직 거래로 안 봐요. "잔액을 읽고, 빼고, 쓴다"에서 **옛 잔액을 읽을 수 있어요.**

그래서 나누는 일은 앱이 읽기 전용이라고 적은 거래로 해요. 프록시에서 나누려면 주소나 사용자를 둘로 나눠 앱이 고르게 해요.

### 4.7 주 서버가 바뀌면 두 가지가 남아요

쓰는 도중에 옛 주 서버를 읽기 전용으로 바꾸고, 복제본을 새 주 서버로 올리고, 이름 `db`의 주소를 바꿨어요.

![[네트워크_23-10_바뀜.svg]]

- **옛 연결**: 옛 서버가 살아 있으니 연결은 멀쩡해요. 풀은 "읽기 전용이라 못 써요"라는 오류를 연결의 고장으로 안 봐서, 그 연결을 **다시 빌려줘요.** 실험이 끝날 때까지 한 번도 못 썼어요.
- **옛 주소**: 연결을 버려도 자바가 이름의 주소를 30초 동안 기억해서([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]) 옛 서버로 다시 가요.

둘 다 고치니 3초였어요. 서버가 실제로 바뀌는 데 걸린 1초가 들어 있어요. 프록시를 두면 앱의 연결과 주소가 그대로라 **프록시만** 새 서버로 옮기면 돼요.

## 5. 내부 구조

복제는 세 자리를 거쳐요.

| 자리 | 하는 일 | 늦어지는 까닭 |
|---|---|---|
| 주 서버의 기록(binlog) | 확정한 것을 순서대로 적어요 | 거래가 끝나야 적혀요 |
| 네트워크 | 복제본이 연결해서 받아 가요 | 먼 지역, 좁은 회선 |
| 복제본의 실행 | 받은 것을 순서대로 해요 | **큰 거래, 약한 서버, 잠금** |

기본은 주 서버가 복제본을 **안 기다려요**(비동기). 주 서버가 갑자기 죽으면 못 보낸 마지막 몇 개가 사라져요. 하나라도 받았다고 할 때까지 기다리게도 할 수 있어요(반동기). 왕복 한 번만큼 쓰기가 늦어지고, 10초 안에 답이 없으면 비동기로 돌아가요.

반동기의 "받았다"는 **적어 두었다는 뜻이고 실행했다는 뜻이 아니에요.** 그래서 반동기여도 방금 쓴 것이 안 보일 수 있어요.

## 6. 내부 동작 원리

프록시를 거쳐 거래 하나가 가는 길이에요.

1. 앱의 풀이 프록시에 연결해 둬요. 이때 DB 연결은 안 써요.
2. 앱이 자동 확정을 꺼요. 프록시는 기억만 하고 답해요.
3. 첫 SQL이 오면 프록시가 모아 둔 DB 연결 하나를 꺼내요. 자동 확정, 글자 종류 같은 설정을 앱의 것과 맞춰요.
4. DB가 답에 "거래 중"이라고 표시해요. 프록시는 이 연결을 이 앱에 묶어요.
5. COMMIT의 답에 "거래 끝"이 오면 연결을 모음에 돌려놔요.

DB 연결이 모두 쓰이면 다음 손님은 프록시에서 기다려요. ProxySQL은 10초, RDS Proxy는 2분이 기본이에요. **기다리는 곳이 하나 더 생긴 것이라** 앱의 풀만 보면 까닭을 못 찾아요.

## 7. 시각화

```mermaid
flowchart TB
    A["앱<br>연결 200개"] -->|"쓰기, 보통 거래"| P["프록시"]
    A -->|"읽기 전용 거래"| P
    P -->|"DB 연결 수십 개"| M["주 서버"]
    P --> R["복제본"]
    M -->|"바뀐 것을 순서대로<br>보통 1ms, 큰 작업 뒤 몇 초"| R
```

## 8. 실제 데이터 예시

주 서버가 바뀌는 동안의 기록이에요. 기본 설정이에요.

```text
  0.0초  됨: 처음의 주 서버
  5.5초  안 됨: The MariaDB server is running with the --read-only
         option so it cannot execute this statement
실패 215번, 44.4초 동안
```

오류 난 연결을 버리고 이름 캐시를 1초로 줄인 기록이에요.

```text
  5.9초  안 됨: The MariaDB server is running with the --read-only …
  8.7초  됨: 새 주 서버
실패 13번, 2.6초 동안
```

## 9. 실제 코드 및 설정 예시

**코드: 읽기 전용 거래를 복제본으로.** 스프링 6.1.2부터예요. `main`과 `copy`는 저마다의 HikariCP 풀이에요.

```java
@Bean
DataSource dataSource(HikariDataSource main, HikariDataSource copy) {
    var lazy = new LazyConnectionDataSourceProxy(main);
    lazy.setReadOnlyDataSource(copy);
    return lazy;
}
```

**코드: 읽기 전용 오류가 난 연결은 버려요.** 1290이 그 오류의 번호예요.

```java
public class Evict implements SQLExceptionOverride {
    public Override adjudicate(SQLException e) {
        return e.getErrorCode() == 1290
            ? Override.MUST_EVICT : Override.CONTINUE_EVICT;
    }
}
```

**설정: 그 클래스를 풀에 알려요.** 이 모양의 YAML은 돌려 보지 않았고, 같은 설정을 코드로 확인했어요.

```yaml
spring.datasource.hikari:
  exception-override-class-name: lab.Evict
  max-lifetime: 600000      # 바꿀 값: 옛 연결이 남는 가장 긴 시간
```

**명령: 이름 캐시를 줄여요.** 자바를 켤 때 줘요. 보안 설정 파일의 `networkaddress.cache.ttl`로도 돼요.

```bash
java -Dsun.net.inetaddr.ttl=5 -jar app.jar
```

**명령: 복제본에서 지금 얼마나 늦었는지 봐요.** `Seconds_Behind_Master`예요.

```sql
SHOW REPLICA STATUS\G
```

이 값은 **지금 하고 있는 일이 주 서버에서 언제 적혔나로** 셈해요. 네트워크가 끊겨 받은 것이 없으면 0으로 보일 수 있어요. 주 서버에 1초마다 시각을 적고 복제본에서 읽어 견주면 더 믿을 만해요.

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| 읽기 복제본 | 읽기를 나누고, 주 서버가 죽으면 대신해요 | 늦어요. 쓰기는 못 나눠요 |
| DB 프록시 | DB 연결이 줄고 주 서버가 바뀌어도 앱이 덜 느껴요 | 거치는 곳이 늘고, 프록시도 여러 대여야 해요 |

## 11. 관련 기술과 비교

| | ProxySQL | RDS Proxy | PgBouncer |
|---|---|---|---|
| 말하는 DB | MySQL, MariaDB, PostgreSQL | MySQL, MariaDB, PostgreSQL, SQL Server | PostgreSQL |
| 나눠 쓰는 단위 | 조회나 거래 | 거래 | 세션, 거래, 조회 가운데 골라요 |
| SELECT를 복제본으로 | 규칙으로 | 안 해요. Multi-AZ 클러스터만 읽기용 주소가 따로 있어요 | 안 해요 |
| 복제본 앞에 두기 | 돼요 | 읽기 복제본에는 못 붙여요 | 돼요 |
| 돌보는 사람 | 우리 | AWS | 우리 |

앱 안의 풀(HikariCP)은 **한 앱 안에서만** 나눠요. 프록시는 앱 100대 사이에서 나눠요. 둘은 함께 써요.

## 12. 실제 서비스 적용 사례

- **Lambda**: 켜질 때마다 연결을 여니 프록시가 거의 꼭 필요해요.
- **통계와 관리 화면**: 몇 초 늦어도 되니 복제본으로 보내요. 무거운 조회가 주 서버를 안 괴롭혀요.
- **대여와 결제**: 읽고 바로 쓰는 거래라 모두 주 서버예요.
- **앱이 몇 대뿐인 서비스**: 프록시가 얻는 것이 적어요. 풀 크기를 맞추는 것이 먼저예요([[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]]).

## 13. 장애 상황과 해결 방법

### 13.1 "저장했는데 없어졌어요"가 새벽에만 들어와요

**상황**: 다시 열면 있어요. 재현이 안 돼요.

**원인**: 새벽 정리 작업이 수백만 줄을 한 거래로 지워요. 복제본이 그동안 뒤처져요.

**확인**: 신고 시각과 `Seconds_Behind_Master`(RDS는 `ReplicaLag`)를 겹쳐 봐요.

**임시 해결**: 그 화면의 읽기를 주 서버로 돌려요. **근본 해결**: 정리 작업을 1,000줄씩 나눠 확정하고, 쓴 사람의 읽기는 주 서버로 보내요. **재발 방지**: 지연이 5초를 넘으면 알리고, 복제본을 읽기에서 자동으로 빼요.

### 13.2 프록시를 넣었는데 DB 연결이 안 줄어요

**상황**: 앱 연결 1,000개, DB 연결도 1,000개예요.

**원인**: 앱이나 드라이버가 세션을 묶어요. 아니면 거래가 길어요.

**확인**: RDS는 `DatabaseConnectionsCurrentlySessionPinned`를, ProxySQL은 `stats_mysql_connection_pool`의 `ConnUsed`를 봐요.

**임시 해결**: 드라이버의 준비 명령을 줄이거나 규칙으로 넘겨요. **근본 해결**: 세션 변수와 임시 표를 없애고, 바깥 호출을 거래 밖으로 빼요. **재발 방지**: 묶인 연결의 비율을 지표로 봐요.

### 13.3 주 서버가 바뀐 뒤 앱을 다시 켜야만 나아요

**상황**: DB는 1분 만에 돌아왔는데 앱은 30분 동안 쓰기가 실패해요.

**원인**: 풀이 옛 서버의 연결을 `maxLifetime`(기본 30분)까지 계속 써요.

**확인**: 오류가 `--read-only option`이에요. 앱에서 `ss -tn dst :3306`으로 본 주소가 옛 서버예요.

**임시 해결**: 앱을 차례로 다시 켜요. **근본 해결**: 그 오류에 연결을 버리게 하고 이름 캐시를 줄여요. 프록시도 방법이에요. **재발 방지**: 한 달에 한 번 일부러 주 서버를 바꿔 보고 쓰기가 실패한 시간을 재요.

## 14. 자주 하는 오해

- **"복제본을 늘리면 쓰기도 빨라져요."** 모든 쓰기를 모든 복제본이 다시 해요. 쓰기는 그대로예요.
- **"반동기 복제면 바로 읽혀요."** 받았다는 답이지 실행했다는 답이 아니에요.
- **"프록시가 있으니 풀은 필요 없어요."** 앱과 프록시 사이에도 악수와 TLS가 있어요.
- **"연결이 살아 있으니 괜찮아요."** 살아 있는 연결이 **옛 서버의 것일** 수 있어요.
- **"`Seconds_Behind_Master`가 0이면 안 늦어요."** 받지 못하고 있을 때도 0일 수 있어요.

## 15. 실습

**환경**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]의 실습망에 주 서버 `db`, 복제본 `replica`, 프록시 `proxy`를 켜요. 셋은 한 컴퓨터에 있고 앱까지 왕복이 6~7ms예요. 암호는 실습용이에요.

**준비: 프로그램을 만들고 셋을 켜요.** 표 `t`는 조회 연습용이에요.

```bash
cd _examples/23-09/jd
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../23-01 && . ./lib.sh && . ../23-09/more.sh && . ../23-10/more.sh
up 5; pair_on
sql -e "CREATE TABLE t(id INT PRIMARY KEY); INSERT INTO t VALUES (1)"
```

**나눠 쓰기: 200개가 수십 개로 줄고, 세션 변수를 쓰면 그대로예요.**

```bash
jd Two share db plain
for how in plain tx var; do proxy_on; jd Two share proxy $how; done
```

**거치는 값과 거래의 첫 조회: 0.2ms쯤 늘고, 첫 조회는 복제본이 답해요.**

```bash
proxy_on; jd Two hop; jd Two inside
```

**드라이버가 묶는 것: 규칙을 끄면 첫 조회부터 실패해요.**

```bash
admin "UPDATE mysql_query_rules SET active=0 WHERE rule_id=0;
  LOAD MYSQL QUERY RULES TO RUNTIME"
jd Two hop 2>&1 | grep -m1 Exception
```

**스프링으로 나누기: 읽기 전용 거래만 복제본으로 가요.**

```bash
jd Two route
```

**뒤처짐: 200만 줄을 고친 뒤에 쓴 글이 몇 초 늦게 보여요.** 준비에 10초쯤 걸려요.

```bash
sql -e "CREATE OR REPLACE TABLE old(id INT PRIMARY KEY, x INT);
  INSERT INTO old SELECT seq, 0 FROM seq_1_to_2000000"
until [ "$(sql2 -Ne 'SELECT count(*) FROM old')" = 2000000 ]; do
  sleep 1; done
(sleep 4; sql -e "UPDATE old SET x = x + 1") & jd Two lag 15; wait
```

**기다렸다 읽기: 못 본 글은 없고 그만큼 느려요.**

```bash
(sleep 4; sql -e "UPDATE old SET x = x + 1") & jd Two lag 15 wait; wait
```

**주 서버가 바뀜: 기본은 끝까지 실패하고, 둘을 고치면 3초쯤이에요.**

```bash
turnover 6 & jd Two turn 50; wait
point db 10.0.20.40; pair_on; sleep 2
turnover 6 & JO=-Dsun.net.inetaddr.ttl=1 jd Two turn 20 evict; wait
```

**정리**: `down`

## 16. 핵심 요약

- 복제본은 끝난 순서대로 따라 해서, 큰 거래 하나에 뒤가 모두 늦어요.
- 내가 쓴 것은 주 서버에서 읽거나 기다렸다 읽어요.
- 프록시는 거래가 끝날 때마다 DB 연결을 나눠 써요. 긴 거래와 세션 변수는 못 나눠요.
- 주 서버가 바뀌면 옛 연결을 버리고 이름 캐시를 줄여야 빨리 돌아와요.
- 실무에서 특히: 프록시를 넣으면 드라이버가 보내는 준비 명령까지 시험해요.
- 면접에서 특히: 복제 지연을 "늦은 답"과 "틀린 답"의 선택으로 말해요.
- 장애 분석에서 특히: 연결이 살아 있어도 어느 서버의 것인지 봐요.

## 17. 이해도 검증

1. **(객관식)** 프록시가 DB 연결을 다른 손님에게 못 주는 때는?
   ① 조회가 끝난 뒤 ② COMMIT 뒤 ③ 거래 도중 ④ 앱이 쉬는 동안
2. **(단답형)** RDS Proxy에서 연결이 한 손님에게 묶이는 것을 부르는 말은?
3. **(단답형)** 스프링에서 읽기 전용 거래를 다른 풀로 보내는 클래스는?
4. **(계산)** 거래 하나가 DB 연결을 15ms 쥐고 초마다 2,000번이에요. 프록시와 DB 사이에 평균 몇 개가 필요한가요?
5. **(계산)** 주 서버에서 90초 걸린 삭제가 있어요. 복제본의 성능이 같다면, 끝난 직후 쓴 글은 얼마나 늦게 보이나요? 1초짜리 90개로 나누면요?
6. **(서술형)** 복제본을 열 대로 늘려도 쓰기가 안 빨라지는 까닭은요?
7. **(동작 원리)** 주 서버가 바뀐 뒤 풀이 옛 연결을 계속 빌려주는 까닭은요?
8. **(장애 분석)** 쿠폰을 한 번만 쓰게 "썼는지 읽고, 쓴다"를 했는데 두 번 쓴 사람이 있어요. 프록시가 SELECT를 복제본으로 보내요. 왜이고 어떻게 고치나요?
9. **(설계)** 대여 서비스의 화면 넷(대여하기, 내 대여, 정류장 지도, 월간 통계)의 읽기를 어디로 보낼지 정해요.

> [!success]- 정답과 해설
> 1. **못 주는 때**: 거래 도중이에요. 거래와 잠금이 그 연결에 있어요.
> 2. **묶이는 것**: 고정(Pinning)이에요.
> 3. **스프링 클래스**: `LazyConnectionDataSourceProxy`예요. `setReadOnlyDataSource`에 복제본의 풀을 줘요.
> 4. **필요한 연결**: 2,000 × 0.015 = 30개예요. 몰릴 때를 생각해 50개쯤 둬요.
> 5. **늦는 시간**: 90초쯤이에요. 나누면 앞의 1초짜리 하나만 기다리니 1초쯤이에요.
> 6. **안 빨라지는 쓰기**: 쓰기는 모두 주 서버 하나를 거쳐요. 복제본도 같은 쓰기를 모두 다시 해요.
> 7. **옛 연결**: 옛 서버가 살아서 답을 해요. 풀은 통신이 끊긴 오류만 연결의 고장으로 봐요. "읽기 전용"은 SQL의 오류로 여겨요.
> 8. **두 번 쓴 쿠폰**: 거래의 첫 조회가 복제본으로 가서 옛 값을 읽었어요. 이런 거래는 주 서버로만 보내요. 읽고 쓰는 대신 `UPDATE … WHERE used = 0`의 바뀐 줄 수로 판단하면 더 안전해요.
> 9. **네 화면**: 대여하기는 주 서버예요. 내 대여는 방금 쓴 사람만 몇 초 동안 주 서버, 나머지는 복제본이에요. 지도는 복제본이나 캐시, 월간 통계는 복제본이에요. 통계가 무거우면 복제본을 따로 둬서 내 대여가 안 밀리게 해요.

## 18. 예상 기술 면접 질문

**Q1. 읽기 복제본을 도입했을 때 생기는 문제와 해결 방법은요?**

- 답변: 비동기 복제라 replication lag이 있어 read-your-writes가 깨져요. 쓰기 직후의 읽기는 primary로 보내거나, GTID를 들고 replica가 따라올 때까지 기다리게 해요. 큰 트랜잭션은 replica에서 직렬로 재생돼 지연을 키우니 배치를 잘게 나눠요. lag을 모니터링해 임계값을 넘으면 라우팅에서 빼요.
- 꼬리 질문: 라우팅은 어디서 하나요? (`readOnly` 트랜잭션을 기준으로 애플리케이션에서 해요. 프록시가 SELECT만 보고 나누면 트랜잭션 안의 읽기가 replica로 갈 수 있어요.)

**Q2. DB 프록시의 커넥션 멀티플렉싱은 어떻게 동작하고 언제 무력화되나요?**

- 답변: 트랜잭션이 끝날 때마다 백엔드 커넥션을 풀로 돌려 다른 클라이언트가 써요. 세션 변수, 임시 테이블, 이름 있는 잠금처럼 세션 상태가 생기면 커넥션이 고정돼요. 긴 트랜잭션도 효과를 없애요.
- 꼬리 질문: 앱의 커넥션 풀과 무엇이 다른가요? (앱 풀은 인스턴스 안에서만 공유하고, 프록시는 모든 인스턴스 사이에서 공유해요.)

**Q3. DB failover 뒤에 애플리케이션이 계속 실패하는 이유는요?**

- 답변: 풀에 옛 primary의 커넥션이 남아 있거나, JVM의 DNS 캐시가 옛 주소를 기억해서예요. read-only 오류에서 커넥션을 버리게 하고 DNS TTL을 짧게 해요. 드라이버의 failover 기능이나 프록시로도 풀 수 있어요.
- 꼬리 질문: `isValid()` 검사로는 못 잡나요? (옛 서버가 ping에 정상으로 답하니 못 잡아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 연결의 수, 늦게 보인 시간, 바뀐 뒤의 실패는 직접 봤어요. RDS Proxy와 PgBouncer는 문서로만 봤고, 반동기 복제는 돌려 보지 않았어요.

- [ProxySQL: Multiplexing](https://www.proxysql.com/documentation/multiplexing): 연결이 묶이는 조건
- [ProxySQL: MySQL Variables](https://proxysql.com/documentation/global-variables/mysql-variables): 10초의 기다림, 거래를 알아보는 설정
- [AWS: Avoiding pinning an RDS Proxy](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy-pinning.html): 고정의 뜻과 조건
- [AWS: Amazon RDS Proxy](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy.html): 읽기 복제본에는 못 붙인다는 제한
- [AWS: Working with RDS Proxy endpoints](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy-endpoints.html): 읽기용 주소의 조건
- [AWS: RDS Proxy connection considerations](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy-connections.html): 2분의 기다림
- [PgBouncer: Features](https://www.pgbouncer.org/features.html): 나눠 쓰는 세 단위, 거래 단위에서 못 쓰는 것
- [AWS: RDS Proxy concepts and terminology](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy.howitworks.html): 거래 단위의 나눠 쓰기, 주 서버가 바뀔 때
- [AWS: Monitoring read replication](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_ReadRepl.Monitoring.html): `ReplicaLag`의 뜻
- [MariaDB: Semisynchronous Replication](https://mariadb.com/docs/server/ha-and-performance/standard-replication/semisynchronous-replication): 비동기와 반동기, 10초의 기본값
- [MariaDB: MASTER_GTID_WAIT](https://mariadb.com/docs/server/reference/sql-functions/secondary-functions/miscellaneous-functions/master_gtid_wait): 쓴 것까지 기다렸다 읽기
- [Spring: LazyConnectionDataSourceProxy](https://docs.spring.io/spring/docs/current/javadoc-api/org/springframework/jdbc/datasource/LazyConnectionDataSourceProxy.html): 읽기 전용 거래의 풀을 따로 두기
