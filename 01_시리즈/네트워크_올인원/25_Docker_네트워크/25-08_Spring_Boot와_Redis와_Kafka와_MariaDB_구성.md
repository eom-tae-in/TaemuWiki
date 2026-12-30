---
id: "25-08"
title: "Spring Boot와 Redis와 Kafka와 MariaDB 구성"
part: "25 Docker 네트워크"
status: 초안
verified: 2026-12-25
lab: "Docker 29.10.2, Spring Boot 4.2.1, JDK 25, MariaDB 11.8, Redis 8.4, Kafka 4.4.0"
tags: [network]
aliases: [Compose로 개발 환경 만들기, KAFKA_ADVERTISED_LISTENERS, 29092, depends_on service_healthy, 도커 카프카 접속]
---

# 25-08. Spring Boot와 Redis와 Kafka와 MariaDB 구성

**앱, DB, Redis, Kafka를 Compose 하나로 켜려고 해요. 어디에 `localhost`를 적고 어디에 이름을 적어야 할까요?**

> **한 문장 답**: 컨테이너 안의 앱은 **서비스 이름**으로, 내 컴퓨터에서 부르는 것은 **`localhost`로** 적어요. Kafka만 두 주소를 모두 알려 줘야 해요.

![[네트워크_25-08_대표.svg]]

**기억할 세 줄**

1. 주소는 환경 변수로 받아요. 같은 jar가 IDE에서도 컨테이너에서도 돌아요.
2. Kafka는 접속한 앱에게 **"다시 올 주소"를** 알려 줘요. 그 주소를 부르는 쪽이 알아야 해요.
3. 컨테이너가 켜진 것과 접속을 받을 준비가 된 것은 달라요. `service_healthy`로 기다려요.

## 0. 학습 정보

- **목표**
  - 네 가지를 이은 Compose 파일을 이해하고 직접 켜요.
  - Kafka의 두 문(`INSIDE`, `OUTSIDE`)이 왜 필요한지 설명해요.
  - 켜는 순서 때문에 가끔 실패하는 일을 없애요.
