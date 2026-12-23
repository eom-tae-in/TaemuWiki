---
title: "실습: 채널과 select"
part: "[[31-00_채널과_select_지도]]"
type: practice
tags: [kotlin/coroutines]
---

# 실습: 채널과 select

- **연결 노트**: [[31-99_채널과_select_복습|채널과 select 복습]]
- **학습 목표**: 저절로 닫히는 채널, 일 나눠 맡기, 모아 보내기, 늦으면 다른 곳에 묻기, 급한 줄이 있는 주문대를 쓸 수 있어요
- **예상 시간**: 70분

## 문제

`_실습/exercises/31-channels-select/src/main/kotlin/exercise/channels/Channels.kt`의 다섯 문제를 풀어 테스트를 통과시켜요. 명령은 시리즈 폴더에서 실행해요.

```bash
_examples/gradlew -p _실습 :31-channels-select:test
```

| 문제 | 연습하는 것 | 노트 |
|---|---|---|
| 1. `countdown` | 끝나면 닫히는 채널 | [[31-03_produce와_파이프라인\|31-03]] |
| 2. `shareWork` | 여럿이 나눠 받고 차례 맞추기 | [[31-03_produce와_파이프라인\|31-03]] |
| 3. `gather` | 여럿이 넣는 채널을 제때 닫기 | [[31-03_produce와_파이프라인\|31-03]] |
| 4. `askWithBackup` | `onTimeout`과 `onAwait`, 남은 일 취소 | [[31-04_select_식\|31-04]] |
| 5. `OrderDesk` | 채널과 `select`로 일 줄 세우기 | [[31-99_채널과_select_복습\|31-99]] |

## 규칙

- 이름과 매개변수, 결과 타입은 바꾸지 않아요. 생성자의 `scope`에는 `private val`을 붙여도 돼요.

## 힌트

> [!example]- 💡 힌트 1
> 차례는 번호로 맞춰요. `withIndex()`로 번호를 함께 보내요.

> [!example]- 💡 힌트 2
> `produce`의 블록 안에서 `launch`한 자식이 모두 끝나야 그 코루틴이 끝나고 채널이 닫혀요.

> [!example]- 💡 힌트 3
> 결과를 돌려줄 자리는 `CompletableDeferred`예요.

## 정답

[[해설_31_채널과_select]]에 있어요. 먼저 스스로 풀어 봐요.
