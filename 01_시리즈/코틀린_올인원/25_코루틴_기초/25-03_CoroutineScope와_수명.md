---
id: "25-03"
title: CoroutineScope와 수명
part: "[[25-00_코루틴_기초_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[25-02_코루틴_빌더]]"
  - "[[16-05_수신_객체_지정_람다]]"
related:
  - "[[25-04_구조화된_동시성]]"
  - "[[26-01_코루틴_컨텍스트]]"
  - "[[27-05_SupervisorJob과_supervisorScope]]"
  - "[[62-05_GlobalScope로_인한_코루틴_누수]]"
aliases: [코루틴 스코프, CoroutineScope, coroutine scope, GlobalScope, MainScope, 코루틴 누수, coroutine leak]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt
sources:
  - kotlin-docs:coroutines-basics#coroutine-scope-and-structured-concurrency
  - coroutines-api:CoroutineScope
  - coroutines-api:GlobalScope
  - coroutines-api:MainScope
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 25-03. CoroutineScope와 수명 — 이 코루틴은 누가 끝내나요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[25-02_코루틴_빌더|`launch`와 `async`]]는 스코프가 있어야 부를 수 있었어요.
> **이 노트**는 스코프가 무엇을 하는 물건인지, 어디서 얻고 언제 닫는지를 다뤄요. 핵심 질문은 하나예요. "이 코루틴은 누가 끝내나요?"
> **다음**은 스코프 안에서 코루틴들이 맺는 관계인 [[25-04_구조화된_동시성|구조화된 동시성]]이에요.
>
> 이 노트의 목표
> 1. 스코프를 "코루틴의 수명을 쥔 주인"으로 설명할 수 있어요.
> 2. 클래스에 스코프를 두고 닫는 코드를 쓸 수 있어요.
> 3. `suspend fun`과 `CoroutineScope`의 확장 함수 중 무엇으로 쓸지 고를 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 1

## 1. 왜 필요할까

시계 화면을 만들었어요. 화면이 열리면 1초마다 시각을 고치는 코루틴을 시작해요. 사용자가 화면을 닫았어요. 코루틴은요?

아무도 멈추지 않으면 계속 돌아요. 보이지도 않는 화면을 1초마다 고치고, 그 화면 객체를 붙들고 있어서 메모리도 안 비워져요. 화면을 열 번 열었다 닫으면 유령이 열이에요. 이것을 **코루틴 누수(coroutine leak)** 라고 해요.

문제는 "멈추는 코드를 깜빡했다"보다 앞에 있어요. **시작할 때 누가 끝낼지 정하지 않은 것**이에요. 코틀린은 그것을 정하지 않으면 시작하지 못하게 했어요. 그 자리가 `CoroutineScope`예요.

## 2. 직관

스코프는 **놀이터의 울타리**예요. 아이(코루틴)는 울타리 안에서만 놀 수 있어요. 놀이터가 문을 닫을 때(취소) 관리인은 안에 누가 있는지 일일이 외우지 않아도 돼요. "이제 닫아요" 한 번이면 모두 나가요.

울타리 없는 공터(`GlobalScope`)에서 놀게 하면 문을 닫을 방법이 없어요. 몇 명이 놀고 있는지도 몰라요.

## 3. 정확한 정의

**코루틴 스코프(CoroutineScope)** 는 코루틴이 실행되는 범위예요. 두 가지를 정해요.

- **수명**: 스코프가 취소되면 안의 코루틴도 취소돼요.
- **실행 조건**: 어느 디스패처에서 돌지, 이름은 무엇인지 같은 것을 안의 코루틴이 물려받아요. 이것은 [[26-01_코루틴_컨텍스트|컨텍스트]]에서 자세히 봐요.

> [!quote] 📜 명세 — [`CoroutineScope` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-coroutine-scope/)
> 스코프는 여러 코루틴의 수명을 한꺼번에 관리하고, 자식 코루틴의 실행 조건을 정해요. 이 인터페이스를 직접 구현하는 것은 권하지 않고, 되도록 `coroutineScope` 같은 함수로 얻으라고 안내해요. 수명이 함수보다 길면 `CoroutineScope(...)`로 만들어 그 수명의 주인이 프로퍼티로 갖고, 끝날 때 `cancel`해요.

스코프를 얻는 길은 넷이에요.

| 길 | 언제 끝나나요 | 쓰는 곳 |
|---|---|---|
| 빌더 블록의 `this` (`launch { … }` 안) | 그 코루틴이 끝날 때 | 자식을 더 시작할 때 |
| `coroutineScope { }` | 블록과 자식이 모두 끝날 때 | 중단 함수 안에서 겹칠 때 |
| 프레임워크가 준 것 (Android의 `viewModelScope` 등) | 화면이나 요청이 끝날 때 | 앱 코드 대부분 |
| `CoroutineScope(...)`로 직접 | **내가 `cancel`할 때** | 수명이 있는 클래스 |

> [!tip] 🧩 비유가 깨지는 지점
> 놀이터 문을 닫아도 코루틴은 바로 사라지지 않아요. "나가 주세요"를 듣고 스스로 나가요. 듣지 않는 코루틴은 남아요([[27-01_협력적_취소|27-01]]).

