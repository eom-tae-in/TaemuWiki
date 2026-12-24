---
tags: [spring, database]
---
# 8부. 메시지와 캐시에서 정합성 지키기 ^part-8

이전: [[CC-7부_여러_인스턴스와_분산_환경|7부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-9부_서비스_간_복구와_검증_방법|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> 우리 DB에서 일어난 일을 다른 서비스와 캐시에 알려요. 소식은 사라지고, 두 번 오고, 뒤집혀 오고, 늦게 와요. **어떤 순서로 몇 번 오든 결과가 같게** 만들어요. DB 트랜잭션([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])과 같은 요청을 한 번만 처리하기([[CC-6부_API와_한_번의_업무_효과#^cc-20|20장]])를 알면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | DB 저장과 Kafka 발행 사이에 서버가 죽으면? | 꺼져도 사라지지 않게 소식을 보내요 |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | Kafka에서 한 번 처리하면 DB에도 한 번만 쌓일까? | 몇 번 배달돼도 200점을 한 번만 줘요 |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]] | 새 이벤트가 먼저 오거나 중간 이벤트가 빠지면? | 버려도 되는 것과 기다려야 하는 것을 갈라요 |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31\|31장]] | 캐시를 지웠는데 예전 값이 다시 보이는 이유는? | 늦은 옛값을 막고, 늦어도 되는 화면을 정해요 |

실험은 진짜 Kafka와 Redis를 켜고, 프로세스를 정한 자리에서 꺼서 했어요. `_실습`에서 `docker compose --profile events up -d`를 하고, `_실습/app`에서 `./events/record.sh`를 실행하면 다시 할 수 있어요. 두 DB의 결과가 다를 때만 따로 적어요.

---

## 28장. DB 저장과 Kafka 발행 사이에 서버가 죽으면? ^cc-28

### 먼저 답부터

**DB에는 있는데 소식은 없거나, 소식은 갔는데 DB에는 없게 돼요. 보낼 소식을 DB에 함께 저장해 두면, 꺼져도 나중에 이어서 보낼 수 있어요.**

![[cc-28-1_그_사이에_꺼지면.svg]]

- DB 커밋과 메시지 발행은 **한 번에 확정되지 않아요.**
- 반납과 "보낼 소식"을 **같은 트랜잭션**에 적고, 보내는 일은 따로 해요.
- 이렇게 하면 사라지지 않는 대신 **두 번 갈 수 있어요.** 받는 쪽이 막아야 해요.

### 어떤 일이 있었나요

> 반납하면 200점을 주기로 했어요. 반납 서비스가 DB에 저장하고 Kafka로 알리면, 보상 서비스가 점수를 줘요. 배포를 하던 날, 손님 일곱 명이 반납했는데 점수가 안 들어왔어요. 반납 기록은 멀쩡했고, 오류 로그는 한 줄도 없었어요.

이 장을 마치면 "저장하고 알리기" 코드에서 꺼지면 안 되는 자리를 찾고, 그 자리에 남는 증거를 말할 수 있어요.

먼저 네 단어만 알면 돼요.

| 말 | 뜻 |
|---|---|
| **Kafka** | 메시지를 순서대로 쌓아 두는 서버예요. 읽어도 지워지지 않아요 |
| **토픽** | 메시지를 쌓는 이름 붙은 줄이에요. 여기서는 `returns` |
| **프로듀서, 소비자** | 토픽에 쓰는 프로그램, 읽는 프로그램 |
| **이벤트** | "R1이 반납됐어요"처럼 **이미 일어난 일**을 적은 메시지 |

### 두 곳에 쓰는 일은 한 번에 끝나지 않아요

한 번도 안 꺼지면 어떤 순서로 써도 맞아요. 문제는 DB와 Kafka가 서로 다른 서버라서, 둘을 함께 커밋하거나 함께 되돌릴 방법이 코드에 없다는 거예요. 이것을 **두 번 쓰기 문제**(dual write)라고 해요.

**코드: 커밋 전에 보내기**

```java src=RideReturn#early
@Transactional
public void sendFirst(String rideId) throws Exception {
    returned(rideId);
    topic.send(rideId, reward(rideId).body());       // 아직 커밋 전
}
```

메서드가 끝나야 커밋돼요. 보낸 다음에 커밋이 실패하거나 꺼지면, 이미 나간 소식은 거둘 수 없어요.

**코드: 커밋한 뒤에 보내기**

```java src=RideReturn#late
@Transactional
public void sendAfter(String rideId) {
    returned(rideId);
    events.publishEvent(reward(rideId));             // 커밋한 뒤에 들려요
}

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
void onCommitted(Reward e) throws Exception {
    topic.send(e.rideId(), e.body());
}
```

`@TransactionalEventListener`는 트랜잭션이 끝난 뒤에 불리는 메서드예요. 되돌려진 반납은 알리지 않으니 앞의 문제는 없어져요. 대신 "보내야 한다"는 사실이 **이 서버의 메모리에만** 있어요.

#### 실행 직전: 가장 나쁜 자리에서 프로세스를 꺼요

앞의 코드는 커밋 직전에, 뒤의 코드는 커밋 직후에 꺼요. 예외가 아니라 프로세스가 통째로 사라지게 해서, `finally`도 재시도도 돌지 못해요. DB의 반납과 토픽의 메시지 수를 세어 봐요.

#### 실행 직후: 어느 쪽이든 둘이 어긋나요

| 언제 보내나 | DB | 토픽 | 생긴 일 |
|---|---|---|---|
| 커밋 전 | 타는 중 | 1건 | 없는 반납을 알림 |
| 커밋 뒤 | 반납됨 | 0건 | 반납을 아무도 모름 |

커밋 뒤에 보내는 쪽은 **오류도, 흔적도 없어서** 더 늦게 들켜요. 다시 켜진 서버는 무엇을 못 보냈는지 알 길이 없어요.

**정확히 말하면** Spring의 이 리스너는 기본이 "커밋 뒤"이고, 트랜잭션 없이 이벤트를 내면 아예 불리지 않아요(`fallbackExecution = true`로 바꿀 수 있어요). 사라져도 괜찮은 일, 예를 들면 화면 새로 고침 알림에는 이것으로 충분해요.

> [!quote]- 실행 기록 원본: PublishWhen
> ```text out=app/events-PublishWhen
> [MySQL 8.4]
>   커밋 전에 보냄, 커밋 직전에 꺼짐: DB 타는 중, 토픽 1건, 안 보낸 기록 0건
>   커밋 뒤에 보냄, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 0건
>   함께 적어 둠, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 1건
>     다시 켠 릴레이 1건 보냄: 토픽 1건, 안 보낸 기록 0건
> [PostgreSQL 17]
>   커밋 전에 보냄, 커밋 직전에 꺼짐: DB 타는 중, 토픽 1건, 안 보낸 기록 0건
>   커밋 뒤에 보냄, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 0건
>   함께 적어 둠, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 1건
>     다시 켠 릴레이 1건 보냄: 토픽 1건, 안 보낸 기록 0건
> ```

### 보낼 소식도 DB에 함께 적어요

두 곳에 쓰지 말고 **한 곳에만** 써요. 소식을 편지함에 넣듯 DB의 표에 적고, 우체부가 나중에 가져가요. 이 표를 **Outbox**, 우체부를 **릴레이**라고 해요.

![[cc-28-2_보낼_편지함.svg]]

우체부 비유와 다른 점이 하나 있어요. 진짜 편지는 한 통이지만, 릴레이는 같은 편지를 **또 보낼 수** 있어요.

**코드: 반납과 소식을 한 트랜잭션에**

```java src=RideReturn#outbox
@Transactional
public void writeOutbox(String rideId) {
    returned(rideId);
    var e = reward(rideId);
    jdbc.sql("""
            INSERT INTO outbox
                (event_id, tenant_id, ride_id, version_no, body)
            VALUES (?, ?, ?, ?, ?)
            """).params(e.eventId(), e.tenant(), rideId, e.version(), e.body())
            .update();                               // 보내지 않고 적기만
}
```

반납이 되돌려지면 소식도 함께 사라지고, 커밋되면 둘 다 남아요. 실험에서 커밋 직후에 꺼졌을 때도 `안 보낸 기록 1건`이 남았고, 다시 켠 릴레이가 그것을 보냈어요.

| 이벤트에 꼭 담을 것 | 왜 |
|---|---|
| 이벤트 번호 | 같은 소식이 또 왔는지 알아요 |
| 업무 키(대여 R1, 규칙 RETURN) | 새 번호로 온 같은 일을 알아요 |
| 대상의 버전 | 어느 것이 먼저 일어났는지 알아요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]]) |
| 일어난 시각, 본문 | 받는 쪽이 되묻지 않아도 돼요 |

못 보낸 것을 **다시 보낼 때는 같은 번호**를 써요. 새 번호를 붙이면 받는 쪽에는 새 소식으로 보여요.

> [!quote]- 코드 원본: Outbox 표
> ```sql src=event.sql#outbox
> CREATE TABLE outbox (
>     event_id VARCHAR(40) PRIMARY KEY,
>     tenant_id VARCHAR(8) NOT NULL,
>     ride_id VARCHAR(24) NOT NULL,        -- 같은 대여끼리 순서를 지켜요
>     version_no INTEGER NOT NULL,         -- 그 대여의 몇 번째 변화인가
>     body VARCHAR(400) NOT NULL,
>     created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) NOT NULL,
>     sent_at TIMESTAMP(6) NULL,           -- 비어 있으면 아직 안 보냄
>     UNIQUE (tenant_id, ride_id, version_no)
> );
> CREATE INDEX outbox_waiting ON outbox (sent_at, created_at);
> ```

### 릴레이도 보낸 직후에 꺼질 수 있어요

![[cc-28-3_보냈는데_적기_전에.svg]]

"보냈다"는 표시를 먼저 적으면 반대로 안 보낸 것을 보냈다고 믿게 돼요. 사라지는 것과 두 번 가는 것 가운데 고르라면 **두 번 가는 쪽**이에요. 같은 번호가 붙어 있으니 받는 쪽이 걸러 낼 수 있어요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29|29장]]).

**코드: 보내고, 확인받고, 표시하기**

```java src=Relay#once
/** 한 묶음을 보내고 보낸 수를 돌려줘요. 꺼지면 잠금이 풀려 다른 릴레이가 이어요. */
int once() {
    return db.tx.execute(s -> {
        List<Row> rows = pick();                     // FOR UPDATE SKIP LOCKED
        for (Row r : rows) {
            send(r);                                 // 브로커의 확인까지 기다려요
            db.jdbc.sql("UPDATE outbox SET sent_at = CURRENT_TIMESTAMP(6) "
                    + "WHERE event_id = ?").param(r.id()).update();
        }
        return rows.size();
    });
}
```

