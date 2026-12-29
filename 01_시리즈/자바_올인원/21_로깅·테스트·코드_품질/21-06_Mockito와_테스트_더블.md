---
id: "21-06"
title: Mockito와 테스트 더블
part: "[[21-00_로깅·테스트·코드_품질_지도]]"
level: 3
since: "Mockito 1.0 (2008)"
checked_jdk: 25
status: review
prereq: ["[[21-04_JUnit_5·6]]", "[[19-05_동적_프록시]]", "[[19-08_Java_Agent와_Instrumentation]]"]
aliases: [테스트 더블, test double, 더미, dummy, 스텁, stub, 스파이, spy, 목, mock, 페이크, fake, Mockito, mock(), when, thenReturn, verify, doReturn, ArgumentCaptor, 인자 매처, argument matcher, any(), eq(), InvalidUseOfMatchersException, "@Mock", "@InjectMocks", MockitoExtension, strict stubs, UnnecessaryStubbingException, inline mock maker, ByteBuddy, mockStatic, 상태 검증, 행위 검증, 고전파, 런던파]
tags: [java/testing, level/3, interview]
---

# 21-06. Mockito와 테스트 더블 — 가짜를 넣는 법, 그리고 가짜를 믿지 않는 법

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(21-03~05) 테스트의 구조·도구·단언을 봤어요. 그런데 결제 대행사·DB·메일 서버를 부르는 코드는 어떻게 단위 테스트할까요? 진짜 대신 **가짜(테스트 더블)를** 넣어요.
> **이 노트**에서는 테스트 더블 다섯 가지를 손으로 만든 뒤, Mockito의 설계를 그대로 따라 **미니 Mockito**를 직접 만들어 보고, 진짜 Mockito 5.25.0에서도 같은 일이 일어나는지 확인했어요. `when(pg.charge(…))`의 인자는 사실 **버려지고**, 진짜 정보는 "방금 목에서 일어난 마지막 호출"에 있다는 게 핵심이었어요. `any()`는 매처를 스레드의 스택에 쌓고 `null`을 돌려줘서, 값과 매처를 섞어 쓰자 "인자 2개 중 매처 1개" 오류가 났어요. 스파이에 `when(spy.charge(…))`로 스텁을 걸자 그 순간 **진짜 결제가 한 번 일어났어요**. JDK 프록시로는 클래스를 목으로 만들 수 없었고(Mockito가 바이트코드를 만드는 이유), 알림 문구만 바꾼 리팩터링에 `verify`로 쓴 테스트는 **실패**하고 상태를 확인한 테스트는 통과했어요.
> **다음**은 가짜 대신 진짜와 붙여 보는 테스트예요: [[21-07_통합_테스트와_Testcontainers|21-07 통합 테스트와 Testcontainers]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **테스트 더블은 테스트에서 진짜 의존성(결제·DB·메일) 대신 넣는 대역이에요. 정해진 답만 주는 스텁, 받은 호출을 기록하는 스파이, 호출됐는지까지 확인하는 목, 진짜처럼 동작하는 가벼운 구현인 페이크가 있고, Mockito는 인터페이스나 클래스를 받아 이런 대역을 실행 중에 만들어 주는 라이브러리예요.**

> [!tip] 🏭 자바 공장 비유 — 시험 라인의 대역 장비
> 새 포장기를 시험하는데 진짜 컨베이어·저울·출고 시스템을 다 붙이면 비싸고 느려요. 그래서 **대역 장비**를 붙여요.
> - **더미**: 자리만 채우는 빈 상자. 포장기가 손대지 않아요.
> - **스텁**: 늘 "10 kg"이라고만 답하는 가짜 저울.
> - **스파이**: 진짜처럼 받되, 받은 상자를 장부에 적어 두는 가짜 출고대.
> - **목**: "상자가 정확히 한 번, 이 주소로 왔어야 한다"는 **기대를 품고** 와서, 끝나고 확인하는 감독관.
> - **페이크**: 진짜 창고 대신 작업대 위에 차린 작은 창고. 넣고 꺼내는 건 진짜처럼 돼요.
>
> **비유가 깨지는 지점**: 진짜 대역 장비는 공장 모양이 바뀌면 같이 고치면 되지만, 목은 **"어떻게 일했는지"**(어느 장비를 몇 번, 어떤 말로 불렀는지)를 기억해서, 결과는 같은데 일하는 방식만 바꿔도 시험이 실패해요(실측, 6절). 그리고 대역 장비가 진짜와 다르게 동작하면, 시험은 통과했는데 진짜 공장에선 고장 나요. 가짜를 너무 믿으면 안 되는 이유예요.

## 2. 테스트 더블 다섯 가지

용어는 제라드 메스자로스의 『xUnit Test Patterns』(2007) 분류가 표준이에요. "모든 가짜 = 목"이라고 부르는 경우가 많지만, 구분해 두면 **무엇을 확인하는 테스트인지**가 분명해져요.

| 종류 | 하는 일 | 확인하는 것 | 예 |
|---|---|---|---|
| **더미**(dummy) | 자리만 채움, 쓰이지 않음 | — | 생성자에 필요하지만 이 테스트 경로에선 안 쓰이는 로거 |
| **스텁**(stub) | 정해진 답을 돌려줌 | 대상의 **결과** | 늘 `"TX-1"`을 돌려주는 결제 대행 |
| **스파이**(spy) | 받은 호출을 기록(진짜를 감싸기도) | 나중에 기록을 봄 | 보낸 알림 목록을 쌓는 알림기 |
| **목**(mock) | 기대한 호출이 왔는지 **확인** | 대상의 **상호작용** | "`save("A-17", "PAID")`가 한 번 불렸어야" |
| **페이크**(fake) | 진짜처럼 동작하는 가벼운 구현 | 대상의 결과·상태 | `HashMap`으로 만든 메모리 저장소 |

```text
① 손으로 만든 더블: 스텁(결제 성공) + 페이크(메모리 DB) + 스파이(알림 기록)        (실측)
pay → TX-1, 저장 상태 PAID, 알림 [kim:A-17 결제 완료]
```

라이브러리 없이도 인터페이스만 있으면 더블은 손으로 만들 수 있어요. 테스트 더블이 가능한 전제는 대상이 의존성을 **주입받는** 것이에요(21-03의 `Clock`과 같은 이야기). `new PaymentGatewayImpl()`을 메서드 안에서 직접 만드는 코드엔 대역을 끼울 틈이 없어요.

**핵심 정리** — 더미(자리만)·스텁(답만)·스파이(기록)·목(호출 확인)·페이크(가벼운 진짜). 대상이 의존성을 주입받아야 끼울 수 있어요.

## 3. Mockito는 어떻게 동작하나 — 미니 Mockito로 뜯어보기

Mockito의 기본 문법은 이래요.

```java
PaymentGateway pg = mock(PaymentGateway.class);
when(pg.charge("A-17", 9_000)).thenReturn("TX-9");          // 스텁
String tx = new OrderService(pg, repo, notifier).pay("A-17", 9_000);
verify(repo).save("A-17", "PAID");                           // 목: 호출됐는지 확인
```

이상한 점이 있어요. `when(pg.charge("A-17", 9_000))`에서 `pg.charge(…)`는 **먼저 실행돼** 그 반환값(`null`)이 `when`에 넘어가요. `when`은 `null` 하나만 받는데 어떻게 "어느 목의 어느 메서드, 어떤 인자"인지 알까요? 같은 설계로 미니 Mockito를 만들어 확인했어요(JDK 동적 프록시, 19-05).

```java
static final ThreadLocal<Call> LAST = new ThreadLocal<>();      // 목의 모든 호출이 여기에 "마지막 호출"을 남김

static <T> Stubbing<T> when(T ignoredReturnValue) {              // 인자는 버린다!
    Call c = LAST.get();                                          // 방금 목에서 일어난 호출을 꺼내
    …                                                             // 그 호출(목·메서드·인자)에 답을 묶는다
}
```

```text
② 미니 Mockito                                                                         (실측)
스텁 전: charge=null, refund=false, fee=0, history=[]
when(pg.charge("A-17", 9000)).thenReturn("TX-9") 뒤: A-17/9000 → TX-9, A-17/1 → null
verify(repo).save("A-17", "PAID") → 통과
```

- **`when`의 비밀은 "마지막 호출"이에요.** 목은 모든 호출을 받을 때마다 "목·메서드·인자"를 스레드에 남겨요. `when`은 받은 값을 버리고 그 기록을 꺼내 답을 묶어요. Mockito도 똑같이 스레드별 "진행 중인 스텁" 상태를 써요. 진짜 Mockito에 목 호출이 아닌 **그냥 문자열**을 넘겨 보면 이 원리가 그대로 드러나요.

  ```text
  ⑦ 진짜 Mockito 5.25.0                                                             (실측)
  pg.charge("A-17", 1)을 부른 직후 when("그냥 문자열").thenReturn("엉뚱한 스텁")  → (통과!)
  그 뒤 A-17/1 → 엉뚱한 스텁
  목을 부른 적 없는 새 스레드에서 when("그냥 문자열")  → MissingMethodInvocationException
      when() requires an argument which has to be 'a method call on a mock'.
  ```

  직전에 목 호출이 있었다면 오류도 없이 **그 호출에 스텁이 걸려요.** `when`이 넘겨받은 값을 정말로 보지 않는다는 증거이자, 조용히 엉뚱한 곳을 스텁하는 함정이에요. "목이 아닌 걸 넣었다"는 오류는 기록이 하나도 없을 때만 나요.
- **`verify(mock)`은 목을 "확인 모드"로 바꿔 돌려줘요.** 그다음 호출(`.save("A-17", "PAID")`)은 실제 호출이 아니라 "이런 호출이 기록에 있나?"라는 질문이 돼요.
- **기본 응답.** 스텁을 걸지 않은 메서드는 `null`이 아니라 타입에 맞는 "빈 값"을 돌려줘요. `boolean`은 `false`, `int`는 `0`, `List`는 빈 목록. Mockito의 `RETURNS_DEFAULTS`도 같아요(실측: `charge=null, refund=false, fee=0, history=[], last=Optional.empty`). 기본형 메서드에서 `null`을 돌려주면 언박싱하다 `NullPointerException`이 나니까요(퀴즈 2). 미니 구현을 만들다 실제로 한 번 틀렸어요. 기본값을 삼항 연산자로 줄였더니 `0`(int)과 `0L`(long)이 숫자 승격으로 모두 `long`이 되어 `int` 메서드에서 `ClassCastException`이 났어요(03-05).

**핵심 정리** — `when(mock.m(…))`의 인자는 버려지고, 목이 스레드에 남긴 "마지막 호출"이 진짜 정보예요(실측 미니 구현). `verify`는 목을 확인 모드로 바꾸고, 스텁 없는 메서드는 타입별 빈 값을 돌려줘요(실측).

## 4. 인자 매처 — 왜 "전부 매처 아니면 전부 값"인가

인자가 무엇이든 맞추고 싶으면 `any()` 같은 **인자 매처**를 써요. 그런데 `any()`가 돌려주는 건 그냥 `null`이에요. 메서드 인자는 값이어야 하니까요. 그럼 "이 자리는 아무거나"라는 정보는 어디에 있을까요?

```java
static <T> T any() { MATCHERS.get().add(v -> true); return null; }   // 매처는 스레드의 스택에 쌓고, 가짜 값을 돌려준다
```

```text
③ 인자 매처                                                                            (실측)
when(pg.charge(any(), anyLong()))       → 통과, 이제 B-1/5 → TX-ANY
when(pg.charge("C-1", anyLong()))      → 인자 매처 오용: 인자 2개 중 매처 1개 — 모두 매처로 쓰거나 모두 값으로
when(pg.charge(eq("C-1"), anyLong()))  → 통과, 이제 C-1/7 → TX-C
verify(noti).send("lee", any())        → 인자 매처 오용: 인자 2개 중 매처 1개
```

매처는 **호출 순서대로 스택에 쌓여요.** 목이 호출을 받으면 스택에 쌓인 매처 수를 인자 수와 맞춰 봐요. `pg.charge("C-1", anyLong())`에서 스택엔 매처가 하나(`anyLong`)뿐이라, 그게 첫 인자 것인지 둘째 것인지 알 방법이 없어요. 그래서 Mockito도 `InvalidUseOfMatchersException`("Invalid use of argument matchers! 2 matchers expected, 1 recorded")을 던지고(실측), 값은 `eq("C-1")`로 감싸 **모두 매처로** 쓰라고 해요. 같은 이유로 매처를 목 호출 **밖에서** 부르면(변수에 `any()`를 담아 두기 등) 스택에 남아 다음 호출을 엉뚱하게 망쳐요("misplaced argument matcher").

참고로 Mockito 2부터 `any()`는 `null`도 맞추지만, `any(String.class)`는 `null`을 맞추지 않아요. `send("kim", null)`을 부른 뒤 `verify(noti).send(eq("kim"), any())`는 통과했고, `any(String.class)`로 바꾸자 `Wanted but not invoked: notifier.send("kim", <any java.lang.String>)`로 실패했어요(실측). "인자가 무엇이든"과 "그 타입의 어떤 값이든"은 달라요.

**핵심 정리** — 매처는 값으로 `null`·`0`을 돌려주고 진짜 정보는 스레드의 스택에 있어요(실측). 그래서 한 호출 안에서 값과 매처를 섞을 수 없고(실측 오류), 값은 `eq()`로 감싸요.

## 5. 스파이와 클래스 목 — 함정과 원리

#### 스파이: 스텁을 거는 순간 진짜가 불린다

스파이는 **진짜 객체를 감싼 목**이에요. 스텁을 건 메서드만 가짜 답을 주고, 나머지는 진짜를 불러요. 그런데 `when(spy.charge(…))`라고 쓰면, 3절의 원리대로 `spy.charge(…)`가 **먼저 실행**돼요.

```text
④ 스파이                                                                         (실측)
when(spy.charge("D-1", 100)).thenReturn("FAKE") 뒤 spy.charge → FAKE, 그동안 진짜로 결제된 기록 [진짜 결제 D-1]
```

스텁을 "걸기만" 했는데 진짜 결제가 한 번 일어났어요. 진짜 메서드가 외부 시스템을 부르거나 예외를 던지면 테스트 준비 단계에서 사고가 나요. 그래서 스파이에는 `doReturn("FAKE").when(spy).charge("D-1", 100)` 형식을 써요. 이 형식은 `when(spy)`가 확인 모드처럼 "다음 호출은 진짜로 하지 말고 스텁 등록으로 받아라"를 먼저 걸어 두기 때문에 진짜 메서드가 불리지 않아요. 진짜 Mockito로 나란히 돌리면 차이가 보여요.

```text
⑨ 진짜 Mockito의 스파이                                                             (실측)
when(spy.charge("D-1", 100)).thenReturn("FAKE")   → 진짜 결제 기록 [진짜 결제 D-1]
doReturn("FAKE").when(spy).charge("D-2", 100)     → 진짜 결제 기록 []
```

 스파이 자체도 "이 클래스는 너무 커서 일부만 가짜로" 하고 싶을 때 쓰는 신호라, 대개는 설계를 나누는 게 낫다는 냄새예요.

#### 클래스는 프록시로 못 만든다

```text
⑤ JDK 프록시로 클래스를 목으로                                                    (실측)
IllegalArgumentException: MockLab$OrderService is not an interface
```

JDK 동적 프록시는 **인터페이스만** 구현할 수 있어요(19-05). Mockito가 클래스도 목으로 만드는 방법은 둘이에요.

| 방식 | 원리 | 한계 |
|---|---|---|
| 하위 클래스 생성(subclass mock maker) | ByteBuddy로 대상 클래스를 **상속한** 클래스를 실행 중에 만들어 메서드를 덮어씀(19-07) | `final` 클래스·메서드, `static`·`private` 메서드는 못 덮어씀 |
| 인라인(inline mock maker, **Mockito 5부터 기본**) | 자바 에이전트로 **이미 로드된 클래스의 바이트코드를 고쳐** 메서드 앞에 "목이면 가로채라"를 끼워 넣음(19-08의 retransform) | 에이전트가 필요 · 바이트코드 변경 비용 |

인라인 방식 덕에 `final` 클래스(코틀린의 기본, 레코드)와 `static` 메서드(`mockStatic`), 생성자(`mockConstruction`)까지 목으로 만들 수 있어요.

```text
⑩ 인라인 방식                                                                       (실측)
final 클래스 목: 50%, 목의 클래스 = FinalCoupon   ← 하위 클래스가 아니라 바로 그 클래스
record 목: x=7
mockStatic 안: LocalDate.now() = 2026-10-31      ← try 블록을 나오면 진짜 오늘로 돌아옴
인터페이스 목의 클래스 이름: MockitoLab$Notifier$MockitoMock$…   ← 인터페이스는 구현 클래스를 만들어야 함
```

대가는 **에이전트**예요. Mockito는 테스트 중에 자기 자신을 에이전트로 붙이는데(self-attach), JDK 21부터는 실행 중에 에이전트를 붙이면 경고가 나고 앞으로 막힐 예정이에요(JEP 451, 19-08). JDK 25에서 그냥 돌리면 이렇게 나와요.

```text
Mockito is currently self-attaching to enable the inline-mock-maker. This will no longer work in future releases of the JDK.
Please add Mockito as an agent to your build as described in Mockito's documentation: …
WARNING: A Java agent has been loaded dynamically (…/byte-buddy-agent-1.18.17.jar)
WARNING: Dynamic loading of agents will be disallowed by default in a future release
```

테스트 JVM에 `-javaagent:<mockito-core jar 경로>`를 붙이자 위 경고가 모두 사라졌어요(실측). Mockito 문서도 빌드 설정에 이렇게 명시하라고 안내해요.

안 쓰는 스텁도 진짜 Mockito가 잡아 줘요. 엄격한 모드(`STRICT_STUBS`, `MockitoExtension`의 기본)에서 걸어만 두고 부르지 않은 스텁이 있으면 `UnnecessaryStubbingException: Unnecessary stubbings detected`로 테스트가 실패해요(실측). 구현이 바뀌어 더는 부르지 않는 메서드의 스텁이 테스트에 화석처럼 남는 걸 막아 줘요.

**핵심 정리** — 스파이에 `when(spy.m())`은 진짜를 한 번 불러요(실측) → `doReturn().when(spy).m()`. 클래스는 프록시로 안 되고(실측), Mockito는 하위 클래스 생성 또는 인라인 바이트코드 변경(5부터 기본, 에이전트 필요)으로 만들어요.

## 6. 목을 언제 쓰고, 언제 쓰지 말까

같은 동작을 두 방식으로 테스트하고, **동작은 그대로 두고** 구현만 바꿨어요(상태 저장을 한 번으로 합치고 알림 문구를 바꿈).

```text
⑥ 리팩터링 후                                                                         (실측)
V1  목·verify(알림 문구까지)           → 통과
    페이크·상태(결과·저장·알림 1건)     → 통과
V2  목·verify(알림 문구까지)           → AssertionError: 호출되지 않음: send[kim, A-17 결제 완료]
                                          실제 호출: [send[kim, [결제] A-17]]
    페이크·상태(결과·저장·알림 1건)     → 통과
```

`verify`로 "어떤 메서드를 어떤 인자로 불렀는가"를 확인한 테스트는 **구현의 세부**에 묶여 있어서, 결과가 같아도 구현이 바뀌면 깨져요. 이런 테스트가 많으면 리팩터링할 때마다 테스트 수십 개를 고쳐야 하고, 결국 "테스트가 리팩터링을 막는다"는 불만이 나와요. 반대로 페이크와 결과·상태로 확인한 테스트는 동작이 같으면 통과해요.

두 학파가 있어요. **고전파**(디트로이트파)는 가능한 한 진짜 객체와 페이크를 쓰고 결과·상태를 확인해요. **런던파**(목 우선)는 협력 객체를 모두 목으로 바꾸고 상호작용을 확인해요. 실무의 합의점은 대체로 이래요.

- **목은 바깥 경계에.** 결제 대행·메일·메시지 큐처럼 **우리 프로세스 밖으로 나가는 부작용**, 그리고 "그게 일어났다"는 것 자체가 요구사항일 때 `verify`가 적절해요(예: "결제가 실패하면 알림을 보내지 않는다").
- **우리가 소유한 내부 객체는 진짜로.** 같은 모듈의 서비스·도메인 객체를 목으로 바꾸면 테스트가 구현을 복사한 꼴이 돼요.
- **우리가 소유하지 않은 타입은 직접 목으로 만들지 않기.** `HttpClient`, JDBC `Connection`, 클라우드 SDK를 목으로 흉내 내면 진짜와 다르게 동작해도 모르고 통과해요. 얇은 **어댑터**(우리 인터페이스)를 만들어 그걸 목으로 바꾸고, 어댑터 자체는 통합 테스트(21-07)로 진짜와 확인해요.
- **확인은 필요한 만큼만.** 알림 "문구"까지 확인할 필요가 없다면 `verify(notifier).send(eq("kim"), any())`처럼 요구사항에 해당하는 것만 확인해요.

**핵심 정리** — `verify`로 구현 세부를 확인한 테스트는 리팩터링에 깨지고(실측), 상태·결과를 확인한 테스트는 버텼어요(실측). 목은 프로세스 밖 부작용에, 내부 객체는 진짜로, 남의 타입은 어댑터 뒤에.

> [!example]- 🔮 예측해 보기: 외부 환율 API 클라이언트를 Mockito로 목 처리한 테스트가 모두 통과했는데, 운영에서 환율 조회가 실패하면 앱이 `NullPointerException`으로 죽었어요. 테스트에는 "API가 실패하면 기본 환율을 쓴다"는 경우도 있었어요. 무엇이 어긋났을까요? (클릭해서 정답 확인)
> **정답**: 테스트는 "실패"를 `when(client.rate("USD")).thenThrow(new RateException(…))`로 흉내 냈을 거예요. 그런데 진짜 클라이언트는 실패할 때 예외를 던지는 게 아니라 **`null`을 돌려주거나**, 다른 예외(타임아웃의 `HttpTimeoutException`)를 던졌어요. 목은 **우리가 상상한** 실패를 재현했을 뿐, 진짜의 실패 방식은 몰랐던 거예요. 우리가 소유하지 않은 타입을 목으로 흉내 낸 대가예요(6절). ① 외부 클라이언트를 감싸는 어댑터를 만들어 "실패는 이 예외 하나로" 같은 우리 규칙으로 바꾸고, ② 어댑터 자체는 진짜 서버(또는 그 흉내를 내는 WireMock 같은 HTTP 스텁 서버)와 통합 테스트로 실패 방식까지 확인하고(21-07), ③ 서비스 테스트는 그 어댑터를 목으로 써요.
> **흔한 오해**: "목으로 모든 경우를 다 재현했으니 안전하다" — 목은 **명세가 아니라 우리의 가정**을 재현해요. 가정이 틀리면 테스트는 틀린 채로 통과해요.
> **더 생각해 보기**: 계약 테스트(Contract Test, 예: Pact)는 "소비자가 기대하는 응답"을 공급자 쪽 테스트에서 진짜로 확인해 이 간극을 줄여요.

## 7. JUnit과 함께 쓰기 — `@Mock`·`@InjectMocks`

목이 셋이면 `mock(…)`을 세 번 부르고 생성자에 직접 넣어야 해요. 실무 코드에서는 이 준비를 애너테이션에 맡기는 경우가 많아요. 진짜 JUnit 6.1.3으로 돌린 테스트예요.

```java
@ExtendWith(MockitoExtension.class)              // ① 이 확장이 아래 필드를 채워 줌 (21-04의 확장)
class OrderServiceTest {
    @Mock PaymentGateway pg;                     // ② = mock(PaymentGateway.class)
    @Mock OrderRepository repo;
    @Mock Notifier notifier;
    @InjectMocks OrderService service;           // ③ = new OrderService(pg, repo, notifier)
    @Captor ArgumentCaptor<String> text;         // ④ 넘어온 인자를 붙잡는 그릇

    @Test void 결제하면_저장하고_알린다() {
        when(repo.status("A-17")).thenReturn(Optional.empty());          // 준비: 스텁
        when(pg.charge("A-17", 9_000)).thenReturn("TX-9");

        assertEquals("TX-9", service.pay("kim", "A-17", 9_000));         // 실행 + 결과 확인

        verify(repo).save("A-17", "PAID");                               // 호출 확인
        verify(notifier).send(eq("kim"), text.capture());
        assertTrue(text.getValue().contains("A-17"));                    // 붙잡은 인자를 단언으로
    }

    @Test void 결제가_실패하면_저장도_알림도_없다() {
        when(repo.status("A-17")).thenReturn(Optional.empty());
        when(pg.charge(anyString(), anyLong())).thenThrow(new IllegalStateException("한도 초과"));

        assertThrows(IllegalStateException.class, () -> service.pay("kim", "A-17", 9_000));

        verify(repo, never()).save(any(), any());
        verifyNoInteractions(notifier);
    }
}
```

| 자주 쓰는 도구 | 하는 일 |
|---|---|
| `thenReturn(v)` · `thenThrow(e)` · `thenAnswer(호출 → 값)` | 정해진 값 · 예외 · 인자를 보고 계산한 값으로 답하기 |
| `verify(m)` · `verify(m, times(2))` · `verify(m, never())` | 한 번 · 두 번 · 한 번도 안 불렸는지 확인 |
| `verifyNoInteractions(m)` | 이 목은 아예 건드리지 않았는지 확인 |
| `ArgumentCaptor` | 넘어온 인자를 꺼내 자세히 단언하기 |

**편한 만큼 조용한 함정도 있어요.** 일부러 틀려 봤어요.

```text
⑫ @ExtendWith + @Mock + @InjectMocks                                                (실측)
목은 테스트마다 새것 1/2, 2/2 → SUCCESSFUL          ← 앞 테스트의 스텁이 남지 않음
안 쓰는 스텁을 남겨 둠      → UnnecessaryStubbingException
⑬ @ExtendWith를 빼먹음     → NullPointerException: … because "this.pg" is null
⑭ @Mock 하나를 빼먹음      → NullPointerException: … because "this.notifier" is null
```

- **⑬ 애너테이션은 표시일 뿐이에요.** `@Mock`을 읽어 목을 만드는 건 확장이라, 확장이 없으면 필드는 그냥 `null`이에요.
- **⑭ `@InjectMocks`는 못 채운 자리를 알려 주지 않아요.** 서비스에 의존성 `Notifier`가 늘었는데 테스트에 `@Mock`을 안 더하자, 생성자의 그 자리에 `null`이 들어갔어요. 오류는 한참 뒤 `notifier.send(…)`에서 났어요.

`@BeforeEach`에서 `service = new OrderService(pg, repo, notifier)`로 직접 만들면 ⑭는 **컴파일 오류**가 돼요. 그래서 `@Mock`은 쓰되 대상은 직접 `new` 하는 팀이 많아요.

**핵심 정리** — `MockitoExtension`이 테스트마다 `@Mock` 필드에 새 목을 넣고 `@InjectMocks` 대상의 생성자에 채워 줘요(실측). 확장을 빼먹거나 `@Mock`을 하나 빠뜨리면 조용히 `null`이 되니(실측), 대상은 직접 `new` 하는 편이 안전해요.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 더블 다섯: 더미(자리)·스텁(답)·스파이(기록)·목(호출 확인)·페이크(가벼운 진짜) · 의존성을 주입받아야 끼울 수 있음
> 2. `when(mock.m(…))`: 인자는 버려지고 목이 스레드에 남긴 "마지막 호출"이 정보(실측: `when("그냥 문자열")`도 직전 호출에 스텁이 걸림) · `verify(mock)` = 확인 모드
> 3. 기본 응답: `false`·`0`·빈 컬렉션·`Optional.empty()` — 기본형에 `null`이면 NPE(퀴즈 2)
> 4. 매처는 `null`을 돌려주고 스택에 쌓임 → 한 호출에서 값·매처 섞기 금지, 값은 `eq()`(실측) · `any()`는 null 포함, `any(T.class)`는 아님
> 5. 스파이에 `when(spy.m())`은 진짜를 부름(실측) → `doReturn().when(spy).m()`
> 6. 클래스는 프록시 불가(실측) → 하위 클래스 생성 또는 인라인(Mockito 5 기본, 에이전트, JDK 21+ 경고 → `-javaagent`)
> 7. `verify`로 구현 세부 확인 = 리팩터링에 깨짐(실측) · 목은 프로세스 밖 부작용에, 내부는 진짜, 남의 타입은 어댑터 뒤에
> 8. JUnit: `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks` · 확장이나 `@Mock`을 빠뜨리면 조용히 `null`(실측) → 대상은 직접 `new`가 안전

## 9. ✅ 스스로 설명해 보기

- [ ] 테스트 더블 다섯 가지를 예로 구분할 수 있다
- [ ] `when(mock.method(args)).thenReturn(v)`가 동작하는 원리를 설명할 수 있다
- [ ] 인자 매처를 값과 섞어 쓰면 안 되는 이유를 말할 수 있다
- [ ] 스파이에 `doReturn`을 써야 하는 이유와, Mockito가 `final` 클래스를 목으로 만드는 방법을 설명할 수 있다
- [ ] `@Mock`·`@InjectMocks`가 하는 일을 직접 쓴 코드로 바꿔 말하고, `@Mock`을 하나 빠뜨리면 어떻게 되는지 설명할 수 있다
- [ ] 목을 써야 할 곳과 쓰지 말아야 할 곳을 리팩터링 관점에서 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `when(mock.find("A"))`를 실행하면 `mock.find("A")`는 호출되지 않고 `when`이 메서드 정보를 직접 읽는다
> B. `verify(repo).save(eq("A-17"), any())`처럼 한 호출의 인자를 모두 매처로 쓰는 것은 올바른 사용이다
> C. 스파이에 `when(spy.send())`로 스텁을 걸면 그 순간 진짜 `send()`가 한 번 실행된다
> D. JDK 동적 프록시만으로 `final` 클래스의 목을 만들 수 있다
> E. 같은 모듈의 도메인 객체까지 모두 목으로 바꾸면 리팩터링에 강한 테스트가 된다
> **정답**: B, C
> **해설**: `mock.find("A")`는 먼저 실행되고, 그 호출 기록을 `when`이 꺼내 써요(A, 실측). 프록시는 인터페이스만 돼요(D, 실측). 내부 객체를 목으로 바꾸면 구현 세부에 묶여 리팩터링에 깨져요(E, 실측).

> [!example]- 🧩 퀴즈 2: 무엇이든 `null`을 돌려주는 프록시 "목"이에요. 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.reflect.*;
> import java.util.*;
>
> public class Quiz {
>     interface Repo {
>         String name();
>         List<String> all();
>         int count();
>         default String hello() { return "hi " + name(); }
>     }
>
>     public static void main(String[] args) {
>         List<String> calls = new ArrayList<>();
>         InvocationHandler h = (proxy, m, a) -> { calls.add(m.getName()); return null; };   // 무엇이든 null을 돌려주는 "목"
>         Repo r = (Repo) Proxy.newProxyInstance(Repo.class.getClassLoader(), new Class<?>[] { Repo.class }, h);
>
>         System.out.println(r.name() + " " + r.all() + " " + r.hello());
>         try {
>             System.out.println(r.count());
>         } catch (RuntimeException e) {
>             System.out.println(e.getClass().getSimpleName());
>         }
>         System.out.println(calls);
>     }
> }
> ```
> **정답**:
> ```text
> null null null
> NullPointerException
> [name, all, hello, count]
> ```
> **해설**: 처리기가 `null`을 돌려주니 `String`·`List` 메서드는 `null`이에요. 함정은 둘이에요. ① `default` 메서드 `hello()`도 **프록시가 가로채요.** 몸통(`"hi " + name()`)은 실행되지 않고 처리기가 `null`을 돌려줘서, 기록에도 `name`이 한 번 더 찍히지 않고 `hello`만 남아요(몸통을 쓰려면 `InvocationHandler.invokeDefault`, 19-05). ② `int count()`에 `null`을 돌려주면 프록시가 `int`로 바꾸다(언박싱) `NullPointerException`이 나요. 그래서 Mockito는 스텁 없는 메서드에 `null`이 아니라 `0`·`false`·빈 컬렉션을 돌려줘요(3절, 실측 `fee=0`·`history=[]`). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[21-07_통합_테스트와_Testcontainers|21-07 통합 테스트와 Testcontainers]] — 가짜 대신 진짜 DB·HTTP 서버와 붙여 보는 테스트, 그리고 그걸 빠르고 반복 가능하게 만드는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(Mockito의 진행 상태, 인라인 목 메이커가 바이트코드에 넣는 것, strict stubs) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/21-06/` (`MockLab.java` — ① 손으로 만든 더블, ② 미니 Mockito의 기본 응답·스텁·`verify`, ③ 인자 매처 스택, ④ 스파이 함정, ⑤ 클래스 프록시 불가, ⑥ 리팩터링 후 목 vs 페이크 / `mockito/` 진짜 Mockito 5.25.0 실습 ⑦\~⑪과 `@Mock`·`@InjectMocks` 실습 ⑫\~⑭ / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/21-06
> java -Dstdout.encoding=UTF-8 MockLab.java
> java quiz/Quiz.java
>
> cd mockito                                          # 진짜 Mockito 5.25.0 (Maven, 인터넷 필요)
> mvn -q test-compile exec:exec                       # ⑦ 기본 응답 ⑧ 매처 ⑨ 스파이 ⑩ 인라인 목 ⑪ verify
> mvn -q test-compile exec:exec -Dlab.main=shop.AnnotationLab   # ⑫ @Mock·@InjectMocks ⑬ 확장 없음 ⑭ @Mock 누락
> # 에이전트 경고 없애기: 아래처럼 mockito-core jar를 -javaagent로 붙여 다시 실행
> mvn -q exec:exec -Dmockito.agent=-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.25.0/mockito-core-5.25.0.jar
> ```
> **변형 과제**
> 1. 미니 Mockito에 `doReturn(v).when(spy).method(…)`를 구현해 ④의 진짜 결제가 일어나지 않게 해 보세요. `when(spy)`가 "다음 호출은 등록만 하라"는 상태를 거는 게 핵심이에요.
> 2. `verify(mock, times(n))`과 `never()`를 추가해 보세요. 호출 기록(`calls`)에서 세면 돼요.
> 3. 미니 `any()`를 메서드 호출 **밖에서** 한 번 불러 두고(`Object x = any();`) 다음 줄에서 `pg.charge("E-1", 1)`을 불러 보세요. 남은 매처가 무엇을 망치나요? Mockito의 "misplaced argument matcher" 오류가 이걸 잡아요.

### 🔬 내부 동작

#### Mockito의 진행 상태

Mockito는 스레드마다 `MockingProgress`를 둬요. 목이 호출을 받으면 그 호출을 `OngoingStubbing`으로 기록하고, 그 사이에 불린 매처들은 `ArgumentMatcherStorage`에 쌓여 있다가 호출에 묶여요. `when(…)`은 진행 상태에서 마지막 `OngoingStubbing`을 꺼내 돌려줘요(미니 구현의 `LAST`). `verify(mock)`은 진행 상태에 "확인 모드"를 걸고 같은 목을 돌려줘서, 다음 호출을 확인 질문으로 바꿔요. 이 상태가 스레드별이라 **목을 여러 스레드에서 스텁·확인하면** 상태가 섞일 수 있어요. 진행 상태가 비정상(매처만 남음, `when`에 목 호출이 없음)이면 다음 Mockito API 호출 때 `validateState`가 잡아 오류를 내요. 그래서 오류가 잘못 쓴 줄이 아니라 **다음 줄**에서 보고되는 경우가 있어요.

#### 인라인 목 메이커가 바이트코드에 넣는 것

인라인 방식은 목으로 만들 클래스를 `Instrumentation.retransformClasses`로 다시 정의하면서, 메서드마다 앞부분에 "이 `this`가 목으로 등록된 객체인가? 그렇다면 Mockito 처리기에 넘기고 그 결과를 반환하라"는 짧은 코드(advice)를 넣어요. 목이 아닌 보통 객체는 그 검사만 하고 원래 몸통을 실행해요. 그래서 한 번 바뀐 클래스는 목이 아닌 인스턴스도 아주 조금 느려지고, 클래스 자체가 바뀌는 거라 `final`도 상관없어요. `static` 메서드 목(`mockStatic`)은 "이 스레드에서 이 클래스의 static 호출을 가로채라"를 스레드 범위로 켜고 끄는 방식이라, `try-with-resources`로 범위를 닫아야 다른 테스트에 새지 않아요.

#### strict stubs — 쓰지 않은 스텁은 오류

`MockitoExtension`(JUnit 5)은 기본으로 **엄격한 스텁** 모드예요. 테스트가 끝날 때 한 번도 쓰이지 않은 스텁이 있으면 `UnnecessaryStubbingException`, 스텁과 인자가 다르게 불리면 `PotentialStubbingProblem`을 내요. 복사·붙여넣기로 쌓인 쓸데없는 `when(…)`과 "스텁 인자를 잘못 써서 기본값 `null`이 나와 엉뚱한 경로로 통과"하는 테스트를 잡기 위해서예요. 정말 필요할 때만 `lenient()`로 풀어요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| 2001~2007 | EasyMock·jMock, 메스자로스의 테스트 더블 분류(2007) | |
| 2008 | Mockito 1 — "기록 후 재생" 대신 `when`·`verify`의 단순한 문법 | |
| 2016 | Mockito 2 — CGLIB 대신 ByteBuddy, Java 8, `any()`가 null 포함, 인라인 목 메이커(선택) | |
| 2017~ | JUnit 5용 `MockitoExtension`, 엄격한 스텁 | |
| 2020 | `mockStatic`(3.4), `mockConstruction`(3.5) — 인라인 방식 | |
| 2023 | Mockito 5 — **인라인 목 메이커가 기본**, Java 11+ | |
| 2023 | JDK 21 JEP 451 — 실행 중 에이전트 붙이기에 경고 → Mockito는 `-javaagent` 설정 안내 | 19-08 |

### 🔁 다른 언어로 치면

- **Python**: 표준 `unittest.mock`의 `Mock`·`patch`. 동적 언어라 클래스·모듈의 속성을 실행 중에 바꿔치기(`patch`)하는 게 쉬워서, 자바의 인라인 목 메이커가 하는 일을 기본으로 해요. 그만큼 "아무거나 목으로" 만드는 남용도 쉬워요.
- **JavaScript(Jest)**: `jest.fn()`, `jest.mock('모듈')`로 모듈 전체를 바꿔치기해요.
- **Go**: 인터페이스가 암묵적으로 구현되니 목은 대개 손으로 만들거나 `gomock` 같은 코드 생성기로 미리 만들어요. 실행 중 바이트코드 조작이 없어 단순하지만, 목을 쓰려면 반드시 인터페이스를 거쳐야 해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "목과 스텁은 같은 말이다"
> **사실**: 스텁은 답을 주고 결과를 확인하게 돕고, 목은 호출 자체를 확인해요. 무엇을 확인하느냐가 테스트의 성격을 정해요.

> [!bug] 🙅 흔한 오해: "`any()`는 값 자리에 아무 데나 쓸 수 있다"
> **사실**: 한 호출 안에서는 전부 매처이거나 전부 값이어야 해요(실측 오류). 값은 `eq()`로 감싸요.

> [!bug] 🙅 흔한 오해: "목을 많이 쓸수록 단위 테스트답다"
> **사실**: 내부 객체까지 목으로 바꾸면 테스트가 구현을 복사해 리팩터링마다 깨져요(실측 V2). 목은 경계에만.

### 🏭 20년차 실무 노트

- **`verify`는 요구사항일 때만.** "결제 실패 시 알림을 보내지 않는다"는 요구사항이라 `verify(notifier, never())`가 맞아요. "저장소의 `save`를 정확히 한 번 부른다"는 대개 구현이에요.
- **페이크 저장소를 하나 잘 만들어 두세요.** 메모리 기반 저장소 페이크(같은 인터페이스)는 서비스 테스트 수백 개를 목 없이 쓰게 해 줘요. 단, 페이크가 진짜와 같은 규칙(유일 제약, 정렬)을 따르는지 **같은 계약 테스트**를 페이크와 진짜(통합)에 함께 돌려 확인해요.
- **`@InjectMocks`의 조용한 실패를 조심하세요.** 생성자·세터·필드 주입 가운데 하나를 골라 시도하고, 못 채운 자리는 조용히 `null`로 남겨요(7절 ⑭). 생성자 주입으로 직접 `new`하는 편이 명시적이에요.
- **JUnit 버전을 BOM으로 맞추세요.** `mockito-junit-jupiter` 5.25.0은 JUnit API 5.13.4를 끌고 와요. JUnit 6.1.3 엔진과 함께 두자 API가 5.13.4로 골라져 `NoClassDefFoundError`가 났고, `junit-bom` 6.1.3을 `dependencyManagement`에 넣자 해결됐어요(실측, 20-06의 버전 고르기 규칙).
- **목이 다섯 개 넘게 필요하면 설계를 의심하세요.** 테스트 하나에 목이 줄줄이 필요한 클래스는 하는 일이 너무 많은 클래스예요.

> [!danger] 🔥 실무 사고 — 테스트는 초록, 운영에선 매일 밤 중복 정산
> **증상**: 정산 배치의 "이미 정산된 주문은 건너뛴다" 로직이 운영에서 작동하지 않아 같은 주문이 매일 다시 정산됐어요. 해당 로직의 단위 테스트는 모두 통과하고 있었어요.
> **원인**: 테스트는 저장소를 Mockito 목으로 바꾸고 `when(repo.findSettled(any())).thenReturn(List.of("A-17"))`처럼 "이미 정산된 주문 목록"을 스텁으로 줬어요. 그런데 진짜 저장소의 `findSettled`는 날짜 범위를 **배타적**(`<`)으로 조회하는 SQL이라, 자정에 돈 배치가 전날 마지막 시각에 정산된 주문을 빼먹었어요. 테스트는 저장소가 "알맞은 목록을 준다"고 **가정**했을 뿐, 진짜 SQL을 한 번도 돌리지 않았어요(6절 — 목은 우리의 가정을 재현).
> **해결**: 저장소를 Testcontainers의 진짜 DB로 확인하는 통합 테스트(21-07)를 추가했어요. 경계 시각(23:59:59.999, 00:00:00)을 넣자 바로 실패했어요. SQL을 `<=`·반열림 구간 규칙에 맞게 고치고, 서비스 단위 테스트는 목 대신 같은 계약을 따르는 페이크 저장소로 바꿨어요.
> **교훈**: 목으로 바꾼 경계 너머는 **어디선가 진짜로** 확인해야 해요. 단위 테스트의 목과 통합 테스트의 진짜는 짝이에요.

### 🎤 면접 포인트

> [!question]- Q. Mockito의 `when(mock.method()).thenReturn(value)`는 어떻게 동작하나요?
> **답변 뼈대**: `mock.method()`는 `when`보다 먼저 실제로 실행됩니다. 목은 실행 중에 만들어진 프록시나 바이트코드가 바뀐 클래스라서, 호출을 받으면 그 호출의 목·메서드·인자를 스레드별 진행 상태에 "마지막 호출"로 기록하고 기본값을 돌려줍니다. `when`은 넘어온 기본값은 무시하고 진행 상태에서 마지막 호출을 꺼내 `thenReturn`으로 받은 답을 그 호출에 묶습니다. `any()` 같은 인자 매처도 같은 원리로, 매처 정보를 스레드의 스택에 쌓고 자리를 채울 가짜 값만 돌려주기 때문에 한 호출 안에서 값과 매처를 섞으면 어느 인자의 매처인지 알 수 없어 오류가 납니다. 스파이에 `when(spy.method())`를 쓰면 진짜 메서드가 실행되므로 `doReturn(value).when(spy).method()`를 씁니다.
> **꼬리 질문** → "목을 남용하면 어떤 문제가 생기나요?" → `verify`로 호출 방식을 확인하는 테스트는 구현 세부에 묶여 동작이 같아도 리팩터링하면 깨집니다. 또 목은 우리가 가정한 동작을 재현할 뿐이라, 특히 소유하지 않은 외부 타입을 목으로 흉내 내면 진짜와 다르게 동작해도 테스트가 통과합니다. 그래서 목은 프로세스 밖의 부작용 경계에 두고, 내부 객체는 진짜나 페이크를 쓰고, 외부 의존성은 어댑터로 감싼 뒤 어댑터는 통합 테스트로 확인합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18): `MockLab.java`(① 손으로 만든 스텁·페이크·스파이, ② 미니 Mockito — JDK 동적 프록시 + 스레드별 "마지막 호출"로 `when`·`verify`·기본 응답, ③ 매처 스택과 섞어 쓰기 오류, ④ 스파이 스텁 중 진짜 호출, ⑤ 클래스 프록시 `IllegalArgumentException`, ⑥ 리팩터링 전후 `verify` vs 페이크·상태), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일). 미니 Mockito는 Mockito의 공개 설계(진행 상태, 매처 저장소, 기본 응답)를 따라 직접 만든 것
- 실행 확인(2026-12-23, JDK 25.0.5.1, Mockito 5.25.0·ByteBuddy 1.18.17, 두 번 실행해 출력 동일): `mockito/`의 `MockitoLab`(⑦ 기본 응답·`when("그냥 문자열")`, ⑧ 매처 섞기 오류·`any()`와 `any(String.class)`의 `null` 처리, ⑨ 스파이 `when` vs `doReturn`, ⑩ `final` 클래스·레코드·`mockStatic`, ⑪ `verify` 실패 메시지·`ArgumentCaptor`·엄격한 스텁), `-javaagent` 유무에 따른 경고 비교
- 실행 확인(2026-12-30, JDK 25.0.5.1, Mockito 5.25.0·`mockito-junit-jupiter` 5.25.0·JUnit 6.1.3, 두 번 실행해 출력 동일): `mockito/`의 `AnnotationLab`·`AnnotationTests`(⑫ `@Mock`·`@InjectMocks`·`@Captor`와 엄격한 스텁, ⑬ 확장 누락, ⑭ `@Mock` 누락), `junit-bom` 유무에 따른 버전 충돌
- Mockito 문서(`Mockito` 클래스 Javadoc의 인자 매처·스파이·`doReturn`·mock maker·`-javaagent` 안내, strict stubs), Gerard Meszaros 『xUnit Test Patterns』(테스트 더블), Martin Fowler "Mocks Aren't Stubs", Freeman·Pryce 『Growing Object-Oriented Software, Guided by Tests』("소유하지 않은 타입은 목으로 만들지 말 것"), JEP 451
