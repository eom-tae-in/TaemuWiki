---
id: "27-06"
title: CoroutineExceptionHandler 동작 조건
part: "[[27-00_취소와_예외_지도]]"
type: concept
level: 3
scope: platform
platforms: [common, jvm, js, native]
stability: stable
prereq:
  - "[[27-04_코루틴_예외_전파]]"
  - "[[27-05_SupervisorJob과_supervisorScope]]"
related:
  - "[[26-01_코루틴_컨텍스트]]"
  - "[[33-04_코루틴_디버깅]]"
aliases: [CoroutineExceptionHandler, 코루틴 예외 처리기, coroutine exception handler, 처리되지 않은 예외, uncaught exception]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt
sources:
  - coroutines-api:CoroutineExceptionHandler
  - kotlin-docs:coroutines-exception-handling
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 27-06. CoroutineExceptionHandler 동작 조건 — 갈 곳 없는 예외의 마지막 정거장

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 감독하는 스코프의 `launch` 자식이 실패하면 예외가 처리기로 간다고 했어요.
> **이 노트**는 그 처리기를 다뤄요. 언제 불리고 언제 안 불리는지, 불렸을 때 무엇을 할 수 있는지, 없으면 어떻게 되는지예요.
> **다음**은 지금까지의 함정을 모아 고르는 법을 정리하는 [[27-07_코루틴_취소의_함정|코루틴 취소의 함정]]이에요.
>
> 이 노트의 목표
> 1. 코드를 보고 처리기가 불릴지 말할 수 있어요.
> 2. 처리기와 `try/catch`의 몫을 가를 수 있어요.
> 3. 처리기가 없을 때 플랫폼마다 무슨 일이 생기는지 알아요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

`CoroutineExceptionHandler`를 달았는데 불리지 않아요. 자식에 달고, `async`에 달고, `runBlocking` 안에 달아 봐도 조용해요. 그러다 어떤 곳에서는 잘 불려요. 규칙이 없는 것 같아요.

규칙은 한 문장이에요. **갈 길이 없는 예외만 처리기로 가요.** 27-04의 세 길 중 하나라도 있으면 처리기는 나서지 않아요.

## 2. 직관

우체국의 **반송 우편함**이에요. 받을 사람이 있는 편지는 그 사람에게 가요. 반송함에 넣어 달라고 겉에 적어도, 받을 주소가 있으면 주소로 가요. 주소도 보낸 사람도 없는 편지만 반송함에 들어와요.

반송함을 여는 직원은 편지를 읽고 기록할 수는 있어요. 이미 끝난 배달을 되돌리지는 못해요.

## 3. 정확한 정의

**`CoroutineExceptionHandler`** 는 전해질 길이 없는 예외를 받는 컨텍스트 요소예요. 다음이 **모두** 맞아야 불려요.

| 조건 | 아니면 |
|---|---|
| `launch`로 시작했어요 | `async`는 `Deferred`가 예외를 들고 있어요 |
| 부모가 자식의 실패를 받지 않아요 (뿌리이거나 `SupervisorJob` 아래) | 부모에게 가요 |
| `CancellationException`이 아니에요 | 무시돼요 |
| 처리기가 **그 코루틴**의 컨텍스트에 있어요 | 플랫폼의 마지막 장치로 가요 |

> [!quote] 📜 명세 — [`CoroutineExceptionHandler` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-coroutine-exception-handler/)
> 예외가 부른 쪽에 다시 던져지거나, 부모에게 전해지거나, 결과를 묻는 `await`로 전해질 수 있으면 길이 있는 거예요. 처리기는 길이 없는 예외에만 쓰이고, 코루틴이 끝난 **뒤에** 불려서 되살릴 수 없어요. 평소의 오류 처리를 대신하는 도구가 아니에요.

> [!tip] 🧩 비유가 깨지는 지점
> 반송함은 우체국에 하나예요. 처리기는 컨텍스트에 실려 **자식에게 물려져요**. 뿌리 스코프에 하나 달면 그 아래의 "바로 아래 `launch`"들이 모두 같은 처리기를 써요.

## 4. 가장 작은 예제

처리기를 단 스코프를 만들고, 무엇을 받았는지 보는 도구예요.

