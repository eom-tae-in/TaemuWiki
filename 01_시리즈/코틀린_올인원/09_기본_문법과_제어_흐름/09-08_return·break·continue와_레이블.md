---
id: "09-08"
title: return·break·continue와 레이블
part: "[[09-00_기본_문법과_제어_흐름_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[09-07_반복문과_범위]]"
  - "[[03-03_함수와_스코프]]"
related:
  - "[[12-05_람다_표현식]]"
  - "[[17-03_비지역_반환]]"
  - "[[19-03_Nothing과_사전_조건_검사]]"
aliases: [코틀린 break, continue, 레이블, 지역 반환, 람다에서 return]
examples:
  - _examples/core/src/commonMain/kotlin/core/basics/Jumps.kt
  - _examples/core/src/compileErrors/kotlin/core/basics/JumpRules.kt
sources:
  - kotlin-docs:returns
  - kotlin-docs:whatsnew22
  - kotlin-docs:inline-functions
  - kotlin-spec:expressions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/basics]
---

# 09-08. return·break·continue와 레이블 — 어디까지 나갈지 말하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[09-07_반복문과_범위|반복문과 범위]]에서 처음부터 끝까지 도는 반복을 배웠어요.
> **이 노트**는 중간에 나가는 세 가지 말, `return`·`break`·`continue`예요. 셋의 차이는 **어디까지 나가느냐**뿐이에요. 람다 안의 `return`이 왜 다르게 보이는지도 여기서 처음 만나요.
> **다음**은 [[09-99_기본_문법과_제어_흐름_복습|기본 문법과 제어 흐름 복습]]에서 이 파트를 한 번에 정리해요.
>
> 이 노트의 목표
> 1. 세 가지 점프가 각각 어디로 가는지 그림으로 그릴 수 있어요.
> 2. 겹친 반복에서 바깥까지 나가는 두 가지 방법을 비교할 수 있어요.
> 3. `forEach` 안에서 `return`과 `return@forEach`의 결과를 예상할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

10만 줄짜리 파일에서 "오류"라는 글자를 찾는데 첫 줄에서 발견했어요. 나머지 99,999줄을 더 읽을 이유가 없어요. 반대로 빈 줄은 건너뛰고 싶지만 읽기는 계속하고 싶고요.

반복문을 `var found = false`와 `if (!found)`로 감싸도 되지만, 코드가 금방 복잡해져요. "여기서 그만"과 "이번 것만 건너뛰기"를 바로 말하는 문법이 있으면 의도가 드러나요.

## 2. 직관

건물 안에서 회의를 하고 있다고 해 봐요. 회의(반복)에서 안건을 하나씩 다뤄요.

- **`continue`** 는 "이 안건은 넘어가고 **다음 안건**으로"예요.
- **`break`** 는 "**회의를 끝내고** 회의실에서 나가자"예요. 건물에는 아직 있어요.
- **`return`** 은 "**건물에서 나가자**"예요. 회의가 몇 개 겹쳐 있든 다 끝나요.
- **레이블**은 회의실 문에 붙인 이름이에요. 회의 안에 작은 회의가 있을 때 "3층 회의를 끝내자"라고 **어느 회의인지** 말할 수 있어요.

## 3. 정확한 정의

| 말 | 나가는 곳 | 다음에 실행되는 것 |
|---|---|---|
| `continue` | 가장 가까운 반복의 **이번 차례** | 다음 차례 |
| `break` | 가장 가까운 **반복** | 반복문 다음 줄 |
| `return` | 가장 가까운 **함수** | 그 함수를 부른 곳 |
| `continue@이름`, `break@이름` | 그 이름의 반복 | 위와 같음 |
| `return@이름` | 그 이름의 람다나 함수 | 그것을 부른 곳 |

- **레이블(label)**: `outer@ for (…)`처럼 식 앞에 `이름@`을 붙인 표시예요.