- **선행 지식**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]], [[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]], [[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]], [[25-05_Docker_DNS와_Compose_네트워크|25-05 Docker DNS와 Compose 네트워크]]
- **난이도**: 보통
- **관련 장**: [[23-12_세_저장소의_연결_방식_비교|23-12 세 저장소의 연결 방식 비교]], [[25-09_컨테이너_네트워크_장애_분석|25-09 컨테이너 네트워크 장애 분석]], [[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 앱이 있는 곳과 적는 주소 | 1 | 5 | 4 | 3 | 5 |
| Kafka의 알려 주는 주소 | 2 | 5 | 5 | 3 | 5 |
| 준비될 때까지 기다리기 | 2 | 5 | 5 | 3 | 5 |
| 맺어 두는 연결의 수 | 2 | 4 | 4 | 3 | 4 |

## 1. 한 문장 정의

- **상태 검사(healthcheck)는** Docker가 컨테이너 안에서 정한 명령을 되풀이해 준비됐는지 보는 일이에요.
- **알려 주는 주소(advertised listener)는** Kafka가 접속한 앱에게 "앞으로 이 주소로 오세요"라고 주는 주소예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사의 대표 번호와 담당자 번호
> DB와 Redis는 건 번호로 끝까지 통화해요. Kafka는 대표 번호로 걸면 **담당자의 번호를 불러 주고 끊어요.** 불러 준 것이 내선 번호면 회사 안에서만 걸려요.

**비유와 다른 점**: 사람은 "내선이라 못 걸어요"라고 따져요. Kafka 앱은 모르는 번호로 **계속 다시 걸다가** 한참 뒤에 시간 초과라고만 해요.

## 3. 등장 배경

개발자마다 DB를 깔고 설정하면 버전이 달라져요. Compose는 한 파일로 모두 같은 것을 켜요.

그런데 앱을 켜는 곳이 둘이에요. 코드를 고칠 때는 IDE에서, 합쳐서 볼 때는 컨테이너에서 켜요. **같은 DB를 두 곳에서 서로 다른 이름으로** 부르게 돼요. 이 장의 어려움은 거의 여기서 나와요.

## 4. 핵심 개념

### 4.1 앱이 있는 곳이 주소를 정해요

![[네트워크_25-08_두_주소.svg]]

컨테이너의 앱은 이름과 **안쪽 포트**를, 내 컴퓨터의 앱은 `localhost`와 **연 포트**를 써요([[25-04_컨테이너의_localhost|25-04 컨테이너의 localhost]]). 코드에는 아무것도 안 박고 둘 다 받게 해요.

```yaml
# application.yml. 안 주면 내 컴퓨터예요
spring:
  datasource:
    url: jdbc:mariadb://${DB_HOST:localhost}:${DB_PORT:3306}/shop
  data:
    redis: { host: "${REDIS_HOST:localhost}", port: "${REDIS_PORT:6379}" }
  kafka:
    bootstrap-servers: ${KAFKA_SERVERS:localhost:29092}
```

같은 jar를 두 곳에서 함께 켜 봤어요. 한쪽이 Redis에 넣은 것을 다른 쪽이 읽어요.

### 4.2 Kafka에는 문이 둘 필요해요

![[네트워크_25-08_주소록.svg]]

Kafka 앱은 처음 접속해서 "글을 맡은 서버가 어디예요?"라고 묻고, **알려 준 주소로 다시** 접속해요([[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]]). 주소가 하나면 둘 중 한쪽은 꼭 막혀요.

| 알려 준 주소 | 컨테이너의 앱 | 내 컴퓨터의 앱 |
|---|---|---|
| `kafka:9092` | 돼요 | `UnknownHostException: kafka` |
| `localhost:9092` | **자기 자신**을 불러 거절 | 돼요 |

그래서 문을 둘 열고, 들어온 문에 맞는 주소를 알려 주게 해요.

```yaml
KAFKA_LISTENERS: INSIDE://:9092,OUTSIDE://:29092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS: INSIDE://kafka:9092,OUTSIDE://localhost:29092
KAFKA_INTER_BROKER_LISTENER_NAME: INSIDE
```

`INSIDE`와 `OUTSIDE`는 우리가 지은 이름이에요. `LISTENERS`는 여는 문, `ADVERTISED_LISTENERS`는 그 문으로 온 앱에게 알려 줄 주소예요.

**어디서 다치나**: 내 컴퓨터의 `/etc/hosts`에 `127.0.0.1 kafka`를 넣으면 되기는 해요. 그 컴퓨터에서만 되고 팀원에게는 안 돼요.

### 4.3 켜졌다고 준비된 것은 아니에요

![[네트워크_25-08_준비.svg]]

`depends_on: [db]`는 **켜는 순서**만 지켜요. 한 번 재 보니 MariaDB가 5.4초에 준비됐고 앱은 6.4초에 DB를 처음 불렀어요. **1초 차이로** 됐어요. 다른 때는 MariaDB가 9초를 넘겼어요.

DB가 늦은 날에는 앱이 꺼져요.

```text
Caused by: java.sql.SQLNonTransientConnectionException:
  Socket fail to connect to db. Connection refused (connect failed)
```

준비됐다고 답할 때까지 기다리게 해요.

```yaml
api:
  depends_on:
    db: { condition: service_healthy }
```

이 조건은 **`docker compose`로 켤 때만** 지켜요. 켜진 뒤에 DB가 꺼졌다 켜지는 것은 앱이 견뎌야 해요([[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]], [[23-04_Redis_장애와_캐시_계층|23-04 Redis 장애와 캐시 계층]]).

### 4.4 상태 검사는 "앱처럼" 물어봐야 해요

| 서비스 | 검사 | 단순한 검사가 속는 까닭 |
|---|---|---|
| MariaDB | `healthcheck.sh --connect --innodb_initialized` | `mariadb-admin ping`은 3.0초에 통과했는데 진짜 준비는 6.1초였어요 |
| Redis | `redis-cli ping` | 포트만 보면 자료를 읽는 중인지 몰라요 |
| Kafka | `kafka-cluster.sh api-versions` | 포트만 보면 답할 준비가 됐는지 몰라요 |

MariaDB는 자료 폴더를 처음 만들 때 **준비용 서버**를 잠깐 켰다 꺼요. 단순한 `ping`은 그 서버에게 속아요.

Kafka의 검사는 돌 때마다 자바를 켜요. 1초마다 돌리면 CPU를 많이 먹어요. **켜는 동안만 자주**, 그 뒤에는 드물게 해요.

```yaml
healthcheck:
  test: ["CMD", "redis-cli", "ping"]
  start_period: 30s      # 이 동안의 실패는 봐줘요
  start_interval: 1s     # 이 동안은 1초마다
  interval: 30s          # 준비된 뒤에는 30초마다
  timeout: 3s
```

> [!note]- 더 깊이: Compose에는 안 적는 것
> 이 파일은 내 컴퓨터용이에요. 운영으로 옮길 때 바꿀 것이에요.
>
> | 여기서는 | 운영에서는 |
> |---|---|
> | Kafka 한 대, 복제 1 | 세 대, 복제 3 |
> | 비밀번호가 파일에 | 비밀 저장소에서 |
> | 암호화 없음 | TLS |
> | `KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0` | 처음 값(3초) |
> | 자료를 지우면 사라짐 | 볼륨과 백업 |

## 5. 내부 구조

앱이 뜬 뒤 요청을 하나 보내고 세어 본 연결이에요.

```text
10 172.28.88.2:3306
 5 172.28.88.3:9092
 1 172.28.88.4:6379
```

| 상대 | 연결 | 까닭 |
|---|---|---|
| MariaDB | 10 | 연결 풀의 처음 크기예요. 한 연결이 한 번에 한 일만 해요 |
| Kafka | 5 | 보내는 쪽과 읽는 쪽이 따로, 하는 일마다 따로 맺어요 |
| Redis | 1 | 모두가 함께 써요. **처음 쓸 때** 맺어요 |

왜 이렇게 다른지는 [[23-12_세_저장소의_연결_방식_비교|23-12 세 저장소의 연결 방식 비교]]에 있어요.

## 6. 내부 동작 원리

`POST /bikes/123/rent` 한 번에 일어나는 일이에요.

1. 브라우저가 `localhost:8080`을 불러요. 연 포트를 지나 api로 가요.
2. api가 풀에서 연결을 하나 빌려 `db`에 "빌려감"을 적어요.
3. Redis의 `bike:123`을 지워요. 다음 조회가 옛 값을 안 보게요.
4. `kafka:9092`로 글을 보내고 "적었어요"라는 답을 기다려요.
5. 브라우저에 답해요. 그 뒤 읽는 쪽이 글을 받아 포인트를 쌓아요.

DB에 적은 뒤 Kafka로 보내기 전에 앱이 죽으면 포인트가 빠져요. 고치는 방법은 [[22-10_Saga와_Transactional_Outbox|22-10 Saga와 Transactional Outbox]]에 있어요.

## 7. 시각화

`docker compose up`이 켜는 순서예요.

```mermaid
sequenceDiagram
    participant C as Compose
    participant D as db, redis, kafka
    participant A as api
    C->>D: 셋을 함께 켜요
    loop 1초마다
        C->>D: 준비됐나요?
        D-->>C: 아직이요
    end
    D-->>C: healthy
    C->>A: 이제 켜요
    A->>D: DB에 접속, Kafka에 접속
```

## 8. 실제 데이터 예시

자전거 123을 두 번 조회하고, 빌리고, 다시 조회했어요.

| 요청 | 답 |
|---|---|
| 처음 조회 | `{"from":"mariadb","state":"free"}` |
| 다시 조회 | `{"from":"redis","state":"free"}` |
| 빌리기 | `{"state":"rented","kafka":"rentals-0@0"}` |
| 다시 조회 | `{"from":"mariadb","state":"rented"}` |

`rentals-0@0`은 `rentals` 토픽의 0번 조각, 0번째 글이라는 뜻이에요. 앱의 로그에는 `포인트 적립: rented`가 남아요.

## 9. 실제 코드 및 설정 예시

**설정: 앱과 DB예요(`_examples/25-08/compose.yaml`의 일부).** `ports`의 `127.0.0.1:`은 내 컴퓨터에서만 열겠다는 뜻이에요.

```yaml
services:
  api:
    image: eclipse-temurin:25-jre
    command: java -jar /app.jar
    volumes: ["./api/target/app.jar:/app.jar:ro"]
    ports: ["127.0.0.1:8080:8080"]
    environment: { DB_HOST: db, REDIS_HOST: redis, KAFKA_SERVERS: "kafka:9092" }
    depends_on:
      db: { condition: service_healthy }
      redis: { condition: service_healthy }
      kafka: { condition: service_healthy }
  db:
    image: mariadb:11.8
    ports: ["127.0.0.1:3306:3306"]
    environment: { MARIADB_DATABASE: shop, MARIADB_USER: shop }
```

**설정: 처음 읽는 묶음은 맨 앞부터 읽게 해요.** 안 적으면 앱이 토픽을 처음 만들 때 보낸 **첫 글을 놓쳐요.** 만들면서 직접 겪은 일이에요.

```yaml
spring:
  kafka:
    consumer: { auto-offset-reset: earliest }
```

**명령: 코드를 고치는 동안에는 api만 빼고 켜요.** 앱은 IDE에서 켜요. 설정을 안 줘도 `localhost`로 붙어요.

```bash
docker compose up -d db redis kafka
```

## 10. 장점과 단점

| 좋은 점 | 나쁜 점 |
|---|---|
| 새 팀원이 명령 하나로 시작해요 | 노트북의 메모리를 많이 써요 |
| 버전이 모두 같아요 | 운영과 대수, 암호화가 달라요 |
| 지우고 다시 만들기 쉬워요 | 볼륨을 안 적으면 자료가 사라져요 |

## 11. 관련 기술과 비교

개발용 DB를 켜는 세 방법이에요.

| | Compose를 손으로 | Spring Boot의 Compose 지원 | Testcontainers |
|---|---|---|---|
| 켜는 때 | 내가 명령할 때 | 앱을 켤 때 함께 | 시험을 돌릴 때 |
| 주소 | 내가 적어요 | 앱이 알아서 읽어요 | 시험 코드가 받아요 |
| 포트 | 정한 포트 | 정한 포트나 빈 포트 | 빈 포트 |
| 알맞은 곳 | 앱이 여럿일 때 | 혼자 개발할 때 | 자동 시험 |

Spring Boot에 `spring-boot-docker-compose`를 더하면 `compose.yaml`을 켜고 접속 정보를 스스로 채워요.

## 12. 실제 서비스 적용 사례

- **팀의 저장소**: `compose.yaml`을 코드와 함께 둬요. 새 의존성이 생기면 같은 커밋에서 더해요.
- **서버 한 대로 하는 작은 서비스**: 같은 파일에서 DB의 `ports`를 빼고, 볼륨과 `restart: unless-stopped`를 더해요.
- **여러 서비스**: 서비스마다의 파일을 `include`로 모아 하나의 네트워크에서 켜요.

## 13. 장애 상황과 해결 방법

### 13.1 IDE에서 켠 앱이 Kafka에 글을 못 보내요

**상황**: `localhost:9092`로 적었고 포트도 열었어요. 기록에 `UnknownHostException: kafka`가 쌓이고 5초쯤 뒤 `TimeoutException`이에요.

**원인**: 첫 접속은 됐어요. Kafka가 `kafka:9092`로 다시 오라고 했는데 내 컴퓨터는 그 이름을 몰라요.

**확인**: 오류에 나온 이름이 **내가 적은 주소와 달라요.** Kafka가 알려 준 것이에요.

**임시 해결**: 앱을 컨테이너로 켜요. **근본 해결**: `OUTSIDE` 문을 열고 `localhost:29092`로 접속해요. **재발 방지**: 두 곳에서 모두 글을 하나씩 보내 보는 시험을 둬요.

### 13.2 CI에서 다섯 번에 한 번 앱이 안 켜져요

**상황**: 다시 돌리면 돼요. 기록에 `Connection refused`가 있어요.

**원인**: `depends_on`에 이름만 적었어요. DB가 늦는 날에 앱이 먼저 접속해요.

**확인**: DB의 `ready for connections`와 앱의 오류 시각을 견줘요. 앱이 먼저예요.

**임시 해결**: `docker compose up -d`를 한 번 더 해요. 꺼진 앱만 다시 켜져요. **근본 해결**: `condition: service_healthy`를 써요. **재발 방지**: DB를 일부러 5초 늦게 켜 보는 시험을 해요.

### 13.3 Compose를 켰는데 내 DB의 자료가 안 보여요

**상황**: DB 도구로 `localhost:3306`에 들어갔는데 표가 하나도 없어요.

**원인**: 내 컴퓨터에 예전에 깐 MariaDB가 3306을 쓰고 있어요. 도구가 그쪽으로 갔어요.

**확인**: `ss -ltnp`나 `lsof -i :3306`에 Docker가 아닌 프로그램이 있어요. `docker compose ps`에는 db의 포트가 안 보이거나 켜지기에 실패했어요.

**임시 해결**: 깔린 DB를 멈춰요. **근본 해결**: Compose의 바깥 포트를 `13306`처럼 안 겹치게 바꿔요. 컨테이너의 앱은 그대로 `db:3306`이에요. **재발 방지**: 바깥 포트를 환경 변수로 받게 해요.

## 14. 자주 하는 오해

- **"컨테이너끼리 통하려면 `ports`가 필요해요."** 사람이나 IDE가 들어올 때만 필요해요.
- **"`KAFKA_LISTENERS`에 이름을 적으면 돼요."** 여는 주소와 알려 주는 주소는 따로예요.
- **"`depends_on`이 있으니 안전해요."** 조건이 없으면 순서만 지켜요. 켜진 뒤에는 아무것도 안 해 줘요.
- **"`restart: always`면 기다리지 않아도 돼요."** 켜질 때까지 몇 번 죽어요. 되기는 하지만 기록이 오류로 가득해져요.
- **"컨테이너의 앱도 29092로 붙으면 되잖아요."** 붙으면 `localhost:29092`로 다시 오라고 해요. 거기는 앱 자신이에요.

## 15. 실습

**환경**: 내 컴퓨터의 Docker에서 바로 켜요. 8080, 3306, 6379, 29092를 `127.0.0.1`에만 열어요. 이미 쓰고 있으면 먼저 비워요.

**준비: 앱을 만들고 모두 켜요.** `dc`는 `docker compose`, `ready`는 앱이 준비될 때까지 기다리는 이름이에요.

```bash
cd _examples/25-08/api
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd .. && . ./more.sh
dc up -d; ready; dc ps --format 'table {{.Service}}\t{{.Status}}\t{{.Ports}}'
```

**조회와 대여: 처음은 `mariadb`, 다음은 `redis`가 답해요.** 빌리면 Kafka를 지나 포인트가 쌓여요.

```bash
curl -s localhost:8080/bikes/123; echo; curl -s localhost:8080/bikes/123; echo
curl -s -X POST localhost:8080/bikes/123/rent; echo; sleep 2
dc logs api | grep 포인트
```

**연결 세기: DB에 10개, Redis에 1개, Kafka에 여러 개예요.**

```bash
to api
```

**Kafka의 두 문: 29092는 말없이 되고, 9092로 붙으면 `kafka`라는 이름을 몰라요.** 9092는 열어 두지 않아서 컨테이너의 주소로 불러요(Linux에서만 돼요).

```bash
say localhost:29092
K=$(docker inspect net2508-kafka-1 \
  -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}')
say $K:9092
```

**같은 jar를 내 컴퓨터에서: 설정 없이 켜도 같은 DB와 Redis를 써요.** 맥에서는 `mine` 대신 `java -jar api/target/app.jar --server.port=8081`을 다른 터미널에서 켜요.

```bash
mine; curl -s localhost:8081/bikes/124; echo
curl -s localhost:8080/bikes/124; echo
docker stop -t 1 mine2508
```

**기다리지 않기: DB가 5초 늦으면 앱이 `Exited (1)`이에요. 다시 `up`하면 켜져요.**

```bash
dc down -v; dc -f nowait.yaml up -d; sleep 14
dc ps -a --format 'table {{.Service}}\t{{.Status}}'
dc logs api | grep -m 1 'Socket fail'; dc up -d
dc ps --format 'table {{.Service}}\t{{.Status}}'
```

**정리**: `dc down -v`

## 16. 핵심 요약

- 컨테이너의 앱은 이름과 안쪽 포트, 내 컴퓨터의 앱은 `localhost`와 연 포트예요.
- Kafka는 문을 둘 열고 문마다 다른 주소를 알려 줘요.
- 준비를 기다리려면 상태 검사와 `service_healthy`가 함께 있어야 해요.
- 실무에서 특히: 주소는 환경 변수로, 처음 값은 `localhost`로 둬요.
- 면접에서 특히: `advertised.listeners`가 왜 필요한지 두 번의 접속으로 설명해요.
- 장애 분석에서 특히: 오류에 나온 주소가 내가 적은 것인지 봐요.

## 17. 이해도 검증

1. **(객관식)** 컨테이너의 앱이 Compose의 DB(`ports: ["13306:3306"]`)에 붙는 주소는?
   ① `localhost:13306` ② `db:13306` ③ `db:3306` ④ `localhost:3306`
2. **(단답형)** DB가 준비될 때까지 앱을 안 켜게 하는 `depends_on`의 조건은?
3. **(단답형)** Kafka가 접속한 앱에게 알려 줄 주소를 적는 설정은?
4. **(계산)** api를 4개로 늘렸어요. 풀의 크기가 10이면 MariaDB가 받는 연결은 몇 개인가요?
5. **(계산)** 검사를 1초마다 하면 하루에 몇 번 도나요? 30초마다면요?
6. **(서술형)** `KAFKA_ADVERTISED_LISTENERS`를 `localhost:9092` 하나로 하면 컨테이너의 앱이 실패하는 까닭은요?
7. **(동작 원리)** 앱이 막 켜졌을 때 Redis로 맺은 연결이 0개일 수 있는 까닭은요?
8. **(장애 분석)** Compose로 처음 켠 날에만 앱이 DB에 못 붙고 다음부터는 돼요. 왜인가요?
9. **(설계)** 팀에 맥과 Linux가 섞여 있고, 앱을 IDE에서도 컨테이너에서도 켜요. Compose 파일에서 정할 것을 적어 봐요.

> [!success]- 정답과 해설
> 1. **안쪽 포트**: `db:3306`이에요. 13306은 내 컴퓨터에서 들어올 때의 문이에요.
> 2. **기다리는 조건**: `condition: service_healthy`예요. db에 `healthcheck`가 있어야 해요.
> 3. **알려 주는 주소**: `KAFKA_ADVERTISED_LISTENERS`(설정 파일에서는 `advertised.listeners`)예요.
> 4. **DB의 연결**: 4 × 10 = 40개예요. DB의 한도와 견줘 봐요([[23-11_애플리케이션_확장과_DB_연결_수|23-11 애플리케이션 확장과 DB 연결 수]]).
> 5. **검사의 횟수**: 하루는 86,400초예요. 1초마다면 86,400번, 30초마다면 86,400 ÷ 30 = 2,880번이에요.
> 6. **자기 자신을 부름**: 앱이 `kafka`로 처음 접속해도 Kafka가 `localhost:9092`로 다시 오라고 해요. 컨테이너의 `localhost`는 앱 자신이라 거절돼요.
> 7. **처음 쓸 때 맺음**: 스프링이 쓰는 Redis 클라이언트는 첫 명령을 보낼 때 연결을 맺어요. 켜질 때는 접속해 보지 않아서, 주소가 틀려도 앱은 켜져요.
> 8. **첫날만 느린 까닭**: 처음에는 DB가 자료 폴더를 만들고 준비용 서버를 한 번 켰다 꺼요. 그만큼 늦어 앱이 먼저 접속해요. 상태 검사로 기다려요.
> 9. **함께 쓸 Compose**: 주소는 모두 환경 변수로 받고 처음 값은 `localhost`로 둬요. Kafka는 `INSIDE`와 `OUTSIDE`를 열어요. DB와 Redis와 Kafka에 상태 검사를 적고 앱은 `service_healthy`로 기다려요. 바깥 포트는 `127.0.0.1:`에만 열고 바꿀 수 있게 해요. 컨테이너의 IP는 안 적어요.

## 18. 예상 기술 면접 질문

**Q1. 도커로 띄운 Kafka에 호스트의 애플리케이션이 접속하지 못하는 이유는 무엇인가요?**

- 답변: Kafka 클라이언트는 부트스트랩 서버에서 메타데이터를 받은 뒤 거기 적힌 브로커 주소로 다시 접속해요. `advertised.listeners`가 `kafka:9092`면 호스트는 그 이름을 해석하지 못해요. 내부용과 외부용 리스너를 나누고 외부용은 `localhost:29092`처럼 호스트에서 닿는 주소를 알려 주게 해요.
- 꼬리 질문: 같은 문제가 쿠버네티스에서도 생기나요? (생겨요. 클러스터 밖에서 접속하려면 브로커마다 밖에서 닿는 주소를 알려 줘야 해요.)

**Q2. depends_on만으로 충분하지 않은 이유는 무엇인가요?**

- 답변: 조건 없는 depends_on은 컨테이너의 시작 순서만 보장해요. DB는 시작한 뒤에도 초기화하는 시간이 필요해서 앱이 먼저 접속하면 실패해요. healthcheck와 `service_healthy` 조건을 함께 쓰고, 실행 중에 끊기는 경우는 앱의 재연결과 재시도로 대비해요.
- 꼬리 질문: 쿠버네티스에는 depends_on이 없는데 어떻게 하나요? (앱이 재시도하거나 시작에 실패하면 다시 켜지게 하고, 준비되기 전에는 readiness probe로 요청을 안 받아요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 네 가지를 이은 Compose, 연결의 수, Kafka의 두 문, 준비 시각, DB가 늦을 때 앱이 꺼지는 것, 첫 글을 놓친 것은 직접 켜서 봤어요. 준비 시각은 한 번 잰 값이라 컴퓨터마다 달라요. Spring Boot의 Compose 지원과 Testcontainers는 문서로만 봤고, 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Docker Docs: Control startup and shutdown order in Compose](https://docs.docker.com/compose/how-tos/startup-order/): 켜짐과 준비됨의 차이, `service_healthy`
- [Kafka 4.4: SocketServerConfigs](https://raw.githubusercontent.com/apache/kafka/4.4.0/server/src/main/java/org/apache/kafka/network/SocketServerConfigs.java): `listeners`와 `advertised.listeners`의 설명
- [MariaDB Docs: Using Healthcheck.sh](https://mariadb.com/docs/server/server-management/automated-mariadb-deployment-and-administration/docker-and-mariadb/using-healthcheck-sh): 두 검사의 뜻
- [Spring Boot: Development-time Services](https://docs.spring.io/spring-boot/reference/features/dev-services.html): Compose 지원과 Testcontainers
