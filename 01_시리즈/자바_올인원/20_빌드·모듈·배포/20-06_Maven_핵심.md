---
id: "20-06"
title: Maven 핵심
part: "[[20-00_빌드·모듈·배포_지도]]"
level: 3
since: "Maven 2"
checked_jdk: 25
status: review
prereq: ["[[20-02_클래스패스와_의존성_지옥]]", "[[20-01_JAR_해부]]"]
aliases: [Maven, 메이븐, mvn, POM, pom.xml, 유효 POM, effective POM, 슈퍼 POM, super POM, 좌표, GAV, groupId, artifactId, 생명주기, lifecycle, phase, 단계, 플러그인, plugin, goal, 바인딩, 리액터, reactor, 멀티 모듈, parent POM, dependencyManagement, exclusions, scope, 의존성 범위, provided, optional, 가장 가까운 버전, nearest wins, dependency mediation, 의존성 조정, mvn dependency:tree, SNAPSHOT, 로컬 저장소, .m2, Maven Central, maven-resolver]
tags: [java/build, level/3, interview]
---

# 20-06. Maven 핵심 — POM, 생명주기, 그리고 "가장 가까운 버전" 규칙

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(20-01~20-05) JAR을 만들고, 클래스 경로를 짜고, 버전 충돌로 깨지는 모습을 손으로 봤어요. 실무에선 이 일을 빌드 도구가 해요.
> **이 노트**에서는 설치된 Maven 3.9.11과 **Maven 안에 든 엔진**(모델 빌더·의존성 해석기)을 직접 돌려요. 내가 쓴 POM은 부모·슈퍼 POM과 합쳐져 `groupId`·`packaging`·빌드 폴더·중앙 저장소까지 채워졌어요. 기본 생명주기 23단계 중 jar 패키징에서 플러그인이 붙은 단계는 **8개뿐**이었고, 플러그인을 못 받는 오프라인에선 `validate`는 성공하고 `compile`부터 실패했어요. `<modules>`에 거꾸로 적은 모듈들은 리액터가 의존 순서로 다시 줄 세웠어요. 그리고 버전 충돌에선 **더 새 버전이 아니라 더 가까운 버전**이 이겼어요(money 2.0이 아니라 1.0). 깊이가 같으면 POM에 먼저 적은 쪽이 이겨서, 줄 순서만 바꿔도 결과가 바뀌었어요.
> **다음**은 같은 일을 다른 철학으로 하는 Gradle이에요: [[20-07_Gradle_핵심|20-07 Gradle 핵심]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **Maven은 `pom.xml` 하나에 "나는 누구인가(좌표)·무엇이 필요한가(의존성)·어떻게 빌드하나(플러그인 설정)"를 적으면, 정해진 생명주기 순서대로 플러그인을 실행해 컴파일·테스트·패키징·배포를 해 주는 빌드 도구예요. 필요한 라이브러리는 그 라이브러리의 POM까지 따라가며 전이 의존성을 모으고, 같은 라이브러리의 버전이 부딪히면 의존성 그래프에서 가장 가까운 것을 골라요.**

> [!tip] 🏭 자바 공장 비유 — 표준 작업 지시서와 외주 기술자
> Maven 공장은 모든 제품을 **같은 공정표**(생명주기)로 만들어요. "자재 확인 → 가공 → 검사 → 포장 → 입고 → 출하."
> - 제품마다 **작업 지시서**(POM)를 한 장 써요. 본사 공통 지시서(부모 POM)와 공장 기본 규칙(슈퍼 POM)이 자동으로 덧붙어요.
> - 공정표의 각 칸은 **빈 자리**예요. 가공 칸엔 컴파일 기술자, 검사 칸엔 테스트 기술자(플러그인)가 와서 일해요. 기술자는 필요할 때 인력 회사(Maven Central)에서 불러와요.
> - 부품(라이브러리)은 납품처의 납품처까지 따라가며 모아요(전이 의존성).
>
> **비유가 깨지는 지점**: 같은 부품을 두 납품처가 다른 버전으로 들고 오면, 진짜 공장은 더 새 것을 고르겠죠. Maven은 **더 가까운 거래처**가 가져온 것을 골라요. 더 새 버전이 필요한 납품처가 있어도요(실측 money 1.0, 7절).

## 2. 그림으로 먼저

![[20-06_maven.svg]]

> [!note] 🎬 장면 해설
> ① 내가 쓴 POM + 부모 POM + 슈퍼 POM = 유효 POM. 버전을 안 적은 `money`가 부모의 관리 버전과 내 속성으로 `2.1`이 됐어요.
> ② `mvn package`는 1번 `validate`부터 17번 `package`까지 차례로 실행해요. 초록 칸만 실제로 일하는 플러그인이 붙어 있어요.
> ③ Maven 코어는 순서만 알고 일은 플러그인이 해요. 플러그인을 못 받는 오프라인에선 `validate`는 성공, `compile`은 실패(실측).
> ④ lib-a를 거친 money 1.0(깊이 2)이 lib-b·lib-c를 거친 money 2.0(깊이 3)을 이겼어요. 가장 가까운 것이 이겨요.
> ⑤ 깊이가 같으면 먼저 선언한 쪽, 직접 선언은 늘 이겨요. 줄 순서만 바꿔도 결과가 바뀌어요.
> ⑥ `dependencyManagement`로 버전을, `exclusions`로 경로를 고쳐요.
> ⑦ 범위 전파표: test 아래는 test, provided·optional은 전이되지 않아요.

## 3. POM과 유효 POM

```xml
<!-- order/pom.xml -->
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <parent><groupId>com.acme</groupId><artifactId>company-parent</artifactId><version>7</version></parent>
  <artifactId>order-service</artifactId><version>1.3.0-SNAPSHOT</version>
  <properties><money.version>2.1</money.version></properties>
  <dependencies><dependency><groupId>com.acme</groupId><artifactId>money</artifactId></dependency></dependencies>
</project>
```

부모 `company-parent:7`에는 `java.version=25`, `money.version=2.0`, 그리고 `dependencyManagement`로 `money`의 버전을 `${money.version}`으로 정해 뒀어요. Maven이 쓰는 엔진(`maven-model-builder`)으로 합친 결과예요.

```text
좌표 com.acme:order-service:1.3.0-SNAPSHOT · packaging jar   ← groupId는 부모에게서, packaging은 기본값 jar
속성 java.version=25 · money.version=2.1 · maven.compiler.release=25
의존성 com.acme:money:2.1 범위 compile   ← 버전·범위를 안 적었는데 채워짐
build.directory=eff/order/target · outputDirectory=eff/order/target/classes · sourceDirectory=eff/order/src/main/java · finalName=order-service-1.3.0-SNAPSHOT
저장소 central https://repo.maven.apache.org/maven2 · 스냅숏 허용? false   ← 슈퍼 POM
상속 사슬: [com.acme:order-service:1.3.0-SNAPSHOT, com.acme:company-parent:7, (슈퍼 POM)]
```

- **좌표(GAV)**: `groupId:artifactId:version`이 라이브러리의 주소예요. 저장소에선 `com/acme/money/2.1/money-2.1.jar` 경로가 돼요.
- **상속**: 부모의 `groupId`·속성·`dependencyManagement`·플러그인 설정이 내려와요. 자식이 같은 속성을 다시 정하면 자식이 이겨서, 부모가 관리하는 `money`의 버전이 `2.1`이 됐어요(속성은 합친 뒤에 채워 넣어요).
- **슈퍼 POM**: Maven 안에 든 모든 POM의 조상이에요. `src/main/java`·`target/classes`·Maven Central 같은 **관례**가 여기서 와요. 그래서 POM 몇 줄로 빌드가 돼요(설정보다 관례).
- 실제로 무엇이 적용되는지 헷갈리면 `mvn help:effective-pom`으로 유효 POM을 보세요. 부모가 여러 단계면 이게 유일하게 믿을 수 있는 답이에요.

**핵심 정리** — Maven은 내 POM이 아니라 "슈퍼 POM + 부모 + 나"를 합친 **유효 POM**으로 일해요(실측: `groupId`·`packaging`·빌드 폴더·중앙 저장소가 채워짐). 자식 속성이 부모의 관리 버전에 들어가는 순서까지 확인하려면 `help:effective-pom`을 봐요.

## 4. 생명주기 — 단계는 빈 자리, 일은 플러그인이

`maven-core` 안의 설정 파일에서 기본 생명주기와 jar 패키징의 바인딩을 읽었어요.

```text
 1 validate          ·                                  13 test-compile         maven-compiler-plugin:3.13.0:testCompile
 2 initialize        ·                                  14 process-test-classes ·
 3 generate-sources  ·                                  15 test                 maven-surefire-plugin:3.2.5:test
 4 process-sources   ·                                  16 prepare-package      ·
 5 generate-resources·                                  17 package              maven-jar-plugin:3.4.1:jar
 6 process-resources maven-resources-plugin:3.3.1:resources   18~20 pre-/integration-test/post- ·
 7 compile           maven-compiler-plugin:3.13.0:compile     21 verify               ·
 8 process-classes   ·                                  22 install              maven-install-plugin:3.1.2:install
 9~11 generate-/process-test-sources, generate-test-resources ·   23 deploy               maven-deploy-plugin:3.1.2:deploy
12 process-test-resources maven-resources-plugin:3.3.1:testResources
→ 23단계 중 플러그인이 붙은 단계 8개. 나머지는 이름만 있는 빈 자리
```

- **단계를 부르면 그 앞 단계가 모두 실행돼요.** `mvn package`는 1\~17번, `mvn install`은 1\~22번이에요. "테스트 건너뛰고 패키징"이 따로 옵션(`-DskipTests`)인 이유예요.
- **단계는 빈 자리고, 플러그인의 골(goal)이 붙어야 일을 해요.** 붙어 있는 건 패키징 종류(`jar`·`war`·`pom`)마다 정해져 있고, POM의 `<build><plugins>`로 더 붙일 수 있어요. 예를 들어 코드 생성기를 `generate-sources`에, 통합 테스트(Failsafe)를 `integration-test`·`verify`에 붙여요.
- 생명주기는 셋이에요. **default**(위 23단계), **clean**(`pre-clean`·`clean`·`post-clean`), **site**(문서 사이트). `mvn clean install`은 clean 생명주기의 `clean`까지 + default의 `install`까지예요.
- 단계 대신 **골을 직접** 부를 수도 있어요. `mvn dependency:tree`, `mvn help:effective-pom`은 생명주기와 상관없이 그 플러그인의 그 골만 실행해요.

**플러그인이 없으면?** 진짜 `mvn`을 비어 있는 로컬 저장소 + 오프라인으로 돌렸어요.

```text
$ mvn -o validate
  [INFO] Building hello 1.0
  [INFO] BUILD SUCCESS
  [INFO] Total time:  0.204 s
$ mvn -o compile
  [INFO] BUILD FAILURE
  [ERROR] Plugin org.apache.maven.plugins:maven-resources-plugin:3.3.1 or one of its dependencies could not be resolved:
  [ERROR]   Cannot access central (https://repo.maven.apache.org/maven2) in offline mode and the artifact org.apache.maven.plugins:maven-resources-plugin:jar:3.3.1 has not been downloaded from …
```

`validate`까지는 붙은 플러그인이 없어 성공했고, `compile`은 그 앞의 `process-resources`에 붙은 리소스 플러그인부터 못 받아 실패했어요. **Maven 코어는 컴파일을 할 줄 몰라요.** 첫 빌드에서 플러그인을 잔뜩 내려받는 이유이고, 사내망·폐쇄망에서 사내 저장소(Nexus·Artifactory) 미러가 필요한 이유예요. 또 POM에 플러그인 버전을 적지 않으면 **Maven 버전에 따라** 기본 플러그인 버전이 바뀌어요(이 Maven은 `maven-compiler-plugin:3.13.0`). 재현 가능한 빌드를 원하면 `<pluginManagement>`로 고정해요.

**핵심 정리** — 기본 생명주기 23단계 중 jar에서 플러그인이 붙은 단계는 8개(실측)이고, 단계를 부르면 앞 단계가 모두 실행돼요. Maven 코어는 순서만 알고 일은 플러그인이 해서, 오프라인·빈 저장소에선 `compile`부터 실패해요(실측).

## 5. 멀티 모듈과 리액터

```xml
<!-- multi/pom.xml (packaging pom) -->
<modules><module>app</module><module>core</module><module>api</module></modules>
<!-- app → core → api 의존 -->
```

```text
$ mvn -o validate   (multi)
[INFO] Reactor Build Order:
[INFO] shop-parent                                                        [pom]
[INFO] api                                                                [jar]
[INFO] core                                                               [jar]
[INFO] app                                                                [jar]
```

`<modules>`에는 `app, core, api` 순서로 적었는데, **리액터**가 모듈 사이의 의존 관계를 보고 `api → core → app`으로 다시 줄 세웠어요. 그래서 `core`를 빌드할 때 방금 만든 `api`를 써요(로컬 저장소에 설치하지 않아도). `-pl core -am`(이 모듈과 그 의존 모듈만), `-rf :core`(여기서부터 다시), `-T 4`(의존 관계가 허락하는 만큼 병렬) 같은 옵션도 이 순서표 위에서 동작해요.

**부모(상속)와 집합(aggregation)은 다른 개념**이에요. `<parent>`는 설정을 물려받는 것이고, `<modules>`는 함께 빌드할 목록이에요. 보통 루트 POM 하나가 둘 다 하지만, 회사 공통 부모(`company-parent`)는 모듈 목록 없이 상속만 해 주는 별도 아티팩트인 경우가 많아요.

**핵심 정리** — 리액터는 `<modules>`의 적힌 순서가 아니라 의존 관계로 빌드 순서를 정해요(실측). 상속(`<parent>`)과 집합(`<modules>`)은 별개예요.

## 6. 의존성과 범위

```xml
<dependency>
  <groupId>com.acme</groupId><artifactId>web-lib</artifactId><version>1.0</version>
  <scope>compile</scope>          <!-- 기본값 -->
</dependency>
```

| 범위 | 컴파일 | 테스트 | 실행(패키지) | 전이되나 | 쓰는 곳 |
|---|---|---|---|---|---|
| `compile` (기본) | ✅ | ✅ | ✅ | ✅ | 대부분의 라이브러리 |
| `provided` | ✅ | ✅ | ❌ (실행 환경이 줌) | ❌ | 서블릿 API, Lombok(19-04) |
| `runtime` | ❌ | ✅ | ✅ | ✅ | JDBC 드라이버(19-09), 로깅 백엔드 |
| `test` | ❌ (메인) | ✅ | ❌ | ❌ | JUnit, Mockito |
| `import` | — | — | — | — | `dependencyManagement` 안에서 BOM 가져오기(20-08) |

전이될 때 범위가 어떻게 바뀌는지가 그림 ⑦의 표예요. 실측으로 확인했어요.

```text
ⓕ 범위 — test-kit은 test, web-lib(→servlet-api provided, pdf-engine optional)
  test-kit:1.0:test
    assert-core:1.0:test          ← assert-core는 test-kit의 compile 의존성인데 test가 됨
  web-lib:1.0:compile
  (web-lib의 POM에는 servlet-api:4.0:provided와 pdf-engine:1.0 optional이 있지만 전이되지 않아 트리에 없음)
```

- `test` 범위 아래의 의존성은 모두 `test`가 돼요. 테스트 라이브러리가 메인 코드의 클래스 경로를 더럽히지 않아요.
- `provided`는 "실행할 곳이 준다"는 뜻이라 **전이되지 않아요**. `web-lib`를 쓰는 앱이 서블릿 API가 필요하면 직접 선언해야 해요.
- `optional`은 "이 기능을 쓰는 사람만 직접 추가하세요"예요(PDF 기능이 있는 라이브러리의 PDF 엔진 같은). 전이되지 않아요. 쓰다가 `NoClassDefFoundError`가 나면 optional 의존성을 직접 넣어야 하는 경우가 많아요.

**핵심 정리** — 범위는 "어느 클래스 경로에 들어가나 + 전이되나"예요. `test` 아래는 `test`가 되고(실측), `provided`·`optional`은 전이되지 않아요(실측).

## 7. 버전 조정 — 가장 가까운 것이 이긴다

같은 라이브러리가 그래프의 여러 곳에서 다른 버전으로 오면, Maven은 **하나만** 골라요(클래스 경로엔 하나만 있을 수 있으니까요, 20-02). 파일 저장소에 가짜 라이브러리를 올리고 Maven의 해석 엔진(`maven-resolver`)으로 트리를 만들었어요(`mvn dependency:tree -Dverbose`와 같은 정보).

```text
ⓐ 가장 가까운 것이 이김 — lib-a(→money 1.0), lib-b(→lib-c→money 2.0)
  lib-a:1.0:compile
    money:1.0:compile
  lib-b:1.0:compile
    lib-c:1.0:compile
      money:2.0:compile   (생략 — 1.0과 충돌)
ⓑ 깊이가 같으면 먼저 선언한 것 — lib-a(→1.0), lib-d(→2.0)  → money 1.0
ⓑ' 순서만 바꿈 — lib-d, lib-a                               → money 2.0
ⓒ 직접 선언이 이김 — lib-a(→1.0) + money 2.0 직접            → money 2.0
ⓓ dependencyManagement로 고정 — money 2.0 관리
  lib-a:1.0:compile
    money:2.0:compile   (원래 1.0 → 관리로 2.0)
ⓔ 제외 — lib-a에서 money를 빼면
  lib-a:1.0:compile
  lib-b:1.0:compile
    lib-c:1.0:compile
      money:2.0:compile
```

규칙은 두 줄이에요.

1. **그래프에서 루트에 가장 가까운 것**(nearest wins). 높은 버전이 아니에요. ⓐ에서 더 새 2.0이 졌어요. lib-c가 2.0의 새 API를 쓰면 실행 중 `NoSuchMethodError`예요(20-02).
2. **깊이가 같으면 먼저 선언한 것**. ⓑ와 ⓑ'처럼 `<dependencies>`의 **줄 순서**가 결과를 바꿔요. IDE에서 의존성 정렬 기능을 돌렸다가 운영 동작이 바뀌는 사고가 여기서 나요.

고치는 방법이에요.

- **직접 선언**(ⓒ): 깊이 1이라 항상 이겨요. 하지만 쓰지도 않는 라이브러리를 "버전 고정용"으로 적으면 의도가 안 보여요.
- **`dependencyManagement`**(ⓓ): "그래프 어디서 등장하든 이 버전으로"라는 규칙이에요. 의존성을 **추가하지는 않아요**. 부모 POM이나 BOM(20-08)에 회사 전체 버전을 모아 두는 표준 방법이에요.
- **`exclusions`**(ⓔ): 특정 경로에서 그 의존성을 끊어요. 다른 경로가 다시 데려올 수 있어요(ⓔ의 lib-c 경로).
- 확인은 `mvn dependency:tree -Dverbose`(누가 졌는지), `mvn dependency:tree -Dincludes=com.acme:money`(그 라이브러리만)로 해요. Maven Enforcer의 `dependencyConvergence`(모든 경로가 같은 버전이어야 통과)·`requireUpperBoundDeps`(이긴 버전이 누군가 요구한 것보다 낮으면 실패) 규칙을 켜면 ⓐ 같은 상황을 빌드가 막아 줘요.

**핵심 정리** — Maven은 가장 **가까운** 버전, 깊이가 같으면 **먼저 선언한** 버전을 골라요(실측 ⓐ·ⓑ). 새 버전이 진다는 게 함정이고, `dependencyManagement`로 고정하거나 Enforcer 규칙으로 막아요.

> [!example]- 🔮 예측해 보기: 팀원이 `pom.xml`의 `<dependencies>`를 알파벳순으로 정렬하는 PR을 올렸어요. 코드 변경은 없었는데, 배포 후 PDF 내보내기만 `NoSuchMethodError: 'com.acme.font.Glyph com.acme.font.Font.glyph(int)'`로 실패했어요. 무슨 일이 일어났을까요? (클릭해서 정답 확인)
> **정답**: 두 라이브러리가 같은 깊이에서 `font` 라이브러리의 다른 버전을 끌어오고 있었어요. Maven은 깊이가 같으면 **먼저 선언한 쪽**을 고르니(7절 실측 ⓑ·ⓑ'), 정렬로 줄 순서가 바뀌자 이긴 `font` 버전이 바뀌었어요. 새로 이긴 옛 버전엔 `glyph(int)`가 없어서 PDF 쪽이 깨졌어요. ① `mvn dependency:tree -Dverbose -Dincludes=com.acme:font`로 정렬 전후를 비교하면 원인이 보여요. ② `dependencyManagement`에 `font` 버전을 명시해 순서와 무관하게 만들고, ③ Enforcer의 `dependencyConvergence`로 이런 충돌 자체를 빌드에서 잡아요.
> **흔한 오해**: "POM의 줄 순서는 의미가 없다" — 의존성 순서는 버전 선택(같은 깊이)과 클래스 경로 순서(같은 클래스, 20-02)를 둘 다 정해요.
> **더 생각해 보기**: 같은 그래프를 Gradle로 빌드하면 가장 **높은** 버전을 골라서 결과가 달라요(20-07). 두 도구를 함께 쓰는 프로젝트라면 버전을 명시적으로 고정해 두는 게 안전해요.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 좌표 GAV · 유효 POM = 슈퍼 POM + 부모 + 나(실측) · 관례(`src/main/java`·`target`·Central)는 슈퍼 POM에서 · `help:effective-pom`
> 2. 생명주기 default 23단계(+ clean·site) · 단계를 부르면 앞 단계 전부 · jar에서 플러그인이 붙은 단계 8개(실측)
> 3. 코어는 순서만, 일은 플러그인 · 오프라인·빈 저장소 → `validate` 성공, `compile` 실패(실측) · 플러그인 버전은 `pluginManagement`로 고정
> 4. 리액터: 의존 관계로 빌드 순서(실측) · `-pl -am`·`-rf`·`-T` · 상속(`parent`) ≠ 집합(`modules`)
> 5. 범위: compile·provided(전이 X)·runtime·test(아래도 test, 실측)·import(BOM) · optional은 전이 X(실측)
> 6. 버전 조정: **가장 가까운 것** → 같은 깊이면 **먼저 선언한 것**(실측) · 새 버전이 질 수 있음
> 7. 고치기: 직접 선언 · `dependencyManagement`(추가 아님, 규칙) · `exclusions`(경로 하나) · Enforcer `dependencyConvergence`·`requireUpperBoundDeps`

## 9. ✅ 스스로 설명해 보기

- [ ] 유효 POM이 무엇이고 어떻게 만들어지는지 설명할 수 있다
- [ ] 생명주기 단계와 플러그인 골의 관계, `mvn package`가 실행하는 범위를 말할 수 있다
- [ ] 리액터가 빌드 순서를 정하는 방법과 상속·집합의 차이를 말할 수 있다
- [ ] 의존성 범위별로 클래스 경로와 전이 여부를 설명할 수 있다
- [ ] Maven의 버전 조정 규칙과 그 함정, 고치는 방법 세 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `mvn package`를 실행하면 `test` 단계도 실행된다
> B. Maven은 같은 라이브러리의 버전이 충돌하면 가장 높은 버전을 고른다
> C. `dependencyManagement`에 적은 의존성은 그 자체로 프로젝트에 추가된다
> D. `provided` 범위의 의존성은 그것을 쓰는 다른 프로젝트로 전이되지 않는다
> E. 리액터는 `<modules>`에 적힌 순서가 아니라 모듈 사이의 의존 관계로 빌드 순서를 정한다
> **정답**: A, D, E
> **해설**: Maven은 가장 **가까운** 버전을 골라요(B, 실측 ⓐ에서 2.0이 짐). `dependencyManagement`는 "등장하면 이 버전으로"라는 규칙일 뿐 의존성을 추가하지 않아요(C).

> [!example]- 🧩 퀴즈 2: Maven에 든 해석 엔진으로 실행했어요(`java -cp "$MAVEN_HOME/lib/*" Quiz.java`). 출력은? (클릭해서 정답 확인)
> ```java
> import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
> import org.eclipse.aether.*;
> import org.eclipse.aether.artifact.DefaultArtifact;
> import org.eclipse.aether.collection.CollectRequest;
> import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
> import org.eclipse.aether.graph.*;
> import org.eclipse.aether.impl.DefaultServiceLocator;
> import org.eclipse.aether.repository.*;
> import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
> import org.eclipse.aether.spi.connector.transport.TransporterFactory;
> import org.eclipse.aether.transport.file.FileTransporterFactory;
> import java.nio.file.*;
> import java.util.*;
>
> // 실행: java -cp "$MAVEN_HOME/lib/*" Quiz.java   (Maven에 들어 있는 의존성 해석 엔진 그대로)
> @SuppressWarnings("deprecation")
> public class Quiz {
>     static Path repo;
>
>     static void pom(String a, String v, String... deps) throws Exception {   // a는 deps(“이름:버전”)에 의존
>         Path d = repo.resolve("q/" + a + "/" + v);
>         Files.createDirectories(d);
>         StringBuilder sb = new StringBuilder();
>         for (String x : deps) sb.append("<dependency><groupId>q</groupId><artifactId>").append(x.split(":")[0])
>                 .append("</artifactId><version>").append(x.split(":")[1]).append("</version></dependency>");
>         Files.writeString(d.resolve(a + "-" + v + ".pom"), "<project><modelVersion>4.0.0</modelVersion><groupId>q</groupId><artifactId>" + a
>                 + "</artifactId><version>" + v + "</version><dependencies>" + sb + "</dependencies></project>");
>     }
>
>     public static void main(String[] args) throws Exception {
>         repo = Files.createTempDirectory("repo");
>         pom("z", "1.0"); pom("z", "2.0"); pom("z", "3.0");
>         pom("y", "1.0", "z:1.0"); pom("x", "1.0", "y:1.0"); pom("v", "1.0", "z:1.0"); pom("w", "1.0", "z:2.0");
>         DefaultServiceLocator loc = MavenRepositorySystemUtils.newServiceLocator();
>         loc.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
>         loc.addService(TransporterFactory.class, FileTransporterFactory.class);
>         RepositorySystem sys = loc.getService(RepositorySystem.class);
>         DefaultRepositorySystemSession s = MavenRepositorySystemUtils.newSession();
>         s.setLocalRepositoryManager(sys.newLocalRepositoryManager(s, new LocalRepository(repo.resolve("local").toFile())));
>         s.setChecksumPolicy(RepositoryPolicy.CHECKSUM_POLICY_IGNORE);
>         RemoteRepository remote = new RemoteRepository.Builder("q", "default", repo.toUri().toString()).build();
>         String[][] cases = { { "x", "w" }, { "v", "w" }, { "v", "w", "managed" } };
>         StringBuilder out = new StringBuilder();
>         for (String[] c : cases) {
>             CollectRequest r = new CollectRequest();
>             r.setRepositories(List.of(remote));
>             for (String a : c) if (!a.equals("managed")) r.addDependency(new Dependency(new DefaultArtifact("q:" + a + ":1.0"), "compile"));
>             if (List.of(c).contains("managed")) r.addManagedDependency(new Dependency(new DefaultArtifact("q:z:3.0"), "compile"));
>             Deque<DependencyNode> todo = new ArrayDeque<>(List.of(sys.collectDependencies(s, r).getRoot()));
>             while (!todo.isEmpty()) {
>                 DependencyNode n = todo.pop();
>                 if (n.getArtifact() != null && n.getArtifact().getArtifactId().equals("z")) out.append(n.getArtifact().getVersion()).append(" ");
>                 todo.addAll(n.getChildren());
>             }
>             out.append("| ");
>         }
>         System.out.println(out.toString().trim());
>     }
> }
> ```
> **정답**:
> ```text
> 2.0 | 1.0 | 3.0 |
> ```
> **해설**: 그래프는 `x → y → z:1.0`(깊이 3), `w → z:2.0`(깊이 2), `v → z:1.0`(깊이 2)이에요. 첫 경우는 **더 가까운** `w` 쪽의 2.0이 이겨요(새 버전이라서가 아니에요). 둘째는 `v`와 `w`가 같은 깊이 2라 **먼저 선언한** `v`의 1.0이 이겨요. 셋째는 `z:3.0`을 관리 버전으로 정해서 그래프 어디서 오든 3.0이 돼요(7절 ⓓ). 충돌에서 진 노드는 결과 트리에서 빠져서 `z`는 경우마다 한 번씩만 보여요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[20-07_Gradle_핵심|20-07 Gradle 핵심]] — XML 대신 코드로 빌드를 쓰고, 태스크 그래프와 증분 빌드로 빠르며, 충돌은 가장 높은 버전으로 푸는 도구예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(해석기의 두 단계, 플러그인의 클래스 로더, 로컬 저장소와 SNAPSHOT) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/20-06/` (`MavenLab.java` — ① 생명주기와 바인딩, ② 오프라인 `mvn`, ③ 리액터, ④ 유효 POM, ⑤ 버전 조정 일곱 경우 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/20-06
> java -cp "$MAVEN_HOME/lib/*" -Dstdout.encoding=UTF-8 MavenLab.java   # $MAVEN_HOME = Maven 설치 폴더(여기선 /opt/maven)
> cd work/multi && mvn -o validate -pl app -am                           # app과 그 의존 모듈만
> # 인터넷이 되는 환경이라면 (플러그인을 내려받아요)
> mvn -q help:effective-pom && mvn dependency:tree -Dverbose
> ```
> **변형 과제**
> 1. ⑤에 "lib-b를 `money:2.0`의 BOM으로 관리"하는 경우를 추가해 보세요. BOM을 `import` 범위로 가져오면 관리 버전이 어떻게 들어오는지(20-08 예고).
> 2. `lib-a`의 `money` 의존성을 `<scope>runtime</scope>`으로 바꾸면 ⓐ의 트리와 범위가 어떻게 바뀌는지 그림 ⑦의 표로 예상하고 확인해 보세요.
> 3. ③의 `core`가 `app`을 의존하게 바꿔 순환을 만들면 리액터가 무엇이라고 하는지 보세요.

### 🔬 내부 동작

#### 해석기의 두 단계 — 모으기와 고르기

`maven-resolver`는 ① **모으기**(collect): 루트의 의존성에서 시작해 각 라이브러리의 POM을 내려받아 읽고(그 POM의 부모·BOM까지 유효 POM으로 만들어), 그 의존성으로 내려가며 **모든 후보가 든 큰 그래프**를 만들어요. 이때 `exclusions`·`optional`·범위 규칙으로 가지를 잘라요. ② **고르기**(transform): 그래프 변환기들이 차례로 돌아요. 가장 중요한 `ConflictResolver`가 같은 `groupId:artifactId`끼리 모아 **버전 선택기**(가장 가까운 것, 같으면 먼저)로 이긴 것만 남기고, **범위 선택기**가 이긴 노드의 범위를 정하고(여러 경로 중 가장 넓은 범위), **선택 사항 선택기**가 optional을 정리해요. `-Dverbose`는 진 노드를 지우지 않고 "누구에게 졌다"는 표시를 남기는 모드예요(실습의 `(생략 — 1.0과 충돌)`). 버전 선택기를 바꿀 수 있어서 Maven 4는 "가장 높은 것" 같은 다른 전략도 고를 수 있게 하는 방향으로 가고 있어요.

#### 플러그인의 클래스 로더

플러그인도 라이브러리라서 자기 의존성이 있어요. Maven은 플러그인마다 **별도 클래스 로더**(ClassWorlds의 realm)를 만들어, 컴파일러 플러그인이 쓰는 라이브러리 버전과 프로젝트의 의존성 버전이 섞이지 않게 해요(15-09, 20-02의 로더 분리). 그래서 프로젝트가 Guava 20을 써도 Maven 자신은 Guava 33(실측 `/opt/maven/lib`)을 써요. 대신 플러그인에 추가 라이브러리를 주려면 `<plugin><dependencies>`에 적어야 하고, 프로젝트 의존성으로는 안 넘어가요.

#### 로컬 저장소와 SNAPSHOT

내려받은 것은 `~/.m2/repository/그룹/아티팩트/버전/`에 쌓여요. 한 번 받은 **릴리스 버전은 다시 확인하지 않아요**(불변이라는 약속). `-SNAPSHOT` 버전은 "개발 중"이라 원격 저장소의 `maven-metadata.xml`을 보고 하루 한 번(기본 `updatePolicy`) 새 빌드가 있는지 확인하고, 실제 파일은 `money-2.1-20261029.091500-3.jar`처럼 타임스탬프가 붙어요. 원격 저장소에서 받을 땐 `.sha1`·`.md5` 체크섬을 확인하는데, 실습의 파일 저장소에 체크섬을 안 뒀더니 해석기가 "Could not validate integrity of download" 경고를 냈어요(그래서 `.sha1`을 만들어 넣었어요). 서명(`.asc`)과 체크섬 검증은 공급망 보안의 첫 단계예요(20-08).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| Maven 1 (2004) | 프로젝트 모델·저장소 개념 | |
| Maven 2 (2005) | POM 4.0.0, **전이 의존성**과 가장 가까운 버전 규칙, 생명주기 | |
| Maven 3 (2010) | 병렬 빌드(`-T`), 성능·호환성 개선, Aether(지금의 maven-resolver) 도입 | |
| 3.8.1 (2021) | 기본으로 `http://` 저장소 차단(HTTPS만) | |
| 3.9 (2023~) | 플러그인 검증 경고, 기본 플러그인 버전 갱신, maven-resolver 1.9 | |
| 4.0 (RC 단계) | 빌드 POM과 배포용 소비자 POM 분리, POM 4.1.0, 해석 전략 개선 — 이 노트는 안정판 3.9.11 기준 | Maven 4 릴리스 노트 |

### 🔁 다른 언어로 치면

- **JavaScript(npm)**: `package.json` + `package-lock.json`. npm은 버전 충돌을 고르지 않고 `node_modules`를 **중첩**해 둘 다 설치해요(20-02). 그래서 Maven 같은 "가장 가까운 것" 규칙의 함정은 없지만, 같은 라이브러리가 여러 번 들어가요.
- **Python(pip)**: 최근 pip은 해석기(resolver)가 모든 제약을 동시에 만족하는 조합을 찾고, 없으면 **설치를 거부**해요. Maven처럼 조용히 하나를 고르지 않아요.
- **Rust(Cargo)**: 시맨틱 버저닝 호환 범위 안에서 가장 높은 버전을 고르고, 메이저 버전이 다르면 둘 다 넣어요. 잠금 파일(`Cargo.lock`)로 결과를 고정해요.
- **.NET(NuGet)**: "가장 낮은 적용 가능 버전"과 "가장 가까운 것이 이긴다(direct dependency wins)" 규칙을 함께 써요. Maven과 가장 닮았어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Maven은 충돌하면 최신 버전을 쓴다"
> **사실**: 가장 **가까운** 버전이에요. 더 새 버전이 깊은 곳에 있으면 져요(실측 ⓐ).

> [!bug] 🙅 흔한 오해: "`dependencyManagement`에 적으면 의존성이 추가된다"
> **사실**: 버전·범위 규칙만 정해요. 실제 의존성은 `<dependencies>`에 적어야 해요.

> [!bug] 🙅 흔한 오해: "Maven이 컴파일한다"
> **사실**: 코어는 순서만 정하고, 컴파일·테스트·패키징은 플러그인이 해요(실측: 플러그인이 없으면 `compile` 실패).

### 🏭 20년차 실무 노트

- **버전은 한곳에서 정하세요.** 회사 공통 부모 POM이나 BOM의 `dependencyManagement`·`pluginManagement`에 모으고, 각 프로젝트는 버전 없이 적어요. 버전 올리기가 한 줄 변경이 돼요.
- **Enforcer를 기본으로 켜세요.** `dependencyConvergence`·`requireUpperBoundDeps`·`banDuplicatePomDependencyVersions`·`requireMavenVersion`·`requireJavaVersion`. 처음 켜면 실패가 쏟아지는데, 그게 그동안 숨어 있던 7절의 문제들이에요.
- **Maven Wrapper(`mvnw`)를 쓰세요.** 저장소에 Maven 버전을 고정해 두면 개발자 PC·CI가 같은 Maven(=같은 기본 플러그인 버전)으로 빌드해요.
- **사내 저장소 미러를 두세요.** `settings.xml`의 `<mirrors>`로 모든 요청을 Nexus·Artifactory로 보내면 빌드가 외부 장애에 흔들리지 않고, 무엇을 받아 썼는지 기록이 남아요(공급망 보안, 20-08).
- **`mvn dependency:tree`는 PR마다 비교하세요.** 의존성 하나를 올리는 PR이 전이 의존성 수십 개를 바꾸는 일이 흔해요. 트리 차이를 PR에 자동으로 붙이는 팀이 사고가 적어요.

> [!danger] 🔥 실무 사고 — 보안 패치 버전을 올렸는데 스캐너가 계속 취약하대요
> **증상**: 보안 스캐너가 `jackson-databind`의 취약 버전을 지적해서, POM에 새 버전을 직접 선언하는 PR을 머지했어요. 다음 날 스캐너가 다른 서비스 모듈에서 여전히 옛 버전을 찾아냈어요.
> **원인**: 멀티 모듈 프로젝트에서 새 버전을 **한 모듈의 `<dependencies>`에만** 적었어요. 다른 모듈들은 각자 다른 라이브러리를 거쳐 옛 `jackson-databind`를 전이로 받고 있었고, 그 모듈들에선 가장 가까운 것이 여전히 옛 버전이었어요(7절 규칙). 모듈마다 결과가 달랐던 거예요.
> **해결**: 루트(부모) POM의 `dependencyManagement`에 Jackson BOM을 `import` 범위로 넣어 모든 모듈의 Jackson 버전을 한 번에 고정했어요(20-08). Enforcer의 `requireUpperBoundDeps`를 켜서 "누군가 더 높은 버전을 요구하는데 낮은 버전이 이긴" 경우를 빌드 실패로 만들었어요. 스캐너 결과를 모듈별로 확인하는 CI 단계도 추가했어요.
> **교훈**: 전이 의존성의 버전은 **직접 선언한 모듈에서만** 바뀌어요. 프로젝트 전체의 버전을 바꾸려면 관리 버전으로 한곳에서 정해야 해요.

### 🎤 면접 포인트

> [!question]- Q. Maven에서 같은 라이브러리의 다른 버전이 전이 의존성으로 들어오면 어떻게 되나요?
> **답변 뼈대**: Maven은 클래스 경로에 한 버전만 넣기 위해 의존성 조정을 합니다. 규칙은 의존성 그래프에서 루트에 가장 가까운 버전을 고르는 것이고, 깊이가 같으면 POM에 먼저 선언된 쪽을 고릅니다. 최신 버전을 고르는 게 아니라서, 더 새 버전이 필요한 라이브러리가 깊은 곳에 있으면 옛 버전이 이겨 실행 중 `NoSuchMethodError`가 날 수 있습니다. 확인은 `mvn dependency:tree -Dverbose`로 누가 이겼고 누가 졌는지 보고, 해결은 `dependencyManagement`나 BOM으로 버전을 명시적으로 고정하거나, 필요하면 `exclusions`로 특정 경로를 끊습니다. Maven Enforcer의 `dependencyConvergence`나 `requireUpperBoundDeps`로 이런 상황을 빌드 단계에서 막을 수 있습니다.
> **꼬리 질문** → "`provided`와 `optional`의 차이는?" → 둘 다 전이되지 않지만, `provided`는 실행 환경(서블릿 컨테이너 등)이 제공하니 패키지에 넣지 않는다는 뜻이고, `optional`은 패키지에는 들어가지만 이 라이브러리를 쓰는 쪽에는 전이시키지 않는, 즉 그 기능이 필요한 사람만 직접 추가하라는 뜻입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, Apache Maven 3.9.11, 리눅스 6.18 x86_64): `MavenLab.java`(① `maven-core-3.9.11.jar`의 `components.xml`·`default-bindings.xml`에서 읽은 23단계와 jar 바인딩, ② 오프라인 `mvn validate`·`compile` 출력, ③ 리액터 순서, ④ `maven-model-builder`로 만든 유효 POM, ⑤ `maven-resolver` 1.9.24로 해석한 일곱 경우의 트리), 퀴즈 2(같은 해석 엔진, 기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일). 이 환경은 외부 플러그인을 내려받지 않아 `dependency:tree`·`help:effective-pom` 플러그인 대신 그 플러그인들이 쓰는 엔진을 직접 호출했음
- Apache Maven 문서: "Introduction to the Build Lifecycle", "Introduction to the Dependency Mechanism"(범위 전파표, 가장 가까운 정의 규칙), POM Reference, Maven Enforcer 규칙 문서, [Maven 4.0.0-rc 릴리스 노트](https://maven.apache.org/docs/4.0.0-rc-4/release-notes.html)
