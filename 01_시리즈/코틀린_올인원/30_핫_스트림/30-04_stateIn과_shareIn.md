---
id: "30-04"
title: stateIn과 shareIn
part: "[[30-00_핫_스트림_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[30-02_StateFlow]]"
  - "[[30-03_SharedFlow]]"
  - "[[25-04_구조화된_동시성]]"
related:
  - "[[29-06_Flow_예외_처리와_완료]]"
  - "[[59-04_수명_주기를_고려한_Flow_수집]]"
aliases: [stateIn, shareIn, SharingStarted, WhileSubscribed, 흐름 공유]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt
sources:
  - coroutines-api:stateIn
  - coroutines-api:shareIn
  - coroutines-api:SharingStarted
  - android-docs:stateflow-sharedflow
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 30-04. stateIn과 shareIn — 연결 하나를 여럿이 나눠 써요

> **한 줄 요약**: `stateIn`과 `shareIn`은 콜드 흐름을 대신 한 번만 수집해서, 그 값을 여러 구독자에게 나눠 줘요.

![[30-04_share-one-source.svg]]

- 지금 값이 필요하면 `stateIn`, 일어난 일을 알리면 `shareIn`이에요.
- **언제 시작하고 멈출지**는 `SharingStarted`가 정해요. 화면에 보일 상태는 `WhileSubscribed(5.seconds)`가 무난해요.
- 프로퍼티에 **한 번만** 만들어요. 함수 안에서 부르면 부를 때마다 연결이 늘어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 핫 흐름 두 가지를 직접 만들어 값을 넣었어요.
> **이 노트**는 이미 있는 **콜드 흐름을 핫으로 바꾸는** 연산자예요. 서버 연결, 데이터베이스, 센서처럼 만드는 비용이 큰 흐름을 나눠 써요.
> **다음**은 배운 도구로 화면의 상태와 알림을 나누는 [[30-05_상태와_일회성_이벤트_설계|상태와 일회성 이벤트 설계]]예요.
>
> 이 노트의 목표
> 1. 콜드 흐름을 나눠 써야 하는 때를 알아볼 수 있어요.
> 2. 세 가지 시작 전략의 연결 시각과 끊는 시각을 예측할 수 있어요.
> 3. `stateIn`을 어디에 둬야 하는지 까닭을 대며 말할 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

온도계를 콜드 흐름으로 만들었어요. 켤 때 연결하고 끝날 때 끊어요.

**코드: 연결과 끊음을 기록하는 온도계**

```kotlin title="Sharing.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt#thermometer"
fun thermometer(log: MutableList<String>): Flow<Int> = flow {
    log += "온도계 연결"
    try {
        var degree = 20
        while (true) {
            emit(degree++)
            delay(100.milliseconds)
        }
    } finally {
        log += "온도계 끊음"
    }
}
```

폰과 시계 화면이 함께 보면 기록이 이렇게 남아요.

```text fragment
온도계 연결
온도계 연결
온도계 끊음
온도계 끊음
```

기계는 하나인데 연결이 둘이에요. 서버라면 접속이 두 배고, 화면을 돌려 다시 수집할 때마다 새로 이어요. `MutableStateFlow`를 만들고 `launch`로 옮겨 담아도 되지만, 언제 시작하고 멈출지를 손으로 관리해야 해요.

## 2. 직관

사무실마다 신문을 따로 받는 대신, **로비에서 한 부를 받아 게시판에 붙여요.** 모두 게시판을 봐요. 로비 직원이 신문사와 우리 사이에서 대신 받는 거예요. 볼 사람이 없으면 구독을 끊어도 되고, 잠깐 자리를 비운 것이라면 조금 기다렸다 끊는 편이 나아요.

## 3. 정확한 정의

