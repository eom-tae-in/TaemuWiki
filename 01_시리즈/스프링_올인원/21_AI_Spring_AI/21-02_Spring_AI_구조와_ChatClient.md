---
id: "21-02"
title: "Spring AI 구조와 ChatClient"
part: "21 Spring AI"
track: "AI"
type: chapter
level: 실무
status: 완료
animation: 없음
star: true
verified: 2026-12-23
versions: "Spring AI 2.1 · Spring Boot 4.2 (예제는 AI 2.1.1 · Boot 4.2.1 · Ollama 0.40 + Qwen3.5 2B에서 실행 확인)"
tags: [spring, spring/ai]
---

# 21-02. Spring AI 구조와 ChatClient ⭐

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 방식으로 LLM을 호출하려면?
>
> 이 장을 마치면,
> - `ChatClient` 한 줄로 모델을 부르고, 답과 함께 **토큰 수와 끝난 이유**를 읽을 수 있어요
> - 모델 회사를 바꿀 때 무엇이 그대로이고 무엇이 달라지는지 알아요
> - 스트리밍, 그림 입력, 생각하는 모드를 언제 쓸지 판단해요
> - 모델 서버가 죽었을 때 요청이 **22분** 매달리는 사고를 막을 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[21-01_LLM_애플리케이션_기초|21-01 LLM 기초]], [[07-02_RestClient|07-02 RestClient]] · 📌 기준 Spring AI 2.1 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: `ChatClient`는 LLM용 `RestClient`예요. 쓰는 법은 쉬워요. 어려운 건 이 HTTP 호출이 **느리고, 비싸고, 가끔 다른 답을 한다**는 걸 잊지 않는 거예요.

🗺 **지금 어디쯤?** `AI` › `21 Spring AI` › **ChatClient** — [[21-01_LLM_애플리케이션_기초|21-01]]에서 모델이 무엇인지 봤어요. 이제 스프링에서 직접 불러요. 이 파트의 나머지는 모두 이 `ChatClient`에 무언가를 끼우는 이야기예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **ChatModel** | 모델 회사 하나와 통신하는 부품 | 본사 상담실 직통 전화 |
| **ChatClient** | 그 전화를 편하게 쓰게 해 주는 도구 | 자주 하는 말이 적힌 전화 응대 카드 |
| **프롬프트** | 모델에게 보내는 메시지 묶음 | 물어볼 내용을 적은 쪽지 |
| **옵션** | 모델 이름, 온도, 최대 길이 | "짧게, 정확하게 답해 주세요" |
| **스트리밍** | 다 쓰기 전에 한 조각씩 받기 | 받아 적는 대로 보여 주기 |
| **멀티모달** | 글 말고 그림, 소리도 함께 보내기 | 영수증 사진을 같이 보내기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

모델 회사마다 요청 모양이 달라요.

```text
A사:  {"messages":[{"role":"system",…},{"role":"user",…}], "max_completion_tokens":100}
B사:  {"system":"…", "messages":[…], "max_tokens":100}
C사:  {"systemInstruction":{…}, "contents":[…], "generationConfig":{"maxOutputTokens":100}}
```

`RestClient`로 직접 부르면 이 차이가 업무 코드에 스며들어요. 회사를 바꾸거나 둘을 비교하려면 다시 짜야 하죠. 여기에 스트리밍, 재시도, 도구 호출, 대화 기록까지 붙이면 "메뉴 추천" 한 줄을 위한 코드가 수백 줄이 돼요.

스프링이 JDBC에서 했던 일을 다시 한 거예요. **공통된 모양**을 정하고, 차이는 드라이버(여기서는 `ChatModel` 구현)에 숨겼어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 본사에 전화 상담실이 있어요(모델). `ChatModel`은 직통 전화기예요. `ChatClient`는 전화기 옆의 **응대 카드**예요. "저는 강남점 직원이고요, 짧게 답해 주세요"(시스템 메시지와 기본 옵션)가 미리 적혀 있어서, 직원은 질문만 말하면 돼요. 상담 회사를 바꿔도 카드는 그대로예요.
>
> **비유와 실제가 다른 점**: 상담원은 아까 통화를 기억하지만 모델은 **아무것도 기억하지 못해요**. 매번 처음 거는 전화예요. 기억하게 만드는 방법은 [[21-08_대화_메모리|21-08]]에서 봐요. 그리고 상담료는 시간이 아니라 **주고받은 글자(토큰) 수**로 나와요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 두 층

