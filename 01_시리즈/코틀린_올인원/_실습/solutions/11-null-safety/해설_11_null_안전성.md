---
title: "해설: 스마트 캐스트 실습"
part: "[[11-00_null_안전성_지도]]"
type: practice
tags: [kotlin/null-safety]
---

# 해설: 스마트 캐스트 실습

연결 문서: [[11-04_스마트_캐스트|스마트 캐스트]]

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
