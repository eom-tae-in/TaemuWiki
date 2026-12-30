---
id: "23-09"
title: "JDBC와 DB 연결"
part: "23 Redis, Kafka, Database 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, MariaDB 11.8, MySQL 8.4, HikariCP 7.1, 스프링 7.1, JDK 25"
tags: [network]
aliases: [JDBC, DB 연결 비용, isValid, connectionTestQuery, rewriteBatchedStatements, addBatch, setFetchSize, N+1과 왕복, auto-commit, 읽기 전용 거래, aliveBypassWindowMs]
---

# 23-09. JDBC와 DB 연결

**DB는 1ms 안에 답하는데, 왜 화면 하나에 0.7초가 걸릴까요?**

> **한 문장 답**: 한 번에 물을 것을 101번 오가며 물어서예요. DB가 아니라 길에서 시간을 썼어요.

![[네트워크_23-09_대표.svg]]

**기억할 세 줄**

1. DB와의 시간은 거의 **오간 수 × 왕복 시간이에요.**
2. 연결 하나를 여는 데 네 번, 스프링 거래로 조회 하나를 하는 데도 네 번 오가요.
3. 한꺼번에 넣기는 드라이버마다 기본이 달라요. **정말 묶여서 가는지** 확인해요.

## 0. 학습 정보

- **목표**
  - 연결을 열고 조회하는 동안 오가는 것을 순서대로 말해요.
  - 느린 화면에서 왕복의 수를 세어 까닭을 찾아요.
  - 많이 넣고 많이 읽을 때 드라이버의 설정을 골라요.
