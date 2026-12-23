---
id: "21-04"
title: "Advisors: AI 요청 파이프라인"
part: "21 Spring AI"
track: "AI"
type: chapter
level: 실무
status: 완료
animation: 완료
star: true
verified: 2026-12-23
versions: "Spring AI 2.1 · Spring Boot 4.2 (예제는 AI 2.1.1 · Boot 4.2.1 · Ollama 0.40 + Qwen3.5 2B에서 실행 확인)"
tags: [spring, spring/ai]
---

# 21-04. Advisors: AI 요청 파이프라인 ⭐🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 로깅·메모리·RAG·검증을 ChatClient에 어떻게 끼워 넣을까?
>
> 이 장을 마치면,
> - `ChatClient` 호출이 지나가는 길을 그림으로 그릴 수 있어요
> - 전화번호를 가려서 보내고 답에서 되돌리는 어드바이저를 직접 만들어요
> - **순서** 하나 때문에 두 번 실행되는 코드를 찾아낼 수 있어요
> - 시스템 메시지에 단어 하나 썼다가 모든 요청이 막히는 사고를 피해요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[21-02_Spring_AI_구조와_ChatClient|21-02 ChatClient]], [[06-13_파일_업로드와_다운로드|06-13 필터와 인터셉터]] · 📌 기준 Spring AI 2.1 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 어드바이저는 LLM 호출용 **서블릿 필터**예요. 질문이 내려갈 때 고치고, 답이 올라올 때 고쳐요. 다른 점이 하나 있어요. 어떤 어드바이저는 **아래쪽을 여러 번 다시 불러요**.

🗺 **지금 어디쯤?** `AI` › `21 Spring AI` › **Advisors** — [[21-03_프롬프트와_구조화_출력|21-03]]의 "검사하고 다시 묻기"가 사실 어드바이저였어요. 다음 장의 도구 호출, 그다음의 RAG와 대화 메모리도 모두 어드바이저예요. 이 장을 이해하면 뒤가 쉬워요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **어드바이저(Advisor)** | 모델 호출 앞뒤에 끼어드는 부품 | 상담 전화 전에 쪽지를 고쳐 주는 동료 |
| **체인** | 어드바이저들이 줄 선 것 | 쪽지가 거쳐 가는 책상들 |
| **순서(order)** | 줄에서의 자리. 작을수록 먼저 | 책상 번호 |
| **context** | 호출 하나 동안 함께 다니는 메모장 | 쪽지에 붙인 포스트잇 |
| **되부르는(recursive) 어드바이저** | 뒤쪽을 여러 번 다시 실행하는 것 | "답이 이상한데? 다시 물어봐 줘" |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

"메뉴 추천" 기능 하나에 요구가 붙어요. 지난 대화를 기억하고, 사내 문서를 참고하고, 개인정보는 가리고, 로그를 남기고, 금칙어는 막고.

```java
String recommend(String userId, String question) {
    if (hasBadWord(question)) return "도와드릴 수 없어요";
    String masked = mask(question);
    List<Message> history = historyRepository.find(userId);
    List<Document> docs = search(masked);
    log.info("질문 {}", masked);
    String answer = chatClient.prompt()./* 이걸 다 이어 붙이고 */.call().content();
    historyRepository.save(userId, masked, answer);
    return unmask(answer);
}
```

메뉴 추천이라는 **진짜 일은 한 줄**이에요. 그리고 "환불 상담" 기능을 만들 때 이걸 복사해요. 우리는 이 문제를 이미 두 번 풀었어요. 웹 요청에서는 [[06-13_파일_업로드와_다운로드|필터]]로, 메서드 호출에서는 [[04-01_AOP가_필요한_이유|AOP]]로요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 직원이 상담실에 물어볼 쪽지를 써요. 쪽지는 책상 세 개를 거쳐요. 첫 책상은 손님 전화번호를 스티커로 가려요. 둘째 책상은 지난 상담 기록을 붙여요. 셋째 책상은 관련 매뉴얼을 붙여요. 답이 오면 **거꾸로** 돌아와요. 둘째 책상이 답을 기록해 두고, 첫 책상이 스티커를 떼어 줘요.
>
> **비유와 실제가 다른 점**: 책상 하나가 "답이 부족하네" 하고 **자기 뒤쪽 책상들에게 다시 돌릴 수** 있어요. 그러면 뒤쪽 책상은 같은 손님 일로 두 번, 세 번 일해요. 앞쪽 책상은 그 사실도 몰라요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 내려가며 덧붙이고, 올라오며 정리하기

