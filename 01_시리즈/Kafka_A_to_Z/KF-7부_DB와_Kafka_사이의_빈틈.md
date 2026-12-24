---
tags: [infra, spring]
---
# 7부. DB와 Kafka 사이의 빈틈 ^part-7

이전: [[KF-6부_한_번_처리했다는_말의_범위|6부]] · [[KF_학습_로드맵|학습 로드맵]] · 다음: [[KF-8부_Java와_Spring에서_동작을_확인하다|8부]]

> [!abstract] 7부에서 할 수 있게 되는 일
> DB에는 반납이 있는데 Kafka에는 없는 사고를 막아요. 편지함(Outbox)과 릴레이를 만들고, 서버 여러 대가 같은 지급을 동시에 처리해도 한 번만 주고, 순서가 뒤집힌 사건과 끝내 안 온 사건을 찾아 바로잡아요. 여기서부터는 SQLite가 아니라 PostgreSQL 17을 써요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24\|24장]] | DB 저장 직후 프로세스가 꺼지면 누가 발행할까? | 반납과 보낼 사건을 한 트랜잭션에 적어요 |
| [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25\|25장]] | 같은 이벤트와 같은 지급을 어떻게 구분할까? | 여러 서버에서 돌아도 되는 지급 코드를 써요 |
| [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-26\|26장]] | 발행 성공 뒤 전송 완료 표시만 실패하면 어떻게 할까? | 폴링 릴레이와 CDC를 비교하고 골라요 |
| [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-27\|27장]] | 늦은 사건을 무시해도 될까? | 버릴 사건과 기다릴 사건을 나누고, 어긋난 것을 맞춰요 |

---

## 24장. DB 저장 직후 프로세스가 꺼지면 누가 발행할까? ^kf-24

### 먼저 답부터

**아무도 안 해요. 그래서 "보낼 사건"도 반납과 같은 DB 트랜잭션에 적어 두고, 따로 도는 릴레이가 Kafka로 날라요.**

![[kf-24-1_한_곳에만_써요.svg]]

- DB와 Kafka는 함께 커밋되지 않아요. 순서를 어떻게 바꿔도 틈이 남아요.
- 편지함(Outbox)은 "두 곳에 쓰기"를 "한 곳에 두 줄 쓰기"로 바꿔요.
- 편지함은 **빠짐**을 막아요. 대신 같은 사건이 **두 번** 갈 수 있어요.

### 어떤 일이 있었나요

> 정산 담당이 물었어요. "반납은 1,204건인데 보상 사건은 1,201건이에요. 세 건은 어디 갔나요?" 코드는 커밋이 끝난 뒤에 Kafka로 보내고 있었어요. 세 건 모두 배포로 서버가 내려간 시각의 반납이었어요. 오류 기록은 없었어요.

이 장을 마치면 네 가지 발행 방법이 각각 언제 무엇을 잃는지 말하고, 편지함을 직접 만들 수 있어요.

### 입력과 기대값: 반납 한 건, 네 방법, 세 사고

반납 `A:R1` 한 건을 DB에 적고 Kafka에 `E1`을 알려요. 사고가 난 뒤 서비스를 다시 켜요. **DB의 반납 수와 토픽의 사건 수가 같으면** 어긋나지 않은 거예요.

| 방법 | 사이에서 꺼지면(예상) |
|---|---|
| DB 먼저, 그다음 Kafka | 반납 1, 사건 0 |
| Kafka 먼저, 그다음 DB | 반납 0, 사건 1 |
| 커밋 뒤 콜백에서 Kafka | **?** |
| 편지함에 함께 적기 | **?** |

**코드: 네 방법에서 죽는 자리**

```java src=DualWrite#ways
case 0 -> { pg.tx(giveBack); die.run(); producer.send(event).get(); }
case 1 -> { producer.send(event).get(); die.run(); pg.tx(giveBack); }
case 2 -> {
    var afterCommit = new ArrayList<Runnable>();
    pg.tx(db -> {
        afterCommit.add(() -> producer.send(event));
        return giveBack.in(db);
    });
    die.run(); afterCommit.forEach(Runnable::run);
}
case 3 -> {
    pg.tx(db -> {
        Returns.put(db, topic, "E1", key, body);
        return giveBack.in(db);
    });
    die.run(); Returns.relay(pg, producer);
}
```

#### 실행 직전: "커밋 뒤 콜백"은 안전할까요?

콜백은 커밋이 성공했을 때만 불려요. 그러니 없는 반납을 알리지는 않아요. 그럼 다 된 걸까요?

#### 실행 직후: 콜백이 불리기 전에 꺼지면 사건이 빠져요

![[kf-24-2_네_방법의_결말.svg]]

> [!quote]- 원본: 열두 가지 결말
> ```text out=java/DualWrite
> DB 먼저, 그다음 Kafka
>   두 일 사이에서 꺼짐 → 반납 1건, 사건 0건 (알림이 빠짐)
>   DB가 거절 → 반납 0건, 사건 0건
>   브로커가 없음 → 반납 1건, 사건 0건 (알림이 빠짐)
> Kafka 먼저, 그다음 DB
>   두 일 사이에서 꺼짐 → 반납 0건, 사건 1건 (없는 반납을 알림)
>   DB가 거절 → 반납 0건, 사건 1건 (없는 반납을 알림)
>   브로커가 없음 → 반납 0건, 사건 0건
> 커밋 뒤 콜백에서 Kafka
>   두 일 사이에서 꺼짐 → 반납 1건, 사건 0건 (알림이 빠짐)
>   DB가 거절 → 반납 0건, 사건 0건
>   브로커가 없음 → 반납 1건, 사건 0건 (알림이 빠짐)
> 편지함에 함께 적기
>   두 일 사이에서 꺼짐 → 반납 1건, 사건 1건
>   DB가 거절 → 반납 0건, 사건 0건
>   브로커가 없음 → 반납 1건, 사건 1건
> ```

- **커밋 뒤 콜백은 "DB 먼저"와 똑같은 줄이에요.** 이름이 다를 뿐, 커밋과 보내기 사이에 틈이 있어요. 스프링의 `@TransactionalEventListener(AFTER_COMMIT)`도 여기에 들어가요([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-30|30장]]).
- "Kafka 먼저"는 더 나빠요. 일어나지 않은 반납에 점수를 줘요. 다른 서비스는 그것이 헛소문인지 알 길이 없어요.
- 편지함만 세 사고에서 모두 두 숫자가 같아요. "브로커가 없음"에서도 편지가 DB에 남아 있다가 나중에 나갔어요.

### 편지함은 표 하나예요

**코드: 보낼 편지함**

```sql src=returns.sql#outbox
CREATE TABLE outbox (
  seq        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- 꺼내는 순서
  event_id   text NOT NULL UNIQUE,  -- 사건이 생길 때 한 번 정해요
  topic      text NOT NULL,
  record_key text NOT NULL,
  body       text NOT NULL,                                    -- 보낼 내용 그대로
  created_at timestamptz NOT NULL DEFAULT now(),
  sent_at    timestamptz  -- 브로커의 답을 받은 때
);
CREATE INDEX outbox_waiting ON outbox (seq) WHERE sent_at IS NULL;
```

**코드: 반납과 편지를 함께**

```java src=TwiceAndBack#giveBack
static boolean giveBack(Pg pg, String tenant, String ride, String eventId,
                        boolean fail) throws Exception {
    return pg.tx(db -> {
        if (!Returns.giveBack(db, tenant, ride)) return false;  // 이미 반납했어요
        String body = Returns.body(eventId, tenant, ride);
        Returns.put(db, topic, eventId, tenant + ":" + ride, body);
        if (fail) throw new IllegalStateException("요금 계산 실패");
        return true;  // 여기까지 오면 함께 커밋해요
    });
}
```

세 가지가 이 몇 줄에 들어 있어요.

