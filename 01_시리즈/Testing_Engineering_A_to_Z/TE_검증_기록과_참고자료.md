---
tags: [java, spring]
---
# 테스트 엔지니어링 검증 기록과 참고자료 ^vf-top

[[TE_학습_로드맵|학습 로드맵]]

**시나리오 32개를 모두 직접 돌렸고 모두 기대한 결과가 나왔어요. 다만 자물쇠와 결제는 모형이고, 배포 판단은 만든 증거로 확인했어요.**

![[te-vf-1_어디까지_진짜였나.svg]]

- 색은 **어디까지 진짜였나**예요. 진할수록 좋다는 뜻이 아니에요. 요금은 계산만으로 충분해요.
- E01부터 E04까지의 통과는 "배포를 멈춰라"라는 답이 **맞게 나왔다**는 뜻이에요.
- 시나리오의 수와 테스트 러너가 센 수는 **서로 다른 단위**예요.

## 실습 A · 요금

### A01 · 기존 검사에서 빠진 경계값 찾기 ^a01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 600초까지 200원. 정각 반납에 200원을 더 받는 위험 |
| 관련 장, 파일 | [[TE-1부_테스트가_알려_주는_것#^te-00\|00장]], `_실습/standalone/FeeProbe.java` |
| 환경, 실제로 돈 것 | Java 21.0.13. 요금 함수 하나. DB와 네트워크 없음 |
| 입력과 순서 | weak 네 값, red와 green은 같은 여덟 값 |
| 기대의 근거 | 구간 시작 시각을 손으로 센 값 |
| 명령 | `java FeeProbe.java weak`, `red`, `green` |
| 관측값 | `weak PASS 4/4` / `over=600 expected=200 actual=400`, 종료 코드 1 / `green PASS 8/8` |
| 판정 | **통과**. 틀린 식에서 의도한 메시지로 실패했고, 고친 식에서 같은 입력이 통과 |
| 한계와 다음 확인 | red는 600초에서 멈춰 뒤의 세 값은 확인하지 못해요. 저장과 중복은 범위 밖 |

### A02 · 음수와 유효 입력을 나누고 JUnit 보고서 확인 ^a02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | -1초는 거절, 0초는 0원. 잘못된 입력이 조용히 0원이 되는 위험 |
| 관련 장, 파일 | [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08\|08장]], `_실습/unit/fee-lab` |
| 환경, 실제로 돈 것 | Java 21.0.13, JUnit 6.0.3, Gradle 8.14.3. 요금 함수 하나 |
| 입력과 순서 | 매개변수 8건, 음수 1건, 따로 세기 1건 |
| 기대의 근거 | 약속에서 옮긴 표, 지정한 예외 종류 |
| 명령 | `./gradlew test --rerun-tasks`, `zero/zero.sh` |
| 관측값 | 결과 XML의 `tests="10" failures="0"`. 매개변수 8건이 이름까지 따로 나옴 |
| 판정 | **통과**. JUnit 4의 `@Test`로 바꾸면 8건으로 줄고도 초록색인 것을 함께 확인 |
| 한계와 다음 확인 | IDE의 실행기는 돌려 보지 않았어요. 필수 테스트 누락 검사는 [[TE-10부_성능과_지속적_통합#^te-38\|38장]] |

### A03 · 독립 계산과 다섯 결함 대조 ^a03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 0초부터 3,600초까지 시작한 구간 수만큼만 부과. 예로 들지 않은 값의 오류 |
| 관련 장, 파일 | [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08\|08장]], `_실습/unit/zero/mutants.sh` |
| 환경, 실제로 돈 것 | Java 21.0.13, JUnit 6.0.3. 요금 함수를 한 번에 하나씩 바꿔 컴파일 |
| 입력과 순서 | 초과 0초부터 3,600초까지 3,601개. 결함 M1부터 M5까지 하나씩 |
| 기대의 근거 | 구간 시작을 반복문으로 따로 셈 |
| 명령 | `zero/mutants.sh` |
| 관측값 | 첫 반례: M1 600초, M2 1초, M3 1초, M4 0초, M5 1,801초 |
| 판정 | **통과**. 다섯 모두 의도한 값 차이로 실패. M5는 여덟 건으로는 잡히지 않음 |
| 한계와 다음 확인 | 손으로 고른 결함이에요. 도구가 만든 변이는 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34\|34장]]. 3,600초 밖은 묻지 않음 |

