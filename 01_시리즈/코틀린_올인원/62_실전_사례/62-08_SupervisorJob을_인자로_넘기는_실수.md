---
id: "62-08"
title: SupervisorJob을 인자로 넘기는 실수
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[27-05_SupervisorJob과_supervisorScope]]"
  - "[[26-04_Job_계층과_취소_전파]]"
related:
  - "[[25-04_구조화된_동시성]]"
  - "[[34-04_코루틴_안티패턴]]"
aliases: [launch(SupervisorJob()), withContext(SupervisorJob()), 로그아웃해도 멈추지 않는 코루틴, 끊어진 Job 계층]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cases/MisplacedSupervisor.kt
  - _examples/concurrency/src/commonTest/kotlin/conc/cases/CasesTest.kt
sources:
  - coroutines-api:launch
  - coroutines-api:SupervisorJob
  - coroutines-api:supervisorScope
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 62-08. SupervisorJob을 인자로 넘기는 실수 — 로그아웃했는데 사진이 계속 올라가요

> **한 줄 요약**: `launch(SupervisorJob())`은 안의 자식들을 감독하지 않고 **바깥 스코프와의 끈만 끊으니**, 감독이 필요하면 안쪽을 `supervisorScope { }`로 감싸요.

![[62-08_two-trees.svg]]

- 빌더에 넘긴 `Job`은 새 코루틴의 **부모**가 돼요. 원래 부모는 버려져요.
- 감독은 바로 아래 한 층에만 미쳐요. 손자에게는 안 가요.
- 컴파일러의 경고는 `+`로 다른 것을 더하는 순간 사라져요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[27-05_SupervisorJob과_supervisorScope|감독하는 Job]]과 [[26-04_Job_계층과_취소_전파|Job의 나무]]를 배웠어요.
> **이 노트**는 감독을 엉뚱한 자리에 둔 코드가 일으킨 두 사고를 나무를 그려서 찾아요.
> **다음** 사례는 자바와 만나는 곳의 [[62-10_플랫폼_타입으로_인한_NPE|NPE]]예요.
>
> 이 노트의 목표
> 1. 인자로 넘긴 `Job`이 나무를 어떻게 바꾸는지 그릴 수 있어요.
> 2. 끊어진 코루틴을 자식의 수로 찾아낼 수 있어요.
> 3. 감독을 두는 자리를 바르게 고를 수 있어요.
>
> 읽는 시간 약 11분 · 회독 레벨 2

## 1. 증상

사진첩 앱이에요. 여러 장을 한꺼번에 올려요. 한 장이 실패해도 나머지는 계속하라는 요구를 받고 고쳤어요. 배포한 뒤 신고가 둘 왔어요.

- 깨진 사진이 한 장 섞이면 **전부** 멈춰요. 고치기 전과 똑같아요.
- 로그아웃하고 다른 계정으로 들어갔는데, 앞 사람의 사진이 계속 올라가요. 이쪽은 개인 정보 사고예요.

## 2. 재현

**코드: 감독을 붙였으니 괜찮아 보여요**

```kotlin title="MisplacedSupervisor.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/MisplacedSupervisor.kt#misplaced"
fun CoroutineScope.uploadAll(album: Album, photos: List<String>): Job =
    launch(SupervisorJob() + album.handler) {   // 한 장이 실패해도 나머지는 계속하려고
        for (photo in photos) launch { album.upload(photo) }
    }
```

"바다, 고양이, 노을"을 올려요. "고양이" 파일은 깨져 있어요. 바다와 노을은 200ms, 고양이의 실패는 100ms 만에 나와요.

**결과: 올라간 사진이 하나도 없어요**

```text fragment
올라간 사진: []
오류: [고양이 파일이 깨졌어요]
```

멀쩡한 사진 둘을 올리다가 100ms 만에 로그아웃해 봐요. 계정의 스코프를 취소했는데 `[바다, 노을]`이 다 올라가요.

## 3. 원인 찾기

나무를 그려 봐요. 스코프에 달린 코루틴이 몇 개인지 세면 돼요.

**코드: 아래로 내려가며 자식을 세요**

```kotlin title="MisplacedSupervisor.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/MisplacedSupervisor.kt#tree"
/** 스코프의 나무에 달린 코루틴이 모두 몇 개인지 */
fun Job.descendants(): Int = children.sumOf { 1 + it.descendants() }
```

사진 두 장을 올리는 중인데 계정 스코프에 달린 것은 **0개**예요. 취소가 닿을 곳이 없었어요. 로그아웃이 안 먹은 까닭이에요.

남은 하나는 나무의 다른 쪽을 보면 보여요.

![[62-08_who-is-supervised.svg]]

`SupervisorJob()`의 자식은 `launch`가 만든 묶음 하나예요. 사진 코루틴들의 부모는 그 묶음이고, 묶음은 보통 `Job`이에요. 보통 `Job`은 자식 하나가 실패하면 나머지를 취소해요.

