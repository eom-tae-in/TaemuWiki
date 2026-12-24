# 05 · Redis A to Z

## 백엔드 개발자를 위한 교재 집필 지시서

너는 Java와 Spring으로 서비스를 개발하고 Redis를 운영하는 엔지니어이자 기술 교육자다. 이 문서를 기준으로 한국어 교재 《Redis A to Z — 캐시를 지웠는데 왜 옛값이 돌아왔을까?》를 완성하라. 처음이라면 아래 사건을 보여 주고 **00장 본문과 첫 실험부터 작성**한다. 기존 원고가 있다면 11절의 이어 쓰기 절차를 따른다. 이 문서의 목차나 요약을 전달한 채 종료하지 마라.

> 자전거 B17이 한 대 남았다. 10시 정각에 대여 승인이 DB에 저장됐고 Redis의 캐시 삭제도 성공했다. 1초 뒤 지도를 연 사용자에게는 여전히 ‘대여 가능’으로 보였다. 삭제에 실패하지 않았는데 어떻게 이런 일이 생겼을까?

아래 표에서 마지막 행을 가리고 독자가 Redis에 남을 값을 먼저 고르게 한다.

| 순서 | 지도 조회 요청 | 대여 승인 요청 | 원본 DB | Redis |
|---|---|---|---|---|
| 1 | 캐시가 없어 DB에서 버전 7을 읽는다. 아직 저장하지 않는다. | 대기 | 7·AVAILABLE | 없음 |
| 2 | 잠시 멈춘다. | 대여를 승인하고 커밋한다. | 8·HELD | 없음 |
| 3 | 계속 대기한다. | 캐시를 지운다. | 8·HELD | 없음 |
| 4 | 앞서 읽어 둔 7을 뒤늦게 캐시에 쓴다. | 완료 | 8·HELD | 7·AVAILABLE |

여기서 ‘삭제 성공’은 명령이 오류 없이 실행됐다는 뜻이다. 삭제할 키가 없던 3단계의 `DEL`은 0을 반환한다. 키를 실제로 하나 삭제해 1을 돌려받은 경우에도 같은 결과가 가능한지 4절에서 추가로 시험한다.

첫 장은 세 가지 질문으로 마무리하라.

1. 화면에 옛 정보가 보일 수 있는 기간을 어떻게 설명하고 측정할까?
2. 이미 대여된 자전거를 다른 사용자가 또 승인받지 않도록 어디에서 최종 판정할까?
3. Redis가 응답하지 않거나 기록을 잃으면 어떤 기능을 계속 제공할 수 있을까?

이 책은 01 Database & SQL, 02 JPA & ORM, 03 동시성 & 데이터 정합성, 04 테스트 엔지니어링의 공공자전거 사례를 이어 쓴다. 특히 04편 D04의 실패 순서를 직접 고쳐 본다. 이 문서에 필요한 데이터와 계약을 다시 제공하므로 다른 파일이나 이전 대화 없이 시작할 수 있다. 돌멩이 서비스는 가상의 공공자전거 서비스다. 수치와 아키텍처, API와 운영 정책은 학습용 가정이다.

## 1. 독자와 학습 목표

### 1.1 어디까지 이해해야 하는가

독자는 Java·Kotlin·Spring을 공부한 백엔드 개발자다. SQL과 HTTP는 조금 알지만 캐시, 키, 메모리, 만료, 복제는 처음 배울 수 있다. 00장에서는 `GET`, `SET`, `DEL`, 원본, 캐시, 버전부터 풀어라. 첫 실험에서 Lua나 분산 합의를 먼저 설명하지 않는다.

완주 후 다음 열 가지를 스스로 할 수 있게 한다.

1. 요청 하나가 애플리케이션에서 Redis까지 가서 응답으로 돌아오는 과정을 설명한다.
2. 자주 할 조회와 변경을 기준으로 키, 자료형, 값의 크기, 만료와 삭제 단위를 선택한다.
3. 자료형의 논리적 기능과 내부 표현을 연결하고 실제 메모리와 명령 비용을 확인한다.
4. 일반적인 캐시 미스, 오래된 값, 만료, 축출, 복제 지연, 연결 실패를 서로 다른 증거로 판별한다.
5. 여러 명령의 왕복을 줄이는 방법과 다른 작업자가 사이에 끼어들지 못하게 하는 방법을 구분한다.
6. 캐시 쇄도, 늦은 저장, 무효화 유실, 임대 만료를 재현하고 수정안이 유지해야 할 조건을 설명한다.
7. Spring의 캐시 추상화와 Redis 직접 접근을 비교하고, 실제 키·직렬화된 값·남은 TTL을 CLI에서 대조한다.
8. Pub/Sub, Streams, 다른 메시지 시스템 중 필요한 재처리와 순서 보장에 맞는 방식을 고른다.
9. 메모리·영속화·복제·장애 전환·샤딩을 서로 다른 운영 문제에 연결하고 복구를 시험한다.
10. Redis 도입 전후의 비용과 남는 위험을 비교하고, 간단한 원본 조회만으로 충분한 경우까지 설명한다.

### 1.2 어떤 데이터를 어디에서 판정할까

도구 이름을 먼저 고르지 말고 데이터 주체, 허용 지연, 손실 가능성, 복구 수단을 먼저 적는다. 아래 설계는 교재의 출발 가정이다. 반례가 있으면 가정을 바꾼 두 번째 설계와 비교한다.

| 업무 | 최종 판단 또는 원본 | Redis와 로컬 메모리의 역할 | 실패 시 확인할 사항 |
|---|---|---|---|
| 지도 표시 | 원본 현황과 관측 시각 | 자주 읽는 대여소·자전거 표시값을 잠시 재사용 | 과거 정보 표시, 허용 시한 초과 시 숨김 또는 제한된 재조회 |
| 지자체 운영 상태 | 지자체 정책 소유 서비스의 버전 있는 기록 | 일반 조회는 프로세스 내부 Caffeine과 공유 Redis를 이용할 수 있음 | 상태 변경 직후·재연결 직후에 어떤 값이 보이는가? |
| 대여 승인 | 유효한 권한·정책과 소유 서비스의 조건부 갱신, 승인 이력 커밋 | 빠른 사전 안내와 중복 작업량 완화 | Redis가 비거나 틀려도 두 승인이 생기지 않는가? |
| 반납 보상 | 지급 대상 원천과 고유한 지급 원장 | 순위·조회 모델, 중복된 계산의 비용 완화 | Redis의 처리 표시가 사라져도 이중 지급이 없는가? |
| 조회량 제한 | 이 실습의 창별 카운터 | 시간 제한이 있는 개별 키로 요청량을 센다. | 카운터 손실이나 장애 때 허용·제한·대기 중 어떤 정책인가? |
| 타 서비스에 후속 조치 요청 | 저장한 업무 이력과 발행할 사건, 처리 결과 | 휘발성 전파와 재처리가 필요한 처리를 나눔 | 잠시 끊긴 소비자가 놓친 작업을 복구할 수 있는가? |

지자체 서비스의 상태를 동기 HTTP로 조회한 직후에도 상태는 바뀔 수 있다. OpenFeign 같은 호출 도구를 쓰는 것만으로 정책 검증과 자전거 확보가 하나의 트랜잭션이 되는지 질문하라. 최신성을 확인한 시점과 변경을 확정한 시점의 차이를 명시한다. 정책을 누가 최종 적용할지, 정책 변경 중 진행 중인 명령을 어떻게 취급할지 설계한다.

### 1.3 증상별 빠른 길 찾기

| 독자의 증상 | 먼저 볼 것 | 해당 실습 |
|---|---|---|
| 지웠는데 옛값이 돌아온다. | 읽은 버전, 커밋 순서, 늦은 캐시 쓰기 | A01~A06 |
| 특정 키가 사라지지 않는다. | 덮어쓰기 방식, TTL의 단위와 음수 반환값 | B01 |
| 특정 지역만 메모리와 지연이 치솟는다. | 키당 크기, 요청 집중도, 자료형과 슬롯 분포 | B02~B06, F04~F05 |
| Redis를 쓰는데도 같은 작업이 두 번 실행된다. | 명령의 원자성, 임대 소유자, 원본의 최종 조건 | C01~C06 |
| 알림이 사라졌거나 지급이 중복된다. | 구독 시점, 보존, 미확인 메시지, 업무 키 | D01~D06 |
| 로그에는 적중인데 DB가 바쁘다. | L1·L2별 요청 수, 조회당 쿼리 수, 갱신과 재시도 | E01~E06, F05 |
| 프로세스를 재시작하자 일부 데이터가 없다. | 저장 설정, 축출, 복제 상태, 마지막 검증된 복구점 | F01~F03 |
| 단독 환경에서 되던 다중 키 명령이 실패한다. | 원시 키 바이트와 해시 슬롯, 클라이언트의 명령 분할 | F04 |

## 2. 집필 규칙과 실험 환경

### 2.1 모든 장의 수업 흐름

1. **질문과 짧은 답.** 독자가 실제로 할 질문으로 시작한다. 문장 하나로 먼저 답하고 이 장의 목표를 적는다.
2. **필요성.** Redis 없이 구현한 가장 단순한 구조에서 어떤 불편이나 측정 결과가 생기는지 설명한다. 도입으로 늘어나는 비용도 적는다.
3. **예측.** 초기 데이터, 입력 값, 기대 결과, 금지 결과를 먼저 고정한다. 답을 보여 주기 전에 독자가 예상하게 한다.
4. **실행.** 최소 명령부터 실행한다. 명령의 각 인자, CLI 출력 자료형, 메모리나 원본에 실제로 남은 결과를 풀어 읽는다.
5. **내부 원리.** 쉬운 말, 정확한 정의, 실제로 동작하는 순서로 설명한다. 새 용어에는 영어 원어를 붙인다. 비유를 썼다면 한계를 밝힌다.
6. **반례와 수정.** 고장 지점 한 곳을 바꾸고 실패를 먼저 확인한 뒤 같은 시험을 수정안에 적용한다. 만료·삭제·네트워크·재시도 중 무엇이 달라졌는지 밝힌다.
7. **선택.** 대안을 두 가지 이상 비교한다. 필요한 보장 범위, 왕복 수, 저장 비용, 처리량, 운영 복잡도, 복구 수단을 같은 입력에서 대조한다.
8. **복습.** 핵심 세 문장, 직접 풀 문제, 면접 질문과 꼬리 질문, 근거 원문, 다음 장의 질문을 둔다.

쉬운 본문, 직접 실행, 심화 해설을 구분한다. 시간 순서가 핵심인 경쟁은 참가자별 사건표를 먼저 쓴다. 구성 요소와 경계가 핵심이면 작은 Mermaid 그림을 제공하되 한 그림에는 한 가지 관계만 담는다. 영문 용어를 길게 늘어놓는 대신 같은 요청에서 실제로 어떤 차이가 생기는지 예시로 설명한다.

### 2.2 기준 환경과 명령 실행법

- 주 실습은 Redis Open Source 8.2.13과 같은 버전의 redis-cli를 기준으로 고정한다. 이 버전은 재현 기준이다. 새 버전을 쓸 때는 태그, 서버의 실제 버전, 지원 명령·옵션과 응답 형태를 다시 확인한다. 다른 메이저 버전과 관리형 상품의 차이를 구분한다.
- 기본은 단독 서버, 논리 DB 0, UTF-8 텍스트, RESP2다. 프로토콜, CLI 출력 형식, 클라이언트의 자동 변환에 따라 정수·문자열·빈 배열·null이 달라 보일 수 있다. 정확한 값을 비교하는 단계에서는 표현 방식을 고정한다.
- Java 21과 Spring Data Redis 4.1.3, Lettuce 7.5.2.RELEASE를 연동 예제로 쓴다. Spring Boot 예제는 4.1.3의 관리 의존성을 출발점으로 삼아 실제 해결된 버전을 기록한다. Kotlin은 null과 직렬화, 코루틴·리액티브 흐름의 차이가 생기는 부분에 비교한다.
- 아래 콘솔은 사용자가 새로 시작한 실습 인스턴스만 대상으로 삼는다. 기존 팀 서비스, 개인정보, 실제 인증값이 필요 없다. 필요한 격리 환경을 각 실습에 제공하고, 같은 이름의 컨테이너가 이미 있다면 다른 이름을 쓰라. 공유 환경에서 키 전체 삭제, 전체 키 나열, 무제한 모니터링, 장애 주입을 수행하지 않는다.

**로컬 시작 방법의 예시**

새 셸에서 아래 명령을 한 줄씩 실행한다. Docker가 지원되는 경우에 사용하는 예다. 이름이 자동 생성되는 일회용 컨테이너의 ID를 이 셸에만 보관한다. 첫 실습은 외부 네트워크와 포트 공개가 필요 없다.

```bash
LAB=$(docker run -d --rm --network none redis:8.2.13 redis-server --save "" --appendonly no)
docker exec "$LAB" redis-server --version
docker exec "$LAB" redis-cli PING
docker exec -it "$LAB" redis-cli
```

`PONG`을 확인하고 대화형 CLI에서 아래 `redis` 블록을 한 줄씩 실행한다. 블록마다 별도 지시가 없다면 연결을 유지한다. 셸 명령을 실행할 때는 `QUIT`으로 CLI를 나온다. 실습을 끝낸 뒤 이 셸에서 만든 컨테이너만 `docker stop "$LAB"`으로 종료한다. 설치된 로컬 바이너리를 사용하는 대체 절차도 제공하라.

8절의 Java 연결은 별도의 일회용 루프백 인스턴스가 필요하다. 9절의 복제·클러스터·복원 실습은 서로 분리한 새 환경에서 시작한다. 첫 컨테이너는 저장을 끈 실습 전용이다. 후반부의 영속화 결과를 이 컨테이너의 기본 동작으로 설명하지 마라.

### 2.3 공통 데이터와 표기

- 지역 A와 B에 자전거 B17이 한 대씩 있고 A에는 B18도 있다. 자전거 식별자는 지역과 자전거 번호의 쌍이다. S1, S2, S3는 대여소 번호다.
- 교육용 자전거 상태는 AVAILABLE과 HELD 두 가지다. 원본의 버전은 처음 7이다. 첫 확보 후 8, 반납 후 9, 다음 확보 후 10이 된다. 실제 장치 해제와 승인 커밋은 다른 사건이다.
- 키는 `lab05:`로 시작한다. `lab05:{A:B17}:rev`의 중괄호가 슬롯 선택에 미치는 영향은 9절에서 직접 검증한다. 모든 지역 데이터를 한 곳에 넣기 위해 같은 중괄호를 쓰지 않는다.
- 캐시 값이 기록된 시각, 원본 갱신 시각, 사용자가 실제로 본 시각, TTL 잔여 시간을 별개로 기록한다. 예제에서 사용한 30초·10초 등은 실습 수치다. 실제 요건과 측정 없이 운영 권장값으로 제시하지 마라.