```mermaid
flowchart TD
  A["내 코드"] --> C["ChatClient<br/>기본값 · 템플릿 · 어드바이저 · 객체 변환"]
  C --> M["ChatModel (인터페이스)"]
  M --> O["OpenAiChatModel"]
  M --> N["AnthropicChatModel"]
  M --> L["OllamaChatModel"]
  M --> G["GoogleGenAiChatModel …"]
```

| | ChatModel | ChatClient |
|---|---|---|
| 하는 일 | `Prompt`를 받아 `ChatResponse`를 줌 | 프롬프트를 조립하고, 답을 원하는 모양으로 바꿈 |
| 비슷한 것 | `DataSource` | `JdbcClient` |
| 어드바이저, 도구 자동 실행 | 없음 | 있음 |
| 언제 | 라이브러리를 만들 때 | **거의 언제나 이쪽** |

### 4.2 답은 글자만이 아니에요

`ChatResponse`에는 운영에 꼭 필요한 정보가 들어 있어요.

| 정보 | 왜 보나 |
|---|---|
| 토큰 사용량 | 곧 **돈**이에요. 입력과 출력의 단가가 달라요 |
| 끝난 이유 | 다 말하고 끝났는지, **길이 제한에 잘렸는지** |
| 모델 이름 | 별칭으로 불렀을 때 실제로 무엇이 답했는지 |

회사마다 끝난 이유를 다르게 불러요(`stop`, `end_turn`, `STOP`). Spring AI는 `FinishReasonCategory`로 묶어 줘요: `COMPLETED`, `TRUNCATED`, `TOOL_CALL`, `FILTERED`, `OTHER`, `UNSPECIFIED`.

### 4.3 옵션은 세 겹이에요

```text
application.yml의 기본값   →   ChatClient의 defaultOptions   →   요청의 options
```

여기에 함정이 있어요. 뒤의 둘은 **합쳐지지 않고 통째로 갈아 끼워져요**(5.3).

---

## 5. 🟡 코드로 보기

API 키 없이 따라 할 수 있게 내 컴퓨터에서 도는 모델(Ollama)로 실행했어요.

```bash
ollama pull qwen3.5:2b
```

```xml
<dependency>
  <groupId>org.springframework.ai</groupId>
  <artifactId>spring-ai-starter-model-ollama</artifactId>   <!-- 버전은 spring-ai-bom 2.1.1 -->
</dependency>
```

```yaml
spring.ai.ollama.chat: { model: "qwen3.5:2b", temperature: 0, think: false }
```

### 5.1 첫 호출 (실행 확인)

```java
@Service
class MenuAdvisor {
    private final ChatClient chatClient;

    MenuAdvisor(ChatClient.Builder builder) {                    // 자동 구성된 빌더. 주입할 때마다 새것
        this.chatClient = builder.defaultSystem("너는 카페 직원이야. 한국어로 한 문장만 답해.").build();
    }

    String recommend(String situation) {
        return chatClient.prompt().user(situation).call().content();
    }
}
```

글자 말고 전체를 받으면 이런 게 보여요.

```text
답: 비 오는 날은 차가운 빗방울이 입안까지 닿는 시원한 라떼가 가장 어울리죠.
3.5초  모델=qwen3.5:2b  끝난 이유=stop(COMPLETED)  입력 46  출력 28
```

작은 모델이라 답이 엉뚱하죠. 비 오는 날 시원한 라떼라니요. 문법은 멀쩡한데 뜻이 이상한 것, 이게 LLM을 쓸 때 늘 마주치는 모습이에요. **그럴듯함과 맞음은 달라요.**

### 5.2 회사를 바꿔도 코드는 그대로일까 (실행 확인)

Ollama는 OpenAI 방식의 주소도 열어 줘요. 스타터를 `spring-ai-starter-model-openai`로 바꾸고 같은 모델을 그쪽으로 불러 봤어요.