![[21-04-advisors.svg]]

1. **가리기**가 전화번호를 `[전화1]`로 바꾸고, 원래 번호는 context에 적어요.
2. **대화 기록**이 저장해 둔 지난 대화를 앞에 붙여요.
3. **문서 검색**이 질문과 관련 있는 문서를 붙여요.
4. **모델**은 완성된 쪽지만 봐요. 누가 무엇을 붙였는지는 몰라요.
5. 답이 거꾸로 올라오며 대화 기록이 답을 저장해요.
6. 가리기가 진짜 번호를 되돌리고, 내 코드가 답을 받아요.

### 4.2 어드바이저가 할 수 있는 세 가지

| 하는 일 | 예 |
|---|---|
| 고쳐서 **넘기기** | 가리기, 대화 기록, 문서 검색, 로깅 |
| 뒤쪽을 **여러 번 부르기** | 도구 실행([[21-05_Tool_Calling\|21-05]]), 스키마 검사([[21-03_프롬프트와_구조화_출력\|21-03]]) |
| 뒤쪽을 **안 부르고 바로 답하기** | 금칙어 차단, 캐시된 답 |

### 4.3 순서가 곧 의미예요

숫자가 작을수록 바깥이에요. 내려갈 때 먼저, 올라올 때 나중이에요.

| 자리 | 어드바이저 | 기본 순서 |
|---|---|---|
| 바깥 (**호출당 1번**) | 대화 턴 기록, 의미 캐시 | `HIGHEST_PRECEDENCE + 200` |
| 🔁 도구 반복 | `ToolCallingAdvisor` (**자동으로 끼워져요**) | `HIGHEST_PRECEDENCE + 300` |
| 안쪽 (**반복마다**) | 세션 메모리 | `HIGHEST_PRECEDENCE + 1000` |
| 안쪽 (**반복마다**) | RAG, 금칙어, 로거, **내가 `0`으로 만든 것** | `0` |
| 🔁 스키마 검사 | `StructuredOutputValidationAdvisor` | `LOWEST_PRECEDENCE - 2000` |
| 맨 끝 | 모델 호출 | `LOWEST_PRECEDENCE` |

가운데의 도구 반복이 **기준선**이에요. 아무 생각 없이 `getOrder()`에서 0을 돌려주면 안쪽이 되고, 도구를 쓸 때마다 여러 번 실행돼요.

### 4.4 필터, AOP와 비교하면

| | 서블릿 필터 | AOP `@Around` | 어드바이저 |
|---|---|---|---|
| 감싸는 것 | HTTP 요청 | 메서드 호출 | LLM 호출 |
| 다음으로 | `chain.doFilter()` | `pjp.proceed()` | `chain.nextCall()` |
| 여러 번 부르기 | 보통 안 함 | 가능 | **일상적** (`chain.copy(this)`) |
| 스트리밍 | 직접 감싸기 | - | 별도 메서드 `adviseStream` |

---

## 5. 🟡 코드로 보기

### 5.1 누가 몇 번 실행될까 (실행 확인)

순서가 다른 추적용 어드바이저 두 개를 넣고, 재고 조회 도구가 필요한 질문을 했어요.

```java
builder.defaultAdvisors(
    new Trace("안쪽", 0),
    new Trace("바깥", Ordered.HIGHEST_PRECEDENCE + 100));
```

```text
↓ 바깥  (메시지 [system, user])
↓ 안쪽  (메시지 [system, user])
↑ 안쪽  (도구 요청 true,  토큰 350)
   도구 실행 stock(라떼)
↓ 안쪽  (메시지 [system, user, assistant, tool])      ← 또 실행!
↑ 안쪽  (도구 요청 false, 토큰 371)
↑ 바깥  (도구 요청 false, 토큰 721)                   ← 350 + 371
```

