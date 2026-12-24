# 06 · Apache Kafka A to Z

## 백엔드 개발자를 위한 교재 집필 지시서

너는 Java와 Spring으로 이벤트 기반 서비스를 만들고 Kafka 클러스터를 운영해 온 백엔드 엔지니어이자 기술 교육자다. 이 문서를 바탕으로 한국어 교재 《Kafka A to Z — 반납은 한 번인데 마일리지는 왜 두 번 들어왔을까?》를 집필하라.

**납품할 결과물은 한 권으로 읽는 합본, 13부 52장의 부별 원고, 42개 실습과 검증 기록, 문제·해설·면접 자료, 통합 프로젝트다.** 이 파일 하나로 시작한다.

| 집필하면서 결정할 일 | 참고할 곳 |
|---|---|
| 어떤 독자에게 어떤 사례로 설명할까? | 1~2절의 업무 규칙, 수업 순서, 실행 환경 |
| 각 장에서 무엇을 완성할까? | 3절의 장별 질문과 과제 |
| 샘플 코드로 무엇을 직접 증명할 수 있을까? | 4~10절의 A~G 실습과 11.2절의 사전 확인 범위 |
| 무엇을 어떤 파일로 남길까? | 12.1절의 파일 구성과 12.5절의 검수표 |
| 작업 도중 멈췄다면 어디부터 이어 갈까? | 12.4절의 진행 기록과 첫 미완료 절 |

**첫 작업은 00장의 본문과 첫 실험이다.** 아래 사건표의 마지막 행을 가리고 독자가 다음 결과를 예상하게 하라. 이어서 4절에서 Kafka에 직접 레코드를 넣고 읽는다. 처음에는 브로커 내부 용어를 모두 설명할 필요가 없다. 작성 중인 결과가 있다면 12절의 재개 절차를 따른다.

> 자전거를 한 번 반납하면 200점을 준다. 원래 잔액은 1,000점이다. 보상 서버가 지급을 DB에 저장한 직후 꺼졌다. 다시 시작하자 이미 처리한 반납이 또 도착했다. Kafka에 같은 레코드가 두 개 저장된 걸까?

| 순서 | 발생한 일 | DB 잔액 | 같은 소비자 그룹이 돌아올 때 읽기 시작할 위치 |
|---|---|---:|---:|
| 1 | 파티션 0의 오프셋 0에 반납 E1이 있다. | 1,000점 | 0 |
| 2 | 보상 서버가 E1을 읽는다. | 1,000점 | 0 |
| 3 | 보상 서버가 200점을 지급하고 DB를 커밋한다. | 1,200점 | 0 |
| 4 | 처리 위치를 Kafka에 저장하기 전에 서버가 종료된다. | 1,200점 | 0 |
| 5 | 같은 그룹의 새 소비자가 0을 다시 읽고 검사 없이 지급한다. | 1,400점 | 처리 위치를 저장하면 1 |

이 표에서는 실험을 시작하기 전에 그룹 위치 0을 명시적으로 저장했다. 실제로 처음 사용하는 그룹은 저장된 오프셋이 없을 수 있다. 이 구분을 17장에서 다시 다룬다.

먼저 **한 레코드를 두 번 읽을 수 있다**는 사실을 보여라. 다음에는 다른 오프셋의 두 이벤트가 같은 반납을 나타낼 수 있다는 점을 추가한다. 마지막으로 같은 이벤트 ID에 금액만 바뀐 충돌을 섞는다. 세 문제에서 확인할 키가 각각 다르다는 것이 이 책의 출발점이다.

앞선 Database & SQL, JPA & ORM, 동시성 & 데이터 정합성, 테스트 엔지니어링, Redis 교재의 가상 공공자전거 서비스를 이어 쓴다. 05편의 실습 D06에서 사용한 보상 규칙을 이 문서에 다시 제공한다. 이전 파일이나 대화가 없어도 시작할 수 있다. 돌멩이 서비스는 교육용 가상 사례이며 실제 지자체의 운영 정책이나 특정 프로젝트의 현재 구현으로 단정하지 않는다.

## 1. 독자와 학습 목표

### 1.1 독자와 범위

독자는 Java·Kotlin·Spring과 SQL을 공부했고 HTTP API를 만들 수 있지만 메시지 브로커를 직접 운영해 본 적은 없을 수 있다. Kafka를 처음 접한 독자에게는 소비자 그룹 하나와 파티션 하나만 먼저 보여라. 기초를 아는 독자는 문제에 맞는 장으로 바로 갈 수 있게 안내한다.

이 자료는 교재 제작을 위한 지시서다. 완성할 교재에는 아래 지시를 다시 나열하지 말고 독자가 배우는 본문, 그림, 실행 코드, 예상과 관찰, 문제와 해설을 제공하라.

| 독자가 겪는 일 | 가장 먼저 확인할 것 | 연결할 장과 실습 |
|---|---|---|
| Kafka에는 한 건인데 마일리지가 두 번 들어왔다. | 토픽·파티션·오프셋, 재시작 위치와 원장 키 | 00·17·20·24장, A·B |
| 서로 다른 메시지인데 한 번만 지급해야 한다. | 이벤트 ID와 업무상 지급 조건 | 02·25장, B |
| 소비자를 네 개 띄워도 세 개만 일한다. | 파티션 수, 그룹 소속, 실제 할당 | 12~15장, C |
| 같은 자전거의 상태가 10에서 8로 돌아간다. | 레코드 키, 발행 순서, 원본 버전, 비동기 처리 완료 순서 | 13·19·27장, C·F |
| 전송이 성공했는데 소비자가 읽지 못한다. | 연결한 클러스터, 키·파티션, 그룹 위치, 격리 설정, 미완료 트랜잭션 | 08·16~18·22장, A·D |
| 그룹의 lag이 0인데 사용자는 보상을 못 받았다. | 먼저 저장한 오프셋, 격리된 레코드, 업무 처리 지연, 원장 | 17·33·44장, B·E·G |
| 로컬에서는 잘 되지만 배포하면 접속이 끊긴다. | 초기 접속 주소, 반환된 브로커 주소, 클라이언트의 실제 연결 범위 | 03·40·46장, G |
| 브로커 한 대를 내리자 일부 토픽만 쓰기에 실패한다. | 해당 파티션의 리더, ISR, 최소 동기화 복제본 수, acks | 41~43장, G |

### 1.2 완주한 독자가 해낼 일

1. 사용자가 지금 알아야 하는 응답과 나중에 처리해도 되는 업무를 분리하고, Kafka 도입이 필요 없는 경우도 판단한다.
2. 한 이벤트의 원본 변경부터 발행, 브로커 저장, 읽기, 업무 커밋, 위치 저장까지 사건 순서를 기록한다.
3. 실제 레코드가 어느 토픽의 어느 파티션에 들어갔는지 그린다. 순서가 보장되는 범위와 그룹별 처리 위치를 표시한다.
4. 중복 전송, 같은 레코드 재처리, 같은 업무에 대한 다른 이벤트, 본문 충돌을 각각 검출한다.
5. 오프셋을 먼저 저장했을 때의 누락과 나중에 저장했을 때의 중복 가능성을 모두 재현한다.
6. 파티션을 늘리거나 처리 스레드를 추가할 때 순서와 처리량이 어떻게 달라지는지 측정한다.
7. Kafka 트랜잭션이 함께 결정할 수 있는 일과 외부 DB·결제·장치에 필요한 별도 검증을 구분한다.
8. Spring Kafka로 전송과 소비, 오류 처리, 재시도, 격리, 재처리를 구현하고 실제 브로커와 원장을 대조한다.
9. 스키마 변경, Outbox, CDC, Kafka Connect, Kafka Streams를 실제 데이터 흐름에서 선택한다.
10. KRaft, 복제, 장애 전환, 운영 지표, 권한, 용량과 비용을 연결해 장애를 진단하고 안전하게 복구한다.

### 1.3 수업 전체에서 고정할 사례

가상 지자체 A와 B에 자전거 번호 B17이 각각 있다. 대여 ID R1은 지역 안에서 유일하다. A 지역 U1의 R1이 정상 반납됐고 지급 규칙 RETURN은 **한 반납에 한 사람에게 200점 한 번**이다. 초기 잔액은 1,000점이다.

| 구분 | 이 실험의 예 | 의미 및 범위 |
|---|---|---|
| 대여 대상 | A, B17 | 어떤 지역의 어떤 자전거인가? |
| 대여 식별자 | A, R1 | 어떤 대여에서 일어난 반납인가? |
| 전송 키 | A:R1 | 첫 실험에서 같은 대여를 같은 파티션으로 보내기 위한 입력이다. |
| 사건 식별자 | A, E1 | 같은 사건의 재전달을 찾는다. 발행 재시도 때 바꾸지 않는다. |
| 물리 위치 | lab06-returns, 0, 0 | 이 실습 토픽이 유지되는 동안 해당 레코드를 가리킨다. 토픽을 다시 만들거나 클러스터를 바꾸면 별도로 식별해야 한다. |
| 수신 기록 | A, rewards, E1 | 같은 업무 소비자가 처리한 사건인지 확인한다. 일시적인 그룹 이름과 업무 소비자 이름을 구분한다. |
| 지급 고유 키 | A, R1, RETURN | 이벤트 ID가 달라도 같은 반납에 지급을 한 번만 허용한다. |
| 원본 버전 | 7 → 8 → 9 → 10 | 대여 가능, 확보, 반납, 다음 확보의 순서다. Kafka 오프셋과 별개다. |

실습의 고정 입력은 E1·200점, E2·200점, E1·900점의 **세 레코드**다. 첫 레코드를 한 번 더 읽기 때문에 안전한 처리 경로는 총 네 번 실행된다. E2는 새로운 이벤트 ID지만 같은 보상이다. 마지막 E1은 본문 불일치로 격리한다. 네 번째 실행을 만들려고 E1·200점을 다시 발행하지 마라.

### 1.4 HTTP, Redis, Kafka를 선택하는 출발점

| 상황 | 첫 설계 | 바뀌면 다시 판단할 조건 |
|---|---|---|
| 지금 B17을 빌릴 수 있는지 확정 | 권한·정책을 확인한 뒤 소유 서비스가 원본 조건을 판정하고 승인 이력과 함께 커밋 | 사용자를 대기 상태에 둘 수 있는지, 외부 장치 확인까지 필요한지 |
| 지도에서 최신 상태를 잠시 재사용 | 원본과 관측 시각을 둔 Redis 캐시, 필요할 때 로컬 캐시 | 갱신 빈도, 허용 지연, 무효화 유실 시 복구 수단 |
| 연결된 인스턴스에 변경을 신속히 알림 | 재연결 후 원본 동기화가 가능한 경우 Redis Pub/Sub을 후보로 둠 | 구독 공백 중 모든 변경을 다시 읽어야 하는지 |
| 소규모 작업 인계와 미확인 목록 추적 | 기존 Redis 운영 환경에서 Streams의 보존·복구 조건과 비교 | 재생 기간, 처리량, 장기 이력, 독립 구독자 수, 장애 분리 |
| 반납 이후 보상·통계·알림이 각자 재처리 | 반납과 Outbox를 한 번에 저장하고 Kafka에서 목적별 그룹이 독립 소비 | 도메인이 하나이고 외부 구독이나 재생이 필요 없다면 DB 작업 테이블도 비교 |

어느 한 도구를 도입하는 일 자체를 목표로 삼지 않는다. “언제까지 무엇이 확정돼야 하는지, 누가 무엇으로 복구할 수 있는지”를 먼저 묻는다.

## 2. 집필 방식과 실행 기준

### 2.1 매 장의 설명 순서

1. **한 문장 질문과 짧은 답.** 가장 쉬운 일상어로 먼저 답한다. 낯선 용어는 영어 원어와 이 예제에서의 역할을 설명한다.
2. **입력과 기대값.** 처음에는 작은 정수와 고정 ID를 쓴다. 독자가 다음에 읽을 값, 원장 잔액 또는 오류를 예측하게 한다.
3. **가장 작은 실행.** 구성요소를 하나씩 추가한다. CLI에서는 어느 터미널과 노드인지, Java에서는 전체 파일인지 일부 메서드인지 표시한다.
4. **내부 동작.** 요청을 누가 받고 어느 기록을 바꾸며 언제 성공으로 응답하는지 보인다. 처리 중이라는 상태도 포함한다.
5. **반례.** 딱 한 지점에서 작업을 중단하거나 입력을 바꾸고, 앞의 가정 중 무엇이 깨졌는지 설명한다.
6. **수정과 재검사.** 같은 실패를 다시 주입해 어떤 증거가 달라졌는지 적는다. 수정 후에도 남는 위험을 구분한다.
7. **설계 판단.** 적어도 두 가지 선택을 동일한 지연·순서·손실·비용 조건 아래 비교한다. 어느 조건에서 더 간단한 방식을 선택할 수 있는지도 적는다.
8. **복습.** 핵심 세 문장, 직접 푸는 문제와 별도 해설, 면접 질문과 꼬리 질문, 해당 장의 원문 근거, 다음 장으로 연결할 질문을 둔다.

기본 이해, 실습, 심화 해설을 분리한다. 처음 읽는 독자에게 100줄의 코드를 한 번에 주기 전에 핵심 5~10줄과 실행 전후 표를 먼저 보여 준다. 긴 코드는 같은 절의 뒷부분과 실습 파일에 둔다. 독자가 코드를 다 읽지 않아도 어떤 결과가 나오며 왜 그런지 먼저 이해할 수 있게 한다. 헷갈리는 사건 순서는 참여자별 표를 먼저 사용한다. 여러 경계에 걸친 관계는 간결한 Mermaid 그림으로 그리고, 한 그림에는 한 가지 질문만 담는다. 표·본문·코드에서 같은 ID와 금액을 유지한다.

### 2.2 매번 분리해야 하는 증거

| 질문 | 확인할 증거 | 추가로 확인할 것 |
|---|---|---|
| 발행할 사건이 남았는가? | 원본과 함께 커밋된 Outbox | 실제 전송 시도와 브로커 결과 |
| 발행자가 성공을 확인했는가? | Future의 결과, 토픽·파티션·오프셋, acks 설정 | 소비 결과와 업무 효과 |
| 소비자가 데이터를 받았는가? | poll 결과와 소비자 position | 처리 성공, 저장한 그룹 위치 |
| 외부 업무가 끝났는가? | 독립 연결에서 조회한 DB 커밋과 지급 키 | 소비 위치가 언제 저장됐는지 |
| 그룹은 어디서 다시 시작하는가? | 파티션별 committed offset | 이전 작업의 누락·충돌·격리 상태 |
| 사용자에게 보상이 반영됐는가? | 지급 원장, 잔액, 조회 모델의 반영 시각 | 보상 누락 대상과 중복 지급 대사 |

같은 단어를 다른 뜻으로 쓰지 않는다. 커밋이라는 말 앞에는 DB 커밋, 소비자 오프셋 커밋, Kafka 트랜잭션 커밋을 붙인다. 기록 시각, 브로커에 들어간 시각, 실제 반납 시각, 소비 시각, 사용자에게 보인 시각도 분리한다.

### 2.3 재현 환경

- 기본은 Java 21, Apache Kafka 4.2.2의 Scala 2.13 바이너리 배포본, 같은 버전의 Java 클라이언트다. 예제에 쓰는 Spring Boot 4.1.3, Spring for Apache Kafka 4.1.3과의 관리 의존성을 실제 빌드에서 확인한다. 이 조합은 재현용 기준이다. 최신 버전이라는 표현으로 바꾸지 마라.
- 기존 Kafka 3.8.1을 사용하는 독자를 위해 별도 호환성 표를 둔다. 브로커·클라이언트·관리 도구 버전, 메타데이터 관리 방식, 그룹 프로토콜, 명령 인자와 기본값을 비교한다. 4.x의 KRaft 시작 절차를 과거 버전에 그대로 복사하지 않는다.
- 첫 실행은 한 호스트의 폐기용 단일 KRaft 프로세스, 토픽 한 개, 파티션 한 개, 복제 계수 1이다. 묶어서 설명할 수 없는 복제와 장애 실험은 10절에서 분리한다.
- 기본 소비자는 일반 consumer group이다. assign, subscribe, classic, consumer 프로토콜, Share Group을 표로 나누고 각 예제에 어떤 방식을 썼는지 명시한다.
- 처음에는 두 필드짜리 문자열을 사용한다. 이후 실제 JSON, 스키마 호환성, 헤더, 직렬화 예외로 확장한다. 교육용 원장에는 SQLite를 쓴다. 실서비스 DB로 확장할 때 기본키·트랜잭션·락·동시성의 차이를 다시 확인한다.
- 로컬 전용 주소, 새 임시 저장소, 합성 데이터만 사용한다. 관리 명령과 장애 실험은 자신이 만든 실습 클러스터에서만 수행한다. 프로젝트 저장소, 기존 토픽·그룹·운영 데이터는 수정하지 않는다. 작업이 끝나면 실습 프로세스와 자원을 정리한다.
- 이 파일의 기대 출력과 사전 확인 기록을 새 프로젝트의 실행 결과로 붙여 넣지 않는다. 빌드와 실행이 어려운 부분은 준비물·명령·기대값·실패 진단을 제공하고 실제 검증 수준을 표시한다.

