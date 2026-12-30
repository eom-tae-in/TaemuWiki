---
id: "62-02"
title: 느린 Gradle 구성 단계
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[46-01_Gradle_핵심_개념과_빌드_단계]]"
  - "[[46-02_Gradle_Kotlin_DSL]]"
related:
  - "[[46-06_Gradle_빌드_성능]]"
  - "[[46-05_멀티_모듈과_컨벤션_플러그인]]"
aliases: [구성 단계가 느린 빌드, Configuring Projects, providers.exec, "gradle --profile", tasks.register와 create]
examples:
  - _examples/config-lab/slow/build.gradle.kts
  - _examples/config-lab/fast/build.gradle.kts
sources:
  - gradle-docs:performance
  - gradle-docs:configuration-cache-requirements
  - gradle-docs:task-best-practices
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/gradle, kotlin/performance]
---

# 62-02. 느린 Gradle 구성 단계 — help만 쳤는데 git을 여덟 번 불렀어요

> **한 줄 요약**: 빌드 파일에 적은 코드는 **어떤 태스크를 시키든 매번** 돌아요. 바깥 프로그램, 의존성 풀기, 파일 읽기는 태스크가 돌 때로 미뤄요.

![[62-02_before-after.svg]]

- 태스크를 고르기 전에 빌드 파일부터 다 읽어요. 이때를 구성 단계라고 해요.
- `subprojects { }`에 적은 한 줄은 모듈 수만큼 돌아요.
- 재는 도구는 `--profile`이에요. 짐작으로 고치지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[46-01_Gradle_핵심_개념과_빌드_단계|빌드의 세 단계]]와 [[46-06_Gradle_빌드_성능|건너뛰어서 빨라지는 법]]을 배웠어요.
> **이 노트**는 건너뛸 수 없는 단계에 일을 넣어 둔 빌드를 고쳐요.
> **다음** 사례는 빌드는 멀쩡한데 라이브러리에 옛 코드가 남는 [[62-03_공개_inline_함수_변경의_호환성_문제|공개 inline 함수]]예요.
>
> 이 노트의 목표
> 1. 느린 것이 구성인지 실행인지 가를 수 있어요.
> 2. 범인을 하나씩 빼며 찾을 수 있어요.
> 3. 지금 하는 코드를 나중에 하는 코드로 바꿀 수 있어요.
>
> 읽는 시간 약 10분 · 회독 레벨 2

## 1. 증상

카페 앱의 모듈이 여덟 개가 됐어요. 테스트 하나를 돌려도 1초쯤 멈칫하고 시작해요. IDE가 프로젝트를 다시 읽을 때도 그래요. 캐시를 켜도, 바꾼 게 없어도 똑같아요.

아무 일도 안 하는 `help`를 쳐 봐요. 이것도 느리면 태스크 탓이 아니에요.

## 2. 재현

**코드: 모듈마다 도는 설정이에요**

```kotlin title="slow/build.gradle.kts" snippet="_examples/config-lab/slow/build.gradle.kts#slow"
version = "1.0-" + commitName()   // ① 모듈마다 git을 부른다

// ② 의존성을 지금 푼다
val jars = configurations["runtimeClasspath"].files.map { it.name }

tasks.create("stock-report") {   // ③ 태스크를 지금 만들고 파일도 지금 읽는다
    val lines = rootDir.walk()
        .filter { it.extension == "kts" }
        .sumOf { it.readLines().size }
    doLast { println("$lines 줄, $jars") }
}
```

**코드: 버전을 정할 때 부르는 함수예요**

```kotlin title="slow/build.gradle.kts" snippet="_examples/config-lab/slow/build.gradle.kts#git"
fun commitName(): String =
    ProcessBuilder("git", "describe", "--always", "--dirty").start()
        .inputStream.bufferedReader().readText().trim()
```

셋 다 그럴듯한 이유로 들어왔어요. 버전에 커밋을 적고, 보고서에 의존성 이름과 코드의 줄 수를 넣고 싶었거든요.

## 3. 원인 찾기

**코드: 어느 단계가 느린지 재요**

```bash fragment
./gradlew help --profile
```

`build/reports/profile`에 웹 문서가 생겨요. 이 빌드는 0.93초 가운데 0.6초가 **Configuring Projects**였어요. `help`가 한 일은 0.001초예요.

모듈별 시간도 나오는데, 이 빌드는 거의 다 루트에 몰려 보여요. `subprojects { }`가 루트의 빌드 파일에 있어서예요. 그래서 하나씩 빼 보며 쟀어요.

![[62-02_causes.svg]]