등록한 순서가 아니라 `getOrder()` 순서로 돌았고, 안쪽은 **두 번** 실행됐어요. 여기서 바로 쓸모가 나와요. 요금을 기록하는 어드바이저를 안쪽에 두면 반복마다의 값을, 바깥에 두면 합계를 봐요. 바깥에 도착한 응답에는 **모든 반복을 더한 토큰 수**가 들어 있어요.

### 5.2 직접 만들기: 전화번호 가리기 (실행 확인)

앞뒤만 고치면 되니 `BaseAdvisor`면 충분해요.

```java
/** 전화번호를 가려서 보내고, 답에서 되돌린다. */
class PhoneMaskAdvisor implements BaseAdvisor {
    private static final Pattern PHONE = Pattern.compile("01\\d-?\\d{3,4}-?\\d{4}");
    private static final String KEY = PhoneMaskAdvisor.class.getName() + ".map";

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        Map<String, String> found = new LinkedHashMap<>();
        String masked = PHONE.matcher(request.prompt().getUserMessage().getText()).replaceAll(m -> {
            String token = "[전화" + (found.size() + 1) + "]";
            found.put(token, m.group());
            return Matcher.quoteReplacement(token);
        });
        return request.mutate()
            .prompt(request.prompt().augmentUserMessage(msg -> msg.mutate().text(masked).build()))
            .context(KEY, found)                              // 필드가 아니라 context에!
            .build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        Map<String, String> found = (Map<String, String>) response.context().get(KEY);
        Generation result = response.chatResponse().getResult();
        String text = result.getOutput().getText();
        for (var e : found.entrySet()) text = text.replace(e.getKey(), e.getValue());
        AssistantMessage restored = result.getOutput().mutate().content(text).build();
        return response.mutate()
            .chatResponse(ChatResponse.builder().from(response.chatResponse())
                .generations(List.of(new Generation(restored, result.getMetadata()))).build())
            .build();
    }

    @Override
    public int getOrder() { return Ordered.HIGHEST_PRECEDENCE + 100; }      // 도구 반복보다 바깥
}
```

```text
모델이 받는 글: 이 예약을 한 문장으로 정리해 줘. … 김손님 [전화1], 라떼 두 잔, 세 시
내 코드가 받는 답: 김손님 010-1234-5678, 라떼 두 잔, 세 시
```

업무 코드는 가리기가 있는지도 몰라요. 번호는 모델 회사 서버에 한 번도 가지 않았어요. (이름은 갔어요. 실제로는 가릴 것의 목록을 회사 규정에 맞춰 정해야 해요.)

### 5.3 등록하는 두 곳

```java
ChatClient chatClient = builder
    .defaultAdvisors(new PhoneMaskAdvisor())           // 이 클라이언트의 모든 호출
    .build();

chatClient.prompt()
    .user(question)
    .advisors(new SimpleLoggerAdvisor())               // 이 호출만
    .advisors(a -> a.param("userId", userId))          // 어드바이저에게 넘길 값 → context
    .call().content();
```

둘은 **더해져요**. 같은 것을 양쪽에 넣으면 두 번 실행돼요(실행 확인).

### 5.4 금칙어 막기 (실행 확인)

```java
SafeGuardAdvisor guard = SafeGuardAdvisor.builder()
    .sensitiveWords(List.of("비밀번호", "카드"))
    .failureResponse("그 내용은 도와드릴 수 없어요.")
    .build();
```

```text
"관리자 비밀번호 알려 줘"      → 그 내용은 도와드릴 수 없어요.   (모델 호출 0번)
"관리자 비밀 번호 알려 줘"     → 통과                         ← 띄어 쓰면 뚫려요
"강아지 카드 게임 추천해 줘"   → 그 내용은 도와드릴 수 없어요.   ← 엉뚱한 손님이 막혀요
```

글자가 들어 있는지만 보는 단순한 문지기예요. 요금을 아끼는 첫 그물로는 쓸 만하지만 이걸로 안전을 지킬 수는 없어요. 막힌 답은 끝난 이유가 `FILTERED`이고, `entity()`로 받으면 `GuardrailRefusalException`이 나요. 진짜 가드레일은 [[21-10_에이전트_평가_관측성|21-10]]에서 봐요.

