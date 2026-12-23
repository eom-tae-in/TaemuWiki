---
id: "09-02"
title: val과 var
part: "[[09-00_기본_문법과_제어_흐름_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[02-01_변수와_메모리]]"
  - "[[09-01_프로그램의_기본_구조]]"
related:
  - "[[02-02_값과_참조]]"
  - "[[11-05_lateinit과_지연_초기화]]"
  - "[[14-01_프로퍼티와_접근자]]"
  - "[[18-01_컬렉션_계층과_읽기_전용]]"
aliases: [val, var, 코틀린 변수 선언, 재할당, const val]
viz: [found-references]
examples:
  - _examples/core/src/commonMain/kotlin/core/basics/ValVar.kt
  - _examples/core/src/compileErrors/kotlin/core/basics/ValVarRules.kt
sources:
  - kotlin-docs:basic-syntax
  - kotlin-docs:properties
  - kotlin-docs:coding-conventions
  - kotlin-spec:declarations
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/basics]
---

# 09-02. val과 var — 이름표를 다시 붙일 수 있는가

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[02-01_변수와_메모리|변수와 메모리]]에서 변수가 값이나 참조를 담는 자리라는 것을 봤어요.
> **이 노트**는 코틀린에서 그 자리를 만드는 두 단어, `val`과 `var`를 다뤄요. 언제 값을 넣어야 하는지, 왜 `val`을 기본으로 쓰는지, `val`이 **막아 주지 않는 것**은 무엇인지가 핵심이에요.
> **다음**은 [[09-03_기본_타입|기본 타입]]에서 그 자리에 담을 값의 종류를 봐요.
>
> 이 노트의 목표
> 1. `val`과 `var` 중 무엇을 쓸지 이유를 대며 고를 수 있어요.
> 2. "선언은 먼저, 값은 나중에"가 언제 허용되는지 설명할 수 있어요.
> 3. `val`로 선언한 목록의 내용이 바뀔 수 있는 이유를 말할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

200줄짜리 함수의 끝에서 `total`이 이상한 값이에요. `total`이 `var`라면 200줄을 모두 읽으며 누가 바꿨는지 찾아야 해요. `val`이라면 선언한 한 줄만 보면 돼요.

`val`은 "이 이름은 다시 바뀌지 않아요"라는 약속이고, 컴파일러가 지켜 줘요. 읽는 사람이 기억할 것이 하나 줄어드는 거예요. 이런 이름이 열 개면 차이는 꽤 커요.

## 2. 직관

상자에 이름표를 붙인다고 해 봐요.

- **`val`** 은 **한 번 붙이면 떼지 못하는 이름표**예요.
- **`var`** 는 **떼었다 다른 상자에 붙일 수 있는 이름표**예요.

둘 다 **상자 안**에 대해서는 아무 말도 하지 않아요. 떼지 못하는 이름표가 붙은 상자라도 뚜껑이 열려 있으면 물건을 더 넣을 수 있어요. 이 차이가 이 노트에서 가장 많이 헷갈리는 부분이에요.

## 3. 정확한 정의

- **`val`**: 값을 **한 번만** 넣을 수 있는 이름을 만들어요. 읽기 전용이에요.
- **`var`**: 값을 여러 번 바꿔 넣을 수 있는 이름을 만들어요. 넣는 값의 타입은 처음 정해진 것과 맞아야 해요.
- **초기화(initialization)**: 처음 값을 넣는 일이에요.
- **재할당(reassignment)**: 이미 값이 있는 `var`에 다른 값을 넣는 일이에요.
- **`const val`**: 컴파일할 때 값이 정해지는 상수예요. 최상위나 `object` 안에서, 기본 타입과 `String`에만 쓸 수 있어요.