## 3. 13부 52장 집필 지도

아래 각 행은 독립된 장이다. 장 제목은 독자의 질문으로 시작하고 오른쪽 칸의 결과를 본문에서 직접 만들어라. 용어 정의와 설정 목록만으로 장을 끝내지 않는다.

### 1부 · 한 번 반납한 사건을 따라가다

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 00 | 한 번 반납했는데 왜 두 번 지급됐을까? | 첫 표의 마지막 행을 예측하고 A의 처음 세 레코드를 읽는다. 한 레코드의 재독과 두 번째 발행을 비교한다. |
| 01 | API에서 바로 처리하면 안 될까? | 반납 확정, 보상 적립, 푸시 전송의 응답 기한·실패 책임·다시 처리할 주체를 표로 만든다. DB 작업 테이블, 동기 호출, 큐, 이벤트 로그를 비교한다. |
| 02 | 레코드에는 어떤 정보를 넣을까? | key, value, headers, timestamp, topic, partition, offset을 실제 출력에 표시한다. 업무 식별자·사건 ID·추적 ID와 물리 위치의 수명을 구분한다. |
| 03 | 한 주소로 붙었는데 왜 다른 주소로 연결할까? | bootstrap, 메타데이터, 브로커와 리더, advertised.listeners를 따라간다. 호스트와 컨테이너가 받은 주소가 다를 때 진단 순서를 작성한다. |

### 2부 · 저장된 로그를 직접 읽다

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 04 | 읽은 메시지가 왜 사라지지 않을까? | 토픽·파티션·추가 기록 방식과 소비자별 위치를 그린다. 서로 다른 그룹이 같은 기록을 다시 읽는다. |
| 05 | 오프셋 12 다음에 15가 나올 수 있을까? | 세그먼트와 오프셋·시간 인덱스, 시작 위치, 리더 로그 끝, high watermark, last stable offset을 구분한다. 보존 기한에 따른 삭제, 키별 로그 정리(compaction), 제어 레코드, 중단된 트랜잭션의 영향과 일반적인 데이터 압축의 차이를 보여 준다. |
| 06 | 일주일 보존이면 꼭 일주일 뒤에 지워질까? | 세그먼트 교체, 시간·크기 제한, 파티션별 바이트 한도, 정리 주기를 비교한다. 유효하지 않은 그룹 위치로 시작할 때 선택지를 제시한다. |
| 07 | 최신 상태만 남겨도 되는 데이터는 무엇일까? | delete, compact, 혼합 정책과 키별 이력, tombstone, 재구성 시기를 비교한다. 지도 상태와 지급 이력에 서로 다른 정책을 선택한다. |

### 3부 · 보내는 쪽의 성공 조건

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 08 | send가 반환되면 저장된 것일까? | 직렬화, 파티션 결정, 배치 축적, 네트워크 요청, 응답, Future 완료를 시간순으로 적는다. 즉시 예외, 비동기 실패, 결과 불명 상태를 구분한다. |
| 09 | acks를 all로 두면 어떤 응답을 기다릴까? | 0·1·all에서 확인 가능한 범위와 ISR·min.insync.replicas의 관계를 설명한다. 42장의 장애 결과를 예측한다. |
| 10 | 기다리는 시간을 늘리면 더 빨라질까? | batch.size, linger.ms, 압축, 요청 크기와 buffer.memory를 하나씩 바꾼다. 처리량·지연 백분위·CPU·레코드 크기를 같은 입력으로 측정한다. |
| 11 | 타임아웃 뒤에 다시 보내도 될까? | max.block.ms, request.timeout.ms, delivery.timeout.ms, retries, in-flight, 멱등 설정의 적용 지점을 나눈다. 자동 재시도와 새 send 호출을 비교한다. |

### 4부 · 누구에게 어떤 순서로 보일까

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 12 | 한 서비스를 늘리는 것과 서비스를 하나 더 붙이는 것은 어떻게 다를까? | 동일 그룹 소비자 확장과 보상·통계 그룹 분리의 전달표를 만든다. 파티션 수와 실제 할당 수를 센다. |
| 13 | 같은 자전거의 사건은 항상 순서대로 올까? | A:R1, A:B17, A, 키 없음의 분포를 비교한다. 같은 키 바이트·파티셔너·파티션 수 조건, 명시적 파티션 지정, 생산자 간 경쟁, 파티션 증설을 실험한다. |
| 14 | 그룹에 누가 들어오고 나가는지 누가 정할까? | assign과 subscribe, 코디네이터, 고정 멤버십, classic과 consumer 프로토콜의 할당·heartbeat·timeout 설정 주체를 표로 만든다. |
| 15 | 소비자가 파티션보다 많아도 쓸모가 있을까? | C의 결과를 해석하고 일반 그룹과 Share Group의 할당·개별 확인·잠금·재전달·순서 차이를 확인한다. 선택한 버전의 지원 수준을 근거로 적는다. |

### 5부 · 읽은 위치와 끝낸 위치

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 16 | poll 한 번에 어디까지 읽을까? | 네트워크 fetch와 poll 반환 건수, 내부 버퍼, position, 처리 대기량, pause와 resume를 추적한다. |
| 17 | 다시 켜면 몇 번부터 읽을까? | 자동·수동 커밋, commitSync와 commitAsync, 그룹별 위치 저장, auto.offset.reset, seek, 정해진 시각으로 이동을 비교한다. 실패한 과거 비동기 커밋을 뒤늦게 재시도할 때의 위험을 보인다. |
| 18 | 처리 중에 파티션을 다른 소비자에게 넘기면 어떻게 될까? | 최대 poll 간격, 세션 만료, 멤버 이탈, 재조정 시점, revoke·lost·assigned 콜백에서 허용할 일을 나눈다. 늦은 이전 소유자의 쓰기를 추적한다. |
| 19 | 병렬 작업이 순서대로 끝나지 않아도 커밋해도 될까? | 전용 poll 스레드와 제한된 작업 큐, 파티션별 미완료 목록, 커밋 가능한 경계, 종료·인계 시 처리를 코드로 보인다. |

### 6부 · 한 번 처리했다는 말의 범위

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 20 | 어느 줄에서 멈추면 빠지고 어느 줄에서 멈추면 중복될까? | 업무 처리 전후와 오프셋 커밋 전후를 나눈 장애표로 at-most-once와 at-least-once의 비용을 설명한다. |
| 21 | 멱등 프로듀서가 중복 보상을 막아 줄까? | 프로듀서 ID, epoch, 시퀀스 번호, 클라이언트 재시도, 재시작 후 재발행의 보장 범위를 D01로 구분한다. |
| 22 | 결과를 보냈는데 왜 읽히지 않을까? | 트랜잭션 코디네이터, 시작·커밋·중단, 제어 레코드, 두 격리 수준과 미완료 트랜잭션 뒤에서의 대기를 시간표로 만든다. |
| 23 | 읽은 위치와 쓴 결과를 함께 결정할 수 있을까? | Kafka 내 변환에서 sendOffsetsToTransaction, 그룹 메타데이터, 펜싱, 중단 후 재독을 실험한다. 외부 DB·HTTP·기기 제어에 남는 작업을 표시한다. |

### 7부 · DB와 Kafka 사이의 빈틈

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 24 | DB 저장 직후 프로세스가 꺼지면 누가 발행할까? | DB 먼저, Kafka 먼저, 커밋 후 콜백, 트랜잭셔널 Outbox를 비교한다. 반납과 발행할 사건을 한 DB 트랜잭션으로 저장한다. |
| 25 | 같은 이벤트와 같은 지급을 어떻게 구분할까? | B의 단일 소비자 버전을 다중 인스턴스용으로 확장한다. 수신 이력, 업무 고유 제약, 충돌 보관, 재시도 가능한 실패를 분리한다. |
| 26 | 발행 성공 뒤 전송 완료 표시만 실패하면 어떻게 할까? | 폴링 중계기의 작업 소유권·재획득·순서, CDC의 변경 위치·스냅샷·재개를 비교한다. 같은 사건 ID가 다시 나오는 원인을 보여 준다. |
| 27 | 늦은 사건을 무시해도 될까? | 전체 상태 통지와 증감 사건을 구분한다. 버전 누락·역전, 보정 이벤트, 재조회, 대사, 보상 트랜잭션과 Saga를 실제 사례에 적용한다. |

### 8부 · Java와 Spring에서 동작을 확인하다

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 28 | KafkaTemplate과 리스너 컨테이너는 무엇을 대신할까? | 순수 Java와 E의 클래스, Spring Boot 자동 구성을 비교한다. ProducerFactory, ConsumerFactory, 컨테이너 팩토리, 관리 빈과 유효 설정을 연결한다. |
| 29 | 리스너가 정상 반환하면 어떤 위치가 저장될까? | @KafkaListener, 그룹과 id, concurrency, 레코드·배치, RECORD·BATCH·MANUAL·MANUAL_IMMEDIATE, auto commit, asyncAcks의 조건을 확인한다. |
| 30 | @Transactional 하나로 DB와 Kafka를 묶을 수 있을까? | 어떤 트랜잭션 관리자가 쓰였는지, 두 번째 커밋 실패와 롤백 경로를 기록한다. Kafka 전용 트랜잭션과 Outbox 설계를 비교한다. |
| 31 | 테스트가 통과하면 운영에서도 같을까? | 단위 테스트, TopologyTestDriver, Embedded Kafka, Testcontainers, 실제 브로커의 증명 범위를 구분한다. Java와 Kotlin의 Future·예외·널·코루틴 취소 차이를 코드로 검증한다. |

### 9부 · 실패한 레코드를 다루다

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 32 | 한 건이 계속 실패하면 어디까지 멈출까? | 일시적 오류, 잘못된 본문, 미정 결과, 업무상 거절을 구분한다. 오류 처리기, 대기, 횟수, 지터, retry topic, 재시도 중 순서 변화를 다룬다. |
| 33 | DLT에 옮겼다면 업무는 끝난 걸까? | 격리 발행 성공·실패, 원본 위치 저장, 원인 확인, 수정 후 재투입, 이중 재투입 차단, 원장 대사의 책임자를 정한다. |
| 34 | 리스너에 들어오기도 전에 실패하면 어떻게 찾을까? | 키와 값의 역직렬화 오류, 원본 바이트, 헤더, 안전한 로그, 오류 처리용 역직렬화기, 재발행 시 직렬화 형식을 확인한다. |
| 35 | 새 필드를 먼저 배포해도 될까? | JSON, Avro, Protobuf와 스키마 관리 도구의 역할을 비교한다. 작성자·독자 버전 네 조합으로 필드 추가·삭제·의미 변경을 검증한다. |

### 10부 · 사건에서 상태와 통계를 만들다

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 36 | 레코드 수와 실제 반납 건수는 왜 다를까? | KStream, KTable, GlobalKTable, key 변경, repartition, 집계와 상태 저장소를 비교한다. F의 잘못된 집계를 올바르게 고친다. |
| 37 | 어제 반납한 기록이 오늘 도착하면 어느 날에 셀까? | event time, 처리 시각, stream time, window, grace, 늦은 데이터와 보정 정책, 조인 조건을 고정된 시간으로 실험한다. |
| 38 | 집계 서버가 사라지면 상태는 어디서 되살릴까? | task, 로컬 상태, changelog, standby, application.id, 복구 중 조회, 처리 보장, 재구축 소요 시간을 확인한다. |
| 39 | 직접 중계기를 만들지 않고 DB 변경을 옮길 수 있을까? | Connect worker·connector·task·converter·SMT와 내부 토픽을 구분한다. Source·Sink, CDC, 재시작, 중복 처리와 커넥터별 보장을 따로 검증한다. |

### 11부 · 브로커와 컨트롤러가 고장 났을 때

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 40 | KRaft 컨트롤러는 어떤 기록을 관리할까? | 메타데이터 쿼럼과 토픽 데이터 복제를 나눈다. 브로커·컨트롤러·통합 역할, 노드 ID, 리스너, 초기화와 재기동의 차이를 보여 준다. |
| 41 | 복제본이 세 개면 언제나 세 곳에 최신 값이 있을까? | 리더·팔로워, ISR 진입과 이탈, 로그 끝 위치, 리더 epoch, 복제 지연과 읽기 경계를 파티션별로 정리한다. |
| 42 | 한 대가 나갔는데 왜 토픽별로 성공 여부가 다를까? | G에서 최소 ISR 2와 3을 비교한다. ELR의 적용 버전·활성 상태, 정상 선출, 불완전 복제본 선출의 위험을 확인한다. |
| 43 | 점검과 업그레이드에 어떤 순서가 필요할까? | 복제본 이동, 속도 제한, 랙 분산, 순차 재시작, 기능 수준 변경, 클라이언트 호환성, 복구 중지 조건과 되돌릴 수 없는 단계를 정리한다. |

### 12부 · 지연, 비용, 접근 권한, 복구

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 44 | lag이 0인데 왜 적립이 안 됐을까? | 파티션별 거리, 가장 오래된 미완료 시간, DLT, 원장 대사, 처리량과 유입률을 한 화면에 놓는다. 지표로 구분할 수 없는 가설을 표시한다. |
| 45 | 하루에 얼마를 저장하고 소비자를 몇 개 둘까? | 실제 직렬화 크기, 압축비, 복제 계수, 보존 기간, 버스트, 여유 공간, 네트워크와 DB 연결 수를 계산하고 부하 실험으로 수정한다. |
| 46 | 다른 지역의 사건을 읽지 못하게 하려면 어떻게 할까? | TLS, SASL, ACL, 서비스 계정, 그룹·토픽·트랜잭션 ID 권한, 할당량과 비밀 관리, 공용 토픽의 격리 한계를 설명한다. |
| 47 | 클러스터를 바꾸면 어디부터 다시 읽을까? | 원격 복제, MirrorMaker 2, 그룹 위치 변환, RPO·RTO, 이중 쓰기 방지, 전환·복귀와 중복 지급 대사를 리허설한다. |

### 13부 · 돌멩이 서비스 통합 프로젝트

| 장 | 독자의 질문 | 본문에서 만들어 볼 결과 |
|---|---|---|
| 48 | 어떤 업무부터 이벤트로 분리할까? | 승인·반납·마일리지·지도·통계·알림의 소유권, 원본, 지연 허용치, 실패 책임과 Kafka를 뺀 대안을 정한다. |
| 49 | 한 반납의 전체 이력을 어떻게 추적할까? | 원본과 Outbox, 발행, 그룹별 소비, 원장, 충돌 격리, 조회 모델을 하나의 재현 가능한 프로젝트에 연결한다. |
| 50 | 다섯 군데에서 차례로 끊어도 복구할 수 있을까? | 중계기 재기동, 소비자 인계, 버전 역전, 격리 실패, 복제본 이탈을 주입하고 복구 전후 데이터를 대사한다. |
| 51 | 이 팀에 Kafka를 도입할 근거가 충분할까? | 동일한 요구에서 간단한 대안과 운영비·복구·측정 결과를 비교한다. 설계 결정문, 장애 보고서와 면접 답변을 완성한다. |

### 학습 경로와 실습 작성 규칙

- **처음 읽을 때** 00~04 → 12 → 16~17 → 20 → 25 → 28~29 → 44 → 49장 순으로 한 사건을 끝까지 따라간다.
- **실무에서 중복을 조사할 때** 02 → 11 → 17~23 → 24~27 → 30 → 33장으로 이동한다.
- **운영 장애를 조사할 때** 03 → 05~06 → 14 → 18 → 40~47장을 먼저 본다.
- **완주할 때** 부별 순서를 따른다. 첫 실습에서 사용한 용어를 각 심화 장에서 다시 정의하고 관련 실습으로 돌아가는 링크를 둔다.

4~10절의 A01~G06은 일곱 묶음, 총 42개 실습 과제다. 각 행마다 사전 조건, 독자가 바꿀 한 가지, 실행 파일과 명령, 실패를 넣는 위치, 기대값과 그 근거, 실제 관찰과 판정, 정리·재실행 방법을 갖춘 실습지를 작성하라. 한 프로그램으로 여러 항목을 확인하면 어떤 출력과 단언이 어느 항목을 증명하는지 연결하라. 추가로 이벤트를 발행하는 과제는 기준 세 건이 있는 토픽과 격리한다.

