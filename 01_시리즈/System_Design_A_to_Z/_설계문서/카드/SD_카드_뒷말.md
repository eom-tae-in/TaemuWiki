## 48개를 한눈에 ^vf-all

| 묶음 | 실행 통과 | 실행 실패 | 일부 확인 | 미실행 |
|---|---:|---:|---:|---:|
| A | 6 | 0 | 0 | 0 |
| B | 6 | 0 | 0 | 0 |
| C | 6 | 0 | 0 | 0 |
| D | 6 | 0 | 0 | 0 |
| E | 6 | 0 | 0 | 0 |
| F | 6 | 0 | 0 | 0 |
| G | 6 | 0 | 0 | 0 |
| H | 6 | 0 | 0 | 0 |
| **합** | **48** | **0** | **0** | **0** |

**실행 통과**는 "적어 둔 기대와 관측이 맞았다"는 뜻이에요. 흉내 낸 부품이 진짜와 같다는 뜻은 아니에요.

| 묶음 | 진짜로 돌린 것 | 흉내이거나 계산인 것 |
|---|---|---|
| A 용량 | PostgreSQL의 풀, 저장, 단계별 부하 | 이용자의 도착, 30일치 저장 |
| B 경쟁과 재시도 | PostgreSQL, 스프링 앱, HTTP | 끊긴 응답은 일부러 버려서 만들었어요 |
| C 자물쇠 | PostgreSQL의 임대와 겨루기, 앱의 상태 | **자물쇠 전부**, 시계 오차 |
| D 지도 | Redis, PostgreSQL, PostGIS | 대여소의 자리, 휴대전화 화면 |
| E 반납과 보상 | Kafka, PostgreSQL, 앱의 중계와 소비 | 문자 발송사, 중계기가 꺼진 순간 |
| F 몰림 | HTTP, 풀, 차단기, 서버 수와 연결 | 차례 나누기와 재시도 폭풍의 회복 시간 |
| G 사고와 복구 | 시점 복구, 복제본 승격, Prometheus, 권한 | 지역 둘(한 컴퓨터의 컨테이너), 지역 전환의 판단 |
| H 다른 서비스 | PostgreSQL, Redis, nginx, S3 약속의 로컬 저장소 | 결제사, CDN, 브라우저, 기기 |

## 처음부터 다시 돌려 봤어요 ^vf-again

다 쓴 뒤에 실습 폴더만 새 폴더로 복사해서 1부부터 15부까지 다시 돌렸어요. 본문에 실은 기록과 하나씩 견줬어요.

| 견준 결과 | 기록 수 |
|---|---:|
| 글자까지 같음 | 92 |
| 시간, 처리량, 몰린 정도 같은 숫자만 다름 | 67 |
| 무작위 이름, 시각, 먼저 이긴 사람이 다름 | 6 |
| 끝까지 못 돎. 까닭을 찾아 고침 | 2 |
| **합** | **167** |

같은 컴퓨터에서 **51분** 걸렸어요. 못 돌았던 둘도 고친 뒤 새 폴더에서 끝까지 돌았어요. 주인은 한 명, 지급은 한 번, 빠진 것 0건처럼 **규칙을 지키는지 센 숫자는 모두 그대로**였어요.

다시 돌려 보지 않았으면 몰랐을 것도 있어요. 처음 돌린 결과만 믿었다면 틀린 채로 남았을 거예요.

| 다시 돌리니 | 까닭 | 이렇게 고쳤어요 |
|---|---|---|
| {{11}}의 취소 실험이 영영 안 끝났어요 | 연결이 채 이어지기 전에 200ms 제한이 지나면, 서버는 부탁을 받은 적이 없어요 | 이어진 것을 확인하고 불러요. 기다림에도 끝을 뒀어요 |
| {{42}}의 거절 실험이 실패했어요 | 저장소가 큰 파일을 다 받기 전에 끊어서, 403 대신 끊김이 보여요 | 끊기면 다시 물어요. 얼마나 자주 그런지도 재서 본문에 실었어요 |
| {{46}}의 늦은 확인이 74%에서 4%로 줄었어요 | {{58}}에서 명령을 보내는 줄을 지역마다 나눈 뒤라, 코드가 달라졌어요 | {{46}}은 그때의 설정으로 다시 쟀어요. 새 한계는 {{58}}에서 재고 {{59}}의 계산에 넣었어요 |
| {{19}}의 변경 기록이 5.8MB에서 17.8MB가 됐어요 | 체크포인트 뒤에 처음 고치는 쪽은 통째로 적어요 | 두 경우를 나눠 재는 실험을 더했어요 |
| {{47}}에서 잃은 양이 4초에서 0초가 됐어요 | 5초마다 보관하니 언제 꺼졌는지에 달렸어요 | "0초에서 5초"라고 적었어요 |
| {{56}}의 세 배 부하가 25ms에서 131ms가 됐어요 | 짧은 시험은 크게 흔들려요 | 한 번 더 돌려 세 번의 값을 모두 적었어요 |

실습 카드 48개도 `./lab A01`부터 `./lab H06`까지 한 줄 명령으로 하나씩 다시 돌렸어요. 켜고, 돌리고, 지우는 것까지 합쳐 **17분**이에요.

| 카드의 결과를 기록과 견주면 | 카드 수 |
|---|---:|
| 글자까지 같음 | 29 |
| 시간, 처리량, 이긴 사람의 비율 같은 숫자만 다름 | 17 |
| 무작위 이름과 시각이 다름 (G06, H01) | 2 |
| 끝까지 못 돎 | 0 |

예를 들어 B03은 이긴 사람이 27판 대 13판에서 18판 대 22판으로 바뀌었어요. 하지만 40판 모두 **이긴 사람은 한 명**이었어요.

**이 결과가 말하지 않는 것**: 같은 컴퓨터, 같은 버전에서 다시 했을 뿐이에요. Mac, 윈도우, ARM 컴퓨터에서는 돌려 보지 않았어요. 시간과 처리량은 여러분의 컴퓨터에서 다르게 나와요.

