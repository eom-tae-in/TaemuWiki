---
title: "해설: inline 함수 실습"
part: "[[17-00_inline_함수_지도]]"
type: practice
tags: [kotlin/inline]
---

# 해설: inline 함수 실습

연결 노트: [[17-99_inline_함수_복습|inline 함수 복습]]

## 1. `ringTwiceExpanded`

`withBell`의 몸이 두 번 나와요. 람다의 마지막 식이 `block()`의 값이라, 첫 번째는 `1`, 두 번째는 `first + 1`이에요. 부른 자리마다 네 줄씩 늘어나는 것도 눈으로 볼 수 있어요.

- **흔한 오답**: 둘째 "댕동"을 빼먹기 — `return withBell(…)`이라고 `withBell`의 나머지 줄을 건너뛰는 것이 아니에요. `return`은 `withBell`이 끝난 뒤의 일이에요.

## 2. `firstBanned`

빈 낱말은 `return@forEach`로 이번 원소만 끝내고, 금지된 낱말은 `return word`로 함수를 끝내요. 두 `return`이 끝내는 것이 달라요.

- **흔한 오답**: 빈 낱말에서 `return null` — 뒤의 낱말을 보지 않고 끝나요.

## 3. `whileOpen`과 `peek`

`try { return block() } finally { open = false }`예요. 테스트는 블록이 끝나는 세 가지 길, 끝까지 가기, `return`, 예외를 다 봐요.

- **흔한 오답**: `val result = block(); open = false; return result` — `peek`의 `return`이 닫는 줄을 건너뛰어요.

## 4. `register`

`handler`는 `subscribe`에 **값으로** 넘겨야 하니 `noinline`이에요. 지우면 `Illegal usage of inline parameter`가 나요. `describe`는 그 자리에서 부르니 낱말이 필요 없어요.

## 5. `registerMarked`

등록하는 것은 새로 만든 람다이고, `handler`는 그 안에서 불려요. 나중에 도는 곳이라 비지역 반환을 막는 `crossinline`이 필요해요. 테스트의 `return@registerMarked`는 `handler`만 끝내서, 빈 글자가 와도 "뒤"가 기록돼요.

- **다른 답**: `noinline`으로도 돌아가요. 그러면 람다 객체가 둘(등록하는 것과 `handler`)이 돼요.

## 6. `Store`

공개 `inline` 함수는 `private` 맵을 볼 수 없어요. 그래서 찾기와 저장을 보통 함수로 만들고, `getOrMake`는 둘을 잇는 한 줄만 남겼어요. 블록에서 `return`으로 나가면 `save`에 닿지 않으니 아무것도 저장되지 않아요.

- **다른 답**: 맵과 횟수를 `@PublishedApi internal`로 열기 — 되지만, 앞으로 그 이름을 바꾸기 어려워져요.
