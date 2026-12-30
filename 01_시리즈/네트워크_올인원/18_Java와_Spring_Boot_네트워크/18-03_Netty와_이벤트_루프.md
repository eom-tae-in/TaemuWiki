---
id: "18-03"
title: "Netty와 이벤트 루프"
part: "18 Java와 Spring Boot 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Linux 6.18, JDK 25, Netty 4.2.22, Reactor Netty 1.3.10"
tags: [network]
aliases: [Netty, 이벤트 루프, Event Loop, EventLoopGroup, ChannelPipeline, ChannelHandler, ByteBuf, Reactor Netty, isWritable, WriteBufferWaterMark, boundedElastic]
---

# 18-03. Netty와 이벤트 루프

**스레드 몇 개로 수만 연결을 맡으면서, 코드는 왜 덜 복잡할까요?**

> **한 문장 답**: 손님마다 **맡은 스레드를 하나로 정해** 다툼을 없애고, 할 일을 작은 부품으로 이어 붙여요. 대신 그 스레드를 붙잡으면 옆 손님까지 멈춰요.

![[네트워크_18-03_대표.svg]]

**기억할 세 줄**

1. 연결 하나는 **끝까지 같은 스레드가** 맡아요. 그래서 그 연결 안에서는 락이 필요 없어요.
2. 파이프라인은 부품을 이은 줄이에요. 들어온 것은 앞에서 뒤로, 보낼 것은 뒤에서 앞으로 지나요.
3. 이벤트 루프에서 **기다리지 마요.** DB 조회와 `sleep`은 다른 스레드로 넘겨요.

## 0. 학습 정보

- **목표**
  - 연결, 이벤트 루프, 파이프라인의 관계를 설명해요.
  - 막는 코드 한 줄이 누구를 멈추는지 찾아요.
  - 느린 손님 때문에 메모리가 차는 것을 막아요.
