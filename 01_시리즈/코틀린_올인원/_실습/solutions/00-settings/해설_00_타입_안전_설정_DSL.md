---
title: "해설: 타입 안전 설정 DSL"
part: "[[00-00_코틀린_올인원_홈]]"
type: practice
tags: [kotlin/dsl]
---

# 해설: 타입 안전 설정 DSL

연결 노트: [[00-06_코틀린_핵심_심화_경로|코틀린 핵심 심화 경로]]

채점 테스트를 통과했다면 맞은 거예요. 여기서는 **왜 이렇게 나눴는지**와, 한 줄을 바꾸면 어느 테스트가 실패하는지를 봐요. 뒤에는 분석 노트의 본보기 셋이 있어요.

```bash
_examples/gradlew -p _실습 :solutions:00-settings:run --console=plain -q
```

## 나눈 기준

| 이름 | 아는 것 | 모르는 것 |
|---|---|---|
| `KeyMaker` | 기본값, 조건, 읽는 법 | 이름. 프로퍼티가 알려 줘요 |
| `TypedValues` | `Key<T>`에는 `T`가 들었다는 것 | 층, 검사 |
| `Layer` | 자기가 가진 값 | 다른 층, 조건 |
| `settle` | 열쇠 하나의 값과 문제 | 다른 열쇠 |
| `settingsOf` | 문제를 모아 한 번 던지기 | 값을 찾는 방법 |

## 1단계: 만들 때 한 번

`provideDelegate`는 프로퍼티를 **만들 때 한 번**, `getValue`는 **읽을 때마다** 불려요.

- **흔한 오답**: `getValue`에서 `Key(…)`를 만들기. 읽을 때마다 다른 열쇠가 돼요. `1 - 읽을 때마다 같은 열쇠다`를 비롯해 열두 개가 실패해요. 넣은 열쇠와 꺼내는 열쇠가 다르니 "값이 없어요"라고 해요.

## 2단계: 캐스트를 한 곳에 가둬요

`Map<Key<*>, Any>`는 어느 열쇠에 무슨 타입이 들었는지 몰라요. 우리는 알아요. 넣는 문이 `set(key: Key<T>, value: T)` 하나뿐이니까요. 이 사실을 `TypedValues`에 가두면 나머지 코드에는 캐스트가 없어요.

### 왜 `Key<out T>`가 아닌가요

`out`을 붙이면 `port set "8080"`이 **컴파일돼요.**

**코드: 앞의 열쇠만 막아 줘요.**

```kotlin title="TypedKeys.kt" snippet="_examples/core/src/compileErrors/kotlin/core/dsl/TypedKeys.kt#invariant"
```

**코드: 이 호출은 컴파일돼요.**

```kotlin title="TypedKeys.kt" snippet="_examples/core/src/compileErrors/kotlin/core/dsl/TypedKeys.kt#covariant"
```

`LooseKey<Int>`는 `LooseKey<Any>`이기도 해요. 컴파일러는 `T`를 `Int`와 `String`을 모두 담는 더 넓은 타입으로 골라 버려요. 변성을 **붙이지 않은 것**이 여기서는 안전장치예요. 까닭은 [[15-03_변성(out과_in)|변성]]에 있어요.

## 4단계: 조용히 넘어가지 않기

- **흔한 오답**: 못 읽으면 `null`을 돌려주기. "없음"과 "못 읽음"이 같아져서 앞 층의 값이 쓰여요. `4 - 뒤의 층을 못 읽으면…`이 실패해요. 서버에서는 `팔천`이라고 적은 포트가 말없이 8080이 돼요.

그래서 `find`의 결과가 셋이에요. 없으면 `null`, 있으면 `Value`, 있는데 못 읽으면 `Unreadable`이에요.

## 5단계: 문제는 값이에요

열쇠마다 던지면 고치고, 다시 켜고, 다음 문제를 만나요. `settle`은 문제를 `List<String>`으로 **돌려주고**, 던지는 일은 `settingsOf`가 맨 끝에 한 번 해요.

## 6단계: 복사 한 번

`build`에서 `values.copy()`를 빼면 `6 - 새어 나간 빌더를 만져도…`가 실패해요. 2가 나와야 하는데 100이 나와요. 층과 빌더가 같은 맵을 들고 있었던 거예요.