| | `stateIn` | `shareIn` |
|---|---|---|
| 결과 | `StateFlow<T>` | `SharedFlow<T>` |
| 꼭 정할 것 | `scope`, `started`, `initialValue` | `scope`, `started` |
| 고를 수 있는 것 | | `replay` (기본값 0) |
| 같은 값 | 걸러요 | 또 전해요 |
| 쓸 곳 | 지금 상태 | 일어난 일 |

- **`scope`**: 대신 수집하는 코루틴이 사는 곳이에요. 이 스코프가 취소되면 나눠 주는 일도 끝나요.
- **`started`**: 대신 수집하는 일을 언제 시작하고 멈출지 정해요.

| 전략 | 시작 | 멈춤 |
|---|---|---|
| `SharingStarted.Eagerly` | 바로 | 스코프가 끝날 때 |
| `SharingStarted.Lazily` | 첫 구독자가 올 때 | 스코프가 끝날 때 |
| `SharingStarted.WhileSubscribed(…)` | 첫 구독자가 올 때 | 마지막 구독자가 떠나고 정한 시간이 지났을 때 |

> [!quote] 📜 명세 — [`shareIn`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/share-in.html)
> 위쪽 흐름이 정상으로 끝나도 구독자에게는 아무 영향이 없어요. 위쪽에서 예외가 나면 나눠 주는 코루틴이 끝나고, 구독자는 영향을 받지 않으며, 예외는 그 코루틴을 띄운 `scope`가 처리해요.

> [!tip] 🧩 비유가 깨지는 지점
> 게시판을 치우면 신문도 없어져요. `WhileSubscribed`로 멈춰도 **마지막 값은 남아 있어요.** 다시 온 사람은 새로 이어질 때까지 옛 값을 봐요. 지우고 싶으면 `replayExpiration`을 정해요.

## 4. 가장 작은 예제

**코드: 나눠 볼 온도를 프로퍼티로 한 번만 만들어요**

```kotlin title="Sharing.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt#state-in"
class RoomModel(scope: CoroutineScope, log: MutableList<String>) {
    val degree: StateFlow<Int?> =
        thermometer(log).stateIn(scope, SharingStarted.WhileSubscribed(5.seconds), initialValue = null)
}
```

처음 값은 `null`이에요. "아직 모름"이라는 뜻이에요. 0으로 두면 정말 0도인지 알 수 없어요.

**코드: 화면 둘이 봤다가 끄고, 1초 뒤와 6초 뒤를 봐요**

```kotlin title="Sharing.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt#two-screens"
suspend fun twoScreensShared(log: MutableList<String>) = coroutineScope {
    val modelScope = CoroutineScope(coroutineContext + Job())
    val model = RoomModel(modelScope, log)
    log += "처음 값 ${model.degree.value}"
    val screens = List(2) { launch { model.degree.collect { } } }
    delay(150.milliseconds)
    log += "지금 값 ${model.degree.value}"
    screens.forEach { it.cancel() }
    delay(1.seconds)
    log += "1초 뒤에도 연결됨"
    delay(5.seconds)
    log += "남은 값 ${model.degree.value}"
    modelScope.cancel()
}
```

## 5. 실행 과정 따라가기

앞의 코드를 실행한 기록이에요. 연결은 한 번이고, 화면이 꺼진 150ms에서 **정확히 5초 뒤**에 끊겼어요.

```text fragment
   0ms  처음 값 null
   0ms  온도계 연결
 150ms  지금 값 21
1150ms  1초 뒤에도 연결됨
5150ms  온도계 끊음
6150ms  남은 값 71
```

1초 뒤에 화면이 돌아왔다면 끊기지 않은 연결을 그대로 썼을 거예요. 5초는 그 짧은 빈틈을 넘기려고 두는 시간이에요. 화면을 돌리거나 다른 화면에 잠깐 다녀올 때마다 연결을 새로 하지 않아요.

### 시작 전략을 바꾸면 연결된 시간이 달라져요

![[30-04_when-connected.svg]]

