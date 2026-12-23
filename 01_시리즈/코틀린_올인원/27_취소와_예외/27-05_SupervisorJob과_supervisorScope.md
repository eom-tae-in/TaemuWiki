---
id: "27-05"
title: SupervisorJob과 supervisorScope
part: "[[27-00_취소와_예외_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[27-04_코루틴_예외_전파]]"
related:
  - "[[27-06_CoroutineExceptionHandler_동작_조건]]"
  - "[[25-03_CoroutineScope와_수명]]"
  - "[[62-08_SupervisorJob을_인자로_넘기는_실수]]"
aliases: [SupervisorJob, supervisorScope, 감독 Job, 감독 스코프, supervision]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cancel/Propagation.kt
viz: [conc-supervisor]
sources:
  - kotlin-docs:coroutines-exception-handling
  - coroutines-api:SupervisorJob
  - coroutines-api:supervisorScope
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 27-05. SupervisorJob과 supervisorScope — 한 명이 실패해도 나머지는 계속

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 자식 하나의 실패가 부모와 형제를 함께 멈춘다는 것을 봤어요.
> **이 노트**는 그 규칙을 바꾸는 두 도구를 다뤄요. 자식의 실패를 받지 않는 `SupervisorJob`과 `supervisorScope`예요.
> **다음**은 갈 곳을 잃은 예외를 받는 [[27-06_CoroutineExceptionHandler_동작_조건|CoroutineExceptionHandler]]예요.
>
> 이 노트의 목표
> 1. 함께 실패할 일과 따로 실패할 일을 갈라 스코프를 고를 수 있어요.
> 2. 여러 요청의 성공과 실패를 따로 모을 수 있어요.
> 3. 감독이 바로 아래 자식에게만 미친다는 것을 알고 써요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

함께 실패하는 것이 늘 좋지는 않아요. 첫 화면에 날씨, 뉴스, 일정을 보여 줘요. 날씨 서버가 죽었다고 뉴스와 일정까지 못 보여 줄 까닭이 없어요.

오래 사는 스코프라면 더 심각해요. 화면의 스코프가 보통 `Job`이면, 단추 하나를 눌러 시작한 일이 실패했을 때 **스코프 전체가 취소**돼요. 그 뒤로는 어떤 단추를 눌러도 코루틴이 시작되지 않아요. 오류도 안 나고 조용히 먹통이 돼요.

## 2. 직관

이어달리기와 각자 달리기예요. 이어달리기는 한 명이 넘어지면 끝나요. 나머지가 뛰어도 의미가 없어요. 각자 달리기는 한 명이 넘어져도 나머지는 계속 달려요.

감독은 넘어진 선수를 대신 뛰어 주지 않아요. **넘어진 사실을 누군가는 챙겨야 해요.** 감독하는 스코프는 실패를 없애 주는 게 아니라, 처리할 책임을 자식 쪽에 남겨요.

## 3. 정확한 정의

**`SupervisorJob`** 은 자식의 실패로 자기가 실패하지 않는 `Job`이에요. **`supervisorScope { }`** 는 그런 `Job`을 가진 울타리를 치고, 안의 코루틴을 모두 기다리는 중단 함수예요.

| | `coroutineScope` / `Job()` | `supervisorScope` / `SupervisorJob()` |
|---|---|---|
| 자식이 실패하면 | 나도 실패, 형제 취소 | 그대로 |
| 내가 취소되면 | 자식 취소 | 자식 취소 (같음) |
| **본문**이 예외를 던지면 | 자식 취소하고 던져요 | 자식 취소하고 던져요 (같음) |
| 자식을 기다리나 | 네 | 네 (같음) |
| `launch` 자식의 예외 | 부른 줄에서 던져져요 | 처리기로 가요 |
| `async` 자식의 예외 | 부른 줄에서도, `await`에서도 | `await`에서만 |

바뀌는 것은 "위로 올라가는 실패" 하나예요.

