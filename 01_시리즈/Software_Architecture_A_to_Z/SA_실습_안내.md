---
tags: [java, spring, database]
---
# 소프트웨어 아키텍처 실습 안내 ^guide-top

[[SA_학습_로드맵|학습 로드맵]] · 결과를 견줄 곳: [[SA_실습_과제와_기록|실습 과제와 기록]]

> [!abstract] 읽기만 하지 말고 한 번은 직접 깨 보세요
> 이 책의 실행 결과는 모두 `_실습` 폴더에서 나왔어요. **켜고, 돌리고, 지우는** 명령이 하나씩이라 부담 없이 해 볼 수 있어요. 모두 내 컴퓨터(`127.0.0.1`) 안에서만 돌고, 지어낸 자료만 써요.

![[sa-a2_작은_것부터_돌려요.svg]]

## 1분 만에 첫 실험 ^guide-first

자바 21만 있으면 돼요. 켜 둘 것도, 끝나고 지울 것도 없어요.

```bash
cd _실습
java lab09/quick/FirstChange.java
```

```text out=scripts/lab09-first lines=1-2
late R1: processed=300 returned=200
at cutoff R2: published=300 alternative=350
```

첫 줄은 "자정 직전에 돌려준 자전거를 1분 뒤에 처리하면, 처리한 때로 계산하면 300점, 돌려준 때로 계산하면 200점"이라는 뜻이에요. 무슨 말인지 몰라도 괜찮아요. [[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-00|00장]]이 이 줄에서 시작해요.

## 무엇이 필요해요 ^guide-need

| 준비물 | 확인하는 명령 | 이렇게 나오면 됐어요 | 없으면 못 하는 것 |
|---|---|---|---|
| Java 21 (JDK) | `java -version` | `21.0.…` | 거의 전부 |
| Maven 3.9 | `mvn -version` | `Apache Maven 3.9.…` | 첫 실험 말고 전부 |
| Docker | `docker ps` | 오류 없이 표의 머리글만 | PostgreSQL이 드는 실험 |
| Python 3.12 | `python3 --version` | `Python 3.12.…` | 모델, 인수 시험, 시연 |
| 메모리 4GB, 디스크 3GB | | | 두 프로세스와 DB를 함께 켜는 실험 |

- 윈도우는 WSL2의 리눅스 안에서 돌리세요. 대본이 `bash`로 쓰였어요. 윈도우와 Mac에서는 **아직 돌려 보지 못했어요.**
- 처음 한 번은 도커 이미지와 라이브러리를 내려받느라 몇 분 더 걸려요. 그 뒤로는 인터넷이 없어도 돼요.
- Python은 3.12와 3.13에서 돌려 봤어요. 계약 검사(`28-contracts`)만 `pip install -r contracts/requirements.txt`가 더 필요해요.

## 과제 하나를 통째로 ^guide-one

`lab`에 번호를 주면 **켜고, 돌리고, 지우는 것까지** 해 줘요.

```bash
./lab          # 60개의 목록
./lab E03      # 번호만 새로 온 같은 반납 받기
```