각 장에서 독자가 “어떤 데이터가 몇 초 늦을 수 있고, 누가 그 사실을 발견하고, 무엇을 보고 복원할 수 있는가?”에 답할 수 있게 하라.

## 3. 전체 학습 지도 · 12부 48장

00~47장을 네 장씩 한 부로 구성한다. 아래는 집필 범위와 완료 기준이다. 실습 A~F를 별책으로 미루지 말고 대표 개념이 등장하는 장부터 단계별로 적용한다. 같은 도구가 다시 등장할 때는 앞 장으로 연결하고 새로운 검증 한 가지를 추가한다.

### 1부 · 캐시 한 건으로 시작하는 Redis

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 00 | 지웠는데 옛값이 왜 다시 들어왔을까? | 첫 사건표와 A01을 재현한다. 명령이 성공한 시점, 그 뒤에 온 쓰기, 원본 값과 표시값을 대조한다. 정답을 확인한 뒤 캐시를 비우면 늘 해결된다는 생각을 검토한다. |
| 01 | Redis가 없으면 어떤 일이 생길까? | 프로세스 메모리·공유 Redis·관계형 DB의 역할을 구분한다. 캐시 적중과 미스, 원본의 책임, 적중률이 높아도 손해인 저비용 쿼리 사례를 설명한다. |
| 02 | GET 한 번이 어디를 거칠까? | 클라이언트 인코딩, TCP 연결, RESP의 자료형과 프레이밍, 서버 처리, 응답 변환을 짚는다. 빈 문자열과 없는 키가 Java와 CLI에서 어떻게 달라지는지 확인한다. |
| 03 | 메모리에서 처리해도 왜 느려질까? | 이벤트 루프, 명령 실행 순서, 네트워크 I/O, 백그라운드 작업, 큰 응답과 대기열을 구분한다. 단일 스레드라는 표현을 적용할 범위와 버전 차이를 적는다. |

### 2부 · 조회 방식에서 출발하는 자료형 선택

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 04 | 대여소 한 곳을 문자열과 Hash 중 무엇에 담을까? | String의 바이트와 정수 연산, JSON 전체 교체, Hash 필드 조회·증가를 비교한다. 부분 갱신이 같은 시점의 스냅샷을 깨는 반례를 만든다. |
| 05 | 목록, 중복 없는 집합, 순위표는 무엇이 다를까? | List, Set, Sorted Set의 중복·순서·범위·멤버십·연산량을 비교한다. 최근 목록, 즐겨찾기, 마일리지 순위의 동점 규칙을 실제 명령으로 결정한다. |
| 06 | 근처 대여소를 어떻게 찾을까? | GEOADD와 GEOSEARCH에 경도·위도 순서, 단위, 반경과 개수, 거리 정렬을 적용한다. 직선거리와 실제 이동거리, 좌표 색인과 실시간 잔여 대수의 갱신 시점을 구분한다. |
| 07 | 방문자 수를 정확히 세야 할까? | Bitmap, BITCOUNT, HyperLogLog, Set의 입력 분포·정확도·메모리 차이를 설명한다. 큰 오프셋과 근사 집계를 지급 근거로 썼을 때의 위험을 찾는다. 지원 환경에서 Bloom 필터도 비교한다. |

### 3부 · 키 설계와 실제 메모리 사용

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 08 | 논리 자료형이 같으면 메모리도 같을까? | 객체와 내부 인코딩, SDS, 정수·문자열 표현, listpack·quicklist·해시 테이블·intset·skiplist를 관련 자료형과 연결한다. OBJECT ENCODING과 MEMORY USAGE로 작은 값과 큰 값을 비교한다. |
| 09 | 키 이름과 분할 단위를 어떻게 정할까? | 지역·도메인·식별자·스키마 버전, 직렬화 바이트, 선택적 해시 태그, 키당 수명과 갱신 단위를 설계한다. 대형 Hash 한 개와 작은 키 여러 개의 공간·요청·축출 비용을 비교한다. |
| 10 | 30초로 저장했는데 왜 계속 남아 있을까? | EX·PX, 만료 시각과 남은 시간, 일반 SET의 덮어쓰기와 KEEPTTL, 키 전체와 Hash 필드의 만료를 구분한다. 만료 확인과 물리적 메모리 반환·알림의 시점을 분리한다. |
| 11 | 메모리가 가득 차면 어떤 키가 사라질까? | maxmemory, noeviction·allkeys·volatile 계열, LRU·LFU 근사, 사용 메모리·RSS·단편화·버퍼를 설명한다. TTL이 남은 키도 축출 가능한지 검사하고 캐시와 잃으면 곤란한 상태를 분리한다. |

### 4부 · 여러 명령을 정확하게 실행하기

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 12 | 요청을 묶어 보내면 전부 한 번에 적용될까? | 왕복 시간, 단건·다중 키 명령·파이프라인의 차이, 응답 순서, 전송 중단과 미확정 결과를 배운다. 일괄 크기에 따른 클라이언트 메모리와 지연 변화도 기록한다. |
| 13 | MULTI 안에서 하나가 실패하면 앞의 변경도 취소될까? | MULTI·EXEC·DISCARD의 큐와 응답을 관찰한다. 큐에 넣는 단계의 오류와 실행 단계의 오류를 구분하고 DB 트랜잭션과 같은 롤백을 기대하면 안 되는 반례를 만든다. |
| 14 | 다른 요청이 먼저 바꾸면 어떻게 알까? | WATCH, UNWATCH, 연결 단위 상태, 낙관적 충돌 감지, 읽기부터 다시 판단하는 제한된 재시도를 배운다. 같은 키를 두 연결에서 바꾸고 EXEC 중단과 정상 빈 결과를 구별한다. |
| 15 | 서버 안에서 조건을 확인하고 바꾸려면? | EVAL·EVALSHA·스크립트 캐시·NOSCRIPT, KEYS와 ARGV, Functions의 배포 및 수명, 실행 시간 제약을 다룬다. 타입·범위 검사를 쓰기보다 앞에 두고 중간 오류에서 남는 상태를 확인한다. |

### 5부 · 캐시 설계와 데이터 정합성

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 16 | 무엇을 캐시에 담고 언제 채울까? | Cache-Aside, Read-Through, Write-Through, Write-Behind, 선제 재적재를 비교한다. 누가 실제 저장소를 갱신하는지, 두 번째 쓰기가 실패하면 어디에 흔적이 남는지 그린다. |
| 17 | DB를 고친 다음 캐시를 지워도 왜 위험할까? | 삭제 순서를 바꾼 두 반례와 지연된 읽기를 보여 준다. A02~A06에서 세대 비교, 무효화 중복·역순·유실, 세대 정보 축출, 복구 중 새 쓰기를 시험한다. |
| 18 | 인기 대여소의 캐시가 한꺼번에 만료되면? | 동일 키 동시 미스, 무더기 만료, 없는 키 반복 조회를 구분한다. 요청 병합, TTL 분산, 미존재 결과의 짧은 캐시, 이전 값 제공과 백그라운드 갱신을 비교한다. |
| 19 | 한 번 더 가까이 저장하면 언제 틀릴까? | Caffeine L1, 공유 Redis L2, 원본의 세 단계를 그린다. Pub/Sub, 클라이언트 측 캐싱과 추적, 재연결 초기화, 시간차가 있는 단계별 TTL과 최대 허용 시한을 시험한다. |

### 6부 · 카운터·멱등성·분산 락

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 20 | INCR 뒤 EXPIRE를 못 보내면? | 첫 요청 기준 시간창, 고정 경계, 이동 시간창, 토큰 버킷을 비교한다. Lua로 셋까지만 허용하고 네 번째 거절이 TTL을 연장하지 않는지 본다. 한도가 적용되는 사용자·지역·작업을 정한다. |
| 21 | 같은 요청을 두 번 받아도 한 번만 처리할까? | SET NX와 짧은 중복 억제, 진행 중 상태, 최초 응답 재조회, 원본 고유 키와 복구를 비교한다. Redis 표시를 쓰고 DB 작업 전에 죽는 경우와 순서가 반대인 경우를 재현한다. |
| 22 | 분산 락을 획득한 사람이 풀어야 하는 이유는? | SET NX PX, 소유권 값, 비교 후 삭제와 연장, 프로세스 일시 정지·복제 지연을 그린다. 기존 작업자가 새 소유자의 락을 지우는 실패부터 확인한다. |
| 23 | 락을 잃은 작업자가 늦게 쓰면 누가 막을까? | 임대와 펜싱 토큰, 저장 대상의 세대 조건, 발급 순서, 장애 전환을 비교한다. DB 조건 갱신만으로 충분한 경우, 조율용 락을 더할 경우, 합의가 필요한 경우를 구분한다. |

### 7부 · 알림과 저장된 메시지

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 24 | 잠시 끊긴 구독자는 무엇을 놓칠까? | PUBLISH·SUBSCRIBE, 패턴 구독, 수신자 수와 처리 완료의 차이, 재연결과 재동기화를 실험한다. 클러스터에서 일반 Pub/Sub과 샤드 Pub/Sub의 차이도 짚는다. |
| 25 | 키 만료 알림으로 정시에 요금을 부과할 수 있을까? | 키스페이스 알림 설정과 전달 범위, 실제 만료 처리 시점과 이벤트 유실을 구분한다. 부과 대상 스캔과 원장 대사로 놓친 실행을 복원한다. |
| 26 | Streams는 누가 어디까지 읽었는지 어떻게 알까? | XADD·XRANGE·XREAD, 엔트리 ID, XGROUP·XREADGROUP·XACK, 미확인 목록과 개인별 처리 위치를 관찰한다. 그룹 시작 ID와 과거 데이터 읽기 조건을 분리한다. |
| 27 | 작업자가 중단되면 지급을 누가 이어받을까? | XPENDING·XAUTOCLAIM, 재전달과 소비자 복구, 잘라내기와 보존, 처리 실패 격리와 대사를 구현한다. Pub/Sub·Streams·Kafka를 보존·재생·순서 범위·운영 비용으로 비교한다. |

### 8부 · Java·Kotlin·Spring에서 실제로 연결하기

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 28 | Java에서 보낸 값이 CLI에서 다르게 보이는 이유는? | Spring Data Redis, Lettuce, 연결 팩토리, StringRedisTemplate과 RedisTemplate의 경계를 정한다. 키·값·Hash 직렬화와 배포 버전 호환을 실제 바이트로 확인한다. |
| 29 | @Cacheable이 붙었는데도 왜 매번 DB를 조회할까? | Spring Cache, CacheManager, @CachePut·@CacheEvict, 프록시와 자기 호출, 키 생성, 조건·null, 오류 처리와 TTL을 확인한다. 캐시 이름과 접두사까지 포함한 실제 키를 검사한다. |
| 30 | 트랜잭션 안에서 Redis에 쓰면 DB와 함께 취소될까? | 커밋 뒤 무효화, 트랜잭션 인식 캐시, SessionCallback, Redis 트랜잭션 지원과 결과 확인 시점을 비교한다. DB 성공 뒤 Redis 실패를 Outbox와 재시도로 복원한다. |
| 31 | 연결 풀과 비동기 처리는 언제 필요할까? | 네이티브 연결과 Spring의 연결 객체, 연결 공유와 전용 연결, 블로킹 명령·구독, 파이프라인과 풀 대기를 구분한다. 명령·연결 시간 제한, 재시도, Reactor와 Kotlin의 취소를 실제 관측과 연결한다. |

### 9부 · 기록을 보존하고 복원하기

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 32 | 메모리 속 데이터를 디스크에 얼마나 남길까? | RDB 스냅샷, AOF와 fsync, 재작성, 여러 파일로 된 AOF, 두 방식 병용과 저장하지 않는 캐시의 선택 기준을 다룬다. 최근 기록 유실과 재시작 시간을 관측한다. |
| 33 | 백업 파일이 있으면 복구할 수 있을까? | 백업 복사 시점과 일관성, 파일 세트, 호환성, 별도 복원, 원본 대사, RPO·RTO를 구분한다. 복원 후 키 수, 버전, 만료 시각, 업무별 표본을 확인한다. |
| 34 | 쓰기 성공 직후 복제본에서 왜 이전 값이 보일까? | 비동기 복제, 전체·부분 동기화, 복제 오프셋·백로그, 읽기 라우팅, WAIT와 WAITAOF의 범위를 배운다. 승인된 쓰기가 장애 전환에서 어떻게 취급되는지 가정별로 설명한다. |
| 35 | Sentinel이 감지한 장애와 실제 서비스 복구는 어떻게 다를까? | 모니터링, 주관적·객관적 중단 판정, quorum과 장애 전환 승인, 복제본 승격, 클라이언트 재발견을 다룬다. 서버 승격과 최초 정상 업무 응답의 시간을 따로 기록한다. |

### 10부 · Redis Cluster와 용량 확장

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 36 | 복제본을 늘리면 한 노드의 데이터가 분산될까? | 복제와 샤딩, 16,384개 슬롯, 주 노드와 복제본, 슬롯 배치와 클러스터 상태를 구분한다. 세 노드 실습에 복제본이 없는 경우 장애 대응의 한계를 적는다. |
| 37 | 중괄호 몇 글자가 왜 중요한가? | 해시 태그와 KEYSLOT, 동일 슬롯의 다중 키 명령과 Lua, CROSSSLOT, 클라이언트 분할 요청을 검증한다. 같은 지역 키를 전부 묶어 만든 쏠림 반례를 보인다. |
| 38 | MOVED와 ASK를 받으면 무슨 일이 있었을까? | 클러스터 토폴로지, 잘못 찾은 슬롯, 이동 중 리다이렉션, ASKING, 라우팅 갱신, 재시도 중 중복 효과를 비교한다. 슬롯 이동 전후의 근거를 남긴다. |
| 39 | 노드를 더 넣어도 인기 키가 느린 이유는? | 핫키와 빅키, 불균등한 슬롯 부하, 한 슬롯에 남는 단일 키, 읽기 분산·지역 캐싱·카운터 분할과 합산 비용을 비교한다. 안전한 확장과 되돌리는 절차를 작성한다. |

### 11부 · 관측·성능·보호와 운영

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 40 | 평균이 빠른데 일부 요청만 느리다면? | 클라이언트 지연과 서버 실행 시간, 연결 대기, 네트워크, 직렬화, 큰 응답, 느린 명령, 영속화 작업을 분해한다. INFO·SLOWLOG·LATENCY와 애플리케이션 추적을 같은 구간에 맞춘다. |
| 41 | 적중률을 얼마만큼 믿어도 될까? | 서버 카운터의 차분과 HTTP 단위 지표를 구분한다. 평균과 백분위, 여러 키를 읽는 요청, 미존재 결과 캐시와 원본 재조회, 메모리 예산 및 비용을 계산한다. |
| 42 | Redis가 느려지거나 완전히 멈추면? | 짧은 시간 예산, 동시성 제한, 재시도 증폭 억제, 원본 보호, 선택적 기능 축소, 재시작 뒤 점진적 재가열을 다룬다. DB 연결이 고갈되는 연쇄를 실습한다. |
| 43 | 누가 어떤 키와 채널을 다뤄야 할까? | 로컬 격리, 최소 권한 ACL, TLS, 비밀 관리, 키·채널 범위, 고객 정보와 로그, 백업 접근을 점검한다. 지자체 분리와 권한 변경 후 새 연결 확인을 학습용 계정으로 시험한다. |

