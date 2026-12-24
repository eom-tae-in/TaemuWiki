---
id: "20-07"
title: Gradle 핵심
part: "[[20-00_빌드·모듈·배포_지도]]"
level: 3
since: "Gradle 1.0 (2012)"
checked_jdk: 25
status: review
prereq: ["[[20-06_Maven_핵심]]", "[[20-02_클래스패스와_의존성_지옥]]"]
aliases: [Gradle, 그레이들, gradlew, Gradle Wrapper, build.gradle.kts, settings.gradle.kts, Kotlin DSL, 태스크 그래프, task graph, 초기화 단계, 구성 단계, 실행 단계, UP-TO-DATE, 증분 빌드, incremental build, 컴파일 회피, compile avoidance, ABI, java-library, implementation, api, compileOnly, runtimeOnly, compileClasspath, runtimeClasspath, 가장 높은 버전, optimistic upgrade, dependencyInsight, strictly, failOnVersionConflict, constraints, platform, 버전 카탈로그, libs.versions.toml, 빌드 캐시, build cache, FROM-CACHE, 구성 캐시, configuration cache, Gradle 데몬, Gradle Module Metadata]
tags: [java/build, level/3, interview]
---

# 20-07. Gradle 핵심 — 태스크 그래프, 증분 빌드, 그리고 "가장 높은 버전" 규칙

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(20-06) Maven은 정해진 생명주기를 따라 플러그인을 실행하고, 버전 충돌에선 **가장 가까운** 버전을 골랐어요.
> **이 노트**에서는 설치된 Gradle 8.14.3을 오프라인으로 돌려요. 파일 저장소와 세 모듈(api·core·app) 프로젝트를 만들었어요. `:app:build` 하나가 태스크 22개로 펼쳐졌어요. 두 번째 빌드는 컴파일을 전부 건너뛰었어요(UP-TO-DATE). api 모듈의 private 메서드 몸통만 바꾸자 **api만** 다시 컴파일했고, public 메서드를 추가하자 셋 다 다시 컴파일했어요(컴파일 회피). core가 api 모듈을 `implementation`으로 쓰자 app이 컴파일되지 않았어요. 같은 버전 충돌 그래프에서 Maven은 money 1.0을 골랐지만 Gradle은 **2.0**을 골랐어요. clean 뒤에도 빌드 캐시에서 컴파일 결과를 가져왔어요.
> **다음**은 의존성을 "고정하고 검증하는" 일이에요: [[20-08_의존성_관리와_공급망_보안|20-08 의존성 관리와 공급망 보안]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **Gradle은 빌드 스크립트(Kotlin·Groovy 코드)를 실행해 "무엇이 무엇에 기대는지" 태스크 그래프를 만들고, 요청한 태스크에 필요한 것만, 그중에서도 입력이 바뀐 것만 실행하는 빌드 도구예요. 의존성은 Maven 저장소에서 받지만, 같은 라이브러리의 버전이 부딪히면 가장 가까운 것이 아니라 가장 높은 버전을 골라요.**

> [!tip] 🏭 자바 공장 비유 — 작업 카드 보드와 작업 일지
> Gradle 공장엔 고정된 공정표가 없어요. 대신 **작업 카드 보드**가 있어요. 카드(태스크)마다 "필요한 재료(입력), 만드는 물건(출력), 먼저 끝나야 할 카드"가 적혀 있어요.
> - 공장장은 작업 지시서(빌드 스크립트)를 **실행해서** 그날의 카드 보드를 짜요(구성 단계). 지시서가 문서가 아니라 프로그램이에요.
> - 주문이 들어오면 그 카드와 먼저 끝나야 할 카드들만 골라 순서대로 일해요(실행 단계).
> - **작업 일지**에 카드별 재료와 물건의 지문을 적어 둬요. 재료가 그대로면 그 카드는 건너뛰어요(UP-TO-DATE). 공용 **창고**(빌드 캐시)에 같은 재료로 만든 물건이 있으면 그걸 꺼내 와요(FROM-CACHE).
> - 옆 라인엔 **외부 사양서**(ABI)만 넘겨요. 내부 공정만 바꿨으면 옆 라인은 다시 일하지 않아요(컴파일 회피).
>
> **비유가 깨지는 지점**: 같은 부품이 두 버전으로 들어오면 Gradle은 더 새 것을 골라요. 진짜 공장이라면 새 부품이 옛 자리에 맞는지 검사하겠지만, Gradle은 **검사하지 않고** 맞을 거라고 가정해요(6절). 그리고 지시서가 프로그램이라, 지시서 안에서 오래 걸리는 일을 하면 주문마다 공장 전체가 느려져요(3절).

## 2. 그림으로 먼저

![[20-07_gradle.svg]]

> [!note] 🎬 장면 해설
> ① 초기화(어떤 프로젝트들?) → 구성(빌드 스크립트 실행 → 태스크 그래프) → 실행(필요한 태스크만). `:app:build`는 core·api의 컴파일과 jar까지 태스크 22개로 펼쳐졌어요(실측).
> ② 두 번째 빌드는 세 모듈의 `compileJava`가 모두 UP-TO-DATE. 입력·출력의 **내용**이 그대로라서예요.
> ③ api의 private 메서드 몸통만 바꾸면 api만 다시 컴파일하고 core·app은 건너뛰어요. public 메서드를 추가하면 셋 다 다시 컴파일해요.
> ④ core가 api 모듈을 `implementation`으로 쓰면 app의 **컴파일** 경로에서 api가 빠져 `package api does not exist`. 실행 경로엔 남아 있어요.
> ⑤ money 1.0(가까움)과 2.0(멂)이 부딪히면 Gradle은 **2.0**. Maven(20-06)은 1.0이었어요.
> ⑥ `strictly("1.0")`로 낮추거나, `failOnVersionConflict()`로 충돌을 빌드 실패로 만들어요.
> ⑦ 빌드 캐시는 clean 뒤에도 결과를 가져오고, 구성 캐시는 빌드 스크립트 실행을 건너뛰고, 데몬은 JVM을 데워 둬요.

## 3. 세 단계와 태스크 그래프

실습은 파일 저장소 하나와 세 모듈짜리 프로젝트를 만들어요. `api`(상품 `Item` 레코드) ← `core`(장바구니 `Cart`) ← `app`(실행). 핵심 파일 세 개예요.

```kotlin
// settings.gradle.kts — 초기화 단계: 어떤 프로젝트가 있나
rootProject.name = "shop"
include("api", "core", "app")
dependencyResolutionManagement {
    repositories { maven { url = uri("repo") } }        // 실습용 파일 저장소(오프라인)
}
```

```toml
# gradle/libs.versions.toml — 버전 카탈로그: 좌표와 버전을 한 파일에
[versions]
money = "1.0"

[libraries]
lib-a = "com.acme:lib-a:1.0"
lib-b = "com.acme:lib-b:1.0"
money = { module = "com.acme:money", version.ref = "money" }
```

```kotlin
// app/build.gradle.kts — 구성 단계에 실행되는 코드
plugins { application }                      // java 플러그인 + run·distZip 태스크
dependencies {
    implementation(project(":core"))
    implementation(libs.lib.a)               // 카탈로그의 lib-a (점으로 접근)
    implementation(libs.lib.b)
}
application {
    mainClass = "app.Main"
    applicationDefaultJvmArgs = listOf("-Dstdout.encoding=UTF-8")
}
```

Gradle 빌드는 언제나 **세 단계**로 돌아요.

1. **초기화**: `settings.gradle.kts`를 실행해 이 빌드에 어떤 프로젝트가 있는지 정해요(여기선 루트 + 셋).
2. **구성**: 각 프로젝트의 `build.gradle.kts`를 **실행**해요. 플러그인이 태스크를 등록하고(`java` 플러그인이 `compileJava`·`jar`·`test`…), 태스크 사이의 의존 관계가 생겨요. 결과는 **태스크 그래프**(방향 있고 순환 없는 그래프, DAG)예요.
3. **실행**: 명령줄에서 부른 태스크와 그 태스크가 기대는 태스크만 골라, 순서대로 실행해요.

`--dry-run`(`-m`)은 실행하지 않고 고른 태스크만 보여 줘요.

```text
$ gradle --offline :app:build --dry-run          (실측: 태스크 22개)
:api:compileJava  :api:processResources  :api:classes  :api:jar  :core:compileJava  :app:compileJava
:app:processResources  :app:classes  :app:jar  :core:processResources  :core:classes  :core:jar
:app:startScripts  :app:distTar  :app:distZip  :app:assemble  :app:compileTestJava  :app:processTestResources
:app:testClasses  :app:test  :app:check  :app:build
```

`:app:build`는 그저 `assemble`과 `check`에 기대는 **빈 태스크**예요. 그래프를 따라가니 app이 기대는 core·api의 컴파일과 jar가 따라왔어요. api·core의 `test`는 없다는 점도 보세요. "app을 빌드한다"에 다른 모듈의 테스트는 필요 없으니까요. Maven의 `mvn package`가 정해진 단계 줄을 따라가는 것(20-06)과 달리, Gradle은 **요청한 것에서 거꾸로** 필요한 것만 모아요.

| Maven | Gradle(java 플러그인) |
|---|---|
| `mvn compile` | `gradle classes` |
| `mvn test` | `gradle test` |
| `mvn package` | `gradle assemble` (jar·배포 묶음) |
| `mvn verify` | `gradle check` (테스트·검사), `build` = `assemble` + `check` |
| `mvn install` | `gradle publishToMavenLocal` (`maven-publish` 플러그인) |
| `-pl app -am` | `:app:build` (프로젝트 경로로 태스크를 부르면 의존 모듈은 자동) |

구성 단계가 "코드 실행"이라는 데서 두 가지가 나와요.

- **빌드 스크립트의 최상위 코드는 매번 실행돼요.** `gradle help`만 쳐도요. 여기서 네트워크를 부르거나 파일을 훑으면 모든 명령이 느려져요. 태스크는 `tasks.register(...)`로 **지연 등록**해 실제로 그래프에 들어갈 때만 설정되게 하는 게 원칙이에요(`tasks.create`는 즉시 만들어요).
- **첫 실행이 느려요.** 실측 첫 `--dry-run`은 9~24초(데몬 JVM 시작 + Kotlin 빌드 스크립트 컴파일), 같은 데몬으로 다음부터는 약 2초였어요. 7절의 데몬과 구성 캐시가 이 비용을 줄여요.

`gradlew`(Gradle Wrapper)는 저장소에 들어가는 작은 스크립트예요. `gradle/wrapper/gradle-wrapper.properties`의 `distributionUrl`에 적힌 Gradle 버전을 받아 그걸로 빌드해서, 개발자 PC와 CI가 같은 Gradle을 써요. 실무에선 설치된 `gradle`이 아니라 언제나 `./gradlew`를 써요(이 실습은 오프라인이라 설치된 8.14.3을 썼어요).

**핵심 정리** — Gradle은 초기화 → 구성(빌드 스크립트 실행, 태스크 그래프) → 실행(필요한 태스크만) 세 단계예요. `:app:build`는 22개 태스크로 펼쳐졌고, 고정된 생명주기가 아니라 그래프를 따라 필요한 것만 모아요.

## 4. 증분 빌드 — 바뀐 것만, 그리고 공개 API가 바뀐 것만

태스크는 **입력**과 **출력**을 선언해요. `compileJava`라면 입력은 소스 파일들·컴파일 클래스 경로·컴파일러 버전과 옵션, 출력은 `build/classes/java/main`이에요. Gradle은 실행할 때마다 입력·출력의 **지문**(파일 내용의 해시)을 기록해 두고, 다음 실행 때 비교해요.

같은 프로젝트에서 `:app:run`을 네 번 실행하고 `compileJava`의 결과만 모았어요.

| 회차 | 바꾼 것 | :api | :core | :app | 요약(실측) |
|---|---|---|---|---|---|
| 1 | 처음 | 실행 | 실행 | 실행 | 6 executed · 4407 ms |
| 2 | 없음 | UP-TO-DATE | UP-TO-DATE | UP-TO-DATE | 1 executed, 5 up-to-date · 2120 ms |
| 3 | api의 **private** `vat()` 몸통 (`p / 10` → `p * 10 / 100`) | 실행 | **UP-TO-DATE** | **UP-TO-DATE** | 3 executed, 3 up-to-date · 2336 ms |
| 4 | api에 **public** `label()` 추가 | 실행 | 실행 | 실행 | 5 executed, 1 up-to-date · 2662 ms |

- **2회차**: 아무것도 안 바꿨으니 컴파일을 전부 건너뛰었어요. 남은 1개는 `:app:run`이에요. 프로그램 실행은 결과 파일이 없는 태스크라 매번 실행돼요.
- **3회차**가 Gradle의 장기예요. api의 소스가 바뀌었으니 api는 다시 컴파일해요. 그런데 core의 컴파일 입력은 api의 **소스**가 아니라 api의 **클래스 파일에서 뽑은 공개 시그니처**(ABI, Application Binary Interface)예요. private 메서드의 몸통은 ABI가 아니니 core·app은 입력이 그대로 → 건너뛰어요. 이걸 **컴파일 회피**(compile avoidance)라고 해요.
- **4회차**: public 메서드가 늘면 ABI가 바뀌니, api를 쓰는 core와 app도 다시 컴파일해요. 실제로 `label()`을 쓰는 곳이 없어도요. Gradle은 "누가 무엇을 쓰는지"까지는 모듈 경계를 넘어 따지지 않아요.

모듈 **안**에서도 비슷한 일을 해요. **증분 Java 컴파일**은 모듈 안의 클래스 사이 의존 관계를 분석해, 바뀐 클래스와 그것에 기대는 클래스만 다시 컴파일해요. 클래스 천 개짜리 모듈에서 하나를 고치면 전부가 아니라 몇 개만 컴파일돼요.

Maven도 플러그인이 "바뀐 파일이 있나"를 따지긴 하지만, 기준이 수정 시각이고 모듈 사이의 ABI까지는 보지 않아요. 그래서 Maven 프로젝트에선 "이상하면 `mvn clean`"이 습관인데, Gradle에선 내용 기반이라 **clean이 대개 필요 없어요**. clean을 해야 결과가 맞는다면 그건 입력·출력을 잘못 선언한 태스크가 있다는 신호예요.

**핵심 정리** — Gradle은 태스크의 입력·출력 지문이 그대로면 건너뛰고(UP-TO-DATE), 의존 모듈은 소스가 아니라 **ABI**가 바뀔 때만 다시 컴파일해요(실측 3회차: api만 실행, core·app은 건너뜀).

## 5. implementation vs api — 의존성을 어디까지 보여 줄까

`java-library` 플러그인은 의존성을 선언하는 "칸"(구성, configuration)을 여러 개 줘요.

| 선언 칸 | 내 컴파일 | 내 실행 | 나를 쓰는 쪽의 컴파일 | 나를 쓰는 쪽의 실행 |
|---|---|---|---|---|
| `api` | O | O | **O** | O |
| `implementation` | O | O | **X** | O |
| `compileOnly` | O | X | X | X |
| `runtimeOnly` | X | O | X | O |
| `testImplementation` | 테스트만 | 테스트만 | X | X |

실습의 core는 공개 메서드 `Cart.add(Item)`에 api 모듈의 `Item`이 나와요. 그래서 `api(project(":api"))`로 선언해 두었어요. 이걸 `implementation`으로 바꾸고 app(`import api.Item`을 직접 씀)을 컴파일했어요.

```text
③ core: implementation(project(":api"))로 바꾸면 (실측)
  app/src/main/java/app/Main.java:2: error: package api does not exist
  app의 compileClasspath → [+--- project :core]
  app의 runtimeClasspath → [+--- project :core, |    \--- project :api]
  다시 api(...)로 → BUILD SUCCESSFUL in 1s
```

`implementation`은 "core가 **안에서** 쓰는 것, core를 쓰는 사람은 몰라도 되는 것"이에요. 그래서 app의 **컴파일** 경로에서 빠지고, 실행 경로엔 남아요(core가 실행 중에 필요하니까요). `api`는 "core의 공개 API에 그 타입이 나온다"는 선언이라 사용자의 컴파일 경로에도 들어가요. 20-03의 `requires`와 `requires transitive`의 관계와 같은 발상이에요.

기본을 `implementation`으로 두면 좋은 점이 셋이에요.

1. **사용자의 컴파일 경로가 짧아져요.** 클래스 경로가 짧으면 컴파일도 빨라요.
2. **4절의 컴파일 회피가 커져요.** core가 내부에서 쓰는 라이브러리를 올려도 app의 컴파일 입력이 아니니 app은 다시 컴파일하지 않아요.
3. **실수로 남의 내부 라이브러리에 기대는 일을 막아요.** core가 Guava를 내부에서 쓴다고 app이 Guava를 그냥 import할 수 있으면, 나중에 core가 Guava를 빼는 순간 app이 깨져요. `implementation`이면 app은 처음부터 Guava를 직접 선언해야 해요.

Maven의 `compile` 범위는 모두 `api`처럼 전이돼요. 그래서 Gradle로 만든 라이브러리를 Maven 저장소에 발행하면, `maven-publish` 플러그인이 `api`는 POM의 `compile` 범위로, `implementation`은 `runtime` 범위로 옮겨 적어요. Maven 사용자도 "컴파일엔 안 보이지만 실행엔 필요"를 받게 되는 거예요.

**핵심 정리** — `implementation`은 내 사용자의 **컴파일** 경로에서 숨기고(실행 경로엔 남김), `api`는 보여 줘요. 공개 시그니처에 나오는 타입만 `api`로, 나머지는 `implementation`이 기본이에요(실측: implementation으로 바꾸자 app 컴파일 실패).

## 6. 버전 충돌 — 가장 높은 것이 이긴다

20-06과 **같은 그래프**를 Gradle에 줬어요. lib-a는 money 1.0을, lib-b는 lib-c를 거쳐 money 2.0을 원해요.

```text
$ gradle :app:dependencies --configuration runtimeClasspath        (실측)
+--- project :core
|    \--- project :api
+--- com.acme:lib-a:1.0
|    \--- com.acme:money:1.0 -> 2.0
\--- com.acme:lib-b:1.0
     \--- com.acme:lib-c:1.0
          \--- com.acme:money:2.0

$ gradle :app:dependencyInsight --dependency money --configuration runtimeClasspath
com.acme:money:2.0
   Selection reasons:
      - By conflict resolution: between versions 2.0 and 1.0
```

`1.0 -> 2.0`은 "여기선 1.0을 요청했지만 실제로는 2.0이 쓰인다"는 뜻이에요. Maven은 가까운 1.0을 골랐는데(20-06 ⓐ), Gradle은 **가장 높은** 2.0을 골랐어요. 깊이도, 선언 순서도 상관없어요. Gradle의 가정은 "새 버전은 옛 버전을 대신할 수 있다(하위 호환)"예요. 그래서 이 규칙을 **낙관적 업그레이드**라고도 불러요.

어느 쪽이 옳다기보다 **실패하는 방식이 달라요.**

- Maven(가까운 것): 더 새 버전이 필요한 깊은 쪽(lib-c)이 옛 버전을 받아 `NoSuchMethodError`가 나기 쉬워요.
- Gradle(높은 것): 옛 버전에 맞춰 만든 쪽(lib-a)이 새 버전을 받아요. 새 버전이 메서드를 **지웠거나** 동작을 바꿨다면 lib-a 쪽이 깨져요. 메이저 버전이 다를 때 특히요.
- 공통: 클래스 경로엔 하나만 들어간다(20-02)는 사실은 같아요. 도구는 **고를 뿐** 호환성은 검사하지 않아요.

의도와 다르면 빌드 파일에 의도를 적어요.

```kotlin
// ① 이 버전만: 그래프 어디서 오든 1.0으로 (실측: money:{strictly 1.0} -> 1.0, money:2.0 -> 1.0)
implementation(libs.money) { version { strictly("1.0") } }

// ② 제약: 의존성을 추가하진 않고 "등장하면 이 버전 이상으로"
constraints { implementation("com.acme:money:2.0") { because("1.x에 보안 결함") } }

// ③ BOM(플랫폼) 가져오기: 버전 묶음을 통째로 (20-08)
implementation(platform("com.fasterxml.jackson:jackson-bom:2.20.0"))

// ④ 충돌 자체를 금지: 모든 충돌을 빌드 실패로 → 사람이 하나씩 정함
configurations.all { resolutionStrategy.failOnVersionConflict() }
```

④를 켜고 `:app:compileJava`를 실행하면 이렇게 멈춰요(실측).

```text
> Conflict found for module 'com.acme:money': between versions 2.0 and 1.0
> Run with :app:dependencyInsight --configuration compileClasspath --dependency com.acme:money to get more insight on how to solve the conflict.
BUILD FAILED in 4s
```

- `strictly`는 강해요. 다른 경로의 요청까지 **끌어내려요**. 남발하면 라이브러리 업그레이드가 막히고, 정말 높은 버전이 필요한 라이브러리가 깨질 수 있어요. 버전 범위 기호 대신 `require`(최소)·`prefer`(다른 요청이 없을 때)·`reject`(이 버전은 거부) 같은 **풍부한 버전 선언**(rich version)도 있어요.
- `constraints`는 "money가 그래프에 나타나면 2.0 이상"이라는 규칙이에요. Maven의 `dependencyManagement`와 비슷하지만, 버전을 **낮추지는 않고** 높은 것 규칙에 후보로 참여해요.
- 버전 카탈로그(`libs.versions.toml`)는 해석 규칙이 아니라 **좌표와 버전을 적어 두는 한 곳**이에요. 카탈로그에 적는다고 의존성이 추가되거나 강제되지 않아요. `libs.money`처럼 참조한 곳에서만 쓰여요.

**핵심 정리** — Gradle은 같은 모듈의 버전이 부딪히면 깊이·순서와 상관없이 **가장 높은** 버전을 골라요(실측 money 2.0, Maven은 1.0). 의도는 `strictly`·`constraints`·`platform`으로 적고, `failOnVersionConflict`로 충돌을 드러내요.

> [!example]- 🔮 예측해 보기: Maven에선 `NoSuchMethodError`로 PDF 내보내기가 실패하던 서비스를 Gradle로 옮기자 에러가 사라졌어요. 팀장은 "Gradle이 버그를 고쳤네"라며 바로 배포하자고 해요. 괜찮을까요? (클릭해서 정답 확인)
> **정답**: 에러가 사라진 이유는 Gradle이 충돌한 라이브러리에서 **더 높은 버전**을 골랐기 때문이에요(6절 실측: Maven 1.0, Gradle 2.0). 새 메서드가 필요하던 쪽(lib-c)은 이제 원하는 버전을 받았어요. 하지만 옛 버전에 맞춰 만든 쪽(lib-a)도 이제 새 버전으로 돌아요. 새 버전이 옛 메서드를 지웠거나 동작을 바꿨다면 **다른 곳**이 깨질 수 있어요. ① `mvn dependency:tree`와 `gradle dependencies`의 해석 결과를 비교해 버전이 바뀐 라이브러리를 모두 찾고, ② 바뀐 라이브러리마다 변경 기록(특히 메이저 버전)을 확인하고, ③ 의도한 버전을 `constraints`나 플랫폼으로 명시한 뒤 배포해요.
> **흔한 오해**: "같은 의존성 선언이면 Maven과 Gradle의 클래스 경로는 같다" — 선언은 같아도 **해석 규칙**이 달라 결과가 달라요.
> **더 생각해 보기**: 마이그레이션 동안 `failOnVersionConflict()`를 켜 두면, 두 도구의 결과가 달라질 수 있는 지점(=충돌)이 전부 빌드 실패로 나와요. 하나씩 정하고 끄면 돼요.

## 7. 캐시와 데몬 — 같은 일을 두 번 하지 않기

#### 빌드 캐시 — 다른 폴더, 다른 PC의 결과까지

UP-TO-DATE는 "**이 폴더**의 출력이 지난번 그대로인가"예요. **빌드 캐시**는 한 걸음 더 가요. 태스크의 입력 전체(+ 태스크 구현)로 **캐시 키**를 만들고, 출력을 캐시에 저장해요. 다음에 같은 키가 나오면 실행하는 대신 꺼내 와요.

```text
⑤ clean :app:jar  (실측)
  --build-cache (1)  [:api FROM-CACHE, :core FROM-CACHE, :app FROM-CACHE]  4 executed, 3 from cache  2058 ms
  --build-cache (2)  [:api FROM-CACHE, :core FROM-CACHE, :app FROM-CACHE]  4 executed, 3 from cache  2007 ms
  캐시 없이          [:api 실행, :core 실행, :app 실행]                      7 executed                2542 ms
```

`clean`으로 `build/`를 지워도 컴파일 결과를 캐시에서 가져왔어요. 실습 폴더를 새로 만들어 처음 돌린 (1)부터 FROM-CACHE였던 건, 그 전에 같은 내용으로 돌린 결과가 사용자 홈의 캐시(`~/.gradle/caches/build-cache-*`)에 남아 있었기 때문이에요. 캐시 키는 절대 경로가 아니라 **내용**(과 상대 경로)으로 만들어서 폴더가 달라도 맞아요. 이 캐시를 HTTP 서버에 두면(원격 빌드 캐시) CI가 만든 결과를 개발자 PC가 꺼내 쓸 수 있어요. 켜는 법은 `--build-cache` 또는 `gradle.properties`의 `org.gradle.caching=true`예요.

이 예제는 작아서 차이가 0.5초 정도지만, 모듈이 수백 개인 빌드에서 CI가 매번 처음부터 컴파일하던 것을 캐시로 바꾸면 수십 분이 몇 분이 돼요. 단, **캐시해도 안전한 태스크**만 캐시돼요. 입력을 빠뜨리고 선언한 태스크(예: 환경 변수를 몰래 읽는 태스크)는 다른 환경의 엉뚱한 결과를 꺼내 올 수 있어요.

#### 구성 캐시 — 빌드 스크립트 실행도 건너뛰기

3절의 구성 단계(빌드 스크립트 실행 → 태스크 그래프)는 실행할 태스크가 하나도 없어도 매번 돌아요. **구성 캐시**는 만들어진 태스크 그래프를 통째로 저장해 두고, 빌드 스크립트와 입력이 그대로면 구성 단계를 건너뛰어요.

```text
⑥ :app:jar (바뀐 것 없음, 실측)
  1회차 --configuration-cache  Configuration cache entry stored.   3240 ms
  2회차 --configuration-cache  Configuration cache entry reused.   1930 ms
  3회차 --configuration-cache  Configuration cache entry reused.   1570 ms
  구성 캐시 없이                                                     1914 ms  (다른 실행에선 2392 ms)
```

솔직히 이 예제에선 효과가 작아요. 스크립트 세 개짜리라 구성 자체가 싸거든요. 저장하는 첫 회는 오히려 느렸어요. 구성 단계가 수십 초 걸리는 큰 빌드에서 효과가 커요. 대가는 **제약**이에요. 실행 단계의 태스크가 `project` 객체 같은 구성 시점의 것을 만지면 저장할 수 없어서, 오래된 플러그인이 구성 캐시와 맞지 않는 경우가 있어요. Gradle 9부터는 구성 캐시를 **선호 실행 방식**으로 밀고 있어요.

#### 데몬 — JVM을 데워 두기

Gradle 자체도 자바 프로그램이에요. 매번 JVM을 띄우면 클래스 로딩과 JIT 워밍업(17장)을 매번 치러요. 그래서 첫 빌드에서 띄운 JVM(**데몬**)을 남겨 두고 다음 빌드를 그 JVM에 맡겨요. 실측 첫 실행 9~24초가 이후 약 2초가 된 건 대부분 이 덕이에요. 데몬은 3시간 동안 쓰이지 않으면 스스로 꺼지고, `gradle --stop`으로 끌 수 있어요(실습도 끝에 꺼요). 파일 시스템 감시도 데몬이 해요. 빌드 사이에 바뀐 파일을 OS 알림으로 기억해 두어, 다음 빌드에서 전체 파일을 다시 훑지 않아요.

**핵심 정리** — UP-TO-DATE는 내 폴더의 결과를, 빌드 캐시(FROM-CACHE)는 내용이 같은 어디의 결과든 재사용해요(실측: clean 뒤에도 꺼내 옴). 구성 캐시는 스크립트 실행을, 데몬은 JVM 시작을 건너뛰어요. 작은 예제에선 효과가 작고, 큰 빌드에서 커요.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 세 단계: 초기화(`settings.gradle.kts`) → 구성(빌드 스크립트 **실행**, 태스크 그래프) → 실행(요청한 태스크 + 그것이 기대는 것만) · `:app:build` = 22개(실측)
> 2. 구성 단계 코드는 매번 실행 → 무거운 일 금지 · 태스크는 `tasks.register`로 지연 등록 · 항상 `./gradlew`
> 3. UP-TO-DATE: 입력·출력 **내용** 지문이 같으면 건너뜀 · clean은 대개 필요 없음
> 4. 컴파일 회피: 의존 모듈은 **ABI**가 바뀔 때만 다시 컴파일(실측: private 몸통 → api만, public 추가 → 셋 다)
> 5. `api` = 사용자 컴파일 경로에 보임 · `implementation` = 숨김(실행 경로엔 있음) · 기본은 implementation(실측: 바꾸자 app 컴파일 실패)
> 6. 버전 충돌: **가장 높은 버전**(실측 2.0, Maven은 1.0) · `dependencyInsight`로 이유 확인 · `strictly`·`constraints`·`platform`·`failOnVersionConflict`
> 7. 빌드 캐시(FROM-CACHE, 원격 공유 가능) · 구성 캐시(스크립트 실행 생략) · 데몬(JVM 재사용)

## 9. ✅ 스스로 설명해 보기

- [ ] Gradle 빌드의 세 단계와 각 단계에서 일어나는 일을 말할 수 있다
- [ ] UP-TO-DATE와 FROM-CACHE의 차이를 설명할 수 있다
- [ ] 컴파일 회피가 무엇이고, 어떤 변경이 의존 모듈의 재컴파일을 부르는지 말할 수 있다
- [ ] `implementation`과 `api`의 차이와, 기본을 `implementation`으로 두는 이유를 설명할 수 있다
- [ ] Gradle과 Maven의 버전 충돌 규칙 차이와 각각이 실패하는 방식을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `gradle build`를 실행하면 입력이 바뀌지 않은 태스크도 매번 다시 실행한다
> B. api 모듈의 private 메서드 몸통만 바꾸면, api를 쓰는 모듈의 `compileJava`는 UP-TO-DATE가 될 수 있다
> C. `implementation`으로 선언한 의존성은 그 모듈을 쓰는 쪽의 실행 클래스 경로에도 들어가지 않는다
> D. Gradle은 기본적으로 같은 모듈의 버전이 충돌하면 가장 높은 버전을 고른다
> E. 버전 카탈로그(`libs.versions.toml`)에 라이브러리를 적으면 모든 서브프로젝트에 그 의존성이 추가된다
> **정답**: B, D
> **해설**: 입력·출력이 그대로인 태스크는 건너뛰어요(A). `implementation`은 사용자의 **컴파일** 경로에서만 빠지고 실행 경로엔 들어가요(C, 실측 runtimeClasspath에 api가 있었음). 카탈로그는 좌표와 버전을 적어 두는 곳일 뿐, `libs.xxx`로 참조한 곳에만 추가돼요(E).

> [!example]- 🧩 퀴즈 2: 파일 저장소에 POM 네 개가 있어요. `lib-x:1.0`은 `money:1.5`에, `lib-y:1.0`은 `lib-x:1.0`에 의존해요(`money`는 1.0과 1.5가 있음). 아래 빌드에서 `gradle -q --offline dependencies --configuration runtimeClasspath`의 출력은? (클릭해서 정답 확인)
> ```kotlin
> // settings.gradle.kts
> rootProject.name = "quiz"
> dependencyResolutionManagement { repositories { maven { url = uri("repo") } } }
>
> // build.gradle.kts
> plugins { java }
> dependencies {
>     implementation("com.acme:money:1.0")      // 직접 선언 (깊이 1)
>     implementation("com.acme:lib-x:1.0")      // lib-x → money 1.5
>     implementation("com.acme:lib-y:1.0")      // lib-y → lib-x 1.0
> }
> ```
> **정답**:
> ```text
> runtimeClasspath - Runtime classpath of source set 'main'.
> +--- com.acme:money:1.0 -> 1.5
> +--- com.acme:lib-x:1.0
> |    \--- com.acme:money:1.5
> \--- com.acme:lib-y:1.0
>      \--- com.acme:lib-x:1.0 (*)
> ```
> **해설**: money의 후보는 직접 선언한 1.0과 lib-x가 원하는 1.5예요. Gradle은 **가장 높은** 1.5를 골라요. Maven이라면 직접 선언(깊이 1)이 늘 이겨서 1.0이었을 거예요(20-06 ⓒ). Gradle에선 **직접 선언도 지는 것**이 함정이에요. 직접 선언한 버전을 지키려면 `strictly("1.0")`가 필요해요. `(*)`는 "이 노드의 아래는 위에서 이미 보였으니 생략"이라는 표시예요. lib-x가 두 번 나왔지만 클래스 경로엔 한 번만 들어가요. 세 번 실행해 같았어요. 의존성 해석 결과라 GC·JIT 옵션과는 무관해서 GC 변형 실행은 하지 않았어요.

> [!success] ➡️ 다음 노트
> [[20-08_의존성_관리와_공급망_보안|20-08 의존성 관리와 공급망 보안]] — BOM과 잠금 파일로 버전을 고정하고, 체크섬·서명·SBOM·취약점 스캔으로 "받아 온 것이 맞는지" 확인해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(태스크 실행 판단 순서, ABI 지문, 변형 인식 해석과 Gradle Module Metadata, 데몬과 툴체인) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/20-07/` (`GradleLab.java` — ① 태스크 그래프, ② 증분 빌드 네 회차, ③ implementation vs api, ④ 버전 충돌·`dependencyInsight`·`strictly`·`failOnVersionConflict`, ⑤ 빌드 캐시, ⑥ 구성 캐시 / 퀴즈 확인 `quiz/` 프로젝트)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/20-07
> # Gradle 8은 JDK 25에서 돌지 못해요(25는 Gradle 9.1부터). JAVA_HOME만 21로 두고, 실습은 java 25로 실행해요
> export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64      # 내 컴퓨터의 JDK 21 폴더로 바꾸기
> java -Dstdout.encoding=UTF-8 GradleLab.java          # PATH에 gradle(8.x) 필요, 전부 --offline, 끝에 데몬을 멈춤
> cd work
> gradle --offline :app:compileJava --info | grep "not up-to-date"     # 왜 다시 실행했는지 Gradle이 말해 줌
> gradle --offline :app:dependencyInsight --dependency money --configuration runtimeClasspath
> cd ../quiz && gradle -q --offline dependencies --configuration runtimeClasspath   # 퀴즈 2
> ```
> **변형 과제**
> 1. api의 `Item`에 `public static final int RATE = 10;`을 넣고 빌드한 다음, 값만 `12`로 바꿔 다시 빌드해 보세요. 몸통이 아닌 **상수**도 ABI일까요? (상수는 쓰는 쪽 클래스 파일에 값이 복사돼요, 04-15)
> 2. 퀴즈 프로젝트에 `constraints { implementation("com.acme:money") { version { require("1.0"); reject("1.5") } } }`를 넣으면 money가 어떻게 되는지, `dependencyInsight`의 Selection reasons가 무엇이라고 하는지 보세요.
> 3. `--configuration-cache`로 두 번 빌드한 뒤 `app/build.gradle.kts` 맨 끝에 `println("구성 중!")`을 넣고 두 번 더 빌드해 보세요. 출력이 몇 번째 빌드에서 보이고 몇 번째에서 사라지는지가 구성 캐시의 동작 그대로예요.

### 🔬 내부 동작

#### 태스크를 실행할지 정하는 순서

Gradle은 실행 단계에서 태스크마다 다음을 차례로 따져요.

1. **건너뛸 조건**: `enabled = false`, `onlyIf { }`가 거짓, 소스가 하나도 없음(`NO-SOURCE`).
2. **UP-TO-DATE 검사**: 입력 속성 값과 입력 파일의 지문을 계산해, 프로젝트의 `.gradle/` 폴더에 저장된 **실행 기록**과 비교해요. 출력 파일도 그사이 누가 지우거나 바꾸지 않았는지 확인해요. 모두 같으면 `UP-TO-DATE`.
3. **빌드 캐시**: 캐시가 켜져 있고 태스크가 캐시 가능(`@CacheableTask`)하면, 입력 지문 + 태스크 클래스와 그 클래스 경로의 해시로 캐시 키를 만들어 찾아요. 있으면 출력을 풀어 놓고 `FROM-CACHE`.
4. **실행**: 증분 태스크라면 "무엇이 바뀌었는지"(`InputChanges`)를 받아 바뀐 부분만 처리해요(증분 Java 컴파일이 이 방식). 끝나면 새 지문을 기록하고, 캐시에 저장해요.

파일 지문은 수정 시각이 아니라 **내용 해시**예요. 입력마다 "경로를 얼마나 따질지"(절대·상대·이름만·무시)도 정해요. 그래서 `git clone`을 다른 폴더에 해도 같은 캐시 키가 나와요. `--info`를 붙이면 2번에서 무엇이 달라 실행했는지 한 줄씩 알려 줘요.

#### ABI 지문 — 컴파일 클래스 경로는 "정규화"된다

`compileJava`의 입력 중 컴파일 클래스 경로는 파일 내용 그대로가 아니라 **정규화**한 지문을 써요. 클래스 파일에서 private 멤버와 메서드 몸통을 빼고, 공개 시그니처(클래스·필드·메서드의 이름과 타입, 상수 값, 애너테이션)만 남겨 해시해요. 그래서 3회차처럼 몸통만 바뀐 api의 클래스 파일은 해시가 달라도 **ABI 지문은 같아서** core의 `compileJava`가 UP-TO-DATE가 돼요. 같은 원리로 클래스 경로의 jar도 안의 파일 순서나 타임스탬프가 달라도 지문이 같아요.

#### 변형 인식 해석과 Gradle Module Metadata

5절의 "implementation은 사용자의 컴파일 경로에서 빠진다"는 마법이 아니라 **변형(variant)** 선택이에요. java-library 프로젝트는 밖으로 두 얼굴을 내놓아요.

- `apiElements`(속성 `usage=java-api`): jar + `api` 칸의 의존성
- `runtimeElements`(속성 `usage=java-runtime`): jar + `api`·`implementation`·`runtimeOnly` 칸의 의존성

app의 `compileClasspath`는 "java-api가 필요해"라는 속성으로 해석해서 core의 `apiElements`를 고르고, `runtimeClasspath`는 `runtimeElements`를 골라요. 그래서 실측에서 compileClasspath엔 core만, runtimeClasspath엔 core·api가 나왔어요. 라이브러리를 발행할 때 Gradle은 POM 옆에 이 변형 정보를 담은 `.module` JSON 파일(**Gradle Module Metadata**)을 함께 올려요. Gradle 사용자는 `.module`을 읽어 변형까지 정확히 고르고, Maven 사용자는 POM(`api`→`compile`, `implementation`→`runtime`)을 읽어요. JDK 버전별 jar, 플랫폼별 네이티브 라이브러리 같은 것도 이 속성으로 골라요.

#### 데몬과 툴체인 — Gradle을 돌리는 JDK와 컴파일하는 JDK

Gradle 데몬은 하나의 JVM이고, 툴체인을 지정하지 않으면 **데몬이 도는 JDK의 javac**로 컴파일해요. 이 실습 환경의 Gradle 8.14.3은 JDK 25 위에서 돌 수 없어서(JDK 25 실행 지원은 Gradle 9.1부터) JDK 21로 돌렸고, 그래서 컴파일도 Java 21로 됐어요. 실무에선 이 연결을 끊어요.

```kotlin
java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
```

이러면 Gradle은 설치된 JDK 중 25를 찾아(없으면 설정에 따라 내려받아) 그 JDK로 컴파일·테스트를 돌려요. Gradle을 돌리는 JDK와 프로젝트의 JDK가 따로 놀게 되는 거예요. 툴체인으로 쓸 수 있는 JDK도 Gradle 버전에 따라 정해져 있어요(25는 9.1부터). 새 JDK가 나오면 Gradle 업그레이드가 먼저 필요한 이유예요(20-09).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 (2012) | Groovy DSL, 태스크 그래프, Maven 저장소 호환 | |
| 3.0 (2016) | 데몬 기본 사용 | |
| 3.4 (2017) | `java-library` 플러그인(`api`/`implementation`), 컴파일 회피 | |
| 3.5 (2017) | 빌드 캐시 | |
| 4.9~4.10 (2018) | 태스크 지연 등록(`tasks.register`), 증분 Java 컴파일 기본 | |
| 5.0 (2018) | Kotlin DSL 1.0, `platform()`으로 BOM 가져오기 | |
| 6.0 (2019) | Gradle Module Metadata 기본 발행 | |
| 6.7 (2020) | Java 툴체인 | |
| 7.0 (2021) | 옛 `compile`·`runtime` 칸 제거, 파일 시스템 감시 기본, 버전 카탈로그(미리보기, 7.4에서 안정) | |
| 8.1 (2023) | 구성 캐시 안정 | |
| 8.14 (2025) | Java 24 실행·툴체인 지원 — 이 노트의 실습 버전(8.14.3) | [호환성 표](https://docs.gradle.org/current/userguide/compatibility.html) |
| 9.0 (2025-07) | 실행에 JVM 17 이상, 구성 캐시가 "선호 실행 방식", 아카이브(jar·zip) 재현 가능이 기본, Kotlin 2.2·Groovy 4, 유의적 버전(SemVer) | [9.0.0 릴리스 노트](https://docs.gradle.org/9.0.0/release-notes.html) |
| 9.1 (2025) | Java 25 실행·툴체인 지원 | 호환성 표 |

### 🔁 다른 언어로 치면

- **Make**: 태스크 그래프 + 증분 빌드의 원조예요. 다만 **수정 시각**으로 판단해서 `touch`만 해도 다시 빌드하고, 시계가 어긋나면 틀려요. Gradle은 내용 해시예요.
- **Bazel**: Gradle보다 더 엄격해요. 모든 입력을 선언하지 않으면 빌드 자체가 안 되고(밀폐, hermetic), 그 대가로 원격 캐시·원격 실행을 기본 기능처럼 써요. Gradle의 빌드 캐시가 같은 발상을 좀 더 느슨하게 가져온 거예요.
- **JavaScript 모노레포 도구(Turborepo·Nx)**: 패키지별 스크립트를 그래프로 엮고, 입력 해시로 결과를 로컬·원격에 캐시해요. "FROM-CACHE"와 같은 개념이에요.
- **Rust(Cargo)**: 크레이트 단위 증분 컴파일을 해요. 버전 충돌은 호환 범위 안에서 가장 높은 것을 고르고, 메이저 버전이 다르면 **둘 다** 넣어요. Gradle처럼 높은 것을 고르되, 자바와 달리 둘을 함께 실을 수 있는 언어라 가능한 해법이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "직접 선언한 버전이 항상 이긴다"
> **사실**: Maven에선 그래요. Gradle에선 직접 선언도 후보일 뿐이고 **가장 높은** 버전이 이겨요(퀴즈 2: 직접 1.0 → 1.5). 지키려면 `strictly`가 필요해요.

> [!bug] 🙅 흔한 오해: "이상하면 일단 `gradle clean build`"
> **사실**: Gradle은 내용 기반으로 판단해서 clean이 대개 필요 없고, 빌드 캐시가 없다면 시간만 버려요. clean해야 고쳐진다면 입력·출력 선언이 틀린 태스크가 있다는 뜻이니, `--info`로 그 태스크를 찾아 고쳐야 해요.

> [!bug] 🙅 흔한 오해: "`implementation`으로 선언하면 실행 때 그 라이브러리가 없다"
> **사실**: 사용자의 **컴파일** 경로에서만 빠져요. 실행 경로에는 들어가요(실측 runtimeClasspath에 api 있음). 실행 때 없는 건 `compileOnly`예요.

### 🏭 20년차 실무 노트

- **`./gradlew`만 쓰고, 래퍼 파일을 저장소에 넣으세요.** `gradle-wrapper.properties`에 `distributionSha256Sum`까지 적으면, 받아 온 Gradle 배포판이 바뀌었는지 확인해요(20-08).
- **빌드 로직은 `build.gradle.kts`에 흩지 말고 모으세요.** 모듈마다 같은 설정을 복사하는 대신 `buildSrc`나 포함 빌드(`build-logic`)의 **관례 플러그인**(`shop.java-conventions` 같은 것)으로 만들고 각 모듈은 `plugins { id("shop.java-conventions") }` 한 줄만 써요. `subprojects { }`·`allprojects { }`로 남의 프로젝트를 설정하는 방식은 프로젝트끼리 얽혀 구성 캐시와도 잘 안 맞아요.
- **기본은 `implementation`, 공개 시그니처에 나오면 `api`.** 라이브러리 모듈에 `api`가 많을수록 컴파일 회피 효과가 줄고, 사용자가 뜻밖의 라이브러리에 기대게 돼요.
- **버전은 카탈로그 한 곳 + 플랫폼으로.** 서브프로젝트에 버전 문자열을 흩어 쓰지 말고 `libs.versions.toml`로 모으세요. 의존성 업데이트 봇(Renovate·Dependabot)도 카탈로그를 읽어요.
- **CI에 원격 빌드 캐시를.** CI가 캐시에 쓰고, 개발자 PC는 읽기만 하게 두는 구성이 흔해요. 캐시가 안 맞는(캐시 미스가 나는) 태스크는 Build Scan이나 `--info`로 입력 차이를 찾아요. 대개 절대 경로나 타임스탬프가 입력에 섞여 있어요.

> [!danger] 🔥 실무 사고 — Maven에서 Gradle로 옮긴 다음 날, 감사 로그만 죽었어요
> **증상**: 의존성 선언을 그대로 옮겨 Gradle 빌드로 바꿨어요. 테스트는 모두 통과했는데, 운영에서 감사(audit) 로그를 남기는 경로만 `NoSuchMethodError: 'com.google.common.base.Objects$ToStringHelper com.google.common.base.Objects.toStringHelper(java.lang.Object)'`로 실패했어요.
> **원인**: 사내 감사 라이브러리는 오래전 Guava 19로 컴파일됐고 `Objects.toStringHelper`를 썼어요. 이 메서드는 Guava 18에서 폐기 예고되고 21에서 **삭제**됐어요. Maven 빌드에선 감사 라이브러리를 거친 Guava 19가 **더 가까워서** 이겼고, 새 클라우드 SDK가 원하던 Guava 32는 졌지만 그 SDK의 경로가 마침 새 API를 안 써서 버텼어요. Gradle은 **가장 높은** 32를 골랐고, 감사 라이브러리가 지워진 메서드를 부르는 순간 터졌어요. 테스트는 감사 경로를 실제 라이브러리로 돌리지 않아 못 잡았어요.
> **해결**: 감사 라이브러리를 `MoreObjects.toStringHelper`로 고쳐 다시 배포했어요. 마이그레이션 브랜치에서 `failOnVersionConflict()`를 켜 두 도구의 결과가 갈릴 수 있는 충돌 17개를 모두 드러내고, 하나씩 `constraints`와 플랫폼으로 정했어요. Maven의 `dependency:list`와 Gradle의 `runtimeClasspath`를 비교하는 스크립트를 마이그레이션 체크리스트에 넣었어요.
> **교훈**: 빌드 도구를 바꾸면 **선언이 같아도 클래스 경로가 바뀌어요**. 해석된 결과를 비교하기 전에는 같은 빌드라고 말할 수 없어요.

### 🎤 면접 포인트

> [!question]- Q. Gradle에서 `implementation`과 `api`는 어떻게 다르고, 왜 `implementation`을 기본으로 쓰나요?
> **답변 뼈대**: 둘 다 내 모듈의 컴파일과 실행 클래스 경로에 들어가지만, 내 모듈을 쓰는 쪽에서 보이는 범위가 다릅니다. `api`는 사용자의 컴파일 클래스 경로까지 전이되고, `implementation`은 사용자의 실행 경로에만 들어가고 컴파일 경로에서는 숨겨집니다. 공개 메서드 시그니처에 그 라이브러리의 타입이 나오면 사용자가 컴파일 때 알아야 하니 `api`, 내부에서만 쓰면 `implementation`입니다. `implementation`을 기본으로 쓰면 사용자의 컴파일 경로가 짧아지고, 내부 라이브러리를 바꿔도 사용자 모듈이 다시 컴파일되지 않아 컴파일 회피 효과가 커지며, 사용자가 남의 내부 의존성에 몰래 기대는 일도 막을 수 있습니다.
> **꼬리 질문** → "Gradle과 Maven은 버전 충돌을 어떻게 다르게 푸나요?" → Maven은 의존성 그래프에서 루트에 가장 가까운 버전, 같은 깊이면 먼저 선언한 버전을 고르고 직접 선언이 항상 이깁니다. Gradle은 깊이와 순서에 상관없이 가장 높은 버전을 고르고, 직접 선언도 더 높은 전이 버전에 질 수 있습니다. Maven은 깊은 곳의 새 API가 필요한 라이브러리가, Gradle은 옛 버전에 맞춰 만든 라이브러리가 깨지기 쉽습니다. 그래서 둘 다 BOM·플랫폼이나 제약으로 버전을 명시하고, Enforcer나 `failOnVersionConflict`로 충돌을 드러내는 게 실무 방식입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1 환경, Gradle 8.14.3 — Gradle 자체와 컴파일은 JDK 21, 리눅스 6.18 x86_64, 전부 `--offline` + 파일 저장소): `GradleLab.java`(① `--dry-run` 태스크 22개, ② `:app:run` 네 회차의 `compileJava` 결과와 시간, ③ `implementation`으로 바꾼 뒤 컴파일 오류와 두 클래스 경로, ④ `dependencies`·`dependencyInsight`·`strictly`·`failOnVersionConflict` 출력, ⑤ `--build-cache` FROM-CACHE, ⑥ `--configuration-cache` stored/reused와 시간), 퀴즈 2(`quiz/` 프로젝트, 세 번 실행 동일)
- Gradle 사용자 가이드: "Build Lifecycle", "Incremental build", "Java Library Plugin"(api와 implementation, 컴파일 회피), "Dependency Resolution"(버전 충돌 해결), "Declaring Rich Versions", "Version Catalogs", "Build Cache", "Configuration Cache", "Gradle Daemon", "Toolchains for JVM projects", "Gradle Module Metadata"
- [Gradle 호환성 표](https://docs.gradle.org/current/userguide/compatibility.html)(Java 24 → 8.14, Java 25 → 9.1.0), [Gradle 9.0.0 릴리스 노트](https://docs.gradle.org/9.0.0/release-notes.html)
- Guava `Objects.toStringHelper` 삭제: [Guava 21.0 API 변경 내역](https://guava.dev/releases/21.0/api/diffs/changes/com.google.common.base.Objects.html)
