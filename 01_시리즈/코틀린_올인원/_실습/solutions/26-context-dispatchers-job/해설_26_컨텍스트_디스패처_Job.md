---
title: "해설: 컨텍스트·디스패처·Job 실습"
part: "[[26-00_컨텍스트·디스패처·Job_지도]]"
type: practice
tags: [kotlin/coroutines]
---

# 해설: 컨텍스트·디스패처·Job 실습

연결 노트: [[26-99_컨텍스트·디스패처·Job_복습|컨텍스트·디스패처·Job 복습]]

## 1. `tagged`

`currentCoroutineContext()[RequestId]`는 없으면 `null`이라 엘비스 연산자로 기본값을 줘요. `async`로 시작한 자식에서도 나오는 까닭은 자식이 컨텍스트를 물려받기 때문이에요.

## 2. `PhotoLoader`

`withContext`를 두 번, 차례로 써요. 각 블록이 끝나면 부른 쪽의 디스패처로 돌아오니 "원래대로"는 따로 할 일이 없어요.

- **흔한 오답**: `withContext(reading) { decode(read(name)) }`. 푸는 계산까지 읽기용 자리에서 해요.
- **더 생각하기**: 바깥 블록 안에 안쪽 `withContext(decoding)`을 넣어도 통과해요. 다만 읽기 자리로 한 번 더 돌아갔다가 나와요.

## 3. `Job.word`

`isActive`를 먼저 물으면 "진행 중"이 떨어져 나가요. 자식을 기다리는 상태도 활성이라 여기에 들어가요. 셋 다 거짓이면 아직 시작하지 않은 것이에요.

- **흔한 오답**: `isCompleted -> "완료"`를 `isCancelled`보다 먼저 쓰기. 취소된 일도 "완료"가 돼요.

## 4. `replaceJob`

`cancel()`만 부르면 새 일이 앞의 일의 정리보다 먼저 시작해요. `cancelAndJoin()`이 정리까지 기다려요.

- **더 생각하기**: 이 함수를 두 곳에서 동시에 부르면 새 일이 둘 생겨요. 한 곳에서 차례로 부른다는 약속이 있어야 해요.

## 5. `TaskBoard`

`SupervisorJob`을 따로 간직하면 `children`으로 세고 `cancelChildren()`으로 자식만 멈출 수 있어요. 닫을 때는 스코프를 통째로 취소해서 뒤에 더한 일이 실행되지 않아요.

- **흔한 오답**: `stopAll`에서 `scope.cancel()`을 부르기. 그 뒤의 `add`가 조용히 무시돼요. 오류가 나지 않아서 찾기 어려워요.
- **흔한 오답**: `SupervisorJob()` 대신 `Job()`. 일 하나가 실패하면 게시판 전체가 멈춰요. 둘의 차이는 [[27-05_SupervisorJob과_supervisorScope|27-05]]에서 자세히 봐요.