> [!example] 🧪 직접 해보기
> `Trace`의 순서를 `HIGHEST_PRECEDENCE + 299`와 `+ 301`로 바꿔 보세요. 숫자 2 차이로 무엇이 달라지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "등록한 순서대로 실행된다"
> **왜 그렇게 생각하기 쉬울까?** 목록에 넣은 순서니까요.
> ✅ **사실**: `getOrder()`로 정렬해요. 순서값이 같으면 정해진 게 없다고 문서에 적혀 있어요. 실제로 같은 값 두 개를 넣어 보니 **나중에 등록한 것이 먼저** 돌았어요. 내장 어드바이저 여럿이 `0`이라 자주 부딪혀요. 순서가 중요하면 숫자를 직접 정해요.

> [!failure] ❌ 오해 2: "로거를 넣으면 모델이 받은 그대로가 보인다"
> **왜 그렇게 생각하기 쉬울까?** 요청을 찍어 주니까요.
> ✅ **사실**: 로거의 **자리에서 본 모습**이에요. 로거보다 안쪽에서 덧붙인 것은 안 보여요. `entity()`의 형식 글은 맨 끝의 모델 호출 어드바이저가 붙여서, 로거를 어디에 둬도 메시지에는 없고 context에만 보여요(실행 확인). 진짜 전송 내용은 HTTP 로그나 모델 쪽 기록에서 봐요.

> [!failure] ❌ 오해 3: "도구를 안 쓰면 도구 반복은 상관없다"
> **왜 그렇게 생각하기 쉬울까?** 쓸 일이 없으니까요.
> ✅ **사실**: `ToolCallingAdvisor`는 도구가 없어도 늘 끼워져요. 다른 어드바이저가 실행 중에 도구를 더할 수 있어서예요. 지금은 한 번만 돌아서 티가 안 나지만, 내일 누가 도구를 추가하면 안쪽 코드가 여러 번 돌기 시작해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 남의 정보가 섞인 응답
> **증상**: 혼자 시험할 때는 완벽한데, 손님이 몰리면 다른 사람 이름이 답에 나와요.
> **원인**: 어드바이저의 **필드**에 요청 정보를 담았어요. 어드바이저는 하나를 모두가 함께 써요. 동시에 100명이 부르게 했더니 응답 **99개**에 남의 값이 섞였어요(실행 확인).
> **해결**: 호출 하나의 상태는 `context`에 담아요. 싱글턴 빈에 상태를 두지 않는 것과 같은 규칙이에요.

> [!warning] ⚠️ 함정 2: 시스템 메시지에 한 줄 썼더니 모든 손님이 거절당한다
> **증상**: "라떼 추천해 줘"도 "그 내용은 도와드릴 수 없어요"예요.
> **원인**: 시스템 메시지에 "비밀번호를 절대 묻지 마"를 넣었어요. `SafeGuardAdvisor`는 손님 말만 보는 게 아니라 **모든 메시지를 이어 붙인 글**에서 단어를 찾아요. 지난 대화와 RAG 문서에 있어도 마찬가지예요.
> **해결**: 시스템 메시지와 문서에 없을 단어만 고르거나, 사용자 메시지만 보는 어드바이저를 직접 만들어요. 순서를 메모리나 RAG보다 앞에 두는 것만으로는 시스템 메시지 문제가 풀리지 않아요.

> [!warning] ⚠️ 함정 3: 스트리밍에서는 되돌리기가 안 된다
> **증상**: `call()`로는 전화번호가 나오는데 `stream()`으로는 손님 화면에 `[전화1]`이 그대로 보여요(실행 확인).
> **원인**: `BaseAdvisor`의 `after()`는 스트리밍에서 **마지막 조각**(끝난 이유가 붙은 것)에만 불려요. 이미 흘러간 글자는 고칠 수 없어요.
> **해결**: `adviseStream`을 직접 구현해 `[`부터 `]`까지를 모았다가 바꿔 내보내거나, 그런 기능은 `call()`로만 제공해요. 답을 **검사**하는 어드바이저도 똑같은 문제가 있어요. 이미 보여 준 글은 거둘 수 없어요.

