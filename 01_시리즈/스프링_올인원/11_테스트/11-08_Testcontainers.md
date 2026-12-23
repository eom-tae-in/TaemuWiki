---
id: "11-08"
title: "Testcontainers 2와 @ServiceConnection"
part: "11 테스트"
track: "테스트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Boot 4.2 · Testcontainers 2.0 (예제는 Boot 4.2.1 · Testcontainers 2.0.5 · Docker 29.10 · PostgreSQL 17 · Redis 8 · Kafka 4.2에서 실행 확인)"
tags: [spring, spring/test]
---

# 11-08. Testcontainers 2와 @ServiceConnection

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 진짜 DB·Redis·Kafka로 테스트하려면?
>
> 이 장을 마치면,
> - 진짜 PostgreSQL을 띄우는 리포지토리 테스트를 쓸 수 있어요
> - `@ServiceConnection`이 **무엇을 대신해 주는지** 설명할 수 있어요
> - 테스트 클래스가 많아져도 컨테이너를 **한 번만** 띄울 수 있어요
> - 로컬 개발 서버도 같은 컨테이너로 켤 수 있어요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐시]], [[11-07_데이터_계층_테스트|11-07 데이터 계층 테스트]] · 📌 기준 Testcontainers 2.0 · Spring Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: Testcontainers는 테스트가 시작될 때 **진짜 DB를 도커로 띄우고**, 끝나면 치워요. `@ServiceConnection`은 그때마다 바뀌는 주소와 비밀번호를 **알아서 연결**해 줘요.

🗺 **지금 어디쯤?** `테스트` › `11 테스트` › **진짜 의존 서비스** — [[11-07_데이터_계층_테스트|11-07]]까지는 H2로도 됐어요. 이제 운영과 같은 DB로 확인할 차례예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **이미지 / 컨테이너** | 프로그램을 담은 포장 / 그 포장을 풀어 실행 중인 것 |
| **Testcontainers** | 자바 코드에서 컨테이너를 켜고 끄는 라이브러리 |
| **`@ServiceConnection`** | 컨테이너의 접속 정보를 Boot 설정에 이어 주는 애노테이션 |
| **Ryuk** | 테스트가 갑자기 죽어도 남은 컨테이너를 치우는 청소 컨테이너 |
| **싱글톤 컨테이너** | 테스트 전체가 함께 쓰는 하나의 컨테이너 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

H2로 테스트하고 PostgreSQL로 운영하면 **둘의 차이**가 전부 사각지대예요.

```sql
insert into menu(id, name, price) values (…)
on conflict (name) do update set price = excluded.price      -- PostgreSQL 문법
```

그렇다고 공용 테스트 DB를 하나 두면 서로의 데이터가 섞이고, "내 컴퓨터에서는 되는데"가 시작돼요.

**해결 아이디어**: 테스트마다 **새것이고 진짜인** DB를 하나 주자. 도커 덕분에 1초 남짓이면 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 새 레시피를 시험할 때, 장난감 주방(H2)이 아니라 **본점과 같은 기계가 실린 푸드 트럭**을 불러요. 시험이 끝나면 트럭째 돌려보내요.
>
> 트럭은 매번 **다른 자리**에 서요. `@ServiceConnection`은 도착한 자리를 직원에게 알려 주는 무전기예요.
>
> **비유와 실제가 다른 점**: 트럭은 부를 때마다 몇 초가 들어요. 그래서 시험 하나마다 부르지 않고, **하루 종일 한 대를 세워 두고** 나눠 써요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 `@ServiceConnection`이 하는 일

```mermaid
flowchart LR
    C["PostgreSQLContainer<br/>localhost:32775 (매번 바뀜)"] --> S["@ServiceConnection"]
    S --> D["JdbcConnectionDetails 빈"]
    D --> A["DataSource 자동 구성"]
    P["spring.datasource.url"] -.->|"ConnectionDetails가 있으면 안 씀"| A
```

컨테이너는 **남는 포트**를 아무거나 받아요. 예전에는 그 주소를 `@DynamicPropertySource`로 손수 옮겨 적었어요. 지금은 Boot가 컨테이너 종류를 보고 알맞은 `ConnectionDetails` 빈을 만들어요([[05-05_자동_구성의_원리|05-05]]).

### 4.2 누가 컨테이너를 켜고 끌까

