---
id: "55-02"
title: Maven Central 게시
part: "[[55-00_라이브러리_개발_지도]]"
type: concept
level: 3
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[55-01_라이브러리_프로젝트_구성]]"
  - "[[05-03_빌드와_의존성_기초]]"
  - "[[51-05_CI_파이프라인_구성]]"
related:
  - "[[55-04_버전_정책과_변경_기록]]"
  - "[[45-05_멀티플랫폼_라이브러리_게시]]"
  - "[[46-08_재현_가능한_빌드]]"
aliases: [라이브러리 게시, publishing, Central Portal, PGP 서명, maven-publish, 네임스페이스 확인, generatePgpKeys, checkPomFile]
examples:
  - _examples/library-lab/bangeum/build.gradle.kts
sources:
  - kmp-docs:multiplatform-publish-libraries-to-maven
  - maven-central:requirements
  - maven-central:namespace
  - maven-central:immutable
  - maven-central:snapshots
  - maven-central:gradle
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/engineering]
---

# 55-02. Maven Central 게시 — 못 되돌리는 일은 맨 마지막에 하나만 둬요

> **한 줄 요약**: 누구나 받아 쓰게 하려면 **이름을 확인받고, 파일을 갖추고, 서명해서** 올려요. 한 번 공개한 판은 고치거나 지울 수 없으니 그 앞에서 다 확인해요.

![[55-02_flow.svg]]

- 먼저 내 컴퓨터의 폴더에 올리고, 다른 프로젝트에서 받아 써 봐요.
- 소스, 문서, 서명, 라이선스가 빠지면 Maven Central이 받아 주지 않아요.
- 비밀 열쇠와 토큰은 저장소에 넣지 않아요. CI의 비밀 칸에 둬요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[55-01_라이브러리_프로젝트_구성|라이브러리의 빌드 파일]]을 차렸어요.
> **이 노트**는 그 결과를 파일로 묶어 연습용 저장소에 올리고, 진짜로 올릴 때 더 필요한 것을 따라가요.
> **다음**은 처음 만난 사람이 5분 안에 써 보게 하는 [[55-03_라이브러리_문서와_샘플|문서와 샘플]]이에요.
>
> 이 노트의 목표
> 1. 게시할 때 만들어지는 다섯 파일이 저마다 왜 있는지 말할 수 있어요.
> 2. 공개하기 전에 내 컴퓨터에서 확인할 수 있는 것을 다 확인할 수 있어요.
> 3. 서명이 무엇을 막아 주고 무엇을 못 막는지 설명할 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 3

## 1. 왜 필요할까

앱에 한 줄을 적으면 라이브러리가 내려와요. 그 한 줄이 통하려면 누군가 그 자리에 파일을 올려 뒀어야 해요. 자바와 코틀린 라이브러리의 대부분은 **Maven Central**에 있어요.

여기에 올리는 일은 파일 복사와 달라요. 급히 올렸다가 틀린 것을 봐도 바꿀 수 없어요. 공식 안내의 답은 짧아요. 고친 것은 **새 번호로** 내라고 해요.

받아 쓰는 쪽에서 보면 고마운 규칙이에요. 어제 받은 1.2.0과 오늘 받은 1.2.0이 다르면 빌드를 믿을 수 없으니까요.

## 2. 직관

책을 내는 일과 닮았어요. 필명을 등록하고, 원고에 표지와 판권을 붙이고, 교정을 보고, 인쇄해요. 인쇄 전까지는 몇 번이고 고쳐요. 서점에 깔린 뒤에 오타를 찾으면 다음 쇄를 찍어요.

> [!tip] 🧩 비유가 깨지는 지점
> 잘못 찍은 책은 거둬들일 수라도 있어요. Maven Central에 공개한 판은 거둘 수 없어요. 틀린 판이 있다는 사실을 문서에 적고, 고친 판을 빨리 내는 것이 할 수 있는 전부예요.

## 3. 정확한 정의

**게시**는 정해진 이름의 파일 묶음을 저장소에 올리는 일이에요. Gradle의 `maven-publish`가 묶음을 만들어요.

![[55-02_files.svg]]

**코드: 소스와 문서를 담은 jar를 더해요.**

```kotlin title="build.gradle.kts" snippet="_examples/library-lab/bangeum/build.gradle.kts#jars"
java { withSourcesJar() }

val javadocJar = tasks.register<Jar>("javadocJar") {
    archiveClassifier = "javadoc"
    from(tasks.dokkaGeneratePublicationHtml)
}
```

`pom`에는 사람이 읽을 것도 적어요. 이름, 한 줄 소개, 주소, 라이선스, 만든 사람, 소스가 있는 곳이에요.

```kotlin title="build.gradle.kts" snippet="_examples/library-lab/bangeum/build.gradle.kts#publication"
publishing {
    publications.register<MavenPublication>("maven") {
        from(components["java"])
        artifact(javadocJar)
        pom {
            name = "bangeum"
            description = "지난 시간을 '3분 전'처럼 읽는 말로 바꿔요."
            url = "https://example.com/bangeum"
            licenses {
                license {
                    name = "The Apache License, Version 2.0"
                    url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                }
            }
```