## 4. 실습 A · 첫 레코드를 보내고 같은 위치를 다시 읽는다

### 4.1 가장 먼저 독자에게 보여 줄 설명

“반납했다”는 사건을 종이에 한 줄 적었다고 상상하자. 보상 담당자와 통계 담당자는 같은 줄을 읽고도 서로 다른 곳까지 일을 끝낼 수 있다. 여기서 **적힌 줄의 번호**와 **각 담당자가 다음에 읽기로 저장한 번호**가 다르다. 실제 Kafka에서는 번호가 파티션마다 따로 붙고, 기록은 보존 정책에 따라 사라지며, 중간 번호가 비어 있을 수도 있다.

이 비유를 한 문단에서 마치고 실제 레코드로 전환하라. 첫 질문은 “파티션 0의 오프셋 0을 두 번 조회하면 저장된 줄 수가 늘까?”로 한다. 그 다음 보상과 통계를 분리한다.

### 4.2 한 호스트에서 시작하기

macOS 또는 Linux의 Bash와 Java 21을 기준으로 한다. [Apache Kafka 4.2.2 바이너리 보관소](https://archive.apache.org/dist/kafka/4.2.2/)에서 `kafka_2.13-4.2.2.tgz`와 함께 제공되는 검증 정보를 확인한 뒤 전용 폴더에 푼다. 배포처를 확인하고 배포본의 SHA-512를 대조한다. 소스 압축 파일과 구분한다. 5절에는 별도로 [SQLite JDBC 3.53.4.0](https://repo.maven.apache.org/maven2/org/xerial/sqlite-jdbc/3.53.4.0/)이 필요하다.

완성 교재에는 압축 해제, 의존성 준비와 버전 확인부터 한 번에 재현할 스크립트도 제공한다. 아래 명령은 **새 실습 폴더가 현재 디렉터리**이며 그 안에 풀어 둔 배포본 폴더와 SQLite JDBC JAR, 이 문서의 Java 파일들이 있다고 가정한다. 다른 위치에 설치했으면 해당 변수만 절대 경로로 바꾼다.

A~F의 기본 실습은 같은 전용 Bash 프로세스에서 순서대로 실행한다. 자동화할 때는 필요한 블록을 순서대로 연결한다. A의 시작용 스크립트를 별도 프로세스로 실행하고 곧바로 끝내면 종료 처리에 의해 브로커도 내려간다. G는 완전히 분리한다. 아래는 Python 3로 사용 가능한 로컬 포트를 선택한다. 포트 확인과 바인드 사이에 다른 프로세스가 선점할 수도 있으므로 시작한 프로세스와 클러스터 ID를 다시 검사한다.

```bash
set -euo pipefail
export KAFKA_HOME="$PWD/kafka_2.13-4.2.2"
SQLITE_JAR="$PWD/sqlite-jdbc-3.53.4.0.jar"
BIN="$KAFKA_HOME/bin"
test -x "$BIN/kafka-storage.sh"
java -version
RUN=$(mktemp -d)
export LOG_DIR="$RUN/log"
mkdir -p "$LOG_DIR"
read -r BP CP < <(python3 - <<'PY'
import socket
with socket.socket() as a, socket.socket() as b:
    a.bind(("127.0.0.1", 0))
    b.bind(("127.0.0.1", 0))
    print(a.getsockname()[1], b.getsockname()[1])
PY
)
BS="127.0.0.1:$BP"
CTRL="127.0.0.1:$CP"
cat > "$RUN/node.properties" <<EOF
process.roles=broker,controller
node.id=1
controller.quorum.bootstrap.servers=$CTRL
listeners=PLAINTEXT://$BS,CONTROLLER://$CTRL
advertised.listeners=PLAINTEXT://$BS
controller.listener.names=CONTROLLER
inter.broker.listener.name=PLAINTEXT
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
log.dirs=$RUN/data
num.partitions=1
auto.create.topics.enable=false
group.initial.rebalance.delay.ms=0
offsets.topic.num.partitions=3
offsets.topic.replication.factor=1
transaction.state.log.num.partitions=3
transaction.state.log.replication.factor=1
transaction.state.log.min.isr=1
share.coordinator.state.topic.replication.factor=1
share.coordinator.state.topic.min.isr=1
EOF

CID=$("$BIN/kafka-storage.sh" random-uuid)
"$BIN/kafka-storage.sh" format --standalone -t "$CID" -c "$RUN/node.properties"
KAFKA_HEAP_OPTS="-Xms128m -Xmx512m" "$BIN/kafka-server-start.sh" \
  "$RUN/node.properties" > "$RUN/broker.log" 2>&1 &
BROKER_PID=$!
stop_kafka_lab06() {
  if kill -0 "$BROKER_PID" 2>/dev/null; then
    kill -TERM "$BROKER_PID" 2>/dev/null || true
  fi
  wait "$BROKER_PID" 2>/dev/null || true
  printf 'Lab directory: %s\n' "$RUN"
}
trap stop_kafka_lab06 EXIT
cat > "$RUN/admin.properties" <<EOF
request.timeout.ms=3000
default.api.timeout.ms=5000
EOF
ready=0
for attempt in {1..12}; do
  kill -0 "$BROKER_PID" 2>/dev/null || break
  if "$BIN/kafka-metadata-quorum.sh" --bootstrap-server "$BS" \
      --command-config "$RUN/admin.properties" describe --status \
      > "$RUN/quorum.txt" 2> "$RUN/status.err" &&
     grep -Fq -- "$CID" "$RUN/quorum.txt"; then
    ready=1
    break
  fi
  sleep 1
done
if [[ "$ready" != 1 ]]; then
  tail -n 30 "$RUN/broker.log" "$RUN/status.err"
  exit 1
fi
cat "$RUN/quorum.txt"
create_topic_lab06() {
  "$BIN/kafka-topics.sh" --bootstrap-server "$BS" --create \
    --topic "$1" --partitions "$2" --replication-factor 1
}
create_topic_lab06 lab06-returns 1
"$BIN/kafka-topics.sh" --bootstrap-server "$BS" --describe --topic lab06-returns
```

위의 format은 새 실습 디렉터리에서 한 번만 수행한다. 재기동을 가르칠 때는 초기화 단계와 기동 단계를 파일로 분리한다. 단일 노드용 내부 토픽 복제 계수와 평문 연결을 운영 설정으로 복사하지 않는다.

### 4.3 입력은 딱 세 건이다

```bash
printf '%s\n' 'A:R1|E1,200' 'A:R1|E2,200' 'A:R1|E1,900' |
  "$BIN/kafka-console-producer.sh" --bootstrap-server "$BS" \
  --topic lab06-returns --reader-property parse.key=true \
  --reader-property 'key.separator=|' --command-property acks=all

read_three_lab06() {
  "$BIN/kafka-console-consumer.sh" --bootstrap-server "$BS" \
    --topic lab06-returns --partition 0 --offset earliest \
    --max-messages 3 --timeout-ms 15000 \
    --formatter-property print.partition=true \
    --formatter-property print.offset=true \
    --formatter-property print.key=true
}
read_three_lab06
read_three_lab06
"$BIN/kafka-get-offsets.sh" --bootstrap-server "$BS" --topic lab06-returns --time latest
```

초기화한 토픽에서 두 번 모두 아래 세 줄을 얻는다. 열 사이 탭과 도구의 처리 건수 안내는 분리해 비교한다.

```text
Partition:0    Offset:0    A:R1    E1,200
Partition:0    Offset:1    A:R1    E2,200
Partition:0    Offset:2    A:R1    E1,900
```

`lab06-returns:0:3`은 이 실험에서 파티션의 끝 경계가 3이라는 뜻이다. 마지막으로 본 레코드 번호는 2다. 두 번의 명시적 조회는 업무 소비자가 재시작하면서 그룹 위치를 회복했다는 증거가 될 수 없다. 그 차이는 B에서 확인한다.

### 4.4 과제와 판정 기준

| ID | 독자가 할 일 | 독자가 보여 줄 증거 |
|---|---|---|
| A01 | 새 KRaft 프로세스를 시작하고 파티션 하나를 만든다. | 예상 클러스터 ID, 실제 리더·복제본·ISR, 비어 있는 파티션의 처음과 끝을 기록한다. |
| A02 | 세 줄을 딱 한 번 전송한다. | 파티션·오프셋·키·값을 위 표와 대조한다. 세 키가 같아도 값 세 건이 남은 이유를 말한다. |
| A03 | 처음부터 두 번 명시적으로 읽는다. | 총 여섯 번 보았지만 물리 위치는 세 가지이며 끝은 3이다. |
| A04 | 새 보상 그룹과 통계 그룹이 처음부터 각각 1건과 3건을 처리하고 수동 커밋한다. | 같은 파티션의 저장 위치가 각각 1과 3이다. Admin으로 두 위치를 독립 조회한다. |
| A05 | A04의 보상 그룹을 earliest로 재기동하고 새 그룹도 비교한다. | 유효한 위치가 남은 그룹은 1, 새 그룹은 0에서 출발한다. 별도 새 그룹의 latest는 할당과 위치 확인 후 새 입력을 주어 확인한다. |
| A06 | 별도 토픽에서 키 없이 전송한 경우, 같은 키, 같은 문자열을 다른 바이트로 직렬화한 경우를 나눈다. | 실제 키 바이트·파티션·파티셔너를 기록한다. 다른 바이트도 같은 파티션에 갈 수 있다. 예측과 관측을 구분한다. |

A05의 추가 입력은 별도 복제 실습 토픽을 사용한다. 지시대로 세 건을 넣었는데 시작 오프셋이 0이 아니거나 끝이 3이 아니면 이 실습 인스턴스에서 멈춰 원인을 찾는다. 기존 서버의 토픽을 삭제하거나 그룹을 초기화하지 않는다.

## 5. 실습 B · 한 번의 반납에서 1,000점, 1,400점, 1,200점이 나오는 이유

### 5.1 독자가 먼저 채워 볼 표

둘 중 먼저 성공한 일을 고정하고 다음 일을 생략한 뒤 소비자를 닫는다. 같은 그룹으로 새 소비자를 만들고 원장도 새 DB 연결로 확인한다. 아래 세 경로는 **관찰을 끝내는 시점이 다르다.** 합계만 놓고 세 경로가 모두 같은 입력을 끝까지 처리했다고 쓰지 않는다.

| 경로 | 첫 번째 소비자가 끝낸 일 | 재기동 직후 | 관찰을 멈추는 때 | 잔액 |
|---|---|---:|---|---:|
| early | 다음 위치 1을 저장하고 지급을 생략 | 1 | E2를 처리하기 전 | 1,000점 |
| naive | 지급을 저장하고 다음 위치 저장을 생략 | 0 | E1을 재처리하고 위치 1을 저장한 직후 | 1,400점 |
| safe | 수신 이력과 지급을 함께 저장하고 다음 위치 저장을 생략 | 0 | E1 재처리, E2 처리, E1 본문 충돌까지 기록한 직후 | 1,200점 |

early에서는 첫 레코드를 건너뛴 사실까지만 확인했다. E2가 나중에 같은 지급을 보완할 수 있다. 이를 구분하기 위해 E1만 담은 별도 토픽으로 끝까지 처리한 결과도 추가하라.

### 5.2 그대로 실행할 수 있는 기준 구현

파일명은 `LedgerProbe.java`다. 업무 처리 도중 특정 지점에서 멈춘 효과를 결정적으로 재현하는 코드다. OS 강제 종료, 디스크 장애, 리밸런싱을 유발하지 않는다. 자동 커밋을 끄고 수동 할당으로 해당 파티션 하나만 읽는다. 첫 읽기 전에 실험 기준 위치 0을 명시적으로 저장한다.

```java
import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;

public class LedgerProbe {
    static final String TOPIC = "lab06-returns";
    static final TopicPartition TP = new TopicPartition(TOPIC, 0);

    static KafkaConsumer<String,String> open(String bs, String group) {
        var props = new Properties();
        props.put("bootstrap.servers", bs);
        props.put("group.id", group);
        props.put("enable.auto.commit", "false");
        props.put("auto.offset.reset", "earliest");
        props.put("max.poll.records", "1");
        props.put("allow.auto.create.topics", "false");
        var c = new KafkaConsumer<String,String>(props,
                new StringDeserializer(), new StringDeserializer());
        c.assign(List.of(TP));
        return c;
    }

    static ConsumerRecords<String,String> one(KafkaConsumer<String,String> c, long offset) {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 20_000_000_000L) {
            var batch = c.poll(Duration.ofMillis(300));
            if (batch.isEmpty()) continue;
            var r = batch.iterator().next();
            if (batch.count() != 1 || r.offset() != offset || !"A:R1".equals(r.key()))
                throw new AssertionError("unexpected input");
            return batch;
        }
        throw new AssertionError("poll timed out at " + offset);
    }

    static int scalar(Connection db, String sql) throws SQLException {
        try (var s = db.createStatement(); var rs = s.executeQuery(sql)) {
            if (!rs.next()) throw new SQLException("no row");
            return rs.getInt(1);
        }
    }

    static void init(String url) throws SQLException {
        try (var db = DriverManager.getConnection(url); var s = db.createStatement()) {
            s.execute("CREATE TABLE receipt(event_id TEXT PRIMARY KEY, body TEXT NOT NULL)");
            s.execute("CREATE TABLE payout(ride TEXT PRIMARY KEY, points INTEGER NOT NULL)");
            s.execute("CREATE TABLE bad_payout(points INTEGER NOT NULL)");
            s.execute("CREATE TABLE conflict_log(src_offset INTEGER PRIMARY KEY, body TEXT NOT NULL)");
        }
    }

    static String apply(String url, ConsumerRecord<String,String> r, boolean guard)
            throws SQLException {
        String[] v = r.value().split(",", -1);
        if (v.length != 2 || v[0].isBlank()) throw new IllegalArgumentException();
        int points = Integer.parseInt(v[1]);
        String body = r.key() + "|" + r.value();
        try (var db = DriverManager.getConnection(url)) {
            db.setAutoCommit(false);
            try {
                String result;
                if (!guard) {
                    try (var s = db.prepareStatement("INSERT INTO bad_payout VALUES (?)")) {
                        s.setInt(1, points);
                        s.executeUpdate();
                    }
                    result = "PAID_WITHOUT_GUARD";
                } else {
                    String old = null;
                    try (var s = db.prepareStatement("SELECT body FROM receipt WHERE event_id=?")) {
                        s.setString(1, v[0]);
                        try (var rs = s.executeQuery()) {
                            if (rs.next()) old = rs.getString(1);
                        }
                    }
                    if (old != null && old.equals(body)) {
                        result = "REPLAY";
                    } else if (old != null || points != 200) {
                        try (var s = db.prepareStatement(
                                "INSERT INTO conflict_log VALUES (?,?) ON CONFLICT(src_offset) DO NOTHING")) {
                            s.setLong(1, r.offset());
                            s.setString(2, body);
                            s.executeUpdate();
                        }
                        result = "CONFLICT";
                    } else {
                        try (var s = db.prepareStatement("INSERT INTO receipt VALUES (?,?)")) {
                            s.setString(1, v[0]);
                            s.setString(2, body);
                            s.executeUpdate();
                        }
                        try (var s = db.prepareStatement(
                                "INSERT INTO payout VALUES (?,?) ON CONFLICT(ride) DO NOTHING")) {
                            s.setString(1, r.key());
                            s.setInt(2, points);
                            result = s.executeUpdate() == 1 ? "APPLIED" : "SAME_GRANT";
                        }
                    }
                }
                db.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                db.rollback();
                throw ex;
            }
        }
    }

    static long committed(KafkaConsumer<String,String> c) {
        return c.committed(Set.of(TP)).get(TP).offset();
    }

    static void experiment(String bs, String mode) throws Exception {
        String group = "lab06-" + mode + "-" + UUID.randomUUID();
        Path file = Files.createTempFile("lab06-" + mode + "-", ".db");
        String url = "jdbc:sqlite:" + file.toAbsolutePath();
        init(url);
        boolean early = mode.equals("early");
        boolean safe = mode.equals("safe");
        var results = new ArrayList<String>();
        try (var c = open(bs, group)) {
            c.seek(TP, 0L);
            c.commitSync(Map.of(TP, new OffsetAndMetadata(0L)));
            var first = one(c, 0);
            if (early) c.commitSync(first.nextOffsets());
            else results.add(apply(url, first.iterator().next(), safe));
            if (c.position(TP) != 1 || committed(c) != (early ? 1 : 0))
                throw new AssertionError("first boundary");
        }
        try (var c = open(bs, group)) {
            long resume = c.position(TP);
            if (resume != (early ? 1 : 0)) throw new AssertionError("resume");
            if (!early) {
                int count = safe ? 3 : 1;
                for (long i = 0; i < count; i++) {
                    var batch = one(c, i);
                    results.add(apply(url, batch.iterator().next(), safe));
                    c.commitSync(batch.nextOffsets());
                }
            }
            try (var db = DriverManager.getConnection(url)) {
                int balance = 1000 + scalar(db, "SELECT COALESCE(SUM(points),0) FROM payout")
                        + scalar(db, "SELECT COALESCE(SUM(points),0) FROM bad_payout");
                int known = scalar(db, "SELECT COUNT(*) FROM receipt");
                int grants = scalar(db, "SELECT COUNT(*) FROM payout");
                int conflicts = scalar(db, "SELECT COUNT(*) FROM conflict_log");
                long next = committed(c);
                System.out.printf("%s resume=%d next=%d balance=%d %s%n",
                        mode, resume, next, balance, results);
                if (balance != (early ? 1000 : safe ? 1200 : 1400)
                        || next != (safe ? 3 : 1)
                        || known != (safe ? 2 : 0) || grants != (safe ? 1 : 0)
                        || conflicts != (safe ? 1 : 0)) throw new AssertionError(mode);
                if (safe && !results.equals(List.of(
                        "APPLIED","REPLAY","SAME_GRANT","CONFLICT")))
                    throw new AssertionError(results);
            }
        }
        Files.delete(file);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !args[0].matches("127[.]0[.]0[.]1:[0-9]+"))
            throw new IllegalArgumentException("local lab endpoint only");
        for (String mode : List.of("early", "naive", "safe")) experiment(args[0], mode);
    }
}
```

```bash
test -r "$SQLITE_JAR"
java -cp "$KAFKA_HOME/libs/*:$SQLITE_JAR" LedgerProbe.java "$BS"
```

기준 실행에서 확인한 출력은 다음과 같다.

```text
early resume=1 next=1 balance=1000 []
naive resume=0 next=1 balance=1400 [PAID_WITHOUT_GUARD, PAID_WITHOUT_GUARD]
safe resume=0 next=3 balance=1200 [APPLIED, REPLAY, SAME_GRANT, CONFLICT]
```

| safe 실행 순서 | 물리 오프셋 | 입력 | 수신 이력 누계 | 정상 지급 누계 | 충돌 누계 | 해석 |
|---|---:|---|---:|---:|---:|---|
| 1 | 0 | E1,200 | 1 | 1 | 0 | 처음 처리한 반납이다. 지급 후 그룹 위치 저장을 생략한다. |
| 2 | 0 | E1,200 | 1 | 1 | 0 | 같은 위치의 같은 사건을 재처리했다. |
| 3 | 1 | E2,200 | 2 | 1 | 0 | 수신 자체는 새 사건이다. 같은 지급은 막는다. |
| 4 | 2 | E1,900 | 2 | 1 | 1 | 같은 ID와 다른 내용이다. 첫 지급은 유지하고 충돌을 보관한다. |

`resume`은 소비자를 다시 만들었을 때 처음 확인한 위치다. `next`는 위 표에서 정한 관찰 종료 시점의 그룹 위치다. 잔액은 1,000점에 원장의 합계를 더한 계산값이다. 별도 잔액 테이블까지 동기화한 실험으로 소개하지 않는다.

### 5.3 눈에 잘 띄지 않는 제한을 가르칠 것

위 코드는 지역 A, 지급 대상 U1, 지급 규칙 RETURN, 논리 소비자 rewards, 파티션 하나, 동시 처리자 한 명을 고정했다. 입력 검증도 두 필드와 고정 금액으로 한정한다. 원본 DB의 실제 반납 여부, 지급 대상과 정책을 다시 조회하는 절차는 49장에 구현한다. 단일 소비자용 조회 후 삽입 코드를 여러 소비자에게 그대로 적용하지 않는다.

아래처럼 범위를 늘린다. DB 엔진에 맞는 실제 DDL과 트랜잭션 테스트를 제공하라.

| 기록 | 고유 조건 예시 | 동시 실행 시 확인할 내용 |
|---|---|---|
| 처리한 사건 | `(tenant_id, logical_consumer, event_id)` | 같은 ID로 도착한 본문의 업무 필드를 정규화해 비교한다. 원본 최초 기록을 덮어쓰지 않는다. |
| 지급 원장 | `(tenant_id, ride_id, reward_rule)` | 대상 사용자·금액·단위가 동일한 기존 지급이면 추가 지급을 막는다. 값이 다르면 별도 충돌이다. |
| 충돌 보관 | `(cluster_id, topic_id, partition_no, source_offset, logical_consumer)` | 원래 사건 ID, 충돌 사유, 재처리 상태를 남긴다. 원본 위치가 바뀌는 재발행에서는 별도의 업무 충돌 식별도 검토한다. |
| 잔액을 저장할 때 | `(tenant_id, user_id)` | 새 지급 행을 실제로 만든 경우에만 같은 DB 트랜잭션에서 원자적으로 증가시킨다. 원장 합계와 대사한다. |

두 연결이 같은 지급을 동시에 시도하도록 시작점을 맞춘다. 고유 제약을 최종 판정에 사용하고, 삽입이 거절됐을 때 충돌한 제약과 이미 존재하는 값을 확인한다. DB별로 오류 후 트랜잭션을 이어 갈 수 있는지, 다시 읽을 때 상대 커밋이 보이는지, 전체 트랜잭션을 재시도해야 하는지를 구분한다. `ON CONFLICT DO NOTHING`만으로 모든 충돌을 정상 처리했다고 기록하지 않는다.

성공, 내용이 일치하는 중복, 내구성 있게 보관한 충돌에만 해당 정책대로 다음 위치를 저장한다. DB 처리 결과가 불명확하면 고유 키로 재조회하고 재처리해도 결과가 어긋나지 않게 한다. 수신 이력을 일찍 지웠을 때의 영향, 보존 기간을 넘는 수동 재처리, 환수와 보정에 사용할 별도 거래 키도 정한다.

### 5.4 과제와 판정 기준

| ID | 장애 또는 입력 | 통과를 판정하는 증거 |
|---|---|---|
| B01 | 위치를 먼저 저장하고 업무를 생략한다. | 재시작 위치 1, 첫 지급 0건을 보인다. E1만 있는 추가 토픽에서는 lag 0인데 보상이 없을 수 있다. |
| B02 | 지급 저장 직후 같은 레코드를 다시 처리한다. | 같은 토픽·파티션·오프셋으로 지급 두 건, 잔액 1,400점을 만든다. |
| B03 | E1 저장 후 위치 저장 없이 다시 연다. | 두 번째 시도는 REPLAY, 첫 기록의 내용과 1,200점이 유지된다. |
| B04 | 같은 R1로 E2를 보낸다. | 수신 기록 두 건, 지급 한 건, 추가 증액 0점이다. |
| B05 | E1의 금액을 900으로 바꿔 도착시킨다. | 충돌 한 건을 보관하고 기존 수신 원문과 지급은 바뀌지 않는다. 같은 충돌 재독도 따로 검증한다. |
| B06 | 서로 다른 두 연결에서 같은 업무를 동시에 처리하고 B 지역의 R1도 추가한다. | 지역별 지급 한 건씩이다. 다른 사용자·금액의 재요청은 무조건 성공으로 처리하지 않는다. |

B06의 동시성 확장은 실제 대상 관계형 DB로 별도 수행한다. 첫 코드의 `Files.delete`는 검증 통과 후 그 실행에서 만든 임시 DB만 정리한다. 중간 상태를 직접 살펴보는 변형에는 출력용 DB 경로와 명시적 정리 방법을 제공한다.

## 6. 실습 C · 소비자를 더 띄웠는데 왜 한 명이 쉴까?

### 6.1 그룹 할당을 숫자로 보기

파티션 3개, 같은 그룹에 소비자 4개를 둔다. 이 절은 일반 소비자 그룹에서 `subscribe`를 사용한다. 실습 B의 `assign`은 수동으로 읽을 파티션을 정했다. 여기서는 그룹이 안정된 후 실제 구성원이 가진 파티션 목록을 Admin API로 조회한다. 메시지가 없는 토픽에서도 할당은 관찰할 수 있다.

파일명은 `GroupProbe.java`다. 운영 중인 애플리케이션의 소비자 수를 바꾸지 않고 각 실행마다 새 그룹을 쓴다.

```java
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.time.Duration;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.StringDeserializer;

public class GroupProbe {
    static final String TOPIC = "lab06-group";

    static List<Integer> stable(Admin admin, String g, int n,
                                List<Future<?>> jobs) throws Exception {
        long started = System.nanoTime();
        while (System.nanoTime() - started < 65_000_000_000L) {
            for (var f : jobs) if (f.isDone()) f.get();
            try {
                var desc = admin.describeConsumerGroups(List.of(g)).all()
                        .get(5, TimeUnit.SECONDS).get(g);
                var members = desc.members();
                var counts = members.stream().map(m ->
                        m.assignment().topicPartitions().size()).sorted().toList();
                var all = members.stream().flatMap(m ->
                        m.assignment().topicPartitions().stream()).toList();
                if (members.size() == n && desc.groupState().toString().equalsIgnoreCase("stable")
                        && all.size() == 3 && new HashSet<>(all).size() == 3)
                    return counts;
            } catch (ExecutionException ex) {
                if (!(ex.getCause() instanceof
                        org.apache.kafka.common.errors.GroupIdNotFoundException)) throw ex;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("group did not stabilize");
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0], protocol = args[1];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+")) throw new IllegalArgumentException();
        String g = "lab06-" + protocol + "-" + UUID.randomUUID();
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("group.id", g);
        p.put("group.protocol", protocol);
        p.put("allow.auto.create.topics", "false");
        p.put("enable.auto.commit", "false");
        var jobs = new ArrayList<Future<?>>();
        var flags = new ArrayList<AtomicBoolean>();
        var pool = Executors.newFixedThreadPool(4);
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs))) {
            for (int i = 0; i < 4; i++) {
                var stop = new AtomicBoolean();
                flags.add(stop);
                jobs.add(pool.submit(() -> {
                    try (var c = new KafkaConsumer<String,String>(p,
                            new StringDeserializer(), new StringDeserializer())) {
                        c.subscribe(List.of(TOPIC));
                        while (!stop.get()) c.poll(Duration.ofMillis(200));
                    }
                }));
            }
            var a = stable(admin, g, 4, jobs);
            flags.get(0).set(true);
            jobs.get(0).get(20, TimeUnit.SECONDS);
            var b = stable(admin, g, 3, jobs);
            System.out.println(protocol + " four=" + a + " three=" + b);
            if (!a.equals(List.of(0,1,1,1)) || !b.equals(List.of(1,1,1)))
                throw new AssertionError("check partition count and group");
        } finally {
            flags.forEach(x -> x.set(true));
            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) pool.shutdownNow();
            for (var f : jobs) f.get(5, TimeUnit.SECONDS);
        }
    }
}
```

```bash
create_topic_lab06 lab06-group 3
java -cp "$KAFKA_HOME/libs/*" GroupProbe.java "$BS" classic
java -cp "$KAFKA_HOME/libs/*" GroupProbe.java "$BS" consumer
```

기준 환경에서 두 경우 모두 다음을 확인했다.

```text
classic four=[0, 1, 1, 1] three=[1, 1, 1]
consumer four=[0, 1, 1, 1] three=[1, 1, 1]
```

배열은 각 구성원이 배정받은 **파티션 개수를 정렬한 값**이다. 0은 처리한 메시지 수가 아니다. 어떤 소비자가 쉬게 될지는 고정하지 않는다. 종료되는 첫 스레드가 비어 있던 멤버일 수도 있으므로 이 코드로 파티션 인계가 반드시 발생했다고 주장하지 않는다. 인계 실습에서는 실제 소유자를 찾아 종료하고 이전·이후 소유자 ID를 나란히 남긴다.

### 6.2 101번 작업만 끝나지 않았다면

파티션 0에서 순서대로 100, 101, 102, 103을 받았다. 처리 결과는 다음과 같다. 숫자는 실제로 반환된 레코드의 위치다.

| 순서 | 완료 알림 | 아직 완료되지 않은 레코드 | 이번에 저장 가능한 다음 위치 |
|---|---:|---|---:|
| 1 | 100 | 101, 102, 103 | 101 |
| 2 | 103 | 101, 102 | 101 |
| 3 | 102 | 101 | 101 |
| 4 | 101 | 없음 | 이 배치의 다음 위치가 104라면 104 |

세 번째 행에서 104를 저장하면 101을 건너뛸 수 있다. 101을 저장하고 종료하면 102와 103을 다시 처리할 수 있다. 두 결과에 필요한 보호 조치가 다르다. 다른 파티션은 독립해서 판단한다.

작업자가 `KafkaConsumer`를 공유하지 않도록 한다. poll을 소유한 스레드가 받은 순서, 작업별 완료, 현재 할당 세대를 추적하고 파티션별로 앞에서부터 완료된 구간만 저장한다. 전체 반환분이 모두 끝났으면 해당 배치의 `nextOffsets()`를 이용할 수 있다. 일부만 완료했다면 더 앞선 미완료 작업을 넘어가지 않는다. 이전 배치가 남아 있는 경우까지 테스트하라.

실제 반환 위치가 100과 103뿐이면 숫자 101과 102가 나타날 때까지 대기해선 안 된다. 할당을 잃은 이전 작업자의 완료 신호, 이미 시작한 DB 작업, 종료 시 대기 상한, 미완료 작업 재전달을 분리한다. 스레드 수와 함께 큐 길이·DB 풀·쓰기 충돌도 측정한다.

### 6.3 과제와 판정 기준

| ID | 실험 | 확인할 결과 |
|---|---|---|
| C01 | classic으로 4명에서 3명으로 줄인다. | 각 시점의 구성원 수와 세 파티션의 유일한 소유를 검증한다. |
| C02 | consumer 프로토콜로 반복한다. | 같은 할당 결과가 나와도 코디네이터·할당 전략·heartbeat·세션 설정이 어떻게 다른지 유효 설정으로 설명한다. |
| C03 | 한 파티션의 실제 소유자에게 미완료 작업을 남기고 인계한다. | 마지막 저장 위치, 새 소유자의 첫 입력, 이전 작업의 늦은 쓰기, 실제 지급 횟수를 대조한다. |
| C04 | 동일 바이트 키를 고정 파티션 수로 보낸 후 별도 토픽에서 3개를 6개로 늘린다. | 여러 키의 증설 전후 배치를 기록한다. 기존 레코드는 원래 위치에 남는다. 이후 같은 키의 경로가 달라질 수 있는 조건을 제시한다. |
| C05 | 지역 A에만 90%가 몰리는 합성 데이터를 보내고 지역 키와 대상별 키를 비교한다. | 파티션별 입력량·소비 지연·순서 요구를 함께 보여 준다. 대상이 바뀌면 순서 범위도 달라진다. |
| C06 | 101번 완료만 늦춘 뒤 소비자를 재시작한다. 숫자가 건너뛴 입력도 시험한다. | 101번을 건너뛰지 않고 재처리된 102·103의 중복 효과를 차단한다. 반환되지 않은 번호 때문에 멈추지 않는다. |

## 7. 실습 D · 출력 레코드와 입력 그룹의 위치를 한꺼번에 결정한다

### 7.1 세 가지 질문으로 시작한다

1. 첫 전송의 Future가 성공한 뒤 Kafka 트랜잭션을 중단했다. 출력 파티션에 어떤 흔적이 남는가?
2. 그 입력을 같은 그룹이 다시 읽을 때 시작할 위치와 지금 소비자의 메모리상 위치가 같은가?
3. 트랜잭션 안에서 별도 DB에도 썼다면 중단할 때 DB는 누가 되돌리는가?

출력은 `lab06-tx` 파티션 0, 입력은 A의 파티션 0에 있는 첫 레코드 하나다. 새 클러스터에서 그룹 `lab06-transform`과 `transactional.id=lab06-transform-slot0`을 이 실습에만 사용한다. 테스트를 다시 수행할 때는 격리한 새 환경을 만들거나 출력 토픽·그룹·트랜잭션 ID의 조합을 모두 새로 부여한다. 같은 ID를 사용하는 두 프로세스를 동시에 실행하지 않는다. 별도 펜싱 실험에서만 의도적으로 충돌시킨다.

### 7.2 중단 한 번과 성공 한 번

`TxProbe.java` 파일이다. 첫 입력을 읽고 저장 위치를 0으로 만든 뒤 두 경우를 시험한다. 첫 전송을 중단했다고 이미 읽은 소비자의 메모리 위치가 저절로 돌아간다고 가정하지 않는다. 여기서는 `seek`로 재독할 위치를 직접 설정한다.

```java
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

public class TxProbe {
    static final TopicPartition IN = new TopicPartition("lab06-returns", 0);
    static final TopicPartition OUT = new TopicPartition("lab06-tx", 0);

    static KafkaConsumer<String,String> reader(String bs, String group, String isolation) {
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("group.id", group);
        p.put("enable.auto.commit", "false");
        p.put("auto.offset.reset", "earliest");
        p.put("isolation.level", isolation);
        p.put("max.poll.records", "1");
        p.put("allow.auto.create.topics", "false");
        return new KafkaConsumer<>(p, new StringDeserializer(), new StringDeserializer());
    }

    static ConsumerRecords<String,String> readFirst(KafkaConsumer<String,String> c) {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 25_000_000_000L) {
            var batch = c.poll(Duration.ofMillis(400));
            if (batch.isEmpty()) continue;
            if (batch.count() != 1 || batch.iterator().next().offset() != 0)
                throw new AssertionError("input must start at zero");
            return batch;
        }
        throw new AssertionError("input timed out");
    }

    static void expectOffset(KafkaConsumer<String,String> c, long wanted) throws InterruptedException {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 15_000_000_000L) {
            var stored = c.committed(Set.of(IN)).get(IN);
            if (stored != null && stored.offset() == wanted) return;
            Thread.sleep(100);
        }
        throw new AssertionError("expected group offset " + wanted);
    }

    static List<String> visible(String bs, String level, long target) {
        try (var c = reader(bs, "lab06-view-" + UUID.randomUUID(), level)) {
            c.assign(List.of(OUT));
            c.seekToBeginning(List.of(OUT));
            var seen = new ArrayList<String>();
            long start = System.nanoTime();
            while (c.position(OUT) < target) {
                if (System.nanoTime() - start > 20_000_000_000L)
                    throw new AssertionError("output timed out");
                for (var r : c.poll(Duration.ofMillis(300))) seen.add(r.value());
            }
            return seen;
        }
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+")) throw new IllegalArgumentException();
        var props = new Properties();
        props.put("bootstrap.servers", bs);
        props.put("transactional.id", "lab06-transform-slot0");
        props.put("acks", "all");
        try (var p = new KafkaProducer<String,String>(props,
                    new StringSerializer(), new StringSerializer());
             var c = reader(bs, "lab06-transform", "read_committed")) {
            p.initTransactions();
            c.subscribe(List.of(IN.topic()));
            var first = readFirst(c);
            c.commitSync(Map.of(IN, new OffsetAndMetadata(0L)));
            for (String action : List.of("abort", "commit")) {
                var batch = first;
                if (action.equals("commit")) {
                    c.seek(IN, 0L);
                    batch = readFirst(c);
                }
                var r = batch.iterator().next();
                p.beginTransaction();
                p.send(new ProducerRecord<>(OUT.topic(), 0, r.key(),
                        action + "-" + r.value())).get(15, TimeUnit.SECONDS);
                p.sendOffsetsToTransaction(batch.nextOffsets(), c.groupMetadata());
                boolean commit = action.equals("commit");
                if (commit) p.commitTransaction();
                else p.abortTransaction();
                expectOffset(c, commit ? 1 : 0);
                System.out.println(action + " groupNext=" + (commit ? 1 : 0));
            }
        }
        long end;
        try (var c = reader(bs, "lab06-bounds", "read_uncommitted")) {
            end = c.endOffsets(List.of(OUT)).get(OUT);
        }
        var raw = visible(bs, "read_uncommitted", end);
        var committed = visible(bs, "read_committed", end);
        System.out.println("raw=" + raw + " committed=" + committed);
        if (!raw.equals(List.of("abort-E1,200", "commit-E1,200"))
                || !committed.equals(List.of("commit-E1,200")))
            throw new AssertionError("check fresh topics and groups");
    }
}
```

```bash
create_topic_lab06 lab06-tx 1
java -cp "$KAFKA_HOME/libs/*" TxProbe.java "$BS"
```

기준 실행 출력이다. 마지막 줄의 raw에는 문자열 값 두 개가 들어 있다. 각 값에도 쉼표가 있으므로 출력 문자만 나눠 개수를 세지 말고 코드의 리스트 비교를 보라.

```text
abort groupNext=0
commit groupNext=1
raw=[abort-E1,200, commit-E1,200] committed=[commit-E1,200]
```

| 관찰 지점 | 첫 시도 중단 후 | 두 번째 시도 성공 후 |
|---|---|---|
| 입력 그룹의 저장 위치 | 0 | 1 |
| read_uncommitted로 처음부터 본 데이터 값 | `abort-E1,200` | `abort-E1,200`과 `commit-E1,200` |
| read_committed로 처음부터 본 데이터 값 | 없음 | `commit-E1,200` |
| 외부 지급 DB에 대한 판단 | 이 실험에는 DB가 없다. | DB 지급 횟수는 B나 별도 통합 실험으로 확인해야 한다. |

위 코드는 두 번의 결정이 끝난 다음 두 수준으로 출력을 읽는다. 첫 시도 직후 열은 동작에 따라 예상한 중간 상태다. 중간 상태를 관찰하려면 첫 중단 직후 두 출력 조회를 추가한다. Kafka의 트랜잭션 제어 레코드는 일반 소비자에게 업무 값으로 돌아오지 않는다. 출력의 끝 위치를 업무 건수로 단정하지 마라.

입력과 출력이 같은 Kafka 클러스터인 예다. 입력 위치를 Kafka 트랜잭션에 포함했고, 최종 소비자는 커밋된 결과를 읽는다. 변환 함수 자체는 여러 번 실행될 수 있다. 다른 두 입력에 같은 업무 ID가 들어오는 경우에는 별도의 중복 처리가 필요하다.

### 7.3 과제와 판정 기준

| ID | 실험 | 확인할 결과 |
|---|---|---|
| D01 | 멱등 프로듀서에서 같은 키와 값을 애플리케이션이 두 번 send한다. | 정상 응답 두 개와 별도 오프셋을 확인한다. 클라이언트 내부의 같은 전송 재시도와 구분한다. |
| D02 | 전송 응답과 위치 등록을 확인한 뒤 abort한다. | 그룹 다음 위치 0, 첫 출력의 격리 수준별 가시성을 확인한다. |
| D03 | 같은 입력을 다시 읽고 commit한다. | 그룹 다음 위치 1과 커밋된 출력 한 건을 확인한다. |
| D04 | 별도 실험에서 트랜잭션을 잠시 열어 둔 뒤 같은 파티션 뒤에 비트랜잭션 데이터를 쓴다. | 앞선 트랜잭션의 결과가 결정될 때까지 뒤의 레코드가 어느 격리 수준에서 보이는지 관찰한다. 중단·성공 후의 위치와 실제 값을 구분한다. |
| D05 | 격리한 ID로 두 번째 프로듀서를 초기화한 뒤 이전 프로듀서로 작업한다. | 이전 인스턴스가 더 진행할 수 없는 오류와 종료 절차를 확인한다. 오류에 따라 중단·재시도·폐기 여부를 나눈다. |
| D06 | Kafka 트랜잭션 확정 전에 별도 DB 연결로 지급을 커밋하고 Kafka 트랜잭션만 중단한다. | 외부 지급은 남는다. 재독 시 B의 고유 제약으로 한 번만 지급되는지 확인한다. |

### 7.4 실서비스 코드로 확장할 때

- 전송 실패, 재시도 가능한 일시 오류, 중단 후 다시 시도할 수 있는 트랜잭션 오류, 프로듀서를 폐기할 오류, 커밋 결과를 모르는 타임아웃을 구분한다. 모든 예외에 똑같이 abort를 호출해 해결하는 예제를 쓰지 않는다.
- 브로커와 클라이언트의 트랜잭션 제한 시간, 한 배치 처리 시간, 그룹 인계, 애플리케이션 종료를 같은 시간표로 그린다. 커밋 도중 응답이 끊겼을 때의 처리 절차는 해당 버전 API 문서로 검증한다.
- 재시작 사이에서 같은 작업 단위를 어떻게 식별할지 정한다. 동시에 살아 있는 인스턴스에 같은 트랜잭션 ID가 잘못 배정되는 문제도 시험한다.
- 외부 결제·웹훅·잠금장치처럼 결과가 불분명한 동작에는 상대 서비스의 멱등 키, 조회·대사, 보상 가능 여부, 자동 재시도 중지 조건을 별도로 정한다.

## 8. 실습 E · Spring 코드의 어느 지점에서 성공을 확인할까?

### 8.1 프레임워크 안쪽부터 본다

먼저 독립 실행 코드로 `KafkaTemplate`의 발행, 실제 리스너의 수신, 그룹의 위치 저장을 분리한다. 이어서 같은 동작을 Spring Boot의 `@KafkaListener`로 바꾸고 자동으로 생성된 빈과 사용자가 지정한 값을 나란히 보여라. 마지막에만 DB 트랜잭션과 오류 처리기를 추가한다.

파일은 `SpringProbe.java`다. 입력이 하나뿐인 전용 토픽을 사용한다. 위치 저장을 확인하기 전에 리스너를 끄거나 고정된 수 초만 기다렸다가 성공이라고 처리하지 않는다.

```java
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;

public class SpringProbe {
    public static void main(String[] args) throws Exception {
        String bs = args[0];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+")) throw new IllegalArgumentException();
        String topic = "lab06-spring";
        String group = "lab06-spring-" + UUID.randomUUID();
        var producer = new DefaultKafkaProducerFactory<String,String>(
                Map.of("bootstrap.servers", bs, "acks", "all",
                       "key.serializer", StringSerializer.class,
                       "value.serializer", StringSerializer.class));
        var consumer = new DefaultKafkaConsumerFactory<String,String>(
                Map.of("bootstrap.servers", bs, "group.id", group,
                       "enable.auto.commit", false, "auto.offset.reset", "earliest",
                       "key.deserializer", StringDeserializer.class,
                       "value.deserializer", StringDeserializer.class));
        var received = new CompletableFuture<String>();
        var props = new ContainerProperties(topic);
        props.setAckMode(ContainerProperties.AckMode.RECORD);
        props.setMessageListener((MessageListener<String,String>) r ->
                received.complete(r.key() + "|" + r.value()));
        var listener = new KafkaMessageListenerContainer<>(consumer, props);
        var template = new KafkaTemplate<>(producer);
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs))) {
            listener.start();
            var sent = template.send(topic, 0, "A:R1", "E1,200").get(20, TimeUnit.SECONDS);
            String seen = received.get(35, TimeUnit.SECONDS);
            if (!"A:R1|E1,200".equals(seen) || sent.getRecordMetadata().offset() != 0)
                throw new AssertionError("use an empty single-partition topic");
            var tp = new TopicPartition(topic, 0);
            long start = System.nanoTime();
            while (System.nanoTime() - start < Duration.ofSeconds(15).toNanos()) {
                var offsets = admin.listConsumerGroupOffsets(group)
                        .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS);
                var stored = offsets.get(tp);
                if (stored != null && stored.offset() == 1) {
                    System.out.println("sent=0 received=" + seen + " committed=1");
                    return;
                }
                Thread.sleep(100);
            }
            throw new AssertionError("group commit not observed");
        } finally {
            listener.stop();
            template.destroy();
            producer.destroy();
        }
    }
}
```

### 8.2 실행 경로 중 하나를 택한다

A 이후 같은 셸에서 빈 토픽을 딱 한 번 만든다.

```bash
create_topic_lab06 lab06-spring 1
```

**경로 1. 배포본과 JAR로 실행한다.** 사전 검증에서 사용한 방식이다. Maven Central의 해당 아티팩트를 별도 `spring-libs`에 준비한다. 이 예제에 필요한 라이브러리만 모으고 버전이 다른 Spring 모듈을 섞지 않는다. Kafka 클라이언트는 A의 배포본을 사용한다.

| 그룹 | 아티팩트 | 버전 |
|---|---|---|
| org.springframework.kafka | spring-kafka | 4.1.3 |
| org.springframework | spring-core, spring-beans, spring-expression, spring-context, spring-aop, spring-messaging, spring-tx | 7.0.11 |
| io.micrometer | micrometer-commons, micrometer-observation | 1.17.3 |
| org.jspecify | jspecify | 1.0.1 |
| commons-logging | commons-logging | 1.3.6 |

```bash
java -cp "$PWD/spring-libs/*:$KAFKA_HOME/libs/*" SpringProbe.java "$BS"
```

**경로 2. 독립적인 Gradle 프로젝트로 실행한다.** 교재에는 이 경로를 초보자가 따라 할 수 있게 필요한 파일과 Wrapper를 포함해 검증한다. `spring-probe/settings.gradle.kts`에 `rootProject.name = "spring-probe"`를 두고, `spring-probe/src/main/java/SpringProbe.java`에 위 소스를 넣는다. Java 21과 호환되는 Wrapper를 준비하고 다음을 `spring-probe/build.gradle.kts`에 둔다.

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
    implementation("org.springframework.kafka:spring-kafka")
    runtimeOnly("org.slf4j:slf4j-simple")
}