> [!quote] 📜 명세 — [공식 문서 · 기본 문법 · 변수](https://kotlinlang.org/docs/basic-syntax.html)
> 지역 변수는 선언과 초기화를 나눌 수 있지만, 초깃값이 없으면 타입을 적어야 해요. 그리고 읽기 전에 값이 들어 있어야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 진짜 이름표는 하나의 상자에 하나씩 붙지만, 코틀린에서는 **여러 이름이 같은 상자를 가리킬 수 있어요.** 그래서 내 `val`로는 아무것도 바꾸지 않았는데, 다른 이름을 통해 내용이 바뀔 수 있어요(5절).

## 4. 가장 작은 예제

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#basic"
fun cartTotal(): Int {
    val unitPrice = 3_000
    var total = 0
    total += unitPrice * 2
    total += unitPrice
    return total
}
```

`unitPrice`는 정해지면 바뀔 일이 없어서 `val`이에요. `total`은 더해 가며 커지니 `var`예요. 결과는 9,000이에요.

타입은 적지 않았지만 없는 것이 아니에요. 컴파일러가 `3_000`을 보고 `Int`라고 정했어요([[10-03_타입_추론|타입 추론]]). `total = "구천 원"`처럼 다른 타입을 넣으면 오류가 나요.

## 5. 실행 과정 따라가기

**① 값을 나중에 넣는 `val`.** `val`이라고 해서 선언하는 줄에서 바로 값을 넣어야 하는 것은 아니에요. **읽기 전에, 어느 길로 오든, 한 번씩** 넣으면 돼요.

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#deferred"
fun shippingLabel(total: Int): String {
    val fee: Int
    if (total >= 30_000) {
        fee = 0
    } else {
        fee = 3_000
    }
    return "배송비 ${fee}원"
}
```

컴파일러는 실행 경로를 따라가며 확인해요.

| 지점 | 30,000원 이상인 길 | 아닌 길 |
|---|---|---|
| `val fee: Int` | 아직 없음 | 아직 없음 |
| 갈래 안 | 0을 넣음 | 3000을 넣음 |
| `return` | 값이 있음 ✓ | 값이 있음 ✓ |

한쪽 갈래를 빠뜨리면 `return`에 도착했을 때 값이 없는 길이 생겨서 컴파일 오류가 나요. 실제로는 `if`가 값을 주는 식이라는 점을 이용해 더 짧게 써요([[09-06_if와_when|if와 when]]).

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#as-expression"
fun shippingLabelShort(total: Int): String {
    val fee = if (total >= 30_000) 0 else 3_000
    return "배송비 ${fee}원"
}
```

**② `val`인데 내용이 바뀌는 경우.** 두 함수의 마지막 결과를 예상해 보세요.

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#read-only-view"
fun viewAfterAdding(): List<String> {
    val cart = mutableListOf("라테")
    val view: List<String> = cart
    cart.add("쿠키")
    return view
}

fun copyAfterAdding(): List<String> {
    val cart = mutableListOf("라테")
    val snapshot = cart.toList()
    cart.add("쿠키")
    return snapshot
}
```

- `viewAfterAdding()`은 `[라테, 쿠키]`예요. `cart`와 `view`는 **같은 목록**을 가리키는 두 이름이라서, `cart`로 넣은 쿠키가 `view`에서도 보여요.
- `copyAfterAdding()`은 `[라테]`예요. `toList()`가 그 순간의 내용을 **새 목록**으로 베꼈어요.

`List<String>` 타입인 `view`로는 내용을 바꿀 수 없어요. 하지만 이것은 "나는 바꾸지 않을게요"이지 "아무도 바꾸지 못해요"가 아니에요. 아래 시각화의 네 번째 시나리오가 이 차이를 보여 줘요.

> [!viz] V01 · 변수와 객체 참조의 연결
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/found-references/)
> **학습 목표**: 함수를 부를 때마다 지역 변수를 담는 프레임이 생겼다 사라지고, 객체는 그것을 가리키는 참조가 있는 동안 남으며, 두 변수가 같은 객체를 가리키면 한쪽의 변경이 다른 쪽에서도 보이고, val은 참조를 고정할 뿐 객체 변경은 막지 않는다는 것을 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 4개 · 20단계)
> > **① 함수 호출과 프레임**
> > 1. totalArea()가 시작돼요. 호출 스택에 totalArea의 프레임이 생기고, 지역 변수 a와 b의 자리가 있어요. (VariablesAndMemory.kt 12행)
> > 2. area(2, 3)을 불러요. totalArea의 프레임 위에 area의 새 프레임이 쌓이고, 매개변수 width=2, height=3이 들어가요. (VariablesAndMemory.kt 7·13행)
> > 3. area의 지역 변수 result에 6이 들어가요. 이 result는 area의 프레임 안에만 있어요. (VariablesAndMemory.kt 8·13행)
> > 4. area가 6을 돌려주고 끝나요. area의 프레임은 사라지고, 돌려받은 값 6이 a에 들어가요. (VariablesAndMemory.kt 13행)
> > 5. area(4, 5)를 불러요. 앞의 프레임과는 다른, 새 프레임이 생겨요. result도 새로 생겨요. (VariablesAndMemory.kt 7·14행)
> >     - 🔮 두 번째 area 호출에서 result는 처음에 무엇일까요? → **아직 없어요. 새 프레임의 새 변수예요**. 지역 변수는 호출마다 새 프레임에 새로 생겨요. 첫 번째 호출의 프레임은 이미 사라졌어요.
> > 6. result에 20이 들어가요. (VariablesAndMemory.kt 8·14행)
> > 7. area가 20을 돌려주고 프레임이 사라져요. b에 20이 들어가요. (VariablesAndMemory.kt 14행)
> > 8. totalArea가 a + b = 26을 돌려주고, totalArea의 프레임도 사라져요. (VariablesAndMemory.kt 15행)
> >
> > **② 객체는 프레임 밖에**
> > 1. useBox()가 시작되고 makeBox()를 불러요. (VariablesAndMemory.kt 28행)
> > 2. Box(1)로 객체를 만들어요. 객체는 프레임 밖(힙)에 생기고, 변수 box에는 그 객체로 가는 참조(화살표)가 들어가요. (VariablesAndMemory.kt 23·28행)
> > 3. makeBox가 box의 참조를 돌려주고 끝나요. makeBox의 프레임은 사라지지만, mine이 같은 객체를 가리키므로 객체는 남아요. (VariablesAndMemory.kt 24·28행)
> >     - 🔮 makeBox가 끝나면 Box 객체는 어떻게 될까요? → **mine이 가리키고 있어서 남아요**. 프레임에 있던 것은 객체가 아니라 객체로 가는 참조예요. 참조를 돌려받은 mine이 객체를 계속 가리켜요.
> > 4. mine.count += 1로 객체의 count를 2로 바꿔요. 바뀌는 것은 힙의 객체예요. (VariablesAndMemory.kt 29행)
> > 5. mine.count인 2를 돌려줘요. useBox가 끝나 이 객체를 가리키는 참조가 하나도 남지 않으면, 객체는 나중에 정리될 수 있어요(가비지 컬렉션). (VariablesAndMemory.kt 30행)
> >
> > **③ 두 변수, 한 객체**
> > 1. Box(10)을 만들고 first가 그 객체를 가리켜요. (VariablesAndMemory.kt 36행)
> > 2. second = first는 객체를 복사하지 않아요. 같은 객체로 가는 참조가 하나 더 생겨요. 화살표 두 개가 한 객체를 가리켜요. (VariablesAndMemory.kt 37행)
> > 3. second.count = 99로 객체를 바꿔요. (VariablesAndMemory.kt 38행)
> >     - 🔮 second.count를 99로 바꾼 뒤 first.count는 얼마일까요? → **99**. first와 second는 같은 객체를 가리켜요. 객체가 하나뿐이므로 어느 이름으로 보든 99예요.
> > 4. first.count와 second.count는 둘 다 99예요. 이름은 둘, 객체는 하나예요. (VariablesAndMemory.kt 39행)
> >
> > **④ val이 고정하는 것** — 마지막 단계의 코드는 컴파일되지 않아요. 오류는 실제 컴파일 결과예요.
> > 1. val box가 Box(1) 객체를 가리켜요. val은 "box가 이 객체를 가리킨다"는 연결을 고정해요. (VariablesAndMemory.kt 45행)
> > 2. box.count = 5는 돼요. 화살표는 그대로이고, 화살표 끝의 객체 내용만 바뀌어요. (VariablesAndMemory.kt 46행)
> >     - 🔮 box는 val인데, box.count = 5는 컴파일될까요? → **돼요. val은 참조만 고정해요**. val이 막는 것은 box에 다른 참조를 다시 넣는 것이에요. box가 가리키는 객체의 프로퍼티(count는 var)를 바꾸는 것은 막지 않아요.
> > 3. 반면 val 변수에 다른 객체의 참조를 다시 넣으려고 하면 컴파일러가 거부해요. 실제 오류: VAL_REASSIGNMENT — 'val' cannot be reassigned. (VariablesAndMemory.kt 11행)
> >
> > 호출 스택(프레임)과 힙(객체)으로 나눠 그린 개념 모델이에요. 언어가 보장하는 것은 변수·참조·객체 사이의 관계이고, 실제로 메모리의 어디에 어떻게 놓이는지는 플랫폼과 컴파일러가 정해요. 각 단계의 값은 VariablesAndMemoryTest가 확인해요.