```yaml
spring.ai:
  model.chat: openai                            # 스타터가 둘 이상이면 하나를 골라요
  openai: { base-url: "http://localhost:11434/v1", api-key: none, chat.model: "qwen3.5:2b" }
```

자바 코드는 한 줄도 안 바꿨어요. 그런데 **60초가 지나도 답이 안 왔어요.** 같은 모델인데 왜일까요? 이쪽 길로 부르면 "생각하기"가 켜진 채였어요. `reasoning-effort: none`을 넣으니 4.1초에 같은 답이 왔어요.

이게 이식성의 진짜 모습이에요. **코드는 옮겨지지만 기본값과 성격은 안 옮겨져요.** 모델을 바꾸면 다시 시험해야 해요([[21-10_에이전트_평가_관측성|21-10]]).

| 회사 | 스타터 | 설정 접두사 |
|---|---|---|
| OpenAI와 호환 서버 | `spring-ai-starter-model-openai` | `spring.ai.openai.chat` |
| Anthropic | `spring-ai-starter-model-anthropic` | `spring.ai.anthropic.chat` |
| Google Gemini | `spring-ai-starter-model-google-genai` | `spring.ai.google.genai.chat` |
| Amazon Bedrock | `spring-ai-starter-model-bedrock-converse` | `spring.ai.bedrock.converse.chat` |
| Mistral AI | `spring-ai-starter-model-mistral-ai` | `spring.ai.mistralai.chat` |
| Ollama (내 컴퓨터) | `spring-ai-starter-model-ollama` | `spring.ai.ollama.chat` |

### 5.3 옵션을 하나만 바꾸려다 (실행 확인)

```java
ChatClient smart = builder
    .defaultOptions(ChatOptions.builder().model("qwen3.5:4b").temperature(0.7))
    .build();

smart.prompt("…").call().content();
smart.prompt("…").options(ChatOptions.builder().maxTokens(50)).call().content();   // 길이만 줄이고 싶었는데
```

```text
첫 번째  model=qwen3.5:4b  temperature=0.7  maxTokens=null
두 번째  model=qwen3.5:2b  temperature=0.0  maxTokens=50      ← 모델까지 바뀌었어요!
```

요청의 `options`가 `defaultOptions`를 **통째로 대신**하고, 빈 곳은 `application.yml` 값으로 채워져요. 비싼 모델을 쓰는 줄 알았는데 싼 모델이 답하고 있을 수 있어요(반대면 더 곤란하고요). 요청에서 옵션을 준다면 모델 이름도 함께 적어요.

### 5.4 스트리밍: 끝나는 시간은 같지만 (실행 확인)

```java
@GetMapping(value = "/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
Flux<Chunk> ask(@RequestParam String q) {
    return chatClient.prompt().user(q).stream().content().map(Chunk::new);
}
record Chunk(String text) {}
```

다섯 문장을 부탁했을 때예요.

| | 첫 글자까지 | 전체 |
|---|---|---|
| `call()` | 14.8초 | 14.8초 |
| `stream()` | **0.3초** | 13.8초 |

빨라진 게 아니에요. **기다리는 느낌**이 사라진 거예요. 사람이 읽을 답이면 스트리밍, 코드가 처리할 답(JSON)이면 `call()`이 맞아요. Spring MVC에서도 `Flux`를 돌려줄 수 있어요([[06-15_비동기_요청_처리|06-15]]).

### 5.5 생각하는 모드 (실행 확인)

"라떼 5000원 두 잔과 모카 5500원 한 잔이면 얼마야? 숫자만 답해."

| | 걸린 시간 | 출력 토큰 | 답 |
|---|---|---|---|
| 생각 끄기 | 1.4초 | 6 | **11000** (틀림) |
| 생각 켜기 | 26.5초 | 289 | **15500** (맞음) |

요즘 모델은 답하기 전에 혼자 풀이를 써 볼 수 있어요. 정확해지는 대신 **풀이도 출력 토큰**이라 시간과 돈이 48배 들었어요. 무엇보다, 이런 계산은 LLM에게 시키지 않는 게 정답이에요. 모델은 "라떼 2, 모카 1"만 알아내고 곱셈은 **자바가** 해야 해요. 그 방법이 [[21-03_프롬프트와_구조화_출력|21-03]]과 [[21-05_Tool_Calling|21-05]]예요.

