---
id: "11-02"
title: nullable 타입
part: "[[11-00_null_안전성_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[11-01_null이_문제인_이유]]"
  - "[[10-02_타입_계층(Any,_Unit,_Nothing)]]"
  - "[[09-06_if와_when]]"
related:
  - "[[11-03_안전한_호출과_엘비스_연산자]]"
  - "[[11-04_스마트_캐스트]]"
  - "[[11-06_제네릭과_nullability]]"
  - "[[16-01_확장_함수]]"
aliases: [nullable 타입, 널이 될 수 있는 타입, non-null 타입, 물음표 타입, "T?", nullability, 널 가능성]
examples:
  - _examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt
  - _examples/core/src/compileErrors/kotlin/core/nullsafety/NullableRules.kt
sources:
  - kotlin-docs:null-safety
  - kotlin-spec:type-system
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/null-safety]
---

# 11-02. nullable 타입 — 물음표가 붙은 타입

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[11-01_null이_문제인_이유|null이 문제인 이유]]에서 "없을 수 있음"이 드러나야 한다는 것을 봤어요.
> **이 노트**는 그것을 적는 방법인 `T?`와, `T?`인 값으로 할 수 있는 일과 없는 일을 다뤄요.
> **다음**은 [[11-03_안전한_호출과_엘비스_연산자|안전한 호출과 엘비스 연산자]]에서 `T?`를 짧게 다루는 연산자를 배워요.
>
> 이 노트의 목표
> 1. `String`과 `String?`의 차이와 관계를 설명할 수 있어요.
> 2. 물음표의 자리에 따라 `List<Int?>`와 `List<Int>?`가 어떻게 다른지 말할 수 있어요.
> 3. null 검사와 관련된 컴파일 오류를 읽고 고칠 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

함수를 부르는 사람은 본문을 읽지 않고 **선언만** 봐요. 선언에 `fun findPhone(name: String): String`이라고 적혀 있으면 전화번호가 꼭 나온다고 믿어요. 못 찾을 수도 있다면 그 사실이 선언에 있어야 해요. 코틀린에서는 물음표 하나로 적어요: `String?`.

## 2. 직관

식당 예약 화면의 입력 칸이에요.

- **이름 (필수)** — 비워 두면 다음으로 넘어갈 수 없어요. 식당은 이름이 있다고 믿고 준비해요.
- **요청 사항 (선택)** — 비워도 돼요. 식당은 볼 때마다 "적혀 있나?"부터 확인해요.

`String`은 필수 칸, `String?`는 선택 칸이에요. 필수 칸의 내용은 선택 칸에 옮겨 적을 수 있지만, 비었을지 모르는 선택 칸의 내용을 필수 칸에 그냥 옮길 수는 없어요.

## 3. 정확한 정의

- **non-null 타입 `T`**: null을 담을 수 없는 타입이에요.
- **nullable 타입 `T?`**: `T`의 값 **또는** null을 담을 수 있는 타입이에요.
- **관계**: `T`는 `T?`의 **서브타입**이에요. 그래서 `T`는 `T?` 자리에 넣을 수 있고, 반대는 안 돼요.

`T?`인 값으로 바로 할 수 있는 일은 많지 않아요.

| 할 수 있는 일 | 예 |
|---|---|
| null인지 비교 | `name == null`, `name != null` |
| `T?` 자리에 넘기기 | `greet(name)` |
| nullable을 받아 주는 함수 부르기 | `name.isNullOrBlank()`, `"$name"` |
| 다음 노트의 연산자 | `name?.length`, `name ?: "손님"` |

