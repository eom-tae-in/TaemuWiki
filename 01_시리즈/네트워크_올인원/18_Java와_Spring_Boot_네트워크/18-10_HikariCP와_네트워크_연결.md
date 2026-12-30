---
id: "18-10"
title: "HikariCP와 네트워크 연결"
part: "18 Java와 Spring Boot 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, JDK 25, Spring Boot 4.2.1(HikariCP 7.1.0), MySQL 8.4"
tags: [network]
aliases: [HikariCP, DB Connection Pool, DB 커넥션 풀, maximumPoolSize, connectionTimeout, maxLifetime, keepaliveTime, wait_timeout, Connection is not available, leakDetectionThreshold, Pool-locking]
---

# 18-10. HikariCP와 네트워크 연결

**DB는 1ms 만에 끝나는데, 왜 주문 20건에 4초가 걸릴까요?**

> **한 문장 답**: 결제 회사의 답을 기다리는 동안에도 **DB 연결을 쥐고 있어서**, 나머지 주문이 연결을 기다렸기 때문이에요.

![[네트워크_18-10_대표.svg]]

**기억할 세 줄**

1. DB 연결은 적어요. 쥐고 있는 시간을 짧게 하는 것이 개수를 늘리는 것보다 나아요.
2. 연결을 늘려도 DB의 CPU는 안 늘어요. 기다리는 곳만 옮겨 가요.
3. 쉬는 연결은 DB나 방화벽이 끊어요. 풀이 **먼저** 새 연결로 바꾸게 해요.

## 0. 학습 정보

- **목표**
  - 풀이 마르는 까닭 셋(오래 쥐기, 둘씩 쓰기, 안 돌려주기)을 가려요.
  - 풀의 크기를 DB의 CPU에서 거꾸로 정해요.
  - 풀, DB, 방화벽의 시간을 알맞은 순서로 맞춰요.