풀이는 `response.getResult().getOutput().getReasoning()`으로 읽을 수 있어요. 손님에게 보여 줄 답과 섞이지 않아요.

### 5.6 그림 보내기 (실행 확인)

```java
String answer = chatClient.prompt()
    .user(u -> u.text("이 영수증의 합계 금액과 메뉴 이름을 알려 줘. 한국어로 짧게.")
                .media(MimeTypeUtils.IMAGE_PNG, new ClassPathResource("receipt.png")))
    .call().content();
```

```text
4.9초  합계 금액: 15,500 원 / 메뉴: 라떼, 모카
```

예전이라면 글자 인식 엔진과 양식 분석기가 필요했을 일이에요. 하지만 그림도 토큰으로 바뀌어 요금이 되고, 숫자를 잘못 읽을 수 있어요. 금액은 다시 확인하는 절차를 둬요.

> [!example] 🧪 직접 해보기
> `ChatOptions.builder().maxTokens(20)`으로 긴 글을 부탁해 보세요. 끝난 이유가 무엇으로 나오나요? 화면에 그대로 보여 주면 손님은 뭐라고 생각할까요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`call()`을 부르면 모델이 호출된다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 call이에요.
> ✅ **사실**: `call()`은 "동기로 하겠다"는 표시일 뿐이고, `content()`나 `chatResponse()`에서 실제로 나가요. 더 중요한 건 **부를 때마다 다시 나간다**는 거예요. 답을 `content()`로 받고 토큰 수를 보려고 `chatResponse()`를 또 부르면 요금이 두 배예요(실행 확인: 두 번 부르니 모델 호출 2번). `chatResponse()` 한 번으로 둘 다 꺼내요.

> [!failure] ❌ 오해 2: "온도를 0으로 하면 늘 같은 답이 나온다"
> **왜 그렇게 생각하기 쉬울까?** 무작위를 껐으니까요.
> ✅ **사실**: 흔들림이 크게 줄 뿐 약속은 아니에요. 서버가 바뀌거나 모델이 조용히 업데이트되면 답이 달라져요. 게다가 일부 최신 모델은 온도 설정 자체를 받지 않아요. 답 문장을 그대로 비교하는 테스트는 쓰지 않아요.

> [!failure] ❌ 오해 3: "큰 모델을 쓰면 해결된다"
> **왜 그렇게 생각하기 쉬울까?** 정말로 더 똑똑하니까요.
> ✅ **사실**: 우리 가게의 오늘 재고는 아무리 큰 모델도 몰라요. 모르는 걸 **알려 주는 것**([[21-06_RAG_기초|21-06 RAG]])과 **조회하게 하는 것**([[21-05_Tool_Calling|21-05 도구]])이 먼저예요. 모델 크기는 그다음이에요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 모델 서버가 죽자 톰캣 스레드가 모두 묶였다
> **증상**: 모델 서버를 껐는데 오류가 안 나요. 요청이 그냥 매달려 있고, 몇 분 뒤 상관없는 API까지 멈춰요.
> **원인**: `spring.ai.retry`의 기본값이 **재시도 10번, 간격은 2초부터 5배씩, 최대 3분**이에요. 로그로 확인한 간격은 2초, 10초, 50초, 180초였어요. 끝까지 가면 **약 22분**이에요. 밤새 도는 작업용으로는 좋은 값이지만 손님이 기다리는 요청에는 재앙이에요.
> **해결**: 온라인 요청은 짧게 포기해요.
> ```yaml
> spring.ai.retry: { max-attempts: 2, backoff.initial-interval: 500ms, backoff.multiplier: 2 }
> ```
> 단, 이 설정은 Ollama, Mistral, DeepSeek 등 **스프링이 직접 통신하는 것에만** 먹혀요. OpenAI와 Anthropic은 회사 SDK가 재시도해서 `spring.ai.openai.max-retries`(기본 3), `spring.ai.anthropic.max-retries`(기본 2)로 따로 정해요.

