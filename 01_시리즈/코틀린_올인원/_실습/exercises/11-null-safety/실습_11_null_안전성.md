---
title: "실습: null 안전성"
part: "[[11-00_null_안전성_지도]]"
type: practice
tags: [kotlin/null-safety]
---

# 실습: null 안전성

- **연결 노트**: [[11-99_null_안전성_복습|null 안전성 복습]], [[11-04_스마트_캐스트|스마트 캐스트]]
- **학습 목표**: `!!`와 `as` 없이, 스마트 캐스트·`?.`·`?:`·조기 반환으로 `null`과 타입 검사를 처리할 수 있어요
- **예상 시간**: 30분

## 문제

`_실습/exercises/11-null-safety/src/main/kotlin/exercise/nullsafety/NullSafety.kt`의 `TODO()` 여섯 개를 채워 테스트를 통과시켜요. 명령은 시리즈 폴더에서 실행해요.

```bash
_examples/gradlew -p _실습 :11-null-safety:test
```

| 문제 | 연습하는 것 | 노트 |
|---|---|---|
| 1. `initial` | 공백까지 확인하고 일찍 돌려주기 | [[11-02_nullable_타입\|11-02]] |
| 2. `area` | `when`과 스마트 캐스트 | [[11-04_스마트_캐스트\|11-04]] |
| 3. `payable` | `var` 프로퍼티를 지역 `val`에 담기 | [[11-04_스마트_캐스트\|11-04]] |
| 4. `parsePort` | `?.`를 잇고 `?: return`으로 끝내기 | [[11-03_안전한_호출과_엘비스_연산자\|11-03]] |
| 5. `averageScore` | 목록 속의 null, 없음과 0의 구별 | [[11-06_제네릭과_nullability\|11-06]] |
| 6. `signUp` | 이유를 담은 결과 | [[11-08_null_설계_판단_기준\|11-08]] |

## 규칙

- `!!`와 `as`를 쓰지 않아요. (검사 도구가 잡지는 않아요. 스스로 지켜 봐요.)
- 3번 문제의 `Cart.coupon`이 `var` 프로퍼티라는 점에 주의해요.

## 힌트

> [!example]- 💡 힌트 1
> `if (x.isNullOrEmpty()) return …`처럼 `isNullOrEmpty()`가 `false`를 돌려준 경로에서는, 컴파일러가 `x`를 `String`으로 다뤄요.

> [!example]- 💡 힌트 3
> `if (cart.coupon != null) cart.coupon.percent`가 왜 컴파일되지 않는지 [[11-04_스마트_캐스트|스마트 캐스트]] 9절을 봐요. 지역 `val`이 해법이에요.

> [!example]- 💡 힌트 5
> 빈 목록의 `average()`는 예외도 null도 아닌 `NaN`이에요. 평균을 내기 전에 확인할 것이 하나 있어요.

> [!example]- 💡 힌트 6
> 빠진 칸을 하나씩 확인하며 바로 돌려주면 첫 번째 것만 알려 주게 돼요. 먼저 다 모은 다음에 정해요.

## 정답

[[해설_11_null_안전성]]에 있어요. 먼저 스스로 풀어 봐요.