> [!quote] 📜 명세 — [`launch` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/launch.html)
> 새 코루틴의 부모는 컨텍스트의 `Job`이에요. 인자로 `Job`을 넘기면 스코프에서 물려받은 것 대신 그것이 부모가 돼요. 이러면 구조화된 동시성이 깨져서 1.11.0부터 폐기 예정으로 표시해요.

## 4. 고치기

**코드: 스코프의 자식으로 두고, 안쪽만 감독해요**

```kotlin title="MisplacedSupervisor.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/MisplacedSupervisor.kt#fixed"
fun CoroutineScope.uploadAllSupervised(album: Album, photos: List<String>): Job =
    launch(album.handler) {
        supervisorScope {
            for (photo in photos) launch { album.upload(photo) }
        }
    }
```

**결과: 깨진 사진만 빠지고, 로그아웃하면 멈춰요**

```text fragment
올라간 사진: [바다, 노을]
오류: [고양이 파일이 깨졌어요]
로그아웃한 뒤 올라간 사진: []
```

계정 스코프에 달린 코루틴은 이제 4개예요. `launch` 하나, `supervisorScope` 하나, 사진 둘이에요.

> [!warning] ⚠️ 함정: `SupervisorJob()`이 맞는 자리는 따로 있어요
> 오래 사는 스코프를 **만들 때**예요. `CoroutineScope(SupervisorJob() + Dispatchers.Default)`에서는 스코프에 직접 띄운 코루틴들이 감독의 바로 아래에 와요. 그 스코프가 다른 스코프에 딸린다면 `SupervisorJob(parentJob)`으로 부모를 알려 줘요. 빠뜨리면 또 끊어져요.

## 5. 다시 생기지 않게

![[62-08_who-warns.svg]]

`launch(SupervisorJob())`만 쓰면 컴파일러가 "구조화된 동시성이 깨진다"고 알려 줘요. 이번 코드에는 처리기가 더해져서 경고가 없었어요. 두 번째와 세 번째 모양은 사람이 봐야 해요.

- **리뷰**: 빌더의 괄호 안에 `Job`이 보이면 멈춰요. `launch(…Job…)`, `async(…Job…)`, `withContext(…Job…)`를 저장소에서 찾아봐요.
- **테스트**: 시작한 다음 스코프를 취소하고, 뒤에 남은 일이 없는지 봐요. 실패 하나를 섞는 테스트와 짝으로 둬요.
- **설계**: "실패해도 계속"이라는 말을 들으면 먼저 자식 안에서 `try`로 다룰 수 있는지 봐요. 그러면 감독이 필요 없어요.

## 6. 확인 문제

1. `withContext(SupervisorJob()) { launch { a() }; launch { b() } }`에서 `a()`가 실패하면 `b()`는 어떻게 될까요? 바깥을 취소하면요?
2. `viewModelScope.launch(NonCancellable) { save() }`를 봤어요. 이 노트의 사고와 무엇이 같을까요?
3. 고친 코드에서 `supervisorScope`를 빼고 `scope`를 `CoroutineScope(SupervisorJob())`으로 만들면 사진들이 감독받을까요?

> [!example]- 🧩 정답과 해설
> 1. `b()`도 취소돼요. 두 `launch`의 부모는 `withContext`가 만든 보통 코루틴이에요. 바깥을 취소해도 이 블록에는 닿지 않아요. 두 사고가 그대로 되풀이돼요.
> 2. `NonCancellable`도 `Job`이에요. 부모가 바뀌어 화면을 닫아도 안 멈추고, 화면은 이 일이 끝나기를 기다리지도 않아요. 1.11.0부터 이것도 경고가 나와요. 오래 살아야 할 일은 앱의 스코프에 맡겨요.
> 3. 아니요. 스코프에 직접 띄운 `launch` 하나가 감독받을 뿐이에요. 사진들은 그 `launch`의 자식이라 한 장이 실패하면 함께 멈춰요. 사진마다 `scope.launch`로 직접 띄우면 감독받아요.

## 7. 핵심 정리

코루틴 빌더에 `Job`을 넘기면 그것이 새 부모가 되고 원래 스코프와는 끊어져요. 그래서 바깥의 취소가 닿지 않고, 안의 자식들은 여전히 서로를 멈춰요. 안쪽을 감독하려면 `supervisorScope`로 감싸요. 스코프의 자식 수를 세면 끊어졌는지 바로 보여요. 다른 것과 더해 넘기면 컴파일러도 못 알아채니 리뷰에서 찾아요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-05_SupervisorJob과_supervisorScope]] — 감독의 규칙
- [[26-04_Job_계층과_취소_전파]] — 나무와 취소의 방향
- [[25-04_구조화된_동시성]] — 끈을 끊지 않는 까닭
- [[34-04_코루틴_안티패턴]] — 같은 모양의 다른 실수