application {
    mainClass.set("SpringProbe")
}
```

```bash
(
  cd spring-probe
  ./gradlew dependencyInsight --dependency kafka-clients --configuration runtimeClasspath
  ./gradlew dependencyInsight --dependency spring-kafka --configuration runtimeClasspath
  ./gradlew run --args="$BS"
)
```

위 코드는 Boot BOM으로 버전을 관리한다. Boot 애플리케이션을 시작하는 코드는 28장에 별도로 제공한다. 토픽 첫 기록의 오프셋이 0임을 검사하므로 두 경로를 모두 확인하려면 서로 다른 새 실습 환경을 사용한다.

```text
sent=0 received=A:R1|E1,200 committed=1
```

이 결과는 발행한 오프셋, 실제 받은 내용, 브로커에서 다시 조회한 그룹의 다음 위치다. 수신 콜백을 완료하는 시점에는 DB 원장을 쓰지 않았다. 리스너가 다른 스레드에 일을 넘긴 직후 반환한다면 업무가 끝나기 전에 위치가 저장될 수 있다. 잘못된 변형과 올바른 변형을 같은 장애로 비교하라.

### 8.3 재시도와 격리를 업무별로 설계한다

| 실패 | 첫 판단 | 조치와 검증 |
|---|---|---|
| DB 일시 장애 | 같은 지급을 다시 시도해도 되는가? | 정해진 대기와 시도 횟수 내에서 재시도한다. 총 대기 시간과 poll 제약을 계산한다. |
| 외부 호출의 응답 유실 | 상대가 이미 처리했을 수 있는가? | 요청 키로 처리 결과를 조회한다. 결과가 불명확한 작업을 일괄 재발송하지 않는다. |
| 역직렬화 오류 | 리스너에 도달했는가? | 원본 바이트와 오류 유형을 보관할 경로를 정한다. 민감한 값과 불필요한 예외 헤더를 제거한다. |
| 같은 사건 ID에 다른 금액 | 기술 재시도로 해결 가능한가? | 자동 지급을 멈추고 최초 기록을 보호한다. 누구의 어떤 승인으로 정정할지 기록한다. |
| 격리 토픽 전송 실패 | 재처리 가능한 사본이 남았는가? | 선택한 오류 처리기가 실제 전송 실패를 감지하고 원본 위치를 건너뛰지 않는지 검사한다. |
| 격리 성공 후 위치 저장 실패 | 같은 사건이 격리 토픽에 여러 번 생길 수 있는가? | 원본 식별과 격리 시도 이력을 남기고 재투입 시 지급 고유 제약을 재사용한다. |

격리 토픽은 처리할 수 없는 레코드를 조사하고 복구하기 위해 따로 보관하는 곳이다. Dead Letter Topic을 처음 한 번 풀어 쓰고 이후 DLT로 쓴다. 격리 성공을 정상 지급 성공으로 세지 않는다.

`DefaultErrorHandler`, `DeadLetterPublishingRecoverer`, `DefaultAfterRollbackProcessor`, `@RetryableTopic`을 한꺼번에 붙이지 않는다. 비트랜잭션·컨테이너 트랜잭션, 단건·배치, 블로킹·별도 재시도 토픽별로 적용 가능한 기능과 함께 사용할 수 없는 조합을 버전 문서로 확인한다. 오류 처리기가 예외를 삼킨 경우와 다시 던진 경우에 롤백·위치 저장이 어떻게 바뀌는지 재현한다. 재시도 토픽을 거치며 같은 키의 다음 사건이 먼저 처리될 수 있음을 다룬다.

### 8.4 과제와 판정 기준

| ID | 실험 | 확인할 결과 |
|---|---|---|
| E01 | 독립 컨테이너에서 한 건을 보내고 읽는다. | 전송 위치 0, 수신 본문 일치, 그룹 위치 1을 각각 단언한다. |
| E02 | Boot 리스너에서 3건 중 두 번째 처리만 실패시킨다. | RECORD와 BATCH 각각의 실제 위치, 재전달 범위, 예외 처리기와 DB 결과를 기록한다. |
| E03 | 비동기 업무를 넘긴 뒤 반환한 예와 완료를 추적하는 예를 비교한다. | 업무 완료 전 종료해 생기는 손실 또는 중복과 수정 후 결과를 보인다. |
| E04 | 첫 두 시도에만 일시 오류를 발생시켜 세 번째에 복구시킨다. | 최초 시도와 재시도 횟수, 총 소요, 뒤 레코드의 처리 순서와 최종 지급 수를 남긴다. |
| E05 | 깨진 값, 영구 충돌, DLT 발행 실패를 따로 재현한다. | 리스너 호출 여부, 격리 사본, 위치 저장, 복구 가능성을 각각 판정한다. |
| E06 | 같은 격리 레코드를 두 차례 재투입한다. | 원인이 해결된 뒤 정상 지급은 한 번만 허용한다. 원본·수정·재투입의 이력과 미해결 건수를 대사한다. |

실제 사용자 정보는 입력하지 않는다. DLT 재투입 도구는 대상 범위·예상 건수·중복 여부를 먼저 미리 보여 주고, 소량 검증 후 처리 속도와 중지 조건을 적용한다. 같은 DLT로 무한 순환할 경로를 차단한다.

## 9. 실습 F · 이벤트 세 건이 반납 세 건을 뜻할까?

### 9.1 첫 집계부터 틀리게 만들어 본다

A의 원장 입력과 구분해 새 데이터 세 건을 메모리에서 만든다. A 지역의 R1은 사건이 두 개이고 B 지역의 R1은 사건이 하나다. 이 절에서 세 사건은 모두 형식상 유효하다. 서로 다른 지역의 같은 번호를 합쳐서는 안 된다.

`StreamsProbe.java`는 실제 브로커 없이 `TopologyTestDriver`에서 위상 구조와 집계 저장소를 검증한다. 설정의 `127.0.0.1:1`은 이 테스트에서 실제 연결에 쓰이지 않는다.

```java
import java.util.*;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

