---
tags: [database, spring]
---
# Redis 실습 안내 ^lab-top

**받은 실습을 어디서부터 어떻게 돌리면 될까요? 처음에는 도커 한 줄로 Redis를 켜고 명령을 직접 쳐요. 자바가 나오는 장부터는 `./run`에 이름을 붙여 하나씩 돌리면 돼요.**

```mermaid
flowchart LR
    A["도커<br/>명령을 치는 모든 장"] --> B["+ JDK 21<br/>자바 실험"]
    B --> C["+ 이미지 둘 더<br/>MySQL, Kafka 비교"]
```

- **팀의 Redis에 대고 하지 마세요.** 이 책의 실험은 켜고, 채우고, 죽여요. 스크립트는 늘 새 컨테이너를 켜고 끝나면 지워요.
- 숫자는 컴퓨터마다 달라요. **어느 쪽이 더 큰지**를 봐요.
- `_실습` 폴더는 통째로 두세요. 폴더끼리 코드를 나눠 써요.

## 명령만 쳐 볼 때 ^lab-cli

**도커로** (가장 쉬워요)

```bash
LAB=$(docker run -d --rm --network none redis:8.2.13 \
      redis-server --save "" --appendonly no)
docker exec -it "$LAB" redis-cli
docker stop "$LAB"                     # 이 창에서 만든 것만 지워요
```

`LAB`은 이 터미널에서만 기억해요. 창을 닫았다면 `docker ps`에서 `redis:8.2.13`을 찾아 번호로 멈춰요. 내가 켠 것인지 꼭 확인해요.

**설치한 Redis로** (도커가 없을 때)

```bash
redis-server --version                 # 8.2가 아니면 결과가 다를 수 있어요
redis-server --port 6399 --bind 127.0.0.1 --save "" --appendonly no
# 다른 창에서
redis-cli -p 6399
redis-cli -p 6399 SHUTDOWN NOSAVE      # 끝낼 때
```

6399는 이미 쓰는 6379와 섞이지 않게 고른 번호예요.

본문의 블록은 이렇게 읽어요.

| 블록의 모양 | 치는 곳 |
|---|---|
| `bash` | 내 컴퓨터의 터미널 |
| `>`로 시작하는 줄 | `redis-cli` 안 |
| `A>`, `B>` | 서로 다른 창에서 켠 `redis-cli` 둘 |
| `P>`, `R>`, `N1>` | 주 노드, 복제본, 클러스터의 노드. 켜는 것은 스크립트가 해요 |

## 폴더마다 하는 일이 달라요 ^lab-map

| 폴더 | 무엇이 들었나 | 쓰는 부 | 처음 칠 명령 (`_실습`에서) |
|---|---|---|---|
| `standalone/cli` | 본문에서 친 명령의 대본 | 모든 부 | `python3 standalone/play.py standalone/cli/00-first.redis` |
| `standalone/scripts` | Lua 스크립트. `guard.lua`, `quota.lua`, `release.lua` 등 | 4~6부 | 읽기부터 |
| `app/probe` | 자바 실험. 클래스 하나가 실험 하나 | 8, 12부 말고 모두 | `./run probe ch01.CostOfHit` |
| `app/spring` | Spring과 Kotlin 실험 | 8, 9, 12부 | `./run spring ch28.FourShapes` |
| `app/service` | 자전거 서비스 완성본 | 12부 | `app/service/demo.sh` |
| `app/shared` | 위 셋이 함께 쓰는 코드 | | |
| `events` | Streams 소비자와 지급 원장, Kafka 비교 | 7부 | `./run events events.Takeover` |
| `operations` | 저장, 복제, Sentinel, 클러스터, 권한, 장애 연습 | 9~11부, 매뉴얼 | `python3 operations/p32_restart.py` |
| `verify` | 시나리오 36개를 따로 판정하는 코드 | 모든 부 | `python3 verify/verify.py A01` |
| `기록` | 책에 실은 실행 결과의 원본 | 모든 부 | 읽기만 해요 |

## 자바 실험 하나를 돌려요 ^lab-run

```bash
cd _실습
./run probe ch17.LateFill             # 빌드하고, 컨테이너를 켜고, 돌리고, 지워요
RUN_BUILT=1 ./run probe ch17.LateFill # 이미 빌드했으면 바로 돌려요
```

처음에는 라이브러리를 내려받느라 몇 분 걸려요. Gradle은 `./gradlew`가 알아서 받아요. 실험은 스스로 Redis와 MySQL을 켜요. 포트는 비어 있는 것을 골라 `127.0.0.1`에만 열어요.

"직접 바꿔 볼 과제"는 그 클래스의 숫자를 고치고 다시 `./run` 하면 돼요. 끝나면 `git checkout`이나 되돌리기로 원래대로 둬요.

> [!note]- 더 깊이: MySQL 컨테이너는 하나를 계속 써요
> MySQL은 켜는 데 10초쯤 걸려서 `redis-atoz-mysql`이라는 컨테이너 하나를 켜 두고 실험마다 데이터베이스를 새로 만들어요. 내 컴퓨터(`127.0.0.1`)에서만 열리는 연습용이라 비밀값은 `lab`이에요. 운영에서는 이렇게 하지 않아요. 다 쓰면 `docker rm -f redis-atoz-mysql`로 지워요. 이 이름은 이 책의 실습만 써요.

## 서비스를 통째로 켜요 ^lab-service

