---
tags: [database, spring]
---
# 6부. 카운터와 멱등성과 분산 락 ^part-6

이전: [[RD-5부_캐시_설계와_데이터_정합성|5부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-7부_알림과_저장된_메시지|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> Redis로 세고, 거르고, 순서를 정하는 세 가지 일을 해요. 모두 짧은 코드로 시작할 수 있지만, 프로세스가 죽거나 멈추면 달라져요. 정말로 죽이고 얼려 보면서 Redis에 맡길 것과 원본에 맡길 것을 나눠요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] | INCR 뒤 EXPIRE를 못 보내면? | 한도를 정확히 지키는 카운터를 만들어요 |
| [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]] | 같은 요청을 두 번 받아도 한 번만 처리할까? | 어디서 죽어도 처음 답을 돌려줘요 |
| [[RD-6부_카운터와_멱등성과_분산_락#^rd-22\|22장]] | 분산 락을 획득한 사람이 풀어야 하는 이유는? | 락이 약속하지 않는 것을 말해요 |
| [[RD-6부_카운터와_멱등성과_분산_락#^rd-23\|23장]] | 락을 잃은 작업자가 늦게 쓰면 누가 막을까? | 락, 번호, 원본의 조건 가운데 골라요 |

---

## 20장. INCR 뒤 EXPIRE를 못 보내면? ^rd-20

### 먼저 답부터

**카운터가 영영 남아 그 사람은 계속 거절돼요. 세기와 기한 걸기를 한 번에 보내야 해요.**

![[rd-20-1_기한을_못_건_카운터.svg]]

- "1분에 열 번" 같은 한도를 **요청 제한**(rate limit)이라고 해요. 세는 값과 창(시간)이 함께 있어야 해요.
- 거절된 요청이 **기한을 늘리면 안 돼요.** 늘리면 계속 누르는 사람은 영영 못 풀려요.
- 같은 "1초에 세 번"도 창을 어떻게 잡느냐에 따라 **1초에 여섯 번**까지 지나갈 수 있어요.

### 어떤 일이 있었나요

> 한 사람이 대여소 조회를 초당 수백 번 보내서, 10초에 세 번으로 막았어요. 몇 주 뒤 "어제부터 조회가 안 돼요"라는 문의가 왔어요. Redis를 보니 그 사람의 카운터에는 유효기간이 없었어요. 마침 그때 앱이 배포되느라 꺼졌던 거예요.

이 장을 마치면 한도를 정확히 지키는 스크립트를 쓰고, 업무에 맞는 창을 고를 수 있어요.

### 실험 전에 정해요: 무엇을 누구에게 세나요

| 항목 | 이 장의 내용 |
|---|---|
| 키 | `lab05:{A:U1}:q`. A 지역의 U1이 하는 조회 |
| 창 | 첫 요청부터 10초. 세 번까지 |
| 기대 결과 | 40번이 한꺼번에 와도 3번 허용, 37번 거절 |
| 있으면 안 되는 일 | 거절이 끝나는 시각을 바꾸기. 다른 사람의 한도와 섞이기 |

| 키에 넣는 것 | 막는 것 | 부작용 |
|---|---|---|
| 사용자 번호 | 한 사람의 남용 | 로그인 전에는 못 써요 |
| IP 주소 | 로그인 전의 공격 | 같은 와이파이의 모두가 한도를 나눠 써요 |
| 지역과 작업 | 한 기능의 과부하 | 한 사람이 모두의 몫을 쓸 수 있어요 |

### 세기와 기한을 나눠 보내면 틈이 생겨요

#### 실행 직전: 10초가 지나면 풀릴까요?

`INCR`만 보내고 앱이 죽었어요. 같은 사람이 두 번 더 조회하고, 11초 뒤에 다시 왔어요.

#### 실행 직후: 유효기간이 -1, 기한이 없어요

```text out=cli/20-stuck
# 첫 요청을 세고, EXPIRE를 보내기 전에 앱이 죽었어요
> INCR lab05:{A:U1}:q  → (integer) 1
> TTL lab05:{A:U1}:q   → (integer) -1
> INCR lab05:{A:U1}:q  → (integer) 2
> INCR lab05:{A:U1}:q  → (integer) 3
# 10초가 지났는데도 4번째예요. 이 사람은 영영 거절돼요
> INCR lab05:{A:U1}:q  → (integer) 4
> TTL lab05:{A:U1}:q   → (integer) -1
```

### 스크립트 하나로 판단하고 세요

**코드: quota.lua. 10초에 세 번**

```lua src=quota.lua
local limit = 3
local window = 10000
local value = redis.call("GET", KEYS[1])
if not value then
  redis.call("SET", KEYS[1], "1", "PX", window)
  return {1, 1}
end
if value ~= "1" and value ~= "2" and value ~= "3" then
  return redis.error_reply("BAD_COUNTER")
end
if redis.call("PTTL", KEYS[1]) < 0 then
  return redis.error_reply("BAD_TTL")
end
if tonumber(value) >= limit then return {0, limit} end
local n = redis.call("INCR", KEYS[1])
return {1, n}
```

**결과: 네 번째부터 거절되고, 끝나는 시각은 그대로예요**

```text out=cli/20-quota lines=3
# 세 번 부르고, 끝나는 시각을 적어 둬요
```

앞의 수가 허용 여부, 뒤의 수가 받아들인 횟수예요. `PEXPIRETIME`은 키가 끝나는 시각이에요.

읽고 나서 더하는 코드도 한 사람이 천천히 누르면 맞아 보여요. 함께 눌러 봐야 드러나요.

![[rd-20-3_마흔_번을_한꺼번에.svg]]

> [!note]- 코드와 실행 기록: 읽고 나서 더하기의 틈
> 40개가 모두 "아직 3보다 작네"를 본 다음에 더했어요.
> ```java src=Quota40#naive
> var naive = together(40, () -> {
>     String n = redis.get("lab05:{A:U1}:naive");
>     if (n != null && Integer.parseInt(n) >= 3) return "거절";
>     redis.incr("lab05:{A:U1}:naive");
>     return "허용";
> });
> ```
> ```text out=probe/Quota40
> 읽고 나서 더하기:   허용 37, 거절  3
> 스크립트 하나로:    허용  3, 거절 37, 끝나는 시각이 그대로인가: true
> 다른 사람 U2: [1, 1], 다른 지역의 U1: [1, 1]
> ```

> [!note]- 더 짧은 방법: 한도를 넘겨도 세기만 하면 될 때
> `MULTI`로 `INCR`과 `EXPIRE … NX`를 묶어도 돼요. `NX`는 기한이 **없을 때만** 걸어서 창이 늘어나지 않아요(7.0부터). 거절된 요청도 횟수에 더해지는 것만 달라요. [[RD_연습문제#^ex-20|연습문제 20]]에서 해 봐요.
>
> 8.8에는 이 일을 명령 하나로 하는 `INCREX 키 UBOUND 3 EX 10 ENX`가 생겼어요. 한도를 넘으면 더하지 않고 `0`을 알려 줘요. 이 책의 8.2.13에는 없어서 돌려 보지 않았어요.

### 창을 잡는 방법이 네 가지예요

![[rd-20-2_네_방법으로_세기.svg]]

| 방법 | 저장하는 것 | 1초에 최대 | 한도가 1,000번일 때 메모리 |
|---|---|---|---:|
| 시계에 맞춘 창 | 초마다 새 카운터 | 한도의 2배 | 40바이트 |
| 첫 요청부터의 창 | 카운터 하나 | 한도의 2배에 가깝게 | 40바이트 |
| 이동 시간창 | 요청마다 시각(Sorted Set) | **한도 그대로** | 80,984바이트 |
| 토큰 버킷 | 남은 토큰과 마지막 시각 | 통의 크기 + 1초에 차는 양 | 80바이트 |

**시계에 맞춘 창**은 0.9초에 세 번, 1.0초에 세 번이 모두 지나가요. 창이 바뀌는 순간 새로 세기 때문이에요.

**토큰 버킷**(token bucket)은 통에 토큰이 일정한 빠르기로 차고, 요청마다 하나씩 꺼내 쓰는 방법이에요. 잠깐 몰리는 것은 통의 크기만큼 봐주고, 오래 보면 차는 속도를 못 넘어요.

> [!note]- 코드 읽기: 이동 시간창과 토큰 버킷
> 시각은 앱이 아니라 `TIME`으로 Redis에서 얻어요. 앱 서버들의 시계가 조금씩 다르기 때문이에요.
> ```lua src=sliding.lua
> -- 이동 시간창: 지금부터 거꾸로 창 하나만큼을 봐요. KEYS[1] 기록, ARGV 한도, 창(ms), 요청 번호
> local t = redis.call("TIME")
> local now = t[1] * 1000 + math.floor(t[2] / 1000)
> local limit, window = tonumber(ARGV[1]), tonumber(ARGV[2])
> redis.call("ZREMRANGEBYSCORE", KEYS[1], "-inf", now - window)
> if redis.call("ZCARD", KEYS[1]) >= limit then return 0 end
> redis.call("ZADD", KEYS[1], now, ARGV[3])
> redis.call("PEXPIRE", KEYS[1], window)
> return 1
> ```
> ```lua src=bucket.lua
> -- 토큰 버킷: 토큰이 일정한 빠르기로 차고, 요청마다 하나씩 써요. ARGV 통의 크기, 1초에 차는 수
> local t = redis.call("TIME")
> local now = t[1] * 1000 + math.floor(t[2] / 1000)
> local size, rate = tonumber(ARGV[1]), tonumber(ARGV[2])
> local old = redis.call("HMGET", KEYS[1], "tokens", "at")
> local tokens = tonumber(old[1] or size)
> local at = tonumber(old[2] or now)
> tokens = math.min(size, tokens + math.max(0, now - at) * rate / 1000)
> local ok = 0
> if tokens >= 1 then ok = 1; tokens = tokens - 1 end
> redis.call("HSET", KEYS[1], "tokens", tostring(tokens), "at", now)
> redis.call("PEXPIRE", KEYS[1], math.ceil(size / rate * 1000))
> return ok
> ```
> ```text out=probe/FourWays
> 도착(ms)          650  950  970 1020 1060 1100 1700 1740 1780 2100   허용  1초 안에 가장 많이
> 시계에 맞춘 창      O    O    O    O    O    O    X    X    X    O   7번   6번
> 첫 요청부터의 창    O    O    O    X    X    X    O    O    O    X   6번   5번
> 이동 시간창         O    O    O    X    X    X    O    X    X    O   5번   3번
> 토큰 버킷           O    O    O    O    X    X    O    O    X    O   7번   5번
> 한도를 1,000번으로 늘려 가득 채우면, 한 사람이 쓰는 메모리
>    횟수만 세기 40바이트, 이동 시간창 80,984바이트, 토큰 버킷 80바이트
> ```

### 일부러 깨 봐요: 정확히 셌는데도 틀리는 때

| 무슨 일 | 결과 | 정할 것 |
|---|---|---|
| 답을 잃고 앱이 다시 보냄 | 한 번이 두 번으로 세어져요 | 조회 제한이면 참아요. 돈이면 [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]] |
| Redis가 꺼지거나 카운터가 축출됨 | 셀 수 없거나 0부터 다시 | 열어 둘지(조회), 막을지(인증번호) 미리 정하기 |
| 장애 전환으로 최근 증가가 사라짐 | 한도를 조금 넘겨요 | 대개 참아요 |
| 공격자가 남의 번호로 다섯 번 틀림 | 진짜 주인이 못 들어가요 | 번호만이 아니라 기기나 IP도 함께 세기 |

거절할 때는 `429` 상태와 "몇 초 뒤에 다시"를 함께 알려 주세요. `PTTL`이 그 답이에요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"경계에서 잠깐<br/>2배가 지나가도 되나?"} -->|네| B["카운터 + 기한<br/>스크립트 하나로"]
    A -->|아니요| C{"한도가 작은가?<br/>(수십 번)"}
    C -->|네| D["이동 시간창"]
    C -->|아니요| E["토큰 버킷<br/>몰림의 크기를 통으로 정하기"]
```

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `INCR 키` | 1 더하기. 없으면 1 | O(1) | 기한을 새로 걸지도, 지우지도 않아요 |
| `EXPIRE 키 초 NX` | 기한이 없을 때만 걸기 | O(1) | `NX`가 없으면 부를 때마다 늘어나요 |
| `ZREMRANGEBYSCORE 키 …` | 창 밖의 기록 지우기 | O(log N + 지운 수) | 오래 안 온 사람의 기록은 기한으로 지워요 |
| `TIME` | Redis의 지금 시각 | O(1) | 시계가 뒤로 가면 창도 틀려요 |

### 스스로 확인하기

**핵심 세 문장**

1. 세기와 기한 걸기 사이에 앱이 죽으면 카운터가 영영 남아요.
2. 판단과 세기를 한 번에 하고, 거절은 끝나는 시각을 바꾸지 않아야 해요.
3. 창의 경계에서는 한도의 두 배까지 지나갈 수 있어서, 창은 업무가 골라요.

**직접 바꿔 볼 과제**: `bucket.lua`를 부를 때 통의 크기를 3에서 1로 줄여 보세요. 같은 열 번 가운데 몇 번이 허용되고, 1초에 최대 몇 번인가요? [[RD_연습문제#^ex-20|연습문제 20]] · [[RD_연습문제_해설#^sol-20|해설 20]]

**면접 질문**: "Redis로 API 요청 제한을 만든다면 어떻게 하시겠어요?" [[RD_면접_질문#^iv-20|면접 질문 20]]

- 꼬리 질문: `INCR`과 `EXPIRE`를 차례로 보내면 무엇이 문제인가요?

**다음 장으로 넘어갈 기준**: "경계에서 2배"를 숫자로 설명하고, Redis가 꺼졌을 때 열지 막을지 정하면 돼요. 이번에는 **횟수를 줄이는 것**이 아니라 **두 번 와도 한 번**인 일을 해요.

### 출처

- 한 번에 세고 기한을 거는 방법들: [Redis, INCR의 요청 제한 패턴](https://redis.io/docs/latest/commands/incr/), [Redis, EXPIRE의 NX](https://redis.io/docs/latest/commands/expire/)
- 8.8의 새 명령: [Redis, INCREX](https://redis.io/docs/latest/commands/increx/)
- 직접 실행: `cli/20-stuck`, `cli/20-quota`, `ch20.Quota40`, `ch20.FourWays`. 시나리오 [[RD_검증_기록과_참고자료#^c03|C03]]. **증거의 수준**: Redis 8.2.13. 창을 견준 그림은 정해 둔 도착 순서 하나로 했어요.

---

## 21장. 같은 요청을 두 번 받아도 한 번만 처리할까? ^rd-21

### 먼저 답부터

**요청마다 번호를 붙이고, 원본의 고유 키가 "이미 끝난 요청인가"를 판정하게 해요. Redis의 표시는 원본까지 가는 길을 줄일 뿐이에요.**

![[rd-21-1_죽은_자리마다_다시_물으면.svg]]

- 두 번 와도 결과가 한 번과 같은 성질을 **멱등성**이라고 해요.
- Redis의 표시와 DB의 기록은 두 곳이라, **그 사이에서 죽으면** 하나만 남아요.
- 두 번째 요청에는 "이미 했어요"가 아니라 **처음 답**을 돌려줘요.

### 어떤 일이 있었나요

> 지하철에서 "대여"를 눌렀는데 화면이 멈췄어요. 다시 눌렀더니 "이미 처리된 요청이에요"가 나왔어요. 그런데 자전거는 열리지 않았어요. 서버는 Redis에 표시만 남기고 DB에 적기 전에 재시작됐던 거예요. 이 사람은 하루 동안 같은 답만 받았어요.

이 장을 마치면 어느 자리에서 죽어도 같은 답이 나오는 승인을 만들 수 있어요.

### 실험 전에 정해요: 두 자리에서 정말로 죽여요

| 항목 | 이 장의 내용 |
|---|---|
| 요청 | A 지역의 U1이 요청 번호 `k1`로 B17을 대여 |
| 죽이는 자리 | Redis에 표시를 쓴 직후, DB에 커밋한 직후 |
| 죽이는 방법 | 자바 프로세스를 따로 띄워 `halt`로 없애기. `finally`도 안 돌아요 |
| 기대 결과 | 같은 요청이 다시 오면 어느 쪽이든 `201 R1 버전 8`, 승인 기록 1건 |
| 있으면 안 되는 일 | 없는 승인을 "했다"고 하기. 된 승인을 "안 됐다"고 하기 |

### 짧은 표시만으로 될 때도 있어요

더블클릭처럼 **바로 뒤에 온 중복**만 줄이면 되고, 새어도 큰일이 아니면 이것으로 충분해요.

```text out=cli/21-mark
# 같은 요청이 세 번 왔어요. 표시는 2초만 남겨요
> SET lab05:{A:U1}:idem:k1 1 NX PX 2000  → OK
> SET lab05:{A:U1}:idem:k1 1 NX PX 2000  → (nil)
# 3초 뒤에 온 재시도
> SET lab05:{A:U1}:idem:k1 1 NX PX 2000  → OK
```

![[rd-21-3_표시가_먼저_사라지면.svg]]

### 표시만 믿으면 두 가지로 틀려요

#### 실행 직전: 표시를 쓴 직후에 죽으면, 다시 온 사람은 무엇을 듣나요?

```java src=Crash#markonly
case "표시만 믿기" -> {
    var first = SetArgs.Builder.nx().ex(60);
    if (redis.set(MARK, "1", first) == null) answer = "200 이미 처리했어요";
    else {
        if (dieAt.equals("표시 직후")) die();
        answer = approvals.approve("A", "U1", "k1", "B17").toString();
        if (dieAt.equals("커밋 직후")) die();
    }
}
```

#### 실행 직후: 승인이 0건인데 "이미 처리했어요"예요

순서를 바꿔 **끝난 다음에** 표시하면 이번에는 커밋 직후가 문제예요. 표시가 없으니 새 요청인 줄 알고 처리해서, 이미 내가 빌린 자전거를 "없다"고 해요. 포인트 적립이었다면 두 번 쌓였을 거예요.

> [!quote]- 실행 기록 원본: 다섯 번 죽이고 다시 물은 결과
> ```text out=probe/Crash
> 표시만 믿기    표시 직후 죽음(코드 137), 그때 원본 AVAILABLE
>                다시 요청: 200 이미 처리했어요
>                원본 7:AVAILABLE, 승인 기록 0건
> 표시만 믿기    커밋 직후 죽음(코드 137), 그때 원본 HELD
>                다시 요청: 200 이미 처리했어요
>                원본 8:HELD, 승인 기록 1건
> 끝나고 표시    커밋 직후 죽음(코드 137), 그때 원본 HELD
>                다시 요청: 409 BIKE_UNAVAILABLE
>                원본 8:HELD, 승인 기록 0건
> 원본이 판정    표시 직후 죽음(코드 137), 그때 원본 AVAILABLE
>                다시 요청: 409 IN_PROGRESS → 3초 뒤 201 R1 버전 8
>                원본 8:HELD, 승인 기록 1건
> 원본이 판정    커밋 직후 죽음(코드 137), 그때 원본 HELD
>                다시 요청: 409 IN_PROGRESS → 3초 뒤 201 R1 버전 8
>                원본 8:HELD, 승인 기록 1건
> ```

### 원본에 요청 번호를 함께 적어요

승인 표에 **이 네 칸의 묶음은 하나뿐**이라는 규칙을 걸어요. 지역, 사용자, 작업, 요청 번호예요.

```sql
UNIQUE (tenant_id, rider_id, operation_name, idem_key)
```

자전거를 바꾸는 일과 이 기록을 **한 트랜잭션**에 담아요. 그러면 둘 다 있거나 둘 다 없어요.

```java src=Approvals#approve
public Answer approve(String tenant, String rider, String key, String bike)
        throws SQLException {
    try (var c = db.source.getConnection()) {
        c.setAutoCommit(false);
        // 1. 이미 끝난 요청인가
        Answer before = find(c, tenant, rider, key, bike);
        if (before != null) return undo(c, before);
        Integer seen = lookAt(c, tenant, bike);  // 2. 원본의 조건으로 바꾸기
        if (seen != null && Bikes.approve(c, tenant, bike, seen) == 1) try {
            var done = new Answer(201, newId(), seen + 1, null);
            // 3. 기록도 같은 트랜잭션에
            record(c, tenant, rider, key, bike, done);
            c.commit();
            return done;
        // 남이 먼저 끝냈어요
        } catch (SQLIntegrityConstraintViolationException same) { }
        c.rollback();  // 4. 되돌리고 다시 봐요
        before = find(c, tenant, rider, key, bike);
        if (before == null) before = Answer.no(409, "BIKE_UNAVAILABLE");
        return undo(c, before);
    }
}
```

> [!note]- 코드 읽기: 이미 끝난 요청의 답 찾기
> ```java src=Approvals#find
> /** 이 요청으로 이미 승인된 것이 있으면 그때의 답을 돌려줘요. */
> Answer find(Connection c, String tenant, String rider, String key, String bike)
>         throws SQLException {
>     var r = Db.rows(c, """
>             SELECT approval_id, held_version, bike_id FROM approval
>             WHERE tenant_id = ? AND rider_id = ?
>               AND operation_name = 'APPROVE' AND idem_key = ?
>             """, tenant, rider, key);
>     if (r.isEmpty()) return null;
>     String[] a = r.getFirst().split(" ");
>     return a[2].equals(bike) ? new Answer(201, a[0], Integer.parseInt(a[1]), null)
>                              // 같은 번호, 다른 자전거
>                              : Answer.no(409, "KEY_REUSED");
> }
> ```

| 다시 온 요청 | 답 | 까닭 |
|---|---|---|
| 같은 번호, 같은 자전거 | 처음의 `201 R1 버전 8` | 응답만 잃었어요 |
| 같은 번호, 다른 자전거 | `409 KEY_REUSED` | 앱의 버그예요. 조용히 넘기지 않아요 |
| 새 번호, 이미 나간 자전거 | `409 BIKE_UNAVAILABLE` | 다른 사람이 빌렸어요 |

반납돼서 자전거의 버전이 10이 된 뒤에도, 옛 `k1`에는 **처음의 답**인 버전 8을 줘요. 지금 상태가 아니라 그때의 결과예요.

### 그 앞에 Redis를 두면 길이 짧아져요

![[rd-21-2_요청_하나의_세_상태.svg]]

```java src=Gate#gate
String approve(String tenant, String rider, String key, String bike)
        throws Exception {
    String mark = "lab05:{" + tenant + ":" + rider + "}:idem:" + key;
    String seen = redis.get(mark);
    // 빠른 길: 끝난 요청
    if (seen != null && seen.startsWith("DONE|" + bike + "|"))
        return seen.substring(("DONE|" + bike + "|").length());
    var onlyMe = SetArgs.Builder.nx().px(DOING_MS);  // 죽어도 3초 뒤 풀려요
    if (seen != null && seen.startsWith("DOING")
            || seen == null
               && redis.set(mark, "DOING|" + UUID.randomUUID(), onlyMe) == null)
        return "409 IN_PROGRESS";  // 잠시 뒤 다시 물어보세요
    afterMark.run();
    // 원본의 고유 키가 판정해요
    var answer = approvals.approve(tenant, rider, key, bike);
    afterCommit.run();
    if (answer.status() == 201)  // 확정된 성공만 적어 둬요
        redis.setex(mark, 86_400, "DONE|" + bike + "|" + answer);
    return answer.toString();
}
```

| 정한 것 | 까닭 |
|---|---|
| `DOING`에 짧은 기한 | 죽은 요청이 길을 영영 막지 않게. 평소 처리 시간보다 넉넉하게 |
| `DOING`을 만나면 "처리 중" | 아직 모르는 것을 성공이나 실패로 말하지 않아요 |
| 확정된 성공만 `DONE`으로 | "없음"은 자전거가 돌아오면 바뀌어요 |
| `DONE`에 자전거 번호도 | 같은 번호로 다른 자전거를 부르면 원본이 거절하게 |

같은 요청이 20번 함께 왔을 때, 앞에 표시가 없으면 원본까지 20번, 있으면 1번 갔어요. 승인은 **두 경우 다 1건**이에요.

> [!quote]- 실행 기록 원본: 같은 요청 20번과 표시가 사라진 뒤
> ```text out=probe/SameTime
> 원본만:         {201 R1 버전 8=20}
>                 원본까지 간 요청 20번, 승인 1건
> 표시를 앞에 두면: {201 R2 버전 8=1, 409 IN_PROGRESS=19}
>                 원본까지 간 요청 1번, 승인 2건
> 잠시 뒤 다시:     {201 R2 버전 8=20}
>                 원본까지 간 요청 0번
> 표시가 사라져도:   201 R2 버전 8, 원본까지 간 요청 1번, 승인 2건
> 같은 키로 다른 자전거: 409 KEY_REUSED
> ```

### 일부러 깨 봐요: 표시를 지워도 답이 같아요

메모리가 차서 표시가 축출됐다고 해 봐요. 표시를 지우고 다시 물으니 원본까지 한 번 갔고, **답은 그대로** `201 R2 버전 8`이었어요. 이것이 "빠른 길"과 "판정"을 나눈 이점이에요.

반대로 Redis가 통째로 꺼지면 어떻게 할까요? 원본만으로도 맞으니 건너뛰고 원본으로 가면 돼요. 단, 원본이 그 수를 버티는지는 [[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]에서 따져요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"두 번 처리되면<br/>큰일인가?"} -->|아니요| B["SET NX PX<br/>짧은 중복 줄이기"]
    A -->|네| C["원본에 요청 번호의 고유 키<br/>+ 처음 답 다시 주기"]
    C --> D{"중복이 많아<br/>원본이 힘든가?"}
    D -->|네| E["앞에 DOING / DONE 표시"]
    D -->|아니요| F["여기서 멈추기"]
```

| 방법 | 표시 직후 죽음 | 커밋 직후 죽음 | 처음 답을 다시 주나 |
|---|---|---|---|
| `SET NX`만 | 처리 안 된 채 막혀요 | "했다"만 알아요 | 아니요 |
| 원본의 고유 키 | 해당 없음 | 처음 답 | 네 |
| 둘 다 | 기한 뒤 처음부터 | 기한 뒤 처음 답 | 네 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SET 키 값 NX PX ms` | 없을 때만 기한과 함께 | O(1) | 기한을 재시도가 끝나는 시간보다 길게 |
| `SET 키 값 EX 초` | 끝난 답으로 바꾸기 | O(1) | 승인보다 먼저 쓰지 않기 |

원본에서 멱등성을 지키는 여러 방법은 동시성 교재의 [[CC-4부_데이터베이스가_보장하는_범위|4부]]와 이어져요.

### 스스로 확인하기

**핵심 세 문장**

1. 표시와 기록이 두 곳이면, 그 사이에서 죽었을 때 하나만 남아요.
2. 요청 번호를 업무 변경과 한 트랜잭션에 저장하고 고유 키로 판정해요.
3. 다시 온 요청에는 처음 답을, 진행 중이면 모른다고 답해요.

**직접 바꿔 볼 과제**: `Gate`에서 승인보다 `DONE`을 먼저 쓰게 순서를 바꾸고 커밋 전에 죽여 보세요. 다시 물으면 무엇이라고 답하고, 원본에는 무엇이 있나요? [[RD_연습문제#^ex-21|연습문제 21]] · [[RD_연습문제_해설#^sol-21|해설 21]]

**면접 질문**: "결제 요청이 두 번 와도 한 번만 처리되게 하려면요?" [[RD_면접_질문#^iv-21|면접 질문 21]]

- 꼬리 질문: Redis의 `SET NX`만으로는 왜 부족한가요?

**다음 장으로 넘어갈 기준**: 여러분의 요청 하나에 대해 "표시 직후 죽음, 커밋 직후 죽음"의 답을 채우면 돼요. 이제 **여럿이 같은 일을 하지 않게** 하는 문제예요.

### 출처

- 없을 때만 저장하기: [Redis, SET](https://redis.io/docs/latest/commands/set/)
- 고유 키가 겹칠 때의 오류: [MySQL 8.4, Unique Indexes](https://dev.mysql.com/doc/refman/8.4/en/create-index.html#create-index-unique)
- 직접 실행: `cli/21-mark`, `ch21.Crash`, `ch21.SameTime`. 시나리오 [[RD_검증_기록과_참고자료#^c06|C06]]. **증거의 수준**: 자바 프로세스를 정말로 없앴어요. MySQL과 Redis는 계속 켜져 있었어요.

---

## 22장. 분산 락을 획득한 사람이 풀어야 하는 이유는? ^rd-22

### 먼저 답부터

**내 기한이 끝난 사이 다른 사람이 잡았을 수 있어서예요. 조건 없이 지우면 그 사람의 락을 풀어 버려요.**

![[rd-22-1_남의_임대를_지우면.svg]]

- Redis의 락은 자물쇠가 아니라 **유효기간이 있는 권한**(임대, lease)이에요.
- 잡을 때마다 **새 이름**을 쓰고, 놓을 때와 미룰 때 그 이름을 견줘요.
- 그래도 **멈춘 작업자**와 **장애 전환**은 못 막아요. 헛일을 줄이는 데 쓰세요.

### 어떤 일이 있었나요

> 새벽에 자전거 재배치 계산을 서버 한 대만 하도록 락을 걸었어요. 어느 날 계산이 길어져 락의 기한이 끝났고, 다른 서버가 이어받았어요. 먼저 하던 서버가 끝나면서 `DEL`로 락을 지웠고, 그 틈에 세 번째 서버까지 계산을 시작했어요.

이 장을 마치면 임대를 잡고, 미루고, 놓는 코드를 쓰고, 그 코드가 무엇을 약속하지 않는지 말할 수 있어요.

### 실험 전에 정해요: 시간이 아니라 답으로 확인해요

| 항목 | 이 장의 내용 |
|---|---|
| 키 | `lab05:{A:B17}:lease` |
| 순서 | A가 1초로 잡음, A가 멈춤, B가 잡음, A가 놓음 |
| 확인할 것 | "1초가 지났으니 B 것이겠지"가 아니라 B가 받은 `OK` |
| 있으면 안 되는 일 | A의 해제로 B의 임대가 사라지기 |

실습에서는 읽기 쉽게 `owner-A`를 쓰지만, 운영에서는 잡을 때마다 새 UUID를 만들어요. 같은 서버도 두 번 잡을 수 있기 때문이에요.

### 잡기는 명령 하나로 끝나요

`SET lab05:{A:B17}:lease owner-A NX PX 1000`

| 자리 | 뜻 | 빼면 |
|---|---|---|
| `owner-A` | 누구의 것인지 | 늦게 온 주인을 가려낼 수 없어요 |
| `NX` | 비어 있을 때만 | 남의 임대를 덮어써요 |
| `PX 1000` | 1초 뒤 저절로 풀림 | 잡은 채 죽으면 영영 잠겨요([[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]]과 같은 틈) |

### 놓을 때는 견주고 지우기를 한 번에

#### 실행 직전: 놓기 직전에 "내 것인지" 읽어 보면 되지 않을까요?

`GET`으로 확인하고, 맞으면 `DEL`을 보내요. 그런데 두 명령 사이에 기한이 끝나면요?

#### 실행 직후: 확인할 때는 내 것이었는데, 지운 것은 B의 것이에요

```text out=probe/Gap
그냥 지우기                지운 수 1 → 남은 주인 null, C 잡기 true
읽어서 확인, 따로 지우기   확인 때 owner-A, 지운 수 1 → 남은 주인 null, C 잡기 true
확인과 삭제를 한 번에      지운 수 0 → 남은 주인 owner-B, C 잡기 false
```

그래서 견주기와 지우기를 스크립트 하나로 해요.

```lua src=release.lua
if redis.call("GET", KEYS[1]) == ARGV[1] then
  return redis.call("DEL", KEYS[1])
end
return 0
```

> [!note]- 코드와 기록: 자바로 잡고, 미루고, 놓기
> 미루는 것도 같은 까닭으로 이름을 견줘요. 8.4부터는 `DELEX 키 IFEQ 이름`으로 지울 수 있지만, 이 책의 8.2.13에는 없어요.
> ```java src=Lease#lease
> /** 비어 있을 때만 잡아요. owner는 잡을 때마다 새로 만든 값이에요. */
> public boolean take(String owner, long ms) {
>     return "OK".equals(redis.set(key, owner, SetArgs.Builder.nx().px(ms)));
> }
> /** 아직 내 것일 때만 기한을 미뤄요. */
> public boolean renew(String owner, long ms) { return mineThen(RENEW, owner, "" + ms); }
> /** 아직 내 것일 때만 놓아요. */
> public boolean free(String owner) { return mineThen(FREE, owner); }
> 
> private boolean mineThen(String script, String... args) {
>     Long done = redis.eval(script, ScriptOutputType.INTEGER, new String[]{key}, args);
>     return done == 1;
> }
> ```
> ```text out=cli/22-lease
> # A가 1초짜리 임대를 잡고 멈췄어요
> > SET lab05:{A:B17}:lease owner-A NX PX 1000   → OK
> > SET lab05:{A:B17}:lease owner-B NX PX 30000  → OK
> # 깨어난 A가 조건 없이 지우면
> > DEL lab05:{A:B17}:lease                      → (integer) 1
> > GET lab05:{A:B17}:lease                      → (nil)
> > SET lab05:{A:B17}:lease owner-C NX PX 30000  → OK
> # 처음부터 다시. 이번에는 내 것일 때만 지워요
> > SET lab05:{A:B17}:lease owner-A NX PX 1000   → OK
> > SET lab05:{A:B17}:lease owner-B NX PX 30000  → OK
> $ docker cp -q standalone/scripts/release.lua $LAB:/tmp/release.lua && echo 넣음
> 넣음
> $ docker exec $LAB redis-cli --eval /tmp/release.lua 'lab05:{A:B17}:lease' , owner-A
> 0
> > GET lab05:{A:B17}:lease  → "owner-B"
> $ docker exec $LAB redis-cli --eval /tmp/release.lua 'lab05:{A:B17}:lease' , owner-B
> 1
> > GET lab05:{A:B17}:lease  → (nil)
> ```

### 미뤄도 막지 못하는 것이 있어요

일이 얼마나 걸릴지 모르면, 일하는 동안 다른 스레드가 기한을 계속 미뤄요. Redisson은 이것을 **감시견**(watchdog)이라고 하고, 따로 정하지 않으면 30초짜리 기한을 미뤄 줘요.

```java src=Frozen#watchdog
var daemon = Thread.ofPlatform().daemon().factory();
var dog = Executors.newSingleThreadScheduledExecutor(daemon);
dog.scheduleAtFixedRate(() -> lease.renew("owner-A", 1000),
        300, 300, TimeUnit.MILLISECONDS);
```

0.3초마다 미루던 A의 프로세스를 운영체제 신호(`SIGSTOP`)로 1.3초 얼렸어요. 긴 GC나 가상 머신 이동에서도 이렇게 돼요.

![[rd-22-2_얼었다_깨면.svg]]

**멈춘 프로세스는 미루지도 못하고, 멈춘 줄도 몰라요.** 저장하기 직전에 "아직 내 것인가"를 확인해도 확인과 저장 사이에 또 멈출 수 있어요.

> [!quote]- 실행 기록 원본: 얼린 작업자
> ```text out=probe/Frozen
> 2초 뒤: 주인 owner-A, B가 잡으면 false   (기한 1초를 계속 미루고 있어요)
> A가 1.3초 멈춘 뒤: 주인 null, B가 잡으면 true
> B가 저장: B의 결과
> 깨어난 A: 저장한 뒤에야 기한을 미루려 했더니 false
> 남은 결과: A의 결과, 임대의 주인: owner-B
> ```

### 일부러 깨 봐요: Redis가 바뀌면 락도 사라져요

![[rd-22-3_전환되면_임대도_사라져요.svg]]

Redis의 복제는 답을 준 **다음에** 전해져요([[RD-9부_기록을_보존하고_복원하기#^rd-34|34장]]). A가 `OK`를 받고 복제되기 전에 프라이머리가 죽으면, 새 프라이머리는 그 임대를 몰라요.

```text out=probe/LostInFailover
평소: 임대를 받은 뒤 복제본이 확인한 수 1
A가 프라이머리에서 잡기: true
복제본이 확인한 수(0.2초 기다림): 0
새 프라이머리의 주인: null, B가 잡기: true
A는 아직 자기 차례인 줄 알아요. 둘 다 잡았어요
```

| 방법 | 도움이 되는 것 | 남는 것 |
|---|---|---|
| `WAIT 1 200` | 복제본이 받았는지 알 수 있어요. 0이면 놓고 포기해요 | 받은 복제본이 승격된다는 보장은 없어요 |
| 여러 대의 과반에서 잡기(Redlock) | 한 대가 죽어도 남아요 | 멈춘 작업자, 시계가 튀는 것 |
| 저장소가 번호를 견주기 | 늦은 쓰기를 거절해요 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-23\|23장]]에서 봐요 |

**Redlock**은 서로 복제하지 않는 Redis 여러 대(보통 다섯)에 같은 임대를 걸고 과반에서 성공해야 잡은 것으로 치는 방법이에요. 공식 문서도 정확함이 중요하면 순서 번호를 함께 쓰라고 하고, 오래 이어진 논쟁의 글을 나란히 소개해요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"둘이 함께 하면<br/>결과가 틀리나?"} -->|"아니요, 아까울 뿐"| B["임대<br/>SET NX PX + 견주고 놓기"]
    A -->|네| C{"원본의 조건 하나로<br/>막을 수 있나?"}
    C -->|네| D["락 없이 조건부 갱신"]
    C -->|아니요| E["임대 + 저장소가 번호 견주기<br/>23장"]
```

| 방법 | 얻는 것 | 치르는 것 |
|---|---|---|
| 직접 만든 임대 | 명령과 스크립트 몇 줄 | 미루기, 다시 시도, 기다리기를 모두 직접 |
| Redisson | 감시견, 재진입, 기다리기 | 라이브러리의 규칙을 배워야 해요 |
| DB의 잠금이나 임대 행 | 원본과 같은 곳에서 끝나요 | DB에 부하가 더해져요 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SET 키 이름 NX PX ms` | 임대 잡기 | O(1) | 답을 잃었으면 잡혔는지 몰라요. 같은 이름으로 `GET`해 확인 |
| `EVAL release.lua` | 견주고 지우기 | O(1) | 0이면 이미 내 것이 아니었어요. 기록을 남겨요 |
| `PEXPIRE 키 ms` | 기한 다시 걸기 | O(1) | 이름을 안 견주면 **남의 임대를 늘려요** |
| `WAIT 수 ms` | 복제본이 받기를 기다리기 | O(1) | 강한 일관성이 아니에요 |

동시성 교재의 [[CC-7부_여러_인스턴스와_분산_환경#^cc-25|25장]]은 락이 필요한 일인지부터 따지는 순서를 더 다뤄요.

### 스스로 확인하기

**핵심 세 문장**

1. 임대는 기한이 있어서, 놓을 때 이미 남의 것일 수 있어요.
2. 견주기와 지우기를 한 번에 해야 남의 임대를 지우지 않아요.
3. 멈춘 작업자와 장애 전환은 임대만으로 못 막아요.

**직접 바꿔 볼 과제**: `Frozen`에서 A가 저장하기 직전에 `lease.renew`가 참인지 확인하고 저장하게 바꿔 보세요. 이번에는 막히나요? 그래도 남는 틈은 어디인가요? [[RD_연습문제#^ex-22|연습문제 22]] · [[RD_연습문제_해설#^sol-22|해설 22]]

**면접 질문**: "Redis 분산 락을 구현할 때 주의할 점은요?" [[RD_면접_질문#^iv-22|면접 질문 22]]

- 꼬리 질문: 락의 유효기간을 얼마로 해야 하나요?

**다음 장으로 넘어갈 기준**: "임대가 있는데도 둘이 함께 쓰는 순서"를 두 가지 그릴 수 있으면 돼요. 그럼 늦게 온 쓰기는 누가 막아야 할까요?

### 출처

- 한 대에서의 락, 견주고 지우기, Redlock과 그 분석, 일관성에 관한 주의: [Redis, Distributed Locks with Redis](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/)
- 감시견의 기본값: [Redisson, Locks and synchronizers](https://redisson.pro/docs/data-and-services/locks-and-synchronizers/)
- 직접 실행: `cli/22-lease`, `ch22.Gap`, `ch22.Frozen`, `ch22.LostInFailover`. 시나리오 [[RD_검증_기록과_참고자료#^c04|C04]]. **증거의 수준**: 프로세스를 정말로 얼렸고, 프라이머리 컨테이너를 정말로 죽였어요. 복제가 늦는 상황은 복제본의 연결을 끊어서 만들었어요.

---

## 23장. 락을 잃은 작업자가 늦게 쓰면 누가 막을까? ^rd-23

### 먼저 답부터

**결과를 받는 저장소가 막아야 해요. 작업마다 커지는 번호를 주고, 더 큰 번호를 본 저장소는 작은 번호의 쓰기를 거절해요.**

![[rd-23-1_저장하는_자리가_견줘요.svg]]

- 이 번호를 **펜싱 토큰**(fencing token)이라고 해요. 문을 지키는 것은 락이 아니라 저장소예요.
- 저장소가 **아직 큰 번호를 못 봤다면** 작은 번호도 지나가요.
- 상태 조건 하나로 되는 일이면 락도 번호도 필요 없어요. **자전거 승인이 그래요.**

### 어떤 일이 있었나요

> 락에 감시견도 달고, 저장 전에 확인도 넣었어요. 그런데 결제 정산 결과가 옛 숫자로 되돌아갔어요. 확인하고 0.01초 뒤에 저장했는데, 그 0.01초 사이에 가상 머신이 30초 멈췄던 거예요.

이 장을 마치면 늦은 쓰기를 거절하는 저장 조건을 쓰고, 번호가 믿을 만한지 따질 수 있어요.

### 실험 전에 정해요: 번호를 견주는 표

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 결과 `initial`, 마지막 번호 40 |
| 순서 | A가 41을 받고 멈춤, B가 42로 저장, A가 41로 저장 |
| 기대 결과 | 1행과 0행. 결과는 `new·42` |
| 전제 | 번호는 언제나 커지고, 한 작업은 한 번만 써요 |

### 저장 조건 한 줄이 늦은 쓰기를 막아요

#### 실행 직전: 41을 막는 것은 누구인가요?

A는 자기가 늦은 줄 몰라요. Redis도 A가 DB에 쓰는 것을 모르고요.

#### 실행 직후: DB가 0행으로 돌려보냈어요

```java src=Fence#save
static int save(Db db, String text, long fence) {
    return db.update("""
            UPDATE job_result SET result_text = ?, last_fence = ?
            WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence < ?
            """, text, fence, fence);
}
```

**결과: 먼저 도착한 번호가 무엇이냐에 따라**

```text out=probe/Fence
42가 먼저 도착:  42 저장 1행, 41 저장 0행 → new·42
42는 번호만 받고 아직 안 씀:  41 저장 1행 → old·41, 그다음 42 저장 1행 → new·42
```

둘째 줄을 보세요. 42가 번호만 받고 아직 쓰지 않았으면 41이 **지나가요.** 여기서는 42가 뒤이어 덮어서 끝이 맞았지만, B가 41의 결과를 못 본 채 옛 상태를 읽고 계산 중이었다면 어긋날 수 있어요. 그래서 B가 일을 **시작할 때** 저장소에 42를 먼저 알리는 방법도 써요.

### 일부러 깨 봐요: 번호는 믿을 수 있나요

![[rd-23-3_같은_번호가_두_번.svg]]

번호를 Redis의 `INCR`로 나눠 줬어요. 복제되지 않은 42가 장애 전환으로 사라지자, 새 주인도 42를 받았어요. 이번에는 **새 주인이 거절**당했어요. 옛 번호가 더 크게 남으면 새 작업자들이 한동안 모두 거절돼요.

| 번호의 문제 | 결과 | 줄이는 방법 |
|---|---|---|
| 번호가 되돌아감 | 새 주인이 거절되거나 번호가 겹쳐요 | 결과를 저장하는 DB에서 번호도 발급 |
| 번호와 임대를 따로 받음 | 임대는 내 것인데 번호가 작아요 | 한 스크립트로 함께 받기 |
| 한 번호로 여러 번 씀 | 같은 번호끼리는 못 가려요 | 쓰기마다 순서를 더하기 |

**코드: 임대를 잡을 때만 번호를 올리기**

```lua src=lease.lua
-- 임대와 순서 번호를 한 번에 받아요. KEYS 임대, 번호표. ARGV 주인, 기한(ms)
if redis.call("SET", KEYS[1], ARGV[1], "NX", "PX", ARGV[2]) then
  return redis.call("INCR", KEYS[2])
end
return 0
```

> [!quote]- 실행 기록 원본: 되돌아간 번호와 어긋난 순서
> 따로 받았을 때, C는 임대를 정당하게 잡고도 번호 51이 작아서 거절됐어요.
> ```text out=probe/NumberGoesBack
> A가 받은 번호: 42. 복제되기 전에 프라이머리가 죽어요
> 새 프라이머리에서 B가 받은 번호: 42
> A 저장 1행, B 저장 0행 → A의 결과·42
> 번호와 임대를 따로 받으면
>    D 임대 true, 번호 52로 저장. 그다음 C 임대 true, 번호 51로 저장 0행
> 한 번에 받으면: C가 쥐고 있을 때 0, 놓은 뒤 53로 저장 1행
> ```

### 애초에 락이 필요했을까요

![[rd-23-4_락을_두면_줄어드는_것.svg]]

`WHERE bike_state = 'AVAILABLE' AND version_no = 7` 하나로 승인은 언제나 1건이었어요. 락은 원본까지 가는 수를 줄였을 뿐이에요. 락도 조건도 없을 때는 20명 가운데 18명이 승인을 받았어요.

> [!quote]- 코드와 실행 기록 원본: 락이 있을 때, 없을 때, 조건도 없을 때
> ```java src=NeedLock#nocondition
> var naive = together(20, () -> {
>     String s = db.one("SELECT bike_state FROM bike WHERE tenant_id='A' AND bike_id='B17'");
>     if (!s.equals("AVAILABLE")) return "없음";
>     db.update("UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='B17'");
>     return "승인";
> });
> ```
> ```text out=probe/NeedLock
> 원본의 조건만:  승인 1건, 원본까지 간 요청 100번
> 락을 앞에 두면:  승인 1건, 원본까지 간 요청 1번, 돌려보낸 요청 99번
> 락이 모두 사라져도 조건이 있으면:  승인 1건
> 락도 조건도 없으면 20명 가운데:  승인 18건
> ```

### 무엇을 고를까요

![[rd-23-2_누가_막아_주나.svg]]

| 일의 모양 | 고를 것 | 예 |
|---|---|---|
| 한 행의 상태 바꾸기 | **원본의 조건만** | 자전거 승인, 재고 차감 |
| 겹쳐도 틀리지 않지만 비싼 일 | 임대 | 통계 계산, 캐시 채우기 |
| 여러 곳에 쓰는 긴 작업 | 임대 + 저장소마다 번호 견주기 | 정산 파일과 결과 표 |
| 저장소가 번호를 못 견줌(외부 API, 프린터) | 요청 번호로 멱등하게([[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]]). 안 되면 사람이 확인 | 문자 보내기 |
| 누가 대표인지가 곧 정확성 | 과반이 합의하는 저장소(etcd, ZooKeeper) | 리더 뽑기, 설정 관리 |

**합의**(consensus)는 여러 서버의 과반이 같은 순서로 동의해야 결정되는 방식이에요. Redis의 복제와 달리 과반에 적히기 전에는 성공이라고 답하지 않아요. 대신 느리고, 따로 운영해야 해요. 그리고 합의 저장소의 임대도 **멈춘 작업자의 늦은 쓰기는 못 막아요.** 번호를 견주는 자리는 여전히 필요해요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `INCR 번호표` | 다음 번호 | O(1) | 저장과 복제 설정만큼만 믿을 수 있어요 |
| `EVAL lease.lua` | 임대와 번호를 한 번에 | O(1) | 두 키가 같은 슬롯이어야 해요 |

작업자를 정말로 죽이고 이어받게 하는 실험은 동시성 교재의 [[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]에 더 있어요.

### 스스로 확인하기

**핵심 세 문장**

1. 락은 늦은 쓰기를 막지 못하고, 결과를 받는 저장소가 막아요.
2. 펜싱 번호는 저장소가 큰 번호를 본 다음부터 힘이 있어요.
3. 원본의 조건 하나로 되는 일에는 락도 번호도 더하지 않아요.

**직접 바꿔 볼 과제**: `Fence.save`의 조건을 `last_fence < ?`에서 `last_fence <= ?`로 바꾸고 `NumberGoesBack`을 다시 돌려 보세요. 누구의 결과가 남나요? [[RD_연습문제#^ex-23|연습문제 23]] · [[RD_연습문제_해설#^sol-23|해설 23]]

**면접 질문**: "분산 락을 잡고 있던 서버가 멈췄다가 깨어나 저장하면 어떻게 막나요?" [[RD_면접_질문#^iv-23|면접 질문 23]]

- 꼬리 질문: 토큰을 Redis의 `INCR`로 발급하면 안전한가요?

**다음 장으로 넘어갈 기준**: 여러분의 락 하나를 골라 "없으면 틀리나, 아까울 뿐인가"를 답하면 돼요. 7부에서는 **알리고 이어받는** 일을 해요.

### 출처

- 순서 번호가 필요하다는 주의와 Redlock 분석 글들: [Redis, Distributed Locks with Redis](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/)
- 펜싱 토큰의 설명: [Martin Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html), 반론: [antirez, Is Redlock safe?](http://antirez.com/news/101)
- 직접 실행: `ch23.Fence`, `ch23.NumberGoesBack`, `ch23.NeedLock`. 시나리오 [[RD_검증_기록과_참고자료#^c05|C05]]. **증거의 수준**: MySQL 8.4.13과 Redis 8.2.13 두 대. etcd와 ZooKeeper는 이 책에서 돌려 보지 않았어요.

---

이전: [[RD-5부_캐시_설계와_데이터_정합성|5부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-7부_알림과_저장된_메시지|7부]]