> [!warning] ⚠️ 함정 2: 대답 없는 서버를 영원히 기다린다
> **증상**: 연결은 됐는데 응답이 없어요. 40초를 기다려도 끊기지 않았어요(실행 확인).
> **원인**: Ollama처럼 `RestClient`를 쓰는 모델은 읽기 제한 시간이 기본으로 없어요. OpenAI와 Anthropic 모듈은 60초예요.
> **해결**: `spring.http.clients.read-timeout`을 정해요. 3초로 하니 3.4초에 끊겼어요. 단, 이 값은 앱의 다른 HTTP 호출에도 적용돼요. 모델 호출은 길어서 30~60초가 필요할 수 있으니 **따로 정한 `RestClient.Builder`**를 주는 게 좋아요.

> [!warning] ⚠️ 함정 3: 잘린 답을 그대로 보여 준다
> **증상**: "우리 카페는 2015년에 개업한 작은 공간이지만, 그 안에 담긴" 하고 끝나요.
> **원인**: `maxTokens`에 걸렸어요. 예외가 나지 않아요.
> **해결**: `getFinishReasonCategory()`가 `TRUNCATED`인지 봐요. 길이를 줄이는 올바른 방법은 "두 문장으로 답해"라고 **말하는 것**이고, `maxTokens`는 요금 폭탄을 막는 안전벨트예요.

> [!warning] ⚠️ 함정 4: 모델이 바뀐 걸 아무도 모른다
> **증상**: 배포도 안 했는데 어느 날부터 답의 말투와 길이가 달라졌어요.
> **원인**: 모델 이름에 최신을 가리키는 별칭을 썼어요.
> **해결**: 날짜나 버전이 붙은 이름으로 **고정**하고, 올릴 때는 평가를 돌려 봐요. 라이브러리 버전 관리와 똑같아요.

**베스트 프랙티스**: `ChatClient`는 용도마다 하나씩 빈으로 · 시스템 메시지는 파일로 빼기 · 토큰 수와 시간은 처음부터 기록 · 사람이 읽을 답은 스트리밍 · 가상 스레드를 켜서 오래 걸리는 호출이 플랫폼 스레드를 붙잡지 않게([[01-08_가상_스레드|01-08]]) · 사용자별 호출 수 제한

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `content()`마다 다시 부르는 이유 (펼치기)
> ```java
> public @Nullable ChatResponse chatResponse() {
>     return doGetObservableChatClientResponse(this.request).chatResponse();
> }
> public @Nullable String content() {
>     ChatResponse chatResponse = doGetObservableChatClientResponse(this.request).chatResponse();
>     …
> ```
> `CallResponseSpec`은 결과를 담은 상자가 아니라 **요청을 담은 상자**예요. 어디에도 저장하지 않아요. `Stream`이나 `Flux`처럼 "끝 연산을 부를 때 실행"이라고 생각하면 돼요.
>
> 📁 `spring-ai-client-chat/.../DefaultChatClient.java`