릴레이가 죽으면 DB가 그 트랜잭션을 되돌리고 잠금을 풀어서, 맡았던 줄이 저절로 풀려나요. 대신 Kafka가 느리면 그동안 DB 연결과 잠금을 쥐고 있어요. 한 번에 적게 가져오고, 보내는 시간에 한도를 두어요. 더 오래 걸리는 일이면 잠금 대신 [[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]의 임대로 맡아요.

> [!quote]- 실행 기록 원본: RelayCrash
> ```text out=app/events-RelayCrash
> [MySQL 8.4]
>   보낸 직후 릴레이가 꺼짐: 토픽 1건, 안 보낸 기록 1건
>   릴레이를 다시 켜면: 토픽 2건, 서로 다른 이벤트 번호 1개, 안 보낸 기록 0건
> [PostgreSQL 17]
>   보낸 직후 릴레이가 꺼짐: 토픽 1건, 안 보낸 기록 1건
>   릴레이를 다시 켜면: 토픽 2건, 서로 다른 이벤트 번호 1개, 안 보낸 기록 0건
> ```

### 릴레이를 늘리면 뒤 이벤트가 앞질러 가요

`SKIP LOCKED`로 일을 나누면 빨라지지만, 한 릴레이가 8번을 들고 느린 사이에 다른 릴레이가 9번을 보내요.

![[cc-28-4_앞질러_간_이벤트.svg]]

같은 대여의 앞 이벤트가 아직 안 갔으면 뒤 이벤트를 고르지 않게 해요. 다른 대여끼리는 그대로 나눠 보내요.

**코드: 같은 대여의 가장 앞 것만 고르기**

```java src=Relay#pick
/** 같은 대여의 앞 이벤트가 아직 안 갔으면 뒤 이벤트는 고르지 않아요. */
List<Row> pick() {
    return db.jdbc.sql("""
            SELECT o.event_id, o.ride_id, o.body FROM outbox o
            WHERE o.sent_at IS NULL AND NOT EXISTS (
                SELECT 1 FROM outbox p
                WHERE p.tenant_id = o.tenant_id AND p.ride_id = o.ride_id
                  AND p.sent_at IS NULL AND p.version_no < o.version_no)
            ORDER BY o.created_at LIMIT 10
            FOR UPDATE OF o SKIP LOCKED
            """).query((r, i) -> new Row(r.getString(1), r.getString(2),
                    r.getString(3))).list();
}
```

실험의 토픽에는 `[8, 9, 10]`으로 쌓였어요. 이 조건이 맞으려면 8번이 9번보다 먼저 커밋돼야 해요. 번호를 **대여 행을 잠근 채** 하나씩 올리면 그렇게 돼요.

> [!quote]- 코드와 실행 기록 원본: TwoRelays
> 순서를 안 보는 릴레이예요.
> ```java src=TwoRelays#careless
> /** 잠긴 줄만 건너뛰어요. 앞줄이 아직 안 갔는지는 안 봐요. */
> static List<Relay.Row> careless(Db db) {
>     return db.jdbc.sql("""
>             SELECT event_id, ride_id, body FROM outbox
>             WHERE sent_at IS NULL ORDER BY created_at LIMIT 1
>             FOR UPDATE SKIP LOCKED
>             """).query((r, i) -> new Relay.Row(r.getString(1),
>                     r.getString(2), r.getString(3))).list();
> }
> ```
> ```text out=app/events-TwoRelays
> [MySQL 8.4]
>   안 잠긴 줄을 바로 가져감: 토픽에 쌓인 차례 [9, 8, 10]
>   앞 이벤트가 남았으면 건너뜀: 토픽에 쌓인 차례 [8, 9, 10]
> [PostgreSQL 17]
>   안 잠긴 줄을 바로 가져감: 토픽에 쌓인 차례 [9, 8, 10]
>   앞 이벤트가 남았으면 건너뜀: 토픽에 쌓인 차례 [8, 9, 10]
> ```

> [!note]- 더 깊이: MySQL에서는 인덱스가 없으면 나눠지지도 않았어요
> 처음 실험에서는 MySQL의 둘째 릴레이가 아무것도 못 가져갔어요. `sent_at IS NULL`을 찾을 인덱스가 없으면 InnoDB는 **훑은 줄을 모두 잠가요.** 첫 릴레이가 8번 하나만 필요했는데도 9번과 10번까지 잠긴 거예요. `(sent_at, created_at)` 인덱스를 만들자 한 줄만 잠겼어요. 이 인덱스는 안 보낸 것을 빨리 찾는 데도 필요해요.

### "마지막으로 읽은 번호 다음부터"는 놓쳐요

표에 자동 증가 번호를 두고 "2번까지 보냈으니 3번부터"로 읽고 싶어져요. 번호는 INSERT할 때 받고, 남에게 보이는 것은 **커밋할 때**라서 순서가 뒤집혀요.

![[cc-28-5_번호로_이어_읽으면.svg]]

"안 보냄" 표시로 찾으면 늦게 나타난 1번도 찾아요. 이 표시가 있는 까닭이에요.

> [!quote]- 코드와 실행 기록 원본: LateRow
> 번호로 이어 읽는 질의예요. `?`에는 지난번에 본 가장 큰 번호가 들어가요.
> ```java src=LateRow#after
> var rows = db.jdbc.sql("""
>         SELECT seq_no, ride_id FROM numbered_outbox
>         WHERE seq_no > ? ORDER BY seq_no
>         """).param(last).query().listOfRows();
> ```
> ```text out=app/events-LateRow
> [MySQL 8.4]
>   번호로 이어 읽기: 보낸 것 [R2], 놓친 것 [R1]
>   안 보낸 표시로 찾기: 찾은 것 [R1, R2]
> [PostgreSQL 17]
>   번호로 이어 읽기: 보낸 것 [R2], 놓친 것 [R1]
>   안 보낸 표시로 찾기: 찾은 것 [R1, R2]
> ```

### 표를 물어보거나, DB의 변경 기록을 따라가요

| 릴레이의 방법 | 하는 일 | 좋은 점 | 치르는 값 |
|---|---|---|---|
| 폴링 | 표를 몇 초마다 조회해요 | DB만 있으면 돼요 | 조회 간격만큼 늦고, 조회가 늘어요 |
| CDC | DB가 남기는 변경 기록을 읽어요 | 늦지 않고 커밋된 순서 그대로예요 | Debezium 같은 도구를 따로 운영해요. 멈추면 DB의 기록이 쌓여요 |

**CDC**(change data capture)는 DB가 복구와 복제에 쓰려고 남기는 기록을 읽어 소식으로 바꾸는 방법이에요. 이 책에서는 폴링만 실행했고 CDC는 문서로만 확인했어요. 어느 쪽이든 **두 번 갈 수 있다는 점은 같아요.**

릴레이가 조용히 멈추면 아무 오류도 안 나요. **가장 오래된 안 보낸 기록이 몇 초 됐는지**를 재서, 약속한 시간을 넘기면 알려요. 건수만 보면 바쁜 때와 멈춘 때를 못 가려요. 보낸 줄은 며칠 뒤에 지워서 표가 끝없이 커지지 않게 해요.

### 꺼진 자리마다 남는 증거가 달라요

| 꺼진 자리 | 남아 있는 것 | 다시 켜지면 |
|---|---|---|
| 반납과 소식을 커밋하기 전 | 둘 다 없음 | 보낼 것이 없어요. 손님이 다시 반납해요 |
| 커밋한 뒤, 보내기 전 | 반납, 안 보낸 소식 | 릴레이가 보내요 |
| Kafka가 저장한 뒤, 표시하기 전 | 보냈는지 모르는 소식 | 또 보내요. 지급이 한 번인지는 받는 쪽이 지켜요 |
| 받은 쪽이 처리하다가 | 읽은 위치와 DB의 기록 | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]]에서 이어져요 |

### 무엇을 고를까요

| 보호 카드 | 커밋 뒤 리스너 | Outbox와 릴레이 |
|---|---|---|
| 무엇을 지키나 | 되돌려진 일을 알리지 않음 | 커밋된 일은 언젠가 알려짐 |
| 어디까지 지키나 | 이 서버가 살아 있는 동안 | Kafka가 저장할 때까지 |
| 언제 결정되나 | 커밋된 직후 | 소식 행이 반납과 함께 커밋될 때 |
| 지면 어떻게 하나 | 사라져요 | 다시 보내요 |
| 남는 위험 | 꺼지면 흔적 없이 유실 | 중복, 늦음, 릴레이가 멈춤 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 사라져도 되는 알림, 캐시 비우기 | 커밋 뒤 리스너. 유효기간을 함께 두어요 |
| 돈, 점수, 다른 서비스의 상태 | Outbox와 폴링. 여기서 시작해요 |
| 소식이 아주 많고 1초도 늦으면 안 됨 | Outbox와 CDC |
| 같은 DB 안에서 끝나는 일 | 메시지 없이 한 트랜잭션. 가장 단순해요 |