## 확인하지 못한 것과 확인하는 방법 ^vf-open

책에는 단정하지 않았지만, 여러분의 서비스에서는 답이 필요한 것들이에요.

| 확인하지 못한 것 | 이 책에서 한 만큼 | 이렇게 확인하세요 |
|---|---|---|
| 진짜 자물쇠가 세대를 기억하고 답에 명령 번호를 넣는지 | 모의 장치만 | 제조사 문서를 받고, 실물 한 대로 전원을 껐다 켜며 카드 [[#^c01\|C01]]~[[#^c06\|C06]]을 그대로 |
| 결제사의 유효 시간, 조회 방법, 요청 키를 기억하는 기간 | 공개 문서와 대역 | 계약서와 시험 환경에서 답을 일부러 버리고 조회 |
| 문자와 푸시의 도달률 | 가정 | 발송사의 통계와 앱이 보낸 "받았어요"를 견주기 |
| Amazon S3에서의 서명과 조건 | 같은 약속을 지키는 로컬 저장소 | 시험용 버킷에서 {{42}}의 코드를 그대로 |
| 쿠버네티스의 자동 확장과 정기 작업 | 공식 문서의 식을 옮긴 모델 | 시험용 묶음(클러스터)에서 {{49}}의 시간표대로 부하 주기 |
| CDN이 차단을 퍼뜨리는 시간 | 표준대로 만든 작은 코드 | 쓰는 CDN에서 지우기를 부르고 여러 나라에서 열어 보기 |
| 65GB DB의 복구 시간 | 초당 100MB라는 가정으로 계산 | 진짜 크기의 백업을 새 서버에 풀기. 주마다 자동으로 |
| 자동으로 원본을 바꿔 주는 도구 | 손으로 승격 | 시험 환경에서 원본의 길만 끊어 보기 |
| 하루 넘게 이어지는 부하 | 길어야 몇 분 | 평소의 1.5배를 24시간. 메모리, 표의 크기, 디스크 |
| 여러 컴퓨터 사이의 진짜 통신망 | 한 컴퓨터 안의 컨테이너와 중계기 | 구역이 다른 서버 세 대에서 {{22}}, {{23}} |
| Elasticsearch, MongoDB, Cassandra | 알려진 성격만 적었어요 | 고르기 전에 우리의 조회 세 개로 직접 |
| 개인정보의 보존 기간, 사고를 알릴 의무 | 다루지 않았어요 | 개인정보 담당자와 법무 |
| AWS의 가격 | 2026년 12월에 게시된 서울의 정가 | 계산하는 날 가격표를 다시 읽기 |
| 윈도우와 Mac에서 실습 | 리눅스(x86_64)만 | [[SD_실습_안내\|실습 안내]]의 순서대로 |

> [!note] 원문 대신 소개 글을 읽은 것
> 준안정 고장(HotOS 2021)은 논문이 아니라 **저자의 소개 글**로 확인했어요({{37}}). 인용은 그 글에 있는 내용까지만 했어요.

## 다시 검증한다면 이 순서로 ^vf-next

1. **규칙부터.** `./box up pg && ./run scripts/56-rules && ./run scripts/56-remove`. 규칙 일곱 가지가 통과하고, 부품을 빼면 빨개져야 해요.
2. **경쟁과 중복.** B03, B04, E04, E05. 성공한 수와 지급한 수가 그대로여야 해요.
3. **장치.** 실물이 생기면 C01~C06을 가장 먼저 다시 해요. 이 책에서 가장 약한 가정이에요.
4. **부하.** 여러분의 서버에서 A06과 F06. 어디가 먼저 막히는지 다시 찾아요.
5. **복구.** 진짜 크기의 백업으로 G03과 `scripts/58-restore`.

버전을 올렸다면 관계있는 부만 다시 해도 돼요.

| 올린 것 | 다시 돌릴 부 |
|---|---|
| PostgreSQL | 5부, 6부, 12부, 13부 |
| Redis | 7부, 10부 |
| Kafka | 8부, 15부 |
| Spring Boot, Java | 3부, 13부, 15부 |
| 장치의 펌웨어 | 9부 |

## 장마다 읽은 원문 ^vf-sources

모두 2026-12-24에 원문을 열어 인용한 내용이 있는지 확인했어요. 주소에 판 번호가 있는 것은 그 판을 읽었어요. 판이 없는 주소는 **나중에 내용이 바뀔 수 있어요.**

모두 177곳이에요. 그 밖의 논문과 글 66, PostgreSQL 17 공식 문서 32, Google SRE 책 15, AWS 문서와 Builders' Library 14, IETF의 RFC 12, Spring 공식 문서 7, 결제사의 공개 문서 6, Kafka 4.2 공식 문서 5, Azure 설계 안내 4, 쿠버네티스 공식 문서 4, Redis 공식 문서 4, Firebase 공식 문서 4, OWASP 4.

> [!note]- 1부. 무엇을 설계하는가
>
> **{{00}}**
>
> - POST처럼 여러 번 하면 안 되는 요청은, 사실은 멱등하다는 것을 알 때만 자동으로 다시 보내라는 것: [RFC 9110, 9.2.2 Idempotent Methods](https://www.rfc-editor.org/rfc/rfc9110.html#name-idempotent-methods)
> - 요청마다 번호를 붙이고, 같은 번호에는 뜻이 같은 답을 돌려주는 방법: [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/)
> - 자동 번호에 빈칸이 생기는 까닭: [PostgreSQL 17, Sequence Functions](https://www.postgresql.org/docs/17/functions-sequence.html)의 주의 상자
>
> **{{01}}**
>
> - 결정 하나를 짧은 문서로 적고, 뒤집힌 결정은 지우지 않고 표시하는 방법: [Michael Nygard, Documenting Architecture Decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions)
> - 사용자가 겪는 것을 기준으로 지표를 정하는 방법: [Google SRE Book, Service Level Objectives](https://sre.google/sre-book/service-level-objectives/)
>
> **{{02}}**
>
> - 서비스마다 자기 데이터를 갖는 방식과 그 대가: [Martin Fowler, Microservices](https://martinfowler.com/articles/microservices.html)의 "Decentralized Data Management"
> - 서버 하나 안에서 모듈의 경계와 공개 창구를 정하는 방법: [Spring Modulith, Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html)
> - 버전을 조건으로 건 UPDATE가 바꾼 줄 수를 돌려주는 것: [PostgreSQL 17, UPDATE](https://www.postgresql.org/docs/17/sql-update.html)
>
> **{{03}}**
>
> - 네 단계의 그림과 "맥락과 컨테이너면 대부분 충분하다"는 말: [C4 model, Diagrams](https://c4model.com/diagrams)
> - 컨테이너의 뜻과 도커와의 차이: [C4 model, Container](https://c4model.com/abstractions/container)
> - 순서 그림의 문법: [Mermaid, Sequence Diagrams](https://mermaid.js.org/syntax/sequenceDiagram.html)

> [!note]- 2부. 감으로 서버를 고르지 않는 법
>
> **{{04}}**
>
> - 정기 작업에 지터를 넣고, 서버마다 늘 같은 값으로 흩는 방법: [AWS Builders' Library, Timeouts, retries, and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter/)
> - 요청마다 드는 일이 달라, 초당 요청 수만으로 용량을 정하면 틀릴 수 있다는 것: [Google SRE Book, Handling Overload](https://sre.google/sre-book/handling-overload/)
>
> **{{05}}**
>
> - 페이지 8KB, 줄마다 붙는 23바이트의 머리말: [PostgreSQL 17, Database Page Layout](https://www.postgresql.org/docs/17/storage-page-layout.html)
> - 체크포인트 뒤에 WAL 파일을 다시 쓰거나 지우는 것, 크기 제한이 딱딱한 한계가 아닌 것: [PostgreSQL 17, WAL Configuration](https://www.postgresql.org/docs/17/wal-configuration.html)
> - 표와 인덱스의 크기를 묻는 함수: [PostgreSQL 17, Database Object Size Functions](https://www.postgresql.org/docs/17/functions-admin.html#FUNCTIONS-ADMIN-DBSIZE)
>
> **{{06}}**
>
> - L = λW와 성립하는 조건, 서비스 순서와 상관없다는 것: [Little, "Little's Law as Viewed on Its 50th Anniversary"](https://people.cs.umass.edu/~emery/classes/cmpsci691st/readings/OS/Littles-Law-50-Years-Later.pdf) 2.1절
> - 작은 풀을 권하는 까닭과 멈추지 않을 최소 크기: [HikariCP, About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)
> - 연결 상한의 기본값, 예비 연결, 공유 메모리: [PostgreSQL 17, Connections and Authentication](https://www.postgresql.org/docs/17/runtime-config-connection.html)
>
> **{{07}}**
>
> - 지표, 목표, 계약의 뜻과 100%를 목표로 삼지 않는 까닭: [Google SRE Book, Service Level Objectives](https://sre.google/sre-book/service-level-objectives/)
> - 시간 기준과 요청 기준, 오류 예산: [Google SRE Book, Embracing Risk](https://sre.google/sre-book/embracing-risk/)
> - 미리 구한 백분위수를 평균 내면 뜻이 없는 값이 되는 것, 칸의 너비만큼 오차가 있는 것: [Prometheus, Histograms and summaries](https://prometheus.io/docs/practices/histograms/)

> [!note]- 3부. API와 업무 상태의 계약
>
> **{{08}}**
>
> - 202의 뜻과 상태를 알려 줄 곳, 409와 422의 뜻: [RFC 9110, HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html) 15.3.3, 15.5.10, 15.5.21절
> - 오류 본문의 칸과 더한 칸을 무시하는 규칙: [RFC 9457, Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457.html) 3절, 5절
> - 202, Location, Retry-After를 함께 쓰는 방법과 맞지 않는 경우: [Azure Architecture Center, Asynchronous Request-Reply](https://learn.microsoft.com/en-us/azure/architecture/patterns/async-request-reply)
> - 약속을 적는 규격: [OpenAPI Specification 3.1](https://spec.openapis.org/oas/v3.1.0.html)
>
> **{{09}}**
>
> - 같은 키와 내용 비교, 만료 정책을 알리라는 것, 400·422·409의 예: [IETF draft-ietf-httpapi-idempotency-key-header-09](https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/) (2026-11-21, 아직 표준이 아닌 초안)
> - 오류까지 저장하는 정책과 24시간 뒤 삭제: [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests)
> - 커밋 전의 같은 값을 만나면 기다리는 것: [PostgreSQL 17, Index Uniqueness Checks](https://www.postgresql.org/docs/17/index-unique-checks.html)
> - 문장마다 새로 보는 READ COMMITTED: [PostgreSQL 17, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)
>
> **{{10}}**
>
> - 조건을 지키는 줄만 고쳐지고, 겹치면 조건을 다시 확인하는 것: [PostgreSQL 17, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)의 Read Committed
> - 일부 줄에만 거는 유일 조건: [PostgreSQL 17, Partial Indexes](https://www.postgresql.org/docs/17/indexes-partial.html)의 Example 11.3
> - 상태도의 문법: [Mermaid, State diagrams](https://mermaid.js.org/syntax/stateDiagram.html)
>
> **{{11}}**
>
> - 마감 시각의 기본값이 없는 것, 서버가 스스로 멈춰야 하는 것, 마감이 이어지는 것: [gRPC, Deadlines](https://grpc.io/docs/guides/deadlines/)
> - 느린 일을 맡기고 조회하게 하는 방식과 맞지 않는 경우: [Azure Architecture Center, Asynchronous Request-Reply](https://learn.microsoft.com/en-us/azure/architecture/patterns/async-request-reply)

> [!note]- 4부. 한 요청의 이동과 실행 자원
>
> **{{12}}**
>
> - TLS 1.3의 인사 순서와 0-RTT의 다시 보내기 위험: [RFC 9846, The Transport Layer Security Protocol Version 1.3](https://www.rfc-editor.org/info/rfc9846/) 2절, 8절 (2026년 7월, RFC 8446을 대신함)
> - 신분증이 있는 요청과 공유 보관소, `private`: [RFC 9111, HTTP Caching](https://www.rfc-editor.org/rfc/rfc9111.html) 3.5절, 5.2.2.7절
> - 연결과 암호의 인사를 합친 것: [RFC 9000, QUIC](https://www.rfc-editor.org/rfc/rfc9000.html)의 Overview
> - 자바가 찾은 주소를 기억하는 시간: [AWS SDK for Java, Set the JVM TTL for DNS name lookups](https://docs.aws.amazon.com/sdk-for-java/v2/developer-guide/java-dg-jvm-ttl.html)와 JDK 21의 `conf/security/java.security`
>
> **{{13}}**
>
> - 스프링 부트의 정상 종료가 기본으로 켜져 있고 새 요청을 받지 않는 것: [Spring Boot 4.1, Graceful Shutdown](https://docs.spring.io/spring-boot/4.1/reference/web/graceful-shutdown.html)
> - 생존·준비 검사에 바깥 시스템을 넣을 때의 주의: [Spring Boot, Endpoints](https://docs.spring.io/spring-boot/4.0/reference/actuator/endpoints.html)의 Kubernetes Probes
> - 종료 신호와 목록에서 빼는 일이 함께 시작되는 것, 30초: [Kubernetes, Pod Termination](https://kubernetes.io/docs/concepts/workloads/pods/pod-termination/)
> - 봉투로 나누기와 내용으로 나누기, 상태 검사: [HAProxy Starter Guide](https://docs.haproxy.org/3.1/intro.html)
>
> **{{14}}**
>
> - 가상 스레드는 속도가 아니라 규모를 위한 것, 풀에 담지 말고 세마포어로 제한하라는 안내: [Oracle, Java Core Libraries: Virtual Threads](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html)
> - 스프링 부트에서 켜는 방법: [Spring Boot 4.1, Task Execution and Scheduling](https://docs.spring.io/spring-boot/4.1/reference/features/task-execution-and-scheduling.html)
> - 톰캣 200, Apache 5와 25라는 기본값: 스프링 부트 4.1.3의 설정 정보 파일과 httpclient5 5.6.5의 `PoolingHttpClientConnectionManager` 상수를 직접 열어 봤어요. 풀의 설명은 [Apache HttpClient, Connection pooling](https://hc.apache.org/httpcomponents-client-5.6.x/connection-pooling.html)
>
> **{{15}}**
>
> - 100곳에 물으면 63%가 느려지는 예, 두 번째 요청을 늦게 보내는 방법: [Dean, Barroso, The Tail at Scale](https://research.google/pubs/pub40801/) (Communications of the ACM, 2013)
> - 문장마다 부른 횟수를 세는 도구: [PostgreSQL 17, pg_stat_statements](https://www.postgresql.org/docs/17/pgstatstatements.html)

> [!note]- 5부. 데이터를 저장하고 함께 바꾸는 법
>
> **{{16}}**
>
> - 조회를 먼저 알아야 하는 설계: [NoSQL design for DynamoDB](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/bp-general-nosql-design.html)
> - 순간 사진과 명령 기록이 잃을 수 있는 양: [Redis persistence](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/)
>
> **{{17}}**
>
> - 기다린 뒤 `WHERE`를 다시 확인하는 것, 40001과 다시 시도: [PostgreSQL 17, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)
>
> **{{18}}**
>
> - 여러 칸 인덱스에서 앞 칸의 규칙: [PostgreSQL 17, Multicolumn Indexes](https://www.postgresql.org/docs/17/indexes-multicolumn.html)
> - 건너뛴 줄도 계산한다, 유일한 순서로 정렬하라: [PostgreSQL 17, LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html)
>
> **{{19}}**
>
> - 파티션이 쓸모 있는 크기, 조각 버리기, 유일 조건의 제한: [PostgreSQL 17, Table Partitioning](https://www.postgresql.org/docs/17/ddl-partitioning.html)
> - 체크포인트 뒤 처음 고치는 쪽을 통째로 적기(`full_page_writes`): [PostgreSQL 17, Write Ahead Log](https://www.postgresql.org/docs/17/runtime-config-wal.html)
> - 원 위의 점과 여러 번 찍기: [Karger 외, Consistent Hashing and Random Trees](https://people.csail.mit.edu/karger/Papers/web.pdf)
> - 샤드 키 고르기, 시각을 쓰지 않는 까닭: [Citus, Choosing Distribution Column](https://docs.citusdata.com/en/latest/sharding/colocation.html)

> [!note]- 6부. 분산 시스템의 시간과 정합성
>
> **{{20}}**
>
> - 편지를 따라 커지는 번호와 "서로 모르는 일": [Lamport, Time, Clocks, and the Ordering of Events in a Distributed System](https://amturing.acm.org/p558-lamport.pdf) (1978)
> - `now()`와 `clock_timestamp()`: [PostgreSQL 17, Date/Time Functions](https://www.postgresql.org/docs/17/functions-datetime.html)
> - 스톱워치로만 쓰라는 말: [Java SE 21, System.nanoTime](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/System.html)
>
> **{{21}}**
>
> - 선형화 가능성과 단조 읽기의 정의: [Jepsen, Linearizability](https://jepsen.io/consistency/models/linearizable), [Jepsen, Monotonic Reads](https://jepsen.io/consistency/models/monotonic-reads)
> - 기다리지 않는 복제가 기본이고 조금 늦다는 것: [PostgreSQL 17, Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html)
>
> **{{22}}**
>
> - 끊겼을 때와 평소를 함께 보는 PACELC: [Abadi, Consistency Tradeoffs in Modern Distributed Database System Design](https://cs.umd.edu/~abadi/papers/abadi-pacelc.pdf) (2012)
> - CAP의 C와 A가 뜻하는 좁은 범위: [Kleppmann, A Critique of the CAP Theorem](https://www.cl.cam.ac.uk/research/dtg/www/files/publications/public/mk428/cap-critique.pdf) (2015)
> - 기다리는 복제의 최소 시간, 밀린 만큼 잃는 것: [PostgreSQL 17, Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html), 취소했을 때의 경고: [syncrep.c](https://doxygen.postgresql.org/syncrep_8c_source.html)
>
> **{{23}}**
>
> - 임기, 과반 커밋, 옛 기록을 가진 후보 거절: [Ongaro·Ousterhout, In Search of an Understandable Consensus Algorithm (확장판)](https://www.cs.bu.edu/~jappavoo/jappavoo.github.com/451/papers/raft-extended.pdf)의 5절. 지난 임기의 기록을 세지 않는 까닭은 5.4.2절
> - 기본은 선형화된 읽기, `serializable`은 옛값 가능: [etcd v3.6, API guarantees](https://etcd.io/docs/v3.6/learning/api_guarantees/)

> [!note]- 7부. 오래된 조회와 지도 검색
>
> **{{24}}**
>
> - `max-age`, `private`, 로그인한 요청의 답, 옛 답을 쓰는 조건: [RFC 9111, HTTP Caching](https://www.rfc-editor.org/rfc/rfc9111.html)의 3.5, 4.2.4, 5.2.2절
> - `stale-if-error`, `stale-while-revalidate`: [RFC 5861](https://www.rfc-editor.org/rfc/rfc5861.html)
> - 표(lease)로 몰리기와 늦은 저장을 막은 이야기, 17K/s와 1.3K/s: [Scaling Memcache at Facebook](https://pdos.csail.mit.edu/6.824/papers/memcache-fb.pdf)의 3.2.1절. 그 회사의 부하에서 잰 값이에요
>
> **{{25}}**
>
> - 지우기가 두 번 해도 같아서 고른 것, 순서가 바뀐 늦은 저장(stale set): [Scaling Memcache at Facebook](https://pdos.csail.mit.edu/6.824/papers/memcache-fb.pdf)의 2절, 3.2.1절
> - 메모리가 가득 찼을 때 밀어내는 정책: [Redis, Key eviction](https://redis.io/docs/latest/develop/reference/eviction/). 원문은 `redis/docs` 저장소에서 읽었어요
>
> **{{26}}**
>
> - 거리의 단위, 타원체가 기본, 사각형 비교로 인덱스 사용: [PostGIS 3.5, ST_DWithin](https://postgis.net/docs/manual-3.5/ST_DWithin.html), [ST_Distance](https://postgis.net/docs/manual-3.5/ST_Distance.html)
> - `<->`의 가까운 순서와 `geography`에서의 기준: [PostGIS 3.5, <->](https://postgis.net/docs/manual-3.5/geometry_distance_knn.html). 세 문서 모두 `postgis/postgis` 저장소의 3.5 원문에서 읽었어요
> - 경도가 먼저, 공으로 셈해서 0.5%까지 오차: [Redis, GEOADD](https://redis.io/docs/latest/commands/geoadd/)
>
> **{{27}}**
>
> - `last_updated`, `ttl`, `last_reported`, 5분: [GBFS 규격](https://github.com/MobilityData/gbfs/blob/master/gbfs.md)
> - `collectLatest`가 앞의 일을 취소하는 것, 취소는 협조해야 된다는 것: [Kotlin, Asynchronous Flow](https://kotlinlang.org/docs/flow.html), [Cancellation](https://kotlinlang.org/docs/cancellation-and-timeouts.html)

> [!note]- 8부. 원본 변경을 다른 시스템으로 전하기
>
> **{{28}}**
>
> - Pub/Sub은 많아야 한 번, 듣지 못한 메시지는 잃어요: [Redis, Pub/Sub](https://redis.io/docs/latest/develop/pubsub/)
> - 적어도 한 번, 정확히 한 번이 닿는 범위: [Apache Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)의 Message Delivery Semantics. 4.2.2 저장소의 원문에서 읽었어요
> - `SKIP LOCKED`를 큐처럼 쓰는 표에: [PostgreSQL 17, SELECT](https://www.postgresql.org/docs/17/sql-select.html)
>
> **{{29}}**
>
> - 보낼 편지함을 들여다보는 중계기: [microservices.io, Polling publisher](https://microservices.io/patterns/data/polling-publisher.html). 순서를 지키기 까다롭다는 단점도 적혀 있어요
> - 커밋된 순서, 되돌린 것은 나오지 않음, 슬롯이 WAL을 붙잡음, 꺼진 뒤 다시 나올 수 있음: [PostgreSQL 17, Logical Decoding Concepts](https://www.postgresql.org/docs/17/logicaldecoding-explanation.html)
> - 따라오고 있는 복제본이 모두 받으면 답하는 `acks=all`: [Apache Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)
> - Debezium의 편지함 모양: [Debezium, Outbox Event Router](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html)
>
> **{{30}}**
>
> - 처리하고 위치를 저장하면 적어도 한 번, 다른 시스템까지 한 번이 되려면 그쪽의 협력이 필요: [Apache Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)
> - 몇 번 뒤에 `-dlt` 토픽의 같은 칸으로 보내기: [Spring for Apache Kafka, Handling Exceptions](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html). 4.1.3 저장소의 원문에서 읽었어요
>
> **{{31}}**
>
> - CQRS의 뜻과 조심할 점: [Martin Fowler, CQRS](https://www.martinfowler.com/bliki/CQRS.html)
> - 그룹마다 읽은 자리를 따로 기억하는 것: [Apache Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)

> [!note]- 9부. 장치와 여러 서비스가 참여하는 업무
>
> **{{32}}**
>
> - 바라는 상태와 보고한 상태, 차이를 보내는 것: [AWS IoT Core, Interacting with shadows](https://docs.aws.amazon.com/iot/latest/developerguide/device-shadow-data-flow.html)
> - 전달의 세 가지 약속(많아야 한 번, 적어도 한 번, 정확히 한 번): [MQTT Version 5.0](https://docs.oasis-open.org/mqtt/mqtt/v5.0/mqtt-v5.0.html)의 Abstract
>
> **{{33}}**
>
> - 임대가 시계에 기대는 것, 서버의 빠른 시계와 받는 쪽의 느린 시계가 위험한 것, 짧은 임대와 긴 임대의 맞바꿈: [Gray, Cheriton, Leases (SOSP 1989)](https://www.andrew.cmu.edu/course/15-440/assets/READINGS/gray1989.pdf)
>
> **{{34}}**
>
> - 사가의 정의와 부분 실행을 바로잡는 보상 트랜잭션: [Garcia-Molina, Salem, Sagas (Princeton TR-070-87)](https://www.cs.princeton.edu/research/techreps/598). 초록을 읽었어요
> - 되돌릴 수 있는 일, 돌아올 수 없는 걸음, 다시 하는 일, 두 방식의 장단점, 격리가 없는 문제: [Azure Architecture Center, Saga](https://learn.microsoft.com/en-us/azure/architecture/patterns/saga)
> - 준비된 트랜잭션이 잠금을 계속 쥐는 것, 앱에서 쓰지 말라는 것, 꺼져도 남는 것: [PostgreSQL 17, PREPARE TRANSACTION](https://www.postgresql.org/docs/17/sql-prepare-transaction.html)
>
> **{{35}}**
>
> - 스케줄러가 아니라 잠금이라는 것, `lockAtLeastFor`의 까닭, 시계를 맞춰야 하는 것: [ShedLock README](https://github.com/lukas-krecan/ShedLock)
> - 한 주기에 대략 한 번, 두 번이나 안 만들 수도 있는 것, 밀린 주기는 가장 최근 것만: [Kubernetes, CronJob](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/). 저장소의 원문을 읽었어요

> [!note]- 10부. 과부하와 장애 전파 막기
>
> **{{36}}**
>
> - 마감 시각을 위에서 정해 아래로 넘기는 것: [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/)
> - 잘못 포기해도 되는 비율에서 타임아웃을 고르는 것: [Amazon Builders' Library, Timeouts, retries, and backoff with jitter](https://builder.aws.com/content/3EumjoZascWd1oZiEgL8ORlv3qE/timeouts-retries-and-backoff-with-jitter)
> - 명령이 도착한 때부터 재는 것과 기본값 0: [PostgreSQL 17, statement_timeout](https://www.postgresql.org/docs/17/runtime-config-client.html#GUC-STATEMENT-TIMEOUT). 저장소의 원문을 읽었어요
> - 응답 타임아웃이 마감 시각이 아니라는 것: [Apache HttpClient 5, RequestConfig](https://github.com/apache/httpcomponents-client/blob/master/httpclient5/src/main/java/org/apache/hc/client5/http/config/RequestConfig.java)의 주석
>
> **{{37}}**
>
> - 층마다 곱해지는 재시도, 흩어서 늘리기: [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/)
> - 요청마다 세 번, 전체의 10%라는 두 겹의 예산: [Google SRE Book, Handling Overload](https://sre.google/sre-book/handling-overload/)
> - 한 곳에서만 다시 하기, 다섯 층이면 243배, 차단기에 대한 걱정: [Amazon Builders' Library, Timeouts, retries, and backoff with jitter](https://builder.aws.com/content/3EumjoZascWd1oZiEgL8ORlv3qE/timeouts-retries-and-backoff-with-jitter)
> - 준안정 고장의 뜻과 이어 가는 고리: [Marc Brooker, Metastability and Distributed Systems](https://brooker.co.za/blog/2021/05/24/metastable/). HotOS 2021 논문을 소개한 글이에요
> - 차단기의 세 상태와 창, 동시 호출을 막지는 않는 것: [resilience4j, CircuitBreaker](https://resilience4j.readme.io/docs/circuitbreaker)
>
> **{{38}}**
>
> - 네 가지 제한과 전체 사정으로 돌려보내는 503: [Stripe, Scaling your API with rate limiters](https://stripe.com/blog/rate-limiters)
> - 503과 429에서 `Retry-After`의 뜻: [MDN, Retry-After](https://developer.mozilla.org/docs/Web/HTTP/Reference/Headers/Retry-After)
> - 고객마다의 한도와 중요도: [Google SRE Book, Handling Overload](https://sre.google/sre-book/handling-overload/)
>
> **{{39}}**
>
> - 처리량과 쓸모 있는 처리량, 오래된 것 버리기: [Amazon Builders' Library, Using load shedding to avoid overload](https://builder.aws.com/content/3Eun1EEyX6p2e3VYNyRLSJzLuMV/using-load-shedding-to-avoid-overload)
> - 밀린 것을 옆으로 치우기, 새것부터 하기: [Amazon Builders' Library, Avoiding insurmountable queue backlogs](https://builder.aws.com/content/3EuRcgkTP1MI0c7zM8W6HL3WIqA/avoiding-insurmountable-queue-backlogs)
> - 스레드 수에 견줘 줄을 짧게 두는 것, 단계별로 기능을 줄이는 것: [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/)

> [!note]- 11부. 기능별 설계가 달라지는 지점
>
> **{{40}}**
>
> - 다시 이을 때의 `Last-Event-ID`, 15초쯤마다의 빈 줄, 204로 그만 오게 하기: [HTML Standard, Server-sent events](https://html.spec.whatwg.org/multipage/server-sent-events.html)
> - WebSocket의 악수와 첫 글자들의 모양은 실험의 서버를 만들며 [RFC 6455](https://www.rfc-editor.org/rfc/rfc6455)의 순서를 따랐어요
>
> **{{41}}**
>
> - 수명의 기본 4주와 0의 뜻: [Firebase, Set the lifespan of a message](https://firebase.google.com/docs/cloud-messaging/customize-messages/setting-message-lifespan)
> - 순서를 약속하지 않는 것, 주제는 넷, 쌓이는 것은 100개까지: [Firebase, Non-collapsible and collapsible messages](https://firebase.google.com/docs/cloud-messaging/customize-messages/collapsible-message-types)
> - 접수와 도달을 다른 사건으로 세는 것: [Firebase, Understanding message delivery](https://firebase.google.com/docs/cloud-messaging/understand-delivery)
> - 404를 받은 토큰을 지우는 것과 한 달의 기준: [Firebase, Best practices for FCM registration management](https://firebase.google.com/docs/cloud-messaging/manage-tokens)
>
> **{{42}}**
>
> - 가진 사람이 쓰는 표, 여러 번 쓸 수 있음, 최대 7일, 같은 이름은 덮어씀: [Amazon S3, Download and upload objects with presigned URLs](https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html)
> - 형식은 믿지 않기, 새로 그리기와 그 한계, 다른 서버에 두기: [OWASP, File Upload Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html)
>
> **{{43}}**
>
> - 세 글자씩 자르는 것과 꺼낼 조각이 없는 말: [PostgreSQL, pg_trgm](https://www.postgresql.org/docs/17/pgtrgm.html)
> - 노리가 사전으로 말을 자르는 것: [Elastic, 공식 한국어 분석 플러그인 "노리"](https://www.elastic.co/kr/blog/nori-the-official-elasticsearch-plugin-for-korean-language-analysis)
> - 별칭으로 바꿔 끼우기: [Elastic, 중단 시간 없이 매핑 변경](https://www.elastic.co/kr/blog/changing-mapping-with-zero-downtime). 옮기는 동안의 변경은 다루지 않아서 우리가 실험했어요
> - 쌍마다 나눌지 모을지 정하기: Silberstein 외, Feeding Frenzy(SIGMOD 2010). [소개 글과 초록](https://highscalability.com/paper-feeding-frenzy-selectively-materializing-users-event-f/)까지 읽었어요
> - 일어난 때, 처리한 때, 워터마크: [Apache Flink, Timely Stream Processing](https://nightlies.apache.org/flink/flink-docs-master/docs/concepts/time/)

> [!note]- 12부. 운영에서 무엇으로 증명할까
>
> **{{44}}**
>
> - 소진 속도의 뜻, 14.4배·6배·1배와 긴 창·짧은 창, 요청이 적을 때의 한계: [Google SRE Workbook, Alerting on SLOs](https://sre.google/workbook/alerting-on-slos/)
> - 200인데 내용이 틀린 것도 오류라는 것, 증상에 깨우기: [Google SRE Book, Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/)
> - 백분위수의 평균은 뜻이 없다는 것, 목표를 칸의 끝에 두면 비율이 정확하다는 것: [Prometheus, Histograms and summaries](https://prometheus.io/docs/practices/histograms/)
> - `management.metrics.distribution.*`의 뜻: [Spring Boot 4.1, Metrics](https://docs.spring.io/spring-boot/4.1/reference/actuator/metrics.html)
>
> **{{45}}**
>
> - 번호를 받는 모든 주소에서 대상의 권한을 확인하라는 것, 시험으로 지키라는 것: [OWASP API Security 2023, API1](https://api-security.owasp.org/editions/2023/en/0xa1-broken-object-level-authorization/)
> - 주인과 관리자는 규칙을 건너뛴다는 것, 규칙이 없으면 0건, 고유 조건이 새는 길(covert channel)이 된다는 것: [PostgreSQL, Row Security Policies](https://www.postgresql.org/docs/17/ddl-rowsecurity.html)
> - 기록에서 뺄 것(토큰, 비밀)과 꼭 적을 것(권한 거절): [OWASP Logging Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)
>
> **{{46}}**
>
> - 열린 모형과 닫힌 모형의 뜻, 같은 부하에서 닫힌 쪽의 평균 응답이 훨씬 낮게 나온다는 것, 둘의 사이(partly-open): [Schroeder 외, Open Versus Closed: A Cautionary Tale, NSDI 2006](https://www.usenix.org/conference/nsdi-06/open-versus-closed-cautionary-tale)
> - 조정된 누락의 뜻, 보냈어야 할 때부터 재는 방법: [wrk2의 설명서](https://raw.githubusercontent.com/giltene/wrk2/master/README.md)
>
> **{{47}}**
>
> - 기록 보관, `archive_timeout`과 잃는 양, 목표 시각, 서버 전체만 되살릴 수 있다는 것: [PostgreSQL, Continuous Archiving and PITR](https://www.postgresql.org/docs/17/continuous-archiving.html)
> - 되감기의 조건과 실패했을 때: [PostgreSQL, pg_rewind](https://www.postgresql.org/docs/17/app-pgrewind.html)

> [!note]- 13부. 배포와 시스템의 변화
>
> **{{48}}**
>
> - 모듈의 뜻, 순환과 속 접근을 막는 규칙: [Spring Modulith, Verifying Application Module Structure](https://docs.spring.io/spring-modulith/reference/verification.html)
> - 처음에는 하나로 시작하라는 까닭과 경계를 옮기는 어려움: [Martin Fowler, MonolithFirst](https://martinfowler.com/bliki/MonolithFirst.html)
> - 셀이 사고의 크기를 줄이고 배포를 나눠 준다는 것: [AWS, Why use a cell-based architecture](https://docs.aws.amazon.com/wellarchitected/latest/reducing-scope-of-impact-with-cell-based-architecture/why-to-use-a-cell-based-architecture.html)
>
> **{{49}}**
>
> - 대수를 정하는 식, 10% 허용 폭, 준비 안 된 Pod을 0%로 세는 것, 줄일 때의 5분: [Kubernetes, Horizontal Pod Autoscaling](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/)
> - 배포 중 나가는 Pod을 세지 않아 더 많이 떠 있을 수 있다는 것: [Kubernetes, Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/)
> - 거래마다 넘기는 방식에서 못 쓰는 기능의 표: [PgBouncer, Features](https://www.pgbouncer.org/features.html)
>
> **{{50}}**
>
> - 넓히고, 옮기고, 줄이기의 뜻: [Danilo Sato, ParallelChange](https://martinfowler.com/bliki/ParallelChange.html)
> - 표를 다시 쓰는 경우, `NOT VALID`와 `VALIDATE`: [PostgreSQL, ALTER TABLE](https://www.postgresql.org/docs/17/sql-altertable.html)
> - `CONCURRENTLY`의 동작과 `INVALID` 색인: [PostgreSQL, CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html)
> - 줄을 골라 보내기, 번호표가 복제되지 않는 것: [PostgreSQL, Logical Replication](https://www.postgresql.org/docs/17/logical-replication.html)
>
> **{{51}}**
>
> - 가격(m7g.large, db.m7g.large PostgreSQL, gp3, 전송, 기록, 로드밸런서): [AWS Price List, 서울 지역](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/price-changes.html)의 파일에서 읽음. 게시일은 2026-12-10부터 12-24 사이
> - 다른 구역으로 넘어가는 60~120초: [Amazon RDS, Multi-AZ 장애 조치](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZ.Failover.html)
> - 가용성을 올린 값의 계산, 비용이 곧게 늘지 않는 것: [Google SRE Book, Embracing Risk](https://sre.google/sre-book/embracing-risk/)

> [!note]- 14부. 조건이 바뀌는 설계 문제
>
> **{{52}}**
>
> - 301과 302의 뜻, 수명을 안 적어도 기억할 수 있는 상태 코드, 410: [RFC 9110, 15.1절·15.4절·15.5절](https://www.rfc-editor.org/rfc/rfc9110.html#section-15)
> - 답의 나이 계산과 `Age`를 붙여야 하는 때: [RFC 9111, 4절·4.2.3절](https://www.rfc-editor.org/rfc/rfc9111.html#section-4)
>
> **{{53}}**
>
> - 결제의 상태, 주문 번호로 조회, 취소: [토스페이먼츠, 코어 API](https://docs.tosspayments.com/reference) · 통지를 다시 보내는 간격: [Integrate webhooks](https://docs.tosspayments.com/en/webhooks) · 멱등 키 15일: [API guide](https://docs.tosspayments.com/en/api-guide)
> - 같은 키에 같은 답, 24시간 뒤 지울 수 있음: [Stripe, Idempotent requests](https://docs.stripe.com/api/idempotent_requests)
> - 안에 있는 사람 수로 문을 여는 제품의 예: [Cloudflare Waiting Room 설정](https://developers.cloudflare.com/waiting-room/reference/configuration-settings/)
>
> **{{54}}**
>
> - 일련번호는 거래가 취소돼도 되돌아가지 않아 구멍이 생길 수 있음: [PostgreSQL 17, Sequence Functions](https://www.postgresql.org/docs/17/functions-sequence.html)
> - 보는 비율과 올리는 비율로 짝마다 정하기, 섞기가 더 가벼운 까닭: [Silberstein 외, Feeding Frenzy (SIGMOD 2010)](https://sns.cs.princeton.edu/assets/papers/2010-sigmod-silberstein.pdf)
> - 다시 보낸 메시지를 요청 번호로 알아보는 공개 규격의 예: [Matrix, Client-Server API](https://spec.matrix.org/latest/client-server-api/)
>
> **{{55}}**
>
> - 올린 파일의 검사, 다시 그리기와 그 한계: [OWASP, File Upload Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html)
> - 넘칠 때 덜 중요한 요청부터 거절하기: [Google SRE Book, Handling Overload](https://sre.google/sre-book/handling-overload/)
> - 줄로 몰림을 고르게 펴기: [Microsoft, Queue-Based Load Leveling](https://learn.microsoft.com/en-us/azure/architecture/patterns/queue-based-load-leveling)

> [!note]- 15부. 돌멩이 서비스 통합 프로젝트와 설계 리뷰
>
> **{{56}}**
>
> - 출시 점검표의 질문마다 실제 사고의 근거를 요구하고, 단계로 나눠 연다는 것: [Google SRE Book, Reliable Product Launches at Scale](https://sre.google/sre-book/reliable-product-launches/)
> - 새 기술의 값과 "새것 없이 풀 수 없나"라는 질문: [Dan McKinley, Choose Boring Technology](https://mcfunley.com/choose-boring-technology)
> - 처음에는 하나로 시작하기: [Martin Fowler, MonolithFirst](https://martinfowler.com/bliki/MonolithFirst.html)
> - 코드를 일부러 바꿔 시험을 시험하기: [PIT Mutation Testing](https://pitest.org/)
>
> **{{57}}**
>
> - 소비자의 신호가 끊긴 뒤 자리를 넘기기까지의 시간과 기본값 45초: [Apache Kafka, Consumer Configs](https://kafka.apache.org/documentation/#consumerconfigs_session.timeout.ms)
> - 한 번 이상 전달될 때 중복을 업무에서 가리기: [Microservices.io, Idempotent Consumer](https://microservices.io/patterns/communication-style/idempotent-consumer.html)
>
> **{{58}}**
>
> - 첫 재난 훈련에서 드러난 것과 작게 시작하라는 권고: [Kripa Krishnan, Weathering the Unexpected, ACM Queue](https://queue.acm.org/detail.cfm?id=2371516)
> - 복구의 길을 자주 밟고 정한 시간과 상태로 돌아오는지 확인하기: [AWS Well-Architected, REL13-BP03](https://docs.aws.amazon.com/wellarchitected/latest/framework/rel_planning_for_recovery_dr_tested.html)
> - 소비자를 멈춘 뒤 때를 정해 읽은 자리를 되감는 법: [Apache Kafka, Basic Kafka Operations](https://github.com/apache/kafka/blob/4.2.0/docs/operations/basic-kafka-operations.md)
>
> **{{59}}**
>
> - 결정 하나를 한두 쪽으로 남기고, 바뀐 결정도 지우지 않기: [Michael Nygard, Documenting Architecture Decisions](https://www.cognitect.com/blog/2011/11/15/documenting-architecture-decisions)
> - 출시 점검의 질문마다 근거가 되는 사고가 있어야 한다는 것: [Google SRE Book, Reliable Product Launches at Scale](https://sre.google/sre-book/reliable-product-launches/)
> - 잠금을 쥔 채 멈췄다 깨어난 프로그램의 문제: [Martin Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html)