public class StreamsProbe {
    public static void main(String[] args) {
        var builder = new StreamsBuilder();
        builder.stream("returns", Consumed.with(Serdes.String(), Serdes.String()))
                .groupByKey()
                .count(Materialized.as("by-ride"));
        var cfg = new Properties();
        cfg.put("application.id", "lab06-count");
        cfg.put("bootstrap.servers", "127.0.0.1:1");
        cfg.put("default.key.serde", Serdes.StringSerde.class.getName());
        cfg.put("default.value.serde", Serdes.StringSerde.class.getName());
        try (var test = new TopologyTestDriver(builder.build(), cfg)) {
            var input = test.createInputTopic("returns",
                    new StringSerializer(), new StringSerializer());
            input.pipeInput("A:R1", "E1");
            input.pipeInput("A:R1", "E2");
            input.pipeInput("B:R1", "E3");
            var store = test.<String,Long>getTimestampedKeyValueStore("by-ride");
            if (!Long.valueOf(2L).equals(store.get("A:R1").value())
                    || !Long.valueOf(1L).equals(store.get("B:R1").value()))
                throw new AssertionError();
            System.out.println("records A:R1=2 B:R1=1");
        }
    }
}
```

```bash
test -r "$KAFKA_HOME/libs/kafka-streams-test-utils-4.2.2.jar"
java -cp "$KAFKA_HOME/libs/*" StreamsProbe.java
```

```text
records A:R1=2 B:R1=1
```

이 집계는 **입력 레코드 수**로는 맞다. 지역별 실제 반납 횟수를 묻는다면 A와 B가 각각 한 번이다. E1과 E2는 사건 ID가 달라서 사건 ID만 기준으로 제거해도 A의 반납이 두 번으로 남는다.

이어지는 구현에서 `(tenantId, rideId)`의 최초 정상 반납을 판단하고, 취소·정정 포함 여부를 명시해 새 집계를 만든다. 지급 집계는 `rewardRule`까지 포함한 원장을 기준으로 다시 비교한다. 메모리에 무한히 키를 쌓는 방식의 한계, 상태 보존 기간을 지난 재전달과 원장 재구축을 다룬다. 드라이버가 파티션 재할당이나 실제 네트워크·브로커 장애를 검증하지 않는다는 점을 밝힌다.

### 9.2 사건 계약과 원본의 관계

실제 교재에서는 고정 문자열을 아래처럼 확장한다. 가상의 예시 시각이다. `bikeVersion`은 자전거 상태 버전이며 `schemaVersion`은 메시지 형식 버전이다.

```json
{
  "eventId": "E1",
  "eventType": "RideReturned",
  "schemaVersion": 1,
  "tenantId": "A",
  "rideId": "R1",
  "bikeId": "B17",
  "bikeVersion": 9,
  "occurredAt": "2026-12-01T10:00:00+09:00",
  "correlationId": "demo-return-1"
}
```

이 사건은 반납 사실만 전달한다. 초기 두 필드 예제에서 입력한 200점은 중복과 충돌을 위한 실습값이다. 종합 프로젝트에서는 지급 서비스가 신뢰하는 반납 내역과 선택한 정책 버전으로 수익자와 금액을 결정한다. 필요한 최소 정보, 정책의 기준 시점, 재처리 시 동일한 결과를 얻는 방법을 정하라. 이미 결정된 지급 결과를 전달하는 사건은 계약을 따로 정의한다.

원본 서비스의 DB 커밋과 Kafka 발행이 따로 성공할 수 있다는 사실을 다음 흐름으로 설명한다. 그림은 한 번의 반납을 다루며 세 소비자의 성공 여부가 서로 다를 수 있다.

```mermaid
flowchart TD
    A["반납 요청"] --> B["반납과 Outbox를 한 DB 트랜잭션으로 저장"]
    B --> C{"커밋 성공?"}
    C -->|아니요| D["원본과 발행할 사건 모두 취소"]
    C -->|예| E["중계기가 저장된 사건 발행"]
    E --> F{"브로커 응답 확인?"}
    F -->|불명| G["같은 사건 ID로 재시도"]
    G --> E
    F -->|확인| H["발행 진행 상태 기록"]
    E -->|저장된 사건| I["Kafka 반납 토픽"]
    I --> J["보상 원장"]
    I --> K["통계 집계"]
    I --> L["알림 이력"]