보상을 같은 DB에서 바로 줘도 되면 **Kafka가 없는 편이 나아요.** 메시지는 서비스가 나뉘어 있거나, 나중에 해도 되는 일일 때 값을 해요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 어제 점수를 못 받은 반납 세 건을 다시 알려야 해요. 같은 번호로 보낼 때와 새 번호를 붙일 때 무엇이 달라지는지 정하세요. [[CC_연습문제#^ex-28|연습문제 28]] · [[CC_연습문제_해설#^sol-28|해설 28]]

**면접 질문**: "DB 저장과 메시지 발행을 함께 해야 할 때 어떻게 하나요?" [[CC_면접_질문#^iv-28|면접 질문 28]]

- 꼬리 질문: `@TransactionalEventListener`로 커밋 뒤에 보내면 충분한가요?
- 꼬리 질문: 릴레이가 여러 대면 순서는 어떻게 지키나요?

**핵심 세 문장**

1. DB와 Kafka에 따로 쓰면, 그 사이에 꺼진 순간 둘이 어긋나요.
2. 보낼 소식을 업무 데이터와 한 트랜잭션에 적으면 사라지지 않아요.
3. 사라지지 않는 대신 두 번 갈 수 있으니, 번호를 붙여 받는 쪽이 거르게 해요.

**다음 장으로 넘어갈 기준**: "보낸 직후에 꺼지면요?"에 무엇이 남고 누가 이어 하는지 답할 수 있으면 돼요. 이제 같은 소식이 두 번 왔어요. 200점은 몇 번 들어갈까요?

### 출처

- 커밋 뒤에 불리는 리스너의 기본값과 예외: [Spring Framework 7.0, Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html)
- Outbox와 중복 발송, 순서: [AWS Prescriptive Guidance, Transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html), 변경 기록으로 보내기: [Debezium, Outbox Event Router](https://debezium.io/documentation/reference/2.4/transformations/outbox-event-router.html)
- 토픽, 이벤트, 읽어도 지워지지 않음: [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/), 훑은 줄을 잠그는 InnoDB: [MySQL 8.4, Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html)
- 직접 실행(실제 프로세스를 끄고 실제 브로커로): `PublishWhen`, `RelayCrash` / 두 DB와 실제 브로커: `TwoRelays` / 두 DB: `LateRow`

---

## 29장. Kafka에서 한 번 처리하면 DB에도 한 번만 쌓일까? ^cc-29

### 먼저 답부터

**아니요. Kafka는 우리 DB에 200점이 들어갔는지 몰라요. "이미 받은 소식인가", "이미 준 보상인가"를 DB가 직접 확인해야 한 번만 쌓여요.**

![[cc-29-1_네_번의_배달.svg]]

- Kafka의 메시지는 **두 번 올 수 있다**고 보고 받는 쪽을 만들어요.
- 받았다는 기록과 200점을 **한 트랜잭션**에 넣어요.
- DB를 먼저 커밋하고, "여기까지 읽었어요"는 **그다음에** 적어요.

### 어떤 일이 있었나요

> 반납 보상이 두 번 들어간 손님이 나왔어요. Kafka 설정에는 "정확히 한 번(exactly-once)"이 켜져 있었어요. 배포하면서 소비자를 껐다 켠 시각과 두 번째 지급 시각이 같았어요.

이 장을 마치면 소비자가 어디서 꺼져도 200점이 한 번만 들어가게 만들고, 이미 틀린 데이터를 찾아낼 수 있어요.

처음 잔액은 1,000점, 대여 R1을 반납하면 200점이에요. 맞는 결과는 **몇 번 배달되든 1,200점** 하나뿐이에요. 1,000점도 1,400점도 틀려요.

### 소비자는 읽은 위치를 따로 적어요

Kafka는 읽은 메시지를 지우지 않아요. 대신 소비자가 **"여기까지 읽었어요"라는 번호**(오프셋)를 Kafka에 적어 두고, 다시 켜지면 그다음부터 받아요. 같은 이름(그룹)의 소비자끼리는 이 번호를 이어받아요.

200점은 우리 DB에, 읽은 위치는 Kafka에 있어요. [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]의 두 번 쓰기가 받는 쪽에도 똑같이 있는 거예요. 이번에는 **순서를 고를 수** 있어요.

**코드: DB를 먼저, 읽은 위치는 나중에**

```java src=RewardApp#loop
var records = consumer.poll(Duration.ofMillis(300));
for (var r : records) {
    var result = rewards.accept(Reward.of(r.value()));   // DB 커밋
    System.out.println("판정 " + result);
}
consumer.commitSync();                       // 그다음에 위치
```

#### 실행 직전: 세 자리에서 꺼 봐요

수신 기록을 넣고 커밋하기 전, DB를 커밋하고 위치를 적기 전, 그리고 순서를 뒤집어 위치만 적은 뒤에 꺼요. 그다음 새 소비자를 켜서 이어받게 해요.

#### 실행 직후: 순서를 뒤집은 쪽만 200점을 잃었어요

![[cc-29-2_꺼진_자리마다.svg]]

위치를 먼저 적으면 Kafka는 할 일을 다했다고 믿어요. **다시 오지 않으니** 코드로는 고칠 수 없고, 뒤에 나올 대사로 찾아야 해요. DB를 먼저 커밋하면 사라지지 않는 대신 또 와요.

| 순서 | 부르는 이름 | 꺼지면 |
|---|---|---|
| 위치 먼저, 처리 나중 | 많아야 한 번(at-most-once) | 사라질 수 있어요 |
| 처리 먼저, 위치 나중 | 적어도 한 번(at-least-once) | 또 올 수 있어요 |

Kafka 소비자의 기본 설정(`enable.auto.commit = true`)은 뒤에서 주기마다 위치를 적어요. 처리를 다른 스레드에 맡기면 끝나기 전에 적힐 수 있어요. 점수를 다루는 소비자는 이 설정을 끄고, 커밋한 뒤에 직접 적어요.

> [!quote]- 코드와 실행 기록 원본: CrashPoints
> 위치부터 적는, 틀린 순서예요.
> ```java src=RewardApp#first
> consumer.commitSync();                       // 위치부터 앞으로
> for (var r : records) rewards.accept(Reward.of(r.value()));
> ```
> ```text out=app/events-CrashPoints
> [MySQL 8.4]
>   수신 기록 뒤에 꺼짐: 수신 기록 0, 잔액 1,000, 적힌 위치 0
>     새 소비자: 판정 APPLIED, 잔액 1,200, 적힌 위치 1
>   DB 커밋 뒤에 꺼짐: 수신 기록 1, 잔액 1,200, 적힌 위치 0
>     새 소비자: 판정 REPLAY, 잔액 1,200, 적힌 위치 1
>   위치만 적은 뒤에 꺼짐: 수신 기록 0, 잔액 1,000, 적힌 위치 1
>     새 소비자: 아무것도 오지 않음, 잔액 1,000, 적힌 위치 1
> [PostgreSQL 17]
>   수신 기록 뒤에 꺼짐: 수신 기록 0, 잔액 1,000, 적힌 위치 0
>     새 소비자: 판정 APPLIED, 잔액 1,200, 적힌 위치 1
>   DB 커밋 뒤에 꺼짐: 수신 기록 1, 잔액 1,200, 적힌 위치 0
>     새 소비자: 판정 REPLAY, 잔액 1,200, 적힌 위치 1
>   위치만 적은 뒤에 꺼짐: 수신 기록 0, 잔액 1,000, 적힌 위치 1
>     새 소비자: 아무것도 오지 않음, 잔액 1,000, 적힌 위치 1
> ```

### 두 가지를 물어요: 이 소식을 받았나, 이 보상을 줬나

![[cc-29-3_두_가지_질문.svg]]

이벤트 번호만 보면 새 번호로 다시 만든 같은 반납에 또 줘요. 보상 키만 보면 같은 번호에 다른 금액이 온 것을 조용히 넘겨요. 둘 다 DB의 **유일 키**로 지켜요. 한 대여에 받을 사람이 여럿이거나 규칙마다 여러 번 줄 수 있으면, 키에 그 구분을 더 넣어요.

**코드: 기록, 지급, 잔액을 한 트랜잭션에**

```java src=Rewards#accept
Result accept(Reward e) {
    try {
        return tx.execute(s -> apply(e));
    } catch (DuplicateKeyException someoneElse) {    // 같은 것을 동시에 처리함
        return tx.execute(s -> apply(e));            // 새 트랜잭션에서 다시 봐요
    }
}

private Result apply(Reward e) {
    String before = receipt(e);                      // 이 소식을 받았나?
    if (before != null)
        return before.equals(e.body()) ? Result.REPLAY : Result.CONFLICT;
    Integer paid = granted(e);                       // 이 보상을 줬나?
    if (paid != null && paid != e.points()) return Result.CONFLICT;
    saveReceipt(e);
    if (paid != null) return Result.SAME_GRANT;
    saveGrant(e);
    addToWallet(e.points());
    return Result.APPLIED;
}
```

두 소비자가 동시에 처리하면 하나는 유일 키에 걸려요. 그때는 **새 트랜잭션에서** 처음부터 다시 봐요. PostgreSQL은 오류가 난 트랜잭션에서 다음 SQL을 받아 주지 않아요. E1과 E2를 두 소비자가 동시에 처리하는 일을 50번 했을 때, 50번 모두 지급은 한 건이었어요.

`CONFLICT`는 "같은 번호인데 내용이 다름"이에요. 다시 해도 똑같으니 재시도하지 말고, **받은 내용을 남긴 채 따로 빼서** 사람이 봐요.

> [!quote]- 실행 기록 원본: Deliveries
> ```text out=app/events-Deliveries
> [MySQL 8.4]
>   E1, R1, 200점: APPLIED, 수신 기록 1, 지급 1, 잔액 1,200
>   E1, R1, 200점: REPLAY, 수신 기록 1, 지급 1, 잔액 1,200
>   E2, R1, 200점: SAME_GRANT, 수신 기록 2, 지급 1, 잔액 1,200
>   E1, R1, 900점: CONFLICT, 수신 기록 2, 지급 1, 잔액 1,200
>   E3, R1, 900점: CONFLICT, 수신 기록 2, 지급 1, 잔액 1,200
>   E1과 E2를 두 소비자가 동시에, 50번: 지급 한 건, 잔액 1,200이 50번
> [PostgreSQL 17]
>   E1, R1, 200점: APPLIED, 수신 기록 1, 지급 1, 잔액 1,200
>   E1, R1, 200점: REPLAY, 수신 기록 1, 지급 1, 잔액 1,200
>   E2, R1, 200점: SAME_GRANT, 수신 기록 2, 지급 1, 잔액 1,200
>   E1, R1, 900점: CONFLICT, 수신 기록 2, 지급 1, 잔액 1,200
>   E3, R1, 900점: CONFLICT, 수신 기록 2, 지급 1, 잔액 1,200
>   E1과 E2를 두 소비자가 동시에, 50번: 지급 한 건, 잔액 1,200이 50번
> ```

> [!note]- 더 깊이: 파일 하나로 돌려 보는 모형과, Map 둘로는 안 되는 이유
> `_실습/java/RewardReplay.java`는 판정만 떼어 낸 모형이에요. `java RewardReplay.java`로 바로 돌아가요.
> ```text out=java/RewardReplay
> [APPLIED, REPLAY, SAME_GRANT, CONFLICT]
> receipts=2 grants=1 balance=1200
> ```
> 이 모형은 한 스레드가 차례로 처리하고, 꺼지면 모두 사라져요. Map 둘을 스레드에 안전한 것으로 바꿔도 실제로는 쓸 수 없어요. 하나씩은 안전해도 **둘을 함께** 확정하지 못하거든요.
> ```java src=TwoMaps#accept
> static String accept(String event, String ride, boolean stop) {
>     if (!receipts.add(event)) return "이미 받음";      // 저마다 안전해요
>     if (stop) throw new IllegalStateException("여기서 멈춤");
>     ledger.putIfAbsent(ride, 200);
>     return "지급";
> }
> ```
> ```text out=java/TwoMaps
> 첫 배달: 여기서 멈춤
> 다시 온 배달: 이미 받음, 원장 {}
> ```
> 첫 배달이 두 줄 사이에서 멈추자, 다시 온 배달은 "이미 받음"이라며 넘어갔고 200점은 영영 안 들어갔어요.

### Kafka의 "정확히 한 번"은 Kafka 안에서만이에요

![[cc-29-4_정확히_한_번의_울타리.svg]]

| 기능 | 막아 주는 것 | 못 막는 것(실험 결과) |
|---|---|---|
| 멱등 프로듀서(`enable.idempotence`, 기본으로 켜짐) | 네트워크가 끊겨 **프로듀서가 스스로** 다시 보낸 중복 | 앱이 `send`를 두 번 부르거나 다시 켜져 또 보냄: 3건 쌓임 |
| Kafka 트랜잭션 | 여러 토픽에 쓰기와 읽은 위치를 함께 확정 | DB에 커밋한 200점: 취소해도 1,200점 |

Kafka에서 읽어 **Kafka에만** 쓰는 프로그램이라면 트랜잭션으로 정말 한 번처럼 만들 수 있어요. 읽는 쪽도 `isolation.level = read_committed`로 바꿔야 해요. 기본값은 취소된 메시지까지 읽어요. DB, 문자, 자물쇠가 끼는 순간 그 울타리 밖이에요.

> [!quote]- 코드와 실행 기록 원본: NotOnce, KafkaTx
> ```java src=KafkaTx#tx
> p.beginTransaction();
> p.send(new ProducerRecord<>(topic.name, "R1", "보상 지급됨"));
> x.accept(new Reward("A", "E1", "R1", "RETURN", 200, 8));   // DB 커밋
> p.abortTransaction();                // Kafka만 취소돼요
> ```
> ```text out=app/events-KafkaTx
> [MySQL 8.4]
>   Kafka 트랜잭션을 취소한 뒤: 잔액 1,200
>     소비자가 커밋된 것만 읽으면 0건, 기본값으로 읽으면 1건
> [PostgreSQL 17]
>   Kafka 트랜잭션을 취소한 뒤: 잔액 1,200
>     소비자가 커밋된 것만 읽으면 0건, 기본값으로 읽으면 1건
> ```
> 프로듀서의 멱등성이 켜진 채로 같은 이벤트를 앱이 여러 번 보냈어요.
> ```text out=app/events-NotOnce
> 앱이 같은 이벤트로 send를 두 번: 자리 0번, 1번
> 앱을 다시 켜고 또 보냄: 자리 2번
> 토픽에 쌓인 것: 3건
> ```

### 순서는 같은 파티션 안에서만 지켜져요

토픽은 **파티션**이라는 여러 줄로 나뉘고, 줄마다 소비자 하나가 맡아요. 줄 사이에는 순서가 없어요. 같은 키를 가진 메시지는 같은 줄로 가요.

![[cc-29-6_키가_자리를_정해요.svg]]

순서가 필요한 단위(대여, 지갑)를 키로 써요. 전체를 한 줄로 세우면 순서는 완벽하지만 소비자를 늘릴 수 없어요.

- 파티션 수를 바꾸면 같은 키가 **다른 줄로** 갈 수 있어요. 옛 줄에 남은 것과 순서가 섞여요.
- 파티션의 순서는 **쌓인 순서**예요. 일이 일어난 순서와 다를 수 있어서 버전이 필요해요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30|30장]]).
- 한 줄을 스레드 여럿이 나눠 처리하면, 5번이 실패했는데 7번이 끝났다고 7번까지 읽었다고 적기 쉬워요. **빠짐없이 끝난 데까지만** 적어요.

> [!quote]- 실행 기록 원본: KeyOrder
> 파티션은 6개, 이벤트는 대여 100건에 셋씩이에요. 키 없이 보내면 프로듀서는 묶음이 찰 때까지 한 줄에 몰아 보내요. 아주 작은 메시지는 우연히 한 줄에 모일 수 있어서 400글자씩 채웠어요.
> ```text out=app/events-KeyOrder
> 키 없이: 대여 100건 가운데 여러 파티션에 흩어진 것 100건
> 키를 대여 번호로: 대여 100건 가운데 여러 파티션에 흩어진 것 0건
> ```

### 오래 걸리면 다른 소비자가 같은 것을 받아요

소비자가 다음 메시지를 너무 오래 안 가져가면(`max.poll.interval.ms`, 기본 5분), Kafka는 죽었다고 보고 맡은 줄을 남에게 줘요. 이 넘겨주기를 **재할당**(rebalance)이라고 해요.

![[cc-29-5_오래_걸린_소비자.svg]]

A는 위치를 적으려다 `CommitFailedException`을 받았어요. 하지만 DB는 이 일을 모르니, 수신 기록이 없었다면 A의 200점도 들어갔을 거예요. [[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]의 늦게 깨어난 작업자와 같은 문제예요.

> [!quote]- 실행 기록 원본: SlowConsumer
> 기다리는 한도를 2초로 줄여서 했어요.
> ```text out=app/events-SlowConsumer
> [MySQL 8.4]
>   A가 오래 걸리는 사이 B도 같은 이벤트를 받음: APPLIED, 위치 적기 성공
>   늦게 끝낸 A: REPLAY, 위치 적기 실패(CommitFailedException)
>   잔액 1,200
> [PostgreSQL 17]
>   A가 오래 걸리는 사이 B도 같은 이벤트를 받음: APPLIED, 위치 적기 성공
>   늦게 끝낸 A: REPLAY, 위치 적기 실패(CommitFailedException)
>   잔액 1,200
> ```

### Spring Kafka에서도 규칙은 같아요

**코드: 메서드가 끝나야 읽은 위치가 적혀요**

```java src=SpringListener#listener
@KafkaListener(topics = "${moduta.topic}", groupId = "${moduta.topic}-rewards")
void on(String body) {
    var result = rewards.accept(Reward.of(body));    // DB 커밋까지 끝나요
    if (result == Rewards.Result.CONFLICT)
        throw new BadEvent(body);                    // 다시 해도 똑같아요
}                                                    // 돌아가면 위치가 적혀요

@Bean DefaultErrorHandler errors(KafkaTemplate<Object, Object> kafka) {
    var toDlt = new DeadLetterPublishingRecoverer(kafka);
    var handler = new DefaultErrorHandler(toDlt, new FixedBackOff(200, 2));
    handler.addNotRetryableExceptions(BadEvent.class);
    return handler;
}
```

Spring Kafka는 기본으로 한 번에 받은 묶음을 다 처리한 뒤 위치를 적어요(`AckMode.BATCH`). 예외가 나면 0.2초 간격으로 두 번 더 해 보고, 그래도 안 되면 이름 뒤에 `-dlt`가 붙은 **격리 토픽**으로 옮긴 뒤 다음으로 가요. 다시 해도 똑같은 `BadEvent`는 바로 옮겨요.

E1, E1, 900점 E1, E2를 보내자 판정은 앞에서 본 것과 같았고, 격리 토픽에는 900점짜리 하나가 남았어요. `accept`의 트랜잭션은 **메서드가 끝나기 전에** 커밋돼야 해요. 리스너에서 다른 스레드에 맡기고 바로 돌아가면, 처리하기도 전에 위치가 적혀요.

> [!quote]- 실행 기록 원본: SpringListener
> ```text out=app/events-SpringListener
> [MySQL 8.4]
>   판정 [APPLIED, REPLAY, CONFLICT, SAME_GRANT], 더 온 것 0번, 잔액 1,200, 격리 토픽 1건
> [PostgreSQL 17]
>   판정 [APPLIED, REPLAY, CONFLICT, SAME_GRANT], 더 온 것 0번, 잔액 1,200, 격리 토픽 1건
> ```

### 합계가 맞아도 건별로는 틀릴 수 있어요

유일 키가 없던 시절의 데이터를 대여마다 맞춰 봐요. 한쪽에만 있는 대여도 나와야 하니, 두 표를 이어 붙인 뒤 대여별로 묶어요.

**SQL: 줘야 할 것과 준 것을 대여마다 맞춰 보기**

```java src=Reconcile#check
var wrong = db.jdbc.sql("""
        SELECT ride_id, SUM(must_pay) AS must_pay,
               SUM(paid) AS paid, SUM(times) AS times
        FROM (SELECT ride_id, points AS must_pay,
                     0 AS paid, 0 AS times FROM should_pay
              UNION ALL
              SELECT ride_id, 0, points, 1 FROM paid_log) both_sides
        GROUP BY ride_id
        HAVING SUM(must_pay) <> SUM(paid) OR SUM(times) <> 1
        ORDER BY ride_id
        """).query().listOfRows();
```

![[cc-29-7_합계는_맞는데.svg]]

두 번 준 것과 빠진 것이 합계에서 서로를 가렸어요. 이렇게 두 기록을 맞춰 보는 일을 **대사**(reconciliation)라고 하고, [[CC-9부_서비스_간_복구와_검증_방법#^cc-33|33장]]에서 자세히 다뤄요. 위치만 앞서간 유실도 이것으로 찾아요.

> [!quote]- 실행 기록 원본: Reconcile
> ```text out=app/events-Reconcile
> [MySQL 8.4]
>   합계: 줘야 할 것 600점, 준 것 600점
>   R1: 줘야 할 것 200점, 준 것 400점, 2번
>   R2: 줘야 할 것 200점, 준 것 0점, 0번
>   R3: 줘야 할 것 200점, 준 것 0점, 0번
>   R9: 줘야 할 것 0점, 준 것 200점, 1번
> [PostgreSQL 17]
>   합계: 줘야 할 것 600점, 준 것 600점
>   R1: 줘야 할 것 200점, 준 것 400점, 2번
>   R2: 줘야 할 것 200점, 준 것 0점, 0번
>   R3: 줘야 할 것 200점, 준 것 0점, 0번
>   R9: 줘야 할 것 0점, 준 것 200점, 1번
> ```

### 수신 기록은 지워도, 지급 기록은 지우지 않아요

수신 기록은 이벤트마다 한 줄이라 끝없이 늘어요. 지울 수 있는 때는 **다시 올 수 있는 기간보다 뒤**예요. 토픽의 보관 기간, 격리 토픽에서 다시 넣는 기간, 백업에서 되살리는 기간 가운데 가장 긴 것보다 오래 두어요.

그래도 더 늦게 오는 것이 있을 수 있어요. 수신 기록을 지운 뒤 아주 늦게 온 E1을 넣어 보니, **지급 기록의 키**가 `SAME_GRANT`로 막았어요. 돈과 점수의 원장은 업무 기록이니 지우지 않아요.

취소도 지우지 않고 **반대 기록**을 더해요. `R1, RETURN_CANCEL, −200점`처럼 다른 규칙 이름을 쓰면 취소도 한 번만 되고, 왜 1,000점인지 기록이 남아요.

> [!quote]- 실행 기록 원본: Answers8
> `29.`로 시작하는 줄이 이 확인이에요. 나머지는 연습문제의 답이에요.
> ```text out=app/events-Answers8
> [MySQL 8.4]
>   28. 같은 이벤트를 다시 발행: REPLAY, 새 번호로 다시 만든 것: SAME_GRANT, 잔액 1,200
>   29. 취소: APPLIED, 취소를 또: REPLAY, 잔액 1,000
>   29. 취소를 원래 규칙 이름(RETURN)으로 보내면: CONFLICT, 잔액 1,000
>   29. 수신 기록을 지운 뒤 아주 늦게 온 E1: SAME_GRANT, 잔액 1,000
>   30. 8번과 11번만 오는 구독: 버전 8, 1,100점, 기다리는 것 1개
>   30. 앞 번호를 함께 실으면(7→8, 8→11): 버전 11, 1,070점
>   30. 11→14가 빠진 채 14→17이 오면: 0행, 버전 11, 1,070점
> [PostgreSQL 17]
>   28. 같은 이벤트를 다시 발행: REPLAY, 새 번호로 다시 만든 것: SAME_GRANT, 잔액 1,200
>   29. 취소: APPLIED, 취소를 또: REPLAY, 잔액 1,000
>   29. 취소를 원래 규칙 이름(RETURN)으로 보내면: CONFLICT, 잔액 1,000
>   29. 수신 기록을 지운 뒤 아주 늦게 온 E1: SAME_GRANT, 잔액 1,000
>   30. 8번과 11번만 오는 구독: 버전 8, 1,100점, 기다리는 것 1개
>   30. 앞 번호를 함께 실으면(7→8, 8→11): 버전 11, 1,070점
>   30. 11→14가 빠진 채 14→17이 오면: 0행, 버전 11, 1,070점
> 31. 5번 가격 1,500원 들어감, 늦게 온 4번 1,000원 막힘, 캐시 5:1500
> 31. 가격 4번을 보고 누름: 원본과 다름, 새 가격을 보여 주고 다시 물어요
> 31. 가격 5번을 보고 누름: 원본과 같음, 진행
> ```

### 무엇을 고를까요

| 보호 카드 | 수신 기록 | 지급 원장의 유일 키 | Kafka 트랜잭션 |
|---|---|---|---|
| 무엇을 지키나 | 같은 소식을 한 번만 처리 | 같은 보상을 한 번만 지급 | 토픽 쓰기와 읽은 위치가 함께 |
| 어디까지 지키나 | 이 소비자와 이 DB | 이 DB의 원장 | Kafka 안 |
| 언제 결정되나 | DB 커밋 | DB 커밋 | Kafka 커밋 |
| 지면 어떻게 하나 | 앞 결과를 따르거나 충돌 | 이미 줌, 또는 충돌 | 함께 취소 |
| 남는 위험 | 기록을 지운 뒤의 늦은 중복 | 키를 좁게 잡으면 정상 지급을 막음 | DB와 외부는 그대로 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 점수, 돈, 재고를 더함 | 수신 기록과 원장을 함께 |
| "상태를 X로" 덮어씀 | 버전 견주기만으로 충분해요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]]) |
| Kafka에서 읽어 Kafka로 | Kafka 트랜잭션과 `read_committed` |
| 문자, 결제처럼 되돌릴 수 없는 외부 호출 | 멱등 키를 받는지 확인하고, 결과를 모를 때를 따로 다뤄요([[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]]) |

업무 키 하나로 충분한 단순한 지급이면 **원장의 유일 키만** 두고 수신 기록 없이 시작해도 돼요. 그러면 같은 번호에 다른 내용이 온 것을 찾는 일은 포기하는 거예요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 지급한 200점을 취소하는 이벤트가 두 번 왔고, 수신 기록은 이미 지웠어요. 잔액이 1,000점이 되게 키를 정하세요. [[CC_연습문제#^ex-29|연습문제 29]] · [[CC_연습문제_해설#^sol-29|해설 29]]

**면접 질문**: "Kafka 소비자에서 중복 처리는 어떻게 막나요?" [[CC_면접_질문#^iv-29|면접 질문 29]]

- 꼬리 질문: Kafka의 exactly-once를 켜면 되지 않나요?
- 꼬리 질문: DB 커밋과 오프셋 커밋은 어떤 순서로 하나요?

**핵심 세 문장**

1. DB를 먼저 커밋하고 읽은 위치를 나중에 적으면, 사라지지 않고 두 번 올 뿐이에요.
2. 두 번 와도 되게 하는 것은 받은 소식과 준 보상의 유일 키, 그리고 한 트랜잭션이에요.
3. Kafka의 "정확히 한 번"은 우리 DB와 바깥세상에는 닿지 않아요.

**다음 장으로 넘어갈 기준**: "DB는 커밋됐는데 위치를 못 적고 꺼졌어요. 몇 점인가요?"에 까닭까지 답할 수 있으면 돼요. 이번에는 두 번이 아니라, 9번이 8번보다 먼저 왔어요.

### 출처

- 배달의 세 가지 의미, 멱등 프로듀서와 트랜잭션의 범위: [Kafka 4.1, Design](https://kafka.apache.org/41/design/design/), 키와 파티션의 순서: [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/)
- 기본값(`enable.idempotence`, `enable.auto.commit`, `max.poll.interval.ms`, `isolation.level`): 실습에 쓴 `kafka-clients` 4.2.2의 설정 설명을 직접 출력해 확인
- `AckMode.BATCH`와 `-dlt` 토픽 이름: `spring-kafka` 4.1.3 소스의 `ContainerProperties`, `DeadLetterPublishingRecoverer`
- 직접 실행(실제 프로세스와 실제 브로커): `CrashPoints` / 실제 브로커와 두 DB: `SlowConsumer`, `KafkaTx`, `SpringListener` / 두 DB: `Deliveries`, `Reconcile` / 단일 JVM 모형: `RewardReplay`, `TwoMaps`

---

## 30장. 새 이벤트가 먼저 오거나 중간 이벤트가 빠지면? ^cc-30

### 먼저 답부터

**이벤트가 "지금 상태 전부"를 담았으면 늦은 것은 버려도 돼요. "얼마나 바뀌었나"를 담았으면 하나라도 버리면 틀리니, 빈 번호가 올 때까지 기다려야 해요.**

![[cc-30-1_버려도_되는_8번.svg]]

- 버전만 보고 "최신이 아니면 버리기"는 **전체 상태에만** 맞아요.
- 변화량은 **바로 다음 번호일 때만** 더하고, 건너뛰었으면 받아 두고 기다려요.
- 영영 안 올 수도 있으니, 기다리는 **한도**와 다시 받아 올 **기준**을 함께 두어요.

### 어떤 일이 있었나요

> 지도에서 옛 상태가 다시 뜨는 문제가 있어서 "번호가 더 큰 이벤트만 반영"하는 공통 코드를 만들었어요. 지도는 고쳐졌어요. 그 코드를 지갑에도 붙였더니, 며칠 뒤부터 잔액이 조금씩 모자란 손님이 나왔어요. 중복은 하나도 없었어요.

이 장을 마치면 이벤트 하나를 보고 "늦으면 버려도 되나"를 판단하고, 빠진 번호를 찾아 메울 수 있어요. 여기서 **버전**은 자전거나 지갑 하나가 바뀔 때마다 1씩 커지는 번호예요. 다른 지갑의 번호와는 비교하지 않아요.

### 전체 상태는 더 새 것만 남겨요

자전거 B17의 화면용 상태예요. 지금은 7번 `AVAILABLE`이고 10번, 8번, 다시 10번이 왔어요.

**코드: 번호가 더 클 때만 덮어쓰기**

```java src=Versions#show
/** 모든 필드가 든 사본이라 더 새 것만 덮어쓰면 돼요. */
static Move show(Db db, int version, String state) {
    int rows = db.jdbc.sql("""
            UPDATE bike_view SET bike_state = ?, version_no = ?
            WHERE tenant_id = 'A' AND bike_id = 'B17' AND version_no < ?
            """).params(state, version, version).update();
    if (rows == 1) return Move.APPLY;
    return sameVersionOtherState(db, version, state)
            ? Move.CONFLICT : Move.IGNORE;           // 같은 번호, 다른 내용?
}
```

8번과 두 번째 10번은 0행이라 아무 일도 없었고, 화면은 `HELD·10`으로 남았어요. 10번이 필요한 것을 모두 담고 있어서 8번과 9번은 **없어도 돼요.** 단, 다음 둘이 맞을 때예요.

- 이벤트에 **모든 필드**가 있어요. 바뀐 필드만 담았다면 이름은 전체 상태여도 실제로는 변화량이에요.
- 중간 상태마다 **따로 할 일이 없어요.** "대여될 때마다 문자 보내기"를 여기에 붙이면, 버린 8번의 문자는 안 나가요.

번호가 같은데 내용이 다르면 순서 문제가 아니라 **보내는 쪽의 잘못**이에요. 덮어쓰지 말고 `CONFLICT`로 빼 두어요.

### 변화량은 하나라도 버리면 틀려요

지갑 U1은 7번까지 반영해 1,000점이에요. 8번은 +200, 9번은 −50인데 9번이 먼저 왔어요. 맞는 결과는 1,150점이에요.

#### 실행 직전: 같은 "최신만" 코드를 지갑에 써요

```java src=Versions#latest
/** 틀린 예: 변화량에도 "더 새 것만"을 써요. */
static int latestOnly(Db db, int version, int points) {
    return db.jdbc.sql("""
            UPDATE wallet SET balance = balance + ?, version_no = ?
            WHERE tenant_id = 'A' AND rider_id = 'U1' AND version_no < ?
            """).params(points, version, version).update();
}
```

−50점(9번)이 먼저 오고, +200점(8번)이 늦게 오고, −50점이 한 번 더 와요. 잔액은 얼마가 될까요?

#### 실행 직후: 950점, 200점이 사라졌어요

9번을 더하면서 버전이 9가 됐고, 늦게 온 8번은 "옛것"이라 버려졌어요. 오류도 안 났고 버전은 최신이에요. 그래서 **번호만 봐서는 틀린 줄 몰라요.**

고친 규칙은 "바로 다음 번호면 더하고, 건너뛰었으면 받아만 둔다"예요.

![[cc-30-2_9번은_기다려요.svg]]

**코드: 판정만 떼어 낸 함수(Kotlin)**

```kotlin src=Ordered#decide
enum class Move { APPLY, IGNORE, HOLD, CONFLICT }

/** 전체 상태를 담은 이벤트: 더 새 것이면 덮어써요. 사이가 비어도 괜찮아요. */
fun onSnapshot(have: Int, came: Int): Move =
    if (came > have) Move.APPLY else Move.IGNORE

/** 변화량을 담은 이벤트: 바로 다음 번호일 때만 더해요. 건너뛰었으면 기다려요. */
fun onDelta(have: Int, came: Int): Move = when {
    came == have + 1 -> Move.APPLY
    came > have + 1 -> Move.HOLD
    else -> Move.IGNORE
}
```

DB도 Kafka도 모르는 함수라서, 온갖 순서를 넣어 보는 시험을 아주 빠르게 돌릴 수 있어요([[CC-9부_서비스_간_복구와_검증_방법#^cc-34|34장]]).

**코드: 받아 두고, 이어지는 만큼 더하기**

```java src=Wallets#change
Move change(int version, int points) {
    return db.tx.execute(s -> {
        int have = lockVersion();                    // 이 지갑은 한 줄로
        Integer before = changeOf(version);
        Move move = before != null
                ? (before == points ? Move.IGNORE : Move.CONFLICT)
                : OrderedKt.onDelta(have, version);
        if (move != Move.APPLY && move != Move.HOLD) return move;
        keep(version, points);                       // 받은 사실을 먼저 남겨요
        applyWaiting();                              // 이어지는 만큼 더해요
        return move;
    });
}
```

지갑 행을 잠그고 시작하니 같은 지갑의 두 이벤트가 동시에 와도 한 줄로 서요. 9번은 표에 저장돼 있어서 서버가 꺼져도 남아요. 8번이 오자 8번과 9번이 한 트랜잭션에서 이어서 더해졌어요.

> [!quote]- 코드와 실행 기록 원본: Versions
> 기다리던 것 가운데 이어지는 만큼 더하는 부분이에요.
> ```java src=Wallets#waiting
> /** have + 1부터 끊기지 않고 이어지는 것만 더해요. */
> private void applyWaiting() {
>     int next = lockVersion() + 1;
>     for (Integer p; (p = changeOf(next)) != null; next++) {
>         db.jdbc.sql("UPDATE wallet SET balance = balance + ?, version_no = ? "
>                 + "WHERE tenant_id = 'A' AND rider_id = 'U1'")
>                 .params(p, next).update();
>         db.jdbc.sql("UPDATE wallet_change SET applied = 1 WHERE version_no = ?"
>                 + " AND tenant_id = 'A' AND rider_id = 'U1'")
>                 .param(next).update();
>     }
> }
> ```
> 받은 변화를 담는 표예요. `applied`가 0이면 아직 잔액에 안 더한 것이에요.
> ```sql src=order.sql#change
> CREATE TABLE wallet_change (             -- 받은 변화. 아직 못 더한 것도 있어요
>     tenant_id VARCHAR(8) NOT NULL,
>     rider_id VARCHAR(24) NOT NULL,
>     version_no INTEGER NOT NULL,
>     points INTEGER NOT NULL,
>     applied INTEGER NOT NULL,            -- 1이면 잔액에 더함
>     arrived_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) NOT NULL,
>     PRIMARY KEY (tenant_id, rider_id, version_no)
> );
> ```
> ```text out=app/events-Versions
> [MySQL 8.4]
>   자전거 상태(전체), 10 → 8 → 10: 10번 APPLY, 8번 IGNORE, 10번 IGNORE. 화면 HELD·10
>   같은 10번인데 내용이 다르면: CONFLICT
>   지갑(변화량), 최신 번호만 남기기: 버전 9, 950점
>   지갑, 9번이 먼저 오면: HOLD, 버전 7, 1,000점, 기다리는 것 1개
>   지갑, 9 → 8 → 9를 모두 받으면: [HOLD, APPLY, IGNORE], 버전 9, 1,150점, 기다리는 것 0개
>   같은 9번인데 −70점이면: CONFLICT
>   받았다고 먼저 적고 메모리에 뒀다가 다시 켜지면: 버전 8, 1,200점
> [PostgreSQL 17]
>   자전거 상태(전체), 10 → 8 → 10: 10번 APPLY, 8번 IGNORE, 10번 IGNORE. 화면 HELD·10
>   같은 10번인데 내용이 다르면: CONFLICT
>   지갑(변화량), 최신 번호만 남기기: 버전 9, 950점
>   지갑, 9번이 먼저 오면: HOLD, 버전 7, 1,000점, 기다리는 것 1개
>   지갑, 9 → 8 → 9를 모두 받으면: [HOLD, APPLY, IGNORE], 버전 9, 1,150점, 기다리는 것 0개
>   같은 9번인데 −70점이면: CONFLICT
>   받았다고 먼저 적고 메모리에 뒀다가 다시 켜지면: 버전 8, 1,200점
> ```

### 받았다고 먼저 적으면, 기다리던 것을 잃어요

[[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29|29장]]의 수신 기록을 그대로 가져와 "받았음"을 적고, 기다리는 값은 메모리에 두면 이렇게 돼요.

![[cc-30-4_받았다고_먼저_적으면.svg]]

수신 기록은 **"처리가 끝남"이거나, "처리할 것을 저장해 둠"** 일 때만 적어요. 실험에서는 버전 8, 1,200점에서 멈췄고 −50점은 다시 오지 않았어요.

### 끝내 안 오는 번호는 기준에서 다시 받아요(재동기화)

기다리기만 하면 8번이 유실된 지갑은 영원히 1,000점에 멈춰요. 기다린 시간에 한도를 둬요.

**SQL: 한도보다 오래 기다린 것 찾기**

```java src=MissingEight#overdue
int late = db.jdbc.sql("""
        SELECT COUNT(*) FROM wallet_change
        WHERE applied = 0 AND arrived_at
            < CURRENT_TIMESTAMP(6) - INTERVAL '1' SECOND
        """).query(Integer.class).single();
```

![[cc-30-3_끝내_안_오는_8번.svg]]

한도를 넘기면 사람에게 알리고, 원본 서비스에 "지금 잔액과 번호를 통째로 주세요"라고 물어요. 빠진 8번만 다시 달라고 할 수 있으면 그편이 더 가벼워요.

**코드: 기준을 받아들이고, 그 뒤의 것만 이어서 더하기**

```java src=Wallets#resync
/** 기준이 되는 곳에서 잔액과 번호를 통째로 받아요. 그 번호까지는 이미 든 것으로 봐요. */
boolean resync(int version, int balance) {
    return db.tx.execute(s -> {
        if (version <= lockVersion()) return false;  // 더 오래된 사본
        db.jdbc.sql("UPDATE wallet SET balance = ?, version_no = ? "
                + "WHERE tenant_id = 'A' AND rider_id = 'U1'")
                .params(balance, version).update();
        db.jdbc.sql("UPDATE wallet_change SET applied = 1 "
                + "WHERE tenant_id = 'A' AND rider_id = 'U1' "
                + "AND version_no <= ?").param(version).update();
        applyWaiting();                              // 그 뒤에 온 것
        return true;
    });
}
```

기준이 9번까지라면 9번은 이미 들어 있으니 "더한 것"으로 표시하고 10번만 더해요. 기준이 내 번호보다 **오래됐으면 받지 않아요.** 늦은 복제본에서 읽은 기준을 덮어쓰면 잔액이 뒤로 가요. 뒤늦게 온 8번은 `IGNORE`였고 1,180점은 그대로였어요.

> [!quote]- 실행 기록 원본: MissingEight
> 한도는 시험이라 1초로 두었어요. 실제로는 평소의 늦음을 재서 정해요.
> ```text out=app/events-MissingEight
> [MySQL 8.4]
>   9번과 10번만 도착: 버전 7, 1,000점, 기다리는 것 2개
>   1초 넘게 기다린 것: 2개. 알리고 기준 잔액을 다시 받음
>   기준: 버전 9, 1,150점. 받아들임 true, 지금 버전 10, 1,180점, 기다리는 것 0개
>   그 뒤 늦게 온 8번: IGNORE, 버전 10, 1,180점
> [PostgreSQL 17]
>   9번과 10번만 도착: 버전 7, 1,000점, 기다리는 것 2개
>   1초 넘게 기다린 것: 2개. 알리고 기준 잔액을 다시 받음
>   기준: 버전 9, 1,150점. 받아들임 true, 지금 버전 10, 1,180점, 기다리는 것 0개
>   그 뒤 늦게 온 8번: IGNORE, 버전 10, 1,180점
> ```

### 번호가 원래 건너뛰는 구독도 있어요

"점수가 바뀐 것만 보내 주세요"처럼 골라 받으면 8번 다음에 11번이 와요. 9번과 10번은 유실된 게 아니라 **나와 상관없는 변화**예요. 그런데 앞의 코드는 영원히 기다려요.

이럴 때는 보내는 쪽이 **"이것 바로 앞은 몇 번"** 인지를 함께 실어요.

| 이벤트 | 내 번호 7 | 결과 |
|---|---|---|
| 앞 번호 7, 번호 8, +100 | 앞 번호가 내 번호와 같음 | 더함, 이제 8 |
| 앞 번호 8, 번호 11, −30 | 앞 번호가 내 번호와 같음 | 더함, 이제 11 |

중간 것이 정말 빠졌다면 앞 번호가 안 맞아서 알아채요. 실험에서는 번호만 볼 때 1,100점에서 한 개가 계속 기다렸고, 앞 번호를 실으니 1,070점으로 끝났어요.

### 못 읽는 이벤트 하나가 줄 전체를 막아요

형식이 깨진 이벤트는 다시 읽어도 똑같이 실패해요. 이런 것을 **독약 메시지**(poison message)라고 해요. 한 파티션에 R1, R2, R3, R2, R4가 있고 처음의 R2가 깨져 있어요.

![[cc-30-5_못_읽는_이벤트.svg]]

그것만 치우면 줄은 다시 흐르지만, **같은 대여의 뒤 이벤트**가 앞 이벤트 없이 처리돼요. 변화량이라면 여기서 순서가 깨져요. 깨진 것과 같은 키는 함께 빼 두었다가, 고친 뒤 순서대로 다시 넣어요.

| 실패의 종류 | 할 일 |
|---|---|
| DB가 잠깐 안 됨 | 간격을 늘리며 다시 해요. 격리하면 모두 격리돼요 |
| 형식이 깨짐, 충돌 | 바로 격리하고 알려요 |
| 모르는 까닭 | 몇 번만 다시 하고 격리해요 |

격리 토픽은 **끝이 아니라 할 일 목록**이에요. 누가, 언제까지 보고, 어떤 순서로 다시 넣는지까지 정해야 유실이 아니에요. 다시 넣어도 결과가 한 번인 것은 29장의 두 키가 지켜 줘요.

> [!quote]- 실행 기록 원본: Poison
> ```text out=app/events-Poison
> 계속 다시 함: 처리한 대여 [R1], 격리 [], 남은 것 4건
> 세 번 뒤 격리: 처리한 대여 [R1, R3, R2, R4], 격리 [R2], 남은 것 0건
> 격리하고 같은 대여도 함께: 처리한 대여 [R1, R3, R4], 격리 [R2, R2], 남은 것 0건
> ```

### 무엇을 고를까요

| 보호 카드 | 더 새 것만 덮어쓰기 | 차례로 더하고 기다리기 | 기준에서 다시 받기 |
|---|---|---|---|
| 무엇을 지키나 | 화면이 뒤로 가지 않음 | 모든 변화를 한 번씩 | 빠진 것이 있어도 맞는 잔액 |
| 어디까지 지키나 | 대상 하나 | 번호가 빈틈없는 대상 하나 | 기준이 가진 번호까지 |
| 언제 결정되나 | UPDATE의 조건 | 지갑 행을 잠근 뒤 | 더 새 기준일 때 |
| 지면 어떻게 하나 | 버려요 | 받아 두고 기다려요 | 옛 기준은 버려요 |
| 남는 위험 | 중간 상태의 할 일을 잃음 | 영영 기다림 | 기준이 틀리면 함께 틀림 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 지도, 검색처럼 최신 모습만 보여 줌 | 전체 상태를 담고 더 새 것만 |
| 잔액, 재고처럼 더해서 만듦 | 변화량과 빈틈없는 번호 |
| 변화량이지만 순서가 상관없음 | 업무 키로 한 번만 더해요. 기다리지 않아도 돼요 |
| 자주 빠지고 상대에게 물을 수 있음 | 이벤트는 "바뀌었어요"만 알리고, 값은 물어서 받아요 |

200점과 −50점은 **어느 것을 먼저 더해도 합은 같아요.** 잔액이 0 밑으로 내려가면 안 된다거나, 몇 번까지 반영했는지 알아야 할 때만 순서가 필요해요. 그렇지 않으면 원장의 유일 키가 더 단순해요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 8번과 11번만 받는 구독에서 지갑이 멈췄어요. 이벤트에 무엇을 더 실으면 정상과 유실을 가를 수 있는지 고치세요. [[CC_연습문제#^ex-30|연습문제 30]] · [[CC_연습문제_해설#^sol-30|해설 30]]

**면접 질문**: "이벤트 순서가 바뀌어 도착하면 어떻게 처리하나요?" [[CC_면접_질문#^iv-30|면접 질문 30]]

- 꼬리 질문: 버전이 낮은 이벤트는 항상 버려도 되나요?
- 꼬리 질문: 중간 이벤트가 끝내 오지 않으면요?

**핵심 세 문장**

1. 전체 상태는 최신 하나면 되고, 변화량은 하나도 빠지면 안 돼요.
2. 건너뛴 번호는 저장해 두고 기다리되, 한도가 지나면 기준에서 다시 받아요.
3. "받았다"는 기록은 처리했거나 처리할 것을 저장한 뒤에만 적어요.

**다음 장으로 넘어갈 기준**: 우리 서비스의 이벤트 하나를 골라 "늦으면 버려도 되는지"를 까닭과 함께 말할 수 있으면 돼요. 그런데 이벤트가 하나도 없는 캐시에서도, 지운 값이 다시 나타나는 일이 있어요.

### 출처

- 파티션 안의 순서가 "쌓인 순서"라는 것: [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/), 순서대로 보내고 받는 쪽이 멱등해야 한다는 권고: [AWS Prescriptive Guidance, Transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html)
- 이 책의 정책: 대상마다 빈틈없는 번호, 앞 번호를 함께 싣는 계약, 기준은 9번처럼 번호가 붙은 잔액
- 직접 실행(두 DB, 순서를 정해 차례로 넣음): `Versions`, `MissingEight` / 실제 브로커: `Poison`

---

## 31장. 캐시를 지웠는데 예전 값이 다시 보이는 이유는? ^cc-31

### 먼저 답부터

**캐시를 지우기 전에 옛값을 읽어 간 사람이, 지운 다음에 그 옛값을 넣었기 때문이에요. 넣을 때 번호를 견주면 막을 수 있고, 승인은 캐시를 믿지 않으면 돼요.**

![[cc-31-1_지운_뒤에_들어온_옛값.svg]]

- 지우기(무효화)는 **지금 있는 값**만 없애요. 이미 읽어 간 값은 못 막아요.
- 캐시에 번호를 함께 넣고 **더 새 것만** 받아요. 유효기간(TTL)은 마지막 안전망이에요.
- 캐시는 **보여 주는 데만** 쓰고, 대여 승인은 원본 DB가 정해요.

### 어떤 일이 있었나요

> 자전거가 대여되면 캐시를 지우도록 잘 만들어 두었어요. 그런데 가끔 이미 나간 자전거가 지도에 "빌릴 수 있음"으로 떴어요. 로그를 보니 캐시를 지운 기록이 분명히 있었어요. 60초쯤 지나면 저절로 사라졌고, 다시 해 보면 멀쩡했어요.

이 장을 마치면 지운 캐시에 옛값이 돌아오는 순서를 그리고, 화면마다 얼마나 늦어도 되는지 정할 수 있어요.

**캐시**는 자주 찾는 답을 가까이에 베껴 둔 것이에요. 베낀 것이니 원본과 달라질 수 있고, 사라져도 다시 베끼면 돼요.

### 지우기는 이미 읽어 간 옛값을 못 막아요

가장 흔한 방법은 "없으면 원본에서 읽어 넣고, 바뀌면 지운다"예요. 캐시 어사이드(cache-aside)라고 불러요. 처음에는 원본이 7번 `AVAILABLE`이고 캐시는 비어 있어요. 대여가 끝나면 원본은 8번 `HELD`가 돼요.

```java src=BikeCache#aside
/** 흔한 방법: 없으면 원본에서 읽어 넣고, 바뀌면 지워요. */
String readAside() {
    String hit = x.redis.get(key);
    if (hit != null) return hit;
    String fresh = fromDb();                         // 원본에서 읽고
    x.redis.setex(key, 60, fresh);                   // 나중에 넣어요
    return fresh;
}
void evict() { x.redis.del(key); }
```

#### 실행 직전: 읽은 다음, 넣기 전에 멈춰요

조회 A가 원본에서 7번을 읽은 위치에서 멈추고, 그사이 B가 대여를 커밋하고 캐시를 지워요. 그다음 A를 이어서 돌려요. 캐시에는 무엇이 남을까요?

#### 실행 직후: 원본은 8번, 캐시는 7번이에요

B가 지울 때는 캐시에 지울 것이 없었어요. 그 뒤에 온 A는 자기가 든 값이 옛것인 줄 몰라요. 이제 유효기간 60초가 끝날 때까지 **모든 손님이** 옛값을 봐요.

지우는 시점을 바꿔도 소용없어요. 커밋 전에 지우면 다른 사람이 옛 원본을 읽어 넣을 틈이 더 넓어져요. 조금 뒤에 한 번 더 지우는 방법은 틈을 줄여 주지만, A가 그보다 더 늦으면 또 생겨요.

### 번호가 더 클 때만 넣으면 옛값이 거절돼요

![[cc-31-2_번호를_견주는_캐시.svg]]

**코드: 견주기와 넣기를 Redis 안에서 한 번에**

```java src=BikeCache#newer
static final String SAVE_IF_NEWER = """
        local old = redis.call('GET', KEYS[1])
        if old and tonumber(old:match('^%d+')) >= tonumber(ARGV[1])
        then return 0 end
        redis.call('SET', KEYS[1], ARGV[1] .. ':' .. ARGV[2], 'EX', ARGV[3])
        return 1
        """;

/** 이미 있는 번호보다 클 때만 넣어요. 견주기와 넣기가 한 번에 끝나요. */
boolean saveIfNewer(int version, String state, int seconds) {
    Long saved = x.redis.eval(SAVE_IF_NEWER, ScriptOutputType.INTEGER,
            new String[]{key}, "" + version, state, "" + seconds);
    return saved == 1;
}
```

자바에서 읽고 견준 뒤 넣으면 그 사이에 또 끼어들어요. 그래서 [[CC-7부_여러_인스턴스와_분산_환경#^cc-25|25장]]의 락처럼 Lua 스크립트로 해요. 번호는 원본의 `version_no`를 그대로 써요. 서버의 시계로 만든 시각은 서버마다 달라서 쓰지 않아요.

그래도 **완벽하지는 않아요.** 캐시에 든 8번이 유효기간이 끝나거나 자리가 없어 지워지면 견줄 상대가 없어요. 그 뒤에 온 7번은 실제로 들어갔어요. 읽고 넣기까지의 시간보다 유효기간을 훨씬 길게 두어 드물게 만들고, 그래도 생긴 옛값은 유효기간이 없애요.

> [!quote]- 실행 기록 원본: StaleCache
> 실제 Redis와 두 DB예요. 값은 `번호:상태`예요.
> ```text out=app/events-StaleCache
> [MySQL 8.4]
>   지우는 방법: 원본 8:HELD, 캐시 7:AVAILABLE, 유효기간 60초가 지나야 사라짐
>   번호를 견주는 방법: 원본 8:HELD, 캐시 8:HELD
>   캐시의 8번이 사라진 뒤 늦은 7번이 오면: 들어감, 캐시 7:AVAILABLE
> [PostgreSQL 17]
>   지우는 방법: 원본 8:HELD, 캐시 7:AVAILABLE, 유효기간 60초가 지나야 사라짐
>   번호를 견주는 방법: 원본 8:HELD, 캐시 8:HELD
>   캐시의 8번이 사라진 뒤 늦은 7번이 오면: 들어감, 캐시 7:AVAILABLE
> ```

> [!note]- 더 깊이: 지우면서 "늦은 값은 받지 마"라고 적는 방법
> 페이스북은 캐시에 값이 없을 때 읽는 사람에게 **표**(lease)를 하나 주고, 넣을 때 그 표를 보여 주게 했어요. 그사이 지우기가 오면 표가 무효가 돼서 늦은 값이 거절돼요. 표를 몇 초에 하나만 주면 나머지는 잠깐 기다리니, 아래에서 볼 "한꺼번에 몰리기"도 함께 줄어요. 원본에 번호가 없을 때 쓸 수 있는 방법이에요. 이 책에서는 실행하지 않았어요.

### 서버마다 캐시를 두면 "지워 주세요"를 놓쳐요

| 자리 | 빠르기 | 누가 함께 보나 | 틀렸을 때 |
|---|---|---|---|
| 서버 안 캐시(로컬 캐시, Caffeine) | 가장 빨라요 | 그 서버만 | 서버마다 다른 값이 보여요 |
| Redis | 네트워크 한 번 | 모든 서버 | 모두 같은 옛값을 봐요 |
| 원본 DB | 가장 느려요 | 모두 | 여기가 기준이에요 |

서버 안 캐시는 남이 지워 줄 수 없어서, 보통 Redis의 **Pub/Sub**(방송)로 "B17을 지워 주세요"라고 알려요.

![[cc-31-3_방송을_놓친_서버.svg]]

Redis의 방송은 **많아야 한 번**이에요. 그때 안 듣고 있던 서버에게 나중에 다시 말해 주지 않아요. 연결이 끊겼던 서버는 무엇을 놓쳤는지 모르니, 다시 이을 때 **통째로 비워요.**

**코드: 다시 이을 때마다 모두 비우기**

```java src=LostNotice#listen
/** 다시 이을 때마다 통째로 비워요. 못 들은 것이 무엇인지 모르니까요. */
void listen() {
    radio = x.client.connectPubSub();
    radio.addListener(new RedisPubSubAdapter<>() {
        @Override public void message(String channel, String key) {
            local.invalidate(key);
        }
    });
    radio.sync().subscribe(CHANNEL);
    local.invalidateAll();
}
```

끊긴 줄도 모르는 동안은 짧은 유효기간이 구해요. 실험에서는 3초가 지나자 새 값이 보였어요. 놓치면 안 되는 소식은 기록이 남는 Kafka나 Redis Streams로 보내요.

> [!quote]- 실행 기록 원본: LostNotice
> ```text out=app/events-LostNotice
> [MySQL 8.4]
>   자전거가 바뀜: 방송을 들은 서버 1대, A가 보는 값 8:HELD, C가 보는 값 7:AVAILABLE
>   C가 다시 이으며 비우면: 8:HELD
>   끊긴 줄 모르고 3초가 지나면(유효기간): 바로는 8:HELD, 3초 뒤 9:AVAILABLE
> [PostgreSQL 17]
>   자전거가 바뀜: 방송을 들은 서버 1대, A가 보는 값 8:HELD, C가 보는 값 7:AVAILABLE
>   C가 다시 이으며 비우면: 8:HELD
>   끊긴 줄 모르고 3초가 지나면(유효기간): 바로는 8:HELD, 3초 뒤 9:AVAILABLE
> ```

### 인기 있는 값이 사라지는 순간, 모두 원본으로 가요

첫 화면의 값이 유효기간이 끝나자 200명이 한꺼번에 봐요. 원본을 읽는 데는 0.3초가 걸려요. 이것을 **캐시 쇄도**(cache stampede)라고 해요.

![[cc-31-4_한꺼번에_원본으로.svg]]

**코드: 같은 값은 한 스레드만 읽기**

```java src=Stampede#one
/** 같은 키를 여럿이 찾으면 한 스레드만 읽고 나머지는 그 답을 기다려요. */
static String one(Cache<String, String> local, Callable<String> load) {
    return local.get("page", key -> call(load));
}
```

Caffeine의 `get(키, 읽는 법)`은 같은 키를 찾는 나머지를 기다리게 하고 같은 답을 줘요. 서버가 셋이면 세 번이고, 대부분은 **그 정도면 충분해요.** 원본이 아주 무거울 때만 Redis 락을 더해요. 락이 풀려 두 번 읽어도 틀리지 않으니 [[CC-7부_여러_인스턴스와_분산_환경#^cc-25|25장]]에서 말한 "헛일을 줄이는 락"이에요.

값이 여럿이면 유효기간에 조금씩 다른 시간을 더해서 **한꺼번에 끝나지 않게** 해요.

> [!quote]- 실행 기록 원본: Stampede
> 걸린 시간은 이 컴퓨터의 한 번 실행 값이에요. 볼 것은 원본을 읽은 횟수예요.
> ```text out=app/events-Stampede
> 저마다 읽기: 원본을 읽은 수 200번, 모두 답을 받기까지 0.4초
> 서버 안에서 하나만: 원본을 읽은 수 1번, 모두 답을 받기까지 0.3초
> 서버 셋, 서버 안에서 하나만: 원본을 읽은 수 3번, 모두 답을 받기까지 0.6초
> 서버 셋, Redis 락으로 하나만: 원본을 읽은 수 1번, 모두 답을 받기까지 0.4초
> ```

### 지도는 늦어도 되고, 승인은 안 돼요

옛값을 완전히 없애려 하면 캐시를 쓰는 까닭이 사라져요. 대신 **길마다 다른 기준**을 둬요.

![[cc-31-5_보여_주는_길과_정하는_길.svg]]

U1이 이미 빌린 B17이 U2의 지도에는 `AVAILABLE`로 떴어요. U2가 눌러 보자 원본 DB의 조건이 409로 거절했고 승인은 한 건 그대로였어요. **캐시가 틀려도 규칙은 깨지지 않아요.** 손님에게는 "방금 다른 분이 빌렸어요"라고 말하고, 그 자전거의 캐시를 새 값으로 바꿔요.

| 화면 | 얼마나 늦어도 되나 | 손님에게 |
|---|---|---|
| 지도의 자전거 | 몇 초 | "10초 전 기준"처럼 시각을 보여요 |
| 가격 안내 | 몇 초. 결제 금액은 원본으로 다시 정해요 | 달라졌으면 다시 확인받아요 |
| 내 대여, 내 잔액 | 방금 한 일은 바로 | 원본에서 읽어요([[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]]) |
| 대여 승인, 결제 | 조금도 안 됨 | 캐시를 거치지 않아요 |

장애가 났을 때 할 일도 미리 정해요.

| 고장 | 지도 | 승인 |
|---|---|---|
| Redis가 답하지 않음 | 서버 안 캐시나 원본에서. 원본으로 가는 수에 한도를 둬요 | 그대로 돼요 |
| 원본 DB가 답하지 않음 | 캐시의 마지막 값을 시각과 함께 보여요 | **거절해요.** 캐시로 승인하지 않아요 |

> [!quote]- 실행 기록 원본: StaleButSafe
> 5부의 승인 앱을 실제로 켜고, 되살아난 옛값을 캐시에 넣어 둔 채 눌렀어요.
> ```text out=app/events-StaleButSafe
> [MySQL 8.4]
>   U1이 B17을 빌림: 201
>   U2의 지도: 7:AVAILABLE
>   U2가 눌러 봄: 409 BIKE_UNAVAILABLE, 승인 1건
> [PostgreSQL 17]
>   U1이 B17을 빌림: 201
>   U2의 지도: 7:AVAILABLE
>   U2가 눌러 봄: 409 BIKE_UNAVAILABLE, 승인 1건
> ```

### 무엇을 고를까요

| 보호 카드 | 지우기와 유효기간 | 번호를 견주어 넣기 | 원본의 조건 |
|---|---|---|---|
| 무엇을 지키나 | 옛값이 오래 남지 않음 | 화면이 뒤로 가지 않음 | 한 대에 승인 하나 |
| 어디까지 지키나 | 유효기간이 끝날 때까지는 틀릴 수 있음 | 캐시에 앞 번호가 남아 있는 동안 | 원본 DB |
| 언제 결정되나 | 유효기간이 끝날 때 | Redis가 스크립트를 돌릴 때 | UPDATE 순간 |
| 지면 어떻게 하나 | 옛값을 보여 줘요 | 넣지 않아요 | 거절해요 |
| 남는 위험 | 지운 뒤에 온 옛값 | 앞 번호가 사라진 뒤의 옛값 | 원본에 몰림 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 거의 안 바뀌고 조금 늦어도 됨 | 짧은 유효기간만. 지우기도 없이 시작해요 |
| 자주 바뀌고 옛값이 눈에 띔 | 지우는 대신 번호를 견주어 넣기 |
| 서버 안 캐시 | 방송, 다시 이을 때 비우기, 짧은 유효기간을 **함께** |
| 원본이 이미 빠름 | 캐시를 두지 않아요. 맞출 것이 하나 줄어요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 10분에 1,000원이던 요금이 1,500원으로 바뀌었는데, 어떤 손님에게는 옛 가격이 보였어요. 보이는 가격과 결제 가격을 각각 어떻게 지킬지 정하세요. [[CC_연습문제#^ex-31|연습문제 31]] · [[CC_연습문제_해설#^sol-31|해설 31]]

**면접 질문**: "캐시와 DB의 데이터가 달라지는 문제를 어떻게 다루나요?" [[CC_면접_질문#^iv-31|면접 질문 31]]

- 꼬리 질문: DB를 바꾸고 캐시를 지웠는데도 옛값이 남을 수 있나요?
- 꼬리 질문: 캐시가 틀렸을 때도 절대 틀리면 안 되는 것은 무엇인가요?

**핵심 세 문장**

1. 지우기 전에 읽어 간 옛값은, 지운 다음에 들어와 유효기간까지 남을 수 있어요.
2. 번호를 견주면 대부분 막고, 방송 유실과 나머지는 유효기간이 막아요.
3. 캐시는 보여 주기만 하고, 정하는 일은 언제나 원본이 해요.

**다음 장으로 넘어갈 기준**: "지도에 떴는데 왜 못 빌려요?"라는 손님의 말에 원인과 이 설계를 고른 까닭을 말할 수 있으면 돼요. 이제 DB도 캐시도 아닌, 자물쇠 같은 바깥 장치와 결제까지 함께 움직여야 해요.

### 출처

- 방송은 많아야 한 번이고 놓치면 다시 안 온다는 것: [Redis, Pub/Sub](https://redis.io/docs/latest/develop/pubsub/)
- 지운 뒤에 들어오는 옛값과 표(lease): [Nishtala 외, Scaling Memcache at Facebook (NSDI 2013)](https://www.usenix.org/conference/nsdi13/technical-sessions/presentation/nishtala), 논문의 3.2.1절
- 이 책의 정책: 지도와 승인의 허용 기준, 원본이 멈추면 승인을 거절하기
- 직접 실행(실제 Redis와 두 DB): `StaleCache`, `LostNotice`, `StaleButSafe`(실제 앱 프로세스) / 단일 JVM과 실제 Redis: `Stampede`

---

이전: [[CC-7부_여러_인스턴스와_분산_환경|7부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-9부_서비스_간_복구와_검증_방법|9부]]
