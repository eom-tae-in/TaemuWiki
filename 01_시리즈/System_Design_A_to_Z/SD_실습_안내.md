---
tags: [infra, java, spring]
---
# 시스템 설계 실습 안내 ^lab-top

[[SD_학습_로드맵|학습 로드맵]] · 결과를 견줄 곳: [[SD_검증_기록과_참고자료|검증 기록]]

> [!abstract] 읽기만 하지 말고 한 번은 직접 깨 보세요
> 이 책의 실행 결과는 모두 `_실습` 폴더에서 나왔어요. **켜고, 돌리고, 지우는** 명령이 하나씩이라 부담 없이 해 볼 수 있어요. 모두 내 컴퓨터(`127.0.0.1`) 안에서만 돌고, 지어낸 자료만 써요.

![[sd-a8_작은_것부터_돌려요.svg]]

## 1분 만에 첫 실습 ^lab-first

파이썬만 있으면 돼요. 켜 둘 것도, 끝나고 지울 것도 없어요.

```bash
cd _실습
python3 standalone/estimates.py
```

```text out=standalone/estimates
map daily=1800000 avg=20.83/s peak=3000/s
payload=36 MB/s db=[150, 600, 3000]/s
mean_busy=4.5 total_pods=12 steady_pods=10
events=2160000000 bytes replicated=6480000000 bytes
good=99.895% bad=105 budget=100 excess=5
```