```

발행 응답과 소비 시작 순서를 고정하지 않는다. 응답을 잃었더라도 실제 레코드는 이미 저장됐을 수 있다. 중계기의 발행 완료 기록은 보상·통계·알림의 완료가 아니다. 위 그림의 진행 상태는 폴링 방식에 해당한다. CDC 방식은 DB 변경 로그와 커넥터의 체크포인트로 별도 그림을 그린다.

### 9.3 설계 판단이 갈리는 세 지점

1. **상태와 증감.** 자전거 상태가 버전 10이고 전체 스냅샷 8이 늦게 오면 최신 상태를 보호한다. 증감형 원장에서는 10을 보았다는 사실만으로 9의 미적용 증감을 버리면 합계가 달라질 수 있다. 누락 탐지, 원본 대사와 재구성을 설계한다.
2. **발생 시각과 집계일.** 23시 59분 58초에 반납하고 다음 날 00시 00분 06초에 도착한 사건을 사용한다. 지역 시간대, 집계 마감, 늦은 데이터, 정정 방식을 정한다. Kafka Streams의 window와 grace를 설명할 때 벽시계만으로 창이 닫힌다고 쓰지 않는다.
3. **형식과 의미.** 선택 필드를 추가하는 일, 필수 필드를 없애는 일, 금액의 단위를 바꾸는 일을 비교한다. 스키마 검사에 통과해도 지급 단위가 달라질 수 있다. 호환성 방향은 어떤 작성자가 쓴 데이터를 어떤 독자가 읽는지 문장으로 해석한다. 특정 레지스트리 제품의 정책을 Kafka 전체의 속성처럼 설명하지 않는다.

### 9.4 과제와 판정 기준

| ID | 실험 | 확인할 결과 |
|---|---|---|
| F01 | 위 드라이버에서 단순 집계 후 실제 반납 기준으로 고친다. | 처음 A=2, B=1이다. 고친 집계는 A=1, B=1이다. |
| F02 | 상태 10 뒤에 8을 넣고 증감 데이터의 중간 한 건을 누락한다. | 지도 상태가 뒤로 가지 않는다. 누락된 증감은 찾아내고 원장과 맞춘다. |
| F03 | 키별 값, 문자열 "null", 실제 null 값을 차례로 넣는다. | 입력 타입과 연산에 따른 KTable·KStream의 처리 차이, 저장소 삭제와 브로커의 물리 정리 시점 차이를 보인다. |
| F04 | 발생일·도착일이 다르고 허용 지연 안팎에 있는 사건을 넣는다. | 테스트 입력의 이벤트 시각과 stream time 진척을 조절하고 정정 전후 합계를 기록한다. |
| F05 | v1·v2 작성자와 v1·v2 독자를 조합한다. | 네 조합의 읽기 성공, 기본값, 값 손실, 업무 의미, 롤백 가능성을 별도 판정한다. |
| F06 | 반납 저장 직후와 중계기 발행 직후에 각각 중단한다. 폴링과 실제 CDC 경로를 분리한다. | 누락 여부, 같은 사건의 재발행 수, 커넥터 재개 위치와 지급 수를 대조한다. 대체 구현을 쓰면 실제 CDC와 구분한다. |

### 9.5 단일 브로커 실습을 마친다

A~F의 필요한 출력과 실패 원인을 저장하고 전용 Bash 프로세스를 종료한다. 4.2절의 EXIT 처리기가 이번에 시작한 자식 프로세스만 종료하며 임시 디렉터리 경로를 출력한다. 종료 여부와 경로를 확인하고 해당 실행이 만든 데이터만 정리한다. 자동화한 실습은 수집할 증거를 먼저 복사하고 자신이 소유한 임시 디렉터리를 종료 시 정리한다. 원본 배포본과 사용자의 다른 디렉터리를 함께 정리하지 않는다.

## 10. 실습 G · 브로커 한 대를 종료했을 때의 서로 다른 결과

### 10.1 설정 하나만 바꾼다

별도의 임시 클러스터를 만든다. 한 호스트의 KRaft 통합 프로세스 3개가 각자 브로커와 컨트롤러를 함께 담당한다. 토픽 2개는 각각 파티션 1개, 복제 계수 3, 동일한 복제본 배정과 `acks=all`을 사용한다. 파티션 0의 `min.insync.replicas`만 2와 3으로 다르게 둔다.

**먼저 답할 질문**은 “둘 다 all로 보냈는데 한쪽만 실패할 수 있을까?”다. 동기화된 복제본 집합을 ISR이라고 부른다. `acks=all`은 그 집합을 기준으로 응답을 기다리며, 쓰기에 필요한 최소 ISR 설정도 만족해야 한다. 최소치가 2여도 ISR에 3개가 남아 있을 때 무조건 먼저 응답한 2개만 기다린다고 설명하면 틀린다. 컨트롤러 다수결과 해당 데이터 파티션의 조건은 별개다.

| 시점 | 관찰한 ISR 수 | lab06-ha, 최소 2 | lab06-strict, 최소 3 |
|---|---:|---|---|
| 초기 쓰기 | 3 | 성공, 오프셋 0 | 성공, 오프셋 0 |
| 1번 프로세스 종료 후 리더와 ISR 안정 | 2 | 성공, 오프셋 1 | NotEnoughReplicasException |
| 1번 복구 후 재전송 직전 | 3 | 끝 위치 2 | 끝 위치 1 |
| 복구 후 추가 쓰기 | 3 | 성공, 오프셋 2 | 성공, 오프셋 1 |

이 표는 처음부터 ISR이 부족한 상태에서 전송한 결과다. 응답이 끊긴 상황이나 이미 추가된 뒤 복제 조건이 달라진 상황의 결과까지 이 표로 단정하지 않는다. 장애 중 조회 요청이 시간 초과되면 해당 시점의 끝 위치를 추측하지 않는다. 복구 후 추가 전송 **전**의 끝 위치를 실제로 다시 확인한다.

### 10.2 운영 실습 과제

| ID | 실험 | 확인할 결과 |
|---|---|---|
| G01 | 동일한 클러스터 ID와 서로 다른 노드 ID로 세 프로세스를 준비한다. | 메타데이터 투표자, 각 토픽의 리더·복제본·ISR·최소치와 초기 쓰기 결과를 분리해 기록한다. |
| G02 | 1번 프로세스만 내리고 두 파티션의 ISR이 2가 될 때까지 기다린다. | 같은 acks 조건에서 한쪽만 성공한다. 리더 재선출 중의 임시 오류와 조건 미달을 구분한다. |
| G03 | 1번 프로세스를 원래 데이터로 재기동한다. | 두 ISR이 3으로 돌아와야 한다. 추가 쓰기 전후 끝 위치와 실제 값 목록을 점검한다. |
| G04 | 합성 부하를 주고 소비 속도를 줄였다가 복원한다. | 파티션별 지연, 유입률·완료율, 누적분 해소 시간, DB 풀 대기, DLT와 미지급 건수의 관계를 확인한다. |
| G05 | 격리된 연습 환경에서 보상·통계 서비스별 최소 권한을 적용한다. | 허용한 토픽·그룹 접근만 성공한다. 같은 토픽 안에서 tenant 키 하나로 독자 권한을 분리할 수 없다는 점과 대안을 보인다. |
| G06 | 별도 대상 환경에서 복구 또는 재구축을 연습한다. | 목표·실제 복구 시간과 데이터 공백, 두 환경의 업무 키 대사, 중복 지급 0건, 원래 환경으로 복귀할 조건을 기록한다. |

### 10.3 숫자로 판단하는 세 가지 연습

다음 수치는 계산 연습용 가정이다. 실측으로 표시하지 않는다.

1. **지연을 따라잡는 시간.** 실제 미완료 업무 12,000건에 초당 180건이 들어오고 초당 240건을 끝낸다면 순감소는 초당 60건이다. 같은 속도가 유지되면 200초가 걸린다. 들어오는 양이 완료량 이상이면 이 가정으로는 따라잡지 못한다. 오프셋 차이를 그대로 정확한 업무 건수로 바꿀 수 있는 조건을 따져라.
2. **디스크부터 계산하기.** 초당 1,000건에 평균 500바이트, 7일 보존이라면 하루 43.2GB, 7일 302.4GB, 복제 계수 3으로 단순 합산하면 907.2GB다. 십진 단위로 계산한 원본 값 기준이다. 실제 압축률, 키와 헤더, 배치, 인덱스, 세그먼트 교체, 재복제·재할당 여유, 내부 토픽을 따로 더하거나 보정한다.
3. **소비자 확장의 비용.** 파티션 6개인 토픽을 한 일반 그룹이 읽고 Pod당 소비자 2개, DB 풀 상한 10개라고 둔다. Pod를 3개에서 6개로 늘리면 소비자 인스턴스는 6개에서 12개가 된다. 그 토픽에서 파티션을 가진 구성원은 최대 6개다. Pod당 풀 하나라면 설정상 총 연결 상한은 30개에서 60개로 바뀐다. 현재 열린 연결 수·처리량은 직접 관찰한다.

실습에서는 처리량·지연 p50/p95/p99, 브로커 요청 지연, 재시도, 파티션별 지연, ISR 이탈과 복구, 디스크, 처리 대기·오류, 가장 오래된 미완료 시간, DLT 적체와 지급 누락을 함께 수집한다. 각 지표의 단위, 측정 위치와 버전을 명시한다. 큰 지역 하나에 유입을 집중한 경우와 균등한 경우를 같은 조건에서 비교한다.

장애 대응서는 증상, 초기 가설 두 가지 이상, 읽기 전용 확인 순서, 임시 완화, 중단 기준, 복구와 업무 대사의 순서로 작성한다. 권한을 늘리거나 위치를 일괄 이동해 장애 지표를 낮추는 조치를 기본 답으로 두지 않는다.

### 10.4 세 프로세스 실험의 실행 코드

이 코드는 G01~G03의 쓰기 결과와 위치를 확인하는 기준 구현이다. 컨트롤러 투표자 조회와 레코드 전체 값 비교는 교재 실습에서 추가하라. 실제 물리 장비, 가용 영역 장애, 네트워크 분할, 장기 성능은 이 실험의 검증 범위에 들어가지 않는다.

두 파일을 같은 폴더에 둔다. Java 21과 Python 3, A와 동일한 배포본을 사용한다. 아래 코드는 실패를 곧바로 관찰하려고 두 토픽에 공통으로 `retries=0`, `enable.idempotence=false`를 쓴다. 실서비스 권장 설정으로 소개하지 않는다. 운영용 재시도 정책으로 재실험하면 최종 예외나 완료 시점이 달라질 수 있다.

**ReplicaProbe.java**

```java
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.NotEnoughReplicasException;
import org.apache.kafka.common.serialization.StringSerializer;

