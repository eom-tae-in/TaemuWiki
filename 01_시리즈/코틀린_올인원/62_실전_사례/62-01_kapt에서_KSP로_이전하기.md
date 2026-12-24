---
id: "62-01"
title: kapt에서 KSP로 이전하기
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[48-02_KSP와_프로세서_작성]]"
  - "[[48-03_kapt의_동작과_한계]]"
related:
  - "[[46-01_Gradle_핵심_개념과_빌드_단계]]"
  - "[[50-04_빌드_문제_진단]]"
aliases: [kapt KSP 이전 사고, No providers found in processor classpath, 남은 생성물, "내 컴퓨터에서는 되는 빌드"]
examples:
  - _examples/codegen-lab/moving.sh
  - _examples/golden/kapt-to-ksp.txt
  - _examples/codegen-lab/old-app/build.gradle.kts
sources:
  - kotlin-docs:ksp-kapt-migration
  - kotlin-docs:ksp-quickstart
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/gradle, kotlin/codegen]
---

# 62-01. kapt에서 KSP로 이전하기 — 내 컴퓨터에서는 되는데 CI만 빨개요

> **한 줄 요약**: KSP를 넣고 `kapt` 플러그인을 남겨 두면, **어제 kapt가 만든 파일**이 빌드를 통과시켜 줘요. 옮긴 모듈은 `clean`부터 빌드하고 `kapt`를 바로 지워요.

![[62-01_green-red.svg]]

- `kapt(…)`를 `ksp(…)`로 낱말만 바꿔서 되는 것은 처리기가 KSP도 지원할 때예요.
- 처리기가 바뀌면 만들어지는 이름도 바뀔 수 있어요.
- `kapt` 플러그인이 남아 있으면 빨라지지도 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[48-03_kapt의_동작과_한계|kapt]]가 왜 느린지, [[48-02_KSP와_프로세서_작성|KSP]]가 어떻게 다른지 배웠어요.
> **이 노트**는 둘을 바꾸는 날에 실제로 걸려 넘어지는 자리예요.
> **다음** 사례도 빌드예요. 아무 일도 안 시켰는데 기다리는 [[62-02_느린_Gradle_구성_단계|느린 구성 단계]]예요.
>
> 이 노트의 목표
> 1. 이어서 한 빌드의 초록을 의심할 수 있어요.
> 2. 처리기, 이름, 플러그인의 순서로 옮길 수 있어요.
> 3. 정말 빨라졌는지 태스크 목록으로 확인할 수 있어요.
>
> 읽는 시간 약 9분 · 회독 레벨 2

## 1. 증상

빌드를 빠르게 하려고 모듈 하나의 kapt를 KSP로 바꿨어요. 내 컴퓨터에서는 빌드도 테스트도 통과해요. 올리자마자 CI가 빨개져요.

**결과: CI의 기록이에요**

```text fragment
> Task :old-app:compileKotlin FAILED
e: Coffee.kt:9:39 Unresolved reference 'CoffeeMaps'.
```

다시 내려받은 동료의 컴퓨터에서도 실패해요. 내 것만 돼요.

## 2. 재현

`@ToMap`이 붙은 클래스를 맵으로 바꾸는 코드를 만들어 주는 처리기예요. 처음의 빌드 파일은 이래요.

**코드: 자바로 만든 처리기를 kapt로 돌려요**

```kotlin title="old-app/build.gradle.kts" snippet="_examples/codegen-lab/old-app/build.gradle.kts#old-app"
plugins { kotlin("kapt") }

dependencies {
    compileOnly(project(":annotations"))
    kapt(project(":java-processor"))
}
```

먼저 `kapt(…)`를 `ksp(…)`로 바꿔요. 이건 바로 알려 줘서 괜찮아요.

**결과: 자바 처리기는 KSP가 못 돌려요**

```text fragment
e: [ksp] No providers found in processor classpath.
```

그래서 KSP용으로 만든 처리기로 바꿔요. 아직 kapt를 쓰는 다른 처리기가 있을까 봐 `kapt` 플러그인은 남겨 둬요. 여기서 초록이 떠요.

**결과: 같은 코드인데 `clean`이 있고 없고가 달라요**

```text fragment
gradlew compileKotlin         → BUILD SUCCESSFUL
gradlew clean compileKotlin   → Unresolved reference 'CoffeeMaps'
```

## 3. 원인 찾기

`CoffeeMaps`는 누가 만들었을까요? 내 컴퓨터의 `build` 폴더에서 이름으로 찾아봐요.

**결과: 어제 만든 파일이 남아 있어요**

```text fragment
build/generated/source/kapt/main/cafe/CoffeeMaps.java
build/generated/ksp/main/kotlin/cafe/CoffeeToMap.kt
```

위는 어제 kapt가, 아래는 오늘 KSP가 만들었어요. 맡길 처리기가 없어진 `kaptKotlin` 태스크는 `SKIPPED`로 지나가고, 지나간 태스크는 옛 결과를 치우지 않아요. 플러그인은 여전히 그 폴더를 소스로 넘겨요. CI에는 어제가 없으니 바로 드러나요.

