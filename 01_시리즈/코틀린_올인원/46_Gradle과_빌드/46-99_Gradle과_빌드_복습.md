---
id: "46-99"
title: Gradle과 빌드 복습
part: "[[46-00_Gradle과_빌드_지도]]"
type: review
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[46-01_Gradle_핵심_개념과_빌드_단계]]"
  - "[[46-03_Gradle_의존성_관리]]"
  - "[[46-05_멀티_모듈과_컨벤션_플러그인]]"
  - "[[46-06_Gradle_빌드_성능]]"
related:
  - "[[47-04_증분_컴파일과_ABI]]"
aliases: [Gradle 정리, 빌드 복습]
examples:
  - _examples/convention-lab/settings.gradle.kts
  - _examples/convention-lab/gradle.properties
  - _examples/convention-lab/planner/build.gradle.kts
sources:
  - gradle-docs:build-lifecycle
  - gradle-docs:performance
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-99. Gradle과 빌드 복습

> **한 줄 요약**: 빌드 파일은 할 일을 **적는** 코드이고, 좋은 빌드는 되풀이를 줄이고, 안 해도 될 일을 건너뛰고, 내일도 같은 결과를 내요.

![[46-99_map.svg]]

- `doLast` 밖의 코드를 보면 "시키지 않아도 도는구나"라고 읽어요.
- `api`를 보면 "이 타입이 밖으로 나가는구나"라고 읽어요.
- `+`가 붙은 버전을 보면 "내일은 다를 수 있겠구나"를 떠올려요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 46 파트의 여덟 편으로 빌드를 읽고, 나누고, 빠르게 하고, 고정했어요.
> **이 노트**는 새로운 내용 없이, 파일 하나를 고칠 때 빌드가 어디까지 움직이는지 보며 모아 봐요.
> **다음**은 [[47-01_컴파일러_단계_개요|컴파일러 단계 개요]]예요. `compileKotlin` 태스크 안으로 들어가요.
>
> 이 노트의 목표
> 1. 빌드 파일의 줄마다 언제, 무엇을 하는지 말할 수 있어요.
> 2. 고친 자리를 보고 다시 컴파일될 모듈을 예측할 수 있어요.
> 3. 느리거나 결과가 달라진 빌드의 까닭을 좁혀 갈 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[46-01_Gradle_핵심_개념과_빌드_단계\|46-01 빌드 단계]] | 할 일을 다 적은 다음에 필요한 것만 해요 |
| [[46-02_Gradle_Kotlin_DSL\|46-02 Kotlin DSL]] | `plugins`를 먼저 읽어서 나머지 이름이 생겨요 |
| [[46-03_Gradle_의존성_관리\|46-03 의존성]] | 공개 함수에 보이는 타입이면 `api`예요 |
| [[46-04_Kotlin_Gradle_플러그인(KGP)\|46-04 코틀린 플러그인]] | 컴파일러에게 할 말은 `compilerOptions`에 적어요 |
| [[46-05_멀티_모듈과_컨벤션_플러그인\|46-05 멀티 모듈]] | 되풀이하는 설정은 파일 이름이 곧 플러그인 이름이에요 |
| [[46-06_Gradle_빌드_성능\|46-06 성능]] | 네 가지가 서로 다른 일을 건너뛰어요 |
| [[46-07_그_밖의_빌드_도구\|46-07 다른 도구]] | 도구가 달라도 컴파일러는 같아요 |
| [[46-08_재현_가능한_빌드\|46-08 재현]] | 잠금은 번호를, 검증은 내용을 지켜요 |

## 2. 서로 이어지는 규칙

**적는 때와 하는 때는 달라요.** 구성 단계의 코드가 짧고 조용해야 구성 캐시도, 다른 모듈의 빌드도 편해요. 진짜 일은 태스크에 맡겨요.

**경계가 좋으면 빨라져요.** `implementation`으로 감추면 아래가 바뀌어도 위가 쉬어요. 감추기는 설계의 규칙이면서 속도의 규칙이에요.

**같은 입력에는 같은 출력이 나와야 해요.** 최신 확인, 빌드 캐시, 재현 가능한 jar가 모두 이 약속에 기대요. 시각이나 환경 변수를 몰래 읽으면 셋이 한꺼번에 흔들려요.

## 3. 퀴즈

**퀴즈 1 — 결과.** `gradlew help`를 치면 무엇이 찍힐까요?

```kotlin fragment
println("하나")
tasks.register("hello") { println("둘"); doLast { println("셋") } }
```

**퀴즈 2 — 버그 찾기.** 배포 때마다 빌드가 처음부터 다시 돌아요. 어디가 문제일까요?

```kotlin fragment
val builtAt = System.currentTimeMillis().toString()
tasks.jar { manifest { attributes("Built-At" to builtAt) } }
```

**퀴즈 3 — 고르기.** `api`일까요, `implementation`일까요?