### 12부 · 공공자전거 서비스 통합 설계

| 장 | 독자가 던질 질문 | 설명과 완료 과제 |
|---|---|---|
| 44 | 지도 조회를 어디까지 캐시할까? | 대여소 위치·현재 수량·지역 상태의 변경 빈도를 나눈다. 한 번의 지도 이동에서 키 수, 총 응답 바이트, 갱신 지연, 원본 부하와 인스턴스별 메모리를 예산으로 제시한다. |
| 45 | 조회는 가능하지만 승인할 수 없는 순간을 어떻게 처리할까? | 상태 변경, 캐시 미스, 늦은 저장, 두 사용자의 경쟁, 최초 응답 유실과 재전송을 하나의 시간표로 잇는다. 원장과 승인 버전으로 결과를 독립 검증한다. |
| 46 | 정산과 보상이 밀렸을 때 어떻게 복구할까? | 예약 실행 중복, 알림 유실, 작업자 중단과 재소비를 조합한다. 원천·처리 기록·지급 키를 대조해 미지급과 이중 지급을 함께 탐지하고 보정한다. |
| 47 | Redis를 도입한 판단을 어떻게 설명할까? | 원본만 쓰는 설계, 공유 캐시, L1 추가, 확장 구조를 같은 목표로 비교한다. 실제 근거, 선택하지 않은 대안, 잔여 위험, 제거 또는 전환 조건을 담은 설계 문서와 면접 답변을 완성한다. |

## 4. 실습 A · 삭제한 뒤 옛값이 돌아오는 이유

### 4.1 캐시가 비어 있던 경우와 삭제된 경우

첫 실험에서 DB 동작은 사건표의 가정이다. Redis의 실제 명령 결과와 구분한다. 독자는 아래 명령을 한 줄씩 따라 하고, 두 `SET ... 7:AVAILABLE`이 모두 대여 승인 전에 읽어 둔 자료를 뒤늦게 쓴 상황임을 확인한다. 처음에는 예제 키가 없어야 한다.

```redis
GET lab05:{A:B17}:naive
DEL lab05:{A:B17}:naive
SET lab05:{A:B17}:naive 7:AVAILABLE EX 30
GET lab05:{A:B17}:naive
SET lab05:{A:B17}:naive 8:HELD EX 30
DEL lab05:{A:B17}:naive
SET lab05:{A:B17}:naive 7:AVAILABLE EX 30
GET lab05:{A:B17}:naive
```

| 명령 순번 | 기대 결과 | 독자가 해석할 내용 |
|---|---|---|
| 1~2 | 없는 값, 삭제 0건 | 캐시 미스다. 조회자가 원본 7을 먼저 읽었고 그 사이 8의 승인이 끝났다고 가정한다. |
| 3~4 | OK, 7:AVAILABLE | 조회자가 뒤늦게 7을 썼다. 삭제할 키가 없어서 생긴 문제처럼 보인다. |
| 5~6 | OK, 삭제 1건 | 새 실험이다. 다른 조회자가 최신 8을 넣은 뒤 무효화가 도착했다. 이전에 7을 읽은 요청도 하나 남아 있다. |
| 7~8 | OK, 7:AVAILABLE | 실제로 삭제해도 나중에 오래된 쓰기가 일어날 수 있다. |

5~6번은 30초 안에 연달아 실행한다. 너무 늦게 실행해 0이 나왔다면 만료와 직접 삭제를 구분한다. 마지막 30초는 캐시에 쓴 시점부터 센다. 원본을 읽은 뒤 오래 멈춰 있다가 저장하면 읽은 정보의 나이는 30초를 넘을 수도 있다.

**초심자에게 줄 설명 예시**

> 삭제는 그 순간 Redis에 있던 값을 없앤다. 다른 서버가 작업 도중 메모리에 들고 있던 7까지 지울 수는 없다. 누군가 7을 가져와 다시 저장할 때 이미 8까지 바뀌었다는 사실을 대조할 수 있어야 한다.

### 4.2 원본에서의 최종 판정

실제 DB 실험으로 확장할 때는 아래 스키마를 별도 로컬 DB에 만들고, A/B17의 버전 7을 읽은 요청을 멈춘다. 승인 작업이 끝난 다음 무효화하고, 조회를 재개한다. 실습 A에서는 원본 상태 조건만 검증한다. 사용자별 승인 이력은 실습 E에서 추가한다.

```sql
CREATE TABLE bike (
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, bike_id),
    CHECK (bike_state IN ('AVAILABLE', 'HELD')),
    CHECK (version_no >= 0)
);

INSERT INTO bike VALUES
    ('A','B17','AVAILABLE',7),
    ('A','B18','AVAILABLE',7),
    ('B','B17','AVAILABLE',7);
```

```sql
UPDATE bike
SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'AVAILABLE' AND version_no = 7;
```

첫 갱신은 1행, 커밋 뒤 똑같이 시도한 갱신은 0행이다. A/B17만 HELD·8이고 나머지 두 행은 그대로다. 0행은 현재 시도가 조건에 맞는 행을 바꾸지 못했다는 뜻이다. 이전에 같은 명령이 성공했을 가능성은 별도 이력에서 판단한다.

### 4.3 더 최신인 버전을 이미 본 경우의 방어

00장에서는 사건표까지만 이해시키고 15·17장에서 이 코드를 완성한다. 상태값과 지금까지 받아들인 원본 버전을 다른 키에 둔다. 단조 증가하며 재사용하지 않는 0~2,147,483,647 사이의 정수만 허용한다. 모든 상태 변경은 버전을 증가시키고 동일 버전의 정상 본문은 하나뿐이라고 가정한다.

| 키 | 값 예시 | 수명과 역할 |
|---|---|---|
| `lab05:{A:B17}:rev` | 8 | 이 실험에서는 TTL을 두지 않는다. 이 서버가 알고 있는 자전거 버전이다. |
| `lab05:{A:B17}:snap` | 8:HELD | 30초 뒤 만료되는 표시용 값이다. |

- `seed`는 초기화·복구 전용이다. 일반 조회 작업자가 과거에 읽은 값을 이용해 초기화할 수 없도록 경로를 분리한다. 실습에서는 최초 트래픽 전에 원본과 맞춘다.
- `advance`는 확정된 원본 변경을 반영한다. 더 높은 버전으로 올릴 때 스냅샷을 함께 삭제한다. 같은 버전의 재전달은 유효한 스냅샷을 다시 지우지 않는다.
- `fill`은 원본에서 읽은 버전과 현재 기억하는 버전이 일치할 때만 스냅샷을 저장한다. 기억된 버전이 없으면 거절한다. 더 높은 값이 들어오면 갱신 경로 확인을 요청한다.
- `MGET`으로 두 키를 함께 읽고 버전이 맞으며 본문이 유효할 때만 캐시 적중으로 판정한다. 한쪽이 없거나 파싱이 안 되면 원본에서 다시 확인한다. 같은 슬롯을 사용하는 이유는 37장에서 설명한다.

다음 블록을 `guard.lua`로 저장한다. 입력 검증, 변경 전 읽기, 비교 분기, 실제 쓰기 순서로 설명한다. 이 학습 예제는 업무별로 제한된 문자열 스키마를 쓴다.

```lua
local op = ARGV[1]
local raw = ARGV[2]
local function valid(x)
  return x and #x <= 10 and string.match(x, "^%d+$")
    and (#x == 1 or string.sub(x, 1, 1) ~= "0")
    and tonumber(x) <= 2147483647
end
if #KEYS ~= 2 or KEYS[1] == KEYS[2] or not valid(raw) then
  return "BAD_INPUT"
end
if op == "fill" then
  if #ARGV ~= 3 or (ARGV[3] ~= "AVAILABLE" and ARGV[3] ~= "HELD") then
    return "BAD_INPUT"
  end
elseif (op ~= "seed" and op ~= "advance") or #ARGV ~= 2 then
  return "BAD_INPUT"
end

local current = redis.call("GET", KEYS[1])
if not current then
  if op ~= "seed" then return "NEED_REBUILD" end
  redis.call("SET", KEYS[1], raw)
  redis.call("DEL", KEYS[2])
  return "SEEDED"
end
if not valid(current) then return "BAD_REV" end
if op == "seed" then return "ALREADY_SEEDED" end
if tonumber(raw) < tonumber(current) then return "STALE" end

if op == "advance" then
  if raw == current then return "UNCHANGED" end
  redis.call("SET", KEYS[1], raw)
  redis.call("DEL", KEYS[2])
  return "ADVANCED"
end
if raw ~= current then return "AHEAD" end
local candidate = raw .. ":" .. ARGV[3]
local old = redis.call("GET", KEYS[2])
if old and old ~= candidate then return "CONFLICT" end
if old then return "UNCHANGED" end
redis.call("SET", KEYS[2], candidate, "EX", 30)
return "FILLED"
```

셸에서 아래 순서로 실행한다. `--eval` 뒤의 쉼표는 키와 인자의 구분자다. 앞뒤에 공백이 있어야 한다. 셸 함수는 2.2절과 같은 세션의 실습 컨테이너만 대상으로 한다.

```bash
docker cp guard.lua "$LAB":/tmp/guard.lua
bike_cache_guard() {
  docker exec "$LAB" redis-cli --raw --eval /tmp/guard.lua \
    'lab05:{A:B17}:rev' 'lab05:{A:B17}:snap' , "$@"
}
bike_cache_guard seed 7
bike_cache_guard fill 7 AVAILABLE
bike_cache_guard advance 8
bike_cache_guard fill 7 AVAILABLE
bike_cache_guard fill 8 HELD
bike_cache_guard fill 8 HELD
bike_cache_guard fill 8 AVAILABLE
bike_cache_guard advance 7
bike_cache_guard fill 9 AVAILABLE
docker exec "$LAB" redis-cli MGET 'lab05:{A:B17}:rev' 'lab05:{A:B17}:snap'
```

```text
SEEDED
FILLED
ADVANCED
STALE
FILLED
UNCHANGED
CONFLICT
STALE
AHEAD
```

30초 안에 연속 실행하면 마지막 두 값은 8과 8:HELD다. 시간 제한을 넘겨 스냅샷이 만료되면 같은 버전의 기존 본문과 대조할 자료도 사라진다. 기존 값이 남아 있는 동안 중복 저장이 TTL을 늘리지 않는지 확인한다.

### 4.4 이 방식이 감지하지 못하는 실패

1. 변경 소식이 오지 않아 Redis가 아직 7만 알고 있다면 7을 그대로 받아들일 수 있다. DB 커밋 이후 변경 전파까지의 지연을 측정하고, 복구 가능한 발행 이력과 주기적인 대조를 설계한다.
2. `rev`가 사라지면 `snap`이 남아 있어도 유효하다고 볼 수 없다. 이 경우 원본을 다시 읽고 초기화한다. 복구 도중 정상 쓰기가 계속되면 재구축 시작 기준점과 이후의 변경을 이어받을 절차가 필요하다. 세대 정보를 잃은 채 과거 요청의 값으로 재초기화하는 반례를 보인다.
3. 오래된 백업 또는 복제본으로 전환돼 두 키가 함께 7로 되돌아오면 둘만 대조해서는 문제를 모른다. 복구 세대 변경, 신뢰 가능한 원본과의 대조, 재가열 완료 전까지의 읽기 정책을 선택한다.
4. 원본의 버전이 재사용되거나 동일 버전이 서로 다른 본문을 의미하면 이 계약이 깨진다. 같은 ID를 삭제 후 재사용하는 경우 자원 세대까지 키에 포함할지 결정한다.
5. TTL 없는 버전 키도 축출 정책이나 장애에 따라 사라질 수 있다. 자원 수 증가에 따른 메모리 비용, 삭제된 자원의 정리와 늦은 쓰기의 최대 수명을 포함해 설계한다.

**가장 중요한 구분**은 지도에 오래된 값이 잠시 보인 사건과 그 값만으로 새 대여가 승인된 사건이다. 첫 번째는 허용 지연에 따라 평가한다. 두 번째는 이 실습의 금지 결과다.

| ID | 시험 | 판정할 증거 |
|---|---|---|
| A01 | 삭제 0건과 1건 이후 늦은 저장 | 두 경우 모두 단순 캐시에 7이 다시 들어갈 수 있다. |
| A02 | 원본 7을 조건으로 두 요청이 갱신 | 1행과 0행, 최종 HELD·8, 다른 지역과 B18은 그대로다. |
| A03 | Redis에 8을 반영하고 7을 늦게 저장 | STALE이며 8의 표시값을 덮지 못한다. |
| A04 | 중복·역순·동일 버전 다른 본문·앞선 값 | UNCHANGED·STALE·CONFLICT·AHEAD를 구분하고 유효한 값과 만료 시각을 유지한다. |
| A05 | rev만 제거한 뒤 과거 fill을 보내기 | NEED_REBUILD다. 남아 있는 snap만으로 읽기를 성공시키지 않는다. |
| A06 | DB는 8인데 Redis에 advance가 아직 미도착 | 지연된 7의 저장이 가능하다. 변경을 다시 전달해 8로 수렴시키고 그 전에도 추가 승인이 없음을 보인다. |

## 5. 실습 B · 자료형과 메모리 선택

### 5.1 TTL이 없어지는 한 줄

B01의 새 키로 아래를 실행한다. 120초 안에 흐름을 끝낸다. 시간값을 특정 밀리초로 고정하지 않는다.

```redis
TTL lab05:{A:S1}:ttl
SET lab05:{A:S1}:ttl 17 EX 120
PTTL lab05:{A:S1}:ttl
SET lab05:{A:S1}:ttl 16
TTL lab05:{A:S1}:ttl
EXPIRE lab05:{A:S1}:ttl 120
SET lab05:{A:S1}:ttl 15 KEEPTTL
PTTL lab05:{A:S1}:ttl
DEL lab05:{A:S1}:ttl
TTL lab05:{A:S1}:ttl
```

기대 순서는 없는 키 −2, 양수인 잔여 밀리초, 일반 SET 후 −1, EXPIRE와 KEEPTTL 후 양수인 잔여 밀리초, 삭제 뒤 −2다. `TTL`은 초, `PTTL`은 밀리초다. 음수 코드와 0을 구분한다. 이미 TTL이 없는 키에 KEEPTTL을 붙이는 변형도 시험한다. 만료 시한 유지를 원하는지 매회 새로 연장하고 싶은지 정책부터 정한다.

### 5.2 한 대여소의 여러 속성

