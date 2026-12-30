---
id: "21-03"
title: "RPC와 gRPC"
part: "21 API 및 서비스 간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Spring Boot 4.2.1(Spring gRPC 1.1.2, grpc-java 1.84.1), nginx 1.30, JDK 25"
tags: [network]
aliases: [RPC, gRPC, 원격 프로시저 호출, 스텁, stub, 채널, channel, 스트리밍, 데드라인, deadline, grpc-status, gRPC-Web]
---

# 21-03. RPC와 gRPC

**서버를 두 대로 늘렸는데, 왜 한 대만 바쁠까요?**

> **한 문장 답**: 손님이 연결 하나를 오래 붙들고 그 안에서 모든 요청을 보내니까요. 연결을 나누는 문은 **요청이 몇 개인지** 보지 못해요.

![[네트워크_21-03_대표.svg]]

**기억할 세 줄**

1. gRPC는 HTTP/2 위에서 **함수를 부르는** 방식이에요. 주소도 메서드도 고르지 않아요.
2. HTTP 상태는 늘 200이에요. 진짜 결과는 답의 끝에 오는 `grpc-status`에 있어요.
3. 제한 시간은 기본으로 없어요. **꼭 직접** 정해요.

## 0. 학습 정보

- **목표**
  - gRPC 요청 하나를 바이트로 읽어요.
  - 스트리밍 네 가지를 구분하고 언제 쓰는지 골라요.
  - 서버를 늘려도 요청이 몰리는 까닭과 고치는 방법 세 가지를 설명해요.