- **선행 지식**: [[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]], [[18-02_Java_NIO와_Selector|18-02 Java NIO와 Selector]]
- **난이도**: 어려움
- **관련 장**: [[17-07_io_uring과_Proactor|17-07 io_uring과 Proactor]], [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]], [[18-07_스프링의_HTTP_클라이언트|18-07 스프링의 HTTP 클라이언트]], [[19-10_메시지_유실과_중복과_Backpressure|19-10 메시지 유실과 중복과 Backpressure]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 이벤트 루프 | 4 | 5 | 2 | 5 | 5 |
| 채널 파이프라인 | 3 | 4 | 1 | 3 | 2 |
| 쓰기 한도와 버퍼 새기 | 2 | 4 | 2 | 3 | 5 |
| Reactor Netty | 1 | 4 | 2 | 3 | 4 |

## 1. 한 문장 정의

- **Netty는** NIO 위에서 덜 읽고 덜 쓰는 일을 대신해 주는 자바의 네트워크 틀이에요. WebFlux, gRPC, Lettuce(Redis 클라이언트)가 써요.
- **이벤트 루프는** "준비된 연결을 처리하고 맡겨진 일을 한다"를 되풀이하는 스레드 하나예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 담당 점원과 조립 줄
> - 점원 한 명이 손님 여럿을 맡되, **한 손님의 담당은 바뀌지 않아요.** 인수인계가 없으니 헷갈리지 않아요.
> - 주문은 조립 줄을 지나요. 포장 뜯기, 읽기, 만들기가 따로 있어서 하나만 바꿔 끼울 수 있어요.

**비유와 다른 점**은 점원이 자리를 못 비운다는 거예요. 창고에 다녀오는 1초 동안 그 점원의 다른 손님은 **아무도** 말을 걸 수 없어요. 그래서 창고 일은 다른 사람이 해요.

## 3. 등장 배경

`Selector`를 직접 쓰면 메시지 자르기, 덜 쓴 것 챙기기, 버퍼 돌려 쓰기를 프로젝트마다 다시 만들어요. 버그도 되풀이돼요.

Netty는 이것을 부품으로 만들어 두었어요. 지금 많이 쓰는 4.2판은 `NioEventLoopGroup` 같은 이름 대신 `MultiThreadIoEventLoopGroup`에 입출력 방식을 끼우고, `io_uring`도 정식으로 고를 수 있어요.

## 4. 핵심 개념

### 4.1 연결마다 담당 스레드가 하나예요

```text
mina  hi1      스레드 루프 1
jun   hi1      스레드 루프 2
boss  hi1      스레드 루프 1
guest hi1      스레드 루프 2
mina  hi2      스레드 루프 1
```

들어온 차례로 루프를 돌아가며 정하고, 끊길 때까지 바꾸지 않아요. 그래서 핸들러의 필드에 "지금까지 받은 조각"을 락 없이 둬도 돼요.

**정확히 말하면** 담당 스레드가 아닌 곳에서 `ctx.writeAndFlush()`를 불러도 안전해요. Netty가 그 일을 담당 루프의 할 일 줄에 넣어 줘요.

루프의 수는 정하지 않으면 **CPU 수의 두 배**예요(Netty 4.2판의 기본값).

### 4.2 파이프라인은 양방향 조립 줄이에요

![[네트워크_18-03_파이프라인.svg]]

mina가 `mina bi`와 `ke-12`를 따로 보내도 가게는 `mina bike-12` 한 줄로 받아요. 줄 자르는 부품이 나머지가 올 때까지 들고 있었어요.

보낼 때 부르는 이름에 따라 출발점이 달라요. 가게 **뒤에** `기록`이라는 부품을 하나 더 붙이고 견줬어요.

```text
ctx.write            줄자르기 글자로 가게 | 바이트로 암호화
channel().write      줄자르기 글자로 가게 | 기록 바이트로 암호화
```

`ctx.write`는 **지금 자리에서** 앞으로 가요. 뒤에 붙인 부품은 불리지 않아요. "로그 핸들러가 응답만 안 찍어요"의 흔한 까닭이에요.

### 4.3 루프를 붙잡으면 옆 손님이 멈춰요

![[네트워크_18-03_막기.svg]]

mina의 일이 느린데 **boss가** 982ms를 기다렸어요. 같은 루프라서예요. jun은 다른 루프라 멀쩡해요. 그래서 이 장애는 "일부 사용자만, 가끔" 느린 모습으로 나타나요.

가상 스레드에 맡긴 쪽은 boss가 13ms 만에 답을 받았어요. mina의 1초는 그대로예요. **느린 일이 빨라지지는 않고, 남에게 옮지 않을 뿐이에요.**

### 4.4 느린 손님의 몫이 내 메모리에 쌓여요

![[네트워크_18-03_쌓임.svg]]

`write`는 막히지 않아요. 커널의 버퍼가 차면 Netty가 **앱의 메모리에** 쌓아 둬요. 손님이 안 읽으면 끝없이 쌓여요.

쌓인 것이 64KB를 넘으면 `isWritable()`이 거짓이 되고, 32KB 아래로 내려가면 다시 참이 돼요. **알려 줄 뿐 막지는 않아요.** 확인하고 멈추는 것은 내 일이에요.

### 4.5 Reactor Netty는 그 위의 HTTP예요

```text
/hi     스레드 reactor-http-nio-2
/block  block()/blockFirst()/blockLast() are blocking,
        which is not supported in thread reactor-http-nio-1
/bike   bike-12, 읽은 스레드 boundedElastic-1
```

Reactor Netty는 Netty에 HTTP 서버와 클라이언트를 얹은 것이고, 스프링 WebFlux가 써요. 루프의 수는 CPU 수이고 **적어도 4개예요.**

루프에서 `block()`을 부르면 거절해요. 하지만 `Thread.sleep`이나 JDBC 호출은 **알아채지 못해요.** 조용히 루프를 붙잡아요. 그런 일은 `boundedElastic`에 옮겨요.

## 5. 내부 구조

| 부품 | 하는 일 |
|---|---|
| `EventLoopGroup` | 이벤트 루프의 묶음. 문지기용과 손님용을 나눠요 |
| `Channel` | 연결 하나. 맡은 루프와 파이프라인을 가져요 |
| `ChannelPipeline` | 핸들러가 이어진 줄 |
| `ChannelHandler` | 부품 하나. 들어올 때용, 나갈 때용 |
| `ByteBuf` | 읽는 자리와 쓰는 자리가 따로라 `flip()`이 없어요 |

`ByteBuf`는 쓰는 쪽을 세는 숫자를 가지고, 0이 되면 메모리를 돌려줘요. **마지막에 만진 쪽이** `release()`를 불러요. `SimpleChannelInboundHandler`는 대신 불러 줘요.

> [!note]- 더 깊이: 이벤트 루프의 한 바퀴
> `jstack`에서 본 한가한 루프는 `SingleThreadIoEventLoop.run` 아래의 `EPoll.wait`에 있었어요. 자바의 `Selector`를 그대로 쓴 거예요.
> 한 바퀴는 준비된 연결의 입출력을 하고, 할 일 줄에 쌓인 것(다른 스레드가 맡긴 쓰기, 예약한 일)을 하고, 다시 자요. 할 일 줄이 길어지는 것도 루프를 붙잡는 것과 같아요.

## 6. 내부 동작 원리

손님의 한마디가 답이 되는 길이에요.

1. 문지기 루프가 `accept`하고 손님용 루프 하나에 등록해요.
2. 그 루프가 읽을 것이 생겼다는 알림을 받고 `ByteBuf`에 읽어요.
3. 파이프라인의 앞에서부터 핸들러를 불러요. **모두 같은 스레드의 함수 호출이에요.**
4. 가게가 `ctx.writeAndFlush("ok\n")`를 부르면 거꾸로 지나며 바이트가 돼요.
5. `write`는 보낼 줄에 넣기만 하고, `flush`가 소켓에 써요. 덜 써지면 `OP_WRITE`를 켜고 나중에 이어 써요.

핸들러가 돌아오기 전에는 그 루프의 어느 손님도 다음 차례가 없어요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant M as mina
    participant L as 루프 1
    participant V as 가상 스레드
    M->>L: slow
    L->>V: 느린 일을 맡김
    Note over L: 곧바로 다음 손님(boss)을 처리
    V->>V: 1초 조회
    V->>L: writeAndFlush(할 일 줄에 넣음)
    L->>M: ok
```

## 8. 실제 데이터 예시

| 한 일 | mina(느린 일) | jun(다른 루프) | boss(같은 루프) |
|---|---|---|---|
| 루프에서 1초 잠 | 1,001ms | 22ms | **982ms** |
| 가상 스레드에 맡김 | 1,010ms | 12ms | 13ms |

손님에게 100,000,000바이트를 보내며 손님은 안 읽게 했어요. 메모리 할당기는 Netty 4.2판의 기본값(adaptive)이에요.

| 한 일 | 맡긴 바이트 | 앱에 쌓인 바이트 | 힙 밖 메모리 |
|---|---|---|---|
| 확인 안 함 | 100,000,000 | 97,012,464 | 157MB |
| `isWritable()` 확인 | 3,980,000 | 70,672 | 1MB 아래 |

**계산**: CPU 4개면 루프 8개예요. 연결 40,000개면 루프 하나에 5,000개예요. 핸들러 하나가 2ms를 쓰면 루프 하나는 초당 많아야 1,000 ÷ 2 = 500건이고, 전체는 4,000건이에요. **실제로 CPU를 쓰는 2ms라면** CPU가 4개라 2,000건에서 먼저 막혀요.

## 9. 실제 코드 및 설정 예시

**코드: 서버 만들기.** 루프의 수와 부품을 정해요.

```java
var boss = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
var workers = new MultiThreadIoEventLoopGroup(2, NioIoHandler.newFactory());
new ServerBootstrap().group(boss, workers)
    .channel(NioServerSocketChannel.class)
    .childHandler(new ChannelInitializer<Channel>() {
        @Override protected void initChannel(Channel ch) {
            ch.pipeline().addLast(new LineBasedFrameDecoder(1024),
                new StringDecoder(), new StringEncoder(), new Shop());
        }
    }).bind(8080).sync();
```

`1024`는 한 줄의 최대 길이예요. 줄바꿈을 안 보내는 손님이 메모리를 채우는 것을 막아요.

**코드: 느린 일 맡기기.**

```java
helpers.execute(() -> {               // 가상 스레드
    String bike = db.find(id);        // 막혀도 괜찮아요
    ctx.writeAndFlush(bike + "\n");   // 담당 루프가 대신 써요
});
```

같은 손님의 일을 여럿 맡기면 **답의 순서가 바뀔 수 있어요.** 순서가 중요하면 하나가 끝난 뒤 다음을 맡겨요.

**코드: 쌓이기 전에 멈추기.**

```java
void pour(ChannelHandlerContext ctx) {
    while (hasMore() && ctx.channel().isWritable()) ctx.writeAndFlush(next());
}
@Override public void channelWritabilityChanged(ChannelHandlerContext ctx) {
    pour(ctx);                        // 자리가 나면 이어서
}
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 연결이 많아도 스레드가 안 늘어요 | 막는 코드 하나가 여럿을 멈춰요 |
| 연결 안에서는 락이 필요 없어요 | 바쁜 손님이 한 루프에 몰릴 수 있어요 |
| HTTP, TLS, WebSocket 부품이 있어요 | 버퍼를 직접 돌려줘야 할 때가 있어요 |

## 11. 관련 기술과 비교

| 기준 | Tomcat(서블릿) | Netty | Reactor Netty와 WebFlux |
|---|---|---|---|
| 스레드 | 요청마다 하나 | 루프에 고정 | 루프에 고정 |
| 막는 코드 | 써도 돼요 | 넘겨야 해요 | 넘겨야 해요 |
| 다루는 것 | HTTP | 바이트부터 무엇이든 | HTTP |
| 어울리는 곳 | 보통의 웹 앱 | 프로토콜, 게이트웨이 | 연결이 많고 기다림이 긴 앱 |

## 12. 실제 서비스 적용 사례

- **Lettuce**: Redis 연결 하나를 여러 스레드가 나눠 써요. 명령은 루프가 순서대로 보내요([[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]).
- **Spring Cloud Gateway**: Reactor Netty로 연결만 이어 주는 게이트웨이를 만들어요([[20-02_Gateway와_API_Gateway|20-02 Gateway와 API Gateway]]).
- **gRPC-Java**: 서버와 클라이언트가 Netty의 HTTP/2 부품을 써요.
- **Node.js와 Nginx**: 언어와 구현은 달라도 "루프를 붙잡지 마라"는 규칙이 같아요.

## 13. 장애 상황과 해결 방법

### 13.1 일부 요청만 이유 없이 느려요

**상황**: WebFlux로 만든 앱의 평균은 빠른데 1%가 몇 초씩 걸려요. CPU는 한가해요.

**원인**: 핸들러 안의 JDBC 호출이 루프를 붙잡아요. 같은 루프의 다른 요청이 함께 기다려요.

**확인**: `jstack`을 몇 번 떠요. 실습에서 붙잡힌 루프는 이렇게 보였어요. 한가한 루프는 `EPoll.wait`에 있어야 해요.

```text
"multiThreadIoEventLoopGroup-3-1" ... TIMED_WAITING (sleeping)
    at java.lang.Thread.sleep(...)
    at Shop.channelRead0(Shop.java:19)
```

**임시 해결**: 느린 기능을 끄거나 루프 수를 늘려 확률을 낮춰요. **근본 해결**: 막는 호출을 `boundedElastic`이나 가상 스레드로 옮겨요. **재발 방지**: 시험할 때 BlockHound로 루프에서 막는 호출을 잡아요. 아예 막는 라이브러리가 많으면 서블릿 방식을 골라요([[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]).

### 13.2 힙은 여유로운데 컨테이너가 메모리 초과로 죽어요

**상황**: 실시간 알림 서버가 저녁마다 OOMKilled예요. 힙은 절반만 써요.

**원인**: 느린 휴대폰에게 보낼 것이 힙 밖에 쌓여요. 아니면 핸들러가 `ByteBuf`를 안 돌려줘요.

**확인**: 할당기의 `usedDirectMemory`와 채널마다 쌓인 양을 지표로 봐요. 로그에서 `LEAK: ByteBuf.release() was not called`를 찾아요. 기본은 일부만 표본으로 봐서, 시험 때는 `-Dio.netty.leakDetection.level=paranoid`로 전부 봐요.

**임시 해결**: 오래 못 쓰는 상태인 손님을 끊어요. **근본 해결**: `isWritable()`을 확인하고, 넘치는 메시지는 버리거나 합쳐요. 버퍼는 마지막에 `release()`해요. **재발 방지**: 안 읽는 손님을 흉내 낸 시험을 넣고, 힙 밖 메모리의 한도와 경보를 정해요.

## 14. 자주 하는 오해

- **"Netty를 쓰면 저절로 빨라진다."** 느린 DB는 그대로 느려요. 연결이 많을 때 스레드를 아끼는 거예요.
- **"루프를 100개로 늘리면 막아도 된다."** 확률만 낮아져요. 결국 연결마다 스레드인 방식으로 돌아가는 셈이에요.
- **"`writeAndFlush`가 돌아왔으면 간 것이다."** 맡긴 거예요. 결과는 돌려준 `ChannelFuture`에서 봐요. 성공도 커널에 넘겼다는 뜻이지 손님이 받았다는 뜻은 아니에요.
- **"핸들러 하나를 모든 연결이 함께 써도 된다."** 필드에 상태가 있으면 안 돼요. 상태가 없는 것에만 `@Sharable`을 붙여요.

## 15. 실습

**환경**: Docker와 인터넷(jar 20개를 받아요). [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자를 써요.

**준비: jar를 받고 상자를 켜요.**

```bash
bash _examples/18-03/jars.sh
cd _examples/17-01 && . ./lib.sh && up
n() { box java -cp '/ex/18-03/target/*' "$@"; }
```

**담당 스레드: 손님 넷이 루프 둘에 나뉘고, 끝까지 그대로예요.**

```bash
n /ex/18-03/Shop.java who
```

**붙잡기: 루프에서 자면 boss가 1초 가까이 기다리고, 맡기면 곧바로 답을 받아요.**

```bash
for how in loop offload; do n /ex/18-03/Shop.java $how; echo; done
```

**조립 줄의 순서: `ctx.write`는 `기록`을 건너뛰어요.**

```bash
n /ex/18-03/Order.java
```

**쌓이기: 확인 없이 보내면 97MB쯤, 확인하면 70KB쯤 쌓여요.**

```bash
for how in push polite; do n /ex/18-03/Flood.java $how; done
```

**새는 버퍼: `LEAK`이라는 기록이 나와요.**

```bash
n -Dio.netty.leakDetection.level=paranoid /ex/18-03/Leak.java 2>&1 |
  grep -m1 -o 'LEAK.*collected'
```

**Reactor Netty: 루프에서는 `block()`이 거절되고, 조회는 `boundedElastic`이 해요.**

```bash
box bash -c "java -cp '/ex/18-03/target/*' /ex/18-03/Site.java 2>/tmp/err &
  sleep 4; for p in hi hi block bike; do curl -s localhost:8080/\$p; done
  pkill -x java"
```

**정리**: `down`

## 16. 핵심 요약

- 연결 하나는 이벤트 루프 하나가 끝까지 맡아요.
- 들어온 것은 앞에서 뒤로, `ctx.write`는 지금 자리에서 앞으로 가요.
- 루프에서 기다리면 같은 루프의 손님이 모두 기다려요.
- `write`는 막히지 않고 쌓여요. `isWritable()`을 보고 멈춰요.

- 실무에서 특히: 막는 라이브러리는 다른 스레드에 맡겨요. `ByteBuf`는 마지막에 만진 쪽이 돌려줘요.
- 면접에서 특히: 왜 락이 필요 없는지, 왜 막으면 안 되는지를 한 원리(담당 스레드 하나)로 설명해요.
- 장애 분석에서 특히: "일부만 느림"이면 `jstack`에서 루프가 `EPoll.wait`이 아닌 곳에 있는지 봐요.

## 17. 이해도 검증

1. **(객관식)** 이벤트 루프 안에서 해도 되는 일은?
   ① JDBC 조회 ② `Thread.sleep` ③ 받은 글자를 짧게 바꾸기 ④ 다른 서버의 답을 막혀서 기다리기
2. **(단답형)** 핸들러를 이은 줄의 이름은?
3. **(단답형)** 쌓인 것이 많아 더 보내지 말라는 것을 알려 주는 메서드는?
4. **(계산)** CPU 8개에서 Netty의 기본 루프 수와 Reactor Netty의 기본 루프 수는?
5. **(계산)** 연결 30,000개를 루프 6개가 고르게 맡았어요. 핸들러 하나가 200ms를 막으면 몇 개의 연결이 기다리나요?
6. **(서술형)** 이벤트 루프의 핸들러에서 락이 필요 없는 까닭과, 그래도 필요한 때는?
7. **(동작 원리)** 가상 스레드에서 `ctx.writeAndFlush()`를 불렀어요. 소켓에 쓰는 것은 어느 스레드이고, 어떻게 넘어가나요?
8. **(장애 분석)** 응답을 기록하는 핸들러를 맨 뒤에 붙였는데 요청만 찍히고 응답은 안 찍혀요. 까닭과 고치는 방법은?
9. **(설계)** 시세를 1초에 50번 보내는 WebSocket 서버예요. 느린 손님 때문에 메모리가 차지 않게 하려면?

> [!success]- 정답과 해설
> 1. **해도 되는 일**: 짧은 글자 바꾸기예요. 나머지는 스레드를 붙잡아요.
> 2. **이은 줄**: `ChannelPipeline`이에요.
> 3. **더 보내지 말라는 신호**: `isWritable()`이 거짓이에요.
> 4. **기본 루프 수**: Netty는 8 × 2 = 16개, Reactor Netty는 8개예요.
> 5. **함께 기다리는 연결**: 30,000 ÷ 6 = 5,000개예요. 막은 연결을 빼면 4,999개예요. 그 사이 할 말이 있는 연결만 실제로 느낌을 받아요.
> 6. **락**: 한 연결의 핸들러는 늘 같은 스레드가 불러서 겹치지 않아요. 여러 연결이 함께 쓰는 접속자 목록 같은 것은 여전히 스레드 안전해야 해요.
> 7. **쓰는 스레드**: 담당 이벤트 루프예요. 부른 스레드가 다르면 Netty가 할 일로 만들어 루프의 줄에 넣고 깨워요.
> 8. **안 찍히는 응답**: 앞의 핸들러가 `ctx.write`로 보내서 뒤에 있는 기록 핸들러를 안 지나요. 기록 핸들러를 앞쪽으로 옮겨요. `channel().write`로 바꿔도 되지만 모든 핸들러를 다시 지나요.
> 9. **느린 손님**: `isWritable()`이 거짓이면 그 손님의 옛 시세는 버리고 **가장 새로운 값만** 들고 있다가, 자리가 나면 보내요. 오래 못 쓰면 끊어요. 시세는 최신 값만 뜻이 있어서 버려도 돼요.

## 18. 예상 기술 면접 질문

**Q1. 이벤트 루프 모델을 설명해 주세요.**

- 답변: 스레드 하나가 여러 연결의 준비된 이벤트를 차례로 처리하는 방식이에요. 연결마다 담당 스레드가 고정돼서 락이 필요 없고 스레드 수가 연결 수를 따라 늘지 않아요. 대신 핸들러가 막히면 같은 루프의 연결이 모두 기다려요.
- 꼬리 질문: 그럼 DB 조회는요? (안 막히는 드라이버를 쓰거나, 막히는 호출을 별도 스레드로 넘기고 결과만 루프에서 써요.)

**Q2. Netty에서 받는 쪽이 느리면 무슨 일이 생기나요?**

- 답변: 커널의 보내는 버퍼가 찬 뒤로는 앱 안의 보낼 줄에 쌓여요. `write`는 막히지 않아서 확인하지 않으면 메모리가 찰 때까지 쌓여요. `isWritable()`과 `channelWritabilityChanged`로 멈췄다가 이어 보내요.
- 꼬리 질문: WebFlux에서도 직접 하나요? (Reactor의 요청 수 신호가 대신해 줘요. `Flux`를 이어 붙이면 받을 수 있는 만큼만 꺼내요. 밖에서 밀어 넣는 `Sinks`는 넘칠 때를 직접 정해야 해요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 담당 스레드, 기다린 시간, 순서, 쌓인 양, LEAK 기록, Reactor Netty의 거절은 직접 봤어요. BlockHound와 Spring Cloud Gateway는 돌려 보지 않았어요.

- [Netty 4.2 Migration Guide](https://github.com/netty/netty/wiki/Netty-4.2-Migration-Guide): 새 이벤트 루프 묶음, 바뀐 할당기
- [MultithreadEventLoopGroup.java (Netty 4.2)](https://github.com/netty/netty/blob/4.2/transport/src/main/java/io/netty/channel/MultithreadEventLoopGroup.java): 기본 루프 수
- [WriteBufferWaterMark.java (Netty 4.2)](https://github.com/netty/netty/blob/4.2/transport/src/main/java/io/netty/channel/WriteBufferWaterMark.java): 32KB와 64KB
- [LoopResources.java (Reactor Netty)](https://github.com/reactor/reactor-netty/blob/main/reactor-netty-core/src/main/java/reactor/netty/resources/LoopResources.java): 적어도 4개
- [Reference counted objects](https://netty.io/wiki/reference-counted-objects.html): 누가 돌려주는지, LEAK 기록의 단계
