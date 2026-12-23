---
id: "14-09"
title: provideDelegate로 위임 생성 제어
part: "[[14-00_프로퍼티·규약·위임_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[14-07_위임_프로퍼티]]"
  - "[[13-02_객체_초기화_순서]]"
related:
  - "[[14-08_lazy와_표준_위임]]"
  - "[[05-03_빌드와_의존성_기초]]"
aliases: [provideDelegate, PropertyDelegateProvider, 위임 생성 제어, 위임 제공자]
examples:
  - _examples/core/src/commonMain/kotlin/core/delegation/ProvideDelegate.kt
sources:
  - kotlin-docs:delegated-properties
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/properties]
---

# 14-09. provideDelegate로 위임 생성 제어 — 맡기는 순간에 확인하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[14-08_lazy와_표준_위임|lazy와 표준 위임]]까지, 대리 객체는 프로퍼티를 **읽고 쓸 때** 일했어요.
> **이 노트**는 그보다 앞, 프로퍼티와 대리 객체가 **이어지는 순간**에 끼어드는 규약이에요. 라이브러리를 만들거나 읽을 때 필요해요.
> **다음**은 이 파트를 모아 보는 [[14-99_프로퍼티·규약·위임_복습|프로퍼티·규약·위임 복습]]이에요.
>
> 이 노트의 목표
> 1. `provideDelegate`가 언제 불리는지 말할 수 있어요.
> 2. 설정이 빠진 것을 읽을 때가 아니라 만들 때 알아챌 수 있어요.
> 3. 프로퍼티의 이름을 모아 목록을 만들 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

서버 설정을 위임으로 읽어요.

```kotlin title="ProvideDelegate.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ProvideDelegate.kt#late-check"
class LateSetting(private val values: Map<String, String>) {
    operator fun getValue(owner: Any?, property: KProperty<*>): String =
        values[property.name] ?: error("설정이 없어요: ${property.name}")
}

class LateConfig(values: Map<String, String>) {
    val host: String by LateSetting(values)
    val token: String by LateSetting(values)
}
```

`token`을 빠뜨리고 서버를 켰어요. 아무 일 없이 켜졌어요. 세 시간 뒤 첫 결제 요청에서 `token`을 처음 읽는 순간 멈췄어요. 빠진 설정은 **켜는 순간** 알고 싶어요. 그런데 대리 객체의 생성자는 자기가 맡을 프로퍼티의 이름을 몰라요. 이름은 `getValue`에 와서야 들어오니까요.

## 2. 직관

대행업체에 창구를 맡길 때 **계약서를 쓰는 자리**예요. 직원이 일을 시작하기 전에 "어느 창구인가요? 필요한 서류는 있나요?"를 확인해요. 서류가 없으면 계약하지 않아요. 확인이 끝나면 그 창구에 맞는 직원을 보내요.

## 3. 정확한 정의

`by` 뒤의 객체에 이 함수가 있으면, 컴파일러는 그 객체 대신 **이 함수가 돌려준 것**을 대리 객체로 써요.

```kotlin fragment
operator fun provideDelegate(owner: 소유자, property: KProperty<*>): 대리객체
```

| 규약 | 불리는 때 | 횟수 |
|---|---|---|
| `provideDelegate` | 프로퍼티를 가진 객체가 만들어지는 동안, 그 프로퍼티의 차례에 | 한 번 |
| `getValue` | 읽을 때 | 읽을 때마다 |
| `setValue` | 쓸 때 | 쓸 때마다 |