## 4. 가장 작은 예제

화면이 자기 스코프를 갖고, 닫힐 때 취소해요.

```kotlin title="Scopes.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt#screen"
class ClockScreen(context: CoroutineContext, private val log: MutableList<String>) : AutoCloseable {
    private val scope = CoroutineScope(context + SupervisorJob())

    fun open() {
        scope.launch {
            var seconds = 0
            while (true) {
                delay(1000)
                seconds++
                log += "$seconds 초"
            }
        }
    }

    override fun close() {
        scope.cancel()
        log += "화면 닫힘"
    }
}
```

2.5초 뒤에 닫고 5초를 더 기다렸어요.

```text fragment
[1 초, 2 초, 화면 닫힘]
```

`while (true)`인데도 멈췄어요. `scope.cancel()`이 안의 코루틴을 취소했고, 코루틴은 `delay`에서 그 사실을 알고 끝났어요. 무한 반복을 무서워할 필요가 없는 것은 **끝내는 사람이 정해져 있기 때문**이에요.

`SupervisorJob()`은 자식 하나가 실패해도 스코프는 살려 두라는 뜻이에요. 화면에서 시작한 일 하나가 실패했다고 시계까지 멈추면 곤란하니까요([[27-05_SupervisorJob과_supervisorScope|27-05]]).

## 5. 실행 과정 따라가기

주인 없는 코드와 나란히 봐요.

```kotlin title="Scopes.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt#leaky"
class LeakyClock(private val scope: CoroutineScope, private val log: MutableList<String>) {
    fun open() {
        scope.launch {
            while (true) {
                delay(1000)
                log += "째깍"
            }
        }
    }

    fun close() {
        log += "화면 닫힘"
    }
}
```

1.5초에 닫고 2초를 더 기다린 결과예요.

```text fragment
[째깍, 화면 닫힘, 째깍, 째깍]
```

| 시각 | `ClockScreen` | `LeakyClock` |
|---|---|---|
| 열기 | 자기 스코프에서 시작 | 남의 스코프에서 시작 |
| 닫기 | 스코프를 취소 → 코루틴도 취소 | 로그만 찍음 |
| 그 뒤 | 조용함 | 계속 째깍 |

`LeakyClock`도 받은 스코프의 주인이 제때 취소하면 괜찮아요. 문제는 `LeakyClock.close()`가 **자기가 시작한 일을 끝낼 방법이 없다**는 것이에요.

## 6. 내부에서는

스코프 객체는 생각보다 작아요. 컨텍스트 하나를 들고 있을 뿐이고, 수명은 그 안의 `Job`이 쥐고 있어요. `launch`는 스코프의 `Job`을 부모로 삼아 자식 `Job`을 만들어요. `scope.cancel()`은 그 `Job`을 취소하고, 취소가 자식으로 내려가요.

그래서 `GlobalScope`가 왜 위험한지도 한 줄로 보여요.

```kotlin title="Scopes.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt#global"
@OptIn(DelicateCoroutinesApi::class)
fun globalScopeHasNoJob(): Boolean = GlobalScope.coroutineContext[Job] == null
```

`true`예요. `GlobalScope`에는 `Job`이 **없어요**. [API 문서](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-global-scope/)의 말대로, 그 안에서 시작한 코루틴을 한꺼번에 취소하거나 기다릴 방법이 없어요. 쓰려면 `@OptIn(DelicateCoroutinesApi::class)`로 "알고 쓴다"고 적어야 하는 까닭이에요.

## 7. 다른 개념과의 관계

**`suspend fun`인가요, 스코프의 확장 함수인가요?** 같은 일을 두 모양으로 쓸 수 있어요.

```kotlin title="Scopes.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt#two-shapes"
suspend fun refresh(log: MutableList<String>) {
    delay(100)
    log += "새로 고침 끝"
}

fun CoroutineScope.refreshInBackground(log: MutableList<String>): Job = launch {
    refresh(log)
}
```

```kotlin title="Scopes.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/Scopes.kt#compare-shapes"
suspend fun compareShapes(scope: CoroutineScope): List<String> {
    val log = mutableListOf<String>()
    refresh(log)
    log += "refresh 다음 줄"
    val job = scope.refreshInBackground(log)
    log += "refreshInBackground 다음 줄"
    job.join()
    return log
}
```

```text fragment
[새로 고침 끝, refresh 다음 줄, refreshInBackground 다음 줄, 새로 고침 끝]
```

모양 자체가 약속이에요.

| | `suspend fun f()` | `fun CoroutineScope.f()` |
|---|---|---|
| 돌아왔을 때 | 일이 **끝났어요** | 일이 **시작됐어요** |
| 실패는 | 부른 줄에서 예외로 | 스코프가 받아요 |
| 고를 때 | 기본 | 정말 뒤에서 돌아야 할 때만 |

둘을 섞은 `suspend fun CoroutineScope.f()`는 어느 약속인지 알 수 없으니 쓰지 않아요.

