---
title: "해설: 채널과 select 실습"
part: "[[31-00_채널과_select_지도]]"
type: practice
tags: [kotlin/coroutines]
---

# 해설: 채널과 select 실습

연결 노트: [[31-99_채널과_select_복습|채널과 select 복습]]

## 1. `countdown`

`produce`가 끝에서 닫고, 받는 쪽이 `cancel`하면 `send`에서 멈춰요.

- **흔한 오답**: `Channel(from)`에 미리 다 넣기. 백만 개를 쌓아 두게 돼요.

## 2. `shareWork`

번호를 함께 보내고, 모은 다음 번호로 정렬해요. `coroutineScope`라서 하나가 실패하면 나머지도 취소돼요.

- **흔한 오답**: `items.chunked(…)`로 미리 나누기. 300ms짜리를 맡은 사람에게 다음 것까지 묶여서 400ms가 걸려요.

## 3. `gather`

`produce` 안에서 원본마다 `launch`해요. 자식이 모두 끝나야 채널이 닫혀요.

- **흔한 오답**: `for`로 원본을 차례로 비우기. 첫 채널이 닫힐 때까지 둘째 것을 못 받아요.

## 4. `askWithBackup`

먼저 `onJoin`과 `onTimeout`으로 제때 끝났는지 보고, 늦었으면 둘째를 시작해 `onAwait`로 골라요.

- **흔한 오답**: `withTimeoutOrNull(patience) { first() }`. 늦은 첫째를 취소해 버려서, 조금 뒤에 올 답을 쓸 수 없어요.
- **흔한 오답**: 고른 다음 취소하지 않기. 답은 정해졌는데 느린 쪽이 끝날 때까지 돌아오지 않아요.

## 5. `OrderDesk`

줄 두 개와 요리사 코루틴 하나예요. 단골 줄을 `select`의 위에 적어요. 닫힌 단골 줄은 늘 골라지므로, 그때는 다른 줄만 봐요. `send`가 실패하면 `served`도 취소해야 해요. 부모를 정해 둔 `CompletableDeferred`가 남으면 스코프가 끝나지 못해요.

- **흔한 오답**: `stop`에서 `cancel`하기. 받아 둔 주문까지 사라져요.