## 6. 내부에서는

**지역 `val`은 실행할 때 비용이 들지 않아요.** "다시 넣지 않는다"는 약속은 컴파일러가 번역하면서 확인하고 끝나요. 실행할 때 매번 검사하는 것이 아니에요.

**`val`은 "읽기 전용"이지 "늘 같은 값"이 아니에요.** 클래스의 `val`은 읽을 때마다 계산하게 만들 수도 있어요.

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#changing-val"
class Clock(private val readings: List<Int>) {
    private var index = 0
    val now: Int
        get() = readings[index++]
}

fun readTwice(clock: Clock): Pair<Int, Int> = Pair(clock.now, clock.now)
```

`now`는 `val`이지만 읽을 때마다 `get()`이 실행되어 다른 값이 나와요. `readTwice(Clock(listOf(1, 2)))`의 결과는 `(1, 2)`예요. 이런 프로퍼티는 [[14-01_프로퍼티와_접근자|프로퍼티와 접근자]]에서 다뤄요. **지역 변수**인 `val`에는 이런 일이 없어요.

**`const val`은 값이 코드에 새겨져요.**

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#const"
const val MAX_CART_SIZE = 20
val supportedCoupons = listOf("WELCOME", "SPRING")
```

컴파일러는 `MAX_CART_SIZE`를 쓰는 자리에 `20`을 바로 넣어요. 그래서 실행해 봐야 아는 값, 예를 들어 내가 만든 함수의 결과나 목록에는 쓸 수 없어요.