```redis
HSET lab05:{A:S1}:info name Station-1 available 2 capacity 15
HINCRBY lab05:{A:S1}:info available -1
HMGET lab05:{A:S1}:info available capacity
GET lab05:{A:S1}:info
TYPE lab05:{A:S1}:info
OBJECT ENCODING lab05:{A:S1}:info
MEMORY USAGE lab05:{A:S1}:info
```

처음 필드 3개가 추가되고 available은 1이 된다. HMGET은 요청한 순서로 1과 15를 돌려준다. GET에서 의도적으로 WRONGTYPE을 확인하고 TYPE과 OBJECT ENCODING을 구분한다. 작은 Hash의 실제 인코딩과 메모리는 빌드·설정에 따라 달라질 수 있다. 같은 데이터를 JSON 문자열과 개별 키로 각각 넣고 전체 메모리, 갱신 범위, 만료 단위를 비교한다. 카운터가 음수가 되는 반례는 6절의 조건부 변경으로 연결한다.

### 5.3 최근 기록, 즐겨찾기와 순위

```redis
LPUSH lab05:{A:U1}:recent S1 S2 S1
LRANGE lab05:{A:U1}:recent 0 -1
SADD lab05:{A:U1}:fav S1 S2 S1
SCARD lab05:{A:U1}:fav
ZADD lab05:{A}:rank 90 U1 120 U2 90 U3
ZRANGE lab05:{A}:rank 0 -1 REV WITHSCORES
ZINCRBY lab05:{A}:rank 40 U1
ZRANGE lab05:{A}:rank 0 0 REV WITHSCORES
```

List에는 S1·S2·S1이 모두 남고 Set은 두 멤버만 가진다. 첫 내림차순은 U2·120, U3·90, U1·90이다. 동점 멤버의 역방향 바이트 정렬이 가입 순서나 숫자 순서와 같은지 질문한다. U1에 40점을 더하면 U1·130이 1위가 된다. 같은 지급 이벤트를 다시 전송해 점수가 과해지는 반례를 만든다. 원장 지급과 표시용 점수를 분리한다.

### 5.4 좌표로 찾은 결과와 실제 대여 가능 여부

```redis
GEOADD lab05:{A}:geo 127.0000 37.5000 S1 127.0010 37.5000 S2 127.0100 37.5000 S3
GEOSEARCH lab05:{A}:geo FROMLONLAT 127.0000 37.5000 BYRADIUS 150 m ASC WITHDIST
```

좌표는 교육용 합성 값이다. 경도, 위도 순서다. S1은 중심 근처, S2는 약 88m, S3는 범위 밖이다. 기대 멤버 순서는 S1, S2다. 좌표 표현의 정밀도 때문에 S1의 거리를 정확히 0이라고 단언하지 마라. 이어서 S1은 0대, S2는 1대라고 가정하고 가장 가까운 대여소와 빌릴 수 있는 후보를 나눠 응답한다.

### 5.5 정확한 수와 추정치

```redis
SETBIT lab05:{A}:day 1 1
SETBIT lab05:{A}:day 5 1
SETBIT lab05:{A}:day 1 1
BITCOUNT lab05:{A}:day
PFADD lab05:{A}:visits U1 U2 U1
PFCOUNT lab05:{A}:visits
```

서로 다른 비트 두 개가 켜지므로 BITCOUNT는 2다. 동일 오프셋을 다시 1로 설정한 명령은 이전 값 1을 돌려준다. PFCOUNT가 작은 입력에서 2를 출력하더라도 다음 데이터까지 정확하다고 일반화할 수 없다. 내부 번호가 듬성듬성한 입력에서 비트맵 크기와 매핑 비용을 비교하고 원래 회원 식별자를 키에 노출하지 않는다.

### 5.6 키를 안전하게 훑기

실습 인스턴스에서 `SCAN 0 MATCH lab05:* COUNT 10`을 시작으로 매번 다음 커서를 사용해 0이 돌아올 때까지 진행한다. 중간에 빈 목록이 나와도 커서가 0이 아니면 계속한다. COUNT는 정확한 페이지 크기가 아니다. 중복을 처리하고 변경 중인 키 공간에서 관측값의 한계를 밝힌다. 실제 삭제 없이 조회 대상만 모아 검증하라. 크기가 큰 값의 삭제 비용은 별도 폐기용 인스턴스에서 DEL과 UNLINK로 비교한다.

| ID | 시험 | 완료 과제 |
|---|---|---|
| B01 | TTL 및 덮어쓰기 | −2, −1, 양수, 0의 의미와 단위를 사례로 구분한다. |
| B02 | JSON·Hash·개별 키 | 같은 필드 값과 변경 단위를 대조하고 잘못된 자료형을 검출한다. |
| B03 | 최근·즐겨찾기·순위 | 중복, 순서, 동점, 1위 변경을 확인한다. |
| B04 | GEO 반경 검색 | S1·S2만 반환되고 대여 가능 여부는 별도 판정한다. |
| B05 | Bitmap과 HyperLogLog | 정확한 비트 수와 추정 결과를 구분하고 필요한 메모리를 비교한다. |
| B06 | SCAN과 메모리 | 고정한 키 목록과 순회 결과를 대조하고 순회 도중 변경 시의 한계를 기록한다. |

## 6. 실습 C · 순서, 원자성, 멱등성, 소유권을 분리하기

### 6.1 한 명령이 실패한 경우

파이프라인은 전송과 응답을 묶어 왕복 비용을 줄인다. 다른 요청이 끼어드는 것을 막아야 한다면 필요한 조건을 따로 확인한다. 아래는 **같은 CLI 연결**에서 진행한다. 오류 두 개는 수업의 일부다.

```redis
SET lab05:{A:tx}:text HELD
MULTI
SET lab05:{A:tx}:before 1
INCR lab05:{A:tx}:text
SET lab05:{A:tx}:after 1
EXEC
MGET lab05:{A:tx}:before lab05:{A:tx}:text lab05:{A:tx}:after
MULTI
SET lab05:{A:tx}:queued yes
SET lab05:{A:tx}:missing
EXEC
EXISTS lab05:{A:tx}:queued
```

- 첫 EXEC에서는 앞의 SET과 뒤의 SET이 성공한다. 가운데 INCR은 정수로 바꿀 수 없는 값 때문에 실패한다. MGET의 결과는 1, HELD, 1이다. 세 개의 실행 결과를 각각 확인한다.
- 두 번째 묶음에서는 SET의 인자 수부터 잘못됐다. EXECABORT 뒤 queued 키가 존재하지 않는다. 오류가 발견된 시점이 달라 결과도 다르다.
- 일반 파이프라인과 트랜잭션을 자동으로 함께 쓰는 클라이언트가 있다. 라이브러리 메서드 이름만 보고 서버에 실제로 보낸 명령을 단정하지 마라.

**WATCH 실험.** 독립적인 두 연결을 유지한다. 각 줄을 새로운 redis-cli 프로세스로 보내면 WATCH 상태가 유지되지 않는다.

| 순서 | 연결 A | 연결 B | 확인할 내용 |
|---|---|---|---|
| 1 | `SET lab05:watch 7` | 대기 | 시작값 7 |
| 2 | `WATCH lab05:watch` 후 `GET lab05:watch` | 대기 | A가 7을 읽음 |
| 3 | 대기 | `SET lab05:watch 8` | B가 먼저 변경 |
| 4 | `MULTI` 다음 `SET lab05:watch 9` 다음 `EXEC` | 대기 | 감시한 값의 변경으로 실행 중단 |
| 5 | `GET lab05:watch` | 대기 | 최종 8 |

같은 시험을 B의 변경 없이 한 번 더 실행한다. 조건을 재평가할 때는 WATCH부터 다시 시작하고, 재시도 횟수·총 시간·최종 실패 결과를 함께 설계한다. 이미 수행한 외부 효과까지 그대로 반복하지 마라.

### 6.2 첫 요청부터 10초간 세 번 허용하기

조회량 제한 예제다. 키는 `lab05:{A:U1}:q`다. 첫 요청을 받은 때부터 10초를 한 창으로 삼고 3건까지 허용한다. 거절 요청은 카운터와 만료 시각을 바꾸지 않는다. 매 정각에 시작하는 창, 요청 시점 기준 최근 10초와는 판정이 다르다.

우선 INCR을 보낸 뒤 EXPIRE 전에 프로그램이 중단되는 예를 보여라. 같은 키에서 만료 설정이 없는 상태를 확인한 뒤 키를 새로 준비하고 다음을 `quota.lua`로 저장한다.

```lua
local limit = 3
local window = 10000
local value = redis.call("GET", KEYS[1])
if not value then
  redis.call("SET", KEYS[1], "1", "PX", window)
  return {1, 1}
end
if value ~= "1" and value ~= "2" and value ~= "3" then
  return redis.error_reply("BAD_COUNTER")
end
if redis.call("PTTL", KEYS[1]) < 0 then
  return redis.error_reply("BAD_TTL")
end
if tonumber(value) >= limit then return {0, limit} end
local n = redis.call("INCR", KEYS[1])
return {1, n}
```

```bash
docker cp quota.lua "$LAB":/tmp/quota.lua
for i in 1 2 3 4 5; do
  docker exec "$LAB" redis-cli --eval /tmp/quota.lua 'lab05:{A:U1}:q'
done
docker exec "$LAB" redis-cli PTTL 'lab05:{A:U1}:q'
```

같은 창 안에서 기대하는 쌍은 (1,1), (1,2), (1,3), (0,3), (0,3)이다. 앞 값은 허용 여부, 뒤 값은 인정한 건수다. 거절 직전과 직후의 `PEXPIRETIME`을 비교해 절대 만료 시각도 같아야 한다. 새 창에서 다시 첫 요청이 허용되는지 확인한다. 서로 다른 사용자와 지역의 한도가 섞이면 실패다.

확장 시험에서는 40개 시도를 별도 작업자에서 한 창 안에 모두 완료한 경우 정확히 3개 허용·37개 거절을 기대한다. 실행 중 창이 바뀌었는지 먼저 기록한다. 거절률과 처리 속도를 혼동하지 않는다. 이 예제는 메모리 손실, 시계 변동, 응답을 잃은 요청의 재전송까지 해결하지 않는다.

### 6.3 임대가 끝난 작업자는 누구의 키를 지우는가

소유권 값은 각 임대마다 새로 발급한다. 여기서는 읽기 쉽도록 owner-A와 owner-B를 쓰며 운영용 토큰으로 복사하지 않는다. 키는 `lab05:{A:B17}:lease`다.

1. A가 `SET lab05:{A:B17}:lease owner-A NX PX 1000`으로 획득한다.
2. A가 멈춘 동안 유효기간이 끝나게 한다. B가 `SET lab05:{A:B17}:lease owner-B NX PX 30000`을 실행해 OK를 받은 것을 확인한다. 단순히 1초가 지났다고 B의 소유를 가정하지 않는다.
3. 별도 실패 예제에서 A가 조건 없이 삭제하면 B의 권한까지 사라진다. 새 키 상태를 다시 만들고 아래 스크립트를 사용한다.
4. A가 해제를 요청하면 0, 조회는 owner-B여야 한다. B가 유효한 동안 해제하면 1이다.

```lua
if redis.call("GET", KEYS[1]) == ARGV[1] then
  return redis.call("DEL", KEYS[1])
end
return 0
```

```bash
docker cp release.lua "$LAB":/tmp/release.lua
docker exec "$LAB" redis-cli --eval /tmp/release.lua 'lab05:{A:B17}:lease' , owner-A
docker exec "$LAB" redis-cli GET 'lab05:{A:B17}:lease'
docker exec "$LAB" redis-cli --eval /tmp/release.lua 'lab05:{A:B17}:lease' , owner-B
```

소유권 비교와 삭제를 따로 실행하는 위험도 보인다. 이 예제의 조건부 삭제는 Redis 8.2.13에서 실행할 수 있는 방법이다. 다른 버전의 전용 명령을 소개한다면 해당 버전의 지원 여부를 확인한다.

**저장 대상의 검증.** A의 오래된 쓰기까지 막으려면 실제 결과를 받는 곳도 세대를 확인해야 한다. 한 작업당 쓰기가 한 번이고 신뢰 가능한 발급자가 토큰을 단조 증가시킨다고 가정한다.

```sql
CREATE TABLE job_result (
    tenant_id VARCHAR(8) NOT NULL,
    job_id VARCHAR(24) NOT NULL,
    last_fence BIGINT NOT NULL,
    result_text VARCHAR(30) NOT NULL,
    PRIMARY KEY (tenant_id, job_id)
);
INSERT INTO job_result VALUES ('A','J1',40,'initial');

UPDATE job_result SET result_text = 'new', last_fence = 42
WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence < 42;

UPDATE job_result SET result_text = 'old', last_fence = 41
WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence < 41;
```

갱신된 행 수가 1, 0이고 결과가 new·42여야 한다. B가 42를 받기만 하고 저장 대상에 아직 알리지 않은 때는 41이 통과할 수 있다. 발급자가 복구되면서 이전 번호로 돌아가는 위험, 소유권과 토큰 발급 순서가 어긋나는 경우도 검토하라. Redis의 INCR을 호출했다는 사실만으로 장애 전환 이후까지 토큰이 절대로 재사용되지 않는다고 가정하지 않는다.

| ID | 시험 | 완료 기준 |
|---|---|---|
| C01 | 일반 파이프라인과 두 가지 MULTI 오류 | 왕복과 원자성을 구별하고 두 묶음의 남은 값을 확인한다. |
| C02 | WATCH 충돌·무충돌 | 다른 작업자가 갱신한 경우 8을 보존하고, 충돌이 없으면 9다. |
| C03 | 10초 창, 3회 제한 | 단일 창에서 중복 허용이 없고 거절이 만료를 연장하지 않는다. |
| C04 | A의 임대 만료 후 B가 획득 | 늦은 해제로 B의 키가 사라지지 않는다. |
| C05 | 42가 반영된 뒤 41로 늦은 쓰기 | 새 결과가 남고 41은 0행이다. |
| C06 | Redis 중복 표시 직후 중단과 DB 커밋 직후 중단 | 표시만 남은 작업을 복구하고 이미 커밋한 작업은 최초 승인 ID로 수렴한다. |

C06에서는 8절의 승인 테이블을 사용한다. Redis의 표시가 있으면 무조건 성공을 반환하는 구현은 첫 번째 고장을 놓친다. 표시가 없으면 무조건 새 승인으로 처리하는 구현은 두 번째 고장을 놓친다. 원 요청이 아직 진행 중인 경우와 실제로 종료된 경우를 구분하라.

## 7. 실습 D · 이벤트가 사라지는 구간과 다시 오는 구간

### 7.1 지자체 상태를 구독하다가 끊긴다면

한 구독자와 한 발행자만 있는 실습 인스턴스를 사용한다. 구독 확인 응답을 받기 전에 발행하지 않는다.

