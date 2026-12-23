---
id: "01-11"
title: "빌드 도구: Gradle · Maven · 의존성 관리"
part: "01 스프링을 위한 Java·웹 기초"
track: "기초"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Boot 4.1 · Gradle 9.x · Maven 3.6.3+"
tags: [spring, spring/foundation]
---

# 01-11. 빌드 도구: Gradle · Maven · 의존성 관리

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: `build.gradle` 한 줄이 어떻게 수십 개 라이브러리를 데려올까?
>
> 이 장을 마치면,
> - 컴파일 → 테스트 → 패키징 흐름을 **Gradle 태스크와 Maven 페이즈로 설명할 수 있어요**
> - 의존성마다 `implementation` · `runtimeOnly` · `compileOnly` · `annotationProcessor` · `testImplementation` 중 **알맞은 구성을 고를 수 있어요**
> - 전이 의존성의 버전 충돌을 **명령어로 추적하고 고칠 수 있어요**
> - BOM을 `platform()`으로 쓸 때와 dependency-management 플러그인으로 쓸 때의 **차이를 설명할 수 있어요**
> - `pom.xml`과 `libs.versions.toml`을 **읽고**, 두 모듈짜리 멀티 모듈 빌드를 **만들 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[00-01_스프링_생태계_지도|00-01 생태계 지도]]의 BOM 소개, [[01-05_클래스로더와_클래스패스|01-05 클래스패스]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Boot 4.1 · Gradle 9.x (확인 2026-10-22)

> **한 줄 요약**: 빌드 도구는 **필요한 jar를 받아 클래스패스를 만들고, 컴파일 → 테스트 → 패키징을 같은 순서로 반복**해 주는 도구예요. 스프링 부트는 그 위에 **BOM으로 버전을, 플러그인으로 실행 가능한 jar를** 얹어요.

🗺 **지금 어디쯤?** `기초` › `01 Java·웹 기초` › **빌드 도구** — 앞 장에서는 톰캣이 요청을 받는 구조를 봤어요. 이 장에서는 톰캣과 스프링의 jar가 **어떻게 내 프로젝트로 들어오는지** 보고, 다음 장에서는 그 jar 속 `jakarta.*` 표준이 누구의 것인지 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **빌드(build)** | 소스 코드를 실행·배포할 수 있는 결과물(jar)로 만드는 전 과정. 컴파일·테스트·패키징을 포함해요 |
| **좌표(GAV)** | 라이브러리의 주소. `group:artifact:version` — 예: `org.springframework:spring-core:7.0.9` |
| **저장소(repository)** | 아티팩트를 모아 둔 창고. 공용 원격 창고가 **Maven Central**, 내 PC의 캐시가 `~/.m2/repository`(Maven) · `~/.gradle/caches`(Gradle) |
| **의존성(dependency)** | 내 프로젝트가 쓰는 외부 라이브러리 |
| **전이 의존성(transitive)** | 내가 쓴 라이브러리가 다시 쓰는 라이브러리. 내가 안 적어도 딸려 와요 |
| **클래스패스(classpath)** | JVM이 클래스를 찾는 jar·폴더 목록. **컴파일용**과 **실행용**이 따로 있어요 |
| **BOM** | 버전 목록만 담은 빌드 파일. "이 라이브러리들은 이 버전끼리 쓰세요" |
| **태스크 / 페이즈** | 빌드의 한 단계. Gradle은 **태스크**(`compileJava`), Maven은 **페이즈**(`compile`)라고 불러요 |
| **래퍼(wrapper)** | 프로젝트에 정해진 버전의 Gradle·Maven을 자동으로 받아 쓰게 하는 스크립트. `./gradlew`, `./mvnw` |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 개발 첫 주라고 해 볼게요. 빌드 도구 없이 주문 API를 만들려면 이런 일이 벌어져요.

1. 스프링 웹 MVC jar를 내려받아 `lib/`에 넣었더니 `ClassNotFoundException`. `spring-webmvc`가 쓰는 `spring-web`, `spring-context`, `spring-core` …를 또 받아요. Jackson·톰캣도 마찬가지예요.
2. 동료 민지의 PC에는 다른 버전 jar가 들어 있어 테스트 결과가 달라요.
3. 배포할 때마다 `javac -cp "lib/*" …`, 테스트, `jar cf …`를 손으로 순서대로 쳐요.

정리하면 **무엇을 받아야 하는지 모르고**(전이 의존성), **버전이 맞는지 모르고**(섞이면 실행 중 `NoSuchMethodError`), **사람마다 결과가 달라요**.

**해결 아이디어**: "필요한 것의 **좌표만 선언**하면, 도구가 **창고에서 받아 오고(전이 의존성 포함)**, **정해진 순서로 빌드**한다." 이게 Maven과 Gradle이 하는 일이에요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 빌드 도구는 매장 오픈을 맡은 **조달 담당자**예요. 주문서(`build.gradle`)에 "에스프레소 세트"(스타터)라고만 적으면, 세트에 딸린 그라인더·탬퍼·필터(전이 의존성)까지 본사 **창고**(Maven Central)에서 가져와요. 부품 규격은 본사의 **호환 부품표**(BOM)를 보고 맞춰요.
>
> 그리고 **오픈 체크리스트**를 늘 같은 순서로 진행해요. 장비 설치(컴파일) → 시음 테스트(테스트) → 매장 포장 완료(패키징). 시음에서 문제가 나면 포장 단계로 넘어가지 않아요.
>
> **비유와 실제가 다른 점**: 진짜 매장은 같은 부품을 두 규격으로 들여놓을 수 있지만, 클래스패스에는 같은 라이브러리가 **한 버전만** 올라가요. 그래서 빌드 도구는 둘 중 하나를 **골라야** 해요. 그리고 조달 담당자처럼 상황을 보고 판단하지 않고, **정해진 규칙**(Gradle은 가장 높은 버전, Maven은 가장 가까운 선언)대로 기계적으로 골라요(4.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 빌드 생명주기 — 컴파일 → 테스트 → 패키징

두 도구 모두 "앞 단계가 끝나야 다음 단계"라는 사슬이에요. 이름만 달라요.

```mermaid
flowchart LR
    subgraph G["Gradle 태스크 (java 플러그인)"]
        direction LR
        cj["compileJava"] --> cl["classes"]
        pr["processResources"] --> cl
        cl --> te["test"]
        cl --> ja["jar / bootJar"]
        te --> ch["check"]
        ja --> as["assemble"]
        ch --> bu["build"]
        as --> bu
    end
    subgraph M["Maven 페이즈 (default 생명주기)"]
        direction LR
        v["validate"] --> c["compile"] --> t["test"] --> p["package"] --> ve["verify"] --> i["install"] --> d["deploy"]
    end
```

1. **컴파일** — `src/main/java`를 **컴파일 클래스패스**로 컴파일해요. Gradle `classes`는 `compileJava`와 `processResources`(설정 파일 복사)를 묶은 태스크예요.
2. **테스트** — `src/test/java`를 컴파일해 실행해요. 하나라도 실패하면 빌드가 멈춰요.
3. **패키징** — jar로 묶어요. Gradle `build`는 `check`(테스트)와 `assemble`(jar)에 의존해요.
4. **Maven은 '이 페이즈까지'** — `mvn package`는 `validate`부터 `package`까지 **앞 페이즈를 모두** 실행해요. `install`은 내 PC 창고(`~/.m2`)에, `deploy`는 원격 창고에 올려요.

부트 Gradle 플러그인은 여기에 `bootJar`(실행 가능한 jar)를 끼우고, 일반 `jar`에는 `-plain`을 붙여요(8장).

### 4.2 의존성 구성 — "언제 필요한가?"로 고르기

의존성을 적을 때 고르는 `implementation`, `runtimeOnly` 같은 단어를 **구성(configuration)이라고** 해요. 고르는 기준은 세 질문이에요. **컴파일할 때 필요한가? 실행할 때 필요한가? 테스트에서만 필요한가?**

| Gradle 구성 | 컴파일 | 실행 | Spring Café 예 | Maven에서는 |
|---|:-:|:-:|---|---|
| `implementation` | ✅ | ✅ | `spring-boot-starter-webmvc` | `compile` (기본) |
| `runtimeOnly` | ❌ | ✅ | PostgreSQL JDBC 드라이버 | `runtime` |
| `compileOnly` | ✅ | ❌ | Lombok, 서블릿 API(톰캣이 제공할 때) | `provided` |
| `annotationProcessor` | 컴파일러가 실행 | ❌ | Lombok, `spring-boot-configuration-processor` | `annotationProcessorPaths` |
| `testImplementation` | 테스트만 | 테스트만 | `spring-boot-starter-test` | `test` |
| `testRuntimeOnly` | ❌ | 테스트만 | `junit-platform-launcher` | `test` |
| `developmentOnly` (Boot 플러그인) | ❌ | 개발 실행만 | `spring-boot-devtools` | `<optional>true</optional>` |
| `api` (`java-library` 플러그인) | ✅ + **소비자에게도** | ✅ | 멀티 모듈의 공용 모듈(5.4) | `compile` |

- **JDBC 드라이버가 `runtimeOnly`인 이유**: 내 코드는 `javax.sql.DataSource` 같은 표준 인터페이스만 쓰고 드라이버 클래스를 import하지 않아요. 실행 중에만 있으면 돼요.
- **`compileOnly`의 실제 예**: Spring Boot 4.1.1의 `spring-boot-webmvc` 모듈도 `compileOnly("jakarta.servlet:jakarta.servlet-api")`를 써요. 서블릿 API는 톰캣 같은 컨테이너가 실행 때 제공하니까요([[01-12_Jakarta_EE와_자바_표준|01-12]]).
- **`annotationProcessor`는 따로 적어요**: 애노테이션 프로세서는 컴파일러가 실행하는 코드라 일반 클래스패스와 분리된 **프로세서 경로**에 올려요. Lombok 공식 Gradle 설정도 두 구성을 **둘 다** 적어요([[01-13_Lombok과_보일러플레이트|01-13]]).

### 4.3 전이 의존성과 버전 충돌

`spring-boot-starter-webmvc` 한 줄이 무엇을 데려오는지 Boot 4.1.1 소스의 빌드 파일로 따라가 보면 이래요(일부).

```mermaid
flowchart LR
    me["Spring Café<br>build.gradle"] --> wm["spring-boot-starter-webmvc"]
    wm --> st["spring-boot-starter"]
    wm --> js["spring-boot-starter-jackson"]
    wm --> tc["spring-boot-starter-tomcat"]
    wm --> bwm["spring-boot-webmvc"]
    st --> lg["spring-boot-starter-logging<br>(logback, slf4j)"]
    st --> ac["spring-boot-autoconfigure"]
    bwm --> sw["spring-webmvc · spring-web"]
    sw --> sc["spring-context · spring-beans<br>spring-aop · spring-core"]
    tc --> te["tomcat-embed-core<br>tomcat-embed-el · websocket"]
```

내가 적은 건 한 줄인데, 실제 클래스패스에는 수십 개 jar가 올라가요. 문제는 **같은 라이브러리가 두 길로 다른 버전으로 들어올 때**예요. 두 도구의 규칙이 달라요.

| 도구 | 규칙 | 근거 |
|---|---|---|
| **Gradle** | 그래프 전체에서 요청된 버전 중 **가장 높은 버전** | "by default, selects the highest version" (Gradle 문서) |
| **Maven** | 의존성 트리에서 **내 프로젝트와 가장 가까운** 선언. 깊이가 같으면 **먼저 선언한 것** | "Maven picks the 'nearest definition'" (Maven 문서) |

이해를 위한 가상의 예예요. 결제사 SDK `pay-sdk`가 `json-lib 1.5`를, 쿠폰 라이브러리 `coupon-lib`가 `report-lib`를 거쳐 `json-lib 2.0`을 쓴다고 해 볼게요.

```
Spring Café
├── pay-sdk:3.0
│   └── json-lib:1.5          ← 깊이 2
└── coupon-lib:1.0
    └── report-lib:2.1
        └── json-lib:2.0      ← 깊이 3
```

- **Gradle**은 `json-lib 2.0`을 골라요(더 높음).
- **Maven**은 `json-lib 1.5`를 골라요(더 가까움).

같은 선언인데 도구에 따라 클래스패스가 달라져요. 만약 `report-lib`가 2.0에만 있는 메서드를 부르면, Maven 빌드에서만 실행 중에 `NoSuchMethodError`가 나요.

### 4.4 BOM — "버전은 한 곳에서 정한다"

충돌을 근본적으로 줄이는 방법은 **버전을 한 곳에서 정하는 것**이에요. 그 목록이 BOM이고, 스프링 부트는 버전마다 `spring-boot-dependencies` BOM을 내놓아요(소개는 [[00-01_스프링_생태계_지도|00-01]] 5장). 문제는 BOM을 **어떻게 적용하느냐**에 따라 힘이 달라진다는 거예요.

| 적용 방법 | BOM 버전의 힘 | 버전 바꾸기 |
|---|---|---|
| `io.spring.dependency-management` 플러그인 | 직접·전이 의존성 버전을 **통제** — Maven과 비슷한 경험 | `ext['slf4j.version'] = '…'` 같은 **프로퍼티** |
| Gradle `platform(…)` | **추천**. 그래프의 다른 요청이 더 높으면 그 버전이 이길 수 있어요 | Gradle 방식(`resolutionStrategy`, 제약 등) |
| Gradle `enforcedPlatform(…)` | **강제**. 그래프의 다른 버전을 덮어써요 | 같음 |
| Maven `spring-boot-starter-parent` 상속 | 부모의 `<dependencyManagement>`가 통제 | `<properties>`에서 프로퍼티 덮어쓰기 |
| Maven `<scope>import</scope>` | 통제 (부모 POM은 따로 쓸 수 있음) | 내 `<dependencyManagement>`에 **BOM보다 먼저** 적기 |

Boot Gradle 플러그인 문서의 요약: 플러그인은 **프로퍼티로 버전을 바꿀 수 있고**, Gradle 기본 BOM 지원은 **빌드가 더 빠를 가능성**이 있어요.

**스타터**는 **무엇을** 데려올지, **BOM**은 **몇 버전으로** 데려올지 정해요. 스타터 설계는 [[05-03_스타터와_의존성_관리|05-03]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

> 아래 빌드 파일은 Spring Boot 4.1.1 레퍼런스·Gradle 플러그인 문서의 형식을 따랐어요. 이 환경에서는 원격 저장소에 접근할 수 없어 빌드 실행 대신 Boot 4.1.1 소스(`spring-boot-dependencies`, 각 스타터의 빌드 파일)와 대조했어요.

### 5.1 Spring Café의 `build.gradle` (Groovy DSL)

```groovy
plugins {
    id 'java'                                                    // ① 컴파일·테스트·jar 태스크
    id 'org.springframework.boot' version '4.1.1'                // ② bootJar, bootRun, -parameters …
    id 'io.spring.dependency-management' version '1.1.7'         // ③ Boot BOM을 자동으로 import
}

group = 'com.springcafe'
version = '0.0.1-SNAPSHOT'

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)             // ④ 이 JDK로 컴파일·테스트
    }
}

repositories {
    mavenCentral()                                               // ⑤ 창고 위치
}

dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'    // ⑥ 버전 없음
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    runtimeOnly 'org.postgresql:postgresql'                                 // ⑦ 실행 때만

    compileOnly 'org.projectlombok:lombok'                                  // ⑧ 컴파일 때만 +
    annotationProcessor 'org.projectlombok:lombok'                          //    프로세서 경로
    annotationProcessor 'org.springframework.boot:spring-boot-configuration-processor'

    developmentOnly 'org.springframework.boot:spring-boot-devtools'         // ⑨ bootJar에 안 들어감
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
}

tasks.named('test') {
    useJUnitPlatform()                                                      // ⑩ JUnit 5로 테스트
}
```

① `java` 플러그인이 4.1의 태스크들을 만들어요.
② Boot 플러그인은 Gradle **8.14 이상 또는 9.x**를 요구해요(8장).
③ 이 플러그인이 있으면 Boot 플러그인이 `spring-boot-dependencies` BOM을 **자동 import**해요. 1.1.7은 Boot 4.1.1 BOM이 관리하는 버전이에요.
④ **툴체인**: Gradle을 실행하는 JDK와 별개로 컴파일·테스트용 JDK를 정해요. Gradle 9 데몬은 JVM 17 이상에서 돌고, Java 25는 Gradle 9.1.0부터 지원해요.
⑤ 의존성을 내려받을 원격 창고예요.
⑥ ⑦ 버전은 BOM이 채워요(Boot 4.1.1 기준 PostgreSQL 드라이버 `42.7.13`).
⑧ Lombok은 **두 구성 모두** 필요하고, 프로세서끼리는 **Lombok을 먼저** 적어요(7장 함정 3).
⑨ `developmentOnly`는 Boot 플러그인이 만든 구성이에요. `bootRun`에는 들어가고 실행 jar에는 안 들어가요.
⑩ `junit-platform-launcher`는 Boot 4.1 Gradle 플러그인이 `spring-boot-starter-test`에 자동으로 붙여 줘요(8장).

### 5.2 같은 빌드를 Kotlin DSL + 버전 카탈로그로

**Kotlin DSL**(`build.gradle.kts`)은 같은 빌드를 코틀린 문법으로 적은 거예요. Gradle 8.2부터 `gradle init`의 기본값이 됐고, IDE 자동 완성이 정확해요. **버전 카탈로그**는 좌표와 버전을 `gradle/libs.versions.toml` 한 파일에 모아요(Gradle 7.4에서 정식 기능).

```toml
# gradle/libs.versions.toml
[versions]
spring-boot = "4.1.1"
mapstruct = "1.6.3"                       # ① Boot BOM에 없는 라이브러리는 여기서 버전 관리 (2026-10 기준 공식 설치 문서 버전)

[libraries]
boot-starter-webmvc = { module = "org.springframework.boot:spring-boot-starter-webmvc" }   # ② 버전 없음
mapstruct = { module = "org.mapstruct:mapstruct", version.ref = "mapstruct" }
mapstruct-processor = { module = "org.mapstruct:mapstruct-processor", version.ref = "mapstruct" }

[plugins]
spring-boot = { id = "org.springframework.boot", version.ref = "spring-boot" }
```

```kotlin
// build.gradle.kts
plugins {
    java
    alias(libs.plugins.spring.boot)                                   // ③
}

dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))  // ④
    implementation(libs.boot.starter.webmvc)                          // ⑤ 별칭의 '-'가 '.'으로
    implementation(libs.mapstruct)
    annotationProcessor(libs.mapstruct.processor)
}
```

① MapStruct는 Boot 4.1.1 BOM에 **없어요**. 이런 라이브러리 버전을 카탈로그 한곳에서 관리해요.
② 버전을 비워 두면 BOM이 채워요. ③ `[plugins]`의 별칭을 `alias(...)`로 써요.
④ 이번엔 dependency-management 플러그인 대신 Gradle 기본 BOM 지원(`platform`)을 썼어요. `BOM_COORDINATES`는 Boot 플러그인 버전에 맞는 BOM 좌표 상수예요. platform은 **선언한 구성(과 그것을 상속한 구성)에만** 적용돼서, `annotationProcessor`에서 버전을 비우려면 거기에도 선언해야 해요.
⑤ 별칭의 `-`는 접근자에서 `.`이 돼요. 오타는 IDE에서 바로 드러나요.

### 5.3 Maven `pom.xml` 읽기

```xml
<project>
  <modelVersion>4.0.0</modelVersion>
  <parent>                                                  <!-- ① 버전은 여기 하나 -->
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.1</version>
  </parent>

  <groupId>com.springcafe</groupId>
  <artifactId>cafe</artifactId>
  <version>0.0.1-SNAPSHOT</version>

  <properties>
    <java.version>25</java.version>                         <!-- ② 기본값 17 -->
  </properties>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>   <!-- ③ scope 생략 = compile -->
    </dependency>
    <dependency>
      <groupId>org.postgresql</groupId>
      <artifactId>postgresql</artifactId>
      <scope>runtime</scope>                                <!-- ④ = runtimeOnly -->
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>                                              <!-- ⑤ 실행 가능한 jar로 repackage -->
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>
</project>
```

① **부모 POM**을 상속하면 BOM·컴파일 설정·플러그인 설정을 함께 물려받아요. 부모의 기본값은 Java 17 컴파일 레벨, UTF-8, **`-parameters` 컴파일**, `repackage` 실행 등이에요(Boot 문서).
② 부모는 `java.version`으로 `maven.compiler.release`를 정해요.
③ ④ `<scope>`가 Gradle 구성에 대응해요(`test` = `testImplementation`, 4.2 표).
⑤ 플러그인 설정은 부모에 있어서 좌표만 적어요. `mvn package`가 실행 가능한 jar를 만들어요.

회사 공통 부모 POM 때문에 상속할 수 없다면 `spring-boot-dependencies`를 `<scope>import</scope>`로 가져와요. 이때는 **BOM만** 오고, 프로퍼티 덮어쓰기 대신 바꿀 의존성을 내 `<dependencyManagement>`에 **BOM보다 먼저** 적어요.

### 5.4 멀티 모듈 기초 — 도메인과 앱 나누기

Spring Café가 커져 도메인 모델(`Member`, `Order`, `DiscountPolicy` …)을 별도 모듈로 떼어 낸다고 해 볼게요.

```groovy
// settings.gradle
rootProject.name = 'spring-cafe'
include 'cafe-domain', 'cafe-app'                                 // ① 두 하위 프로젝트

// cafe-domain/build.gradle
plugins { id 'java-library' }                                      // ② api 구성을 쓰려면
dependencies {
    api platform('org.springframework.boot:spring-boot-dependencies:4.1.1')
    api 'jakarta.validation:jakarta.validation-api'                // ③ 공개 API에 드러나는 타입
    implementation 'org.slf4j:slf4j-api'                           // ④ 내부에서만 쓰는 것
}

// cafe-app/build.gradle  (5.1의 플러그인 블록과 같음)
dependencies {
    implementation project(':cafe-domain')                        // ⑤ 모듈 간 의존
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
}
```

① 어떤 모듈이 있는지 정해요. Maven에서는 부모 POM(`<packaging>pom</packaging>`)의 `<modules>`가 같은 역할이에요.
② `api`는 `java-library` 플러그인에만 있어요.
③ `Member`에 붙은 `@NotBlank`를 `cafe-app`도 컴파일해야 하니 **소비자에게 노출되는** `api`로 적어요.
④ 내부에서만 쓰니 `implementation` — `cafe-app`의 컴파일 클래스패스에 새지 않아요.
⑤ 같은 빌드의 다른 모듈에 의존해요.

### 5.5 "이 jar는 어디서 왔지?" — 추적 명령

```bash
./gradlew dependencies --configuration runtimeClasspath          # 실행 클래스패스 전체 트리
./gradlew dependencyInsight --dependency json-lib --configuration runtimeClasspath
                                                                 # 한 라이브러리가 왜 그 버전인지
./mvnw dependency:tree                                           # Maven 트리
```

Gradle 트리에서 `1.5 -> 2.0`은 "1.5를 요청했지만 충돌 해결 등으로 2.0이 선택됨", `(*)`는 "위에서 이미 펼친 부분이라 생략"이라는 뜻이에요. `dependencyInsight`는 **선택 이유**(충돌 해결, BOM 제약 등)까지 보여 줘요.

> [!example] 🧪 직접 해보기 — 부트 플러그인이 몰래 켜 주는 `-parameters`
> 스프링이 `@PathVariable String menuName`의 이름 `menuName`을 알아내려면 컴파일된 클래스에 **파라미터 이름**이 남아 있어야 해요. 아래 순수 Java 코드로 확인해 보세요 (JDK 21에서 실행).
> ```java
> import java.lang.reflect.Method;
> import java.lang.reflect.Parameter;
>
> public class ParamNames {
>     public String findMenu(String menuName, int size) { return menuName + ":" + size; }
>
>     public static void main(String[] args) throws Exception {
>         Method m = ParamNames.class.getMethod("findMenu", String.class, int.class);
>         for (Parameter p : m.getParameters()) {
>             System.out.println(p.getName() + " (isNamePresent=" + p.isNamePresent() + ")");
>         }
>     }
> }
> ```
> ```bash
> javac -d a ParamNames.java && java -cp a ParamNames
> # 출력: arg0 (isNamePresent=false)
> #       arg1 (isNamePresent=false)
> javac -parameters -d b ParamNames.java && java -cp b ParamNames
> # 출력: menuName (isNamePresent=true)
> #       size (isNamePresent=true)
> ```
> 부트 Gradle 플러그인과 `spring-boot-starter-parent`는 `-parameters`를 **자동으로** 붙여요. 없으면? 7장 함정 2.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`implementation`이나 `api`나 똑같다. 그냥 다 `api`로 쓰면 편하다"
> **왜 그렇게 생각하기 쉬울까?** 단일 모듈 앱에서는 결과가 같아 보이고, 예전 `compile` 구성은 둘을 구분하지 않았어요.
> ✅ **사실**: `api`는 의존성을 **소비자의 컴파일 클래스패스까지 새게** 해요. Gradle 문서는 "Prefer the `implementation` configuration over `api` when possible"이라며 클래스패스 오염 방지, 빠른 컴파일, 재컴파일 감소를 이유로 들어요. `api`는 **공개 시그니처에 그 타입이 드러날 때만** 써요.

> [!failure] ❌ 오해 2: "BOM에 적힌 버전이 언제나 쓰인다"
> **왜 그렇게 생각하기 쉬울까?** 스타터에 버전을 안 적어도 BOM 버전이 들어오니까요.
> ✅ **사실**: 적용 방식에 따라 달라요. Gradle `platform()`은 **추천**이라 그래프의 다른 요청이 더 높으면 그 버전이 이겨요. dependency-management 플러그인도 **내가 버전을 직접 적은 의존성**은 BOM보다 우선해요(플러그인 문서의 `overriddenByDependencies` 기본 동작). 실제 선택 결과는 항상 `dependencyInsight`로 확인하세요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 컴파일은 되는데 실행 중 `NoSuchMethodError`·`ClassNotFoundException`
> **증상**: 새 라이브러리를 추가한 뒤, 특정 기능을 호출할 때만 `NoSuchMethodError`가 나요.
> **원인**: 전이 의존성 충돌로 **기대와 다른 버전**이 클래스패스에 올라갔어요. 컴파일 때와 실행 때 클래스패스가 다를 수도 있어요.
> **해결**: `dependencyInsight`로 선택 이유를 보고, BOM이 관리하는 라이브러리면 **BOM 프로퍼티**(`ext['xxx.version']`, Maven `<properties>`)로, 아니면 직접 버전 선언이나 `exclude`로 맞춰요. Boot 문서도 "Each Spring Boot release is designed and tested against a specific set of third-party dependencies"라며 덮어쓰기를 조심하라고 하니, 바꾼 이유를 주석으로 남겨요.

> [!warning] ⚠️ 함정 2: 부트 플러그인 없이 빌드했더니 `@PathVariable` 이름을 못 찾는다
> **증상**: 회사 공통 빌드 스크립트나 IDE 자체 빌드로 실행하니 `Name for argument of type [java.lang.String] not specified, and parameter name information not available via reflection. Ensure that the compiler uses the '-parameters' flag.`
> **원인**: Spring Framework 6.1부터 바이트코드를 파싱해 파라미터 이름을 추측하던 `LocalVariableTableParameterNameDiscoverer`가 **제거**됐어요. 이제 `-parameters`로 컴파일된 이름만 써요.
> **해결**: 컴파일 옵션에 `-parameters`를 넣거나(부트 플러그인·부모 POM은 자동), `@PathVariable("menuName")`처럼 이름을 명시해요. IDE의 빌드·실행도 Gradle·Maven에 맡기면 같은 옵션이 적용돼요.

> [!warning] ⚠️ 함정 3: Lombok과 configuration-processor의 순서
> **증상**: Lombok `@Getter`/`@Setter`를 쓴 `@ConfigurationProperties` 클래스의 설정 메타데이터(IDE 자동 완성의 재료)가 기대대로 생기지 않아요.
> **원인**: 메타데이터 프로세서는 접근자 메서드를 보고 속성을 찾는데, Lombok보다 먼저 돌면 생성될 메서드를 못 볼 수 있어요.
> **해결**: Boot 문서대로 Gradle에서는 `annotationProcessor`에 **Lombok을 먼저** 적고, Maven에서는 컴파일러 플러그인의 `annotationProcessors`에 순서대로 나열해요.

**베스트 프랙티스**

- **래퍼를 커밋하세요** — `gradlew`, `gradle/wrapper/` 를 저장소에 넣으면 누구나 같은 Gradle 버전으로 빌드해요. 로컬에 설치된 `gradle` 명령을 쓰지 마세요.
- **버전은 한곳에서** — 스프링 계열은 Boot BOM에 맡기고, BOM에 없는 것(MapStruct, Spring Cloud 등)은 버전 카탈로그나 별도 BOM(`spring-cloud-dependencies`)으로 모아요.
- **구성은 가장 좁게** — 기본은 `implementation`, 실행만 필요하면 `runtimeOnly`, 공개 API에 드러날 때만 `api`.
- **툴체인으로 JDK 고정** — CI와 개발자 PC의 JDK가 달라도 같은 JDK로 컴파일돼요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 부트 Gradle 플러그인이 적용될 때 (펼치기)
> `id 'org.springframework.boot'`를 적으면 `SpringBootPlugin#apply`가 실행돼요.
> ```java
> public void apply(Project project) {
>     verifyGradleVersion();                 // 8.14 미만이면 GradleException
>     createExtension(project);              // springBoot { … } 블록
>     Configuration bootArchives = createBootArchivesConfiguration(project);
>     registerPluginActions(project, bootArchives);
> }
> ```
> `registerPluginActions`는 `JavaPluginAction`, `DependencyManagementPluginAction` 등을 등록하고 **해당 플러그인이 적용될 때만** 실행해요(`project.getPlugins().withType(...)`). Boot 플러그인은 **다른 플러그인에 반응**하는 구조예요.
>
> `JavaPluginAction#execute`에서 이 장과 관련된 일만 추리면 이래요.
> - `classifyJarTask` — 일반 `jar`의 분류자를 `"plain"`으로
> - `configureBootJarTask` · `configureBuildTask` — `bootJar` 생성, `assemble`이 의존
> - `configureDevelopmentOnlyConfiguration` — `developmentOnly` 구성 생성
> - `configureUtf8Encoding` · `configureParametersCompilerArg` — UTF-8, `"-parameters"`
> - `configureSpringBootStarterTestToDependOnJUnitPlatformLauncher` — `spring-boot-starter-test`에 `junit-platform-launcher` 의존성 추가(컴포넌트 메타데이터 규칙)
>
> 📁 `spring-boot/build-plugin/spring-boot-gradle-plugin/.../gradle/plugin/SpringBootPlugin.java`, `.../JavaPluginAction.java` (v4.1.1)

> [!info]- 🔬 소스 코드로 확인 2 — BOM은 누가, 어떻게 import할까 (펼치기)
> BOM 좌표는 플러그인 버전에서 만들어져요.
> ```java
> public static final String BOM_COORDINATES = "org.springframework.boot:spring-boot-dependencies:"
>         + SPRING_BOOT_VERSION;
> ```
> dependency-management 플러그인이 적용되면 `DependencyManagementPluginAction`이 이 좌표를 Maven BOM으로 import해요.
> ```java
> extension.imports((importsHandler) -> importsHandler.mavenBom(SpringBootPlugin.BOM_COORDINATES));
> ```
> 그래서 BOM 좌표를 한 번도 안 적어도 버전이 채워져요. dependency-management 플러그인을 빼면 이 액션이 실행되지 않으니, 5.2처럼 `platform(BOM_COORDINATES)`를 직접 선언해야 해요.
>
> `ext['slf4j.version']` 같은 **프로퍼티 이름**은 BOM 빌드 로직의 `Library` 클래스가 `library("SLF4J", …)`의 이름에서 기계적으로 만들어요 — `name.toLowerCase(Locale.ENGLISH).replace(' ', '-') + ".version"`. 그래서 `"Spring Framework"` → `spring-framework.version`, `"Lombok"` → `lombok.version`이에요.
>
> 📁 `.../gradle/plugin/SpringBootPlugin.java`, `.../DependencyManagementPluginAction.java`, `buildSrc/.../build/bom/Library.java` (v4.1.1)

> [!info]- 🔬 소스 코드로 확인 3 — 스프링은 파라미터 이름을 어떻게 알까 (펼치기)
> Framework 7.0.9의 `DefaultParameterNameDiscoverer` 생성자예요.
> ```java
> public DefaultParameterNameDiscoverer() {
>     if (KOTLIN_REFLECT_PRESENT) {
>         addDiscoverer(new KotlinReflectionParameterNameDiscoverer());
>     }
>     // Recommended approach on Java: compilation with -parameters.
>     addDiscoverer(new StandardReflectionParameterNameDiscoverer());
> }
> ```
> 자바 코드는 `StandardReflectionParameterNameDiscoverer` — 즉 5.5 🧪의 `Parameter#getName()` — 에만 기대요. 이름이 없으면 `AbstractNamedValueMethodArgumentResolver`가 7장 함정 2의 예외 메시지를 던져요. **빌드 설정 한 줄이 런타임 동작을 바꾸는** 대표 사례예요.
>
> 📁 `spring-core/.../core/DefaultParameterNameDiscoverer.java`, `spring-web/.../web/method/annotation/AbstractNamedValueMethodArgumentResolver.java` (v7.0.9)

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Gradle 7.0 | `compile` · `runtime` 구성 **제거** (`testCompile` → `testImplementation`) | 옛 블로그의 `compile '…'`은 지금 Gradle에서 실패해요 |
> | Gradle 7.4 | 버전 카탈로그 정식 기능 | `libs.versions.toml` 표준화 |
> | Gradle 8.2 (2023) | `gradle init`의 기본 DSL이 **Kotlin DSL** | 새 예제가 `.kts`로 많이 바뀜 |
> | Spring Framework 6.1 | `LocalVariableTableParameterNameDiscoverer` 제거 | `-parameters` 컴파일이 사실상 필수 |
> | Gradle 9.0.0 (2025-07-31) | 데몬 실행에 **JVM 17 이상**, Configuration Cache가 "preferred mode", Kotlin 2.2 · Groovy 4 내장 | 오래된 플러그인·스크립트 API 정리 |
> | Gradle 9.1.0 | Java 25 실행·툴체인 지원 | Java 25 LTS 프로젝트의 최소 Gradle |
> | Spring Boot 4.0 / 4.1 | 기술별 모듈·스타터 정리(`spring-boot-starter-web` → `-webmvc` 권장), 지원 빌드 도구: **Maven 3.6.3+ · Gradle 8.14+/9.x** | 3.x 프로젝트 이전 시 Gradle 버전부터 확인 |
>
> 스프링 부트는 두 도구 모두에 **BOM + 플러그인**이라는 같은 장치를 제공해, 어느 도구를 써도 같은 버전 조합과 같은 컴파일 옵션을 얻게 해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 빌드 도구 = **좌표 선언 → 창고에서 받기(전이 포함) → 클래스패스 → 컴파일·테스트·패키징**.
> - 구성은 "언제 필요한가"로 고른다: `implementation`(둘 다) · `runtimeOnly`(실행) · `compileOnly`(컴파일) · `annotationProcessor`(프로세서) · `test…`(테스트) · `api`(소비자에게도).
> - 충돌 해결: **Gradle은 높은 버전, Maven은 가까운 선언**. 추적은 `dependencyInsight` / `dependency:tree`.
> - BOM은 버전의 단일 출처. dependency-management 플러그인·부모 POM은 **통제 + 프로퍼티 덮어쓰기**, `platform()`은 **추천**, `enforcedPlatform()`은 **강제**.
> - 🔑 **한 문장 암기**: "**무엇을은 스타터가, 몇 버전은 BOM이, 어떻게는 플러그인이.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[00-01_스프링_생태계_지도|00-01 BOM과 릴리스 트레인]], [[01-05_클래스로더와_클래스패스|01-05 클래스패스]], [[01-03_애노테이션과_리플렉션|01-03 리플렉션]]
- 이 장을 기반으로 하는 개념: [[01-13_Lombok과_보일러플레이트|01-13 Lombok·MapStruct(애노테이션 프로세서)]] → [[05-03_스타터와_의존성_관리|05-03 스타터와 의존성 관리]] → [[19-01_계층형_아키텍처와_패키지_구조|19-01 모듈·패키지 구조]]

---

## 11. 🏋️ 연습 문제

**문제 1. (설계 선택)** Spring Café에 아래 의존성을 추가해요. 각각 어떤 Gradle 구성이 맞을까요?
(가) `org.postgresql:postgresql` (나) `org.springframework.boot:spring-boot-devtools` (다) `org.mapstruct:mapstruct-processor` (라) `org.springframework.boot:spring-boot-starter-test`

> [!success]- 정답과 해설
> (가) **`runtimeOnly`** — 코드는 JDBC 표준 인터페이스만 써요. (나) **`developmentOnly`** — 개발용 도구라 실행 jar에 들어가면 안 돼요. (다) **`annotationProcessor`** — 컴파일러가 실행하는 코드 생성기예요. (라) **`testImplementation`**.

**문제 2. (출력 예측)** 4.3의 의존성 트리를 Gradle과 Maven으로 각각 빌드하면 `json-lib`는 몇 버전이 선택될까요? 그리고 Maven에서 `pay-sdk`와 `coupon-lib`의 **선언 순서만** 바꾸면 결과가 바뀔까요?

> [!success]- 정답과 해설
> Gradle은 **2.0**(가장 높은 버전), Maven은 **1.5**(깊이 2로 더 가까움)예요. 선언 순서를 바꿔도 Maven 결과는 **그대로 1.5**예요. "먼저 선언한 것이 이긴다"는 규칙은 **깊이가 같을 때만** 쓰이고, 여기서는 깊이가 2 대 3으로 달라요.

**문제 3. (버그 찾기)** 아래 빌드로 컴파일하니 `cannot find symbol: method getName()` 오류가 나요. `Member` 클래스에는 Lombok `@Getter`가 붙어 있어요. 무엇이 빠졌을까요?

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    compileOnly 'org.projectlombok:lombok'
}
```

> [!success]- 정답과 해설
> **`annotationProcessor 'org.projectlombok:lombok'`이** 빠졌어요. `compileOnly`는 애노테이션 **타입**만 컴파일 클래스패스에 올리고, getter를 **생성하는** 프로세서는 `annotationProcessor` 경로에 있어야 javac가 실행해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Gradle의 `implementation`과 `api`의 차이는 무엇인가요?
> 둘 다 컴파일·실행에 필요한 의존성이지만, `api`는 **소비자 모듈의 컴파일 클래스패스에도 노출**하고 `implementation`은 노출하지 않습니다. `api`는 `java-library` 플러그인이 제공하며 공개 시그니처에 그 타입이 드러날 때만 씁니다. `implementation`이 기본이면 소비자 클래스패스가 작아져 컴파일이 빨라지고, 내부 의존성 변경 시 재컴파일이 줄어듭니다.
>
> ↳ **꼬리 질문**: Maven에는 왜 이 구분이 없나요? → Maven의 `compile` 스코프는 전이적으로 노출돼 `api`에 가깝고, `implementation` 같은 '노출하지 않는 컴파일 의존성' 스코프가 없습니다.

> [!question]- Q. 전이 의존성 버전 충돌은 어떻게 해결되고, 어떻게 진단하나요?
> Gradle은 그래프 전체에서 요청된 **가장 높은 버전**을, Maven은 트리에서 **가장 가까운 선언**(같은 깊이면 먼저 선언)을 고릅니다. 진단은 `./gradlew dependencyInsight --dependency <이름> --configuration runtimeClasspath`나 `mvn dependency:tree`로 선택 경로와 이유를 봅니다. 해결은 BOM으로 버전을 한곳에서 정하고, 필요하면 BOM 프로퍼티·직접 선언·`exclude`로 맞춥니다.
>
> ↳ **꼬리 질문**: 컴파일은 되는데 실행 중 `NoSuchMethodError`가 나는 이유는? → 컴파일 때 본 버전과 실행 클래스패스에 올라간 버전이 달라, 컴파일된 호출이 가리키는 메서드가 실제 jar에 없기 때문입니다.

> [!question]- Q. 스프링 부트 Gradle 플러그인은 무엇을 해 주나요?
> `java` 플러그인에 반응해 실행 가능한 jar를 만드는 `bootJar`와 `bootRun`을 등록하고(`assemble`이 `bootJar`에 의존, 일반 jar는 `plain`), `developmentOnly` 구성·UTF-8·`-parameters`를 설정합니다. dependency-management 플러그인이 있으면 Boot BOM을 자동 import합니다.
>
> ↳ **꼬리 질문**: `-parameters`는 왜 중요한가요? → Spring 6.1부터 바이트코드 파싱으로 파라미터 이름을 추측하지 않아서, `@PathVariable`·`@RequestParam`에 이름을 생략하려면 `-parameters`로 컴파일해야 합니다.

---

## ✅ 셀프 체크

- [ ] Gradle의 `compileJava → classes → test/jar → check/assemble → build`와 Maven의 `compile → test → package`를 대응시켜 말할 수 있다
- [ ] 의존성마다 알맞은 구성(`implementation`·`runtimeOnly`·`compileOnly`·`annotationProcessor`·`testImplementation`·`api`)을 고를 수 있다
- [ ] Gradle(높은 버전)과 Maven(가까운 선언)의 충돌 규칙을 말하고, `dependencyInsight`로 원인을 찾을 수 있다
- [ ] BOM을 플러그인 · `platform()` · `enforcedPlatform()` · 부모 POM · import 스코프로 쓸 때의 차이를 설명할 수 있다
- [ ] `pom.xml`과 `libs.versions.toml`을 읽고, `settings.gradle` + `java-library`로 두 모듈 빌드를 만들 수 있다

## 📚 참고 자료

- [Gradle — The Java Library Plugin (api vs implementation)](https://docs.gradle.org/current/userguide/java_library_plugin.html) — 확인 2026-10-22 (Gradle 9.8.2 문서)
- [Gradle — The Java Plugin (태스크 그래프)](https://docs.gradle.org/current/userguide/java_plugin.html) · [Graph Resolution (충돌 해결)](https://docs.gradle.org/current/userguide/graph_resolution.html) · [Version Catalogs](https://docs.gradle.org/current/userguide/version_catalogs.html) · [Compatibility Matrix](https://docs.gradle.org/current/userguide/compatibility.html) — 확인 2026-10-22
- [Gradle 9.0.0 Release Notes](https://docs.gradle.org/9.0.0/release-notes.html) · [Gradle 7.4 Release Notes](https://docs.gradle.org/7.4/release-notes.html) · [Upgrading from Gradle 6.x (compile 제거)](https://docs.gradle.org/current/userguide/upgrading_version_6.html) · [Gradle Blog — Kotlin DSL is now the default](https://blog.gradle.org/kotlin-dsl-is-now-the-default-for-new-gradle-builds) — 확인 2026-10-22
- [Maven — Introduction to the Dependency Mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html) · [Introduction to the Build Lifecycle](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html) — 확인 2026-10-22
- [Spring Dependency Management Plugin Reference (1.1.7)](https://docs.spring.io/dependency-management-plugin/docs/current/reference/html/) — 확인 2026-10-22
- [Spring Framework 6.1 Release Notes (파라미터 이름)](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-6.1-Release-Notes) — 확인 2026-10-22
- [Project Lombok — Gradle 설정](https://projectlombok.org/setup/gradle) — 확인 2026-10-22
- 소스 대조: `spring-boot` v4.1.1 — Gradle 플러그인 문서(`managing-dependencies.adoc`, `reacting.adoc`), Maven 플러그인 문서(`using.adoc`), `system-requirements.adoc`, `SpringBootPlugin`, `JavaPluginAction`, `DependencyManagementPluginAction`, `buildSrc/.../bom/Library.java`, `platform/spring-boot-dependencies/build.gradle`, `starter/spring-boot-starter-webmvc` · `spring-boot-starter` · `spring-boot-starter-test`, `module/spring-boot-webmvc/build.gradle`, `starter/spring-boot-starter-parent/build.gradle`, 설정 메타데이터 프로세서 문서 · `spring-framework` v7.0.9 — `DefaultParameterNameDiscoverer`, `AbstractNamedValueMethodArgumentResolver`
- `ParamNames` 예제: JDK 21에서 `javac` / `javac -parameters`로 실제 실행한 출력

---

⬅️ 이전: [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿과 서블릿 컨테이너(Tomcat)]] · 🗺 [[01-00_Java와_웹_기초_개요|파트 지도]] · ➡️ 다음: [[01-12_Jakarta_EE와_자바_표준|01-12 Jakarta EE와 javax → jakarta]]
