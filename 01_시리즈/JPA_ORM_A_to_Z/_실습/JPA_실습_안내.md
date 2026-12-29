---
tags: [spring, database]
---
# JPA 실습 안내

[[JPA_학습_로드맵|학습 로드맵]] · [[JPA_연습문제|연습문제]]

> [!abstract] 명령 하나로 실험하고, 남은 기록을 읽어요
> 테스트가 일회용 DB를 띄우고, 실험을 돌리고, 결과를 `기록/` 폴더에 적은 다음 DB를 지워요. 따로 설치할 DB는 없어요.

## 준비물 ^lab-need

| 준비물 | 확인하는 명령 | 이렇게 나오면 돼요 |
|---|---|---|
| Java 21 | `java -version` | `21`로 시작해요. 다른 버전이면 Gradle이 21을 찾다가 멈출 수 있어요 |
| Docker | `docker version` | `Server` 부분도 보여야 해요. 없으면 Docker가 꺼진 거예요 |
| 인터넷 | - | 처음 한 번 라이브러리와 DB 이미지를 받아요 |

Gradle은 설치하지 않아도 돼요. 폴더에 든 `gradlew`가 알맞은 버전을 받아요.

## 첫 실행 ^lab-first

`_실습` 폴더에서 실행해요.

```bash
./gradlew :core:test --tests '*Ch00*'
```

- `:core:test`는 `core` 모듈의 테스트만 돌리라는 뜻이에요.
- `--tests '*Ch00*'`은 이름에 `Ch00`이 든 것만 고르라는 뜻이에요. **숫자만 바꾸면** 다른 장의 실험이 돼요.
- Windows에서는 `./gradlew` 대신 `gradlew.bat`을 써요. 이 파일은 넣어 두었지만 **Windows에서 직접 돌려 보지는 못했어요.**

`BUILD SUCCESSFUL`이 나오면 `기록/mysql/00-A1.txt`를 여세요. 책에 접혀 있던 실행 기록이에요.

## 바꿔 가며 쓰는 명령 ^lab-commands

| 하고 싶은 일 | 명령 |
|---|---|
| 한 장의 실험 | `./gradlew :core:test --tests '*Ch24*'` |
| 실험 하나만 | `./gradlew :core:test --tests '*Ch00RenameTest.a2*'` |
| PostgreSQL로 | 끝에 `-Pdb=postgres` |
| 전부 | `./gradlew test --continue` |
| 속도 재기만(오래 걸려요) | `./gradlew :measure:test` |
| 띄워 둔 DB로 빠르게 되풀이 | `docker compose up -d` 다음, 끝에 `-PdbHost=localhost` |
| 띄운 DB 치우기 | `docker compose down -v` |

기록은 DB마다 `기록/mysql`과 `기록/postgres`에 나뉘어요. 다시 실행하면 **덮어써요.** 책의 값과 비교하려면 먼저 폴더를 복사해 두세요. 시간을 잰 기록은 컴퓨터마다 달라요.

> [!warning] 실습 전용 DB에만 연결하세요
> 테스트는 시작할 때마다 표의 자료를 지우고 다시 넣어요. 어떤 실험은 표까지 새로 만들어요. `compose.yaml`의 비밀번호도 실습용이에요. 운영 DB의 주소를 넣으면 안 돼요.

## 모듈 일곱 개 ^lab-modules

| 모듈 | 들어 있는 것 | 따로 둔 이유 |
|---|---|---|
| `core` | 돌멩이 서비스의 엔티티, 저장소, 서비스, API | 책 전체가 쓰는 기본 코드예요 |
| `variants` | 다른 매핑과 일부러 실패하는 예제 | 같은 표를 다르게 매핑한 엔티티가 섞이지 않아요 |
| `enhanced` | 바이트코드 향상을 켠 예제 | 켜면 모듈의 엔티티가 모두 바뀌어요 |
| `querydsl` | Querydsl 검색 | 이 모듈이 실패해도 나머지는 돌아요 |
| `kotlin` | 코틀린 엔티티, 플러그인을 켬 | 자바와 비교해요 |
| `kotlin-plain` | 같은 엔티티, 플러그인을 끔 | 켰을 때와 비교해요 |
| `measure` | 10만 건을 만들고 재는 코드 | 오래 걸려서 필요할 때만 돌려요 |