> [!quote] 📜 명세 — [`supervisorScope` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/supervisor-scope.html)
> 안에서 시작한 자식이 실패해도 다른 자식에게 영향을 주지 않아요. 다만 블록이 예외로 끝나면 스코프와 자식 전부가 취소돼요. 일부가 실패해도 되는 코루틴을 여럿 시작할 때 알맞아요. 처리기를 스스로 달아 주지는 않으니, `launch`한 자식의 예외는 처리되지 않은 채 프로그램을 멈출 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 달리기 감독은 선수를 다 봐요. 감독 스코프는 **바로 아래 자식**만 봐요. 자식이 또 낳은 자식들은 다시 이어달리기 규칙으로 돌아가요.

## 4. 가장 작은 예제

성공과 실패를 따로 모으는, 가장 자주 쓰는 모양이에요.

```kotlin title="Propagation.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Propagation.kt#partial"
suspend fun loadCards(names: List<String>, load: suspend (String) -> String): List<String> = supervisorScope {
    names
        .map { name -> async { load(name) } }
        .map { card ->
            try {
                card.await()
            } catch (e: Offline) {
                "(${e.message})"
            }
        }
}
```

뉴스만 실패하면 결과가 이래요.

```text fragment
[날씨 카드, (뉴스 연결 안 됨), 일정 카드]
```

27-04에서 `coroutineScope` 안의 같은 모양은 소용없었어요. 여기서는 `async`의 예외가 `await`로만 가기 때문에 `try`가 제 몫을 해요. `Offline`만 잡아서 취소는 지나가요.

## 5. 실행 과정 따라가기

앞 노트의 장면을 이번에는 ② 중심으로 봐요. `showCards`의 코드는 똑같고 울타리만 달라요.

> [!viz] V20 · 함께 실패하기와 따로 실패하기
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-supervisor/)
> **학습 목표**: 같은 자식들을 coroutineScope와 supervisorScope에 넣었을 때, 하나가 실패하면 형제와 부모가 어떻게 되는지, 예외가 부른 곳으로 가는지 처리기로 가는지를 비교해서 말할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 2개 · 5단계)
> > **① coroutineScope: 함께 실패해요** — 처리기를 달아 뒀는데도 쓰이지 않아요.
> > 1. 0ms. 날씨와 뉴스를 함께 불러와요. 날씨는 100ms에 실패하고, 뉴스는 200ms에 올 예정이에요. (Propagation.kt 30행)
> > 2. 100ms. 날씨가 실패하자 화면이 취소되고, 멀쩡한 뉴스까지 취소됐어요. 예외는 openMorning의 catch로 나왔어요. 처리기는 조용해요. (Propagation.kt 42·22행)
> >     - 🔮 날씨가 실패했어요. 뉴스는 어떻게 될까요? → **취소돼요**. coroutineScope에서 자식의 실패는 전체의 실패예요.
> >
> > **② supervisorScope: 따로 실패해요** — 자식들의 코드는 ①과 글자 하나 다르지 않아요.
> > 1. 0ms. 시작은 같아요. 울타리만 supervisorScope로 바꿨어요. (Propagation.kt 32행)
> > 2. 100ms. 날씨는 실패했지만 화면과 뉴스는 그대로예요. 부모가 예외를 받지 않으니 갈 곳은 처리기뿐이에요. (Propagation.kt 22·37행)
> >     - 🔮 이번에 날씨의 예외는 어디로 갈까요? → **CoroutineExceptionHandler**. 감독하는 스코프는 자식의 실패를 받지 않아요. 바로 아래의 launch는 뿌리 코루틴처럼 처리기로 보내요.
> > 3. 200ms. 뉴스가 도착했고, 화면은 정상으로 끝났어요. 처리기가 없었다면 100ms의 예외는 "아무도 받지 않은 예외"가 돼요. (Propagation.kt 26·40행)
> >
> > openMorning에 morningTogether와 morningApart를 차례로 넘겨 가상 시간으로 실제로 실행한 기록이에요. 시각, 로그, Job의 상태는 기록 그대로예요. 처리기를 다는 withContext의 Job은 그림에서 뺐어요.

