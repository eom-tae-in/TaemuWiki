---
tags: [spring, database]
---
# 6부. API와 한 번의 업무 효과 ^part-6

이전: [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계|5부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-7부_여러_인스턴스와_분산_환경|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 이제 서버 밖으로 나가요. 손님은 버튼을 두 번 누르고, 응답은 오다가 사라지고, 앱은 알아서 다시 보내요. **요청은 여러 번 와도 업무의 효과는 한 번**이 되게 만들어요. 승인을 가르는 조건부 UPDATE([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])와, 실패를 나누는 기준([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19|19장]])을 알면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]] | 버튼을 두 번 누른 것과 재요청을 어떻게 구분할까? | 키를 누가, 언제, 어느 범위로 만들지 정해요 |
| [[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]] | 커밋됐는지 모를 때 다시 보내도 될까? | 실패와 모름을 나누고, "확인 중"을 끝내는 조건을 정해요 |
| [[CC-6부_API와_한_번의_업무_효과#^cc-22\|22장]] | 멱등 키를 저장하면 모든 중복이 해결될까? | 성공 이력과 사전 예약 가운데 골라요 |
| [[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]] | 재시도가 서비스 전체를 더 느리게 만들 수 있을까? | 최악의 호출 수를 세고, 다시 할 층과 시간을 정해요 |

실험은 5부의 승인 앱을 그대로 켜고 진짜 HTTP로 요청했어요. `_실습`에서 DB를 켜고, `_실습/app`에서 `./request/record.sh`를 실행하면 다시 할 수 있어요. 두 DB의 결과가 다를 때만 따로 적어요.

---

## 20장. 버튼을 두 번 누른 것과 재요청을 어떻게 구분할까? ^cc-20

### 먼저 답부터

**서버는 구분할 수 없어요. 손님 앱이 "대여 하나"마다 키를 하나 만들어 붙여 줘야 해요.**

![[cc-20-1_누를_때마다_새_키.svg]]

- 키가 같으면 **같은 명령**, 다르면 새 명령이에요.
- 키는 누를 때도, 보낼 때도 아니라 **빌리려고 마음먹은 때** 하나 만들어요.
- 키만 보지 말고 **누구의 키인지, 입력도 같은지** 함께 봐요.

### 어떤 일이 있었나요

> "분명히 빌렸는데 '이미 나간 자전거'라고 떠요." 확인해 보니 자전거를 가져간 사람은 바로 그 손님이었어요. 화면이 느려 버튼을 한 번 더 눌렀고, 두 번째 요청이 자기 자신에게 진 거예요.

이 장을 마치면 키를 만드는 곳, 범위, 보존 기간을 정한 표를 쓸 수 있어요. 유일 제약([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])을 알면 충분해요.

### 여러 번 해도 효과가 한 번이면 멱등이에요

**멱등**(idempotent)은 같은 요청을 여러 번 해도 의도한 효과가 한 번과 같다는 뜻이에요. HTTP는 메서드마다 이 약속을 정해 뒀어요.

| 메서드 | 멱등인가요 | 자동으로 다시 보내도 되나요 |
|---|---|---|
| `GET`, `HEAD` | 네. 읽기만 해요 | 네 |
| `PUT`, `DELETE` | 네. "이 상태로 만들어 줘"예요 | 네. 응답은 달라질 수 있어요 |
| `POST` | **아니요** | 멱등이라고 따로 약속했을 때만 |

약속일 뿐이라 서버가 그렇게 만들어야 지켜져요. `PUT`이어도 부를 때마다 문자를 보내면 문자는 여러 통이 가요.

승인은 `POST`예요. 그래서 `Idempotency-Key` 머리글로 약속을 더해요. 이 머리글은 IETF가 표준으로 만들고 있는 초안이에요(2026년 11월의 09판 기준).

**코드: 키를 받는 승인 API**

```java src=ApprovalApi#api
@PostMapping("/approvals")
ResponseEntity<Approved> approve(@PathVariable String tenantId,
        @RequestHeader("X-Rider") String riderId,
        @RequestHeader("Idempotency-Key") String key,
        @RequestBody Body body) {
    var done = flow.approve(new Approve(tenantId, riderId, key, body.bikeId()));
    return ResponseEntity.status(HttpStatus.CREATED).body(done);
}

/** 이 키로 보낸 명령이 어떻게 됐나요? */
@GetMapping("/commands/{key}")
CommandStatus find(@PathVariable String tenantId,
        @RequestHeader("X-Rider") String riderId, @PathVariable String key) {
    return flow.find(tenantId, riderId, key);
}
```

### 번호표 네 개를 섞으면 안 돼요

![[cc-20-2_번호표마다_사는_시간.svg]]

| 번호표 | 누가 만드나 | 무엇에 쓰나 |
|---|---|---|
| 요청 ID | 보낼 때마다 새로 | 로그에서 한 번의 통신 찾기. 중복을 가리는 데 쓰면 안 돼요 |
| **멱등 키** | 손님 앱이 대여마다 하나 | 같은 명령의 되풀이 알아보기 |
| 승인 ID | 서버가 성공할 때 | 결과를 가리키기 |
| 확보 번호 | DB가 상태를 바꿀 때 | 늦게 온 반납이 새 대여를 못 풀게 하기([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]]) |

여기에 **업무 ID**(주문 번호처럼 업무가 이미 가진 번호)와 **이벤트 ID**(메시지의 번호, [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]])가 더해질 수 있어요. 업무 ID가 "대여 하나"와 꼭 맞게 하나씩이면 그것을 멱등 키로 써도 돼요. 자전거 번호는 안 돼요. 같은 자전거를 내일 또 빌리니까요.

키로 중복을 가리면, 반납한 뒤 온 재전송에도 **그때의 결과**가 나가요.

| 반납한 뒤 보낸 것 | 응답 | 지금 자전거 |
|---|---|---|
| 같은 키 | 최초 승인, 그때 번호 8 | `사용 가능·9`. 그대로예요 |
| 새 키 | 새 승인, 번호 10 | `사용 불가·10` |

> [!quote]- 코드와 실행 기록 원본: SameOrNew
> ```java src=SameOrNew#clicks
> say("누를 때마다 새 키");
> say("  %s", s.post("A", "U1", "click-1", "B17"));
> say("  %s", s.post("A", "U1", "click-2", "B17"));
> s.reset();
> say("대여 하나에 키 하나");
> say("  %s", s.post("A", "U1", "rental-1", "B17"));
> say("  %s", s.post("A", "U1", "rental-1", "B17"));
> ```
> ```text out=app/request-SameOrNew
> [MySQL 8.4]
>   누를 때마다 새 키
>     201 R-81dbea4c-5814-463a
>     409 BIKE_UNAVAILABLE
>   대여 하나에 키 하나
>     201 R-fa642eba-797d-40a4
>     201 R-fa642eba-797d-40a4
>   반납한 뒤 같은 키: 201 R-fa642eba-797d-40a4, 그때 번호 8, 지금 자전거 AVAILABLE·9
>   반납한 뒤 새 키: 201 R-02fc6690-f83d-4504, 번호 10, 지금 자전거 HELD·10
> [PostgreSQL 17]
>   누를 때마다 새 키
>     201 R-e0b3f636-989e-4049
>     409 BIKE_UNAVAILABLE
>   대여 하나에 키 하나
>     201 R-471915fd-ccb6-49d3
>     201 R-471915fd-ccb6-49d3
>   반납한 뒤 같은 키: 201 R-471915fd-ccb6-49d3, 그때 번호 8, 지금 자전거 AVAILABLE·9
>   반납한 뒤 새 키: 201 R-a5f50c49-216a-445e, 번호 10, 지금 자전거 HELD·10
> ```

### 키에는 주인이 있어요

![[cc-20-3_누구의_k1인가요.svg]]

손님 앱은 서로의 키를 몰라요. 짧은 번호를 쓰는 앱이면 우연히 겹치고, 남의 키를 일부러 넣어 볼 수도 있어요. 그래서 이 책의 유일 제약은 네 칸이에요.

**SQL: 키의 범위를 제약으로 적기**

```sql
CONSTRAINT uk_approval_command
    UNIQUE (tenant_id, rider_id, operation_name, idem_key)
```

지역과 회원은 요청 본문이 아니라 **로그인 정보**에서 꺼내요. 결과를 돌려주기 전에 권한도 다시 확인해요. 어제는 권한이 있던 회원일 수 있어요.