표를 만드는 SQL은 `core/src/main/resources/db/migration`, 처음 자료는 `db/seed`에 있어요. `JoinCheck.java`는 DB 없이 `java JoinCheck.java`로 돌아가는 작은 검산 프로그램이에요([[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32|32장]]).

## 화면 없이 API 불러 보기 ^lab-app

앱을 직접 켜 보고 싶을 때만 해요. 터미널 하나에서 DB와 앱을 켜요.

```bash
docker compose up -d
./gradlew :core:bootRun
```

`Started PebbleApplication`이 보이면 표가 만들어진 거예요. 다른 터미널에서 처음 자료를 넣고 불러요.

```bash
cat core/src/main/resources/db/seed/*.sql | docker compose exec -T mysql mysql -upebble -ppebble --default-character-set=utf8mb4 pebble
curl 'http://localhost:8080/tenants/A/rentals?day=2026-05-18&limit=3'
curl -X POST http://localhost:8080/tenants/A/bikes/B17/approvals -H 'X-Lab-Rider: U1' -H 'Idempotency-Key: k1'
```

- `rentals`를 부르는 명령은 A 지역의 5월 18일 대여를 세 건까지 보여 줘요. `A`, `day`, `limit`을 바꿔 보세요.
- `approvals`를 부르는 명령은 자전거 B17을 빌려요. **그대로 한 번 더 실행하면** 같은 승인 번호가 돌아와요. `k1`을 `k2`로 바꾸면 이미 빌린 자전거라 409가 돌아와요.
- `X-Lab-Rider`는 로그인을 흉내 낸 실습용 머리말이에요. 실제 서비스에서는 로그인 정보로 바꿔야 해요.

끝나면 앱은 `Ctrl+C`, DB는 `docker compose down -v`로 치워요.

## 막히면 여기부터 ^lab-trouble

| 보이는 것 | 까닭 | 할 일 |
|---|---|---|
| `Could not find a valid Docker environment` | Docker가 꺼져 있어요 | Docker를 켜고 `docker version`에서 `Server`를 확인해요 |
| `Cannot find a Java installation … languageVersion=21` | Java 21이 없어요 | 21을 설치하고 `java -version`을 다시 봐요 |
| `기록/`의 파일 이름이 `??`로 보이거나, `java JoinCheck.java`가 파일을 못 찾아요 | 폴더와 파일 이름이 한글인데 터미널의 글자 방식이 UTF-8이 아니에요 | `export LC_ALL=C.UTF-8`을 먼저 실행해요. macOS는 보통 그대로 돼요 |
| `port is already allocated` | 33306이나 35432를 다른 프로그램이 써요 | `compose.yaml`의 앞쪽 숫자를 바꿔요. `-PdbHost`는 원래 포트만 찾으니 그때는 빼고 돌려요 |
| IDE에서 `QRental`이 빨간색 | Q 타입이 아직 안 만들어졌어요 | `./gradlew :querydsl:compileJava`를 한 번 실행해요 |
| 잠금 실험이 10초 멈춰요 | 고장이 아니에요. 기다리는 시간을 보는 실험이에요 | 기다려요 |
| `Ch31ContainerTest`를 건너뛰어요 | `-PdbHost`를 쓰면 일부러 건너뛰어요 | 그 옵션 없이 돌려요 |

## 장마다 돌리는 테스트 ^lab-map