| 방식 | 켜고 끄는 주체 | 수명 | 추천 |
|---|---|---|---|
| `@Bean` + `@ServiceConnection` | **스프링 컨텍스트** | 컨텍스트와 같음 | ⭐ 기본 |
| `static` 필드 + `static {}` 에서 `start()` | 우리 코드 | JVM이 끝날 때까지 | 여러 컨텍스트가 함께 쓸 때 |
| `@Testcontainers` + `@Container` | JUnit 확장 | **테스트 클래스 하나** | 클래스가 하나뿐일 때만 |

---

## 5. 🟡 코드로 보기

### 5.1 준비물 (실행 확인)

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-testcontainers</artifactId><scope>test</scope></dependency>
<dependency><groupId>org.testcontainers</groupId><artifactId>testcontainers-postgresql</artifactId><scope>test</scope></dependency>
<dependency><groupId>org.testcontainers</groupId><artifactId>testcontainers-kafka</artifactId><scope>test</scope></dependency>
```

버전은 Boot가 관리해요. 물론 도커가 켜져 있어야 해요.

### 5.2 컨테이너를 한곳에 모으기 (실행 확인)

```java
@TestConfiguration(proxyBeanMethods = false)
class Containers {
    @Bean @ServiceConnection
    PostgreSQLContainer postgres() { return new PostgreSQLContainer("postgres:17-alpine"); }

    @Bean @ServiceConnection
    KafkaContainer kafka() { return new KafkaContainer("apache/kafka:4.2.1"); }

    @Bean @ServiceConnection(name = "redis")                    // 전용 클래스가 아니면 이름을 꼭 적기
    GenericContainer<?> redis() { return new GenericContainer<>("redis:8-alpine").withExposedPorts(6379); }
}

@SpringBootTest
@Import(Containers.class)
class OrderFlowTest { /* DB에 저장, Redis에 집계, Kafka로 발행까지 진짜로 */ }
```

접속 설정은 **한 줄도 없어요**. 두 테스트 클래스로 돌려 보니 컨텍스트가 하나였고, 세 컨테이너도 한 번씩만 떴어요. [[11-03_TestContext_프레임워크|11-03]]의 컨텍스트 캐시가 컨테이너까지 아껴 줘요.

대신 데이터는 이어져요. 두 번째 클래스에서 메뉴 개수가 2였어요. 정리는 우리 몫이에요.

### 5.3 진짜 DB로 리포지토리 테스트 (실행 확인)

```java
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create")      // 함정 2 참고
@Import(Containers.class)
class MenuRepositoryTest {
    @Autowired MenuRepository menus;