## 8. 실전 판단 기준과 대안

스코프를 직접 만들기 전에 순서대로 물어요.

1. **지금 중단 함수 안인가요?** `coroutineScope { }`로 충분해요. 만들 필요도 닫을 필요도 없어요.
2. **프레임워크가 주는 스코프가 있나요?** 그것을 써요. 닫는 일까지 해 줘요.
3. **둘 다 아니고, 시작과 끝이 있는 클래스인가요?** 그 클래스가 스코프를 갖고, 끝날 때 `cancel`해요. `AutoCloseable`을 구현하면 닫아야 한다는 것이 타입에 드러나요([[19-04_자원_관리와_use|19-04]]).
4. **프로그램이 사는 동안 계속되는 일인가요?** 앱 전체의 스코프를 하나 만들어 **주입**해요. `GlobalScope`를 여기저기서 부르는 것보다 테스트에서 바꾸기도, 끌 때 정리하기도 쉬워요.

> [!note] 🖥️ Android에서는 — [`MainScope` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-main-scope.html)
> 화면 스레드에서 도는 스코프가 필요하면 `MainScope()`가 있어요. `Dispatchers.Main`과 `SupervisorJob`을 담아 줘요. 대신 예외 처리기는 들어 있지 않아서, `launch`한 자식이 실패하면 앱이 꺼질 수 있다고 문서가 경고해요. 화면 모델에는 `viewModelScope`를 먼저 써요([[59-01_안드로이드_앱_모델과_수명_주기|59-01]]).

## 9. 흔한 오해와 실패 사례

- **"취소한 스코프에 다시 `launch`하면 된다."** 안 돼요. 취소된 스코프에서 시작한 코루틴은 본문을 실행하지 않고 끝나요. 예외도 없이 조용해서 찾기 어려워요. 다시 열 수 있는 화면이라면 열 때마다 스코프를 새로 만들어요.
- **"`coroutineScope`와 `CoroutineScope`는 대소문자만 다른 같은 것이다."** 소문자는 기다려 주는 중단 함수, 대문자는 수명을 내가 책임지는 객체예요.

> [!warning] ⚠️ 함정
> `private val scope get() = CoroutineScope(...)`처럼 쓰면 읽을 때마다 **새 스코프**가 나와요. `scope.cancel()`이 방금 만든 빈 스코프를 취소하고, 진짜 코루틴은 계속 돌아요. API 문서의 예제 코드에도 이 실수를 조심하라는 주석이 붙어 있어요. `=`로 한 번만 만들어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 스코프는 싸요. 아껴서 돌려쓰지 말고 수명마다 하나씩 둬요.
- **안전성**: 스코프를 `public`으로 열어 두면 아무나 내 수명 안에 일을 넣거나 취소할 수 있어요. `private`으로 두고 함수로만 시작해요.
- **유지보수**: 디스패처를 생성자에서 받으면(위의 `context`) 테스트에서 가상 시간을 쓸 수 있어요. `ClockScreen`의 5초짜리 시험이 순식간에 끝난 것도 그 덕분이에요([[33-02_테스트_디스패처|33-02]]).

## 11. 확인 문제

1. 결제 요청을 보내는 함수가 `GlobalScope.launch { send() }`로 되어 있어요. 무엇이 문제이고 어떻게 바꿀까요?
2. `ClockScreen`을 닫았다가 다시 `open()`하면 어떻게 될까요?
3. `fun CoroutineScope.loadUser(): User`라는 함수를 봤어요. 어떤 점이 이상한가요?

> [!example]- 🧩 정답과 해설
> 1. 부른 쪽은 끝났는지, 실패했는지 알 수 없고 기다릴 수도 없어요. `suspend fun`으로 바꿔 부른 쪽의 수명 안에서 기다리게 해요. 화면이 닫혀도 꼭 끝나야 한다면 앱 스코프를 주입받아 거기서 시작하고, 그 까닭을 이름에 남겨요.
> 2. `scope`가 이미 취소돼서 아무것도 찍히지 않아요. 예외도 없어요.
> 3. 스코프의 확장은 "시작만 하고 돌아온다"는 약속인데 `User`를 돌려줘요. 기다려서 받는 것이라면 `suspend fun loadUser(): User`여야 해요.

## 12. 핵심 정리

스코프는 코루틴의 수명을 쥔 주인이에요. 시작하려면 스코프가 있어야 하니, 시작할 때 "누가 끝내나요?"에 답하게 돼요. 중단 함수 안에서는 `coroutineScope`, 앱에서는 프레임워크의 스코프, 수명이 있는 클래스에서는 직접 만들어 닫을 때 취소해요. `GlobalScope`에는 `Job`이 없어 끝낼 수 없어요. `suspend fun`은 끝났다는, 스코프의 확장은 시작했다는 약속이에요.

## 이 개념이 쓰이는 코틀린 노트

- [[25-04_구조화된_동시성]]
- [[26-03_Job_수명_주기]]
- [[27-05_SupervisorJob과_supervisorScope]]
- [[34-04_코루틴_안티패턴]]
