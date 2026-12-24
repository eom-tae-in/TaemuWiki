---
tags: [spring, database]
---
# 9부. 서비스 간 복구와 검증 방법 ^part-9

이전: [[CC-8부_메시지와_캐시에서_정합성_지키기|8부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-10부_하나의_서비스를_끝까지_검증하기|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> 자물쇠와 결제사는 우리 DB 밖에 있어서 함께 커밋되지 않아요. **모르는 채로 멈추지 않고, 확인해서 앞으로 가거나 갚는 방법**을 배워요. 그다음 기록끼리 맞춰 보고, 시험이 정말 무엇을 증명하는지 따지고, 사람이 몰릴 때 어디가 막히는지 재요. 결과를 모르는 요청([[CC-6부_API와_한_번의_업무_효과#^cc-21|21장]])과 Outbox([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]])를 알면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | 승인 뒤 외부 장치가 응답하지 않으면 어떻게 할까? | 모르는 결과를 확인하고, 안전하게 되돌려요 |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]] | 어제와 오늘의 집계가 다르면 무엇을 믿어야 할까? | 원천을 정하고, 차이를 이유대로 고쳐요 |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-34\|34장]] | 1만 번 성공한 테스트가 안전성을 증명할까? | 틀린 코드를 반드시 떨어뜨리는 시험을 써요 |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | 사용자 동시 요청이 많아지면 어디서 먼저 막힐까? | 막힌 자리를 숫자로 찾고, 고친 뒤를 견줘요 |

자물쇠와 결제사는 이 컴퓨터에서 도는 **학습용 가짜**예요. 실제 HTTP로 부르고, 답이나 명령을 일부러 잃어버려요. `_실습/app`에서 `./recovery/record.sh`를 실행하면 다시 할 수 있어요. 두 DB의 결과가 다를 때만 따로 적어요.

---

## 32장. 승인 뒤 외부 장치가 응답하지 않으면 어떻게 할까? ^cc-32

### 먼저 답부터

**"실패"라고 적지 말고 "모름"이라고 적어요. 같은 명령 번호로 확인하고, 장치의 답을 들은 다음에만 되돌려요.**

![[cc-32-1_똑같은_시간_초과.svg]]

- 시간 초과는 "안 됐다"가 아니라 **"모르겠다"예요.**
- 다시 보내도 되는 것은 장치가 **명령 번호를 기억할 때**뿐이에요.
- 되돌리기는 지우기가 아니라 **새 일을 하나 더 하는 것**이에요.

### 어떤 일이 있었나요

> U1의 대여가 승인됐는데 자물쇠의 답이 안 왔어요. 서버는 실패로 보고 자전거를 풀었고, 곧 U2가 그 자전거를 빌렸어요. 그런데 자물쇠는 이미 열려 있었고, U1은 타고 떠난 뒤였어요. U2는 빈 거치대 앞에 섰어요.

이 장을 마치면 답이 없는 외부 호출을 어떤 상태로 두고, 누가 언제 무엇을 보고 끝낼지 표로 정할 수 있어요.

### 시간 초과에는 두 가지 사정이 있어요

서버는 0.4초 안에 답이 없으면 포기해요. 잃어버린 것이 답이든 명령이든, 서버의 코드에는 같은 예외 하나가 와요.

#### 실행 직전: 한 번은 답을, 한 번은 명령을 지워요

가짜 자물쇠는 자기에게 일어난 일을 따로 적어요. 서버가 본 것과 자물쇠에 남은 것을 나란히 봐요.

#### 실행 직후: 예외는 같고 자물쇠는 달라요

| 잃어버린 것 | 서버가 본 것 | 실제로 열린 횟수 | 나중에 물으면 |
|---|---|---|---|
| 답 | `HttpTimeoutException` | 1 | `DONE`(했어요) |
| 명령 | `HttpTimeoutException` | 0 | `NOT_SEEN`(받은 적 없어요) |

결과를 알려 주는 기능이 없는 자물쇠는 두 경우 모두 "모른다"고만 했어요. 그런 장치라면 **서버가 아무리 똑똑해도 둘을 가릴 증거가 없어요.** 사람이 가서 보거나 다른 센서를 봐야 해요.

**정확히 말하면** `NOT_SEEN`도 "아직 안 왔다"는 뜻일 뿐이에요. 길에서 늦어진 명령이 1초 뒤에 닿아 자물쇠를 열 수 있어요.

> [!quote]- 실행 기록 원본: SameTimeout
> ```text out=app/recovery-SameTimeout
> 답만 사라짐: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 1, 물어보면 DONE
> 답만 사라짐: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 1, 물어보면 CANNOT_TELL
> 명령이 안 닿음: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 0, 물어보면 NOT_SEEN
> 명령이 안 닿음: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 0, 물어보면 CANNOT_TELL
> ```

### 보내기 전에 "보낸다"고 먼저 적어요

자전거를 확보할 때, 보낼 명령도 **같은 트랜잭션**에 적어요. 그래야 승인 직후에 꺼져도 보낼 일이 남아요. [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]의 보낼 편지함과 같은 이유예요.

**코드: 자물쇠에 보낼 명령 표**

```sql src=device.sql#job
CREATE TABLE unlock_job (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    command_id VARCHAR(40) NOT NULL UNIQUE,  -- 다시 보내도 같은 번호
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,           -- 확보할 때의 자전거 번호
    job_state VARCHAR(12) NOT NULL,
    tries INTEGER NOT NULL,
    evidence VARCHAR(60) NOT NULL,           -- 무엇을 보고 이 상태가 됐나
    next_check_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    CHECK (job_state IN
        ('READY', 'SENT', 'OPENED', 'RELEASED', 'ASK_HUMAN'))
);
```

보내기 직전에는 상태를 `SENT`로 바꿔요. 순서를 거꾸로 하면 "보내기 전"이라고 적힌 명령이 이미 나갔을 수도 있어서, 그 상태를 믿을 수 없게 돼요.

**코드: 적고, 보내고, 모르면 나중에 확인하기**

```java src=Unlocks#send
/** 보낸다고 먼저 적고 보내요. 그래야 READY는 "안 보낸 것이 확실함"이에요. */
void send(Job j) throws Exception {
    if (!move(j, "READY", "SENT", "보냄, 답을 기다림")
            && !again(j)) return;                    // 다른 일꾼이 맡았어요
    try {
        settle(j, lock.send(j.command(), j.version()));
    } catch (HttpTimeoutException e) {
        checkLater(j);                               // 실패가 아니라 "모름"
    }
}
```

시간 초과를 잡은 자리에서 실패로 바꾸지 않아요. 확인할 시각만 적고 끝내요. HTTP를 기다리는 동안 DB 트랜잭션은 열어 두지 않아요.

### 모르는 동안은 "모름"이라는 상태에 둬요

![[cc-32-2_모름이라는_상태.svg]]

정해진 시각마다 확인하는 일꾼이 `SENT`인 명령을 찾아 자물쇠에 물어요.

**코드: 물어보고, 다시 보내고, 그만두기**

```java src=Unlocks#check
/** 답을 못 받은 명령을 확인해요. 정해진 시각마다 불려요. */
void check(Job j) throws Exception {
    String seen = lock.find(j.command());
    if (seen.equals("CANNOT_TELL")) {
        move(j, "SENT", "ASK_HUMAN", "장치가 결과를 못 알려 줌");
    } else if (!seen.equals("NOT_SEEN")) {
        settle(j, seen);
    } else if (j.tries() < MAX_TRIES) {
        send(j);                                     // 같은 번호로 다시
    } else {
        settle(j, lock.cancel(j.command()));         // 늦게 와도 못 열게
    }
}
```

상태를 옮기는 조건을 표(상태 전이표)로 정해 두면 코드도 운영도 같은 말을 써요.

| 지금 상태 | 일어난 일 | 옮기는 조건 | 다음 상태 | 남기는 증거 |
|---|---|---|---|---|
| 보내기 전 | 일꾼이 맡음 | 아직 보내기 전일 때만 | 보냄, 모름 | 보낸 횟수 |
| 보냄, 모름 | "열었어요" | 같은 명령 번호 | 열림 | 장치의 답 |
| 보냄, 모름 | "받은 적 없어요" | 세 번 미만 | 보냄, 모름 | 같은 번호로 또 보냄 |
| 보냄, 모름 | "안 열겠어요" | 확보했던 자전거 번호가 그대로 | 풀어 줌 | 장치의 약속 |
| 보냄, 모름 | 장치가 말을 못 함 | 없음 | 사람이 확인 | 물어본 시각 |
| 열림, 풀어 줌 | 늦은 답이 또 옴 | 옮기지 않음 | 그대로 | 다르면 따로 적어 살펴봐요 |

상태마다 손님에게 할 말과 다음 담당도 정해요.

| 상태 | 손님에게 | 다음 점검 | 누가 |
|---|---|---|---|
| 보내기 전 | "여는 중이에요" | 바로 | 일꾼 |
| 보냄, 모름 | "자물쇠를 확인하고 있어요. 다시 누르지 않아도 돼요" | 5초 뒤 | 일꾼 |
| 열림 | "대여 시작" | 없음 | |
| 풀어 줌 | "열지 못했어요. 요금은 없어요" | 없음 | |
| 사람이 확인 | "직원이 확인 중이에요. 다른 자전거를 빌려도 돼요" | 10분 안에 | 당직 직원 |

**오래 기다렸다고 저절로 풀면 안 돼요.** 5분이 지났다는 것은 자물쇠가 잠겨 있다는 증거가 아니에요. 시간이 지나면 하는 일은 "풀기"가 아니라 "사람에게 넘기기"예요.

> [!quote]- 코드 원본: 장치의 말로만 끝내기, 상태 옮기기
> ```java src=Unlocks#settle
> /** 장치가 한 말로만 끝을 정해요. */
> private void settle(Job j, String said) {
>     switch (said) {
>         case "DONE" -> move(j, "SENT", "OPENED", "장치가 열었다고 답함");
>         case "CANCELLED" -> release(j, "장치가 안 열겠다고 답함");
>         default -> move(j, "SENT", "ASK_HUMAN", "뜻밖의 답 " + said);
>     }
> }
> ```
> 내가 본 상태일 때만 옮겨요. 두 일꾼이 같은 명령을 맡아도 한쪽만 성공해요.
> ```java src=Unlocks#move
> /** 내가 본 상태에서만 옮겨요. 0행이면 다른 일꾼이 먼저 옮긴 거예요. */
> private boolean move(Job j, String from, String to, String evidence) {
>     return db.jdbc.sql("""
>             UPDATE unlock_job SET job_state = ?, evidence = ?,
>                 tries = tries + CASE WHEN ? = 'SENT' THEN 1 ELSE 0 END
>             WHERE tenant_id = 'A' AND approval_id = ? AND job_state = ?
>             """).params(to, evidence, to, j.approval(), from).update() == 1;
> }
> ```

### 번호를 기억하는 장치에만 다시 보내요

"열기"는 두 번 해도 괜찮아 보여요. 그 사이에 손님이 잠갔다면 달라요.

![[cc-32-3_다시_보내도_될까.svg]]

**코드: 장치가 지켜 줘야 하는 약속**

```java src=Outside#run
/** 같은 명령 번호는 한 번만 하고, 두 번째부터는 앞의 답을 돌려줘요. */
synchronized String run(String command, int generation) {
    String before = remembers ? seen.get(command) : null;
    if (before != null) return before;               // DONE 또는 CANCELLED
    if (generation < newest) return "TOO_OLD";       // 옛 대여의 명령
    newest = generation;
    effects.add(effect(command));                    // 진짜 효과
    seen.put(command, "DONE");
    return "DONE";
}

/** 아직 안 했으면 "이 번호는 앞으로도 하지 마"라고 적어요. */
synchronized String cancel(String command) {
    String before = seen.putIfAbsent(command, "CANCELLED");
    return before == null ? "CANCELLED" : before;    // 이미 했으면 DONE
}
```

장치나 결제사의 설명서에서 아래 두 가지를 먼저 확인해요.

| 번호를 기억하나 | 결과를 물을 수 있나 | 답이 없을 때 |
|---|---|---|
| 네 | 네 | 묻고, 같은 번호로 또 보내요 |
| 네 | 아니요 | 같은 번호로 또 보내요. 앞의 답이 돌아와요 |
| 아니요 | 네 | 묻기만 해요. 받은 적 없다고 해도 늦게 닿을 수 있으니, 다시 보내면 두 번 될 수 있어요 |
| 아니요 | 아니요 | 다시 보내지 말고 사람이 확인해요 |

**기억하는 기간도 꼭 봐요.** 예를 들어 결제 서비스 Stripe의 API v1은 번호를 적어도 24시간 기억하고, 지운 뒤에 온 같은 번호는 새 요청으로 처리해요. 이틀 뒤의 재시도는 두 번째 결제가 돼요.

> [!quote]- 실행 기록 원본: SendTwice
> ```text out=app/recovery-SendTwice
> 번호를 기억하는 장치에 다시 보냄: 답 DONE, 장치에 일어난 일 [열림, 손님이 잠금]
> 번호를 기억하지 않는 장치에 다시 보냄: 답 DONE, 장치에 일어난 일 [열림, 손님이 잠금, 열림]
> ```

### 실패로 끝내려면, 늦게 와도 못 열게 막아요

"받은 적 없다"는 답만 믿고 자전거를 풀면, 늦은 명령이 닿는 순간 남의 자전거가 열려요. 그래서 그만둘 때는 자물쇠에 **"이 번호는 앞으로도 하지 마"라고** 말하고, 그 약속을 들은 뒤에 풀어요.

#### 실행 직전: 여섯 가지 사고를 냈어요

보내기 직전에 서버를 끄고, 답을 지우고, 명령을 지우고, 그만두려는 순간에 늦은 명령을 닿게 했어요. 끝 상태와 실제로 열린 횟수가 맞는지 봐요.

#### 실행 직후: 기록과 자물쇠가 모두 같았어요

| 생긴 일 | 끝 상태 | 자전거 | 실제로 열린 횟수 |
|---|---|---|---|
| 승인하고 보내기 전에 꺼짐 | 열림 | 대여 중 · 8 | 1 |
| 열렸는데 답이 사라짐 | 열림 | 대여 중 · 8 | 1 |
| 명령이 한 번 안 닿음 | 열림, 두 번 보냄 | 대여 중 · 8 | 1 |
| 끝내 안 닿음 | 풀어 줌 | 가능 · 9 | 0 |
| 그만두려는 순간 늦게 닿음 | 열림 | 대여 중 · 8 | 1 |
| 장치가 결과를 못 알려 줌 | 사람이 확인 | 대여 중 · 8 | 1 |

그만두려는 순간에 명령이 닿은 경우를 보세요. "하지 마"라고 했더니 자물쇠가 "이미 했어요"라고 답해서, 푸는 대신 대여로 끝났어요. **그만두기도 결과를 물어보는 일이에요.**

끝내 안 닿은 경우에는 자전거를 푼 뒤에 늦은 명령을 닿게 해 봤어요. 자물쇠는 `CANCELLED`라고 답하고 열리지 않았어요.

> [!quote]- 실행 기록 원본: UnlockCases (시험 T20)
> ```text out=app/recovery-UnlockCases
> [MySQL 8.4]
>   보내기 전에 꺼짐: OPENED(장치가 열었다고 답함, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
>   열렸는데 답이 사라짐: OPENED(장치가 열었다고 답함, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
>   명령이 한 번 안 닿음: OPENED(장치가 열었다고 답함, 보낸 횟수 2), 자전거 HELD·8, 실제로 열린 횟수 1
>   끝내 안 닿음: RELEASED(장치가 안 열겠다고 답함, 보낸 횟수 3), 자전거 AVAILABLE·9, 실제로 열린 횟수 0
>     그 뒤 늦은 명령이 닿으면: CANCELLED, 열린 횟수 0
>   그만두려는 순간 늦게 닿음: OPENED(장치가 열었다고 답함, 보낸 횟수 3), 자전거 HELD·8, 실제로 열린 횟수 1
>   결과를 못 물어보는 장치: ASK_HUMAN(장치가 결과를 못 알려 줌, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
> [PostgreSQL 17]
>   보내기 전에 꺼짐: OPENED(장치가 열었다고 답함, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
>   열렸는데 답이 사라짐: OPENED(장치가 열었다고 답함, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
>   명령이 한 번 안 닿음: OPENED(장치가 열었다고 답함, 보낸 횟수 2), 자전거 HELD·8, 실제로 열린 횟수 1
>   끝내 안 닿음: RELEASED(장치가 안 열겠다고 답함, 보낸 횟수 3), 자전거 AVAILABLE·9, 실제로 열린 횟수 0
>     그 뒤 늦은 명령이 닿으면: CANCELLED, 열린 횟수 0
>   그만두려는 순간 늦게 닿음: OPENED(장치가 열었다고 답함, 보낸 횟수 3), 자전거 HELD·8, 실제로 열린 횟수 1
>   결과를 못 물어보는 장치: ASK_HUMAN(장치가 결과를 못 알려 줌, 보낸 횟수 1), 자전거 HELD·8, 실제로 열린 횟수 1
> ```

### 늦은 되돌리기가 남의 대여를 풀지 않게 해요

되돌리기도 늦을 수 있어요. 그 사이 자전거의 주인이 바뀌었다면, 자전거 이름만 보고 풀면 안 돼요.

![[cc-32-4_늦은_되돌리기.svg]]

**코드: 내가 확보했던 그 번호일 때만 풀기**

```java src=Unlocks#release
/** 우리가 확보했던 그 번호일 때만 자전거를 풀어요. */
int release(Job j, String why) {
    return db.tx.execute(s -> {
        if (!move(j, "SENT", "RELEASED", why)) return 0;
        return db.jdbc.sql("""
                UPDATE bike SET bike_state = 'AVAILABLE',
                                version_no = version_no + 1
                WHERE tenant_id = 'A' AND bike_id = ?
                  AND bike_state = 'HELD' AND version_no = ?
                """).params(j.bike(), j.version()).update();
    });
}
```

자전거 이름만 견준 코드는 같은 상황에서 U2의 대여를 풀어 버렸어요. 자물쇠도 똑같이 막아요. U2의 10번 명령을 받은 자물쇠는 늦게 온 U1의 8번을 `TOO_OLD`로 거절했어요. [[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]에서 그림으로만 본 "장치 앞 문지기"예요.

> [!quote]- 코드와 실행 기록 원본: OldRelease
> 틀린 되돌리기예요.
> ```java src=OldRelease#blind
> /** 틀린 예: 지금 누구의 대여인지 안 봐요. */
> static int releaseBlind(Db db) {
>     return db.jdbc.sql("""
>             UPDATE bike SET bike_state = 'AVAILABLE',
>                             version_no = version_no + 1
>             WHERE tenant_id = 'A' AND bike_id = 'B17'
>             """).update();
> }
> ```
> ```text out=app/recovery-OldRelease
> [MySQL 8.4]
>   자전거 이름만 보면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 1행, 그 뒤 AVAILABLE·11
>   번호를 견주면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 0행, 그 뒤 HELD·10
> [PostgreSQL 17]
>   자전거 이름만 보면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 1행, 그 뒤 AVAILABLE·11
>   번호를 견주면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 0행, 그 뒤 HELD·10
> 장치도 번호를 견주면: U2의 10번 DONE, 늦게 온 U1의 8번 TOO_OLD, 열린 횟수 1
> ```

### 결제까지 이어지면, 한 단계씩 커밋하고 거꾸로 갚아요

자전거 확보는 우리 DB, 결제는 결제사, 잠금은 자물쇠예요. 셋을 한 트랜잭션으로 묶을 수 없으니 **각자 커밋하면서** 나아가고, 도중에 막히면 앞에서 한 일을 갚아요. 이런 흐름을 **Saga**(사가), 갚는 일을 **보상**(compensation)이라고 해요.

![[cc-32-5_앞으로_가거나_거꾸로_가거나.svg]]

어디까지 했는지를 한 칸에 적어요. 꺼졌다 켜진 프로세스가 이 칸을 보고 이어요.

**코드: 적힌 일을 하고, 확인하면 다음으로**

```java src=Saga#step
/** 지금 상태에 적힌 일을 하고, 끝난 것을 확인하면 다음 상태로 옮겨요. */
void step(String id) throws Exception {
    int version = version(id);
    switch (state(id)) {
        case "PAYING" -> go(id, "PAYING", surely(pay, "P-" + id, version)
                ? "OPENING" : "RELEASING");
        case "OPENING" -> go(id, "OPENING", surely(lock, "L-" + id, version)
                ? "RIDING" : "REFUNDING");
        case "REFUNDING" -> go(id, "REFUNDING", surely(pay, "R-" + id, version)
                ? "RELEASING" : "ASK_HUMAN");
        case "RELEASING" -> releaseBike(id, version);    // DB 한 트랜잭션
        default -> { }                               // 끝난 상태
    }
}
```

`P-`, `L-`, `R-`로 시작하는 번호는 대여 번호에서 만들어요. 다시 해도 **같은 번호**가 나와서 결제사와 자물쇠가 한 번만 해요. 환불을 못 했다고 확인되면 자전거를 풀지 않고 사람에게 넘겨요. 돈을 돌려주지 못했는데 끝났다고 적으면 아무도 다시 보지 않아요.

#### 실행 직전: 결제하자마자, 환불하자마자 꺼요

바깥에서는 이미 일어났는데 우리 표에는 아직 안 적힌 순간이에요. 새 프로세스가 같은 일을 또 하게 돼요.

#### 실행 직후: 결제도 환불도 한 번이에요

| 생긴 일 | 끝난 상태 | 결제사에 남은 것 | 자전거 |
|---|---|---|---|
| 모두 잘 됨 | 이용 중 | 결제 | 대여 중 · 8 |
| 자물쇠가 끝내 안 열림 | 취소됨 | 결제, 환불 | 가능 · 9 |
| 결제 직후에 꺼졌다 이어짐 | 이용 중 | 결제 | 대여 중 · 8 |
| 환불 직후에 꺼졌다 이어짐 | 취소됨 | 결제, 환불 | 가능 · 9 |

> [!quote]- 코드와 실행 기록 원본: Saga, RideSaga
> ```sql src=device.sql#saga
> CREATE TABLE ride_saga (
>     saga_id VARCHAR(24) PRIMARY KEY,
>     bike_id VARCHAR(24) NOT NULL,
>     held_version INTEGER NOT NULL,
>     saga_state VARCHAR(12) NOT NULL,         -- 지금 하고 있는 일
>     CHECK (saga_state IN ('PAYING', 'OPENING', 'RIDING',
>         'REFUNDING', 'RELEASING', 'CANCELLED', 'ASK_HUMAN'))
> );
> ```
> 세 번 보내도 모르면, 앞으로도 못 하게 막고 끝내요.
> ```java src=Saga#surely
> /** 같은 번호로 세 번까지 보내고, 그래도 모르면 앞으로도 못 하게 막아요. */
> private boolean surely(Outside.Line to, String command, int version)
>         throws Exception {
>     for (int i = 0; i < 3; i++) {
>         try {
>             String said = to.send(command, version);
>             return said.equals("DONE");
>         } catch (HttpTimeoutException e) { /* 모름. 같은 번호로 또 */ }
>     }
>     return to.cancel(command).equals("DONE");        // 그사이 됐을 수도 있어요
> }
> ```
> ```text out=app/recovery-RideSaga
> [MySQL 8.4]
>   모두 잘 됨: RIDING, 결제사 [결제], 장치 [열림], 자전거 HELD·8
>   잠금이 끝내 안 열림: CANCELLED, 결제사 [결제, 환불], 장치 [], 자전거 AVAILABLE·9. 되돌리기 전에 U2가 빌리려 하면 BIKE_UNAVAILABLE
>   결제한 직후에 꺼짐: 표에는 PAYING, 결제사에는 [결제]
>     새 프로세스가 이어서: RIDING, 결제사 [결제], 장치 [열림], 자전거 HELD·8
>   환불한 직후에 꺼짐: 표에는 REFUNDING, 결제사에는 [결제, 환불]
>     새 프로세스가 이어서: CANCELLED, 결제사 [결제, 환불], 장치 [], 자전거 AVAILABLE·9
> [PostgreSQL 17]
>   모두 잘 됨: RIDING, 결제사 [결제], 장치 [열림], 자전거 HELD·8
>   잠금이 끝내 안 열림: CANCELLED, 결제사 [결제, 환불], 장치 [], 자전거 AVAILABLE·9. 되돌리기 전에 U2가 빌리려 하면 BIKE_UNAVAILABLE
>   결제한 직후에 꺼짐: 표에는 PAYING, 결제사에는 [결제]
>     새 프로세스가 이어서: RIDING, 결제사 [결제], 장치 [열림], 자전거 HELD·8
>   환불한 직후에 꺼짐: 표에는 REFUNDING, 결제사에는 [결제, 환불]
>     새 프로세스가 이어서: CANCELLED, 결제사 [결제, 환불], 장치 [], 자전거 AVAILABLE·9
> ```

### 갚은 일은 없던 일이 아니에요

![[cc-32-6_없던_일과_갚은_일.svg]]

손님의 카드 명세에는 결제와 환불이 모두 찍히고, 결제 알림도 이미 갔어요. 실험에서 되돌리는 동안 U2가 빌리려 하자 `BIKE_UNAVAILABLE`이 나왔어요. 결국 취소될 대여가 **남에게 보였고, 영향을 줬어요.**

| 한 일 | 갚는 방법 | 남는 것 |
|---|---|---|
| 자전거 확보 | 확보했던 번호로 풀기 | 번호가 하나 오름, 그동안 못 빌린 손님 |
| 결제 | 환불 | 결제와 환불 기록, 환불까지 걸리는 며칠 |
| 문자 보내기 | "취소됐어요"를 또 보내기 | 앞 문자는 못 거둬요 |
| 자물쇠 열기 | 갚을 수 없음 | 이미 타고 갔을 수 있어요 |

그래서 순서가 중요해요. **되돌리기 어려운 일은 뒤에** 둬요. 여기서는 자물쇠 열기가 마지막이에요. 열린 다음에는 갚는 길 대신, 끝까지 대여로 처리하는 길만 남겨요.

**정확히 말하면** Saga는 원자성 가운데 "끝나거나 갚거나"만 맡아요. 중간 상태를 남에게 숨기는 격리는 없어요. AWS의 설계 지침도 Saga에는 트랜잭션 격리가 없다고 적고, 처리 중이라는 표시를 데이터에 남기는 방법을 권해요. 여기서는 자전거의 `HELD`가 그 표시예요.

### 두 DB를 한 번에 커밋하는 방법도 있어요

**2단계 커밋**(2PC)은 조정자가 모두에게 "커밋할 수 있나요?"를 묻고, 모두 "네"라고 하면 그때 커밋을 시켜요. "네"라고 한 쪽은 결정을 들을 때까지 마음대로 끝낼 수 없어요.

![[cc-32-7_결정을_기다리는_둘.svg]]

#### 실행 직전: 둘 다 "네"라고 한 뒤 조정자를 꺼요

MySQL과 PostgreSQL에 같은 자전거를 두고, 한 번에 확보해요. 두 DB가 준비한 직후에 결정할 프로그램이 사라져요.

**코드: 두 DB에 준비시키기**

```java src=TwoPhase#prepare
try (var a = open("mysql"); var b = open("postgres")) {
    run(a, "XA START 'ride-1'", HOLD, "XA END 'ride-1'",
            "XA PREPARE 'ride-1'");              // "커밋할 수 있어요"
    run(b, "BEGIN", HOLD, "PREPARE TRANSACTION 'ride-1'");
}                                                // 결정하기 전에 꺼짐
```

#### 실행 직후: 아무도 못 빌리고, 결정만 기다려요

| 본 것 | MySQL | PostgreSQL |
|---|---|---|
| 남이 읽은 B17 | 가능 · 7 | 가능 · 7 |
| 다른 손님이 바꾸려 하면 | 1초 기다리다 포기 | 1초 기다리다 포기 |
| 결정을 기다리는 트랜잭션 | 1개 | 1개 |
| 조정자가 돌아와 커밋하면 | 대여 중 · 8 | 대여 중 · 8 |

연결이 끊겨도 준비한 트랜잭션은 **DB에 남아 잠금을 쥐고 있어요.** 2단계 커밋을 쓰려면 이런 조건이 필요해요.

- 참여하는 쪽이 모두 "준비" 명령을 지원해요. 대부분의 결제 API와 자물쇠에는 없어요.
- 결정을 디스크에 남기고, 꺼졌다 켜지면 **반드시 끝맺는** 조정자가 있어요.
- 그동안 잠긴 행을 기다릴 수 있어요.

PostgreSQL은 이 기능을 기본으로 꺼 두고, 응용 프로그램이 직접 쓰지 말라고 적어요. 실습에서는 `max_prepared_transactions=4`로 켰어요.

> [!quote]- 코드와 실행 기록 원본: TwoPhase
> 결정을 기다리는 트랜잭션을 찾는 명령이에요.
> ```java src=TwoPhase#recover
> int inMy = count("mysql", "XA RECOVER");         // 결정을 기다리는 것
> int inPg = count("postgres", "SELECT gid FROM pg_prepared_xacts");
> ```
> ```text out=app/recovery-TwoPhase
> 둘 다 준비한 뒤 결정하는 쪽이 꺼짐: MySQL AVAILABLE·7, PostgreSQL AVAILABLE·7
>   다른 손님이 B17을 바꾸려 하면: MySQL 1초 기다리다 포기, PostgreSQL 1초 기다리다 포기
>   결정을 기다리는 트랜잭션: MySQL 1개, PostgreSQL 1개
> 돌아와서 기록대로 커밋하면: MySQL HELD·8, PostgreSQL HELD·8
> ```

### 무엇을 고를까요

| 보호 카드 | 로컬 트랜잭션과 명령 표 | Saga | 2단계 커밋 |
|---|---|---|---|
| 무엇을 지키나 | 승인과 "보낼 일"이 함께 남음 | 여러 단계가 끝나거나 갚아짐 | 여러 DB가 함께 커밋 |
| 어디까지 지키나 | 우리 DB 하나 | 번호를 기억하는 바깥까지 | 준비를 지원하는 DB끼리 |
| 언제 결정되나 | DB 커밋 | 마지막 단계나 마지막 보상 | 조정자가 결정을 적을 때 |
| 지면 어떻게 하나 | 확인하고 다시 보내요 | 거꾸로 갚아요 | 모두 되돌려요 |
| 남는 위험 | 결과를 못 알려 주는 장치 | 중간 상태가 보임, 갚지 못함 | 조정자가 꺼지면 잠긴 채 멈춤 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 한 DB 안에서 끝낼 수 있음 | 트랜잭션 하나. 가장 단순하고 강해요 |
| 외부 호출이 하나 | 명령 표와 확인 일꾼 |
| 외부 호출이 여럿이고 순서가 있음 | Saga. 되돌리기 어려운 일을 뒤에 |
| 같은 회사의 DB 둘, 전용 트랜잭션 관리자가 있음 | 2단계 커밋도 후보예요. DB를 합치는 쪽을 먼저 검토해요 |
| 장치가 번호도 결과도 모름 | 자동으로 다시 하지 않기. 확인 화면과 담당자를 먼저 만들어요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 답이 없는 결제 네 건이 쌓여 있어요. 지난 시간과 결제사의 답을 보고 저마다 다음에 할 일을 정하세요. [[CC_연습문제#^ex-32|연습문제 32]] · [[CC_연습문제_해설#^sol-32|해설 32]]

**면접 질문**: "외부 결제 API가 타임아웃 났을 때 어떻게 처리하나요?" [[CC_면접_질문#^iv-32|면접 질문 32]]

- 꼬리 질문: 결제사가 "그런 요청을 받은 적 없다"고 답하면 실패로 끝내도 되나요?
- 꼬리 질문: 보상과 롤백은 무엇이 다른가요?

**핵심 세 문장**

1. 시간 초과는 실패가 아니라 모름이고, 모름은 저장해 두고 확인해야 끝나요.
2. 다시 보내기는 상대가 번호를 기억할 때만, 그만두기는 늦게 와도 못 하게 막은 뒤에만 안전해요.
3. 보상은 새 기록을 더해 갚는 일이라, 그 사이에 남이 본 것까지 없애지는 못해요.

**다음 장으로 넘어갈 기준**: "5분 동안 답이 없으면 자동으로 반납 처리하죠"라는 제안이 왜 위험한지 말할 수 있으면 돼요. 이렇게 갚고 고친 기록이 쌓이면, 어제 뽑은 숫자와 오늘 뽑은 숫자가 달라져요. 무엇을 믿을까요?

### 출처

- Saga의 구성, 멱등성, 격리가 없다는 점: [AWS Prescriptive Guidance, Saga orchestration](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-orchestration.html), 처음 제안한 글의 요약: [Garcia-Molina와 Salem, SAGAS(1987)](https://www.cs.princeton.edu/research/techreps/598)
- 준비한 트랜잭션이 잠금을 쥐고 남는 것, 직접 쓰지 말라는 안내: [PostgreSQL 17, PREPARE TRANSACTION](https://www.postgresql.org/docs/17/sql-prepare-transaction.html), 기본이 꺼짐: [Resource Consumption](https://www.postgresql.org/docs/17/runtime-config-resource.html)
- MySQL의 XA 상태와 `XA RECOVER`: [MySQL 8.4, XA Transaction States](https://dev.mysql.com/doc/refman/8.4/en/xa-states.html), [Restrictions on XA Transactions](https://dev.mysql.com/doc/refman/8.4/en/xa-restrictions.html)
- 번호를 기억하는 기간의 예: [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests)
- 직접 실행(가짜 장치와 실제 HTTP, 프로세스 종료, 두 DB): `UnlockCases`, `RideSaga` / 두 DB: `OldRelease`, `TwoPhase` / 가짜 장치만: `SameTimeout`, `SendTwice`

---

## 33장. 어제와 오늘의 집계가 다르면 무엇을 믿어야 할까? ^cc-33

### 먼저 답부터

**두 숫자가 다 맞을 수 있어요. "언제까지 알게 된 것으로 셌나"가 달라요. 어제 숫자는 그대로 두고, 그 뒤에 알게 된 것을 따로 더해요.**

![[cc-33-1_자정을_넘어온_소식.svg]]

- 일어난 때와 **알게 된 때**는 달라요.
- 합계는 언제든 다시 만들 수 있고, **일어난 일의 기록**은 다시 만들 수 없어요.
- 합계가 같아도 틀릴 수 있어요. **한 건씩** 맞춰 봐야 해요.

### 어떤 일이 있었나요

> 매일 0시 5분에 전날 지급한 점수를 보고해요. 19일 새벽의 보고서에는 18일이 400점이었는데, 아침에 같은 조회를 돌리니 600점이었어요. 회계팀이 물었어요. "어느 쪽이 맞아요? 그리고 내일은 또 얼마가 되나요?"

이 장을 마치면 숫자가 다를 때 어느 기록이 원천인지 말하고, 차이를 이유대로 나눠 두 번 돌려도 같게 고칠 수 있어요.

### 고칠 쪽은 다시 만들 수 있는 쪽이에요

![[cc-33-2_원천과_다시_만든_것.svg]]

| 말 | 뜻 | 틀렸을 때 |
|---|---|---|
| **원천 기록** | 일어난 일을 처음 적은 것. 반납 기록 | 지우지 않고, 바로잡는 기록을 더해요 |
| **원장** | 돈이나 점수가 움직인 이유와 양을 쌓은 것 | 보정 줄을 더해요 |
| **파생 상태** | 원천에서 계산해 낸 것. 지갑 잔액, 하루 합계 | 다시 계산해서 바꿔요 |
| **조회 모델** | 화면에 빨리 보여 주려고 모양을 바꿔 둔 것. 순위 화면 | 통째로 버리고 다시 만들어요 |

"지갑이 원장과 다르면 원장이 맞다"는 규칙을 **미리** 정해 둬야 해요. 사고가 난 뒤에 정하면 자기에게 유리한 숫자를 고르게 돼요.

**정확히 말하면** 원천도 틀릴 수 있어요. 반납 버튼이 눌리지 않았거나 센서가 고장 나면 원천에 구멍이 있어요. 그래서 지급은 반납 기록과, 반납 기록은 자물쇠의 보고와 견줘요. 우리 결제 기록은 결제사가 주는 거래 파일과 견줘요. **서로 다른 곳에서 만들어진 두 기록**을 맞춰야 뜻이 있어요.

### 마감한 숫자는 고치지 않아요

마감은 "0시 5분까지 알게 된 것으로 18일을 셌다"는 뜻이에요. 합계 옆에 그 시각을 꼭 적어요.

**코드: 센 시각까지 함께 적기**

```java src=DayClose#close
db.jdbc.sql("""
        INSERT INTO day_close
        SELECT DATE '2026-05-18', TIMESTAMP '2026-05-19 00:05:00',
               COUNT(*), SUM(points)
        FROM ride_return
        WHERE returned_at >= '2026-05-18' AND returned_at < '2026-05-19'
          AND received_at <= '2026-05-19 00:05:00'
        """).update();
```

#### 실행 직전: 마감하고, 다음 날 아침에 또 세요

R3은 23시 58분에 반납했고, 통신이 끊겨서 0시 20분에야 서버에 왔어요. 세는 방법 세 가지를 견줘요.

#### 실행 직후: 늦게 온 것은 보정으로 들어가요

| 세는 방법 | 18일 | 문제 |
|---|---|---|
| 반납한 날로, 0시 5분까지 안 것 | 2건, 400점 | R3이 빠져 있어요 |
| 반납한 날로, 셀 때마다 새로 | 3건, 600점 | 볼 때마다 달라질 수 있어요 |
| 알게 된 날로 | 2건, 19일에 1건 | 안 바뀌지만 "18일에 반납한 수"가 아니에요 |

![[cc-33-3_마감과_보정.svg]]

**코드: 마감 뒤에 알게 된 것만 더하기**

```java src=DayClose#late
return db.jdbc.sql("""
        INSERT INTO day_change
        SELECT c.day_of, r.ride_id, r.points, '늦게 도착'
        FROM ride_return r
        JOIN day_close c ON c.day_of = CAST(r.returned_at AS DATE)
        WHERE r.received_at > c.as_of
          AND NOT EXISTS (SELECT 1 FROM day_change x
              WHERE x.day_of = c.day_of AND x.ride_id = r.ride_id)
        """).update();
```

한 번 더 돌리면 0건이에요. 대여 번호와 이유가 유일 키라서 두 번 더해지지 않아요. "18일은 400점으로 마감, 19일에 200점 보정, 지금 600점"이라고 답하면 회계팀의 두 질문이 함께 풀려요.

늦게 오는 것을 언제까지 받을지도 정해요. 예를 들어 "사흘 뒤까지는 그날의 보정으로, 그 뒤에는 이번 달의 보정으로"처럼요. 이것은 기술이 아니라 **회계와 함께 정할 정책**이에요.

**날짜의 경계도 적어 둬요.** DB에 UTC로 저장했다면 한국의 5월 18일은 17일 15시부터 18일 15시 전까지예요. `DATE(returned_at)`으로 그냥 자르면 아침 9시 전의 반납이 전날로 가요. [[CC-7부_여러_인스턴스와_분산_환경#^cc-27|27장]]의 시간대와 같은 이야기예요.

> [!quote]- 코드와 실행 기록 원본: DayClose
> ```sql src=audit.sql#close
> CREATE TABLE day_close (                     -- 한 번 적으면 고치지 않아요
>     day_of DATE PRIMARY KEY,
>     as_of TIMESTAMP(6) NOT NULL,             -- 이때까지 받은 것으로 셈
>     rides INTEGER NOT NULL,
>     points INTEGER NOT NULL
> );
> CREATE TABLE day_change (                    -- 마감 뒤에 알게 된 것
>     day_of DATE NOT NULL,
>     ride_id VARCHAR(24) NOT NULL,
>     points INTEGER NOT NULL,
>     reason VARCHAR(40) NOT NULL,
>     PRIMARY KEY (day_of, ride_id, reason)    -- 다시 돌려도 한 번
> );
> ```
> ```text out=app/recovery-DayClose
> [MySQL 8.4]
>   5월 19일 0시 5분에 마감: 2건 400점
>   다음 날 아침에 다시 세면: 3건 600점
>   받은 날로 세면: 18일 2건, 19일 1건
>   마감 뒤에 알게 된 것을 적음: 1건, 한 번 더 돌리면 0건
>   마감 2건 400점 + 보정 200점
> [PostgreSQL 17]
>   5월 19일 0시 5분에 마감: 2건 400점
>   다음 날 아침에 다시 세면: 3건 600점
>   받은 날로 세면: 18일 2건, 19일 1건
>   마감 뒤에 알게 된 것을 적음: 1건, 한 번 더 돌리면 0건
>   마감 2건 400점 + 보정 200점
> ```

### 합계가 같아도 두 건이 틀릴 수 있어요

원천에서 "줘야 할 것"을 계산하고, 원장의 "준 것"과 **대여별로** 맞춰요. 이 일을 **대사**(reconciliation)라고 해요.

![[cc-33-4_600점과_600점.svg]]

두 번 준 R1과 빠진 R2가 서로를 가렸어요. 합계는 "이상이 있나?"를 빨리 보는 데만 쓰고, 맞다는 증거로 쓰지 않아요. **건수, 합계, 건별 차이**를 함께 봐요.

**코드: 숫자를 보고 이유를 나누기**

```java src=Repair#verdict
/** 숫자만 보고 이유를 나눠요. 방금 반납한 것은 아직 틀린 게 아니에요. */
String verdict() {
    if (due == paid) return "맞음";
    if (recent) return "기다림";
    if (due == 0) return "근거 없음";            // 사람이 봐요
    if (paid == 0) return "빠짐";
    return paid > due ? "더 줌" : "덜 줌";
}
```

R4는 1분 전에 반납해서 이벤트가 오는 중이에요. 기다림을 따로 두지 않으면, 대사가 먼저 지급하고 이벤트가 또 와서 매일 헛된 알림이 울려요.

| 판정 | 뜻 | 할 일 |
|---|---|---|
| 빠짐 | 줘야 하는데 안 줌 | 원래 지급과 **같은 키**로 지급해요 |
| 더 줌, 덜 줌 | 준 양이 다름 | 차이만큼 보정 줄을 더해요 |
| 근거 없음 | 반납 기록이 없는데 줌 | 자동으로 뺏지 않아요. 사람이 봐요 |
| 기다림 | 10분이 안 지남 | 다음 대사에서 다시 봐요 |

#### 실행 직전: 고치고, 한 번 더 고치고, 늦은 이벤트를 보내요

고치는 프로그램도 꺼졌다 다시 돌아요. 고친 뒤에 원래 이벤트가 뒤늦게 올 수도 있어요.

#### 실행 직후: 두 번째는 0건, 늦은 이벤트는 0행이에요

| 한 일 | 결과 |
|---|---|
| 고치기 | 2건. R1에 −200점, R2에 +200점 |
| 한 번 더 고치기 | 0건 |
| 빠졌던 R2의 이벤트가 이제야 옴 | 0행. 이미 같은 키로 줬어요 |
| 기다리던 R4의 이벤트가 옴 | 1행. 모두 맞음 |

원래 줄은 지우지 않아요. "400점을 줬다가 200점을 되돌렸다"가 남아 있어야, 손님이 물을 때 답할 수 있어요.

> [!quote]- 코드와 실행 기록 원본: Repair
> 원천과 원장을 대여별로 맞추는 질의예요.
> ```java src=Repair#lines
> return db.jdbc.sql("""
>         SELECT s.ride_id, s.points,
>                COALESCE(SUM(p.points), 0), COUNT(p.entry_key),
>                CASE WHEN s.returned_at > CURRENT_TIMESTAMP(6)
>                     - INTERVAL '10' MINUTE THEN 1 ELSE 0 END
>         FROM should_pay s LEFT JOIN pay_entry p ON p.ride_id = s.ride_id
>         GROUP BY s.ride_id, s.points, s.returned_at ORDER BY s.ride_id
>         """)
> ```
> 이유마다 다르게 고쳐요. 키가 같으면 두 번째는 들어가지 않아요.
> ```java src=Repair#repair
> /** 차이만큼 새 줄을 더해요. 원래 줄은 고치지도 지우지도 않아요. */
> static int repair(Db db) {
>     int fixed = 0;
>     for (Line l : lines(db)) {
>         fixed += switch (l.verdict()) {
>             case "빠짐" -> pay(db, "RETURN:" + l.ride(), l.ride(),
>                     l.due(), "늦게 지급");           // 원래 지급과 같은 키
>             case "더 줌" -> pay(db, "FIX:" + l.ride() + ":" + l.times(),
>                     l.ride(), l.due() - l.paid(), "중복 되돌림");
>             default -> 0;                            // 기다리거나 사람이 봐요
>         };
>     }
>     return fixed;
> }
> ```
> ```sql src=audit.sql#entry
> CREATE TABLE pay_entry (                     -- 지급과 보정을 쌓는 원장
>     entry_key VARCHAR(48) PRIMARY KEY,       -- 같은 일은 한 번만
>     ride_id VARCHAR(24) NOT NULL,
>     points INTEGER NOT NULL,
>     reason VARCHAR(40) NOT NULL
> );
> ```
> ```text out=app/recovery-Repair
> [MySQL 8.4]
>   10분 넘게 지난 것만 합계: 줘야 할 것 600점, 준 것 600점
>   R1: 줘야 할 것 200, 준 것 400, 더 줌
>   R2: 줘야 할 것 200, 준 것 0, 빠짐
>   R3: 줘야 할 것 200, 준 것 200, 맞음
>   R4: 줘야 할 것 200, 준 것 0, 기다림
>   고치기: 2건, 한 번 더 돌리면 0건
>   R1: 줘야 할 것 200, 준 것 200, 맞음
>   R2: 줘야 할 것 200, 준 것 200, 맞음
>   R3: 줘야 할 것 200, 준 것 200, 맞음
>   R4: 줘야 할 것 200, 준 것 0, 기다림
>   빠졌던 R2의 이벤트가 이제야 오면: 0행
>   R4의 이벤트가 오면: 1행
> [PostgreSQL 17]
>   10분 넘게 지난 것만 합계: 줘야 할 것 600점, 준 것 600점
>   R1: 줘야 할 것 200, 준 것 400, 더 줌
>   R2: 줘야 할 것 200, 준 것 0, 빠짐
>   R3: 줘야 할 것 200, 준 것 200, 맞음
>   R4: 줘야 할 것 200, 준 것 0, 기다림
>   고치기: 2건, 한 번 더 돌리면 0건
>   R1: 줘야 할 것 200, 준 것 200, 맞음
>   R2: 줘야 할 것 200, 준 것 200, 맞음
>   R3: 줘야 할 것 200, 준 것 200, 맞음
>   R4: 줘야 할 것 200, 준 것 0, 기다림
>   빠졌던 R2의 이벤트가 이제야 오면: 0행
>   R4의 이벤트가 오면: 1행
> ```

### 다시 만드는 사이에도 새 일이 들어와요

지갑이 원장과 달라서 원장을 더해 지갑을 덮어쓰기로 했어요. 더하는 데 시간이 걸리고, 그 사이에 200점이 지급됐어요.

![[cc-33-5_더하는_사이에_온_지급.svg]]

읽고, 계산하고, 옛 값을 근거로 쓰는 [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00|0장]]의 사고가 고치는 프로그램에서 또 났어요.

**코드: 지갑을 먼저 잠그고 더하기**

```java src=RebuildWallet#rebuild
/** 원장의 합을 구해 지갑에 적어요. 그 사이 지급은 지갑 행에서 기다려요. */
static void rebuild(Db db, boolean lock, Runnable afterSum) {
    db.tx.executeWithoutResult(s -> {
        if (lock) db.jdbc.sql("""
                SELECT balance FROM wallet
                WHERE tenant_id = 'A' AND rider_id = 'U1' FOR UPDATE
                """).query(Integer.class).single();
        int sum = db.jdbc.sql("SELECT SUM(points) FROM reward_grant")
                .query(Integer.class).single();
        db.jdbc.sql("UPDATE wallet SET balance = ? WHERE rider_id = 'U1'")
                .param(1000 + sum).update();
    });
}
```

지갑을 먼저 잠그니 새 지급이 지갑 차례를 기다렸고, 끝나고 보니 지갑도 원장도 1,400점이었어요. 이 방법이 맞으려면 **지급하는 쪽도 원장과 지갑을 한 트랜잭션에서** 바꿔야 해요.

지갑이 수백만 개면 하나씩 잠그며 돌아요. 한 번에 잠그고 오래 더하면 그동안 아무도 점수를 못 받아요. 표 전체를 다시 만들 때는 새 표를 옆에 만들고, 어디까지 반영했는지 번호를 적어 뒤따라 채운 다음 바꿔 끼워요.

> [!quote]- 실행 기록 원본: RebuildWallet
> ```text out=app/recovery-RebuildWallet
> [MySQL 8.4]
>   더한 다음 덮어씀: 전 1,000, 다시 만든 뒤 지갑 1,200, 원장으로는 1,400
>   지갑을 잠그고 더함: 전 1,000, 다시 만든 뒤 지갑 1,400, 원장으로는 1,400
> [PostgreSQL 17]
>   더한 다음 덮어씀: 전 1,000, 다시 만든 뒤 지갑 1,200, 원장으로는 1,400
>   지갑을 잠그고 더함: 전 1,000, 다시 만든 뒤 지갑 1,400, 원장으로는 1,400
> ```

### 기록과 자물쇠가 다르면, 언제 한 말인지부터 봐요

DB에는 대여 중인데 자물쇠는 잠겼다고 해요. 둘 중 하나가 거짓말을 하는 게 아니라, **서로 다른 때**를 말하고 있을 수 있어요.

![[cc-33-6_기록과_장치가_다를_때.svg]]

**코드: 무엇을 할지 정하는 함수**

```kotlin src=WhoIsRight#judge
enum class Todo { NOTHING, WAIT, FINISH_RETURN, LOCK_CHECK, ASK_DEVICE }

data class Report(val open: Boolean, val at: Instant)     // 장치가 말한 것과 그때

/** held: 우리 기록으로 대여 중인가, changedAt: 우리 기록이 바뀐 때 */
fun judge(held: Boolean, changedAt: Instant, said: Report?, now: Instant): Todo =
    when {
        said == null || said.at < now - Duration.ofMinutes(5) -> Todo.ASK_DEVICE
        said.at < changedAt -> Todo.WAIT          // 우리 기록보다 옛날 이야기
        held == said.open -> Todo.NOTHING
        held -> Todo.FINISH_RETURN                // 잠겼는데 대여 중: 반납 확인
        else -> Todo.LOCK_CHECK                   // 열렸는데 대여 없음: 급해요
    }
```

이 함수는 **고치지 않고 할 일만 정해요.** 대여 중인데 잠겼다면 손님이 가게 앞에 잠깐 세운 것일 수도 있어서, 요금을 멈추기 전에 반납했는지 물어요. 대여가 없는데 열렸다면 도난일 수 있으니 바로 사람을 보내요. DB도 시계도 부르지 않아서, 온갖 경우를 넣어 보기 쉬워요([[CC-9부_서비스_간_복구와_검증_방법#^cc-34|34장]]).

자물쇠의 시계가 틀리면 "먼저 한 말"을 잘못 가릴 수 있어요. 가능하면 시각 대신 **명령 번호나 자전거 번호**를 보고에 함께 싣게 해요.

> [!quote]- 실행 기록 원본: WhoIsRight
> ```text out=app/recovery-WhoIsRightKt
> 대여 중, 장치 열림: NOTHING
> 대여 중, 장치 잠김: FINISH_RETURN
> 반납됨, 장치 열림: LOCK_CHECK
> 방금 대여, 그 전의 잠김 보고: WAIT
> 반납됨, 보고가 9분 전: ASK_DEVICE
> 대여 중, 보고 없음: ASK_DEVICE
> ```

### 무엇을 고를까요

| 보호 카드 | 마감과 보정 | 건별 대사와 고치기 | 원장에서 다시 만들기 |
|---|---|---|---|
| 무엇을 지키나 | 한 번 말한 숫자가 안 바뀜 | 빠짐과 중복이 남지 않음 | 파생 숫자가 원장과 같음 |
| 어디까지 지키나 | 마감 시각까지 알게 된 것 | 견준 두 기록과 견준 기간 | 원장에 적힌 것까지 |
| 언제 결정되나 | 마감 행이 커밋될 때 | 보정 줄이 커밋될 때 | 덮어쓴 값이 커밋될 때 |
| 지면 어떻게 하나 | 보정 줄을 더해요 | 이유대로 고치거나 사람이 봐요 | 잠그고 다시 더해요 |
| 남는 위험 | 정한 기간보다 더 늦은 것 | 두 기록이 함께 놓친 것 | 다시 만드는 사이의 새 일 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 화면의 참고용 숫자 | 볼 때마다 다시 세요. "지금 기준"이라고 적어요 |
| 정산, 회계, 외부에 낸 보고 | 마감 행과 보정 줄 |
| 돈이나 점수가 여러 시스템을 지남 | 매일 건별 대사. 결제는 결제사의 파일과도 |
| 순위, 검색용 표 | 원장에서 통째로 다시 만들기 |
| 데이터가 적고 한 DB 안 | 파생 값을 두지 말고 그때그때 더하기. 어긋날 것이 없어요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: UTC로 저장한 반납 네 건으로 한국의 5월 18일을 마감하고, 사흘 뒤의 숫자까지 설명해 보세요. [[CC_연습문제#^ex-33|연습문제 33]] · [[CC_연습문제_해설#^sol-33|해설 33]]

**면접 질문**: "어제 뽑은 통계와 오늘 뽑은 통계가 다르면 어떻게 하나요?" [[CC_면접_질문#^iv-33|면접 질문 33]]

- 꼬리 질문: 합계가 일치하면 대사를 끝내도 되나요?
- 꼬리 질문: 고치는 배치가 도중에 꺼져서 다시 돌면 어떻게 되나요?

**핵심 세 문장**

1. 숫자에는 "언제까지 알게 된 것으로 셌나"가 함께 있어야 해요.
2. 원천과 원장은 지우지 않고 더해서 바로잡고, 파생 숫자는 다시 만들어요.
3. 대사는 한 건씩 맞추고, 고치는 일도 두 번 돌아도 같게 만들어요.

**다음 장으로 넘어갈 기준**: "합계가 맞으니 이상 없어요"라는 보고에 무엇을 더 물을지 말할 수 있으면 돼요. 고친 코드가 정말 고쳐졌는지는 시험으로 확인해요. 그런데 그 시험은 믿을 만한가요?

### 출처

- 마감 시각을 적고 보정을 더하는 방법, 5분과 10분의 한도: 이 책이 정한 정책이에요. 회사의 회계 규칙이 먼저예요
- 다시 만들 때 거는 행 잠금: [MySQL 8.4, Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html), [PostgreSQL 17, Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html)
- 직접 실행(두 DB): `DayClose`, `Repair`, `RebuildWallet` / 순수 함수: `WhoIsRight`

---

## 34장. 1만 번 성공한 테스트가 안전성을 증명할까? ^cc-34

### 먼저 답부터

**아니요. 1만 번 모두 통과해도, 나쁜 순서가 한 번도 안 나왔을 뿐일 수 있어요. 나쁜 순서를 일부러 만들어, 틀린 코드가 반드시 떨어지게 해요.**

![[cc-34-1_만_번과_한_번.svg]]

- 여러 번 돌리기는 **운**에 맡기는 시험이에요.
- 순서를 정하면 한 번으로도 **늘** 잡아요.
- 시험을 믿기 전에, **틀린 코드를 넣어 떨어지는지** 먼저 봐요.

### 어떤 일이 있었나요

> 대여 코드를 고친 동료가 말했어요. "동시에 두 명이 누르는 테스트를 1만 번 돌렸는데 다 통과했어요." 그대로 배포했고, 하루 대여 30만 건 가운데 매일 몇십 건씩 한 자전거에 두 명이 나왔어요. 테스트는 여전히 초록색이었어요.

이 장을 마치면 동시성 테스트가 무엇을 증명하고 무엇을 못 하는지 가르고, 틀린 코드를 반드시 떨어뜨리는 시험을 쓸 수 있어요.

### 우연에 맡기면 1만 번에 한두 번이에요

첫 장의 틀린 코드예요. 확인과 바꾸기 사이에 다른 사람이 끼어들 틈이 있어요.

**코드: 틀린 버전과 고친 버전**

```java src=TenThousand#take
boolean take() {
    if (safe) return free.compareAndSet(true, false);
    if (!free.get()) return false;               // 확인하고
    afterRead.run();                             // 시험이 멈추는 자리
    free.set(false);                             // 나중에 바꿔요
    return true;
}
```

#### 실행 직전: 두 명이 2ms 안의 아무 때나 누르게 해요

실제 손님처럼 조금씩 다른 때에 누르게 하고, 틀린 코드를 1만 번 돌려요. 이 시험을 세 번 해요.

#### 실행 직후: 1만 번에 1번, 3번, 2번이에요

100번만 돌렸다면 거의 늘 통과했을 거예요. 틈이 아주 짧아서 겹치는 일이 드물 뿐, 없는 게 아니에요. 이 횟수는 컴퓨터와 그날의 바쁨에 따라 달라져요.

**0번 실패는 무엇을 뜻하나요?** 서로 영향이 없는 시험을 n번 해서 한 번도 안 틀렸다면, 실패할 확률은 **3/n보다 작다**고 95%쯤 믿을 수 있어요.

| 모두 통과한 횟수 | 실패할 확률의 위쪽 한계 | 하루 30만 건이라면 |
|---|---|---|
| 100번 | 3% | 9,000건까지 |
| 1만 번 | 0.03% | 90건까지 |

이 계산도 **테스트와 운영의 환경이 같을 때**만 맞아요. 운영의 서버는 더 바쁘고 코어 수도 달라서, 틈이 더 자주 벌어질 수 있어요.

> [!quote]- 실행 기록 원본: TenThousand
> ```text out=app/recovery-TenThousand
> 1번째 시험. 틀린 코드를 10,000번: 두 명이 성공한 것 1번
> 2번째 시험. 틀린 코드를 10,000번: 두 명이 성공한 것 3번
> 3번째 시험. 틀린 코드를 10,000번: 두 명이 성공한 것 2번
> 순서를 정한 시험 한 번. 틀린 코드: 성공 2명, 고친 코드: 성공 1명
> ```

### 나쁜 순서를 정해 두면 한 번이면 돼요

![[cc-34-2_둘_다_읽을_때까지.svg]]

확인과 바꾸기 사이에 **시험이 끼어들 자리**를 하나 만들고, 둘이 모두 도착해야 문이 열리는 `CyclicBarrier`를 둬요.

**코드: 둘 다 읽은 뒤에야 바꾸게 하기**

```java src=TenThousand#forced
/** 둘 다 읽은 뒤에야 바꾸게 해요. 운이 끼어들 자리가 없어요. */
static int forced(boolean safe) throws Exception {
    var bothRead = new CyclicBarrier(2);
    var bike = new Bike(safe);
    bike.afterRead = () -> meet(bothRead);
    try (var pool = Executors.newFixedThreadPool(2)) {
        var a = pool.submit(bike::take);
        var b = pool.submit(bike::take);
        return (a.get(3, TimeUnit.SECONDS) ? 1 : 0)
                + (b.get(3, TimeUnit.SECONDS) ? 1 : 0);
    }
}
```

틀린 코드는 늘 2명이 성공하고, 고친 코드는 1명이에요. 고친 코드에는 확인과 바꾸기 사이가 없어서 시험이 끼어들 틈 자체가 사라졌어요. `get`에 한도를 두어, 시험이 잘못되면 멈춰 있지 않고 실패해요.

**순서를 맞추려고 `sleep`을 쓰지 않아요.** "10ms면 읽었겠지"는 컴퓨터가 바쁘면 틀려요.

![[cc-34-3_잠깐_쉬기와_신호.svg]]

더 나쁜 것은 **빗나간 시험도 초록색**이라는 점이에요. 틀린 코드를 못 잡고 지나간 48번이 "통과"로 기록돼요.

DB라면 두 연결을 열어 "A가 읽음 → B가 커밋 → A가 바꿈"처럼 순서대로 SQL을 보내요. [[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]]부터 본 사건표가 모두 이 방법이에요.

> [!warning] 스프링 테스트의 `@Transactional`은 동시성 시험에 맞지 않아요
> 테스트 메서드에 붙이면 끝에서 되돌려요. 그 안에서 만든 자료는 **커밋되지 않아** 다른 스레드나 다른 연결에는 안 보여요. 실제 포트로 HTTP를 부르는 테스트에서는 서버가 다른 스레드에서 커밋하므로 되돌려지지도 않아요. JPA에서는 flush를 안 하면 제약 위반이 안 드러난 채 통과하기도 해요. 동시성 시험은 **진짜로 커밋하고, 시험마다 표를 다시 채워요.**

> [!quote]- 코드와 실행 기록 원본: SleepOrLatch
> 틀린 방법이에요.
> ```java src=SleepOrLatch#sleep
> /** A가 읽고 10ms 쉬는 동안 B도 읽었겠지, 하고 믿는 시험. */
> static int sleeping() throws Exception {
>     var bike = new TenThousand.Bike(false);
>     bike.afterRead = () -> sleep(10);
>     try (var pool = Executors.newFixedThreadPool(2)) {
>         var a = pool.submit(bike::take);
>         sleep(5);                                    // A가 읽었겠지
>         var b = pool.submit(bike::take);
>         return (a.get() ? 1 : 0) + (b.get() ? 1 : 0);
>     }
> }
> ```
> ```text out=app/recovery-SleepOrLatch
> 한가한 컴퓨터: 틀린 코드를 잡아낸 비율. sleep으로 300/300, 신호로 300/300
> 바쁜 컴퓨터: 틀린 코드를 잡아낸 비율. sleep으로 252/300, 신호로 300/300
> ```

### 틀린 코드를 넣어 보고, 떨어져야 시험이에요

#### 실행 직전: 시험 네 개에 두 코드를 넣어요

고친 코드만 넣으면 네 시험이 모두 초록색이에요. 고치기 전의 코드를 그대로 넣어 봐요.

#### 실행 직후: 틀린 코드를 잡은 시험은 하나예요

![[cc-34-5_시험을_시험해요.svg]]

순서까지 정해 놓고 **마지막 상태만** 본 시험을 보세요. 자전거는 "대여 중"이 맞아요. 틀린 것은 성공했다고 답한 사람의 수인데, 그것을 보지 않았어요. [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03|3장]]에서 본 "최종 값은 맞는데 답이 틀린" 경우예요.

**코드: 네 가지 시험**

```java src=WhichTestCatches#checks
checks.put("한 명씩 차례로", safe -> {
    var bike = new TenThousand.Bike(safe);
    return bike.take() && !bike.take();
});
checks.put("둘을 동시에 100번", safe -> TenThousand.luck(safe, 100) == 0);
checks.put("순서를 정하고 마지막 상태만 봄", safe -> {
    var bike = race(safe).bike();
    return !bike.free.get();                     // 자전거가 나갔나?
});
checks.put("순서를 정하고 성공한 사람을 셈", safe -> race(safe).winners() == 1);
```

시험을 쓰는 순서는 이래요. 고치기 전의 코드로 **빨간색을 먼저 보고**, 고친 다음 초록색을 봐요. 그리고 그 틀린 버전을 시험 폴더에 남겨 둬요. 누가 시험을 고쳐서 못 잡게 되면 바로 드러나요.

| 확인할 것 | 예 |
|---|---|
| 부른 사람이 받은 답 | 성공 1명, 나머지는 `BIKE_UNAVAILABLE` |
| 저장된 상태 | 대여 중 · 8 |
| 남은 기록 | 승인 1건, 이벤트 1건 |
| 하지 않은 일 | 결제가 두 번 불리지 않음 |

> [!quote]- 실행 기록 원본: WhichTestCatches
> ```text out=app/recovery-WhichTestCatches
> 한 명씩 차례로: 고친 코드 통과, 틀린 코드 통과
> 둘을 동시에 100번: 고친 코드 통과, 틀린 코드 통과
> 순서를 정하고 마지막 상태만 봄: 고친 코드 통과, 틀린 코드 통과
> 순서를 정하고 성공한 사람을 셈: 고친 코드 통과, 틀린 코드 실패
> ```

### 순서가 많으면, 작은 모형으로 모두 가 봐요

나쁜 순서를 사람이 하나씩 떠올리면 놓치는 것이 있어요. 코드를 "한 번에 끝나는 일" 몇 개로 줄여서, 컴퓨터가 **갈 수 있는 모든 순서**를 따라가게 해요.

![[cc-34-4_모든_갈래를_가_봐요.svg]]

[[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29|29장]]의 보상 소비자를 모형으로 만들었어요. 소비자 둘이 같은 소식을 받을 수 있고, 어느 자리에서든 모두 두 번까지 꺼져요.

**코드: 세상의 상태와 할 일**

```kotlin src=EveryOrder#world
/** 지금의 상태. 이 값이 같으면 앞으로 일어날 수 있는 일도 같아요. */
data class World(
    val received: Boolean = false,   // DB: 수신 기록
    val paid: Int = 0,               // DB: 지급한 횟수
    val read: Boolean = false,       // Kafka: 여기까지 읽음
    val a: Int = 0, val b: Int = 0,  // 두 소비자가 몇 번째 줄까지 했나
    val crashes: Int = 0,
)

/** 소비자가 하는 일의 차례. 줄 하나가 한 번에 끝나는 일이에요. */
typealias Line = (World) -> World?   // null이면 "할 것이 없어 끝"
```

#### 실행 직전: 네 가지 방법을 모형에 넣어요

"마지막에 지급이 정확히 한 번인가?"만 물어요. DB도 스레드도 없어서 순식간에 끝나요.

#### 실행 직후: 틀린 길을 가장 짧은 것부터 찾아 줘요

| 방법 | 가 본 상태 | 찾은 틀린 길 |
|---|---|---|
| 받음을 적고, 따로 지급 | 45가지 | 받음만 적고 꺼짐. 다시 와도 "이미 받음"이라 0번 |
| 확인하고 지급한 뒤, 받음을 적음 | 71가지 | 둘 다 확인하고 둘 다 지급. 2번 |
| 읽은 위치부터 적음 | 13가지 | 적고 꺼짐. 다시 안 와서 0번 |
| 받음과 지급을 한 트랜잭션에 | 47가지 | 없음 |

"없음"은 **이 모형 안에서** 없다는 뜻이에요. 모형에 넣지 않은 일, 예를 들어 DB가 옛 백업으로 되돌아가는 일은 확인하지 않았어요. 모형과 실제 코드가 같은지도 따로 봐야 해요. 큰 설계에서는 TLA+ 같은 전용 언어로 같은 일을 해요. 이 책에서는 실행하지 않았어요.

> [!quote]- 코드와 실행 기록 원본: EveryOrder
> 가까운 상태부터 모두 가 보고, 틀린 끝을 만나면 거기까지의 길을 돌려줘요.
> ```kotlin src=EveryOrder#search
> /** 갈 수 있는 모든 상태를 가까운 것부터 다 가 봐요. 틀린 끝을 만나면 길을 돌려줘요. */
> fun search(lines: List<Pair<String, Line>>, crashes: Int = 2): Found {
>     val path = linkedMapOf(World() to listOf<String>())
>     val todo = ArrayDeque(path.keys)
>     while (todo.isNotEmpty()) {
>         val now = todo.removeFirst()
>         val next = moves(now, lines, crashes)
>         if (now.paid > 1) return Found(path.size, path[now])         // 두 번 줌
>         if (next.isEmpty() && now.paid != 1) return Found(path.size, path[now])
>         for ((name, world) in next)
>             if (world !in path) {
>                 path[world] = path[now]!! + name; todo += world
>             }
>     }
>     return Found(path.size, null)                                    // 반례 없음
> }
> ```
> ```text out=app/recovery-EveryOrderKt
> 받음을 적고, 따로 지급: 상태 45가지, 반례 A 받아 옴 → A 받음 적기 → A 꺼짐 → A 받아 옴 → A 이미 받음
> 확인하고 지급한 뒤, 받음을 적음: 상태 71가지, 반례 A 받아 옴 → A 확인 → A 지급 → B 받아 옴 → B 확인 → B 지급
> 위치부터 적음: 상태 13가지, 반례 A 받아 옴 → A 위치 적기 → A 꺼짐
> 받음과 지급을 한 트랜잭션에: 상태 47가지, 반례 없음
> ```

### 입력이 많으면, 지켜야 할 성질을 적고 무작위로 넣어요

예를 하나씩 적는 대신 **어떤 입력에도 참이어야 하는 문장**을 적어요. 이것을 **속성 기반 시험**(property-based testing)이라고 해요. [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30|30장]]의 지갑이라면 "순서가 뒤집히고 두 번 와도, 다 오면 합은 같다"예요.

**코드: 성질, 무작위 입력, 줄이기**

```kotlin src=ManyInputs#property
/** 지켜야 할 성질: 1번부터 n번까지 다 왔으면, 순서와 중복이 어떻든 합은 같아요. */
fun holds(wallet: (List<Int>) -> Int, deliveries: List<Int>): Boolean =
    wallet(deliveries) == (1..(deliveries.maxOrNull() ?: 0)).sumOf(::pointsOf)

/** 무작위 입력: 번호를 섞고, 몇 개는 한 번 더 넣어요. */
fun random(r: Random): List<Int> {
    val all = (1..r.nextInt(1, 9)).toList()
    return (all + all.filter { r.nextBoolean() }).shuffled(r)
}

/** 배달이나 번호를 하나 없애도 틀리면, 그쪽이 더 작은 반례예요. */
fun shrink(wallet: (List<Int>) -> Int, bad: List<Int>): List<Int> {
    val oneLess = bad.indices.map { i -> bad.filterIndexed { j, _ -> j != i } }
    val noNumber = bad.distinct().map { gone ->
        bad.filter { it != gone }.map { if (it > gone) it - 1 else it }
    }
    val next = (oneLess + noNumber)
        .firstOrNull { complete(it) && !holds(wallet, it) }
    return if (next == null) bad else shrink(wallet, next)
}
```

이어지는 번호만 더하는 지갑은 무작위 10,000가지를 모두 통과했어요. 더 새 번호만 남기는 지갑은 첫 입력에서 바로 실패했어요.

![[cc-34-6_가장_작은_반례.svg]]

찾은 그대로는 왜 틀렸는지 보기 어려워요. 틀림이 유지되는 동안 하나씩 덜어 내는 **줄이기**(shrinking)를 하면 "2번이 먼저 오면 1번을 버린다"가 바로 보여요. 무작위의 씨앗(seed)을 적어 두면 같은 실패를 다시 만들 수 있어요.

실무에서는 자바의 jqwik, 코틀린의 Kotest가 이 일을 해 줘요. 여기서는 원리를 보려고 손으로 만들었고, 두 도구는 실행하지 않았어요.

> [!quote]- 코드와 실행 기록 원본: ManyInputs
> 시험한 두 지갑이에요.
> ```kotlin src=ManyInputs#wallets
> /** 이어지는 번호만 더하는 지갑과, 더 새 번호만 남기는 틀린 지갑. */
> fun careful(deliveries: List<Int>): Int {
>     var have = 0; var sum = 0; val waiting = mutableSetOf<Int>()
>     for (v in deliveries) {
>         if (onDelta(have, v) == Move.IGNORE) continue
>         waiting += v
>         while (waiting.remove(have + 1)) { have++; sum += pointsOf(have) }
>     }
>     return sum
> }
> 
> fun latestOnly(deliveries: List<Int>): Int {
>     var have = 0; var sum = 0
>     for (v in deliveries) if (onSnapshot(have, v) == Move.APPLY) {
>         have = v; sum += pointsOf(v)
>     }
>     return sum
> }
> ```
> ```text out=app/recovery-ManyInputsKt
> 이어지는 번호만 더하기: 무작위 10,000가지 모두 통과
> 더 새 번호만 남기기: 1번째 입력에서 실패. 처음 찾은 것 [7, 5, 1, 4, 3, 4, 3, 1, 2, 6, 5, 7], 줄인 것 [2, 1]
> ```

### 시험마다 답할 수 있는 질문이 달라요

![[cc-34-7_시험마다_보는_곳.svg]]

| 시험 | 답하는 질문 | 못 하는 것 |
|---|---|---|
| 순서를 정한 시험 | 이 나쁜 순서에서 코드가 버티나? | 떠올리지 못한 순서 |
| 모형으로 모두 나열 | 이 설계에 틀린 길이 있나? | 모형에 안 넣은 일, 실제 코드의 실수 |
| 속성 기반 시험 | 이상한 입력에도 성질이 지켜지나? | 스레드가 겹치는 순서는 따로 만들어야 해요 |
| jcstress | 이 컴퓨터에서 이런 메모리 결과가 **보이나?** | 안 보인 것이 불가능하다는 증명, DB와 네트워크 |
| 실제 DB의 두 연결 | 이 버전, 이 격리 수준에서 누가 기다리고 실패하나? | 다른 DB, 다른 설정 |
| 장애 주입 | 꺼지고 끊겨도 기록으로 이어지나? | 넣지 않은 고장 |
| 부하 시험 | 얼마나 빠르고 어디서 막히나? | 맞는지. 틀린 코드가 더 빠를 수도 있어요 |

jcstress는 [[CC-2부_Java_메모리_모델과_동기화#^cc-04|4장]]처럼 `volatile` 하나, 필드 두 개의 순서를 볼 때 써요. 대여 승인처럼 DB를 지나는 코드에는 두 연결을 쓰는 시험이 맞아요.

**장애 주입**은 고장을 일부러 내는 시험이에요. 이 책에서 쓴 방법과 도구를 모으면 이래요.

| 넣은 고장 | 이 책의 방법 | 흔히 쓰는 도구 |
|---|---|---|
| 프로세스가 꺼짐 | `Runtime.halt`, 강제 종료 신호 | 컨테이너 끄기 |
| 멈췄다 깨어남 | 멈춤 신호와 계속 신호 | 컨테이너 일시 정지 |
| 답이나 명령이 사라짐 | 중간에서 끊는 대리 서버, 가짜 장치 | Toxiproxy(실행 안 함) |
| 이벤트 중복과 뒤바뀜 | 같은 소식을 다시 넣기 | 같음 |

### 무엇을 고를까요

| 보호 카드 | 순서를 정한 시험 | 모형 나열 | 반복, 부하 시험 |
|---|---|---|---|
| 무엇을 지키나 | 아는 사고가 다시 안 생김 | 설계에 틀린 길이 없음 | 예상 못 한 문제를 우연히 만남 |
| 어디까지 지키나 | 정한 순서 하나 | 모형에 넣은 일 전부 | 돌린 만큼 |
| 언제 결정되나 | 코드를 올릴 때마다 | 설계할 때 | 배포 전, 밤마다 |
| 지면 어떻게 하나 | 배포를 막아요 | 설계를 고쳐요 | 순서를 알아내 정한 시험으로 옮겨요 |
| 남는 위험 | 모르는 순서 | 모형과 코드의 차이 | 통과가 증명이 아님 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 방금 겪은 사고를 고침 | 그 순서를 정한 시험을 **먼저** 써서 빨간색을 보기 |
| 단계가 여럿이고 어디서든 꺼질 수 있음 | 모형 나열로 설계를 보고, 꺼지는 자리마다 장애 주입 |
| 순서와 중복이 입력으로 들어옴 | 판정을 순수 함수로 빼고 속성 기반 시험 |
| 직접 락이나 `volatile`을 다룸 | jcstress. 되도록 검증된 라이브러리로 바꾸기 |
| DB의 유일 키 하나로 막음 | 두 연결로 겹쳐 넣는 시험 하나면 충분해요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 모형에서 "꺼지는 일"을 빼면 어떤 틀린 방법이 통과하는지 예측하고, 통과한 시험 결과를 어떻게 보고할지 적어 보세요. [[CC_연습문제#^ex-34|연습문제 34]] · [[CC_연습문제_해설#^sol-34|해설 34]]

**면접 질문**: "동시성 문제를 어떻게 테스트하나요?" [[CC_면접_질문#^iv-34|면접 질문 34]]

- 꼬리 질문: 스레드 100개로 돌려서 통과하면 충분한가요?
- 꼬리 질문: 테스트에서 `Thread.sleep`으로 순서를 맞추면 안 되나요?

**핵심 세 문장**

1. 많이 돌려 통과한 것은 드물다는 뜻이지, 없다는 뜻이 아니에요.
2. 나쁜 순서를 정해 두고, 틀린 코드가 떨어지는 것을 확인한 시험만 믿어요.
3. 시험마다 답하는 질문이 달라서, 무엇을 확인하지 못했는지도 함께 적어요.

**다음 장으로 넘어갈 기준**: "이 테스트는 어떤 코드를 넣으면 실패하나요?"라는 질문에 답할 수 있으면 돼요. 맞는 코드라는 것을 확인했으니, 이제 사람이 몰리면 어디가 먼저 막히는지 봐요.

### 출처

- 테스트 트랜잭션이 되돌려지는 것, 다른 스레드, flush를 안 한 거짓 통과: [Spring Framework 7.0, Transaction Management in tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html), 실제 포트에서는 되돌려지지 않음: [Spring Boot, Testing Spring Boot Applications](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html)
- 만남의 자리: [Java 21, CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html), 메모리 결과 시험: [OpenJDK jcstress](https://github.com/openjdk/jcstress)
- 성질, 시도 횟수, 줄이기: [jqwik User Guide](https://jqwik.net/docs/current/user-guide), 끊김을 넣는 대리 서버: [Toxiproxy](https://github.com/Shopify/toxiproxy)
- 0번 실패와 3/n: [Rule of three](https://en.wikipedia.org/wiki/Rule_of_three_%28statistics%29). 정확한 식 `1 − 0.05^(1/n)`으로도 계산해 확인했어요
- 직접 실행(단일 JVM): `TenThousand`, `SleepOrLatch`, `WhichTestCatches` / 순서 모형: `EveryOrder` / 순수 함수: `ManyInputs`

---

## 35장. 사용자 동시 요청이 많아지면 어디서 먼저 막힐까? ^cc-35

### 먼저 답부터

**한 번에 할 수 있는 양이 가장 적은 자리에서 막혀요. 그 양을 넘는 순간 줄이 끝없이 길어지니, 평균이 아니라 줄의 길이와 가장 느린 손님을 봐요.**

![[cc-35-1_250건의_벽.svg]]

- 하는 양의 끝에 닿기 전까지는 **아무 징조가 없어요.**
- 평균은 느린 손님을 숨겨요. **p95, p99**를 봐요.
- 빠르기를 재기 전에 **결과가 맞는지** 먼저 확인해요.

### 어떤 일이 있었나요

> 벚꽃 축제 날, 한 시간 동안 대여가 됐다 안 됐다 했어요. 서버 CPU는 30%였고 평균 응답은 0.2초였어요. "숫자는 멀쩡한데요?" 서버를 두 배로 늘렸더니 더 느려졌어요.

이 장을 마치면 요청이 지나는 길의 어느 자리에서 기다리는지 숫자로 찾고, 고치기 전과 후를 공정하게 견줄 수 있어요.

### 하는 양을 넘으면 줄이 계속 길어져요

연결이 5개이고 한 건에 20ms가 걸리면, 1초에 **5 ÷ 0.02 = 250건**이 끝이에요. 1초에 300건이 오면 남는 50건이 매초 줄 뒤에 쌓여요.

| 1초에 온 요청 | 연결 | 절반이 끝난 시간(p50) | 100명 가운데 99명(p99) | 가장 길었던 줄 |
|---|---|---|---|---|
| 100건 | 5개 | 21ms | 22ms | 0명 |
| 240건 | 5개 | 21ms | 23ms | 1명 |
| 240건, 들쭉날쭉 | 5개 | 39ms | 106ms | 21명 |
| 300건 | 5개 | 617ms | 1,223ms | 292명 |
| 300건 | 10개 | 21ms | 21ms | 0명 |

5초 동안의 결과예요. 300건은 더 오래 돌리면 더 느려져요. **"300건일 때 p99는 1,223ms"는 뜻이 없는 숫자**이고, "감당하지 못한다"가 맞는 답이에요.

똑같은 240건도 들쭉날쭉 오면 줄이 생겨요. 진짜 손님은 고르게 오지 않으니, 끝까지 쓰지 말고 여유를 남겨요.

**필요한 연결 수**는 "1초에 오는 수 × 한 건에 쥐고 있는 시간"으로 어림해요. 200건 × 0.02초면 늘 4개가 일하고 있어요. 이 관계를 **리틀의 법칙**이라고 해요. 쥐는 시간을 20ms에서 10ms로 줄이면 연결을 두 배로 늘린 것과 같아요.

> [!quote]- 실행 기록 원본: WhereStuck
> ```text out=app/recovery-WhereStuck
> 1초에 100건, 연결 5개: p50 21ms, p99 22ms, 연결을 기다린 줄 최대 0, 2초 기다리다 실패 0건
> 1초에 240건, 연결 5개: p50 21ms, p99 23ms, 연결을 기다린 줄 최대 1, 2초 기다리다 실패 0건
> 1초에 240건(들쭉날쭉), 연결 5개: p50 39ms, p99 106ms, 연결을 기다린 줄 최대 21, 2초 기다리다 실패 0건
> 1초에 300건, 연결 5개: p50 617ms, p99 1223ms, 연결을 기다린 줄 최대 292, 2초 기다리다 실패 0건
> 1초에 300건, 연결 10개: p50 21ms, p99 21ms, 연결을 기다린 줄 최대 0, 2초 기다리다 실패 0건
> ```

### 평균은 가장 화난 손님을 숨겨요

![[cc-35-2_평균에_숨은_한_명.svg]]

**p99**는 빠른 순으로 줄을 세웠을 때 100명 가운데 99명이 이 시간 안에 끝났다는 뜻이에요.

**코드: 백분위 구하기**

```java src=Times#percentile
/** p%가 이 시간 안에 끝났어요. 작은 순으로 줄 세워 그 자리의 값을 골라요. */
double ms(double p) {
    var sorted = all.stream().sorted().toList();
    int rank = (int) Math.ceil(p / 100 * sorted.size());
    return sorted.get(Math.max(rank, 1) - 1) / 1e6;
}
```

| 조심할 것 | 왜 |
|---|---|
| 백분위끼리 평균 내지 않기 | 서버 두 대의 p99를 더해 반으로 나눈 값은 아무 뜻이 없어요. 원래 값을 모아 다시 구해요 |
| 표본 수를 함께 적기 | 10건의 p99는 그냥 최댓값이에요 |
| 화면 단위로 생각하기 | 100번에 1번 느린 호출 10개를 부르는 화면은 100번에 약 9.6번 느려요 |
| 실패와 시간 초과도 세기 | 빨리 실패한 요청을 넣으면 숫자가 좋아 보여요. 따로 적어요 |

### 답을 받고 다음을 보내는 시험은 멈춤을 못 봐요

서버가 1초 멈췄어요. 같은 서버를 두 가지 방법으로 쟀어요.

![[cc-35-3_시험이_못_본_멈춤.svg]]

#### 실행 직전: 손님 한 명이 이어서 누르는 시험과, 10ms마다 새 손님이 오는 시험

앞 시험은 답이 와야 다음을 보내요. 서버가 멈추면 **시험도 같이 멈춰요.**

#### 실행 직후: p99가 5ms와 1,002ms로 갈렸어요

| 시험 | p50 | p95 | p99 | 0.1초 넘게 걸린 요청 |
|---|---|---|---|---|
| 답을 받고 다음을 보냄 | 5ms | 5ms | 5ms | 400건 가운데 1건 |
| 정해진 때마다 보냄 | 36ms | 900ms | 1,002ms | 400건 가운데 185건 |

진짜 손님은 서버가 멈췄다고 안 오지 않아요. 그래서 부하 시험 도구는 **정해진 속도로 보내는** 방식으로 맞추고, 시간은 "보내려던 때"부터 재요. 이 실수에는 **조율된 누락**(coordinated omission)이라는 이름이 있어요.

> [!quote]- 코드와 실행 기록 원본: HiddenStall
> 답을 받고 다음을 보내는 시험이에요.
> ```java src=HiddenStall#closed
> var closed = new Times();
> var server = new Server();
> for (int i = 0; i < 400; i++) {                  // 손님 한 명이 이어서
>     long start = System.nanoTime();
>     server.serve();
>     closed.add(System.nanoTime() - start);
> }
> ```
> 정해진 때마다 보내는 시험이에요.
> ```java src=HiddenStall#open
> var open = new Times();
> var other = new Server();
> try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
>     long begin = System.nanoTime();
>     for (int i = 0; i < 400; i++) {              // 10ms마다 새 손님
>         long due = begin + i * 10_000_000L;
>         TimeUnit.NANOSECONDS.sleep(due - System.nanoTime());
>         pool.submit(() -> {
>             other.serve();
>             open.add(System.nanoTime() - due);   // 오려던 때부터
>             return null;
>         });
>     }
> }
> ```
> ```text out=app/recovery-HiddenStall
> 답을 받고 다음을 보냄: 평균 8, p50 5, p95 5, p99 5, 최대 1002ms, 100ms 넘은 것 1/400건
> 정해진 때마다 보냄: 평균 265, p50 36, p95 900, p99 1002, 최대 1066ms, 100ms 넘은 것 185/400건
> ```

### 한 대에 몰리면 연결을 늘려도 소용없어요

축제 날에 CPU는 한가했는데 느렸던 까닭이에요. 모두가 같은 행을 바꾸려고 **한 줄로** 섰어요.

![[cc-35-4_한_줄은_늘려도_한_줄.svg]]

한 건이 행을 5ms 잠그면, 서버가 몇 대든 1초에 200건을 넘을 수 없어요. 연결을 20개로 늘리면 19개가 **연결을 쥔 채** 기다려서, 상관없는 다른 요청까지 연결을 못 얻어요.

| 줄을 없애는 방법 | 예 |
|---|---|
| 잠그는 시간을 줄이기 | 외부 호출, 계산, 조회를 잠그기 전으로 옮겨요 |
| 안 될 사람은 줄 서기 전에 돌려보내기 | 이미 "대여 중"이면 읽기만 하고 바로 답해요. **판정은 여전히 바꾸는 문장**이 해요 |
| 자리를 나누기 | 쿠폰 1만 장을 칸 10개로 나눠요. 한 칸이 비면 다른 칸을 봐야 하고, 남은 수를 세기가 어려워져요 |
| 기다릴 한도 정하기 | 3초를 넘으면 포기하고 다시 하라고 해요 |

자전거처럼 **딱 하나뿐인 것**은 나눌 수 없어요. 한 명만 성공하는 것이 맞는 결과이니, 나머지 99명에게 빨리 "늦었어요"라고 답하는 것이 할 수 있는 최선이에요.

> [!quote]- 코드와 실행 기록 원본: HotRow
> ```java src=HotRow#hold
> for (int i; (i = next.getAndIncrement()) < JOBS; ) {
>     String bike = same ? "B17" : "N" + i;
>     TwoPhase.run(c, "UPDATE bike SET version_no = version_no + 1 "
>             + "WHERE tenant_id = 'A' AND bike_id = '" + bike + "'");
>     TwoPhase.run(c, nap);                // 잠근 채 5ms
>     c.commit();                          // 여기서 다음 차례
> }
> ```
> ```text out=app/recovery-HotRow
> [MySQL 8.4]
>   모두 B17 한 대, 연결 5개: 1초에 157건
>   모두 B17 한 대, 연결 20개: 1초에 160건
>   저마다 다른 자전거, 연결 5개: 1초에 724건
>   저마다 다른 자전거, 연결 20개: 1초에 2147건
> [PostgreSQL 17]
>   모두 B17 한 대, 연결 5개: 1초에 162건
>   모두 B17 한 대, 연결 20개: 1초에 162건
>   저마다 다른 자전거, 연결 5개: 1초에 777건
>   저마다 다른 자전거, 연결 20개: 1초에 2393건
> ```

### 멈춤이 끝나도, 다시 보내기가 계속 막을 수 있어요

1초에 250건을 하는 서버에 200명이 와요. 평소에는 여유가 있어요. 서버가 딱 1초 멈춘 뒤 어떻게 되는지 봐요. 손님은 0.3초를 기다려요.

![[cc-35-5_멈춤은_끝났는데.svg]]

세 번까지 바로 다시 보내면 1초에 최대 600건이 와요. 서버는 250건을 열심히 하지만, 차례가 왔을 때 손님은 이미 떠났어요. **아무도 받지 않을 일만 하느라** 멈춤이 끝나고 9초가 지나도 성공이 0%예요.

떠난 손님의 일만 건너뛰게 했더니 9초 뒤에도 24%였어요. 5ms 남은 손님의 일을 20ms 걸려 하면 또 늦기 때문이에요. **남은 시간 안에 끝낼 수 없는 일을 시작하지 않자** 2초 만에 100%로 돌아왔어요. 다시 보내기를 열에 하나까지로 묶어도 9초 뒤에는 모두 성공했어요.

**코드: 받을 사람이 있는 일만 하기**

```java src=RetryStorm#work
Task t = line.take();
long left = t.leaves() - System.nanoTime();  // 손님이 기다려 줄 시간
if (need > 0 && left < need) continue;       // 해도 못 받아요
Thread.sleep(20);                            // 한 건에 20ms
t.answer().complete(true);
```

방아쇠가 사라져도 계속 나쁜 상태에 머무는 이런 고장을 **준안정 고장**(metastable failure)이라고 해요. 여러 회사의 사고를 모아 본 연구에서도 절반이 넘는 사고를 재시도가 이어 갔어요. 이미 이렇게 됐다면 서버를 다시 켜는 것보다 **들어오는 요청을 줄이는 것**이 먼저예요. 재시도를 어느 층이 맡을지는 [[CC-6부_API와_한_번의_업무_효과#^cc-23|23장]]에서 정했어요.

> [!quote]- 실행 기록 원본: RetryStorm
> 사람과 서버를 흉내 낸 단일 JVM 모형이에요. DB와 네트워크는 없어요.
> ```text out=app/recovery-RetryStorm
> 다시 안 보냄: 보낸 횟수 2,400(손님 2,400명). 제때 답을 받은 손님은 멈추기 전 100%, 다시 움직인 2초 뒤 0%, 9초 뒤 100%
> 세 번까지 바로 다시: 보낸 횟수 6,398(손님 2,400명). 제때 답을 받은 손님은 멈추기 전 100%, 다시 움직인 2초 뒤 0%, 9초 뒤 0%
> 세 번까지, 떠난 손님은 건너뜀: 보낸 횟수 6,398(손님 2,400명). 제때 답을 받은 손님은 멈추기 전 100%, 다시 움직인 2초 뒤 0%, 9초 뒤 24%
> 세 번까지, 제때 못 끝낼 일은 건너뜀: 보낸 횟수 2,738(손님 2,400명). 제때 답을 받은 손님은 멈추기 전 100%, 다시 움직인 2초 뒤 100%, 9초 뒤 100%
> 다시 보내기는 열에 하나까지: 보낸 횟수 2,605(손님 2,400명). 제때 답을 받은 손님은 멈추기 전 100%, 다시 움직인 2초 뒤 0%, 9초 뒤 100%
> ```

### 빠르기를 견주기 전에, 무엇을 100건 보냈는지 봐요

![[cc-35-6_백_건의_세_가지_뜻.svg]]

세 부하 모두 "100건"인데 하는 일이 전혀 달라요. 그래서 처리량을 **요청 수와 승인 수로 따로** 적어요.

#### 실행 직전: 승인 방법 셋을 같은 조건에서 견줘요

조건부 UPDATE, `@Version`, 먼저 잠그기를 실제 서버 프로세스로 띄우고 100건을 한꺼번에 보내요. 몸풀기를 세 번 하고, 표를 다시 채우며 다섯 번 재요. 연결은 서버마다 10개예요. 시간을 보기 전에 **승인 수, 자전거의 번호, 승인 ID**가 맞는지 확인하고, 하나라도 틀리면 시험을 멈춰요.

#### 실행 직후: 결과는 모두 맞았고, 빠르기는 조금 달랐어요

저마다 다른 자전거를 빌린 100건의 p95예요. 괄호는 다섯 번 가운데 가장 작은 값과 큰 값이에요.

| 승인 방법 | MySQL, 서버 1대 | PostgreSQL, 서버 1대 |
|---|---|---|
| 조건부 UPDATE | 185ms (154에서 190) | 115ms (87에서 126) |
| `@Version` | 249ms (232에서 259) | 159ms (135에서 170) |
| 먼저 잠금 | 259ms (241에서 290) | 186ms (166에서 201) |

**이 표로 말할 수 있는 것**은 "이 컴퓨터에서, 100건이 한꺼번에 올 때, 조건부 UPDATE가 더 빨랐다"예요. 먼저 읽지 않아 DB에 한 번 덜 다녀오기 때문으로 보여요. MySQL의 `@Version`과 먼저 잠금은 다섯 번의 범위가 겹쳐서, 어느 쪽이 빠르다고 말하지 않아요. MySQL과 PostgreSQL을 견주는 표도 아니에요. 설정을 맞추지 않았어요.

**서버를 두 대로 늘리면 더 느려졌어요.** 조건부 UPDATE의 p95가 MySQL에서 185ms에서 213ms가 됐어요. 서버 두 대와 DB와 시험 프로그램이 모두 **한 컴퓨터의 코어 4개**를 나눠 썼기 때문이에요. 이 실험은 "서버를 늘려도 승인이 하나"라는 것만 보여 주고, 실제로 서버를 늘렸을 때의 빠르기는 말해 주지 않아요.

| 견주기 전에 똑같이 맞출 것 | 함께 적을 것 |
|---|---|
| 자료의 양, 인덱스, 격리 수준 | 요청 수, 고유한 승인 수, 다시 보낸 횟수 |
| 서버 수, 연결 수, CPU와 메모리 | p50, p95, p99, 최댓값, 표본 수 |
| 몸풀기와 재는 시간, 보내는 속도 | 회차마다의 흔들림 |
| 결과가 맞는지 보는 조건 | 실패와 거절, 시간 초과의 수 |

> [!quote]- 코드와 실행 기록 원본: ThreeLoads
> ```java src=ThreeLoads#loads
> LOADS.put("한 대에 100명", i -> new Shot("P" + i, "k" + i, "B17"));
> LOADS.put("같은 요청 100번", i -> new Shot("P1", "k1", "B17"));
> LOADS.put("저마다 다른 자전거", i -> new Shot("P" + i, "k" + i, "N" + i));
> ```
> 회차마다 "승인이 하나 있는 자전거만 대여 중 · 8인가"를 확인해요. 어긋난 자전거가 한 대라도 있으면 멈춰요.
> ```java src=ThreeLoads#right
> /** 빠르기를 보기 전에 결과부터 맞는지 봐요. */
> static void check(Db db, String load) {
>     String wrong = """
>             SELECT COUNT(*) FROM bike b WHERE b.tenant_id = 'A' AND
>               (SELECT COUNT(*) FROM approval a
>                WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id)
>               <> CASE WHEN b.bike_state = 'HELD' AND b.version_no = 8
>                       THEN 1 ELSE 0 END
>             """;
>     must(db.jdbc.sql(wrong).query(Integer.class).single() == 0, load);
> }
> ```
> ```text out=app/recovery-ThreeLoads
> [MySQL 8.4]
>   조건부 UPDATE, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 165, p95 243(회차별 191~262), p99 262, 최대 273ms, 표본 500개. 1초에 요청 407건, 승인 4건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 79, p95 115(회차별 92~129), p99 129, 최대 148ms, 표본 500개. 1초에 요청 849건, 승인 8건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 119, p95 185(회차별 154~190), p99 193, 최대 196ms, 표본 500개. 1초에 요청 543건, 승인 543건
>   조건부 UPDATE, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 196, p95 300(회차별 262~324), p99 324, 최대 337ms, 표본 500개. 1초에 요청 316건, 승인 3건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 97, p95 150(회차별 109~157), p99 162, 최대 167ms, 표본 500개. 1초에 요청 672건, 승인 7건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 129, p95 213(회차별 173~222), p99 223, 최대 232ms, 표본 500개. 1초에 요청 473건, 승인 473건
>   @Version, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 189, p95 268(회차별 228~281), p99 282, 최대 288ms, 표본 500개. 1초에 요청 381건, 승인 4건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 81, p95 120(회차별 92~134), p99 134, 최대 142ms, 표본 500개. 1초에 요청 890건, 승인 9건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 166, p95 249(회차별 232~259), p99 260, 최대 268ms, 표본 500개. 1초에 요청 396건, 승인 396건
>   @Version, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 220, p95 310(회차별 267~333), p99 333, 최대 346ms, 표본 500개. 1초에 요청 323건, 승인 3건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 104, p95 172(회차별 120~182), p99 184, 최대 200ms, 표본 500개. 1초에 요청 621건, 승인 6건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 170, p95 270(회차별 235~286), p99 291, 최대 302ms, 표본 500개. 1초에 요청 364건, 승인 364건
>   먼저 잠금, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 177, p95 240(회차별 221~245), p99 249, 최대 251ms, 표본 500개. 1초에 요청 407건, 승인 4건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 75, p95 104(회차별 81~110), p99 110, 최대 111ms, 표본 500개. 1초에 요청 979건, 승인 10건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 162, p95 259(회차별 241~290), p99 290, 최대 294ms, 표본 500개. 1초에 요청 371건, 승인 371건
>   먼저 잠금, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 219, p95 305(회차별 275~330), p99 330, 최대 331ms, 표본 500개. 1초에 요청 328건, 승인 3건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 114, p95 152(회차별 132~167), p99 167, 최대 185ms, 표본 500개. 1초에 요청 612건, 승인 6건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 168, p95 270(회차별 242~286), p99 286, 최대 290ms, 표본 500개. 1초에 요청 362건, 승인 362건
> [PostgreSQL 17]
>   조건부 UPDATE, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 95, p95 143(회차별 122~154), p99 154, 최대 154ms, 표본 500개. 1초에 요청 686건, 승인 7건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 52, p95 77(회차별 66~85), p99 85, 최대 86ms, 표본 500개. 1초에 요청 1266건, 승인 13건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 71, p95 115(회차별 87~126), p99 126, 최대 133ms, 표본 500개. 1초에 요청 889건, 승인 889건
>   조건부 UPDATE, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 128, p95 178(회차별 160~185), p99 189, 최대 194ms, 표본 500개. 1초에 요청 551건, 승인 6건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 71, p95 104(회차별 89~112), p99 112, 최대 113ms, 표본 500개. 1초에 요청 936건, 승인 9건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 88, p95 130(회차별 125~132), p99 134, 최대 142ms, 표본 500개. 1초에 요청 705건, 승인 705건
>   @Version, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 107, p95 173(회차별 129~188), p99 188, 최대 200ms, 표본 500개. 1초에 요청 611건, 승인 6건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 58, p95 83(회차별 63~98), p99 98, 최대 104ms, 표본 500개. 1초에 요청 1195건, 승인 12건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 101, p95 159(회차별 135~170), p99 170, 최대 175ms, 표본 500개. 1초에 요청 624건, 승인 624건
>   @Version, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 155, p95 218(회차별 170~225), p99 225, 최대 231ms, 표본 500개. 1초에 요청 465건, 승인 5건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 79, p95 112(회차별 103~118), p99 118, 최대 124ms, 표본 500개. 1초에 요청 855건, 승인 9건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 137, p95 201(회차별 189~219), p99 219, 최대 227ms, 표본 500개. 1초에 요청 474건, 승인 474건
>   먼저 잠금, 서버 1대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 109, p95 155(회차별 130~177), p99 177, 최대 179ms, 표본 500개. 1초에 요청 649건, 승인 6건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 60, p95 79(회차별 71~81), p99 81, 최대 83ms, 표본 500개. 1초에 요청 1255건, 승인 13건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 113, p95 186(회차별 166~201), p99 205, 최대 220ms, 표본 500개. 1초에 요청 528건, 승인 528건
>   먼저 잠금, 서버 2대
>     한 대에 100명: 승인 1건씩, 답 {201=5, 409 BIKE_UNAVAILABLE=495}, 보낸 횟수 500
>       p50 144, p95 196(회차별 172~206), p99 206, 최대 216ms, 표본 500개. 1초에 요청 498건, 승인 5건
>     같은 요청 100번: 승인 1건씩, 답 {201=500}, 보낸 횟수 500
>       p50 88, p95 129(회차별 88~142), p99 142, 최대 144ms, 표본 500개. 1초에 요청 820건, 승인 8건
>     저마다 다른 자전거: 승인 100건씩, 답 {201=500}, 보낸 횟수 500
>       p50 140, p95 212(회차별 178~214), p99 218, 최대 225ms, 표본 500개. 1초에 요청 472건, 승인 472건
> ```

### 막힌 자리는 길을 따라가며 찾아요

![[cc-35-7_기다리는_자리.svg]]

느리다는 신고가 오면 앞에서부터 **"여기서 기다리는 사람이 있나?"를** 물어요. 기다리는 자리의 바로 다음이 막힌 곳이에요.

| 자리 | 볼 숫자 | 늘었다면 |
|---|---|---|
| 서버 | 쓰는 중인 요청 스레드, 큐 길이 | 뒤쪽 어딘가를 기다리고 있어요 |
| 연결 풀 | 연결을 기다리는 수, 연결을 쥔 시간 | 트랜잭션이 길거나 DB가 느려요 |
| 행 잠금 | 잠금을 기다리는 연결, 누가 막는지 | 오래 열린 트랜잭션, 한 대에 몰림 |
| 충돌과 재시도 | 409와 0행의 비율, 원래 요청 대비 보낸 횟수 | 몰렸거나 재시도가 부풀려요 |
| 편지함과 소비자 | **가장 오래된** 안 보낸 소식의 나이, 밀린 메시지 수(소비 지연) | 릴레이나 소비자가 멈췄어요 |
| 모르는 결과 | 가장 오래된 `SENT` 명령의 나이 | 장치나 확인 일꾼이 멈췄어요 |

![[cc-35-8_막은_쪽은_쉬고_있었어요.svg]]

**누가 막고 있는지는 DB에 물어보면 바로 나와요.** 실험에서는 A가 B17을 바꾸고 커밋하지 않은 채 두고, B가 기다리게 했어요.

**SQL: MySQL에서 막은 사람 찾기**

```java src=WhoBlocks#mysql
return db.jdbc.sql("""
        SELECT waiting_pid, blocking_pid, wait_age_secs, waiting_query,
               (SELECT command FROM information_schema.processlist
                WHERE id = blocking_pid) AS blocker_is
        FROM sys.innodb_lock_waits
        """)
```

| DB | 막은 연결이 하고 있는 일 |
|---|---|
| MySQL 8.4 | `Sleep` |
| PostgreSQL 17 | `idle in transaction` |

느린 쿼리 목록에는 기다리는 B만 나와서 엉뚱한 쿼리를 고치기 쉬워요. 범인은 트랜잭션을 열어 둔 채 외부 API를 기다리는 코드일 때가 많아요([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17|17장]]).

**오류가 하나도 없는 고장은 나이로 찾아요.** 건수는 바쁜 날에도 늘지만, 가장 오래된 것의 나이는 멈췄을 때만 늘어요.

> [!quote]- 코드와 실행 기록 원본: WhoBlocks, OldestWaiting
> PostgreSQL에서 막은 사람을 찾는 질의예요. 자주 부르면 DB에 부담을 줄 수 있다고 공식 문서가 적고 있어요.
> ```java src=WhoBlocks#postgres
> return db.jdbc.sql("""
>         SELECT w.pid, b.pid, now() - w.query_start AS waited, b.state
>         FROM pg_stat_activity w
>         JOIN pg_stat_activity b ON b.pid = ANY (pg_blocking_pids(w.pid))
>         WHERE w.wait_event_type = 'Lock'
>         """)
> ```
> ```text out=app/recovery-WhoBlocks
> [MySQL 8.4]
>   기다리는 연결 B, 막은 연결 A(지금 하는 일 Sleep), 2초째
> [PostgreSQL 17]
>   기다리는 연결 B, 막은 연결 A(지금 하는 일 idle in transaction)
> ```
> 끝나지 않은 일의 나이를 한 번에 묻는 질의예요.
> ```java src=OldestWaiting#oldest
> var rows = db.jdbc.sql("""
>         SELECT '안 보낸 소식' AS what, COUNT(*) AS n,
>                MIN(created_at) AS since FROM outbox WHERE sent_at IS NULL
>         UNION ALL
>         SELECT '결과 모르는 명령', COUNT(*), MIN(next_check_at)
>         FROM unlock_job WHERE job_state = 'SENT'
>         UNION ALL
>         SELECT '빈 번호를 기다림', COUNT(*), MIN(arrived_at)
>         FROM wallet_change WHERE applied = 0
>         """)
> ```
> ```text out=app/recovery-OldestWaiting
> [MySQL 8.4]
>   안 보낸 소식: 2건, 가장 오래된 것 26분 전부터
>   결과 모르는 명령: 1건, 가장 오래된 것 3분 전부터
>   빈 번호를 기다림: 0건
> [PostgreSQL 17]
>   안 보낸 소식: 2건, 가장 오래된 것 26분 전부터
>   결과 모르는 명령: 1건, 가장 오래된 것 3분 전부터
>   빈 번호를 기다림: 0건
> ```

### 알림(경보)은 손님이 겪는 일에 걸어요

CPU 80%에 알림을 걸면 멀쩡한 날에도 깨요. 사람을 깨우는 알림은 **지금 해야 할 일이 있을 때만** 울려야 해요.

| 알림 | 예로 든 기준 | 받은 사람이 할 일 |
|---|---|---|
| 손님이 느림 | 대여의 p99가 5분 동안 1초를 넘음 | 앞의 표를 따라 막힌 자리를 찾아요 |
| 손님이 실패함 | 시간 초과와 503이 100건에 1건을 넘음 | 재시도를 줄이고 들어오는 양을 낮춰요 |
| 소식이 안 나감 | 가장 오래된 안 보낸 소식이 5분을 넘음 | 릴레이를 확인해요 |
| 결과를 모름 | `사람이 확인`이 한 건이라도 10분을 넘음 | 장치를 직접 확인해요 |
| 돈이 안 맞음 | 대사에서 "근거 없음"이 나옴 | 지급을 멈추고 원인을 찾아요 |

기준 숫자는 예예요. 평소의 값을 2주쯤 재고, 손님과 약속한 시간에 맞춰 정해요. CPU와 연결 수는 알림 대신 **원인을 찾는 화면**에 둬요.

### 무엇을 고를까요

| 보호 카드 | 연결과 서버 늘리기 | 잠그는 시간 줄이기 | 들어오는 양 막기 |
|---|---|---|---|
| 무엇을 지키나 | 서로 다른 일을 더 많이 | 같은 것을 바꾸는 일을 더 많이 | 받은 일은 제때 끝냄 |
| 어디까지 지키나 | DB가 감당하는 만큼 | 그 행 하나의 줄 | 우리 서버 앞까지 |
| 언제 결정되나 | 설정을 바꿔 배포할 때 | 코드를 고칠 때 | 요청이 도착한 순간 |
| 지면 어떻게 하나 | DB가 더 느려져요 | 다시 한 줄로 서요 | 429나 503으로 빨리 거절해요 |
| 남는 위험 | 한 행에 몰리면 효과 없음 | 외부 확인이 뒤로 밀림 | 정상 손님도 거절될 수 있음 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 연결을 기다리는데 DB는 한가함 | 트랜잭션을 짧게. 그다음 연결을 조금씩 늘려요 |
| 연결을 기다리고 DB도 바쁨 | 느린 쿼리와 인덱스. 연결을 늘리면 더 느려져요 |
| 행 잠금을 기다림 | 막은 트랜잭션을 찾기. 외부 호출을 밖으로 |
| 멈춤 뒤에 안 돌아옴 | 재시도를 끄거나 줄이고, 못 끝낼 일은 버리기 |
| 한 달에 하루만 몰림 | 대기 화면으로 들어오는 양을 고르게. 평소 구조는 단순하게 둬요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 연결 10개, 한 건에 40ms인 서버에 축제 날 요청이 몰려요. 언제 무너지고 무엇부터 고칠지 숫자로 답하세요. [[CC_연습문제#^ex-35|연습문제 35]] · [[CC_연습문제_해설#^sol-35|해설 35]]

**면접 질문**: "트래픽이 갑자기 열 배가 되면 어디부터 확인하나요?" [[CC_면접_질문#^iv-35|면접 질문 35]]

- 꼬리 질문: 평균 응답 시간은 정상인데 느리다는 문의가 많아요. 왜 그럴까요?
- 꼬리 질문: 커넥션 풀을 크게 늘리면 해결되나요?

**핵심 세 문장**

1. 하는 양보다 많이 오면 줄이 계속 길어지고, 그 전까지는 멀쩡해 보여요.
2. 같은 것을 바꾸는 일은 한 줄이라, 서버를 늘리는 대신 잠그는 시간을 줄여요.
3. 결과가 맞는지 먼저 보고, 같은 조건에서 여러 번 재서 흔들림까지 적어요.

**다음 장으로 넘어갈 기준**: "서버를 늘렸는데 왜 더 느려졌죠?"에 확인할 숫자 두 개를 말할 수 있으면 돼요. 이제 지금까지의 도구를 모두 꺼내, 하나의 대여 서비스를 처음부터 끝까지 검증해요.

### 출처

- 느린 꼬리와 평균의 함정, 네 가지 신호, 행동할 수 있는 알림: [Google SRE Book, Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/)
- 연결 수는 작게 시작하기: [HikariCP, About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing), 정해진 속도로 보내고 보내려던 때부터 재기: [wrk2](https://github.com/giltene/wrk2)
- 재시도가 이어 가는 고장: [USENIX ;login:, Metastable Failures in the Wild](https://www.usenix.org/publications/loginonline/metastable-failures-wild)
- 누가 막는지 찾기: [MySQL 8.4, sys.innodb_lock_waits](https://dev.mysql.com/doc/refman/8.4/en/sys-innodb-lock-waits.html), [PostgreSQL 17, pg_blocking_pids](https://www.postgresql.org/docs/17/functions-info.html)
- 직접 실행(실제 서버 프로세스, HTTP, 두 DB): `ThreeLoads` / 두 DB: `HotRow`, `WhoBlocks`, `OldestWaiting` / PostgreSQL: `WhereStuck` / 단일 JVM 모형: `HiddenStall`, `RetryStorm`

---

이전: [[CC-8부_메시지와_캐시에서_정합성_지키기|8부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-10부_하나의_서비스를_끝까지_검증하기|10부]]