    @Test
    void 같은_이름이면_가격만_바꾼다() {
        menus.upsert("라떼", 4500);
        menus.upsert("라떼", 5000);                                      // on conflict … do update
        assertThat(menus.findAll()).singleElement().extracting("price").isEqualTo(5000);
    }
}
```

[[11-07_데이터_계층_테스트|11-07]]의 내장 DB 바꿔치기는 일어나지 않았어요. 연결된 DB는 `PostgreSQL 17.12`였어요. `@ServiceConnection`이 붙은 연결은 "테스트용으로 준비한 것"으로 보고 건드리지 않아요.

### 5.4 로컬 개발에도 같은 컨테이너 (실행 확인)

`src/test/java`에 실행용 클래스를 하나 둬요.

```java
public class TestCafeApplication {
    public static void main(String[] args) {
        SpringApplication.from(CafeApplication::main).with(Containers.class).run(args);
    }
}
```

DB를 설치하지 않은 새 동료도 이 `main`만 실행하면 앱이 떠요. `./gradlew bootTestRun`이나 `./mvnw spring-boot:test-run`으로도 돼요.

> [!example] 🧪 직접 해보기
> 1. 테스트가 도는 동안 다른 터미널에서 `docker ps`를 쳐 보세요. `ryuk`은 무엇일까요?
> 2. `redis()`에서 `name = "redis"`를 지우고 오류 문구를 읽어 보세요.
> 3. `spring.testcontainers.beans.startup=parallel`을 켜고 시작 로그의 시각을 비교해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "컨테이너를 쓰면 테스트가 너무 느려진다"
> ✅ 이미지를 받은 뒤에는 PostgreSQL이 **약 1.1초**, Redis가 0.3초에 떴어요. 느린 스위트의 범인은 보통 **클래스마다 새로 띄우는 것**이에요.

> [!failure] ❌ 오해 2: "`@ServiceConnection`을 쓰면 `application.yml`의 URL과 섞인다"
> ✅ `ConnectionDetails` 빈이 있으면 접속 정보는 거기서만 와요. 풀 크기 같은 나머지 설정은 그대로 적용돼요.

> [!failure] ❌ 오해 3: "`withReuse(true)`면 언제나 재사용된다"
> ✅ 컴퓨터마다 `~/.testcontainers.properties`에 `testcontainers.reuse.enable=true`(또는 환경 변수 `TESTCONTAINERS_REUSE_ENABLE=true`)도 켜야 해요. 켰더니 두 번째 실행이 **같은 컨테이너, 이어진 데이터**였고, 끄니 새 컨테이너였어요. 실험 기능이고 CI용이 아니에요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 첫 클래스는 통과, 둘째 클래스는 `Connection refused`
> **증상**: 공통 부모에 `@Testcontainers`와 `@Container static`을 뒀더니, 혼자 돌리면 되고 함께 돌리면 실패해요.
> ```text
> PSQLException: Connection to localhost:32771 refused.
> ```
> **원인**: JUnit 확장은 **클래스가 끝날 때 컨테이너를 꺼요**. 그런데 스프링은 컨텍스트를 캐시해 두고 다음 클래스에 다시 줘요. 그 안의 커넥션 풀은 꺼진 포트를 보고 있어요.
> **해결**: 5.2처럼 컨테이너를 **빈으로** 만들어 컨텍스트와 수명을 맞춰요. 부모 클래스를 꼭 써야 하면 `@Container`를 빼고 `static { pg.start(); }`로 켜요. 이 두 방식은 두 클래스 모두 통과했어요.

> [!warning] ⚠️ 함정 2: `relation "menu" does not exist`
> **증상**: H2에서는 되던 `@DataJpaTest`가 PostgreSQL로 바꾸자 테이블이 없대요.
> **원인**: `ddl-auto`의 기본값은 내장 DB일 때만 `create-drop`이고, 진짜 DB면 `none`이에요.
> **해결**: Flyway나 Liquibase가 있으면 그게 테이블을 만들어요([[08-14_DB_마이그레이션|08-14]]). **마이그레이션 스크립트까지 테스트되는** 가장 좋은 길이에요. 없으면 테스트에서만 `ddl-auto=create`를 줘요.

> [!warning] ⚠️ 함정 3: `No ConnectionDetails found for source '… Bean 'redis' …'`
> **증상**: `GenericContainer`를 빈으로 등록했더니 시작하지 못해요.
> **원인**: 빈 메서드에서는 Boot가 컨테이너 객체를 만들기 전에 종류를 정해야 해요. `GenericContainer`라는 타입만으로는 알 수 없어요.
> **해결**: 오류 문구가 알려 주는 대로 `@ServiceConnection(name = "redis")`를 적어요.

> [!warning] ⚠️ 함정 4: 이미지 태그에 `latest`
> **증상**: 아무것도 안 바꿨는데 어느 날 CI가 실패해요.
> **해결**: **운영과 같은 버전**으로 고정해요. 그게 이 도구를 쓰는 이유예요.

**CI에서는**
- GitHub Actions의 `ubuntu` 러너처럼 도커가 있는 곳이면 추가 설정이 거의 없어요. 빌드가 컨테이너 안에서 돈다면 도커 소켓을 넘겨주거나 Docker-in-Docker가 필요해요.
- 도커가 없으면 이렇게 알려 줘요: `Could not find a valid Docker environment for Testcontainers.`
- 이미지 받기 제한에 걸리면 사내 레지스트리나 미러를 써요.

**베스트 프랙티스 정리**
- 컨테이너는 `Containers` 설정 **한 곳**에만 정의하고 테스트와 로컬 실행이 함께 써요.
- 모든 테스트를 컨테이너로 바꾸지 않아요. 계산은 단위 테스트, 컨트롤러는 슬라이스 테스트 그대로예요.
- 컨테이너가 여럿이면 `spring.testcontainers.beans.startup=parallel`을 켜요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 빈으로 만들면 누가 `start()`를 부를까 (펼치기)
> `TestcontainersLifecycleBeanPostProcessor`라는 빈 후처리기예요([[02-12_컨테이너_확장_포인트|02-12]]). `Startable`인 빈이 처음 만들어지는 순간, 다른 `Startable` 빈도 **모두 모아서** 한꺼번에 켜요. 그래서 병렬 시작이 가능해요.
>
> 순차 모드에서는 Redis가 다 뜬 뒤 PostgreSQL을 만들기 시작했고, 병렬 모드에서는 두 컨테이너의 생성 로그가 1ms 차이였어요. PostgreSQL 하나가 제일 오래 걸려서 전체 시간은 6.0초와 5.7초로 큰 차이가 없었어요. 무거운 컨테이너가 여럿일 때 효과가 커요.
>
> 끌 때는 재사용 컨테이너인지 확인하고 건너뛰어요.
>
> 📁 `org/springframework/boot/testcontainers/lifecycle/TestcontainersLifecycleBeanPostProcessor.java`

> [!info]- 🔬 소스 코드로 확인 2 — 어떤 컨테이너가 어떤 연결이 되나 (펼치기)
> 실행한 컨텍스트에서 `ConnectionDetails` 빈을 꺼내 보니 이랬어요.
>
> | 컨테이너 빈 | 만들어진 `ConnectionDetails` |
> |---|---|
> | `postgres` | `JdbcContainerConnectionDetails` |
> | `redis` | `RedisContainerConnectionDetails` |
> | `kafka` | `ApacheKafkaContainerConnectionDetails` |
>
> 각각을 만드는 `ContainerConnectionDetailsFactory`가 기술별 모듈에 들어 있어요. 지원하지 않는 서비스라면 `DynamicPropertyRegistrar` 빈으로 프로퍼티를 직접 넣어요.
>
> 📁 `org/springframework/boot/testcontainers/service/connection/ContainerConnectionDetailsFactory.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Boot 3.1 | `@ServiceConnection`, `SpringApplication.from(…)` | 접속 정보를 옮겨 적지 않음 |
> | **Testcontainers 2.0** (Boot 4.0부터) | 모듈 이름에 `testcontainers-` 접두사, 클래스 패키지 이동, JUnit 4 의존 제거 | 아래 표 |
> | Boot 4.1 | 도커를 못 찾을 때의 실패 분석, RabbitMQ Streams 연결 | 알아보기 쉬운 오류 |