> [!quote] 📜 명세 — [공식 문서 · 위임 프로퍼티](https://kotlinlang.org/docs/delegated-properties.html#providing-a-delegate)
> `provideDelegate`의 매개변수는 `getValue`와 같아요. 이 함수는 대리 객체를 만드는 일에만 영향을 주고, 게터와 세터로 만들어지는 코드에는 영향을 주지 않아요. 표준 라이브러리의 `PropertyDelegateProvider` 인터페이스로 새 클래스 없이 만들 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 계약은 창구가 문을 열기 전에 끝나요. `provideDelegate`는 객체가 **만들어지는 도중에** 불려요. 그래서 넘겨받은 `owner`는 아직 덜 지어진 집이에요([[13-02_객체_초기화_순서|13-02]]). 아래쪽 프로퍼티는 비어 있을 수 있어요.

## 4. 가장 작은 예제

```kotlin title="ProvideDelegate.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ProvideDelegate.kt#early-check"
class RequiredSetting(private val values: Map<String, String>) {
    operator fun provideDelegate(owner: Any?, property: KProperty<*>): ReadOnlyProperty<Any?, String> {
        val value = values[property.name] ?: error("설정이 없어요: ${property.name}")
        return ReadOnlyProperty { _, _ -> value }
    }
}

class EarlyConfig(values: Map<String, String>) {
    val host: String by RequiredSetting(values)
    val token: String by RequiredSetting(values)
}
```

`host`만 있는 맵으로 만들어 봐요.

| | 결과 |
|---|---|
| `LateConfig(values)` | 만들어져요. `token`을 읽을 때 `설정이 없어요: token` |
| `EarlyConfig(values)` | **만들 때** `설정이 없어요: token` |

`EarlyConfig`가 만들어졌다면 설정이 빠짐없이 있다는 뜻이에요.

## 5. 실행 과정 따라가기

```kotlin title="ProvideDelegate.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ProvideDelegate.kt#order"
class Announce(private val log: MutableList<String>) {
    operator fun provideDelegate(owner: Any?, property: KProperty<*>): Announce {
        log += "준비 ${property.name}"
        return this
    }

    operator fun getValue(owner: Any?, property: KProperty<*>): Int {
        log += "읽기 ${property.name}"
        return property.name.length
    }
}

class Order(log: MutableList<String>) {
    val first by Announce(log)
    init { log += "init" }
    val second by Announce(log)
}

fun provideOrder(): List<String> {
    val log = mutableListOf<String>()
    val order = Order(log)
    log += "합 ${order.first + order.second}"
    return log
}
```

기록은 `[준비 first, init, 준비 second, 읽기 first, 읽기 second, 합 11]`이에요.

1. `first`의 차례에 `provideDelegate`가 불려요.
2. 그 아래의 `init` 블록이 실행돼요.
3. `second`의 차례에 다시 불려요. [[13-02_객체_초기화_순서|적힌 순서대로]]라는 규칙 그대로예요.
4. 읽을 때는 `getValue`만 불려요.

## 6. 내부에서는

14-07에서 본 숨은 프로퍼티가 이렇게 바뀌어요.

```text fragment
private val first$delegate = Announce(log).provideDelegate(this, this::first)
```

나머지는 같아요. 그래서 `provideDelegate`가 **자기 자신을** 돌려줘도 되고(위의 `Announce`), 전혀 다른 객체를 돌려줘도 돼요(`RequiredSetting`은 값을 기억하는 `ReadOnlyProperty`를 돌려줬어요). 뒤의 방법은 읽을 때 맵을 다시 찾지 않아 가볍기도 해요.

## 7. 다른 개념과의 관계

- **[[14-07_위임_프로퍼티|위임 프로퍼티]]**: `getValue`와 `setValue`에 더해지는 셋째 규약이에요.
- **[[13-02_객체_초기화_순서|초기화 순서]]**: 언제 불리는지를 정하는 규칙이에요.
- **[[05-03_빌드와_의존성_기초|Gradle]]**: 빌드 파일의 `val name by tasks.registering { … }`가 이것으로 만들어졌어요. Gradle 9.6부터는 이 모양을 권하지 않고 `tasks.register("name") { … }`를 쓰게 해요.

## 8. 실전 판단 기준과 대안

**이름을 모아 두는 데도 써요.**

```kotlin title="ProvideDelegate.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ProvideDelegate.kt#registry"
abstract class Form {
    private val fields = mutableListOf<String>()
    val fieldNames: List<String> get() = fields

    protected fun field(): PropertyDelegateProvider<Form, ReadOnlyProperty<Form, String>> =
        PropertyDelegateProvider { form, property ->
            form.fields += property.name                    // 아직 읽지 않았어도 목록에 오른다
            ReadOnlyProperty { _, current -> "<${current.name}>" }
        }
}

class LoginForm : Form() {
    val email by field()
    val password by field()
}
```

`LoginForm().fieldNames`는 `[email, password]`예요. 아무것도 읽지 않았는데 이름이 모였어요. 폼, 설정 화면, 명령줄 옵션을 만드는 라이브러리가 이렇게 동작해요.

| 물음 | 선택 |
|---|---|
| 만들 때 이름을 알아야 하나? | `provideDelegate` |
| 만들 때 검사하지만 이름은 필요 없나? | 대리 객체의 생성자나 `init` |
| 앱 하나의 설정 몇 개인가? | 위임 없이, 생성자에서 읽어 `val`에 담는 `class Config` |

마지막 줄이 생각보다 자주 정답이에요. `val token = values.getValue("token")` 두세 줄이면 읽기도 쉽고 만들 때 검사도 돼요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "읽기 직전에 불린다."** 객체를 만들 때예요. 한 번도 안 읽어도 불려요.

**오해 2 — "`getValue`가 없어도 된다."** 돌려준 객체에는 있어야 해요. 읽는 일은 여전히 `getValue`가 해요.

> [!warning] ⚠️ 함정
> **`provideDelegate` 안에서 소유자의 다른 프로퍼티를 읽지 않아요.** 아직 채워지지 않은 자리일 수 있어요. `Form` 예제가 안전한 것은 `fields`가 **상위 클래스**에 있어서 하위 클래스의 프로퍼티보다 먼저 채워지기 때문이에요. `fields`를 `LoginForm`의 맨 아래에 뒀다면 JVM에서 `NullPointerException`이 났을 거예요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 객체를 만들 때마다 프로퍼티 수만큼 불려요. 자주 만드는 객체에 무거운 검사를 넣지 않아요.
- **안전성**: 만들 때 예외가 나는 것은 좋은 일이지만, 메시지에 비밀 값을 적지 않아요. 이름만 적어요.
- **유지보수**: 프로퍼티 이름이 설정의 열쇠가 되면, IDE에서 이름을 바꾸는 순간 열쇠도 바뀌어요. 바깥과 약속한 이름이라면 `setting("api.token")`처럼 따로 받아요.

## 11. 확인 문제

1. `EarlyConfig`에서 `host`와 `token`이 둘 다 없으면 어느 쪽 메시지가 나올까요?
2. 빠진 설정을 **모두 모아** 한 번에 알려 주려면 어떻게 할까요?
3. 지역 변수 `val x by Announce(log)`에서는 `provideDelegate`가 언제 불릴까요?

> [!example]- 🧩 정답과 해설
> 1. `host`예요. 적힌 순서대로 확인하고 첫 예외에서 끝나요.
> 2. `provideDelegate`에서는 예외를 던지지 않고 빠진 이름을 목록에 모은 다음, 프로퍼티들보다 아래에 둔 `init`에서 목록이 비었는지 검사해요.
> 3. 그 선언문이 실행될 때예요. 소유자가 없으니 `owner`는 `null`이에요.

## 12. 핵심 정리

`provideDelegate`는 프로퍼티와 대리 객체가 이어지는 순간에 한 번 불려서, 실제로 쓸 대리 객체를 돌려주는 규약이에요. 이때 프로퍼티의 이름을 알 수 있어서, 빠진 설정을 읽을 때가 아니라 만들 때 알아챌 수 있어요. 이름을 모아 등록하는 라이브러리도 이 규약을 써요. 불리는 때는 객체의 초기화 순서를 따르니, 소유자의 덜 채워진 프로퍼티에 기대지 않아요. 설정 몇 개라면 생성자에서 읽어 `val`에 담는 것으로 충분해요.

## 이 개념이 쓰이는 코틀린 노트

- [[14-07_위임_프로퍼티]] — 읽고 쓸 때의 규약
- [[14-10_위임_프로퍼티의_JVM_컴파일(심화)]] — 숨은 프로퍼티의 실제 모습
- [[13-02_객체_초기화_순서]] — 불리는 때를 정하는 규칙