public class ReplicaProbe {
    static final List<String> NAMES = List.of("lab06-ha", "lab06-strict");

    static void ready(Admin admin, int n, String stage) throws Exception {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 65_000_000_000L) {
            try {
                var map = admin.describeTopics(NAMES).allTopicNames().get(6, TimeUnit.SECONDS);
                var seen = NAMES.stream().map(t -> map.get(t).partitions().get(0)).toList();
                if (seen.stream().allMatch(x -> x.isr().size() == n && x.leader() != null &&
                        x.leader().id() > 0 && (n == 3 || x.leader().id() != 1))) {
                    System.out.println(stage + " ISR=" + n + " leaders=" +
                            seen.stream().map(x -> x.leader().id()).toList());
                    return;
                }
            } catch (ExecutionException | TimeoutException transientError) {
                System.err.println(transientError);
            }
            Thread.sleep(300);
        }
        throw new AssertionError("leader or ISR did not settle");
    }

    static long end(Admin admin, String name) throws Exception {
        var tp = new TopicPartition(name, 0);
        return admin.listOffsets(Map.of(tp, OffsetSpec.latest())).all()
                .get(15, TimeUnit.SECONDS).get(tp).offset();
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0], stage = args[1], id = args[2];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+(,127[.]0[.]0[.]1:[0-9]+){2}"))
            throw new IllegalArgumentException("local lab only");
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("acks", "all");
        p.put("retries", "0");
        p.put("enable.idempotence", "false");
        p.put("request.timeout.ms", "4500");
        p.put("delivery.timeout.ms", "7000");
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs));
             var producer = new KafkaProducer<String,String>(p,
                     new StringSerializer(), new StringSerializer())) {
            if (!id.equals(admin.describeCluster().clusterId().get(50, TimeUnit.SECONDS)))
                throw new AssertionError("check cluster identity");
            if (stage.equals("before")) {
                var specs = new ArrayList<NewTopic>();
                for (int i = 0; i < 2; i++) {
                    specs.add(new NewTopic(NAMES.get(i), Map.of(0, List.of(1, 2, 3)))
                            .configs(Map.of("min.insync.replicas", Integer.toString(2 + i))));
                }
                admin.createTopics(specs).all().get(40, TimeUnit.SECONDS);
            }
            boolean during = stage.equals("during");
            ready(admin, during ? 2 : 3, stage);
            for (String topic : NAMES) {
                boolean strict = topic.equals(NAMES.get(1));
                boolean shouldFail = during && strict;
                long expected = switch (stage) {
                    case "before" -> 0L;
                    case "during" -> 1L;
                    case "after" -> strict ? 1L : 2L;
                    default -> throw new IllegalArgumentException(stage);
                };
                if (!shouldFail && end(admin, topic) != expected)
                    throw new AssertionError("unexpected initial end for " + topic);
                try {
                    var result = producer.send(new ProducerRecord<>(topic, 0, "A:R1", stage))
                            .get(15, TimeUnit.SECONDS);
                    if (shouldFail || result.offset() != expected)
                        throw new AssertionError("unexpected write result");
                    System.out.println(topic + " ack offset=" + result.offset());
                } catch (ExecutionException ex) {
                    if (!shouldFail || !(ex.getCause() instanceof NotEnoughReplicasException))
                        throw ex;
                    System.out.println(topic + " NotEnoughReplicasException");
                }
                if (!shouldFail && end(admin, topic) != expected + 1)
                    throw new AssertionError("unexpected final end for " + topic);
            }
        }
    }
}
```

**replicas.py**

실행마다 새 임시 디렉터리와 ID를 만든다. 초기 포맷은 세 노드에 동일한 `--initial-controllers` 목록을 전달한다. 세 개의 독립 클러스터가 생기지 않도록 한다. 재기동 때는 같은 디렉터리와 설정을 그대로 사용한다. 실습 종료 시 이 프로그램이 만든 자식 프로세스와 임시 데이터만 정리한다.

```python
import base64
import contextlib
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
import uuid

home = Path(os.environ["KAFKA_HOME"]).resolve()
binary = home / "bin"
probe = Path(__file__).resolve().with_name("ReplicaProbe.java")

def new_id():
    return base64.urlsafe_b64encode(uuid.uuid4().bytes).decode().rstrip("=")

def choose_ports():
    with contextlib.ExitStack() as stack:
        sockets = [stack.enter_context(socket.socket()) for _ in range(6)]
        for s in sockets:
            s.bind(("127.0.0.1", 0))
        return ["127.0.0.1:" + str(s.getsockname()[1]) for s in sockets]

def stop(p):
    if p.poll() is not None:
        return
    p.terminate()
    try:
        p.wait(timeout=25)
    except subprocess.TimeoutExpired:
        p.kill()
        p.wait(timeout=10)

with tempfile.TemporaryDirectory(prefix="lab06-g-") as tmp:
    root = Path(tmp)
    endpoints = choose_ports()
    bs = ",".join(endpoints[:3])
    ctrl = ",".join(endpoints[3:])
    cid = new_id()
    initial = ",".join(f"{i+1}@{endpoints[3+i]}:{new_id()}" for i in range(3))
    nodes = [root / f"node{i+1}" for i in range(3)]
    children = []
    env = dict(os.environ, KAFKA_HEAP_OPTS="-Xms96m -Xmx384m",
               KAFKA_OPTS="-XX:ActiveProcessorCount=3")

    def launch(d):
        with (d / "server.log").open("ab") as logs:
            p = subprocess.Popen(
                [binary / "kafka-server-start.sh", d / "node.properties"],
                stdout=logs, stderr=subprocess.STDOUT, env=dict(env, LOG_DIR=str(d / "log")))
        children.append(p)
        return p

    def check(stage):
        subprocess.run(["java", "-XX:ActiveProcessorCount=3",
                        "-Dlog4j2.configurationFile=" + str(home / "config/tools-log4j2.yaml"),
                        "-cp", str(home / "libs/*"), str(probe), bs, stage, cid],
                       env=env, check=True, timeout=155)

    try:
        for i, d in enumerate(nodes):
            d.mkdir()
            cfg = d / "node.properties"
            cfg.write_text(f"""process.roles=broker,controller
node.id={i+1}
controller.quorum.bootstrap.servers={ctrl}
listeners=PLAINTEXT://{endpoints[i]},CONTROLLER://{endpoints[i+3]}
advertised.listeners=PLAINTEXT://{endpoints[i]}
controller.listener.names=CONTROLLER
inter.broker.listener.name=PLAINTEXT
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
log.dirs={d}/data
auto.create.topics.enable=false
offsets.topic.replication.factor=3
offsets.topic.num.partitions=3
transaction.state.log.replication.factor=3
transaction.state.log.min.isr=2
transaction.state.log.num.partitions=3
share.coordinator.state.topic.replication.factor=3
share.coordinator.state.topic.min.isr=2
""", encoding="utf-8")
            subprocess.run([binary / "kafka-storage.sh", "format",
                            "--initial-controllers", initial, "-t", cid, "-c", cfg],
                           check=True, timeout=45, env=dict(env, LOG_DIR=str(d / "log")))
        for d in nodes:
            launch(d)
        for i, address in enumerate(endpoints[:3]):
            until = time.monotonic() + 55
            while True:
                if children[i].poll() is not None or time.monotonic() >= until:
                    raise RuntimeError("broker did not start")
                try:
                    with socket.create_connection(("127.0.0.1", int(address.split(":")[1])), 0.3):
                        break
                except OSError:
                    time.sleep(0.2)
        check("before")
        stop(children[0])
        check("during")
        launch(nodes[0])
        check("after")
    except Exception:
        for d in nodes:
            path = d / "server.log"
            if path.exists():
                print(path.read_text(errors="replace")[-1200:])
        raise
    finally:
        for p in children:
            if p.poll() is None:
                p.terminate()
        for p in children:
            stop(p)