> [!quote] 📜 명세 — [Gradle 공식 문서 · 빌드 성능](https://docs.gradle.org/current/userguide/performance.html)
> 구성 단계는 어떤 태스크를 돌리든 거쳐요. 여기에 비싼 일이 있으면 `help`나 `tasks` 같은 간단한 명령까지 모든 빌드가 느려져요.

## 4. 고치기

![[62-02_now-later.svg]]

**코드: 물을 때 부르고, 한 번 물은 답을 함께 써요**

```kotlin title="fast/build.gradle.kts" snippet="_examples/config-lab/fast/build.gradle.kts#git"
// 물을 때까지 부르지 않는다
val commitName = providers.exec {
    commandLine("git", "describe", "--always", "--dirty")
}.standardOutput.asText.map { it.trim() }
```

`commitName`은 글자가 아니라 "물으면 글자를 줄 것"이에요. 그대로 태스크에 넘겨요.

**코드: 커밋 이름은 이 태스크가 돌 때만 필요해요**

```kotlin title="fast/build.gradle.kts" snippet="_examples/config-lab/fast/build.gradle.kts#build-info"
tasks.register<WriteProperties>("buildInfo") {
    destinationFile = layout.buildDirectory.file("build-info.properties")
    property("commit", commitName)
}
```

`version`에서는 커밋을 뺐어요. 거기 적으면 결국 구성할 때 물어야 해요. 커밋마다 버전이 바뀌면 [[46-06_Gradle_빌드_성능|빌드 캐시]]도 못 맞춰요.

**코드: 의존성과 파일은 목록이 아니라 약속으로 들고 있어요**

```kotlin title="fast/build.gradle.kts" snippet="_examples/config-lab/fast/build.gradle.kts#fast"
// 목록이 아니라 "나중에 풀 것"을 쥔다
val jars: FileCollection = configurations["runtimeClasspath"]
val sources: FileTree = fileTree(rootDir) { include("**/*.kts") }

tasks.register("stock-report") {   // 부를 때만 만든다
    inputs.files(jars, sources)
    doLast {
        val lines = sources.sumOf { it.readLines().size }
        println("$lines 줄, ${jars.map { it.name }}")
    }
}
```

> [!warning] ⚠️ 함정: `providers.exec`에 바로 `.get()`을 붙이면 그대로예요
> `providers.exec { … }.standardOutput.asText.get()`을 빌드 파일에 적으면 그 자리에서 git을 불러요. 모양만 바뀌었죠. `map`으로 이어 두고, `get()`은 태스크의 `doLast` 안이나 태스크의 입력을 받는 쪽에 맡겨요.

## 5. 다시 생기지 않게

구성 캐시를 켜면 규칙이 돼요. 구성의 결과를 저장해 두고 다음에는 통째로 건너뛰는데, 구성하는 동안 바깥 프로그램을 직접 부르면 **빌드를 실패시켜요.**

**결과: 느린 쪽에 `--configuration-cache`를 붙였어요**

```text fragment
8 problems were found storing the configuration cache,
1 of which seems unique.
- Build file 'build.gradle.kts': external process started
  'git describe --always --dirty'
```

여덟 번 불렀다는 것까지 알려 줘요. 고친 쪽은 저장하고, 두 번째부터 다시 써요.

- **`gradle.properties`에** `org.gradle.configuration-cache=true`를 적어요. 의존성을 푸는 줄과 파일을 읽는 줄은 이걸로 안 걸리니 리뷰에서 봐요.
- **리뷰**: 빌드 파일에서 `create`, `.files`, `readText`, `ProcessBuilder`를 보면 언제 도는지 물어요.
- **숫자 남기기**: 가끔 `help --profile`의 구성 시간을 적어요. 모듈을 더할 때 얼마나 느는지 보여요.

## 6. 확인 문제

1. `tasks.register("a") { println("안녕") }`은 `help`를 칠 때 인사할까요?
2. `doLast { }` 안에서 파일을 읽는 것은 괜찮을까요?
3. 구성 캐시를 켰더니 `help`는 빨라졌어요. 그러면 느린 줄은 안 고쳐도 될까요?

> [!example]- 🧩 정답과 해설
> 1. 아니요. 등록만 했으니 블록은 안 돌아요. `create`였다면 매번 인사해요. `register`여도 `a`를 부르면 구성하면서 인사해요.
> 2. 네. 태스크가 돌 때의 일이에요. 읽는 파일을 `inputs`로 알려 주면 안 바뀌었을 때 건너뛸 수도 있어요.
> 3. 아니요. 빌드 파일이나 설정이 바뀌면 구성을 다시 해요. 그때마다 느려요. 바깥 프로그램처럼 저장을 막는 것은 고치기 전에는 캐시도 못 써요.

## 7. 핵심 정리

`help`가 느리면 구성 단계가 느린 거예요. `--profile`로 재고, 하나씩 빼 보며 범인을 찾아요. 바깥 프로그램은 `providers.exec`로, 의존성과 파일은 약속으로 들고, 태스크는 `register`로 미뤄요. 구성 캐시를 켜 두면 다음에 누가 바깥 프로그램을 부를 때 빌드가 알려 줘요.

## 이 개념이 쓰이는 코틀린 노트

- [[46-01_Gradle_핵심_개념과_빌드_단계]] — 초기화, 구성, 실행의 순서
- [[46-06_Gradle_빌드_성능]] — 구성 캐시와 빌드 캐시
- [[46-05_멀티_모듈과_컨벤션_플러그인]] — `subprojects { }` 대신 쓰는 것
- [[50-04_빌드_문제_진단]] — 어느 단계의 문제인지 가르기