| 순서 | 구독자 | 발행자 | 확인할 것 |
|---|---|---|---|
| 1 | `SUBSCRIBE lab05:tenant:A` | 대기 | 구독 확인 |
| 2 | v8 수신 | `PUBLISH lab05:tenant:A v8` | 수신 연결 1개 |
| 3 | 구독 연결 종료 확인 | `PUBLISH lab05:tenant:A v9` | 수신 연결 0개 |
| 4 | 재연결·재구독 확인 | `PUBLISH lab05:tenant:A v10` | v10은 오지만 v9는 자동 재생되지 않음 |

숫자 1은 업무 처리가 DB에 커밋됐다는 증거가 아니다. 로컬 캐시의 구독자가 재연결 뒤 어떤 범위를 지울지, 재연결 전부터 읽고 있던 옛 응답을 다시 쓰지 않도록 어떤 세대를 검사할지 정한다. 구독 해제와 실제 연결 단절을 별도 시험으로 구분한다.

**만료 알림 실험.** 전용 인스턴스의 시작 설정에서만 `notify-keyspace-events Ex`를 활성화한다. 한 연결에서 `SUBSCRIBE __keyevent@0__:expired`를 확인한 뒤 다른 연결에서 `SET lab05:notice ok PX 500`을 실행한다. 원래 예정된 만료 시각, 실제 이벤트 처리·수신 시각과 키 이름을 기록한다. 수신이 늦거나 끊겨도 반드시 실행해야 할 청구는 원본 대여 기록에서 다시 찾도록 한다. 클러스터에서는 구독한 노드의 범위를 확인한다.

### 7.2 처리 중이던 작업을 다른 소비자가 이어받기

아래는 새 Stream과 새 소비자 그룹을 쓰는 단독 서버용 예제다. 같은 키에 이미 그룹이 만들어져 있다면 새 인스턴스나 별도 접두사를 쓴다. `>`는 대화형 CLI 안에서 입력한다. 셸에서 보낼 경우 따옴표로 감싸라.

```redis
XGROUP CREATE lab05:{A}:events rewards 0-0 MKSTREAM
XADD lab05:{A}:events 1000-0 event E1 ride R1 points 200
XREADGROUP GROUP rewards w1 COUNT 1 STREAMS lab05:{A}:events >
XPENDING lab05:{A}:events rewards
XAUTOCLAIM lab05:{A}:events rewards w2 0 0-0 COUNT 10
XACK lab05:{A}:events rewards 1000-0
XPENDING lab05:{A}:events rewards
XLEN lab05:{A}:events
```

- 그룹 생성은 OK이고 첫 엔트리 ID는 1000-0이다. 작은 숫자는 재현용 고정 ID이며 실제 발생 시각을 뜻하지 않는다. 엔트리 ID와 업무 이벤트 ID E1도 구분한다.
- w1의 읽기 뒤 XPENDING에는 한 건이 있다. 앱이 지급을 커밋했지만 ACK하기 전에 멈췄다고 가정한다. 실제 지급은 7.4절의 별도 과제에서 넣는다.
- XAUTOCLAIM은 w2에게 미확인 건을 넘긴다. 유휴 기준 0은 시험용이다. 실제로는 정상 처리 시간, 지연, 재시도, 작업자가 여전히 살아 있을 가능성을 고려해야 한다. 반환 커서를 따라 추가 호출이 필요한 경우도 설명한다.
- XACK은 1을 돌려주고 그룹의 미확인 건수는 0이 된다. XLEN은 여전히 1이다. 수신 확인과 본문 보존은 다른 문제다.

### 7.3 보존 기간이 너무 짧은 경우

7.2절 직후의 **폐기용 실습 Stream**에서만 아래를 실행한다. 의도적으로 해당 예제의 본문을 모두 잘라낸다.

```redis
XADD lab05:{A}:events 1001-0 event E2 ride R2 points 200
XREADGROUP GROUP rewards w1 COUNT 1 STREAMS lab05:{A}:events >
XTRIM lab05:{A}:events MAXLEN = 0
XPENDING lab05:{A}:events rewards
XAUTOCLAIM lab05:{A}:events rewards w2 0 0-0 COUNT 10
XPENDING lab05:{A}:events rewards
```

이 버전의 기본 참조 보존 동작에서는 두 엔트리를 제거한 다음에도 w1의 미확인 참조가 한 건 남는다. XAUTOCLAIM 응답에서 인계할 본문은 비어 있고 제거된 ID 목록에 1001-0이 나타나는지 확인한다. 이후 미확인 건수가 0이 되어도 지급 성공이라고 판단할 수 없다. 버전과 XTRIM 참조 옵션을 바꿔 실험할 때는 결과표를 따로 만들어라.

### 7.4 저장된 메시지와 실제 마일리지

지역 A, 반납 대여 R1, 수령인 한 명, 규칙 RETURN, 초기 1,000점이다. 하나의 반납에는 200점을 한 번만 준다. E1을 처음 처리하고 같은 E1을 다시 받는다. 이어서 같은 반납과 금액을 가리키는 E2를 받는다. 마지막에는 E1이라는 같은 ID로 900점이 도착한다.

| 입력 | 기대 판정 | 인정한 이벤트 수 | 지급 건수 | 잔액 |
|---|---|---:|---:|---:|
| E1·200 | 첫 지급 | 1 | 1 | 1,200 |
| E1·200 | 동일 재전달 | 1 | 1 | 1,200 |
| E2·200 | 같은 보상의 다른 이벤트 | 2 | 1 | 1,200 |
| E1·900 | 같은 ID의 본문 충돌, 격리 | 2 | 1 | 1,200 |

수신 키는 지역·소비자·이벤트 ID, 지급 키는 지역·대여 ID·규칙으로 한다. 수신 처리 결과와 업무 원장을 한 로컬 트랜잭션에 저장한다. 처리 결과가 확정된 뒤 XACK한다. 소비자 그룹의 여러 작업자가 동시에 같은 지급을 시도할 가능성도 시험한다. 원천 반납 두 건과 지급 두 건이 모두 400점이어도 한 반납에 두 건이 몰린 사례를 찾아야 한다.

| ID | 시험 | 판정 기준 |
|---|---|---|
| D01 | 구독 공백 중 v9 발행 | 구독자는 v8과 v10을 관측한다. 빠진 정보는 원본과 재동기화한다. |
| D02 | 키 만료와 이벤트 수신 | 예정된 만료와 실제 통지를 구분하고 미수신 시 원본 스캔으로 복구한다. |
| D03 | 그룹 읽기와 확인 | 읽은 직후 미확인 1건, 확인 후 0건, 본문 길이 1이다. |
| D04 | w1 중단 후 w2가 인계 | 1000-0을 인계받고 같은 지급이 두 번 반영되지 않는다. |
| D05 | 확인 전 본문 잘라내기 | 본문 없이 참조만 남는 구간을 관측하고 누락 대사를 수행한다. |
| D06 | E1 중복·E2 같은 보상·E1의 본문 충돌 | 지급은 한 번, 잔액은 1,200점이고 충돌은 별도 기록한다. |

후속 Kafka 교재로 넘어가기 전에 보존과 재생, 소비 위치, 같은 업무의 순서, 장애 복구, 필요한 처리량과 팀의 운영 비용을 표로 비교하라. 사용자가 재접속했을 때 과거 사건이 꼭 필요하다면 누가 기록을 보존하는지부터 확인한다.

## 8. 실습 E · Spring과 두 단계 캐시를 실제 서비스에 붙이기

### 8.1 Java에서 직접 넣고 CLI로 확인하기

먼저 Spring Boot 자동 설정을 켜지 않고 Spring Data Redis의 연결 팩토리와 템플릿만 사용한다. 이 실습의 서버는 한 대다. 서로 다른 슬롯의 두 키를 함께 읽는 부분은 9절에서 클러스터 방식으로 다시 검사한다.

앞의 네트워크가 차단된 컨테이너와 별개로 일회용 로컬 서버를 준비한다. Docker를 쓰는 예시는 아래와 같다. 운영 주소를 인자로 받지 않는다. 호스트의 루프백 주소에 임의의 빈 포트를 배정하고 실제 열린 포트를 확인한다.

```bash
APP_LAB=$(docker run -d --rm -p 127.0.0.1::6379 redis:8.2.13 redis-server --save "" --appendonly no)
docker port "$APP_LAB" 6379/tcp
docker exec "$APP_LAB" redis-cli PING
```

독립된 Gradle 프로젝트에서 `settings.gradle.kts`에 `rootProject.name = "redis-roundtrip"`을 설정한다. Java 21을 지원하는 Gradle Wrapper를 사용한다. 아래는 `build.gradle.kts`의 시작 구성이다. 실제로 해석된 버전을 확인하고 애플리케이션 프로젝트와 실행 방법을 분리한다.

```kotlin
plugins {
    application
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.3"))
    implementation("org.springframework.data:spring-data-redis")
    implementation("io.lettuce:lettuce-core")
}

application {
    mainClass.set("RedisRoundTrip")
}
```

다음을 `src/main/java/RedisRoundTrip.java`로 둔다. 첫 실습은 클래스를 한 파일에 모은다. 운영 패키지 예제는 연결 설정과 서비스 코드를 분리한다.

```java
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

public class RedisRoundTrip {
    public static void main(String[] args) {
        int port = Integer.parseInt(args[0]);
        var config = new RedisStandaloneConfiguration("127.0.0.1", port);
        var factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        try {
            var redis = new StringRedisTemplate(factory);
            String a = "lab05:{A:B17}:spring";
            String b = "lab05:{B:B17}:spring";
            var values = redis.opsForValue();
            values.set(a, "8:HELD", Duration.ofSeconds(30));
            values.set(b, "7:AVAILABLE", Duration.ofSeconds(30));
            var read = values.multiGet(List.of(a, b));
            if (!List.of("8:HELD", "7:AVAILABLE").equals(read)) {
                throw new AssertionError("bad values " + read);
            }
            long ttl = redis.getExpire(a, TimeUnit.MILLISECONDS);
            if (ttl <= 0 || ttl > 30000) throw new AssertionError("ttl=" + ttl);
            var compare = new DefaultRedisScript<Long>(
                "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
                "return redis.call('DEL', KEYS[1]) end return 0", Long.class);
            Long stale = redis.execute(compare, List.of(a), "7:AVAILABLE");
            Long same = redis.execute(compare, List.of(a), "8:HELD");
            if (!Long.valueOf(0).equals(stale) || !Long.valueOf(1).equals(same)
                    || values.get(a) != null || !"7:AVAILABLE".equals(values.get(b))) {
                throw new AssertionError("compare/delete or tenant scope");
            }
            System.out.println("read=" + read + " ttl=positive delete=" + stale + "," + same);
        } finally {
            factory.destroy();
        }
    }
}
```

```bash
APP_PORT=$(docker port "$APP_LAB" 6379/tcp | awk -F: 'NR==1 {print $NF}')
./gradlew dependencies --configuration runtimeClasspath
./gradlew run --args="$APP_PORT"
docker exec "$APP_LAB" redis-cli GET 'lab05:{B:B17}:spring'
docker stop "$APP_LAB"
```

서버가 준비됐고 정상적으로 실행됐다면 프로그램의 핵심 출력은 다음과 같다.

```text
read=[8:HELD, 7:AVAILABLE] ttl=positive delete=0,1
```

A에 대해 과거 값으로 삭제하면 0, 현재 값으로 삭제하면 1이다. B의 값은 만료 전까지 7:AVAILABLE이다. CLI 확인은 30초 안에 진행한다. 이 코드는 실제 문자열과 만료, 연결, 비교 후 삭제를 확인한다. 승인 이력, 장애 전환, Spring Boot의 캐시 프록시나 컨테이너 설정은 각기 다른 증거가 필요하다.

**자동 설정으로 옮길 과제**

1. Spring Boot의 Redis 스타터와 캐시 지원을 적용한다. 접속·인증·TLS·타임아웃·직렬화·관리되는 빈과 실제 버전을 확인한다. 비밀값은 예제 파일에 넣지 않는다.
2. 직접 템플릿, 캐시 추상화, 로컬 캐시를 별도 구현으로 둔다. 같은 지역·자전거 요청에서 원본 호출 수와 실제 생성 키를 비교한다. 실행 중 어떤 CacheManager가 선택됐는지 확인한다.
3. 외부 빈을 통한 호출과 같은 객체 안의 직접 호출을 비교한다. 조건 검사, null 처리, 키 생성, 예외 발생 시 동작을 기록한다. 메서드의 `sync` 옵션과 여러 서버 사이의 요청 병합을 구분한다.
4. 저장 때 부여하는 TTL과 접근할 때마다 연장되는 유휴 만료를 구분한다. 읽기 경로에 따라 만료가 달라지는지 PTTL로 검증한다. 전체 캐시 비우기 전략이 어떤 명령을 쓰는지 버전과 드라이버별로 확인한다.
5. 직렬화 전후의 키와 값, Hash 필드의 바이트를 비교한다. 구버전이 쓴 값을 새 버전이 읽지 못하는 상황에서 스키마 접두사 교체와 단계적 만료를 설계한다. 신뢰하지 않는 입력을 임의 객체로 역직렬화하지 않는다.
6. Lettuce 연결, Spring이 노출한 연결 객체, 공유해 쓰는 템플릿의 수명과 스레드 안전성 범위를 문서에서 확인한다. 구독이나 블로킹 명령, WATCH 세션이 일반 읽기를 막지 않게 분리한다. 같은 예제를 Kotlin에서 null·일시 중단·취소에 주의해 비교한다.

### 8.2 인스턴스 하나의 로컬 캐시로 보는 시간과 세대

인스턴스 A와 B가 서로의 메모리를 직접 보지 못하는 이유를 먼저 설명한다. 다음 `LocalProbe.java`는 한 자원에 대해 사건 순서를 결정해 둔 **단일 스레드 모형**이다. 시간을 초 단위로 인자로 주고 실제로 기다리지 않는다. Caffeine이나 네트워크 연결은 사용하지 않는다.

```java
public class LocalProbe {
    record Ticket(long epoch, int version, String state, long sourceSecond) {}
    static class Local {
        long epoch;
        int floor;
        Ticket saved;

        void observe(int version) {
            if (version > floor) {
                floor = version;
                epoch++;
                saved = null;
            }
        }

        void reconnect() {
            epoch++;
            saved = null;
        }

        boolean fill(Ticket t, long now) {
            if (t.epoch() != epoch || t.version() < floor
                    || now < t.sourceSecond() || now - t.sourceSecond() >= 30)
                return false;
            if (saved != null && saved.version() == t.version()
                    && !saved.state().equals(t.state())) return false;
            floor = t.version();
            saved = t;
            return true;
        }

        String read(long now) {
            if (saved == null || now < saved.sourceSecond()
                    || now - saved.sourceSecond() >= 30) return "MISS";
            return saved.state();
        }
    }

    public static void main(String[] args) {
        var local = new Local();
        var before = new Ticket(local.epoch, 7, "AVAILABLE", 0);
        local.observe(8);
        boolean stale = local.fill(before, 1);
        var inflight = new Ticket(local.epoch, 8, "HELD", 2);
        local.reconnect();
        boolean oldEpoch = local.fill(inflight, 3);
        var current = new Ticket(local.epoch, 8, "HELD", 2);
        boolean accepted = local.fill(current, 29);
        if (stale || oldEpoch || !accepted || !"HELD".equals(local.read(31))
                || !"MISS".equals(local.read(32))) throw new AssertionError();
        System.out.println("stale=false oldEpoch=false at31=HELD at32=MISS");
    }
}
```

