---
tags: [infra, spring]
---
# Kafka 실습 안내 ^lab-top

**받은 실습을 어디서부터 어떻게 돌리면 될까요? `setup.sh`로 Kafka를 한 번 받고, `single/start.sh`로 버려도 되는 브로커를 켜고, `./run`에 실험 이름을 붙여 하나씩 돌리면 돼요.**

```mermaid
flowchart LR
    A["Java 21<br/>브로커 한 대, 세 대<br/>1~6부, 11부"] --> B["+ 도커<br/>PostgreSQL, 레지스트리<br/>7~10부, 12부"]
    B --> C["+ 통합 프로젝트<br/>프로그램 열한 개<br/>13부"]
```

- **팀의 Kafka에 대고 하지 마세요.** 이 책의 실험은 위치를 옮기고, 토픽을 비우고, 브로커를 죽여요. 스크립트는 늘 새 폴더에 새 클러스터를 만들고 `127.0.0.1`에만 문을 열어요.
- 숫자는 컴퓨터마다 달라요. **어느 쪽이 더 큰지, 몇 번 일어났는지**를 봐요.
- `_실습` 폴더는 통째로 두세요. 폴더끼리 코드를 나눠 써요.

## 준비해요 ^lab-setup

| 필요한 것 | 어디에 | 확인하는 명령 |
|---|---|---|
| Java 21 | 모든 실습 | `java -version` |
| `python3`, `curl`, `bash` | 모든 실습 | `python3 --version` |
| 도커 | 3장의 주소 실험, 7~10부, 12부, 13부 | `docker info` |
| `openssl` | 46장의 열쇠 만들기 | `openssl version` |
| 남는 메모리 | 한 대는 1GB, 세 대는 3GB, 통합 프로젝트는 6GB쯤 | |

```bash
cd _실습
./setup.sh              # Kafka 4.2.2 배포본. SHA-512가 다르면 멈춰요
./connect/setup.sh      # Debezium 커넥터 (26장, 39장을 할 때만)
./setup.sh upgrade      # Kafka 3.8.1 배포본 (43장과 버전별 설정표에서만)
```