> [!quote]- 코드와 실행 기록 원본: KeyScope
> ```java src=KeyScope#wrong
> var leaked = s.jdbc.sql("SELECT approval_id FROM approval"
>         + " WHERE idem_key = 'k1'")               // 누구의 k1인가요?
>         .query(String.class).optional();
> ```
> ```text out=app/request-KeyScope
> [MySQL 8.4]
>   U1이 k1로 B17을 빌림: 201 R-d697b425-5e2b-468f
>   U2가 k1로 B18을 요청. 키만으로 찾으면 : R-d697b425-5e2b-468f (U1의 승인)
>   U2가 k1로 B18을 요청. 회원까지 넣고 찾으면: 201 R-a9f52457-1598-4841
>   U1이 k1로 B18을 요청: 409 KEY_REUSED
> [PostgreSQL 17]
>   U1이 k1로 B17을 빌림: 201 R-30345724-7191-4f7f
>   U2가 k1로 B18을 요청. 키만으로 찾으면 : R-30345724-7191-4f7f (U1의 승인)
>   U2가 k1로 B18을 요청. 회원까지 넣고 찾으면: 201 R-fb10b413-5479-4fa5
>   U1이 k1로 B18을 요청: 409 KEY_REUSED
> ```

### 같은 키에 다른 입력은 거절해요

![[cc-20-4_키를_찾은_다음.svg]]

B17을 빌린 키로 B18을 요청했는데 B17의 승인을 돌려주면, 손님은 B18 앞에서 열리지 않는 자물쇠를 보게 돼요. 앱의 버그를 숨기지 말고 알려 줘야 해요.

비교할 것은 요청의 글자가 아니라 **업무의 뜻**이에요. 앱 버전이나 필드 순서가 달라졌다고 다른 요청으로 보면, 앱을 업데이트한 손님의 재전송이 모두 거절돼요.

**정확히 말하면** 이 책은 거절을 `409 KEY_REUSED`로 답하지만, 위의 초안은 `422`를 권해요. 처리 중일 때는 `409`, 키가 없으면 `400`이에요. 우리 API가 무엇을 쓰는지 문서에 적으면 돼요.

### 앱에는 다른 글자, DB에는 같은 글자

#### 실행 직전: `k1`로 B17을 빌린 회원이 `K1`로 B18을 요청해요

자바의 `equals`는 두 키를 다르다고 해요. DB는 어떨까요?

#### 실행 직후: MySQL은 같은 키라고 했어요

| DB | `k1`과 `K1` | 응답 |
|---|---|---|
| MySQL 8.4 (기본 비교 규칙) | **같다고 봐요** | `409 KEY_REUSED` |
| PostgreSQL 17 | 다르다고 봐요 | `201`, 새 승인 |
| MySQL 8.4 (글자 그대로 비교) | 다르다고 봐요 | `201`, 새 승인 |

MySQL의 기본 비교 규칙은 대문자와 소문자를 구분하지 않아요. 키 칸만 글자 그대로 비교하게 바꾸거나, 앱이 키의 모양을 정해 두고(예: 소문자 UUID) 어긋나면 `400`으로 돌려보내요.

> [!quote]- 코드와 실행 기록 원본: KeyText
> ```java src=KeyText#binary
> s.jdbc.sql("""
>     ALTER TABLE approval MODIFY idem_key VARCHAR(64)
>     COLLATE utf8mb4_0900_bin NOT NULL
>     """).update();
> ```
> ```text out=app/request-KeyText
> [MySQL 8.4]
>   DB에게 'k1' = 'K1'을 물으면 같다
>   k1로 B17을 빌린 뒤, K1로 B18을 요청: 409 KEY_REUSED
>   글자 그대로 비교하게 바꾼 뒤: 201 R-ac4c83fb-7098-4d6e
> [PostgreSQL 17]
>   DB에게 'k1' = 'K1'을 물으면 다르다
>   k1로 B17을 빌린 뒤, K1로 B18을 요청: 201 R-012b5ab6-a84a-4c8e
> ```

### 키를 지우면 기억도 사라져요

![[cc-20-5_지운_키가_돌아왔어요.svg]]

지하에서 신호를 잃은 휴대폰이 며칠 뒤 밀린 요청을 보낼 수 있어요. 키를 언제까지 기억할지는 **가장 늦게 올 수 있는 재전송**보다 길어야 해요.

| 방법 | 좋은 점 | 치러야 할 것 |
|---|---|---|
| 승인 이력에 키를 함께 두고 계속 보존 | 아무리 늦어도 알아봐요 | 저장 공간. 이력을 지울 때 다시 정해야 해요 |
| 정한 기간 뒤에 지움 | 크기가 일정해요 | 기간보다 늦은 요청은 **새 명령**이 돼요 |
| 키에 만든 시각을 넣고, 오래된 키는 거절 | 지운 뒤에도 새 명령으로 오해하지 않아요 | 손님에게 "다시 눌러 주세요"를 보여 줘야 해요 |

결제 서비스 Stripe의 문서는 v1 API의 키를 적어도 24시간 보존하고, 지운 뒤에 온 같은 키는 새 요청으로 본다고 적어요. 기간이 있는 API를 부를 때는 그 안에만 다시 보내야 해요.

> [!quote]- 코드와 실행 기록 원본: ForgottenKey
> ```java src=ForgottenKey#forget
> s.jdbc.sql("UPDATE approval SET idem_key = approval_id"
>         + " WHERE idem_key = 'k1'").update();     // 오래된 키를 지웠어요
> ```
> ```text out=app/request-ForgottenKey
> [MySQL 8.4]
>   빌렸다가 반납: 201 R-4168ce5a-a261-44d9, 자전거 AVAILABLE·9
>   키가 남아 있을 때 다시 옴: 최초 승인 그대로, 자전거 AVAILABLE·9
>   키를 지운 뒤 다시 옴: 새 승인, 자전거 HELD·10
> [PostgreSQL 17]
>   빌렸다가 반납: 201 R-0c75b761-9cca-4d85, 자전거 AVAILABLE·9
>   키가 남아 있을 때 다시 옴: 최초 승인 그대로, 자전거 AVAILABLE·9
>   키를 지운 뒤 다시 옴: 새 승인, 자전거 HELD·10
> ```

### 무엇을 고를까요

| 보호 카드 | 멱등 키와 유일 제약 |
|---|---|
| 무엇을 지키나 | 같은 명령의 효과가 한 번인 것 |
| 어디까지 지키나 | 지역, 회원, 명령, 키가 모두 같고 기억하는 동안 |
| 언제 결정되나 | 승인과 키가 함께 커밋될 때 |
| 지면 어떻게 하나 | 최초 결과를 돌려줘요. 입력이 다르면 거절 |
| 남는 위험 | 새 키로 또 보낸 요청, 지운 뒤에 온 요청, 키의 글자 비교 |

**상황별로 고르기**