`java LocalProbe.java`의 기대 결과는 `stale=false oldEpoch=false at31=HELD at32=MISS`다. 코드에서 세 종류의 정보가 각각 어떤 실패를 막는지 설명한다.

- floor는 이미 관측한 가장 높은 원본 버전이다. 8을 본 뒤 7을 다시 저장하지 않는다.
- epoch는 이 프로세스의 무효화 세대다. 재연결 전에 출발한 조회는 같은 버전이어도 그 결과를 쓰지 않는다. 티켓의 세대는 조회를 시작할 때 고정한다.
- sourceSecond는 신뢰하는 원본 관측 시각이다. 2초에 관측해 29초에 저장한 값도 32초에는 사용하지 않는다. 옛 데이터를 L1에 옮겼다는 이유로 30초를 새로 주지 않는다.

**모형의 한계도 시험한다.** 무효화 소식이 계속 오지 않으면 현재 세대로 가져온 8이 실제 원본 9보다 오래된 경우를 알 수 없다. 재연결 뒤 첫 조회가 오래된 L2라면 결과를 확정할 수 없다. 새로운 기준점 확보와 동기화 중 읽기 방침을 정한다. 다중 스레드에서는 검사와 저장을 키 단위 원자적 연산이나 동기화로 보호한다. 한 번에 읽은 스냅샷의 생성 시각을 다시 조회할 때 같은 버전의 더 오래된 관측이 뒤늦게 들어오는 경우도 보완한다.

### 8.3 원본 승인과 캐시를 연결하는 최소 계약

4.2절의 bike 테이블에 아래 이력을 추가한다. 실제 예제에서는 두 변경을 한 DB 트랜잭션에 둔다. 애플리케이션이 쓰기 커밋 뒤 갑자기 종료돼도 후속 무효화가 이어지도록 발행 대기 이력도 같은 트랜잭션에 저장하는 변형을 구현한다.

```sql
CREATE TABLE approval (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    operation_name VARCHAR(16) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    UNIQUE (tenant_id, rider_id, operation_name, idem_key),
    UNIQUE (tenant_id, bike_id, held_version),
    FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
);
```

A 지역에 권한이 있는 U1·U2를 사용한다. 사용자별 멱등 범위는 지역·사용자·작업 APPROVE·멱등 키다. 정규화한 입력은 자전거 번호다. 매 요청마다 권한 확인을 선행하고 성공 기록이 있으면 최초의 승인 ID·확보 버전을 비교한다.

| 발생 순서 | 반환 계약 | 원본 검증 |
|---|---|---|
| U1이 k1로 A/B17을 확보 | 201, R1, 버전 8 | HELD·8, 승인 1건 |
| 응답 유실 뒤 U1이 같은 명령 재전송 | 같은 201, R1, 버전 8 | 승인 1건 유지 |
| U1이 같은 k1로 A/B18을 요청 | 409 KEY_REUSED | B18은 AVAILABLE·7 |
| U2가 k2로 이미 확보된 B17을 요청 | 409 BIKE_UNAVAILABLE | 기존 승인만 유지 |
| U1이 B 지역의 B17을 요청 | 403 | 타 지역에 변경이나 기존 결과 노출 없음 |
| 반납해 9가 된 뒤 U2가 새 명령 k3로 확보 | 201, R2, 버전 10 | HELD·10, 승인 총 2건 |
| U1이 옛 k1을 다시 요청 | 최초 R1, 버전 8 | 현재 HELD·10과 두 이력 유지 |

추가 시험으로 초기 데이터에서 U1과 U2가 서로 다른 키로 같은 한 대를 동시에 확보하게 한다. 한 건만 승인돼야 한다. 동일 명령의 재전송 두 건은 최종 응답이 두 번 성공해도 고유 승인이 한 건이다. 0행 갱신과 유일 제약 실패 후에는 자신의 변경을 롤백하고 최신 상태에서 이전 성공 여부를 재판정한다.

### 8.4 한 번의 조회와 한 번의 승인으로 따라가기

```mermaid
flowchart TD
  A[요청 도착] --> B{표시용 조회인가}
  B -->|조회| C{L1이 유효한가}
  C -->|예| D[시각과 함께 표시]
  C -->|아니요| E{L2가 유효한가}
  E -->|예| D
  E -->|아니요| F[제한된 원본 조회]
  F --> G[버전과 남은 수명 확인]
  G --> D
  B -->|대여 승인| H[권한과 정책 확인]
  H --> I[기존 결과 또는 원본 조건 판정]
  I --> J[확정된 결과 응답]
```

그림은 정상적으로 판단 가능한 경우만 나타낸다. 원본이 응답하지 않으면 조회에는 유효한 과거 표시·제한 안내를, 승인에는 확정 실패·결과 미확정·보류를 구분한다. 승인 성공과 발행 대기 행의 커밋 뒤에 릴레이가 공유 캐시와 구독자를 갱신한다. 이미 끝난 DB 커밋과 Redis 쓰기가 항상 함께 성공할 것이라는 가정을 두지 않는다.

| ID | 시험 | 완료 기준 |
|---|---|---|
| E01 | Java·Lettuce와 CLI의 문자열 왕복 | 두 지역 값, 유효한 TTL, 비교 삭제 결과 0·1을 대조한다. |
| E02 | Spring 캐시 프록시, 키, 직렬화 | 원본 호출 횟수와 캐시 키를 확인하고 자기 호출과 외부 호출의 차이를 해설한다. |
| E03 | 로컬 세대와 재연결, 원본 시각 | 두 지연 쓰기를 거절하고 31초 적중·32초 미스를 구분한다. |
| E04 | DB 커밋 직후 프로세스 종료, Redis 무응답 | 미발행 행을 찾아 복구한다. 중복 발행·역순 도착에도 최신 버전을 역행시키지 않는다. |
| E05 | 오래된 표시와 동시 승인, 재전송 | 같은 명령과 서로 다른 명령을 구분하고 승인 1건 및 타 지역 격리를 확인한다. |
| E06 | 인기 키 만료와 원본 보호 | 100개 동시 조회에서 원본으로 넘어간 실제 횟수, 실패율, 지연과 대기 상한을 비교한다. |

E06은 하나의 동일 키에 대해 첫 원본 조회를 일시 정지시킨 뒤 나머지가 합류하도록 고정한다. 한 프로세스에서만 요청을 합치는 경우와 프로세스가 두 개인 경우를 비교한다. 첫 요청 실패, 선두 작업 취소, 늦게 들어온 요청, 캐시 장애가 겹친 경우 대기자가 무한히 남지 않는지도 시험한다. 원본 호출 수가 기대와 다르면 요청이 정말 겹쳤는지부터 확인한다.

## 9. 실습 F · 데이터 보존, 장애 전환, 클러스터, 운영 판단

실습 F는 기능별로 다른 일회용 인스턴스와 디렉터리를 사용한다. 각 예제에 생성·준비 확인·종료·정리 명령을 모두 제공한다. 준비되지 않은 서버에 대한 결과를 임의로 적지 않는다. 기존 프로세스나 운영 설정을 바꾸지 않는다.

### 9.1 저장 파일의 시점과 복원 결과

같은 키 `lab05:recover`를 두 개의 독립된 디렉터리에서 각각 시험한다. 서버 프로세스를 새로 띄워도 같은 실험 안에서는 해당 디렉터리를 유지한다.

| 단계 | RDB 전용 | AOF 전용 |
|---|---|---|
| 준비 | 자동 스냅샷 해제, appendonly no | 자동 스냅샷 해제, appendonly yes, appendfsync always |
| 첫 변경 | 값 v1 저장 뒤 작은 시험 데이터에서 SAVE 완료 확인 | 값 v1 저장 |
| 두 번째 변경 | 값 v2 저장, 추가 스냅샷 없음 | 값 v2 저장, 쓰기 성공 확인 |
| 종료와 재시작 | 추가 RDB 저장을 생략하는 종료, 같은 설정·디렉터리로 재시작 | 정상 종료, 같은 설정·디렉터리로 재시작 |
| 기대 | 마지막 스냅샷에 있던 v1 | 이 통제된 정상 종료 실험에서 v2 |

설정과 종료 동작을 먼저 확인하라. 자동 저장이 켜졌거나 종료할 때 새 RDB가 생성되면 기대값이 달라진다. 실습이 끝난 뒤 저장 파일과 INFO persistence, 실제 읽은 값을 대조한다. 정상 종료 시험과 갑작스러운 프로세스 종료, 호스트·스토리지 손실을 구분한다. 작은 데이터용 SAVE, 비동기 스냅샷, AOF 재작성 중 메모리 압력을 비교한다.

복구 문서에는 데이터 종류별 허용 손실 구간(RPO), 허용 복구 시간(RTO), 백업 주기, 별도 복원, 상태와 TTL 확인, 업무 대사, 재개 기준을 넣는다. 복사 시점에 AOF 파일 세트가 바뀌는 문제를 고려한다. 원본이 있는 캐시는 오래된 스냅샷을 복구하는 편과 원본으로 재구축하는 편의 위험을 비교한다.

### 9.2 메모리 압력과 데이터의 역할

서로 독립된 작은 서버에서 먼저 기준 사용량을 확인한다. 예시로 기준보다 약 512KiB만 더 허용하고 서로 다른 키에 약 16KiB짜리 문자열을 최대 90개까지 넣는다. 데이터와 작업 수를 늘려 호스트 한계를 시험하지 마라. 실습 서버에만 메모리 제한을 적용한다.

- noeviction에서는 메모리를 더 요구하는 쓰기가 거절되는 지점과 기존 읽기를 확인한다. 모든 명령이 일괄 거절된다고 설명하지 마라.
- allkeys-lru에서는 축출 수 증가와 최근 사용한 키의 생존 여부를 본다. 어떤 키가 몇 번째로 지워질지 정확히 고정하지 않는다.
- volatile 계열에서는 TTL 있는 후보가 없을 때의 결과를 확인한다. TTL 없는 `rev`가 남아야 하는 설계와 임의의 캐시 항목이 사라져도 되는 설계의 차이를 적는다.
- 같은 인스턴스의 메모리·CPU·연결·축출 정책을 공유하는 상태에서 논리 DB 번호나 키 접두사만 나누면 어떤 장애가 여전히 함께 발생하는지 묻는다.

`used_memory`, `used_memory_rss`, `mem_not_counted_for_evict`, `evicted_keys`, `expired_keys`와 거절된 쓰기, 애플리케이션 영향도를 같은 구간에서 수집한다. 키의 순수 값 크기에 키 개수만 곱해 서버 전체 메모리를 확정하지 않는다.

### 9.3 복제와 Sentinel을 따로 시험하기

첫 단계는 주 노드 1개와 복제본 1개다. 서로 다른 프로세스와 저장 경로를 사용한다. 복제 링크가 up으로 바뀌고 초기 동기화가 끝난 뒤 시작한다.

1. 주 노드의 **같은 연결**에서 `SET lab05:repl ok` 다음 `WAIT 1 3000`을 실행한다. 응답은 확인한 복제본 수다. 기대를 충족했는지 숫자를 검사하고 별도 연결로 복제본 값을 읽는다.
2. 요구한 복제본 수를 채우지 못한 경우, 원래 쓰기의 상태가 어떻게 되는지 별도 실험한다. 복제 확인, 파일 동기화 확인, 장애 이후 보존, 강한 일관성을 나눠 설명한다.
3. 다음 단계에서 Sentinel 3개를 추가한다. 학습 예시는 모니터 이름 lab05, quorum 2다. 세 Sentinel이 서로 두 개와 복제본 한 개를 발견했고 원본 키를 복제했음을 확인한다.
4. 실습 전용 주 프로세스 한 개만 종료한다. 장애 판단, 새 주 노드 선출·승격, 클라이언트의 새 주소 발견, 이전 키 확인, 새 쓰기 성공을 별도 사건으로 남긴다. 각 단계에 제한 시간을 둔다.
5. 이전 노드의 복귀와 다시 복제본으로 합류하는 과정은 별도 확장 시험이다. 장애 전환 직전 확인받지 못한 명령의 상태를 멱등 키로 복구한다.

직접 주소를 바꿔 연결한 결과와 Sentinel 연동 클라이언트가 자동으로 따라간 결과를 분리한다. 한 호스트의 여러 프로세스로 물리 장비·가용 영역 전체의 중단까지 검증했다고 말하지 않는다. 복제본 하나가 승격되면 새 복제본이 준비될 때까지 여분이 없다는 점도 표시한다.

### 9.4 클러스터에서 같은 스크립트 실행하기

독립된 Redis 프로세스 3개에 클러스터 기능을 켜고 각기 다른 포트, 클러스터 버스 포트, 작업 디렉터리, 설정 파일을 준다. 이 실험에서는 세 개 모두 주 노드이며 복제본은 없다. 슬롯 0~5460, 5461~10922, 10923~16383을 각각 배치하거나 도구로 전체를 할당한다. 모든 노드가 클러스터 정상 상태를 보고한 뒤 확인한다.

```redis
CLUSTER KEYSLOT lab05:{A:B17}:rev
CLUSTER KEYSLOT lab05:{A:B17}:snap
CLUSTER KEYSLOT lab05:{B:B17}:snap
CLUSTER KEYSLOT lab05:{A:B18}:rev
```

이 네 ASCII 키의 기대 슬롯은 각각 15526, 15526, 4724, 3401이다. 이름이 달라도 같은 슬롯에 들어갈 수 있다. 서로 다른 모든 태그가 반드시 다른 번호를 받는다고 일반화하지 않는다.

- 15526번 슬롯을 맡은 노드에서 `MGET lab05:{A:B17}:rev lab05:{A:B17}:snap`을 실행한다. 같은 슬롯의 두 키로 4절 스크립트도 실행한다. 키가 없는 상태에서 seed 7, fill 7 AVAILABLE, advance 8, fill 7 AVAILABLE을 보내면 마지막은 STALE이다.
- 일반 redis-cli로 `MGET lab05:{A:B17}:rev lab05:{B:B17}:snap`을 서버에 직접 보낸다. CROSSSLOT을 확인한다. 자동으로 나눠 요청하는 클라이언트라면 왕복과 부분 실패, 한 시점의 관측 가능 여부를 따로 비교한다.
- 15526을 담당하지 않는 노드에 일반 클라이언트로 첫 키를 읽어 MOVED를 확인한다. 클러스터 모드의 클라이언트가 따라가는 과정과 비교한다. ASK는 슬롯 이동 중 발생할 수 있는 별도 실험으로 둔다.
- `{A}` 하나로 모든 지역 A 데이터를 묶었을 때와 자전거 단위 `{A:B17}`로 묶었을 때를 비교한다. 한 번에 원자적으로 변경해야 하는 가장 작은 대상과 예상 트래픽을 기준으로 태그를 정한다.