- **선행 지식**: [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]], [[09-03_3-Way_Handshake|09-03 3-Way Handshake]]
- **난이도**: 보통
- **관련 장**: [[23-02_Redis_파이프라이닝과_메시징|23-02 Redis 파이프라이닝과 메시징]], [[23-10_DB_Proxy와_Read_Replica|23-10 DB Proxy와 Read Replica]], [[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]], [[29-02_Little의_법칙|29-02 Little의 법칙]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 연결을 여는 값 | 4 | 5 | 4 | 5 | 4 |
| 왕복의 수 | 3 | 5 | 2 | 5 | 5 |
| 살아 있는지 묻기 | 2 | 5 | 4 | 4 | 5 |

## 1. 한 문장 정의

- **JDBC는** 자바 앱이 여러 DB와 같은 방법으로 말하게 하는 약속이에요.
- **드라이버는** 그 약속을 실제 DB의 말로 바꿔 TCP로 보내는 부품이에요. DB마다 달라요.

## 2. 쉽게 이해하기

> [!tip] 비유: 길 건너 창고에 전화하기
> 창고 직원은 물건을 바로 찾아요. 그런데 전화를 걸고 이름과 암호를 대는 데 시간이 들어요. 그래서 한번 건 전화는 끊지 않고 계속 써요.
>
> 물건 100개의 자리를 물을 때 하나씩 100번 물으면 말이 오가는 시간이 100번 들어요. 목록을 한 번에 불러 주면 한 번이에요.

**비유와 다른 점**: 전화는 상대가 끊으면 바로 뚜 소리가 나요. TCP 연결은 끊겨도 **말을 걸어 보기 전에는** 모를 때가 있어요.

## 3. 등장 배경

DB마다 통신 방법이 달라요. MySQL과 MariaDB는 3306번 포트의 자기 규칙을, PostgreSQL은 5432번의 다른 규칙을 써요. 앱이 이것을 모두 알 수는 없어요.

JDBC 덕분에 앱은 `Connection`과 `PreparedStatement`만 알면 돼요. 대신 **무엇이 몇 번 오가는지가 안 보여요.** 메서드 하나가 왕복 0번일 수도, 1,000번일 수도 있어요.

## 4. 핵심 개념

### 4.1 연결 하나를 여는 데 왕복이 네 번이에요

![[네트워크_23-09_열기.svg]]

앱과 DB의 왕복은 6.6ms였어요. HTTP와 달리 **DB가 먼저 말해요.** TCP 연결이 되면 DB가 판 이름과 암호를 섞을 임의의 값을 보내요.

TLS를 켜면 47ms로 늘어요. DB 쪽에서도 연결마다 스레드와 메모리를 준비해요. 그래서 열어 둔 연결을 풀에 모아 돌려 써요([[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]).

### 4.2 조회 한 번은 왕복 한 번이에요

**계산(목록 화면)**: 자전거 100대를 읽고, 저마다의 정류장을 하나씩 물어요.

```text
1번(목록) + 100번(정류장) = 101번
101 × 6.6ms = 667ms        실제로 잰 값 673ms
```

한 문장으로 이어 물으면(JOIN) 한 번이고 7ms예요. 이것이 JPA에서 말하는 **N+1 문제예요.** 왕복이 0.2ms인 노트북에서는 20ms라 안 보이다가, DB가 멀어지면 드러나요.

### 4.3 거래로 감싸면 왕복이 늘어요

스프링의 `@Transactional`과 같은 부품으로 조회 하나를 감쌌어요.

![[네트워크_23-09_거래.svg]]

**읽기 전용을 붙이면 더 많이 오가요.** 조회 하나에 여섯 번이에요. MariaDB와 MySQL 드라이버가 똑같았어요.

읽기 전용은 여전히 쓸모가 있어요. 실수로 쓰는 것을 막고, JPA는 바뀐 것을 견주는 일을 줄이고, 읽기용 DB로 보내는 표시가 돼요([[23-10_DB_Proxy와_Read_Replica|23-10 DB Proxy와 Read Replica]]). 다만 **네트워크는 빨라지지 않아요.**

풀에서 자동 확정을 꺼 두면(`auto-commit: false`) 끄고 켜는 두 번이 사라져요.

> [!note]- 더 깊이: 자동 확정이 뭔가요
> SQL 하나가 끝날 때마다 DB가 바로 확정(COMMIT)하는 방식이에요. 새 연결은 이것이 켜져 있어요. 여러 SQL을 한 거래로 묶으려면 먼저 꺼야 해요.
>
> 풀에서 꺼 두면 **거래 없이 쓴 것이 확정되지 않아요.** HikariCP는 돌려받을 때 확정 안 된 것을 되돌려요(ROLLBACK). `@Transactional` 없이 저장하던 코드가 있으면 조용히 사라지니, 먼저 그런 코드를 찾아요.

### 4.4 묶어 넣기는 드라이버마다 달라요

`addBatch()`로 1,000줄을 모아 `executeBatch()`를 불렀어요. 코드는 똑같아요.

![[네트워크_23-09_넣기.svg]]

MySQL 드라이버의 기본은 **이름만 묶음이에요.** DB가 받은 명령이 1,004개였어요. 한 줄씩 보내고 답을 기다렸어요. `rewriteBatchedStatements=true`를 켜니 5개로 줄었어요. 한 문장에 여러 줄을 적어 보내요.

MariaDB 드라이버 3.5는 아무 설정 없이도 4개였어요. 드라이버를 바꾸면 같은 코드가 200배 느려질 수 있어요.

**JPA라면 하나 더**: 번호를 DB가 붙이는 방식(`GenerationType.IDENTITY`)이면 Hibernate가 묶어 넣기를 **말없이 꺼요.** 넣을 때마다 번호를 받아 와야 해서예요.

### 4.5 큰 결과는 기본이 "모두 받아 놓기"예요

30만 줄을 읽었어요. 한 줄은 200바이트쯤이에요.

| | 첫 줄까지 | 다 읽기까지 | 첫 줄에서 쥔 메모리 |
|---|--:|--:|--:|
| 기본 | 806ms | 861ms | 66MB |
| `setFetchSize(1000)` | **9ms** | 743ms | 1MB 미만 |

기본은 결과를 **모두 받은 뒤에야** 첫 줄을 줘요. 큰 표를 읽는 배치가 `OutOfMemoryError`로 죽는 까닭이에요.

나눠 읽는 방법은 드라이버마다 달라요. MariaDB는 `setFetchSize(1000)`이면 돼요. MySQL은 `useCursorFetch=true`를 함께 켜거나 `Integer.MIN_VALUE`를 넣어요.

**언제 깨지나**: 나눠 읽는 동안 그 연결로 다른 조회를 못 해요. 한 줄마다 오래 일하면 연결과 거래를 그만큼 오래 쥐어요.

### 4.6 빌려주기 전에 "살아 있니?"를 물어요

풀은 0.5초 넘게 쉰 연결만 확인해요. `isValid()`가 DB에 짧은 신호(ping)를 보내고 답을 기다려요. **왕복 한 번이에요.**

| | 왕복 | 걸린 시간 |
|---|--:|--:|
| 방금 쓴 연결로 조회 | 1번 | 6.7ms |
| 쉬던 연결로 조회 | 2번 | 13.5ms |

그래서 **한가한 서비스의 조회가 바쁜 서비스보다 느려 보일 수 있어요.** 고장이 아니에요.

이 확인으로 다 막지는 못해요. 0.1초마다 조회하는 동안 DB를 껐다 켜니, 일하던 조회 **하나는 실패했어요.** 나머지 연결 넷은 빌려주기 전에 걸러졌고, 새 연결을 맺은 뒤 이어졌어요.

## 5. 내부 구조

| 층 | 하는 일 | 네트워크로 가는 때 |
|---|---|---|
| 스프링 거래 | 연결을 스레드에 묶고 시작과 끝을 정해요 | 자동 확정 끔, COMMIT |
| JPA(Hibernate) | 객체를 SQL로 바꾸고 모아요 | 거래가 끝날 때나 조회 직전 |
| 풀(HikariCP) | 연결을 빌려주고 확인해요 | 쉬던 연결의 ping |
| 드라이버 | SQL을 DB의 말로 바꿔요 | SQL마다 한 번, 묶으면 덜 |
| TCP | 나르고 다시 보내요 | |

드라이버의 시간 제한 가운데 **읽기 한 번의 끝(`socketTimeout`)은 기본이 0(끝없음)이에요.** MariaDB와 MySQL이 같아요. 꼭 정해요.

## 6. 내부 동작 원리

연결을 열고 조회 하나를 하는 순서예요.

1. TCP 악수를 해요.
2. DB가 인사말을 보내요. 판, 연결 번호, 할 줄 아는 것, 임의의 값이 들어요.
3. TLS를 쓰면 앱이 "암호화해요"를 보내고 TLS 악수를 해요. **이름과 암호보다 먼저예요.**
4. 앱이 이름과, 임의의 값으로 섞은 암호를 보내요. 암호가 그대로 가지 않아요.
5. DB가 맞는지 보고 "됐어요"나 오류를 보내요.
6. 드라이버가 준비 명령을 한 번 보내요. 글자 종류와 자동 확정을 맞춰요.
7. 이제 SQL을 보내고 결과를 받아요. 연결 하나에서는 **한 번에 하나씩이에요.**

> [!note]- 더 깊이: PreparedStatement는 정말 미리 준비하나요
> 이름과 달리 두 드라이버의 기본은 앱에서 값을 끼워 넣어 글자 그대로 보내요. 왕복은 한 번이에요. 값에 든 따옴표를 드라이버가 바꿔 주니 SQL 주입은 막아요.
>
> `useServerPrepStmts=true`면 DB에 먼저 "이런 모양을 쓸게요"를 보내요. 처음에는 왕복이 늘고, 같은 연결에서 되풀이할 때 이득이 있어요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant A as 앱
    participant P as 풀
    participant D as DB
    A->>P: 연결 주세요
    opt 0.5초 넘게 쉼
        P->>D: 살아 있니
        D-->>P: 네
    end
    P-->>A: 연결
    A->>D: 자동 확정 끔
    D-->>A: 됐어요
    A->>D: SELECT
    D-->>A: 결과
    A->>D: COMMIT
    D-->>A: 됐어요
    A->>D: 자동 확정 켬
    D-->>A: 됐어요
    A->>P: 돌려줄게요
```

## 8. 실제 데이터 예시

연결 하나를 열고 `SELECT 1`을 한 뒤 닫는 동안을 `tcpdump`로 봤어요. 내용이 든 것만 남기고 뜻을 적었어요. 왼쪽은 ms예요.

```text
 12.5  DB → 앱   95바이트   인사말
 31.4  앱 → DB  242바이트   이름과 섞은 암호
 38.0  DB → 앱  234바이트   됐어요
 44.1  앱 → DB  400바이트   준비 명령
 50.6  DB → 앱   11바이트   됐어요
 56.2  앱 → DB   13바이트   SELECT 1
 62.5  DB → 앱   50바이트   결과
```

인사말을 받고 19ms를 쉰 것은 자바가 처음 켜져서예요. 두 번째 연결부터는 거의 없어요.

`SELECT 1`은 8글자인데 13바이트예요. 앞의 5바이트는 길이 셋, 차례 하나, "SQL이에요"라는 표시 하나예요.

## 9. 실제 코드 및 설정 예시

**설정: MySQL.** 셋 다 기본값이 위험하거나 느려요.

```yaml
spring:
  datasource:
    url: "jdbc:mysql://db:3306/shop?rewriteBatchedStatements=true\
      &connectTimeout=2000&socketTimeout=30000"
    hikari:
      auto-commit: false      # 거래 없이 쓰는 코드가 없는지 먼저 확인
  jpa.properties.hibernate:
    jdbc.batch_size: 50       # JPA가 모아서 보낼 수
    order_inserts: true
```

`socketTimeout`은 가장 긴 SQL보다 길게 해요. 이 YAML은 돌려 보지 않았어요. 주소의 세 설정과 `auto-commit`의 효과만 실습에서 봤어요.

**코드: 큰 표를 나눠 읽기.** `rides`를 메모리에 다 올리지 않아요.

```java
jdbc.setFetchSize(1000);                      // MySQL은 useCursorFetch=true도
jdbc.query("SELECT id, fee FROM ride", row -> {
    file.write(row.getLong("id") + "," + row.getInt("fee") + "\n");
});
```

**명령: 앱이 DB에 몇 번 물었는지 세요.** 화면을 한 번 열기 앞뒤로 견줘요.

```sql
SHOW GLOBAL STATUS LIKE 'Questions';
```

## 10. 장점과 단점

| 방법 | 줄어드는 것 | 대신 |
|---|---|---|
| JOIN으로 한 번에 | 왕복 | 같은 값이 줄마다 되풀이돼요 |
| `IN (...)`으로 두 번에 | 왕복 | 목록이 길면 나눠야 해요 |
| 묶어 넣기 | 왕복 | 하나가 틀리면 어느 줄인지 찾기 어려워요 |
| 나눠 읽기 | 메모리 | 연결을 오래 쥐어요 |

## 11. 관련 기술과 비교

| | JDBC | Redis(Lettuce) | HTTP/2 |
|---|---|---|---|
| 연결 하나에서 동시에 | 하나 | 여럿을 이어서 | 여럿을 섞어서 |
| 필요한 연결 | 동시에 도는 거래 수만큼 | 앱에 하나 | 상대마다 하나쯤 |
| 먼저 말하는 쪽 | DB | 앱 | 앱 |
| 연결에 남는 상태 | 거래, 잠금, 설정 | 거의 없음 | 거의 없음 |

DB 연결에 **거래라는 상태가** 붙어 있어서 여러 요청이 나눠 쓸 수 없어요. 풀이 필요한 진짜 까닭이에요.

## 12. 실제 서비스 적용 사례

- **앱과 DB의 거리**: 같은 가용 영역이면 1ms 안쪽, 다른 대륙이면 100ms가 넘어요. DB만 먼 곳에 두면 조회 10번에 1초예요.
- **관리 화면의 목록**: 조회를 세어 화면마다 10번 아래로 지켜요.
- **밤에 도는 정산**: 읽기는 나눠서, 쓰기는 500~1,000줄씩 묶어요.

## 13. 장애 상황과 해결 방법

### 13.1 개발 때는 빨랐는데 운영에서 목록이 1초예요

**상황**: DB의 느린 쿼리 기록에는 아무것도 없어요.

**원인**: 1ms짜리 조회가 수백 번이에요. DB는 하나하나를 느리다고 안 봐요.

**확인**: 요청 하나의 추적에서 DB 구간의 수를 세요. SQL 로그에서 같은 모양이 되풀이돼요.

**임시 해결**: 한 화면의 줄 수를 줄여요. **근본 해결**: JOIN이나 `IN`으로 묶어요. **재발 방지**: 통합 시험에서 화면마다 조회 수의 상한을 검사해요.

### 13.2 드라이버를 바꿨더니 밤 작업이 5분에서 몇 시간이 됐어요

**상황**: 코드는 그대로이고 DB의 CPU는 놀아요.

**원인**: 새 드라이버는 `addBatch()`를 한 줄씩 보내요.

**확인**: 작업 앞뒤로 `Questions`를 견줘요. 줄 수만큼 늘었으면 안 묶인 것이에요.

**임시 해결**: `rewriteBatchedStatements=true`를 켜요. **근본 해결**: 묶는 설정을 앱의 기본 설정에 적어 둬요. **재발 방지**: 1만 줄을 넣는 시간을 배포 전에 재요.

### 13.3 앱이 `OutOfMemoryError`로 죽어요

**상황**: 표가 커진 뒤 통계 작업만 죽어요.

**원인**: 드라이버가 결과를 모두 메모리에 올려요.

**확인**: 힙 덤프에서 드라이버의 결과 객체가 대부분이에요.

**임시 해결**: 날짜로 잘라 여러 번 읽어요. **근본 해결**: `setFetchSize`로 나눠 읽어요. **재발 방지**: 표의 줄 수가 아니라 **읽은 줄 수를** 지표로 봐요.

## 14. 자주 하는 오해

- **"느린 쿼리가 없으니 DB는 문제없어요."** 빠른 조회가 많은 것도 문제예요.
- **"읽기 전용 거래는 더 빨라요."** 조회 하나에 왕복이 여섯 번으로 늘었어요. 다른 까닭으로 써요.
- **"`addBatch()`를 쓰면 묶여 가요."** 드라이버의 설정에 달렸어요.
- **"`connectionTestQuery`에 `SELECT 1`을 적어야 해요."** 요즘 드라이버는 `isValid()`가 돼요. HikariCP도 적지 말라고 권해요.
- **"풀이 확인하니 죽은 연결은 안 받아요."** 0.5초 안에 쓴 연결은 확인하지 않아요.

## 15. 실습

**환경**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]의 실습망에 MariaDB 11.8과 MySQL 8.4를 더해요. 앱과 DB의 왕복은 6~7ms예요. 사용자와 암호는 이 실습에서만 써요.

**준비: 프로그램을 만들고 두 DB를 켜요.**

```bash
cd _examples/23-09/jd
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../23-01 && . ./lib.sh && . ../23-09/more.sh && up 5
db_on; mysql_on
```

**열기: 조회보다 네 배, TLS면 일곱 배 걸려요.**

```bash
jd Db open
```

**여는 동안 오간 것: DB의 인사말이 먼저 와요.** 내용이 든 것만 봐요.

```bash
app timeout 6 tcpdump -i any -nn -ttt -q \
  "tcp port 3306 and tcp[tcpflags] & tcp-push != 0" 2> /dev/null &
sleep 2; jd Db hello; wait
```

**거래: 조회 하나에 한 번, 네 번, 여섯 번 오가요.** 두 드라이버를 차례로 봐요.

```bash
jd Db tx; jd Db tx mysql
```

**N+1: 101번 물으면 0.7초, 한 번에 물으면 7ms예요.**

```bash
jd Db rows
```

**넣기: MySQL 드라이버만 기본이 한 줄씩이에요.**

```bash
jd Db batch
```

**큰 결과: 나눠 읽으면 첫 줄이 바로 오고 메모리를 안 써요.**

```bash
jd Db big
```

**DB를 껐다 켜기: 일하던 조회 하나만 실패해요.**

```bash
(sleep 5; docker restart -t 20 net2301-db > /dev/null) &
jd Db restart 20; wait
```

**정리**: `down`

## 16. 핵심 요약

- DB와의 시간은 오간 수 × 왕복 시간이에요.
- 여는 데 네 번, 거래로 감싼 조회 하나에 네 번, 읽기 전용이면 여섯 번이에요.
- 묶어 넣기와 나눠 읽기는 드라이버마다 기본이 달라요.
- 풀은 0.5초 넘게 쉰 연결만 확인하고, 확인도 왕복 한 번이에요.
- 실무에서 특히: 화면 하나의 조회 수를 세요.
- 면접에서 특히: 풀이 필요한 까닭을 "연결에 거래가 붙어 있어서"까지 말해요.
- 장애 분석에서 특히: 느린 쿼리가 없으면 쿼리의 **수를** 봐요.

## 17. 이해도 검증

1. **(객관식)** MySQL과 MariaDB에서 TCP 연결 뒤 먼저 말하는 쪽은?
   ① 앱 ② DB ③ 풀 ④ 동시에
2. **(단답형)** MySQL 드라이버가 `addBatch()`를 한 문장으로 묶게 하는 설정은?
3. **(단답형)** `isValid()`는 왕복이 몇 번인가요?
4. **(계산)** 왕복이 2ms인 DB에서 목록 50줄을 읽고 줄마다 조회 두 번을 더 해요. 네트워크에서만 얼마가 걸리나요?
5. **(계산)** 왕복이 3ms예요. 1만 줄을 한 줄씩 넣을 때와 1,000줄씩 묶을 때 왕복 시간은 얼마인가요?
6. **(서술형)** Redis는 연결 하나를 여러 스레드가 나눠 쓰는데 DB 연결은 왜 안 되나요?
7. **(동작 원리)** 한가한 시간에 조회가 두 배 느려 보이는 까닭은요?
8. **(장애 분석)** `auto-commit: false`로 바꾼 뒤 로그인 기록이 DB에 안 남아요. 오류는 없어요. 왜인가요?
9. **(설계)** 다른 지역(왕복 30ms)의 DB를 써야 하는 화면이에요. 조회가 8개예요. 어떻게 줄이나요?

> [!success]- 정답과 해설
> 1. **먼저 말하는 쪽**: DB예요. 판과 임의의 값을 보내요.
> 2. **묶는 설정**: `rewriteBatchedStatements=true`예요.
> 3. **`isValid()`**: 한 번이에요. ping을 보내고 답을 기다려요.
> 4. **목록 50줄**: 1 + 50 × 2 = 101번이고 202ms예요.
> 5. **1만 줄**: 한 줄씩이면 10,000 × 3 = 30초예요. 묶으면 10 × 3 = 30ms예요. DB가 일하는 시간은 따로 들어요.
> 6. **나눠 쓰지 못하는 까닭**: DB 연결에는 거래와 잠금이 붙어 있어요. 두 요청이 섞이면 한쪽의 COMMIT이 다른 쪽까지 확정해요. 답도 한 번에 하나씩만 와요.
> 7. **한가한 시간**: 연결이 0.5초 넘게 쉬어서 빌릴 때 ping을 한 번 더 보내요. 왕복이 한 번에서 두 번이 돼요.
> 8. **사라진 로그인 기록**: `@Transactional` 없이 저장하던 코드예요. 확정하지 않은 채 연결을 돌려주니 풀이 되돌렸어요. 거래로 감싸면 돼요.
> 9. **먼 DB**: JOIN과 `IN`으로 조회를 2개쯤으로 묶어요. 서로 상관없는 조회는 연결을 나눠 함께 보낼 수 있지만 연결을 더 써요. 거래 하나로 묶고 풀의 자동 확정을 꺼요. 자주 안 바뀌는 것은 가까운 캐시에 둬요. 읽기용 복제본을 가까이에 두는 것도 방법이에요.

## 18. 예상 기술 면접 질문

**Q1. DB 커넥션을 생성하는 비용이 왜 큰가요?**

- 답변: TCP 핸드셰이크, 서버 인사말, 인증, 세션 설정으로 왕복이 네 번쯤 필요하고 TLS를 쓰면 더 늘어요. 서버도 커넥션마다 스레드와 버퍼를 할당해요. 그래서 커넥션 풀로 재사용해요. 직접 재 보니 쿼리 하나가 7ms일 때 커넥션 생성은 29ms, TLS까지는 47ms였어요.
- 꼬리 질문: HTTP처럼 한 커넥션에서 멀티플렉싱하면 안 되나요? (트랜잭션과 세션 상태가 커넥션에 묶여 있어 프로토콜이 순차 처리예요.)

**Q2. N+1 문제가 네트워크 관점에서 왜 느린가요?**

- 답변: 쿼리 자체는 빨라도 쿼리마다 왕복 지연이 순차로 쌓여요. 지연이 `(N+1) × RTT`가 돼요. fetch join, batch size, DTO 조회로 왕복 수를 상수로 줄여요.
- 꼬리 질문: 슬로 쿼리 로그로 찾을 수 있나요? (각각은 빨라 안 잡혀요. 요청당 쿼리 수나 트레이스를 봐요.)

**Q3. `@Transactional(readOnly = true)`는 성능에 좋은가요?**

- 답변: 측면마다 달라요. JPA의 변경 감지를 줄이고 읽기 복제본 라우팅에 쓸 수 있어요. 하지만 드라이버가 읽기 전용 설정과 해제 명령을 보내 왕복이 늘 수 있어요. 직접 재 보니 쿼리 하나짜리 트랜잭션이 4번에서 6번으로 늘었어요.
- 꼬리 질문: 그 왕복을 줄이려면요? (풀의 auto-commit을 꺼서 두 번을 줄이고, 필요 없는 단건 조회에는 트랜잭션을 안 걸어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 시간, 왕복의 수, DB가 받은 명령의 수, 메모리는 직접 쟀어요. JPA의 묶어 넣기와 9절의 YAML은 문서로만 봤어요.

- [MariaDB: Connection(통신 규칙)](https://mariadb.com/docs/server/reference/clientserver-protocol/1-connecting/connection): 인사말, 이름과 암호, TLS의 순서
- [MariaDB Connector/J 3.5: driver.properties](https://raw.githubusercontent.com/mariadb-corporation/mariadb-connector-j/3.5.11/src/main/resources/driver.properties): `socketTimeout`, `useBulkStmtsForInserts`
- [MariaDB Connector/J: JDBC API Implementation Notes](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j/jdbc-api-implementation-notes): `setFetchSize`
- [MySQL Connector/J: Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html): `rewriteBatchedStatements`, `useCursorFetch`
- [MySQL Connector/J: Implementation Notes](https://dev.mysql.com/doc/connectors/en/connector-j-reference-implementation-notes.html): 결과를 모두 메모리에 두는 기본, 나눠 읽기
- [HikariCP 7.1: README](https://raw.githubusercontent.com/brettwooldridge/HikariCP/HikariCP-7.1.0/README.md): `autoCommit`, `connectionTestQuery`
- [HikariCP 7.1: HikariPool](https://raw.githubusercontent.com/brettwooldridge/HikariCP/HikariCP-7.1.0/src/main/java/com/zaxxer/hikari/pool/HikariPool.java): 0.5초 안에 쓴 연결은 확인하지 않음
- [Hibernate: Batching](https://docs.hibernate.org/orm/5.1/userguide/html_single/chapters/batch/Batching.html): 번호를 DB가 붙이면 묶어 넣기를 끔
