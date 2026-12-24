---
tags: [database, spring]
---
# 5부. 캐시 설계와 데이터 정합성 ^part-5

이전: [[RD-4부_여러_명령을_정확하게_실행하기|4부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-6부_카운터와_멱등성과_분산_락|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 이 책의 첫 질문에 답해요. 캐시를 지웠는데 왜 옛값이 돌아오는지 순서로 재현하고, 버전을 견줘 막고, 그 방법이 못 막는 것까지 말해요. 인기 키가 사라지는 순간과 서버 안 캐시가 틀리는 순간도 직접 만들어 봐요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-5부_캐시_설계와_데이터_정합성#^rd-16\|16장]] | 무엇을 캐시에 담고 언제 채울까? | 둘째 쓰기가 실패했을 때 남는 것을 말해요 |
| [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]] | DB를 고친 다음 캐시를 지워도 왜 위험할까? | 버전 문지기를 붙이고 그 한계를 시험해요 |
| [[RD-5부_캐시_설계와_데이터_정합성#^rd-18\|18장]] | 인기 대여소의 캐시가 한꺼번에 만료되면? | 요청을 합치고, 실패도 함께 받게 해요 |
| [[RD-5부_캐시_설계와_데이터_정합성#^rd-19\|19장]] | 한 번 더 가까이 저장하면 언제 틀릴까? | 단계마다 더해지는 나이에 한도를 둬요 |

---

## 16장. 무엇을 캐시에 담고 언제 채울까? ^rd-16

### 먼저 답부터

**여러 번 읽히고 조금 늦어도 되는 것을 담아요. 읽을 때 없으면 채우고, 원본을 고친 다음에 지우는 방법(캐시 어사이드)에서 시작해요.**

![[rd-16-1_누가_원본을_다루나.svg]]

- 방법의 이름보다 **누가 원본을 읽고 쓰는지**를 보면 구분돼요.
- 원본과 캐시는 두 곳이라, 둘째 쓰기는 언제든 실패할 수 있어요.
- "성공"이라고 답하기 전에 **원본에 적혔는지**가 업무를 지키는 선이에요.

### 어떤 일이 있었나요

> 승인이 느리다는 불만에, 승인을 Redis에 먼저 적고 DB에는 1초마다 모아서 옮기기로 했어요. 응답은 정말 빨라졌어요. 한 달 뒤 Redis 서버가 재시작한 날, 1초 동안의 승인이 통째로 사라졌어요. 사용자의 화면에는 "대여 성공"이 떠 있었어요.

이 장을 마치면 네 가지 방법을 그림으로 구분하고, 도중에 끊겼을 때 어디에 흔적이 남는지 표로 만들 수 있어요.

### 실험 전에 정해요: 둘째 쓰기를 일부러 끊어요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 원본(MySQL)과 캐시 모두 A/B17이 7:AVAILABLE |
| 할 일 | 승인해서 8:HELD로 바꾸기 |
| 끊는 자리 | 첫째 쓰기가 끝나고 둘째 쓰기를 하기 직전 |
| 기대 결과 | 사용자가 받은 답과 원본이 어긋나지 않기 |
| 있으면 안 되는 일 | "성공"이라고 답했는데 원본에는 없는 승인 |

### 담을 것부터 골라요

| 물어볼 것 | 담아요 | 담지 않아요 |
|---|---|---|
| 채운 뒤 몇 번 더 읽히나 | 여러 번([[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-01\|01장]]의 본전 적중률) | 한 번 읽고 끝 |
| 얼마나 늦어도 되나 | 지도, 대여소 이름 | 승인 여부, 내 잔액 |
| 만드는 데 비싼가 | 집계, 여러 테이블을 엮은 화면 | 기본키로 한 건 |
| 사라져도 다시 만들 수 있나 | 원본에서 다시 읽으면 되는 것 | 여기에만 있는 것 |

### 읽을 때: 누가 원본에 다녀오나

**코드: 앱이 직접 (캐시 어사이드)**

```java src=WhoReads#aside
String key = "lab05:{A:B17}:info";
String seen = redis.get(key);
if (seen == null) {                             // 앱이 알아채고
    seen = fromDb(key);                         // 앱이 읽어서
    redis.setex(key, 30, seen);                 // 앱이 넣어요
}
```

**코드: 읽는 방법을 캐시에 맡기기 (리드 스루)와 미리 새로 읽기**

```java src=WhoReads#through
LoadingCache<String, String> cache = Caffeine.newBuilder()
        .expireAfterWrite(30, TimeUnit.SECONDS)
        // 1초가 지나면 뒤에서 미리 새로 읽어요
        .refreshAfterWrite(1, TimeUnit.SECONDS)
        .build(WhoReads::fromDb);                   // 읽는 방법을 캐시에 맡겨요
String first = cache.get("A:B17");
```

`refreshAfterWrite`는 유효기간이 끝나기 전에 뒤에서 새로 읽어 둬요. 이 책에서는 **선제 재적재**라고 불러요.

![[rd-16-3_미리_새로_읽기.svg]]

기다리는 사람이 없어지는 대신, 1초가 지난 뒤 처음 온 사람은 옛값을 한 번 더 받아요. 아무도 안 읽는 키는 새로 읽지 않아요.

> [!quote]- 실행 기록 원본: 읽기 방법마다 원본을 읽은 횟수
> ```text out=probe/WhoReads
> 캐시 어사이드: 7:AVAILABLE, 원본 조회 1번
> 리드 스루: 7:AVAILABLE, 원본 조회 1번
> 1초 뒤 원본이 8이 됐을 때 바로 받은 값: 7:AVAILABLE (6ms)
> 뒤에서 다 읽은 다음: 8:AVAILABLE, 원본 조회 1번
> ```

### 쓸 때: 두 번째가 실패하면 무엇이 남나

#### 실행 직전: 원본은 고쳤는데 Redis로 가는 길이 끊기면?

앱은 원본에 8을 적는 데 성공했어요. 이제 캐시를 지우거나 새로 쓰려는데 연결이 끊겼어요.

#### 실행 직후: 방법마다 남은 것이 달라요

![[rd-16-2_둘째_쓰기가_실패하면.svg]]

| 순서 | 어긋난 채로 얼마나 가나 | 흔적은 어디에 |
|---|---|---|
| DB 저장, 캐시 지우기 | 유효기간이 끝날 때까지 | 원본에는 8이 있어요. 다시 지울 일을 적어 두면 돼요([[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]]) |
| DB 저장, 캐시 저장 | 같아요 | 같아요 |
| 캐시부터, DB는 실패 | 같아요 | **없던 승인**이 캐시에 보여요. 가장 나빠요 |
| 캐시만, DB는 나중 | 영원히 | **어디에도 없어요** |

그래서 순서는 늘 **원본 먼저**예요. 그리고 어떤 순서로도 둘을 한 번에 바꿀 수는 없어요. 어긋남을 0으로 만드는 것이 아니라, 어긋나도 **유효기간이라는 끝**이 있게 해요.

지우기와 새로 쓰기 가운데서는 지우기가 기본이에요. 두 요청이 거의 함께 고치면 새로 쓰는 순서가 뒤집힐 수 있는데, 지우기는 순서가 바뀌어도 결과가 같아요.

> [!quote]- 코드와 실행 기록 원본: 둘째 쓰기를 끊은 네 방법
> 라이트 비하인드는 캐시와 옮길 줄에만 적고 성공이라고 답해요. 이 실험의 Redis는 저장을 꺼 둔 서버예요.
> ```java src=SecondWrite#behind
> redis.setex(KEY, 60, "8:HELD");                                 // 캐시에 쓰고
> redis.rpush("lab05:{A}:todo", "B17 8 HELD");  // DB에 쓸 일을 줄에 세우고
> String told = "성공";                                            // 바로 답해요
> ```
> ```text out=probe/SecondWrite
> 캐시 어사이드: DB 저장, 캐시 지우기
>    사용자에게: 오류 RedisException
>    원본 8:HELD, 캐시 7:AVAILABLE (남은 시간 60초)
> 라이트 스루: DB 저장, 캐시 저장
>    사용자에게: 오류 RedisException
>    원본 8:HELD, 캐시 7:AVAILABLE (남은 시간 60초)
> 캐시부터 저장, DB 저장 실패
>    사용자에게: 오류 SQLException
>    원본 7:AVAILABLE, 캐시 8:HELD (남은 시간 60초)
> 라이트 비하인드: 캐시 저장, 나중에 DB 저장
>    사용자에게: 성공
>    원본 7:AVAILABLE, 캐시 사라짐, 옮길 줄 사라짐
> ```

### 일부러 깨 봐요: 그래도 나중에 쓰고 싶다면

모아서 쓰는 방법에는 분명한 이점이 있어요. 조회 수를 500번 올리는 일을 원본에는 한 번만 적을 수 있어요.

```java src=Merge#merge
// 요청은 여기까지만
for (int i = 0; i < N; i++) lab.cmd().incr("lab05:{A:S2}:views");
// 모아 둔 것을 꺼내면서 지우고
String sum = lab.cmd().getdel("lab05:{A:S2}:views");
// 한 번에 더해요
db.update("UPDATE view_count SET views = views + ? WHERE station='S2'", sum);
```

**결과: 원본에 쓴 횟수가 500번에서 1번으로**

```text out=probe/Merge
바로 쓰기:   요청 500번에 308ms, 원본에 쓴 횟수 500
모아서 쓰기: 요청 500번에 187ms, 원본에 쓴 횟수 1
```

| 잃어도 되나 | 예 | 방법 |
|---|---|---|
| 몇 초쯤 잃어도 돼요 | 조회 수, 마지막 접속 시각 | 모아서 쓰기 |
| 한 건도 안 돼요 | 승인, 결제, 포인트 | 원본에 바로 쓰기 |

이 코드에도 틈이 있어요. `GETDEL`로 꺼낸 다음 원본에 쓰기 전에 앱이 죽으면 그만큼 사라져요. 잃지 않는 대기열이 필요하면 [[RD-7부_알림과_저장된_메시지#^rd-26|26장]]의 Streams를 봐요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"한 건이라도<br/>잃으면 안 되나?"} -->|네| B["원본에 먼저 쓰기"]
    A -->|아니요| C["라이트 비하인드<br/>잃을 양의 한도를 정하고"]
    B --> D{"읽기가 몰려<br/>첫 사람의 기다림이 문제인가?"}
    D -->|아니요| E["캐시 어사이드<br/>+ 유효기간"]
    D -->|네| F["선제 재적재"]
```

| 방법 | 얻는 것 | 치르는 것 |
|---|---|---|
| 캐시 어사이드 | 단순해요. Redis가 꺼져도 원본으로 갈 수 있어요 | 첫 사람은 기다려요. 채우는 코드가 여기저기 흩어져요 |
| 리드 스루 | 채우는 코드가 한 곳에 모여요 | 캐시 계층(라이브러리)이 필요해요 |
| 라이트 스루 | 쓴 뒤 바로 읽으면 적중이에요 | 안 읽힐 것도 담아요. 둘째 쓰기의 순서를 지켜야 해요 |
| 라이트 비하인드 | 쓰기가 빠르고 합쳐져요 | 잃을 수 있어요. 원본을 직접 읽는 곳은 옛값을 봐요 |
| 선제 재적재 | 기다리는 사람이 없어요 | 안 읽힐 것도 새로 읽을 수 있어요 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SET 키 값 EX 초` | 값과 유효기간을 한 번에 | O(1) | `SET`과 `EXPIRE`로 나누면 사이에 끊길 수 있어요([[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]]) |
| `DEL 키` | 지우기 | 글은 O(1), 큰 자료형은 원소 수만큼 | 큰 값은 `UNLINK`([[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]]) |
| `INCRBY 키 n` | 더하기 | O(1) | 유효기간은 그대로예요 |
| `GETDEL 키` | 꺼내면서 지우기 | O(1) | 꺼낸 뒤 앱이 죽으면 사라져요. 6.2부터 |

### 스스로 확인하기

**핵심 세 문장**

1. 캐시 방법의 이름은 누가 원본을 읽고 쓰는지로 구분해요.
2. 두 곳에 쓰면 둘째가 실패할 수 있으니, 원본에 먼저 쓰고 캐시에는 유효기간을 둬요.
3. 나중에 쓰는 방법은 빠르지만, 성공이라 답한 것을 잃을 수 있어요.

**직접 바꿔 볼 과제**: `SecondWrite`의 라이트 비하인드에서 Redis를 끄기 전에 줄에 선 일을 DB로 옮기는 코드를 넣어 보세요. 옮기는 **도중**에 꺼지면 무엇이 남나요? [[RD_연습문제#^ex-16|연습문제 16]] · [[RD_연습문제_해설#^sol-16|해설 16]]

**면접 질문**: "캐시를 쓰는 방법들을 비교하고, 왜 대개 캐시 어사이드로 시작하나요?" [[RD_면접_질문#^iv-16|면접 질문 16]]

- 꼬리 질문: 원본을 고친 뒤 캐시를 지우지 말고 새 값으로 바꾸면 안 되나요?

**다음 장으로 넘어갈 기준**: 여러분의 캐시 하나를 골라 "둘째 쓰기가 실패하면"의 줄을 채우면 돼요. 그런데 둘째 쓰기까지 **모두 성공해도** 옛값이 돌아올 수 있어요.

### 출처

- 캐시 어사이드와 유효기간을 고르는 법: [Redis, Eviction과 캐시로 쓰기](https://redis.io/docs/latest/develop/reference/eviction/)
- 새로 읽는 동안 옛값을 주는 동작: [Caffeine, Refresh](https://github.com/ben-manes/caffeine/wiki/Refresh)
- 직접 실행: `ch16.SecondWrite`, `ch16.WhoReads`, `ch16.Merge`. **증거의 수준**: MySQL 8.4.13과 Redis 8.2.13. 연결은 실습의 가짜 길을 끊어서 만들었어요. 모아서 쓰기의 시간은 한 컴퓨터 안의 값이에요.

---

## 17장. DB를 고친 다음 캐시를 지워도 왜 위험할까? ^rd-17

### 먼저 답부터

**지우기 전에 옛값을 읽어 둔 요청이 지운 다음에 저장하기 때문이에요. 저장할 때 "지금까지 본 가장 새 버전"과 견주면 늦은 옛값을 거절할 수 있어요.**

![[rd-17-1_지운_뒤에_온_옛값.svg]]

- 지우기는 **그 순간 Redis에 있는 것만** 없애요. 다른 서버의 메모리에 든 7은 못 지워요.
- 순서를 뒤집거나 한 번 더 지우면 드물어질 뿐, 없어지지 않아요.
- 지도의 옛값은 **참을 수 있는 늦음**이고, 옛값으로 승인되는 것은 **있어서는 안 되는 일**이에요.

### 어떤 일이 있었나요

> 승인이 끝나면 캐시를 지우도록 만들었고, 로그에도 삭제 기록이 남았어요. 그런데 가끔 이미 나간 자전거가 지도에 30초 동안 "빌릴 수 있음"으로 떴어요. [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00|00장]]에서 이 장면을 명령으로 흉내 냈어요. 이제 진짜 DB와 앱으로 재현하고 고쳐요.

이 장을 마치면 옛값이 돌아오는 순서를 고정해 재현하고, 버전 문지기를 붙이고, 그 문지기가 속는 경우 다섯 가지를 말할 수 있어요.

### 실험 전에 정해요: 있어서는 안 되는 일을 둘로 나눠요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 원본 세 줄: A/B17, A/B18, B/B17 모두 7:AVAILABLE |
| 고정할 순서 | 조회가 7을 읽고 멈춤, 승인이 8을 커밋, 무효화, 조회가 이어서 저장 |
| 드물어야 하는 일 | 지도에 옛값이 잠시 보임. 최대 30초 |
| **절대 있으면 안 되는 일** | 옛값을 보고 누른 승인이 통과됨 |

### 원본의 조건이 마지막 문이에요

캐시를 고치기 전에 더 중요한 것부터 확인해요. 옛 화면을 보고 승인을 눌러도 원본이 막아야 해요.

**코드: 내가 본 것이 그대로일 때만 바꾸기**

```java src=Bikes#approve
/** 내가 본 버전이 그대로이고 빌릴 수 있을 때만 바꿔요. 바꾼 행의 수를 돌려줘요. */
public static int approve(Connection c, String tenant, String bike, int seen)
        throws SQLException {
    return Db.update(c, """
            UPDATE bike
            SET bike_state = 'HELD', version_no = version_no + 1
            WHERE tenant_id = ? AND bike_id = ?
              AND bike_state = 'AVAILABLE' AND version_no = ?
            """, tenant, bike, seen);
}
```

버전 7을 본 두 요청이 동시에 눌렀어요. 한 요청은 1행, 다른 요청은 0행을 바꿨어요.

```text out=probe/TwoApprovals
두 요청이 바꾼 행: [0, 1]
[A/B17 8:HELD, A/B18 7:AVAILABLE, B/B17 7:AVAILABLE]
```

이 조건이 있으면 캐시가 아무리 틀려도 자전거 한 대가 두 번 나가지 않아요. **캐시는 화면을 위한 것이고, 판정은 원본이 해요.** 아래의 모든 기법은 화면을 덜 틀리게 하려는 거예요.

### 지우는 순서를 바꿔도 남아요

#### 실행 직전: 먼저 지우고 고치면 괜찮을까요?

"고친 다음 지우기"가 문제라면 "지운 다음 고치기"는 어떨까요?

#### 실행 직후: 두 순서 모두 원본 8, 캐시 7이에요

```text out=probe/LateFill
고친 다음에 지우기
   지운 키 0개, 원본 8:HELD, 캐시 7:AVAILABLE
먼저 지우고 고치기
   원본 8:HELD, 캐시 7:AVAILABLE
옛 화면을 보고 승인을 눌러도
   원본이 바꾼 행: 0
```

![[rd-17-2_먼저_지워도_남아요.svg]]

먼저 지우면 원본이 바뀌기 전까지의 **모든** 조회가 옛값을 채워요. 틈이 더 넓어요. 그래서 고친 다음에 지우는 쪽이 기본이에요.

300대를 조회와 변경이 뒤섞인 채 두드려 봤어요. 조회는 읽고 나서 최대 0.1초 멈췄다가 저장해요.

![[rd-17-3_옛값이_남은_자전거.svg]]

"잠시 뒤 한 번 더 지우기"는 그 시간보다 더 늦은 저장을 놓쳐요. 얼마나 기다려야 하는지는 **가장 느린 조회**가 정하는데, 그 끝을 알 수 없어요.

> [!quote]- 실행 기록 원본: 세 방법으로 300대 두드리기
> 조회와 변경 사이의 멈춤을 일부러 늘렸어요. 실제 서비스의 비율이 아니에요.
> ```text out=probe/Storm
> 방법                       원본보다 옛것이 남은 캐시
> 고치고 지우기                  300대 가운데 71대
> 50ms 뒤 한 번 더 지우기         300대 가운데 7대
> 버전을 견주기(guard)           300대 가운데 0대
> ```

### 버전을 견주면 늦은 옛값이 거절돼요

[[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]]에서 읽은 `guard.lua`를 세워요. 키가 둘이에요.

| 키 | 담는 것 | 유효기간 |
|---|---|---|
| `lab05:{A:B17}:rev` | 지금까지 본 가장 새 버전. 예: `8` | 없음 |
| `lab05:{A:B17}:snap` | 화면에 보여 줄 값. 예: `8:HELD` | 30초 |

![[rd-17-4_버전을_기억하면.svg]]

앞 그림과 순서가 똑같아요. 다른 것은 `DEL` 대신 `advance 8`이 **흔적을 남긴다**는 점이에요. 늦은 7은 그 흔적과 견줘져 `STALE`이 돼요.

**코드: 부르는 자리가 정해져 있어요**

```java src=Guard#guard
/** 처음 채우거나 복구할 때만 불러요. 조회하는 길에서는 부르지 않아요. */
public String seed(String tenant, String bike, int version) {
    return call(tenant, bike, "seed", version);
}
/** 원본의 변경이 확정된 뒤에 불러요. */
public String advance(String tenant, String bike, int version) {
    return call(tenant, bike, "advance", version);
}
/** 조회가 원본에서 읽은 것을 저장해요. */
public String fill(String tenant, String bike, Bikes.Snap s) {
    return call(tenant, bike, "fill", s.version(), s.state());
}

/** 두 키를 한 번에 읽고, 버전이 맞을 때만 적중으로 쳐요. 아니면 null이에요. */
public String read(String tenant, String bike) {
    var two = redis.mget(rev(tenant, bike), snap(tenant, bike));
    if (!two.stream().allMatch(KeyValue::hasValue)) return null;
    String version = two.get(0).getValue(), body = two.get(1).getValue();
    return body.startsWith(version + ":") ? body : null;
}
```

`read`를 보세요. 스냅샷만 있다고 적중이 아니에요. 두 키를 **한 번에** 읽어 버전이 맞을 때만 믿어요.

> [!note]- 직접 확인: 중복, 역순, 다른 내용, 앞선 버전
> 같은 소식이 두 번 와도 유효기간이 늘지 않는 것까지 확인해요. 늘어나면 같은 값이 영원히 살 수 있어요.
> ```text out=probe/GuardCases
> A03 새 버전을 본 뒤에 늦은 7이 오면
>    advance 8              → ADVANCED
>    fill 7:AVAILABLE       → STALE
>    fill 8:HELD            → FILLED
>    화면이 보는 값: 8:HELD
> A04 중복, 역순, 다른 본문, 앞선 버전
>    advance 8 한 번 더        → UNCHANGED
>    fill 8:HELD 한 번 더      → UNCHANGED
>    advance 7              → STALE
>    fill 8:AVAILABLE       → CONFLICT
>    fill 9:AVAILABLE       → AHEAD
>    값 8:HELD, 끝나는 시각이 그대로인가: true
> A05 버전 기억만 사라지면
>    남은 스냅샷 8:HELD, 화면이 보는 값 null
>    fill 7:AVAILABLE       → NEED_REBUILD
> A06 원본은 9인데 변경 소식이 아직 안 왔으면
>    fill 8:HELD            → FILLED
>    원본 9:AVAILABLE, 화면이 보는 값 8:HELD
>    옛 화면으로 승인: 바꾼 행 0
>    늦게 온 advance 9         → ADVANCED
>    fill                   → FILLED
>    화면이 보는 값: 9:AVAILABLE
> ```

이 문지기에게는 전제가 있어요. 상태를 바꿀 때마다 원본의 버전이 **반드시 올라가고**, 한 번 쓴 버전을 다시 쓰지 않아야 해요. 손으로 `UPDATE`하면서 버전을 안 올리면 같은 버전에 다른 내용이 생기고, 그때 문지기는 `CONFLICT`로 알려 줘요.

### 일부러 깨 봐요: 문지기가 속는 경우

![[rd-17-5_문지기가_모르는_것.svg]]

| 무슨 일 | 왜 못 막나 | 준비할 것 |
|---|---|---|
| 변경 소식이 늦거나 사라짐 | 새 버전이 있는 줄 몰라요 | 보낼 소식을 원본과 함께 저장([[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]]), 유효기간, 주기적인 대조 |
| 버전 기억이 축출되거나 지워짐 | 견줄 상대가 없어요 | `NEED_REBUILD`로 거절하고 원본에서 다시. 캐시와 정책이 다른 서버에([[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]]) |
| 복제본이나 백업으로 옛날로 돌아감 | 두 키가 **함께** 옛것이라 서로 맞아요 | 장애 조치나 복구 뒤에는 통째로 비우고 원본에서([[RD-9부_기록을_보존하고_복원하기#^rd-33\|33장]], [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]]) |
| 원본의 버전을 다시 씀 | 새 7과 옛 7을 구별 못 해요 | 자전거를 지웠다 다시 만들면 키에 세대를 넣기 |
| 자전거가 계속 늘어남 | `rev`는 저절로 안 사라져요 | 없어진 자전거의 `rev`를 언제 지울지 정하기 |

첫째 경우를 실제로 만들어 봤어요. 원본은 9인데 `advance 9`가 아직이면 늦은 8이 그대로 저장돼요. **그래도 옛 화면으로 누른 승인은 0행**이었어요. 소식이 도착하자 9로 맞춰졌어요.

#### 버전 기억을 다시 세우는 동안에도 승인은 계속돼요

![[rd-17-6_다시_세우는_동안.svg]]

복구가 7을 읽고 심으려는 사이 승인이 8을 만들었어요. 그 소식은 심기 전에 와서 버려졌어요. 7을 심은 채로 두면 앞으로 늦은 7을 모두 받아 줘요. **심은 다음에 원본을 한 번 더 읽어** 그사이의 변경을 따라잡아야 해요.

> [!quote]- 코드와 실행 기록 원본: 한 번만 읽을 때와 다시 읽을 때
> ```java src=Rebuild#rebuild
> var base = bikes.read("A", "B17");                          // 복구가 7을 읽었어요
> bikes.approve("A", "B17", 7);  // 그사이 승인. 원본은 8
> String lost = guard.advance("A", "B17", 8);  // 소식이 왔지만 심기 전이에요
> guard.seed("A", "B17", base.version());                     // 이제 7을 심어요
> if (again) {
>     var now = bikes.read("A", "B17");  // 심은 다음에 다시 읽어서
>     guard.advance("A", "B17", now.version());  // 그사이 바뀐 만큼 올려요
> }
> ```
> ```text out=probe/Rebuild
> 한 번 읽고 심기만 하면
>    심기 전에 온 advance 8: NEED_REBUILD
>    늦은 7의 저장: FILLED
>    원본 8:HELD, 화면이 보는 값 7:AVAILABLE
> 심은 다음에 원본을 한 번 더 확인하면
>    심기 전에 온 advance 8: NEED_REBUILD
>    늦은 7의 저장: STALE
>    원본 8:HELD, 화면이 보는 값 null
> ```

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"옛값이 유효기간만큼<br/>보여도 되나?"} -->|네| B["고친 다음 지우기<br/>+ 짧은 유효기간"]
    A -->|아니요| C{"원본에<br/>버전이 있나?"}
    C -->|네| D["버전을 견주어 저장<br/>rev + snap"]
    C -->|아니요| E["원본에 버전 칸부터 더하기"]
    B --> F["승인은 언제나 원본의 조건으로"]
    D --> F
```

| 방법 | 옛값이 남을 수 있는 시간 | 비용 |
|---|---|---|
| 유효기간만 | 유효기간 | 거의 없음 |
| 고치고 지우기 | 드물게, 유효기간까지 | 지우기 실패를 다시 할 장치 |
| 버전 견주기 | 소식이 도착할 때까지 | 키 하나 더, 스크립트, 복구 절차 |
| 캐시를 안 거치기 | 0 | 원본의 부하 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `MGET rev snap` | 두 키를 한 순간에 읽기 | O(키 수) | `GET` 두 번이면 사이에 바뀔 수 있어요 |
| `EVALSHA guard …` | 견주고 저장하기 | O(1) 명령 몇 개 | 두 키가 같은 슬롯이어야 해요. `{A:B17}`([[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]]) |
| `DEL snap` | 화면 값만 지우기 | O(1) | `rev`까지 지우면 견줄 상대가 없어져요 |

동시성 교재의 [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31|31장]]은 값 안에 번호를 함께 담는 방법을 썼어요. 키가 하나라 단순하지만, 유효기간이 끝나면 번호도 함께 사라져 늦은 값을 못 막아요. 여기서는 번호를 따로 두어 그 틈을 메웠고, 대신 치울 키가 하나 늘었어요.

### 스스로 확인하기

**핵심 세 문장**

1. 지우기는 이미 읽어 간 옛값을 막지 못하고, 순서를 바꿔도 마찬가지예요.
2. 본 버전을 따로 기억해 견주면 늦은 옛값을 거절할 수 있어요.
3. 버전 기억이 틀리면 문지기도 틀리니, 승인은 언제나 원본의 조건이 정해요.

**직접 바꿔 볼 과제**: `Storm`에서 조회가 멈추는 시간을 최대 100ms에서 40ms로 줄여 보세요. "50ms 뒤 한 번 더 지우기"는 몇 대가 되나요? 그 결과를 믿고 배포해도 될까요? [[RD_연습문제#^ex-17|연습문제 17]] · [[RD_연습문제_해설#^sol-17|해설 17]]

**면접 질문**: "DB를 고치고 캐시를 지웠는데도 옛값이 보이는 까닭과 해결 방법을 설명해 주세요." [[RD_면접_질문#^iv-17|면접 질문 17]]

- 꼬리 질문: 버전 키가 메모리 부족으로 사라지면 어떻게 되나요?

**다음 장으로 넘어갈 기준**: 조회와 승인이 엇갈리는 순서를 종이에 그리고, 문지기가 못 막는 경우를 두 가지 말하면 돼요. 이번에는 값이 틀린 것이 아니라 **사라진 순간**이 문제예요.

### 출처

- 실습의 계약과 `guard.lua`: 이 책의 `_실습/standalone/scripts/guard.lua`
- 스크립트가 끼어들기 없이 실행되는 것: [Redis, Scripting with Lua](https://redis.io/docs/latest/develop/programmability/eval-intro/)
- 두 키를 함께 읽기: [Redis, MGET](https://redis.io/docs/latest/commands/mget/)
- 직접 실행: `ch17.LateFill`, `ch17.TwoApprovals`, `ch17.GuardCases`, `ch17.Rebuild`, `ch17.Storm`. 시나리오 [[RD_검증_기록과_참고자료#^a02|A02]], [[RD_검증_기록과_참고자료#^a03|A03]], [[RD_검증_기록과_참고자료#^a04|A04]], [[RD_검증_기록과_참고자료#^a05|A05]], [[RD_검증_기록과_참고자료#^a06|A06]]. **증거의 수준**: MySQL 8.4.13과 Redis 8.2.13. 순서를 코드로 고정한 재현과, 무작위로 섞은 한 번의 부하예요. 백업 복구는 [[RD-9부_기록을_보존하고_복원하기#^rd-33|33장]]에서 확인해요.

---

## 18장. 인기 대여소의 캐시가 한꺼번에 만료되면? ^rd-18

### 먼저 답부터

**그 순간의 모든 요청이 원본으로 몰려요. 같은 키의 요청은 하나로 합치고, 여러 키의 만료는 흩뜨리고, 옛값을 잠시 보여 주며 버텨요.**

![[rd-18-1_백_명이_한꺼번에.svg]]

- 이것을 **캐시 쇄도**(cache stampede)라고 해요. 적중률이 99%여도 한순간에 일어나요.
- 합칠 때는 성공보다 **실패했을 때** 어떻게 되는지를 먼저 정해요.
- 기다림에는 한도가 있어야 해요. 한도가 없으면 원본의 고장이 앱의 고장이 돼요.

### 어떤 일이 있었나요

> 출근 시간, 강남역 대여소의 캐시가 만료됐어요. 0.05초 걸리는 쿼리 하나면 될 일인데, 그사이 들어온 100명이 저마다 쿼리를 보냈어요. DB 연결 풀이 바닥났고, 강남역과 상관없는 요청까지 줄줄이 실패했어요.

이 장을 마치면 세 가지 몰림을 구분하고, 각각에 맞는 방법을 고르고, 원본이 고장 났을 때의 답까지 정할 수 있어요.

### 실험 전에 정해요: 정말 겹치게 만들어요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 인기 대여소 S1의 캐시가 막 사라짐 |
| 겹치게 하기 | 첫 원본 조회를 붙잡아 두고, 100명이 모두 도착한 뒤에 풀어요 |
| 재는 것 | 원본을 읽은 횟수, 가장 늦은 답, 모두 끝나기까지 |
| 있으면 안 되는 일 | 끝없이 기다리는 요청. 겹치지 않았는데 "합쳐졌다"고 적기 |

### 몰림은 세 가지예요

| 이름 | 무엇이 | 막는 방법 |
|---|---|---|
| 한 키에 몰림 | 인기 키 하나가 사라짐 | 요청 합치기 |
| 한순간에 몰림 | 같은 때 채운 여러 키가 함께 끝남 | 유효기간 흩뜨리기 |
| 없는 것에 몰림 | 원본에도 없어 캐시에 안 남음 | "없음"도 짧게 적기 |

### 같은 키는 한 명만 다녀와요

#### 실행 직전: 100명이 물으면 원본은 몇 번 읽힐까요?

캐시 어사이드 코드([[RD-5부_캐시_설계와_데이터_정합성#^rd-16|16장]])를 그대로 100명이 함께 불러요.

#### 실행 직후: 100번이 1번이 됐어요

맨 위 그림의 숫자가 그 결과예요. 합치기를 **요청 병합**(single flight)이라고도 해요.

**코드: 한 명이 읽고, 나머지는 그 답을 함께 받기**

```java src=SingleFlight#flight
private final Map<String, CompletableFuture<T>> going = new ConcurrentHashMap<>();
private final Executor readers;  // 원본을 읽는 일꾼. 수가 곧 원본의 한도예요
public SingleFlight(Executor readers) { this.readers = readers; }

public T get(String key, Supplier<T> load, long waitMs) throws Exception {
    var mine = new CompletableFuture<T>();
    var first = going.putIfAbsent(key, mine);
    if (first == null) {                              // 내가 첫 요청이에요
        readers.execute(() -> {  // 부른 사람이 떠나도 읽기는 이어져요
            try { mine.complete(load.get()); }
            // 실패도 함께 받아요
            catch (Throwable t) { mine.completeExceptionally(t); }
            finally { going.remove(key, mine); }  // 끝나면 다음 요청은 새로 읽어요
        });
        first = mine;
    }
    return first.get(waitMs, TimeUnit.MILLISECONDS);  // 끝없이 기다리지 않아요
}
```

| 넣은 것 | 까닭 |
|---|---|
| 읽는 일을 따로 있는 일꾼에게 | 첫 사람이 화면을 닫아도 읽기가 이어져요. 일꾼의 수가 원본을 읽는 한도예요 |
| 실패도 함께 받기 | 아래에서 봐요 |
| 끝나면 지우기 | 안 지우면 옛 답을 계속 나눠 줘요 |
| 기다림의 한도 | 원본이 멈춰도 요청은 돌아가요 |

서버가 두 대면 원본을 두 번 읽어요. 대개는 **서버 수만큼**이면 충분해요. 원본이 아주 무거울 때만 Redis에 "내가 읽는 중" 표시를 더해요.

> [!note]- 더 깊이: 여러 서버 가운데 한 대만 읽게 하기
> ```java src=Stampede#across
> /** 여러 서버 가운데 하나만 읽어요. 표시를 못 잡았으면 남이 채운 값을 기다려요. */
> static String oneAcrossServers(RedisCommands<String, String> redis, String key) {
>     String me = UUID.randomUUID().toString(), sign = key + ":loading";
>     if ("OK".equals(redis.set(sign, me, SetArgs.Builder.nx().px(3000)))) {
>         String v = fromDb();
>         redis.setex(key, 30, v);  // 표시는 3초 뒤 저절로 사라져요
>         return v;
>     }
>     for (int i = 0; i < 40; i++) {
>         pause(25);
>         String v = redis.get(key);
>         if (v != null) return v;
>     }
>     // 기다림에도 끝이 있어요
>     throw new IllegalStateException("지금은 보여 줄 수 없어요");
> }
> ```
> 표시를 잡은 서버가 죽으면 3초 뒤 표시가 저절로 사라져요. 그사이 다른 서버는 1초까지만 기다리다 포기해요. 이 표시는 **헛일을 줄이는 락**이라, 두 서버가 함께 읽게 되더라도 틀리지 않아요. 틀리면 안 되는 락은 [[RD-6부_카운터와_멱등성과_분산_락#^rd-22|22장]]에서 따로 다뤄요.
>
> 실험에서 서버 두 대는 한 프로세스 안에 따로 만든 두 벌이에요.
> ```text out=probe/Stampede
> 방법                                    원본 조회  가장 늦은 답
> 저마다 읽기                                100번    166ms
> 서버 1대, 요청 합치기                           1번    154ms
> 서버 2대, 저마다 합치기                          2번    153ms
> 서버 2대, Redis 표시까지                       1번    186ms
> ```

### 실패했을 때가 더 중요해요

![[rd-18-2_실패도_함께_받아요.svg]]

Caffeine의 `get(키, 읽는 법)`도 요청을 합쳐 줘요. 그런데 읽기가 **실패하면** 기다리던 다음 사람이 이어서 또 시도해요. 0.2초짜리 실패가 20번 줄을 서서 마지막 사람은 4초를 기다렸어요. 원본이 아플 때 가장 오래 기다리게 되는 셈이에요.

> [!quote]- 실행 기록 원본: 원본이 실패할 때 20명
> 마지막 줄은 첫 사람이 떠난 뒤에도 읽기가 이어져, 둘째 사람이 새로 읽지 않고 그 답을 받은 것이에요.
> ```text out=probe/LeaderFails
> 방법                                원본 조회     모두 끝나기  받은 답
> Caffeine의 get(키, 읽는 법)             20번     4,022ms  [오류 IllegalStateException]
> 실패도 함께 받기                           1번       207ms  [오류 IllegalStateException]
> 0.1초만 기다리기                          1번       103ms  [오류 TimeoutException]
> 첫 사람이 떠난 뒤 둘째 사람: 8:HELD
> ```

### 여러 키의 끝을 흩뜨려요

![[rd-18-3_한꺼번에와_흩뜨려서.svg]]

대여소 5천 곳을 한꺼번에 채우고 모두 2초를 줬더니, 끝날 때도 한꺼번에였어요. 저마다 0~2초를 더하니 가장 몰린 순간이 8분의 1로 줄었어요.

```java src=SameMoment#jitter
long base = 2000;
ttl[i] = spread ? base + rnd.nextLong(base) : base;  // 2~4초 사이로 흩뜨려요
```

얼마나 흩뜨릴지는 원본이 버티는 양으로 정해요. 5천 곳을 1초에 500곳까지 읽을 수 있다면 10초에 걸쳐 흩뜨려야 해요. 유효기간의 10%를 더하는 관례가 늘 맞지는 않아요.

> [!quote]- 실행 기록 원본: 0.2초마다 다시 읽은 수
> ```text out=probe/SameMoment
> 모두 2초면: 0.2초에 가장 많이 다시 읽은 수 4,245곳
>    [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4245, 755, 0, 0, 0, 0, 0, 0, 0, 0, 0]
> 2~4초로 흩뜨리면: 0.2초에 가장 많이 다시 읽은 수 533곳
>    [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 436, 492, 533, 515, 456, 519, 477, 505, 506, 467, 94]
> ```

### 없는 것도 짧게 적어 둬요

```java src=NoSuchStation#none
static final String NONE = "∅";  // 진짜 값으로는 나올 수 없는 표시
static String find(RedisCommands<String, String> redis, String id,
                   boolean rememberNone) {
    String key = "lab05:{A:" + id + "}:info", v = redis.get(key);
    if (v != null) return v.equals(NONE) ? null : v;
    db.incrementAndGet();
    v = table.get(id);
    if (v != null) redis.setex(key, 30, v);
    else if (rememberNone) redis.setex(key, 3, NONE);         // 훨씬 짧게
    return v;
}
```

**결과: 같은 번호는 막고, 매번 다른 번호는 못 막아요**

```text out=probe/NoSuchStation
없는 S999를 1,000번: 원본 조회 1,000번
"없음"을 3초 적어 두면: 원본 조회 1번
S999를 새로 열었는데: null
만들면서 지우면: 7
매번 다른 가짜 번호 1,000개: 원본 조회 1,000번, 늘어난 키 1,000개
```

없는 번호를 천 번 물으니 원본도 천 번 읽었어요. "없음"을 3초 적어 두니 한 번이에요. 두 가지를 조심해요.

| 함정 | 막는 방법 |
|---|---|
| 새로 만들었는데 계속 "없음"으로 보여요 | 만들 때 그 키를 지워요. 유효기간을 아주 짧게 |
| 매번 다른 가짜 번호로 물어요 | 적어 둬도 소용없고 키만 늘어요. 번호의 모양부터 검사하고, 필요하면 Bloom 필터([[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]])나 횟수 제한([[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]]) |

### 일부러 깨 봐요: 원본이 멈추면 무엇을 보여 줄까요

![[rd-18-4_신선한_기간과_버리는_기간.svg]]

값 안에 "신선한 시각의 끝"을 적고, Redis의 유효기간은 더 길게 둬요. 신선한 기간이 끝나면 **옛값을 바로 주면서** 한 명만 뒤에서 새로 읽어요.

```java src=ServeOld#old
/** 값은 "신선한 시각의 끝|본문"이에요. 키의 유효기간은 그보다 길어요. */
static String read(RedisCommands<String, String> redis, String key,
                   long freshMs, long keepMs) {
    String v = redis.get(key);
    // 정말 없으면 기다려요
    if (v == null) return store(redis, key, freshMs, keepMs);
    long until = Long.parseLong(v.substring(0, v.indexOf('|')));
    var onlyOne = SetArgs.Builder.nx().px(1000);
    if (System.currentTimeMillis() > until
            && "OK".equals(redis.set(key + ":loading", "1", onlyOne)))
        // 한 명만 뒤에서
        back.execute(() -> told(() -> store(redis, key, freshMs, keepMs)));
    return v.substring(v.indexOf('|') + 1);  // 모두 바로 답을 받아요
}
```

**결과: 옛값으로 버티다가 한도에서 멈춰요**

```text out=probe/ServeOld
끝난 직후 100명: 받은 값 [7], 가장 늦은 답 66ms, 원본 조회 1번
뒤에서 다 읽은 다음: 8
원본이 멈춘 뒤 0.6초: 8
마지막 한도 3초가 지나면: 오류 IllegalStateException
```

100명이 기다리지 않고 7을 받았고, 뒤에서 한 번만 읽었어요. 원본이 멈춰도 3초의 한도까지는 화면이 버텼어요. 한도를 넘으면 오류예요. **영원히 옛값을 보여 주지는 않아요.** 화면에는 "10초 전 기준"처럼 나이를 함께 보여 주세요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"무엇이 몰리나?"} -->|인기 키 하나| B["요청 합치기<br/>+ 실패 나눠 받기 + 한도"]
    A -->|여러 키가 한순간에| C["유효기간 흩뜨리기"]
    A -->|없는 번호| D["모양 검사 + 짧은 없음"]
    B --> E{"첫 사람도<br/>기다리면 안 되나?"}
    E -->|네| F["옛값을 주고 뒤에서 새로 읽기"]
    E -->|아니요| G["여기서 멈추기"]
```

| 방법 | 줄이는 것 | 남는 위험 |
|---|---|---|
| 요청 합치기 | 한 서버 안의 겹친 조회 | 서버 수만큼은 가요 |
| 흩뜨리기 | 한순간의 몰림 | 전체 조회 수는 그대로예요 |
| 짧은 "없음" | 같은 없는 번호 | 새로 생긴 것이 잠시 안 보여요 |
| 옛값 주기 | 기다림 | 화면이 늦어요. 판정에는 못 써요 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SET 표시 이름 NX PX 3000` | 없을 때만 표시 잡기 | O(1) | 유효기간이 없으면 서버가 죽었을 때 영영 남아요 |
| `PSETEX 키 밀리초 값` | 밀리초 유효기간으로 저장 | O(1) | `SET … PX`와 같아요. 새 코드는 `SET`으로 |

모든 방법의 바탕은 **원본으로 가는 수의 한도**예요. Redis가 통째로 비거나 꺼지면([[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]) 합치기만으로는 부족해요.

### 스스로 확인하기

**핵심 세 문장**

1. 인기 키 하나, 같은 때의 여러 키, 없는 키는 서로 다른 몰림이에요.
2. 요청을 합칠 때는 실패를 함께 받게 하고 기다림의 한도를 둬요.
3. 신선한 기간과 버리는 기간을 나누면 원본이 멈춰도 잠시 버텨요.

**직접 바꿔 볼 과제**: `Stampede`에서 표시의 유효기간을 3초에서 20ms로 줄이고, 60ms 늦게 묻는 셋째 서버를 더해 보세요. 원본을 몇 번 읽나요? 왜 그래도 답은 맞나요? [[RD_연습문제#^ex-18|연습문제 18]] · [[RD_연습문제_해설#^sol-18|해설 18]]

**면접 질문**: "캐시 쇄도가 무엇이고 어떻게 막나요?" [[RD_면접_질문#^iv-18|면접 질문 18]]

- 꼬리 질문: 요청을 합쳤는데 첫 요청이 실패하면 나머지는 어떻게 되나요?

**다음 장으로 넘어갈 기준**: 여러분의 인기 키 하나를 골라 합치기, 한도, 실패했을 때의 답을 정하면 돼요. 이 장의 합치기는 서버 안에서 했어요. 값까지 서버 안에 두면 어떨까요?

### 출처

- 같은 키를 한 번만 읽는 것과 실패했을 때의 동작: [Caffeine, Population](https://github.com/ben-manes/caffeine/wiki/Population)
- 없을 때만 저장하는 표시: [Redis, SET](https://redis.io/docs/latest/commands/set/)
- 직접 실행: `ch18.Stampede`, `ch18.LeaderFails`, `ch18.SameMoment`, `ch18.NoSuchStation`, `ch18.ServeOld`. 시나리오 [[RD_검증_기록과_참고자료#^e06|E06]]. **증거의 수준**: 원본은 0.05~0.3초 걸리는 가짜 함수예요. 볼 것은 시간이 아니라 원본을 읽은 횟수예요.

---

## 19장. 한 번 더 가까이 저장하면 언제 틀릴까? ^rd-19

### 먼저 답부터

**남이 바꾼 소식을 못 들었을 때 틀려요. 소식, 다시 이을 때 비우기, 원본을 읽은 시각부터 센 한도를 함께 써요.**

![[rd-19-1_세_단계와_비용.svg]]

- 서버 안 캐시는 네트워크를 안 거쳐 가장 빠르지만, **다른 서버가 지울 수 없어요.**
- 단계마다 유효기간을 따로 주면 값의 나이는 **더해져요.**
- 소식은 놓칠 수 있으니, 나이의 한도가 마지막 안전망이에요.

### 어떤 일이 있었나요

> 대여소 이름과 상태를 Caffeine에 5초, Redis에 30초 담았어요. "아무리 늦어도 30초"라고 화면에 적었어요. 그런데 35초 전 상태가 보인다는 제보가 왔어요. 게다가 서버 세 대가 저마다 다른 상태를 보여 줘서, 새로 고칠 때마다 자전거가 나타났다 사라졌어요.

이 장을 마치면 세 단계 캐시의 최대 나이를 계산하고, 소식을 놓친 서버가 스스로 회복하게 만들 수 있어요.

### 실험 전에 정해요: 서버 두 대가 서로의 메모리를 못 봐요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 서버 A와 B 모두 서버 안에 7:AVAILABLE |
| 할 일 | 원본을 8로 바꾸고, Redis를 지우고, 방송하기. B의 구독은 끊어 둬요 |
| 기대 결과 | A는 바로 8. B는 다시 이은 뒤 8 |
| 있으면 안 되는 일 | 한도(여기서는 원본에서 읽은 뒤 30초)를 넘은 값을 보여 주기 |

### 왜 한 단계를 더 두나

| 자리 | 한 번 읽는 비용 | 어울리는 것 |
|---|---|---|
| 서버 안(Caffeine) | 네트워크 없음. 객체 그대로 | 아주 자주 읽히고 거의 안 바뀌는 것. 수천~수만 개 |
| Redis | 왕복 한 번과 글을 객체로 바꾸는 일 | 여러 서버가 함께 쓸 것 |
| 원본 | 쿼리 | 판정, 그리고 위에 없는 것 |

**코드: 위에서부터 찾고, 돌아오면서 채우기**

```java src=TwoLevel#read
String read(String key, Supplier<Object> source) {
    String v = near.getIfPresent(key);                       // 1. 내 서버 안
    if (v != null) { hitNear++; return v; }
    v = redis.get(key);  // 2. 함께 쓰는 Redis
    if (v != null) hitShared++;
    else {
        hitSource++;
        long readAt = System.currentTimeMillis();  // 읽기 "전" 시각이에요
        v = readAt + "|" + source.get();  // 3. 원본. 시각을 함께 적어요
        redis.psetex(key, sharedMs, v);
    }
    near.put(key, v);
    return v;
}
```

100번을 읽는 동안 A는 99번을 서버 안에서 답했고, B는 A가 채워 둔 Redis에서 한 번 가져온 뒤 99번을 서버 안에서 답했어요.

Redis로 충분히 빠르다면 이 단계를 두지 마세요. 맞출 것이 하나 줄어요.

### 소식을 놓친 서버는 옛값을 들고 있어요

#### 실행 직전: 방송을 못 들은 B는 무엇을 보여 줄까요?

원본도 Redis도 새 값이 됐어요. 남은 것은 B의 서버 안에 든 7이에요.

#### 실행 직후: B만 7이에요

![[rd-19-2_소식을_놓친_서버.svg]]

Redis의 **Pub/Sub**는 지금 듣고 있는 연결에만 전하는 방송이에요([[RD-7부_알림과_저장된_메시지#^rd-24|24장]]). 끊겼던 서버에게 나중에 다시 말해 주지 않아요.

**코드: 먼저 듣기 시작하고, 그다음에 비우기**

```java src=Levels#listen
static AutoCloseable listen(Lab lab, TwoLevel server) {
    var radio = lab.client().connectPubSub();
    radio.addListener(new RedisPubSubAdapter<>() {
        @Override public void message(String channel, String key) {
            server.near.invalidate(key);
        }
    });
    radio.sync().subscribe(NEWS);        // 먼저 듣기 시작하고
    server.near.invalidateAll();  // 그다음 비워요. 못 들은 것이 무엇인지 모르니까요
    return radio;
}
```

순서가 중요해요. 비운 다음에 듣기 시작하면 그 사이에 온 소식을 놓쳐요. 또 구독이 끊긴 줄 모를 수도 있으니, 짧은 유효기간을 함께 둬요.

> [!quote]- 실행 기록 원본: 두 서버의 적중과 놓친 소식
> ```text out=probe/Levels
> 100번씩 읽은 뒤  A: 서버 안 99, Redis 0, 원본 1   B: 서버 안 99, Redis 1, 원본 0
> 바뀐 뒤: 소식을 들은 서버 1대, A는 8:HELD, B는 7:AVAILABLE
> B가 다시 이은 뒤: 8:HELD
> ```

### 유효기간은 단계마다 더해져요

![[rd-19-3_유효기간은_더해져요.svg]]

Redis에서 거의 끝나 가는 값을 서버 안으로 옮기면, 거기서 다시 2초를 새로 살아요. 여기에 원본을 읽고 Redis에 저장하기까지 걸린 시간도 더해져요.

| 약속하는 말 | 실제 최대 나이 |
|---|---|
| "Redis 30초, 서버 안 5초" | 35초 + 채우는 데 걸린 시간 |
| "원본에서 읽은 지 30초까지만" | 30초. 단계가 몇이든 같아요 |

**코드: 어느 단계에서 왔든 나이로 판단하기**

```java src=AgeAdds#within
static String readWithin(TwoLevel c, String key, long mostMs) {
    String v = c.read(key, () -> "8:HELD");
    if (TwoLevel.age(v) <= mostMs) return v;  // 어느 단계에서 왔든 나이로 판단해요
    c.near.invalidate(key);                       // 내 것만 지우고
    v = c.read(key, () -> "8:HELD");              // 아래 단계부터 다시 봐요
    if (TwoLevel.age(v) <= mostMs) return v;
    c.redis.del(key); c.near.invalidate(key);
    return c.read(key, () -> "8:HELD");
}
```

> [!quote]- 실행 기록 원본: 저마다 2초일 때와 나이를 잴 때
> 서버들의 시계가 다르면 나이도 틀려요. 이 실험은 한 컴퓨터의 시계예요.
> ```text out=probe/AgeAdds
> 저마다 2초:            7:AVAILABLE, 원본에서 읽은 지 3.6초
> 읽은 시각부터 2초까지만: 8:HELD, 원본에서 읽은 지 0.0초
> ```

### 일부러 깨 봐요: 늦은 저장이 세 가지로 와요

서버 안 캐시에도 [[RD-5부_캐시_설계와_데이터_정합성#^rd-17|17장]]과 같은 문제가 있어요. 지운 다음에 늦은 조회가 저장해요. 이번에는 기다리지 않고 순서만 따지는 작은 모형으로 봐요.

![[rd-19-4_세_가지_정보가_막는_것.svg]]

```text out=standalone/LocalProbe
stale=false oldEpoch=false at31=HELD at32=MISS
```

| 기록 | 없으면 생기는 일 |
|---|---|
| 본 가장 높은 버전(`floor`) | 8을 알고도 늦은 7을 저장해요 |
| 연결 세대(`epoch`) | 끊긴 동안 바뀌었을지 모르는 답을 다시 이은 뒤에 저장해요. 버전이 같아도 거절해요 |
| 원본을 읽은 시각(`sourceSecond`) | 옮길 때마다 30초를 새로 받아 끝없이 살아요 |

> [!note]- 코드 읽기: LocalProbe 전체
> 스레드도 네트워크도 없는 **모형**이에요. 시간은 숫자로 넘겨요. 여러 스레드에서 쓰려면 확인과 저장을 한 번에 해야 해요(예: Caffeine의 `asMap().compute`).
> ```java src=LocalProbe
> public class LocalProbe {
>     record Ticket(long epoch, int version, String state, long sourceSecond) {}
>     static class Local {
>         long epoch;
>         int floor;
>         Ticket saved;
> 
>         void observe(int version) {
>             if (version > floor) {
>                 floor = version;
>                 epoch++;
>                 saved = null;
>             }
>         }
> 
>         void reconnect() {
>             epoch++;
>             saved = null;
>         }
> 
>         boolean fill(Ticket t, long now) {
>             if (t.epoch() != epoch || t.version() < floor
>                     || now < t.sourceSecond() || now - t.sourceSecond() >= 30)
>                 return false;
>             if (saved != null && saved.version() == t.version()
>                     && !saved.state().equals(t.state())) return false;
>             floor = t.version();
>             saved = t;
>             return true;
>         }
> 
>         String read(long now) {
>             if (saved == null || now < saved.sourceSecond()
>                     || now - saved.sourceSecond() >= 30) return "MISS";
>             return saved.state();
>         }
>     }
> 
>     public static void main(String[] args) {
>         var local = new Local();
>         var before = new Ticket(local.epoch, 7, "AVAILABLE", 0);
>         local.observe(8);
>         boolean stale = local.fill(before, 1);
>         var inflight = new Ticket(local.epoch, 8, "HELD", 2);
>         local.reconnect();
>         boolean oldEpoch = local.fill(inflight, 3);
>         var current = new Ticket(local.epoch, 8, "HELD", 2);
>         boolean accepted = local.fill(current, 29);
>         if (stale || oldEpoch || !accepted || !"HELD".equals(local.read(31))
>                 || !"MISS".equals(local.read(32))) throw new AssertionError();
>         System.out.println("stale=false oldEpoch=false at31=HELD at32=MISS");
>     }
> }
> ```
> 모형이 못 막는 것도 있어요. 소식이 아예 오지 않으면 원본이 9가 된 것을 알 길이 없어요. 다시 이은 뒤 처음 읽은 Redis의 값이 옛것이어도 몰라요. 그래서 나이의 한도가 필요해요.

### Redis가 대신 기억해 주는 방법도 있어요

**클라이언트 추적**(client tracking)은 어느 연결이 어떤 키를 읽어 갔는지 Redis가 기억했다가, 바뀌면 그 연결에 알려 주는 기능이에요.

![[rd-19-5_읽어_간_키를_기억해요.svg]]

```text out=cli/19-track part=1-2 cut=1
A> CLIENT TRACKING ON      → OK
A> GET lab05:{A:B17}:info  → "7:AVAILABLE"
> INFO stats               → tracking_total_keys:1
# B가 바꾸면 A의 연결로 소식이 와요. redis-cli는 다음 명령 때 보여 줘요
B> SET lab05:{A:B17}:info 8:HELD  → OK
A> PING
-> invalidate: 'lab05:{A:B17}:info'
PONG
```

| | 직접 방송하기(Pub/Sub) | 추적(기본) | 추적(`BCAST`) |
|---|---|---|---|
| 누가 알리나 | 원본을 고친 앱이 | Redis가 | Redis가 |
| 무엇을 알리나 | 앱이 정한 것 | 내가 읽은 키만 | 정한 접두사의 모든 변경 |
| Redis의 메모리 | 거의 없음 | 읽은 키마다. 한도는 `tracking-table-max-keys` | 접두사만 |
| 끊기면 | 놓쳐요. 비워요 | 놓쳐요. 비워요 | 놓쳐요. 비워요 |

추적은 **Redis의 키가 바뀐 것**만 알아요. 원본이 바뀌었는데 Redis를 안 고쳤다면 소식도 없어요. 만료나 축출로 사라질 때도 알려 줘요.

> [!note]- 코드와 기록: Lettuce로 켜기, 접두사로 듣기
> ```java src=Tracking#tracking
> var near = new ConcurrentHashMap<String, String>();
> CacheFrontend<String, String> bikes = ClientSideCaching.enable(
>         CacheAccessor.forMap(near), lab.connect(), TrackingArgs.Builder.enabled());
> String first = bikes.get(key);                    // Redis에서 읽어 near에 넣어요
> ```
> 천 번을 읽는 동안 Redis에는 `GET`이 한 번도 가지 않았어요.
> ```text out=probe/Tracking
> 처음 7:AVAILABLE, 그 뒤 1,000번 읽는 동안 Redis가 받은 GET: 0번
> Redis가 기억하는 키: tracking_total_keys:1
> 바뀐 뒤 서버 안: null, 다시 읽으면: 8:HELD
> ```
> 접두사 방식은 읽지 않은 키의 변경도 와요. 대신 Redis가 기억할 것이 없어요.
> ```text out=cli/19-bcast
> # 읽지 않았어도, 이 이름으로 시작하는 키가 바뀌면 모두 알려 달라고 해요
> A> CLIENT TRACKING ON BCAST PREFIX lab05:{A:  → OK
> B> SET lab05:{A:B17}:info 8:HELD              → OK
> B> SET lab05:{B:B17}:info 8:HELD              → OK
> A> PING
> -> invalidate: 'lab05:{A:B17}:info'
> PONG
> > INFO stats
> tracking_total_keys:0
> tracking_total_prefixes:1
> ```

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"Redis 왕복이<br/>정말 병목인가?"} -->|아니요| B["Redis 한 단계로"]
    A -->|네| C{"몇 초 늦어도<br/>되는 값인가?"}
    C -->|아니요| D["원본이나 Redis에서"]
    C -->|네| E["서버 안 캐시<br/>+ 크기 한도 + 짧은 유효기간"]
    E --> F{"더 빨리<br/>맞춰야 하나?"}
    F -->|네| G["방송이나 추적<br/>+ 다시 이을 때 비우기"]
```

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `PUBLISH 채널 글` | 듣는 연결에 전하기 | O(듣는 수 + 패턴 구독 수) | 돌아온 수가 0이어도 오류가 아니에요 |
| `CLIENT TRACKING on` | 읽은 키 기억하게 하기 | O(1) | 연결마다 켜요. 다시 이으면 다시 켜요 |
| `CLIENT TRACKING on BCAST PREFIX p` | 접두사의 변경 모두 듣기 | O(1) | 쓸 때마다 접두사 수만큼 일이 늘어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 서버 안 캐시는 가장 빠르지만 다른 서버가 지울 수 없어요.
2. 단계마다의 유효기간은 더해지니, 원본을 읽은 시각부터 한도를 재요.
3. 방송과 추적은 끊기면 놓치니, 다시 이을 때 통째로 비워요.

**직접 바꿔 볼 과제**: `Levels.listen`에서 비우는 줄을 구독보다 앞으로 옮기고, 둘 사이에서 B가 한 번 읽은 뒤 원본이 바뀌고 방송이 나가게 해 보세요. B는 무엇을 보여 주나요? [[RD_연습문제#^ex-19|연습문제 19]] · [[RD_연습문제_해설#^sol-19|해설 19]]

**면접 질문**: "로컬 캐시와 Redis를 함께 쓰면 어떤 문제가 생기고, 어떻게 다루나요?" [[RD_면접_질문#^iv-19|면접 질문 19]]

- 꼬리 질문: 무효화 방송을 놓친 서버는 언제까지 옛값을 보여 주나요?

**다음 장으로 넘어갈 기준**: 여러분의 서비스에서 화면에 적을 "최대 몇 초 전"을 계산하고, 그 숫자를 지키는 코드를 가리킬 수 있으면 돼요. 이제 값을 보여 주는 일에서 **세는 일**로 넘어가요.

### 출처

- 추적의 두 방식, 기억의 한도, 끊겼을 때 비우라는 권고, 유효기간을 함께 두라는 권고: [Redis, Client-side caching reference](https://redis.io/docs/latest/develop/reference/client-side-caching/)
- Pub/Sub가 많아야 한 번 전하는 것: [Redis, Pub/Sub](https://redis.io/docs/latest/develop/pubsub/)
- 직접 실행: `cli/19-track`, `cli/19-bcast`, `ch19.Levels`, `ch19.AgeAdds`, `ch19.Tracking`, `standalone/LocalProbe.java`. 시나리오 [[RD_검증_기록과_참고자료#^e03|E03]]. **증거의 수준**: 서버 두 대는 한 프로세스 안의 두 벌이에요. `LocalProbe`는 순서만 따지는 모형이라 네트워크를 증명하지 않아요.

---

이전: [[RD-4부_여러_명령을_정확하게_실행하기|4부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-6부_카운터와_멱등성과_분산_락|6부]]
