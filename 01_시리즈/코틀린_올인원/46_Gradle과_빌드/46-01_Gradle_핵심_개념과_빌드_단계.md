---
id: "46-01"
title: Gradle 핵심 개념과 빌드 단계
part: "[[46-00_Gradle과_빌드_지도]]"
type: concept
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[08-03_첫_Gradle_프로젝트]]"
  - "[[05-03_빌드와_의존성_기초]]"
related:
  - "[[46-02_Gradle_Kotlin_DSL]]"
  - "[[46-05_멀티_모듈과_컨벤션_플러그인]]"
  - "[[46-06_Gradle_빌드_성능]]"
aliases: [Gradle 생명주기, build lifecycle, 태스크 그래프, task graph, 구성 단계, 실행 단계, doLast]
examples:
  - _examples/lifecycle-lab/settings.gradle.kts
  - _examples/lifecycle-lab/app/build.gradle.kts
  - _examples/lifecycle-lab/calendar/build.gradle.kts
viz: [tool-gradle-lifecycle]
sources:
  - gradle-docs:build-lifecycle
  - gradle-docs:gradle-basics
  - gradle-docs:configuration-cache
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-01. Gradle 핵심 개념과 빌드 단계 — 할 일을 다 적은 다음에 일해요

> **한 줄 요약**: Gradle은 모듈을 알아내고(초기화), 빌드 파일을 다 실행해 할 일의 그래프를 만들고(구성), 그 가운데 필요한 태스크만 차례로 해요(실행).

![[46-01_three-phases.svg]]

- 빌드 파일은 일을 하는 파일이 아니라 **할 일을 적는 파일**이에요.
- 시킨 태스크와 그 태스크가 기대는 것만 실행돼요.
- 파일을 만들고 지우는 진짜 일은 `doLast { }` 안에 적어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[05-03_빌드와_의존성_기초|빌드와 의존성 기초]]에서 빌드가 무엇인지 봤고, [[08-03_첫_Gradle_프로젝트|첫 Gradle 프로젝트]]를 만들어 실행해 봤어요.
> **이 노트**는 명령을 치고 나서 끝날 때까지 Gradle 안에서 일어나는 일을 차례로 봐요.
> **다음**은 빌드 파일의 문법을 코틀린 코드로 읽는 [[46-02_Gradle_Kotlin_DSL|Kotlin DSL]]이에요.
>
> 이 노트의 목표
> 1. 프로젝트, 태스크, 플러그인이 무엇인지 말할 수 있어요.
> 2. 빌드 파일의 한 줄을 보고 어느 단계에서 실행되는지 말할 수 있어요.
> 3. 어떤 태스크가 어떤 차례로 실행될지 예측하고 확인할 수 있어요.
>
> 읽는 시간 약 17분 · 회독 레벨 2

## 1. 왜 필요할까

빌드 파일에 이런 태스크를 하나 적었어요. 오래된 결과 폴더를 지우는 태스크예요.

**코드: 겉보기에는 멀쩡해요.**

```kotlin fragment
tasks.register("wipe") { project.delete("out") }
```

며칠 뒤 태스크 목록이 궁금해서 `gradlew tasks`를 쳤어요. `wipe`는 부르지도 않았는데 `out` 폴더가 사라졌어요.

고장이 아니에요. 빌드 파일의 코드가 **언제** 실행되는지 몰라서 생긴 일이에요. 그 차례를 알면 이런 사고도, 까닭 모르게 느린 빌드도 피할 수 있어요.

## 2. 직관

이삿날을 떠올려 봐요. 일을 잘하는 업체는 짐부터 나르지 않아요.

먼저 방이 몇 개인지 세요. 그다음 **방마다 들어가 쪽지를 붙여요.** "책장은 책을 뺀 다음에" 같은 순서도 쪽지에 적어요. 쪽지를 다 이은 뒤에야 짐을 날라요.

작은방만 옮겨 달라고 해도 방을 다 둘러봐요. 작은방의 짐이 거실의 무엇과 이어져 있는지 봐야 아니까요.

> [!tip] 🧩 비유가 깨지는 지점
> 이삿날의 쪽지는 한 번 쓰고 버려요. Gradle은 쪽지를 저장해 두었다가 다음에 그대로 쓸 수 있어요. 또 서로 기대지 않는 일은 여럿이 동시에 하기도 해요.

## 3. 정확한 정의

![[46-01_three-words.svg]]

- **프로젝트**: 빌드 파일 하나가 맡는 단위예요. 흔히 모듈이라고 불러요.
- **태스크**: 이름이 붙은 할 일이에요. `:app:jar`는 "app 프로젝트의 jar 태스크"라는 주소예요.
- **플러그인**: 태스크와 설정을 미리 짜 둔 꾸러미예요.

