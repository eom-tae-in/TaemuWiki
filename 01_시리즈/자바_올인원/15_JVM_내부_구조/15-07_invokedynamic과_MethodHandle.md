---
id: "15-07"
title: invokedynamic과 MethodHandle
part: "[[15-00_JVM_내부_구조_지도]]"
level: 4
since: "7"
checked_jdk: 25
status: review
prereq: ["[[15-06_메서드_호출_명령어_5종]]", "[[11-06_람다의_내부_구현]]", "[[07-05_문자열_연결의_진화]]"]
aliases: [invokedynamic, indy, MethodHandle, 메서드 핸들, MethodHandles.Lookup, MethodType, invokeExact, WrongMethodTypeException, 부트스트랩 메서드, bootstrap method, CallSite, ConstantCallSite, MutableCallSite, VolatileCallSite, LambdaMetafactory, StringConcatFactory, makeConcatWithConstants, ObjectMethods, SwitchBootstraps, 숨은 클래스, hidden class, LambdaForm, ConstantDynamic, condy, JSR 292]
tags: [java/jvm, java/bytecode, level/4]
---

# 15-07. invokedynamic과 MethodHandle — 무엇을 부를지 실행 중에 정하는 명령

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 다섯 호출 명령 중 넷은 "어느 클래스의 어떤 메서드"를 클래스 파일에 박아 둔다는 걸 봤어요(15-06). 람다, 문자열 연결, 레코드 메서드, 패턴 `switch`는 모두 다섯째 명령 `invokedynamic` 한 줄이었어요(15-05).
> **이 노트**는 그 다섯째 명령의 속을 열어요. 바탕은 **메서드 핸들**이에요. 메서드를 값처럼 들고, 인자를 고정하고, 조건으로 고르는 조합까지 해 봤어요. ClassFile API로 `invokedynamic`을 직접 만들어 부르자, 부트스트랩 메서드는 처음 한 번만 불렸어요. 이후 호출 지점의 대상을 갈아 끼우자 같은 바이트코드가 다른 메서드를 불렀어요. 람다 객체의 클래스는 이름에 `/0x…`가 붙은 **숨은 클래스**였어요. 같은 `add`를 다섯 가지로 불러 보니 직접 호출과 `static final` 메서드 핸들은 0.35~0.37 ns였고, 필드에 담은 핸들은 2.37 ns, 리플렉션은 17.72 ns였어요.
> **다음**은 클래스가 JVM에 들어와 쓸 수 있게 되기까지의 과정이에요: [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · 🔬 로우레벨

## 1. 한 문장으로, 그리고 비유

> **`invokedynamic`은 호출할 대상을 클래스 파일에 박지 않고, 처음 실행할 때 부트스트랩 메서드에게 물어 그 호출 지점(CallSite)에 메서드 핸들을 붙여 두는 명령이에요. 이후로는 붙여 둔 핸들을 바로 불러요. 메서드 핸들은 타입이 있는 "실행 가능한 메서드 참조"로, 조합해 새 동작을 만들 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — "도착하면 현장에서 정하기" 메모
> 지시서의 보통 줄은 "자재과 김 대리에게 전화"처럼 상대가 정해져 있어요. `invokedynamic` 줄에는 대신 **"이 자리는 현장 책임자(부트스트랩)에게 물어서 정할 것"이라고** 적혀 있어요. 공장이 그 줄을 처음 실행하면 현장 책임자가 와서 가장 좋은 방법을 정하고, 그 자리에 **연락처 메모**(CallSite)를 붙여 둬요. 다음부터는 메모를 보고 바로 전화해요. 메모에 적힌 연락처는 **메서드 핸들**이에요. "김 대리에게, 첫 질문은 늘 '재고 확인'으로"처럼 인자를 미리 채워 두거나, "VIP면 이 사람, 아니면 저 사람"처럼 조합할 수도 있어요.
>
> **비유가 깨지는 지점**: 사람의 메모는 다시 보면 매번 읽어야 하지만, JIT은 메모가 바뀌지 않는다는 걸 알면(`ConstantCallSite`) 메모 속 연락처를 **지시서에 직접 옮겨 적어요**(인라인). 그래서 "현장에서 정한다"는 유연함이 실행 속도를 거의 깎지 않아요(5절).

## 2. 메서드 핸들 — 메서드를 값처럼

```java
MethodHandles.Lookup L = MethodHandles.lookup();
MethodHandle g = L.findStatic(IndyDemo.class, "greet", methodType(String.class, String.class, int.class));
String s = (String) g.invokeExact("민수", 3);
```

실습 ①의 결과예요.

```
g.type() = (String,int)String · invokeExact("민수", 3) → 민수님 3번째 방문
(Object) g.invokeExact(…) → WrongMethodTypeException · g.invoke("민수", (Integer) 3) → 민수님 3번째 방문
insertArguments → 지은님 5번째 방문 · filterReturnValue → KIM님 2번째 방문
guardWithTest  → 민수님 3번째 방문 / ★ 민수님 VIP
findVirtual String.length 의 type = (String)int  ← 받는 객체가 첫 매개변수로
```

- **타입이 있어요.** 모든 핸들에는 `MethodType`(`(String,int)String`)이 있어요. 인스턴스 메서드는 받는 객체가 첫 매개변수가 돼요(`String.length`는 `(String)int`).
- **`invokeExact`는 타입이 정확히 맞아야 해요.** 호출하는 쪽의 타입(캐스트와 인자 타입으로 컴파일러가 정한 "호출 모양")이 핸들 타입과 한 글자라도 다르면 `WrongMethodTypeException`이에요. 반환을 `(Object)`로 받기만 해도 달라져요. `invoke`는 필요하면 박싱·언박싱·넓히기를 해서 맞춰 줘요(`asType`). 대신 조금 느려요.
- **접근 검사는 만들 때 한 번이에요.** `Lookup`은 "이 클래스가 볼 수 있는 것"을 대표해요. 핸들을 만들 때 접근 권한을 검사하고, 부를 때는 검사하지 않아요. 부를 때마다 검사하는 리플렉션과 다른 점이에요.
- **조합할 수 있어요.** 인자 고정(`insertArguments`), 반환값 가공(`filterReturnValue`), 조건 분기(`guardWithTest`), 예외 처리(`catchException`), 순서 바꾸기(`permuteArguments`) 같은 조합기로 새 핸들을 만들어요. 람다·문자열 연결의 구현이 모두 이런 조합으로 만들어져요.

`invokeExact`와 `invoke`는 **시그니처 다형성**(signature polymorphic)이라는 특별한 메서드예요. 소스에는 `Object... args`로 보이지만, `javac`는 호출할 때 쓴 인자와 캐스트를 그대로 디스크립터로 적어요(`(Ljava/lang/String;I)Ljava/lang/String;`). 그래서 박싱도 배열도 생기지 않아요.

**핵심 정리** — 메서드 핸들 = 타입(`MethodType`)이 있는 실행 가능한 메서드 참조. `invokeExact`는 타입이 정확히 맞아야(`WrongMethodTypeException`), `invoke`는 맞춰 줌. 접근 검사는 만들 때 한 번. 조합기로 새 핸들을 만든다.

## 3. `invokedynamic` — 처음 한 번 연결하고, 그다음은 바로

`invokedynamic` 명령에는 대상 메서드 대신 세 가지가 적혀 있어요. **부트스트랩 메서드**(어느 메서드에게 물을지), **이름과 타입**(이 호출 지점의 모양), 그리고 부트스트랩에 넘길 **고정 인자들**이에요. 처음 실행하면 JVM은 이렇게 해요(JVMS 5.4.3.6).

1. 부트스트랩 메서드를 `(Lookup, 이름, MethodType, 고정 인자…)`로 불러요.
2. 부트스트랩은 **`CallSite`** 객체를 돌려줘요. `CallSite`는 대상 메서드 핸들(target)을 담는 그릇이에요.
3. JVM은 이 `CallSite`를 그 `invokedynamic` 명령 하나에 영구히 연결해요. 이후 이 명령은 `CallSite`의 target을 바로 불러요.

직접 만들어 봤어요. 부트스트랩 메서드를 하나 쓰고, ClassFile API로 그걸 가리키는 `invokedynamic`이 든 클래스를 만들었어요(실습 ②).

```java
public static CallSite bsm(MethodHandles.Lookup lookup, String name, MethodType type) throws Exception {
    bootstrapCalls++;
    site = new MutableCallSite(lookup.findStatic(IndyDemo.class, "hello", type));
    return site;
}
// 생성한 클래스:  static String call(String n) { aload_0; invokedynamic greet:(Ljava/lang/String;)Ljava/lang/String; [bsm]; areturn }
```

```
호출 결과: [안녕, 민수, 안녕, 민수, 안녕, 민수, [setTarget], 잘 가, 민수, 잘 가, 민수]
부트스트랩 메서드가 불린 횟수: 1 (호출 지점 하나에 처음 한 번)
```

세 번 불렀지만 부트스트랩은 한 번만 불렸어요. 연결이 끝난 뒤에는 부트스트랩을 거치지 않아요. 그리고 `site.setTarget(bye)`로 대상을 바꾸자, **바이트코드는 그대로인데** 같은 호출 지점이 다른 메서드를 불렀어요. 이게 `invokedynamic`의 핵심이에요. 무엇을 부를지가 클래스 파일이 아니라 실행 중의 객체(`CallSite`)에 있어요.

| `CallSite` 종류 | 대상을 바꿀 수 있나 | 쓰임 |
|---|---|---|
| `ConstantCallSite` | 아니요 | 람다, 문자열 연결, 레코드 — JIT이 대상을 상수로 보고 인라인 |
| `MutableCallSite` | 예(다른 스레드가 바로 보지는 못할 수 있음) | 동적 언어의 타입별 캐시 |
| `VolatileCallSite` | 예(`volatile`처럼 즉시 보임) | 자주 바뀌는 대상 |

`invokedynamic`은 원래 JRuby, 그루비 같은 **동적 타입 언어**를 위해 자바 7에 들어왔어요(JSR 292). `a + b`의 타입을 실행해 봐야 아는 언어에서, 처음 만난 타입에 맞는 메서드를 호출 지점에 붙여 두고, 타입이 바뀌면 `MutableCallSite`의 대상을 갈아 끼우는 식으로 써요. 그런데 이 "실행할 때 가장 좋은 방법을 정하고 붙여 두기"가 자바 자신에게도 유용하다는 게 드러났어요.

**핵심 정리** — `invokedynamic` = 부트스트랩 메서드 + 이름·타입 + 고정 인자. 처음 실행 때 부트스트랩이 `CallSite`를 만들고 그 명령에 영구 연결(실측 3번 호출에 부트스트랩 1번). target을 바꾸면 같은 바이트코드가 다른 메서드를 부른다. Constant/Mutable/Volatile.

## 4. 자바가 `invokedynamic`을 쓰는 곳

| 문법 | 부트스트랩 메서드 | 정하는 것 | 들어온 버전 |
|---|---|---|---|
| 람다·메서드 참조 | `LambdaMetafactory.metafactory` | 함수형 인터페이스를 구현한 숨은 클래스를 만들고, 그 객체를 만드는 핸들 | 8 |
| 문자열 `+` | `StringConcatFactory.makeConcatWithConstants` | 크기 계산과 바이트 복사를 하는 핸들(07-05) | 9 |
| 레코드 `toString`·`equals`·`hashCode` | `ObjectMethods.bootstrap` | 구성 요소를 읽어 조합하는 핸들 | 16 |
| 패턴 `switch` | `SwitchBootstraps.typeSwitch`·`enumSwitch` | 타입 검사 순서를 담은 핸들(15-05) | 21 |

#### 람다의 정체

```
람다 클래스 이름: IndyDemo$$Lambda/0x000000000e044450 · isHidden true · isSynthetic true
익명 클래스 이름: IndyDemo$1 · isHidden false
캡처 없는 람다 두 번 → 같은 객체? true · 캡처하는 람다 두 번 → 같은 객체? false · 같은 클래스? true
캡처하는 람다 클래스의 필드: [String arg$1]
```

람다는 익명 클래스의 문법 설탕이 **아니에요**. 익명 클래스는 컴파일할 때 `IndyDemo$1.class` 파일이 생기지만, 람다는 클래스 파일이 없어요. 람다 몸체는 같은 클래스 안의 `private static` 메서드(`lambda$capturing$0`)로 옮겨지고(15-03), 처음 실행할 때 `LambdaMetafactory`가 함수형 인터페이스를 구현한 클래스를 **메모리에서 바로** 만들어요. 그 클래스는 자바 15부터 **숨은 클래스**(hidden class, JEP 371)예요. 이름에 `/0x…`가 붙어 `Class.forName`으로 찾을 수 없고, 쓸모없어지면 내려질(unload) 수 있어요. 람다 쪽에서 본 더 자세한 과정(첫 람다가 깨우는 클래스들, `LambdaMetafactory` 소스)은 11-06에 있어요.

캡처하지 않는 람다는 부트스트랩이 **객체 하나를 미리 만들어** 상수 핸들로 돌려줘서, 몇 번을 평가해도 같은 객체예요. 캡처하는 람다는 캡처한 값을 필드(`arg$1`)에 담은 새 객체를 매번 만들어요. 클래스는 같아요. 어느 경우든 명세가 정체성(`==`)을 보장하지는 않으니, 람다의 `==`에 기대는 코드는 쓰지 마세요.

#### 레코드의 정체

`record Pt(int x, int y) {}`를 `javap`로 열어 보면 `toString()`의 몸체가 세 줄뿐이에요.

```text
public final java.lang.String toString();
    0: aload_0
    1: invokedynamic #16, 0    // InvokeDynamic #0:toString:(LPt;)Ljava/lang/String;
    6: areturn
BootstrapMethods:
  0: REF_invokeStatic java/lang/runtime/ObjectMethods.bootstrap
     Method arguments: Pt · "x;y" · REF_getField Pt.x:I · REF_getField Pt.y:I
```

컴파일러는 "이름은 `x;y`, 값은 이 두 필드에서 읽어라"라는 **재료만** 적어 두고, 이어 붙이고 비교하는 코드는 실행 중에 `ObjectMethods`가 핸들로 조립해요. `equals`와 `hashCode`도 같은 부트스트랩 `#0`을 나눠 써요. 그래서 JDK가 조립 방법을 더 빠르게 고치면, 옛 클래스 파일의 레코드도 **다시 컴파일하지 않고** 그 덕을 봐요. 레코드 자체는 05-03, `equals` 규칙은 04-17에 있어요.

**핵심 정리** — 람다(`LambdaMetafactory`, 8) · 문자열 연결(`StringConcatFactory`, 9) · 레코드 메서드(`ObjectMethods`, 16) · 패턴 `switch`(`SwitchBootstraps`, 21). 람다 = 몸체는 숨은 `private` 메서드 + 실행 중에 만든 숨은 클래스(`$$Lambda/0x…`). 캡처 없으면 같은 객체, 캡처하면 매번 새 객체.

## 5. 비용 — 연결은 한 번, 호출은 거의 공짜

같은 `add(x, y)`를 다섯 가지로 2천만 번씩 불렀어요(실습 ④).

```
직접 호출                      0.35 ns
static final 메서드 핸들        0.37 ns
필드에 든 메서드 핸들            2.37 ns
람다(메서드 참조)               0.35 ns
리플렉션 Method.invoke         17.72 ns
```

- **`static final` 핸들은 직접 호출과 같아요.** JIT은 `static final` 필드의 핸들을 상수로 보고, 핸들 속의 대상까지 따라가 인라인해요. `ConstantCallSite`의 대상도 같은 이유로 인라인돼요. 람다가 0.35 ns인 이유예요.
- **필드(`static`이지만 `final`이 아닌)에 든 핸들은 7배 느려요.** 무엇이 들어 있을지 모르니 인라인할 수 없고, 핸들의 내부 표현(LambdaForm)을 거쳐 불러요.
- **리플렉션은 50배 느려요.** 인자를 `Object[]`로 포장하고, `int`를 박싱하고, 결과를 언박싱해요. 자바 18부터 리플렉션도 속에서는 메서드 핸들로 구현돼 있지만(JEP 416), 이 포장 비용은 남아요.

대신 **처음 연결**에는 비용이 있어요. 새 JVM에서 처음 만드는 순간을 쟀어요(실습 ⑤, 3번 중 가운데).

```
anon     첫 번째   0.24 ms · 두 번째(다른 지점)  0.365 ms
lambda   첫 번째   0.66 ms · 두 번째(다른 지점)  0.975 ms
concat   첫 번째   5.87 ms · 두 번째(다른 지점)  0.298 ms
```

첫 문자열 연결은 `StringConcatFactory`의 여러 클래스와 핸들 조합을 준비하느라 6 ms 가까이 걸렸어요. 두 번째 연결 지점은 준비된 것을 다시 써서 0.3 ms였어요. 람다는 0.66 ms였어요. 예전 JDK에서는 첫 람다에 수십 ms가 들기도 했는데, JDK에 미리 구워 둔 CDS 아카이브가 람다 기반 클래스들을 담고 있어서 빨라졌어요. 수천 개의 람다와 연결 지점을 가진 큰 앱에서는 이 연결 비용이 시작 시간의 눈에 띄는 부분이 돼요. 자바 24·25의 AOT 캐시(JEP 483, 515)가 이 연결 결과까지 미리 저장해 시작을 줄여요(17장).

> [!example]- 🔮 예측해 보기: 프레임워크가 `Map<String, MethodHandle>`에 핸들을 담아 두고, 요청마다 이름으로 꺼내 `invokeExact`로 불러요. 직접 호출과 비교하면 어느 쪽에 가까울까요? (클릭해서 정답 확인)
> **정답**: "필드에 든 메서드 핸들"(2.37 ns) 쪽이거나 더 느려요.
> **해설**: JIT은 맵에서 꺼낸 핸들이 무엇인지 컴파일할 때 알 수 없어서 인라인하지 못해요. 상수가 아닌 핸들은 LambdaForm 해석을 거쳐 불리고, 맵 조회 비용도 더해져요. 그래서 성능이 중요한 프레임워크는 이런 경우 `LambdaMetafactory`로 **진짜 인터페이스 구현 객체**를 만들어 두거나(그러면 15-06의 인라인 캐시가 일해요), 바이트코드를 생성해요. 핸들은 `static final`에 두거나 `ConstantCallSite`로 연결할 때 가장 빨라요.

**핵심 정리** — `static final` 핸들·`ConstantCallSite`·람다는 JIT이 인라인해 직접 호출과 같다(0.35~0.37 ns). 상수가 아닌 핸들은 7배(2.37 ns), 리플렉션은 50배(17.72 ns). 첫 연결 비용: 문자열 연결 5.87 ms, 람다 0.66 ms — 이후 지점은 재사용으로 빠르다.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 메서드 핸들 = 타입 있는 실행 가능한 메서드 참조, 접근 검사는 만들 때, 조합기로 새 동작
> 2. `invokeExact`는 호출 모양이 정확히 맞아야, `invoke`는 맞춰 줌
> 3. `invokedynamic` = 부트스트랩 + 이름·타입 + 고정 인자 → 처음 한 번 `CallSite` 연결(실측 부트스트랩 1번)
> 4. `CallSite`의 target을 바꾸면 같은 바이트코드가 다른 메서드를 부름 — Constant / Mutable / Volatile
> 5. 자바의 사용처: 람다(8) · 문자열 연결(9) · 레코드 메서드(16) · 패턴 `switch`(21)
> 6. 람다 = 숨은 `private` 메서드 + 실행 중 만든 숨은 클래스, 캡처 없으면 같은 객체
> 7. `static final` 핸들·람다는 직접 호출과 같음, 상수 아닌 핸들 7배·리플렉션 50배, 첫 연결은 ms 단위

## 7. ✅ 스스로 설명해 보기

- [ ] 메서드 핸들과 리플렉션의 `Method`가 무엇이 다른지 세 가지 말할 수 있다
- [ ] `invokedynamic`이 처음 실행될 때와 그다음 실행될 때 일어나는 일을 설명할 수 있다
- [ ] 람다가 익명 클래스와 바이트코드·실행 시점에서 어떻게 다른지 말할 수 있다
- [ ] 같은 메서드 핸들이 `static final` 필드에 있을 때와 그냥 필드에 있을 때 속도가 왜 다른지 설명할 수 있다
- [ ] 자바가 문자열 연결에 `invokedynamic`을 쓰게 된 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 람다를 쓰면 컴파일할 때 `외부클래스$1.class` 같은 클래스 파일이 생긴다
> B. `invokedynamic` 명령은 실행될 때마다 부트스트랩 메서드를 부른다
> C. `MethodHandle.invokeExact`는 호출 모양이 핸들 타입과 다르면 `WrongMethodTypeException`을 던진다
> D. `static final` 필드에 둔 메서드 핸들은 JIT이 인라인할 수 있다
> E. 메서드 핸들은 부를 때마다 접근 권한을 검사한다
> **정답**: C, D
> **해설**: 람다는 클래스 파일이 없고 실행 중에 숨은 클래스로 만들어져요(A). 부트스트랩은 호출 지점마다 처음 한 번이에요(B, 실측 1번). `(Object)`로 받기만 해도 모양이 달라 예외였어요(C). 상수 핸들은 직접 호출과 같은 0.37 ns였어요(D). 접근 검사는 `Lookup`으로 만들 때 한 번이에요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> static Supplier<String> f() { return () -> "x"; }
> static Supplier<String> g(String s) { return () -> s; }
>
> MethodHandle max = MethodHandles.lookup().findStatic(Math.class, "max",
>         MethodType.methodType(int.class, int.class, int.class));
> int r = (int) max.invokeExact(3, 5);
> String w;
> try { long bad = (long) max.invokeExact(3, 5); w = "ok" + bad; } catch (WrongMethodTypeException e) { w = "WMTE"; }
> Object boxed = max.invoke(Integer.valueOf(7), 2);
> System.out.println((f() == f()) + " " + (g("a") == g("a")) + " " + f().getClass().isHidden() + " "
>         + r + " " + w + " " + boxed);
> ```
> **정답**: `true false true 5 WMTE 7`
> **해설**: 캡처 없는 람다는 부트스트랩이 만든 객체 하나를 계속 돌려줘서 `true`(HotSpot의 동작이고 명세가 보장하지는 않아요), 캡처하는 람다는 매번 새 객체라 `false`예요. 람다 클래스는 숨은 클래스예요. `(int) max.invokeExact(3, 5)`는 호출 모양 `(II)I`가 핸들 타입과 같아서 5예요. `(long)`으로 받으면 모양이 `(II)J`가 돼 `WrongMethodTypeException`이에요. `invoke`는 `Integer`를 `int`로 풀어 맞춰 주고 결과 7을 `Object`로 감싸 돌려줘요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]] — 클래스 파일이 JVM 안의 `Class`가 되기까지, 로딩·링킹(검증·준비·해석)·초기화의 순서와 "초기화는 정확히 언제 일어나나"를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(LambdaForm, 호출 지점마다의 연결, 동적 상수, 문자열 연결 레시피, 숨은 클래스) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/15-07/` (`IndyDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/15-07
> javac -d out IndyDemo.java && java -Dstdout.encoding=UTF-8 -cp out IndyDemo    # ①~⑤ (⑤는 새 JVM 9개)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> javap -c -p -v -cp out IndyDemo | grep -A3 "BootstrapMethods"                  # 부트스트랩 표
> ```
> **변형 과제**
> 1. ②의 `MutableCallSite`를 `ConstantCallSite`로 바꾸고 `setTarget`을 불러 보세요. 무슨 일이 생기나요?
> 2. ②의 부트스트랩이 `name`에 따라 다른 메서드를 고르게 해서, 이름이 다른 `invokedynamic` 두 개를 가진 클래스를 만들어 보세요. 부트스트랩은 몇 번 불리나요?
> 3. ④의 "필드에 든 메서드 핸들"을 `MethodHandleProxies.asInterfaceInstance`나 `LambdaMetafactory`로 만든 `IntBinaryOperator`로 바꿔 재 보세요.

### 🔬 내부 동작

#### LambdaForm — 메서드 핸들의 속

HotSpot에서 메서드 핸들은 **LambdaForm**이라는 작은 중간 표현을 들고 있어요. "인자 0을 꺼내, 이 메서드를 부르고, 결과를 이 핸들에 넘긴다" 같은 단계 목록이에요. 처음에는 이 목록을 해석해서 실행하다가, 자주 쓰이면 숨은 클래스의 바이트코드로 만들어 JIT이 다룰 수 있게 해요. 그래서 상수 핸들은 JIT이 LambdaForm의 바이트코드까지 따라 들어가 인라인할 수 있고, 상수가 아닌 핸들은 "어느 LambdaForm일지 모르는" 간접 호출이 돼요(실습 ④의 2.37 ns). 이 바이트코드들도 CDS 아카이브에 미리 구워 둬서 시작이 빨라졌어요.

#### 호출 지점마다 따로 연결

`invokestatic #5` 같은 보통 명령은 같은 상수 풀 항목을 쓰는 모든 명령이 해석 결과를 함께 써요. `invokedynamic`은 다르게 **명령 하나하나가 따로 연결**돼요(JVMS 5.4.3.6). 같은 부트스트랩·이름·타입을 가리켜도 호출 지점이 다르면 부트스트랩이 다시 불려요. 실습 ⑤에서 두 번째 람다·문자열 연결 지점이 다시 연결 비용을 냈던 이유예요(다만 공유 가능한 부분은 다시 쓰니 훨씬 빨랐어요). 반대로 한 지점은 한 번만 연결되니, 반복문 안의 람다는 처음 한 번만 비용을 내요.

#### 동적 상수 — `ldc`도 실행 중에

자바 11의 `CONSTANT_Dynamic`(JEP 309)은 `invokedynamic`의 상수 버전이에요. `ldc`가 상수 풀의 동적 상수를 처음 읽을 때 부트스트랩 메서드(`ConstantBootstraps` 등)를 불러 값을 만들고, 그 값을 영구히 기억해요. 무거운 상수(복잡한 `Class`, 핸들, 계산된 객체)를 `static` 초기화 없이 "처음 쓸 때 한 번" 만들 수 있어요. 15-03의 `Dynamic` 태그(17번)가 이거예요.

#### 문자열 연결의 레시피

`n + "님은 " + age + "살"`의 `invokedynamic`에는 고정 인자로 **레시피** 문자열 `"\u0001님은 \u0001살"`이 붙어요(`javap -v`의 `BootstrapMethods`에서 보여요). `\u0001`은 "여기에 인자가 들어감"이에요. 상수 조각은 레시피에 그대로 넣어 인자 수를 줄여요. `StringConcatFactory`는 레시피와 인자 타입(`String`, `int`)을 보고 "필요한 바이트 수 계산 → 한 번에 배열 할당 → 조각 복사"를 하는 핸들을 조합해요. `StringBuilder`의 크기 늘리기와 복사를 건너뛰어서 빨라요(07-05). 그리고 이 전략은 **JDK가 정해서**, 앱을 다시 컴파일하지 않고 JDK만 올려도 개선이 반영돼요. 자바 9 이전처럼 `javac`가 `StringBuilder` 코드를 박아 두면 불가능했던 일이에요.

#### 숨은 클래스

`Lookup.defineHiddenClass`로 만드는 숨은 클래스(JEP 371)는 이름으로 찾을 수 없고(`Class.forName` 불가), 다른 클래스의 상수 풀에서 참조될 수 없으며, 자기를 만든 `Lookup`의 클래스와 같은 패키지·접근 권한을 가져요. 정의한 쪽이 강하게 붙잡지 않으면 따로 내려질 수 있어요. 람다 구현 클래스, 메서드 핸들의 LambdaForm 클래스, 리플렉션 가속 클래스가 모두 숨은 클래스예요. 프레임워크가 실행 중에 클래스를 만들 때도 쓰라고 공개한 API예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7 | `invokedynamic`, `java.lang.invoke`(메서드 핸들) — 동적 언어 지원 | JSR 292 |
| 8 | 람다·메서드 참조 → `invokedynamic` + `LambdaMetafactory`, 자바스크립트 엔진 Nashorn | JSR 335, JEP 174 |
| 9 | 문자열 연결 → `invokedynamic`, `VarHandle`(14-10) | JEP 280, 193 |
| 11 | 동적 상수 `CONSTANT_Dynamic` | JEP 309 |
| 15 | 숨은 클래스, Nashorn 제거 | JEP 371, 372 |
| 16 | 레코드의 `ObjectMethods` 부트스트랩 | JEP 395 |
| 18 | 리플렉션을 메서드 핸들로 다시 구현 | JEP 416 |
| 21 | 패턴 `switch`의 `SwitchBootstraps` | JEP 441 |
| 24·25 | AOT 캐시가 연결 결과까지 저장 | JEP 483, 515 |

### 🔁 다른 언어로 치면

- **코틀린**: 2.0부터 람다를 기본으로 `invokedynamic` + `LambdaMetafactory`로 만들어요. 그전에는 람다마다 클래스 파일을 만들었어요.
- **그루비·JRuby**: `invokedynamic`의 원래 손님이에요. 모든 메서드 호출을 `invokedynamic`으로 바꾸고, 실행 중 타입에 맞는 대상을 `MutableCallSite`에 붙여요.
- **C#**: 델리게이트가 메서드 핸들과 비슷한 "타입 있는 메서드 참조"예요. `dynamic` 키워드는 DLR의 호출 지점 캐시(`CallSite<T>`)로 동작해서, 생각이 `invokedynamic`과 아주 닮았어요.
- **자바스크립트(V8)**: 언어 자체가 동적이라 모든 속성 접근과 호출에 인라인 캐시가 붙어요. JVM은 그걸 `invokedynamic`이라는 명시적 장치로 가져왔어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "람다는 익명 클래스를 짧게 쓰는 문법일 뿐이다"
> **사실**: 바이트코드도 실행 방식도 달라요. 익명 클래스는 클래스 파일이 생기고 `this`가 자기 자신이지만, 람다는 클래스 파일 없이 `invokedynamic`으로 숨은 클래스를 만들고 `this`가 바깥 객체예요. 캡처가 없으면 객체를 다시 쓰기도 해요.

> [!bug] 🙅 흔한 오해: "메서드 핸들은 리플렉션의 일종이라 느리다"
> **사실**: `static final`에 둔 핸들은 직접 호출과 같았어요(0.37 vs 0.35 ns). 느린 건 JIT이 상수로 볼 수 없는 핸들이에요. 리플렉션(17.72 ns)과는 비용 구조가 달라요.

> [!bug] 🙅 흔한 오해: "`invokedynamic`은 동적 언어용이라 일반 자바 개발자와 상관없다"
> **사실**: 람다, 문자열 `+`, 레코드, 패턴 `switch`를 쓰는 순간 여러분의 클래스 파일에 들어가요. 스택 트레이스의 `lambda$…$0`과 `$$Lambda`, 시작 시간의 일부가 모두 이 장치예요.

### 🏭 20년차 실무 노트

- **스택 트레이스의 람다를 읽는 법**: `at com.shop.Order.lambda$total$0(Order.java:42)`는 `Order.total` 메서드 안 첫 번째 람다의 몸체예요. `$$Lambda/0x…` 줄은 숨은 클래스의 연결부라 건너뛰어도 돼요. 메서드 참조(`Order::price`)를 쓰면 이 중간 줄 없이 원래 메서드가 바로 보여서 읽기 쉬워요.
- **동적 호출이 필요한 프레임워크 코드라면** 리플렉션보다 메서드 핸들을, 메서드 핸들보다 `LambdaMetafactory`로 만든 인터페이스 구현을 고려하세요. 핫 경로에서 차이가 커요(17.72 → 2.37 → 약 0.4 ns).
- **시작 시간이 중요하면 연결 비용을 기억하세요.** 서버리스나 CLI처럼 짧게 사는 프로세스는 수천 개의 람다·연결 지점의 첫 연결 비용이 눈에 띄어요. AOT 캐시(JEP 483·515), CDS를 써서 줄이세요(17장).
- **람다를 직렬화하지 마세요.** 직렬화 가능한 람다는 `$deserializeLambda$`와 `SerializedLambda`를 거치는데, 몸체 메서드 이름(`lambda$total$0`)이 소스 순서에 따라 바뀌어 클래스를 고치면 역직렬화가 깨져요(11-06).

> [!danger] 🔥 실무 사고 — 리플렉션을 메서드 핸들로 바꿨는데 빨라지지 않았어요
> **증상**: 객체 매핑 라이브러리의 프로파일에서 `Method.invoke`가 상위에 있어서, 메서드 핸들로 바꿨어요. 기대와 달리 처리량은 20% 남짓 좋아졌을 뿐이었어요.
> **원인**: 핸들을 `HashMap<String, MethodHandle>`에 담아 두고 필드마다 꺼내 `invoke`(정확하지 않은 호출)로 불렀어요. JIT 입장에서 핸들은 상수가 아니라 인라인할 수 없었고, `invoke`의 타입 맞추기(`asType`)와 박싱도 그대로 남았어요.
> **해결**: 매핑 대상 클래스마다 처음 한 번 `LambdaMetafactory`로 `Getter`/`Setter` 인터페이스 구현을 만들어 배열로 들고 다니게 바꿨어요. 각 호출 지점이 대개 한두 클래스만 만나서 JIT이 인라인했고, 처리량이 리플렉션 대비 몇 배가 됐어요.
> **교훈**: 메서드 핸들이 빠른 건 **상수일 때**예요. 동적으로 고른 핸들을 계속 부를 거라면, 그 핸들을 진짜 인터페이스 객체로 바꿔 JIT의 인라인 캐시에 맡기세요.

### 🎤 면접 포인트

> [!question]- Q. 자바 람다는 내부적으로 어떻게 동작하나요? 익명 클래스와 무엇이 다른가요?
> **답변 뼈대**: 람다 몸체는 컴파일할 때 같은 클래스의 `private` 메서드(`lambda$…$0`)로 옮겨지고, 람다를 만드는 자리에는 `invokedynamic` 명령이 들어갑니다. 처음 실행될 때 부트스트랩 메서드 `LambdaMetafactory.metafactory`가 불려, 함수형 인터페이스를 구현해 그 `private` 메서드를 부르는 숨은 클래스를 메모리에서 만들고, 그 객체를 만드는 메서드 핸들을 담은 `ConstantCallSite`를 돌려줍니다. 이후 그 지점은 이 핸들을 바로 부르고, JIT이 상수로 인라인합니다. 익명 클래스는 컴파일할 때 클래스 파일이 생기고 `this`가 자기 자신이며 평가할 때마다 새 객체이지만, 람다는 클래스 파일이 없고 `this`가 바깥 객체이며, 캡처하는 값이 없으면 같은 객체를 다시 쓰기도 합니다. 구현 전략이 JDK 쪽에 있어서 JDK만 올려도 개선이 반영됩니다.
> **꼬리 질문** → "`invokedynamic`은 람다 말고 어디에 쓰이나요?" → 자바 9부터 문자열 연결(`StringConcatFactory`), 16부터 레코드의 `toString`·`equals`·`hashCode`(`ObjectMethods`), 21부터 패턴 `switch`(`SwitchBootstraps`)에 쓰이고, 원래는 그루비·JRuby 같은 동적 언어를 위해 자바 7에 들어왔습니다.

### 🔗 근거

- 실행 확인(2026-12-30, JDK 25.0.5.1): `record Pt(int x, int y) {}`의 `javap -v`(`ObjectMethods.bootstrap`의 인자; 상수 번호는 클래스마다 다름)
- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `IndyDemo.java`(① 메서드 핸들 조합기, ② ClassFile API로 만든 `invokedynamic` + `MutableCallSite`·부트스트랩 호출 횟수, ③ 람다 클래스의 이름·`isHidden`·정체성·필드, ④ 다섯 가지 호출 방법 2천만 번 5회 중 최소, ⑤ 새 JVM에서 첫 익명 클래스·람다·문자열 연결 3회의 가운데값), 퀴즈 2(`true false true 5 WMTE 7`, 세 번)
- 📜 JVMS (Java SE 25) 4.4.10(`CONSTANT_Dynamic`·`CONSTANT_InvokeDynamic`), 4.7.23(`BootstrapMethods`), 5.4.3.6(동적으로 계산되는 상수와 호출 지점의 해석 — 명령마다 따로), 6.5 `invokedynamic`
- `java.lang.invoke` API 문서(JDK 25): `MethodHandle`(시그니처 다형성, `invokeExact`·`invoke`), `MethodHandles`(조합기, `Lookup.defineHiddenClass`), `CallSite`·`ConstantCallSite`·`MutableCallSite`·`VolatileCallSite`, `LambdaMetafactory`, `StringConcatFactory`
- JSR 292, JEP 280, 309, 371, 372, 395, 416, 441, 483, 515