1. **같은 연결**(`db`)을 써요. 편지를 다른 연결로 넣으면 다른 트랜잭션이라 아무 소용이 없어요.
2. 상태가 바뀌었을 때만 편지를 써요. 버튼을 두 번 눌러도 사건은 하나예요.
3. `event_id`는 여기서 한 번 정해요. 나중에 몇 번을 다시 보내도 같은 이름이에요([[KF-6부_한_번_처리했다는_말의_범위#^kf-21|21장]]).

**실행 결과: 두 번 누르기와 도중의 예외**

```text out=java/TwiceAndBack
R1 반납 → 됨
R1 반납을 한 번 더 → 이미 반납했어요
R2 반납 도중 예외 → 모두 되돌림
대여 표 [R1 RETURNED, R2 RIDING]
편지함 [E1 A:R1]
```

R2는 편지를 넣은 **뒤에** 예외가 났어요. 반납도 편지도 함께 없던 일이 됐어요.

**코드: 가장 단순한 릴레이**

```java src=Returns#relay
/** 안 보낸 것을 순서대로 하나씩 보내고, 답을 받은 것만 "보냈음"으로 적어요. */
public static int relay(Pg pg, KafkaProducer<String, String> producer)
        throws Exception {
    int sent = 0;
    try (var db = pg.open(); var s = db.createStatement();
         var r = s.executeQuery("""
            SELECT seq, topic, record_key, body FROM outbox
            WHERE sent_at IS NULL ORDER BY seq LIMIT 100""")) {
        while (r.next()) {
            var record = new ProducerRecord<>(r.getString("topic"),
                    r.getString("record_key"), r.getString("body"));
            producer.send(record).get();  // 답을 기다려요
            long seq = r.getLong("seq");
            pg.run("UPDATE outbox SET sent_at = now() WHERE seq = ?", seq);
            sent++;
        }
    }
    return sent;
}
```

```mermaid
sequenceDiagram
    participant S as 반납 서비스
    participant D as DB
    participant R as 릴레이
    participant K as Kafka
    S->>D: 반납 + 편지(E1) 함께 커밋
    S-->>S: 손님에게 "반납됐어요"
    R->>D: 안 보낸 편지 있나요?
    D-->>R: E1
    R->>K: E1
    K-->>R: 저장했어요
    R->>D: E1에 "보냈음"
```

손님은 릴레이를 기다리지 않아요. 그래서 Kafka가 느려도 반납 버튼은 느려지지 않아요.

### 일부러 깨 봐요: 브로커가 2초 얼어붙어요

꺼지는 일만 문제가 아니에요. 반납 60건이 50ms마다 하나씩 오는 동안 브로커를 2초 얼렸어요. 보내기의 제한 시간은 1초예요.

![[kf-24-3_브로커가_얼어붙은_2초.svg]]

**실행 결과: 세 방법이 치른 값**

```text out=java/BrokerAway
트랜잭션 안에서 보내고 기다리기
  반납 성공 36/60, 사건이 빠진 반납 0건, 반납 없이 나간 사건 2건
  DB 연결을 쥔 시간 최대 1,040ms
커밋 뒤 콜백에서 보내기
  반납 성공 60/60, 사건이 빠진 반납 20건, 반납 없이 나간 사건 0건
  DB 연결을 쥔 시간 최대 46ms
편지함에 적고 릴레이가 보내기
  반납 성공 60/60, 사건이 빠진 반납 0건, 반납 없이 나간 사건 0건
  DB 연결을 쥔 시간 최대 47ms
```

- **트랜잭션 안에서 보내고 기다리면** 반납 자체가 실패해요. Kafka의 사고가 반납 화면의 사고가 됐어요. DB 연결도 1초 넘게 쥐고 있어서, 몰리는 시간에는 연결이 바닥나요. "반납 없이 나간 사건"도 있어요. 보내기가 시간 초과로 실패해서 되돌렸는데, 얼어붙었던 브로커가 깨어나 **그 요청을 처리했어요.** 시간 초과는 "안 됐다"가 아니라 "모른다"예요([[KF-3부_보내는_쪽의_성공_조건#^kf-11|11장]]).
- **커밋 뒤 콜백은** 반납은 다 됐지만 사건이 20건쯤 빠졌어요. 서버가 한 번도 안 꺼졌는데도요.
- **편지함은** 반납도 사건도 빠지지 않았어요. 사건이 최대 2초 늦었을 뿐이에요.

### 고치고 다시 재요: 편지함으로

위 표의 마지막 줄이 고친 결과예요. 대신 새로 챙길 일이 생겼어요.

| 새로 생긴 일 | 하는 법 |
|---|---|
| 릴레이가 멈춘 것을 알아채기 | **가장 오래된** 안 보낸 편지의 나이를 재요. 편지 수보다 먼저 알려 줘요 |
| 표가 커지는 것 | 보낸 편지를 며칠 뒤 지워요. 안 보낸 것만 담은 색인(`WHERE sent_at IS NULL`)을 써요 |
| 두 번 가는 것 | 받는 쪽에서 사건 ID와 업무 키로 막아요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25\|25장]]) |
| 순서 | 같은 열쇠의 편지는 순서대로 하나씩([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-26\|26장]]) |

**남는 위험**: 편지함은 DB에서 Kafka까지의 빠짐만 막아요. 편지를 **넣는 것 자체를 잊은** 코드(다른 화면, 관리자의 SQL)는 못 막아요. 그래서 반납과 지급의 수를 맞춰 보는 대사가 따로 필요해요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-27|27장]]).

### 무엇을 고를까요

| 방법 | 고를 때 | 고르지 말 때 |
|---|---|---|
| 커밋 뒤에 바로 보내기 | 빠져도 되는 소식(화면 새로 고침, 캐시 지우기) | 돈, 점수, 다른 서비스의 상태 |
| 편지함과 릴레이 | 빠지면 안 되는 사건. **여기서 시작해요** | DB가 없는 서비스 |
| Kafka에만 쓰고 DB는 그것을 읽어서 만들기 | 기록이 원본인 설계(이벤트 소싱) | 쓰자마자 읽어야 하는 화면 |