태스크끼리는 "이것이 끝나야 저것을 한다"는 관계로 이어져요. 이 관계를 모은 것이 **태스크 그래프**예요. 화살표를 따라가다 제자리로 돌아오는 길은 있을 수 없어요.

명령 하나는 세 단계를 지나요.

| 단계 | 읽는 것 | 나오는 것 |
|---|---|---|
| **초기화** | `settings.gradle.kts` | 모듈의 목록 |
| **구성** | 모듈마다 있는 `build.gradle.kts` 전부 | 태스크 그래프 |
| **실행** | 그래프에 든 태스크 | 파일, 테스트 결과 |

## 4. 가장 작은 예제

플러그인도 소스도 없는 프로젝트예요. 줄마다 `println`을 넣어 언제 실행되는지 찍어 봐요.

**코드: 모듈 둘을 알려 줘요.**

```kotlin title="settings.gradle.kts" snippet="_examples/lifecycle-lab/settings.gradle.kts#settings"
rootProject.name = "lifecycle-lab"
println("① 초기화: settings.gradle.kts")
include("calendar", "app")
```

**코드: calendar에는 태스크가 하나 있어요.**

```kotlin title="calendar/build.gradle.kts" snippet="_examples/lifecycle-lab/calendar/build.gradle.kts#calendar"
println("② 구성: calendar")

tasks.register("compile") {
    println("② 구성: calendar의 compile을 준비")
    doLast { println("③ 실행: 달력을 컴파일") }
}
```

**코드: app의 태스크 셋 가운데 둘이 이어져 있어요.**

```kotlin title="app/build.gradle.kts" snippet="_examples/lifecycle-lab/app/build.gradle.kts#app"
println("② 구성: app")

val compile = tasks.register("compile") {
    dependsOn(":calendar:compile")
    println("② 구성: app의 compile을 준비")
    doLast { println("③ 실행: 앱을 컴파일") }
}

tasks.register("pack") {
    dependsOn(compile)
    doLast { println("③ 실행: 앱을 묶기") }
}

tasks.register("report") {
    println("② 구성: app의 report를 준비")
    doLast { println("③ 실행: 보고서 쓰기") }
}
```

`dependsOn`이 쪽지에 적은 순서예요. 그대로 이으면 이런 그래프가 돼요.

![[46-01_graph.svg]]

## 5. 실행 과정 따라가기

`gradlew :app:pack`을 실행해요. 결과를 보기 전에 찍힐 차례를 짐작해 봐요.

**결과: 구성이 다 끝난 다음에야 실행이 시작돼요.**

```text
① 초기화: settings.gradle.kts
② 구성: app
② 구성: calendar
② 구성: app의 compile을 준비
② 구성: calendar의 compile을 준비
③ 실행: 달력을 컴파일
③ 실행: 앱을 컴파일
③ 실행: 앱을 묶기
```

![[46-01_order.svg]]

눈여겨볼 곳이 셋이에요.

- app의 태스크만 시켰는데 **calendar의 빌드 파일도** 실행됐어요.
- `report`의 `println`은 한 번도 찍히지 않았어요.
- 태스크 블록 안의 `println`이 실행이 아니라 구성에서 찍혔어요.