**1.x에서 2.0으로 올릴 때**

| | 1.x | 2.0 |
|---|---|---|
| 의존성 | `org.testcontainers:postgresql` | `org.testcontainers:testcontainers-postgresql` |
| JUnit 확장 | `org.testcontainers:junit-jupiter` | `org.testcontainers:testcontainers-junit-jupiter` |
| 클래스 | `…containers.PostgreSQLContainer<?>` | `…postgresql.PostgreSQLContainer` (제네릭 없음) |

옛 클래스도 2.0.5에 `@Deprecated`로 남아 있어요. import만 잘못 골라도 컴파일은 되니 자동 완성할 때 패키지를 확인해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 운영과 같은 DB를 테스트마다 새것으로.
> - 컨테이너는 `@Bean` + `@ServiceConnection`으로 한곳에.
> - `@Container` + 컨텍스트 캐시 = `Connection refused`.
> - 진짜 DB에서는 `ddl-auto` 기본값이 `none`.
> - `GenericContainer`에는 이름을 적어요.
> - 🔑 **한 문장 암기**: "**컨테이너의 수명은 컨텍스트의 수명에 맞춘다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[05-05_자동_구성의_원리|05-05 자동 구성]], [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐시]], [[08-14_DB_마이그레이션|08-14 DB 마이그레이션]]
- 이 장과 이어지는 개념: [[11-11_빠르고_안정적인_테스트|11-11 빠르고 안정적인 스위트]], [[17-04_Kafka_기초|17-04 Kafka]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `Containers`를 가져다 쓰는 테스트 클래스가 30개예요. 그중 5개는 서로 다른 `@MockitoBean`을 써요. PostgreSQL은 몇 번 뜰까요?

> [!success]- 정답과 해설
> 최대 6번이에요. 목이 없는 25개가 컨텍스트 하나를 함께 쓰고, 나머지 5개는 각각 다른 컨텍스트를 만들어요. 컨테이너가 빈이라 컨텍스트 수만큼 떠요. 목을 줄이거나([[11-05_테스트_대역_MockitoBean|11-05]]), 싱글톤 컨테이너로 바꾸면 한 번으로 줄어요.

**문제 2. (디버깅)** `@Testcontainers`를 붙인 클래스가 10개예요. IDE에서 하나씩은 모두 통과하는데 CI에서는 두 번째부터 전부 실패해요. 원인을 한 문장으로 말해 보세요.

> [!success]- 정답과 해설
> 첫 클래스가 끝나며 컨테이너가 꺼졌는데, 캐시된 컨텍스트가 꺼진 포트를 가리키는 풀을 그대로 다시 줬기 때문이에요. 컨테이너를 빈으로 옮기면 해결돼요. `@DirtiesContext`로 컨텍스트를 매번 버려도 통과는 하지만, 클래스마다 앱과 DB를 새로 띄우게 돼요.

**문제 3. (판단하기)** 팀장이 "이제 H2는 없애고 모든 테스트를 컨테이너로 하자"고 해요. 어떻게 답할까요?

> [!success]- 정답과 해설
> DB를 쓰는 테스트에서 H2를 없애는 것은 찬성이에요. 운영과 다른 DB는 확인의 가치가 떨어지니까요. 하지만 DB가 필요 없는 테스트까지 컨테이너를 띄울 이유는 없어요. 도커가 없는 환경에서도 단위 테스트는 돌아야 하고요. 테스트를 태그로 나눠 두면 좋아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. H2 대신 Testcontainers를 쓰는 이유는 무엇인가요?
> H2는 호환 모드가 있어도 문법, 자료형, 락과 격리 수준의 동작이 운영 DB와 다릅니다. Testcontainers로 운영과 같은 버전의 DB를 띄우면 네이티브 쿼리와 마이그레이션 스크립트까지 검증할 수 있습니다. 공용 테스트 DB와 달리 매번 새로 만들어지므로 데이터가 섞이지 않습니다.

> [!question]- Q. @ServiceConnection은 어떻게 동작하나요?
> 컨테이너의 종류나 이름에 맞는 ConnectionDetails 빈을 등록합니다. Boot의 자동 구성은 ConnectionDetails 빈이 있으면 프로퍼티 대신 그 값으로 연결을 만들기 때문에, 매번 바뀌는 호스트와 포트를 직접 설정할 필요가 없습니다.
> ↳ **꼬리 질문**: @DynamicPropertySource와의 차이는요? → 그쪽은 프로퍼티 이름과 값을 직접 등록하는 방식이라 전용 지원이 없는 서비스에도 쓸 수 있습니다.

> [!question]- Q. 테스트 클래스가 많을 때 컨테이너 시작 비용은 어떻게 줄이나요?
> 컨테이너를 스프링 빈으로 정의해 컨텍스트 캐시와 함께 재사용하고, 컨텍스트 종류가 늘지 않도록 테스트 설정을 통일합니다. 컨텍스트가 여럿이라면 정적 필드로 한 번만 시작하는 싱글톤 패턴을 쓰고, 컨테이너가 여러 개면 병렬로 시작합니다.

---

## ✅ 셀프 체크

- [ ] 컨테이너를 빈으로 정의하고 테스트에서 가져다 쓸 수 있다
- [ ] `@Container`와 컨텍스트 캐시가 충돌하는 이유를 설명할 수 있다
- [ ] 진짜 DB에서 테이블이 안 만들어지는 이유를 안다
- [ ] 1.x 코드를 2.0으로 옮길 때 바꿀 것을 안다

## 📚 참고 자료

- [Spring Boot 레퍼런스: Testcontainers](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html) · [Testcontainers for Java](https://java.testcontainers.org/)(수명 직접 관리, 재사용, CI 패턴)
- 소스 대조: `spring-boot-testcontainers` 4.2.1 — `TestcontainersLifecycleBeanPostProcessor`, `ServiceConnection`, `DockerEnvironmentNotFoundFailureAnalyzer`
- 2.0의 모듈 이름과 패키지는 Maven 저장소의 1.21.4와 2.0.5 산출물을 비교해 확인했어요
- 실행 확인(Docker 29.10): 업서트, 세 컨테이너 연결, `@Container`의 실패, 싱글톤, 재사용, 병렬 시작, 로컬 실행, 이름 빠뜨림, 도커를 끈 상태
- 걸린 시간은 이미지를 이미 받은 상태에서 한 번씩 잰 값이에요. CI 설정과 `bootTestRun`, `test-run` 명령은 실행하지 않았어요

---

⬅️ 이전: [[11-07_데이터_계층_테스트|11-07 데이터 계층 테스트와 트랜잭션 롤백의 함정]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-09_계약_테스트와_문서|11-09 계약 테스트와 문서 테스트]]
