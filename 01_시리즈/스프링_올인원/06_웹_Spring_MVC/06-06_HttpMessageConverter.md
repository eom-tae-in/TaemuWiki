---
id: "06-06"
title: "HttpMessageConverter와 콘텐츠 협상"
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

# 06-06. HttpMessageConverter와 콘텐츠 협상

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 객체가 JSON으로, JSON이 객체로 바뀌는 지점은 정확히 어디일까?
>
> 이 장을 마치면,
> - `HttpMessageConverter`의 네 메서드와 Boot 4.1의 기본 컨버터 목록·순서를 **설명할 수 있어요**
> - `Content-Type`·`Accept`·`produces`로 컨버터가 골라지는 과정을 따라가 406·415를 **진단할 수 있어요**
> - 문자열 반환이 `text/plain`이 되는 이유를 말하고 String 함정을 **피할 수 있어요**
> - Boot 4의 커스터마이저(Framework 7 `HttpMessageConverters` 빌더)로 CSV 컨버터를 원하는 자리에 **등록할 수 있어요**
> - `RequestBodyAdvice`·`ResponseBodyAdvice`로 변환 앞뒤에 **끼어들 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]], [[06-05_ArgumentResolver와_ReturnValueHandler|06-05 ArgumentResolver]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `@RequestBody`·`@ResponseBody`·`ResponseEntity`의 본문은 HandlerAdapter 안에서 **컨버터 목록을 앞에서부터 물어** 바뀌어요. 읽을 땐 `Content-Type`, 쓸 땐 `Accept`(와 `produces`)로 형식을 정하고, "이 타입을 이 형식으로 할 수 있니?"에 처음 "예"라고 한 컨버터가 변환해요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **HttpMessageConverter와 콘텐츠 협상** — 앞 장에서 파라미터·반환값마다 담당 처리기가 손을 드는 구조를 봤어요. 이 장에서는 그중 **본문**을 맡은 처리기가 부르는 통역사들을 열어 보고, 다음 장에서는 가장 바쁜 통역사인 **Jackson 3**의 설정을 다뤄요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **본문(body)** | 헤더 뒤에 오는 데이터 덩어리. JSON·XML·CSV·이미지 바이트 등 |
| **HttpMessageConverter** | HTTP 본문 ↔ 자바 객체를 바꾸는 **변환기**. 형식마다 하나씩 있어요 |
| **미디어 타입(media type)** | 본문 형식의 이름. `type/subtype` 모양이에요(`application/json`, `text/csv`). `*/*`는 "아무거나", `text/*`는 "text 계열 아무거나" |
| **Content-Type** | "이 본문은 이 형식이에요"라는 헤더. 요청이면 클라이언트가, 응답이면 서버가 붙여요 |
| **Accept** | 요청에 붙는 "이 형식으로 주세요" 목록. `q=0.9` 같은 **품질 값**으로 우선순위를 매겨요(생략하면 1) |
| **콘텐츠 협상(content negotiation)** | 서버가 줄 수 있는 형식과 클라이언트가 원하는 형식 중 **하나를 고르는** 과정 |
| **406 / 415** | Not Acceptable: 원하는 형식으로 **줄 수 없음** / Unsupported Media Type: 보낸 형식을 **읽을 수 없음** |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 메뉴 API를 서블릿으로 짜던 때예요. 앱은 JSON을, 제휴 POS는 XML을, 점장님은 엑셀에 붙일 CSV를 원했어요.

```java
// 서블릿 시절 — 메뉴 등록 (읽기용 예시)
protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
    if (!req.getContentType().startsWith("application/json")) {  // ① 형식 검사를 손으로
        resp.sendError(415); return;
    }
    Menu menu = objectMapper.readValue(req.getReader(), Menu.class);  // ② 읽기
    String accept = req.getHeader("Accept");  // ③ 응답 형식 고르기
    if (accept != null && accept.contains("xml")) {
        resp.setContentType("application/xml");
        xmlMapper.writeValue(resp.getWriter(), menu);
    } else { /* JSON도 같은 식으로 */ }
}
```

① `Content-Type`이 없으면 NPE예요. 이런 방어 코드가 서블릿마다 반복됐어요.
② 매퍼 설정이 서블릿마다 흩어져서, 날짜 형식 하나 바꾸려면 모든 곳을 고쳐야 했어요.
③ `contains("xml")`은 `application/json, text/xml;q=0.1`처럼 XML을 **가장 덜 원하는** 요청에도 걸려요. 품질 값·와일드카드를 제대로 해석하는 코드는 길고, CSV를 추가하려면 **모든 서블릿**에 `else if`를 넣어야 했어요.

**해결 아이디어**: 형식별 변환기를 **목록**으로 한곳에 등록하고, 프레임워크가 헤더를 해석해 맞는 변환기를 고르게 하자. 컨트롤러는 객체만 받고 객체만 돌려주고, 새 형식은 변환기 하나를 목록에 넣는 일이 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카운터 뒤 대기실에 **통역사**(`HttpMessageConverter`)들이 순서대로 앉아 있어요. 바이트·문자열·파일·폼·JSON·XML 담당… 주문서가 오면 준비물 담당(`@RequestBody` 처리기)이 겉봉의 "작성 언어"(`Content-Type`)를 보고 **앞자리부터** "이 주문서 읽을 수 있어요?"라고 물어요. 처음 "네" 한 통역사가 번역해요.
>
> 음료를 낼 때는 손님의 "받고 싶은 언어 목록"(`Accept`)과 매장이 할 수 있는 언어를 맞춰 **하나를 고르고**, 그 언어를 하는 첫 통역사가 영수증을 써요. 아무도 그 언어를 못 하면 "그 언어로는 못 드려요"(406), 주문서를 아무도 못 읽으면 "그 주문서는 못 받아요"(415)예요.
>
> **비유와 실제가 다른 점**: 사람 통역사는 더 잘하는 사람이 나서지만, 컨버터는 **앉은 순서**와 예/아니오만으로 기계적으로 골라져요. 그래서 "문자열이면 어떤 언어든 할게요"라는 문자열 통역사가 앞자리라서 문자열을 가로채요(4.5). 손님이 언어를 안 정하면(`Accept: */*`) **앞자리 통역사의 언어**로 답해요(함정 1).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 인터페이스 — 묻는 메서드 둘, 하는 메서드 둘

```java
public interface HttpMessageConverter<T> {
    boolean canRead(Class<?> clazz, @Nullable MediaType mediaType);  // 이 타입을 이 형식에서 읽을 수 있니?
    boolean canWrite(Class<?> clazz, @Nullable MediaType mediaType);  // 이 타입을 이 형식으로 쓸 수 있니?
    List<MediaType> getSupportedMediaTypes();  // 내가 다루는 형식 목록
    T read(Class<? extends T> clazz, HttpInputMessage inputMessage);  // 본문 → 객체
    void write(T t, @Nullable MediaType contentType, HttpOutputMessage outputMessage); // 객체 → 본문
}
// Framework 7.0.9 소스에서 throws 선언과 default 메서드를 줄였어요
```

`HttpInputMessage`·`HttpOutputMessage`는 "헤더 + 본문 스트림"만 가진 추상화라서, 서블릿을 모르는 `RestClient`도 **같은 컨버터**를 써요([[07-02_RestClient|07-02]]). `List<Menu>`처럼 제네릭까지 보는 컨버터는 `GenericHttpMessageConverter`(3.2)나 `SmartHttpMessageConverter`(6.2, Jackson 3 컨버터)를 구현해요.

### 4.2 어디서 불리나 — HandlerAdapter 안의 두 처리기

```mermaid
flowchart LR
    DS["DispatcherServlet"] --> HA["RequestMappingHandlerAdapter"]
    HA -->|"@RequestBody · HttpEntity 인자"| R["읽기<br>Content-Type으로 선택"]
    HA -->|"@ResponseBody · ResponseEntity 반환"| W["쓰기<br>Accept · produces로 협상"]
    R --> L["컨버터 목록<br>앞에서부터 canRead / canWrite"]
    W --> L
    R -.->|"읽기 앞뒤"| RA["RequestBodyAdvice"]
    W -.->|"쓰기 직전"| WA["ResponseBodyAdvice"]
```

| 선언 | 담당 처리기 | 하는 일 |
|---|---|---|
| `@RequestBody Menu menu` | `RequestResponseBodyMethodProcessor` | 본문 읽기 (+ `@Valid` 검증) |
| `@ResponseBody`·`@RestController`의 반환값 | 같은 클래스 | 본문 쓰기 |
| `HttpEntity<T>`·`RequestEntity<T>` 인자 | `HttpEntityMethodProcessor` | 헤더 + 본문 읽기 |
| `ResponseEntity<T>`·`ProblemDetail` 반환 | 같은 클래스 | 상태·헤더 + 본문 쓰기 |

두 처리기는 같은 부모 `AbstractMessageConverterMethodProcessor`의 읽기·쓰기 메서드를 써서 **협상 규칙이 같아요**. 멀티파트의 `@RequestPart`도 파트마다 같은 컨버터를 써요. 쓰기는 HandlerAdapter **안에서** 끝나서 뷰 렌더링이 없고([[06-02_DispatcherServlet_흐름|06-02]]), 인터셉터의 `postHandle`은 본문을 바꾸기에 늦어요.

### 4.3 읽기 — Content-Type 하나로 고른다

1. 요청 `Content-Type`을 읽어요(없으면 `application/octet-stream`으로 가정).
2. 목록 앞에서부터 `canRead(파라미터 타입, Content-Type)`이 처음 `true`인 컨버터를 골라요.
3. `RequestBodyAdvice#beforeBodyRead` → `read()` → `afterBodyRead` 순으로 객체를 만들어요.
4. 아무도 못 읽으면 **415** `HttpMediaTypeNotSupportedException`이고, 응답 `Accept` 헤더에 읽을 수 있는 형식을 담아요.

골랐는데 `read()`가 실패하면(깨진 JSON) **400**이에요([[06-04_요청_데이터_받기|06-04]] 5.3). 415는 "통역사가 없음", 400은 "내용이 엉망"이에요.

### 4.4 쓰기 — 콘텐츠 협상 다섯 단계

1. **이미 정했나?** — `ResponseEntity.contentType(...)` 등으로 응답 `Content-Type`이 정해져 있으면 협상을 건너뛰어요.
2. **원하는 것(acceptable)** — `ContentNegotiationManager`가 뽑아요. 기본은 `Accept` 헤더만 보고, 없으면 `*/*`예요.
3. **줄 수 있는 것(producible)** — `produces`가 있으면 그것, 없으면 이 반환값을 `canWrite`할 수 있는 컨버터들의 형식을 **목록 순서대로** 모아요.
4. **교집합 → 정렬 → 선택** — 호환되는 쌍을 품질 값·구체성으로 정렬해 첫 **구체적인** 타입을 골라요. 교집합이 비면 **406** `HttpMediaTypeNotAcceptableException`이에요.
5. **쓰기** — 그 타입으로 `canWrite`하는 첫 컨버터가 `ResponseBodyAdvice#beforeBodyWrite`를 거쳐 `write()`해요.

정렬은 품질 값과 구체성만 봐요. `text/csv`와 `application/json`처럼 **종류만 다른** 타입은 순서가 그대로라서, `Accept: */*`(curl 기본값)에는 **목록 앞쪽 컨버터의 형식**이 이겨요.

> [!info]- 💡 잠깐, `Accept` 말고 다른 협상 방법은?
> `ContentNegotiationManager`는 **전략** 목록을 차례로 물어요. 기본은 `HeaderContentNegotiationStrategy`(Accept) 하나예요. Boot의 `spring.mvc.contentnegotiation.favor-parameter=true`는 `?format=xml` 같은 **쿼리 파라미터 전략**을 앞에(새 이름은 `media-types.csv=text/csv`), `default-content-types`는 `Accept`가 없거나 `*/*`일 때의 **기본 형식** 전략을 뒤에 붙여요. 확장자 전략(`/menus.json`)은 7.0에서 삭제됐어요([[06-03_핸들러_매핑과_RequestMapping|06-03]]).

### 4.5 기본 컨버터 목록과 순서 — 그리고 String 함정

Boot 4.1.1 + `jackson-dataformat-xml` 앱에서 실제 목록을 찍은 결과예요(5.1).

| # | 컨버터 | 형식 | 맡는 타입 |
|:-:|---|---|---|
| 0 | `ByteArrayHttpMessageConverter` | `application/octet-stream`, `*/*` | `byte[]` |
| 1 | `StringHttpMessageConverter` | `text/plain`, `*/*` | `String` (Boot는 UTF-8) |
| 2 | `ResourceHttpMessageConverter` | `*/*` | `Resource` (협상 결과가 와일드카드일 때만 확장자로 형식 추정. JSON 컨버터가 있으면 `Accept: */*`에 `application/json`이 붙을 수 있어 [[06-13_파일_업로드와_다운로드\|06-13]]처럼 `contentType`을 직접 정해요) |
| 3 | `ResourceRegionHttpMessageConverter` | `*/*` | `Range` 요청의 부분 응답(206) |
| 4 | `AllEncompassingFormHttpMessageConverter` | 폼, `multipart/*` | `MultiValueMap` |
| 5 | `JacksonJsonHttpMessageConverter` | `application/json`, `application/*+json` | 거의 모든 객체 |
| 6 | `JacksonXmlHttpMessageConverter` | `application/xml`, `text/xml`, `application/*+xml` | 거의 모든 객체 (의존성이 있을 때만) |

JSON은 Jackson 3 → Jackson 2 → Gson → JSON-B 중 **처음 발견한 하나**이고, 그 매퍼 설정(날짜·null·`spring.jackson.*`)은 [[06-07_JSON과_Jackson_3|06-07]]에서 다뤄요. Kotlin Serialization이 있으면 JSON 앞에 `KotlinSerializationJsonHttpMessageConverter`가 서는데, 다른 JSON 라이브러리와 함께면 `@Serializable` 타입만 맡아요. Smile·CBOR·YAML 등도 라이브러리가 있으면 JSON 뒤에 붙어요. `Resource`·`Range` 응답은 [[06-13_파일_업로드와_다운로드|06-13]]에서 다뤄요.

**문자열 반환이 JSON이 아닌 이유**: 반환값이 `CharSequence`면 `String`으로 보고 협상해요. 줄 수 있는 형식은 1번(`text/plain`, `*/*`)이 5번(`application/json`)보다 먼저 모이니 `Accept: */*`면 `text/plain`이에요. `Accept: application/json`이어도 5단계에서 `*/*`를 지원하는 1번이 먼저 "네"라고 해서, **따옴표 없는 원문**이 `application/json`으로 나가요(오해 1).

---

## 5. 🟡 코드로 보기

> Boot 4.1.1(JDK 21)에 `spring-boot-starter-webmvc`와 `tools.jackson.dataformat:jackson-dataformat-xml`을 넣고 띄워 `curl`로 보낸 **실제 응답**이에요. `package`·`import`는 생략했고, 응답은 상태·주요 헤더·본문만 남겼어요.

### 5.1 최소 예제 — 목록 찍기와 Accept별 응답

```java
record Menu(String name, int price) {}
record MenuBoard(List<Menu> menus) {}  // 메뉴판

@SpringBootApplication
public class CafeApp {
    public static void main(String[] args) { SpringApplication.run(CafeApp.class, args); }

    @Bean
    ApplicationRunner printConverters(RequestMappingHandlerAdapter adapter) {  // ① 실제 목록
        return args -> {
            int i = 0;
            for (HttpMessageConverter<?> c : adapter.getMessageConverters()) {
                System.out.printf("%2d %-38s %s%n", i++, c.getClass().getSimpleName(), c.getSupportedMediaTypes());
            }
        };
    }
}

@RestController
@RequestMapping("/menus")
class MenuController {
    private final List<Menu> menus = List.of(new Menu("아메리카노", 4500), new Menu("라떼", 5000));

    @GetMapping
    MenuBoard board() { return new MenuBoard(menus); }  // ② 형식은 협상으로

    @GetMapping("/greeting")
    String greeting() { return "어서 오세요"; }  // ③ 문자열

    @GetMapping(path = "/greeting-json", produces = "application/json")
    String greetingJson() { return "어서 오세요"; }  // ④ produces를 줘도?
}
```

```text
 0 ByteArrayHttpMessageConverter          [application/octet-stream, */*]
 1 StringHttpMessageConverter             [text/plain, */*]
 …  (4.5 표의 2~5번)
 6 JacksonXmlHttpMessageConverter         [application/xml;charset=UTF-8, text/xml;charset=UTF-8, application/*+xml;charset=UTF-8]

GET /menus                          → 200 application/json  {"menus":[{"name":"아메리카노","price":4500},{"name":"라떼","price":5000}]}
GET /menus  Accept: application/xml → 200 application/xml;charset=UTF-8  <MenuBoard><menus><menus><name>아메리카노</name>…
GET /menus  Accept: application/json;q=0.5, application/xml → 200 application/xml;charset=UTF-8
GET /menus  Accept: application/pdf → 406  응답 헤더 Accept: application/json, application/*+json, application/xml;charset=UTF-8, …
GET /menus/greeting                 → 200 text/plain;charset=UTF-8  어서 오세요
GET /menus/greeting  Accept: application/json → 200 application/json  어서 오세요   ← 따옴표 없음
GET /menus/greeting-json            → 200 application/json  어서 오세요
```

① 핸들러 어댑터가 실제로 쓰는 목록이에요. 설정을 바꾼 뒤 이걸로 확인해요.
② `Accept`만으로 JSON·XML을 오가요. `q=0.5`로 JSON을 낮추니 XML이에요. `application/pdf`는 아무도 못 써서 406이고, 로그엔 `HttpMediaTypeNotAcceptableException: No acceptable representation`이 남아요.
③④ 4.5의 String 함정이에요. `produces`는 '줄 수 있는 것'만 정할 뿐, 5단계의 첫 "네"는 여전히 문자열 컨버터예요.

### 5.2 실무 예제 — CSV 메뉴판 컨버터

점장님은 메뉴판을 CSV로 받고, 고친 CSV를 다시 올려요. 컨트롤러는 두고 **컨버터만** 추가해요.

```java
class MenuBoardCsvConverter extends AbstractHttpMessageConverter<MenuBoard> {
    static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    MenuBoardCsvConverter() { super(TEXT_CSV); }  // ① 다루는 형식

    @Override
    protected boolean supports(Class<?> clazz) { return MenuBoard.class == clazz; } // ② 다루는 타입

    @Override
    protected MenuBoard readInternal(Class<? extends MenuBoard> clazz, HttpInputMessage input) throws IOException {
        String csv = StreamUtils.copyToString(input.getBody(), StandardCharsets.UTF_8);
        try {
            List<Menu> menus = csv.lines().skip(1)  // 첫 줄은 머리글
                    .filter(line -> !line.isBlank())
                    .map(line -> line.split(","))
                    .map(c -> new Menu(c[0].strip(), Integer.parseInt(c[1].strip())))
                    .toList();
            return new MenuBoard(menus);
        } catch (RuntimeException ex) {
            throw new HttpMessageNotReadableException("CSV 형식 오류: " + ex.getMessage(), ex, input); // ③
        }
    }

    @Override
    protected void writeInternal(MenuBoard board, HttpOutputMessage output) throws IOException {
        StringBuilder csv = new StringBuilder("name,price\n");
        board.menus().forEach(m -> csv.append(m.name()).append(',').append(m.price()).append('\n'));
        output.getBody().write(csv.toString().getBytes(StandardCharsets.UTF_8));
    }
}

// 설정 클래스에
@Bean
ServerHttpMessageConvertersCustomizer csvConverter() {  // ④ Boot 4의 등록 지점
    return builder -> builder.configureMessageConvertersList(
            converters -> converters.add(new MenuBoardCsvConverter()));  // ⑤ 목록 맨 뒤에
}

// MenuController에 추가 (POST /menus는 @RequestBody Menu를 그대로 돌려줘요)
@GetMapping("/export")
ResponseEntity<MenuBoard> export() {  // ⑥ 형식을 못 박은 다운로드
    return ResponseEntity.ok()
            .contentType(MenuBoardCsvConverter.TEXT_CSV)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"menu.csv\"")
            .body(new MenuBoard(menus));
}

@PostMapping("/board")
MenuBoard upload(@RequestBody MenuBoard board) { return board; }  // ⑦ CSV든 JSON이든
```

```text
 7 MenuBoardCsvConverter                  [text/csv;charset=UTF-8]   ← 목록 맨 뒤

GET  /menus                     → 200 application/json  {"menus":[…]}
GET  /menus    Accept: text/csv → 200 text/csv;charset=UTF-8  name,price⏎아메리카노,4500⏎라떼,5000
GET  /menus/0  Accept: text/csv → 406
GET  /menus/export  Accept: application/json → 200 text/csv;charset=UTF-8 (+ Content-Disposition)
POST /menus/board  (text/csv) name,price⏎모카,5500⏎콜드브루,4800
     → 200 application/json  {"menus":[{"name":"모카","price":5500},{"name":"콜드브루","price":4800}]}
POST /menus/board  (text/csv) name,price⏎모카,비쌈
     → 400  WARN … HttpMessageNotReadableException: CSV 형식 오류: For input string: "비쌈"
POST /menus  (text/plain) latte → 415  응답 헤더 Accept: application/json, application/xml;charset=UTF-8, …
```

①② 형식은 생성자로, 타입은 `supports()`로 알려 주면 `canRead`·`canWrite`는 부모가 해요. `List<Menu>` 대신 **전용 타입**(`MenuBoard`)을 쓰면 제네릭 타입 소거 걱정 없이 정확히 골라져요. `Menu` 하나(`/menus/0`)는 대상이 아니라 406이에요.
③ 파싱 실패를 `HttpMessageNotReadableException`으로 바꿔야 **400**이에요. 그냥 던지면 500이에요(연습 문제 2).
④⑤ Boot 4의 커스터마이저 빈은 Framework의 `ServerBuilder`를 받아요. `configureMessageConvertersList`(7.0.3)로 **맨 뒤**에 붙여서 `*/*`는 여전히 JSON이에요(앞에 넣으면 함정 1).
⑥ `Content-Type`을 미리 정해 협상을 건너뛰었어요. `Accept: application/json`이어도 CSV예요.
⑦ 읽기와 쓰기는 따로 골라요. CSV로 받고 `*/*`라서 JSON으로 답했어요. `curl -d`도 `Content-Type`을 안 주면 폼 형식이라 415예요.

### 5.3 변환 앞뒤에 끼어들기 — ResponseBodyAdvice · RequestBodyAdvice

```java
@RestControllerAdvice
class ConverterHeaderAdvice implements ResponseBodyAdvice<Object> {  // ① 쓰기 직전
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
            Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        response.getHeaders().set("X-Converter", converterType.getSimpleName()); // ② 고른 컨버터 기록
        return body;
    }
}

@RestControllerAdvice
class MenuNameTrimAdvice extends RequestBodyAdviceAdapter {  // ③ 읽기 앞뒤
    @Override
    public boolean supports(MethodParameter parameter, Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        return targetType == Menu.class;
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage input, MethodParameter parameter, Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType) {
        Menu menu = (Menu) body;
        return new Menu(menu.name().strip(), menu.price());  // ④ 읽은 뒤 손질
    }
}
```

```text
GET  /menus                   → X-Converter: JacksonJsonHttpMessageConverter
GET  /menus  Accept: text/csv → X-Converter: MenuBoardCsvConverter
GET  /menus/greeting          → X-Converter: StringHttpMessageConverter
POST /menus  {"name":"  바닐라 라떼  ","price":5500} → 200 {"name":"바닐라 라떼","price":5500}
```

① `@(Rest)ControllerAdvice`가 있어야 MVC가 찾고, `assignableTypes`·`basePackages`로 범위를 좁혀요.
② `beforeBodyWrite`는 **컨버터를 고른 뒤** 불려서 뽑힌 컨버터를 알 수 있어요. 협상 문제를 볼 때 좋은 디버깅 장치예요.
③④ 복호화처럼 **원문 스트림**을 바꿀 땐 `beforeBodyRead`를 써요. 내장 `@JsonView` 지원도 이 어드바이스로 만들어졌어요([[06-07_JSON과_Jackson_3|06-07]]). 응답을 공통 형식으로 감쌀지는 [[06-08_응답_만들기와_ProblemDetail|06-08]]에서, 감쌀 때의 함정은 7장 3번에서 다뤄요.

> [!example] 🧪 직접 해보기
> 1. 5.2의 ⑤를 `builder.addCustomConverter(new MenuBoardCsvConverter())`로 바꾸고 `curl -i localhost:8080/menus`를 보내 보세요. (실행 결과 **CSV**. 함정 1)
> 2. `--spring.mvc.contentnegotiation.favor-parameter=true --spring.mvc.contentnegotiation.media-types.csv=text/csv`로 띄우고 `/menus?format=csv`·`?format=xml`을 요청해 보세요. (실행 결과 CSV·XML, `?format=pdf`는 406)

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`Accept: application/json`이면 String 반환도 JSON 문자열로 나간다"
> **왜 그렇게 생각하기 쉬울까?** `@RestController`는 "JSON을 돌려주는 컨트롤러"라고 배우니까요.
> ✅ **사실**: `*/*`를 지원하는 `StringHttpMessageConverter`가 Jackson보다 먼저 "네"라고 해서, `"어서 오세요"`가 아니라 `어서 오세요`가 `application/json`으로 나가요. `produces`를 줘도 같아요(5.1). 클라이언트의 JSON 파서는 실패해요. `record Greeting(String message)` 같은 **객체**를 돌려주세요.

> [!failure] ❌ 오해 2: "`Converter`와 `HttpMessageConverter`는 같은 변환기다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 비슷하고 둘 다 "바꿔 주는" 일을 해요.
> ✅ **사실**: `Converter`·`Formatter`([[03-04_타입_변환|03-04]])는 쿼리·경로·헤더의 **문자열 한 조각**을 `@RequestParam`·`@PathVariable` 타입으로 바꾸고, `HttpMessageConverter`는 **본문 스트림 전체**를 다뤄요. `Converter<String, Menu>`를 등록해도 `@RequestBody Menu`와는 무관해요.

> [!failure] ❌ 오해 3: "Boot 4에서도 `HttpMessageConverter` 빈은 같은 종류의 기본 컨버터 **자리를 대신**한다"
> **왜 그렇게 생각하기 쉬울까?** Boot 3의 `HttpMessageConverters`는 빈을 같은 종류의 기본 컨버터 **바로 앞**에 넣어 사실상 그 자리를 대신했어요(지금은 deprecated된 그 클래스의 자바독).
> ✅ **사실**: Boot 4는 빈을 **목록 맨 앞에 커스텀 컨버터로** 더하고 기본은 그대로 둬요. CSV 컨버터를 `@Bean`으로 등록하니 0번에 서고 기본 7개가 뒤에 남았어요. 기본을 바꾸려면 `withJsonConverter`·`withStringConverter` 등을 써요. Boot 4.0 마이그레이션 가이드도 Jackson 컨버터 같은 빈으로 기본을 바꾸는 방식은 "not supported anymore"라고 적었어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 컨버터를 하나 추가했더니 curl과 앱이 CSV를 받는다
> **증상**: CSV 컨버터를 넣은 날부터 `Accept: */*`로 부르던 클라이언트가 `text/csv`를 받아요.
> **원인**: `addCustomConverter`와 `HttpMessageConverter` 빈은 **목록 맨 앞**에 서고, `*/*`에는 앞쪽 형식 `text/csv`가 골라져요(4.4).
> **해결**: 새 형식 컨버터는 `configureMessageConvertersList`로 뒤에 붙여요(5.2 ⑤). 또는 `spring.mvc.contentnegotiation.default-content-types=application/json`으로 `*/*`의 기본 형식을 정해요. 앞에 둔 채 이 설정만 주니 curl이 다시 JSON을 받았어요.

> [!warning] ⚠️ 함정 2: XML 의존성이 들어오자 브라우저에서 XML이 보인다
> **증상**: 브라우저로 `/menus`를 열면 JSON 대신 `<MenuBoard>…`가 `Content-Type: application/xhtml+xml`로 와요(브라우저의 `Accept`를 그대로 넣어 curl로 확인).
> **원인**: 브라우저 `Accept`(`text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8`)에서 XML 계열이 `*/*`보다 높아요. `jackson-dataformat-xml`이 전이 의존성으로라도 들어오면 XML 컨버터가 이겨요. `application/xhtml+xml`은 `application/*+xml`과 호환돼 1순위로 골라졌어요.
> **해결**: XML이 필요 없으면 의존성을 빼요(`mvn dependency:tree`로 출처 확인). XML도 내야 하면 JSON 전용 API에 `produces = MediaType.APPLICATION_JSON_VALUE`를 붙여요.

> [!warning] ⚠️ 함정 3: ResponseBodyAdvice로 응답을 감쌌더니 String 반환만 500
> **증상**: `Envelope(success, data)`로 감싸는 어드바이스를 넣자 객체는 `{"success":true,"data":{…}}`로 잘 나오는데, 문자열 반환만 `ClassCastException: class cafe.Envelope cannot be cast to class java.lang.String`으로 500이에요.
> **원인**: 4.4의 5단계 순서예요. 문자열 컨버터를 **먼저** 고르고, 어드바이스가 본문을 `Envelope`로 바꾼 뒤, 그 컨버터가 `write()`에서 `String`으로 형변환하다 실패해요.
> **해결**: `supports()`에서 `JacksonJsonHttpMessageConverter.class.isAssignableFrom(converterType)`일 때만 감싸요. 그렇게 고치니 문자열은 감싸지 않고 `text/plain`으로 나갔어요. 근본적으로는 API에서 `String`을 돌려주지 않아요.

> [!warning] ⚠️ 함정 4: 한글 문자열이 `?? ???`로 나온다
> **증상**: Boot 없이 MVC를 쓰거나 문자열 컨버터를 `new StringHttpMessageConverter()`로 바꾸니 한글이 깨져요.
> **원인**: Framework의 기본 문자셋은 `ISO-8859-1`(`DEFAULT_CHARSET`)이고, Boot는 `spring.http.converters.string-encoding-charset`(기본 UTF-8)으로 만든 컨버터로 바꿔 끼워요. 이 값을 `ISO-8859-1`로 주니 `text/plain;charset=ISO-8859-1`과 `?? ???`가 나왔어요.
> **해결**: Boot 기본값을 유지하고, 직접 만들 땐 `new StringHttpMessageConverter(StandardCharsets.UTF_8)`로 만들어요.

**베스트 프랙티스**

- **API는 객체를 돌려주기** — `String` 반환에는 String 함정과 래핑 함정이 따라와요.
- **설정 후엔 목록을 찍어 보기** — 5.1의 러너나 `X-Converter` 어드바이스로 실제 순서와 선택을 확인해요.
- **새 형식은 뒤에, 대체는 `with…Converter`로** — 앞에 넣으면 모든 `*/*` 요청의 기본 형식이 바뀌어요.
- **오류 본문은 따로 설계하기** — 415·406·400의 본문 형식은 [[06-08_응답_만들기와_ProblemDetail|06-08]]·[[06-10_예외_처리_전략|06-10]]에서 다뤄요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Framework 7.0.9 · Boot 4.1.1 소스**로 확인해요. 리졸버 목록 전체는 [[06-05_ArgumentResolver와_ReturnValueHandler|06-05]]에 있어요.

> [!info]- 🔬 소스 코드로 확인 1 — 읽기·쓰기 루프 (펼치기)
> **읽기** `AbstractMessageConverterMethodArgumentResolver#readWithMessageConverters()`: 컨버터 종류(Generic·Smart·기본형)에 맞춰 `canRead`를 묻고, 첫 컨버터에서 `advice.beforeBodyRead()` → `read()` → `advice.afterBodyRead()`(본문이 없으면 `handleEmptyBody()`)예요. 못 찾았고 POST·PUT·PATCH면 415예요.
>
> **쓰기** `AbstractMessageConverterMethodProcessor#writeWithMessageConverters()`의 뼈대예요(핵심 줄만 줄였어요).
> ```java
> if (value instanceof CharSequence) { body = value.toString(); valueType = String.class; } // String 함정의 출발
> if (isContentTypePreset) { selectedMediaType = contentType; }  // ResponseEntity.contentType
> else {
>     acceptableTypes = getAcceptableMediaTypes(request);  // ContentNegotiationManager
>     producibleTypes = getProducibleMediaTypes(request, valueType, targetType);
>     compatibleMediaTypes = determineCompatibleMediaTypes(acceptableTypes, producibleTypes);
>     if (compatibleMediaTypes.isEmpty() && body != null) throw new HttpMediaTypeNotAcceptableException(producibleTypes);
>     MimeTypeUtils.sortBySpecificity(compatibleMediaTypes);
> }
> for (HttpMessageConverter converter : this.messageConverters) {  // 고른 타입으로 다시 순회
>     if (/* canWrite(…, selectedMediaType) */) {
>         body = getAdvice().beforeBodyWrite(body, …, converter.getClass(), …);
>         converter.write(body, selectedMediaType, outputMessage);  // 함정 3의 지점
>         return;
>     }
> }
> ```
> - `getProducibleMediaTypes()`는 `HandlerMapping.PRODUCIBLE_MEDIA_TYPES_ATTRIBUTE`(`produces`)를 먼저 보고, 없으면 컨버터 순서대로 `LinkedHashSet`에 모아요.
> - `MediaType#isMoreSpecific()`은 품질 값을, `MimeType#isMoreSpecific()`은 와일드카드와 **같은 타입일 때의 파라미터 수**만 비교해요. 종류가 다르면 `false`라 버블 정렬이 순서를 유지해요(함정 1의 근거).
> - 교집합이 비어도 `ProblemDetail`이면 `application/problem+json`·`+xml`로 다시 시도해요. 미리 정한 `Content-Type`을 쓸 컨버터가 없으면 `HttpMessageNotWritableException`(500)이에요.
>
> 📁 `spring-webmvc/.../mvc/method/annotation/AbstractMessageConverterMethodArgumentResolver.java`, `.../AbstractMessageConverterMethodProcessor.java`, `spring-core/.../util/MimeType.java`

> [!info]- 🔬 소스 코드로 확인 2 — 목록은 누가 만드나: Framework 빌더와 Boot 커스터마이저 (펼치기)
> **Framework**: `WebMvcConfigurationSupport#getMessageConverters()`(`final`, 캐시)는 deprecated된 `configureMessageConverters(List)`가 목록을 비워 두면 `createMessageConverters()` = `HttpMessageConverters.forServer().registerDefaults()` + `configureMessageConverters(ServerBuilder)` → `build()`로 만들어요. 이 목록을 `ExceptionHandlerExceptionResolver`도 함께 써요.
>
> `DefaultServerBuilder#build()`의 순서는 **커스텀 → byte[] → String → Resource → ResourceRegion → 폼/멀티파트 → 코어**(Kotlin JSON → JSON → Smile → CBOR → YAML → XML → Protobuf → Atom/RSS)이고, 그다음 `configureMessageConvertersList`가 적용돼요. 자바독은 멀티파트를 맨 끝에 적었지만 코드와 실행 결과는 4번째예요.
>
> **Boot**: `WebMvcAutoConfigurationAdapter#configureMessageConverters(ServerBuilder)`가 `ServerHttpMessageConvertersCustomizer` 빈을 순서대로 적용해요. `HttpMessageConvertersAutoConfiguration`(모듈 `spring-boot-http-converter`)이 넣는 것들이에요.
> - `DefaultServerHttpMessageConvertersCustomizer`: `registerDefaults()` 후 `HttpMessageConverter` 빈마다 `addCustomConverter()`(오해 3의 근거).
> - `StringHttpMessageConvertersCustomizer`: UTF-8 `StringHttpMessageConverter`로 `withStringConverter()`(함정 4).
> - `JacksonJsonHttpMessageConvertersCustomizer`: `spring.jackson.*`이 반영된 `JsonMapper` 빈으로 `withJsonConverter()`. `@ConditionalOnMissingBean(JacksonJsonHttpMessageConverter.class)`라서 Jackson 컨버터 빈을 직접 만들면 빠지고, 빌더가 기본 매퍼로 만든 Jackson 컨버터가 제자리에 남아요(소스 대조).
>
> 📁 `spring-web/.../http/converter/DefaultHttpMessageConverters.java`, `spring-webmvc/.../config/annotation/WebMvcConfigurationSupport.java` / `spring-boot-http-converter/.../HttpMessageConvertersAutoConfiguration.java`, `.../JacksonHttpMessageConvertersConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 3 — 어드바이스는 어떻게 모이고 걸러지나 (펼치기)
> - `RequestMappingHandlerAdapter#initControllerAdviceCache()`가 `ControllerAdviceBean.findAnnotatedBeans()`로 찾은 빈 중 두 어드바이스 구현체를 목록 **맨 앞**(`addAll(0, …)`)에 넣어요. 뒤에는 Jackson이 있을 때 넣은 `JsonViewRequestBodyAdvice`·`JsonViewResponseBodyAdvice` 등이 있어요.
> - `RequestResponseBodyAdviceChain#getMatchingAdvice()`가 `ControllerAdviceBean#isApplicableToBeanType()`으로 범위를 거르고, `supports()`가 `true`인 것만 불러요.
> - `ExceptionHandlerExceptionResolver`도 `ResponseBodyAdvice`를 모아서 `@ExceptionHandler` 본문도 같은 어드바이스를 지나요.
>
> 📁 `.../mvc/method/annotation/RequestMappingHandlerAdapter.java`, `.../RequestResponseBodyAdviceChain.java`

> [!info]- 🔬 설계 의도 — 왜 '순서 있는 목록 + 예/아니오 질문'일까 (펼치기)
> - **책임 연쇄**: 컨버터는 할 수 있는지만 답하고 고르는 규칙은 처리기 한 곳에 있어요. 형식 추가가 "목록에 하나 넣기"로 끝나는 대신 **순서가 곧 정책**이 되고, 전용 컨버터(`byte[]`·`String`)를 앞에 둔 대가가 String 함정이에요.
> - **서버·클라이언트 분리(7.0)**: `forServer()`·`forClient()`로 목록을 따로 만들어 Boot 3 `HttpMessageConverters`가 둘을 섞던 문제를 풀었어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.0 (2009) | `HttpMessageConverter`, `@RequestBody`·`@ResponseBody` | REST 본문 변환의 시작 |
> | Spring 3.1 · 3.2 | 본문 처리기 두 개, `ContentNegotiationManager`, `GenericHttpMessageConverter` | 오늘의 처리 구조 |
> | Spring 4.1 · 4.2 | `ResponseBodyAdvice`(+`@JsonView`) · `RequestBodyAdvice` | 변환 앞뒤 확장점 |
> | Spring 5.3 → 7.0 | 확장자 협상 기본 해제 → **삭제** | RFD 위험 |
> | Spring 6.0 · 6.2 | `ProblemDetail` 협상 폴백 · `SmartHttpMessageConverter` | 오류 표준, Jackson 3 기반 |
> | **Spring 7.0** | `HttpMessageConverters` 빌더와 `configureMessageConverters(ServerBuilder)`, List 훅 deprecated · Jackson 3 기본(`MappingJackson2…` deprecated) · Kotlin Serialization은 `@Serializable`만 · 7.0.3 `configureMessageConvertersList`, 7.0.4 `disableDefaults` | 서버·클라이언트 목록 분리 |
> | **Boot 4.0** | Boot `HttpMessageConverters` deprecated → `Server`/`ClientHttpMessageConvertersCustomizer`(모듈 `spring-boot-http-converter`), 컨버터 빈은 '앞에 추가' | 오해 3 |
> | Spring 7.1 (2026-11) | `AllEncompassingForm…` deprecated → 폼은 `FormHttpMessageConverter`, 멀티파트는 새 `MultipartHttpMessageConverter`(둘 다 기본 등록). 릴리스 노트(2026-10 사본)는 서버의 JAXB 자동 감지를 끈다고 했지만, **7.1.1을 실행해 보면 JAXB가 클래스패스에 있을 때 여전히 등록돼요** | 멀티파트를 쓰기뿐 아니라 **읽기**도 |
>
> 인터페이스는 3.0 이후 그대로이고, 변화는 **타입 정보**(Generic → Smart), **설정 방식**(List 훅 → 빌더), **기본값 다이어트**(확장자 협상 제외)에 몰려 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 본문 변환은 HandlerAdapter 안에서 본문 처리기가 컨버터 목록을 **앞에서부터** 물어 해요.
> - 읽기는 `Content-Type`으로(없으면 415, 실패하면 400), 쓰기는 `Accept`·`produces` × 컨버터 형식으로 협상해요(없으면 406).
> - 기본 순서는 byte[] → String → Resource → 폼 → JSON → XML. `*/*`엔 앞쪽 형식이 이기고, String은 문자열 컨버터가 원문으로 써요.
> - Boot 4 커스터마이저: `addCustomConverter`(앞)·`with…Converter`(대체)·`configureMessageConvertersList`(편집).
> - 어드바이스는 컨버터를 **고른 뒤** 불려요 — 감쌀 땐 `converterType`을 확인해요.
> - 🔑 **한 문장 암기**: "**형식은 협상으로, 통역사는 앉은 순서로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-02_DispatcherServlet_흐름|06-02 HandlerAdapter 안에서 끝나는 쓰기]], [[06-03_핸들러_매핑과_RequestMapping|06-03 consumes·produces]], [[06-04_요청_데이터_받기|06-04 @RequestBody]], [[01-09_HTTP_핵심|01-09 HTTP 헤더]]
- 이 장을 기반으로 하는 개념: [[06-07_JSON과_Jackson_3|06-07 Jackson 3 설정]] → [[06-08_응답_만들기와_ProblemDetail|06-08 응답 설계]] → [[06-10_예외_처리_전략|06-10 오류 응답]] · [[07-02_RestClient|07-02 클라이언트 쪽 컨버터]] · [[15-09_WebFlux_아키텍처|15-09 WebFlux의 코덱]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2 설정(CSV 컨버터가 목록 맨 뒤, XML 의존성 있음)에서 아래 요청의 응답 `Content-Type`은?
- (a) `GET /menus/greeting`, `Accept: application/xml`
- (b) `GET /menus`, `Accept: text/*`
- (c) `GET /menus/0`, `Accept: text/csv`

> [!success]- 정답과 해설
> (a) **`application/xml;charset=UTF-8`에 원문 `어서 오세요`**. 문자열 컨버터가 `*/*`를 지원해 XML에도 "네"라고 해요. (b) **`text/xml;charset=UTF-8`**. `text/*`와 맞는 `text/xml`(XML)과 `text/csv`(CSV)는 종류만 달라서 **목록 앞쪽**인 XML이 이겨요. (c) **406**. `Menu` 하나는 CSV 컨버터가 거절해요. (a)·(c)는 실행 결과이고, (b)는 CSV 컨버터 없이 실행한 결과(`text/xml`)와 4.4 정렬 규칙으로 판단했어요.

**문제 2. (버그 찾기)** 동료가 만든 CSV 컨버터예요. 잘못된 숫자가 든 CSV를 올리면 400이 아니라 500이 나요. 왜일까요?

```java
@Override
protected MenuBoard readInternal(Class<? extends MenuBoard> clazz, HttpInputMessage input) throws IOException {
    String csv = StreamUtils.copyToString(input.getBody(), StandardCharsets.UTF_8);
    return new MenuBoard(csv.lines().skip(1).map(line -> line.split(","))
            .map(c -> new Menu(c[0].strip(), Integer.parseInt(c[1].strip()))).toList());
}
```

> [!success]- 정답과 해설
> `NumberFormatException`이 그대로 올라가요. `DefaultHandlerExceptionResolver`는 `HttpMessageNotReadableException`만 400으로 바꾸니 500이에요(실행 결과 `Request processing failed: java.lang.NumberFormatException: For input string: "비쌈"`). 5.2 ③처럼 감싸세요. 빈 줄을 거르지 않는 것도 버그예요(`c[1]`에서 `ArrayIndexOutOfBoundsException`).

**문제 3. (설계 선택)** 제휴 POS는 메뉴를 CSV로, 앱은 JSON으로 받고 싶어 해요. 어떻게 만들까요?
- (A) `/menus`는 그대로 두고 CSV 컨버터를 목록 뒤에 등록 → `Accept: text/csv`로 요청
- (B) `/menus/export`를 따로 만들고 `ResponseEntity.contentType(text/csv)` + `Content-Disposition`
- (C) 컨트롤러가 CSV 문자열을 직접 만들어 `String`으로 반환, `produces = "text/csv"`

> [!success]- 정답과 해설
> **같은 자원의 다른 표현이면 (A)**예요. URL 하나에 형식만 협상하는 것이 HTTP의 원래 방식이고 컨트롤러는 그대로예요. **사람이 내려받는 파일이면 (B)**예요. 이름과 형식이 고정이라 협상이 필요 없어요. (C)는 피하세요. 변환 로직이 컨트롤러로 새고, 형식마다 메서드가 늘어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `@RequestBody`로 받은 JSON이 객체가 되는 과정을 설명해 주세요.
> `RequestMappingHandlerAdapter`가 파라미터마다 리졸버를 고르고, `@RequestBody`면 `RequestResponseBodyMethodProcessor`가 맡습니다. 요청 `Content-Type`으로 컨버터 목록을 앞에서부터 물어 `canRead`가 참인 첫 컨버터(JSON이면 `JacksonJsonHttpMessageConverter`)가 `read()`합니다. 앞뒤로 `RequestBodyAdvice`가 끼어들 수 있고, 이어서 `@Valid` 검증을 합니다.
>
> ↳ **꼬리 질문**: 415와 400의 차이는? → 415는 그 `Content-Type`을 읽을 컨버터가 없을 때, 400은 컨버터는 찾았지만 본문이 없거나 파싱에 실패했을 때입니다.

> [!question]- Q. 콘텐츠 협상은 어떻게 동작하나요?
> `ContentNegotiationManager`로 원하는 형식(기본은 `Accept`)을, `produces` 또는 반환값을 쓸 수 있는 컨버터들로 줄 수 있는 형식을 구합니다. 호환 쌍을 품질 값·구체성으로 정렬해 첫 구체적 타입을 고르고, 그 타입을 쓸 수 있는 첫 컨버터가 씁니다. 교집합이 없으면 406입니다. 응답 `Content-Type`을 미리 정했다면 이 과정을 건너뜁니다.
>
> ↳ **꼬리 질문**: `Accept: */*`면? → 종류만 다른 타입은 정렬해도 순서가 그대로라 목록 앞쪽 컨버터의 형식이 나갑니다. 커스텀 컨버터를 앞에 넣으면 기본 형식이 바뀌는 이유입니다.

> [!question]- Q. 컨트롤러에서 `String`을 반환하면 왜 JSON이 아닌가요?
> 반환값이 `CharSequence`면 `String`으로 협상하는데, `text/plain`·`*/*`를 지원하는 `StringHttpMessageConverter`가 Jackson보다 앞에 있습니다. 그래서 기본은 `text/plain`이고, `Accept: application/json`이어도 문자열 컨버터가 먼저 잡아 원문이 따옴표 없이 나갑니다.
>
> ↳ **꼬리 질문**: `ResponseBodyAdvice`로 응답을 감쌀 때 문자열에서만 `ClassCastException`이 나는 이유는? → 어드바이스가 컨버터를 고른 **뒤**에 불려서, 문자열 컨버터가 감싼 객체를 `String`으로 쓰려다 실패합니다. `supports()`에서 컨버터 타입을 확인합니다.

---

## ✅ 셀프 체크

- [ ] `HttpMessageConverter`의 `canRead`·`canWrite`·`read`·`write`와 Boot 4.1의 기본 목록·순서를 설명할 수 있다
- [ ] 읽기(`Content-Type`)와 쓰기(`Accept`·`produces` 협상 다섯 단계)를 따라가 406·415·400의 원인을 구분할 수 있다
- [ ] 문자열 반환이 `text/plain`(또는 원문 그대로)이 되는 이유를 말하고, 객체 반환으로 피할 수 있다
- [ ] `ServerHttpMessageConvertersCustomizer`로 CSV 컨버터를 앞·뒤·대체 중 맞는 방식으로 등록할 수 있다
- [ ] `RequestBodyAdvice`·`ResponseBodyAdvice`의 호출 시점을 알고, 래핑 시 `converterType`을 확인할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Message Converters](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-config/message-converters.html) · [Content Types](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-config/content-negotiation.html) · [Interception](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet/handlermapping-interceptor.html) — 확인 2026-11-05
- [Spring Boot Reference — HttpMessageConverters](https://docs.spring.io/spring-boot/reference/web/servlet.html#web.servlet.spring-mvc.message-converters) — 확인 2026-11-05
- [Spring Boot 4.0 Migration Guide — HttpMessageConverters Deprecation](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) · [Spring Framework 7.0](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) · [7.1 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `HttpMessageConverter(s)`, `DefaultHttpMessageConverters`, `StringHttpMessageConverter`, `AbstractMessageConverterMethodArgumentResolver`·`…Processor`, `RequestResponseBodyMethodProcessor`, `HttpEntityMethodProcessor`, `RequestResponseBodyAdviceChain`, `RequestMappingHandlerAdapter`, `WebMvcConfigurationSupport`, `ContentNegotiationManagerFactoryBean`, `MimeType` / `spring-boot` v4.1.1 — `HttpMessageConvertersAutoConfiguration`, `DefaultServerHttpMessageConvertersCustomizer`, `JacksonHttpMessageConvertersConfiguration`, `HttpMessageConverters`(deprecated), `WebMvcAutoConfiguration`
- 실행 확인: 컨버터 목록(기본·CSV 앞·뒤·`@Bean`), 5장 응답, 함정 1~4와 해결, 오해 1·3, 🧪, 문제 1 (a)(c)·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-05_ArgumentResolver와_ReturnValueHandler|06-05 ArgumentResolver와 ReturnValueHandler]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-07_JSON과_Jackson_3|06-07 JSON 다루기]]