> [!viz] V31 · Gradle 생명주기와 태스크 그래프
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/tool-gradle-lifecycle/)
> **학습 목표**: Gradle 명령 하나가 초기화, 구성, 실행을 차례로 지나가며, 빌드 파일의 어떤 줄이 어느 단계에서 실행되고 어떤 태스크가 실행 목록에 드는지 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 2개 · 13단계)
> > **① 처음 실행**
> > 1. gradlew :app:pack을 실행했어요. 맨 먼저 settings.gradle.kts를 읽어 모듈이 calendar와 app 둘이라는 것을 알아내요. (settings.gradle.kts 5행)
> > 2. app의 빌드 파일을 위에서 아래로 실행해요. register로 적은 태스크는 이름만 적어 두고 블록은 열지 않아요. (app/build.gradle.kts 2행)
> > 3. app의 태스크만 시켰는데 calendar의 빌드 파일도 읽었어요. 누가 누구에게 기대는지 알려면 다 읽어 봐야 해요. (calendar/build.gradle.kts 2행)
> >     - 🔮 app의 태스크만 시켰어요. calendar의 빌드 파일도 읽을까요? → **네, 읽어요**. 어떤 태스크가 필요한지는 빌드 파일을 다 읽어야 알 수 있어요. 그래서 모듈이 늘면 구성 시간도 늘어요.
> > 4. pack이 compile에 기대고 있어서 compile의 블록을 열었어요. 블록 안의 println은 실행 단계가 아니라 지금 찍혀요. (app/build.gradle.kts 6행)
> >     - 🔮 compile, pack, report 가운데 블록이 열리는 태스크는 무엇일까요? → **이번에 필요한 compile과 pack만**. register로 적은 블록은 필요할 때만 열려요. report는 이번 실행에 필요 없어요.
> > 5. app의 compile이 calendar의 compile에 기대서 그 블록도 열었어요. (calendar/build.gradle.kts 5행)
> > 6. 필요한 태스크를 다 이었더니 이런 그래프가 됐어요. 여기까지가 구성이에요. 아직 아무 일도 하지 않았어요. (app/build.gradle.kts 11·5행)
> > 7. 그래프의 맨 아래부터 실행해요. calendar의 doLast 블록이 이제야 움직여요. (calendar/build.gradle.kts 6행)
> > 8. calendar가 끝났으니 app의 compile 차례예요. dependsOn이 이 차례를 정했어요. (app/build.gradle.kts 7행)
> > 9. 시킨 태스크 pack이 마지막이에요. report의 블록은 준비도 실행도 되지 않았어요. (app/build.gradle.kts 12행)
> >
> > **② 구성 캐시로 다시 실행**
> > 1. --configuration-cache를 붙여 한 번 실행했어요. 찍힌 글자는 처음과 같아요. 다만 구성이 끝났을 때 태스크 그래프를 디스크에 저장했어요.
> > 2. 같은 명령을 다시 실행했어요. 초기화와 구성의 println이 하나도 찍히지 않고 곧바로 실행이에요. 저장해 둔 그래프를 불러왔어요. (calendar/build.gradle.kts 6행)
> >     - 🔮 같은 명령을 다시 실행하면 맨 먼저 무엇이 찍힐까요? → **③ 실행: 달력을 컴파일**. 빌드 파일이 그대로라 저장해 둔 그래프를 다시 써요. 빌드 파일의 코드는 한 줄도 실행하지 않아요.
> > 3. calendar가 끝났으니 app의 compile 차례예요. dependsOn이 이 차례를 정했어요. (app/build.gradle.kts 7행)
> > 4. 시킨 태스크 pack이 마지막이에요. report의 블록은 준비도 실행도 되지 않았어요. (app/build.gradle.kts 12행)
> >
> > 빌드 파일마다 println을 넣은 연습 프로젝트(lifecycle-lab)에서 :app:pack을 실행한 출력이에요. 글자와 순서는 Gradle 9.7.0의 출력 그대로예요.

## 6. 내부에서는

![[46-01_two-places.svg]]

태스크 블록은 태스크를 **설명하는** 코드예요. 이름표를 쓰는 일이라 구성 단계에서 실행돼요. `doLast { }`는 "나중에 이것을 해 줘"라고 맡겨 두는 람다예요. 태스크 차례가 왔을 때 비로소 불려요.

`register`는 한 번 더 미뤄요. 이름만 적어 두고, 누가 그 태스크를 필요로 할 때 블록을 열어요. 그래서 `report`는 준비조차 하지 않았어요.

### 그래프는 직접 볼 수 있어요

실행하지 않고 차례만 보려면 `--dry-run`을 붙여요. 이어진 모양까지 보려면 `--task-graph`를 붙여요.

**결과: `gradlew :app:pack --task-graph`**

```text fragment
Tasks graph for: :app:pack
\--- :app:pack (org.gradle.api.DefaultTask)
     \--- :app:compile (org.gradle.api.DefaultTask)
          \--- :calendar:compile (org.gradle.api.DefaultTask)
```