> [!quote] 📜 명세 — [공식 문서 · 반환과 점프](https://kotlinlang.org/docs/returns.html)
> 세 가지 모두 더 큰 식의 일부로 쓸 수 있는 **식**이고, 타입은 `Nothing`이에요. 그래서 `val name = input ?: return` 같은 표현이 가능해요.

> [!tip] 🧩 비유가 깨지는 지점
> 건물의 비유에서 `return`은 늘 건물 밖으로 나가는 것이지만, **람다도 작은 방처럼 보여서** 헷갈려요. `forEach { return }`은 람다를 끝내는 것이 아니라 람다를 **둘러싼 함수**를 끝내요. 방만 나가려면 `return@forEach`라고 방 이름을 대야 해요.

## 4. 가장 작은 예제

숫자가 적힌 줄만 더하다가 "끝"을 만나면 멈춰요.

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#break-continue"
fun sumUntilStop(lines: List<String>): Int {
    var sum = 0
    for (line in lines) {
        if (line == "끝") break
        val number = line.toIntOrNull() ?: continue
        sum += number
    }
    return sum
}
```

`["10", "빈칸", "20", "끝", "100"]`을 넣으면 30이에요.

| 줄 | 일어나는 일 | `sum` |
|---|---|---|
| `10` | 더해요 | 10 |
| `빈칸` | 숫자가 아니라 `null` → `continue` | 10 |
| `20` | 더해요 | 30 |
| `끝` | `break`. 반복을 끝내고 `return sum`으로 | 30 |
| `100` | 도착하지 않아요 | 30 |

`line.toIntOrNull() ?: continue`는 "숫자면 `number`에 담고, 아니면 다음 줄로"예요. 이 줄 아래에서 `number`는 `null`이 아닌 `Int`예요.

## 5. 실행 과정 따라가기

**① 겹친 반복에서 나가기.** 더해서 `target`이 되는 두 수를 찾아요. 찾은 순간 **두 반복을 다** 끝내야 해요.

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#labels"
fun firstPairWithSum(numbers: List<Int>, target: Int): Pair<Int, Int>? {
    var found: Pair<Int, Int>? = null
    outer@ for (first in numbers.indices) {
        for (second in first + 1..<numbers.size) {
            if (numbers[first] + numbers[second] == target) {
                found = Pair(first, second)
                break@outer
            }
        }
    }
    return found
}
```

레이블 없이 `break`만 쓰면 안쪽 반복만 끝나고, 바깥 반복은 `first`를 바꿔 계속 돌아요. 뒤에 다른 짝이 있으면 `found`가 덮어써져서 첫 번째가 아닌 답이 나와요. `break@outer`가 바깥까지 끝내요.

**② 함수로 나누면 레이블이 필요 없어요.**

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#return-instead"
fun firstPairWithReturn(numbers: List<Int>, target: Int): Pair<Int, Int>? {
    for (first in numbers.indices) {
        for (second in first + 1..<numbers.size) {
            if (numbers[first] + numbers[second] == target) return Pair(first, second)
        }
    }
    return null
}
```

찾는 일만 하는 함수라면 `return`이 두 반복을 한 번에 끝내고 답까지 들고 나와요. `var found`도 사라졌어요. 두 함수는 같은 결과를 줘요. **레이블이 필요해 보이면 먼저 함수로 나눌 수 있는지** 생각해요.

**③ 람다 안의 `return`.**

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#lambda-returns"
fun skipThree(numbers: List<Int>): List<Int> {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 3) return@forEach
        seen += it
    }
    return seen
}

fun stopAtThree(numbers: List<Int>): List<Int> {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 3) return seen
        seen += it
    }
    return seen + 100
}
```

| 부른 것 | 결과 | 3을 만났을 때 |
|---|---|---|
| `skipThree([1, 2, 3, 4])` | `[1, 2, 4]` | 람다의 이번 호출만 끝나요. `continue`와 비슷해요 |
| `stopAtThree([1, 2, 3, 4])` | `[1, 2]` | **함수 전체**가 끝나요. 마지막 줄의 `+ 100`도 실행되지 않아요 |
| `stopAtThree([1, 2])` | `[1, 2, 100]` | 3이 없어서 끝까지 가요 |

## 6. 내부에서는

**왜 `forEach` 안에서는 바깥 함수까지 나갈 수 있을까요?** `forEach`는 `inline` 함수라서, 컴파일러가 람다의 코드를 부른 자리에 **그대로 펼쳐 넣어요.** 펼친 결과는 보통의 반복문과 같으니 그 안의 `return`이 바깥 함수를 끝낼 수 있어요. 람다를 어딘가에 저장했다가 나중에 부르는 함수라면 그때는 바깥 함수가 이미 끝났을 수 있어서, 컴파일러가 막아요([[17-03_비지역_반환|비지역 반환]]).

**`break`와 `continue`도 같은 원리로 람다를 넘어요.**

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#inline-lambda"
fun totalOfValid(lines: List<String>): Int {
    var total = 0
    for (line in lines) {
        val price = line.toIntOrNull() ?: run {
            if (line == "끝") break
            continue
        }
        total += price
    }
    return total
}
```

`run`도 `inline` 함수예요. 람다 안의 `break`와 `continue`가 바깥의 `for`에 작용해요. 숫자가 아닐 때 할 일이 두 가지로 나뉘는 경우를 한 자리에 모았어요.

> [!note] 🕰️ Kotlin 2.2.0부터 — [비지역 break와 continue](https://kotlinlang.org/docs/whatsnew22.html)
> 2.1에서는 실험 기능이었고 2.2.0에서 안정 기능이 됐어요. 그 전에는 레이블을 붙인 `return`이나 변수로 돌려 써야 했어요.

**`do`–`while`의 `continue`는 조건 검사로 가요.**

```kotlin title="Jumps.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Jumps.kt#do-while-continue"
fun roundsWithContinue(): Int {
    var rounds = 0
    do {
        rounds++
        if (rounds < 3) continue
    } while (rounds < 3)
    return rounds
}
```

몸통의 처음으로 돌아가는 것이 아니라 `while (rounds < 3)`을 확인해요. 그래서 끝없이 돌지 않고 3에서 멈춰요.

## 7. 다른 개념과의 관계

- **[[12-05_람다_표현식|람다 표현식]]**: 람다의 결과는 `return`이 아니라 **마지막 식**이에요.
- **[[19-03_Nothing과_사전_조건_검사|Nothing과 사전 조건 검사]]**: "돌아오지 않는 식"의 타입 `Nothing`을 자세히 다뤄요.
- **[[18-07_정렬과_원소_조회|정렬과 원소 조회]]**: `firstOrNull { }`, `any { }`처럼 "찾으면 멈추는" 일을 대신해 주는 함수예요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 먼저 생각할 것 |
|---|---|
| 조건에 맞는 첫 원소 찾기 | `firstOrNull { }` |
| 하나라도 있는지 | `any { }` |
| 조건이 맞는 동안만 | `takeWhile { }` |
| 잘못된 원소 건너뛰기 | `filter { }`, `mapNotNull { }` |
| 도는 중 여러 일을 하며 멈추기 | `for` + `break` |
| 겹친 반복 끝내기 | 함수로 나누고 `return`. 어려우면 레이블 |
| 함수 앞부분에서 잘못된 경우 돌려보내기 | `if (…) return` |

`forEach`와 `for` 중에서는, 중간에 끝낼 일이 있으면 `for`가 읽기 쉬워요. `break`와 `continue`를 레이블 없이 쓸 수 있으니까요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`return@forEach`는 반복을 끝낸다."** 이번 차례만 끝내요. `break`가 아니라 `continue`에 가까워요. 반복을 끝내려면 `for`를 쓰거나 `firstOrNull` 같은 함수로 바꿔요.

**오해 2 — "`break`는 `if`를 빠져나온다."** `if`는 반복이 아니에요. `if` 안의 `break`는 그 `if`를 둘러싼 **반복**을 끝내요. 반복 밖에서 쓰면 컴파일 오류예요.

**오해 3 — "`return`은 함수의 마지막에 한 번만 써야 한다."** 잘못된 경우를 앞에서 돌려보내는 `return`은 오히려 본론을 읽기 쉽게 만들어요.

```kotlin title="JumpRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/basics/JumpRules.kt#jump-rules"
fun jumpRules(numbers: List<Int>) {
    for (number in numbers) {
        keep { if (number == 3) break } // ❌ 컴파일 오류(BREAK_OR_CONTINUE_JUMPS_ACROSS_FUNCTION_BOUNDARY)
        keep { return } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
    }
    break // ❌ 컴파일 오류(BREAK_OR_CONTINUE_OUTSIDE_A_LOOP)
}
```

`keep`은 받은 람다를 저장해 두는 보통 함수예요. 람다가 언제 실행될지 모르니 바깥의 반복이나 함수로 나갈 수 없어요.

> [!warning] ⚠️ 함정
> **`return` 뒤의 줄은 조용히 버려져요.** `return` 다음 줄에 계산식을 적으면, 돌려줄 값이 없는 함수에서는 `return`이 그 줄에서 끝나고 아래 식은 실행되지 않아요. 값을 돌려줄 때는 `return`과 **같은 줄**에서 식을 시작해요. 줄바꿈이 문장을 끝내는 규칙은 [[09-01_프로그램의_기본_구조|프로그램의 기본 구조]] 5절과 같아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 일찍 끝내기는 가장 쉬운 최적화예요. 찾았으면 멈춰요.
- **안전성**: 파일이나 연결을 연 뒤 중간에 `return`하면 닫는 코드를 지나칠 수 있어요. `use { }`를 쓰면 어디로 나가든 닫혀요([[19-04_자원_관리와_use|자원 관리와 use]]).
- **유지보수**: 한 반복 안에 `break`와 `continue`가 서너 개면 흐름을 따라가기 어려워요. 조건에 이름을 붙이거나 함수로 나눠요. 레이블 이름은 `outer`보다 `rows`처럼 무엇을 도는지 알려 주면 좋아요.

## 11. 확인 문제

1. `sumUntilStop(listOf("끝", "10"))`의 결과는 무엇일까요?
2. `firstPairWithSum`에서 `break@outer`를 `break`로 바꾸고 `[1, 5, 3, 3]`에서 합이 6인 짝을 찾으면 결과가 어떻게 달라질까요?
3. 아래 함수는 `[1, 2, 3]`을 받으면 무엇을 출력할까요?

   ```kotlin fragment
   numbers.forEach { if (it == 2) return; print(it) }
   print("끝")
   ```

> [!example]- 🧩 정답과 해설
> 1. **0**이에요. 첫 줄에서 바로 `break`하고 `sum`의 처음 값을 돌려줘요.
> 2. 원래는 `(0, 1)`(1 + 5)이에요. `break`로 바꾸면 안쪽만 끝나고 바깥이 계속 돌아서, 나중에 찾은 `(2, 3)`(3 + 3)이 `found`를 덮어써요. 오류 없이 답만 달라지는 실수예요.
> 3. `1`만 출력해요. `return`이 함수 전체를 끝내서 3도, `끝`도 나오지 않아요. 2만 건너뛰려면 `return@forEach`로 바꿔요. 그러면 `13끝`이에요.

## 12. 핵심 정리

`continue`는 이번 차례를, `break`는 가장 가까운 반복을, `return`은 가장 가까운 함수를 끝내요. 겹친 반복에서 바깥까지 나가려면 레이블을 붙이거나, 더 좋게는 함수로 나눠 `return`해요. `forEach` 같은 `inline` 함수의 람다에서 그냥 `return`하면 바깥 함수가 끝나고, `return@forEach`는 이번 호출만 끝내요. 세 가지 점프는 식이라서 `?: continue`처럼 값을 구하는 자리에 쓸 수 있어요. 찾고 멈추는 일은 `firstOrNull`이나 `any`가 대신해 주는지 먼저 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[12-05_람다_표현식]] — 람다의 결과와 `return`
- [[17-03_비지역_반환]] — 바깥 함수까지 나가는 원리
- [[19-03_Nothing과_사전_조건_검사]] — 돌아오지 않는 식의 타입