1. `fun load(): JsonObject`를 공개하는 모듈이 직렬화 라이브러리를 써요.
2. 함수 안에서만 로그 라이브러리를 써요.
3. 테스트에서만 쓰는 가짜 서버 라이브러리예요.

**퀴즈 4 — 까닭 찾기.** 어떤 기능이나 파일을 볼까요?

1. 할 일이 없는데 명령마다 10초를 기다려요.
2. 어제와 같은 커밋인데 오늘만 테스트가 실패해요.
3. JDK를 올렸는데 모듈 하나만 옛 버전으로 컴파일돼요.

> [!example]- 🧩 정답과 해설
> 1. "하나"만 찍혀요. 블록은 그 태스크가 필요할 때 열리고, `doLast`는 실행할 때 불려요. ([[46-01_Gradle_핵심_개념과_빌드_단계|46-01]])
> 2. 매번 달라지는 시각이 jar의 입력이에요. 구성 단계에서 읽어서 구성 캐시도 도움이 되지 않아요. 커밋의 시각처럼 소스에서 정해지는 값을 써요. ([[46-08_재현_가능한_빌드|46-08]])
> 3. ① `api`. 돌려주는 타입이 밖으로 나가요. ② `implementation`. ③ 둘 다 아니고 `testImplementation`이에요. ([[46-03_Gradle_의존성_관리|46-03]])
> 4. ① 구성 단계. 구성 캐시를 켜요. ② 열어 둔 버전. 잠금 파일을 둬요. ③ 그 모듈만 설정을 따로 적은 거예요. 컨벤션 플러그인으로 옮겨요.

## 4. 한 번 고치고 끝까지 따라가 보기

`convention-lab`의 모듈은 셋이에요. app이 planner를, planner가 calendar를 `implementation`으로 써요. calendar를 조금씩 다르게 고치며 `:app:run`을 실행했어요.

결과를 보기 전에 짐작해 봐요. 함수의 **본문**만 고치면 몇 개를 컴파일할까요? **공개 함수**를 더하면요?

![[46-99_four-runs.svg]]

**결과: 본문만 고쳤을 때예요. 건너뛴 줄이 더 많아요.**

```text
Reusing configuration cache.
> Task :calendar:compileKotlin
> Task :calendar:jar
> Task :planner:compileKotlin UP-TO-DATE
> Task :app:compileKotlin UP-TO-DATE
> Task :app:run
쉬는 날까지 8일
```

세 가지를 짚어 봐요.

- **구성**: 소스만 고쳤으니 빌드 파일을 다시 읽지 않았어요. 첫 줄이 그 말이에요.
- **경계**: 밖에서 보이는 모양이 그대로라 planner가 쉬었어요. 공개 함수를 더하자 planner는 다시 컴파일했어요.
- **감추기**: 그때도 app은 쉬었어요. planner가 calendar를 `implementation`으로 감췄으니까요.

> [!todo] 직접 해보기
> 1. `_examples/convention-lab`을 다른 곳에 복사해요.
> 2. planner의 `implementation(project(":calendar"))`를 `api(…)`로 바꿔요. 이제 app도 calendar의 이름을 볼 수 있어요.
> 3. calendar에 공개 함수를 하나 더하고 `:app:run`을 실행해요. 이번에는 app까지 셋 다 컴파일해요.

## 5. 빌드가 이상할 때 묻는 차례

1. **무엇이 실행됐나요?** `--dry-run`이나 `--task-graph`로 그래프를 봐요.
2. **왜 다시 했나요?** `--info`가 바뀐 입력을 알려 줘요.
3. **어떤 버전을 썼나요?** `dependencies`나 `dependencyInsight`로 골라진 버전을 봐요.
4. **어느 JDK였나요?** `gradlew -q javaToolchains`로 찾은 JDK를 봐요.

`clean`은 이 목록에 없어요. 까닭을 찾은 다음에도 필요하면 그때 써요.

## 6. 스스로 확인하기

- [ ] 초기화, 구성, 실행에서 각각 무엇이 나오는지 말할 수 있어요.
- [ ] 태스크 블록과 `doLast`의 차이를 예로 들 수 있어요.
- [ ] `api`로 적어야 하는 함수의 모양을 하나 적을 수 있어요.
- [ ] 되풀이하는 설정을 플러그인으로 옮기는 순서를 말할 수 있어요.
- [ ] `UP-TO-DATE`와 `FROM-CACHE`가 어떻게 다른지 말할 수 있어요.
- [ ] 버전을 잠그는 파일과 내용을 확인하는 파일을 구별할 수 있어요.

## 이 개념이 쓰이는 코틀린 노트

- [[47-04_증분_컴파일과_ABI]] — planner가 쉬어도 되는 까닭
- [[45-01_멀티플랫폼_프로젝트_구성]] — 플랫폼이 여럿인 빌드
- [[48-02_KSP와_프로세서_작성]] — 빌드에 코드 생성 끼우기
- [[53-06_모듈_경계_설계]] — 어디서 나눌지 정하기