배포본과 플러그인은 `_실습/.runtime/`에 받아요. 다 배운 뒤 무엇을 지우면 되는지는 [[KF_실습_안내#^lab-clean|아래]]에 있어요.

## 브로커 한 대로 하는 실습 ^lab-single

```bash
./single/start.sh             # 켜기. 주소와 폴더를 알려 줘요
source single/env.sh          # 이 터미널에서 BS(주소)와 kafka-*.sh를 쓰게
./single/status.sh            # 내가 켠 클러스터가 맞는지, 토픽은 무엇인지
./run ch04.TwoGroups          # 자바 실험 하나. 빌드까지 해요
RUN_BUILT=1 ./run ch04.TwoGroups     # 이미 빌드했으면 바로
./single/stop.sh              # 끄고, 데이터까지 지우기
```

포트는 비어 있는 것을 골라서 켤 때마다 달라요. 그래서 명령에는 늘 `$BS`를 써요. 토픽 이름도 실험마다 새 번호가 붙어 서로 안 섞여요.

| 이렇게 켜면 | 무엇이 달라지나 | 쓰는 곳 |
|---|---|---|
| `EXTRA='log.retention.ms=60000' ./single/start.sh` | 브로커 설정을 더해요. 여러 줄도 돼요 | 6장, 7장 |
| `PROXY=1 ./single/start.sh` | 답을 끊어 볼 수 있는 중계기 문을 하나 더 열어요 | 3부, 5부, 6부 |
| `./single/stop.sh keep`, `./single/start.sh boot` | 데이터를 남기고 끄고, 그대로 다시 켜요 | 껐다 켜 볼 때 |
| `KF_NAME=둘째 ./single/start.sh` | 두 번째 브로커를 따로 켜요. 끌 때도 같은 이름을 붙여요 | 동시에 둘을 볼 때 |

## 브로커 세 대로 하는 실습 ^lab-three

```bash
export KF_NAME=three
python3 replicas/cluster.py up         # 세 대 켜기
source single/env.sh
./run ch41.ThreeEnds                   # 세 대에서 도는 실험
python3 replicas/cluster.py kill 1     # 1번을 갑자기 죽이기
python3 replicas/cluster.py boot 1     # 원래 데이터로 되살리기
python3 replicas/cluster.py down       # 모두 끄고 지우기
```

| 앞에 붙이면 | 어떤 클러스터가 되나 | 쓰는 곳 |
|---|---|---|
| `ROLES=split` | 브로커 셋과 컨트롤러 셋을 따로 켜요 | 40장, 42장, 43장 |
| `ALONE=1` | 컨트롤러 한 대로 시작해요. 하나씩 늘려 봐요 | 40장 |
| `STATIC=1` | 컨트롤러 명단을 설정 파일에 고정해요(옛 방식) | 43장 |
| `RACKS='방A 방A 방B'` | 브로커가 놓인 방을 알려 줘요 | 43장 |

`secure/start.sh`는 암호화, 로그인, 권한이 모두 켜진 브로커를 켜요. 끌 때는 `single/stop.sh`예요. `mirror/start.sh`는 두 번째 클러스터와 MirrorMaker 2를 켜요. 끌 때는 `mirror/stop.sh`를 먼저 해요.

## 도커가 필요한 것 ^lab-docker

먼저 `./single/start.sh`로 브로커를 켜 두고, 필요한 것만 더해요.

| 켜기 | 무엇이 켜지나 | 끄기 |
|---|---|---|
| `./db/start.sh` | PostgreSQL 17. 데이터는 메모리에만 있어요 | `./db/stop.sh` |
| `./connect/start.sh` | Kafka Connect 일꾼 하나(도커가 아니라 자바예요). `two`를 붙이면 하나 더 | `./connect/stop.sh` |
| `./registry/start.sh` | 스키마 레지스트리 | `./registry/stop.sh` |
| `./db/redis.sh start` | 51장에서 견줄 Redis | `./db/redis.sh stop` |

켠 뒤에는 `source single/env.sh`를 한 번 더 해야 새 주소가 보여요.

> [!warning] Mac과 Windows의 도커에서는
> `registry/start.sh`는 `--network host`를 써요. 컨테이너가 내 컴퓨터의 `127.0.0.1`에 있는 브로커를 그대로 보게 하려는 것인데, 리눅스에서만 확인했어요. Docker Desktop은 이 기능을 설정에서 따로 켜야 해요. 안 되면 35장의 레지스트리 실험은 기록으로 읽으세요.

## 스프링 실험 ^lab-spring

```bash
./single/start.sh && ./db/start.sh
./spring/run ch28.FirstApp           # 스프링 실험 하나
./spring/test-matrix                 # 31장의 표. 버그 다섯 × 시험 여섯
```

`spring-probe/`는 어느 폴더에 복사해도 혼자 도는 가장 작은 프로젝트예요. `(cd spring-probe && ./gradlew test)`로 돌려요.

## 통합 프로젝트 ^lab-capstone

```bash
(cd capstone && ./gradlew bootJar)              # 처음 한 번
python3 capstone/pebble.py up                   # 브로커 셋, DB, 서비스 일곱
python3 capstone/pebble.py trace A R1           # 반납 한 건의 자취
python3 capstone/pebble.py kill rewards         # 보상 서비스를 갑자기 죽이기
python3 capstone/pebble.py reconcile            # 원본과 맞춰 보기
python3 capstone/pebble.py down                 # 모두 끄고 지우기

python3 capstone/scenario.py walk               # 49장을 처음부터 끝까지
python3 capstone/scenario.py cuts               # 50장의 다섯 고장
python3 capstone/scenario.py away               # 보상 서비스만 DB를 40초 잃기
```

`scenario.py`는 켜고 끄는 것까지 스스로 해요. 여러분의 환경에 띄우려면 `capstone/env.example`의 값을 바꿔요. 설계 이야기는 [[KF-13부_돌멩이_서비스_통합_프로젝트#^kf-49|49장]]에 있어요.

## 폴더마다 하는 일 ^lab-map

| 폴더 | 무엇이 들었나 | 쓰는 부 |
|---|---|---|
| `single`, `replicas` | 브로커 한 대, 세 대를 켜고 끄는 도구 | 모든 부 |
| `cli` | 본문에서 친 명령의 대본. `python3 cli/play.py 대본`으로 돌려요 | 1, 2, 5, 6, 9, 11, 12부 |
| `first` | 파일 하나로 끝나는 기준 코드 넷과, 기본값을 뽑는 `Defaults.java` | 1, 4, 6, 10부 |
| `java` | 자바 실험. 클래스 하나가 실험 하나예요. `ch04` 폴더가 4장이에요 | 모든 부 |
| `java/…/lab` | 실험이 함께 쓰는 도구. `Lab`, `Crew`(소비자 여럿), `Proxy`(중계기), `Rewards`(지급 판정) | 읽기부터 |
| `spring`, `spring-probe` | 자바와 코틀린의 스프링 실험, 가장 작은 프로젝트 | 8, 9, 12부 |
| `db`, `connect`, `registry`, `secure`, `mirror`, `docker` | 곁에 켜는 것들과 SQL | 1, 7~13부 |
| `capstone` | 통합 프로젝트 | 13부 |
| `verify` | 시나리오 42개의 기대값과 판정 | 모든 부 |
| `기록` | 책에 실은 실행 결과의 원본 | 읽기만 해요 |

## 과제를 풀 때 ^lab-task

장마다의 "직접 바꿔 볼 과제"는 그 클래스의 한 줄을 고치고 다시 `./run` 하면 돼요. 고치기 전에 결과를 먼저 적어 보고, 끝나면 되돌려요. 답은 [[KF_연습문제_해설|해설]]의 "본문 과제의 답"에 있고, 그것도 실제로 바꿔 돌린 결과예요.

## 책의 결과를 다시 만들어요 ^lab-record

본문의 실행 결과는 손으로 적지 않았어요. `record.sh`가 남긴 `기록/`을 도구가 옮겨 왔어요.

```bash
OUT=/tmp/다시 ./record.sh 1                      # 1부만, 책의 기록은 두고
OUT=/tmp/다시 ONLY="java/TwoGroups" ./record.sh 2    # 하나만
python3 verify/verify.py                        # 42개 판정
python3 verify/verify.py C03                    # 하나만
```

`OUT`을 빼면 책의 기록을 덮어써요. `verify.py`는 새로 실행하지 않고 `기록/`에서 기대값을 찾아요. 기대를 정한 근거는 [[KF_검증_기록과_참고자료|검증 기록]]의 같은 번호에 있어요.

13장의 다른 언어 클라이언트 실험만은 파이썬 라이브러리가 더 필요해요. `confluent-kafka` 2.6.1을 깐 파이썬을 `RDK_PY`에 적어요. 없으면 건너뛰어요.

책을 다 쓴 뒤 `_실습`을 빈 폴더에 복사해 1부부터 13부까지 다시 돌렸어요. CPU 4개, 메모리 15GB인 리눅스에서 **67분** 걸렸어요. 라이브러리와 도커 이미지는 미리 받아 둔 상태예요.

| 부 | 걸린 시간 | 부 | 걸린 시간 | 부 | 걸린 시간 |
|---|---|---|---|---|---|
| 1부 | 1분 38초 | 6부 | 55초 | 11부 | 14분 3초 |
| 2부 | 1분 34초 | 7부 | 1분 19초 | 12부 | 11분 47초 |
| 3부 | 3분 23초 | 8부 | 5분 39초 | 13부 | 12분 56초 |
| 4부 | 1분 10초 | 9부 | 4분 11초 | | |
| 5부 | 2분 4초 | 10부 | 6분 17초 | | |

여러분의 결과는 책과 똑같지 않아요. 걸린 시간, 초당 건수, 토픽 이름 뒤의 번호, 어느 브로커가 리더인지는 돌릴 때마다 달라요. **같아야 하는 것은 판정과 건수의 관계**예요. 몇 번 지급했나, 빠진 것이 있나, 거절됐나 같은 것이요.

## 다 배운 뒤 지워요 ^lab-clean

끄는 명령(`stop.sh`, `down`)은 프로그램을 멈추고 데이터가 든 임시 폴더까지 지워요. 받아 둔 것만 남아요.

| 남는 것 | 어디에 | 지우려면 |
|---|---|---|
| 배포본, 플러그인, 빌드 결과 | `_실습` 안 | 폴더를 지워요 |
| Gradle이 받은 라이브러리 | `~/.gradle` | 다른 자바 프로젝트도 함께 써요. 그대로 둬도 돼요 |
| 빌드를 돕는 자바 프로그램 | 메모리 | `(cd java && ./gradlew --stop)`. 두면 3시간쯤 뒤 스스로 꺼져요 |
| 도커 이미지 | `docker images` | `docker rmi postgres:17`처럼 이름으로. 다른 곳에서 안 쓰는 것만 |

## 버전 ^lab-versions

| 무엇 | 버전 | 어디에 |
|---|---|---|
| Kafka 브로커, 클라이언트, Streams, Connect | 4.2.2 (Scala 2.13) | `setup.sh`, `java`, `spring` |
| Kafka (올리는 실험의 출발점) | 3.8.1 | `setup.sh upgrade` |
| Java, Gradle | 21, 8.14.3 | 직접 설치, `./gradlew` |
| Spring Boot, Spring for Apache Kafka | 4.1.3, 4.1.3 | `spring`, `capstone` |
| Kotlin, coroutines | 2.3.21, 1.10.2 | 위와 같음 |
| PostgreSQL, JDBC 드라이버, HikariCP | 17, 42.7.15, 7.0.2 | `postgres:17` |
| SQLite JDBC | 3.53.4.0 | 5부, 6부의 원장 |
| Debezium | 3.8.0.Final | `connect/setup.sh` |
| Avro, Protobuf, 스키마 레지스트리 | 1.12.2, 4.37.1, Confluent 8.1.0과 Apicurio 3.1.0 | 35장 |
| Redis, Lettuce | 8.2.13, 7.5.2.RELEASE | 51장에서 견줄 때만 |
| JUnit, Testcontainers | 6.0.3, 2.0.5 | 31장, `capstone` |

버전마다 달라진 설정은 [[KF_버전별_설정표|버전별 설정표]]에 모았어요.

## 막혔을 때 ^lab-trouble

| 보이는 것 | 까닭 | 할 일 |
|---|---|---|
| `켜진 실습 브로커가 없어요` | 안 켰거나, 다른 `KF_NAME`으로 켰어요 | `./single/start.sh`. 이름을 붙여 켰다면 같은 이름을 붙여요 |
| `먼저 ./setup.sh를 실행해요` | 배포본이 `.runtime/`에 없어요 | `./setup.sh` |
| `Java 21이 필요해요` | 다른 자바가 먼저 잡혀요 | `JAVA_HOME`과 `PATH`를 21로 |
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 도커를 켜고 `docker info` |
| 한글이 `???`이거나 파일을 못 찾아요 | 리눅스의 언어 설정이 비어 있어요 | `export LC_ALL=C.UTF-8` |
| `Permission denied` | 옮기며 실행 권한이 빠졌어요 | `find . -name '*.sh' -exec chmod +x {} +` 뒤에 `chmod +x run spring/run spring/test-matrix */gradlew` |
| `status code 429` | 라이브러리 저장소가 요청이 많다고 거절했어요 | 조금 뒤에 다시. 직접 내려받는 두 곳은 앞에 `MAVEN=다른_저장소_주소`를 붙일 수 있어요(`./connect/setup.sh`, 43장의 `./replicas/old-clients.sh`) |
| 실험을 도중에 끊어 무언가 남았어요 | 끄는 줄까지 못 갔어요 | `ls .runtime/*.env`에 남은 이름으로 `KF_NAME=이름 ./single/stop.sh`, 컨테이너는 `docker ps`에서 `kf-`로 시작하는 것만 |

> [!tip] Windows에서는
> 스크립트가 모두 bash라 **WSL**(Windows 안의 리눅스)에서 여는 것이 편해요. 이 책의 실습은 리눅스(x86_64)에서만 돌려 봤어요.
