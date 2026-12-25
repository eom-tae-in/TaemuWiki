---
tags: [java, spring, testing]
---
# 기준 코드 27개 ^base-top

[[SA_학습_로드맵|학습 로드맵]] · 돌리는 법: [[SA_실습_안내|실습 안내]] · 돌린 결과: [[SA_검증_기록과_참고자료#^vf-lab09|검증 기록]]

**이 책이 처음부터 끝까지 고쳐 보고 어겨 보는 작은 앱이에요. 모듈은 셋(대여, 보상, 전달), DB는 둘, 시험은 열다섯이에요.**

![[sa-p6_지금_우리_시스템.svg]]

- 파일은 `_실습/lab09/`에 **지시서에 적힌 그대로** 있어요. 이 노트의 코드도 그 파일을 그대로 실은 거예요.
- 화면(HTTP)이 없어요. 시험이 앱을 켜고 끄고 물어봐요. 화면이 있는 앱은 통합 프로젝트([[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-60|60장]])예요.
- 처음 읽는다면 아래의 **읽는 차례**대로 여섯 개만 보세요.

## 읽는 차례 ^base-order

| 차례 | 파일 | 볼 것 |
|---:|---|---|
| 1 | `RentalReturned` | 반납이 끝났다는 사실에 무엇이 있고 **무엇이 없나**(점수) |
| 2 | `CloseRental` | 반납과 보낼 일이 한 트랜잭션에 있어요 |
| 3 | `Relay` | 꺼내고, 넘기고, 확인하는 세 줄 |
| 4 | `PostReward` | 받은 기록, 겹침 확인, 지급이 한 트랜잭션에 있어요 |
| 5 | `rewards.sql` | 두 번을 막는 마지막 열쇠 |
| 6 | `FlowTest` | 위의 다섯이 정말 그런지 묻는 열한 가지 |

## 스물일곱 개의 할 일 ^base-files

`src/main/java` 같은 앞부분은 줄였어요.

**첫 실험과 빌드 파일**

| 파일 | 하는 일 |
|---|---|
| `quick/FirstChange.java` | 처리한 시각과 반납한 시각을 넣어 봐요. 이 책의 첫 실험이에요([[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-00\|00장]]) |
| `pom.xml` | 빌드 하나로 모듈 셋을 묶어요. 버전도 여기 있어요([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21\|21장]]) |
| `ride/RideApp.java` | 스프링에게 모듈의 시작점을 알려요. 켜는 `main`은 없고 시험이 켜요([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22\|22장]]) |

**대여 모듈**

