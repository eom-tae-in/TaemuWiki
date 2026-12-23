---
title: "해설: Flow 실습"
part: "[[29-00_Flow_지도]]"
type: practice
tags: [kotlin/coroutines]
---

# 해설: Flow 실습

연결 노트: [[29-99_Flow_복습|Flow 복습]]

## 1. `allItems`

`while`로 다음 쪽을 따라가며 항목마다 `emit`해요. `emit`은 받는 쪽이 끝낼 때까지 기다리니, `take(2)`가 멈추면 둘째 쪽의 `load`까지 가지 않아요. 따로 멈추는 코드가 필요 없어요.

- **흔한 오답**: 쪽을 다 불러 목록으로 만든 뒤 `asFlow()`. 값은 맞지만 필요 없는 쪽까지 불러서 둘째 테스트가 실패해요.

## 2. `changes`

앞의 값을 `flow { }` 안의 지역 변수에 둬요. 수집할 때마다 블록이 새로 실행되니 변수도 새로 생겨요.

- **흔한 오답**: 변수를 `flow { }` 밖에 두기. 두 번째 수집의 첫 값이 첫 번째 수집의 마지막 값과 이어져요. `[-10, 10]`이 나와요.
- **다른 풀이**: `runningFold`로 앞뒤 쌍을 만들고 차이를 계산해도 돼요. 처음 값을 걸러 내는 일이 더 필요해요.

## 3. `orSaved`

`retryWhen` → `catch` → `onCompletion`의 순서예요. 다시 할 만한 실패인지는 `retryWhen`에서, 끝내 안 됐을 때 무엇을 보여 줄지는 `catch`에서 정해요. `onCompletion`은 맨 아래라 성공, 실패, `take`로 멈춘 경우를 모두 봐요.

- **흔한 오답**: `onCompletion`을 `retryWhen`보다 위에 두기. 다시 할 때마다 불려서 세 번 알려요.
- **흔한 오답**: `catch { emitAll(saved.asFlow()) }`. 버그까지 "옛 소식"으로 덮어요.

## 4. `rings`

리스너를 등록하고 `awaitClose`에서 풀어요. 고장은 `close(error)`로 알려요. 이미 우편함에 든 값은 다 전달된 다음에 예외가 나와요. 그래서 "택배"가 먼저 보여요.

- **흔한 오답**: `buffer`를 안 붙이기. 200번 가운데 앞의 65번쯤만 와요. `trySend`가 조용히 실패해요.
- **흔한 오답**: 리스너 안에서 `throw error`. 예외가 흐름이 아니라 초인종 쪽으로 튀어 나가요.
- **더 생각하기**: `UNLIMITED`는 메모리를 거는 선택이에요. 실제 초인종이라면 몇 개까지 기억하면 충분할까요?

## 5. `weatherOf`

`distinctUntilChanged`로 같은 도시를 거르고 `transformLatest`로 갈아타요. `try`는 `ask` 한 줄만 감싸요. `emit`이 `try` 밖에 있어서 받는 쪽의 예외를 잡을 일이 없어요. 취소는 `WeatherUnavailable`이 아니니 저절로 지나가요.

- **흔한 오답**: 맨 끝에 `.catch { emit(Unknown(…)) }`. 첫 실패에서 흐름이 끝나 "서울"을 묻지 않아요. 어느 도시였는지도 몰라요.
- **다른 풀이**: 도시마다 `flow { }`를 만들어 `catch`와 `onStart`를 붙이고 `flatMapLatest`로 이어요. 다시 해 보기까지 넣을 때는 이쪽이 편해요. [[29-99_Flow_복습|복습 노트]]의 검색창이 이 모양이에요.
