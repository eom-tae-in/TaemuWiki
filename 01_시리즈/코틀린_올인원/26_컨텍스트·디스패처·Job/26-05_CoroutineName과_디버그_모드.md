---
id: "26-05"
title: CoroutineName과 디버그 모드
part: "[[26-00_컨텍스트·디스패처·Job_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm]
stability: stable
prereq:
  - "[[26-01_코루틴_컨텍스트]]"
related:
  - "[[26-06_스레드_로컬과_MDC_전달]]"
  - "[[33-04_코루틴_디버깅]]"
  - "[[05-04_오류_메시지와_API_문서_읽기]]"
aliases: [CoroutineName, 코루틴 이름, coroutine name, 코루틴 디버그 모드, coroutine debug mode, kotlinx.coroutines.debug]
examples:
  - _examples/concurrency/src/jvmMain/kotlin/conc/context/DebugNames.kt
sources:
  - kotlin-docs:coroutine-context-and-dispatchers
  - coroutines-api:CoroutineName
  - coroutines-api:DEBUG_PROPERTY_NAME
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 26-05. CoroutineName과 디버그 모드 — 로그에서 누가 말했는지 알아보기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 컨텍스트의 `Job`과 디스패처 칸을 봤어요.
> **이 노트**는 남은 칸 가운데 이름을 다뤄요. 이름을 붙이면 어디에 보이는지, 디버그 모드는 무엇을 더 보여 주는지예요.
> **다음**은 이름보다 많은 것을 로그에 싣는 [[26-06_스레드_로컬과_MDC_전달|스레드 로컬과 MDC]]예요.
>
> 이 노트의 목표
> 1. 코루틴에 이름을 붙이고 로그에서 찾을 수 있어요.
> 2. 디버그 모드를 켜고, 스레드 이름에 붙은 `@이름#번호`를 읽을 수 있어요.
> 3. 이름을 프로그램의 동작에 쓰면 안 되는 까닭을 말할 수 있어요.
>
> 읽는 시간 약 10분 · 회독 레벨 2

## 1. 왜 필요할까

서버 로그에 이런 줄이 섞여 있어요.

```text fragment
[DefaultDispatcher-worker-3] 재고 확인 실패
[DefaultDispatcher-worker-1] 재고 확인
[DefaultDispatcher-worker-3] 결제 시작
```

첫 줄과 셋째 줄은 같은 주문일까요? 스레드로 일하던 시절에는 스레드 이름이 단서였어요. 코루틴은 한 스레드를 여럿이 번갈아 쓰고, 한 코루틴이 여러 스레드를 옮겨 다녀요. 스레드 이름은 더 이상 "누구"를 말해 주지 않아요.

## 2. 직관

회의실 이름표와 사람 이름표의 차이예요. 스레드 이름은 회의실 번호예요. "3번 방에서 누가 말했다"로는 누군지 몰라요. 사람이 이름표를 달고 다녀야 어느 방에 있든 알아봐요.

## 3. 정확한 정의

**`CoroutineName`** 은 코루틴에 사람이 읽을 이름을 붙이는 컨텍스트 요소예요. **디버그 모드**는 `kotlinx.coroutines`가 코루틴마다 번호를 매기고, 코루틴이 도는 동안 스레드 이름 뒤에 `@이름#번호`를 붙이는 기능이에요.

| `kotlinx.coroutines.debug` 값 | 뜻 |
|---|---|
| `auto` (기본) | JVM을 `-ea`로 띄우면 켜져요 |
| `on` 또는 빈 값 | 켜요 |
| `off` | 꺼요 |

> [!quote] 📜 명세 — [디버깅 프로퍼티 API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-d-e-b-u-g_-p-r-o-p-e-r-t-y_-n-a-m-e.html)
> 디버그 모드에서는 코루틴마다 차례로 늘어나는 고유 번호가 붙고, 코루틴을 실행하는 스레드의 이름에 그 코루틴의 이름과 번호가 들어가요. 이름을 주지 않으면 "coroutine"이 쓰여요.

`-ea`는 자바의 단언(assertion)을 켜는 옵션이에요. 테스트는 보통 이 옵션으로 돌아서, 테스트 로그에는 손대지 않아도 번호가 보여요.

> [!tip] 🧩 비유가 깨지는 지점
> 사람 이름표는 한 사람에게 하나예요. 코루틴 이름은 **자식이 물려받아요**. 이름만으로는 같은 코루틴인지 확신할 수 없고, 구분은 `#번호`가 해요.

## 4. 가장 작은 예제

```kotlin title="DebugNames.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/context/DebugNames.kt#names"
fun namedWork(): List<String> {
    val log = mutableListOf<String>()
    fun say(message: String) { log += "[${Thread.currentThread().name}] $message" }

    runBlocking(CoroutineName("가게")) {
        say("문 열기")
        val bread = async(CoroutineName("빵 굽기")) { delay(20); say("빵 나옴"); 3 }
        val coffee = async { delay(10); say("커피 나옴"); 4 }
        say("합계 ${bread.await() * coffee.await()}")
    }
    return log
}
```

디버그 모드를 끄고, 켜고 실행한 결과예요.

```text fragment
끔:  [main] 문 열기               켬:  [main @가게#1] 문 열기
     [main] 커피 나옴                  [main @가게#3] 커피 나옴
     [main] 빵 나옴                    [main @빵 굽기#2] 빵 나옴
     [main] 합계 12                    [main @가게#1] 합계 12
```

## 5. 실행 과정 따라가기

켠 쪽을 한 줄씩 읽어요.