| 정할 것 | 고를 것 |
|---|---|
| 누가 만드나 | 손님 앱. 서버가 만들어 주면 그 응답을 잃었을 때 또 모르게 돼요 |
| 언제 만드나 | 대여 화면에서 확정할 때. 휴대폰에 **저장한 뒤** 보내요 |
| 언제 버리나 | 성공이나 확정된 거절을 들었을 때 |
| 어떤 값 | 겹치지 않는 무작위 값(UUID). 이메일 같은 개인정보는 넣지 않아요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 재전송 함수 안에서 키를 만드는 앱 코드와, 요청 본문을 글자 그대로 비교하는 서버 코드가 있어요. 각각 어떤 손님이 피해를 보는지 찾고 고치세요. [[CC_연습문제#^ex-20|연습문제 20]] · [[CC_연습문제_해설#^sol-20|해설 20]]

**면접 질문**: "결제 API에 멱등성을 넣는다면 키를 어떻게 설계하시겠어요?" [[CC_면접_질문#^iv-20|면접 질문 20]]

- 꼬리 질문: 같은 키로 다른 금액이 오면 어떻게 하나요?
- 꼬리 질문: 키는 얼마나 보관하나요?

**핵심 세 문장**

1. 같은 명령인지는 손님 앱만 알아요. 키는 그 사실을 서버에 알려 주는 표시예요.
2. 키는 주인과 입력까지 함께 비교해요.
3. 키를 잊으면 재전송이 새 명령으로 되살아나요.

**다음 장으로 넘어갈 기준**: 키의 주인, 범위, 비교할 입력, 보존 기간을 한 표에 적을 수 있으면 돼요. 그런데 서버조차 커밋됐는지 모르면 무엇이라고 답해야 할까요?

### 출처

- 멱등 메서드의 정의, 자동 재전송의 조건: [RFC 9110 9.2.2절](https://www.rfc-editor.org/rfc/rfc9110.html#name-idempotent-methods)
- 머리글, 지문, 상태 코드: [The Idempotency-Key HTTP Header Field(초안 09)](https://www.ietf.org/archive/id/draft-ietf-httpapi-idempotency-key-header-09.html)
- 키의 보존과 입력 비교: [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests)
- 늦게 온 재전송, 의미가 같은 응답: [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/)
- 직접 실행(단일 JVM, HTTP, 실제 두 DB): `SameOrNew`, `KeyScope`, `KeyText`, `ForgottenKey`

---

## 21장. 커밋됐는지 모를 때 다시 보내도 될까? ^cc-21

### 먼저 답부터

**같은 키라면 다시 보내도 돼요. "실패했어요"라고 답하면 안 되고, 새 키로 보내도 안 돼요.**

![[cc-21-1_끊기는_자리_셋.svg]]

- 커밋하다가 난 오류는 실패가 아니라 **모름**이에요.
- 조회 결과가 "없음"이어도 **아직 안 끝난** 것일 수 있어요.
- "확인 중"에는 끝나는 조건과 넘겨받을 사람이 있어야 해요.

### 어떤 일이 있었나요

> DB를 잠깐 점검한 날, 앱은 "대여에 실패했어요"를 보여 줬어요. 손님은 옆의 자전거를 새로 빌렸고요. 다음 날 두 대의 요금이 청구됐어요. 첫 번째도 커밋돼 있었던 거예요.

이 장을 마치면 끊긴 자리마다 손님에게 할 말과 다음 행동을 정할 수 있어요. 멱등 키([[CC-6부_API와_한_번의_업무_효과#^cc-20|20장]])를 알면 충분해요.

### 같은 오류인데 DB의 진실은 달라요

#### 실행 직전: 앱과 DB 사이의 전선을 끊어요

앱과 DB 사이에 통신을 이어 주는 작은 프로그램을 끼웠어요. `COMMIT`이 지나가는 순간에 **진짜 연결**을 끊어요.

**코드: COMMIT을 전하지 않거나, 전하고 답을 버리기**

```java src=Cable#carry
try (app; db) {                                           // 앱 → DB
    var in = app.getInputStream(); var out = db.getOutputStream();
    byte[] buffer = new byte[65536];
    for (int n; (n = in.read(buffer)) > 0; ) {
        if (next != Cut.NONE && isCommit(buffer, n)) {
            Cut when = next; next = Cut.NONE;
            if (when == Cut.BEFORE_COMMIT) {              // 전하지 않고 끊기
                return;
            }
            state.dropAnswer = true;                      // 전하고, 답을 버리기
        }
        out.write(buffer, 0, n);
    }
} catch (SocketException e) { }
```

앱은 어느 쪽이 끊겼는지 예외로 알 수 있을까요?

#### 실행 직후: 예외가 똑같아요

![[cc-21-2_같은_오류_다른_진실.svg]]

세 경우 모두 같은 키로 다시 보내니 **승인 1건, `사용 불가·8`로** 모였어요. 0건이던 것은 새로 처리됐고, 1건이던 것은 최초 승인이 돌아왔어요. 어느 쪽인지 몰라도 할 일은 같은 거예요. PostgreSQL은 예외의 이름만 달랐어요(`DataAccessResourceFailureException`).

앱이 받은 오류를 어느 쪽으로든 단정하면 이렇게 돼요.

| 답한 말 | 실제로 0건이면 | 실제로 1건이면 |
|---|---|---|
| "실패했어요" | 맞아요 | 손님이 하나 더 빌려요 |
| "성공했어요" | 열리지 않는 자전거 앞에 서요 | 맞아요 |
| **"확인하고 있어요"** | 같은 키로 다시 처리 | 같은 키로 결과를 찾아요 |

> [!quote]- 실행 기록 원본: LostAck
> ```text out=app/request-LostAck
> [MySQL 8.4]
>   COMMIT이 DB에 닿기 전에 끊김
>     앱이 본 것 : RecoverableDataAccessException, 할 일 UNKNOWN
>     DB의 진실  : 자전거 AVAILABLE·7, 승인 0건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
>   DB는 커밋했는데 답이 오다가 끊김
>     앱이 본 것 : RecoverableDataAccessException, 할 일 UNKNOWN
>     DB의 진실  : 자전거 HELD·8, 승인 1건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
>   손님이 0.15초만 기다림
>     손님이 본 것: 응답 없음
>     DB의 진실  : 자전거 HELD·8, 승인 1건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
> [PostgreSQL 17]
>   COMMIT이 DB에 닿기 전에 끊김
>     앱이 본 것 : DataAccessResourceFailureException, 할 일 UNKNOWN
>     DB의 진실  : 자전거 AVAILABLE·7, 승인 0건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
>   DB는 커밋했는데 답이 오다가 끊김
>     앱이 본 것 : DataAccessResourceFailureException, 할 일 UNKNOWN
>     DB의 진실  : 자전거 HELD·8, 승인 1건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
>   손님이 0.15초만 기다림
>     손님이 본 것: 응답 없음
>     DB의 진실  : 자전거 HELD·8, 승인 1건
>     같은 키로 다시: 201 → 자전거 HELD·8, 승인 1건
> ```

### "없음"은 "안 됐다"가 아니에요

![[cc-21-3_없음은_안_됨이_아니에요.svg]]

손님은 0.5초 만에 기다리기를 그만뒀지만, 서버의 첫 요청은 살아 있었어요. 조회는 커밋된 것만 보여 주니 "없음"이 맞는 답이고, 그 뒤에 승인이 생겼어요.

여기서 **같은 키로 다시 보내는 것이 조회보다 강해요.** 첫 요청이 쥔 행 잠금을 기다렸다가, 끝난 결과를 보고 답하니까요. 새 키로 보냈다면 자기 자신에게 져요.

| 다음에 보낸 것 | 응답 | 손님이 겪는 일 |
|---|---|---|
| 같은 키 | `201`, 첫 요청의 승인 | 빌렸어요 |
| 새 키 | `409 BIKE_UNAVAILABLE` | 빌려 놓고 "이미 나간 자전거"를 봐요 |

**정확히 말하면** 조회의 "없음"을 "안 됐다"로 바꾸려면 세 가지가 더 필요해요. 첫 요청이 **끝났다는 확인**(연결이 끊겨 DB가 되돌렸거나, 정한 시간이 지났거나), 복제본이 아니라 **원본 DB**에서 읽은 것([[CC-7부_여러_인스턴스와_분산_환경#^cc-24|24장]]), 그리고 그 키의 요청이 더는 오지 않는다는 것이에요.

> [!quote]- 코드와 실행 기록 원본: LateCommit
> ```java src=ApprovalService#find
> public CommandStatus find(String tenantId, String riderId, String key) {
>     permissions.check(tenantId, riderId);             // 조회도 권한부터
>     return facts.succeeded(tenantId, riderId, key)
>             .map(a -> new CommandStatus(State.SUCCEEDED, a, null))
>             .orElse(new CommandStatus(State.NOT_FOUND, null, null));
> }
> ```
> ```text out=app/request-LateCommit
> [MySQL 8.4]
>   k1의 첫 요청: 응답 없음
>   k1의 결과 조회: NOT_FOUND
>     새 키로 다시 보내니: 409 BIKE_UNAVAILABLE
>     k1의 결과 조회: SUCCEEDED, 자전거 HELD·8
>   k1의 첫 요청: 응답 없음
>   k1의 결과 조회: NOT_FOUND
>     같은 키로 다시 보내니: 201 R-d8c30c83-8f07-4c40
>     k1의 결과 조회: SUCCEEDED, 자전거 HELD·8
> [PostgreSQL 17]
>   k1의 첫 요청: 응답 없음
>   k1의 결과 조회: NOT_FOUND
>     새 키로 다시 보내니: 409 BIKE_UNAVAILABLE
>     k1의 결과 조회: SUCCEEDED, 자전거 HELD·8
>   k1의 첫 요청: 응답 없음
>   k1의 결과 조회: NOT_FOUND
>     같은 키로 다시 보내니: 201 R-d5fb1b34-bd99-4bd0
>     k1의 결과 조회: SUCCEEDED, 자전거 HELD·8
> ```

### "확인 중"에는 끝이 있어야 해요

![[cc-21-4_확인_중에서_나가는_길.svg]]

끝을 정하지 않으면 손님은 화면 앞에서, 자전거는 잠긴 채로 기다려요. 시간을 넘긴 것은 **조정**(기록을 서로 맞춰 결론을 내는 일)으로 넘겨요.

| 조정할 때 본 것 | 결론 | 누가 |
|---|---|---|
| 같은 키의 승인이 있음 | 성공. 손님에게 알려요 | 자동 |
| 없고, 처음 요청의 시간 한도가 모두 지남 | 같은 키로 한 번 더 보내요. 결과가 결론이에요 | 자동 |
| 손님이 이미 다른 자전거를 빌림 | 승인됐다면 취소와 환불([[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]]) | 규칙이 있으면 자동 |
| DB끼리 말이 다르거나 되풀이해도 안 끝남 | 기록을 붙여 사람에게 | 담당자 |

담당자의 화면에는 지역, 회원, 키, 자전거, 처음 시각, 마지막에 받은 오류가 있어야 해요. 없으면 사람도 추측밖에 못 해요.

### 손님 앱도 같은 규칙을 지켜요

![[cc-21-5_손님_앱의_화면.svg]]

**코드: 키 하나로, 모두 합쳐 정한 시간까지만 (Kotlin)**

```kotlin src=Rent#rent
suspend fun rent(key: String, budget: Duration,
                 send: suspend (String) -> Reply): Screen =
    withTimeoutOrNull(budget) {                        // 모두 합쳐 여기까지만
        var wait = 200L
        var screen: Screen? = null
        while (screen == null) {
            val reply = withTimeoutOrNull(1.seconds) { send(key) }
            when (reply) {
                is Reply.Approved -> screen = Screen.Rented(reply.id)
                is Reply.Refused -> screen = Screen.NotRented(reply.reason)
                Reply.TryLater, null -> {  // 거절이 아니면 같은 키로 다시
                    delay(Random.nextLong(wait + 1))
                    wait = minOf(wait * 2, 1600L)
                }
            }
        }
        screen
    } ?: Screen.Checking(key)                          // 아직 몰라요
```

`key`는 이 함수 밖에서 만들어 휴대폰에 저장해 둔 값이에요. 앱이 꺼졌다 켜져도 같은 키로 물을 수 있어요. 핵심은 시간이 다 됐을 때예요. 실패가 아니라 `Checking`("확인 중")을 돌려줘요. 시간을 나눈 이유는 [[CC-6부_API와_한_번의_업무_효과#^cc-23|23장]]에서 봐요.

> [!quote]- 실행 기록 원본: Rent
> ```text out=app/kotlin-Rent
>   응답을 한 번 잃고 다시 보냄: 화면 Rented(id=R1), 부른 수 2, 쓴 키 1개, 1.1초
>   이미 나간 자전거: 화면 NotRented(reason=BIKE_UNAVAILABLE), 부른 수 1, 쓴 키 1개, 0.0초
>   서버가 끝내 답이 없음: 화면 Checking(key=rental-1), 부른 수 3, 쓴 키 1개, 3.0초
> ```

### 무엇을 고를까요

| 보호 카드 | 같은 키로 확인하기 |
|---|---|
| 무엇을 지키나 | 모르는 결과를 한 건의 승인으로 모으는 것 |
| 어디까지 지키나 | 키와 승인이 같은 DB에 함께 커밋되는 일 |
| 언제 결정되나 | 같은 키의 요청이 커밋된 결과를 봤을 때 |
| 지면 어떻게 하나 | 한도까지 되묻고, 넘기면 조정으로 |
| 남는 위험 | 새 키로 다시 누르는 손님, 결과를 알려 주지 않는 외부 시스템([[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]]) |

**상황별로 고르기**

| 받은 것 | 서버의 답 | 손님 앱의 행동 |
|---|---|---|
| 트랜잭션을 시작도 못 함 | `503 TRY_AGAIN` | 쉬었다가 같은 키로 |
| 커밋하다가 연결이 끊김 | 바로 확인. 있으면 `201`, 없으면 `503 OUTCOME_UNKNOWN` | 쉬었다가 같은 키로 |
| 확정된 거절 | `409`와 이유 | 멈추고 화면에. 다시 빌리려면 새 키로 |
| 응답이 없음 | (손님만 알아요) | 같은 키로 |

`503`과 함께 `Retry-After` 머리글로 언제쯤 다시 올지 알려 줘요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 밤사이 "확인 중"으로 남은 요청 네 건의 기록이 있어요. 자동으로 끝낼 것과 사람에게 넘길 것을 나누고, 이유를 적으세요. [[CC_연습문제#^ex-21|연습문제 21]] · [[CC_연습문제_해설#^sol-21|해설 21]]

**면접 질문**: "커밋하다가 타임아웃이 났어요. 사용자에게 뭐라고 응답하시겠어요?" [[CC_면접_질문#^iv-21|면접 질문 21]]

- 꼬리 질문: 조회해 보니 데이터가 없으면 실패로 답해도 되나요?
- 꼬리 질문: 계속 확인이 안 되면 언제까지 기다리나요?

**핵심 세 문장**

1. 커밋 확인을 잃으면 성공도 실패도 아닌 모름이에요.
2. 같은 키로 다시 보내면 어느 쪽이었든 한 건으로 모여요.
3. 확인 중에는 시간 한도와 넘겨받을 사람을 정해 둬요.

**다음 장으로 넘어갈 기준**: "실패했어요"라고 말해도 되는 때를 말할 수 있으면 돼요. 지금까지는 성공만 기억했어요. 처리 중이거나 거절된 것도 기억해야 할까요?

### 출처

- 응답을 잃은 뒤 멱등 요청을 되풀이해도 되는 이유: [RFC 9110 9.2.2절](https://www.rfc-editor.org/rfc/rfc9110.html#name-idempotent-methods)
- 저장된 결과와 되돌려 주는 응답: [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/)
- 직접 실행(단일 JVM, HTTP, 실제 두 DB, 실제 TCP 연결 끊기): `LostAck`, `LateCommit`, 계약 시험 T12. 손님 앱 `Rent`는 가짜 서버로 했어요

---

## 22장. 멱등 키를 저장하면 모든 중복이 해결될까? ^cc-22

### 먼저 답부터

**아니요. 키는 같은 명령의 되풀이만 막아요. 그것도 키와 업무를 한 트랜잭션으로 커밋할 때만요.**

![[cc-22-1_키가_막는_것.svg]]

- 키를 따로 커밋하면 돈이 **안 가거나 두 번 가요.**
- 성공만 기억하는 방식은 단순하고, 먼저 예약하는 방식은 **진행과 거절**도 기억해요.
- "처리 중"을 적었다면 **멈춘 작업을 넘겨받는 규칙**이 꼭 있어야 해요.

### 어떤 일이 있었나요

> 멱등 키를 Redis에 먼저 적고 환불을 처리했어요. 어느 날 서버가 그 사이에 꺼졌어요. 손님이 다시 누를 때마다 "이미 처리됐어요"가 떴지만 돈은 오지 않았어요.

이 장을 마치면 우리 API에 두 방식 가운데 무엇을 쓸지 정하고, 상태가 바뀌는 규칙을 그릴 수 있어요. 결과를 모르는 요청([[CC-6부_API와_한_번의_업무_효과#^cc-21|21장]])을 알면 충분해요.

### 키와 업무는 함께 커밋해요

![[cc-22-2_키와_돈을_따로_커밋.svg]]

**코드: 같은 세 줄, 다른 커밋**

```java src=KeyApart#orders
static void keyFirst(String key) {
    saveKey(key);      // 커밋
    maybeStop();       // 여기서 멈추면?
    refund();          // 커밋
}
static void moneyFirst(String key) {
    refund();          // 커밋
    maybeStop();
    saveKey(key);      // 커밋
}
static void together(String key) {
    tx.executeWithoutResult(s -> {
        saveKey(key);
        refund();
        maybeStop();
    });                // 함께 커밋
}
```

키를 다른 저장소(Redis나 다른 DB)에 두면 이 "한 트랜잭션"을 만들 수 없어요. 그런 키는 되풀이를 **줄이는** 데만 쓰고, 정확함은 업무 데이터와 같은 DB의 키에 맡겨요.

> [!quote]- 실행 기록 원본: KeyApart
> ```text out=app/request-KeyApart
> [MySQL 8.4]
>   키를 먼저: 첫 요청 멈춤, 다시 보내니 이미 처리했어요, 돌려준 돈 0원
>   돈을 먼저: 첫 요청 멈춤, 다시 보내니 성공, 돌려준 돈 200원
>   한 트랜잭션: 첫 요청 멈춤, 다시 보내니 성공, 돌려준 돈 100원
> [PostgreSQL 17]
>   키를 먼저: 첫 요청 멈춤, 다시 보내니 이미 처리했어요, 돌려준 돈 0원
>   돈을 먼저: 첫 요청 멈춤, 다시 보내니 성공, 돌려준 돈 200원
>   한 트랜잭션: 첫 요청 멈춤, 다시 보내니 성공, 돌려준 돈 100원
> ```

### 성공만 기억하거나, 먼저 예약하거나

![[cc-22-3_이력만_또는_예약.svg]]

5부의 승인은 **성공 이력 방식**이에요. 승인 행에 키가 들어 있어 따로 저장할 것이 없어요. **예약 방식**은 명령마다 기록을 하나 두고, 일하기 전에 "처리 중"을 먼저 커밋해요.

#### 실행 직전: 같은 두 사건을 겪게 해요

승인하기 직전에 서버 프로세스를 진짜로 죽여요. 그리고 거절당한 회원이, 자전거가 반납된 뒤에 같은 키로 다시 보내요.

#### 실행 직후: 기억하는 것이 달라요

| 사건 | 성공 이력만 | 먼저 예약 |
|---|---|---|
| 서버가 죽은 뒤 결과 조회 | 없음 | **처리 중** |
| 다른 서버로 다시 보냄 | 바로 승인 | 한도(2초)가 지나야 승인 |
| 거절된 k2를 반납 뒤에 다시 | **승인됨** | 처음과 같은 거절 |

어느 쪽도 틀린 것은 아니에요. 거절됐던 요청이 나중에 살아나도 되는지는 **업무가 정할 일**이에요. "아까 안 된다고 해서 다른 것을 빌렸는데" 뒤늦게 승인되면 곤란하죠.

> [!quote]- 실행 기록 원본: CrashAfterReserve, RefusedAgain
> ```text out=app/request-CrashAfterReserve
> [MySQL 8.4 · 성공 이력만]
>   죽은 서버에 보낸 요청: 연결이 끊김, 프로세스 종료 코드 1
>     결과 조회: NOT_FOUND, 자전거 AVAILABLE·7
>     다른 서버로 다시: 201 R-179892f9-8c2f-4242
> [MySQL 8.4 · 먼저 예약]
>   죽은 서버에 보낸 요청: 연결이 끊김, 프로세스 종료 코드 1
>     결과 조회: PROCESSING, 자전거 AVAILABLE·7
>     다른 서버로 다시: 응답 없음
>     계속 다시 보내니 : 201 R-e13755f0-eef8-4ee9, 첫 재전송부터 2초쯤 뒤
>     몇 번째 시도인가 : 2, 승인 1건
> [PostgreSQL 17 · 성공 이력만]
>   죽은 서버에 보낸 요청: 연결이 끊김, 프로세스 종료 코드 1
>     결과 조회: NOT_FOUND, 자전거 AVAILABLE·7
>     다른 서버로 다시: 201 R-ab1c91ee-4ae5-4271
> [PostgreSQL 17 · 먼저 예약]
>   죽은 서버에 보낸 요청: 연결이 끊김, 프로세스 종료 코드 1
>     결과 조회: PROCESSING, 자전거 AVAILABLE·7
>     다른 서버로 다시: 응답 없음
>     계속 다시 보내니 : 201 R-f0a1cb3b-6622-47d8, 첫 재전송부터 2초쯤 뒤
>     몇 번째 시도인가 : 2, 승인 1건
> ```
> ```text out=app/request-RefusedAgain
> [MySQL 8.4 · 성공 이력만]
>   U2의 k2 첫 요청: 409 BIKE_UNAVAILABLE
>   U1이 반납한 뒤 k2를 다시: 201 R-3b560435-4cbe-4d67, 자전거 HELD·10
> [MySQL 8.4 · 먼저 예약]
>   U2의 k2 첫 요청: 409 BIKE_UNAVAILABLE
>   U1이 반납한 뒤 k2를 다시: 409 BIKE_UNAVAILABLE, 자전거 AVAILABLE·9
> [PostgreSQL 17 · 성공 이력만]
>   U2의 k2 첫 요청: 409 BIKE_UNAVAILABLE
>   U1이 반납한 뒤 k2를 다시: 201 R-03233bea-f4c4-4647, 자전거 HELD·10
> [PostgreSQL 17 · 먼저 예약]
>   U2의 k2 첫 요청: 409 BIKE_UNAVAILABLE
>   U1이 반납한 뒤 k2를 다시: 409 BIKE_UNAVAILABLE, 자전거 AVAILABLE·9
> ```

### 예약은 상태 네 개로 움직여요

![[cc-22-4_명령_기록의_상태.svg]]

**코드: 먼저 적고, 못 적었으면 기록을 보고 정하기**

```java src=ReservedApproval#flow
public Approved approve(Approve c) {
    permissions.check(c.tenantId(), c.riderId());
    long giveUp = System.nanoTime() + WAIT_NANOS;
    Optional<Approved> done = first(c) ? work(c, 1) : Optional.empty();
    while (done.isEmpty()) {                          // 기록을 보고 정해요
        var row = records.find(c).orElseThrow();
        if (!row.bikeId().equals(c.bikeId()))
            throw new Refused(Refused.Reason.KEY_REUSED);
        if (row.state() == State.SUCCEEDED) return row.approved();
        if (row.state() == State.REFUSED)
            throw new Refused(Refused.Reason.valueOf(row.refusal()));
        if (records.takeOver(c, row.attemptNo()))
            done = work(c, row.attemptNo() + 1);
        else if (System.nanoTime() > giveUp) throw new InProgress();
        else pause();
    }
    return done.get();
}
```

`first`는 "처리 중" 한 줄을 새 트랜잭션으로 넣어요. 기본키에 걸리면 이미 온 명령이니 기록을 읽어요. 아직 처리 중이면 2초까지 기다리다가 `409 IN_PROGRESS`로 답해요. 거절이 아니라 "같은 키로 다시 물어보세요"예요.

입력도 이때 고정돼요. 같은 키로 두 자전거를 동시에 눌러도(T8) 늦은 쪽은 자전거를 건드리기 전에 멈춰요. 성공 이력 방식은 둘 다 자전거를 바꾼 뒤 유일 제약에서 갈리고, 늦은 쪽이 되돌려져요.

> [!quote]- 코드 원본: 시도 하나와 상태 바꾸기
> ```java src=ReservedApproval#work
> /** mine번째 시도. 비어 있으면 "기록을 다시 보세요"예요. */
> private Optional<Approved> work(Approve c, int mine) {
>     try {
>         Integer pinned = records.find(c).orElseThrow().seen();
>         int seen = pinned != null ? pinned : facts.availableVersion(c);
>         records.pin(c, mine, seen);
>         return Optional.ofNullable(tx.execute(s -> {
>             var done = approver.attempt(c, seen);
>             if (records.succeed(c, mine, done)) return done;
>             s.setRollbackOnly();              // 누가 넘겨받았어요. 내 변경은 취소
>             return null;
>         }));
>     } catch (RuntimeException e) {
>         switch (Failure.of(e)) {
>             case LOST -> records.end(c, mine, State.REFUSED, whyLost(c));
>             case TRANSIENT -> records.end(c, mine, State.RETRYABLE, null);
>             case UNKNOWN -> { }               // 커밋됐을 수도 있으니 그대로 둬요
>             case OTHER -> {
>                 if (e instanceof Refused r)
>                     records.end(c, mine, State.REFUSED, r.reason.name());
>                 else {
>                     records.end(c, mine, State.RETRYABLE, null);
>                     throw e;
>                 }
>             }
>         }
>         return Optional.empty();
>     }
> }
> ```
> ```java src=CommandRecords#succeed
> /** 승인과 같은 트랜잭션에서 불러요. false면 이미 다른 시도가 넘겨받았어요. */
> @Transactional(propagation = Propagation.MANDATORY)
> public boolean succeed(Approve c, int mine, Approved done) {
>     return sql("""
>         UPDATE command_record SET command_state = 'SUCCEEDED',
>             approval_id = :id, held_version = :held
>         """ + MINE + """
>          AND attempt_no = :mine AND command_state = 'PROCESSING'
>         """, c).param("id", done.approvalId())
>             .param("held", done.heldVersion()).param("mine", mine)
>             .update() == 1;
> }
> ```

### 멈춘 작업은 넘겨받되, 깨어나도 막아요

"처리 중"인 채 서버가 죽으면 아무도 그 기록을 끝내 주지 않아요. 그래서 한도를 넘기면 다음 요청이 **시도 번호를 올리며** 넘겨받아요.

**코드: 넘겨받는 조건**

```java src=CommandRecords#takeover
/** 넘겨받기: 다시 해도 되는 실패거나, 처리 중인 채 한도를 넘겼을 때만. */
@Transactional
public boolean takeOver(Approve c, int previous) {
    return sql("""
        UPDATE command_record
        SET command_state = 'PROCESSING', attempt_no = attempt_no + 1,
            started_at = CURRENT_TIMESTAMP(6)
        """ + MINE + """
         AND attempt_no = :previous
         AND (command_state = 'RETRYABLE'
              OR command_state = 'PROCESSING' AND started_at
                 < CURRENT_TIMESTAMP(6) - INTERVAL '%d' SECOND)
        """.formatted(leaseSeconds), c)
            .param("previous", previous).update() == 1;
}
```

그런데 먼저 시도가 죽은 것이 아니라 **멈춰 있던** 거라면요?

![[cc-22-5_늦게_깨어난_첫_시도.svg]]

승인과 "성공" 표시가 한 트랜잭션이라, 표시가 0행이면 자전거를 바꾼 것까지 되돌려져요. 두 요청은 모두 시도 2의 승인을 받았어요.

**정확히 말하면** 이 조건은 **같은 DB 안의 변경**만 막아요. 멈추기 전에 이미 보낸 문자나 자물쇠 명령은 되돌리지 못해요. 바깥까지 막는 방법은 [[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]에서 봐요. 처음 본 자전거 번호도 기록에 함께 적어 둬서, 넘겨받은 시도가 새 번호로 다른 판단을 하지 않아요.

> [!quote]- 실행 기록 원본: LateWorker
> ```text out=app/request-LateWorker
> [MySQL 8.4]
>   아무것도 바꾸기 전에 멈춤
>     둘째가 넘겨받은 뒤: 시도 2, 끝남
>     둘 다 끝난 뒤     : 시도 2, 두 응답이 같은 승인, 승인 1건, 자전거 HELD·8
>   자전거와 승인을 바꾸고, 커밋 전에 멈춤
>     둘째가 넘겨받은 뒤: 시도 2, 첫째의 행 잠금을 기다림
>     둘 다 끝난 뒤     : 시도 2, 두 응답이 같은 승인, 승인 1건, 자전거 HELD·8
> [PostgreSQL 17]
>   아무것도 바꾸기 전에 멈춤
>     둘째가 넘겨받은 뒤: 시도 2, 끝남
>     둘 다 끝난 뒤     : 시도 2, 두 응답이 같은 승인, 승인 1건, 자전거 HELD·8
>   자전거와 승인을 바꾸고, 커밋 전에 멈춤
>     둘째가 넘겨받은 뒤: 시도 2, 첫째의 행 잠금을 기다림
>     둘 다 끝난 뒤     : 시도 2, 두 응답이 같은 승인, 승인 1건, 자전거 HELD·8
> ```

### 다섯 구현이 같은 시험을 통과했어요

예약 방식도 승인 계약의 시험을 똑같이 치렀어요. 커밋 확인을 잃는 T12까지 두 DB에서 다섯 번씩 통과했어요.

| 시험 | 성공 이력 방식 | 예약 방식 |
|---|---|---|
| T7 같은 요청 둘이 겹침 | 둘 다 시도하고, 진 쪽이 이력을 찾음 | 둘째는 기다렸다가 같은 결과 |
| T8 같은 키로 두 자전거 | 유일 제약에서 갈리고 되돌림 | 자전거를 바꾸기 전에 거절 |
| T12 확인을 잃음 | 바로 확인하거나 같은 키로 | 처리 중이면 한도 뒤 넘겨받음 |

> [!quote]- 실행 기록 원본: 계약 시험
> 일부러 틀린 "조건 없음"은 두 회원이 다투는 시험(T3)과 늦게 돌아온 요청의 시험(T10)에서 걸려요. 구현 다섯 개의 결과가 한 줄에 있어요.
> ```text out=app/계약-T1~T12
> [MySQL 8.4] 시험마다 5번
>   조건 없음 | 조건부 UPDATE | @Version | 먼저 잠금 | 예약 | 시험
>   통과 | 통과 | 통과 | 통과 | 통과 | T1 처음 승인
>   통과 | 통과 | 통과 | 통과 | 통과 | T2 응답을 잃고 다시 보냄
>   실패 | 통과 | 통과 | 통과 | 통과 | T3 두 회원이 한 자전거를 다툼
>   통과 | 통과 | 통과 | 통과 | 통과 | T4 같은 키에 다른 자전거
>   통과 | 통과 | 통과 | 통과 | 통과 | T5 권한 없는 지역
>   통과 | 통과 | 통과 | 통과 | 통과 | T6 커밋 전에 실패한 뒤 다시 보냄
>   통과 | 통과 | 통과 | 통과 | 통과 | T7 같은 요청 둘이 겹침
>   통과 | 통과 | 통과 | 통과 | 통과 | T8 같은 키로 두 자전거를 동시에
>   통과 | 통과 | 통과 | 통과 | 통과 | T9 두 회원이 우연히 같은 키
>   실패 | 통과 | 통과 | 통과 | 통과 | T10 7을 읽고 늦게 돌아온 작업
>   통과 | 통과 | 통과 | 통과 | 통과 | T11 반납과 재대여 뒤의 재전송
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋된 뒤 확인을 잃음
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋되기 전에 끊김
> [PostgreSQL 17] 시험마다 5번
>   조건 없음 | 조건부 UPDATE | @Version | 먼저 잠금 | 예약 | 시험
>   통과 | 통과 | 통과 | 통과 | 통과 | T1 처음 승인
>   통과 | 통과 | 통과 | 통과 | 통과 | T2 응답을 잃고 다시 보냄
>   실패 | 통과 | 통과 | 통과 | 통과 | T3 두 회원이 한 자전거를 다툼
>   통과 | 통과 | 통과 | 통과 | 통과 | T4 같은 키에 다른 자전거
>   통과 | 통과 | 통과 | 통과 | 통과 | T5 권한 없는 지역
>   통과 | 통과 | 통과 | 통과 | 통과 | T6 커밋 전에 실패한 뒤 다시 보냄
>   통과 | 통과 | 통과 | 통과 | 통과 | T7 같은 요청 둘이 겹침
>   통과 | 통과 | 통과 | 통과 | 통과 | T8 같은 키로 두 자전거를 동시에
>   통과 | 통과 | 통과 | 통과 | 통과 | T9 두 회원이 우연히 같은 키
>   실패 | 통과 | 통과 | 통과 | 통과 | T10 7을 읽고 늦게 돌아온 작업
>   통과 | 통과 | 통과 | 통과 | 통과 | T11 반납과 재대여 뒤의 재전송
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋된 뒤 확인을 잃음
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋되기 전에 끊김
> ```

### 무엇을 고를까요

| 보호 카드 | 성공 이력 방식 | 예약 방식 |
|---|---|---|
| 무엇을 지키나 | 커밋된 성공이 하나인 것 | 명령의 진행과 결론이 하나인 것 |
| 어디까지 지키나 | 성공만. 거절과 진행은 몰라요 | 성공, 거절, 처리 중. 같은 DB 안 |
| 언제 결정되나 | 승인이 커밋될 때 | 처음 "처리 중"을 넣을 때 |
| 지면 어떻게 하나 | 되돌리고 이력을 찾아요 | 기다리거나 처리 중이라고 답해요 |
| 남는 위험 | 거절이 나중에 되살아남 | 멈춘 기록, 너무 짧은 한도, 늘어난 쓰기 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 짧은 트랜잭션 하나로 끝남 | 성공 이력. 단순하고 복구할 것이 없어요 |
| 거절도 똑같이 되돌려 줘야 함 | 예약 |
| 몇 초 넘게 걸리거나 외부를 불러야 함 | 예약하고, 진행을 조회하게 해요([[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]]) |
| 키를 넣을 업무 표가 없음 | 예약. 기록 표가 그 자리를 대신해요 |

넘겨받는 한도는 **가장 오래 걸리는 정상 처리보다 길게** 잡아요. 짧으면 서로 넘겨받기만 하다가 아무도 못 끝내요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 복구를 빠르게 하려고 한도를 1초로 줄였더니, 정상 처리에 1.5초 걸리는 날 승인이 하나도 안 됐어요. 왜 그런지 시도 번호로 설명하고 고치세요. [[CC_연습문제#^ex-22|연습문제 22]] · [[CC_연습문제_해설#^sol-22|해설 22]]

**면접 질문**: "멱등 키를 Redis에 저장하면 어떤 문제가 있나요?" [[CC_면접_질문#^iv-22|면접 질문 22]]

- 꼬리 질문: 처리 중에 서버가 죽으면 그 키는 어떻게 되나요?
- 꼬리 질문: 처리 중인 요청이 또 오면 무엇을 응답하나요?

**핵심 세 문장**

1. 키는 되풀이를 막고, 경쟁은 조건부 UPDATE가, 새로 누른 것은 업무 규칙이 막아요.
2. 키와 업무 결과는 같은 트랜잭션에서 커밋해요.
3. "처리 중"을 적었다면 넘겨받는 한도와 시도 번호가 함께 있어야 해요.

**다음 장으로 넘어갈 기준**: 상태 네 개의 화살표를 보지 않고 그릴 수 있으면 돼요. 이제 다시 보내도 안전해요. 그런데 모두가 안심하고 다시 보내면 서버는 괜찮을까요?

### 출처

- 식별자와 변경을 함께(원자적으로) 기록하기: [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/)
- 처리 중일 때의 응답: [The Idempotency-Key HTTP Header Field(초안 09)](https://www.ietf.org/archive/id/draft-ietf-httpapi-idempotency-key-header-09.html)
- 성공과 실패 가운데 무엇을 저장하나: [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests)
- 직접 실행(실제 두 DB): `KeyApart`, `RefusedAgain`, `LateWorker`(단일 JVM), `CrashAfterReserve`(실제 프로세스를 종료), 계약 시험 T1~T12

---

## 23장. 재시도가 서비스 전체를 더 느리게 만들 수 있을까? ^cc-23

### 먼저 답부터

**네. 층마다 세 번씩 다시 부르면 맨 끝은 스물일곱 번 불려요. 한 층에서만, 정한 시간 안에서, 서로 다른 때에 다시 해요.**

![[cc-23-1_층마다_세_번.svg]]

- 재시도는 **아픈 서버에게 일을 더 주는** 일이에요.
- 다시 하는 층은 하나로, 시간은 **모두 합쳐서** 정해요.
- 계속 실패하면 부르지 않는 편이 나아요.

### 어떤 일이 있었나요

> 자물쇠 서비스가 1초 멈췄어요. 1초 뒤에는 멀쩡해졌는데, 앱은 그 뒤로도 한참 동안 느렸어요. 멈춘 동안 실패한 요청들이 똑같은 간격으로 함께 돌아오고 있었어요.

이 장을 마치면 호출 그림을 보고 최악의 호출 수와 시간을 계산하고, 줄일 수 있어요. 다시 해도 되는 실패([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19|19장]])와 같은 키로 다시 보내기([[CC-6부_API와_한_번의_업무_효과#^cc-21|21장]])를 알면 충분해요.

### 다시 하는 층은 하나만 둬요

층이 하나 늘 때마다 곱해져요. 그래서 덧셈으로 짐작하면 틀려요.

| 층마다 부르는 횟수 | 맨 끝이 불리는 최대 횟수 |
|---|---:|
| 앱 3 | 3 |
| 앱 3 × 문지기 3 × 승인 서비스 3 | 27 |
| 다섯 층이 3번씩 | 243 |

어느 층이 좋을까요?

| 다시 하는 층 | 좋은 점 | 조심할 점 |
|---|---|---|
| 손님 앱 | 응답을 잃은 것까지 되살려요 | 느린 통신을 여러 번 오가요 |
| 실패한 곳의 바로 위 | 교착처럼 잠깐의 문제를 싸게 되풀이해요 | 위층은 다시 하지 말아야 해요 |

이 책의 승인 서비스는 DB의 잠깐 문제만 세 번까지 되풀이하고([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19|19장]]), 응답을 잃은 것은 손님 앱에 맡겨요. 두 층이 다시 하지만 **서로 다른 실패**를 맡아요. 승인 서비스가 이미 되풀이해 본 것은 `TRY_AGAIN`과 `Retry-After`로 알려서 앱이 쉬었다 오게 해요.

> [!quote]- 코드와 실행 기록 원본: Amplify
> ```java src=Amplify#call
> static int call(URI next, int tries) throws Exception {
>     for (int i = 1; ; i++) {
>         int status = http.send(HttpRequest.newBuilder(next).build(),
>                 HttpResponse.BodyHandlers.discarding()).statusCode();
>         if (status < 500 || i == tries) return status;
>     }
> }
> ```
> ```text out=app/request-Amplify
>   앱 1번 × 문지기 1번 × 승인 서비스 1번: 문지기 1, 승인 서비스 1, 자물쇠 서비스 1번 불림. 손님이 본 것 503
>   앱 3번 × 문지기 3번 × 승인 서비스 3번: 문지기 3, 승인 서비스 9, 자물쇠 서비스 27번 불림. 손님이 본 것 503
>   앱 3번 × 문지기 1번 × 승인 서비스 1번: 문지기 3, 승인 서비스 3, 자물쇠 서비스 3번 불림. 손님이 본 것 503
>   앱 1번 × 문지기 1번 × 승인 서비스 3번: 문지기 1, 승인 서비스 1, 자물쇠 서비스 3번 불림. 손님이 본 것 503
> ```

### 똑같이 쉬면 똑같이 돌아와요

#### 실행 직전: 서버가 1초 멈췄다가 살아나요

손님 300명이 동시에 불렀다가 모두 실패했어요. 살아난 서버는 한 번에 다섯 명씩, 0.01초에 처리할 수 있어요. 자리가 없으면 바로 거절해요. **쉬는 방법만** 바꿔요.

**코드: 쉬는 시간 세 가지**

```java src=Storm#waits
static int fixed(int failed)   { return 100; }
static int doubled(int failed) { return 100 << Math.min(failed - 1, 4); }
static int jittered(int failed) {                  // 0초부터 그 값까지 아무 데나
    return ThreadLocalRandom.current().nextInt(doubled(failed) + 1);
}
```

#### 실행 직후: 두 배씩 쉬는 것만으로는 모자라요

![[cc-23-2_모두가_함께_돌아와요.svg]]

두 배씩 쉬는 **지수 백오프**는 부르는 횟수를 줄이려고 써요. 그런데 모두가 같은 때 실패했으니 같은 때 돌아와요. 다섯 명만 들어가고 나머지는 또 함께 1.6초를 쉬어요. 그 사이 서버는 놀아요.

0초부터 그 시간까지 **아무 때나** 쉬게 하는 것을 **지터**(jitter)라고 해요. 부르는 때가 흩어져 놀던 시간까지 쓰니 횟수도 줄고 빨리 끝나요. 이 숫자는 이 컴퓨터와 이 조건의 것이에요. 크기의 차이만 보세요.

> [!quote]- 실행 기록 원본: Storm
> ```text out=app/request-Storm
>   늘 0.1초 쉼: 모두 11973번 부름, 모두 성공하기까지 살아난 뒤 5.9초
>     처음 4초, 0.1초마다 부른 수: 300 300 300 300 300 300 300 300 300 300 300 292 287 282 277 272 267 262 257 252 247 242 237 232 227 222 217 212 207 202 197 192 187 182 177 172 167 162 157 152
>   쉬는 시간을 두 배씩: 모두 10350번 부름, 모두 성공하기까지 살아난 뒤 94.9초
>     처음 4초, 0.1초마다 부른 수: 300 300 0 300 0 0 0 300 0 0 0 0 0 0 0 300 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 295 0 0 0 0 0 0 0 0
>   두 배씩, 조금씩 다르게: 모두 1842번 부름, 모두 성공하기까지 살아난 뒤 1.9초
>     처음 4초, 0.1초마다 부른 수: 678 194 153 97 108 73 46 57 56 50 54 32 29 20 25 19 19 23 21 16 18 17 14 11 7 3 1 0 1 0 0 0 0 0 0 0 0 0 0 0
> ```

### 시간은 모두 합쳐서 정해요

![[cc-23-3_모두_합쳐_3초.svg]]

"한 번에 1초, 세 번까지"만 정하면 쉬는 시간과 아래층의 재시도가 더해져 손님이 언제까지 기다릴지 아무도 몰라요. **시간 예산**은 거꾸로예요. 손님이 기다릴 시간을 먼저 정하고, 남은 만큼만 시도해요([[CC-6부_API와_한_번의_업무_효과#^cc-21|21장]]의 `rent`가 그렇게 해요).

예산은 아래층에도 알려 줘요. 손님이 떠난 일을 서버가 모르고 계속하면, 새 손님이 그 뒤에 줄을 서요.

![[cc-23-4_떠난_손님의_일.svg]]

**코드: 일을 시작하기 전에 마감부터 보기**

```java src=Wasted#check
if (checkDeadline && System.nanoTime() > deadline) {
    skipped.incrementAndGet();
    return null;                          // 받을 사람이 없는 일은 버려요
}
```

**정확히 말하면** 버려도 되는 것은 **아직 시작하지 않은 일**이에요. 커밋을 보낸 뒤에는 시간이 지났어도 결과를 모르는 요청이니 확인해야 해요. 마감은 시각이 아니라 "남은 시간"으로 전해야 서버끼리 시계가 달라도 괜찮아요([[CC-7부_여러_인스턴스와_분산_환경#^cc-24|24장]]).

> [!quote]- 실행 기록 원본: Wasted
> ```text out=app/request-Wasted
>   마감을 안 봄: 제때 끝난 일 3, 떠난 뒤에 한 일 7, 버린 일 0, 새 손님이 기다린 시간 2.3초
>   마감을 봄: 제때 끝난 일 3, 떠난 뒤에 한 일 1, 버린 일 6, 새 손님이 기다린 시간 0.5초
> ```

### 느린 이웃이 모두를 붙잡지 못하게 해요

일꾼 열 명이 자물쇠 요청과 지도 요청을 함께 받아요. 자물쇠 서비스가 한 번에 1초씩 걸리기 시작했어요.

![[cc-23-5_느린_이웃.svg]]

| 방법 | 하는 일 | 아쉬운 점 |
|---|---|---|
| 기다리는 한도 | 일꾼이 붙잡히는 시간을 줄여요 | 몰리면 여전히 모두 붙잡혀요 |
| 동시 수 한도 | 셋만 기다리고 나머지는 바로 거절해요 | 평소에 너무 낮으면 멀쩡할 때도 거절해요 |
| **회로 차단기** | 계속 실패하면 아예 부르지 않아요 | 결과를 본 뒤에야 열려요. 이미 보낸 것은 못 막아요 |

**코드: 자리가 있을 때만 부르기**

```java src=SlowNeighbor#limited
static boolean limited() throws InterruptedException {
    if (!room.tryAcquire()) return false;          // 셋이 이미 기다려요. 바로 거절
    try { return lock(200); } finally { room.release(); }
}
```

스프링 7에서는 `@ConcurrencyLimit(limit = 3, policy = ThrottlePolicy.REJECT)`로 같은 일을 할 수 있어요. 정책을 적지 않으면 거절하지 않고 **기다려요.**

### 차단기는 상태가 셋이에요

![[cc-23-6_회로_차단기.svg]]

차단기가 열려 있을 때 무엇을 답할지는 업무마다 달라요. 지도는 조금 전 값을 보여 줘도 되지만, **승인은 "됐다"고 답하면 안 돼요.** "지금은 빌릴 수 없어요"가 맞는 답이에요([[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-38|38장]]).

업무의 거절(`409`)은 실패로 세지 않아요. 이미 나간 자전거를 누른 손님이 많다고 승인 전체를 끊으면 안 되니까요. 늘어난 상태만큼 시험할 것도 늘어요. 운영에서는 직접 만든 것 대신 Resilience4j처럼 널리 쓰는 것을 골라요.

> [!quote]- 코드와 실행 기록 원본: Breaker, SlowNeighbor
> ```java src=Breaker#breaker
> class Breaker {
>     enum State { CLOSED, OPEN, HALF_OPEN }
>     private final int limit; private final long openNanos;
>     private State state = State.CLOSED;
>     private int failures; private long openedAt;
>     Breaker(int limit, long openMillis) {
>         this.limit = limit; openNanos = openMillis * 1_000_000;
>     }
> 
>     /** 지금 불러도 되나요? */
>     synchronized boolean allow() {
>         if (state == State.OPEN && System.nanoTime() - openedAt >= openNanos) {
>             state = State.HALF_OPEN;
>             return true;                              // 이 요청 하나로 시험해요
>         }
>         return state == State.CLOSED;
>     }
>     synchronized void succeeded() { state = State.CLOSED; failures = 0; }
>     synchronized void failed() {
>         if (state == State.HALF_OPEN || ++failures >= limit) {
>             state = State.OPEN; openedAt = System.nanoTime(); failures = 0;
>         }
>     }
>     synchronized State state() { return state; }
> }
> ```
> ```text out=app/request-SlowNeighbor
>   그냥 부름: 지도가 가장 오래 걸린 시간 3.8초, 자물쇠 서비스를 부른 수 40
>   0.2초까지만 기다림: 지도가 가장 오래 걸린 시간 0.6초, 자물쇠 서비스를 부른 수 40
>   0.2초, 동시에 셋까지: 지도가 가장 오래 걸린 시간 0.0초, 자물쇠 서비스를 부른 수 4
>   0.2초, 차단기: 지도가 가장 오래 걸린 시간 0.2초, 자물쇠 서비스를 부른 수 14
>   차단기의 상태: OPEN
>   1초 뒤 첫 요청은 보내 봄: true, 그사이 다른 요청: false
>   성공하면: CLOSED
> ```

### 무엇을 고를까요

| 보호 카드 | 시간 예산 안의 재시도 |
|---|---|
| 무엇을 지키나 | 잠깐의 실패를 넘기면서도 부하를 정한 배수 안에 두는 것 |
| 어디까지 지키나 | 이 규칙을 지키는 층. 규칙 밖의 층이 하나 있으면 다시 곱해져요 |
| 언제 결정되나 | 예산이 끝나거나, 확정된 답을 들었을 때 |
| 지면 어떻게 하나 | "확인 중"이나 "잠시 뒤"로 답하고 멈춰요 |
| 남는 위험 | 라이브러리에 숨은 재시도, 멱등이 아닌 호출 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 교착, 직렬화 실패 | 실패한 곳의 바로 위에서 두세 번, 짧게 다르게 쉬기 |
| 응답 없음 | 맨 바깥에서 같은 키로, 두 배씩 다르게 쉬기 |
| 확정된 거절, 잘못된 입력 | 다시 하지 않기 |
| 한 의존 대상이 느려짐 | 기다리는 한도와 동시 수 한도를 함께 |
| 계속 실패함 | 차단기. 열렸을 때의 답을 업무와 정해 두기 |

HTTP 클라이언트, 메시지 도구, 문지기에는 **기본으로 켜진 재시도**가 있을 수 있어요. 층마다 설정을 찾아 표로 적어 두세요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 앱 3번, 문지기 2번, 승인 서비스 4번까지 부르고 한 번에 2초씩 기다려요. 최악의 호출 수와 시간을 계산하고, 손님이 5초 안에 답을 듣게 다시 정하세요. [[CC_연습문제#^ex-23|연습문제 23]] · [[CC_연습문제_해설#^sol-23|해설 23]]

**면접 질문**: "외부 API 호출이 실패하면 어떻게 재시도하시겠어요?" [[CC_면접_질문#^iv-23|면접 질문 23]]

- 꼬리 질문: 지수 백오프만 쓰면 왜 부족한가요?
- 꼬리 질문: 서킷 브레이커는 언제 도움이 되고, 언제 해가 되나요?

**핵심 세 문장**

1. 재시도 횟수는 층마다 곱해져요. 같은 실패는 한 층만 맡아요.
2. 모두 합친 시간을 정하고, 쉬는 시간은 서로 다르게 해요.
3. 계속 느린 상대에게는 덜 부르는 것이 돕는 거예요.

**다음 장으로 넘어갈 기준**: 우리 서비스의 호출 그림에 층마다 횟수를 적고 곱할 수 있으면 돼요. 지금까지 서버는 하나였어요. 두 대가 되면 "누가 먼저인지"는 누가 정할까요?

### 출처

- 다섯 층의 243배, 한 곳에서만 다시 하기, 지터: [AWS Builders' Library, Timeouts, retries, and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter)
- 재시도 예산, 마감 전달, 떠난 손님의 일: [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/)
- `@ConcurrencyLimit`, `@Retryable`: [Spring Framework, Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html)
- 직접 실행(단일 JVM): `Amplify`(HTTP 서버 셋), `Storm`(손님 300명), `Wasted`, `SlowNeighbor`(일꾼 10명), `Breaker`

---

이전: [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계|5부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-7부_여러_인스턴스와_분산_환경|7부]]