| 장 | 모듈 | 테스트 |
|---|---|---|
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]] | `:core` | `Ch00RenameTest` |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01\|01장]] | `:core` | `Ch01JdbcAndJpaTest` |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-02\|02장]] | `:core` | `Ch02LayersTest`<br>`Ch02LazyConnectionTest` |
| [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03\|03장]] | `:core` | `Ch03ObserveTest` |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]] | `:core` | `Ch04IdentityTest` |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]] | `:core`, `:variants` | `Ch05SaveTest`<br>`Ch05NewDetectionTest` |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] | `:core`, `:variants`, `:enhanced` | `Ch06FlushTest`<br>`Ch06WriteTest`<br>`EnhancementTest` |
| [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]] | `:core`, `:variants` | `Ch07ClearTest`<br>`Ch07StaleMergeTest` |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] | `:variants` | `Ch08EntityTest` |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] | `:variants` | `Ch09IdTest` |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]] | `:core`, `:variants` | `Ch10CompositeKeyTest`<br>`Ch10KeyVariantsTest` |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] | `:core`, `:variants` | `Ch11FeeAndMidnightTest`<br>`Ch11TimeTest`<br>`Ch11ValueTest` |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]] | `:variants` | `Ch12OwnerTest` |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-13\|13장]] | `:core`, `:variants` | `Ch13TenantJoinTest`<br>`Ch13CompositeFkTest` |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] | `:variants` | `Ch14LifecycleTest` |
| [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] | `:variants` | `Ch15StructureTest` |
| [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] | `:core`, `:variants` | `Ch16JpqlTest`<br>`Ch16PathTest` |
| [[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]] | `:core`, `:variants` | `Ch17DerivedTest`<br>`Ch17RepositoryTest` |
| [[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]] | `:core` | `Ch18ProjectionTest` |
| [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] | `:core`, `:querydsl` | `Ch19SearchTest`<br>`QuerydslSearchTest` |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] | `:core`, `:variants`, `:enhanced` | `Ch20LazyTest`<br>`Ch20ProxyTest`<br>`EnhancementTest` |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]] | `:core`, `:variants` | `Ch21CountTest`<br>`Ch21CacheTest` |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] | `:core`, `:variants` | `Ch22FetchTest`<br>`Ch22CollectionsTest` |
| [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] | `:core`, `:variants` | `Ch23PageTest`<br>`Ch23FetchLimitTest` |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]] | `:core` | `Ch24RollbackTest` |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] | `:core` | `Ch25PropagationTest` |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] | `:core` | `Ch26VersionTest` |
| [[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]] | `:core`, `:variants` | `Ch27BulkTest`<br>`Ch27DeleteTest` |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] | `:variants` | `Ch28BatchTest` |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] | `:core`, `:variants` | `Ch29OsivClosedTest`<br>`Ch29OsivOpenTest`<br>`Ch29QueryCacheTest` |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] | `:kotlin`, `:kotlin-plain`, `:variants` | `Ch30KotlinTest`<br>`Ch30PlainKotlinTest`<br>`Ch30AuditTest`<br>`Ch30MigrationTest`<br>`Ch30SoftDeleteTest` |
| [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] | `:core`, `:variants` | `Ch31ContainerTest`<br>`Ch31DataJpaTest`<br>`Ch31TestStylesTest`<br>`Ch31H2Test` |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] | `:core` | `Ch32StatsTest` |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] | `:measure` | `Ch33IndexTest`<br>`Ch33InsertTest`<br>`Ch33ListTest`<br>`Ch33SpeedTest` |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] | `:core` | `Ch34ConditionalTest`<br>`Ch34LockingTest`<br>`Ch34VersionTest` |
| [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35\|35장]] | `:core`, `:measure` | `Ch35JudgeTest`<br>`Ch35MoveTest` |

연습문제의 답은 `Exercise`로 시작하는 테스트에 있어요. 모든 관측은 `core/src/testFixtures`의 `SqlTrace`가 JDBC 층에서 적어요. 무엇을 세고 무엇을 세지 않는지는 [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03|03장]]에서 설명했어요.