| 파일 | 하는 일 |
|---|---|
| `ride/rental/ReturnBike.java` | **공개**. 반납을 부탁하는 문([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20\|20장]]) |
| `ride/rental/RentalReturned.java` | **공개**. 반납이 확정됐다는 사실. 점수는 없어요([[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-32\|32장]]) |
| `ride/rental/PendingReturns.java` | **공개**. 아직 안 보낸 일을 묻고 확인하는 문([[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-33\|33장]]) |
| `ride/rental/domain/Rental.java` | 대여의 규칙. 이미 닫혔으면 새로 안 닫아요([[SA-4부_전술적_DDD와_일관성_경계#^sa-14\|14장]]) |
| `ride/rental/application/ReturnStore.java` | 대여가 필요로 하는 저장의 약속. 안쪽에 있어요([[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17\|17장]]) |
| `ride/rental/application/CloseRental.java` | 한 트랜잭션에서 읽고, 닫고, 보낼 일을 적어요([[SA-7부_영속성과_트랜잭션의_경계#^sa-26\|26장]]) |
| `ride/rental/adapter/JdbcReturns.java` | 약속을 SQL로 지켜요. 표의 모양은 여기만 알아요([[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17\|17장]], [[SA-7부_영속성과_트랜잭션의_경계#^sa-27\|27장]]) |
| `ride/rental/adapter/RentalConfig.java` | 대여의 부품을 이어요([[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18\|18장]]) |
| `rental.sql` | 대여가 주인인 표 둘([[SA-7부_영속성과_트랜잭션의_경계#^sa-24\|24장]]) |

**보상 모듈**

| 파일 | 하는 일 |
|---|---|
| `ride/rewards/Credits.java` | **공개**. 지급을 부탁하는 문과 세 가지 답([[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-35\|35장]]) |
| `ride/rewards/domain/ReturnPolicy.java` | 언제부터 몇 점인지. 단가를 바꿀 때 고치는 파일이에요([[SA-4부_전술적_DDD와_일관성_경계#^sa-15\|15장]]) |
| `ride/rewards/application/RewardBook.java` | 보상이 필요로 하는 원장의 약속([[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17\|17장]]) |
| `ride/rewards/application/PostReward.java` | 받은 기록과 지급을 한 커밋에. 내용이 다르면 거절([[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-34\|34장]], [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-35\|35장]]) |
| `ride/rewards/adapter/JdbcRewardBook.java` | 원장을 SQL로 지켜요([[SA-7부_영속성과_트랜잭션의_경계#^sa-24\|24장]]) |
| `ride/rewards/adapter/RewardConfig.java` | 보상의 부품과 DB를 이어요([[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18\|18장]]) |
| `rewards.sql` | 보상이 주인인 표 둘. 두 번을 막는 열쇠가 여기 있어요([[SA-7부_영속성과_트랜잭션의_경계#^sa-27\|27장]], [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-35\|35장]]) |

**전달**

| 파일 | 하는 일 |
|---|---|
| `ride/delivery/Relay.java` | 보낼 일을 꺼내 보상에 넘기고 확인해요([[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-33\|33장]], [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-34\|34장]]) |

**시험과 검사**

| 파일 | 하는 일 |
|---|---|
| `proof/ArchitectureTest.java` | 구조 시험 넷([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22\|22장]], [[SA-13부_아키텍처_검증과_운영_증거#^sa-48\|48장]]) |
| `proof/FlowTest.java` | 업무 시험 열하나([[SA-13부_아키텍처_검증과_운영_증거#^sa-49\|49장]]) |
| `check_changes.py` | 사본에 일부러 틀린 코드를 넣고 맞는 시험만 실패하는지 봐요([[SA-13부_아키텍처_검증과_운영_증거#^sa-48\|48장]]) |

**PostgreSQL 권한과 조회 화면**

| 파일 | 하는 일 |
|---|---|
| `ownership/RoleProbe.java` | 두 계정으로 남의 표를 읽고 써 봐요([[SA-7부_영속성과_트랜잭션의_경계#^sa-24\|24장]], [[SA-13부_아키텍처_검증과_운영_증거#^sa-50\|50장]]) |
| `ownership/run_pg.py` | 임시 PostgreSQL을 켜고 두 계정을 만들어요([[SA-13부_아키텍처_검증과_운영_증거#^sa-50\|50장]]) |
| `ownership/pg_suite.py` | DB만 PostgreSQL로 바꾼 사본에서 같은 15건을 돌려요([[SA-13부_아키텍처_검증과_운영_증거#^sa-49\|49장]]) |
| `projection.py` | 지갑 화면을 열두 가지 차례로 다시 만들어 봐요([[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-37\|37장]]) |

**공개**라고 적은 네 개만 다른 모듈이 쓸 수 있어요. 나머지는 자바로는 `public`이어도 구조 시험이 막아요.

## 전체 소스 ^base-source

제목을 누르면 펼쳐져요.

### 첫 실험과 빌드 파일의 소스 ^base-first

> [!note]- `quick/FirstChange.java`
> ```java src=lab09/quick/FirstChange.java whole
> import java.time.Instant;
> import java.util.function.ToIntFunction;
> 
> public class FirstChange {
>     static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
>     record Returned(String rental, Instant at) { }
> 
>     static int oldHandler(Instant processedAt) {
>         return processedAt.isBefore(CUT) ? 200 : 300;
>     }
> 
>     static int award(Returned event, ToIntFunction<Instant> policy) {
>         return policy.applyAsInt(event.at());
>     }
> 
>     public static void main(String[] args) {
>         var early = new Returned("R1", CUT.minusMillis(1));
>         var onTime = new Returned("R2", CUT);
>         ToIntFunction<Instant> published = at -> at.isBefore(CUT) ? 200 : 300;
>         ToIntFunction<Instant> alternative = at -> at.isBefore(CUT) ? 200 : 350;
>         int wrong = oldHandler(CUT.plusSeconds(60));
>         int correct = award(early, published);
>         int now = award(onTime, published);
>         int proposed = award(onTime, alternative);
>         if (wrong != 300 || correct != 200 || now != 300 || proposed != 350)
>             throw new AssertionError("check the policy boundary");
>         System.out.printf("late R1: processed=%d returned=%d%n", wrong, correct);
>         System.out.printf("at cutoff R2: published=%d alternative=%d%n", now, proposed);
>     }
> }
> ```

> [!note]- `pom.xml`
> ```xml src=lab09/pom.xml whole
> <project xmlns="http://maven.apache.org/POM/4.0.0"
>     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
>     xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
>   <modelVersion>4.0.0</modelVersion>
>   <parent>
>     <groupId>org.springframework.boot</groupId>
>     <artifactId>spring-boot-starter-parent</artifactId>
>     <version>4.1.3</version>
>     <relativePath/>
>   </parent>
>   <groupId>study</groupId>
>   <artifactId>ride-boundaries</artifactId>
>   <version>1.0.0</version>
>   <properties>
>     <java.version>21</java.version>
>   </properties>
>   <dependencies>
>     <dependency>
>       <groupId>org.springframework.boot</groupId>
>       <artifactId>spring-boot-starter</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework</groupId>
>       <artifactId>spring-jdbc</artifactId>
>     </dependency>
>     <dependency>
>       <groupId>com.h2database</groupId>
>       <artifactId>h2</artifactId>
>       <scope>runtime</scope>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.boot</groupId>
>       <artifactId>spring-boot-starter-test</artifactId>
>       <scope>test</scope>
>       <exclusions>
>         <exclusion>
>           <groupId>org.mockito</groupId>
>           <artifactId>mockito-core</artifactId>
>         </exclusion>
>         <exclusion>
>           <groupId>org.mockito</groupId>
>           <artifactId>mockito-junit-jupiter</artifactId>
>         </exclusion>
>       </exclusions>
>     </dependency>
>     <dependency>
>       <groupId>org.springframework.modulith</groupId>
>       <artifactId>spring-modulith-core</artifactId>
>       <version>2.1.3</version>
>       <scope>test</scope>
>     </dependency>
>     <dependency>
>       <groupId>com.tngtech.archunit</groupId>
>       <artifactId>archunit</artifactId>
>       <version>1.4.2</version>
>       <scope>test</scope>
>     </dependency>
>   </dependencies>
> </project>
> ```

> [!note]- `src/main/java/ride/RideApp.java`
> ```java src=lab09/src/main/java/ride/RideApp.java whole
> package ride;
> 
> import org.springframework.boot.autoconfigure.SpringBootApplication;
> 
> @SpringBootApplication
> public class RideApp { }
> ```

### 대여 모듈의 소스 ^base-rental

> [!note]- `src/main/java/ride/rental/ReturnBike.java`
> ```java src=lab09/src/main/java/ride/rental/ReturnBike.java whole
> package ride.rental;
> 
> import java.time.Instant;
> 
> public interface ReturnBike {
>     RentalReturned close(String tenant, String rentalId, String eventId, Instant at);
> }
> ```

> [!note]- `src/main/java/ride/rental/RentalReturned.java`
> ```java src=lab09/src/main/java/ride/rental/RentalReturned.java whole
> package ride.rental;
> 
> import java.time.Instant;
> import java.util.Objects;
> 
> public record RentalReturned(String tenant, String eventId, String rentalId,
>                              String rider, String bike, Instant returnedAt) {
>     public RentalReturned {
>         for (var id : new String[]{tenant, eventId, rentalId, rider, bike}) {
>             if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}"))
>                 throw new IllegalArgumentException("invalid id");
>         }
>         Objects.requireNonNull(returnedAt);
>         if (!returnedAt.equals(Instant.ofEpochMilli(returnedAt.toEpochMilli())))
>             throw new IllegalArgumentException("millisecond precision required");
>     }
> }
> ```

> [!note]- `src/main/java/ride/rental/PendingReturns.java`
> ```java src=lab09/src/main/java/ride/rental/PendingReturns.java whole
> package ride.rental;
> 
> import java.util.Optional;
> 
> public interface PendingReturns {
>     Optional<RentalReturned> find(String tenant, String eventId);
>     void acknowledge(String tenant, String eventId);
> }
> ```

> [!note]- `src/main/java/ride/rental/domain/Rental.java`
> ```java src=lab09/src/main/java/ride/rental/domain/Rental.java whole
> package ride.rental.domain;
> 
> import java.time.Instant;
> import java.util.Objects;
> 
> public record Rental(String tenant, String id, String rider, String bike,
>                      String eventId, Instant returnedAt) {
>     public Rental {
>         if ((eventId == null) != (returnedAt == null))
>             throw new IllegalArgumentException("incomplete return");
>     }
> 
>     public boolean closed() { return returnedAt != null; }
> 
>     public Rental close(String candidateId, Instant at) {
>         Objects.requireNonNull(candidateId);
>         Objects.requireNonNull(at);
>         if (!closed()) return new Rental(tenant, id, rider, bike, candidateId, at);
>         if (!returnedAt.equals(at))
>             throw new IllegalStateException("conflicting return time");
>         return this;
>     }
> }
> ```

> [!note]- `src/main/java/ride/rental/application/ReturnStore.java`
> ```java src=lab09/src/main/java/ride/rental/application/ReturnStore.java whole
> package ride.rental.application;
> 
> import ride.rental.RentalReturned;
> import ride.rental.domain.Rental;
> 
> public interface ReturnStore {
>     Rental lock(String tenant, String rentalId);
>     void save(Rental closed);
>     void enqueue(RentalReturned event);
> }
> ```

> [!note]- `src/main/java/ride/rental/application/CloseRental.java`
> ```java src=lab09/src/main/java/ride/rental/application/CloseRental.java whole
> package ride.rental.application;
> 
> import java.time.Instant;
> import ride.rental.RentalReturned;
> import ride.rental.ReturnBike;
> 
> public record CloseRental(ReturnStore store) implements ReturnBike {
>     @Override
>     public RentalReturned close(String tenant, String rentalId, String eventId, Instant at) {
>         var before = store.lock(tenant, rentalId);
>         var after = before.close(eventId, at);
>         var fact = new RentalReturned(after.tenant(), after.eventId(), after.id(),
>                                       after.rider(), after.bike(), after.returnedAt());
>         if (!before.closed()) {
>             store.save(after);
>             store.enqueue(fact);
>         }
>         return fact;
>     }
> }
> ```

> [!note]- `src/main/java/ride/rental/adapter/JdbcReturns.java`
> ```java src=lab09/src/main/java/ride/rental/adapter/JdbcReturns.java whole
> package ride.rental.adapter;
> 
> import java.time.Instant;
> import java.util.Optional;
> import org.springframework.jdbc.core.JdbcTemplate;
> import ride.rental.PendingReturns;
> import ride.rental.RentalReturned;
> import ride.rental.application.ReturnStore;
> import ride.rental.domain.Rental;
> 
> record JdbcReturns(JdbcTemplate db) implements ReturnStore, PendingReturns {
>     @Override
>     public Rental lock(String tenant, String rentalId) {
>         return db.queryForObject("""
>                 SELECT * FROM rental WHERE tenant=? AND rental_id=? FOR UPDATE
>                 """, (rs, row) -> {
>             Long ms = rs.getObject("at_ms", Long.class);
>             return new Rental(tenant, rentalId, rs.getString("rider"), rs.getString("bike"),
>                 rs.getString("event_id"), ms == null ? null : Instant.ofEpochMilli(ms));
>         }, tenant, rentalId);
>     }
> 
>     @Override
>     public void save(Rental r) {
>         int n = db.update("""
>                 UPDATE rental SET event_id=?, at_ms=?
>                 WHERE tenant=? AND rental_id=? AND event_id IS NULL
>                 """, r.eventId(), r.returnedAt().toEpochMilli(), r.tenant(), r.id());
>         if (n != 1) throw new IllegalStateException("missing or closed rental");
>     }
> 
>     @Override
>     public void enqueue(RentalReturned e) {
>         db.update("""
>                 INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
>                 VALUES(?,?,?,?,?,?)
>                 """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
>                 e.returnedAt().toEpochMilli());
>     }
> 
>     @Override
>     public Optional<RentalReturned> find(String tenant, String eventId) {
>         return db.query("""
>                 SELECT * FROM outbox WHERE tenant=? AND event_id=? AND delivered=FALSE
>                 """, (rs, row) -> new RentalReturned(tenant, eventId, rs.getString("rental_id"),
>                 rs.getString("rider"), rs.getString("bike"),
>                 Instant.ofEpochMilli(rs.getLong("at_ms"))), tenant, eventId)
>                 .stream().findFirst();
>     }
> 
>     @Override
>     public void acknowledge(String tenant, String eventId) {
>         db.update("UPDATE outbox SET delivered=TRUE WHERE tenant=? AND event_id=?",
>                 tenant, eventId);
>     }
> }
> ```

> [!note]- `src/main/java/ride/rental/adapter/RentalConfig.java`
> ```java src=lab09/src/main/java/ride/rental/adapter/RentalConfig.java whole
> package ride.rental.adapter;
> 
> import javax.sql.DataSource;
> import org.springframework.beans.factory.annotation.Qualifier;
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.jdbc.datasource.DataSourceTransactionManager;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
> import org.springframework.transaction.support.TransactionTemplate;
> import ride.rental.ReturnBike;
> import ride.rental.application.CloseRental;
> 
> @Configuration(proxyBeanMethods = false)
> class RentalConfig {
>     @Bean(destroyMethod = "shutdown")
>     EmbeddedDatabase rentalDb() {
>         return new EmbeddedDatabaseBuilder().generateUniqueName(true)
>                 .setType(EmbeddedDatabaseType.H2).addScript("rental.sql").build();
>     }
> 
>     @Bean
>     JdbcReturns jdbcReturns(@Qualifier("rentalDb") DataSource ds) {
>         return new JdbcReturns(new JdbcTemplate(ds));
>     }
> 
>     @Bean
>     ReturnBike returnBike(@Qualifier("rentalDb") DataSource ds, JdbcReturns store) {
>         var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
>         var useCase = new CloseRental(store);
>         return (tenant, id, event, time) ->
>                 tx.execute(status -> useCase.close(tenant, id, event, time));
>     }
> }
> ```

> [!note]- `src/main/resources/rental.sql`
> ```sql src=lab09/src/main/resources/rental.sql whole
> CREATE TABLE rental (
>     tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
>     rider VARCHAR(32) NOT NULL, bike VARCHAR(32) NOT NULL,
>     event_id VARCHAR(32), at_ms BIGINT,
>     PRIMARY KEY(tenant, rental_id),
>     CHECK ((event_id IS NULL AND at_ms IS NULL)
>         OR (event_id IS NOT NULL AND at_ms IS NOT NULL))
> );
> 
> CREATE TABLE outbox (
>     tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
>     rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
>     bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
>     delivered BOOLEAN NOT NULL DEFAULT FALSE,
>     PRIMARY KEY(tenant, event_id),
>     UNIQUE(tenant, rental_id)
> );
> ```

### 보상 모듈의 소스 ^base-rewards

> [!note]- `src/main/java/ride/rewards/Credits.java`
> ```java src=lab09/src/main/java/ride/rewards/Credits.java whole
> package ride.rewards;
> 
> import ride.rental.RentalReturned;
> 
> public interface Credits {
>     enum Result { POSTED, SEEN_EVENT, ALREADY_PAID }
>     Result post(RentalReturned event);
> }
> ```

> [!note]- `src/main/java/ride/rewards/domain/ReturnPolicy.java`
> ```java src=lab09/src/main/java/ride/rewards/domain/ReturnPolicy.java whole
> package ride.rewards.domain;
> 
> import java.time.Instant;
> 
> public final class ReturnPolicy {
>     private static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
> 
>     public record Quote(String version, int points) { }
> 
>     public Quote quote(Instant returnedAt) {
>         return returnedAt.isBefore(CUT) ? new Quote("v1", 200) : new Quote("v2", 300);
>     }
> }
> ```

> [!note]- `src/main/java/ride/rewards/application/RewardBook.java`
> ```java src=lab09/src/main/java/ride/rewards/application/RewardBook.java whole
> package ride.rewards.application;
> 
> import java.util.Optional;
> import ride.rental.RentalReturned;
> import ride.rewards.domain.ReturnPolicy.Quote;
> 
> public interface RewardBook {
>     record Fact(String rentalId, String rider, String bike, long atMs) {
>         static Fact from(RentalReturned e) {
>             return new Fact(e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli());
>         }
>         void requireSame(Fact incoming) {
>             if (!equals(incoming)) throw new IllegalStateException("conflicting fact");
>         }
>     }
> 
>     Optional<Fact> seen(String tenant, String eventId);
>     Optional<Fact> paid(String tenant, String rentalId);
>     void remember(RentalReturned e);
>     void grant(RentalReturned e, Quote quote);
> }
> ```

> [!note]- `src/main/java/ride/rewards/application/PostReward.java`
> ```java src=lab09/src/main/java/ride/rewards/application/PostReward.java whole
> package ride.rewards.application;
> 
> import ride.rental.RentalReturned;
> import ride.rewards.Credits;
> import ride.rewards.domain.ReturnPolicy;
> 
> public record PostReward(RewardBook book, ReturnPolicy policy) implements Credits {
>     @Override
>     public Result post(RentalReturned e) {
>         var incoming = RewardBook.Fact.from(e);
>         var seen = book.seen(e.tenant(), e.eventId());
>         if (seen.isPresent()) {
>             seen.get().requireSame(incoming);
>             return Result.SEEN_EVENT;
>         }
> 
>         book.remember(e);
>         var paid = book.paid(e.tenant(), e.rentalId());
>         if (paid.isPresent()) {
>             paid.get().requireSame(incoming);
>             return Result.ALREADY_PAID;
>         }
> 
>         book.grant(e, policy.quote(e.returnedAt()));
>         return Result.POSTED;
>     }
> }
> ```

> [!note]- `src/main/java/ride/rewards/adapter/JdbcRewardBook.java`
> ```java src=lab09/src/main/java/ride/rewards/adapter/JdbcRewardBook.java whole
> package ride.rewards.adapter;
> 
> import java.util.Optional;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.jdbc.core.RowMapper;
> import ride.rental.RentalReturned;
> import ride.rewards.application.RewardBook;
> import ride.rewards.domain.ReturnPolicy.Quote;
> 
> record JdbcRewardBook(JdbcTemplate db) implements RewardBook {
>     private static final RowMapper<Fact> FACT = (rs, row) ->
>             new Fact(rs.getString("rental_id"), rs.getString("rider"),
>                      rs.getString("bike"), rs.getLong("at_ms"));
> 
>     @Override
>     public Optional<Fact> seen(String tenant, String eventId) {
>         return db.query("SELECT * FROM inbox WHERE tenant=? AND event_id=?",
>                         FACT, tenant, eventId).stream().findFirst();
>     }
> 
>     @Override
>     public Optional<Fact> paid(String tenant, String rentalId) {
>         return db.query("""
>                 SELECT * FROM reward_ledger
>                 WHERE tenant=? AND rental_id=? AND purpose='RETURN'
>                 """, FACT, tenant, rentalId).stream().findFirst();
>     }
> 
>     @Override
>     public void remember(RentalReturned e) {
>         db.update("""
>                 INSERT INTO inbox(tenant,event_id,rental_id,rider,bike,at_ms)
>                 VALUES(?,?,?,?,?,?)
>                 """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
>                 e.returnedAt().toEpochMilli());
>     }
> 
>     @Override
>     public void grant(RentalReturned e, Quote quote) {
>         db.update("""
>                 INSERT INTO reward_ledger
>                 (tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points)
>                 VALUES(?,?,'RETURN',?,?,?,?,?)
>                 """, e.tenant(), e.rentalId(), e.rider(), e.bike(),
>                 e.returnedAt().toEpochMilli(), quote.version(), quote.points());
>     }
> }
> ```

> [!note]- `src/main/java/ride/rewards/adapter/RewardConfig.java`
> ```java src=lab09/src/main/java/ride/rewards/adapter/RewardConfig.java whole
> package ride.rewards.adapter;
> 
> import javax.sql.DataSource;
> import org.springframework.beans.factory.annotation.Qualifier;
> import org.springframework.context.annotation.Bean;
> import org.springframework.context.annotation.Configuration;
> import org.springframework.jdbc.core.JdbcTemplate;
> import org.springframework.jdbc.datasource.DataSourceTransactionManager;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
> import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
> import org.springframework.transaction.support.TransactionTemplate;
> import ride.rewards.Credits;
> import ride.rewards.application.PostReward;
> import ride.rewards.domain.ReturnPolicy;
> 
> @Configuration(proxyBeanMethods = false)
> class RewardConfig {
>     @Bean(destroyMethod = "shutdown")
>     EmbeddedDatabase rewardDb() {
>         return new EmbeddedDatabaseBuilder().generateUniqueName(true)
>                 .setType(EmbeddedDatabaseType.H2).addScript("rewards.sql").build();
>     }
> 
>     @Bean
>     Credits credits(@Qualifier("rewardDb") DataSource ds) {
>         var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
>         var store = new JdbcRewardBook(new JdbcTemplate(ds));
>         var useCase = new PostReward(store, new ReturnPolicy());
>         return event -> tx.execute(status -> useCase.post(event));
>     }
> }
> ```

> [!note]- `src/main/resources/rewards.sql`
> ```sql src=lab09/src/main/resources/rewards.sql whole
> CREATE TABLE inbox (
>     tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
>     rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
>     bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
>     PRIMARY KEY(tenant, event_id)
> );
> 
> CREATE TABLE reward_ledger (
>     tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
>     purpose VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
>     bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
>     policy_version VARCHAR(16) NOT NULL,
>     points INT NOT NULL CHECK (points > 0),
>     PRIMARY KEY(tenant, rental_id, purpose)
> );
> ```

### 전달의 소스 ^base-delivery

> [!note]- `src/main/java/ride/delivery/Relay.java`
> ```java src=lab09/src/main/java/ride/delivery/Relay.java whole
> package ride.delivery;
> 
> import java.util.Optional;
> import org.springframework.stereotype.Component;
> import ride.rental.PendingReturns;
> import ride.rewards.Credits;
> 
> @Component
> public record Relay(PendingReturns pending, Credits credits) {
>     public Optional<Credits.Result> deliver(String tenant, String eventId) {
>         return pending.find(tenant, eventId).map(event -> {
>             var result = credits.post(event);
>             pending.acknowledge(tenant, eventId);
>             return result;
>         });
>     }
> }
> ```

### 시험과 검사의 소스 ^base-tests

> [!note]- `src/test/java/proof/ArchitectureTest.java`
> ```java src=lab09/src/test/java/proof/ArchitectureTest.java whole
> package proof;
> 
> import com.tngtech.archunit.core.importer.ClassFileImporter;
> import org.junit.jupiter.api.Test;
> import org.springframework.modulith.core.ApplicationModules;
> import ride.RideApp;
> import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
> import static org.junit.jupiter.api.Assertions.assertEquals;
> 
> class ArchitectureTest {
>     private static final com.tngtech.archunit.core.domain.JavaClasses CODE =
>             new ClassFileImporter().importPackages("ride");
> 
>     @Test
>     void modulesUseOnlyPublicContracts() {
>         var modules = ApplicationModules.of(RideApp.class);
>         assertEquals(3, modules.stream().count());
>         modules.verify();
>     }
> 
>     @Test
>     void domainUsesSelectedJdkPackages() {
>         noClasses().that().resideInAPackage("..domain..")
>             .should().dependOnClassesThat()
>             .resideOutsideOfPackages("java.lang..", "java.time..", "java.util..", "..domain..")
>             .check(CODE);
>     }
> 
>     @Test
>     void applicationDoesNotReachAdapters() {
>         noClasses().that().resideInAPackage("..application..")
>             .should().dependOnClassesThat()
>             .resideInAnyPackage("..adapter..", "org.springframework..", "java.sql..", "javax.sql..")
>             .check(CODE);
>     }
> 
>     @Test
>     void rentalHasNoDownstreamKnowledge() {
>         noClasses().that().resideInAPackage("ride.rental..")
>             .should().dependOnClassesThat()
>             .resideInAnyPackage("ride.rewards..", "ride.delivery..")
>             .check(CODE);
>     }
> }
> ```

> [!note]- `src/test/java/proof/FlowTest.java`
> ```java src=lab09/src/test/java/proof/FlowTest.java whole
> package proof;
> 
> import java.time.Instant;
> import java.util.concurrent.*;
> import javax.sql.DataSource;
> import org.junit.jupiter.api.BeforeEach;
> import org.junit.jupiter.api.Test;
> import org.springframework.beans.factory.annotation.Autowired;
> import org.springframework.beans.factory.annotation.Qualifier;
> import org.springframework.boot.test.context.SpringBootTest;
> import org.springframework.dao.DuplicateKeyException;
> import org.springframework.jdbc.BadSqlGrammarException;
> import org.springframework.jdbc.core.JdbcTemplate;
> import ride.RideApp;
> import ride.delivery.Relay;
> import ride.rental.*;
> import ride.rewards.Credits;
> import static org.junit.jupiter.api.Assertions.*;
> import static ride.rewards.Credits.Result.*;
> 
> @SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
> class FlowTest {
>     static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
>     static final Instant BEFORE = CUT.minusMillis(1);
> 
>     @Autowired ReturnBike returns;
>     @Autowired PendingReturns pending;
>     @Autowired Credits credits;
>     @Autowired Relay relay;
>     @Autowired @Qualifier("rentalDb") DataSource rentals;
>     @Autowired @Qualifier("rewardDb") DataSource rewards;
>     JdbcTemplate r, w;
> 
>     @BeforeEach
>     void reset() {
>         r = new JdbcTemplate(rentals);
>         w = new JdbcTemplate(rewards);
>         r.update("DELETE FROM outbox");
>         r.update("DELETE FROM rental");
>         w.update("DELETE FROM reward_ledger");
>         w.update("DELETE FROM inbox");
>         for (String tenant : new String[]{"A", "B"})
>             r.update("""
>                     INSERT INTO rental(tenant,rental_id,rider,bike)
>                     VALUES(?,'R1','U1','B17')
>                     """, tenant);
>     }
> 
>     int balance(String tenant) {
>         return w.queryForObject("""
>                 SELECT 1000 + COALESCE(SUM(points), 0) FROM reward_ledger
>                 WHERE tenant=? AND rider='U1'
>                 """, Integer.class, tenant);
>     }
> 
>     int count(JdbcTemplate db, String query) {
>         return db.queryForObject(query, Integer.class);
>     }
> 
>     RentalReturned closeA() { return returns.close("A", "R1", "E1", BEFORE); }
> 
>     @Test
>     void returnCommitsBeforeReward() {
>         closeA();
>         assertEquals(1, count(r, "SELECT COUNT(*) FROM rental WHERE at_ms IS NOT NULL"));
>         assertTrue(pending.find("A","E1").isPresent());
>         assertEquals(1000, balance("A"));
>         assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
>         assertEquals(1200, balance("A"));
>         assertEquals("v1", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
>         assertTrue(relay.deliver("A","E1").isEmpty());
>     }
> 
>     @Test
>     void exactCutoffUsesNewPolicy() {
>         returns.close("A", "R1", "E1", CUT);
>         relay.deliver("A","E1");
>         assertEquals(1300, balance("A"));
>         assertEquals("v2", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
>     }
> 
>     @Test
>     void sameReturnKeepsOriginalFact() {
>         var first = closeA();
>         assertEquals(first, returns.close("A","R1","E2",BEFORE));
>         assertThrows(IllegalStateException.class, () -> returns.close("A","R1","E3",CUT));
>         assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
>     }
> 
>     @Test
>     void sameLocalIdsStaySeparate() {
>         closeA();
>         returns.close("B","R1","E1",CUT);
>         relay.deliver("A","E1");
>         assertEquals(1000, balance("B"));
>         assertTrue(pending.find("B","E1").isPresent());
>         relay.deliver("B","E1");
>         assertEquals(1200, balance("A"));
>         assertEquals(1300, balance("B"));
>     }
> 
>     @Test
>     void outboxInsertFailureRollsBackRental() {
>         r.update("""
>                 INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
>                 VALUES('A','E1','OTHER','U2','B2',0)
>                 """);
>         assertThrows(DuplicateKeyException.class, this::closeA);
>         assertEquals(0, count(r,"SELECT COUNT(*) FROM rental WHERE event_id IS NOT NULL"));
>         assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
>     }
> 
>     @Test
>     void consumerUnavailableLeavesWorkPending() {
>         closeA();
>         var failing = new Relay(pending, event -> { throw new IllegalStateException("offline"); });
>         assertThrows(IllegalStateException.class, () -> failing.deliver("A","E1"));
>         assertTrue(pending.find("A","E1").isPresent());
>         assertEquals(1000, balance("A"));
>         assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
>         assertEquals(1200, balance("A"));
>     }
> 
>     @Test
>     void missingAckRedeliversWithoutRepaying() {
>         var original = closeA();
>         assertEquals(POSTED, credits.post(original));
>         assertTrue(pending.find("A","E1").isPresent());
>         assertEquals(SEEN_EVENT, relay.deliver("A","E1").orElseThrow());
>         assertTrue(pending.find("A","E1").isEmpty());
>         assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
>         assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
>         assertEquals(1200, balance("A"));
>     }
> 
>     @Test
>     void differentIdSameReturnIsOneGrant() {
>         closeA();
>         relay.deliver("A","E1");
>         var other = new RentalReturned("A","E2","R1","U1","B17",BEFORE);
>         assertEquals(ALREADY_PAID, credits.post(other));
>         assertEquals(2, count(w,"SELECT COUNT(*) FROM inbox"));
>         assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
>         assertEquals(1200, balance("A"));
>     }
> 
>     @Test
>     void conflictingFactsAreRejectedAndNewReceiptRollsBack() {
>         closeA();
>         relay.deliver("A","E1");
>         for (String id : new String[]{"E1", "E2"}) {
>             var bad = new RentalReturned("A",id,"R1","U9","B17",BEFORE);
>             assertThrows(IllegalStateException.class, () -> credits.post(bad));
>         }
>         assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
>         assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
>         assertEquals(1200, balance("A"));
>     }
> 
>     @Test
>     void noCrossDatabaseTable() {
>         assertThrows(BadSqlGrammarException.class,
>             () -> count(r, "SELECT COUNT(*) FROM reward_ledger"));
>         assertThrows(BadSqlGrammarException.class,
>             () -> count(w, "SELECT COUNT(*) FROM rental"));
>     }
> 
>     @Test
>     void competingClosuresLeaveOneFact() throws Exception {
>         var gate = new CyclicBarrier(2);
>         try (var pool = Executors.newFixedThreadPool(2)) {
>             var a = pool.submit(() -> {
>                 gate.await(5,TimeUnit.SECONDS);
>                 return returns.close("A","R1","E1",BEFORE);
>             });
>             var b = pool.submit(() -> {
>                 gate.await(5,TimeUnit.SECONDS);
>                 return returns.close("A","R1","E2",BEFORE);
>             });
>             assertEquals(a.get(10,TimeUnit.SECONDS), b.get(10,TimeUnit.SECONDS));
>             assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
>         }
>     }
> }
> ```

> [!note]- `check_changes.py`
> ```python src=lab09/check_changes.py whole
> """Run in a disposable copy. Source files in the original directory are never edited."""
> from pathlib import Path
> from tempfile import TemporaryDirectory
> import shutil
> import subprocess
> import xml.etree.ElementTree as ET
> 
> ROOT = Path(__file__).resolve().parent
> MVN = shutil.which("mvn")
> if not MVN:
>     raise SystemExit("mvn is not on PATH")
> 
> 
> def build(folder, label, expected):
>     result = subprocess.run([MVN, "-B", "-ntp", "clean", "verify"], cwd=folder,
>                             capture_output=True, text=True, timeout=300)
>     reports = folder / "target" / "surefire-reports"
>     cases = [c for xml in reports.glob("TEST-*.xml")
>              for c in ET.parse(xml).iter("testcase")]
>     failed = {c.get("name") for c in cases
>               if c.find("failure") is not None or c.find("error") is not None}
>     if (len(cases) != 15 or any(c.find("skipped") is not None for c in cases)
>             or failed != expected or (result.returncode != 0) != bool(expected)):
>         print((result.stdout + result.stderr)[-2500:])
>         raise RuntimeError((label, len(cases), failed, expected))
>     print(label, ", ".join(sorted(failed)) if failed else "15 passed", flush=True)
> 
> 
> def change(file, old, new, n):
>     s = file.read_text(encoding="utf-8")
>     if s.count(old) != n:
>         raise RuntimeError(f"unexpected source in {file.name}")
>     file.write_text(s.replace(old, new), encoding="utf-8")
> 
> 
> with TemporaryDirectory(prefix="boundaries-") as tmp:
>     base = Path(tmp)
>     shutil.copy(ROOT / "pom.xml", base)
>     shutil.copytree(ROOT / "src", base / "src")
>     src = base / "src/main/java/ride"
>     build(base, "baseline", set())
> 
>     leak = src / "rewards/Leak.java"
>     leak.write_text("package ride.rewards; class Leak { ride.rental.domain.Rental other; }\n",
>                     encoding="utf-8")
>     build(base, "internal type", {"modulesUseOnlyPublicContracts"})
>     leak.unlink()
> 
>     leak = src / "rental/domain/Leak.java"
>     leak.write_text("package ride.rental.domain; class Leak { "
>                     "org.springframework.jdbc.core.JdbcTemplate db; }\n", encoding="utf-8")
>     build(base, "JDBC in domain", {"domainUsesSelectedJdkPackages"})
>     leak.unlink()
> 
>     change(src / "rewards/domain/ReturnPolicy.java",
>            'new Quote("v2", 300)', 'new Quote("v2", 350)', 1)
>     build(base, "new quote vs old tests",
>           {"exactCutoffUsesNewPolicy", "sameLocalIdsStaySeparate"})
>     change(base / "src/test/java/proof/FlowTest.java",
>            "assertEquals(1300, balance(", "assertEquals(1350, balance(", 2)
>     build(base, "approved hypothetical policy", set())
> ```

### PostgreSQL 권한과 조회 화면의 소스 ^base-more

> [!note]- `ownership/RoleProbe.java`
> ```java src=lab09/ownership/RoleProbe.java whole
> import java.sql.*;
> 
> public class RoleProbe {
>     static String url;
> 
>     static void expectNumber(Connection c, String query, int expected) throws SQLException {
>         try (var s = c.createStatement(); var rs = s.executeQuery(query)) {
>             if (!rs.next() || rs.getInt(1) != expected) throw new AssertionError(query);
>         }
>     }
> 
>     static void denied(Connection c, String query, String label) throws SQLException {
>         try (var s = c.createStatement()) {
>             s.execute(query);
>             throw new AssertionError("unexpected permission: " + label);
>         } catch (SQLException error) {
>             if (!"42501".equals(error.getSQLState())) throw error;
>             System.out.println(label + " SQLSTATE=42501");
>         }
>     }
> 
>     public static void main(String[] args) throws Exception {
>         int port = Integer.parseInt(args[0]);
>         url = "jdbc:postgresql://127.0.0.1:" + port + "/postgres?connectTimeout=5";
>         var rp = System.getenv("LAB09_RENT");
>         var wp = System.getenv("LAB09_POINTS");
>         if (!rp.matches("[0-9a-f]{48}") || !wp.matches("[0-9a-f]{48}"))
>             throw new IllegalStateException("use the temporary launcher");
>         try (var admin = DriverManager.getConnection(url, "lab09", System.getenv("LAB09_PW"));
>              var s = admin.createStatement()) {
>             s.execute("CREATE ROLE rent_app LOGIN PASSWORD '" + rp + "'");
>             s.execute("CREATE ROLE points_app LOGIN PASSWORD '" + wp + "'");
>             if (args.length == 2 && args[1].equals("--suite")) {
>                 s.execute("CREATE DATABASE lab_rental OWNER rent_app");
>                 s.execute("CREATE DATABASE lab_reward OWNER points_app");
>                 s.execute("REVOKE CONNECT ON DATABASE lab_rental, lab_reward FROM PUBLIC");
>                 s.execute("GRANT CONNECT ON DATABASE lab_rental TO rent_app");
>                 s.execute("GRANT CONNECT ON DATABASE lab_reward TO points_app");
>             }
>             s.execute("CREATE SCHEMA rides");
>             s.execute("CREATE SCHEMA benefits");
>             s.execute("REVOKE ALL ON SCHEMA rides, benefits FROM PUBLIC");
>             s.execute("GRANT USAGE ON SCHEMA rides, benefits TO rent_app, points_app");
>             s.execute("CREATE TABLE rides.rental(tenant text, rid text, PRIMARY KEY(tenant,rid))");
>             s.execute("CREATE TABLE benefits.credit(tenant text, rid text, points int NOT NULL,"
>                       + " PRIMARY KEY(tenant,rid))");
>             s.execute("GRANT SELECT, INSERT ON rides.rental TO rent_app");
>             s.execute("GRANT SELECT, INSERT ON benefits.credit TO points_app");
>         }
> 
>         try (var rent = DriverManager.getConnection(url, "rent_app", rp);
>              var points = DriverManager.getConnection(url, "points_app", wp);
>              var a = rent.createStatement(); var b = points.createStatement()) {
>             a.executeUpdate("INSERT INTO rides.rental VALUES ('A','R1'),('B','R1')");
>             b.executeUpdate("INSERT INTO benefits.credit VALUES ('A','R1',200)");
>             expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE rid='R1'", 2);
>             expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE tenant='A' AND rid='R1'", 1);
>             expectNumber(points, "SELECT sum(points) FROM benefits.credit", 200);
>             System.out.println("same local id: unscoped=2 scoped=1, credit=200");
>             denied(rent, "SELECT * FROM benefits.credit", "rent reads credit");
>             denied(points, "SELECT * FROM rides.rental", "points reads rental");
>             denied(rent, "INSERT INTO benefits.credit VALUES ('B','R1',999)", "rent writes credit");
>             expectNumber(points, "SELECT count(*) FROM benefits.credit", 1);
>             System.out.println("final credit rows=1");
>         }
>     }
> }
> ```

> [!note]- `ownership/run_pg.py`
> ```python src=lab09/ownership/run_pg.py whole
> from pathlib import Path
> from tempfile import TemporaryDirectory
> import os
> import secrets
> import socket
> import subprocess
> import sys
> 
> if sys.argv[1:] not in ([], ["--suite"]):
>     raise SystemExit("usage: python3 ownership/run_pg.py [--suite]")
> 
> source = Path(__file__).resolve().with_name("RoleProbe.java")
> pg = Path(os.environ["PG_BIN"]).resolve()
> jar = Path(os.environ["PG_JAR"]).resolve()
> if not (source.is_file() and jar.is_file() and (pg / "initdb").is_file()
>         and (pg / "pg_ctl").is_file()):
>     raise SystemExit("check PG_BIN, PG_JAR and RoleProbe.java")
> if hasattr(os, "geteuid") and os.geteuid() == 0:
>     raise SystemExit("run as an unprivileged local user")
> base_env = {k: v for k, v in os.environ.items() if not k.startswith("PG")}
> 
> 
> def run(*cmd, env=base_env, timeout=90):
>     subprocess.run([str(arg) for arg in cmd], env=env, check=True, timeout=timeout)
> 
> 
> with TemporaryDirectory(prefix="arch09-") as root:
>     root = Path(root)
>     data, pwfile = root / "db", root / "init.pw"
>     password = secrets.token_urlsafe(32)
>     pwfile.write_text(password + "\n", encoding="utf-8")
>     pwfile.chmod(0o600)
>     run(pg/"initdb", "-D", data, "-U", "lab09", "--no-locale", "--encoding=UTF8",
>         "--auth-local=reject", "--auth-host=scram-sha-256", "--pwfile", pwfile)
>     pwfile.unlink()
>     with socket.socket() as s:
>         s.bind(("127.0.0.1", 0))
>         port = s.getsockname()[1]
>     with (data/"postgresql.conf").open("a", encoding="utf-8") as f:
>         f.write("\nlisten_addresses='127.0.0.1'\nunix_socket_directories=''\n")
>         f.write(f"port={port}\n")
>     ctl = [pg/"pg_ctl", "-D", data, "-w", "-t", 45]
>     try:
>         run(*ctl, "-l", root/"lab.log", "start")
>         suite_env = dict(base_env, LAB09_RENT=secrets.token_hex(24),
>                          LAB09_POINTS=secrets.token_hex(24), LAB09_DRIVER=str(jar))
>         run("java", "-cp", jar, source, port, *sys.argv[1:],
>             env=dict(suite_env, LAB09_PW=password))
>         if sys.argv[1:]:
>             from pg_suite import verify
>             verify(root / "work", port, suite_env)
>     finally:
>         if (data/"postmaster.pid").exists():
>             run(*ctl, "-m", "fast", "stop")
> ```

> [!note]- `ownership/pg_suite.py`
> ```python src=lab09/ownership/pg_suite.py whole
> from pathlib import Path
> import shutil
> import subprocess
> import xml.etree.ElementTree as ET
> 
> 
> def verify(work, port, env):
>     home = Path(__file__).resolve().parents[1]
>     shutil.copytree(home / "src", work / "src")
>     pom = (home / "pom.xml").read_text(encoding="utf-8")
>     plugin = """
>   <build><plugins><plugin>
>     <groupId>org.apache.maven.plugins</groupId>
>     <artifactId>maven-surefire-plugin</artifactId>
>     <configuration><additionalClasspathElements>
>       <additionalClasspathElement>${env.LAB09_DRIVER}</additionalClasspathElement>
>     </additionalClasspathElements></configuration>
>   </plugin></plugins></build>
> """
>     (work / "pom.xml").write_text(pom.replace("</project>", plugin + "</project>"),
>                                    encoding="utf-8")
>     packages = work / "src/main/java/ride"
>     for module, stem, user, key in [
>         ("rental", "Rental", "rent_app", "LAB09_RENT"),
>         ("rewards", "Reward", "points_app", "LAB09_POINTS")
>     ]:
>         path = packages / module / "adapter" / (stem + "Config.java")
>         s = path.read_text(encoding="utf-8")
>         start = s.index('    @Bean(destroyMethod = "shutdown")')
>         end = s.index("    @Bean", start + 8)
>         name = stem.lower()
>         method = f'''    @Bean
>     DataSource {name}Db() {{
>         var db = new org.springframework.jdbc.datasource.DriverManagerDataSource(
>             "jdbc:postgresql://127.0.0.1:{port}/lab_{name}?connectTimeout=5",
>             "{user}", System.getenv("{key}"));
>         new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
>             new org.springframework.core.io.ClassPathResource("{module}.sql")).execute(db);
>         var probe = new org.springframework.jdbc.core.JdbcTemplate(db);
>         if (!"lab_{name}".equals(probe.queryForObject("SELECT current_database()", String.class)))
>             throw new IllegalStateException("wrong PostgreSQL database");
>         return db;
>     }}
> 
> '''
>         path.write_text(s[:start] + method + s[end:], encoding="utf-8")
>     subprocess.run(["mvn", "-B", "-ntp", "clean", "verify"], env=env,
>                    cwd=work, check=True, timeout=300)
>     reports = work / "target/surefire-reports"
>     cases = [case for f in reports.glob("TEST-*.xml") for case in ET.parse(f).iter("testcase")]
>     if len(cases) != 15 or any(c.find(tag) is not None for c in cases
>                                for tag in ("failure", "error", "skipped")):
>         raise RuntimeError("expected all 15 tests on PostgreSQL")
>     print("PostgreSQL suite: 15 passed")
> ```

> [!note]- `projection.py`
> ```python src=lab09/projection.py whole
> from dataclasses import dataclass
> from itertools import permutations
> 
> 
> @dataclass(frozen=True)
> class Credit:
>     tenant: str
>     user: str
>     version: int
>     change: int
>     balance_after: int
> 
> 
> class WalletView:
>     def __init__(self):
>         self.version = 0
>         self.balance = 1000
>         self.seen = {}
> 
>     def apply(self, event):
>         n = event.version
>         if n < 1:
>             raise ValueError("invalid version")
>         if n in self.seen:
>             if self.seen[n] != event:
>                 raise ValueError("conflicting history")
>             return
>         self.seen[n] = event
>         while self.version + 1 in self.seen:
>             item = self.seen[self.version + 1]
>             value = self.balance + item.change
>             if value != item.balance_after:
>                 raise ValueError("incorrect amount")
>             self.balance = value
>             self.version += 1
> 
>     def missing(self):
>         return sorted(set(range(1, max(self.seen, default=0) + 1)) - self.seen.keys())
> 
> 
> def project(events):
>     views = {}
>     for e in events:
>         key = (e.tenant, e.user)
>         views.setdefault(key, WalletView()).apply(e)
>     return views
> 
> 
> def check(value):
>     if not value:
>         raise AssertionError("wrong projection")
> 
> 
> a1 = Credit("A","U1",1,200,1200)
> a2 = Credit("A","U1",2,300,1500)
> b1 = Credit("B","U1",1,200,1200)
> a, b = ("A","U1"), ("B","U1")
> early = project([a2])[a]
> check((early.balance, early.missing()) == (1000, [1]))
> print("v2 first: balance=1000 missing=[1]")
> 
> naive, last = 1000, 0
> for event in [a2, a1]:
>     if event.version > last:
>         naive += event.change
>         last = event.version
> snapshot = max([a2, a1], key=lambda e: e.version).balance_after
> check((naive, snapshot) == (1300, 1500))
> print("newest delta only=1300 newest full snapshot=1500")
> 
> orders = set(permutations([a1, a2, a2, b1]))
> for events in orders:
>     state = project(events)
>     check((state[a].balance, state[b].balance) == (1500, 1200))
>     check(state[a].missing() == state[b].missing() == [])
> check(len(orders) == 12)
> print("12 distinct orders: A=1500 B=1200")
> 
> try:
>     project([a1, Credit("A","U1",1,900,1900)])
> except ValueError as error:
>     check(str(error) == "conflicting history")
>     print("same version with different data: rejected")
> else:
>     raise AssertionError("conflicting history accepted")
> ```