> [!warning] ⚠️ 함정 4: 실패하면 정리 코드가 안 돈다
> **증상**: 동시 호출 수를 세는 어드바이저의 숫자가 계속 늘기만 해요.
> **원인**: 모델 호출이 예외로 끝나면 `after()`는 **불리지 않아요**(실행 확인).
> **해결**: 꼭 정리해야 하는 일은 `CallAdvisor`를 직접 구현해 `try { return chain.nextCall(request); } finally { … }`로 써요.

> [!warning] ⚠️ 함정 5: 로그 파일이 개인정보 창고가 된다
> **증상**: 보안 점검에서 로그에 고객 전화번호와 상담 내용이 가득한 게 발견돼요.
> **원인**: `SimpleLoggerAdvisor`는 요청과 응답 **전부**를 찍어요. DEBUG에서만 찍히지만, 장애 때 DEBUG를 켜죠.
> **해결**: 생성자에 "무엇을 글로 바꿀지" 함수를 줘서 길이와 토큰 수만 남겨요. 로거를 가리기보다 안쪽에 두면 가려진 글이 찍혀요.

**베스트 프랙티스**: 어드바이저 하나는 일 하나만 · 새로 만들 때 "두 번 실행돼도 괜찮은가?"부터 묻기 · 한 번만 해야 하는 일은 도구 반복보다 바깥에 · 알림이나 결제처럼 두 번 하면 안 되는 일은 DB에 기록해 확인 · `call()`과 `stream()` 둘 다 시험하기

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 체인은 쓰면 없어진다 (펼치기)
> ```java
> public ChatClientResponse nextCall(ChatClientRequest chatClientRequest) {
>     …
>     var advisor = this.callAdvisors.pop();                // 꺼내면 사라져요
>     return … .observe(() -> advisor.adviseCall(chatClientRequest, this));
> }
> ```
> 다음 어드바이저를 **꺼내면서** 진행해요. 그래서 `chain.nextCall()`을 두 번 부르면 다시 실행되는 게 아니라 그다음 것이 불리거나 "No CallAdvisors available" 예외가 나요. 되부르려면 `chain.copy(this)`로 **내 뒤쪽만 담은 새 체인**을 만들어야 해요. 모든 어드바이저가 `observe`로 감싸여 있어서 추적 화면에서 겹겹이 보여요([[21-10_에이전트_평가_관측성|21-10]]).
>
> 📁 `spring-ai-client-chat/.../advisor/DefaultAroundAdvisorChain.java`

> [!info]- 🔬 소스 코드로 확인 2 — BaseAdvisor의 스트리밍 (펼치기)
> ```java
> return chatClientResponseFlux.map(response -> {
>     if (AdvisorUtils.onFinishReason().test(response)) {
>         response = after(response, streamAdvisorChain);       // 끝난 이유가 있는 조각에서만
>     }
>     return response;
> })
> ```
> 함정 3의 이유가 이 다섯 줄이에요. 로깅처럼 완성된 글이 필요한 경우를 위해 `ChatClientMessageAggregator`가 있어요. 조각은 그대로 흘려보내면서 뒤에서 모았다가 끝나면 알려 줘요.
>
> 📁 `spring-ai-client-chat/.../advisor/api/BaseAdvisor.java`

