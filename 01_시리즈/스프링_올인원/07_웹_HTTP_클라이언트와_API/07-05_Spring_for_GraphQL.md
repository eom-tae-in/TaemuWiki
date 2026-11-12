---
id: "07-05"
title: "Spring for GraphQL"
part: "07 HTTP 클라이언트와 다양한 API 스타일"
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

# 07-05. Spring for GraphQL

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 클라이언트가 원하는 필드만 골라 받게 하려면?
>
> 이 장을 마치면,
> - REST의 **과다 조회·과소 조회**와 GraphQL의 해법을 **설명할 수 있어요**
> - 스키마(SDL)에 Query·Mutation·Subscription을 정의하고 `@QueryMapping`·`@SchemaMapping`·`@Argument`로 **연결할 수 있어요**
> - N+1을 로그로 찾아 `@BatchMapping`으로 **고칠 수 있어요**
> - 오류 응답 형식·커서 페이지네이션·쿼리 제한·보안을 **설정할 수 있어요**
> - REST와 GraphQL 중 상황에 맞는 것을 **고를 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[06-19_REST_API_설계_실전|06-19 REST API 설계]], [[15-03_Mono와_Flux|15-03 Mono와 Flux]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 · Spring for GraphQL 2.0 (확인 2026-11-05)

> **한 줄 요약**: 서버는 **스키마**로 "줄 수 있는 것"을 공개하고, 클라이언트는 **쿼리**로 "필요한 것"을 골라 `POST /graphql`에 보내요. Spring for GraphQL은 스키마 필드마다 `@Controller` 메서드를 연결하고, 고른 필드의 메서드만 실행해 **쿼리 모양 그대로** 돌려줘요.

🗺 **지금 어디쯤?** `웹` › `07 HTTP 클라이언트와 다양한 API 스타일` › **Spring for GraphQL** — 앞 장까지는 남의 서버를 부르는 HTTP 클라이언트를 다뤘어요. 이 장부터는 REST가 아닌 API 스타일을 서버 쪽에서 만들어요. 다음 장에서는 서비스 간 고성능 통신용 **gRPC**를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **GraphQL** | 필요한 필드를 **쿼리 언어로 골라** 요청하는 API 방식. 페이스북이 2015년에 명세를 공개했어요 |
| **스키마 · SDL** | API가 줄 수 있는 타입·필드의 목록(계약서). SDL(Schema Definition Language)로 써요 |
| **Query / Mutation / Subscription** | 읽기 / 쓰기 / 변화를 **계속 받아 보기(스트림)**. 스키마의 세 시작점(루트 타입)이에요 |
| **과다 조회 / 과소 조회** | 필요 없는 필드까지 받음(over-fetching) / 한 화면에 요청을 여러 번 보냄(under-fetching) |
| **DataFetcher(리졸버)** | 필드 **하나의 값을 구하는 함수**. Spring에서는 `@Controller` 메서드가 이 역할을 해요 |
| **N+1** | 목록 1번 + 항목마다 1번씩 추가 조회가 일어남 |
| **DataLoader** | 같은 요청 안의 개별 조회를 **모았다가 한 번에** 처리하는 도우미 |
| **커서 · Connection** | "이 항목 다음부터"를 가리키는 표시 / 커서 기반 페이지를 담는 표준 응답 모양 |
| **인트로스펙션(introspection)** | 스키마 자체를 쿼리로 묻는 기능. 개발 도구의 자동 완성이 써요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 메뉴 API는 REST로 `GET /menus` 하나예요. 그런데 화면마다 필요한 게 달라요.

| 화면 | 필요한 것 | REST로 받으면 |
|---|---|---|
| 모바일 메뉴판 | 이름·가격 | 설명·원산지·영양 정보까지 다 와요 → **과다 조회** |
| 키오스크 | 이름·가격·**재고** | `GET /menus` 후 메뉴마다 `GET /stocks/{name}` → **과소 조회**(요청 1 + N번) |
| 점주 주문 화면 | 주문 + 메뉴 + 재고 | `GET /orders/7` → `/menus/라떼` → `/stocks/라떼`, 왕복 3번 |

화면별 엔드포인트(`/mobile/menus`)나 `?fields=name,price`로 버텨도, 화면이 늘수록 규칙이 늘고 서버 배포가 화면 배포에 묶여요. 모바일에서는 왕복 횟수가 곧 체감 속도예요.

**해결 아이디어**: 서버는 "줄 수 있는 것"의 **목록(스키마)**만 공개하고, 클라이언트가 "필요한 것"을 **한 번의 요청(쿼리)**으로 골라 보내자. 서버는 고른 필드만 계산해 같은 모양으로 돌려주자. 이게 GraphQL이에요. 다만 REST의 '상위 버전'이 아니라, 화면이 다양하고 데이터가 그래프처럼 얽힌 경우에 강한 **다른 도구**예요(4.5절).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> REST는 **세트 메뉴**예요. 구성이 정해져 있어 쿠키가 필요 없어도 같이 오고(과다), 음료를 더 원하면 카운터에 다시 가야 해요(과소).
>
> GraphQL은 **체크 주문서**예요. 매장 벽에는 주문서에 쓸 수 있는 항목과 형식을 적은 **공식 메뉴판**(스키마)이 걸려 있어요. 손님은 주문서에 원하는 항목만 체크해 카운터 한 곳(`/graphql`)에 내요. 카운터 직원은 메뉴판에 없는 항목이 있으면 돌려보내고(검증), 체크된 항목마다 **담당 직원**(DataFetcher)에게 맡겨요. 재고 담당은 항목마다 창고를 오가지 않고 **장보기 목록**처럼 모아 한 번에 다녀와요(DataLoader). 결과는 주문서와 같은 칸 순서로 한 쟁반에 나와요.
>
> **비유와 실제가 다른 점**: 카페는 한 항목이 안 되면 주문을 다시 받지만, GraphQL은 **되는 필드는 채우고 실패한 필드만 `null` + `errors`**로 돌려줘요(부분 성공). 주문서는 종이 한 장이 한계지만 쿼리는 **얼마든지 깊고 크게** 쓸 수 있어 서버가 한도를 정해야 해요(7장 함정 3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 요청 한 번의 흐름

키오스크가 `{ menus { name stock } }`을 보낸다고 해 볼게요.

1. **POST 한 곳으로** — 모든 요청은 `POST /graphql`에 JSON `{"query": "...", "variables": {...}}`으로 와요. 주소가 아니라 **본문의 쿼리**가 할 일을 정해요.
2. **파싱·검증** — 엔진이 쿼리를 스키마와 대조해요. 없는 필드(`calories`)를 물으면 **아무것도 실행하지 않고** 오류를 돌려줘요.
3. **루트부터 실행** — `Query.menus`의 DataFetcher(`menus()` 메서드)가 메뉴 4개를 돌려줘요.
4. **고른 필드만 내려가며** — 메뉴마다 `name`은 레코드 접근자로, `stock`은 연결된 메서드로 구해요. 고르지 않은 `price`는 **아무도 계산하지 않아요**.
5. **쿼리 모양 그대로** — 결과를 `data`에 쿼리와 같은 모양으로 담고, 실패한 필드는 `errors` 배열에 넣어요.

```mermaid
flowchart LR
    C["클라이언트<br>POST /graphql"] --> V["파싱 · 스키마 검증"]
    V --> Q["Query.menus<br>menus()"]
    Q --> N["Menu.name<br>(레코드 접근자)"]
    Q --> S["Menu.stock<br>@SchemaMapping / @BatchMapping"]
    N --> R["data + errors<br>쿼리와 같은 모양"]
    S --> R
```

### 4.2 스키마 — 계약서가 먼저

스키마는 `src/main/resources/graphql/` 아래 `.graphqls` 파일에 써요. **스키마 파일이 없으면 GraphQL 자동 구성 자체가 꺼져요**.

| 문법 | 뜻 | 예 |
|---|---|---|
| `type` · `!` · `[ ]` | 출력 타입 · null 불가 · 목록 | `type Menu { name: String! }`, `[Menu!]!` |
| `input` · `enum` | 입력 전용 타입 · 정해진 값 | `input OrderInput { … }`, `enum OrderStatus { … }` |
| 인자 | 필드에 붙는 매개변수 | `menu(name: String!): Menu` |

| 루트 타입 | 하는 일 | REST로 치면 | Spring 애노테이션 |
|---|---|---|---|
| `Query` | 읽기 | `GET` | `@QueryMapping` |
| `Mutation` | 쓰기 | `POST`·`PUT`·`DELETE` | `@MutationMapping` |
| `Subscription` | 변화 스트림 | SSE·WebSocket | `@SubscriptionMapping` |

### 4.3 Spring for GraphQL의 구성

Spring for GraphQL은 자바 엔진 **GraphQL Java** 위의 얇은 층이에요. 엔진은 파싱·검증·실행을, Spring은 **전송·애노테이션 컨트롤러·Boot 자동 구성**을 맡아요.

| 애노테이션 | 연결 대상 | 이름 규칙(생략 시) |
|---|---|---|
| `@QueryMapping` / `@MutationMapping` / `@SubscriptionMapping` | `Query`/`Mutation`/`Subscription`의 필드 | 필드 이름 = 메서드 이름 |
| `@SchemaMapping` | 아무 타입의 필드 (`Menu.stock`) | 타입 = 부모 파라미터의 클래스 이름 |
| `@BatchMapping` | 아무 타입의 필드, **묶어서** 조회 | 타입 = `List<부모>`의 원소 클래스 이름 |
| `@Argument` | 필드 인자 → 메서드 파라미터 | 인자 이름 = 파라미터 이름(`-parameters` 필요) |

메서드가 없는 필드는 엔진의 기본 DataFetcher가 부모 객체의 **같은 이름 프로퍼티**(getter·레코드 접근자·맵 키)에서 꺼내요. 그래서 `Menu.name`엔 메서드가 필요 없어요.

### 4.4 N+1과 DataLoader

`@SchemaMapping`은 **부모 하나당 한 번** 호출돼요. 메뉴가 4개면 `stock(menu)`가 4번, 루트 조회 1번 + N번이라 **N+1**이에요. 클라이언트가 쿼리를 정하니 서버 개발자가 모르는 사이 생기기 쉬워요.

**DataLoader**는 이렇게 풀어요. ① 메뉴마다 바로 조회하지 않고 키(메뉴)를 **장보기 목록에 적기만** 해요(`load(key)` → 미래 값). ② 같은 깊이의 필드가 다 적히면 엔진이 **한 번에 디스패치**해요. ③ 결과를 키별로 나눠 미래 값을 채워요. ④ 같은 요청 안의 같은 키는 **한 번만** 조회해요. `@BatchMapping`은 이 과정을 메서드 하나로 줄여 줘요(5.2).

### 4.5 REST와 비교 — 언제 쓰지 말아야 하나

| 관점 | REST | GraphQL |
|---|---|---|
| 엔드포인트 | 자원마다 URL | `POST /graphql` 하나 |
| HTTP 캐시 | `GET` + `ETag`로 브라우저·CDN 캐시 | POST 하나라 **HTTP 캐시를 거의 못 씀** |
| 오류 | 상태 코드(404·409…) | 실행 오류도 **200 + `errors`** (6장 오해 2) |
| 서버 비용 예측 | 엔드포인트별로 예측 가능 | 쿼리마다 달라 **깊이·복잡도 제한** 필요 |
| 파일 업로드 | 멀티파트로 자연스러움 | 비공식 명세뿐, Spring은 직접 지원 안 함 |

**GraphQL이 맞는 곳**: 화면 종류가 많은 앱, 한 화면이 얽힌 여러 자원을 모아야 할 때, 여러 백엔드를 한 API로 묶는 **BFF**(Backend For Frontend). **쓰지 말아야 할 곳**: 단순 CRUD, CDN 캐시가 중요한 공개 API, 파일·스트리밍 중심 API, 서비스 간 내부 호출(→ [[07-06_Spring_gRPC|07-06 gRPC]]), 쿼리 비용 제한·N+1 감시를 운영할 여력이 없을 때.

---

## 5. 🟡 코드로 보기

> `package`·`import`는 생략했어요. 출력은 Boot 4.1.1(Spring for GraphQL 2.0.5, JDK 21) 앱의 **실제 응답**이에요. `curl`의 `-H 'Content-Type: application/json'`은 줄였어요.

### 5.1 최소 예제 — 스키마 하나, 컨트롤러 하나

의존성은 `spring-boot-starter-graphql`과 `spring-boot-starter-webmvc` 두 개예요(①).

```graphql
# src/main/resources/graphql/schema.graphqls    ②
type Query { menus: [Menu!]! }
type Menu  { name: String!  price: Int! }
```

```java
record Menu(String name, int price) {}

@Controller                                          // ③
public class MenuController {
    private final MenuRepository menuRepository;
    MenuController(MenuRepository menuRepository) { this.menuRepository = menuRepository; }

    @QueryMapping                                    // ④ Query.menus ← 메서드 이름
    public List<Menu> menus() { return menuRepository.findAll(); }
}
```

```text
# 시작 로그 (발췌)
GraphQL schema inspection:
	Unmapped fields: {}  Unmapped registrations: {}  Unmapped arguments: {} …   ⑤
GraphQL endpoint HTTP POST /graphql

$ curl -s localhost:8080/graphql -d '{"query":"{ menus { name price } }"}'
{"data":{"menus":[{"name":"아메리카노","price":4500},{"name":"라떼","price":5000},{"name":"모카","price":5500},{"name":"콜드브루","price":4800}]}}
$ curl -s localhost:8080/graphql -d '{"query":"{ menus { name } }"}'          ⑥
{"data":{"menus":[{"name":"아메리카노"},{"name":"라떼"},{"name":"모카"},{"name":"콜드브루"}]}}
$ curl -i localhost:8080/graphql                                             ⑦
HTTP/1.1 405
Allow: POST
```

① 스타터는 엔진만 줘요. HTTP 전송은 Web MVC나 WebFlux 스타터가 맡아요.
② Boot는 `classpath:graphql/**/`의 `.graphqls`·`.gqls`를 모두 읽어 합쳐요(`spring.graphql.schema.locations`).
③ `@RestController`가 아니에요. 반환값은 HTTP 본문이 아니라 **필드 값**이에요.
④ 이름이 다르면 `@QueryMapping("menus")`처럼 적어요. ⑤ 스키마와 컨트롤러를 맞춰 본 **검사 보고서**예요(함정 1).
⑥ 필드만 바꿔 보냈더니 `price`가 사라졌어요. 이 장의 질문에 대한 답이에요. ⑦ Boot의 라우트는 POST만 받아요.

### 5.2 실무 예제 — Spring Café 메뉴·주문 API

```graphql
type Query {
    menus: [Menu!]!
    menu(name: String!): Menu
    orders(first: Int, after: String): OrderConnection      # ① 정의 안 해도 자동 생성
}
type Mutation     { placeOrder(input: OrderInput!): Order! }
type Subscription { orderStatus(orderId: ID!): OrderStatus! }
type Menu  { name: String!  price: Int!  stock: Int! }
type Order { id: ID!  memberName: String!  menu: Menu!  quantity: Int!  status: OrderStatus! }
enum OrderStatus { ORDERED PAID COMPLETED CANCELED }
input OrderInput { memberName: String!  menuName: String!  quantity: Int! }
```

```java
// Order(id, memberName, menuName, quantity, status)·OrderInput은 레코드, 저장소·생성자 생략
@Controller
public class OrderController {
    @MutationMapping
    public Order placeOrder(@Argument OrderInput input) {                 // ② 입력 → 레코드 생성자
        if (input.quantity() < 1) throw new IllegalArgumentException("수량은 1 이상이어야 해요");
        menuRepository.findByName(input.menuName()).orElseThrow(() -> new MenuNotFoundException(input.menuName()));
        return orderRepository.save(new Order(null, input.memberName(), input.menuName(), input.quantity(), OrderStatus.ORDERED));
    }

    @SchemaMapping                                                         // ③ Order.menu
    public Menu menu(Order order) { return menuRepository.findByName(order.menuName()).orElseThrow(); }

    @QueryMapping
    public Window<Order> orders(ScrollSubrange subrange) {                // ④ first/after → 위치·개수
        long offset = subrange.position().map(p -> ((OffsetScrollPosition) p).getOffset() + 1).orElse(0L);
        int count = subrange.count().orElse(2);
        List<Order> all = orderRepository.findAll();
        List<Order> page = all.stream().skip(offset).limit(count).toList();
        return Window.from(page, i -> ScrollPosition.offset(offset + i), offset + count < all.size());
    }

    @SubscriptionMapping                                                   // ⑤ Flux = 스트림
    public Flux<OrderStatus> orderStatus(@Argument Long orderId) {
        return Flux.just(OrderStatus.PAID, OrderStatus.COMPLETED).delayElements(Duration.ofMillis(300));
    }
}
```

```text
$ curl -s localhost:8080/graphql -d '{"query":"mutation($in: OrderInput!) { placeOrder(input: $in) { id status menu { name } } }",
                                      "variables":{"in":{"memberName":"민지","menuName":"라떼","quantity":2}}}'
{"data":{"placeOrder":{"id":"6","status":"ORDERED","menu":{"name":"라떼"}}}}

$ curl -s localhost:8080/graphql -d '{"query":"{ orders(first: 2) { edges { cursor node { id } } pageInfo { hasNextPage endCursor } } }"}'
{"data":{"orders":{"edges":[{"cursor":"T18w","node":{"id":"1"}},{"cursor":"T18x","node":{"id":"2"}}],
  "pageInfo":{"hasNextPage":true,"endCursor":"T18x"}}}}        # after: "T18x"로 다시 → id 3, 4
```

① 이름이 `Connection`으로 끝나면 Boot가 등록한 `ConnectionTypeDefinitionConfigurer`가 `OrderConnection`·`OrderEdge`·`PageInfo` 타입을 만들어 줘요.
② 값은 쿼리에 박지 말고 `variables`로 보내요. `@Argument`는 입력 맵을 레코드 **생성자**로 바인딩해요. ③ `Order`엔 `menuName`뿐인데 스키마의 `menu`는 객체라, 부모(`Order`)를 받는 메서드를 연결해요.
④ `spring-data-commons`가 있으면 커서 전략이 자동 등록돼 `first`·`after`가 `ScrollSubrange`로, `Window`가 Connection으로 바뀌어요. 커서 `T18x`는 `O_1`(오프셋 1)의 Base64예요. 실무에선 리포지토리가 `Window`를 돌려줘요([[10-03_페이징과_정렬|10-03]]).
⑤ `Flux`의 값이 생길 때마다 클라이언트에 밀어 줘요(5.3).

**N+1과 `@BatchMapping`** — `Menu.stock`을 두 방식으로 연결하고 `{ orders(first: 5) { edges { node { menu { name stock } } } } }`을 보냈어요.

```java
@SchemaMapping                                             // ⑥ 방식 A: 부모 하나당 한 번
public int stock(Menu menu) { return stockRepository.findByMenuName(menu.name()); }

@BatchMapping                                              // ⑦ 방식 B: 모아서 한 번
public Map<Menu, Integer> stock(List<Menu> menus) {
    Map<String, Integer> byName = stockRepository.findAllByMenuNames(menus.stream().map(Menu::name).toList());
    return menus.stream().collect(Collectors.toMap(m -> m, m -> byName.get(m.name())));
}
```

```text
# 방식 A — 주문 5건이라 5번
재고 조회 1건: 아메리카노 / 라떼 / 모카 / 콜드브루 / 아메리카노   (5줄)
# 방식 B — 한 번, 아메리카노 중복은 DataLoader가 합침
재고 일괄 조회 4건: [아메리카노, 라떼, 모카, 콜드브루]
```

⑥ 응답은 같고 로그만 달라요. 별칭으로 `menus`를 두 번 물으면 A는 8번, B는 그대로 1번이에요. ⑦ 키는 부모 객체라 **`equals`·`hashCode`가 맞아야** 해요(레코드는 자동). 부모와 **같은 순서의** `List`를 돌려줘도 돼요. 부모의 인자가 필요하면 `BatchLoaderRegistry`에 직접 등록해요.

**오류 처리** — `DataFetcherExceptionResolverAdapter`를 상속한 빈을 두면 Boot가 엔진에 등록해 예외를 GraphQL 오류로 바꿔요.

```java
@Component
public class CafeExceptionResolver extends DataFetcherExceptionResolverAdapter {
    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        if (ex instanceof MenuNotFoundException) {
            return GraphqlErrorBuilder.newError(env)          // ⑧ path·locations 자동
                    .errorType(ErrorType.NOT_FOUND).message(ex.getMessage()).build();
        }
        return null;                                          // ⑨ 다음 리졸버에게
    }
}
```

```text
$ curl -s localhost:8080/graphql -d '{"query":"{ menu(name: \"녹차\") { name price } }"}'
{"errors":[{"message":"메뉴를 찾을 수 없어요: 녹차","locations":[{"line":1,"column":3}],"path":["menu"],
  "extensions":{"classification":"NOT_FOUND"}}],"data":{"menu":null}}
$ curl -s localhost:8080/graphql -d '{"query":"mutation { placeOrder(input: {memberName: \"민지\", menuName: \"라떼\", quantity: 0}) { id } }"}'
{"errors":[{"message":"INTERNAL_ERROR for 1def56e4-…","locations":[…],"path":["placeOrder"],"extensions":{"classification":"INTERNAL_ERROR"}}],"data":null}
# 서버 로그: ERROR … ExceptionResolversExceptionHandler : Unresolved IllegalArgumentException for executionId 1def56e4-…
```

⑧ `ErrorType`(`BAD_REQUEST`·`UNAUTHORIZED`·`FORBIDDEN`·`NOT_FOUND`·`INTERNAL_ERROR`)은 `extensions.classification`에 들어가요.
⑨ 처리되지 않은 예외는 **메시지를 숨긴** `INTERNAL_ERROR for <executionId>`가 되고, 같은 ID로 ERROR 로그가 남아요. 두 번째 `data`가 통째로 `null`인 건 `Order!`가 null 불가라 null이 **부모까지 번졌기** 때문이에요. `@GraphQlExceptionHandler` 메서드로도 처리할 수 있어요.

### 5.3 전송 · GraphiQL · 클라이언트

```yaml
spring:
  graphql:
    graphiql.enabled: true              # ① /graphiql 브라우저 IDE (DevTools면 기본 true)
    schema.printer.enabled: true        # ② GET /graphql/schema 로 스키마 텍스트
    websocket.path: /graphql-ws         # ③ WebSocket 끝점 (기본 꺼짐)
```

```text
$ curl -s -N localhost:8080/graphql -H 'Accept: text/event-stream' -d '{"query":"subscription { orderStatus(orderId: 6) }"}'
event:next
data:{"data":{"orderStatus":"PAID"}}
event:next
data:{"data":{"orderStatus":"COMPLETED"}}
event:complete          (이벤트 사이 빈 줄 생략)
```

① GraphiQL은 esm.sh CDN에서 스크립트를 받으니 운영에서는 꺼요. ② 스키마를 프론트엔드와 공유할 때 써요. ③ Servlet 앱은 `spring-boot-starter-websocket`도 필요해요(프로토콜 `graphql-ws`). Subscription은 위처럼 같은 `/graphql`에 `Accept: text/event-stream`을 보내 **SSE**로도 받아요. 전송 방식 비교는 [[15-13_SSE_WebSocket_RSocket|15-13]]에 있어요.

다른 GraphQL 서버를 부를 때는 `GraphQlClient`를 직접 만들어요(Boot는 HTTP용을 자동 구성하지 않아요).

```java
HttpSyncGraphQlClient sync = HttpSyncGraphQlClient.create(RestClient.create(url));      // RestClient 기반
List<MenuView> menus = sync.document("{ menus { name price } }").retrieveSync("menus").toEntityList(MenuView.class);

HttpGraphQlClient async = HttpGraphQlClient.create(WebClient.create(url));             // WebClient 기반
MenuView latte = async.document("query($n: String!) { menu(name: $n) { name price } }")
        .variable("n", "라떼").retrieve("menu").toEntity(MenuView.class).block();
// 출력: sync  → [MenuView[name=아메리카노, price=4500], …]   async → MenuView[name=라떼, price=5000]
```

`retrieve("menu")`는 `data.menu`만 디코딩해요. 그 값이 `null`이고 오류가 있으면(`"녹차"`) `FieldAccessException`이에요. 타임아웃은 하부 클라이언트에 걸어요([[07-04_클라이언트_실전_설정|07-04]]).

### 5.4 테스트 — 짧게

```java
@GraphQlTest(MenuController.class) @Import(MenuRepository.class)   // GraphQL 관련 빈만, 웹 서버 없이
class MenuControllerTest {
    @Autowired GraphQlTester graphQlTester;
    @Test void 없는_메뉴는_NOT_FOUND() {
        graphQlTester.document("{ menu(name: \"녹차\") { name } }").execute()
                .errors().expect(e -> e.getErrorType() == ErrorType.NOT_FOUND).verify().path("menu").valueIsNull();
    }
}   // 출력: Tests run: 2, Failures: 0 (spring-boot-starter-graphql-test)
```

슬라이스 테스트 전반은 [[11-04_SpringBootTest와_슬라이스_테스트|11-04]]에서 다뤄요.

> [!example] 🧪 직접 해보기
> 1. `{ menus { name calories } }`를 보내 보세요. `Accept`가 없으면 **200** + `ValidationError`, `-H 'Accept: application/graphql-response+json'`이면 **400**이에요(6장 오해 2).
> 2. 방식 A로 `{ menus { name } }`을 보내면 "재고 조회" 로그는 몇 줄일까요? (**0줄**. `stock`을 고르지 않았으니 메서드가 불리지 않아요.)

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "GraphQL은 REST의 다음 세대라 항상 더 빠르다"
> **왜 그렇게 생각하기 쉬울까?** 왕복과 응답 크기가 주는 장면을 먼저 보니까요.
> ✅ **사실**: 네트워크 왕복은 줄지만 **서버 비용은 숨기 쉬워요**. 필드별 리졸버라 N+1이 기본값이고(5.2 방식 A), POST 하나라 HTTP 캐시·CDN을 못 써요. 단순 CRUD나 캐시가 중요한 공개 API는 REST가 더 빠르고 쉬워요(4.5절).

> [!failure] ❌ 오해 2: "오류가 나면 HTTP 4xx·5xx가 온다"
> **왜 그렇게 생각하기 쉬울까?** REST에선 상태 코드가 곧 결과니까요([[06-08_응답_만들기와_ProblemDetail|06-08]]).
> ✅ **사실**: 실행이 시작된 뒤의 오류(없는 메뉴, 처리 안 된 예외)는 **항상 200**과 `errors` 배열이에요. 성공 필드와 실패 필드가 한 응답에 섞일 수 있으니까요. 실행 전의 문법·검증 오류만 다른데, `Accept: application/graphql-response+json`이면 **400**, `application/json`이나 `*/*`면 **200**이에요(실행 확인, 8장 🔬 2). 클라이언트는 상태 코드가 아니라 `errors`를 봐야 해요.

> [!failure] ❌ 오해 3: "필드를 골라 받으면 DB 조회도 그만큼 줄어든다"
> **왜 그렇게 생각하기 쉬울까?** 응답에서 `price`가 빠지니까요.
> ✅ **사실**: **별도 리졸버가 있는 필드**(`stock`)만 건너뛰어요. `menus()`는 여전히 `Menu` 전체를 읽고, 엔진은 고른 필드만 JSON에 담을 뿐이에요. 무거운 필드는 별도 `@SchemaMapping`으로 떼거나, `DataFetchingFieldSelectionSet` 파라미터로 고른 필드를 보고 조회를 바꿔요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 스키마와 컨트롤러가 어긋났는데 앱은 잘 뜬다
> **증상**: 스키마의 필드가 응답에서 늘 `null`이에요.
> **원인**: 메서드 이름·`@Argument` 이름이 스키마와 달라 엉뚱한 좌표에 등록됐어요. GraphQL Java는 이걸 검사하지 않고, Boot는 시작 시 **검사 보고서를 INFO로만** 찍고 계속 떠요(`spring.graphql.schema.inspection.enabled`, 기본 `true`).
> **해결**: 어긋나면 **시작을 실패**시켜요. 아래는 실제 로그예요.
> ```java
> @Bean
> GraphQlSourceBuilderCustomizer failOnSchemaMismatch() {        // Boot의 logger::info 소비자를 대체
>     return builder -> builder.inspectSchemaMappings(report -> {
>         if (!report.unmappedFields().isEmpty() || !report.unmappedRegistrations().isEmpty()
>                 || !report.unmappedArguments().isEmpty()) {
>             throw new IllegalStateException("스키마와 컨트롤러가 맞지 않아요\n" + report);
>         }
>     });
> }
> ```
> ```text
> GraphQL schema inspection:
> 	Unmapped fields: {Menu=[description]}                                       ← 값을 줄 곳 없음
> 	Unmapped registrations: {Menu.calories=MismatchController#calories[1 args]}  ← 스키마에 없는 필드
> 	Unmapped arguments: {MismatchController#menusByCategory[1 args]=[type]}     ← 인자 이름 불일치
> ERROR … Application run failed … Caused by: java.lang.IllegalStateException: 스키마와 컨트롤러가 맞지 않아요
> ```

> [!warning] ⚠️ 함정 2: 목록 아래의 `@SchemaMapping`이 운영에서 터진다
> **증상·원인**: 주문이 늘자 화면이 느려져요. 목록 아래의 `@SchemaMapping`은 원소 수만큼, 중첩되면 곱으로 불려요.
> **해결**: 목록 안 연관 필드는 처음부터 `@BatchMapping`으로 만들고, 많으면 `maxBatchSize`로 나눠요. JPA의 N+1은 원인이 달라요([[09-13_N+1_문제|09-13]]).

> [!warning] ⚠️ 함정 3: 거대한 쿼리 한 방에 서버가 멈춘다
> **증상·원인**: 별칭·중첩 쿼리 하나가 CPU를 다 써요. 클라이언트가 쿼리를 정하니 **요청 하나의 비용에 상한이 없어요**.
> **해결**: GraphQL Java의 `Instrumentation`을 빈으로 두면 Boot가 엔진에 붙여요. 아래는 `orders.edges.node.menu.stock`(깊이 5)과 `menus` 별칭 6번(필드마다 1점)의 실제 응답이에요.
> ```java
> @Bean MaxQueryDepthInstrumentation maxQueryDepth() { return new MaxQueryDepthInstrumentation(4); }
> @Bean MaxQueryComplexityInstrumentation maxQueryComplexity() { return new MaxQueryComplexityInstrumentation(20); }
> // {"errors":[{"message":"maximum query depth exceeded 5 > 4","extensions":{"classification":"ExecutionAborted"}}]}
> // {"errors":[{"message":"maximum query complexity exceeded 22 > 20","extensions":{"classification":"ExecutionAborted"}}]}
> ```
> 시간은 `TimeoutWebGraphQlInterceptor` 빈으로 끊어요. `spring.graphql.schema.introspection.enabled=false`는 `Introspection.enabledJvmWide(false)`라 **JVM 전체**에 걸려요.

> [!warning] ⚠️ 함정 4: URL 보안만 걸고 끝냈다
> **증상·원인**: 손님 계정으로 가격 변경 뮤테이션까지 됐어요. 모든 연산이 **한 URL**이라 URL 단위 인가로는 연산·필드를 구분하지 못해요.
> **해결**: 인증은 URL에, 인가는 **서비스 메서드의 `@PreAuthorize`**로 걸어요([[13-08_메서드_보안|13-08]]). Spring Security가 있으면 Boot가 `SecurityDataFetcherExceptionResolver`를 등록해 `AccessDeniedException`을 익명이면 `UNAUTHORIZED`, 로그인 상태면 `FORBIDDEN`으로 바꿔요. CORS는 `spring.graphql.cors.*`로 열어요.

**베스트 프랙티스**

- **스키마 먼저** — 프론트엔드와 스키마 파일로 합의하고, 검사 보고서로 어긋남을 막아요.
- **null 설계** — `!`를 남발하면 필드 하나의 오류가 부모를 통째로 `null`로 만들어요(5.2 ⑨). 실패할 수 있는 필드는 nullable로.
- **한도는 첫 배포부터** — 깊이·복잡도·타임아웃, 운영에서 인트로스펙션·GraphiQL 끄기.

---

## 8. 🔴 깊이 파기 — 내부 구현

Spring for GraphQL 2.0.5 · Boot 4.1.1 소스로 "시작 → 요청 하나 → 묶음 조회·오류"를 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 시작: 스키마와 컨트롤러를 엮기 (펼치기)
> 1. `GraphQlAutoConfiguration`은 `@ConditionalOnGraphQlSchema`라 스키마 파일이 없으면 빠져요. `graphQlSource()`는 예외 리졸버·`Instrumentation` 빈을 넣은 뒤 이 순서로 빌더를 채워요.
>    ```java
>    if (properties.getSchema().getInspection().isEnabled()) builder.inspectSchemaMappings(logger::info);
>    builder.configureTypeDefinitions(new ConnectionTypeDefinitionConfigurer());
>    wiringConfigurers.orderedStream().forEach(builder::configureRuntimeWiring);  // AnnotatedControllerConfigurer
>    sourceCustomizers.orderedStream().forEach((c) -> c.customize(builder));     // 함정 1이 소비자를 교체
>    ```
> 2. `AnnotatedControllerConfigurer#configure(RuntimeWiring.Builder)` → `detectHandlerMethods()`가 `@Controller` 빈의 메서드를 모으고, `getMappingInfo()`가 타입 이름을 정해요(애노테이션 → 클래스의 `@SchemaMapping` → 소스 파라미터나 `List` 원소의 `getSimpleName()`). 같은 좌표에 둘이면 "Ambiguous mapping" 예외예요.
> 3. `registerDataFetcher()`는 일반 메서드를 `SchemaMappingDataFetcher`로, 배치 메서드를 `registerBatchLoader()`로 만들어 `typeBuilder.dataFetcher(필드, fetcher)`에 꽂아요.
> 4. `DefaultSchemaResourceGraphQlSourceBuilder#initGraphQlSchema()`는 파일들을 `TypeDefinitionRegistry::merge`로 합쳐 `SchemaGenerator().makeExecutableSchema(...)`를 불러요. 검사는 Connection 타입 추가 같은 변환을 기다렸다가 `applyGraphQlConfigurers()`에서 `SchemaMappingInspector`가 `SchemaReport`를 만들어 소비자에게 넘겨요. 소비자가 던지면 `graphQlSource` 빈 생성이 실패해요.
>
> 📁 `spring-boot-graphql/.../GraphQlAutoConfiguration.java`, `spring-graphql/.../data/method/annotation/support/AnnotatedControllerConfigurer.java`, `.../execution/DefaultSchemaResourceGraphQlSourceBuilder.java`, `.../execution/SchemaMappingInspector.java`

> [!info]- 🔬 소스 코드로 확인 2 — 요청 하나의 여정 (펼치기)
> 1. `GraphQlWebMvcAutoConfiguration#graphQlRouterFunction()`이 `@Order(0)` `RouterFunction`을 만들어요([[06-17_함수형_엔드포인트|06-17]]): `graphQlHttp(path)` → `GraphQlHttpHandler`, `graphQlSse(path)` → `GraphQlSseHandler`, 그 밖의 POST → 415, GET → 405.
> 2. `AbstractGraphQlHttpHandler#handleRequest()` → `WebGraphQlHandler`. `DefaultWebGraphQlHandlerBuilder#build()`가 `reduce(WebGraphQlInterceptor::andThen)`으로 만든 인터셉터 사슬이고, 끝에서 `ExecutionGraphQlService#execute()`를 불러요.
> 3. `DefaultExecutionGraphQlService#execute()`는 `registerDataLoaders()`로 **요청마다 새 `DataLoaderRegistry`**를 만들고 `graphQl().executeAsync(...)`를 불러요. DataLoader 캐시가 요청 단위인 이유예요.
> 4. `GraphQlHttpHandler#prepareResponse()`: `selectResponseMediaType()`은 `Accept`에 지원 타입이 없으면(`*/*` 포함) `application/json`, `selectResponseStatus()`는 `!isDataPresent()`이고 `graphql-response+json`일 때만 400이에요(오해 2).
>
> 📁 `.../servlet/GraphQlWebMvcAutoConfiguration.java`, `.../server/webmvc/GraphQlHttpHandler.java`, `.../server/DefaultWebGraphQlHandlerBuilder.java`, `.../execution/DefaultExecutionGraphQlService.java`

> [!info]- 🔬 소스 코드로 확인 3 — `@BatchMapping`과 오류 처리기 (펼치기)
> - `registerBatchLoader()`는 필드 좌표(`"Menu.stock"`)를 이름으로 `BatchLoaderRegistry#forName()`에 등록해요. 반환 타입이 `Collection`·`Flux`면 `registerBatchLoader`, `Map`·`Mono<Map>`이면 `registerMappedBatchLoader`예요.
> - 필드의 `BatchMappingDataFetcher#get()`은 `env.getDataLoader(key).load(env.getSource())` 한 줄이에요. 언제 모아 부를지는 GraphQL Java가 정하는데, 25.0의 `Execution#createDataLoaderDispatchStrategy()`는 기본으로 `PerLevelDataLoaderDispatchStrategy`를 만들어요(바이트코드로 확인).
> - 예외는 Spring이 엔진에 꽂은 `ExceptionResolversExceptionHandler#handleException()`이 받아요. `Flux.fromIterable(resolvers).flatMap(...).next()`로 **처음 답한 리졸버**를 쓰고, 없으면 `switchIfEmpty(createInternalError(...))`로 ERROR 로그 + `INTERNAL_ERROR for <executionId>`예요. `DataFetcherExceptionResolverAdapter`는 `final resolveException()` → `resolveToMultipleErrors()` → `resolveToSingleError()` 순이에요.
>
> 📁 `.../support/AnnotatedControllerConfigurer.java`, `.../execution/DefaultBatchLoaderRegistry.java`, `.../execution/ExceptionResolversExceptionHandler.java`, `.../execution/DataFetcherExceptionResolverAdapter.java`

> [!info]- 🔬 설계 의도 — 왜 "GraphQL Java 위의 얇은 층"일까 (펼치기)
> - **엔진은 재발명하지 않는다**: 파싱·검증·실행·DataLoader는 GraphQL Java 것이고, Spring은 `RuntimeWiringConfigurer`로 DataFetcher를 꽂기만 해요. 그래서 엔진의 `Instrumentation`이 그대로 통하고, 모든 전송(HTTP·WebSocket·SSE·RSocket)이 같은 `ExecutionGraphQlService`로 모여요.
> - **스스로를 설명하는 DataFetcher**: 컨트롤러 DataFetcher는 `SelfDescribingDataFetcher`라 반환 타입·인자를 알려 줘요. 엔진이 못 하는 스키마-코드 대조를 Spring이 하는 근거예요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 (함께 나온 Boot) | 변화 | 의미 |
> |---|---|---|
> | GraphQL 명세 (2015) | 페이스북 사내 쿼리 언어를 공개 | 과다·과소 조회의 표준 해법 |
> | Spring GraphQL 1.0 (Boot 2.7) | `spring-boot-starter-graphql`, `@SchemaMapping`·`@BatchMapping`, `HttpGraphQlClient` | GraphQL Java 기반 공식 통합 |
> | 1.1 (Boot 3.0) | Jakarta EE, Micrometer Observation 계측 | Boot 3 기반선 |
> | 1.2 (Boot 3.1) | 커서 페이지네이션(`ConnectionTypeDefinitionConfigurer`·`ScrollSubrange`·`Window`), 스키마 매핑 검사, `@GraphQlExceptionHandler` | 실무 필수 기능 |
> | 1.3 (Boot 3.3) | SSE 전송(`GraphQlSseHandler`), `HttpSyncGraphQlClient`, 인자 불일치 검사 | WebSocket 없는 구독 |
> | 1.4 (Boot 3.5) | `TimeoutWebGraphQlInterceptor`, `graphql-response+json` 검증 오류에 4xx, `spring.graphql.path` → `spring.graphql.http.path` | GraphQL over HTTP 명세 준수 |
> | **2.0 (Boot 4.0)** | Jackson 3 지원, JSpecify 기반 **널 검사**(`Field nullness errors`), Boot 모듈 `spring-boot-graphql` 분리 | Framework 7 기반선([[03-12_Null_Safety_JSpecify\|03-12]]) |
> | **Boot 4.1.1** | Spring for GraphQL 2.0.5 · GraphQL Java 25.0 | 이 장의 기준 |
>
> 애노테이션 모델은 1.0 이후 거의 그대로이고, 변화는 **운영 안전장치**(검사·타임아웃·상태 코드)와 **표준 준수**에 몰려 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 스키마가 계약, 쿼리가 주문서. `POST /graphql` 한 곳에서 **고른 필드의 DataFetcher만** 실행돼요.
> - `@QueryMapping` 등은 루트 필드, `@SchemaMapping`은 아무 필드. 이름을 생략하면 메서드 이름.
> - 목록 아래 `@SchemaMapping` = N+1 → `@BatchMapping`(요청 단위 DataLoader, 키 `equals` 필수).
> - 실행 오류는 **200 + `errors`**, 처리 안 된 예외는 `INTERNAL_ERROR for <id>`. `DataFetcherExceptionResolverAdapter`로 분류해요.
> - 운영 전: 검사 실패 처리, 깊이·복잡도·시간 한도, 서비스 메서드 인가, 인트로스펙션·GraphiQL 끄기.
> - 🔑 **한 문장 암기**: "**메뉴판은 서버가, 체크는 손님이, 재고 담당은 모아서 한 번에.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-19_REST_API_설계_실전|06-19 REST API 설계]] · [[REST]] · [[06-17_함수형_엔드포인트|06-17 RouterFunction]] · [[15-03_Mono와_Flux|15-03 Mono·Flux]]
- 이 장을 기반으로 하는 개념: [[10-03_페이징과_정렬|10-03 Window]] · [[09-13_N+1_문제|09-13 JPA N+1]] · [[13-08_메서드_보안|13-08 메서드 보안]] · [[15-13_SSE_WebSocket_RSocket|15-13 SSE·WebSocket]] · [[11-04_SpringBootTest와_슬라이스_테스트|11-04 슬라이스 테스트]] · [[07-06_Spring_gRPC|07-06 gRPC]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 방식 A(`@SchemaMapping stock`)에서 아래 쿼리를 보내면 "재고 조회 1건" 로그는 몇 줄일까요? 방식 B(`@BatchMapping`)라면 "재고 일괄 조회"는 몇 번, 몇 건일까요? (`orders(first: 3)`은 아메리카노·라떼·모카 주문)

```graphql
{ menus { name }  orders(first: 3) { edges { node { menu { stock } } } } }
```

> [!success]- 정답과 해설
> 방식 A는 **3줄**이에요. `menus`에서는 `stock`을 고르지 않아 0번, 주문 3건의 `menu.stock`에서 3번이에요. 방식 B는 **1번, 3건**(`[아메리카노, 라떼, 모카]`)이에요. 고르지 않은 필드의 리졸버는 아예 불리지 않아요.

**문제 2. (버그 찾기)** 스키마는 `menu(name: String!): Menu`예요. 아래로 바꿨더니 `{ menu(name: "라떼") { name } }`의 응답이 늘 `{"data":{"menu":null}}`이에요. 왜일까요?

```java
@QueryMapping
public Menu menuByName(@Argument String menuName) { return menuRepository.findByName(menuName).orElseThrow(); }
```

> [!success]- 정답과 해설
> ① 메서드 이름이 필드 이름이 되어 `Query.menuByName`에 등록됐고, 스키마의 `Query.menu`는 연결된 메서드가 없어 `null`이에요. 시작 로그에 `Unmapped fields: {Query=[menu]}`, `Unmapped registrations: {Query.menuByName=…}`가 찍혀요. ② `@QueryMapping("menu")`만 고치면 이번엔 `Unmapped arguments: {…#menuByName[1 args]=[menuName]}`가 나와요. 인자 `name`이 `menuName`으로 안 들어와 `orElseThrow()`가 터지고 응답은 `INTERNAL_ERROR`예요(둘 다 실행 확인). `@Argument("name")`까지 고치고, 함정 1처럼 불일치면 시작을 실패시켜요.

**문제 3. (설계 선택)** REST와 GraphQL 중 무엇이 맞을까요? (A) 웹·iOS·키오스크가 화면마다 주문·메뉴·재고·쿠폰을 다르게 조합하는 앱 전용 API. (B) 제휴사가 메뉴판을 가져가는, 하루 수백만 번 호출되고 CDN 캐시가 필수인 공개 API.

> [!success]- 정답과 해설
> **(A) GraphQL**이에요. 화면별 조합을 클라이언트가 고르니 앱 버전마다 엔드포인트를 늘릴 필요가 없어요. 대신 `@BatchMapping`·쿼리 한도·메서드 인가를 처음부터 갖춰요. **(B) REST**예요. `GET /menus` + `ETag`·`Cache-Control`로 CDN이 대부분을 받아 주고, 외부 개발자의 쿼리 비용을 관리할 필요도 없어요. 둘을 함께 두고 서비스 계층을 공유해도 돼요.

---

## 12. 🎤 면접 질문

> [!question]- Q. GraphQL은 REST의 어떤 문제를 풀고, 대가는 무엇인가요?
> 화면마다 필요한 데이터가 달라 생기는 과다 조회와 과소 조회를 풉니다. 서버는 스키마로 줄 수 있는 것을 공개하고, 클라이언트는 필요한 필드만 한 번에 받습니다. 대가로 HTTP 캐시가 어렵고, 실행 오류도 200으로 오며, 요청마다 비용이 달라 깊이·복잡도 제한과 N+1 대책이 필요합니다.
>
> ↳ **꼬리 질문**: 오류는 어떻게 오나요? → 200과 `errors` 배열(`message`·`path`·`extensions.classification`)로, 성공한 필드와 함께 옵니다. 실행 전 검증 오류만 `graphql-response+json`일 때 400입니다.

> [!question]- Q. 컨트롤러 메서드는 어떻게 스키마 필드에 연결되나요?
> `AnnotatedControllerConfigurer`가 `@Controller` 빈의 `@SchemaMapping`(`@QueryMapping` 등 포함)·`@BatchMapping` 메서드를 찾아 타입·필드 좌표마다 DataFetcher로 GraphQL Java의 `RuntimeWiring`에 등록합니다. 필드 이름은 기본이 메서드 이름, 타입 이름은 부모 파라미터의 클래스 이름입니다. 메서드가 없는 필드는 부모 객체의 같은 이름 프로퍼티에서 꺼냅니다.
>
> ↳ **꼬리 질문**: 이름이 어긋나면? → 앱은 뜨고 필드가 `null`입니다. 시작 시 검사 보고서가 INFO로 남으니, `GraphQlSourceBuilderCustomizer`에서 보고서가 비어 있지 않으면 예외를 던져 막습니다.

> [!question]- Q. GraphQL에서 N+1은 왜 생기고 어떻게 막나요?
> DataFetcher가 필드 단위라 목록 아래 필드의 리졸버가 원소마다 불리기 때문입니다. DataLoader가 키를 모았다가 한 번에 조회하고 같은 요청 안의 중복 키를 캐시합니다. Spring에서는 `@BatchMapping`으로 `List<부모>`를 받아 `Map<부모, 값>`을 돌려주면 되고, 부모의 인자가 필요하면 `BatchLoaderRegistry`를 씁니다.
>
> ↳ **꼬리 질문**: DataLoader 캐시는 언제까지? → 요청 하나입니다. `DefaultExecutionGraphQlService`가 요청마다 새 `DataLoaderRegistry`를 만듭니다.

---

## ✅ 셀프 체크

- [ ] 과다 조회·과소 조회를 Spring Café 화면 예로 설명하고, GraphQL이 푸는 방식을 말할 수 있다
- [ ] 스키마에 Query·Mutation·Subscription을 정의하고 `@QueryMapping`·`@SchemaMapping`·`@Argument`로 연결할 수 있다
- [ ] N+1을 로그로 재현하고 `@BatchMapping`으로 고친 뒤 키 조건(`equals`·`hashCode`)을 설명할 수 있다
- [ ] 오류 응답 형식과 상태 코드 규칙을 말하고, `DataFetcherExceptionResolverAdapter`·커서 페이지네이션·쿼리 한도·메서드 인가를 설정할 수 있다
- [ ] 주어진 API를 REST와 GraphQL 중 무엇으로 만들지 근거를 들어 고를 수 있다

## 📚 참고 자료

- [Spring for GraphQL Reference](https://docs.spring.io/spring-graphql/reference/) — Annotated Controllers · Request Execution · Server Transports · Client · Security · GraphiQL · Testing — 확인 2026-11-05
- [Spring Boot Reference — Spring for GraphQL](https://docs.spring.io/spring-boot/reference/web/spring-graphql.html) — 확인 2026-11-05
- [GraphQL 명세](https://spec.graphql.org/) · [GraphQL over HTTP](https://github.com/graphql/graphql-over-http) · [Relay Cursor Connections](https://relay.dev/graphql/connections.htm)
- Spring Boot 2.7·3.0·3.1·3.3·3.5·4.0 릴리스 노트, 4.0 마이그레이션 가이드(위키) — 확인 2026-11-05
- 소스 대조: `spring-graphql` v2.0.5 — `AnnotatedControllerConfigurer`, `AnnotatedControllerDetectionSupport`, `DefaultSchemaResourceGraphQlSourceBuilder`, `SchemaMappingInspector`·`SchemaReport`(v1.4.0·v2.0.0과 비교), `DefaultExecutionGraphQlService`, `ExceptionResolversExceptionHandler`, `DataFetcherExceptionResolverAdapter`, `SecurityExceptionResolverUtils`, `GraphQlHttpHandler`, `DefaultWebGraphQlHandlerBuilder`, `ScrollPositionCursorStrategy` / `spring-boot` v4.1.1 — `GraphQlAutoConfiguration`, `GraphQlWebMvcAutoConfiguration`, `GraphQlWebMvcSecurityAutoConfiguration`, `GraphQlProperties`, `GraphQlTypeExcludeFilter`, `spring-devtools.properties`, `spring-boot-dependencies` / `graphql-java` 25.0 — `Execution`(바이트코드), `MaxQuery*Instrumentation`(시그니처)
- 실행 확인: 5.1~5.4 전부(필드 선택·405, 뮤테이션·페이지네이션, N+1 전후 로그, 오류 응답, SSE 구독, 두 클라이언트, `@GraphQlTest`), 함정 1·3, 오해 2, 연습 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[07-04_클라이언트_실전_설정|07-04 HTTP 클라이언트 실전]] · 🗺 [[07-00_HTTP_클라이언트와_API_개요|파트 지도]] · ➡️ 다음: [[07-06_Spring_gRPC|07-06 Spring gRPC]]
