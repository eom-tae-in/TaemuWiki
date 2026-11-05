---
title: "실습: 스마트 캐스트"
part: "[[11-00_null_안전성_지도]]"
type: practice
tags: [kotlin/null-safety]
---

# 실습: 스마트 캐스트

- **연결 문서**: [[11-04_스마트_캐스트|스마트 캐스트]]
- **학습 목표**: `!!`와 `as` 없이, 스마트 캐스트·`?.`·`?:`·조기 반환으로 `null`과 타입 검사를 처리해요
- **예상 시간**: 20분

## 문제

`_실습/exercises/11-null-safety/src/main/kotlin/exercise/nullsafety/NullSafety.kt`의 `TODO()` 네 개를 채워 테스트를 통과시키세요. 명령은 시리즈 폴더에서 실행해요.

```bash
_examples/gradlew -p _실습 :11-null-safety:test
```

## 규칙

- `!!`와 `as`를 쓰지 않아요. (검사 도구가 잡지는 않아요. 스스로 지켜 보세요.)
- 3번 문제의 `Cart.coupon`이 `var` 프로퍼티라는 점에 주의하세요.

## 힌트

> [!example]- 💡 힌트 1
> `if (x.isNullOrEmpty()) return …`처럼 `isNullOrEmpty()`가 `false`를 돌려준 경로에서는, 컴파일러가 `x`를 `String`으로 다뤄요.

> [!example]- 💡 힌트 3
> `if (cart.coupon != null) cart.coupon.percent`가 왜 컴파일되지 않는지 [[11-04_스마트_캐스트|스마트 캐스트]] §9를 보세요. 지역 `val`이 해법이에요.

## 정답

[[해설_11_null_안전성]]에 있어요. 먼저 스스로 풀어 보세요.
