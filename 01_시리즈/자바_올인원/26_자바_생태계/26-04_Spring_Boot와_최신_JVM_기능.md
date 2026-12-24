---
id: "26-04"
title: Spring Boot와 최신 JVM 기능
part: "[[26-00_자바_생태계_지도]]"
level: 3
since: ""
checked_jdk: 25
status: review
prereq: ["[[26-03_Spring은_자바의_어떤_기능으로_만들어졌나]]", "[[14-15_가상_스레드]]", "[[14-16_가상_스레드_심화]]", "[[17-07_시작_시간_최적화]]", "[[17-08_GraalVM과_네이티브_이미지]]"]
aliases: [가상 스레드 스프링, spring.threads.virtual.enabled, spring.main.keep-alive, 가상 스레드 톰캣, 고정, pinning, JEP 491, synchronized 고정, 캐리어 스레드, AOT 캐시, AOTCacheOutput, Project Leyden, 레이든, Spring AOT, 네이티브 이미지, native image, GraalVM, CRaC, 체크포인트 복원, spring.context.checkpoint, spring.context.exit, 시작 시간, 콜드 스타트]
tags: [java/ecosystem, java/performance, java/concurrency, level/3, interview]
---

# 26-04. Spring Boot와 최신 JVM 기능 — 가상 스레드, AOT 캐시, 네이티브 이미지, CRaC

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(26-03) Spring이 실행 중에 리플렉션과 프록시로 일한다는 걸 봤어요. 이 노트는 그 Spring Boot가 **최신 JVM 기능**을 어떻게 쓰는지예요. 요청 처리 쪽은 **가상 스레드**(JDK 21)로 스레드 수의 벽을 넘고, 시작 쪽은 **AOT 캐시**(JDK 24·25), **네이티브 이미지**(GraalVM), **CRaC**(체크포인트·복원)로 콜드 스타트를 줄여요. 각각 무엇을 얻고 무엇을 내주는지 비교해요.
> **이 노트**에서는 톰캣 기본 풀 크기(200)와 가상 스레드에 같은 블로킹 요청 1000개를 맡겼어요. 풀 200은 **281\~324ms**에 OS 스레드 **206개**, 가상 스레드는 **76\~83ms**에 OS 스레드 **10개**였어요. 그런데 커넥션 풀이 20개뿐이면 둘 다 **약 1초**로 같았어요. `synchronized` 안에서 기다리는 가상 스레드 100개는 JDK 21에서 **2.5초**(캐리어 2개에 고정), JDK 25에서 **64\~67ms**였어요. 26-03의 미니 컨테이너(빈 1000개)를 jar로 묶어 AOT 캐시로 시작하니 컨테이너 시간이 **558\~672ms → 364\~404ms**로 줄었고, 클래스 경로가 **폴더**면 캐시를 아예 만들 수 없었어요(`Cannot have non-empty directory in paths`). 진짜 Spring Boot 4.2.1 앱은 첫 응답까지 그냥 **2.5\~3.2초**, AOT 캐시와 Spring AOT를 함께 쓰면 **0.5\~0.6초**, 네이티브 이미지와 예열 뒤 CRaC 복원은 **0.06\~0.13초**였어요(⑤).
> **다음**은 가상 스레드와 경쟁해 온 다른 길, 리액티브 프로그래밍이에요: [[26-05_리액티브(Reactor·WebFlux)_vs_가상_스레드|26-05 리액티브(Reactor·WebFlux) vs 가상 스레드]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **Spring Boot는 JVM의 새 기능을 "설정 한 줄"로 쓰게 해 줘요. `spring.threads.virtual.enabled=true`면 요청마다 가상 스레드를 써서 기다림이 많은 서비스의 동시 처리 수를 스레드 풀 크기에서 풀어 주고, AOT 캐시·네이티브 이미지·CRaC는 "시작할 때 매번 하던 일"(클래스 로딩·링킹, 리플렉션, JIT 예열)을 미리 해 두거나 저장해 두어 콜드 스타트를 줄여요. 다만 어느 것도 공짜가 아니라서, 병목이 어디인지(스레드인가, DB인가, 시작인가)를 먼저 알아야 제대로 고를 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 작업자와 개점 준비
> - **플랫폼 스레드 풀** = 정규직 작업자 200명. 택배(외부 응답)를 기다리는 동안에도 자리를 지켜요. 손님이 1000명이면 800명은 줄을 서요(①).
> - **가상 스레드** = 손님마다 붙는 **번호표 담당자**. 기다리는 동안엔 자리를 비우고, 택배가 오면 빈 작업대(캐리어 스레드)에 앉아 이어서 일해요. 작업대는 CPU 수만큼(이 환경 2개)인데도 1000명이 동시에 진행돼요.
> - **고정(pinning)** = 담당자가 `synchronized` 사물함을 연 채로 기다리면 작업대를 비울 수 없었던 옛 규칙(JDK 21). JDK 24부터는 사물함을 연 채로도 자리를 비울 수 있어요(②).
> - **AOT 캐시** = 어제 개점 준비를 **사진으로 찍어 두고** 오늘은 그대로 펼치기(③). **네이티브 이미지** = 공장을 아예 **완제품 조립 라인 하나로 굳히기**. **CRaC** = 가동 중인 공장을 **통째로 얼렸다가 녹이기**(⑤).
>
> **비유가 깨지는 지점**: 번호표 담당자를 늘려도 **창고 열쇠**(DB 커넥션)가 20개뿐이면 동시에 창고에 들어가는 사람은 20명이에요(①의 약 1초). 가상 스레드는 "기다리는 비용"을 없애 줄 뿐, **아래쪽 자원의 한계**를 없애 주진 않아요.

## 2. 가상 스레드로 요청 처리하기

```text
① 요청 1000개, 각각 50ms 기다리는 외부 호출(블로킹) — CPU 2개                                        (실측, 네 번: 범위는 아래 글)
  플랫폼 스레드 풀 200(톰캣 기본 maxThreads)    걸린 시간   281 ms | 처리량   3559 요청/초 | OS 스레드 최고  206개(시작 전 6개)
  가상 스레드(요청마다 하나)                    걸린 시간    76 ms | 처리량  13158 요청/초 | OS 스레드 최고   10개(시작 전 6개)
  플랫폼 스레드 풀 1000                     걸린 시간   267 ms | 처리량   3745 요청/초 | OS 스레드 최고 1010개(시작 전 10개)
  커넥션 풀이 20개뿐이면(Semaphore 20, 요청 400개):
    플랫폼 스레드 풀 200                    걸린 시간  1042 ms | 처리량    384 요청/초 | OS 스레드 최고  210개(시작 전 10개)
    가상 스레드                           걸린 시간  1011 ms | 처리량    396 요청/초 | OS 스레드 최고   10개(시작 전 10개)
```

```properties
# application.properties — Java 21+ (Spring Boot 3.2부터)
spring.threads.virtual.enabled=true
spring.main.keep-alive=true          # 가상 스레드는 데몬이라, 남은 스레드가 모두 가상이면 JVM이 끝나 버릴 수 있어요
```

- **왜 빨라지나.** 요청 하나가 50ms 동안 **기다리기만** 해요(DB·외부 API 응답). 풀 200은 한 번에 200개만 기다릴 수 있어 1000개를 다섯 번에 나눠 처리했고(281\~324ms), 가상 스레드는 1000개가 **동시에 기다리고** 끝났어요(76\~83ms). 가상 스레드가 `sleep`·소켓 읽기·락 대기에서 막히면 JVM이 그 스택을 힙에 떼어 두고 캐리어(플랫폼) 스레드를 다른 가상 스레드에 내줘요(14-15·14-16). 그래서 OS 스레드는 10개(캐리어 2개 + JVM 기본 스레드)로 그대로였어요.
- **플랫폼 스레드를 1000개 만들면?** 시간은 201~267ms로 풀 200보다 나았지만, OS 스레드가 **1010개**였어요. 스레드마다 스택 메모리(기본 최대 1MB 예약)와 OS 스케줄링 비용이 붙어서, 동시 요청이 수만 개로 늘면 이 방식은 메모리와 문맥 전환에서 먼저 무너져요.
- **병목이 아래에 있으면 같아요.** 커넥션 풀을 `Semaphore(20)`으로 흉내 내자, 풀 200도 가상 스레드도 400개 × 50ms ÷ 20 = **약 1초**였어요(1007~1053ms). 가상 스레드는 "기다리는 스레드가 비싸다"는 문제만 풀어요. DB 커넥션 수, 외부 API의 처리 한도, CPU는 그대로예요. 오히려 동시 요청이 쉽게 늘어나니, 커넥션 풀 대기 시간 초과나 외부 API 과부하가 **더 빨리** 드러날 수 있어요. 동시 처리 수를 제한하려면 풀 크기 대신 `Semaphore` 같은 명시적인 제한을 둬요.
- **Spring Boot에서 켜면.** `spring.threads.virtual.enabled=true`(Java 21 이상, 문서는 Java 24 이상을 강하게 권해요)로 켜면 내장 서버의 요청 처리와 Spring의 작업 실행기 등이 가상 스레드를 써요. 문서는 이때 **스레드 풀 설정 속성이 더 이상 효과가 없다**(가상 스레드는 JVM 공용 캐리어 풀에서 돌기 때문)고, 가상 스레드는 데몬이라 `@Scheduled`만 남은 앱은 JVM이 끝날 수 있으니 `spring.main.keep-alive=true`를 권해요.
- **잘 맞는 곳과 아닌 곳.** 기다림이 대부분인 I/O 중심 서비스(외부 API 호출, DB 조회 위주)에 잘 맞아요. 계산이 대부분인 CPU 중심 작업은 캐리어가 CPU 수만큼이라 이득이 없고, 요청마다 큰 객체를 `ThreadLocal`에 캐시하는 코드는 가상 스레드 수만큼 복제되어 메모리를 먹어요. 그럴 땐 공유 캐시나 `ScopedValue`(JDK 25, 14-18)로 바꿔요.

**핵심 정리** — 기다림이 많은 요청은 가상 스레드로 동시에 기다리게(실측 281\~324ms → 76\~83ms, OS 스레드 206 → 10). 플랫폼 스레드를 늘리면 OS 스레드가 그만큼(실측 1010개). 병목이 커넥션 풀이면 같음(실측 둘 다 약 1초). Boot는 `spring.threads.virtual.enabled=true` + `spring.main.keep-alive=true`, 풀 크기 설정은 무의미해져요.

## 3. 고정(pinning) — JDK 21과 JDK 25의 차이

```text
② 가상 스레드 100개가 각자 synchronized 블록 안에서 50ms 기다리면(캐리어 스레드 = CPU 수)          (실측, 네 번)
  JDK 21 synchronized 2529 ms, ReentrantLock 55 ms
  JDK 25 synchronized 65 ms, ReentrantLock 54 ms
```

```java
Object lock = new Object();                  // 요청마다 다른 락: 서로 경합하지 않아요
ex.submit(() -> {
    synchronized (lock) {
        Thread.sleep(50);                    // JDK 21: 이 동안 캐리어 스레드를 붙잡고 놓지 않음(고정)
    }
});
```

- **무엇이 고정인가.** JDK 21의 가상 스레드는 `synchronized` 블록(모니터) 안에서 막히면 캐리어 스레드에서 **떨어질 수 없었어요**. 모니터의 소유자 정보가 OS 스레드에 묶여 있었기 때문이에요. 그래서 캐리어 2개가 차례로 붙잡혀, 100개 × 50ms ÷ 2 = **약 2.5초**(2521\~2537ms)가 걸렸어요. 같은 코드를 `ReentrantLock`으로 바꾸면 고정이 없어 53\~56ms였어요. JDK 21 시절 "가상 스레드를 쓰려면 `synchronized`를 `ReentrantLock`으로 바꾸라"는 조언이 이것 때문이에요.
- **JDK 24에서 풀렸어요.** JEP 491(JDK 24)이 모니터를 가상 스레드 단위로 다시 구현해서, `synchronized` 안에서 막혀도 캐리어를 내놓아요. JDK 25에서는 같은 코드가 64~67ms였어요. Spring Boot 문서가 가상 스레드에 Java 24 이상을 강하게 권하는 이유이기도 해요. 오래된 JDBC 드라이버나 라이브러리 내부의 `synchronized`까지 고칠 필요가 없어졌으니까요.
- **아직 남은 고정.** 네이티브 메서드(JNI)나 FFM으로 부른 C 코드가 다시 자바를 불러 그 안에서 막히면 여전히 캐리어를 붙잡아요(15-16·15-17). JEP 491은 `synchronized`와 무관한 경우가 몇 가지 더 남아 있다고 밝혀요. 그리고 고정이 아니어도, 캐리어 수(기본 CPU 수)보다 많은 가상 스레드가 **계산**을 하면 차례를 기다려요. 고정이 의심되면 JFR의 `jdk.VirtualThreadPinned` 이벤트로 찾아요(18장).

**핵심 정리** — JDK 21: `synchronized` 안에서 막히면 캐리어 고정(실측 2.5초), `ReentrantLock`은 고정 없음(실측 54ms). JDK 24의 JEP 491로 해결(실측 JDK 25 65ms). 네이티브 호출 중 고정은 남아 있고, JFR `jdk.VirtualThreadPinned`로 찾아요. 가상 스레드는 JDK 25 같은 최신 LTS에서 쓰는 게 좋아요.

## 4. 시작 시간 ① — AOT 캐시(Project Leyden)

```text
③ 26-03 미니 컨테이너 + 클래스 2000개(빈 1000개) 앱 — 시작해서 컨테이너를 다 만들고 끝날 때까지(5번 평균)   (실측, 네 번: 범위는 아래 글)
  클래스 경로가 폴더면 훈련 실행 결과: [[0.797s][error][aot] Error: non-empty directory 'work/fw', [0.797s][error][aot] Error: non-empty directory 'work/gen', Error occurred during CDS dumping, Cannot have non-empty directory in paths]
  훈련 실행 + 캐시 만들기 2254 ms, 캐시 파일 17 MB
  (jar 안에서 클래스 파일 2001개 읽음, 후보 1000개)
  CDS 끔(-Xshare:off)         컨테이너 합계  597.9 ms | 프로세스   733 ms
  기본(JDK의 CDS)               컨테이너 합계  598.5 ms | 프로세스   678 ms
  AOT 캐시(-XX:AOTCache)       컨테이너 합계  402.0 ms | 프로세스   479 ms
```

```bash
# JDK 25+: 훈련 실행 한 번으로 캐시 만들기(JEP 514) → 다음부터 캐시로 시작
java -XX:AOTCacheOutput=app.aot -cp framework.jar:app.jar gen.ManyApp
java -XX:AOTCache=app.aot      -cp framework.jar:app.jar gen.ManyApp
# Spring 공식 안내(Java 25+): 컨텍스트를 다 만든 시점에 끝내는 훈련 실행
java -XX:AOTCacheOutput=app.aot -Dspring.context.exit=onRefresh -jar application.jar
```

- **무엇을 저장하나.** 훈련 실행에서 실제로 쓰인 클래스를 **읽고 검증하고 링킹한 상태**로 캐시 파일에 저장하고(JEP 483, JDK 24), JDK 25부터는 한 번의 실행으로 캐시를 만들고(JEP 514), 메서드 프로파일까지 담아 JIT이 더 빨리 최적화하게 해요(JEP 515). 26-03의 미니 컨테이너는 시작마다 클래스 1000개를 로딩하고 리플렉션으로 생성자를 찾는데, 캐시로 그 준비가 줄어 컨테이너 시간이 기본 558\~672ms → **364\~404ms**, 프로세스 전체가 633\~777ms → **431\~479ms**로 줄었어요(약 30\~40%). 캐시는 17MB였어요.
- **조건이 까다로워요.** 클래스 경로에 **비어 있지 않은 폴더**가 있으면 캐시를 만들 수조차 없었어요(`Cannot have non-empty directory in paths`). IDE나 `mvn spring-boot:run`처럼 `target/classes` 폴더로 실행하는 방식은 안 되고, jar로 묶어야 해요. Spring 문서는 여기에 더해 **같은 JVM**, **같은 클래스 경로를 같은 순서로**(뒤에 덧붙이는 건 가능하지만 캐시되지 않음), **jar 타임스탬프 유지**를 조건으로 들고, `-Xlog:class+load`로 `source: shared objects file`이 찍히는지 확인하라고 해요. 조건이 어긋나면 JVM은 경고하고 캐시 없이 시작해요(앱은 돌지만 빨라지지 않음).
- **CDS를 꺼도 차이가 작았던 이유.** 26-01의 작은 HTTP 서버와 달리, 이 앱은 **앱 클래스**(1000개 빈 + 미니 컨테이너)가 대부분이라 JDK 클래스만 담은 기본 CDS의 효과가 작았어요(기본과 CDS 끔이 비슷). 앱 클래스까지 담는 AOT 캐시가 큰 차이를 냈어요.
- **Spring Boot의 쪽.** Boot 3.3부터 CDS를, 이후 AOT 캐시를 공식 지원하고, Boot 4.1 문서는 Java 25 이상에서 `-XX:AOTCacheOutput`과 `-Dspring.context.exit=onRefresh`를 안내해요. `onRefresh`는 "모든 싱글톤을 만들고, 아직 생명주기(서버 시작)는 시작하기 전"에 끝내라는 뜻이라 26-03의 미니 컨테이너가 컨테이너를 다 만들고 끝나는 것과 같은 지점이에요. Spring 문서는 JEP 515의 프로파일까지 살리려면 `onRefresh` 대신 **운영과 비슷한 일을 조금 해 본** 훈련 실행으로 캐시를 만들라고 권해요.

**핵심 정리** — AOT 캐시 = 훈련 실행에서 쓰인 클래스를 로딩·링킹된 상태로 저장(JEP 483·514, 프로파일은 515). 실측 컨테이너 558\~672ms → 364\~404ms. 클래스 경로는 jar만(실측: 폴더면 생성 실패), 같은 JVM·같은 순서·타임스탬프 유지. Spring은 `-Dspring.context.exit=onRefresh` 훈련을 안내해요.

## 5. 시작 시간 ② — 네이티브 이미지와 CRaC

```text
④ 이 JDK(OpenJDK 25.0.4.1+1-1-24.04.4-Ubuntu)에 없는 것                                              (실측, 네 번 같음)
  CRaC 옵션 → Unrecognized VM option 'CRaCCheckpointTo=work/cr'
  native-image 도구 → 없음(GraalVM 배포판에만 있어요)
```

우분투의 OpenJDK에는 두 기능이 없어서, 네이티브 이미지는 GraalVM 계열 도구(Liberica NIK 25)로, CRaC는 CRaC를 지원하는 Azul Zulu 25로 **같은 앱**을 만들어 돌렸어요.

```text
⑤ 같은 Spring Boot 4.2.1 앱 — 첫 응답까지, 그 뒤 요청 300개를 차례로 보낸 시간, 메모리(3번의 최소~최대)
  그대로: java -jar app.jar             첫 응답   2,474~3,187 ms | 다음 300개   746~834 ms | RSS 195~200 MB
  jar 풀어 두기(jarmode=tools extract)  첫 응답   1,795~2,754 ms | 다음 300개   523~677 ms | RSS 182~188 MB
   + Spring AOT                        첫 응답   1,246~1,504 ms | 다음 300개   434~617 ms | RSS 174~183 MB
   + AOT 캐시(훈련: onRefresh)          첫 응답       861~902 ms | 다음 300개   384~554 ms | RSS 197~210 MB
   + AOT 캐시(훈련: 요청 3000개)       첫 응답     664~1,034 ms | 다음 300개   448~567 ms | RSS 179~205 MB
   + AOT 캐시(요청 3000개) + Spring AOT 첫 응답       535~589 ms | 다음 300개   320~354 ms | RSS 186~199 MB
  네이티브 이미지                       첫 응답        59~128 ms | 다음 300개    93~115 ms | RSS 91~92 MB
  CRaC 복원(체크포인트: onRefresh)      첫 응답       350~376 ms | 다음 300개   419~477 ms | RSS 158~163 MB
  CRaC 복원(체크포인트: 요청 3000개 뒤) 첫 응답         59~64 ms | 다음 300개   192~216 ms | RSS 143~155 MB
  파일 크기: app.jar 19 MB, AOT 캐시 51 MB(onRefresh)·56 MB(요청까지), 네이티브 실행 파일 83 MB, CRaC 체크포인트 129 MB
```
```bash
# 네이티브 이미지: GraalVM을 설치했을 때(⑤는 같은 일을 도커의 native-image로 했어요: real/build-native.sh)
./mvnw -Pnative native:compile          # 빌드 시점에 Spring AOT가 빈 정의 코드·리플렉션 힌트를 만들고 native-image가 실행 파일로 컴파일
./target/myapp                           # JVM 없이 바로 실행

# CRaC(CRaC 지원 JDK, Linux 전용)
java -XX:CRaCCheckpointTo=cr -Dspring.context.checkpoint=onRefresh -jar app.jar   # 컨텍스트를 만든 뒤 체크포인트를 남기고 종료
java -XX:CRaCRestoreFrom=cr                                                         # 저장한 프로세스 상태에서 바로 재개
jcmd <pid> JDK.checkpoint                                                           # onRefresh 대신, 요청을 처리해 데운 앱을 원하는 순간에 얼리기
```

- **네이티브 이미지는 "닫힌 세계".** GraalVM의 `native-image`는 빌드할 때 `main`에서 도달할 수 있는 코드만 골라 **기계어 실행 파일**로 미리 컴파일하고, 클래스 초기화 일부와 힙 일부까지 이미지에 담아요(17-08). 그래서 첫 응답이 59\~128ms, 메모리가 91MB로 가장 가벼웠지만(그냥 JVM은 2.5\~3.2초, 200MB 안팎), 빌드가 **2분 38초** 걸렸고(메모리도 2.7GB까지 썼어요), 실행 중에 새 클래스를 로딩할 수 없으며, 리플렉션·동적 프록시·리소스는 빌드 시점에 **미리 알려 줘야** 해요. 26-03에서 본 Spring의 방식(실행 중 스캔·리플렉션·프록시 생성)과 정면으로 부딪치는 부분이라, Spring Boot 3부터 **Spring AOT**가 빌드 시점에 빈 정의를 만드는 자바 코드와 리플렉션 "힌트"(`RuntimeHints`)를 생성해 이 간극을 메워요. 프로필(`@Profile`)이나 조건(`@ConditionalOnProperty`)도 빌드할 때 **한 번 정해지는** 제약이 생겨요.
- **CRaC는 "얼렸다가 녹이기".** CRaC(Coordinated Restore at Checkpoint)는 OpenJDK 프로젝트로, 예열까지 끝난 JVM 프로세스의 메모리 상태를 파일로 저장했다가 복원해요. JIT이 데운 코드까지 그대로라 시작 직후부터 빨라요. **언제 얼리느냐**가 중요해서, 컨텍스트만 만들고 얼리면(`onRefresh`) 첫 응답이 350\~376ms, 요청 3,000개로 데운 뒤 얼리면 **59\~64ms**였고 다음 요청 300개도 절반 시간에 끝났어요. 하지만 열린 소켓·파일, 커넥션 풀, 난수 시드, 비밀 값처럼 **복원되면 안 되거나 다시 열어야 하는 자원**은 앱이 체크포인트 전에 닫고 복원 뒤에 다시 열어야 해요. Spring Framework 6.1·Boot 3.2부터 생명주기에 맞춰 이를 지원하고(`-Dspring.context.checkpoint=onRefresh`), Linux에서만 동작해요. JDK 표준 기능이 아니라 Azul Zulu(17·21·25 등), BellSoft Liberica(17·21) 같은 CRaC 지원 배포판이 필요해요(실측: 이 OpenJDK는 옵션 자체를 몰라요).
- **GraalVM의 위치 변화.** Oracle은 2025년 9월, GraalVM for JDK 24를 끝으로 Java SE 구독에 포함된 GraalVM을 정리하고 Native Image를 Java SE 제품 고객용으로는 중단한다고 밝혔어요. GraalVM 25(JDK 25 기반)는 계속 업데이트되지만, "JDK에 표준으로 들어오는" 시작 시간 개선은 Leyden의 AOT 캐시 쪽이에요(JDK 26 JEP 516, AOT 코드 컴파일 JEP 544는 후보 단계).

**핵심 정리** — 네이티브 이미지: 빌드 시점 닫힌 세계 → 아주 빠른 시작(실측 59\~128ms)·적은 메모리(91MB), 대신 긴 빌드(2분 38초)·동적 기능 제약 → Spring AOT가 코드·힌트 생성. CRaC: 예열된 프로세스를 저장·복원(실측 59\~64ms), 자원 재연결 필요, Linux·지원 JDK 전용(우분투 OpenJDK엔 없음). 표준 JDK의 방향은 Leyden AOT 캐시.

## 6. 무엇을 고를까

| 방식 | 시작 | 최고 처리량 | 빌드·운영 부담 | 제약 |
|---|---|---|---|---|
| 기본 JVM(JIT) | 느림(예열 필요) | 가장 높음(C2·프로파일 기반) | 없음 | 없음 |
| JVM + AOT 캐시(JDK 24·25+) | 실측 미니 컨테이너 30~40%, 부트 앱 약 70% 단축 | 같음(JEP 515로 예열도 단축) | 훈련 실행 한 번 | jar 클래스 경로, 같은 JVM·순서 |
| GraalVM 네이티브 이미지 | 가장 빠름(실측 59~128ms) | 대체로 JIT보다 낮음 | 긴 빌드, 힌트 관리 | 닫힌 세계, 동적 로딩 불가 |
| CRaC | 매우 빠름(실측 예열 뒤 복원 59~64ms) | 같음 | 체크포인트 만들기·보관 | Linux·지원 JDK, 자원 재연결 |

- **오래 도는 서버**는 기본 JVM에 AOT 캐시만 더해도 배포·확장 때의 시작이 줄어요. 가장 적은 변화로 얻는 이득이에요.
- **서버리스·짧은 배치·CLI**처럼 시작이 곧 비용인 곳은 네이티브 이미지나 CRaC를 검토해요. 그 대신 빌드 파이프라인과 테스트(네이티브로도 돌려 보기)가 늘어요.
- **동시 요청이 많고 기다림이 많은 서비스**는 가상 스레드부터 켜 보되, 커넥션 풀·외부 API 한도 같은 아래쪽 병목을 먼저 확인해요(①).

**핵심 정리** — 서버는 JIT + AOT 캐시, 시작이 비용인 곳은 네이티브 이미지·CRaC, 기다림이 많은 서비스는 가상 스레드. 어느 것이든 병목을 재고 고르기.

> [!example]- 🔮 예측해 보기: 외부 결제 API 호출이 많은 Spring Boot 서비스에 `spring.threads.virtual.enabled=true`를 켰어요. 평소엔 응답이 빨라졌는데, 트래픽이 몰린 날 오히려 장애가 커졌어요. 로그에는 HikariCP의 `Connection is not available, request timed out after 30000ms`와 결제사의 `429 Too Many Requests`가 가득해요. 무슨 일이 생긴 걸까요? (클릭해서 정답 확인)
> **정답**: 전에는 톰캣 작업 스레드 200개가 **자연스러운 동시 처리 제한** 역할을 했어요. 가상 스레드를 켜자 그 제한이 사라져 몰린 요청 수천 개가 **동시에** 커넥션 풀(예: 10~20개)과 결제 API로 달려갔어요. 커넥션을 못 얻은 요청은 30초를 기다리다 시간 초과됐고, 결제사는 한도를 넘는 요청을 429로 거절했어요. ①의 실측처럼 가상 스레드는 아래쪽 자원을 늘려 주지 않아요. 해결은 ① 경로별로 `Semaphore`나 벌크헤드로 **명시적인 동시 처리 제한**을 두고, ② 커넥션 획득 시간 제한을 짧게 해 빨리 실패시키며, ③ 외부 API에 속도 제한·재시도 백오프를 두는 거예요.
> **흔한 오해**: "가상 스레드 = 무제한 동시성 = 무조건 빠름" — 기다리는 **스레드의 비용**이 사라질 뿐, 기다리는 **대상**의 용량은 그대로예요.
> **더 생각해 보기**: 플랫폼 스레드 풀 200이 하던 "제한" 역할을 가상 스레드 환경에서 어디에 두는 게 좋을까요? 전체 한 곳? 외부 자원마다?

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `spring.threads.virtual.enabled=true`(Java 21+, 24+ 권장) + `spring.main.keep-alive=true`, 풀 크기 설정은 무의미해짐
> 2. 기다림이 많은 요청은 가상 스레드로(실측 281\~324ms → 76\~83ms, OS 스레드 206 → 10)
> 3. 커넥션 풀·외부 API가 병목이면 같음(실측 둘 다 약 1초) → 명시적 동시 처리 제한
> 4. JDK 21 `synchronized` 고정(실측 2.5초) → JDK 24 JEP 491로 해결(실측 65ms), 네이티브 호출 고정은 남음
> 5. AOT 캐시: 훈련 실행 → 로딩·링킹 상태 저장(실측 30~40% 단축), jar 클래스 경로만(실측 폴더면 실패)
> 6. 네이티브 이미지: 닫힌 세계·빠른 시작·긴 빌드, Spring AOT가 코드와 힌트 생성
> 7. CRaC: 예열된 프로세스 저장·복원, Linux·지원 JDK 전용(실측 데운 뒤 얼린 앱은 첫 응답 59~64ms), 자원 재연결 필요

## 8. ✅ 스스로 설명해 보기

- [ ] 가상 스레드가 블로킹 요청의 처리량을 높이는 원리와 한계를 설명할 수 있다
- [ ] Spring Boot에서 가상 스레드를 켤 때 함께 챙길 설정과 주의점을 말할 수 있다
- [ ] 고정(pinning)이 무엇이고 JDK 21과 24 이후가 어떻게 다른지 설명할 수 있다
- [ ] AOT 캐시가 저장하는 것과 쓰기 위한 조건을 말할 수 있다
- [ ] 네이티브 이미지와 CRaC의 장단점을 비교할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 가상 스레드를 켜면 DB 커넥션 풀이 20개여도 동시에 1000개 쿼리를 처리할 수 있다
> B. JDK 21에서는 가상 스레드가 `synchronized` 블록 안에서 막히면 캐리어 스레드를 붙잡을 수 있다
> C. AOT 캐시는 `target/classes` 같은 폴더 클래스 경로로도 문제없이 만들 수 있다
> D. 네이티브 이미지는 빌드 시점에 도달 가능한 코드만 담으므로, 리플렉션 대상은 미리 알려 줘야 한다
> E. CRaC로 복원하면 체크포인트 전에 열려 있던 DB 연결은 그대로 쓸 수 있다
> **정답**: B, D
> **해설**: A — 동시에 일하는 쿼리는 커넥션 수만큼이에요(실측 둘 다 약 1초). C — 비어 있지 않은 폴더가 있으면 캐시 생성이 실패해요(실측). E — 외부 연결은 체크포인트 전에 닫고 복원 뒤 다시 열어야 해요.

> [!example]- 🧩 퀴즈 2: JDK 25에서 `java Quiz.java`로 실행해요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.util.Set;
> import java.util.concurrent.ConcurrentHashMap;
> import java.util.concurrent.ExecutorService;
> import java.util.concurrent.Executors;
>
> public class Quiz {
>     static final ScopedValue<String> USER = ScopedValue.newInstance();
>
>     public static void main(String[] args) throws Exception {
>         Thread v = Thread.ofVirtual().name("v").unstarted(() -> { });
>         v.setPriority(Thread.MAX_PRIORITY);
>         String daemon;
>         try {
>             v.setDaemon(false);
>             daemon = "ok";
>         } catch (IllegalArgumentException e) {
>             daemon = "IAE";
>         }
>         System.out.println(v.isVirtual() + " " + v.isDaemon() + " " + v.getPriority() + " " + daemon);
>
>         Set<Thread> virt = ConcurrentHashMap.newKeySet();
>         Set<Thread> plat = ConcurrentHashMap.newKeySet();
>         try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
>             for (int i = 0; i < 10_000; i++) ex.submit(() -> virt.add(Thread.currentThread()));
>         }
>         try (ExecutorService ex = Executors.newFixedThreadPool(4)) {
>             for (int i = 0; i < 10_000; i++) ex.submit(() -> plat.add(Thread.currentThread()));
>         }
>         System.out.println(virt.size() + " " + plat.size());
>
>         String inside = ScopedValue.where(USER, "kim").call(() -> USER.get() + ":" + ScopedValue.where(USER, "lee").call(USER::get));
>         System.out.println(inside + " " + USER.isBound());
>     }
> }
> ```
> **정답**:
> ```text
> true true 5 IAE
> 10000 4
> kim:lee false
> ```
> **해설**: ① 가상 스레드는 **항상 데몬**이고(`setDaemon(false)`는 `IllegalArgumentException`), 우선순위는 늘 `NORM_PRIORITY`(5)라 `setPriority`가 무시돼요(14-15). Spring Boot가 `spring.main.keep-alive`를 권하는 이유가 이 "항상 데몬"이에요. ② 가상 스레드 실행기는 작업마다 **새 스레드**라 10,000개, 고정 풀은 스레드 4개가 작업을 나눠 맡아요. 가상 스레드는 싸서 풀로 재사용하지 않아요. ③ `ScopedValue`는 `where(...).call(...)` 범위 안에서만 값이 보이고, 안쪽 범위가 바깥 값을 잠시 가리며(`lee`), 범위가 끝나면 자동으로 풀려요(`isBound()` = `false`). `ThreadLocal`처럼 `remove()`를 잊을 일이 없어요(14-18, JDK 25 정식). 기본 세 번과 Serial·Parallel·ZGC·`-Xint`에서 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[26-05_리액티브(Reactor·WebFlux)_vs_가상_스레드|26-05 리액티브(Reactor·WebFlux) vs 가상 스레드]] — 스레드를 아끼려고 나온 리액티브 스트림과 배압을 `Flow`·`SubmissionPublisher`로 직접 만들어 보고, 가상 스레드가 나온 지금 어느 쪽을 언제 고를지 비교해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(가상 스레드가 막힐 때, 모니터 재구현, AOT 캐시의 내용물, Spring AOT가 만드는 코드) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/26-04/` (`ModernJvmLab.java` — ① 플랫폼 풀 200·1000과 가상 스레드에 블로킹 요청 1000개, `Semaphore(20)` 병목, ② `synchronized` 고정을 JDK 21·25 자식 JVM으로 비교, ③ `../26-03/framework`를 jar로 묶고 빈 1000개 앱을 만들어 CDS 끔·기본·AOT 캐시로 5번씩, ④ CRaC 옵션·`native-image` 확인; 만든 파일은 `work/`에만 두고 끝나면 지워요 / 퀴즈 확인 `quiz/Quiz.java`). JDK 21이 없으면 ②는 JDK 25만 돌아요. **진짜 Spring Boot 앱**은 `real/`에 있어요(`StartLab.java` ⑤⑥, `build-native.sh`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/26-04
> java -Dstdout.encoding=UTF-8 ModernJvmLab.java
> java quiz/Quiz.java
> cd real && mvn -q package && java -Djarmode=tools -jar build/app.jar extract --destination build/extracted
> java -Dstdout.encoding=UTF-8 StartLab.java      # 네이티브(build-native.sh)와 CRaC(인자로 그 JDK 폴더)는 준비했을 때만 재요
> ```
> **변형 과제**
> 1. ②의 `Pin.java`를 JDK 21에서 `-Djdk.virtualThreadScheduler.parallelism=8`로 돌려 보세요. 걸린 시간이 어떻게 바뀌나요? 캐리어를 늘리는 것이 왜 근본 해결이 아닐까요?
> 2. ③의 훈련 실행을 `-XX:AOTCacheOutput`만이 아니라 `-Xlog:aot` 로그와 함께 돌리고, 캐시로 실행할 때 `-Xlog:class+load`에서 `source: shared objects file`로 표시된 클래스 수를 세어 보세요.
> 3. ③에서 훈련 때와 **다른 순서**의 클래스 경로(`app.jar:framework.jar`)로 캐시를 써 보세요. JVM이 무엇이라고 경고하고, 시간은 어떻게 되나요?

#### 진짜 Spring Boot 앱의 시작 시간에서 배울 것

⑤의 표는 `/hello` 하나짜리 Spring Boot 4.2.1 앱이에요. 한 줄씩 무엇이 줄었는지 짚어 볼게요.

- **jar만 풀어도 조금.** 실행 가능한 jar(jar 안의 jar)를 `jarmode=tools extract`로 풀면 첫 응답이 조금 줄었지만 범위가 겹쳤어요. 푸는 진짜 이유는 AOT 캐시예요. 캐시는 평범한 jar들로 된 클래스 경로를 원하거든요.
- **Spring AOT는 JVM에서도 효과가 있어요.** 빈 정의를 만드는 코드를 빌드 때 만들어 두니(`-Dspring.aot.enabled=true`) 스캔과 조건 평가가 빠져 1.2~1.5초가 됐어요.
- **훈련은 운영처럼.** `onRefresh`에서 끝낸 훈련은 0.9초, 요청 3,000개를 처리한 훈련은 0.7\~1.0초였어요. 요청까지 해 본 훈련은 컨트롤러·JSON 변환 클래스와 프로파일(JEP 515)까지 담아요. 둘을 합친 **AOT 캐시 + Spring AOT가 0.5\~0.6초**로, 표준 JDK만으로 얻은 가장 좋은 값이에요.
- **네이티브와 CRaC는 한 자릿수가 달라요.** 둘 다 0.1초 안팎이에요. 네이티브는 메모리가 절반(91MB)이고, CRaC는 앱과 같은 JVM이라 예열 뒤에도 C2가 계속 최적화해요. 대신 체크포인트 파일이 129MB예요.
- **여기서 재지 않은 것.** 앱이 아주 작아서 최고 처리량 비교는 하지 않았어요. 이 표는 "시작"만 말해 줘요.

```text
⑥ 스프링 부트의 가상 스레드 스위치
  spring.threads.virtual.enabled=false → Thread[#34,http-nio-18080-exec-2,5,main]
  spring.threads.virtual.enabled=true → VirtualThread[#38,tomcat-handler-0]/runnable@ForkJoinPool-1-worker-1
  웹 서버 없이 @Scheduled(0.3초마다)만 있는 앱을 4초 지켜보기
    virtual=false, keep-alive=false → 계속 실행 중, tick 여러 번 — 플랫폼 스레드
    virtual=true, keep-alive=false → 앱이 스스로 끝남(종료 코드 0), tick 1번 — 가상 스레드
    virtual=true, keep-alive=true → 계속 실행 중, tick 여러 번 — 가상 스레드
```

- **스위치 하나로 요청 스레드가 바뀌어요.** `spring.threads.virtual.enabled=true`면 톰캣의 `http-nio-…-exec-1` 대신 `VirtualThread[…tomcat-handler-0]`이 요청을 받아요.
- **데몬이라 앱이 끝나 버려요.** 웹 서버 없이 `@Scheduled`만 있는 앱은 가상 스레드를 켜는 순간 첫 `tick`만 찍고 **종료 코드 0**으로 끝났어요. 오류도 없어서 "배치가 조용히 안 돈다"로 나타나요. `spring.main.keep-alive=true`를 켜면 계속 돌아요.

### 🔬 내부 동작

#### 가상 스레드가 막힐 때

가상 스레드가 `Thread.sleep`, 소켓 읽기, `LockSupport.park`(락·큐 대기) 같은 지점에 오면, JDK는 그 가상 스레드의 스택 프레임을 **힙의 객체로 떼어 내고**(continuation의 yield) 캐리어 스레드를 `ForkJoinPool` 스케줄러에 돌려줘요. 기다리던 일이 끝나면(타이머 만료, 소켓에 데이터 도착) 스케줄러가 아무 캐리어에서 스택을 다시 붙여 이어 실행해요(14-16). 소켓 입출력은 내부적으로 논블로킹 모드와 poller(epoll 등)로 바꿔 기다리므로, 코드는 블로킹처럼 쓰는데 OS 스레드는 막히지 않아요. 26-02의 톰캣 NIO가 커넥터 수준에서 하던 일을 JDK가 **모든 블로킹 호출**에서 해 주는 셈이에요.

#### 모니터를 다시 만든 JEP 491

JDK 21까지 HotSpot의 모니터(`synchronized`)는 "어느 **OS 스레드**가 이 락을 가졌나"로 소유자를 기록했어요. 가상 스레드가 캐리어에서 떨어지면 소유자 기록이 엉뚱한 스레드를 가리키게 되니, 아예 떨어지지 못하게(고정) 했던 거예요. JEP 491은 소유자를 **가상 스레드**로 기록하게 바꿔, `synchronized` 안에서 막히거나 `Object.wait()`로 기다려도 캐리어를 내놓을 수 있게 했어요. 그래서 JDK 24부터 고정의 대표 원인이 사라졌고(실측 ②), JDK 21의 `jdk.tracePinnedThreads` 시스템 속성은 제거되어(설정해도 효과 없음) 남은 고정은 JFR의 `jdk.VirtualThreadPinned` 이벤트가 이유와 함께 알려 줘요.

#### AOT 캐시의 내용물

AOT 캐시는 CDS 아카이브의 확장이에요. 클래스의 파싱된 메타데이터, 검증 결과, 링킹 상태(상수 풀 해석 일부), `invokedynamic` 연결 일부, 그리고 JDK 25부터 메서드 실행 프로파일이 들어가요. JVM은 시작할 때 이 파일을 메모리에 매핑해 클래스를 "이미 로딩된" 상태로 꺼내요. 그래서 클래스 경로·JVM이 훈련 때와 다르면 저장된 상태를 믿을 수 없어 쓰지 않아요. 폴더를 막는 이유도 같아요. jar는 타임스탬프·크기로 바뀌었는지 확인할 수 있지만, 폴더 안의 수많은 파일은 그렇게 검증하기 어려워요(실측 ③의 오류).

#### Spring AOT가 만드는 코드

Spring AOT는 빌드 시점에 애플리케이션 컨텍스트를 **실행하지 않고 분석**해서(빈 정의 등록 단계까지만), 그 결과를 자바 소스로 만들어요. 예를 들어 `OrderService` 빈 정의는 "이 클래스의 이 생성자를 이 인자로 부른다"는 코드가 되어, 실행할 때 리플렉션으로 생성자를 찾지 않아도 돼요. 스캔 결과·조건 평가 결과도 코드로 굳어지므로, 빌드 뒤에 클래스 경로나 프로필을 바꾸면 반영되지 않아요. 네이티브 이미지에서는 필수이고, JVM에서도 `-Dspring.aot.enabled=true`로 쓸 수 있어요. 26-03의 미니 컨테이너로 치면 `Container.run`이 실행 중에 하던 "스캔 → 조건 → 생성자 찾기"를 빌드할 때 한 번 해서 `new DefaultOrderService(repo, notifier, price)` 같은 코드로 바꿔 두는 거예요.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| JDK 21 (2023) | 가상 스레드 정식(JEP 444), Spring Boot 3.2 `spring.threads.virtual.enabled` |
| Spring Boot 3.0 (2022) | Spring AOT, GraalVM 네이티브 이미지 공식 지원 |
| Spring Framework 6.1 · Boot 3.2 (2023) | CRaC 지원(`spring.context.checkpoint=onRefresh`) |
| Spring Boot 3.3 (2024) | CDS 지원(`spring.context.exit=onRefresh` 훈련) |
| JDK 24 (2025-03) | AOT 캐시(JEP 483), `synchronized` 고정 해결(JEP 491) |
| JDK 25 (2025-09) | 한 번에 AOT 캐시 만들기(JEP 514), 메서드 프로파일 캐시(JEP 515), `ScopedValue` 정식(JEP 506) |
| 2025-09 | Oracle, GraalVM을 Java SE 일정에서 분리 발표 |
| JDK 26 (2026-03) | 모든 GC에서 AOT 객체 캐시(JEP 516) |
| 2026 | Spring Boot 4.1 문서가 Java 25+ AOT 캐시 안내, JEP 544(AOT 코드 컴파일)는 JDK 28(2027-03 예정)에 들어가기로 확정. 이 노트의 앱을 28 조기 접근 빌드로 돌리면 첫 응답 645ms([[27-15_진행_중인_프로젝트와_자바의_미래\|27-15]] ⑦) |

### 🔁 다른 언어로 치면

- **Go**: 고루틴이 처음부터 가상 스레드 같은 모델이에요. 블로킹 코드를 그대로 쓰고 런타임이 OS 스레드에 다중화해요. 자바의 가상 스레드는 이 모델을 기존 `Thread` API 그대로 가져왔어요.
- **C#/.NET**: `async`/`await`로 기다림을 표시하는 방식이라 "함수 색깔"(동기·비동기)이 갈려요. 시작 시간은 Native AOT(.NET 7+)가 GraalVM 네이티브 이미지와 비슷한 자리예요.
- **Kotlin**: 코루틴(`suspend`)이 가상 스레드보다 먼저 같은 문제를 풀었어요. Spring은 Kotlin 코루틴도 지원해서, Kotlin 팀은 코루틴, 자바 팀은 가상 스레드를 쓰는 경우가 많아요(26-06).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "가상 스레드를 켜면 CPU 작업도 빨라진다"
> **사실**: 캐리어 스레드는 CPU 수만큼이에요. 계산이 대부분이면 플랫폼 스레드 풀과 다르지 않고, 오히려 계산이 길게 이어지는 가상 스레드는 다른 가상 스레드의 차례를 늦춰요. 이득은 **기다림**이 많을 때만이에요(①).

> [!bug] 🙅 흔한 오해: "가상 스레드도 풀로 만들어 재사용해야 효율적이다"
> **사실**: 가상 스레드는 만드는 비용이 작아서 **작업마다 새로** 만드는 게 원칙이에요(퀴즈 2). 풀에 넣으면 `ThreadLocal`이 앞 작업의 값을 들고 다니는 26-02의 문제도 되살아나요. 동시 처리 수를 제한하고 싶으면 풀 대신 `Semaphore`를 써요.

> [!bug] 🙅 흔한 오해: "AOT 캐시 옵션만 붙이면 운영에서 자동으로 빨라진다"
> **사실**: 훈련 때와 같은 JVM, jar로 된 같은 순서의 클래스 경로가 필요하고(실측: 폴더면 생성 실패), 조건이 어긋나면 경고만 남기고 캐시 없이 시작해요. 컨테이너 이미지 빌드 단계에서 훈련 실행을 하고, 로그로 캐시 적용을 확인하는 절차가 필요해요.

### 🏭 20년차 실무 노트

- **가상 스레드 전환 체크리스트.** ① JDK 24+(가능하면 25 LTS)로 올리기, ② 커넥션 풀·외부 API 호출 경로마다 동시 처리 제한과 타임아웃, ③ 요청마다 큰 객체를 담는 `ThreadLocal` 찾기, ④ JFR로 `jdk.VirtualThreadPinned` 확인, ⑤ 부하 테스트로 "평소"가 아니라 **몰리는 날**을 재현해 보기.
- **AOT 캐시는 이미지 빌드에 넣어요.** Dockerfile의 빌드 단계에서 `-XX:AOTCacheOutput`으로 훈련 실행을 하고, 같은 베이스 이미지(같은 JDK)에서 캐시와 jar를 함께 복사해요. JDK 패치 버전이 바뀌면 캐시도 다시 만들어요(20-10).
- **네이티브 이미지는 "테스트도 네이티브로".** JVM에서 통과한 테스트가 네이티브에서 리플렉션 힌트 누락으로 깨지는 일이 흔해요. CI에 네이티브 테스트 단계를 두고, 라이브러리의 네이티브 지원 여부를 도입 전에 확인해요.

> [!danger] 🔥 실무 사고 — 가상 스레드를 켰더니 처리량이 반토막 났어요
> **증상**: JDK 21에서 Spring Boot 3.2의 가상 스레드를 켠 뒤 부하 테스트를 했더니, 평균 응답 시간이 두 배로 늘고 처리량이 절반 가까이 떨어졌어요. CPU 사용률은 낮았어요.
> **원인**: 오래된 HTTP 클라이언트 라이브러리와 커넥션 풀이 내부에서 `synchronized` 블록 안에서 소켓 I/O를 기다리고 있었어요. JDK 21에서는 이게 캐리어 고정을 일으켜, 캐리어(CPU 수만큼)가 모두 붙잡히자 나머지 수천 개 가상 스레드가 줄을 섰어요(②의 2.5초와 같은 구조). JFR의 `jdk.VirtualThreadPinned` 이벤트가 그 라이브러리의 스택을 가리켰어요.
> **해결**: 당장은 가상 스레드를 끄고 플랫폼 스레드로 되돌렸고, 라이브러리를 `ReentrantLock`을 쓰는 최신 버전으로 올린 뒤 JDK를 25로 올려 다시 켰어요. JDK 24부터는 같은 코드에서 고정이 사라져(JEP 491) 처리량이 기대대로 나왔어요.
> **교훈**: 가상 스레드는 **JDK 버전과 의존 라이브러리**에 따라 결과가 달라요. 켜기 전에 JFR로 고정을 확인하고, 가능하면 JDK 24 이상에서 쓰세요.

### 🎤 면접 포인트

> [!question]- Q. Spring Boot에서 가상 스레드를 쓰면 무엇이 좋아지고, 무엇을 주의해야 하나요? 시작 시간을 줄이는 방법도 비교해 주세요.
> **답변 뼈대**: 가상 스레드를 켜면 요청마다 가상 스레드가 배정되어, DB나 외부 API를 기다리는 동안 OS 스레드를 놓아주기 때문에 기다림이 많은 서비스에서 스레드 풀 크기에 묶이지 않고 동시 처리량이 크게 늘어납니다. 다만 커넥션 풀이나 외부 API 한도 같은 아래쪽 자원은 그대로라서, 풀 크기가 하던 동시 처리 제한을 세마포어 같은 명시적 장치로 옮겨야 합니다. JDK 21에서는 `synchronized` 안에서 막히면 캐리어 스레드가 고정되는 문제가 있었는데 JDK 24의 JEP 491로 해결됐고, 가상 스레드는 항상 데몬이라 `spring.main.keep-alive`를 함께 켭니다. 시작 시간은 JDK 24·25의 AOT 캐시로 훈련 실행에서 로딩·링킹된 클래스를 저장해 줄일 수 있고, jar 클래스 경로와 같은 JVM이 필요합니다. 더 극적으로는 GraalVM 네이티브 이미지로 빌드 시점에 실행 파일을 만들 수 있지만 빌드가 길고 리플렉션 같은 동적 기능에 제약이 있어 Spring AOT가 코드와 힌트를 생성합니다. CRaC는 예열된 프로세스를 저장했다가 복원하는 방식으로, Linux와 지원 JDK가 필요하고 열린 자원을 다시 연결해야 합니다.
> **꼬리 질문** → "가상 스레드를 풀로 재사용하면 안 되나요?" → 가상 스레드는 생성 비용이 작아 작업마다 새로 만드는 것이 원칙입니다. 풀로 재사용하면 ThreadLocal 값이 다음 작업으로 새는 문제가 다시 생기고, 동시성 제한이 목적이라면 세마포어가 더 정확한 도구입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, Spring Boot 4.2.1, CPU 4개): `real/StartLab.java`(⑤ 시작 방식 9가지, ⑥ 가상 스레드 스위치와 keep-alive; 두 번 실행해 순서와 크기가 같았고 표는 두 번째 결과), `real/build-native.sh`(Liberica NIK 25.0.5.1, 86,227개 메서드, 실행 파일 83MB), CRaC는 Azul Zulu 25.0.5.1.1의 `warp` 엔진
- 실행 확인(JDK 25.0.4.1, JDK 21 비교): `ModernJvmLab.java`(① 풀 200 281\~324ms·OS 스레드 206개, 가상 스레드 76\~83ms·10개, 풀 1000 201\~267ms·1010개, `Semaphore(20)` 둘 다 1007\~1053ms; ② JDK 21 `synchronized` 2521\~2537ms vs JDK 25 64\~67ms, `ReentrantLock` 53\~56ms; ③ AOT 캐시 컨테이너 기본 558\~672ms → 364\~404ms, 프로세스 633\~777ms → 431\~479ms, 훈련 1950\~2254ms·17MB, 폴더 클래스 경로 오류; ④ CRaC 옵션 없음·`native-image` 없음; 네 번 실행), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- JEP 444(가상 스레드), 491(고정 없는 `synchronized`), 483·514·515(AOT 캐시), 506(Scoped Values), 516(JDK 26) — openjdk.org/jeps
- 2026-10-30 확인: [Spring Boot — 가상 스레드와 keep-alive](https://docs.spring.io/spring-boot/reference/features/spring-application.html), [Spring Boot AOT 캐시](https://docs.spring.io/spring-boot/reference/packaging/aot-cache.html), [Spring Framework AOT 캐시](https://docs.spring.io/spring-framework/reference/integration/aot-cache.html), [Spring Framework CRaC(체크포인트·복원)](https://docs.spring.io/spring-framework/reference/7.0/integration/checkpoint-restore.html), [OpenJDK CRaC 프로젝트](https://openjdk.org/projects/crac/), [Azul CRaC 지원 표](https://docs.azul.com/crac/azul-zulu-zing-crac-compared), [Liberica CRaC](https://bell-sw.com/libericajdk-with-crac/), [GraalVM 릴리스 달력](https://www.graalvm.org/release-calendar/), [Oracle: GraalVM을 Java 일정에서 분리](https://blogs.oracle.com/java/post/detaching-graalvm-from-the-java-ecosystem-train), [JDK 26 출시(JEP 516)](https://infoq.com/news/2026/03/java26-released)