### A04 · 고정 시계와 시간대, 늦게 알려진 반납 ^a04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 계산 시각과 반납 시각 중 이른 쪽까지만 부과. 시간대에 따라 요금이 바뀌는 위험 |
| 관련 장, 파일 | [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11\|11장]], `study.ch11.UsageFeeTest`, `WallClockTests` |
| 환경, 실제로 돈 것 | 한 JVM. `Clock.fixed`. 시간대는 프로세스를 따로 띄워 바꿈 |
| 입력과 순서 | 지시된 일곱 줄. 같은 순간의 `+09:00` 표기와 `Z` 표기 |
| 기대의 근거 | 초과 초를 손으로 뺀 표 |
| 명령 | `./show study.ch11.UsageFeeTest`, `./show study.ch11.WallClockTests -Duser.timezone=UTC` |
| 관측값 | 일곱 줄 모두 일치. 두 표기의 요금이 같음. 벽시계로 뺀 구현은 UTC에서 기대 200, 실제 0 |
| 판정 | **통과** |
| 한계와 다음 확인 | DB의 `CURRENT_TIMESTAMP`는 고정 시계를 따르지 않음(MySQL 8.4에서 확인). 저장과 보정은 [[TE-11부_통합_프로젝트와_설계_면접#^te-42\|42장]] |

### A05 · 함께 정산하고, 한 번은 쉼 ^a05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 구간마다 부과는 한 번. 두 작업자가 겹치거나 한 번을 쉬어 중복이나 빈 구간이 생기는 위험 |
| 관련 장, 파일 | [[TE-11부_통합_프로젝트와_설계_면접#^te-41\|41장]], [[TE-11부_통합_프로젝트와_설계_면접#^te-42\|42장]], `bike.ride.FeeDeskTests`, `bike.ride.FeeDesk`, `FeeLedger` |
| 환경, 실제로 돈 것 | Spring Boot 4.1.3, MySQL 8.4.13 컨테이너, 진짜 트랜잭션. 시계는 손으로 돌림 |
| 입력과 순서 | 09:00:37 대여. 배리어로 둘이 함께 10:05에 정산. 따로, 10:05를 건너뛰고 10:15:37 반납 |
| 기대의 근거 | 손으로 센 구간. 키는 지역, 대여, 규칙 버전, 구간 |
| 명령 | `_실습/backend`에서 `./show bike.ride.FeeDeskTests` |
| 관측값 | 함께 정산: 1구간 한 줄 200원. 한 번 쉼: 1구간과 2구간 한 줄씩 400원 |
| 판정 | **통과**. 실행 번호를 키에 넣은 결함에서는 1구간이 두 줄 400원으로 실패. 잠금을 빼면 유일 키 오류로 실패 |
| 한계와 다음 확인 | 스케줄러가 제때 도는지는 안 봄. 카드사의 실제 청구는 범위 밖 |

### A06 · 800원을 받은 뒤 늦은 반납이 두 번 ^a06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 늦게 안 반납은 더 받은 구간을 한 번만 돌려줌. 안 돌려주거나 두 번 돌려주는 위험 |
| 관련 장, 파일 | [[TE-11부_통합_프로젝트와_설계_면접#^te-41\|41장]], [[TE-11부_통합_프로젝트와_설계_면접#^te-42\|42장]], `bike.ride.FeeDeskTests`, `bike.ride.JourneyTests`, `bike.ride.AuditTests` |
| 환경, 실제로 돈 것 | A05와 같음. 여정에서는 진짜 HTTP 서버까지 |
| 입력과 순서 | 10:31에 반납을 모른 채 정산, 10:32에 "10:15:37 반납" 통지를 두 번 |
| 기대의 근거 | 반납까지 900초는 2구간. 받은 4구간 가운데 3구간과 4구간을 돌려줌 |
| 명령 | `./show bike.ride.FeeDeskTests`, `./show bike.ride.JourneyTests` |
| 관측값 | 부과 네 줄 800원 그대로, 보정은 3구간과 4구간에 -200원 한 줄씩, 낼 돈 400원 |
| 판정 | **통과**. 구간을 빠뜨리는 결함에서는 부과가 `4:200`뿐이라 실패 |
| 한계와 다음 확인 | 통지가 끝내 안 오는 대여는 약속이 없음. 이미 청구한 카드의 환불은 범위 밖 |

## 실습 B · 답과 실제 효과가 다른 장치

B01부터 B04까지는 한 묶음이에요. **메모리 대역과 Mockito**로 먼저 확인하고, **로컬 HTTP**로도 똑같이 돌렸어요([[TE-7부_외부_API와_메시지_계약#^te-26|26장]]).

### B01 · 응답이 온 명령 ^b01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 성공 응답을 받으면 열림. 묻지 않아도 되는 것을 묻는 낭비 |
| 관련 장, 파일 | [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]], `study.ch12.UnlockTests` |
| 환경, 실제로 돈 것 | 한 JVM의 `FakeDevice`, 그리고 로컬 HTTP의 `LockServer`. 실제 장치는 없음 |
| 입력과 순서 | D1을 한 번 요청 |
| 기대의 근거 | 지시서 5.1의 계약. 전송 1, 조회 0, 효과 1 |
| 명령 | `./show study.ch12.UnlockTests`, `_실습/contract`에서 `./show study.ch26.HttpUnlockTests` |
| 관측값 | `OPENED`, 보낸 명령 `[D1]`, 물어본 명령 없음, 움직인 횟수 1. HTTP에서도 같음 |
| 판정 | **통과**. 무턱대고 다시 보내는 구현에서도 통과(응답이 와서 다시 보내지 않음) |
| 한계와 다음 확인 | 로컬 HTTP까지 확인함. 자세한 것은 [[TE-7부_외부_API와_메시지_계약#^te-26\|26장]] |

### B02 · 응답은 잃었지만 기록을 찾은 명령 ^b02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 같은 번호로 물어 열림을 확인. 답은 같은데 두 번 여는 위험 |
| 관련 장, 파일 | [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]], [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13\|13장]], `study.ch12.UnlockTests`, `study.ch13.VerifyTests` |
| 환경, 실제로 돈 것 | 한 JVM. 메모리 대역과 Mockito 5.23.0 |
| 입력과 순서 | D1 전송, 응답 없음, D1 조회 |
| 기대의 근거 | 전송 1, 조회 1, 효과 1 |
| 명령 | 위 명령과 `-Dunlock=retry`, `-Dunlock=helper` |
| 관측값 | 맞는 구현은 `OPENED`. 재전송 구현도 답은 `OPENED`이고 보낸 명령은 `[D1, D1]`, 움직인 횟수 2. HTTP에서도 `OPENED`, 보낸 횟수 1, 움직인 횟수 1. 또 보내는 결함은 둘 다 2(`study.ch26.HttpUnlockTests`) |
| 판정 | **통과**. 재전송 구현은 의도한 이유로 실패, 도우미를 뽑은 구현은 통과 |
| 한계와 다음 확인 | 답만 보는 검사는 재전송을 놓침(직접 확인) |

### B03 · 움직였지만 확인하지 못한 명령 ^b03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 모르면 모름으로 답하고 다시 보내지 않음 |
| 관련 장, 파일 | [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]], [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14\|14장]], `study.ch12.UnlockTests`, `study.ch14.TddSteps` |
| 환경, 실제로 돈 것 | 한 JVM, `FakeDevice` |
| 입력과 순서 | D1 전송, 응답 없음, 조회해도 모름 |
| 기대의 근거 | 전송 1, 조회 1, 효과 1 |
| 명령 | 위 명령과 `./show study.ch14.TddSteps -Dstep=1`부터 `3`까지 |
| 관측값 | `PENDING`, 움직인 횟수 1. 고치기 전 구현은 `[D1, D1]`로 실패하고 고친 뒤 통과. HTTP에서도 `PENDING`, 움직인 횟수 1. 또 보내는 결함은 2(`study.ch26.HttpUnlockTests`) |
| 판정 | **통과** |
| 한계와 다음 확인 | 늦게 온 성공 응답의 처리는 [[TE-7부_외부_API와_메시지_계약#^te-26\|26장]] |

### B04 · 도착하지 않은 명령 ^b04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 도착하지 않은 것과 확인 못 한 것을 구분하지 못한다는 사실을 답에 드러냄 |
| 관련 장, 파일 | [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]], `study.ch12.UnlockTests` |
| 환경, 실제로 돈 것 | 한 JVM, `FakeDevice` |
| 입력과 순서 | D1 전송(도착하지 않음), 조회해도 모름 |
| 기대의 근거 | 전송 1, 조회 1, 효과 0 |
| 명령 | `./show study.ch12.UnlockTests -Dunlock=retry` |
| 관측값 | 맞는 구현은 `PENDING`, 움직인 횟수 0. 재전송 구현은 움직인 횟수가 0인데도 보낸 명령 `[D1, D1]`로 실패. HTTP에서도 `PENDING`, 움직인 횟수 0. 또 보내는 결함은 보낸 횟수 2(`study.ch26.HttpUnlockTests`) |
| 판정 | **통과** |
| 한계와 다음 확인 | 연결 자체가 안 되는 경우와 서버가 기록한 뒤 멈춘 경우의 구분은 [[TE-7부_외부_API와_메시지_계약#^te-26\|26장]] |

## 실습 C · 대여 승인

실제 MySQL 8.4 컨테이너와 Spring Boot 4.1.3으로 확인해요. 시나리오마다 자전거 세 대를 다시 만들고 시작해요. 앞선 시나리오의 데이터를 물려받지 않아요.

### C01 · 처음 승인 ^c01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 요청 하나에 승인 하나. 응답만 맞고 저장이 틀리는 위험 |
| 관련 장, 파일 | [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19\|19장]], `bike.ch19.RealHttpTest` |
| 환경, 실제로 돈 것 | 실제 포트의 HTTP, 보안 필터, 서비스, MySQL 8.4. 자물쇠는 대역 |
| 입력과 순서 | U1이 k1로 A 지역 B17을 요청 |
| 기대의 근거 | 201, 승인 1건, A의 B17만 `HELD` 8, 자물쇠 명령 1번 |
| 명령 | `_실습/backend`에서 `./show bike.ch19.RealHttpTest` |
| 관측값 | 응답의 번호와 저장된 번호가 같고, B18과 B 지역의 B17은 `AVAILABLE` 7. 명령 1번 |
| 판정 | **통과** |
| 한계와 다음 확인 | 응답을 잃은 뒤의 재요청은 C02 |

### C02 · 답을 잃고 다시 보냄 ^c02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 같은 요청은 같은 승인. 답을 잃은 뒤 새 승인이 생기는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17. 포트에 소켓을 직접 엶 |
| 입력과 순서 | 요청을 보내고, 커밋된 것을 본 뒤 답을 읽지 않고 끊고, 같은 k1로 다시 |
| 기대의 근거 | 처음 승인 번호, 총 1건, `HELD` 8 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 서버가 답을 보내기는 했음. 네트워크 중간에서 사라진 것은 아님 |

### C03 · 다른 두 사람이 같은 자전거 ^c03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 자전거 한 대는 한 명만. 둘 다 승인되는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28\|28장]], [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch28.MeetAfterReadTests`, `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | 둘 다 버전 7을 읽은 뒤 만나고 바꿈 |
| 기대의 근거 | 승인 1, `BIKE_UNAVAILABLE` 1, `HELD` 8, 승인 1건 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest`, 결함은 `./show bike.ch28.MeetAfterReadTests -Ddesk=unchecked` |
| 관측값 | 두 DB 모두 기대와 같음. 확인하지 않는 결함은 25번 가운데 25번 실패(승인 2, `HELD` 9) |
| 판정 | **통과** |
| 한계와 다음 확인 | 서버 둘은 `bike.ch29.TwoServers`로 따로 확인. 누가 이길지는 정하지 않음 |

### C04 · 같은 키로 다른 자전거 ^c04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 한 키는 한 입력에만. 옛 승인을 다른 자전거의 답으로 주는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | C01 뒤 U1이 k1로 B18 |
| 기대의 근거 | `KEY_REUSED`, B18은 `AVAILABLE` 7 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 차례로 보냄. 겹치는 경우는 C08 |

### C05 · 다른 지역에 요청 ^c05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 남의 지역을 바꾸거나 알려주지 않음. 처리한 뒤에 막는 위험 |
| 관련 장, 파일 | [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18\|18장]], `bike.ch18.RefusedLeavesNothingTest`, `bike.ch18.AccessTests` |
| 환경, 실제로 돈 것 | 가짜 서블릿, 진짜 보안 필터, MySQL 8.4 |
| 입력과 순서 | U1이 B 지역의 B17을 요청 |
| 기대의 근거 | 403, 본문은 코드 하나뿐, 데이터와 명령에 변화 없음 |
| 명령 | `./show bike.ch18.RefusedLeavesNothingTest`, `./show bike.ch18.AccessTests` |
| 관측값 | `{"code":"WRONG_TENANT"}`, B 지역 B17은 `AVAILABLE` 7, 승인 0건, 명령 0번 |
| 판정 | **통과**. 필터를 끈 환경과 규칙을 뺀 결함에서는 201로 실패(의도한 실패) |
| 한계와 다음 확인 | 토큰은 실습용. 실제 로그인 서버의 토큰은 확인하지 않음. 11부의 반납에서는 번호가 같은 다른 지역의 대여를 그대로 두는지 `bike.ride.ReturnDeskTests`로 확인함 |

### C06 · 저장하다 실패하고 다시 하기 ^c06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 실패하면 처음으로 돌아가고, 다시 하면 한 건. 자전거만 잡히고 승인이 없는 위험 |
| 관련 장, 파일 | [[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]], `bike.ch21.RollbackAndRetryTest` |
| 환경, 실제로 돈 것 | 전체 앱, MySQL 8.4. 번호 발급기만 대역 |
| 입력과 순서 | 자전거를 `HELD` 8로 바꾼 뒤 번호 발급이 실패, 같은 요청을 다시 보냄 |
| 기대의 근거 | 실패 직후 `AVAILABLE` 7과 승인 0건, 재시도 뒤 `HELD` 8과 승인 1건 |
| 명령 | `./show bike.ch21.RollbackAndRetryTest` |
| 관측값 | 기대와 같음. `@Transactional`을 붙인 변형은 실패 직후를 `HELD 8`로 보고 실패함(`bike.answers.RollbackTaskTests`) |
| 판정 | **통과** |
| 한계와 다음 확인 | 예외로 실패한 경우만 확인. 커밋 확인을 받지 못한 경우는 C12 |

### C07 · 같은 요청 둘이 겹침 ^c07

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 두 답이 같은 승인. 진 쪽이 거절로 끝나는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC`, `bike.ch29.TwoOkTests` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | k1 요청 둘이 모두 읽은 뒤 만남 |
| 기대의 근거 | 두 답의 번호가 같고, 상태 변화 1번, 승인 1건 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest`, 결함은 `./show bike.ch29.TwoOkTests -Ddesk=once` |
| 관측값 | 두 DB 모두 기대와 같음. 다시 보지 않는 결함은 한쪽이 `BIKE_UNAVAILABLE` |
| 판정 | **통과** |
| 한계와 다음 확인 | 성공한 답의 수를 세는 검사는 맞는 코드를 혼냄 |

### C08 · 같은 키로 두 자전거를 동시에 ^c08

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 한 키로 한 번만, 진 쪽은 처음으로. 자전거가 잡힌 채 남는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | k1로 B17과 B18. 둘 다 자기 자전거를 잡은 뒤 만남 |
| 기대의 근거 | 하나만 승인, 다른 쪽은 `KEY_REUSED`, 진 쪽 자전거는 `AVAILABLE` 7 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 키를 먼저 예약하는 구현은 만나는 자리가 다름 |

### C09 · 두 사람이 같은 키 ^c09

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 키는 사용자마다 따로. 남의 키 때문에 거절되는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | U1은 k1로 B17, U2는 k1로 B18 |
| 기대의 근거 | 둘 다 승인, 두 자전거 `HELD` 8, 승인 2건 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 없음 |

### C10 · 늦은 작업 ^c10

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 지난 대여를 보고 온 작업은 바꾸지 못함. 새 상태를 덮는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | 7을 읽고 멈춤, 그 사이 확보 8과 반납 9, 멈춘 작업이 이어짐 |
| 기대의 근거 | 바뀐 줄 0, `AVAILABLE` 9 그대로, 새 명령은 9에서 시작해 10 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음. 늦은 작업의 답은 `BIKE_CHANGED` |
| 판정 | **통과** |
| 한계와 다음 확인 | 늦은 작업을 자동으로 9로 바꿔 다시 하지 않음 |

### C11 · 반납하고 다른 사람이 빌린 뒤 옛 요청 ^c11

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 옛 요청은 옛 답. 옛 승인으로 새 대여를 푸는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17 |
| 입력과 순서 | U1/k1 확보 8, 반납 9, U2/k2 확보 10, U1/k1 재전송, 옛 승인으로 반납 |
| 기대의 근거 | U1은 버전 8의 승인, 지금은 `HELD` 10, 승인 2건, 옛 반납은 0행 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 화면이 옛 승인을 지금 상태로 오해하지 않게 하는 일은 따로 |

### C12 · 커밋했는지 모름 ^c12

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 모르는 것을 실패로 적지 않음. 승인이 사라지거나 두 건이 되는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]], `bike.race.UnsureCommit`, `bike.ch29.CasesC` |
| 환경, 실제로 돈 것 | 전체 앱과 진짜 DB. MySQL 8.4와 PostgreSQL 17. 트랜잭션 관리자를 감싼 모형 |
| 입력과 순서 | 커밋하고 답을 잃음, 커밋하지 못하고 답을 잃음. 각각 같은 k1로 다시 |
| 기대의 근거 | 처음에는 둘 다 같은 오류, 끝은 승인 1건, `HELD` 8 |
| 명령 | `_실습/backend`에서 `./show bike.ch29.MySqlCasesTest`, `./show bike.ch29.PostgresCasesTest` |
| 관측값 | 두 DB 모두 기대와 같음. 바로 조회하면 1건과 0건으로 갈림. 문을 여는 명령은 커밋하고 답을 잃은 쪽에서 0번 |
| 판정 | **통과** (모형) |
| 한계와 다음 확인 | 연결을 정말 끊지는 않음. 문을 여는 일이 빠지는 것은 Outbox로 풀어야 함 |

## 실습 D · 이벤트와 캐시

지갑 1,000점, 버전 7에서 시작해요. 시나리오마다 지갑, 받은 기록, 지급 원장, 충돌 기록을 비우고 다시 만들어요.

### D01 · 같은 보상의 이벤트가 네 번 옴 ^d01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 보상은 대여마다 한 번. 새 번호로 온 같은 보상을 또 주는 위험 |
| 관련 장, 파일 | [[TE-7부_외부_API와_메시지_계약#^te-27\|27장]], `bike.ch27.RewardEventTests` |
| 환경, 실제로 돈 것 | 전체 앱, MySQL 8.4. 메서드를 직접 부름. 브로커는 없음 |
| 입력과 순서 | E1·200점, E1·200점, E2·200점, E1·900점 |
| 기대의 근거 | 지시서 7.1. 받은 기록 2건, 지급 1건, 1,200점, 충돌 1건 |
| 명령 | `_실습/backend`에서 `./show bike.ch27.RewardEventTests`, 결함은 `-Dreward=event`, `-Dreward=work` |
| 관측값 | 기대와 같음. 이벤트 번호만 보면 1,400점, 업무 키만 보면 1,200점이지만 충돌을 못 알아봄 |
| 판정 | **통과**. 두 결함은 의도한 이유로 실패 |
| 한계와 다음 확인 | 차례로 넣었음. 동시에 오는 것과 브로커의 재전달은 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]] |

### D02 · 세 자리에서 죽고 다시 켬 ^d02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 반납 하나에 보상 하나. 보내지 못한 반납과 두 번 준 보상의 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]], `message.ch31.RestartTests`, [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30\|30장]], `message.ch30.OffsetOrderTests` |
| 환경, 실제로 돈 것 | MySQL 8.4, Kafka 4.1.1, 릴레이와 소비자는 따로 띄운 자바 프로세스 |
| 입력과 순서 | 보내기 전, 확인받고 적기 전, 소비자가 저장하고 위치를 적기 전에 `Runtime.halt`로 끝내고 다시 켬 |
| 기대의 근거 | 반납마다 지급 1건, 1,200점, 못 보낸 것 0건 |
| 명령 | `_실습/messaging`에서 `./show message.ch31.RestartTests` |
| 관측값 | 세 자리 모두 기대와 같음. Kafka의 메시지는 1, 2, 1개. 적어 두지 않는 결함은 R1을 보상 없는 반납으로 찾음. 위치를 먼저 적으면 1,000점으로 잃음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 브로커와 DB의 고장, 브로커 여럿, 릴레이 둘은 시험하지 않음 |

### D03 · 9번이 8번보다 먼저 옴 ^d03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 바뀐 만큼을 한 번씩. 늦은 번호를 버리는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]], `message.ch31.OrderTests` |
| 환경, 실제로 돈 것 | MySQL 8.4. 메서드를 직접 부름 |
| 입력과 순서 | 9번 −50, 8번 +200, 9번 −50. 변형은 8번이 끝내 안 옴 |
| 기대의 근거 | 버전 9, 1,150점. 변형에서는 빈 번호 8을 알리고 원장에서 채움 |
| 명령 | `./show message.ch31.OrderTests`, 결함은 `-Ddesk=latest` |
| 관측값 | 기대와 같음. 큰 번호만 받는 결함은 950점 |
| 판정 | **통과** |
| 한계와 다음 확인 | 한 지갑의 번호가 빠짐없이 이어진다는 계약이 있어야 함 |

### D04 · 늦게 온 7이 캐시에 들어감 ^d04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 캐시는 낡아도 두 번 빌려주지 않음. 옛 화면이 오래 남는 위험 |
| 관련 장, 파일 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]], `bike.ch31.LateCacheTests`, `bike.ch31.MissedNewsTests` |
| 환경, 실제로 돈 것 | 전체 앱, MySQL 8.4, Redis 8 |
| 입력과 순서 | 7을 읽고 멈춤, 8로 승인하고 캐시를 비움, 7을 넣음. 변형은 기억이 사라짐, 알림을 놓침 |
| 기대의 근거 | 8을 기억하면 7을 거절. 기억이 사라져도 승인은 1건, 유효 시간이 있음 |
| 명령 | `_실습/backend`에서 `./show bike.ch31.LateCacheTests`, 결함은 `-Dcache=delete` |
| 관측값 | 기대와 같음. 지우기만 하면 `7이 들어감`으로 실패. 지운 직후만 보는 검사는 놓침 |
| 판정 | **통과** |
| 한계와 다음 확인 | 유효 시간이 지나 정말 지워지는 것은 Redis 문서를 믿음 |

### D05 · 합계는 같은데 중복과 누락 ^d05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 보상은 대여마다 한 번, 정한 점수. R1에 두 번 주고 R2에 안 줘도 합계가 같아 못 보는 위험 |
| 관련 장, 파일 | [[TE-10부_성능과_지속적_통합#^te-37\|37장]], `gate.Reconcile`, `gate.ReconcileTests`, `gate.CompareTotals` |
| 환경, 실제로 돈 것 | MySQL 8.4 컨테이너(테스트), H2(견주는 프로그램) |
| 입력과 순서 | 예정 R1과 R2에 200점씩. 실제 R1 200점 두 번. 변형은 맞는 자료, 지역 B의 R1, 1점 모자람, 100점씩 두 번 |
| 기대의 근거 | 지급 규칙: 대여마다 한 번. 이름은 지역과 대여와 규칙 |
| 명령 | `_실습/ci`에서 `./gradlew integrationTest` |
| 관측값 | 합계 비교는 2건 400점으로 같음. 대여마다 견주면 중복과 누락 두 줄. 맞는 자료는 0줄, 변형은 저마다 한 줄 |
| 판정 | **통과** |
| 한계와 다음 확인 | 받은 사람이 자료에 없어 엉뚱한 사람에게 간 지급은 못 찾음. 받을 사람 열을 더하는 것은 확장 과제 |

## 실습 E · 배포 판단

증거 묶음은 `_실습/ci/evidence/`에 있고 모두 연습용으로 만든 자료예요. 명령은 다섯 묶음이 같아서 `_실습/ci`에서 `./gradlew test`(판정 테스트)와 `gate.ReleaseGate`로 돌려요.

### E01 · 503 한 건 ^e01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 빠르면 통과시키는 위험 |
| 관련 장, 파일 | [[TE-10부_성능과_지속적_통합#^te-37\|37장]], [[TE-10부_성능과_지속적_통합#^te-39\|39장]], `standalone/ReleaseProbe`, `evidence/E01` |
| 환경, 실제로 돈 것 | 한 파일 프로그램과 판정 프로그램 |
| 입력과 순서 | 스무 개의 응답. 마지막 하나가 예상 201, 실제 503, 800ms |
| 기대의 근거 | p95 250ms 이하, 5xx 1% 이하, 예상과 다른 답 0건 |
| 명령 | `java standalone/ReleaseProbe.java` |
| 관측값 | p95 240, p99 800, 불일치 1건, 5xx 5.0%. `AssertionError: HOLD`, 종료 코드 1. 503을 201로 바꾼 복사본은 통과 |
| 판정 | **통과**(기대대로 보류) |
| 한계와 다음 확인 | 만든 자료라 실제 성능을 말하지 않음 |

### E02 · 장부가 어긋남 ^e02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 답이 모두 맞아도 보상이 틀릴 위험 |
| 관련 장, 파일 | [[TE-10부_성능과_지속적_통합#^te-37\|37장]], [[TE-10부_성능과_지속적_통합#^te-39\|39장]], `evidence/E02` |
| 환경, 실제로 돈 것 | 판정 프로그램, H2 |
| 입력과 순서 | HTTP는 모두 예상대로, 지급은 [[TE_검증_기록과_참고자료#^d05\|D05]]와 같음 |
| 기대의 근거 | 지급 대사에서 어긋난 줄 0건 |
| 명령 | `gate.ReleaseGate evidence/E02` |
| 관측값 | 보류. R1 중복, R2 누락 두 줄 |
| 판정 | **통과**(기대대로 보류) |
| 한계와 다음 확인 | 장부에 없는 정보(받은 사람)는 판정하지 못함 |

### E03 · 필수 테스트가 돌지 않음 ^e03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 빌드 성공을 테스트 통과로 읽는 위험 |
| 관련 장, 파일 | [[TE-10부_성능과_지속적_통합#^te-38\|38장]], [[TE-10부_성능과_지속적_통합#^te-39\|39장]], `gate.CheckRequired`, `evidence/E03` |
| 환경, 실제로 돈 것 | Gradle 8.14.3 빌드 전체와 MySQL 컨테이너 |
| 입력과 순서 | 작업을 잇지 않음, 태그가 틀림, 도커가 없음, 필터가 모두 제외, 지난 보고서가 남음 |
| 기대의 근거 | 필수 번호가 이번에 통과해야 함 |
| 명령 | `./gradlew check -Pmistake=태그`, 이어서 `-Pguard`를 더함 |
| 관측값 | 앞의 세 가지는 그냥 `check`가 성공. `-Pguard`를 더하면 `D05: 미실행`이나 `건너뜀`으로 실패. 필터는 Gradle이 이미 실패시킴. 지난 보고서는 시작 시각을 알려 줘야 찾음 |
| 판정 | **통과**(기대대로 보류) |
| 한계와 다음 확인 | GitHub Actions 예제는 문법만 확인하고 돌리지 않음. Gradle 9의 바뀐 기본값은 문서로만 확인 |

### E04 · 다시 돌리니 통과 ^e04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 처음 실패를 지우는 위험 |
| 관련 장, 파일 | [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35\|35장]], [[TE-10부_성능과_지속적_통합#^te-39\|39장]], `evidence/E04` |
| 환경, 실제로 돈 것 | 판정 프로그램 |
| 입력과 순서 | C03이 처음 실패, 다시 돌리니 성공. 까닭은 모름 |
| 기대의 근거 | 까닭을 모르는 처음 실패는 0건이어야 함 |
| 명령 | `gate.ReleaseGate evidence/E04` |
| 관측값 | 보류. 처음 실패의 메시지, 시드, 커밋이 까닭으로 나옴 |
| 판정 | **통과**(기대대로 보류) |
| 한계와 다음 확인 | 처음 실패를 사람이 파일에 적어야 함. 저절로 모으는 것은 CI 도구의 몫 |

### E05 · 모든 증거가 맞음 ^e05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 아무것도 통과하지 못하는 판정기도 쓸모없음 |
| 관련 장, 파일 | [[TE-10부_성능과_지속적_통합#^te-39\|39장]], `evidence/E05` |
| 환경, 실제로 돈 것 | 판정 프로그램, H2 |
| 입력과 순서 | 고친 표, 맞는 지급, 필수 테스트 모두 통과, 심은 결함 세 개를 모두 잡음 |
| 기대의 근거 | 걸린 까닭이 0개 |
| 명령 | `gate.ReleaseGate evidence/E05` |
| 관측값 | 진행. 빈 폴더를 주면 까닭 네 개로 보류 |
| 판정 | **통과**(기대대로 진행) |
| 한계와 다음 확인 | 이 기준에서 아는 문제가 없다는 뜻. 기준에 없는 위험은 모름 |

## 새 폴더에서 처음부터 다시 돌렸어요 ^vf-again

책을 다 쓴 뒤 `_실습`을 새 폴더에 복사했어요. 빌드 결과와 기록은 빼고 옮겼어요. 그리고 `./record.sh`로 1부부터 11부까지 모두 다시 돌려 기록을 견줬어요.

| 항목 | 값 |
|---|---|
| 날짜와 환경 | 2026-12-24, Ubuntu 24.04(x86_64), 코어 4개, 메모리 15GB, Docker 29.10.1 |
| 걸린 시간 | 42분. 라이브러리와 Docker 이미지는 미리 받아 둔 상태 |
| 다시 만든 기록 | 223개 |
| 통과와 실패가 뒤바뀐 테스트 | **0건** |
| 글자가 달라진 기록 | 30개. 아래 표의 까닭 |

달라진 30개는 모두 열어서 까닭을 확인했어요.

| 달라진 까닭 | 예 | 한 일 |
|---|---|---|
| 걸린 시간 | 켜는 시간, p95 | 본문은 "어느 쪽이 더 큰가"만 말해요 |
| 무작위 값, 순서, 새 번호 | 승인 번호, jqwik의 시드 | 그대로 뒀어요 |
| 운에 기대는 횟수 | 함께 출발하면 100번 중 100번 → 99번 | [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28\|28장]]의 글을 고쳤어요 |
| 앱이 그사이 자람 | Spring이 켠 빈 297개 → 310개 | [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16\|16장]]의 표를 고쳤어요 |
| 기록 도구의 찌꺼기 | 기록 하나에 섞인 오류 문구 한 줄 | [[TE-10부_성능과_지속적_통합#^te-38\|38장]]의 기록을 바꿨어요 |

**러너가 센 수**는 이래요. 실패는 모두 **일부러 만든 실패**예요. 결함을 심었을 때 정말 빨간색이 되는지 보려고 돌렸어요.

| 폴더 | 실행 | 발견 | 성공 | 일부러 낸 실패 | 건너뜀 |
|---|---:|---:|---:|---:|---:|
| `unit` | 59 | 156 | 115 | 41 | 0 |
| `backend` | 60 | 212 | 180 | 32 | 0 |
| `contract` | 9 | 30 | 21 | 9 | 0 |
| `messaging` | 7 | 22 | 15 | 7 | 0 |
| `quality` | 20 | 43 | 34 | 8 | 1 |
| **합** | **155** | **463** | **365** | **97** | **1** |

같은 테스트를 결함마다 되풀이해 돌린 것도 따로 셌어요. `./show`로 돌린 것만이고, Gradle로 돌린 `ci`와 파일 하나짜리 프로그램은 들어 있지 않아요. 건너뛴 하나는 격리를 설명하려고 일부러 뺀 테스트예요([[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]).

**이 기록으로 말할 수 없는 것**: Windows, Mac, ARM에서의 실행. GitHub 위의 CI. 서버 여러 대로 나눈 Kafka와 DB. 진짜 자물쇠와 결제. 운영 규모의 부하.

## 참고자료 ^vf-refs

공식 문서를 먼저 봤어요. 장마다의 `출처`에 무엇을 확인했는지 적혀 있고, 여기에는 주소만 모았어요. 버전은 [[TE_실습_안내#^lab-versions|버전 표]]를 보세요.

> [!note]- 테스트를 쓰는 도구
> - [JUnit 6.0.3 개요](https://docs.junit.org/6.0.3/overview.html) · [[TE-1부_테스트가_알려_주는_것#^te-01|01장]], [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]]
> - [JUnit 6.0.3 검증문](https://docs.junit.org/6.0.3/writing-tests/assertions.html) · [[TE-1부_테스트가_알려_주는_것#^te-01|01장]], [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10|10장]]
> - [JUnit 6.0.3 매개변수 테스트](https://docs.junit.org/6.0.3/writing-tests/parameterized-classes-and-tests.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]]
> - [`@TempDir`](https://docs.junit.org/6.0.3/writing-tests/built-in-extensions.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]]
> - [병렬 실행](https://docs.junit.org/6.0.3/writing-tests/parallel-execution.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]]
> - [JUnit 6.0.3 실행 순서](https://docs.junit.org/6.0.3/writing-tests/test-execution-order.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]], [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]
> - [JUnit 6.0.3 테스트 객체의 수명](https://docs.junit.org/6.0.3/writing-tests/test-instance-lifecycle.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]]
> - [AssertJ 문서](https://assertj.github.io/doc/) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10|10장]]
> - [예외 다루기](https://docs.junit.org/6.0.3/writing-tests/exception-handling.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10|10장]]
> - [kotlinx-coroutines-test](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]]
> - [mockito-kotlin](https://github.com/mockito/mockito-kotlin) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]
> - [에이전트 붙이기](https://github.com/mockito/mockito/blob/v5.23.0/mockito-core/src/main/java/org/mockito/Mockito.java) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]
> - [Strictness](https://github.com/mockito/mockito/blob/v5.23.0/mockito-core/src/main/java/org/mockito/quality/Strictness.java) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]
> - [MockitoExtension](https://github.com/mockito/mockito/blob/v5.23.0/mockito-extensions/mockito-junit-jupiter/src/main/java/org/mockito/junit/jupiter/MockitoExtension.java) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]
> - [ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15|15장]]
> - [Awaitility 사용법](https://github.com/jayway/awaitility/wiki/Usage) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]
> - [jqwik 사용자 안내서](https://jqwik.net/docs/current/user-guide) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-32|32장]]
> - [JUnit 6.0.3 MethodOrderer.Random](https://docs.junit.org/6.0.3/api/org.junit.jupiter.api/org/junit/jupiter/api/MethodOrderer.Random.html) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]

> [!note]- 자바와 Gradle
> - [Java 21 언어 명세 15.17.2절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-15.html#jls-15.17.2) · [[TE-1부_테스트가_알려_주는_것#^te-00|00장]], [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15|15장]]
> - [javac 21 문서의 -Xlint](https://docs.oracle.com/en/java/javase/21/docs/specs/man/javac.html) · [[TE-1부_테스트가_알려_주는_것#^te-02|02장]]
> - [Java 21 Duration](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Duration.html#toSeconds()) · [[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]]
> - [Gradle 9 업그레이드 안내](https://docs.gradle.org/current/userguide/upgrading_major_version_9.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]], [[TE-10부_성능과_지속적_통합#^te-38|38장]]
> - [IntelliJ IDEA: Gradle 테스트](https://www.jetbrains.com/help/idea/work-with-tests-in-gradle.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]]
> - [Gradle, 자바 프로젝트의 테스트](https://docs.gradle.org/current/userguide/java_testing.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]], [[TE-10부_성능과_지속적_통합#^te-38|38장]]
> - [Java 21 BigDecimal](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/math/BigDecimal.html#equals(java.lang.Object)) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10|10장]]
> - [Java 21 Clock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Clock.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]], [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14|14장]]
> - [Instant](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Instant.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]]
> - [JDK 21 네트워킹 안내](https://docs.oracle.com/en/java/javase/21/core/java-networking.html) · [[TE-7부_외부_API와_메시지_계약#^te-24|24장]], [[TE-7부_외부_API와_메시지_계약#^te-26|26장]]
> - [JDK 21 CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]]
> - [JDK 21 Runtime](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Runtime.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]
> - [Gradle JaCoCo 플러그인](https://docs.gradle.org/current/userguide/jacoco_plugin.html) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-33|33장]]
> - [Gradle, Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html) · [[TE-10부_성능과_지속적_통합#^te-38|38장]]
> - [Gradle, 다시 쓰는 빌드](https://docs.gradle.org/current/userguide/incremental_build.html) · [[TE-10부_성능과_지속적_통합#^te-38|38장]]

> [!note]- Spring과 JPA
> - [Spring Boot 4.1 앱 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]], [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]], [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19|19장]]
> - [Spring Framework 7.0 컨텍스트 캐시](https://docs.spring.io/spring-framework/reference/7.0.6/testing/testcontext-framework/ctx-management/caching.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]]
> - [쉬는 컨텍스트 멈추기](https://docs.spring.io/spring-framework/reference/7.0.6/testing/testcontext-framework/ctx-management/context-pausing.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]]
> - [Spring Framework 7 MockMvc](https://docs.spring.io/spring-framework/reference/testing/mockmvc.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]]
> - [Spring Boot 4.1 테스트 방법](https://docs.spring.io/spring-boot/4.1/how-to/testing.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18|18장]]
> - [Spring Security CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18|18장]]
> - [Spring Security 요청 인가](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html) · [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19|19장]]
> - [Hibernate FlushMode](https://docs.hibernate.org/orm/7.1/javadocs/org/hibernate/FlushMode.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-20|20장]]
> - [Spring Framework 테스트 트랜잭션](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-20|20장]], [[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]]
> - [Spring Boot `Replace`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/jdbc/test/autoconfigure/AutoConfigureTestDatabase.Replace.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [Spring의 트랜잭션 관리자](https://docs.spring.io/spring-framework/reference/data-access/transaction/strategies.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29|29장]]
> - [Spring Kafka 메시지 리스너 컨테이너](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/message-listener-container.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]
> - [Spring, 트랜잭션에 묶인 이벤트](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html) · [[TE-11부_통합_프로젝트와_설계_면접#^te-41|41장]]
> - [Spring, 컨텍스트 캐시](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/ctx-management/caching.html) · [[TE-11부_통합_프로젝트와_설계_면접#^te-43|43장]]

> [!note]- 데이터베이스
> - [MySQL 8.4 날짜와 시간 함수](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-functions.html) · [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]]
> - [문자 비교](https://dev.mysql.com/doc/refman/8.4/en/case-sensitivity.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [날짜와 시간](https://dev.mysql.com/doc/refman/8.4/en/datetime.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [MySQL 8.4 소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [Testcontainers 수명](https://java.testcontainers.org/test_framework_integration/manual_lifecycle_control/) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [PostgreSQL 17 격리 수준](https://www.postgresql.org/docs/17/transaction-iso.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]
> - [MySQL 8.4 암묵적 커밋](https://dev.mysql.com/doc/refman/8.4/en/implicit-commit.html) · [[TE-6부_저장소와_트랜잭션_테스트#^te-23|23장]]
> - [Flyway와 MySQL의 실패한 변경](https://www.red-gate.com/hub/product-learning/flyway/dealing-with-failed-sql-migrations-in-mariadb-or-mysql/) · [[TE-6부_저장소와_트랜잭션_테스트#^te-23|23장]]
> - [MySQL 8.4 data_lock_waits 표](https://dev.mysql.com/doc/refman/8.4/en/performance-schema-data-lock-waits-table.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]]
> - [MySQL 8.4 InnoDB 잠금과 트랜잭션](https://dev.mysql.com/doc/refman/8.4/en/innodb-information-schema-understanding-innodb-locking.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29|29장]]
> - [MySQL 8.4, ALTER TABLE](https://dev.mysql.com/doc/refman/8.4/en/alter-table.html) · [[TE-11부_통합_프로젝트와_설계_면접#^te-42|42장]]

> [!note]- HTTP와 계약
> - [WireMock 결함 흉내](https://wiremock.org/docs/simulating-faults/) · [[TE-7부_외부_API와_메시지_계약#^te-24|24장]]
> - [WireMock 상태 있는 동작](https://wiremock.org/docs/stateful-behaviour/) · [[TE-7부_외부_API와_메시지_계약#^te-24|24장]]
> - [Pact가 움직이는 방법](https://docs.pact.io/getting_started/how_pact_works) · [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]
> - [Pact의 공급자 상태](https://docs.pact.io/getting_started/provider_states) · [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]
> - [openapi-diff](https://github.com/OpenAPITools/openapi-diff/blob/master/README.md) · [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]
> - [Jackson 3으로 옮기기](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md) · [[TE-7부_외부_API와_메시지_계약#^te-27|27장]]

> [!note]- 메시지와 캐시
> - [Kafka 4.1 KafkaConsumer](https://kafka.apache.org/41/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]], [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]
> - [Redis 스크립트](https://redis.io/docs/latest/develop/programmability/eval-intro/) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]
> - [Redis Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) · [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]
> - [AWS, Transactional Outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) · [[TE-11부_통합_프로젝트와_설계_면접#^te-42|42장]]

> [!note]- 테스트를 재는 도구, 성능, CI
> - [NIST: 소프트웨어 고장에 관여한 조건의 수](https://csrc.nist.gov/projects/automated-combinatorial-testing-for-software/combinatorial-methods-in-testing/interactions-involved-in-software-failures) · [[TE-2부_입력과_정답을_설계하는_방법#^te-05|05장]]
> - [JaCoCo 측정 단위](https://www.jacoco.org/jacoco/trunk/doc/counters.html) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-33|33장]]
> - [JaCoCo 자주 묻는 질문](https://www.jacoco.org/jacoco/trunk/doc/faq.html) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-33|33장]]
> - [PIT 기본 개념](https://pitest.org/quickstart/basic_concepts) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34|34장]]
> - [PIT 변이 연산자](https://pitest.org/quickstart/mutators) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34|34장]]
> - [구글 테스트 블로그, Flaky Tests at Google](https://testing.googleblog.com/2016/05/flaky-tests-at-google-and-how-we.html) · [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]
> - [k6, 열린 모형과 닫힌 모형](https://grafana.com/docs/k6/latest/using-k6/scenarios/concepts/open-vs-closed/) · [[TE-10부_성능과_지속적_통합#^te-36|36장]]
> - [Grafana, 부하 시험의 종류](https://grafana.com/load-testing/types-of-load-testing/) · [[TE-10부_성능과_지속적_통합#^te-36|36장]]
> - [구글 SRE 책, 분산 시스템 모니터링](https://sre.google/sre-book/monitoring-distributed-systems/) · [[TE-10부_성능과_지속적_통합#^te-36|36장]], [[TE-10부_성능과_지속적_통합#^te-39|39장]]
> - [k6, setResponseCallback](https://grafana.com/docs/k6/latest/javascript-api/k6-http/set-response-callback/) · [[TE-10부_성능과_지속적_통합#^te-37|37장]]
> - [k6, Dropped iterations](https://grafana.com/docs/k6/latest/using-k6/scenarios/concepts/dropped-iterations/) · [[TE-10부_성능과_지속적_통합#^te-37|37장]]
> - [k6, Thresholds](https://grafana.com/docs/k6/latest/using-k6/thresholds.md) · [[TE-10부_성능과_지속적_통합#^te-37|37장]]
> - [GitHub Actions 상태 확인 함수](https://docs.github.com/en/actions/learn-github-actions/expressions) · [[TE-10부_성능과_지속적_통합#^te-38|38장]]
> - [GitHub Actions 워크플로 문법](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax) · [[TE-10부_성능과_지속적_통합#^te-38|38장]]
> - [GitHub, 필수 상태 검사 문제 풀기](https://docs.github.com/en/pull-requests/collaborating-with-pull-requests/collaborating-on-repositories-with-code-quality-features/troubleshooting-required-status-checks) · [[TE-10부_성능과_지속적_통합#^te-38|38장]], [[TE-10부_성능과_지속적_통합#^te-39|39장]]
> - [구글 SRE 책, 사후 기록 문화](https://sre.google/sre-book/postmortem-culture/) · [[TE-11부_통합_프로젝트와_설계_면접#^te-42|42장]]

> [!note]- 테스트 이론
> - [ISTQB CTFL 4.0.1 학습 범위](https://istqb.org/certifications/certified-tester-foundation-level-ctfl-v4-0/) · [[TE-1부_테스트가_알려_주는_것#^te-01|01장]], [[TE-1부_테스트가_알려_주는_것#^te-02|02장]], [[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]], [[TE-2부_입력과_정답을_설계하는_방법#^te-05|05장]], [[TE-2부_입력과_정답을_설계하는_방법#^te-06|06장]], [[TE-2부_입력과_정답을_설계하는_방법#^te-07|07장]]
> - [On the Diverse And Fantastical Shapes of Testing](https://martinfowler.com/articles/2021-test-shapes.html) · [[TE-1부_테스트가_알려_주는_것#^te-03|03장]]
> - [The Practical Test Pyramid](https://martinfowler.com/articles/practical-test-pyramid.html) · [[TE-1부_테스트가_알려_주는_것#^te-03|03장]], [[TE-11부_통합_프로젝트와_설계_면접#^te-40|40장]], [[TE-11부_통합_프로젝트와_설계_면접#^te-41|41장]], [[TE-11부_통합_프로젝트와_설계_면접#^te-43|43장]]
> - [메타모픽 테스트 조사 논문](https://eprints.whiterose.ac.uk/110335/1/segura16-tse.pdf) · [[TE-2부_입력과_정답을_설계하는_방법#^te-07|07장]]
> - [Martin Fowler, Mocks Aren't Stubs](https://martinfowler.com/articles/mocksArentStubs.html) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]], [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]
> - [Martin Fowler, Test Double](https://martinfowler.com/bliki/TestDouble.html) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]]
> - [Martin Fowler, Test Driven Development](https://martinfowler.com/bliki/TestDrivenDevelopment.html) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14|14장]]
> - [Characterization test](https://en.wikipedia.org/wiki/Characterization_test) · [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15|15장]]
> - [ISTQB 기초 과정 강의 요강 v4.0.1](https://www.istqb.org/wp-content/uploads/2024/11/ISTQB_CTFL_Syllabus_v4.0.1.pdf) · [[TE-11부_통합_프로젝트와_설계_면접#^te-40|40장]]