## 7. 다른 개념과의 관계

- **[[02-02_값과_참조|값과 참조]]**: "이름이 고정됐다"와 "내용이 고정됐다"가 다른 이유예요.
- **[[18-01_컬렉션_계층과_읽기_전용|컬렉션 계층과 읽기 전용]]**: `List`와 `MutableList`를 나눈 이유와 한계를 다뤄요.
- **[[11-05_lateinit과_지연_초기화|lateinit과 지연 초기화]]**: 클래스의 프로퍼티에서 값을 나중에 넣는 방법이에요.
- **[[11-04_스마트_캐스트|스마트 캐스트]]**: `val`이면 null 검사 결과를 컴파일러가 믿어 줘요. `val`을 쓰는 또 하나의 실용적인 이유예요.

## 8. 실전 판단 기준과 대안

**`val`로 시작하고, 필요할 때만 `var`로 바꿔요.** 공식 [코딩 규칙](https://kotlinlang.org/docs/coding-conventions.html)도 초기화한 뒤 바꾸지 않는 이름은 `val`로 선언하라고 해요. IDE는 바꾸지 않는 `var`를 찾아 알려 줘요.

| 상황 | 권장 |
|---|---|
| 계산 결과에 이름 붙이기 | `val` |
| 합계·횟수처럼 쌓아 가는 값 | 짧은 함수 안의 `var`, 또는 `sum()` 같은 함수 |
| 조건에 따라 다른 값 | `val x = if …` / `when …` |
| 프로그램 전체에서 같은 숫자·문자열 | `const val` |
| 내용이 바뀌는 목록 | `val list = mutableListOf(…)`. `var`와 `mutableListOf`를 함께 쓰지 않아요 |

마지막 줄은 바꾸는 길을 **하나로** 줄이라는 뜻이에요. `var list = mutableListOf(…)`는 목록을 갈아 끼울 수도, 내용을 바꿀 수도 있어서 추적할 것이 두 배예요.

**`var`를 `val`로 바꾸는 연습.** 아래 두 함수는 같은 결과를 줘요.

```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#var-to-val"
fun membershipWithVar(points: Int): String {
    var grade = "일반"
    if (points >= 1_000) grade = "우수"
    if (points >= 5_000) grade = "최우수"
    return grade
}

fun membershipWithVal(points: Int): String {
    val grade = when {
        points >= 5_000 -> "최우수"
        points >= 1_000 -> "우수"
        else -> "일반"
    }
    return grade
}
```

위의 것은 "일반이었다가, 우수였다가, 최우수"로 값이 변하는 것을 머릿속에서 따라가야 해요. 아래의 것은 조건마다 답이 하나예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`val`은 상수다."** 상수는 `const val`이에요. `val`은 실행할 때 정해지고, 함수를 부를 때마다 다른 값일 수 있어요.

**오해 2 — "`val`로 선언했으니 안전하게 나눠 써도 된다."** 가리키는 객체가 바뀔 수 있는 것이라면 안전하지 않아요. 밖으로 넘길 때는 `toList()`로 베끼거나, 처음부터 바뀌지 않는 타입을 써요.

**오해 3 — "`for`의 변수는 `var`다."** `for (item in items)`의 `item`은 돌 때마다 새로 생기는 읽기 전용 이름이에요. 안에서 다시 넣을 수 없어요([[09-07_반복문과_범위|반복문과 범위]]).

컴파일러가 막아 주는 실수를 모아 봤어요.

```kotlin title="ValVarRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/basics/ValVarRules.kt#val-rules"
fun valRules(total: Int) {
    val fee: Int
    if (total >= 30_000) fee = 0
    println(fee) // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)

    val point = 10
    point = 20 // ❌ 컴파일 오류(VAL_REASSIGNMENT)

    var count = 0
    count = "세 개" // ❌ 컴파일 오류(ASSIGNMENT_TYPE_MISMATCH)

    val later // ❌ 컴파일 오류(VARIABLE_WITH_NO_TYPE_NO_INITIALIZER)
}
```

> [!warning] ⚠️ 함정
> **안쪽에서 같은 이름을 다시 선언하면 바깥의 값은 그대로예요.** `var total = 0` 아래의 `if { val total = 100 }`은 바깥의 `total`을 바꾸는 것이 아니라, 중괄호 안에서만 사는 **새 이름**을 만들어요. Kotlin 2.4.21의 컴파일러는 이 모양에 경고도 하지 않아서 눈으로 찾아야 해요. 값을 바꾸려던 것이면 `val`을 지워요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `val`이냐 `var`냐로 빨라지지 않아요. 베끼는 `toList()`는 원소 수만큼 일을 하니, 큰 목록을 반복해서 베끼고 있지 않은지만 봐요.
- **안전성**: 여러 스레드가 함께 쓰는 `var`는 값이 사라지거나 옛 값이 보일 수 있어요. 바뀌지 않는 값은 이 문제에서 자유로워요([[04-05_공유_상태와_경쟁_조건|공유 상태와 경쟁 조건]]).
- **유지보수**: 이름에 단위와 뜻을 담아요. `val f`보다 `val shippingFee`가, 값이 바뀌지 않는다는 약속과 함께일 때 더 큰 힘을 내요.

## 11. 확인 문제

1. 아래 함수의 결과는 무엇일까요?

   ```kotlin title="ValVar.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/ValVar.kt#val-quiz"
   fun valQuiz(): String {
       val numbers = mutableListOf(1, 2)
       var current = numbers
       current.add(3)
       current = mutableListOf(9)
       current.add(10)
       return "$numbers / $current"
   }
   ```
2. `val fee: Int` 뒤에 `if (member) fee = 0`만 있고 `else`가 없어요. `println(fee)`는 왜 오류일까요? 회원이 아닌 경우는 없다는 것을 나는 아는데도요.
3. `const val START = today()`가 안 되는 이유는 무엇일까요? 어떻게 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. `[1, 2, 3] / [9, 10]`이에요. 처음에 `current`와 `numbers`는 같은 목록을 가리켜서 `add(3)`이 양쪽에서 보여요. 그다음 `current`에 **새 목록**을 넣으면서 둘은 갈라졌고, `add(10)`은 새 목록에만 들어가요. `numbers`는 `val`이라 끝까지 처음 목록을 가리켜요.
> 2. 컴파일러는 `member`가 거짓인 길도 있다고 봐요. 그 길에서는 `fee`에 값이 없어요. 내가 아는 사실을 코드로 적어야 해요. `else`에서 값을 정하거나, 있을 수 없는 일이면 `error("…")`로 멈춰요.
> 3. `const val`은 컴파일할 때 값이 정해져야 하는데 함수는 실행해야 결과가 나와요. `const`를 떼고 `val START = today()`로 써요.

## 12. 핵심 정리

`val`은 값을 한 번만 넣는 이름이고 `var`는 바꿔 넣을 수 있는 이름이에요. `val`을 기본으로 쓰면 값이 어디서 정해졌는지 한 곳만 보면 돼요. 선언과 초기화를 나눌 수 있지만, 읽기 전에 어느 실행 경로로 오든 값이 들어 있어야 해요. `val`이 고정하는 것은 이름이지 객체의 내용이 아니라서, 바뀌면 안 되는 목록은 베끼거나 바뀌지 않는 타입을 써요. 컴파일할 때 정해지는 상수는 `const val`로 선언해요.

## 이 개념이 쓰이는 코틀린 노트

- [[11-04_스마트_캐스트]] — `val`이라서 가능한 타입 좁히기
- [[14-01_프로퍼티와_접근자]] — 클래스 안의 `val`과 `var`
- [[18-01_컬렉션_계층과_읽기_전용]] — 읽기 전용과 불변의 차이
