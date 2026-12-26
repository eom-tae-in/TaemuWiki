---
tags: [java, spring, security]
---
# 인증·인가 & 보안 실습 안내 ^guide-top

[[AS_학습_로드맵|학습 로드맵]] · 결과를 견줄 곳: [[AS_실습_과제와_기록|실습 과제와 기록]]

> [!abstract] 읽기만 하지 말고 한 번은 직접 거절당해 보세요
> 이 책의 실행 결과는 모두 `_실습` 폴더에서 나왔어요. **켜고, 돌리고, 지우는** 명령이 하나씩이라 부담 없이 해 볼 수 있어요. 모두 내 컴퓨터(`127.0.0.1`) 안에서만 돌고, 지어낸 자료만 써요.

![[as-a8_작은_것부터_돌려요.svg]]

- 비밀번호, 토큰, 키는 **켤 때마다 새로** 만들어요. 받아 적을 것도, 어디에 가입할 것도 없어요.
- 공격하는 쪽도 당하는 쪽도 내 컴퓨터에 있어요. **남의 사이트에 해 보면 안 돼요.**
- 끝나면 서버는 꺼지고 자료는 지워져요.

## 1분 만에 첫 실험 ^guide-first

파이썬만 있으면 돼요. 켜 둘 것도, 끝나고 지울 것도 없어요.

```bash
cd _실습
python3 lab10/quick.py
```

```text out=scripts/lab10-python lines=2-10
not signed in 401
own rental 200
no write scope 403
same region, other rider 404
other region, same id 404
local manager reads 200
manager requests return 404
owner requests return 204
membership removed 404
```

이 아홉 줄이 이 책의 전부예요. 왼쪽은 상황, 오른쪽은 답이에요. **로그인은 여덟 줄이 모두 됐는데** 200과 204는 셋뿐이에요. 까닭은 [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-00|00장]]에서 한 줄씩 풀어요.

## 무엇이 필요해요 ^guide-need

| 준비물 | 확인하는 명령 | 이렇게 나오면 됐어요 | 없으면 못 하는 것 |
|---|---|---|---|
| Python 3.12 | `python3 --version` | `Python 3.12.…` | 첫 실험, 계산, 통합 프로젝트 |
| Java 21 (JDK) | `java -version` | `21.0.…` | 거의 전부 |
| Maven 3.9 | `mvn -version` | `Apache Maven 3.9.…` | 자바 실험 전부 |
| Docker | `docker ps` | 오류 없이 표의 머리글만 | PostgreSQL, Redis, nginx가 드는 실험 |
| Node 22와 Playwright | `npm ls -g playwright` | `playwright@1.…` | 진짜 브라우저 실험(`browser/`) |
| 메모리 4GB, 디스크 3GB | | | 프로세스 넷을 함께 켜는 통합 프로젝트 |

