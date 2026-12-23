---
id: "07-06"
title: "Spring gRPC"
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

# 07-06. Spring gRPC

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 서비스 간 고성능 통신에 gRPC를 쓰려면?
>
> 이 장을 마치면,
> - gRPC가 빠른 이유(HTTP/2·Protocol Buffers·코드 생성)와 **네 가지 호출 방식**을 설명할 수 있어요
> - `.proto`에서 코드를 생성하고 Boot 4.1 스타터로 **서버와 클라이언트를 만들 수 있어요**
> - 예외 → 상태 코드, 데드라인, 인터셉터, 헬스 체크, 보안을 **설정할 수 있어요**
> - 어디까지가 Spring Boot이고 어디부터가 Spring gRPC 프로젝트인지 **구분할 수 있어요**
> - REST와 gRPC 중 상황에 맞는 것을 **고를 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[07-01_HTTP_클라이언트_지도|07-01 HTTP 클라이언트 지도]], [[01-09_HTTP_핵심|01-09 HTTP 핵심]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: gRPC는 `.proto` 계약에서 생성한 코드로 **원격 메서드를 내 메서드처럼** 불러요. 메시지는 protobuf 바이너리로, 전송은 HTTP/2 연결 하나에 여러 호출을 겹쳐 실어요. Boot 4.1부터 서버 스타터가 `BindableService` 빈을 9090 포트 서버에 올리고, `@ImportGrpcClients`가 스텁을 빈으로 만들어 줘요.

🗺 **지금 어디쯤?** `웹` › `07 HTTP 클라이언트와 다양한 API 스타일` › **Spring gRPC** — 앞 장에서는 GraphQL로 클라이언트가 필드를 골라 받는 API를 봤어요. 이 장에서는 브라우저가 아니라 **서비스끼리** 빠르게 말하는 gRPC를 보고, 다음 장에서는 아직 남아 있는 SOAP 시스템과 통신하는 법을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **gRPC** | 네트워크 너머의 함수를 **함수 호출 모양 그대로** 부르는(RPC, Remote Procedure Call) 구글의 프레임워크. 2015년 공개 |
| **Protocol Buffers(protobuf)** | 구글의 바이너리 직렬화 형식. 필드 **이름 대신 번호**를 실어요 |
| **`.proto` · protoc** | 서비스와 메시지를 적는 언어 중립 **계약서** · 그것을 읽어 자바 코드를 만드는 컴파일러(gRPC 부분은 `protoc-gen-grpc-java` 플러그인) |
| **스텁(stub)** | 클라이언트 쪽 생성 클래스. 메서드를 부르면 네트워크 호출로 바꿔요 |
| **`BindableService`** | 서버 쪽 생성 기반 클래스(`…ImplBase`)가 구현하는 인터페이스. 이 타입의 빈이 서버에 등록돼요 |
| **채널(channel)** | 서버로 가는 HTTP/2 연결을 관리하는 클라이언트 객체. 비싸서 재사용해요 |
| **상태 코드(Status)** | gRPC 결과 코드 17가지(`OK`, `NOT_FOUND`, `DEADLINE_EXCEEDED` …). HTTP 상태 코드와 별개예요 |
| **데드라인(deadline)** | "이 시각까지 답이 없으면 포기"라는 **절대 마감 시각**. 서버까지 전달돼요 |
| **메타데이터(metadata)** | gRPC의 헤더와 트레일러(응답 끝 헤더). 토큰·매장 코드 같은 부가 정보 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 커져서 주문·재고·결제·알림을 **서비스 여러 개**로 나눴어요([[20-01_모놀리스_vs_마이크로서비스|20-01]]). 서비스끼리는 [[07-02_RestClient|07-02]]처럼 REST + JSON으로 불렀고, 주문 화면은 상태가 바뀌었는지 이렇게 물었어요.

```java
// 1초마다 묻는 폴링 — 바뀐 게 없어도 매번 요청
while (restClient.get().uri("/orders/{id}/status", id).retrieve().body(OrderStatus.class) != OrderStatus.COMPLETED) {
    Thread.sleep(1000);
}
```

호출이 초당 수천 건으로 늘자 문제가 쌓였어요.

1. **계약이 말로만** — 재고 팀이 `menuName`을 `menu`로 바꾸자 주문 서비스가 배포 뒤에야 깨졌어요.
2. **텍스트가 무거움** — 요청마다 필드 이름을 글자로 반복하고, JSON을 쓰고 읽느라 CPU를 써요.
3. **실시간이 어려움** — 위 코드처럼 묻고 또 물어야(폴링) 상태 변화를 알아요.
4. **마감이 따로** — 단계마다 타임아웃이 달라, 앞에서 포기한 요청을 뒤 서비스가 계속 처리해요.
5. **언어마다 손으로** — 파이썬 추천 서비스는 클라이언트를 처음부터 다시 짜요.

**해결 아이디어**: 계약을 `.proto` 한 장에 적고 **모든 언어의 코드를 거기서 생성**하자. 메시지는 바이너리로, 전송은 HTTP/2 스트리밍으로, 마감 시각은 **끝까지 전달**하자. 이것이 gRPC이고, 스프링에서는 Spring gRPC 프로젝트(2024~)를 거쳐 Boot 4.1이 정식으로 품었어요(9절).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **전문 매장 여러 곳**(마이크로서비스)으로 나뉜 Spring Café는 지금까지 매장끼리 **전화**(REST)로 말로 주문했어요. gRPC는 매장 사이에 설치한 **전용 주문 단말기**예요.
> - **코드표**(`.proto`) — "1번 칸 = 손님, 2번 칸 = 메뉴, 3번 칸 = 수량". 같은 코드표를 나눠 가져서 **칸 번호만** 보내도 통해요.
> - **단말기 프로그램**(생성 코드) — 코드표를 넣으면 본사가 화면을 만들어 줘요. 기종(언어)이 달라도 같은 코드표에서 나와요.
> - **전용 회선 한 줄**(HTTP/2 채널) — 회선 하나로 주문 여러 건이 동시에 오가요.
> - **알림 화면**(서버 스트리밍) — 주문 상태가 바뀔 때마다 묻지 않아도 한 줄씩 떠요.
> - **마감 시각 도장**(데드라인) — "14:03:05까지 안 되면 취소". 받은 매장도 도장을 보고 늦었으면 손을 떼요.
> - **결과 코드**(상태 코드) — "없는 주문", "시간 초과"처럼 정해진 17가지 중 하나로 답해요.
>
> **비유와 실제가 다른 점**: 손님 휴대폰(브라우저)에는 이 단말기가 없어 **변환 창구**(gRPC-Web 프록시)가 필요해요(4.5). 코드표에 없는 칸이 와도 단말기는 건너뛰고 계속해요. 그리고 결과 코드만 넘어가고 주방의 속사정(예외 메시지)은 **넘어가지 않아요**(오해 1).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 호출 한 번의 여정

```mermaid
sequenceDiagram
    participant C as 주문 앱 (스텁)
    participant S as 주문 서비스 (Netty, 9090)
    C->>S: POST /cafe.order.v1.OrderService/PlaceOrder<br>application/grpc · grpc-timeout · protobuf 본문
    S->>S: 인터셉터 → placeOrder()
    S-->>C: 응답 메시지 + 트레일러 grpc-status: 0
```

1. **계약·생성** — 빌드 때 `.proto`에서 메시지 클래스와 `OrderServiceGrpc`(스텁들 + 서버용 `OrderServiceImplBase`)가 생겨요.
2. **호출** — `stub.placeOrder(request)`가 메시지를 바이너리로 바꿔 `POST /서비스/메서드`로 보내요. 데드라인은 `grpc-timeout` 헤더에 실려요.
3. **배달** — 서버는 경로로 메서드를 찾아 인터셉터를 거쳐 `placeOrder(request, responseObserver)`를 불러요.
4. **응답·복원** — `onNext`로 메시지, `onCompleted`로 끝(`grpc-status: 0`)을 보내요. 실패면 `onError`로 상태 코드와 `grpc-message`가 가고, 클라이언트는 `StatusRuntimeException`을 받아요.

### 4.2 왜 빠를까 — 세 가지

| 요인 | REST + JSON | gRPC |
|---|---|---|
| **전송** | HTTP/1.1이면 연결 하나에 한 번에 요청 하나 | HTTP/2: 연결 하나에 여러 스트림 동시, 헤더 압축, 바이너리 프레임 |
| **직렬화** | 필드 이름을 매번 글자로 | 번호 + 타입만 바이너리로. 같은 주문 요청이 JSON **65바이트** → protobuf **27바이트**(실측) |
| **코드** | 매퍼가 런타임에 필드를 맞추고, 클라이언트는 손으로 | 생성된 직렬화 코드와 스텁. 계약 위반이 **컴파일 오류**로 드러나요 |

"빠르다"는 조건부예요. 작은 메시지를 자주 주고받는 **내부 통신**에서 차이가 크고, DB 조회에 200ms 걸리는 API라면 묻혀요.

> [!info]- 💡 잠깐, 27바이트 안에는 무엇이 들었을까?
> `toByteArray()`로 찍으면 `0a 06 …(태인) 12 0f …(아메리카노) 18 02`예요. `0a`·`12`·`18`이 '1·2·3번 필드 + 타입', `06`·`0f`가 길이, 마지막 `02`가 수량이에요. 필드 이름이 없으니 **번호를 바꾸거나 재사용하면** 옛 클라이언트가 엉뚱한 칸으로 읽어요. 자세히: [[22-08_데이터_포맷과_원격_호출|자바 22-08]]

### 4.3 네 가지 호출 방식

| 방식 | `.proto` (타입 이름 줄임) | 서버 메서드 (생성된 `ImplBase`) | ☕ 예 |
|---|---|---|---|
| **단항(unary)** | `(Req) returns (Res)` | `void placeOrder(Req, StreamObserver<Res>)` | 주문 접수 |
| **서버 스트리밍** | `returns (stream Ev)` | `void watchOrder(Req, StreamObserver<Ev>)`, `onNext` 여러 번 | 주문 상태 알림 |
| **클라이언트 스트리밍** | `(stream Req) returns (Sum)` | `StreamObserver<Req> placeOrders(StreamObserver<Sum>)` | 단체 주문 → 합계 |
| **양방향** | `(stream Req) returns (stream Res)` | `StreamObserver<Req> counter(StreamObserver<Res>)` | 주문마다 즉시 번호표 |

**블로킹 스텁**(`newBlockingStub`)에는 단항과 서버 스트리밍(`Iterator` 반환) 메서드만 생겨요. 클라이언트 스트리밍·양방향은 **비동기 스텁**(`newStub`)이나 실험 API인 `BlockingV2` 스텁으로 불러요. 비동기 스텁으로 아메리카노·라떼·라떼를 올리면 `3건 14500원`이 돌아왔어요(실행 확인).

### 4.4 누가 무엇을 맡나 — grpc-java · Spring gRPC · Boot

| 층 | 버전 (Boot 4.1.1) | 맡는 일 |
|---|---|---|
| **grpc-java** | 1.83.1 | `Server`·`ManagedChannel`·`Status`·`ServerInterceptor`, Netty 전송, `grpc-services`(헬스·리플렉션) |
| **Spring gRPC** (`spring-grpc-core`) | 1.1.1 | `@GrpcService`, `GrpcServerFactory`·`GrpcServerLifecycle`, `@GlobalServerInterceptor`, `GrpcExceptionHandler`·`@GrpcAdvice`, `@ImportGrpcClients`·`GrpcChannelFactory`, `GrpcSecurity` |
| **Spring Boot** | 4.1.1 | `spring-boot-grpc-{server,client,test}` 모듈의 자동 구성, `spring.grpc.*`, 헬스 브리지, SSL 번들, 서블릿 등록, 테스트 전송, 스타터 |

스타터는 `spring-boot-starter-grpc-server`(+ `grpc-netty`·`grpc-services`), `-grpc-client`(+ `grpc-netty`·`grpc-stub`), 테스트용 `-grpc-server-test`·`-grpc-client-test`예요. 1.0까지는 이것들을 **Spring gRPC가 직접** 냈어요(9절).

### 4.5 REST와 gRPC, 무엇을 고를까

| 기준 | REST + JSON | gRPC |
|---|---|---|
| 부르는 쪽 | 브라우저, 외부 파트너, 공개 API | 우리 팀들의 **서비스 사이** |
| 계약 | 느슨해도 됨, 사람이 읽기 | `.proto`로 엄격하게, 여러 언어 코드 생성 |
| 통신 모양 | 요청-응답, `GET` 응답의 HTTP 캐시 | 스트리밍, 마감 전파 (호출은 모두 `POST`) |
| 디버깅 | `curl`·브라우저 | `grpcurl` 같은 도구 + 리플렉션 |

**브라우저 제약**: 브라우저 `fetch`는 HTTP/2 프레임과 트레일러를 직접 다루지 못해 gRPC를 그대로 부를 수 없어요. 브라우저는 **gRPC-Web** 형식으로 보내고 Envoy 같은 프록시가 gRPC로 바꿔요. Boot 4.1.1·Spring gRPC 1.1.1에는 gRPC-Web 변환 기능이 없어요. 일반 비교: [[REST|REST 노트의 REST vs gRPC]]

---

## 5. 🟡 코드로 보기

> `package`·`import`는 생략했어요(코드 `cafe.order`, 생성 코드 `cafe.order.grpc`). Boot 4.1.1 · JDK 21에서 `mvn package`로 생성·빌드하고 `java -jar`로 실행했어요.

### 5.1 최소 예제 — `.proto` 하나와 서비스 빈 하나

```xml
<!-- pom.xml (parent: spring-boot-starter-parent 4.1.1) — 핵심 두 줄 -->
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-grpc-server</artifactId></dependency>
<plugin><groupId>io.github.ascopes</groupId><artifactId>protobuf-maven-plugin</artifactId></plugin>  <!-- ① -->
```

```protobuf
// src/main/proto/order.proto
syntax = "proto3";
package cafe.order.v1;                          // ② 서비스 전체 이름의 앞부분
option java_package = "cafe.order.grpc";
option java_multiple_files = true;

service OrderService {
  rpc PlaceOrder (PlaceOrderRequest) returns (OrderReply);            // 단항
  rpc GetOrder (GetOrderRequest) returns (OrderReply);                // 단항
  rpc WatchOrder (GetOrderRequest) returns (stream OrderEvent);       // 서버 스트리밍
  rpc PlaceOrders (stream PlaceOrderRequest) returns (OrderSummary);  // 클라이언트 스트리밍
  rpc Counter (stream PlaceOrderRequest) returns (stream OrderReply); // 양방향
}
message PlaceOrderRequest { string member_name = 1; string menu_name = 2; int32 quantity = 3; }  // ③
message GetOrderRequest { string order_id = 1; }
enum OrderStatus { ORDER_STATUS_UNSPECIFIED = 0; ORDERED = 1; PAID = 2; COMPLETED = 3; }       // ④
message OrderReply { string order_id = 1; OrderStatus status = 2; int32 total_price = 3; }
message OrderEvent { string order_id = 1; OrderStatus status = 2; }
message OrderSummary { int32 order_count = 1; int32 total_price = 2; }
```

```java
@GrpcService                                                      // ⑤
public class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase {
    private static final Map<String, Integer> MENU = Map.of("아메리카노", 4_500, "라떼", 5_000);
    private final Map<String, OrderReply> orders = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger();

    @Override
    public void placeOrder(PlaceOrderRequest request, StreamObserver<OrderReply> responseObserver) {
        Integer price = MENU.get(request.getMenuName());
        if (price == null) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("없는 메뉴예요: " + request.getMenuName()).asRuntimeException()); // ⑥
            return;
        }
        OrderReply reply = OrderReply.newBuilder().setOrderId("order-" + seq.incrementAndGet())
                .setStatus(OrderStatus.ORDERED).setTotalPrice(price * request.getQuantity()).build();
        orders.put(reply.getOrderId(), reply);
        responseObserver.onNext(reply);                           // ⑦ 메시지 하나
        responseObserver.onCompleted();                           //    끝 → grpc-status: OK
    }
}
```

```text
// application.yaml: spring.grpc.server.port: 19090   ⑧ (기본 9090)
// 출력 (서버 시작 로그, 핵심 줄):
// Registered gRPC service: cafe.order.v1.OrderService   (+ grpc.reflection.v1.ServerReflection, grpc.health.v1.Health)
// gRPC Server started, listening on address: [/0.0.0.0:19090], port: 19090
```

① `spring-boot-starter-parent`가 `protoc` 버전·`protoc-gen-grpc-java`·`generate` 실행을 미리 설정해 둬요. protoc도 Maven Central에서 받아 `src/main/proto`를 `target/generated-sources/protobuf`로 생성해요.
② 서비스 전체 이름이자 요청 경로가 `cafe.order.v1.OrderService`가 돼요. ③ `= 1, 2, 3`은 기본값이 아니라 **필드 번호**예요. ④ proto3 enum은 값이 안 오면 0이라 0번은 '값 없음'으로 비워요.
⑤ `@GrpcService`는 `@Service`를 품어요. 사실 `BindableService` 빈이면 무엇이든 등록되고, 이 애노테이션은 서비스별 인터셉터를 줄 때 필요해요.
⑥ 예상한 실패는 `onError`에 **상태 코드 + 설명**으로 넘겨요. ⑦ 단항은 `onNext` 한 번 + `onCompleted` 한 번이에요(빠뜨리면 연습 문제 2). ⑧ 리플렉션·헬스 서비스는 스타터의 `grpc-services` 덕에 자동으로 붙었어요.

### 5.2 실무 예제 — 조회·상태 스트리밍·오류·인터셉터·클라이언트

```java
// OrderGrpcService에 추가 (log는 SLF4J Logger, sleep()은 Thread.sleep 도우미,
// OrderNotFoundException은 메시지가 "주문을 찾을 수 없어요: " + id인 RuntimeException)
@Override
public void getOrder(GetOrderRequest request, StreamObserver<OrderReply> responseObserver) {
    OrderReply reply = orders.get(request.getOrderId());
    if (reply == null) throw new OrderNotFoundException(request.getOrderId());   // ① 그냥 던짐
    responseObserver.onNext(reply);
    responseObserver.onCompleted();
}

@Override
public void watchOrder(GetOrderRequest request, StreamObserver<OrderEvent> responseObserver) {
    log.info("WatchOrder 데드라인: {}", Context.current().getDeadline());           // ② 클라이언트 마감
    for (OrderStatus status : List.of(OrderStatus.ORDERED, OrderStatus.PAID, OrderStatus.COMPLETED)) {
        if (Context.current().isCancelled()) {                                     // ③ 떠났으면 멈춤
            log.info("호출이 취소됐어요({}) → 상태 알림 중단", String.valueOf(Context.current().cancellationCause()));
            return;
        }
        responseObserver.onNext(OrderEvent.newBuilder().setOrderId(request.getOrderId()).setStatus(status).build());
        sleep(400);
    }
    responseObserver.onCompleted();
}

@Component
public class OrderExceptionHandler implements GrpcExceptionHandler {               // ④
    public StatusException handleException(Throwable exception) {
        if (exception instanceof OrderNotFoundException e) {
            return Status.NOT_FOUND.withDescription(e.getMessage()).asException();
        }
        return null;                                                               // 모르는 예외는 넘김
    }
}

@Component
@GlobalServerInterceptor                                                           // ⑤ 모든 서비스에
@Order(Ordered.HIGHEST_PRECEDENCE)                                                 //    함정 2 참고
public class AccessLogInterceptor implements ServerInterceptor {
    static final Metadata.Key<String> STORE = Metadata.Key.of("x-cafe-store", Metadata.ASCII_STRING_MARSHALLER);

    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> call, Metadata headers,
            ServerCallHandler<Q, R> next) {
        long start = System.nanoTime();
        return next.startCall(new ForwardingServerCall.SimpleForwardingServerCall<>(call) {
            public void close(Status status, Metadata trailers) {
                log.info("{} store={} → {} ({}ms)", call.getMethodDescriptor().getFullMethodName(),
                        headers.get(STORE), status.getCode(), (System.nanoTime() - start) / 1_000_000);
                super.close(status, trailers);
            }
        }, headers);
    }
}
```

**클라이언트**는 `spring-boot-starter-grpc-client`를 더하고 같은 jar를 `client` 프로필(`spring.grpc.server.enabled=false`)로 띄웠어요.

```java
@SpringBootApplication
@ImportGrpcClients(target = "order", types = OrderServiceGrpc.OrderServiceBlockingStub.class)  // ⑥
public class CafeOrderApplication { /* main 생략 */ }
```

```yaml
spring.grpc.client.channel.order:
  target: static://localhost:19090      # ⑦ 채널 이름 → 실제 주소
  default.deadline: 3s                  # ⑧ 데드라인 없는 호출에 붙일 기본값
```

```java
// OrderClientRunner(ApplicationRunner) — 주입받은 stub에 매장 코드 헤더를 붙임
Metadata headers = new Metadata();
headers.put(AccessLogInterceptor.STORE, "gangnam");
var orders = stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));

OrderReply placed = orders.placeOrder(PlaceOrderRequest.newBuilder()
        .setMemberName("태인").setMenuName("아메리카노").setQuantity(2).build());
System.out.println("[단항] " + placed.getOrderId() + " " + placed.getStatus() + " " + placed.getTotalPrice() + "원");
var watch = GetOrderRequest.newBuilder().setOrderId(placed.getOrderId()).build();
orders.watchOrder(watch).forEachRemaining(e -> System.out.println("[스트리밍] " + e.getStatus()));
try {
    orders.getOrder(GetOrderRequest.newBuilder().setOrderId("order-99").build());
} catch (StatusRuntimeException e) {                                               // ⑨
    System.out.println("[오류] " + e.getStatus().getCode() + " / " + e.getStatus().getDescription());
}
try {
    orders.withDeadlineAfter(600, TimeUnit.MILLISECONDS)                           // ⑩ 이 호출만 600ms
            .watchOrder(watch).forEachRemaining(e -> System.out.println("[데드라인] " + e.getStatus()));
} catch (StatusRuntimeException e) {
    System.out.println("[데드라인] " + e.getStatus().getCode());
}
// 출력 (클라이언트):
// [단항] order-1 ORDERED 9000원
// [스트리밍] ORDERED
// [스트리밍] PAID
// [스트리밍] COMPLETED
// [오류] NOT_FOUND / 주문을 찾을 수 없어요: order-99
// [데드라인] ORDERED
// [데드라인] PAID
// [데드라인] DEADLINE_EXCEEDED
// 출력 (서버 로그, 핵심 줄):
// AccessLogInterceptor : cafe.order.v1.OrderService/GetOrder store=gangnam → NOT_FOUND (0ms)
// OrderGrpcService     : WatchOrder 데드라인: 0.599255054s from now
// OrderGrpcService     : 호출이 취소됐어요(java.util.concurrent.TimeoutException: context timed out) → 상태 알림 중단
```

① 도메인 예외를 던지고 변환은 한곳에서 해요(MVC `@ExceptionHandler`처럼). ④ `GrpcExceptionHandler` 빈은 자동 구성이 **가장 바깥 인터셉터**에 꽂아요. 모두 `null`이면 `UNKNOWN`(오해 1), 1.1부터는 `@GrpcAdvice`도 돼요(함정 3).
② 데드라인이 서버 `Context`에 들어와요(⑩의 600ms → `0.599…s`). ③ 마감이 지나면 서버 `Context`도 취소돼요. 확인하지 않으면 아무도 안 볼 알림을 끝까지 보내요.
⑤ 한 서비스에만 걸려면 `@GrpcService(interceptors = …)`, 클라이언트 전역은 `@GlobalClientInterceptor`예요. `store=gangnam`은 클라이언트가 붙인 메타데이터예요.
⑥⑦ `target`은 주소가 아니라 **채널 이름**(생략하면 `default`)이라 환경마다 주소만 바꿔요. ⑧은 데드라인이 **없는** 호출에만 붙어요.
⑨ 실패는 `StatusRuntimeException`, 분기는 gRPC 상태 코드로 해요. ⑩ 상태 둘(0ms, 400ms)을 받은 뒤 800ms엔 마감이 지나 `DEADLINE_EXCEEDED`예요.

> [!example] 🧪 직접 해보기
> 1. **in-process 테스트** — `spring-boot-starter-grpc-server-test`를 넣고 돌리면 포트 없이(`port: -1`) 서버와 스텁이 메모리 안에서 이어져요(`Tests run: 2, Failures: 0`). 실제 포트로는 `spring.grpc.server.port=0` + `@LocalGrpcServerPort`예요.
>    ```java
>    @SpringBootTest
>    @AutoConfigureTestGrpcTransport              // 서버·채널 팩터리를 in-process 테스트용으로 교체
>    class OrderGrpcServiceTests {
>        @Autowired OrderServiceGrpc.OrderServiceBlockingStub orders;
>
>        @Test void placeOrder() {
>            var reply = orders.placeOrder(PlaceOrderRequest.newBuilder()
>                    .setMemberName("민지").setMenuName("라떼").setQuantity(2).build());
>            assertThat(reply.getTotalPrice()).isEqualTo(10_000);
>        }
>    }
>    ```
> 2. **헬스 체크·리플렉션** — grpcurl을 실행할 수 없어 자바로 확인했어요. `HealthGrpc.newBlockingStub(channels.createChannel("order")).check(...)`(`channels`는 `GrpcChannelFactory`)는 `""`(서버 전체)에 `SERVING`, `"cafe.order.v1.OrderService"`에 `NOT_FOUND`(서비스별 상태 미등록)였어요. `ServerReflectionGrpc`로는 서비스 세 개가 보여요. grpcurl이라면 `grpcurl -plaintext localhost:19090 list`(미실행).

### 5.3 서블릿 컨테이너 위에서 vs Netty 단독

| | Netty 단독 (기본) | 서블릿 컨테이너 (Tomcat 등) |
|---|---|---|
| 의존성 | 서버 스타터 그대로 | `spring-boot-starter-webmvc` + 서버 스타터에서 `grpc-netty` 제외 + `grpc-servlet-jakarta` |
| 포트·설정 | `spring.grpc.server.port`(기본 9090), 웹과 별개 | `server.port`를 웹과 함께, **`server.http2.enabled=true` 필수** |

`server.http2.enabled` 없이 띄우면 "Configuration property 'server.http2.enabled' should be set to true for gRPC support"로 실패해요. 켜면 `GrpcServletRegistration`이 서비스마다 `/<서비스 이름>/*`로 서블릿을 매핑해요. 실행해 본 차이는 함정 4예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "서버에서 던진 예외 메시지가 클라이언트에 그대로 전해진다"
> **왜 그렇게 생각하기 쉬울까?** 로컬 메서드처럼 부르니 예외도 로컬처럼 올라올 것 같아요.
> ✅ **사실**: 처리기 없는 `IllegalStateException("재고 DB 연결 실패")`를 던지자 클라이언트는 **`UNKNOWN / null`**을 받았어요(실행 확인). `Status.fromThrowable(t)`는 상태 예외가 아니면 `UNKNOWN`이고 원인은 서버에만 남아요. 클라이언트가 분기할 수 있게 **의미 있는 코드**로 바꿔 주세요.

> [!failure] ❌ 오해 2: "Boot가 생성된 스텁을 알아서 빈으로 만들어 준다"
> **왜 그렇게 생각하기 쉬울까?** Spring gRPC 1.0은 스텁을 스캔해 빈을 만들었고, 1.1.1 문서에도 그 설명이 남아 있어요.
> ✅ **사실**: Boot 4.1 클라이언트 자동 구성에는 스캔이 없고, 1.1 마이그레이션 가이드도 명시적인 `@ImportGrpcClients`를 쓰라고 해요. 지우고 실행하면 "Parameter 0 of constructor in cafe.order.OrderClientRunner required a bean of type 'cafe.order.grpc.OrderServiceGrpc$OrderServiceBlockingStub' that could not be found."로 실패해요(실행 확인).

> [!failure] ❌ 오해 3: "데드라인은 클라이언트의 타임아웃일 뿐이다"
> **왜 그렇게 생각하기 쉬울까?** RestClient의 읽기 타임아웃처럼 보여요.
> ✅ **사실**: 데드라인은 `grpc-timeout` 헤더로 **서버까지 전해져요**. 5.2에서 서버 `getDeadline()`이 `0.599…s from now`였고 마감 뒤 서버 `Context`가 취소됐어요. 서버가 이어 부르는 gRPC에도 남은 시간이 따라가요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 데드라인 없이 부르기
> **증상**: 재고 서비스가 멈추자 주문 서비스의 스레드가 하나둘 묶이다 전부 멈췄어요.
> **원인**: gRPC 호출 옵션의 기본값에는 데드라인이 없어 블로킹 스텁은 답이 올 때까지 기다려요.
> **해결**: 채널마다 `…channel.<이름>.default.deadline`을 두고, 중요한 호출은 `withDeadlineAfter`로 더 짧게 줘요. 재시도·서킷 브레이커는 [[07-04_클라이언트_실전_설정|07-04]], [[20-07_서킷_브레이커|20-07]].

> [!warning] ⚠️ 함정 2: 접근 로그에 `NOT_FOUND`가 안 찍힌다
> **증상**: 5.2의 `AccessLogInterceptor`에서 `@Order`를 빼자 던진 예외의 `NOT_FOUND` 줄만 사라졌어요. `onError`로 보낸 `INVALID_ARGUMENT`는 찍혔어요(실행 확인).
> **원인**: 자동 구성의 `GrpcExceptionHandlerInterceptor`가 `@Order(HIGHEST_PRECEDENCE)`로 **가장 바깥**에 있어요. **던진** 예외는 이 인터셉터가 잡아 바깥 호출 객체로 바로 닫아서 안쪽 인터셉터의 `close()`를 건너뛰어요.
> **해결**: 상태를 볼 인터셉터에 같은 `HIGHEST_PRECEDENCE`를 줘요. 값이 같으면 먼저 등록된 빈(스캔 빈이 자동 구성 빈보다 먼저)이 앞서요. 동점에 기대기 싫으면 예상한 실패는 `onError`로 보내요. **취소된** 호출은 `close()`가 안 불리니 리스너의 `onCancel()`로 세요.

> [!warning] ⚠️ 함정 3: `@GrpcAdvice` 처리기가 `INTERNAL`을 돌려준다
> **증상**: `@GrpcAdvice` 클래스에 package-private `@GrpcExceptionHandler Status stockDown(IllegalStateException e)`를 두자 클라이언트가 `INTERNAL / There was a server error trying to handle an exception`을 받았어요.
> **원인**: 로그는 "Could not access @GrpcExceptionHandler method". `GrpcAdviceExceptionHandler`가 접근 허용 없이 `Method#invoke`로 불러서, MVC `@ExceptionHandler`와 달리 public이 아니면 실패해요.
> **해결**: `public`으로 바꾸자 `UNAVAILABLE / 잠시 후 다시 주문해 주세요`가 왔어요(실행 확인).

> [!warning] ⚠️ 함정 4: 서블릿 모드에서 오류 상태가 `INTERNAL`로 바뀐다
> **증상**: 5.3처럼 Tomcat 위에서 돌리자 정상 응답·스트리밍은 됐는데, `NOT_FOUND`·`UNKNOWN`·`INVALID_ARGUMENT`가 모두 `INTERNAL / Received unexpected EOS on empty DATA frame from server`로 왔어요. 서버 로그는 `NOT_FOUND`였어요(Tomcat 11.0.24 · grpc-java 1.83.1에서 실행 확인).
> **원인**: 메시지 없이 오류로 끝나면 grpc-java의 `ServletServerStream#writeTrailers()`는 상태(`grpc-status`)를 트레일러가 아니라 **첫 HEADERS 프레임**에 담아요. 이때 그 프레임이 스트림의 끝(`END_STREAM`)이어야 하는데, Tomcat의 `Stream#writeHeaders()`는 응답이 **이미 닫혔을 때만** 그 표시를 붙여요. 헤더가 먼저 나가면 끝 표시는 뒤따르는 **빈 DATA 프레임**에 실리고, 클라이언트(`Http2ClientStreamTransportState`)는 "트레일러 없이 끝났다"며 받은 상태를 버리고 `INTERNAL`로 바꿔요(grpc-java 1.83.1 · Tomcat 11.0.24 소스로 따라간 설명이고, 프레임을 직접 잡아 보지는 않았어요). `GrpcServlet`은 grpc-java의 `@ExperimentalApi`예요.
> **해결**: 오류 상태가 계약의 일부라면 Netty 단독을 쓰고, 서블릿 모드는 오류 경로까지 통합 테스트한 뒤 택해요.

**베스트 프랙티스**

- **계약과 크기** — 지운 필드 번호는 `reserved`로 막고, `.proto`는 별도 모듈로 공유해요. 받는 메시지는 기본 4MB(`spring.grpc.server.inbound.message.max-size`)까지라 큰 데이터는 스트리밍으로 쪼개요.
- **리플렉션** — 누구나 스키마를 받아 가니 운영에선 `spring.grpc.server.reflection.enabled=false`도 고려해요.
- **보안**(소스·문서 대조, 미실행) — Netty 모드는 `GrpcSecurity`로 만든 `AuthenticationProcessInterceptor`를 `@GlobalServerInterceptor`로 걸고 서비스에 `@PreAuthorize`를 붙여요. 실패는 `UNAUTHENTICATED`·`PERMISSION_DENIED`가 돼요. 서블릿 모드는 `SecurityFilterChain`에 `GrpcRequest.toAnyService()` 매처를 쓰고, gRPC 요청의 CSRF 검사는 자동으로 꺼져요. 암호화는 SSL 번들(`spring.grpc.server.ssl.bundle`, 채널은 `ssl.bundle`), 클라이언트 토큰은 `BearerTokenAuthenticationInterceptor`예요. 바탕: [[12-03_Spring_Security_전체_구조|12-03]], [[14-08_OAuth2_Resource_Server|14-08]]
- **헬스·관측성** — `spring-boot-health`(액추에이터 스타터에 포함)가 있으면 `HealthIndicator` 상태를 gRPC 헬스에 5초마다 밀어 넣고, `spring.grpc.server.health.service.<이름>.include`로 서비스별 상태를 줘요. Micrometer가 있으면 관측 인터셉터가 붙어요([[16-02_Health와_프로브|16-02]], [[16-04_Observation과_분산_추적|16-04]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Boot 4.1.1 · Spring gRPC 1.1.1 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 서버가 뜨기까지 (펼치기)
> 1. `GrpcServerAutoConfiguration`: `@ConditionalOnClass({GrpcServerFactory, Grpc})` + **`@ConditionalOnBean(BindableService.class)`**. 서비스 빈이 없으면 서버도 없어요. `@Import`는 Servlet 설정을 Netty보다 먼저 두어, 서블릿 웹 앱에 `GrpcServlet` 클래스가 있으면 `GrpcServletRegistration`이 생기고 Netty 설정은 `@ConditionalOnMissingNetworkGrpcServer`로 물러나요.
> 2. `NettyGrpcServerConfiguration#nettyGrpcServerFactory`
>    ```java
>    NettyAddress address = NettyAddress.fromProperties(properties);   // 주소 없으면 "*", 포트 없으면 9090
>    serviceDiscoverer.findServices().stream()
>        .map((spec) -> serviceConfigurer.configure(spec, factory))
>        .forEach(factory::addService);
>    ```
>    `DefaultGrpcServiceConfigurer#bindInterceptors`가 전역 → 서비스별 인터셉터 순으로 `ServerInterceptors.interceptForward(...)`를 적용해요. **목록 앞쪽이 바깥**이에요.
> 3. `GrpcServerLifecycle`(`SmartLifecycle`, phase `Integer.MAX_VALUE`)의 `start()` → `factory.createServer()`(같은 이름 서비스가 둘이면 "Found duplicate service implementation") → `server.start()`. 비데몬 스레드가 JVM을 붙잡아요. `stop()`은 `shutdown()` → `spring.grpc.server.shutdown.grace-period`(기본 30초) → `shutdownNow()`예요.
>
> 📁 `spring-boot-grpc-server/.../autoconfigure/GrpcServerAutoConfiguration.java`, `NettyGrpcServerConfiguration.java` / `spring-grpc-core/.../server/service/DefaultGrpcServiceConfigurer.java`, `.../server/DefaultGrpcServerFactory.java`, `.../server/lifecycle/GrpcServerLifecycle.java`

> [!info]- 🔬 소스 코드로 확인 2 — 예외가 상태 코드가 되기까지 (펼치기)
> - 자동 구성이 모든 `GrpcExceptionHandler` 빈을 `CompositeGrpcExceptionHandler`로 묶어 `GrpcExceptionHandlerInterceptor`(`@Order(HIGHEST_PRECEDENCE)`, 전역)를 만들어요.
> - `interceptCall()`은 호출을 `GrpcExceptionHandledServerCall`로, 리스너를 `ExceptionHandlerListener`로 감싸요. `onHalfClose` 등에서 예외가 나면 `handle(t)`가 처리기를 차례로 묻고(모두 `null`이면 `Status.fromThrowable(t)`) **바깥 래퍼**의 `close()`를 불러요(함정 2의 근거).
> - `onError(도메인 예외)`로 넘기면 `UNKNOWN` + 원인으로 닫히려는 순간 `GrpcExceptionHandledServerCall#close`가 원인을 처리기에 넘겨 바꿔요.
> - `@GrpcAdvice` 빈이 있으면 `GrpcAdviceExceptionHandler`가 조합에 들어가요. `invokeMappedMethodSafely()`가 `IllegalAccessException`을 "Could not access…"로 감싸고, 결과는 `INTERNAL`이에요(함정 3).
> - 보안의 `SecurityGrpcExceptionHandler`: `AuthenticationException` → `UNAUTHENTICATED`, `AccessDeniedException` → `PERMISSION_DENIED`.
>
> 📁 `spring-grpc-core/.../server/exception/GrpcExceptionHandlerInterceptor.java`, `GrpcExceptionHandledServerCall.java`, `.../server/advice/GrpcAdviceExceptionHandler.java`

> [!info]- 🔬 소스 코드로 확인 3 — 스텁 빈이 채널을 얻기까지 (펼치기)
> 1. `@ImportGrpcClients` → `@Import(AnnotationGrpcClientRegistrar.class)` → `GrpcClientFactory.register()`. 타입마다 정적 `supports(Class)`로 `BlockingStubFactory` 등을 골라 **지연(lazy)** 빈 정의(`orderServiceBlockingStub`)를 등록해요. 팩터리 메서드는 `GrpcClientFactory#getClient(target, type, factory)`예요.
> 2. `getClient()` → `AbstractStubFactory#create()`가 생성 클래스의 `newBlockingStub(Channel)`을 리플렉션으로 부르고, 채널은 `DefaultGrpcChannelFactory#createChannel(target)`이 `VirtualTargets#getTarget()` → `Grpc.newChannelBuilder()` → 전역 인터셉터 → 커스터마이저 → `build()` 순으로 만들어요(종료 때 `destroy()`가 닫음).
> 3. Boot의 `PropertiesVirtualTargets`가 `spring.grpc.client.channel.<이름>.target`에서 `static:`을 떼고, `PropertiesGrpcChannelBuilderCustomizer`가 `default.deadline`이 있으면 `DefaultDeadlineSetupClientInterceptor`를 붙여요. 이 인터셉터는 `callOptions.getDeadline() == null`일 때만 `withDeadlineAfter(...)`해요.
>
> 📁 `spring-grpc-core/.../client/GrpcClientFactory.java`, `DefaultGrpcChannelFactory.java`, `.../interceptor/DefaultDeadlineSetupClientInterceptor.java` / `spring-boot-grpc-client/.../autoconfigure/PropertiesVirtualTargets.java`, `PropertiesGrpcChannelBuilderCustomizer.java`

**설계 의도** — Spring gRPC는 grpc-java를 **감싸지 않고 꽂기만** 해요. 생성 코드·`StreamObserver`·`Status`를 그대로 쓰고, 스프링은 수명주기·설정·인터셉터 조립·예외 변환·보안·테스트 전송만 맡아요. 그래서 grpc-java 예제를 그대로 옮겨 쓰고, 네이티브 빌더는 `ServerBuilderCustomizer`·`GrpcChannelBuilderCustomizer`로 만져요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 |
> |---|---|
> | 2015 | gRPC 공개 |
> | 커뮤니티 시절 | net.devh `grpc-spring-boot-starter` 등 비공식 스타터(`@GrpcService`·`@GrpcClient`·`@GrpcAdvice`) |
> | 2024-10 | Spring gRPC 0.1.0 (Boot 3.3 기반 실험), 0.6에서 `@ImportGrpcClients` |
> | 2025-12 | Spring gRPC 1.0.0 — Boot 4.0용, 자동 구성·스타터도 Spring gRPC가 제공 |
> | **2026-06** | **Spring gRPC 1.1.0 + Boot 4.1.0** — 자동 구성·스타터가 Boot로(`spring-grpc-core`만 남음), `@GrpcAdvice` 추가, 스텁 스캔 제거, 프로퍼티 정리(`client.channels` → `client.channel`, `address: "*:9090"` → `address` + `port`), 테스트 애노테이션 이름 변경(`@AutoConfigureTestGrpcTransport`, `@LocalGrpcServerPort`), 서블릿 스타터 제거 |
> | 2026-08 | Boot 4.1.1 — Spring gRPC 1.1.1, grpc-java 1.83.1 (이 장의 기준) |
> | Boot 4.2 (2026-11) | gRPC Java 1.84.1 |
>
> 날짜는 Spring gRPC 태그 커밋과 Boot 릴리스 노트 기준이에요. 1.0에서 올리면 스타터 좌표부터 `org.springframework.boot:spring-boot-starter-grpc-*`로 바꿔요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - gRPC = `.proto` 계약 + 코드 생성 + protobuf(65 → 27바이트) + HTTP/2. 호출 방식은 단항·서버·클라이언트·양방향 스트리밍 넷.
> - Boot 4.1: `BindableService` 빈 → 9090 Netty 서버, `@ImportGrpcClients` + `spring.grpc.client.channel.<이름>.*` → 스텁 빈. 코어 API는 Spring gRPC 1.1.
> - 예외는 `GrpcExceptionHandler`/`@GrpcAdvice`(public!)로 상태 코드에, 아니면 `UNKNOWN`. 데드라인은 서버까지 가니 기본값을 꼭 둬요.
> - 🔑 **한 문장 암기**: "**코드표로 칸 번호만, 한 회선에 여럿, 마감 도장은 끝까지.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-09_HTTP_핵심|01-09 HTTP]], [[07-01_HTTP_클라이언트_지도|07-01]], [[05-05_자동_구성의_원리|05-05 자동 구성]], [[22-08_데이터_포맷과_원격_호출|자바 22-08 protobuf]]
- 이 장을 기반으로 하는 개념: [[07-04_클라이언트_실전_설정|07-04 재시도]] → [[20-08_서비스_간_호출|20-08 서비스 간 호출]] → [[20-07_서킷_브레이커|20-07]] → [[16-04_Observation과_분산_추적|16-04 분산 추적]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 `watchOrder`(400ms 간격, 상태 셋)를 `withDeadlineAfter(1, TimeUnit.SECONDS)`로 불러 상태를, 예외면 코드를 출력해요. 클라이언트 출력과 서버 접근 로그는?

> [!success]- 정답과 해설
> 클라이언트: `ORDERED`, `PAID`, `COMPLETED`, 그리고 **`DEADLINE_EXCEEDED`**예요(실행 확인). 세 상태는 0·400·800ms에 갔지만 마지막 `sleep(400)` 뒤 1,200ms에야 `onCompleted()`를 불러 마감을 넘겼어요. 서버 접근 로그는 `WatchOrder store=null → OK (1203ms)`였지만, 그 OK는 이미 떠난 클라이언트에게 닿지 않았어요. 마지막 메시지가 아니라 **상태 코드**가 성공을 말해요.

**문제 2. (버그 찾기)** 주문은 저장되는데 클라이언트가 3초쯤 뒤에 `DEADLINE_EXCEEDED`를 받아요.

```java
@Override
public void placeOrder(PlaceOrderRequest request, StreamObserver<OrderReply> responseObserver) {
    responseObserver.onNext(save(request));
}
```

> [!success]- 정답과 해설
> **`onCompleted()`가 없어요.** 단항 호출의 클라이언트는 메시지와 **끝 신호(트레일러)**를 함께 기다려요. 끝이 오지 않아 `default.deadline: 3s`에 걸려 `DEADLINE_EXCEEDED after 3005ms`가 났어요(실행 확인). 기본 데드라인이 없었다면 끝없이 기다렸을 거예요. 모든 분기에서 `onCompleted()`나 `onError()` 중 **정확히 하나**를 불러요.

**문제 3. (설계 선택)** REST + JSON과 gRPC 중 무엇이 맞을까요? (A) 주문 → 재고 서비스, 초당 수천 건, 둘 다 내부 서비스 (B) 손님 모바일 웹의 메뉴판 조회, CDN 캐시 필요 (C) 점주 화면(브라우저)에 주문 상태를 실시간으로

> [!success]- 정답과 해설
> **(A) gRPC** — 내부끼리 잦은 호출, `.proto` 계약, 마감 전파. **(B) REST** — 브라우저가 바로 부르고 `GET` 응답을 CDN에 태워요(gRPC는 모두 `POST`). **(C) 비용 비교** — gRPC 서버 스트리밍은 gRPC-Web과 프록시가 필요해요. 백엔드가 이미 gRPC가 아니면 SSE([[15-13_SSE_WebSocket_RSocket|15-13]])가 더 단순해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. gRPC가 REST + JSON보다 빠른 이유는 무엇인가요?
> HTTP/2로 연결 하나에 여러 호출을 동시에 보내고 헤더를 압축합니다. protobuf는 필드 이름 대신 번호와 타입만 바이너리로 실어 작고 빠릅니다. `.proto`에서 생성한 코드가 직렬화와 스텁을 맡습니다.
>
> ↳ **꼬리 질문**: 항상 gRPC가 낫나요? 호출 방식은? → 브라우저는 gRPC-Web과 프록시가 필요하고, 모든 호출이 `POST`라 HTTP 캐시를 못 쓰며, 처리 시간 대부분이 DB라면 차이가 작습니다. 호출 방식은 단항·서버 스트리밍·클라이언트 스트리밍·양방향 넷이고 `.proto`의 `stream` 위치로 정합니다.

> [!question]- Q. 데드라인은 타임아웃과 무엇이 다른가요?
> 타임아웃은 "얼마나"라는 상대 시간이고 내 쪽에서만 잽니다. 데드라인은 "언제까지"라는 절대 시각이고, `grpc-timeout` 헤더로 전파돼 서버 `Context`와 그 뒤 호출까지 같은 마감을 공유합니다.
>
> ↳ **꼬리 질문**: 서버는 마감이 지난 걸 어떻게 아나요? → `Context.current().isCancelled()`나 취소 리스너로 압니다. 안 보면 포기된 일을 계속합니다.

> [!question]- Q. Spring Boot 4.1에서 gRPC 서버와 클라이언트, 오류 처리는 어떻게 구성하나요?
> 생성된 `ImplBase`를 상속한 빈을 두면 자동 구성이 `BindableService` 빈에 인터셉터를 입혀 Netty 서버 팩터리에 등록하고 `GrpcServerLifecycle`이 9090 포트로 시작합니다. 클라이언트는 `@ImportGrpcClients`로 스텁 타입과 채널 이름을 선언하고 `spring.grpc.client.channel.<이름>.target`으로 주소를 줍니다. 오류는 `onError(Status...)`로 보내거나, 도메인 예외를 `GrpcExceptionHandler`·`@GrpcAdvice`로 상태 코드에 매핑합니다.
>
> ↳ **꼬리 질문**: 처리기가 없는 예외는? → `UNKNOWN`이고 설명이 비어 있습니다. 예외 메시지와 스택은 서버 밖으로 나가지 않습니다.

---

## ✅ 셀프 체크

- [ ] gRPC가 빠른 세 가지 이유와 네 가지 호출 방식을 그림 없이 설명할 수 있다
- [ ] 코드를 생성하고 서버 스타터·`@GrpcService`·`@ImportGrpcClients`·채널 프로퍼티로 서버와 클라이언트를 만들 수 있다
- [ ] 예외 처리기·데드라인·인터셉터·헬스·보안을 설정하고 인터셉터 순서·public 처리기 함정을 진단할 수 있다
- [ ] grpc-java, Spring gRPC 1.1, Boot 4.1이 맡는 일을 구분할 수 있다
- [ ] 브라우저 제약과 캐시·디버깅 비용을 따져 REST와 gRPC를 고를 수 있다

## 📚 참고 자료

- [Spring Boot Reference — gRPC](https://docs.spring.io/spring-boot/reference/io/grpc.html) · [Spring gRPC Reference — Server](https://docs.spring.io/spring-grpc/reference/server.html) · [Client](https://docs.spring.io/spring-grpc/reference/client.html) — 확인 2026-11-05
- [Spring gRPC 1.1 Migration Guide](https://github.com/spring-projects/spring-grpc/wiki/Spring-gRPC-1.1-Migration-Guide) · [Migration from Ecosystem Projects](https://github.com/spring-projects/spring-grpc/wiki/Spring-gRPC-Migration-from-Ecosystem-Projects) · Spring Boot 4.1 · 4.2.0-RC1 릴리스 노트 — 확인 2026-11-05
- [gRPC over HTTP/2](https://github.com/grpc/grpc/blob/master/doc/PROTOCOL-HTTP2.md) — 헤더 이름과 상태 코드 17개는 grpc-java 1.83.1 jar(`GrpcUtil`, `Status`)로 대조
- 소스 대조: `spring-boot` v4.1.1 `module/spring-boot-grpc-{server,client,test}`(서버·클라이언트·헬스·보안·테스트 자동 구성, `GrpcServerProperties`, `GrpcClientProperties`), 스타터, `spring-boot-starter-parent` / `spring-grpc` v1.1.1(v1.0.3·v1.1.0 트리와 비교) — 8절에 적은 클래스들
- 실행 확인 (Boot 4.1.1 · JDK 21, protoc 4.35.1 · protoc-gen-grpc-java 1.83.1을 Maven Central에서 받아 생성): 5.1~5.3, 🧪 테스트·헬스·리플렉션(자바 클라이언트), 클라이언트 스트리밍·양방향, 오해 1·2, 함정 2·3·4, 연습 문제 1·2, 27/65바이트. grpcurl은 실행하지 못해 자바 클라이언트로 대신했고, 보안·헬스 브리지·관측성은 소스·문서 대조

---

⬅️ 이전: [[07-05_Spring_for_GraphQL|07-05 Spring for GraphQL]] · 🗺 [[07-00_HTTP_클라이언트와_API_개요|파트 지도]] · ➡️ 다음: [[07-07_Spring_Web_Services_SOAP|07-07 Spring Web Services (SOAP)와 레거시 연동]]
