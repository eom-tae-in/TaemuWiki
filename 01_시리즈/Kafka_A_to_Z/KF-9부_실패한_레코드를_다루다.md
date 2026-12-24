---
tags: [infra, spring]
---
# 9부. 실패한 레코드를 다루다 ^part-9

이전: [[KF-8부_Java와_Spring에서_동작을_확인하다|8부]] · [[KF_학습_로드맵|학습 로드맵]] · 다음: [[KF-10부_사건에서_상태와_통계를_만들다|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> 지금까지는 "다시 오면 어떻게 할까"를 다뤘어요. 이번에는 **다시 와도 안 되는 것**을 다뤄요. 어떤 실패를 몇 번 되풀이할지, 포기한 레코드를 어디에 두고 누가 끝낼지, 읽지도 못한 레코드를 어떻게 살릴지, 그리고 그런 레코드가 애초에 안 생기게 사건의 모양을 어떻게 바꿀지 정해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[KF-9부_실패한_레코드를_다루다#^kf-32\|32장]] | 한 건이 계속 실패하면 어디까지 멈출까? | 실패의 종류마다 대기와 횟수를 정해요 |
| [[KF-9부_실패한_레코드를_다루다#^kf-33\|33장]] | DLT에 옮겼다면 업무는 끝난 걸까? | 격리한 것을 끝까지 정리하고 건수를 맞춰요 |
| [[KF-9부_실패한_레코드를_다루다#^kf-34\|34장]] | 리스너에 들어오기도 전에 실패하면 어떻게 찾을까? | 못 읽는 레코드를 원본 그대로 치워요 |
| [[KF-9부_실패한_레코드를_다루다#^kf-35\|35장]] | 새 필드를 먼저 배포해도 될까? | 바꿀 것마다 안전한 배포 순서를 정해요 |

---

## 32장. 한 건이 계속 실패하면 어디까지 멈출까? ^kf-32

### 먼저 답부터

**그 레코드를 포기하기로 한 때까지, 같은 파티션의 뒤가 모두 멈춰요. 아무 설정도 안 하면 열 번 부르고, 로그 한 줄만 남긴 채 넘어가요.**

![[kf-32-1_어디까지_멈추나.svg]]

- 기다리면 나아지는 실패만 되풀이해요. 잘못된 내용은 백 번 해도 같아요.
- 그 자리에서 기다리면 **순서**가, 재시도 토픽으로 옮기면 **뒤의 속도**가 남아요. 둘 다 얻지는 못해요.
- 횟수가 아니라 **"몇 분짜리 장애까지 견딜까"** 를 먼저 정해요.

### 어떤 일이 있었나요

> DB를 잠깐 바꿔 끼우느라 4초 동안 접속이 안 됐어요. "Spring Kafka는 열 번이나 다시 해 주니까" 하고 넘겼어요. 다음 날 그 4초에 반납한 손님들이 점수를 못 받았다고 연락했어요. 밀린 양은 0이었고, 앱도 멀쩡했어요. 로그를 거슬러 올라가 보니 손님 수만큼 ERROR가 한 번씩 찍혀 있었어요.

열 번은 4초도 안 되는 사이에 다 써 버렸어요. 이 장을 마치면 실패를 종류로 나누고, 대기 시간과 횟수를 근거를 갖고 정하고, 재시도 때문에 순서가 바뀌는 자리를 찾을 수 있어요.

### 실패는 네 종류예요

![[kf-32-2_네_종류의_실패.svg]]

나누는 기준은 하나예요. **기다리면 나아지나요?**

- **잠깐의 장애**(transient failure): 레코드는 멀쩡하고 주변이 아파요. 기다리면 돼요.
- **결과를 모름**: 협력사에 보냈는데 답이 끊겼어요. 받았을 수도 있어요. 다시 보내기 전에 **물어봐야** 해요.
- **잘못된 내용**(poison pill, 독약 레코드): 레코드가 문제예요. 몇 번을 해도 같아요. 빨리 치울수록 좋아요.
- **업무상 거절**: "180분을 넘겨 점수가 없어요"는 실패가 아니에요. **정해진 답**이에요. 예외로 던지면 되풀이와 격리를 타게 되니, 결과로 저장하고 정상 반환해요.

**코드: 던질 것은 셋, 돌려줄 것은 하나**

```kotlin src=FourKinds#kinds
/** 던지는 실패는 셋. 기다리면 나아지는지가 서로 달라요. */
sealed class Trouble(why: String) : RuntimeException(why)
class Busy(why: String) : Trouble(why)         // 잠깐의 장애: 기다리면 돼요
class Unreadable(why: String) : Trouble(why)   // 잘못된 내용: 백 번 해도 같아요
class NoAnswer(why: String) : Trouble(why)     // 결과를 몰라요: 먼저 물어봐요

/** 업무상 거절은 실패가 아니라 결과예요. 던지지 않고 돌려줘요. */
sealed interface Outcome
data class Paid(val points: Int) : Outcome
data class Rejected(val why: String) : Outcome
```

### 입력과 기대값: 가운데 한 건이 늘 실패해요

파티션 0에 R1, R2, R3을 보내고 0.3초 뒤 파티션 1에 S1을 보내요. R2는 몇 번을 해도 실패해요.

| 설정 | R2를 부르는 횟수 | R3은 |
|---|---|---|
| 아무것도 안 함 | **?** | **?** |
| 1초 쉬고 두 번 더 | 3 | 약 2초 뒤 |
| 1초마다 끝없이 | 끝없이 | 영영 못 받음 |

**코드: 늘 실패하는 리스너**

```java src=PoisonPill#listener
@EnableAutoConfiguration
static class App {
    @KafkaListener(id = "poison", topics = "${topic}", groupId = "${group}")
    void on(ConsumerRecord<String, String> r) {
        called(r.value());
        if (r.value().equals("R2"))
            throw new IllegalStateException("늘 실패해요");
        done.put(r.value(), now());
    }
}
```

**코드: 1초 쉬고 두 번 더**

```java src=PoisonPill#twice
static class TwoMore extends App {
    @Bean DefaultErrorHandler errorHandler() {
        // 1초 쉬고 두 번 더
        return new DefaultErrorHandler(new FixedBackOff(1000, 2));
    }
}
```

**오류 처리기**(error handler)는 리스너가 예외를 던졌을 때 컨테이너가 부르는 객체예요. `DefaultErrorHandler` 빈을 하나 만들면 Boot가 모든 리스너에 붙여 줘요.

#### 실행 직전: 아무 설정도 안 하면 R2는 영원히 되풀이될까요, 한 번에 버려질까요?

#### 실행 직후: 열 번 부르고 조용히 넘어가요

**실행 결과: 아무 설정도 안 함**

```text out=spring/PoisonPill lines=5-10
[아무 설정도 안 함]
  R1 1번 부름    0.1초에 끝남
  R2 10번 부름   끝내 실패
  R3 1번 부름    4.4초에 끝남
  S1 1번 부름    0.3초에 끝남
  저장된 위치: 0번 파티션 3 / 1번 파티션 1
```

저장된 위치가 3이에요. R2는 처리되지 않았는데 **지나갔어요.** 남은 것은 아래의 로그뿐이에요.

> [!quote]- 원본: 버려진 R2가 남긴 로그와 나머지 세 설정
> ```text out=spring/PoisonPill
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=0, currentAttempts=10, maxAttempts=9] exhausted for lab06-poison-c6b9-0@1
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.PoisonPill$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 늘 실패해요
> [아무 설정도 안 함]
>   R1 1번 부름    0.1초에 끝남
>   R2 10번 부름   끝내 실패
>   R3 1번 부름    4.4초에 끝남
>   S1 1번 부름    0.3초에 끝남
>   저장된 위치: 0번 파티션 3 / 1번 파티션 1
> 
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=1000, currentAttempts=3, maxAttempts=2] exhausted for lab06-poison-580d-0@1
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.PoisonPill$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 늘 실패해요
> [1초 쉬고 두 번 더]
>   R1 1번 부름    0.0초에 끝남
>   R2 3번 부름    끝내 실패
>   R3 1번 부름    2.5초에 끝남
>   S1 1번 부름    2.5초에 끝남
>   저장된 위치: 0번 파티션 3 / 1번 파티션 1
> 
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=1000, currentAttempts=3, maxAttempts=2] exhausted for lab06-poison-27e4-0@1
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.PoisonPill$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 늘 실패해요
> [1초 쉬고 두 번 더, 스레드 둘]
>   R1 1번 부름    0.0초에 끝남
>   R2 3번 부름    끝내 실패
>   R3 1번 부름    2.5초에 끝남
>   S1 1번 부름    0.3초에 끝남
>   저장된 위치: 0번 파티션 3 / 1번 파티션 1
> 
> [1초마다 끝없이, 6초 동안]
>   R1 1번 부름    0.0초에 끝남
>   R2 7번 부름    끝내 실패
>   R3 0번 부름    한 번도 못 받음
>   S1 0번 부름    한 번도 못 받음
>   저장된 위치: 0번 파티션 1 / 1번 파티션 null
> ```

**정확히 말하면**, 기본값은 `FixedBackOff(0, 9)`예요. 쉬지 않고 아홉 번 더 불러요. 다 쓰면 회수자(recoverer)를 부르는데, 기본 회수자는 `Backoff … exhausted` 로그를 남기는 것이 전부예요. 회수자가 예외 없이 끝나면 컨테이너는 그 레코드가 **해결된 것으로** 보고 위치를 넘겨요.

### 그 자리에서 기다리면 누가 함께 기다릴까요

**실행 결과: 1초 쉬고 두 번 더, 스레드 하나**

```text out=spring/PoisonPill lines=16-21
[1초 쉬고 두 번 더]
  R1 1번 부름    0.0초에 끝남
  R2 3번 부름    끝내 실패
  R3 1번 부름    2.5초에 끝남
  S1 1번 부름    2.5초에 끝남
  저장된 위치: 0번 파티션 3 / 1번 파티션 1
```

**실행 결과: 스레드를 둘로 늘렸을 때, 그리고 끝없이 되풀이할 때**

```text out=spring/PoisonPill lines=27-39
[1초 쉬고 두 번 더, 스레드 둘]
  R1 1번 부름    0.0초에 끝남
  R2 3번 부름    끝내 실패
  R3 1번 부름    2.5초에 끝남
  S1 1번 부름    0.3초에 끝남
  저장된 위치: 0번 파티션 3 / 1번 파티션 1

[1초마다 끝없이, 6초 동안]
  R1 1번 부름    0.0초에 끝남
  R2 7번 부름    끝내 실패
  R3 0번 부름    한 번도 못 받음
  S1 0번 부름    한 번도 못 받음
  저장된 위치: 0번 파티션 1 / 1번 파티션 null
```

- **R3은 늘 기다려요.** 같은 파티션이니까요. R2를 포기한 2초 뒤에야 받았어요.
- **S1은 스레드에 달렸어요.** 스레드가 하나면 옆 파티션인데도 함께 기다려요. 쉬는 동안 그 스레드가 자고 있거든요. 둘이면 0.3초에 끝났어요.
- 끝없이 되풀이하면 R3은 영영 못 와요.

스레드가 하나일 때 S1의 때는 돌릴 때마다 달라요. 이 기록에서는 6초 내내 못 받았고, 앞서 시험 삼아 돌렸을 때는 1초 만에 받은 적도 있어요. 한 번의 poll에 R2, R3, S1이 함께 왔을 때 R2가 앞이면, 컨테이너가 **뒤의 것까지 모두 되감기** 때문이에요. 차례가 앞이면 살고, 뒤면 함께 되돌아가요.

> [!note]- 쉬는 시간이 0인데 왜 4초가 넘게 걸렸을까요
> 실패하면 컨테이너는 그 자리로 되감고(seek) 브로커에서 다시 가져와요. 읽을 것이 적으면 브로커는 `fetch.max.wait.ms`(기본 500ms)까지 기다렸다 답해요. 이것이 아홉 번 쌓였어요.
>
> ```text out=spring/ZeroWait
> 기본값                 R2를 10번 부르고 R3까지 4.6초
> fetch.max.wait.ms=50   R2를 10번 부르고 R3까지 0.5초
> seekAfterError=false   R2를 10번 부르고 R3까지 0.9초
> ```
>
> 되감지 않게 하는 설정도 있어요. 받아 둔 것을 메모리에 쥐고 다시 줘요.
>
> ```java src=ZeroWait#keep
> @Bean DefaultErrorHandler errorHandler() {
>     var handler = new DefaultErrorHandler();   // 기본값: 쉬지 않고 아홉 번 더
>     handler.setSeekAfterError(false);          // 되감지 않고 받아 둔 것을 다시 줘요
>     return handler;
> }
> ```
>
> 그러니 "열 번"이 몇 초인지는 설정마다 달라요. 읽을 것이 쌓여 있을 때는 훨씬 짧게 끝나기도 해요. 횟수로 견디는 시간을 셈하면 안 되는 까닭이에요.

### 다른 토픽에서 기다리게 할 수도 있어요

R2가 두 번 실패하고 세 번째에 성공하는 상황이에요. 뒤의 R3은 멀쩡해요.

**코드: 그 자리에서 기다리기(blocking retry)**

```java src=ThirdTime#here
@EnableAutoConfiguration
static class WaitHere {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void on(ConsumerRecord<String, String> r) throws Exception { pay(r); }

    @Bean DefaultErrorHandler errorHandler() {
        // 1초씩, 세 번까지 더
        return new DefaultErrorHandler(new FixedBackOff(1000, 3));
    }
}
```

**코드: 재시도 토픽으로 옮겨서 기다리기(non-blocking retry)**

```java src=ThirdTime#aside
@EnableAutoConfiguration
static class WaitAside {
    @RetryableTopic(attempts = "4",                    // 처음 한 번 + 세 번 더
            backOff = @BackOff(delay = 1000, multiplier = 2),
            topicSuffixingStrategy = SUFFIX_WITH_INDEX_VALUE)
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void on(ConsumerRecord<String, String> r) throws Exception { pay(r); }
}
```

**재시도 토픽**(retry topic)은 실패한 레코드를 잠깐 옮겨 두는 다른 토픽이에요. 원래 파티션은 바로 다음으로 가고, 옮긴 것은 정한 때가 되면 같은 메서드가 다시 받아요. `@RetryableTopic`을 붙이면 토픽과 소비자를 Spring이 만들어요.

![[kf-32-3_두_기다림.svg]]

**실행 결과: 재시도 토픽으로 옮겼을 때**

```text out=spring/ThirdTime part=2
[재시도 토픽으로 옮겨 1초, 2초 기다리기]
  0.0초  A:R1 APPLIED   원래 토픽
  0.0초  A:R2 실패      원래 토픽
  0.1초  A:R3 APPLIED   원래 토픽
  1.0초  A:R2 실패      재시도 토픽(0)
  3.0초  A:R2 APPLIED   재시도 토픽(1)
  지급 3건, 잔액 600점, 저장된 위치 3
  스프링이 만든 토픽: -dlt, -retry-0, -retry-1, -retry-2
```

R3은 바로 끝났어요. 둘 다 지급 3건, 600점으로 맞아요. 대신 토픽이 넷 더 생겼고(`-retry-0`부터 `-dlt`까지), 처리 **순서**가 R1, R3, R2로 바뀌었어요.

> [!quote]- 원본: 두 방법 모두
> ```text out=spring/ThirdTime
> [그 자리에서 1초씩 기다리기]
>   0.0초  A:R1 APPLIED   원래 토픽
>   0.1초  A:R2 실패      원래 토픽
>   1.1초  A:R2 실패      원래 토픽
>   2.1초  A:R2 APPLIED   원래 토픽
>   2.1초  A:R3 APPLIED   원래 토픽
>   지급 3건, 잔액 600점, 저장된 위치 3
>   스프링이 만든 토픽: 없음
> 
> [재시도 토픽으로 옮겨 1초, 2초 기다리기]
>   0.0초  A:R1 APPLIED   원래 토픽
>   0.0초  A:R2 실패      원래 토픽
>   0.1초  A:R3 APPLIED   원래 토픽
>   1.0초  A:R2 실패      재시도 토픽(0)
>   3.0초  A:R2 APPLIED   재시도 토픽(1)
>   지급 3건, 잔액 600점, 저장된 위치 3
>   스프링이 만든 토픽: -dlt, -retry-0, -retry-1, -retry-2
> ```

### 순서가 바뀌면 틀리는 일도 있어요

반납 세 건은 서로 남이라 순서가 바뀌어도 괜찮았어요. 같은 자전거 B17의 상태라면요? 8(확보), 9(반납), 10(대여 가능) 중 8이 처음에 실패해요.

![[kf-32-4_앞지르기.svg]]

**코드: 같은 사건을 두 방법으로 지도에 적기**

```java src=Overtake#listener
@RetryableTopic(attempts = "3", backOff = @BackOff(delay = 1000))
@KafkaListener(topics = "${topic}", groupId = "${group}")
void on(ConsumerRecord<String, String> r) {
    String[] v = r.value().split(",");
    var now = new Seen(Integer.parseInt(v[0]), v[1]);
    if (now.version == 8 && !order.contains("8 실패")) {
        order.add("8 실패");
        throw new IllegalStateException("지도 서버가 잠깐 응답을 안 해요");
    }
    order.add(now.version + " 처리");
    trusting.put(r.key(), now);                             // 온 대로 믿기
    checking.merge(r.key(), now,                            // 번호가 클 때만
            (old, it) -> it.version > old.version ? it : old);
}
```

**실행 결과: 마지막에 남은 지도**

```text out=spring/Overtake
처리한 순서           [8 실패, 9 처리, 10 처리, 8 처리]
온 대로 믿은 지도     8번 확보
번호를 본 지도        10번 대여 가능
```

옛 상태가 새 상태를 덮어썼어요. 오류는 하나도 없어요. 업무 번호를 비교하면 막을 수 있어요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-27|27장]]의 원본 버전). 번호가 없는 사건이라면 재시도 토픽을 쓰면 안 돼요.

### 얼마나, 어떻게 기다릴까요

**첫째, 견딜 시간을 정하고 거꾸로 셈해요.** 1초씩 세 번이면 3초예요. DB 전환에 30초가 걸린다면 턱없이 모자라요. 간격을 1초, 2초, 4초로 늘리면(지수 백오프) 적은 횟수로 오래 견디면서 아픈 서버를 덜 두드려요.

**둘째, 흩뜨려요.** 소비자 60줄이 같은 순간에 실패했다면, 같은 간격으로 기다린 뒤 **같은 순간에** 다시 몰려요.

![[kf-32-5_한꺼번에_두드림.svg]]

**코드: 간격을 늘리고 앞뒤로 흩뜨리기**

```java src=Herd#backoff
var wait = new ExponentialBackOff(1000, 2.0);   // 1초, 2초, 4초, 8초 ...
wait.setMaxInterval(8000);                      // 아무리 길어도 8초
wait.setJitter(jitter);                         // 앞뒤로 흩뜨릴 폭(밀리초)
```

**실행 결과: 5초 멈춘 DB를 60줄이 다시 두드린 순간**

```text out=spring/Herd
흩뜨리지 않음   두드린 순간(0.1초 칸) 3곳, 한 칸에 가장 많이 60번
                DB가 돌아온 뒤 처음 온 때 7.0초, 마지막 7.0초
앞뒤로 흩뜨림   두드린 순간(0.1초 칸) 59곳, 한 칸에 가장 많이 15번
                DB가 돌아온 뒤 처음 온 때 5.4초, 마지막 10.0초
```

이 흩뜨림을 **지터**(jitter)라고 불러요. 이 결과는 Kafka 없이 대기 시간만 셈한 것이고, 무작위라 돌릴 때마다 조금씩 달라요.

**셋째, 한 번 쉬는 시간이 `max.poll.interval.ms`(기본 5분)를 넘으면 안 돼요.** 쉬는 동안 컨테이너 스레드는 poll을 못 불러요. 넘으면 그룹에서 쫓겨나고, 다른 소비자가 처음부터 다시 해요. 이 시간을 6초로 줄여서 재현했어요.

**실행 결과: 합은 12초지만 한 번은 3초**

```text out=spring/WaitTooLong lines=5-12
[3초씩 네 번 쉼: 합은 12초지만 한 번은 3초]
     0초 R1 받음 (소비자 0)
     3초 R1 받음 (소비자 0)
     6초 R1 받음 (소비자 0)
     9초 R1 받음 (소비자 0)
    12초 R1 받음 (소비자 0)
    13초 R2 받음 (소비자 0)
  저장된 위치 2
```

**실행 결과: 10초를 한 번에 쉼, 소비자 둘**

```text out=spring/WaitTooLong lines=32-38
[같은 설정, 소비자 둘]
     0초 R1 받음 (소비자 0)
     9초 R1 받음 (소비자 1)
    10초 그룹에서 쫓겨남 (소비자 0)
    15초 R1 받음 (소비자 0)
    15초 R2 받음 (소비자 0)
  저장된 위치 2
```

합이 아니라 **한 번**이 문제예요. 한 번 쉴 때마다 poll을 부르거든요. 소비자가 둘이면 소비자 1이 자리를 이어받아 R1을 또 불렀어요. 횟수도 처음부터 다시 세요. 소비자가 바뀔 때마다 횟수가 0이 되니, 재할당이 잦으면 정한 횟수보다 훨씬 많이 부를 수 있어요.

> [!note]- 꼭 길게 쉬어야 한다면: 자지 말고 멈춤을 걸어요
> ```java src=WaitTooLong#pausing
> static class Pausing extends App {
>     @Bean ThreadPoolTaskScheduler taskScheduler() { return new ThreadPoolTaskScheduler(); }
>     @Bean DefaultErrorHandler errorHandler(KafkaListenerEndpointRegistry containers,
>             ThreadPoolTaskScheduler clock) {
>         // 자지 않고 "잠시 멈춤"을 걸어요. poll은 계속 부르니 쫓겨나지 않아요
>         var pause = new ContainerPausingBackOffHandler(
>                 new ListenerContainerPauseService(containers, clock));
>         return new DefaultErrorHandler(null, new FixedBackOff(10_000, 1), pause);
>     }
> }
> ```
>
> 컨테이너를 잠시 멈춤(pause) 상태로 두고 poll은 계속 불러요. 10초를 쉬어도 쫓겨나지 않았어요.
>
> ```text out=spring/WaitTooLong
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=3000, currentAttempts=5, maxAttempts=4] exhausted for lab06-long-8528-0@0
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.WaitTooLong$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 아직 안 돼요
> [3초씩 네 번 쉼: 합은 12초지만 한 번은 3초]
>      0초 R1 받음 (소비자 0)
>      3초 R1 받음 (소비자 0)
>      6초 R1 받음 (소비자 0)
>      9초 R1 받음 (소비자 0)
>     12초 R1 받음 (소비자 0)
>     13초 R2 받음 (소비자 0)
>   저장된 위치 2
> 
> WARN  ConsumerCoordinator - [Consumer clientId=consumer-lab06-long-50224ba3-2, groupId=lab06-long-50224ba3] consumer poll timeout has expired. This means the time between subsequent calls to poll() was longer than the configured max.poll.interval.ms, which typically implies that the poll loop is spending too much time processing messages. You can address this either by increasing max.poll.interval.ms or by reducing the maximum size of batches returned in poll() with max.poll.records.
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=10000, currentAttempts=2, maxAttempts=1] exhausted for lab06-long-db83-0@0
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.WaitTooLong$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 아직 안 돼요
> [10초를 한 번에 쉼: 자면서 기다리기]
>      0초 R1 받음 (소비자 0)
>     10초 그룹에서 쫓겨남 (소비자 0)
>     10초 R1 받음 (소비자 0)
>     11초 R2 받음 (소비자 0)
>   저장된 위치 2
> 
> WARN  ConsumerCoordinator - [Consumer clientId=consumer-lab06-long-bd4435c7-3, groupId=lab06-long-bd4435c7] consumer poll timeout has expired. This means the time between subsequent calls to poll() was longer than the configured max.poll.interval.ms, which typically implies that the poll loop is spending too much time processing messages. You can address this either by increasing max.poll.interval.ms or by reducing the maximum size of batches returned in poll() with max.poll.records.
> WARN  ConsumerCoordinator - [Consumer clientId=consumer-lab06-long-bd4435c7-4, groupId=lab06-long-bd4435c7] consumer poll timeout has expired. This means the time between subsequent calls to poll() was longer than the configured max.poll.interval.ms, which typically implies that the poll loop is spending too much time processing messages. You can address this either by increasing max.poll.interval.ms or by reducing the maximum size of batches returned in poll() with max.poll.records.
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=10000, currentAttempts=2, maxAttempts=1] exhausted for lab06-long-bf9d-0@0
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.WaitTooLong$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 아직 안 돼요
> [같은 설정, 소비자 둘]
>      0초 R1 받음 (소비자 0)
>      9초 R1 받음 (소비자 1)
>     10초 그룹에서 쫓겨남 (소비자 0)
>     15초 R1 받음 (소비자 0)
>     15초 R2 받음 (소비자 0)
>   저장된 위치 2
> 
> ERROR DefaultErrorHandler - Backoff FixedBackOffExecution[interval=10000, currentAttempts=2, maxAttempts=1] exhausted for lab06-long-67a5-0@0
> org.springframework.kafka.listener.ListenerExecutionFailedException: Listener method 'void ch32.WaitTooLong$App.on(org.apache.kafka.clients.consumer.ConsumerRecord<java.lang.String, java.lang.String>)' threw exception
> 	Suppressed: org.springframework.kafka.listener.ListenerExecutionFailedException: Restored Stack Trace
> Caused by: java.lang.IllegalStateException: 아직 안 돼요
> [10초를 한 번에 쉼: 멈춤을 걸고 기다리기]
>      0초 R1 받음 (소비자 0)
>     10초 R1 받음 (소비자 0)
>     11초 R2 받음 (소비자 0)
>   저장된 위치 2
> ```

### 일부러 깨 봐요: 모든 실패를 세 번씩 똑같이

반납 20건이에요. R5는 이용 시간이 "사십 분"이라 숫자가 아니고, R9는 180분을 넘겼고, R13은 협력사에 알리다 답이 끊겨요. 게다가 처음 4초 동안 DB가 안 돼요.

**코드: 리스너가 부르는 업무 함수**

```kotlin src=FourKinds#pay
fun pay(ride: String, minutes: String): Outcome {
    val used = minutes.toIntOrNull()
        ?: throw Unreadable("이용 시간이 숫자가 아니에요")
    if (used > 180) return Rejected("180분을 넘겨 점수가 없어요")
    if (System.currentTimeMillis() < dbBackAt) throw Busy("DB에 못 붙어요")
    if (ride == "R13") tellPartner(ride)
    return Paid(200)
}

fun tellPartner(ride: String) {
    if (asks && partner.containsKey(ride)) return  // 이미 받았는지 먼저 물어요
    val times = partner.merge(ride, 1, Int::plus)       // 협력사는 받았는데
    if (times == 1) throw NoAnswer("답이 오다가 끊겼어요")  // 우리는 몰라요
}
```

**코드: 무엇이든 0.5초씩 두 번 더**

```kotlin src=FourKinds#same
open class SameForAll : PayApp() {
    @Bean open fun errorHandler() =
        // 모두 세 번
        DefaultErrorHandler({ r, _ -> keep(r) }, FixedBackOff(500, 2))
}
```

**실행 결과: 모두 세 번씩**

```text out=spring/FourKindsKt lines=1-4
[모두 세 번씩]
  지급 16건, 업무상 거절 [R9], 격리 [R1, R2, R5]
  부른 횟수: 멀쩡한 R1 3번, 내용이 깨진 R5 3번, 거절된 R9 1번
  협력사가 R13을 받은 횟수 2번
```

- 멀쩡한 R1, R2가 **격리**됐어요. DB가 4초 아픈데 1초만 견뎠거든요.
- 깨진 R5를 **세 번** 불렀어요. 결과는 처음부터 정해져 있었어요.
- 협력사는 R13을 **두 번** 받았어요. 결과를 모르는 것을 다시 보냈으니까요.
- R9는 한 번으로 끝났어요. 예외가 아니라 결과로 돌려줬기 때문이에요.

### 고치고 다시 재요: 종류마다 다르게

**코드: 예외의 종류로 기다릴 방법을 고르기**

```kotlin src=FourKinds#each
open class EachItsOwn : PayApp() {
    @Bean open fun errorHandler() =
        DefaultErrorHandler({ r, _ -> keep(r) }, FixedBackOff(0, 0)).apply {
            setBackOffFunction { _, e ->
                when (e) {
                    is Busy -> ExponentialBackOff(200, 2.0)       // 될 때까지,
                        .apply { maxInterval = 1000 }  // 길어도 1초마다
                    is NoAnswer -> FixedBackOff(500, 3)  // 물어보며 세 번 더
                    else -> null                                  // 바로 격리
                }
            }
        }
}
```

협력사에 보내는 함수는 다시 보내기 전에 "이미 받았나요?"를 먼저 묻게 했어요(위의 `asks`).

**실행 결과: 종류마다 다르게**

```text out=spring/FourKindsKt lines=6-9
[종류마다 다르게]
  지급 18건, 업무상 거절 [R9], 격리 [R5]
  부른 횟수: 멀쩡한 R1 7번, 내용이 깨진 R5 1번, 거절된 R9 1번
  협력사가 R13을 받은 횟수 1번
```

격리는 진짜 깨진 R5 하나뿐이고, 협력사는 한 번만 받았어요. R1은 DB가 돌아올 때까지 일곱 번 불렸어요.

**남는 위험**: `Busy`를 될 때까지 되풀이하니, DB가 한 시간 멈추면 파티션도 한 시간 멈춰요. 이것은 **일부러 고른 것**이에요. DB가 없으면 다음 레코드도 어차피 못 해요. 격리해 봐야 멀쩡한 레코드 수만 건을 사람이 되돌려야 하고요. 대신 밀린 시간이 정한 선을 넘으면 사람을 깨워야 해요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]). 협력사가 "받았나요?"를 물을 길을 주지 않는다면 다시 보내기의 중복은 상대의 중복 방지 키로만 막을 수 있어요([[KF-6부_한_번_처리했다는_말의_범위#^kf-23|23장]]).

### 예외를 삼키면 재시도도 없어요

"한 건 때문에 멈추면 안 되니까" 하고 `try-catch`로 감싸 로그만 찍는 코드가 많아요. 원장에 적은 뒤 잔액을 더하다가 처음 한 번 실패하는 상황이에요.

**코드: DB 트랜잭션 안에서 삼키는 자리**

```java src=Swallowed#inside
@Transactional
public void pay(String ride) {
    db.update("INSERT INTO payout VALUES ('A',?,'RETURN','U1',200,'E1')", ride);
    try {
        addBalance();                       // 여기서 처음 한 번 실패해요
    } catch (IllegalStateException e) {
        if (!where.equals("안에서 삼킴")) throw e;
    }                                       // 삼키면 정상 반환 → DB 커밋
}
```

**코드: 리스너에서 삼키는 자리**

```java src=Swallowed#outside
@KafkaListener(topics = "${topic}", groupId = "${group}")
void on(ConsumerRecord<String, String> r) {
    calls.incrementAndGet();
    try {
        pay.pay(r.value());
    } catch (IllegalStateException e) {
        if (!where.equals("리스너에서 삼킴")) throw e;
    }                                       // 삼키면 정상 반환 → 위치 저장
}
```

**실행 결과: 어디서 삼켰나에 따라**

```text out=spring/Swallowed
                    부른 횟수   원장    잔액    저장된 위치
안에서 삼킴         1번         1건     0점     1
리스너에서 삼킴     1번         0건     0점     1
끝까지 던짐         2번         1건     200점   1
```

| 어디서 | DB는 | 위치는 | 손님은 |
|---|---|---|---|
| 트랜잭션 안에서 삼킴 | **반만** 커밋(원장 1건, 잔액 0점) | 넘어감 | 원장에는 줬다고 적혀 있고 잔액은 없음 |
| 리스너에서 삼킴 | 되돌림 | 넘어감 | 아무 데도 안 남음 |
| 끝까지 던짐 | 되돌림 | 그대로 → 다시 와서 성공 | 200점 |

던지면 DB는 되돌아가고 위치는 그대로라 다시 올 수 있어요. **실패를 처리하는 자리는 `try-catch`가 아니라 오류 처리기예요.**

반대로 던지면 안 되는 것도 있어요. `Exception`이 아니라 `Error`를 던지면 오류 처리기를 **거치지 않고** 컨테이너가 멈춰요. 코틀린의 `TODO()`도 `Error`를 던져요.

**실행 결과: 리스너가 Error를 던졌을 때**

```text out=spring/ThrewError lines=6-8
앱은 켜져 있나요?        예
리스너는 돌고 있나요?    아니요 (멈춘 까닭: ERROR)
받은 것 [R1, R2], 저장된 위치 1, 토픽의 끝 4
```

앱은 켜져 있고 리스너만 멈췄어요. 상태 확인 주소는 "정상"이라고 답할 거예요. 컨테이너가 멈출 때 오는 사건을 듣고 알려야 해요.

**코드: 멈춘 까닭을 듣기**

```java src=ThrewError#event
// 컨테이너가 멈추면 알려 줘요
@EventListener void onStop(ConsumerStoppedEvent e) {
    stopped = e.getReason().name();
}
```

### 무엇을 고를까요

| 상황 | 고르기 |
|---|---|
| 같은 키의 순서가 중요함(자전거 상태) | 그 자리에서 기다리기. 멈추는 시간의 한도를 정하고 격리 |
| 레코드끼리 남이고 한두 건만 아픔(손님마다 다른 협력사 호출) | 재시도 토픽 |
| 모두가 쓰는 DB가 멈춤 | 그 자리에서 간격을 늘려 되풀이. 옮겨 봐야 다음 것도 실패해요 |
| 내용이 깨짐 | 되풀이 없이 바로 격리 |
| 결과를 모름 | 먼저 묻기. 못 물으면 상대의 중복 방지 키 |
| 업무상 거절 | 결과로 저장하고 정상 반환 |

재시도 토픽은 아무 데나 붙일 수 없어요.

| 함께 쓰고 싶은 것 | 그 자리 재시도 | `@RetryableTopic` |
|---|---|---|
| 한 건 리스너 | 됨 | 됨 |
| 묶음 리스너 | 됨(실패한 자리를 알려 줘야 함, [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]]) | **지원 안 함** |
| 컨테이너의 Kafka 트랜잭션([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-30\|30장]]) | `DefaultAfterRollbackProcessor`가 대신함 | **지원 안 함** |
| 저장 방식 | 아무거나 | RECORD를 권함 |
| 같은 키의 순서 | 지켜짐 | **안 지켜짐** |

> [!warning] 재시도를 여러 겹 쌓지 마세요
> HTTP 클라이언트가 3번, 서비스 메서드의 `@Retryable`이 3번, 오류 처리기가 10번이면 협력사는 한 건에 90번을 받아요. 되풀이하는 자리는 **한 곳**으로 정해요. 보통은 오류 처리기예요.

> [!note]- 버전 차이
> - `DefaultErrorHandler`는 Spring Kafka 2.8에서 생겼어요. 그 전에는 한 건용(`SeekToCurrentErrorHandler`)과 묶음용이 따로였어요.
> - `@RetryableTopic`은 2.7부터예요. 4.0에서 Spring Retry 의존성이 빠지면서 `@Backoff`가 `@BackOff`(대문자 O)로 바뀌었어요. 옛 예제를 그대로 옮기면 컴파일이 안 돼요.
> - `ContainerPausingBackOffHandler`와 `seekAfterError`는 2.9부터예요.
> - `ExponentialBackOff.setJitter`는 Spring Framework 7.0에서 확인했어요. 없는 버전이라면 간격에 무작위 값을 더한 `BackOff`를 직접 만들어요.
> - `max.poll.interval.ms`의 기본값 5분은 Kafka 3.8과 4.2가 같아요.

### 스스로 확인하기

**핵심 세 문장**

1. 되풀이할지는 "기다리면 나아지나?"로 정해요. 아니면 바로 치워요.
2. 그 자리에서 기다리면 뒤가 멈추고, 옮겨서 기다리면 순서가 깨져요.
3. 횟수를 다 쓴 레코드는 기본값에서 로그만 남기고 사라져요. 갈 곳을 정해 줘야 해요.

**직접 바꿔 볼 과제**: `FourKinds`의 `EachItsOwn`에서 `Busy`를 될 때까지가 아니라 `FixedBackOff(500, 5)`로 바꾸면, 4초 동안 멈춘 DB 앞에서 몇 건이 격리될까요? [[KF_연습문제#^ex-32|연습문제 32]] · [[KF_연습문제_해설#^sol-32|해설 32]]

**면접 질문**: "소비자가 특정 메시지에서 계속 실패해 뒤가 밀리고 있습니다. 어떻게 하시겠습니까?" [[KF_면접_질문#^iv-32|면접 질문 32]]

- 꼬리 질문: 재시도 토픽을 쓰면 무엇을 잃습니까?

**다음 장으로 넘어갈 기준**: 우리 서비스의 실패를 네 종류로 나눠 적고, 종류마다 견딜 시간을 말할 수 있으면 돼요. 이제 포기한 레코드를 버리지 않고 옮겨 둘 차례예요. 옮기면 끝난 걸까요?

### 출처

- 기본 횟수, 기본 회수자, 바로 포기하는 예외, `Error`의 처리: [Spring Kafka, Handling Exceptions](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html)
- 재시도 토픽의 동작, 잃는 순서, RECORD 권장: [How the Pattern Works](https://docs.spring.io/spring-kafka/reference/retrytopic/how-the-pattern-works.html). 컨테이너 트랜잭션과 함께 못 쓰는 것: [Non-Blocking Retries](https://docs.spring.io/spring-kafka/reference/retrytopic.html)
- `@BackOff`로 바뀐 것: [Spring Kafka, Change History](https://docs.spring.io/spring-kafka/reference/appendix/change-history.html)의 "Spring Retry Dependency Removal"
- `max.poll.interval.ms`, `fetch.max.wait.ms`: [Kafka 4.2, Consumer Configs](https://kafka.apache.org/42/configuration/consumer-configs/)
- 뒤의 것까지 되감는 줄: 소스 `SeekUtils.doSeeks`(v4.1.3)
- 직접 실행: `spring/ThirdTime`(시나리오 [[KF_검증_기록과_참고자료#^e04|E04]]), `spring/PoisonPill`, `spring/ZeroWait`, `spring/Overtake`, `spring/Herd`, `spring/WaitTooLong`, `spring/FourKindsKt`, `spring/Swallowed`, `spring/ThrewError`. **증거의 수준**: 부른 횟수와 시각은 리스너가 적었고, 저장된 위치는 따로 연 Admin 연결로 물었어요. 대기 시간은 이 컴퓨터에서 잰 것이라 절대값보다 차이를 보세요. 확인한 날 2026-12-24.

---

## 33장. DLT에 옮겼다면 업무는 끝난 걸까? ^kf-33

### 먼저 답부터

**아니요. 옮긴 것은 뒤의 레코드를 살린 것뿐이에요. 그 손님은 아직 점수를 못 받았어요. 누군가 까닭을 고치고 다시 넣거나 닫아야 끝나요.**

![[kf-33-1_격리는_중간역.svg]]

- 격리는 **성공이 아니라 미해결**로 세요. 받은 것 = 끝난 것 + 닫은 것 + 격리된 것이에요.
- 격리하기도 실패해요. 그때는 **넘어가지 말고 멈춰야** 해요.
- 다시 넣기는 두 번 일어나요. 버튼을 두 번 눌러도 지급은 한 번이어야 해요.

### 어떤 일이 있었나요

> 실패한 레코드를 격리 토픽으로 보내게 고쳤어요. 더는 멈추지 않으니 팀 모두 안심했어요. 석 달 뒤 회계팀이 물었어요. "반납은 12,340건인데 지급은 12,303건이에요. 37건은 어디 있나요?" 격리 토픽을 열어 보니 비어 있었어요. 보관 기간 7일이 지나 지워졌거든요.

이 장을 마치면 격리 토픽을 만들고, 격리된 것을 까닭별로 정리하고, 안전하게 다시 넣고, 마지막에 건수를 맞출 수 있어요.

### 격리 토픽은 이렇게 생겼어요

처리할 수 없는 레코드를 조사하고 복구하려고 따로 모아 두는 토픽을 **Dead Letter Topic**이라고 해요. 죽은 편지(배달할 수도 돌려보낼 수도 없는 우편물)를 모으는 곳에서 온 이름이에요. 이 책에서는 **격리 토픽**, 줄여서 **DLT**라고 써요. Kafka에 특별한 종류의 토픽이 있는 것은 아니에요. 이름만 `-dlt`로 끝나는 **보통 토픽**이고, 보내는 일도 브로커가 아니라 소비자 앱이 해요.

[[KF-9부_실패한_레코드를_다루다#^kf-32|32장]]에서 다 쓰고 버려지던 레코드를 여기로 보내요.

**코드: 되풀이해도 소용없는 충돌은 바로, 나머지는 세 번 뒤에 격리**

```java src=IntoDlt#app
static class Conflict extends RuntimeException {
    Conflict(String why) { super(why); }
}

@EnableAutoConfiguration
static class App {
    @KafkaListener(topics = "${topic}", groupId = "rewards")
    void on(ConsumerRecord<String, String> r) throws Exception {
        calls.add(r.value());
        if (Rewards.apply(pg, Rewards.Event.of(r)).equals("CONFLICT"))
            throw new Conflict("같은 사건 ID, 다른 내용");
    }

    @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
        var handler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(kafka),  // <토픽>-dlt로 보내요
                new FixedBackOff(1000, 2));
        handler.addNotRetryableExceptions(Conflict.class);  // 이것은 바로 격리
        return handler;
    }
}
```

`DeadLetterPublishingRecoverer`는 32장에서 본 회수자 가운데 하나예요. 로그를 찍는 대신 `<원래 토픽>-dlt`로 보내요.

E1이 200점으로 왔다가, 같은 사건 ID로 900점이 또 왔어요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]의 `CONFLICT`). 어느 쪽이 맞는지 프로그램은 몰라요.

**실행 결과: 격리된 한 건과 헤더**

```text out=spring/IntoDlt
리스너가 받은 것   [E1,200, E2,200, E1,900, E4,200]
지급 원장          [R1 200, R4 200], 저장된 위치 4
격리 토픽          1건

0번 파티션, 키 A:R1, 값 E1,900
  kafka_dlt-exception-fqcn               67바이트  org.springframework.kafka....
  kafka_dlt-exception-cause-fqcn         21바이트  ch33.IntoDlt$Conflict
  kafka_dlt-exception-message           204바이트  Listener method 'void ch33...
  kafka_dlt-exception-stacktrace       4069바이트  org.springframework.kafka....
  kafka_dlt-original-topic               15바이트  lab06-into
  kafka_dlt-original-partition            4바이트  2
  kafka_dlt-original-offset               8바이트  2
  kafka_dlt-original-timestamp            8바이트  (시각)
  kafka_dlt-original-timestamp-type      10바이트  CreateTime
  kafka_dlt-original-consumer-group       7바이트  rewards
```

- 리스너는 네 건을 한 번씩만 받았어요. 충돌은 되풀이하지 않았고, 뒤의 E4는 바로 지급됐어요.
- 키와 값은 원본 그대로예요. **어디서 왔는지**(토픽, 파티션, 위치, 그룹)와 **왜 왔는지**(예외)는 헤더에 붙었어요.
- 헤더에서 가장 큰 것은 스택 추적이에요. 값은 6바이트인데 스택은 4,000바이트가 넘어요.

**정확히 말하면**, 기본으로는 원래와 **같은 번호의 파티션**에 보내요. DLT의 파티션이 더 적으면 번호를 정하지 않고 보내서 키로 정해지게 해요. 이 실험에서 원래는 2번이었는데 격리는 0번이에요. DLT에 파티션이 하나뿐이거든요. DLT는 **미리 만들어 두고, 보관 기간을 원래 토픽보다 길게** 잡아요. 여기서는 30일로 했어요. 7일짜리로 두면 휴가 한 번에 증거가 사라져요.

### 입력과 기대값: 세 까닭으로 격리된 세 건

반납 다섯 줄이 와요. 두 건은 정상이고 셋은 까닭이 서로 달라요.

| 보낸 것 | 결과 | 맞는 정리 |
|---|---|---|
| A:R1, E1, 200점 | 지급 | |
| A:R1, E1, 900점 | 격리: 충돌 | 보내는 쪽 오류로 확인. **닫기** |
| C:R7, E7, 200점 | 격리: C 지역의 규칙이 없음 | 규칙을 넣고 **그대로 다시 넣기** |
| A:R3, E3, 이백 | 격리: 숫자가 아님 | 값을 **고쳐서** 넣기 |
| A:R4, E4, 200점 | 지급 | |

C:R7을 다시 넣는 버튼은 두 번 눌러요. 끝나면 지급은 몇 건이고, 원장에 C:R7은 몇 줄일까요?

토픽만으로는 "누가 언제 무엇을 했나"를 알 수 없어요. 그래서 DLT를 읽어 표에 적는 **격리 창구**를 만들어요.

**코드: 격리 장부. 원래 있던 자리가 열쇠예요**

```sql src=quarantine.sql#quarantine
CREATE TABLE quarantine (
  ticket      bigint GENERATED ALWAYS AS IDENTITY UNIQUE,   -- 사람이 부르는 번호
  origin      text,                    -- 처음 있던 자리. 예: returns-0@1
  consumer    text,                    -- 누가 처리하다 실패했나
  record_key  text NOT NULL,
  body        text NOT NULL,           -- 원본 그대로. 고치지 않아요
  reason      text NOT NULL,
  state       text NOT NULL DEFAULT 'OPEN',   -- OPEN → SENT → DONE 또는 CLOSED
  failed      int  NOT NULL DEFAULT 1,        -- 격리된 횟수
  PRIMARY KEY (origin, consumer)
);
CREATE TABLE quarantine_log (          -- 누가 언제 무엇을 했나. 더하기만 해요
  seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  ticket bigint NOT NULL, who text NOT NULL, did text NOT NULL,
  at timestamptz NOT NULL DEFAULT now()
);
```

**코드: DLT에서 온 한 건을 장부에 적기**

```java src=ch33/Desk#collect
/** 격리 토픽에서 온 한 건. 같은 자리에서 또 왔으면 줄을 늘리지 않고 횟수만 더해요. */
void collect(ConsumerRecord<String, String> r) throws Exception {
    String origin = origin(r),
           why = text(r, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN);
    pg.run("""
        INSERT INTO quarantine(origin, consumer, record_key, body, reason)
        VALUES (?, ?, ?, ?, ?) ON CONFLICT (origin, consumer) DO UPDATE
        SET state = 'OPEN', failed = quarantine.failed + 1""",
        origin, text(r, KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP),
        r.key(), r.value(), why.substring(why.lastIndexOf('$') + 1));
}

/** 처음 있던 자리. 다시 넣은 것이 또 실패해도 이 값은 바뀌지 않아요. */
static String origin(ConsumerRecord<?, ?> r) {
    if (r.headers().lastHeader(ORIGIN) != null) return text(r, ORIGIN);
    return text(r, KafkaHeaders.DLT_ORIGINAL_TOPIC)
            + "-" + number(r, KafkaHeaders.DLT_ORIGINAL_PARTITION)
            + "@" + number(r, KafkaHeaders.DLT_ORIGINAL_OFFSET);
}
```

`x-origin`은 다시 넣을 때 우리가 붙이는 헤더예요. 다시 넣은 것이 또 실패해 DLT로 돌아와도 **처음 자리**를 잃지 않게 해요.

**코드: 다시 넣기. 상태를 먼저 바꾼 사람만 보내요**

```java src=ch33/Desk#send
interface Send {
    void to(String key, String body, String origin) throws Exception;
}

/** 다시 넣기. OPEN인 것만, 정한 건수까지만, 정한 간격으로. */
int replay(List<Long> tickets, int limit, String who, Send send)
        throws Exception {
    int sent = 0;
    for (long t : tickets) {
        if (sent == limit) break;
        if (pg.run("""
            UPDATE quarantine SET state = 'SENT'
            WHERE ticket = ? AND state = 'OPEN'""", t) == 0) continue;
        String[] row = pg.rows("""
            SELECT record_key || '|' || body || '|' || origin
            FROM quarantine WHERE ticket = ?""", t).get(0).split("\\|");
        send.to(row[0], row[1], row[2]);          // 답까지 확인해요
        log(t, who, "다시 넣음 " + row[1]);
        sent++;
    }
    return sent;
}
```

`UPDATE … WHERE state = 'OPEN'`이 1줄을 바꾼 사람만 보낼 수 있어요. 두 번째 누름은 0줄이라 지나가요. `limit`는 한 번에 넣을 한도예요. 처음에는 몇 건만 넣고 결과를 본 뒤 늘려요.

#### 실행 직전: 버튼을 두 번 누르면 C:R7의 점수는 200점일까요, 400점일까요?

#### 실행 직후: 200점이에요. 창구가 한 번, 원장이 또 한 번 막아요

**실행 결과: 까닭을 안 고치고 넣었을 때**

```text out=spring/ReplayTwice lines=1-11
  1번 A:R1 E1,900 Conflict OPEN 1번 격리
  2번 C:R7 E7,200 NoRule OPEN 1번 격리
  3번 A:R3 E3,이백 Unreadable OPEN 1번 격리
  대사(처음): 받은 것 5 = 지급 2 + 닫음 0 + 안 끝남 3 → 맞음

[까닭을 안 고치고 다시 넣기]
  보냄 1건
  1번 A:R1 E1,900 Conflict OPEN 1번 격리
  2번 C:R7 E7,200 NoRule OPEN 2번 격리
  3번 A:R3 E3,이백 Unreadable OPEN 1번 격리
  대사(또 실패): 받은 것 5 = 지급 2 + 닫음 0 + 안 끝남 3 → 맞음
```

장부의 줄은 늘지 않고 2번의 격리 횟수만 2가 됐어요. DLT에는 네 줄이 있지만 **미해결은 여전히 3건**이에요. DLT의 줄 수를 세면 틀려요.

**실행 결과: 까닭을 고친 뒤**

```text out=spring/ReplayTwice lines=13-17
[C 지역의 규칙을 넣고, 먼저 미리 보기]
  대상 [2 C:R7 E7,200 이미 지급된 것 0]
  첫 번째 누름: 보냄 1건
  두 번째 누름: 보냄 0건
  창구를 안 거치고 억지로 또 넣음: 원장의 답 [REPLAY]
```

두 번째 누름은 0건이었어요. 창구를 거치지 않고 토픽에 억지로 한 번 더 넣어도 지급 원장이 `REPLAY`라고 답해요. 창구는 사람의 실수를, 원장은 기계의 중복을 막아요. **둘 다 있어야 해요.** 창구가 상태를 바꾼 뒤 보내기 전에 죽으면 `SENT`로 멈춘 줄이 남는데, 그것을 다시 보내도 되는 까닭이 원장이에요.

**실행 결과: 나머지 둘과 마지막 대사**

```text out=spring/ReplayTwice lines=19-29
[R3은 값을 고쳐서, R1은 넣지 않고 닫기]
  1번 A:R1 E1,900 Conflict CLOSED 1번 격리
  2번 C:R7 E7,200 NoRule DONE 2번 격리
  3번 A:R3 E3,이백 Unreadable DONE 1번 격리
  대사(끝): 받은 것 5 = 지급 4 + 닫음 1 + 안 끝남 0 → 맞음
이력
  2번 민지: 다시 넣음 E7,200
  2번 민지: 다시 넣음 E7,200
  3번 준호, 승인 민지: 고쳐서 넣음 E3,200
  1번 민지: 닫음: 보내는 쪽의 오류. 200점이 맞음
격리 토픽에는 그대로 4건이 남아 있어요
```

![[kf-33-4_대사.svg]]

**코드: 받은 것의 갈 곳을 모두 세기**

```java src=ReplayTwice#book
/** 대사: 받은 것 = 지급 + 닫음 + 아직 안 끝난 것 */
static void book(String when) throws Exception {
    long paid = pg.number("SELECT count(*) FROM payout"),
         closed = count("CLOSED"), open = count("OPEN") + count("SENT");
    show(when, paid, closed, open, paid + closed + open == 5);
}
static long count(String state) throws Exception {
    return pg.number("SELECT count(*) FROM quarantine WHERE state = ?", state);
}
```

### 고쳐서 넣을 때와 닫을 때

R3의 "이백"은 200의 오타로 보여요. 그래도 프로그램이 짐작해서 고치면 안 돼요. 금액이니까요.

**코드: 고친 값은 다른 사람이 승인해요**

```java src=ch33/Desk#fix
/** 값을 고쳐서 넣기. 원본은 그대로 두고, 고친 값과 승인한 사람을 이력에 남겨요. */
void replayFixed(long ticket, String fixed, String who, String approvedBy,
        Send send) throws Exception {
    if (who.equals(approvedBy))
        throw new IllegalArgumentException("다른 사람이 승인해요");
    if (pg.run("""
        UPDATE quarantine SET state = 'SENT'
        WHERE ticket = ? AND state = 'OPEN'""", ticket) == 0) return;
    String[] row = pg.rows("""
        SELECT record_key || '|' || origin
        FROM quarantine WHERE ticket = ?""", ticket).get(0).split("\\|");
    send.to(row[0], fixed, row[1]);
    log(ticket, who + ", 승인 " + approvedBy, "고쳐서 넣음 " + fixed);
}
```

**코드: 넣지 않고 닫을 때는 까닭을 남겨요**

```java src=ch33/Desk#close
/** 다시 넣지 않고 닫아요. 까닭과 정한 사람을 남겨요. */
void close(long ticket, String who, String why) throws Exception {
    pg.run("UPDATE quarantine SET state = 'CLOSED' WHERE ticket = ?", ticket);
    log(ticket, who, "닫음: " + why);
}
```

| 지켜야 할 것 | 왜 |
|---|---|
| 원본을 고치지 않아요 | 무엇이 틀렸었는지 보여 줄 증거예요. DLT도 원래 토픽도 그대로예요 |
| 누가, 누구의 승인으로, 무엇을 넣었는지 적어요 | 점수를 만들어 내는 일과 같아요 |
| 닫은 것도 세요 | 까닭 없이 줄어든 숫자는 분실이에요 |
| 창구를 여는 사람을 줄여요 | 다시 넣기 권한은 지급 권한이에요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46\|46장]]) |

### 어느 토픽에 다시 넣을까요

보상만 실패한 R2를 원래 토픽에 넣으면 어떻게 될까요? 원래 토픽은 통계 그룹도 읽어요.

![[kf-33-3_어디로_다시_넣나.svg]]

**실행 결과: 넣는 곳에 따라**

```text out=spring/WhereTo
원래 토픽으로        보상 [R1, R2, R3, R2]  통계 [R1, R2, R3, R2] = 반납 4건
보상 전용 토픽으로   보상 [R1, R2, R3, R2]  통계 [R1, R2, R3] = 반납 3건
```

통계가 네 건이 됐어요. 반납은 세 번뿐이었는데요. 실패한 그룹만 읽는 토픽을 따로 두고 거기로 넣어요. 리스너는 두 토픽을 함께 읽으면 돼요.

**코드: 원래 토픽과 다시 넣기 토픽을 함께 듣기**

```java src=ReplayTwice#listener
/** 원래 토픽과, 우리 그룹만 읽는 다시 넣기 토픽을 함께 들어요. */
@KafkaListener(topics = {"${topic}", "${topic}-rewards-replay"},
        groupId = "rewards")
void on(ConsumerRecord<String, String> r) throws Exception {
    String region = r.key().split(":")[0];
    if (!regions.contains(region))
        throw new NoRule(region + " 지역의 규칙이 없어요");
    if (!r.value().matches("E\\d+,\\d+"))
        throw new Unreadable("점수가 숫자가 아니에요");
    String result = Rewards.apply(pg, Rewards.Event.of(r));
    seen.add(result);
    if (result.equals("CONFLICT")) throw new Conflict("같은 사건 ID, 다른 내용");
    if (r.headers().lastHeader(Desk.ORIGIN) != null)     // 다시 넣은 것이면
        pg.run("UPDATE quarantine SET state = 'DONE' WHERE origin = ?",
                Desk.text(r, Desk.ORIGIN));
}
```

받는 쪽이 모두 중복 방지 키를 갖췄다면 원래 토픽에 넣어도 견디지만, 남의 팀이 그런지 우리가 알 수 없어요.

### 일부러 깨 봐요: 격리 토픽이 없어요

격리 토픽을 만드는 것을 잊었어요. R2는 늘 실패해요. 격리 보내기의 결과를 확인하는 설정과 안 하는 설정을 견줘요.

**코드: 둘의 차이는 한 줄**

```java src=DltDown#both
static class Checked extends App {
    @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
        return new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(kafka),   // 답을 확인해요(기본)
                new FixedBackOff(200, 2));
    }
}
static class Unchecked extends App {
    @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
        var toDlt = new DeadLetterPublishingRecoverer(kafka);
        toDlt.setFailIfSendResultIsError(false);            // 실패해도 넘어가요
        return new DefaultErrorHandler(toDlt, new FixedBackOff(200, 2));
    }
}
```

![[kf-33-2_격리도_실패할_때.svg]]

**실행 결과: 12초 뒤 격리 토픽을 만들었을 때**

```text out=spring/DltDown
[격리 보내기의 결과를 확인함(기본값)]
  격리 토픽이 없는 12초 동안: R2를 부른 횟수 12번, R3 기다리는 중, 저장된 위치 1
  격리 토픽을 만든 뒤: 격리된 것 [R2], R3 처리됨, 저장된 위치 3

[격리 보내기의 결과를 확인하지 않음]
  격리 토픽이 없는 12초 동안: R2를 부른 횟수 3번, R3 처리됨, 저장된 위치 3
  격리 토픽을 만든 뒤: 격리된 것 [], R3 처리됨, 저장된 위치 3
```

확인하면 격리가 될 때까지 **앞으로 안 가요.** 격리에 실패하면 되풀이 횟수도 처음부터 다시 세서 R2를 계속 불러요. 확인하지 않으면 세 번 만에 넘어가고, 나중에 토픽을 만들어도 R2는 **어디에도 없어요.**

멈추는 쪽이 옳아요. 멈춤은 밀린 양으로 보이고, 고치면 이어서 가요. 사라짐은 회계팀이 석 달 뒤에 알려 줘요.

### 고치고 다시 재요: 격리와 위치 저장 사이에서 죽어요

격리는 확인했어요. 그런데 DLT에 들어간 **뒤**, 원래 위치를 저장하기 **전**에 앱이 죽으면요? [[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]에서 본 두 커밋 사이의 틈이 여기도 있어요. 한 건 리스너의 Kafka 트랜잭션을 쓰면 둘을 하나로 묶을 수 있어요.

**코드: 격리 보내기와 원래 위치를 Kafka 트랜잭션 하나에**

```java src=DltTwice#tx
@Bean AfterRollbackProcessor<Object, Object> afterRollback(
        KafkaTemplate<Object, Object> kafka) {
    return new DefaultAfterRollbackProcessor<>(new DiesAfterSend(kafka),
            new FixedBackOff(0, 0),
            kafka,      // 새 트랜잭션에서 격리하고
            true);      // 원래 토픽의 위치도 그 트랜잭션에 넣어요
}
```

**실행 결과: 그 틈에서 죽이고 다시 켰을 때**

```text out=spring/DltTwice
[격리와 위치 저장을 따로]
  격리한 뒤 죽음   저장된 위치 1, 격리 토픽 [R2]
  다시 켬          저장된 위치 3, 격리 토픽 [R2, R2]
[격리와 위치 저장을 Kafka 트랜잭션 하나로]
  격리한 뒤 죽음   저장된 위치 1, 격리 토픽 []
  다시 켬          저장된 위치 3, 격리 토픽 [R2]
```

따로 하면 같은 레코드가 DLT에 두 번 들어가요. 트랜잭션으로 묶으면 확정된 것은 한 번이에요. DLT도 Kafka고 위치도 Kafka라서 되는 일이에요([[KF-6부_한_번_처리했다는_말의_범위#^kf-22|22장]]). 읽는 쪽은 "확정된 것만 읽기"여야 하고요.

**남는 위험**: 트랜잭션 없이도 괜찮아요. 창구의 장부가 **원래 있던 자리**를 기본 키로 쓰니, DLT에 두 번 들어와도 한 줄이에요. 어느 쪽이든 하나는 있어야 해요. 그리고 리스너가 DB에 쓴 것은 이 트랜잭션에 안 들어가요([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-30|30장]]).

### 저절로 다시 넣으면 안 되나요

"DLT를 읽어 원래 토픽에 넣는 리스너를 하나 두면 사람이 필요 없겠네" 싶지요. 까닭을 안 고쳤다면 이렇게 돼요.

**코드: 저절로 다시 넣는 리스너**

```java src=PingPong#auto
@KafkaListener(topics = "${topic}-dlt", groupId = "auto-replay")
void again(ConsumerRecord<String, String> dead) {
    int times = times(dead);
    if (times >= limit) return;                    // 한도를 넘으면 사람에게 남겨요
    var again = new ProducerRecord<>(topic, dead.key(), dead.value());
    again.headers().add("x-replays", new byte[] {(byte) (times + 1)});
    kafka.send(again);
}
```

**실행 결과: 한 건이 10초 동안 오간 횟수**

```text out=spring/PingPong
한도 없이     10초 동안 부른 횟수 20번, 격리 토픽 19줄
세 번까지만   10초 동안 부른 횟수 4번, 격리 토픽 4줄
```

한 건이 두 토픽 사이를 끝없이 돌았어요. 그런 레코드가 만 건이면 정상 레코드가 밀려나요. 넣은 횟수를 헤더에 세고 한도를 넘으면 멈춰야 해요. 저절로 넣고 싶은 마음이 든다면, 기다리면 나아지는 실패를 격리하고 있다는 뜻일 때가 많아요. 그것은 DLT가 아니라 32장의 재시도가 할 일이에요.

### 다시 넣기 전에 볼 것

| 순서 | 무엇을 | 멈추는 조건 |
|---|---|---|
| 미리 보기 | 대상 건수, 까닭별 건수, 이미 지급된 것이 있나 | 예상한 건수와 다르면 멈춰요 |
| 조금만 | 1건, 그다음 10건 | 하나라도 다시 격리되면 멈춰요 |
| 천천히 | 정상 처리량의 일부만. 예를 들어 1초에 10건 | 원래 토픽의 밀림이 늘면 멈춰요 |
| 대사 | 받은 것 = 지급 + 닫음 + 안 끝남 | 안 맞으면 다음 묶음을 넣지 않아요 |

상태를 나타내는 사건(자전거 B17의 8번)은 더 조심해요. 그사이 10번까지 왔다면 8번을 다시 넣어도 `STALE`로 버려져야 해요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-27|27장]]). 원본에서 지금 상태를 읽어 고치는 편이 나을 때도 있어요.

### 누가 끝내나요

| 누가 | 무엇을 |
|---|---|
| 소비자를 가진 팀 | DLT와 창구의 주인. "안 끝남"이 0이 될 때까지 책임져요 |
| 사건을 보내는 팀 | 잘못된 내용의 까닭을 고쳐요. 금액의 맞고 틀림을 답해요 |
| 당번 | 새로 격리된 것이 있으면 정한 시간 안에 까닭을 나눠요 |
| 업무 담당 | 고쳐 넣기를 승인하고 손님에게 알려요 |

> [!warning] 격리에 성공하면 기본 로그에는 아무것도 안 남아요
> 기본 회수자는 ERROR를 찍었지만, `DeadLetterPublishingRecoverer`로 바꾸는 순간 그 로그도 사라져요([[KF-9부_실패한_레코드를_다루다#^kf-34|34장]]에서 재요). DLT의 끝 위치가 늘어나는 것이나 장부의 `OPEN` 건수에 경보를 걸어야 해요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]).

지워진 구간이 있다면 DLT로는 되살릴 수 없어요([[KF-2부_저장된_로그를_직접_읽다#^kf-06|06장]]). 원장과 반납 표를 직접 견줘서 빠진 것을 찾아요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-27|27장]]의 대사).

### 무엇을 고를까요

| 상황 | 고르기 |
|---|---|
| 한 건이 없어도 뒤가 맞음(손님마다 따로인 지급) | 격리하고 계속 가기 |
| 뒤의 것이 앞의 것에 기댐(잔액 입출금, 상태 변화) | 격리하지 말고 멈추기. 또는 그 키의 뒤도 함께 격리 |
| 없어져도 되는 것(지난 위치 알림) | 로그와 건수만 남기고 버리기. **버린다고 정한 것**을 적어 둬요 |
| 격리가 하루에 몇 건 | 표 하나와 손으로 쓰는 명령이면 충분해요 |
| 격리가 하루에 수천 건 | 창구를 키우기 전에 왜 그렇게 많은지부터 봐요 |

> [!note]- 버전 차이
> - 기본 이름의 끝이 `.DLT`에서 `-dlt`로 바뀌었어요(Spring Kafka 3.3). 옛 이름의 토픽만 만들어 둔 채 올리면 이 장의 "격리 토픽이 없어요"가 그대로 일어나요.
> - 보내기 결과를 확인하는 `failIfSendResultIsError`는 2.7에서 생겼고, 4.1.3의 기본값은 켜짐이에요.
> - Kafka 자체의 DLT 기능은 Connect의 싱크 커넥터 설정(`errors.deadletterqueue.topic.name`)과 Streams의 `errors.dead.letter.queue.topic.name`(4.2부터)에 있어요. 보통의 소비자에는 없어요. Streams의 4.2 업그레이드 문서에는 이 이름이 `errors.deadletterqueue.topic.name`이라고 적혀 있는데, 소스의 설정 이름은 앞의 것이에요.

### 스스로 확인하기

**핵심 세 문장**

1. 격리는 "나중에 하겠다"는 약속이에요. 약속을 지킬 사람과 표가 없으면 분실이에요.
2. 격리하기가 실패하면 멈춰요. 넘어가면 증거까지 사라져요.
3. 다시 넣기는 창구에서 한 번, 원장에서 또 한 번 막아요.

**직접 바꿔 볼 과제**: `ReplayTwice`의 `Desk.replay`에서 `WHERE … AND state = 'OPEN'` 조건을 빼면, 버튼을 두 번 눌렀을 때 보낸 건수와 지급 건수는 각각 몇일까요? [[KF_연습문제#^ex-33|연습문제 33]] · [[KF_연습문제_해설#^sol-33|해설 33]]

**면접 질문**: "DLQ(DLT)를 도입하면 메시지 유실이 없다고 할 수 있습니까?" [[KF_면접_질문#^iv-33|면접 질문 33]]

- 꼬리 질문: DLT에 쓰는 것 자체가 실패하면 어떻게 됩니까?

**다음 장으로 넘어갈 기준**: 격리된 레코드 한 건이 "끝났다"고 말하려면 무엇이 확인돼야 하는지 셋 이상 말할 수 있으면 돼요. 그런데 지금까지는 리스너가 레코드를 받기는 했어요. 받기도 전에 실패하면요?

### 출처

- DLT의 이름, 파티션, 헤더, 결과 확인: [Spring Kafka, Publishing Dead-letter Records](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#dead-letters)
- 트랜잭션 안에서 격리하기: [Spring Kafka, After-rollback Processor](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html#after-rollback)
- Connect의 격리 토픽: [Kafka 4.2, Sink Connector Configs](https://kafka.apache.org/42/configuration/kafka-connect-configs/)
- 직접 실행: `spring/IntoDlt`, `spring/DltDown`(시나리오 [[KF_검증_기록과_참고자료#^e05|E05]]), `spring/ReplayTwice`([[KF_검증_기록과_참고자료#^e06|E06]]), `spring/DltTwice`, `spring/WhereTo`, `spring/PingPong`. **증거의 수준**: 격리된 내용은 DLT를 따로 읽어 확인했고, 지급은 원장 표에서 셌어요. `DltTwice`는 따로 띄운 프로세스를 진짜로 죽였어요. 사건 속의 숫자(12,340건, 37건)는 설명을 위해 지어낸 것이에요. 확인한 날 2026-12-24.

---

## 34장. 리스너에 들어오기도 전에 실패하면 어떻게 찾을까? ^kf-34

### 먼저 답부터

**리스너의 `try-catch`도, 오류 처리기도 소용없어요. 바이트를 객체로 바꾸는 일은 poll 안에서 하니까요. 변환기를 감싸서 실패를 레코드에 실어 보내야 해요.**

![[kf-34-1_리스너_앞의_문.svg]]

- 감싸지 않으면 같은 자리를 **끝없이** 다시 읽어요. 로그가 디스크를 채워요.
- 감싸면 값은 널(null)이 되고, 예외와 원본 바이트가 헤더에 실려 와요.
- 격리할 때는 **바이트를 바이트 그대로** 보내야 원본이 남아요.

### 어떤 일이 있었나요

> 새벽 3시, 디스크가 꽉 찼다는 경보가 왔어요. 범인은 보상 서비스의 로그였어요. 몇 분 만에 수십 기가가 쌓였어요. 리스너에는 로그가 한 줄도 없고, `try-catch`에 건 중단점에도 안 걸려요. 반납 토픽에는 누군가 손으로 넣은, 뒤가 잘린 JSON이 한 줄 있었어요.

이 장을 마치면 리스너 앞에서 난 실패를 알아보고, 그 레코드를 원본 그대로 치우고, 그 과정에서 개인 정보가 새지 않게 할 수 있어요.

### 입력과 기대값: 가운데 한 건이 잘린 JSON

E1, 뒤가 잘린 E2, E3을 차례로 보내요. 리스너는 하나예요.

**코드: 받은 사건 번호만 적는 리스너**

```java src=CannotRead#listener
@EnableAutoConfiguration
static class App {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void on(ConsumerRecord<String, RideReturned> r) {
        got.add(r.value().eventId());
    }
}
```

| | 변환기만 | 감싼 변환기 |
|---|---|---|
| E2를 풀어 보는 횟수 | **?** | 1 |
| 리스너가 받는 것 | **?** | E1, E3 |

**코드: 두 설정. 감싸는 쪽은 진짜 변환기의 이름을 따로 알려 줘요**

```java src=CannotRead#settings
static final Map<String, String[]> WAYS = new LinkedHashMap<>();
static {
    String consumer = "--spring.kafka.consumer.",
           json = Counting.class.getName(),  // JSON을 풀면서 횟수를 세요
           wrap = ErrorHandlingDeserializer.class.getName();
    WAYS.put("JSON 변환기만", new String[] {
        consumer + "value-deserializer=" + json});
    WAYS.put("ErrorHandlingDeserializer로 감쌈", new String[] {
        consumer + "value-deserializer=" + wrap,
        consumer + "properties.spring.deserializer.value.delegate.class="
                 + json});
}
```

**역직렬화**(deserialization)는 바이트를 객체로 되돌리는 일이에요. 값 변환기가 이 일을 하고요([[KF-1부_한_번_반납한_사건을_따라가다#^kf-02|02장]]).

#### 실행 직전: 32장에서 기본값은 열 번 만에 포기했어요. 이번에도 열 번일까요?

#### 실행 직후: 포기하지 않아요. 5초에 몇만 번을 읽어요

**실행 결과: 5초 동안 벌어진 일**

```text out=spring/CannotRead
[JSON 변환기만]
  5초 동안 깨진 것을 풀어 본 횟수 6만 번 넘음, 쌓인 로그 330MB
  리스너가 받은 것 [E1], 저장된 위치 1

[ErrorHandlingDeserializer로 감쌈]
  5초 동안 깨진 것을 풀어 본 횟수 1번, 쌓인 로그 0KB
  리스너가 받은 것 [E1, E3], 저장된 위치 3
```

위치는 1에 멈췄고 로그는 5초에 수백 메가바이트가 쌓였어요. 이 속도면 한 시간에 수십만 메가바이트예요. 쉬는 시간도, 횟수도 없어요.

왜 이렇게 될까요? 오류 처리기는 **레코드와 예외**를 함께 받아야 "이 레코드를 건너뛰자"고 할 수 있어요. 그런데 poll이 레코드를 돌려주기 전에 예외가 튀어나왔으니 받은 레코드가 없어요. 컨테이너는 poll을 다시 부르고, 같은 자리에서 또 실패해요. 로그의 첫 줄이 까닭과 답을 함께 알려 줘요.

> This error handler cannot process 'SerializationException's directly; please consider configuring an 'ErrorHandlingDeserializer' in the value and/or key deserializer

**정확히 말하면**, `ErrorHandlingDeserializer`는 진짜 변환기를 `try`로 감싼 껍데기예요. 실패하면 널을 돌려주고, 예외(안에 원본 바이트가 들어 있어요)를 헤더에 넣어요. 한 건 리스너의 컨테이너는 그 헤더를 보고 **리스너를 부르지 않고** 바로 오류 처리기를 불러요. 이 예외는 "되풀이해도 소용없는 여섯 가지" 가운데 하나라 기다리지 않고 회수자로 가요.

> [!note]- 되풀이하지 않고 바로 회수자로 가는 예외 여섯 가지(Spring Kafka 4.1.3의 기본값)
> `DeserializationException`, `MessageConversionException`, `ConversionException`, `MethodArgumentResolutionException`, `NoSuchMethodException`, `ClassCastException`이에요. 모두 "같은 바이트로는 백 번 해도 같은" 것들이에요. 더하거나 빼는 메서드는 `addNotRetryableExceptions`와 `removeClassification`이에요.

키도 못 읽을 수 있어요. 받는 쪽이 키를 숫자로 알고 있었다면요. **키 변환기도 따로 감싸야** 해요.

**코드: 키와 값을 모두 감싸기**

```java src=BrokenKey#settings
String both = ErrorHandlingDeserializer.class.getName(),
       inner = "--spring.kafka.consumer.properties.spring.deserializer.";
String[] settings = {
    "--spring.kafka.consumer.key-deserializer=" + both,        // 키도 감싸요
    inner + "key.delegate.class=" + LongDeserializer.class.getName(),
    "--spring.kafka.consumer.value-deserializer=" + both,
    inner + "value.delegate.class=" + CannotRead.Counting.class.getName()};
```

**실행 결과: 키만 못 읽은 레코드**

```text out=spring/BrokenKey
리스너가 받은 것 [E2], 저장된 위치 2
격리된 키 A:R1, 값은 원본과 같음
  kafka_dlt-key-exception-fqcn = org.springframework.kafka.support.serial...
  kafka_dlt-key-exception-message = failed to deserialize
```

헤더 이름에 `key`가 붙어서 어느 쪽이 깨졌는지 알 수 있어요.

### 지금 막혀 있다면 이렇게 찾아요

**명령: 멈춘 자리를 보고, 그 한 건만 꺼내고, 건너뛰기를 미리 보기**

```text out=cli/34-peek
# 어디서 멈췄나: 현재 위치가 1에 붙어 있어요
$ kafka-consumer-groups.sh --bootstrap-server $BS \
    --group reward-peek --describe \
    2> /dev/null | awk 'NF {print $2, $3, $4, $5, $6}'
TOPIC PARTITION CURRENT-OFFSET LOG-END-OFFSET LAG
lab06-peek 0 1 3 2
# 그 자리 한 건만, 바이트 그대로 봐요
$ kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-peek \
    --partition 0 --offset 1 --max-messages 1 2> /dev/null | od -c
0000000   {   "   e   v   e   n   t   I   d   "   :   "   E   2   "   ,
0000020   "   r   i  \n
0000024
# 고칠 수 없다면 그 한 건만 건너뛰어요. 먼저 --dry-run
$ kafka-consumer-groups.sh --bootstrap-server $BS --group reward-peek \
    --topic lab06-peek --reset-offsets --shift-by 1 --dry-run |
    awk 'NF {print $2, $3, $4}'
TOPIC PARTITION NEW-OFFSET
lab06-peek 0 2
```

원본을 눈으로 본 뒤에 정해요. 건너뛰기는 소비자를 모두 끈 뒤 `--execute`로 해요([[KF-5부_읽은_위치와_끝낸_위치#^kf-17|17장]]). 그 전에 꺼낸 바이트를 파일로 남겨 두세요. 건너뛴 것은 누가 처리할지도 적어 두고요.

### 격리 토픽에 원본이 그대로 갔나요

감쌌으니 이제 격리할 수 있어요. 그런데 **무엇이** 격리됐는지 꺼내 보면 놀랄 수 있어요.

![[kf-34-2_원본이_바뀜.svg]]

**코드: 격리로 보내는 오류 처리기**

```java src=WhatDltGot#handler
@Bean DefaultErrorHandler errorHandler(ProducerFactory<Object, Object> kafka) {
    return new DefaultErrorHandler(
            new DeadLetterPublishingRecoverer(new KafkaTemplate<>(kafka)));
}
```

**실행 결과: 보내는 변환기를 셋으로 바꿨을 때**

```text out=spring/WhatDltGot
보낸 원본           {"eventId":"E2","tenantId":"A","ri

StringSerializer    격리 0건, 저장된 위치 null (되풀이 중)
JSON 변환기         "eyJldmVudElkIjoiRTIiLCJ0ZW5hbnRJZCI6IkEiLCJyaQ=="
                    원본과 다름
타입마다 다르게     {"eventId":"E2","tenantId":"A","ri
                    원본과 같음
```

못 읽은 값의 원본은 `byte[]`예요. `KafkaTemplate`의 값 변환기가 이것을 다시 한번 변환해요.

- **글자 변환기**는 바이트 배열을 못 받아서 오류를 내요. 격리에 실패하니 33장처럼 되풀이해요.
- **JSON 변환기**는 바이트 배열을 base64 글자로 바꿔 버려요. 오류는 없는데 원본이 아니에요.
- **타입마다 다르게** 하면 그대로예요.

**코드: 바이트는 바이트로, 객체는 JSON으로**

```java src=WhatDltGot#bytype
/** 바이트는 바이트 그대로, 객체는 JSON으로 */
@Bean ProducerFactory<Object, Object> producers(
        org.springframework.boot.kafka.autoconfigure.KafkaProperties yml) {
    var values = new DelegatingByTypeSerializer(Map.of(
            byte[].class, new ByteArraySerializer(),
            RideReturned.class, new JacksonJsonSerializer<RideReturned>()));
    var keys = new DelegatingByTypeSerializer(Map.of(
            byte[].class, new ByteArraySerializer(),
            String.class, new StringSerializer()));
    return new DefaultKafkaProducerFactory<>(
            yml.buildProducerProperties(), keys, values);
}
```

격리로 가는 것은 두 가지예요. 읽기는 했는데 처리에 실패한 **객체**, 읽지도 못한 **바이트**. 둘 다 보낼 수 있어야 해요. 배포하기 전에 깨진 레코드를 하나 넣고 DLT의 바이트가 원본과 같은지 비교하는 시험을 만들어 두세요([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-31|31장]]).

### 스프링 없이는 이렇게 해요

**코드: 예외가 알려 주는 자리로 격리하고 넘어가기**

```java src=ByHand#loop
try {
    for (var r : c.poll(Duration.ofSeconds(1))) got.add(r.value().eventId());
    c.commitSync();
} catch (RecordDeserializationException e) {
    // 여기까지 정상으로 읽은 것은 이미 앞의 poll이 돌려줬어요
    String where = e.topicPartition() + "@" + e.offset();
    say("못 읽음  %s, %s 쪽", where, e.origin());
    var copy = new ProducerRecord<>(dlt,
            array(e.keyBuffer()), array(e.valueBuffer()));
    copy.headers().add("origin", where.getBytes());
    bytes.send(copy).get();                          // 격리의 답을 받고 나서
    c.seek(e.topicPartition(), e.offset() + 1);      // 다음 것으로 넘어가요
}
```

**실행 결과: 순수 자바로 한 건 격리**

```text out=spring/ByHand lines=4-6
못 읽음  lab06-hand-6e9e-0@1, VALUE 쪽
받은 것 [E1, E3], 저장된 위치 3
격리된 값이 원본과 같음
```

`RecordDeserializationException`이 토픽, 파티션, 위치, 키인지 값인지, 원본 바이트까지 알려 줘요. 원본 바이트를 꺼내는 메서드는 Kafka 3.8부터 있어요.

### 묶음 리스너는 빈자리를 받아요

묶음 리스너에는 컨테이너가 대신 걸러 주지 않아요. 널이 섞인 묶음을 **그대로** 줘요.

![[kf-34-4_묶음_속_빈자리.svg]]

**코드: 헤더를 보고 어느 것인지 알려 주기**

```java src=BatchWithHole#checks
@KafkaListener(topics = "${batch}", groupId = "${group}-b", batch = "true")
void all(List<ConsumerRecord<String, RideReturned>> records) {
    note(records);
    for (int i = 0; i < records.size(); i++) {
        var broken = SerializationUtils.getExceptionFromHeader(records.get(i),
                KafkaUtils.VALUE_DESERIALIZER_EXCEPTION_HEADER, LOG);
        if (broken != null)            // 어느 것인지 알려 줘요
            throw new BatchListenerFailedException("못 읽음", broken, i);
        saved.add(records.get(i).value().eventId());
    }
}
```

**실행 결과: 모르고 썼을 때와 알려 줬을 때**

```text out=spring/BatchWithHole
[빈자리를 모르고 바로 씀]
  1번째 호출 [E1, (빈자리), E3]
  2번째 호출 [E1, (빈자리), E3]
  3번째 호출 [E1, (빈자리), E3]
  저장한 것 [], 격리 3건

[헤더를 보고 어느 것인지 알림]
  1번째 호출 [E1, (빈자리), E3]
  2번째 호출 [E3]
  저장한 것 [E1, E3], 격리 1건
```

모르고 `r.value().eventId()`를 부르면 `NullPointerException`이에요. 컨테이너는 어느 것이 문제인지 몰라 묶음을 통째로 되풀이하다가 멀쩡한 E1, E3까지 격리해요. 삭제 표시([[KF-2부_저장된_로그를_직접_읽다#^kf-07|07장]])도 값이 널이에요. **널이라고 다 깨진 것이 아니니** 꼭 헤더로 구분해요.

### 멀쩡한 JSON인데 못 읽어요

값은 완벽한데 실패할 때가 있어요. Spring의 JSON 변환기는 보낼 때 **자기 클래스 이름**을 헤더에 적고, 받을 때 그 이름의 클래스를 찾거든요.

**실행 결과: 보내는 팀의 클래스 이름이 붙은 레코드**

```text out=spring/WrongType
값      {"eventId":"E1","tenantId":"A","rideId":"R1","bikeId":"B17"}
헤더  __TypeId__ = com.moduta.rental.ReturnMessage

아무 설정도 없음
    못 읽음: The class 'com.moduta.rental.ReturnMessage' is not in the trus...
모든 패키지를 믿음
    못 읽음: com.moduta.rental.ReturnMessage
내 타입을 기본으로 적음
    못 읽음: The class 'com.moduta.rental.ReturnMessage' is not in the trus...
헤더를 안 보고 내 타입으로
    못 읽음: Cannot map `null` into type `int` (set `DeserializationFeature...
```

그 클래스는 보내는 팀의 프로젝트에만 있어요. 받는 쪽이 **자기 타입을 정하고 헤더를 안 보게** 해요(`spring.json.use.type.headers=false`). 보내는 쪽도 이름을 안 붙이는 편이 좋아요(`spring.json.add.type.headers=false`). 클래스 이름은 우리 팀의 속사정이지 사건의 내용이 아니에요.

> [!warning] `trusted.packages=*`는 답이 아니에요
> "믿는 패키지가 아니에요"라는 오류를 보고 `*`로 푸는 글이 많아요. 여기서는 풀어도 클래스가 없어서 실패했어요. 게다가 `*`는 **보내는 쪽이 고른 아무 클래스나** 만들겠다는 뜻이에요. 토픽에 쓸 수 있는 누군가가 위험한 클래스 이름을 적어 보낼 수 있어요.

### 일부러 깨 봐요: 실패를 자세히 적다가 새요

"다음에 찾기 쉽게" 레코드를 통째로 로그에 남겼어요. 값에 전화번호가 들어 있어요(지어낸 번호예요).

**코드: 값을 예외 메시지에, 레코드를 로그에**

```java src=WhatLeaks#careless
@KafkaListener(topics = "${topic}", groupId = "${group}")
void on(ConsumerRecord<String, String> r) {
    // 값을 통째로
    throw new IllegalArgumentException("처리 못 함: " + r.value());
}

@Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
    var toDlt = new DeadLetterPublishingRecoverer(kafka);
    return new DefaultErrorHandler((r, e) -> {
        toDlt.accept(r, e);
        log.error("격리함 {}", r);  // 레코드의 toString에는 값이 들어 있어요
    }, new FixedBackOff(0, 0));
}
```

![[kf-34-3_어디로_새나.svg]]

**실행 결과: 번호가 남은 곳**

```text out=spring/WhatLeaks
                      로그          예외 메시지  스택 헤더  DLT 값     헤더 크기
아무것도 안 붙임      한 줄도 없음  번호 있음    번호 있음  번호 있음  4,707바이트
레코드를 통째로 적음  번호 있음     번호 있음    번호 있음  번호 있음  4,713바이트
자리와 까닭만 적음    없음          없음         뺐음       번호 있음  602바이트

레코드를 통째로 적은 로그
  격리함 ConsumerRecord(topic = lab06-phone-f32f, partition = 0,
  leaderEpoch = 0, offset = 0, CreateTime = 1798124600738,
  deliveryCount = null, serialized key size = 4, serialized value
  size = 20, headers = RecordHeaders(headers = [], isReadOnly =
  false), key = A:R1, value = E1,200,010-0000-1234)
자리와 까닭만 적은 로그
  격리함 lab06-phone-9385-0@0 20바이트 까닭 처리 못 함: 모르는 형식
```

표의 "아무것도 안 붙임"을 보세요. **아무것도 안 붙이면 로그가 한 줄도 없어요.** 격리에 성공하면 컨테이너는 할 일을 다 했다고 봐요. 격리는 됐는데 아무도 모르는 까닭이에요. 그렇다고 레코드를 통째로 적으면 정반대가 돼요. 번호 하나가 로그 서버, 예외 헤더, 스택 헤더로 퍼졌어요.

### 고치고 다시 재요: 찾아갈 자리만 적어요

**코드: 토픽, 파티션, 위치, 크기, 까닭만**

```java src=WhatLeaks#careful
@KafkaListener(topics = "${topic}", groupId = "${group}")
void on(ConsumerRecord<String, String> r) {
    throw new IllegalArgumentException("처리 못 함: 모르는 형식");
}

/** 원본을 찾아갈 수 있을 만큼만. 값도 키도 적지 않아요. */
static String where(ConsumerRecord<?, ?> r) {
    return r.topic() + "-" + r.partition() + "@" + r.offset()
            + " " + r.serializedValueSize() + "바이트";
}

@Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
    var toDlt = new DeadLetterPublishingRecoverer(kafka);
    toDlt.excludeHeader(DeadLetterPublishingRecoverer.HeaderNames
            .HeadersToAdd.EX_STACKTRACE);
    return new DefaultErrorHandler((r, e) -> {
        toDlt.accept(r, e);
        log.error("격리함 {} 까닭 {}", where(r), e.getCause().getMessage());
    }, new FixedBackOff(0, 0));
}
```

표의 "자리와 까닭만 적음"이 이 코드예요. 로그 한 줄로 원본을 찾아갈 수 있고, 번호는 DLT의 값에만 있어요. 헤더도 4,700바이트쯤에서 600바이트쯤으로 줄었어요.

**남는 위험**: DLT의 값은 원본이라 번호가 그대로 있어요. 지울 수는 없으니 **읽을 수 있는 사람을 줄이고**([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46|46장]]), 보관 기간을 정해요. 원래 토픽보다 오래 두기로 했다면([[KF-9부_실패한_레코드를_다루다#^kf-33|33장]]), 개인 정보를 그만큼 오래 갖고 있는 것이기도 해요. 애초에 사건에 전화번호 대신 손님 번호만 싣는 것이 가장 좋아요. 라이브러리가 만든 예외 메시지에 값이 들어 있을 수도 있어요. Jackson 3은 기본으로 원문을 가렸지만(`Source: REDACTED`), 숫자 변환 오류처럼 틀린 값을 그대로 적는 것도 있어요.

> [!note]- `setLogRecoveryRecord(true)`로 켜는 로그는 어떨까요
> `DeadLetterPublishingRecoverer`에는 격리할 때 로그를 남기는 스위치가 있어요(3.1부터, 기본 꺼짐). 레코드는 `토픽-파티션@위치`로만 적지만 **예외를 함께** 찍고, 수준이 INFO예요. 운영 로그가 WARN부터라면 안 보이고, 예외 메시지에 값을 넣었다면 같이 나가요. 이 줄은 소스로 확인했고 실행해 보지는 않았어요.

### 무엇을 고를까요

| 상황 | 고르기 |
|---|---|
| Spring 리스너 | 키와 값 모두 `ErrorHandlingDeserializer`로 감싸기 |
| 직접 풀고 싶음 | `ByteArrayDeserializer`로 받고 리스너 안에서 풀기. 실패가 보통 예외가 돼요 |
| 필드는 있는데 값이 말이 안 됨(점수가 음수) | 변환은 통과시키고 리스너 첫머리에서 검사. `Validator`를 변환기에 붙일 수도 있어요 |
| 순수 자바 | `RecordDeserializationException`을 잡아 격리하고 `seek` |
| 보내는 쪽이 여러 언어 | 타입 헤더를 안 쓰고, 토픽마다 사건 타입을 하나로 |

> [!note]- 버전 차이
> - `RecordDeserializationException`은 Kafka 2.8 클라이언트에서 생겼고, 원본 바이트와 `origin()`은 3.8에서 더해졌어요(KIP-1036).
> - Spring Kafka 4.0부터 Jackson 3용 변환기의 이름은 `JacksonJsonDeserializer`예요. Jackson 2용 `JsonDeserializer`는 폐기 예정이에요. 옛 이름으로 검색한 설정 키(`spring.json.…`)는 그대로 써요.
> - 감싸지 않은 채 무한히 되풀이하는 것은 이 버전(4.1.3)에서 잰 것이에요. 아주 옛 버전은 로그 모양이 달라요.

### 스스로 확인하기

**핵심 세 문장**

1. 변환은 poll 안에서 해요. 리스너의 `try-catch`는 구경도 못 해요.
2. 키와 값을 모두 감싸고, 격리할 때는 바이트를 그대로 보내요.
3. 로그에는 값이 아니라 **찾아갈 자리**를 적어요.

**직접 바꿔 볼 과제**: `CannotRead`에서 감싼 설정의 진짜 변환기 이름(`value.delegate.class`)을 지우면, 앱은 어떻게 될까요? 켜질까요, 켜지다 멈출까요? [[KF_연습문제#^ex-34|연습문제 34]] · [[KF_연습문제_해설#^sol-34|해설 34]]

**면접 질문**: "소비자가 특정 오프셋에서 멈췄는데 리스너 로그가 전혀 없습니다. 무엇을 의심하고 어떻게 확인하시겠습니까?" [[KF_면접_질문#^iv-34|면접 질문 34]]

- 꼬리 질문: `ErrorHandlingDeserializer`를 썼는데 DLT의 값이 원본과 다르다면 왜입니까?

**다음 장으로 넘어갈 기준**: 깨진 레코드 하나를 넣었을 때 우리 앱의 DLT에 원본이 그대로 들어가는지 시험으로 보일 수 있으면 돼요. 그런데 깨진 레코드의 대부분은 누가 손으로 넣은 것이 아니에요. 옆 팀이 배포한 **새 모양**이에요.

### 출처

- 감싸는 변환기, 타입 헤더, 믿는 패키지, 타입마다 다른 변환기: [Spring Kafka, Serialization, Deserialization, and Message Conversion](https://docs.spring.io/spring-kafka/reference/kafka/serdes.html)
- 바로 포기하는 여섯 예외, 묶음 리스너의 빈자리: [Spring Kafka, Handling Exceptions](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html)
- `RecordDeserializationException`의 원본 바이트: [KIP-1036](https://cwiki.apache.org/confluence/display/KAFKA/KIP-1036%3A+Extend+RecordDeserializationException+exception)
- 직접 실행: `spring/CannotRead`, `spring/WhatDltGot`(시나리오 [[KF_검증_기록과_참고자료#^e05|E05]]의 깨진 값), `spring/BrokenKey`, `cli/34-peek`, `spring/ByHand`, `spring/BatchWithHole`, `spring/WrongType`, `spring/WhatLeaks`. **증거의 수준**: DLT의 값은 원본 글자와 통째로 비교했어요. 로그의 크기는 메모리에 모아서 쟀으니, 디스크에 쓰는 실제 앱은 더 느리게 쌓일 수 있어요. 확인한 날 2026-12-24.

---

## 35장. 새 필드를 먼저 배포해도 될까? ^kf-35

### 먼저 답부터

**읽는 쪽이 모르는 칸을 지나치고 없는 칸을 기본값으로 채운다면, 칸 더하기는 어느 쪽을 먼저 배포해도 돼요. 이름, 타입, 뜻을 바꾸는 것은 한 번에 못 해요. 세 번에 나눠요.**

![[kf-35-1_네_조합.svg]]

- 배포하는 동안에는 옛 프로그램과 새 프로그램이 **함께** 돌아요. 네 조합이 모두 생겨요.
- 토픽에는 옛 레코드가 남아 있어요. 배포가 끝나도 새 프로그램은 옛것을 읽어야 해요.
- 도구는 **모양**만 검사해요. 분이 초로 바뀐 것은 아무 도구도 못 잡아요.

### 어떤 일이 있었나요

> 반납 사건에 이용 시간이 분으로 들어 있었어요. 단말기 팀이 "초가 더 정확하니까" 같은 칸에 초를 넣기 시작했어요. 타입은 똑같은 정수라 검사 도구도 통과했어요. 40분 탄 손님의 사건에 2400이 적혔고, 보상 서비스는 "180분을 넘겨 점수가 없어요"라고 답했어요. 오류는 한 건도 없었어요. 업무상 거절로 정상 처리됐으니까요.

이 장을 마치면 사건의 모양을 바꿀 때 무엇이 안전한지 표로 답하고, 위험한 변경을 안전한 단계로 나누고, 스키마 관리 도구가 막아 주는 것과 못 막는 것을 구분할 수 있어요.

### 사건의 모양은 계약이에요

HTTP API는 부르는 쪽이 누군지 알고, 버전을 주소에 넣고, 옛 버전을 끌 수 있어요. 토픽의 레코드는 달라요. **누가 읽는지 다 모르고, 한 번 적히면 못 고치고, 몇 달 뒤에 다시 읽혀요.** 그래서 처음부터 모양을 정해 두고 바꾸는 규칙을 지켜요. 이 모양을 적은 것이 **스키마**(schema)예요.

| | JSON | Avro | Protobuf |
|---|---|---|---|
| 스키마가 있어야 읽나 | 없어도 읽혀요 | **쓴 쪽의 스키마**가 꼭 있어야 해요 | 내 스키마만으로 읽어요 |
| 값에 적히는 것 | 칸 이름과 값 | 값만, 순서대로 | 칸 **번호**와 값 |
| 짝을 맞추는 기준 | 이름 | 이름 | 번호 |
| 같은 반납 한 건 | 65바이트 | 17바이트 | 21바이트 |
| 눈으로 읽기 | 돼요 | 안 돼요 | 안 돼요 |

바이트 수는 아래 실험에서 잰 것이에요. Avro에 칸 이름이 없다는 것은 장점(작아요)이자 짐(쓴 쪽의 스키마를 어디선가 구해야 해요)이에요.

### 입력과 기대값: 1판과 2판을 네 가지로 짝지어요

2판은 `memo`를 없애고 `station`(반납한 대여소)을 더했어요. 같은 반납 E1, R1, 40분을 네 조합으로 쓰고 읽어요.

| 쓴 쪽 → 읽는 쪽 | 언제 생기나 | 예상 |
|---|---|---|
| 1판 → 1판 | 배포 전 | 그대로 |
| 1판 → 2판 | 받는 쪽을 먼저 배포, **그리고 옛 레코드를 다시 읽을 때** | station에 **?** |
| 2판 → 1판 | 보내는 쪽을 먼저 배포, **그리고 받는 쪽을 되돌릴 때** | 모르는 station을 **?** |
| 2판 → 2판 | 배포 뒤 | 그대로 |

**코드: JSON. 기본값은 내 코드가 채워요**

```java src=FourCombos#json
record JsonV1(String eventId, String rideId, int minutes, String memo) {}
record JsonV2(String eventId, String rideId, int minutes, String station) {
    JsonV2 { if (station == null) station = "모름"; }  // 기본값은 내 코드가 채워요
}
```

**코드: Avro. 기본값을 스키마에 적어요**

```json src=ride_v2.avsc
{
  "type": "record", "name": "RideReturned", "namespace": "moduta",
  "fields": [
    {"name": "eventId", "type": "string"},
    {"name": "rideId",  "type": "string"},
    {"name": "minutes", "type": "int"},
    {"name": "station", "type": "string", "default": "모름"}
  ]
}
```

**코드: Protobuf. 없앤 번호는 다시 못 쓰게 막아요**

```proto src=ride_v2.proto
// 반납 사건 2판: memo를 없애고 station을 더했어요
syntax = "proto3";
package v2;
option java_package = "ch35.v2";
option java_multiple_files = true;

message RideReturned {
  reserved 4;                  // 없앤 칸의 번호와 이름은 다시 쓰지 않아요
  reserved "memo";
  string event_id = 1;
  string ride_id = 2;
  int32 minutes = 3;
  string station = 5;
}
```

#### 실행 직전: 모르는 칸을 만나면 오류일까요, 지나칠까요?

#### 실행 직후: 셋 다 지나쳐요. 단, 라이브러리의 설정에 달렸어요

**실행 결과: 네 조합과 형식 셋**

```text out=spring/FourCombos
쓴 쪽 → 읽는 쪽   JSON                  Avro                  Protobuf
1판 → 1판         memo=바퀴 소리        memo=바퀴 소리        memo=바퀴 소리
1판 → 2판         station=모름          station=모름          station=""(빈 글자)
2판 → 1판         memo=null             memo=null             memo=""(빈 글자)
2판 → 2판         station=시청역        station=시청역        station=시청역

한 건의 크기      65바이트              17바이트              21바이트
1판을 거친 뒤     station=모름          station=모름          station=시청역

2판을 Jackson으로 읽는 1판 (모르는 칸 station이 있음)
  Jackson 3 기본값   읽힘, rideId=R1
  Jackson 2 기본값   UnrecognizedPropertyException

Avro 2판의 바이트를 1판이 썼다고 믿고 읽으면
  AvroTypeException
```

- 없는 `station`은 JSON과 Avro에서 우리가 정한 "모름"이 됐어요. Protobuf는 **빈 글자**예요. 안 적은 것과 빈 글자를 구분하지 못해요(`optional`을 붙이면 구분돼요).
- 1판 프로그램이 2판을 읽어서 **다시 쓰면** JSON과 Avro에서는 `station`이 사라졌어요. Protobuf는 모르는 칸을 간직했다가 그대로 내보냈어요. 중간에서 읽고 고쳐 쓰는 서비스가 있다면 가장 나중이 아니라 **가장 먼저** 배포해야 해요.
- Jackson 3은 모르는 칸을 지나쳤고 Jackson 2는 예외를 던졌어요. 같은 JSON인데 버전에 따라 답이 반대예요. Spring Boot 앱은 버전과 상관없이 지나치게 맞춰 두지만, `new ObjectMapper()`로 직접 만든 것은 그렇지 않아요.

**코드: Avro는 쓴 쪽의 스키마와 내 스키마를 함께 넣어 읽어요**

```java src=FourCombos#avro
static final Schema V1 = schema("ride_v1"), V2 = schema("ride_v2");

static byte[] write(Schema mine, GenericRecord value) throws Exception {
    var out = new ByteArrayOutputStream();
    var encoder = EncoderFactory.get().binaryEncoder(out, null);
    new GenericDatumWriter<GenericRecord>(mine).write(value, encoder);
    encoder.flush();
    return out.toByteArray();                // 칸 이름은 들어가지 않아요
}
static GenericRecord read(Schema writers, Schema mine, byte[] bytes)
        throws Exception {
    var decoder = DecoderFactory.get().binaryDecoder(bytes, null);
    var reader = new GenericDatumReader<GenericRecord>(writers, mine);
    return reader.read(null, decoder);
}
```

`read`에 스키마가 둘이에요. 마지막 줄의 `AvroTypeException`은 쓴 쪽의 스키마를 잘못 알았을 때예요. 운이 나쁘면 예외 대신 엉뚱한 값이 나와요. 그래서 "이 바이트를 쓴 스키마가 무엇인가"를 레코드마다 알려 줄 방법이 필요해요. 뒤에서 볼 레지스트리가 그 일을 해요.

### 뒤로 읽기, 앞으로 읽기

- **뒤로 호환**(backward compatible): **새** 프로그램이 **옛** 레코드를 읽을 수 있어요. 받는 쪽을 먼저 배포할 수 있고, 처음부터 다시 읽을 수도 있어요.
- **앞으로 호환**(forward compatible): **옛** 프로그램이 **새** 레코드를 읽을 수 있어요. 보내는 쪽을 먼저 배포할 수 있고, 받는 쪽을 되돌릴 수도 있어요.
- 둘 다 되면 완전 호환이에요. 배포 순서를 신경 쓰지 않아도 돼요.

일곱 가지로 바꿔 보고 두 방향을 모두 읽었어요.

![[kf-35-2_바꾼_것과_결과.svg]]

**실행 결과: 새 쪽이 옛것을(뒤로) / 옛 쪽이 새것을(앞으로)**

```text out=spring/Changes
                            JSON              Avro              Protobuf
바꾼 것                     뒤로 / 앞으로     뒤로 / 앞으로     뒤로 / 앞으로
칸 더하기(기본값 있음)      됨 / 됨           됨 / 됨           됨 / 됨
칸 더하기(기본값 없음)      됨 / 됨           오류 / 됨         됨 / 됨
칸 빼기(기본값 있던 memo)   됨 / 됨           됨 / 됨           됨 / 됨
이름 바꾸기 ride → rental   빈 값 / 빈 값     오류 / 오류       됨 / 됨
넓히기 int → long           됨 / 됨           됨 / 오류         됨 / 됨
타입 바꾸기 int → 글자      됨 / 됨           오류 / 오류       빈 값 / 빈 값
단위 바꾸기 분 → 초         틀림 / 틀림       틀림 / 틀림       틀림 / 틀림

Protobuf에서 없앤 번호 3을 station으로 다시 쓰면, 옛 쪽이 읽은 memo = 시청역
분을 초로 바꿨을 때: 40분 대여의 점수 200점 → 0점
```

| 결과 | 무슨 뜻 | 위험한 까닭 |
|---|---|---|
| 오류 | 읽기에 실패해요 | 멈추고 격리돼요([[KF-9부_실패한_레코드를_다루다#^kf-34\|34장]]). 그래도 **알 수는 있어요** |
| 빈 값 | 오류 없이 널이나 0이 돼요 | 업무 코드가 0분으로 셈할 수 있어요 |
| 틀림 | 그럴듯한 값이 나와요 | 아무도 몰라요 |

아래로 갈수록 나빠요. **오류가 나는 형식이 나쁜 형식이 아니에요.** 없앤 번호를 다시 쓴 Protobuf에서는 옛 프로그램이 `memo`를 "시청역"으로 읽었어요. `reserved`가 이것을 컴파일할 때 막아 줘요.

### 일부러 깨 봐요: 분을 초로, 한 번에

칸 이름까지 `minutes`에서 `seconds`로 바꿔요. 이름을 바꾸면 적어도 틀린 값 대신 빈 값이 되니까요.

**코드: 보내는 쪽 셋과 받는 쪽 셋**

```java src=DeployOrder#sides
static final Writer
    OLD_WRITER  = m -> Map.of("minutes", m),
    BOTH_WRITER = m -> Map.of("minutes", m, "seconds", m * 60),
    NEW_WRITER  = m -> Map.of("seconds", m * 60);
static final Reader
    OLD_READER  = v -> need(v, "minutes"),
    BOTH_READER = v -> v.has("seconds") ? v.get("seconds").asInt() / 60
                                        : need(v, "minutes"),
    NEW_READER  = v -> need(v, "seconds") / 60;

static int need(JsonNode v, String field) {
    if (!v.has(field)) throw new IllegalArgumentException(field + " 칸이 없어요");
    return v.get(field).asInt();
}
```

**실행 결과: 어느 쪽을 먼저 배포해도**

```text out=spring/DeployOrder part=1-2
[보내는 쪽을 먼저 바꿈]
  둘 다 옛것                실패 0건
  보내는 쪽만 새것          실패 5건
  둘 다 새것                실패 0건
  처음부터 다시 읽기        실패 5건 / 15건

[받는 쪽을 먼저 바꿈]
  둘 다 옛것                실패 0건
  받는 쪽만 새것            실패 5건
  둘 다 새것                실패 0건
  처음부터 다시 읽기        실패 10건 / 15건
```

한쪽을 먼저 배포하는 순간 그 사이의 다섯 건이 모두 실패했어요. "동시에 배포"도 안 돼요. 서버가 여러 대면 몇 분은 섞이고, 토픽에는 이미 보낸 것이 남아 있어요. 마지막 줄을 보세요. 배포가 **다 끝난 뒤에도** 처음부터 다시 읽으면 옛것에서 실패해요.

### 고치고 다시 재요: 넓히고, 옮기고, 좁히기

![[kf-35-4_넓히고_옮기고_좁히기.svg]]

**실행 결과: 세 번에 나눠 배포**

```text out=spring/DeployOrder part=3
[넓히고, 옮기고, 좁히기]
  둘 다 옛것                실패 0건
  보내는 쪽이 둘 다 적음    실패 0건
  받는 쪽이 둘 다 읽음      실패 0건
  보내는 쪽이 새것만 적음   실패 0건
  처음부터 다시 읽기        실패 0건 / 20건
```

1. **넓히기**: 보내는 쪽이 옛 칸과 새 칸을 둘 다 적어요. 옛 받는 쪽은 아무것도 몰라도 돼요.
2. **옮기기**: 받는 쪽이 새 칸을 먼저 보고, 없으면 옛 칸을 봐요. 받는 팀이 여럿이면 **모두** 옮길 때까지 기다려요.
3. **좁히기**: 보내는 쪽이 옛 칸을 빼요. 받는 쪽의 "없으면 옛 칸" 코드는 옛 레코드가 토픽에서 다 지워질 때까지 남겨요.

데이터베이스의 열을 바꿀 때 쓰는 방법(expand and contract)과 같아요. 다른 점은 셋째 단계예요. DB는 옛 줄을 모두 고쳐 쓸 수 있지만 토픽의 옛 레코드는 **고칠 수 없어요.**

**남는 위험**: 넓히는 동안 두 칸이 서로 다른 값을 가질 수 있어요. 한 값에서 셈해서 함께 적어야 해요. 그리고 셋째 단계로 가려면 **누가 옛 칸을 읽는지** 알아야 해요. 브로커는 누가 어느 칸을 보는지 몰라요. 토픽마다 읽는 팀의 목록을 적어 두세요. 뜻이 크게 달라진다면 칸이 아니라 **토픽을 새로** 만들고, 두 토픽에 함께 보내다가 옮기는 편이 나아요.

### 옛것을 새 모양으로 올려 읽기

판이 셋, 넷이 되면 업무 코드에 "없으면 옛 칸"이 가득해져요. 문 앞에서 한 번에 올리고 안쪽은 가장 새 모양 하나만 알게 해요.

**코드: 한 판씩 올리는 표(코틀린)**

```kotlin src=Upcast#upcast
/** 한 판씩 올려요. 새 판이 생기면 줄 하나만 더해요. */
private val steps: Map<Int, (ObjectNode) -> Unit> = mapOf(
    1 to { v -> v.put("station", "모름") },                      // 1판 → 2판
    2 to { v ->                                                // 2판 → 3판
        v.put("seconds", v.remove("minutes").asInt() * 60)
    },
)
private const val LATEST = 3

fun read(body: String): RideReturned {
    val v = json.readTree(body) as ObjectNode
    var version = v.path("schemaVersion").asInt(1)  // 안 적혀 있으면 1판
    require(version <= LATEST) { "${version}판은 몰라요. 받는 쪽을 먼저 배포해요" }
    while (version < LATEST) steps.getValue(version++)(v)
    return RideReturned(v["eventId"].asString(), v["rideId"].asString(),
        v["seconds"].asInt(), v["station"].asString())
}
```

**코드: 같은 사건인지 견주는 값**

```kotlin src=Upcast#content
/** 같은 사건인지 견줄 때는 받은 글자가 아니라 올린 뒤의 업무 값을 봐요. */
fun content(r: RideReturned) = "${r.rideId}|${r.seconds}"
```

**실행 결과: 1판, 2판, 3판과 아직 모르는 4판**

```text out=spring/UpcastKt
RideReturned(eventId=E1, rideId=R1, seconds=2400, station=모름)
RideReturned(eventId=E2, rideId=R2, seconds=1800, station=광화문)
RideReturned(eventId=E1, rideId=R1, seconds=2400, station=시청역)
4판이 오면  4판은 몰라요. 받는 쪽을 먼저 배포해요

E1을 배포 뒤에 다시 보냄. 같은 사건인가요?
  받은 글자를 견줌      다름 → 가짜 충돌
  올린 뒤 업무 값을 견줌  같음 → REPLAY
```

마지막 세 줄이 중요해요. E1이 배포 전에 1판으로, 배포 뒤에 3판으로 **다시** 왔어요. 받은 글자를 통째로 견주면 "같은 사건 ID, 다른 내용"이 돼요. [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]에서 업무 값만 뽑아 견준 까닭이 이것이에요. 올린 뒤의 업무 값을 견주면 같아요.

> [!warning] 비교 값의 셈법을 바꾸는 것도 스키마 변경이에요
> 이 예에서 이용 시간의 단위를 분에서 초로 바꿨으니, 수신 기록 표에 이미 저장된 비교 값(`R1|40`)과 새로 셈한 값(`R1|2400`)이 달라요. 표의 옛 값도 올려 주거나, 비교 값에 셈법의 번호를 붙여야 해요.

### 스키마 레지스트리는 무엇을 해 주나요

**스키마 레지스트리**(schema registry)는 토픽마다 어떤 모양을 쓰는지 판 번호를 붙여 보관하는 서버예요. Kafka에 들어 있지 않아요. 따로 켜는 제품이고, 이 실험에는 Confluent Schema Registry 8.1을 썼어요.

![[kf-35-3_레지스트리의_자리.svg]]

**코드: HTTP로 직접 물어보기**

```java src=RegistryTalk#http
static JsonNode call(String method, String path, Object body) throws Exception {
    var request = HttpRequest.newBuilder(URI.create(URL + path))
            .header("Content-Type", "application/vnd.schemaregistry.v1+json")
            .method(method, body == null ? BodyPublishers.noBody()
                    : BodyPublishers.ofString(JSON.writeValueAsString(body)))
            .build();
    return JSON.readTree(http.send(request, BodyHandlers.ofString()).body());
}

/** 등록하고 번호를 받아요. 규칙에 어긋나면 409와 까닭이 와요. */
static JsonNode register(String subject, Schema schema) throws Exception {
    return call("POST", "/subjects/" + subject + "/versions",
            Map.of("schema", schema.toString()));
}
```

**코드: 값 앞에 스키마 번호를 붙이고, 읽을 때 그 번호로 찾기**

```java src=RegistryTalk#wire
/** 값의 앞 5바이트: 표시 0 한 바이트 + 스키마 번호 네 바이트 */
static byte[] pack(int schemaId, byte[] avro) {
    return ByteBuffer.allocate(5 + avro.length)
            .put((byte) 0).putInt(schemaId).put(avro).array();
}
static GenericRecord unpack(byte[] value, Schema mine) throws Exception {
    var in = ByteBuffer.wrap(value);
    if (in.get() != 0)
        throw new IllegalArgumentException("레지스트리 형식이 아니에요");
    var found = call("GET", "/schemas/ids/" + in.getInt(), null);
    var writers = new Schema.Parser().parse(found.get("schema").asString());
    var avro = new byte[in.remaining()]; in.get(avro);
    return FourCombos.read(writers, mine, avro);  // 쓴 쪽의 것과 내 것을 함께
}
```

**실행 결과: 규칙을 넷으로 바꿔 가며 등록해 보기**

```text out=spring/RegistryTalk
                            BACKWARD   FORWARD    FULL       NONE
칸 더하기(기본값 있음)      받음       받음       받음       받음
칸 더하기(기본값 없음)      거절       받음       거절       받음
칸 빼기(기본값 있던 memo)   받음       받음       받음       받음
칸 빼기(기본값 없던 ride)   받음       거절       거절       받음
단위 바꾸기 분 → 초         받음       받음       받음       받음

거절의 답  409
  READER_FIELD_MISSING_DEFAULT_VALUE (The field 'station')

아무것도 안 정했을 때의 규칙  BACKWARD
  BACKWARD             3판을 등록하면 받음(2판하고만 견줌)
  BACKWARD_TRANSITIVE  3판을 등록하면 거절(1판과도 견줌)

값의 앞 5바이트  00 00 00 00 08 (스키마 번호 8)
1판으로 쓴 것을 2판으로 읽음  station=모름
브로커가 막나요?  아무 바이트나 보내 봄 → 저장됨, 위치 1
레지스트리가 쓰는 토픽  [_schemas]
```

- **막아 주는 것**: 규칙에 어긋나는 모양은 등록이 거절돼요(409). 배포하기 전, 빌드할 때 물어보면 사고가 나기 전에 알아요.
- **단위 바꾸기는 네 규칙 모두 통과했어요.** 모양이 같으니까요. 이름에 단위를 넣고(`usedSeconds`), 뜻이 바뀌면 칸을 새로 만드는 것은 사람의 약속이에요.
- **브로커는 막지 않아요.** 스키마와 상관없는 글자를 보냈더니 그대로 저장됐어요. 검사는 보내는 쪽의 변환기가 해요. 그 변환기를 안 쓰는 프로그램은 아무것이나 넣을 수 있어요.
- 스키마도 **토픽**(`_schemas`)에 저장해요. 그 토픽을 잃으면 번호로 스키마를 못 찾아서 Avro 레코드를 읽을 수 없어요. 백업 대상이에요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-47|47장]]).

`BACKWARD`는 바로 앞 판과만 견주고, `BACKWARD_TRANSITIVE`는 모든 옛 판과 견줘요. 3판이 바로 앞의 2판과는 맞아도 1판과는 안 맞을 수 있어요. 토픽에 1판 레코드가 남아 있고 처음부터 다시 읽을 일이 있다면 `BACKWARD`로는 모자라요.

> [!warning] 규칙의 이름과 기본값은 제품의 것이에요
> `BACKWARD`가 기본이라는 것, 값 앞의 5바이트, 토픽 이름에 `-value`를 붙이는 것은 모두 **이 제품의** 약속이에요. Kafka의 성질이 아니에요. Apicurio 같은 다른 레지스트리는 기본값과 이름이 달라요. 이 이미지의 사용권은 Confluent Community License라서 상용 서비스로 되팔려면 조건을 확인해야 하고요.

### 업무 표를 그대로 내보내면 누구와 계약한 걸까요

[[KF-7부_DB와_Kafka_사이의_빈틈#^kf-26|26장]]에서 CDC로 편지함 표를 내보냈어요. 편지함 대신 **업무 표**(반납 표)를 바로 내보내면 편해 보여요. 그런데 그 순간 표의 열 이름과 타입이 **남의 팀과의 계약**이 돼요. 우리 서비스 안에서 열 이름을 다듬었을 뿐인데 남의 서비스가 멈춰요. 게다가 표의 변화는 "무엇이 바뀌었나"를 말할 뿐 "왜"를 말하지 않아요. 상태가 `RETURNED`로 바뀐 것이 손님의 반납인지 상담원의 보정인지 알 수 없어요.

| | 업무 표를 바로 | 편지함 표를 |
|---|---|---|
| 계약 | 표의 모든 열 | 편지에 적은 칸 |
| 열을 고치면 | 받는 쪽이 깨져요 | 편지를 만드는 코드만 고쳐요 |
| 사건의 뜻 | 짐작해요 | 편지에 적혀 있어요 |
| 알맞은 곳 | 같은 팀의 검색 색인, 분석용 복사 | 다른 팀이 읽는 사건 |

### 무엇을 고를까요

| 바꾸려는 것 | 안전한 방법 |
|---|---|
| 칸 더하기 | 기본값을 정하고 아무 쪽이나 먼저. 받는 쪽이 빈 값에서 맞게 도는지 확인 |
| 안 쓰는 칸 빼기 | 읽는 팀이 없는지 확인하고 보내는 쪽부터. Protobuf는 `reserved` |
| 이름, 타입, 단위 | 넓히고, 옮기고, 좁히기 |
| 뜻이 달라짐 | 새 사건 타입이나 새 토픽 |
| 종류(enum)에 값 더하기 | 받는 쪽이 **모르는 값**을 어떻게 할지부터 정하고, 받는 쪽 먼저 |

| 상황 | 형식 |
|---|---|
| 팀이 하나, 사건이 적음 | JSON + 표본을 저장소에 넣고 양쪽이 시험 |
| 여러 팀, 여러 해 보관, 양이 많음 | Avro나 Protobuf + 레지스트리 |
| 이미 gRPC를 씀 | Protobuf |
| 데이터 분석 쪽에서 많이 읽음 | Avro |

도구 없이도 시작할 수 있어요. **지난 판들의 표본 레코드를 파일로 저장소에 넣고**, 빌드할 때마다 지금 코드로 모두 읽어 보는 시험 하나면 뒤로 호환은 지켜져요. 앞으로 호환은 지금 만든 레코드를 받는 팀의 지난 버전으로 읽어 봐야 해요.

> [!note]- 버전 차이
> - Jackson 3은 `FAIL_ON_UNKNOWN_PROPERTIES`의 기본값을 꺼짐으로 바꿨어요. Jackson 2는 켜짐이에요. 위 실험에서 두 버전을 나란히 확인했어요.
> - Protobuf 3에서 모르는 칸을 간직하는 것은 3.5부터예요. 그 전에는 버렸어요.
> - 이 실험의 버전: Avro 1.12.2, Protobuf 자바 4.37.1, Jackson 3(Spring Boot 4.1.3이 고른 것), Confluent Schema Registry 8.1.0.

### 스스로 확인하기

**핵심 세 문장**

1. 네 조합(옛/새 쓰는 쪽 × 옛/새 읽는 쪽)이 모두 업무에 맞게 돌아야 배포할 수 있어요.
2. 이름, 타입, 단위는 넓히고, 옮기고, 좁혀요. 옛 레코드가 남아 있는 동안 옛 칸을 읽는 코드를 지우지 않아요.
3. 레지스트리는 모양만 봐요. 뜻이 바뀐 것은 이름과 리뷰로 막아요.

**직접 바꿔 볼 과제**: `DeployOrder`의 세 단계 배포에서 둘째 단계(받는 쪽을 옮기기)를 건너뛰고 바로 셋째 단계로 가면 몇 건이 실패할까요? 처음부터 다시 읽을 때는요? [[KF_연습문제#^ex-35|연습문제 35]] · [[KF_연습문제_해설#^sol-35|해설 35]]

**면접 질문**: "운영 중인 토픽의 메시지 스키마를 변경해야 합니다. 어떤 순서로 진행하시겠습니까?" [[KF_면접_질문#^iv-35|면접 질문 35]]

- 꼬리 질문: 스키마 레지스트리가 있으면 호환성 문제는 사라집니까?

**다음 장으로 넘어갈 기준**: 사건에 칸 하나를 더하는 배포 계획을 되돌리기까지 적어 보세요. 이제 사건 한 건의 이야기는 끝났어요. 다음 부에서는 사건 **여럿**을 모아 지금 상태와 통계를 만들어요.

### 출처

- 스키마를 맞춰 읽는 규칙: [Avro 1.12.0 Specification, Schema Resolution](https://avro.apache.org/docs/1.12.0/specification/#schema-resolution)
- 칸 번호, `reserved`, 모르는 칸: [Protocol Buffers, Language Guide (proto 3)](https://protobuf.dev/programming-guides/proto3/)
- 호환 규칙의 이름과 배포 순서(이 제품의 것): [Confluent, Schema Evolution and Compatibility](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html), 값 앞의 5바이트: [Confluent, Wire format](https://docs.confluent.io/platform/current/schema-registry/fundamentals/serdes-develop/index.html#wire-format)
- 직접 실행: `spring/FourCombos`, `spring/Changes`(시나리오 [[KF_검증_기록과_참고자료#^f05|F05]]), `spring/DeployOrder`, `spring/UpcastKt`, `spring/RegistryTalk`. **증거의 수준**: 네 조합은 같은 프로세스에서 진짜 바이트로 바꿨다가 읽었어요. 배포 순서 실험은 진짜 토픽에 쓰고 읽었지만, 서버 여러 대를 굴리는 대신 보내는 코드와 읽는 코드를 차례로 바꿨어요. 확인한 날 2026-12-24.

---