- **선행 지식**: [[12-11_HTTP-2의_구조|12-11 HTTP/2의 구조]], [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]], [[21-01_API와_통신_방식의_분류|21-01 API와 통신 방식의 분류]]
- **난이도**: 보통
- **관련 장**: [[18-09_타임아웃의_종류|18-09 타임아웃의 종류]], [[21-04_직렬화와_Protocol_Buffers|21-04 직렬화와 Protocol Buffers]], [[21-11_통신_방식_선택과_호출_비용|21-11 통신 방식 선택과 호출 비용]], [[22-06_타임아웃과_데드라인|22-06 타임아웃과 데드라인]], [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| gRPC의 구조 | 4 | 4 | 4 | 5 | 3 |
| 스트리밍 네 가지 | 3 | 3 | 3 | 4 | 3 |
| gRPC의 부하 분산 | 3 | 4 | 5 | 4 | 5 |

## 1. 한 문장 정의

- **RPC(Remote Procedure Call)는** 다른 컴퓨터의 함수를 내 프로그램의 함수처럼 부르게 해 주는 방식이에요.
- **gRPC는** 그 약속을 `.proto` 파일에 적고 HTTP/2로 나르는, 구글이 공개한 RPC 도구예요.
- **스텁(stub)은** `.proto`에서 만들어 낸 코드로, 내가 부르는 가짜 함수예요. 안에서 네트워크를 다녀와요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사의 내선 전화
> 바깥 손님은 대표 번호와 안내 문구가 필요해요(REST). 옆 부서에는 내선으로 "재고 확인요"라고만 말해요(gRPC). 서로 **같은 내선표를** 갖고 있어서 빠르고 짧아요.

**비유와 다른 점**은 내선표가 곧 코드라는 거예요. 표를 고치면 양쪽 코드를 다시 만들어야 하고, 한쪽만 고쳐도 되게 고치는 규칙이 따로 있어요([[21-04_직렬화와_Protocol_Buffers|21-04 직렬화와 Protocol Buffers]]).

## 3. 등장 배경

우리 서버끼리 부르는 일이 많아지자 REST에서 번거로운 것이 보였어요. 주소와 메서드를 매번 정하고, JSON을 글자로 썼다 풀고, 필드 이름이 틀리면 실행할 때야 알아요.

RPC는 오래된 생각이에요. 문제는 언어마다 따로였다는 거예요. gRPC는 약속 파일 하나로 **여러 언어의 코드를** 만들고, HTTP/2라는 이미 있는 길을 써요.

## 4. 핵심 개념

### 4.1 본문은 다섯 바이트의 머리로 시작해요

![[네트워크_21-03_바이트.svg]]

자전거 123번을 묻는 요청이에요. 라이브러리 없이 **curl로 이 7바이트를** 보냈더니 답이 왔어요.

```text
> POST /ride.Ride/GetBike HTTP/2
> content-type: application/grpc
> te: trailers
< HTTP/2 200
< content-type: application/grpc
< grpc-status: 0
받은 바이트 00 00 00 00 0c 08 7b 12 06 eb a7 88 ed 8f ac 18 50
```

경로는 `/패키지.서비스/함수`이고 메서드는 늘 POST예요. 길이가 있는 까닭은 **메시지가 여럿 이어질 수 있어서**예요.

### 4.2 결과는 답의 끝에 와요

![[네트워크_21-03_봉투.svg]]

`grpc-status`는 본문 뒤에 오는 헤더인 **트레일러(trailer)에** 실려요. 답을 줄줄이 보내다 중간에 실패할 수도 있어서, 됐는지는 끝나 봐야 알아요.

**언제 깨지나**: 상태 코드만 세는 감시 도구와 로드밸런서는 실패를 못 봐요. 실습의 nginx 기록에도 모두 200이었어요. `grpc-status`를 읽는 지표를 따로 둬요.

> [!note]- 더 깊이: 자주 보는 상태와 다시 불러도 되는 것
> | 번호 | 이름 | 뜻 | 다시 부르기 |
> |---|---|---|---|
> | 3 | INVALID_ARGUMENT | 값이 틀렸어요 | 안 돼요 |
> | 4 | DEADLINE_EXCEEDED | 시간이 다 됐어요. **처리는 됐을 수도** 있어요 | 두 번 해도 되는 일만 |
> | 5 | NOT_FOUND | 없어요 | 안 돼요 |
> | 7 | PERMISSION_DENIED | 권한이 없어요 | 안 돼요 |
> | 8 | RESOURCE_EXHAUSTED | 한도를 넘었어요 | 쉬었다가 |
> | 12 | UNIMPLEMENTED | 그런 함수가 없어요 | 안 돼요 |
> | 14 | UNAVAILABLE | 지금은 못 받아요 | 간격을 늘리며 |
> | 16 | UNAUTHENTICATED | 누구인지 몰라요 | 안 돼요 |

### 4.3 한 번에 하나씩만 오가지 않아도 돼요

![[네트워크_21-03_흐름.svg]]

| 이름 | 실습의 함수 | 쓰는 때 |
|---|---|---|
| 단항(unary) | GetBike | 대부분의 조회와 변경 |
| 서버 스트리밍 | Watch | 위치가 바뀔 때마다 받기 |
| 클라이언트 스트리밍 | Record | 주행 기록을 모아 올리기 |
| 양방향 스트리밍 | Talk | 대화, 게임 |

**언제 깨지나**: 흐름은 한번 시작하면 **그 서버에 묶여요.** 서버를 늘려도 옮겨 가지 않고, 끊기면 어디까지 받았는지 직접 챙겨요. 특별히 얻는 것이 없으면 단항으로 해요.

### 4.4 남은 시간을 함께 보내요

![[네트워크_21-03_데드라인.svg]]

**데드라인(deadline)은** 답을 기다릴 마지막 시각이에요. 손님이 0.5초를 정하면 요청에 `grpc-timeout`이 실려서 **서버도 남은 시간을 알아요.**

```text
일을 시작, 남은 시간 497ms
손님이 떠나서 6번째에서 그만둠
```

**정확히 말하면** gRPC가 알려 주기만 해요. 일을 멈추는 것은 **우리 코드가** 해요. 살피지 않은 쪽은 손님이 떠난 뒤에도 2초를 다 채웠어요.

서버가 다른 서버를 또 부르면 자바와 Go는 남은 시간을 **저절로 이어서** 넘겨요. 자세한 것은 [[22-06_타임아웃과_데드라인|22-06 타임아웃과 데드라인]]에서 봐요.

### 4.5 연결이 하나라서 한 대로 몰려요

HTTP/2는 연결 하나에 요청 여럿을 함께 실어요([[12-11_HTTP-2의_구조|12-11 HTTP/2의 구조]]). 그래서 gRPC 손님은 연결을 **하나만** 열고 오래 써요. 새 연결마다 서버를 고르는 L4 로드밸런서는 고를 기회가 한 번뿐이에요.

| 고치는 방법 | 실습의 결과 | 내는 것 |
|---|---|---|
| 요청을 읽는 문(L7) | 500 / 500 | 문이 하나 늘어요 |
| 손님이 돌아가며 부르기 | 500 / 500 | 손님이 서버 목록을 알아야 해요 |
| 서버가 연결을 가끔 끊기 | 916 / 1,084 | 완전히 고르지는 않아요 |

서버가 끊는 방법은 2초마다 새 연결을 맺게 한 결과예요. 손님이 L4를 거칠 때만 효과가 있어요. 주소 목록을 직접 받은 손님은 **끊겨도 첫 주소로** 다시 가서 1,000 / 0 그대로였어요.

## 5. 내부 구조

| 부품 | 하는 일 |
|---|---|
| `.proto` | 서비스, 함수, 메시지의 약속이에요 |
| 스텁 | 손님이 부르는 가짜 함수예요 |
| 채널(channel) | 주소 하나를 향한 연결들의 묶음이에요. **하나 만들어 계속 써요** |
| 서비스 구현 | 만들어진 뼈대(`RideImplBase`)를 채운 우리 코드예요 |
| 인터셉터(interceptor) | 모든 호출의 앞뒤에서 인증, 기록을 해요 |

채널은 처음 부를 때 연결해요. 실습에서도 첫 호출까지 약 0.6초, 그다음은 몇 ms였어요. 대부분 자바가 준비되는 시간이에요.

## 6. 내부 동작 원리

### 6.1 함수 한 번이 지나는 길

1. 코드가 `stub.getBike(…)`를 불러요.
2. 스텁이 메시지를 바이트로 바꾸고 다섯 바이트의 머리를 붙여요.
3. 채널이 연결 안에 새 스트림을 열어 HEADERS와 DATA를 보내요.
4. 서버가 경로를 보고 구현한 함수를 찾아 불러요.
5. 답의 DATA가 오고, 트레일러의 `grpc-status: 0`으로 끝나요.

연결이 열린 뒤의 호출은 요청이 **33바이트**, 답이 49바이트였어요. 헤더가 줄어들고([[12-11_HTTP-2의_구조|12-11 HTTP/2의 구조]]) 본문에 필드 이름이 없어서예요.

### 6.2 브라우저는 바로 못 불러요

브라우저의 JavaScript는 HTTP/2의 트레일러를 읽을 수 없어요. 그래서 **gRPC-Web이** 트레일러를 본문의 끝에 담아 보내고, 중간의 Envoy 같은 서버가 진짜 gRPC로 바꿔 줘요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant A as 앱 코드
    participant S as 스텁과 채널
    participant R as 서버
    A->>S: getBike(123), 0.5초까지
    S->>R: HEADERS POST /ride.Ride/GetBike, grpc-timeout
    S->>R: DATA 7바이트
    R-->>S: HEADERS 200
    R-->>S: DATA 17바이트
    R-->>S: HEADERS grpc-status 0
    S-->>A: Bike(123, 마포, 80)
    A->>S: getBike(999)
    S->>R: HEADERS, DATA (같은 연결)
    R-->>S: HEADERS 200, grpc-status 5
    S-->>A: StatusRuntimeException NOT_FOUND
```

## 8. 실제 데이터 예시

`Watch`가 0.3초마다 위치를 보낸 모습이에요. 요청은 한 번뿐이에요.

```text
 583ms  받음 37.55
 882ms  받음 37.550999999999995
1182ms  받음 37.552
```

가운데 값은 37.551이 아니에요. 소수를 `double`로 담으면 생기는 오차예요. 돈처럼 정확해야 하는 값은 정수로 담아요.

**계산(한 연결에 몇 개까지)**: 한 연결에서 함께 진행할 수 있는 요청이 100개로 정해져 있고 하나에 20ms가 걸려요.

- 하나의 자리가 1초에 하는 일: 1,000 ÷ 20 = 50번
- 연결 하나: 100 × 50 = **1초에 5,000번**

1초에 12,000번이 필요하면 연결이 셋은 있어야 해요. 넘친 요청은 오류 없이 **손님 쪽에서 줄을 서서** 느려져요. 상한은 서버가 정하고 제품마다 달라요.

## 9. 실제 코드 및 설정 예시

**설정: 약속 파일.** 숫자는 순서가 아니라 필드의 번호예요. 한번 쓰면 바꾸지 않아요([[21-04_직렬화와_Protocol_Buffers|21-04 직렬화와 Protocol Buffers]]).

```protobuf
syntax = "proto3";
package ride;

service Ride {
  rpc GetBike (BikeId) returns (Bike);
  rpc Watch (BikeId) returns (stream Place);
}
message BikeId { int64 id = 1; }
message Bike   { int64 id = 1; string place = 2; int32 battery = 3; }
message Place  { double lat = 1; double lon = 2; }
```

**코드: 서버.** 스프링 부트 4.2는 `spring-boot-starter-grpc-server`를 넣으면 9090번에서 받아요.

```java
@GrpcService
class RideService extends RideGrpc.RideImplBase {
    @Override
    public void getBike(BikeId ask, StreamObserver<Bike> out) {
        if (ask.getId() > 200) {
            out.onError(Status.NOT_FOUND
                .withDescription("no bike " + ask.getId()).asException());
            return;
        }
        out.onNext(Bike.newBuilder().setId(ask.getId()).setPlace("마포").build());
        out.onCompleted();                       // 빠뜨리면 손님은 끝을 몰라요
    }
}
```

**코드: 손님.** 채널은 한 번만 만들고, 데드라인은 **부를 때마다** 새로 정해요. 스텁에 붙여 두고 다시 쓰면 이미 지난 시각이 돼요.

```java
ManagedChannel channel = Grpc.newChannelBuilder(
        "bikes.example.com:9090", InsecureChannelCredentials.create())
    .defaultLoadBalancingPolicy("round_robin")   // 기본은 pick_first
    .build();
var stub = RideGrpc.newBlockingStub(channel);

Bike bike = stub.withDeadlineAfter(500, TimeUnit.MILLISECONDS).getBike(ask);
```

`InsecureChannelCredentials`는 암호가 없어요. 실습용이고, 실제로는 `TlsChannelCredentials`를 써요.

**설정: 문이 요청마다 나누게.** nginx는 `grpc_pass`예요. 서버가 연결을 가끔 끊게 하려면 스프링의 설정을 써요.

```nginx
server { listen 9101; http2 on; location / { grpc_pass grpc://rides; } }
```

```properties
# 5분 넘은 연결은 하던 요청을 마치고 닫아요. 기본은 끊지 않음이에요
spring.grpc.server.keepalive.connection.max-age=5m
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 약속이 코드라 틀린 필드를 컴파일할 때 알아요 | `.proto`를 나누고 맞추는 일이 생겨요 |
| 작고 빨라요. 연결 하나로 많이 불러요 | 사람이 바로 읽지 못해요. `grpcurl` 같은 도구가 필요해요 |
| 스트리밍과 데드라인이 처음부터 있어요 | HTTP 캐시, 브라우저, 상태 코드 감시가 안 돼요 |

## 11. 관련 기술과 비교

| | gRPC | REST와 JSON |
|---|---|---|
| 부르는 것 | 함수 | 자원 |
| 나르는 길 | HTTP/2(필수) | HTTP 어느 버전이든 |
| 약속 | `.proto` 필수 | OpenAPI(선택) |
| 오류 | `grpc-status` | HTTP 상태 코드 |
| 잘 맞는 곳 | 우리 서버끼리, 양쪽을 함께 고칠 때 | 누가 쓸지 모르는 공개 API |

자바의 RMI나 예전의 Sun RPC(RFC 5531)도 RPC예요. RMI는 자바끼리만 돼요.

## 12. 실제 서비스 적용 사례

- **쿠버네티스**: 노드의 kubelet이 컨테이너 실행기에 일을 시킬 때 gRPC로 정한 약속(CRI, Container Runtime Interface)을 써요.
- **etcd**: 쿠버네티스의 저장소예요. 값이 바뀌면 알려 주는 일을 양방향 스트리밍으로 해요.
- **바깥은 REST, 안은 gRPC**: API 게이트웨이가 JSON을 받아 안쪽에는 gRPC로 바꿔 불러요.

## 13. 장애 상황과 해결 방법

### 13.1 파드를 열 개로 늘려도 두 개만 바빠요

**상황**: CPU가 두 파드만 90%이고 나머지는 놀아요.

**원인**: 손님 쪽 서버가 두 대이고 연결도 둘이에요. 쿠버네티스의 Service는 연결마다 나눠요.

**확인**: 서버마다 `ss -tn state established '( sport = :9090 )'`로 연결 수를 봐요.

**임시 해결**: 손님 쪽을 다시 켜서 새로 연결하게 해요. **근본 해결**: L7로 나누는 문을 두거나, headless Service와 `round_robin`으로 손님이 나눠요. **재발 방지**: 서버에 `max-age`를 두고, 파드별 요청 수를 그래프로 봐요.

### 13.2 답이 영원히 안 와요

**상황**: 스레드가 gRPC 호출에서 몇 분째 멈춰 있어요. 오류도 없어요.

**원인**: 데드라인을 정하지 않았어요. gRPC는 기본으로 제한 시간이 없어요.

**확인**: 스레드 덤프에서 `ClientCalls.blockingUnaryCall`에 서 있는 스레드를 찾아요.

**임시 해결**: 멈춘 상대 서버를 빼요. **근본 해결**: 모든 호출에 데드라인을 줘요. **재발 방지**: 데드라인이 없는 호출을 막는 인터셉터를 공통으로 넣어요.

### 13.3 큰 답만 RESOURCE_EXHAUSTED가 나요

**상황**: 목록이 길어진 날부터 `gRPC message exceeds maximum size 4194304`가 나요.

**원인**: 받는 메시지의 기본 상한이 4MB(4,194,304바이트)예요.

**확인**: 오류에 적힌 크기를 봐요.

**임시 해결**: 상한을 늘려요. **근본 해결**: 쪽을 나누거나 서버 스트리밍으로 나눠 보내요. **재발 방지**: 목록을 주는 함수에는 처음부터 개수 상한을 둬요.

## 14. 자주 하는 오해

- **"함수처럼 부르니 함수처럼 빠르다."** 네트워크를 건너요. 느리고, 끊기고, 됐는지 모를 수 있어요.
- **"gRPC는 바이너리라서 REST보다 항상 빠르다."** 메시지는 작아져요. 하지만 왕복 시간과 데이터베이스 시간은 그대로예요([[21-11_통신_방식_선택과_호출_비용|21-11 통신 방식 선택과 호출 비용]]).
- **"HTTP 200이니 성공이다."** 없는 함수를 불러도 200이에요.
- **"DEADLINE_EXCEEDED면 처리가 안 된 것이다."** 서버는 끝냈는데 답이 늦었을 수 있어요.
- **"스트리밍이 더 좋은 기능이다."** 나누기도 다시 잇기도 어려워요. 단항으로 되면 단항이 나아요.

## 15. 실습

**환경**: [[21-01_API와_통신_방식의_분류|21-01 API와 통신 방식의 분류]]의 실습망, Spring Boot 4.2.1의 gRPC 앱, nginx 1.30. 왕복은 2ms예요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/21-03/ride
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../21-01 && . ./lib.sh && . ../21-03/more.sh
up 2; app 21-03/ride; A=api.example.com:9090
```

**바이트로 부르기: 123번은 `grpc-status: 0`, 999번은 5예요. HTTP는 둘 다 200이에요.**

```bash
raw "00 00 00 00 02 08 7b" /ride.Ride/GetBike
raw "00 00 00 00 03 08 e7 07" /ride.Ride/GetBike
```

**스트리밍: 답이 0.3초마다, 1,000개를 보내고 답 하나, 주고받기예요.**

```bash
for w in watch record talk; do call $A $w; done
```

**데드라인: 살피는 서버(777)는 6번째쯤 멈추고, 안 살피는 서버(778)는 20개를 다 해요.**

```bash
call $A late 777; call $A late 778; sleep 2; applog | tail -4
```

**두 대로 나누기: 연결만 잇는 문은 1000/0, 요청을 읽는 문과 손님이 돌아가며 부르기는 500/500이에요.**

```bash
pair; front 21-03/nginx.conf
call api.example.com:9100 many 1000; got
call api.example.com:9101 many 1000; got
call bikes.example.com:9090 many 1000 round_robin; got
```

**연결을 2초마다 끊기: 연결만 잇는 문을 지나도 두 대가 비슷하게 받아요.** 비율은 할 때마다 달라요.

```bash
pair --spring.grpc.server.keepalive.connection.max-age=2s
call api.example.com:9100 many 2000; got
```

**정리**: `down`

## 16. 핵심 요약

- gRPC 요청은 POST이고, 본문은 압축 여부와 길이, 메시지로 이뤄져요.
- 결과는 트레일러의 `grpc-status`에 있어요. HTTP 상태만 보면 늘 성공이에요.
- 데드라인은 서버까지 전해지지만, 멈추는 것은 우리 코드예요.
- 실무에서 특히: 채널은 하나를 계속 쓰고, 데드라인은 호출마다 줘요.
- 면접에서 특히: 연결 하나에 몰리는 문제와 L7, 손님 쪽 분산, `max-age`를 함께 말해요.
- 장애 분석에서 특히: 서버별 **연결 수와 요청 수를** 나란히 봐요.

## 17. 이해도 검증

1. **(객관식)** 없는 함수를 gRPC로 불렀을 때의 HTTP 상태는?
   ① 200 ② 404 ③ 405 ④ 501
2. **(단답형)** 본문 뒤에 오는 헤더를 무엇이라고 하나요?
3. **(단답형)** grpc-java에서 손님이 서버들을 돌아가며 부르게 하는 정책의 이름은?
4. **(계산)** `00 00 00 00 0c`로 시작하는 본문의 메시지는 몇 바이트인가요? 본문 전체는요?
5. **(계산)** 연결 하나에 동시에 128개까지, 하나에 40ms예요. 1초에 8,000번을 부르려면 연결이 적어도 몇 개 필요한가요?
6. **(서술형)** gRPC가 결과를 헤더가 아니라 끝에 보내는 까닭을 설명해 보세요.
7. **(동작 원리)** 손님이 데드라인에 걸려 떠나면 서버의 일은 저절로 멈추나요?
8. **(장애 분석)** 배포로 서버를 새로 띄운 뒤, 새 서버에는 요청이 거의 안 가요. 왜 그런가요?
9. **(설계)** 스마트폰 앱, 우리 서버 여섯, 제휴사 하나가 있어요. 어디에 gRPC와 REST를 쓸까요?

> [!success]- 정답과 해설
> 1. **없는 함수의 HTTP 상태**: 200이에요. `grpc-status`가 12(UNIMPLEMENTED)예요.
> 2. **본문 뒤의 헤더**: 트레일러.
> 3. **돌아가며 부르는 정책**: `round_robin`. 기본은 `pick_first`예요.
> 4. **본문의 크기**: `0c`는 12예요. 메시지는 12바이트, 머리 5바이트를 더해 17바이트예요.
> 5. **필요한 연결**: 한 자리가 1초에 25번, 연결 하나가 128 × 25 = 3,200번이에요. 8,000 ÷ 3,200 = 2.5라 셋이 필요해요.
> 6. **끝에 보내는 까닭**: 답을 줄줄이 보내는 중에 실패할 수 있어요. 헤더는 이미 떠났으니 마지막에 결과를 적어요.
> 7. **떠난 손님의 일**: 호출은 취소됐다고 표시되지만 우리 코드는 계속 돌아요. `Context.current().isCancelled()`를 살피거나 취소를 듣고 멈춰야 해요.
> 8. **새 서버가 한가한 까닭**: 손님들이 예전 서버와의 연결을 그대로 쓰고 있어요. 서버에 연결의 최대 나이를 두거나 요청 단위로 나누는 문을 둬요.
> 9. **나눠 쓰기**: 우리 서버끼리는 gRPC, 제휴사에는 REST로 열어요. 앱은 팀이 `.proto`를 함께 관리할 수 있으면 gRPC도 되지만, 캐시와 디버깅이 쉬운 REST가 무난해요.

## 18. 예상 기술 면접 질문

**Q1. gRPC를 쿠버네티스에서 쓸 때 부하 분산이 안 되는 까닭은 무엇인가요?**

- 답변: 쿠버네티스의 Service는 연결이 생길 때 파드를 골라요. gRPC는 HTTP/2 연결 하나를 오래 쓰니 모든 요청이 처음 고른 파드로 가요. 요청을 읽는 L7 프록시나 서비스 메시를 두거나, headless Service로 파드 주소를 모두 받아 손님이 돌아가며 불러요.
- 꼬리 질문: 가장 적은 손으로 고치려면요? (서버에 연결의 최대 나이를 둬요. 고르지는 않지만 한 대로 굳지 않아요.)

**Q2. REST 대신 gRPC를 고르는 기준은 무엇인가요?**

- 답변: 양쪽을 우리가 함께 고칠 수 있고, 호출이 잦고, 약속을 코드로 강제하고 싶을 때예요. 바깥에 여는 API나 캐시가 중요한 조회는 REST가 맞아요.
- 꼬리 질문: gRPC로 바꾸면 얼마나 빨라지나요? (메시지 크기와 변환 시간만 줄어요. 데이터베이스가 대부분이면 차이가 작아요. 재고 정해요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 바이트, 상태, 스트리밍, 데드라인, 서버 두 대의 요청 수는 직접 봤어요. gRPC-Web, 4MB 상한의 오류, 쿠버네티스의 상황은 문서로만 봤어요.

- [gRPC over HTTP/2](https://github.com/grpc/grpc/blob/master/doc/PROTOCOL-HTTP2.md): 다섯 바이트의 머리, 트레일러, `grpc-timeout`
- [gRPC: Deadlines](https://grpc.io/docs/guides/deadlines/): 기본은 제한 없음, 서버의 취소와 이어 넘기기
- [gRPC: Status Codes](https://grpc.io/docs/guides/status-codes/): 상태의 번호와 뜻
- [gRPC: Performance Best Practices](https://grpc.io/docs/guides/performance/): 채널 다시 쓰기, 스트리밍의 주의점
- [gRPC: Load Balancing](https://github.com/grpc/grpc/blob/master/doc/load-balancing.md): 호출마다 나누기, `pick_first`와 `round_robin`
- [gRPC Web](https://github.com/grpc/grpc/blob/master/doc/PROTOCOL-WEB.md): 브라우저를 위한 모양
- [Kubernetes: gRPC Load Balancing without Tears](https://kubernetes.io/blog/2018/11/07/grpc-load-balancing-on-kubernetes-without-tears/)
- [Spring Boot: gRPC](https://docs.spring.io/spring-boot/reference/io/grpc.html): 스타터와 9090번