> [!info]- 🔬 소스 코드로 확인 2 — 메시지가 쌓이는 순서 (펼치기)
> `DefaultChatClientUtils`에 주석으로 적혀 있어요.
> ```java
> // System Text => First in the list
> // Messages    => In the middle of the list
> // User Text   => Last in the list
> ```
> `messages(...)`로 넣은 지난 대화가 가운데, 이번 질문이 맨 뒤예요. 그리고 템플릿 치환은 **변수를 줬을 때만** 일어나요(`if (!CollectionUtils.isEmpty(inputRequest.getUserParams()))`). 그래서 손님이 `{"menu":"latte"}`처럼 중괄호가 든 글을 보내도 `user(text)`는 안전해요. 변수를 함께 쓸 때의 위험은 [[21-03_프롬프트와_구조화_출력|21-03]]에서 다뤄요.
>
> 📁 `spring-ai-client-chat/.../DefaultChatClientUtils.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 버전 | 기반 | 바뀐 것 |
> |---|---|---|
> | 1.0 · 1.1 (2025) | Boot 3.4~3.5 | 첫 정식 버전. `ChatClient`와 어드바이저 |
> | 2.0 (2026) | Boot 4.1 | 옵션이 불변 객체로. 도구 실행 반복이 모델에서 어드바이저로([[21-05_Tool_Calling\|21-05]]) |
> | **2.1** | **Boot 4.2** | 메시지가 글, 생각, 도구 호출, 그림의 **순서 있는 조각**으로. `getReasoning()`. 끝난 이유 분류. OpenAI Responses API. 고르기 전용 `DecisionModel` |

> [!quote] 📜 설계 이야기 — 공통분모와 특기 사이
> 추상화의 오래된 고민이에요. 공통된 것만 담으면 각 회사의 좋은 기능을 못 쓰고, 다 담으면 추상화가 아니에요. Spring AI의 답은 두 겹이에요. `ChatOptions`에는 모두가 가진 것(모델, 온도, 길이)만, `OpenAiChatOptions` 같은 클래스에는 특기까지. JPA에서 표준 애노테이션과 하이버네이트 전용 애노테이션을 골라 쓰던 것과 같아요. **전용 옵션을 쓴 곳만 모아 두면** 옮길 때 볼 곳이 분명해져요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `ChatModel`은 회사별 드라이버, `ChatClient`는 그걸 쓰는 편한 도구.
> - `content()`를 부를 때마다 요금이 나가요. 여러 정보가 필요하면 `chatResponse()` 한 번.
> - 요청의 `options`는 기본 옵션을 합치지 않고 **대신해요**.
> - 스트리밍은 첫 글자를 14.8초에서 0.3초로 당겨요. 전체 시간은 그대로예요.
> - 생각하는 모드는 정확하고 느리고 비싸요. 계산은 자바에게.
> - 기본 재시도는 22분까지 매달려요. 꼭 줄여요.
> - 🔑 **한 문장 암기**: "**LLM 호출은 느리고 비싸고 흔들리는 HTTP 호출이다. RestClient에 쓰던 조심을 두 배로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[21-01_LLM_애플리케이션_기초|21-01 LLM 기초]], [[07-04_클라이언트_실전_설정|07-04 타임아웃과 재시도]], [[15-03_Mono와_Flux|15-03 Mono와 Flux]]
- 이 장과 이어지는 개념: [[21-03_프롬프트와_구조화_출력|21-03 프롬프트와 구조화 출력]], [[21-04_Advisors|21-04 Advisors]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 아래 코드는 모델을 몇 번 부를까요?
```java
var answer = chatClient.prompt("오늘의 추천은?").call();
log.info("답: {}", answer.content());
log.info("토큰: {}", answer.chatResponse().getMetadata().getUsage());
return answer.content();
```

> [!success]- 정답과 해설
> **세 번**이에요. 로그에 찍힌 답, 토큰 수를 센 답, 손님이 받은 답이 **서로 다른 답**일 수도 있어요. 디버깅할 때 가장 헷갈리는 상황이죠. `ChatResponse response = ….call().chatResponse();`로 한 번 받아 나눠 써요.

**문제 2. (설계)** 손님 리뷰 하루 3만 건을 긍정과 부정으로 나누려고 해요. 실시간 챗봇도 같은 앱에 있어요. `ChatClient`를 어떻게 나누고, 옵션과 재시도는 어떻게 다르게 둘까요?

> [!success]- 정답과 해설
> 빈을 두 개 만들어요. 리뷰 분류는 작고 싼 모델, 온도 0, 아주 짧은 `maxTokens`, 생각 끄기, 재시도는 길게(밤에 돌면 22분도 괜찮아요). 챗봇은 더 좋은 모델, 스트리밍, 짧은 제한 시간과 적은 재시도예요. 리뷰는 정해진 답 중에서 고르는 일이라 2.1의 `DecisionModel`이나 구조화 출력([[21-03_프롬프트와_구조화_출력|21-03]])도 후보예요. 두 작업의 **토큰 사용량을 따로 기록**해야 어디서 돈이 나가는지 보여요.

**문제 3. (디버깅)** 개발 환경에서는 잘 되던 챗봇이 운영에서 가끔 60초를 꽉 채우고 실패해요. 모델은 같고 회사 게이트웨이 주소만 달라요. 무엇부터 볼까요?

> [!success]- 정답과 해설
> 5.2에서 본 것처럼 **같은 모델도 통로가 바뀌면 기본값이 달라져요**. 응답의 출력 토큰 수와 `getReasoning()`을 찍어 생각하는 모드가 켜졌는지 봐요. 그다음 게이트웨이의 제한 시간과 스트리밍 지원(응답을 모아서 보내는 프록시는 첫 글자를 늦춰요)을 확인해요. 재시도가 게이트웨이와 SDK 양쪽에 있으면 실패할 때 몇 배로 길어지는 것도 의심해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring AI의 ChatModel과 ChatClient는 어떻게 다른가요?
> ChatModel은 제공자별 통신을 추상화한 저수준 인터페이스이고, ChatClient는 그 위에서 프롬프트 조립, 기본값, 어드바이저, 도구 실행, 객체 변환을 제공하는 플루언트 API입니다. 애플리케이션 코드는 보통 ChatClient를 사용합니다.
> ↳ **꼬리 질문**: 제공자를 바꾸면 코드가 그대로 동작하나요? → 공통 API를 쓴 코드는 컴파일되고 실행되지만, 기본 옵션과 추론 모드, 토큰 계산, 답변 성향이 다르므로 설정을 점검하고 평가를 다시 수행해야 합니다.

> [!question]- Q. LLM 호출을 운영 환경에 넣을 때 무엇을 설정해야 하나요?
> 연결과 읽기 제한 시간, 재시도 횟수와 간격, 최대 출력 토큰을 정하고 호출 수와 토큰 사용량을 기록합니다. 기본 재시도는 배치에 맞춘 긴 값일 수 있어 온라인 요청에서는 줄여야 합니다. 장애 시 대체 응답도 준비합니다.

> [!question]- Q. 스트리밍 응답은 언제 사용하나요?
> 사람이 읽는 긴 답변에서 첫 토큰까지의 체감 시간을 줄일 때 사용합니다. 전체 시간은 줄지 않습니다. JSON처럼 완성돼야 처리할 수 있는 응답이나, 전송 전에 검사해야 하는 응답에는 적합하지 않습니다.

> [!question]- Q. 응답이 정상적으로 완료됐는지 어떻게 확인하나요?
> 응답 메타데이터의 종료 이유를 확인합니다. 길이 제한으로 잘렸거나 안전 필터에 걸린 경우에도 예외가 나지 않을 수 있으므로, 완료가 아닌 경우를 따로 처리합니다.

---

## ✅ 셀프 체크

- [ ] 모델 호출의 제한 시간과 재시도 횟수를 직접 정했다
- [ ] 토큰 사용량과 걸린 시간을 기록한다
- [ ] 요청에서 `options`를 쓰는 곳에 모델 이름도 있다
- [ ] 답이 잘렸을 때의 처리가 있다
- [ ] 모델 버전을 고정했다

## 📚 참고 자료

- [Spring AI: ChatClient](https://docs.spring.io/spring-ai/reference/chatclient/index.html) · [Retry](https://docs.spring.io/spring-ai/reference/resilience/retry.html) · [모델 비교표](https://docs.spring.io/spring-ai/reference/integrations/models/comparison.html) · [2.1 업그레이드 노트](https://docs.spring.io/spring-ai/reference/upgrading/spring-ai-2-1.html)
- 소스 대조: `spring-ai-client-chat` 2.1.1 — `DefaultChatClient`, `DefaultChatClientUtils` · `spring-ai-retry` 2.1.1 — `RetryUtils`
- 실행 확인: Qwen3.5 2B(Q4)를 CPU 4개에서 실행. 두 모듈로 같은 질문, 옵션 교체, 스트리밍과 SSE, 생각 켜기와 끄기, 영수증 그림, 호출 횟수, 잘린 답, 죽은 서버의 재시도 간격 네 번, 응답 없는 서버. 시간은 이 환경의 값이에요
- 실행하지 않은 것: OpenAI, Anthropic, Google 등 유료 API, `DecisionModel`, 소리 입력. 22분은 확인한 간격(2, 10, 50, 180초)과 최대 간격 설정으로 계산한 값이에요

---

⬅️ 이전: [[21-01_LLM_애플리케이션_기초|21-01 LLM 애플리케이션 기초]] · 🗺 [[21-00_Spring_AI_개요|파트 지도]] · ➡️ 다음: [[21-03_프롬프트와_구조화_출력|21-03 프롬프트 템플릿과 구조화 출력]]
