---
id: "06-19"
title: "REST API 설계 실전과 HATEOAS"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 06-19. REST API 설계 실전과 HATEOAS

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 좋은 REST API는 어떻게 생겼을까?
>
> 이 장을 마치면,
> - 자원·URI·메서드를 정하고, 취소 같은 '동작'의 주소를 근거를 들어 **고를 수 있어요**
> - 생성·접수·충돌·전제 조건 실패에 맞는 상태 코드를 **고를 수 있어요**
> - PATCH + JSON Merge Patch와 `ETag`·`If-Match`로 갱신 손실 없는 부분 수정을 **만들 수 있어요**
> - `Idempotency-Key`로 결제 중복을 막고, 오래 걸리는 작업을 202 + 상태 조회로 **설계할 수 있어요**
> - 오프셋·커서 페이징과 필터·정렬 파라미터를 정하고, HATEOAS를 쓸지 **판단할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[REST]], [[01-09_HTTP_핵심|01-09 HTTP 핵심]], [[06-08_응답_만들기와_ProblemDetail|06-08 응답 만들기]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 좋은 REST API는 주소로 **무엇을**, 메서드로 **어떻게를**, 상태 코드로 **결과를**, `ProblemDetail`로 **실패 이유를** 말해요. 재시도·동시 수정·긴 작업은 `Idempotency-Key`·`If-Match`·`202 + Location` 같은 **헤더 계약**으로 채우고, 스프링은 `ResponseEntity`·조건부 요청 처리·`consumes`로 받쳐 줘요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **REST API 설계 실전** — 앞 장에서 WebSocket·STOMP로 실시간 양방향 통신을 봤어요. 이 장에서는 06부의 매핑·변환·검증·예외·버저닝을 모아 **Spring Café 주문 API 하나를 처음부터 설계**해요. 다음 장에서는 이 계약을 코드와 어긋나지 않게 남기는 **API 문서화**를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

REST의 기본(자원, 메서드, 안전·멱등)은 시리즈 밖 노트 [[REST]]에 있어요. 여기서는 새 말만 모았어요.

| 용어 | 쉬운 뜻 |
|---|---|
| **행위 자원(controller resource)** | 명사로 표현하기 어려운 동작을 하위 경로 하나로 둔 것. 예: `POST /orders/101/cancel` |
| **ETag(entity tag)** | 응답 표현의 **판본 표시**. 내용이 바뀌면 값도 바뀌어요 |
| **조건부 요청(conditional request)** | "이 판본일 때만 처리해 줘"를 헤더로 붙인 요청. 읽기는 `If-None-Match`, 쓰기는 `If-Match` |
| **갱신 손실(lost update)** | 두 사람이 같은 판본을 고쳐 저장해서 먼저 저장한 수정이 **조용히 덮이는** 일 |
| **JSON Merge Patch** | 바꿀 필드만 보내고 `null`은 '지우기'로 읽는 PATCH 본문 형식(RFC 7396, `application/merge-patch+json`) |
| **멱등 키(Idempotency-Key)** | 클라이언트가 요청마다 붙이는 고유 값. 같은 키의 재시도는 **한 번만 처리**해요 |
| **커서 페이징** | "n번째부터"(오프셋)가 아니라 "이 항목 다음부터" 자르기 |
| **HATEOAS · HAL** | 응답에 "다음에 할 수 있는 일"의 링크를 담는 REST 제약 · 그 링크를 `_links`로 담는 JSON 형식 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 첫 주문 API는 기능마다 주소를 하나씩 만들었어요.

```text
POST /createOrder          → 200 {"result":"OK","orderNo":101}
GET  /cancelOrder?no=101   ← 조회 메서드로 취소
POST /pay                  ← 타임아웃이면 앱이 다시 보냄
GET  /orderList?page=3
POST /recalcSettlement     ← 30초 동안 응답 없음
```

석 달 동안 이런 일이 생겼어요.

1. 메신저의 **링크 미리보기**가 `GET /cancelOrder?no=101`을 열어 주문이 취소됐어요. `GET`은 누구나 미리 불러도 되는 안전한 메서드니까요.
2. 점원과 손님이 **동시에** 고치자 나중에 저장한 쪽이 앞의 수정을 덮었어요(갱신 손실).
3. 결제 응답이 늦자 앱이 다시 보내서 **이중 결제**가 났어요.
4. 3페이지를 보는 사이 새 주문이 들어와 같은 주문이 4페이지에 또 나왔어요.
5. 정산 재계산은 게이트웨이 타임아웃(30초)에 걸려 성공 여부조차 몰랐어요.

**해결 아이디어**: HTTP가 이미 가진 장치(메서드 의미, 상태 코드, `Location`, 조건부 요청 헤더)를 **계약**으로 쓰고, 표준이 아직 없는 곳(멱등 키, 커서)은 팀 규약으로 정해 문서에 싣자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카운터의 **주문 접수 직원**(`DispatcherServlet`) 옆에 **창구 운영 규칙집**이 붙어 있어요. 손님은 물건(주문서)을 가리키고(URI), 정해진 말로 부탁해요(메서드).
>
> 주문서 귀퉁이에는 **판본 도장**(ETag)이 찍혀요. 고칠 때는 "3판을 보고 고쳐요"라고 말해야 하고(`If-Match`), 그 사이 4판이 됐으면 "다시 확인하세요"(412)를 들어요. 결제 요청서에는 손님이 정한 **일련번호**(`Idempotency-Key`)를 적어요. 같은 번호로 다시 오면 카드를 다시 긁지 않고 그때 영수증 사본을 건네요. 오래 걸리는 일에는 **대기 번호표**를 주고 전광판(상태 조회 주소)을 보라고 해요(202). 긴 주문 목록은 "3쪽"이 아니라 **책갈피**(커서)로 넘겨요.
>
> **비유와 실제가 다른 점**: 스프링은 `GET`의 304만 자동이고 **쓰기의 `If-Match`는 개발자가 검사**해요(오해 1). 일련번호 장부는 보관 기간이 지나면 지워져 같은 번호도 새 요청이 돼요. HTTP 클라이언트는 전광판을 **물어봐야**(폴링) 알고, 밀어 주려면 SSE·WebSocket([[06-15_비동기_요청_처리|06-15]], [[06-18_WebSocket과_STOMP|06-18]])을 써요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 자원과 URI — 주문 API 한 장

설계는 **명사 찾기 → 컬렉션·단일 자원 → 소유 관계 → 동작** 순서로 해요. 이 장이 만들 주문 API예요.

| 메서드 · 경로 | 하는 일 | 성공 | 대표 실패 |
|---|---|---|---|
| `POST /orders` | 주문 생성 | 201 + `Location` + `ETag` | 400 |
| `GET /orders?status=&cursor=&size=` | 목록(필터·커서) | 200 | 400 |
| `GET /orders/{id}` | 조회 | 200 + `ETag` / 304 | 404 |
| `PATCH /orders/{id}` | 메모·옵션 수정 | 200 + 새 `ETag` | 412 · 415 · 428 |
| `POST /orders/{id}/cancel` | 취소 | 204 | 409 |
| `POST /orders/{id}/payments` | 결제 | 201 | 400 · 409 · 422 |
| `POST /settlement-jobs` · `GET …/{id}` | 정산 재계산 시작 · 진행 조회 | 202 · 200 | 404 |

복수형 컬렉션·경로 계층·동사 피하기는 [[REST]] 5절 그대로예요. 계층은 **소유 관계 한 단계까지**만 둬요. 결제는 `/orders/101/payments`로 만들지만 만든 뒤에는 `/payments/7`로 가리켜요. 남는 쟁점은 **동작**이에요.

| 방식 | 예 | 장점 | 단점 |
|---|---|---|---|
| 상태 필드 수정 | `PATCH /orders/101 {"status":"CANCELED"}` | 주소에 동사가 없어요 | 환불·재고 복구 규칙이 '필드 수정' 뒤에 숨어요 |
| **행위 자원** | `POST /orders/101/cancel` | 의도가 드러나 권한·감사를 걸기 쉬워요 | 주소에 동사가 들어가요 |
| 동작을 명사로 | `POST /orders/101/cancellations` | 취소 기록을 `GET`할 수 있어요 | 자원이 하나 늘어요 |

이 장은 **상태 전이는 행위 자원, 단순 속성은 PATCH**로 나눠요(5.2 ⑤).

### 4.2 메서드 의미 — "다시 보내도 되나?"

안전·멱등의 정의는 [[REST]] 3-2에 있어요. 설계자의 질문은 **"응답을 못 받은 클라이언트가 같은 요청을 다시 보내도 되나?"**예요.

| 메서드 | 멱등 | 다시 보내면 | 이 장의 장치 |
|---|:-:|---|---|
| `GET` | ✓ | 안전해요 | `If-None-Match` → 304 |
| `PUT` | ✓ | 같은 결과지만 **남의 수정을 덮을 수** 있어요 | `If-Match` |
| `PATCH` | 정의상 ✗ | 형식에 따라 달라요. Merge Patch는 같은 결과 | `If-Match` |
| `DELETE` | ✓ | 같은 결과. 두 번째 응답은 404여도 돼요 | — |
| `POST` | ✗ | **두 번 처리될 수** 있어요 | `Idempotency-Key` |

멱등은 응답이 아니라 **서버에 주는 효과**가 같다는 뜻이에요(RFC 9110 9.2.2). 그래서 `POST` 취소도 재취소를 "같은 결과 → 204"로 설계하면 멱등해요(5.3).

### 4.3 상태 코드 선택표

전반은 [[06-08_응답_만들기와_ProblemDetail|06-08]]에서 봤어요. 주문 API에 필요한 것만 "상황 → 코드 → 함께 줄 것"으로 모았어요.

| 상황 | 코드 | 함께 줄 것 |
|---|---|---|
| 조회·수정 성공 | 200 | 표현 + `ETag` |
| 생성 | 201 | `Location`, 표현, `ETag` |
| 접수만, 처리는 나중 | 202 | 상태 조회 `Location`, `Retry-After` |
| 성공, 돌려줄 본문 없음 | 204 | — |
| 가진 표현이 아직 최신 | 304 | `ETag` (본문 없음) |
| 형식 오류 · 필수 헤더 없음 | 400 | `ProblemDetail` |
| 현재 상태와 충돌(결제된 주문 취소, 같은 키 처리 중) | 409 | `ProblemDetail` + 현재 상태 |
| `If-Match`가 현재 판본과 다름 | 412 | `ProblemDetail` |
| 본문 미디어 타입이 다름 | 415 | `Accept`·`Accept-Patch` (스프링이 붙여요) |
| 같은 멱등 키에 다른 본문 | 422 | `ProblemDetail` |
| `If-Match`가 꼭 필요한데 없음 | 428 | `ProblemDetail` |

검증 실패의 400·422 선택은 [[06-09_요청_검증|06-09]], 실패 본문과 전역 처리기는 06-08·[[06-10_예외_처리_전략|06-10]]의 규칙을 따라요.

### 4.4 ETag 두 가지 쓰임 — 304와 412

1. **읽기** — 가진 ETag를 `If-None-Match`로 보내면, 같을 때 본문 없이 **304**가 와요. 약한 비교라 `W/"1"`과 `"1"`을 같게 봐요.
2. **쓰기** — `If-Match`에 마지막으로 본 ETag를 보내면 서버는 **강한 비교**로 맞을 때만 처리해요. 손님 앱이 `"1"`을 보고 샷을 추가해 `"2"`가 된 뒤, 같은 `"1"`을 본 점원 앱의 메모 수정은 **412**예요. 점원 앱은 다시 조회해 고쳐요. 헤더가 없으면 428(RFC 6585)이에요.
3. **출처** — 엔티티 버전(`@Version`)으로 만들면 싸고 쓰기 검사에도 써요. 본문 해시(`ShallowEtagHeaderFilter`)는 `GET` 대역폭만 아껴요(5.6).

### 4.5 멱등 키 — 결제를 한 번만

IETF 초안 *The Idempotency-Key HTTP Header Field*(draft-08, 아직 RFC 아님)의 규칙이에요.

```mermaid
flowchart LR
    R["POST + Idempotency-Key"] --> K{"키?"}
    K -->|"없음"| E400["400"]
    K -->|"처음"| P["선점 → 처리 → 응답 저장"]
    K -->|"본 적 있음"| F{"본문 지문"}
    F -->|"다름"| E422["422"]
    F -->|"같음 · 처리 중"| E409["409"]
    F -->|"같음 · 완료"| RE["저장한 응답 재전송"]
```

- 값은 구조화 헤더의 **문자열**이라 따옴표로 감싸요: `Idempotency-Key: "8e03978e-40d5-43e8-bc93-6894a57f9324"`. 초안은 UUID 같은 무작위 값을 권해요.
- 서버는 본문의 **지문(fingerprint)**(해시)을 키와 함께 저장하고, 키의 **만료 정책**(예: 24시간)을 문서로 공개해요.

### 4.6 목록 — 페이징·필터·정렬

| | 오프셋 `?page=3&size=20` | 커서 `?cursor=aWQ6MTA0&size=20` |
|---|---|---|
| 쿼리 | `LIMIT 20 OFFSET 60` — 앞의 60행을 읽고 버려요 | `WHERE id < 104 ORDER BY id DESC LIMIT 21` |
| 깊은 페이지 | 뒤로 갈수록 느려요 | 일정해요 |
| 중간에 행이 추가·삭제되면 | 중복·누락(2장 ④) | 책갈피 다음부터라 안정적 |
| 페이지 번호 이동 · 전체 개수 | 돼요 | 안 돼요 |
| 맞는 화면 | 관리자 표 | 무한 스크롤, 동기화 API |

- **커서는 불투명하게** — 정렬 키(+ 동점을 가를 ID)를 Base64URL로 감싸 클라이언트가 고치지 못하게 해요.
- **필터는 쿼리 파라미터로** — `?status=PAID&orderedFrom=2026-11-01`. URL이 너무 길면 `POST /orders/search`, 7.1부터는 `QUERY`도 후보예요(9장).
- **정렬은 허용 목록으로** — `sort=createdAt,desc`(Spring Data 형식)를 따르되 받을 키를 정해요(함정 4).

`Pageable`·키셋 스크롤(`Window`·`ScrollPosition`) 구현은 [[10-03_페이징과_정렬|10-03]], 목록 JSON 모양은 06-08 5.4에서 다뤄요.

### 4.7 대량·비동기 작업과 HATEOAS

**오래 걸리는 작업**은 202로 접수하고 상태 조회 주소를 `Location`에 줘요. 서버 스레드만 놓아주는 `DeferredResult`([[06-15_비동기_요청_처리|06-15]])와 달리 **연결 자체를 끝내는** 설계예요. **대량 작업**(주문 300건 일괄 취소)은 전부 성공 아니면 전부 실패, 항목별 결과를 담은 200, 202 작업 중 하나로 정해요. WebDAV의 207 Multi-Status는 일반 클라이언트가 잘 몰라 피해요.

**HATEOAS**는 응답에 다음 행동의 링크를 담아요. 취소할 수 있는 주문에만 `cancel` 링크를 주면 앱은 "링크가 있으면 버튼"만 알면 돼요. 하지만 OpenAPI로 생성한 클라이언트는 링크를 거의 읽지 않아서, 기본은 **상태 필드 + 문서**로 하고 상태별 행동이 자주 바뀌는 공개 API에서 Spring HATEOAS를 써요(5.6, HAL 자동 노출은 [[10-16_Spring_Data_REST|10-16]]).

---

## 5. 🟡 코드로 보기

> Boot 4.1.1(JDK 21) 앱을 `curl -i`로 두드린 **실제 응답**이에요(일부는 `…`). `package`·`import` 생략, `spring.mvc.problemdetails.enabled=true`, 실패는 `type`을 넣은 `ErrorResponseException`을 만드는 도우미 `Problems.of(status, type, detail)`(06-08 방식, 생략)로 던져요.

### 5.1 최소 예제 — 생성(201)과 조건부 조회(304)

```java
@RestController
@RequestMapping("/orders")
class OrderController {
    // record Order(id, menu, quantity, memo, options, status, version), orders 맵, load(id) (생략)

    @PostMapping
    ResponseEntity<Order> create(@RequestBody OrderCreateRequest req) {
        Order order = new Order(orderSeq.incrementAndGet(), req.menu(), req.quantity(), req.memo(),
                req.options(), OrderStatus.ORDERED, 1);
        orders.put(order.id(), order);
        URI location = /* ServletUriComponentsBuilder로 …/orders/{id} (06-08 5.1) */;
        return ResponseEntity.created(location).eTag(etag(order)).body(order);   // ①
    }

    @GetMapping("/{id}")
    ResponseEntity<Order> find(@PathVariable long id) {
        Order order = load(id);
        return ResponseEntity.ok().eTag(etag(order)).body(order);                 // ②
    }

    private static String etag(Order order) { return "\"" + order.version() + "\""; }  // ③
}
```

```text
POST /orders {"menu":"아메리카노","quantity":1,"memo":"뜨겁게","options":{"shots":1,"syrup":"바닐라"}}
  → 201  Location: http://localhost:41397/orders/101   ETag: "1"   {"id":101,…,"version":1}
GET /orders/101                      → 200  ETag: "1"  {…}
GET /orders/101  If-None-Match: "1"  → 304  ETag: "1"  (본문 없음)
```

① 생성 응답에 `ETag`까지 주면 다시 조회하지 않고 바로 `If-Match`로 고칠 수 있어요.
② ETag만 넣었는데 304가 나왔어요. 스프링이 `GET`·`HEAD`의 200 응답에서 비교해 줘요(🔬 1).
③ 판본 = 버전 번호예요. JPA라면 `@Version` 값이에요.

### 5.2 부분 수정 — Merge Patch + `If-Match`

```java
@PatchMapping(path = "/{id}", consumes = "application/merge-patch+json")         // ①
ResponseEntity<Order> patch(@PathVariable long id,
                            @RequestHeader(name = "If-Match", required = false) String ifMatch,
                            @RequestBody JsonNode patch) {                       // ②
    Order current = load(id);
    if (ifMatch == null) throw Problems.of(PRECONDITION_REQUIRED, "if-match-required", "…");  // ③
    ETag currentTag = ETag.create(etag(current));
    if (ETag.parse(ifMatch).stream().noneMatch(t -> t.isWildcard() || t.compare(currentTag, true))) {  // ④
        throw Problems.of(PRECONDITION_FAILED, "stale-order", "주문이 그 사이 바뀌었어요. …");
    }
    // ⑤ memo·options 밖의 필드(status·version·id)가 있으면 400 read-only-field (생략)
    Order merged = jsonMapper.treeToValue(MergePatch.apply(jsonMapper.valueToTree(current), patch), Order.class);
    Order saved = current.withPatch(merged.memo(), merged.options());            // ⑥ version + 1
    orders.put(id, saved);
    return ResponseEntity.ok().eTag(etag(saved)).body(saved);
}

// MergePatch.apply — RFC 7396의 의사 코드를 그대로 옮겼어요
static JsonNode apply(JsonNode target, JsonNode patch) {
    if (!patch.isObject()) return patch;                                         // ⑦ 객체가 아니면 통째로
    ObjectNode result = target.isObject() ? ((ObjectNode) target).deepCopy()
                                          : JsonNodeFactory.instance.objectNode();
    for (Map.Entry<String, JsonNode> e : patch.properties()) {
        if (e.getValue().isNull()) result.remove(e.getKey());                    // ⑧ null = 지우기
        else result.set(e.getKey(), apply(result.path(e.getKey()), e.getValue()));
    }
    return result;
}
```

```text
PATCH /orders/101 (If-Match 없음)                  → 428 "type":"…/problems/if-match-required"
PATCH  If-Match: "1"  {"memo":null,"options":{"shots":2,"syrup":null}}
  → 200 ETag: "2"  {"id":101,…,"memo":null,"options":{"shots":2,"syrup":null},…,"version":2}
PATCH  If-Match: "1"  {"memo":"늦은 수정"}           → 412 "detail":"주문이 그 사이 바뀌었어요. …"
PATCH  Content-Type: application/json              → 415 Accept-Patch: application/merge-patch+json
PATCH  If-Match: "2"  {"status":"PAID"}            → 400 "…/problems/read-only-field"
OPTIONS /orders/101 → 200 Allow: GET,HEAD,PATCH,OPTIONS  Accept-Patch: application/merge-patch+json
```

① 일반 JSON에는 415와 **`Accept-Patch`**가 가고, `OPTIONS`에도 같은 값이 나와요(🔬 3).
② 스프링엔 Merge Patch 전용 지원이 없어요. Jackson 컨버터가 `application/*+json`을 읽으니 `JsonNode`로 받아 직접 적용해요.
③④ 없으면 428, 있으면 `ETag`(6.2+)로 파싱해 강한 비교를 해요. `*`는 "자원이 있기만 하면"이에요.
⑤ 상태 전이는 5.3의 행위 자원이 맡아요.
⑥ 이 맵은 비교와 저장 사이가 원자적이지 않아요. 실제로는 `UPDATE … WHERE version = ?`(`@Version`, [[09-15_락과_동시성|09-15]])가 마지막 방어선이에요.
⑦⑧ `memo`·`syrup`이 지워지고 `shots`만 바뀌었어요. `null`은 레코드가 모든 필드를 내보내서 보일 뿐이에요.

### 5.3 행위 자원과 결제 — 204 · 409 · `Idempotency-Key`

```java
@PostMapping("/{id}/cancel")
ResponseEntity<Void> cancel(@PathVariable long id) {
    Order order = load(id);
    switch (order.status()) {
        case ORDERED -> orders.put(id, order.with(OrderStatus.CANCELED));
        case CANCELED -> { }                                  // ① 이미 취소 → 같은 결과
        case PAID -> throw conflict(order);                   // ② 409 + 확장 속성 currentStatus (생략)
    }
    return ResponseEntity.noContent().build();
}

@PostMapping("/{id}/payments")
ResponseEntity<Payment> pay(@PathVariable long id, @RequestBody PaymentRequest req,
                            @RequestHeader(name = "Idempotency-Key", required = false) String key) {
    if (key == null) throw Problems.of(BAD_REQUEST, "idempotency-key-required", "…");
    return idempotency.execute(id + ":" + key, req, () -> {  // ③ 키 범위 = 주문 + 키
        /* 1.5초 PG 승인 흉내 → "PG 승인 호출" 출력 → 주문 PAID → 201 + Location (생략) */ });
}

@Component
class IdempotencyStore {
    private record Entry(String fingerprint, ResponseEntity<?> response) {}     // response == null → 처리 중
    private final ConcurrentMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final JsonMapper jsonMapper;                                         // 생성자 주입 (생략)

    <T> ResponseEntity<T> execute(String key, Object request, Supplier<ResponseEntity<T>> action) {
        String fingerprint = DigestUtils.md5DigestAsHex(jsonMapper.writeValueAsBytes(request));  // ④
        Entry previous = entries.putIfAbsent(key, new Entry(fingerprint, null));           // ⑤
        if (previous != null) {
            if (!previous.fingerprint().equals(fingerprint))
                throw Problems.of(UNPROCESSABLE_CONTENT, "idempotency-key-reused", "…");
            if (previous.response() == null)
                throw Problems.of(CONFLICT, "idempotency-in-progress", "…");
            @SuppressWarnings("unchecked") ResponseEntity<T> saved = (ResponseEntity<T>) previous.response();
            return ResponseEntity.status(saved.getStatusCode()).headers(saved.getHeaders())
                    .header("Idempotent-Replayed", "true").body(saved.getBody());           // ⑥
        }
        try {
            ResponseEntity<T> response = action.get();
            entries.put(key, new Entry(fingerprint, response));
            return response;
        } catch (RuntimeException ex) {
            entries.remove(key);                                                             // ⑦
            throw ex;
        }
    }
}
```

```text
POST /orders/101/cancel → 204, 다시 → 204   GET /orders/101 → ETag: "3" {…,"status":"CANCELED",…}
POST /orders/102/payments  Idempotency-Key: "5f1c2b9e-pay-0001"  {"amount":4500,…}
  → 201 Location: …/payments/1  {"id":1,"orderId":102,…}
같은 요청 다시          → 201 Location: …/payments/1  Idempotent-Replayed: true  {"id":1,…}
같은 키 + amount 9000   → 422 "type":"…/problems/idempotency-key-reused"
키 없이                  → 400 "type":"…/problems/idempotency-key-required"
POST /orders/102/cancel → 409 {"detail":"결제된 주문은 취소 대신 환불을 요청하세요.",…,"currentStatus":"PAID"}
주문 103에 같은 키로 0.3초 간격 두 번 → 나중 것 409 "…/idempotency-in-progress", 먼저 것 201 {"id":2,…}
로그: PG 승인 호출: payment 1 / PG 승인 호출: payment 2    ← 결제 요청 5번에 승인은 2번
```

① 재취소가 오류가 아니라서 응답을 놓친 앱이 안심하고 다시 보내요. ② 분기할 값은 확장 속성에(06-08).
③ 다른 주문의 같은 키와 섞이지 않게 해요. 실무에서는 회원 ID까지 넣어요. ④ 지문은 요청 JSON의 MD5라 금액만 바꾼 요청이 422로 걸렸어요.
⑤ `putIfAbsent`가 '확인과 선점'을 한 번에 해서, 처리 중에 온 두 번째 요청이 409를 받았어요.
⑥ 저장한 응답을 그대로 돌려줘요. `Idempotent-Replayed`는 표준이 아닌 관례예요. ⑦ 실패는 저장하지 않아 같은 키로 재시도할 수 있어요(정책, 함정 2).

### 5.4 목록 — 커서 페이징과 필터

```java
@GetMapping
CursorPage<Order> list(@RequestParam(required = false) OrderStatus status,      // ① 필터
                       @RequestParam(required = false) String cursor,
                       @RequestParam(defaultValue = "20") int size) {
    int limit = Math.clamp(size, 1, 50);                                        // ② 상한
    long after = (cursor == null) ? Long.MAX_VALUE : decode(cursor);            // Base64URL "id:104" → 104
    List<Order> rows = orders.values().stream()
            .filter(o -> status == null || o.status() == status)
            .filter(o -> o.id() < after)                                         // ③ WHERE id < :after
            .sorted(Comparator.comparingLong(Order::id).reversed())
            .limit(limit + 1)                                                    // ④ 하나 더
            .toList();
    boolean hasNext = rows.size() > limit;
    List<Order> content = hasNext ? rows.subList(0, limit) : rows;
    return new CursorPage<>(content, hasNext ? encode(content.getLast().id()) : null);
}
```

```text
GET /orders?size=2                 → {"content":[{"id":105,…},{"id":104,…}],"nextCursor":"aWQ6MTA0"}
GET /orders?size=2&cursor=aWQ6MTA0 → {"content":[{"id":103,…},{"id":102,…}],"nextCursor":"aWQ6MTAy"}
GET /orders?size=2&cursor=aWQ6MTAy → {"content":[{"id":101,…}],"nextCursor":null}
GET /orders?status=PAID            → {"content":[{"id":103,…},{"id":102,…}],"nextCursor":null}
GET /orders?status=paid            → 400 {"detail":"Failed to convert 'status' with value: 'paid'",…}
```

① 열거형은 스프링이 변환하고, 틀린 값(대소문자 포함)은 400이 됐어요. ② `size=100000`도 50개로 잘려요(함정 3).
③④ DB라면 `WHERE id < ? ORDER BY id DESC LIMIT 21`이에요. 하나 더 읽어 count 없이 다음 페이지 여부를 알아요.

### 5.5 오래 걸리는 작업 — 202 + 상태 조회

```java
@PostMapping("/settlement-jobs")
ResponseEntity<SettlementJob> start(@RequestBody SettlementRequest req) {
    SettlementJob job = /* RUNNING으로 저장, 2초 뒤 DONE + 결과 주소로 바꾸는 CompletableFuture (생략) */;
    URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(job.id()).toUri();
    return ResponseEntity.accepted().location(location)
            .header(HttpHeaders.RETRY_AFTER, "2").body(job);   // "이만큼 뒤에 다시 물어봐"
}
```

```text
POST /settlement-jobs {"date":"2026-11-10"} → 202  Location: …/settlement-jobs/1  Retry-After: 2
                                              {"id":1,"date":"2026-11-10","status":"RUNNING","result":null}
GET /settlement-jobs/1             → {…,"status":"RUNNING","result":null}
(2.5초 뒤) GET /settlement-jobs/1  → {…,"status":"DONE","result":"/settlements/2026-11-10"}
```

응답은 바로 나가고 계산은 뒤에서 돌아요. 실무에서는 작업 상태를 DB에 두고 큐나 배치([[18-01_배치_처리와_Spring_Batch|18-01]])가 처리해요. 완료되면 결과 주소를 줘요.

### 5.6 `ShallowEtagHeaderFilter`와 HATEOAS 맛보기

`ShallowEtagHeaderFilter`는 Boot가 자동 등록하지 않아 `FilterRegistrationBean`으로 `/menus`에 걸었고, HATEOAS는 `spring-boot-starter-hateoas`를 더했어요.

```java
@GetMapping("/hal/orders/{id}")   // public 클래스 OrderHalController, order 조회는 생략(ORDERED)
public EntityModel<Order> find(@PathVariable long id) {
    EntityModel<Order> model = EntityModel.of(order, linkTo(methodOn(OrderHalController.class).find(id)).withSelfRel());
    if (order.status() == OrderStatus.ORDERED) {              // 취소할 수 있을 때만 링크
        model.add(linkTo(OrderHalController.class).slash(id).slash("cancel").withRel("cancel"));
    }
    return model;
}
```

```text
GET /menus                                 → 200 ETag: "04e8ce690912bfa6f5653f5211a68077f"
GET /menus  If-None-Match: "04e8ce…8077f"  → 304
로그: 메뉴판 조립 1회째 … 메뉴판 조립 4회째  ← 304일 때도 컨트롤러는 매번 실행
GET /hal/orders/7 → 200 Content-Type: application/hal+json
  {"_links":{"self":{"href":"http://localhost:45085/hal/orders/7"},"cancel":{"href":"…/hal/orders/7/cancel"}},"id":7,…}
```

필터는 본문을 버퍼에 모아 MD5로 ETag를 만들어서, **대역폭은 아끼지만 서버 계산은 그대로**예요. HAL은 `Accept: */*`에도 `application/hal+json`이었어요(Boot `spring.hateoas.use-hal-as-default-json-media-type`, 기본 `true`).

> [!example] 🧪 직접 해보기
> 1. 5.2에서 `If-Match: W/"1"`로 PATCH해 보세요. `If-None-Match: W/"1"`은 304인데 왜 이건 412일까요?(문제 1)
> 2. 5.3의 `putIfAbsent`를 `containsKey` → `put`으로 쪼개고 같은 키로 0.3초 간격 두 번 보내 보세요(문제 2).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "응답에 ETag만 넣으면 스프링이 `If-Match`도 검사해 준다"
> **왜 그렇게 생각하기 쉬울까?** 5.1에서 ETag만 넣었는데 304가 저절로 나왔으니까요.
> ✅ **사실**: 자동 검사는 `HttpEntityMethodProcessor`가 **`GET`·`HEAD`이고 200일 때만** 해요. PATCH·PUT은 5.2처럼 직접 비교하거나 `WebRequest#checkNotModified(etag)`를 불러요. 후자는 실행해 보니 불일치면 **본문 없는 412**, `If-Match`가 **없으면 그냥 통과**였어요. 428과 `ProblemDetail`이 필요하면 5.2처럼 써요.

> [!failure] ❌ 오해 2: "멱등하려면 두 번째 응답도 첫 번째와 같아야 한다"
> **왜 그렇게 생각하기 쉬울까?** '같은 요청 → 같은 결과'를 응답으로 떠올리기 쉬워서요.
> ✅ **사실**: RFC 9110의 멱등은 서버에 주는 **의도된 효과**가 한 번과 같다는 뜻이라, 두 번째 `DELETE`가 404여도 멱등이에요. 멱등 키가 저장한 응답을 다시 주는 건 편의를 위한 **추가 약속**이에요.

> [!failure] ❌ 오해 3: "PATCH 본문은 바꿀 필드만 담은 JSON이면 된다"
> **왜 그렇게 생각하기 쉬울까?** `@RequestBody OrderUpdate`로 받아 `null`이 아닌 필드만 복사하는 코드가 흔해서요.
> ✅ **사실**: RFC 5789의 PATCH 본문은 **변경 지시서**이고 형식은 미디어 타입이 정해요. DTO로 받으면 '안 보냄'과 '`null`'이 같아져 메모를 **지울 방법이 없어요**. Merge Patch는 `null` = 지우기라 "값을 `null`로 설정"은 못 하고, 배열 중간 삽입 같은 변경은 연산 목록인 JSON Patch(RFC 6902, `application/json-patch+json`)로 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 본문 해시 ETag로 동시 수정을 막으려 한다
> **증상**: `ShallowEtagHeaderFilter`를 켜고 앱이 `If-Match`를 보내게 했는데 412가 한 번도 안 나요.
> **원인**: 이 필터는 **`GET` 응답에만** ETag를 붙이고 `If-None-Match`만 봐요(레퍼런스도 `If-Match`는 범위 밖이라고 적어요).
> **해결**: 쓰기용 ETag는 버전으로 만들어 **컨트롤러에서** 비교해요. 언어·API 버전에 따라 표현이 달라지면 `Vary`도 둬요.

> [!warning] ⚠️ 함정 2: 멱등 키 저장소를 서버 메모리에 둔다
> **증상**: 재시도가 다른 서버로 가서 이중 결제가 났어요. 재배포 직후에도 같은 일이 생겨요.
> **원인**: 5.3의 `ConcurrentHashMap`은 그 JVM 안에서만 유효해요.
> **해결**: Redis `SET NX` + 만료나 DB 유일 제약으로 **공유 저장소**에서 선점하고, 키 범위·보관 기간·5xx 저장 여부를 문서로 정해요([[19-08_API_신뢰성_설계|19-08]]).

> [!warning] ⚠️ 함정 3: 페이지 크기 상한이 없다
> **증상**: `?size=1000000` 한 번에 DB와 서버 메모리가 치솟았어요.
> **원인**: 클라이언트 값이 그대로 `LIMIT`이 됐어요.
> **해결**: 5.4처럼 상한을 둬요. Spring Data `Pageable` 바인딩의 상한은 `spring.data.web.pageable.max-page-size`(기본 2000)라 화면에 맞춰 낮춰요.

> [!warning] ⚠️ 함정 4: 정렬 키를 엔티티 필드 이름 그대로 받는다
> **증상**: 인덱스 없는 컬럼 정렬로 목록이 느려졌고, 필드 이름을 바꾸자 앱이 깨졌어요.
> **원인**: 정렬 파라미터를 검증 없이 `Sort`로 넘겨 **내부 구조가 API 계약**이 됐어요.
> **해결**: 공개할 정렬 키(`createdAt`, `totalPrice`)만 허용 목록으로 받아 내부 필드로 매핑하고, 목록 밖이면 400이에요. 커서에는 정렬 키를 모두 담아요.

**베스트 프랙티스**

- **설계 먼저** — 4.1 같은 엔드포인트 표를 합의하고 코드를 써요. 상태 전이는 행위 자원, 속성은 PATCH.
- **쓰기엔 `If-Match`, 결제·주문 `POST`엔 `Idempotency-Key`** — 재시도와 동시 수정을 HTTP 계약으로 풀어요.
- **목록은 상한 있는 페이징 + 허용 목록 필터·정렬**, 무한 스크롤은 커서.
- **일관성은 규약 한 장으로** — 버전은 [[06-16_API_버저닝|06-16]]의 한 방식, 오류는 `ProblemDetail` + `type` 목록, 날짜는 ISO-8601, 목록은 객체로 감싸고, 이를 문서·테스트로 묶어요([[06-20_API_문서화|06-20]], [[11-06_웹_계층_테스트|11-06]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 조건부 요청: 304와 412는 어디서 (펼치기)
> - `HttpEntityMethodProcessor#handleReturnValue()`는 반환한 `ResponseEntity`가 200이고 요청이 `GET`·`HEAD`일 때만 `isResourceNotModified()`로 응답의 ETag·Last-Modified를 `ServletWebRequest#checkNotModified(etag, lastModifiedTimestamp)`에 넘겨요(오해 1).
> - `checkNotModified()`는 RFC 9110 13.2.2 순서대로 `validateIfMatch()` → `validateIfUnmodifiedSince()` → `validateIfNoneMatch()` → `validateIfModifiedSince()`를 봐요. `If-Match`는 안전한 메서드면 건너뛰고 `matchRequestedETags(…, weakCompare = false)`로 **강한 비교**, `If-None-Match`는 약한 비교예요.
> - 불일치면 `updateResponseStateChanging()`이 412를, `updateResponseIdempotent()`는 `GET`·`HEAD`면 304, 아니면 412를 정해요. 응답 상태가 이미 200이 아니면 검사하지 않아요.
>
> 📁 `spring-webmvc/.../mvc/method/annotation/HttpEntityMethodProcessor.java`, `spring-web/.../context/request/ServletWebRequest.java`, `spring-web/.../http/ETag.java`

> [!info]- 🔬 소스 코드로 확인 2 — `ShallowEtagHeaderFilter` (펼치기)
> `doFilterInternal()`이 응답을 `ConditionalContentCachingResponseWrapper`로 감싸 본문을 모은 뒤, `updateResponse()` → `isEligibleForEtag()`(커밋 전 · 2xx · **`GET`** · `no-store` 아님) → ETag가 없으면 `generateETagHeaderValue()`(`"0"` + 본문 MD5, `writeWeakETag`면 `W/`) → `ServletWebRequest#checkNotModified(eTag)`가 `true`면 본문을 버리고(304), 아니면 `copyBodyToResponse()`. 스트리밍은 `disableContentCaching(request)`로 버퍼링을 꺼요([[06-13_파일_업로드와_다운로드|06-13]]).
>
> 📁 `spring-web/.../web/filter/ShallowEtagHeaderFilter.java`

> [!info]- 🔬 소스 코드로 확인 3 — PATCH 미디어 타입: 415 · OPTIONS · `Accept-Patch` (펼치기)
> - `JacksonJsonHttpMessageConverter`의 기본 타입이 `application/json`·`application/*+json`이라 Merge Patch 본문도 읽어요. 7.0.9 `spring-web`·`spring-webmvc`에 `merge-patch` 전용 코드는 없어요.
> - `consumes`가 안 맞으면 `RequestMappingInfoHandlerMapping#handleNoMatch()`가 `HttpMediaTypeNotSupportedException(contentType, mediaTypes, HttpMethod)`을 던지고, 그 `getHeaders()`가 `Accept`와 함께 **PATCH일 때만 `Accept-Patch`**를 넣어요.
> - 같은 메서드에서 요청이 `OPTIONS`면 `HttpOptionsHandler(methods, helper.getConsumablePatchMediaTypes())`가 `Allow`와 `Accept-Patch`를 돌려줘요(RFC 5789 3.1).
>
> - 설계 의도: 경쟁하는 형식(Merge Patch·JSON Patch·HAL)은 코어 밖에 두고, 앱만 아는 정책(판본·멱등 키)에는 `ETag`·`checkNotModified()` 같은 부품만 줘요.
>
> 📁 `spring-web/.../http/converter/json/JacksonJsonHttpMessageConverter.java`, `spring-web/.../web/HttpMediaTypeNotSupportedException.java`, `spring-webmvc/.../mvc/method/RequestMappingInfoHandlerMapping.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2010~2014 | RFC 5789 PATCH, 6585의 428, 6902 JSON Patch, 7396 JSON Merge Patch | 이 장의 재료가 표준이 됨 |
> | Spring 3.0 | `ShallowEtagHeaderFilter`, `WebRequest#checkNotModified(long)` | 조건부 요청 지원 시작 |
> | Spring 4.1 · 4.2 · 4.3 | `ResponseEntity` 빌더(`eTag()`) · `checkNotModified(etag, lastModified)` · `@PatchMapping`, 약한 ETag 옵션 | 지금의 API 모양 |
> | Spring HATEOAS 1.0 (2019) | `Resource` → `EntityModel`, `ControllerLinkBuilder` → `WebMvcLinkBuilder` 등 이름 변경 | 옛 코드 읽을 때 주의 |
> | RFC 9110 (2022) | 조건부 요청(옛 RFC 7232)과 메서드 속성을 한 문서로 | 판단 기준 |
> | Spring 6.2 | `ETag.create()`·`compare(other, strong)` | 강한·약한 비교를 앱에서도 |
> | Spring Data 3.1 · 3.3 | `Window`·`ScrollPosition`(키셋 스크롤) · `PagedModel` | 커서·안정된 페이지 JSON |
> | **Spring 7.0 · Boot 4.0** | `HttpStatus.UNPROCESSABLE_CONTENT`(422), Spring HATEOAS 3.x(Jackson 3), `spring-boot-hateoas` 모듈 | 표준 용어, 모듈화 |
> | Spring 7.1 (예정, RC2 대조) | `RequestMethod.QUERY`(RFC 10008) — 본문을 가진 **안전·멱등** 조회. 전용 `@QueryMapping`은 아직 없음 | 복잡한 검색을 `POST` 대신 |


---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 주소는 명사(소유 관계 한 단계), 상태 전이는 행위 자원(`POST /orders/{id}/cancel`), 속성은 PATCH.
> - `POST`엔 `Idempotency-Key`(400·409·422), 쓰기엔 `If-Match`(412·428).
> - ETag: 읽기 304는 GET에서 자동, 쓰기 412는 직접 검사. `ShallowEtagHeaderFilter`는 GET 대역폭만.
> - PATCH 형식을 정해요: Merge Patch는 `null` = 지우기, `consumes`가 틀리면 415 + `Accept-Patch`.
> - 목록은 상한 있는 페이징(깊으면 커서), 긴 작업은 202 + `Location` + `Retry-After`.
> - 🔑 **한 문장 암기**: "**주소는 명사, 재시도엔 키, 수정엔 판본, 긴 일엔 번호표.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[REST]], [[06-08_응답_만들기와_ProblemDetail|06-08 ProblemDetail]], [[06-09_요청_검증|06-09 400 vs 422]], [[06-16_API_버저닝|06-16 버저닝]]
- 이 장을 기반으로 하는 개념: [[06-20_API_문서화|06-20 문서화]] · [[07-04_클라이언트_실전_설정|07-04 재시도]] · [[09-15_락과_동시성|09-15 @Version]] · [[10-03_페이징과_정렬|10-03 키셋]] · [[19-08_API_신뢰성_설계|19-08 멱등 키 저장소]] → [[23-02_2단계_REST_API|23-02 실전]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2 앱에서 주문 101의 현재 ETag가 `"1"`이에요. 차례로 보낸 각 요청의 상태 코드는?
- (A) `GET` + `If-None-Match: W/"1"`
- (B) `PATCH` + `If-Match: W/"1"` + `{"memo":"x"}`
- (C) `PATCH` + `If-Match: "0", "1"` + `{"memo":"둘 중 하나"}`
- (D) `PATCH` + `If-Match: *` + `{"memo":"덮어쓰기"}`

> [!success]- 정답과 해설
> **(A) 304, (B) 412, (C) 200 `ETag: "2"`, (D) 200 `ETag: "3"`**(실행 확인). `If-None-Match`는 약한 비교라 `W/"1"`과 `"1"`이 같지만, `If-Match`는 강한 비교라 약한 ETag는 일치하지 않아요(RFC 9110 13.1.1). 목록은 하나만 맞으면 되고, `*`는 판본 검사를 없애니 허용 여부를 정책으로 정해요.

**문제 2. (버그 찾기)** 멱등 처리를 이렇게 바꿨더니, 앱이 타임아웃 직후 빠르게 재시도하면 가끔 이중 결제가 나요. 왜일까요?

```java
if (entries.containsKey(key)) return replay(entries.get(key));
ResponseEntity<Payment> response = action.get();   // PG 승인 1.5초
entries.put(key, new Entry(fingerprint, response));
return response;
```

> [!success]- 정답과 해설
> '확인'과 '등록' 사이가 1.5초 비어서, 승인 중에 온 재시도도 `containsKey`가 `false`라 한 번 더 승인해요. 처리 **전에** 키를 원자적으로 선점(`putIfAbsent`, Redis `SET NX`, DB 유일 제약)하고 처리 중이면 409를 줘요(5.3 ⑤).

**문제 3. (설계 선택)** (A) 품절 메뉴가 담긴 주문 300건 일괄 취소 (B) 조건이 15개라 2KB를 넘는 메뉴 검색 (C) 닉네임만 자주 바꾸는 회원 정보 수정 — 각각 어떻게 설계할까요?

> [!success]- 정답과 해설
> **(A)** 몇 초 안에 끝나면 `POST /orders/cancellations`(본문에 ID 목록) → 200 + 항목별 결과(취소 204, 결제됨 409), 오래 걸리면 202 + 작업 조회예요. 둘 다 `Idempotency-Key`를 받아요.
> **(B)** 지금은 `POST /menus/search`(조건을 본문으로)라 캐시·자동 재시도 이점은 잃어요. 7.1의 `QUERY`가 자리 잡으면 안전·멱등 조회로 옮겨요.
> **(C)** `PATCH /members/me` + Merge Patch + `If-Match`예요. 다른 기기의 동시 수정은 412로 알려요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 취소 같은 '동작'은 REST API에서 어떻게 설계하나요?
> 상태 필드 PATCH, 행위 자원(`POST /orders/{id}/cancel`), 동작의 명사화(`…/cancellations`)가 있습니다. 상태 전이는 의도가 드러나고 규칙이 한곳에 모이는 행위 자원으로, 단순 속성은 PATCH로 나눕니다.
>
> ↳ **꼬리 질문**: PATCH 본문은 어떤 형식으로? → JSON Merge Patch(`null` = 삭제)나 JSON Patch(연산 목록)를 `consumes`로 정합니다. DTO로 받으면 '안 보냄'과 `null`을 구분하지 못합니다.

> [!question]- Q. 결제 API의 중복 요청은 어떻게 막나요?
> 클라이언트가 `Idempotency-Key`에 UUID를 붙이고, 서버는 처리 전에 키를 원자적으로 선점한 뒤 결과를 저장합니다. 재시도엔 저장한 응답, 처리 중이면 409, 다른 본문이면 422, 키가 없으면 400입니다(IETF 초안). 저장소는 Redis나 DB에 만료와 함께 둡니다.
>
> ↳ **꼬리 질문**: 실패 응답도 저장하나요? → 정책입니다. 같은 4xx는 저장하고, 일시적 5xx는 지워 재시도를 허용하는 식으로 문서에 씁니다.

> [!question]- Q. ETag로 무엇을 하고, 스프링은 어디까지 해 주나요?
> 읽기는 `If-None-Match`로 304를 받아 대역폭을 아끼고, 쓰기는 `If-Match`로 마지막에 본 판본일 때만 수정해 갱신 손실을 막습니다(412, 없으면 428). 스프링은 GET·HEAD의 304만 자동이고, 쓰기는 직접 비교하거나 `WebRequest#checkNotModified`를 씁니다.
>
> ↳ **꼬리 질문**: `ShallowEtagHeaderFilter`면요? → 본문 해시라 GET 대역폭만 줄고 계산은 그대로이며, 쓰기 검사엔 못 씁니다.

> [!question]- Q. 오프셋과 커서 페이징은 언제 쓰나요? HATEOAS는요?
> 오프셋은 페이지 번호·전체 개수가 필요한 관리자 표에 맞지만 깊은 페이지가 느리고 중간 변경에 중복·누락이 생깁니다. 커서는 마지막 정렬 키 다음부터 읽어 빠르고 안정적이라 무한 스크롤에 맞지만 임의 이동이 안 됩니다. HATEOAS는 상태별 행동이 자주 바뀌는 공개 API에서 조건부 링크로 쓰고, 그 밖엔 상태 필드와 문서로 대신합니다.
>
> ↳ **꼬리 질문**: 커서는 어떻게 만드나요? → 정렬 키와 ID를 Base64URL로 불투명하게 감싸고, `limit + 1`개를 읽어 다음 페이지 여부를 압니다.

---

## ✅ 셀프 체크

- [ ] 주문 API의 엔드포인트 표를 그리고, 취소 같은 동작을 어떤 주소로 표현할지 근거를 들어 고를 수 있다
- [ ] 201·202·204·304·409·412·415·422·428이 각각 언제 나오는지 상황과 짝지을 수 있다
- [ ] `consumes = "application/merge-patch+json"`과 `If-Match` 비교로 갱신 손실 없는 PATCH를 만들 수 있다
- [ ] `Idempotency-Key`의 400·409·422 규칙을 구현하고, 202 + `Location` + `Retry-After`로 긴 작업을 설계할 수 있다
- [ ] 오프셋·커서 페이징을 고르고, 크기 상한·허용 목록 정렬을 두고, HATEOAS를 쓸지 판단할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — HTTP Caching](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-caching.html) · [Filters — Shallow ETag](https://docs.spring.io/spring-framework/reference/web/webmvc/filters.html) · [Spring Boot Reference — Spring HATEOAS](https://docs.spring.io/spring-boot/reference/web/spring-hateoas.html) — 확인 2026-11-05
- [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110)(9.2, 13장) · [RFC 5789](https://www.rfc-editor.org/rfc/rfc5789) · [RFC 7396](https://www.rfc-editor.org/rfc/rfc7396) · [RFC 6902](https://www.rfc-editor.org/rfc/rfc6902) · [RFC 6585](https://www.rfc-editor.org/rfc/rfc6585)
- [The Idempotency-Key HTTP Header Field (IETF 초안)](https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/) — `ietf-wg-httpapi/idempotency` draft-08 원문으로 확인 2026-11-05
- [Spring Framework 7.1 Release Notes — HTTP QUERY](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes) · 안전·멱등 정의는 `draft-ietf-httpbis-safe-method-w-body` 원문 — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `HttpEntityMethodProcessor`, `ServletWebRequest`, `ETag`, `ResponseEntity`, `ShallowEtagHeaderFilter`, `JacksonJsonHttpMessageConverter`, `HttpMediaTypeNotSupportedException`, `RequestMappingInfoHandlerMapping` / v7.1.0-RC2 `RequestMethod` / `spring-boot` v4.1.1 — `HypermediaAutoConfiguration`, `HateoasProperties`, `DataWebProperties` / `spring-hateoas` 3.1.2(1.0 마이그레이션 문서, 2.0.0·3.0.0 `pom.xml`) / `spring-data-commons` 4.1.1(`@since`)
- 실행 확인: 5장 전 요청(201·304·428·412·415·400·OPTIONS·204·409·멱등 키 재전송·422·동시 409·커서·202 폴링·Shallow ETag·HAL), 오해 1, 문제 1 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-18_WebSocket과_STOMP|06-18 WebSocket과 STOMP]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-20_API_문서화|06-20 API 문서화]]