```bash
./gradlew -q -p app/service classpath
app/service/demo.sh       # 켜고, 묻고, Redis를 끄고, 다시 묻고, 모두 내려요
app/service/test.sh       # 진짜 MySQL과 Redis로 다섯 가지 약속을 시험해요
```

켜 두고 직접 묻는 방법은 `app/service/README.md`에 있어요. 설계 이야기는 [[RD-12부_공공자전거_서비스_통합_설계#^rd-44|44장]]부터예요.

## 결과가 맞는지 따로 판정해요 ^lab-verify

실험이 "성공"이라고 말하는 것과, 기대와 같은지는 달라요. `verify.py`는 실험을 새로 돌리고 **자기에게 적힌 기대**와 견줘요.

```bash
python3 verify/verify.py C04          # 하나를 새로 돌려서 판정
python3 verify/verify.py --saved all  # 돌리지 않고, 있는 기록만 판정
python3 verify/verify.py --list       # 36개의 이름
```

`C04` 하나를 돌리면 이렇게 나와요.

```text out=verify/C04
C04 · 기한이 끝난 작업자의 해제
   통과  남의 임대는 0, 내 것은 1
   통과  확인과 삭제가 떨어지면 남의 것을 지움

1개 가운데 1개 통과
```

어떤 근거로 기대를 정했는지는 [[RD_검증_기록과_참고자료|검증 기록]]의 같은 번호에 있어요.

## 책의 결과를 다시 만들어요 ^lab-record

본문의 실행 결과는 손으로 적지 않았어요. `record.sh`가 남긴 `기록/`을 옮겨 왔어요.

```bash
./record.sh 1                          # 1부만
ONLY="cli/00-first" ./record.sh 1      # 하나만
OUT=/tmp/다시 ./record.sh 1            # 책의 기록은 두고 다른 폴더에
```

이 책을 쓴 컴퓨터(리눅스, CPU 4개, 메모리 16GB)에서 부마다 걸린 시간이에요. 이미지와 라이브러리를 받는 시간은 빠져 있어요.

| 부 | 시간 | 부 | 시간 | 부 | 시간 |
|---|---|---|---|---|---|
| 1부 | 42초 | 5부 | 1분 12초 | 9부 | 5분 19초 |
| 2부 | 30초 | 6부 | 1분 24초 | 10부 | 5분 35초 |
| 3부 | 1분 | 7부 | 3분 31초 | 11부 | 6분 32초 |
| 4부 | 37초 | 8부 | 2분 56초 | 12부 | 7분 27초 |

매뉴얼과 명령어 사전의 기록은 `./record.sh v`로 1분 52초예요. 모두 이어 돌리면 38분 37초, 40분쯤 걸려요.

## 버전 ^lab-versions

| 무엇 | 버전 | 어디에 |
|---|---|---|
| Redis | 8.2.13 (RESP2, 논리 DB 0) | `redis:8.2.13` |
| MySQL | 8.4.13 | `mysql:8.4.13` |
| Kafka (비교 하나) | 4.1.1 | `apache/kafka:4.1.1` |
| 옛 Redis (파일 호환 비교 하나) | 7.2.11 | `redis:7.2.11` |
| Java, Gradle | 21, 8.14.3 | 직접 설치, `./gradlew` |
| Spring Boot, Spring Data Redis, Lettuce | 4.1.3, 4.1.3, 7.5.2.RELEASE | `app/spring`, `app/service` |
| Kotlin, Caffeine, HikariCP, Testcontainers | 2.3.21, 3.2.4, 7.0.2, 2.0.5 | 위와 같음 |

이미지 크기는 Redis 204MB, MySQL 1.1GB, Kafka 667MB예요. 이 책을 쓴 컴퓨터의 `docker images` 값이에요. `app/service/test.sh`는 정리를 돕는 `testcontainers/ryuk`(5MB)도 받아요.

> [!note]- 더 깊이: 다른 버전을 쓴다면
> 먼저 `INFO server`의 `redis_version`을 봐요. 명령이 생긴 버전은 [[RD_명령어_사전|명령어 사전]]에 있어요. 8.2는 2030년 9월까지 고쳐 주는 버전이에요. 2026년 12월에 읽은 공식 문서의 표가 근거예요.

## 막혔을 때 ^lab-trouble

| 보이는 것 | 까닭 | 할 일 |
|---|---|---|
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 도커를 켜고 `docker info` |
| `source file not found`, 글자가 `???` | 리눅스의 언어 설정이 비어 한글 폴더를 못 열어요 | `export LC_ALL=C.UTF-8` |
| `Permission denied: ./run` | 옮기며 실행 권한이 빠졌어요 | `chmod +x run record.sh gradlew app/service/*.sh events/kafka.sh app/roundtrip/run.sh` |
| `status code 429` | 라이브러리 저장소가 요청이 많다고 거절했어요 | 조금 뒤에 다시 |
| `Address already in use` | 6399나 고른 포트를 누가 써요 | 다른 번호로 바꿔요 |
| 컨테이너가 남아 있어요 | 실험을 도중에 끊었어요 | `docker ps`에서 내가 켠 것인지 보고 `docker stop 번호` |

> [!tip] Windows에서는
> 도커 명령은 똑같이 쳐요. `./run`과 `./record.sh`는 bash 스크립트라 **WSL**(Windows 안의 리눅스)에서 여는 것이 편해요. 이 책의 실습은 리눅스에서만 돌려 봤어요.