- 브라우저는 `npm install -g playwright && npx playwright install chromium`으로 준비해요.
- 윈도우는 WSL2의 리눅스 안에서 돌리세요. 대본이 `bash`로 쓰였어요. 윈도우와 Mac에서는 **아직 돌려 보지 못했어요.**
- 처음 한 번은 라이브러리와 도커 이미지를 내려받느라 몇 분 더 걸려요. 그 뒤로는 인터넷이 없어도 돼요.
- nginx는 1.29를 써요. 2026-05-13에 **지원이 끝난 줄**이에요([[AS-16부_보안_운영과_장애_대응#^as-63|63장]]). 내 컴퓨터 안에서 잠깐 켜는 실습이라 그대로 뒀어요. 운영에는 지원되는 판을 고르세요.

## 과제 하나를 통째로 ^guide-one

`lab`에 번호를 주면 **켜고, 돌리고, 지우는 것까지** 해 줘요.

```bash
./lab          # 72개의 목록
./lab A03      # 같은 지역의 R1과 R2 견주기
```

돌리기 전에 [[AS_실습_과제와_기록#^a03|A03]] 카드의 "예상"까지만 읽고 답을 적어 보세요. 돌린 다음 "실제 관찰"과 견줘요. 걸린 시간과 만들어진 번호는 돌릴 때마다 달라요. **답의 번호, 바뀐 줄 수, 막힌 까닭**은 같아야 해요.

| 묶음 | 무엇을 봐요 | 먼저 해 볼 것 |
|---|---|---|
| A | 토큰을 배우기 전에 허락과 거절 | `./lab A04` 번호는 같고 지역이 다른 R1 |
| B | 회원, 본인확인, 외부 계정 | `./lab B05` 이미 남과 이어진 계정 |
| C | 스프링 프로젝트와 관찰할 자리 | `./lab C05` 어느 보안 문이 골라졌나 |
| D | 쿠키 로그인과 토큰 API의 경계 | `./lab D03` 같은 세션, CSRF 값만 다르게 |
| E | 코드와 PKCE로 두 토큰 받기 | `./lab E04` 두 토큰을 제자리에 |
| F | 토큰을 읽은 다음 확인할 것 | `./lab F02` 네 칸을 하나씩 바꾸기 |
| G | 범위와 지금의 권한을 함께 | `./lab G04` 토큰은 그대로, 소속만 끝 |
| H | 갱신과 로그아웃의 효과 | `./lab H03` 같은 토큰을 동시에 |
| I | 연결 중에 바뀌는 권한 | `./lab I03` 59초, 60초, 61초 |
| J | 브라우저와 서비스의 신뢰 | `./lab J03` 사람의 권한과 서비스의 권한 |
| K | 비밀값을 남기지 않는 조사 | `./lab K06` 키가 샌 날과 서버가 멈춘 날 |
| L | 통합 프로젝트 | `./lab L04` 전화를 잃어버린 날 |

"적어서 답하는 과제"(B01, E02)는 프로그램이 답을 대신하지 않아요. 종이에 적은 다음 카드와 견줘요.

## 통합 프로젝트 ^guide-capstone

인가 서버, 대여 서비스, 화면 서버, 가짜 바깥(자물쇠와 푸시와 소셜)이 **프로세스 넷**으로 떠요. 켤 때마다 작은 인증 기관을 만들어 네 서버가 진짜 HTTPS로 말해요.

```bash
./run cap/table      # 인수 시험 14가지. 20초쯤
./run cap/4          # 4번만
./run cap/L04        # 전화를 잃어버린 날을 처음부터. 45초쯤
./run cap/browser    # 진짜 크로미움으로 로그인하고 반납
./run cap/contract   # 계약 문서와 코드가 같은가
./run cap/api        # 요청과 응답을 눈으로
```

**왜 전화나 브라우저로 바로 열어 보지 못하나요?** 주소가 `web.example.test`이고 인증서는 방금 만든 기관의 것이라, 여러분의 브라우저는 그 이름도 그 기관도 몰라요. 이 컴퓨터의 믿음 목록을 바꾸라고 하지 않으려고 이렇게 했어요. 대신 `cap/browser`가 그 설정을 가진 크로미움을 따로 켜요.

켜 두고 들여다보고 싶으면 이렇게 해요.

```bash
cd capstone
./cap up             # 넷을 켜고 주소를 .runtime/env에 적어요
ls .runtime          # 서버마다의 로그(*.log)와 DB 파일
./cap down           # 꼭 꺼 주세요. 키와 비밀값과 DB를 지워요
```

`.runtime/env`에는 이번에만 쓰는 비밀값이 있어요. 끄면 사라져요. 화면을 찍어 올리지는 마세요.

### 코드는 어디를 보나요 ^guide-code

`capstone/src/main/java/capstone/` 아래예요.

| 궁금한 것 | 파일 |
|---|---|
| 앱 등록, 토큰에 넣는 것, 범위를 줄이는 자리 | `auth/AuthConfig.java` |
| 로그인 하나의 시작, 갱신, 끝 | `auth/Logins.java` |
| 기기 끊기, 비밀번호, 외부 계정 | `auth/AccountApi.java` |
| 끊었다는 알림을 보내기 | `auth/Outbox.java` |
| 대여 서비스의 문과 토큰 확인 | `rental/Doors.java` |
| 볼 수 있나, 바꿀 수 있나 | `rental/Policy.java` |
| 빌리기와 반납 | `rental/RentalApi.java` |
| 자물쇠의 답이 없을 때 | `rental/LockWorker.java` |
| 끊었다는 알림을 받기, 이어진 연결 | `rental/Live.java` |
| 화면 서버. 토큰을 브라우저에 안 주기 | `web/WebServer.java` |
| 인수 시험 | `accept/` |
| 표와 유일 제약 | `src/main/resources/*.sql` |

설계 자료는 `capstone/docs/`, 계약은 `capstone/openapi/`에 있어요.

## 본문의 코드를 하나만 ^guide-run

본문의 "이 장의 실습"에 적힌 이름을 그대로 넣으면 돼요.

```bash
./run ch22.ThreeDoors        # 자바. java/ThreeDoors라고 써도 같아요
./run browser/17-csrf        # 진짜 브라우저
./run models/54_window       # 계산
./box up pg redis            # 버려도 되는 DB를 켜요
./run ch27.CheckThenAct
./box down                   # 모두 끄고 자료까지 지우기
```

| 폴더 | 들어 있는 것 |
|---|---|
| `lab10/` | 처음부터 끝까지 쓰는 기준 파일 19개. **고치지 않아요**([[AS_기준_코드\|기준 코드]]) |
| `java/` | 장마다 하나씩인 작은 실험. `ch27/`처럼 장 번호로 나뉘어 있어요 |
| `browser/` | 진짜 크로미움으로 보는 실험 |
| `scripts/`, `models/` | 여러 프로그램을 엮은 대본, 계산과 모형 |
| `capstone/` | 통합 프로젝트 |
| `기록/` | 이 책에 실은 결과의 원본 |

모든 결과를 처음부터 다시 만들려면 `./record.sh`예요(이 책을 쓴 컴퓨터에서 20분). 부 번호를 주면 그 부만 해요(`./record.sh 12`). 기준 코드만은 `./record.sh 0`이에요.

**고쳐 볼 때는 이렇게 해요.** 한 줄만 바꾸고, 무엇이 달라질지 먼저 적고, 돌려요. 기준 코드를 고치고 싶으면 `lab10`을 다른 폴더로 **복사한 다음** 고쳐요. 처음 그대로인지는 `cd lab10 && sha256sum -c ../lab10.sha256`으로 확인해요.

## 안 될 때 ^guide-fix

| 이런 말이 나오면 | 까닭 | 이렇게 |
|---|---|---|
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 도커를 켜고 `docker ps`부터 |
| `PG_URL`, `REDIS_URL`이 없다고 함 | DB를 안 켰어요 | `./box up pg redis` |
| `release version 21 not supported` | Java 21이 아니에요 | `java -version`과 `JAVA_HOME` |
| `Cannot find module 'playwright'` | 노드가 전역 폴더를 몰라요 | `export NODE_PATH=$(npm root -g)` |
| `안 켜졌어요: auth` | 앞에 까닭이 여덟 줄까지 나와요 | 메모리가 모자라면 다른 것을 끄고 다시 |
| 라이브러리를 받다가 `429`, `403` | 저장소가 잠깐 막았어요 | 몇 분 뒤 다시. 회사 망이면 `~/.m2/settings.xml`에 사내 저장소를 |
| `Malformed input or input contains unmappable characters` | 한글 이름을 못 읽어요 | `export LC_ALL=C.UTF-8` (Mac은 `en_US.UTF-8`) |
| `<- 바란 것`이 붙은 줄 | 시험이 바란 것과 답이 달라요 | 그 줄의 번호로 [[AS_운영_안내서\|운영 안내서]]의 증상을 찾아요 |
| 책과 시간이 많이 달라요 | 컴퓨터가 달라요 | 크기의 차례를 보세요. 답의 번호가 다르면 그때 까닭을 찾아요 |

**남은 것 지우기**: `./box down`과 `./cap down`이면 돼요. 도중에 꺼졌다면 `docker ps --filter label=as-lab`에 남은 것이 있는지 봐요. 내려받은 라이브러리는 `~/.m2`에 있어요.