> [!quote] 📜 명세 — [Maven Central의 요구 사항](https://central.sonatype.org/publish/requirements/)
> 소스 jar와 문서 jar, 파일마다 `.md5`와 `.sha1`과 서명이 있어야 해요. 줄 것이 없으면 안내 글만 담은 jar로 대신할 수 있어요. 버전은 `-SNAPSHOT`으로 끝나면 안 돼요.

## 4. 가장 작은 예제

연습은 내 컴퓨터의 폴더에 해요. 폴더도 저장소가 될 수 있어요.

```kotlin title="build.gradle.kts" snippet="_examples/library-lab/bangeum/build.gradle.kts#repository"
repositories {
    maven(layout.buildDirectory.dir("repo")) { name = "practice" }
}
```

**코드: 저장소에 `practice`라는 이름을 붙여서 태스크 이름에도 들어가요.**

```bash
./gradlew :bangeum:publishMavenPublicationToPracticeRepository
```

`build/repo/com/example/bangeum/bangeum/1.2.0/`에 파일 다섯과 해시가 생겨요. 이제 **다른 프로젝트**에서 받아요.

**코드: 앱의 저장소 목록에 그 폴더를 더하고 좌표를 적었어요.**

```text title="build.gradle.kts"
repositories {
    maven("../bangeum/build/repo")
    mavenCentral()
}
dependencies { implementation("com.example.bangeum:bangeum:1.2.0") }
```

**결과: 앱이 `3.minutes.toAgoText()`를 불렀어요.**

```text fragment
콩다방 · 3분 전
```

소스를 옆에 두고 쓰던 때와 다르게, 이제는 **내놓은 파일만** 보고 돌아요. 빠뜨린 의존성이나 `internal`로 숨긴 타입이 여기서 드러나요.

## 5. 실행 과정 따라가기

이번에는 진짜로 올릴 때 더 필요한 것이에요. 여기부터는 계정이 있어야 해서 문서를 따라 적었어요.

**첫째, 이름을 확인받아요.** `com.example`로 올리려면 `example.com`의 주인이어야 해요. 도메인의 TXT 레코드에 확인용 글자를 넣어 보여 줘요. 도메인이 없으면 `io.github.<내 이름>`을 써요. GitHub 계정으로 가입하면 이 이름은 대개 저절로 확인돼요.

**둘째, 열쇠 한 쌍을 만들어요.** 비밀 열쇠로 서명하고, 공개 열쇠는 열쇠 서버에 올려요.

![[55-02_keys.svg]]

**셋째, 서명을 붙여요.** 진짜로 낼 때만 요구하게 했어요.

```kotlin title="build.gradle.kts" snippet="_examples/library-lab/bangeum/build.gradle.kts#signing"
signing {
    isRequired = providers.gradleProperty("release").isPresent
    sign(publishing.publications["maven"])
}
```

**결과: 열쇠 없이 `-Prelease`를 주면 멈춰요.**

```text fragment
Cannot perform signing task ':bangeum:signMavenPublication'
because it has no configured signatory
```

**넷째, 올리고 공개해요.** 올린 묶음은 검사를 거쳐 기다려요. 빠진 것이 있으면 이때 알려 줘요. 사람이 공개를 누르면 받을 수 있게 되기까지 보통 15분에서 30분, 길면 몇 시간이 걸려요.

## 6. 내부에서는

내보내기 전에 `pom`을 검사하는 태스크가 Kotlin Gradle 플러그인에 들어 있어요.

```bash
./gradlew :bangeum:checkPomFileForMavenPublication
```

처음 돌렸을 때는 만든 사람의 메일과 소속, 소스의 주소가 빠졌다고 했어요. 그래서 이 부분을 더했어요.

```kotlin title="build.gradle.kts" snippet="_examples/library-lab/bangeum/build.gradle.kts#people"
developers {
    developer {
        name = "콩다방 개발팀"
        email = "dev@example.com"
        organization = "콩다방"
        organizationUrl = "https://example.com"
    }
}
scm {
    url = "https://example.com/bangeum/source"
    connection = "scm:git:https://example.com/source"
    developerConnection = "scm:git:https://example.com/source"
}
```

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Maven Central에 올리기](https://kotlinlang.org/docs/multiplatform/multiplatform-publish-libraries-to-maven.html)
> 플러그인이 돕는 태스크는 넷이에요. `generatePgpKeys`는 열쇠를 만들고, `uploadPublicPgpKey`는 공개 열쇠를 올려요. `checkSigningConfiguration`은 공개 열쇠가 서버에 있는지, `checkPomFileFor…Publication`은 `pom`이 요구를 채웠는지 봐요. 파일을 Maven Central로 **보내는** 일은 하지 않아요.

보내는 일은 다른 플러그인이 해요. Sonatype은 자기네 [공식 Gradle 플러그인이 아직 없다](https://central.sonatype.org/publish/publish-portal-gradle/)고 적고, 쓸 만한 커뮤니티 플러그인을 늘어놓아요. 코틀린의 공식 튜토리얼은 `com.vanniktech.maven.publish`를 써요. 소스와 문서 jar, 서명, 올리기를 한꺼번에 해 줘서 위의 설정 대부분이 짧아져요.

## 7. 다른 개념과의 관계

- **[[51-05_CI_파이프라인_구성|CI]]**: 내는 일은 사람의 노트북이 아니라 CI에서 해요. 누가 어떤 소스로 냈는지 남아요.
- **[[46-08_재현_가능한_빌드|재현 가능한 빌드]]**: 같은 소스로 같은 jar가 나오면, 올라간 파일이 진짜 그 소스인지 남이 확인할 수 있어요.
- **[[45-05_멀티플랫폼_라이브러리_게시|멀티플랫폼 게시]]**: 타깃마다 묶음이 하나씩 늘어요. 애플 타깃 때문에 맥이 필요해요.

## 8. 실전 판단 기준과 대안

![[55-02_where.svg]]

**스냅샷**은 덮어쓸 수 있는 판이에요. `1.3.0-SNAPSHOT`처럼 적어요. 검사를 받지 않고, 다른 주소에 있고, 90일쯤 지나면 지워져요. 써 보라고 건넬 때만 쓰고, 다른 라이브러리의 정식 판이 여기에 기대게 하지 않아요.

첫 공개는 `1.0.0`이 아니라 `0.1.0`으로 연습하는 것도 좋아요. 이름, 서명, `pom`이 다 맞는지 진짜 길로 한 번 가 봐요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "서명했으니 안전한 라이브러리다."** 서명은 **누가 냈고 도중에 안 바뀌었다**는 것만 알려 줘요. 안에 든 코드가 착한지는 몰라요.

**오해 2 — "공개는 자동으로 하는 편이 낫다."** 처음 몇 번은 검사까지만 자동으로 하고, 공개는 사람이 눌러요. 되돌릴 수 없는 칸이니까요.

> [!warning] ⚠️ 함정: 비밀 열쇠가 저장소에 들어가요
> `key.gpg`를 프로젝트 폴더에 뽑아 두고 `git add .`을 해요. 지우고 다시 커밋해도 기록에는 남아요. 새어 나갔다면 그 열쇠를 폐기하고 새로 만들어요. 토큰도 다시 발급받아요. 처음부터 프로젝트 밖에 두고, CI에는 비밀 값으로 넣어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 문서 jar가 575KB로 클래스의 서른일곱 배였어요. 앱이 받는 것은 클래스 jar뿐이라 앱은 커지지 않아요.
- **안전성**: 게시하는 토큰은 이 일에만 쓰고, 태그를 만들 때만 도는 작업에서만 꺼내요. 풀 리퀘스트에서 도는 작업에는 주지 않아요.
- **유지보수**: 열쇠와 계정이 한 사람에게만 있으면 그 사람이 떠난 날 새 판을 못 내요. 둘 이상이 낼 수 있게 해 둬요.

## 11. 확인 문제

1. 1.2.0을 공개하고 10분 뒤에 심한 버그를 찾았어요. 아직 아무도 안 받았을 것 같아요. 무엇을 할까요?
2. 앱에서는 잘 되는데, 게시한 것을 다른 프로젝트에서 받으면 `NoClassDefFoundError`가 나요. 무엇을 의심할까요?
3. 회사 도메인이 `my-shop.co.kr`이에요. 그룹 이름은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 고쳐서 1.2.1을 내요. 지우거나 바꿀 수 없어요. 1.2.0에 문제가 있다고 변경 기록에 적어요.
> 2. `compileOnly`로 담은 의존성이에요. `pom`에 안 적히니 앱이 받지 않아요. `pom`의 의존성 목록을 열어 봐요.
> 3. `kr.co.my-shop`이에요. 도메인을 그대로 뒤집고 붙임표도 남겨요. 코틀린 패키지에는 붙임표를 못 쓰니 `kr.co.myshop`처럼 따로 정해요.

## 12. 핵심 정리

게시는 이름 확인, 파일 묶기, 검사, 공개의 네 칸이에요. 마지막 칸만 되돌릴 수 없어요. 그래서 내 컴퓨터의 폴더에 먼저 올리고 다른 프로젝트에서 받아 써 봐요.

Maven Central은 소스와 문서, 라이선스와 만든 사람, 해시와 서명을 요구해요. 비밀 열쇠와 토큰은 CI의 비밀 칸에만 둬요. 틀린 판은 지우지 못하니 다음 번호로 고쳐요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 파일 묶음, 받아 쓰기, `pom` 검사, 열쇠가 없을 때의 오류는 이 컴퓨터에서 돌린 결과예요. 계정과 열쇠를 만들고 Maven Central로 보내는 일은 하지 않았어요. 그 부분은 2026년 12월의 공식 문서를 읽고 적었어요. 화면과 플러그인은 자주 바뀌니 낼 때 다시 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[55-04_버전_정책과_변경_기록]] — 올리기 전에 번호 정하기
- [[38-07_공식_라이브러리_목록과_안정성]] — 받아 쓰는 쪽에서 라이브러리 고르기