- **선행 지식**: [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]], [[18-09_타임아웃의_종류|18-09 타임아웃의 종류]], [[07-03_연결_추적|07-03 연결 추적]]
- **난이도**: 보통
- **관련 장**: [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]], [[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]], [[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]], [[29-02_Little의_법칙|29-02 Little의 법칙]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 풀의 크기 | 3 | 5 | 4 | 5 | 5 |
| 트랜잭션과 연결을 쥔 시간 | 2 | 5 | 2 | 5 | 5 |
| 연결의 수명과 유휴 시간 | 2 | 5 | 5 | 3 | 5 |

## 1. 한 문장 정의

- **HikariCP는** DB 연결을 미리 맺어 두고 빌려주는 자바 라이브러리예요. 스프링 부트의 기본 풀이에요.
- **DB 연결(Connection)은** TCP 연결 하나와, DB 안에서 그 손님만 맡는 일꾼 하나를 합친 거예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 은행 창구
> - 창구가 5개면 여섯 번째 손님은 줄을 서요.
> - 창구에 앉아서 10분 통화를 하면 뒤의 모두가 기다려요.
> - 금고를 여는 직원이 4명이면 창구를 64개로 늘려도 빨라지지 않아요.

**비유와 다른 점**은 창구가 **전화선으로** 이어져 있다는 거예요. 한동안 조용하면 중간에서 선이 끊기는데, 말을 걸어 보기 전에는 몰라요.

## 3. 등장 배경

MySQL에 새로 연결하려면 TCP 악수, 서버의 인사, TLS, 비밀번호 확인을 거쳐요. 왕복이 여러 번이라 조회 하나보다 오래 걸려요. DB 쪽에도 연결마다 스레드와 메모리가 들어요. MySQL 8.4의 기본 한도는 **151개예요.**

그래서 적은 수를 맺어 두고 돌려 써요. 문제는 이 적은 수를 **누가 얼마나 오래 쥐느냐예요.**

## 4. 핵심 개념

### 4.1 연결을 쥔 시간이 처리량을 정해요

스프링의 `@Transactional`은 메서드가 시작할 때 연결을 빌려 **끝날 때까지** 쥐어요. 안에서 결제를 부르면 DB가 노는 1초 동안에도 쥐고 있어요.

**값을 넣으면**: 연결 5개, 한 번에 1초를 쥐면 초당 5건이 끝이에요. 저장만 하고 2ms 만에 돌려주면 초당 2,500건까지 돼요.

**정확히 말하면** JPA를 쓰면 트랜잭션 밖에서도 쥘 수 있어요. 스프링 부트의 `spring.jpa.open-in-view`는 기본이 켜짐이라, 조회를 한 번 하면 **응답이 끝날 때까지** 연결을 들고 있어요. 결제를 부르는 앱이면 꺼요.

### 4.2 많다고 빠르지 않아요

![[네트워크_18-10_크기.svg]]

조회 하나가 CPU를 50ms 남짓 써요. CPU가 4개라 **초당 60건 안팎이 끝이에요.** 연결을 늘리면 기다림이 풀 앞에서 DB 안으로 옮겨 갈 뿐이에요.

DB 안의 기다림이 더 나빠요. 일하는 중인 연결이 잠금(Lock)과 메모리를 쥔 채 기다려서, 실제 DB에서는 더 느려지기도 해요.

HikariCP의 문서는 출발점으로 **CPU 코어 × 2 + 디스크 수를** 권해요. 4코어면 10개쯤이에요. 정답이 아니라 여기서부터 재 보라는 뜻이에요.

### 4.3 하나씩 쥐고 하나를 더 기다리면 멈춰요

![[네트워크_18-10_서로_기다림.svg]]

`REQUIRES_NEW`(새 트랜잭션을 따로 여는 설정)를 쓰면 바깥 연결을 쥔 채 하나를 더 빌려요. 연결 4개에서는 4건이 **모두 실패했고**, 5개에서는 219ms에 모두 끝났어요.

멈추지 않는 최소 크기는 이렇게 세요.

- 동시에 도는 작업 T, 작업 하나가 함께 쥐는 연결 C
- 최소 크기 = T × (C − 1) + 1

**값을 넣으면**: 4 × (2 − 1) + 1 = 5개예요. 작업 스레드 200개면 201개가 필요해요. 크기를 키우기보다 **둘씩 쓰지 않게** 고쳐요.

### 4.4 쉬는 연결은 바깥에서 끊어요

| 끊는 쪽 | 쉬는 시간 | 알려 주나 |
|---|---|---|
| MySQL의 `wait_timeout` | 8시간(기본값) | 네(FIN) |
| AWS NAT Gateway | 350초 | 보내 봐야 RST |
| 말없이 버리는 방화벽 | 장비마다 다름 | **아니요** |

DB가 끊으면 풀이 금방 알아요. 5초 쉰 뒤의 조회가 37ms로 조금 늦었을 뿐 성공했어요. 문제는 **말없이 버리는** 쪽이에요.

![[네트워크_18-10_잊힌_연결.svg]]

HikariCP는 0.5초 넘게 쉰 연결을 빌려주기 전에 살아 있는지 물어봐요. 답을 5초 기다리고, 닫으면서 TLS의 작별 인사를 또 5초 기다려요. 이런 연결이 셋이면 30초예요.

그 사이 **`connectionTimeout`의 기본값 30초가** 다 지나 조회가 실패했어요.

## 5. 내부 구조

| 설정 | 기본값 | 뜻 |
|---|---|---|
| `maximumPoolSize` | 10 | 쥔 것과 쉬는 것을 합친 최대 |
| `minimumIdle` | 최대와 같음 | 쉬게 둘 최소. 안 바꾸는 쪽을 권해요 |
| `connectionTimeout` | 30초 | 빌리려고 기다리는 한도 |
| `validationTimeout` | 5초 | 살아 있는지 물어보는 한도 |
| `keepaliveTime` | 2분 | 쉬는 연결에 가끔 말 걸기(6.2.1판부터) |
| `maxLifetime` | 30분 | 연결의 최대 수명 |

이름이 헷갈려요. HikariCP의 `connectionTimeout`은 TCP 연결이 아니라 **풀 앞에서** 기다리는 시간이에요. TCP 쪽은 JDBC 주소의 `connectTimeout`이에요.

> [!note]- 더 깊이: 풀이 빌려주는 순서
> - 스레드마다 방금 쓴 연결을 기억해 두고 먼저 봐요. 없으면 모두의 목록을 훑어요.
> - 그래도 없으면 새 연결을 부탁하고, 누가 돌려주기를 기다려요.
> - 모든 연결이 한꺼번에 수명을 다하지 않게 `maxLifetime`에서 최대 25%를 무작위로 빼요.
> - 쥔 연결은 수명이 지나도 안 끊어요. 돌려받을 때 닫아요.

## 6. 내부 동작 원리

`@Transactional` 메서드 하나가 도는 동안이에요.

1. 스프링이 풀에서 연결을 빌려요. 없으면 `connectionTimeout`까지 기다려요.
2. 0.5초 넘게 쉬던 연결이면 `isValid`로 물어봐요. 죽었으면 버리고 다음 것을 봐요.
3. `SET autocommit=0`을 보내고 연결을 **이 스레드에** 묶어요.
4. 메서드 안의 모든 SQL이 그 연결로 가요.
5. 메서드가 끝나면 `COMMIT`을 보내고 연결을 돌려줘요. TCP 연결은 그대로 살아 있어요.

## 7. 시각화

```mermaid
flowchart TB
    A[연결을 빌림] --> B{쉬는 것이 있나}
    B -->|있음| C{0.5초 넘게 쉬었나}
    C -->|아니요| G[바로 씀]
    C -->|네| D{물어보면 답하나}
    D -->|네| G
    D -->|아니요| E[버리고 다시 찾기]
    E --> B
    B -->|없음| F[30초까지 기다림]
    F -->|누가 돌려줌| G
    F -->|시간이 지남| X[예외]
```

## 8. 실제 데이터 예시

연결 4개에서 서로 기다리다 실패한 실제 메시지예요.

```text
HikariPool-1 - Connection is not available,
  request timed out after 2001ms (total=4, active=4, idle=0, waiting=1)
```

(한 줄을 둘로 나눴어요.) **괄호 안이 답이에요.**

| 모습 | 뜻 |
|---|---|
| `total=active=최대` | 모두 쥐고 안 놓아요. 느린 SQL, 바깥 호출, 새는 연결을 봐요 |
| `total`이 최대보다 작음 | 새 연결을 못 맺어요. DB의 한도나 네트워크를 봐요 |

**계산(필요한 연결)**: 초당 400건, 연결을 쥐는 시간이 15ms예요. 400 × 0.015 = 6개예요. 외부 호출 200ms가 트랜잭션에 들어가면 400 × 0.215 = **86개로** 늘어요.

## 9. 실제 코드 및 설정 예시

**설정: 풀과 시간.** 모든 값의 단위는 밀리초예요.

```properties
# 바꿀 값: DB 코어 수 x 2에서 시작해 재면서 맞춰요
spring.datasource.hikari.maximum-pool-size=10
# 30초는 손님에게 너무 길어요. 빨리 실패하게 해요
spring.datasource.hikari.connection-timeout=3000
# 바꿀 값: DB와 방화벽의 쉬는 시간보다 짧게
spring.datasource.hikari.keepalive-time=120000
spring.datasource.hikari.max-lifetime=1500000
spring.datasource.hikari.validation-timeout=1000
# 5초 넘게 쥐면 빌린 곳을 로그에 남겨요
spring.datasource.hikari.leak-detection-threshold=5000
# JPA를 쓰면 함께 꺼요
spring.jpa.open-in-view=false
```

**설정: MySQL 드라이버의 네트워크 타임아웃.** 둘 다 기본값이 0(끝없이)이라 꼭 정해요.

```properties
# TCP 연결의 한도
spring.datasource.hikari.data-source-properties.connectTimeout=2000
# 읽기 한 번의 한도. 바꿀 값: 가장 긴 SQL보다 길게
spring.datasource.hikari.data-source-properties.socketTimeout=30000
```

**코드: 바깥 호출을 트랜잭션 밖으로.** 저장, 결제, 결과 저장을 셋으로 나눠요.

```java
public void order(Order o) {
    tx.executeWithoutResult(t -> orders.saveWaiting(o));   // 짧게 쥐고 돌려줘요
    var result = pay.call(o.key());                        // 쥔 연결 없음
    tx.executeWithoutResult(t -> orders.finish(o, result));
}
```

중간에 앱이 죽으면 "기다리는 중"인 주문이 남아요. 나중에 결제 회사에 조회해서 맞추는 일이 함께 있어야 해요.

## 10. 장점과 단점

| 작은 풀 | 큰 풀 |
|---|---|
| DB를 지켜요 | 순간의 몰림을 받아 줘요 |
| 몰리면 앱 앞에서 줄이 서요 | 줄이 DB 안에서 서요 |
| 느린 SQL 몇 개에 다 막혀요 | Pod 수만큼 곱해져 DB의 한도를 넘어요 |

## 11. 관련 기술과 비교

| 기준 | HTTP 커넥션 풀 | DB 커넥션 풀 |
|---|---|---|
| 쥐는 동안 | 요청 하나 | 트랜잭션 하나(SQL 여럿) |
| 상대의 비용 | 비교적 작음 | 연결마다 스레드와 메모리 |
| 다시 보내기 | 멱등하면 자동으로도 | 하지 않아요. 트랜잭션을 처음부터 |
| 늘리기 전에 볼 것 | 상대의 한도 | DB의 CPU와 `max_connections` |

## 12. 실제 서비스 적용 사례

- **Pod와 곱하기**: 풀 10개 × Pod 12개면 120개예요. 쿠버네티스의 기본 배포는 Pod를 25%까지 더 띄워서 잠깐 150개가 돼요. MySQL의 기본 한도 151개에 닿아 다른 앱의 연결이 거절돼요([[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]]).
- **풀 둘로 나누기**: 몇 분짜리 통계와 몇 ms짜리 주문이 같은 풀을 쓰면 통계가 다 쥐어요. 풀을 따로 만들어요.
- **가상 스레드**: 작업 스레드의 한도가 사라져 요청이 모두 풀 앞까지 와요. 풀이 새 문지기가 되니 `connection-timeout`을 짧게 해요([[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]).

## 13. 장애 상황과 해결 방법

### 13.1 `Connection is not available`이 쏟아져요

**상황**: 점심에 결제 회사가 느려졌어요. 상품 조회까지 30초 뒤에 실패해요. DB의 CPU는 5%예요.

**원인**: 결제를 트랜잭션 안에서 불러요. 연결 10개를 모두 결제를 기다리는 요청이 쥐었어요.

**확인**: 메시지의 `active`가 최대와 같고, DB의 `SHOW PROCESSLIST`는 대부분 `Sleep`이에요. **쥐었는데 일은 안 해요.**

**임시 해결**: 결제의 읽기 타임아웃을 줄여요. **근본 해결**: 바깥 호출을 트랜잭션 밖으로 빼고 `open-in-view`를 꺼요. **재발 방지**: `hikaricp.connections.usage`(쥔 시간)와 `.pending`(기다리는 수)을 지표로 봐요.

### 13.2 아침 첫 요청만 30초 걸려요

**상황**: 밤새 쓰지 않은 사내 시스템이에요. 첫 사람만 오래 기다리거나 실패해요. 로그에 `Failed to validate connection`이 있어요.

**원인**: 앱과 DB 사이의 방화벽이 쉬는 연결의 기록을 지웠어요. 풀이 죽은 연결을 하나씩 확인하느라 시간을 다 써요.

**확인**: 경고 로그가 몇 초 간격으로 이어져요. `tcpdump`에서 보낸 것만 있고 답이 없어요.

**임시 해결**: 앱을 다시 켜요. **근본 해결**: `keepalive-time`과 `max-lifetime`을 방화벽의 시간보다 짧게 하고, `validation-timeout`을 1초로 줄여요. **재발 방지**: 방화벽 담당과 유휴 시간을 문서로 맞춰요.

### 13.3 며칠에 한 번 풀이 말라요

**상황**: 요청이 적은데도 `active`가 하나씩 늘다가 10에서 멈춰요.

**원인**: 드문 예외 길에서 `getConnection()`한 것을 안 닫아요.

**확인**: `leak-detection-threshold`를 켜면 빌린 코드의 줄이 로그에 남아요. 실습에서는 `lab.App.run(App.java:39)`까지 알려 줬어요.

**임시 해결**: 앱을 다시 켜요. **근본 해결**: `try (var c = …)`로 바꾸거나 `JdbcTemplate`을 써요. **재발 방지**: 이 로그에 알림을 걸어요.

## 14. 자주 하는 오해

- **"기다리니까 풀을 늘리자."** 쥔 연결이 일하는지부터 봐요. 놀고 있으면 쥔 시간을, DB가 바쁘면 SQL을 고쳐요.
- **"스레드가 200개니 연결도 200개."** 모든 스레드가 늘 DB를 쓰지는 않아요. 초당 건수 × 쥔 시간으로 세요.
- **"`connectionTimeout`은 DB 접속 시간이다."** 풀 앞의 기다림이에요.
- **"`close()`하면 DB 연결이 끊긴다."** 풀의 연결이면 돌려주는 거예요.
- **"`maxLifetime`은 `wait_timeout`보다 길어야 오래 쓴다."** 짧아야 해요. DB가 먼저 끊으면 쓰다가 실패해요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자와 그 옆에 붙인 MySQL 8.4예요. 결제 회사와 방화벽은 앱 안에서 흉내 내요.

**준비: 앱을 만들고 DB를 띄워요.** DB가 받을 준비가 될 때까지 기다려요.

```bash
cd _examples/17-01
docker run --rm -v "$PWD/../18-10/db:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up; J=/ex/18-10/db/target/app.jar
docker run -d --name socdb --network container:soclab \
  -e MYSQL_ROOT_PASSWORD=lab-only -e MYSQL_DATABASE=shop mysql:8.4
until docker exec socdb mysql -h127.0.0.1 -uroot -plab-only shop \
  -e 'select 1' >/dev/null 2>&1; do sleep 1; done
db() { box java --enable-native-access=ALL-UNNAMED -jar $J "$@"; }
P=--spring.datasource.hikari
```

**쥔 시간: 트랜잭션 안은 4초, 밖은 1초예요.**

```bash
db inside $P.maximum-pool-size=5; db outside $P.maximum-pool-size=5
```

**풀의 크기: 4개부터는 늘려도 초당 건수가 그대로예요.**

```bash
for n in 2 4 8 32 64; do db size $P.maximum-pool-size=$n; done
```

**둘씩 쓰기: 연결 4개는 모두 실패, 5개는 모두 성공이에요.**

```bash
for n in 4 5; do
  db two $P.maximum-pool-size=$n $P.connection-timeout=2000
done
```

**쉬는 연결을 DB가 끊음: 경고가 나오지만 조회는 성공해요.**

```bash
db quiet $P.maximum-pool-size=3
```

**방화벽이 말없이 잊음: 기본값은 30초 뒤 실패, 확인을 0.5초로 줄이면 6초 뒤 성공이에요.**

```bash
W=--spring.datasource.url=jdbc:mysql://127.0.0.1:3307/shop
db wall $P.maximum-pool-size=3 $W
db wall $P.maximum-pool-size=3 $P.validation-timeout=500 $W
```

**안 돌려주기: 2초 뒤에 빌린 코드의 줄이 로그에 나와요.**

```bash
db leak $P.leak-detection-threshold=2000 | head -4
```

**정리**: `docker rm -f socdb; down`

## 16. 핵심 요약

- 필요한 연결은 초당 건수 × 쥔 시간이에요. 쥔 시간을 먼저 줄여요.
- 바깥 호출은 트랜잭션 밖에서 해요.
- 크기는 DB의 CPU가 정해요. 코어 × 2 근처에서 재 봐요.
- `keepaliveTime`과 `maxLifetime`은 DB와 방화벽의 시간보다 짧게 해요.

- 실무에서 특히: Pod 수 × 풀 크기가 배포 중에도 DB의 한도 안인지 봐요.
- 면접에서 특히: "왜 크게 하면 안 되나"를 CPU와 기다리는 곳으로 설명해요.
- 장애 분석에서 특히: 풀이 말랐을 때 DB가 바쁜지 노는지부터 갈라요.

## 17. 이해도 검증

1. **(객관식)** HikariCP의 `connectionTimeout`이 재는 것은?
   ① TCP 연결 시간 ② 풀에서 연결을 빌리는 시간 ③ SQL이 도는 시간 ④ 연결의 최대 수명
2. **(단답형)** 쉬는 연결에 가끔 말을 걸어 끊기지 않게 하는 설정의 이름은?
3. **(단답형)** `maximumPoolSize`의 기본값은?
4. **(계산)** 초당 300건, 연결을 쥐는 시간이 20ms예요. 평균 몇 개가 필요한가요?
5. **(계산)** 동시에 도는 작업 10개가 연결을 2개씩 함께 써요. 멈추지 않는 최소 크기는?
6. **(서술형)** CPU 4개인 DB에서 연결을 64개로 늘려도 처리량이 그대로인 까닭은?
7. **(동작 원리)** 방화벽이 말없이 잊은 연결을 풀이 알아내는 데 왜 오래 걸리나요?
8. **(장애 분석)** 풀이 말랐는데 DB의 연결은 대부분 `Sleep`이고 CPU는 낮아요. 무엇을 의심하나요?
9. **(설계)** Pod를 최대 20개까지 늘리고, MySQL의 한도는 300개예요. 배포할 때 Pod가 25% 더 떠요. 풀 크기를 정해 보세요.

> [!success]- 정답과 해설
> 1. **재는 것**: 풀에서 연결을 빌리는 시간이에요.
> 2. **말 거는 설정**: `keepaliveTime`이에요.
> 3. **기본 크기**: 10개예요.
> 4. **필요한 연결**: 300 × 0.02 = 6개예요. 몰림에 대비해 여유를 더해요.
> 5. **멈추지 않는 크기**: 10 × (2 − 1) + 1 = 11개예요.
> 6. **그대로인 처리량**: 일을 하는 것은 CPU 4개예요. 나머지 60개의 연결은 DB 안에서 차례를 기다려요. 기다리는 곳만 바뀌어요.
> 7. **오래 걸리는 까닭**: 끊겼다는 알림이 없으니 답을 기다려 봐야 알아요. 확인에 5초, 닫을 때 작별 인사를 기다리며 5초예요. 죽은 연결의 수만큼 되풀이돼요.
> 8. **쥐고 노는 연결**: 트랜잭션 안의 바깥 호출이나 `open-in-view`예요. DB가 아니라 앱이 연결을 쥐고 다른 일을 기다려요.
> 9. **풀 크기**: 배포 중에는 25개예요. 관리용 30개를 남기면 270 ÷ 25 = 10.8이라 10개로 정해요. 모자라면 풀을 늘리지 말고 쥔 시간을 줄이거나 읽기용 DB를 나눠요.

## 18. 예상 기술 면접 질문

**Q1. DB 커넥션 풀의 크기는 어떻게 정하나요?**

- 답변: 초당 건수에 연결을 쥐는 시간을 곱해 필요한 수를 구하고, DB의 코어 × 2 근처를 넘지 않게 해요. 그리고 Pod 수를 곱한 값이 DB의 최대 연결 수보다 작은지 확인해요.
- 꼬리 질문: 크게 잡으면 왜 안 좋은가요? (DB의 CPU는 그대로라 처리량이 안 늘고, 잠금을 쥔 채 DB 안에서 기다려 더 느려질 수 있어요.)

**Q2. 트랜잭션 안에서 외부 API를 부르면 무엇이 문제인가요?**

- 답변: 답을 기다리는 동안 DB 연결을 쥐고 있어요. 상대가 느려지면 풀이 말라 상관없는 요청까지 실패해요. 저장, 호출, 결과 저장으로 나눠요.
- 꼬리 질문: 나누면 중간에 죽었을 때는요? (기다리는 중인 상태로 남겨 두고, 나중에 상대에게 조회해서 맞춰요. 다시 부를 때는 멱등 키를 써요.)

**Q3. `maxLifetime`은 왜 DB의 시간보다 짧아야 하나요?**

- 답변: DB나 방화벽이 먼저 끊으면 빌려준 연결이 쓰는 순간 실패해요. 풀이 먼저 새 연결로 바꾸면 손님이 모르고 지나가요.
- 꼬리 질문: 살아 있는지 확인하고 빌려주는데도요? (0.5초 안에 쓴 연결은 확인 없이 빌려주고, 확인한 바로 뒤에 끊길 수도 있어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 걸린 시간, 처리량, 오류 메시지, 30초와 6초는 직접 봤어요. 방화벽은 앱 안의 중계 프로그램으로 흉내 냈어요. `open-in-view`와 NAT Gateway의 시간은 문서와 소스로만 봤어요.

- [HikariCP README](https://github.com/brettwooldridge/HikariCP): 설정의 뜻과 기본값
- [About Pool Sizing (HikariCP Wiki)](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing): 코어 × 2 + 디스크 수, 멈추지 않는 최소 크기
- [HikariPool.java](https://github.com/brettwooldridge/HikariCP/blob/dev/src/main/java/com/zaxxer/hikari/pool/HikariPool.java): 0.5초 넘게 쉰 연결만 확인, 수명에서 무작위로 빼기
- [HikariCP CHANGES](https://github.com/brettwooldridge/HikariCP/blob/dev/CHANGES): 6.2.1판부터 `keepaliveTime`의 기본값이 2분
- [PropertyDefinitions.java (MySQL Connector/J)](https://github.com/mysql/mysql-connector-j/blob/release/9.x/src/main/core-api/java/com/mysql/cj/conf/PropertyDefinitions.java): `connectTimeout`과 `socketTimeout`의 기본값 0
- [HibernateJpaVendorAdapter.java (Spring Framework)](https://github.com/spring-projects/spring-framework/blob/main/spring-orm/src/main/java/org/springframework/orm/jpa/vendor/HibernateJpaVendorAdapter.java): 연결을 늦게 빌려 끝까지 쥐는 방식