화면은 100ms에 켜져 200ms에 꺼지고, 스코프는 300ms에 끝나요. 여유 시간 없는 `WhileSubscribed()`로 잰 값이에요. 볼 사람이 없는데 연결된 시간이 `Eagerly`는 200ms, `Lazily`는 100ms였어요.

## 6. 내부에서는

### 가운데에 코루틴 하나와 핫 흐름 하나가 생겨요

![[30-04_one-collector-in-the-middle.svg]]

`stateIn`은 `MutableStateFlow(처음 값)`을 만들고, `scope`에 코루틴 하나를 띄워 값을 옮겨 담게 해요. 그래서 `scope`가 취소되면 새 값이 더 오지 않아요.

`WhileSubscribed`는 핫 흐름의 **구독자 수**를 지켜봐요. 0에서 1이 되면 수집을 시작하고, 0이 된 채로 정한 시간이 지나면 수집을 취소해요. 그래서 위쪽의 `finally`가 실행됐어요.

> [!note] ⚙️ 구현 세부 · Kotlin 2.5.0
> `shareIn`은 옮겨 담을 때 버퍼를 둬요. 따로 정하지 않으면 `replay`와 기본 채널 크기 가운데 큰 쪽이에요. 앞에 `buffer(0)`이나 `conflate()`를 붙이면 바뀌어요. 근거는 [`shareIn`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/share-in.html) 문서의 Buffering 절이에요.

### 처음 값을 기다릴 수도 있어요

`stateIn(scope)`처럼 스코프만 주면 **중단 함수**예요. 첫 값이 올 때까지 기다렸다가 그 값으로 시작하는 `StateFlow`를 돌려줘요.

**코드: 처음 값이 필요 없는 대신 기다려요**

```kotlin title="Sharing.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt#first-value"
suspend fun firstDegree(scope: CoroutineScope, log: MutableList<String>): StateFlow<Int> =
    thermometer(log).stateIn(scope)
```

값을 하나도 안 내보내고 끝나는 흐름이면 `NoSuchElementException`이 나와요. 화면을 만드는 곳에서는 기다릴 수 없으니 처음 값을 주는 쪽을 써요.

## 7. 다른 개념과의 관계

- [[29-04_Flow_컨텍스트와_flowOn]]: 위쪽의 일이 무거우면 `stateIn` 앞에 `flowOn`을 붙여요.
- [[29-06_Flow_예외_처리와_완료]]: `retry`와 `catch`도 `stateIn` **앞에** 붙여요. 뒤에 붙이면 아무것도 못 봐요.
- [[25-04_구조화된_동시성]]: `scope`가 나눠 주는 코루틴의 부모예요.
- [[59-04_수명_주기를_고려한_Flow_수집]]: 안드로이드 화면이 꺼질 때 구독을 멈춰야 `WhileSubscribed`가 뜻이 있어요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| 화면에 보일 상태 | `stateIn(scope, WhileSubscribed(5.seconds), 처음 값)` |
| 앱이 켜진 내내 최신이어야 하는 것. 로그인 상태 | `Eagerly` |
| 한 번 시작하면 계속 필요하지만, 처음 필요할 때까지 미루고 싶음 | `Lazily` |
| 여럿이 듣는 새 소식 | `shareIn(scope, WhileSubscribed())` |
| 구독자가 한 명뿐임 | 콜드 그대로. 바꿀 까닭이 없어요 |

`Eagerly`에 `replay = 0`이면 구독자가 오기 전의 값은 **버려져요.** 처음 값부터 다 받아야 하는 한 사람이 있으면 `Lazily`를 봐요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 함수 안에서 `stateIn`이나 `shareIn` 부르기

**코드: 나눠 쓰려다 부를 때마다 새로 연결해요**

```kotlin title="Sharing.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/Sharing.kt#wrong"
class WrongModel(private val scope: CoroutineScope, private val log: MutableList<String>) {
    fun degree(): SharedFlow<Int> = thermometer(log).shareIn(scope, SharingStarted.Eagerly, replay = 1)
}
```

