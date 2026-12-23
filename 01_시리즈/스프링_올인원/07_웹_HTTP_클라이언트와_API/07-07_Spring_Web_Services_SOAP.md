---
id: "07-07"
title: "Spring Web Services (SOAP)와 레거시 연동"
part: "07 HTTP 클라이언트와 다양한 API 스타일"
track: "웹"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 07-07. Spring Web Services (SOAP)와 레거시 연동

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 아직 남아 있는 SOAP 시스템과는 어떻게 통신할까?
>
> 이 장을 마치면,
> - SOAP 메시지(Envelope · Header · Body · Fault)와 WSDL · XSD가 각각 무엇인지 **설명할 수 있어요**
> - XSD 계약을 먼저 쓰고(계약 우선) JAXB 클래스를 생성해 `@Endpoint`로 **SOAP 서비스를 만들 수 있어요**
> - `WebServiceTemplate`으로 SOAP 서비스를 **호출하고 Fault를 처리할 수 있어요**
> - Boot 4의 `spring-boot-starter-webservices`와 `spring.webservices.*`로 **설정을 바꿀 수 있어요**
> - 레거시 SOAP 시스템을 REST로 감싸는 **어댑터를 설계할 수 있어요**
>
> ⏱ 30분 · 난이도 🟢 입문 · 선수 지식: [[01-09_HTTP_핵심|01-09 HTTP 핵심]], [[07-01_HTTP_클라이언트_지도|07-01 HTTP 클라이언트 지도]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 · Spring WS 5.0 (확인 2026-11-05)

> **한 줄 요약**: SOAP은 **XML 봉투에 담은 서류를 HTTP POST로 주고받는** 방식이고, 서류 양식은 **XSD**, 거래 조건은 **WSDL**이라는 계약서에 적혀 있어요. Spring Web Services는 계약을 먼저 쓰게 하고, 서버는 `@Endpoint`, 클라이언트는 `WebServiceTemplate`으로 그 계약을 지켜요.

🗺 **지금 어디쯤?** `웹` › `07 HTTP 클라이언트와 다양한 API 스타일` › **Spring Web Services (SOAP)** — 앞 장에서는 서비스 사이의 새 통신 방식인 [[07-06_Spring_gRPC|gRPC]]를 봤어요. 07부의 마지막인 이 장에서는 반대로 **오래된 시스템**과 대화하는 SOAP을 보고, 다음 08부에서는 데이터베이스 접근(JDBC와 커넥션 풀)으로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **SOAP** | XML로 된 메시지 형식과 처리 규칙. 주로 HTTP POST에 실어 보내요 |
| **Envelope · Header · Body · Fault** | SOAP 메시지의 **봉투** · 부가 정보(인증 · 추적) · 업무 본문 · 오류 보고 |
| **XSD(XML Schema Definition)** | XML에 어떤 요소가 어떤 순서 · 타입으로 와야 하는지 정한 **양식 규칙** |
| **WSDL(Web Services Description Language)** | 서비스 주소 · 연산 · 메시지 양식(XSD)을 묶은 **기계가 읽는 계약서** |
| **계약 우선(contract-first)** | 계약(XSD · WSDL)을 먼저 쓰고 코드를 맞추는 방식. 반대는 **계약 나중(contract-last)** |
| **JAXB(Jakarta XML Binding)** | XML ↔ 자바 객체 변환 표준. XSD에서 자바 클래스를 만드는 생성기 `xjc`도 있어요 |
| **마샬링 / 언마샬링** | 객체 → XML / XML → 객체 |
| **페이로드 루트(payload root)** | Body 안 업무 XML의 **첫 요소**. Spring WS는 이 이름으로 처리할 메서드를 골라요 |
| **엔드포인트(endpoint)** | SOAP 요청을 처리하는 서버 쪽 클래스. MVC의 컨트롤러 자리예요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 본사의 메뉴 · 가격 마스터 시스템은 15년 전에 SOAP으로 만들어졌어요. 매장 앱 서버가 이 시스템을 XML 손작업으로 부르면 이렇게 돼요.

```java
String xml = """
    <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                      xmlns:m="http://springcafe.example.com/menu">
      <soapenv:Body><m:GetMenuRequest><m:name>%s</m:name></m:GetMenuRequest></soapenv:Body>
    </soapenv:Envelope>""".formatted(name);                                     // ① 문자열로 봉투 조립
String res = restClient.post().uri(menuUrl).contentType(MediaType.TEXT_XML)
        .body(xml).retrieve().body(String.class);                               // ② 오류면 HTTP 500
int price = Integer.parseInt(res.replaceAll("(?s).*<ns2:price>(\\d+)</ns2:price>.*", "$1")); // ③
```

1. **이스케이프** — ① 메뉴 이름에 `<`나 `&`가 들어가면 XML이 깨져요.
2. **오류의 이유가 본문 안에** — ② "없는 메뉴"도 HTTP 500 예외로만 보이고, 이유는 응답 XML(Fault)을 직접 읽어야 해요.
3. **접두사에 기대는 파싱** — ③ `ns2:`는 상대가 언제든 바꿀 수 있는 별명이라 정규식이 깨져요.
4. **계약 변경을 모름** — 상대가 WSDL을 바꿔도 컴파일러는 몰라요.

**왜 아직 SOAP일까?** SOAP과 WSDL은 2000년대 기업 시스템 통합의 표준이었어요. 그 시기에 만든 금융권 대외 연계(은행 · 카드 · 보험), 공공기관 사이의 연계, 오래된 ERP 연동 중에는 지금도 SOAP으로 도는 시스템이 있어요. 기관끼리 맺은 연계 규격은 한쪽이 마음대로 바꿀 수 없어서 오래 살아남아요. 공공 SI 환경은 [[99-07_전자정부_표준프레임워크|99-07 전자정부 표준프레임워크]]를 보세요.

**해결 아이디어**: **계약(XSD)에서 자바 클래스를 생성**하고, 봉투 · 전송 · Fault 해석은 프레임워크가 맡자. 그게 **Spring Web Services**(Spring-WS)예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> Spring Café 본사 구매팀은 전화(REST)를 받지 않고, **정해진 양식의 서류를 등기 우편으로만** 받아요.
> - **봉투(Envelope)** 안에 **겉장(Header)** — 보낸 사람 확인 도장 같은 부가 정보 — 과 **본문 서류(Body)** 가 들어가요. 처리할 수 없으면 **반송 사유서(Fault)** 가 돌아와요.
> - **서류 양식(XSD)**: "메뉴 조회 신청서엔 메뉴 이름 칸 하나, 반드시 글자" 같은 빈칸 규칙이에요.
> - **거래 계약서(WSDL)**: 어느 주소로 어떤 서류를 내면 무엇을 돌려받는지 적고 양식을 첨부해요. [[06-20_API_문서화|06-20]]의 **본사 표준 메뉴판**(명세 우선)과 같은 발상이에요.
> - **우편물 접수 창구**(`MessageDispatcherServlet`)는 서류 **제목**(페이로드 루트)을 보고 담당자(`@Endpoint`)에게 넘겨요.
> - 서류와 업무 메모를 옮겨 적는 **통역사**(JAXB)는 [[06-06_HttpMessageConverter|06-06]] JSON 통역사의 XML판이에요.
> - 매장 앱은 **대행 창구**(REST 어댑터)에 말로 묻고, 대행 직원이 서류로 바꿔 보내요.
>
> **비유와 실제가 다른 점**: SOAP 요청은 모두 **같은 URL**(`/ws`)로 와서, 창구가 봉투를 열어 서류 제목을 봐야 담당을 정해요. 양식(XSD)은 빈칸의 모양만 정할 뿐 "판매 중인 메뉴만" 같은 업무 규칙은 담지 못해요. 반송 사유서는 HTTP 오류 상태와 함께 와서 클라이언트에서는 **예외**로 받아요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 SOAP 메시지 해부

5장 예제로 실제 주고받은 메시지예요(응답은 줄을 나눴어요).

```xml
<!-- 요청: POST /ws, Content-Type: text/xml -->
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:m="http://springcafe.example.com/menu">   <!-- ① 봉투 + 네임스페이스 -->
  <soapenv:Header/>                                               <!-- ② 부가 정보 (비어도 됨) -->
  <soapenv:Body>
    <m:GetMenuRequest>                                            <!-- ③ 페이로드 루트 -->
      <m:name>아메리카노</m:name>
    </m:GetMenuRequest>
  </soapenv:Body>
</soapenv:Envelope>

<!-- 정상 응답: HTTP 200 (Envelope · Header 생략) -->
<SOAP-ENV:Body>
  <ns2:GetMenuResponse xmlns:ns2="http://springcafe.example.com/menu">
    <ns2:menu><ns2:name>아메리카노</ns2:name><ns2:price>4500</ns2:price><ns2:category>COFFEE</ns2:category></ns2:menu>
  </ns2:GetMenuResponse>
</SOAP-ENV:Body>

<!-- 없는 메뉴: HTTP 500 -->
<SOAP-ENV:Body>
  <SOAP-ENV:Fault>                                                <!-- ④ 본문 대신 Fault -->
    <faultcode>SOAP-ENV:Client</faultcode>
    <faultstring xml:lang="en">없는 메뉴: 민트초코</faultstring>
  </SOAP-ENV:Fault>
</SOAP-ENV:Body>
```

① 봉투의 네임스페이스가 **SOAP 버전**을 정해요. 이것은 SOAP 1.1이고, 1.2는 `http://www.w3.org/2003/05/soap-envelope`예요.
② WS-Security 토큰이나 추적 ID처럼 본문과 따로 다룰 정보가 들어가요.
③ **네임스페이스 + 이름**(`{http://springcafe.example.com/menu}GetMenuRequest`)이 곧 "어떤 연산인가"예요. 응답의 `ns2` 같은 접두사는 아무 별명이나 될 수 있어요.
④ `faultcode`가 `Client`면 "보낸 쪽 잘못", `Server`면 "받는 쪽 잘못"이에요. SOAP 1.2에서는 `Sender`·`Receiver`예요.

### 4.2 WSDL과 XSD — 계약서와 양식

XSD는 메시지 하나하나의 **양식**이고, WSDL 1.1은 그 양식을 묶어 "어디서 · 무엇을 · 어떻게" 주고받는지 적은 **계약서**예요.

| WSDL 1.1 부분 | 뜻 | 5장 예제에서 |
|---|---|---|
| `types` | 메시지 양식(XSD)을 담음 | `GetMenuRequest` · `GetMenuResponse` 정의 |
| `message` | 주고받는 서류 한 장 | `GetMenuRequest`, `GetMenuResponse` |
| `portType` | 연산 목록 (자바의 인터페이스) | `MenuPort`의 `GetMenu` |
| `binding` | 프로토콜 · 스타일 | SOAP 1.1, `document`/`literal` |
| `service` | 실제 주소 | `soap:address location="…/ws"` |

`document`/`literal`은 "Body에 XSD 양식 그대로의 XML 문서를 넣는다"는 뜻이에요. Spring WS도 스스로를 **문서 중심(document-driven)** 도구라고 소개해요.

### 4.3 계약 우선 — Spring WS가 이것만 지원하는 이유

Spring WS 레퍼런스는 "Spring-WS supports only the contract-first development style"이라고 못 박고, 코드에서 WSDL을 뽑는 방식의 문제를 이렇게 설명해요.

- **XML과 자바의 모양 차이** — XSD의 "대문자 세 글자" 같은 **값 제한**은 자바에선 그냥 `String`이 돼요. `TreeMap` 같은 자바 타입은 .NET 등에 같은 뜻의 표준 XML 표현이 없어요.
- **깨지기 쉬움** — 필드 이름 하나를 리팩터링하면 계약이 바뀌어 모든 상대가 깨져요.
- **재사용과 버전** — XSD는 여러 서비스가 공유하고 네임스페이스로 버전을 나눌 수 있어요.

그래서 흐름은 **XSD 작성 → JAXB 클래스 생성 → `@Endpoint` 구현 → WSDL은 XSD에서 생성(또는 정적 파일)** 이에요. REST의 명세 우선([[06-20_API_문서화|06-20]])과 같은 방향이에요. 자바 클래스에 `@WebService`를 붙여 시작하는 **JAX-WS**(Apache CXF 등)는 이 장에서 다루지 않아요.

### 4.4 요청 한 번의 흐름

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant S as MessageDispatcherServlet
    participant D as MessageDispatcher
    participant E as MenuEndpoint
    C->>S: ① POST /ws (SOAP 봉투)
    S->>D: ② 봉투 해석(SAAJ) → MessageContext
    D->>D: ③ 페이로드 루트 QName으로 메서드 찾기
    D->>E: ④ 인터셉터(검증) → JAXB 언마샬 → getMenu()
    E-->>D: ⑤ GetMenuResponse 또는 예외
    D-->>S: ⑥ 마샬 → 응답 봉투 (예외면 Fault)
    S-->>C: 200 OK / 500 + Fault
```

1. **같은 URL로 POST** — 연산과 상관없이 `/ws`로 와요. Boot가 이 경로에 `MessageDispatcherServlet`을 `DispatcherServlet`과 나란히 등록해요.
2. **봉투 해석** — 메시지 팩토리(기본 SAAJ)가 바이트를 SOAP 메시지로 읽어요. XML이 깨졌으면 400이에요.
3. **담당 찾기** — 페이로드 루트와 같은 `@PayloadRoot` 메서드를 골라요. 없으면 404예요.
4. **호출** — 인터셉터(예: XSD 검증)를 거쳐 페이로드를 JAXB로 객체로 바꿔 넘겨요.
5. **응답** — 반환 객체를 XML로 바꿔 응답 봉투에 넣어요.
6. **예외는 Fault로** — 예외 리졸버가 Fault를 만들고, SOAP 1.1이면 HTTP **500**이에요.

`GET /ws/menu.wsdl`처럼 `.wsdl`로 끝나는 GET은 다른 길로 가서, **빈 이름이 `menu`인 WSDL 정의**를 돌려줘요.

### 4.5 REST · gRPC · SOAP 한눈에

| | REST (JSON) | gRPC | SOAP |
|---|---|---|---|
| 메시지 | JSON | Protocol Buffers (이진) | XML 봉투 |
| 계약 | 선택 (OpenAPI) | 필수 (`.proto`) | 필수 (WSDL · XSD) |
| 연산 구분 | URL + HTTP 메서드 | 서비스 · 메서드 이름 | 페이로드 루트(또는 SOAPAction) |
| 오류 | HTTP 상태 + ProblemDetail | gRPC 상태 코드 | Fault (+ HTTP 500) |
| 고르는 때 | 외부 공개 API | 내부 서비스 간 | 상대가 요구할 때 |

---

## 5. 🟡 코드로 보기

> `package`·`import`는 생략했어요. 실습은 한 앱에서 SOAP 서버(본사 메뉴 시스템 역할)와 클라이언트(매장 API 역할)를 함께 돌려요. 실제로는 두 시스템이 따로 있어요.

### 5.1 최소 예제 — XSD에서 시작하는 SOAP 서버

**① 의존성과 JAXB 생성 플러그인** (Maven, parent는 `spring-boot-starter-parent:4.1.1`)

```xml
<dependency><!-- Boot 4 이름 -->
  <groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-webservices</artifactId>
</dependency>
<dependency><!-- XSD → WSDL 생성에 필요, 버전은 Boot가 관리 -->
  <groupId>wsdl4j</groupId><artifactId>wsdl4j</artifactId>
</dependency>

<plugin><!-- JAXB 4(jakarta)용 -->
  <groupId>org.codehaus.mojo</groupId><artifactId>jaxb2-maven-plugin</artifactId><version>4.2.0</version>
  <executions><execution><goals><goal>xjc</goal></goals></execution></executions>
  <configuration>
    <sources><source>${project.basedir}/src/main/resources/xsd/menu.xsd</source></sources>
    <packageName>cafe.menu.soap</packageName>
  </configuration>
</plugin>
```

**② 계약 — `src/main/resources/xsd/menu.xsd`** (`xs:schema` 머리는 `targetNamespace="http://springcafe.example.com/menu"`, `elementFormDefault="qualified"`)

```xml
<xs:element name="GetMenuRequest">                 <!-- 이름이 …Request로 끝나야 연산이 됨 -->
    <xs:complexType><xs:sequence><xs:element name="name" type="xs:string"/></xs:sequence></xs:complexType>
</xs:element>
<xs:element name="GetMenuResponse">
    <xs:complexType><xs:sequence><xs:element name="menu" type="tns:Menu"/></xs:sequence></xs:complexType>
</xs:element>
<xs:complexType name="Menu"><xs:sequence>
    <xs:element name="name" type="xs:string"/>
    <xs:element name="price" type="xs:int"/>
    <xs:element name="category" type="tns:Category"/>
</xs:sequence></xs:complexType>
<xs:simpleType name="Category"><xs:restriction base="xs:string">
    <xs:enumeration value="COFFEE"/><xs:enumeration value="TEA"/><xs:enumeration value="DESSERT"/>
</xs:restriction></xs:simpleType>
```

`mvn generate-sources`를 돌리면 `target/generated-sources/jaxb/cafe/menu/soap/`에 `GetMenuRequest` · `GetMenuResponse` · `Menu` · `Category`(enum) · `ObjectFactory` · `package-info`가 생겨요. 머리 주석은 "generated by the Eclipse Implementation of JAXB, v4.0.9"이고 애노테이션은 모두 `jakarta.xml.bind.annotation.*`이에요.

**③ 엔드포인트 · 예외 · WSDL 설정**

```java
@Endpoint                                                              // ① @Component의 SOAP판
public class MenuEndpoint {
    static final String NS = "http://springcafe.example.com/menu";

    private final Map<String, Menu> menus = Map.of(
            "아메리카노", menu("아메리카노", 4_500, Category.COFFEE),
            "라떼", menu("라떼", 5_000, Category.COFFEE));

    @PayloadRoot(namespace = NS, localPart = "GetMenuRequest")           // ② 서류 제목으로 매핑
    @ResponsePayload                                                    // ③ 반환값 → 응답 Body
    public GetMenuResponse getMenu(@RequestPayload GetMenuRequest request) {
        Menu found = menus.get(request.getName());
        if (found == null) {
            throw new MenuNotFoundException("없는 메뉴: " + request.getName());
        }
        GetMenuResponse response = new GetMenuResponse();
        response.setMenu(found);
        return response;
    }
    // menu(...): 생성된 Menu에 값을 채우는 도우미 (생략)
}

@SoapFault(faultCode = FaultCode.CLIENT)                                // ④ 이 예외 → Client Fault
public class MenuNotFoundException extends RuntimeException {
    public MenuNotFoundException(String message) { super(message); }
}

@Configuration
public class WebServiceConfig {
    @Bean
    XsdSchema menuSchema() {                                           // ⑤ /ws/menuSchema.xsd 로도 공개
        return new SimpleXsdSchema(new ClassPathResource("xsd/menu.xsd"));
    }

    @Bean(name = "menu")                                               // ⑥ 빈 이름 = WSDL 파일 이름
    DefaultWsdl11Definition menuWsdl(XsdSchema menuSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("MenuPort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace(MenuEndpoint.NS);
        wsdl.setSchema(menuSchema);
        return wsdl;
    }
}
```

```yaml
spring:
  webservices:
    path: /ws            # ⑦ 기본값은 /services
```

① `@Endpoint`에는 `@Component`가 붙어 있어 컴포넌트 스캔으로 빈이 돼요.
② 페이로드 루트의 네임스페이스와 이름이 둘 다 맞아야 이 메서드가 불려요.
③ JAXB 변환을 시켜요. 서버는 마샬러 빈 없이도 `@XmlRootElement`가 붙은 생성 클래스를 변환해요.
④ 표시 없는 예외는 **Server Fault + 예외 메시지 그대로**예요.
⑤⑥ `DefaultWsdl11Definition`은 XSD에서 `Request`·`Response`로 끝나는 요소 쌍으로 `GetMenu` 연산을 만들어요. 빈 이름이 `menu`라 주소는 `/ws/menu.wsdl`이에요.
⑦ Boot 4 기본값은 `/services`예요.

```bash
$ curl -s localhost:8080/ws/menu.wsdl        # 자동 생성된 WSDL (발췌)
  <wsdl:portType name="MenuPort">
    <wsdl:operation name="GetMenu">
  <wsdl:binding name="MenuPortSoap11" type="tns:MenuPort">
    <soap:binding style="document" transport="http://schemas.xmlsoap.org/soap/http"/>
      <soap:address location="/ws"/>

$ curl -s -i -H 'Content-Type: text/xml; charset=utf-8' --data-binary @get-menu.xml localhost:8080/ws
HTTP/1.1 200
<SOAP-ENV:Envelope …><ns2:GetMenuResponse …><ns2:menu><ns2:name>아메리카노</ns2:name><ns2:price>4500</ns2:price>…

$ curl -s -i -H 'Content-Type: text/xml; charset=utf-8' --data-binary @get-missing.xml localhost:8080/ws
HTTP/1.1 500
<SOAP-ENV:Fault><faultcode>SOAP-ENV:Client</faultcode><faultstring xml:lang="en">없는 메뉴: 민트초코</faultstring></SOAP-ENV:Fault>
```

`get-menu.xml`은 4.1의 요청 봉투, `get-missing.xml`은 이름만 `민트초코`로 바꾼 거예요. 상대 경로 `/ws`는 7장 함정 3에서 고쳐요.

### 5.2 실무 예제 — 클라이언트와 REST 어댑터

매장 앱(JSON)이 SOAP을 몰라도 되게, **어댑터** 하나가 SOAP 호출을 맡고 REST로 감싸요.

```java
@Component
public class LegacyMenuClient {
    private final WebServiceTemplate template;

    public LegacyMenuClient(WebServiceTemplateBuilder builder,                 // ① Boot가 주는 빌더
                            @Value("${cafe.legacy-menu.url}") String url) {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("cafe.menu.soap");                          // ② 생성 클래스 패키지
        this.template = builder.setMarshaller(marshaller).setUnmarshaller(marshaller)
                .setDefaultUri(url)
                .build();
    }

    public Menu findMenu(String name) {
        GetMenuRequest request = new GetMenuRequest();
        request.setName(name);
        GetMenuResponse response = (GetMenuResponse) template.marshalSendAndReceive(request); // ③
        return response.getMenu();
    }
}

@RestController
public class MenuApiController {
    private final LegacyMenuClient legacyMenuClient;
    public MenuApiController(LegacyMenuClient legacyMenuClient) { this.legacyMenuClient = legacyMenuClient; }

    public record MenuView(String name, int price, String category) {}       // ④ 앱에 보여 줄 모양

    @GetMapping("/api/menus/{name}")
    public MenuView menu(@PathVariable String name) {
        Menu m = legacyMenuClient.findMenu(name);
        return new MenuView(m.getName(), m.getPrice(), m.getCategory().name());
    }

    @ExceptionHandler(SoapFaultClientException.class)                         // ⑤ Fault → 404
    public ProblemDetail soapFault(SoapFaultClientException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getFaultStringOrReason());
    }
}
```

```bash
$ curl -s localhost:8080/api/menus/라떼
{"name":"라떼","price":5000,"category":"COFFEE"}

$ curl -s -i localhost:8080/api/menus/민트초코
HTTP/1.1 404
Content-Type: application/problem+json
{"detail":"없는 메뉴: 민트초코",…,"status":404,"title":"Not Found"}
```

① Boot는 `WebServiceTemplate` 빈 없이 **빌더**만 줘요. 상대마다 마샬러와 주소가 달라서예요. 주소는 실습에선 `cafe.legacy-menu.url: http://localhost:${server.port}/ws`예요.
② `ObjectFactory`가 있는 패키지예요. 생성 클래스 `Menu`가 도메인 `Menu`와 이름이 겹쳐 생성 코드를 따로 뒀어요.
③ 객체 → 봉투 → POST → 응답 → 객체가 한 줄이에요. Fault면 `SoapFaultClientException`이 던져져요.
④ 생성 클래스를 밖으로 내보내지 않아, 레거시 계약이 바뀌어도 고칠 곳은 어댑터뿐이에요([[19-03_헥사고날_클린_아키텍처|19-03]]).
⑤ 업무 오류를 404 [[06-08_응답_만들기와_ProblemDetail|ProblemDetail]]로 번역해요. 네트워크 오류(`WebServiceIOException`)는 502 · 504로 따로 번역해요.

### 5.3 Spring Boot 4 — 스타터와 `spring.webservices.*`

`spring-boot-starter-webservices`는 Web MVC 스타터, `spring-boot-webservices` 모듈(Spring WS · `spring-oxm`), SAAJ 구현을 가져오고, JAXB 런타임(`jaxb-runtime` 4.0.9)은 `spring-ws-core`가 데려와요.

| 프로퍼티 (Boot 4.1.1 소스 확인) | 기본값 | 뜻 |
|---|---|---|
| `spring.webservices.path` | `/services` | 서블릿 경로. `/`로 시작해야 해요 |
| `spring.webservices.servlet.init.*` | — | 서블릿 초기화 파라미터 (예: `transformWsdlLocations`) |
| `spring.webservices.servlet.load-on-startup` | `-1` | 서블릿을 시작 때 미리 초기화할지 |
| `spring.webservices.wsdl-locations` | — | 그 위치의 `*.wsdl`·`*.xsd`를 **파일 이름 = 빈 이름**으로 공개 |
| `spring.http.clients.*` (공통) | — | `WebServiceTemplateBuilder`의 HTTP 설정 ([[07-01_HTTP_클라이언트_지도\|07-01]]) |

`wsdl-locations: classpath:/wsdl`이면 손으로 쓴 `menu.wsdl`이 `/ws/menu.wsdl`로 공개돼요. Boot 3 이름 `spring-boot-starter-web-services`는 "deprecated in favor of spring-boot-starter-webservices"예요.

> [!example] 🧪 직접 해보기
> 1. XSD에 `<xs:enumeration value="JUICE"/>`를 더해 `mvn generate-sources`를 다시 돌리면 `Category`에 `JUICE`가 생겨요. 양식은 `curl localhost:8080/ws/menuSchema.xsd`로도 받아져요.
> 2. 상태 코드를 모아 보세요(실행 결과): 정상 **200**, `@SoapFault(CLIENT)` **500**, 루트를 `GetPriceRequest`로 바꾸면 **404**, `GET /ws` **405**, 깨진 XML **400**.
> 3. 상대가 WSDL만 줬다면 플러그인에 `<sourceType>wsdl</sourceType>`을 넣고 WSDL을 소스로 주면 같은 클래스가 생겨요(위 WSDL로 확인).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Boot에서도 `@EnableWs`를 붙여야 Spring WS가 켜진다"
> **왜 그렇게 생각하기 쉬울까?** 많은 예제가 `@EnableWs`와 서블릿 등록 빈을 직접 써요.
> ✅ **사실**: Boot의 `WebServicesAutoConfiguration`이 `@EnableWs`를 이미 켜고 서블릿도 등록해요. 이 자동 구성은 `@ConditionalOnMissingBean(WsConfigurationSupport.class)`라서, 직접 `@EnableWs`를 붙이면 **물러나며 서블릿 등록까지 사라져요**. 5.1에 `@EnableWs`만 더하니 `POST /ws`와 `GET /ws/menu.wsdl`이 모두 404(MVC의 JSON 오류)였어요. 설정은 `WsConfigurer` 구현으로 더해요.

> [!failure] ❌ 오해 2: "Client Fault면 HTTP 400으로 온다"
> **왜 그렇게 생각하기 쉬울까?** REST에서는 "보낸 쪽 잘못 = 4xx"가 상식이니까요.
> ✅ **사실**: SOAP 1.1에서는 Fault 종류와 상관없이 **500**이에요(5.1의 `Client` Fault도 500). `HttpServletConnection#setFaultCode()`는 SOAP 1.2의 `Sender` Fault만 400, 나머지는 500을 줘요. 그래서 클라이언트는 **Fault 내용**(`faultcode`·`faultstring`·`detail`)으로 판단해요.

> [!failure] ❌ 오해 3: "WSDL은 코드에서 자동으로 뽑아 쓰는 문서다"
> **왜 그렇게 생각하기 쉬울까?** WSDL이 실행 중에 생성되니까요.
> ✅ **사실**: 원천은 코드가 아니라 **XSD**예요. 레퍼런스는 생성 결과가 버전에 따라 조금 바뀔 수 있다며 `DefaultWsdl11Definition`은 개발 중에만 쓰고, 생성된 WSDL을 저장해 정적으로 공개(`SimpleWsdl11Definition` 또는 `wsdl-locations`)하라고 권해요. 상대에게 넘긴 계약은 고정돼야 하니까요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 상대가 SOAP 1.2로 보내면 Fault도 없이 500
> **증상**: 한 거래처의 요청만 `{"status":500,"error":"Internal Server Error","path":"/ws"}`(MVC의 JSON 오류)를 받아요.
> **원인**: 서버의 기본 메시지 팩토리는 SOAP 1.1이라, `application/soap+xml`(SOAP 1.2) 요청에 "SAAJ0533: Cannot create message: incorrect content-type for SOAP version. Got application/soap+xml; charset=utf-8, but expected text/xml"이 찍혔어요.
> **해결**: 계약이 SOAP 1.2라면 `SaajSoapMessageFactory`를 `messageFactory`라는 빈 이름으로 등록하고 `setSoapVersion(SoapVersion.SOAP_12)`로 맞춰요.

> [!warning] ⚠️ 함정 2: 레거시 XSD로 생성한 클래스가 마샬링되지 않는다
> **증상**: `MarshallingFailureException`의 원인에 `unable to marshal type "cafe.price.GetPriceRequestType" as an element because it is missing an @XmlRootElement annotation`이 있어요.
> **원인**: `<xs:element name="GetPriceRequest" type="tns:GetPriceRequestType"/>`처럼 **이름 있는 타입**을 쓰면 `xjc`가 `@XmlRootElement`를 붙이지 않고, 요소 이름은 `ObjectFactory`에만 있어요.
> **해결**: `new ObjectFactory().createGetPriceRequest(req)`로 `JAXBElement`에 감싸 보내요. 응답도 `JAXBElement<…>`로 와요.

> [!warning] ⚠️ 함정 3: WSDL의 주소가 `/ws`이거나 내부 호스트 이름
> **증상**: 5.1의 WSDL이 `location="/ws"`라 WSDL만 받은 상대 도구가 보낼 곳을 몰라요.
> **해결**: `spring.webservices.servlet.init.transformWsdlLocations: true`를 주니 `location="http://localhost:44365/ws"`처럼 요청 URL로 바뀌었어요. 프록시 뒤라면 `X-Forwarded-Proto`·`-Host`·`-Port`를 읽어요.

> [!warning] ⚠️ 함정 4: 레거시가 느려지면 우리도 멈춘다
> **원인**: SOAP 호출도 동기 HTTP 호출이라, 타임아웃이 없으면 [[07-01_HTTP_클라이언트_지도|07-01]]의 장애 전파가 그대로 일어나요.
> **해결**: `WebServiceTemplateBuilder`는 Boot 공통 HTTP 설정을 써요. `spring.http.clients.read-timeout=1s`에서 3초 걸리는 요청은 1.2초 만에 `WebServiceIOException: I/O error: Request cancelled`(원인 `HttpTimeoutException`)로 끝났어요. 재시도 · 서킷 브레이커는 [[07-04_클라이언트_실전_설정|07-04]], [[20-07_서킷_브레이커|20-07]].

> [!warning] ⚠️ 함정 5: WS-Security 모듈의 의존성을 못 받는다
> **증상**: `spring-ws-security`를 넣자 `org.opensaml:opensaml-saml-impl:5.1.6`을 받지 못해 빌드가 실패했어요(이 실행 환경).
> **원인 → 해결**: WSS4J 4가 쓰는 OpenSAML은 Maven Central에 없어요. Spring WS 4.1 릴리스 노트대로 Shibboleth 저장소(`https://build.shibboleth.net/nexus/content/repositories/releases`)를 추가하거나 사내 미러에 올려요.

**WS-Security는 짧게** — SOAP Header에 **사용자 이름 토큰**(UsernameToken) · 타임스탬프 · XML 서명 · 암호화를 넣는 표준이고, Spring WS는 `Wss4jSecurityInterceptor`로 지원해요. 보낼 때는 `securementActions`(예: `"UsernameToken Timestamp"`)와 `securementUsername`·`securementPassword`, 받을 때는 `validationActions`와 콜백 핸들러를 줘요. HTTPS가 전송 구간을 지킨다면 WS-Security는 **메시지 자체**를 지켜요.

**베스트 프랙티스**

- **받는 쪽은 XSD로 검증** — `WsConfigurer#addInterceptors()`에 `PayloadValidatingInterceptor`를 넣으면 계약 밖의 요청은 엔드포인트 전에 `Client` Fault "Validation error"(상세 `cvc-complex-type.2.4.a: Invalid content was found starting with element … menuName …`)로 돌아가요(실행 확인).
- **`@SoapFault`로 오류 설계** — 표시 없는 예외는 `SimpleSoapExceptionResolver`가 예외 메시지를 그대로 `faultstring`에 넣어요. 업무 예외만 Fault로 만들어 내부 정보를 감춰요.
- **메시지 추적 로그** — `logging.level.org.springframework.ws.client.MessageTracing=TRACE`(서버는 `…ws.server.MessageTracing`)로 봉투 전체를 찍되, 운영에선 개인정보를 가려요.
- **테스트** — `@WebServiceClientTest`·`@WebServiceServerTest` 슬라이스(`spring-boot-starter-webservices-test`, [[11-04_SpringBootTest와_슬라이스_테스트|11-04]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring WS 5.0.2 · Boot 4.1.1 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — Boot 자동 구성 (펼치기)
> - `WebServicesAutoConfiguration`: `@ConditionalOnWebApplication(type = SERVLET)` · `@ConditionalOnClass(MessageDispatcherServlet.class)` · `@ConditionalOnMissingBean(WsConfigurationSupport.class)`. 안쪽 `WsConfiguration`이 `@EnableWs`를 달아요(오해 1의 근거).
> - 서블릿 등록: `urlMapping = path + (path.endsWith("/") ? "*" : "/*")`, 이어서 `setLoadOnStartup()`, `addInitParameter`.
> - `wsdl-locations`가 있으면 `WsdlDefinitionBeanFactoryPostProcessor`가 `*.wsdl` → `SimpleWsdl11Definition`, `*.xsd` → `SimpleXsdSchema` 빈을 **확장자를 뗀 파일 이름**으로 등록해요.
> - `WebServiceTemplateAutoConfiguration`: `WebServiceMessageSenderFactory.http(ClientHttpRequestFactoryBuilder, HttpClientSettings)`(→ `ClientHttpRequestMessageSender`)와 `WebServiceTemplateBuilder`만 등록해요. 다른 HTTP 라이브러리가 없으니 `JdkClientHttpRequestFactory`가 골라졌어요(실행 확인). `new WebServiceTemplate()`은 `WebServiceTemplate.properties`의 기본값 `HttpUrlConnectionMessageSender`를 써서 Boot 공통 타임아웃이 적용되지 않아요.
>
> 📁 `spring-boot-webservices/.../autoconfigure/WebServicesAutoConfiguration.java`, `WebServicesProperties.java`, `.../client/WebServiceTemplateAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 서버 요청 한 번의 여정 (펼치기)
> 1. `MessageDispatcherServlet#doService()`: `getWsdlDefinition()`(GET + `.wsdl`) → `getXsdSchema()` → 아니면 `messageReceiverHandlerAdapter.handle(…)`.
> 2. `WebServiceMessageReceiverHandlerAdapter#handle()`: POST가 아니면 405, `InvalidXmlException`이면 400.
> 3. `WebServiceMessageReceiverObjectSupport#handleConnection()`: `connection.receive(messageFactory)` → `DefaultMessageContext` → `receiver.receive()`. Fault면 `HttpServletConnection#setFaultCode()`(`SOAP_SENDER_FAULT`만 400, 나머지 500), `NoEndpointFoundException`이면 `endpointNotFound()`(404).
> 4. 기본 수신자는 `SoapMessageDispatcher`. `MessageDispatcher#dispatch()`: `getEndpoint()` → 인터셉터 `handleRequest()` → `getEndpointAdapter()` → `adapter.invoke()` → `handleResponse()`, 예외는 `processEndpointException()`이 `EndpointExceptionResolver`에 차례로 넘겨요.
> 5. `PayloadRootAnnotationMethodEndpointMapping`은 `PayloadRootUtils.getPayloadRootQName()`으로 키를 만들어요. 같은 QName에 메서드가 둘이면 시작 시 "Cannot map endpoint …"로 실패해요.
> 6. `DefaultMethodEndpointAdapter`는 JAXB가 있으면 `XmlRootElementPayloadMethodProcessor`·`JaxbElementPayloadMethodProcessor`를 기본으로 넣어요(5.1 ③).
> 7. `@EnableWs` → `WsConfigurationSupport`가 매핑 3종(`PayloadRoot…` 순서 0, `SoapAction…` 1, `AnnotationAction…` 2), `SoapFaultAnnotationExceptionResolver`(순서 0), `SimpleSoapExceptionResolver`(맨 뒤)를 등록하고 `WsConfigurer` 콜백을 적용해요.
>
> 📁 `spring-ws-core/.../transport/http/MessageDispatcherServlet.java`, `WebServiceMessageReceiverHandlerAdapter.java`, `HttpServletConnection.java`, `.../server/MessageDispatcher.java`, `.../config/annotation/WsConfigurationSupport.java`

> [!info]- 🔬 소스 코드로 확인 3 — 클라이언트 `doSendAndReceive()` (펼치기)
> ```java
> sendRequest(connection, messageContext.getRequest());
> if (hasError(connection, messageContext.getRequest())) { … handleError(…) }   // 비정상 HTTP
> messageContext.setResponse(connection.receive(getMessageFactory()));
> if (!hasFault(connection, messageContext.getResponse())) { … responseExtractor.extractData(…) }
> else { triggerHandleFault(…); Object fallback = handleFault(connection, messageContext); … }
> ```
> - `hasError()`는 HTTP 오류여도 응답이 Fault면 오류로 보지 않아요. 그래서 500 + Fault는 `handleFault()` → 기본 `SoapFaultMessageResolver` → `SoapFaultClientException`이 돼요.
> - `ClientInterceptor#handleRequest()`가 `false`를 돌려주거나 응답을 채우면 전송을 건너뛰어요. 클라이언트용 `PayloadValidatingInterceptor`가 이 자리에 들어가요.
>
> 📁 `spring-ws-core/.../client/core/WebServiceTemplate.java`

> [!info]- 🔬 설계 의도 — MVC를 닮은 이유 (펼치기)
> 레퍼런스는 `MessageDispatcher`가 MVC의 `DispatcherServlet`을 닮았다고 해요(매핑 → 어댑터 → 인터셉터 → 예외 리졸버, [[06-02_DispatcherServlet_흐름|06-02]]). 다른 점은 라우팅 키가 URL이 아니라 **메시지 내용**이라는 것이고, 덕분에 디스패처가 HTTP에 묶이지 않아 JMS · 메일 전송(`spring-ws-support`)에도 같은 엔드포인트를 써요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2000 · 2001 · 2003 | SOAP 1.1 · WSDL 1.1 · SOAP 1.2 (W3C) | 표준의 기본 틀 |
> | Spring WS 1.0 (2007-08) · 1.5 (2008) | `@Endpoint`·`@PayloadRoot`, `MessageDispatcherServlet`, `WebServiceTemplate` · `DefaultWsdl11Definition` | 계약 우선 프레임워크 |
> | 2.0 (2011-01) · 2.2 | `@RequestPayload`·`@ResponsePayload` · `@EnableWs`·`WsConfigurer` | 지금의 모양 |
> | 3.0 (2017-10) · 4.0 (2022-11) | Spring 5 · Spring 6(`jakarta.*`, Boot 3) | 세대 교체 |
> | 4.1 (2025-05) | 2.0 이후 deprecated 제거, `WsConfigurerAdapter` deprecated, WSS4J 4 | 정리 |
> | **5.0 (2025-11)** | Spring 7 · Jakarta EE 11 기반, JSpecify, `WsConfigurerAdapter` 제거, XMLUnit 1 중단 | Boot 4의 짝 |
> | Boot 1.1 → 1.4 · 2.1 | `spring-boot-starter-ws` → `…-web-services`, `spring.webservices.path` · `WebServiceTemplateBuilder` | |
> | **Boot 4.0** | `spring-boot-webservices` 모듈, 스타터 `spring-boot-starter-webservices`(옛 이름 deprecated) | 모듈화 |
>
> Boot 4.1.1이 관리하는 Spring WS는 **5.0.2**예요. JAXB는 JDK 11에서 빠졌고 Jakarta EE 9부터 `jakarta.xml.bind`라서([[01-12_Jakarta_EE와_자바_표준|01-12]]) 옛 `javax.xml.bind` 생성 클래스는 JAXB 4용 플러그인으로 **다시 생성**해요. 반면 `wsdl4j`는 지금도 `javax.wsdl`이에요(빠지면 `NoClassDefFoundError: javax/wsdl/extensions/ExtensibilityElement`, 실행 확인). 네이티브 이미지는 아직 지원하지 않아요(Boot GraalVM 위키).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - SOAP = **XML 봉투**(Header + Body, 오류는 Fault)를 HTTP POST로. 연산은 URL이 아니라 **페이로드 루트**로 구분해요.
> - XSD는 양식, WSDL은 계약서. Spring WS는 **계약 우선**만 지원 — XSD → JAXB 생성(`jakarta.xml.bind`) → `@Endpoint`.
> - 서버: `@PayloadRoot` + `@RequestPayload`/`@ResponsePayload`, 예외는 `@SoapFault`. Boot가 서블릿을 `spring.webservices.path`(기본 `/services`)에 등록하니 `@EnableWs`는 붙이지 않아요.
> - 클라이언트: `WebServiceTemplateBuilder` + `Jaxb2Marshaller` → `marshalSendAndReceive()`, Fault는 `SoapFaultClientException`.
> - 레거시는 **어댑터 한 곳**에 가두고 REST로 감싸요.
> - 🔑 **한 문장 암기**: "**양식(XSD)이 먼저, 봉투는 프레임워크가, 레거시는 대행 창구 뒤에.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-09_HTTP_핵심|01-09 HTTP]], [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]](같은 구조), [[06-06_HttpMessageConverter|06-06 변환]], [[07-01_HTTP_클라이언트_지도|07-01 클라이언트 지도]]
- 이 장을 기반으로 하는 개념: [[07-04_클라이언트_실전_설정|07-04 타임아웃 · 재시도]] → [[20-07_서킷_브레이커|20-07 서킷 브레이커]], [[19-03_헥사고날_클린_아키텍처|19-03 어댑터]], [[11-09_계약_테스트와_문서|11-09 계약 테스트]], [[99-07_전자정부_표준프레임워크|99-07 공공 SI 환경]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 서버에 아래 요청을 보내면 HTTP 상태 코드는 각각 무엇일까요?
(a) `GetMenuRequest`에 `라떼` (b) `GetMenuRequest`에 `민트초코` (c) 페이로드 루트를 `GetPriceRequest`로 바꾼 봉투 (d) `GET /ws`

> [!success]- 정답과 해설
> (a) **200**. (b) **500** — `@SoapFault(CLIENT)`라도 SOAP 1.1 Fault는 500이에요. (c) **404** — 맞는 `@PayloadRoot`가 없어 `endpointNotFound()`, 로그에 "No endpoint mapping found for [SaajSoapMessage {…}GetPriceRequest]". (d) **405** — 메시지는 POST만 받아요. 모두 실행 결과예요.

**문제 2. (버그 찾기)** Boot 4 앱에 아래 설정만 있는데, 클라이언트가 `GET /ws/menu.wsdl`을 받지 못해요. 원인 두 가지는?

```java
@Bean
DefaultWsdl11Definition menuWsdl(XsdSchema menuSchema) { /* 5.1과 같은 설정 */ }
```

> [!success]- 정답과 해설
> ① `spring.webservices.path`가 없어 서블릿이 **`/services`에** 있어요. ② WSDL은 **빈 이름**(여기선 메서드 이름 `menuWsdl`)으로 공개돼 `/services/menuWsdl.wsdl`이에요. `path: /ws`와 `@Bean(name = "menu")`로 고쳐요.

**문제 3. (설계 선택)** 주문 · 정산 · 쿠폰 서비스가 모두 본사 SOAP 메뉴 시스템의 가격이 필요해요. 각자 `WebServiceTemplate`을 만들까요, 어댑터 하나를 둘까요?

> [!success]- 정답과 해설
> **어댑터 하나**(SOAP 호출만 맡는 모듈이나 작은 서비스)를 둬요. 생성 클래스 · WS-Security · 타임아웃 · 서킷 브레이커 · Fault 번역이 한 곳에 모여 레거시 계약이 바뀌어도 고칠 곳이 하나고, 캐시([[03-11_캐시_추상화|03-11]])로 호출 수도 줄일 수 있어요. DDD에서는 이런 경계를 **부패 방지 계층**(anti-corruption layer)이라고 해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. SOAP과 REST는 무엇이 다른가요?
> SOAP은 XML 봉투라는 정해진 메시지 형식과 WSDL 계약을 갖는 프로토콜이고, REST는 HTTP 메서드와 URL로 자원을 다루는 설계 스타일입니다. SOAP은 연산을 메시지 내용으로 구분하고 오류를 Fault로 보내며, WS-Security 같은 메시지 단위 보안 표준이 있습니다. 새 공개 API는 REST, 상대가 SOAP 계약을 요구하면 SOAP을 씁니다.
>
> ↳ **꼬리 질문**: SOAP Fault의 HTTP 상태는? → SOAP 1.1은 500이고, Spring WS는 SOAP 1.2의 Sender Fault만 400입니다. 그래서 Fault 내용으로 판단합니다.

> [!question]- Q. 계약 우선 개발이란 무엇이고, Spring WS는 왜 그것만 지원하나요?
> XSD · WSDL 계약을 먼저 쓰고 코드를 맞추는 방식입니다. 코드에서 계약을 뽑으면 XSD의 값 제한이 사라지고, 언어 고유 타입이 상호 운용성을 깨고, 리팩터링이 곧 계약 변경이 됩니다. 그래서 Spring WS는 이 방식만 지원합니다.
>
> ↳ **꼬리 질문**: REST에서의 짝은? → OpenAPI 명세를 먼저 쓰고 OpenAPI Generator로 인터페이스를 만드는 명세 우선 방식입니다.

> [!question]- Q. Spring WS 서버는 요청을 어떻게 처리하나요?
> `MessageDispatcherServlet`이 SAAJ로 SOAP 메시지를 만들고, `MessageDispatcher`가 페이로드 루트 QName으로 `@PayloadRoot` 메서드를 찾습니다. 인터셉터를 거쳐 어댑터가 JAXB로 변환해 호출하고, 예외는 `EndpointExceptionResolver`가 Fault로 바꿉니다. MVC의 DispatcherServlet과 같은 구조입니다.
>
> ↳ **꼬리 질문**: Boot에서 `@EnableWs`를 붙이면? → 자동 구성이 물러나 `MessageDispatcherServlet` 등록까지 사라집니다. 설정 추가는 `WsConfigurer`로 합니다.

> [!question]- Q. 레거시 SOAP 시스템과 연동할 때 무엇을 챙기나요?
> 생성 클래스와 SOAP 호출을 어댑터 한 곳에 가두고 내부에는 도메인 모델만 보냅니다. 타임아웃과 서킷 브레이커로 장애 전파를 막고, Fault는 업무 오류와 시스템 오류로 나눠 번역합니다. SOAP 버전 · WS-Security 규격은 상대 계약을 그대로 맞춥니다.
>
> ↳ **꼬리 질문**: 생성 클래스에 `@XmlRootElement`가 없으면? → `ObjectFactory`의 `create…()`로 `JAXBElement`에 감싸 보냅니다.

---

## ✅ 셀프 체크

- [ ] Envelope · Header · Body · Fault와 WSDL · XSD의 역할을 그림 없이 설명할 수 있다
- [ ] XSD에서 JAXB 클래스를 생성하고 `@Endpoint`·`@PayloadRoot`로 서비스를 만들어 curl로 호출할 수 있다
- [ ] `WebServiceTemplateBuilder`와 `Jaxb2Marshaller`로 호출하고 `SoapFaultClientException`을 처리할 수 있다
- [ ] `spring.webservices.*`·`spring.http.clients.*`로 경로 · WSDL 주소 · 타임아웃을 바꿀 수 있다
- [ ] 레거시 SOAP을 감싸는 어댑터의 책임(모델 · Fault 번역, 타임아웃)을 말할 수 있다

## 📚 참고 자료

- [Spring Web Services Reference](https://docs.spring.io/spring-ws/docs/current/reference/html/) — 확인 2026-11-05 (원본 v5.0.2 `spring-ws-docs/src/docs/asciidoc/*.adoc`)
- [Spring Boot Reference — Web Services](https://docs.spring.io/spring-boot/reference/io/webservices.html) — 확인 2026-11-05
- [Spring Web Services 5.0 Release Notes](https://github.com/spring-projects/spring-ws/wiki/Spring-Web-Services-5.0-Release-Notes) · [4.1 Release Notes](https://github.com/spring-projects/spring-ws/wiki/Spring-Web-Services-4.1-Release-Notes) — 확인 2026-11-05
- [Spring Boot 4.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) (스타터 이름 변경), Boot 1.1 · 1.4 · 2.6 릴리스 노트, GraalVM 위키 — 확인 2026-11-05
- 소스 대조: `spring-ws` v5.0.2 — 8절의 클래스들, `PayloadValidatingInterceptor`, `Wss4jSecurityInterceptor`, `SaajSoapMessageFactory`, `LocationTransformerObjectSupport`, `@since` 표기 / `spring-boot` v4.1.1 — `spring-boot-webservices` 모듈(자동 구성 · `WebServicesProperties` · 설정 메타데이터 · `WebServiceTemplateBuilder`), 스타터 3종, `spring-boot-dependencies`(Spring WS 5.0.2, JAXB 4.0.9) / `spring-framework` v7.0.9 — `Jaxb2Marshaller`
- 릴리스 날짜: Maven Central 배포일로 확인. SOAP · WSDL의 W3C 연도는 일반 지식(원문 미대조)
- 실행 확인: 5장 예제 전부(JAXB 생성 · 상태 코드 5종 · WSDL · 클라이언트 · 어댑터)와 6~7장의 `@EnableWs` · SOAP 1.2 · `@XmlRootElement` · `transformWsdlLocations` · 타임아웃 · XSD 검증 · wsdl4j · `spring-ws-security` 사례 (Boot 4.1.1 · JDK 21, jaxb2-maven-plugin 4.2.0)

---

⬅️ 이전: [[07-06_Spring_gRPC|07-06 Spring gRPC]] · 🗺 [[07-00_HTTP_클라이언트와_API_개요|파트 지도]] · ➡️ 다음: [[08-01_JDBC와_커넥션_풀|08-01 JDBC 기초와 DataSource · 커넥션 풀(HikariCP)]]