## 7단계: 분석 노트 본보기

모두 Kotlin 2.5.0, JVM 21 대상으로 빌드한 결과예요.

### 하나. `val port by int()`

| 칸 | 적은 것 |
|---|---|
| 예상 | `getPort()`가 만들어 둔 `Key`를 바로 돌려준다 |
| 본 것 | `static {}`에서 `provideDelegate`를 한 번, `getPort()`에서 `getValue`를 부를 때마다 |
| 까닭 | 위임의 규약은 "읽기는 `getValue`"예요. 컴파일러는 우리가 늘 같은 열쇠를 돌려주는지 몰라요 |
| 약속인가 | 읽기가 `getValue`로 가는 것은 [문서](https://kotlinlang.org/docs/delegated-properties.html)의 약속, `$$delegatedProperties`라는 이름은 구현 |

**결과: `getPort()`에서 추린 줄이에요.**

```text fragment
getstatic       port$delegate:Lkotlin/properties/ReadOnlyProperty;
getstatic       $$delegatedProperties:[Lkotlin/reflect/KProperty;
invokeinterface kotlin/properties/ReadOnlyProperty.getValue
checkcast       exercise/settings/Key
```

이름 `"port"`는 리플렉션으로 찾은 것이 아니에요. 컴파일러가 `"port"`라는 글자를 적은 `KProperty`를 만들어 넣어 뒀어요. 그래서 `kotlin-reflect` 없이도 이름을 알아요.

### 둘. `choice<Mode>()`

| 칸 | 적은 것 |
|---|---|
| 예상 | `Class<Mode>`를 넘겨받아 이름으로 찾는다 |
| 본 것 | `ServerKeys` 안에 새 클래스가 생기고, 그 안에서 `Mode.values()`를 바로 부른다 |
| 까닭 | `inline`이라 람다까지 부르는 자리로 복사되고, 복사본에서는 `E`가 `Mode`로 적혀요 |
| 약속인가 | `E`를 실제 타입으로 쓸 수 있는 것은 약속, 클래스를 하나 더 만드는 것은 구현 |

**결과: 새로 생긴 클래스의 이름과 그 안의 한 줄이에요.**

```text fragment
exercise.settings.ServerKeys$special$$inlined$choice$default$1
invokestatic  exercise/settings/Mode.values:()[Lexercise/settings/Mode;
```

`choice`를 쓰는 자리마다 클래스가 하나씩 늘어요. 설정 몇 개에는 괜찮지만, 큰 `inline` 함수라면 [[17-06_inline_사용_판단_기준|껍데기만 펼치는 방법]]을 써요.

### 셋. `ServerKeys { mode set Mode.DEV }`

| 칸 | 적은 것 |
|---|---|
| 예상 | `this`가 둘이니 특별한 객체가 필요하다 |
| 본 것 | 매개변수가 둘인 보통 함수. 첫째가 `LayerBuilder`, 둘째가 `ServerKeys` |
| 까닭 | 수신 객체는 이름 없는 매개변수예요. 바깥의 `this`는 람다가 붙잡아 앞에 넣어요 |
| 약속인가 | 어느 `this`를 고르는지는 약속, 매개변수의 차례는 구현 |

**결과: 블록이 바뀐 함수와, 그 안에서 `set`을 부르는 줄이에요.**

```text fragment
developerDefaults$lambda$0$0(LayerBuilder, ServerKeys)
invokevirtual LayerBuilder.set:(Lexercise/settings/Key;Ljava/lang/Object;)V
```

`set`의 둘째 자리가 `Object`예요. `T`는 지워졌어요. `port set "8080"`을 막는 일은 **컴파일러가 다 했고**, 실행할 때는 아무도 확인하지 않아요. 그래서 캐스트를 가둔 `TypedValues`가 중요해요.

## 더 나아가기

환경 변수 층은 `Layer`를 구현하는 클래스 하나면 돼요. `find`에서 `key.name.uppercase().replace('.', '_')`로 찾고, `names`는 비워 둬요. 환경 변수에는 남의 이름이 많아서 모르는 이름을 따지기 어려워요.