```kotlin title="Handlers.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt#probe"
/** 처리기를 단 스코프에서 start를 실행하고, 처리기가 받은 것을 돌려줘요 */
suspend fun handled(job: Job = SupervisorJob(), start: CoroutineScope.() -> Unit): List<String> {
    val received = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> received += error.message.orEmpty() }
    val scope = CoroutineScope(currentCoroutineContext() + job + handler)
    scope.start()
    delay(1_000)
    job.cancel()
    return received
}
```

네 가지를 넣어 봐요.

```kotlin title="Handlers.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt#cases"
suspend fun handlerCases(): Map<String, List<String>> = mapOf(
    "스코프에서 바로 launch" to handled { launch { error("고장") } },
    "launch 안의 launch" to handled { launch { launch { error("고장") } } },
    "async" to handled { async { error("고장") } },
    "취소 예외" to handled { launch { throw CancellationException("그만") } },
)
```

```text fragment
스코프에서 바로 launch → [고장]
launch 안의 launch     → [고장]
async                  → []
취소 예외              → []
```

## 5. 실행 과정 따라가기

둘째가 불린 까닭을 따라가요. 예외는 안쪽 `launch`에서 났어요.

1. 안쪽 `launch`가 실패해요. 부모가 있으니 부모로 가요. **처리기를 보지 않아요.**
2. 바깥 `launch`가 그 예외로 실패해요. 부모는 `SupervisorJob`이라 받지 않아요.
3. 이제 길이 없어요. **바깥 `launch`의** 컨텍스트에서 처리기를 찾아 불러요.

그래서 안쪽에 단 처리기는 쓸모가 없어요.

```kotlin title="Handlers.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt#child-handler"
suspend fun handlerOnChild(): List<String> {
    val ignored = mutableListOf<String>()
    val childHandler = CoroutineExceptionHandler { _, error -> ignored += error.message.orEmpty() }
    val received = handled { launch { launch(childHandler) { error("고장") } } }
    return listOf("자식의 처리기 $ignored", "뿌리의 처리기 $received")
}
```

`[자식의 처리기 [], 뿌리의 처리기 [고장]]`이에요. 처리기는 **나무의 맨 위 `launch`** 에 닿는 곳에 달아요. 보통은 스코프예요.

## 6. 내부에서는

처리기는 모두 끝난 **뒤에** 불려요.

```kotlin title="Handlers.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt#after-cleanup"
suspend fun handlerRunsLast(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    CoroutineScope(currentCoroutineContext() + SupervisorJob()).launch(handler) {
        launch {
            try { delay(1_000) } finally {
                withContext(NonCancellable) { delay(100); log += "형제 정리 끝" }
            }
        }
        launch { delay(10); log += "고장"; error("고장") }
    }.join()
    return log
}
```

```text fragment
[고장, 형제 정리 끝, 처리기: 고장]
```

형제가 정리하는 100ms를 기다린 다음에야 불렸어요. 그러니 처리기에서 할 수 있는 것은 기록하고 알리는 일이에요. 다시 시도하거나 기본값을 주는 일은 이미 늦었어요.

**처리기를 달아도 실패는 실패예요.** 스코프의 뿌리가 보통 `Job`이라면 처리기가 불리지만 스코프도 함께 죽어요.

```kotlin title="Handlers.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Handlers.kt#plain-job"
suspend fun plainJobDies(): List<Boolean> {
    val job = Job()
    val received = handled(job) { launch { error("고장") } }
    return listOf(received == listOf("고장"), job.isCancelled)
}
```

둘 다 `true`예요. 처리기가 받았고, `Job`은 취소됐어요. 이때 처리기가 불린 것은 `Job()`이 예외를 스스로 처리하지 못해 길이 없었기 때문이에요. 오래 쓸 스코프에는 `SupervisorJob()`과 처리기를 **함께** 달아요.

## 7. 다른 개념과의 관계

**처리기가 없으면** 플랫폼의 마지막 장치로 가요.

