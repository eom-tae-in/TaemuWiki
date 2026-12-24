---
id: "19-08"
title: Java Agent와 Instrumentation
part: "[[19-00_리플렉션과_메타프로그래밍_지도]]"
level: 4
since: "5"
checked_jdk: 25
status: review
prereq: ["[[19-07_바이트코드_조작]]", "[[15-08_클래스_로딩_과정]]", "[[18-02_jcmd_하나로_끝내기]]"]
aliases: [자바 에이전트, Java agent, javaagent, -javaagent, java.lang.instrument, Instrumentation, ClassFileTransformer, premain, agentmain, Premain-Class, Agent-Class, Launcher-Agent-Class, Can-Retransform-Classes, retransformClasses, redefineClasses, Attach API, VirtualMachine.attach, loadAgent, 동적 에이전트 로딩, EnableDynamicAgentLoading, JEP 451, jdk.instrument.traceUsage, allowAttachSelf, getObjectSize, APM, 계측, instrumentation, JVMTI]
tags: [java/reflection, java/jvm, java/bytecode, level/4, interview]
---

# 19-08. Java Agent와 Instrumentation — 올라가는 모든 클래스에 끼어들기

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(19-07) ClassFile API로 `Shop.class`를 고쳐 **새 로더로** 올렸어요. 그런데 실제 앱의 클래스는 앱이 알아서 올려요. 우리가 로더를 바꿔 끼울 수 없어요.
> **이 노트**에서는 JVM이 클래스를 올리기 **직전**에 바이트를 넘겨받아 고치는 공식 통로, **자바 에이전트**를 만들어요. 매니페스트 네 줄짜리 8 KB JAR을 `-javaagent`로 붙이자 소스 한 줄 안 고친 `app.Shop`의 모든 메서드에 시간 재기가 들어갔어요. 이미 돌고 있는 JVM에도 **나중에 붙여** 이미 올라온 클래스를 다시 변환했는데, 메서드를 하나 **추가**하려 하자 `attempted to add a method`로 거부됐어요. 그리고 JDK 21부터 이렇게 나중에 붙이면 경고 네 줄이 찍혔고, `-XX:-EnableDynamicAgentLoading`이면 아예 실패했어요. APM·커버리지·인라인 목이 이 위에서 돌아요.
> **다음**은 클래스를 "고치는" 대신 "찾아서 끼우는" 플러그인 구조, ServiceLoader예요: [[19-09_ServiceLoader와_SPI|19-09 ServiceLoader와 SPI]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4

## 1. 한 문장으로, 그리고 비유

> **자바 에이전트는 JVM에 함께 실린 특별한 JAR이에요. `premain`(시작할 때) 또는 `agentmain`(나중에 붙을 때)에서 `Instrumentation` 객체를 받아, 클래스 변환기(`ClassFileTransformer`)를 등록하면 그 뒤로 올라오는 **모든 클래스의 바이트**가 변환기를 거쳐요. 이미 올라온 클래스도 메서드 몸통은 다시 변환할 수 있어요. APM(성능 관찰 도구)이 코드 수정 없이 모든 요청 시간을 재는 원리이고, JDK 21부터는 실행 중에 몰래 붙는 걸 경고해요.**

> [!tip] 🏭 자바 공장 비유 — 설계도 접수대 옆의 검사원
> 공장(JVM)은 설계도(`.class`)가 접수되면 기계(클래스)를 만들어요. 에이전트는 **접수대 바로 옆에 앉은 검사원**이에요.
> - 공장을 열 때부터 앉아 있으면(`-javaagent`, `premain`) 이후 접수되는 **모든 설계도**를 먼저 받아 볼 수 있어요. 고쳐서 돌려주거나, 손대지 않고 넘기거나(`null`).
> - 공장이 돌아가는 중에 들어올 수도 있어요(`agentmain`). 이미 만들어진 기계도 "작업 순서"(메서드 몸통)는 다시 고칠 수 있어요.
> - 검사원은 공장의 모든 기계 목록, 기계 하나의 무게(`getObjectSize`)도 볼 수 있어요.
>
> **비유가 깨지는 지점**: 이미 만든 기계에 **부품 칸을 늘리는**(필드·메서드 추가) 개조는 안 돼요. 실측에서 메서드 하나를 추가하려 하자 거부됐어요. 그리고 진짜 공장이라면 낯선 사람이 운영 중에 접수대에 앉으면 경보가 울려야겠죠. JDK 21부터 그 경보가 생겼어요(5절).

## 2. 에이전트 JAR의 모양

에이전트는 평범한 JAR이에요. 다른 점은 **매니페스트** 몇 줄과, 정해진 이름의 메서드예요.

```text
Premain-Class: agent.TimingAgent          ← -javaagent로 시작할 때 부를 클래스 (premain)
Agent-Class: agent.TimingAgent            ← 실행 중에 붙을 때 부를 클래스 (agentmain)
Can-Retransform-Classes: true             ← 이미 올라온 클래스를 다시 변환해도 됨
Can-Redefine-Classes: true                ← 클래스 바이트를 통째로 바꿔도 됨
```

```java
public final class TimingAgent {
    public static void premain(String args, Instrumentation inst) {          // main보다 먼저
        inst.addTransformer(new Timer(args), false);
    }
    public static void agentmain(String args, Instrumentation inst) throws Exception {   // 나중에 붙을 때
        inst.addTransformer(new Timer(args), true);                            // true = 재변환에도 참여
        inst.retransformClasses(alreadyLoaded);
    }
}

final class Timer implements ClassFileTransformer {
    @Override public byte[] transform(Module module, ClassLoader loader, String name,
                                      Class<?> redefining, ProtectionDomain pd, byte[] bytes) {
        if (!"app/Shop".equals(name)) return null;     // null = 손대지 않음
        return addTiming(bytes);                         // 19-07의 ClassFile API 변환 그대로
    }
}
```

변환기가 받는 것은 **클래스 이름(내부 표기 `app/Shop`)과 바이트 배열**이에요. 아직 `Class` 객체가 없어요(처음 로드라면 `redefining`이 `null`). 그래서 변환기 안에서는 리플렉션이 아니라 19-07의 바이트코드 도구로 일해요.

**핵심 정리** — 에이전트 = 매니페스트(`Premain-Class`·`Agent-Class`·`Can-Retransform-Classes`) + `premain`/`agentmain` + `ClassFileTransformer`. 변환기는 클래스 이름과 바이트를 받아 고친 바이트나 `null`을 돌려줘요.

## 3. 정적 에이전트 — `-javaagent`

```text
java -javaagent:out/timing-agent.jar=app.Shop -cp out app.App

[agent] premain(app.Shop) · 재변환 지원 true · 이미 올라온 클래스 893개
[agent] 변환 app/Shop (처음 로드) · 1151 → 1288바이트
   [timing] app.Shop.price 5.30 ms
   [timing] app.Shop.order 40.02 ms
[app] 1차 주문: 책 × 2 = 12000원
[agent] 변환기를 지나간 클래스 181개 · 변환기 안에서 쓴 시간 45.9 ms
```

- `premain`은 `main`보다 먼저, **같은 시스템 클래스 로더**에서 불려요. 그때 이미 893개 클래스가 올라와 있었어요(`java.base`의 기본 클래스들). 이것들은 변환기를 지나가지 않아요. 고치려면 재변환해야 해요(4절).
- `=app.Shop` 뒤의 문자열이 `premain`의 `args`예요. 하나의 문자열이라 여러 설정은 에이전트가 직접 쪼개요.
- `app.Shop`의 소스도, 빌드도, 실행 명령의 `-cp`도 그대로인데 메서드마다 시간이 찍혔어요. APM이 "에이전트 JAR 하나만 붙이면 끝"이라는 이유예요.
- **관찰자 효과**: `order`가 40 ms로 찍혔지만 진짜 일은 `price`의 5 ms뿐이에요. 첫 호출 안에서 `Timing` 클래스 로딩, 첫 `printf`의 `Formatter` 준비, 문자열 연결 부트스트랩이 일어났고 그게 다 `order`의 시간에 들어갔어요. 두 번째 실행(5절)에선 15~16 ms였어요. 계측 코드는 측정 대상에 비용을 더해요.

시작 비용도 쟀어요(작은 앱, 2코어, 세 번).

| 실행 | 걸린 시간(벽시계) | 변환기를 지나간 클래스 |
|---|---|---|
| 에이전트 없음 | 94~117 ms | — |
| 에이전트, 변환 대상 없음 | 216~248 ms | 29개 |
| 에이전트, `Shop` 변환 | 230\~259 ms | 181개(변환기 안 44\~60 ms) |

에이전트를 **붙이기만** 해도 이 작은 앱에선 약 0.1초가 늘었어요(`java.instrument` 모듈, JAR 처리, 에이전트 초기화). `Shop`을 변환하자 ClassFile API가 처음 쓰이면서 그 API의 클래스 150여 개가 올라왔고, **그 클래스들도 변환기를 지나갔어요**(29 → 181개). 변환기는 자기가 일하느라 올리는 클래스까지 받아요. 그래서 변환기 첫머리에서 이름으로 빨리 거르는 게 중요해요.

**핵심 정리** — `-javaagent:jar=인자`면 `main` 전에 `premain`이 불리고, 그 뒤 올라오는 모든 클래스가 변환기를 지나요(실측: 소스 수정 없이 `Shop` 계측). 붙이기만 해도 시작이 느려지고(실측 약 +0.1초), 계측 코드 자체가 측정값을 흔들어요(첫 호출 40 ms).

## 4. 재변환 — 이미 올라온 클래스 고치기

`premain`보다 먼저 올라온 클래스, 또는 실행 중에 붙은 에이전트가 만나는 "이미 올라온" 클래스는 `retransformClasses`로 다시 변환해요.

```text
[agent] 이미 올라온 app.Shop 수정 가능? true
[agent] 변환 app/Shop (재변환) · 1151 → 1288바이트
[agent] retransformClasses(Shop) 완료
[agent] 변환 app/Shop (재변환) · 1151 → 1288바이트
[agent] 메서드 추가 재변환 → UnsupportedOperationException: class redefinition failed: attempted to add a method
   [timing] app.Shop.price 5.11 ms
   [timing] app.Shop.order 16.11 ms
[app] 2차 주문: 펜 × 3 = 18000원
```

- 재변환할 때 변환기는 **원본 바이트(1151)를** 다시 받았어요. 앞에서 고친 1288바이트가 아니에요. 재변환은 늘 "원래 클래스 파일"에서 다시 시작해서, 재변환에 참여하는 변환기들을 **순서대로 다시** 거쳐요. 그래서 두 번째 재변환(메서드 추가 시도) 때도 `Timer`가 먼저 다시 돌았어요(로그 두 줄).
- **메서드 몸통은 바꿀 수 있지만, 모양은 못 바꿔요.** 필드·메서드 추가·삭제, 이름·시그니처·수식어 변경, 상속 관계 변경은 거부돼요(실측 `attempted to add a method`). 이미 있는 객체의 메모리 배치와 다른 클래스의 링크가 그 모양을 믿고 있으니까요. IDE의 "HotSwap"(18-07)이 메서드 몸통만 바꿀 수 있는 것도 같은 제약이에요.
- 거부되면 클래스는 **그 전 상태 그대로**예요. 2차 주문에도 시간이 찍혔어요(첫 재변환은 성공했으니까요).
- 이미 실행 중인 메서드 호출은 옛 코드로 끝까지 가고, **다음 호출부터** 새 코드가 쓰여요. JIT이 컴파일해 둔 코드는 버려지고(탈최적화, 17-04) 새로 데워요.

`redefineClasses`는 바이트를 통째로 주는 방식이고 제약은 같아요. 재변환이 "원본 + 변환기 사슬"이라 여러 에이전트가 함께 쓰기 좋아서 요즘은 대부분 재변환을 써요.

**핵심 정리** — `retransformClasses`는 원본 바이트에서 시작해 변환기 사슬을 다시 돌려요. 메서드 몸통만 바꿀 수 있고 필드·메서드 추가 같은 모양 변경은 거부돼요(실측). 새 코드는 다음 호출부터 쓰여요.

## 5. 동적 로딩과 JDK 21의 경고

실행 중인 JVM에 에이전트를 붙이는 건 **Attach API**(`jdk.attach` 모듈)예요. `jcmd`가 다른 JVM에 명령을 보내는 것(18-02)과 같은 통로예요.

```java
VirtualMachine vm = VirtualMachine.attach(String.valueOf(pid));   // 같은 사용자의 JVM만
vm.loadAgent("/…/timing-agent.jar", "app.Shop");                  // 대상 JVM 안에서 agentmain 실행
vm.detach();
```

```text
② 기본 설정
(loadAgent 성공)
WARNING: A Java agent has been loaded dynamically (/home/claude/java-all-in-one/_examples/19-08/out/timing-agent.jar)
WARNING: If a serviceability tool is in use, please run with -XX:+EnableDynamicAgentLoading to hide this warning
WARNING: If a serviceability tool is not in use, please run with -Djdk.instrument.traceUsage for more information
WARNING: Dynamic loading of agents will be disallowed by default in a future release
[agent] agentmain(app.Shop) · 재변환 지원 true

③ -XX:+EnableDynamicAgentLoading
(loadAgent 성공)                                      ← 경고 없음
[agent] agentmain(app.Shop) · …

③' -XX:-EnableDynamicAgentLoading
(loadAgent 실패) AgentLoadException: Failed to load agent library: Dynamic agent loading is not enabled. Use -XX:+EnableDynamicAgentLoading to launch target VM.

④ 자기 자신에게 붙기
IOException: Can not attach to current VM
```

**왜 경고하나 (JEP 451)** — 에이전트는 모든 클래스를 고칠 수 있고, `Instrumentation.redefineModule`로 모듈의 강한 캡슐화까지 열 수 있어요. 라이브러리가 몰래 자기 프로세스에 에이전트를 붙이면 `--add-opens` 없이도 무엇이든 할 수 있게 돼요. 자바가 9~17 동안 강한 캡슐화(19-02)를 쌓아 온 것이 **뒷문 하나로 무력화**되는 거예요. 그래서 JDK 21부터 "실행 중에 붙은 에이전트"를 경고하고, 앞으로는 기본 금지할 예정이에요. 시작할 때 명령줄로 붙인 에이전트(`-javaagent`)는 **운영자가 명시적으로 허락한 것**이라 경고가 없어요.

- 운영자가 진단 도구(프로파일러·`jcmd JVMTI.agent_load` 등)를 쓴다면 `-XX:+EnableDynamicAgentLoading`으로 "허락"을 밝혀 경고를 끄고, 금지하고 싶으면 `-XX:-EnableDynamicAgentLoading`(실측 `AgentLoadException`).
- 누가 붙였는지 모르겠다면 `-Djdk.instrument.traceUsage`를 주면 에이전트가 `Instrumentation` 메서드를 부를 때마다 스택과 함께 찍혀요.

  ```text
  java.lang.instrument.Instrumentation.retransformClasses has been called by agent.TimingAgent (file:/…/out/)
      at agent.TimingAgent.agentmain(TimingAgent.java:36)
  ```
- **자기 자신에게 붙기**는 JDK 9부터 기본 금지예요(`jdk.attach.allowAttachSelf=false`, 실측 `Can not attach to current VM`). 그래서 테스트 라이브러리는 **별도 프로세스를 띄워 자기 JVM에 붙게** 하는 우회를 써 왔고(ByteBuddy의 에이전트 설치기), 이것도 JDK 21부터 위 경고를 띄워요. Mockito 5가 JDK 21+에서 "Mockito is currently self-attaching to enable the inline-mock-maker…"라는 안내를 찍으며 `-javaagent`로 붙이라고 하는 이유예요.
- JVM TI(네이티브) 에이전트(`-agentlib`·`-agentpath`, 디버거의 `jdwp`도 이것, 18-07)도 실행 중에 붙이면 같은 규칙이에요.

**핵심 정리** — Attach API로 실행 중인 JVM에 에이전트를 붙일 수 있지만, JDK 21부터 경고가 나고(JEP 451, 실측 4줄) 앞으로 기본 금지예요. 필요한 운영 환경은 `-XX:+EnableDynamicAgentLoading`으로 명시하고, 라이브러리는 `-javaagent`로 붙이세요. 자기 자신에게 붙기는 9부터 기본 금지예요(실측).

## 6. `Instrumentation`이 주는 다른 능력

```text
getObjectSize: new Object() 16 · new int[10] 56 · "hello" 24 · Shop 16바이트(얕은 크기)
```

| 메서드 | 하는 일 |
|---|---|
| `getAllLoadedClasses()` | 지금 올라와 있는 모든 클래스(실측 `premain` 때 893개) |
| `getObjectSize(obj)` | 객체 하나의 **얕은** 크기 — `"hello"`가 24바이트인 건 안의 `byte[]`를 빼서예요(15-14) |
| `appendToSystemClassLoaderSearch(jar)` | 에이전트가 쓸 JAR을 시스템 로더 경로에 추가 |
| `appendToBootstrapClassLoaderSearch(jar)` | 부트스트랩 로더에 추가 — `java.base` 클래스를 계측할 때 그 안에서 부를 도우미를 둠 |
| `redefineModule(…)` | 모듈의 `reads`·`exports`·`opens`를 바꿈 — 강한 캡슐화를 여는 공식 통로(그래서 경고 대상) |
| `isModifiableClass(c)` | 기본형·배열·숨은 클래스 등은 `false` — 숨은 클래스는 변환기에도 안 와요 |
| `setNativeMethodPrefix(…)` | 네이티브 메서드를 감쌀 때 이름 앞에 붙일 접두사 |

`getObjectSize`는 에이전트만 받을 수 있어서, JOL 같은 객체 크기 측정 도구가 에이전트 모드를 따로 갖고 있어요.

**핵심 정리** — `Instrumentation`은 변환 말고도 모든 클래스 목록, 객체의 얕은 크기(실측 `Object` 16 · `int[10]` 56), 로더 경로 추가, 모듈 열기를 줘요. 강력한 만큼 운영자의 명시적 허락(`-javaagent`)이 기본이에요.

> [!example]- 🔮 예측해 보기: 운영 서버에 APM 에이전트(`-javaagent:apm.jar`)를 붙인 뒤로 배포 직후 첫 몇 분의 응답 시간이 눈에 띄게 늘었고, 메타스페이스 사용량도 수십 MB 늘었어요. 에이전트 문서는 "오버헤드 3% 이하"라고 하는데요. 무엇 때문일까요? (클릭해서 정답 확인)
> **정답**: "3%"는 **데워진 뒤 정상 상태**의 이야기예요. 시작 직후엔 ① 올라오는 **모든 클래스가 변환기를 지나며**(실측: 에이전트가 쓰는 클래스까지 29 → 181개) 대상 클래스를 바이트코드 변환해요. 이 변환은 개당 수백 µs 단위라 클래스가 수만 개인 앱이면 수 초가 돼요. ② 계측 코드가 들어간 메서드는 처음엔 인터프리터로 돌고, 계측 코드의 첫 사용 비용(클래스 로딩·초기화)이 측정 대상에 얹혀요(실측: 첫 `order` 40 ms vs 다음 15 ms). ③ 에이전트 자체의 클래스, 변환 도구(ByteBuddy 등), 계측으로 커진 클래스, 생성된 도우미 클래스가 메타스페이스를 차지해요. 대응은 에이전트의 계측 범위를 필요한 패키지로 좁히고(설정의 include/exclude), 워밍업 트래픽을 흘린 뒤 서비스에 넣고, 메타스페이스 한도를 에이전트 몫까지 잡는 거예요.
> **흔한 오해**: "에이전트는 코드를 안 바꾸니 앱엔 영향이 없다" — 앱의 바이트코드를 바꾸는 게 에이전트의 일이에요.
> **더 생각해 보기**: CDS·AOT 캐시(17-07)는 미리 처리한 클래스를 쓰는데, 에이전트가 클래스를 변환하면 그 캐시를 일부 못 쓸 수 있어요. 시작 시간 최적화와 에이전트는 서로 부딪혀요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 에이전트 = JAR + 매니페스트(`Premain-Class`·`Agent-Class`·`Can-Retransform-Classes`) + `premain`/`agentmain(String, Instrumentation)`
> 2. `ClassFileTransformer.transform(…, 이름, …, 바이트)` → 고친 바이트 또는 `null` · 이후 올라오는 **모든** 클래스(에이전트가 쓰는 것까지)가 지나감
> 3. `-javaagent:jar=인자` → `main` 전에 `premain` · 붙이기만 해도 시작 +0.1초(실측) · 계측 코드가 측정을 흔듦(첫 호출 40 ms)
> 4. `retransformClasses`: 원본 바이트에서 변환기 사슬을 다시 · 몸통만 변경, 필드·메서드 추가는 `attempted to add a method`(실측) · 다음 호출부터
> 5. Attach API(`VirtualMachine.attach(pid).loadAgent`) · 같은 사용자만 · 자기 자신에게는 9부터 금지(실측)
> 6. JDK 21(JEP 451): 동적 로딩 경고 4줄 · `+EnableDynamicAgentLoading`으로 허락, `-`로 금지(실측 `AgentLoadException`) · `-Djdk.instrument.traceUsage` · 미래엔 기본 금지 → 라이브러리(Mockito 등)는 `-javaagent`로
> 7. 그 밖: `getAllLoadedClasses`·`getObjectSize`(얕은 크기)·`appendTo…Search`·`redefineModule`(캡슐화를 여는 통로)

## 8. ✅ 스스로 설명해 보기

- [ ] 에이전트 JAR의 매니페스트와 `premain`/`agentmain`의 차이를 설명할 수 있다
- [ ] 변환기가 받는 것과 돌려주는 것, 그리고 `null`의 의미를 말할 수 있다
- [ ] 재변환으로 할 수 있는 것과 없는 것을 말할 수 있다
- [ ] JDK 21의 동적 에이전트 로딩 경고가 왜 생겼는지, 운영에서 어떻게 다뤄야 하는지 설명할 수 있다
- [ ] APM 에이전트를 붙였을 때 시작 시간·메타스페이스가 늘어나는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `-javaagent`로 붙인 에이전트도 JDK 21부터 경고가 출력된다
> B. 변환기가 `null`을 돌려주면 그 클래스는 원래 바이트 그대로 정의된다
> C. `retransformClasses`로 이미 올라온 클래스에 새 메서드를 추가할 수 있다
> D. `premain`이 불리기 전에 이미 올라와 있던 클래스는 등록한 변환기를 거치지 않는다
> E. `-XX:-EnableDynamicAgentLoading`으로 띄운 JVM에는 Attach API로 에이전트를 붙일 수 없다
> **정답**: B, D, E
> **해설**: 경고는 **실행 중에 붙은** 에이전트에만 나요. 명령줄의 `-javaagent`는 운영자가 허락한 것이라 경고가 없어요(A, 실측 ① 경고 없음). 재변환은 메서드 몸통만 바꿀 수 있고 메서드 추가는 `UnsupportedOperationException: … attempted to add a method`예요(C, 실측).

> [!example]- 🧩 퀴즈 2: 아래 클래스를 `Premain-Class: Quiz`인 JAR로 만들어 `java -javaagent:quiz.jar=hi -cp out Quiz`로 실행했어요. 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.instrument.*;
> import java.security.ProtectionDomain;
> import java.util.*;
>
> public class Quiz {
>     static final List<String> seen = Collections.synchronizedList(new ArrayList<>());
>
>     public static void premain(String args, Instrumentation inst) {
>         System.out.println("premain " + args + " " + (inst.getAllLoadedClasses().length > 0));
>         inst.addTransformer(new ClassFileTransformer() {
>             @Override
>             public byte[] transform(Module m, ClassLoader l, String name, Class<?> c, ProtectionDomain pd, byte[] b) {
>                 if (name != null && name.startsWith("Quiz")) seen.add(name);
>                 return null;
>             }
>         });
>     }
>
>     static class Late { static String hi() { return "late"; } }
>
>     public static void main(String[] args) {
>         System.out.println("main " + seen);
>         System.out.println(Late.hi() + " " + seen);
>     }
> }
> ```
> **정답**:
> ```text
> premain hi true
> main []
> late [Quiz$Late]
> ```
> **해설**: `premain`을 부르려면 `Quiz` 클래스가 먼저 올라와야 하니 `Quiz`는 변환기를 거치지 못해요. 변환기 객체(`Quiz$1`)도 `addTransformer`에 넘기기 **전에** 만들어지니 마찬가지예요. 에이전트 JAR은 시스템 클래스 로더 경로에 붙어서 `main`의 `Quiz`도 **같은 클래스**예요. 그래서 `seen`을 공유하고, 이 시점까지 `Quiz`로 시작하는 새 클래스가 없어 `main []`이에요. `Late.hi()`를 부르는 순간 `Quiz$Late`가 처음 올라오며 변환기를 지나요. 문자열 연결은 왼쪽부터라 `seen`을 읽을 땐 이미 들어 있어요. 람다나 문자열 연결이 만드는 숨은 클래스는 변환기에 오지 않아서 다른 이름도 없어요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[19-09_ServiceLoader와_SPI|19-09 ServiceLoader와 SPI]] — 코드를 고치지 않고 구현을 "끼워 넣는" 표준 방법이에요. JDBC 드라이버가 `Class.forName` 없이 잡히는 이유예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(Attach 메커니즘, 변환기 사슬과 순서, 실제 APM 에이전트의 구조) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/19-08/` (`agent/TimingAgent.java`·`agent/Timing.java` — 에이전트, `app/App.java`·`app/Shop.java` — 대상 앱, `AgentLab.java` — JAR 만들기·정적·동적·경고·자기 붙기 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/19-08
> javac -d out agent/*.java app/*.java AgentLab.java && java -Dstdout.encoding=UTF-8 -cp out AgentLab
> # 퀴즈: 에이전트 JAR 만들기
> cd quiz && printf 'Premain-Class: Quiz\n' > manifest.txt && javac -d out Quiz.java && jar cfm quiz.jar manifest.txt -C out . && java -javaagent:quiz.jar=hi -cp out Quiz
> # 누가 Instrumentation을 쓰는지 추적 (대상 JVM에 주는 옵션)
> java -Djdk.instrument.traceUsage -cp out app.App wait
> ```
> **변형 과제**
> 1. `Timer`가 `app/` 패키지의 모든 클래스를 계측하게 바꾸고, 한 메서드가 1 ms 이상 걸릴 때만 찍게 해 보세요(실제 APM의 "느린 메서드" 기능).
> 2. 실행 중에 붙은 에이전트가 `inst.removeTransformer`와 `retransformClasses`를 다시 불러 **계측을 걷어 내게** 해 보세요. 계측이 사라지는지 2차·3차 주문으로 확인해요.
> 3. 실행 가능한 JAR의 매니페스트에 `Launcher-Agent-Class`를 넣어, `java -jar app.jar`만으로 `agentmain`이 `main` 전에 불리게 해 보세요(9+).

### 🔬 내부 동작

#### Attach 메커니즘 (리눅스)

`VirtualMachine.attach(pid)`는 ① 대상의 작업 디렉터리나 `/tmp`에 `.attach_pid<pid>` 파일을 만들고 ② 대상에 `SIGQUIT`을 보내요. 대상 JVM은 그 파일을 보고 "스레드 덤프 요청이 아니라 붙기 요청"임을 알아채 **Attach Listener** 스레드를 띄우고 ③ `/tmp/.java_pid<pid>` 유닉스 도메인 소켓을 열어 명령을 받아요(`load`, `properties`, `jcmd` 명령 등). 소켓은 **같은 사용자(uid)만** 접근할 수 있어요. 그래서 컨테이너에서 PID 네임스페이스나 `/tmp`가 다르면 붙지 못하고, 운영에서 붙기 자체를 막으려면 `-XX:+DisableAttachMechanism`을 줘요(그러면 `jcmd`도 못 써요, 18-02).

#### 변환기 사슬과 순서

변환기는 **등록 순서대로** 사슬을 이뤄 앞 변환기의 결과가 다음 변환기의 입력이 돼요. "재변환 가능"으로 등록한 것과 아닌 것이 나뉘는데, 처음 로드 때는 둘 다, 재변환 때는 재변환 가능한 것만 다시 돌아요. 이때 입력은 "재변환 불가능한 변환기까지 거친 바이트"(없으면 원본)예요(실측: 매번 1151바이트). 에이전트 둘(APM과 커버리지)이 같은 메서드를 계측하면 서로의 코드를 감싸게 되고, 순서에 따라 측정값이 달라져요. 변환기에서 예외가 나면 JVM은 **조용히 무시하고** 그 변환기의 결과를 버려요. 실습 변환기가 `catch`로 직접 찍는 이유예요.

#### 실제 APM 에이전트의 구조

OpenTelemetry 자바 에이전트, 네이버의 Pinpoint, Scouter, 상용 APM은 대략 같은 모양이에요. ① `premain`에서 자기 라이브러리를 **별도 클래스 로더**에 숨겨 올려 앱의 의존성과 충돌하지 않게 하고(다른 버전의 ByteBuddy·로깅 라이브러리) ② 서블릿·JDBC·HTTP 클라이언트·메시지 큐 같은 **알려진 진입점 클래스**만 골라 변환해요("이 메서드 앞뒤에 스팬 시작·끝") ③ 측정값을 모아 별도 스레드로 수집 서버에 보내요. 요청 사이를 잇는 추적 ID는 스레드 로컬이나 컨텍스트 전파로 넘기는데, 가상 스레드·비동기 코드에서 이 전파를 놓치지 않는 게 요즘 에이전트의 숙제예요(14-15).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `java.lang.instrument`, `-javaagent`, `premain`, `redefineClasses`, `getObjectSize` | JSR 163 |
| 6 | Attach API(`com.sun.tools.attach`), `agentmain`, `retransformClasses`, `setNativeMethodPrefix` | |
| 9 | 자기 자신에게 붙기 기본 금지(`jdk.attach.allowAttachSelf`), `Launcher-Agent-Class`, `redefineModule` | JEP 261 |
| 21 | 실행 중 에이전트 로딩 경고, `-XX:+/-EnableDynamicAgentLoading`, `-Djdk.instrument.traceUsage` | JEP 451 |
| 24 | ClassFile API 정식 — 에이전트가 외부 라이브러리 없이 변환 가능(이 노트 실습) | JEP 484 |
| (예정) | 실행 중 에이전트 로딩 기본 금지 | JEP 451 |

### 🔁 다른 언어로 치면

- **.NET**: 프로파일링 API(`CORECLR_ENABLE_PROFILING` 환경 변수 + 네이티브 프로파일러 DLL)가 JIT 직전에 IL을 고쳐요. 자바의 JVM TI 에이전트에 가까워요. 실행 중에 붙는 것(attach)도 제한적으로 지원해요.
- **Python**: `sys.settrace`·`sys.setprofile`이나 임포트 훅(`sys.meta_path`)으로 모듈이 올라올 때 끼어들어요. OpenTelemetry 파이썬 "자동 계측"은 라이브러리 함수를 실행 중에 바꿔치기(monkey patching)해요. 언어가 원래 열려 있어서 에이전트라는 별도 장치가 필요 없어요.
- **Node.js**: `--require`로 앱보다 먼저 모듈을 올려 `require`를 감싸는 방식이 `-javaagent`와 같은 자리예요.
- **Go**: 실행 중 코드 변경이 없어서 eBPF(커널 수준 추적)나 컴파일 시 계측으로 해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "에이전트로는 클래스에 무엇이든 추가할 수 있다"
> **사실**: 처음 로드 때는 자유롭지만, 이미 올라온 클래스의 재변환은 메서드 몸통만 바뀌어요. 메서드 추가는 `attempted to add a method`로 거부됐어요(실측).

> [!bug] 🙅 흔한 오해: "JDK 21부터 에이전트는 경고가 난다"
> **사실**: 경고는 **실행 중에 붙은** 에이전트만이에요. `-javaagent`로 시작할 때 붙이면 경고가 없어요(실측 ①).

> [!bug] 🙅 흔한 오해: "에이전트는 앱 코드를 안 건드리니 성능 영향이 없다"
> **사실**: 앱의 바이트코드를 바꾸는 게 에이전트의 일이에요. 붙이기만 해도 시작이 +0.1초, 계측된 첫 호출 40 ms(실측)처럼 시작·워밍업에 비용이 얹혀요.

### 🏭 20년차 실무 노트

- **에이전트는 명령줄에서 명시적으로 붙이세요.** 컨테이너 이미지의 `JAVA_TOOL_OPTIONS`나 `JDK_JAVA_OPTIONS`에 `-javaagent`를 넣는 게 표준이에요. 운영 중 붙이기(attach)는 장애 진단 때만, 그리고 그 JVM엔 `-XX:+EnableDynamicAgentLoading`을 명시해 두세요.
- **테스트의 Mockito·ByteBuddy 경고를 무시하지 마세요.** 미래 JDK에선 동적 로딩이 기본 금지돼 인라인 목이 아예 안 돌 수 있어요. Maven Surefire·Gradle 테스트 태스크의 `argLine`/`jvmArgs`에 `-javaagent:mockito-core.jar`를 넣는 게 Mockito 문서의 권장이에요(21-06).
- **에이전트가 여러 개면 순서가 결과를 바꿔요.** APM + 커버리지 + 보안 에이전트를 함께 쓰면 변환이 겹쳐요. 문제가 생기면 하나씩 빼 보는 게 가장 빠른 진단이에요.
- **변환기 안에서는 최소한만 하세요.** 변환기는 클래스 로딩 잠금을 잡은 채 불려요. 변환기에서 다른 클래스를 많이 올리거나(실측: 29 → 181개) 네트워크를 쓰면 시작이 느려지고, 최악엔 교착 상태가 나요.

> [!danger] 🔥 실무 사고 — 장애 진단용 도구를 붙였더니 서비스가 멈췄어요
> **증상**: 응답이 느려진 운영 서버에 원인을 보려고 프로파일러를 Attach 방식으로 붙였어요. 붙는 순간 수 초간 모든 요청이 멈췄고, 일부 요청은 타임아웃이 났어요. 로그엔 JDK 21의 동적 로딩 경고도 찍혔어요.
> **원인**: 붙은 에이전트가 수집을 위해 **이미 올라온 클래스 수천 개를 재변환**했어요. 재변환은 대상 클래스의 메서드를 바꾸고 관련 컴파일 코드를 버리는 작업이라 **세이프포인트에서 모든 스레드를 멈추고** 해요(17-06). 게다가 계측된 메서드가 다시 인터프리터로 돌며 데워지는 동안 지연이 이어졌어요(17-04).
> **해결**: 그 자리에서는 수집 범위를 좁혀 다시 붙였어요(특정 패키지만). 이후 표준 절차를 바꿨어요. ① 상시 프로파일링은 JFR(18-05)로 — 재변환 없이 이벤트를 모아요. ② 꼭 에이전트가 필요한 도구는 배포 때 `-javaagent`로 붙여 두고 기능을 켜고 끄는 방식으로. ③ Attach가 필요한 JVM엔 `-XX:+EnableDynamicAgentLoading`을 명시하고 운영 런북에 "붙이기 전 트래픽 빼기"를 넣었어요.
> **교훈**: "실행 중에 붙인다"는 공짜가 아니에요. 재변환은 세이프포인트 정지와 탈최적화를 부르고, 그 비용은 클래스 수에 비례해요.

### 🎤 면접 포인트

> [!question]- Q. APM 도구는 어떻게 코드 수정 없이 메서드 실행 시간을 잴 수 있나요?
> **답변 뼈대**: 자바 에이전트를 씁니다. `-javaagent:apm.jar`로 JVM을 시작하면 매니페스트의 `Premain-Class`의 `premain`이 `main`보다 먼저 불려 `Instrumentation` 객체를 받고, 여기에 `ClassFileTransformer`를 등록합니다. 그 뒤로 JVM이 클래스를 정의하기 직전마다 클래스 이름과 바이트코드가 변환기를 지나는데, 에이전트는 서블릿·JDBC 같은 진입점 클래스의 메서드 앞뒤에 시간 측정과 추적 ID 전파 코드를 바이트코드로 끼워 넣습니다(ByteBuddy·ASM, 이제는 ClassFile API). 이미 올라온 클래스는 `retransformClasses`로 다시 변환할 수 있지만 메서드 몸통만 바꿀 수 있고 필드·메서드 추가는 안 됩니다. 실행 중인 JVM에 Attach API로 나중에 붙일 수도 있는데, JDK 21부터는 강한 캡슐화를 우회하는 뒷문이 될 수 있어 경고가 나고(JEP 451) 앞으로 기본 금지될 예정이라, 명령줄로 붙이는 게 권장됩니다.
> **꼬리 질문** → "에이전트의 오버헤드는 어디서 오나요?" → 시작 시 모든 클래스가 변환기를 지나는 비용과 대상 클래스의 바이트코드 변환 비용, 계측 코드가 들어간 메서드의 워밍업, 측정값 수집·전송, 그리고 에이전트·생성 클래스의 메타스페이스입니다. 계측 범위를 좁히고 샘플링을 쓰는 것이 일반적인 대응입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `AgentLab.java`(에이전트 JAR 매니페스트, ① `-javaagent` 출력·변환 바이트 수·변환기 통과 클래스 수, ② 동적 로딩 경고 4줄·재변환 두 번(원본 1151바이트)·메서드 추가 거부 문구·`getObjectSize`, ③ `+EnableDynamicAgentLoading` 경고 없음, ③' `-EnableDynamicAgentLoading`의 `AgentLoadException` 문구, ④ `Can not attach to current VM`), `-Djdk.instrument.traceUsage`의 출력 형식, 시작 시간 비교 세 번(에이전트 없음·변환 없음·변환), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- `java.lang.instrument` 패키지 문서(JDK 25: 매니페스트 속성, `retransformClasses`의 제약, 변환기 사슬), `com.sun.tools.attach` API 문서, [JEP 451 — Prepare to Disallow the Dynamic Loading of Agents](https://openjdk.org/jeps/451), JEP 261(9의 `allowAttachSelf`)
- Mockito의 자기 붙기 안내 문구와 `-javaagent`로 경고가 사라지는 것은 21-06에서 실제로 실행해 확인(Mockito 5.25.0, JDK 25.0.5.1), 빌드 설정 권장은 Mockito 5 문서
