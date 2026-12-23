---
title: "실습: inline 함수"
part: "[[17-00_inline_함수_지도]]"
type: practice
tags: [kotlin/inline]
---

# 실습: inline 함수

- **연결 노트**: [[17-99_inline_함수_복습|inline 함수 복습]]
- **학습 목표**: 펼쳐진 코드를 손으로 쓰고, 중간에 나가도 안전한 블록 함수를 만들고, 두 낱말을 알맞게 붙일 수 있어요
- **예상 시간**: 50분

## 문제

`_실습/exercises/17-inline/src/main/kotlin/exercise/inlining/Inlining.kt`의 여섯 문제를 풀어 테스트를 통과시켜요. 명령은 시리즈 폴더에서 실행해요.

```bash
_examples/gradlew -p _실습 :17-inline:test
```

| 문제 | 연습하는 것 | 노트 |
|---|---|---|
| 1. `ringTwiceExpanded` | 손으로 펼치기 | [[17-02_inline_함수\|17-02]] |
| 2. `firstBanned` | `return`과 `return@forEach` | [[17-03_비지역_반환\|17-03]] |
| 3. `whileOpen`, `peek` | `finally`로 지키는 뒷정리 | [[17-03_비지역_반환\|17-03]] |
| 4. `register` | `noinline` | [[17-04_noinline과_crossinline\|17-04]] |
| 5. `registerMarked` | `crossinline` | [[17-04_noinline과_crossinline\|17-04]] |
| 6. `Store` | 얇은 껍데기와 공개 API | [[17-05_inline_프로퍼티와_@PublishedApi\|17-05]], [[17-06_inline_사용_판단_기준\|17-06]] |

## 규칙

- 함수와 클래스의 이름, 그리고 테스트가 부르는 모양은 바꾸지 않아요.
- 4번과 5번은 붙어 있는 낱말을 지워 보고 어떤 오류가 나는지 먼저 확인해요.
- 6번의 `Store`에는 함수를 더해도 돼요. `@PublishedApi`를 쓰는 답과 안 쓰는 답을 둘 다 해 보면 좋아요.

## 힌트

> [!example]- 💡 힌트 1
> `withBell`의 몸을 두 번 적고, `block()` 자리에 람다의 몸을 넣어요. `result` 대신 부른 쪽의 이름을 써도 돼요.

> [!example]- 💡 힌트 3
> `return block()`을 `try` 안에 두면 돌려주기 전에 `finally`를 지나가요.

> [!example]- 💡 힌트 6
> `make()`는 `save`를 부르는 자리의 인자로 넣어요. 블록에서 `return`으로 나가면 `save`는 불리지 않아요.

## 정답

[[해설_17_inline_함수]]에 있어요. 먼저 스스로 풀어 봐요.