두 번 불렀더니 `온도계 연결`이 두 번 찍혔어요. 게다가 `Eagerly`라서 다 읽은 뒤에도 스코프가 끝날 때까지 둘 다 돌아요. `val`로 한 번만 만들어요.

- **"`5.seconds`가 안 받아진다"**: `Duration`을 받는 쪽은 확장 함수라 `import kotlinx.coroutines.flow.WhileSubscribed`가 필요해요. 없으면 `Argument type mismatch: actual type is 'Duration', but 'Long' was expected.`가 나와요. 밀리초로 `5000`을 넘기는 것은 불러오지 않아도 돼요.
- **"위쪽이 끝나면 구독자도 끝난다"**: 값 셋을 내보내고 끝나는 흐름도 `stateIn`을 거치면 구독자는 계속 기다려요. 끝을 알려야 하면 `onCompletion`에서 끝을 뜻하는 값을 보내요.
- **"예외가 나면 구독자의 `catch`가 잡는다"**: 예외는 `scope`로 가요. 보통의 `Job`을 쓰는 스코프라면 그 스코프가 통째로 취소돼요. 위쪽에서 `catch`로 실패를 나타내는 값으로 바꿔요.

## 10. 주의점 — 성능·안전성·유지보수

- **스코프를 정하기**: 화면보다 오래 살고 앱보다 짧은 스코프가 보통이에요. 화면 자신의 스코프에 두면 화면이 바뀔 때 함께 사라져서 나누는 뜻이 없어요.
- **`value`만 읽는 코드**: `WhileSubscribed`인데 아무도 수집하지 않으면 `value`는 처음 값 그대로예요. 읽기만 하는 곳에서는 `first()`로 구독하거나 `Eagerly`를 써요.
- **옛 값이 남는 것**: 오래 쉬었다 돌아오면 잠깐 옛 값이 보여요. 온도에는 괜찮아도 재고나 잔액이면 문제가 돼요. `WhileSubscribed(5.seconds, replayExpiration = 1.minutes)`처럼 유효 시간을 정해요.

## 11. 확인 문제

1. `WhileSubscribed(5.seconds)`인 흐름에서 화면이 꺼지고 3초 뒤에 다시 켜졌어요. 온도계의 `finally`는 실행됐나요?
2. `api.news().shareIn(scope, Eagerly).catch { … }`에서 `catch`는 서버의 예외를 잡나요?
3. `stateIn`의 처음 값으로 빈 목록과 `null` 중 무엇이 나을까요?

> [!example]- 🧩 정답과 해설
> 1. 아니요. 5초가 되기 전에 구독자가 돌아와서 연결이 이어졌어요.
> 2. 못 잡아요. 예외는 나눠 주는 코루틴에서 나고 `scope`로 가요. `catch`를 `shareIn` 앞에 붙여요.
> 3. "아직 모름"과 "정말 없음"을 다르게 보여야 하면 `null`이나 `Loading`이에요. 빈 목록이면 불러오는 동안 "결과 없음" 화면이 번쩍해요.

## 12. 핵심 정리

`stateIn`과 `shareIn`은 콜드 흐름을 코루틴 하나가 대신 수집해 여러 구독자에게 나눠 줘요. 시작과 멈춤은 `SharingStarted`가 정하고, 화면의 상태에는 `WhileSubscribed`에 짧은 여유를 줘요. 위쪽의 끝은 구독자에게 전해지지 않고, 예외는 `scope`로 가니 `catch`와 `retry`는 앞에 붙여요. 함수 안이 아니라 프로퍼티에 한 번만 만들어요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-05_상태와_일회성_이벤트_설계]]
- [[33-03_Flow_테스트]]
- [[59-04_수명_주기를_고려한_Flow_수집]]