> [!note]- 더 깊이: DB와 Kafka를 2단계 커밋으로 묶으면
> 두 저장소에 "커밋할 준비 됐나요?"를 먼저 묻고, 둘 다 됐다고 할 때 커밋하는 방법이에요. 4.2.2의 Kafka 클라이언트에는 이 용도의 설정(`transaction.two.phase.commit.enable`)이 있지만 기본으로 꺼져 있어요. 켜면 준비만 해 둔 트랜잭션이 저절로 끝나지 않아서, 조정하는 프로그램이 죽으면 뒤의 레코드가 계속 막혀요([[KF-6부_한_번_처리했다는_말의_범위#^kf-22|22장]]). 이 책에서는 쓰지 않아요.

> [!note]- 더 깊이: DB도 Kafka도 없이 "보냈다고 치기"는 어떤가요
> 파일에 적어 두고 나중에 보내는 방법도 결국 두 곳(DB와 파일)에 쓰기예요. 두 곳이 되는 순간 틈이 다시 생겨요. 편지함의 핵심은 표라는 모양이 아니라 **업무 데이터와 같은 트랜잭션**이라는 점이에요.

### 스스로 확인하기

**핵심 세 문장**

1. 커밋 뒤에 보내는 코드는 커밋과 보내기 사이에서 사건을 잃어요.
2. 반납과 보낼 사건을 한 DB 트랜잭션에 적으면 둘은 늘 함께 있거나 함께 없어요.
3. 편지함은 빠짐을 막고, 중복은 받는 쪽이 막아요.

**직접 바꿔 볼 과제**: `TwiceAndBack`에서 편지를 `pg.run(...)`(다른 연결)으로 넣어 보세요. R2의 예외 뒤에 편지함에는 무엇이 남을까요? [[KF_연습문제#^ex-24|연습문제 24]] · [[KF_연습문제_해설#^sol-24|해설 24]]

**면접 질문**: "DB 저장과 Kafka 발행을 함께 보장하려면 어떻게 합니까?" [[KF_면접_질문#^iv-24|면접 질문 24]]

- 꼬리 질문: AFTER_COMMIT 리스너에서 발행하면 충분하지 않나요?

**다음 장으로 넘어갈 기준**: 네 방법의 결말 표를 안 보고 채울 수 있으면 돼요. 이제 두 번 도착한 사건을 받는 쪽으로 가요.

### 출처

- 확정의 범위가 한 시스템 안이라는 것: [Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)의 Message Delivery Semantics
- 편지함의 모양과 변경 기록으로 나르는 방법: [Debezium 3.8, Outbox Event Router](https://debezium.io/documentation/reference/3.8/transformations/outbox-event-router.html)
- 직접 실행: `java/DualWrite`, `java/TwiceAndBack`, `java/BrokerAway`. **증거의 수준**: PostgreSQL 17 컨테이너와 브로커 한 대. DB의 데이터는 메모리에 두어서, DB가 정전에서 살아남는지는 여기서 보지 않았어요. 브로커는 신호로 얼렸다 깨웠어요. 확인한 날 2026-12-24.

---

## 25장. 같은 이벤트와 같은 지급을 어떻게 구분할까? ^kf-25

### 먼저 답부터

**열쇠를 두 개 둬요. 사건 ID는 "이 소식을 본 적 있나"를, 업무 키는 "이 일을 이미 했나"를 답해요. 마지막 판정은 코드가 아니라 DB의 고유 제약이 해요.**

![[kf-25-1_두_번_물어요.svg]]

- 다른 사건이 같은 지급을 요구할 수 있어요. 사건 ID만으로는 못 막아요.
- "먼저 조회하고 없으면 넣기"는 서버가 둘이면 뚫려요.
- 열쇠가 같은데 **내용이 다르면** 성공도 실패도 아니에요. 따로 보관해요.

### 어떤 일이 있었나요

> 소비자를 두 대로 늘린 날 중복 지급이 다시 나왔어요. 코드에는 "이미 지급했는지 조회" 줄이 있었어요. 두 서버가 같은 1초에 조회했고, 둘 다 "없음"을 봤어요.

이 장을 마치면 서버 몇 대가 동시에 처리해도 한 번만 지급하는 코드를 쓰고, 그 결과를 네 가지로 나눠 기록할 수 있어요.

### 입력과 기대값: 기준 세 줄, 한 번 멈춤, 한 번 더 읽기

처음에 E1을 지급만 하고 멈춰요. 다시 켜서 끝까지 읽고, 마지막 충돌도 한 번 더 읽어요.

| 읽는 것 | 예상 판정 | 까닭 |
|---|---|---|
| 0번 E1,200 | APPLIED | 처음이에요 |
| 0번 E1,200 다시 | REPLAY | 같은 사건, 같은 내용 |
| 1번 E2,200 | **?** | 새 사건이지만 같은 대여예요 |
| 2번 E1,900 | **?** | 같은 사건 ID인데 금액이 달라요 |

### 표 네 개가 네 질문에 답해요

**코드: 수신 기록과 지급 원장**

```sql src=rewards.sql#inbox
CREATE TABLE inbox (                     -- 수신 기록: 이 사건을 처리한 적이 있나?
  tenant_id text, consumer text, event_id text,
  content     text NOT NULL,             -- 업무 값만 이어 붙인 것(비교용)
  received_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, consumer, event_id)
);
CREATE TABLE payout (  -- 지급 원장: 이 대여에 이 규칙으로 준 적이 있나?
  tenant_id text, ride_id text, reward_rule text,
  user_id   text NOT NULL,
  points    int  NOT NULL,
  event_id  text NOT NULL,               -- 처음 지급하게 한 사건
  paid_at   timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, ride_id, reward_rule)
);
```

**코드: 여러 서버가 함께 돌려도 되는 지급**

SQL 다섯 문장이 먼저예요.

```java src=lab/Rewards#sql
static final String
    NEW_RECEIPT = "INSERT INTO inbox VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING",
    FIRST_RECEIPT = """
        SELECT content FROM inbox
        WHERE tenant_id = ? AND consumer = ? AND event_id = ?""",
    NEW_PAYOUT = """
        INSERT INTO payout VALUES (?, ?, 'RETURN', ?, ?, ?)
        ON CONFLICT DO NOTHING""",
    FIRST_PAYOUT = """
        SELECT user_id, points FROM payout
        WHERE tenant_id = ? AND ride_id = ? AND reward_rule = 'RETURN'""",
    ADD_BALANCE = """
        INSERT INTO balance VALUES (?, ?, ?) ON CONFLICT (tenant_id, user_id)
        DO UPDATE SET points = balance.points + EXCLUDED.points""";
```

처리는 이 순서예요.

```java src=lab/Rewards#apply
public static String apply(Connection db, Event e) throws SQLException {
    // 1. 같은 사건인가? 다른 서버가 처리 중이면 그쪽이 끝날 때까지 여기서 기다려요
    if (run(db, NEW_RECEIPT, e.tenant(), CONSUMER, e.id(), e.content()) == 0) {
        String first = rows(db, FIRST_RECEIPT,
                e.tenant(), CONSUMER, e.id()).get(0);
        return first.equals(e.content()) ? "REPLAY"
                : keep(db, e, "같은 사건 ID, 다른 내용");
    }
    // 2. 같은 지급인가?
    if (run(db, NEW_PAYOUT,
            e.tenant(), e.ride(), e.user(), e.points(), e.id()) == 0) {
        String first = rows(db, FIRST_PAYOUT, e.tenant(), e.ride()).get(0);
        return first.equals(e.user() + " " + e.points()) ? "SAME_GRANT"
                : keep(db, e, "같은 지급, 다른 값");
    }
    // 3. 새로 지급했을 때만 잔액을 더해요
    run(db, ADD_BALANCE, e.tenant(), e.user(), e.points());
    return "APPLIED";
}
```

모양이 같은 일을 두 번 해요. **일단 넣어 보고, 막히면 먼저 있던 것과 견줘요.** 조회부터 하지 않는 까닭은 잠시 뒤에 나와요.

#### 실행 직전: 충돌을 다시 읽으면 충돌이 두 줄 될까요?

#### 실행 직후: 몇 번을 읽어도 한 줄이에요

**실행 결과: 세 번 켠 소비자**

```text out=java/Inbox
0번 E1,200 → APPLIED
  멈춤. 저장한 위치 null
0번 E1,200 → REPLAY
1번 E2,200 → SAME_GRANT
2번 E1,900 → CONFLICT
  멈춤. 저장한 위치 2
2번 E1,900 → CONFLICT
  멈춤. 저장한 위치 3
수신 기록 [E1 A|R1|RETURN|U1|200, E2 A|R1|RETURN|U1|200]
지급 원장 [A R1 200 E1]
충돌 [2번 E1 같은 사건 ID, 다른 내용 OPEN]
잔액 1,200점
```

충돌은 **원래 있던 자리**(토픽, 파티션, 오프셋)를 열쇠로 보관해요. 그래서 다시 읽어도 한 줄이에요. 먼저 받은 E1의 내용과 200점 지급은 건드리지 않았어요.

**코드: 충돌 보관과 잔액**

```sql src=rewards.sql#conflict
CREATE TABLE conflict (                  -- 충돌 보관: 사람이 봐야 하는 것
  cluster_id text, topic_id text, partition_no int, source_offset bigint,
  consumer text,
  event_id text NOT NULL, reason text NOT NULL, content text NOT NULL,
  state text NOT NULL DEFAULT 'OPEN',    -- OPEN → RESOLVED
  PRIMARY KEY (cluster_id, topic_id, partition_no, source_offset, consumer)
);
CREATE TABLE balance (  -- 화면에 빨리 보여 줄 잔액. 원장에서 다시 만들 수 있어요
  tenant_id text, user_id text, points int NOT NULL,
  PRIMARY KEY (tenant_id, user_id)
);
```

판정마다 위치를 저장할지가 갈려요.

| 결과 | 뜻 | 위치 저장 |
|---|---|---|
| APPLIED, REPLAY, SAME_GRANT | 끝난 일 | 해요 |
| CONFLICT | 사람이 볼 것으로 **보관까지** 끝남 | 해요. 뒤의 정상 사건을 막지 않아요 |
| DB 연결 실패, 교착 상태, 직렬화 실패(40001) | 이번에만 안 됨 | 안 해요. 처음부터 다시 |
| 커밋했는데 답이 없음 | 됐는지 모름 | 안 해요. 다시 처리하면 열쇠가 답해 줘요 |

마지막 줄을 직접 만들어 봤어요. DB는 커밋했는데 "됐어요"라는 답만 끊었어요.

**실행 결과: 커밋의 답이 사라졌을 때**

```text out=java/CommitUnknown
1번째 처리 → 예외 08006. 됐는지 몰라요. 위치를 저장하지 않아요
  다른 연결로 본 원장: 1건
2번째 처리 → REPLAY
  다른 연결로 본 원장: 1건
```

예외를 받았다고 되돌아간 것이 아니에요. 그래도 다시 처리하면 REPLAY라서 한 번이에요. **모르겠으면 다시 해도 되게** 만든 것이 이 코드의 힘이에요.

### 일부러 깨 봐요: 먼저 조회하고, 없으면 넣어요

**코드: 두 서버가 같은 순간에**

```java src=TwoAtOnce#look
boolean paid = !Pg.rows(db, """
    SELECT 1 FROM payout
    WHERE tenant_id = 'A' AND ride_id = 'R1'""").isEmpty();
bothLooked.await();                  // 둘 다 "아직 없네"를 본 순간이에요
if (!paid) Pg.run(db, "INSERT INTO payout VALUES ('A', 'R1', 200)");
```

지급이 **2건** 됐어요. 조회와 삽입 사이에 남의 삽입이 끼어들 수 있어요. 트랜잭션으로 묶어도 마찬가지예요. PostgreSQL의 기본 격리 수준(READ COMMITTED)은 "아직 없는 줄"을 지켜 주지 않아요.

### 고치고 다시 재요: 고유 키가 줄을 세워요

![[kf-25-2_동시에_두_대.svg]]

**실행 결과: 여섯 장면**

```text out=java/TwoAtOnce
먼저 조회하고 넣기 → 지급 2건
고유 키에 맡기기
  앞 서버가 커밋 → 뒤 서버 SAME_GRANT (기다렸다가)
  앞 서버가 되돌림 → 뒤 서버 APPLIED (기다렸다가)
  B 지역의 R1 → 뒤 서버 APPLIED (바로)
  같은 지급인데 900점 → 뒤 서버 CONFLICT (기다렸다가)
  지급 원장 [A:R1 200, A:R2 200, A:R3 200, A:R4 200, B:R1 200]
  충돌 [E4b 같은 지급, 다른 값]
300건을 두 서버가 동시에 → {APPLIED=300, SAME_GRANT=300}
  지급 300건, 원장 합계 60,000점, 잔액 60,000점
```

- 뒤 서버는 앞 서버의 **결말을 기다렸어요.** 커밋되면 0줄, 되돌리면 자기 것이 들어가요. 조회로는 이 기다림을 만들 수 없어요.
- `B:R1`은 기다리지 않았어요. 열쇠에 지역이 들어 있어서 다른 지급이에요.
- 900점을 요구한 것은 "이미 있으니 성공"으로 넘기지 않고 충돌로 남겼어요.

`ON CONFLICT DO NOTHING`이 돌려주는 것은 "0줄"뿐이에요. 왜 막혔는지는 말해 주지 않으니, 있던 것을 읽어 견주는 줄이 꼭 필요해요.

잔액 칸도 같은 틈을 가지고 있어요. 반납 200건을 서버 네 대가 두 번씩 받게 했어요.

![[kf-25-3_원장과_잔액.svg]]

> [!quote]- 원본: 잔액을 더하는 세 방법
> ```text out=java/BalanceDrift
> 막혔는지 안 보고 늘 더하기
>   원장 합계 40,000점, 잔액 80,000점 → 40,000점 차이
> 잔액을 읽고, 계산해서, 덮어쓰기
>   원장 합계 40,000점, 잔액 33,600점 → -6,400점 차이
> 새로 지급했을 때만 DB에서 더하기
>   원장 합계 40,000점, 잔액 40,000점 → 같아요
> ```

원장은 세 번 다 맞았어요. 잔액만 틀렸어요. **새로 지급한 줄이 생겼을 때만**, 그리고 **DB에서 `points = points + 200`으로** 더해야 해요. 잔액은 빨리 보여 주려고 둔 사본이고, 진실은 원장이에요. 틀리면 원장에서 다시 만들어요.

**남는 위험**: 수신 기록은 언젠가 지워요. 지운 뒤에 옛 사건을 다시 읽으면 어떻게 될까요?

**실행 결과: 40일 전 사건을 다시 읽기**

```text out=java/AfterCleanup
처음 → APPLIED
30일 지난 수신 기록 지우기 → 1줄
40일 전 것을 다시 읽으면 → SAME_GRANT, 지급 1건
```

지급 원장의 열쇠가 막았어요. 수신 기록만 있던 서비스였다면 두 번 지급했을 거예요. 수신 기록은 **토픽의 보관 기간보다 길게**, 돈의 원장은 **지우지 않고** 둬요.

### 무엇을 고를까요

| 열쇠 | 답하는 질문 | 예 | 없으면 |
|---|---|---|---|
| 사건 ID | 이 소식을 처리했나? | `(A, rewards, E1)` | 다시 읽을 때마다 업무 코드가 돌아요 |
| 업무 키 | 이 일을 했나? | `(A, R1, RETURN)` | 다른 ID의 같은 요청이 두 번 지급돼요 |
| 원래 자리 | 이 충돌을 보관했나? | `(클러스터, 토픽 ID, 0, 2, rewards)` | 다시 읽을 때마다 충돌이 늘어요 |

돈이 걸렸으면 업무 키는 **꼭** 둬요. 사건 ID는 업무 키를 정하기 어려운 일(알림 보내기, 로그)에서 특히 값져요.

> [!note]- 더 깊이: 내용은 무엇끼리 견주나요
> 받은 글자를 통째로 견주면 가짜 충돌이 생겨요. JSON의 필드 순서가 바뀌거나, 추적 ID가 새로 붙거나, 선택 필드가 하나 늘어도 글자가 달라지니까요. 그래서 **업무 값만** 정해진 순서로 이은 것(`A|R1|RETURN|U1|200`)을 저장하고 견줘요. 필드를 더할 때 이 목록에 넣을지도 함께 정해요([[KF-9부_실패한_레코드를_다루다#^kf-35|35장]]).

> [!note]- 더 깊이: 거절당한 뒤 같은 트랜잭션에서 할 수 있는 일
> DB마다 달라요. PostgreSQL은 문장 하나가 오류를 내면 그 트랜잭션의 나머지를 모두 거절해요.
>
> ```text out=java/AfterRefusal
> 그냥 INSERT
>   넣기 → 23505 duplicate key value violates unique constraint payout_pkey
>   이어서 조회 → 25P02 current transaction is aborted, commands ignored until end of transaction block
> SAVEPOINT를 찍고 INSERT
>   넣기 → 23505 duplicate key value violates unique constraint payout_pkey
>   이어서 조회 → [E1]
> ON CONFLICT DO NOTHING
>   넣기 → 0줄
>   이어서 조회 → [E1]
> REPEATABLE READ에서, 내가 시작한 뒤에 남이 지급했다면
>   넣기 → 40001 could not serialize access due to concurrent update
> ```
>
> 그래서 `DuplicateKeyException`을 잡아서 이어 가는 코드는 PostgreSQL에서 다음 줄이 터져요. `ON CONFLICT DO NOTHING`은 오류가 아니라서 이어 갈 수 있어요. 격리 수준을 REPEATABLE READ로 올렸다면 40001이 날 수 있고, 이때는 **트랜잭션 전체를** 처음부터 다시 해요. MySQL의 InnoDB는 중복 키 오류가 그 문장만 되돌려서 동작이 달라요. 쓰는 DB에서 직접 확인해요.

> [!note]- 더 깊이: 토픽 이름 대신 토픽 ID
> 토픽을 지우고 같은 이름으로 다시 만들면 오프셋이 0부터 다시 시작해요. 이름과 오프셋만 열쇠로 쓰면 새 토픽의 2번이 옛 토픽의 2번 충돌로 보여요. 토픽 ID는 만들 때마다 달라요. 재처리하려고 다른 토픽에 다시 보낸 사건도 자리가 바뀌니, 충돌 줄에는 사건 ID도 함께 적어요.

### 스스로 확인하기

**핵심 세 문장**

1. 사건 ID는 같은 소식을, 업무 키는 같은 일을 알아봐요.
2. 먼저 조회하지 않고 넣어 본 뒤, 막히면 있던 것과 견줘요.
3. 잔액은 새 지급 줄이 생겼을 때만 같은 트랜잭션에서 더해요.

**직접 바꿔 볼 과제**: `Rewards.apply`에서 지급 원장을 수신 기록보다 먼저 물으면 기준 세 줄의 판정이 어떻게 달라질까요? [[KF_연습문제#^ex-25|연습문제 25]] · [[KF_연습문제_해설#^sol-25|해설 25]]

**면접 질문**: "컨슈머가 여러 대일 때 중복 처리를 어떻게 막습니까?" [[KF_면접_질문#^iv-25|면접 질문 25]]

- 꼬리 질문: Redis에 처리한 ID를 넣어 두면 안 되나요?

**다음 장으로 넘어갈 기준**: 네 판정마다 DB에 남는 줄과 위치 저장 여부를 말할 수 있으면 돼요. 받는 쪽이 튼튼해졌으니, 이제 보내는 쪽 릴레이가 두 번 보내는 까닭을 봐요.

### 출처

- `ON CONFLICT DO NOTHING`과 READ COMMITTED에서의 기다림: [PostgreSQL 17, INSERT](https://www.postgresql.org/docs/17/sql-insert.html), [PostgreSQL 17, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html)
- 토픽 ID: [Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)
- 직접 실행: `java/Inbox`(시나리오 [[KF_검증_기록과_참고자료#^b03|B03]], [[KF_검증_기록과_참고자료#^b04|B04]], [[KF_검증_기록과_참고자료#^b05|B05]]), `java/TwoAtOnce`([[KF_검증_기록과_참고자료#^b06|B06]]), `java/BalanceDrift`, `java/CommitUnknown`, `java/AfterRefusal`, `java/AfterCleanup`. **증거의 수준**: PostgreSQL 17에 서로 다른 연결로 동시에 붙었어요. MySQL의 동작은 문서로만 확인했고 실행하지 않았어요. 확인한 날 2026-12-24.

---

## 26장. 발행 성공 뒤 전송 완료 표시만 실패하면 어떻게 할까? ^kf-26

### 먼저 답부터

**또 보내요. 릴레이는 "보냈음"이 없는 편지를 안 보낸 것으로 보니까요. 폴링이든 CDC든 같아요. 그래서 같은 사건 ID로 다시 보내고, 받는 쪽이 걸러요.**

![[kf-26-1_폴링과_CDC.svg]]

- 보내기와 적기는 **또 하나의 두 곳 쓰기**예요. 틈이 없는 릴레이는 없어요.
- 릴레이를 여러 대 켜면 순서가 뒤집힐 수 있어요. 나누는 단위를 열쇠로 해야 해요.
- CDC는 표를 되풀이해 묻지 않는 대신, 멈춘 동안 DB의 디스크를 쥐고 있어요.

### 어떤 일이 있었나요

> 릴레이가 느려서 두 대로 늘렸어요. 처리량은 두 배가 됐어요. 다음 날 지도에 "대여 중"인 자전거가 거치대에 가만히 서 있었어요. 토픽을 열어 보니 "반납됨"이 "대여 중"보다 먼저 들어가 있었어요.

이 장을 마치면 폴링 릴레이를 안전하게 여러 대 돌리고, CDC로 바꿀 때 얻는 것과 새로 떠안는 것을 말할 수 있어요.

### 입력과 기대값: 편지 20통, 세 번의 죽음

릴레이가 편지를 보내고 브로커의 답까지 받은 뒤, **"보냈음"을 적기 직전에** 세 번 죽어요.

| 볼 것 | 예상 |
|---|---|
| 토픽의 줄 수 | **?** |
| 서로 다른 사건 | 20 |
| 지급 | 20 |

#### 실행 직전: 토픽은 몇 줄일까요?

#### 실행 직후: 23줄이에요. 죽을 때마다 한 줄씩 늘었어요

![[kf-26-2_적기_전에_세_번.svg]]

> [!quote]- 원본: 릴레이를 세 번 죽인 결과
> ```text out=java/SentNotMarked
> 5통째를 보내고 적기 전에 죽음 → 토픽 5줄, "보냈음" 4통
> 4통째를 보내고 적기 전에 죽음 → 토픽 9줄, "보냈음" 7통
> 7통째를 보내고 적기 전에 죽음 → 토픽 16줄, "보냈음" 13통
> 끝까지 실행 → 토픽 23줄, "보냈음" 20통
> 서로 다른 사건 20건, 처리 결과 {APPLIED=20, REPLAY=3}, 지급 20건
> ```

두 번 간 세 통은 사건 ID가 같아서 REPLAY로 걸러졌어요. 편지함과 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]의 수신 기록은 **한 짝**이에요. 한쪽만 있으면 빠지거나 겹쳐요.

순서를 바꿔 "보냈음"을 먼저 적으면 어떨까요? 그러면 적고 나서 꺼졌을 때 빠져요. [[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]의 표와 똑같아요.

### 일부러 깨 봐요: 릴레이를 두 대로 늘려요

자전거 6대의 상태 편지 1,200통을 두 대가 날라요. 세 방법으로요.

**실행 결과: 두 번 간 것과 순서가 뒤집힌 것**

```text out=java/TwoRelays
둘 다 안 보낸 것을 앞에서부터
  토픽 1920줄(사건 1200건), 두 번 간 것 720건, 자전거 안에서 순서가 뒤집힌 것 0건
SKIP LOCKED로 겹치지 않게 나눠 갖기
  토픽 1200줄(사건 1200건), 두 번 간 것 0건, 자전거 안에서 순서가 뒤집힌 것 140건
열쇠 묶음마다 릴레이 한 대
  토픽 1200줄(사건 1200건), 두 번 간 것 0건, 자전거 안에서 순서가 뒤집힌 것 0건
```

첫째 방법은 둘이 같은 편지를 집어서 수백 통이 두 번 갔어요. 둘째는 DB가 "남이 잡은 줄은 건너뛰기"를 해 줘서 중복은 사라졌어요.

**코드: 겹치지 않게 나눠 갖기**

```java src=TwoRelays#skip
String take = """
    SELECT seq, topic, record_key, body FROM outbox WHERE sent_at IS NULL
    ORDER BY seq LIMIT 20 FOR UPDATE SKIP LOCKED""";  // 남이 잡은 줄은 건너뛰어요
```

그런데 순서가 뒤집혔어요.

![[kf-26-3_나눠_가지면.svg]]

### 고치고 다시 재요: 열쇠마다 릴레이 한 대

**코드: 열쇠 묶음을 잠그고 그 안에서만 순서대로**

```java src=TwoRelays#bucket
var lock = Pg.rows(mine, "SELECT pg_try_advisory_lock(26, ?)", bucket);
if (lock.equals(List.of("false"))) continue;           // 다른 릴레이가 맡았어요
String take = """
    SELECT seq, topic, record_key, body FROM outbox
    WHERE sent_at IS NULL AND abs(hashtext(record_key)) %% 8 = %d
    ORDER BY seq LIMIT 20""".formatted(bucket);
```

셋째 방법은 중복도 뒤집힘도 0이에요. Kafka가 파티션마다 소비자 한 명을 두는 것([[KF-4부_누구에게_어떤_순서로_보일까#^kf-12|12장]])과 같은 생각이에요. 순서가 필요한 단위를 한 손에 맡겨요. 잠금은 DB 연결에 붙어 있어서, 릴레이가 죽어 연결이 끊기면 저절로 풀려요.

릴레이가 **죽지 않고 얼면** 어떻게 될까요? 잠금 대신 맡은 기한(lease)을 적어 두는 방법으로 봤어요.

**코드: 기한을 정해 맡기**

```java src=Lease#take
String take = """
    UPDATE outbox SET owner = ?, attempts = attempts + 1,
                      lease_until = now() + interval '2 seconds'
    WHERE seq = (SELECT seq FROM outbox
                 WHERE sent_at IS NULL AND coalesce(lease_until < now(), true)
                 ORDER BY seq LIMIT 1 FOR UPDATE SKIP LOCKED)
    RETURNING seq""";
```

**실행 결과: 맡은 뒤 얼어붙은 릴레이**

```text out=java/Lease
A가 맡음 → [릴레이A 1]. 보내기 전에 얼어붙음
릴레이B: 보냄, "보냈음" 적기 → 됨
릴레이A: 보냄, "보냈음" 적기 → 0줄. 이미 내 것이 아니에요
토픽 [0번 E1,200, 1번 E1,200], 편지함 [릴레이B 2 true]
```

기한이 지나 B가 보냈고, 깨어난 A도 보냈어요. `owner = ?` 조건은 **표시**를 지켰지만, 이미 떠난 편지를 불러들이지는 못해요. [[KF-5부_읽은_위치와_끝낸_위치#^kf-18|18장]]에서 본 "늦게 깨어난 옛 주인"과 같은 일이에요. 여기서도 마지막 방어는 받는 쪽의 사건 ID예요.

**남는 위험**: 묶음 하나의 편지가 계속 실패하면 그 묶음 전체가 멈춰요. 몇 번 실패하면 사람에게 알리고, 건너뛸지는 순서가 필요한 업무인지 보고 정해요([[KF-9부_실패한_레코드를_다루다#^kf-33|33장]]).

### 번호로 이어 읽으면 편지를 잃어요

"마지막으로 본 번호 뒤"만 찾으면 `sent_at` 칸이 없어도 될 것 같아요. 해 봤어요.

**실행 결과: 앞 번호를 받고 늦게 커밋한 반납**

```text out=java/LateCommit
1번째 바퀴 → 마지막 번호 뒤 [2 E2], 안 보낸 것 [2 E2]
  느린 반납이 이제 커밋했어요(번호 1)
2번째 바퀴 → 마지막 번호 뒤 [], 안 보낸 것 [1 E1]
찾은 편지 → 마지막 번호로 1통, 표시로 2통
```

번호는 **넣을 때** 정해지고, 보이는 것은 **커밋할 때**예요. 1번을 받은 느린 트랜잭션이 커밋하기 전에 2번을 봐 버리면, 1번은 영영 지나가요. 그래서 폴링은 번호가 아니라 **안 보낸 표시**로 찾아요.

같은 자전거의 편지 둘은 이렇게 엇갈리지 않아요. 편지를 넣기 전에 그 자전거의 줄을 `UPDATE`해서 잠갔다면, 뒤의 트랜잭션은 앞의 커밋을 기다린 뒤에 번호를 받거든요. **업무 줄을 먼저 바꾸고 편지를 나중에** 넣는 순서를 지켜요.

### CDC: 표 대신 DB의 변경 기록을 읽어요

DB는 모든 변경을 일지(PostgreSQL에서는 WAL)에 먼저 적어요. **CDC**(change data capture)는 이 일지를 이어 읽어요. 여기서는 Kafka Connect 위에서 도는 Debezium 3.8.0을 썼어요. 코드는 없고 설정만 있어요.

**코드: 편지함을 지켜보는 커넥터(PG_PORT와 SCHEMA는 실습 도구가 채워요)**

```json src=outbox-connector.json
{
  "connector.class": "io.debezium.connector.postgresql.PostgresConnector",
  "plugin.name": "pgoutput",
  "database.hostname": "127.0.0.1",
  "database.port": "PG_PORT",
  "database.dbname": "lab",
  "database.user": "postgres",
  "database.password": "lab",
  "topic.prefix": "SCHEMA",
  "slot.name": "SCHEMA",
  "publication.name": "SCHEMA",
  "publication.autocreate.mode": "filtered",
  "table.include.list": "SCHEMA.outbox",
  "snapshot.mode": "initial",
  "tombstones.on.delete": "false",
  "transforms": "outbox",
  "transforms.outbox.type": "io.debezium.transforms.outbox.EventRouter",
  "transforms.outbox.table.field.event.id": "event_id",
  "transforms.outbox.table.field.event.key": "record_key",
  "transforms.outbox.table.field.event.payload": "body",
  "transforms.outbox.route.by.field": "topic",
  "transforms.outbox.route.topic.replacement": "${routedByValue}"
}
```

```mermaid
sequenceDiagram
    participant W as DB 변경 기록(WAL)
    participant C as Debezium
    participant K as Kafka
    C->>W: 처음이면 표의 지금 모습을 한 번 읽기(스냅샷)
    C->>K: 있던 편지들
    loop 계속
        W-->>C: 새 편지가 커밋됐어요
        C->>K: 편지
    end
    C->>K: 60초마다: 여기까지 읽었어요(connect-offsets)
    C->>W: 여기까지는 지워도 돼요(복제 슬롯)
```

**실행 결과: 처음 켜기, 죽이기, 다시 켜기**

```text out=java/Cdc
커넥터를 만들기 전에 있던 편지 3통 → 토픽 3줄 (처음 사진 찍기)
새 편지 1통 → 2초 안에 도착
20통까지 보냄. 토픽 20줄, 편지함의 sent_at을 적은 줄 0
일꾼을 죽이고 5통 더. DB가 못 지우고 쥐고 있는 변경 기록 39 MB
다시 켠 뒤 → 토픽 45줄, 서로 다른 사건 25건, 두 번 나온 사건 20건
모두 처리하면 → {APPLIED=25, REPLAY=20}, 지급 25건
넣고 같은 트랜잭션에서 지운 편지 → 그래도 도착. 편지함에 남은 줄 0
```

![[kf-26-4_CDC도_다시_보내요.svg]]

- `sent_at`은 한 줄도 안 적었어요. CDC에서는 표가 아니라 **Kafka의 토픽**에 어디까지 읽었는지 적어요. 편지를 넣자마자 같은 트랜잭션에서 지워도 일지에는 남아서 도착해요. 표가 늘 비어 있게 할 수 있어요.
- 그 위치는 기본 **60초마다** 저장해요(`offset.flush.interval.ms`). 저장하기 전에 죽어서 20통을 처음부터 다시 보냈어요. 폴링 릴레이보다 중복이 훨씬 많아요.
- 일꾼이 멈춘 사이에 다른 표에 4만 줄을 넣었어요. 편지함과 상관없는 일인데도 DB는 일지 39MB를 지우지 못하고 쥐고 있었어요. **커넥터를 며칠 방치하면 DB의 디스크가 차요.** 이 자리를 복제 슬롯(replication slot)이라고 하고, 커넥터를 지워도 슬롯은 저절로 안 없어져요.

### 무엇을 고를까요

| | 폴링 릴레이 | CDC(Debezium) |
|---|---|---|
| 새로 띄울 것 | 우리 코드 한 조각 | Kafka Connect, 커넥터, DB의 논리 복제 권한 |
| 늦는 시간 | 묻는 간격([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24\|24장]]의 실습은 50ms) | 커밋되는 대로. 간격이 없어요 |
| DB의 부담 | 되풀이하는 조회와 `UPDATE` | 일지 읽기. 멈추면 **디스크** |
| 어디까지 했나 | 표의 칸 | Kafka의 토픽과 DB의 슬롯 |
| 꺼졌다 켜지면 다시 보내는 양 | 보내던 묶음 하나 | 마지막 저장 뒤의 모두 |
| 순서 | 우리가 열쇠별로 지켜요 | 커밋된 순서 |
| 처음 켤 때 | 안 보낸 것부터 | 스냅샷. 옛 편지도 나갈 수 있어요 |

**폴링에서 시작해요.** 편지가 초당 수백 통을 넘어 조회가 부담이 되거나, 이미 Connect를 운영하는 팀이 있을 때 CDC로 옮겨요. 어느 쪽이든 받는 쪽의 코드는 그대로예요.

CDC로 편지함이 아니라 **업무 표를 바로** 내보내는 길도 있어요. 빠르지만 표의 칸 이름이 그대로 다른 팀과의 약속이 돼요. 칸 하나를 바꾸면 남의 서비스가 멈춰요([[KF-9부_실패한_레코드를_다루다#^kf-35|35장]]).

> [!note]- 더 깊이: 슬롯이 디스크를 다 먹지 않게
> PostgreSQL의 `max_slot_wal_keep_size`로 슬롯이 쥘 수 있는 양에 한도를 둘 수 있어요. 기본값은 -1(한도 없음)이에요. 한도를 넘으면 DB는 살지만 슬롯이 못 쓰게 되고, 커넥터는 스냅샷부터 다시 해야 해요. 무엇을 살릴지 미리 정하는 설정이에요. 한가한 DB에서는 편지함에 변화가 없어 슬롯이 앞으로 못 나가기도 해요. Debezium의 `heartbeat.interval.ms`가 이때를 위한 거예요.

> [!note]- 더 깊이: 중복이 없는 CDC는 없나요
> Kafka Connect에는 소스 커넥터의 레코드와 위치를 한 트랜잭션으로 확정하는 기능(`exactly.once.source.support`)이 있어요. [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39|39장]]에서 켜 봐요. 그래도 **받는 쪽의 중복 검사는 남겨요.** 소비자의 다시 읽기는 이 기능과 상관없이 일어나니까요.

### 스스로 확인하기

**핵심 세 문장**

1. 보내기와 "보냈음" 사이에서 꺼지면 같은 사건 ID로 또 보내요.
2. 순서가 필요하면 줄이 아니라 열쇠 묶음을 나눠 맡아요.
3. CDC는 묻지 않아도 되는 대신, 멈추면 DB의 디스크를 쥐고 있어요.

**직접 바꿔 볼 과제**: 커넥터를 만들기 전에 `WORKER='offset.flush.interval.ms=1000' ./connect/start.sh`로 일꾼을 켜면 다시 보내는 통수가 어떻게 달라질까요? [[KF_연습문제#^ex-26|연습문제 26]] · [[KF_연습문제_해설#^sol-26|해설 26]]

**면접 질문**: "Outbox 릴레이를 여러 인스턴스로 띄우면 어떤 문제가 생깁니까?" [[KF_면접_질문#^iv-26|면접 질문 26]]

- 꼬리 질문: Debezium으로 바꾸면 중복이 없어지나요?

**다음 장으로 넘어갈 기준**: SKIP LOCKED가 푸는 문제와 새로 만드는 문제를 하나씩 말할 수 있으면 돼요. 그래도 순서가 뒤집힌 사건은 언젠가 도착해요. 받는 쪽은 그것을 버려도 될까요?

### 출처

- `SKIP LOCKED`가 줄 세우기용 표에 맞는다는 설명: [PostgreSQL 17, SELECT](https://www.postgresql.org/docs/17/sql-select.html)의 The Locking Clause
- 장애 뒤의 중복, 슬롯과 디스크: [Debezium 3.8, PostgreSQL connector](https://debezium.io/documentation/reference/3.8/connectors/postgresql.html) "consumers should always anticipate some duplicate events"
- `offset.flush.interval.ms`의 기본값 60초: [Kafka 4.2, Connect Configs](https://kafka.apache.org/42/configuration/kafka-connect-configs/)
- 직접 실행: `java/SentNotMarked`와 `java/Cdc`(시나리오 [[KF_검증_기록과_참고자료#^f06|F06]]의 폴링과 CDC), `java/TwoRelays`, `java/Lease`, `java/LateCommit`. **증거의 수준**: 실제 Debezium 3.8.0.Final과 Connect 일꾼 한 대. 뒤집힌 순서의 건수는 돌릴 때마다 달라요. 확인한 날 2026-12-24.

---

## 27장. 늦은 사건을 무시해도 될까? ^kf-27

### 먼저 답부터

**전체 상태를 알려 주는 사건이면 옛것을 버려도 돼요. 늘고 준 양을 알려 주는 사건이면 버리는 순간 합계가 틀려요.**

![[kf-27-1_상태와_증감.svg]]

- 버전 번호는 "늦었나"와 "빠졌나"를 둘 다 알려 줘요.
- 빠진 것은 기다리다가, 안 오면 원본에 **다시 물어요.**
- 틀린 원장은 고치지 않고 **줄을 더해서** 바로잡아요.

### 어떤 일이 있었나요

> 지도에서 옛 상태가 새 상태를 덮는 버그를 고쳤어요. "버전이 작으면 버린다" 한 줄이었어요. 잘 되길래 정류장 자전거 수를 세는 서비스에도 같은 줄을 넣었어요. 한 달 뒤 어느 정류장은 자전거가 마이너스였어요.

이 장을 마치면 사건마다 버릴지, 기다릴지, 다시 물을지 정하고, 그래도 어긋난 것을 찾아 바로잡을 수 있어요.

### 입력과 기대값: 9번이 10번보다 늦게 와요

도착한 순서는 7, 8, 10, 9예요.

| 버전 | 전체 상태 | 자전거 수 |
|---:|---|---:|
| 7 | 대여 중 | 0 |
| 8 | 반납됨 | +1 |
| 9 | 수리 중 | -1 |
| 10 | 대여 가능 | +1 |

정류장에는 원래 5대가 있었어요. 실제 마지막은 **대여 가능, 6대**예요.

#### 실행 직전: 9번을 버리면 두 값은 무엇이 될까요?

#### 실행 직후: 지도는 맞고, 자전거 수는 틀려요

**실행 결과: 같은 도착 순서, 세 가지 방법**

```text out=java/OldState
도착한 순서 [7, 8, 10, 9], 실제 마지막은 10 대여 가능, 정류장 자전거 5대 → 6대
온 대로 적용 → 지도 [9 수리 중], 자전거 수 6대
옛것은 버리기 → 지도 [10 대여 가능], 자전거 수 7대
증감은 번호를 이어서 → 자전거 수 6대, 적용한 데까지 10번
  [9번이 안 와서 [10]을 들고 기다림]
```

**코드: 옛것은 버리기**

```java src=OldState#guard
if (b.version() <= seen) continue;                  // 이미 더 새것을 봤어요
seen = b.version(); last = b.version() + " " + b.state();
docks += b.dockChange();
```

상태에는 마지막 값만 중요해요. 10번을 알면 9번은 없어도 돼요. 증감은 **모든 줄이** 답의 일부예요. 9번의 -1을 버리자 7대가 됐어요.

**코드: 번호를 이어서 적용하기**

```java src=OldState#inOrder
waiting.put(b.version(), b);
while (waiting.containsKey(seen + 1)) {  // 바로 다음 번호가 왔을 때만 더해요
    docks += waiting.remove(++seen).dockChange();
}
```

| | 상태 통지 | 증감 사건 |
|---|---|---|
| 담은 것 | "지금 이래요" | "이만큼 바뀌었어요" |
| 늦은 것 | 버려요 | 적용해야 해요 |
| 두 번 온 것 | 덮어써도 같아요 | 한 번만 적용해야 해요 |
| 빠진 것 | 다음 것이 덮어 줘요 | 합계가 영영 틀려요 |
| 압축 토픽([[KF-2부_저장된_로그를_직접_읽다#^kf-07\|07장]]) | 잘 맞아요 | 쓰면 안 돼요 |

고를 수 있다면 **상태를 담아 보내는 편**이 받는 쪽을 쉽게 해 줘요. "자전거 수 +1" 대신 "정류장 자전거 6대, 버전 10"이에요.

### 일부러 깨 봐요: 4번이 끝내 안 와요

발행하는 코드의 버그로 4번이 토픽에 아예 없어요. 기다려도 안 와요.

![[kf-27-2_빈틈을_봐요.svg]]

### 고치고 다시 재요: 빈틈을 보면 원본에 다시 물어요

**코드: 바로 앞 번호까지 적용했을 때만 더하기**

```java src=Missing#gap
// 바로 앞 번호까지 적용했을 때만 더해요
int next = pg.run("""
    UPDATE dock_view SET version = ?, bikes = bikes + ?
    WHERE dock = ? AND version = ?""", v, c, r.key(), v - 1);
if (next == 1) continue;
long at = pg.number("SELECT version FROM dock_view WHERE dock = ?", r.key());
if (v <= at) continue;                                         // 이미 반영된 옛것
say("  %d번이 왔는데 우리는 %d번까지 → 빈틈. 원본에 다시 물어요", v, at);
// 증감이 아니라 전체 상태로 바꿔요
pg.run("""
    UPDATE dock_view SET (version, bikes) =
      (SELECT max(version), 5 + sum(change)
       FROM dock_change WHERE dock = dock_view.dock)
    WHERE dock = ?""", r.key());
```

**실행 결과: 안 볼 때와 볼 때**

```text out=java/Missing
빈틈을 안 보면 → 6대, 원본 7대
  5번이 왔는데 우리는 3번까지 → 빈틈. 원본에 다시 물어요
  다시 물은 뒤 → [6번까지 7대]
빈틈을 보면 → [6번까지 7대], 원본 7대
```

`WHERE version = ?` 하나가 늦은 것, 겹친 것, 빠진 것을 모두 걸러요. 0줄이 바뀌면 왜 그런지 견줘요. 다시 물을 때는 빠진 증감을 추측하지 않고 **전체 상태와 그 버전**을 통째로 받아요. 그래서 뒤늦게 4번이 와도 "이미 반영된 옛것"이 돼요.

빈틈을 보자마자 묻지는 않아요. 잠깐 뒤에 올 수도 있으니 몇 초 기다려 보고, 그래도 없으면 물어요. 수천 대가 한꺼번에 물으면 원본이 힘들어지니 묻는 속도에도 한도를 둬요.

**남는 위험**: **마지막 사건이 빠지면** 다음 번호가 안 와서 빈틈이 안 보여요. 이것은 대사로만 찾을 수 있어요.

### 대사: 기록끼리 맞춰 봐요

**대사**(reconciliation)는 두 기록을 나란히 놓고 다른 줄을 찾는 일이에요. 반납 100건에 일부러 네 가지를 심었어요. 지급이 빠진 R77, 반납한 적 없는데 지급된 R12, 금액이 틀린 R50, 그리고 방금 반납해서 **아직 처리 중인** R99예요.

**코드: 줄 것과 준 것 견주기**

```java src=Reconcile#compare
static final String COMPARE = """
    WITH owed AS (SELECT tenant_id, ride_id, 200 AS points, returned_at AS at
                  FROM ride WHERE state = 'RETURNED'),
         paid AS (SELECT tenant_id, ride_id, sum(points) AS points, max(at) AS at
                  FROM (SELECT tenant_id, ride_id, points, paid_at AS at
                        FROM payout
                        UNION ALL
                        SELECT tenant_id, ride_id, points, made_at
                        FROM correction) x
                  GROUP BY 1, 2)
    SELECT ride_id, coalesce(o.points, 0) AS 줄_것, coalesce(p.points, 0) AS 준_것
    FROM owed o FULL JOIN paid p USING (tenant_id, ride_id)
    WHERE coalesce(o.points, 0) <> coalesce(p.points, 0)
      -- 아직 처리 중인 것은 빼요
      AND greatest(o.at, p.at) < now() - interval '10 minutes'
    ORDER BY 1""";
```

**실행 결과: 찾고, 바로잡고, 다시 맞춰 보기**

```text out=java/Reconcile
어긋난 것 3건
  R12: 줄 것 0점, 준 것 200점 → 반납이 없는 지급
  R50: 줄 것 200점, 준 것 900점 → 금액이 다름
  R77: 줄 것 200점, 준 것 0점 → 지급이 빠짐
보정 1번째 실행 → 새로 더한 줄 3
보정 2번째 실행 → 새로 더한 줄 0
다시 맞춰 보면 → 어긋난 것 0건
원장의 R50은 그대로 → [900], 보정 [-700]
```

R99는 나오지 않았어요. 10분이 안 된 것은 빼라는 줄 덕분이에요. 이 줄이 없으면 대사는 늘 "어긋남"을 외치고, 사람들은 곧 안 보게 돼요.

바로잡을 때 `UPDATE payout SET points = 200`을 쓰지 않았어요. 원장의 900점은 그대로 두고 -700점을 **더했어요.** 누가, 언제, 왜 고쳤는지가 남고, 이미 나간 정산 보고서와도 맞춰 볼 수 있어요.

**코드: 보정에도 이름이 있어요**

```java src=Reconcile#fix
String ticket = "2026-12-24:" + ride;       // 보정 건의 이름 = 대사한 날 + 대여
added += pg.run("""
    INSERT INTO correction VALUES ('A', ?, ?, 'U1', ?, ?, '담당자')
    ON CONFLICT DO NOTHING""", ticket, ride, fix, row);
```

보정의 이름(대사한 날과 대여)이 기본키라서, 담당자가 버튼을 두 번 눌러도 한 번만 들어가요. **보정을 사건으로 내보낼 때도** 새 사건 ID와 버전을 붙여요. 옛 사건을 고쳐서 다시 보내면 받는 쪽에서는 충돌이에요.

### 여러 서비스에 걸친 일은 한 단계씩 되돌려요

대여 시작은 세 곳에 걸쳐 있어요. 우리 DB, 결제사, 자물쇠요. 하나의 트랜잭션으로 묶을 수 없으니, 앞으로 가다가 막히면 **갚는 일**을 해서 돌아와요. 이렇게 짠 흐름을 **사가**(Saga)라고 하고, 갚는 일을 보상 트랜잭션이라고 해요.

```mermaid
stateDiagram-v2
    [*] --> PAY
    PAY --> UNLOCK: 결제됨
    UNLOCK --> DONE: 열림
    UNLOCK --> REFUND: 거절
    UNLOCK --> CHECK: 답이 없음
    CHECK --> DONE: 물어보니 열려 있음
    CHECK --> REFUND: 물어보니 닫혀 있음
    REFUND --> CANCELLED: 환불됨
```

대여 30건을 두 방법으로 처리했어요. 자물쇠는 다섯에 하나는 거절하고, 다섯에 하나는 **열렸는데 답이 안 와요.** 일꾼은 바깥을 부른 직후에 세 번 죽어요.

![[kf-27-3_세_번_죽은_대여.svg]]

**코드: 흔히 쓰는 방법**

```java src=Saga#catch
pay(pg, ride + ":PAY", ride, 1000);
try {
    if (!unlock(pg, ride)) throw new IllegalStateException("자물쇠가 거절");
} catch (Exception refusedOrTimeout) {
    pay(pg, ride + ":REFUND", ride, -1000);
}
```

두 군데가 틀렸어요. 환불하기 전에 꺼지면 아무도 이어서 하지 않아요(돈만 낸 1명). 그리고 답이 없는 것을 거절로 여겨서, 이미 타고 간 사람에게 환불했어요(공짜로 탄 6명).

**코드: 진행표에 적고 한 단계씩**

```java src=Saga#steps
String next = switch (step) {
    case "PAY"    -> { pay(pg, ride + ":PAY", ride, 1000); yield "UNLOCK"; }
    case "UNLOCK" -> { try { yield unlock(pg, ride) ? "DONE" : "REFUND"; }
                       catch (TimeoutException unknown) { yield "CHECK"; } }
    // 모르면 짐작하지 말고 물어봐요
    case "CHECK"  -> isOpen(pg, ride) ? "DONE" : "REFUND";
    case "REFUND" -> { pay(pg, ride + ":REFUND", ride, -1000);
                       yield "CANCELLED"; }
    default -> null;  // DONE, CANCELLED: 끝
};
if (next == null) return;
pg.tx(db -> {  // 진행표와 다음 할 일을 함께 적어요
    int moved = Pg.run(db, """
        UPDATE saga SET step = ?
        WHERE ride_id = ? AND step = ?""", next, ride, step);
    if (moved == 1) Returns.put(db, topic, ride + "-" + next, ride, next);
    return null;  // 0줄이면 이미 지나간 단계예요
});
```

- 바깥을 부를 때마다 같은 이름(`R1:PAY`)을 써서 다시 불러도 한 번이에요([[KF-6부_한_번_처리했다는_말의_범위#^kf-23|23장]]).
- 다음 단계와 "다음 할 일" 편지를 **함께** 커밋해요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24|24장]]). 어디서 꺼져도 토픽에 다음 할 일이 남아 있어요.
- 같은 편지가 또 와도 `WHERE step = ?`가 0줄이라 지나가요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]).
- 모르면 물어봐요. 짐작해서 환불하지 않아요.

7부의 네 장이 이 몇 줄에 모두 들어 있어요.

**정확히 말하면** 보상은 되돌리기(rollback)가 아니에요. 결제와 환불이 **둘 다** 명세서에 남아요. 그 사이에는 "결제됐는데 아직 안 열린" 상태가 남들에게도 보여요. 되돌릴 수 없는 일(문자 보내기, 문 열기)은 되도록 **마지막 단계**로 미뤄요.

### 무엇을 고를까요

```mermaid
flowchart TD
    A[예상과 다른 번호가 왔어요] --> B{전체 상태인가?}
    B -->|네| C{번호가 더 큰가?}
    C -->|네| D[덮어써요]
    C -->|아니요| E[버려요]
    B -->|"아니요. 증감"| F{바로 다음 번호인가?}
    F -->|네| G[더해요]
    F -->|"작아요"| H[이미 더했으면 버려요]
    F -->|"건너뛰었어요"| I[잠깐 기다리고, 안 오면 원본에 물어요]
```

> [!note]- 더 깊이: 번호는 누가 매기나
> 그 자전거의 **원본 줄을 바꾸는 트랜잭션**이 매겨요. `UPDATE bike SET version = version + 1 … RETURNING version`이면 겹치지도 건너뛰지도 않아요. 서버의 시각을 번호로 쓰면 시계가 뒤로 가거나 같은 밀리초에 둘이 생겨요. 오프셋은 토픽 안의 순서일 뿐이라, 릴레이가 뒤집어 보내면 오프셋도 뒤집힌 순서를 따라가요. DB의 시퀀스는 되돌린 트랜잭션이 쓴 번호가 비어서 "빠졌나"를 묻는 데 쓸 수 없어요.

> [!note]- 더 깊이: 지휘자가 있는 사가와 없는 사가
> 위의 진행표는 한 서비스가 전체 흐름을 아는 방식(orchestration)이에요. 서비스마다 서로의 사건을 듣고 알아서 움직이는 방식(choreography)도 있어요. 단계가 둘이면 뒤의 것이 간단하고, 셋을 넘으면 "지금 어디까지 왔나"를 아무도 모르게 돼요. 이때는 진행표를 가진 쪽을 두는 편이 나아요.

### 스스로 확인하기

**핵심 세 문장**

1. 상태는 옛것을 버려도 되고, 증감은 하나도 버리면 안 돼요.
2. 번호의 빈틈은 원본에 다시 물어 전체 상태로 메워요.
3. 마지막까지 안 온 사건은 대사로만 찾고, 원장은 줄을 더해 바로잡아요.

**직접 바꿔 볼 과제**: `Missing`에서 4번 대신 **마지막 6번**을 빼 보세요. 빈틈 검사가 찾아낼까요? [[KF_연습문제#^ex-27|연습문제 27]] · [[KF_연습문제_해설#^sol-27|해설 27]]

**면접 질문**: "이벤트 순서가 뒤바뀌어 도착하면 어떻게 처리합니까?" [[KF_면접_질문#^iv-27|면접 질문 27]]

- 꼬리 질문: 보상 트랜잭션이 실패하면 어떻게 하나요?

**다음 장으로 넘어갈 기준**: 우리 서비스의 사건을 상태와 증감으로 나누고, 빠졌을 때 알아낼 방법을 하나씩 댈 수 있으면 돼요. 이제 스프링이 이 일들을 어디까지 대신해 주는지 봐요.

### 출처

- 같은 키의 마지막 값만 남기는 토픽이 맞는 데이터: [Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)의 Log Compaction
- 시퀀스가 빈틈 없는 번호를 주지 않는다는 설명: [PostgreSQL 17, Sequence Functions](https://www.postgresql.org/docs/17/functions-sequence.html)
- 직접 실행: `java/OldState`와 `java/Missing`(시나리오 [[KF_검증_기록과_참고자료#^f02|F02]]), `java/Reconcile`, `java/Saga`. **증거의 수준**: 실제 브로커와 PostgreSQL 17. 결제사와 자물쇠는 같은 DB의 표로 흉내 냈어요. 확인한 날 2026-12-24.

---