복제본이 없는 세 주 노드만으로 장애 전환을 시연하지 않는다. 클러스터 장애 전환과 재분배를 실습한다면 각 주 노드에 복제본을 붙인 별도 구성과 잘못된 라우팅·재시도 기록을 제공한다.

### 9.5 적중률과 실제 원본 부하

다음 수치는 계산을 위한 합성 자료다. 요청 하나가 자원 하나만 조회하고, 매번 L1부터 확인한다. 단계별 미스만 다음 계층으로 내려가고 갱신·재시도·중복 병합은 없다고 가정한다.

| 관측 단계 | 조회 수 | 적중 | 다음 계층으로 전달 |
|---|---:|---:|---:|
| 프로세스 내부 L1 | 10,000 | 6,500 | 3,500 |
| 공유 Redis L2 | 3,500 | 2,800 | 700 |
| DB | 700 | 별도 판단 | 없음 |

L1 적중률은 65%, L2에 도달한 요청 중 적중률은 80%, 전체 요청 중 두 캐시에서 끝난 비율은 93%다. 원본에 도달한 비율은 7%다. Redis 장애 때 모든 L2 조회를 무제한 우회시키고 L1은 같은 동작을 한다고 가정하면 원본 요청이 700건에서 3,500건으로 5배가 된다. 이때 원본이 처리할 수 있는지 먼저 확인한다.

**더 어려운 질문**으로 한 번의 지도 호출에서 대여소 40곳을 조회하고 L2에서 각 키의 적중 확률이 독립적으로 95%라고 하자. 전부 맞을 확률은 `0.95^40`으로 약 12.85%다. 적어도 하나를 다시 찾아야 할 확률은 약 87.15%, 요청당 평균 미스 키 수는 2개다. 일괄 DB 조회를 사용한다면 미스 키 수와 SQL 수가 달라진다. 실제 데이터에서는 같은 지역 키들이 함께 만료될 수 있으므로 독립 가정을 검토한다.

세 구성을 같은 반환 계약으로 비교한다. 원본만 조회, Redis 한 단계, L1과 Redis 두 단계다. 데이터 크기, 압축 여부, 키 분포, 동시성, 앱 인스턴스와 연결 수, 예열, 부하 발생기, 응답 크기, 측정 구간을 고정한다. 콜드 시작과 정상 상태, 장애 중, 복구 직후의 지연 p50·p95·p99와 오류·거절·원본 요청을 분리한다. 백분위의 모집단과 집계 방식을 적는다.

Redis 서버의 keyspace_hits와 keyspace_misses는 동일 구간의 증가량을 사용한다. 재시작과 카운터 초기화를 고려하고, 애플리케이션의 요청 단위 적중률과 별도로 제시한다. SLOWLOG의 실행 시간만으로 네트워크를 포함한 지연을 설명하지 않는다. LATENCY 기능 활성화 여부와 임계값, 클라이언트 큐와 직렬화 시간도 점검한다.

### 9.6 접근 범위와 복구 점검

로컬 전용 테스트 계정이 `lab05:{A:`로 시작하는 키의 GET만 할 수 있도록 제한한 예를 구성한다. 임시 비밀값은 실행할 때 생성한다. A/B17 읽기는 허용하고 같은 키 쓰기와 B/B17 읽기는 거절되는지 새 연결에서 확인한다. 실제 클라이언트가 초기 연결 시 필요로 하는 명령은 별도로 기록한다.

키 패턴과 Pub/Sub 채널 권한을 별도로 검토하고 인증·TLS·네트워크 격리·자격 증명 교체·백업 접근·로그 마스킹을 확인한다. 여러 사용자가 같은 애플리케이션 계정을 공유할 때 필요한 애플리케이션 권한 검사와 지역 범위 검증을 설명한다. 운영 자격 증명이나 실사용 데이터를 요청하지 않는다.

| ID | 실습 | 합격 기준 |
|---|---|---|
| F01 | RDB와 AOF를 독립 재시작 | 고정한 종료 조건에서 각각 v1과 v2를 확인하고 실제 저장 설정을 남긴다. |
| F02 | 제한된 메모리 압력 | 축출, 만료, 쓰기 거절을 다른 지표로 관측한다. |
| F03 | 복제와 Sentinel | WAIT 응답과 복제본 읽기, 승격된 주소, 기존 값과 새 쓰기 결과를 구분한다. |
| F04 | 세 주 노드의 슬롯과 리다이렉션 | 네 슬롯 값, 같은 슬롯 스크립트, CROSSSLOT·MOVED를 실제 응답으로 확인한다. |
| F05 | 적중률과 원본 부하 | 65%·80%·93%와 5배의 분모를 설명하고 단일 키와 지도 요청을 구분한다. |
| F06 | 최소 권한과 데이터 범위 | 허용 한 건과 금지 두 건을 검증하고 새 연결과 백업 접근 범위를 확인한다. |

## 10. 참고자료와 검증 규칙

### 10.1 주제별로 먼저 확인할 원문

중요한 주장 바로 옆에 해당 제품 설명서나 공개 명세의 절과 적용 버전을 기록한다. 각 장에서 사용한 출처를 실제로 열고, 그 버전의 서버와 클라이언트에서 같은 기능이 제공되는지 대조한다. 주소에 latest가 포함된 문서는 내용이 바뀔 수 있다. 확인일과 적용 범위를 남긴다. 자료를 확인하지 못했다면 확인이 필요한 부분으로 표시한다.