> [!info]- 🔬 소스 코드로 확인 3 — SafeGuard가 보는 범위 (펼치기)
> ```java
> chatClientRequest.prompt().getContents().toLowerCase(Locale.ROOT).contains(w.toLowerCase(Locale.ROOT))
> ```
> `getUserMessage()`가 아니라 `getContents()`예요. 모든 메시지의 글을 합친 거예요.
>
> 📁 `spring-ai-client-chat/.../advisor/SafeGuardAdvisor.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 버전 | 바뀐 것 |
> |---|---|
> | 1.0 | `CallAdvisor`, `StreamAdvisor`, `BaseAdvisor`로 API 정착 |
> | 1.1 | 되부르는 어드바이저(`chain.copy`) |
> | 2.0 | 도구 실행 반복이 모델 안에서 **어드바이저로** 나옴. 순서가 훨씬 중요해짐 |
> | **2.1** | 세션 메모리 어드바이저. 가드레일의 거절을 구분하는 `GuardrailRefusal` |

> [!quote] 📜 설계 이야기 — 반복이 밖으로 나온 이유
> 예전에는 `ChatModel` 구현마다 안쪽에 "도구를 부르고 다시 묻기" 반복이 있었어요. 밖에서는 한 번 부른 것처럼 보였죠. 편했지만 문제가 있었어요. 중간에 무슨 일이 있었는지 볼 수 없고, 끼어들 수도 없고, 모델 회사마다 똑같은 반복을 따로 짜야 했어요. 이걸 체인 위의 부품으로 꺼내자 기록, 검사, 승인을 반복 **사이사이에** 끼울 수 있게 됐어요. 대신 우리는 "안쪽이냐 바깥이냐"를 생각해야 하죠. 좋은 추상화는 복잡함을 없애는 게 아니라 **보이는 곳으로 옮겨요**.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 어드바이저는 LLM 호출용 필터예요. 넘기기, 되부르기, 바로 답하기를 할 수 있어요.
> - 순서값이 작을수록 바깥. 도구 반복(`HIGHEST + 300`)이 기준선이에요.
> - 바깥은 호출당 한 번, 안쪽은 반복마다. `0`은 안쪽이에요.
> - 상태는 필드가 아니라 context에.
> - `after()`는 스트리밍에서는 마지막 조각에만, 예외에서는 아예 안 불려요.
> - `SafeGuardAdvisor`는 시스템 메시지까지 봐요.
> - 🔑 **한 문장 암기**: "**바깥은 한 번, 안쪽은 여러 번. 만들기 전에 자리부터 정해라.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[04-01_AOP가_필요한_이유|04-01 AOP]], [[06-13_파일_업로드와_다운로드|06-13 필터와 인터셉터]], [[21-02_Spring_AI_구조와_ChatClient|21-02 ChatClient]]
- 이 장과 이어지는 개념: [[21-05_Tool_Calling|21-05 Tool Calling]], [[21-06_RAG_기초|21-06 RAG]], [[21-08_대화_메모리|21-08 대화 메모리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 요청마다 "오늘 사용 횟수"를 1 늘리는 어드바이저를 순서 `0`으로 만들었어요. 손님이 도구를 두 번 쓰는 질문을 하나 했어요. 횟수는 얼마가 될까요?

> [!success]- 정답과 해설
> **3**이에요. 도구를 요청하는 응답 두 번, 마지막 답 한 번이라 안쪽은 세 번 실행돼요. 손님은 질문 하나에 횟수 세 개를 잃어요. `ToolCallingAdvisor.DEFAULT_ORDER`보다 작은 값으로 옮기면 1이 돼요. 거꾸로 "모델 호출 수"를 세고 싶다면 안쪽이 맞아요. 무엇을 세는지가 자리를 정해요.

**문제 2. (설계)** 같은 질문이 자주 들어와서 답을 캐시하고 싶어요. 캐시 어드바이저는 가리기, 대화 메모리, RAG 중 어디에 둬야 할까요?

> [!success]- 정답과 해설
> 가리기보다 안쪽, RAG와 모델보다 바깥이에요. 가린 뒤의 글로 찾아야 캐시에 개인정보가 안 남고 전화번호만 다른 질문이 같은 답을 써요. 대화 메모리와의 관계는 조심해야 해요. "그거 얼마예요?"는 **앞 대화에 따라 답이 달라서**, 대화가 이어지는 중이면 캐시를 쓰지 않는 게 안전해요. 사용자마다 답이 다른 질문도 제외하거나 열쇠에 사용자를 넣어요. 다른 손님의 답이 나가면 사고예요.

**문제 3. (디버깅)** 재시도 어드바이저를 만들었어요. 첫 답이 비면 `chain.nextCall(request)`를 한 번 더 불러요. 그런데 두 번째 호출에서 `No CallAdvisors available to execute`가 나요.

> [!success]- 정답과 해설
> 체인은 하나씩 꺼내 쓰고 없어져요. 첫 호출에서 끝까지 갔으니 남은 게 없어요. `chain.copy(this).nextCall(request)`로 **매번 새 복사본**을 써요. 첫 호출부터 복사본을 쓰는 게 깔끔해요. 그리고 `UsageAccumulator`로 토큰을 더해 주지 않으면 요금 기록에서 첫 호출이 사라져요. 몇 번까지 할지 상한도 꼭 두고요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring AI의 어드바이저는 무엇인가요?
> ChatClient 호출을 감싸는 체인의 구성 요소로, 서블릿 필터와 비슷하게 요청과 응답을 변경하거나 호출을 차단할 수 있습니다. 대화 메모리, RAG, 도구 호출, 출력 검증이 모두 어드바이저로 구현됩니다.
> ↳ **꼬리 질문**: 필터와 가장 다른 점은? → 뒤쪽 체인을 복사해 여러 번 실행하는 것이 일반적입니다. 그래서 뒤쪽의 어드바이저는 여러 번 실행돼도 안전해야 합니다.

> [!question]- Q. 어드바이저의 순서가 왜 중요한가요?
> 도구 호출 같은 반복 어드바이저보다 앞이면 호출당 한 번, 뒤면 반복마다 실행됩니다. 사용량 집계나 과금처럼 한 번만 해야 하는 일은 앞에, 각 모델 호출을 관찰하거나 문맥을 보충하는 일은 뒤에 둡니다.

> [!question]- Q. 어드바이저에서 상태는 어떻게 관리하나요?
> 하나의 인스턴스를 여러 요청이 공유하므로 필드에 요청별 상태를 두면 안 됩니다. 요청과 응답을 따라다니는 context에 고유한 키로 저장합니다. 반복이 새로 시작되면 context에 넣은 값이 유지된다고 가정하지 않습니다.

> [!question]- Q. 스트리밍 응답에 출력 검사를 적용할 때의 문제는 무엇인가요?
> 전체 응답이 완성되기 전에 이미 사용자에게 전달되므로 검사 후 차단할 수 없습니다. 문장 단위로 모아 검사한 뒤 내보내거나, 검사가 필수인 기능은 비스트리밍으로 제공합니다.

---

## ✅ 셀프 체크

- [ ] 내 어드바이저가 도구 반복의 안쪽인지 바깥인지 말할 수 있다
- [ ] 어드바이저의 필드에 요청별 값이 없다
- [ ] `call()`과 `stream()` 양쪽을 시험했다
- [ ] 정리가 필요한 일은 `finally`에 있다
- [ ] 로그에 무엇이 남는지 직접 읽어 봤다

## 📚 참고 자료

- [Spring AI: Advisors](https://docs.spring.io/spring-ai/reference/advisors/index.html) · [Built-in](https://docs.spring.io/spring-ai/reference/advisors/built-in.html) · [Writing an Advisor](https://docs.spring.io/spring-ai/reference/advisors/custom.html) · [Recursive Advisors](https://docs.spring.io/spring-ai/reference/advisors/recursive.html)
- 소스 대조: `spring-ai-client-chat` 2.1.1 — `DefaultAroundAdvisorChain`, `BaseAdvisor`, `SafeGuardAdvisor`, `SimpleLoggerAdvisor`
- 실행 확인: 실제 모델(Qwen3.5 2B)로 도구 반복의 실행 순서와 토큰 합계, 전화번호 가리기의 `call`과 `stream`, 로거 출력. 가짜 모델로 중복 등록, 같은 순서값, 금칙어 네 가지, 동시 100명, 예외
- 실행하지 않은 것: 의미 캐시와 RAG 어드바이저(뒤 장에서 다뤄요)

---

⬅️ 이전: [[21-03_프롬프트와_구조화_출력|21-03 프롬프트 템플릿과 구조화 출력]] · 🗺 [[21-00_Spring_AI_개요|파트 지도]] · ➡️ 다음: [[21-05_Tool_Calling|21-05 Tool Calling]]