```text fragment
①: 화면 포기: 날씨 연결 안 됨
②: 처리기: 날씨 연결 안 됨 → 뉴스: 보여 줌 → 화면 완성
```

②에서 날씨의 예외가 처리기로 간 까닭은 부모가 받지 않아서예요. 처리기를 달지 않았다면 "아무도 받지 않은 예외"가 돼요. JVM에서는 로그에 찍히고, 안드로이드 앱이라면 멈춰요.

## 6. 내부에서는

**감독은 한 층만이에요.**

```kotlin title="Propagation.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Propagation.kt#only-direct"
suspend fun onlyDirectChildren(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    withContext(handler) {
        supervisorScope {
            launch {
                launch { delay(10); throw Offline("손자") }
                launch { delay(20); log += "손자의 형제" }
            }
            launch { delay(30); log += "자식의 형제" }
        }
    }
    return log
}
```

```text fragment
[처리기: 손자 연결 안 됨, 자식의 형제]
```

"손자의 형제"가 없어요. 두 손자의 부모는 `launch`가 만든 **보통 `Job`** 이라, 손자 하나의 실패가 형제를 취소하고 자식까지 실패시켰어요. 거기서 감독을 만나 멈췄고, "자식의 형제"는 살았어요.

그림으로 그리면 이래요.

```text fragment
supervisorScope          ← 여기서 멈춤
├─ launch (실패)         ← 보통 Job. 손자의 실패를 받아 실패
│  ├─ launch (실패)
│  └─ launch (취소됨)
└─ launch (계속)
```

## 7. 다른 개념과의 관계

**`SupervisorJob()`은 오래 사는 스코프의 뿌리예요.** 25-03에서 화면 스코프를 만들 때 쓴 까닭이 이제 분명해요.

```kotlin title="Propagation.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Propagation.kt#long-lived"
class NewsScreen(scope: CoroutineScope, private val log: MutableList<String>) {
    private val handler = CoroutineExceptionHandler { _, error -> log += "알림: ${error.message}" }
    private val screenScope = CoroutineScope(scope.coroutineContext + SupervisorJob() + handler)

    fun refresh(section: String, fails: Boolean) = screenScope.launch {
        delay(10)
        if (fails) throw Offline(section)
        log += "$section 새로고침"
    }
}

suspend fun useNewsScreen(): List<String> = coroutineScope {
    val log = mutableListOf<String>()
    val screen = NewsScreen(this, log)
    screen.refresh("경제", fails = true).join()
    screen.refresh("문화", fails = false).join()
    log
}
```

`[알림: 경제 연결 안 됨, 문화 새로고침]`이에요. 첫 새로고침이 실패한 뒤에도 같은 스코프가 일을 해요. 보통 `Job`이었다면 두 번째는 시작도 못 했어요.

- [[25-03_CoroutineScope와_수명]] — `MainScope()`와 안드로이드의 `viewModelScope`도 `SupervisorJob`을 뿌리로 써요.
- [[62-08_SupervisorJob을_인자로_넘기는_실수]] — 아래 함정의 실제 사례.

## 8. 실전 판단 기준과 대안

물음 하나로 갈라요. **"이 자식의 결과 없이도 나머지가 의미 있나요?"**

| 상황 | 고르기 |
|---|---|
| 가격과 재고를 받아 주문서를 만들어요 | `coroutineScope`. 하나라도 없으면 못 만들어요 |
| 카드 여러 장을 보여 줘요 | `supervisorScope` |
| 화면·서비스처럼 오래 사는 스코프 | `SupervisorJob()` + 처리기 |
| 실패가 하나뿐이고 기본값이 있어요 | `async` 안에서 `try`. 감독이 필요 없어요 |

마지막 줄을 먼저 떠올려요. 예상하는 실패를 자식 안에서 처리하면 위로 올라갈 예외가 없어서 어느 스코프든 상관없어요.

## 9. 흔한 오해와 실패 사례