> [!quote] 📜 명세 — [공식 문서 · nullable 타입](https://kotlinlang.org/docs/null-safety.html) · [코틀린 명세 · 타입 시스템](https://kotlinlang.org/spec/type-system.html)
> 타입 시스템은 null을 담을 수 있는 타입과 없는 타입을 구분해요. non-null 타입의 멤버를 쓰는 것은 NPE를 내지 않는다고 보장되고, nullable 타입의 멤버를 바로 쓰면 컴파일러가 오류를 내요.

> [!tip] 🧩 비유가 깨지는 지점
> 선택 칸은 비었는지만 확인하면 되지만, `String?`에는 **빈 문자열**도 들어갈 수 있어요. "null이 아님"과 "내용이 있음"은 다른 질문이에요. 사람이 적은 칸을 확인할 때는 대개 `isNullOrBlank()`가 진짜 질문이에요.

## 4. 가장 작은 예제

```kotlin title="NullableTypes.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt#basic"
fun initialOf(name: String?): String {
    if (name == null) return "?"
    return name.take(1).uppercase()          // 여기서부터 name은 String이다
}
```

`initialOf("kim")`은 `K`, `initialOf(null)`은 `?`, `initialOf("")`은 빈 글자예요. null을 먼저 돌려보냈기 때문에 셋째 줄에서는 `name`을 `String`처럼 써요. 이렇게 검사가 타입을 좁혀 주는 것을 [[11-04_스마트_캐스트|스마트 캐스트]]라고 해요.

## 5. 실행 과정 따라가기

**① 필수는 선택 자리에 들어가요.**

```kotlin title="NullableTypes.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt#subtype"
fun greet(name: String?): String = if (name == null) "안녕, 손님" else "안녕, $name"

fun subtypeDemo(): List<String> {
    val sure: String = "다온"
    val maybe: String? = sure                // String은 String?의 서브타입이라 그대로 들어간다
    return listOf(greet(sure), greet(maybe), greet(null))
}
```

결과는 `[안녕, 다온, 안녕, 다온, 안녕, 손님]`의 세 인사예요. `greet`는 `String?`를 받으니 `String`도, null도 받아요.

**② 반대는 막아요.** 확인하지 않고 쓰려 할 때의 오류 여섯 가지예요.

```kotlin title="NullableRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/nullsafety/NullableRules.kt#nullable-rules"
fun nullableRules(name: String?, count: Int?, agreed: Boolean?, names: List<String>?) {
    val length = name.length // ❌ 컴파일 오류(UNSAFE_CALL)
    val next = count + 1 // ❌ 컴파일 오류(UNSAFE_OPERATOR_CALL)
    val sure: String = name // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val nothing: String = null // ❌ 컴파일 오류(NULL_FOR_NONNULL_TYPE)
    if (agreed) println("동의함") // ❌ 컴파일 오류(CONDITION_TYPE_MISMATCH)
    for (each in names) println(each) // ❌ 컴파일 오류(ITERATOR_ON_NULLABLE)
}
```

메시지는 이래요.

| 줄 | 메시지 | 뜻 |
|---|---|---|
| `name.length` | `Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.` | 없을 수 있는 것의 길이는 물을 수 없어요 |
| `count + 1` | `Unsafe operator call on receiver of nullable type 'Int?'. …` | 없을 수 있는 수는 더할 수 없어요 |
| `sure: String = name` | `Initializer type mismatch: expected 'String', actual 'String?'.` | 선택 칸을 필수 칸에 옮길 수 없어요 |
| `nothing: String = null` | `Null cannot be a value of a non-null type 'String'.` | 필수 칸은 비울 수 없어요 |
| `if (agreed)` | `Condition type mismatch: inferred type is 'Boolean?' but 'Boolean' was expected.` | "모름"은 조건이 될 수 없어요 |
| `for (each in names)` | `Method 'iterator()' cannot be called on receiver of nullable type 'List<String>?' in a for-loop.` | 목록이 없을 수 있으면 돌 수 없어요 |

첫 메시지는 코틀린을 배우며 가장 자주 만나요. `?.`나 `!!.`를 쓰라고 **방법 두 가지만** 알려 주지만, 가장 먼저 할 질문은 "여기가 정말 없을 수 있는 자리인가?"예요.

**③ 물음표의 자리를 읽어요.**

```kotlin title="NullableTypes.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt#where-is-the-mark"
fun whereIsTheMark(): List<Any?> {
    val someMissing: List<Int?> = listOf(1, null)            // 목록은 있고, 원소가 없을 수 있다
    val noList: List<Int>? = null                            // 목록 자체가 없을 수 있다
    val mayFail: (String) -> Int? = { it.toIntOrNull() }     // 함수는 있고, 결과가 없을 수 있다
    val noFunction: ((String) -> Int)? = null                // 함수 자체가 없을 수 있다
    return listOf(someMissing.size, noList?.size, mayFail("일"), noFunction?.invoke("1"))
}
```

| 타입 | 비어 있을 수 있는 것 |
|---|---|
| `List<Int?>` | 원소 |
| `List<Int>?` | 목록 자체 |
| `List<Int?>?` | 둘 다 |
| `(String) -> Int?` | 함수의 **결과** |
| `((String) -> Int)?` | **함수 자체**. 괄호가 필요해요 |

## 6. 내부에서는

**물음표는 컴파일러를 위한 정보예요.** 문자열 `"다온"`은 `String` 변수에 담든 `String?` 변수에 담든 똑같은 객체예요. 감싸는 상자가 따로 생기지 않아요.

> [!note] 🖥️ JVM에서는 — [숫자의 박싱](https://kotlinlang.org/docs/numbers.html#boxing-and-caching-numbers-on-the-jvm)
> 숫자는 달라요. `Int`는 보통 원시 값 `int`로 저장되는데, 원시 값에는 "없음"을 나타낼 자리가 없어요. 그래서 `Int?`는 객체로 감싼 숫자로 저장돼요([[10-05_숫자_타입_자세히_보기|숫자 타입 자세히 보기]] 6절).

**null을 받아 주는 함수가 있어요.** 점 앞에 null이 와도 되는 확장 함수예요.

```kotlin title="NullableTypes.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt#nullable-receiver"
fun nullableReceiver(): List<Any> {
    val missing: String? = null
    return listOf(
        missing.isNullOrBlank(),
        missing.orEmpty().length,
        missing.toString(),                  // "null"이라는 네 글자
        "이름: $missing",
    )
}
```

결과는 `[true, 0, null, 이름: null]`이에요. `isNullOrBlank`, `orEmpty`, `toString`은 `String?`나 `Any?`에 대해 만들어진 함수라서 물음표 없이 부를 수 있어요. 셋째 값은 null이 아니라 **`"null"`이라는 네 글자**예요. 만드는 방법은 [[16-01_확장_함수|확장 함수]]에서 다뤄요.

**`Boolean?`는 상태가 셋이에요.**

```kotlin title="NullableTypes.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullableTypes.kt#three-states"
fun consentLabel(agreed: Boolean?): String = when (agreed) {
    true -> "동의함"
    false -> "거절함"
    null -> "아직 묻지 않음"
}

fun maySendMail(agreed: Boolean?): Boolean = agreed == true
```

`agreed == true`는 "분명히 동의했나?"예요. 거절과 모름은 둘 다 거짓이 돼요. `agreed != false`라고 쓰면 **모름이 동의로** 처리돼요. 어느 쪽이 맞는지는 일의 성격이 정해요. 메일 수신 동의라면 앞의 것이 맞아요.

## 7. 다른 개념과의 관계

- **[[10-02_타입_계층(Any,_Unit,_Nothing)|타입 계층]]**: `T`가 `T?`의 서브타입인 그림이에요. null 하나의 타입은 `Nothing?`예요.
- **[[11-04_스마트_캐스트|스마트 캐스트]]**: 검사 뒤에 `T?`가 `T`로 좁혀지는 규칙이에요.
- **[[11-06_제네릭과_nullability|제네릭과 nullability]]**: `<T>`의 `T`에 `String?`가 들어올 수 있다는 이야기예요.

## 8. 실전 판단 기준과 대안

물음표를 붙이기 전의 질문이에요.

| 질문 | "네"라면 |
|---|---|
| 없을 때도 이 객체가 말이 되나요? | `T?`를 고려해요 |
| 없음과 비어 있음이 다른 뜻인가요? | `T?`. 같은 뜻이면 빈 값이 편해요 |
| 만들 때는 모르지만 곧 정해지나요? | 정해진 뒤에 만들거나 [[11-05_lateinit과_지연_초기화\|지연 초기화]] |
| 없으면 프로그램을 계속할 수 없나요? | `T`로 두고, 들어올 때 거절해요 |

`Order(customer: Customer?)`는 "비회원 주문이 있다"는 **업무의 사실**이에요. `Order(items: List<Item>?)`는 대개 실수예요. 담은 것이 없으면 빈 목록이면 돼요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "물음표를 붙이면 컴파일되니 일단 붙인다."** 오류는 사라지지만 걱정이 **퍼져요.** 그 값을 받는 함수들도 물음표를 달게 되고, 나중에는 어디가 진짜로 없을 수 있는지 아무도 몰라요. 없음을 처리할 수 있는 가장 가까운 자리에서 끝내요.

**오해 2 — "`String?`는 `String`을 감싼 상자다."** 자바의 `Optional`이나 다른 언어의 `Option`과 다른 점이에요. 그래서 `String??` 같은 두 겹은 뜻이 없어요. null은 한 가지뿐이에요.

**오해 3 — "`if (name != null)`만 하면 이름이 있는 것이다."** 빈칸만 눌러 적은 이름은 null이 아니에요.

> [!warning] ⚠️ 함정
> **`toString()`과 문자열 템플릿은 null을 막아 주지 않아요.** `"${user.nickname}님"`에서 `nickname`이 null이면 컴파일도 되고 예외도 없이 "null님"이 화면에 나와요. `val file = "report-$id.txt"`라면 `report-null.txt`가 만들어져요. 화면, 파일 이름, 주소를 만드는 템플릿에 `T?`를 넣고 있지 않은지 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 문자열이나 직접 만든 클래스에서는 `T`와 `T?`의 비용이 같아요. 큰 숫자 묶음만 신경 써요.
- **안전성**: `T`라고 적힌 매개변수는 부르는 쪽이 코틀린이면 컴파일러가 지켜 줘요.
- **유지보수**: 공개 함수의 매개변수를 `T`에서 `T?`로 바꾸는 것은 받아 주는 폭이 넓어지는 변화이고, 반환 타입을 `T`에서 `T?`로 바꾸는 것은 부르는 코드를 깨뜨리는 변화예요.

## 11. 확인 문제

1. `val a: String? = "글"` 다음에 `val b: String = a`는 될까요? `a`가 `val`이라는 점이 답에 영향을 줄까요?
2. `List<String>?`인 `names`의 개수를 구하는데, 목록이 없으면 0으로 하고 싶어요. 지금까지 배운 것만으로 써 보세요.
3. `Boolean?`인 `isAdult`로 `if (isAdult != false) showContent()`라고 썼어요. 나이를 모르는 사람에게는 어떤 일이 생길까요?

> [!example]- 🧩 정답과 해설
> 1. 안 돼요. 선언할 때 `String?`라고 **적었으니** 컴파일러는 그 약속대로 다뤄요. 넣은 글자가 null이 아니라는 것도, `val`이라는 것도 답을 바꾸지 않아요. 꼭 있는 값이라면 애초에 물음표를 빼는 것이 답이에요. (선언한 뒤 **다음 줄에서** null이 아닌 값을 넣으면 그때는 컴파일러가 기억해 줘요. [[11-04_스마트_캐스트|스마트 캐스트]]의 규칙이에요.)
> 2. `if (names == null) 0 else names.size`예요. 다음 노트에서 `names?.size ?: 0`으로 줄여요. `names.orEmpty().size`도 돼요.
> 3. 내용이 보여요. `null != false`는 참이에요. "모르면 막는다"가 맞는 일이라면 `isAdult == true`로 써요.

## 12. 핵심 정리

`T?`는 `T`의 값 또는 null을 담는 타입이고, 물음표가 없는 `T`에는 null이 들어갈 수 없어요. `T`는 `T?`의 서브타입이라 그대로 넣을 수 있지만, 반대로 가려면 null이 아닌지 확인해야 해요. 물음표가 붙은 자리에 따라 원소가 없을 수 있는지, 목록이 없을 수 있는지가 달라져요. null이 아닌 것과 내용이 있는 것은 다른 질문이에요. 오류를 없애려고 물음표를 붙이기 전에, 정말로 없을 수 있는 값인지 먼저 물어요.

## 이 개념이 쓰이는 코틀린 노트

- [[11-03_안전한_호출과_엘비스_연산자]] — `T?`를 짧게 다루기
- [[11-04_스마트_캐스트]] — 검사한 뒤의 타입
- [[11-08_null_설계_판단_기준]] — 물음표를 붙일지 정하기