1. `runBlocking`이 첫 코루틴이라 `#1`이에요. 이름은 "가게"예요.
2. `async(CoroutineName("빵 굽기"))`가 `#2`, 이름을 안 준 `async`가 `#3`이에요. 번호는 **만든 순서**예요.
3. 커피가 10ms로 먼저 끝나서 `#3`이 먼저 찍혔어요. 이름은 물려받은 "가게"예요.
4. 합계를 낸 것은 `#1`, 부모예요.

이름이 같은 `가게#1`과 `가게#3`은 다른 코루틴이에요. 커피에도 이름을 붙였다면 번호를 볼 필요가 없었어요.

## 6. 내부에서는

디버그 모드의 코루틴은 스레드에 올라탈 때 스레드 이름을 바꾸고, 내려올 때 되돌려요. 코루틴이 도는 동안에만 이름이 붙어 있어요. 이렇게 "올라탈 때 무엇을 심고 내려올 때 거두는" 방식이 [[26-06_스레드_로컬과_MDC_전달|다음 노트]]의 주제예요.

> [!note] 🖥️ JVM에서는 — [코루틴 디버깅 문서](https://kotlinlang.org/docs/coroutine-context-and-dispatchers.html#debugging-coroutines-and-threads)
> 스레드 이름에 붙이는 기능은 JVM의 것이에요. IntelliJ IDEA의 디버그 창에는 Coroutines 탭이 있어서, 중단점에서 멈췄을 때 코루틴마다의 상태와 변수, 어디서 만들어졌는지까지 보여 줘요. 쓰는 법은 [[33-04_코루틴_디버깅|33-04]]에서 다뤄요.

이름은 `Job`을 글자로 찍을 때도 나와요. 디버그 모드에서 `"주문 7#2":StandaloneCoroutine{Active}` 같은 모양이에요. 이름과 번호, 종류, 상태가 한 줄에 있어서 급할 때 쓸모 있어요.

## 7. 다른 개념과의 관계

- [[26-01_코루틴_컨텍스트]] — 이름은 컨텍스트의 한 칸이라 `currentCoroutineContext()[CoroutineName]`으로 꺼낼 수 있어요. 디버그 모드가 꺼져 있어도 꺼내져요.
- [[26-06_스레드_로컬과_MDC_전달]] — 운영 로그에 요청 번호를 싣는 정식 방법.
- [[33-04_코루틴_디버깅]] — 멈춘 코루틴 찾기, 스택 복구.

## 8. 실전 판단 기준과 대안

| 보고 싶은 것 | 쓰는 것 |
|---|---|
| 개발하면서 누가 누군지 | 이름 + 디버그 모드 |
| 운영 로그에서 요청 하나를 따라가기 | MDC의 요청 번호 |
| 멈춘 프로그램에서 코루틴 목록 | IDE의 Coroutines 탭, 디버그 프로브 |

이름은 **오래 도는 것**과 **여럿이 나란히 도는 것**에 붙여요. `launch(CoroutineName("재고 새로고침"))`처럼 하는 일을 적어요. 금방 끝나는 자식마다 붙이면 코드만 길어져요.

## 9. 흔한 오해와 실패 사례

- **"이름을 붙였는데 로그에 안 보인다."** 디버그 모드가 꺼져 있거나, 로그 형식에 스레드 이름이 없는 거예요. 둘 다 확인해요.
- **"번호로 코루틴을 식별해 저장하자."** 번호는 실행마다 달라지고 디버그 모드를 끄면 없어요.

> [!warning] ⚠️ 함정
> **이름에 따라 다르게 동작하는 코드.** `if (name == "관리자") …`처럼 쓰면, 누가 로그를 읽기 좋게 이름을 고친 날 기능이 망가져요. 이름은 사람이 읽는 꼬리표예요. 동작에 필요한 값은 매개변수로 받아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 디버그 모드는 코루틴이 올라타고 내려올 때마다 스레드 이름을 바꿔요. 코루틴이 아주 많은 운영 서버에서는 켜기 전에 재 봐요. `-ea` 없이 띄운 서버에서는 기본으로 꺼져 있어요.
- **안전성**: 이름에 전화번호나 이메일을 넣지 않아요. 로그와 오류 보고에 그대로 남아요.
- **유지보수**: 이름을 영역별로 맞춰 두면(`동기화/사진`, `동기화/연락처`) 로그를 걸러 보기 쉬워요.

## 11. 확인 문제

1. 테스트에서는 `Test worker @coroutine#4`처럼 보이는데 운영 서버에서는 스레드 이름만 나와요. 왜일까요?
2. `[main @주문#5]`와 `[main @주문#8]`은 같은 코루틴인가요? 이름이 왜 같을까요?
3. 위의 예제에서 `coffee`에도 이름을 붙이려면 어디를 고치나요?

> [!example]- 🧩 정답과 해설
> 1. 기본값 `auto`는 `-ea`일 때만 켜져요. 테스트는 `-ea`로 돌고 운영 서버는 보통 아니에요. 필요하면 `-Dkotlinx.coroutines.debug`로 켜요.
> 2. 번호가 다르니 다른 코루틴이에요. 자식이 부모의 이름을 물려받았거나, 같은 이름으로 여러 번 시작했어요.
> 3. `async(CoroutineName("커피 내리기")) { … }`로 바꿔요.

## 12. 핵심 정리

스레드 이름으로는 어느 코루틴인지 알 수 없어요. `CoroutineName`으로 이름을 붙이고, 디버그 모드를 켜면 스레드 이름 뒤에 `@이름#번호`가 붙어요. 이름은 자식이 물려받고, 번호가 코루틴을 구분해요. JVM을 `-ea`로 띄우면 저절로 켜져요. 이름은 사람을 위한 것이니 동작에 쓰지 않아요.

## 이 개념이 쓰이는 코틀린 노트

- [[26-06_스레드_로컬과_MDC_전달]]
- [[33-04_코루틴_디버깅]]