- **"`supervisorScope`는 예외를 삼켜 준다."** 실패를 처리할 곳을 바꿀 뿐이에요. `launch`의 예외는 처리기로 가고, `await`하지 않은 `async`의 예외는 정말로 모르고 지나가요.
- **"`supervisorScope`의 본문에서 난 예외도 괜찮다."** 본문의 예외는 스코프의 실패예요. 자식들이 모두 취소돼요.

> [!warning] ⚠️ 함정
> **`launch(SupervisorJob())`이나 `withContext(SupervisorJob())`.** 이름을 보고 "이 안은 감독된다"고 읽히지만 아니에요. `SupervisorJob`은 새 코루틴의 **부모**가 되고, 블록 안의 자식들은 새 코루틴의 보통 `Job` 아래에 있어요.

```kotlin title="Propagation.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cancel/Propagation.kt#wrong-place"
suspend fun supervisorInWrongPlace(): List<String> {
    val log = mutableListOf<String>()
    val handler = CoroutineExceptionHandler { _, error -> log += "처리기: ${error.message}" }
    CoroutineScope(currentCoroutineContext()).launch(SupervisorJob() + handler) {
        launch { delay(10); throw Offline("첫째") }
        launch { delay(20); log += "둘째" }
    }.join()
    return log
}
```

`[처리기: 첫째 연결 안 됨]`뿐이에요. 둘째는 감독받지 못하고 취소됐어요. 게다가 스코프와도 끊어졌어요. 블록 안을 감독하려면 `supervisorScope { }`로 감싸요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 하나가 실패해도 나머지를 계속하니, 어차피 버릴 결과라면 시간과 요금을 낭비해요. 전부 필요한 일에는 쓰지 않아요.
- **안전성**: `supervisorScope`에서 `async`를 시작했다면 하나도 빠짐없이 `await`해요. 빠뜨린 것의 실패는 아무 데도 나타나지 않아요.
- **유지보수**: 감독 스코프를 쓴 자리에는 "실패하면 무엇을 보여 주나"가 함께 있어야 해요. 없다면 실패를 숨긴 거예요.

## 11. 확인 문제

1. 이메일 백 통을 나란히 보내고, 실패한 주소만 모아 다시 보내려고 해요. 어떤 스코프와 빌더를 쓸까요?
2. 화면 스코프를 `CoroutineScope(Dispatchers.Main + Job())`으로 만들었더니, 한 번 오류가 난 뒤로 어떤 단추를 눌러도 먹통이에요. 왜이고 어떻게 고칠까요?
3. `supervisorScope { launch { launch { fail() }; launch { work() } } }`에서 `work()`는 끝까지 돌까요?

> [!example]- 🧩 정답과 해설
> 1. `supervisorScope` 안에서 주소마다 `async`로 보내고, 하나씩 `await`를 `try`로 감싸 실패한 주소를 모아요. 또는 `async` 안에서 성공 여부를 값으로 돌려주면 `coroutineScope`로도 돼요.
> 2. 자식의 실패가 `Job()`을 취소해서 스코프가 끝났어요. 취소된 스코프의 `launch`는 조용히 무시돼요. `SupervisorJob()`으로 바꾸고 처리기를 달아요.
> 3. 아니요. 두 손자의 부모는 보통 `launch`예요. `fail()`이 그 부모를 실패시키고 `work()`가 취소돼요.

## 12. 핵심 정리

감독하는 `Job`은 자식의 실패를 받지 않아요. 취소는 여전히 아래로 가고, 기다림도 그대로예요. 결과를 따로 모을 때는 `supervisorScope`와 `async`, 오래 사는 스코프의 뿌리에는 `SupervisorJob()`이에요. 감독은 바로 아래 한 층에만 미쳐요. 빌더의 인자로 넘기는 것은 감독이 아니라 연결을 끊는 일이에요. 올라가지 않는 실패는 자식 안의 `try`, `await`, 처리기 중 하나가 받아야 해요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-06_CoroutineExceptionHandler_동작_조건]]
- [[59-01_안드로이드_앱_모델과_수명_주기]]
- [[62-08_SupervisorJob을_인자로_넘기는_실수]]