진짜 프로젝트에서는 `dependsOn`을 적는 일이 드물어요. 앞 태스크가 **만든 파일을 다음 태스크의 입력으로 넣으면** 관계도 함께 생겨요. [[46-02_Gradle_Kotlin_DSL|Kotlin DSL]]의 `tasks.jar { from(buildInfo) }`가 그 예예요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Build Lifecycle](https://docs.gradle.org/current/userguide/build_lifecycle.html)
> Gradle 9.7.0에서 봤어요. 서로 기대지 않는 태스크 사이의 차례는 약속된 것이 아니에요. 위 결과에서 app이 calendar보다 먼저 구성된 것도 우연히 그런 것으로 봐요. 차례가 중요하면 관계를 적어요.

## 7. 다른 개념과의 관계

- **[[12-05_람다_표현식|람다]]**: `register`와 `doLast`의 중괄호가 람다예요. 넘긴 코드가 언제 불리는지는 받는 쪽이 정해요.
- **[[46-06_Gradle_빌드_성능|빌드 성능]]**: 구성 단계의 결과를 통째로 저장하는 것이 구성 캐시예요.
- **[[46-05_멀티_모듈과_컨벤션_플러그인|멀티 모듈]]**: 모듈이 늘면 초기화와 구성이 할 일도 늘어요.
- **[[05-03_빌드와_의존성_기초|최신 확인]]**: 그래프에 든 태스크라도 입력이 그대로면 건너뛰어요. 이때 `UP-TO-DATE`가 찍혀요.

## 8. 실전 판단 기준과 대안

![[46-01_where-to-write.svg]]

단계마다 쓰는 명령도 알아 두면 편해요.

| 궁금한 것 | 명령 |
|---|---|
| 어떤 모듈이 있나 | `gradlew projects` |
| 어떤 태스크가 있나 | `gradlew :app:tasks` |
| 무엇이 실행될까 | `gradlew :app:jar --dry-run` |
| 왜 이 태스크가 끼었나 | `gradlew :app:jar --task-graph` |

지우기나 복사처럼 흔한 일은 직접 짜지 않아요. Gradle이 준 태스크 타입을 쓰면 단계를 헷갈릴 일이 없어요.

**코드: `Delete` 타입은 적어 둔 폴더를 실행 단계에서 지워요.**

```kotlin fragment
tasks.register<Delete>("wipe") { delete("out") }
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "빌드 파일에 적은 태스크는 다 실행된다."** 적어 둔 것은 메뉴판일 뿐이에요. 시킨 것과 그것이 기대는 것만 실행돼요.

**오해 2 — "`:app:pack`만 시켰으니 다른 모듈과는 관계없다."** 필요한 태스크는 따로 고르지만 빌드 파일은 다 읽어요. 다른 모듈의 빌드 파일에 오타가 있어도 내 명령이 멈춰요.

> [!warning] ⚠️ 함정: 태스크 블록에 바로 적은 일은 시키지 않아도 일어나요
> 1절의 `wipe`는 `delete`를 블록 바로 아래에 적었어요. `gradlew tasks`는 목록에 설명을 붙이려고 블록을 다 열어 봐요. 그때 폴더가 지워졌어요.

![[46-01_wipe.svg]]

오래 숨어 있다가 엉뚱한 명령에서 터지는 버그예요. `doLast { }`로 감싸거나 `Delete` 타입으로 바꾸면 `gradlew tasks`를 쳐도 폴더가 그대로 남아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 구성 단계에서 파일을 읽거나 서버를 부르지 않아요. `gradlew help`처럼 아무 관계 없는 명령까지 느려져요.
- **안전성**: 바깥을 바꾸는 코드는 실행 단계에만 둬요. 지우기, 쓰기, 올리기가 그래요.
- **유지보수**: `dependsOn`보다 입력과 출력을 이어요. 파일이 바뀌었는지까지 Gradle이 챙겨 줘요.

## 11. 확인 문제

1. 다음 빌드 파일에서 `gradlew :app:report`를 치면 무엇이 찍힐까요? 4절의 파일을 보고 답해요.
2. `tasks.register("hello") { println("안녕") }`을 적고 `gradlew hello`를 쳤어요. "안녕"은 어느 단계에서 찍힐까요?
3. 모듈이 50개인 프로젝트에서 `gradlew :app:jar`가 시작하기까지 오래 걸려요. 어느 단계를 의심할까요?
4. `gradlew test`를 쳤더니 적은 적 없는 `compileKotlin`이 먼저 실행됐어요. 누가 이었을까요?

> [!example]- 🧩 정답과 해설
> 1. `① 초기화`, `② 구성: app`, `② 구성: calendar`, `② 구성: app의 report를 준비`, `③ 실행: 보고서 쓰기`예요. compile은 이어져 있지 않아서 준비도 하지 않아요.
> 2. 구성 단계예요. `doLast`로 감싸지 않아서 태스크를 설명하는 동안 찍혀요. 실행 단계에서는 할 일이 없는 태스크예요.
> 3. 구성 단계예요. app만 시켜도 50개의 빌드 파일을 다 실행하니까요. 구성 캐시를 켜면 두 번째부터 건너뛰어요.
> 4. 코틀린 플러그인이에요. 테스트에는 컴파일된 클래스가 필요하다는 관계를 플러그인이 미리 이어 뒀어요.

## 12. 핵심 정리

Gradle은 초기화에서 모듈을 세고, 구성에서 빌드 파일을 다 실행해 태스크 그래프를 만들고, 실행에서 필요한 태스크만 차례로 해요. 태스크 블록은 구성에서, `doLast`는 실행에서 움직여요. 그러니 진짜 일은 `doLast`나 이미 있는 태스크 타입에 맡겨요. 무엇이 실행될지 궁금하면 `--dry-run`과 `--task-graph`로 먼저 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[46-02_Gradle_Kotlin_DSL]] — 빌드 파일의 문법
- [[46-05_멀티_모듈과_컨벤션_플러그인]] — 모듈이 여럿일 때
- [[46-06_Gradle_빌드_성능]] — 단계마다 시간 줄이기
- [[48-02_KSP와_프로세서_작성]] — 컴파일 앞에 끼어드는 태스크