첫 줄은 "하루 180만 번이 평균 초당 20.83번, 혼잡할 때는 3,000번"이라는 뜻이에요. 무슨 말인지 몰라도 괜찮아요. [[SD-2부_감으로_서버를_고르지_않는_법#^sd-04|04장]]이 이 줄을 하나씩 풀어 줘요.

## 무엇이 필요해요 ^lab-need

| 준비물 | 확인하는 명령 | 이렇게 나오면 됐어요 | 없으면 못 하는 것 |
|---|---|---|---|
| Python 3.12 | `python3 --version` | `Python 3.12.…` (3.10부터 될 거예요. 확인은 3.12에서만 했어요) | 계산과 모델 |
| Java 21 (JDK) | `java -version` | `21.0.…` | 자바와 코틀린 실험, 통합 프로젝트 |
| Docker | `docker ps` | 오류 없이 표의 머리글만 | DB, Redis, Kafka가 드는 실험 |
| 메모리 8GB, 디스크 10GB | | | Kafka와 앱을 함께 켜는 실험 |

- 윈도우는 WSL2의 리눅스 안에서 돌리세요. 대본이 `bash`로 쓰였어요. 윈도우와 Mac에서는 **아직 돌려 보지 못했어요.**
- 처음 한 번은 도커 이미지와 라이브러리를 내려받느라 몇 분 더 걸려요.

## 실습 하나를 통째로 ^lab-one

`lab`에 번호를 주면 **켜고, 돌리고, 지우는 것까지** 해 줘요.

```bash
./lab          # 48개의 목록
./lab B03      # 마지막 자전거를 스무 명이 누르는 실습
```

결과가 나오면 [[SD_검증_기록과_참고자료#^b03|카드 B03]]의 "기대와 근거", "관측값"과 견줘 보세요. 시간과 처리량은 컴퓨터마다 달라요. **성공한 사람 수, 상태, 규칙이 어긋난 건수**는 같아야 해요.

| 묶음 | 무엇을 봐요 | 먼저 해 볼 것 |
|---|---|---|
| A | 사용자 수를 서버와 연결의 수로 | `./lab A03` 풀이 5개일 때와 8개일 때 |
| B | 경쟁과 재시도 | `./lab B03` 마지막 자전거 |
| C | 열쇠 없는 자물쇠, 사라진 답 | `./lab C01` 명령은 갔는데 답이 없을 때 |
| D | 가까운 대여소와 옛 지도 | `./lab D04` 캐시의 키를 잃었을 때 |
| E | 반납 한 번, 보상 한 번 | `./lab E04` 번호가 다른 같은 보상 |
| F | 몰림, 거절, 재시도 폭풍 | `./lab F04` 세 층이 저마다 재시도 |
| G | 사고와 복구 | `./lab G03` 과거로 간 DB |
| H | 다른 서비스 여섯 가지 | `./lab H02` 마지막 좌석과 사라진 결제 답 |

`B05`, `G01`, `G02`는 도커 대신 컴퓨터에 깔린 PostgreSQL 17을 직접 켜요. `PG_BIN`(실행 파일 폴더)과 `PG_JAR`(드라이버 파일)를 알려 줘야 하고, `root`로는 안 켜져요. `D03`은 `redis-server`가 깔려 있어야 해요.

## 통합 프로젝트를 켜서 눌러 봐요 ^capstone

대여 서비스와 모의 자물쇠를 켜 두고 손으로 빌려 볼 수 있어요.

```bash
./play.sh      # V1. 앱 하나와 DB 하나
./play.sh 3    # V3. Redis와 Kafka까지
```

켜지면 칠 명령을 주소까지 채워서 보여 줘요. 다른 터미널에서 위에서부터 하나씩 쳐 보세요. 그대로 쳐 본 결과예요.

```text out=scripts/56-play
켜졌어요: V3
[지도 보기]
{"items":[{"station_id":"S1","name":"시청 앞","distance_m":265,"bikes":3,"obs

[빌리기]
HTTP/1.1 202 
Location: /v1/ride-intents/R1
{"ride_id":"R1","bike_id":"B17","decision":"HELD","status_url":"/v1/ride-intents

[어떻게 됐나]
{"ride_id":"R1","bike_id":"B17","state":"ACTIVE","state_since":"2026-12-24T19:38

[반납하기]
HTTP/1.1 202 
Location: /v1/ride-intents/R1

[자물쇠 잠그기]
200 APPLIED

[어떻게 됐나]
{"ride_id":"R1","bike_id":"B17","state":"RETURNED","state_since":"2026-12-24T19:

껐어요
남은 컨테이너 0개
```

끝낼 때는 켠 터미널에서 `Ctrl+C`예요. 앱, 자물쇠, DB가 모두 꺼지고 자료도 지워져요.

**이런 것도 해 보세요**

| 해 볼 것 | 보게 될 것 | 까닭 |
|---|---|---|
| 빌리기를 같은 키로 두 번 | 대여 번호가 똑같아요 | [[SD-3부_API와_업무_상태의_계약#^sd-09\|09장]] |
| 같은 키로 다른 자전거를 | 422 | [[SD-3부_API와_업무_상태의_계약#^sd-09\|09장]] |
| `lab-a-u2`로 같은 자전거를 | 409 | [[SD-5부_데이터를_저장하고_함께_바꾸는_법#^sd-17\|17장]] |
| 장치를 끊고 빌린 뒤 3초, 10초에 "어떻게 됐나" | `UNKNOWN`, 그다음 `REVIEW` | [[SD-9부_장치와_여러_서비스가_참여하는_업무#^sd-32\|32장]] |
| `lab-b-u1`으로 R1을 조회 | 404 | [[SD-12부_운영에서_무엇으로_증명할까#^sd-45\|45장]] |

### 코드는 어디를 보나요

| 궁금한 것 | 파일 (`capstone/src/main/` 아래) |
|---|---|
| 확보와 요청 키 | `java/modutta/rental/RentalService.java` |
| 상태가 갈 수 있는 길 | `java/modutta/rental/RideState.java` |
| 자물쇠에 명령 보내기 | `java/modutta/device/CommandSender.java` |
| 반납 사건 내보내기 | `java/modutta/events/Relay.java` |
| 보상 한 번만 주기 | `java/modutta/reward/RewardService.java` |
| 지도와 캐시 | `kotlin/modutta/map/` |
| 통계 | `kotlin/modutta/stats/StatsListener.kt` |
| 표와 유일 조건 | `resources/db/migration/` |
| 밖과의 약속 | `_실습/openapi.yaml` |

### 규칙 시험을 돌려요

업무 규칙 일곱 가지를 진짜 PostgreSQL에서 시험해요. DB의 주소(`PG_URL`)가 없으면 **조용히 건너뛰니** 꼭 이렇게 돌리세요.

```bash
./box up pg
./run scripts/56-rules       # 규칙마다 통과와 실패
./run scripts/56-remove      # 부품을 하나씩 빼고 무엇이 빨개지나. 3분쯤
./box down
```

## 본문의 코드를 하나만 ^lab-run

본문의 출처 줄에 적힌 이름을 그대로 넣으면 돼요.

```bash
./box up pg redis        # 켜기. pg redis kafka postgis s3 가운데 필요한 것만
./run java/LastBike      # 자바. ch17.LastBike라고 써도 같아요
./run scripts/27-map     # 여러 프로그램을 엮은 대본
./run models/60_sizes    # 계산
./box psql               # 켜진 DB에 직접 SQL
./box down               # 모두 끄고 자료까지 지우기
```

| 폴더 | 들어 있는 것 | DB가 필요한가요 |
|---|---|---|
| `java/` | 스프링 없는 자바와 코틀린 실험 | 파일 첫머리의 설명에 적혀 있어요 |
| `capstone/` | 통합 프로젝트(Spring Boot 4.1.3) | PostgreSQL. V2는 Redis, V3는 Kafka도 |
| `scripts/` | 켜고 부수고 견주는 대본 | 첫 줄의 "먼저 …"를 보세요 |
| `models/` | 계산과 모델 | 아니요 |
| `standalone/` | 이 책의 기준이 된 작은 코드 | 몇 개만 |
| `기록/` | 이 책에 실은 결과의 원본 | |

모든 결과를 처음부터 다시 만들려면 `./record.sh`예요. 부 번호를 주면 그 부만 해요(`./record.sh 5`).

## 안 될 때 ^lab-fix

| 이런 말이 나오면 | 까닭 | 이렇게 |
|---|---|---|
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 도커를 켜고 `docker ps`부터 |
| `준비되지 않았어요: …` | 이미지를 받는 중이거나 메모리가 모자라요 | `docker logs`로 보고, 다른 앱을 닫고 다시 |
| `Connection refused`, `.runtime/box.env` | DB를 안 켰어요 | `./box up pg` |
| `Unsupported class file major version` | Java 21이 아니에요 | `java -version`, `JAVA_HOME` |
| 라이브러리를 받다가 `429`, `403` | 저장소가 잠깐 막았어요 | 몇 분 뒤 다시. 회사 망이면 사내 저장소를 `~/.gradle/init.gradle`에 |
| `cannot be run as root` | PostgreSQL은 `root`로 안 켜져요 | 보통 계정으로 돌려요 |
| 규칙 시험이 0초 만에 "성공" | 시험을 건너뛴 거예요 | `PG_URL`이 있는지. 위의 명령대로 |
| 책과 시간이 많이 달라요 | 컴퓨터가 달라요 | 비율과 순서를 보세요. 큰 것이 여전히 큰가요? |
| 책과 **개수**가 달라요 | 이건 이상해요 | `./box down` 뒤 처음부터 다시. 그래도 다르면 무엇이 바뀌었는지 찾아볼 만해요 |

## 깨끗이 지우기 ^lab-clean

```bash
./box down; BOX=lab ./box down; BOX=play ./box down      # 켜 둔 DB와 자료
docker ps --filter label=sd-lab                          # 남은 것이 없는지 확인
rm -rf .runtime java/build capstone/build                # 만든 파일. 다시 만들어져요
```

이 실습이 켠 것에는 모두 `sd-lab`이라는 표가 붙어 있어요. 여러분의 다른 컨테이너는 건드리지 않아요.

> [!warning] 하지 않는 것
> 이 대본들을 운영 DB나 진짜 장치에 이어 붙이지 마세요. 표를 지우고 새로 만들고, 프로그램을 일부러 죽여요. 비밀번호 없는 DB는 `127.0.0.1`에만 열려 있어서 괜찮은 거예요.
