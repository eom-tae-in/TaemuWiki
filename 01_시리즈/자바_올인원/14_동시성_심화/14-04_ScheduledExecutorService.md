---
id: "14-04"
title: ScheduledExecutorService
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-03_ThreadPoolExecutor_해부]]", "[[14-02_Executor와_ExecutorService]]"]
aliases: [ScheduledExecutorService, ScheduledThreadPoolExecutor, 예약 실행, 주기 실행, scheduleAtFixedRate, scheduleWithFixedDelay, fixedRate vs fixedDelay, 고정 주기, 고정 지연, 주기 작업 예외, java.util.Timer, TimerTask, setRemoveOnCancelPolicy, DelayedWorkQueue, 크론, cron, submitWithTimeout]
tags: [java/concurrency, level/3, interview]
---

# 14-04. ScheduledExecutorService — 정해진 시각과 주기에 돌리기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ThreadPoolExecutor`가 작업의 갈 곳을 정하는 법을 봤어요(14-03). 그 작업들은 들어오자마자 실행됐어요.
> **이 노트**는 "100 ms 뒤에", "1초마다"처럼 **시각과 주기**를 정해 돌리는 실행기예요. 작업이 주기보다 오래 걸리면 `scheduleAtFixedRate`는 쉬지 않고 이어 달리고, `scheduleWithFixedDelay`는 끝난 뒤 다시 100 ms를 쉬어요. 한 번 밀린 고정 주기 작업은 놓친 횟수를 **10 ms 간격으로 몰아서** 따라잡았어요. 가장 무서운 건 예외예요. 50 ms마다 돌던 작업이 세 번째에 예외를 던지자, **아무 로그도 없이** 1초 동안 3번 만에 멈췄어요. 그 밖에 스레드를 나눠 쓰는 작업끼리 서로 늦추는 문제(하트비트 451 ms 끊김), 취소한 작업 10만 개가 큐에 남는 문제, 낡은 `java.util.Timer`의 함정까지 봐요.
> **다음**은 맡긴 작업의 결과를 받는 통로예요: [[14-05_Future와_Callable|14-05 Future와 Callable]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`ScheduledExecutorService`는 작업을 일정 시간 뒤(`schedule`), 또는 주기적으로(`scheduleAtFixedRate`·`scheduleWithFixedDelay`) 실행해 주는 실행기예요. 고정 주기는 "시작 시각"을 일정하게, 고정 지연은 "끝난 뒤 쉬는 시간"을 일정하게 지키고, 주기 작업이 예외를 던지면 그 뒤로는 조용히 다시 실행되지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 알람 시계가 달린 배분 데스크
> 작업 배분 데스크(14-02)에 **알람 시계**를 달았어요. "10분 뒤에 이 일감을"은 알람 한 번이고, 주기 작업은 두 가지예요. **"매시 정각마다 순찰"**(고정 주기)은 순찰이 길어져도 다음 순찰은 다음 정각이 기준이라, 늦어지면 밀린 순찰을 연달아 돌아요. **"순찰을 마치면 10분 쉬고 다시"**(고정 지연)는 끝난 시각이 기준이라 밀린 걸 따라잡지 않아요.
> 그리고 알람 데스크에는 고약한 규칙이 있어요. 순찰 도중 사고가 나서 직원이 쓰러지면(예외), 데스크는 **그 순찰 알람을 아무 말 없이 꺼 버려요.** 다음 날 아무도 순찰하지 않았다는 걸 뒤늦게 알게 되죠.
>
> **비유가 깨지는 지점**: 진짜 알람은 직원 수와 상관없이 울리지만, 예약 실행기는 **풀의 스레드가 비어 있어야** 작업을 시작해요. 스레드 하나를 오래 걸리는 작업이 차지하면, 다른 알람들은 시각이 지나도 울리지 못하고 기다려요(5절).

## 2. 세 가지 예약

```java
ScheduledExecutorService s = Executors.newScheduledThreadPool(2);

ScheduledFuture<?> once = s.schedule(task, 100, TimeUnit.MILLISECONDS);            // 100 ms 뒤 한 번
ScheduledFuture<?> rate = s.scheduleAtFixedRate(task, 0, 100, TimeUnit.MILLISECONDS);   // 시작 시각을 100 ms 간격으로
ScheduledFuture<?> dly  = s.scheduleWithFixedDelay(task, 0, 100, TimeUnit.MILLISECONDS); // 끝나고 100 ms 쉬고
```

`schedule`은 `Callable`도 받아 결과를 `ScheduledFuture`로 돌려줘요. 주기 작업의 `ScheduledFuture`는 결과가 없고, `cancel()`로 멈추거나 `isDone()`으로 멈췄는지 확인하는 데 써요.

지연은 꽤 정확했어요(실습 ①, 각 20번 평균).

| 요청 | 평균 | 최대 |
|---|---|---|
| 1 ms | 1.328 ms | 4.438 ms |
| 10 ms | 10.220 ms | 10.304 ms |
| 100 ms | 100.353 ms | 101.077 ms |

"정확히 그 시각"이 아니라 **"그 시각 이후 가능한 빨리"**예요. 짧은 지연일수록 운영체제의 스케줄링 오차가 상대적으로 커요.

**핵심 정리** — `schedule`(한 번), `scheduleAtFixedRate`(시작 시각 기준 주기), `scheduleWithFixedDelay`(종료 후 쉬는 시간 기준 주기). 지연은 "그 시각 이후 가능한 빨리" — 100 ms 요청에 평균 100.35 ms.

## 3. 고정 주기 vs 고정 지연

주기 100 ms로, 작업이 50 ms 걸릴 때와 150 ms 걸릴 때의 처음 다섯 번 시작 시각이에요(실습 ②, 스레드 2개 풀).

| 작업 시간 | 방식 | 시작 시각 (ms) |
|---|---|---|
| 50 ms | `scheduleAtFixedRate` | 1, 100, 200, 300, 400 |
| 50 ms | `scheduleWithFixedDelay` | 0, 150, 301, 451, 602 |
| 150 ms | `scheduleAtFixedRate` | 0, 150, 300, 451, 601 |
| 150 ms | `scheduleWithFixedDelay` | 0, 250, 501, 751, 1,001 |

- **고정 주기**는 "처음 시각 + n × 주기"를 목표로 해요. 작업이 주기보다 짧으면 정확히 100 ms 간격이에요. 작업이 주기보다 길면 **끝나자마자** 다음을 시작해요(150 ms 간격).
- **고정 지연**은 "끝난 시각 + 지연"이 다음 시작이에요. 작업 시간이 그대로 간격에 더해져요(150 ms, 250 ms 간격).
- 두 방식 모두 **같은 주기 작업이 겹쳐 실행되지 않아요.** 스레드가 2개 있어도 동시에 돈 개수는 최대 1개였어요. 다음 실행은 앞 실행이 끝난 뒤에야 예약되기 때문이에요(🔬).

#### 밀린 고정 주기는 몰아서 따라잡아요

주기 100 ms, 작업은 보통 10 ms인데 두 번째만 550 ms 걸리게 했어요(실습 ③).

```
scheduleAtFixedRate    [0, 100, 650, 660, 670, 680, 690, 700, 800, 900, 1000, 1100]
scheduleWithFixedDelay [0, 111, 761, 871, 982, 1092, 1202, 1312, 1423, 1533, 1643, 1754]
```

고정 주기는 550 ms 동안 놓친 200·300·400·500·600 ms 회차를 **끝나자마자 10 ms 간격으로 연달아** 실행하고(650~690), 700부터 원래 박자로 돌아왔어요. 고정 지연은 따라잡지 않고 그냥 뒤로 밀렸어요.

| 이럴 때 | 고르기 |
|---|---|
| "1분마다 지표 수집"처럼 **회차 수가 중요**하고 박자를 맞추고 싶을 때 | 고정 주기 |
| "처리 후 잠깐 쉬고 다시 폴링"처럼 **간격이 중요**하고 몰아서 실행되면 곤란할 때 | 고정 지연 |
| 외부 시스템을 두드리는 작업(API 폴링, DB 정리) | 대개 고정 지연 — 밀렸을 때 폭주하지 않음 |

**핵심 정리** — 고정 주기는 "처음 + n × 주기"를 목표로 해서 작업이 길면 쉬지 않고 이어 달리고, 밀리면 놓친 회차를 몰아서 따라잡는다(650~690 ms에 5번). 고정 지연은 "끝난 시각 + 지연"이라 따라잡지 않는다. 같은 주기 작업은 겹쳐 실행되지 않는다.

## 4. 예외 하나가 주기를 조용히 멈춰요

50 ms마다 도는 작업이 세 번째 실행에서 예외를 던지게 하고 1초 동안 지켜봤어요(실습 ④).

| 방식 | 1초 동안 실행 | 상태 |
|---|---|---|
| 그대로 (예외가 작업 밖으로) | **3번** | `isDone() = true`, `get()` → `ExecutionException: IllegalStateException` |
| 작업 안에서 `try`/`catch` | 20번 | 계속 예약됨 |

API 문서에 그대로 적혀 있어요. *"If any execution of the task encounters an exception, subsequent executions are suppressed."* 예외가 난 회차 다음부터 **다시 예약하지 않아요.** 그리고 14-02의 `submit()`처럼 예외는 `ScheduledFuture` 안에 저장될 뿐 **아무 데도 출력되지 않아요.** 스레드는 멀쩡하고, 다른 작업도 계속 돌고, 이 작업만 조용히 사라져요. 몇 주 뒤 "그러고 보니 정리 작업이 안 돌고 있었네?"로 발견되는 버그의 정체예요.

규칙은 하나예요. **주기 작업의 본문은 반드시 `try`/`catch`로 감싸 로그를 남기세요.**

```java
s.scheduleWithFixedDelay(() -> {
    try {
        cleanup();
    } catch (Throwable t) {                 // Error까지 잡을지는 팀 규칙에 따라
        log.error("정리 작업 실패 — 다음 회차에 다시 시도", t);
    }
}, 0, 1, TimeUnit.MINUTES);
```

**핵심 정리** — 주기 작업이 예외를 던지면 그 뒤 실행이 억제되고, 예외는 `ScheduledFuture`에 숨어 로그도 없다(1초에 20번 돌아야 할 작업이 3번 만에 멈춤). 주기 작업 본문은 반드시 `try`/`catch`로 감싼다.

## 5. 스레드를 나눠 쓰는 작업들

예약 실행기도 결국 스레드 풀이에요. 시각이 되어도 **비어 있는 스레드가 없으면** 기다려요. 100 ms마다 하트비트를 보내는 작업과, 1초마다 400 ms씩 걸리는 정리 작업을 같은 실행기에 넣었어요(실습 ⑤).

| 스레드 수 | 하트비트 시각 (ms) | 가장 긴 간격 |
|---|---|---|
| 1개 | 1, 101, 201, **652, 652, 652, 652**, 701, 801, … | **451 ms** |
| 2개 | 0, 100, 200, 300, 400, …, 1000 | 100 ms |

스레드가 1개면 정리 작업이 도는 400 ms 동안 하트비트가 멈췄다가, 끝나자 밀린 4번을 한꺼번에 보냈어요. 하트비트가 끊기면 상대 시스템은 "죽었다"고 판단할 수 있어요. `Executors.newSingleThreadScheduledExecutor()`나 `newScheduledThreadPool(1)`에 여러 주기 작업을 넣을 때는, **오래 걸리는 작업과 시간에 민감한 작업을 나누세요.** 오래 걸리는 작업은 예약 실행기에서 다른 실행기로 넘기기만 하는 것도 방법이에요.

`ScheduledThreadPoolExecutor`는 코어 크기로 고정된 풀이에요. 크기 제한 없는 지연 큐를 쓰기 때문에 max는 쓰이지 않아요(14-03의 규칙 그대로). 바쁘다고 스레드가 늘지 않으니 처음부터 필요한 만큼 정하세요.

**핵심 정리** — 예약 실행기도 스레드가 비어야 작업을 시작한다. 스레드 1개에 400 ms 작업과 100 ms 하트비트를 같이 넣자 하트비트가 451 ms 끊겼다가 몰아서 나갔다. 시간에 민감한 작업과 오래 걸리는 작업은 실행기를 나눈다. 크기는 코어 수로 고정(max 무의미).

## 6. 그 밖의 함정

#### 낡은 `java.util.Timer`

자바 1.3의 `Timer`는 스레드 하나로 모든 `TimerTask`를 돌려요. 한 작업이 예외를 던지면 그 스레드가 죽고 **타이머 전체가 취소**돼요(실습 ⑥).

```
Exception in thread "legacy-timer" java.lang.IllegalStateException: 한 번 실패
50 ms 주기 작업은 500 ms 동안 3번 실행 (예외가 120 ms에 난 뒤로 멈춤)
새 작업 예약 → IllegalStateException: Timer already cancelled.
```

예외와 상관없던 다른 주기 작업까지 멈췄어요. 또 `Timer`는 벽시계 시각(`System.currentTimeMillis`)을 기준으로 예약해서 시스템 시각이 바뀌면 영향을 받아요. 예약 실행기는 단조 시계(`System.nanoTime`)를 써요. **새 코드에서 `Timer`를 쓸 이유는 없어요.**

#### 취소한 작업이 큐에 남아요

1시간 뒤 실행할 작업 10만 개를 예약했다가 모두 `cancel()` 했어요(실습 ⑦).

| 설정 | 취소 뒤 큐에 남은 작업 |
|---|---|
| 기본 (`setRemoveOnCancelPolicy(false)`) | **100,000개** |
| `setRemoveOnCancelPolicy(true)` | 0개 |

기본값에서는 취소된 작업이 예정 시각이 될 때까지 큐에 남아 있어요(그 작업이 붙잡은 데이터까지). "타임아웃용 예약을 걸었다가 정상 응답이 오면 취소"하는 패턴을 요청마다 쓰면, 큐가 취소된 작업으로 가득 차요. 이런 패턴에는 `ScheduledThreadPoolExecutor`를 직접 만들어 `setRemoveOnCancelPolicy(true)`를 켜세요.

#### `shutdown()` 뒤의 예약 작업

300 ms 뒤 한 번 할 작업과 100 ms 주기 작업을 예약하고 50 ms에 `shutdown()`했어요(실습 ⑧).

```
기록 [주기@1, 한 번 작업@301] · 종료 true @302 ms
```

기본 정책은 **주기 작업은 `shutdown()`과 함께 멈추고, 이미 예약된 한 번짜리 작업은 예정대로 실행**해요. 그래서 1시간 뒤 예약 작업이 있으면 `shutdown()` 후 1시간을 기다려야 끝나요. `setExecuteExistingDelayedTasksAfterShutdownPolicy(false)`로 바꾸거나 `shutdownNow()`를 쓰세요.

**핵심 정리** — `java.util.Timer`는 스레드 하나라 예외 하나에 타이머 전체가 취소된다(새 코드에선 쓰지 않기). 취소한 예약 작업은 기본적으로 큐에 남는다(10만 개 → `setRemoveOnCancelPolicy(true)`면 0). `shutdown()` 후에도 예약된 한 번짜리 작업은 실행된다.

> [!example]- 🔮 예측해 보기: JDK 25에서 `ForkJoinPool.commonPool().schedule(작업, 50, MILLISECONDS)`는 컴파일될까? (클릭해서 정답 확인)
> **정답**: 돼요. JDK 25부터 `ForkJoinPool`이 `ScheduledExecutorService`를 구현해요. 53 ms 뒤 `ForkJoinPool.commonPool-worker-1`에서 실행됐어요(실습 ⑨).
> **해설**: JDK 25에는 `ForkJoinPool`에 `schedule`, `scheduleAtFixedRate`, `scheduleWithFixedDelay`가 들어왔고, 시간 제한이 지나면 작업을 취소하는 `submitWithTimeout`도 생겼어요. 500 ms 작업을 100 ms 제한으로 맡기자 `CancellationException`이 났어요. 덕분에 `CompletableFuture`의 지연 실행 같은 기능을 별도 스케줄러 스레드 없이 처리할 수 있게 됐어요. 하지만 공용 풀의 크기(코어 수 − 1)는 그대로이니, 막히는 주기 작업을 공용 풀에 넣으면 14-01의 문제가 그대로 생겨요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `schedule`(한 번) · `scheduleAtFixedRate`(시작 시각 기준) · `scheduleWithFixedDelay`(끝난 뒤 쉬는 시간 기준)
> 2. 고정 주기는 밀리면 몰아서 따라잡음(650~690 ms에 5번), 고정 지연은 그냥 밀림
> 3. 같은 주기 작업은 겹쳐 실행되지 않음
> 4. **주기 작업이 예외를 던지면 조용히 멈춤** → 본문을 `try`/`catch`로
> 5. 스레드가 모자라면 예약 시각을 못 지킴(하트비트 451 ms 끊김) — 용도별로 실행기 나누기
> 6. `Timer`는 쓰지 않기 · 취소 작업이 큐에 남음(`setRemoveOnCancelPolicy`) · `shutdown()` 후에도 한 번짜리는 실행
> 7. JDK 25: `ForkJoinPool`도 예약 실행

## 8. ✅ 스스로 설명해 보기

- [ ] `scheduleAtFixedRate`와 `scheduleWithFixedDelay`의 다음 실행 시각 계산법을 설명할 수 있다
- [ ] 고정 주기 작업이 밀렸을 때 어떻게 따라잡는지 말할 수 있다
- [ ] 주기 작업이 예외를 던지면 무슨 일이 생기고 어떻게 막는지 설명할 수 있다
- [ ] 스레드 수가 부족한 예약 실행기에서 생기는 문제를 예로 들 수 있다
- [ ] `java.util.Timer` 대신 `ScheduledExecutorService`를 써야 하는 이유를 두 가지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `scheduleAtFixedRate`로 예약한 작업이 주기보다 오래 걸리면, 다음 실행이 다른 스레드에서 겹쳐 시작된다
> B. 주기 작업 안에서 잡지 않은 예외가 나면, 그 작업은 다시 실행되지 않는다
> C. `scheduleWithFixedDelay`는 작업 시간이 길어지면 간격도 그만큼 늘어난다
> D. `ScheduledThreadPoolExecutor`는 바쁘면 max까지 스레드를 늘린다
> E. 기본 설정에서 `cancel()`한 예약 작업은 큐에서 곧바로 빠진다
> **정답**: B, C
> **해설**: 같은 주기 작업은 앞 실행이 끝나야 다음이 예약돼서 겹치지 않아요(A, 동시에 돈 최대 1개). 예외가 나면 이후 실행이 억제돼요(B). 고정 지연은 "끝난 시각 + 지연"이라 작업 시간이 간격에 더해져요(C). 크기 제한 없는 지연 큐를 써서 코어 크기로 고정이에요(D). 기본값에서는 예정 시각까지 큐에 남아 10만 개가 그대로였어요(E).

> [!example]- 🧩 퀴즈 2: 시작 시각을 계산해 보세요 (클릭해서 정답 확인)
> 작업은 매번 30 ms 걸리고, 둘 다 `initialDelay` 0 · 주기(지연) 100 ms예요. 첫 시작을 0 ms로 할 때 처음 네 번의 시작 시각은?
> ```java
> s.scheduleAtFixedRate(work30ms, 0, 100, MILLISECONDS);     // (가)
> s.scheduleWithFixedDelay(work30ms, 0, 100, MILLISECONDS);  // (나)
> ```
> **정답**: (가) `[0, 100, 200, 300]` (나) `[0, 130, 260, 390]`
> **해설**: 고정 주기는 처음 시각 + n × 100이고 작업(30 ms)이 주기보다 짧으니 그대로 지켜져요. 고정 지연은 "끝난 시각(시작 + 30) + 100"이라 130씩 늘어요. 10 ms 단위로 반올림해 세 번 실행해 모두 이 값이었어요.

> [!success] ➡️ 다음 노트
> [[14-05_Future와_Callable|14-05 Future와 Callable]] — `submit`과 `schedule`이 돌려준 `Future`로 결과를 받고, 기다리고, 취소하는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(다음 실행 시각 계산, `runAndReset`이 예외를 삼키는 구조, 지연 큐) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-04/` (`SchedDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-04
> javac -d out SchedDemo.java
> java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp out SchedDemo     # ①~⑨ (약 15초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ③에서 두 번째 실행을 550 ms가 아니라 5초로 늘려 보세요. 고정 주기는 끝난 뒤 몇 번을 몰아서 실행하나요? 그게 외부 API를 부르는 작업이라면 무슨 일이 생길까요?
> 2. ④의 작업이 `Error`(예: `OutOfMemoryError`를 흉내 낸 `new Error()`)를 던지게 하고, `catch (Exception e)`로만 감쌌을 때 어떻게 되는지 확인해 보세요.
> 3. ⑦을 `setRemoveOnCancelPolicy(false)`로 둔 채 100만 개로 늘리고, 힙 사용량을 재 보세요.

### 🔬 내부 동작

#### 다음 실행 시각 계산

JDK 25 `ScheduledThreadPoolExecutor.ScheduledFutureTask`는 주기를 부호로 구분해요.

```java
/**
 * Period for repeating tasks, in nanoseconds.
 * A positive value indicates fixed-rate execution.
 * A negative value indicates fixed-delay execution.
 * A value of 0 indicates a non-repeating (one-shot) task.
 */
private final long period;

private void setNextRunTime() {
    long p = period;
    if (p > 0)
        time += p;                 // 고정 주기: "예정 시각"에 주기를 더함
    else
        time = triggerTime(-p);    // 고정 지연: "지금"에 지연을 더함
}
```

고정 주기는 **예정 시각**에 더하기 때문에, 실행이 늦어져 예정 시각이 이미 지났다면 다음 예정 시각도 과거예요. 그래서 큐에서 곧바로 다시 꺼내져 연달아 실행돼요. 3절의 "몰아서 따라잡기"가 이 한 줄에서 나와요. 고정 지연은 실행이 끝난 **지금**에 더하니 과거가 될 수 없어요.

#### 예외가 다음 실행을 막는 구조

```java
public void run() {
    if (!canRunInCurrentRunState(this))
        cancel(false);
    else if (!isPeriodic())
        super.run();
    else if (super.runAndReset()) {      // 정상으로 끝났을 때만 true
        setNextRunTime();
        reExecutePeriodic(outerTask);    // 다시 큐에 넣음
    }
}
```

`FutureTask.runAndReset()`은 작업을 실행하고, 예외가 나면 그 예외를 `FutureTask`에 저장한 뒤 `false`를 돌려줘요. 그러면 `setNextRunTime()`도 `reExecutePeriodic()`도 불리지 않아요. 다시 큐에 넣지 않는 것, 그게 "억제"의 전부예요. 예외가 잡혀 저장되니 스레드도 죽지 않고 잡히지 않은 예외 처리기도 불리지 않아요. 같은 이유로 다음 실행은 이번 실행이 **끝난 뒤에** 큐에 들어가니, 같은 주기 작업이 겹쳐 돌 수 없어요(3절).

#### 지연 큐 `DelayedWorkQueue`

예약 작업은 실행 시각 순으로 정렬된 이진 힙(`DelayedWorkQueue`)에 들어가요. 스레드는 힙의 맨 앞 작업을 보고, 시각이 안 됐으면 남은 시간만큼 `Condition.awaitNanos`로 기다려요. 한 스레드만 "리더"가 되어 맨 앞 작업의 시각까지 기다리고, 나머지는 무기한 기다리는 "리더-팔로워" 패턴이라 불필요하게 깨어나지 않아요. 힙이라서 `cancel()`된 작업을 빼려면 위치를 찾아 지워야 하는데, 이 비용 때문에 기본값은 "그냥 두기"예요(`setRemoveOnCancelPolicy(false)`). 작업마다 힙 위치를 기억해 두어서 켜도 O(log n)으로 지울 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.3 | `java.util.Timer`, `TimerTask` | |
| 5 | `ScheduledExecutorService`, `ScheduledThreadPoolExecutor` | JSR-166 |
| 7 | `setRemoveOnCancelPolicy` | |
| 9 | `CompletableFuture.delayedExecutor`, `orTimeout`·`completeOnTimeout` | JEP 266 |
| 25 | `ForkJoinPool`이 `ScheduledExecutorService` 구현, `submitWithTimeout` | |

### 🔁 다른 언어로 치면

- **JavaScript**: `setTimeout`·`setInterval`이 각각 한 번·주기 예약이에요. 이벤트 루프가 막히면 둘 다 늦어지고, 작업 사이 간격을 확실히 지키려면 `setTimeout`을 재귀로 거는 게 관례예요(고정 지연과 같은 생각).
- **Go**: `time.Ticker`는 수신자가 늦으면 틱을 **버려서** 따라잡지 않아요. `time.AfterFunc`가 한 번 예약이에요.
- **스프링**: `@Scheduled(fixedRate = …)`·`@Scheduled(fixedDelay = …)`·`@Scheduled(cron = …)`가 내부적으로 `ScheduledExecutorService`를 써요. 기본 스케줄러는 **스레드 1개**라 5절의 문제가 그대로 생겨요.
- **cron**: 운영체제의 cron은 "매일 3시"처럼 달력 기준이에요. 자바 표준에는 없어서 스프링의 `CronExpression`이나 Quartz 같은 라이브러리를 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "주기 작업이 실패해도 다음 주기에는 다시 돈다"
> **사실**: 잡지 않은 예외가 한 번 나면 그 뒤로는 실행되지 않고, 로그도 남지 않아요(1초에 20번 돌 작업이 3번 만에 멈춤).

> [!bug] 🙅 흔한 오해: "`scheduleAtFixedRate`는 무슨 일이 있어도 정확히 주기마다 돈다"
> **사실**: 작업이 길거나 스레드가 모자라면 늦어지고, 늦어진 만큼 몰아서 따라잡아요(650~690 ms에 5번 연속). 외부 시스템을 부르는 작업이면 그 순간 요청이 폭주해요.

> [!bug] 🙅 흔한 오해: "`ScheduledThreadPoolExecutor`에 작업이 많으면 스레드가 늘어난다"
> **사실**: 크기 제한 없는 지연 큐를 써서 코어 크기로 고정이에요. 필요한 스레드 수는 처음에 정해야 해요.

### 🏭 20년차 실무 노트

- **주기 작업에는 세 가지를 꼭 붙이세요.** ① 본문 전체 `try`/`catch` + 로그, ② 마지막 성공 시각을 지표로 남기기("정리 작업이 3시간째 성공하지 않음" 경보), ③ 이름 있는 스레드 팩터리.
- **외부를 두드리는 작업은 고정 지연을 기본으로.** 고정 주기는 장애 뒤 회복할 때 밀린 회차를 몰아서 보내 상대 시스템을 다시 넘어뜨릴 수 있어요.
- **여러 서버에서 같은 주기 작업이 돌면 중복 실행돼요.** 서버 3대가 모두 "매시 정산"을 돌리면 3번 정산돼요. 분산 락(DB 행 잠금, ShedLock 같은 라이브러리)이나 한 대에서만 도는 스케줄러가 필요해요.
- **스프링 `@Scheduled`의 기본 스레드 수(1)를 확인하세요.** 주기 작업이 여럿이면 서로를 늦춰요. `spring.task.scheduling.pool.size`나 `TaskScheduler` 빈으로 늘리세요.

> [!danger] 🔥 실무 사고 — "토큰 갱신이 어느 날부터 안 됐어요"
> **증상**: 외부 결제사 API의 접근 토큰을 50분마다 갱신하는 주기 작업이 있었어요. 어느 날 새벽부터 결제 요청이 모두 `401 Unauthorized`로 실패했어요. 로그에는 토큰 갱신 실패 기록이 전혀 없었어요.
> **원인**: 3일 전 결제사 인증 서버가 잠깐 `503`을 돌려줬을 때, 갱신 작업 안에서 HTTP 클라이언트가 던진 런타임 예외가 그대로 작업 밖으로 나갔어요. `scheduleAtFixedRate`는 그 뒤로 갱신 작업을 다시 실행하지 않았고(4절), 예외는 `ScheduledFuture` 안에만 저장돼 로그에 남지 않았어요. 기존 토큰이 만료되는 3일 뒤(토큰 수명 72시간)에야 증상이 나타났어요.
> **해결**: 갱신 작업 본문을 `try`/`catch (Throwable)`로 감싸 실패를 로그와 지표로 남기고, 실패하면 1분 뒤 다시 시도하도록 별도 예약을 걸었어요. "마지막 갱신 성공 시각"이 2시간을 넘으면 경보가 울리게 했어요.
> **교훈**: 예약 실행기의 주기 작업은 **한 번 실패하면 영원히 멈춰요.** 실패는 로그로, 멈춤은 "마지막 성공 시각" 지표로 잡으세요.

### 🎤 면접 포인트

> [!question]- Q. `scheduleAtFixedRate`와 `scheduleWithFixedDelay`의 차이는? 주기 작업을 쓸 때 주의할 점은?
> **답변 뼈대**: `scheduleAtFixedRate`는 첫 시각에서 주기의 배수가 되는 시각에 시작하려고 하고, `scheduleWithFixedDelay`는 이전 실행이 끝난 시각에서 지연만큼 쉬고 시작합니다. 작업이 주기보다 길면 고정 주기는 쉬지 않고 이어 실행되고, 한 번 크게 밀리면 놓친 회차를 연달아 실행해 따라잡습니다. 고정 지연은 따라잡지 않고 계속 뒤로 밀립니다. 둘 다 같은 작업을 겹쳐 실행하지는 않습니다. 가장 중요한 주의점은 예외입니다. 주기 작업이 잡지 않은 예외를 던지면 그 뒤 실행이 억제되고, 예외는 `ScheduledFuture` 안에 저장될 뿐 로그에 남지 않아 조용히 멈춥니다. 그래서 본문을 반드시 `try`/`catch`로 감싸고 실패를 기록해야 합니다. 또 예약 실행기는 코어 크기로 고정된 풀이라, 오래 걸리는 작업이 스레드를 차지하면 다른 작업이 예약 시각을 못 지킵니다.
> **꼬리 질문** → "`java.util.Timer`는 왜 쓰지 않나요?" → 스레드 하나로 모든 작업을 돌려서, 한 작업이 예외를 던지면 타이머 스레드가 죽고 다른 작업까지 모두 취소됩니다. 또 벽시계 시각 기준이라 시스템 시각 변경에 영향을 받습니다. `ScheduledExecutorService`는 예외가 난 작업만 멈추고, 단조 시계를 쓰고, 스레드 수를 정할 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `SchedDemo.java`(① 지연 20번씩, ② 4가지, ③ 따라잡기, ④ 예외, ⑤ 스레드 1·2개, ⑥ `Timer`, ⑦ 취소 10만 개, ⑧ `shutdown` 정책, ⑨ `ForkJoinPool` 예약), 퀴즈 2(`[0, 100, 200, 300] [0, 130, 260, 390]`, 세 번)
- JDK 25 소스: `java/util/concurrent/ScheduledThreadPoolExecutor.java`(`period`의 부호, `setNextRunTime`, `run`의 `runAndReset`, `DelayedWorkQueue`), `java/util/concurrent/FutureTask.java`(`runAndReset`), `java/util/Timer.java`
- API 문서: `ScheduledExecutorService.scheduleAtFixedRate`("If any execution of the task encounters an exception, subsequent executions are suppressed"), `ScheduledThreadPoolExecutor`(`setRemoveOnCancelPolicy`, `setExecuteExistingDelayedTasksAfterShutdownPolicy`), `ForkJoinPool`(`schedule`, `submitWithTimeout`, `@since 25`)
- Brian Goetz 외, 『Java Concurrency in Practice』 6.2.5(지연·주기 작업, `Timer`의 문제)