| 확인 대상 | 공식 문서와 프로젝트 자료 |
|---|---|
| 시작과 통신 | [공식 Redis 이미지](https://hub.docker.com/_/redis) · [Docker 포트 공개](https://docs.docker.com/engine/network/port-publishing/) · [redis-cli](https://redis.io/docs/latest/develop/tools/cli/) · [RESP 명세](https://redis.io/docs/latest/develop/reference/protocol-spec/) |
| 자료형과 내부 표현 | [자료형 지도](https://redis.io/docs/latest/develop/data-types/) · [OBJECT ENCODING](https://redis.io/docs/latest/commands/object-encoding/) · [메모리 최적화](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/memory-optimization/) · [MEMORY USAGE](https://redis.io/docs/latest/commands/memory-usage/) |
| 값 쓰기와 만료 | [SET](https://redis.io/docs/latest/commands/set/) · [EXPIRE](https://redis.io/docs/latest/commands/expire) · [TTL](https://redis.io/docs/latest/commands/ttl) · [PTTL](https://redis.io/docs/latest/commands/pttl/) · [PEXPIRETIME](https://redis.io/docs/latest/commands/pexpiretime/) |
| 읽기·순회·삭제 | [MGET](https://redis.io/docs/latest/commands/mget) · [SCAN](https://redis.io/docs/latest/commands/scan/) · [DEL](https://redis.io/docs/latest/commands/del/) · [UNLINK](https://redis.io/docs/latest/commands/unlink/) |
| 자료구조별 예시 | [Hash](https://redis.io/docs/latest/develop/data-types/hashes/) · [List](https://redis.io/docs/latest/develop/data-types/lists/) · [Sorted Set](https://redis.io/docs/latest/develop/data-types/sorted-sets/) · [ZRANGE](https://redis.io/docs/latest/commands/zrange/) · [GEOSEARCH](https://redis.io/docs/latest/commands/geosearch/) |
| 대량 집계와 메모리 | [BITCOUNT](https://redis.io/docs/latest/commands/bitcount/) · [HyperLogLog](https://redis.io/docs/latest/develop/data-types/probabilistic/hyperloglogs/) · [Eviction](https://redis.io/docs/latest/develop/reference/eviction/) |
| 명령 묶기와 조건 | [파이프라이닝](https://redis.io/docs/latest/develop/using-commands/pipelining/) · [트랜잭션](https://redis.io/docs/latest/develop/using-commands/transactions/) · [Lua 소개](https://redis.io/docs/latest/develop/programmability/eval-intro/) · [Lua API](https://redis.io/docs/latest/develop/programmability/lua-api/) · [Functions](https://redis.io/docs/latest/develop/programmability/functions-intro/) |
| 임대와 카운터 | [분산 락의 가정과 구현](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/) · [INCR](https://redis.io/docs/latest/commands/incr/) |
| 로컬 캐시와 무효화 | [Redis 클라이언트 추적](https://redis.io/docs/latest/develop/reference/client-side-caching/) · [Caffeine 만료와 축출](https://github.com/ben-manes/caffeine/wiki/Eviction) · [Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) · [키스페이스 알림](https://redis.io/docs/latest/develop/pubsub/keyspace-notifications/) |
| Streams의 생명주기 | [XADD](https://redis.io/docs/latest/commands/xadd/) · [XGROUP CREATE](https://redis.io/docs/latest/commands/xgroup-create/) · [XREADGROUP](https://redis.io/docs/latest/commands/xreadgroup/) · [XACK](https://redis.io/docs/latest/commands/xack/) |
| 미처리와 보존 | [XPENDING](https://redis.io/docs/latest/commands/xpending/) · [XAUTOCLAIM](https://redis.io/docs/latest/commands/xautoclaim/) · [XTRIM](https://redis.io/docs/latest/commands/xtrim) |
| Spring 설정 | [Boot 4.1 관리 버전](https://docs.spring.io/spring-boot/4.1/appendix/dependency-versions/coordinates.html) · [Boot NoSQL](https://docs.spring.io/spring-boot/4.1/reference/data/nosql.html) · [캐시 자동 설정](https://docs.spring.io/spring-boot/4.1/reference/io/caching.html) · [Spring 캐시 애너테이션](https://docs.spring.io/spring-framework/reference/integration/cache/annotations.html) |
| 클라이언트 | [Lettuce](https://redis.io/docs/latest/develop/clients/lettuce/) · [드라이버](https://docs.spring.io/spring-data/redis/reference/4.1/redis/drivers.html) · [연결 모드](https://docs.spring.io/spring-data/redis/reference/4.1/redis/connection-modes.html) · [템플릿과 직렬화](https://docs.spring.io/spring-data/redis/reference/4.1/redis/template.html) |
| Spring 실전 | [Redis 캐시](https://docs.spring.io/spring-data/redis/reference/4.1/redis/redis-cache.html) · [스크립트](https://docs.spring.io/spring-data/redis/reference/4.1/redis/scripting.html) · [트랜잭션](https://docs.spring.io/spring-data/redis/reference/4.1/redis/transactions.html) · [파이프라인](https://docs.spring.io/spring-data/redis/reference/4.1/redis/pipelining.html) · [Streams](https://docs.spring.io/spring-data/redis/reference/4.1/redis/redis-streams.html) |
| 데이터 보존 | [RDB와 AOF](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/) · [복제](https://redis.io/docs/latest/operate/oss_and_stack/management/replication/) · [WAIT](https://redis.io/docs/latest/commands/wait/) · [WAITAOF](https://redis.io/docs/latest/commands/waitaof/) |
| 장애 전환과 분산 | [Sentinel](https://redis.io/docs/latest/operate/oss_and_stack/management/sentinel/) · [클러스터 명세](https://redis.io/docs/latest/operate/oss_and_stack/reference/cluster-spec/) · [CLUSTER KEYSLOT](https://redis.io/docs/latest/commands/cluster-keyslot/) · [확장 절차](https://redis.io/docs/latest/operate/oss_and_stack/management/scaling/) · [다중 키 연산](https://redis.io/docs/latest/develop/using-commands/multi-key-operations/) |
| 성능과 지표 | [INFO](https://redis.io/docs/latest/commands/info/) · [SLOWLOG GET](https://redis.io/docs/latest/commands/slowlog-get/) · [지연 분석](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/latency/) · [벤치마크](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/benchmarks/) |
| 운영 접근 범위 | [Redis 보안](https://redis.io/docs/latest/operate/oss_and_stack/management/security/) · [ACL](https://redis.io/docs/latest/operate/oss_and_stack/management/security/acl/) · [TLS](https://redis.io/docs/latest/operate/oss_and_stack/management/security/encryption/) · [ACL SETUSER](https://redis.io/docs/latest/commands/acl-setuser) |

다음 항목은 특히 버전과 구성을 먼저 확인한다.

1. 자료형의 내부 인코딩, 명령 시간 복잡도에 등장하는 크기 변수, 서버의 스레드 분담과 메모리 단위
2. SET 옵션, Hash 필드 만료, 스크립트 캐시, Streams의 삭제·보존 옵션과 반환 배열
3. Spring이 실제 선택한 CacheManager·직렬화기·드라이버, 만료 갱신과 연결 경계
4. 관리형 Redis의 제한 명령, 장애 전환·백업·클러스터 클라이언트 설정, 선택 기능과 버전별 배포 조건

JSON 문서, 검색, 확률형 필터, 시계열 및 벡터 조회 등은 확장 읽기로 다룬다. 어떤 버전과 배포 구성에서 가능한지, 기본 자료형으로 충분한 문제와 어떤 차이가 있는지 설명하고 주 실습과 구분한다. 특정 관리형 상품에 모든 기능이 있다고 전제하지 않는다.

### 10.2 검증 수준과 기록

같은 성공이라도 무엇을 실행했는지에 따라 의미가 달라진다. 아래 내용을 검증표의 각 행에 남긴다.

```text
실습 ID / 관련 장 / 지킬 규칙과 금지 결과
서버·클라이언트·JDK 버전 / 배포 형태 / 설정과 시간 단위
초기 키와 원본 상태 / 사건 순서 / 실제 연결과 대역
명령·코드 위치 / 실패를 만든 방법 / 수정 전후 기대값
실제 출력과 독립 조회 / 통과·실패·미실행·판정 불가
남은 한계 / 재현·정리 명령 / 다음 검증
```

| 확인한 환경 | 주장할 수 있는 범위 | 추가 확인이 필요한 것 |
|---|---|---|
| 사건표·산술 예시 | 명시한 전제에서 가능한 결과 | 실제 오류 확률과 성능 |
| 단일 스레드 모형 | 주어진 입력 순서와 정책 판단 | 공유 객체의 동시 접근과 실제 구독 |
| 단독 Redis | 해당 버전 명령과 스크립트의 관측값 | 샤딩·승격·관리형 제약 |
| Java와 Redis의 직접 연결 | 클라이언트 직렬화, 실제 키와 명령 결과 | Spring Boot 자동 구성, 프록시, 빌드 재현성 |
| 임시 SQL 엔진 | 주어진 데이터로 확인한 조건과 쿼리 결과 | 목표 DB 제품의 잠금, 격리, 실제 커밋 실패 |
| 여러 로컬 프로세스 | 이 구성의 복제·선출·슬롯과 실패 경로 | 물리 호스트 분리와 실제 네트워크 분할 |
| 실제 부하 시험 | 해당 분포와 자원에서의 관측 결과 | 다른 규모와 장기 운영에서의 동작 |

실습의 정답은 이후 에이전트가 실행할 때의 기대값이다. 직접 실행한 경우에만 관측값으로 기록한다. 결과를 보고할 때 예시 출력을 붙여 실제 로그처럼 보이게 하지 않는다. 실패 실험은 예상한 오류 종류를 확인한다. 구문 오류, 연결 실패, 잘못된 포트 등 엉뚱한 이유로 실행이 중단된 경우에는 결함 검출로 세지 않는다.

구체적인 숫자는 조건을 붙인다. 남은 밀리초, 소비자 유휴 시간, 실제 메모리, 축출 수, 승격 시간, 상대 지연처럼 변할 수 있는 수치는 범위나 성립해야 할 관계로 검증한다. 버전, 대여 승인 수, 고유한 지급 건수와 같이 고정된 정답은 정확히 비교한다.

### 10.3 이 지시서에 실린 예제의 사전 확인 범위

다음은 지시서 작성 단계에서 별도의 폐기용 로컬 환경으로 확인한 내용이다. 집필 시에는 제공할 프로젝트와 사용자의 실행 경로에서 다시 검증한다. 아래 기록을 새 교재의 실행 로그로 복사하지 마라.

| 구분 | 사전 확인한 범위 | 집필할 때 추가로 확인할 범위 |
|---|---|---|
| Redis와 Lua | Redis 8.2.13과 같은 버전의 CLI에서 늦은 저장, 버전 판정 9단계, TTL·자료형, WATCH 충돌, 두 가지 MULTI 오류를 확인했다. 하나의 10초 구간 안에서 보낸 40회 요청은 3회 허용·37회 거절이었다. | 키별 부하, 원본과의 실제 동시 갱신, 중단된 요청의 처리와 재시도 |
| 이벤트 | 한 구독자가 빠진 동안 v9가 유실되는 순서, 만료 이벤트 수신, 소비 인계와 ACK, 본문 삭제 후 미확인 참조 정리를 확인했다. | 실제 서비스 프로세스 재시작과 지급 트랜잭션을 끝까지 연결한 복구 |
| 애플리케이션 | Java 21에서 LocalProbe를 실행하고 Spring Data Redis 4.1.3과 Lettuce 7.5.2.RELEASE를 직접 연결해 RedisRoundTrip의 값·TTL·비교 삭제를 확인했다. SQL 조건과 테이블 예시는 SQLite에서 검산했다. | 제공할 Gradle 빌드와 Spring Boot 자동 설정·프록시, Caffeine 다중 인스턴스, 실제 업무 DB의 격리와 잠금 |
| 운영 | 로컬 프로세스에서 RDB·AOF 재시작, 메모리 제한, 복제 확인, Sentinel 3개의 승격 합의, 세 주 노드의 슬롯 및 리다이렉션, 실습 계정의 키 범위를 확인했다. | Docker 명령은 셸 구문까지 점검했다. 실제 컨테이너 기동, 클라이언트 자동 재연결, 물리 호스트 장애, TLS 연동과 성능 측정은 별도 검증 대상이다. |

## 11. 산출물과 작업을 마치는 기준

### 11.1 한 권의 교재와 실행 자료

새 작업은 `Redis_A_to_Z` 전용 폴더에서 시작한다. 기존 결과물을 이어서 쓰는 경우 실제 파일을 확인한 뒤 완성된 부분을 유지한다. 다른 프로젝트나 앞선 교재를 덮어쓰지 않는다. UTF-8 Markdown을 기준으로 작성한다.

| 경로 | 반드시 포함할 내용 |
|---|---|
| `README.md` | 첫 실행과 종료, 버전표, 전체 목차, 세 가지 학습 경로, 증상별 찾아보기, 실제 완료 범위 |
| `parts/01-first-cache.md` ~ `parts/12-capstone.md` | 부별 원고 12개, 각 네 장, 총 00~47장. 앞뒤 탐색, 선수 지식, 실습·해설·출처 연결 |
| `lab/standalone/` | 전용 Redis 준비, 실습별 명령과 초기 상태 검사, 종료와 정리, guard.lua·quota.lua·release.lua |
| `lab/app/` | 단독 Java와 Spring 프로젝트, Gradle Wrapper와 실행 절차, 캐시 구현, SQL과 시드, 통합 테스트, 테스트 프로필 |
| `lab/events/` | 구독자·발행자·Streams 소비자, 중단 지점 제어, 재전달과 원장 대사 |
| `lab/operations/` | 별도 저장소와 포트로 구성하는 RDB·AOF·복제·Sentinel·클러스터, 메모리 실험과 종료 절차 |
| `lab/verify/` | 실습 ID별 검증 코드, 제한 시간과 실패 메시지, 출력 정규화, 측정과 재현 방법 |
| `workbook/questions.md` 및 `workbook/solutions.md` | 48장 각각 독립된 문제 한 개 이상. 입력과 풀이, 정답 근거, 틀린 접근과 반례, 채점 기준을 분리한다. |
| `reference/commands.md` 및 `reference/glossary.md` | 명령과 한영 용어 색인. 인자·단위·반환·시간 복잡도·오류·버전·클러스터 제약·관련 장 |
| `reference/interview.md` | 각 장 질문 한 개 이상, 30초 답변, 꼬리 질문, 깊이 있는 해설과 흔한 오답 |
| `reference/decisions.md` 및 `reference/runbook.md` | 대안 비교, 최종 설계 근거, 지표와 운영 장애별 확인·완화·복구·검증 절차 |
| `reference/verification.md` | A~F 총 36개 시나리오와 근거, 실행 수준, 환경별 실제 결과, 남은 위험 |
| `Redis_All_in_One.md` | 전체 목차와 12부 원고, 대표 실습, 연습문제와 해설, 비교표, 면접과 출처를 순서대로 합친 한 권 |

명령별로 호스트 셸에서 실행할지, Redis 대화형 콘솔에 입력할지, 어느 노드와 연결에서 실행할지 표시한다. 예제의 의존성·초기 키·기대 결과·의도된 실패가 다른 장과 충돌하지 않게 한다. 합본은 부별 원고와 동기화하고 상대 링크와 제목 앵커를 다시 검사한다. 첫 장 실험은 합본만 복사해도 실행할 수 있게 제공한다.

**세 가지 학습 경로**

1. 처음 배우면 00장부터 순서대로 읽는다. 00장에서는 첫 여덟 명령과 사건표까지만 실행한다. 15·17장에 돌아와 Lua로 고친다.
2. 서비스 적용이 급하면 00 → 04 → 09~11 → 16~19 → 28~31 → 40~45장으로 간다. 문제가 되는 지점에서 실습 A, E, F를 먼저 확인한다.
3. 면접·설계 검토는 03 → 08 → 12~15 → 17 → 21~23 → 26~27 → 32~38 → 41 → 47장의 대표 질문과 실험 근거를 따라간다.

### 11.2 한눈에 비교하는 의사결정 자료

각 항목에 해결하는 문제, 필요한 조건, 실패할 때 남는 증거, 복구 방법, 복잡도가 정당화되지 않는 경우를 넣는다.

1. 원본 직접 조회·프로세스 내부 캐시·공유 Redis·다단계 캐시
2. String·Hash·List·Set·Sorted Set·Stream·Bitmap·HyperLogLog·GEO
3. 키 만료·필드 만료·명시적 삭제·메모리 축출·지연된 물리적 해제
4. 일반 명령·다중 키 명령·파이프라인·MULTI/EXEC·WATCH·Lua·Functions
5. 원본 조건부 변경·멱등 키·Redis 임대·펜싱·업무 원장
6. 캐시 무효화, 클라이언트 추적, Pub/Sub, Streams, Kafka
7. Spring Cache·StringRedisTemplate·직접 클라이언트·Caffeine
8. RDB·AOF·복제·Sentinel·Cluster·별도 백업과 복구
9. 캐시 적중률·원본 감소율·서버 명령 지연·사용자 지연·정보의 나이

**예시 면접 질문**

> DB를 바꾼 다음 캐시를 지우는데도 왜 과거 값이 보이나요?

“삭제하기 전에 시작한 조회가 DB의 옛 버전을 들고 있을 수 있습니다. 승인 요청이 버전 8을 커밋하고 캐시를 지운 뒤 그 조회가 7을 쓰면 다시 7이 보입니다. 변경 버전 8을 기억하고 늦은 저장 시 버전을 원자적으로 대조하면 이 순서를 막을 수 있습니다. 다만 8이 아직 전달되지 않은 구간은 남습니다. 표시에는 관측 시각과 허용 지연을 두고 대여 승인은 원본에서 현재 조건을 확인합니다.”

꼬리 질문은 “기억해 둔 버전 키까지 사라지면 어떻게 하나요?”로 한다. 남은 표시값만 신뢰하지 않고 최초 읽기·재구축·동시 변경·이벤트 재생 순서를 설명하면 높은 평가를 준다. TTL만 추가했을 때 남는 반례도 요구한다.

### 11.3 통합 시연과 실무 기록

한 요청을 끝까지 추적한다. 정상 흐름과 복구 흐름을 별도 데이터로 실행한다.

| 단계 | 정상 흐름 | 복구 흐름 | 꼭 확인할 증거 |
|---|---|---|---|
| 1. 지도 조회 | A/B17과 B/B17은 각자 7이다. | A의 조회가 7을 들고 멈춘다. | 지역 포함 키, 값, 관측 시각 |
| 2. 대여 승인 | A/B17이 8로 확정된다. | DB 커밋 뒤 발행 또는 응답 하나를 잃는다. | 승인 한 건과 원본 버전 |
| 3. 캐시 갱신 | 8의 변경을 적용한다. | 무효화 전후로 7을 다시 저장해 차이를 비교한다. | 늦은 저장의 거절 또는 다시 맞추는 데 걸린 시간 |
| 4. 다른 사용자 요청 | 현재 조건을 확인하고 거절한다. | 오래된 지도에서 요청해도 같은 규칙을 지킨다. | 새 승인 없음, 최초 재전송은 같은 ID |
| 5. 반납과 보상 | 9로 반납하고 200점을 준다. | 지급 커밋 후 소비자가 중단되고 다른 소비자가 인계한다. | 지급 원장 한 건, 잔액 1,200점 |
| 6. 장애 복구 | 캐시와 원본의 허용 지연을 확인한다. | 캐시를 다시 구성하고 옛 작업과 미처리 기록을 대조한다. | 타 지역 데이터 유지, 승인·지급 대사와 남은 위험 |

시연 결과로 원본만 쓴 버전, 공유 Redis를 추가한 버전, 로컬 캐시까지 붙인 버전 중 하나를 선택한다. 처리량뿐 아니라 어떤 고장이 더 생겼는지, 복구를 누가 하는지, 도입을 되돌릴 조건이 무엇인지 기록한다. 요구와 실측 근거가 없으면 모든 서비스에 Redis를 사용한다는 결론을 내리지 마라.

장애 대응 문서에는 적어도 캐시 적중률 급락, 원본 과부하, Redis 메모리 부족, 지연 급증, 복제 지연, 무효화 누락, 소비자 미처리 증가, 잘못된 라우팅을 넣는다. 증상마다 먼저 확인할 지표, 가능한 원인 두 가지, 위험이 낮은 확인 순서, 임시 완화, 복원 후 판정, 변경을 되돌릴 조건을 제공한다.

### 11.4 오래 걸리는 작업의 이어 쓰기

- 먼저 환경을 짧게 확인하고 00장의 질문과 첫 실험을 완성한다. 1부부터 12부까지 차례로 작성하고 매 부마다 본문, 코드, 문제·정답, 참고자료, 검증표를 갱신한다. 각 부의 승인을 기다리느라 중단하지 않는다.
- 환경 제약으로 어떤 실험이 막히면 가능한 다른 검증과 원고를 계속 진행한다. 실행할 수 없는 부분은 환경 구성, 재현 명령, 기대값과 한계를 명시하고 미실행으로 둔다. 이후 실행이 가능해지면 다시 확인한다.
- 길이 한도에 이르면 완결된 절 단위로 저장한다. 후반부 설명과 통합 프로젝트를 제목만으로 대체하지 않는다. 채팅 전용이면 첫 응답에 완성된 00장과 짧은 전체 지도를 담고, 이후에도 저장 가능한 Markdown 단위로 제공한다.
- 다음 요청에서 이어 쓸 수 있도록 아래 다섯 줄을 남긴다. 재개 시 실제 파일과 대조하고 첫 미완료 절부터 시작한다. 이미 작성한 서문과 목차를 반복하지 않는다.

```text
완료한 부·장·절과 작성 파일
고정한 버전·설정·키·원본 및 업무 계약
실행한 시나리오 ID와 실제 관측 결과
실패·미실행·불확실한 항목과 재검증 방법
다음에 시작할 정확한 위치와 첫 과제
```

### 11.5 최종 점검

- [ ] 12부 48장의 대표 질문, 쉬운 설명, 실행 과제, 반례, 선택 근거, 복습이 모두 있다.
- [ ] A01~A06에서 늦은 저장, 버전 유실, 미도착 이벤트와 원본의 최종 판정을 분리했다.
- [ ] B01~B06에서 자료형, TTL, 중복과 순서, 메모리 및 순회 결과를 직접 대조했다.
- [ ] C01~C06에서 원자적 실행, 롤백, 소유권, 멱등성과 저장 대상의 검증을 구분했다.
- [ ] D01~D06에서 재연결, 미확인, 본문 삭제, 지급 결과 대사를 확인했다.
- [ ] E01~E06에서 Java와 Spring이 접근하는 실제 키, 로컬 세대, 원본 호출 수와 승인 기록을 구분했다.
- [ ] F01~F06에서 저장·축출·복제·장애 전환·샤딩·지표·접근 범위의 증거를 표시했다.
- [ ] 36개 시나리오별로 검증한 환경과 남은 한계를 남겼다. 미실행 항목에 통과 표시를 하지 않았다.
- [ ] 연습문제와 면접 본문항이 각각 48개 이상이다. 꼬리 질문과 숫자만 바꾼 문제를 제외했다.
- [ ] 첫 실행부터 종료까지 파일·링크·명령·예상 출력이 맞고 합본과 부별 원고가 일치한다.

완료 보고에는 **읽기 시작할 곳, 실제 작성 범위, 직접 검증한 대표 결과, 남은 한계와 재검증 방법**만 간결하게 담는다. 가능한 경우 시작 문서와 합본, 전체 실습 묶음을 제공한다.

**이제 00장을 집필하라.** 독자가 캐시 삭제 로그 한 줄을 보고 끝내지 않고, 이전에 누가 무엇을 읽었고 그 뒤 누가 어떤 버전을 썼는지 직접 찾아낼 수 있게 하라.
