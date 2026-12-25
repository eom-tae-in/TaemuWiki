---
tags: [java, spring, api]
---
# 돌멩이 서비스 계약과 변경 이력 ^ct-top

[[SA_학습_로드맵|학습 로드맵]] · 왜 이렇게 정했나: [[SA_설계_결정문#^adr-3|결정 3]] · 배우는 곳: [[SA-8부_모듈과_서비스_사이의_계약#^sa-28|28장]]부터 [[SA-8부_모듈과_서비스_사이의_계약#^sa-31|31장]]까지, [[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-61|61장]]

**계약은 남이 믿고 쓰는 약속이에요. 돌멩이 서비스에는 두 가지가 있어요. 화면이 부르는 HTTP와, 대여가 보상에 알리는 반납 소식이에요.**

![[sa-a5_약속마다_아픈_사람이_달라요.svg]]

- 거절에도 약속이 있어요. **다시 보내도 되는지**를 `retry` 칸으로 말해요.
- "읽힌다"와 "맞는 답이 나온다"는 **다른 시험**이에요.
- 바꿀 때는 [[SA_계약과_변경_이력#^ct-order|어느 쪽을 먼저 배포할지]]부터 정해요.

## 화면이 부르는 문 일곱 개 ^ct-http

| 부탁 | 하는 일 | 성공 | 다시 보내면 |
|---|---|---|---|
| `GET /tenants/{지역}/stations/{대여소}` | 지도의 사본 | 200 | 늘 괜찮아요 |
| `POST /tenants/{지역}/rentals` | 빌리기. `Idempotency-Key` 필요 | **202** 받아들였을 뿐 | 같은 대여를 돌려줘요 |
| `GET /tenants/{지역}/rentals/{대여}` | 대여 하나와 보상 상태 | 200 | 늘 괜찮아요 |
| `POST …/rentals/{대여}/returns` | 반납하기 | 200 | 같은 시각이면 같은 답 |
| `GET /tenants/{지역}/me/rewards` | 내 포인트와 까닭 | 200 | 늘 괜찮아요 |
| `POST /device/results` | 자물쇠의 결과(실습용 가짜) | 200 | 같은 결과면 같은 답 |
| `GET /ops/tenants/{지역}/cases` | 운영자가 보는 밀린 일 | 200 | 늘 괜찮아요 |

아래 예시는 모두 둘째 판을 켜고 **진짜로 주고받은 것**이에요.

**빌리기**

```text out=scripts/60-api lines=15-27
## 빌리기
POST /tenants/A/rentals
Authorization: Bearer lab-A-U1
Idempotency-Key: K1
{"bike": "B17"}
→ 202
{
 "rental": "R1",
 "command": "C1",
 "bike": "B17",
 "status": "UNLOCKING",
 "asOf": "2026-03-31T14:00:00Z"
}
```

"지금 열리는 중"이라 200이 아니라 202예요. 앱은 대여 번호로 다시 물어봐요.

**반납하기**. 반납은 끝났지만 보상은 아직이에요.

```text out=scripts/60-api lines=52-67
## 반납하기
POST /tenants/A/rentals/R1/returns
Authorization: Bearer lab-A-U1
{"lockedAt": "2026-03-31T14:00:10Z"}
→ 200
{
 "rental": "R1",
 "command": "C1",
 "bike": "B17",
 "status": "RETURNED",
 "asOf": "2026-03-31T14:00:00Z",
 "returnedAt": "2026-03-31T14:00:10Z",
 "reward": {
  "status": "PENDING"
 }
}
```

**조금 뒤의 대여 하나 보기**. 왜 200점인지 정책도 함께 줘요.

```text out=scripts/60-api lines=102-118
## 대여 하나 보기
GET /tenants/A/rentals/R1
Authorization: Bearer lab-A-U1
→ 200
{
 "rental": "R1",
 "command": "C1",
 "bike": "B17",
 "status": "RETURNED",
 "asOf": "2026-03-31T14:00:00Z",
 "returnedAt": "2026-03-31T14:00:10Z",
 "reward": {
  "status": "PAID",
  "points": 200,
  "policy": "v1"
 }
}
```

> [!note]- 더 깊이: 지도, 장치, 내 포인트, 운영자 조회의 진짜 답
> ```text out=scripts/60-api lines=1-13
> ## 지도 보기
> GET /tenants/A/stations/S1
> → 200
> {
>  "station": "S1",
>  "bikes": [
>   "B17",
>   "B18"
>  ],
>  "version": 1,
>  "observedAt": "2026-03-31T14:00:00Z",
>  "note": "보인다고 빌린 것은 아니에요. 요청이 받아들여져야 내 것이에요"
> }
> ```
>
> ```text out=scripts/60-api lines=44-50
> ## 장치의 결과
> POST /device/results
> {"tenant": "A", "command": "C1", "outcome": "UNLOCKED"}
> → 200
> {
>  "status": "RIDING"
> }
> ```
>
> ```text out=scripts/60-api lines=120-141
> ## 내 포인트
> GET /tenants/A/me/rewards
> Authorization: Bearer lab-A-U1
> → 200
> {
>  "status": "OK",
>  "balance": 1200,
>  "items": [
>   {
>    "rental": "OPEN-U1",
>    "purpose": "OPENING",
>    "policy": "-",
>    "points": 1000
>   },
>   {
>    "rental": "R1",
>    "purpose": "RETURN",
>    "policy": "v1",
>    "points": 200
>   }
>  ]
> }
> ```
>
> ```text out=scripts/60-api lines=83-100
> ## 운영자가 보기: 밀린 지급
> GET /ops/tenants/A/cases
> Authorization: Bearer lab-A-ops
> → 200
> {
>  "pending": [
>   {
>    "event": "E1",
>    "rental": "R1",
>    "rider": "U1",
>    "ageSeconds": 0,
>    "attempts": 1,
>    "lastError": "보상이 답하지 않아요"
>   }
>  ],
>  "held": [],
>  "actions": []
> }
> ```

### 거절도 약속이에요 ^ct-refuse

거절은 모두 `application/problem+json`(RFC 9457) 모양이에요. `code`는 프로그램이 읽고 `detail`은 사람이 읽어요.

```text out=scripts/60-api lines=29-42
## 빌리기: 같은 요청 번호, 다른 자전거
POST /tenants/A/rentals
Authorization: Bearer lab-A-U1
Idempotency-Key: K1
{"bike": "B18"}
→ 409
{
 "detail": "같은 요청 번호로 다른 자전거를 골랐어요",
 "instance": "/tenants/A/rentals",
 "status": 409,
 "title": "Conflict",
 "code": "KEY_REUSED",
 "retry": "DO_NOT_RETRY"
}
```

| `code` | 번호 | 뜻 | `retry` |
|---|---|---|---|
| `LOGIN_NEEDED` | 401 | 로그인이 없어요 | `DO_NOT_RETRY` |
| `OTHER_REGION`, `OPERATORS_ONLY` | 403 | 지역이나 역할이 달라요 | `DO_NOT_RETRY` |
| `NO_RENTAL`, `NO_COMMAND` | 404 | 없거나, 있어도 볼 수 없어요 | `DO_NOT_RETRY` |
| `KEY_REUSED` | 409 | 같은 요청 번호로 다른 내용 | `DO_NOT_RETRY` |
| `REGION_STOPPED`, `BIKE_NOT_READY` | 409 | 지금은 빌릴 수 없어요 | `DO_NOT_RETRY` |
| `NOT_RIDING`, `RETURN_CONFLICT` | 409 | 이미 다른 상태예요 | `CHECK_STATUS` |
| `BAD_EVIDENCE` | 422 | 잠근 시각이 말이 안 돼요 | `DO_NOT_RETRY` |
| `TRY_LATER` | 503 | 저장소가 잠시 답하지 않아요 | `SAME_REQUEST_OK` |

| `retry` | 앱이 할 일 |
|---|---|
| `SAME_REQUEST_OK` | 같은 번호, 같은 내용으로 조금 뒤에 다시 |
| `CHECK_STATUS` | 다시 보내지 말고 지금 상태를 물어보기 |
| `DO_NOT_RETRY` | 내용을 바꾸거나 이용자에게 알리기 |

답이 아예 안 오면(시간 초과) 앱은 `SAME_REQUEST_OK`처럼 해요. 성공했을 수도 있으니 **번호를 바꾸면 안 돼요.**

## 반납 소식 ^ct-event

지난 일을 알리는 말이에요. "포인트를 줘라"가 아니라 "반납이 확정됐다"예요.

| 칸 | 1판 | 2판 | 뜻 |
|---|---|---|---|
| `schemaVersion` | `1` | `2` | **소식의 모양**. 정책 v1, v2와 달라요 |
| `epoch` | 있음 | 있음 | 지급하는 쪽을 넘긴 차례 번호. 셋째 판에만 있어요 |
| `eventId` | 있음 | 있음 | 이 소식의 번호. 다시 보내도 그대로예요 |
| `tenant`, `rentalId`, `rider`, `bike` | 있음 | 있음 | 누가 무엇을 돌려줬나 |
| `returnedAt` | 있음 | 있음 | 자물쇠가 잠긴 때. 밀리초까지, UTC |
| `station` | **없음** | 있음. 모르면 `null` | 돌려준 대여소 |
| 점수 | 없음 | 없음 | 얼마인지는 보상이 정해요 |

**2판의 진짜 파일** (`capstone/changes/2-station/contracts/return-v2.json`)

```json
{ "schemaVersion": 2, "epoch": 2, "eventId": "E1", "tenant": "A",
  "rentalId": "R1", "rider": "U1", "bike": "B17",
  "returnedAt": "2026-05-01T00:00:00Z", "station": "S1" }
```

보상의 답은 이래요.

| 답 | 뜻 | 전달기가 할 일 |
|---|---|---|
| 200 `POSTED` | 지금 줬어요 | 끝났다고 표시 |
| 200 `SEEN_EVENT` | 이 소식은 이미 봤어요 | 끝났다고 표시 |
| 200 `ALREADY_PAID` | 이 대여는 이미 줬어요(소식 번호는 달라도) | 끝났다고 표시 |
| 409 `CONFLICTING_FACT` | 같은 지급인데 내용이 달라요 | 조사함으로 |
| 422 `UNSUPPORTED_VERSION` | 모르는 판이에요 | 밀어 두고 다시. 보상을 올리면 풀려요 |
| 422 `NEEDS_V2` | 5월 반납인데 1판이라 대여소가 없어요 | 밀어 두고 다시. 대여 앱을 올리면 풀려요 |
| 423 `NOT_MY_TURN` | 지금 지급하는 쪽이 아니에요 | 차례를 다시 확인 |
| 답 없음 | 했는지 몰라요 | **같은 소식을 그대로** 다시 |

2판에서는 200 안에 업무의 판정도 있어요. `PAID`(지급), `NOT_ELIGIBLE`(대상 대여소가 아님), `NEEDS_STATION`(대여소를 몰라 사람이 찾아야 함)이에요. 셋은 할 일이 다르니 "0점" 하나로 뭉치지 않아요.

## 정상, 누락, 충돌의 예시 ^ct-examples

[[SA-8부_모듈과_서비스_사이의_계약#^sa-28|28장]]에서 만든 스키마(`_실습/contracts/schemas/`)에 예시를 넣은 결과예요.

```text out=scripts/28-contracts lines=5-12
[예시가 약속대로 갈리나]
  v1 정상                                         통과
  v1, 반납 시각이 빠짐                            거절
  v1, 마이크로초까지 적음                         거절
  v1, 원천이 빠짐                                 거절
  v2 정상                                         통과
  v2, 대여소를 확인 못 함(null)                   통과
  v2, 대여소 칸을 빠뜨림                          거절
```

스키마가 **못 보는 것**도 있어요.

```text out=scripts/28-contracts lines=24-27
[구조만 보는 검사가 못 보는 것]
  새 메시지(v2)를 옛 약속(v1)으로                 통과  칸 하나가 더 있음
  옛 메시지(v1)를 새 약속(v2)으로                 거절  대여소가 없음
  시각의 뜻이 바뀐 메시지를 v1으로                통과  90초 늦은 시각인데 통과
```

마지막 줄이 중요해요. 시각의 뜻이 "잠근 때"에서 "받은 때"로 바뀌어도 모양은 똑같아요. 뜻은 도구가 아니라 **예시와 시험**으로 지켜요.

## 판을 섞으면 무슨 일이 생기나 ^ct-pairs

두 쪽을 같은 순간에 바꿀 수는 없어요. 그래서 네 짝을 모두 돌렸어요. 5월부터 S1에 돌려줘야 포인트를 준다는 규칙이에요.

**번호를 그대로 두고 칸만 더했을 때**

```text out=java/FourPairs
보낸 쪽 → 받는 쪽     구조    4월, S2         5월, S1         5월, S2
업무가 원하는 답              300점           300점           0점
옛 → 옛               읽힘    300점           300점           300점 틀림
옛 → 새               읽힘    300점           보류            보류
새 → 옛               읽힘    300점           300점           300점 틀림
새 → 새               읽힘    300점           300점           0점
```

"새 → 옛"의 `300점 틀림`이 무서운 칸이에요. 오류가 안 나요.

**번호를 올리고 모르는 번호를 거절했을 때**

```text out=scripts/61-guess
옛 보상(대여소 조건을 몰라요)
  S2에 반납, 판 번호 1: 200 350점 지급
  S2에 반납, 판 번호 2: 422 UNSUPPORTED_VERSION
  S1에 반납, 판 번호 2: 422 UNSUPPORTED_VERSION
새 보상
  S2에 반납, 판 번호 1: 422 NEEDS_V2
  S2에 반납, 판 번호 2: 200 NOT_ELIGIBLE
  S1에 반납, 판 번호 2: 200 350점 지급
```

틀린 지급이 **거절**로 바뀌었어요. 소식은 사라지지 않고 보낼 일에 남아 있다가, 늦게 배포한 쪽이 올라오면 처리돼요.

```text out=scripts/61-accept lines=31-37
[V3]
11 구·신 계약 공존    통과
   옛 앱: 4월 PAID, 5월 PENDING → 앱을 올리니 NEEDS_STATION → PAID
   옛 보상: PENDING → 올리니 NOT_ELIGIBLE
15 지정 대여소        통과
   S1 PAID, S2 NOT_ELIGIBLE, 모름 NEEDS_STATION
   찾은 뒤 PAID, 1700점
```

## 어느 쪽을 먼저 배포하나 ^ct-order

| 바꾸는 것 | 먼저 | 그다음 | 뒤집으면 |
|---|---|---|---|
| 뜻이 같고 없어도 되는 칸 더하기 | 아무 쪽이나 | | 괜찮아요 |
| 받는 쪽이 꼭 읽어야 하는 칸 더하기 | 보내는 쪽이 채움 | 받는 쪽이 읽음 | 새 받는 쪽이 옛 소식을 보류해요 |
| **판 번호를 올림**(옛 받는 쪽이 거절) | 받는 쪽이 두 판을 읽음 | 보내는 쪽이 새 판을 보냄 | 거절되어 밀려요 |
| 칸 이름 바꾸기 | 보내는 쪽이 둘 다 보냄 | 받는 쪽이 새 칸을 읽음 → 옛 칸을 뺌 | 조용히 빈 값을 읽어요 |
| 칸 빼기 | 받는 쪽이 안 읽음 | 보내는 쪽이 안 보냄 | 조용히 빈 값을 읽어요 |

둘째 줄과 셋째 줄은 **차례가 반대**예요. 번호를 안 올리면 옛 받는 쪽이 지나쳐 버리니 보내는 쪽부터 갈 수 있고, 번호를 올리면 옛 받는 쪽이 거절하니 받는 쪽부터 가야 해요. 대여소 변경은 둘 다 해당해요. 그래서 돌멩이 서비스는 이렇게 해요.

```mermaid
flowchart LR
    A["보상이 1판과<br/>2판을 읽음"] --> B["대여가 2판을<br/>보냄"] --> C["5월 1일<br/>새 규칙 시작"] --> D["1판 소식이<br/>0건이면 정리"]
```

화살표는 **시간의 차례**예요. 앞의 둘은 새 규칙이 시작되기 **전에** 끝내요. 규칙이 시작되는 때는 배포한 날이 아니라 **반납 시각**으로 갈라요.

> [!warning] 앱 하나로 배포해도 옛 소식은 남아 있어요
> 둘째 판은 대여와 보상을 함께 배포하니 두 쪽이 엇갈릴 일이 없어요. 그래도 `outbox`에는 **배포 전에 저장한 소식**이 있어요. 새 코드가 옛 소식을 읽는 시험은 꼭 필요해요. 인수 시험 11번이 이것을 봐요.

## 바뀐 기록 ^ct-log

| 날 | 바뀐 것 | HTTP | 소식 | 정책 | 데이터 |
|---|---|---|---|---|---|
| 첫 출시 | 반납 포인트 200점 | 1판 | 1판 | v1 | 처음 만듦 |
| 4월 1일 | 200점 → 300점 | 그대로 | 그대로 | **v2 추가** | 그대로 |
| 4월 1일(다른 실험) | 300점 대신 350점 | 그대로 | 그대로 | v2의 값 | 그대로. 옛 줄도 그대로 |
| 5월 1일 | S1에 돌려줘야 지급 | `station` 칸과 상태 추가 | **2판** | **v3 추가** | 대여와 소식에 `station` 칸. 빈칸은 "모름" |
| 따로 만든 실험 | 두 지역의 포인트를 합쳐 쓰기 | 새 주소 | 그대로 | 그대로 | 묶음, 쓰기, 정산 표 |

단가를 바꿀 때 계약이 **안 바뀐 것**이 이 책의 첫 질문에 대한 답이에요. 소식에 점수를 넣지 않았기 때문이에요. 규칙에 필요한 **사실**이 달라진 5월에는 계약까지 바뀌었어요. 그 비용은 [[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-61|61장]]에서 파일과 줄로 셌어요.

## 계약을 바꾸기 전에 ^ct-check

- [ ] 옛 받는 쪽이 새 소식을 읽고 **맞는 답**을 내나요? 오류가 안 나는 것으로는 부족해요.
- [ ] 새 받는 쪽이 저장소에 남은 옛 소식을 읽나요?
- [ ] 모르는 사실을 지금의 값으로 지어내고 있지 않나요?
- [ ] 옛 판을 언제 버리나요? 그날까지 남은 소식을 누가 세나요?
- [ ] 되돌리면 이미 보낸 새 소식은 누가 읽나요?