| 플랫폼 | 일어나는 일 |
|---|---|
| JVM | 스레드의 `uncaughtExceptionHandler`가 불려요. 기본은 스택 트레이스 출력이에요 |
| 안드로이드 | 같은 장치지만 앱이 꺼져요 |
| Native | 프로그램 전체가 멈춰요 |
| JS, Wasm(브라우저) | 자바스크립트 런타임의 전역 오류로 보고돼요 |

같은 공통 코드가 JVM 서버에서는 로그 한 줄이고 iOS 앱에서는 강제 종료예요. 공통 모듈의 스코프에 처리기를 빠뜨리지 않아야 하는 까닭이에요.

- [[26-01_코루틴_컨텍스트]] — 처리기도 컨텍스트의 한 칸이에요.
- [[33-04_코루틴_디버깅]] — 처리기에 도착한 예외의 출발점 찾기.

## 8. 실전 판단 기준과 대안

| 하고 싶은 것 | 쓰는 것 |
|---|---|
| 다시 시도, 기본값, 오류 화면 | 코루틴 안의 `try/catch` |
| 놓친 예외를 기록하고 "문제가 생겼어요" 알리기 | 스코프의 처리기 |
| 결과나 실패를 받아서 정하기 | `async`와 `await` |

처리기는 **안전망**이에요. 안전망에 자주 떨어진다면 그 위에 난간(`try/catch`)이 필요하다는 뜻이에요.

```kotlin fragment
val handler = CoroutineExceptionHandler { _, error -> logger.error("놓친 예외", error) }
val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)
```

## 9. 흔한 오해와 실패 사례

- **"`runBlocking`이나 `coroutineScope` 안의 `launch(handler)`가 예외를 막아 준다."** 부모가 받으니 처리기는 쓰이지 않고, 부모는 실패해요.
- **"처리기가 받았으니 형제는 무사하다."** 형제를 지키는 것은 `SupervisorJob`이에요. 처리기는 알림만 해요.

> [!warning] ⚠️ 함정
> **`async`에 처리기 달기.** 불리지 않아요([명세](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-coroutine-exception-handler/)). 뿌리에서 `async`를 시작하고 `await`를 잊으면 실패가 흔적 없이 사라져요. 결과가 필요 없는 일은 `launch`로 시작해요. 그래야 안전망에라도 걸려요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 처리기는 컨텍스트의 요소 하나라 평소에는 비용이 없어요.
- **안전성**: 처리기는 여러 스레드에서 불릴 수 있어요. 화면을 고치려면 화면 스레드로 옮겨요. 처리기 안에서 예외를 던지지 않아요.
- **유지보수**: 처리기를 스코프마다 새로 쓰지 말고 하나를 만들어 주입해요. 기록하는 형식이 하나로 모여요.

## 11. 확인 문제

1. `supervisorScope { launch(handler) { error("가") } }`와 `coroutineScope { launch(handler) { error("가") } }`에서 처리기가 불리는 쪽은?
2. 화면 스코프에 처리기를 달았어요. 저장이 실패하면 "다시 시도" 단추를 보여 주고 싶어요. 처리기에서 할까요?
3. `scope.async { upload() }`를 부르고 결과를 쓰지 않아요. 무엇이 문제이고 어떻게 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. 앞의 것이에요. `coroutineScope`는 자식의 실패를 받아 부른 줄에서 던져요. 길이 있으니 처리기는 안 불려요.
> 2. 저장하는 코루틴 안의 `try/catch`에서 해요. 처리기는 어떤 일이 실패했는지, 무엇을 다시 해야 하는지 몰라요.
> 3. 실패해도 아무도 몰라요. `launch`로 바꾸고 안에서 오류를 처리하거나, `Deferred`를 돌려받아 `await`해요.

## 12. 핵심 정리

처리기는 갈 길이 없는 예외만 받아요. `launch`로 시작했고, 부모가 실패를 받지 않고, 취소가 아닐 때예요. 그래서 스코프의 뿌리에 `SupervisorJob()`과 함께 달아요. 불리는 때는 코루틴이 다 끝난 뒤라 기록과 알림만 할 수 있어요. 되살리는 처리는 코루틴 안의 `try/catch`가 해요. 처리기가 없으면 플랫폼에 따라 로그 한 줄이거나 강제 종료예요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-07_코루틴_취소의_함정]]
- [[33-04_코루틴_디버깅]]
