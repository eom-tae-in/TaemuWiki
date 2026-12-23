---
title: "해설: null 안전성 실습"
part: "[[11-00_null_안전성_지도]]"
type: practice
tags: [kotlin/null-safety]
---

# 해설: null 안전성 실습

연결 노트: [[11-99_null_안전성_복습|null 안전성 복습]], [[11-04_스마트_캐스트|스마트 캐스트]] · 정답 코드: `_실습/solutions/11-null-safety/src/main/kotlin/exercise/nullsafety/NullSafety.kt`

## 1. `initial`

`name?.trim()`은 `name`이 `null`이면 `null`, 아니면 앞뒤 공백을 지운 문자열이에요. 그다음 `isNullOrEmpty()`로 검사하면, 표준 함수의 계약("`false`를 반환하면 `null`이 아니다") 덕분에 아래 줄부터 `trimmed`가 `String`으로 좁혀져요.

- **흔한 오답**: `name!!.trim()` — `null`이 들어오면 예외가 나요.
- **흔한 오답**: `if (name == null) return "?"` 다음에 `name.trim().first()` — `null`은 걸렀지만, 공백만 있는 문자열에서는 `trim()` 결과가 빈 문자열이라 `first()`가 `NoSuchElementException`을 던져요. 테스트 `"   "`가 이 경우를 잡아요.

## 2. `area`

`when (shape)`의 `is` 분기마다 `shape`가 그 타입으로 좁혀지므로 `as`가 필요 없어요. `null`은 어느 `is` 분기에도 해당하지 않아 `else`로 가요.

- **다른 정답**: `if (shape is Circle) return …` 을 이어 쓰는 방식도 같은 원리예요. 분기가 둘 이상이면 `when`이 읽기 쉬워요.

## 3. `payable` — 이 실습의 핵심

`cart.coupon`은 `var` 프로퍼티라서 `if (cart.coupon != null) cart.coupon.percent`는 컴파일되지 않아요(`SMARTCAST_IMPOSSIBLE`). 지역 `val`에 한 번 읽어 두고, `?: return`으로 쿠폰이 없는 경우를 먼저 끝내요. 그 뒤의 `coupon`은 `Coupon`이에요.

- **흔한 오답**: `if (cart.coupon != null)`로 검사한 뒤 `cart.coupon!!.percent` — 컴파일은 되지만, 검사와 사용 사이에 다른 코드가 `coupon`을 `null`로 바꾸면 예외가 나요. 컴파일러가 거부한 이유(증명할 수 없음)를 실행 중의 위험으로 미룬 거예요.
- **다른 정답**: `cart.coupon?.let { cart.total * (100 - it.percent) / 100 } ?: cart.total`

## 4. `parsePort`

`?.`를 이어 붙이면 중간에 `null`이 나오는 순간 전체가 `null`이 되고, `?: return null`이 그 경우를 끝내요. 그 아래에서 `number`는 `Int`예요. 범위 검사는 `in 1..65535`로 써요.

- **흔한 오답**: `if (text == null) return null` 다음에 `text.trim().toInt()` — 숫자가 아니면 `NumberFormatException`이 나요. 실패할 수 있는 변환에는 `toIntOrNull()`을 써요.

## 5. `averageScore`

`orEmpty()`가 "목록이 없음"을 빈 목록으로 바꾸고, `mapNotNull`이 읽지 못한 것을 버려요. 남은 것이 없으면 null을 돌려줘요. "점수를 모름"과 "평균 0점"은 다른 답이니까요. 테스트의 `listOf("0", null)`이 그 차이를 확인해요.

- **흔한 오답**: `it?.toIntOrNull() ?: 0`으로 채우는 것이에요. 결석한 사람이 0점이 되어 평균이 내려가요.
- **흔한 오답**: 빈 목록을 확인하지 않는 것이에요. `emptyList<Int>().average()`는 `NaN`이라 예외 없이 이상한 값이 화면까지 가요.

## 6. `signUp`

빠진 칸을 **다 모은 뒤에** 정해요. `"이름".takeIf { name.isEmpty() }`는 비어 있으면 `"이름"`, 아니면 null이고, `listOfNotNull`이 있는 것만 모아요.

- **흔한 오답**: `form.name?.trim()?.takeIf { it.isNotEmpty() } ?: return Missing(listOf("이름"))`을 차례로 쓰는 것이에요. 사용자는 이름을 고친 다음에야 이메일도 빠졌다는 것을 알게 돼요.
- 결과가 `SignUpResult?`였다면 화면은 "다시 확인해 주세요"밖에 말할 수 없어요. 이유가 필요한 자리에서 null 대신 `sealed`를 쓰는 까닭이에요.