돌리기 전에 [[SA_실습_과제와_기록#^e03|카드 E03]]의 "예상"까지만 읽고 답을 적어 보세요. 돌린 다음 "실제 관찰"과 견줘요. 걸린 시간은 컴퓨터마다 달라요. **점수, 줄 수, 실패한 시험의 이름**은 같아야 해요.

| 묶음 | 무엇을 봐요 | 먼저 해 볼 것 |
|---|---|---|
| A | 같은 숫자, 다른 물음 | `./lab A03` 자정의 1밀리초 전과 정각 |
| B | 업무의 말과 경계 | `./lab B05` 번호는 같고 자전거는 다른 |
| C | 모듈의 공개된 것과 속 | `./lab C05` 엔티티를 그대로 내보냈을 때 |
| D | 한 번에 저장하는 범위 | `./lab D06` 커밋 사이에서 죽이기 |
| E | 한 번만 지급하기 | `./lab E03` 번호만 새로 온 같은 반납 |
| F | 흐름 전체와 DB의 차이 | `./lab F06` H2에서는 됐는데 |
| G | 구조 검사를 어겨 보기 | `./lab G06` 검사가 못 보는 것 |
| H | 표와 지역의 권한 | `./lab H06` 행 정책의 구멍 |
| I | 화면용 표 만들기 | `./lab I04` 열두 가지 차례 |
| J | 보상을 떼고 되돌리기 | `./lab J06` 넘겼다가 되돌리기 |

`H02`부터 `H05`까지는 도커 대신 컴퓨터에 깔린 PostgreSQL 17을 직접 켜요. 두 계정을 만들고 권한을 시험하기 때문이에요. 깔린 곳을 못 찾으면 `PG_BIN=/깔린/곳/bin ./lab H02`처럼 알려 주세요.

## 통합 프로젝트를 켜서 눌러 봐요 ^guide-play

모듈로 나눈 판(V2)을 켜 두고 손으로 빌려 볼 수 있어요. DB를 안 켰으면 임시 폴더의 H2에 저장해서 **도커 없이도** 돼요.

```bash
cd capstone && mvn -q process-classes
python3 play.py
```

켜지면 칠 명령을 포트까지 채워서 보여 줘요. 다른 터미널에서 위에서부터 하나씩 쳐 보세요. 그대로 쳐 본 결과예요.

```text out=scripts/63-play part=2-6
[B17 빌리기]
{"rental":"R1", "command":"C1", "bike":"B17", "status":"UNLOCKING",
"asOf":"2026-03-31T14:00:00Z"}

[자물쇠가 "열렸어요"라고 말하기(가짜 장치)]
{"status":"RIDING"}

[반납하기]
{"rental":"R1", "command":"C1", "bike":"B17", "status":"RETURNED",
"asOf":"2026-03-31T14:00:00Z", "returnedAt":"2026-03-31T14:00:10Z",
"reward":{"status":"PENDING"}}

[어떻게 됐나]
{"rental":"R1", "command":"C1", "bike":"B17", "status":"RETURNED",
"asOf":"2026-03-31T14:00:00Z", "returnedAt":"2026-03-31T14:00:10Z",
"reward":{"status":"PAID", "points":200, "policy":"v1"}}

[내 포인트]
{"status":"OK", "balance":1200, "items":[{"rental":"OPEN-U1",
"purpose":"OPENING", "policy":"-", "points":1000},{"rental":"R1",
"purpose":"RETURN", "policy":"v1", "points":200}]}
```

끝낼 때는 켠 터미널에서 `Enter`예요. 앱이 꺼지고 임시 자료도 지워져요.

**이런 것도 해 보세요**

| 해 볼 것 | 보게 될 것 | 까닭 |
|---|---|---|
| 같은 `K1`으로 한 번 더 빌리기 | 대여 번호가 똑같아요 | [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-35\|35장]] |
| `K1`으로 다른 자전거를 | 409 `KEY_REUSED` | [[SA-4부_전술적_DDD와_일관성_경계#^sa-12\|12장]] |
| 반납한 대여를 다른 시각으로 또 반납 | 409 `RETURN_CONFLICT` | [[SA-4부_전술적_DDD와_일관성_경계#^sa-14\|14장]] |
| `lab-A-U2`로 R1을 조회 | 404. 있다는 것도 안 알려 줘요 | [[SA-13부_아키텍처_검증과_운영_증거#^sa-50\|50장]] |
| 장치의 결과를 안 보내고 시계를 1분 옮긴 뒤 조회 | `UNKNOWN` | [[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-45\|45장]] |

앱의 시계는 멈춰 있어요. 이렇게 옮겨요. `주소`는 `play.py`가 보여 준 것으로 바꾸세요.

```bash
curl -s 주소/lab/clock -H 'Content-Type: application/json' \
  -d '{"now":"2026-03-31T14:01:00Z"}'
```

### 코드는 어디를 보나요

`capstone/v2/src/main/java/ride/` 아래예요.

| 궁금한 것 | 파일 |
|---|---|
| 상태가 갈 수 있는 길 | `rental/domain/Rental.java` |
| 자전거 확보와 요청 번호 | `rental/application/RideDesk.java` |
| 보낼 일을 꺼내 전하기 | `delivery/Relay.java` |
| 얼마를 줄지 | `rewards/domain/ReturnPolicy.java` |
| 한 번만 주기 | `rewards/application/PostReward.java` |
| 거절을 어떻게 말하나 | `web/Refusals.java` |
| 표와 유일 제약 | `src/main/resources/*.sql` |
| 구조 검사 | `src/test/java/proof/ArchitectureTest.java` |

첫 판은 `capstone/v1/`, 보상을 뗀 판은 `capstone/v3-app/`과 `capstone/v3-reward/`, 요구 변경 셋은 `capstone/changes/`에 **바뀐 파일만** 있어요.

### 시험을 돌려요

```bash
cd _실습
./run scripts/60-tests                 # 세 판의 JUnit 시험 28건
./box up pg                            # 여기부터는 PostgreSQL에 저장해요
./run scripts/60-accept                # 같은 인수 시험을 세 판에
./run scripts/61-accept                # 요구 변경을 넣은 사본에
./run scripts/62-migrate               # 지급하는 쪽을 옮겼다가 되돌리기
./box down
```

`./box up pg`를 안 하면 인수 시험도 H2 파일에 저장해요. 잠금과 `kill -9` 뒤의 회복은 **진짜 PostgreSQL에서** 봐야 뜻이 있어요.

## 본문의 코드를 하나만 ^guide-run

본문의 출처 줄에 적힌 이름을 그대로 넣으면 돼요.

```bash
./run ch27.TwoThreads        # 자바. java/TwoThreads라고 써도 같아요
./run scripts/01-spread      # 여러 프로그램을 엮은 대본
./run models/40_evidence     # 계산
./box up pg; ./box psql      # 켜진 DB에 직접 SQL
./box down                   # 모두 끄고 자료까지 지우기
```

| 폴더 | 들어 있는 것 |
|---|---|
| `lab09/` | 처음부터 끝까지 쓰는 기준 파일 27개. **고치지 않아요** |
| `java/` | 장마다 하나씩인 작은 실험. `ch27/`처럼 장 번호로 나뉘어 있어요 |
| `scripts/`, `models/`, `sql/` | 대본, 계산, SQL |
| `capstone/` | 통합 프로젝트 |
| `contracts/`, `grpc/` | OpenAPI, AsyncAPI, JSON 스키마, 보기 문서 |
| `multi-maven/`, `multi-gradle/` | 모듈을 빌드로 나눈 두 보기 |
| `teamlib/`, `shared-lab/`, `legacy/` | 공용 라이브러리와 오래된 코드의 보기 |
| `기록/` | 이 책에 실은 결과의 원본 |

모든 결과를 처음부터 다시 만들려면 `./record.sh`예요. 부 번호를 주면 그 부만 해요(`./record.sh 9`). 기준 코드만은 `./record.sh 0`이에요.

## 안 될 때 ^guide-fix

| 이런 말이 나오면 | 까닭 | 이렇게 |
|---|---|---|
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 도커를 켜고 `docker ps`부터 |
| `PG_URL이 없어요` | DB를 안 켰어요 | `./box up pg` |
| `Unsupported class file major version`, `release version 21 not supported` | Java 21이 아니에요 | `java -version`, `JAVA_HOME` |
| 라이브러리를 받다가 `429`, `403` | 저장소가 잠깐 막았어요 | 몇 분 뒤 다시. 회사 망이면 `~/.m2/settings.xml`에 사내 저장소를 |
| `Malformed input or input contains unmappable characters` | 한글 폴더 이름을 못 읽어요 | `export LC_ALL=C.UTF-8` (Mac은 `en_US.UTF-8`) |
| `cannot be run as root` | PostgreSQL은 `root`로 안 켜져요 | 보통 계정으로 돌려요. `root`뿐인 컨테이너라면 앞에 `LAB_USER=계정`을 붙여요 |
| `Port already in use` | 켜 둔 앱이 남아 있어요 | 이 책의 앱은 빈 포트를 골라요. 다른 프로그램인지 확인해요 |
| 책과 시간이 많이 달라요 | 컴퓨터가 달라요 | 비율과 순서를 보세요 |
| 책과 **점수나 줄 수**가 달라요 | 이건 이상해요 | `./box down` 뒤 다시. 그래도 다르면 무엇을 고쳤는지 찾아볼 만해요 |

## 깨끗이 지우기 ^guide-clean

```bash
./box down; BOX=lab ./box down               # 켜 둔 DB와 자료
docker ps --filter label=sa-lab              # 남은 것이 없는지 확인
rm -rf .runtime; find . -name target -prune -exec rm -rf {} +   # 만든 파일
```

이 실습이 켠 컨테이너에는 모두 `sa-lab`이라는 표가 붙어 있어요. 여러분의 다른 컨테이너는 건드리지 않아요.

> [!warning] 하지 않는 것
> 이 대본들을 운영 DB나 진짜 장치에 이어 붙이지 마세요. 표를 지우고 새로 만들고, 프로그램을 일부러 죽여요. 비밀번호 없는 DB는 `127.0.0.1`에만 열려 있어서 괜찮은 거예요. 통합 프로젝트의 로그인(`lab-A-U1`)도 가짜라서 그대로 쓰면 누구나 남이 될 수 있어요.