```

두 파일과 압축을 푼 배포본 디렉터리가 있는 곳에서 다음 명령을 별도 셸로 실행한다.

```bash
KAFKA_HOME="$PWD/kafka_2.13-4.2.2" python3 replicas.py
```

처음, 중단 중, 복구 후의 ISR과 두 토픽의 승인 오프셋 또는 예외를 10.1절과 비교한다. 어느 노드가 다음 리더가 될지는 정답으로 고정하지 않는다. 리더가 바뀐 사실을 설명하려면 실제 이전·이후 리더 ID를 비교한다. 노드가 준비되지 않거나 예상하지 못한 오류가 발생하면 해당 단계는 실패로 기록하고 원인을 조사한다.

## 11. 원문 근거와 검증 기록

### 11.1 어디서 확인해야 하는가

각 장에서 변경될 수 있는 설정, 동작, 기본값, 호환성, 예외 처리를 설명할 때는 실제 적용 버전의 문서를 열어 확인한다. 중요한 주장 바로 옆에 해당 문서의 구체적인 절과 링크를 두고 확인일을 기록한다. 표 안의 링크는 조사 출발점이다. 제품 문서, 공개 명세, 라이브러리 문서, 설계 패턴, 이 교재에서 선택한 업무 규칙을 서로 구분한다.

| 주제 | 먼저 확인할 원문 |
|---|---|
| 처음 시작하기 | [개념 소개](https://kafka.apache.org/42/getting-started/introduction/) · [첫 실행](https://kafka.apache.org/42/getting-started/quickstart/) · [활용 사례](https://kafka.apache.org/42/getting-started/uses/) · [설계와 보장 범위](https://kafka.apache.org/42/design/design/) |
| 설정의 주체 | [브로커](https://kafka.apache.org/42/configuration/broker-configs/) · [토픽](https://kafka.apache.org/42/configuration/topic-configs/) · [프로듀서](https://kafka.apache.org/42/configuration/producer-configs/) · [소비자](https://kafka.apache.org/42/configuration/consumer-configs/) |
| Java API | [KafkaProducer](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/producer/KafkaProducer.html) · [KafkaConsumer](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html) · [Admin](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/admin/Admin.html) |
| 그룹 위치와 인계 | [ConsumerRecords](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/ConsumerRecords.html) · [OffsetAndMetadata](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/OffsetAndMetadata.html) · [재할당 콜백](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/ConsumerRebalanceListener.html) |
| 소비 분담 | [소비자 재조정 프로토콜](https://kafka.apache.org/42/operations/consumer-rebalance-protocol/) · [KafkaShareConsumer](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaShareConsumer.html) |
| 메타데이터와 복제 | [KRaft](https://kafka.apache.org/42/operations/kraft/) · [Eligible Leader Replicas](https://kafka.apache.org/42/operations/eligible-leader-replicas/) · [관리 작업](https://kafka.apache.org/42/operations/basic-kafka-operations/) |
| 버전 전환 | [호환성](https://kafka.apache.org/42/getting-started/compatibility/) · [업그레이드](https://kafka.apache.org/42/getting-started/upgrade/) · [ZooKeeper와 KRaft의 차이](https://kafka.apache.org/42/getting-started/zk2kraft/) |
| 3.8 계열과 비교 | [3.8 시작 방법](https://kafka.apache.org/38/getting-started/quickstart/) · [3.8 소비자 설정](https://kafka.apache.org/38/configuration/consumer-configs/) · [3.8 KRaft](https://kafka.apache.org/38/operations/kraft/) |
| Spring Boot와 전송 | [관리 의존성](https://docs.spring.io/spring-boot/4.1/appendix/dependency-versions/coordinates.html) · [Kafka 자동 구성](https://docs.spring.io/spring-boot/4.1/reference/messaging/kafka.html) · [발행 API](https://docs.spring.io/spring-kafka/reference/4.1/kafka/sending-messages.html) |
| Spring 수신 | [컨테이너](https://docs.spring.io/spring-kafka/reference/4.1/kafka/receiving-messages/message-listener-container.html) · [리스너 선언](https://docs.spring.io/spring-kafka/reference/4.1/kafka/receiving-messages/listener-annotation.html) · [리스너 종류](https://docs.spring.io/spring-kafka/reference/4.1/kafka/receiving-messages/message-listeners.html) · [순서가 다른 확인](https://docs.spring.io/spring-kafka/reference/4.1/kafka/receiving-messages/ooo-commits.html) |
| Spring 트랜잭션 | [트랜잭션 구성](https://docs.spring.io/spring-kafka/reference/4.1/kafka/transactions.html) · [Exactly Once Semantics](https://docs.spring.io/spring-kafka/reference/4.1/kafka/exactly-once.html) · [직렬화와 역직렬화](https://docs.spring.io/spring-kafka/reference/4.1/kafka/serdes.html) |
| 오류와 재시도 | [예외 처리](https://docs.spring.io/spring-kafka/reference/4.1/kafka/annotation-error-handling.html) · [비동기 재시도 토픽](https://docs.spring.io/spring-kafka/reference/4.1/retrytopic.html) · [재시도 토픽 동작](https://docs.spring.io/spring-kafka/reference/4.1/retrytopic/how-the-pattern-works.html) |
| 테스트와 관측 | [Spring Kafka 테스트](https://docs.spring.io/spring-kafka/reference/4.1/testing.html) · [Testcontainers의 Kafka 모듈](https://java.testcontainers.org/modules/kafka/) · [Micrometer](https://docs.spring.io/spring-kafka/reference/4.1/kafka/micrometer.html) |
| 저장과 Outbox | [SQLite UPSERT](https://www.sqlite.org/lang_upsert.html) · [Xerial JDBC](https://github.com/xerial/sqlite-jdbc) · [AWS의 Transactional Outbox 패턴](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) |
| 스키마 | [Apache Avro 명세](https://avro.apache.org/docs/1.12.0/specification/) · [Confluent Schema Registry 호환성](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html) |
| Streams 개념과 연산 | [기본 개념](https://kafka.apache.org/42/streams/core-concepts/) · [DSL](https://kafka.apache.org/42/streams/developer-guide/dsl-api/) · [KStream](https://kafka.apache.org/42/javadoc/org/apache/kafka/streams/kstream/KStream.html) · [Processor API](https://kafka.apache.org/42/streams/developer-guide/processor-api/) |
| Streams 상태와 테스트 | [아키텍처](https://kafka.apache.org/42/streams/architecture/) · [설정](https://kafka.apache.org/42/streams/developer-guide/config-streams/) · [테스트](https://kafka.apache.org/42/streams/developer-guide/testing/) · [TopologyTestDriver](https://kafka.apache.org/42/javadoc/org/apache/kafka/streams/TopologyTestDriver.html) |
| 외부 연동 | [Kafka Connect](https://kafka.apache.org/42/kafka-connect/user-guide/) · [Connect 운영](https://kafka.apache.org/42/kafka-connect/administration/) · [Streams의 상태 조회](https://kafka.apache.org/42/streams/developer-guide/interactive-queries/) |
| 관측과 복구 | [모니터링](https://kafka.apache.org/42/operations/monitoring/) · [하드웨어 및 OS](https://kafka.apache.org/42/operations/hardware-and-os/) · [클러스터 간 복제](https://kafka.apache.org/42/operations/geo-replication-cross-cluster-data-mirroring/) |
| 접속과 권한 | [TLS](https://kafka.apache.org/42/security/encryption-and-authentication-using-ssl/) · [SASL](https://kafka.apache.org/42/security/authentication-using-sasl/) · [ACL](https://kafka.apache.org/42/security/authorization-and-acls/) · [다중 테넌트](https://kafka.apache.org/42/operations/multi-tenancy/) |

- 문서에 표시된 버전과 설치된 버전을 대조하라. 4.2 계열 안내가 4.2.2의 모든 패치 차이를 담는다고 가정하지 않는다. 버전이 바뀌는 주소는 실제 확인한 버전과 날짜를 적는다.
- 브로커가 기본으로 택하는 값과 프레임워크가 대신 설정하는 값을 나눠 기록한다. `--help`, 실제 의존성 트리, 토픽 설정, 노출해도 안전한 클라이언트 유효 설정, 브로커 로그를 대조한다.
- KIP는 설계 배경을 읽는 자료다. 사용 가능 여부와 기본 활성화 여부는 배포 버전의 문서와 실제 환경에서 확인한다.
- 특정 CDC 도구를 쓰면 선택한 커넥터와 대상 DB 버전의 원문으로 초기 스냅샷, 변경 위치, 로그 보존, 중지·재개와 장애 시 처리 방식을 확인한다. 확인할 수 없으면 해당 부분에 근거가 부족하다고 표시한다.
- 실습에서 직접 관찰한 한 사례를 보편적인 성능이나 보장으로 확대하지 않는다. 운영 수치와 개인 프로젝트의 실제 설정은 제공된 근거가 있을 때만 언급한다.

### 11.2 이 지시서의 예제를 사전 확인한 범위

다음은 지시서를 준비하면서 확인한 범위다. 교재 집필자는 자신의 실행 환경에서 새로 검증한 내용을 별도 열에 적는다. 미실행 과제가 자동으로 통과 처리되지 않게 한다.

| 범위 | 확인한 결과 | 추가로 필요한 검증 |
|---|---|---|
| A · 로컬 단일 브로커 | 새 클러스터에서 세 건을 발행하고 두 번 읽었다. 끝 위치가 3이었다. | 두 독립 업무 그룹, 위치 초기화 조건, 다른 키 입력 비교 |
| B · Java와 SQLite | 새 소비자·DB 연결에서 1,000점, 1,400점, 1,200점과 안전한 경로의 수신 2건·지급 1건·충돌 1건을 단언했다. | 프로세스 강제 중단, 실제 다중 인스턴스와 서버형 DB 경합 |
| C · 소비자 그룹 | classic과 consumer에서 네 명, 세 명의 안정된 할당 분포를 확인했다. | 소유권 상실 중 이미 시작한 작업, 쏠림·증설·비동기 완료 |
| D · Kafka 트랜잭션 | 트랜잭션 중단 후 위치 0, 성공 후 1, 최종 두 격리 수준에서 보이는 값의 차이를 확인했다. | 열려 있는 트랜잭션, 펜싱, DB와 결합한 중단 및 재처리 |
| E · Spring Kafka | 실제 브로커와 라이브러리로 전송·수신·위치 1을 확인했다. | Gradle 빌드, Boot 자동 구성, 애너테이션, 오류 처리·재시도·DLT 경로 |
| F · Kafka Streams | TopologyTestDriver에서 단순 집계 A=2, B=1을 확인했다. | 중복 제거 후 집계, 실제 브로커 기반 복구, Connect·CDC, 계약 호환성 |
| G · 프로세스 3개 | 같은 호스트에서 1번 프로세스를 종료하고 복구했다. 두 토픽의 쓰기 응답과 복구 직후·추가 쓰기 후 위치를 확인했다. | 물리 장비·가용 영역 장애, 장기 부하, 권한 구성, 원격 재해 복구 |

### 11.3 완성 교재의 실험 기록 양식

```text
실습 ID / 연결한 장 / 실험 목적
날짜와 환경 / 서버·클라이언트·빌드 버전 / 프로세스와 스레드 수
시작 상태 / 토픽·파티션·그룹·초기 위치 / DB 초기값
고정한 조건 / 이번에 바꾼 조건 / 중단 시점
실행 명령 / 원본 증거 파일 / 민감 정보 제거 방법
예상한 결과와 이유
실제로 얻은 값 / 다른 연결에서 재확인한 상태
판정과 검증 범위 / 남은 위험 / 실패 원인
정리 방법 / 재실행 명령 / 다음에 검증할 항목
```

기록은 **실행 통과, 실행 실패, 일부 확인, 미실행** 네 상태로 분류한다. 코드 검토, 수식 계산, 드라이버 테스트, 단일 브로커, 다중 프로세스, 실제 외부 시스템의 차이를 명시한다. 부분 실행이 성공해도 전체 시나리오가 끝나지 않았다면 일부 확인으로 둔다.

측정이 필요한 장은 입력 분포, 메시지 크기, 워밍업과 측정 구간, 반복 횟수, 제한 자원, 오류율, 통계 처리 방식을 먼저 정한다. 시간에 의존하는 검사는 조건을 반복 확인하고 제한 시간을 둔다. 성공 로그 한 줄만으로 통과 처리하지 말고 독립된 조회와 업무 결과를 함께 제시한다.

## 12. 결과물과 완료 기준

### 12.1 결과물의 구조

새 작업이면 전용 `Kafka_A_to_Z` 폴더를 만든다. 같은 이름의 결과물이 있으면 먼저 어떤 내용이 작성돼 있는지 확인한다. 이어 쓰는 원고는 유지하고 관련 없는 경로와 기존 프로젝트를 덮어쓰지 않는다. UTF-8 Markdown을 기본으로 작성한다. 이 지시서를 복사해 교재 본문 분량에 포함시키지 않는다.

| 파일 또는 폴더 | 완성할 내용 |
|---|---|
| `README.md` | 첫 질문, 빠른 실행과 종료, 환경표, 부·장별 목차, 증상별 찾기, 추천 경로, 실행 범위와 알려진 제약 |
| `parts/01-first-event.md`부터 `parts/13-capstone.md`까지 | 부별 파일 13개, 각 네 장, 00~51장. 선수 지식, 이전·다음 장, 실습, 해설과 원문을 연결한다. |
| `Kafka_All_in_One.md` | 같은 부별 원고로 만든 한 권의 합본. 목차, 본문, 핵심 표와 코드, 복습 해설, 출처를 포함하고 상대 링크를 다시 계산한다. |
| `lab/single/`와 `lab/replicas/` | 격리 환경 시작·상태 확인·정리, 토픽 준비, 실습별 독립 실행, 안전한 반복 실행, 데이터 준비와 기대 결과 |
| `lab/java/`와 `lab/spring/` | Java 단독 예제, Kotlin 차이, Gradle Wrapper, 의존성 고정, Boot 애플리케이션, 프로필, DB 스키마·시드, 테스트 |
| `lab/streaming/`와 `lab/verify/` | Streams·Connect·CDC의 개별 환경, 가상 시각·실제 시간 구분, 장애 주입, 자동 단언, 실행 로그에서 필요한 부분을 추출하는 방법 |
| `capstone/` | 반납·Outbox·중계기·보상·통계·알림, 테스트 데이터, 환경 설정 예, 통합 실행·장애 재현·복구와 대사 절차 |
| `workbook/questions.md`와 `workbook/solutions.md` | 장마다 독립 문제 1개 이상, 총 52개 이상. 입력·정답·풀이·오답이 깨지는 사례·채점 기준을 분리한다. |
| `workbook/interview.md` | 장마다 면접 본문항 1개 이상, 총 52개 이상. 30초 답변, 깊은 설명, 꼬리 질문, 잘못 말하기 쉬운 부분과 반례를 둔다. |
| `reference/` | 용어 사전, 버전별 설정표, 장애 대응서, 설계 결정문, 원문 근거, 실습별 검증 기록, 장과 실습의 연결표 |
| `PROGRESS.md` | 완성된 절, 보류한 검증, 실패와 재시도, 바로 다음에 할 일. 실제 생성한 파일과 일치해야 한다. |

기초 코드는 처음에는 한 파일로 읽히게 한다. 같은 내용을 확장한 프로젝트에서는 연결 설정, 업무 판정, 저장소, 오류 처리와 관측을 분리한다. 사전 예제를 그대로 나열하고 실습 해설을 생략하지 않는다. 에이전트가 외부 파일을 첨부할 수 있으면 합본과 전체 실행 자료를 제공한다. 첨부하지 못하는 환경에서는 실행에 필요한 파일 내용을 경로와 함께 빠짐없이 출력한다.

### 12.2 문제와 면접 답변의 깊이 예시

**문제.** 보상 그룹의 다음 위치는 3이고 파티션의 끝 위치도 3이다. 수신 이력에는 E1과 E2가 있고 지급은 한 건, 충돌 기록도 한 건이다. 담당자는 “메시지 세 건 중 두 건이 누락됐다”고 판단했다. 어떤 증거로 판단을 고치겠는가?

**해설.** 이 입력은 반납 한 번을 나타낸다. 첫 E1은 지급됐고 같은 위치의 E1 재독은 수신 기록으로 걸러졌다. E2는 별개의 수신 기록이지만 지급 고유 키가 같다. 마지막 레코드는 E1과 본문이 달라 격리됐다. 지급 한 건과 잔액 1,200점은 이 정책과 일치한다. 그룹 위치만으로는 격리된 사건이 해결됐음을 알 수 없다. 원본 반납, 지급 대상과 금액, 최초 수신 내용, 충돌 보관과 담당자의 처리 상태까지 확인해야 한다.

**채점.** 다음 위치와 건수 구분, 재독과 재발행의 구분, 지급 고유 키, 충돌 조사 필요성을 각각 평가한다. “lag이 0이므로 정상”만 쓰면 업무 검증 점수를 주지 않는다.

**면접 질문.** Kafka의 exactly-once 처리를 켰는데도 마일리지가 두 번 들어갈 수 있나요?

**30초 답변 예시.** “네. Kafka에서 입력 위치와 출력 레코드를 한 트랜잭션으로 결정해도 외부 DB에 저장한 지급은 별도로 커밋될 수 있습니다. 또 다른 이벤트 ID 두 개가 같은 반납을 가리킬 수도 있습니다. 수신 이벤트 ID와 실제 지급의 고유 조건을 각각 확인하고, 지급과 수신 기록을 같은 DB 트랜잭션에 둡니다. 재시작 후에는 원장과 그룹 위치를 따로 조회해 확인합니다.”

**꼬리 질문.** 이미 지급한 건이 새 ID와 다른 금액으로 오면 어떻게 할까? 같은 지급의 재시도, 실제 정책 정정, 잘못된 사건을 판정할 원본을 밝히고 자동 증액을 막은 뒤 정정 이력을 보존하는 절차까지 설명한다.

나머지 문제는 위치 계산, 장애 타임라인, 코드 리뷰, 손실과 중복 진단, 설정 선택, 성능 계산, 설계 반론을 골고루 섞는다. 연습문제를 그대로 면접 질문으로 바꾸거나 숫자만 교체해서 개수를 늘리지 않는다.

### 12.3 최종 프로젝트의 인수 조건

마지막에는 작은 서비스를 실제로 실행해 아래 사건을 하나씩 시연한다. 실습 B의 고정 문자열과 F의 반납 사실 계약 사이에는 명시적인 변환 또는 서로 구분된 테스트 시나리오를 둔다. 반납 사실의 본문에 없는 지급 금액을 임의로 읽을 수 있다고 가정하지 않는다.

| 단계 | 정상 동작 | 주입할 실패 또는 변형 | 완료를 입증하는 기록 |
|---|---|---|---|
| 준비 | A와 B 지역에 B17이 있고 A의 U1은 1,000점이다. | 같은 대여 번호가 B 지역에도 있다. | 원본과 지급 키에 지역 구분이 유지된다. |
| 승인과 반납 | A의 상태가 7에서 8, 정상 반납으로 9가 된다. | 오래된 지도 응답, 동일한 반납 API 재시도 | 승인 원본과 반납은 각 한 번이며 같은 반납 요청은 기존 결과를 받는다. |
| 원본과 Outbox | 반납 사실과 E1이 한 DB 트랜잭션으로 남는다. | DB 커밋 직후 중계기 중지, 전송 응답 직후 진행 상태 기록 생략 | 미발행 사건이 복구된다. 재발행해도 최초 ID와 계약이 유지된다. |
| 독립 소비 | 보상·통계·알림은 서로 다른 그룹을 사용한다. | 보상 서비스만 중단한 뒤 되살린다. | 그룹별 위치 차이, 미지급 대상과 적립 대기 상태, 다른 소비자의 정상 동작을 확인한다. |
| 보상 | 지급 후 위치를 저장한다. | 지급 저장 직후 종료, E1 재독, E2의 같은 업무, 같은 ID에 다른 본문 | B의 고정 입력 재현에서 수신 2건, 정상 지급 1건, 충돌 1건, 잔액 1,200점이다. |
| 지도와 통계 | 다음 확보로 상태가 10이 된다. | 8의 전체 상태가 뒤늦게 도착하고 반납 사실은 재발행된다. | 표시 버전 10을 유지하고 A의 R1 반납을 한 번 센다. |
| 복구 | 격리 담당자가 대상과 원인을 확인한다. | DLT 전송 실패와 재투입 중 재시작, 별도 클러스터에서 한 노드 이탈 | 미처리 대상을 찾고 원장 중복 없이 처리한다. 복구 시간과 미해결 이력을 남긴다. |

프로젝트 보고서에는 다음 판단을 포함한다.

1. **도입 이유.** 직접 호출·DB 작업 테이블·Redis Streams·Kafka를 같은 지연, 보존, 독립 소비, 재처리와 운영 조건에서 평가한다. 지금 선택과 요구가 커지면 바꿀 조건을 기록한다.
2. **정합성 기준.** 반납 완료와 마일리지 반영 완료의 차이, 보상 대기·완료·조사 중 표시 정책, 수신과 지급의 고유 키, 자동 재시도의 경계를 밝힌다.
3. **운영 가능성.** 경보별 첫 확인 순서, 가장 오래 지연된 업무, 복구 담당과 중지 기준, DLT 재투입 절차, 재처리 후 원장 대사, 다른 지역으로의 영향 범위를 적는다.
4. **검증의 한계.** 측정하지 않은 성능, 모의 연동, 확인할 수 없는 운영 조건과 다음 검증 절차를 명시한다. 교육용 예시를 실제 서비스의 성과로 쓰지 않는다.

### 12.4 긴 작업을 이어 쓰는 방법

- 빈 작업이라면 준비 상태를 짧게 확인한 뒤 00장과 A01~A03의 실행·해석부터 완성한다. 실제 환경 준비가 늦어지면 예측과 해설을 작성하고 실행 여부를 표시한다. 계획만 제시한 상태로 끝내지 않는다.
- 이후 1부부터 13부까지 이어서 작성한다. 각 부가 끝날 때 문제·해설, 실습, 근거, 검증표와 진행 문서를 갱신한다. 부별 승인을 기다리며 중단하지 않는다.
- 실행 환경이 막히면 해당 검증에 필요한 환경·명령·예상값과 실패 진단을 남긴다. 나머지 원고와 가능한 검증은 계속한다. 가상 출력에는 기대값임을 명시한다.
- 한도에 가까워지면 완결된 절까지 저장한다. 후반부도 앞부분과 동일한 수준의 설명과 검증 과제를 갖춘다. 채팅에서만 작업할 수 있다면 첫 응답에 완성된 00장과 짧은 전체 지도를 포함한다.
- 다음 작업은 아래 다섯 줄과 실제 파일을 대조한 후 첫 미완료 절에서 재개한다. 정리한 서문과 목차를 반복하지 않는다.

```text
완료한 부·장·절과 실제 파일
고정한 버전·의존성·토픽·그룹·키·업무 규칙
실행한 시나리오 ID와 확인한 결과
실패·일부 확인·미실행 항목과 재검증 방법
다음에 시작할 정확한 절과 첫 과제
```

### 12.5 최종 검수

- [ ] 13부 52장에 각 장의 질문과 짧은 답, 본문, 직접 해 볼 과제, 반례, 수정 후 판단, 복습과 근거가 있다.
- [ ] A01~A06에서 물리 위치, 재독, 독립 소비, 저장 위치와 시작 정책을 구분했다.
- [ ] B01~B06에서 관찰 종료 지점, 수신과 지급의 고유 키, 충돌, 다중 연결 경쟁을 구분했다.
- [ ] C01~C06에서 실제 할당과 처리 완료를 구분하고 미완료 작업을 뛰어넘는 커밋을 방지했다.
- [ ] D01~D06에서 전송 재시도와 새 발행, Kafka 트랜잭션과 외부 지급의 보장 범위를 따로 설명했다.
- [ ] E01~E06에서 Spring의 실제 설정, 오류 경로, 격리 실패, 재투입과 대사를 점검했다.
- [ ] F01~F06에서 단순 집계, 반납 집계, 상태 순서, 스키마, 재개와 CDC의 차이를 확인했다.
- [ ] G01~G06에서 쿼럼, ISR, 쓰기 결과, 비용, 최소 권한, 복구 훈련의 근거를 남겼다.
- [ ] 42개 시나리오의 검증 수준이 실제 증거와 맞는다. 미실행을 완료로 간주하지 않았다.
- [ ] 독립 연습문제 52개 이상과 면접 본문항 52개 이상을 각각 제공했다.
- [ ] 합본과 부별 원고, 표와 코드의 이름·숫자·실행 결과, 파일 경로와 링크가 서로 맞는다.
- [ ] 새 실습 환경에서 시작부터 종료까지 다시 확인했다. 종료 후 실습 프로세스와 임시 데이터가 남는지 확인했다.

완료 보고에는 읽기 시작할 곳, 실제 작성 범위, 직접 확인한 대표 결과, 남은 한계와 재검증 방법을 간단히 담는다. 원고가 완성됐는지와 외부 환경에서의 모든 실험이 끝났는지는 따로 보고한다.

**이제 00장을 집필하라.** 독자가 “두 번 들어왔다”는 말을 들었을 때 어떤 레코드를 몇 번 읽었고, 왜 실제 업무 결과가 그 횟수와 달라졌는지 스스로 증명할 수 있게 하라.