`kapt` 플러그인까지 한 번에 지우고 이어서 빌드해 봤어요. 파일은 남아 있어도 소스로 넘기는 사람이 없어서, 내 컴퓨터에서도 바로 실패했어요.

> [!quote] 📜 명세 — [공식 문서 · kapt에서 KSP로](https://kotlinlang.org/docs/ksp-kapt-migration.html)
> 처리기가 KSP를 지원하는지 먼저 확인해요. 라이브러리 대부분은 `kapt`를 `ksp`로 바꾸면 되지만, 더 바꿀 것이 있는지 라이브러리의 문서를 봐요. 다 옮긴 뒤에는 `kapt` 플러그인과 남은 설정을 지워요.

## 4. 고치기

부르는 곳을 새 이름에 맞춰요. 이 처리기는 클래스 대신 확장 함수를 만들어요.

**코드: 만들어지는 것이 바뀌면 부르는 곳도 바뀌어요**

```kotlin fragment
CoffeeMaps.toMap(coffee)   // kapt 때: 자바 클래스의 정적 메서드
coffee.toMap()             // KSP 때: 코틀린 확장 함수
```

그러고 나서 `kapt` 플러그인을 지워요. 잊기 쉬운데, 빨라지는 것은 이때부터예요.

![[62-01_tasks.svg]]

> [!warning] ⚠️ 함정: 처리기에 넘기던 설정도 옮겨야 해요
> `kapt { arguments { … } }`에 적은 것은 KSP가 안 읽어요. `ksp { arg("이름", "값") }`으로 다시 적어요. 이름을 잘못 적어도 **아무 말이 없어요.** 한 글자 틀리게 적어 보니 빌드는 초록이고 만들어질 파일만 없었어요.

## 5. 다시 생기지 않게

![[62-01_steps.svg]]

- **모듈 하나씩** 끝내요. 두 플러그인이 같이 있는 기간이 짧을수록 옛 파일에 속을 일이 없어요.
- **올리기 전 한 번**은 `clean`을 붙이거나, 저장소를 새 폴더에 받아 빌드해요.
- **만들어진 파일을 견줘요.** 옮기기 전후에 `build/generated`의 파일 목록을 적어 두면, 빠진 것과 이름이 바뀐 것이 보여요.
- **남은 kapt 찾기**: `kaptGenerateStubsKotlin`이 빌드 기록에 보이면 아직 남아 있는 거예요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — 이렇게 확인했어요 (`_examples/codegen-lab/moving.sh`)
> 복사한 프로젝트에서 KSP 2.3.16으로 한 걸음씩 옮기며 돈 태스크와 오류를 적었어요. 기록은 `_examples/golden/kapt-to-ksp.txt`에 있어요.

## 6. 확인 문제

1. KSP로 옮긴 뒤에도 `kaptGenerateStubsKotlin`이 돌아요. 의존성에는 `kapt(…)`가 하나도 없어요. 왜일까요?
2. 처리기 셋 가운데 하나가 KSP를 지원하지 않아요. 나머지 둘만 옮기면 빨라질까요?
3. 동료가 "안 되면 `clean` 하세요"를 규칙으로 정하자고 해요. 뭐라고 할까요?

> [!example]- 🧩 정답과 해설
> 1. 플러그인이 남아 있어서예요. 처리기가 없어도 사본은 만들어요. `plugins`에서 지워요.
> 2. 그 모듈은 거의 그대로예요. 사본을 계속 만드니까요. 남은 하나를 쓰는 코드만 작은 모듈로 떼어 내면 나머지는 빨라져요.
> 3. 평소에 `clean`이 필요하다면 빌드 어딘가가 잘못된 거예요. 옮기는 날의 확인용으로만 쓰고, 두 플러그인이 같이 있는 상태를 없애는 쪽을 규칙으로 정해요.

## 7. 핵심 정리

kapt에서 KSP로 옮길 때 위험한 것은 실패가 아니라 거짓 초록이에요. `kapt` 플러그인이 남아 있으면 옛 생성물이 소스로 계속 들어가요. 처리기가 KSP를 지원하는지 보고, 만들어지는 이름이 바뀌었는지 보고, 깨끗이 빌드하고, 플러그인까지 지워요. 빨라졌는지는 태스크 목록에서 사본 만들기가 사라졌는지로 확인해요.

## 이 개념이 쓰이는 코틀린 노트

- [[48-03_kapt의_동작과_한계]] — 사본을 만드느라 느린 까닭
- [[48-02_KSP와_프로세서_작성]] — KSP 처리기가 만드는 것
- [[46-06_Gradle_빌드_성능]] — 건너뛴 태스크를 읽는 법
- [[50-04_빌드_문제_진단]] — 한 컴퓨터에서만 되는 빌드
